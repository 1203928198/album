const fs = require('fs')
const path = require('path')
const Module = require('module')

// 兼容两种运行方式：
//   1) npm 脚本（依赖项目内 node_modules）
//   2) HBuilderX「运行到浏览器 / 运行到小程序」（依赖 HBuilderX 自带
//      plugins/uniapp-cli/node_modules，项目内并没有 node_modules）
// 因此不能直接用 require.resolve('@dcloudio/...')——在 HBuilderX 下会从项目目录
// 逐级向上查找，找不到该包而直接抛错，导致整个 vue.config.js 加载失败。
function resolveUniPluginRoot() {
  const searchDirs = []
  const add = dirs => {
    (dirs || []).forEach(dir => {
      if (dir && searchDirs.indexOf(dir) === -1) searchDirs.push(dir)
    })
  }

  add(module.paths) // 当前配置文件所在项目的 node_modules 链
  if (require.main && require.main.paths) add(require.main.paths) // npm / HBuilderX 的 cli 入口
  if (process.env.UNI_CLI_CONTEXT) add(Module._nodeModulePaths(process.env.UNI_CLI_CONTEXT))
  if (process.env.UNI_HBUILDERX_PLUGINS) {
    add([path.join(process.env.UNI_HBUILDERX_PLUGINS, 'uniapp-cli', 'node_modules')])
  }

  for (let i = 0; i < searchDirs.length; i++) {
    const dir = path.join(searchDirs[i], '@dcloudio', 'vue-cli-plugin-uni')
    if (fs.existsSync(path.join(dir, 'package.json'))) return dir
  }
  return ''
}

// npm 会把官方 @vue/component-compiler-utils 提升到根目录，但 uni-app Vue 2
// 的自定义 vue-loader 依赖 DCloud 随插件附带的扩展版本（含 recyclableRender）。
// 构建前显式指向扩展版本，避免 H5 模板统一报未定义导出。
// HBuilderX 环境下 vue-cli-plugin-hbuilderx 已做过同样的别名，这里只是兜底，
// 解析不到时直接跳过，绝不能影响配置加载。
const uniPluginRoot = resolveUniPluginRoot()
if (uniPluginRoot) {
  try {
    const moduleAlias = require(require.resolve('module-alias', { paths: [uniPluginRoot] }))
    moduleAlias.addAlias(
      '@vue/component-compiler-utils',
      path.join(uniPluginRoot, 'packages/@vue/component-compiler-utils')
    )
  } catch (e) {
    console.warn('[vue.config.js] 跳过 @vue/component-compiler-utils 别名：' + e.message)
  }
}

/**
 * 收敛 Sass 旧 API / @import 的弃用告警（只在对应 loader 真实存在时改写）。
 *
 * 【2026-11-01 修复｜HBuilderX「运行到手机」报 Error: No loader specified】
 *
 * 现象：HBuilderX 打包 App（app-plus）时，webpack 启动阶段直接抛
 *   `Error: No loader specified  at RuleSet.normalizeUseItem`
 *   栈顶是 VueLoaderPlugin.apply → new RuleSet(config.module.rules)，即"读取规则的 use 时才炸"，
 *   说明某条规则的 use 列表里存在**没有 loader 的空对象**。
 *
 * 根因：webpack-chain 的 `rule()/oneOf()/use()` 都是"取不到就新建"。
 *   HBuilderX 自带的 uni-app 编译链（webpack4）与项目内 npm 构建（webpack5）对各平台
 *   的 CSS 规则组织方式并不完全一致（app-plus 的 scss/sass 规则可能没有 sass-loader 这个 use），
 *   原来的写法直接 `.use('sass-loader').tap(...)`，一旦该 use 不存在就会凭空新建一个
 *   `{ options: undefined }`（没有 loader），webpack 读取规则时立刻抛 "No loader specified"，
 *   于是整个 App 构建在编译第一个文件之前就中断。
 *
 * 修法：每次改写前先用 ChainedMap 的 `has()` 判断规则 / oneOf / use 是否真的存在，不存在就跳过。
 *   跳过的代价仅仅是"这次构建不收敛 sass 弃用告警"（只是 warning 变多），不影响产物与功能；
 *   而误建空 use 的代价是整包构建失败，所以必须判存在。
 *
 * 【合并说明｜兼容运维dzy,20261101的修复】
 *   运维侧当时把"直接 .use('sass-loader').tap(...)"改成"先取 rule / oneOf / use，
 *   取不到就 return"，以避免 app-plus 规则里没有 sass-loader 时凭空新建空 use。
 *   本函数已经把同一套存在性判断收敛到 has() 里，并额外用 try/catch 兜住
 *   webpack-chain 各版本的结构差异；因此合并后统一调用本函数，
 *   既保留运维侧"不存在就跳过"的行为，也保留本分支的异常兜底与注释。
 *
 * @param {Object} config webpack-chain 配置对象
 * @returns {void}
 */
function silenceSassDeprecations(config) {
  try {
    // 不同版本 webpack-chain 的规则容器都提供 has()；取不到就整体跳过，绝不能抛错
    const rules = config && config.module && config.module.rules
    if (!rules || typeof rules.has !== 'function') return

    ;['scss', 'sass'].forEach(lang => {
      if (!rules.has(lang)) return
      const langRule = config.module.rule(lang)
      const oneOfs = langRule && langRule.oneOfs
      if (!oneOfs || typeof oneOfs.has !== 'function') return

      ;['vue-modules', 'vue', 'normal-modules', 'normal'].forEach(type => {
        if (!oneOfs.has(type)) return
        const oneOf = langRule.oneOf(type)
        const uses = oneOf && oneOf.uses
        // 关键判断：没有 sass-loader 这条 use 时**不能**调用 use()，否则会新建一个没有 loader 的空项
        if (!uses || typeof uses.has !== 'function' || !uses.has('sass-loader')) return
        oneOf.use('sass-loader').tap(options => {
          options = options || {}
          options.sassOptions = Object.assign({}, options.sassOptions, {
            silenceDeprecations: Array.from(new Set([
              ...((options.sassOptions && options.sassOptions.silenceDeprecations) || []),
              'legacy-js-api', 'import'
            ]))
          })
          return options
        })
      })
    })
  } catch (error) {
    // 编译链结构差异导致改写失败时，只记一条警告：构建继续进行（这些只是告警收敛，不是功能）
    console.warn('[vue.config.js] 跳过 sass 弃用告警收敛：' + (error && error.message))
  }
}

function getModuleChunks(module, chunks) {
  if (chunks && chunks.chunkGraph && typeof chunks.chunkGraph.getModuleChunks === 'function') {
    return Array.from(chunks.chunkGraph.getModuleChunks(module))
  }
  return Array.isArray(chunks) ? chunks : []
}

function isShopSplitChunkName(name) {
  return /^subpages\/shop\/[^/]+(\/|$)/.test(String(name || '').replace(/\\/g, '/'))
}

const patchedCommonsGroups = new WeakSet()
const patchedSplitChunkGroups = new WeakSet()
const patchedSplitChunkOptions = new WeakSet()

function patchShopSplitChunks(config) {
  const splitChunks = config.optimization && config.optimization.splitChunks
  const cacheGroups = splitChunks && splitChunks.cacheGroups
  if (!cacheGroups) return

  if (typeof splitChunks.chunks === 'function' && !patchedSplitChunkOptions.has(splitChunks)) {
    const originalChunksSelector = splitChunks.chunks
    splitChunks.chunks = function namedChunkSelector(chunk) {
      if (!chunk || typeof chunk.name !== 'string') return false
      return originalChunksSelector.call(this, chunk)
    }
    patchedSplitChunkOptions.add(splitChunks)
  }

  // shop 已拆成多个细分 root。多个 shop root 之间的纯 shop 共享代码不能再抽到
  // subpages/shop/common 或 main common/vendor，否则会被主包计入。
  cacheGroups['subpages/shop/commons'] = false

  // 【2026-10-30 修复｜发布商品页白屏：Cannot read properties of undefined (reading 'call')】
  //
  // 现象：打开 subpages/shop/addProduct/addProduct 白屏，报错栈是
  //   at __webpack_require__ (getmainpackagebundle.js)      ← 主包 runtime
  //   at ./utils/productTransferOptions.js (子包 chunk)      ← 执行到 require('@/utils/productBatchOptions.js') 时炸
  //
  // 根因：微信小程序里 subpackage 的「组件异步 chunk」（require.ensure 出的 vue 组件 chunk）
  // 由**主包 runtime** 执行（`__webpack_require__` 来自 getmainpackagebundle.js）。
  // 而下方 commons.test 的规则会把「只被 shop 分包使用」的模块从主包 commons 里踢掉、
  // 只打进各 shop 分包自己的 chunk → 组件 chunk 里 require('@/utils/xxx') 在主包模块表里
  // 解析成 undefined → `modules[id].call` 抛错 → 组件/整页白屏。
  // 本次实测命中：utils/productTransferOptions.js 需要 utils/productBatchOptions.js，后者只在
  // addProduct/batchTransfer/category 等 shop 分包注册、主包没有 → 白屏。
  //
  // 修法：`utils/` 下的共享工具**不再参与**「仅 shop 使用就下沉分包」这条排除规则，
  // 交由原有 `commons`（主包 common/vendor）正常归属 → 任何 runtime 都能解析到。
  // 副作用：主包体积略增、各 shop 分包体积相应下降；仍受 check-mp-weixin-size 的 2048 KiB 约束。
  const isSharedUtilModule = (module) => {
    const resource = String((module && module.resource) || '').replace(/\\/g, '/')
    return /(^|\/)utils\/[^/]+\.js$/.test(resource)
  }

  const commons = cacheGroups.commons
  if (commons && typeof commons.test === 'function' && !patchedCommonsGroups.has(commons)) {
    const originalTest = commons.test
    commons.test = function shopAwareCommonsTest(module, chunks) {
      // Webpack 5 会在优化阶段传入尚未命名的临时 chunk。旧版 uni-app 的
      // split-chunks 实现会直接对 chunk.name 调用 indexOf，遇到 null 即崩溃。
      // 过滤这些临时 chunk 后再交给原逻辑；已命名的主包/分包判断保持不变。
      const chunkList = getModuleChunks(module, chunks)
        .filter(chunk => chunk && typeof chunk.name === 'string')
      const chunkNames = chunkList.map(chunk => chunk.name).filter(Boolean)
      const onlyShopSplitChunks = chunkNames.length > 0 && chunkNames.every(isShopSplitChunkName)
      // utils/ 共享工具不放行下沉：原因见上方 isSharedUtilModule 的注释（组件异步 chunk 跑在主包 runtime）。
      if (onlyShopSplitChunks && !isSharedUtilModule(module)) {
        return false
      }
      return originalTest.call(this, module, chunkList)
    }
    patchedCommonsGroups.add(commons)
  }

  Object.keys(cacheGroups).forEach(name => {
    const group = cacheGroups[name]
    if (!group || group === commons || typeof group.test !== 'function' || patchedSplitChunkGroups.has(group)) {
      return
    }

    const originalGroupTest = group.test
    group.test = function namedChunksOnlyTest(module, chunks) {
      const chunkList = getModuleChunks(module, chunks)
        .filter(chunk => chunk && typeof chunk.name === 'string')
      return originalGroupTest.call(this, module, chunkList)
    }
    patchedSplitChunkGroups.add(group)
  })
}

class ShopSplitChunksPatchPlugin {
  apply(compiler) {
    patchShopSplitChunks(compiler.options)
    compiler.hooks.beforeRun.tap('ShopSplitChunksPatchPlugin', () => patchShopSplitChunks(compiler.options))
    compiler.hooks.watchRun.tap('ShopSplitChunksPatchPlugin', () => patchShopSplitChunks(compiler.options))
  }
}

// Webpack 5 的 ProvidePlugin 会把 uni-i18n 中用于判空的 `typeof uni`
// 也改写成对 uni-mp-weixin 默认导出的直接读取。两个包本身互相依赖，
// 初始化阶段因此会触发 TDZ（Cannot access '<变量>' before initialization）。
// uni-i18n 已内置 global.getLocale 回退，只需在这个模块里保留原始 uni 判断。
class UniI18nProvideCycleFixPlugin {
  apply(compiler) {
    compiler.hooks.compilation.tap(
      'UniI18nProvideCycleFixPlugin',
      (compilation, { normalModuleFactory }) => {
        const skipUniProvide = parser => {
          parser.hooks.expression.for('uni').tap(
            { name: 'UniI18nProvideCycleFixPlugin', stage: -1000 },
            () => {
              const resource = parser.state.module && parser.state.module.resource
              if (resource && /[\\/]@dcloudio[\\/]uni-i18n[\\/]/.test(resource)) {
                return true
              }
            }
          )
        }

        ;['javascript/auto', 'javascript/dynamic', 'javascript/esm'].forEach(type => {
          normalModuleFactory.hooks.parser
            .for(type)
            .tap('UniI18nProvideCycleFixPlugin', skipUniProvide)
        })
      }
    )
  }
}

module.exports = {
  transpileDependencies: ['uview-ui'],

  chainWebpack(config) {
    // 当前 uni-app Vue 2 编译链仍依赖旧 Sass API 和全局 @import。
    // 只收敛这两类已知弃用提示，保留真正的样式错误及其他警告。
    // 兼容说明：不在这里直接使用 .use('sass-loader').tap(...)，而是调用上方
    // silenceSassDeprecations()。该函数已包含运维dzy,20261101的
    // "rule / oneOf / use 不存在就跳过"修复，避免 app-plus 构建时凭空新建
    // 没有 loader 的空 use，导致 webpack 报 "No loader specified"。
    silenceSassDeprecations(config)

    if (process.env.UNI_PLATFORM !== 'mp-weixin') return

    // DCloud 的 uni-i18n 已为小程序互相引用提供 global.getLocale 回退，
    // 但 Webpack ProvidePlugin 仍会把前置的 uni 探测变成运行时反向依赖。
    // 构建微信包时移除该探测，避免主包初始化触发 TDZ。
    config.module
      .rule('patch-uni-i18n-cycle')
      .test(/@dcloudio[\\/]uni-i18n[\\/]dist[\\/]uni-i18n\.es\.js$/)
      .enforce('pre')
      .use('patch-uni-i18n-cycle')
      .loader(path.resolve(__dirname, 'build/loaders/patch-uni-i18n-cycle.js'))

    // 微信上传校验器仍会拒绝 `??` / `?.`。限制 Terser 的输出版本，
    // 避免压缩器把兼容写法重新优化成 ES2020 语法。
    config.optimization.minimizer('terser').tap(args => {
      const pluginOptions = args[0] || (args[0] = {})
      const terserOptions = pluginOptions.terserOptions || (pluginOptions.terserOptions = {})
      terserOptions.ecma = 5
      terserOptions.compress = Object.assign({}, terserOptions.compress, { ecma: 5 })
      terserOptions.format = Object.assign({}, terserOptions.format, { ecma: 5 })
      return args
    })
  },

  // 配置路径别名
  configureWebpack(config) {
    if (process.env.UNI_PLATFORM === 'mp-weixin') {
      patchShopSplitChunks(config)
      config.plugins = (config.plugins || []).concat(
        new ShopSplitChunksPatchPlugin(),
        new UniI18nProvideCycleFixPlugin()
      )
    }

    config.devServer = Object.assign({}, config.devServer, {
      port: 8080,
      disableHostCheck: true,
      proxy: {
        '/api': {
          // 如需联调远端服务，可改为 https://q.100xc.top
          target: 'http://127.0.0.1:9999',
          changeOrigin: true,
          secure: false
        }
      }
    })
  }
}
