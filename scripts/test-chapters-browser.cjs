const assert = require('node:assert/strict')
const { mkdirSync, readFileSync } = require('node:fs')
const { join } = require('node:path')
const { chromium } = require('playwright')

const root = process.env.EDU_INSTANCE_DIR || 'C:/Temp/yudao-education-local'
assert.equal(readFileSync(join(root, 'backend.mode'), 'utf8'), 'verify')
const fixture = JSON.parse(readFileSync(join(root, 'chapters-browser-fixture.json'), 'utf8'))
const base = 'http://127.0.0.1:15173'

async function login(page, username, password, workspace) {
  await page.goto(base + '/index', { waitUntil: 'domcontentloaded' })
  await page.waitForURL(/\/login(?:\?|$)/)
  const visible = page.locator('input:visible')
  await page.getByPlaceholder('账号、工号或学号').and(visible).fill(username)
  await page.getByPlaceholder('请输入密码').and(visible).fill(password)
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await page.waitForURL(target => target.pathname === workspace)
}

async function capture(page, name) {
  const directory = process.env.EDU_SCREENSHOT_DIR
  if (!directory) return
  mkdirSync(directory, { recursive: true })
  await page.locator('.el-message').last().waitFor({ state: 'hidden', timeout: 8000 })
  await page.screenshot({ path: join(directory, name + '.png'), animations: 'disabled' })
}

;(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true })
  try {
    const teacher = await browser.newPage({ viewport: { width: 1400, height: 960 } })
    const errors = []
    teacher.on('pageerror', error => errors.push(error.message))
    await login(teacher, fixture.teacher, fixture.teacherPassword, '/teaching')
    await teacher.getByRole('tab', { name: '个人课程库', exact: true }).click()
    await teacher.getByRole('article').filter({ hasText: fixture.course }).getByRole('button', { name: '详情', exact: true }).click()
    await teacher.getByRole('tab', { name: '课程章节', exact: true }).click()
    const title = '浏览器章节 ' + Date.now().toString(36)
    await teacher.getByRole('button', { name: '新建章节', exact: true }).click()
    await teacher.getByPlaceholder('请输入章节标题').fill(title)
    await teacher.getByRole('button', { name: '添加内容块', exact: true }).click()
    const rich = teacher.locator('[contenteditable=true]').last()
    await rich.fill('从课程目录进入本节，按指导完成操作。')
    await teacher.getByRole('button', { name: '保存草稿', exact: true }).click()
    await teacher.getByRole('button', { name: '学生视角预览', exact: true }).waitFor()
    await teacher.getByRole('heading', { name: '章节目录', exact: true }).scrollIntoViewIfNeeded()
    await capture(teacher, 'chapter-editor')
    await teacher.getByRole('button', { name: '发布', exact: true }).click()
    const publish = teacher.getByRole('button', { name: '确认发布', exact: true })
      .locator('xpath=ancestor::*[@role="dialog"][1]')
    await publish.locator('.el-select__wrapper').click()
    await teacher.getByRole('option').filter({ hasText: fixture.className }).click()
    await publish.getByRole('button', { name: '确认发布', exact: true }).click()
    await teacher.getByText('章节已发布', { exact: true }).waitFor()

    const learner = await browser.newPage({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true })
    learner.on('pageerror', error => errors.push(error.message))
    await login(learner, fixture.student, fixture.studentPassword, '/learning')
    await learner.locator('.term-select input:not([disabled])').waitFor()
    await learner.locator('.term-select .el-select__wrapper').click()
    await learner.getByRole('option').filter({ hasText: fixture.semester }).click()
    const card = learner.getByRole('article').filter({ hasText: fixture.course })
    await card.getByRole('button', { name: '进入学习', exact: true }).click()
    await learner.getByRole('heading', { name: title, exact: true }).waitFor()
    await learner.getByText('从课程目录进入本节，按指导完成操作。', { exact: true }).waitFor()
    await learner.getByRole('button', { name: '标记完成', exact: true }).click()
    await learner.getByText('1 / 1 节', { exact: true }).waitFor()
    assert.equal(await learner.locator('.study-layout').evaluate(el => el.scrollWidth <= el.clientWidth), true)
    await capture(learner, 'chapter-learning-mobile')
    await learner.getByRole('button', { name: '返回课程', exact: true }).click()
    await card.getByRole('button', { name: '进入学习', exact: true }).click()
    await learner.getByText('1 / 1 节', { exact: true }).waitFor()

    await teacher.getByRole('button', { name: '学习记录', exact: true }).click()
    await teacher.locator('.chapter-progress-selector .el-select__wrapper').click()
    await teacher.getByRole('option').filter({ hasText: fixture.className }).click()
    await teacher.getByRole('row').filter({ hasText: title }).waitFor()
    assert.deepEqual(errors, [])
    console.log('PASS rich-text editing, class publication, 390px learning, completion persistence and teacher record view')
  } finally { await browser.close() }
})().catch(error => { console.error(error.message); process.exitCode = 1 })
