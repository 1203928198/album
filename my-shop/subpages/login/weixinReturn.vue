<template>
  <view class="weixin-return-container">
    <view class="loading-box">
      <u-loading mode="circle" size="60" color="#06c05f"></u-loading>
      <text class="loading-text">{{ statusText }}</text>
    </view>
  </view>
</template>

<script>
// #ifdef H5
import {
  fetchScanConfig,
  parseScanCallback,
  verifySign,
  isTimestampValid,
  handleScanLogin,
  cleanScanCallbackParams,
  getScanSignKey
} from '@/utils/wechat-scan-login.js'
// 需求「链接店铺登录弹窗要和登录界面参数一样」：扫码/授权登录完成后，
// 如果当前浏览器还在链接店铺（分享进店）会话里，要回到店铺页，而不是丢到首页。
import { getShareShopRootUrl } from '@/utils/shareShopSession.js'

export default {
  data() {
    return {
      statusText: '正在登录...'
    }
  },
  onLoad(options) {
    this.processCallback(options)
  },
  methods: {
    async processCallback(options) {
      // 0. 设置处理中标记，防止 App.vue 在回调处理期间强制跳转登录页
      uni.setStorageSync('__wechat_scan_login_in_progress__', true)

      try {
        // 1. 检查是否已登录
        const existingToken = uni.getStorageSync('token')
        if (existingToken) {
          console.log('[微信扫码登录] 已有登录态，直接跳转首页')
          this.redirectToHome()
          return
        }

        // 2. 解析回调参数
        const params = parseScanCallback()
        if (!params) {
          console.warn('[微信扫码登录] 回调参数缺失')
          this.showError('登录参数缺失')
          return
        }

        // 3. 主动获取配置（跨页面跳转后缓存可能丢失，重新请求兜底）
        await fetchScanConfig()

        // 4. 验证签名
        var signKey = getScanSignKey()
        if (!verifySign(params, signKey)) {
          console.error('[微信扫码登录] 签名验证失败')
          this.showError('签名验证失败')
          return
        }

        // 5. 验证时间戳
        if (params.timestamp && !isTimestampValid(params.timestamp)) {
          console.warn('[微信扫码登录] 时间戳已过期:', params.timestamp)
          this.showError('登录已过期，请重新登录')
          return
        }

        console.log('[微信扫码登录] 验签通过，开始处理登录')

        // 6. 调后端接口换取正式 token
        try {
          await handleScanLogin(params, this)
          console.log('[微信扫码登录] 登录成功')
          this.redirectToHome()
        } catch (err) {
          // 用户信息获取失败，但 token 已存储，仍然跳转首页
          console.warn('[微信扫码登录] 用户信息获取失败，但 token 已保存:', err)
          this.redirectToHome()
        }
      } catch (e) {
        console.error('[微信扫码登录] 处理异常:', e)
        this.showError('登录失败，请重试')
      } finally {
        // 6. 清除 URL 参数和处理标记
        cleanScanCallbackParams()
        uni.removeStorageSync('__wechat_scan_login_in_progress__')
      }
    },

    showError(message) {
      this.statusText = message
      uni.showToast({
        title: message,
        icon: 'none',
        duration: 2000
      })
      setTimeout(() => {
        uni.reLaunch({
          url: '/subpages/login/login'
        })
      }, 1500)
    },

    redirectToHome() {
      // 链接店铺（?from=share&shopLink=xxx）访客扫码登录后：回到店铺页，
      // 保持与「登录弹窗登录成功」一致的落点（否则客户登录完会被丢到首页，
      // 找不到刚才看的店铺）。没有分享会话时行为不变，仍回首页。
      let target = '/pages/index/index'
      try {
        const shareTarget = getShareShopRootUrl()
        if (shareTarget && shareTarget.indexOf('/subpages/user/user') === 0) {
          target = shareTarget
        }
      } catch (e) {
        // 取不到分享会话就回首页，不影响登录本身
      }
      uni.reLaunch({
        url: target
      })
    }
  }
}
// #endif

// #ifndef H5
// 非 H5 平台不渲染此页面（该页面仅 H5 扫码登录回调使用）
export default {
  onLoad() {
    uni.reLaunch({
      url: '/pages/index/index'
    })
  }
}
// #endif
</script>

<style scoped>
.weixin-return-container {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100vh;
  background-color: #fff;
}

.loading-box {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.loading-text {
  margin-top: 30rpx;
  font-size: 28rpx;
  color: #999;
}
</style>
