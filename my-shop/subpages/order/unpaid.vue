<template>
  <scroll-view scroll-y class="order-list"
    :refresher-enabled="_refresherEnabled"
    <!-- #ifdef APP-PLUS -->
    :refresher-default-style="_appRefreshStyle"
    <!-- #endif -->
    :refresher-triggered="refreshTriggered"
    @refresherrefresh="onScrollViewRefresh">
    <!-- #ifdef APP-PLUS -->
    <view v-if="refreshTriggered" class="app-refresh-indicator">
      <view class="app-refresh-dot"></view>
      <view class="app-refresh-dot"></view>
      <view class="app-refresh-dot"></view>
    </view>
    <!-- #endif -->
    <view
      v-for="(order, index) in orderList"
      :key="order.id"
      class="order-item"
      @click="goToOrderDetail(order)"
    >
      <!-- 店铺信息 -->
      <view class="shop-header">
		<!-- 实物订单 收款码订单: 卖家头像+昵称，可跳转店铺 -->
		<template v-if="order.orderType === 1 || order.orderType === 9">
		  <view v-if="isSeller" class="shop-link">
		    <image v-if="order.buyerAvatar && order.buyerAvatar !== 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png'" class="shop-avatar" :src="order.buyerAvatar" mode="aspectFill"></image>
		    <view v-else class="shop-avatar-icon seller-avatar">
		      <text class="avatar-text">{{ getAvatarText(order.buyerName) }}</text>
		    </view>
		    <text class="shop-name-text">{{ order.buyerName }}</text>
		  </view>
		  <view v-else class="shop-link" @click.stop="goToShop(order)">
		    <image v-if="order.shopAvatar && order.shopAvatar !== 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png'" class="shop-avatar" :src="order.shopAvatar" mode="aspectFill"></image>
		    <view v-else class="shop-avatar-icon seller-avatar">
		      <text class="avatar-text">{{ getAvatarText(order.sellerName || '商') }}</text>
		    </view>
		    <text class="shop-name-text">{{ order.sellerName }}</text>
		  </view>
		</template>
        <!-- 会员订单 -->
        <template v-else-if="order.orderType === 2">
          <view class="shop-avatar-icon vip-avatar">
            <text class="avatar-text">V</text>
          </view>
          <text class="shop-name">会员订单</text>
        </template>
        <!-- 代理商订单 -->
        <template v-else-if="order.orderType === 3">
          <view class="shop-avatar-icon agent-avatar">
            <text class="avatar-text">代</text>
          </view>
          <text class="shop-name">代理商订单</text>
        </template>
        <!-- 其他类型 -->
        <template v-else>
          <image class="shop-avatar" src="https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png" mode="aspectFill"></image>
          <text class="shop-name">{{ order.sellerName || '商家' }}</text>
        </template>
        <text
          class="order-status"
          :style="{ background: statusBg[order.status] }"
          >{{ order.status }}</text
        >
      </view>

      <!-- 商品信息 -->
      <view class="product-item">
        <image :src="order.orderType === 9 ? '/static/qrcode.png' : orderPoster(order.productImage)" @error="onOrderPosterError(order.productImage)" class="product-image"></image>
        <view class="product-info">
          <text class="product-title">{{ order.productTitle }}</text>
          <text class="product-spec"
            >规格: {{ order.spec || order.color ? [order.spec, order.color].filter(Boolean).join(' ') : '默认规格' }}</text
          >
          <view class="product-price">
            <!-- ✅ P2推广应用: 使用$formatPrice统一价格格式 -->
            <text>{{ $formatPrice(order.price) }}</text>
            <text class="product-count">x{{ order.count }}</text>
          </view>
        </view>
      </view>

      <!-- 订单信息 -->
      <!-- <view class="order-info">
        <text>订单号: {{order.orderNo}}</text>
      </view> -->

      <!-- 订单总价 -->
      <view class="order-total">
        <text>共{{ order.count }}件商品 合计:</text>
        <!-- ✅ P2推广应用: 使用$formatPrice统一价格格式 -->
        <text class="total-price">{{ $formatPrice(order.totalPrice) }}</text>
      </view>

      <!-- 操作按钮 -->
      <view class="action-btns" @click.stop>
        <button
          v-if="!isSeller"
          class="btn ghost"
          @click="viewOrderDetail(order)"
        >
          订单详情
        </button>
        <button
          v-if="!isSeller"
          class="btn ghost"
          @click="cancelOrder(order)"
        >
          取消订单
        </button>
        <button
          class="btn primary"
          @click="payOrder(order)"
        >
          去付款
        </button>
      </view>
    </view>

    <!-- 空状态 -->
    <!-- ✅ P2推广应用: 使用EmptyState组件替换简单空状态提示 -->
    <EmptyState
      v-if="orderList.length === 0"
      icon-type="empty-coupon"
      text="暂无待付款订单"
      description="您的待付款订单会在这里显示"
      show-button
      button-text="去看看商品"
      @action="goShopping"
    />
  </scroll-view>
</template>

<script>
import orderPostersMixin from '@/utils/orderPosters.js';
import EmptyState from '@/subpages/order/components/EmptyState/EmptyState.vue';
import { imageUtil } from '@/utils/imageUtil.js';

export default {
  mixins: [orderPostersMixin],
  components: {
    EmptyState
  },
  props: {
    active: {
      type: Boolean,
      default: false
    }
  },
  data() {
    return {
      orderList: [],
      loading: false,
      page: 1,
      pageSize: 10,
      isProcessing: false,
    };
  },
  computed: {
    isSeller() {
      return this.$store.state.isSeller;
    },
    statusBg() {
      return {
        待付款: "#F1442F",
        待发货: "#3396F7",
        已发货: "#4FAE46",
        已完成: "#FC9900",
        已取消: "#BDBDBD",
      };
    }
  },
  mounted() {
    if (this.active) {
      this.loadOrders();
    }
  },
  watch: {
    active(val) {
      if (val) {
        this.page = 1;
        this.loadOrders();
      }
    }
  },
  methods: {
    getAvatarText(name) {
      if (!name) return '商';
      return String(name).substring(0, 1);
    },
    // 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
    async refreshData() {
      this.page = 1;
      return this.loadOrders();
    },
    async loadOrders() {
      if (this.loading) return;
      this.loading = true;

      try {
        const res = await this.$get('/order/list', {
          page: this.page,
          size: this.pageSize,
          queryType: this.isSeller ? 'seller' : 'buyer',
          orderStatus: 0  // 待付款状态
        });

        if (res.code === 200 && res.data) {
          const data = res.data;
          const formattedOrders = (data.items || data.records || []).map(order => {
            const firstItem = order.items && order.items.length > 0 ? order.items[0] : {};
            return {
              id: order.id,
              orderNo: order.orderNo,
              sellerId: order.sellerId,
              sellerName: order.sellerName || firstItem.sellerNickname || '商家',
              shopAvatar: imageUtil.getImageUrl(order.sellerAvatar || firstItem.sellerAvatar) || 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png',
              buyerName: order.userName || '未知用户',
              buyerAvatar: imageUtil.getImageUrl(order.userAvatar || firstItem.userAvatar) || 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png',
              productImage: this.getOrderProductImage(order, firstItem),
              productTitle: firstItem.productName || '商品',
              spec: firstItem.productSpec || '',
              color: '',
              price: firstItem.unitPrice || 0,
              count: firstItem.quantity || 1,
              totalPrice: order.totalAmount || 0,
              status: '待付款',
              createTime: order.createTime || '',
              orderStatus: order.orderStatus,
              orderType: order.orderType || 1
            };
          });
          this.orderList = formattedOrders;
        }
      } catch (err) {
        console.error('获取待付款订单失败:', err);
      } finally {
        this.loading = false;
      }
    },

    // 根据订单类型获取商品图片
    getOrderProductImage(order, firstItem) {
      const orderType = order.orderType || 1;
      if (orderType === 1) {
        return this.parseProductImage(firstItem.productImage);
      }
      const packageImg = firstItem.packageImage || order.packageImage || firstItem.productImage;
      if (packageImg) {
        return this.parseProductImage(packageImg);
      }
      if (orderType === 2 || orderType === 4 || orderType === 6) {
        return '/static/mine/vip-icon.png';
      }
      if (orderType === 3 || orderType === 5) {
        return '/static/mine/vip-icon.png';
      }
      return 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png';
    },

    parseProductImage(imageStr) {
      if (!imageStr) return 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png';
      try {
        if (imageStr.startsWith('[')) {
          const images = JSON.parse(imageStr);
          if (Array.isArray(images) && images.length > 0) {
            return imageUtil.getImageUrl(images[0]);
          }
          return 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png';
        }
        return imageUtil.getImageUrl(imageStr);
      } catch (e) {
        return imageUtil.getImageUrl(imageStr);
      }
    },

    payOrder(order) {
      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${order.orderNo}`,
      });
    },

    viewOrderDetail(order) {
      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${order.orderNo}`,
      });
    },

    // 点击订单卡片进入详情页
    goToOrderDetail(order) {
      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${order.orderNo}`,
      });
    },

    async cancelOrder(order) {
      if (this.isProcessing) return;
      this.isProcessing = true;

      uni.showModal({
        title: "取消订单",
        content: "确定要取消该订单吗？",
        success: async (res) => {
          if (res.confirm) {
            try {
              const result = await this.$post(`/order/cancel?orderNo=${order.orderNo}`);
              if (result.code === 200) {
                this.orderList = this.orderList.filter(item => item.id !== order.id);
                uni.showToast({ title: "取消成功", icon: "success" });
              } else {
                uni.showToast({ title: result.message || '取消失败', icon: 'none' });
              }
            } catch (err) {
              uni.showToast({ title: '操作失败', icon: 'none' });
            }
          }
        },
        complete: () => {
          this.isProcessing = false;
        }
      });
    },

    goShopping() {
      uni.switchTab({
        url: '/pages/index/index'
      });
    },
    // 跳转到卖家店铺
    goToShop(order) {
      if (order.sellerId) {
        uni.navigateTo({
          url: `/subpages/user/user?userId=${order.sellerId}`
        });
      }
    }
  },
};
</script>

<style lang="scss" scoped>
.order-list {
  height: 100%;

  .order-item {
    margin: 20rpx;
    padding: 20rpx;
    background-color: #fff;
    border-radius: 12rpx;

    .shop-header {
      display: flex;
      align-items: center;
      padding-bottom: 20rpx;
      border-bottom: 1rpx solid #f5f5f5;

      .shop-avatar {
        width: 50rpx;
        height: 50rpx;
        border-radius: 50%;
        margin-right: 15rpx;
        flex-shrink: 0;
      }

      .shop-avatar-default {
        width: 50rpx;
        height: 50rpx;
        border-radius: 50%;
        background: #f5f5f5;
        display: flex;
        align-items: center;
        justify-content: center;
        margin-right: 15rpx;
        flex-shrink: 0;
      }

      .shop-name {
        flex: 1;
        font-size: 28rpx;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
        margin-right: 16rpx;
      }

      .shop-link {
        display: flex;
        align-items: center;
        flex: 1;
        min-width: 0;
        gap: 8rpx;
      }

      .shop-name-text {
        font-size: 28rpx;
        color: #333;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
      }

      .shop-avatar-icon {
        width: 50rpx;
        height: 50rpx;
        border-radius: 50%;
        margin-right: 15rpx;
        flex-shrink: 0;
        display: flex;
        align-items: center;
        justify-content: center;

        .avatar-text {
          font-size: 22rpx;
          font-weight: bold;
          color: #fff;
        }
      }

      .seller-avatar {
        background: linear-gradient(135deg, #4A9FF5, #3576F5);
      }

      .vip-avatar {
        background: linear-gradient(135deg, #FFB800, #FF8C00);
      }

      .agent-avatar {
        background: linear-gradient(135deg, #6C5CE7, #A78BFA);
      }

      .order-status {
        color: #fff;
        padding: 5rpx 20rpx;
        border-radius: 30rpx;
        flex-shrink: 0;
        white-space: nowrap;
      }
    }

    .product-item {
      display: flex;
      padding: 20rpx 0;

      .product-image {
        width: 150rpx;
        height: 150rpx;
        border-radius: 8rpx;
        margin-right: 20rpx;
      }

      .product-info {
        flex: 1;
        display: flex;
        flex-direction: column;

        .product-title {
          font-size: 28rpx;
          line-height: 1.4;
          display: -webkit-box;
          -webkit-box-orient: vertical;
          -webkit-line-clamp: 2;
          overflow: hidden;
        }

        .product-spec {
          font-size: 24rpx;
          color: #999;
          margin: 10rpx 0;
        }

        .product-price {
          display: flex;
          justify-content: space-between;
          font-size: 28rpx;
          color: #ff5500;

          .product-count {
            color: #999;
          }
        }
      }
    }

    .order-info {
      padding: 15rpx 0;
      border-top: 1rpx solid #f5f5f5;
      border-bottom: 1rpx solid #f5f5f5;
      font-size: 26rpx;
      color: #666;
    }

    .order-total {
      text-align: right;
      padding: 15rpx 0;
      border-top: 1rpx solid #f5f5f5;
      font-size: 26rpx;

      .total-price {
        font-weight: bold;
        color: #ff5500;
        margin-left: 10rpx;
      }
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
    .order-actions {
      width: 100%;
      display: flex;
      justify-content: flex-end;
      padding-top: 20rpx;
      border-top: 1px solid #f5f5f5;
    }
  }

  .empty-state {
    display: flex;
    flex-direction: column;
    align-items: center;
    padding-top: 150rpx;

    .empty-img {
      width: 200rpx;
      height: 200rpx;
      opacity: 0.6;
    }

    .empty-text {
      font-size: 28rpx;
      color: #999;
      margin-top: 30rpx;
    }
  }
}
</style>
