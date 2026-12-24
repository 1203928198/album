<template>
	<scroll-view scroll-y class="container feedback-management" :style="{ height: '100vh' }"
		:refresher-enabled="_refresherEnabled"
		<!-- #ifdef APP-PLUS -->
		:refresher-default-style="_appRefreshStyle"
		<!-- #endif -->
		:refresher-triggered="refreshTriggered"
		@refresherrefresh="onScrollViewRefresh"
		@scrolltolower="loadMore">
	<!-- #ifdef APP-PLUS -->
	<view v-if="refreshTriggered" class="app-refresh-indicator">
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
	</view>
	<!-- #endif -->
		<view class="feedback-page-heading">已下架商品 · 回收站</view>
		<view class="group-list">
			<view v-for="(group, groupIndex) in groupedProducts" :key="group.id || groupIndex" class="group">
				<view class="product-row">
					<u-checkbox class="select-checkbox" :value="group.isChecked"
						@click.stop="toggleSelect(groupIndex)"></u-checkbox>
					<view class="product-item" @click="gotoShopDetail(group)">
						<view class="product-header">
							<view class="product-title">{{ getProductDisplayName(group) }}</view>
							<text class="product-time">{{ group.timeLabel }}</text>
						</view>
						<ImageCardComponent
							v-if="group.imageList"
							:dataList="praseImageListToObjList(group.imageList)"
						></ImageCardComponent>
						<view class="product-actions">
							<text class="action" @click.stop="handleEdit(group)">编辑</text>
							<text class="action" @click.stop="handleDelete(group, groupIndex)">删除</text>
							<text class="action" @click.stop="handlePublish(group, groupIndex)">上架</text>
						</view>
					</view>
				</view>
			</view>
			<view v-if="loading && groupedProducts.length" class="load-more">加载中...</view>
			<view v-else-if="!hasMore && groupedProducts.length" class="load-more">没有更多了</view>
		</view>

		<!-- 空状态 -->
		<view class="empty-state" v-if="groupedProducts.length === 0 && !loading">
			<!-- <image src="/static/empty-box.png" class="empty-icon" /> -->
			<text class="empty-text">回收站空空如也</text>
		</view>

		<!-- 底部操作栏 -->
		<view class="page-footer" v-if="groupedProducts.length > 0">
			<view @click="toggleSelectAll">
				<u-checkbox :value="isCheckedAll">
					全选 ({{ checkedLength }})
				</u-checkbox>
			</view>
			<view class="right" style="display: flex; align-items: center; gap: 20rpx">
				<u-button plain style="flex: 1" :disabled="!checkedLength" @click="handleBatchDelete">
					批量删除
				</u-button>
				<u-button style="flex: 1" type="primary" :disabled="!checkedLength" @click="handleBatchPublish">
					批量上架
				</u-button>
			</view>
		</view>
	</scroll-view>
</template>

<script>
import {
	uploadUrl
} from '@/utils/BaseUrl';
import {
	parseSpec
} from '@/utils/validate.js'
import ImageCardComponent from '@/subpages/shop/batchShare/ImageCardComponent.vue';
import {
	praseImageListToObjList as parseImageList,
} from '@/components/PosterCanvas/services';
const RECYCLE_CACHE_KEY = 'shop_recycle_list_cache';
export default {
	components: {
		ImageCardComponent
	},
	data() {
		return {
			userId: null,
			groupedProducts: [],
			loading: false,
			uploadsrc: uploadUrl,
			page: 1,
			pageSize: 20,
			hasMore: true
		};
	},
	computed: {
		isCheckedAll() {
			return this.groupedProducts.length > 0 &&
				this.groupedProducts.every(item => item.isChecked);
		},
		checkedProducts() {
			return this.groupedProducts.filter(item => item.isChecked);
		},
		checkedLength() {
			return this.checkedProducts.length;
		},
		// 获取所有选中的商品ID
		checkedProductIds() {
			return this.checkedProducts.map(item => item.id).filter(id => id);
		}
	},
	onLoad() {
		this.userId = uni.getStorageSync('id');
		this.hydrateFromCache();
	},
	onShow() {
		this.loadRecycleProducts(true);
	},
	methods: {
		gotoShopDetail(item) {
			uni.navigateTo({
				url: `/subpages/shop/productDetail/productDetail?id=${item.id}`,
			});
		},

		parseSpecList(specList) {
			return parseSpec(specList)
		},
		praseImageListToObjList(listStr) {
			return parseImageList(listStr, true);
		},
		hydrateFromCache() {
			try {
				const cached = uni.getStorageSync(RECYCLE_CACHE_KEY);
				if (Array.isArray(cached) && cached.length) {
					this.groupedProducts = cached.map(product => ({
						...product,
						isChecked: false,
						timeLabel: this.formatDate(product.updateTime || product.createTime)
					}));
				}
			} catch (e) {}
		},
		writeCache(list) {
			try {
				uni.setStorageSync(RECYCLE_CACHE_KEY, (list || []).slice(0, 40));
			} catch (e) {}
		},
		async refreshData() {
			this.page = 1;
			this.hasMore = true;
			return this.loadRecycleProducts(true);
		},
		loadMore() {
			if (!this.hasMore || this.loading) return;
			this.page += 1;
			this.loadRecycleProducts(false);
		},
		async loadRecycleProducts(reset) {
			if (this.loading) return;
			const isReset = reset !== false;
			if (isReset) {
				this.page = 1;
				this.hasMore = true;
			}

			this.loading = true;
			try {
				const data = await this.$get('/product/my/recycle', {
					page: this.page,
					size: this.pageSize
				}, {
					showLoading: false,
				});

				if (data.success || data.code === 200) {
					const products = data.data || [];
					const mapped = products.map(product => ({
						isChecked: false,
						timeLabel: this.formatDate(product.updateTime || product.createTime),
						...product
					}));
					this.groupedProducts = isReset ? mapped : this.groupedProducts.concat(mapped);
					this.hasMore = products.length >= this.pageSize;
					if (isReset) this.writeCache(mapped);
				} else {
					uni.showToast({
						title: data.message || '加载失败',
						icon: 'none'
					});
				}
			} catch (error) {
				console.error('加载回收站商品失败:', error);
				uni.showToast({
					title: '网络错误',
					icon: 'none'
				});
			} finally {
				this.loading = false;
			}
		},

		getProductDisplayName(product) {
			return product?.name || product?.description || '该商品';
		},

		isApiSuccess(result) {
			if (!result) return false;
			if (result.success === true) return true;
			if (result.success === false) return false;
			return result.code === 200;
		},

		getPublishInvalidFields(product) {
			const invalidFields = [];
			if (!product?.description || !String(product.description).trim()) invalidFields.push('商品描述');
			if (product?.priceNum === null || product?.priceNum === undefined) invalidFields.push('售价');
			if (product?.priceNum !== null && product?.priceNum !== undefined) {
				try {
					const priceNum = Number(product.priceNum);
					if (Number.isNaN(priceNum) || priceNum < 0) invalidFields.push('售价');
				} catch (e) {
					invalidFields.push('售价');
				}
			}
			return invalidFields;
		},

		// 格式化日期
		formatDate(dateStr) {
			if (!dateStr) return '今天';
			try {
				const date = new Date(dateStr);
				const now = new Date();
				const diff = Math.floor((now - date) / (1000 * 60 * 60 * 24));

				if (diff === 0) return '今天';
				if (diff === 1) return '昨天';
				return `${diff}天前`;
			} catch (e) {
				return '今天';
			}
		},

		// 切换单个选中
		toggleSelect(index) {
			if (index >= 0 && index < this.groupedProducts.length) {
				this.groupedProducts[index].isChecked = !this.groupedProducts[index].isChecked;
				this.$forceUpdate();
			}
		},

		// 切换全选
		toggleSelectAll() {
			const newState = !this.isCheckedAll;
			this.groupedProducts.forEach(group => {
				group.isChecked = newState;
			});
			this.$forceUpdate();
		},

		// 单个商品编辑
		handleEdit(product) {
			uni.navigateTo({
				url: `/subpages/shop/addProduct/addProduct?id=${product.id}&mode=edit`,
			});
		},

		// 单个商品删除
		async handleDelete(product, groupIndex) {
			try {
				const productName = this.getProductDisplayName(product);
				const confirm = await new Promise((resolve) => {
					uni.showModal({
						title: "提示",
						content: `确定要永久删除商品“${productName}”吗？\n删除后将无法恢复！`,
						confirmText: "永久删除",
						confirmColor: "#ff4444",
						success: (res) => resolve(res.confirm)
					});
				});

				if (!confirm) return;

				uni.showLoading({
					title: '删除中...',
					mask: true
				});

				const response = await this.$post(`/product/delete/${product.id}`, {}, {
					showLoading: false,
				});

				uni.hideLoading();

				if (this.isApiSuccess(response)) {
					uni.showToast({
						title: response.message || '删除成功',
						icon: 'success',
						duration: 2000
					});

					// 从列表中移除
					this.removeProduct(product.id, groupIndex);

					// 发送刷新事件
					uni.$emit('product-list-refresh');

				} else {
					uni.showToast({
						title: response.message || '删除失败',
						icon: 'none',
						duration: 3000
					});
				}
			} catch (error) {
				uni.hideLoading();
				console.error('删除商品失败:', error);
				uni.showToast({
					title: '删除失败',
					icon: 'none',
					duration: 3000
				});
			}
		},

		// 单个商品上架
		async handlePublish(product, groupIndex) {
			try {
				const invalidFields = this.getPublishInvalidFields(product);
				console.log(product)
				console.log(invalidFields)
				// if (invalidFields.length) {
				// 	const shouldEdit = await new Promise((resolve) => {
				// 		uni.showModal({
				// 			title: '商品信息不完整',
				// 			content: `该商品缺少：${invalidFields.join('、')}。\n请先编辑补全后再上架。`,
				// 			confirmText: '去编辑',
				// 			success: (res) => resolve(res.confirm)
				// 		});
				// 	});

				// 	if (shouldEdit) {
				// 		this.handleEdit(product);
				// 	}
				// 	return;
				// }

				const productName = this.getProductDisplayName(product);
				const confirm = await new Promise((resolve) => {
					uni.showModal({
						title: "提示",
						content: `确定要上架商品“${productName}”吗？`,
						success: (res) => resolve(res.confirm)
					});
				});

				if (!confirm) return;

				uni.showLoading({
					title: '上架中...',
					mask: true
				});

				const response = await this.$post(`/product/${product.id}/publish`, {}, {
					showLoading: false,
				});

				uni.hideLoading();

				if (this.isApiSuccess(response)) {
					uni.showToast({
						title: response.message || '上架成功',
						icon: 'success',
						duration: 2000
					});

					// 从回收站移除
					this.removeProduct(product.id, groupIndex);

					// 发送刷新事件
					uni.$emit('product-list-refresh');

				} else {
					uni.showToast({
						title: response.message || '上架失败',
						icon: 'none',
						duration: 3000
					});
				}
			} catch (error) {
				uni.hideLoading();
				console.error('上架商品失败:', error);
				const message = error?.message || error?.data?.message || '上架失败';
				uni.showToast({
					title: message,
					icon: 'none',
					duration: 3000
				});
			}
		},

		// 从列表中移除商品
		removeProduct(productId, groupIndex) {
			if (groupIndex >= 0 && groupIndex < this.groupedProducts.length) {
				this.groupedProducts.splice(groupIndex, 1);
			}
		},

		// 批量删除
		async handleBatchDelete() {
			console.log('this.checkedProductIds', this.checkedProductIds)
			if (this.checkedProductIds.length == 0) return;

			try {
				const confirm = await new Promise((resolve) => {
					uni.showModal({
						title: "批量删除",
						content: `确定要永久删除选中的 ${this.checkedProductIds.length} 个商品吗？\n删除后将无法恢复！`,
						confirmText: "永久删除",
						confirmColor: "#ff4444",
						success: (res) => resolve(res.confirm)
					});
				});

				if (!confirm) return;

				uni.showLoading({
					title: '批量删除中...',
					mask: true
				});

				const params = {
					productIds: this.checkedProductIds
				};

				const response = await this.$post('/product/batch/delete', params, {
					showLoading: false,
				});

				uni.hideLoading();

				if (this.isApiSuccess(response)) {
					const successCount = response.data?.successCount || 0;

					uni.showToast({
						title: response.message || `成功删除${successCount}个商品`,
						icon: 'success',
						duration: 2000
					});

					// 重新加载数据
					this.loadRecycleProducts(true);

					// 发送刷新事件
					uni.$emit('product-list-refresh');

				} else {
					uni.showToast({
						title: response.message || '批量删除失败',
						icon: 'none',
						duration: 3000
					});
				}
			} catch (error) {
				uni.hideLoading();
				console.error('批量删除失败:', error);
				uni.showToast({
					title: '批量删除失败',
					icon: 'none',
					duration: 3000
				});
			}
		},

		// 批量上架
		async handleBatchPublish() {
			if (this.checkedProductIds.length === 0) return;

			try {
				const invalidProducts = (this.checkedProducts || []).filter((p) => this.getPublishInvalidFields(p).length > 0);
				if (invalidProducts.length) {
					const firstInvalid = invalidProducts[0];
					const fields = this.getPublishInvalidFields(firstInvalid);
					const shouldEdit = await new Promise((resolve) => {
						uni.showModal({
							title: '无法批量上架',
							content: `选中商品中有 ${invalidProducts.length} 个信息不完整。\n示例缺少：${fields.join('、')}。\n请先编辑补全后再上架。`,
							confirmText: '去编辑',
							success: (res) => resolve(res.confirm)
						});
					});
					if (shouldEdit) {
						this.handleEdit(firstInvalid);
					}
					return;
				}

				const confirm = await new Promise((resolve) => {
					uni.showModal({
						title: "批量上架",
						content: `确定要上架选中的 ${this.checkedProductIds.length} 个商品吗？`,
						success: (res) => resolve(res.confirm)
					});
				});

				if (!confirm) return;

				uni.showLoading({
					title: '批量上架中...',
					mask: true
				});

				const params = {
					productIds: this.checkedProductIds
				};

				const response = await this.$post('/product/batch/publish', params, {
					showLoading: false,
				});

				uni.hideLoading();

				if (this.isApiSuccess(response)) {
					const successCount = response.data?.successCount || 0;

					uni.showToast({
						title: response.message || `成功上架${successCount}个商品`,
						icon: 'success',
						duration: 2000
					});

					// 重新加载数据
					this.loadRecycleProducts(true);

					// 发送刷新事件
					uni.$emit('product-list-refresh');

				} else {
					uni.showToast({
						title: response.message || '批量上架失败',
						icon: 'none',
						duration: 3000
					});
				}
			} catch (error) {
				uni.hideLoading();
				console.error('批量上架失败:', error);
				uni.showToast({
					title: '批量上架失败',
					icon: 'none',
					duration: 3000
				});
			}
		}
	}
};
</script>

<style lang="scss" scoped>

.container {
	background: #fff;
	height: 100vh;
	// #ifdef H5
	height: calc(100vh - 44px);
	// #endif
}

.group-list {
	padding: 20rpx 24rpx;
	padding-bottom: 160rpx;

	.group {
		margin-bottom: 8rpx;
		padding-bottom: 20rpx;
		border-bottom: 1rpx solid #f0f0f0;

		.product-row {
			display: flex;
			flex-direction: row;
			align-items: flex-start;
			gap: 16rpx;

			.select-checkbox {
				margin-top: 8rpx;
				flex: 0 0 auto;
			}

			.product-item {
				flex: 1;
				min-width: 0;
			}

			.product-header {
				display: flex;
				align-items: flex-start;
				justify-content: space-between;
				gap: 16rpx;
			}

			.product-title {
				flex: 1;
				font-size: 28rpx;
				color: #222;
				line-height: 40rpx;
				display: -webkit-box;
				-webkit-box-orient: vertical;
				-webkit-line-clamp: 2;
				overflow: hidden;
			}

			.product-time {
				flex-shrink: 0;
				font-size: 22rpx;
				color: #999;
			}

			.product-actions {
				display: flex;
				gap: 28rpx;
				margin-top: 16rpx;

				.action {
					color: #267aff;
					font-size: 24rpx;
				}
			}
		}
	}
}

.load-more {
	padding: 20rpx 0 10rpx;
	text-align: center;
	font-size: 24rpx;
	color: #999;
}

/* 空状态样式 */
.empty-state {
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	padding: 100rpx 0;
	flex: 1;

	.empty-icon {
		width: 200rpx;
		height: 200rpx;
		margin-bottom: 30rpx;
		opacity: 0.5;
	}

	.empty-text {
		font-size: 28rpx;
		color: #999;
	}
}

/* 底部操作栏样式 */
.page-footer {
	position: fixed;
	bottom: 0;
	left: 0;
	right: 0;
	height: calc(110rpx + env(safe-area-inset-bottom));
	padding: 0 20rpx env(safe-area-inset-bottom);
	border-top: 1px solid #ccc;
	display: flex;
	justify-content: space-between;
	align-items: center;
	background: #fff;
	z-index: 100;
}

.group>hr {
	display: none;
}

@import "@/style/product-management.scss";
</style>
