<template>
	<scroll-view scroll-y class="withdraw-container" :style="{ height: 'calc(100vh - var(--window-top, 0px))' }"
		:refresher-enabled="_refresherEnabled"
		<!-- #ifdef APP-PLUS -->
		:refresher-default-style="_appRefreshStyle"
		<!-- #endif -->
		:refresher-triggered="refreshTriggered"
		@refresherrefresh="onScrollViewRefresh">
	<!-- #ifdef APP-PLUS -->
	<view v-if="refreshTriggered" class="app-refresh-indicator">
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
	</view>
	<!-- #endif -->

		<view class="withdraw-content">
			<view class="balance-info">
				<text class="label">{{ accountType === 1 ? '可提现金额' : '可提现佣金' }}</text>
				<text class="amount">¥ {{ withdrawableBalance }}</text>
				<text v-if="!canWithdraw" class="no-withdraw-tip">余额不足，暂不可提现</text>
			</view>

			<!-- 佣金提现显示收款账户 -->
			<view v-if="accountType === 2" class="card-select account-select">
				<view class="card-left">
					<image :src="userAvatar || '/static/default-avatar.png'" class="account-avatar" mode="aspectFill" @error="onUserAvatarError"></image>
					<view class="card-info">
						<text class="bank-name">{{ userNickname || '微信用户' }}</text>
						<text class="card-number">默认提现至您登录微微云相册的微信</text>
					</view>
				</view>
			</view>

			<!-- 自营余额提现显示银行卡 -->
			<view v-else class="card-select" @click="navigateTo('bankCardList')">
				<view class="card-left">
					<image :src="selectedCard.bankIcon" class="bank-icon" mode="aspectFit" @error="onBankIconError"></image>
					<view class="card-info">
						<text class="bank-name">{{ selectedCard.bankName }}</text>
						<text class="card-number">{{ selectedCard.cardNumber }}</text>
					</view>
				</view>
				<u-icon name="arrow-right" size="24" color="#999"></u-icon>
			</view>
			
			<view class="amount-input" :class="{ 'disabled': !canWithdraw }">
				<view class="input-label">提现金额</view>
				<view class="input-wrapper">
					<text class="currency">¥</text>
					<input
						type="number"
						placeholder="请输入提现金额"
						v-model="withdrawAmount"
						@input="validateAmount"
						placeholder-class="placeholder"
						:disabled="!canWithdraw"
					/>
				</view>
				<!-- ✅ P1-PROFILE-11修复: 添加错误提示显示 -->
				<text v-if="amountError" class="error-tip">{{ amountError }}</text>
				<view class="amount-tips">
					<text class="tip-text">最低提现金额{{ minWithdrawAmount }}元</text>
					<text class="all-withdraw" @click="withdrawAll">全部提现</text>
				</view>
			</view>

			<button
				class="submit-btn"
				:disabled="!canSubmit || submitting"
				@click="submitWithdraw"
			>
				{{ submitting ? '提交中...' : '确认提现' }}
			</button>

		</view>
	</scroll-view>
</template>

<script>
	import { resolveBankIcon, DEFAULT_BANK_ICON } from '@/utils/bankIcon.js';
    import { normalizeImageUrl } from '@/utils/imageUrl.js';
    import { uploadUrl } from '@/utils/BaseUrl.js';
	import { launchAppMiniProgramPage } from '@/utils/paymentBridge.js'
	export default {
		data() {
			return {
				accountType: 1, // 账户类型：1-自营账户，2-佣金账户
				withdrawableBalance: '0.00',
				minWithdrawAmount: 0.1,  // 最低提现0.1元
				withdrawAmount: '',
				selectedCard: {
					cardId: null,
					bankName: '未绑定银行卡',
					bankIcon: DEFAULT_BANK_ICON,
					cardNumber: ''
				},
				loading: false,
				submitting: false,
				// 用户头像和昵称
				userAvatar: '',
				userNickname: '',
				// ✅ P1-PROFILE-11修复: 添加金额验证状态
				amountError: '',      // 金额错误提示信息
				isAmountValid: false  // 金额是否有效
			}
		},
		computed: {
			// 判断余额是否可提现（大于最低提现金额才可提现）
			canWithdraw() {
				return parseFloat(this.withdrawableBalance) >= this.minWithdrawAmount;
			},
			// ✅ P1-PROFILE-11修复: 改进canSubmit逻辑
			canSubmit() {
				// 佣金提现不需要银行卡
				if (this.accountType === 2) {
					return this.canWithdraw &&
						   this.isAmountValid &&
						   parseFloat(this.withdrawAmount) > 0;
				}
				// 余额提现需要银行卡
				return this.canWithdraw &&
					   this.selectedCard.cardId &&
					   this.isAmountValid &&
					   parseFloat(this.withdrawAmount) > 0;
			}
		},
		onLoad(options) {
			// 接收账户类型参数
			if (options.accountType) {
				this.accountType = parseInt(options.accountType);
			}
			uni.setNavigationBarTitle({ title: this.accountType === 1 ? '余额提现' : '佣金提现' });
			this.loadWalletInfo();
			if (this.accountType === 2) {
				this.loadUserInfo();
			}
		},
		methods: {
            walletAvatar(value) {
                const url = value == null ? '' : String(value).trim();
                return (/^https?:\/\//i.test(url) ? url : normalizeImageUrl(url, uploadUrl)) || '/static/default-avatar.png';
            },

			// 加载用户昵称和头像
			async loadUserInfo() {
				try {
					const res = await this.$get('/user/profile', {}, { showLoading: false });
					if (res && res.data) {
						this.userNickname = res.data.nickname || res.data.userName || '';
                        this.userAvatar = this.walletAvatar(res.data.avatarUrl || res.data.avatarName);
					}
				} catch (e) {
					console.error('加载用户信息失败:', e);
				}
			},
			onUserAvatarError() {
				this.userAvatar = '/static/default-avatar.png';
			},

			/**
			 * 加载钱包信息和默认银行卡
			 */
			async loadWalletInfo() {
				this.loading = true;
				try {
					const res = await this.$get('/wallet/overview', {}, {
						showLoading: false
					});

					if (res.code === 200 && res.data) {
						// 根据账户类型设置可提现余额
						if (this.accountType === 1) {
							// 自营账户
							this.withdrawableBalance = res.data.selfBalance || '0.00';
						} else {
							// 佣金账户
							this.withdrawableBalance = res.data.commissionBalance || '0.00';
						}

						// 设置默认银行卡
						if (res.data.defaultBankCard) {
							// 如果有默认卡，需要获取完整卡信息
							await this.loadDefaultCard();
						}
					}
				} catch (error) {
					console.error('加载钱包信息失败:', error);
					uni.showToast({
						title: '加载失败',
						icon: 'none'
					});
				} finally {
					this.loading = false;
				}
			},

			/**
			 * 加载默认银行卡详细信息
			 */
			async loadDefaultCard() {
				try {
					const res = await this.$get('/wallet/bankcards', {}, {
						showLoading: false
					});

					if (res.code === 200 && res.data && res.data.length > 0) {
						// 找到默认卡
						const defaultCard = res.data.find(card => card.isDefault === true);

						if (defaultCard) {
							this.selectedCard = {
								cardId: defaultCard.id,
								bankName: defaultCard.bankName,
								bankIcon: resolveBankIcon(defaultCard.bankName),
								cardNumber: `${defaultCard.cardType || '储蓄卡'}(尾号${defaultCard.cardNumberMasked ? defaultCard.cardNumberMasked.slice(-4) : '****'})`
							};
						}
					}
				} catch (error) {
					console.error('加载默认银行卡失败:', error);
				}
			},

			onBankIconError() {
				console.warn('银行卡图标加载失败:', this.selectedCard.bankIcon);
				if (this.selectedCard.bankIcon !== DEFAULT_BANK_ICON) this.selectedCard.bankIcon = DEFAULT_BANK_ICON;
			},

			// ✅ P1-PROFILE-11修复: 改进金额验证逻辑,提供实时反馈
			validateAmount() {
				const amount = parseFloat(this.withdrawAmount);

				// 清空之前的错误
				this.amountError = '';
				this.isAmountValid = false;

				// 空值或非数字
				if (!this.withdrawAmount || isNaN(amount) || amount <= 0) {
					this.amountError = '请输入提现金额';
					return false;
				}

				// 低于最低金额
				if (amount < this.minWithdrawAmount) {
					this.amountError = `最低提现金额为${this.minWithdrawAmount}元`;
					return false;
				}

				// 超过可用余额
				if (amount > parseFloat(this.withdrawableBalance)) {
					this.amountError = '提现金额不能超过可提现余额';
					return false;
				}

				// 验证通过
				this.isAmountValid = true;
				return true;
			},

			// 全部提现
			withdrawAll() {
				this.withdrawAmount = this.withdrawableBalance;
				// ✅ P1-PROFILE-11修复: 触发验证
				this.validateAmount();
			},

			// 提交提现申请
			async submitWithdraw() {
				if (!this.canSubmit || this.submitting) return;
				// 微信订阅授权前锁定，避免等待授权期间重复进入提现。
				this.submitting = true;
				let submitted = false;
				try {

				if (this.accountType === 2) {
					const miniPath = 'subpages/mywallet/withdraw?accountType=2'
					// #ifdef APP-PLUS
					try {
						await launchAppMiniProgramPage(miniPath)
					} catch (e) {
						uni.showToast({ title: (e && e.message) || '请到微信小程序提现佣金', icon: 'none' })
					}
					return
					// #endif
					// #ifdef H5
					try {
						if (typeof wx !== 'undefined' && wx.miniProgram && typeof wx.miniProgram.navigateTo === 'function') {
							wx.miniProgram.navigateTo({ url: '/' + miniPath })
							return
						}
					} catch (e) {}
					uni.showModal({
						title: '请到微信小程序提现',
						content: '佣金提现需在微信小程序中完成并确认收款',
						showCancel: false
					})
					return
					// #endif
				}

				// ★ 佣金提现前检查微信绑定
				if (this.accountType === 2) {
					try {
						const bindRes = await this.$get('/user/wechat/bindStatus');
						if (bindRes.code === 200 && !bindRes.data.bound) {
							// 未绑定微信，引导绑定
							const confirmRes = await new Promise((resolve) => {
								uni.showModal({
									title: '需要绑定微信',
									content: '佣金提现将打款到微信零钱，请先绑定微信账号',
									confirmText: '立即绑定',
									cancelText: '取消',
									success: resolve
								});
							});

							if (confirmRes.confirm) {
								await this.bindWechat();
							}
							return; // 绑定完成后需要重新点击提现
						}
					} catch (e) {
						console.error('检查微信绑定状态失败:', e);
						// 检查失败不阻断流程，后端会兜底校验
					}
				}

				// #ifdef MP-WEIXIN
				try {
					const templates = (getApp().globalData || {}).subscribeTemplates || {};
					const tmplIds = [];
					if (this.accountType === 2 && templates.withdrawCommission) {
						tmplIds.push(templates.withdrawCommission);
					} else if (this.accountType !== 2 && templates.withdrawSelf) {
						tmplIds.push(templates.withdrawSelf);
					}
					if (tmplIds.length > 0) {
						await new Promise((resolve) => {
							uni.requestSubscribeMessage({
								tmplIds,
								complete: () => resolve()
							});
						});
					}
				} catch (e) {
					console.log('提现订阅消息授权跳过', e);
				}
				// #endif

				uni.showLoading({ title: '提交中...' });

				try {
					let res;

					if (this.accountType === 2) {
						// ========== 佣金提现 - 走微信零钱（走commission_account） ==========
						res = await this.$post('/commission/withdraw', {
							withdrawAmount: parseFloat(this.withdrawAmount),
							withdrawType: 'WECHAT'
						});
					} else {
						// ========== 自营余额提现 - 走汇付银行卡 ==========
						// 验证是否绑定银行卡
						if (!this.selectedCard.cardId) {
							uni.hideLoading();
							uni.showModal({
								title: '提示',
								content: '请先绑定银行卡',
								confirmText: '去绑定',
								success: (res) => {
									if (res.confirm) {
										this.navigateTo('bankCardList');
									}
								}
							});
							return;
						}

						res = await this.$post('/wallet/withdraw', {
							accountType: 1,       // 自营账户
							amount: parseFloat(this.withdrawAmount),
							bankCardId: this.selectedCard.cardId
						});
					}

					uni.hideLoading();

					if (res.code === 200) {
						submitted = true;
						if (this.accountType === 1) {
							this.$post('/wallet/balance/sync', {}, { showLoading: false, showError: false })
								.then(result => { if (result.code === 200) uni.$emit('wallet-balance-synced'); })
								.catch(error => console.error('提现后余额同步失败:', error));
						}
						// 判断是否V3模式（返回了packageInfo，需要用户确认收款）
						if (res.data && res.data.packageInfo) {
							// ========== V3模式：调起用户确认收款 ==========
							await this.confirmWechatTransfer(res.data.packageInfo, res.data.mchId, res.data.appId);
						} else {
							// ========== V2模式 / 审核模式：直接提示 ==========
							uni.showModal({
								title: '提现申请已提交',
								content: this.accountType === 2
									? `您的佣金提现申请(¥${this.withdrawAmount})已提交，将打款到您的微信零钱`
									: `您的提现申请(¥${this.withdrawAmount})已提交，预计1-3个工作日内到账`,
								showCancel: false,
								success: () => {
									this.loadWalletInfo();
									uni.navigateBack();
								}
							});
						}
					} else {
						uni.showToast({
							title: res.message || '提现失败',
							icon: 'none'
						});
					}
				} catch (error) {
					uni.hideLoading();
					console.error('提现申请失败:', error);
					uni.showToast({
						title: error.message || '提交失败，请重试',
						icon: 'none'
					});
				}
				} finally {
					if (!submitted) this.submitting = false;
				}
			},

			/**
			 * V3商家转账：调起微信用户确认收款
			 * 微信文档：商家转账需要用户主动确认收款后才到账
			 */
			async confirmWechatTransfer(packageInfo, mchId, appId) {
				// #ifdef MP-WEIXIN
				try {
					const transferResult = await new Promise((resolve, reject) => {
						// 优先使用 wx.requestMerchantTransfer（基础库 >= 2.24.0）
						if (wx.requestMerchantTransfer && typeof wx.requestMerchantTransfer === 'function') {
							wx.requestMerchantTransfer({
								mchId: mchId || '',
								appId: appId || '',
								package: packageInfo,
								success: (res) => {
									resolve(res);
								},
								fail: (err) => {
									reject(err);
								}
							});
						} else if (typeof WeixinJSBridge !== 'undefined' && typeof WeixinJSBridge.invoke === 'function') {
							// fallback: WeixinJSBridge（旧版基础库）
							WeixinJSBridge.invoke(
								'requestMerchantTransfer',
								{ mch_id: mchId || '', package_info: packageInfo },
								(res) => {
									if (res.err_msg === 'requestMerchantTransfer:ok') {
										resolve(res);
									} else {
										reject(res);
									}
								}
							);
						} else {
							reject(new Error('当前微信版本不支持商家转账确认收款，请升级微信'));
						}
					});

					console.log('[V3] 用户确认收款成功:', transferResult);
					uni.showModal({
						title: '收款确认成功',
						content: `您的佣金提现(¥${this.withdrawAmount})已确认收款，请留意微信零钱到账`,
						showCancel: false,
						success: () => {
							this.loadWalletInfo();
							uni.navigateBack();
						}
					});
				} catch (error) {
					console.error('[V3] 用户确认收款失败:', error);
					const errMsg = error.err_msg || error.message || '';
					if (errMsg.includes('cancel')) {
						uni.showModal({
							title: '提示',
							content: '您已取消确认收款。提现申请已提交，您可以稍后在微信中确认收款。',
							showCancel: false,
							success: () => {
								this.loadWalletInfo();
								uni.navigateBack();
							}
						});
					} else {
						uni.showModal({
							title: '确认收款失败',
							content: '提现申请已提交，但确认收款未成功。您可以稍后在微信中查看并确认。',
							showCancel: false,
							success: () => {
								this.loadWalletInfo();
								uni.navigateBack();
							}
						});
					}
				}
				// #endif

				// #ifndef MP-WEIXIN
				uni.showModal({
					title: '提示',
					content: '请在微信小程序中确认收款',
					showCancel: false,
					success: () => {
						uni.navigateBack();
					}
				});
				// #endif
			},

			/**
			 * 调用微信登录绑定openid到当前账号
			 */
			async bindWechat() {
				try {
					// 调用微信登录获取code
					const loginRes = await new Promise((resolve, reject) => {
						uni.login({
							provider: 'weixin',
							success: resolve,
							fail: reject
						});
					});

					if (!loginRes.code) {
						uni.showToast({ title: '获取微信授权失败', icon: 'none' });
						return;
					}

					// 调用后端绑定接口
					const res = await this.$post('/user/bindWechat', { code: loginRes.code });
					if (res.code === 200) {
						uni.showToast({ title: '微信绑定成功，请重新提现', icon: 'success' });
					} else {
						uni.showToast({ title: res.message || '绑定失败', icon: 'none' });
					}
				} catch (e) {
					console.error('绑定微信失败:', e);
					uni.showToast({ title: '绑定失败，请重试', icon: 'none' });
				}
			},

			// ✅ P1-PROFILE-7修复: 使用路由映射表统一管理页面路径
			navigateTo(page) {
				// ✅ 路由映射表,避免路径拼接错误
				const routeMap = {
					bankCardList: '/subpages/mywallet/bankCardList',
					maincertification: '/subpages/maincertification/maincertification',
					recharge: '/subpages/mywallet/recharge',
					serviceAgreement: '/subpages/mywallet/serviceAgreement'
				};

				const url = routeMap[page];
				if (url) {
					uni.navigateTo({ url });
				} else {
					console.error('未知的页面路径:', page);
					uni.showToast({
						title: '页面不存在',
						icon: 'none'
					});
				}
			}
		}
	}
</script>

<style scoped>
	.withdraw-container {
		width: 100%;
		box-sizing: border-box;
		padding: 0 20rpx;
		background-color: #f5f5f5;
	}


	/* 内容区域 */
	.withdraw-content {
		background-color: #fff;
		border-radius: 16rpx;
		padding: 30rpx;
		margin-top: 30rpx;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
	}

	.balance-info {
		text-align: center;
		margin-bottom: 50rpx;
	}

	.balance-info .label {
		font-size: 28rpx;
		color: #999;
	}

	.balance-info .amount {
		display: block;
		font-size: 48rpx;
		font-weight: bold;
		color: #FF6A00;
		margin-top: 15rpx;
	}

	.balance-info .no-withdraw-tip {
		display: block;
		font-size: 24rpx;
		color: #ff4d4f;
		margin-top: 10rpx;
	}
	
	.card-select {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 25rpx;
		background-color: #f9f9f9;
		border-radius: 12rpx;
		margin-bottom: 40rpx;
	}

	/* 佣金收款账户样式 */
	.account-select {
		background-color: #f9f9f9;
	}

	.account-avatar {
		width: 60rpx;
		height: 60rpx;
		border-radius: 50%;
		margin-right: 20rpx;
	}

	.card-left {
		display: flex;
		align-items: center;
	}

	.bank-icon {
		width: 60rpx;
		height: 60rpx;
		margin-right: 20rpx;
	}

	.bank-name {
		font-size: 30rpx;
		color: #333;
		margin-bottom: 8rpx;
		display: block;
	}

	.card-number {
		font-size: 26rpx;
		color: #999;
	}

	/* 金额输入 */
	.amount-input {
		margin-bottom: 50rpx;
	}

	.amount-input.disabled {
		opacity: 0.5;
		pointer-events: none;
	}
	
	.input-label {
		font-size: 28rpx;
		color: #666;
		margin-bottom: 20rpx;
	}

	.input-wrapper {
		display: flex;
		align-items: center;
		border-bottom: 1rpx solid #eee;
		padding-bottom: 15rpx;
	}

	.currency {
		font-size: 48rpx;
		color: #333;
		margin-right: 15rpx;
	}

	.amount-input input {
		flex: 1;
		font-size: 48rpx;
		height: 70rpx;
		line-height: 70rpx;
	}

	.placeholder {
		color: #ccc;
		font-size: 36rpx;
	}

	/* ✅ P1-PROFILE-11修复: 添加错误提示样式 */
	.error-tip {
		color: #ff4d4f;
		font-size: 24rpx;
		margin-top: 10rpx;
		display: block;
	}

	.amount-tips {
		display: flex;
		justify-content: space-between;
		margin-top: 15rpx;
	}

	.tip-text {
		font-size: 24rpx;
		color: #999;
	}

	.all-withdraw {
		font-size: 24rpx;
		color: #3a7bd5;
	}

	/* 提交按钮 */
	.submit-btn {
		height: 90rpx;
		line-height: 90rpx;
		background-color: #3a7bd5;
		color: #fff;
		font-size: 34rpx;
		border-radius: 45rpx;
		margin-top: 20rpx;
	}

	.submit-btn[disabled] {
		background-color: #ccc;
	}

</style>
