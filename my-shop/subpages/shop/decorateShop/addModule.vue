<template>
	<view class="page-container">
		<!-- 自定义导航栏 -->
		<view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-content" :style="{ height: navbarHeight + 'px' }">
				<view class="navbar-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<text class="navbar-title">添加新模块</text>
				<view class="navbar-right-placeholder"></view>
			</view>
		</view>

		<scroll-view scroll-y class="main-scroll">
			<view class="module-list">
				<view
					v-for="(item, index) in moduleList"
					:key="index"
					class="module-item"
				>
					<!-- 预览区 -->
					<view class="module-preview">
						<!-- 根据模块类型渲染不同的预览 -->
						<image
							v-if="item.thumb"
							class="preview-img"
							:src="item.thumb"
							mode="aspectFill"
						/>
						<view v-else class="preview-mock" :class="'preview-mock--' + item.type">
							<view v-if="item.type === 'video'" class="mock-play-btn"></view>
						</view>
					</view>

					<!-- 信息区 -->
					<view class="module-info">
						<text class="module-name">{{ item.name }}</text>
						<text class="module-desc">样式：{{ item.styles }}</text>
					</view>

					<!-- 添加按钮 -->
					<view class="module-action">
						<view
							class="add-btn"
							:class="{ 'add-btn--disabled': item.disabled || item.added }"
							@click.stop="onAddModule(item)"
						>
							<u-icon name="plus" color="#fff" size="24"></u-icon>
							<text class="add-btn-text">{{ item.added ? '已添加' : '添加' }}</text>
						</view>
					</view>
				</view>
			</view>

			<view class="bottom-space"></view>
		</scroll-view>
	</view>
</template>

<script>
import { MODULE_TYPES } from './decorateShopConfig.js';

export default {
	data() {
		return {
			statusBarHeight: 0,
			navbarHeight: 44,
			currentModules: [],
			signboard: 1,
		};
	},
	computed: {
		moduleList() {
			const current = this.currentModules;
			const isAdded = (type) => current.includes(type);

			return MODULE_TYPES.map((item) => ({
				...item,
				added: item.type === 'signboard' ? isAdded('signboard') : false,
				disabled: item.type === 'signboard' && this.signboard === 0 ? true : item.disabled,
			}));
		},
	},
	onLoad(options) {
		const sys = uni.getSystemInfoSync();
		this.statusBarHeight = sys.statusBarHeight || 0;
		if (options && options.signboard !== undefined) {
			this.signboard = Number(options.signboard);
		}
		if (options && options.modules) {
			try {
				this.currentModules = JSON.parse(decodeURIComponent(options.modules));
			} catch (e) {
				this.currentModules = [];
			}
		}
	},
	methods: {
		goBack() {
			uni.navigateBack();
		},
		onAddModule(item) {
			if (item.disabled) return;
			if (item.type === 'signboard' && item.added) return;

			const channel = this.getOpenerEventChannel && this.getOpenerEventChannel();
			if (channel) {
				try {
					channel.emit('moduleSelected', { type: item.type });
				} catch (e) { /* ignore */ }
			}

			setTimeout(() => {
				uni.navigateBack();
			}, 50);
		},
	},
};
</script>

<style lang="scss" scoped>
.page-container {
	min-height: 100vh;
	background-color: #f5f6f7;
	display: flex;
	flex-direction: column;
}

.custom-navbar {
	background-color: #fff;
	flex-shrink: 0;
}

.navbar-content {
	display: flex;
	align-items: center;
	padding: 0 16px;
	box-sizing: border-box;
	position: relative;
}

.navbar-left {
	width: 60rpx;
	height: 60rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	flex-shrink: 0;
}

.navbar-title {
	font-size: 34rpx;
	font-weight: 600;
	color: #1a1a1a;
	text-align: center;
	flex: 1;
}

.navbar-right-placeholder {
	width: 60rpx;
	flex-shrink: 0;
}

.main-scroll {
	flex: 1;
	height: calc(100vh - var(--status-bar-height, 0) - 88rpx);
}

.module-list {
	padding: 20rpx 24rpx;
}

.module-item {
	background-color: #fff;
	border-radius: 16rpx;
	padding: 28rpx 24rpx;
	margin-bottom: 20rpx;
	display: flex;
	align-items: center;
}

.module-preview {
	width: 160rpx;
	height: 120rpx;
	border-radius: 12rpx;
	overflow: hidden;
	background-color: #f0f0f0;
	flex-shrink: 0;
	margin-right: 20rpx;
}

.preview-img {
	width: 100%;
	height: 100%;
}

.preview-mock {
	width: 100%;
	height: 100%;

	&--carousel {
		background: linear-gradient(135deg, #e8f5e9 0%, #c8e6c9 50%, #a5d6a7 100%);
		display: flex;
		align-items: center;
		justify-content: center;

		&::after {
			content: '';
			width: 80%;
			height: 40%;
			background: rgba(255, 255, 255, 0.6);
			border-radius: 4rpx;
		}
	}

	&--nav {
		background: linear-gradient(135deg, #fff3e0 0%, #ffe0b2 100%);
		display: flex;
		align-items: center;
		justify-content: center;

		&::after {
			content: '';
			width: 70%;
			height: 30%;
			background: rgba(255, 255, 255, 0.7);
			border-radius: 4rpx;
		}
	}

	&--announcement {
		background: linear-gradient(135deg, #fff8e1 0%, #ffecb3 100%);
		display: flex;
		align-items: center;
		justify-content: center;

		&::after {
			content: '';
			width: 85%;
			height: 16%;
			background: rgba(255, 152, 0, 0.15);
			border-radius: 4rpx;
		}
	}

	&--video {
		background: linear-gradient(135deg, #e3f2fd 0%, #bbdefb 50%, #90caf9 100%);
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.mock-play-btn {
		width: 0;
		height: 0;
		border-left: 16rpx solid rgba(255, 255, 255, 0.85);
		border-top: 12rpx solid transparent;
		border-bottom: 12rpx solid transparent;
		margin-left: 4rpx;
	}

	&--showcase {
		background: linear-gradient(135deg, #fce4ec 0%, #f8bbd0 50%, #f48fb1 100%);
		display: grid;
		grid-template-columns: repeat(2, 1fr);
		gap: 6rpx;
		padding: 10rpx;
		box-sizing: border-box;

		view {
			background: rgba(255, 255, 255, 0.35);
			border-radius: 4rpx;
		}
	}

	&--poster {
		background: linear-gradient(135deg, #ede7f6 0%, #d1c4e9 50%, #b39ddb 100%);
		display: grid;
		grid-template-columns: 1fr 1fr;
		gap: 6rpx;
		padding: 10rpx;
		box-sizing: border-box;

		> view:first-child {
			grid-row: span 2;
		}
	}

	&--signboard {
		background: linear-gradient(135deg, #e0f7fa 0%, #b2ebf2 50%, #80deea 100%);
		display: flex;
		align-items: center;
		justify-content: center;
	}
}

.module-info {
	flex: 1;
	min-width: 0;
	display: flex;
	flex-direction: column;
}

.module-name {
	font-size: 30rpx;
	font-weight: 600;
	color: #333;
	margin-bottom: 8rpx;
}

.module-desc {
	font-size: 24rpx;
	color: #999;
	line-height: 1.4;
}

.module-action {
	flex-shrink: 0;
	margin-left: 16rpx;
}

.add-btn {
	display: flex;
	align-items: center;
	background-color: #42c36b;
	border-radius: 32rpx;
	padding: 12rpx 24rpx;

	&--disabled {
		background-color: #ccc;
		opacity: 0.6;
	}
}

.add-btn-text {
	font-size: 26rpx;
	color: #fff;
	font-weight: 500;
	margin-left: 4rpx;
}

.bottom-space {
	height: 40rpx;
}
</style>