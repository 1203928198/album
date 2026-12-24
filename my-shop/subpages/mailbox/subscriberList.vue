<template>
	<scroll-view scroll-y class="subscriber-page" :style="{ height: '100vh' }"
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
		<view class="header">
			<text class="title">订阅者管理</text>
			<text class="count">共 {{ subscriberList.length }} 位订阅者</text>
		</view>

		<view class="subscriber-list" v-if="subscriberList.length > 0">
			<view class="subscriber-item" v-for="(item, index) in subscriberList" :key="index">
				<image class="avatar" :src="item.avatarUrl || defaultAvatar" mode="aspectFill" />
				<view class="info">
					<text class="nickname">{{ item.nickname || '未知用户' }}</text>
					<text class="remain">剩余通知次数：{{ item.remainCount || 0 }}</text>
				</view>
				<text class="time">{{ formatTime(item.createTime) }}</text>
			</view>
		</view>

		<view class="empty" v-else-if="!loading">
			<u-icon name="bell" size="80" color="#ccc"></u-icon>
			<text class="empty-text">暂无订阅者</text>
			<text class="empty-tip">当用户在您的商品详情页或店铺主页点击订阅后，将会出现在这里</text>
		</view>

		<view class="loading-box" v-if="loading">
			<u-loading mode="circle" size="36" color="#3475f5"></u-loading>
			<text class="loading-text">加载中...</text>
		</view>
	</scroll-view>
</template>

<script>
export default {
	data() {
		return {
			subscriberList: [],
			loading: false,
			defaultAvatar: 'https://foruda.gitee.com/avatar/1712499563041832938/964290_cjlgb_1712499563.png'
		};
	},
	onLoad() {
		this.loadSubscribers();
	},
	onPullDownRefresh() {
		this.loadSubscribers().then(() => {
			uni.stopPullDownRefresh();
		});
	},
	methods: {
		// 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
		async refreshData() {
			return this.loadSubscribers();
		},
		async loadSubscribers() {
			this.loading = true;
			try {
				const res = await this.$get('/push/subscription/subscribers', {}, { showLoading: false });
				if (res && res.code === 200) {
					this.subscriberList = Array.isArray(res.data) ? res.data : [];
				}
			} catch (e) {
				console.warn('加载订阅者列表失败', e);
			} finally {
				this.loading = false;
			}
		},
		formatTime(time) {
			if (!time) return '';
			const d = new Date(time);
			const mm = String(d.getMonth() + 1).padStart(2, '0');
			const dd = String(d.getDate()).padStart(2, '0');
			return `${mm}-${dd}`;
		}
	}
};
</script>

<style lang="scss" scoped>
.subscriber-page {

	background-color: #f5f5f5;
	padding-bottom: env(safe-area-inset-bottom);
}

.header {
	background: #fff;
	padding: 30rpx;
	display: flex;
	justify-content: space-between;
	align-items: center;
	border-bottom: 1rpx solid #eee;

	.title {
		font-size: 32rpx;
		font-weight: bold;
		color: #333;
	}

	.count {
		font-size: 24rpx;
		color: #999;
	}
}

.subscriber-list {
	padding: 20rpx;
}

.subscriber-item {
	display: flex;
	align-items: center;
	background: #fff;
	padding: 24rpx;
	border-radius: 16rpx;
	margin-bottom: 16rpx;

	.avatar {
		width: 80rpx;
		height: 80rpx;
		border-radius: 50%;
		flex-shrink: 0;
	}

	.info {
		flex: 1;
		margin-left: 20rpx;

		.nickname {
			font-size: 28rpx;
			color: #333;
			font-weight: 500;
			display: block;
		}

		.remain {
			font-size: 22rpx;
			color: #999;
			margin-top: 6rpx;
			display: block;
		}
	}

	.time {
		font-size: 22rpx;
		color: #bbb;
		flex-shrink: 0;
	}
}

.empty {
	display: flex;
	flex-direction: column;
	align-items: center;
	padding-top: 200rpx;

	.empty-text {
		font-size: 28rpx;
		color: #999;
		margin-top: 20rpx;
	}

	.empty-tip {
		font-size: 22rpx;
		color: #ccc;
		margin-top: 12rpx;
		padding: 0 60rpx;
		text-align: center;
	}
}

.loading-box {
	display: flex;
	align-items: center;
	justify-content: center;
	padding: 40rpx;
	gap: 12rpx;

	.loading-text {
		font-size: 24rpx;
		color: #999;
	}
}
</style>
