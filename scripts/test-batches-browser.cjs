const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const { join } = require('node:path')
const { chromium } = require('playwright')

const root = process.env.EDU_INSTANCE_DIR || 'C:/Temp/yudao-education-local'
const base = 'http://127.0.0.1:15173'
assert.equal(readFileSync(join(root, 'backend.mode'), 'utf8'), 'verify')
const fixture = JSON.parse(readFileSync(join(root, 'batch-browser-fixture.json'), 'utf8'))

async function check(waiting) {
  const body = await (await waiting).json()
  assert.equal(body.code, 0, body.msg)
  return body.data
}

function response(page, path, method = 'GET') {
  return page.waitForResponse(res => new URL(res.url()).pathname.endsWith(path)
    && res.request().method() === method)
}

async function pick(page, label, name, exact = true) {
  const item = page.locator('.el-form-item').filter({ hasText: label })
  await item.locator('.el-select__wrapper').click()
  await page.getByRole('option', { name, exact }).click()
}

async function verifyDownload(event) {
  const download = await event
  assert.ok(download.suggestedFilename().endsWith('.xlsx'))
  assert.equal(readFileSync(await download.path()).subarray(0, 4).toString('hex'), '504b0304')
}

async function main() {
  const browser = await chromium.launch({ channel: 'msedge', headless: true })
  const errors = []
  try {
    const page = await browser.newPage({ acceptDownloads: true, viewport: { width: 1280, height: 800 } })
    page.on('pageerror', error => errors.push(error.message))
    await page.goto(base + '/education/batches', { waitUntil: 'domcontentloaded' })
    await page.waitForURL(/\/login(?:\?|$)/, { waitUntil: 'domcontentloaded' })
    const visible = page.locator('input:visible')
    await page.getByPlaceholder('账号、工号或学号').and(visible).fill(fixture.username)
    await page.getByPlaceholder('请输入密码').and(visible).fill(fixture.password)
    await page.getByRole('button', { name: '登录', exact: true }).click()
    await page.waitForURL(url => url.pathname === '/education/batches')
    await page.getByText('学生', { exact: true }).click()
    const template = page.waitForEvent('download')
    await page.getByRole('button', { name: '下载 XLSX 模板', exact: true }).click()
    await verifyDownload(template)
    await pick(page, '目标学院', fixture.college)
    await pick(page, '行政班', fixture.adminClass, false)
    assert.equal(await page.getByText('为缺少账号的学生创建系统账号', { exact: true }).count(), 0)
    await page.getByLabel('XLSX 文件').and(page.locator('input[type="file"]')).setInputFiles(fixture.file)
    const preview = response(page, '/edu/batches/STUDENT/validate', 'POST')
    await page.getByRole('button', { name: '上传并预检', exact: true }).click()
    const previewData = await check(preview)
    assert.equal(previewData.status, 'READY')
    const dialog = page.getByRole('dialog')
    await dialog.getByText('预检通过', { exact: true }).waitFor()
    const commit = response(page, '/edu/batches/commit', 'POST')
    await dialog.getByRole('button', { name: '确认整批导入', exact: true }).click()
    assert.equal((await check(commit)).status, 'APPLIED')
    await dialog.getByText('已导入', { exact: true }).waitFor()
    await dialog.locator('footer').getByRole('button', { name: '关闭', exact: true }).click()
    await dialog.waitFor({ state: 'hidden' })

    await page.getByRole('tab', { name: '我的批次', exact: true }).click()
    await page.getByRole('row').filter({ hasText: '已导入' }).getByText(String(previewData.id), { exact: true }).waitFor()
    await page.getByRole('tab', { name: '导出基础数据', exact: true }).click()
    await pick(page, '数据类型', '学生档案')
    await page.getByPlaceholder('输入工号或学号').fill(fixture.code)
    const exported = page.waitForEvent('download')
    await page.getByRole('button', { name: '导出 XLSX', exact: true }).click()
    await verifyDownload(exported)
    assert.deepEqual(errors, [])
    console.log('PASS browser downloaded an XLSX template, uploaded a workbook, confirmed a real batch, and downloaded the scoped export')
  } finally {
    await browser.close()
  }
}

main().catch(error => {
  console.error(error.message)
  process.exitCode = 1
})
