const assert = require('node:assert/strict')
const { mkdirSync, readFileSync } = require('node:fs')
const { join } = require('node:path')
const { chromium } = require('playwright')

const root = process.env.EDU_INSTANCE_DIR || 'C:/Temp/yudao-education-local'
assert.equal(readFileSync(join(root, 'backend.mode'), 'utf8'), 'verify')

;(async () => {
  const browser = await chromium.launch({ channel: 'msedge' })
  try {
    const page = await browser.newPage({ viewport: { width: 1380, height: 930 } })
    await page.goto('http://127.0.0.1:15173/courses/standard', { waitUntil: 'domcontentloaded' })
    await page.getByPlaceholder('账号、工号或学号').fill('admin')
    await page.getByPlaceholder('请输入密码').fill(process.env.EDU_DEPLOY_SEED_PASSWORD)
    await page.getByRole('button', { name: '登录', exact: true }).click()
    await page.getByRole('heading', { name: '学校标准课程', exact: true }).waitFor()
    await page.getByRole('button', { name: '新增标准课程', exact: true }).click()
    const title = '数据库原理 ' + Date.now().toString(36)
    await page.getByPlaceholder('填写标准课程名称').fill(title)
    const created = page.waitForResponse(response => response.url().endsWith('/edu/standard-courses')
      && response.request().method() === 'POST')
    await page.getByRole('button', { name: '保存', exact: true }).click()
    assert.equal((await (await created).json()).code, 0)
    const row = page.getByRole('row').filter({ hasText: title })
    await row.waitFor()
    assert.match(await row.innerText(), /STD-[0-9A-F]{20}/)
    const screenshots = process.env.EDU_SCREENSHOT_DIR
    if (screenshots) {
      mkdirSync(screenshots, { recursive: true })
      await page.locator('.el-message').last().waitFor({ state: 'hidden', timeout: 8000 })
      await page.screenshot({ path: join(screenshots, 'standard-courses.png'), animations: 'disabled' })
    }
    console.log('PASS database-driven standard courses menu, real create and automatically issued code')
  } finally { await browser.close() }
})().catch(error => { console.error(error.message); process.exitCode = 1 })
