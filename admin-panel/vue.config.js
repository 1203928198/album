const { defineConfig } = require('@vue/cli-service')
module.exports = defineConfig({
  transpileDependencies: true,
  // 设置基础URL为根路径
  publicPath: '/',
  // 开发服务器配置
  devServer: {
    // 设置开发服务器的根路径
    historyApiFallback: true,
    port: 8080,
		client: {
			overlay: false
		},
      allowedHosts: 'all',   // 允许所有主机访问（仅用于开发环境）
		proxy: {
			"/api": {
				target: "http://localhost:9999",
				changeOrigin: true,
				secure: false
			},
			"/api_move": {
				target: "http://localhost:9998",
				changeOrigin: true,
				secure: false
			}
		}
  },
  // 配置文件监听，忽略系统文件
  configureWebpack: {
    watchOptions: {
      poll: 1000,
      ignored: [
        '**/node_modules',
        '**/DumpStack.log.tmp',
        '**/System Volume Information',
        '**/pagefile.sys',
        '**/$RECYCLE.BIN'
      ]
    },
    optimization: {
      runtimeChunk: 'single'
    },
    performance: {
      hints: false
    }
  },
  chainWebpack: config => {
    config.plugin('define').tap(args => {
      args[0]['__VUE_PROD_HYDRATION_MISMATCH_DETAILS__'] = 'false'
      return args
    })
    config.module
      .rule('scss')
      .oneOf('vue-modules')
      .use('sass-loader')
      .tap(options => ({ ...options, api: 'modern-compiler' }))
    config.module
      .rule('scss')
      .oneOf('vue')
      .use('sass-loader')
      .tap(options => ({ ...options, api: 'modern-compiler' }))
    config.module
      .rule('scss')
      .oneOf('normal-modules')
      .use('sass-loader')
      .tap(options => ({ ...options, api: 'modern-compiler' }))
    config.module
      .rule('scss')
      .oneOf('normal')
      .use('sass-loader')
      .tap(options => ({ ...options, api: 'modern-compiler' }))
  }
})