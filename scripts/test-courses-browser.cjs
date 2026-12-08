const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const { join } = require('node:path')
const { chromium } = require('playwright')

const root = process.env.EDU_INSTANCE_DIR || 'C:/Temp/yudao-education-local'
assert.equal(readFileSync(join(root, 'backend.mode'), 'utf8'), 'verify')
const fixture = JSON.parse(readFileSync(join(root, 'course-browser-fixture.json'), 'utf8'))
const base = 'http://127.0.0.1:15173'

async function login(page, path, user, password) {
  await page.goto(base + path, { waitUntil: 'domcontentloaded' })
  await page.waitForURL(/\/login(?:\?|$)/)
  const visible = page.locator('input:visible')
  await page.getByPlaceholder('账号、工号或学号').and(visible).fill(user)
  await page.getByPlaceholder('请输入密码').and(visible).fill(password)
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await page.waitForURL(url => url.pathname === path)
}

;(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true })
  try {
    const admin = await browser.newPage({ viewport: { width: 1360, height: 880 } })
    const overview = admin.waitForResponse(r => r.url().endsWith('/edu/management/overview'))
    await login(admin, '/index', 'admin', process.env.EDU_DEPLOY_SEED_PASSWORD)
    const summary = (await (await overview).json()).data
    assert.ok(summary.organizations.COLLEGE > 0 && summary.courses.total > 0)
    await admin.getByRole('heading', { name: '管理首页', exact: true }).waitFor()
    await admin.getByRole('heading', { name: '教学概览', exact: true }).waitFor()
    assert.match(await admin.title(), /智慧教学管理平台/)
    assert.equal(await admin.getByText('MALL 商城系统', { exact: true }).isVisible(), false)
    await admin.goto(base + '/platform-settings/brand', { waitUntil: 'domcontentloaded' })
    await admin.getByRole('button', { name: '保存品牌', exact: true }).waitFor()
    await admin.goto(base + '/system/role', { waitUntil: 'domcontentloaded' })
    await admin.getByRole('button', { name: '新增', exact: true }).waitFor()
    await admin.goto(base + '/system/dict', { waitUntil: 'domcontentloaded' })
    await admin.getByText('字典名称', { exact: true }).first().waitFor()
    console.log('PASS branded management home, real totals, hidden optional menus, brand page, native roles and moved dictionaries')

    const teacher = await browser.newPage({ viewport: { width: 1060, height: 860 } })
    await login(teacher, '/teaching', fixture.username, fixture.password)
    await teacher.getByRole('heading', { name: '我的课程', exact: true }).waitFor()
    await teacher.getByRole('heading', { name: fixture.course, exact: true }).waitFor()
    assert.equal(await teacher.getByText('用户与权限', { exact: true }).isVisible(), false)
    await teacher.getByRole('button', { name: '创建课程', exact: true }).click()
    const form = teacher.getByRole('dialog')
    const code = 'browser-' + Date.now().toString(36)
    assert.equal(await form.getByPlaceholder('输入课程编号').count(), 0)
    await form.getByPlaceholder('输入课程名称').fill('浏览器新建课程 ' + code)
    await form.locator('.el-form-item').filter({ hasText: '所属学院' }).locator('.el-select__wrapper').click()
    await teacher.getByRole('option', { name: fixture.college, exact: true }).click()
    const saved = teacher.waitForResponse(res => new URL(res.url()).pathname.endsWith('/edu/courses') && res.request().method() === 'POST')
    await form.getByRole('button', { name: '保存', exact: true }).click()
    const savedResponse = await saved
    assert.equal((await savedResponse.json()).code, 0)
    assert.equal(savedResponse.request().postDataJSON().code, undefined)
    await teacher.getByRole('heading', { name: '浏览器新建课程 ' + code, exact: true }).waitFor()
    const card = teacher.getByRole('article').filter({ hasText: code })
    await card.getByRole('button', { name: '详情', exact: true }).click()
    await teacher.getByRole('heading', { name: '课程团队', exact: true }).waitFor()
    console.log('PASS authorized independent teaching workspace, live course cards, creation and course context')
  } finally { await browser.close() }
})().catch(error => { console.error(error.message); process.exitCode = 1 })
