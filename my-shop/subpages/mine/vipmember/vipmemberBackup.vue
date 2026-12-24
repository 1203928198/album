<template>
	<view class="vip-container">
		<!-- 顶部导航栏 -->
		<view class="nav-bar" :style="{'padding-top':statusBarHeight+'px'}">
			<view class="nav-content">
				<u-icon @click="goBack" style="position: absolute;left:30rpx" name="arrow-left" size="45"></u-icon>
				<view class="nav-title">VIP会员</view>
			</view>
		</view>
		<!-- 当前会员状态 -->
		<view class="current-vip">
			<image class="avatar" src="https://pic3.zhimg.com/80/v2-6afa72220d29f045c15217aa6b275808_720w.webp"
				mode="aspectFill">
			</image>
			<view class="" style="flex: 1;display: flex;flex-direction: column;">
				<view class="vip-info">
					<view class="vip-level" style="margin-right: 20rpx;">高级npc </view>
					<view class="vip-premium">
						<image src="https://qaw.wwyxc.xyz/api/files/images/public/vipdiamond-f.png" />
						<text>云相册版</text>
					</view>
				</view>
				<view class="free-version">
					<text style="margin-right: 20rpx;font-size: 24rpx;color: #666;">笔记码: 4TEJ7 </text>
					<text class="copy-btn" @click="copyCode">复制</text>
				</view>
			</view>
		</view>

		<!-- <view class="divider"></view> -->

		<!-- 会员版本选择 - 横向排列 -->
		<view class="vip-options">
			<view class="" style="display: flex;justify-content: space-between;align-items: center;">
				<text class="section-title">请选择适合你的会员</text>
				<!-- 权益对比 -->
				<view class="section-title">
					<view class="payment-selector" @click="togglePaymentDropdown">
						<u-icon :name="selectedPayment.icon" color="#47c268" class="payment-icon" size="40"></u-icon>
						<text class="payment-text">{{selectedPayment.name}}</text>
						<u-icon name="arrow-down" size="30"></u-icon>
						<!-- 支付方式下拉框 -->
						<view class="payment-dropdown" v-if="showPaymentDropdown">
							<view class="dropdown-item" v-for="item in paymentMethods" :key="item.value"
								@click.stop="selectPayment(item)">
								<u-icon :name="item.icon" color="#47c268" class="dropdown-icon" size="40"></u-icon>
								<text>{{item.name}}</text>
							</view>
						</view>
					</view>
				</view>
			</view>


			<scroll-view class="vip-plans" scroll-x="true">
				<!-- 云相册版 -->
				<view class="vip-card" :class="{active: selectedPlan === 'personal-basic'}"
					@click="selectPlan('personal-basic')">
					<view class="vip-style">
						<view class="vip-card-header">
							<text class="vip-card-title">云相册版</text>
						</view>
						<view class="">
							<view class="vip-price">
								<text class="price">半年38元</text>
								<text class="period">/300G空间</text>
							</view>
							<view class="vip-price">
								<text class="price">一年58元</text>
								<text class="period">/300G空间</text>
							</view>
						</view>

						<view class="vip-card-benefit">
							适合个人用户，提供300G云存储空间，支持基础相册管理功能
						</view>
					</view>
				</view>
				<!-- 商城版 -->
				<view class="vip-card" :class="{active: selectedPlan === 'personal-pro'}"
					@click="selectPlan('personal-pro')">
					<view class="vip-style">
						<view class="vip-card-header">
							<text class="vip-card-title">商城版</text>
						</view>
						<view class="vip-price">
							<text class="price">一年108元</text>
							<text class="period">/1T空间</text>
						</view>
						<view class="vip-card-benefit">
							适合电商用户，提供1T存储空间，包含店铺装修和商品展示功能
						</view>
					</view>
				</view>
				<!-- 企业版 -->
				<view class="vip-card" :class="{active: selectedPlan === 'team'}" @click="selectPlan('team')">
					<view class="vip-style">
						<view class="vip-card-header">
							<text class="vip-card-title">企业版</text>
						</view>
						<view class="vip-price">
							<text class="price">一年208元</text>
							<text class="period">/无限空间</text>
						</view>
						<view class="vip-card-benefit">
							适合企业用户，提供无限存储空间，包含全部高级功能
						</view>
					</view>
				</view>
			</scroll-view>
		</view>

		<view class="vip-detail">
			<benefitCompare />
		</view>

		<!-- 底部固定支付栏  -->
		<view class="payment-footer">
			<view class="payment-container">
				<!-- 价格和开通按钮 -->
				<view
					style="flex: 2;background-color: #fa462f;border-top-left-radius: 25px;border-bottom-left-radius:25px;"
					@click="handlePayment">
					<view class="price-info">
						<text class="current-price">仅需￥168</text>
						<text class="original-price">原价188</text>
					</view>
				</view>

				<view
					style="flex: 1;background-color: #feca9a;border-top-right-radius: 50rpx;border-bottom-right-radius: 50rpx;"
					@click="handlePayment">
					<view class="pay-btn">立即开通</view>
				</view>
			</view>
		</view>

		<!-- 遮罩层 -->
		<!-- <view class="mask" v-if="showPaymentDropdown" @click="togglePaymentDropdown"></view> -->

		<!-- 卡密代付 -->
		 <u-modal v-model="showPasswordModal" title="支付密码" show-cancel-button @confirm="showPasswordModal = false">
			<view class="modal-content">
				<u-input type="password" placeholder="请输入支付密码" v-model="password" />
			</view>
		</u-modal>
	</view>
</template>

<script>
	import benefitCompare from "@/subpages/mine/components/benefitCompare/benefitCompare.vue";
	export default {
		data() {
			return {
				statusBarHeight: 0,
				navBarHeight: 44, // 默认值
				menuButtonHeight: 32, // 微信小程序胶囊按钮高度
				selectedPlan: 'personal-basic', // 默认选中专业版
				showPaymentDropdown: false, // 是否显示支付方式下拉框
				paymentMethods: [{
						value: 'wechat',
						name: '微信支付',
						icon: 'weixin-fill'
					},
					{
						value: 'others',
						name: '卡密代付',
						icon: 'grid-fill'
					}
				],
				selectedPayment: {
					value: 'wechat',
					name: '微信支付',
					icon: 'weixin-fill'
				},
				showPasswordModal: false,
				password: '' //卡密代付密码
			}
		},
		components: {
			benefitCompare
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
			copyCode() {
				uni.setClipboardData({
					data: '4TEJ7',
					success: () => {
						uni.showToast({
							title: '复制成功',
							icon: 'none'
						})
					},
					fail: (err) => {
						console.error('复制失败:', err)
						// #ifdef H5
						try {
							const textarea = document.createElement('textarea')
							textarea.value = 'https://example.com/album/p34893453'
							document.body.appendChild(textarea)
							textarea.select()
							document.execCommand('copy')
							document.body.removeChild(textarea)
							uni.showToast({
								title: '复制成功',
								icon: 'none'
							})
						} catch (e) {
							uni.showToast({
								title: '复制失败',
								icon: 'none'
							})
						}
						// #endif
					}
				})
			},
			selectPlan(plan) {
				this.selectedPlan = plan;
				console.log('选择了计划:', plan);
			},
			togglePaymentDropdown() {
				this.showPaymentDropdown = !this.showPaymentDropdown;
			},
			selectPayment(item) {
				this.selectedPayment = item;
				this.showPaymentDropdown = false;
				console.log(item)
				if(item.value == "others") {
					this.showPasswordModal = true
				}
			},
			handlePayment() {
				console.log('立即开通', this.selectedPlan, this.selectedPayment);
				uni.showModal({
					title: '确认支付',
					content: `确定以${this.selectedPayment.name}方式支付168元开通${this.getPlanName(this.selectedPlan)}吗？`,
					success: (res) => {
						if (res.confirm) {
							uni.showToast({
								title: '支付成功',
								icon: 'success'
							});
						}
					}
				});
			},
			showBenefitCompare() {
				console.log('查看权益对比');
				uni.navigateTo({
					url: '/subpages/mine/benefitCompare/benefitCompare'
				});
			},
			getPlanName(plan) {
				const names = {
					'personal-basic': '个人基础版',
					'personal-pro': '个人专业版',
					'team': '团队版'
				};
				return names[plan] || '';
			}
		}
	}
</script>

<style>
	.vip-premium {
		display: inline-flex;
		align-items: center;
		padding: 4px 12px;
		background: linear-gradient(135deg, #FEF4E8 0%, #FFEEDD 100%);
		border-radius: 20px;
		box-shadow: 0 2px 8px rgba(255, 152, 0, 0.1);
	}

	.vip-premium image {
		width: 16px;
		height: 16px;
		margin-right: 6px;
	}

	.category-icon {
		width: 48rpx;
		height: 48rpx;
		position: absolute;
		left: 0;
	}

	.avatar {
		width: 100rpx;
		height: 100rpx;
		border-radius: 50%;
		border: 1px solid #f0f0f0;
		margin-right: 30rpx;
	}

	/* 全局样式 */
	page {
		font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Oxygen, Ubuntu, Cantarell, 'Open Sans', 'Helvetica Neue', sans-serif;
		padding-bottom: 140rpx;
		/* 为底部支付栏留出空间 */
	}

	/* 导航栏样式 */
	.nav-bar {}

	.nav-content {
		display: flex;
		justify-content: center;
		align-items: center;
		padding: 30rpx;
		position: relative;
	}

	.nav-title {
		font-size: 36rpx;
		font-weight: bold;
	}

	/* 容器样式 */
	.vip-container {
		background: url(/static/mine/cardbg.png) no-repeat;
		background-size: cover;
		background-position: center;
		width: 100%;
		position: relative;
	}

	/* 头部标题 */
	.vip-header {
		margin-bottom: 30rpx;
	}

	.vip-title {
		font-size: 36rpx;
		font-weight: bold;
		color: #333;
	}

	/* 当前会员状态 */
	.current-vip {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 20rpx;
		border-radius: 10rpx;


	}

	.vip-info {
		display: flex;
		align-items: center;
		margin-bottom: 10rpx;
	}

	.vip-level {
		font-size: 40rpx;
		color: #000;
	}

	.vip-code {
		position: relative;
		font-size: 24rpx;
		color: #666;
		display: flex;
		align-items: center;
		background-color: #bfbfbf;
		padding: 5rpx 10rpx;
		padding-left: 50rpx;
		border-radius: 10rpx;
	}

	.free-version {
		display: flex;
		align-items: center;
	}

	.free-version text {
		font-size: 24rpx;
		color: #666;
		margin-right: 15rpx;
	}

	.copy-btn {
		color: #333;
		font-size: 24rpx;
		padding: 5rpx 15rpx;
		border-radius: 20rpx;
		border: none;
	}

	/* 分割线 */
	.divider {
		height: 1rpx;
		background-color: #e0e0e0;
		margin: 30rpx 0;
	}

	/* 会员版本选择 */
	.vip-options {
		padding: 30rpx;
		border-top-right-radius: 20rpx;
		border-top-left-radius: 20rpx;
		margin-bottom: 20rpx;
	}

	.section-title {
		font-size: 32rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 20rpx;
		display: block;
	}

	/* 横向排列的会员卡容器 */
	.vip-plans {
		white-space: nowrap;
		width: 100%;
		margin-bottom: 20rpx;
	}

	/* 会员卡样式 - 横向排列 */
	.vip-card {
		display: inline-block;
		width: 280rpx;
		height: 450rpx;
		justify-content: space-between;
		border: 1rpx solid #e0e0e0;
		background-color: #F9f9f9;
		border-radius: 10rpx;
		padding: 20rpx;
		margin-right: 20rpx;
		vertical-align: top;
		white-space: normal;
	}

	.vip-style {
		display: flex;
		flex-direction: column;
		justify-content: space-between;
		height: 100%;
	}

	.vip-card:last-child {
		margin-right: 0;
	}

	.vip-card.active {
		border-color: #ff9500;
		background-color: #fffaf0;
	}

	.vip-card-header {
		margin-bottom: 15rpx;
		text-align: center;
	}

	.vip-card-title {
		font-size: 28rpx;
		font-weight: bold;
		color: #333;
		margin-right: 15rpx;
	}

	.vip-card-subtitle {
		font-size: 24rpx;
		color: #666;
	}

	/* 价格样式 */
	.vip-price {
		margin: 15rpx 0;
		text-align: center;
	}

	.price {
		font-size: 32rpx;
		font-weight: bold;
		color: #ff9500;
	}

	.period {
		font-size: 24rpx;
		color: #999;
	}

	.vip-card-benefit {
		font-size: 24rpx;
		color: #666;
		margin-bottom: 20rpx;
		min-height: 70rpx;
	}

	/* 权益对比链接 */
	.benefit-compare {
		text-align: center;
		margin-top: 30rpx;
	}

	.benefit-compare text {
		color: #ff9500;
		font-size: 26rpx;
	}
	.vip-detail {
		background-color: #fff;
		padding: 32rpx;
		border-radius: 20rpx 20rpx 0 0;
	}

	/* 底部固定支付栏 - 优化版 */
	.payment-footer {
		position: fixed;
		bottom: 0;
		left: 0;
		right: 0;
		background-color: #fff;
		box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.1);
		padding: 20rpx 30rpx;
		z-index: 100;
	}

	.payment-container {
		margin-top: 10rpx;
		background-color: #fff;
		border-radius: 30rpx;
		box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.1);
		display: flex;
		justify-content: space-between;
		align-items: center;
	}

	/* 支付方式选择器 */
	.payment-selector {
		display: flex;
		/* align-items: center; */
		justify-content: center;
		position: relative;
		padding: 10rpx 20rpx;
		/* border-radius: 30rpx; */
		/* background-color: #f7f7f7; */
	}

	.payment-icon {
		width: 40rpx;
		height: 40rpx;
		margin-right: 10rpx;
	}

	.payment-text {
		font-size: 26rpx;
		color: #333;
		margin-right: 10rpx;
	}

	/* 支付方式下拉框 */
	.payment-dropdown {
		position: absolute;
		top: 60rpx;
		right: 10rpx;
		/* left: 0; */
		width: 280rpx;
		background-color: #fff;
		border-radius: 10rpx;
		box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.1);
		z-index: 101;
	}

	.dropdown-item {
		display: flex;
		align-items: center;
		padding: 20rpx;
		border-bottom: 1rpx solid #f0f0f0;
	}

	.dropdown-item:last-child {
		border-bottom: none;
	}

	.dropdown-icon {
		width: 40rpx;
		height: 40rpx;
		margin-right: 15rpx;
	}

	/* 价格和开通按钮 */
	.payment-action {
		display: flex;
		align-items: center;
	}

	.price-info {
		display: flex;
		align-items: center;
		flex: 2;
		background-color: #feca9a;

		padding: 20rpx 0;
		justify-content: center;
		border-top-left-radius: 50rpx;
		border-bottom-left-radius: 50rpx;
		border-top-right-radius: 70rpx;
	}

	.current-price {
		font-size: 28rpx;
		font-weight: bold;
		color: #000;
		margin-right: 20rpx;
	}

	.original-price {
		font-size: 22rpx;
		color: #ff5500;
		text-decoration: line-through;
	}

	.pay-btn {
		flex: 1;
		color: #fff;
		font-size: 28rpx;
		flex-shrink: 0;
		background-color: #fa462f;
		padding: 20rpx 0;
		text-align: center;
		border-top-right-radius: 50rpx;
		border-bottom-right-radius: 50rpx;
		border-bottom-left-radius: 50rpx;
	}

	/* 遮罩层 */
	.mask {
		position: fixed;
		top: 0;
		left: 0;
		right: 0;
		bottom: 0;
		background-color: rgba(0, 0, 0, 0.5);
		z-index: 99;
	}
	.modal-content {
		padding: 40rpx;
	}

	.modal-content .u-input {
		margin-bottom: 20rpx;
	}
</style>