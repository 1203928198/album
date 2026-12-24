<template>
	<view class="shop-preview-page">
		<!-- 自定义导航栏 -->
		<view class="custom-navbar" :style="{ height: (navbarNavbarHeight + statusBarHeight) + 'px', paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-row">
				<view class="nav-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<view class="nav-title">装修预览</view>
				<view class="nav-right"></view>
			</view>
		</view>

		<scroll-view scroll-y class="main-scroll" :style="{ height: scrollHeight + 'px' }">
			<ShopDecorateView
				:userId="userId"
				:padding-top="statusBarHeight + 10"
				:signBoard="signBoard"
				:allProduct="allProduct"
				:moduleList="moduleList"
				:userInfo="userInfo"
				:decoratePreviewMode="true"
				:dynamicList="dynamicList"
				:isLoading="isLoading"
				:isMine="true"
				:hasMore="hasMore"
				:dataInitialized="dataInitialized"
				@tabChange="handleTabChange"
				@loadmore="loadMore"
			/>

			<!-- 底部占位 -->
			<view style="height: 120rpx;"></view>
		</scroll-view>

		<!-- 装修预览提示 -->
		<view class="decorate-preview-tip">当前仅预览装修</view>
	</view>
</template>

<script>
import {
	navbarPaddingY,
	navbarPaddingX,
	statusBarHeight,
	navbarNavbarHeight,
} from '@/utils/navbar';
import { getCurrentUserId } from '@/utils/contact.js';
import ShopDecorateView from '@/subpages/user/components/ShopDecorateView.vue';

const DECORATE_PREVIEW_KEY = '__shop_decorate_preview__';

export default {
	components: { ShopDecorateView },
	data() {
		return {
			navbarPaddingY,
			navbarPaddingX,
			statusBarHeight,
			navbarNavbarHeight,
			scrollHeight: 0,
			userId: null,

			// ============ Channel 接收的装修配置 ============
			/** 店铺招牌配置（signboardEditor 完整数据） */
			signBoard: null,
			/** 全部商品模块配置 */
			allProduct: null,
			/** 中间模块列表 */
			moduleList: [],

			// ============ 用户信息 ============
			userInfo: {},

			// ============ 商品列表数据 ============
			dynamicList: [],
			isLoading: false,
			hasMore: true,
			dataInitialized: false,
			currentTabIndex: 0, // 0-全部 1-上新 2-视频 3-图集
			pageNo: 1,
			pageSize: 20,
			productListRequestSeq: 0,
		};
	},
	computed: {
	},
	onLoad(options) {
		this.userId = getCurrentUserId();

		// 计算滚动区域高度
		const sysInfo = uni.getSystemInfoSync();
		this.scrollHeight = sysInfo.windowHeight - (this.navbarNavbarHeight + this.statusBarHeight);

		// 加载用户信息
		this.loadUserInfo();
		this.loadShopStats();

		// 通过 eventChannel 接收完整装修配置，channel 数据到达后自动初始化
		this.receiveDecorateConfig();

		// 首次加载商品列表
		// this.shopList(false);

		// this.signBoard = {
		// 	style: 'classic',
		// 	bgFilePath: '/uploads/images/shop/2026/07/06/d44b0be520ec4c3faa054f16671f53d9.jpg',
		// }
		// 测试全屏轮播风格
		// this.signBoard = {
		// 	style: 'fullscreen',
		// 	bgFilePath: '/uploads/images/shop/2026/07/06/d44b0be520ec4c3faa054f16671f53d9.jpg',
		// 	productItems: [
		// 		{ product: { coverUrl: '/uploads/images/shop/2026/07/06/d44b0be520ec4c3faa054f16671f53d9.jpg', title: '商品1' } },
		// 		{ product: { coverUrl: '/uploads/images/shop/2026/07/06/d44b0be520ec4c3faa054f16671f53d9.jpg', title: '商品2' } },
		// 	]
		// }
	},
	methods: {
		goBack() {
			uni.navigateBack();
		},
		receiveDecorateConfig() {
			const eventChannel = this.getOpenerEventChannel();
			if (!eventChannel) {
				console.warn('[previewShop] eventChannel 不可用');
				return;
			}
			eventChannel.on('acceptDecorateConfig', (payload = {}) => {
				console.log('[previewShop] 接收装修配置', payload);
				this.signBoard = payload.signBoard || null;
				this.allProduct = payload.allProduct || null;
				this.moduleList = Array.isArray(payload.moduleList) ? payload.moduleList : [];

				// 全屏风格加载商品详情
				if (this.signBoard && this.signBoard.style === 'fullscreen') {
					this.loadFullscreenProducts();
				}

				// 商品橱窗模块加载商品详情
				this.loadShowcaseModuleProducts();
			});
		},
		async loadUserInfo() {
			if (!this.userId) return;

			try {
				const res = await this.$get(`/user/profile/${this.userId}`, {}, {
					showLoading: false,
					showError: false,
				});

				if (res && res.data) {
					this.userInfo = {
						...res.data,
						pushStatus: res.data.pushStatus || {},
						shopVisitCount: res.data.shopVisitCount || 0,
					};
				}
			} catch (e) {
				console.warn('[previewShop] 加载用户信息失败', e);
			}
		},
		async loadShopStats() {
			if (!this.userId) return;

			try {
				const res = await this.$get('/shop/stats/summary', {
					userId: Number(this.userId) || this.userId,
				}, {
					showLoading: false,
					showError: false,
				});

				if (res && res.code === 200 && res.data) {
					const stats = res.data;
					const nextPushStatus = { ...(this.userInfo.pushStatus || {}) };
					if (Object.prototype.hasOwnProperty.call(stats, 'totalDynamicCount')) {
						nextPushStatus.totalDynamicCount = stats.totalDynamicCount;
					}
					if (Object.prototype.hasOwnProperty.call(stats, 'todayDynamicCount')) {
						nextPushStatus.todayDynamicCount = stats.todayDynamicCount;
					}
					this.userInfo = {
						...this.userInfo,
						pushStatus: nextPushStatus,
						shopVisitCount: stats.shopVisitCount ?? this.userInfo.shopVisitCount ?? 0,
					};
				}
			} catch (e) {
				console.warn('[previewShop] 加载店铺统计失败', e);
			}
		},

		// 全屏风格加载时，从服务端获取商品详情并合并到 signBoard.productItems
		async loadFullscreenProducts() {
			if (!this.signBoard || !this.signBoard.productItems || this.signBoard.productItems.length === 0) {
				return;
			}

			// 提取商品 ID 列表（itemType === 'product'）
			const productIds = this.signBoard.productItems
				.filter(item => item.itemType === 'product' && item.productId)
				.map(item => item.productId);

			if (productIds.length > 0) {
				try {
					const products = await this.batchGetProductsByIds(productIds, { showLoading: false, showError: false });
					if (products && products.length > 0) {
						const productMap = {};
						products.forEach(product => {
							productMap[String(product.id)] = product;
						});

						this.signBoard.productItems = this.signBoard.productItems.map(item => {
							if (item.itemType === 'product' && item.productId && productMap[item.productId]) {
								return {
									...item,
									product: productMap[item.productId]
								};
							}
							return item;
						});
					}
				} catch (e) {
					console.error('[previewShop] 加载全屏商品详情失败', e);
				}
			}

			// 提取标签 ID 列表（itemType === 'tag'）
			const tagIds = this.signBoard.productItems
				.filter(item => item.itemType === 'tag' && item.tagId)
				.map(item => item.tagId);

			if (tagIds.length > 0) {
				try {
					const tags = await this.batchGetCategoriesByIds(tagIds, 'tag', { showLoading: false, showError: false });
					if (tags && tags.length > 0) {
						const tagMap = {};
						tags.forEach(tag => {
							tagMap[String(tag.id)] = tag;
						});

						this.signBoard.productItems = this.signBoard.productItems.map(item => {
							if (item.itemType === 'tag' && item.tagId && tagMap[item.tagId]) {
								return {
									...item,
									tag: tagMap[item.tagId]
								};
							}
							return item;
						});
					}
				} catch (e) {
					console.error('[previewShop] 加载全屏标签详情失败', e);
				}
			}

			// 提取标签组 ID 列表（itemType === 'tagGroup'）
			const tagGroupIds = this.signBoard.productItems
				.filter(item => item.itemType === 'tagGroup' && item.tagGroupId)
				.map(item => item.tagGroupId);

			if (tagGroupIds.length > 0) {
				try {
					const tagGroups = await this.batchGetCategoriesByIds(tagGroupIds, 'tagGroup', { showLoading: false, showError: false });
					if (tagGroups && tagGroups.length > 0) {
						const tagGroupMap = {};
						tagGroups.forEach(tagGroup => {
							tagGroupMap[String(tagGroup.id)] = tagGroup;
						});

						this.signBoard.productItems = this.signBoard.productItems.map(item => {
							if (item.itemType === 'tagGroup' && item.tagGroupId && tagGroupMap[item.tagGroupId]) {
								return {
									...item,
									tagGroup: tagGroupMap[item.tagGroupId]
								};
							}
							return item;
						});
					}
				} catch (e) {
					console.error('[previewShop] 加载全屏标签组详情失败', e);
				}
			}
		},

		// 商品橱窗模块加载时，从服务端获取商品详情并合并到 moduleList 中各模块的 productItems
		async loadShowcaseModuleProducts() {
			if (!this.moduleList || this.moduleList.length === 0) {
				return;
			}

			for (const module of this.moduleList) {
				if (!module.productItems || module.productItems.length === 0) {
					continue;
				}

				// 提取商品 ID 列表（itemType === 'product'）
				const productIds = module.productItems
					.filter(item => item.itemType === 'product' && item.productId)
					.map(item => item.productId);

				if (productIds.length > 0) {
					try {
						const products = await this.batchGetProductsByIds(productIds, { showLoading: false, showError: false });
						if (products && products.length > 0) {
							const productMap = {};
							products.forEach(product => {
								productMap[String(product.id)] = product;
							});

							module.productItems = module.productItems.map(item => {
								if (item.itemType === 'product' && item.productId && productMap[item.productId]) {
									return {
										...item,
										product: productMap[item.productId]
									};
								}
								return item;
							});
						}
					} catch (e) {
						console.error('[previewShop] 加载商品橱窗商品详情失败', e);
					}
				}

				// 提取标签 ID 列表（itemType === 'tag'）
				const tagIds = module.productItems
					.filter(item => item.itemType === 'tag' && item.tagId)
					.map(item => item.tagId);

				if (tagIds.length > 0) {
					try {
						const tags = await this.batchGetCategoriesByIds(tagIds, 'tag', { showLoading: false, showError: false });
						if (tags && tags.length > 0) {
							const tagMap = {};
							tags.forEach(tag => {
								tagMap[String(tag.id)] = tag;
							});

							module.productItems = module.productItems.map(item => {
								if (item.itemType === 'tag' && item.tagId && tagMap[item.tagId]) {
									return {
										...item,
										tag: tagMap[item.tagId]
									};
								}
								return item;
							});
						}
					} catch (e) {
						console.error('[previewShop] 加载商品橱窗标签详情失败', e);
					}
				}

				// 提取标签组 ID 列表（itemType === 'tagGroup'）
				const tagGroupIds = module.productItems
					.filter(item => item.itemType === 'tagGroup' && item.tagGroupId)
					.map(item => item.tagGroupId);

				if (tagGroupIds.length > 0) {
					try {
						const tagGroups = await this.batchGetCategoriesByIds(tagGroupIds, 'tagGroup', { showLoading: false, showError: false });
						if (tagGroups && tagGroups.length > 0) {
							const tagGroupMap = {};
							tagGroups.forEach(tagGroup => {
								tagGroupMap[String(tagGroup.id)] = tagGroup;
							});

							module.productItems = module.productItems.map(item => {
								if (item.itemType === 'tagGroup' && item.tagGroupId && tagGroupMap[item.tagGroupId]) {
									return {
										...item,
										tagGroup: tagGroupMap[item.tagGroupId]
									};
								}
								return item;
							});
						}
					} catch (e) {
						console.error('[previewShop] 加载商品橱窗标签组详情失败', e);
					}
				}
			}
		},

		// 通用方法：根据ID列表批量查询商品
		async batchGetProductsByIds(productIds, options = {}) {
			if (!productIds || productIds.length === 0) {
				return null;
			}

			try {
				const res = await this.$post('/product/batchGetByIds', productIds, {
					showLoading: options.showLoading !== undefined ? options.showLoading : false,
				});

				if (res && res.code === 200 && res.data && res.data.length > 0) {
					return res.data;
				}

				if (options.showError !== false) {
					uni.showToast({
						title: '获取商品详情失败',
						icon: 'none',
					});
				}
			} catch (e) {
				console.error('[previewShop] 批量查询商品失败', e);
				if (options.showError !== false) {
					uni.showToast({
						title: '获取商品详情失败',
						icon: 'none',
					});
				}
			}

			return null;
		},

		// 根据ID列表批量查询分类（标签/标签组）
		async batchGetCategoriesByIds(ids, type, options = {}) {
			if (!ids || ids.length === 0) {
				return null;
			}

			const api = type === 'tag' ? '/product/category/level/2' : '/product/category/level/1';

			try {
				const res = await this.$get(api, {}, {
					showLoading: options.showLoading !== undefined ? options.showLoading : false,
				});

				if (res && res.success && res.data && Array.isArray(res.data)) {
					const idSet = new Set(ids);
					return res.data.filter(item => idSet.has(item.id));
				}

				if (options.showError !== false) {
					uni.showToast({
						title: '获取分类详情失败',
						icon: 'none',
					});
				}
			} catch (e) {
				console.error('[previewShop] 批量查询分类失败', e);
				if (options.showError !== false) {
					uni.showToast({
						title: '获取分类详情失败',
						icon: 'none',
					});
				}
			}

			return null;
		},

		// 加载商品列表
		async shopList(isLoadMore = false) {
			if (!this.userId) {
				console.log("[shopList] userId 为空，跳过加载");
				this.dataInitialized = true;
				return;
			}

			if (isLoadMore && !this.hasMore) {
				console.log("[shopList] 没有更多数据了");
				return;
			}

			if (this.isLoading) {
				return;
			}

			this.isLoading = true;
			const requestSeq = ++this.productListRequestSeq;
			const requestPageNo = this.pageNo;

			try {
				console.log("[shopList] 加载商品列表，页码:", this.pageNo, "每页:", this.pageSize);

				const type = this.allProduct.sortType === 'updated' ? 'new' : 'comprehensive';

				const params = {
					page: this.pageNo,
					size: this.pageSize,
					type: type,
				};

				console.log("请求参数:", params);
				const url = `/product/user/${this.userId}`;
				const data = await this.$get(url, params, {
					showLoading: false,
				});

				if (requestSeq !== this.productListRequestSeq) {
					return;
				}

				console.log("[shopList] 获取到商品数据:", data);

				// 处理返回数据 - 兼容 records / list / items / 数组
				const list = data?.data && data.data.products ? data.data.products : [];

				// 如果是加载更多，则追加数据
				if (isLoadMore) {
					this.dynamicList = [...this.dynamicList, ...list];
				} else {
					// 否则重置数据
					this.dynamicList = list;
				}

				// 判断是否还有更多数据
				this.hasMore = list.length >= this.pageSize;

				if (!isLoadMore) {
					this.dataInitialized = true;
				}
			} catch (error) {
				if (requestSeq !== this.productListRequestSeq) {
					return;
				}
				console.error("[shopList] 加载失败:", error);
				if (isLoadMore && this.pageNo === requestPageNo && this.pageNo > 1) {
					this.pageNo -= 1;
				}
				if (!isLoadMore) {
					this.dataInitialized = true;
				}
				uni.showToast({
					title: "加载失败，请重试",
					icon: "none",
				});
			} finally {
				if (requestSeq === this.productListRequestSeq) {
					this.isLoading = false;
				}
			}
		},

		// 处理标签切换
		handleTabChange(index) {

			if (this.currentTabIndex === index) return;
			this.currentTabIndex = index;
			this.pageNo = 1;
			this.hasMore = true;
			if (index === 0) {
				this.allProduct.sortType = 'published'
			} else if (index === 1) {
				this.allProduct.sortType = 'updated'
			} else if (index === 2) {
				this.signBoard.style = 'dynamic'
			} else if (index === 3) {
				this.signBoard.style = 'gallery'
			}

			this.shopList(false);
		},

		// 加载更多
		loadMore() {
			if (this.isLoading || !this.hasMore) return;
			this.pageNo += 1;
			this.shopList(true);
		},
	},
};
</script>

<style scoped>
.shop-preview-page {
	height: 100vh;
	background-color: #f5f6f8;
	display: flex;
	flex-direction: column;
}

.custom-navbar {
	position: relative;
	z-index: 100;
	background-color: #fff;
	flex-shrink: 0;
}

.navbar-row {
	height: 100%;
	display: flex;
	align-items: center;
	padding: 0 20rpx;
}

.nav-left {
	width: 80rpx;
	display: flex;
	align-items: center;
}

.nav-title {
	flex: 1;
	text-align: center;
	font-size: 32rpx;
	font-weight: 600;
	color: #1a1a1a;
}

.nav-right {
	width: 80rpx;
}

.main-scroll {
	flex: 1;
	overflow: auto;
}

/* 装修预览提示 */
.decorate-preview-tip {
	position: fixed;
	bottom: 40rpx;
	left: 50%;
	transform: translateX(-50%);
	z-index: 200;
	padding: 18rpx 28rpx;
	border-radius: 14rpx;
	background: rgba(20, 30, 40, 0.9);
	color: #fff;
	font-size: 28rpx;
	font-weight: 600;
	box-shadow: 0 10rpx 24rpx rgba(0, 0, 0, 0.18);
	pointer-events: none;
}
</style>