/**
 * pageState mixin — 全局页面状态管理
 *
 * 页面引入后获得：
 *   - 三态状态机 (idle → loading → success/error/empty)
 *   - 自动重试（指数退避 + 最大次数限制）
 *   - 网络恢复自动刷新
 *   - pullDownRefresh 桥接
 *   - onShow 缓存过期自动刷新
 *   - 请求竞态保护
 *   - 统一错误分类映射
 *
 * @usage
 * import pageState from '@/mixins/pageState.js'
 * export default { mixins: [pageState], ... }
 *
 * // 页面中调用
 * this.fetchData(() => this.$get('/api/list', { showError: false }).then(r => {
 *   this.list = r.data.list || []
 *   return this.list  // 返回数据供判空
 * }))
 */

// 默认配置
const DEFAULTS = {
  maxRetries: 3,                // 最大自动重试次数，0 = 不重试
  retryDelay: 2000,             // 基础重试间隔(ms)
  retryBackoff: true,           // 是否指数退避
  loadTimeout: 15000,           // 单次请求超时(ms)，超时切 error 态
  autoRefreshOnShow: true,      // onShow 时自动刷新
  cacheDuration: 5 * 60 * 1000, // 缓存有效期(ms)，默认 5 分钟
  pullDownRefresh: true,        // 是否启用下拉刷新
  networkAwareRetry: true,      // 断网时不重试，等网络恢复
  emptyActionText: '刷新试试',
  errorActionText: '重试',
}

// 错误分类映射
const ERROR_CATEGORIES = {
  NETWORK_OFFLINE: {
    test: (err) => {
      // uni-app 网络错误 errMsg
      if (err && err.errMsg && /fail|network|offline|abort/i.test(err.errMsg)) return true
      // HTTP status 0 通常也是网络断开
      if (err && err.statusCode === 0) return true
      return false
    },
    code: 'NETWORK_OFFLINE',
    message: '网络连接失败，请检查网络设置'
  },
  TIMEOUT: {
    test: (err) => {
      if (err && err.errMsg && /timeout|timed ?out/i.test(err.errMsg)) return true
      return false
    },
    code: 'TIMEOUT',
    message: '加载超时，请重试'
  },
  UNAUTHORIZED: {
    test: (err) => err && err.statusCode === 401,
    code: 401,
    message: '登录已过期'
  },
  FORBIDDEN: {
    test: (err) => err && err.statusCode === 403,
    code: 403,
    message: '没有访问权限'
  },
  NOT_FOUND: {
    test: (err) => err && err.statusCode === 404,
    code: 404,
    message: '请求的资源不存在'
  },
  SERVER_ERROR: {
    test: (err) => err && err.statusCode >= 500,
    code: 'SERVER_ERROR',
    message: '服务繁忙，请稍后重试'
  },
  BUSINESS_ERROR: {
    test: (err) => err && err.code && err.code !== 200,
    code: 'BUSINESS_ERROR',
    message: null // 使用后端返回的 message
  }
}

/**
 * 分类错误信息
 */
function categorizeError(err) {
  for (const key of Object.keys(ERROR_CATEGORIES)) {
    const cat = ERROR_CATEGORIES[key]
    if (cat.test(err)) {
      return {
        category: key,
        code: cat.code,
        message: cat.message || (err && err.message) || (err && err.data && err.data.message) || '未知错误'
      }
    }
  }
  // 兜底
  return {
    category: 'UNKNOWN',
    code: 'UNKNOWN',
    message: (err && err.message) || (err && err.errMsg) || '加载失败，请重试'
  }
}

export default {
  data() {
    return {
      // --- 核心三态 ---
      pageStatus: 'idle', // 'idle' | 'loading' | 'success' | 'error' | 'empty'

      // --- 错误信息 ---
      errorInfo: {
        message: '',
        code: null,
        raw: null,
        timestamp: null
      },

      // --- 内部状态（以下划线开头，页面不应直接操作） ---
      _retryCount: 0,
      _retryTimer: null,
      _loadTimeoutTimer: null,
      _fetchSeq: 0,        // 请求序列号（竞态保护）
      _lastFetchFn: null,   // 最后一次 fetchData 的函数引用（用于 retry）
      _nextRetryIn: 0,      // 距离下次重试的秒数（展示用）
      _nextRetryCountdown: null, // 倒计时定时器
      _networkRestoredUnsub: null, // 网络恢复监听取消函数
      _isFetching: false,   // 防止并发请求
    }
  },

  computed: {
    /**
     * 合并后的配置（页面可在 data/computed 中覆盖 pageStateConfig 任意字段）
     */
    pageStateConfig() {
      // 页面可通过 this.pageStateConfig = { ... } 覆盖
      // 如果页面没定义，返回默认值
      return {}
    },

    _config() {
      const pageOverride = this.$data.pageStateConfig || {}
      return { ...DEFAULTS, ...pageOverride }
    }
  },

  created() {
    // 监听网络恢复事件
    this._networkRestoredUnsub = () => {
      uni.$off('network:restored', this._onNetworkRestored)
    }
    uni.$on('network:restored', this._onNetworkRestored)
  },

  onPullDownRefresh() {
    if (!this._config.pullDownRefresh) {
      uni.stopPullDownRefresh()
      return
    }
    this._retryCount = 0
    this.refresh()
  },

  onShow() {
    // 从后台切回前台时，检查缓存是否过期
    if (this._config.autoRefreshOnShow && this.pageStatus === 'success') {
      const pages = getCurrentPages()
      const currentPage = pages[pages.length - 1]
      const path = currentPage ? ('/' + currentPage.route) : ''

      if (path && this.$store) {
        const isExpired = this.$store.getters['appState/isPageCacheExpired'](path, this._config.cacheDuration)
        if (isExpired) {
          this._retryCount = 0
          this.refresh()
        }
      }
    }
  },

  onHide() {
    this._clearAllTimers()
  },

  beforeDestroy() {
    this._clearAllTimers()
    // 移除网络恢复监听
    this._networkRestoredUnsub && this._networkRestoredUnsub()
    uni.$off('network:restored', this._onNetworkRestored)
    this._networkRestoredUnsub = null
  },

  methods: {
    /**
     * 核心方法：包装数据加载函数，自动管理 pageStatus、错误、重试
     *
     * @param {Function} fn - 数据加载函数，应返回 Promise。
     *                         resolve 的值用于判断是否为空（null/[]/{} 视为空）。
     * @param {Object} options - 可选覆盖
     * @param {boolean} options.silent - true 时不切换 loading 态（用于静默刷新）
     * @returns {Promise<any>} fn 的返回值
     */
    async fetchData(fn, options = {}) {
      const { silent = false } = options

      // 防止并发
      if (this._isFetching) {
        console.warn('[pageState] 已有正在进行的请求，跳过')
        return
      }

      this._isFetching = true
      this._lastFetchFn = fn

      // 分配序列号（竞态保护）
      const seq = ++this._fetchSeq

      // 进入 loading 态
      if (!silent) {
        this.pageStatus = 'loading'
        this.errorInfo = { message: '', code: null, raw: null, timestamp: null }
      }

      // 启动超时定时器
      this._startLoadTimeout(seq)

      try {
        const result = await fn()

        // 竞态检查：如果这不是最新的请求，丢弃结果
        if (seq !== this._fetchSeq) {
          console.warn('[pageState] 请求 #' + seq + ' 已过期，丢弃')
          return result
        }

        this._clearLoadTimeout()

        // 判断数据是否为空
        const isEmpty = this._isResultEmpty(result)

        if (isEmpty) {
          this.pageStatus = 'empty'
        } else {
          this.pageStatus = 'success'
        }

        // 重置重试计数
        this._retryCount = 0

        // 更新页面缓存
        this._updatePageCache(null)

        return result

      } catch (err) {
        // 竞态检查
        if (seq !== this._fetchSeq) {
          return
        }

        this._clearLoadTimeout()
        this._handleError(err)
        throw err

      } finally {
        this._isFetching = false
      }
    },

    /**
     * 手动重试（模板中 @action="retry" 绑定）
     */
    async retry() {
      this._clearAllTimers()
      this._retryCount = 0
      this._nextRetryIn = 0
      this._stopRetryCountdown()

      if (!this._lastFetchFn) {
        console.warn('[pageState] 没有可重试的加载函数')
        return
      }

      this.pageStatus = 'loading'
      this.errorInfo = { message: '', code: null, raw: null, timestamp: null }

      const seq = ++this._fetchSeq
      this._startLoadTimeout(seq)

      try {
        const result = await this._lastFetchFn()

        if (seq !== this._fetchSeq) return

        this._clearLoadTimeout()
        const isEmpty = this._isResultEmpty(result)
        this.pageStatus = isEmpty ? 'empty' : 'success'
        this._retryCount = 0

        // 结束下拉刷新
        this._stopPullDownRefresh()

        this._updatePageCache(null)

      } catch (err) {
        if (seq !== this._fetchSeq) return

        this._clearLoadTimeout()
        this._handleError(err)
        this._stopPullDownRefresh()
      }
    },

    /**
     * 刷新（重置重试计数后重新加载）
     */
    async refresh() {
      return this.retry()
    },

    // ==================== 内部方法 ====================

    /**
     * 错误处理
     */
    _handleError(err) {
      const categorized = categorizeError(err)

      this.errorInfo = {
        message: categorized.message,
        code: categorized.code,
        raw: err,
        timestamp: Date.now()
      }

      // 401 / 403 不重试（交给现有登录流程）
      if (categorized.category === 'UNAUTHORIZED' || categorized.category === 'FORBIDDEN') {
        this.pageStatus = 'error'
        this._stopPullDownRefresh()
        return
      }

      this.pageStatus = 'error'
      this._stopPullDownRefresh()

      // 网络断开 + networkAwareRetry：不立即重试，等网络恢复
      if (categorized.category === 'NETWORK_OFFLINE' && this._config.networkAwareRetry) {
        // 已在 created 中监听了 network:restored
        return
      }

      // 自动重试
      if (this._config.maxRetries > 0 && this._retryCount < this._config.maxRetries) {
        this._scheduleRetry()
      }
    },

    /**
     * 调度自动重试
     */
    _scheduleRetry() {
      this._clearRetryTimer()

      const { retryDelay, retryBackoff, maxRetries } = this._config
      const delay = retryBackoff
        ? retryDelay * Math.pow(2, this._retryCount)
        : retryDelay

      // 计算下一次重试将在多少秒后
      this._nextRetryIn = Math.ceil(delay / 1000)
      this._startRetryCountdown()

      this._retryTimer = setTimeout(() => {
        this._retryCount++
        this._nextRetryIn = 0
        if (this._retryCount <= maxRetries) {
          // 静默重试（不切 loading 态，保持 error 态显示）
          this._doSilentRetry()
        }
      }, delay)
    },

    /**
     * 静默重试（不切 loading 态，后台重试）
     */
    async _doSilentRetry() {
      if (!this._lastFetchFn) return

      try {
        const result = await this._lastFetchFn()
        const isEmpty = this._isResultEmpty(result)

        this.pageStatus = isEmpty ? 'empty' : 'success'
        this._retryCount = 0
        this._updatePageCache(null)

      } catch (err) {
        this._handleError(err)
      }
    },

    /**
     * 网络恢复回调
     */
    _onNetworkRestored(res) {
      // 仅在 error 态且是网络错误时自动重试
      if (this.pageStatus !== 'error') return

      const isNetworkError = (
        this.errorInfo.code === 'NETWORK_OFFLINE' ||
        this.errorInfo.code === 'ERR_NETWORK' ||
        this.errorInfo.code === 'TIMEOUT'
      )

      if (isNetworkError || this._config.networkAwareRetry) {
        console.log('[pageState] 网络恢复，自动重试...')
        this._retryCount = 0
        this._clearAllTimers()
        this.retry()
      }
    },

    /**
     * 启动加载超时定时器
     */
    _startLoadTimeout(seq) {
      this._clearLoadTimeout()
      const timeout = this._config.loadTimeout
      if (timeout <= 0) return

      this._loadTimeoutTimer = setTimeout(() => {
        if (seq !== this._fetchSeq) return
        // 超时：构造超时错误
        this._clearLoadTimeout()
        this._handleError({
          errMsg: 'request:fail timeout',
          code: 'TIMEOUT',
          message: '加载超时，请重试'
        })
      }, timeout)
    },

    /**
     * 清除加载超时定时器
     */
    _clearLoadTimeout() {
      if (this._loadTimeoutTimer) {
        clearTimeout(this._loadTimeoutTimer)
        this._loadTimeoutTimer = null
      }
    },

    /**
     * 清除重试定时器
     */
    _clearRetryTimer() {
      if (this._retryTimer) {
        clearTimeout(this._retryTimer)
        this._retryTimer = null
      }
      this._stopRetryCountdown()
    },

    /**
     * 清除所有定时器
     */
    _clearAllTimers() {
      this._clearLoadTimeout()
      this._clearRetryTimer()
    },

    /**
     * 开始重试倒计时（每秒更新 nextRetryIn 用于 UI 展示）
     */
    _startRetryCountdown() {
      this._stopRetryCountdown()
      this._nextRetryCountdown = setInterval(() => {
        if (this._nextRetryIn > 0) {
          this._nextRetryIn--
        } else {
          this._stopRetryCountdown()
        }
      }, 1000)
    },

    /**
     * 停止重试倒计时
     */
    _stopRetryCountdown() {
      if (this._nextRetryCountdown) {
        clearInterval(this._nextRetryCountdown)
        this._nextRetryCountdown = null
      }
    },

    /**
     * 停止下拉刷新
     */
    _stopPullDownRefresh() {
      try {
        uni.stopPullDownRefresh()
      } catch (e) {
        // 忽略未开启下拉刷新时的报错
      }
    },

    /**
     * 判断结果是否为空
     */
    _isResultEmpty(result) {
      if (result === null || result === undefined) return true
      if (Array.isArray(result)) return result.length === 0
      if (typeof result === 'object') {
        // 可能是 { list: [], total: 0 } 包装
        const listKey = Object.keys(result).find(k =>
          Array.isArray(result[k]) && ['list', 'data', 'records', 'items', 'rows'].includes(k)
        )
        if (listKey) return result[listKey].length === 0
        return Object.keys(result).length === 0
      }
      if (typeof result === 'number') return result === 0
      return false
    },

    /**
     * 更新页面缓存到 store
     */
    _updatePageCache(err) {
      if (!this.$store) return

      try {
        const pages = getCurrentPages()
        const currentPage = pages[pages.length - 1]
        const path = currentPage ? ('/' + currentPage.route) : ''

        if (path) {
          this.$store.commit('appState/SET_PAGE_CACHE', {
            path,
            data: {
              lastFetchTime: Date.now(),
              lastError: err || null
            }
          })
        }
      } catch (e) {
        // 忽略 store 未初始化等异常
      }
    }
  }
}
