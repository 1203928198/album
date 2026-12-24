/**
 * 网络状态监听器
 *
 * 职责：
 *   1. 监听 uni.onNetworkStatusChange 网络变化
 *   2. 写入 Vuex store (appState 模块)
 *   3. 通过 uni.$emit 广播事件供 pageState mixin 响应
 *
 * @usage
 * // App.vue onLaunch 中调用一次
 * import { initNetworkMonitor } from '@/utils/networkMonitor.js'
 * initNetworkMonitor(this.$store)
 */

let store = null
let initialized = false

/**
 * 初始化网络监听（App.vue onLaunch 中调用一次）
 * @param {Object} storeInstance Vuex store 实例
 */
export function initNetworkMonitor(storeInstance) {
  if (initialized) {
    console.warn('[NetworkMonitor] 已经初始化，跳过重复初始化')
    return
  }

  store = storeInstance
  initialized = true

  // 监听网络状态变化
  uni.onNetworkStatusChange((res) => {
    const wasOffline = !res.isConnected

    // 更新 store
    if (store) {
      store.commit('appState/SET_CONNECTED', res.isConnected)
      store.commit('appState/SET_NETWORK_TYPE', res.networkType)
    }

    // 广播事件
    if (wasOffline && res.isConnected) {
      console.log('[NetworkMonitor] 网络已恢复:', res.networkType)
      uni.$emit('network:restored', { type: res.networkType })
    }

    if (!res.isConnected) {
      console.log('[NetworkMonitor] 网络已断开')
      uni.$emit('network:lost')
    }
  })

  // 启动时主动获取一次当前网络状态
  uni.getNetworkType({
    success: (res) => {
      const isConnected = res.networkType !== 'none'
      if (store) {
        store.commit('appState/SET_CONNECTED', isConnected)
        store.commit('appState/SET_NETWORK_TYPE', res.networkType)
      }
      console.log('[NetworkMonitor] 初始网络状态:', res.networkType, '已连接:', isConnected)
    },
    fail: (err) => {
      console.warn('[NetworkMonitor] 获取网络状态失败:', err)
    }
  })
}

/**
 * 获取当前网络是否连接（从 store 读取）
 * @returns {boolean}
 */
export function isNetworkConnected() {
  if (!store) return true // 默认乐观假设已连接
  return store.state.appState.isConnected
}
