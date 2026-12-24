<template>
	<view class="my-product-list-container">
		<!-- 顶部导航栏 -->
		<view class="nav-bar" :style="{ height: navBarHeight + 'px', paddingTop: statusBarHeight + 'px' }">
			<view class="nav-content">
				<view class="back-icon" @click="goBack">
					<u-icon name="arrow-left" size="40"></u-icon>
				</view>
				<view class="nav-title">{{ isSelectMode ? '选择商品' : '我的商品' }}</view>
				<view class="placeholder"></view>
			</view>
		</view>

		<!-- Tab切换 -->
		<view class="tab-container">
			<view
				v-for="tab in tabs"
				:key="tab.key"
				class="tab-item"
				:class="{ active: currentTab === tab.key }"
				@click="switchTab(tab.key)">
				<text>{{ tab.label }}</text>
				<view v-if="tab.count !== null" class="tab-count">({{ tab.count }})</view>
			</view>
		</view>

		<!-- 搜索和筛选 -->
		<view class="search-container">
			<u-search
				v-model="searchKeyword"
				placeholder="搜索标题/简称/搜索码/货号/条形码"
				@search="handleSearch"
				@custom="handleSearch"
				@input="handleSearch"
				@clear="handleSearchClear"
				height="60"
				:clearabled="true"
				:show-action="false"
				shape="round">
			</u-search>
		</view>

		<!-- 商品列表 -->
		<view class="product-list">
			<scroll-view
				scroll-y
				class="scroll-view"
				@scrolltolower="loadMore"
				:refresher-enabled="_refresherEnabled"
				<!-- #ifdef APP-PLUS -->
				:refresher-default-style="_appRefreshStyle"
				<!-- #endif -->
				:refresher-triggered="isRefreshing"
				@refresherpulling="onRefreshPull"
				@refresherrefresh="onRefresh"
				@refresherrestore="onRefreshRestore">

			<!-- #ifdef APP-PLUS -->
			<view v-if="isRefreshing" class="app-refresh-indicator">
				<view class="app-refresh-dot"></view>
				<view class="app-refresh-dot"></view>
				<view class="app-refresh-dot"></view>
			</view>
			<!-- #endif -->

				<view v-if="productList.length > 0">
					<view
						v-for="product in productList"
						:key="product.id"
						class="product-item">
						<!-- 商品信息 -->
						<view class="product-main" @click="onProductTap(product)">
							<image
								:src="getProductImage(product.images)"
								mode="aspectFill"
								class="product-image"
								lazy-load>
							</image>
							<view class="product-info">
								<view class="product-name">{{ product.name }}</view>
								<view class="product-meta">
									<text v-if="product.productCode" class="product-code">货号: {{ product.productCode }}</text>
									<text v-if="product.searchCode" class="search-code">搜索码: {{ product.searchCode }}</text>
								</view>
								<view class="product-footer">
									<view class="price-info">
										<text class="price">¥{{ product.price }}</text>
										<text v-if="product.stock !== null" class="stock">库存: {{ product.stock }}</text>
									</view>
									<view class="product-status">
										<text v-if="product.isPinned" class="pin-badge">置顶</text>
										<text v-if="currentTab === 'on'" class="status-badge status-on">已上架</text>
										<text v-else class="status-badge status-off">已下架</text>
									</view>
								</view>
							</view>
						</view>

						<!-- 操作按钮 -->
						<view v-if="!isSelectMode" class="product-actions">
							<view class="action-btn" @click="editProduct(product)">
								<u-icon name="edit-pen" size="30" color="#3475f5"></u-icon>
								<text>编辑</text>
			</view>
							<view
								v-if="currentTab === 'on'"
								class="action-btn"
								@click="unpublishProduct(product)">
								<u-icon name="pause-circle" size="30" color="#f56c6c"></u-icon>
								<text>下架</text>
							</view>
							<view
								v-else
								class="action-btn"
								@click="publishProduct(product)">
								<u-icon name="play-circle" size="30" color="#67c23a"></u-icon>
								<text>上架</text>
							</view>
							<view class="action-btn" @click="deleteProduct(product)">
								<u-icon name="trash" size="30" color="#909399"></u-icon>
								<text>删除</text>
							</view>
						</view>
					</view>
				</view>

				<!-- 空状态 -->
				<view v-else class="empty-state">
					<image src="/static/empty-product.png" mode="aspectFit" class="empty-image"></image>
					<text class="empty-text">{{ emptyText }}</text>
					<view v-if="currentTab === 'on'" class="empty-action" @click="goToAddProduct">
						<text>+ 添加商品</text>
					</view>
				</view>

				<!-- 加载更多 -->
				<view v-if="hasMore && productList.length > 0" class="load-more">
					<text>{{ loadingMore ? '加载中...' : '上拉加载更多' }}</text>
				</view>
				<view v-if="!hasMore && productList.length > 0" class="no-more">
					<u-icon name="file-text" size="26" color="#b5b5b5"></u-icon>
					<text>没有更多商品了</text>
				</view>
			</scroll-view>
		</view>

		<!-- 底部操作栏 -->
		<view class="bottom-bar">
			<view class="stat-info">
				<text>共 {{ totalCount }} 件商品</text>
			</view>
			<view class="action-buttons">
				<view class="btn btn-primary" @click="goToAddProduct">
					<u-icon name="plus" size="32" color="#fff"></u-icon>
					<text>添加商品</text>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
import { uploadUrl } from '@/utils/BaseUrl';

export default {
	data() {
		return {
			uploadsrc: uploadUrl,
			statusBarHeight: 0,
			navBarHeight: 0,
			// Tab配置
			tabs: [
				{ key: 'on', label: '已上架', count: null },
				{ key: 'off', label: '已下架', count: null }
			],
			currentTab: 'on',
			// 搜索
			searchKeyword: '',
			searchTimer: null,
			// 商品列表
			productList: [],
			totalCount: 0,
			// 分页
			page: 1,
			pageSize: 20,
			hasMore: true,
			loadingMore: false,
			// 刷新
			isRefreshing: false,
			isSelectMode: false
		};
	},
	computed: {
		emptyText() {
			if (this.searchKeyword) {
				return '未找到相关商品';
			}
			return this.currentTab === 'on' ? '暂无上架商品' : '暂无下架商品';
		}
	},
	onLoad(options) {
		this.isSelectMode = !!(options && options.mode === 'select');
		this.calculateNavBarHeight();
		this.loadProducts();
		this.loadProductCount();
	},
	methods: {
		calculateNavBarHeight() {
			const systemInfo = uni.getSystemInfoSync();
			this.statusBarHeight = systemInfo.statusBarHeight;

			let menuButtonInfo = {};
			// #ifdef MP-WEIXIN
			if (uni.getMenuButtonBoundingClientRect) {
				menuButtonInfo = uni.getMenuButtonBoundingClientRect();
			}
			// #endif

			this.navBarHeight = this.statusBarHeight + (menuButtonInfo.height || 40) + 10;
		},

		goBack() {
			uni.navigateBack();
		},

		onProductTap(product) {
			if (this.isSelectMode) {
				this.selectProductForBill(product);
				return;
			}
			this.viewDetail(product);
		},

		selectProductForBill(product) {
			if (!product) return;
			try {
				const channel = this.getOpenerEventChannel && this.getOpenerEventChannel();
				if (channel && channel.emit) {
					channel.emit('selectProduct', product);
				}
			} catch (e) { /* ignore */ }
			uni.$emit('selectProduct', product);
			uni.navigateBack();
		},

		/**
		 * 切换Tab
		 */
		switchTab(tabKey) {
			if (this.currentTab === tabKey) return;

			this.currentTab = tabKey;
			this.page = 1;
			this.hasMore = true;
			this.productList = [];
			this.loadProducts();
		},

		/**
		 * 搜索处理
		 */
		handleSearch() {
			console.log('[我的商品] 触发搜索，关键词:', this.searchKeyword);
			clearTimeout(this.searchTimer);
			this.searchTimer = setTimeout(() => {
				console.log('[我的商品] 执行搜索请求，关键词:', this.searchKeyword.trim());
				this.page = 1;
				this.hasMore = true;
				this.productList = [];
				this.loadProducts();
			}, 500);
		},

		handleSearchClear() {
			this.searchKeyword = '';
			this.handleSearch();
		},

		/**
		 * 加载商品列表
		 */
		async loadProducts() {
			if (this.loadingMore || !this.hasMore) return;

			this.loadingMore = true;

			try {
				const api = this.currentTab === 'on' ? '/product/my' : '/product/my/recycle';
				const params = {
					keyword: this.searchKeyword.trim(),
					sortType: 'comprehensive',
					priceAscending: true
				};

				const res = await this.$get(api, params);

				if (res && res.code === 200) {
					const products = res.data || [];

					// 简单分页（前端模拟）
					const start = (this.page - 1) * this.pageSize;
					const end = start + this.pageSize;
					const pageData = products.slice(start, end);

					if (this.page === 1) {
						this.productList = pageData;
					} else {
						this.productList = [...this.productList, ...pageData];
					}

					this.hasMore = end < products.length;
					this.totalCount = products.length;

					console.log('[我的商品] 加载成功，商品数:', products.length);
				}
			} catch (error) {
				console.error('[我的商品] 加载失败:', error);
				uni.showToast({
					title: '加载失败，请重试',
					icon: 'none'
				});
			} finally {
				this.loadingMore = false;
				this.isRefreshing = false;
			}
		},

		/**
		 * 加载商品数量统计
		 */
		async loadProductCount() {
			try {
				// 加载已上架数量
				const onRes = await this.$get('/product/my', { keyword: '' });
				if (onRes && onRes.code === 200) {
					const onTab = this.tabs.find(t => t.key === 'on');
					if (onTab) onTab.count = onRes.data?.length || 0;
				}

				// 加载已下架数量
				const offRes = await this.$get('/product/my/recycle', { keyword: '' });
				if (offRes && offRes.code === 200) {
					const offTab = this.tabs.find(t => t.key === 'off');
					if (offTab) offTab.count = offRes.data?.length || 0;
				}
			} catch (error) {
				console.error('[我的商品] 加载数量统计失败:', error);
			}
		},

		/**
		 * 加载更多
		 */
		loadMore() {
			if (!this.loadingMore && this.hasMore) {
				this.page++;
				this.loadProducts();
			}
		},

		/**
		 * 下拉刷新
		 */
		onRefreshPull() {
			console.log('[我的商品] 下拉刷新中...');
		},

		async onRefresh() {
			// #ifdef APP-PLUS
			this._showCustomRefreshDots();
			// #endif
			this.isRefreshing = true;
			this.page = 1;
			this.hasMore = true;
			this.productList = [];
			await Promise.all([this.loadProducts(), this.loadProductCount()]);
			this.isRefreshing = false;
			// #ifdef APP-PLUS
			this._hideCustomRefreshDots();
			// #endif
		},

		onRefreshRestore() {
			this.isRefreshing = false;
		},

		/**
		 * 查看商品详情
		 */
		viewDetail(product) {
			this.$safeNavigateTo({
				url: `/subpages/shop/productDetail/productDetail?id=${product.id}`
			});
		},

		/**
		 * 编辑商品
		 */
		editProduct(product) {
			this.$safeNavigateTo({
				url: `/subpages/shop/addProduct/addProduct?id=${product.id}&mode=edit`
			});
		},

		/**
		 * 上架商品
		 */
		async publishProduct(product) {
			uni.showModal({
				title: '确认上架',
				content: `确定要上架商品"${product.name}"吗？`,
				success: async (res) => {
					if (res.confirm) {
						try {
							uni.showLoading({ title: '上架中...', mask: true });

							const result = await this.$post(`/product/${product.id}/publish`);

							uni.hideLoading();

							if (result && result.code === 200) {
								uni.showToast({
									title: '上架成功',
									icon: 'success'
								});

								// 刷新列表
								setTimeout(() => {
									this.onRefresh();
								}, 1000);
							} else {
								throw new Error(result?.message || '上架失败');
							}
						} catch (error) {
							uni.hideLoading();
							console.error('[我的商品] 上架失败:', error);
							uni.showToast({
								title: error.message || '上架失败，请重试',
								icon: 'none'
							});
						}
					}
				}
			});
		},

		/**
		 * 下架商品
		 */
		async unpublishProduct(product) {
			uni.showModal({
				title: '确认下架',
				content: `确定要下架商品"${product.name}"吗？`,
				success: async (res) => {
					if (res.confirm) {
						try {
							uni.showLoading({ title: '下架中...', mask: true });

							const result = await this.$post(`/product/${product.id}/unpublish`);

							uni.hideLoading();

							if (result && result.code === 200) {
								uni.showToast({
									title: '下架成功',
									icon: 'success'
								});

								// 刷新列表
								setTimeout(() => {
									this.onRefresh();
								}, 1000);
							} else {
								throw new Error(result?.message || '下架失败');
							}
						} catch (error) {
							uni.hideLoading();
							console.error('[我的商品] 下架失败:', error);
							uni.showToast({
								title: error.message || '下架失败，请重试',
								icon: 'none'
							});
						}
					}
				}
			});
		},

		/**
		 * 删除商品
		 */
		async deleteProduct(product) {
			uni.showModal({
				title: '确认删除',
				content: `确定要删除商品"${product.name}"吗？此操作不可恢复！`,
				confirmColor: '#f56c6c',
				success: async (res) => {
					if (res.confirm) {
						try {
							uni.showLoading({ title: '删除中...', mask: true });

							const result = await this.$post(`/product/delete/${product.id}`);

							uni.hideLoading();

							if (result && result.code === 200) {
								uni.showToast({
									title: '删除成功',
									icon: 'success'
								});

								// 刷新列表
								setTimeout(() => {
									this.onRefresh();
								}, 1000);
							} else {
								throw new Error(result?.message || '删除失败');
							}
						} catch (error) {
							uni.hideLoading();
							console.error('[我的商品] 删除失败:', error);
							uni.showToast({
								title: error.message || '删除失败，请重试',
								icon: 'none'
							});
						}
					}
				}
			});
		},

		/**
		 * 跳转到添加商品页面
		 */
		goToAddProduct() {
			this.$safeNavigateTo({
				url: '/subpages/shop/addProduct/addProduct'
			});
		},

		/**
		 * 获取商品图片
		 */
		getProductImage(images) {
			if (!images) return '/static/default-product.jpg';

			let imagePath = '';

			if (typeof images === 'string') {
				try {
					const parsed = JSON.parse(images);
					if (Array.isArray(parsed) && parsed.length > 0) {
						imagePath = parsed[0];
					} else {
						imagePath = images;
					}
				} catch (e) {
					imagePath = images;
				}
			} else if (Array.isArray(images)) {
				imagePath = images[0] || '';
			} else {
				imagePath = images;
			}

			// 处理路径
			if (imagePath && !imagePath.startsWith('http')) {
				imagePath = imagePath.replace(/^\/uploads\//, '');
				return `${this.uploadsrc}${imagePath}`;
			}

			return imagePath || '/static/default-product.jpg';
		}
	}
};
</script>

<style lang="scss" scoped>
.my-product-list-container {
	display: flex;
	flex-direction: column;
	height: 100vh;
	background-color: #f5f6f8;
}

/* 导航栏 */
.nav-bar {
	background-color: #fff;
	border-bottom: 1rpx solid #eee;

	.nav-content {
		height: 88rpx;
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 0 30rpx;

		.back-icon {
			padding: 20rpx;
		}

		.nav-title {
			font-size: 36rpx;
			font-weight: bold;
		}

		.placeholder {
			width: 80rpx;
		}
	}
}

/* Tab切换 */
.tab-container {
	display: flex;
	background-color: #fff;
	padding: 20rpx 30rpx;
	border-bottom: 1rpx solid #eee;

	.tab-item {
		flex: 1;
		display: flex;
		justify-content: center;
		align-items: center;
		padding: 20rpx 0;
		font-size: 30rpx;
		color: #666;
		position: relative;

		&.active {
			color: #3475f5;
			font-weight: bold;

			&::after {
				content: '';
				position: absolute;
				bottom: 0;
				left: 50%;
				transform: translateX(-50%);
				width: 60rpx;
				height: 4rpx;
				background-color: #3475f5;
				border-radius: 2rpx;
			}
		}

		.tab-count {
			margin-left: 8rpx;
			font-size: 24rpx;
		}
	}
}

/* 搜索 */
.search-container {
	background-color: #fff;
	padding: 20rpx 30rpx;
	border-bottom: 1rpx solid #eee;
}

/* 商品列表 */
.product-list {
	flex: 1;
	overflow: hidden;
}

.scroll-view {
	height: 100%;
}

.product-item {
	background-color: #fff;
	margin: 20rpx;
	border-radius: 16rpx;
	overflow: hidden;
	box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.05);
}

.product-main {
	display: flex;
	padding: 20rpx;
}

.product-image {
	width: 200rpx;
	height: 200rpx;
	border-radius: 12rpx;
	flex-shrink: 0;
}

.product-info {
	flex: 1;
	margin-left: 20rpx;
	display: flex;
	flex-direction: column;
	justify-content: space-between;
}

.product-name {
	font-size: 30rpx;
	font-weight: 500;
	color: #333;
	display: -webkit-box;
	-webkit-box-orient: vertical;
	-webkit-line-clamp: 2;
	overflow: hidden;
}

.product-meta {
	margin-top: 10rpx;
	font-size: 24rpx;
	color: #999;

	.product-code,
	.search-code {
		margin-right: 20rpx;
	}
}

.product-footer {
	display: flex;
	justify-content: space-between;
	align-items: center;
	margin-top: 10rpx;
}

.price-info {
	display: flex;
	align-items: baseline;

	.price {
		font-size: 32rpx;
		color: #f56c6c;
		font-weight: bold;
	}

	.stock {
		margin-left: 20rpx;
		font-size: 24rpx;
		color: #909399;
	}
}

.product-status {
	display: flex;
	gap: 10rpx;

	.pin-badge,
	.status-badge {
		padding: 4rpx 12rpx;
		font-size: 22rpx;
		border-radius: 6rpx;
	}

	.pin-badge {
		background-color: #fef0f0;
		color: #f56c6c;
	}

	.status-on {
		background-color: #f0f9ff;
		color: #409eff;
	}

	.status-off {
		background-color: #f5f5f5;
		color: #909399;
	}
}

/* 操作按钮 */
.product-actions {
	display: flex;
	border-top: 1rpx solid #eee;
	padding: 20rpx;

	.action-btn {
		flex: 1;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		padding: 10rpx;
		font-size: 24rpx;
		color: #666;

		text {
			margin-top: 8rpx;
		}
	}
}

/* 空状态 */
.empty-state {
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	padding: 200rpx 0;

	.empty-image {
		width: 300rpx;
		height: 300rpx;
		margin-bottom: 40rpx;
	}

	.empty-text {
		font-size: 28rpx;
		color: #999;
		margin-bottom: 40rpx;
	}

	.empty-action {
		padding: 20rpx 60rpx;
		background-color: #3475f5;
		color: #fff;
		font-size: 28rpx;
		border-radius: 50rpx;
	}
}

/* 加载更多 */
.load-more,
.no-more {
	text-align: center;
	padding: 40rpx 0;
	font-size: 26rpx;
	color: #999;
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 12rpx;
}

/* 底部操作栏 */
.bottom-bar {
	display: flex;
	justify-content: space-between;
	align-items: center;
	background-color: #fff;
	padding: 20rpx 30rpx;
	border-top: 1rpx solid #eee;
	box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05);

	.stat-info {
		font-size: 26rpx;
		color: #666;
	}

	.action-buttons {
		display: flex;
		gap: 20rpx;

		.btn {
			display: flex;
			align-items: center;
			gap: 10rpx;
			padding: 18rpx 40rpx;
			border-radius: 50rpx;
			font-size: 28rpx;

			&.btn-primary {
				background-color: #3475f5;
				color: #fff;
			}
		}
	}
}
</style>
