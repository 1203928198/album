<!--
  LoginPopup - 全局登录弹窗（仅 MP-WEIXIN）
  P0：「先浏览后登录」—— 监听 SHOW_LOGIN_POPUP 事件，原地弹窗完成微信登录
  登录成功后自动通知 HTTP 队列重放请求（通过 AUTH_READY 事件）
-->
<template>
  <view v-if="visible" class="login-popup-overlay" @touchmove.stop.prevent>
    <view class="login-popup-card">
      <view class="popup-header">
        <text class="popup-title">请先登录</text>
        <view class="popup-close" @tap="handleCancel">
          <text class="close-icon">×</text>
        </view>
      </view>
      <view class="popup-body">
        <text class="popup-desc">{{ reason || '登录后可继续操作' }}</text>
        <button
          class="popup-btn-wechat"
          :disabled="loading"
          @tap="handleWechatLogin"
        >
          <text class="btn-icon">💬</text>
          <text>{{ loading ? '正在登录...' : '微信一键登录' }}</text>
        </button>
      </view>
      <view class="popup-footer">
        <text class="agreement-text">
          登录即同意
          <text class="link" @tap="openAgreement">《用户服务协议》</text>
          和
          <text class="link" @tap="openPrivacy">《隐私政策》</text>
        </text>
      </view>
    </view>
  </view>
</template>

<script>
import { resetLoginRedirectFlag } from '@/utils/http.js'
import baseUrl from '@/utils/BaseUrl.js'

export default {
  name: 'LoginPopup',
  data() {
    return {
      visible: false,
      loading: false,
      reason: ''
    }
  },
  created() {
    // 监听全局登录弹窗事件
    uni.$on('SHOW_LOGIN_POPUP', this.handleShow)
  },
  beforeDestroy() {
    uni.$off('SHOW_LOGIN_POPUP', this.handleShow)
  },
  methods: {
    handleShow(payload = {}) {
      if (this.visible) return
      this.reason = payload.reason || ''
      this.visible = true
    },

    handleCancel() {
      this.visible = false
      this.loading = false
      // 通知 HTTP 队列：登录取消，拒绝所有排队请求
      uni.$emit('SILENT_LOGIN_FAILED', { reason: 'user_cancel' })
    },

    handleWechatLogin() {
      if (this.loading) return
      this.loading = true

      uni.login({
        success: (loginRes) => {
          const code = loginRes && loginRes.code
          if (!code) {
            this.loading = false
            uni.showToast({ title: '获取微信授权失败', icon: 'none' })
            return
          }

          const loginParams = { code }
          const fxUserId = uni.getStorageSync('fx_user_id')
          if (fxUserId) {
            loginParams.FxUserId = parseInt(fxUserId)
          }

          // 直接调用 uni.request 避免触发拦截器的弹窗循环
          uni.request({
            url: baseUrl + '/user/auth/wxLogin',
            method: 'POST',
            data: loginParams,
            header: { 'Content-Type': 'application/json' },
            timeout: 15000,
            success: (res) => {
              this.loading = false
              if (res.statusCode === 200 && res.data && res.data.code === 200) {
                this.onLoginSuccess(res.data.data)
              } else {
                const msg = (res.data && res.data.message) || '登录失败，请重试'
                uni.showToast({ title: msg, icon: 'none' })
              }
            },
            fail: () => {
              this.loading = false
              uni.showToast({ title: '网络异常，请重试', icon: 'none' })
            }
          })
        },
        fail: () => {
          this.loading = false
          uni.showToast({ title: '微信登录失败，请重试', icon: 'none' })
        }
      })
    },

    onLoginSuccess(data) {
      const token = data && data.token
      const user = data && data.user
      if (!token || !user) {
        uni.showToast({ title: '登录失败，请重试', icon: 'none' })
        return
      }

      const tokenWithBearer = token.startsWith('Bearer ') ? token : `Bearer ${token}`

      uni.setStorageSync('token', tokenWithBearer)
      uni.setStorageSync('id', user.userId)
      uni.setStorageSync('userInfo', user)
      uni.setStorageSync('__known_user__', true)
      uni.setStorageSync('loginMethod', 'wechat')

      const hasPhone = !!(user.phone)
      const hasWechat = !!(user.openid || user.unionid)
      uni.setStorageSync('hasPhone', hasPhone)
      uni.setStorageSync('hasWechat', hasWechat)

      const fxUserId = uni.getStorageSync('fx_user_id')
      if (fxUserId) {
        uni.removeStorageSync('fx_user_id')
      }

      resetLoginRedirectFlag()

      // 关闭弹窗
      this.visible = false

      // 通知 HTTP 队列：登录成功，重放请求
      uni.$emit('AUTH_READY', { user })

      uni.showToast({ title: '登录成功', icon: 'success', duration: 1500 })
    },

    openAgreement() {
      uni.navigateTo({ url: '/subpages/agreement/user-agreement' })
    },

    openPrivacy() {
      uni.navigateTo({ url: '/subpages/agreement/privacy-policy' })
    }
  }
}
</script>

<style scoped>
.login-popup-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 9999;
  background: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
}

.login-popup-card {
  width: 600rpx;
  background: #fff;
  border-radius: 24rpx;
  overflow: hidden;
  box-shadow: 0 20rpx 60rpx rgba(0, 0, 0, 0.15);
}

.popup-header {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 36rpx 30rpx 16rpx;
  position: relative;
}

.popup-title {
  font-size: 34rpx;
  font-weight: 700;
  color: #333;
}

.popup-close {
  position: absolute;
  right: 20rpx;
  top: 20rpx;
  width: 56rpx;
  height: 56rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}

.close-icon {
  font-size: 40rpx;
  color: #999;
  line-height: 1;
}

.popup-body {
  padding: 24rpx 40rpx 36rpx;
  text-align: center;
}

.popup-desc {
  display: block;
  font-size: 28rpx;
  color: #666;
  margin-bottom: 36rpx;
}

.popup-btn-wechat {
  width: 100%;
  height: 88rpx;
  background: #07c160;
  color: #fff;
  font-size: 30rpx;
  font-weight: 600;
  border-radius: 44rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
  border: none;
}

.popup-btn-wechat::after {
  border: none;
}

.popup-btn-wechat[disabled] {
  opacity: 0.6;
}

.btn-icon {
  font-size: 36rpx;
}

.popup-footer {
  padding: 0 40rpx 32rpx;
  text-align: center;
}

.agreement-text {
  font-size: 22rpx;
  color: #999;
}

.link {
  color: #3576f5;
}
</style>
