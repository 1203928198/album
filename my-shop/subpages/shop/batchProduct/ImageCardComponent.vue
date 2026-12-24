<template>
	<view>
		<view v-if="dataList.length > 0 &&
		dataList.length < 4">
			<view class="product-images-3">
				<view class="left" v-if="dataList.length>0">
					<image v-if="dataList[0].fileType!=='video'" :src="dataList[0].fileUrl" mode="aspectFill"
						lazy-load />
					<view v-if="dataList[0].fileType==='video'" class="thumb-video"
						@click.stop="previewMediaItem(img, index)">
						<image :src="dataList[0].coverUrl" class="detail-video-poster" mode="aspectFill">
						</image>
						<view class="play-btn"></view>
					</view>
				</view>
				<view class="right" v-if="dataList.length>1">
					<view class="right-item" v-if="dataList.length>1">
						<image v-if="dataList[1].fileType!=='video'" :src="dataList[1].fileUrl" mode="aspectFill"
							lazy-load />
						<view v-else class="thumb-video" @click.stop="previewMediaItem(img, index)">
							<image :src="dataList[1].coverUrl" class="detail-video-poster" mode="aspectFill">
							</image>
							<view class="play-btn"></view>
						</view>
					</view>
					<view class="right-item" v-if="dataList.length>2">
						<image v-if="dataList[2].fileType!=='video'" :src="dataList[2].fileUrl" mode="aspectFill"
							lazy-load />
						<view v-else class="thumb-video" @click.stop="previewMediaItem(img, index)">
							<image :src="dataList[2].coverUrl" class="detail-video-poster" mode="aspectFill">
							</image>
							<view class="play-btn"></view>
						</view>
					</view>
				</view>
			</view>
		</view>
		<view v-if="dataList.length>= 4">
			<!-- 图片区域：Flex换行布局，只显示4张 -->
			<view class="product-images-33">
				<view class="img-box" v-for="(imgObj,index) in dataList.slice(0,4)" :key="index">
					<image v-if="imgObj.fileType!=='video'" :src="imgObj.fileUrl" mode="aspectFill" lazy-load />
					<view v-else class="thumb-video" @click.stop="previewMediaItem(img, index)">
						<image :src="imgObj.coverUrl" class="detail-video-poster" mode="aspectFill">
						</image>
						<view class="play-btn"></view>
					</view>
				</view>
			</view>
		</view>
	</view>
</template>
<script>
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		formatRelativeDayPrecise,
		parseSpec
	} from '@/utils/validate.js'
	import {
		normalizeImageUrl
	} from '@/utils/imageUrl.js'
	import {
		isTabBarPage
	} from '@/utils/tabBar.js';
	export default {
		props: {
			dataList: { // 传递过来的店铺用户id
				default: []
			},
		},
		methods: {
			previewMediaItem(media, index = 0) {
				console.log("点击了播放")
				// const url = this.getImageUrl(media);
				// if (!url) return;
				// if (!this.isVideoUrl(url)) {
				// 	this.previewImage(index);
				// 	return;
				// }
			}
		}
	}
</script>
<style lang="scss" scoped>
	@import "@/style/empty.scss";

	.product-images-3 {
		width: 160rpx;
		height: 160rpx;
		display: flex;
		gap: 4rpx;
		overflow: hidden;

		image {
			width: 100%;
			height: 100%;
		}

		.left,
		.right {
			flex: 1;
			overflow: hidden;
		}

		.right {
			display: flex;
			flex-direction: column;
			gap: 4rpx;

			.right-item {
				flex: 1;
				overflow: hidden;
			}
		}
	}

	.thumb-video {
		width: 100%;
		height: 100%;
		background: rgba(0, 0, 0, 0.65);
		display: flex;
		align-items: center;
		justify-content: center;
		position: relative;
	}

	.product-images-33 {
		width: 160rpx;
		height: 160rpx;
		display: flex;
		/* 1. 必须加：启用Flex */
		flex-direction: row;
		flex-wrap: wrap;
		/* 2. 必须加：强制换行 */
		align-content: flex-start;
		/* 3. 必须加：顶部对齐，消除垂直留白 */
		overflow: hidden;
		background-color: #f5f5f5;
	}

	/* 每个图片的小盒子 */
	.img-box {
		width: 80rpx;
		/* 直接写死一半宽度 */
		height: 80rpx;
		/* 直接写死一半高度 */
		overflow: hidden;
		box-sizing: border-box;
		border: 1rpx solid #fff;
		/* 用白色边框做间隙 */

		/* 统一图片/视频样式 */
		image,
		video {
			width: 100%;
			height: 100%;
			display: block;
			background-color: #eee;
		}

		/* --- 特殊情况适配 --- */

		/* 1张图：占满 */
		&:first-child:nth-last-child(1) {
			width: 160rpx;
			height: 160rpx;
		}

		/* 2张图：左右各一半 */
		&:nth-child(1):nth-last-child(2),
		&:nth-child(2):nth-last-child(1) {
			height: 160rpx;
		}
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