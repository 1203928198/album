<template>
  <view class="vip-container">
    <!-- 顶部导航栏 -->

    <view class="top-bar">
      <u-icon
        @click="handleBack"
        style="position: absolute; left: 30rpx"
        name="arrow-left"
        size="45"
      ></u-icon>

      <text class="title">VIP会员</text>
      <!-- <text></text> -->
    </view>

    <view class="profile">
      <image class="avatar" src="https://qaw.wwyxc.xyz/api/files/images/public/avatar.png"></image>
      <view class="username">用户名</view>
      <view class="vip-tag"> 会员</view>
    </view>

    <view class="card-list">
      <view class="vip-card" v-for="(item, index) in vipPlans" :key="index">
        <view class="price">¥{{ item.price }}/{{ item.cycle }}</view>
        <view class="desc">{{ item.monthPrice }}元/月</view>
        <view class="type">{{ item.type }}</view>
        <view class="space">{{ item.space }}</view>
      </view>
    </view>

    <swiper class="swiper-dot" indicator-dots="true" autoplay="false"></swiper>

    <view class="benefits">
      <view class="benefits-title">会员权益</view>
      <view class="benefits-table">
        <view class="table-header">
          <text> </text>
          <text>云空间版</text>
          <text>商场版</text>
          <text>企业版</text>
        </view>
        <view class="table-row" v-for="(row, index) in benefits" :key="index">
          <text>{{ row.label }}</text>
          <text>{{ row.basic }}</text>
          <text>{{ row.standard }}</text>
          <text>{{ row.pro }}</text>
        </view>
      </view>
    </view>

    <view class="actions">
      <button class="btn-ghost" @click="handleClick('卡密支付')">
        卡密支付
      </button>
      <button class="btn-solid" @click="handleClick('立即开通')">
        立即开通
      </button>
    </view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      vipPlans: [
        {
          price: 38,
          cycle: "半年",
          monthPrice: 6.3,
          type: "云相册",
          space: "300G空间/无限图文",
        },
        {
          price: 108,
          cycle: "年",
          monthPrice: 9,
          type: "商城版",
          space: "1T空间/无限图文",
        },
        {
          price: 198,
          cycle: "年",
          monthPrice: 16.5,
          type: "企业版",
          space: "5T空间/团队协作",
        },
      ],
      benefits: [
        { label: "存储空间", basic: "300G", standard: "1T", pro: "5T" },
        { label: "发布图文", basic: "✔", standard: "✔", pro: "✔" },
        { label: "批量转发", basic: "✔", standard: "✔", pro: "✔" },
        { label: "店铺装修", basic: "✘", standard: "✔", pro: "✔" },
        { label: "团队协作", basic: "✘", standard: "✘", pro: "✔" },
        { label: "API接口", basic: "✘", standard: "✘", pro: "✔" },
      ],
    };
  },
  methods: {
    handleBack() {
      uni.navigateBack();
    },
    handleClick(type) {
      uni.showToast({
        title: `点击了${type}`,
        icon: "none",
      });
    },
  },
};
</script>

<style scoped>
.vip-container {
  background: linear-gradient(to bottom right, #eaf4ff, #fff);
  padding: 20rpx;
  min-height: 100vh;
}
.top-bar {
	margin-top: 30px;
  display: flex;
  align-items: center;
  margin-bottom: 30rpx;
  justify-content: space-around;
}
.back-btn {
  font-size: 36rpx;
  margin-right: 20rpx;
  color: #666;
}
.title {
  font-size: 36rpx;
  font-weight: bold;
}
.profile {
  display: flex;
  align-items: center;
  flex-direction: column;
  margin-bottom: 30rpx;
}
.avatar {
  width: 100rpx;
  height: 100rpx;
  border-radius: 50%;
  margin-bottom: 10rpx;
}
.username {
  font-size: 30rpx;
  font-weight: bold;
}
.vip-tag {
  font-size: 24rpx;
  color: #f8c02e;
}
.card-list {
  display: flex;
  justify-content: space-around;
  margin-bottom: 20rpx;
  flex-wrap: wrap;
}
.vip-card {
  background: #fffaf3;
  border: 2rpx solid #ffe3a1;
  border-radius: 20rpx;
  padding: 20rpx;
  text-align: center;
  width: 220rpx;
  margin: 10rpx;
}
.price {
  font-size: 34rpx;
  font-weight: bold;
  color: #f85a00;
}
.desc {
  font-size: 24rpx;
  color: #999;
  margin: 5rpx 0;
}
.type {
  font-size: 28rpx;
  font-weight: bold;
  color: #333;
}
.space {
  font-size: 24rpx;
  color: #999;
}
.swiper-dot {
  height: 20rpx;
  margin-bottom: 30rpx;
}
.benefits {
  margin-bottom: 40rpx;
}
.benefits-title {
  font-size: 32rpx;
  font-weight: bold;
  margin-bottom: 20rpx;
}
.benefits-table {
  width: 100%;
}
.table-header,
.table-row {
  display: flex;
  justify-content: space-between;
  padding: 10rpx 0;
  font-size: 26rpx;
  color: #333;
}
.table-header {
  font-weight: bold;
  border-bottom: 2rpx solid #eee;
  margin-bottom: 10rpx;
}
.actions {
  display: flex;
  justify-content: space-between;
  padding: 0 10rpx;
}
.btn-ghost {
  flex: 1;
  margin-right: 10rpx;
  background: #fff;
  border: 2rpx solid #f8c02e;
  color: #f8c02e;
  border-radius: 40rpx;
  height: 80rpx;
  line-height: 80rpx;
  text-align: center;
}
.btn-solid {
  flex: 1;
  background: linear-gradient(to right, #ffcc66, #ff9966);
  color: white;
  border-radius: 40rpx;
  height: 80rpx;
  line-height: 80rpx;
  text-align: center;
}
</style>
