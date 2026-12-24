<template>
  <scroll-view scroll-y class="container" :style="{ height: '100vh' }"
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

    <!-- 顶部自定义导航栏 -->
    <view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px', height: navBarHeight + 'px' }">
      <u-icon name="arrow-left" size="44" @click="goBack" color="#000" />
      <text class="nav-title">店铺统计</text>
      <view class="nav-right" @click="reload">
        <u-icon name="reload" size="40" color="#3576F5"></u-icon>
      </view>
    </view>

    <!-- 首屏加载骨架：数据返回前显示，避免「空白页且无任何反馈」 -->
    <view v-if="loading" class="loading-skeleton">
      <view class="skeleton-card" v-for="i in 3" :key="i">
        <view class="skeleton-line skeleton-title"></view>
        <view class="skeleton-grid">
          <view class="skeleton-line skeleton-num" v-for="j in 2" :key="j"></view>
        </view>
        <view class="skeleton-line skeleton-label"></view>
      </view>
    </view>

    <block v-else>

    <!-- 数据未就绪提示条 -->
    <view v-if="!esAvailable" class="alert-bar">
      <u-icon name="info-circle" size="28" color="#FAAD14"></u-icon>
      <text class="alert-text">{{ warningText }}</text>
    </view>

    <!-- 店铺概览 -->
    <view class="card">
      <view class="card-head">
        <text class="card-title">店铺概览</text>
        <text class="card-sub">今日与累计</text>
      </view>
      <!-- 字段映射（「全部数量」口径统一为 deleted=0 全部未删除商品，含下架）：
           今日上新 ← dynamicNum（当日新增/更新且仍上架）
           全部数量 ← productTotalAll（全部未删除商品数）
           我的粉丝 ← fansCount
           与管理端「一共」、首页「全部数量」口径一致 -->
      <view class="grid">
        <view class="metric">
          <text class="metric-num">{{ displayValue(overview.dynamicNum) }}</text>
          <text class="metric-label">今日上新</text>
        </view>
        <view class="metric">
          <text class="metric-num">{{ displayValue(overview.productTotalAll) }}</text>
          <text class="metric-label">全部数量</text>
        </view>
      </view>
    </view>

    <!-- 新品与更新 -->
    <view class="card">
      <view class="card-head">
        <text class="card-title">新品与更新</text>
        <text class="card-sub">更新数不含「新建后未再修改」</text>
      </view>

      <view class="fresh-group">
        <text class="fresh-group-title">新品</text>
        <view class="grid three-col">
          <view class="metric teal">
            <text class="metric-num">{{ displayProductValue(freshness.newToday) }}</text>
            <text class="metric-label">今日</text>
          </view>
          <view class="metric teal">
            <text class="metric-num">{{ displayProductValue(freshness.new7d) }}</text>
            <text class="metric-label">近7天</text>
          </view>
          <view class="metric teal">
            <text class="metric-num">{{ displayProductValue(freshness.new30d) }}</text>
            <text class="metric-label">近30天</text>
          </view>
        </view>
      </view>

      <view class="fresh-group">
        <text class="fresh-group-title">更新</text>
        <view class="grid three-col">
          <view class="metric teal">
            <text class="metric-num">{{ displayProductValue(freshness.updatedToday) }}</text>
            <text class="metric-label">今日</text>
          </view>
          <view class="metric teal">
            <text class="metric-num">{{ displayProductValue(freshness.updated7d) }}</text>
            <text class="metric-label">近7天</text>
          </view>
          <view class="metric teal">
            <text class="metric-num">{{ displayProductValue(freshness.updated30d) }}</text>
            <text class="metric-label">近30天</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 人气检查（粉丝与人气数据） -->
    <view class="card">
      <view class="card-head">
        <text class="card-title">人气检查</text>
        <text class="card-sub">粉丝与人气累计</text>
      </view>
      <view class="grid">
        <view class="metric">
          <text class="metric-num">{{ displayValue(overview.fansCount) }}</text>
          <text class="metric-label">我的粉丝</text>
        </view>
        <view class="metric">
          <text class="metric-num">{{ displayValue(overview.popularity) }}</text>
          <text class="metric-label">人气值</text>
        </view>
        <view class="metric">
          <text class="metric-num">{{ displayValue(overview.popularityBase) }}</text>
          <text class="metric-label">人气基数</text>
        </view>
        <view class="metric">
          <text class="metric-num">{{ displayValue(overview.dynamicNum) }}</text>
          <text class="metric-label">今日动态</text>
        </view>
      </view>
    </view>

    <!-- 分类分布（纯展示） -->
    <view class="card" v-if="categoryAvailable && categories.length">
      <view class="card-head">
        <text class="card-title">分类分布</text>
        <text class="card-sub">按商品数倒序 Top5</text>
      </view>
      <view class="cat-row" v-for="item in categories" :key="item.id">
        <text class="cat-name">{{ item.name }}</text>
        <view class="cat-right">
          <text class="cat-count">{{ item.productCount }}</text>
          <view class="progress-bar">
            <view class="progress-inner" :style="{ width: categoryPercent(item.productCount) + '%' }"></view>
          </view>
        </view>
      </view>
    </view>

    <!-- 分类分布不可用（ES 不可用时该模块不降级，单独给卡片内提示，不弹顶部提示条） -->
    <view class="card" v-else-if="!categoryAvailable">
      <view class="card-head">
        <text class="card-title">分类分布</text>
      </view>
      <view class="cat-empty">分类数据暂不可用，请稍后下拉刷新</view>
    </view>

    <view class="safe-area"></view>

    </block>
  </scroll-view>
</template>

<script>
import { getShopStatsOverview } from '@/api/dataStats.js'

const EMPTY_FRESHNESS = {
  newToday: 0,
  new7d: 0,
  new30d: 0,
  updatedToday: 0,
  updated7d: 0,
  updated30d: 0
}

export default {
  data() {
    return {
      // 首屏加载态：数据返回前显示骨架，避免「空白页且无任何反馈」
      loading: true,
      // 是否已完成首次加载：刷新 / 下拉时不再切回骨架
      loadedOnce: false,
      statusBarHeight: 0,
      navBarHeight: 70,
      esAvailable: true,
      shopStatAvailable: true,
      productEsAvailable: true,
      categoryAvailable: true,
      warnings: [],
      overview: {},
      freshness: { ...EMPTY_FRESHNESS },
      categories: []
    }
  },
  computed: {
    warningText() {
      return (this.warnings && this.warnings.length)
        ? this.warnings[0]
        : '数据暂不可用，请稍后下拉刷新'
    },
    /** 分类占比的分母：优先 ES 预聚合的商品总数，未同步时回落商品索引实测值 */
    totalBase() {
      const total = Number(this.overview.productTotal || 0)
      const esTotal = Number(this.overview.productTotalEs || 0)
      if (this.shopStatAvailable && total > 0) return total
      return esTotal
    }
  },
  onLoad() {
    this.setNavBarHeight()
  },
  created() {
    this.loadOverview()
  },
  methods: {
    setNavBarHeight() {
      const sys = uni.getSystemInfoSync()
      this.statusBarHeight = sys.statusBarHeight
      this.navBarHeight = this.statusBarHeight + 44
    },
    goBack() {
      uni.navigateBack()
    },
    // 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）：
    // 传 force=true 让后端跳过概览缓存——否则 stale-while-revalidate 会先返回旧值，
    // 用户下拉一次看到的仍是旧数字，需要再拉一次才能拿到最新
    async refreshData() {
      return this.loadOverview(true)
    },
    async reload() {
      uni.showLoading({ title: '刷新中...', mask: true })
      try {
        await this.loadOverview(true)
      } finally {
        try { uni.hideLoading() } catch (e) { }
      }
    },
    // force=true：后端同步重建概览并回写缓存（手动 / 下拉刷新）；false：走 10 秒概览缓存
    async loadOverview(force = false) {
      // 仅首次进入显示骨架；刷新 / 下拉时保留已渲染内容，另行弹出「刷新中」
      if (!this.loadedOnce) {
        this.loading = true
      }
      try {
        const res = await getShopStatsOverview({ refresh: force })
        if (res && res.code === 200 && res.data) {
          this.applyOverview(res.data)
          return res.data
        }
        this.markAllUnavailable('统计接口返回异常，请稍后重试')
        return null
      } catch (e) {
        console.error('[数据统计] 加载概览失败:', e)
        this.markAllUnavailable('网络异常，统计数据加载失败')
        return null
      } finally {
        this.loading = false
        this.loadedOnce = true
      }
    },
    markAllUnavailable(message) {
      this.esAvailable = false
      this.shopStatAvailable = false
      this.productEsAvailable = false
      this.warnings = [message]
    },
    applyOverview(data) {
      this.esAvailable = data.esAvailable !== false
      this.shopStatAvailable = data.shopStatAvailable !== false
      this.productEsAvailable = data.productEsAvailable !== false
      this.categoryAvailable = data.categoryAvailable !== false
      this.warnings = Array.isArray(data.warnings) ? data.warnings : []
      this.overview = data.overview || {}
      this.freshness = { ...EMPTY_FRESHNESS, ...(data.freshness || {}) }
      this.categories = Array.isArray(data.categories) ? data.categories : []
    },
    categoryPercent(count) {
      const base = this.totalBase
      if (!base) return 0
      return Math.min(100, Math.round((Number(count || 0) / base) * 100))
    },
    /** 聚合指标（今日上新/全部数量/人气/粉丝）：ES 预聚合不可用时显示「-」，避免把 0 误读为真实值 */
    displayValue(value) {
      const num = Number(value)
      if (!this.shopStatAvailable) return '-'
      return isNaN(num) ? '-' : this.formatCount(num)
    },
    /** 商品索引指标（新品/更新/分类）：商品索引无数据时显示「-」 */
    displayProductValue(value) {
      const num = Number(value)
      if (!this.productEsAvailable) return '-'
      return isNaN(num) ? '-' : this.formatCount(num)
    },
    formatCount(num) {
      return String(num).replace(/\B(?=(\d{3})+(?!\d))/g, ',')
    }
  }
}
</script>

<style scoped lang="scss">
.container {
  background-color: #F7F7F8;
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
  font-size: 32rpx;
  font-weight: bold;
  color: #302F35;
}

.nav-right {
  width: 44px;
  display: flex;
  justify-content: flex-end;
}

.alert-bar {
  display: flex;
  align-items: center;
  margin: 20rpx 20rpx 0;
  padding: 18rpx 24rpx;
  border-radius: 16rpx;
  background: #FFF7E6;
  border: 1rpx solid #FFE7BA;
}

.alert-text {
  margin-left: 12rpx;
  font-size: 24rpx;
  color: #B7791F;
  flex: 1;
}

.card {
  background: #fff;
  border-radius: 20rpx;
  padding: 30rpx;
  margin: 20rpx 20rpx 0;
  box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.02);
}

.card-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 24rpx;
}

.card-title {
  font-size: 28rpx;
  font-weight: 600;
  color: #302F35;
}

.card-sub {
  font-size: 22rpx;
  color: #8A8A93;
}

.grid {
  display: flex;
  flex-wrap: wrap;
}

.metric {
  width: 50%;
  box-sizing: border-box;
  padding: 12rpx 0 20rpx;
  display: flex;
  flex-direction: column;
}

.three-col .metric {
  width: 33.33%;
}

.metric-num {
  font-size: 40rpx;
  font-weight: 700;
  color: #3576F5;
  line-height: 1.2;
}

.metric.teal .metric-num {
  color: #13A8A8;
}

.metric-label {
  margin-top: 8rpx;
  font-size: 24rpx;
  color: #8A8A93;
}

.metric-note {
  margin-top: 4rpx;
  font-size: 20rpx;
  color: #B0B0B8;
}

/* 新品 / 更新 分组 */
.fresh-group {
  margin-top: 10rpx;

  &:first-of-type {
    margin-top: 0;
  }
}

.fresh-group-title {
  display: block;
  font-size: 24rpx;
  color: #302F35;
  font-weight: 600;
  padding-left: 12rpx;
  border-left: 6rpx solid #13A8A8;
  line-height: 1;
  margin-bottom: 8rpx;
}

.cat-row {
  display: flex;
  align-items: center;
  padding: 18rpx 16rpx;
  border-radius: 12rpx;
}

.cat-empty {
  padding: 30rpx 0;
  text-align: center;
  font-size: 24rpx;
  color: #8A8A93;
}

.cat-name {
  width: 240rpx;
  font-size: 26rpx;
  color: #302F35;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.cat-right {
  flex: 1;
  display: flex;
  align-items: center;
}

.cat-count {
  width: 120rpx;
  text-align: right;
  font-size: 26rpx;
  font-weight: 600;
  color: #302F35;
}

.progress-bar {
  flex: 1;
  height: 8rpx;
  margin-left: 20rpx;
  background-color: #F0F0F0;
  border-radius: 4rpx;
  overflow: hidden;
}

.progress-inner {
  height: 100%;
  border-radius: 4rpx;
  background: linear-gradient(to right, #3576F5, #4A8CF7);
}

.safe-area {
  height: env(safe-area-inset-bottom);
}

/* ============ 首屏加载骨架 ============ */
.loading-skeleton {
  padding: 20rpx;
}

.skeleton-card {
  background: #fff;
  border-radius: 20rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;
}

.skeleton-line {
  border-radius: 8rpx;
  background: linear-gradient(90deg, #F0F1F3 25%, #E6E8EB 37%, #F0F1F3 63%);
  background-size: 400% 100%;
  animation: skeleton-shimmer 1.4s ease infinite;
}

.skeleton-title {
  width: 200rpx;
  height: 28rpx;
}

.skeleton-grid {
  display: flex;
  margin-top: 28rpx;
}

.skeleton-num {
  width: 120rpx;
  height: 44rpx;
  margin-right: 40rpx;
}

.skeleton-label {
  width: 100rpx;
  height: 24rpx;
  margin-top: 16rpx;
}

@keyframes skeleton-shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}
</style>
