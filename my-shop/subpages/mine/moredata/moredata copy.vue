<template>
	<view class="container">
		<!-- 顶部导航栏 -->
		<view class="nav-bar" :style="{'padding-top':statusBarHeight+10+'px'}">
			<view class="nav-content">
				<u-icon @click="goBack" color='#fff' style="position: absolute;left:30rpx" name="arrow-left"
					size="45"></u-icon>
			</view>
		</view>
		
		<!-- 双标题切换 -->
		<view class="header-container">
			<view class="header-tabs">
				<view class="header-tab" :class="{ active: activeHeaderTab === 'behavior' }"
					@click="activeHeaderTab = 'behavior'">
					<text>客户行为</text>
				</view>
				<view class="header-tab" :class="{ active: activeHeaderTab === 'stats' }"
					@click="activeHeaderTab = 'stats'">
					<text>产品统计</text>
				</view>
			</view>
		</view>

		<!-- 客户行为指标卡片 -->
		<view class="metrics-container" v-if="activeHeaderTab === 'behavior'">
			<view class="metric-item">
				<text class="metric-value">0</text>
				<text class="metric-title">看货人数</text>
			</view>
			<view class="metric-item">
				<text class="metric-value">0</text>
				<text class="metric-title">分享人数</text>
			</view>
			<view class="metric-item">
				<text class="metric-value">0</text>
				<text class="metric-title">加入人数</text>
			</view>
		</view>

		<!-- 产品统计指标卡片 -->
		<view class="metrics-container" v-if="activeHeaderTab === 'stats'">
			<view class="metric-item">
				<text class="metric-value">0</text>
				<text class="metric-title">今日销售额</text>
			</view>
			<view class="metric-item">
				<text class="metric-value">0</text>
				<text class="metric-title">成交订单</text>
			</view>
			<view class="metric-item">
				<text class="metric-value">0</text>
				<text class="metric-title">成交人数</text>
			</view>
		</view>

		<!-- 时间选项卡 -->
		<view class="time-tabs-container">
			<view class="time-tabs">
				<view v-for="tab in tabs" :key="tab.value" class="time-tab" :class="{ active: activeTab === tab.value }"
					@click="activeTab = tab.value">
					<text>{{ tab.label }}</text>
					<view class="tab-indicator"></view>
				</view>
			</view>
		</view>

		<!-- 详细数据列表 -->
		<view class="data-list" v-if="activeHeaderTab === 'behavior'">
			<view class="data-item">
				<text class="data-label">访问人数</text>
				<text class="data-value">0</text>
			</view>
			<view class="data-item">
				<text class="data-label">访问次数</text>
				<text class="data-value">0</text>
			</view>
			<view class="data-item">
				<text class="data-label">朋友圈分享数量</text>
				<text class="data-value">0</text>
			</view>
		</view>

		<view class="data-list" v-if="activeHeaderTab === 'stats'">
			<view class="data-item">
				<text class="data-label">成交新用户</text>
				<text class="data-value">0</text>
			</view>
			<view class="data-item">
				<text class="data-label">客单价平均</text>
				<text class="data-value">¥0</text>
			</view>
			<view class="data-item">
				<text class="data-label">提现金额</text>
				<text class="data-value">¥0</text>
			</view>
			<view class="data-item">
				<text class="data-label">已结算金额</text>
				<text class="data-value">¥0</text>
			</view>
			<view class="data-item">
				<text class="data-label">售后投诉</text>
				<text class="data-value">0</text>
			</view>
		</view>

		<!-- 暂无数据 -->
		<view class="no-data" v-if="false">
			<u-empty mode="data" icon="http://cdn.uviewui.com/uview/empty/car.png">
			</u-empty>
		</view>
	</view>
</template>

<script>
	export default {
		data() {
			return {
				statusBarHeight: 0,
				navBarHeight: 44, // 默认值
				menuButtonHeight: 32, // 微信小程序胶囊按钮高度
				activeHeaderTab: 'behavior', // behavior | stats
				tabs: [{
						label: '今天',
						value: 'today'
					},
					{
						label: '昨天',
						value: 'yesterday'
					},
					{
						label: '近7天',
						value: '7days'
					},
					{
						label: '近30天',
						value: '30days'
					}
				],
				activeTab: 'today',
			}
		},
		onLoad() {
			this.initNavBar()
		},
		methods: {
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
			goBack() {
				uni.navigateBack()
			}
		}
	}
</script>

<style lang="scss" scoped>
	.container {
		background-color: #f0f4f7;
		min-height: 100vh;
	}

	/* 导航栏样式 */
	.nav-bar {
		background: #1D77DF;
		box-shadow: 0 2px 10px rgba(0, 0, 0, 0.1);
	}
	
	.header-container {
		background: #1D77DF;
		padding-bottom: 80rpx;
		border-bottom-left-radius: 50rpx;
		border-bottom-right-radius: 50rpx;
		margin-bottom: -30rpx;
		height: 160rpx;
		width: 100%;
	}

	.nav-content {
		display: flex;
		justify-content: center;
		align-items: center;
		padding: 30rpx;
		position: relative;
		height: 80rpx;
	}

	/* 双标题切换样式 */
	.header-tabs {
		display: flex;
		align-items: center;
		padding: 10rpx 30rpx;
		background-color: #fff;
		border-radius: 20rpx 20rpx 0 0;
		margin: 0 30rpx;
		backdrop-filter: blur(10px);
		transform: translateY(10%);
		
		.header-tab {
			flex: 1;
			text-align: center;
			padding: 20rpx 0;
			font-size: 32rpx;
			color: #999;
			position: relative;
			transition: all 0.3s ease;
			display: flex;
			align-items: center;
			justify-content: center;
			flex-direction: column;

			.header-tab-icon {
				width: 88rpx;
				height: 88rpx;
				background: #E78F31;
				border-radius: 50%;
				display: flex;
				align-items: center;
				justify-content: center;
			}
			image {
				width: 50rpx;
				height: 50rpx;
			}

			&.active {
				font-weight: bold;
				color: #333;
				font-size: 36rpx;

				&::after {
					content: '';
					position: absolute;
					bottom: 10rpx;
					left: 50%;
					transform: translateX(-50%);
					width: 40rpx;
					height: 4rpx;
					background-color: #000;
					border-radius: 2rpx;
				}
			}
		}
	}

	/* 指标卡片样式 */
	.metrics-container {
		display: flex;
		justify-content: space-between;
		padding: 40rpx 20rpx;
		background-color: #fff;
		margin: 0 30rpx;
		box-sizing: border-box;
		border-radius: 0 0 20rpx 20rpx;
		box-shadow: 0 10rpx 30rpx rgba(58, 123, 213, 0.1);
		position: relative;
		z-index: 1;
		margin-top: -60rpx;

		.metric-item {
			flex: 1;
			text-align: center;
			padding: 20rpx 0;
			position: relative;
			
			&:not(:last-child)::after {
				content: '';
				position: absolute;
				right: 0;
				top: 50%;
				transform: translateY(-50%);
				height: 60rpx;
				width: 1px;
				background-color: #f0f0f0;
			}

			.metric-title {
				font-size: 28rpx;
				color: #666;
				margin-top: 10rpx;
			}

			.metric-value {
				font-size: 40rpx;
				font-weight: bold;
				color: #3a7bd5;
				display: block;
			}
		}
	}

	/* 时间选项卡样式 */
	.time-tabs-container {
		margin: 30rpx;
		padding: 30rpx;
		background-color: #fff;
	}
	
	.time-tabs {
		display: flex;
		justify-content: space-between;
		background-color: #f8f8f8;
		border-radius: 12rpx;
		padding: 8rpx;
		
		.time-tab {
			flex: 1;
			text-align: center;
			padding: 20rpx 0;
			font-size: 28rpx;
			color: #666;
			position: relative;
			transition: all 0.3s ease;
			border-radius: 8rpx;

			.tab-indicator {
				position: absolute;
				bottom: 0;
				left: 50%;
				transform: translateX(-50%);
				width: 0;
				height: 4rpx;
				background-color: transparent;
				transition: all 0.3s;
			}

			&.active {
				color: #3a7bd5;
				background-color: #fff;
				font-weight: bold;
				box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.05);

				.tab-indicator {
					width: 40rpx;
					background-color: #3a7bd5;
				}
			}
		}
	}

	/* 数据列表样式 */
	.data-list {
		background-color: #fff;
		margin: 30rpx;
		border-radius: 20rpx;
		padding: 0 20rpx;
		box-shadow: 0 5rpx 15rpx rgba(0, 0, 0, 0.03);
		
		.data-item {
			display: flex;
			justify-content: space-between;
			align-items: center;
			padding: 30rpx 10rpx;
			border-bottom: 1rpx solid #f5f5f5;
			
			&:last-child {
				border-bottom: none;
			}
			
			.data-label {
				font-size: 30rpx;
				color: #333;
			}
			
			.data-value {
				font-size: 30rpx;
				color: #3a7bd5;
				font-weight: bold;
			}
		}
	}

	.no-data {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		padding: 100rpx 0;
		color: #ccc;
		font-size: 28rpx;
	}
</style>