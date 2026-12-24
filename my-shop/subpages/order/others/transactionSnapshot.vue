<template>
  <view class="snapshot-container">
    <!-- 顶部提示 -->
    <view class="tip-bar">
      <u-icon name="info-circle" size="28" color="#ff9900"></u-icon>
      <text class="tip-text">交易快照记录了下单时的商品信息，可作为交易争议的判断依据</text>
    </view>

    <!-- 加载中 -->
    <view v-if="loading" class="loading-wrap">
      <u-loading mode="circle"></u-loading>
      <text class="loading-text">加载中...</text>
    </view>

    <!-- 快照内容 -->
    <view v-else-if="orderData" class="snapshot-content">
      <!-- 订单基本信息 -->
      <view class="info-section">
        <view class="section-title">订单信息</view>
        <view class="info-row">
          <text class="info-label">订单编号</text>
          <text class="info-value">{{ orderData.orderNo }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">下单时间</text>
          <text class="info-value">{{ orderData.createTime }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">订单金额</text>
          <text class="info-value price">{{ $formatPrice(orderData.totalAmount) }}</text>
        </view>
      </view>

      <!-- 商品快照 -->
      <view class="info-section" v-for="(item, index) in orderData.items" :key="index">
        <view class="section-title">商品快照 {{ orderData.items.length > 1 ? (index + 1) : '' }}</view>

        <!-- 商品基本信息 -->
        <view class="goods-card">
          <image class="goods-image" :src="parseImage(item.productImage)" mode="aspectFill"></image>
          <view class="goods-info">
            <text class="goods-name">{{ item.productName || '未命名商品' }}</text>
            <text class="goods-spec">规格：{{ item.productSpec || '默认规格' }}</text>
            <view class="goods-price-row">
              <text class="goods-price">{{ $formatPrice(item.unitPrice) }}</text>
              <text class="goods-quantity">x{{ item.quantity }}</text>
            </view>
          </view>
        </view>

        <!-- 价格信息 -->
        <view class="info-row" v-if="item.originalPrice">
          <text class="info-label">商品原价</text>
          <text class="info-value">{{ $formatPrice(item.originalPrice) }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">成交单价</text>
          <text class="info-value">{{ $formatPrice(item.unitPrice) }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">购买数量</text>
          <text class="info-value">{{ item.quantity }}</text>
        </view>
        <view class="info-row">
          <text class="info-label">小计</text>
          <text class="info-value price">{{ $formatPrice(item.totalAmount) }}</text>
        </view>

        <!-- 商品描述 -->
        <view class="desc-section" v-if="item.productDesc">
          <view class="desc-title">商品描述</view>
          <view class="desc-content">{{ item.productDesc }}</view>
        </view>
      </view>

      <!-- 卖家信息 -->
      <view class="info-section" v-if="sellerInfo">
        <view class="section-title">卖家信息</view>
        <view class="seller-card">
          <image class="seller-avatar" :src="sellerInfo.avatar || '/static/default-avatar.png'" mode="aspectFill"></image>
          <view class="seller-info">
            <text class="seller-name">{{ sellerInfo.nickname || '卖家' }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 空状态 -->
    <view v-else class="empty-wrap">
      <text class="empty-text">暂无快照数据</text>
    </view>
  </view>
</template>

<script>
import { imageUtil } from '@/utils/imageUtil.js';

export default {
  data() {
    return {
      orderNo: '',
      orderData: null,
      loading: true
    };
  },

  computed: {
    sellerInfo() {
      if (this.orderData && this.orderData.items && this.orderData.items.length > 0) {
        const firstItem = this.orderData.items[0];
        if (firstItem.sellerId) {
          return {
            id: firstItem.sellerId,
            nickname: firstItem.sellerNickname,
            avatar: imageUtil.getImageUrl(firstItem.sellerAvatar) || '/static/default-avatar.png'
          };
        }
      }
      return null;
    }
  },

  onLoad(options) {
    if (options.orderNo) {
      this.orderNo = options.orderNo;
      this.loadSnapshot();
    } else {
      uni.showToast({
        title: '参数错误',
        icon: 'none'
      });
    }
  },

  methods: {
    async loadSnapshot() {
      try {
        this.loading = true;
        const res = await this.$get('/order/snapshot', { orderNo: this.orderNo });

        if (res.code === 200 && res.data) {
          this.orderData = res.data;
        } else {
          throw new Error(res.message || '获取快照失败');
        }
      } catch (error) {
        console.error('加载快照失败:', error);
        uni.showToast({
          title: error.message || '加载失败',
          icon: 'none'
        });
      } finally {
        this.loading = false;
      }
    },

    parseImage(imageStr) {
      if (!imageStr || imageStr === '[]' || imageStr === 'null') {
        return '/static/logo.jpg';
      }
      try {
        if (typeof imageStr === 'string' && imageStr.startsWith('[')) {
          const images = JSON.parse(imageStr);
          if (Array.isArray(images) && images.length > 0) {
            return imageUtil.getImageUrl(images[0]) || '/static/logo.jpg';
          }
        }
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      } catch (e) {
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      }
    }
  }
};
</script>

<style lang="scss" scoped>
.snapshot-container {
  min-height: 100vh;
  background-color: #f5f5f5;
  padding-bottom: 30rpx;
}

.tip-bar {
  display: flex;
  align-items: center;
  padding: 20rpx 30rpx;
  background-color: #fff8e6;

  .tip-text {
    flex: 1;
    font-size: 24rpx;
    color: #ff9900;
    margin-left: 16rpx;
    line-height: 1.5;
  }
}

.loading-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 100rpx 0;

  .loading-text {
    margin-top: 20rpx;
    font-size: 28rpx;
    color: #999;
  }
}

.empty-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 100rpx 0;

  .empty-text {
    font-size: 28rpx;
    color: #999;
  }
}

.info-section {
  margin: 20rpx;
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;

  .section-title {
    font-size: 30rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
    padding-bottom: 20rpx;
    border-bottom: 1rpx solid #f0f0f0;
  }
}

.info-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16rpx 0;

  .info-label {
    font-size: 28rpx;
    color: #666;
  }

  .info-value {
    font-size: 28rpx;
    color: #333;

    &.price {
      color: #ff5500;
      font-weight: bold;
    }
  }
}

.goods-card {
  display: flex;
  padding: 20rpx 0;
  border-bottom: 1rpx solid #f0f0f0;
  margin-bottom: 20rpx;

  .goods-image {
    width: 160rpx;
    height: 160rpx;
    border-radius: 12rpx;
    background-color: #f5f5f5;
  }

  .goods-info {
    flex: 1;
    margin-left: 20rpx;
    display: flex;
    flex-direction: column;
    justify-content: space-between;

    .goods-name {
      font-size: 28rpx;
      color: #333;
      line-height: 1.4;
      display: -webkit-box;
      -webkit-box-orient: vertical;
      -webkit-line-clamp: 2;
      overflow: hidden;
    }

    .goods-spec {
      font-size: 24rpx;
      color: #999;
      margin-top: 10rpx;
    }

    .goods-price-row {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-top: auto;

      .goods-price {
        font-size: 30rpx;
        color: #ff5500;
        font-weight: bold;
      }

      .goods-quantity {
        font-size: 26rpx;
        color: #999;
      }
    }
  }
}

.desc-section {
  margin-top: 20rpx;
  padding-top: 20rpx;
  border-top: 1rpx solid #f0f0f0;

  .desc-title {
    font-size: 26rpx;
    color: #666;
    margin-bottom: 16rpx;
  }

  .desc-content {
    font-size: 26rpx;
    color: #333;
    line-height: 1.6;
    background-color: #f9f9f9;
    padding: 20rpx;
    border-radius: 8rpx;
  }
}

.seller-card {
  display: flex;
  align-items: center;
  padding: 20rpx 0;

  .seller-avatar {
    width: 80rpx;
    height: 80rpx;
    border-radius: 50%;
    background-color: #f5f5f5;
  }

  .seller-info {
    margin-left: 20rpx;

    .seller-name {
      font-size: 28rpx;
      color: #333;
    }
  }
}
</style>
