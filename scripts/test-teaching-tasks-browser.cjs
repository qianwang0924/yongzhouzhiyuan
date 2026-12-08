const assert = require('node:assert/strict')
const { mkdirSync, readFileSync } = require('node:fs')
const { join } = require('node:path')
const { chromium } = require('playwright')

const root = process.env.EDU_INSTANCE_DIR || 'C:/Temp/yudao-education-local'
assert.equal(readFileSync(join(root, 'backend.mode'), 'utf8'), 'verify')
const data = JSON.parse(readFileSync(join(root, 'teaching-task-browser-fixture.json'), 'utf8'))
const screens = process.env.EDU_SCREENSHOT_DIR

async function choose(page, container, control, value) {
  const select = container.getByRole('combobox', { name: control, exact: true })
  await select.locator('xpath=ancestor::div[contains(@class,"el-select__wrapper")][1]').click()
  await select.fill(value)
  await page.getByRole('option').filter({ hasText: value }).click()
}
async function screenshot(page, filename) {
  if (!screens) return
  mkdirSync(screens, { recursive: true })
  await page.mouse.move(15, 17)
  await page.locator('.el-message').last().waitFor({ state: 'hidden', timeout: 8000 })
  await page.screenshot({ path: join(screens, filename), animations: 'disabled' })
}

;(async () => {
  const browser = await chromium.launch({ channel: 'msedge' })
  try {
    const page = await browser.newPage({ viewport: { width: 1440, height: 940 }, acceptDownloads: true })
    await page.goto('http://127.0.0.1:15173/courses/semester-tasks', { waitUntil: 'domcontentloaded' })
    await page.getByPlaceholder('账号、工号或学号').fill('admin')
    await page.getByPlaceholder('请输入密码').fill(process.env.EDU_DEPLOY_SEED_PASSWORD)
    await page.getByRole('button', { name: '登录', exact: true }).click()
    await page.getByRole('heading', { name: '学期教学任务', exact: true }).waitFor()

    const listing = page.locator('main.edu-page')
    await choose(page, listing, '学期', data.term)
    await page.getByRole('button', { name: '查询', exact: true }).click()
    await page.getByRole('button', { name: '新增教学任务' }).click()
    const create = page.getByRole('dialog', { name: '新增教学任务' })
    await choose(page, create, '查找标准课程', data.course)
    await choose(page, create, '查找学院或教研室', data.office)
    await choose(page, create, '查找行政班', data.className)
    await choose(page, create, '先选择负责组织，再按姓名或工号搜索', data.staff)
    await create.getByRole('spinbutton').nth(0).fill('4')
    await create.getByRole('spinbutton').nth(1).fill('48')
    await create.getByRole('textbox', { name: '备注' }).fill('经浏览器维护任课教师和计划课时')
    await create.getByRole('heading', { name: '新增教学任务' }).waitFor()
    await screenshot(page, 'semester-task-editor.png')

    const created = page.waitForResponse(response => response.url().endsWith('/edu/teaching-tasks')
      && response.request().method() === 'POST')
    await create.getByRole('button', { name: '保存', exact: true }).click()
    assert.equal((await (await created).json()).code, 0)
    const row = page.getByRole('row').filter({ hasText: data.course })
    await row.waitFor()
    assert.match(await row.innerText(), /PLAN-[0-9A-F]{20}/)

    await row.getByRole('button', { name: '送审', exact: true }).click()
    await page.getByRole('button', { name: '确定', exact: true }).click()
    await row.getByRole('button', { name: '审核', exact: true }).click()
    const detail = page.getByRole('dialog', { name: '教学任务详情' })
    await detail.getByText('提交审核 · 第 2 版').waitFor()
    const snapshot = detail.locator('details').first()
    await snapshot.getByText('查看任务快照', { exact: true }).click()
    await snapshot.getByText('经浏览器维护任课教师和计划课时', { exact: true }).waitFor()
    await screenshot(page, 'semester-task-review.png')
    await detail.getByRole('button', { name: '通过审核' }).click()
    await page.getByRole('button', { name: '确定', exact: true }).click()
    await row.getByText('已审核', { exact: true }).waitFor()
    await screenshot(page, 'semester-tasks.png')

    const exported = page.waitForEvent('download')
    await page.getByRole('button', { name: '导出 Excel', exact: true }).click()
    assert.equal((await exported).suggestedFilename(), '学期教学任务.xlsx')
    console.log('PASS semester teaching task list, drawer, actual assignment, approval, and Excel download')
  } finally { await browser.close() }
})().catch(error => { console.error(error.message); process.exitCode = 1 })
