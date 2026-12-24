<template>
  <view class="pay-success-container">
    <!-- 成功图标 -->
    <view class="success-icon-wrap">
      <view class="success-circle">
        <u-icon name="checkmark" size="48" color="#fff"></u-icon>
      </view>
    </view>

    <!-- 成功标题 -->
    <text class="success-title">订单支付成功</text>

    <!-- 用户信息 -->
    <view class="user-info" v-if="userAvatar || userNickname">
      <image :src="userAvatar" class="user-avatar" mode="aspectFill"></image>
      <text class="user-nickname">{{ userNickname }}</text>
    </view>

    <!-- 操作按钮 -->
    <view class="action-area">
      <button class="action-btn primary" @click="contactSeller">联系商家</button>
      <button class="action-btn outline" @click="viewOrder">查看订单</button>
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

export default {
  mixins: [contactMixin],
  data() {
    return {
      orderNo: '',
      sellerId: '',
      userNickname: '',
      userAvatar: ''
    };
  },
  async onLoad(options) {
    if (options.orderNo) {
      this.orderNo = options.orderNo;
    }
    this.sellerId = options.sellerId || '';
    this.loadUserInfo();
    // 通过订单详情获取 sellerId
    if (!this.sellerId && this.orderNo) {
      this.loadSellerId();
    }
    // 支付成功后请求订阅消息授权（发货通知）
    this.$nextTick(() => {
      this.requestSubscribeMessage();
    });
  },
  methods: {
    async loadSellerId() {
      try {
        const res = await this.$get('/order/detail', { orderNo: this.orderNo });
        if (res.code === 200 && res.data && res.data.sellerId) {
          this.sellerId = res.data.sellerId;
        }
      } catch (e) {
        console.warn('[支付成功] 获取sellerId失败:', e);
      }
    },
    loadUserInfo() {
      const userInfo = uni.getStorageSync('userInfo') || {};
      this.userNickname = userInfo.nickname || userInfo.userName || '';
      const avatarName = userInfo.userAvatar || userInfo.avatarUrl || userInfo.avatar || '';
      if (avatarName) {
        this.userAvatar = imageUtil.getImageUrl(avatarName);
      } else if (userInfo.avatarName) {
        this.userAvatar = imageUtil.getImageUrl(userInfo.avatarName);
      }
    },
    // 请求订阅消息授权（发货通知）
    requestSubscribeMessage() {
      // #ifdef MP-WEIXIN
      const templates = (getApp().globalData || {}).subscribeTemplates || {};
      const tmplIds = [];
      if (templates.orderTrade) tmplIds.push(templates.orderTrade);
      if (templates.shipping) tmplIds.push(templates.shipping);
      if (tmplIds.length > 0) {
        wx.requestSubscribeMessage({
          tmplIds: tmplIds,
          success(res) {
            console.log('[订阅消息] 授权结果:', res);
          },
          fail(err) {
            console.warn('[订阅消息] 授权失败或用户拒绝:', err);
          }
        });
      }
      // #endif
    },

    contactSeller() {
      this.openContactOptions(this.sellerId);
    },

    viewOrder() {
      uni.redirectTo({
        url: `/subpages/order/others/orderDetail?orderNo=${this.orderNo}`
      });
    }
  }
};
</script>

<style lang="scss" scoped>
.pay-success-container {
  min-height: 100vh;
  background-color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 0 40rpx;
}

/* 成功图标 */
.success-icon-wrap {
  margin-top: 120rpx;
  margin-bottom: 40rpx;
}

.success-circle {
  width: 120rpx;
  height: 120rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, #ff9500, #ff6700);
  display: flex;
  align-items: center;
  justify-content: center;
}

/* 成功标题 */
.success-title {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
  margin-bottom: 32rpx;
}

/* 用户信息 */
.user-info {
  display: flex;
  align-items: center;
  margin-bottom: 80rpx;
}

.user-avatar {
  width: 72rpx;
  height: 72rpx;
  border-radius: 50%;
  margin-right: 16rpx;
  background-color: #f5f5f5;
}

.user-nickname {
  font-size: 30rpx;
  color: #333;
  font-weight: 500;
}

/* 操作按钮 */
.action-area {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 24rpx;
}

.action-btn {
  width: 100%;
  height: 88rpx;
  line-height: 88rpx;
  border-radius: 44rpx;
  font-size: 30rpx;
  text-align: center;
  box-sizing: border-box;
  margin: 0;
  padding: 0;

  &.primary {
    background: linear-gradient(135deg, #ff9500, #ff6700);
    color: #fff;
    border: none;
  }

  &.outline {
    background: #fff;
    color: #ff6700;
    border: 2rpx solid #ff6700;
  }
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
