<template>
	<view class="page-container">
		<view v-if="loading" class="loading-container">
			<u-loading mode="circle" size="48"></u-loading>
			<view class="loading-text">加载中...</view>
		</view>
		<view v-else class="page-body" style="padding: 0 30rpx">
			<u-form :model="form" ref="form" label-width="180rpx">
				<u-form-item label="分类名称">
					<u-input v-model="form.categoryName" />
				</u-form-item>
				<view class="category-image-row">
					<view class="category-image-label">
						<text class="category-image-label__text">分类图片</text>
						<view class="add-product-row">
							<view class="add-product-btn" @click="handleAddProduct">
								<u-icon name="plus" color="#3576f5" size="24"></u-icon>
								<text class="add-product-btn__text">添加商品</text>
							</view>
						</view>
					</view>
					<view class="category-image-field">
						<!-- <u-upload :file-list="form.fileList"></u-upload> -->
						<custom-uploader :max-selectable="1" @success="handleSuccess" upload-path="images/avatar"
							:source-type="3" :existing-images="categoryIconList" />
					</view>
				</view>
			</u-form>
			<view class="product-section">
				<view class="product-section__head">
					<u-search v-model="productSearchKeyword" class="product-section__search" placeholder="搜索当前分类商品"
						:show-action="true" action-text="搜索" @input="onProductSearchTyping" @search="onProductSearchInput"
						@custom="onProductSearchInput" @clear="onProductSearchClear"></u-search>
<!--					<view class="video-preview-switch" v-if="hasAnyFilteredVideo">-->
<!--						<text class="video-preview-switch__text">视频预览</text>-->
<!--						<u-switch v-model="videoPreviewEnabled" size="28" active-color="#3576f5"></u-switch>-->
<!--					</view>-->
				</view>
				<view v-if="productSearchLoading" class="product-list-loading">
					<u-loading mode="circle" size="48"></u-loading>
					<text class="product-list-loading__text">等待中...</text>
				</view>
				<scroll-view v-else scroll-y class="product-list" @scrolltolower="loadMoreCategoryProducts">
					<view class="product-item" v-for="(item, index) in filteredProducts" :key="item.id">
						<view class="product-item__head">
							<view class="product-item__title ellipsis">{{ getProductTitle(item) }}</view>
							<view class="product-item__del" @tap="removeProduct(item)">删除</view>
						</view>
						<view class="product-item__images">
							<scroll-view v-if="getProductMediaCards(item).length" scroll-x class="product-item__images-scroll"
								:show-scrollbar="false" enable-flex>
								<view class="product-item__images-track">
									<view v-for="(media, mediaIndex) in getProductMediaCards(item)"
										:key="`${item.id || 'product'}-${mediaIndex}`" class="product-item__cell">
										<image v-if="media.fileType !== 'video'" class="product-item__image" :src="media.fileUrl"
											mode="aspectFill" lazy-load></image>
										<view v-else class="thumb-video">
											<image class="product-item__image" :src="media.coverUrl" mode="aspectFill" lazy-load
												:fade-show="false"></image>
											<view class="play-btn"></view>
										</view>
									</view>
								</view>
							</scroll-view>
							<view v-else class="product-item__cell">
								<image class="product-item__image" :src="defaultProductThumb" mode="aspectFill" lazy-load></image>
							</view>
						</view>
					</view>
					<view v-if="filteredProducts.length === 0" class="empty-container product-empty">
						<view class="empty-content">
							<u-icon name="shopping-cart-fill" size="72" color="#d6d6d6"></u-icon>
							<view class="empty-text">{{ productSearchKeyword ? '无数据' : '没有更多商品了' }}</view>
						</view>
					</view>
					<view v-if="productLoadingMore" class="loading-more">
						<u-loading mode="circle" size="32"></u-loading>
						<text class="loading-more__text">加载中...</text>
					</view>
					<view v-if="!productLoadingMore && productFinished && filteredProducts.length > 0" class="no-more">
						<text class="no-more__text">没有更多了</text>
					</view>
				</scroll-view>
			</view>
		</view>
		<view class="page-footer">
			<u-button type="primary" shape="circle" @click="submit(null)">提交</u-button>
			<view class="safe-area-inset-bottom"></view>
		</view>

		<SelectProductDialog ref="selectProductDialog"></SelectProductDialog>
	</view>
</template>

<script>
	import SelectProductDialog from "./components/SelectProductDialog.vue";
	import CustomUploader from './components/CustomUploader/CustomUploader.vue';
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
		components: {
			SelectProductDialog,
			CustomUploader
		},
		data() {
			return {
				uploadsrc: uploadUrl,
				userId: uni.getStorageSync('id'),
				id: null,
				loading: false,
				productSearchKeyword: '',
				lastProductSearchKeyword: '',
				productSearchTimer: null,
				productPage: 1,
				productPageSize: 30,
				productTotal: 0,
				productFinished: true,
				productLoadingMore: false,
				productSearchLoading: false,
				selectedProductIds: [],
				removedProductIds: [],
				localAddedProducts: [],
				productQueryCache: {},
				productQueryRequestSeq: 0,
				form: {
					categoryName: "",
					fileList: [],
					products: [],
					categoryIcon: "",
				},
				categoryIconList: [],
				products: [],
			};
		},
		computed: {
			filteredProducts() {
				const list = Array.isArray(this.form.products) ? this.form.products : [];
				return list;
			},
			defaultProductThumb() {
				return 'https://qaw.wwyxc.xyz/api/files/images/public/Noimg.png';
			}
		},
		onLoad(query) {

			if (query.id) {
				uni.setNavigationBarTitle({
					title: "修改二级分类"
				});
				this.id = query.id;
				this.queryIdInfo();
				// this.getCategoryShop();
			} else {
				uni.setNavigationBarTitle({
					title: "新增二级分类"
				});
			}
		},
		methods: {
			emitCategorySaved(result = {}, fallbackForm = {}) {
				const eventChannel = this.getOpenerEventChannel && this.getOpenerEventChannel();
				if (!eventChannel || !eventChannel.emit) return;
				const resultData = result && result.data && typeof result.data === 'object' ? result.data : {};
				const icon = this.categoryIconList[0] || fallbackForm.categoryIcon || resultData.categoryIcon || '';
				eventChannel.emit('categorySaved', {
					item: {
						...resultData,
						id: resultData.id || this.id,
						categoryName: fallbackForm.categoryName || resultData.categoryName || '',
						categoryIcon: icon,
						sortOrder: fallbackForm.sortOrder !== undefined ? fallbackForm.sortOrder : resultData.sortOrder
					}
				});
			},
			parseSpecList(specList) {
				return parseSpec(specList)
			},
			normalizeImageUrl(url) {
				if (!url) return '';
				return normalizeMediaUrl(url, this.uploadsrc).replace(/^http:\/\//i, 'https://');
			},
			getProductTitle(item) {
				if (!item) return '';
				const t = item.name || item.title || item.description || item.productName || item.product_name;
				return t ? String(t).trim() : '';
			},
			getProductSearchText(item) {
				if (!item) return '';
				return [
					item.name,
					item.title,
					item.description,
					item.productName,
					item.productCode,
					item.barcode
				].filter(Boolean).join(' ').toLowerCase();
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
			handleSuccess(files) {
				const filePathsArray = files.map(item => item.filePath);
				const jsonStringifiedData = filePathsArray
				console.log('&#128230; 提取后的 filePaths 数组:', filePathsArray);
				console.log('&#128292; 转换后的 JSON 字符串:', jsonStringifiedData);
				this.categoryIconList = filePathsArray;

			},
			//回显该分类下面的商品列表
			// 后端已无 GET /product/category/{id}（源码中被注释掉）；等价路由为 GET /product/category/detail/{id}，
			// 返回 Result<ProductCategory>，商品列表在 data.products（同时含 productIds/productCount）
			async getCategoryShop() {
				const result = await this.$get(
					`/product/category/detail/${this.id}`, {}, {
						showLoading: false,
					}
				);
				this.form.products = (result.data && result.data.products) || [];
				console.log('products', result.data);
			},
			// 二级分类详情接口
			async queryIdInfo() {
				this.loading = true;
				try {
					const result = await this.$get(
						`/product/category/detail/${this.id}`, {}, {
							showLoading: false,
						}
					);
					this.form = result.data || this.form;
					if (!Array.isArray(this.form.products)) {
						this.$set(this.form, 'products', []);
					}
					this.selectedProductIds = this.normalizeIdList(this.form.productIds || this.form.products.map((item) => item.id));
					this.localAddedProducts = [];
					this.removedProductIds = [];
					this.productTotal = Number(this.form.productCount || this.form.products.length || 0);
					this.productPage = 1;
					this.lastProductSearchKeyword = (this.productSearchKeyword || '').trim();
					this.productFinished = this.form.productCount !== undefined && this.form.productCount !== null
						? this.form.products.length >= this.productTotal
						: this.form.products.length < this.productPageSize;
					this.resetProductQueryCache();
					this.cacheProductQueryResult('', 1, {
						products: Array.isArray(this.form.products) ? this.form.products : [],
						page: 1,
						total: this.productTotal,
						finished: this.productFinished
					});
					if(result.data?.categoryIcon){
						this.categoryIconList = result.data?.categoryIcon?.split(',')
					}else{
						this.categoryIconList = []
					}
				} finally {
					this.loading = false;
				}
			},

			submit(item) {
				(async () => {
					uni.showLoading({
						title: '提交中...',
						mask: true
					});
					try {
						let form = {
							// imageList: this.product.imageList,
							categoryName: this.form.categoryName,
							products: Array.isArray(this.form.products) ? this.form.products : [],
							parentId: this.form.parentId,
							productIds: this.selectedProductIds.join(','),
							removedProductIds: this.removedProductIds.join(','),
							incrementalProductUpdate: true,
							sortOrder: this.form.sortOrder,
							categoryIcon: this.categoryIconList[0]?this.categoryIconList[0]:'',
							level: 2
						}
						console.log("form", this.form,this.categoryIconList);
						if (this.id) {
							// 修改
							const result = await this.$post(
								`/product/category/update/${this.id}`,
								form, {
									showLoading: false,
									resolveOnBusinessError: true,
									showError: false,
								}
							);
							console.log('resultresult', result)
							uni.hideLoading();
							if (result.success) {
								this.emitCategorySaved(result, form);
								uni.showToast({
									title: result.message || "修改成功",
									icon: "success",
								});
								setTimeout(() => {
									uni.navigateBack();
								}, 1000);
							} else {
								uni.showToast({
									title: result.message || "修改失败",
									icon: "none",
								});
							}
						} else {
							// 新增
							let addform = {
								categoryName: this.form.categoryName,
								products: Array.isArray(this.form.products) ? this.form.products : [],
								productIds: this.selectedProductIds.join(','),
								removedProductIds: this.removedProductIds.join(','),
								incrementalProductUpdate: true,
								parentId: 0,
								sortOrder: 1,
								categoryIcon: this.categoryIconList[0],
								level: 2
							}
							const result = await this.$post(
								"/product/category/add",
								addform, {
									showLoading: false,
									resolveOnBusinessError: true,
									showError: false,
								}
							);
							console.log('resultresult', result)
							uni.hideLoading();
							if (result.success) {
								this.emitCategorySaved(result, addform);
								uni.showToast({
									title: result.message || "添加成功",
									icon: "success",
								});
								setTimeout(() => {
									uni.navigateBack();
								}, 1000);
							} else {
								uni.showToast({
									title: result.message || "添加失败",
									icon: "none",
								});
							}
						}
					} catch (error) {
						uni.hideLoading();
						console.error("捕获到错误:", error);
						console.error("错误堆栈:", error.stack);
						console.error("错误信息:", error.message);
						uni.showToast({
							title: (error && (error.message || error.errMsg)) || "提交失败",
							icon: "none",
						});
					}
				})();
			},
			normalizeIdList(ids) {
				let source = [];
				if (Array.isArray(ids)) {
					source = ids;
				} else if (typeof ids === 'string') {
					source = ids.split(',');
				} else if (ids !== null && ids !== undefined) {
					source = [ids];
				}
				const seen = {};
				const result = [];
				source.forEach((id) => {
					const value = Number(id);
					if (!value || seen[value]) return;
					seen[value] = true;
					result.push(value);
				});
				return result;
			},
			buildProductQueryCacheKey(keyword, page) {
				return `${keyword || ''}__${Number(page || 1)}__${Number(this.productPageSize || 30)}`;
			},
			cacheProductQueryResult(keyword, page, payload = {}) {
				const cacheKey = this.buildProductQueryCacheKey(keyword, page);
				this.$set(this.productQueryCache, cacheKey, {
					products: Array.isArray(payload.products) ? payload.products.slice() : [],
					page: Number(payload.page || page || 1),
					total: Number(payload.total || 0),
					finished: !!payload.finished
				});
			},
			getProductQueryCache(keyword, page) {
				const cacheKey = this.buildProductQueryCacheKey(keyword, page);
				return this.productQueryCache[cacheKey] || null;
			},
			resetProductQueryCache() {
				this.productQueryCache = {};
			},
			applyProductQueryResult(payload = {}, reset, page) {
				const products = Array.isArray(payload.products) ? payload.products : [];
				this.mergeProductList(products, !reset);
				this.productPage = Number(payload.page || page || 1);
				this.productTotal = Number(payload.total || 0);
				this.productFinished = payload.finished !== undefined
					? !!payload.finished
					: products.length < this.productPageSize;
			},
			mergeProductList(list, append) {
				const removedMap = {};
				this.removedProductIds.forEach((id) => {
					removedMap[String(id)] = true;
				});
				const keyword = (this.productSearchKeyword || '').trim().toLowerCase();
				const incoming = (Array.isArray(list) ? list : []).filter((item) => item && item.id && !removedMap[String(item.id)]);
				this.selectedProductIds = this.normalizeIdList(this.selectedProductIds.concat(incoming.map((item) => item.id)));
				const selectedMap = {};
				this.selectedProductIds.forEach((id) => {
					selectedMap[id] = true;
				});
				const localAdded = this.localAddedProducts.filter((item) => {
					return item && selectedMap[item.id] && (!keyword || this.getProductSearchText(item).includes(keyword));
				});
				if (!append) {
					const exists = {};
					const merged = incoming.concat(localAdded.filter((item) => {
						if (exists[item.id]) return false;
						exists[item.id] = true;
						return !incoming.some((product) => product && product.id == item.id);
					}));
					this.$set(this.form, 'products', merged);
					return;
				}
				const exists = {};
				(this.form.products || []).forEach((item) => {
					if (item && item.id) exists[item.id] = true;
				});
				incoming.forEach((item) => {
					if (item && item.id && !exists[item.id]) {
						this.form.products.push(item);
						exists[item.id] = true;
					}
				});
			},
			async loadCategoryProducts(reset) {
				if (!this.id) return;
				if (!reset && this.productLoadingMore) return;
				if (!reset && this.productFinished) return;
				const keyword = (this.productSearchKeyword || '').trim();
				const nextPage = reset ? 1 : this.productPage + 1;
				const cachedResult = this.getProductQueryCache(keyword, nextPage);
				if (cachedResult) {
					if (reset) {
						this.productSearchLoading = false;
					}
					this.applyProductQueryResult(cachedResult, reset, nextPage);
					return;
				}
				const requestSeq = ++this.productQueryRequestSeq;
				if (reset) {
					this.productSearchLoading = true;
				}
				this.productLoadingMore = true;
				try {
					const result = await this.$get(
						`/product/category/detail/${this.id}/products`, {
							page: nextPage,
							size: this.productPageSize,
							keyword
						}, {
							showLoading: false,
						}
					);
					if (requestSeq !== this.productQueryRequestSeq) return;
					const data = result.data || {};
					const payload = {
						products: data.products || [],
						page: Number(data.page || nextPage),
						total: Number(data.total || 0),
						finished: !!data.finished
					};
					this.cacheProductQueryResult(keyword, nextPage, payload);
					this.applyProductQueryResult(payload, reset, nextPage);
				} finally {
					if (requestSeq === this.productQueryRequestSeq) {
						this.productLoadingMore = false;
						if (reset) {
							this.productSearchLoading = false;
						}
					}
				}
			},
			loadMoreCategoryProducts() {
				this.loadCategoryProducts(false);
			},
			getSearchKeyword(value) {
				if (typeof value === 'string') return value.trim();
				if (value && typeof value === 'object' && value.value !== undefined) {
					return String(value.value).trim();
				}
				return (this.productSearchKeyword || '').trim();
			},
			onProductSearchInput(value) {
				const keyword = this.getSearchKeyword(value);
				this.productSearchKeyword = keyword;
				if (keyword === this.lastProductSearchKeyword) return;
				this.lastProductSearchKeyword = keyword;
				this.loadCategoryProducts(true);
			},
			onProductSearchTyping(value) {
				const keyword = this.getSearchKeyword(value);
				this.productSearchKeyword = keyword;
				if (keyword !== '') return;
				if (this.lastProductSearchKeyword === '') return;
				this.onProductSearchClear();
			},
			onProductSearchClear() {
				if (this.productSearchTimer) clearTimeout(this.productSearchTimer);
				this.productSearchKeyword = '';
				if (this.lastProductSearchKeyword === '') return;
				this.lastProductSearchKeyword = '';
				this.loadCategoryProducts(true);
			},
			removeProduct(item) {
				if (!item) return;
				const itemId = item.id;
				const list = Array.isArray(this.form.products) ? this.form.products : [];
				const newList = list.filter((product) => {
					if (!product) return true;
					if (itemId !== undefined && product.id !== undefined) {
						return String(product.id) !== String(itemId);
					}
					return product !== item;
				});
				// 使用 $set 强制触发 Vue 2 响应式更新（小程序端必须）
				this.$set(this.form, 'products', newList);
				if (itemId !== undefined) {
					this.selectedProductIds = this.selectedProductIds.filter((id) => String(id) !== String(itemId));
					if (!this.removedProductIds.map((id) => String(id)).includes(String(itemId))) {
						this.removedProductIds.push(itemId);
					}
					this.localAddedProducts = this.localAddedProducts.filter((product) => !(product && String(product.id) === String(itemId)));
				}
				this.productTotal = Math.max(0, this.productTotal - 1);
			},
			async handleAddProduct() {
				if (!Array.isArray(this.form.products)) {
					this.$set(this.form, 'products', []);
				}
				const disabledIds = this.selectedProductIds;
				const resList = await this.$refs.selectProductDialog.open(disabledIds, this.userId);
				if (Array.isArray(resList) && resList.length) {
					const newIds = resList.map((item) => item.id).filter(Boolean);
					this.selectedProductIds = this.normalizeIdList(this.selectedProductIds.concat(newIds));
					this.removedProductIds = this.removedProductIds.filter((id) => !newIds.map((newId) => String(newId)).includes(String(id)));
					this.localAddedProducts = this.localAddedProducts.concat(resList);
					this.mergeProductList(resList, true);
					this.productTotal += newIds.length;
				}
			},
		},
	};
</script>

<style scoped lang="scss">
	@import "@/style/empty.scss";

	.page-container {
		height: 100vh;
		display: flex;
		flex-direction: column;

		.page-header {
			padding: 0 30rpx;
		}

		.page-body {
			flex: 1;
			overflow: hidden;
			display: flex;
			flex-direction: column;
		}

		.page-footer {
			padding: 20rpx 30rpx;
			border-top: 1px solid #eee;

			.safe-area-inset-bottom {
				height: env(safe-area-inset-bottom);
			}
		}
	}

	.loading-container {
		flex: 1;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
	}

	.loading-text {
		margin-top: 20rpx;
		font-size: 26rpx;
		color: #999;
	}

	.category-image-field {
		flex: 1;
		min-width: 0;
		display: flex;
		flex-direction: column;
		align-items: flex-start;
	}

	.category-image-row {
		display: flex;
		align-items: center;
		min-height: 190rpx;
		padding: 18rpx 0;
		border-bottom: 1px solid #eee;
		box-sizing: border-box;
	}

	.category-image-label {
		width: 180rpx;
		flex-shrink: 0;
		display: flex;
		flex-direction: column;
		align-items: flex-start;
		justify-content: center;
	}

	.category-image-label__text {
		font-size: 28rpx;
		color: var(--app-text);
		line-height: 1.4;
	}

	.add-product-row {
		display: flex;
		justify-content: flex-start;
		padding: 18rpx 0 0 0;
	}

	.add-product-btn {
		display: inline-flex;
		align-items: center;
		justify-content: center;
		gap: 4rpx;
		height: 52rpx;
		padding: 0 14rpx;
		border: 2rpx solid var(--app-accent);
		border-radius: 26rpx;
		background: var(--app-surface);
		box-sizing: border-box;
		white-space: nowrap;

		.add-product-btn__text {
			font-size: 22rpx;
			color: var(--app-accent);
			line-height: 1;
			white-space: nowrap;
		}
	}

	.product-section {
		flex: 1;
		min-height: 0;
		display: flex;
		flex-direction: column;
		padding: 12rpx 0 20rpx 0;

		.product-section__head {
			display: flex;
			align-items: center;
			gap: 16rpx;
			margin-bottom: 16rpx;
		}

		.product-section__search {
			flex: 1;
			min-width: 0;
		}

		.video-preview-switch {
			flex-shrink: 0;
			display: flex;
			align-items: center;
			gap: 8rpx;
		}

		.video-preview-switch__text {
			font-size: 22rpx;
			color: var(--app-text-muted);
		}

		.product-list-loading {
			display: flex;
			flex: 1;
			min-height: 0;
			flex-direction: column;
			align-items: center;
			justify-content: center;
			padding: 80rpx 0 120rpx;
		}

		.product-list-loading__text {
			margin-top: 18rpx;
			font-size: 26rpx;
			color: var(--app-text-muted);
		}
	}

	.product-list {
		flex: 1;
		min-height: 0;

		.product-item {
			padding: 24rpx 0;

			&:not(:first-child) {
				border-top: 1rpx solid var(--app-border);
			}

			.product-item__head {
				display: flex;
				align-items: flex-start;
				gap: 16rpx;
			}

			.product-item__title {
				flex: 1;
				min-width: 0;
				font-size: 28rpx;
				color: var(--app-text);
				line-height: 1.4;
			}

			.product-item__del {
				flex-shrink: 0;
				font-size: 24rpx;
				color: #e33c2f;
				padding: 10rpx 16rpx;
				min-width: 80rpx;
				min-height: 60rpx;
				display: flex;
				align-items: center;
				justify-content: center;
				position: relative;
				z-index: 2;
			}

			.product-item__images {
				margin-top: 16rpx;
			}

			.product-item__images-scroll {
				width: 100%;
				white-space: nowrap;
			}

			.product-item__images-track {
				display: inline-flex;
				align-items: center;
				gap: 12rpx;
			}

			.product-item__cell {
					position: relative;
					flex: 0 0 auto;
					width: 130rpx;
					height: 130rpx;
					border-radius: 12rpx;
					overflow: hidden;
					background-color: var(--app-bg-end);
			}

			.product-item__image {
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

		.product-empty {
			padding-top: 160rpx;
		}

		.loading-more, .no-more {
			display: flex;
			align-items: center;
			justify-content: center;
			padding: 30rpx 0;
		}

		.loading-more__text, .no-more__text {
			margin-left: 10rpx;
			font-size: 26rpx;
			color: var(--app-text-muted);
		}
	}
</style>
