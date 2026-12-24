#!/usr/bin/env node
// 构建后脚本：往 H5 产物的 index.html 注入 uni-h5 全局样式 link。
// 根因：本项目构建产物虽生成了 static/index.css（uni-h5 组件级样式），
// 但 html-webpack-plugin 未将其注入 index.html，导致所有基础组件默认样式缺失。
// 用法：构建 H5 后执行 node scripts/inject-uni-css.js [产物目录]
const fs = require('fs')
const path = require('path')

const outputArg = process.argv[2]
const outDir = outputArg
  ? path.resolve(process.cwd(), outputArg)
  : (process.env.UNI_OUTPUT_DIR || path.resolve(__dirname, '../unpackage/dist/build/h5'))
const htmlPath = path.join(outDir, 'index.html')

if (!fs.existsSync(htmlPath)) {
  console.error('[inject-uni-css] 未找到 index.html:', htmlPath)
  process.exit(1)
}

let html = fs.readFileSync(htmlPath, 'utf8')
const cssLink = '<link href="/static/index.css" rel="stylesheet">'

if (html.includes(cssLink)) {
  console.log('[inject-uni-css] index.html 已包含 css link，跳过')
  process.exit(0)
}

// 在 </head> 前注入
if (!/<\/head>/.test(html)) {
  console.error('[inject-uni-css] index.html 缺少 </head>，中止')
  process.exit(1)
}

html = html.replace('</head>', cssLink + '</head>')
fs.writeFileSync(htmlPath, html)
console.log('[inject-uni-css] 已注入:', cssLink)
