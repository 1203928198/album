const path = require('path')

// UNI_CLI_CONTEXT 指向项目自身（npm scripts 里设置为 ./）时，使用项目内的插件；
// 由 HBuilderX 内置编译器构建时，直接复用其官方 postcss 配置，
// 保证 rpx 转换等行为与编译器版本严格一致。
const cliContext = process.env.UNI_CLI_CONTEXT
const isProjectContext = !cliContext || path.resolve(cliContext) === __dirname

if (isProjectContext) {
  const pkg = require('./package.json')
  module.exports = {
    parser: require('postcss-comment'),
    plugins: [
      require('postcss-import')({
        resolve (id, basedir, importOptions) {
          if (id.startsWith('~@/')) {
            return path.resolve(process.env.UNI_INPUT_DIR || __dirname, id.substr(3))
          } else if (id.startsWith('@/')) {
            return path.resolve(process.env.UNI_INPUT_DIR || __dirname, id.substr(2))
          } else if (id.startsWith('/') && !id.startsWith('//')) {
            return path.resolve(process.env.UNI_INPUT_DIR || __dirname, id.substr(1))
          }
          return id
        }
      }),
      require('autoprefixer')({
        overrideBrowserslist: pkg.browserslist || ['Android >= 4.4', 'iOS >= 9']
      }),
      require('@dcloudio/vue-cli-plugin-uni/packages/postcss')
    ]
  }
} else {
  module.exports = require(path.join(cliContext, 'postcss.config.js'))
}
