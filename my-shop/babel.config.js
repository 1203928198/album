const plugins = []

if (process.env.UNI_OPT_TREESHAKINGNG) {
  plugins.push(require('@dcloudio/vue-cli-plugin-uni-optimize/packages/babel-plugin-uni-api/index.js'))
}

if (
  (process.env.UNI_PLATFORM === 'app-plus' && process.env.UNI_USING_V8) ||
  (process.env.UNI_PLATFORM === 'h5' && process.env.UNI_H5_BROWSER === 'builtin')
) {
  const path = require('path')

  const isWin = /^win/.test(process.platform)

  const normalizePath = path => (isWin ? path.replace(/\\/g, '/') : path)

  const input = normalizePath(process.env.UNI_INPUT_DIR)

  try {
    plugins.push([
      require('@dcloudio/vue-cli-plugin-hbuilderx/packages/babel-plugin-console'),
      {
        file (file) {
          file = normalizePath(file)
          if (file.indexOf(input) === 0) {
            return path.relative(input, file)
          }
          return false
        }
      }
    ])
  } catch (e) {}
}

process.UNI_LIBRARIES = process.UNI_LIBRARIES || ['@dcloudio/uni-ui']

// ⚠️【2026-10-30 踩坑记录｜小程序分包白屏 Cannot read properties of undefined (reading 'call')】
//
// 现象：发布商品页白屏，__webpack_require__ 里 modules[id] 为 undefined。
// 根因：mp-weixin 开了 optimization.subPackages（每个分包独立 vendor/runtime），
// 而 vue.config.js 的 ShopSplitChunksPatchPlugin 只把「仅被 shop 分包使用」的模块留在分包 vendor；
// 同时 @vue/app 默认 useBuiltIns:'usage' 会按需注入 core-js polyfill 引用
// （如 Array.prototype.indexOf → core-js/modules/es.array.index-of.js）。
// 于是「主包也在用」的 polyfill 只进了主包 vendor，分包 runtime 里 require 不到 →
// 执行该模块第一行即抛错、整页白屏（本次触发点：utils/productTransferOptions.js 的
// indexOf / findIndex → es.array.index-of.js、es.array.find-index.js）。
//
// ❌ 已实测不可行的修法：小程序端把 useBuiltIns 关成 false。
//   实测主包反而由 2016.2 KiB 涨到 2063.5 KiB（超 2048 上限，被 check-mp-weixin-size 拦下），
//   因为关掉 usage 注入后 babel 不复用 core-js 的共享 polyfill 模块，各包各自内联更多转换产物。
//
// ✅ 采用的修法：需要这两个 polyfill 的写法改为普通 for 循环。
//   【2026-11-01 合并 master 更新】原 utils/productTransferOptions.js 已被对方内联进分包组件并删除，
//   修法随之迁移到这两个内联组件的 codeIndex / scheduleIndex（以及 formatScheduleTime 里的 padStart）：
//     · subpages/shop/addProduct/components/ProductTransferOptions/ProductTransferOptions.vue
//     · subpages/shop/batchTransfer/components/ProductTransferOptions/ProductTransferOptions.vue
//   今后在 shop 分包里新增代码若用到冷门 API（findIndex / includes / flat / padStart 等），
//   同样建议用循环或手工实现代替，或先跑一次 npm run build:mp-weixin:test 核对体积与分包引用是否正常。

module.exports = {
  presets: [
    [
      '@vue/app',
      {
        // modules: false → 保留 ESM，由 webpack 处理模块转换
        // （modules: 'commonjs' 会把 @babel/runtime 等 ESM 库转成引用裸 exports 的 CJS，
        //  而 webpack 按 ESM 处理导致运行时 "exports is not defined"）
        modules: false
      }
    ]
  ],
  plugins
}
