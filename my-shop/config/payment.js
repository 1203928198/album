/**
 * 支付配置文件
 *
 * 功能：
 * 1. 集中管理所有支付相关配置
 * 2. 支持多环境配置（开发/生产）
 * 3. 支持多支付方式扩展
 *
 * @author Claude - 资深架构师
 * @since 2025-11-26
 */

// 生产压缩的本地开发运行仍使用开发支付配置。
const ENV = process.env.VUE_APP_SHOP_ENV === 'development'
	? 'development'
	: (process.env.NODE_ENV || 'development');
const isDev = ENV === 'development';

/**
 * 支付配置
 */
const PaymentConfig = {
	/**
	 * 当前环境
	 */
	env: ENV,

	/**
	 * 是否开发环境
	 */
	isDev: isDev,

	/**
	 * 斗洪支付配置
	 */
	douhong: {
		/**
		 * 开发环境配置
		 */
		development: {
			// 应用ID（开发环境）
			appId: 'dev_douhong_app_12345678',

			// ❌ API密钥移除，由后端保管
			// apiKey: 'dev_douhong_key_abcdefghijklmnopqrstuvwxyz123456',

			// API基础地址（仅用于前端直连场景，建议通过后端代理）
			baseUrl: 'https://sandbox-api.douhong.com',

			// ❌ 支付回调地址移除，由后端配置
			// notifyUrl: 'https://dev.yoursite.com/api/payment/douhong/callback',

			// 支付成功跳转地址
			returnUrl: '/pages/order/paySuccess',

			// 是否启用调试日志
			debug: true,

			// 请求超时时间（毫秒）
			timeout: 30000
		},

		/**
		 * 生产环境配置
		 */
		production: {
			// 应用ID（生产环境）
			appId: 'prod_douhong_app_87654321',

			// ❌ API密钥移除，由后端保管
			// apiKey: 'prod_douhong_key_zyxwvutsrqponmlkjihgfedcba654321',

			// API基础地址
			baseUrl: 'https://api.douhong.com',

			// ❌ 支付回调地址移除，由后端配置
			// notifyUrl: 'https://www.yoursite.com/api/payment/douhong/callback',

			// 支付成功跳转地址
			returnUrl: '/pages/order/paySuccess',

			// 生产环境关闭调试日志
			debug: false,

			// 请求超时时间（毫秒）
			timeout: 30000
		}
	},

	/**
	 * 微信支付配置（预留扩展）
	 */
	wechat: {
		development: {
			appId: 'wx_dev_app_id',
			mchId: 'wx_dev_mch_id',
			// ❌ API密钥移除，由后端保管
			// apiKey: 'wx_dev_api_key',
			baseUrl: 'https://api.mch.weixin.qq.com',
			debug: true
		},
		production: {
			appId: 'wx_prod_app_id',
			mchId: 'wx_prod_mch_id',
			// ❌ API密钥移除，由后端保管
			// apiKey: 'wx_prod_api_key',
			baseUrl: 'https://api.mch.weixin.qq.com',
			debug: false
		}
	},

	/**
	 * 支付宝配置（预留扩展）
	 */
	alipay: {
		development: {
			appId: 'alipay_dev_app_id',
			// ❌ 私钥移除，由后端保管
			// privateKey: 'alipay_dev_private_key',
			// ❌ 公钥移除，由后端保管
			// publicKey: 'alipay_dev_public_key',
			baseUrl: 'https://openapi.alipaydev.com/gateway.do',
			debug: true
		},
		production: {
			appId: 'alipay_prod_app_id',
			// ❌ 私钥移除，由后端保管
			// privateKey: 'alipay_prod_private_key',
			// ❌ 公钥移除，由后端保管
			// publicKey: 'alipay_prod_public_key',
			baseUrl: 'https://openapi.alipay.com/gateway.do',
			debug: false
		}
	},

	/**
	 * 支付方式枚举
	 */
	PaymentMethod: {
		DOUHONG: 'douhong',
		WECHAT: 'wechat',
		ALIPAY: 'alipay'
	},

	/**
	 * 支付渠道枚举
	 */
	PaymentChannel: {
		// 微信小程序
		WECHAT_MINI: 'wechat_mini',
		// 微信H5
		WECHAT_H5: 'wechat_h5',
		// 支付宝
		ALIPAY: 'alipay',
		// 斗洪钱包
		DOUHONG_WALLET: 'douhong_wallet'
	},

	/**
	 * 订单状态枚举
	 */
	OrderStatus: {
		// 待支付
		PENDING: 0,
		// 已支付
		PAID: 1,
		// 已取消
		CANCELLED: 2,
		// 已关闭
		CLOSED: 3,
		// 退款中
		REFUNDING: 4,
		// 已退款
		REFUNDED: 5
	},

	/**
	 * 支付状态枚举
	 */
	PaymentStatus: {
		// 待支付
		PENDING: 0,
		// 支付成功
		SUCCESS: 1,
		// 支付失败
		FAILED: 2,
		// 已取消
		CANCELLED: 3
	},

	/**
	 * 获取当前环境的配置
	 * @param {String} provider - 支付提供商（douhong/wechat/alipay）
	 * @returns {Object} 配置对象
	 */
	getConfig(provider = 'douhong') {
		if (!this[provider]) {
			throw new Error(`不支持的支付提供商: ${provider}`);
		}

		const config = this[provider][this.env];
		if (!config) {
			throw new Error(`未找到${provider}的${this.env}环境配置`);
		}

		return config;
	},

	/**
	 * 验证配置完整性
	 * @param {String} provider - 支付提供商
	 * @returns {Object} { valid: Boolean, errors: Array }
	 */
	validateConfig(provider = 'douhong') {
		const errors = [];
		const config = this.getConfig(provider);

		// 必填字段检查
		const requiredFields = ['appId', 'apiKey', 'baseUrl', 'notifyUrl'];
		requiredFields.forEach(field => {
			if (!config[field] || config[field].includes('your') || config[field].includes('dev_') || config[field].includes('prod_')) {
				errors.push(`${field}未正确配置，请检查config/payment.js`);
			}
		});

		return {
			valid: errors.length === 0,
			errors: errors
		};
	}
};

/**
 * 配置验证（开发环境下自动验证）
 */
if (isDev) {
	console.log('='.repeat(60));
	console.log('[支付配置] 当前环境:', ENV);
	console.log('[支付配置] 配置验证结果:');

	const validation = PaymentConfig.validateConfig('douhong');
	if (validation.valid) {
		console.log('✅ 配置验证通过');
	} else {
		console.warn('⚠️ 配置验证失败:');
		validation.errors.forEach(error => {
			console.warn(`  - ${error}`);
		});
	}
	console.log('='.repeat(60));
}

/**
 * 导出配置
 */
export default PaymentConfig;
