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
    <!-- VIP权益检查组件 -->
    <VipRelease ref="vip_release" @close="onVipClose" />
    <view
        class="custom-navbar"
        :style="{
        paddingTop: statusBarHeight + 'px',
        height: navBarHeight + 'px',
      }"
    >
      <u-icon name="arrow-left" size="44" @click="goBack" color="#000" />
      <view class="tab-bar">
        <view
            :class="['tab-btn', activeTab === 0 ? 'active' : '']"
            @click="switchTab(0)"
        >
          产品统计
        </view>
        <view
            :class="['tab-btn', activeTab === 1 ? 'active' : '']"
            @click="switchTab(1)"
        >
          客户行为
        </view>
      </view>
      <!-- 占位，保持中间居中 -->
      <view style="width: 44px;"></view>
    </view>

    <!-- 明细入口：我的热销商品 / 我的交易用户 -->
    <view class="entry-row">
      <view class="entry-item" @click="goHotProducts">
        <text class="entry-text">热销商品</text>
        <u-icon name="arrow-right" size="24" color="#999"></u-icon>
      </view>
      <view class="entry-item" @click="goDealUsers">
        <text class="entry-text">交易用户</text>
        <u-icon name="arrow-right" size="24" color="#999"></u-icon>
      </view>
    </view>

    <view v-if="activeTab === 0" class="tab-content">
      <!-- 产品统计 -->
      <view class="card">
        <view class="card-row">
          <view class="progress-item half">
            <text class="label">今日销售额</text>
            <view class="progress-bar">
               <view class="progress-inner blue" :style="{width: (data.sales > 100 ? 100 : data.sales) + '%'}"></view>
            </view>
            <text class="value">{{ formatMoney(data.sales) }}元</text>
          </view>
          <view class="progress-item half">
            <text class="label">成交订单数</text>
            <view class="progress-bar">
               <view class="progress-inner blue" :style="{width: (data.orders > 100 ? 100 : data.orders * 10) + '%'}"></view>
            </view>
            <text class="value">{{ data.orders }}单</text>
          </view>
        </view>
        <view class="card-row mt-30">
          <view class="progress-item full">
            <text class="label">成交人数</text>
             <view class="progress-bar">
               <view class="progress-inner pink" :style="{width: (data.people > 100 ? 100 : data.people/3) + '%'}"></view>
            </view>
            <text class="value">{{ data.people }}人</text>
          </view>
        </view>
      </view>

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

      <!-- 订单分布 -->
      <view class="card">
        <view class="dist-head">
          <text class="dist-big">{{ data.orderCount }}</text>
          <text class="dist-unit">单</text>
          <text class="dist-sub">订单总数（含未付款）</text>
        </view>
        <view class="dist-row" v-for="item in orderDistribution" :key="item.key">
          <view class="dist-line">
            <text class="label">{{ item.label }}</text>
            <text class="dist-value">{{ item.value }}单</text>
          </view>
          <view class="progress-bar">
            <view class="progress-inner" :class="item.color" :style="{width: item.percent + '%'}"></view>
          </view>
        </view>
      </view>

      <text class="section-title">订单与商品</text>
      <view class="grid">
        <view class="card-item">
          <text class="item-label">订单数量</text>
          <text class="num">{{ data.orderCount }} <text class="unit">单</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">商品销量</text>
          <text class="num">{{ data.salesVolume }} <text class="unit">件</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">待付款</text>
          <text class="num">{{ data.pendingPayment }} <text class="unit">单</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">待发货</text>
          <text class="num">{{ data.pendingShipment }} <text class="unit">单</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">已发货</text>
          <text class="num">{{ data.shipped }} <text class="unit">单</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">售后投诉</text>
          <text class="num">{{ data.complaints }}</text>
        </view>
        <view class="card-item">
          <text class="item-label">成交新用户</text>
          <text class="num">{{ data.newUsers }} <text class="unit">人</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">客单价平均</text>
          <text class="num">{{ formatMoney(data.avgPrice) }} <text class="unit">元</text></text>
        </view>
      </view>

      <text class="section-title">资金与利润</text>
      <view class="grid">
        <view class="card-item">
          <text class="item-label">资金流入</text>
          <text class="num">{{ formatMoney(data.fundInflow) }} <text class="unit">元</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">资金流出</text>
          <text class="num">{{ formatMoney(data.fundOutflow) }} <text class="unit">元</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">资金加减</text>
          <text class="num">{{ formatMoney(data.fundAdjust) }} <text class="unit">元</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">佣金收入</text>
          <text class="num">{{ formatMoney(data.commissionIncome) }} <text class="unit">元</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">已结算佣金</text>
          <text class="num">{{ formatMoney(data.settledIncomeAmount) }} <text class="unit">元</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">货款收入</text>
          <text class="num">{{ formatMoney(data.goodsIncomeAmount) }} <text class="unit">元</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">已结算货款</text>
          <text class="num">{{ formatMoney(data.settledGoodsAmount) }} <text class="unit">元</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">成本</text>
          <text class="num">{{ formatMoney(data.costAmount) }} <text class="unit">元</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">利润</text>
          <text class="num">{{ formatMoney(data.profit) }} <text class="unit">元</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">已结算金额</text>
          <text class="num">{{ formatMoney(data.settled) }} <text class="unit">元</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">待结算</text>
          <text class="num">{{ formatMoney(data.pendingSettlement) }} <text class="unit">元</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">提现金额</text>
          <text class="num">{{ formatMoney(data.withdraw) }} <text class="unit">元</text></text>
        </view>
      </view>
    </view>

    <view v-if="activeTab === 1" class="tab-content">
      <!-- 客户行为 -->
      <view class="card">
        <view class="card-row">
          <view class="progress-item half">
            <text class="label">看货人数</text>
            <view class="progress-bar">
               <view class="progress-inner blue" :style="{width: (data.views > 100 ? 100 : data.views) + '%'}"></view>
            </view>
            <text class="value">{{ data.views }}人</text>
          </view>
          <view class="progress-item half">
            <text class="label">分享人数</text>
            <view class="progress-bar">
               <view class="progress-inner blue" :style="{width: (data.shares > 100 ? 100 : data.shares) + '%'}"></view>
            </view>
            <text class="value">{{ data.shares }}人</text>
          </view>
        </view>

        <view class="card-row mt-30">
          <view class="progress-item full">
            <text class="label">加入人数</text>
            <view class="progress-bar">
               <view class="progress-inner pink" :style="{width: (data.joins > 100 ? 100 : data.joins) + '%'}"></view>
            </view>
            <text class="value">{{ data.joins }}人</text>
          </view>
        </view>
      </view>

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

      <view class="grid">
        <view class="card-item">
          <text class="item-label">分享人数</text>
          <text class="num">{{ data.shares }} <text class="unit">人</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">分享次数</text>
          <text class="num">{{ data.shareCount }} <text class="unit">次</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">访问人数</text>
          <text class="num">{{ data.visitors }} <text class="unit">人</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">访问次数</text>
          <text class="num">{{ data.visits }} <text class="unit">次</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">看货人数</text>
          <text class="num">{{ data.views }} <text class="unit">人</text></text>
        </view>
        <view class="card-item">
          <text class="item-label">朋友圈分享次数</text>
          <text class="num">{{ data.moments }} <text class="unit">次</text></text>
        </view>
        <view class="card-item full-width">
          <text class="item-label">微信分享次数</text>
          <text class="num">{{ data.wechatShares }} <text class="unit">次</text></text>
        </view>
      </view>
    </view>
  </scroll-view>
</template>

<script>
import VipRelease from "@/components/Vip/release.vue";

export default {
  components: {
    VipRelease
  },
  data() {
    return {
      activeTab: 0,
      dateType: "today",
      data: {},
      statusBarHeight: 0,
      navBarHeight: 70, // 默认高度
      loading: false
    };
  },
  computed: {
    /**
     * 订单分布：待付款 / 待发货 / 已发货（后端仅提供这四个订单状态字段，
     * “其它”由 订单总数 - 待付款 - 待发货 - 已发货 得出，负值按 0 处理）
     */
    orderDistribution() {
      const total = this.toNumber(this.data.orderCount);
      const pendingPayment = this.toNumber(this.data.pendingPayment);
      const pendingShipment = this.toNumber(this.data.pendingShipment);
      const shipped = this.toNumber(this.data.shipped);
      const others = Math.max(total - pendingPayment - pendingShipment - shipped, 0);
      const rows = [
        { key: "pendingPayment", label: "待付款", value: pendingPayment, color: "orange" },
        { key: "pendingShipment", label: "待发货", value: pendingShipment, color: "blue" },
        { key: "shipped", label: "已发货", value: shipped, color: "green" },
        { key: "others", label: "其它状态", value: others, color: "pink" }
      ];
      return rows.map(row => {
        return {
          key: row.key,
          label: row.label,
          value: row.value,
          color: row.color,
          percent: total > 0 ? Math.min(100, Math.round((row.value / total) * 100)) : 0
        };
      });
    }
  },
  created() {
    this.loadStatisticsData();
  },
  onLoad() {
    this.setNavBarHeight();
  },
  async onShow() {
    // 等待组件挂载完成
    await this.$nextTick();
    // 检查VIP权益，弹窗显示后由组件处理
    // 不需要 navigateBack，用户关闭弹窗时会自动返回
    if (this.$refs.vip_release) {
      await this.$refs.vip_release.getconfig();
    }
  },
  methods: {
    // VIP弹窗关闭时返回上一页
    onVipClose() {
      uni.navigateBack();
    },
    setNavBarHeight() {
      const sys = uni.getSystemInfoSync();
      this.statusBarHeight = sys.statusBarHeight;
      // 导航栏高度 = 状态栏高度 + 44px（iOS/安卓小程序通用导航栏高度）
      this.navBarHeight = this.statusBarHeight + 44;
    },
    switchTab(index) {
      this.activeTab = index;
    },
    setDate(type) {
      this.dateType = type;
      this.loadStatisticsData();
    },

    /** 数值兜底：undefined/null/NaN/字符串均安全转数字（0 正常展示） */
    toNumber(value) {
      const num = parseFloat(value);
      return isNaN(num) ? 0 : num;
    },

    /** 金额展示：后端已是“元”字符串，统一两位小数（0 -> 0.00） */
    formatMoney(value) {
      return this.toNumber(value).toFixed(2);
    },

    /** 我的热销商品（带上当前时间范围，避免明细页回落默认“今天”导致与经营统计不一致） */
    goHotProducts() {
      this.$safeNavigateTo({
        url: "/subpages/mine/hotProducts/hotProducts",
        params: { dateType: this.dateType }
      });
    },

    /** 我的交易用户（同样沿用当前时间范围） */
    goDealUsers() {
      this.$safeNavigateTo({
        url: "/subpages/mine/dealUsers/dealUsers",
        params: { dateType: this.dateType }
      });
    },

    /**
     * 加载统计数据
     * 从后端API获取卖家统计数据
     */
    // 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
    async refreshData() {
      return this.loadStatisticsData();
    },
    async loadStatisticsData() {
      this.loading = true;
      try {
        const res = await this.$get('/user/seller/statistics', {
          dateRange: this.dateType
        }, {
          showLoading: false
        });

        if (res.code === 200 && res.data) {
          const d = res.data;

          this.data = {
            // 产品统计数据
            sales: this.toNumber(d.salesAmount),
            orders: this.toNumber(d.completedOrders),
            people: this.toNumber(d.dealPeople),
            newUsers: this.toNumber(d.newUsers),
            avgPrice: this.toNumber(d.avgPrice),
            withdraw: this.toNumber(d.withdrawAmount),
            settled: this.toNumber(d.settledAmount),
            // 修复：后端 DTO(SellerStatisticsDTO) 的字段名是 afterSalesComplaint，
            // 原先读 d.complaints（该字段不存在）→ 售后投诉在页面上恒为 0。
            complaints: this.toNumber(d.afterSalesComplaint !== undefined && d.afterSalesComplaint !== null
              ? d.afterSalesComplaint : d.complaints),

            // 订单与商品（新增字段）
            orderCount: this.toNumber(d.orderCount),
            pendingPayment: this.toNumber(d.pendingPayment),
            pendingShipment: this.toNumber(d.pendingShipment),
            shipped: this.toNumber(d.shipped),
            salesVolume: this.toNumber(d.productSalesVolume),

            // 资金与利润（新增字段）
            fundInflow: this.toNumber(d.fundInflow),
            fundOutflow: this.toNumber(d.fundOutflow),
            // 甲方统计清单里明确要求「资金加减」：后端早已下发 fundAdjust，前端从未接（全仓零引用）
            fundAdjust: this.toNumber(d.fundAdjust),
            // 以下 5 项后端也已下发（DTO 注释写"前端可逐步接入"），原先同样没接
            commissionIncome: this.toNumber(d.commissionIncome),
            settledIncomeAmount: this.toNumber(d.settledIncomeAmount),
            goodsIncomeAmount: this.toNumber(d.goodsIncomeAmount),
            settledGoodsAmount: this.toNumber(d.settledGoodsAmount),
            costAmount: this.toNumber(d.costAmount),
            profit: this.toNumber(d.profit),
            pendingSettlement: this.toNumber(d.pendingSettlement),

            // 客户行为数据
            views: this.toNumber(d.productViewers),
            shares: this.toNumber(d.sharers),
            joins: this.toNumber(d.joiners),
            visitors: this.toNumber(d.visitors),
            visits: this.toNumber(d.visits),
            moments: this.toNumber(d.momentsShares),
            shareCount: this.toNumber(d.shareCount),
            wechatShares: this.toNumber(d.wechatShares)
          };
        } else {
          this.useDefaultData();
        }
      } catch (error) {
        console.error('加载统计数据失败:', error);
        // 原先失败时静默填 0，用户分不清"真的是 0"还是"加载失败"（管理端是明确报错的），
        // 这里补一次提示，与管理端口径一致。
        uni.showToast({ title: '统计数据加载失败，显示的是默认值', icon: 'none' });
        this.useDefaultData();
      } finally {
        this.loading = false;
      }
    },

    /**
     * 使用默认数据（备用方案）
     */
    useDefaultData() {
      this.data = {
        sales: 0, orders: 0, people: 0, newUsers: 0,
        avgPrice: 0, withdraw: 0, settled: 0, complaints: 0,
        orderCount: 0, pendingPayment: 0, pendingShipment: 0, shipped: 0, salesVolume: 0,
        fundInflow: 0, fundOutflow: 0, fundAdjust: 0, profit: 0, pendingSettlement: 0,
        commissionIncome: 0, settledIncomeAmount: 0, goodsIncomeAmount: 0,
        settledGoodsAmount: 0, costAmount: 0,
        views: 0, shares: 0, joins: 0,
        visitors: 0, visits: 0, moments: 0, shareCount: 0, wechatShares: 0
      };
    },

    goBack() {
      uni.navigateBack();
    },
  },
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

.tab-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 1;
  gap: 40rpx;
}

.tab-btn {
  font-size: 32rpx;
  color: #999;
  font-weight: normal;
  transition: all 0.2s;
  cursor: pointer;
  position: relative;
  
  &.active {
    color: #007aff;
    font-weight: bold;
    font-size: 34rpx;
  }
}

/* 明细入口：热销商品 / 交易用户 */
.entry-row {
  display: flex;
  justify-content: space-between;
  padding: 20rpx 20rpx 0;
}

.entry-item {
  width: 48%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-radius: 16rpx;
  padding: 26rpx 24rpx;
  box-sizing: border-box;
  box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.02);
}

.entry-text {
  font-size: 28rpx;
  color: #333;
  font-weight: 500;
}

.section-title {
  display: block;
  font-size: 26rpx;
  color: #999;
  margin: 30rpx 30rpx 0;
}

.card {
  background: #fff;
  border-radius: 20rpx;
  padding: 30rpx;
  margin: 30rpx 20rpx;
  box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.02);
}

.card-row {
  display: flex;
  justify-content: space-between;
}

.mt-30 {
  margin-top: 40rpx;
}

.progress-item {
  display: flex;
  flex-direction: column;
  
  &.half {
    width: 48%;
  }
  
  &.full {
    width: 100%;
  }
}

.label {
  font-size: 26rpx;
  color: #666;
  margin-bottom: 12rpx;
}

.value {
  font-size: 28rpx;
  color: #333;
  margin-top: 10rpx;
}

.progress-bar {
  width: 100%;
  height: 6rpx;
  background-color: #f0f0f0;
  border-radius: 4rpx;
  overflow: hidden;
}

.progress-inner {
  height: 100%;
  border-radius: 4rpx;
  
  &.blue {
    background-color: #409eff;
  }
  
  &.pink {
    background-color: #ff80ab;
  }
  
  &.orange {
    background-color: #ffa940;
  }
  
  &.green {
    background-color: #52c41a;
  }
}

/* 订单分布 */
.dist-head {
  display: flex;
  align-items: baseline;
  padding-bottom: 20rpx;
  border-bottom: 1rpx solid #f5f5f5;
}

.dist-big {
  font-size: 56rpx;
  font-weight: bold;
  color: #333;
}

.dist-unit {
  font-size: 24rpx;
  color: #333;
  margin-left: 6rpx;
}

.dist-sub {
  font-size: 24rpx;
  color: #999;
  margin-left: 16rpx;
}

.dist-row {
  margin-top: 24rpx;
}

.dist-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10rpx;
}

.dist-line .label {
  margin-bottom: 0;
}

.dist-value {
  font-size: 26rpx;
  color: #333;
  font-weight: 500;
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

.grid {
  display: flex;
  flex-wrap: wrap;
  padding: 0 10rpx;
}

.card-item {
  width: calc(50% - 20rpx);
  background: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin: 10rpx;
  box-sizing: border-box;
  box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.02);
  
  &.full-width {
    width: calc(100% - 20rpx);
  }
}

.item-label {
  font-size: 26rpx;
  color: #666;
  display: block;
  margin-bottom: 20rpx;
}

.num {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
}

.unit {
  font-size: 24rpx;
  color: #333;
  font-weight: normal;
  margin-left: 4rpx;
}
</style>
