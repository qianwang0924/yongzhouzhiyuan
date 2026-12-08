const assert = require('node:assert/strict')
const { mkdirSync, readFileSync } = require('node:fs')
const { join } = require('node:path')
const { chromium } = require('playwright')

const root = process.env.EDU_INSTANCE_DIR || 'C:/Temp/yudao-education-local'
assert.equal(readFileSync(join(root, 'backend.mode'), 'utf8'), 'verify')
const fixture = JSON.parse(readFileSync(join(root, 'chapters-browser-fixture.json'), 'utf8'))

async function login(page, username, password, workspace) {
  await page.goto('http://127.0.0.1:15173/index', { waitUntil: 'domcontentloaded' })
  await page.waitForURL(/\/login(?:\?|$)/)
  const visible = page.locator('input:visible')
  await page.getByPlaceholder('账号、工号或学号').and(visible).fill(username)
  await page.getByPlaceholder('请输入密码').and(visible).fill(password)
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await page.waitForURL(target => target.pathname === workspace)
}

async function capture(page, file) {
  if (!process.env.EDU_SCREENSHOT_DIR) return
  mkdirSync(process.env.EDU_SCREENSHOT_DIR, { recursive: true })
  await page.locator('.el-message').last().waitFor({ state: 'hidden', timeout: 8000 })
  await page.screenshot({ path: join(process.env.EDU_SCREENSHOT_DIR, file + '.png'), animations: 'disabled' })
}

;(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true })
  try {
    const teacher = await browser.newPage({ viewport: { width: 1390, height: 950 } })
    const failures = []
    teacher.on('pageerror', error => failures.push(error.message))
    await login(teacher, fixture.teacher, fixture.teacherPassword, '/teaching')
    await teacher.getByRole('tab', { name: '个人课程库', exact: true }).click()
    await teacher.getByRole('article').filter({ hasText: fixture.course })
      .getByRole('button', { name: '详情', exact: true }).click()
    await teacher.getByRole('tab', { name: '课程公告', exact: true }).click()
    await teacher.getByRole('button', { name: '新建公告', exact: true }).click()
    const title = '下次课程通知 ' + Date.now().toString(36)
    const body = '请在上课前完成第一章的预习。'
    await teacher.getByPlaceholder('输入公告标题').fill(title)
    await teacher.getByPlaceholder('输入公告正文').fill(body)
    await teacher.locator('label.el-checkbox').filter({ hasText: '置顶显示' }).click()
    await teacher.getByRole('button', { name: '保存草稿', exact: true }).click()
    const row = teacher.getByRole('row').filter({ hasText: title })
    await row.getByRole('button', { name: '发布', exact: true }).click()
    const publish = teacher.getByRole('button', { name: '确认发布', exact: true })
      .locator('xpath=ancestor::*[@role="dialog"][1]')
    await publish.locator('.el-select__wrapper').click()
    await teacher.getByRole('option').filter({ hasText: fixture.className }).click()
    await publish.getByRole('button', { name: '确认发布', exact: true }).click()
    await row.getByText('第 1 版', { exact: true }).waitFor()

    const learner = await browser.newPage({ viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true })
    learner.on('pageerror', error => failures.push(error.message))
    await login(learner, fixture.student, fixture.studentPassword, '/learning')
    await learner.locator('.term-select input:not([disabled])').waitFor()
    await learner.locator('.term-select .el-select__wrapper').click()
    await learner.getByRole('option').filter({ hasText: fixture.semester }).click()
    await learner.getByRole('article').filter({ hasText: fixture.course })
      .getByRole('button', { name: '课程公告', exact: true }).click()
    const notice = learner.getByRole('button', { name: new RegExp(title) })
    await notice.getByText('置顶', { exact: true }).waitFor()
    await notice.getByText('未读', { exact: true }).waitFor()
    await capture(learner, 'announcements-mobile')
    await notice.click()
    await learner.getByText(body, { exact: true }).waitFor()
    await learner.getByRole('button', { name: '返回公告列表', exact: true }).click()
    await notice.waitFor()
    assert.equal(await notice.getByText('未读', { exact: true }).count(), 0)

    await row.getByRole('button', { name: '阅读情况', exact: true }).click()
    const statistics = teacher.getByText('公告阅读情况', { exact: true })
      .locator('xpath=ancestor::*[@role="dialog"][1]')
    await statistics.locator('.el-select__wrapper').click()
    await teacher.getByRole('option').filter({ hasText: fixture.className }).click()
    await statistics.getByText('1 / 1 人', { exact: true }).waitFor()
    assert.deepEqual(failures, [])
    console.log('PASS teacher draft and pin, class publication, mobile read and real receipt statistics')
  } finally { await browser.close() }
})().catch(error => { console.error(error.message); process.exitCode = 1 })
