<template>
	<view class="buy-storage-container">
		<!-- 当前存储概览 -->
		<view class="storage-overview" v-if="overview">
			<view class="overview-info">
				<text class="overview-label">当前存储空间</text>
				<view class="overview-value">
					<text class="used-num">{{ overview.usedDisplay }}</text>
					<text class="total-num"> / {{ overview.totalDisplay }}</text>
				</view>
			</view>
			<view class="progress-bar">
				<view class="progress-fill" :style="{ width: progressWidth }"></view>
			</view>
			<!-- 到期信息 -->
			<view class="expire-row" v-if="overview.expireDate">
				<text class="expire-text">扩容到期：{{ overview.expireDate }}</text>
			</view>
		</view>

		<!-- 套餐列表 -->
		<view class="section-header">
			<text class="section-title">选择扩容套餐</text>
			<text class="order-link" @click="goOrderList">购买记录 ></text>
		</view>
		<view class="package-list">
			<view class="package-card" v-for="(item, index) in packages" :key="item.id"
				:class="{ selected: selectedIndex === index }" @click="selectedIndex = index">
				<view class="selected-icon" v-if="selectedIndex === index">
					<u-icon name="checkmark-circle-fill" size="40" color="#5B86E5"></u-icon>
				</view>
				<view class="card-top">
					<text class="package-gb">{{ item.storageGb }}GB</text>
					<view class="package-duration-tag" v-if="item.durationText">
						<text>{{ item.durationText }}</text>
					</view>
				</view>
				<view class="card-bottom">
					<view class="package-price">
						<text class="price-symbol">¥</text>
						<text class="price-num">{{ item.price }}</text>
					</view>
					<view class="package-original" v-if="item.originalPrice">
						<text>¥{{ item.originalPrice }}</text>
					</view>
				</view>
				<view class="package-desc" v-if="item.description">
					<text>{{ item.description }}</text>
				</view>
			</view>

			<!-- 空状态 -->
			<view class="empty-state" v-if="packages.length === 0 && !loading">
				<text class="empty-text">暂无可购买的套餐</text>
			</view>
		</view>

		<!-- 购买说明 -->
		<view class="tips-section">
			<text class="tips-title">购买说明</text>
			<text class="tips-item">• 购买后立即生效，到期后扩容空间自动失效</text>
			<text class="tips-item">• 可多次购买，空间累计叠加</text>
			<text class="tips-item">• 虚拟商品，购买后不支持退款</text>
		</view>

		<!-- 底部购买按钮 -->
		<view class="bottom-action" v-if="packages.length > 0">
			<view class="agreement-row">
				<u-checkbox v-model="agreementChecked" shape="circle" active-color="#5B86E5" size="32"
					@change="agreementChecked = !agreementChecked"></u-checkbox>
				<text class="agreement-text" @click="agreementChecked = !agreementChecked">我已阅读并同意</text>
				<text class="agreement-link" @click="openAgreement">《权益充值协议》</text>
			</view>
			<view class="selected-summary" v-if="selectedPackage">
				<text>已选 {{ selectedPackage.storageGb }}GB</text>
				<text v-if="selectedPackage.durationText"> · {{ selectedPackage.durationText }}</text>
			</view>
			<view class="buy-btn" @click="handlePurchase" :class="{ disabled: purchaseDisabled }">
				<text v-if="!purchasing">{{ isRenew ? '立即续费' : '立即购买' }} ¥{{ selectedPackage ? selectedPackage.price :
					'' }}</text>
				<text v-else>支付中...</text>
			</view>
		</view>
	</view>
</template>

<script>
import { getStorageOverview, getStoragePackages, purchaseStoragePackage } from '@/api/storage.js'
import env from '@/config/env.js'
import { launchAppMiniProgramPage } from '@/utils/paymentBridge.js'

export default {
	data() {
		return {
			loading: false,
			purchasing: false,
			agreementChecked: true,
			overview: null,
			packages: [],
			selectedIndex: 0,
			preSelectPackageId: null,
			isRenew: false,
			pollTimer: null,
			miniProgramPayReturnHandler: null,
			lastHandledMiniProgramPaySignature: '',
		}
	},
	computed: {
		progressWidth() {
			if (!this.overview || !this.overview.usagePercent) return '0%'
			return Math.min(this.overview.usagePercent, 100) + '%'
		},
		selectedPackage() {
			if (this.packages.length === 0) return null
			return this.packages[this.selectedIndex]
		},
		purchaseDisabled() {
			return this.purchasing
		}
	},
	onLoad(options) {
		this.miniProgramPayReturnHandler = (payload = {}) => {
			this.handleMiniProgramPayReturn(payload)
		}
		uni.$on('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler)
		if (options && options.packageId) {
			this.preSelectPackageId = parseInt(options.packageId)
		}
		if (options && options.isRenew === '1') {
			this.isRenew = true
		}
	},
	onShow() {
		this.consumeMiniProgramPayReturn()
		this.loadData()
	},
	onUnload() {
		this.stopPolling()
		if (this.miniProgramPayReturnHandler) {
			uni.$off('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler)
			this.miniProgramPayReturnHandler = null
		}
	},
	methods: {
		safeHideLoading() {
			try {
				uni.hideLoading()
			} catch (e) {
				// ignore
			}
		},
		consumeMiniProgramPayReturn() {
			const payload = uni.getStorageSync('__mini_program_pay_return__')
			if (payload) {
				this.handleMiniProgramPayReturn(payload)
			}
		},
		async handleMiniProgramPayReturn(payload = {}) {
			if (!payload) {
				return false
			}
			if (payload.payResult === 'cancel') {
				const signature = [
					payload.payResult || '',
					payload.bizType || '',
					payload.orderNo || '',
					payload.bridgeNo || ''
				].join('|')
				if (signature && signature === this.lastHandledMiniProgramPaySignature) {
					return false
				}
				this.lastHandledMiniProgramPaySignature = signature
				uni.removeStorageSync('__mini_program_pay_return__')
				this.safeHideLoading()
				this.stopPolling()
				this.purchasing = false
				uni.showToast({
					title: '你已取消支付',
					icon: 'none'
				})
				return true
			}
			if (!payload || payload.payResult !== 'success' || payload.bizType !== 'virtual_storage_package') {
				return false
			}

			const signature = [
				payload.payResult || '',
				payload.bizType || '',
				payload.orderNo || '',
				payload.bridgeNo || ''
			].join('|')
			if (signature && signature === this.lastHandledMiniProgramPaySignature) {
				return false
			}
			this.lastHandledMiniProgramPaySignature = signature

			uni.removeStorageSync('__mini_program_pay_return__')
			this.safeHideLoading()
			this.stopPolling()
			this.purchasing = false

			try {
				await this.loadData()
			} catch (e) {}

			const pkg = this.selectedPackage
			const content = pkg
				? `已成功购买 ${pkg.storageGb}GB 存储空间`
				: '存储空间支付成功'

			setTimeout(() => {
				uni.showModal({
					title: '购买成功',
					content,
					showCancel: false
				})
			}, 80)
			return true
		},
		async launchBridgePay() {
			const pkg = this.selectedPackage
			if (!pkg) {
				throw new Error('未选择存储套餐')
			}
			const launchQuery = [
				`bizType=${encodeURIComponent('virtual_storage_package')}`,
				`orderType=${encodeURIComponent('7')}`,
				`packageId=${encodeURIComponent(String(pkg.id || ''))}`,
				`quantity=${encodeURIComponent('1')}`,
				`payAmount=${encodeURIComponent(String(pkg.price || ''))}`,
				`productName=${encodeURIComponent(String(`${pkg.storageGb || ''}GB存储空间`))}`
			]
			const merchantName = env.wechatMiniProgram && env.wechatMiniProgram.paymentMerchantName
				? String(env.wechatMiniProgram.paymentMerchantName)
				: ''
			if (merchantName) {
				launchQuery.push(`merchantName=${encodeURIComponent(merchantName)}`)
			}
			const launchPath = `subpages/payment/bridge?${launchQuery.join('&')}`

			uni.showLoading({ title: '正在打开微信...' })
			await launchAppMiniProgramPage(launchPath)
			this.safeHideLoading()
			uni.showToast({
				title: '已打开微信小程序支付页',
				icon: 'none',
				duration: 2500
			})
		},
		goOrderList() {
			uni.navigateTo({
				url: '/subpages/storage/storage-orders'
			})
		},
		openAgreement() {
			uni.navigateTo({
				url: '/subpages/agreement/recharge-agreement'
			});
		},
		async loadData() {
			this.loading = true
			try {
				const [overviewRes, packagesRes] = await Promise.all([
					getStorageOverview(),
					getStoragePackages()
				])
				if (overviewRes.code === 200) {
					this.overview = overviewRes.data
				}
				if (packagesRes.code === 200) {
					this.packages = packagesRes.data || []
					// 续费预选：匹配 packageId 参数
					if (this.preSelectPackageId) {
						const idx = this.packages.findIndex(p => p.id == this.preSelectPackageId)
						if (idx >= 0) this.selectedIndex = idx
						this.preSelectPackageId = null
					}
				}
			} catch (e) {
				console.error('加载数据失败:', e)
			} finally {
				this.loading = false
			}
		},

		async handlePurchase() {
			if (this.purchaseDisabled || !this.selectedPackage) return

			if (!this.agreementChecked) {
				uni.showToast({
					title: '请先阅读并同意《权益充值协议》',
					icon: 'none',
					duration: 2000
				})
				return
			}
			console.log('[购买存储套餐] 选中的套餐:', this.selectedPackage)
			this.purchasing = true
			uni.showLoading({ title: '创建订单中...' })

			try {
				// #ifdef APP-PLUS
				await this.launchBridgePay()
				return
				// #endif
				// #ifdef H5
				{
					const pkg = this.selectedPackage
					const launchQuery = [
						`bizType=${encodeURIComponent('virtual_storage_package')}`,
						`orderType=${encodeURIComponent('7')}`,
						`packageId=${encodeURIComponent(String((pkg && pkg.id) || ''))}`,
						`quantity=${encodeURIComponent('1')}`,
						`payAmount=${encodeURIComponent(String((pkg && pkg.price) || ''))}`,
						`productName=${encodeURIComponent(String(`${(pkg && pkg.storageGb) || ''}GB存储空间`))}`
					]
					const launchPath = `subpages/payment/bridge?${launchQuery.join('&')}`
					try {
						if (typeof wx !== 'undefined' && wx.miniProgram && typeof wx.miniProgram.navigateTo === 'function') {
							this.safeHideLoading()
							this.purchasing = false
							wx.miniProgram.navigateTo({ url: '/' + launchPath })
							return
						}
					} catch (e) {}
					this.safeHideLoading()
					this.purchasing = false
					uni.showModal({
						title: '请到微信小程序支付',
						content: '云空间套餐请在微信小程序中完成支付',
						showCancel: false
					})
					return
				}
				// #endif

				// 1. 获取微信登录code
				let wxCode = ''
				let res
				// #ifdef MP-WEIXIN
				try {
					const loginRes = await new Promise((resolve, reject) => {
						uni.login({
							provider: 'weixin',
							success: resolve,
							fail: reject
						})
					})
					wxCode = loginRes.code || ''
				} catch (e) {
					console.warn('获取wx.login code失败:', e)
				}
				res = await this.$post(`/virtualPayment/purchase`, {
					"orderType": 7, // 存储套餐
					wxCode,
					packageId: this.selectedPackage.id,
					quantity: 1
				});
				// #endif
				// #ifndef MP-WEIXIN
				// 2. 调用购买接口
				res = await purchaseStoragePackage(this.selectedPackage.id, wxCode)
				// #endif
				this.safeHideLoading()

				if (res && res.code === 200 && res.data) {
					// 3. 调起微信支付
					await this.callWechatPay(res.data)
				} else {
					uni.showToast({
						title: res.message || '创建订单失败',
						icon: 'none'
					})
				}
			} catch (e) {
				this.safeHideLoading()
				console.error('购买失败:', e)
				uni.showToast({
					title: '创建订单失败',
					icon: 'none'
				})
			} finally {
				this.purchasing = false
			}
		},

		async callWechatPay(paymentData) {
			if (!paymentData) return
			// #ifdef MP-WEIXIN
			try {


				// 验证必要参数
				if (!paymentData.signature || !paymentData.paySign || !paymentData.signData) {
					console.error('[VIP会员] 支付参数不完整:', paymentData);
					uni.showToast({
						title: '支付参数不完整，请重试',
						icon: 'none',
						duration: 2000
					});
					return;
				}

				const totalAmount = paymentData.activitySellingPrice * paymentData.quantity
				if (totalAmount < 100) {
					const deviceInfo = uni.getDeviceInfo();
					if (deviceInfo.romName == 'ios') {
						uni.showModal({
							title: '提示',
							content: '苹果设备虚拟支付最低 1元',
							showCancel: true
						});
						return;
					}
				}
				// 微信小程序虚拟支付
				const payResult = await new Promise((resolve, reject) => {
					uni.requestVirtualPayment({
						signData: paymentData.signData,
						mode: 'short_series_goods',
						paySig: paymentData.paySign,
						signature: paymentData.signature,
						success: (res) => {
							console.log('[VIP会员] 微信支付成功:', res);
							resolve(res);
						},
						fail: (err) => {
							console.error('[VIP会员] 微信支付失败:', err);
							reject(err);
						}
					});
				});
				uni.showLoading({
					title: '处理中...'
				})
				this.startPolling(paymentData)
			} catch (error) {
				console.error('[VIP会员] 微信支付异常:', error);


				setTimeout(() => {
					if (error.errMsg && error.errMsg.includes('cancel')) {
						uni.showToast({
							title: '已取消支付',
							icon: 'none',
							duration: 2000
						});
					} else {
						uni.showToast({
							title: '支付失败',
							icon: 'none',
							duration: 3000
						});
					}
				}, 100);
			}
			// #endif
			// #ifndef MP-WEIXIN
			try {
				const packageValue = paymentData.packageStr || paymentData['package'] || paymentData.packageValue
				if (!packageValue || !paymentData.paySign) {
					uni.showToast({ title: '支付参数不完整', icon: 'none' })
					return
				}

				await new Promise((resolve, reject) => {
					uni.requestPayment({
						provider: 'wxpay',
						timeStamp: paymentData.timeStamp || paymentData.timestamp,
						nonceStr: paymentData.nonceStr,
						package: packageValue,
						signType: paymentData.signType || 'MD5',
						paySign: paymentData.paySign,
						success: resolve,
						fail: reject
					})
				})

				// 支付成功
				uni.showModal({
					title: '购买成功',
					content: `已成功购买 ${this.selectedPackage.storageGb}GB 存储空间！`,
					showCancel: false,
					success: () => {
						this.loadData()
					}
				})
			} catch (error) {
				if (error.errMsg && error.errMsg.includes('cancel')) {
					uni.showToast({ title: '已取消支付', icon: 'none' })
				} else {
					uni.showToast({
						title: '支付失败: ' + (error.errMsg || '未知错误'),
						icon: 'none'
					})
				}
			}
			// #endif
		},
		startPolling(orderInfo) {
			let pollTimes = 0;
			this.stopPolling(),
				this.pollTimer = setInterval(async () => {
					pollTimes++;
					if (pollTimes > 60) {
						this.stopPolling();
						try {
							uni.hideLoading();
						} catch (e) { }
						uni.showToast({
							title: '支付结果确认较慢，请稍后在订单/会员页面查看，若已扣款未到账请联系客服',
							icon: 'none',
							duration: 3000
						});
						return;
					}
					try {
						const res = await this.$get(`/virtualPayment/paymentOrder/queryStatus?orderNo=${orderInfo.orderNo}&openId=${orderInfo.openId}`);
						if (res && res.code === 200) {

							if (res.data == 3) {
								this.stopPolling();

								try {
									uni.hideLoading();
								} catch (e) { }
								uni.showModal({
									title: '购买成功',
									content: `已成功购买 ${this.selectedPackage.storageGb}GB 存储空间！`,
									showCancel: false,
									success: () => {
										this.loadData()
									}
								})
							} else if (res.data == 4) {
								this.stopPolling()
								try {
									uni.hideLoading();
								} catch (e) { }
								uni.showToast({
									title: '支付失败',
									icon: 'none',
									duration: 3000
								});
							} else if (res.data == 5) {
								this.stopPolling();
								try {
									uni.hideLoading();
								} catch (e) { }
								uni.showToast({
									title: '支付关闭',
									icon: 'none',
									duration: 3000
								});

							}
						}
					} catch (e) {
						console.error('Polling error:', e);
					}
				}, 1000);
		},
		stopPolling() {
			if (this.pollTimer) {
				clearInterval(this.pollTimer);
				this.pollTimer = null;
			}
		},
	}
}
</script>

<style lang="scss" scoped>
.buy-storage-container {
	min-height: 100vh;
	background: #f5f5f5;
	padding-bottom: 140rpx;
}

.storage-overview {
	margin: 20rpx;
	padding: 30rpx;
	background: linear-gradient(135deg, #36D1DC 0%, #5B86E5 100%);
	border-radius: 20rpx;
	color: #fff;

	.overview-info {
		margin-bottom: 20rpx;

		.overview-label {
			font-size: 24rpx;
			opacity: 0.8;
		}

		.overview-value {
			margin-top: 10rpx;

			.used-num {
				font-size: 48rpx;
				font-weight: bold;
			}

			.total-num {
				font-size: 28rpx;
				opacity: 0.8;
			}
		}
	}

	.progress-bar {
		height: 16rpx;
		background: rgba(255, 255, 255, 0.3);
		border-radius: 8rpx;
		overflow: hidden;

		.progress-fill {
			height: 100%;
			background: #fff;
			border-radius: 8rpx;
			transition: width 0.3s ease;
		}
	}

	.expire-row {
		display: flex;
		justify-content: space-between;
		align-items: center;
		margin-top: 20rpx;

		.expire-text {
			font-size: 24rpx;
			opacity: 0.9;
		}

	}
}

.section-header {
	display: flex;
	justify-content: space-between;
	align-items: center;
	padding: 30rpx 30rpx 16rpx;
}

.section-title {
	font-size: 32rpx;
	font-weight: bold;
	color: #333;
}

.order-link {
	font-size: 26rpx;
	color: #5B86E5;
}

.package-list {
	display: flex;
	flex-wrap: wrap;
	padding: 0 20rpx;
	box-sizing: border-box;

	.package-card {
		width: calc(50% - 16rpx);
		margin: 8rpx;
		padding: 24rpx 20rpx;
		box-sizing: border-box;
		background: #fff;
		border-radius: 16rpx;
		border: 3rpx solid transparent;
		position: relative;
		transition: all 0.2s;

		&.selected {
			border-color: #5B86E5;
			background: #f0f5ff;
		}

		.selected-icon {
			position: absolute;
			top: 12rpx;
			right: 12rpx;
		}

		.card-top {
			display: flex;
			align-items: center;
			justify-content: space-between;

			.package-gb {
				font-size: 40rpx;
				font-weight: bold;
				color: #333;
			}

			.package-duration-tag {
				background: rgba(91, 134, 229, 0.1);
				border-radius: 6rpx;
				padding: 4rpx 12rpx;

				text {
					font-size: 22rpx;
					color: #5B86E5;
					font-weight: 500;
				}
			}
		}

		.card-bottom {
			margin-top: 16rpx;
			display: flex;
			align-items: baseline;

			.package-price {
				color: #ff6b6b;

				.price-symbol {
					font-size: 24rpx;
				}

				.price-num {
					font-size: 36rpx;
					font-weight: bold;
				}
			}

			.package-original {
				margin-left: 10rpx;
				font-size: 22rpx;
				color: #ccc;
				text-decoration: line-through;
			}
		}

		.package-desc {
			margin-top: 12rpx;
			font-size: 22rpx;
			color: #999;
			overflow: hidden;
			text-overflow: ellipsis;
			white-space: nowrap;
		}
	}
}

.tips-section {
	margin: 30rpx 20rpx;
	padding: 24rpx;
	background: #fff;
	border-radius: 16rpx;
	display: flex;
	flex-direction: column;

	.tips-title {
		font-size: 28rpx;
		color: #333;
		font-weight: 500;
		margin-bottom: 16rpx;
	}

	.tips-item {
		font-size: 24rpx;
		color: #999;
		line-height: 1.8;
	}
}

.empty-state {
	width: 100%;
	text-align: center;
	padding: 80rpx 0;

	.empty-text {
		font-size: 28rpx;
		color: #999;
	}
}

.bottom-action {
	position: fixed;
	bottom: 0;
	left: 0;
	right: 0;
	padding: 20rpx 30rpx;
	padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
	background: #fff;
	box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05);

	.agreement-row {
		display: flex;
		align-items: center;
		padding-bottom: 16rpx;
	}

	.agreement-text {
		font-size: 24rpx;
		color: #666;
		margin-left: 8rpx;
	}

	.agreement-link {
		font-size: 24rpx;
		color: #5B86E5;
	}

	.two-year-tip {
		padding-bottom: 16rpx;

		.tip-text {
			font-size: 24rpx;
			color: #ff6b6b;
		}
	}

	.selected-summary {
		text-align: center;
		font-size: 26rpx;
		color: #666;
		padding-bottom: 16rpx;
	}

	.buy-btn {
		height: 88rpx;
		background: linear-gradient(135deg, #5B86E5 0%, #36D1DC 100%);
		border-radius: 44rpx;
		display: flex;
		align-items: center;
		justify-content: center;

		text {
			font-size: 32rpx;
			color: #fff;
			font-weight: 500;
		}

		&.disabled {
			opacity: 0.6;
		}
	}
}
</style>
