/**
 * 协议文案防漂移核对（需求「H5 多一个协议弹窗和勾选」）
 *
 * 唯一来源 = subpages/agreement/*.vue 两个协议页的模板。
 * utils/agreement-content.js 是由它们生成的派生产物（H5 协议弹窗的数据源）。
 * 本脚本重新生成一遍并与仓库里的文件逐字节比对：
 *   - 一致：说明弹窗展示的文案就是协议页当前文案（没有第二份会漂移的文案）
 *   - 不一致：说明协议页改了文案但没重跑 node scripts/gen-agreement-content.js
 *
 * 用法：node scripts/check-agreement-content-sync.js
 */
const fs = require('fs')
const path = require('path')
const { buildContent, renderModule, OUT_FILE } = require('./gen-agreement-content.js')

const expected = renderModule(buildContent())

if (!fs.existsSync(OUT_FILE)) {
  console.error(`缺少生成产物: ${path.relative(process.cwd(), OUT_FILE)}`)
  console.error('请先执行: node scripts/gen-agreement-content.js')
  process.exit(1)
}

const actual = fs.readFileSync(OUT_FILE, 'utf8').replace(/\r\n/g, '\n')
const normalized = expected.replace(/\r\n/g, '\n')

if (actual !== normalized) {
  console.error('协议文案不同步：utils/agreement-content.js 与 subpages/agreement/*.vue 不一致')
  console.error('原因：协议页文案被改过，但生成产物没有重新生成（会出现弹窗文案漂移）。')
  console.error('处理：node scripts/gen-agreement-content.js 之后重新提交/构建。')

  const actualLines = actual.split('\n')
  const expectedLines = normalized.split('\n')
  const max = Math.max(actualLines.length, expectedLines.length)
  let shown = 0
  for (let i = 0; i < max && shown < 10; i++) {
    if (actualLines[i] !== expectedLines[i]) {
      console.error(`  第 ${i + 1} 行:`)
      console.error(`    产物: ${JSON.stringify(actualLines[i])}`)
      console.error(`    期望: ${JSON.stringify(expectedLines[i])}`)
      shown++
    }
  }
  process.exit(1)
}

const content = buildContent()
const stats = Object.keys(content).map(key => {
  const doc = content[key]
  const blocks = doc.sections.reduce((sum, section) => sum + section.blocks.length, 0)
  return `${key}: ${doc.sections.length} 节 / ${blocks} 段`
})

console.log('协议文案同步检查通过（弹窗文案 == 协议页文案）')
stats.forEach(line => console.log(`  - ${line}`))
