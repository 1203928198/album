/**
 * 错误处理工具类
 *
 * 功能：
 * 1. 统一错误提示
 * 2. 错误日志记录
 * 3. 错误类型识别
 * 4. 用户友好提示
 * 5. 自动重试机制
 *
 * @author Claude - 资深架构师
 */

class ErrorHandler {
	/**
	 * 处理API错误
	 *
	 * @param {Error} error - 错误对象
	 * @param {Object} options - 配置选项
	 * @param {Boolean} options.showToast - 是否显示Toast提示
	 * @param {Boolean} options.logError - 是否记录日志
	 * @param {String} options.context - 错误上下文
	 * @returns {String} 用户友好的错误提示
	 */
	static handleApiError(error, options = {}) {
		const {
			showToast = true,
			logError = true,
			context = '操作'
		} = options;

		// 记录错误日志
		if (logError) {
			console.error(`[${context}] 错误:`, error);
		}

		// 获取用户友好的错误提示
		const message = this.getUserFriendlyMessage(error);

		// 显示Toast提示
		if (showToast) {
			uni.showToast({
				title: message,
				icon: 'none',
				duration: 2000
			});
		}

		return message;
	}

	/**
	 * 获取用户友好的错误提示
	 *
	 * @param {Error} error - 错误对象
	 * @returns {String} 错误提示
	 */
	static getUserFriendlyMessage(error) {
		if (!error) return '操作失败';

		const message = error.message || '';

		// 网络错误
		if (message.includes('网络') || message.includes('Network') || message.includes('network')) {
			return '网络连接失败，请检查网络';
		}

		// 超时错误
		if (message.includes('超时') || message.includes('timeout') || message.includes('Timeout')) {
			return '请求超时，请稍后重试';
		}

		// 服务器错误
		if (error.statusCode >= 500) {
			return '服务器繁忙，请稍后重试';
		}

		// 权限错误
		if (error.statusCode === 401 || error.statusCode === 403) {
			return '登录已过期，请重新登录';
		}

		// 参数错误
		if (error.statusCode === 400) {
			return error.message || '参数错误';
		}

		// 业务错误（直接返回后端消息）
		if (error.code && error.code !== 200) {
			return error.message || '操作失败';
		}

		// 默认错误
		return error.message || '操作失败，请稍后重试';
	}

	/**
	 * 错误重试封装
	 *
	 * @param {Function} apiFunc - API调用函数
	 * @param {Number} maxRetry - 最大重试次数
	 * @param {Number} retryDelay - 重试延迟（毫秒）
	 * @returns {Promise} API调用结果
	 */
	static async retryOnError(apiFunc, maxRetry = 3, retryDelay = 1000) {
		let lastError;

		for (let i = 0; i < maxRetry; i++) {
			try {
				const result = await apiFunc();
				return result;
			} catch (error) {
				lastError = error;

				// 判断是否应该重试
				if (!this.shouldRetry(error)) {
					throw error;
				}

				// 最后一次重试失败，直接抛出错误
				if (i === maxRetry - 1) {
					throw error;
				}

				// 等待后重试
				console.log(`[错误重试] 第${i + 1}次重试...`);
				await new Promise(resolve => setTimeout(resolve, retryDelay * (i + 1)));
			}
		}

		throw lastError;
	}

	/**
	 * 判断错误是否应该重试
	 *
	 * @param {Error} error - 错误对象
	 * @returns {Boolean} 是否应该重试
	 */
	static shouldRetry(error) {
		const message = error.message || '';

		// 网络错误可以重试
		if (message.includes('网络') || message.includes('Network') || message.includes('network')) {
			return true;
		}

		// 超时错误可以重试
		if (message.includes('超时') || message.includes('timeout') || message.includes('Timeout')) {
			return true;
		}

		// 服务器错误可以重试
		if (error.statusCode >= 500) {
			return true;
		}

		// 其他错误不重试
		return false;
	}

	/**
	 * 显示确认对话框
	 *
	 * @param {String} title - 标题
	 * @param {String} content - 内容
	 * @param {Object} options - 配置选项
	 * @returns {Promise<Boolean>} 用户是否确认
	 */
	static showConfirm(title, content, options = {}) {
		return new Promise((resolve) => {
			uni.showModal({
				title: title || '提示',
				content: content,
				confirmText: options.confirmText || '确定',
				cancelText: options.cancelText || '取消',
				success: (res) => {
					resolve(res.confirm);
				},
				fail: () => {
					resolve(false);
				}
			});
		});
	}

	/**
	 * 显示加载提示
	 *
	 * @param {String} title - 提示文字
	 * @param {Boolean} mask - 是否显示遮罩
	 */
	static showLoading(title = '加载中...', mask = true) {
		uni.showLoading({
			title: title,
			mask: mask
		});
	}

	/**
	 * 隐藏加载提示
	 */
	static hideLoading() {
		uni.hideLoading();
	}

	/**
	 * 显示成功提示
	 *
	 * @param {String} title - 提示文字
	 * @param {Number} duration - 持续时间（毫秒）
	 */
	static showSuccess(title = '操作成功', duration = 1500) {
		uni.showToast({
			title: title,
			icon: 'success',
			duration: duration
		});
	}

	/**
	 * 显示错误提示
	 *
	 * @param {String} title - 提示文字
	 * @param {Number} duration - 持续时间（毫秒）
	 */
	static showError(title = '操作失败', duration = 2000) {
		uni.showToast({
			title: title,
			icon: 'none',
			duration: duration
		});
	}

	/**
	 * 错误上报（可集成第三方错误监控）
	 *
	 * @param {Error} error - 错误对象
	 * @param {Object} extra - 额外信息
	 */
	static reportError(error, extra = {}) {
		// ⚠️ P1 #42 - 错误监控集成
		//
		// 当前实现: 仅控制台输出，适合开发调试
		// 生产环境建议: 集成第三方错误监控服务
		//
		// 方案1: 后端API错误日志收集（推荐，无需外部服务）
		// -------------------------------------------------------
		// 优点: 数据自主可控，无需第三方服务费用
		// 实现步骤:
		//   1. 后端实现 POST /api/log/error 接口
		//      - 接收参数: { errorType, message, stack, userAgent, extra, timestamp }
		//      - 存储到数据库error_log表
		//      - 可选：超过一定数量发送告警邮件
		//   2. 前端调用API上报错误
		//      - 使用this.$post('/api/log/error', errorData)
		//      - 失败时仍保留console.error兜底
		//
		// 示例代码（方案1）:
		// try {
		//   const systemInfo = uni.getSystemInfoSync();
		//   const errorData = {
		//     errorType: error.name || 'Error',
		//     message: error.message,
		//     stack: error.stack,
		//     userAgent: `${systemInfo.platform} ${systemInfo.system}`,
		//     extra: {
		//       ...extra,
		//       appVersion: '1.0.0',
		//       page: getCurrentPages().pop().route
		//     },
		//     timestamp: new Date().toISOString()
		//   };
		//
		//   // 异步上报，不阻塞主流程
		//   this.$post('/api/log/error', errorData).catch(err => {
		//     console.warn('[错误上报失败]', err);
		//   });
		// } catch (e) {
		//   console.error('[错误上报异常]', e);
		// }
		//
		//
		// 方案2: 第三方错误监控服务（需外部资源）
		// -------------------------------------------------------
		// 推荐服务:
		//   - Sentry (sentry.io) - 开源，功能强大，支持源码映射
		//   - 腾讯Bugly (bugly.qq.com) - 国内服务，集成简单
		//   - FundebugFrontend (fundebug.com) - 专注前端监控
		//
		// 优点: 专业的错误分析、聚合、告警、趋势分析
		// 缺点: 需要注册账号、获取API密钥、可能有费用
		//
		// Sentry集成示例:
		// 1. 安装SDK: npm install sentry-miniapp
		// 2. 初始化（在app.js中）:
		//    import * as Sentry from 'sentry-miniapp';
		//    Sentry.init({
		//      dsn: 'https://your-dsn@sentry.io/project-id',
		//      environment: 'production',
		//      release: '1.0.0'
		//    });
		// 3. 使用（替换当前TODO代码）:
		//    Sentry.captureException(error, { extra });
		//
		// Bugly集成示例:
		// 1. 引入SDK: 下载Bugly微信小程序SDK
		// 2. 初始化: bugly.init({ appId: 'your-app-id' });
		// 3. 上报错误: bugly.reportException(error, extra);
		//
		//
		// 当前实现（开发环境）:
		// -------------------------------------------------------
		console.error('[错误上报]', {
			error: error,
			message: error.message,
			stack: error.stack,
			extra: extra,
			timestamp: new Date().toISOString()
		});

		// 如需临时启用后端日志上报，可取消注释以下代码：
		// const http = require('./http.js');
		// const systemInfo = uni.getSystemInfoSync();
		// http.post('/api/log/error', {
		//   errorType: error.name || 'Error',
		//   message: error.message,
		//   stack: error.stack,
		//   userAgent: `${systemInfo.platform} ${systemInfo.system}`,
		//   extra: { ...extra, page: getCurrentPages().pop()?.route },
		//   timestamp: new Date().toISOString()
		// }).catch(err => console.warn('[错误上报失败]', err));
	}

	/**
	 * 处理Promise错误
	 * 用于async/await的统一错误处理
	 *
	 * @param {Promise} promise - Promise对象
	 * @param {Object} options - 配置选项
	 * @returns {Promise<[Error|null, any]>} [错误, 结果]元组
	 */
	static async to(promise, options = {}) {
		try {
			const result = await promise;
			return [null, result];
		} catch (error) {
			if (options.logError !== false) {
				console.error('[Promise错误]:', error);
			}

			if (options.showToast) {
				this.handleApiError(error, {
					showToast: true,
					context: options.context || '操作'
				});
			}

			return [error, null];
		}
	}
}

export default ErrorHandler;
