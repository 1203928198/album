<template>
  <view class="container">
    <!-- 顶部导航 -->
    <view class="nav-bar">
      <view class="nav-back" @click="goBack">
        <text class="nav-back-icon">‹</text>
      </view>
      <text class="nav-title">微商相册</text>
      <text class="nav-right" @click="showTutorial">使用教程</text>
    </view>

    <!-- 内容区域 -->
    <view class="content">
      <!-- 顶部描述 -->
      <view class="top-description">
        <input type="text" placeholder="贴贴微商相册个人主页地址" />
      </view>

      <!-- 历史记录 -->
      <view class="history-section">
        <view class="history-title">
          <text class="history-text">历史记录</text>
        </view>

        <view class="history-item">
          <view class="shop-info">
            <text class="shop-label">相册网址</text>
            <text class="shop-url" @click="copyUrl">{{ shopUrl }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 底部按钮 -->
    <view class="bottom-action">
      <view class="next-btn" @click="nextStep">
        <text class="next-btn-text">下一步</text>
      </view>
    </view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      shopUrl: "https://A2201906251802489070132977.szweqo.com/",
    };
  },
  methods: {
    // 返回上一页
    goBack() {
      uni.navigateBack({
        delta: 1,
      });
    },

    // 显示使用教程
    showTutorial() {
      uni.showToast({
        title: "点击了使用教程",
        icon: "none",
      });
    },

    // 复制店铺链接
    copyUrl() {
      uni.setClipboardData({
        data: this.shopUrl,
        success: () => {
          uni.showToast({
            title: "链接已复制",
            icon: "success",
          });
        },
      });
    },

    // 下一步
    nextStep() {
      const url = "https://a.wsxc.cn/qz4R0EE";

      // #ifdef H5
      window.open(url);
      // #endif

      // #ifdef MP-WEIXIN
      // 微信小程序：复制链接到剪贴板，提示用户在浏览器中打开
      uni.setClipboardData({
        data: url,
        success: () => {
          uni.showModal({
            title: '提示',
            content: '链接已复制，请在浏览器中粘贴打开',
            showCancel: false,
            confirmText: '我知道了'
          });
        },
        fail: () => {
          uni.showToast({
            title: '复制链接失败',
            icon: 'none'
          });
        }
      });
      // #endif

      // #ifdef APP-PLUS
      // App端：使用plus API打开外部浏览器
      plus.runtime.openWeb(url);
      // #endif
    },
  },
};
</script>

<style scoped>
.container {
  background-color: #f7f7f7;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

/* 顶部导航 */
.nav-bar {
  display: flex;
  align-items: center;
  background-color: #fff;
  height: 88rpx;
  padding: 0 30rpx;
  position: relative;
  border-bottom: 1px solid #f0f0f0;
}

.nav-back {
  position: absolute;
  left: 30rpx;
  width: 40rpx;
  height: 40rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 10;
}

.nav-back-icon {
  font-size: 44rpx;
  color: #333;
  font-weight: bold;
}

.nav-title {
  text-align: center;
  font-size: 34rpx;
  font-weight: 500;
  color: #333;
}

.nav-right {
  position: absolute;
  right: 30rpx;
  font-size: 28rpx;
  color: #4285f4;
}

/* 内容区域 */
.content {
  padding: 40rpx 30rpx;
}

.top-description {
  margin-bottom: 60rpx;
  background-color: #fff;
  border-radius: 16rpx;
  padding: 1rem;
}

.description-text {
  font-size: 28rpx;
  color: #666;
  line-height: 1.6;
}

/* 历史记录 */
.history-section {
  background-color: #fff;
  border-radius: 16rpx;
  overflow: hidden;
}

.history-title {
  padding: 32rpx 30rpx;
  background-color: #fff;
  border-bottom: 1px solid #f0f0f0;
}

.history-text {
  font-size: 32rpx;
  font-weight: 500;
  color: #333;
}

.history-item {
  padding: 30rpx;
  background-color: #fff;
}

.shop-info {
  display: flex;
  align-items: flex-start;
}

.shop-label {
  font-size: 28rpx;
  color: #333;
  margin-right: 16rpx;
  flex-shrink: 0;
  line-height: 1.6;
}

.shop-url {
  font-size: 28rpx;
  color: #4285f4;
  line-height: 1.6;
  word-break: break-all;
}

/* 底部按钮 */
.bottom-action {
  position: fixed;
  bottom: 0;
  width: 100%;
  padding: 30rpx;
  background-color: #fff;
  border-top: 1px solid #f0f0f0;
}

.next-btn {
  width: 100%;
  height: 88rpx;
  background-color: #4285f4;
  border-radius: 44rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}

.next-btn-text {
  font-size: 32rpx;
  color: #fff;
  font-weight: 500;
}

/* 适配安全区域 */
.bottom-action {
  padding-bottom: calc(30rpx + env(safe-area-inset-bottom));
}
</style>
