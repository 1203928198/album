/**
 * 协议文案提取/生成器（需求「H5 多一个协议弹窗和勾选」）
 *
 * 目的：H5 协议弹窗要在弹窗内展示《用户服务协议》《隐私政策》正文，但正文目前是
 * **硬编码在整页协议页面里**的前端常量（subpages/agreement/user-agreement.vue、
 * subpages/agreement/privacy-policy.vue），后端没有对应接口 / system_config 字段。
 * 为了「同一来源、不复制一份会漂移的文案」，这里把两个协议页的模板作为**唯一来源**，
 * 解析出结构化正文写到 utils/agreement-content.js 供 H5 弹窗渲染。
 *
 * 漂移防护：node scripts/check-agreement-content-sync.js
 * 会重新生成一遍并与仓库里的 utils/agreement-content.js 逐字节比对，不一致直接失败。
 * 即：协议页改了文案但没重新生成 → 校对脚本会报错（不会静默漂移）。
 *
 * 用法：node scripts/gen-agreement-content.js
 */
const fs = require('fs')
const path = require('path')

const ROOT = path.resolve(__dirname, '..')
const OUT_FILE = path.join(ROOT, 'utils', 'agreement-content.js')

const SOURCES = {
  user: {
    file: 'subpages/agreement/user-agreement.vue',
    containerClass: 'agreement-container'
  },
  privacy: {
    file: 'subpages/agreement/privacy-policy.vue',
    containerClass: 'privacy-container'
  }
}

/** 取出 <template>...</template> 片段 */
function extractTemplate(source) {
  const start = source.indexOf('<template>')
  const end = source.lastIndexOf('</template>')
  if (start < 0 || end < 0) throw new Error('未找到 <template> 片段')
  return source.slice(start + '<template>'.length, end)
}

/** 极简标签树解析：只关心 view / text，其它标签（u-icon 等）当叶子忽略 */
function parseNodes(html) {
  const root = { tag: '#root', attrs: '', children: [] }
  const stack = [root]
  const re = /<(\/?)([a-zA-Z0-9-]+)((?:"[^"]*"|'[^']*'|[^>"'])*)>/g
  let last = 0
  let match
  while ((match = re.exec(html)) !== null) {
    const rawText = html.slice(last, match.index)
    if (rawText.trim()) {
      stack[stack.length - 1].children.push({ tag: '#text', text: rawText })
    }
    last = re.lastIndex
    const closing = match[1] === '/'
    const tag = match[2]
    const attrs = match[3] || ''
    const selfClosing = /\/\s*$/.test(attrs)
    if (closing) {
      if (stack.length > 1) stack.pop()
      continue
    }
    const node = { tag, attrs, children: [] }
    stack[stack.length - 1].children.push(node)
    if (!selfClosing) stack.push(node)
  }
  const tail = html.slice(last)
  if (tail.trim()) stack[stack.length - 1].children.push({ tag: '#text', text: tail })
  return root
}

/** 归一化空白（源码里大量缩进/换行，展示文案里不应带） */
function norm(text) {
  return String(text || '').replace(/\s+/g, ' ').trim()
}

function classesOf(node) {
  const m = /\bclass\s*=\s*"([^"]*)"/.exec(node.attrs || '')
  return m ? m[1].split(/\s+/).filter(Boolean) : []
}

function hasClass(node, name) {
  return classesOf(node).includes(name)
}

/** 节点下所有文本拼接（含嵌套 text） */
function textOf(node) {
  if (node.tag === '#text') return node.text
  return (node.children || []).map(textOf).join('')
}

function findFirst(node, predicate) {
  if (node.tag !== '#text' && predicate(node)) return node
  for (const child of node.children || []) {
    if (child.tag === '#text') continue
    const found = findFirst(child, predicate)
    if (found) return found
  }
  return null
}

/** 找到一个元素里的多个直接子元素 */
function directChildren(node, predicate) {
  return (node.children || []).filter(child => child.tag !== '#text' && predicate(child))
}

/**
 * 把一个 text 元素拆成「加粗/普通」片段：
 * 页面里 <text class="section-content">前缀<text class="overstriking">加粗：</text>正文</text>
 * 这种嵌套要保留加粗语义（SDK 名称、公司名称等合规关键信息在原文里是加粗的）。
 */
function partsOf(node) {
  const parts = []
  const push = (text, flags) => {
    const value = norm(text)
    if (!value) return
    parts.push(Object.assign({ t: value }, flags))
  }
  ;(node.children || []).forEach(child => {
    if (child.tag === '#text') {
      push(child.text, {})
      return
    }
    const cls = classesOf(child)
    push(textOf(child), {
      b: cls.includes('overstriking') || cls.includes('section-subtitle') ? true : undefined,
      sub: cls.includes('section-subtitle') ? true : undefined
    })
  })
  parts.forEach(part => {
    Object.keys(part).forEach(key => {
      if (part[key] === undefined) delete part[key]
    })
  })
  return parts
}

function blockOf(node) {
  const cls = classesOf(node)
  const parts = partsOf(node)
  const block = {
    parts,
    indent: cls.includes('indent') ? true : undefined,
    subtitle: parts.some(part => part.sub) || cls.includes('section-subtitle') ? true : undefined
  }
  Object.keys(block).forEach(key => {
    if (block[key] === undefined) delete block[key]
  })
  return block
}

/** 解析一个协议页 → 结构化文档 */
function buildDoc(sourceText, options) {
  const root = parseNodes(extractTemplate(sourceText))
  const container = findFirst(root, node => hasClass(node, options.containerClass))
  if (!container) throw new Error(`未找到 .${options.containerClass} 容器`)
  const content = findFirst(container, node => hasClass(node, 'content'))
  if (!content) throw new Error('未找到 .content 容器')

  const doc = { title: '', meta: [], intro: [], sections: [], footer: '' }

  directChildren(content, () => true).forEach(node => {
    const cls = classesOf(node)
    if (cls.includes('title')) {
      doc.title = norm(textOf(node))
      return
    }
    if (cls.includes('update-time')) {
      const value = norm(textOf(node))
      if (value) doc.meta.push(value)
      return
    }
    if (cls.includes('intro')) {
      directChildren(node, child => classesOf(child).includes('intro-text')).forEach(child => {
        const value = norm(textOf(child))
        if (value) doc.intro.push(value)
      })
      return
    }
    if (cls.includes('section')) {
      const section = { title: '', blocks: [] }
      directChildren(node, () => true).forEach(child => {
        if (classesOf(child).includes('section-title')) {
          section.title = norm(textOf(child))
          return
        }
        const block = blockOf(child)
        if (block.parts.length) section.blocks.push(block)
      })
      doc.sections.push(section)
      return
    }
    if (cls.includes('footer')) {
      doc.footer = norm(textOf(node))
    }
  })

  return doc
}

function buildContent() {
  const content = {}
  Object.keys(SOURCES).forEach(key => {
    const source = SOURCES[key]
    const filePath = path.join(ROOT, source.file)
    content[key] = buildDoc(fs.readFileSync(filePath, 'utf8'), source)
  })
  return content
}

/** 生成 utils/agreement-content.js 的完整文本（check 脚本按它做逐字节比对） */
function renderModule(content) {
  const header = [
    '/**',
    ' * 协议正文（H5 协议弹窗数据源）—— **本文件由脚本生成，请勿手工修改**',
    ' *',
    ' * 唯一来源（改文案请改这两个页面，然后重跑生成脚本）：',
    ' *   - subpages/agreement/user-agreement.vue',
    ' *   - subpages/agreement/privacy-policy.vue',
    ' * 生成：node scripts/gen-agreement-content.js',
    ' * 漂移核对：node scripts/check-agreement-content-sync.js',
    ' *',
    ' * 说明：后端没有协议文案接口 / system_config 字段，协议正文一直是前端页面里的硬编码常量；',
    ' * 这里把页面模板解析成结构化数据，供 H5 协议弹窗渲染，避免在弹窗里再抄一份会漂移的文案。',
    ' */',
    'const AGREEMENT_CONTENT = ' + JSON.stringify(content, null, 2),
    '',
    'export default AGREEMENT_CONTENT',
    ''
  ]
  return header.join('\n')
}

function writeModule() {
  const text = renderModule(buildContent())
  fs.writeFileSync(OUT_FILE, text, 'utf8')
  return text
}

module.exports = { buildContent, renderModule, writeModule, OUT_FILE, SOURCES }

if (require.main === module) {
  const text = writeModule()
  console.log(`已生成 ${path.relative(ROOT, OUT_FILE)}（${text.length} 字节）`)
}
