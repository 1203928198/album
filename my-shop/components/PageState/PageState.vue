<template>
  <view class="page-state" :class="customClass" :style="customStyle">
    <!-- ==================== loading 态 ==================== -->
    <view v-if="status === 'loading'" class="ps-loading">
      <slot name="loading">
        <view class="ps-loading-spinner">
          <u-loading mode="circle" :size="loadingIconSize" :color="loadingColor"></u-loading>
        </view>
        <view class="ps-loading-text">
          <text>{{ showSlowHint ? loadingSlowText : loadingText }}</text>
        </view>
      </slot>
    </view>

    <!-- ==================== error 态 ==================== -->
    <view v-else-if="status === 'error'" class="ps-error">
      <slot name="error">
        <!-- 错误图标 -->
        <view class="ps-error-icon">
          <u-icon
            v-if="isNetworkError"
            name="wifi-off"
            :size="errorIconSize"
            :color="errorIconColor"
          ></u-icon>
          <u-icon
            v-else-if="isTimeoutError"
            name="clock"
            :size="errorIconSize"
            :color="errorIconColor"
          ></u-icon>
          <u-icon
            v-else
            :name="errorIcon"
            :size="errorIconSize"
            :color="errorIconColor"
          ></u-icon>
        </view>

        <!-- 错误文案 -->
        <view class="ps-error-text">
          <text>{{ displayErrorMessage }}</text>
        </view>

        <!-- 错误辅助描述 -->
        <view class="ps-error-description" v-if="displayErrorDescription">
          <text>{{ displayErrorDescription }}</text>
        </view>

        <!-- 重试进度（自动重试场景） -->
        <view class="ps-error-retry-info" v-if="showRetryProgress && retryCount > 0 && retryCount < maxRetries">
          <text>已重试 {{ retryCount }}/{{ maxRetries }} 次</text>
          <text v-if="nextRetryIn > 0" style="margin-left: 10rpx;">· {{ nextRetryIn }}秒后自动重试</text>
        </view>

        <!-- 操作按钮 -->
        <view class="ps-error-action" v-if="showErrorAction && errorActionText">
          <u-button
            :type="errorButtonType"
            :custom-style="actionButtonStyle"
            :hover-class="'ps-btn-hover'"
            @click="handleRetry"
          >{{ errorActionText }}</u-button>
        </view>

        <!-- 次要操作（返回上一页等） -->
        <view class="ps-error-secondary" v-if="showGoBack">
          <text class="ps-link" @click="handleGoBack">{{ goBackText }}</text>
        </view>
      </slot>
    </view>

    <!-- ==================== empty 态 ==================== -->
    <view v-else-if="status === 'empty'" class="ps-empty">
      <slot name="empty">
        <!-- 空数据图标 -->
        <view class="ps-empty-icon" v-if="emptyIcon">
          <u-icon :name="emptyIcon" :size="emptyIconSize" :color="emptyIconColor"></u-icon>
        </view>

        <!-- 空数据图片（自定义） -->
        <view class="ps-empty-image" v-else-if="emptyImage">
          <image :src="emptyImage" mode="aspectFit" class="ps-empty-img"></image>
        </view>

        <!-- 空数据文案 -->
        <view class="ps-empty-text" v-if="emptyText">
          <text>{{ emptyText }}</text>
        </view>

        <!-- 空数据描述 -->
        <view class="ps-empty-description" v-if="emptyDescription">
          <text>{{ emptyDescription }}</text>
        </view>

        <!-- 操作按钮 -->
        <view class="ps-empty-action" v-if="showEmptyAction && emptyActionText">
          <u-button
            :type="emptyButtonType"
            :custom-style="actionButtonStyle"
            :hover-class="'ps-btn-hover'"
            @click="handleAction"
          >{{ emptyActionText }}</u-button>
        </view>

        <!-- 额外内容插槽 -->
        <slot name="empty-extra"></slot>
      </slot>
    </view>

    <!-- ==================== success 态：不渲染任何内容 ==================== -->
    <slot v-else-if="status === 'success'" name="success"></slot>

    <!-- ==================== 全部插槽 ==================== -->
    <slot></slot>
  </view>
</template>

<script>
/**
 * PageState 全局页面状态展示组件
 *
 * 统一管理 loading / error / empty 三种异常态的展示，
 * 配合 pageState mixin 使用，实现自动重试、下拉刷新等能力。
 *
 * @author Reasonix Code
 * @date 2025-01-15
 *
 * @usage
 * <!-- 基础用法（配合 mixin） -->
 * <PageState
 *   :status="pageStatus"
 *   :error-info="errorInfo"
 *   :retry-count="_retryCount"
 *   :max-retries="pageStateConfig.maxRetries"
 *   @action="retry"
 * />
 *
 * <!-- 单独使用 empty 态 -->
 * <PageState
 *   status="empty"
 *   empty-icon="empty-coupon"
 *   empty-text="暂无订单"
 *   @action="goShopping"
 * />
 */

export default {
  name: 'PageState',

  props: {
    // ========== 核心状态 ==========
    /** 当前页面状态: 'idle' | 'loading' | 'success' | 'error' | 'empty' */
    status: {
      type: String,
      default: 'idle',
      validator: (v) => ['idle', 'loading', 'success', 'error', 'empty'].includes(v)
    },

    /** 错误信息对象 { message, code, timestamp } */
    errorInfo: {
      type: Object,
      default: () => ({})
    },

    // ========== 重试相关 ==========
    /** 当前重试次数 */
    retryCount: {
      type: Number,
      default: 0
    },
    /** 最大重试次数 */
    maxRetries: {
      type: Number,
      default: 3
    },
    /** 是否显示重试进度 */
    showRetryProgress: {
      type: Boolean,
      default: true
    },
    /** 距离下一次重试的秒数（由 mixin 传入） */
    nextRetryIn: {
      type: Number,
      default: 0
    },

    // ========== loading 态配置 ==========
    /** 加载中文案 */
    loadingText: {
      type: String,
      default: '正在加载...'
    },
    /** 加载较慢时切换的文案 */
    loadingSlowText: {
      type: String,
      default: '加载较慢，请耐心等待'
    },
    /** 多少毫秒后显示慢加载提示，0 表示不显示 */
    slowThreshold: {
      type: Number,
      default: 8000
    },
    /** 加载图标大小 (rpx) */
    loadingIconSize: {
      type: [String, Number],
      default: '60'
    },
    /** 加载图标颜色 */
    loadingColor: {
      type: String,
      default: '#999'
    },

    // ========== error 态配置 ==========
    /** 错误图标 (uview-icon name) */
    errorIcon: {
      type: String,
      default: 'error-circle'
    },
    /** 错误图标大小 (rpx) */
    errorIconSize: {
      type: [String, Number],
      default: '120'
    },
    /** 错误图标颜色 */
    errorIconColor: {
      type: String,
      default: '#c0c4cc'
    },
    /** 网络断开时的文案 */
    networkErrorText: {
      type: String,
      default: '网络连接失败，请检查网络设置'
    },
    /** 超时时的文案 */
    timeoutText: {
      type: String,
      default: '加载超时，请重试'
    },
    /** 默认错误文案 */
    defaultErrorText: {
      type: String,
      default: '加载失败，请重试'
    },
    /** 是否显示错误操作按钮 */
    showErrorAction: {
      type: Boolean,
      default: true
    },
    /** 错误操作按钮文案 */
    errorActionText: {
      type: String,
      default: '重试'
    },
    /** 错误按钮类型 (uview button type) */
    errorButtonType: {
      type: String,
      default: 'primary'
    },
    /** 是否显示"返回"链接 */
    showGoBack: {
      type: Boolean,
      default: false
    },
    /** "返回"链接文案 */
    goBackText: {
      type: String,
      default: '返回上一页'
    },

    // ========== empty 态配置 ==========
    /** 空状态图标 (uview-icon name) */
    emptyIcon: {
      type: String,
      default: 'empty-data'
    },
    /** 空状态自定义图片 */
    emptyImage: {
      type: String,
      default: ''
    },
    /** 空状态图标大小 (rpx) */
    emptyIconSize: {
      type: [String, Number],
      default: '120'
    },
    /** 空状态图标颜色 */
    emptyIconColor: {
      type: String,
      default: '#c0c4cc'
    },
    /** 空状态主文案 */
    emptyText: {
      type: String,
      default: '暂无数据'
    },
    /** 空状态描述 */
    emptyDescription: {
      type: String,
      default: ''
    },
    /** 是否显示空状态按钮 */
    showEmptyAction: {
      type: Boolean,
      default: true
    },
    /** 空状态按钮文案 */
    emptyActionText: {
      type: String,
      default: '刷新试试'
    },
    /** 空状态按钮类型 */
    emptyButtonType: {
      type: String,
      default: 'default'
    },

    // ========== 样式 ==========
    /** 自定义样式类 */
    customClass: {
      type: String,
      default: ''
    },
    /** 自定义内联样式 */
    customStyle: {
      type: [String, Object],
      default: ''
    }
  },

  data() {
    return {
      // 慢加载标记（超过 slowThreshold 后切换文案）
      _slowLoadTimer: null,
      _showSlowHint: false
    }
  },

  computed: {
    /** 是否为网络错误 */
    isNetworkError() {
      const code = this.errorInfo.code
      return code === 'NETWORK_OFFLINE' || code === 'ERR_NETWORK'
    },

    /** 是否为超时错误 */
    isTimeoutError() {
      const code = this.errorInfo.code
      return code === 'TIMEOUT' || code === 'ERR_TIMEOUT'
    },

    /** 实际展示的错误文案 */
    displayErrorMessage() {
      if (this.isNetworkError && this.networkErrorText) {
        return this.networkErrorText
      }
      if (this.isTimeoutError && this.timeoutText) {
        return this.timeoutText
      }
      return this.errorInfo.message || this.defaultErrorText
    },

    /** 错误辅助描述（如 HTTP 状态码） */
    displayErrorDescription() {
      if (this.isNetworkError) {
        return '请确认手机已连接网络后重试'
      }
      if (this.isTimeoutError) {
        return '请检查网络是否稳定后重试'
      }
      if (this.errorInfo.code && typeof this.errorInfo.code === 'number' && this.errorInfo.code >= 500) {
        return `服务器繁忙 (${this.errorInfo.code})，请稍后重试`
      }
      return ''
    },

    /** 按钮统一样式 */
    actionButtonStyle() {
      return {
        minWidth: '200rpx',
        height: '70rpx',
        lineHeight: '70rpx',
        padding: '0 40rpx',
        fontSize: '28rpx',
        borderRadius: '35rpx'
      }
    },

    /** 是否显示慢加载提示 */
    showSlowHint() {
      return this._showSlowHint && this.slowThreshold > 0
    }
  },

  watch: {
    status(val) {
      if (val === 'loading') {
        this.startSlowHintTimer()
      } else {
        this.clearSlowHintTimer()
      }
    }
  },

  created() {
    if (this.status === 'loading') {
      this.startSlowHintTimer()
    }
  },

  beforeDestroy() {
    this.clearSlowHintTimer()
  },

  methods: {
    /** 开始慢加载提示定时器 */
    startSlowHintTimer() {
      this.clearSlowHintTimer()
      this._showSlowHint = false
      if (this.slowThreshold > 0) {
        this._slowLoadTimer = setTimeout(() => {
          this._showSlowHint = true
        }, this.slowThreshold)
      }
    },

    /** 清除慢加载提示定时器 */
    clearSlowHintTimer() {
      if (this._slowLoadTimer) {
        clearTimeout(this._slowLoadTimer)
        this._slowLoadTimer = null
      }
    },

    /** 重试按钮点击 */
    handleRetry() {
      this.$emit('action')
    },

    /** 空状态操作按钮点击 */
    handleAction() {
      this.$emit('action')
    },

    /** 返回上一页 */
    handleGoBack() {
      if (this.$emit('go-back')) {
        // 如果父组件监听了 go-back 事件
      } else {
        // 默认行为：返回上一页
        uni.navigateBack({
          delta: 1,
          fail: () => {
            uni.switchTab({ url: '/pages/index/index' })
          }
        })
      }
    }
  }
};
</script>

<style scoped lang="scss">
.page-state {
  width: 100%;
  min-height: 400rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 80rpx 40rpx;
  box-sizing: border-box;
}

// ==================== loading 态 ====================
.ps-loading {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}

.ps-loading-spinner {
  margin-bottom: 30rpx;
}

.ps-loading-text {
  font-size: 28rpx;
  color: #999;
  text-align: center;
}

// ==================== error 态 ====================
.ps-error {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}

.ps-error-icon {
  margin-bottom: 30rpx;
}

.ps-error-text {
  font-size: 32rpx;
  color: #333;
  font-weight: 500;
  margin-bottom: 16rpx;
  text-align: center;
}

.ps-error-description {
  font-size: 26rpx;
  color: #999;
  line-height: 1.6;
  margin-bottom: 24rpx;
  text-align: center;
  max-width: 500rpx;
}

.ps-error-retry-info {
  font-size: 24rpx;
  color: #bbb;
  margin-bottom: 30rpx;
  text-align: center;
}

.ps-error-action {
  margin-top: 10rpx;
}

.ps-error-secondary {
  margin-top: 24rpx;

  .ps-link {
    font-size: 26rpx;
    color: #1989fa;
    text-decoration: none;
  }
}

// ==================== empty 态 ====================
.ps-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}

.ps-empty-icon {
  margin-bottom: 30rpx;
}

.ps-empty-image {
  margin-bottom: 30rpx;

  .ps-empty-img {
    width: 240rpx;
    height: 240rpx;
  }
}

.ps-empty-text {
  font-size: 32rpx;
  color: #333;
  font-weight: 500;
  margin-bottom: 20rpx;
  text-align: center;
}

.ps-empty-description {
  font-size: 26rpx;
  color: #999;
  line-height: 1.6;
  margin-bottom: 40rpx;
  text-align: center;
  max-width: 500rpx;
}

.ps-empty-action {
  margin-top: 20rpx;
}

// ==================== 按钮 hover 态 ====================
.ps-btn-hover {
  opacity: 0.8;
  transform: scale(0.96);
}
</style>
