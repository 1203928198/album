<template>
  <view class="logistics-edit-container">
    <view class="edit-title">请认真核对快递单号</view>
    <view class="edit-tip">确认后，快递单号不可修改</view>
    <view class="form-item">
      <text class="label">快递单号</text>
      <view class="input-scan-row">
        <input class="input" v-model="logisticsNo" placeholder="请输入物流单号" :disabled="isConfirmed" />
        <button class="scan-btn" @click="scanCode">
          <uni-icons type="scan" size="22" color="#007aff" />
        </button>
      </view>
    </view>
    <view class="form-item">
      <text class="label">物流公司</text>
      <view class="company-select-row" @click="showCompanyPicker = true">
        <text class="picker-value" :class="{ 'placeholder': companyIndex < 0 }">{{ companyIndex >= 0 ? companyList[companyIndex] : '请选择物流公司' }}</text>
        <view class="company-arrow-wrap">
          <text class="company-arrow">&gt;</text>
        </view>
      </view>
      <uni-popup ref="companyPopup" type="bottom">
        <view class="company-action-sheet">
          <view v-for="(item, idx) in companyList" :key="idx" class="company-action-item" @click="selectCompany(idx)">
            {{ item }}
          </view>
          <view class="company-action-cancel" @click="closeCompanyPopup">取消</view>
        </view>
      </uni-popup>
    </view>
    <view class="bottom-btn-bar">
      <button class="save-btn" @click="save">提交</button>
    </view>
  </view>
</template>

<script>
import uniIcons from '@/components/UniIconsLite/UniIconsLite.vue'
import uniPopup from '@/components/UniPopupLite/UniPopupLite.vue'
import { shipOrder } from '@/api/logistics.js'

export default {
  data() {
    return {
      orderNo: '', // 订单号
      companyList: ['顺丰速运', '中通快递', '圆通速递', '申通快递', '韵达快递', '京东物流', '邮政EMS', '极兔速递', '百世快递'],
      companyIndex: -1, // 默认未选择
      logisticsNo: '',
      showCompanyPicker: false,
      isConfirmed: false,
      submitting: false
    }
  },
  components: {
    uniIcons,
    uniPopup
  },
  onLoad(options) {
    if (options.orderNo) {
      this.orderNo = options.orderNo
    }
  },
  methods: {
    onCompanyChange(e) {
      this.companyIndex = e.detail.value
      this.showCompanyPicker = false
    },
    scanCode() {
      // 调用扫码API
      uni.scanCode({
        success: (res) => {
          this.logisticsNo = res.result
        }
      })
    },
    async save() {
      // 表单验证
      if (!this.orderNo) {
        uni.showToast({ title: '订单号不能为空', icon: 'none' })
        return
      }
      if (this.companyIndex < 0) {
        uni.showToast({ title: '请选择物流公司', icon: 'none' })
        return
      }
      if (!this.logisticsNo) {
        uni.showToast({ title: '请输入物流单号', icon: 'none' })
        return
      }

      if (this.submitting) return
      this.submitting = true

      uni.showLoading({ title: '提交中...' })

      try {
        const res = await shipOrder({
          orderNo: this.orderNo,
          logisticsCompany: this.companyList[this.companyIndex],
          trackingNo: this.logisticsNo
        })

        uni.hideLoading()

        if (res.code === 200) {
          this.isConfirmed = true
          uni.showToast({ title: '发货成功', icon: 'success' })
          setTimeout(() => {
            // 返回并刷新订单列表
            uni.$emit('refreshOrderList')
            uni.navigateBack()
          }, 1500)
        } else {
          uni.showToast({ title: res.message || '发货失败', icon: 'none' })
        }
      } catch (err) {
        uni.hideLoading()
        console.error('发货失败:', err)
        uni.showToast({ title: '网络错误，请重试', icon: 'none' })
      } finally {
        this.submitting = false
      }
    },
    selectCompany(idx) {
      this.companyIndex = idx
      this.$refs.companyPopup.close()
    },
    closeCompanyPopup() {
      this.$refs.companyPopup.close()
    }
  },
  watch: {
    showCompanyPicker(val) {
      if (val) {
        this.$nextTick(() => {
          this.$refs.companyPopup.open()
          this.showCompanyPicker = false
        })
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.logistics-edit-container {
  background: #f7f7f7;
  min-height: 100vh;
  padding: 32rpx;
}
.edit-title {
  font-size: 32rpx;
  font-weight: bold;
  margin-bottom: 32rpx;
  color: #222;
}
.edit-tip {
  color: #999;
  font-size: 22rpx;
  margin-bottom: 18rpx;
  margin-top: -18rpx;
}
.form-item {
  background: #fff;
  border-radius: 12rpx;
  padding: 24rpx 20rpx;
  margin-bottom: 24rpx;
  display: flex;
  align-items: center;
}
.label {
  width: 140rpx;
  color: #666;
  font-size: 26rpx;
}
.picker-value, .input {
  flex: 1;
  font-size: 26rpx;
  color: #222;
  padding-left: 12rpx;
}
.input {
  border: none;
  background: transparent;
  outline: none;
}
.input[disabled] {
  background: #f5f5f5;
  color: #bbb;
}
.bottom-btn-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  background: #fff;
  padding: 16rpx 32rpx calc(env(safe-area-inset-bottom) + 16rpx) 32rpx;
  box-shadow: 0 -2rpx 8rpx rgba(0,0,0,0.04);
  z-index: 99;
}
.save-btn {
  width: 100%;
  height: 88rpx;
  background: #FFD600;
  color: #222;
  font-size: 30rpx;
  border-radius: 44rpx;
  border: none;
  box-shadow: none;
  margin-top: 0;
}
.input-scan-row {
  display: flex;
  align-items: center;
}
.scan-btn {
  background: none;
  border: none;
  padding: 0 0 0 12rpx;
  display: flex;
  align-items: center;
}
.company-select-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  cursor: pointer;
  padding-right: 0;
  position: relative;
}
.picker-value {
  flex: 1;
  font-size: 26rpx;
  color: #222;
  padding-left: 12rpx;
  text-align: left;
  &.placeholder {
    color: #999;
  }
}
.company-arrow-wrap {
  position: absolute;
  right: 0;
  top: 50%;
  transform: translateY(-50%);
  display: flex;
  align-items: center;
}
.company-arrow {
  color: #bbb;
  font-size: 28rpx;
  margin-left: 8rpx;
}
.company-action-sheet {
  background: #fff;
  border-top-left-radius: 24rpx;
  border-top-right-radius: 24rpx;
  padding-bottom: env(safe-area-inset-bottom);
}
.company-action-item {
  padding: 32rpx 0;
  text-align: center;
  font-size: 30rpx;
  color: #222;
  border-bottom: 1rpx solid #f5f5f5;
}
.company-action-item:last-child {
  border-bottom: none;
}
.company-action-cancel {
  padding: 32rpx 0;
  text-align: center;
  font-size: 30rpx;
  color: #007aff;
  font-weight: bold;
}
</style> 
