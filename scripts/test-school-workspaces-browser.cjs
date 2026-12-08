const assert = require('node:assert/strict')
const { mkdirSync, readFileSync } = require('node:fs')
const { join } = require('node:path')
const { chromium } = require('playwright')

const root = process.env.EDU_INSTANCE_DIR || 'C:/Temp/yudao-education-local'
const mode = readFileSync(join(root, 'backend.mode'), 'utf8')
const fixture = mode === 'verify' && JSON.parse(readFileSync(join(root, 'chapters-browser-fixture.json'), 'utf8'))
const local = mode === 'local' && Object.fromEntries(readFileSync(join(root, 'local-admin.txt'), 'utf8')
  .trim().split(/\r?\n/).map(line => line.split(': ')))
const base = 'http://127.0.0.1:15173'

async function snap(page, file) {
  if (!process.env.EDU_SCREENSHOT_DIR) return
  mkdirSync(process.env.EDU_SCREENSHOT_DIR, { recursive: true })
  await page.screenshot({ path: join(process.env.EDU_SCREENSHOT_DIR, file + '.png'), animations: 'disabled' })
}
async function login(page, user, password, workspace, screenshot) {
  await page.goto(base + '/index', { waitUntil: 'domcontentloaded' })
  const form = page.locator('form.school-form')
  await form.getByRole('button', { name: '登录', exact: true }).waitFor()
  assert.equal(await form.locator('input:visible').count(), 2)
  assert.equal(await page.getByText('其他登录方式', { exact: true }).count(), 0)
  await page.locator('img[src="/edu-school-lockup.png"]').evaluate(img => img.decode())
  if (screenshot) await snap(page, screenshot)
  await form.getByPlaceholder('账号、工号或学号').fill(user)
  await form.getByPlaceholder('请输入密码').fill(password)
  const loginResponse = page.waitForResponse(response => response.url().endsWith('/system/auth/login'))
  await form.getByRole('button', { name: '登录', exact: true }).click()
  assert.equal((await (await loginResponse).json()).code, 0)
  await page.waitForURL(url => url.pathname === workspace)
}
async function pickSemester(page, name) {
  await page.locator('.term-select input:not([disabled])').waitFor()
  await page.locator('.term-select .el-select__wrapper').click()
  await page.getByRole('option').filter({ hasText: name }).click()
}

;(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true })
  try {
    if (local) {
      const page = await browser.newPage({ viewport: { width: 1400, height: 900 } })
      await login(page, local.Username, local.Password, '/index', 'school-login')
      await page.getByRole('heading', { name: '管理首页', exact: true }).waitFor()
      const standard = page.waitForResponse(response => new URL(response.url()).pathname.endsWith('/edu/standard-courses'))
      await page.goto(base + '/courses/standard', { waitUntil: 'domcontentloaded' })
      await page.getByRole('heading', { name: '学校标准课程', exact: true }).waitFor()
      assert.equal((await (await standard).json()).code, 0)
      await page.locator('button[aria-label="教学工作台"]').click()
      await page.getByRole('heading', { name: '教学工作台', exact: true }).waitFor()
      await page.getByRole('link', { name: '学习工作台', exact: true }).click()
      await page.getByRole('heading', { name: '我的学习', exact: true }).waitFor()
      console.log('PASS local school login and three workspace access')
      return
    }
    assert(fixture)
    const teacher = await browser.newPage({ viewport: { width: 1400, height: 900 } })
    await login(teacher, fixture.teacherNumber, fixture.teacherPassword, '/teaching', 'school-login')
    await pickSemester(teacher, fixture.semester)
    await teacher.getByRole('article').filter({ hasText: fixture.course }).waitFor()
    const next = fixture.semester.replace('Chapter ', 'ChapterFollow ')
    await pickSemester(teacher, next)
    await teacher.getByText('章节复用开课 ' + fixture.semester.split(' ').at(-1), { exact: true }).waitFor()
    assert.equal(await teacher.getByText('章节开课 ' + fixture.semester.split(' ').at(-1), { exact: true }).count(), 0)
    await snap(teacher, 'teaching-semester')
    await teacher.getByRole('tab', { name: '个人课程库', exact: true }).click()
    await teacher.getByRole('article').filter({ hasText: fixture.course }).waitFor()
    assert.equal(await teacher.locator('.term-select').count(), 0)

    const learner = await browser.newPage({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true })
    await login(learner, fixture.studentNumber, fixture.studentPassword, '/learning', 'school-login-mobile')
    await pickSemester(learner, fixture.semester)
    await learner.getByText(fixture.className, { exact: false }).first().waitFor()
    await snap(learner, 'learning-semester-mobile')
    await learner.locator('.term-select .el-select__wrapper').click()
    assert.equal(await learner.getByRole('option').filter({ hasText: next }).count(), 0)
    const risk = await browser.newPage({ viewport: { width: 900, height: 760 } })
    await risk.goto(base + '/login', { waitUntil: 'domcontentloaded' })
    await risk.getByPlaceholder('账号、工号或学号').fill('riskui' + Date.now().toString(36))
    await risk.getByPlaceholder('请输入密码').fill('FixtureOnly')
    for (let attempt = 0; attempt < 5; attempt++) {
      const pending = risk.waitForResponse(response => response.url().endsWith('/system/auth/login'))
      await risk.getByRole('button', { name: '登录', exact: true }).click()
      const reply = await (await pending).json()
      assert.equal(reply.code, attempt < 4 ? 1002000000 : 1002000011)
    }
    await risk.locator('.verifybox').waitFor()
    console.log('PASS school branding, username-only UI, work/student IDs, semester-specific teaching and learning, independent course library')
  } finally { await browser.close() }
})().catch(error => { console.error(error.message); process.exitCode = 1 })
