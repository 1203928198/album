<template>
	<view class="viewport" :style="{'paddingTop':statusBarHeight+10+'px'}">
		<view class="header" @click="back">
			<u-icon name="arrow-left" color='#333' size="45"></u-icon>
		</view>
		<view class="login">
			<view class="title">
				{{loginType === 'phone' ? '手机快捷登录' : '账号密码登录'}}
			</view>
			<view class="form-container">
				<!-- 手机验证码登录 -->
				<template v-if="loginType === 'phone'">
					<input clearable class="input" type="text" v-model="phone" placeholder="请输入手机号码" />
					<view class="code-input-container">
						<input class="input code-input" type="text" v-model="code" placeholder="请输入验证码" />
						<button class="get-code-btn" :disabled="countdown > 0" @tap="getVerificationCode">
							{{ countdown > 0 ? `${countdown}s后获取` : '获取验证码' }}
						</button>
					</view>
				</template>

				<!-- 账号密码登录 -->
				<template v-else>
					<input class="input" type="text" v-model="account" placeholder="请输入账号/手机号" />
					<input class="input" type="password" v-model="password" placeholder="请输入密码" />
				</template>

				<button class="login-btn" :disabled="phoneLoginPending" @tap="handleLogin">{{loginType === 'phone' ? '登录' : '账号登录'}}</button>

				<!-- 本机号码一键登录入口 -->
				<view class="oneclick-login" v-if="false" @tap="oneClickLogin">
					<image src="/static/phoneLogin.png" class="oneclick-icon"></image>
					<text class="oneclick-text">本机号码一键登录</text>
				</view>
			</view>

			<!-- 切换登录方式 -->
			<view class="switch-login" @tap="toggleLoginType">
				<text class="switch-text">{{loginType === 'phone' ? '账号登录' : '手机快捷登录'}}</text>
			</view>

			<!-- 第三方登录 -->
			<view class="third-login" v-show="false">
				<view class="divider">
					<view class="line"></view>
					<text class="divider-text">第三方登录</text>
					<view class="line"></view>
				</view>
				<view class="third-icons">
					<view class="third-icon-item">
						<image src="https://qaw.wwyxc.xyz/api/files/images/public/wechat.png" class="third-icon-img"></image>
					</view>
				</view>
			</view>

			<!-- 登录协议 -->
			<view class="agreement">
				<view class="custom-checkbox" @tap="toggleAgreement">
					<view class="checkbox-inner" :class="{'checked': agreed}">
						<u-icon v-if="agreed" name="checkmark" color="#ffffff" size="16"></u-icon>
					</view>
				</view>
				<view class="agreement-text">
					登录即代表已阅读并同意
					<text class="link" @tap="openUserAgreement">《用户服务协议》</text>
					和
					<text class="link" @tap="openPrivacyPolicy">《隐私政策》</text>
				</view>
			</view>
		</view>
		<!-- #ifdef MP-WEIXIN -->
		<view v-if="showRegistrationProfile" class="registration-mask">
			<form class="registration-panel" @submit="saveRegistrationProfile">
				<view class="registration-title">完善资料</view>
				<view class="registration-hint">头像和昵称均可选填，也可以稍后设置</view>
				<button class="registration-avatar" open-type="chooseAvatar" :disabled="registrationSaving" @chooseavatar="chooseRegistrationWechatAvatar">
					<image v-if="registrationAvatarPreview" :src="registrationAvatarPreview" mode="aspectFill" @error="registrationAvatarPreview = ''" />
					<u-icon v-else name="account-fill" size="76" color="#a3aab5" />
				</button>
				<view class="registration-hint">点击头像选择微信头像</view>
				<view class="registration-avatar-actions">
					<button :disabled="registrationSaving" @tap="chooseRegistrationPhoto('album')">相册上传</button>
					<button :disabled="registrationSaving" @tap="chooseRegistrationPhoto('camera')">拍照</button>
				</view>
				<input class="registration-nickname" name="nickname" type="nickname" v-model="registrationNickname" maxlength="50" :disabled="registrationSaving" placeholder="使用微信昵称或手动输入（选填）" />
				<view v-if="registrationError" class="registration-error">{{ registrationError }}</view>
				<button class="registration-save" form-type="submit" :loading="registrationSaving" :disabled="registrationSaving">保存并继续</button>
				<button class="registration-skip" :disabled="registrationSaving" @tap="finishRegistrationProfile">{{ registrationUploadedAvatar ? '使用已保存的资料继续' : '暂时跳过' }}</button>
			</form>
		</view>
		<!-- #endif -->
	</view>
</template>

<script>
	import baseURL from '../../utils/BaseUrl.js'
	import { consumePostLoginRedirect } from '../../utils/login-redirect.js'
	import { resetLoginRedirectFlag } from '../../utils/http.js'
	const APP_LOGIN_AGREEMENT_STORAGE_KEY = 'app_login_agreement_checked'

	export default {
		data() {
			return {
				loginType: 'phone', // 登录方式：phone-手机验证码，account-账号密码
				phoneLoginPending: false,
				// #ifdef MP-WEIXIN
				showRegistrationProfile: false,
				registrationLoginData: null,
				registrationAuth: null,
				registrationNickname: '',
				registrationAvatarPath: '',
				registrationAvatarPreview: '',
				registrationUploadedAvatar: null,
				registrationSaving: false,
				registrationContinuing: false,
				registrationDisposed: false,
				registrationError: '',
				// #endif
				statusBarHeight: 0, // 状态栏高度
				statusBarWidth: 0,
				phone: '', // 手机号
				code: '', // 验证码
				account: '', // 账号
				password: '', // 密码
				countdown: 0, // 验证码倒计时
				timer: null, // 定时器
				// #ifdef MP-WEIXIN
				agreed: false, // 小程序默认不勾选，需用户手动确认
				// #endif
				// #ifndef MP-WEIXIN
				agreed: true, // 默认同意协议
				// #endif
				baseImgUrl: baseURL // 基础图片URL
			}
		},
		mounted() {
			this.calculateNavBarHeight()
			// #ifdef APP-PLUS || MP-WEIXIN
			this.agreed = uni.getStorageSync(APP_LOGIN_AGREEMENT_STORAGE_KEY) === true
			// #endif
		},
		beforeDestroy() {
			// #ifdef MP-WEIXIN
			this.registrationDisposed = true;
			// #endif
			// 清除定时器
			if (this.timer) {
				clearInterval(this.timer)
			}
		},
		// #ifdef MP-WEIXIN
		onUnload() {
			this.registrationDisposed = true;
		},
		onBackPress() {
			return this.registrationSaving;
		},
		// #endif
		methods: {
			// 返回
			back() {
				// #ifdef MP-WEIXIN
				if (this.registrationSaving) return;
				if (this.showRegistrationProfile) { this.finishRegistrationProfile(); return; }
				// #endif
				// 返回上一页，如果没有上一页则跳转到首页
				const pages = getCurrentPages()
				if (pages.length > 1) {
					uni.navigateBack()
				} else {
					uni.switchTab({
						url: '/pages/index/index'
					})
				}
			},
			// 本机号码一键登录
			oneClickLogin() {
				uni.navigateTo({
					url: "/pages/login/phoneLogin",
				})
			},
			// 获取系统信息
			calculateNavBarHeight() {
				// 获取系统信息
				const systemInfo = uni.getSystemInfoSync()
				this.statusBarHeight = systemInfo.statusBarHeight
				/* #ifdef MP-WEIXIN */
				if (uni.getMenuButtonBoundingClientRect) {
					let menuButtonInfo = uni.getMenuButtonBoundingClientRect()
					this.statusBarWidth = menuButtonInfo.height
					console.log('statusBarWidth', systemInfo)
				}
				/* #endif */
			},
			// 切换登录方式
			toggleLoginType() {
				this.loginType = this.loginType === 'phone' ? 'account' : 'phone';
			},
			// 获取验证码
			getVerificationCode() {
				if (!this.phone) {
					uni.showToast({
						title: '请输入手机号码',
						icon: 'none'
					})
					return
				}

				if (!/^1[3-9]\d{9}$/.test(this.phone)) {
					uni.showToast({
						title: '请输入正确的手机号码',
						icon: 'none'
					})
					return
				}

				// 调用后端发送验证码接口
				this.$post('/user/auth/sendSmsCode', {
					phone: this.phone
				}, {
					loadingText: '发送中...'
				}).then(data => {
					console.log('验证码发送成功', data)
					uni.showToast({
						title: '验证码已发送',
						icon: 'success'
					})

					// 开始倒计时
					this.countdown = 60
					this.timer = setInterval(() => {
						if (this.countdown <= 0) {
							clearInterval(this.timer)
							return
						}
						this.countdown--
					}, 1000)
				}).catch(err => {
					console.error('验证码发送失败', err)
					uni.showToast({
						title: err.message || '验证码发送失败',
						icon: 'none',
						duration: 2000
					})
				})
			},
			// 处理登录
			handleLogin() {
				if (this.loginType === 'phone') {
					this.phoneLogin();
				} else {
					this.accountLogin();
				}
			},
			// 手机号登录
			phoneLogin() {
				if (this.phoneLoginPending) return;
				if (!this.phone || !this.code) {
					uni.showToast({
						title: '请输入手机号和验证码',
						icon: 'none'
					})
					return
				}

				if (!this.agreed) {
					uni.showToast({
						title: '请先同意服务协议',
						icon: 'none'
					})
					return
				}

				// 调用后端手机号快捷登录接口
				this.phoneLoginPending = true;
				this.$post('/user/auth/phoneQuickLogin', {
					phone: this.phone,
					smsCode: this.code
				}, {
					loadingText: '登录中...',
					timeout: 15000
				}).then(data => {
					this.handlePhoneLoginSuccess(data.data);
				}).catch(err => {
					console.error('手机号登录失败', err)
					uni.showToast({
						title: err.message || '登录失败，请重试',
						icon: 'none',
						duration: 2000
					})
				}).finally(() => { this.phoneLoginPending = false; })
			},
			// 处理手机号登录成功（检查微信绑定状态）
			handlePhoneLoginSuccess(data) {
				// #ifdef MP-WEIXIN
				if (this.registrationDisposed) return;
				// #endif
				console.log('手机号登录成功', data);
				uni.setStorageSync('loginMethod', 'phone');
				// #ifdef MP-WEIXIN
				if (data.isNewUser === true) {
					this.saveLoginData(data);
					this.registrationLoginData = data;
					this.registrationAuth = { token: uni.getStorageSync('token'), id: String(uni.getStorageSync('id')) };
					this.registrationNickname = '';
					this.registrationAvatarPath = '';
					this.registrationAvatarPreview = data.user.avatarUrl || '';
					this.registrationUploadedAvatar = null;
					this.registrationError = '';
					this.registrationContinuing = false;
					this.showRegistrationProfile = true;
					return;
				}
				// #endif
				this.continuePhoneLogin(data);
			},
			continuePhoneLogin(data) {

				// 检查微信绑定状态：hasWechat = !!openid
				const hasWechat = !!(data.user && (data.user.openid || data.user.unionid));

				if (!hasWechat) {
					// 未绑定微信，弹窗提示
					uni.showModal({
						title: '提示',
						content: '该手机号还需绑定微信来登录',
						confirmText: '绑定微信',
						cancelText: '取消',
						success: (res) => {
							if (res.confirm) {
								// 先保存 token 和用户信息
								this.saveLoginData(data);
								// 跳转到绑定微信页面
								uni.navigateTo({
									url: '/subpages/account/bindWechat'
								});
							} else {
								// 取消，仍保存数据并进入系统
								this.saveLoginData(data);
								this.completeLogin();
							}
						}
					});
				} else {
					// 已绑定微信，直接登录成功
					this.saveLoginData(data);
					this.completeLogin();
				}
			},
			// #ifdef MP-WEIXIN
			isRegistrationContextCurrent() {
				return !this.registrationDisposed && this.registrationAuth &&
					this.registrationAuth.token === uni.getStorageSync('token') &&
					this.registrationAuth.id === String(uni.getStorageSync('id'));
			},
			chooseRegistrationWechatAvatar(event) {
				const path = event && event.detail && event.detail.avatarUrl;
				if (path) this.setRegistrationAvatar(path);
			},
			setRegistrationAvatar(path) {
				if (this.registrationSaving || !this.isRegistrationContextCurrent()) return;
				this.registrationAvatarPath = path;
				this.registrationAvatarPreview = path;
				this.registrationUploadedAvatar = null;
				this.registrationError = '';
			},
			chooseRegistrationPhoto(source) {
				if (this.registrationSaving || !this.isRegistrationContextCurrent()) return;
				uni.chooseImage({ count: 1, sourceType: [source],
					success: result => { if (result.tempFilePaths && result.tempFilePaths[0]) this.setRegistrationAvatar(result.tempFilePaths[0]); },
					fail: error => { if (!/cancel/i.test(error.errMsg || '')) uni.showToast({ title: '选择图片失败，请重试', icon: 'none' }); }
				});
			},
			applyRegistrationUserPatch(patch) {
				if (!this.isRegistrationContextCurrent()) return;
				this.registrationLoginData.user = { ...this.registrationLoginData.user, ...patch };
				uni.setStorageSync('userInfo', { ...(uni.getStorageSync('userInfo') || {}), ...patch });
			},
			async saveRegistrationProfile(event) {
				if (this.registrationSaving || this.registrationContinuing) return;
				if (!this.isRegistrationContextCurrent()) {
					uni.showToast({ title: '登录状态已变化，请重新登录', icon: 'none' }); return;
				}
				const values = event && event.detail && event.detail.value;
				const nickname = String(values && values.nickname != null ? values.nickname : this.registrationNickname).trim();
				if (nickname.length > 50) { this.registrationError = '昵称不能超过50个字符'; return; }
				this.registrationNickname = nickname;
				this.registrationSaving = true;
				this.registrationError = '';
				let completed = false;
				try {
					if (this.registrationAvatarPath && !this.registrationUploadedAvatar) {
						const response = await this.$image.upload('/local-file/upload/dto', this.registrationAvatarPath,
							{ path: 'images/avatar', sourceType: 1 },
							{ showLoading: false, header: { Authorization: this.registrationAuth.token } });
						if (!this.isRegistrationContextCurrent()) return;
						if (!response || response.success === false || Number(response.code) !== 200 || !response.data || !response.data.docId || !response.data.fileUrl) {
							throw new Error(response && response.message || '头像上传失败，请重试');
						}
						this.registrationUploadedAvatar = response.data;
						this.applyRegistrationUserPatch({ avatarUrl: response.data.fileUrl, avatarName: response.data.storedFileName || response.data.filePath, avatarDocId: response.data.docId });
						this.registrationAvatarPreview = response.data.fileUrl;
					}
					if (nickname && nickname !== this.registrationLoginData.user.nickname) {
						const response = await this.$post('/user/profile', { nickname },
							{ showLoading: false, showError: false, authToken: this.registrationAuth.token, skipAuthRedirect: true });
						if (!this.isRegistrationContextCurrent()) return;
						if (!response || response.success === false || Number(response.code) !== 200 || response.data === false) {
							throw new Error(response && response.message || '昵称保存失败，请重试');
						}
						this.applyRegistrationUserPatch({ nickname });
					}
					completed = true;
				} catch (error) {
					if (this.isRegistrationContextCurrent()) {
						this.registrationError = this.registrationUploadedAvatar
							? '头像已保存，昵称未保存成功，请重试或使用当前资料继续'
							: (error.message || '保存失败，请重试，也可以暂时跳过');
					}
				} finally {
					if (!this.registrationDisposed) this.registrationSaving = false;
				}
				if (completed && this.isRegistrationContextCurrent()) this.finishRegistrationProfile();
			},
			finishRegistrationProfile() {
				if (this.registrationSaving || this.registrationContinuing || !this.isRegistrationContextCurrent()) return;
				this.registrationContinuing = true;
				this.showRegistrationProfile = false;
				this.continuePhoneLogin(this.registrationLoginData);
			},
			// #endif
			// 账号密码登录
			accountLogin() {
				if (!this.account || !this.password) {
					uni.showToast({
						title: '请输入账号和密码',
						icon: 'none'
					})
					return
				}

				if (!this.agreed) {
					uni.showToast({
						title: '请先同意服务协议',
						icon: 'none'
					})
					return
				}
				// 发送到后端进行登录验证
				this.$post('/user/auth/adminLogin', {
					account:this.account,
					password:this.password
				}, {
					loadingText: '登录中...',
					timeout: 15000 // 增加超时时间到15秒
				}).then(data => {
					uni.setStorageSync('loginMethod', 'account');
					this.handleLoginSuccess(data.data);
				}).catch(err => {
					console.error('微信登录请求失败', err);
					// 详细记录错误信息
					if (err.response) {
						console.error('错误响应详情:', err.response);
					}
					let errMsg = '登录失败，请重试';
					if (err && err.message) {
						errMsg = err.message;
					}
					uni.showToast({
						title: errMsg,
						icon: 'none',
						duration: 2000
					});
				});

			},
			// 处理登录成功
			handleLoginSuccess(data) {
				this.saveLoginData(data);
				this.completeLogin();
			},
			// 切换协议勾选
			toggleAgreement() {
				this.agreed = !this.agreed;
				// #ifdef APP-PLUS || MP-WEIXIN
				uni.setStorageSync(APP_LOGIN_AGREEMENT_STORAGE_KEY, this.agreed)
				// #endif
			},
			// 打开用户服务协议
			openUserAgreement() {
				uni.navigateTo({
					url: '/subpages/agreement/user-agreement'
				});
			},
			// 打开隐私政策
			openPrivacyPolicy() {
				uni.navigateTo({
					url: '/subpages/agreement/privacy-policy'
				});
			},
			// 保存登录数据（token 和用户信息）
			saveLoginData(data) {
				console.log('[登录] 保存登录数据', data);

				// 统一 token 格式，确保有 Bearer 前缀
				const token = data.token;
				const tokenWithBearer = token.startsWith('Bearer ') ? token : `Bearer ${token}`;

				// 同步保存 token 和用户信息
				try {
					uni.setStorageSync('token', tokenWithBearer);
					uni.setStorageSync('id', data.user.userId);
					uni.setStorageSync('userInfo', data.user);
					uni.setStorageSync('__known_user__', true);

					// 保存绑定状态
					const hasPhone = !!(data.user && data.user.phone);
					const hasWechat = !!(data.user && (data.user.openid || data.user.unionid));
					uni.setStorageSync('hasPhone', hasPhone);
					uni.setStorageSync('hasWechat', hasWechat);

					console.log('[登录] Token 已同步保存:', tokenWithBearer.substring(0, 20) + '...');
					console.log('[登录] 用户 ID 已保存:', data.user.userId);
					console.log('[登录] 绑定状态 - hasPhone:', hasPhone, 'hasWechat:', hasWechat);
				} catch (e) {
					console.error('[登录] Token 保存失败:', e);
					throw e;
				}

				// 设置头像 URL
				if (data.user && data.user.avatarName) {
					this.avatarUrl = `${this.baseImgUrl}/avatar/${data.user.avatarName}`;
					console.log('[登录] 设置头像 URL:', this.avatarUrl);
				}
			},
			// 完成登录（跳转）
			completeLogin() {
				console.log('[登录] 准备跳转首页...');

				// 清除 401 跳转标记
				resetLoginRedirectFlag();

				// 立即跳转
				const targetUrl = consumePostLoginRedirect() || "/pages/index/index"
				uni.reLaunch({
					url: targetUrl,
					success: () => {
						console.log('[登录] 跳转首页成功');
						setTimeout(() => {
							uni.showToast({
								title: '登录成功',
								icon: 'success',
								duration: 1500
							});
						}, 300);
					},
					fail: (err) => {
						console.error('[登录] 跳转首页失败:', err);
						uni.showToast({
							title: '跳转失败，请重试',
							icon: 'none'
						});
					}
				});
			},
		}
	}
</script>

<style scoped lang="scss">
	/* #ifdef MP-WEIXIN */
	.registration-mask {
		position: fixed; inset: 0; z-index: 1000;
		display: flex; align-items: center; justify-content: center;
		padding: 32rpx; background: rgba(0, 0, 0, 0.45); box-sizing: border-box;
	}
	.registration-panel {
		width: 100%; max-height: 85vh; overflow-y: auto; box-sizing: border-box;
		padding: 40rpx 32rpx; border-radius: 24rpx; background: #fff;
	}
	.registration-title { text-align: center; font-size: 36rpx; font-weight: 600; color: #333; }
	.registration-hint { text-align: center; margin-top: 16rpx; font-size: 24rpx; color: #8993a2; }
	.registration-avatar {
		width: 140rpx; height: 140rpx; padding: 0; margin: 28rpx auto 0;
		border-radius: 50%; display: flex; align-items: center; justify-content: center;
		background: #f3f5f7; overflow: hidden;
	}
	.registration-avatar image { width: 100%; height: 100%; }
	.registration-avatar-actions { display: flex; justify-content: center; margin: 14rpx 0 24rpx; gap: 32rpx; }
	.registration-avatar-actions button { padding: 0; margin: 0; background: transparent; font-size: 26rpx; color: #07c160; }
	.registration-nickname { height: 84rpx; padding: 0 20rpx; background: #f5f6f7; border-radius: 12rpx; font-size: 28rpx; }
	.registration-error { margin-top: 20rpx; font-size: 24rpx; line-height: 36rpx; color: #cc573e; }
	.registration-save { margin-top: 28rpx; background: #07c160; color: #fff; border-radius: 44rpx; font-size: 30rpx; }
	.registration-skip { margin-top: 12rpx; background: transparent; color: #8993a2; font-size: 26rpx; }
	.registration-panel button::after { border: none; }
	/* #endif */
	.viewport {
		display: flex;
		flex-direction: column;
		height: 100vh;
		padding: 0 40rpx;
		box-sizing: border-box;
		background-color: #fff;
	}

	.header {
		display: flex;
		align-items: center;
		margin-bottom: 20rpx;
	}

	.login {
		flex: 1;
		display: flex;
		flex-direction: column;
		padding: 30rpx 0;
	}

	.title {
		font-size: 40rpx;
		font-weight: 700;
		margin-bottom: 60rpx;
		color: #333;
	}

	.form-container {
		margin-bottom: 30rpx;
	}

	.input {
		width: 100%;
		height: 90rpx;
		font-size: 30rpx;
		border-bottom: 1px solid #eee;
		padding-left: 20rpx;
		margin-bottom: 30rpx;
		box-sizing: border-box;
		color: #333;
	}

	.code-input-container {
		position: relative;
		display: flex;
		align-items: center;
		margin-bottom: 30rpx;
	}

	.code-input {
		padding-right: 200rpx;
	}

	.get-code-btn {
		position: absolute;
		right: 0;
		top: 10rpx;
		width: 180rpx;
		height: 60rpx;
		line-height: 60rpx;
		font-size: 26rpx;
		color: #fff;
		background-color: #222;
		border: none;
		border-radius: 6rpx;
		text-align: center;
		padding: 0;

		&[disabled] {
			background-color: #999;
		}
	}

	.login-btn {
		width: 100%;
		height: 90rpx;
		line-height: 90rpx;
		font-size: 32rpx;
		color: #fff;
		background-color: #06c05f;
		border-radius: 8rpx;
		margin: 60rpx 0 10rpx;
		text-align: center;
	}

	.oneclick-login {
		display: flex;
		align-items: center;
		justify-content: center;
		margin: 0;
		padding: 15rpx 0;
	}

	.oneclick-icon {
		width: 40rpx;
		height: 40rpx;
		margin-right: 10rpx;
	}

	.oneclick-text {
		font-size: 28rpx;
		color: #45c160;
	}

	.switch-login {
		display: flex;
		justify-content: center;
		margin: 20rpx 0;
	}

	.switch-text {
		font-size: 28rpx;
		color: #06c05f;
	}

	.third-login {
		margin-top: auto;
		padding: 40rpx 0;
	}

	.divider {
		display: flex;
		align-items: center;
		justify-content: center;
		margin-bottom: 40rpx;
	}

	.line {
		height: 1px;
		width: 80rpx;
		background-color: #ddd;
	}

	.divider-text {
		font-size: 24rpx;
		color: #999;
		margin: 0 20rpx;
	}

	.third-icons {
		display: flex;
		justify-content: center;
	}

	.third-icon-item {
		width: 80rpx;
		height: 80rpx;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.third-icon-img {
		width: 60rpx;
		height: 60rpx;
	}

	.agreement {
		display: flex;
		align-items: center;
		justify-content: center;
		margin: 40rpx 0 20rpx;
	}

	.custom-checkbox {
		width: 36rpx;
		height: 36rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		margin-right: 10rpx;
	}

	.checkbox-inner {
		width: 28rpx;
		height: 28rpx;
		border-radius: 50%;
		border: 1rpx solid #ddd;
		display: flex;
		align-items: center;
		justify-content: center;
		transition: all 0.2s;

		&.checked {
			background-color: #45c160;
			border-color: #45c160;
		}
	}

	.agreement-text {
		font-size: 24rpx;
		color: #999;
	}

	.link {
		color: #45c160;
	}
</style>
