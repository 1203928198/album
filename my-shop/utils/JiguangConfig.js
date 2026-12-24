/**
 * 极光认证配置
 * ✅ 已启用一键登录功能
 *
 * 注意：生产环境需要真实的极光AppKey
 */

export default {
	// 极光 AppKey（推送与认证同一应用；Master Secret 仅服务端 .env）
	// 控制台：https://www.jiguang.cn/dev/ → 应用 → AppKey
	// 包名须与控制台一致：com.vvweiyun.album
	JIGUANG_APP_KEY: '45864576541c97f2fc33acbd',

	/** APP 交易推送开关（关闭后不初始化 SDK、不上报 RID） */
	PUSH_ENABLED: true,

	// ✅ 已启用极光认证
	ENABLED: true,

	// 极光认证API地址（无需修改）
	API_URL: 'https://api.verification.jpush.cn',

	// 一键登录超时时间（毫秒）
	TIMEOUT: 10000,

	// 调试模式（开发时可设置为true，生产环境必须为false）
	DEBUG: true,

	// 开发模式（开发时设置为true，将模拟极光SDK返回）
	DEVELOPMENT_MODE: true,

	/**
	 * 网络环境检测
	 * @returns {Promise<boolean>} true=移动数据网络，false=WiFi或其他网络
	 */
	checkNetworkType() {
		return new Promise((resolve) => {
			uni.getNetworkType({
				success: (res) => {
					console.log('[极光认证] 当前网络类型:', res.networkType);
					// 移动数据网络：4g, 5g, 3g, 2g
					const isMobileNetwork = ['4g', '5g', '3g', '2g'].includes(res.networkType.toLowerCase());

					// 开发模式下跳过网络检查
					if (this.DEVELOPMENT_MODE) {
						console.log('[极光认证] 开发模式：跳过网络检查');
						resolve(true);
					} else {
						resolve(isMobileNetwork);
					}
				},
				fail: () => {
					console.error('[极光认证] 获取网络类型失败');
					// 开发模式下返回true
					resolve(this.DEVELOPMENT_MODE);
				}
			});
		});
	},

	/**
	 * 显示网络环境提示
	 */
	showNetworkTip() {
		uni.showModal({
			title: '温馨提示',
			content: '一键登录需要使用移动数据网络，请关闭WiFi后重试。或者选择其他登录方式。',
			confirmText: '知道了',
			showCancel: false
		});
	},

	/**
	 * 模拟极光SDK返回（开发模式使用）
	 */
	mockJiguangSDK() {
		return new Promise((resolve) => {
			setTimeout(() => {
				// 模拟获取loginToken
				const mockToken = 'mock_login_token_' + Date.now();
				console.log('[极光认证] 开发模式：模拟返回loginToken:', mockToken);
				resolve({
					code: 6000,
					loginToken: mockToken,
					content: '模拟登录成功'
				});
			}, 1000);
		});
	}
}
