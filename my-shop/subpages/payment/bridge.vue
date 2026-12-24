<template>
  <view class="bridge-page">
    <view class="content">
      <view v-if="displayTitle" class="brand-name">{{ displayTitle }}</view>
      <view class="pay-amount">¥{{ displayAmount }}</view>
      <view v-if="status === 'loading'" class="status-text">正在准备支付信息，请稍候...</view>
      <view v-else-if="status === 'success'" class="status-text success-text">支付成功，请返回App查看订单状态</view>
      <view v-else-if="status === 'cancelled'" class="status-text error-text">
        你已取消支付
        <text class="sub-hint">可重新发起支付，或返回 App</text>
      </view>
      <view v-else-if="errorMessage" class="status-text error-text">{{ errorMessage }}</view>
    </view>

    <view class="bottom-action" v-if="status !== 'success' && status !== 'cancelled'">
      <button class="pay-btn" :disabled="status === 'loading'" @click="confirmPay">
        {{ status === 'loading' ? '正在准备支付' : '立即支付' }}
      </button>
    </view>

    <view class="bottom-action bottom-action-double" v-else-if="status === 'cancelled'">
      <button class="pay-btn" :class="{ 'btn-glow': status === 'cancelled' }" @click="confirmPay">立即支付</button>
      <button
        class="pay-btn pay-btn-secondary"
        open-type="launchApp"
        :app-parameter="launchAppParam"
      >
        返回 App
      </button>
    </view>

    <view class="bottom-action" v-else>
      <button
        class="pay-btn"
        open-type="launchApp"
        :app-parameter="launchAppParam"
      >
        返回 App
      </button>
    </view>

  </view>
</template>

<script>
function buildWechatPayParams(payData = {}) {
  let nestedPayParams = {}
  if (payData.payParams) {
    try {
      nestedPayParams = typeof payData.payParams === 'string'
        ? JSON.parse(payData.payParams)
        : payData.payParams
    } catch (e) {
      console.error('[桥接支付] 解析 payParams 失败:', e)
    }
  }

  const normalized = {
    timeStamp: payData.timeStamp || payData.timestamp || nestedPayParams.timeStamp || nestedPayParams.timestamp || '',
    nonceStr: payData.nonceStr || nestedPayParams.nonceStr || '',
    package: payData.package || payData.packageStr || payData.packageValue
      || nestedPayParams.package || nestedPayParams.packageStr || nestedPayParams.packageValue || '',
    signType: payData.signType || nestedPayParams.signType || 'RSA',
    paySign: payData.paySign || payData.signature || nestedPayParams.paySign || nestedPayParams.signature || ''
  }

  const missingFields = ['timeStamp', 'nonceStr', 'package', 'paySign'].filter((key) => !normalized[key])
  if (missingFields.length > 0) {
    throw new Error(`支付参数不完整：缺少${missingFields.join('、')}`)
  }

  return normalized
}

function buildVirtualPayParams(payData = {}) {
  const normalized = {
    payType: 'virtual',
    orderNo: payData.orderNo || '',
    signData: payData.signData || '',
    paySign: payData.paySign || '',
    signature: payData.signature || '',
    activitySellingPrice: Number(payData.activitySellingPrice || 0),
    quantity: Number(payData.quantity || payData.buyQuantity || 1)
  }

  const missingFields = ['signData', 'paySign', 'signature'].filter((key) => !normalized[key])
  if (missingFields.length > 0) {
    throw new Error(`支付参数不完整：缺少${missingFields.join('、')}`)
  }

  return normalized
}

function formatFenToYuan(amountFen, quantity = 1) {
  const totalFen = Number(amountFen || 0) * Number(quantity || 1)
  if (!Number.isFinite(totalFen) || totalFen <= 0) {
    return ''
  }
  return (totalFen / 100).toFixed(2)
}

function normalizeNumericLike(value, options = {}) {
  const { forceNumber = false } = options
  if (value === undefined || value === null || value === '') {
    return ''
  }
  const raw = String(value).trim()
  if (!/^-?\d+$/.test(raw)) {
    return raw
  }
  const numericValue = Number(raw)
  if (!Number.isSafeInteger(numericValue)) {
    return raw
  }
  if (forceNumber || raw === String(numericValue)) {
    return numericValue
  }
  return raw
}

function isPaymentCancelError(error) {
  if (!error) {
    return false
  }
  if (error.type === 'cancel') {
    return true
  }
  const rawMessage = [
    error.message,
    error.errMsg,
    error.msg,
    error.error && error.error.errMsg,
    error.error && error.error.message
  ].filter(Boolean).join(' ')
  return /cancel|用户取消|已取消/.test(String(rawMessage))
}

export default {
  data() {
    return {
      bridgeNo: '',
      orderNo: '',
      payAmount: '',
      merchantName: '',
      productName: '',
      bizType: '',
      packageId: '',
      virtualOrderType: '',
      quantity: '1',
      cardType: '',
      targetUserId: '',
      finalPayParams: null,
      status: 'ready',
      errorMessage: '',
      launchAppParam: '',
      pollTimer: null
    }
  },
  computed: {
    isVirtualBizType() {
      return String(this.bizType || '').indexOf('virtual_') === 0
    },
    displayAmount() {
      return this.payAmount || '0.00'
    },
    returnBizType() {
      if (this.isVirtualBizType) {
        return this.bizType
      }
      return 'normal_order'
    },
    displayTitle() {
      // 优先显示商户名称，没有则显示商品名称
      if (this.merchantName) {
        return this.merchantName
      }
      if (this.productName) {
        return this.productName
      }
      return ''
    }
  },
  onLoad(options) {
    console.log('[桥接支付] onLoad 原始参数:', options)
    this.bridgeNo = (options.bridgeNo !== undefined && options.bridgeNo !== null) ? decodeURIComponent(String(options.bridgeNo)) : ''
    this.orderNo = (options.orderNo !== undefined && options.orderNo !== null) ? decodeURIComponent(String(options.orderNo)) : ''
    this.payAmount = (options.payAmount !== undefined && options.payAmount !== null) ? decodeURIComponent(String(options.payAmount)) : ''
    this.merchantName = (options.merchantName !== undefined && options.merchantName !== null) ? decodeURIComponent(String(options.merchantName)) : ''
    this.productName = (options.productName !== undefined && options.productName !== null) ? decodeURIComponent(String(options.productName)) : ''
    this.bizType = (options.bizType !== undefined && options.bizType !== null) ? decodeURIComponent(String(options.bizType)) : ''
    this.packageId = (options.packageId !== undefined && options.packageId !== null) ? decodeURIComponent(String(options.packageId)) : ''
    this.virtualOrderType = (options.orderType !== undefined && options.orderType !== null) ? decodeURIComponent(String(options.orderType)) : ''
    this.quantity = (options.quantity !== undefined && options.quantity !== null) ? decodeURIComponent(String(options.quantity)) : '1'
    this.cardType = (options.cardType !== undefined && options.cardType !== null) ? decodeURIComponent(String(options.cardType)) : ''
    this.targetUserId = (options.targetUserId !== undefined && options.targetUserId !== null) ? decodeURIComponent(String(options.targetUserId)) : ''
    console.log('[桥接支付] onLoad 解析后参数:', {
      bridgeNo: this.bridgeNo,
      orderNo: this.orderNo,
      payAmount: this.payAmount,
      merchantName: this.merchantName,
      productName: this.productName,
      bizType: this.bizType,
      packageId: this.packageId,
      virtualOrderType: this.virtualOrderType,
      quantity: this.quantity,
      cardType: this.cardType,
      targetUserId: this.targetUserId,
      isVirtualBizType: this.isVirtualBizType
    })
    if (!this.bridgeNo && !this.isVirtualBizType) {
      this.status = 'fail'
      this.errorMessage = '支付会话不存在，请返回App重新发起'
      return
    }
    this.launchAppParam = `bridgeNo=${this.bridgeNo}&orderNo=${this.orderNo}&payResult=success&bizType=${this.returnBizType}`
  },
  onUnload() {
    this.stopPolling()
  },
  methods: {
    safeHideLoading() {
      try {
        uni.hideLoading()
      } catch (e) {
        // ignore
      }
    },
    stopPolling() {
      if (this.pollTimer) {
        clearInterval(this.pollTimer)
        this.pollTimer = null
      }
    },
    startVirtualPayPolling(orderNo) {
      if (!orderNo) {
        this.status = 'fail'
        this.errorMessage = '支付订单号不存在，请重新发起支付'
        return
      }

      this.stopPolling()
      let pollTimes = 0
      this.pollTimer = setInterval(async () => {
        pollTimes++
        if (pollTimes > 60) {
          this.stopPolling()
          this.safeHideLoading()
          uni.showToast({
            title: '支付结果确认较慢，请稍后在订单/会员页面查看，若已扣款未到账请联系客服',
            icon: 'none',
            duration: 3000
          })
          return
        }
        try {
          const res = await this.$get(`/virtualPayment/paymentOrder/queryStatus?orderNo=${encodeURIComponent(orderNo)}`, {}, {
            showLoading: false,
            showError: false,
            skipAuthRedirect: true
          })
          if (!res || res.code !== 200) {
            return
          }

          if (res.data == 3) {
            this.stopPolling()
            this.safeHideLoading()
            this.status = 'success'
            this.errorMessage = ''
            this.launchAppParam = `bridgeNo=${this.bridgeNo || ''}&orderNo=${this.orderNo}&payResult=success&bizType=${this.returnBizType}`
          } else if (res.data == 4) {
            this.stopPolling()
            this.safeHideLoading()
            this.status = 'fail'
            this.errorMessage = '支付失败，请返回App重试'
          } else if (res.data == 5) {
            this.stopPolling()
            this.safeHideLoading()
            this.status = 'fail'
            this.errorMessage = '支付已关闭，请重新发起'
          }
        } catch (error) {
          console.error('[桥接支付] 查询虚拟支付状态失败:', error)
        }
      }, 1000)
    },
    async invokeVirtualPayment(payData) {
      const totalAmount = Number(payData.activitySellingPrice || 0) * Number(payData.quantity || 1)
      if (totalAmount < 100) {
        const deviceInfo = uni.getDeviceInfo()
        if (deviceInfo.romName == 'ios') {
          uni.showModal({
            title: '提示',
            content: '苹果设备虚拟支付最低 1元',
            showCancel: true
          })
          return false
        }
      }

      await new Promise((resolve, reject) => {
        uni.requestVirtualPayment({
          signData: payData.signData,
          mode: 'short_series_goods',
          paySig: payData.paySign,
          signature: payData.signature,
          success: resolve,
          fail: reject
        })
      })

      uni.showLoading({
        title: '处理中...'
      })
      this.status = 'loading'
      this.startVirtualPayPolling(payData.orderNo)
      return true
    },
    async prepareVirtualPay(wxCode) {
      console.log('[桥接支付] prepareVirtualPay 开始')
      if (!this.packageId) {
        throw new Error('支付套餐不存在，请返回App重新选择')
      }

      const orderType = Number(this.virtualOrderType || 2)
      const payload = {
        orderType,
        wxCode,
        packageId: normalizeNumericLike(this.packageId),
        quantity: Number(this.quantity || 1)
      }
      if (this.cardType !== '') {
        payload.cardType = normalizeNumericLike(this.cardType, { forceNumber: true })
      }
      if (this.targetUserId !== '') {
        payload.targetUserId = normalizeNumericLike(this.targetUserId)
      }
      if (orderType === 6 && (!payload.targetUserId || !payload.cardType)) {
        throw new Error('赠送对象或卡密类型缺失，请返回App重新选择')
      }

      console.log('[桥接支付] prepareVirtualPay 请求参数:', payload)

      let defaultProductName = '会员订单'
      if (this.bizType === 'virtual_agent_package') {
        defaultProductName = '代理商套餐订单'
      } else if (this.bizType === 'virtual_membership_card_purchase') {
        defaultProductName = '会员卡密订单'
      } else if (this.bizType === 'virtual_agent_card_purchase') {
        defaultProductName = '代理商卡密订单'
      } else if (this.bizType === 'virtual_agent_gift_purchase') {
        defaultProductName = '赠送卡密订单'
      } else if (this.bizType === 'virtual_storage_package') {
        defaultProductName = '存储空间订单'
      }

      const res = await this.$post('/virtualPayment/purchase', payload, {
        showError: false,
        skipAuthRedirect: true
      })
      console.log('[桥接支付] prepareVirtualPay 后端返回:', res)

      if (!res || res.code !== 200 || !res.data) {
        throw new Error((res && res.message) || '获取支付参数失败')
      }

      const payData = res.data
      this.orderNo = payData.orderNo || this.orderNo || ''
      this.payAmount = formatFenToYuan(payData.activitySellingPrice, payData.quantity || payData.buyQuantity) || this.payAmount || ''
      this.productName = payData.productName || this.productName || defaultProductName
      this.launchAppParam = `bridgeNo=${this.bridgeNo || ''}&orderNo=${this.orderNo}&payResult=success&bizType=${this.returnBizType}`
      this.finalPayParams = buildVirtualPayParams(payData)
      this.status = 'prepared'
      console.log('[桥接支付] prepareVirtualPay 完成，finalPayParams:', this.finalPayParams)
    },
    async prepareNormalPay(wxCode) {
      console.log('[桥接支付] prepareNormalPay 开始')
      if (!this.bridgeNo) {
        this.status = 'fail'
        this.errorMessage = '支付会话不存在，请返回App重新发起'
        return
      }

      const res = await this.$post('/payment/bridge/jsapi', {
        bridgeNo: this.bridgeNo,
        code: wxCode
      }, {
        showError: false,
        skipAuthRedirect: true
      })
      console.log('[桥接支付] prepareNormalPay 后端返回:', res)

      if (!res || res.code !== 200 || !res.data) {
        throw new Error((res && res.message) || '获取支付参数失败')
      }

      const payData = res.data
      this.orderNo = payData.orderNo || this.orderNo || ''
      this.payAmount = payData.payAmount || this.payAmount || ''
      this.merchantName = payData.merchantName || this.merchantName || ''
      this.productName = payData.productName || this.productName || ''
      this.launchAppParam = `bridgeNo=${this.bridgeNo}&orderNo=${this.orderNo}&payResult=success&bizType=${this.returnBizType}`
      this.finalPayParams = {
        payType: 'normal',
        ...buildWechatPayParams(payData)
      }
      this.status = 'prepared'
      console.log('[桥接支付] prepareNormalPay 完成，finalPayParams:', this.finalPayParams)
    },
    async preparePay() {
      if (!this.bridgeNo && !this.isVirtualBizType) {
        this.status = 'fail'
        this.errorMessage = '支付会话不存在，请返回App重新发起'
        return
      }

      this.status = 'loading'
      this.errorMessage = ''
      this.finalPayParams = null

      try {
        const wxLoginRes = await new Promise((resolve, reject) => {
          uni.login({
            success: resolve,
            fail: reject
          })
        })
        console.log('[桥接支付] wx.login成功:', wxLoginRes)
        const wxCode = wxLoginRes.code || ''
        console.log('[桥接支付] 准备支付，参数:', {
          isVirtualBizType: this.isVirtualBizType,
          bizType: this.bizType,
          bridgeNo: this.bridgeNo,
          orderNo: this.orderNo,
          virtualOrderType: this.virtualOrderType,
          packageId: this.packageId,
          quantity: this.quantity,
          cardType: this.cardType,
          targetUserId: this.targetUserId
        })

        if (this.isVirtualBizType) {
          await this.prepareVirtualPay(wxCode)
        } else {
          await this.prepareNormalPay(wxCode)
        }
      } catch (error) {
        console.error('[桥接支付] preparePay 失败:', error)
        this.status = 'fail'
        this.errorMessage = (error && error.message) || '支付参数准备失败，请稍后重试'
      }
    },
    async confirmPay() {
      this.errorMessage = ''
      try {
        // 每次点击都重新准备支付参数，避免参数失效或用户取消后无法再次支付
        this.finalPayParams = null
        await this.preparePay()
        if (!this.finalPayParams) {
          throw new Error('支付参数准备失败，请稍后重试')
        }
        if (this.finalPayParams.payType === 'virtual') {
          const launched = await this.invokeVirtualPayment(this.finalPayParams)
          if (launched === false) {
            this.status = 'ready'
          }
          return
        }
        const DouhongPayment = (await import('@/utils/douhongPayment.js')).default
        await DouhongPayment.invokeMiniProgramPayment(this.finalPayParams)
        this.status = 'success'
      } catch (error) {
        console.error('[桥接支付] 支付失败:', error)
        this.safeHideLoading()
        if (isPaymentCancelError(error)) {
          // 微信小程序无法无感自动拉回来源 App，这里退回到手动返回 App 的稳定方案
          this.finalPayParams = null
          this.launchAppParam = `bridgeNo=${this.bridgeNo || ''}&orderNo=${this.orderNo}&payResult=cancel&bizType=${this.returnBizType}`
          this.status = 'cancelled'
          this.errorMessage = ''
          return
        }
        // 其他失败情况，也清理支付参数，让用户可以重试
        this.finalPayParams = null
        this.status = 'fail'
        this.errorMessage = error.message || '支付失败，请返回App重试'
      }
    },
    goBack() {
      if (getCurrentPages().length > 1) {
        uni.navigateBack()
        return
      }
      uni.reLaunch({
        url: '/pages/index/index'
      })
    }
  }
}
</script>

<style scoped>
.bridge-page {
  min-height: 100vh;
  background: #f7f8fa;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 120rpx 48rpx 120rpx;
  box-sizing: border-box;
  position: relative;
}

.content {
  width: 100%;
  text-align: center;
  padding-top: 110rpx;
}

.brand-name {
  font-size: 38rpx;
  color: #111111;
  font-weight: 500;
}

.product-name {
  margin-top: 18rpx;
  font-size: 28rpx;
  color: #666666;
}

.pay-amount {
  margin-top: 24rpx;
  font-size: 96rpx;
  line-height: 1;
  color: #111111;
  font-weight: 700;
}

.status-text {
  margin-top: 36rpx;
  font-size: 28rpx;
  line-height: 1.6;
  color: #666666;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8rpx;
}

.sub-hint {
  font-size: 24rpx;
  color: #999999;
}

.btn-glow {
  animation: btnPulse 1.2s ease-in-out infinite;
}

@keyframes btnPulse {
  0%, 100% {
    box-shadow: 0 0 0 0 rgba(7, 193, 96, 0.5);
  }
  50% {
    box-shadow: 0 0 0 16rpx rgba(7, 193, 96, 0);
  }
}

.success-text {
  color: #0f766e;
}

.error-text {
  color: #b91c1c;
}

.bottom-action {
  width: 100%;
  display: flex;
  justify-content: center;
  align-items: center;
  padding-bottom: 36rpx;
}

.bottom-action-double {
  flex-direction: column;
  gap: 20rpx;
}

.pay-btn {
  width: 420rpx;
  height: 96rpx;
  line-height: 96rpx;
  border-radius: 16rpx;
  font-size: 34rpx;
  font-weight: 600;
  color: #fff;
  background: #07c160;
  border: none;
}

.pay-btn-secondary {
  width: 420rpx;
  color: #07c160;
  background: #ffffff;
  border: 2rpx solid #07c160;
}

.pay-btn[disabled] {
  opacity: 0.7;
}
</style>
