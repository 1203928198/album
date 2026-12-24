<template>
  <view class="order-card">
    <view class="shop-header1">
      <text class="shop-name"><text>订单号: {{ order.orderNo }}</text></text>
      <text class="order-status" :style="{ background: statusBg[order.status] || '#ccc' }">{{ displayStatus }}</text>
    </view>

    <view class="product-box">
      <image :src="orderPoster(order.productImage)" @error="onOrderPosterError(order.productImage)" class="product-img"></image>
      <view class="product-detail">
        <text class="product-title">{{ order.productTitle }}</text>
        <text class="product-spec">规格: {{ order.spec || order.color ? [order.spec, order.color].filter(Boolean).join(' ') : '默认规格' }}</text>
        <view class="price-line">
          <!-- ✅ P2-ORDER-1修复: 使用$formatPrice统一价格格式 -->
          <text class="price">{{ $formatPrice(order.price) }}</text>
          <text class="quantity">x{{ order.count }}</text>
        </view>
      </view>
    </view>

    <view class="total-line">
      <text>共{{ order.count }}件商品 合计:</text>
      <!-- ✅ P2-ORDER-1修复: 使用$formatPrice统一价格格式 -->
      <text class="total-price">{{ $formatPrice(order.totalPrice) }}</text>
    </view>

    <view class="action-btns">
      <button v-if="order.status === '待付款' && !isSeller" class="btn ghost" @click="$emit('cancel', order)">取消订单</button>
      <button v-if="order.status === '待付款' && !isSeller" class="btn primary" @click="$emit('pay', order)">去付款</button>

      <button v-if="order.status === '待发货' && !isSeller" class="btn default" @click="$emit('refund', order)">申请退款</button>
      <button v-if="order.status === '待发货' && isSeller" class="btn primary" @click="$emit('ship', order)">去发货</button>

      <button v-if="(order.status === '已发货' || order.status === '待收货') && !isSeller" class="btn ghost" @click="$emit('logistics', order)">查看物流</button>
      <button v-if="(order.status === '已发货' || order.status === '待收货') && !isSeller" class="btn primary" @click="$emit('confirm', order)">确认收货</button>

      <button v-if="order.status === '已完成' && !isSeller" class="btn ghost" @click="$emit('detail', order)">订单详情</button>
      <button v-if="order.status === '已完成' && !isSeller && (!order.orderType || order.orderType === 1)" class="btn primary" @click="$emit('buyAgain', order)">再次购买</button>

      <button v-if="order.status === '已取消'" class="btn ghost" @click="$emit('delete', order)">删除订单</button>
    </view>
  </view>
</template>

<script>
import orderPostersMixin from '@/utils/orderPosters.js';
export default {
  mixins: [orderPostersMixin],
  name: 'OrderCard',
  props: {
    order: { type: Object, required: true },
    isSeller: { type: Boolean, default: false },
  },
  computed: {
    statusBg() {
      return {
        待付款: '#F1442F',
        待发货: '#3396F7',
        已发货: '#4FAE46',
        待收货: '#4FAE46',
        已完成: '#FC9900',
        已取消: '#F5F5F5',
        退款中: '#FFB020',
        '退货中': '#FF6B35',
        '退货中(待寄出)': '#FF6B35',
        '买家已退货': '#4CAF50',
        '退货退款中': '#FF6B35',
        '退货完成': '#4CAF50',
        '退款申请中': '#FF9800',
        '退货申请中': '#FF6B35',
        '已退款': '#4CAF50',
        '平台介入中': '#9C27B0',
        '平台判决中': '#9C27B0',
        '平台判决完成': '#673AB7',
        '交易关闭': '#607D8B',
        '超时取消': '#BDBDBD',
        '部分退款': '#FF6B35'
      };
    },
    displayStatus() {
      return this.order.status === '已发货' ? '待收货' : this.order.status;
    }
  }
}
</script>

<style lang="scss" scoped>
.shop-header1 {
  display: flex;
  align-items: center;
  padding-bottom: 20rpx;
  border-bottom: 1rpx solid #f5f5f5;
  margin-bottom: 20rpx;
  padding: 0.3rem 1rem;
}
.shop-name {
  flex: 1;
  font-size: 28rpx;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-right: 16rpx;
}
.order-card {
  background-color: #fff;
  border-radius: 16rpx;
  margin-bottom: 20rpx;
  overflow: hidden;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
}
.order-status {
  color: #fff;
  padding: 5rpx 20rpx;
  border-radius: 30rpx;
  flex-shrink: 0;
  white-space: nowrap;
}
.product-box {
  display: flex;
  padding: 24rpx;
  .product-img {
    width: 160rpx;
    height: 160rpx;
    border-radius: 8rpx;
    margin-right: 20rpx;
  }
  .product-detail {
    flex: 1;
    display: flex;
    flex-direction: column;
    .product-title {
      font-size: 28rpx;
      color: #333;
      line-height: 1.4;
      display: -webkit-box;
      -webkit-box-orient: vertical;
      -webkit-line-clamp: 2;
      overflow: hidden;
    }
    .product-spec {
      font-size: 24rpx;
      color: #999;
      margin: 12rpx 0;
    }
    .price-line {
      display: flex;
      justify-content: space-between;
      align-items: center;
      .price { font-size: 28rpx; color: #ff5b57; font-weight: bold; }
      .quantity { font-size: 24rpx; color: #999; }
    }
  }
}
.total-line {
  text-align: right;
  padding: 0 24rpx 24rpx;
  font-size: 26rpx;
  color: #666;
  .total-price { color: #ff5b57; font-weight: bold; margin-left: 10rpx; }
}
.action-btns {
  display: flex;
  justify-content: flex-end;
  border-top: 1rpx solid #f5f5f5;
  padding: 20rpx 24rpx;
  gap: 16rpx;
  .btn {
    margin: 0;
    height: 60rpx;
    line-height: 58rpx;
    padding: 0 28rpx;
    border-radius: 30rpx;
    font-size: 26rpx;
    white-space: nowrap;
    box-sizing: border-box;
    &.primary {
      background: linear-gradient(135deg, #ff9500, #ff6700);
      color: #fff;
      border: none;
    }
    &.default {
      background: #fff;
      color: #ff6700;
      border: 1rpx solid #ff6700;
    }
    &.ghost {
      background: #fff;
      color: #666;
      border: 1rpx solid #dcdee0;
    }
  }
}
</style>


