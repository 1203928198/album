<template>
	<u-popup
		v-model="visible"
		mode="bottom"
		border-radius="24"
		:mask-close-able="true"
		height="80%"
	>
		<view class="material-popup">
			<!-- 头部 -->
			<view class="material-header">
				<view class="material-close" @click="close">
					<u-icon name="close" color="#333" size="36"></u-icon>
				</view>
				<text class="material-title">素材库</text>
				<view class="material-album" @click="chooseFromAlbum">
					<u-icon name="photo" color="#333" size="28"></u-icon>
					<text class="material-album-text">从手机相册选</text>
				</view>
			</view>

			<!-- 标签 -->
			<view class="material-tabs">
				<view
					class="material-tab"
					:class="{ active: tab === 'product' }"
					@click="tab = 'product'"
				>
					<text class="material-tab-text">商品图</text>
					<view v-if="tab === 'product'" class="material-tab-line"></view>
				</view>
				<view
					class="material-tab"
					:class="{ active: tab === 'category' }"
					@click="tab = 'category'"
				>
					<text class="material-tab-text">品类图</text>
					<view v-if="tab === 'category'" class="material-tab-line"></view>
				</view>
			</view>

			<!-- 品类分类标签 -->
			<scroll-view v-if="tab === 'category'" scroll-x class="category-tabs-wrap">
				<view class="category-tabs">
					<view
						v-for="cat in categoryList"
						:key="cat.id"
						class="category-tab"
						:class="{ active: currentCategory === cat.id }"
						@click="currentCategory = cat.id"
					>
						<text class="category-tab-text">{{ cat.name }}</text>
					</view>
				</view>
			</scroll-view>

			<!-- 搜索（商品图） -->
			<view v-if="tab === 'product'" class="material-search">
				<u-icon name="search" color="#999" size="28"></u-icon>
				<input
					class="material-search-input"
					v-model="search"
					placeholder="搜索"
					confirm-type="search"
				/>
				<view v-if="search" class="material-search-clear" @click="clearSearch">
					<u-icon name="close-circle-fill" color="#c0c4cc" size="28"></u-icon>
				</view>
				<image
					class="material-search-camera"
					src="https://qaw.wwyxc.xyz/api/files/images/public/xiangji.png"
					@tap.stop="photoSearch"
				/>
			</view>

			<!-- 搜索（品类图） -->
			<view v-else class="material-search">
				<u-icon name="search" color="#999" size="28"></u-icon>
				<input
					class="material-search-input"
					v-model="categorySearch"
					placeholder="搜索"
					confirm-type="search"
				/>
				<view v-if="categorySearch" class="material-search-clear" @click="categorySearch = ''">
					<u-icon name="close-circle-fill" color="#c0c4cc" size="28"></u-icon>
				</view>
			</view>

			<!-- 内容 -->
			<scroll-view
				scroll-y
				class="material-content"
				@scrolltolower="onScrollToLower"
			>
				<!-- 商品图 -->
				<view v-if="tab === 'product'" class="material-grid">
					<view v-if="imageSearchTip" class="image-search-tip">
						<text class="image-search-tip-text">{{ imageSearchTip }}</text>
					</view>
					<view
						v-for="product in productList"
						:key="product.id"
						v-show="getProductThumbUrl(product)"
						class="material-grid-item"
						:class="{ active: selected && selected.url === getProductThumbUrl(product) }"
						@click="selectMaterial({ url: getProductThumbUrl(product), name: product.name })"
					>
						<image class="material-grid-img" :src="getProductThumbUrl(product)" mode="aspectFill"></image>
						<view v-if="selected && selected.url === getProductThumbUrl(product)" class="material-check">
							<u-icon name="checkbox-mark" color="#fff" size="28"></u-icon>
						</view>
					</view>
					<view v-if="loading" class="material-loading">
						<text class="loading-text">加载中...</text>
					</view>
					<view v-if="!loading && !hasMore && !imageSearchTip && productList.length > 0" class="material-empty">
						<text class="material-empty-text">- 已加载全部 -</text>
					</view>
					<view v-if="!loading && productList.length === 0 && !imageSearchTip" class="material-empty">
						<text class="material-empty-text">暂无商品</text>
					</view>
				</view>

				<!-- 品类图 -->
				<view v-else class="material-grid">
					<view
						v-for="item in filteredCategoryItems"
						:key="item.name"
						class="material-grid-item"
						:class="{ active: selected && selected.url === getCategoryImageUrl(item) }"
						@click="selectMaterial({ url: getCategoryImageUrl(item), name: item.name })"
					>
						<view class="material-grid-img-wrap">
							<image class="material-grid-img" :src="getCategoryImageUrl(item)" mode="aspectFill"></image>
							<view v-if="selected && selected.url === getCategoryImageUrl(item)" class="material-check">
								<u-icon name="checkbox-mark" color="#fff" size="28"></u-icon>
							</view>
						</view>
						<text class="material-grid-name">{{ item.name }}</text>
					</view>
					<view v-if="filteredCategoryItems.length === 0" class="material-empty">
						<text class="material-empty-text">暂无品类</text>
					</view>
				</view>
			</scroll-view>

			<!-- 底部 -->
			<view class="material-footer">
				<view class="material-confirm" @click="confirm">确定</view>
				<view class="safe-area"></view>
			</view>
		</view>
	</u-popup>
</template>

<script>
import baseURL, { uploadUrl } from '@/utils/BaseUrl';
import { getListThumbUrl } from '@/utils/imageUrl.js';
import { compressImageForSearch } from '@/utils/imageCompress.js';
import {
	IMAGE_SEARCH_REQUEST_TIMEOUT,
	buildImageSearchFormData,
	finishImageSearchLoading,
	getImageSearchError,
	getImageSearchResponseError,
	normalizeImageSearchResponse,
	startImageSearchLoading,
	uploadImageSearchWithRetry,
} from '@/utils/imageSearch.js';
import { CATEGORY_DATA } from '../categoryData.js';

/**
 * 素材库选择器：选择一张图片（商品图 / 品类图 / 手机相册）后返回
 * 用法：
 *   <MaterialLibraryPicker ref="materialLibrary" @confirm="onMaterialSelected" />
 *   this.$refs.materialLibrary.open();
 * confirm 回调参数：{ url, name, source: 'library' | 'album' }
 */
export default {
	name: 'MaterialLibraryPicker',
	props: {
		// 商家用户ID，不传则从缓存读取
		userId: {
			type: [String, Number],
			default: '',
		},
	},
	data() {
		return {
			visible: false,
			tab: 'product', // 'product' | 'category'
			search: '',
			categorySearch: '',
			searchTimer: null,
			productList: [],
			loading: false,
			pageNo: 1,
			hasMore: true,
			selected: null,
			imageSearchTip: '',
			imageSearching: false,
			imageSearchRequestId: 0,
			suppressSearchWatch: false,
			currentCategory: 'fushi',
			categoryList: CATEGORY_DATA.map(item => ({ id: item.id, name: item.name })),
			innerUserId: '',
		};
	},
	computed: {
		currentCategoryItems() {
			const category = CATEGORY_DATA.find(cat => cat.id === this.currentCategory);
			return category ? category.children : [];
		},
		// 品类图按关键词本地过滤
		filteredCategoryItems() {
			const keyword = this.categorySearch.trim().toLowerCase();
			const items = this.currentCategoryItems;
			if (!keyword) return items;
			return items.filter(item => item.name && item.name.toLowerCase().includes(keyword));
		},
		effectiveUserId() {
			return this.userId || this.innerUserId;
		},
	},
	watch: {
		// 搜索内容变更时防抖触发搜索
		search() {
			// 拍图搜索回填清空输入框时不触发关键词搜索
			if (this.suppressSearchWatch) {
				this.suppressSearchWatch = false;
				return;
			}
			this.imageSearchTip = '';
			if (this.searchTimer) clearTimeout(this.searchTimer);
			this.searchTimer = setTimeout(() => {
				this.handleSearch();
			}, 300);
		},
	},
	methods: {
		/** 打开弹窗（供父组件通过 ref 调用） */
		open() {
			this.tab = 'product';
			this.selected = null;
			this.search = '';
			this.categorySearch = '';
			this.imageSearchTip = '';
			this.imageSearching = false;
			this.productList = [];
			this.pageNo = 1;
			this.hasMore = true;
			if (!this.effectiveUserId) {
				this.innerUserId = uni.getStorageSync('id');
			}
			this.visible = true;
			this.$nextTick(() => {
				this.loadProducts();
			});
		},
		close() {
			this.visible = false;
		},
		/** 加载商品图库列表 */
		async loadProducts(isLoadMore = false) {
			if (!this.effectiveUserId) {
				console.error('[MaterialLibraryPicker][loadProducts] userId is null');
				return;
			}

			if (!isLoadMore && !this.hasMore) {
				return;
			}

			if (this.loading) {
				return;
			}

			this.loading = true;

			try {
				const params = {
					sortType: 'comprehensive',
					status: 'published',
					keyword: this.search.trim(),
					page: isLoadMore ? ++this.pageNo : this.pageNo,
					size: 20,
				};

				const res = await this.$get(`/product/userLite/${this.effectiveUserId}`, params, { showLoading: false });

				let list = (res && res.data && res.data.products) ? res.data.products : [];

				if (isLoadMore) {
					this.productList = [...this.productList, ...list];
				} else {
					this.productList = list;
				}

				this.hasMore = list.length >= params.size;
			} catch (error) {
				console.error('[MaterialLibraryPicker][loadProducts] 查询失败:', error);
				if (!isLoadMore) {
					uni.showToast({ title: '加载失败', icon: 'none' });
				}
			} finally {
				this.loading = false;
			}
		},
		/** 判断是否为视频 URL */
		isVideoUrl(url) {
			if (!url) return false;
			const u = url.toLowerCase();
			return u.endsWith('.mp4') || u.endsWith('.mov') || u.endsWith('.avi') || u.includes('/video/');
		},
		/** 获取商品缩略图 URL（使用 imageList[0]，如果是视频则取 imageList[1]，imageList[1]不存在时返回 null） */
		getProductThumbUrl(product) {
			if (!product) return null;

			let img = product.image || '';

			if (!img && product.imageList) {
				let imageList = product.imageList;
				if (typeof imageList === 'string') {
					try {
						imageList = JSON.parse(imageList);
					} catch (e) {
						console.error('[MaterialLibraryPicker][getProductThumbUrl] 解析 imageList 失败:', e);
						imageList = [];
					}
				}
				if (Array.isArray(imageList) && imageList.length > 0) {
					if (this.isVideoUrl(imageList[0])) {
						if (imageList.length > 1) {
							img = imageList[1];
						} else {
							return null;
						}
					} else {
						img = imageList[0];
					}
				}
			}

			if (typeof img === 'object') {
				img = (img && (img.filePath || img.url)) || '';
			}

			return img ? getListThumbUrl(img, uploadUrl) : null;
		},
		/** 获取品类图片 URL */
		getCategoryImageUrl(item) {
			if (!item) return '';
			const { row, col } = item;
			return `https://qaw.wwyxc.xyz/api/files/shop/sucai/${this.currentCategory}/${row}_${col}.png`;
		},
		/** 搜索触发（防抖后调用） */
		handleSearch() {
			this.pageNo = 1;
			this.hasMore = true;
			this.productList = [];
			this.loadProducts();
		},
		/** 清除搜索关键词 */
		clearSearch() {
			this.search = '';
			this.imageSearchTip = '';
			this.hasMore = true;
		},
		/** 拍图搜索（结果直接展示在商品图列表中，不跳转页面） */
		photoSearch() {
			const token = uni.getStorageSync('token');
			if (!token) {
				uni.showToast({ title: '请先登录', icon: 'none' });
				return;
			}
			if (this.imageSearching) return;
			uni.showActionSheet({
				itemList: ['拍照', '从相册选择'],
				success: (res) => {
					const sourceType = res.tapIndex === 0 ? 'camera' : 'album';
					uni.chooseImage({
						count: 1,
						sizeType: ['compressed'],
						sourceType: [sourceType], // 单一来源，避免 iOS 系统 ActionSheet 定位错乱
						success: (imgRes) => {
							const temp = imgRes.tempFilePaths && imgRes.tempFilePaths[0];
							if (temp) this.searchByImage(temp, token);
						},
					});
				},
			});
		},
		/** 上传图片进行以图搜图，结果写入商品图列表 */
		async searchByImage(filePath, token) {
			this.imageSearching = true;
			const requestId = ++this.imageSearchRequestId;
			startImageSearchLoading({ title: '识别中...', mask: true });

			let uploadFilePath = filePath;
			try {
				uploadFilePath = await compressImageForSearch(filePath);
			} catch (e) {
				finishImageSearchLoading();
				this.imageSearching = false;
				uni.showToast({ title: '上传失败，请重试', icon: 'none' });
				return;
			}
			if (requestId !== this.imageSearchRequestId) {
				finishImageSearchLoading();
				return;
			}

			const formData = buildImageSearchFormData({
				page: 1,
				size: 20,
				searchScope: 'shop',
				targetUserId: String(this.effectiveUserId || ''),
				mediaType: 'image',
			});

			uploadImageSearchWithRetry({
				url: baseURL + '/product/searchByImage',
				showLoading: false,
				timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
				filePath: uploadFilePath,
				name: 'image',
				header: {
					Authorization: 'Bearer ' + token,
				},
				formData,
				success: (uploadFileRes) => {
					const result = normalizeImageSearchResponse(uploadFileRes);
					if (requestId !== this.imageSearchRequestId) {
						finishImageSearchLoading();
						return;
					}
					this.imageSearching = false;
					finishImageSearchLoading();
					if (result.ok) {
						const items = result.items || [];
						// 清空输入框但不触发关键词搜索
						this.suppressSearchWatch = true;
						this.search = '';
						this.pageNo = 1;
						this.hasMore = false;
						this.productList = items;
						this.imageSearchTip = items.length ? `找到 ${items.length} 个相似商品` : '未找到相似商品';
					} else {
						const responseError = getImageSearchResponseError(result, '未找到相似商品');
						uni.showToast({ title: responseError.message, icon: 'none' });
					}
				},
				fail: (error) => {
					finishImageSearchLoading();
					if (requestId !== this.imageSearchRequestId) return;
					this.imageSearching = false;
					const searchError = getImageSearchError(error, '图片上传失败，请重试');
					if (!searchError.silent) uni.showToast({ title: searchError.message, icon: 'none' });
				},
			});
		},
		/** 滚动到底部加载更多 */
		onScrollToLower() {
			if (this.hasMore && !this.loading && this.tab === 'product') {
				this.loadProducts(true);
			}
		},
		selectMaterial(img) {
			this.selected = img;
		},
		/** 确定选择，向父组件返回所选图片 */
		confirm() {
			if (!this.selected) {
				uni.showToast({ title: '请选择一张图片', icon: 'none' });
				return;
			}
			this.$emit('confirm', { ...this.selected, source: 'library' });
			this.close();
		},
		/** 从手机相册选择，选择后向父组件返回临时图片 */
		chooseFromAlbum() {
			uni.chooseImage({
				count: 1,
				sizeType: ['compressed'],
				sourceType: ['album'],
				success: (res) => {
					const temp = res.tempFilePaths && res.tempFilePaths[0];
					if (!temp) return;
					this.$emit('confirm', { url: temp, name: '', source: 'album' });
					this.close();
				},
			});
		},
	},
};
</script>

<style scoped lang="scss">
.material-popup {
	display: flex;
	flex-direction: column;
	height: 100%;
	background: #fff;
}
.material-header {
	display: flex;
	align-items: center;
	justify-content: space-between;
	height: 96rpx;
	padding: 0 24rpx;
	border-bottom: 1rpx solid #f0f0f0;
}
.material-close { width: 80rpx; }
.material-title {
	flex: 1;
	text-align: center;
	font-size: 34rpx;
	font-weight: 600;
	color: #1a1a1a;
}
.material-album {
	width: 180rpx;
	display: flex;
	align-items: center;
	justify-content: flex-end;
	gap: 6rpx;
}
.material-album-text { font-size: 24rpx; color: #333; }
.material-tabs {
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 56rpx;
	height: 88rpx;
	border-bottom: 1rpx solid #f5f5f5;
}
.material-tab {
	position: relative;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	height: 100%;
}
.material-tab-text { font-size: 30rpx; color: #999; }
.material-tab.active .material-tab-text { color: #1a1a1a; font-weight: 600; }
.material-tab-line {
	position: absolute;
	bottom: 12rpx;
	width: 40rpx;
	height: 6rpx;
	border-radius: 3rpx;
	background: #42c36b;
}
.material-search {
	display: flex;
	align-items: center;
	margin: 20rpx 24rpx;
	padding: 0 20rpx;
	height: 72rpx;
	border-radius: 36rpx;
	background: #f5f5f5;
}
.material-search-input {
	flex: 1;
	margin: 0 14rpx;
	font-size: 28rpx;
	color: #333;
	height: 100%;
	background: transparent;
}
.material-search-clear { padding: 0 6rpx; display: flex; align-items: center; }
.material-search-camera { width: 34rpx; height: 34rpx; flex-shrink: 0; margin-left: 8rpx; }
.image-search-tip { width: 100%; padding: 8rpx 0 16rpx; text-align: center; }
.image-search-tip-text { font-size: 26rpx; color: #42c36b; }
.category-tabs-wrap {
	white-space: nowrap;
	border-bottom: 1rpx solid #f0f0f0;
}
.category-tabs {
	display: flex;
	flex-wrap: nowrap;
	width: max-content;
	padding: 16rpx 24rpx;
	gap: 24rpx;
}
.category-tab {
	flex-shrink: 0;
	padding: 12rpx 24rpx;
	border-radius: 32rpx;
	background: #f5f5f5;
}
.category-tab.active {
	background: #42c36b;
}
.category-tab-text {
	font-size: 26rpx;
	color: #666;
}
.category-tab.active .category-tab-text {
	color: #fff;
}
.material-content {
	flex: 1;
	height: 0;
	padding: 0 24rpx;
	overflow: hidden;
}
.material-grid {
	display: flex;
	flex-wrap: wrap;
	gap: 16rpx;
	padding-bottom: 20rpx;
}
.material-grid-item {
	position: relative;
	width: calc((100% - 96rpx) / 4);
	height: 180rpx;
	border-radius: 12rpx;
	overflow: hidden;
	border: 2rpx solid transparent;
	box-sizing: border-box;
	display: flex;
	flex-direction: column;
}
.material-grid-item .material-grid-img {
	width: 100%;
	height: 140rpx;
	border-radius: 12rpx;
}
.material-grid-item.active { border-color: #42c36b; }
.material-grid-img-wrap {
	position: relative;
	width: 100%;
	height: 140rpx;
	border-radius: 12rpx 12rpx 0 0;
	overflow: hidden;
}
.material-grid-img { width: 100%; height: 100%; }
.material-grid-name {
	flex: 1;
	padding: 8rpx 6rpx;
	background: #f5f5f5;
	color: #333;
	font-size: 22rpx;
	text-align: center;
	white-space: nowrap;
	overflow: hidden;
	text-overflow: ellipsis;
	border-radius: 0 0 12rpx 12rpx;
}
.material-check {
	position: absolute;
	top: 8rpx;
	right: 8rpx;
	width: 36rpx;
	height: 36rpx;
	border-radius: 50%;
	background: #42c36b;
	display: flex;
	align-items: center;
	justify-content: center;
}
.material-loading {
	display: flex;
	align-items: center;
	justify-content: center;
	padding: 20rpx 0;
}
.loading-text {
	font-size: 26rpx;
	color: #999;
}
.material-empty {
	display: flex;
	align-items: center;
	justify-content: center;
	height: 400rpx;
}
.material-empty-text { font-size: 28rpx; color: #999; }
.material-footer {
	padding: 16rpx 24rpx 0;
	border-top: 1rpx solid #f0f0f0;
	background: #fff;
}
.material-confirm {
	height: 86rpx;
	border-radius: 43rpx;
	background: linear-gradient(135deg, #44c56d, #31ad55);
	color: #fff;
	font-size: 32rpx;
	font-weight: 600;
	display: flex;
	align-items: center;
	justify-content: center;
}
.safe-area { height: env(safe-area-inset-bottom); }
</style>
