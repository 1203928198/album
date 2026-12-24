<template>
	<u-popup v-model="show" mode="bottom" @close="onClose" clearable>
		<view class="dialog">
			<view class="dialog-title-row">
				<view class="dialog-title">请选择商品</view>
<!--				<view class="video-preview-switch" v-if="hasAnyVideoMedia">-->
<!--					<text class="video-preview-switch__text">视频预览</text>-->
<!--					<u-switch v-model="videoPreviewEnabled" size="28" active-color="#3576f5"></u-switch>-->
<!--				</view>-->
			</view>
			<view class="search-bar">
				<u-search v-model="searchKeyword" placeholder="搜索商品名称 / 货号" :show-action="true" action-text="搜索"
					@search="onSearchInput" @custom="onSearchInput" @clear="onSearchClear"></u-search>
			</view>
			<view class="dialog-body">
				<scroll-view v-if="dataList.length > 0" scroll-y class="list" @scrolltolower="loadMore">
					<view class="item" v-for="(item, index) in dataList" :key="index" @click="onClick(item)">
						<u-checkbox class="item-check" :value="isChecked(item)" :disabled="isDisabled(item)"></u-checkbox>
						<view class="item-main">
							<view class="item-title ellipsis-2">{{ getProductTitle(item) }}</view>
							<view class="item-images">
								<scroll-view v-if="getProductMediaCards(item).length" scroll-x class="item-images-scroll"
									:show-scrollbar="false" enable-flex>
									<view class="item-images-track">
										<view v-for="(media, mediaIndex) in getProductMediaCards(item)"
											:key="`${item.id || 'product'}-${mediaIndex}`" class="item-image-cell">
											<image v-if="media.fileType !== 'video'" class="item-image" :src="media.fileUrl"
												mode="aspectFill" lazy-load></image>
											<view v-else class="thumb-video">
												<image class="item-image" :src="media.coverUrl" mode="aspectFill" lazy-load
													:fade-show="false"></image>
												<view class="play-btn"></view>
											</view>
										</view>
									</view>
								</scroll-view>
								<view v-else class="item-image-cell">
									<image class="item-image" :src="defaultProductThumb" mode="aspectFill" lazy-load></image>
								</view>
							</view>
						</view>
					</view>
					<view v-if="loadingMore" class="loading-more">
						<u-loading mode="circle" size="32"></u-loading>
						<text style="margin-left: 10rpx; color: #999; font-size: 26rpx">加载中...</text>
					</view>
					<view v-if="noMore && dataList.length > 0" class="no-more">
						<text style="color: #999; font-size: 26rpx">没有更多了</text>
					</view>
					<view class="list-bottom-space"></view>
				</scroll-view>
				<view v-if="loading && dataList.length === 0" class="loading-container">
					<u-loading mode="circle" size="60"></u-loading>
					<view style="margin-top: 20rpx; color: #999; font-size: 28rpx">加载中...</view>
				</view>
				<view v-if="!loading && dataList.length === 0" class="empty-container">
					<view class="empty-content">
						<u-icon name="shopping-cart-fill" size="72" color="#d6d6d6"></u-icon>
						<view class="empty-text">暂无数据</view>
					</view>
				</view>
			</view>
			<view class="footer">
				<u-button class="button" shape="circle" @click="cancel">取消</u-button>
				<u-button class="button" shape="circle" type="primary" @click="confirm">确定</u-button>
				<view class="safe-area-inset-bottom"></view>
			</view>
		</view>
	</u-popup>
</template>

<script>
	import {
		parseSpec
	} from '@/utils/validate.js'
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		normalizeImageUrl as normalizeMediaUrl
	} from '@/utils/imageUrl.js';
	import {
		checkUrlMediaType
	} from '@/utils/MediaUtil.js';
	export default {
		data() {
			return {
				show: false,
				uploadsrc: uploadUrl,
				loading: false,
				loadingMore: false,
				noMore: false,
				currentPage: 1,
				pageSize: 20,
				searchKeyword: '',
				searchTimer: null,
				queuedSearchKeyword: null,
				emptyReloadQueued: false,
				userId: null,
				dataList: [],
				resolve: null,
				disabledIds: [],
				// 已选项目：刷新后清空
				checkedList: [],
			};
		},
		computed: {
			checkedIds() {
				return this.checkedList.map((item) => item.id);
			},
			defaultProductThumb() {
				return 'https://qaw.wwyxc.xyz/api/files/images/public/Noimg.png';
			}
		},
		watch: {
			searchKeyword(newValue, oldValue) {
				const nextKeyword = this.getSearchKeyword(newValue);
				const prevKeyword = this.getSearchKeyword(oldValue);
				if (!nextKeyword && prevKeyword) {
					this.triggerReloadAll();
				}
			}
		},
		methods: {
			parseSpecList(specList) {
				return parseSpec(specList)
			},
			normalizeImageUrl(url) {
				if (!url) return '';
				return normalizeMediaUrl(url, this.uploadsrc).replace(/^http:\/\//i, 'https://');
			},
			getProductTitle(item) {
				if (!item) return '商品';
				const t = item.name || item.title || item.description || item.productName || item.product_name;
				return t ? String(t).trim() : '商品';
			},
			getImageUrl(img) {
				if (!img) return '';
				if (typeof img === 'object' && !Array.isArray(img)) {
					img = img.fileType === 'video'
						? (img.filePath ?? img.fileUrl ?? img.path ?? img.url ?? img.src ?? '')
						: (img.url ?? img.src ?? img.path ?? img.filePath ?? img.image ?? img.img ?? img.coverUrl ?? img.thumbUrl ?? img.fileUrl ?? '');
				}
				return img ? this.normalizeImageUrl(img) : '';
			},
			isVideoUrl(url) {
				if (!url) return false;
				const s = String(url).split('?')[0].toLowerCase();
				return checkUrlMediaType(s) === 'video' || /\.(mp4|mov|m4v|avi|mkv|webm)(#|$)/i.test(s) || s.includes('/video/');
			},
			getVideoCoverUrl(videoUrl) {
				const url = this.getImageUrl(videoUrl);
				if (!url) return '';
				const cleanUrl = url.split('?')[0];
				if (cleanUrl.includes('.myqcloud.com/') || cleanUrl.includes('.cos.')) {
					return `${cleanUrl}?x-oss-process=video/snapshot,t_1000,w_720,h_0,f_jpg`;
				}
				if (cleanUrl.includes('/api/files/')) {
					return cleanUrl.replace(/\.(mp4|mov|m4v|avi|mkv|webm|flv|m3u8)$/i, '.jpeg');
				}
				return `${cleanUrl}?x-oss-process=video/snapshot,t_1000,w_720,h_0,f_jpg`;
			},
			getProductMediaSource(item) {
				if (!item) return [];
				const candidates = [
					item.imageList,
					item.images,
					item.image,
					item.imageUrls,
					item.picUrls,
					item.detailList,
					item.mainImage,
					item.mainImageUrl,
					item.productImage,
					item.cover,
					item.coverUrl,
					item.videoUrl
				];
				for (let i = 0; i < candidates.length; i++) {
					const value = candidates[i];
					if (value === undefined || value === null) continue;
					if (Array.isArray(value) && value.length) return value;
					if (typeof value === 'string') {
						const trimmed = value.trim();
						if (trimmed && trimmed !== '[]') return trimmed;
					}
				}
				return [];
			},
			getProductMediaCards(item) {
				return this.praseImageListToObjList(this.getProductMediaSource(item));
			},
			praseImageListToObjList(listStr) {
				const list = this.parseSpecList(listStr);
				const result = [];
				for (let i = 0; i < list.length; i++) {
					const rawItem = list[i];
					const tempUrl = this.getImageUrl(rawItem);
					if (!tempUrl) continue;
					const coverUrlFromItem = rawItem && typeof rawItem === 'object' && !Array.isArray(rawItem)
						? this.getImageUrl(rawItem.coverUrl || rawItem.thumbUrl || rawItem.poster)
						: '';
					const isVideo = this.isVideoUrl(tempUrl || rawItem);
					if (isVideo) {
						result.push({
							fileUrl: tempUrl,
							coverUrl: coverUrlFromItem || this.getVideoCoverUrl(tempUrl),
							fileType: 'video'
						});
					} else {
						result.push({
							fileUrl: tempUrl,
							coverUrl: '',
							fileType: 'image'
						});
					}
				}
				return result;
			},
			async getDataList() {
				if (this.loading) return;
				const requestKeyword = this.getSearchKeyword(this.searchKeyword);
				this.loading = true;
				this.noMore = false;
				this.currentPage = 1;

				try {
					// 使用更轻量的 Lite 接口（跳过价格/分类/收藏等富化），并支持关键词搜索
					const data = await this.$get('/product/userLite/' + this.userId, {
						page: this.currentPage,
						size: this.pageSize,
						keyword: requestKeyword
					}, {
						showLoading: false,
					});

					const list = (data && data.success && data.data && data.data.products) ? data.data.products : [];
					this.dataList = list;
					// Lite 接口不返回总数，按返回条数判断是否到底
					this.noMore = list.length < this.pageSize;
				} catch (e) {
					this.dataList = [];
					this.noMore = true;
				} finally {
					this.loading = false;
					if (this.queuedSearchKeyword !== null && this.queuedSearchKeyword !== requestKeyword) {
						const queuedKeyword = this.queuedSearchKeyword;
						this.queuedSearchKeyword = null;
						this.requestSearch(queuedKeyword, true);
					} else {
						this.queuedSearchKeyword = null;
					}
				}
			},
			// 加载更多数据
			async loadMore() {
				if (this.loadingMore || this.noMore || this.loading) return;
				this.loadingMore = true;
				this.currentPage++;

				try {
					const data = await this.$get('/product/userLite/' + this.userId, {
						page: this.currentPage,
						size: this.pageSize,
						keyword: this.searchKeyword
					}, {
						showLoading: false,
					});

					const list = (data && data.success && data.data && data.data.products) ? data.data.products : [];
					if (list.length > 0) {
						this.dataList = this.dataList.concat(list);
					}
					if (list.length < this.pageSize) {
						this.noMore = true;
					}
				} catch (e) {
					this.noMore = true;
				} finally {
					this.loadingMore = false;
				}
			},
			open(disabledIds, userId) {
				return new Promise((resolve) => {
					this.resolve = resolve;
					this.show = true;
					this.disabledIds = Array.isArray(disabledIds) ? disabledIds : [];
					this.userId = userId;
					this.searchKeyword = '';
					this.dataList = [];
					this.checkedList = [];
					this.loading = false;
					this.loadingMore = false;
					this.noMore = false;
					this.currentPage = 1;
					// 加载第一页
					this.getDataList();
				});
			},
			getSearchKeyword(value) {
				if (typeof value === 'string') return value.trim();
				if (value && typeof value === 'object' && value.value !== undefined) {
					return String(value.value).trim();
				}
				return (this.searchKeyword || '').trim();
			},
			requestSearch(keyword, immediate = false) {
				const normalizedKeyword = this.getSearchKeyword(keyword);
				if (this.searchTimer) clearTimeout(this.searchTimer);
				if (this.loading) {
					this.queuedSearchKeyword = normalizedKeyword;
					return;
				}
				const run = () => {
					this.searchKeyword = normalizedKeyword;
					this.dataList = [];
					this.getDataList();
				};
				if (immediate) {
					run();
					return;
				}
				this.searchTimer = setTimeout(() => {
					run();
				}, 350);
			},
			triggerReloadAll() {
				if (this.emptyReloadQueued) return;
				this.emptyReloadQueued = true;
				this.$nextTick(() => {
					this.emptyReloadQueued = false;
					if (this.getSearchKeyword(this.searchKeyword) !== '') return;
					this.requestSearch('', true);
				});
			},
			// 搜索按钮/键盘搜索：按关键词查询第一页
			onSearchInput(value) {
				const keyword = this.getSearchKeyword(value);
				this.requestSearch(keyword, false);
			},
			onSearchClear() {
				if (this.searchTimer) clearTimeout(this.searchTimer);
				this.searchKeyword = '';
				this.triggerReloadAll();
			},
			confirm() {
				const res = this.checkedList;
				this.resolve(res);
				this.show = false;
			},
			cancel() {
				this.show = false;
			},
			onClose() {
				this.disabledIds = [];
				this.checkedList = [];
				this.loading = false;
				this.loadingMore = false;
				this.noMore = false;
				this.currentPage = 1;
				this.searchKeyword = '';
				this.queuedSearchKeyword = null;
				this.emptyReloadQueued = false;
				if (this.searchTimer) {
					clearTimeout(this.searchTimer);
					this.searchTimer = null;
				}
			},
			onClick(item) {
				if (this.isDisabled(item)) {
					return;
				}
				const findIndex = this.checkedList.findIndex(
					(item2) => item2.id == item.id
				);
				if (findIndex != -1) {
					this.checkedList.splice(findIndex, 1);
				} else {
					this.checkedList.push(item);
				}
			},
			isDisabled(item) {
				return this.disabledIds.map((id) => String(id)).includes(String(item.id));
			},
			isChecked(item) {
				return this.checkedIds.includes(item.id);
			},
		},
	};
</script>

<style scoped lang="scss">
	@import "@/style/empty.scss";

	.dialog {
		display: flex;
		flex-direction: column;
		height: 80vh;
		max-height: 80vh;
		box-sizing: border-box;
		overflow: hidden;
	}

	.dialog-title {
		font-size: 36rpx;
		text-align: center;
	}

	.dialog-title-row {
		flex-shrink: 0;
		position: relative;
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 20rpx 30rpx;
	}

	.video-preview-switch {
		position: absolute;
		right: 30rpx;
		display: flex;
		align-items: center;
		gap: 8rpx;
	}

	.video-preview-switch__text {
		font-size: 22rpx;
		color: var(--app-text-muted);
	}

	.search-bar {
		flex-shrink: 0;
		padding: 0 30rpx 16rpx;
	}

	.dialog-body {
		flex: 1;
		min-height: 0;
		display: flex;
		flex-direction: column;
		overflow: hidden;
	}

	.list {
		flex: 1;
		height: 0;
		min-height: 0;
		padding: 0 30rpx;
		width: 100%;
		box-sizing: border-box;

		.list-bottom-space {
			height: 20rpx;
		}

		.item {
			display: flex;
			align-items: flex-start;
			gap: 20rpx;
			padding: 24rpx 0;

			&:not(:first-child) {
				border-top: 1rpx solid var(--app-border);
			}

			.item-check {
				margin-top: 6rpx;
				flex-shrink: 0;
			}

			.item-main {
				flex: 1;
				min-width: 0;
			}

			.item-title {
				font-size: 28rpx;
				color: var(--app-text);
				line-height: 1.4;
			}

			.item-images {
				margin-top: 16rpx;
			}

			.item-images-scroll {
				width: 100%;
				white-space: nowrap;
			}

			.item-images-track {
				display: inline-flex;
				align-items: center;
				gap: 12rpx;
			}

			.item-image-cell {
					position: relative;
					flex: 0 0 auto;
					width: 130rpx;
					height: 130rpx;
					border-radius: 12rpx;
					overflow: hidden;
					background-color: var(--app-bg-end);
			}

			.item-image {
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
		}
	}

	.loading-container {
		flex: 1;
		min-height: 0;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		padding: 0;
	}

	.dialog-body > .empty-container {
		flex: 1;
		min-height: 0;
		padding: 0;
	}

	.loading-more, .no-more {
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 30rpx 0;
	}

	.footer {
		flex-shrink: 0;
		display: flex;
		flex-wrap: wrap;
		padding: 20rpx 30rpx;
		gap: 20rpx;
		border-top: 1rpx solid var(--app-border);
		background: #fff;

		.button {
			flex: 1;
		}

		.safe-area-inset-bottom {
			width: 100%;
			height: env(safe-area-inset-bottom);
		}
	}
</style>
