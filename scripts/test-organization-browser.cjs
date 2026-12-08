const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const { join } = require('node:path')
const { chromium } = require('playwright')

const root = process.env.EDU_INSTANCE_DIR || 'C:/Temp/yudao-education-local'
assert.equal(readFileSync(join(root, 'backend.mode'), 'utf8'), 'verify')
const fixture = JSON.parse(readFileSync(join(root, 'organization-browser-fixture.json'), 'utf8'))
const base = 'http://127.0.0.1:15173'

function response(page, path, method = 'GET') {
  return page.waitForResponse(res => new URL(res.url()).pathname.endsWith(path)
    && res.request().method() === method)
}

async function check(waiting) {
  const info = await (await waiting).json()
  assert.equal(info.code, 0, info.msg)
  return info.data
}

async function login(page, user, password) {
  await page.goto(base + '/education/org')
  await page.waitForURL(/\/login(?:\?|$)/, { waitUntil: 'domcontentloaded' })
  const visible = page.locator('input:visible')
  await page.getByPlaceholder('账号、工号或学号').and(visible).fill(user)
  await page.getByPlaceholder('请输入密码').and(visible).fill(password)
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await page.waitForURL(url => url.pathname === '/education/org')
}

async function main() {
  const browser = await chromium.launch({ channel: 'msedge', headless: true })
  try {
    const admin = await browser.newPage({ viewport: { width: 1440, height: 900 } })
    const problems = []
    admin.on('pageerror', error => problems.push(error.message))
    await login(admin, 'admin', process.env.EDU_DEPLOY_SEED_PASSWORD)
    await admin.getByRole('tab', { name: '专业', exact: true }).click()
    await admin.getByRole('button', { name: '新增专业', exact: true }).click()
    const form = admin.getByRole('dialog')
    await form.getByRole('button', { name: '保存', exact: true }).click()
    await form.getByText('请输入名称', { exact: true }).waitFor()
    const code = 'weborg-' + Date.now().toString(36)
    assert.equal(await form.getByPlaceholder('输入编号').count(), 0)
    await form.getByPlaceholder('输入名称').fill('浏览器专业 ' + code)
    await form.locator('.el-form-item').filter({ hasText: '所属学院' }).locator('.el-select__wrapper').click()
    await admin.getByRole('option', { name: fixture.collegeA, exact: true }).click()
    const created = response(admin, '/edu/org/MAJOR/create', 'POST')
    await form.getByRole('button', { name: '保存', exact: true }).click()
    await check(created)
    const createdRow = admin.getByRole('row').filter({ hasText: code })
    await createdRow.waitFor()
    assert.match(await createdRow.innerText(), /MAJ-[0-9A-F]{20}/)
    await admin.reload({ waitUntil: 'domcontentloaded' })
    await admin.getByRole('tab', { name: '专业', exact: true }).click()
    const newRow = admin.getByRole('row').filter({ hasText: code })
    await newRow.getByRole('button', { name: '详情', exact: true }).click()
    await admin.getByRole('dialog').getByText(fixture.collegeA, { exact: true }).waitFor()
    console.log('PASS browser validated and persisted a real major and rendered its college detail')

    const user = await browser.newPage({ viewport: { width: 1440, height: 900 } })
    user.on('pageerror', error => problems.push(error.message))
    await login(user, fixture.username, fixture.password)
    const allowed = user.getByRole('row').filter({ hasText: fixture.collegeA })
    const blocked = user.getByRole('row').filter({ hasText: fixture.collegeB })
    await allowed.waitFor()
    await blocked.waitFor()
    assert.equal(await blocked.getByRole('button', { name: '修改', exact: true }).count(), 0)
    assert.equal(await user.getByRole('button', { name: '新增学院', exact: true }).count(), 0)
    const counts = response(user, '/edu/org/statistics')
    await user.getByRole('button', { name: '查询范围统计', exact: true }).click()
    assert.equal((await check(counts)).COLLEGE, 1)
    await allowed.getByRole('button', { name: '修改', exact: true }).click()
    const edit = user.getByRole('dialog')
    const updatedLabel = fixture.collegeA + ' 浏览器更新'
    await edit.getByPlaceholder('输入名称').fill(updatedLabel)
    const updated = response(user, '/edu/org/COLLEGE/update', 'PUT')
    await edit.getByRole('button', { name: '保存', exact: true }).click()
    await check(updated)
    await user.reload({ waitUntil: 'domcontentloaded' })
    await user.getByText(updatedLabel, { exact: true }).waitFor()
    assert.deepEqual(problems, [])
    console.log('PASS browser shows per-action college controls, scoped statistics and persisted ordinary-user edits')
  } finally {
    await browser.close()
  }
}

main().catch(error => {
  console.error(error.message)
  process.exitCode = 1
})
