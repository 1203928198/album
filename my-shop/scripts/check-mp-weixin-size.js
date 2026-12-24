const fs = require('fs')
const path = require('path')

const outputDir = path.resolve(process.argv[2] || 'unpackage/dist/build/mp-weixin-test')
const appFile = path.join(outputDir, 'app.json')
const limit = 2 * 1024 * 1024
if (!fs.existsSync(appFile)) {
  console.error(`微信小程序构建目录不存在或不完整: ${outputDir}`)
  process.exit(1)
}
const app = JSON.parse(fs.readFileSync(appFile, 'utf8'))
const packages = (app.subPackages || app.subpackages || []).map(pkg => ({
  root: pkg.root.replace(/\\/g, '/').replace(/\/$/, '') + '/',
  bytes: 0,
  files: []
})).sort((a, b) => b.root.length - a.root.length)
const main = { root: '主包', bytes: 0, files: [] }
function visit(directory) {
  for (const entry of fs.readdirSync(directory, { withFileTypes: true })) {
    const absolute = path.join(directory, entry.name)
    if (entry.isDirectory()) {
      visit(absolute)
    } else if (entry.isFile()) {
      const file = path.relative(outputDir, absolute).replace(/\\/g, '/')
      const target = packages.find(pkg => file.startsWith(pkg.root)) || main
      const bytes = fs.statSync(absolute).size
      target.bytes += bytes
      target.files.push({ file, bytes })
    }
  }
}
visit(outputDir)
// Count every generated file conservatively, before Devtools-specific exclusions.
const failures = [main, ...packages].filter(pkg => pkg.bytes > limit)
console.log(`主包: ${(main.bytes / 1024).toFixed(1)} KiB / 2048 KiB，剩余 ${((limit - main.bytes) / 1024).toFixed(1)} KiB`)
console.log(`分包: ${packages.length} 个，最大 ${(Math.max(0, ...packages.map(pkg => pkg.bytes)) / 1024).toFixed(1)} KiB`)
for (const pkg of failures) {
  console.error(`包体积超限: ${pkg.root} (${(pkg.bytes / 1024).toFixed(1)} KiB)`)
  pkg.files.sort((a, b) => b.bytes - a.bytes).slice(0, 8).forEach(file => {
    console.error(`  ${(file.bytes / 1024).toFixed(1)} KiB ${file.file}`)
  })
}
if (failures.length) process.exit(1)
console.log('微信小程序主包及所有分包体积检查通过')
