<template>
  <view class="empty-state" :class="customClass" :style="customStyle">
    <!-- 图标 -->
    <view class="empty-icon" v-if="iconType || iconImage">
      <!-- 使用预设图标 -->
      <u-icon v-if="iconType" :name="iconType" :size="iconSize" :color="iconColor"></u-icon>
      <!-- 使用自定义图片 -->
      <image v-else-if="iconImage" class="empty-image" :src="iconImage" mode="aspectFit"></image>
    </view>

    <!-- 主要文本 -->
    <view class="empty-text" v-if="text">
      <text>{{ text }}</text>
    </view>

    <!-- 描述文本 -->
    <view class="empty-description" v-if="description">
      <text>{{ description }}</text>
    </view>

    <!-- 操作按钮 -->
    <view class="empty-action" v-if="showButton">
      <button
        class="empty-btn"
        :class="'btn-' + buttonType"
        @click="handleAction"
      >
        {{ buttonText }}
      </button>
    </view>

    <!-- 插槽，允许自定义内容 -->
    <slot></slot>
  </view>
</template>

<script>
/**
 * EmptyState 空状态展示组件
 *
 * 用于列表为空、搜索无结果等场景的友好提示
 *
 * @author Claude Code
 * @date 2025-12-12
 * ✅ P2-ORDER-7修复: 创建空状态展示组件
 *
 * @usage
 * <!-- 基础用法 -->
 * <EmptyState
 *   text="暂无订单"
 *   description="您还没有任何订单记录"
 * />
 *
 * <!-- 带操作按钮 -->
 * <EmptyState
 *   icon-type="shopping-cart"
 *   text="购物车是空的"
 *   description="快去挑选心仪的商品吧"
 *   show-button
 *   button-text="去逛逛"
 *   @action="goShopping"
 * />
 *
 * <!-- 使用自定义图片 -->
 * <EmptyState
 *   icon-image="/static/empty-order.png"
 *   text="暂无订单"
 * />
 */

export default {
  name: 'EmptyState',

  props: {
    // 图标类型 (uview-ui图标名称)
    iconType: {
      type: String,
      default: 'empty-list'
    },

    // 自定义图片路径 (优先级低于iconType)
    iconImage: {
      type: String,
      default: ''
    },

    // 图标大小
    iconSize: {
      type: [String, Number],
      default: '120'
    },

    // 图标颜色
    iconColor: {
      type: String,
      default: '#c0c4cc'
    },

    // 主要文本
    text: {
      type: String,
      default: '暂无数据'
    },

    // 描述文本
    description: {
      type: String,
      default: ''
    },

    // 是否显示按钮
    showButton: {
      type: Boolean,
      default: false
    },

    // 按钮文本
    buttonText: {
      type: String,
      default: '去看看'
    },

    // 按钮类型
    buttonType: {
      type: String,
      default: 'primary' // primary, default, success, warning, danger
    },

    // 自定义样式类
    customClass: {
      type: String,
      default: ''
    },

    // 自定义内联样式
    customStyle: {
      type: [String, Object],
      default: ''
    }
  },

  methods: {
    /**
     * 按钮点击事件
     */
    handleAction() {
      this.$emit('action');
    }
  }
};
</script>

<style scoped lang="scss">
.empty-state {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 80rpx 40rpx;
  box-sizing: border-box;
}

.empty-icon {
  margin-bottom: 30rpx;

  .empty-image {
    width: 240rpx;
    height: 240rpx;
  }
}

.empty-text {
  font-size: 32rpx;
  color: #333;
  font-weight: 500;
  margin-bottom: 20rpx;
  text-align: center;
}

.empty-description {
  font-size: 26rpx;
  color: #999;
  line-height: 1.6;
  margin-bottom: 40rpx;
  text-align: center;
  max-width: 500rpx;
}

.empty-action {
  margin-top: 20rpx;

  .empty-btn {
    min-width: 200rpx;
    height: 70rpx;
    line-height: 70rpx;
    padding: 0 40rpx;
    font-size: 28rpx;
    border-radius: 35rpx;
    border: none;

    &.btn-primary {
      background-color: #1989fa;
      color: #fff;
    }

    &.btn-default {
      background-color: #f5f5f5;
      color: #666;
      border: 1rpx solid #ddd;
    }

    &.btn-success {
      background-color: #19be6b;
      color: #fff;
    }

    &.btn-warning {
      background-color: #ff9900;
      color: #fff;
    }

    &.btn-danger {
      background-color: #ff5000;
      color: #fff;
    }
  }

  .empty-btn::after {
    border: none;
  }
}
</style>
