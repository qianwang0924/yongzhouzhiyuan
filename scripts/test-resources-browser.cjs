const assert = require('node:assert/strict')
const { mkdirSync, readFileSync } = require('node:fs')
const { join } = require('node:path')
const { chromium } = require('playwright')

const root = process.env.EDU_INSTANCE_DIR || 'C:/Temp/yudao-education-local'
assert.equal(readFileSync(join(root, 'backend.mode'), 'utf8'), 'verify')
const fixture = JSON.parse(readFileSync(join(root, 'resources-browser-fixture.json'), 'utf8'))
const base = 'http://127.0.0.1:15173'
const screenshotDir = process.env.EDU_SCREENSHOT_DIR

function samplePdf() {
  const text = 'BT /F1 18 Tf 36 160 Td (Teaching resource preview) Tj ET\n'
  const objects = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 320 240] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
    `<< /Length ${text.length} >>\nstream\n${text}endstream`
  ]
  let file = '%PDF-1.4\n'
  const offsets = []
  objects.forEach((object, index) => {
    offsets.push(file.length)
    file += `${index + 1} 0 obj\n${object}\nendobj\n`
  })
  const index = file.length
  file += `xref\n0 ${offsets.length + 1}\n0000000000 65535 f \n`
  offsets.forEach(offset => { file += `${String(offset).padStart(10, '0')} 00000 n \n` })
  file += `trailer\n<< /Size ${offsets.length + 1} /Root 1 0 R >>\nstartxref\n${index}\n%%EOF\n`
  return Buffer.from(file)
}

async function capture(page, name) {
  if (!screenshotDir) return
  mkdirSync(screenshotDir, { recursive: true })
  await page.locator('.el-message').last().waitFor({ state: 'hidden', timeout: 8000 })
  await page.screenshot({ path: join(screenshotDir, name + '.png'), animations: 'disabled' })
}

;(async () => {
  const browser = await chromium.launch({ channel: 'msedge', headless: true })
  try {
    const page = await browser.newPage({ viewport: { width: 1400, height: 925 } })
    const errors = []
    page.on('pageerror', error => errors.push(error.message))
    await page.goto(base + '/index', { waitUntil: 'domcontentloaded' })
    await page.waitForURL(/\/login(?:\?|$)/)
    const visible = page.locator('input:visible')
    await page.getByPlaceholder('账号、工号或学号').and(visible).fill(fixture.teacher)
    await page.getByPlaceholder('请输入密码').and(visible).fill(fixture.password)
    await page.getByRole('button', { name: '登录', exact: true }).click()
    await page.waitForURL(/\/teaching$/)
    await page.getByRole('tab', { name: '个人资源库', exact: true }).click()
    const library = page.getByRole('region', { name: '教学资源库' })
    const folder = '浏览器验收资料 ' + Date.now().toString(36)
    const filename = 'browser-example-' + Date.now().toString(36) + '.txt'
    const value = 'Knowledge check from the private teaching library\n'
    await library.getByRole('button', { name: '新建文件夹', exact: true }).click()
    const create = page.getByRole('button', { name: '保存', exact: true })
      .locator('xpath=ancestor::*[@role="dialog"][1]')
    await create.getByRole('textbox').fill(folder)
    await create.getByRole('button', { name: '保存', exact: true }).click()
    await library.getByRole('button', { name: folder, exact: true }).click()
    await library.locator('input[type=file]').setInputFiles({
      name: filename, mimeType: 'text/plain', buffer: Buffer.from(value)
    })
    await library.getByRole('button', { name: new RegExp(filename) }).click()
    const preview = page.getByRole('button', { name: '下载文件', exact: true })
      .locator('xpath=ancestor::*[@role="dialog"][1]')
    await preview.getByText(value.trim(), { exact: true }).waitFor()
    const ready = page.waitForEvent('download')
    await preview.getByRole('button', { name: '下载文件', exact: true }).click()
    assert.equal((await ready).suggestedFilename(), filename)
    await capture(page, 'resource-preview')
    await preview.getByRole('button', { name: '关闭', exact: true }).click()
    const pdfName = filename.replace('.txt', '.pdf')
    await library.locator('input[type=file]').setInputFiles({ name: pdfName, mimeType: 'application/pdf', buffer: samplePdf() })
    await library.getByRole('button', { name: new RegExp(pdfName) }).click()
    const pdf = preview.frameLocator('iframe[title="PDF 预览"]')
    await pdf.locator('embed[type="application/pdf"]').waitFor({ state: 'attached' })
    await capture(page, 'pdf-preview')
    await preview.getByRole('button', { name: '关闭', exact: true }).click()
    await library.getByRole('button', { name: '网格', exact: true }).click()
    await library.locator('.resource-entries.grid').getByRole('button', { name: new RegExp(filename) }).waitFor()
    await capture(page, 'personal-resource-library')

    await page.getByRole('tab', { name: '个人课程库', exact: true }).click()
    await page.getByRole('article').filter({ hasText: fixture.course }).getByRole('button', { name: '详情', exact: true }).click()
    await page.getByRole('tab', { name: '课程资源', exact: true }).click()
    await library.getByRole('button', { name: '引用个人文件', exact: true }).click()
    const picker = page.getByRole('button', { name: '引用到当前目录', exact: true })
      .locator('xpath=ancestor::*[@role="dialog"][1]')
    await picker.getByPlaceholder('搜索个人文件').fill(filename)
    await picker.getByRole('button', { name: '搜索', exact: true }).click()
    await picker.locator('li').filter({ hasText: filename }).locator('label.el-checkbox').click()
    await picker.getByRole('button', { name: '引用到当前目录', exact: true }).click()
    await library.getByRole('button', { name: new RegExp(filename) }).waitFor()
    await capture(page, 'course-resource-library')
    assert.deepEqual(errors, [])
    console.log('PASS personal folders, real upload, text and PDF preview, binary download, grid and authorized course reference in Edge')
  } finally { await browser.close() }
})().catch(error => { console.error(error.message); process.exitCode = 1 })
