/**
 * Node 22+ removed util.isArray / util.isRegExp.
 * Old uni-app dependency postcss-urlrewrite still calls them.
 */
const fs = require('fs')
const path = require('path')

const target = path.join(
  __dirname,
  '..',
  'node_modules',
  'postcss-urlrewrite',
  'lib',
  'urlrewrite.js'
)

if (!fs.existsSync(target)) {
  console.warn('[patch-postcss-urlrewrite] skip: file not found')
  process.exit(0)
}

const marker = 'Node 22+ removed util.isArray'
let source = fs.readFileSync(target, 'utf8')
if (source.includes(marker)) {
  console.log('[patch-postcss-urlrewrite] already patched')
  process.exit(0)
}

const needle = "var util    = require( 'util' );"
const insert = `${needle}
// Node 22+ removed util.isArray / util.isRegExp
if (typeof util.isArray !== 'function') { util.isArray = Array.isArray; }
if (typeof util.isRegExp !== 'function') { util.isRegExp = function (v) { return Object.prototype.toString.call(v) === '[object RegExp]'; }; }`

if (!source.includes(needle)) {
  console.warn('[patch-postcss-urlrewrite] unexpected file content, skip')
  process.exit(0)
}

fs.writeFileSync(target, source.replace(needle, insert), 'utf8')
console.log('[patch-postcss-urlrewrite] patched OK')
