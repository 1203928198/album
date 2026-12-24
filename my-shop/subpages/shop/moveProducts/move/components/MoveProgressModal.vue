<template>
  <view v-if="visible" class="modal-mask">
    <view class="progress-modal">

      <text class="modal-title">
        {{ moveStatus === 'success' ? '🎉 搬家完成！' : moveStatus === 'error' ? '❌ 搬家失败' : moveStatus === 'connectionError' ? '连接失败' : moveStatus === 'connecting' ? '正在连接搬家服务...' : moveStatus === 'submitting' ? '正在提交搬家请求...' : moveStatus === 'waiting' ? '排队中' : '🚚 正在搬家...' }}
      </text>
      <view v-if="moveStatus === 'success'" class="move-result-summary">
        <text class="move-result-summary-text">已完成 {{ moveSuccessCount }} 件商品</text>
        <text class="move-result-summary-desc">仅展示本次搬家成功的数据</text>

      </view>

      <scroll-view v-if="moveStatus === 'success'" class="move-result-list" scroll-y>
        <view v-if="movedProducts.length === 0" class="move-result-empty">
          暂无可展示的完成商品
        </view>
        <view v-for="(product, idx) in movedProducts" :key="product.id || product.productId || idx" class="move-result-item">
          <image v-if="product.imgs && product.imgs.length > 0" :src="product.imgs[0]" class="move-result-item-img" mode="aspectFill" />
          <view v-else class="move-result-item-img move-result-item-img-empty"></view>
          <view class="move-result-item-main">
            <text class="move-result-item-title">{{ product.title || ' 未命名商品' }}</text>
            <view class="move-result-item-meta">
              <text v-if="getProductTimeText(product)" class="move-result-item-meta-text">
                {{ getProductTimeText(product) }}
              </text>
              <text v-if="getProductPriceText(product)" class="move-result-item-meta-text">
                {{ formatProductPrice(getProductPriceText(product)) }}
              </text>
              <text v-if="getProductAttributeItems(product).length" class="move-result-item-meta-text">
                {{ getProductAttributeItems(product).length }}项属性
              </text>
            </view>
          </view>
        </view>
      </scroll-view>


      <view v-else-if="moveStatus === 'progress' || moveStatus === 'connecting' || moveStatus === 'submitting' || moveStatus === 'waiting'" class="move-status-box">
        <view class="spinner"></view>
        <text class="progress-message">{{ progressMessage || '正在搬家...' }}</text>
        <text v-if="moveStatus === 'waiting' && queuePosition > 0" class="progress-message">排队位置：第 {{ queuePosition }} 位</text>

        <text v-if="moveStatus === 'connecting'" class="progress-message">任务尚未提交，可以关闭后重试</text>
        <view v-if="moveStatus === 'progress' && progressTotal > 0" class="progress-detail">
          <view class="progress-bar-bg">
            <view class="progress-bar-fill" :style="{ width: progressPercent + '%' }"></view>
          </view>
          <view class="progress-numbers">
            <text class="progress-current">已搬 {{ progressCurrent }}</text>
            <text class="progress-sep">/</text>
            <text class="progress-total">一共 {{ progressTotal }}</text>
            <text class="progress-percent">{{ progressPercent }}%</text>
          </view>
        </view>
      </view>


      <view v-else-if="moveStatus === 'error' || moveStatus === 'connectionError'" class="move-status-box move-status-box-error">
        <text class="progress-message">{{ progressMessage || '搬家失败，请重试' }}</text>
      </view>

      <view v-if="moveStatus === 'success' && !allSelected" class="success-actions-box">
        <button class="album-btn" @tap="$emit('go-album')">
          查看我的相册
        </button>
        <button class="continue-btn" @tap="$emit('continue')">
          继续搬家
        </button>
      </view>
      <button v-if="moveStatus === 'success' && allSelected" class="done-btn" @tap="$emit('done')">
        完成
      </button>

      <button v-if="moveStatus === 'connecting' || moveStatus === 'connectionError'" class="retry-btn-modal" @tap="$emit('retry')">
        关闭
      </button>
      <button v-if="moveStatus === 'error'" class="retry-btn-modal" @tap="$emit('retry')">
        关闭重试
      </button>
    </view>
  </view>
</template>

<script>
export default {
  name: 'MoveProgressModal',
  props: {
    visible: Boolean,
    moveStatus: {
      type: String,
      default: ''
    },
    progressMessage: {
      type: String,
      default: ''
    },
    queuePosition: {
      type: Number,
      default: null
    },
    progressCurrent: {
      type: Number,
      default: 0
    },
    progressTotal: {
      type: Number,
      default: 0
    },
    moveSuccessCount: {
      type: Number,
      default: 0
    },
    movedProducts: {
      type: Array,
      default: () => []
    },
    allSelected: {
      type: Boolean,
      default: false
    },
    getProductTimeText: {
      type: Function,
      default: () => ''
    },
    getProductPriceText: {
      type: Function,
      default: () => ''
    },
    formatProductPrice: {
      type: Function,
      default: value => value
    },
    getProductAttributeItems: {
      type: Function,
      default: () => []
    }
  },
  computed: {
    progressPercent() {
      if (!this.progressTotal || this.progressTotal <= 0) return 0
      return Math.round((this.progressCurrent / this.progressTotal) * 100)
    }
  }
}
</script>

<style scoped>
.modal-mask {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.6);
  display: flex;
  align-items: flex-end;
  z-index: 100;
}

.progress-modal {
  width: 100%;
  background: #fff;
  border-radius: 40rpx 40rpx 0 0;
  padding: 40rpx 32rpx;
  padding-bottom: calc(40rpx + env(safe-area-inset-bottom));
  max-height: 85vh;
  display: flex;
  flex-direction: column;
  gap: 24rpx;
}

.modal-title {
  font-size: 36rpx;
  font-weight: 700;
  color: #333;
  text-align: center;
}

.move-result-summary {
  padding: 20rpx;
  border-radius: 20rpx;
  background: linear-gradient(135deg, #eef4ff 0%, #f7fbff 100%);
  border: 1rpx solid #dce8ff;
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}

.move-result-summary-text {
  font-size: 28rpx;
  color: #1f2937;
  font-weight: 700;
}

.move-result-summary-desc {
  font-size: 22rpx;
  color: #64748b;
}

.move-result-list {
  max-height: 52vh;
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}

.move-result-item {
  display: flex;
  align-items: center;
  gap: 16rpx;
  background: #f8fafc;
  border: 1rpx solid #e8eef7;
  border-radius: 18rpx;
  padding: 14rpx;
}

.move-result-item-img {
  width: 96rpx;
  height: 96rpx;
  border-radius: 12rpx;
  flex-shrink: 0;
  background: #e2e8f0;
}

.move-result-item-img-empty {
  display: block;
}

.move-result-item-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}

.move-result-item-title {
  font-size: 26rpx;
  color: #1f2937;
  font-weight: 600;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.move-result-item-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx 16rpx;
}

.move-result-item-meta-text {
  font-size: 22rpx;
  color: #64748b;
}

.move-result-empty {
  padding: 32rpx 0;
  text-align: center;
  font-size: 24rpx;
  color: #94a3b8;
}

.move-status-box {
  min-height: 180rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 18rpx;
  padding: 24rpx 0 12rpx;
}

.move-status-box-error {
  min-height: 120rpx;
}

.progress-message {
  font-size: 26rpx;
  color: #666;
  text-align: center;
}

.done-btn {
  background: linear-gradient(135deg, #4F7EFF, #6C5CE7);
  color: #fff;
  border-radius: 48rpx;
  font-size: 30rpx;
  font-weight: 700;
  height: 90rpx;
  border: none;
}

.done-btn::after {
  border: none;
}

.success-actions-box {
  display: flex;
  gap: 20rpx;
}

.album-btn {
  flex: 1;
  height: 90rpx;
  line-height: 90rpx;
  background: #fff;
  color: #4F7EFF;
  border: 2rpx solid #4F7EFF;
  border-radius: 48rpx;
  font-size: 28rpx;
  font-weight: 700;
}

.album-btn::after {
  border: none;
}

.continue-btn {
  flex: 1;
  height: 90rpx;
  line-height: 90rpx;
  background: linear-gradient(135deg, #4F7EFF, #6C5CE7);
  color: #fff;
  border-radius: 48rpx;
  font-size: 28rpx;
  font-weight: 700;
  border: none;
}

.continue-btn::after {
  border: none;
}

.retry-btn-modal {
  background: #ff4757;
  color: #fff;
  border-radius: 48rpx;
  font-size: 30rpx;
  height: 90rpx;
  border: none;
}

.retry-btn-modal::after {
  border: none;
}

.spinner {
  width: 80rpx;
  height: 80rpx;
  border: 6rpx solid #e0e4ff;
  border-top-color: #4F7EFF;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.progress-detail {
  width: 100%;
  margin-top: 12rpx;
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}

.progress-bar-bg {
  width: 100%;
  height: 16rpx;
  background: #eef0fa;
  border-radius: 8rpx;
  overflow: hidden;
}

.progress-bar-fill {
  height: 100%;
  background: linear-gradient(90deg, #4F7EFF, #6C5CE7);
  border-radius: 8rpx;
  transition: width 0.3s ease;
}

.progress-numbers {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
}

.progress-current {
  font-size: 26rpx;
  font-weight: 700;
  color: #4F7EFF;
}

.progress-sep {
  font-size: 26rpx;
  color: #94a3b8;
}

.progress-total {
  font-size: 26rpx;
  color: #64748b;
}

.progress-percent {
  font-size: 24rpx;
  color: #6C5CE7;
  font-weight: 700;
  margin-left: 6rpx;
}
</style>
