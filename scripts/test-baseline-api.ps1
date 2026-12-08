param(
    [Parameter(Mandatory)] [uri] $BaseUrl,
    [Parameter(Mandatory)] [long] $TenantId,
    [Parameter(Mandatory)] [PSCredential] $Credential
)

$ErrorActionPreference = 'Stop'
if (-not $BaseUrl.IsLoopback -or $BaseUrl.Scheme -notin @('http', 'https')) {
    throw 'This regression test requires an isolated local server.'
}

$root = $BaseUrl.AbsoluteUri.TrimEnd('/') + '/admin-api'
$anonymousHeaders = @{ 'tenant-id' = [string] $TenantId }

function Invoke-BaselineRequest {
    param([string] $Path, [hashtable] $Headers, [string] $Method = 'Get', [hashtable] $Body)

    $request = @{
        Uri = $root + $Path
        Method = $Method
        Headers = $Headers
        TimeoutSec = 20
    }
    if ($null -ne $Body) {
        $request.ContentType = 'application/json'
        $request.Body = $Body | ConvertTo-Json -Compress
    }
    Invoke-RestMethod @request
}

function Assert-BaselineCode {
    param($Response, [int] $Expected, [string] $Check)

    if ($null -eq $Response -or $null -eq $Response.code -or $Response.code -ne $Expected) {
        throw "$Check returned code $($Response.code), expected $Expected. $($Response.msg)"
    }
}

$permissionPath = '/system/auth/get-permission-info'
Assert-BaselineCode (Invoke-BaselineRequest $permissionPath $anonymousHeaders) 401 'Anonymous permission request'
Write-Output 'PASS anonymous permission request'

$login = Invoke-BaselineRequest '/system/auth/login' $anonymousHeaders -Method Post -Body @{
    username = $Credential.UserName
    password = $Credential.GetNetworkCredential().Password
}
Assert-BaselineCode $login 0 'Login'
if ([string]::IsNullOrWhiteSpace($login.data.accessToken)) { throw 'Login did not issue an access token.' }
Write-Output 'PASS login and access token'

$headers = $anonymousHeaders.Clone()
$headers.Authorization = 'Bearer ' + $login.data.accessToken
try {
    $info = Invoke-BaselineRequest $permissionPath $headers
    Assert-BaselineCode $info 0 'Permission and dynamic menu request'
    if (-not $info.data.user.id -or -not $info.data.roles -or -not $info.data.menus -or -not $info.data.permissions) {
        throw 'Test account must have at least one effective role, permission and menu.'
    }
    Write-Output 'PASS role, permissions and dynamic menus'

    Assert-BaselineCode (Invoke-BaselineRequest '/system/role/page?pageNo=1&pageSize=10' $headers) 0 'Role list request'
    Write-Output 'PASS system role list'
}
finally {
    Assert-BaselineCode (Invoke-BaselineRequest '/system/auth/logout' $headers -Method Post) 0 'Logout'
}

Assert-BaselineCode (Invoke-BaselineRequest $permissionPath $headers) 401 'Revoked token request'
Write-Output 'PASS logout and token invalidation'
