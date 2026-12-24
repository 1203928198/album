<template>
	<view class="container">
		<!-- 顶部导航栏（保持不变） -->
		<view class="nav-bar" :style="{'padding-top':statusBarHeight+'px'}">
			<view class="nav-content">
				<u-icon @click="goBack" style="position: absolute;left:30rpx" name="arrow-left"
					size="45"></u-icon>
				<view class="nav-title">更换店铺主体类型</view>
			</view>
		</view>

		<!-- 主体内容 -->
		<view class="content">
			<view class="title">请选择店铺主体类型</view>
			<view style="background-color: #fff;border-radius: 20rpx;">
				<!-- 企业商户选项 -->
				<view class="card" :class="{'card-active': shopType === 'enterprise'}" @click="selectType('enterprise')"
					@touchstart="touchStart('enterprise')" @touchend="touchEnd('enterprise')"
					:style="cardScale.enterprise">
					<view style="display: flex;align-items: center;">
						<view class="card-icon">
							<image src="https://qaw.wwyxc.xyz/api/files/images/public/company.png"></image>
						</view>
						<view class="card-header">
							<view class="card-title">企业</view>
							<view class="card-desc">
								需企业营业执照，可在视频号、公众号等多场景卖货
							</view>
						</view>
					</view>
					
					<view class="card-check">
						<uni-icons v-if="shopType === 'enterprise'" type="checkbox-filled" color="#09b9a6"
							size="22"></uni-icons>
					</view>
					<view class="card-footer" v-if="false" @click.stop="showTypeDesc('enterprise')">
						<text class="type-desc">类型说明</text>
					</view>
				</view>

				<!-- 个人商户选项 -->
				<view class="card" :class="{'card-active': shopType === 'personal'}" @click="selectType('personal')"
					@touchstart="touchStart('personal')" @touchend="touchEnd('personal')" :style="cardScale.personal">
					<view style="display: flex;align-items: center;">
						<view class="card-icon">
							<image src="https://qaw.wwyxc.xyz/api/files/images/public/user.png"></image>
						</view>
						<view class="card-header">
							<view class="card-title">个人</view>
							<view class="card-desc">
								需个体户营业执照，可在视频号、公众号等多场景卖货
							</view>
						</view>
					</view>
					<view class="card-check">
						<uni-icons v-if="shopType === 'personal'" type="checkbox-filled" color="#09b9a6"
							size="22"></uni-icons>
					</view>
					<view class="card-footer" v-if="false" @click.stop="showTypeDesc('personal')">
						<text class="type-desc">类型说明</text>
					</view>
				</view>
			</view>
			<!-- 信息 -->
			<view class="infos">
				<!-- 个人商户选项 -->
				<view class="cardinfo">
					<view class="cardinfo-header">
						<view class="cardinfo-title">在线支付的新商权益</view>
						<view class="cardinfo-desc">
							开店后有哪些新商权益?如何助力经营?
						</view>
					</view>
					<view class="cardinfo-check">
						<uni-icons type="right" size="16"></uni-icons>
					</view>
				</view>
				<view class="cardinfo">
					<view class="cardinfo-header">
						<view class="cardinfo-title">了解在线支付</view>
						<view class="cardinfo-desc">
							在线支付是什么?我可以开吗?
						</view>
					</view>
					<view class="cardinfo-check">
						<uni-icons type="right" size="16"></uni-icons>
					</view>
				</view>
				<view class="cardinfo">
					<view class="cardinfo-header">
						<view class="cardinfo-title">开店材料与流程</view>
						<view class="cardinfo-desc">
							开店需要哪些材料?我该如何操作?
						</view>
					</view>
					<view class="cardinfo-check">
						<uni-icons type="right" size="16"></uni-icons>
					</view>
				</view>
				<view class="cardinfo">
					<view class="cardinfo-header">
						<view class="cardinfo-title">经营类目与品牌</view>
						<view class="cardinfo-desc">
							开放哪些类目?是否需要进行品牌认证?
						</view>
					</view>
					<view class="cardinfo-check">
						<uni-icons type="right" size="16"></uni-icons>
					</view>
				</view>
			</view>



			<!-- 营业执照办理提示 -->
			<view class="license-tip" v-if="false">
				<text>没有营业执照？</text>
				<text class="license-link" @click="handleLicense">立即办理营业执照</text>
			</view>
			<view class="license-note" v-if="false">
				仅限个体工商户、公司/企业
			</view>
		</view>

		<!-- 底部按钮 -->
		<view class="footer-buttons">
			<button class="cancel-btn" @click="handleCancel">取消</button>
			<button class="confirm-btn" @click="handleConfirm">确定</button>
		</view>

		<!-- 类型说明弹窗（保持不变） -->
		<uni-popup ref="typeDescPopup" type="center">
			<view class="popup-content">
				<view class="popup-title">{{popupTitle}}</view>
				<view class="popup-desc">{{popupDesc}}</view>
				<button class="popup-btn" @click="closeTypeDesc" style="background-color: #07C160">我知道了</button>
			</view>
		</uni-popup>
	</view>
</template>

<script>
	export default {
		data() {
			return {
				shopType: 'enterprise',
				statusBarHeight: 0,
				navBarHeight: 44, // 默认值
				menuButtonHeight: 32, // 微信小程序胶囊按钮高度
				cardScale: {
					personal: 'transform: scale(1)',
					enterprise: 'transform: scale(1)'
				},

				popupTitle: '',
				popupDesc: '',
				typeDescriptions: {
					personal: {
						title: '个人商户说明',
						desc: '个人商户适合个体经营者，只需提供身份证即可快速开店。适合小规模经营，无需营业执照，但需遵守平台相关规定。'
					},
					enterprise: {
						title: '企业商户说明',
						desc: '企业商户需要提供营业执照等相关证件，适合公司或个体工商户。享有更多商家权益，可开展更多类型的经营活动。'
					}
				}
			}
		},
		onLoad() {
			this.initNavBar()
		},
		methods: {
			goBack() {
				uni.navigateBack()
			},
			initNavBar() {
				const systemInfo = uni.getSystemInfoSync()
				this.statusBarHeight = systemInfo.statusBarHeight || 0

				// #ifdef MP-WEIXIN
				const menuButtonInfo = uni.getMenuButtonBoundingClientRect()
				this.navBarHeight = (menuButtonInfo.top - this.statusBarHeight) * 2 + menuButtonInfo.height
				this.menuButtonHeight = menuButtonInfo.height
				// #endif

				// #ifdef MP-ALIPAY
				this.navBarHeight = 44
				// #endif

				// #ifdef MP-TOUTIAO
				this.navBarHeight = 48
				// #endif

				// #ifdef MP-BAIDU
				this.navBarHeight = 48
				// #endif

				// 设置CSS变量
				uni.$emit('updateHeaderHeight', this.navBarHeight + this.statusBarHeight)
			},
			// 选择类型
			selectType(type) {
				this.shopType = type;
			},

			// 取消按钮
			handleCancel() {
				uni.navigateBack();
			},

			// 确定按钮
			handleConfirm() {
				if (this.shopType === 'personal') {
					uni.navigateTo({
						url: '/subpages/auth/personal'
					});
				} else {
					uni.navigateTo({
						url: '/subpages/auth/enterprise'
					});
				}
			},

			// 触摸开始效果
			touchStart(type) {
				this.cardScale[type] = 'transform: scale(0.98)';
			},

			// 触摸结束效果
			touchEnd(type) {
				this.cardScale[type] = 'transform: scale(1)';
			},

			// 显示类型说明
			showTypeDesc(type) {
				this.popupTitle = this.typeDescriptions[type].title;
				this.popupDesc = this.typeDescriptions[type].desc;
				this.$refs.typeDescPopup.open();
			},

			// 关闭类型说明
			closeTypeDesc() {
				this.$refs.typeDescPopup.close();
			},

			// 处理营业执照办理
			handleLicense() {
				uni.showModal({
					title: '营业执照办理',
					content: '将为您跳转至营业执照办理指南',
					confirmColor: '#07C160',
					success: (res) => {
						if (res.confirm) {
							uni.navigateTo({
								url: '/pages/webview/webview?url=' + encodeURIComponent(
									'https://www.example.com/license-guide')
							});
						}
					}
				})
			},
			// 返回上一页
			handleBack() {
				uni.navigateBack();
			}
		}
	}
</script>

<style lang="scss">
	.infos {
		background-color: #fff;
		padding: 32rpx;
		border-radius: 20rpx;
		margin-top: 60rpx;
		.cardinfo {
			background-color: #fff;
			margin-bottom: 30rpx;
			display: flex;
			align-items: center;
			justify-content: space-between;

			&:last-child {
				margin-bottom: 10rpx;
			}


			&-title {
				font-size: 28rpx;
				font-weight: bold;
				color: #333;
				margin-bottom: 10rpx;
				line-height: 46rpx;
				letter-spacing: 2rpx;
			}

			&-desc {
				font-size: 24rpx;
				color: #666;
				margin-bottom: 10rpx;
				line-height: 40rpx;
				letter-spacing: 2rpx;
			}
		}
	}

	.card-active {
		border: 2rpx solid #09b9a6 !important;
		box-shadow: 0 4rpx 20rpx rgba(#09b9a6, 0.2) !important;
	}

	.footer-buttons {
		display: flex;
		padding: 20rpx 30rpx;
		background-color: #fff;
		border-top: 1rpx solid #eee;
		gap: 20rpx;

		button {
			flex: 1;
			height: 90rpx;
			line-height: 90rpx;
			font-size: 32rpx;
			border-radius: 20rpx;
		}

		.cancel-btn {
			background-color: #f5f5f5;
			color: #666;
		}

		.confirm-btn {
			background-color: #09b9a6;
			color: #fff;
		}
	}

	.container {
		display: flex;
		flex-direction: column;
		height: 100vh;
		background-color: #f0f4f7;
	}

	/* 导航栏样式 */
	.nav-bar {
		background-color: #fff;
		color: #fff;
	}

	.nav-content {
		display: flex;
		justify-content: center;
		align-items: center;
		padding: 30rpx;
		position: relative;
		color: #000;
	}

	.nav-title {
		font-size: 36rpx;
		font-weight: bold;
	}

	.content {
		flex: 1;
		padding: 30rpx;
		overflow-y: auto;
	}

	.title {
		font-size: 36rpx;
		// font-weight: bold;
		color: #666;
		margin-bottom: 20rpx;
		letter-spacing: 2rpx;
	}

	.notice {
		font-size: 26rpx;
		color: #999;
		margin-bottom: 40rpx;
	}

	.card {
		background-color: #fff;
		border-radius: 16rpx;
		padding: 30rpx;
		margin-bottom: 20rpx;
		// box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
		transition: transform 0.2s ease;
		display: flex;
		align-items: center;
		justify-content: space-between;

		&-active {
			border: 1rpx solid #07C160;
			// box-shadow: 0 4rpx 20rpx rgba(#07C160, 0.2);
		}

		&-title {
			font-size: 32rpx;
			font-weight: bold;
			color: #333;
			margin-bottom: 20rpx;
			letter-spacing: 2rpx;
		}

		&-desc {
			font-size: 28rpx;
			color: #666;
			margin-bottom: 20rpx;
			line-height: 40rpx;
			letter-spacing: 2rpx;
		}

		.card-icon {
			padding: 28rpx;
			background-color: #f0f4f7;
			border-radius: 50%;
			margin-right: 32rpx;
			image {
				width: 60rpx;
				height: 60rpx;
			}
		}
	}

	.type-desc {
		font-size: 26rpx;
		color: #3684d8;
	}

	.license-tip {
		font-size: 28rpx;
		color: #666;
		text-align: center;
		margin-top: 40rpx;
	}

	.license-link {
		color: #07C160;
		margin-left: 10rpx;
		font-weight: bold;
	}

	.license-note {
		font-size: 24rpx;
		color: #999;
		text-align: center;
		margin-top: 10rpx;
	}

	.footer {
		padding: 20rpx 30rpx;
		background-color: #fff;
		border-top: 1rpx solid #eee;
	}

	.submit-btn {
		background-color: #07C160;
		color: #fff;
		border-radius: 50rpx;
		height: 90rpx;
		line-height: 90rpx;
		font-size: 32rpx;
		display: flex;
		align-items: center;
		justify-content: center;

		&[disabled] {
			background-color: #ccc !important;
		}
	}

	/* 弹窗样式 */
	.popup-content {
		background-color: #fff;
		border-radius: 16rpx;
		padding: 40rpx;
		width: 600rpx;

		.popup-title {
			font-size: 32rpx;
			font-weight: bold;
			color: #333;
			margin-bottom: 20rpx;
			text-align: center;
		}

		.popup-desc {
			font-size: 28rpx;
			color: #666;
			margin-bottom: 40rpx;
			line-height: 1.6;
		}

		.popup-btn {
			background-color: #07C160;
			color: #fff;
			border-radius: 50rpx;
			height: 80rpx;
			line-height: 80rpx;
			font-size: 30rpx;
		}
	}
</style>