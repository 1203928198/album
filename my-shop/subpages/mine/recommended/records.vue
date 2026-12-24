<template>
  <view class="records-container">
    <scroll-view scroll-y class="wallet-outer-scroll"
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
    <!-- 顶部导航栏 -->
    <view class="nav-bar" :style="{'padding-top':statusBarHeight+'px'}">
      <view class="nav-content">
        <u-icon @click="goBack" style="position: absolute;left:30rpx" name="arrow-left" size="45"></u-icon>
        <view class="nav-title">全部返佣记录</view>
      </view>
    </view>
    
    <!-- 筛选和统计 -->
    <view class="filter-section">
      <picker mode="date" fields="month" @change="dateChange" class="date-picker">
        <view class="date-content">
          <text>{{ currentDate }}</text>
          <u-icon name="calendar" size="28" color="#3a7bd5"></u-icon>
        </view>
      </picker>
      <view class="stats">
        <text>共{{totalRecords}}条记录</text>
        <text>合计: ¥{{totalAmount}}</text>
      </view>
    </view>
    
    <!-- 记录列表 -->
    <view class="record-list">
      <view class="month-section" v-for="(month, index) in groupedRecords" :key="index">
        <view class="month-title">{{ month.month }}</view>
        
        <view class="record-item" v-for="(item, i) in month.records" :key="i">
          <image class="avatar" :src="item.avatar || '/static/avatar-default.png'" mode="aspectFill"></image>
          <view class="info">
            <text class="name">{{item.name}}</text>
            <view class="detail">
              <text class="vip-type">{{item.vipType}}会员</text>
              <text class="time">{{item.time}}</text>
            </view>
          </view>
          <text class="amount">+¥{{item.reward}}</text>
        </view>
      </view>
      
      <view class="load-more">
        <text v-if="loading">加载中...</text>
        <text v-else-if="noMore">没有更多了</text>
      </view>
    </view>
  </scroll-view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      statusBarHeight: 0,
      currentDate: '',
      loading: false,
      noMore: false,
      page: 1,
      pageSize: 20,
      totalRecords: 0,
      totalAmount: '0.00',
      records: []
    }
  },
  computed: {
    groupedRecords() {
      const groups = {};
      this.records.forEach(item => {
        if(!groups[item.month]) {
          groups[item.month] = {
            month: item.month,
            records: []
          };
        }
        groups[item.month].records.push(item);
      });
      return Object.values(groups);
    }
  },
  onLoad() {
    this.initNavBar();
    this.initCurrentDate();
    this.loadRecords();
  },
  methods: {
    goBack() {
      uni.navigateBack();
    },
    initNavBar() {
      const systemInfo = uni.getSystemInfoSync();
      this.statusBarHeight = systemInfo.statusBarHeight || 0;
    },
    // 初始化当前日期
    initCurrentDate() {
      const now = new Date();
      const year = now.getFullYear();
      const month = now.getMonth() + 1;
      this.currentDate = `${year}年${month}月`;
    },
    dateChange(e) {
      const date = new Date(e.detail.value);
      const year = date.getFullYear();
      const month = date.getMonth() + 1;
      this.currentDate = `${year}年${month}月`;
      // 重置分页并重新加载数据
      this.page = 1;
      this.records = [];
      this.loadRecords();
    },
    // 加载返佣记录 - 生产级真实API调用
    async loadRecords() {
      if (this.loading) return;

      this.loading = true;

      try {
        // 后端没有任何 /referral/* 路由（线上 spec 无 referral 前缀路由），
        // 「我的返佣记录」的等价能力是 GET /commission/detail/list
        // （CommissionController:539 → CommissionDetailQueryDTO{page,pageSize,status,settleType,startTime,endTime}，
        //  返回 Result<PageResult<CommissionDetailVO>>）。
        // 其 userNickname/userAvatar 装的正是【来源用户（被推荐人）】的昵称/头像（CommissionServiceImpl:2824-2838），
        // commissionAmount = 本次返佣金额，createTime = 返佣发生时间，settleTypeText = 会员返现/交易佣金。
        // 对照另外两个同族端点：/commission/referral-list 是「推荐用户列表」
        // （ReferralUserDTO{nickname,avatar,bindTime,contributedCommission}，一人一行、无时间流水），
        // /commission/earnings 是「佣金收入列表」（sourceUserNickname/sourceUserAvatar/commissionAmount/createTime），
        // 本页按月分组的「返佣流水」行结构与 CommissionDetailVO 最吻合，故选它。
        const res = await this.$get('/commission/detail/list', {
          page: this.page,
          pageSize: this.pageSize
        });

        if (res.code === 200 && res.data) {
          const data = res.data;

          // 格式化返佣记录数据
          // 后端分页容器是 common/PageResult，列表字段名是 items（没有 list/records）
          const formattedRecords = (data.items || []).map(record => ({
            name: record.userNickname || '用户',
            // 后端无「会员套餐名」字段，保持原回退行为
            vipType: record.packageName || '会员',
            time: this.formatTime(record.createTime),
            reward: record.commissionAmount || 0,
            avatar: record.userAvatar || '/static/avatar-default.png',
            month: this.formatMonth(record.createTime)
          }));

          if (this.page === 1) {
            this.records = formattedRecords;
          } else {
            this.records = [...this.records, ...formattedRecords];
          }

          // 更新统计数据
          // ⚠️ 「共 N 条」：该端点的 PageResult.total 实际为 null ——
          // CommissionServiceImpl:2843 用的是 2 参构造 new PageResult<>(voList, result.getTotal())，
          // 而 PageResult 的 2 参构造签名是 (items, nextCursor)，total 被塞进了 nextCursor 位置，
          // total 字段留空。故按 total → nextCursor(实为总数) → 已加载条数 依次兜底，避免显示「共 0 条」。
          const totalCount = Number(data.total || 0) || Number(data.nextCursor || 0);
          this.totalRecords = totalCount || this.records.length;
          this.totalAmount = this.calculateTotalAmount();

          // 判断是否还有更多数据：PageResult 没有 hasNext 字段，
          // 统一用「本页返回条数 < pageSize」判断（与 recommended.vue:452 同款写法），
          // 这样不依赖上面的 total 兜底是否成功。
          this.noMore = formattedRecords.length < this.pageSize;

        } else {
          uni.showToast({
            title: res.message || '获取返佣记录失败',
            icon: 'none'
          });
        }

      } catch (error) {
        console.error('获取返佣记录失败:', error);
        uni.showToast({
          title: '网络错误，请稍后重试',
          icon: 'none'
        });
      } finally {
        this.loading = false;
      }
    },
    // 加载更多
    loadMore() {
      if (this.loading || this.noMore) return;

      this.page++;
      this.loadRecords();
    },
    // 格式化时间 - 转换为 MM-DD HH:mm 格式
    formatTime(timeStr) {
      if (!timeStr) return '';

      const date = new Date(timeStr);
      const month = String(date.getMonth() + 1).padStart(2, '0');
      const day = String(date.getDate()).padStart(2, '0');
      const hours = String(date.getHours()).padStart(2, '0');
      const minutes = String(date.getMinutes()).padStart(2, '0');

      return `${month}-${day} ${hours}:${minutes}`;
    },
    // 格式化月份 - 转换为 YYYY年MM月 格式
    formatMonth(timeStr) {
      if (!timeStr) return '';

      const date = new Date(timeStr);
      const year = date.getFullYear();
      const month = date.getMonth() + 1;

      return `${year}年${month}月`;
    },
    // 计算总返佣金额
    calculateTotalAmount() {
      const total = this.records.reduce((sum, record) => {
        return sum + (parseFloat(record.reward) || 0);
      }, 0);
      return total.toFixed(2);
    }
  }
}
</script>

<style lang="scss" scoped>
.records-container {
  background-color: #f7f8fa;
  min-height: 100vh;
}

/* 导航栏样式 */
.nav-bar {
  padding: 0 20rpx;
  background-color: #fff;
}

.nav-content {
  display: flex;
  justify-content: center;
  align-items: center;
  padding: 30rpx;
  position: relative;
  height: 88rpx;
}

.nav-title {
  font-size: 36rpx;
  font-weight: bold;
}

/* 筛选区域 */
.filter-section {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background-color: #fff;
  padding: 20rpx 30rpx;
  margin-bottom: 20rpx;
}

.date-picker {
  flex: 1;
}

.date-content {
  display: flex;
  align-items: center;
}

.date-content text {
  margin-right: 10rpx;
  font-size: 28rpx;
}

.stats {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  font-size: 24rpx;
  color: #666;
}

.stats text:last-child {
  color: #ff6b00;
  font-weight: bold;
  margin-top: 8rpx;
}

/* 记录列表 */
.record-list {
  height: calc(100vh - 300rpx);
  padding: 0 20rpx;
  box-sizing: border-box;
}

.month-section {
  background-color: #fff;
  border-radius: 12rpx;
  margin-bottom: 20rpx;
  overflow: hidden;
}

.month-title {
  padding: 20rpx 30rpx;
  font-size: 26rpx;
  color: #999;
  background-color: #f7f8fa;
}

.record-item {
  display: flex;
  align-items: center;
  padding: 25rpx 30rpx;
  border-bottom: 1rpx solid #f5f5f5;
}

.record-item:last-child {
  border-bottom: none;
}

.avatar {
  width: 80rpx;
  height: 80rpx;
  border-radius: 50%;
  margin-right: 20rpx;
  background-color: #f5f5f5;
}

.info {
  flex: 1;
}

.name {
  font-size: 30rpx;
  color: #333;
  display: block;
  margin-bottom: 8rpx;
}

.detail {
  display: flex;
  align-items: center;
}

.vip-type {
  font-size: 24rpx;
  color: #4a6cf7;
  background-color: rgba(74, 108, 247, 0.1);
  padding: 4rpx 12rpx;
  border-radius: 12rpx;
  margin-right: 15rpx;
}

.time {
  font-size: 24rpx;
  color: #999;
}

.amount {
  font-size: 32rpx;
  font-weight: bold;
  color: #ff6b00;
}

.load-more {
  text-align: center;
  padding: 30rpx;
  font-size: 26rpx;
  color: #999;
}
</style>