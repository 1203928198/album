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
      <text class="nav-title">热销商品</text>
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

    <!-- 排序切换（复用时间窗 tab 样式，输出后端排序白名单值） -->
    <view class="date-tabs sort-tabs">
      <view
          v-for="opt in sortOptions"
          :key="opt.value"
          :class="['date-tab', sortBy === opt.value ? 'selected' : '']"
          @click="setSort(opt.value)"
      >{{ opt.label }}</view
      >
    </view>

    <!-- 汇总：总数取后端窗口内去重商品数；金额只统计“已加载”的页，故单独标注口径 -->
    <view class="summary">
      <text class="summary-text">共 {{ total }} 款商品（已加载 {{ list.length }} 款）</text>
      <text class="summary-text">已加载商品成交额 ¥{{ formatMoney(totalAmount) }}（不含运费）</text>
    </view>

    <!-- 列表 -->
    <view class="list" v-if="list.length > 0">
      <view class="item" v-for="(item, index) in list" :key="item.productId || index" @click="goDetail(item)">
        <image class="thumb" :src="item.image" mode="aspectFill"></image>
        <view class="item-main">
          <text class="item-name">{{ item.name }}</text>
          <text class="item-spec">{{ item.spec }}</text>
          <view class="item-bottom">
            <text class="item-qty">成交 {{ item.quantity }} 件</text>
            <text class="item-amount">¥{{ formatMoney(item.amount) }}</text>
          </view>
          <view class="item-actions">
            <text class="item-action" @click.stop="goDealUsers(item)">交易用户</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 上拉加载更多 -->
    <view class="load-more" v-if="list.length > 0">
      <text class="load-more-text">{{ loadingMore ? '加载中...' : (finished ? '没有更多了' : '上拉加载更多') }}</text>
    </view>

    <!-- 空/加载态 -->
    <view class="state-box" v-if="list.length === 0">
      <text class="state-text">{{ loading ? '加载中...' : '该时间段暂无成交商品' }}</text>
    </view>
  </scroll-view>
</template>

<script>
import { uploadUrl } from "@/utils/BaseUrl.js";
import { normalizeImageUrl, getListThumbUrl } from "@/utils/imageUrl.js";

const PAGE_SIZE = 10;

export default {
  data() {
    return {
      dateType: "today",
      sortBy: "salesAmount",
      sortOptions: [
        { label: "按成交额", value: "salesAmount" },
        { label: "按销量", value: "salesQuantity" },
        { label: "按订单数", value: "orderCount" }
      ],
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
    totalAmount() {
      return this.list.reduce((sum, item) => sum + (Number(item.amount) || 0), 0);
    }
  },
  onLoad(options) {
    this.setNavBarHeight();
    this.applyDateType(options);
    this.reload();
  },
  methods: {
    setNavBarHeight() {
      const sys = uni.getSystemInfoSync();
      this.statusBarHeight = sys.statusBarHeight || 0;
      this.navBarHeight = this.statusBarHeight + 44;
    },
    /**
     * 从「更多数据（经营统计）」进入时沿用已选时间范围。
     * 否则明细页固定回落到“今天”，会和经营统计页当前窗口的数字对不上。
     */
    applyDateType(options) {
      const allowed = ["today", "yesterday", "week", "month"];
      const incoming = options && options.dateType ? String(options.dateType) : "";
      if (allowed.indexOf(incoming) !== -1) {
        this.dateType = incoming;
      }
    },
    setDate(type) {
      if (this.dateType === type) return;
      this.dateType = type;
      this.reload();
    },
    setSort(value) {
      if (this.sortBy === value) return;
      this.sortBy = value;
      this.reload();
    },
    /** 下拉刷新入口（全局 mixin onScrollViewRefresh 调用） */
    refreshData() {
      return this.reload();
    },
    /** 重新加载第一页（切换时间窗/排序/下拉刷新） */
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
    formatMoney(value) {
      const num = parseFloat(value);
      return (isNaN(num) ? 0 : num).toFixed(2);
    },
    /** 图片：后端已按 image_list 首图 / cover / 订单快照优先级返回，这里补全域名 + 缩略图 */
    resolveImage(raw) {
      const url = normalizeImageUrl(raw, uploadUrl);
      if (!url) return "/static/default-product.jpg";
      return getListThumbUrl(url, uploadUrl, 200) || url;
    },
    /** 规格展示：兼容 "红色|M" 与 "红色 / M" 两种历史写法 */
    formatSpec(spec) {
      if (!spec) return "默认规格";
      const parts = String(spec)
        .split(/[|/]/)
        .map(part => part.trim())
        .filter(part => part && part.toLowerCase() !== 'null');
      return parts.length > 0 ? parts.join(' / ') : "默认规格";
    },
    mapItem(item) {
      return {
        productId: item.productId,
        name: item.productName || '未命名商品',
        image: this.resolveImage(item.productImage),
        spec: this.formatSpec(item.productSpec),
        quantity: parseInt(item.salesQuantity, 10) || 0,
        amount: parseFloat(item.salesAmount) || 0,
        orderCount: parseInt(item.orderCount, 10) || 0
      };
    },
    /** 分页拉取（接口：/user/seller/hot-products/page；topN 榜单接口保留给旧的单页调用方） */
    async fetchPage(reset) {
      const token = ++this.requestToken;
      if (reset) {
        this.loading = true;
      } else {
        this.loadingMore = true;
      }
      try {
        const res = await this.$get('/user/seller/hot-products/page', {
          dateType: this.dateType,
          sortBy: this.sortBy,
          page: this.page,
          size: this.size
        }, {
          showLoading: false
        });
        if (token !== this.requestToken) return;

        const payload = res && res.code === 200 && res.data ? res.data : null;
        const rows = payload && Array.isArray(payload.list) ? payload.list : [];
        const mapped = rows.map(item => this.mapItem(item));

        this.list = reset ? mapped : this.list.concat(mapped);
        this.total = payload ? (parseInt(payload.total, 10) || 0) : 0;
        this.finished = mapped.length < this.size;

        if (!reset && this.finished && this.page > 1) {
          // 空页回退页码，避免重复请求同一个空页
          this.page -= 1;
        }
      } catch (error) {
        console.error('加载热销商品失败:', error);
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
    goDetail(item) {
      if (!item || !item.productId) return;
      this.$safeNavigateTo({
        url: '/subpages/shop/productDetail/productDetail',
        params: { id: item.productId }
      });
    },
    /** 下钻：该商品的交易用户（复用既有交易用户页，带 productId 走商品维度口径） */
    goDealUsers(item) {
      if (!item || !item.productId) return;
      const navigation = this.$safeNavigateTo({
        url: '/subpages/mine/dealUsers/dealUsers',
        params: {
          productId: item.productId,
          productName: item.name || '',
          // 下钻到交易用户同样沿用当前时间范围，否则商品成交订单数与交易用户数会对不上
          dateType: this.dateType
        }
      });
      // $safeNavigateTo 失败会 reject，这里兜底避免 unhandled rejection（与既有 goDetail 行为一致）
      if (navigation && typeof navigation.catch === 'function') {
        navigation.catch(() => {});
      }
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

/* 排序切换：复用时间窗 tab 样式，仅收紧上间距，不改配色 */
.sort-tabs {
  margin-top: 0;
}

.summary {
  display: flex;
  justify-content: space-between;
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
  display: flex;
  background: #fff;
  border-radius: 16rpx;
  padding: 24rpx;
  margin-bottom: 20rpx;
  box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.02);
}

.thumb {
  width: 140rpx;
  height: 140rpx;
  border-radius: 12rpx;
  background-color: #f5f5f5;
  flex-shrink: 0;
}

.item-main {
  flex: 1;
  margin-left: 20rpx;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  overflow: hidden;
}

.item-name {
  font-size: 28rpx;
  color: #333;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.item-spec {
  font-size: 24rpx;
  color: #999;
  margin-top: 8rpx;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.item-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 12rpx;
}

.item-qty {
  font-size: 24rpx;
  color: #666;
}

.item-amount {
  font-size: 30rpx;
  color: #ff5000;
  font-weight: bold;
}

/* 行内下钻入口：该商品的交易用户 */
.item-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 10rpx;
}

.item-action {
  font-size: 24rpx;
  color: #007aff;
  padding: 4rpx 18rpx;
  border: 1rpx solid #007aff;
  border-radius: 24rpx;
}

/* 上拉加载更多 */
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
