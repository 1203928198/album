<template>
	<view class="image-card">
		<view v-for="(item, index) in displayList" :key="index" class="image-card-item">
			<image v-if="item.fileType !== 'video'" :src="item.fileUrl" mode="aspectFill" lazy-load></image>
			<!-- 视频瓦片不做任何点击拦截：与图片一致把点击交还给行容器（列表行打开详情）。
			     封面用 <image> 渲染（与「我的」页商品列表完全一致，小程序/App 均可用）：
			     只用推导出的封面地址，缺失/失效时不渲染兜底图，露出黑底 + 播放按钮 -->
			<view v-else class="thumb-video">
				<image
					v-if="isVideoCoverVisible(item)"
					:src="getVideoCoverUrl(item)"
					class="detail-video-poster"
					mode="aspectFill"
					lazy-load
					:fade-show="false"
					@error="markVideoCoverFailed(getVideoCoverUrl(item))"></image>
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
				default: () => []
			},
		},
		data() {
			return {
				// 视频封面加载失败（地址失效）的地址集合，失败后不再渲染该封面图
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
			// 视频封面：只用推导出的封面地址。缺失或加载失败时不渲染兜底图，
			// 露出 .thumb-video 的黑底 + 播放按钮——与「我的」页商品列表的观感一致
			// （不用浅色占位图标把黑底盖成白底）
			getVideoCoverUrl(item) {
				return (item && item.coverUrl) || '';
			},
			isVideoCoverVisible(item) {
				const url = this.getVideoCoverUrl(item);
				return !!url && this.videoCoverFailedMap[url] !== true;
			},
			markVideoCoverFailed(url) {
				if (!url) return;
				this.$set(this.videoCoverFailedMap, url, true);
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
		/* 图片瓦片保留浅灰底色作加载中的骨架；视频瓦片由 .thumb-video 的黑底整块覆盖 */

		image {
			width: 100%;
			height: 100%;
			display: block;
			border-radius: 8rpx;
		}
	}

	.thumb-video {
		/* 显式尺寸：不依赖百分比高度在 flex 链路中的解析，保证黑底始终铺满瓦片 */
		width: 118rpx;
		height: 118rpx;
		background: rgba(0, 0, 0, 0.65);
		display: flex;
		align-items: center;
		justify-content: center;
		position: relative;
	}

	/* 视频封面：与图片瓦片同尺寸（撑满 .image-card-item）。
	     类选择器 + 元素选择器双保险：H5 下 <image> 编译为 <uni-image>，均能命中 */
	.detail-video-poster {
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

		// 三角形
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
