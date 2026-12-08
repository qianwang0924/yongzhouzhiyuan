const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const { join } = require('node:path')
const { chromium } = require('playwright')

const root = process.env.EDU_INSTANCE_DIR || 'C:/Temp/yudao-education-local'
const base = 'http://127.0.0.1:15173'
assert.equal(readFileSync(join(root, 'backend.mode'), 'utf8'), 'verify')
const fixture = JSON.parse(readFileSync(join(root, 'profiles-browser-fixture.json'), 'utf8'))

function response(page, path, method = 'GET') {
  return page.waitForResponse(res => new URL(res.url()).pathname.endsWith(path)
    && res.request().method() === method)
}

async function check(waiting) {
  const body = await (await waiting).json()
  assert.equal(body.code, 0, body.msg)
  return body.data
}

async function login(page, user, password) {
  await page.goto(base + '/education/profiles')
  await page.waitForURL(/\/login(?:\?|$)/, { waitUntil: 'domcontentloaded' })
  const visible = page.locator('input:visible')
  await page.getByPlaceholder('账号、工号或学号').and(visible).fill(user)
  await page.getByPlaceholder('请输入密码').and(visible).fill(password)
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await page.waitForURL(url => url.pathname === '/education/profiles')
  await page.getByRole('tab', { name: '学生档案', exact: true }).click()
}

function formItem(dialog, label) {
  return dialog.locator('.el-form-item').filter({ hasText: label })
}

async function choose(page, dialog, label, option, exact = true) {
  await formItem(dialog, label).locator('.el-select__wrapper').click()
  await page.getByRole('option', { name: option, exact }).click()
}

async function search(page, code) {
  await page.getByRole('textbox', { name: '学号', exact: true }).fill(code)
  await page.getByRole('button', { name: '查询', exact: true }).click()
  const row = page.getByRole('row').filter({ hasText: code })
  await row.waitFor()
  return row
}

async function main() {
  const browser = await chromium.launch({ channel: 'msedge', headless: true })
  const issues = []
  try {
    const ordinary = await browser.newPage({ viewport: { width: 1440, height: 900 } })
    ordinary.on('pageerror', error => issues.push(error.message))
    await login(ordinary, fixture.ordinary, fixture.ordinaryPassword)
    await ordinary.getByRole('button', { name: '新增学生档案', exact: true }).click()
    const form = ordinary.getByRole('dialog')
    await form.getByRole('button', { name: '保存', exact: true }).click()
    await form.getByText('请选择已有系统账号', { exact: true }).waitFor()
    await choose(ordinary, form, '目标学院', fixture.collegeA)
    await choose(ordinary, form, '行政班', fixture.courseClass, false)
    const account = formItem(form, '关联账号').getByRole('combobox')
    await account.fill(fixture.username)
    await ordinary.getByRole('option', { name: fixture.username, exact: false }).click()
    assert.equal(await form.getByPlaceholder('输入学号').count(), 0)
    let saved = response(ordinary, '/edu/profiles/STUDENT/create', 'POST')
    await form.getByRole('button', { name: '保存', exact: true }).click()
    await check(saved)
    await form.waitFor({ state: 'hidden' })
    const created = ordinary.getByRole('row').filter({ hasText: fixture.username })
    await created.waitFor()
    const code = (await created.innerText()).match(/STU-[0-9A-F]{20}/)?.[0]
    assert.ok(code)
    const row = await search(ordinary, code)
    await row.getByText(fixture.courseClass, { exact: true }).waitFor()
    assert.equal(await row.getByRole('button', { name: '毕业归档', exact: true }).count(), 0)

    await row.getByRole('button', { name: '转班', exact: true }).click()
    const move = ordinary.getByRole('dialog')
    await choose(ordinary, move, '目标学院', fixture.collegeA)
    await choose(ordinary, move, '行政班', fixture.targetClass, false)
    const reason = '浏览器验证实际转班'
    await move.getByPlaceholder('输入变更原因').fill(reason)
    saved = response(ordinary, '/edu/profiles/STUDENT/transfer', 'PUT')
    await move.getByRole('button', { name: '保存', exact: true }).click()
    await check(saved)
    await row.getByText(fixture.targetClass, { exact: true }).waitFor()
    await row.getByRole('button', { name: '详情', exact: true }).click()
    const detail = ordinary.getByRole('dialog')
    await detail.getByRole('row').filter({ hasText: reason }).waitFor()
    await detail.getByRole('row').filter({ hasText: reason }).getByText(fixture.targetClass, { exact: false }).waitFor()
    assert.equal(await detail.getByText('Invalid Date', { exact: false }).count(), 0)
    console.log('PASS ordinary user found and linked a native account, created a student profile, transferred class and viewed stored history')

    const admin = await browser.newPage({ viewport: { width: 1440, height: 900 } })
    admin.on('pageerror', error => issues.push(error.message))
    await login(admin, 'admin', process.env.EDU_DEPLOY_SEED_PASSWORD)
    const adminRow = await search(admin, code)
    await adminRow.getByRole('button', { name: '毕业归档', exact: true }).click()
    const archive = admin.getByRole('dialog')
    await archive.getByPlaceholder('输入变更原因').fill('浏览器验证毕业归档')
    saved = response(admin, '/edu/profiles/STUDENT/state', 'PUT')
    await archive.getByRole('button', { name: '保存', exact: true }).click()
    await check(saved)
    await admin.reload({ waitUntil: 'domcontentloaded' })
    await admin.getByRole('tab', { name: '学生档案', exact: true }).click()
    const archived = await search(admin, code)
    await archived.getByText('已毕业归档', { exact: true }).waitFor()
    assert.equal(await archived.getByRole('button', { name: '转班', exact: true }).count(), 0)
    assert.deepEqual(issues, [])
    console.log('PASS enabled admin archive persisted after reload and leaves the archived profile read-only')
  } finally {
    await browser.close()
  }
}

main().catch(error => {
  console.error(error.message)
  process.exitCode = 1
})
