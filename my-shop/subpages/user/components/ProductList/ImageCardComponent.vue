<template>
	<view :class="{ 'image-card--moments': variant === 'moments' }">
		<view v-if="dataList.length > 0 &&
		dataList.length < 4">
			<view class="product-images-3">
				<view class="left" v-if="dataList.length>0" @tap.stop="$emit('preview', 0)">
					<LoadingMediaImage v-if="dataList[0].fileType!=='video'" :src="getImageUrl(dataList[0])" :failed="!!dataList[0].imageLoadFailed" @error="handleImageError(dataList[0])" @retry="retryImage(dataList[0])" />
					<view v-if="dataList[0].fileType==='video'" class="thumb-video">
						<LoadingMediaImage :src="getVideoCoverUrl(dataList[0])" :failed="!!dataList[0].coverLoadFailed" @error="handleVideoCoverError(dataList[0])" @retry="retryVideoCover(dataList[0])" />
						<view v-if="!dataList[0].coverLoadFailed" class="play-btn"></view>
					</view>
				</view>
				<view class="right" v-if="dataList.length>1">
					<view class="right-item" v-if="dataList.length>1" @tap.stop="$emit('preview', 1)">
						<template v-if="dataList[1].fileType!=='video'">
							<LoadingMediaImage :src="getImageUrl(dataList[1])" :failed="!!dataList[1].imageLoadFailed" @error="handleImageError(dataList[1])" @retry="retryImage(dataList[1])" />
						</template>
						<view v-else class="thumb-video">
							<LoadingMediaImage :src="getVideoCoverUrl(dataList[1])" :failed="!!dataList[1].coverLoadFailed" @error="handleVideoCoverError(dataList[1])" @retry="retryVideoCover(dataList[1])" />
							<view v-if="!dataList[1].coverLoadFailed" class="play-btn"></view>
						</view>
					</view>
					<view class="right-item" v-if="dataList.length>2" @tap.stop="$emit('preview', 2)">
						<template v-if="dataList[2].fileType!=='video'">
							<LoadingMediaImage :src="getImageUrl(dataList[2])" :failed="!!dataList[2].imageLoadFailed" @error="handleImageError(dataList[2])" @retry="retryImage(dataList[2])" />
						</template>
						<view v-else class="thumb-video">
							<LoadingMediaImage :src="getVideoCoverUrl(dataList[2])" :failed="!!dataList[2].coverLoadFailed" @error="handleVideoCoverError(dataList[2])" @retry="retryVideoCover(dataList[2])" />
							<view v-if="!dataList[2].coverLoadFailed" class="play-btn"></view>
						</view>
					</view>
				</view>
			</view>
		</view>
		<view v-if="dataList.length>= 4">
			<!-- 图片区域：Flex换行布局，只显示4张 -->
			<view class="product-images-33">
				<view class="img-box" v-for="(imgObj,index) in dataList.slice(0,4)" :key="index" @tap.stop="$emit('preview', index)">
					<template v-if="imgObj.fileType!=='video'">
						<LoadingMediaImage :src="getImageUrl(imgObj)" :failed="!!imgObj.imageLoadFailed" @error="handleImageError(imgObj)" @retry="retryImage(imgObj)" />
					</template>
					<view v-else class="thumb-video">
						<LoadingMediaImage :src="getVideoCoverUrl(imgObj)" :failed="!!imgObj.coverLoadFailed" @error="handleVideoCoverError(imgObj)" @retry="retryVideoCover(imgObj)" />
						<view v-if="!imgObj.coverLoadFailed" class="play-btn"></view>
					</view>
				</view>
			</view>
		</view>
	</view>
</template>
<script>
	import LoadingMediaImage from './LoadingMediaImage.vue';
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		formatRelativeDayPrecise,
		parseSpec
	} from '@/utils/validate.js'
	import {
		normalizeImageUrl,
		getVideoPosterUrl
	} from '@/utils/imageUrl.js'
	import {
		isTabBarPage
	} from '@/utils/tabBar.js';
	export default {
		components: { LoadingMediaImage },
		props: {
			dataList: { // 传递过来的店铺用户id
				default: []
			},
			variant: {
				type: String,
				default: ''
			},
		},
		methods: {
			/**
			 * 【2026-10-29 修复｜列表图片全部加载失败】
			 *
			 * <p>现象：开发者工具 Network 里图片地址是 https://127.0.0.1:19999/api/files/images/…，
			 * 状态 (failed) write EPROTO（对纯 HTTP 图片端口发了 TLS 握手）→ 列表图片全空白；
			 * 而同一张图用 http 访问是 200。</p>
			 *
			 * <p>原因：卡片数据里的 fileUrl/coverUrl 可能来自历史缓存、后端字段或待发布快照，
			 * 没有经过统一归一化，于是 https + 19999 原样下发给了 &lt;image&gt;。
			 * 这里在**渲染出口**再兜一次，保证最终 src 一定可用：</p>
			 * <ol>
			 *   <li>normalizeImageUrl：把本系统上传目录地址改写到当前环境上传域名；</li>
			 *   <li>loopback 主机（127.0.0.1 / localhost / 0.0.0.0）强制 http（本地服务没有 TLS）；</li>
			 *   <li>包内静态资源（/static/…）原样返回，绝不拼域名。</li>
			 * </ol>
			 *
			 * @param {String} raw 原始地址
			 * @returns {String} 可直接给 &lt;image&gt; 使用的地址（空值返回空串）
			 */
			resolveLocalSrc(raw) {
				if (!raw) return '';
				const value = String(raw);
				// 包内静态资源（占位图等）不能拼域名，原样使用
				if (value.startsWith('/static/') || value.startsWith('static/')) return value;
				const normalized = normalizeImageUrl(value, uploadUrl) || value;
				const finalUrl = String(normalized).replace(
					/^https:\/\/(?=[^/]*(?:127\.0\.0\.1|localhost|0\.0\.0\.0))/i,
					'http://'
				);
				return finalUrl;
			},
			getImageUrl(item) {
				if (!item || item.imageLoadFailed) return '';
				// 朋友圈单张图占大图区域，直接使用保留的原图，避免放大宫格缩略图。
				if (this.variant === 'moments' && this.dataList.length === 1 && item && item.originalFileUrl) {
					return this.resolveLocalSrc(item.originalFileUrl);
				}
				return this.resolveLocalSrc(item && item.fileUrl);
			},
			handleImageError(item) {
				if (!item || typeof item !== 'object' || item.imageLoadFailed) return;
				if (item.originalFileUrl && item.originalFileUrl !== this.getImageUrl(item) && !item.originalFallbackTried) {
					this.$set(item, 'originalFallbackTried', true);
					this.$set(item, 'fileUrl', item.originalFileUrl);
					return;
				}
				this.$set(item, 'imageLoadFailed', true);
			},
			retryImage(item) {
				if (!item || typeof item !== 'object') return;
				this.$set(item, 'imageLoadFailed', false);
				this.$set(item, 'originalFallbackTried', false);
			},
			retryVideoCover(item) {
				if (item && typeof item === 'object') this.$set(item, 'coverLoadFailed', false);
			},
			getVideoCoverUrl(item) {
				if (item && item.coverLoadFailed) return '';
				// 保留封面归一化；无封面时由纯 CSS 占位承接，不请求默认封面图片。
				return this.resolveLocalSrc(item && (item.coverUrl || getVideoPosterUrl(item, uploadUrl)));
			},
			handleVideoCoverError(item) {
				if (!item || typeof item !== 'object' || item.coverLoadFailed) return;
				const nextCoverUrl = item.coverFallbackUrl || '';
				if (nextCoverUrl && item.coverUrl !== nextCoverUrl) {
					this.$set(item, 'coverUrl', nextCoverUrl);
					this.$set(item, 'coverFallbackUrl', '');
					return;
				}
				this.$set(item, 'coverLoadFailed', true);
			}
		}
	}
</script>
<style lang="scss" scoped>
	@import "@/style/empty.scss";

	.product-images-3 {
		background: #fff;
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
		background: #fff;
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
		background-color: #fff;
	}

	/* 每个图片的小盒子 */
	.img-box {
		background: #fff;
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
			background-color: #fff;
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

		.image-card--moments {
			.product-images-3,
			.product-images-33 {
				width: 340rpx;
				height: 340rpx;
				max-width: 100%;
				border-radius: 0;
				background-color: #fff;
			}

		.product-images-3 {
			gap: 6rpx;
		}

			.product-images-33 {
				width: 340rpx;
				height: 340rpx;
				display: grid;
				grid-template-columns: repeat(2, 169rpx);
				grid-auto-rows: 169rpx;
				gap: 2rpx;
				align-content: start;
				background-color: #fff;
			}

			.img-box {
				width: 169rpx !important;
				height: 169rpx !important;
				border: 0;
				border-radius: 0;
				background-color: #fff;
			}
	}
</style>
