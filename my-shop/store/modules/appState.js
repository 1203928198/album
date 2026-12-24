/**
 * 全局应用状态模块
 *
 * 管理网络状态、页面缓存等全局状态，供 pageState mixin 使用
 *
 * @usage
 * this.$store.state.appState.isConnected   // 是否联网
 * this.$store.commit('appState/SET_PAGE_CACHE', { path, data })
 */

const appState = {
  namespaced: true,

  state: {
    // 网络状态
    networkType: 'unknown', // 'wifi' | '4g' | '3g' | '2g' | 'none' | 'unknown'
    isConnected: true,      // 是否联网（默认 true，启动后通过 getNetworkType 纠正）

    // 页面数据缓存（按页面路径 key）
    // 结构: { '/pages/index/index': { lastFetchTime: 1700000000000, lastError: null } }
    pageCache: {}
  },

  mutations: {
    SET_NETWORK_TYPE(state, networkType) {
      state.networkType = networkType
    },

    SET_CONNECTED(state, isConnected) {
      state.isConnected = isConnected
    },

    SET_PAGE_CACHE(state, { path, data }) {
      state.pageCache = {
        ...state.pageCache,
        [path]: {
          ...(state.pageCache[path] || {}),
          ...data
        }
      }
    },

    CLEAR_PAGE_CACHE(state, path) {
      if (path) {
        const newCache = { ...state.pageCache }
        delete newCache[path]
        state.pageCache = newCache
      } else {
        state.pageCache = {}
      }
    }
  },

  getters: {
    // 判断某页面缓存是否过期
    isPageCacheExpired: (state) => (path, cacheDuration = 5 * 60 * 1000) => {
      const cache = state.pageCache[path]
      if (!cache || !cache.lastFetchTime) return true
      return Date.now() - cache.lastFetchTime > cacheDuration
    },

    // 获取某页面的上次错误
    getPageError: (state) => (path) => {
      const cache = state.pageCache[path]
      return cache ? cache.lastError : null
    }
  }
}

export default appState
