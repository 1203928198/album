<template>
	<view class="pmg" :class="mode === 'album' ? 'pmg--album' : 'pmg--video'">
		<view v-for="(cell, index) in gridItems" :key="cell.key" class="pmg-cell" @tap="handleCellTap(cell)">
			<image class="pmg-cover" :src="cell.cover" mode="aspectFill" lazy-load :fade-show="false"
				@error="handleCoverError(cell)"></image>
			<!-- 视频：居中播放键；图集：左上图片数量角标 -->
			<template v-if="mode !== 'album'">
				<view class="pmg-play">
					<view class="pmg-play-triangle"></view>
				</view>
			</template>
			<text v-else class="pmg-count">{{ cell.imageCount }}</text>
			<!-- 右上转发（视频/图集共用） -->
			<view class="pmg-action pmg-action--share" @tap.stop="emitShare(cell)">
				<u-icon name="share" size="24" color="#ffffff"></u-icon>
			</view>
			<!-- 右下加购（视频/图集共用） -->
			<view class="pmg-action pmg-action--cart" @tap.stop="emitCart(cell)">
				<u-icon name="shopping-cart" size="24" color="#ffffff"></u-icon>
			</view>
		</view>
	</view>
</template>

<script>
// 视频/图集 tab 的公共网格版式，供三处列表复用：
// - 大小分类页 subpages/productList/components/ProductList/ProductList.vue（mediaTab prop 切换）
// - 时间组页 subpages/user/components/ProductList/ProductList.vue（同上）
// - 店铺风格列表 subpages/user/components/Product.vue（tabIndex 2/3 分支）
// 交互约定（2026-10 与甲方确认）：
// - 视频格子点击 → previewMedia 弹层播放；图集格子点击 → previewImage 预览整组大图
// - 右上转发（视频/图集共用）→ emit share-tap（父级走既有分享链路）
// - 左上角标（图集）= 非视频图片数
// - 右下购物车 → emit cart-tap（父级走既有 onAddToCart → open-spec 规格弹窗链路）
import { getProductMediaList, isVideoMedia } from '@/utils/productListQuery.js';
import { getListThumbUrl, normalizeImageUrl } from '@/utils/imageUrl.js';
import { uploadUrl } from '@/utils/BaseUrl.js';

const FALLBACK_VIDEO_COVER = '/static/default_video_cover.jpg';
const FALLBACK_PRODUCT_IMAGE = '/static/default-product.jpg';

export default {
	name: 'ProductMediaGrid',
	props: {
		// 当前 tab 的商品列表（父级已完成 tab 过滤）
		list: {
			type: Array,
			default: () => []
		},
		// 网格版式：video=3列小视频（播放键/转发/加购），album=4列图集（数量角标/加购）
		mode: {
			type: String,
			default: 'video'
		},
		uploadsrc: {
			type: String,
			default: uploadUrl
		}
	},
	data() {
		return {
			// 封面/截帧图加载失败的格子 key 集合 → 回退默认封面图
			coverFailures: {}
		};
	},
	computed: {
		gridItems() {
			const rows = Array.isArray(this.list) ? this.list : [];
			return rows.map((item, index) => {
				const media = getProductMediaList(item);
				const images = media.filter((m) => !isVideoMedia(m));
				const key = String((item && (item.id || item.productId)) || 'cell-' + index);
				if (this.mode === 'album') {
					return {
						key,
						source: item,
						cover: this.resolveCover(this.mediaFileUrl(images[0]), FALLBACK_PRODUCT_IMAGE),
						videoUrl: '',
						poster: '',
						imageCount: images.length,
						imageUrls: images.map((m) => this.resolveCover(this.mediaFileUrl(m), '')).filter(Boolean)
					};
				}
				const video = media.find((m) => isVideoMedia(m)) || null;
				const videoUrl = this.mediaFileUrl(video);
				// 封面优先级：视频自带 coverUrl → COS/OSS 视频截帧（与店铺页三宫格同款兜底，
				// 修复"很多视频看不到封面"）→ 视频后紧跟的图片 → 默认封面图
				let posterResolved = '';
				if (video && video.coverUrl) {
					posterResolved = this.resolveCover(video.coverUrl, '');
				} else if (videoUrl) {
					// 截帧 URL 自带尺寸/格式参数，不能过 getListThumbUrl（会剥掉截帧参数）
					posterResolved = this.getVideoSnapshotUrl(videoUrl);
				}
				if (!posterResolved && images[0]) {
					posterResolved = this.resolveCover(this.mediaFileUrl(images[0]), '');
				}
				if (!posterResolved) posterResolved = FALLBACK_VIDEO_COVER;
				return {
					key,
					source: item,
					// 截帧/封面加载失败时回退默认图（coverFailures 记录，见 handleCoverError）
					cover: this.coverFailures[key] ? FALLBACK_VIDEO_COVER : posterResolved,
					videoUrl: videoUrl ? (normalizeImageUrl(videoUrl, this.uploadsrc) || videoUrl) : '',
					// 兜底图不作为 previewMedia 的 poster 传给原生播放器
					poster: posterResolved === FALLBACK_VIDEO_COVER ? '' : posterResolved,
					imageCount: 0,
					imageUrls: []
				};
			});
		}
	},
	methods: {
		// 视频截帧封面 URL：与 Product.vue 三宫格 getVideoSnapshotUrl 同款口径（纯 URL 计算）
		getVideoSnapshotUrl(videoUrl) {
			const url = normalizeImageUrl(videoUrl, uploadUrl);
			if (!url) return '';
			const cleanUrl = url.split('?')[0];
			if (cleanUrl.includes('.myqcloud.com/') || cleanUrl.includes('.cos.')) {
				return `${cleanUrl}?ci-process=snapshot&time=1&format=jpg&width=400`;
			}
			if (cleanUrl.includes('/api/files/')) {
				return cleanUrl.replace(/\.(mp4|mov|m4v|avi|mkv|webm)$/i, '.jpeg');
			}
			return `${cleanUrl}?x-oss-process=video/snapshot,t_1000,w_400,h_0,f_jpg`;
		},
		// 封面（含截帧 URL）加载失败：记录后回退默认封面图，避免格子空白
		handleCoverError(cell) {
			if (!cell || !cell.key || this.coverFailures[cell.key]) return;
			this.$set(this.coverFailures, cell.key, true);
		},
		mediaFileUrl(media) {
			if (!media) return '';
			if (typeof media === 'string' || typeof media === 'number') {
				const text = String(media).trim();
				return !text || text === '[object Object]' ? '' : text;
			}
			if (typeof media !== 'object' || Array.isArray(media)) return '';
			const value = media.fileUrl || media.filePath || media.url || media.src || media.path ||
				media.image || media.ossUrl || '';
			const text = String(value || '').trim();
			return !text || text === '[object Object]' ? '' : text;
		},
		resolveCover(url, fallback) {
			const normalized = getListThumbUrl(url, this.uploadsrc, 400);
			return normalized || fallback;
		},
		handleCellTap(cell) {
			if (this.mode === 'album') {
				this.previewAlbum(cell);
				return;
			}
			this.playVideo(cell);
		},
		// 视频：弹层播放（与列表缩略图 ImageCardComponent 同款 previewMedia 通道）
		playVideo(cell) {
			if (!cell.videoUrl) {
				uni.showToast({ title: '视频地址获取失败', icon: 'none' });
				return;
			}
			uni.previewMedia({
				sources: [{ url: cell.videoUrl, type: 'video', poster: cell.poster || '' }],
				current: 0,
				fail: () => {
					uni.showToast({ title: '视频播放失败', icon: 'none' });
				}
			});
		},
		// 图集：整组大图预览
		previewAlbum(cell) {
			const urls = (cell.imageUrls || []).filter(Boolean);
			if (!urls.length) return;
			uni.previewImage({ urls, current: 0 });
		},
		emitShare(cell) {
			this.$emit('share-tap', cell.source);
		},
		emitCart(cell) {
			this.$emit('cart-tap', cell.source);
		}
	}
};
</script>

<style scoped>
.pmg {
	display: flex;
	flex-wrap: wrap;
	padding: 2rpx;
	background: #ffffff;
}

.pmg-cell {
	position: relative;
	overflow: hidden;
	margin: 2rpx;
	background: #f2f3f5;
}

/* 视频 tab：3 列，约 3:4 竖版格子 */
.pmg--video .pmg-cell {
	width: calc(33.333% - 4rpx);
	padding-bottom: calc(44.444% - 4rpx);
	height: 0;
}

/* 图集 tab：4 列，约 5:6 格子 */
.pmg--album .pmg-cell {
	width: calc(25% - 4rpx);
	padding-bottom: calc(30% - 4rpx);
	height: 0;
}

.pmg-cover {
	position: absolute;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
}

.pmg-play {
	position: absolute;
	top: 50%;
	left: 50%;
	transform: translate(-50%, -50%);
	width: 64rpx;
	height: 64rpx;
	border-radius: 50%;
	background: rgba(0, 0, 0, 0.35);
	display: flex;
	align-items: center;
	justify-content: center;
}

.pmg-play-triangle {
	width: 0;
	height: 0;
	margin-left: 8rpx;
	border-style: solid;
	border-width: 14rpx 0 14rpx 22rpx;
	border-color: transparent transparent transparent #ffffff;
}

.pmg-count {
	position: absolute;
	top: 0;
	left: 0;
	padding: 2rpx 12rpx;
	font-size: 20rpx;
	line-height: 28rpx;
	color: #ffffff;
	background: rgba(0, 0, 0, 0.4);
	border-radius: 0 0 12rpx 0;
}

.pmg-action {
	position: absolute;
	width: 44rpx;
	height: 44rpx;
	border-radius: 50%;
	background: rgba(0, 0, 0, 0.28);
	display: flex;
	align-items: center;
	justify-content: center;
}

.pmg-action--cart {
	right: 8rpx;
	bottom: 8rpx;
}

.pmg-action--share {
	right: 8rpx;
	top: 8rpx;
}
</style>
