<template>
  <view class="detail-container">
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

    <!-- 状态筛选Tab -->
    <view class="filter-section">
      <view class="filter-item" :class="{active: activeFilter === -1}" @click="changeFilter(-1)">全部</view>
      <view class="filter-item" :class="{active: activeFilter === 0}" @click="changeFilter(0)">待审核</view>
      <view class="filter-item" :class="{active: activeFilter === 1}" @click="changeFilter(1)">处理中</view>
      <view class="filter-item" :class="{active: activeFilter === 2}" @click="changeFilter(2)">已完成</view>
      <view class="filter-item" :class="{active: activeFilter === 3}" @click="changeFilter(3)">已拒绝</view>
    </view>

    <!-- 提现记录列表 -->
    <view class="record-list">
      <view class="record-item" v-for="item in recordList" :key="item.id">
        <view class="item-left">
          <image class="item-avatar" :src="item.avatarUrl || defaultAvatar" mode="aspectFill"></image>
          <view class="item-info">
            <text class="item-title">佣金提现</text>
            <text class="item-time">申请：{{ formatTime(item.createTime) }}</text>
            <text class="item-settle-info settled" v-if="item.completeTime">
              到账：{{ formatTime(item.completeTime) }}
            </text>
            <text class="item-settle-info revoked" v-if="item.status === 3 && item.rejectReason">
              拒绝原因: {{ item.rejectReason }}
            </text>
            <text class="item-settle-info refund-tip" v-if="item.status === 3">
              提现金额已退回佣金余额
            </text>
            <!-- 需要确认收款的提示 -->
            <text class="item-settle-info confirm-tip" v-if="item.needConfirm">
              请点击右侧按钮确认收款
            </text>
          </view>
        </view>
        <view class="item-right">
          <text class="item-amount">-{{ formatMoney(item.withdrawAmount) }}</text>
          <view class="item-tags">
            <text class="item-status" :style="{color: getStatusColor(item.status)}">{{ item.statusDesc }}</text>
          </view>
          <text class="item-fee" v-if="item.feeAmount && parseFloat(item.feeAmount) > 0">
            手续费: ¥{{ formatMoney(item.feeAmount) }}
          </text>
          <!-- 确认收款按钮 -->
          <view class="confirm-btn" v-if="item.needConfirm" @click.stop="confirmTransfer(item)">
            <text>确认收款</text>
          </view>
        </view>
      </view>

      <view class="load-more">
        <text v-if="loading">加载中...</text>
        <text v-else-if="noMore">没有更多了</text>
        <text v-else-if="recordList.length === 0">暂无提现记录</text>
      </view>
    </view>
  </scroll-view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      activeFilter: -1, // -1全部 0待审核 1处理中 2已完成 3已拒绝
      loading: false,
      noMore: false,
      page: 1,
      pageSize: 20,
      recordList: [],
      defaultAvatar: '/static/default-avatar.png'
    }
  },
  onLoad() {
    this.loadData();
  },
  methods: {

    async loadData() {
      if (this.loading || this.noMore) return;
      this.loading = true;
      try {
        const params = { page: this.page, size: this.pageSize };
        if (this.activeFilter >= 0) {
          params.status = this.activeFilter;
        }

        const res = await this.$get('/commission/withdraw/records', params);
        if (res.code === 200 && res.data) {
          const newRecords = res.data.items || res.data.list || res.data.records || [];
          if (this.page === 1) {
            this.recordList = newRecords;
          } else {
            this.recordList = [...this.recordList, ...newRecords];
          }
          if (newRecords.length < this.pageSize) {
            this.noMore = true;
          }
        }
      } catch (error) {
        console.error('加载提现记录失败:', error);
        uni.showToast({ title: '加载失败', icon: 'none' });
      } finally {
        this.loading = false;
      }
    },

    changeFilter(status) {
      this.activeFilter = status;
      this.page = 1;
      this.noMore = false;
      this.recordList = [];
      this.loadData();
    },

    loadMore() {
      if (this.loading || this.noMore) return;
      this.page++;
      this.loadData();
    },

    getStatusColor(status) {
      const map = {
        0: '#E6A23C',  // 待审核
        1: '#409EFF',  // 处理中
        2: '#67C23A',  // 已完成
        3: '#F56C6C',  // 已拒绝
        4: '#909399'   // 已取消
      };
      return map[status] || '#999';
    },

    formatMoney(val) {
      if (val === null || val === undefined) return '0.00';
      return parseFloat(val).toFixed(2);
    },

    formatTime(dateTime) {
      if (!dateTime) return '';
      const str = String(dateTime);
      if (str.includes('T')) {
        return str.replace('T', ' ').substring(0, 19);
      }
      return str.substring(0, 19);
    },

    // 确认收款：获取packageInfo并调起微信确认
    async confirmTransfer(item) {
      uni.showLoading({ title: '加载中...' });
      try {
        const res = await this.$get(`/commission/withdraw/${item.id}/transfer-package`);
        uni.hideLoading();

        if (res.code !== 200 || !res.data) {
          uni.showToast({ title: res.message || '获取转账信息失败', icon: 'none' });
          return;
        }

        const { packageInfo, mchId, appId } = res.data;
        if (!packageInfo) {
          uni.showToast({ title: '转账信息不存在，请联系客服', icon: 'none' });
          return;
        }

        // 调起微信确认收款
        await this.callWechatConfirm(packageInfo, mchId, appId, item);
      } catch (error) {
        uni.hideLoading();
        console.error('获取转账确认信息失败:', error);
        uni.showToast({ title: '网络错误，请稍后重试', icon: 'none' });
      }
    },

    // 调用微信API确认收款
    callWechatConfirm(packageInfo, mchId, appId, item) {
      // #ifdef MP-WEIXIN
      return new Promise((resolve) => {
        if (wx.requestMerchantTransfer && typeof wx.requestMerchantTransfer === 'function') {
          wx.requestMerchantTransfer({
            mchId: mchId || '',
            appId: appId || '',
            package: packageInfo,
            success: (res) => {
              console.log('[V3] 用户确认收款成功:', res);
              uni.showModal({
                title: '收款确认成功',
                content: `您的佣金提现(¥${this.formatMoney(item.withdrawAmount)})已确认收款，请留意微信零钱到账`,
                showCancel: false,
                success: () => {
                  // 刷新列表
                  this.page = 1;
                  this.noMore = false;
                  this.recordList = [];
                  this.loadData();
                }
              });
              resolve();
            },
            fail: (err) => {
              console.error('[V3] 用户确认收款失败:', err);
              const errMsg = err.err_msg || err.message || '';
              if (errMsg.includes('cancel')) {
                uni.showModal({
                  title: '提示',
                  content: '您已取消确认收款。您可以稍后再次点击"确认收款"按钮完成操作。',
                  showCancel: false
                });
              } else {
                uni.showModal({
                  title: '确认收款失败',
                  content: '请稍后再试，或在微信中查看并确认。',
                  showCancel: false
                });
              }
              resolve();
            }
          });
        } else if (typeof WeixinJSBridge !== 'undefined' && typeof WeixinJSBridge.invoke === 'function') {
          WeixinJSBridge.invoke(
            'requestMerchantTransfer',
            { mch_id: mchId || '', package_info: packageInfo },
            (res) => {
              if (res.err_msg === 'requestMerchantTransfer:ok') {
                uni.showModal({
                  title: '收款确认成功',
                  content: `您的佣金提现(¥${this.formatMoney(item.withdrawAmount)})已确认收款`,
                  showCancel: false,
                  success: () => {
                    this.page = 1;
                    this.noMore = false;
                    this.recordList = [];
                    this.loadData();
                  }
                });
              } else {
                uni.showModal({
                  title: '确认收款失败',
                  content: '请稍后再试。',
                  showCancel: false
                });
              }
              resolve();
            }
          );
        } else {
          uni.showToast({ title: '当前微信版本不支持，请升级微信', icon: 'none' });
          resolve();
        }
      });
      // #endif

      // #ifndef MP-WEIXIN
      uni.showModal({
        title: '提示',
        content: '请在微信小程序中确认收款',
        showCancel: false
      });
      return Promise.resolve();
      // #endif
    }
  }
}
</script>

<style scoped>
.detail-container {
  padding: 20rpx 20rpx 0;
  background-color: #f5f5f5;
  min-height: calc(100vh - var(--window-top, 0px));
}

.filter-section {
  display: flex; background-color: #fff;
  padding: 20rpx 0; margin-bottom: 20rpx;
  border-radius: 12rpx;
  box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
}
.filter-item {
  flex: 1; text-align: center; font-size: 26rpx;
  color: #666; padding: 15rpx 0;
}
.filter-item.active {
  color: #3a7bd5; font-weight: bold; position: relative;
}
.filter-item.active:after {
  content: ''; position: absolute; bottom: 0; left: 50%;
  transform: translateX(-50%); width: 60rpx; height: 6rpx;
  background-color: #3a7bd5; border-radius: 3rpx;
}

.record-list { height: calc(100vh - var(--window-top, 0px) - 160rpx); }
.record-item {
  display: flex; justify-content: space-between; align-items: flex-start;
  padding: 25rpx 30rpx; background: #fff; border-radius: 12rpx;
  margin-bottom: 16rpx;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.04);
}
.item-left { display: flex; align-items: center; }
.item-avatar {
  width: 72rpx; height: 72rpx; border-radius: 50%;
  flex-shrink: 0; margin-right: 20rpx;
}
.item-info { display: flex; flex-direction: column; }
.item-title { font-size: 28rpx; color: #333; margin-bottom: 8rpx; }
.item-time { font-size: 24rpx; color: #999; }
.item-settle-info { font-size: 24rpx; color: #E6A23C; margin-top: 6rpx; }
.item-settle-info.settled { color: #67C23A; }
.item-settle-info.revoked { color: #F56C6C; }
.item-settle-info.refund-tip { color: #E6A23C; font-size: 22rpx; }

.item-right { display: flex; flex-direction: column; align-items: flex-end; }
.item-amount { font-size: 32rpx; font-weight: 500; color: #F56C6C; }
.item-tags { display: flex; gap: 8rpx; margin-top: 8rpx; }
.item-status { font-size: 22rpx; }
.item-fee { font-size: 22rpx; color: #999; margin-top: 6rpx; }
.confirm-tip { color: #409EFF !important; }
.confirm-btn {
  margin-top: 12rpx; padding: 8rpx 24rpx;
  background: linear-gradient(135deg, #3a7bd5, #00d2ff);
  border-radius: 24rpx; display: inline-flex; align-items: center;
}
.confirm-btn text { font-size: 22rpx; color: #fff; font-weight: 500; }
.load-more { text-align: center; padding: 30rpx; font-size: 26rpx; color: #999; }
</style>