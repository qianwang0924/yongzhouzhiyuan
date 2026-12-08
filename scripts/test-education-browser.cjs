const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const { join } = require('node:path')
const { randomBytes } = require('node:crypto')
const { chromium } = require('playwright')

const root = process.env.EDU_INSTANCE_DIR || 'C:/Temp/yudao-education-local'
const origin = 'http://127.0.0.1:15173'
const suffix = randomBytes(4).toString('hex')
const password = process.env.EDU_DEPLOY_SEED_PASSWORD
assert.equal(readFileSync(join(root, 'backend.mode'), 'utf8'), 'verify')
assert(password, 'Supply the isolated fixture password')
const fixture = JSON.parse(readFileSync(join(root, 'browser-fixture.json'), 'utf8'))

function waitApi(page, path, method = 'GET') {
  return page.waitForResponse(res => new URL(res.url()).pathname.endsWith(path)
    && res.request().method() === method)
}

async function expectApi(promise) {
  const response = await promise
  const body = await response.json()
  assert.equal(body.code, 0, `${response.url()} ${body.msg}`)
  return body.data
}

async function login(page, route, username, secret) {
  await page.goto(origin + route, { waitUntil: 'domcontentloaded' })
  await page.waitForURL(/\/login(?:\?|$)/, { waitUntil: 'domcontentloaded' })
  const visible = page.locator('input:visible')
  await page.getByPlaceholder('账号、工号或学号').and(visible).fill(username)
  await page.getByPlaceholder('请输入密码').and(visible).fill(secret)
  const permission = waitApi(page, '/system/auth/get-permission-info')
  await page.getByRole('button', { name: '登录', exact: true }).click()
  const user = await expectApi(permission)
  assert(user.menus.some(menu => menu.path === '/education'))
  await page.waitForURL(url => url.pathname === route, { waitUntil: 'domcontentloaded' })
}

async function option(page, text) {
  const item = page.getByRole('option', { name: text, exact: true })
  await item.click()
  await item.waitFor({ state: 'hidden' })
}

async function openSelect(dialog, label) {
  await dialog.locator('.el-form-item').filter({ hasText: label }).locator('.el-select__wrapper').click()
}

async function changeDates(dialog, start, end) {
  for (const [placeholder, value] of [['选择开始日期', start], ['选择结束日期', end]]) {
    const input = dialog.getByPlaceholder(placeholder)
    await input.fill(value)
    await input.press('Tab')
  }
}

async function adminRole(page) {
  await login(page, '/system/role', 'admin', password)
  const label = '浏览器验收角色' + suffix
  await page.getByRole('button', { name: '新增', exact: true }).click()
  const editor = page.getByRole('dialog')
  await editor.getByPlaceholder('请输入角色名称').fill(label)
  await editor.getByPlaceholder('请输入角色标识').fill('edubrowser' + suffix)
  await editor.getByPlaceholder('请输入显示顺序').fill('1')
  const created = waitApi(page, '/system/role/create', 'POST')
  await editor.getByRole('button', { name: /确\s*定/ }).click()
  await expectApi(created)
  await editor.waitFor({ state: 'hidden' })
  await page.getByPlaceholder('请输入角色名称').and(page.locator('input:visible')).fill(label)
  await page.getByRole('button', { name: '搜索', exact: true }).click()
  const row = page.getByRole('row').filter({ hasText: label })
  await row.getByRole('button', { name: '菜单权限', exact: true }).click()
  const permissions = page.getByRole('dialog')
  const node = permissions.locator('.el-tree-node__content')
    .filter({ has: page.getByText('教学管理', { exact: true }) })
  await node.locator('.el-tree-node__expand-icon').click()
  const calendar = permissions.locator('.el-tree-node__content')
    .filter({ has: page.getByText('学年学期', { exact: true }) })
  await calendar.locator('.el-checkbox').click()
  const assigned = waitApi(page, '/system/permission/assign-role-menu', 'POST')
  await permissions.getByRole('button', { name: /确\s*定/ }).click()
  await expectApi(assigned)
  await permissions.waitFor({ state: 'hidden' })
  console.log('PASS browser created custom role and assigned dynamic menu')
  return label
}

async function adminCalendar(page) {
  await page.goto(origin + '/education/calendar', { waitUntil: 'domcontentloaded' })
  await page.getByRole('button', { name: '新增学年', exact: true }).click()
  const editor = page.getByRole('dialog')
  await editor.getByRole('button', { name: '保存', exact: true }).click()
  await editor.getByText('请输入名称', { exact: true }).waitFor()
  assert.equal(await editor.getByPlaceholder('输入编号').count(), 0)
  await editor.getByPlaceholder('输入名称').fill('界面学年' + suffix)
  await changeDates(editor, '2030-09-01', '2031-08-31')
  const yearSaved = waitApi(page, '/edu/calendar/years/create', 'POST')
  await editor.getByRole('button', { name: '保存', exact: true }).click()
  await expectApi(yearSaved)
  const yearRow = page.getByRole('row').filter({ hasText: '界面学年' + suffix })
  await yearRow.waitFor()
  assert.match(await yearRow.innerText(), /AY-[0-9A-F]{20}/)

  await page.getByRole('tab', { name: '学期管理' }).click()
  await page.getByRole('button', { name: '新增学期' }).click()
  const term = page.getByRole('dialog')
  await openSelect(term, '所属学年')
  await option(page, '界面学年' + suffix)
  assert.equal(await term.getByPlaceholder('输入编号').count(), 0)
  await term.getByPlaceholder('输入名称').fill('界面学期' + suffix)
  await changeDates(term, '2030-09-01', '2031-01-20')
  const termSaved = waitApi(page, '/edu/calendar/semesters/create', 'POST')
  await term.getByRole('button', { name: '保存', exact: true }).click()
  await expectApi(termSaved)
  const row = page.getByRole('row').filter({ hasText: '界面学期' + suffix })
  await row.getByRole('button', { name: '启用', exact: true }).click()
  assert.match(await row.innerText(), /SEM-[0-9A-F]{20}/)
  const enabled = waitApi(page, '/edu/calendar/semesters/enabled', 'PUT')
  await page.getByRole('dialog').getByRole('button', { name: /确\s*定/ }).click()
  await expectApi(enabled)
  await page.reload()
  await page.getByRole('tab', { name: '学期管理' }).click()
  await row.getByRole('button', { name: '停用', exact: true }).waitFor()
  console.log('PASS browser form validation, year and semester creation, persisted status after reload')
}

async function adminGrant(page, role) {
  await page.goto(origin + '/education/scopes', { waitUntil: 'domcontentloaded' })
  await page.getByRole('button', { name: '新增数据授权' }).click()
  const dialog = page.getByRole('dialog')
  await openSelect(dialog, '普通角色')
  await option(page, role)
  await openSelect(dialog, '功能权限')
  await option(page, '查询列表')
  await openSelect(dialog, '数据范围')
  await option(page, '当前租户')
  const assigned = waitApi(page, '/edu/scopes/grant', 'POST')
  await dialog.getByRole('button', { name: '保存授权' }).click()
  await expectApi(assigned)
  const row = page.getByRole('row').filter({ hasText: role })
  await row.getByRole('button', { name: '撤销', exact: true }).click()
  const revoked = waitApi(page, '/edu/scopes/revoke', 'PUT')
  await page.getByRole('dialog').getByRole('button', { name: /确\s*定/ }).click()
  await expectApi(revoked)
  await row.getByText('已撤销', { exact: true }).waitFor()
  console.log('PASS browser created and revoked a role data grant')
}

async function main() {
  const browser = await chromium.launch({ channel: 'msedge', headless: true })
  try {
    const admin = await browser.newPage({ viewport: { width: 1440, height: 900 } })
    const errors = []
    admin.on('pageerror', error => errors.push(error.message))
    const role = await adminRole(admin)
    await adminCalendar(admin)
    await adminGrant(admin, role)

    const user = await browser.newPage({ viewport: { width: 1440, height: 900 } })
    user.on('pageerror', error => errors.push(error.message))
    await login(user, '/education/calendar', fixture.username, fixture.password)
    const row = user.getByRole('row').filter({ hasText: fixture.year })
    await row.getByRole('button', { name: '修改', exact: true }).click()
    const edit = user.getByRole('dialog')
    const newTitle = fixture.year + ' 已更新 ' + suffix
    await edit.getByPlaceholder('输入名称').fill(newTitle)
    const updated = waitApi(user, '/edu/calendar/years/update', 'PUT')
    await edit.getByRole('button', { name: '保存', exact: true }).click()
    await expectApi(updated)
    await user.reload({ waitUntil: 'domcontentloaded' })
    await user.getByText(newTitle, { exact: true }).waitFor()
    assert.equal(await user.getByRole('button', { name: '新增学年', exact: true }).count(), 0)
    await user.route('**/admin-api/edu/calendar/years/page?*', route => route.abort())
    await user.getByRole('button', { name: '查询', exact: true }).click()
    await user.getByText('日历加载失败，请检查权限或重试。', { exact: true }).waitFor()
    await user.unroute('**/admin-api/edu/calendar/years/page?*')
    await user.getByRole('button', { name: '查询', exact: true }).click()
    await user.getByText(newTitle, { exact: true }).waitFor()
    await user.goto(origin + '/education/scopes', { waitUntil: 'domcontentloaded' })
    await user.getByText('抱歉，您访问的页面不存在。', { exact: true }).waitFor()
    assert.equal(await user.getByRole('button', { name: '新增数据授权' }).count(), 0)
    assert.deepEqual(errors, [])
    console.log('PASS ordinary user login, authorized editing, network retry and protected route')

    const mobile = await browser.newPage({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true })
    await login(mobile, '/education/calendar', fixture.username, fixture.password)
    await mobile.getByRole('tab', { name: '学年管理' }).waitFor()
    console.log('PASS mobile teaching route and navigation')
  } finally {
    await browser.close()
  }
}

main().catch(error => {
  console.error(error.message)
  process.exitCode = 1
})
