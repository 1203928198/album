<template>
  <view class="page-shell">
    <scroll-view
        class="page-scroll"
        scroll-y
        :style="{ height: '100vh' }"
        :refresher-enabled="_refresherEnabled"
        :refresher-default-style="_appRefreshStyle"
        :refresher-triggered="refreshTriggered"
        @refresherrefresh="onScrollViewRefresh"
    >
      <!-- #ifdef APP-PLUS -->
      <view v-if="refreshTriggered" class="app-refresh-indicator">
        <view class="app-refresh-dot"></view>
        <view class="app-refresh-dot"></view>
        <view class="app-refresh-dot"></view>
      </view>
      <!-- #endif -->

      <view class="page">
        <text v-if="historyReady && history.length > 0" class="page-caption">轻触已选择链接</text>

        <view v-if="historyReady && history.length > 0" class="history-list">
          <view
              v-for="(item, idx) in history"
              :key="idx"
              class="history-card"
              @tap="selectHistoryByIndex(idx)"
          >
            <view class="history-card-left">
              <image
                  v-if="item.storeAvatar"
                  class="history-avatar"
                  :src="item.storeAvatar"
                  mode="aspectFill"
                  lazy-load="true"
              />
              <view v-else-if="shouldShowHistoryAvatarPlaceholder(item)" class="history-avatar history-avatar-placeholder">
                <text class="history-avatar-text">{{ getHistoryInitial(item) }}</text>
              </view>
              <view v-else class="history-avatar history-avatar-loading"></view>
              <view class="history-meta">
                <text class="history-name">{{ item.storeName || '未命名店铺' }}</text>
                <text class="history-link">{{ item.resourceUrl }}</text>
                <!-- #22 展示最近一次搬家完成时间 / 距离上次完成多久 -->
                <text v-if="getLastMoveAtText(item.resourceUrl)" class="history-last-move">{{ getLastMoveAtText(item.resourceUrl) }}</text>
              </view>
            </view>
            <view class="history-more" @tap.stop="openHistoryMenuByIndex(idx)">
              <view class="history-more-dot"></view>
              <view class="history-more-dot"></view>
              <view class="history-more-dot"></view>
            </view>
          </view>
        </view>

<!--        <view v-else-if="historyReady" class="empty-card">-->
<!--          <view class="empty-icon">-->
<!--            <text class="empty-icon-emoji">🏠</text>-->
<!--          </view>-->
<!--          <text class="empty-title">暂无历史记录</text>-->
<!--          <text class="empty-desc">新建搬家后，店铺信息会自动保存在这里，方便下次直接选择。</text>-->
<!--        </view>-->
        <view v-else-if="historyReady" class="empty-card">
          <text class="empty-title">暂无内容</text>
          <text class="empty-desc">👇 点击下方新建搬家</text>
        </view>
        <view v-else class="history-loading-card">
          <view v-for="idx in 3" :key="idx" class="history-loading-row">
            <view class="history-loading-avatar"></view>
            <view class="history-loading-meta">
              <view class="history-loading-line history-loading-line-name"></view>
              <view class="history-loading-line history-loading-line-link"></view>
            </view>
          </view>
        </view>
      </view>
    </scroll-view>

    <view class="bottom-bar">
      <button class="create-btn" :disabled="resolving" @tap="openCreateSheet">
        {{ resolving ? '解析中...' : '新建搬家' }}
      </button>
    </view>

    <!-- 会员拦截弹窗：按后端 page_paths 配置校验当前页面权益 -->
    <VipRelease ref="vip_release" />

    <view v-if="showCreateSheet" class="sheet-mask">
      <view class="create-sheet">
        <view class="sheet-header">
          <text class="sheet-title">新建搬家</text>
          <text class="sheet-close" @tap="closeCreateSheet">×</text>
        </view>

        <view class="sheet-body">
          <text class="sheet-label">来源微购相册网址链接</text>
          <view class="sheet-input-wrap">
            <input
                class="sheet-input"
                :value="storeUrl"
                placeholder="请填写链接，或者长按粘贴微购相册的网址链接"
                confirm-type="done"
                @input="handleStoreUrlInput"
                @confirm="goToProducts"
            />
            <text v-if="storeUrl" class="sheet-clear" @tap="clearStoreUrl">×</text>
          </view>
          <text class="sheet-tip">
            {{ resolveError || '输入链接后会自动解析店铺名称和头像，并加入历史记录。' }}
          </text>

          <view class="terms-row">
            <view :class="['terms-checkbox', agreedTerms ? 'terms-checkbox-checked' : '']" @tap="toggleAgree">
              <text v-if="agreedTerms" class="terms-check-mark">✓</text>
            </view>
            <text class="terms-text">我已阅读并同意</text>
            <text class="terms-link" @tap="openTermsModal">《搬家功能使用协议》</text>
          </view>
        </view>

        <view class="sheet-footer">
          <button class="submit-btn" :disabled="!storeUrl.trim() || resolving" @tap="goToProducts">
            {{ resolving ? '正在解析链接...' : '开始搬家' }}
          </button>
        </view>
      </view>
    </view>

    <view v-if="showTermsModal" class="terms-modal-mask">
      <view class="terms-modal">
        <view class="terms-modal-header">
          <text class="terms-modal-title">搬家功能使用协议</text>
          <text class="terms-modal-close" @tap="closeTermsModal">×</text>
        </view>
        <scroll-view scroll-y class="terms-modal-body">
          <text class="terms-item">1. 本平台提供的商品采集/搬家功能，仅作为技术工具服务，仅限用户采集、同步本人合法拥有、自行发布的自有店铺商品信息，不得用于其他用途。</text>
          <text class="terms-item">2. 用户严禁采集、搬运、复制任何其他商家、第三方店铺的商品图片、文案、价格、详情等内容，不得侵犯他人知识产权、商标权、肖像权及其他合法权益。</text>
          <text class="terms-item">3. 如权利人认为用户使用本功能所搬运的内容侵犯其合法权益，可将侵权证明及投诉材料发送至平台侵权举报邮箱：3550416376@qq.com，平台将依法核查并及时处理。</text>
          <text class="terms-item">4. 用户承诺所采集、同步的商品均为本人合法所有，因盗用、侵权、违规搬运引发的全部法律纠纷、赔偿、投诉及诉讼，均由用户本人独立承担，与本平台无关。</text>
          <text class="terms-item">5. 本平台仅提供中立技术服务，不对用户采集内容的合法性、真实性负责，不承担因用户违规使用功能产生的任何连带责任。</text>
          <text class="terms-item">6. 若用户存在侵权、盗用他人商品等违规行为，平台有权删除相关内容、限制或关闭采集功能、封禁账号，并配合权利人和相关部门处理。</text>
          <text class="terms-item">7. 本平台仅以模拟普通用户正常浏览的方式获取公开信息，未对任何第三方平台进行破解、绕开技术限制、恶意批量爬取等违规行为。</text>
        </scroll-view>
        <view class="terms-modal-footer">
          <button class="terms-agree-btn" @tap="agreeAndClose">我已阅读并同意</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script>
import featureEntriesMixin from '@/utils/featureEntries.js';
import {
  resolveStoreInfo,
  deleteConfigApi,
  queryUrlList,
  queryConfigApi,
  saveConfigApi,
  getProducts
} from '@/api/moveProducts.js'
import VipRelease from '@/components/Vip/release'

const HISTORY_KEY = 'banjia_url_history'
const HISTORY_PENDING_KEY = 'banjia_url_history_pending'
const HISTORY_SYNC_TS_KEY = 'banjia_url_history_sync_ts'
const MAX_HISTORY = 10
const HISTORY_REMOTE_SYNC_INTERVAL = 3 * 60 * 1000
const ENABLE_HISTORY_DEBUG = false
const DEFAULT_HISTORY_REMOTE_CONFIG = {
  categoryMode: 'productOnly',
  copyCategoryInfo: false,
  customCategoryIds: null,
  customCategoryNames: null,
  categories: [],
  settingsTab: 'category',
  priceConfig: {
    mode: 'change',
    changeType: 'amount',
    direction: 'add',
    descPriceShield: false,
    descPriceExtract: false
  },
  remarkConfig: {
    mode: 'keyword',
    keywordRules: [{
      from: '',
      to: ''
    }],
    fullText: '',
    appendText: '',
    appendPosition: 'suffix'
  },
  autoUpdateConfig: {
    price: true,
    imageList: true,
    detailList: true,
    description: true,
    categoryList: true,
    specList: true,
    name: true,
    inventory: true,
    weight: true,
    barcode: true,
    productCode: true
  }
}

export default {
  mixins: [featureEntriesMixin],
  components: {
    VipRelease
  },
  data() {
    return {
      storeUrl: '',
      resolving: false,
      navigating: false,
      resolveError: '',
      history: [],
      historyReady: false,
      historyHydrating: false,
      historyLoadSeq: 0,
      historyHasLoadedOnce: false,
      agreedTerms: false,
      showTermsModal: false,
      showCreateSheet: false,
      userId: null
    }
  },

  onShow() {
    const userInfo = uni.getStorageSync('userInfo')
    this.userId = (userInfo && (userInfo.userId || userInfo.id)) || uni.getStorageSync('id') || null
    this.resolving = false
    this.navigating = false
    this.consumePendingHistory()
    this.loadHistory({
      forceRemote: true
    })
  },

  methods: {
    handleStoreUrlInput(event) {
      this.storeUrl = event && event.detail && event.detail.value !== undefined
        ? String(event.detail.value || '')
        : ''
    },
    clearStoreUrl() {
      this.storeUrl = ''
    },
    openTermsModal() {
      this.showTermsModal = true
    },
    closeTermsModal() {
      this.showTermsModal = false
    },
    logHistoryDebug(stage, payload = {}) {
      if (!ENABLE_HISTORY_DEBUG) return
      try {
        console.log(`[moveProducts/index] ${stage}`, JSON.parse(JSON.stringify(payload)))
      } catch (error) {
        console.log(`[moveProducts/index] ${stage}`, payload)
      }
    },
    extractBusinessData(res) {
      if (!res) return null
      return res.data && typeof res.data === 'object' && res.data.data !== undefined ? res.data.data : res.data
    },
    isRequestSuccess(res) {
      return !!(res && (res.success || res.code === 200))
    },
    getRequestMessage(res, fallback = '请求失败') {
      return (res && (res.message || res.msg)) || fallback
    },
    normalizeImageUrl(url) {
      if (!url) return ''
      const value = String(url).trim()
      if (!value) return ''
      return value
    },
    normalizeResourceUrl(url) {
      if (!url) return ''
      return String(url).trim()
    },
    normalizeHistoryEntry(item) {
      if (!item) return null
      if (typeof item === 'string') {
        const resourceUrl = this.normalizeResourceUrl(item)
        if (!resourceUrl) return null
        return {
          resourceUrl,
          albumId: '',
          storeName: this.deriveStoreName(resourceUrl),
          storeAvatar: ''
        }
      }
      const resourceUrl = this.normalizeResourceUrl(item.resourceUrl || item.url || item.link || '')
      if (!resourceUrl) return null
      return {
        resourceUrl,
        albumId: item.albumId || item.storeId || item.id || '',
        storeName: item.storeName || item.shopName || item.name || this.deriveStoreName(resourceUrl),
        storeAvatar: this.normalizeImageUrl(item.storeAvatar || item.shopAvatar || item.avatar || item.avatarUrl || '')
      }
    },
    deriveStoreName(url) {
      try {
        const parsed = new URL(url)
        const host = parsed.hostname || ''
        return host.replace(/^www\./, '') || '未命名店铺'
      } catch (error) {
        return '未命名店铺'
      }
    },
    // #22 最近一次搬家完成时间（本地记录），展示"距离上次搬家完成多久"
    getLastMoveAtStorageKey(resourceUrl) {
      return `banjia_last_move_at_${this.userId || ''}_${encodeURIComponent(resourceUrl || '')}`
    },
    getLastMoveAtText(resourceUrl) {
      try {
        const ts = Number(uni.getStorageSync(this.getLastMoveAtStorageKey(resourceUrl)))
        if (!ts) return ''
        const diff = Date.now() - ts
        if (diff < 0) return ''
        const minutes = Math.floor(diff / 60000)
        if (minutes < 1) return '刚刚搬完'
        if (minutes < 60) return `${minutes}分钟前搬完`
        const hours = Math.floor(minutes / 60)
        if (hours < 24) return `${hours}小时前搬完`
        const days = Math.floor(hours / 24)
        if (days === 1) return '昨天搬完'
        if (days < 30) return `${days}天前搬完`
        const d = new Date(ts)
        return `${d.getMonth() + 1}月${d.getDate()}日搬完`
      } catch (error) {
        return ''
      }
    },
    hasResolvedStoreName(item) {
      if (!item || !item.resourceUrl) return false
      const storeName = item.storeName ? String(item.storeName).trim() : ''
      if (!storeName) return false
      return storeName !== this.deriveStoreName(item.resourceUrl)
    },
    needsHistoryProfileHydration(item) {
      if (!item || !item.resourceUrl) return false
      return !item.storeAvatar || !this.hasResolvedStoreName(item) || !item.albumId
    },
    shouldShowHistoryAvatarPlaceholder(item) {
      if (!item || item.storeAvatar) return false
      return !this.historyHydrating || !this.needsHistoryProfileHydration(item)
    },
    extractStoreInfoFromProductsResponse(res) {
      const data = this.extractBusinessData(res)
      return data && data.storeInfo ? data.storeInfo : null
    },
    async fetchSavedHistoryConfig(resourceUrl) {
      if (!this.userId || !resourceUrl) return null
      try {
        const rsp = await queryConfigApi(this.userId, resourceUrl)
        if (!this.isRequestSuccess(rsp)) return null
        const data = this.extractBusinessData(rsp)
        return data && typeof data === 'object' ? data : null
      } catch (error) {
        this.logHistoryDebug('fetchSavedHistoryConfig:error', {
          resourceUrl,
          message: error && error.message ? error.message : error
        })
        return null
      }
    },
    async fetchStoreInfoByAlbumId(albumId) {
      if (!albumId) return null
      try {
        const rsp = await getProducts(albumId, {})
        return this.extractStoreInfoFromProductsResponse(rsp)
      } catch (error) {
        this.logHistoryDebug('fetchStoreInfoByAlbumId:error', {
          albumId,
          message: error && error.message ? error.message : error
        })
        return null
      }
    },
    async resolveHistoryDisplayEntry(item) {
      const normalized = this.normalizeHistoryEntry(item)
      if (!normalized || !normalized.resourceUrl) return item

      const fallbackName = this.deriveStoreName(normalized.resourceUrl)
      let albumId = normalized.albumId || ''
      let storeName = this.hasResolvedStoreName(normalized) ? normalized.storeName : ''
      let storeAvatar = normalized.storeAvatar || ''

      if (!albumId || !storeAvatar || !storeName) {
        const config = await this.fetchSavedHistoryConfig(normalized.resourceUrl)
        if (config) {
          albumId = albumId || config.albumId || config.storeId || config.id || ''
          if (!storeName) {
            storeName = config.storeName || config.shopName || config.name || ''
          }
          if (!storeAvatar) {
            storeAvatar = this.normalizeImageUrl(config.storeAvatar || config.shopAvatar || config.avatar || config.avatarUrl || '')
          }
        }
      }

      if (albumId && (!storeAvatar || !storeName)) {
        const storeInfo = await this.fetchStoreInfoByAlbumId(albumId)
        if (storeInfo) {
          if (!storeName) {
            storeName = storeInfo.storeName || storeInfo.shopName || storeInfo.name || ''
          }
          if (!storeAvatar) {
            storeAvatar = this.normalizeImageUrl(storeInfo.storeAvatar || storeInfo.avatar || storeInfo.avatarUrl || '')
          }
        }
      }

      if (!albumId || !storeAvatar || !storeName) {
        const resolvedEntry = await this.resolveStoreProfile(normalized.resourceUrl)
        albumId = resolvedEntry.albumId || albumId || ''
        storeName = resolvedEntry.storeName || storeName || ''
        storeAvatar = resolvedEntry.storeAvatar || storeAvatar || ''
      }

      return {
        ...normalized,
        albumId: albumId || normalized.albumId || '',
        storeName: storeName || normalized.storeName || fallbackName,
        storeAvatar: storeAvatar || normalized.storeAvatar || ''
      }
    },
    async hydrateHistoryEntries(entries = []) {
      const list = Array.isArray(entries) ? entries : []
      const tasks = list.map(async item => {
        if (!this.needsHistoryProfileHydration(item)) return item
        try {
          return await this.resolveHistoryDisplayEntry(item)
        } catch (error) {
          this.logHistoryDebug('hydrateHistoryEntries:itemFailed', {
            resourceUrl: item.resourceUrl,
            message: error && error.message ? error.message : error
          })
          return item
        }
      })
      const hydrated = await Promise.all(tasks)
      return this.mergeHistoryEntries(hydrated)
    },
    mergeHistoryEntries(entries = []) {
      const map = new Map()
      entries.forEach(item => {
        const normalized = this.normalizeHistoryEntry(item)
        if (!normalized || !normalized.resourceUrl) return
        const prev = map.get(normalized.resourceUrl) || {}
        const fallbackName = this.deriveStoreName(normalized.resourceUrl)
        const nextStoreName = normalized.storeName || ''
        const mergedStoreName = prev.storeName && (!nextStoreName || nextStoreName === fallbackName)
            ? prev.storeName
            : nextStoreName || prev.storeName || fallbackName
        map.set(normalized.resourceUrl, {
          resourceUrl: normalized.resourceUrl,
          albumId: normalized.albumId || prev.albumId || '',
          storeName: mergedStoreName,
          storeAvatar: normalized.storeAvatar || prev.storeAvatar || ''
        })
      })
      return Array.from(map.values()).slice(0, MAX_HISTORY)
    },
    persistHistory(entries) {
      uni.setStorageSync(HISTORY_KEY, entries)
      this.history = entries
      this.logHistoryDebug('persistHistory', {
        count: Array.isArray(entries) ? entries.length : 0,
        first: Array.isArray(entries) && entries.length ? entries[0] : null
      })
    },
    buildHistoryRemotePayload(entry) {
      const normalized = this.normalizeHistoryEntry(entry)
      if (!normalized || !normalized.resourceUrl || !this.userId) return null
      return {
        userId: this.userId,
        albumId: normalized.albumId || '',
        resourceUrl: normalized.resourceUrl,
        storeName: normalized.storeName || this.deriveStoreName(normalized.resourceUrl),
        storeAvatar: normalized.storeAvatar || '',
        syncConfig: {
          ...DEFAULT_HISTORY_REMOTE_CONFIG.autoUpdateConfig
        },
        ...DEFAULT_HISTORY_REMOTE_CONFIG,
        autoUpdateConfig: {
          ...DEFAULT_HISTORY_REMOTE_CONFIG.autoUpdateConfig
        },
        priceConfig: {
          ...DEFAULT_HISTORY_REMOTE_CONFIG.priceConfig
        },
        remarkConfig: {
          ...DEFAULT_HISTORY_REMOTE_CONFIG.remarkConfig,
          keywordRules: DEFAULT_HISTORY_REMOTE_CONFIG.remarkConfig.keywordRules.map(rule => ({
            ...rule
          }))
        }
      }
    },
    async saveHistoryEntryToRemote(entry, options = {}) {
      const { silent = true, force = false } = options
      const payload = this.buildHistoryRemotePayload(entry)
      if (!payload) return null
      if (!force) {
        const existingConfig = await this.fetchSavedHistoryConfig(payload.resourceUrl)
        if (existingConfig && typeof existingConfig === 'object' && Object.keys(existingConfig).length > 0) {
          this.logHistoryDebug('saveHistoryEntryToRemote:skipExisting', {
            resourceUrl: payload.resourceUrl,
            albumId: payload.albumId
          })
          return existingConfig
        }
      }
      try {
        const rsp = await saveConfigApi(payload)
        if (!this.isRequestSuccess(rsp)) {
          throw new Error(this.getRequestMessage(rsp, '历史记录保存失败'))
        }
        this.logHistoryDebug('saveHistoryEntryToRemote:success', {
          resourceUrl: payload.resourceUrl,
          albumId: payload.albumId
        })
        return rsp
      } catch (error) {
        this.logHistoryDebug('saveHistoryEntryToRemote:error', {
          resourceUrl: payload.resourceUrl,
          albumId: payload.albumId,
          message: error && error.message ? error.message : error
        })
        if (!silent) {
          throw error
        }
        return null
      }
    },
    syncHistoryEntriesToRemote(entries = []) {
      const list = Array.isArray(entries) ? entries : []
      if (!this.userId || list.length === 0) return Promise.resolve(list)
      const tasks = list
        .map(item => this.normalizeHistoryEntry(item))
        .filter(item => item && item.resourceUrl && item.albumId)
        .map(item => this.saveHistoryEntryToRemote(item, {
          silent: true
        }))
      return Promise.all(tasks).then(() => list)
    },
    setPendingHistoryEntry(entry) {
      const normalized = this.normalizeHistoryEntry(entry)
      if (!normalized) return
      uni.setStorageSync(HISTORY_PENDING_KEY, normalized)
      this.logHistoryDebug('setPendingHistoryEntry', normalized)
    },
    consumePendingHistory() {
      const pendingRaw = uni.getStorageSync(HISTORY_PENDING_KEY)
      const pendingEntry = this.normalizeHistoryEntry(pendingRaw)
      this.logHistoryDebug('consumePendingHistory:raw', pendingRaw)
      if (!pendingEntry) return
      const localRaw = uni.getStorageSync(HISTORY_KEY)
      const localList = Array.isArray(localRaw) ? this.mergeHistoryEntries(localRaw) : []
      const merged = this.mergeHistoryEntries([pendingEntry, ...localList])
      this.persistHistory(merged)
      uni.removeStorageSync(HISTORY_PENDING_KEY)
      this.logHistoryDebug('consumePendingHistory:merged', {
        pendingEntry,
        localCount: localList.length,
        mergedCount: merged.length
      })
    },
    async fetchRemoteHistory() {
      this._historyLastFetchSucceeded = false
      if (!this.userId) return []
      try {
        const rsp = await queryUrlList(this.userId)
        if (!this.isRequestSuccess(rsp)) return []
        const remoteData = this.extractBusinessData(rsp)
        const remoteList = Array.isArray(remoteData)
            ? remoteData
            : Array.isArray(remoteData && remoteData.list)
                ? remoteData.list
                : []
        this.logHistoryDebug('fetchRemoteHistory', {
          userId: this.userId,
          remoteCount: remoteList.length,
          first: remoteList.length ? remoteList[0] : null
        })
        this._historyLastFetchSucceeded = true
        return this.mergeHistoryEntries(remoteList)
      } catch (error) {
        this.logHistoryDebug('fetchRemoteHistory:error', {
          message: error && error.message ? error.message : error
        })
        return []
      }
    },
    async refreshData() {
      await this.loadHistory({
        forceRemote: true
      })
    },
    applyHistorySnapshot(entries, options = {}) {
      const {
        ready = true,
        persist = true
      } = options
      const normalizedEntries = this.mergeHistoryEntries(entries)
      if (persist) {
        this.persistHistory(normalizedEntries)
      } else {
        this.history = normalizedEntries
      }
      this.historyReady = ready
      this.historyHasLoadedOnce = true
      return normalizedEntries
    },
    async hydrateHistoryInBackground(entries, requestId) {
      if (!Array.isArray(entries) || !entries.length) return
      if (!entries.some(item => this.needsHistoryProfileHydration(item))) {
        if (requestId === this.historyLoadSeq) {
          this.historyHydrating = false
        }
        return
      }

      this.historyHydrating = true
      try {
        const hydratedList = await this.hydrateHistoryEntries(entries)
        if (requestId !== this.historyLoadSeq) return
        this.persistHistory(hydratedList)
        this.syncHistoryEntriesToRemote(hydratedList)
        this.logHistoryDebug('hydrateHistoryInBackground:done', {
          count: hydratedList.length
        })
      } finally {
        if (requestId === this.historyLoadSeq) {
          this.historyHydrating = false
        }
      }
    },
    getHistorySyncStorageKey() {
      return this.userId ? `${HISTORY_SYNC_TS_KEY}_${this.userId}` : HISTORY_SYNC_TS_KEY
    },
    getLastHistorySyncAt() {
      const value = Number(uni.getStorageSync(this.getHistorySyncStorageKey()))
      return Number.isFinite(value) && value > 0 ? value : 0
    },
    setLastHistorySyncAt(timestamp = Date.now()) {
      uni.setStorageSync(this.getHistorySyncStorageKey(), timestamp)
    },
    shouldFetchRemoteHistory(options = {}) {
      const {
        forceRemote = false,
        hasLocalHistory = false
      } = options
      if (forceRemote) return true
      if (!this.userId) return false
      if (!hasLocalHistory) return true
      const lastSyncAt = this.getLastHistorySyncAt()
      if (!lastSyncAt) return true
      return Date.now() - lastSyncAt >= HISTORY_REMOTE_SYNC_INTERVAL
    },
    isMpWeixinPlatform() {
      // #ifdef MP-WEIXIN
      return true
      // #endif
      return false
    },
    async waitForInitialHistoryPaint(hasLocalHistory) {
      if (!hasLocalHistory || !this.isMpWeixinPlatform()) return
      await new Promise(resolve => this.$nextTick(resolve))
      await new Promise(resolve => setTimeout(resolve, 48))
    },
    async fetchAndApplyRemoteHistory(localList, requestId, options = {}) {
      const { blockRenderUntilHydrated = false } = options
      const remoteList = await this.fetchRemoteHistory()
      if (requestId !== this.historyLoadSeq) return
      const merged = remoteList.length
        ? this.mergeHistoryEntries([...localList, ...remoteList])
        : localList
      const mergedNeedsHydration = merged.some(item => this.needsHistoryProfileHydration(item))
      this.historyHydrating = mergedNeedsHydration
      if (blockRenderUntilHydrated && mergedNeedsHydration) {
        const hydratedList = await this.hydrateHistoryEntries(merged)
        if (requestId !== this.historyLoadSeq) return
        const finalList = this.applyHistorySnapshot(hydratedList, {
          ready: true,
          persist: true
        })
        if (this._historyLastFetchSucceeded) {
          this.setLastHistorySyncAt()
        }
        this.syncHistoryEntriesToRemote(finalList)
        this.historyHydrating = false
        this.logHistoryDebug('loadHistory:mergedHydrated', {
          localCount: localList.length,
          remoteCount: remoteList.length,
          mergedCount: finalList.length
        })
        return
      }
      const finalList = this.applyHistorySnapshot(merged, {
        ready: true,
        persist: true
      })
      if (this._historyLastFetchSucceeded) {
        this.setLastHistorySyncAt()
      }
      this.syncHistoryEntriesToRemote(finalList)
      this.logHistoryDebug('loadHistory:merged', {
        localCount: localList.length,
        remoteCount: remoteList.length,
        mergedCount: finalList.length
      })
      await this.hydrateHistoryInBackground(finalList, requestId)
    },
    async loadHistory(options = {}) {
      const {
        forceRemote = false
      } = options
      const requestId = ++this.historyLoadSeq
      const isFirstLoad = !this.historyHasLoadedOnce
      const localRaw = uni.getStorageSync(HISTORY_KEY)
      const localList = Array.isArray(localRaw) ? this.mergeHistoryEntries(localRaw) : []
      const hasLocalHistory = localList.length > 0
      const shouldHydrateLocal = hasLocalHistory && localList.some(item => this.needsHistoryProfileHydration(item))
      const shouldBlockInitialRender = isFirstLoad && shouldHydrateLocal
      this.historyHydrating = shouldHydrateLocal
      if (!this.historyHasLoadedOnce) {
        this.historyReady = hasLocalHistory && !shouldBlockInitialRender
      }
      this.logHistoryDebug('loadHistory:local', {
        localCount: localList.length,
        first: hasLocalHistory ? localList[0] : null
      })

      if (hasLocalHistory && !shouldBlockInitialRender) {
        this.applyHistorySnapshot(localList, {
          ready: true,
          persist: false
        })
      } else if (!this.historyHasLoadedOnce) {
        this.historyReady = false
      }

      const shouldFetchRemote = this.shouldFetchRemoteHistory({
        forceRemote,
        hasLocalHistory
      })
      try {
        await this.waitForInitialHistoryPaint(hasLocalHistory)
        if (shouldFetchRemote) {
          await this.fetchAndApplyRemoteHistory(localList, requestId, {
            blockRenderUntilHydrated: isFirstLoad
          })
        } else if (shouldBlockInitialRender) {
          const hydratedList = await this.hydrateHistoryEntries(localList)
          if (requestId !== this.historyLoadSeq) return
          this.applyHistorySnapshot(hydratedList, {
            ready: true,
            persist: true
          })
          this.historyHydrating = false
        } else {
          await this.hydrateHistoryInBackground(localList, requestId)
        }
      } finally {
        if (requestId === this.historyLoadSeq) {
          this.historyReady = true
          this.historyHasLoadedOnce = true
          if (!shouldHydrateLocal && !shouldFetchRemote) {
            this.historyHydrating = false
          }
        }
      }
    },
    toggleAgree() {
      this.agreedTerms = !this.agreedTerms
    },
    agreeAndClose() {
      this.agreedTerms = true
      this.showTermsModal = false
    },
    async openCreateSheet() {
            if (!this.allowFeatureEntry('materialSync')) return;
      // 会员拦截：新建搬家前校验当前页面权益（后端未配置该页面时直接放行）
      const vipOk = await this.$refs.vip_release.getconfig()
      if (!vipOk) return
      this.showCreateSheet = true
      this.agreedTerms = false
      this.resolveError = ''
    },
    closeCreateSheet() {
      if (this.resolving) return
      this.showCreateSheet = false
      this.agreedTerms = false
      this.resolveError = ''
    },
    getHistoryInitial(item) {
      const name = (item && item.storeName) ? String(item.storeName).trim() : ''
      return name ? name.slice(0, 1).toUpperCase() : '店'
    },
    async saveToHistory(entry) {
      const normalized = this.normalizeHistoryEntry(entry)
      if (!normalized) return
      const currentRaw = uni.getStorageSync(HISTORY_KEY)
      const currentList = Array.isArray(currentRaw) ? this.mergeHistoryEntries(currentRaw) : this.history
      const merged = this.mergeHistoryEntries([normalized, ...currentList])
      this.logHistoryDebug('saveToHistory', {
        normalized,
        currentCount: currentList.length,
        mergedCount: merged.length
      })
      this.persistHistory(merged)
      await this.saveHistoryEntryToRemote(normalized, {
        silent: false
      })
    },
    async deleteHistory(idx) {
      const item = this.history[idx]
      if (!item) return
      const list = [...this.history]
      list.splice(idx, 1)
      this.persistHistory(list)
      if (this.userId) {
        deleteConfigApi(this.userId, item.resourceUrl)
      }
    },
    clearAllHistory() {
      uni.showModal({
        title: '清空记录',
        content: '确认清空全部历史记录吗？',
        success: res => {
          if (!res.confirm) return
          if (this.userId) {
            deleteConfigApi(this.userId, '')
          }
          this.persistHistory([])
        }
      })
    },
    selectHistoryByIndex(idx) {
      const item = this.history[idx]
      if (!item) {
        this.logHistoryDebug('selectHistoryByIndex:missing', {
          idx,
          historyCount: this.history.length
        })
        return
      }
      this.selectHistory(item)
    },
    openHistoryMenuByIndex(idx) {
      const item = this.history[idx]
      if (!item) {
        this.logHistoryDebug('openHistoryMenuByIndex:missing', {
          idx,
          historyCount: this.history.length
        })
        return
      }
      this.openHistoryMenu(item, idx)
    },
    openHistoryMenu(item, idx) {
      uni.showActionSheet({
        itemList: ['立即选择', '复制链接', '删除记录'],
        success: res => {
          if (res.tapIndex === 0) {
            this.selectHistory(item)
          } else if (res.tapIndex === 1) {
            this.copyHistoryLink(item)
          } else if (res.tapIndex === 2) {
            this.deleteHistory(idx)
          }
        }
      })
    },
    copyHistoryLink(item) {
      const url = item && item.resourceUrl ? String(item.resourceUrl).trim() : ''
      if (!url) {
        uni.showToast({ title: '暂无链接', icon: 'none' })
        return
      }
      uni.setClipboardData({
        data: url,
        success: () => {
          uni.showToast({ title: '复制成功', icon: 'success' })
        },
        fail: () => {
          uni.showToast({ title: '复制失败', icon: 'none' })
        }
      })
    },
    async resolveStoreProfile(url) {
      this.logHistoryDebug('resolveStoreProfile:start', {
        url
      })
      const resolved = await resolveStoreInfo(url)
      const resolvedData = this.extractBusinessData(resolved)
      if (!this.isRequestSuccess(resolved) || !resolvedData) {
        this.logHistoryDebug('resolveStoreProfile:failed', {
          response: resolved
        })
        throw new Error(this.getRequestMessage(resolved, '相册网址解析失败'))
      }

      const albumId = resolvedData.albumId || resolvedData.storeId || resolvedData.id || resolvedData.album || ''
      const storeName = resolvedData.storeName || resolvedData.shopName || resolvedData.name || ''
      const storeAvatar = resolvedData.storeAvatar || resolvedData.avatar || resolvedData.avatarUrl || resolvedData.shopLogo || ''

      if (!albumId) {
        throw new Error('未获取到店铺信息')
      }

      return {
        albumId,
        resourceUrl: url,
        storeName: storeName || this.deriveStoreName(url),
        storeAvatar: this.normalizeImageUrl(storeAvatar)
      }
    },
    buildProductsTargetUrl(entry) {
      const timestamp = Date.now()
      return `/subpages/shop/moveProducts/move/products?albumId=${encodeURIComponent(entry.albumId)}&resourceUrl=${encodeURIComponent(entry.resourceUrl)}&_ts=${timestamp}`
    },
    navigateToProducts(entry) {
      this.logHistoryDebug('navigateToProducts', entry)
      this.setPendingHistoryEntry(entry)
      const targetUrl = this.buildProductsTargetUrl(entry)
      return new Promise((resolve, reject) => {
        uni.navigateTo({
          url: targetUrl,
          success: res => {
            this.logHistoryDebug('navigateToProducts:success', {
              entry,
              targetUrl
            })
            resolve(res)
          },
          fail: error => {
            this.logHistoryDebug('navigateToProducts:fail', {
              entry,
              targetUrl,
              message: error && error.errMsg ? error.errMsg : error
            })
            uni.showToast({
              title: '页面打开失败，请稍后重试',
              icon: 'none'
            })
            reject(error)
          }
        })
      })
    },
    async getHistoryNavigationEntry(item) {
      const normalized = this.normalizeHistoryEntry(item)
      if (!normalized || !normalized.resourceUrl) {
        throw new Error('相册网址无效')
      }
      if (normalized.albumId) {
        return normalized
      }

      const savedConfig = await this.fetchSavedHistoryConfig(normalized.resourceUrl)
      const savedEntry = this.normalizeHistoryEntry({
        ...normalized,
        ...(savedConfig || {})
      })
      if (savedEntry && savedEntry.albumId) {
        return savedEntry
      }

      return this.resolveStoreProfile(normalized.resourceUrl)
    },
    async selectHistory(item) {
      if (!item || this.resolving || this.navigating) return
      // 会员拦截：进入搬家流程前校验当前页面权益（后端未配置该页面时直接放行）
      const vipOk = await this.$refs.vip_release.getconfig()
      if (!vipOk) return
      this.resolving = true
      this.navigating = true
      this.resolveError = ''
      uni.showLoading({
        title: '正在进入...',
        mask: true
      })
      try {
        const resolvedEntry = await this.getHistoryNavigationEntry(item)
        await this.saveToHistory(resolvedEntry)
        await this.navigateToProducts(resolvedEntry)
      } catch (error) {
        this.resolveError = error.message || '链接解析失败'
        uni.showToast({
          title: this.resolveError,
          icon: 'none'
        })
      } finally {
        uni.hideLoading()
        this.resolving = false
        this.navigating = false
      }
    },
    async goToProducts() {
      const url = this.storeUrl.trim()
      if (!url || this.resolving || this.navigating) return
      if (!this.agreedTerms) {
        uni.showToast({
          title: '请先同意搬家功能使用协议',
          icon: 'none',
          duration: 2000
        })
        return
      }

      this.resolving = true
      this.navigating = true
      this.resolveError = ''

      try {
        const entry = await this.resolveStoreProfile(url)
        await this.saveToHistory(entry)
        this.showCreateSheet = false
        this.agreedTerms = false
        this.storeUrl = ''
        await this.navigateToProducts(entry)
      } catch (error) {
        this.resolveError = error.message || '网络请求失败，请检查后端服务'
      } finally {
        this.resolving = false
        this.navigating = false
      }
    }
  }
}
</script>

<style scoped>
.page-shell {
  min-height: 100vh;
  background: #f7f8fa;
}

.page-scroll {
  background: #f7f8fa;
}

.page {
  min-height: 100%;
  display: flex;
  padding: 24rpx 28rpx 180rpx;
  box-sizing: border-box;
  flex-direction: column;
}

.page-caption {
  display: block;
  width: 100%;
  text-align: center;
  font-size: 13px;
  line-height: 1.4;
  color: #a0a8b8;
  font-weight: 350;
  margin: 0 auto 12rpx;
}

.history-list {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}

.history-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  padding: 22rpx 8rpx 22rpx 12rpx;
  border-radius: 26rpx;
  background: #fff;
  box-shadow: 0 12rpx 28rpx rgba(15, 23, 42, 0.05);
}

.history-card-left {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 18rpx;
}

.history-avatar {
  width: 78rpx;
  height: 78rpx;
  border-radius: 24rpx;
  flex-shrink: 0;
  background: #eef2f7;
}

.history-avatar-placeholder {
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1bc98e 0%, #0fb872 100%);
}

.history-avatar-text {
  font-size: 28rpx;
  color: #fff;
  font-weight: 700;
}

.history-avatar-loading {
  position: relative;
  overflow: hidden;
}

.history-avatar-loading::after {
  content: '';
  position: absolute;
  inset: 0;
  transform: translateX(-100%);
  background: linear-gradient(90deg, rgba(255, 255, 255, 0) 0%, rgba(255, 255, 255, 0.65) 50%, rgba(255, 255, 255, 0) 100%);
  animation: history-loading-shimmer 1.2s infinite;
}

.history-meta {
  flex: 1;
  min-width: 0;
}

.history-name {
  display: block;
  font-size: 32rpx;
  line-height: 1.35;
  color: #1f2937;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.history-link {
  display: block;
  margin-top: 8rpx;
  font-size: 28rpx;
  line-height: 1.4;
  color: #8b94a7;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.history-last-move {
  display: inline-block;
  margin-top: 10rpx;
  padding: 4rpx 16rpx;
  font-size: 22rpx;
  line-height: 1.5;
  color: #0fb872;
  background: #eafaf3;
  border-radius: 999rpx;
}

.history-more {
  width: 42rpx;
  height: 42rpx;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
}

.history-more-dot {
  width: 6rpx;
  height: 6rpx;
  border-radius: 50%;
  background: #b7bfce;
}

.history-more-dot + .history-more-dot {
  margin-left: 5rpx;
}

.empty-card {
  //display: flex;
  //flex-direction: column;
  //align-items: center;
  //margin-top: 160rpx;
  //padding: 72rpx 44rpx 84rpx;
  //border-radius: 28rpx;
  //background: #fff;
  //box-shadow: 0 12rpx 28rpx rgba(15, 23, 42, 0.05);
  //height:100%;

  display: flex;
  flex-direction: column;
  align-items: center;
  padding-top: 35vh;
  padding-left: 44rpx;
  padding-right: 44rpx;
}

.empty-icon {
  //width: 116rpx;
  //height: 116rpx;
  //border-radius: 50%;
  //background: linear-gradient(135deg, #eef3ff 0%, #f6f7fb 100%);
  //display: flex;
  //align-items: center;
  //justify-content: center;
  //margin-bottom: 34rpx;
}

.empty-icon-emoji {
  //font-size: 56rpx;
  //line-height: 1;
}
.empty-title {
  display: block;
  font-size: 32rpx;
  color: #1f2937;
  font-weight: 600;
  text-align: center;
}

.empty-desc {
  display: block;
  margin-top: 16rpx;
  font-size: 26rpx;
  color: #9aa3b2;
  text-align: center;
}

.history-loading-card {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}

.history-loading-row {
  display: flex;
  align-items: center;
  gap: 18rpx;
  padding: 22rpx 12rpx;
  border-radius: 26rpx;
  background: #fff;
  box-shadow: 0 12rpx 28rpx rgba(15, 23, 42, 0.05);
}

.history-loading-avatar,
.history-loading-line {
  position: relative;
  overflow: hidden;
  background: #eef2f7;
}

.history-loading-avatar::after,
.history-loading-line::after {
  content: '';
  position: absolute;
  inset: 0;
  transform: translateX(-100%);
  background: linear-gradient(90deg, rgba(255, 255, 255, 0) 0%, rgba(255, 255, 255, 0.65) 50%, rgba(255, 255, 255, 0) 100%);
  animation: history-loading-shimmer 1.2s infinite;
}

.history-loading-avatar {
  width: 78rpx;
  height: 78rpx;
  border-radius: 24rpx;
  flex-shrink: 0;
}

.history-loading-meta {
  flex: 1;
  min-width: 0;
}

.history-loading-line {
  display: block;
  height: 24rpx;
  border-radius: 999rpx;
}

.history-loading-line + .history-loading-line {
  margin-top: 14rpx;
}

.history-loading-line-name {
  width: 42%;
}

.history-loading-line-link {
  width: 78%;
}

@keyframes history-loading-shimmer {
  100% {
    transform: translateX(100%);
  }
}

.bottom-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  padding: 18rpx 28rpx calc(28rpx + env(safe-area-inset-bottom));
  background: linear-gradient(180deg, rgba(247, 248, 250, 0) 0%, #f7f8fa 22%, #f7f8fa 100%);
}

.create-btn {
  width: 100%;
  height: 94rpx;
  border-radius: 20rpx;
  border: none;
  background: linear-gradient(135deg, #4f7eff 0%, #3f6df2 100%);
  color: #fff;
  font-size: 34rpx;
  font-weight: 700;
  box-shadow: 0 14rpx 30rpx rgba(79, 126, 255, 0.24);
}

.create-btn::after {
  border: none;
}

.create-btn[disabled] {
  opacity: 0.7;
}

.sheet-mask {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.36);
  display: flex;
  align-items: flex-end;
  z-index: 99;
}

.create-sheet {
  width: 100%;
  background: #fff;
  border-radius: 32rpx 32rpx 0 0;
  padding: 26rpx 28rpx calc(28rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
}

.sheet-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.sheet-title {
  font-size: 34rpx;
  color: #1f2937;
  font-weight: 700;
}

.sheet-close {
  font-size: 40rpx;
  line-height: 1;
  color: #a0a8b8;
  padding: 6rpx;
}

.sheet-body {
  margin-top: 28rpx;
}

.sheet-label {
  display: block;
  font-size: 28rpx;
  color: #4b5563;
  font-weight: 600;
  margin-bottom: 16rpx;
}

.sheet-input-wrap {
  display: flex;
  align-items: center;
  border-radius: 20rpx;
  background: #f3f5f8;
  padding: 0 20rpx;
}

.sheet-input {
  flex: 1;
  height: 92rpx;
  font-size: 28rpx;
  color: #1f2937;
}

.sheet-clear {
  font-size: 34rpx;
  color: #b3bac7;
  padding: 8rpx;
}

.sheet-tip {
  display: block;
  margin-top: 14rpx;
  font-size: 24rpx;
  line-height: 1.6;
  color: #8b94a7;
}

.sheet-footer {
  margin-top: 26rpx;
}

.submit-btn {
  width: 100%;
  height: 92rpx;
  border-radius: 20rpx;
  border: none;
  background: linear-gradient(135deg, #4f7eff 0%, #3f6df2 100%);
  color: #fff;
  font-size: 32rpx;
  font-weight: 700;
}

.submit-btn::after {
  border: none;
}

.submit-btn[disabled] {
  opacity: 0.6;
}

.terms-row {
  display: flex;
  align-items: center;
  margin-top: 22rpx;
}

.terms-checkbox {
  width: 36rpx;
  height: 36rpx;
  border-radius: 10rpx;
  border: 2rpx solid #d6dbe5;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-right: 12rpx;
}

.terms-checkbox-checked {
  background: #4f7eff;
  border-color: #4f7eff;
}

.terms-check-mark {
  font-size: 22rpx;
  color: #fff;
  font-weight: 700;
  line-height: 1;
}

.terms-text {
  font-size: 24rpx;
  color: #6b7280;
  flex-shrink: 0;
}

.terms-link {
  font-size: 24rpx;
  color: #4f7eff;
  margin-left: 6rpx;
}

.terms-modal-mask {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.6);
  display: flex;
  align-items: flex-end;
  justify-content: center;
  z-index: 120;
}

.terms-modal {
  width: 100%;
  background: #fff;
  border-radius: 32rpx 32rpx 0 0;
  height: 75vh;
  display: flex;
  flex-direction: column;
}

.terms-modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 32rpx 36rpx 24rpx;
  border-bottom: 1rpx solid #f0f0f0;
  flex-shrink: 0;
}

.terms-modal-title {
  font-size: 30rpx;
  font-weight: 700;
  color: #222;
  flex: 1;
  margin-right: 24rpx;
}

.terms-modal-close {
  font-size: 32rpx;
  color: #999;
  padding: 8rpx;
}

.terms-modal-body {
  height: 0;
  flex: 1;
  padding: 28rpx 36rpx;
  box-sizing: border-box;
}

.terms-item {
  display: block;
  font-size: 26rpx;
  color: #444;
  line-height: 1.8;
  margin-bottom: 24rpx;
}

.terms-modal-footer {
  padding: 24rpx 36rpx 40rpx;
  flex-shrink: 0;
}

.terms-agree-btn {
  width: 100%;
  height: 88rpx;
  background: #4f7eff;
  border-radius: 44rpx;
  font-size: 30rpx;
  font-weight: 600;
  color: #fff;
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
}

.terms-agree-btn::after {
  border: none;
}
</style>