<!--
  ⚠️ 此页面已作废，请勿使用
  使用硬编码模拟数据，未对接真实API
  建议使用 /subpages/order/others/orderDetail.vue
  @deprecated 2026-02-11
-->
<template>
  <view>
    <view class="pay-container">
      <!-- 顶部提示 -->
      <view class="top-notice ">
        <text class="notice-text" style="color: #222;">
          <template v-if="!isSeller">
            已付款，等待卖家发货
            <text class="v-icon" @click="showCustomModal = true">∨</text>
          </template>
          <template v-else>
            买家已付款，请尽快发货
            <text class="v-icon" @click="showCustomModal = true">∨</text>
          </template>
        </text>
      </view>

      <!-- 收货地址 -->
      <view class="address-info">
        <image src="https://qaw.wwyxc.xyz/api/files/images/public/address.png" class="address-icon"></image>
        <view class="address-detail">
          <text class="consignee">{{order.consignee}} {{order.phone}}</text>
          <text class="address">{{order.address}}</text>
        </view>
      </view>

      <!-- 商品信息 -->
      <view class="product-info">
        <image :src="order.productImage" class="product-image"></image>
        <view class="product-detail">
          <view class="product-row">
            <text class="product-name">{{order.productName}}</text>
            <text class="product-price">¥{{order.price}}</text>
          </view>
          <text class="product-spec">{{order.spec || '默认规格'}}</text>
          <text class="product-count">x{{order.count}}</text>
        </view>
      </view>

      <!-- 价格明细 -->
      <view class="price-detail">
        <view class="price-item total" @click="showPriceDetail = !showPriceDetail" style="cursor:pointer;">
          <view class="price-label-v">
            <text class="price-label">成交价</text>
            <text class="v-icon" :class="{open: showPriceDetail}">{{ showPriceDetail ? '∧' : '∨' }}</text>
            <text class="guarantee-text">(在平台担保账号中)</text>
          </view>
          <text class="price-value highlight">¥{{order.totalPrice}}</text>
        </view>
        <view v-show="showPriceDetail">
          <view class="price-item">
            <text class="price-label">商品总价</text>
            <text class="price-value">¥{{order.subtotal}}</text>
          </view>
          <view class="price-item">
            <text class="price-label">运费</text>
            <text class="price-value">¥{{order.shippingFee}}</text>
          </view>
        </view>
      </view>

      <!-- 订单信息 -->
      <view class="order-detail">
        <view v-show="showOrderDetail">
          <view class="detail-item">
            <text class="detail-label">订单编号</text>
            <view class="detail-value">
              <text>{{order.orderNo}}</text>
              <text class="copy-sep">|</text>
              <text class="copy-btn black" @click="copyOrderNo">复制</text>
            </view>
          </view>
          <view class="detail-item">
            <text class="detail-label">交易快照</text>
            <text class="detail-value gray-link" @click="viewSnapshot">发生交易争议时, 可作为判断依据 &gt;</text>
          </view>
          <view class="detail-item">
            <text class="detail-label">微信交易号</text>
            <view class="detail-value">
              <text>{{order.transactionId}}</text>
              <text class="copy-sep">|</text>
              <text class="copy-btn black" @click="copyTransactionId">复制</text>
            </view>
          </view>
          <view class="detail-item">
            <text class="detail-label">卖家昵称</text>
            <text class="detail-value">{{order.sellerName}}</text>
          </view>
          <view class="detail-item">
            <text class="detail-label">下单时间</text>
            <text class="detail-value">{{order.createTime}}</text>
          </view>
        </view>
        <view class="collapse-toggle" @click="showOrderDetail = !showOrderDetail">
          <text class="collapse-text">{{ showOrderDetail ? '收起^' : '展开∨' }}</text>
        </view>
      </view>

      <!-- 广告位 -->
      <view class="ad-banner">
<!--        <image src="/static/ac_top_title_image.png" class="ad-img" mode="widthFix"></image>-->
        <image src="https://qaw.wwyxc.xyz/api/files/images/public/ac_top_title_image.png" class="ad-img" mode="widthFix"></image>
      </view>
      <!-- 支付方式 需要里没有显示TODO -->
      <!-- <view class="payment-section">
        <text class="section-title">选择支付方式</text>
        <view class="payment-methods">
          <view class="payment-method" v-for="method in paymentMethods" :key="method.id" @click="selectMethod(method.id)">
            <view class="method-info">
              <image :src="method.icon" class="method-icon"></image>
              <text class="method-name">{{method.name}}</text>
            </view>
            <radio :checked="selectedMethod === method.id" color="#ff6700"></radio>
          </view>
        </view>
      </view> -->

      <!-- 底部按钮区 -->
      <view class="footer-bar">
        <view class="footer-icon-wrap" @click="contactSeller">
          <u-icon name="chat" size="36" color="#666"></u-icon>
          <text class="footer-icon-label">{{ isSeller ? '联系买家' : '联系卖家' }}</text>
        </view>
        <view class="footer-btn-row">
          <button class="footer-btn cancel" @click="isSeller ? cancelOrder(order) : applyRefund(order)">{{ isSeller ? '取消订单' : '我要退款' }}</button>
          <button class="footer-btn pay" @click="handleRemindOrShip">{{ isSeller ? '去发货' : '提醒发货' }}</button>
        </view>
      </view>

      <!-- 退款原因弹窗 -->
      <view class="custom-modal" v-if="showCustomModal" @click="showCustomModal = false">
        <view class="custom-modal-content" @click.stop>
          <view class="custom-modal-header">
            <text class="custom-modal-title">{{ isSeller ? '请选择取消订单原因' : '请选择退款原因' }}</text>
            <text class="custom-modal-close" @click="showCustomModal = false">×</text>
          </view>
          <view class="reason-list reason-list-margin">
            <view class="reason-item" v-for="reason in cancelReasons" :key="reason.id" @click="selectReason(reason.id)">
              <text class="reason-text">{{reason.text}}</text>
              <radio :checked="selectedReason === reason.id" color="#ffbe00"></radio>
            </view>
          </view>
          <view class="modal-buttons">
            <button class="cancel-reason-btn ellipse-btn" @click="showCustomModal = false">暂不取消</button>
            <button class="confirm-reason-btn ellipse-btn yellow-btn" @click="confirmCancel">{{ isSeller ? '取消订单' : '确认退款' }}</button>
          </view>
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
import contactMixin from '@/mixins/contactMixin.js';
export default {
  mixins: [contactMixin],
  data() {
    return {
      order: {
        orderNo: '2827678011995096363',
        totalPrice: '0.10',
        consignee: '有那个 17699336618',
        phone: '17699336618',
        address: '上海上海市金山区朱泾镇待泾村秀泾6058',
        productImage: '/subpages/order/static/images/product1.jpg',
        productName: '鞋子',
        spec: '尺码: 42 颜色: 黑色',
        price: '0.10',
        count: '1',
        subtotal: '0.10',
        shippingFee: '0.00',
        transactionId: '1116060002507135139971009',
        sellerName: '****6',
        createTime: '2025-07-13 16:55:05'
      },
      selectedMethod: 'wechat',
      paymentMethods: [
        {
          id: 'wechat',
          name: '微信支付',
          icon: 'https://qaw.wwyxc.xyz/api/files/images/public/wechat.png'
        },
        {
          id: 'alipay',
          name: '支付宝',
          icon: 'https://qaw.wwyxc.xyz/api/files/images/public/alipay.png'
        }
      ],
      showCancelModal: false,
      // 原因列表由computed动态切换
      selectedReason: '1',
      showCustomModal: false,
      showPriceDetail: true,
      showOrderDetail: true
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
  // ✅ P1-ORDER-6修复: 移除调试代码的mounted钩子
  methods: {
    selectMethod(id) {
      this.selectedMethod = id;
    },
    handleRemindOrShip() {
      if (this.isSeller) {
        // 卖家端跳转到发货页
        uni.navigateTo({
          url: `/subpages/order/ship?orderId=${this.order.orderNo}`
        });
      } else {
        // 买家端提醒发货
        uni.showToast({
          title: '已提醒卖家尽快发货',
          icon: 'success'
        });
      }
    },
    // 取消订单和我要退款都弹出统一弹窗，无需handleCancelOrRefund方法
    hideCancelModal() {
      this.showCancelModal = false;
    },
    selectReason(id) {
      this.selectedReason = id;
    },
    confirmCancel() {
      uni.showLoading({
        title: '处理中...'
      })

      // 模拟取消订单过程
      setTimeout(() => {
        uni.hideLoading()
        this.hideCancelModal()
        uni.showToast({
          title: '订单已取消',
          icon: 'success'
        })

        // 取消成功后跳转
        setTimeout(() => {
          uni.navigateBack()
        }, 1500)
      }, 1500)
    },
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
    copyTransactionId() {
      uni.setClipboardData({
        data: this.order.transactionId,
        success: () => {
          uni.showToast({
            title: '复制成功',
            icon: 'success'
          })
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
    },
    applyRefund(order) {
      uni.navigateTo({
        url: `/subpages/order/refundApply/refundApply?orderNo=${order.orderNo}`,
      });
    },
    cancelOrder(order) {
      uni.showModal({
        title: "取消订单",
        content: "确定要取消该订单吗？",
        success: (res) => {
          if (res.confirm) {
            uni.showToast({
              title: "取消成功",
              icon: "success",
            });
            setTimeout(() => {
              uni.navigateBack();
            }, 1000);
          }
        },
      });
    },
  },
};
</script>

<style lang="scss" scoped>
.pay-container {
  padding: 0;
  min-height: 100vh;
  background-color: #f5f5f5;
}
.pay-container>view{
  margin: 0.5rem;
  border-radius: 0.7rem;
}
.top-notice {
  background-color: #fff;
  padding: 10px 15px;
  border-bottom: 1px solid #f5f5f5;
}

.notice-text {
  font-size: 16px;
  font-weight: bold;
  color: #222;
  display: block;
  margin-bottom: 5px;
}

.countdown {
  font-size: 14px;
  color: #856404;
}

.address-info {
  background: linear-gradient(to left, #fffbe6 0%, #fff 100%);
  padding: 15px;
  display: flex;
  align-items: center;
  border-bottom: 1px solid #f5f5f5;
}

.address-icon {
  width: 20px;
  height: 20px;
  margin-right: 10px;
}

.address-detail {
  flex: 1;
}

.consignee {
  font-size: 16px;
  color: #333;
  display: block;
  margin-bottom: 5px;
}

.address {
  font-size: 14px;
  color: #666;
}

.product-info {
  background-color: #fff;
  padding: 15px;
  display: flex;
  border-bottom: 1px solid #f5f5f5;
}

.product-image {
  width: 100px;
  height: 100px;
  border-radius: 8px;
  margin-right: 15px;
}

.product-detail {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.product-name {
  font-size: 16px;
  color: #333;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.product-spec {
  font-size: 14px;
  color: #999;
}

.product-price {
  font-size: 16px;
  color: #e74c3c;
  font-weight: bold;
}

.product-count {
  font-size: 14px;
  color: #999;
}

.price-detail {
  background-color: #fff;
  padding: 15px;
  border-bottom: 1px solid #f5f5f5;
}

.price-item {
  display: flex;
  justify-content: space-between;
  margin-bottom: 10px;
}

.price-item.total {
  margin-top: 15px;
}

.price-label {
  font-size: 14px;
  color: #999;
}

.price-value {
  font-size: 14px;
  color: #333;
}

.price-value.highlight {
  font-size: 16px;
  color: #e74c3c;
  font-weight: bold;
}

.order-detail {
  background-color: #fff;
  padding: 15px;
  border-bottom: 1px solid #f5f5f5;
}

.detail-item {
  display: flex;
  justify-content: space-between;
  margin-bottom: 15px;
}

.detail-item:last-child {
  margin-bottom: 0;
}

.detail-label {
  font-size: 14px;
  color: #999;
}

.detail-value {
  font-size: 14px;
  color: #333;
  display: flex;
  align-items: center;
}

.copy-btn {
  color: #ff6700;
  margin-left: 10px;
  font-size: 14px;
}

.link {
  color: #ff6700;
  text-decoration: underline;
}

.payment-section {
  background-color: #fff;
  padding: 15px;
  margin-top: 10px;
  border-bottom: 1px solid #f5f5f5;
}

.section-title {
  font-size: 16px;
  font-weight: bold;
  color: #333;
  margin-bottom: 15px;
}

.payment-methods {

}

.payment-method {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 15px;
}

.method-info {
  display: flex;
  align-items: center;
}

.method-icon {
  width: 24px;
  height: 24px;
  margin-right: 10px;
}

.method-name {
  font-size: 16px;
  color: #333;
}

.footer-buttons {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  display: flex;
  height: 50px;
  background-color: #fff;
  box-shadow: 0 -1px 3px rgba(0, 0, 0, 0.1);
}

.cancel-btn {
  flex: 1;
  height: 50px;
  line-height: 50px;
  background-color: #fff;
  color: #666;
  border: none;
  font-size: 16px;
  border-radius: 1rem;
}

.pay-btn {
  flex: 2;
  height: 50px;
  line-height: 50px;
  background-color: #ff6700;
  color: #fff;
  border: none;
  font-size: 16px;
}

.cancel-modal {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.5);
  display: flex;
  justify-content: center;
  align-items: center;
  z-index: 999;
}

.modal-content {
  background-color: #fff;
  width: 90%;
  border-radius: 8px;
  padding: 20px;
}

.modal-title {
  font-size: 18px;
  font-weight: bold;
  color: #333;
  margin-bottom: 20px;
  display: block;
}

.reason-list {
  margin-bottom: 20px;
}

.reason-item {
  display: flex;
  align-items: center;
  margin-bottom: 15px;
}

.reason-item text {
  margin-left: 10px;
  font-size: 16px;
  color: #333;
}

.modal-buttons {
  display: flex;
  justify-content: space-between;
}

.cancel-reason-btn {
  flex: 1;
  height: 40px;
  line-height: 40px;
  background-color: #fff;
  color: #666;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 16px;
  margin-right: 10px;
}

.confirm-reason-btn {
  flex: 1;
  height: 40px;
  line-height: 40px;
  background-color: #ff6700;
  color: #fff;
  border: none;
  border-radius: 4px;
  font-size: 16px;
}
.v-icon {
  font-size: 18px;
  margin-left: 6px;
  color: #999;
  vertical-align: middle;
  cursor: pointer;
}
.custom-modal {
  position: fixed;
  left: 0; right: 0; bottom: 0;
  top: 0;
  background: rgba(0,0,0,0.3);
  z-index: 9999;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}
.custom-modal-content {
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
.custom-modal-header {
  display: flex;
  justify-content: center;
  align-items: center;
  position: relative;
  margin-bottom: 18px;
  height: 40px;
}
.custom-modal-title {
  font-size: 18px;
  font-weight: bold;
  flex: 1;
  text-align: center;
  z-index: 1;
  line-height: 40px;
}
.custom-modal-close {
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
.reason-list {
  margin-bottom: 20px;
}
.reason-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
  padding: 0 2px;
}
.reason-text {
  font-size: 16px;
  color: #333;
}
.modal-buttons {
  display: flex;
  justify-content: space-between;
  gap: 16px;
}
.ellipse-btn {
  flex: 1;
  height: 40px;
  line-height: 40px;
  border-radius: 20px;
  font-size: 16px;
  border: none;
  background: #f5f5f5;
  color: #666;
  margin: 0;
}
.yellow-btn {
  background: #ffbe00;
  color: #fff;
}
.reason-list-margin {
  margin-top: 10px;
}
.product-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.v-icon.open {
  transform: rotate(180deg);
}
.price-item.total {
  user-select: none;
}
.price-label-v {
  display: flex;
  align-items: center;
  gap: 2px;
}
.copy-btn.black {
  color: #222;
}
.copy-sep {
  color: #ccc;
  margin: 0 4px;
}
.gray-link {
  color: #999;
}
.collapse-toggle {
  text-align: center;
  margin: 8px 0 0 0;
  cursor: pointer;
}
.collapse-text {
  color: #999;
  font-size: 14px;
}
.ad-banner {
  width: 100%;
  padding: 5px;
  display: flex;
  justify-content: center;
  margin-top: 1px;
  background: transparent;
  margin-bottom: 24px;
}
.ad-img {
  width: 95vw;
  height: 60px;
  border-radius: 30px / 50%;
  box-shadow: 0 2px 8px rgba(0,0,0,0.04);
  margin: 10px 0;
  object-fit: cover;
}
.footer-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  background: #fff;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  padding: 8px 10px;
  box-shadow: 0 -1px 3px rgba(0,0,0,0.06);
  z-index: 10;
}
.footer-btns-col {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  width: 100%;
}
.footer-icon-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: none;
  border: none;
  box-shadow: none;
  padding: 0;
  margin: 0;
  min-width: 80rpx;
}
.footer-icon-label {
  font-size: 20rpx;
  color: #999;
  margin-top: 4rpx;
}
.footer-btn-row {
  display: flex;
  align-items: center;
  gap: 6px;
}
.footer-btn {
  min-width: 90px;
  height: 38px;
  line-height: 38px;
  border-radius: 19px;
  font-size: 15px;
  border: none;
  padding: 0 18px;
  box-shadow: none;
}
.footer-btn.cancel {
  background: #f5f5f5;
  color: #333;
}
.footer-btn.pay {
  background: #FC9900;
  color: #fff;
}
.guarantee-text {
  color: #999;
  font-size: 12px;
  margin-left: 6px;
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
