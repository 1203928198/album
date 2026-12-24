/**
 * 环境配置文件
 * 架构说明：
 * 1. 支持多环境切换（开发、测试、生产）
 * 2. 统一管理所有 API 端点
 * 3. 便于团队协作和部署
 */

// 环境标识
const ENV = {
	DEV: 'development', // 本地开发环境
	TEST: 'test', // 测试环境
	TEMP_JAVA: 'temp_java', // 临时迁移环境（仅保留作紧急回退）
	PROD: 'production' // 生产环境
}

// 构建时通过 VUE_APP_SHOP_ENV 选择环境；未指定时，生产构建默认 PROD，开发构建默认 DEV。
// 可选值：development / test / temp_java / production
const requestedEnv = process.env.VUE_APP_SHOP_ENV
const supportedEnvs = [ENV.DEV, ENV.TEST, ENV.TEMP_JAVA, ENV.PROD]
const CURRENT_ENV = supportedEnvs.indexOf(requestedEnv) !== -1
	? requestedEnv
	: (process.env.NODE_ENV === 'production' ? ENV.PROD : ENV.DEV)

// 测试git脚步是否同步
// 微信小程序分享/跳转公共配置（原始ID 不是 AppID，需以 gh_ 开头）
const wechatMiniProgram = {
	appId: 'wxb8285f5b15969d7b', 
	originalId: 'gh_0633b1f81b50', // 小程序原始ID，如 gh_xxxxxxxxxxx，App 分享小程序卡片时必填
	launchType: 0, // 0-正式版，1-测试版，2-体验版
	webUrl: 'https://q.100xc.top' // App 分享小程序时的备用网页链接，为空时使用默认地址
}

// 环境配置
const envConfig = {
	// 本地开发环境
	[ENV.DEV]: {
		// API 基础地址
		// baseURL: 'https://q.100xc.top/api',
		baseURL: 'http://192.168.31.95:9999/api',
		moveURL: 'http://192.168.31.95:9998/api_move',
		// 临时公网调试：ngrok 映射本机 9999
		// baseURL: 'https://cristal-magazinish-geophysically.ngrok-free.dev/api',
		// moveURL: 'http://172.23.57.219:9998/api_move',
		// baseURL: 'http://172.23.57.219:9999/api',
		// moveURL: 'http://172.23.57.219:9998/api_move',
		//baseURL: 'https://100.wwyxc.xyz/api',
		// baseURL: 'https://q.wwyxc.xyz/api',
		// 服务器测试，反向代理部署
		// baseURL: '/api',

		// 微信扫码登录配置已迁移至 GET /wx/config 动态获取

		// 文件上传地址
		// uploadURL: 'https://q.100xc.top/api/files/',
		uploadURL: 'http://192.168.31.95:9999/api/files/',
		// uploadURL: 'https://cristal-magazinish-geophysically.ngrok-free.dev/api/files/',
		// uploadURL: 'http://172.23.57.219:9999/api/files/',
		//uploadURL: 'https://q.wwyxc.xyz/api/files/',

		// WebSocket 地址
		// wsURL: 'ws://q.100xc.top/api/ws/chat-miniapp',
		wsURL: 'ws://192.168.31.95:9999/api/ws/chat-miniapp',
		// wsURL: 'wss://cristal-magazinish-geophysically.ngrok-free.dev/api/ws/chat-miniapp',
		// wsURL: 'ws://172.23.57.219:9999/api/ws/chat-miniapp',
		// wsURL: 'wss://q.wwyxc.xyz/api/ws/chat-miniapp',

		// 环境名称
		envName: '本地开发环境',

		// 是否开启调试
		debug: true,

		// 请求超时时间（毫秒）
		timeout: 60000,

		// 微信小程序配置
		wechatMiniProgram
	},

	// 新部署服务器（8.147.59.240 / myshop.ohomer.cn）
	[ENV.TEST]: {
		baseURL: 'https://q.100xc.top/api',
		moveURL: 'https://q.100xc.top/api_move',
		// baseURL: 'http://127.0.0.1:9999/api',
		// uploadURL: 'http://127.0.0.1:9999/api/files/' ,
		uploadURL: 'https://q.100xc.top/api/files/',
		wsURL: 'wss://q.100xc.top/api/ws/chat-miniapp',
		envName: '测试服务器 Java 环境',
		debug: false,
		timeout: 60000,

		// 微信扫码登录配置已迁移至 GET /wx/config 动态获取
		// 详见 utils/wechat-scan-login.js -> fetchScanLoginConfig()
		// 原静态配置（仅供参考）：
		//   signKey:        'VlZsUNWEwi8gJwN3VrqmCAOr8vJBcJaeZmMcks2vHQA'
		//   authEntryUrl:   'https://3.wwyxc.xyz/api/wx/authorize'
		//   authCallbackUrl:'https://3.wwyxc.xyz/api/wx/callback'

		// 微信小程序配置
		wechatMiniProgram
	},
	// 新服务器临时 Java 环境（当前未启用，仅保留作紧急回退）
	[ENV.TEMP_JAVA]: {
		baseURL: 'http://111.228.53.158/api',
		uploadURL: 'http://111.228.53.158/api/files/',
		moveURL: 'http://111.228.53.158/api_move',
		wsURL: 'ws://111.228.53.158/api/ws/chat-miniapp',
		envName: '临时迁移 Java 环境（未启用）',
		debug: true,
		timeout: 60000,

		// 微信小程序配置
		wechatMiniProgram
	},
	//生产环境
	[ENV.PROD]: {
		baseURL: 'https://q.100xc.top/api',
		moveURL: 'https://q.100xc.top/api_move',
		uploadURL: 'https://q.100xc.top/api/files/',
		wsURL: 'wss://q.100xc.top/api/ws/chat-miniapp',
		envName: '生产环境 q.100xc.top（当前启用）',
		debug: false,
		timeout: 60000,

		// 微信扫码登录配置已迁移至 GET /wx/config 动态获取
		// 详见 utils/wechat-scan-login.js -> fetchScanLoginConfig()
		// 原静态配置（仅供参考）：
		//   signKey:        'VlZsUNWEwi8gJwN3VrqmCAOr8vJBcJaeZmMcks2vHQA'
		//   authEntryUrl:   'https://3.wwyxc.xyz/api/wx/authorize'
		//   authCallbackUrl:'https://3.wwyxc.xyz/api/wx/callback'

		// 微信小程序配置
		wechatMiniProgram
	}
}

const trimTrailingSlash = value => String(value || '').replace(/\/+$/, '')
const ensureTrailingSlash = value => `${trimTrailingSlash(value)}/`

// 构建参数可覆盖选中环境的地址；只传 API 地址时自动推导上传和 WebSocket 地址。
const selectedConfig = envConfig[CURRENT_ENV] || envConfig[ENV.DEV]
const apiBaseOverride = trimTrailingSlash(process.env.VUE_APP_API_BASE_URL)
const uploadUrlOverride = trimTrailingSlash(process.env.VUE_APP_UPLOAD_URL)
const wsUrlOverride = trimTrailingSlash(process.env.VUE_APP_WS_URL)
const webUrlOverride = trimTrailingSlash(process.env.VUE_APP_WEB_URL)

const activeConfig = {
	...selectedConfig,
	baseURL: apiBaseOverride || selectedConfig.baseURL,
	uploadURL: uploadUrlOverride
		? ensureTrailingSlash(uploadUrlOverride)
		: (apiBaseOverride ? `${apiBaseOverride}/files/` : selectedConfig.uploadURL),
	wsURL: wsUrlOverride || (apiBaseOverride
		? `${apiBaseOverride.replace(/^http/i, 'ws')}/ws/chat-miniapp`
		: selectedConfig.wsURL),
	wechatMiniProgram: {
		...selectedConfig.wechatMiniProgram,
		webUrl: webUrlOverride || selectedConfig.wechatMiniProgram.webUrl
	}
}

// 导出当前构建配置
export default activeConfig

// 导出环境枚举（供外部使用）
export {
	ENV,
	CURRENT_ENV
}

/**
 * 使用说明：
 *
 * 1. 本地开发联调：
 *    npm run dev:mp-weixin
 *
 * 2. 开发时连接测试服务器（自动监听编译）：
 *    npm run dev:mp-weixin:test
 *    微信开发者工具导入 unpackage/dist/dev/mp-weixin-test
 *
 * 3. 连接测试服务器的单次构建：
 *    npm run build:h5:test / npm run build:mp-weixin:test
 *
 * 4. 发布生产版本：
 *    npm run build:h5 / npm run build:mp-weixin
 *
 * 5. 临时覆盖域名（跨平台）：
 *    npx cross-env VUE_APP_API_BASE_URL=https://example.com/api \
 *      VUE_APP_WEB_URL=https://www.example.com npm run build:h5
 *
 * 6. 使用方式：
 *    import config from '@/config/env.js'
 *    console.log(config.baseURL)  // 获取当前环境的 API 地址
 */
