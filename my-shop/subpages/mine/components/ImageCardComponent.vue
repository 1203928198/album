<template>
	<view class="image-card">
		<view v-for="(item, index) in displayList" :key="index" class="image-card-item">
			<image v-if="item.fileType !== 'video'" :src="item.fileUrl" mode="aspectFill" lazy-load></image>
			<!-- 视频只展示封面 + 播放角标，不做播放：封面缺失或加载失败时露出深色底，
			     不使用浅色占位图，避免视频块变成一块白图 -->
			<view v-else class="thumb-video">
				<image
					v-if="isVideoCoverVisible(item)"
					:src="item.coverUrl"
					class="video-poster"
					mode="aspectFill"
					lazy-load
					:fade-show="false"
					@error="markVideoCoverFailed(item.coverUrl)"></image>
				<view class="play-btn"></view>
			</view>
			<view v-if="item.showMore" class="more-mask">+{{ item.moreCount }}</view>
		</view>
	</view>
</template>

<script>
	export default {
		props: {
			dataList: {
				type: Array,
				default: () => [],
			},
		},
		data() {
			return {
				// 视频封面地址失效的集合，失败后只保留深色底 + 播放角标
				videoCoverFailedMap: {}
			}
		},
		computed: {
			displayList() {
				const total = (this.dataList || []).length
				const list = (this.dataList || []).slice(0, 5).map(item => ({ ...item }))
				if (total > 5 && list[4]) {
					list[4].showMore = true
					list[4].moreCount = total - 4
				}
				return list
			}
		},
		methods: {
			isVideoCoverVisible(item) {
				const url = (item && item.coverUrl) || ''
				return !!url && this.videoCoverFailedMap[url] !== true
			},
			markVideoCoverFailed(url) {
				if (!url) return;
				this.$set(this.videoCoverFailedMap, url, true)
			}
		}
	}
</script>

<style lang="scss" scoped>
	@import "@/style/empty.scss";

	.image-card {
		display: flex;
		flex-direction: row;
		gap: 8rpx;
		margin-top: 12rpx;
	}

	.image-card-item {
		position: relative;
		width: 118rpx;
		height: 118rpx;
		flex-shrink: 0;
		overflow: hidden;
		background-color: #f5f5f5;
		border-radius: 8rpx;
		/* 图片瓦片保留浅灰底色作加载中的骨架；视频瓦片由 .thumb-video 的深色底整块覆盖 */

		image {
			width: 100%;
			height: 100%;
			display: block;
			border-radius: 8rpx;
		}
	}

	/* 视频瓦片：显式宽高，深色底铺满瓦片，中间叠播放角标 */
	.thumb-video {
		width: 118rpx;
		height: 118rpx;
		background: rgba(0, 0, 0, 0.65);
		display: flex;
		align-items: center;
		justify-content: center;
		position: relative;
	}

	.video-poster {
		width: 100%;
		height: 100%;
	}

	.more-mask {
		position: absolute;
		top: 0;
		left: 0;
		right: 0;
		bottom: 0;
		background: rgba(0, 0, 0, 0.45);
		color: #fff;
		display: flex;
		align-items: center;
		justify-content: center;
		font-size: 36rpx;
		font-weight: 600;
	}

	.play-btn {
		position: absolute;
		top: 50%;
		left: 50%;
		transform: translate(-50%, -50%);
		width: 32rpx;
		height: 32rpx;
		border-radius: 50%;
		background: rgba(0, 0, 0, 0.5);
		display: flex;
		align-items: center;
		justify-content: center;

		&::after {
			content: '';
			width: 0;
			height: 0;
			border-style: solid;
			border-width: 9rpx 0 9rpx 15rpx;
			border-color: transparent transparent transparent #ffffff;
			margin-left: 4rpx;
		}
	}
</style>
