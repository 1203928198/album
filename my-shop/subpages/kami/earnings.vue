<template>
  <view class="earnings-page">
    <view class="header">
      <text class="title">收益明细</text>
      <text class="total">累计收益: ¥{{totalEarnings}}</text>
    </view>
    
    <view class="time-filter">
      <picker mode="date" fields="month" @change="monthChange">
        <view class="month-picker">
          <text>{{currentMonth}}</text>
          <image class="arrow-down" src="/static/images/arrow-down.png"></image>
        </view>
      </picker>
    </view>
    
    <view class="earnings-tabs">
      <view 
        v-for="(tab, index) in tabs" 
        :key="index"
        class="tab-item"
        :class="{active: currentTab === index}"
        @click="switchTab(index)"
      >
        <text>{{tab}}</text>
      </view>
    </view>
    
    <view class="earnings-list">
      <view class="earnings-item" v-for="item in filteredEarnings" :key="item.id">
        <view class="earnings-left">
          <text class="earnings-type">{{item.type}}</text>
          <text class="earnings-time">{{item.time}}</text>
        </view>
        <view class="earnings-right">
          <text class="earnings-amount">+{{item.amount}}</text>
          <text class="earnings-status">{{item.status}}</text>
        </view>
      </view>
    </view>
    
    <view class="empty-tip" v-if="filteredEarnings.length === 0">
      <image class="empty-icon" src="/static/images/empty.png"></image>
      <text class="empty-text">暂无收益记录</text>
    </view>
  </view>
</template>

<script>
export default {
  data() {
    const now = new Date()
    const currentMonth = `${now.getFullYear()}-${(now.getMonth() + 1).toString().padStart(2, '0')}`
    
    return {
      currentTab: 0,
      tabs: ['全部', '卡密销售', '下级分成', '团队奖励'],
      currentMonth: currentMonth,
      totalEarnings: 3845.50,
      earningsList: [
        {
          id: 1,
          type: '卡密销售',
          time: '2023-05-15 14:30',
          amount: '128.00',
          status: '已结算',
          tabIndex: 1
        },
        {
          id: 2,
          type: '下级分成',
          time: '2025-06-9 10:15',
          amount: '56.50',
          status: '已结算',
          tabIndex: 2
        },
      ]
    }
  },
  computed: {
    filteredEarnings() {
      let list = this.earningsList.filter(item => {
        return item.time.startsWith(this.currentMonth)
      })
      
      if (this.currentTab > 0) {
        list = list.filter(item => item.tabIndex === this.currentTab)
      }
      console.log('list',list)
      return list
    }
  },
  methods: {
    monthChange(e) {
      this.currentMonth = e.detail.value
    },
    switchTab(index) {
      this.currentTab = index
    }
  }
}
</script>

<style lang="scss" scoped>
.earnings-page {
  padding-bottom: 30rpx;
  min-height: 100vh;
  background-color: #f7f7f7;
}

.header {
  padding: 30rpx;
  background-color: #2b9939;
  color: #fff;
  
  .title {
    font-size: 36rpx;
    font-weight: bold;
    display: block;
    margin-bottom: 10rpx;
  }
  
  .total {
    font-size: 28rpx;
    opacity: 0.9;
  }
}

.time-filter {
  padding: 20rpx 30rpx;
  background-color: #fff;
  border-bottom: 1rpx solid #f0f0f0;
  
  .month-picker {
    display: flex;
    align-items: center;
    width: 200rpx;
    padding: 10rpx 20rpx;
    border: 1rpx solid #e0e0e0;
    border-radius: 30rpx;
    
    .arrow-down {
      width: 24rpx;
      height: 24rpx;
      margin-left: 10rpx;
    }
  }
}

.earnings-tabs {
  display: flex;
  background-color: #fff;
  padding: 0 30rpx;
  
  .tab-item {
    flex: 1;
    text-align: center;
    padding: 25rpx 0;
    font-size: 28rpx;
    color: #666;
    position: relative;
    
    &.active {
      color: #2b9939;
      font-weight: bold;
      
      &::after {
        content: '';
        position: absolute;
        bottom: 0;
        left: 50%;
        transform: translateX(-50%);
        width: 80rpx;
        height: 4rpx;
        background-color: #2b9939;
        border-radius: 2rpx;
      }
    }
  }
}

.earnings-list {
  padding: 20rpx;
  
  .earnings-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 25rpx;
    background-color: #fff;
    border-radius: 12rpx;
    margin-bottom: 20rpx;
    
    .earnings-left {
      .earnings-type {
        display: block;
        font-size: 30rpx;
        color: #333;
        margin-bottom: 8rpx;
      }
      
      .earnings-time {
        font-size: 24rpx;
        color: #999;
      }
    }
    
    .earnings-right {
      text-align: right;
      
      .earnings-amount {
        display: block;
        font-size: 32rpx;
        color: #f56c6c;
        font-weight: bold;
        margin-bottom: 5rpx;
      }
      
      .earnings-status {
        font-size: 24rpx;
        color: #2b9939;
        background-color: #e8f5e9;
        padding: 3rpx 10rpx;
        border-radius: 10rpx;
      }
    }
  }
}

.empty-tip {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 100rpx 0;
  
  .empty-icon {
    width: 200rpx;
    height: 200rpx;
    opacity: 0.5;
    margin-bottom: 30rpx;
  }
  
  .empty-text {
    font-size: 28rpx;
    color: #999;
  }
}
</style>