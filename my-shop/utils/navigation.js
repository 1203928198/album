/**
 * 安全导航工具
 * 解决uni-app页面栈深度限制问题（最多10层）
 */

/**
 * 安全的页面导航方法
 * 当页面栈接近10层时，自动使用redirectTo代替navigateTo
 *
 * @param {Object} options - 导航选项
 * @param {String} options.url - 目标页面路径
 * @param {Object} options.params - URL参数（可选）
 * @param {Boolean} options.force - 强制使用navigateTo（即使栈深度过大）
 * @returns {Promise}
 *
 * @example
 * // 基础用法
 * this.$safeNavigateTo({ url: '/pages/detail/detail' })
 *
 * // 带参数
 * this.$safeNavigateTo({
 *   url: '/pages/detail/detail',
 *   params: { id: 123 }
 * })
 */
export function safeNavigateTo(options) {
  return new Promise((resolve, reject) => {
    const { url, params, force = false } = options;

    // 构建完整URL
    let fullUrl = url;
    if (params && Object.keys(params).length > 0) {
      const queryString = Object.entries(params)
        .map(([key, value]) => `${key}=${encodeURIComponent(value)}`)
        .join('&');
      fullUrl = url.includes('?') ? `${url}&${queryString}` : `${url}?${queryString}`;
    }

    // 获取当前页面栈
    const pages = getCurrentPages();
    const currentPageCount = pages.length;

    console.log(`[safeNavigateTo] 当前页面栈深度: ${currentPageCount}/10`);

    // 页面栈深度限制检查
    const STACK_LIMIT = 10;
    const STACK_WARNING_THRESHOLD = 8;

    if (!force && currentPageCount >= STACK_WARNING_THRESHOLD) {
      // 栈深度接近限制，使用redirectTo替代navigateTo
      console.warn(`[safeNavigateTo] 页面栈深度过深(${currentPageCount}/${STACK_LIMIT}), 使用redirectTo代替navigateTo`);

      uni.redirectTo({
        url: fullUrl,
        success: (res) => {
          console.log('[safeNavigateTo] redirectTo 成功', fullUrl);
          resolve(res);
        },
        fail: (err) => {
          console.error('[safeNavigateTo] redirectTo 失败', err);
          reject(err);
        }
      });
    } else {
      // 正常使用navigateTo
      uni.navigateTo({
        url: fullUrl,
        success: (res) => {
          console.log('[safeNavigateTo] navigateTo 成功', fullUrl);
          resolve(res);
        },
        fail: (err) => {
          console.error('[safeNavigateTo] navigateTo 失败', err);

          // 如果navigateTo失败且是栈溢出错误，尝试降级到redirectTo
          if (err.errMsg && err.errMsg.includes('limit exceed')) {
            console.warn('[safeNavigateTo] 检测到栈溢出，降级使用redirectTo');
            uni.redirectTo({
              url: fullUrl,
              success: resolve,
              fail: reject
            });
          } else {
            reject(err);
          }
        }
      });
    }
  });
}

/**
 * 获取当前页面栈信息
 * @returns {Object} 页面栈信息
 */
export function getPageStackInfo() {
  const pages = getCurrentPages();
  return {
    current: pages.length,
    limit: 10,
    available: 10 - pages.length,
    percentage: (pages.length / 10 * 100).toFixed(1),
    pages: pages.map((page, index) => ({
      index,
      route: page.route,
      options: page.options
    }))
  };
}

/**
 * 检查是否可以安全使用navigateTo
 * @returns {Boolean}
 */
export function canSafelyNavigate() {
  const pages = getCurrentPages();
  return pages.length < 8; // 保留2层安全边界
}

/**
 * 清理页面栈（返回到指定深度）
 * @param {Number} targetDepth - 目标深度，默认为1（返回首页）
 */
export function cleanPageStack(targetDepth = 1) {
  const pages = getCurrentPages();
  const currentDepth = pages.length;

  if (currentDepth <= targetDepth) {
    console.log('[cleanPageStack] 当前页面栈已在目标深度或以下');
    return;
  }

  const delta = currentDepth - targetDepth;
  console.log(`[cleanPageStack] 清理页面栈: ${currentDepth} -> ${targetDepth}, delta=${delta}`);

  uni.navigateBack({
    delta: delta
  });
}

export default {
  safeNavigateTo,
  getPageStackInfo,
  canSafelyNavigate,
  cleanPageStack
};
