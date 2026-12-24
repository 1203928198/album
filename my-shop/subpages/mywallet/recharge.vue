<template>
  <scroll-view scroll-y class="recharge-container" :style="{ height: 'calc(100vh - var(--window-top, 0px))' }"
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
    
    <view class="recharge-content">
      <view class="balance-info">
        <text class="label">当前余额</text>
        <text class="amount">¥ {{ currentBalance || '0.00' }}</text>
      </view>
      
      <view class="amount-section">
        <view class="section-title">充值金额</view>
        <view class="amount-list">
          <view 
            class="amount-item" 
            v-for="(item, index) in amountList" 
            :key="index"
            :class="{active: selectedAmount === item}"
            @click="selectAmount(item)"
          >
            <text class="item-text">¥{{ item }}</text>
          </view>
          <view class="amount-item custom-amount" :class="{active: isCustomAmount}">
            <input 
              type="number" 
              placeholder="其他金额" 
              v-model="customAmount"
              @focus="handleCustomFocus"
              @blur="handleCustomBlur"
              placeholder-class="placeholder"
            />
          </view>
        </view>
      </view>
      
      <view class="payment-section">
        <view class="section-title">支付方式</view>
        <view class="payment-list">
          <view 
            class="payment-item" 
            v-for="(item, index) in paymentMethods" 
            :key="index"
            :class="{active: selectedPayment === item.value}"
            @click="selectPayment(item.value)"
          >
            <view class="payment-left">
              <image :src="item.icon" class="payment-icon" mode="aspectFit"></image>
              <text class="payment-name">{{ item.name }}</text>
            </view>
            <u-icon 
              name="checkmark" 
              size="32" 
              color="#3a7bd5"
              v-if="selectedPayment === item.value"
            ></u-icon>
          </view>
        </view>
      </view>
      
      <button 
        class="submit-btn" 
        :disabled="!canSubmit" 
        @click="submitRecharge"
      >
        立即充值 ¥{{ rechargeAmount || '0.00' }}
      </button>
    </view>
  </scroll-view>
</template>

<script>
  export default {
    data() {
      return {
        currentBalance: '0.00',
        amountList: [100, 200, 500, 1000, 2000, 3000],
        selectedAmount: null,
        customAmount: '',
        isCustomAmount: false,
        paymentMethods: [
          {
            name: '微信支付',
            value: 'wechat',
            icon: '/static/payment/wechat.png'
          },
          {
            name: '支付宝',
            value: 'alipay',
            icon: 'https://qaw.wwyxc.xyz/api/files/images/public/alipay.png'
          },
          {
            name: '银行卡',
            value: 'bank',
            icon: '/static/payment/bank.png'
          }
        ],
        selectedPayment: 'wechat',
        loading: false
      }
    },
    computed: {
      rechargeAmount() {
        if (this.isCustomAmount) {
          return this.customAmount ? parseFloat(this.customAmount) : 0;
        }
        return this.selectedAmount || 0;
      },
      canSubmit() {
        const amount = this.rechargeAmount;
        return amount > 0 && this.selectedPayment;
      }
    },
    onLoad() {
      this.getBalance();
    },
    methods: {

      // 获取余额
      async getBalance() {
        this.loading = true;
        try {
          const res = await this.$get('/wallet/overview', {}, {
            showLoading: false
          });

          if (res.code === 200 && res.data) {
            this.currentBalance = res.data.selfBalance || '0.00';
          }
        } catch (error) {
          console.error('获取余额失败:', error);
          uni.showToast({
            title: '加载余额失败',
            icon: 'none'
          });
        } finally {
          this.loading = false;
        }
      },
      
      // 选择金额
      selectAmount(amount) {
        this.selectedAmount = amount;
        this.isCustomAmount = false;
        this.customAmount = '';
      },
      
      // 处理自定义金额获取焦点
      handleCustomFocus() {
        this.isCustomAmount = true;
        this.selectedAmount = null;
      },
      
      // 处理自定义金额失去焦点
      handleCustomBlur() {
        if (!this.customAmount) {
          this.isCustomAmount = false;
        }
      },
      
      // 选择支付方式
      selectPayment(method) {
        this.selectedPayment = method;
      },

      // 提交充值
      async submitRecharge() {
        if (!this.canSubmit) {
          uni.showToast({
            title: '请填写完整信息',
            icon: 'none'
          });
          return;
        }

        // 验证金额
        const amount = this.rechargeAmount;
        if (amount <= 0) {
          uni.showToast({
            title: '请输入正确的充值金额',
            icon: 'none'
          });
          return;
        }

        // 转换支付方式为对应的数字
        const payMethodMap = {
          'wechat': 1,   // 微信支付
          'alipay': 2,   // 支付宝
          'bank': 3      // 银行卡
        };

        const payMethod = payMethodMap[this.selectedPayment];
        if (!payMethod) {
          uni.showToast({
            title: '请选择支付方式',
            icon: 'none'
          });
          return;
        }

        console.log('[充值] 提交参数:', { amount, payMethod, selectedPayment: this.selectedPayment });

        uni.showLoading({
          title: '跳转支付中...',
          mask: true
        });

        try {
          const res = await this.$post('/wallet/recharge', {
            amount: amount,
            payMethod: payMethod  // 使用正确的字段名
          });

          uni.hideLoading();

          console.log('[充值] 后端响应:', res);

          if (res.code === 200) {
            // 后端返回支付订单信息，根据支付方式调起支付
            if (res.data && res.data.paymentUrl) {
              // 跳转到支付页面或调起支付
              // 这里简化处理，实际项目中需要根据支付方式调起对应的支付SDK
              uni.showModal({
                title: '充值成功',
                content: `您已成功发起充值¥${amount}`,
                showCancel: false,
                success: () => {
                  // 刷新余额
                  this.getBalance();
                  // 可以选择返回或停留在当前页面
                  uni.navigateBack();
                }
              });
            } else {
              // 充值成功
              uni.showModal({
                title: '充值成功',
                content: `您已成功充值¥${amount}`,
                showCancel: false,
                success: () => {
                  this.getBalance();
                  uni.navigateBack();
                }
              });
            }
          } else {
            uni.showToast({
              title: res.message || '充值失败',
              icon: 'none'
            });
          }
        } catch (error) {
          uni.hideLoading();
          console.error('充值失败:', error);
          uni.showToast({
            title: error.message || '充值失败，请重试',
            icon: 'none'
          });
        }
      }
    }
  }
</script>

<style lang="scss" scoped>
  .recharge-container {
    padding: 0 20rpx;
    background-color: #f5f5f5;
    box-sizing: border-box;
  }


	/* 内容区域 */
  .recharge-content {
    background-color: #fff;
    border-radius: 16rpx;
    padding: 30rpx;
    margin-top: 30rpx;
    box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
    box-sizing: border-box;
  }
  
  .balance-info {
    text-align: center;
    margin-bottom: 50rpx;
  }
  
  .balance-info .label {
    font-size: 28rpx;
    color: #999;
  }
  
  .balance-info .amount {
    display: block;
    font-size: 48rpx;
    font-weight: bold;
    color: #FF6A00;
    margin-top: 15rpx;
  }
  
  /* 金额选择 */
  .amount-section {
    margin-bottom: 50rpx;
  }
  
  .section-title {
    font-size: 28rpx;
    color: #666;
    margin-bottom: 30rpx;
    font-weight: bold;
  }
  
  .amount-list {
    display: flex;
    flex-wrap: wrap;
    margin: 0 -10rpx;
  }
  
  .amount-item {
    width: calc(33.33% - 20rpx);
    margin: 0 10rpx 20rpx;
    height: 100rpx;
    line-height: 100rpx;
    text-align: center;
    background-color: #f9f9f9;
    border-radius: 8rpx;
    font-size: 32rpx;
    color: #333;
    box-sizing: border-box;
  }
  
  .amount-item.active {
    background-color: #E6F2FF;
    border: 1rpx solid #3a7bd5;
    color: #3a7bd5;
  }
  
  .custom-amount {
    position: relative;
  }
  
  .custom-amount input {
    width: 100%;
    height: 100%;
    text-align: center;
    font-size: 32rpx;
    background: transparent;
    border: none;
    outline: none;
  }
  
  .placeholder {
    color: #ccc;
  }
  
  /* 支付方式 */
  .payment-list {
    margin: 0 -30rpx;
  }
  
  .payment-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 25rpx 30rpx;
    border-bottom: 1rpx solid #f5f5f5;
  }
  
  .payment-left {
    display: flex;
    align-items: center;
  }
  
  .payment-icon {
    width: 50rpx;
    height: 50rpx;
    margin-right: 20rpx;
  }
  
  .payment-name {
    font-size: 30rpx;
    color: #333;
  }
  
  .payment-item.active {
    background-color: #f9f9f9;
  }
  
  /* 提交按钮 */
  .submit-btn {
    height: 90rpx;
    line-height: 90rpx;
    background-color: #3a7bd5;
    color: #fff;
    font-size: 34rpx;
    border-radius: 45rpx;
    margin-top: 60rpx;
    border: none;
  }
  
  .submit-btn[disabled] {
    background-color: #ccc;
    color: #fff;
  }
</style>