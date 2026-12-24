/**
 * 防重复点击指令
 *
 * 用于防止用户快速多次点击按钮导致重复操作
 * 特别适用于支付、提交订单等关键操作
 *
 * @author Claude Code
 * @date 2025-12-12
 * ✅ P2-GLOBAL-2修复: 创建防重复点击指令
 *
 * @usage
 * <button v-throttle-click="handleSubmit">提交</button>
 * <button v-throttle-click="{ handler: handlePay, wait: 2000 }">去付款</button>
 */

/**
 * 防重复点击指令配置
 */
const throttleClick = {
  // Vue 2 指令钩子
  bind(el, binding, vnode) {
    if (typeof binding.value === 'function') {
      // 简单用法: v-throttle-click="handleClick"
      setupThrottle(el, binding.value, 1000, vnode);
    } else if (typeof binding.value === 'object') {
      // 配置用法: v-throttle-click="{ handler: handleClick, wait: 2000 }"
      const { handler, wait = 1000 } = binding.value;
      setupThrottle(el, handler, wait, vnode);
    } else {
      console.error('[throttle-click] 指令值必须是函数或配置对象');
    }
  },

  // Vue 3 指令钩子
  mounted(el, binding, vnode) {
    if (typeof binding.value === 'function') {
      setupThrottle(el, binding.value, 1000, vnode);
    } else if (typeof binding.value === 'object') {
      const { handler, wait = 1000 } = binding.value;
      setupThrottle(el, handler, wait, vnode);
    } else {
      console.error('[throttle-click] 指令值必须是函数或配置对象');
    }
  },

  // Vue 2/3 解绑钩子
  unbind(el) {
    cleanup(el);
  },
  unmounted(el) {
    cleanup(el);
  }
};

/**
 * 设置节流逻辑
 *
 * @param {Element} el - DOM元素
 * @param {Function} handler - 点击处理函数
 * @param {Number} wait - 节流等待时间(毫秒)
 * @param {Object} vnode - Vue虚拟节点
 */
function setupThrottle(el, handler, wait, vnode) {
  if (!handler || typeof handler !== 'function') {
    console.error('[throttle-click] handler必须是一个函数');
    return;
  }

  // 存储原始处理函数和配置
  el._throttle = {
    handler,
    wait,
    timer: null,
    isThrottling: false
  };

  // 创建节流后的点击处理函数
  el._throttledClick = function(event) {
    const throttle = el._throttle;

    // 如果正在节流中,阻止执行
    if (throttle.isThrottling) {
      console.log('[throttle-click] 操作过于频繁,请稍后再试');

      // 在uni-app中显示提示
      // #ifndef H5
      uni.showToast({
        title: '操作过于频繁',
        icon: 'none',
        duration: 1500
      });
      // #endif

      return;
    }

    // 标记为节流中
    throttle.isThrottling = true;

    // 添加禁用样式 (可选,视觉反馈)
    el.classList.add('throttle-disabled');

    try {
      // 执行原始处理函数
      // 需要绑定正确的this上下文
      const context = vnode.context || vnode.ctx;
      handler.call(context, event);
    } catch (error) {
      console.error('[throttle-click] 执行处理函数时出错:', error);
    }

    // 设置定时器,wait时间后解除节流
    throttle.timer = setTimeout(() => {
      throttle.isThrottling = false;
      el.classList.remove('throttle-disabled');
      throttle.timer = null;
    }, wait);
  };

  // 绑定点击事件
  el.addEventListener('click', el._throttledClick, false);

  // uni-app中也绑定tap事件 (兼容小程序)
  // #ifndef H5
  el.addEventListener('tap', el._throttledClick, false);
  // #endif
}

/**
 * 清理指令相关资源
 *
 * @param {Element} el - DOM元素
 */
function cleanup(el) {
  if (!el._throttle) return;

  // 清除定时器
  if (el._throttle.timer) {
    clearTimeout(el._throttle.timer);
    el._throttle.timer = null;
  }

  // 移除事件监听
  if (el._throttledClick) {
    el.removeEventListener('click', el._throttledClick);

    // #ifndef H5
    el.removeEventListener('tap', el._throttledClick);
    // #endif

    delete el._throttledClick;
  }

  // 移除禁用样式
  el.classList.remove('throttle-disabled');

  // 清除存储的数据
  delete el._throttle;
}

/**
 * 手动触发节流(用于特殊场景)
 *
 * @param {Element} el - DOM元素
 */
export function triggerThrottle(el) {
  if (el._throttledClick) {
    el._throttledClick(new Event('click'));
  }
}

/**
 * 重置节流状态(用于特殊场景,如表单提交失败后重置)
 *
 * @param {Element} el - DOM元素
 */
export function resetThrottle(el) {
  if (!el._throttle) return;

  if (el._throttle.timer) {
    clearTimeout(el._throttle.timer);
    el._throttle.timer = null;
  }

  el._throttle.isThrottling = false;
  el.classList.remove('throttle-disabled');
}

// 默认导出指令对象
export default throttleClick;
