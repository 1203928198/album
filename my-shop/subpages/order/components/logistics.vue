<template>
  <view class="logistics-container">
    <!-- 物流状态 -->
    <view class="logistics-status">
      <view class="status-header">
        <image class="company-icon" :src="logistics.companyIcon"></image>
        <view class="company-info">
          <text class="company-name">{{logistics.company}}</text>
          <text class="order-number">运单号: {{logistics.number}}</text>
        </view>
      </view>
      
      <view class="status-body">
        <view class="timeline">
          <view class="timeline-item" v-for="(item, index) in logistics.timeline" :key="index" 
                :class="{ 'active': index === 0 }">
            <view class="timeline-dot"></view>
            <view class="timeline-line" v-if="index !== logistics.timeline.length - 1"></view>
            <view class="timeline-content">
              <text class="timeline-text">{{item.status}}</text>
              <text class="timeline-time">{{item.time}}</text>
            </view>
          </view>
        </view>
      </view>
    </view>
    
   
  </view>
</template>

<script>
export default {
  data() {
    return {
      logistics: {
        company: '中通快递',
        companyIcon: '/static/zto.png',
        number: 'ZT1234567890',
        timeline: [
          {
            status: '已签收，签收人: 本人',
            time: '2023-06-18 14:30:22'
          },
          {
            status: '快件已到达【广州天河分部】',
            time: '2023-06-18 09:15:33'
          },
          {
            status: '快件已从【广州转运中心】发出',
            time: '2023-06-17 22:10:15'
          },
          {
            status: '快件已到达【广州转运中心】',
            time: '2023-06-17 20:05:42'
          },
          {
            status: '商家已发货',
            time: '2023-06-16 09:15:33'
          }
        ]
      },
      goods: {
        image: '/subpages/order/static/goods-example.jpg',
        title: '新款时尚休闲运动鞋',
        spec: '白色 42码',
        quantity: 1
      },
      order: {
        orderNo: '20230615123456789',
        deliverTime: '2023-06-16 09:15:33'
      }
    }
  },
  methods: {
    copyOrderNo() {
      uni.setClipboardData({
        data: this.order.orderNo,
        success: () => {
          uni.showToast({
            title: '复制成功',
            icon: 'success'
          })
        }
      })
    },
    contactService() {
      uni.showToast({
        title: '即将跳转客服',
        icon: 'none'
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.logistics-container {
  padding: 15px;
  // min-height: 100vh;
  background-color: #f5f5f5;
}

.logistics-status {
  background-color: #fff;
  border-radius: 8px;
  margin-bottom: 10px;
  overflow: hidden;
  
  .status-header {
    display: flex;
    align-items: center;
    padding: 15px;
    border-bottom: 1px solid #f5f5f5;
    
    .company-icon {
      width: 40px;
      height: 40px;
      margin-right: 10px;
    }
    
    .company-info {
      flex: 1;
      
      .company-name {
        display: block;
        font-size: 16px;
        font-weight: bold;
        margin-bottom: 5px;
      }
      
      .order-number {
        display: block;
        font-size: 14px;
        color: #666;
      }
    }
  }
  
  .status-body {
    padding: 15px;
    
    .timeline {
      position: relative;
      padding-left: 20px;
      
      .timeline-item {
        position: relative;
        padding-bottom: 15px;
        
        &.active {
          .timeline-dot {
            background-color: #ff6700;
            border-color: #ff6700;
          }
          
          .timeline-text {
            color: #ff6700;
          }
        }
        
        .timeline-dot {
          position: absolute;
          left: -26px;
          top: 0;
          width: 12px;
          height: 12px;
          border: 2px solid #ccc;
          border-radius: 50%;
          background-color: #fff;
          z-index: 2;
        }
        
        .timeline-line {
          position: absolute;
          left: -20px;
          top: 12px;
          bottom: 0;
          width: 1px;
          background-color: #ccc;
        }
        
        .timeline-content {
          .timeline-text {
            display: block;
            font-size: 14px;
            margin-bottom: 5px;
          }
          
          .timeline-time {
            display: block;
            font-size: 12px;
            color: #999;
          }
        }
      }
    }
  }
}

.goods-info, .order-info {
  background-color: #fff;
  border-radius: 8px;
  margin-bottom: 10px;
  padding: 15px;
  
  .info-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 15px;
    
    .header-title {
      font-size: 16px;
      font-weight: bold;
    }
    
    .header-desc {
      font-size: 12px;
      color: #999;
    }
  }
}

.goods-item {
  display: flex;
  
  .goods-image {
    width: 60px;
    height: 60px;
    border-radius: 4px;
    margin-right: 10px;
  }
  
  .goods-detail {
    flex: 1;
    
    .goods-title {
      display: block;
      font-size: 14px;
      margin-bottom: 5px;
      line-height: 1.4;
    }
    
    .goods-spec {
      display: block;
      font-size: 12px;
      color: #999;
    }
  }
}

.info-item {
  display: flex;
  align-items: center;
  margin-bottom: 10px;
  font-size: 14px;
  
  &:last-child {
    margin-bottom: 0;
  }
  
  .item-label {
    color: #999;
    margin-right: 10px;
    width: 80px;
  }
  
  .item-value {
    flex: 1;
    color: #666;
  }
  
  .copy-btn {
    color: #ff6700;
    font-size: 12px;
    padding: 2px 8px;
    border: 1px solid #ff6700;
    border-radius: 4px;
    margin-left: 10px;
  }
}

.customer-service {
  position: fixed;
  bottom: 20px;
  right: 15px;
  
  .service-btn {
    width: 100px;
    height: 36px;
    background-color: #ff6700;
    border-radius: 18px;
    display: flex;
    justify-content: center;
    align-items: center;
    color: #fff;
    font-size: 14px;
    
    .iconfont {
      margin-right: 5px;
      font-size: 16px;
    }
  }
}
</style>