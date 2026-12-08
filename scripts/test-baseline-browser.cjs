const assert = require('node:assert/strict')
const { chromium } = require('playwright')

const { EDU_TEST_UI_URL, EDU_TEST_USER, EDU_TEST_PASSWORD, EDU_TEST_TENANT } = process.env
const baseUrl = new URL(EDU_TEST_UI_URL)
const loginScreenOnly = process.argv.includes('--login-screen-only')
assert(['127.0.0.1', 'localhost'].includes(baseUrl.hostname), 'Test requires a loopback URL')
if (!loginScreenOnly) {
  assert(EDU_TEST_USER && EDU_TEST_PASSWORD && EDU_TEST_TENANT, 'Use an isolated test account')
}

async function verifyLoginScreen(page) {
  await page.getByPlaceholder('请输入用户名').waitFor()
  await page.getByRole('button', { name: '登录', exact: true }).waitFor()
}

async function verifyBrowser() {
  const browser = await chromium.launch({ channel: 'msedge', headless: true })
  try {
    const page = await browser.newPage({ viewport: { width: 1440, height: 900 } })
    const pageErrors = []
    page.on('pageerror', (error) => pageErrors.push(error.message))
    await page.goto(new URL('/system/role', baseUrl).href)
    await page.waitForURL(/\/login(?:\?|$)/)
    await verifyLoginScreen(page)
    console.log('PASS protected route redirects to the desktop login screen')

    const mobile = await browser.newPage({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true })
    await mobile.goto(new URL('/login', baseUrl).href)
    await verifyLoginScreen(mobile)
    console.log('PASS mobile login controls')
    if (loginScreenOnly) return

    const visibleInput = page.locator('input:visible')
    await page.getByPlaceholder('请输入租户名称').and(visibleInput).fill(EDU_TEST_TENANT)
    await page.getByPlaceholder('请输入用户名').and(visibleInput).fill(EDU_TEST_USER)
    await page.getByPlaceholder('请输入密码').and(visibleInput).fill(EDU_TEST_PASSWORD)

    const permissionResponse = page.waitForResponse((response) =>
      new URL(response.url()).pathname.endsWith('/system/auth/get-permission-info')
    )
    const roleResponse = page.waitForResponse((response) =>
      new URL(response.url()).pathname.endsWith('/system/role/page')
    )
    await page.getByRole('button', { name: '登录', exact: true }).click()
    const permission = await (await permissionResponse).json()
    assert.equal(permission.code, 0, 'Read authorized dynamic menus after login')
    assert(permission.data.menus.length > 0, 'Receive menus from the backend')
    await page.waitForURL(/\/system\/role(?:\?|$)/)
    const roles = await (await roleResponse).json()
    assert.equal(roles.code, 0, 'Load role list for the protected route')
    assert(roles.data.list.length > 0, 'Read roles from the isolated database')
    await page.getByText(roles.data.list[0].name, { exact: true }).first().waitFor()
    assert.deepEqual(pageErrors, [], 'No uncaught page errors during navigation')
    console.log('PASS desktop login, backend menus and rendered role data')
  } finally {
    await browser.close()
  }
}

verifyBrowser().catch((error) => {
  console.error(error.message)
  process.exitCode = 1
})
