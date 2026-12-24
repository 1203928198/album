const positive = value => Number.isFinite(Number(value)) && Number(value) > 0 ? Number(value) : 0;

/** 各页面共用：navBarHeight包含状态栏，navContentHeight只表示标题和操作按钮所在的一行。 */
export function resolveMineNavbar(system = {}, capsule = {}) {
  const statusBarHeight = positive(system.statusBarHeight) || positive(system.safeAreaInsets && system.safeAreaInsets.top) || positive(system.safeArea && system.safeArea.top);
  const windowWidth = positive(system.windowWidth) || positive(system.screenWidth) || 375;
  const height = positive(capsule.height);
  const top = Number(capsule.top);
  const left = positive(capsule.left);
  const width = positive(capsule.width);
  const validCapsule = height > 0 && height <= 64 && width > 0 && Number.isFinite(top) && top >= statusBarHeight && top - statusBarHeight <= 32 && left > 0 && left + width <= windowWidth;
  const navContentHeight = validCapsule ? height + 2 * (top - statusBarHeight) : 44;
  return {
    statusBarHeight,
    navContentHeight,
    navBarHeight: statusBarHeight + navContentHeight,
    rightSafeArea: validCapsule ? windowWidth - left + 10 : 0
  };
}

export function readMineNavbar(appContentHeight = 50) {
  let system = {}, capsule = {};
  try { system = uni.getSystemInfoSync() || {}; } catch (e) { /* 继续从窗口接口读取。 */ }
  // #ifdef APP-PLUS
  // 恢复 10 月 29 日前 App 的口径：只使用系统状态栏高度，0 也是有效值。
  // safeArea.top 是安全区坐标，不能拿来补成另一段状态栏占位。
  // 原“我的”为 40 + 10px，购物车为 32 + 4 * 2px，由调用方传入。
  const statusBarHeight = positive(system.statusBarHeight);
  const navContentHeight = positive(appContentHeight) || 50;
  return {
    statusBarHeight,
    navContentHeight,
    navBarHeight: statusBarHeight + navContentHeight,
    rightSafeArea: 0,
    windowHeight: positive(system.windowHeight)
  };
  // #endif
  // #ifndef APP-PLUS
  // 微信的新窗口接口直接提供安全区；旧接口不可用或返回不完整时不能把所有页面的顶部设成0。
  try {
    if (uni.getWindowInfo) {
      const window = uni.getWindowInfo() || {};
      system = { ...system, ...window,
        statusBarHeight: positive(window.statusBarHeight) || positive(window.safeAreaInsets && window.safeAreaInsets.top) || positive(window.safeArea && window.safeArea.top)
          || positive(system.statusBarHeight) || positive(system.safeAreaInsets && system.safeAreaInsets.top) || positive(system.safeArea && system.safeArea.top),
        safeAreaInsets: window.safeAreaInsets || system.safeAreaInsets,
        safeArea: window.safeArea || system.safeArea
      };
    }
  } catch (e) { /* 旧客户端仍使用系统信息。 */ }
  // #ifdef MP-WEIXIN
  try {
    if (uni.getMenuButtonBoundingClientRect) capsule = uni.getMenuButtonBoundingClientRect() || {};
  } catch (e) { /* 胶囊尚未就绪时也保留状态栏和导航行占位。 */ }
  // #endif
  return { ...resolveMineNavbar(system, capsule), windowHeight: positive(system.windowHeight) };
  // #endif
}
