<template>
	<view class="container feedback-management" :class="[{ 'is-batch-edit': true }]">
		<view style="
        padding: 0 30rpx;
        display: flex;
        align-items: center;
        gap: 20rpx;
        margin-top: 20rpx;
      ">
			<view style="
          height: 60rpx;
          display: flex;
          align-items: center;
          gap: 20rpx;
          background-color: #f3f3f3;
          border-radius: 100vh;
          padding: 0 20rpx;
          font-size: 24rpx;
          flex: 1;
          color: #666;
        ">
				<u-icon name="search" size="30"></u-icon>
				<input style="flex: 1; overflow: hidden" v-model="searchText" @blur="handleSearchBtnClick" />
				<u-icon name="close" v-if="searchText" size="24" @click="searchText = ''"></u-icon>
			</view>
			<!-- 2026-10 新增：筛选入口，放在「搜索框」和「搜索」按钮之间。
			     外观与店铺页 user.vue 一致（上图标 + 下文字，已选条件时高亮），
			     交互复用其全局筛选弹窗：确定后回填 searchForm 并 reload 列表。 -->
			<view class="search-filter-entry" :class="{ 'search-filter-entry--active': hasActiveFilter }"
				@click="handleSearch">
				<image class="search-filter-entry__icon" :src="filterIconSrc" mode="aspectFit"></image>
				<text class="search-filter-entry__label">筛选</text>
			</view>
			<view @click="handleSearchBtnClick">搜索</view>
		</view>
		<view class="tab-bar-row">
			<view class="tab-bar">
				<text :class="{ active: tabIndex == 0 }" @click="handleTabChange(0)">综合</text>
				<text :class="{ active: tabIndex == 1 }" @click="handleTabChange(1)">上新</text>
				<text :class="{ active: tabIndex == 2 }" @click="handleTabChange(2)">价格
				</text>
			</view>
			<image style="width: 30rpx; height: 30rpx" src="https://qaw.wwyxc.xyz/api/files/images/public/filter.png"
				@click="handleSearch"></image>
		</view>
		<view class="group-list" style="padding-top: 20rpx; padding-bottom: 20rpx">
			<local-z-paging ref="paging" v-model="productList" @query="queryList" @listChange="handleListChange" :fixed="false" :auto="false">
				<template v-if="productList.length">
					<!-- 多图网格：商品封面多列展示，点击卡片勾选/取消 -->
					<view class="product-grid">
						<view v-for="group in productList" :key="group.id" class="product-cell"
							:class="{ checked: isGroupChecked(group) }" @click="toggleGroupChecked(group)">
							<view class="cell-cover">
								<image v-if="getCellCover(group)" :src="getCellCover(group)" mode="aspectFill"
									lazy-load />
								<view v-else class="cell-cover-empty">
									<view class="empty-photo-icon"></view>
								</view>
								<view v-if="getCellMediaCount(group) > 1" class="cell-media-count">
									{{ getCellMediaCount(group) }}图
								</view>
								<view class="cell-check" :class="{ on: isGroupChecked(group) }">
									<text v-if="isGroupChecked(group)" class="check-mark">✓</text>
								</view>
							</view>
							<view class="cell-info">
								<view class="cell-name">{{ group.name || group.description }}</view>
								<view class="cell-meta">
									<view class="cell-price" v-if="formatPrice(group.price)">
										<text class="cell-price-symbol">￥</text>
										<text class="cell-price-value">{{ formatPrice(group.price) }}</text>
									</view>
									<text class="cell-time">{{ formatTime(group.updateTime) }}</text>
								</view>
							</view>
						</view>
					</view>
				</template>
				<template v-else-if="isLoading">
					<view class="loading-container">
						<u-loading size="40"></u-loading>
						<view class="loading-text">加载中...</view>
					</view>
				</template>
				<template v-else-if="isLoading == false">
					<view class="empty-container">
						<view class="empty-content">
							<view class="empty-icon">

							</view>
							<view class="empty-text">
								暂无数据
							</view>
						</view>
					</view>
				</template>
			</local-z-paging>
		</view>
		<view class="page-footer">
			<view class="footer-toolbar">
				<view class="footer-left">
					<view class="batch-circle-btn" :class="{ active: selectedCount > 0 }" @click="handleBatchToggle">
						<view class="circle-inner">
<!-- 							<u-icon name="checkbox-mark" color="#267aff" size="14"></u-icon> -->
						</view>
					</view>
					<view class="select-trigger" @click.stop="showDropdown = true">
						<text>{{ selectedCount }}/{{ displayLimit }}</text>
						<u-icon name="arrow-down"></u-icon>
					</view>
				</view>
				<view class="right" style="display: flex; align-items: center; gap: 20rpx">
					<u-button plain style="flex: 1" :disabled="!selectedCount" @click.stop="onShare">一键分享</u-button>
					<u-button style="flex: 1" type="primary" :disabled="!selectedCount" @click="handleBatchEdit">批量编辑</u-button>
				</view>
			</view>
		</view>
		<u-action-sheet :list="dropdownOptions" v-model="showDropdown" @click="handleDropdownChange" :cancel-btn="false"></u-action-sheet>
		<SearchProductDialog ref="searchProductDialog"></SearchProductDialog>
	</view>
</template>

<script>
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		formatRelativeDayPrecise,
		parseSpec
	} from '@/utils/validate.js';
	import { normalizeImageUrl } from '@/utils/imageUrl.js';
	import { getCurrentUserId } from '@/utils/contact.js';
	import LocalZPaging from "@/uni_modules/z-paging/components/z-paging/z-paging.vue";
	// 2026-10 全局化：筛选弹窗改用全局组件（与店铺页 user.vue 同一份实现），
	// 不再引用本分包下的旧副本，避免两套弹窗 UI/交互漂移。
	import SearchProductDialog from "@/components/SearchProductDialog/SearchProductDialog.vue";
	// 需求 50.1-9：单次批量操作商品上限（与后端 ProductBatchManageServiceImpl.MAX_BATCH_IDS 保持一致）
	const MAX_BATCH_IDS = 500;
	export default {
		data() {
			return {
				isLoading: true, // 全局 loading
				uploadsrc: uploadUrl,
				tabIndex: 0,
				searchText: "",
				productIds: [],
				productList: [],
				userId: null,
				sortType: 'comprehensive',
				priceAscending: false,
				keyword: '',
				searchForm: {
					startTime: "",
					endTime: "",
				},
				currentLimit: 100,
				selectedCount: 0,
				selectedProductIds: new Set(),
				pendingDeletedProductIds: [],
				allProductIds: [],
				isLoadingAllIds: false,
				isAtLimit: false,
				showDropdown: false,
				dropdownOptions: [
					{ text: '100', value: 100 },
					{ text: '200', value: 200 },
					{ text: '500', value: 500 },
					{ text: '全部', value: -1 }
				],
				_mediaCacheMap: {}
			};
		},
		computed: {
			/**
			 * 筛选入口是否处于“已选条件”状态：日期/来源/标签任意一项有值即高亮，
			 * 与店铺页 user.vue 的 filter-icon--active 同义。
			 */
			hasActiveFilter() {
				const form = this.searchForm || {};
				const hasList = (value) => Array.isArray(value) && value.length > 0;
				return !!(
					(form.startTime && String(form.startTime).trim()) ||
					(form.endTime && String(form.endTime).trim()) ||
					hasList(form.sourceList) ||
					hasList(form.categoryList)
				);
			},
			/** 筛选入口图标：未筛选用灰色图标，已筛选用高亮图标（与店铺页同一套静态图） */
			filterIconSrc() {
				return this.hasActiveFilter ? '/static/icons/filter-active.png' : '/static/icons/filter-gray.png';
			},
			displayLimit() {
				return (this.currentLimit === -1 || this.currentLimit > this.productList.length) ? this.currentLimit : this.productList.length;
			},
			// 需求 50.1-9：勾选上限 = 用户选择的“选择数量”，但绝不高于后端单次批量上限
			selectionLimit() {
				if (!this.currentLimit || this.currentLimit <= 0) return MAX_BATCH_IDS;
				return Math.min(this.currentLimit, MAX_BATCH_IDS);
			}
		},
		watch: {
			userId(newVal, oldVal) {
				if (newVal !== oldVal) {
					this.allProductIds = [];
					this._mediaCacheMap = {};
					this.clearSelection();
				}
			},
		},
		components: {
			LocalZPaging,
			SearchProductDialog
		},
		methods: {
			normalizeProductId(productId) {
				return productId === undefined || productId === null || !String(productId)
					? ''
					: String(productId);
			},
			mergePendingDeletedProductIds(productIds) {
				const ids = (Array.isArray(productIds) ? productIds : [productIds])
					.map(id => this.normalizeProductId(id))
					.filter(Boolean);
				this.pendingDeletedProductIds = [...new Set(this.pendingDeletedProductIds.concat(ids))];
				return new Set(this.pendingDeletedProductIds);
			},
			loadPendingDeletedProductIds() {
				try {
					const payload = uni.getStorageSync('__shop_product_change__');
					if (!payload || payload.type !== 'delete') {
						return new Set(this.pendingDeletedProductIds);
					}
					if (payload.userId && this.userId && String(payload.userId) !== String(this.userId)) {
						return new Set(this.pendingDeletedProductIds);
					}
					const productIds = Array.isArray(payload.productIds)
						? payload.productIds
						: [payload.productId];
					return this.mergePendingDeletedProductIds(productIds);
				} catch (error) {
					console.warn('[批量管理] 读取本地删除状态失败:', error);
					return new Set(this.pendingDeletedProductIds);
				}
			},
			applyPendingProductDeletion(productIds) {
				const deletedIdSet = productIds
					? this.mergePendingDeletedProductIds(productIds)
					: this.loadPendingDeletedProductIds();
				if (!deletedIdSet.size) return false;

				const isDeleted = id => deletedIdSet.has(this.normalizeProductId(id));
				const nextProductList = this.productList.filter(item => !isDeleted(item && item.id));
				const changed = nextProductList.length !== this.productList.length;
				this.allProductIds = this.allProductIds.filter(id => !isDeleted(id));
				this.selectedProductIds = new Set(
					[...this.selectedProductIds].filter(id => !isDeleted(id))
				);
				this.selectedCount = this.selectedProductIds.size;

				if (changed) {
					const paging = this.$refs && this.$refs.paging;
					if (paging && typeof paging.resetTotalData === 'function') {
						paging.resetTotalData(nextProductList);
					} else {
						this.productList = nextProductList;
					}
				}
				return changed;
			},
			handleProductListRefresh(payload) {
				if (!payload || payload.type !== 'delete') return;
				if (payload.userId && this.userId && String(payload.userId) !== String(this.userId)) return;
				const productIds = Array.isArray(payload.productIds)
					? payload.productIds
					: [payload.productId];
				this.applyPendingProductDeletion(productIds);
			},
			parseSpecList(specList) {
				return parseSpec(specList);
			},
			/** 与 ProductList 一致：兼容字符串或对象 { filePath / url }，生成可显示的图片地址 */
			getImageUrl(img) {
				if (!img) return '';
				const path = typeof img === 'string' ? img : (img.filePath || img.url || '');
				return path ? normalizeImageUrl(path, this.uploadsrc) : '';
			},
			getListThumbUrl(img) {
				const url = this.getImageUrl(img);
				if (!url) return '';
				if (url.includes('.myqcloud.com/') || url.includes('.cos.')) {
					return url.split('?')[0] + '?imageMogr2/thumbnail/400x/format/webp/quality/80';
				}
				return url;
			},
			formatTime(updateTime) {
				return formatRelativeDayPrecise(updateTime);
			},
			formatPrice(price) {
				if (price === null || price === undefined || price === '') return null;
				const num = typeof price === 'number' ? price : parseFloat(price);
				if (isNaN(num)) return null;
				if (num === 0) return null;
				return num.toFixed(2);
			},
			handleTabChange(index) {
				this.tabIndex = index;

				// 设置排序类型
				switch (index) {
					case 0:
						this.sortType = 'comprehensive';
						break;
					case 1:
						this.sortType = 'new';
						break;
					case 2:
						this.sortType = 'price';
						break;
				}

				// 重新加载数据
				this.$refs.paging.reload();
			},
			handleSearchBtnClick() {
				// 重新加载数据
				this.$refs.paging.reload();
			},
			getCategoryFilterValue() {
				const list = this.searchForm && Array.isArray(this.searchForm.categoryList) ? this.searchForm.categoryList : [];
				if (list.length > 0 && list[0] && list[0].id != null)
					return list.map(item => item.id).filter(id => !!id).sort().join(',');
				return "";
			},
			getSourceFilterValue() {
				const list = this.searchForm && Array.isArray(this.searchForm.sourceList) ? this.searchForm.sourceList : [];
				if (list.length > 0 && list[0] && (list[0].id != null || list[0].userId != null))
					return list
						.map(item => (item && (item.id != null ? item.id : item.userId)))
						.filter(id => id !== null && id !== undefined && id !== '')
						.sort()
						.join(',');
				return "";
			},
			createQueryParam() {
				const params = {
					sortType: this.sortType,
					status: 'published',
					keyword: this.searchText
				}
				
				const categoryList = this.getCategoryFilterValue();
				const sourceList = this.getSourceFilterValue();
			if (categoryList) params.categoryList = categoryList;
			if (sourceList) params.sourceList = sourceList;
			const sourceUserId = this.searchForm && Array.isArray(this.searchForm.sourceUserId) && this.searchForm.sourceUserId.length > 0 ? this.searchForm.sourceUserId : '';
			if (sourceUserId) params.sourceUserId = sourceUserId;
			if (this.searchForm && this.searchForm.startTime) params.startTime = this.searchForm.startTime;
				if (this.searchForm && this.searchForm.endTime) params.endTime = this.searchForm.endTime;
				
				
				if (this.tabIndex === 1) {
					params.sortBy = 'createTime'
					params.sortOrder = 'desc'
				} else if (this.tabIndex === 2) {
					params.sortBy = 'price'
					params.sortOrder = 'asc'
				}
				return params
			},
			async queryList(pageNo, pageSize) {
				
				try {
					const params = this.createQueryParam()
					const pendingDeletedIdSet = this.loadPendingDeletedProductIds()

					// 第一页请求时显示加载状态
					if (pageNo === 1) {
						this.isLoading = true
					}
					
					const resultList = []
					
					// 循环请求 每次最多 500 条
					if (pageSize > 500 ) {
						params.size = 500
					} else {
						params.size = pageSize
					}
					
					let currentPageNo = pageNo
					while ((currentPageNo - pageNo) * 500 < pageSize) {
						params.page = currentPageNo++

						if (pageSize > 100) {
							uni.showLoading({ title: `加载中... ${Math.trunc(100 * params.size * (currentPageNo - 1 - pageNo) / pageSize)}% `, mask: false });
						}
						const res = await this.$get(`/product/userLite/${this.userId}`, params, { showLoading: false })
						if (res && res.data.products) {
							res.data.products.forEach(item => {
								if (pendingDeletedIdSet.has(this.normalizeProductId(item.id))) {
									return
								}
								if (this.selectedProductIds.has(item.id) || this.selectedProductIds.has(String(item.id))) {
									item.isChecked = true
								}
								resultList.push(item)
							})
						} else {
							break
						}
					}
					await this.$refs.paging.complete(resultList)
				} catch (error) {
					console.error('[batchProduct][queryList] 查询失败:', error)
					this.$refs.paging.complete(false)
					uni.showToast({
						title: error.message || '加载失败',
						icon: 'none'
					})
				} finally {
					uni.hideLoading()
					this.isLoading = false
				}
			},
			handleListChange (list) {
				const pendingDeletedIdSet = this.loadPendingDeletedProductIds()
				const validList = list.filter(item => !pendingDeletedIdSet.has(this.normalizeProductId(item && item.id)))

				// 超过已记录 id 列表时 同步 已记录id 列表
				if (validList.length > this.productIds.length) {
					this.productIds = validList.map(({id}) => id)
				}

			},
			handleUpdate(item) {
				uni.navigateTo({
					url: "/subpages/shop/addProduct/addProduct",
				});
			},
			handleDelete(item) {
				uni.showToast({
					title: "【删除】" + item.title,
					icon: "none",
				});
			},
			handleSticky(item) {
				uni.showToast({
					title: "【置顶】" + item.title,
					icon: "none",
				});
			},
			handleDownload(item) {
				uni.showToast({
					title: "【下载】" + item.title,
					icon: "none",
				});
			},
			onCart(item) {
				uni.showToast({
					title: "加入购物车: " + item.title,
					icon: "none",
				});
			},
			onSave(item) {
				uni.showModal({
					title: "提示",
					content: "确定要一键分享吗？",
					success: (res) => {
						if (res.confirm) {
							uni.showToast({
								title: "分享成功",
							});
						}
					},
				});
			},
			onBuy(item) {
				uni.showToast({
					title: "购买: " + item.title,
					icon: "none",
				});
			},
			handleCheckChange(group, e) {
				// 需求 50.1-9：勾选达到上限时明确提示并阻止继续勾选
				// （选中路径 toggleGroupChecked -> handleCheckChange，此前上限拦截被注释掉，等于可无限勾选）
				if (e.value && this.selectedCount >= this.selectionLimit) {
					uni.showToast({
						title: `最多可选 ${this.selectionLimit} 个，请先取消部分勾选`,
						icon: 'none'
					});
					return;
				}

				this.productList.some(item => {
					if (item.id === group.id) {
						
						// 选中
						if (e.value) {
							
							this.selectedProductIds.add(group.id)
							this.selectedCount = this.selectedProductIds.size
							item.isChecked = true
							
						// 反选
						} else {
							
							this.selectedProductIds.delete(group.id)
							this.selectedCount = this.selectedProductIds.size
							item.isChecked = false
						}
						this.updateAtLimitStatus()
						return true
					}
				});
			},
			addProductSelection(productId) {
				// 需求 50.1-9：恢复此前被注释掉的上限拦截（含明确提示）
				if (this.selectedCount >= this.selectionLimit) {
					uni.showToast({
						title: `最多可选 ${this.selectionLimit} 个，请先取消部分勾选`,
						icon: 'none'
					});
					return;
				}
				const strId = String(productId);
				const newSet = new Set(this.selectedProductIds);
				newSet.add(strId);
				this.selectedProductIds = newSet;
				this.selectedCount = newSet.size;
				
				this.productList.some(item => {
					if (item.id === productId) {
						item.isChecked = true
					}
					// this.$set(item, 'isChecked', this.selectedProductIds.has(String(item.id)));
				});

				this.updateAtLimitStatus();
			},
			removeProductSelection(productId) {
				const strId = String(productId);
				const newSet = new Set(this.selectedProductIds);
				newSet.delete(strId);
				this.selectedProductIds = newSet;
				this.selectedCount = this.selectedProductIds.size;
				this.updateAtLimitStatus();
				this.updateGroupedProductsChecked();
			},
			// ============ 多图网格卡片辅助 ============
			mediaListOf(group) {
				const key = group && group.id !== undefined && group.id !== null ? String(group.id) : '';
				if (key && this._mediaCacheMap && this._mediaCacheMap[key]) {
					return this._mediaCacheMap[key];
				}
				const media = this.praseImageListToObjList((group && (group.imageList || group.images)) || '');
				if (key) {
					if (!this._mediaCacheMap) this._mediaCacheMap = {};
					this._mediaCacheMap[key] = media;
				}
				return media;
			},
			getCellCover(group) {
				const media = this.mediaListOf(group);
				for (let i = 0; i < media.length; i++) {
					const m = media[i] || {};
					if (m.fileType !== 'video' && m.fileUrl) return m.fileUrl;
				}
				for (let i = 0; i < media.length; i++) {
					const m = media[i] || {};
					if (m.fileType === 'video' && m.coverUrl) return m.coverUrl;
				}
				return '';
			},
			getCellMediaCount(group) {
				return this.mediaListOf(group).length;
			},
			isGroupChecked(group) {
				const id = group && group.id !== undefined && group.id !== null ? String(group.id) : '';
				return !!id && this.selectedProductIds.has(id);
			},
			toggleGroupChecked(group) {
				const checked = this.isGroupChecked(group);
				this.handleCheckChange(group, { value: !checked });
			},
			handleBatchToggle() {
				if (this.selectedCount === 0) {
					this.selectAllProducts()
					
				} else {
					this.clearSelection();
				}
			},
			clearSelection() {
				this.selectedProductIds = new Set();
				this.selectedCount = 0;
				this.isAtLimit = false;

				this.productList.forEach(item => {
					item.isChecked = false
				});
			},
			async handleDropdownChange(index) {
				if (index === null || index === undefined) return;
				const option = this.dropdownOptions[index];
				
				if (option == null || option.value == null) {
					return
				}
				
				// 当前是否全选
				const allSelected = this.productIds.length === this.selectedProductIds.size
				
				await this.reloadProductIds(option.value)
				
				// 当前商品列表大于限制数时 刷新当前列表
				if (this.productList.length > this.currentLimit) {
					
					// 计算页码
					const pageSize = this.$refs.paging.pageSize
					
					let pageNo = 1
					if (this.currentLimit > pageSize) {
						pageNo = Math.ceil(this.currentLimit / pageSize)
					}
					
					await this.$refs.paging.refreshToPage(pageNo)
				}
				
				// 全选
				if (allSelected) {
					this.selectAllProducts()
					
				// 非全选
				} else {
					this.updateGroupedProductsChecked()
				}
			},
			
			/**
			 * 提取后端批量ID/批量列表查询支持的筛选参数（与列表请求一致的 关键词/日期/分类/来源）。
			 */
			buildBatchFilterParams() {
				const full = this.createQueryParam() || {};
				const params = {};
				["keyword", "startTime", "endTime", "categoryList", "sourceList"].forEach((key) => {
					if (full[key]) params[key] = full[key];
				});
				return params;
			},
			async reloadProductIds (limit) {
				
				// 拉取id列表（携带与列表一致的 关键词/日期/分类/来源 筛选，保证“勾选范围==当前筛选范围”）
				const params = Object.assign({
					limitNum: limit,
				}, this.buildBatchFilterParams())
				const res = await this.$get(`/product/batch/productId/${this.userId}`, params, { showLoading: false })
				if (res && res.data) {
					const pendingDeletedIdSet = this.loadPendingDeletedProductIds()
					this.productIds = res.data.filter(id => !pendingDeletedIdSet.has(this.normalizeProductId(id)))
					this.currentLimit = this.productIds.length
					
				} else {
					throw Error("拉取商品id列表")
				}
			},
			
			selectAllProducts() {
				this.selectedProductIds = new Set(this.productIds)
				this.selectedCount =this.selectedProductIds.size
				this.productList.forEach(item => {
					item.isChecked = true
				});
				// 需求 50.1-9：全选后同步上限状态（全选仍按“当前筛选范围”执行，不在这里截断）
				this.updateAtLimitStatus();
			},
			// handleLimitChange(newLimit) {
			// 	this.showDropdown = false;
			// 	if (newLimit === -1) {
			// 		newLimit = this.allProductIds.length;
			// 	}
			// 	this.currentLimit = newLimit;
			// 	if (this.selectedCount > newLimit) {
			// 		this.smartTrim(newLimit);
			// 	}
			// 	this.updateAtLimitStatus();
			// },
			handleSelectByLimit(newLimit) {

				this.showDropdown = false;
				let listLimit
				if (newLimit && newLimit !== -1) {
					listLimit = newLimit
				}
				uni.showLoading({ title: '加载中...', mask: true });
				this.fetchAllProductIds(listLimit).then(() => {
					const uniqueIds = [...new Set(this.allProductIds)];
					this.allProductIds = uniqueIds;
					this.currentLimit = newLimit;
					const newSet = new Set(this.allProductIds);
					this.selectedProductIds = newSet;
					this.selectedCount = this.selectedProductIds.size;
					this.updateAtLimitStatus();
					this.updateGroupedProductsChecked();
					uni.hideLoading();
				}).catch(() => {
					uni.hideLoading();
					uni.showToast({ title: '加载失败', icon: 'none' });
				});
			},
			handleLimitChange(newLimit) {
				this.showDropdown = false;
				if (newLimit === -1) {
					newLimit = this.allProductIds.length;
				}
				this.currentLimit = newLimit;
				if (this.selectedCount > newLimit) {
					this.smartTrim(newLimit);
				}
				this.updateAtLimitStatus();
			},
			smartTrim(newLimit) {
				const idsToKeep = new Set(this.allProductIds.slice(0, newLimit));
				const newSelected = new Set();
				for (const id of this.selectedProductIds) {
					if (idsToKeep.has(id)) {
						newSelected.add(id);
					}
				}
				this.selectedProductIds = newSelected;
				this.selectedCount = this.selectedProductIds.size;
				this.updateGroupedProductsChecked();
			},
			updateAtLimitStatus() {
				this.isAtLimit = this.selectedCount >= this.currentLimit;
			},
			updateGroupedProductsChecked() {
				
				this.productList.forEach(item => {
					item.isChecked = this.selectedProductIds.has(String(item.id))
				});
				
				// // // 重置选中项 用于剔除失效项
				// // const selectedIdSet = new Set()
				// // this.productList.forEach(item => {
				// // 	if (item.isChecked === true) {
				// // 		selectedIdSet.add(String(item.id))
				// // 	}
				// // })
				// this.selectedProductIds = selectedIdSet
				// this.selectedCount = selectedIdSet.size
			},
			/**
			 * @param {Object} limit 限制记录数
			 */
			async fetchAllProductIds(limit) {
				this.isLoadingAllIds = true;
				this.allProductIds = [];
				try {
					const allIds = [];
					const seenIds = new Set();
					let page = 1;
					const pageSize = 20;
					let consecutiveEmptyPages = 0;
					const maxConsecutiveEmptyPages = 2;
					while (true) {
						const res = await this.$get(`/product/user/${this.userId}`, Object.assign({
							page: page,
							size: pageSize,
							status: 'published'
						}, this.buildBatchFilterParams()), { showLoading: false });
						if (res && res.data && res.data.products) {
							const products = res.data.products;
							if (products.length === 0) {
								consecutiveEmptyPages++;
								if (consecutiveEmptyPages >= maxConsecutiveEmptyPages) {
									break;
								}
							} else {
								consecutiveEmptyPages = 0;
								for (const p of products) {
									const strId = String(p.id);
									if (!seenIds.has(strId)) {
										seenIds.add(strId);
										allIds.push(strId);
										if (limit && allIds.length >= limit) {
											break;
										}
									}
								}
								if (products.length < pageSize || (limit && allIds.length >= limit)) {
									break;
								}
							}
						} else {
							break;
						}
						page++;
					}
					this.allProductIds = allIds;
					return allIds;
				} catch (error) {
					console.error('获取所有商品ID失败:', error);
					return [];
				} finally {
					this.isLoadingAllIds = false;
				}
			},
			onShare() {
				uni.showToast({ title: '分享功能', icon: 'none' });
			},
			handleBatchEdit() {
				// 需求 50.1-9：超限时在“出发前”就明确阻断（全选可能超过所选数量），不把问题留到操作页
				if (this.selectedCount > this.selectionLimit) {
					uni.showModal({
						title: '商品数量超出上限',
						content: `单次批量操作最多支持 ${this.selectionLimit} 个商品，当前已勾选 ${this.selectedCount} 个，请减少勾选后再试。`,
						showCancel: false,
						confirmText: '知道了'
					});
					return;
				}
				const ids = [...this.selectedProductIds].join(',');
				// 将已选商品的封面/名称信息写入缓存，供“批量管理操作页”顶部多图缩略展示
				try {
					const items = [];
					const seen = new Set();
					const selectedIdSet = this.selectedProductIds;
					(this.productList || []).forEach((item) => {
						if (items.length >= 60) return;
						const id = item && item.id !== undefined && item.id !== null ? String(item.id) : '';
						if (!id || !selectedIdSet.has(id) || seen.has(id)) return;
						seen.add(id);
						items.push({
							id: item.id,
							name: item.name || item.description || '',
							imageList: item.imageList || item.images || '',
							price: item.price
						});
					});
					uni.setStorageSync('__productBatchSelection__', {
						userId: this.userId || '',
						items,
						at: Date.now()
					});
				} catch (error) {
					console.warn('[批量管理] 保存已选商品缩略失败:', error);
				}
				uni.navigateTo({
					url: `/subpages/productBatch/productBatch?ids=${ids}&userId=${encodeURIComponent(this.userId || '')}`,
				});
			},
			handleSearch() {
				this.$refs.searchProductDialog.open(this.searchForm, (form) => {
					Object.assign(this.searchForm, form);
					this.$refs.paging.reload();
				});
			},
			isVideoUrl(url) {
				if (!url) return false;
				const u = url.toLowerCase();
				return u.endsWith('.mp4') || u.endsWith('.mov') || u.endsWith('.avi') || u.includes('/video/');
			},
			//根据输入的数组，计算得到一个IMG对象 list为图片list index为要获取的图片位置，location为获取封面还是原文件
			praseImageListToObjList(listStr) {
				let list = this.parseSpecList(listStr)
				//先将数组转为对象住宿
				let result = []
				for (var i = 0; i < list.length; i++) {
					let tempUrl = list[i];
					tempUrl = this.getListThumbUrl(tempUrl)
					//根据链接，先判断是否是视频
					let isVideo = this.isVideoUrl(tempUrl)
					if (isVideo) {
						//判断文件是其他人服务器的还是本地服务器的
						let coverUrl = "";
						if (tempUrl.includes('/api/files/')) {
							// 使用视频文件 URL 作为封面图 URL，将.mp4 改为.jpg
							coverUrl = tempUrl.replace(/\.mp4$/i, '.jpeg');
						} else {
							//远程图片，后面紧跟着的是封面
							i++;
							coverUrl = list[i]
							coverUrl = this.getListThumbUrl(coverUrl)
						}
						result.push({
							fileUrl: tempUrl, //文件地址
							coverUrl: coverUrl, //封面地址
							fileType: "video"
						})
					} else {
						result.push({
							fileUrl: tempUrl, //文件地址
							coverUrl: "", //封面地址
							fileType: "image"
						})
					}
				}
				return result;
			},
			// 统一的列表刷新入口：首屏（mounted）和"再次进入页面"（onShow）共用，保证两条路径行为一致
			async refreshBatchList() {
				// 同一时刻只允许一个刷新任务在跑，避免 mounted 与 onShow 重复请求
				if (this._refreshingPromise) return this._refreshingPromise;
				const task = this.doRefreshBatchList();
				this._refreshingPromise = task;
				try {
					return await task;
				} finally {
					this._refreshingPromise = null;
				}
			},
			async doRefreshBatchList() {
				const paging = this.$refs.paging;
				if (!this.userId || !paging) return;

				this.applyPendingProductDeletion();

				if (this.productIds.length > 0) {
					await this.reloadProductIds(this.productIds.length);

					// 剔除已失效 selectedId
					const productIdSet = new Set(this.productIds.map(id => this.normalizeProductId(id)));
					this.selectedProductIds = new Set(
						[...this.selectedProductIds].filter(id => productIdSet.has(this.normalizeProductId(id)))
					);
					this.selectedCount = this.selectedProductIds.size;
				}

				let targetPage = 10;
				if (this.productList.length > 0) {
					const pageSize = paging.pageSize || 10;
					targetPage = Math.ceil(this.productList.length / pageSize);
				}
				await paging.refreshToPage(targetPage);
				this.applyPendingProductDeletion();
				this.updateGroupedProductsChecked();
				},
			// 首屏加载入口：mounted 与 onShow 谁先满足条件谁负责；
			// 由 _hasLoadedOnce（同步置位）与 refreshBatchList 内部的 _refreshingPromise 双重保证只跑一次
			startFirstBatchLoad() {
				if (this._hasLoadedOnce) return false;
				// z-paging 还没挂载（如 H5 的 created 时机），保留机会给下一次
				if (!this.$refs.paging) return false;
				this._hasLoadedOnce = true;
				if (!this.userId) {
					this.isLoading = false;
					return true;
				}
				this.refreshBatchList().catch(error => {
					console.error('[batchProduct] 首屏加载失败:', error);
					this.isLoading = false;
				});
				return true;
			},

		},
		onLoad(options) {
			if (options && options.userId) {
				this.userId = options.userId;
			}
			// 直接通过 URL 打开（未携带 userId）时回退到当前登录用户，避免请求 /product/userLite/null
			// App 端 plus/sqlite 未就绪时读 storage 可能抛错，这里做兜底
			if (!this.userId) {
				try {
					this.userId = getCurrentUserId() || null;
				} catch (error) {
					console.warn('[batchProduct] 读取本地用户标识失败:', error);
					this.userId = null;
				}
			}
			this._productListRefreshHandler = payload => this.handleProductListRefresh(payload);
			uni.$on('product-list-refresh', this._productListRefreshHandler);
		},
		mounted() {
			// z-paging 关闭了自动加载（:auto="false"），首屏必须等 $refs.paging 就绪后手动触发
			this.$nextTick(() => {
				this.startFirstBatchLoad();
			});
		},
		async onShow() {
			// 兜底：App/小程序等端 onShow 到来时 $refs 可能已就绪而 mounted 的 $nextTick 还没跑，
			// 此时直接在这里完成首屏，避免页面停在"加载中..."；userId 缺失仍交回 mounted 处理空态
			if (!this._hasLoadedOnce && this.userId) {
				this.startFirstBatchLoad();
				return; // 首屏已由本次完成，避免同一时机再刷新一次
			}
			if (!this._hasLoadedOnce) return;
			try {
				await this.refreshBatchList();
			} catch (error) {
				console.error('[batchProduct] 刷新列表失败:', error);
			}
		},
		onUnload() {
			if (this._productListRefreshHandler) {
				uni.$off('product-list-refresh', this._productListRefreshHandler);
				this._productListRefreshHandler = null;
			}
		},
	};
</script>

<style lang="scss" scoped>

	@import "@/style/empty.scss";

	/* 2026-10 新增：筛选入口（与店铺页 user.vue 同款，上图标 + 下文字），固定在搜索框左侧 */
	.search-filter-entry {
		width: 62rpx;
		flex-shrink: 0;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		gap: 4rpx;
		color: #30343b;
	}

	.search-filter-entry__icon {
		width: 32rpx;
		height: 32rpx;
		display: block;
	}

	.search-filter-entry__label {
		font-size: 20rpx;
		line-height: 24rpx;
		color: #30343b;
		white-space: nowrap;
	}

	/* 已选筛选条件：文字高亮，提示当前列表被过滤过 */
	.search-filter-entry--active .search-filter-entry__label {
		color: #11c784;
		font-weight: 500;
	}

	.loading-container {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		padding: 100rpx 0;

		.loading-text {
			margin-top: 20rpx;
			font-size: 26rpx;
			color: #999;
		}
	}

	.container {
		background: #fff;
		height: 100vh;
		// #ifdef H5
		height: calc(100vh - 44px);
		// #endif
		display: flex;
		flex-direction: column;
		overflow: hidden;
	}

	.tab-bar-row {
		display: flex;
		flex-direction: row;
		align-items: center;
		justify-content: space-between;
		padding: 30rpx 20px 30rpx 20px;
	}

	.tab-bar {
		display: flex;
		align-items: center;
		font-size: 30rpx;

		.updownarrow {
			width: 26rpx;
			height: 28rpx;
			// margin-top: 5rpx;
			margin-left: 10rpx;
		}

		text {
			margin-right: 40rpx;
			color: #6c6b6e;

			&.active {
				color: #267aff;
				font-weight: bold;
			}
		}
	}

	.search-bar-icon {
		display: flex;
		align-items: center;
		background: #fff;

		.search-icon {
			width: 50rpx;
			height: 50rpx;
			background: url("https://qaw.wwyxc.xyz/api/files/images/public/search-gray.svg") no-repeat center/contain;
			// margin-left: 10rpx;
			display: inline-block;
		}
	}

	.search-bar-inline {
		display: flex;
		align-items: center;
		border: 2rpx solid #ddd;
		border-radius: 40rpx;
		padding: 0 20rpx;
		height: 64rpx;
		background: #fff;
		width: 120rpx;

		.search-input {
			flex: 1;
			border: none;
			outline: none;
			font-size: 30rpx;
			background: transparent;
			height: 64rpx;
		}

		.search-icon {
			width: 36rpx;
			height: 36rpx;
			background: url("https://qaw.wwyxc.xyz/api/files/images/public/search-gray.svg") no-repeat center/contain;
			// background-color: #267aff;
			// color: #000;
			margin-left: 10rpx;
			display: inline-block;
		}
	}

	.index_shop {
		width: 100%;
		height: auto;
		display: flex;
		justify-content: space-between;
		flex-wrap: wrap;
	}

	.list {
		width: 50%;
		display: flex;
		justify-content: center;
		flex-wrap: wrap;
	}

	.shop_list {
		width: 90%;
		height: auto;
		padding: 5px;
		margin: 0 auto;
		margin-top: 10px;
		background-color: #ffffff;
		border-radius: 5px;
		display: flex;
		flex-direction: column;
		align-items: flex-start;
	}

	.shop_list image {
		width: 100%;
		height: auto;
		border-radius: 5px;
	}

	.group-list {
		padding: 0 30rpx;
		flex: 1;
		overflow: auto;

		.group {
			margin-bottom: 40rpx;

			.product-row {
				position: relative;
				display: flex;
				flex-direction: row;
				align-items: flex-start;

				.group-title {
					font-size: 28rpx;
					font-weight: bold;
					color: #222;
					width: 64rpx;
					margin-right: 10rpx;
					// margin-top: 10rpx;
				}

				.product-item {
					display: flex;
					width: calc(100vw - 77rpx); //文字＋margin
					background: #fff;
					padding: 0;
					border: none;
					flex: 1;

					.product-images-3 {
						width: 160rpx;
						height: 160rpx;
						display: flex;
						gap: 4rpx;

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

					.product-images-33 {
						width: 160rpx;
						height: 160rpx;
						display: flex;
						flex-direction: row;
						flex-wrap: wrap;
						align-content: flex-start;
						overflow: hidden;
						background-color: #f5f5f5;

						.img-box {
							width: 80rpx;
							height: 80rpx;
							overflow: hidden;
							box-sizing: border-box;
							border: 1rpx solid #fff;

							image {
								width: 100%;
								height: 100%;
								display: block;
								background-color: #eee;
							}

							&:first-child:nth-last-child(1) {
								width: 160rpx;
								height: 160rpx;
							}

							&:nth-child(1):nth-last-child(2),
							&:nth-child(2):nth-last-child(1) {
								height: 160rpx;
							}
						}
					}

					.product-detail-info {
						position: relative;
						display: inline-grid;
						width: 100%;
						height: 180rpx;
						flex: 1;
						overflow: hidden;
						margin-left: 20rpx;

						.product-title-main {
							font-size: 26rpx;
							color: #222;
							font-weight: 500;
							/* 参考商品列表：标题限制两行，超出显示省略号 */
							display: -webkit-box;
							-webkit-box-orient: vertical;
							-webkit-line-clamp: 2;
							overflow: hidden;
							text-overflow: ellipsis;
							white-space: normal;
							word-break: break-all;
							line-height: 36rpx;
							max-height: 72rpx;
							/* 预留右侧价格列，避免文案与价格重叠 */
							padding-right: 120rpx;
							box-sizing: border-box;
						}
					}

					.product-info-price {
						display: flex;
						width: 100%;
						justify-content: space-between;
					}

					.product-info {
						.product-title {
							font-size: 26rpx;
							color: #222;
							font-weight: 500;

							display: -webkit-box;
							-webkit-box-orient: vertical;
							-webkit-line-clamp: 4;
							overflow: hidden;
						}
					}

					.product-price-col {
						min-width: 120rpx;
						display: flex;
						align-items: flex-start;
						justify-content: center;

						.refresh-icon {
							width: 26rpx;
							height: 26rpx;
						}

						.product-price {
							color: #e33b2e;
							font-weight: bold;

							text {
								font-size: 36rpx;
							}
						}
					}
				}
			}

			.product-actions-row {
				display: inline-flex;
				// flex-direction: row;
				justify-content: space-between;
				align-items: center;

				.product-actions {
					display: flex;
					gap: 8rpx;

					.action {
						color: #267aff;
						font-size: 22rpx;
						cursor: pointer;
					}
				}

				.product-buttons {
					display: flex;
					flex-direction: row;
					align-items: center;

					button {
						font-size: 20rpx;
						height: 48rpx;
						line-height: 48rpx;

						&.save-btn {
							background: #fff;
							color: #267aff;
							border: 2rpx solid #267aff;
							border-radius: 32rpx 0 0 32rpx;
							padding: 0 10rpx;
							margin-left: 10rpx;
							margin-right: -2rpx;
						}

						&.buy-btn {
							background: #267aff;
							color: #fff;
							border: none;
							border-radius: 0 32rpx 32rpx 0;
							padding: 0 32rpx;
						}
					}
				}
			}
		}
	}

	.container {
		&.is-batch-edit {
			.product-row {
				align-items: center;

				.group-title {
					// position: absolute;
					bottom: 20rpx;
					left: 240rpx;
				}

				.product-price-col {
					position: absolute;
					right: 0;
					bottom: 20rpx;
				}
			}
		}
	}

	.tab-bar-row {
		display: flex;
		flex-direction: row;
		align-items: center;
		justify-content: space-between;
		padding: 26rpx 30rpx 30rpx 30rpx;

		.tab-bar {
			display: flex;
			align-items: center;
			font-size: 24rpx;

			.updownarrow {
				width: 16rpx;
				height: 16rpx;
				// margin-top: 5rpx;
				margin-left: 10rpx;
			}

			text {
				margin-right: 40rpx;
				color: #999;

				&.active {
					color: #267aff;
				}
			}
		}
	}

	.page-footer {
		position: relative;
		padding: 15rpx 20rpx env(safe-area-inset-bottom);
		border-top: 1px solid #eee;
		display: flex;
		flex-direction: column;

		.footer-toolbar {
			display: flex;
			align-items: center;
			justify-content: space-between;
		}

		.footer-left {
			display: flex;
			align-items: center;
			gap: 16rpx;
		}

		.batch-circle-btn {
			width: 48rpx;
			height: 48rpx;
			border-radius: 50%;
			border: 4rpx solid #d0d0d0;
			display: flex;
			align-items: center;
			justify-content: center;
			transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
			background-color: #fff;
			box-sizing: border-box;

			.circle-inner {
				display: contents;
				width: 0;
				height: 0;
				border-radius: 50%;
				transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
			}

			&.active {
				border-color: #267aff;
				background-color: #267aff;
				box-shadow: 0 4rpx 12rpx rgba(38, 122, 255, 0.35);

				.circle-inner {
					width: 100%;
					height: 100%;
					background-color: #fff;
					transform: scale(0);
				}
			}

			&:active {
				transform: scale(0.92);
			}

			&:not(.active):hover {
				border-color: #267aff;
			}
		}

		.select-trigger {
			display: flex;
			align-items: center;
			gap: 8rpx;
			padding: 10rpx 20rpx;
			background-color: #f3f3f3;
			border-radius: 30rpx;
			font-size: 24rpx;
			color: #333;
		}
	}

/* ========== 多图网格（封面多列） ========== */
.product-grid {
	display: flex;
	flex-wrap: wrap;
	justify-content: space-between;
	row-gap: 24rpx;
}

.product-cell {
	width: calc((100% - 20rpx) / 2);
	background: #ffffff;
	border-radius: 16rpx;
	overflow: hidden;
	border: 2rpx solid transparent;
	box-sizing: border-box;

	&.checked {
		border-color: #267aff;
	}

	.cell-cover {
		position: relative;
		width: 100%;
		height: 320rpx;
		background: #f4f4f5;
		overflow: hidden;

		image {
			width: 100%;
			height: 100%;
			display: block;
		}

		.cell-cover-empty {
			width: 100%;
			height: 100%;
			display: flex;
			align-items: center;
			justify-content: center;
		}

		.cell-media-count {
			position: absolute;
			right: 12rpx;
			bottom: 12rpx;
			background: rgba(0, 0, 0, 0.5);
			color: #ffffff;
			font-size: 20rpx;
			line-height: 1;
			padding: 8rpx 14rpx;
			border-radius: 100rpx;
		}

		.cell-check {
			position: absolute;
			top: 12rpx;
			right: 12rpx;
			width: 40rpx;
			height: 40rpx;
			border-radius: 50%;
			background: rgba(255, 255, 255, 0.92);
			border: 2rpx solid #c0c4cc;
			display: flex;
			align-items: center;
			justify-content: center;
			box-sizing: border-box;

			&.on {
				background: #267aff;
				border-color: #267aff;
			}

			.check-mark {
				color: #ffffff;
				font-size: 24rpx;
				line-height: 1;
			}
		}
	}

	.cell-info {
		padding: 14rpx 16rpx 16rpx;

		.cell-name {
			font-size: 26rpx;
			color: #333;
			line-height: 36rpx;
			height: 72rpx;
			overflow: hidden;
			display: -webkit-box;
			-webkit-box-orient: vertical;
			-webkit-line-clamp: 2;
			word-break: break-all;
		}

		.cell-meta {
			margin-top: 8rpx;
			display: flex;
			align-items: center;
			justify-content: space-between;

			.cell-price {
				color: #e33b2e;
				font-weight: bold;
				display: flex;
				align-items: baseline;
				overflow: hidden;

				.cell-price-symbol {
					font-size: 22rpx;
				}

				.cell-price-value {
					font-size: 30rpx;
				}
			}

			.cell-time {
				font-size: 20rpx;
				color: #b2b2b2;
				flex-shrink: 0;
				margin-left: 10rpx;
			}
		}
	}
}

@import "@/style/product-management.scss";
</style>
