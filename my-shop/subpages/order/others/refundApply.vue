<!--
  ⚠️ 此页面已作废，请勿使用
  统一使用 /subpages/order/refundApply/refundApply.vue
  @deprecated 2026-02-10
-->
<template>
  <view class="refund-container">
    <!-- 退款商品信息 -->
    <view class="goods-card">
      <view class="card-title">退款商品</view>
      <view class="goods-item">
        <image class="goods-image" :src="goods.image"></image>
        <view class="goods-info">
          <text class="goods-title">{{goods.title}}</text>
          <text class="goods-spec">{{goods.spec}}</text>
          <view class="goods-price">¥{{goods.price}} x{{goods.quantity}}</view>
        </view>
      </view>
    </view>
    
    <!-- 退款类型 -->
    <view class="refund-type">
      <view class="card-title">退款类型</view>
      <radio-group @change="changeRefundType">
        <view class="type-item">
          <label>
            <radio value="refund" :checked="refundType === 'refund'" color="#ff6700"></radio>
            <text>仅退款</text>
          </label>
          <text class="type-desc">未收到货，或与卖家协商同意只退款不退货</text>
        </view>
        <view class="type-item">
          <label>
            <radio value="refundReturn" :checked="refundType === 'refundReturn'" color="#ff6700"></radio>
            <text>退货退款</text>
          </label>
          <text class="type-desc">已收到货，需要退换已收到的货物</text>
        </view>
      </radio-group>
    </view>
    
    <!-- 退款金额 -->
    <view class="refund-amount">
      <view class="card-title">退款金额</view>
      <view class="amount-input">
        <text class="symbol">¥</text>
        <input type="digit" v-model="refundAmount" placeholder="请输入退款金额">
        <text class="hint">最多¥{{goods.totalPrice}}</text>
      </view>
    </view>
    
    <!-- 退款原因 -->
    <view class="refund-reason">
      <view class="card-title">退款原因</view>
      <picker @change="bindReasonChange" :value="reasonIndex" :range="reasons" range-key="name">
        <view class="picker">
          <text class="reason-text">{{reasons[reasonIndex].name}}</text>
          <text class="iconfont icon-arrow-right"></text>
        </view>
      </picker>
    </view>
    
    <!-- 退款说明 -->
    <view class="refund-desc">
      <view class="card-title">退款说明</view>
      <textarea v-model="refundDesc" placeholder="选填，请详细描述退款原因，有助于快速处理退款" class="desc-textarea"></textarea>
    </view>
    
    <!-- 上传凭证 -->
    <view class="refund-proof">
      <view class="card-title">上传凭证 <text class="sub-title">(最多3张)</text></view>
      <view class="proof-images">
        <view class="image-item" v-for="(img, index) in proofImages" :key="index">
          <image :src="img" class="proof-image"></image>
          <text class="iconfont icon-close" @click="removeImage(index)"></text>
        </view>
        <view class="upload-btn" @click="chooseImage" v-if="proofImages.length < 3">
          <text class="iconfont icon-camera"></text>
          <text class="upload-text">上传凭证</text>
        </view>
      </view>
    </view>
    
    <!-- 提交按钮 -->
    <view class="submit-btn" @click="submitRefund">
      提交申请
    </view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      goods: {
        image: '/subpages/order/static/goods-example.jpg',
        title: '新款时尚休闲运动鞋',
        spec: '白色 42码',
        price: '199.00',
        quantity: 2,
        totalPrice: '398.00'
      },
      refundType: 'refund',
      refundAmount: '398.00',
      reasonIndex: 0,
      reasons: [
        { name: '不想要了', value: 'dont_want' },
        { name: '商品信息描述不符', value: 'not_match' },
        { name: '质量问题', value: 'quality' },
        { name: '卖家发错货', value: 'wrong_goods' },
        { name: '其他', value: 'other' }
      ],
      refundDesc: '',
      proofImages: []
    }
  },
  methods: {
    changeRefundType(e) {
      this.refundType = e.detail.value
    },
    bindReasonChange(e) {
      this.reasonIndex = e.detail.value
    },
    chooseImage() {
      uni.chooseImage({
        count: 3 - this.proofImages.length,
        sizeType: ['compressed'],
        sourceType: ['album', 'camera'],
        success: (res) => {
          this.proofImages = this.proofImages.concat(res.tempFilePaths)
        }
      })
    },
    removeImage(index) {
      this.proofImages.splice(index, 1)
    },
    submitRefund() {
      if (!this.refundAmount) {
        uni.showToast({
          title: '请输入退款金额',
          icon: 'none'
        })
        return
      }
      
      if (parseFloat(this.refundAmount) > parseFloat(this.goods.totalPrice)) {
        uni.showToast({
          title: '退款金额不能超过订单金额',
          icon: 'none'
        })
        return
      }
      
      uni.showLoading({
        title: '提交中...'
      })
      
      // 模拟提交
      setTimeout(() => {
        uni.hideLoading()
        uni.showToast({
          title: '提交成功',
          icon: 'success'
        })
        
        setTimeout(() => {
          uni.navigateBack()
        }, 1500)
      }, 2000)
    }
  }
}
</script>

<style lang="scss" scoped>
.refund-container {
  padding: 15px;
  padding-bottom: 80px;
  min-height: 100vh;
  background-color: #f5f5f5;
}

.card-title {
  font-size: 16px;
  font-weight: bold;
  margin-bottom: 15px;
  color: #333;

}

.goods-card {
  background-color: #fff;
  border-radius: 8px;
  padding: 15px;
  margin-bottom: 10px;
  
  .goods-item {
    display: flex;
    
    .goods-image {
      width: 80px;
      height: 80px;
      border-radius: 4px;
      margin-right: 10px;
    }
    
    .goods-info {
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
        margin-bottom: 5px;
      }
      
      .goods-price {
        color: #ff6700;
        font-size: 14px;
      }
    }
  }
}

.refund-type {
  background-color: #fff;
  border-radius: 8px;
  padding: 15px;
  margin-bottom: 10px;
  
  .type-item {
    margin-bottom: 15px;
    
    label {
      display: flex;
      align-items: center;
      margin-bottom: 5px;
      
      text {
        margin-left: 5px;
      }
    }
    
    .type-desc {
      display: block;
      font-size: 12px;
      color: #999;
      padding-left: 22px;
    }
  }
}

.refund-amount {
  background-color: #fff;
  border-radius: 8px;
  padding: 15px;
  margin-bottom: 10px;
  
  .amount-input {
    display: flex;
    align-items: center;
    border-bottom: 1px solid #eee;
    padding-bottom: 10px;
    
    .symbol {
      font-size: 18px;
      color: #ff6700;
      margin-right: 5px;
    }
    
    input {
      flex: 1;
      font-size: 16px;
    }
    
    .hint {
      font-size: 12px;
      color: #999;
    }
  }
}

.refund-reason {
  background-color: #fff;
  border-radius: 8px;
  padding: 15px;
  margin-bottom: 10px;
  
  .picker {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 10px 0;
    border-bottom: 1px solid #eee;
    
    .reason-text {
      font-size: 14px;
    }
    
    .iconfont {
      color: #999;
      font-size: 14px;
    }
  }
}

.refund-desc {
  background-color: #fff;
  border-radius: 8px;
  padding: 15px;
  margin-bottom: 10px;
  
  .desc-textarea {
    width: 100%;
    height: 80px;
    font-size: 14px;
    padding: 5px;
    box-sizing: border-box;
    border: 1px solid #eee;
    border-radius: 4px;
  }
}

.refund-proof {
  background-color: #fff;
  border-radius: 8px;
  padding: 15px;
  margin-bottom: 10px;
  
  .sub-title {
    font-size: 12px;
    color: #999;
    font-weight: normal;
  }
  
  .proof-images {
    display: flex;
    flex-wrap: wrap;
    
    .image-item {
      width: 80px;
      height: 80px;
      margin-right: 10px;
      margin-bottom: 10px;
      position: relative;
      
      .proof-image {
        width: 100%;
        height: 100%;
        border-radius: 4px;
      }
      
      .iconfont {
        position: absolute;
        top: -8px;
        right: -8px;
        color: #ff6700;
        background-color: #fff;
        border-radius: 50%;
        width: 16px;
        height: 16px;
        display: flex;
        justify-content: center;
        align-items: center;
        font-size: 12px;
      }
    }
    
    .upload-btn {
      width: 80px;
      height: 80px;
      border: 1px dashed #ccc;
      border-radius: 4px;
      display: flex;
      flex-direction: column;
      justify-content: center;
      align-items: center;
      
      .iconfont {
        font-size: 24px;
        color: #999;
        margin-bottom: 5px;
      }
      
      .upload-text {
        font-size: 12px;
        color: #999;
      }
    }
  }
}

.submit-btn {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  height: 50px;
  background-color: #ff6700;
  color: #fff;
  display: flex;
  justify-content: center;
  align-items: center;
  font-size: 16px;
}
</style>