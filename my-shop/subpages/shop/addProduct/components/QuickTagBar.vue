<template>
	<view class="quick-tag-bar">
		<view class="quick-tag-item" @click="handleAddDetail">
			<text class="quick-plus">+</text>
			<text class="quick-text">详情</text>
		</view>
		<view class="quick-tag-item search-code" @click="handleGenerateCode">
			<text class="quick-text">{{ generating ? '生成中…' : searchCode ? '搜索码 ' + searchCode : '生成搜索码' }}</text>
		</view>
		<!-- <view class="quick-tag-item" @click="handleAddMatch">
			<text class="quick-plus">+</text>
			<text class="quick-text">搭配</text>
			<text v-if="hasMatch" class="quick-dot"></text>
		</view> -->
	</view>
</template>

<script>
export default {
	name: 'QuickTagBar',
	props: {
		searchCode: { type: String, default: '' },
		generating: { type: Boolean, default: false },
		hasMatch: {
			type: Boolean,
			default: false
		}
	},
	methods: {
		handleGenerateCode() { if (!this.generating) this.$emit('generate-code'); },
		handleAddDetail() {
			this.$emit('add-detail')
		},
		handleAddMatch() {
			this.$emit('add-match')
		},
	}
}
</script>

<style lang="scss" scoped>
.quick-tag-bar {
	display: flex;
	flex-direction: row;
	align-items: center;
	justify-content: flex-start;
	padding: 8rpx 0;
	width: 100%;
}

.quick-tag-item {
	display: flex;
	flex-direction: row;
	align-items: center;
	justify-content: center;
	padding: 12rpx 20rpx;
	background: #F7F8FA;
	border-radius: 10rpx;
	box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.02);
	margin-right: 16rpx;
}

.quick-tag-item:last-child {
	margin-right: 0;
}

.quick-plus {
	font-size: 26rpx;
	color: #666666;
	font-weight: 500;
	line-height: 1;
	margin-right: 6rpx;
}

.quick-text {
	font-size: 24rpx;
	color: #666666;
	line-height: 1;
}

.quick-dot {
	width: 10rpx;
	height: 10rpx;
	background: #FF4D4F;
	border-radius: 50%;
	margin-left: 6rpx;
}

.search-code {
	padding-left: 18rpx;
	padding-right: 18rpx;
	background: #F7F8FA;
	border-color: #F0F0F0;
}

.search-code .quick-text {
	margin-left: 6rpx;
}
</style>
