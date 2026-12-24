<template>
  <scroll-view scroll-y class="container" :style="{ height: '100vh' }"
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

    <!-- 自定义导航栏 -->
    <view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px', height: navBarHeight + 'px' }">
      <u-icon name="arrow-left" size="44" @click="goBack" color="#000" />
      <text class="nav-title">{{ productId ? '商品交易用户' : '交易用户' }}</text>
      <view style="width: 44px;"></view>
    </view>

    <!-- 时间窗切换 -->
    <view class="date-tabs">
      <view
          :class="['date-tab', dateType === 'today' ? 'selected' : '']"
          @click="setDate('today')"
      >今天</view
      >
      <view
          :class="['date-tab', dateType === 'yesterday' ? 'selected' : '']"
          @click="setDate('yesterday')"
      >昨天</view
      >
      <view
          :class="['date-tab', dateType === 'week' ? 'selected' : '']"
          @click="setDate('week')"
      >近七天</view
      >
      <view
          :class="['date-tab', dateType === 'month' ? 'selected' : '']"
          @click="setDate('month')"
      >近30天</view
      >
    </view>

    <!-- 汇总 -->
    <view class="summary">
      <text class="summary-text">{{ summaryText }}</text>
    </view>

    <!-- 商品维度下钻时的商品信息（复用既有 summary 文案样式） -->
    <view class="summary" v-if="productId">
      <text class="summary-text">商品：{{ productName || ('#' + productId) }}</text>
      <text class="summary-text">时间范围：{{ dateLabel }}</text>
    </view>

    <!-- 列表 -->
    <view class="list" v-if="list.length > 0">
      <view class="item" v-for="(item, index) in list" :key="index">
        <view class="item-head">
          <image class="avatar" :src="item.avatar" mode="aspectFill"></image>
          <view class="head-info">
            <text class="nickname">{{ item.nickname }}</text>
            <text class="sub">成交 {{ item.orderCount }} 单 · 成交额 ¥{{ formatMoney(item.amount) }}</text>
          </view>
        </view>

        <!-- 商品维度：只展示该商品可归因的指标（售后退款/利润无 product_id 无法归因，不展示） -->
        <view class="tag-row" v-if="productId">
          <view class="tag">
            <text class="tag-label">成交订单</text>
            <text class="tag-value">{{ item.orderCount }}</text>
          </view>
          <view class="tag">
            <text class="tag-label">成交件数</text>
            <text class="tag-value">{{ item.quantity }}</text>
          </view>
          <view class="tag">
            <text class="tag-label">首次支付</text>
            <text class="tag-value">{{ item.firstPayTime || '-' }}</text>
          </view>
          <view class="tag">
            <text class="tag-label">最近支付</text>
            <text class="tag-value">{{ item.lastPayTime || '-' }}</text>
          </view>
        </view>

        <!-- 销售订单数 / 待发货 / 已发货 / 售后 -->
        <view class="tag-row" v-if="!productId">
          <view class="tag">
            <text class="tag-label">销售订单</text>
            <text class="tag-value">{{ item.orderCount }}</text>
          </view>
          <view class="tag">
            <text class="tag-label">待发货</text>
            <text class="tag-value">{{ item.pendingShipment }}</text>
          </view>
          <view class="tag">
            <text class="tag-label">已发货</text>
            <text class="tag-value">{{ item.shipped }}</text>
          </view>
          <view class="tag">
            <text class="tag-label">售后</text>
            <text class="tag-value">{{ item.afterSalesCount }}</text>
          </view>
        </view>

        <!-- 退款金额 / 利润（仅卖家全局口径展示） -->
        <view class="money-row" v-if="!productId">
          <view class="money-item">
            <text class="money-label">退款金额</text>
            <text class="money-value">{{ formatMoney(item.refundAmount) }} 元</text>
          </view>
          <view class="money-item">
            <text class="money-label">利润</text>
            <text class="money-value profit">{{ formatMoney(item.profit) }} 元</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 加载更多 -->
    <view class="load-more" v-if="list.length > 0">
      <text class="load-more-text">{{ loadingMore ? '加载中...' : (finished ? '没有更多了' : '上拉加载更多') }}</text>
    </view>

    <!-- 空态 -->
    <view class="state-box" v-if="list.length === 0 && !loading">
      <text class="state-text">{{ productId ? '该商品在该时间段暂无交易用户' : '该时间段暂无成交用户' }}</text>
    </view>
    <view class="state-box" v-if="list.length === 0 && loading">
      <text class="state-text">加载中...</text>
    </view>
  </scroll-view>
</template>

<script>
import { uploadUrl } from "@/utils/BaseUrl.js";
import { normalizeImageUrl } from "@/utils/imageUrl.js";

const PAGE_SIZE = 10;

export default {
  data() {
    return {
      dateType: "today",
      /** 商品维度下钻（需求13：热销商品 → 交易用户）；为空时是“我的全部交易用户” */
      productId: null,
      productName: "",
      list: [],
      total: 0,
      page: 1,
      size: PAGE_SIZE,
      loading: false,
      loadingMore: false,
      finished: false,
      statusBarHeight: 0,
      navBarHeight: 70,
      requestToken: 0
    };
  },
  computed: {
    summaryText() {
      return this.productId ? `该商品交易用户（去重买家数） ${this.total} 位` : `共 ${this.total} 位成交用户`;
    },
    dateLabel() {
      const labelMap = { today: '今天', yesterday: '昨天', week: '近七天', month: '近30天' };
      return labelMap[this.dateType] || this.dateType;
    }
  },
  onLoad(options) {
    const pid = options && (options.productId || options.product_id);
    const parsed = parseInt(pid, 10);
    this.productId = isNaN(parsed) || parsed <= 0 ? null : parsed;
    this.productName = this.decodeOption(options && (options.productName || options.product_name));
    this.applyDateType(options);
    this.setNavBarHeight();
    this.reload();
  },
  methods: {
    /** 导航参数解码：$safeNavigateTo 用 encodeURIComponent 拼接，部分端 onLoad 不回解，这里兜底 */
    decodeOption(value) {
      if (!value) return "";
      try {
        return decodeURIComponent(String(value));
      } catch (e) {
        return String(value);
      }
    },
    /**
     * 沿用来源页（经营统计 / 热销商品）已选的时间范围。
     * 否则本页固定从“今天”开始，与来源页当前窗口的汇总数不一致。
     */
    applyDateType(options) {
      const allowed = ["today", "yesterday", "week", "month"];
      const incoming = options && options.dateType ? String(options.dateType) : "";
      if (allowed.indexOf(incoming) !== -1) {
        this.dateType = incoming;
      }
    },
    setNavBarHeight() {
      const sys = uni.getSystemInfoSync();
      this.statusBarHeight = sys.statusBarHeight || 0;
      this.navBarHeight = this.statusBarHeight + 44;
    },
    setDate(type) {
      if (this.dateType === type) return;
      this.dateType = type;
      this.reload();
    },
    /** 下拉刷新入口（全局 mixin onScrollViewRefresh 调用） */
    refreshData() {
      return this.reload();
    },
    formatMoney(value) {
      const num = parseFloat(value);
      return (isNaN(num) ? 0 : num).toFixed(2);
    },
    resolveAvatar(raw) {
      return normalizeImageUrl(raw, uploadUrl) || "/static/avatar-default.png";
    },
    toNumber(value) {
      const num = parseInt(value, 10);
      return isNaN(num) ? 0 : num;
    },
    /** 重新加载第一页（切换时间窗 / 下拉刷新） */
    reload() {
      this.page = 1;
      this.finished = false;
      return this.fetchPage(true);
    },
    /** 上拉加载下一页 */
    loadMore() {
      if (this.loading || this.loadingMore || this.finished) return;
      this.page += 1;
      this.fetchPage(false);
    },
    async fetchPage(reset) {
      const token = ++this.requestToken;
      if (reset) {
        this.loading = true;
      } else {
        this.loadingMore = true;
      }
      try {
        const url = this.productId
          ? '/user/seller/hot-products/deal-users'
          : '/user/seller/deal-users';
        const params = {
          dateType: this.dateType,
          page: this.page,
          size: this.size
        };
        if (this.productId) {
          params.productId = this.productId;
        }
        const res = await this.$get(url, params, {
          showLoading: false
        });
        if (token !== this.requestToken) return;

        const payload = res && res.code === 200 && res.data ? res.data : null;
        const rows = payload && Array.isArray(payload.list) ? payload.list : [];
        const mapped = rows.map(item => this.mapItem(item));

        this.list = reset ? mapped : this.list.concat(mapped);
        this.total = payload ? this.toNumber(payload.total) : 0;
        this.finished = mapped.length < this.size;

        if (!reset && this.finished && this.page > 1) {
          // 下一页没有数据时回退页码，避免重复请求同一个空页
          this.page -= 1;
        }
      } catch (error) {
        console.error('加载交易用户失败:', error);
        if (token === this.requestToken) {
          if (reset) {
            this.list = [];
            this.total = 0;
          } else {
            this.page -= 1;
          }
          this.finished = reset;
        }
      } finally {
        if (token === this.requestToken) {
          this.loading = false;
          this.loadingMore = false;
        }
      }
    },
    mapItem(item) {
      return {
        userId: item.userId,
        nickname: item.nickname || '微信用户',
        avatar: this.resolveAvatar(item.avatarUrl),
        orderCount: this.toNumber(item.orderCount),
        amount: parseFloat(item.salesAmount) || 0,
        pendingShipment: this.toNumber(item.pendingShipment),
        shipped: this.toNumber(item.shipped),
        afterSalesCount: this.toNumber(item.afterSalesCount),
        refundAmount: parseFloat(item.refundAmount) || 0,
        profit: parseFloat(item.profit) || 0,
        // 商品维度（/user/seller/hot-products/deal-users）字段
        quantity: this.toNumber(item.salesQuantity),
        firstPayTime: item.firstPayTime || '',
        lastPayTime: item.lastPayTime || ''
      };
    },
    goBack() {
      uni.navigateBack();
    }
  }
};
</script>

<style scoped lang="scss">
.container {
  background-color: #f8f8f8;
  padding-bottom: 30rpx;
}

.custom-navbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  padding: 0 20rpx;
  position: sticky;
  top: 0;
  z-index: 99;
}

.nav-title {
  font-size: 34rpx;
  font-weight: bold;
  color: #333;
}

.date-tabs {
  display: flex;
  justify-content: space-around;
  margin: 30rpx 20rpx;
  align-items: center;
}

.date-tab {
  font-size: 26rpx;
  color: #999;
  padding: 10rpx 30rpx;
  border-radius: 30rpx;
  transition: all 0.3s;

  &.selected {
    color: #fff;
    background-color: #007aff;
    box-shadow: 0 4rpx 10rpx rgba(0, 122, 255, 0.3);
  }
}

.summary {
  padding: 0 30rpx;
  margin-bottom: 16rpx;
}

.summary-text {
  font-size: 24rpx;
  color: #999;
}

.list {
  padding: 0 20rpx;
}

.item {
  background: #fff;
  border-radius: 16rpx;
  padding: 24rpx;
  margin-bottom: 20rpx;
  box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.02);
}

.item-head {
  display: flex;
  align-items: center;
}

.avatar {
  width: 80rpx;
  height: 80rpx;
  border-radius: 50%;
  background-color: #f5f5f5;
  flex-shrink: 0;
}

.head-info {
  margin-left: 20rpx;
  flex: 1;
  overflow: hidden;
}

.nickname {
  font-size: 30rpx;
  color: #333;
  font-weight: 500;
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sub {
  font-size: 24rpx;
  color: #999;
  margin-top: 6rpx;
  display: block;
}

.tag-row {
  display: flex;
  justify-content: space-between;
  margin-top: 20rpx;
  padding-top: 20rpx;
  border-top: 1rpx solid #f5f5f5;
}

.tag {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.tag-label {
  font-size: 22rpx;
  color: #999;
}

.tag-value {
  font-size: 30rpx;
  color: #333;
  font-weight: bold;
  margin-top: 6rpx;
}

.money-row {
  display: flex;
  justify-content: space-between;
  margin-top: 20rpx;
}

.money-item {
  width: 48%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fafafa;
  border-radius: 12rpx;
  padding: 16rpx 20rpx;
  box-sizing: border-box;
}

.money-label {
  font-size: 24rpx;
  color: #999;
}

.money-value {
  font-size: 26rpx;
  color: #333;
  font-weight: 500;

  &.profit {
    color: #ff5000;
  }
}

.load-more {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20rpx 0 40rpx;
}

.load-more-text {
  font-size: 24rpx;
  color: #999;
}

.state-box {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 120rpx 0;
}

.state-text {
  font-size: 26rpx;
  color: #999;
}
</style>
