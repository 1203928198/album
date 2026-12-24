<template>
  <view class="return-shipping-container">
    <!-- 收件人信息卡片 -->
    <view class="recipient-card" v-if="sellerAddress">
      <view class="recipient-left">
        <view class="recipient-tag">
          <text class="tag-icon">寄</text>
        </view>
        <view class="recipient-info">
          <text class="recipient-name">{{ sellerAddress.name }} {{ sellerAddress.phone }}</text>
          <text class="recipient-address">{{ sellerAddress.fullAddress }}</text>
        </view>
      </view>
      <view class="recipient-copy" @click="copySellerAddress">
        <text class="copy-text">复制</text>
      </view>
    </view>
    <view class="recipient-card loading-card" v-else>
      <text class="loading-text">加载卖家地址中...</text>
    </view>

    <!-- 物流输入卡片 -->
    <view class="logistics-card">
      <!-- 快递单号 -->
      <view class="popup-form-row">
        <text class="input-label">快递单号</text>
        <view class="input-container">
          <input
            class="input-field input-underline"
            v-model="trackingNumber"
            placeholder="请填写"
          />
          <button class="scan-btn" @click="scanCode">
            <uni-icons type="scan" size="22" color="#007aff" />
          </button>
        </view>
      </view>

      <!-- 快递公司 -->
      <view class="popup-form-row">
        <text class="input-label">快递公司</text>
        <view class="express-selector" @click="selectExpress">
          <text class="express-text">{{ selectedExpress || '请选择' }}</text>
          <text class="express-arrow">></text>
        </view>
      </view>

      <!-- 备注 -->
      <view class="popup-form-row">
        <text class="input-label">备注</text>
        <view class="input-container">
          <input
            class="input-field"
            v-model="remark"
            placeholder="可选填写备注"
            style="margin-right: 0"
          />
        </view>
      </view>
    </view>

    <!-- 底部按钮 -->
    <view class="footer-bar">
      <button class="footer-btn ghost" :disabled="pickupSubmitting" @click="bookReturnPickup">
        {{ pickupSubmitting ? '预约中...' : '预约退货取件' }}
      </button>
      <button class="footer-btn submit" :disabled="submitting" @click="submitShipping">
        {{ submitting ? '提交中...' : '提交' }}
      </button>
    </view>

    <!-- 快递公司选择弹窗 -->
    <view class="express-modal" v-if="showExpressModal" @click="showExpressModal = false">
      <view class="express-modal-content" @click.stop>
        <view class="express-modal-header">
          <text class="express-modal-title">选择快递公司</text>
          <text class="express-modal-close" @click="showExpressModal = false">×</text>
        </view>
        <view class="express-list">
          <view
            class="express-item"
            v-for="express in expressList"
            :key="express.id"
            @click="selectExpressCompany(express)"
          >
            <text class="express-name">{{ express.name }}</text>
            <text class="express-check" v-if="selectedExpress === express.name">✓</text>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script>
// 引入uni-icons组件
import uniIcons from '@/components/UniIconsLite/UniIconsLite.vue';
import { createReturnPickup } from '@/api/logistics.js';

export default {
  // 注册组件
  components: {
    uniIcons
  },
  data() {
    return {
      refundNo: '',
      trackingNumber: '',
      selectedExpress: '',
      remark: '',
      showExpressModal: false,
      submitting: false,
      pickupSubmitting: false,
      sellerAddress: null,
      expressList: [
        { id: '1', name: '顺丰速运' },
        { id: '2', name: '圆通速递' },
        { id: '3', name: '中通快递' },
        { id: '4', name: '申通快递' },
        { id: '5', name: '韵达速递' },
        { id: '6', name: '百世快递' },
        { id: '7', name: '邮政快递' },
        { id: '8', name: '京东物流' },
        { id: '9', name: '德邦快递' },
        { id: '10', name: 'EMS' },
        { id: '11', name: '极兔速递' }
      ]
    }
  },
  onLoad(options) {
    if (options.refundNo) {
      this.refundNo = options.refundNo;
      this.loadSellerAddress();
    } else {
      uni.showToast({
        title: '参数错误',
        icon: 'none'
      });
      setTimeout(() => {
        uni.navigateBack();
      }, 1500);
    }
  },
  methods: {
    // 复制卖家地址
    copySellerAddress() {
      if (!this.sellerAddress) return;
      const addr = this.sellerAddress;
      const text = `${addr.name} ${addr.phone}\n${addr.fullAddress}`;
      uni.setClipboardData({
        data: text,
        success: () => {
          uni.showToast({ title: '地址已复制', icon: 'success' });
        }
      });
    },
    // 加载卖家退货地址
    async loadSellerAddress() {
      try {
        const res = await this.$get(`/order/return/address/${this.refundNo}`);
        if (res.code === 200 && res.data) {
          this.sellerAddress = res.data;
        } else {
          uni.showToast({
            title: res.msg || '获取地址失败',
            icon: 'none'
          });
        }
      } catch (error) {
        console.error('加载卖家地址失败:', error);
        uni.showToast({
          title: '加载地址失败',
          icon: 'none'
        });
      }
    },
    selectExpress() {
      this.showExpressModal = true;
    },
    selectExpressCompany(express) {
      this.selectedExpress = express.name;
      this.showExpressModal = false;
    },
    scanCode() {
      uni.scanCode({
        success: (res) => {
          this.trackingNumber = res.result;
        },
      });
    },
    async bookReturnPickup() {
      if (!this.sellerAddress || !this.sellerAddress.name || !this.sellerAddress.phone) {
        uni.showToast({ title: '卖家退货地址不完整', icon: 'none' });
        return;
      }
      this.pickupSubmitting = true;
      try {
        let send = null;
        const addrRes = await this.$get('/address/list', { addressType: 0 }, { showLoading: false, showError: false });
        const list = (addrRes && addrRes.data) || [];
        send = (Array.isArray(list) ? list : []).find((a) => a.isDefault === 1) || (list && list[0]);
        if (!send || !send.name || !(send.phone || send.mobile)) {
          uni.showToast({ title: '请先完善自己的收货地址作为寄件信息', icon: 'none' });
          return;
        }
        const rec = this.sellerAddress;
        const res = await createReturnPickup({
          orderNo: this.refundNo,
          company: this.selectedExpress || '',
          sendName: send.name,
          sendMobile: send.phone || send.mobile,
          sendProvince: send.province || '',
          sendCity: send.city || '',
          sendArea: send.area || '',
          sendAddress: send.detail || send.address || '',
          recName: rec.name,
          recMobile: rec.phone,
          recProvince: rec.province || '',
          recCity: rec.city || '',
          recArea: rec.area || rec.district || '',
          recAddress: rec.detail || rec.address || rec.fullAddress || '',
          cargo: '退货商品',
          remark: this.remark || ''
        });
        if (res && (res.code === 200 || res.success)) {
          uni.showToast({ title: '已预约退货取件', icon: 'success' });
        } else {
          uni.showToast({ title: (res && (res.message || res.msg)) || '预约失败，请检查快递100配置', icon: 'none' });
        }
      } catch (e) {
        uni.showToast({ title: '预约退货取件失败', icon: 'none' });
      } finally {
        this.pickupSubmitting = false;
      }
    },
    async submitShipping() {
      if (!this.trackingNumber.trim()) {
        uni.showToast({
          title: '请输入快递单号',
          icon: 'none'
        });
        return;
      }

      if (!this.selectedExpress) {
        uni.showToast({
          title: '请选择快递公司',
          icon: 'none'
        });
        return;
      }

      this.submitting = true;

      try {
        const res = await this.$post('/order/return/shipping', {
          refundNo: this.refundNo,
          expressCompany: this.selectedExpress,
          expressNo: this.trackingNumber.trim(),
          remark: this.remark
        });

        if (res.code === 200) {
          uni.showToast({
            title: '提交成功',
            icon: 'success'
          });

          setTimeout(() => {
            // 通知上一页刷新数据，然后返回
            const pages = getCurrentPages();
            const prevPage = pages[pages.length - 2];
            if (prevPage && prevPage.loadOrderDetail) {
              prevPage.loadOrderDetail();
            }
            uni.navigateBack();
          }, 1500);
        } else {
          uni.showToast({
            title: res.msg || '提交失败',
            icon: 'none'
          });
        }
      } catch (error) {
        console.error('提交物流失败:', error);
        uni.showToast({
          title: '提交失败',
          icon: 'none'
        });
      } finally {
        this.submitting = false;
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.return-shipping-container {
  min-height: 100vh;
  background-color: #f5f5f5;
  padding-bottom: 120rpx;
}

.recipient-card {
  background-color: #fff;
  margin: 20rpx;
  padding: 30rpx;
  border-radius: 16rpx;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.loading-card {
  justify-content: center;
}

.loading-text {
  font-size: 28rpx;
  color: #999;
}

.recipient-left {
  display: flex;
  align-items: center;
  flex: 1;
}

.recipient-tag {
  width: 60rpx;
  height: 40rpx;
  background-color: #fff5ee;
  border-radius: 8rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 20rpx;
}

.tag-icon {
  font-size: 24rpx;
  color: #ff6700;
  font-weight: bold;
}

.recipient-info {
  flex: 1;
}

.recipient-name {
  font-size: 28rpx;
  color: #333;
  font-weight: bold;
  display: block;
  margin-bottom: 8rpx;
}

.recipient-address {
  font-size: 24rpx;
  color: #666;
  line-height: 1.4;
}

.recipient-arrow {
  font-size: 24rpx;
  color: #999;
  margin-left: 20rpx;
}

.recipient-copy {
  padding: 8rpx 24rpx;
  border: 1rpx solid #ff6700;
  border-radius: 24rpx;
  margin-left: 16rpx;
  flex-shrink: 0;

  .copy-text {
    font-size: 24rpx;
    color: #ff6700;
  }
}

.logistics-card {
  background-color: #fff;
  margin: 20rpx;
  padding: 30rpx;
  border-radius: 16rpx;
}



.input-label {
  font-size: 28rpx;
  color: #222;
  min-width: 140rpx;
  flex-shrink: 0;
}

.popup-form-row {
  display: flex;
  align-items: center;
  margin-bottom: 24rpx;
}

.input-container {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: flex-end;
}

.input-field {
  flex: 1;
  height: 60rpx;
  border: 1rpx solid #eee;
  border-radius: 8rpx;
  padding: 0 20rpx;
  font-size: 28rpx;
  margin-right: 12rpx;
  text-align: right;
}

.scan-btn {
  background: #f5f5f5;
  border: none;
  border-radius: 8rpx;
  padding: 0 18rpx;
  height: 60rpx;
  display: flex;
  align-items: center;
  margin-left: 4rpx;
}

.input-underline {
  border: none;
  border-bottom: 2rpx solid #eee;
  border-radius: 0;
  background: transparent;
}

.express-selector {
  flex: 1;
  display: flex;
  align-items: center;
  border: 1rpx solid #eee;
  border-radius: 8rpx;
  height: 60rpx;
  padding: 0 20rpx;
  cursor: pointer;
  justify-content: flex-end;
}

.express-text {
  font-size: 28rpx;
  color: #888;
}

.express-arrow {
  font-size: 32rpx;
  color: #bbb;
  margin-left: 8rpx;
}



.footer-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20rpx;
  box-shadow: 0 -2rpx 10rpx rgba(0,0,0,0.1);
  z-index: 10;
}

.footer-btn {
  flex: 1;
  height: 80rpx;
  border: none;
  border-radius: 40rpx;
  font-size: 28rpx;
  font-weight: bold;
  margin: 0 10rpx;
}

.footer-btn.cancel {
  background: #f5f5f5;
  color: #333;
}

.footer-btn.submit {
  background: linear-gradient(135deg, #ff9500, #ff6700);
  color: #fff;
}
.footer-btn.ghost {
  background: #fff5eb;
  color: #ff6700;
}

.express-modal {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  top: 0;
  background: rgba(0,0,0,0.3);
  z-index: 9999;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}

.express-modal-content {
  width: 100%;
  background: #fff;
  border-top-left-radius: 16px;
  border-top-right-radius: 16px;
  padding: 24px 20px 20px 20px;
  box-sizing: border-box;
  animation: slideUp 0.3s;
}

@keyframes slideUp {
  from { transform: translateY(100%);}
  to { transform: translateY(0);}
}

.express-modal-header {
  display: flex;
  justify-content: center;
  align-items: center;
  position: relative;
  margin-bottom: 18px;
  height: 40px;
}

.express-modal-title {
  font-size: 18px;
  font-weight: bold;
  flex: 1;
  text-align: center;
  z-index: 1;
  line-height: 40px;
}

.express-modal-close {
  position: absolute;
  right: 4px;
  top: -8px;
  font-size: 22px;
  color: #999;
  padding: 0 2px;
  cursor: pointer;
  z-index: 2;
  height: 40px;
  line-height: 40px;
}

.express-list {
  max-height: 400px;
  overflow-y: auto;
}

.express-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20rpx 0;
  border-bottom: 1rpx solid #f0f0f0;
}

.express-item:last-child {
  border-bottom: none;
}

.express-name {
  font-size: 28rpx;
  color: #333;
}

.express-check {
  font-size: 28rpx;
  color: #ff6700;
  font-weight: bold;
}
</style> 
