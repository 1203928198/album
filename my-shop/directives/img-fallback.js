/**
 * 图片加载失败默认图指令
 *
 * 用于处理 image 标签加载失败时自动切换到默认图片
 *
 * @author Claude Code
 * @date 2025-12-12
 * ✅ P2-GLOBAL-4修复: 创建图片加载失败默认图指令
 *
 * @usage
 * <image src="xxx.jpg" v-img-fallback></image>
 * <image src="xxx.jpg" v-img-fallback="/static/logo.jpg"></image>
 * <image src="xxx.jpg" v-img-fallback="{ src: '/static/logo.jpg', maxRetry: 2 }"></image>
 */

/**
 * 默认配置
 */
const DEFAULT_FALLBACK = ''; // 默认占位图(空字符串将触发灰色背景)
const DEFAULT_MAX_RETRY = 1; // 默认最大重试次数

/**
 * 图片加载失败指令配置
 */
const imgFallback = {
  // Vue 2 指令钩子
  bind(el, binding, vnode) {
    setupFallback(el, binding, vnode);
  },

  // Vue 3 指令钩子
  mounted(el, binding, vnode) {
    setupFallback(el, binding, vnode);
  },

  // Vue 2/3 更新钩子
  update(el, binding, vnode) {
    // 如果绑定值发生变化,重新设置
    if (binding.value !== binding.oldValue) {
      cleanup(el);
      setupFallback(el, binding, vnode);
    }
  },

  // Vue 2 解绑钩子
  unbind(el) {
    cleanup(el);
  },

  // Vue 3 解绑钩子
  unmounted(el) {
    cleanup(el);
  }
};

/**
 * 设置图片加载失败处理逻辑
 *
 * @param {Element} el - image 元素
 * @param {Object} binding - 指令绑定对象
 * @param {Object} vnode - Vue 虚拟节点
 */
function setupFallback(el, binding, vnode) {
  // 解析指令参数
  let fallbackSrc = DEFAULT_FALLBACK;
  let maxRetry = DEFAULT_MAX_RETRY;

  if (typeof binding.value === 'string') {
    // 简单用法: v-img-fallback="/static/logo.jpg"
    fallbackSrc = binding.value;
  } else if (typeof binding.value === 'object' && binding.value !== null) {
    // 配置用法: v-img-fallback="{ src: '/static/logo.jpg', maxRetry: 2 }"
    fallbackSrc = binding.value.src || DEFAULT_FALLBACK;
    maxRetry = binding.value.maxRetry !== undefined ? binding.value.maxRetry : DEFAULT_MAX_RETRY;
  }

  // 存储配置到元素上
  el._imgFallback = {
    originalSrc: el.getAttribute('src') || '',
    fallbackSrc: fallbackSrc,
    maxRetry: maxRetry,
    retryCount: 0,
    hasError: false
  };

  // 创建错误处理函数
  el._imgFallbackErrorHandler = function(event) {
    const config = el._imgFallback;

    if (!config || config.hasError) {
      return; // 已经处理过错误,避免重复处理
    }

    console.warn('[v-img-fallback] 图片加载失败:', el.getAttribute('src'));

    // 如果还有重试次数,并且原图片还未尝试完
    if (config.retryCount < config.maxRetry) {
      config.retryCount++;
      console.log(`[v-img-fallback] 重试加载图片 (第${config.retryCount}次):`, config.originalSrc);

      // 重新设置原图片(触发重新加载)
      el.setAttribute('src', config.originalSrc + '?retry=' + config.retryCount);
      return;
    }

    // 重试次数用尽,切换到 fallback 图片
    config.hasError = true;

    if (config.fallbackSrc) {
      console.log('[v-img-fallback] 切换到默认图片:', config.fallbackSrc);
      el.setAttribute('src', config.fallbackSrc);
    } else {
      // 没有 fallback 图片,清空 src 并添加占位样式
      console.log('[v-img-fallback] 使用默认占位背景');
      el.setAttribute('src', '');
      el.classList.add('img-fallback-placeholder');
    }
  };

  // 创建成功处理函数(重置错误状态)
  el._imgFallbackLoadHandler = function(event) {
    const config = el._imgFallback;
    if (config) {
      config.hasError = false;
      config.retryCount = 0;
      console.log('[v-img-fallback] 图片加载成功:', el.getAttribute('src'));
    }
  };

  // 绑定事件监听器
  el.addEventListener('error', el._imgFallbackErrorHandler, false);
  el.addEventListener('load', el._imgFallbackLoadHandler, false);

  // uni-app 中也可能触发 @error 和 @load 事件
  // 但通过 addEventListener 已经覆盖,无需额外处理
}

/**
 * 清理指令相关资源
 *
 * @param {Element} el - image 元素
 */
function cleanup(el) {
  if (!el._imgFallback) return;

  // 移除事件监听
  if (el._imgFallbackErrorHandler) {
    el.removeEventListener('error', el._imgFallbackErrorHandler);
    delete el._imgFallbackErrorHandler;
  }

  if (el._imgFallbackLoadHandler) {
    el.removeEventListener('load', el._imgFallbackLoadHandler);
    delete el._imgFallbackLoadHandler;
  }

  // 移除占位样式
  el.classList.remove('img-fallback-placeholder');

  // 清除存储的数据
  delete el._imgFallback;
}

/**
 * 手动触发图片重新加载(用于特殊场景)
 *
 * @param {Element} el - image 元素
 */
export function reloadImage(el) {
  if (!el._imgFallback) return;

  const config = el._imgFallback;
  config.retryCount = 0;
  config.hasError = false;

  // 重新加载原图片
  el.setAttribute('src', config.originalSrc);
  console.log('[v-img-fallback] 手动重新加载图片:', config.originalSrc);
}

/**
 * 重置图片状态(用于特殊场景)
 *
 * @param {Element} el - image 元素
 */
export function resetImageState(el) {
  if (!el._imgFallback) return;

  const config = el._imgFallback;
  config.retryCount = 0;
  config.hasError = false;
  el.classList.remove('img-fallback-placeholder');

  console.log('[v-img-fallback] 重置图片状态');
}

// 默认导出指令对象
export default imgFallback;
