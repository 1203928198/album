<template>
	<view class="card-product-list" :class="{ 'card-product-list--large': isLargeMode }">
 		<view class="product-grid" :class="{ 'product-grid--large': isLargeMode }">
			<view 
				v-for="item in productList" 
				:key="item.id" 
				class="product-card"
				:class="{ 'product-card--large': isLargeMode }"
				@click="handleClick(item)"
			>
				<view class="card-image-wrapper" :class="{ 'card-image-wrapper--large': isLargeMode }">
					<image 
						class="card-image" 
						:src="getCoverUrl(item)" 
						mode="aspectFill"
					/>
					<view v-if="getImageCount(item) > 1" class="image-count">
						{{ getImageCount(item) }}
					</view>
					<view v-if="isVideoItem(item)" class="video-badge">
						<view class="play-icon"></view>
					</view>
					<view v-if="item.status === 2" class="status-overlay">
						<text class="status-text">已下架</text>
					</view>
					<!-- 图片上的标签 -->
					<view v-if="item.tags && item.tags.length > 0" class="card-tags-overlay">
						<text v-for="(tag, idx) in item.tags.slice(0, 2)" :key="idx" class="tag-overlay">{{ tag }}</text>
					</view>
				</view>
				<view class="card-content" :class="{ 'card-content--large': isLargeMode }">
					<view class="card-title" :class="{ 'card-title--large': isLargeMode }">{{ item.description || item.name || '' }}</view>
					<view class="card-footer" :class="{ 'card-footer--large': isLargeMode }">
						<view class="card-price" :class="{ 'card-price--large': isLargeMode }">
							<text class="price-symbol" :class="{ 'price-symbol--large': isLargeMode }">¥</text>
							<text class="price-value" :class="{ 'price-value--large': isLargeMode }">{{ getDisplayPrice(item) }}</text>
						</view>
						<view class="card-action" @click.stop="handleBuy(item)">
							<u-icon name="shopping-cart" size="28" color="#8bb2f5"></u-icon>
						</view>
					</view>
				</view>
			</view>
		</view>
		<view v-if="isLoading" class="loading-more">
			<u-loading mode="circle" size="32" color="#3475f5"></u-loading>
			<text class="loading-text">加载中...</text>
		</view>
		<view v-else-if="!hasMore && productList.length > 0" class="no-more">
			<text>没有更多商品了</text>
		</view>
		<view id="scroll-bottom-observer" class="scroll-bottom-observer"></view>
	</view>
</template>

<script>
import { normalizeImageUrl } from '@/utils/imageUrl.js';

export default {
	name: 'CardProductList',
	props: {
		productList: {
			type: Array,
			default: () => []
		},
		isLoading: {
			type: Boolean,
			default: false
		},
		hasMore: {
			type: Boolean,
			default: true
		},
		isMine: {
			type: Boolean,
			default: false
		},
		displayMode: {
			type: String,
			default: 'default'
		}
	},
	computed: {
		isLargeMode() {
			return this.displayMode === 'large';
		}
	},
	mounted() {
		this.initObserver();
	},
	beforeDestroy() {
		this.disconnectObserver();
	},
	watch: {
		productList() {
			this.$nextTick(() => {
				this.initObserver();
			});
		}
	},
	methods: {
		initObserver() {
			this.$nextTick(() => {
				this.disconnectObserver();
				const observer = uni.createIntersectionObserver(this).relativeToViewport({ bottom: 100 });
				observer.observe('#scroll-bottom-observer', (res) => {
					if (res && res.intersectionRatio > 0) {
						this.handleScrollToLower();
					}
				});
				this._bottomObserver = observer;
			});
		},
		disconnectObserver() {
			if (this._bottomObserver) {
				this._bottomObserver.disconnect();
				this._bottomObserver = null;
			}
		},
		handleScrollToLower() {
			console.log("handleScrollToLower", this.isLoading , this.hasMore)
			if (!this.isLoading && this.hasMore) {
				this.$emit('loadmore');
			}
		},
		getCoverUrl(item) {
			if (item.mainImage) {
				return normalizeImageUrl(item.mainImage, '750');
			}
			if (item.imageList && item.imageList.length > 0) {
				return normalizeImageUrl(item.imageList[0], '750');
			}
			if (item.detailList && item.detailList.length > 0) {
				return normalizeImageUrl(item.detailList[0], '750');
			}
			return '';
		},
		getImageCount(item) {
			if (item.images && item.images.length > 0) {
				return item.images.length;
			}
			return 0;
		},
		isVideoItem(item) {
			return item.type === 'video';
		},
		getDisplayPrice(item) {
			if (item.priceMin !== undefined && item.priceMin !== null) {
				return item.priceMin;
			}
			if (item.price !== undefined && item.price !== null) {
				return item.price;
			}
			return '0';
		},
		handleClick(item) {
			uni.navigateTo({
				url: `/subpages/productDetail/productDetail?id=${item.id}`
			});
		},
		handleBuy(item) {
			if (item.status === 2) return;
			uni.navigateTo({
				url: `/subpages/productDetail/productDetail?id=${item.id}`
			});
		}
	}
};
</script>

<style lang="scss" scoped>
.card-product-list {
	padding: 0 16rpx;
}

.product-grid {
	display: grid;
	grid-template-columns: repeat(2, 1fr);
	gap: 16rpx;
	padding: 16rpx 0;
}

.product-card {
	background: #fff;
	border-radius: 12rpx;
	overflow: hidden;
}

.card-image-wrapper {
	position: relative;
	width: 100%;
	padding-top: 100%;
	background: #f8f8f8;
}

.card-image {
	position: absolute;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
}

.image-count {
	position: absolute;
	top: 12rpx;
	right: 12rpx;
	background: rgba(0, 0, 0, 0.6);
	color: #fff;
	font-size: 22rpx;
	padding: 4rpx 12rpx;
	border-radius: 20rpx;
}

.video-badge {
	position: absolute;
	top: 50%;
	left: 50%;
	transform: translate(-50%, -50%);
	width: 80rpx;
	height: 80rpx;
	background: rgba(0, 0, 0, 0.6);
	border-radius: 50%;
	display: flex;
	align-items: center;
	justify-content: center;
}

.play-icon {
	width: 0;
	height: 0;
	border-left: 20rpx solid #fff;
	border-top: 14rpx solid transparent;
	border-bottom: 14rpx solid transparent;
	margin-left: 6rpx;
}

.status-overlay {
	position: absolute;
	top: 0;
	left: 0;
	right: 0;
	bottom: 0;
	background: rgba(0, 0, 0, 0.5);
	display: flex;
	align-items: center;
	justify-content: center;
}

.status-text {
	color: #fff;
	font-size: 28rpx;
}

.card-tags-overlay {
	position: absolute;
	bottom: 12rpx;
	left: 12rpx;
	display: flex;
	gap: 8rpx;
	flex-wrap: wrap;
}

.tag-overlay {
	font-size: 20rpx;
	color: #fff;
	background: rgba(255, 122, 122, 0.9);
	padding: 4rpx 12rpx;
	border-radius: 8rpx;
}

.card-content {
	padding: 12rpx;
}

.card-title {
	font-size: 24rpx;
	color: #333;
	line-height: 1.4;
	display: -webkit-box;
	-webkit-box-orient: vertical;
	-webkit-line-clamp: 2;
	overflow: hidden;
	margin-bottom: 8rpx;
	height: 67rpx;
}

.card-footer {
	display: flex;
	align-items: center;
	justify-content: space-between;
}

.card-price {
	display: flex;
	align-items: baseline;
}

.price-symbol {
	font-size: 22rpx;
	color: #ff7a7a;
	font-weight: 600;
}

.price-value {
	font-size: 32rpx;
	color: #ff7a7a;
	font-weight: 600;
}

.card-action {
	width: 48rpx;
	height: 48rpx;
	background: #fff;
	border-radius: 50%;
	display: flex;
	align-items: center;
	justify-content: center;
	border: 1rpx solid #e8e8e8;
}

.loading-more {
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 12rpx;
	padding: 30rpx 0;
}

.loading-text {
	font-size: 26rpx;
	color: #999;
}

.no-more {
	text-align: center;
	padding: 30rpx 0;
	font-size: 26rpx;
	color: #999;
}
.no-more {
	text-align: center;
	padding: 30rpx 0;
	font-size: 24rpx;
	color: #ccc;
}

.scroll-bottom-observer {
	height: 1px;
	width: 100%;
}

/* 大图模式 */
.product-grid--large {
	grid-template-columns: 1fr;
	gap: 20rpx;
}

.product-card--large {
	border-radius: 16rpx;
}

.card-image-wrapper--large {
	padding-top: 100%;
}

.card-content--large {
	padding: 20rpx 24rpx;
}

.card-title--large {
	font-size: 28rpx;
	height: auto;
	-webkit-line-clamp: 2;
	margin-bottom: 16rpx;
}

.price-symbol--large {
	font-size: 26rpx;
}

.price-value--large {
	font-size: 36rpx;
}

.card-footer--large {
	padding-top: 8rpx;
}
</style>