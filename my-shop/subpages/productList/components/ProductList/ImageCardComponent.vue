<template>
	<view>
		<view v-if="dataList.length > 0 && dataList.length < 4">
			<view class="product-images-3">
				<view class="left" v-if="dataList.length>0">
					<image v-if="dataList[0].fileType!=='video'" class="img" :src="resolveLocalSrc(dataList[0].fileUrl)" mode="aspectFill" lazy-load
						@error="handleImageError(dataList[0])" />
					<view v-if="dataList[0].fileType==='video'" class="thumb-video" @click.stop="previewMediaItem(dataList[0], 0)">
						<image :src="resolveLocalSrc(dataList[0].coverUrl) || defaultVideoCover" class="detail-video-poster" mode="aspectFill"
							@error="handleVideoCoverError(dataList[0])"></image>
						<view class="play-btn"></view>
					</view>
				</view>
				<view class="right" v-if="dataList.length>1">
					<view class="right-item" v-if="dataList.length>1">
						<image v-if="dataList[1].fileType!=='video'" class="img" :src="resolveLocalSrc(dataList[1].fileUrl)" mode="aspectFill" lazy-load
							@error="handleImageError(dataList[1])" />
						<view v-else class="thumb-video" @click.stop="previewMediaItem(dataList[1], 1)">
							<image :src="resolveLocalSrc(dataList[1].coverUrl) || defaultVideoCover" class="detail-video-poster" mode="aspectFill"
								@error="handleVideoCoverError(dataList[1])"></image>
							<view class="play-btn"></view>
						</view>
					</view>
					<view class="right-item" v-if="dataList.length>2">
						<image v-if="dataList[2].fileType!=='video'" class="img" :src="resolveLocalSrc(dataList[2].fileUrl)" mode="aspectFill" lazy-load
							@error="handleImageError(dataList[2])" />
						<view v-else class="thumb-video" @click.stop="previewMediaItem(dataList[2], 2)">
							<image :src="resolveLocalSrc(dataList[2].coverUrl) || defaultVideoCover" class="detail-video-poster" mode="aspectFill"
								@error="handleVideoCoverError(dataList[2])"></image>
							<view class="play-btn"></view>
						</view>
					</view>
				</view>
			</view>
		</view>
		<view v-if="dataList.length>= 4">
			<view class="product-images-33">
				<view class="img-box" v-for="(imgObj,index) in dataList.slice(0,4)" :key="index">
					<image v-if="imgObj.fileType!=='video'" class="img" :src="resolveLocalSrc(imgObj.fileUrl)" mode="aspectFill" lazy-load
						@error="handleImageError(imgObj)" />
					<view v-else class="thumb-video" @click.stop="previewMediaItem(imgObj, index)">
						<image :src="resolveLocalSrc(imgObj.coverUrl) || defaultVideoCover" class="detail-video-poster" mode="aspectFill"
							@error="handleVideoCoverError(imgObj)"></image>
						<view class="play-btn"></view>
					</view>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
	import baseURL, { uploadUrl } from '@/utils/BaseUrl';
	import { normalizeImageUrl } from '@/utils/imageUrl.js';

	export default {
		name: "ImageCardComponent",
		props: {
			dataList: {
				type: Array,
				default: () => []
			}
		},
		data() {
			return {
				defaultVideoCover: '/static/default_video_cover.jpg'
			};
		},
		methods: {
			/**
			 * 【2026-10-29 修复｜列表图片全部加载失败】
			 *
			 * <p>现象：开发者工具 Network 里图片地址是 https://127.0.0.1:19999/api/files/images/…，
			 * 状态 (failed) write EPROTO（对纯 HTTP 图片端口发了 TLS 握手）→ 列表图片全空白；
			 * 同一张图用 http 访问是 200。</p>
			 *
			 * <p>原因：卡片数据里的 fileUrl/coverUrl 可能来自历史缓存、后端字段或待发布快照，
			 * 未经过统一归一化，https + 19999 被原样塞给 &lt;image&gt;。这里在**渲染出口**统一处理：</p>
			 * <ol>
			 *   <li>normalizeImageUrl：把本系统上传目录地址改写到当前环境上传域名；</li>
			 *   <li>loopback 主机（127.0.0.1 / localhost / 0.0.0.0）强制 http；</li>
			 *   <li>包内静态资源（/static/…）原样返回，不拼域名。</li>
			 * </ol>
			 *
			 * @param {String} raw 原始地址
			 * @returns {String} 可直接给 &lt;image&gt; 使用的地址（空值返回空串）
			 */
			resolveLocalSrc(raw) {
				if (!raw) return '';
				const value = String(raw);
				if (value.startsWith('/static/') || value.startsWith('static/')) return value;
				const normalized = normalizeImageUrl(value, uploadUrl) || value;
				return String(normalized).replace(
					/^https:\/\/(?=[^/]*(?:127\.0\.0\.1|localhost|0\.0\.0\.0))/i,
					'http://'
				);
			},
			/**
			 * 【2026-10-29 新增】列表缩略图加载失败的两级兜底。
			 *
			 * <p>背景：本地图片地址可能指向图片服务（127.0.0.1:19999）或后端（:9999），
			 * 也可能被拼成 https 而图片服务只有 http —— 任一情况都会让 `<image>` 静默失败，
			 * 列表里只剩一个空白格子，非常难排查（之前就是这样）。</p>
			 *
			 * <p>兜底顺序：① 换到 API 后端同路径再试一次（后端也映射了 /api/files/images/）；
			 * ② 仍失败则用本地占位图，至少让"加载失败"可见。</p>
			 */
			handleImageError(item) {
				if (!item || typeof item !== 'object') return;
				const src = String(item.fileUrl || '');
				if (!item.__hostRetried && /^https?:\/\//i.test(src)) {
					const apiOrigin = String(baseURL || '').replace(/\/api\/?$/i, '');
					if (apiOrigin) {
						const path = src.replace(/^https?:\/\/[^/]+/i, '');
						const retry = apiOrigin + path;
						if (retry && retry !== src) {
							this.$set(item, '__hostRetried', true);
							this.$set(item, 'fileUrl', retry);
							return;
						}
					}
				}
				this.$set(item, 'fileUrl', '/static/default-product.jpg');
			},
			/** 视频封面加载失败：退到默认视频占位图 */
			handleVideoCoverError(item) {
				if (!item || typeof item !== 'object') return;
				if (item.coverUrl !== this.defaultVideoCover) {
					this.$set(item, 'coverUrl', this.defaultVideoCover);
				}
			},
			previewMediaItem(item, index) {
				if (item.fileType === 'video') {
					uni.previewMedia({
						sources: [{
							url: item.fileUrl,
							type: 'video',
							poster: item.coverUrl || ''
						}],
						current: 0,
						success: () => {},
						fail: () => {
							uni.showToast({
								title: '视频播放失败',
								icon: 'none'
							});
						}
					});
				}
			}
		}
	}
</script>

<style scoped>
	.product-images-3 {
		width: 160rpx;
		height: 160rpx;
		display: flex;
		overflow: hidden;
	}

	.left {
		flex: 1;
		overflow: hidden;
		margin-right: 2rpx;
	}

	.right {
		flex: 1;
		display: flex;
		flex-direction: column;
		overflow: hidden;
		margin-left: 2rpx;
	}

	.right-item {
		flex: 1;
		overflow: hidden;
		margin-top: 2rpx;
	}

	.right-item:first-child {
		margin-top: 0;
	}

	.img {
		width: 100%;
		height: 100%;
	}

	.product-images-33 {
		width: 160rpx;
		height: 160rpx;
		display: flex;
		flex-direction: row;
		flex-wrap: wrap;
		align-content: flex-start;
		overflow: hidden;
		background-color: #f5f5f5;
	}

	.img-box {
		width: 79rpx;
		height: 79rpx;
		overflow: hidden;
		box-sizing: border-box;
		border: 1rpx solid #fff;
	}

	.img-box .thumb-video,
	.img-box .detail-video-poster {
		width: 100%;
		height: 100%;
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
	}

	.play-btn::after {
		content: '';
		width: 0;
		height: 0;
		border-style: solid;
		border-width: 9rpx 0 9rpx 15rpx;
		border-color: transparent transparent transparent #ffffff;
		margin-left: 4rpx;
	}

	.detail-video-poster {
		width: 100%;
		height: 100%;
	}
</style>
