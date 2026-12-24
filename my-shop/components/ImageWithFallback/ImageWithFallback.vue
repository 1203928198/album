<template>
  <image
    class="image-with-fallback"
    :src="currentSrc"
    :mode="mode"
    :lazy-load="lazyLoad"
    :show-menu-by-longpress="showMenuByLongpress"
    :class="customClass"
    :style="customStyle"
    @error="handleError"
    @load="handleLoad"
    @click="handleClick"
  ></image>
</template>

<script>
/**
 * ImageWithFallback 图片组件(带默认图支持)
 *
 * 用于优雅处理图片加载失败的场景,自动显示默认占位图
 *
 * @author Claude Code
 * @date 2025-12-12
 * ✅ P2-GLOBAL-4修复: 创建图片加载失败默认图组件
 *
 * @usage
 * <ImageWithFallback
 *   src="/path/to/image.jpg"
 *   fallback="/static/logo.jpg"
 *   mode="aspectFill"
 * />
 *
 * @props
 * - src: 图片地址
 * - fallback: 加载失败时显示的默认图片地址(可选,默认使用灰色占位背景)
 * - mode: 图片裁剪、缩放的模式(同 uni-app image 组件)
 * - lazyLoad: 是否懒加载
 * - showMenuByLongpress: 是否长按显示识别小程序码菜单
 * - customClass: 自定义样式类
 * - customStyle: 自定义内联样式
 *
 * @events
 * - load: 图片加载成功时触发
 * - error: 图片加载失败时触发
 * - click: 点击图片时触发
 */

export default {
  name: 'ImageWithFallback',

  props: {
    // 图片地址
    src: {
      type: String,
      default: ''
    },

    // 加载失败时的默认图片
    fallback: {
      type: String,
      default: '' // 为空时使用灰色占位背景
    },

    // 图片裁剪、缩放模式
    mode: {
      type: String,
      default: 'aspectFill'
    },

    // 是否懒加载
    lazyLoad: {
      type: Boolean,
      default: false
    },

    // 是否长按显示识别小程序码菜单
    showMenuByLongpress: {
      type: Boolean,
      default: false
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

  data() {
    return {
      currentSrc: '', // 当前显示的图片地址
      loadError: false, // 是否加载失败
      loadSuccess: false // 是否加载成功
    };
  },

  watch: {
    // 监听 src 变化,重新加载图片
    src: {
      immediate: true,
      handler(newVal) {
        this.loadError = false;
        this.loadSuccess = false;
        this.currentSrc = newVal || this.fallback || '';
      }
    }
  },

  methods: {
    /**
     * 图片加载失败处理
     */
    handleError(e) {
      console.warn('[ImageWithFallback] 图片加载失败:', this.currentSrc);

      // 如果当前显示的不是 fallback 图片,且 fallback 存在,则切换到 fallback
      if (!this.loadError && this.fallback && this.currentSrc !== this.fallback) {
        this.loadError = true;
        this.currentSrc = this.fallback;
        console.log('[ImageWithFallback] 切换到默认图片:', this.fallback);
      } else {
        // 已经是 fallback 图片或没有 fallback,使用空字符串(触发灰色占位背景)
        this.loadError = true;
        this.currentSrc = '';
      }

      // 触发 error 事件
      this.$emit('error', e);
    },

    /**
     * 图片加载成功处理
     */
    handleLoad(e) {
      this.loadSuccess = true;
      this.loadError = false;
      console.log('[ImageWithFallback] 图片加载成功:', this.currentSrc);

      // 触发 load 事件
      this.$emit('load', e);
    },

    /**
     * 点击图片处理
     */
    handleClick(e) {
      this.$emit('click', e);
    }
  }
};
</script>

<style scoped lang="scss">
.image-with-fallback {
  display: block;
  width: 100%;
  height: 100%;
  background-color: #f5f5f5; // 默认灰色背景

  // 如果图片地址为空,显示占位背景
  &[src=""], &[src="undefined"], &[src="null"] {
    background: #f5f5f5 url('data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100"><rect fill="%23e0e0e0" width="100" height="100"/><text x="50" y="50" font-size="14" fill="%23999" text-anchor="middle" dominant-baseline="middle">暂无图片</text></svg>') center center no-repeat;
    background-size: cover;
  }
}
</style>
