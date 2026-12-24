<!--
  ⚠️ 此页面已作废（2026-02-22）
  支付逻辑已合并到 orderDetail.vue，所有原来跳转到此页面的入口已改为跳转 orderDetail.vue。
  保留此文件仅作为参考，请勿继续使用。
-->
<template>
  <view class="order-detail-container">
    <!-- 顶部状态栏 -->
    <view class="status-header pending-payment">
      <view class="status-info">
        <text class="status-title">
          <template v-if="!isSeller">待付款</template>
          <template v-else>等待买家付款</template>
        </text>
        <text class="status-desc">
          <template v-if="!isSeller">请尽快完成付款</template>
          <template v-else>等待买家完成付款</template>
        </text>
      </view>
      <text class="countdown" v-if="countdownText">
        {{countdownText}}内未付款, 订单将自动关闭
      </text>
    </view>

    <!-- 收货地址（非实物订单隐藏） -->
    <view class="address-card" v-if="!order.orderType || order.orderType == 1">
      <view class="address-card-body">
        <view class="address-icon-wrap">
          <u-icon name="map-fill" size="36" color="#ff6700"></u-icon>
        </view>
        <view class="address-info">
          <view class="address-top">
            <text class="address-name">{{order.consignee}}</text>
            <text class="address-phone">{{order.phone}}</text>
          </view>
          <text class="address-text">{{order.address}}</text>
        </view>
        <view class="address-copy-btn" @click="copyAddress">
          <text class="address-copy-text">复制</text>
        </view>
      </view>
    </view>

    <!-- 商品信息 + 价格明细 -->
    <view class="product-section">
      <view class="product-item">
        <image :src="order.productImage" class="product-image"></image>
        <view class="product-detail">
          <view class="product-row">
            <text class="product-name">{{order.productName}}</text>
            <text class="product-price">{{$formatPrice(order.price)}}</text>
          </view>
          <text class="product-spec">{{order.spec || '默认规格'}}</text>
          <text class="product-count">x{{order.count}}</text>
        </view>
      </view>
      <!-- 价格明细 -->
      <view class="price-summary">
        <view class="price-row">
          <text class="price-label">商品总价</text>
          <text class="price-val">{{$formatPrice(order.subtotal)}}</text>
        </view>
        <view class="price-row">
          <text class="price-label">运费</text>
          <text class="price-val">{{$formatPrice(order.shippingFee)}}</text>
        </view>
        <view class="price-row total-row">
          <text class="price-label">成交价</text>
          <text class="total-amount">{{$formatPrice(order.totalPrice)}}</text>
        </view>
      </view>
    </view>

    <!-- 订单信息 -->
    <view class="order-info-section">
      <text class="section-title">订单信息</text>
      <view v-show="showOrderDetail">
        <view class="info-item">
          <text class="label">订单编号</text>
          <text class="value clickable" @click="copyOrderNo">{{order.orderNo}}</text>
        </view>
        <view class="info-item">
          <text class="label">交易快照</text>
          <text class="value link" @click="viewSnapshot">发生交易争议时, 可作为判断依据 ></text>
        </view>
        <view class="info-item" v-if="order.transactionId">
          <text class="label">微信交易号</text>
          <text class="value clickable" @click="copyTransactionId">{{order.transactionId}}</text>
        </view>
        <view class="info-item">
          <text class="label">卖家昵称</text>
          <text class="value">{{order.sellerName}}</text>
        </view>
        <view class="info-item">
          <text class="label">下单时间</text>
          <text class="value">{{order.createTime}}</text>
        </view>
        <view class="info-item" v-if="order.payTime">
          <text class="label">付款时间</text>
          <text class="value">{{order.payTime}}</text>
        </view>
        <view class="info-item" v-if="order.shipTime">
          <text class="label">发货时间</text>
          <text class="value">{{order.shipTime}}</text>
        </view>
        <view class="info-item" v-if="order.receiveTime">
          <text class="label">收货时间</text>
          <text class="value">{{order.receiveTime}}</text>
        </view>
      </view>
      <view class="collapse-toggle" @click="showOrderDetail = !showOrderDetail">
        <text class="collapse-text">{{ showOrderDetail ? '收起' : '展开' }}</text>
        <u-icon :name="showOrderDetail ? 'arrow-up' : 'arrow-down'" size="24" color="#999"></u-icon>
      </view>
    </view>

    <!-- 广告位 -->
    <view class="ad-banner">
      <image src="https://qaw.wwyxc.xyz/api/files/images/public/ac_top_title_image.png" class="ad-img" mode="widthFix"></image>
    </view>

    <!-- 联系卖家/买家入口 -->
    <view class="contact-section" @click="contactSeller">
      <image src="https://qaw.wwyxc.xyz/api/files/images/public/wx.png" class="contact-icon" />
      <text class="contact-text">{{ isSeller ? '联系买家' : '联系卖家' }}</text>
      <text class="contact-arrow">></text>
    </view>

    <!-- 底部按钮区 -->
    <view class="footer-bar">
      <view class="footer-btn-row">
        <button class="footer-btn ghost" @click="showCustomModal = true">取消订单</button>
        <button class="footer-btn primary" :disabled="isPaying" @click="handlePay">{{ isPaying ? '支付中...' : '立即支付' }}</button>
      </view>
    </view>

    <!-- 退款原因弹窗 -->
    <view class="custom-modal" v-if="showCustomModal" @click="showCustomModal = false">
      <view class="custom-modal-content" @click.stop>
        <view class="custom-modal-header">
          <text class="custom-modal-title">请选择取消订单原因</text>
          <text class="custom-modal-close" @click="showCustomModal = false">×</text>
        </view>
        <view class="reason-list">
          <view class="reason-item" v-for="reason in cancelReasons" :key="reason.id" @click="selectReason(reason.id)">
            <text class="reason-text">{{reason.text}}</text>
            <radio :checked="selectedReason === reason.id" color="#ffbe00"></radio>
          </view>
        </view>
        <view class="modal-buttons">
          <button class="modal-btn cancel-btn" @click="showCustomModal = false">暂不取消</button>
          <button class="modal-btn confirm-btn" v-throttle-click="confirmCancel">取消订单</button>
        </view>
      </view>
    </view>

    <!-- 联系方式弹窗 -->
    <u-action-sheet @click="clickContactActionSheet" safe-area-inset-bottom :list="contactActionOptions" v-model="showContactAction"></u-action-sheet>
    <u-popup v-model="showContactInfo" mode="bottom" border-radius="32">
      <view class="contact-sheet">
        <view class="contact-qrcode" v-if="contactQrCodeUrl">
          <image class="contact-qrcode-img" :src="contactQrCodeUrl" mode="aspectFit" show-menu-by-longpress></image>
          <view class="contact-qrcode-tip">长按识别二维码</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.wxNumber">
          <view class="contact-label">微信号</view>
          <view class="contact-value">{{ contactProfile.wxNumber }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.wxNumber)">复制</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.qqNumber">
          <view class="contact-label">QQ号</view>
          <view class="contact-value">{{ contactProfile.qqNumber }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.qqNumber)">复制</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.phone">
          <view class="contact-label">手机号</view>
          <view class="contact-value">{{ contactProfile.phone }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.phone)">复制</view>
          <view class="contact-action primary" @tap="contactCallPhone(contactProfile.phone)">打电话</view>
        </view>
        <view class="contact-row" v-if="contactProfileLoading">
          <view class="contact-loading">加载中...</view>
        </view>
        <view class="contact-row" v-if="!contactProfileLoading && !contactQrCodeUrl && !(contactProfile && (contactProfile.wxNumber || contactProfile.phone || contactProfile.qqNumber))">
          <view class="contact-loading">暂无可展示的联系信息</view>
        </view>
        <view class="contact-cancel" @tap="showContactInfo=false">取消</view>
        <view class="safe-area-inset-bottom"></view>
      </view>
    </u-popup>
  </view>
</template>

<script>
import { imageUtil } from '@/utils/imageUtil.js';
import contactMixin from '@/mixins/contactMixin.js';
import { launchAppMiniProgramPay, launchH5MiniProgramPay } from '@/utils/paymentBridge.js';
import { confirmPayThenRedirect } from '@/utils/waitPaymentConfirm.js';

export default {
  mixins: [contactMixin],
  data() {
    return {
      orderNo: '',
      order: {},
      selectedMethod: 'wechat',
      showCustomModal: false,
      selectedReason: '1',
      showOrderDetail: true,
      countdownText: '',
      countdownTimer: null,
      isPaying: false
    }
  },
  computed: {
    isSeller() {
      return this.$store && this.$store.state && this.$store.state.isSeller;
    },
    cancelReasons() {
      if (this.isSeller) {
        return [
          { id: '1', text: '我不想卖了' },
          { id: '2', text: '宝贝已出售' },
          { id: '3', text: '买家联系不上' },
          { id: '4', text: '与买家协商一致' },
          { id: '5', text: '其他原因' }
        ];
      } else {
        return [
          { id: '1', text: '我不想买了' },
          { id: '2', text: '信息填写错误, 重新拍' },
          { id: '3', text: '卖家缺货' },
          { id: '4', text: '同城见面交易' },
          { id: '5', text: '其他原因' }
        ];
      }
    }
  },
  onLoad(options) {
    if (options.orderNo) {
      this.orderNo = options.orderNo;
      this.loadOrderDetail();
    } else {
      uni.showToast({
        title: '订单号不存在',
        icon: 'none'
      });
      setTimeout(() => {
        uni.navigateBack();
      }, 1500);
    }
  },
  beforeDestroy() {
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer);
      this.countdownTimer = null;
    }
  },
  methods: {
    async loadOrderDetail() {
      try {
        uni.showLoading({ title: '加载中...' });
        const res = await this.$get('/order/detail', { orderNo: this.orderNo });
        uni.hideLoading();

        if (res.code === 200 && res.data) {
          const data = res.data;
          const firstItem = data.items && data.items.length > 0 ? data.items[0] : {};

          // 解析收货人信息
          let consignee = '';
          let phone = '';
          let address = '';
          if (data.receiverInfo) {
            try {
              const receiver = typeof data.receiverInfo === 'string'
                ? JSON.parse(data.receiverInfo)
                : data.receiverInfo;
              consignee = receiver.name || receiver.consignee || '';
              phone = receiver.phone || receiver.tel || '';
              address = (receiver.province || '') + (receiver.city || '') +
                       (receiver.district || '') + (receiver.detail || receiver.address || '');
            } catch (e) {
              address = data.receiverInfo;
            }
          }

          this.order = {
            orderNo: data.orderNo,
            productName: firstItem.productName || '商品',
            productImage: this.parseProductImage(firstItem.productImage),
            price: firstItem.unitPrice || 0,
            count: firstItem.quantity || 1,
            spec: firstItem.productSpec || '',
            totalPrice: data.totalAmount || 0,
            subtotal: data.totalAmount || 0,
            shippingFee: 0,
            consignee: consignee,
            phone: phone,
            address: address,
            sellerName: data.sellerName || '商家',
            createTime: data.createTime || '',
            payTime: data.payTime || '',
            shipTime: data.shipTime || '',
            receiveTime: data.receiveTime || '',
            transactionId: data.payOrderNo || data.transactionId || '',
            expireTime: data.expireTime || '',
            orderStatus: data.orderStatus,
            orderType: data.orderType || 1
          };

          this.startCountdown();
        } else {
          throw new Error(res.message || '加载订单失败');
        }
      } catch (error) {
        uni.hideLoading();
        console.error('【错误】加载订单详情失败:', error);
        uni.showToast({
          title: error.message || '加载失败',
          icon: 'none'
        });
        setTimeout(() => {
          uni.navigateBack();
        }, 1500);
      }
    },

    parseProductImage(imageStr) {
      if (!imageStr || imageStr === '[]' || imageStr === 'null') {
        return '/static/logo.jpg';
      }
      try {
        if (imageStr.startsWith('[')) {
          const images = JSON.parse(imageStr);
          if (Array.isArray(images) && images.length > 0) {
            return imageUtil.getImageUrl(images[0]) || '/static/logo.jpg';
          }
        }
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      } catch (e) {
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      }
    },

    startCountdown() {
      const updateCountdown = () => {
        if (!this.order.expireTime) {
          this.countdownText = '';
          return;
        }

        const now = Date.now();
        const expireTime = new Date(this.order.expireTime).getTime();
        const remaining = expireTime - now;

        if (remaining <= 0) {
          this.countdownText = '订单已过期';
          if (this.countdownTimer) {
            clearInterval(this.countdownTimer);
            this.countdownTimer = null;
          }
          setTimeout(() => {
            uni.showToast({
              title: '订单已超时关闭',
              icon: 'none'
            });
            setTimeout(() => {
              uni.navigateBack();
            }, 1500);
          }, 1000);
          return;
        }

        const hours = Math.floor(remaining / (1000 * 60 * 60));
        const minutes = Math.floor((remaining % (1000 * 60 * 60)) / (1000 * 60));
        const seconds = Math.floor((remaining % (1000 * 60)) / 1000);

        this.countdownText = `${hours}时${minutes}分${seconds}秒`;
      };

      updateCountdown();
      this.countdownTimer = setInterval(updateCountdown, 1000);
    },

    async handlePay() {
      if (this.isPaying) {
        return;
      }
      this.isPaying = true;

      try {
        // #ifdef MP-WEIXIN
        try {
          const _templates = (getApp().globalData || {}).subscribeTemplates || {};
          const _tmplIds = [];
          // 购买订单优先订阅交易通知；发货提醒一并申请（微信单次最多 3 个）
          if (_templates.orderTrade) _tmplIds.push(_templates.orderTrade);
          if (_templates.shipping) _tmplIds.push(_templates.shipping);
          if (_templates.orderPaid) _tmplIds.push(_templates.orderPaid);
          if (_tmplIds.length > 0) {
            await new Promise((resolve) => {
              uni.requestSubscribeMessage({
                tmplIds: _tmplIds,
                complete: () => resolve()
              });
            });
          }
        } catch (e) {
          console.log('订阅消息授权跳过', e);
        }
        // #endif

        // #ifdef APP-PLUS
        uni.showLoading({ title: '正在打开微信...' });
        await launchAppMiniProgramPay(this.order.orderNo, {
          returnPath: `/subpages/order/others/orderDetail?orderNo=${this.order.orderNo}`
        });
        uni.hideLoading();
        uni.showToast({
          title: '已打开微信支付页',
          icon: 'none',
          duration: 2500
        });
        return;
        // #endif

        // #ifdef H5
        uni.showLoading({ title: '正在发起支付...' });
        await launchH5MiniProgramPay(this.order.orderNo, {
          returnPath: `/subpages/order/others/orderDetail?orderNo=${this.order.orderNo}`
        });
        uni.hideLoading();
        return;
        // #endif

        uni.showLoading({ title: '正在发起支付...' });

        const wxLoginResult = await new Promise((resolve, reject) => {
          uni.login({
            provider: 'weixin',
            success: res => resolve(res),
            fail: err => reject(err)
          });
        });

        const res = await this.$post('/order/pay', {
          orderNo: this.order.orderNo,
          payMethod: 'DOUGONG',
          scene: 'MINI_PROGRAM',
          code: wxLoginResult.code
        }, { showError: false });

        uni.hideLoading();

        if (res.code === 200 && res.data) {
          const payData = res.data;

          let paymentParams = {};
          if (payData.payParams) {
            try {
              paymentParams = typeof payData.payParams === 'string'
                ? JSON.parse(payData.payParams)
                : payData.payParams;
            } catch (e) {
              console.error('【支付】解析 payParams 失败:', e);
            }
          }

          const finalPayParams = {
            timeStamp: payData.timeStamp || paymentParams.timeStamp,
            nonceStr: payData.nonceStr || paymentParams.nonceStr,
            package: payData.package || paymentParams.package,
            signType: payData.signType || paymentParams.signType || 'RSA',
            paySign: payData.paySign || paymentParams.paySign
          };

          await this.invokeDouhongPayment(finalPayParams);
        } else {
          throw new Error(res.message || '发起支付失败');
        }
      } catch (error) {
        uni.hideLoading();
        console.error('【支付】支付失败:', error);
        uni.showModal({
          title: '提示',
          content: error.message || '支付失败，请重试',
          showCancel: false
        });
      } finally {
        this.isPaying = false;
      }
    },

    async invokeDouhongPayment(payData) {
      const DouhongPayment = (await import('@/utils/douhongPayment.js')).default;

      try {
        uni.showLoading({
          title: '正在调起支付...',
          mask: true
        });

        const paymentResult = await DouhongPayment.invokeMiniProgramPayment(payData);

        uni.hideLoading();
        console.log('[payOrder] 收银台返回成功，开始确认后端落库', paymentResult);

        await confirmPayThenRedirect(this, {
          orderNo: this.order.orderNo,
          totalAmount: this.order.totalAmount || this.order.totalPrice
        });

      } catch (error) {
        uni.hideLoading();
        console.error('【支付】支付失败:', error);

        if (error.type === 'cancel') {
          uni.showToast({
            title: '已取消支付',
            icon: 'none'
          });
        } else {
          const errorMessage = DouhongPayment.getUserFriendlyError(error);
          uni.showToast({
            title: errorMessage || '支付失败，请重试',
            icon: 'none'
          });
        }
      }
    },

    selectReason(id) {
      this.selectedReason = id;
    },

    async confirmCancel() {
      try {
        uni.showLoading({ title: '处理中...' });

        const reason = encodeURIComponent(this.getCancelReasonText() || '');
        const res = await this.$post(`/order/cancel?orderNo=${this.order.orderNo}&reason=${reason}`);

        uni.hideLoading();

        if (res.code === 200) {
          this.showCustomModal = false;
          uni.showToast({
            title: '订单已取消',
            icon: 'success'
          });

          setTimeout(() => {
            uni.navigateBack();
          }, 1500);
        } else {
          throw new Error(res.message || '取消订单失败');
        }
      } catch (error) {
        uni.hideLoading();
        console.error('【错误】取消订单失败:', error);
        uni.showToast({
          title: error.message || '取消失败',
          icon: 'none'
        });
      }
    },

    getCancelReasonText() {
      const reason = this.cancelReasons.find(r => r.id === this.selectedReason);
      return reason ? reason.text : '其他原因';
    },

    copyOrderNo() {
      uni.setClipboardData({
        data: this.order.orderNo,
        success: () => {
          uni.showToast({ title: '复制成功', icon: 'success' })
        }
      })
    },

    copyAddress() {
      const text = `${this.order.consignee} ${this.order.phone} ${this.order.address}`;
      uni.setClipboardData({
        data: text,
        success: () => uni.showToast({ title: '复制成功', icon: 'success' })
      });
    },

    copyTransactionId() {
      uni.setClipboardData({
        data: this.order.transactionId,
        success: () => {
          uni.showToast({ title: '复制成功', icon: 'success' })
        }
      })
    },

    viewSnapshot() {
      uni.navigateTo({
        url: '/subpages/order/others/transactionSnapshot?orderNo=' + this.order.orderNo
      })
    },

    contactSeller() {
      const targetUserId = this.isSeller ? this.order.userId : this.order.sellerId;
      this.openContactOptions(targetUserId);
    }
  }
}
</script>

<style lang="scss" scoped>
.order-detail-container {
  min-height: 100vh;
  background-color: #f5f5f5;
  padding-bottom: 120rpx;
}

/* 状态头部 */
.status-header {
  padding: 30rpx;
  color: #fff;

  &.pending-payment {
    background: linear-gradient(135deg, #ff9500, #ff6700);
  }
}

.status-info {
  display: flex;
  flex-direction: column;
}

.status-title {
  font-size: 36rpx;
  font-weight: bold;
  margin-bottom: 10rpx;
}

.status-desc {
  font-size: 26rpx;
  opacity: 0.9;
}

.countdown {
  font-size: 24rpx;
  opacity: 0.8;
  margin-top: 15rpx;
}

/* 收货地址 */
.address-card {
  margin: 20rpx;
  background: #fff;
  border-radius: 16rpx;
}

.address-card-body {
  display: flex;
  align-items: flex-start;
  padding: 30rpx;
}

.address-icon-wrap {
  width: 56rpx;
  height: 56rpx;
  background: #fff5ee;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-right: 20rpx;
  margin-top: 4rpx;
}

.address-info {
  flex: 1;
  min-width: 0;
}

.address-top {
  display: flex;
  align-items: center;
  margin-bottom: 12rpx;
}

.address-name {
  font-size: 30rpx;
  color: #333;
  font-weight: 600;
  margin-right: 20rpx;
}

.address-phone {
  font-size: 28rpx;
  color: #666;
}

.address-text {
  font-size: 26rpx;
  color: #999;
  line-height: 1.5;
  word-break: break-all;
}

.address-copy-btn {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-left: 10rpx;
  margin-top: 4rpx;
}

.address-copy-text {
  font-size: 26rpx;
  color: #ff6700;
}

/* 商品信息 */
.product-section {
  margin: 20rpx;
  padding: 30rpx;
  background: #fff;
  border-radius: 16rpx;
}

.product-item {
  display: flex;
  padding: 20rpx 0;
}

.product-image {
  width: 160rpx;
  height: 160rpx;
  border-radius: 12rpx;
  margin-right: 20rpx;
}

.product-detail {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.product-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}

.product-name {
  font-size: 28rpx;
  color: #333;
  flex: 1;
  line-height: 1.4;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.product-price {
  font-size: 28rpx;
  color: #ff5500;
  font-weight: bold;
  margin-left: 20rpx;
}

.product-spec {
  font-size: 24rpx;
  color: #999;
  margin: 10rpx 0;
}

.product-count {
  font-size: 24rpx;
  color: #999;
}

/* 价格信息 */
.price-summary {
  padding-top: 20rpx;
  margin-top: 10rpx;
}

.price-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10rpx 0;
}

.price-label {
  font-size: 26rpx;
  color: #999;
}

.price-val {
  font-size: 26rpx;
  color: #333;
}

.total-row {
  padding-top: 16rpx;
  margin-top: 6rpx;
  border-top: 1rpx solid #f5f5f5;
}

.total-amount {
  font-size: 36rpx;
  color: #ff5500;
  font-weight: 700;
}

/* 订单信息 */
.order-info-section {
  margin: 20rpx;
  padding: 30rpx;
  background: #fff;
  border-radius: 16rpx;
}

.section-title {
  font-size: 30rpx;
  font-weight: bold;
  color: #333;
  margin-bottom: 20rpx;
  display: block;
}

.info-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 15rpx 0;
  border-bottom: 1rpx solid #f5f5f5;

  &:last-child {
    border-bottom: none;
  }
}

.label {
  font-size: 28rpx;
  color: #666;
  min-width: 160rpx;
  flex-shrink: 0;
}

.value {
  font-size: 28rpx;
  color: #333;

  &.clickable {
    color: #333;
  }
}

.link {
  color: #999;
}

.collapse-toggle {
  display: flex;
  align-items: center;
  justify-content: center;
  padding-top: 16rpx;
  margin-top: 8rpx;
  border-top: 1rpx solid #f5f5f5;
}

.collapse-text {
  color: #999;
  font-size: 24rpx;
  margin-right: 6rpx;
}

/* 广告位 */
.ad-banner {
  margin: 20rpx;
  display: flex;
  justify-content: center;
}

.ad-img {
  width: 100%;
  border-radius: 16rpx;
}

/* 联系卖家/买家入口 */
.contact-section {
  margin: 20rpx;
  padding: 24rpx 30rpx;
  background: #fff;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
}

.contact-icon {
  width: 40rpx;
  height: 40rpx;
  margin-right: 16rpx;
}

.contact-text {
  flex: 1;
  font-size: 28rpx;
  color: #333;
}

.contact-arrow {
  font-size: 28rpx;
  color: #999;
}

/* 底部按钮 */
.footer-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  padding: 16rpx 24rpx;
  padding-bottom: calc(16rpx + env(safe-area-inset-bottom));
  box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05);
}

.footer-btn-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
}

.footer-btn {
  height: 64rpx;
  line-height: 62rpx;
  border-radius: 32rpx;
  font-size: 26rpx;
  padding: 0 28rpx;
  border: none;
  white-space: nowrap;
  box-sizing: border-box;

  &.primary {
    background: linear-gradient(135deg, #ff9500, #ff6700);
    color: #fff;
  }

  &.ghost {
    background: #fff;
    color: #666;
    border: 1rpx solid #dcdee0;
  }
}

/* 弹窗样式 */
.custom-modal {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  top: 0;
  background: rgba(0, 0, 0, 0.3);
  z-index: 9999;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}

.custom-modal-content {
  width: 100%;
  background: #fff;
  border-top-left-radius: 24rpx;
  border-top-right-radius: 24rpx;
  padding: 40rpx 30rpx 30rpx 30rpx;
  box-sizing: border-box;
  animation: slideUp 0.3s;
}

@keyframes slideUp {
  from { transform: translateY(100%); }
  to { transform: translateY(0); }
}

.custom-modal-header {
  display: flex;
  justify-content: center;
  align-items: center;
  position: relative;
  margin-bottom: 30rpx;
}

.custom-modal-title {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
  text-align: center;
}

.custom-modal-close {
  position: absolute;
  right: 0;
  top: -10rpx;
  font-size: 40rpx;
  color: #999;
  padding: 0 4rpx;
}

.reason-list {
  margin-bottom: 30rpx;
}

.reason-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 24rpx 4rpx;
  border-bottom: 1rpx solid #f5f5f5;

  &:last-child {
    border-bottom: none;
  }
}

.reason-text {
  font-size: 28rpx;
  color: #333;
}

.modal-buttons {
  display: flex;
  justify-content: space-between;
  gap: 20rpx;
}

.modal-btn {
  flex: 1;
  height: 80rpx;
  line-height: 80rpx;
  border-radius: 40rpx;
  font-size: 28rpx;
  border: none;
  text-align: center;
}

.cancel-btn {
  background: #f5f5f5;
  color: #666;
}

.confirm-btn {
  background: linear-gradient(135deg, #ff9500, #ff6700);
  color: #fff;
}

.contact-sheet { background: #fff; padding: 20rpx 0 0 0; }
.contact-qrcode { padding: 20rpx 30rpx; display: flex; flex-direction: column; align-items: center; }
.contact-qrcode-img { width: 420rpx; height: 420rpx; background: #f6f6f6; border-radius: 20rpx; }
.contact-qrcode-tip { margin-top: 16rpx; color: #888; font-size: 24rpx; }
.contact-row { display: flex; align-items: center; padding: 24rpx 30rpx; border-top: 1rpx solid #f0f0f0; gap: 18rpx; }
.contact-label { width: 110rpx; color: #666; font-size: 26rpx; }
.contact-value { flex: 1; min-width: 0; color: #333; font-size: 28rpx; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.contact-action { color: #2d8cf0; font-size: 26rpx; padding: 10rpx 14rpx; border-radius: 12rpx; border: 1rpx solid #2d8cf0; }
.contact-action.primary { background: #2d8cf0; color: #fff; border-color: #2d8cf0; }
.contact-loading { width: 100%; text-align: center; color: #999; font-size: 26rpx; }
.contact-cancel { margin-top: 16rpx; background: #fff; padding: 26rpx 30rpx; text-align: center; color: #333; font-size: 30rpx; border-top: 12rpx solid #f5f5f5; }
</style>
