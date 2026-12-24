<template>
  <scroll-view scroll-y class="customer-service-page" :style="{ height: '100vh' }"
    :refresher-enabled="_refresherEnabled"
    <!-- #ifdef APP-PLUS -->
    :refresher-default-style="_appRefreshStyle"
    <!-- #endif -->
    :refresher-triggered="refreshTriggered"
    @refresherrefresh="onScrollViewRefresh">
  <!-- #ifdef APP-PLUS -->
  <view v-if="refreshTriggered" class="app-refresh-indicator">
    <view class="app-refresh-dot"></view>
    <view class="app-refresh-dot"></view>
    <view class="app-refresh-dot"></view>
  </view>
  <!-- #endif -->
    <view v-if="loading" class="loading-container">
      <u-loading mode="circle" size="60"></u-loading>
      <text class="loading-text">加载中...</text>
    </view>

    <view v-else-if="serviceList.length > 0" class="service-list">
      <view
        v-for="(service, index) in serviceList"
        :key="index"
        class="service-card"
        @click="onServiceTap(service)"
      >
        <!-- 图标 + 标题 -->
        <view class="card-header">
          <view class="icon-circle" :class="'icon-' + service.type.toLowerCase()">
            <u-icon :name="getTypeIcon(service.type)" size="36" color="#fff"></u-icon>
          </view>
          <text class="card-title">{{ service.name }}</text>
        </view>

        <!-- 二维码类型（微信客服） -->
        <view v-if="service.qrCodeUrl" class="card-body qrcode-body">
          <image
            :src="service.qrCodeUrl"
            class="qrcode-image"
            mode="aspectFit"
            @longpress.stop="longPressSaveQRCode(service.qrCodeUrl)"
          />
       <!--   <text class="qrcode-tip">点击放大二维码</text> -->
        </view>

        <!-- 文本类型（QQ/QQ群/电话/邮箱/自定义联系方式） -->
        <view v-else-if="service.displayValue" class="card-body text-body">
          <text class="display-value">{{ service.displayValue }}</text>
        </view>

        <!-- 操作按钮（微信客服仅配置了跳转链接时才显示）-->
        <view class="card-footer" v-if="hasFooter(service)">
          <view v-if="service.type === 'PHONE'" class="action-btn call-btn" @click.stop="makePhoneCall(service.displayValue)">
            <u-icon name="phone" size="28" color="#fff"></u-icon>
            <text class="action-text">拨打电话</text>
          </view>
          <view v-else-if="service.jumpUrl" class="action-btn link-btn" @click.stop="openServiceLink(service)">
            <u-icon name="arrow-rightward" size="28" color="#fff"></u-icon>
            <text class="action-text">立即打开</text>
          </view>
          <!-- <view v-else-if="service.type === 'WECHAT'" class="action-btn wechat-btn" @click="enlargeQRCode(service.qrCodeUrl)">
            <u-icon name="scan" size="28" color="#fff"></u-icon>
            <text class="action-text">扫码添加</text>
          </view> -->
          <view v-else class="action-btn copy-btn" @click="copyToClipboard(service.displayValue, service.name)">
            <u-icon name="file-text" size="28" color="#fff"></u-icon>
            <text class="action-text">复制</text>
          </view>
        </view>
      </view>
    </view>

    <view v-else class="empty-container">
      <u-icon name="kefu-ermai" size="100" color="#ddd"></u-icon>
      <text class="empty-text">暂无客服信息</text>
      <text class="empty-sub">管理员可在后台配置客服联系方式</text>
    </view>
  </scroll-view>
</template>

<script>
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
  import { normalizeImageUrl } from '@/utils/imageUrl.js';
  // 管理端客服配置（联系方式/客服跳转链接，configType = CUSTOMER_SERVICE）
  import { loadCustomerServiceConfig, getCustomerServiceConfig, openCustomerService } from '@/utils/customerServiceConfig.js';
export default {
  data() {
    return {
      // 客服项完全由管理端配置下发（marketing-config/CUSTOMER_SERVICE 的 items）；
      // 未配置 items 时只剩公众号关注（WECHAT_FOLLOW）补的微信客服卡，都没有则显示「暂无客服信息」
      serviceList: [],
      loading: false,
      followQrCodeVersion: '',
      followQrCodeSource: '',
      followConfigTimer: null,
      followConfigRefreshMs: 5000
    }
  },
  async onLoad() {
    // 顺序固定：先公众号关注配置（可能补一张微信客服卡），再应用管理端客服配置
    await this.loadFollowConfig()
    await this.applyServiceConfig()
  },
  async onShow() {
    await this.loadFollowConfig()
    await this.applyServiceConfig()
    this.startFollowConfigPolling()
  },
  onHide() {
    this.stopFollowConfigPolling()
  },
  onUnload() {
    this.stopFollowConfigPolling()
  },
  methods: {
    // 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）：公众号配置 + 管理端客服配置一起刷新
    async refreshData() {
      await this.loadFollowConfig();
      await this.applyServiceConfig();
    },
    // 【管理端配置】加载客服页展示项（marketing-config/CUSTOMER_SERVICE）：
    // 1. 配置了 items → 完全按 items 渲染（QQ / QQ群 / 微信客服 / 自定义联系方式，均可配跳转链接）
    // 2. 未配置 items → 兼容旧字段 contact / serviceUrl，其余保持内置默认条目
    async applyServiceConfig() {
      try {
        await loadCustomerServiceConfig((url, params, options) => this.$get(url, params, options), { force: true });
      } catch (e) {
        console.error('加载客服配置失败:', e)
        return
      }
      const { contact, serviceUrl, items } = getCustomerServiceConfig()
      if (items.length) {
        this.serviceList = items.map(item => this.buildServiceCard(item))
        return
      }
      // 先移除旧的配置卡片，避免重复插入
      this.serviceList = this.serviceList.filter(item => item.type !== 'CONTACT' && item.type !== 'LINK')
      const configCards = []
      if (contact) {
        configCards.push({
          type: 'CONTACT',
          name: '联系方式',
          displayValue: contact,
          displayOrder: 0
        })
      }
      if (serviceUrl) {
        configCards.push({
          type: 'LINK',
          name: '在线客服',
          displayValue: serviceUrl,
          jumpUrl: serviceUrl,
          displayOrder: 0
        })
      }
      if (configCards.length) {
        this.serviceList = configCards.concat(this.serviceList)
      }
    },

    // 管理端 items → 客服卡片（微信二维码需要补缓存版本，替换二维码后能立即刷新）
    buildServiceCard(item) {
      const qrCodeUrl = item.type === 'WECHAT' && item.qrCodeUrl
        ? this.appendCacheVersion(normalizeImageUrl(item.qrCodeUrl, uploadUrl), this.followQrCodeVersion)
        : ''
      return {
        type: item.type,
        name: item.name || item.type,
        displayValue: item.value,
        jumpUrl: item.jumpUrl,
        qrCodeUrl,
        // fromItems：标记为管理端配置项，避免被公众号关注配置覆盖
        fromItems: true,
        displayOrder: item.sort
      }
    },

    // 整卡点击：优先跳转链接，其次按类型拨号 / 预览二维码 / 复制
    onServiceTap(service) {
      if (!service) return
      if (service.jumpUrl) {
        this.openServiceLink(service)
        return
      }
      if (service.type === 'PHONE' && service.displayValue) {
        this.makePhoneCall(service.displayValue)
        return
      }
      if (service.qrCodeUrl) {
        this.previewQrCode(service)
        return
      }
      if (service.displayValue) {
        this.copyToClipboard(service.displayValue, service.name)
      }
    },

    // 微信客服未配跳转链接时：点击卡片预览二维码
    previewQrCode(service) {
      if (!service || !service.qrCodeUrl) return
      uni.previewImage({ urls: [service.qrCodeUrl] })
    },

    // 底部按钮显示规则：微信客服只有配置了跳转链接才显示按钮
    hasFooter(service) {
      if (!service) return false
      if (service.type === 'WECHAT') return !!service.jumpUrl
      return !!(service.displayValue || service.jumpUrl)
    },

    // 跳转：按平台/链接类型分流（小程序内路径 / H5 / App / 小程序复制链接兜底）
    openServiceLink(service) {
      const url = service && (service.jumpUrl || service.serviceUrl)
      if (!openCustomerService(url)) {
        uni.showToast({ title: '暂未配置客服链接', icon: 'none' })
      }
    },

    async loadFollowConfig() {
      this.loading = true
      const requestVersion = Date.now()
      try {
        const res = await this.$get('/marketing-config/WECHAT_FOLLOW', {
          _t: requestVersion
        }, {
          showLoading: false
        })
        if (res && res.code === 200 && res.data) {
          if (Number(res.data.isEnabled) !== 1) {
            // 公众号关注未启用：只移除内置微信卡，管理端配置的微信客服条目保留
            this.serviceList = this.serviceList.filter(item => item.type !== 'WECHAT' || item.fromItems)
            return
          }
        }
        if (res && res.code === 200 && res.data && res.data.configContent) {
          const content = JSON.parse(res.data.configContent)
          const nextQrCodeSource = content.qrCodeUrl || ''
          if (this.followQrCodeSource !== nextQrCodeSource) {
            this.followQrCodeSource = nextQrCodeSource
            this.followQrCodeVersion = requestVersion
          }
          const normalizedUrl = this.appendCacheVersion(
            normalizeImageUrl(content.qrCodeUrl, uploadUrl),
            this.followQrCodeVersion
          )
          const hasWechatItem = this.serviceList.some(item => item.type === 'WECHAT')
          if (!hasWechatItem) {
            this.serviceList.push({
              type: 'WECHAT',
              name: '微信客服',
              qrCodeUrl: normalizedUrl || '',
              displayOrder: 3
            })
          } else {
            // 管理端配置的微信客服（fromItems）用自己的二维码，不被公众号关注配置覆盖
            this.serviceList = this.serviceList.map(item => (
              item.type === 'WECHAT' && !item.fromItems
                ? { ...item, qrCodeUrl: normalizedUrl || '' }
                : item
            ))
          }
        }
      } catch (e) {
        console.error('加载公众号配置失败:', e)
      } finally {
        this.loading = false
      }
    },
    appendCacheVersion(url, version) {
      if (!url || !version || !/^https?:\/\//i.test(url)) return url
      const separator = url.includes('?') ? '&' : '?'
      return `${url}${separator}v=${version}`
    },
    startFollowConfigPolling() {
      this.stopFollowConfigPolling()
      this.followConfigTimer = setInterval(() => {
        this.loadFollowConfig()
      }, this.followConfigRefreshMs)
    },
    stopFollowConfigPolling() {
      if (this.followConfigTimer) {
        clearInterval(this.followConfigTimer)
        this.followConfigTimer = null
      }
    },

    getTypeIcon(type) {
      const icons = {
        'QQ': 'chat',
        'WECHAT': 'weixin-circle-fill',
        'QQ_GROUP': 'chat',
        'PHONE': 'phone',
        'EMAIL': 'email',
        'CONTACT': 'phone',
        'LINK': 'kefu-ermai',
        'CUSTOM': 'info-circle'
      }
      return icons[type] || 'info-circle'
    },

    copyToClipboard(value, label) {
      uni.setClipboardData({
        data: value,
        success: () => {
          uni.showToast({
            title: `${label}已复制`,
            icon: 'success'
          })
        }
      })
    },

    makePhoneCall(phoneNumber) {
      uni.makePhoneCall({
        phoneNumber
      })
    },

    longPressSaveQRCode(url) {
      uni.showLoading({ title: '保存中...' })
      const isLocal = url.startsWith('/') || url.startsWith('static')
      if (isLocal) {
        const filePath = url.startsWith('/') ? url : `/${url}`
        const fs = uni.getFileSystemManager()
        fs.readFile({
          filePath: filePath,
          success: (res) => {
            const tempFilePath = `${wx.env.USER_DATA_PATH}/qrcode_temp.png`
            fs.writeFile({
              filePath: tempFilePath,
              data: res.data,
              encoding: 'binary',
              success: () => {
                uni.hideLoading()
                uni.saveImageToPhotosAlbum({
                  filePath: tempFilePath,
                  success: () => {
                    uni.showToast({ title: '已保存到相册', icon: 'success' })
                  },
                  fail: () => {
                    uni.showToast({ title: '保存失败', icon: 'none' })
                  }
                })
              },
              fail: () => {
                uni.hideLoading()
                uni.showToast({ title: '保存失败', icon: 'none' })
              }
            })
          },
          fail: () => {
            uni.hideLoading()
            uni.showToast({ title: '保存失败', icon: 'none' })
          }
        })
      } else {
        uni.downloadFile({
          url: url,
          success: (res) => {
            uni.hideLoading()
            uni.saveImageToPhotosAlbum({
              filePath: res.tempFilePath,
              success: () => {
                uni.showToast({ title: '已保存到相册', icon: 'success' })
              },
              fail: () => {
                uni.showToast({ title: '保存失败', icon: 'none' })
              }
            })
          },
          fail: () => {
            uni.hideLoading()
            uni.showToast({ title: '下载失败', icon: 'none' })
          }
        })
      }
    }
  }
}
</script>

<style scoped lang="scss">
.customer-service-page {
  padding: 30rpx;
  background: #f5f6fa;

}

.service-list {
  display: flex;
  flex-direction: column;
  gap: 24rpx;
}

.service-card {
  background: #fff;
  border-radius: 20rpx;
  padding: 36rpx;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.06);
}

.card-header {
  display: flex;
  align-items: center;
  margin-bottom: 28rpx;
}

.icon-circle {
  width: 64rpx;
  height: 64rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 20rpx;
  flex-shrink: 0;
}

.icon-qq { background: linear-gradient(135deg, #12B7F5, #0d8ecf); }
.icon-wechat { background: linear-gradient(135deg, #07C160, #05a34e); }
.icon-qq_group { background: linear-gradient(135deg, #FF6B35, #e55a2b); }
.icon-phone { background: linear-gradient(135deg, #1e88e5, #1565c0); }
.icon-email { background: linear-gradient(135deg, #ab47bc, #8e24aa); }
.icon-contact { background: linear-gradient(135deg, #34d399, #059669); }
.icon-link { background: linear-gradient(135deg, #60a5fa, #2563eb); }
.icon-custom { background: linear-gradient(135deg, #a78bfa, #7c3aed); }

.card-title {
  font-size: 30rpx;
  font-weight: 600;
  color: #333;
}

.card-body {
  display: flex;
  flex-direction: column;
  align-items: center;
  margin-bottom: 28rpx;
}

.qrcode-body {
  padding: 20rpx 0;
}

.qrcode-image {
  width: 280rpx;
  height: 280rpx;
  border-radius: 12rpx;
  border: 1rpx solid #eee;
}

.qrcode-tip {
  margin-top: 16rpx;
  font-size: 24rpx;
  color: #999;
}

.text-body {
  padding: 24rpx 0;
  background: #f8f9fc;
  border-radius: 12rpx;
  margin: 0 10rpx;
}

.display-value {
  font-size: 36rpx;
  color: #333;
  font-weight: 500;
  letter-spacing: 2rpx;
}

.card-footer {
  display: flex;
  justify-content: center;
}

.action-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16rpx 48rpx;
  border-radius: 40rpx;
  gap: 10rpx;
}

.action-text {
  font-size: 26rpx;
  color: #fff;
  font-weight: 500;
}

.copy-btn { background: linear-gradient(135deg, #1e88e5, #1565c0); }
.wechat-btn { background: linear-gradient(135deg, #07C160, #05a34e); }
.call-btn { background: linear-gradient(135deg, #FF6B35, #e55a2b); }
.link-btn { background: linear-gradient(135deg, #60a5fa, #2563eb); }

/* loading / empty */
.loading-container,
.empty-container {
  padding: 200rpx 0;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.loading-text {
  margin-top: 20rpx;
  font-size: 28rpx;
  color: #999;
}

.empty-text {
  margin-top: 24rpx;
  font-size: 30rpx;
  color: #999;
}

.empty-sub {
  margin-top: 12rpx;
  font-size: 24rpx;
  color: #ccc;
}
</style>
