// auth.js - 登录状态管理工具
import { resetLoginRedirectFlag } from './http.js'
import { enforceLoginOnEntry } from './login-redirect.js'
import { clearUserCategoryCache } from './categoryCache.js'
import { unbindJpushDevice } from './jpush.js'

/**
 * 检查登录状态
 */
export const checkLoginStatus = () => {
  const token = uni.getStorageSync('token');
  const userInfo = uni.getStorageSync('userInfo');
  
  return {
    isLoggedIn: !!token,
    hasUserInfo: !!userInfo,
    token: token,
    userInfo: userInfo
  };
};

/**
 * 清除登录信息
 */
export const clearLoginData = () => {
  // 先解绑极光设备（仍带 token），再清本地登录态
  try {
    unbindJpushDevice()
  } catch (e) {}
  uni.removeStorageSync('token');
  uni.removeStorageSync('userInfo');
  uni.removeStorageSync('id');
  uni.removeStorageSync('__known_user__');
  uni.removeStorageSync('loginMethod');
  // 退出登录清掉私有店铺分类持久化缓存，避免下个账号复用上个账号的分类树
  clearUserCategoryCache();
  // ✅ 修复: 使用http.js统一的登录跳转标志重置方法
  resetLoginRedirectFlag();
  console.log('登录信息已清除');
};

/**
 * 跳转到登录页
 */
export const redirectToLogin = () => {
  clearLoginData();
  enforceLoginOnEntry();
};

/**
 * 处理401错误
 */
export const handle401Error = (error) => {
  console.log('处理401错误:', error);
  redirectToLogin();
};

/**
 * 检查是否需要登录
 */
export const requireLogin = () => {
  const { isLoggedIn } = checkLoginStatus();
  
  if (!isLoggedIn) {
    redirectToLogin();
    return false;
  }
  
  return true;
};

/**
 * 安全的API调用包装器
 */
export const safeApiCall = async (apiFunction, ...args) => {
  try {
    const result = await apiFunction(...args);
    return result;
  } catch (error) {
    if (error.code === 401) {
      handle401Error(error);
      throw error;
    }
    throw error;
  }
};

export default {
  checkLoginStatus,
  clearLoginData,
  redirectToLogin,
  handle401Error,
  requireLogin,
  safeApiCall
};
