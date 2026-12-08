param(
    [Parameter(Mandatory)] [string] $Destination
)

$ErrorActionPreference = 'Stop'
$checkout = [IO.Path]::GetFullPath($Destination)
if (Test-Path -LiteralPath $checkout) {
    throw 'Choose a new directory for the isolated frontend checkout.'
}

$revision = '857bce902ed3d7c162e23757cb788742f5b7b2d1'
$remote = 'https://gitee.com/yudaocode/yudao-ui-admin-vue3.git'

function Invoke-BaselineGit {
    param([string[]] $GitArguments)
    & git @GitArguments
    if ($LASTEXITCODE -ne 0) { throw "Git exited with code $LASTEXITCODE." }
}

Invoke-BaselineGit @('init', $checkout)
Invoke-BaselineGit @('-C', $checkout, 'remote', 'add', 'origin', $remote)
for ($attempt = 1; $attempt -le 3; $attempt++) {
    & git -C $checkout fetch --depth=1 origin $revision
    if ($LASTEXITCODE -eq 0) { break }
    if ($attempt -eq 3) { throw "Unable to fetch frontend revision $revision." }
    Start-Sleep -Seconds $attempt
}
Invoke-BaselineGit @('-C', $checkout, '-c', 'core.longpaths=true', 'checkout', '--detach', $revision)
Write-Output "Prepared frontend $revision at $checkout."
