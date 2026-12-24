const fs = require('fs')
const path = require('path')
const acorn = require('acorn')

const outputDir = path.resolve(process.argv[2] || 'unpackage/dist/build/mp-weixin-test')
const failures = []

function checkStyleBindings(source, filename) {
  // 旧 uni-app 编译器会将条件对象样式原样留在 WXML 中；JS 合法，微信的 style 绑定却会拒绝。
  for (const attribute of source.matchAll(/(?:^|\s)style="([^"]*)"/g)) {
    for (const binding of attribute[1].matchAll(/\{\{([\s\S]*?)\}\}/g)) {
      try {
        const expression = acorn.parseExpressionAt(binding[1], 0, { ecmaVersion: 2019 })
        const hasObject = node => node && typeof node === 'object' &&
          (node.type === 'ObjectExpression' || Object.keys(node).some(key =>
            Array.isArray(node[key]) ? node[key].some(hasObject) : hasObject(node[key])))
        if (hasObject(expression)) failures.push(`${filename}: style 绑定包含未转换的对象表达式，请改用 class 或字符串样式`)
      } catch (error) {
        failures.push(`${filename}: style 绑定语法错误: ${error.message}`)
      }
    }
  }
}

function visit(directory) {
  fs.readdirSync(directory, { withFileTypes: true }).forEach(entry => {
    const entryPath = path.join(directory, entry.name)
    if (entry.isDirectory()) {
      visit(entryPath)
      return
    }
    if (!entry.isFile()) return
    if (path.extname(entry.name) === '.wxml') {
      checkStyleBindings(fs.readFileSync(entryPath, 'utf8'), path.relative(outputDir, entryPath))
      return
    }
    if (path.extname(entry.name) !== '.js') return

    try {
      acorn.parse(fs.readFileSync(entryPath, 'utf8'), {
        ecmaVersion: 2019,
        sourceType: 'script',
        allowHashBang: true
      })
    } catch (error) {
      failures.push(`${path.relative(outputDir, entryPath)}:${error.loc.line}:${error.loc.column} ${error.message}`)
    }
  })
}

if (!fs.existsSync(outputDir)) {
  console.error(`微信小程序构建目录不存在: ${outputDir}`)
  process.exit(1)
}

visit(outputDir)

if (failures.length) {
  console.error('微信小程序产物包含不兼容的 JavaScript 或 WXML 样式绑定:')
  failures.forEach(failure => console.error(`- ${failure}`))
  process.exit(1)
}

console.log(`微信小程序语法兼容性检查通过: ${outputDir}`)
