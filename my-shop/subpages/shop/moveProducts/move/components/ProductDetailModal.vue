<template>
  <view v-if="visible" class="modal-mask product-detail-mask" @tap="emitClose" @touchmove.stop.prevent>
    <view :class="['product-detail-modal', detailPreviewUrl ? 'product-detail-modal-web' : 'product-detail-modal-native']" @tap.stop>
      <view :class="['product-detail-header', detailPreviewUrl ? 'product-detail-header-web' : 'product-detail-header-native']">
        <text v-if="detailPreviewUrl" class="product-detail-title">商品详情</text>
        <view class="product-detail-close-btn" @tap="emitClose">
          <text class="product-detail-close">×</text>
        </view>
      </view>
      <view :class="['product-detail-content', detailPreviewUrl ? 'product-detail-content-web' : 'product-detail-content-native']">
        <!-- #ifdef H5 -->
        <view v-if="detailPreviewUrl" class="product-detail-webview-block">
          <view v-if="detailPreviewLoading" class="product-detail-frame-state">
            <text class="product-detail-frame-text">正在加载商品详情...</text>
          </view>
          <view v-else-if="detailPreviewError" class="product-detail-frame-state product-detail-frame-state-error">
            <text class="product-detail-frame-text">{{ detailPreviewError }}</text>
          </view>
          <iframe v-show="!detailPreviewLoading && !detailPreviewError" ref="detailIframe" class="product-detail-iframe" loading="eager"
                  :src="detailPreviewUrl" scrolling="no" :style="detailIframeStyle"
                  @load="$emit('frame-load')" @error="$emit('frame-error')"></iframe>
        </view>
        <scroll-view v-else-if="detailPreviewProduct" scroll-y class="product-detail-native-scroll">
          <view class="product-detail-native-post">
            <view class="product-detail-native-shop">
              <image class="product-detail-native-avatar" :src="shopDisplayAvatar" mode="aspectFill" />
              <view class="product-detail-native-shop-main">
                <text class="product-detail-native-shop-name">{{ shopDisplayName }}</text>
                <text v-if="detailPreviewTimeText" class="product-detail-native-shop-time">{{ detailPreviewTimeText }}</text>
              </view>
            </view>
            <view class="product-detail-native-body">
              <text v-if="detailPreviewTitle" class="product-detail-native-copy product-detail-native-copy-title">
                {{ detailPreviewTitle }}
              </text>
              <text v-if="detailPreviewDescription && detailPreviewDescription !== detailPreviewTitle" class="product-detail-native-copy">
                {{ detailPreviewDescription }}
              </text>
            </view>
            <view v-if="detailPreviewResolvedImages.length" class="product-detail-native-gallery">
              <view v-for="(image, index) in detailPreviewResolvedImages"
                    :key="`${detailPreviewProduct && detailPreviewProduct.id || 'detail'}-img-${index}`"
                    class="product-detail-native-gallery-item"
                    @tap.stop="$emit('preview-image', index)">
                <image class="product-detail-native-gallery-image" :src="image" mode="aspectFill" />
              </view>
            </view>
            <view v-else class="product-detail-native-image-empty">
              <text class="product-detail-native-image-empty-text">
                {{ detailPreviewRemoteLoading ? '正在解析商品图片...' : (detailPreviewRemoteError || '暂无商品图片') }}
              </text>
            </view>
          </view>
        </scroll-view>
        <!-- #endif -->
        <!-- #ifndef H5 -->
        <scroll-view v-if="detailPreviewProduct" scroll-y class="product-detail-native-scroll">
          <view class="product-detail-native-post">
            <view class="product-detail-native-shop">
              <image class="product-detail-native-avatar" :src="shopDisplayAvatar" mode="aspectFill" />
              <view class="product-detail-native-shop-main">
                <text class="product-detail-native-shop-name">{{ shopDisplayName }}</text>
                <text v-if="detailPreviewTimeText" class="product-detail-native-shop-time">{{ detailPreviewTimeText }}</text>
              </view>
            </view>
            <view class="product-detail-native-body">
              <text v-if="detailPreviewTitle" class="product-detail-native-copy product-detail-native-copy-title">
                {{ detailPreviewTitle }}
              </text>
              <text v-if="detailPreviewDescription && detailPreviewDescription !== detailPreviewTitle" class="product-detail-native-copy">
                {{ detailPreviewDescription }}
              </text>
            </view>
            <view v-if="detailPreviewResolvedImages.length" class="product-detail-native-gallery">
              <view v-for="(image, index) in detailPreviewResolvedImages"
                    :key="`${detailPreviewProduct && detailPreviewProduct.id || 'detail'}-img-${index}`"
                    class="product-detail-native-gallery-item"
                    @tap.stop="$emit('preview-image', index)">
                <image class="product-detail-native-gallery-image" :src="image" mode="aspectFill" />
              </view>
            </view>
            <view v-else class="product-detail-native-image-empty">
              <text class="product-detail-native-image-empty-text">
                {{ detailPreviewRemoteLoading ? '正在解析商品图片...' : (detailPreviewRemoteError || '暂无商品图片') }}
              </text>
            </view>
          </view>
        </scroll-view>
        <!-- #endif -->
      </view>
    </view>
  </view>
</template>

<script>
export default {
  name: 'ProductDetailModal',
  props: {
    visible: Boolean,
    detailPreviewUrl: {
      type: String,
      default: ''
    },
    detailPreviewLoading: Boolean,
    detailPreviewError: {
      type: String,
      default: ''
    },
    detailIframeStyle: {
      type: Object,
      default: () => ({})
    },
    detailPreviewProduct: {
      type: Object,
      default: null
    },
    shopDisplayAvatar: {
      type: String,
      default: ''
    },
    shopDisplayName: {
      type: String,
      default: ''
    },
    detailPreviewTimeText: {
      type: String,
      default: ''
    },
    detailPreviewTitle: {
      type: String,
      default: ''
    },
    detailPreviewDescription: {
      type: String,
      default: ''
    },
    detailPreviewResolvedImages: {
      type: Array,
      default: () => []
    },
    detailPreviewRemoteLoading: Boolean,
    detailPreviewRemoteError: {
      type: String,
      default: ''
    }
  },
  methods: {
    emitClose() {
      this.$emit('close')
    }
  }
}
</script>

<style scoped>
.modal-mask {
  position: fixed;
  inset: 0;
  display: flex;
}

.product-detail-mask {
  z-index: 130;
  background: rgba(0, 0, 0, 0.68);
  align-items: center;
  justify-content: center;
  padding: 32rpx;
  box-sizing: border-box;
}

.product-detail-modal {
  position: relative;
  background: #ffffff;
  border-radius: 28rpx;
  display: flex;
  flex-direction: column;
  width: 100%;
  max-width: 690rpx;
  overflow: hidden;
  box-shadow: 0 18rpx 48rpx rgba(15, 23, 42, 0.22);
}

.product-detail-modal-web {
  height: 78vh;
  max-height: 78vh;
}

.product-detail-modal-native {
  height: 82vh;
  max-height: 82vh;
}

.product-detail-header {
  display: flex;
  align-items: center;
  flex-shrink: 0;
}

.product-detail-header-web {
  justify-content: space-between;
  padding: 20rpx 20rpx 18rpx;
}

.product-detail-header-native {
  justify-content: flex-end;
  padding: 18rpx 18rpx 0;
}

.product-detail-title {
  font-size: 30rpx;
  line-height: 1.2;
  color: #1f2937;
  font-weight: 800;
}

.product-detail-close-btn {
  width: 52rpx;
  height: 52rpx;
  border-radius: 50%;
  background: rgba(17, 24, 39, 0.06);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.product-detail-close {
  font-size: 34rpx;
  color: #8b98ab;
  line-height: 1;
}

.product-detail-content {
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
  flex: 1;
  padding-top: 0;
}

.product-detail-content-web {
  height: 100%;
}

.product-detail-content-native {
  height: 100%;
}

.product-detail-native-scroll {
  flex: 1;
  min-height: 0;
  height: 100%;
  max-height: none;
}

.product-detail-native-post {
  padding: 0 24rpx 28rpx;
  box-sizing: border-box;
  min-height: 100%;
}

.product-detail-native-shop {
  display: flex;
  align-items: flex-start;
  gap: 18rpx;
}

.product-detail-native-avatar {
  width: 76rpx;
  height: 76rpx;
  border-radius: 50%;
  background: #eef2f7;
  flex-shrink: 0;
}

.product-detail-native-shop-main {
  flex: 1;
  min-width: 0;
  padding-top: 2rpx;
}

.product-detail-native-shop-name {
  display: block;
  font-size: 30rpx;
  line-height: 1.3;
  color: #356fb4;
  font-weight: 700;
}

.product-detail-native-shop-time {
  display: block;
  margin-top: 8rpx;
  font-size: 22rpx;
  line-height: 1.2;
  color: #a0a7b4;
}

.product-detail-native-body {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
  margin-top: 22rpx;
}

.product-detail-native-copy {
  display: block;
  font-size: 30rpx;
  line-height: 1.7;
  color: #1f2329;
  white-space: pre-wrap;
  word-break: break-word;
}

.product-detail-native-copy-title {
  font-weight: 500;
}

.product-detail-native-gallery {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8rpx;
  margin-top: 20rpx;
  align-content: flex-start;
}

.product-detail-native-gallery-item {
  position: relative;
  width: 100%;
  height: 0;
  padding-bottom: 100%;
  border-radius: 12rpx;
  overflow: hidden;
  background: #f3f4f6;
}

.product-detail-native-gallery-image {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  display: block;
}

.product-detail-native-image-empty {
  min-height: 220rpx;
  margin-top: 20rpx;
  border-radius: 12rpx;
  background: #f7f8fa;
  display: flex;
  align-items: center;
  justify-content: center;
}

.product-detail-native-image-empty-text {
  font-size: 24rpx;
  color: #94a3b8;
}

.product-detail-webview-block {
  position: relative;
  width: 100%;
  min-height: 0;
  flex: 1;
  height: 100%;
  flex-shrink: 0;
  border-radius: 18rpx;
  overflow: hidden;
  background: #f3f5f8;
  border: 1rpx solid #e5e7eb;
}

.product-detail-frame-state {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32rpx;
  background: #f8fafc;
  z-index: 1;
}

.product-detail-frame-state-error {
  background: #fff5f5;
}

.product-detail-frame-text {
  font-size: 24rpx;
  line-height: 1.6;
  color: #556070;
  text-align: center;
}

.product-detail-iframe {
  width: 100%;
  display: block;
  border: 0;
  background: #fff;
}
</style>
