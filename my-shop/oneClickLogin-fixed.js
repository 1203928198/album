// ========================================
// 极光一键登录修复代码
// 复制以下代码替换 login.vue 第284-385行
// ========================================

// 一键登录（极光认证）
async oneClickLogin() {
	// 检查是否同意协议
	if (!this.checked) {
		uni.showToast({
			title: '请先同意服务条款',
			icon: 'none'
		});
		return;
	}

	// 检查极光认证是否启用
	if (!JiguangConfig.ENABLED) {
		uni.showModal({
			title: '提示',
			content: '一键登录功能暂未开通，请使用其他登录方式',
			confirmText: '使用手机号登录',
			success: (res) => {
				if (res.confirm) {
					this.loginType = 'phone';
				}
			}
		});
		return;
	}

	try {
		// 1. 检查网络环境（开发模式会自动跳过）
		const isMobileNetwork = await JiguangConfig.checkNetworkType();
		if (!isMobileNetwork) {
			JiguangConfig.showNetworkTip();
			return;
		}

		// 2. 显示加载提示
		uni.showLoading({
			title: '正在登录...',
			mask: true
		});

		// 3. 调用极光认证SDK或模拟SDK
		let loginResult;

		if (JiguangConfig.DEVELOPMENT_MODE) {
			// 开发模式：使用模拟SDK
			console.log('[极光认证] 使用开发模式（模拟SDK）');
			loginResult = await JiguangConfig.mockJiguangSDK();
		} else {
			// 生产模式：调用真实的极光认证SDK
			console.log('[极光认证] 使用生产模式（真实SDK）');

			const jVerificationModule = uni.requireNativePlugin('JVerification-UniPlugin');

			// 初始化极光认证
			loginResult = await new Promise((resolve, reject) => {
				jVerificationModule.init({
					appKey: JiguangConfig.JIGUANG_APP_KEY,
					time: JiguangConfig.TIMEOUT
				}, (result) => {
					console.log('[极光认证] 初始化结果:', result);

					if (result.code === 0) {
						// 初始化成功，调起一键登录
						jVerificationModule.loginAuth({
							autoFinish: false
						}, (res) => {
							console.log('[极光认证] 登录结果:', res);

							if (res.code === 6000) {
								// 用户点击授权按钮，获取到loginToken
								resolve(res);
							} else if (res.code === 6001) {
								// 用户取消授权
								reject({ code: 6001, message: '用户取消登录' });
							} else {
								// 登录失败
								reject({ code: res.code, message: res.content });
							}
						});
					} else {
						// 初始化失败
						reject({ code: result.code, message: '初始化失败' });
					}
				});
			});
		}

		// 4. 处理登录结果
		if (loginResult.code === 6000) {
			this.handleJiguangLoginSuccess(loginResult.loginToken);
		} else {
			throw new Error(loginResult.message || '登录失败');
		}

	} catch (error) {
		uni.hideLoading();
		console.error('[极光认证] 错误:', error);

		if (error.code === 6001) {
			// 用户主动取消，不显示错误提示
			console.log('[极光认证] 用户取消登录');
		} else {
			this.handleJiguangLoginError(error.code, error.message);
		}
	}
},
