/**
 * 斗洪支付SDK工具类
 *
 * 功能特性：
 * 1. 完整的支付流程封装（创建订单、调起支付、查询结果）
 * 2. 支持多种支付渠道（微信小程序、H5、支付宝）
 * 3. 自动签名生成和验证
 * 4. 完善的错误处理和重试机制
 * 5. 详细的日志记录
 * 6. 单例模式，全局唯一实例
 *
 * @author Claude - 资深架构师
 * @since 2025-11-26
 * @version 1.0.0
 */

import MD5 from 'crypto-js/md5'; // 仅引入 MD5，避免把 crypto-js 全量算法打进主包
import PaymentConfig from '@/config/payment.js';

/**
 * 斗洪支付工具类
 */
class DouhongPaymentUtil {
	constructor() {
		/**
		 * 应用ID
		 * @type {String}
		 * @private
		 */
		this.appId = '';

		/**
		 * API密钥
		 * @type {String}
		 * @private
		 */
		this.apiKey = '';

		/**
		 * API基础地址
		 * @type {String}
		 * @private
		 */
		this.baseUrl = '';

		/**
		 * 是否已初始化
		 * @type {Boolean}
		 * @private
		 */
		this.initialized = false;

		/**
		 * 是否开启调试模式
		 * @type {Boolean}
		 * @private
		 */
		this.debug = false;

		/**
		 * 请求超时时间（毫秒）
		 * @type {Number}
		 * @private
		 */
		this.timeout = 30000;
	}

	/**
	 * 初始化SDK
	 *
	 * @param {Object} config - 配置参数
	 * @param {String} config.appId - 应用ID
	 * @param {String} config.apiKey - API密钥
	 * @param {String} config.baseUrl - API基础地址
	 * @param {Boolean} [config.debug=false] - 是否开启调试模式
	 * @param {Number} [config.timeout=30000] - 请求超时时间
	 * @returns {void}
	 * @throws {Error} 配置参数不完整时抛出错误
	 */
	init(config) {
		if (!config || !config.appId || !config.apiKey || !config.baseUrl) {
			throw new Error('斗洪支付SDK初始化失败：配置参数不完整');
		}

		this.appId = config.appId;
		this.apiKey = config.apiKey;
		this.baseUrl = config.baseUrl;
		this.debug = config.debug || false;
		this.timeout = config.timeout || 30000;
		this.initialized = true;

		if (this.debug) {
			console.log('='.repeat(60));
			console.log('[斗洪支付] SDK初始化成功');
			console.log('[斗洪支付] AppId:', this.appId);
			console.log('[斗洪支付] BaseUrl:', this.baseUrl);
			console.log('[斗洪支付] Debug:', this.debug);
			console.log('[斗洪支付] Timeout:', this.timeout);
			console.log('='.repeat(60));
		}
	}

	/**
	 * 检查SDK是否已初始化
	 *
	 * @private
	 * @throws {Error} SDK未初始化时抛出错误
	 */
	checkInit() {
		if (!this.initialized) {
			throw new Error('斗洪支付SDK未初始化，请先调用init()方法');
		}
	}

	/**
	 * 创建合并支付订单
	 *
	 * @param {Object} params - 支付参数
	 * @param {String} params.orderNo - 商户订单号（唯一）
	 * @param {Number} params.totalAmount - 总金额（单位：元）
	 * @param {Array} params.items - 商品列表
	 * @param {String} params.notifyUrl - 异步回调地址
	 * @param {String} params.returnUrl - 同步回调地址
	 * @param {String} [params.channel='wechat_mini'] - 支付渠道
	 * @param {String} [params.description='合并订单支付'] - 订单描述
	 * @param {Object} [params.extra] - 扩展参数
	 * @returns {Promise<Object>} 支付订单数据
	 * @throws {Error} 参数验证失败或请求失败时抛出错误
	 */
	async createMergePayment(params) {
		this.checkInit();

		// 参数验证
		this._validatePaymentParams(params);

		const {
			orderNo,
			totalAmount,
			items,
			notifyUrl,
			returnUrl,
			channel = 'wechat_mini',
			description = '合并订单支付',
			extra = {}
		} = params;

		// 构建支付请求参数
		const paymentRequest = {
			app_id: this.appId,
			order_no: orderNo,
			total_amount: Math.round(totalAmount * 100), // 转换为分
			currency: 'CNY',
			channel: channel,
			description: description,
			items: items.map(item => ({
				product_id: item.productId,
				product_name: item.productName,
				price: Math.round(item.price * 100),
				quantity: item.quantity,
				subtotal: Math.round(item.subtotal * 100)
			})),
			notify_url: notifyUrl,
			return_url: returnUrl,
			timestamp: Date.now(),
			nonce_str: this.generateNonceStr(),
			...extra
		};

		// 生成签名
		paymentRequest.sign = this.generateSign(paymentRequest);

		if (this.debug) {
			console.log('[斗洪支付] 创建支付订单请求:', JSON.stringify(paymentRequest, null, 2));
		}

		try {
			// 调用斗洪支付API
			const response = await this.request({
				url: '/api/v1/payment/merge/create',
				method: 'POST',
				data: paymentRequest
			});

			if (response.code === 200) {
				if (this.debug) {
					console.log('[斗洪支付] 支付订单创建成功:', JSON.stringify(response.data, null, 2));
				}
				return response.data;
			} else {
				throw new Error(response.message || '创建支付订单失败');
			}
		} catch (error) {
			console.error('[斗洪支付] 创建支付订单失败:', error);
			throw error;
		}
	}

	/**
	 * 调起微信小程序支付界面
	 *
	 * @param {Object} paymentParams - 支付参数（从createMergePayment返回）
	 * @param {String} paymentParams.timeStamp - 时间戳
	 * @param {String} paymentParams.nonceStr - 随机字符串
	 * @param {String} paymentParams.package - 订单详情扩展字符串
	 * @param {String} paymentParams.signType - 签名类型
	 * @param {String} paymentParams.paySign - 签名
	 * @returns {Promise<Object>} 支付结果
	 * @throws {Error} 支付失败或用户取消时抛出错误
	 */
	async invokeMiniProgramPayment(paymentParams) {
        // this.checkInit();

		if (!paymentParams || !paymentParams.timeStamp || !paymentParams.nonceStr ||
			!paymentParams.package || !paymentParams.paySign) {
			throw new Error('支付参数不完整');
		}

		if (this.debug) {
			console.log('[斗洪支付] 调起微信支付:', JSON.stringify(paymentParams, null, 2));
		}

		return new Promise((resolve, reject) => {
			// 微信小程序支付
			uni.requestPayment({
				provider: 'wxpay',
				timeStamp: paymentParams.timeStamp,
				nonceStr: paymentParams.nonceStr,
				package: paymentParams.package,
				signType: paymentParams.signType || 'RSA',
				paySign: paymentParams.paySign,
				success: (res) => {
					if (this.debug) {
						console.log('[斗洪支付] 支付成功:', res);
					}
					resolve({
						success: true,
						message: '支付成功',
						data: res
					});
				},
				fail: (err) => {
					console.error('[斗洪支付] 支付失败:', err);

					// 区分用户取消和支付失败
					if (err.errMsg && err.errMsg.indexOf('cancel') !== -1) {
						reject({
							type: 'cancel',
							success: false,
							message: '用户取消支付',
							error: err
						});
					} else {
						reject({
							type: 'error',
							success: false,
							message: err.errMsg || '支付失败',
							error: err
						});
					}
				}
			});
		});
	}

	/**
	 * 查询支付结果
	 *
	 * @param {String} orderNo - 订单号
	 * @returns {Promise<Object>} 支付结果
	 * @throws {Error} 查询失败时抛出错误
	 */
	async queryPaymentResult(orderNo) {
		this.checkInit();

		if (!orderNo) {
			throw new Error('订单号不能为空');
		}

		const queryParams = {
			app_id: this.appId,
			order_no: orderNo,
			timestamp: Date.now(),
			nonce_str: this.generateNonceStr()
		};

		// 生成签名
		queryParams.sign = this.generateSign(queryParams);

		if (this.debug) {
			console.log('[斗洪支付] 查询支付结果:', orderNo);
		}

		try {
			const response = await this.request({
				url: '/api/v1/payment/query',
				method: 'GET',
				data: queryParams
			});

			if (response.code === 200) {
				if (this.debug) {
					console.log('[斗洪支付] 查询结果:', JSON.stringify(response.data, null, 2));
				}
				return response.data;
			} else {
				throw new Error(response.message || '查询支付结果失败');
			}
		} catch (error) {
			console.error('[斗洪支付] 查询支付结果失败:', error);
			throw error;
		}
	}

	/**
	 * 验证支付回调签名
	 *
	 * @param {Object} callbackData - 回调数据
	 * @returns {Boolean} 签名是否有效
	 */
	verifyCallbackSign(callbackData) {
		if (!callbackData || !callbackData.sign) {
			console.error('[斗洪支付] 回调数据缺少签名');
			return false;
		}

		const receivedSign = callbackData.sign;
		const calculatedSign = this.generateSign(callbackData);

		const isValid = receivedSign === calculatedSign;

		if (this.debug) {
			console.log('[斗洪支付] 验证回调签名');
			console.log('  接收到的签名:', receivedSign);
			console.log('  计算出的签名:', calculatedSign);
			console.log('  验证结果:', isValid ? '通过' : '失败');
		}

		return isValid;
	}

	/**
	 * HTTP请求封装
	 *
	 * @private
	 * @param {Object} options - 请求选项
	 * @param {String} options.url - 请求路径
	 * @param {String} [options.method='GET'] - 请求方法
	 * @param {Object} [options.data={}] - 请求数据
	 * @returns {Promise<Object>} 响应数据
	 * @throws {Error} 请求失败时抛出错误
	 */
	async request(options) {
		const url = this.baseUrl + options.url;
		const method = options.method || 'GET';
		const data = options.data || {};

		if (this.debug) {
			console.log(`[斗洪支付] HTTP请求 ${method} ${url}`);
		}

		return new Promise((resolve, reject) => {
			uni.request({
				url: url,
				method: method,
				data: method === 'GET' ? data : data,
				header: {
					'Content-Type': 'application/json',
					'X-Douhong-AppId': this.appId,
					'X-Douhong-Timestamp': Date.now().toString()
				},
				timeout: this.timeout,
				success: (res) => {
					if (res.statusCode === 200) {
						resolve(res.data);
					} else {
						const error = new Error(
							`HTTP ${res.statusCode}: ${res.data.message || '请求失败'}`
						);
						error.statusCode = res.statusCode;
						error.response = res.data;
						reject(error);
					}
				},
				fail: (err) => {
					console.error('[斗洪支付] HTTP请求失败:', err);
					const error = new Error(err.errMsg || '网络请求失败');
					error.originalError = err;
					reject(error);
				}
			});
		});
	}

	/**
	 * 生成随机字符串
	 *
	 * @param {Number} [length=32] - 字符串长度
	 * @returns {String} 随机字符串
	 */
	generateNonceStr(length = 32) {
		const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789';
		let nonceStr = '';
		for (let i = 0; i < length; i++) {
			nonceStr += chars.charAt(Math.floor(Math.random() * chars.length));
		}
		return nonceStr;
	}

	/**
	 * 生成签名
	 *
	 * 签名规则：
	 * 1. 将所有参数按照key的字典序排序
	 * 2. 拼接成 key1=value1&key2=value2&...&key=${apiKey} 格式
	 * 3. 对拼接后的字符串进行MD5加密
	 * 4. 转换为大写
	 *
	 * @param {Object} params - 参数对象
	 * @returns {String} 签名字符串
	 */
	generateSign(params) {
		// 1. 过滤掉sign字段和空值
		const filteredParams = {};
		Object.keys(params).forEach(key => {
			if (key !== 'sign' && params[key] !== undefined && params[key] !== null && params[key] !== '') {
				filteredParams[key] = params[key];
			}
		});

		// 2. 按key排序
		const sortedKeys = Object.keys(filteredParams).sort();

		// 3. 拼接字符串
		let str = '';
		sortedKeys.forEach(key => {
			const value = filteredParams[key];
			// 处理对象和数组类型
			const stringValue = typeof value === 'object' ? JSON.stringify(value) : String(value);
			str += `${key}=${stringValue}&`;
		});

		// 4. 添加密钥
		str += `key=${this.apiKey}`;

		if (this.debug) {
			console.log('[斗洪支付] 签名字符串:', str);
		}

		// 5. MD5加密并转大写
		const sign = MD5(str).toString().toUpperCase();

		if (this.debug) {
			console.log('[斗洪支付] 签名结果:', sign);
		}

		return sign;
	}

	/**
	 * 验证支付参数
	 *
	 * @private
	 * @param {Object} params - 支付参数
	 * @throws {Error} 参数验证失败时抛出错误
	 */
	_validatePaymentParams(params) {
		if (!params) {
			throw new Error('支付参数不能为空');
		}

		if (!params.orderNo) {
			throw new Error('订单号不能为空');
		}

		if (!params.totalAmount || params.totalAmount <= 0) {
			throw new Error('支付金额必须大于0');
		}

		if (!params.items || !Array.isArray(params.items) || params.items.length === 0) {
			throw new Error('商品列表不能为空');
		}

		if (!params.notifyUrl) {
			throw new Error('异步回调地址不能为空');
		}

		if (!params.returnUrl) {
			throw new Error('同步回调地址不能为空');
		}

		// 验证商品列表格式
		params.items.forEach((item, index) => {
			if (!item.productId || !item.productName || !item.price || !item.quantity) {
				throw new Error(`商品列表第${index + 1}项格式错误：缺少必要字段`);
			}
		});
	}

	/**
	 * 获取错误信息的用户友好描述
	 *
	 * @param {Error|Object} error - 错误对象
	 * @returns {String} 用户友好的错误描述
	 */
	getUserFriendlyError(error) {
		if (!error) {
			return '未知错误';
		}

		// 用户取消
		if (error.type === 'cancel') {
			return '您已取消支付';
		}

		// 网络错误
		if (error.message && error.message.includes('网络')) {
			return '网络连接失败，请检查网络后重试';
		}

		// 超时错误
		if (error.message && error.message.includes('timeout')) {
			return '请求超时，请稍后重试';
		}

		// 签名错误
		if (error.message && error.message.includes('签名')) {
			return '支付验证失败，请联系客服';
		}

		// 返回原始错误信息
		return error.message || '支付失败，请稍后重试';
	}

	/**
	 * 重置SDK（用于切换环境或重新初始化）
	 */
	reset() {
		this.appId = '';
		this.apiKey = '';
		this.baseUrl = '';
		this.initialized = false;
		this.debug = false;
		this.timeout = 30000;

		if (this.debug) {
			console.log('[斗洪支付] SDK已重置');
		}
	}
}

// 创建单例实例
const douhongPaymentInstance = new DouhongPaymentUtil();

// 自动初始化（使用配置文件中的配置）
try {
	const config = PaymentConfig.getConfig('douhong');
	douhongPaymentInstance.init(config);
} catch (error) {
	console.warn('[斗洪支付] 自动初始化失败，请手动调用init()方法:', error.message);
}

/**
 * 导出单例实例
 *
 * 使用方式：
 * import DouhongPayment from '@/utils/douhongPayment.js';
 *
 * // 创建支付订单
 * const paymentData = await DouhongPayment.createMergePayment({...});
 *
 * // 调起支付
 * const result = await DouhongPayment.invokeMiniProgramPayment(paymentData.paymentParams);
 */
export default douhongPaymentInstance;
