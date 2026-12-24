<template>
  <view class="page" @tap="closeDropdown">
    <!-- 加载中 -->
    <view v-if="showPageLoading" class="loading-wrap">
      <view class="spinner"></view>
      <text class="loading-text" v-text="selectMsg"></text>
    </view>

    <!-- 加载失败 -->
    <view v-else-if="showPageError" class="error-wrap">
      <text class="error-icon">⚠️</text>
      <text class="error-text">{{ loadError }}</text>
      <button class="retry-btn" @tap="reloadProducts">重新加载</button>
    </view>

    <!-- 商品列表 -->
    <view v-else class="page-body">
      <!-- 顶部操作栏 -->
      <view class="toolbar">
        <view class="select-all" @tap="toggleSelectAll">
          <view :class="['checkbox', allSelected ? 'checked' : '']">
            <text v-if="allSelected" class="check-mark">✓</text>
          </view>
          <text class="select-label">全选</text>
        </view>
        <!-- 页面结构 index.wxml -->
        <view class="opr_buttons">
          <view class="opr_button" hover-class="opr_button_hover" @tap="moveTrigger('2')">
            <text class="opr_button_text">一键搬家</text>
          </view>
          <view class="opr_button" hover-class="opr_button_hover" @tap="moveTrigger('1')">
            <text class="opr_button_text">自动转图</text>
          </view>
        </view>
        <text class="count-text">已选 {{ selectedCount }} /
          <text ref="dropdownContainer" class="link-trigger"
                @tap.stop="allCountChange"> {{ products.length }} </text>件
        </text>
      </view>
      <view v-if="lastMoveTimeText" class="last-move-time-bar">
        <text class="last-move-time-icon">🕐</text>
        <text class="last-move-time-label">上次搬家</text>
        <text class="last-move-time-value">{{ lastMoveTimeText }}</text>
        <text class="last-move-time-badge">已完成</text>
      </view>
      <view class="uni-list" v-show="showDropdown" @tap.stop>
        <radio-group @change.stop="selectOption">
          <label class="uni-list-cell uni-list-cell-pd" v-for="item in countNumSelectList" :key="item.value" @tap.stop>
            <view>
              <radio :value="item.value" />
            </view>
            <view>{{item.showContent}}</view>
          </label>
        </radio-group>
      </view>
      <!-- 商品列表 -->
      <view v-show="!suspendProductListForDetailModal" class="product-list-shell">
        <!-- #17 本店已搬家标记提示条：仅当存在标记时显示 -->
        <view v-if="movedCount > 0" class="moved-banner">
          <text class="moved-banner-text">本店已有 {{ movedCount }} 件商品搬过家，已打标提醒避免重复搬</text>
          <text class="moved-banner-clear" @tap.stop="handleClearMovedProducts">清空标记</text>
        </view>

        <scroll-view class="product-list" :scroll-y="!loading" :scroll-top="productListScrollTopTarget" :lower-threshold="200" @scroll="handleProductListScroll" @touchstart="handleProductListTouchStart" @touchend="handleProductListScrollEnd" @touchcancel="handleProductListScrollEnd" @scrolltolower="handleProductListBottom(false)">
          <view class="scroll-content-inner" :style="{ minHeight: productListMinHeight ? productListMinHeight + 'px' : '' }">
            <view class="content-panel">
              <view class="shop-summary-card">
                <image class="shop-summary-avatar" :src="shopDisplayAvatar" mode="aspectFill" />
                <view class="shop-summary-main">
                  <view class="shop-summary-top">
                    <text class="shop-summary-name">{{ shopDisplayName }}</text>
                  </view>
                  <!--              <text class="shop-summary-subtitle">上新与库存信息已同步到当前列表</text>-->
                </view>
              </view>

              <view class="stats-board">
                <view class="stats-item">
                  <text class="stats-value">{{ newArrivalCount }}</text>
                  <text class="stats-label">上新</text>
                </view>
                <view class="stats-divider"></view>
                <view class="stats-item">
                  <text class="stats-value">{{ totalProductCount }}</text>
                  <text class="stats-label">总数</text>
                </view>
              </view>

              <view class="content-tabs-row">
                <view class="content-tabs">
                  <view :class="['content-tab', contentTab === 'all' ? 'content-tab-active' : '']"
                        @tap="switchContentTab('all')">全部</view>
                  <view :class="['content-tab', contentTab === 'latest' ? 'content-tab-active' : '']"
                        @tap="switchContentTab('latest')">上新</view>
                </view>
                <!--						<text class="content-filter-link" @tap="openTagFilter">{{ activeTagFilter ? filterBtnLabel : '筛选' }}</text>-->
              </view>

            </view>

            <view id="searchAnchor" class="search-anchor-wrap">
              <view class="search-row">
                <view class="search-box">
                  <text class="search-icon">🔍</text>
                  <input class="search-input" :value="searchInputKeyword || ''" @input="handleSearchInput"
                         @confirm.stop="applySearchKeyword" placeholder="请输入要查询的内容" confirm-type="search" />
                </view>
                <view class="search-action-group">
                  <view class="search-action-btn" @tap.stop="applySearchKeyword">
                    <text class="search-action-text">搜索</text>
                  </view>
                  <view class="search-action-btn search-action-btn-secondary" @tap.stop="openSearchPanel">
                    <text class="search-action-text search-action-text-secondary">筛选</text>
                  </view>
                </view>
              </view>
            </view>

            <view class="filter-panel">
              <view v-if="activeTagFilter || hasSearchDateRange || hasMigratedFilter" class="active-filter-row">
                <view v-if="activeTagFilter" class="active-filter-chip" @tap.stop="openTagFilter">
                  <text class="active-filter-chip-text">分类：{{ filterBtnLabel }}</text>
                  <text class="active-filter-chip-close" @tap.stop="removeTagFilter">✕</text>
                </view>
                <view v-if="hasSearchDateRange" class="active-filter-chip" @tap.stop="openSearchPanel">
                  <text class="active-filter-chip-text">时间：{{ searchDateRangeLabel }}</text>
                  <text class="active-filter-chip-close" @tap.stop="removeDateRangeFilter">✕</text>
                </view>
                <view v-if="hasMigratedFilter" class="active-filter-chip" @tap.stop="openSearchPanel">
                  <text class="active-filter-chip-text">搬家：{{ migratedFilterLabel }}</text>
                  <text class="active-filter-chip-close" @tap.stop="removeMigratedFilter">✕</text>
                </view>
              </view>
            </view>


            <view v-if="products.length > 0 && loadError && !loading && !searchLoadingAll" class="list-section-state-card list-section-state-card-error">
              <text class="error-text">{{ loadError }}</text>
            </view>
            <view v-if="showListSectionLoading" class="list-section-state">
              <view class="list-section-state-card">
                <view class="spinner"></view>
                <text class="loading-text" v-text="selectMsg"></text>
              </view>
            </view>
            <view v-else-if="showListSectionError" class="list-section-state">
              <view class="list-section-state-card list-section-state-card-error">
                <text class="error-icon">⚠️</text>
                <text class="error-text">{{ loadError }}</text>
                <button class="retry-btn" @tap="reloadProducts">重新加载</button>
              </view>
            </view>
            <view v-else>
              <view v-if="isListEmptyState" class="empty-result">
                <text class="empty-result-title">{{ emptyResultTitle }}</text>
                <text class="empty-result-desc">{{ emptyResultDesc }}</text>
                <button v-if="hasActiveQueryConditions" class="empty-result-btn" @tap.stop="clearSearchConditions">
                  清空搜索条件
                </button>
              </view>

              <view v-for="(group, gIdx) in groupedByDate" :key="group.date">
                <!-- 日期分割线（第一组不显示） -->
                <view v-if="gIdx > 0" class="date-divider">
                  <view class="date-divider-line"></view>
                  <text class="date-divider-text">{{ group.date }}</text>
                  <view class="date-divider-line"></view>
                </view>

                <!-- 日期吸顶标题 -->
                <view :class="['date-header', 'date-header-clickable']"
                      @tap="toggleDateGroup(group.date)">
                  <view class="date-header-top">
                    <text class="date-header-text">{{ group.date }}</text>
                    <view :class="['date-header-arrow', isDateGroupCollapsed(group.date) ? '' : 'date-header-arrow-expanded']"></view>
                  </view>
                </view>

                <!-- 该日期下的商品 -->
                <template v-show="!isDateGroupCollapsed(group.date)">
                  <view v-for="product in group.items" :key="product.id" :class="'product-card' + (!isDateGroupCollapsed(group.date)? '':' product-card-display')"
                        @touchstart="queueDetailPreviewWarmup(product)"
                        @mouseenter="queueDetailPreviewWarmup(product, { delay: 40 })"
                        @mousedown="queueDetailPreviewWarmup(product, { immediate: true })"
                        @tap="handleProductCardTap(product)">
                    <view v-for="_sel in [isSelected(product.id)]" :key="'sel-' + product.id"
                          :class="['checkbox', _sel ? 'checked' : '']" @tap.stop="toggleSelect(product)">
                      <text class="check-mark">✓</text>
                    </view>

                    <view class="product-body">
                      <!-- 商品信息 -->
                      <view class="product-info">
                        <text class="product-title">{{ formatProductCardTitle(product) }}</text>
                        <view class="product-meta">
                          <text v-if="product._timeText" class="product-time">{{ product._timeText }}</text>
                          <text v-if="product.imgs && product.imgs.length > 1" class="img-count">
                            {{ product.imgs.length }}图
                          </text>
                          <text v-if="product.videoUrl" class="img-count">视频</text>
                        </view>
                        <view class="product-footer">
                          <text v-if="product._priceText" class="product-price">
                            {{ formatProductPrice(product._priceText) }}
                          </text>

                          <text v-if="getProductInventoryText(product)" class="product-inventory">
                            库存：{{ getProductInventoryText(product) }}
                          </text>
                        </view>
                      </view>
                    </view>


                    <view v-if="product.videoUrl || getProductCardImages(product).length > 0" class="product-gallery">
                      <view v-if="product.videoUrl" class="product-gallery-item">
                        <video v-if="playingVideoId === product.id && !showProductDetailModal" :src="product.videoUrl"
                               :poster="product.imgs && product.imgs[0]" class="product-gallery-image" :controls="true"
                               :autoplay="true" :show-fullscreen-btn="false" :show-play-btn="true"
                               object-fit="cover" @tap.stop />
                        <template v-else>
                          <image v-if="product.imgs && product.imgs.length > 0" :src="product.imgs[0]"
                                 class="product-gallery-image" mode="aspectFill" :lazy-load="true" />
                          <view class="play-btn" @tap.stop="playProductVideo(product)">
                            <view class="play-triangle"></view>
                          </view>
                        </template>
                        <view v-if="playingVideoId !== product.id" class="video-badge">
                          <text class="video-badge-text">视频</text>
                        </view>
                      </view>
                      <template v-else>
                        <view v-for="(imageUrl, imageIndex) in getProductCardImages(product)"
                              :key="`${product.id}-image-${imageIndex}`" class="product-gallery-item"
                              @tap.stop="handleProductCardImageTap(product, imageIndex)">
                          <image :src="imageUrl" class="product-gallery-image" mode="aspectFill" :lazy-load="true" />
                          <text v-if="imageIndex === 4 && product.imgs.length > 5" class="product-gallery-more">
                            +{{ product.imgs.length - 4 }}
                          </text>
                        </view>
                      </template>
                    </view>

                    <view v-if="product._hasAttr" class="product-attr-box" @tap.stop="toggleProductAttribute(product)">
                      <view class="product-attr-header">
                        <text class="product-attr-label">商品属性</text>
                        <view :class="['product-attr-arrow', isProductAttributeExpanded(product) ? 'product-attr-arrow-expanded' : '']"></view>

                        <!-- #17 本地已搬家标记角标 -->
                        <view v-if="product._movedAt || product.syncTime" class="moved-badge" @tap.stop>
                          <text class="moved-badge-text">已搬家</text>
                        </view>
                      </view>
                      <view v-if="isProductAttributeExpanded(product)" class="product-attr-content">
                        <view v-if="product._attrItems.length" class="product-attr-tags-wrap">
                          <text v-for="(item, attrIdx) in product._attrItems" :key="`${product.id || 'product'}-attr-${attrIdx}`" class="product-attr-tag">
                            {{ item }}
                          </text>
                        </view>
                        <view v-if="product._skuItems.length" class="product-attr-spec-row">
                          <text class="product-attr-spec-label">规格：</text>
                          <view class="product-attr-spec-values">
                            <template v-for="(item, skuIdx) in product._skuItems">
                              <text v-if="skuIdx > 0" :key="`${product.id || 'product'}-sku-sep-${skuIdx}`" class="product-attr-spec-separator">|</text>
                              <text :key="`${product.id || 'product'}-sku-${skuIdx}`" class="product-attr-spec-tag">
                                {{ item }}
                              </text>
                            </template>
                          </view>
                        </view>
                      </view>
                    </view>
                  </view>
                </template>
              </view>
            </view>

            <!-- 底部状态 -->
            <view :class="['load-more-wrap', searchLoadingAll ? 'load-more-wrap-searching' : '']"
                  v-if="products.length > 0 || isLoadMore || loadMoreError">
              <view v-if="searchLoadingAll" class="search-progress-wrap">
                <text class="search-progress-text">{{ selectMsg }}</text>
              </view>

              <view v-else-if="loadingMore || loading" class="load-more-loading">
                <u-loading mode="circle" size="24" color="#999"></u-loading>
                <text class="load-more-loading-text">加载更多...</text>
              </view>

              <view v-else-if="loadMoreError" class="load-more-loading" @tap.stop="retryLoadMore">
                <text class="error-text">{{ loadMoreError }}，点击重试</text>
              </view>

              <text v-else-if="!isLoadMore" class="no-more-text">— 没有更多了，当前已展示 {{ currentListTotal }} 件商品 —</text>

              <view v-else class="load-more-loading" @tap.stop="retryLoadMore">
                <text class="load-more-hint-text">{{ paginationNeedsContinue ? '本页暂无匹配商品，上拉或点击继续加载' : '上拉或点击加载更多' }}</text>
              </view>
            </view>

            <view v-show="bottomSpacerHeight > 0" :style="{ height: bottomSpacerHeight + 'px' }"></view>
            <!-- 底部占位（给底部操作栏留空间） -->
            <view :class="['bottom-placeholder', searchLoadingAll ? 'bottom-placeholder-searching' : '']"></view>
          </view>
        </scroll-view>
      </view>

      <!-- 底部操作栏 -->
      <view v-show="!suspendProductListForDetailModal" class="bottom-bar">
        <button :class="['filter-btn', activeTagFilter ? 'filter-btn-active' : '']" @tap.stop="openTagFilter">
          <text class="filter-btn-icon">≡</text>
          <text class="filter-btn-text">{{ filterBtnLabel }}</text>
        </button>
        <view class="bottom-info">
          <text class="bottom-count">已选 {{ selectedCount }} 件</text>

          <text v-if="bottomMoveStatusText" class="bottom-move-status" @tap.stop="showProgress = true">{{ bottomMoveStatusText }}</text>
        </view>

        <button class="start-btn" :disabled="selectedCount === 0 || moving" @tap="openSettings(true)">
          {{ !moving ? '开始搬家' : moveStatus === 'connecting' ? '连接中...' : moveStatus === 'submitting' ? '提交中...' : moveStatus === 'waiting' ? '排队中' : '搬运中...' }}
        </button>
      </view>
    </view>

    <ProductDetailModal
        ref="productDetailModal"
        :visible="showProductDetailModal"
        :detail-preview-url="detailPreviewUrl"
        :detail-preview-loading="detailPreviewLoading"
        :detail-preview-error="detailPreviewError"
        :detail-iframe-style="detailIframeStyle"
        :detail-preview-product="detailPreviewProduct"
        :shop-display-avatar="shopDisplayAvatar"
        :shop-display-name="shopDisplayName"
        :detail-preview-time-text="detailPreviewTimeText"
        :detail-preview-title="detailPreviewTitle"
        :detail-preview-description="detailPreviewDescription"
        :detail-preview-resolved-images="detailPreviewResolvedImages"
        :detail-preview-remote-loading="detailPreviewRemoteLoading"
        :detail-preview-remote-error="detailPreviewRemoteError"
        @close="closeProductDetailModal"
        @frame-load="handleDetailFrameLoad"
        @frame-error="handleDetailFrameError"
        @preview-image="previewDetailImages"
    />
    <SearchPanelModal
        :visible="showSearchPanel"
        :search-panel-form="searchPanelForm"
        :search-shortcut-options="searchShortcutOptions"
        @close="closeSearchPanel"
        @change-date="onSearchDateChange"
        @change-migrated="onSearchMigratedChange"
        @shortcut="applySearchShortcut"
        @reset="resetSearchPanel"
        @confirm="confirmSearchPanel"
    />
    <TagFilterModal
        :visible="showTagFilter"
        :tags-loading="tagsLoading"
        :active-tag-filter="activeTagFilter"
        :resolved-groups="resolvedGroups"
        :ungrouped-tags="ungroupedTags"
        @close="closeTagFilter"
        @select="selectTagFilter"
    />
    <CategoryPickerModal
        :visible="showCategoryPicker"
        :category-search-query="categorySearchQuery"
        :filtered-custom-categories="filteredCustomCategories"
        :picker-selected-ids="pickerSelectedIds"
        :picker-selected-count="pickerSelected.length"
        @search-change="updateCategorySearchQuery"
        @pick="handleCategoryPick"
        @cancel="cancelCategoryPicker"
        @confirm="confirmCategoryPicker"
    />
    <MoveSettingsModal
        :visible="showSettings"
        :settings-title="isMove ? '搬家设置' : (settingType === '1' ? '自动转图设置' : '一键搬家设置')"
        :settings-tab="settingsTab"
        :category-mode="categoryMode"
        :custom-categories-loading="customCategoriesLoading"
        :selected-custom-categories="selectedCustomCategories"
        :price-modes="priceModes"
        :change-types="changeTypes"
        :price-config="priceConfig"
        :price-value-str="priceValueStr"
        :multi-price-unit="multiPriceUnit"
        :multi-prices="multiPrices"
        :remove-decimal="removeDecimal"
        :remove-text-price="removeTextPrice"
        :remove-price="removePrice"
        :copy-modes="copyModes"
        :copy-config="copyConfig"
        :is-move="isMove"
        :setting-type="settingType"
        :selected-count="selectedCount"
        :is-auto-move="isAutoMove"
        :auto-move-stopping="stopAutoMoveFlg"
        :auto-update-config-list="autoUpdateConfigList"
        :auto-update-config="autoUpdateConfig"
        :has-one-key-task="hasOneKeyTask"
        :one-key-cancel-disabled="oneKeyCancelDisabled"
        :one-key-cancel-text="oneKeyCancelText"
        :one-key-cancel-visible="oneKeyCancelVisible"
        :one-key-status-text="oneKeyStatusText"
        :one-key-status-details="oneKeyStatusDetails"
        :one-key-submit-disabled="oneKeySubmitDisabled"
        :one-key-action-text="oneKeyActionText"
        @save-config="saveConfig"
        @close="closeSettings"
        @update-settings-tab="updateSettingsTab"
        @change-category-mode="onCategoryModeChange"
        @open-category-picker="openCategoryPicker"
        @set-price-mode="setPriceMode"
        @set-price-change-type="setPriceChangeType"
        @set-price-direction="setPriceDirection"
        @update-price-value-str="updatePriceValueStr"
        @update-multi-price-unit="updateMultiPriceUnit"
        @set-mp-dir="setMpDir"
        @update-multi-price-value="updateMultiPriceValue"
        @toggle-remove-decimal="changeRemoveDecimal"
        @toggle-remove-text-price="changeRemoveTextPrice"
        @toggle-remove-price="changeRemovePrice"
        :desc-price-shield="descPriceShield"
        :desc-price-extract="descPriceExtract"
        :hide-contact="hideContact"
        :hide-contact-image="hideContactImage"
        :custom-inventory="customInventory"
        :zero-inventory="zeroInventory"
        @toggle-desc-price-shield="changeDescPriceShield"
        @toggle-desc-price-extract="changeDescPriceExtract"
        @toggle-hide-contact="changeHideContact"
        @toggle-hide-contact-image="changeHideContactImage"
        @toggle-inventory-fetch="changeInventoryFetch"
        @update-custom-inventory="updateCustomInventory"
        @update-zero-inventory="updateZeroInventory"
        @update-copy-config="updateCopyConfig"
        @confirm-move="confirmMove"
        @change-auto-move="changeAutoMove"
        @toggle-auto-update-field="toggleAutoUpdateField"
        @stop-one-key="stopMove"
        @submit-one-key="submitOneKeyMove"
        :single-last-move-time-text="lastMoveTimeText"
        :last-move-time-text="lastOneKeyMoveTimeText"
    />

    <MoveProgressModal
        :visible="showProgress"
        :move-status="moveStatus"
        :progress-message="progressMessage"
        :queue-position="singleMoveQueuePosition"
        :progress-current="progressCurrent"
        :progress-total="progressTotal"
        :move-success-count="moveSuccessCount"
        :moved-products="movedProducts"
        :all-selected="allSelected"
        :get-product-time-text="getProductTimeText"
        :get-product-price-text="getProductPriceText"
        :format-product-price="formatProductPrice"
        :get-product-attribute-items="getProductAttributeItems"
        @done="goToMoved"
        @go-album="goToAlbum"
        @continue="goToMoved"
        @retry="closeProgress"
    />

    <!-- 云空间不足时用它弹 VIP 弹窗（见 utils/storageQuotaPrompt.js） -->
    <VipRelease ref="vip_release" />
  </view>
</template>

<script>
import {
  getProducts,
  getTags,
  getCategoryTree,
  startMove as apiStartMove,
  getSingleMovePromptConfig,
  oneKeyMove,
  queryTask,
  autoMove,
  stopTask,
  saveConfigApi,
  queryConfigApi,
  queryLatestCompletedTask,
  querySingleMoveLastDone,
  getWsBaseUrl,
  getMoveNotificationTemplate
} from '@/api/moveProducts.js'
import {
  getWebSocketService
} from '@/utils/websocket.js'
import {
  uploadUrl
} from '@/utils/BaseUrl'
import {
  getDisplayPriceText,
  parseFirstNumber
} from '@/utils/price.js'
import {
  parseSpec
} from '@/utils/validate.js'
import { getMovedMarksRevision } from '@/utils/movedProductMarks.js'
import {
  createAutoUpdateConfigList,
  createChangeTypes,
  createCopyModes,
  createCountNumSelectList,
  createDefaultAutoUpdateConfig,
  createDefaultCopyConfig,
  createDefaultMultiPrices,
  createDefaultPriceConfig,
  createPriceModes,
  createSearchDateRange,
  createSearchShortcutOptions
} from './movePageConstants.js'
import {
  extractOneKeyTaskProgressInfo,
  extractTaskLimitInfo,
  getNumericFieldEntry,
  getNumericFieldValue,
  getOneKeyDisplayStatus,
  getOneKeyTaskStateInfo,
  getOneKeyTaskStatusLabel,
  getTextFieldValue,
  isCanonicalOneKeyStatus,
  normalizeOneKeyTaskStatus
} from './oneKeyTaskUtils.js'
import ProductDetailModal from './components/ProductDetailModal.vue'
import SearchPanelModal from './components/SearchPanelModal.vue'
import TagFilterModal from './components/TagFilterModal.vue'
import CategoryPickerModal from './components/CategoryPickerModal.vue'
import MoveSettingsModal from './components/MoveSettingsModal.vue'
import MoveProgressModal from './components/MoveProgressModal.vue'
import VipRelease from '@/components/Vip/release'
import { promptStorageFull } from '@/utils/storageQuotaPrompt.js'

export default {
  components: {
    ProductDetailModal,
    SearchPanelModal,
    TagFilterModal,
    CategoryPickerModal,
    MoveSettingsModal,
    MoveProgressModal,
    VipRelease
  },
  data() {
    return {
      albumId: '',
      resourceUrl: '',
      userId: null,
      userInfo: {},
      sourceShopInfo: {
        name: '',
        avatar: '',
        userId: '',
        shopLink: ''
      },
      sourceShopStats: {
        newArrivalCount: null,
        totalProductCount: null,
        currentListTotal: 0,
        currentListType: 'all',
        currentListTypeLabel: ''
      },
      sourceShopStatsLoaded: false,
      hasLoadedProductsOnce: false,
      selectMsg: '',
      countLoading: false,
      searchInputKeyword: '',
      searchKeyword: '',
      searchResultsScrollTop: 0,
      contentTabsScrollThreshold: 0,
      contentTabsThresholdReady: false,
      productListScrollTopTarget: 0,
      productListViewportHeight: 0,
      showSearchPanel: false,
      searchLoadingAll: false,
      searchPanelForm: createSearchDateRange(),
      searchFilters: createSearchDateRange(),
      searchShortcutOptions: createSearchShortcutOptions(),
      contentTab: 'all',
      collapsedDateGroups: {},
      // ---------- 商品数据 ----------
      playingVideoId: null,
      suspendProductListForDetailModal: false,
      showProductDetailModal: false,
      detailPreviewProduct: null,
      detailPreviewUrl: '',
      detailPreviewLoading: false,
      detailPreviewError: '',
      detailPreviewFrameHeight: 0,
      detailPreviewCache: {},
      detailPreviewRemoteImages: [],
      detailPreviewRemoteLoading: false,
      detailPreviewRemoteError: '',
      productAttributeExpandedMap: {},
      products: [],
      selectedIds: {}, // { [id]: true } Vue2 响应式对象代替 Set
      _selectedIds: {},
      // #17 本地已搬家标记：{ [productKey]: { id, movedAt } }，按源店铺 albumId 持久化到本地
      movedMap: {},
      selectAllMode: 'none',
      _selectionVersion: 0,
      _selectedCount: 0,
      renderLimit: 100,
      bottomSpacerHeight: 0,
      loading: false,
      loadingMore: false,
      loadMoreError: '',
      paginationNeedsContinue: false,
      page: 1,
      loadError: '',
      moving: false,
      nextCursor: null,
      isLoadMore: false,

      // ---------- 分类筛选 ----------
      showTagFilter: false,
      activeTagFilter: null, // { tagId, tagName } 或 null 表示全部

      // ---------- 设置弹窗 ----------
      showSettings: false,
      showCategoryPicker: false,
      settingsTab: 'category',
      tags: [],
      groups: [],
      tagsLoading: false,
      selectedTag: null,
      // 分类模式：productOnly / custom / copyFriend / copyFriendLevel
      categoryMode: 'productOnly',
      customCategories: [],
      customCategoriesLoading: false,
      selectedCustomCategory: null,
      selectedCustomCategories: [],
      pickerSelected: [],
      categorySearchQuery: '',
      countNumSelectList: createCountNumSelectList(),
      showDropdown: false,
      selectedLabel: '',
      priceModes: createPriceModes(),
      changeTypes: createChangeTypes(),
      priceConfig: createDefaultPriceConfig(),
      priceValueStr: '',

      multiPriceUnit: 'amount',
      multiPrices: createDefaultMultiPrices(),
      removeDecimal: false,
      removeTextPrice: false,
      removePrice: false,
      // #20 描述价格屏蔽 / 描述价格提取
      descPriceShield: false,
      descPriceExtract: false,
      // #16 屏蔽联系方式 / 屏蔽联系图片
      hideContact: false,
      hideContactImage: false,
      // #21 自定义库存数量（空字符串 = 不启用）
      customInventory: '',
      zeroInventory: '',
      copyModes: createCopyModes(),
      copyConfig: createDefaultCopyConfig(),

      // ---------- 进度弹窗 ----------
      showProgress: false,
      moveStatus: '',
      singleMoveQueuePosition: null,
      progressMessage: '',
      progressCurrent: 0,
      progressTotal: 0,
      currentProduct: null,
      progressLogs: [],
      logScrollTop: 0,
      movedProducts: [],
      moveSuccessCount: 0,
      isMove: false,
      hasOneKeyTask: false,
      stopOneKeyTaskFlg: false,
      stopAutoMoveFlg: false,
      oneKeySubmitting: false,
      oneKeyDailyLimitReached: false,
      progress: '',
      queueStatus: '', // waiting=排队中 / running=执行中
      queuePosition: 0, // 排队位置（0=正在执行）
      estimatedWaitSeconds: 0, // 预估等待秒数
      settingType: '0', //0 普通搬家 2 一键搬家 1 自动搬家
      peopleAhead: 0,
      isAutoMove: false,
      autoUpdateConfigList: createAutoUpdateConfigList(),
      autoUpdateConfig: createDefaultAutoUpdateConfig(),
      configDraftVersion: 0,
      configPersistedVersion: 0,
      savedConfigLoaded: false,
      savedConfigLoading: false,
      configSaveQueue: Promise.resolve(),
      hasShownOnce: false,
      taskStatusLoaded: false,
      taskLimitReached: false,
      taskLimitMessage: '',
      maxParallelTasks: 0,
      currentRunningTasks: 0,
      taskId: '',
      taskStatus: '',
      isExecuting: false,
      isMoving: false,
      canStartMove: true,
      moveButtonDisabled: false,
      cancelStatus: 'none',
      cancelAccepted: false,
      cooldownSeconds: 0,
      taskProgressText: '',
      taskProgressCurrent: 0,
      taskProgressTotal: 0,
      taskProgressPercent: 0,
      finishedCount: 0,
      moveProductCount: 0,
      taskStatusChecking: false,
      oneKeyTaskInfo: {},
      lastTaskTerminalSignature: '',
      lastMoveTimeText: '',
      lastOneKeyMoveTimeText: ''
    }
  },

  computed: {
    bottomMoveStatusText() {
      if (this.moveStatus === 'connecting') return '连接中，尚未提交'
      if (this.moveStatus === 'submitting') return '提交中，尚未开始'
      if (this.moveStatus === 'connectionError') return '连接失败，未提交'
      if (this.moveStatus === 'waiting') return this.singleMoveQueuePosition > 0 ? `排队中，当前第 ${this.singleMoveQueuePosition} 位` : '排队中，等待调度'
      const current = Math.max(0, Number(this.progressCurrent) || 0)
      const total = Math.max(0, Number(this.progressTotal) || 0)
      if (this.moveStatus === 'progress') return `已处理 ${current} / ${total} 件`
      if (this.moveStatus === 'error') return `搬家失败，已处理 ${current} / ${total} 件`
      if (this.moveStatus === 'success') {
        return `已搬完 ${Math.max(0, Number(this.moveSuccessCount) || 0)} / ${total} 件`
      }
      return ''
    },
    shopDisplayName() {
      const sourceShopInfo = this.sourceShopInfo || {}
      const userInfo = this.userInfo || {}
      return sourceShopInfo.name || userInfo.shopName || userInfo.nickname || userInfo.userName || '我的店铺'
    },
    shopDisplayAvatar() {
      const sourceShopInfo = this.sourceShopInfo || {}
      const userInfo = this.userInfo || {}
      return this.normalizeImageUrl(sourceShopInfo.avatar) ||
          this.normalizeImageUrl(userInfo.userAvatar || userInfo.avatarUrl || userInfo.avatar || userInfo.avatarName) ||
          'https://foruda.gitee.com/avatar/1712499563041832938/964290_cjlgb_1712499563.png'
    },
    totalProductCount() {
      const total = this.getValidSourceCount(this.sourceShopStats.totalProductCount)
      return total === null ? '暂未取得' : total
    },
    currentListTotal() {
      return this.products.length
    },
    currentListType() {
      return this.sourceShopStats.currentListType || (this.contentTab === 'latest' ? 'new' : 'all')
    },
    currentListTypeLabel() {
      return this.sourceShopStats.currentListTypeLabel || this.getProductListTypeLabel(this.currentListType)
    },
    oneKeyTaskActive() {
      return !!(this.hasOneKeyTask || this.isMoving || this.isExecuting)
    },
    newArrivalCount() {
      const total = this.getValidSourceCount(this.sourceShopStats.newArrivalCount)
      return total === null ? '暂未取得' : total
    },
    hasSearchDateRange() {
      return !!(this.searchFilters.startDate || this.searchFilters.endDate)
    },
    hasMigratedFilter() {
      return !!((this.searchFilters && this.searchFilters.migratedOnly) || '')
    },
    hasActiveQueryConditions() {
      return !!((this.searchKeyword || '').trim() || this.activeTagFilter || this.hasSearchDateRange || this.hasMigratedFilter)
    },
    productListMinHeight() {
      // 等待搜索和空结果时也留出滚动距离，避免容器把搜索位置钳回顶部。
      return this.searchResultsScrollTop > 0
          ? (Number(this.productListViewportHeight) || 0) + this.searchResultsScrollTop
          : 0
    },
    showPageLoading() {
      return this.countLoading || (this.loading && !this.searchLoadingAll && !this.hasLoadedProductsOnce)
    },
    showPageError() {
      return !!(this.loadError && !this.isListEmptyState && !this.hasLoadedProductsOnce)
    },
    showListSectionLoading() {
      return (this.loading || this.searchLoadingAll) && this.hasLoadedProductsOnce && this.products.length === 0
    },
    showListSectionError() {
      return !!(this.loadError && !this.isListEmptyState && this.hasLoadedProductsOnce && !this.loading && this.products.length === 0)
    },
    isListEmptyState() {
      if (this.searchLoadingAll || this.loadingMore || this.isLoadMore) return false
      return this.loadError === '暂无商品数据' || (!this.loadError && !this.loading && this.filteredProducts.length === 0)
    },
    emptyResultTitle() {
      return this.loadError === '暂无商品数据' ? '暂无商品数据' : '暂无符合条件的商品'
    },
    emptyResultDesc() {
      return this.hasActiveQueryConditions ? '可清空当前搜索条件后重新查询' : '当前商品列表暂时没有可展示的数据'
    },
    detailIframeStyle() {
      const cropTop = 56
      if (this.detailPreviewFrameHeight > 0) {
        return {
          height: `${this.detailPreviewFrameHeight + cropTop}px`,
          marginTop: `-${cropTop}px`
        }
      }
      return {
        height: `calc(100% + ${cropTop}px)`,
        marginTop: `-${cropTop}px`
      }
    },
    detailPreviewTitle() {
      if (!this.detailPreviewProduct) return '商品详情'
      const title = this.extractDisplayText(this.detailPreviewProduct.title)
      return title || '商品详情'
    },
    detailPreviewDescription() {
      if (!this.detailPreviewProduct) return ''
      return this.extractDisplayText(
          this.detailPreviewProduct.description ||
          this.detailPreviewProduct.remark ||
          this.detailPreviewProduct.content ||
          this.getProductAttributeText(this.detailPreviewProduct) ||
          this.detailPreviewProduct.title
      )
    },
    detailPreviewTimeText() {
      if (!this.detailPreviewProduct) return ''
      return this.getProductTimeText(this.detailPreviewProduct)
    },
    detailPreviewResolvedImages() {
      const product = this.detailPreviewProduct || {}
      const sources = []
      const pushSource = value => {
            if (value === undefined || value === null) return
            if (Array.isArray(value)) {
              value.forEach(item => pushSource(item))
              return
            }
            const text = this.extractDisplayText(value)
            if (!text) return
            const url = this.normalizeImageUrl(text) || text
            if (url && !sources.includes(url)) {
              sources.push(url)
            }
          }
      ;(Array.isArray(product.imgs) ? product.imgs : []).forEach(pushSource)
      ;(Array.isArray(this.detailPreviewRemoteImages) ? this.detailPreviewRemoteImages : []).forEach(pushSource)
      return sources
    },
    detailPreviewImageUrl() {
      return this.detailPreviewResolvedImages[0] || ''
    },
    detailPreviewImageCount() {
      return this.detailPreviewResolvedImages.length
    },
    searchDateRangeLabel() {
      const {
        startDate,
        endDate
      } = this.searchFilters
      if (startDate && endDate) return `${startDate} 至 ${endDate}`
      return startDate || endDate || ''
    },
    migratedFilterLabel() {
      const v = (this.searchFilters && this.searchFilters.migratedOnly) || ''
      if (v === 'migrated') return '已搬家'
      if (v === 'notMigrated') return '未搬家'
      return ''
    },
    filteredProducts() {
      return this.products
    },
    groupedByDate() {
      const map = new Map()
      const limit = this.renderLimit
      let rendered = 0
      for (let pi = 0; pi < this.filteredProducts.length; pi++) {
        if (rendered >= limit) break
        const p = this.filteredProducts[pi]
        if (p.isTop === 1) {
          if (!map.has('置顶')) map.set('置顶', [])
          map.get('置顶').push(p)
        } else {
          const date = this.tsToDate(this.resolveProductTimestamp(p))
          if (!map.has(date)) map.set(date, [])
          map.get(date).push(p)
        }
        rendered++
      }
      return Array.from(map.entries()).map(([date, items]) => ({
        date,
        items,
        isTopGroup: date === '置顶'
      }))
    },
    selectedCount() {
      if (this.selectAllMode === 'all') return this.filteredProducts.length
      return Object.keys(this.selectedIds).length
    },
    // #17 本店已搬家商品数（本地标记）
    movedCount() {
      return Object.keys(this.movedMap || {}).length
    },
    selectableProducts() {
      return this.filteredProducts.filter(product => !this.isDateGroupCollapsed(this.getProductDateLabel(product)))
    },
    allSelected() {
      if (this.selectAllMode === 'all') {
        return this.filteredProducts.length > 0
      }
      if (this.selectAllMode === 'none') {
        return false
      }
      const currentProducts = this.filteredProducts
      if (currentProducts.length === 0) return false
      for (let i = 0; i < currentProducts.length; i++) {
        const product = currentProducts[i] || {}
        if (!this.selectedIds[product.id]) return false
      }
      return true
    },
    oneKeySubmitDisabled() {
      return this.taskStatusChecking ||
          this.oneKeySubmitting ||
          this.oneKeyDailyLimitReached ||
          this.taskLimitReached ||
          this.moveButtonDisabled ||
          this.oneKeyTaskActive
    },
    oneKeyActionText() {
      if (this.taskStatusChecking) return '状态查询中...'
      if (this.oneKeySubmitting) return '提交中...'
      const status = this.getOneKeyDisplayStatus()
      if (status === 'waiting') return '排队中'
      if (status === 'running') return '执行中'
      if (status === 'canceling') return '取消中'
      if (status === 'finished') return this.canStartMove ? '开始搬家' : '已完成'
      if (status === 'canceled') return this.canStartMove ? '开始搬家' : '已取消'
      if (this.oneKeyDailyLimitReached) return '今日次数已用完'
      return this.canStartMove ? '开始搬家' : '搬家处理中'
    },
    oneKeyStatusText() {
      if (!this.hasOneKeyTask) return ''
      const status = this.getOneKeyDisplayStatus()
      if (status === 'canceling') return '取消中'
      if (status === 'waiting') return '排队中'
      if (status === 'running') return '执行中'
      return this.getOneKeyTaskStatusLabel(status) || '搬家处理中'
    },
    oneKeyStatusDetails() {
      if (!this.hasOneKeyTask) return []
      const details = []
      const status = this.getOneKeyDisplayStatus()
      if (status === 'running') {
        const totalText = this.moveProductCount > 0 ? ` / ${this.moveProductCount}件` : '件'
        details.push(`已完成：${this.finishedCount}件${this.moveProductCount > 0 ? totalText : ''}`)
      } else if (status === 'finished' && this.finishedCount > 0) {
        details.push('已完成：' + this.finishedCount + '件')
      }
      if (status === 'waiting') {
        if (this.peopleAhead > 0) {
          details.push('前面还有：' + this.peopleAhead + '人')
        }
        if (this.queuePosition > 0) {
          details.push('排队位置：第' + this.queuePosition + '位')
        }
      }
      if (status === 'waiting' && this.estimatedWaitSeconds > 0) {
        details.push('预计等待：' + this.formatWaitTime(this.estimatedWaitSeconds))
      }
      return details
    },
    oneKeyCancelDisabled() {
      const status = this.getOneKeyDisplayStatus()
      // 轮询查询时 taskStatusChecking 会短暂抖动，不能作为取消按钮的禁用依据
      return this.stopOneKeyTaskFlg || status === 'canceling' || this.cancelStatus === 'pending'
    },
    oneKeyCancelText() {
      return this.oneKeyCancelDisabled ? '取消中' : '取消'
    },
    oneKeyCancelVisible() {
      // 仅任务仍在排队 / 执行 / 取消中时展示「取消」按钮；
      // 任务已结束（完成 / 已取消）后隐藏，改由「开始搬家」按钮接管，
      // 避免与状态栏「已取消 / 已完成」形成两个「取消」文字。
      if (!this.hasOneKeyTask) return false
      const status = this.getOneKeyDisplayStatus()
      return status === 'waiting' || status === 'running' || status === 'canceling'
    },
    filterBtnLabel() {
      if (!this.activeTagFilter) return '分类筛选'
      const name = this.activeTagFilter.tagName || ''
      return name.length > 7 ? name.slice(0, 7) + '...' : name
    },
    progressPercent() {
      if (this.progressTotal === 0) return 0
      return Math.round((this.progressCurrent / this.progressTotal) * 100)
    },
    groupedTagIds() {
      const set = new Set()
      this.groups.forEach(g => (g.childrenTag || []).forEach(id => set.add(id)))
      return set
    },
    ungroupedTags() {
      return this.tags.filter(t => !this.groupedTagIds.has(t.tagId))
    },
    resolvedGroups() {
      return this.groups.map(group => ({
        groupId: group.groupId,
        groupName: group.groupName,
        resolvedTags: (group.childrenTag || []).map(id => this.getTagById(id)).filter(Boolean)
      }))
    },
    flatCustomCategories() {
      const toFullUrl = icon => {
        if (!icon || icon.trim() === '') return ''
        if (icon.startsWith('https')) return icon
        return uploadUrl + icon.replace(/\/uploads\//g, '')
      }
      const result = []
      const orphans = []
      const walk = (nodes, depth) => {
        (nodes || []).forEach(node => {
          // level=2 且出现在顶层（parentId=0/"0"/null）→ 归入虚拟"未分类"
          if (depth === 1 && node.level === 2) {
            orphans.push({
              id: node.id,
              name: node.categoryName,
              categoryIcon: toFullUrl(node.categoryIcon),
              level: 2,
              selectable: true
            })
          } else {
            // 一级分类仅作 header，不可选；二级分类可选
            const selectable = depth > 1
            result.push({
              id: node.id,
              name: node.categoryName,
              categoryIcon: toFullUrl(node.categoryIcon),
              level: depth,
              selectable
            })
            if (node.children && node.children.length > 0) {
              walk(node.children, depth + 1)
            }
          }
        })
      }
      walk(this.customCategories, 1)
      if (orphans.length > 0) {
        result.push({
          id: '__uncategorized__',
          name: '未分类',
          categoryIcon: '',
          level: 1,
          selectable: false
        })
        orphans.forEach(n => result.push(n))
      }
      return result
    },
    filteredCustomCategories() {
      const q = (this.categorySearchQuery || '').trim().toLowerCase()
      if (!q) return this.flatCustomCategories
      return this.flatCustomCategories.filter(n => n.selectable && n.name.toLowerCase().includes(q))
    },
    pickerSelectedIds() {
      return (this.pickerSelected || [])
          .map(item => this.getCategoryItemId(item))
          .filter(Boolean)
    },
  },

  created() {
    // 仅记录实际滚动位置，避免每次 scroll 都触发整页数据比较与同步。
    this.productListScrollTop = 0
  },

  onLoad(options) {
    if (options && options.albumId) {
      this.albumId = decodeURIComponent(options.albumId)
    }
    if (options && options.resourceUrl) {
      this.resourceUrl = decodeURIComponent(options.resourceUrl)
    }
    this.loadMoveNotificationTemplate()
    this.loadSingleMovePromptConfig()
    this.loadMovedMap()
    this._movedMarksRevision = getMovedMarksRevision()
    this.resetDetailPreviewState()
    const userInfo = uni.getStorageSync('userInfo') || {}
    this.userInfo = userInfo
    this.userId = (userInfo && (userInfo.userId || userInfo.id)) || uni.getStorageSync('id') || null
    this.restoreDateGroupCollapseState()
    this.loadProducts()
    this.loadTags()
    this.prefetchSettingsData()
    this.loadLastMoveTime()
    this.loadLastOneKeyMoveTime()
  },

  onShow() {
    this.resetDetailPreviewState()
    const userInfo = uni.getStorageSync('userInfo') || {}
    this.userInfo = userInfo
    this.userId = (userInfo && (userInfo.userId || userInfo.id)) || uni.getStorageSync('id') || null
    const movedMarksRevision = getMovedMarksRevision()
    if (this._movedMarksRevision !== movedMarksRevision) {
      this._movedMarksRevision = movedMarksRevision
      this.loadMovedMap()
      if (this.hasShownOnce) {
        this.cancelProductQueryTask()
        this.runProductQuery({preserveScroll: true})
      }
    }
    this.restoreDateGroupCollapseState()
    this.loadLastMoveTime()
    this.loadLastOneKeyMoveTime()
    if (!this.hasShownOnce) {
      this.hasShownOnce = true
      return
    }
    if (this.userId && this.resourceUrl && !this.savedConfigLoading) {
      this.queryConfig({
        silent: true,
        force: true
      })
    }
    if (this.userId && this.resourceUrl && !this._queryTaskStatusPending) {
      this.queryTaskStatus({
        silent: true,
        force: true
      })
    }
    this.scheduleMeasureSearchAnchor()
  },

  onUnload() {
    this._searchAnchorMeasureDisposed = true
    this.cancelPendingMoveStart()
    this.cancelProductQueryTask()
    if (this.renderTimer) {
      clearTimeout(this.renderTimer)
      this.renderTimer = null
    }
    if (this._measureSearchAnchorTimer) {
      clearTimeout(this._measureSearchAnchorTimer)
      this._measureSearchAnchorTimer = null
    }
    if (this._detailPreviewWarmupBatchTimer) {
      clearTimeout(this._detailPreviewWarmupBatchTimer)
      this._detailPreviewWarmupBatchTimer = null
    }
    if (this._detailPreviewWarmupTimers) {
      Object.keys(this._detailPreviewWarmupTimers).forEach(key => {
        clearTimeout(this._detailPreviewWarmupTimers[key])
      })
      this._detailPreviewWarmupTimers = null
    }
    this.clearDetailPreviewTimer()
    this.stopTaskStatusPolling()
    // 离开页面时取消订阅，不强制断开全局单例连接
    if (this._wsUnsubMove) {
      this._wsUnsubMove()
      this._wsUnsubMove = null
    }
  },
  methods: {
    getProductInventoryText(product) {
      // 展示方式由后端配置决定，不能用真实库存覆盖“99+”或“有库存”。
      const value = product && product.inventoryDisplay
      return value == null ? '' : String(value).trim()
    },
    getProductListTypeLabel(listType = '') {
      return listType === 'new' ? '上新商品' : '全部商品'
    },
    getCurrentProductListType() {
      return this.contentTab === 'latest' ? 'new' : 'all'
    },
    getCurrentProductListLabel() {
      return this.getProductListTypeLabel(this.getCurrentProductListType())
    },
    getPayloadItems(payload = {}) {
      if (Array.isArray(payload.items)) return this.enrichProductFields(payload.items)
      if (Array.isArray(payload.data)) return this.enrichProductFields(payload.data)
      return []
    },
    // 商品渲染字段预计算：把列表模板里每次渲染都会调用的复杂解析
    // （时间/价格/属性/规格）在数据进入时算好缓存到商品对象上。
    // 200+ 商品时，勾选/搜索触发全量重渲染不再重复做解析，勾选降到秒级。
    enrichProductFields(products = []) {
      if (!Array.isArray(products)) return products
      let movedMarksChanged = false
      products.forEach(product => {
        if (!product || product.migrated !== false) return
        const key = this.getProductUniqueKey(product)
        if (this.movedMap[key]) {
          this.$delete(this.movedMap, key)
          movedMarksChanged = true
        }
        product.syncTime = null
      })
      if (movedMarksChanged) this.persistMovedMap()
      for (let i = 0; i < products.length; i++) {
        const p = products[i]
        if (!p || typeof p !== 'object') continue
        try {
          // #17 已搬家标记：每次数据进入都刷新（放在 _enriched 判断前，
          // 避免商品对象被缓存后标记长期不更新）
          p._movedAt = this.getProductMovedAt(p)
          if (p._enriched) continue
          p._timeText = this.getProductTimeText(p)
          p._priceText = this.getProductPriceText(p)
          p._hasAttr = this.hasProductAttributeContent(p)
          p._attrItems = p._hasAttr ? this.getProductAttributeItems(p) : []
          p._skuItems = p._hasAttr ? this.getProductSkuItems(p) : []
          p._enriched = true
        } catch (e) {
          // 单项预处理失败不阻塞列表加载
        }
      }
      return products
    },
    beginProductQueryTask() {
      this._productQueryTaskId = (this._productQueryTaskId || 0) + 1
      return this._productQueryTaskId
    },
    isProductQueryTaskActive(taskId) {
      return (this._productQueryTaskId || 0) === taskId
    },
    cancelProductQueryTask() {
      this._productQueryTaskId = (this._productQueryTaskId || 0) + 1
      this.searchLoadingAll = false
    },
    createEmptySearchDateRange() {
      return createSearchDateRange()
    },
    getNormalizedSearchInputKeyword() {
      return String(this.searchInputKeyword || '').trim()
    },
    getNormalizedAppliedSearchKeyword() {
      return String(this.searchKeyword || '').trim()
    },
    hasPendingSearchKeywordChange() {
      return this.getNormalizedSearchInputKeyword() !== this.getNormalizedAppliedSearchKeyword()
    },
    syncSearchKeywordFromInput() {
      this.searchKeyword = this.getNormalizedSearchInputKeyword()
    },
    resetListPaginationState() {
      this.nextCursor = null
      this.isLoadMore = false
    },
    resetProductListScrollState(target = 0) {
      target = Math.max(0, Number(target) || 0)
      const shouldForceScrollTop = this.productListScrollTop !== target || this.productListScrollTopTarget !== target
      this.productListScrollTop = target
      if (shouldForceScrollTop) {
        this.productListScrollTopTarget = target + 1
        this.$nextTick(() => {
          this.productListScrollTopTarget = target
        })
      } else {
        this.productListScrollTopTarget = target
      }
    },
    restoreScrollPosition(target, requestId = this._productQueryTaskId || 0, gestureVersion = this._listGestureVersion || 0, force = false) {
      // #8: 查询完成后恢复滚动位置（等新列表渲染就绪后再定位）。
      // 注意：设 target 后不能复位为 0/-1——uni-app H5 scroll-view 对任何
      // scroll-top prop 变化都会强制滚动到该值，复位会把刚恢复的位置拉回顶部。
      // 保持 target 不变时用户可自由滚动，不受影响；下次 resetProductListScrollState
      // 检测到 target !== 0 也会走正常强制滚动分支。
      // 用 setTimeout 延迟：查询返回时 v-for 渲染 + 图片懒加载还在进行，
      // 立即设置 scroll-top 会被内容重排冲掉（DOM 停在 0），延迟后再设能生效。
      if (!target || target <= 0) return
      this.$nextTick(() => {
        setTimeout(() => {
          if (!this.isProductQueryTaskActive(requestId) || gestureVersion !== (this._listGestureVersion || 0)) return
          this.productListScrollTopTarget = force ? target + 1 : target
          if (force) {
            this.$nextTick(() => {
              if (!this.isProductQueryTaskActive(requestId) || gestureVersion !== (this._listGestureVersion || 0)) return
              this.productListScrollTopTarget = target
            })
          }
        }, 120)
      })
    },
    resetSearchAnchorMeasureState() {
      this.contentTabsScrollThreshold = 0
      this.contentTabsThresholdReady = false
    },
    getSearchAnchorFallbackTop() {
      if (this._searchAnchorFallbackTop) return this._searchAnchorFallbackTop
      const systemInfo = uni.getSystemInfoSync ? uni.getSystemInfoSync() : {}
      const windowWidth = Number(systemInfo.windowWidth) || 375
      const rpxToPx = value => value * windowWidth / 750
      // Height above the search row: content padding + shop card + stats board + tabs + search margin.
      this._searchAnchorFallbackTop = rpxToPx(16 + 20 + 72 + 12 + 38 + 20 + 14 + 70 + 14 + 31 + 14)
      return this._searchAnchorFallbackTop
    },
    scheduleMeasureSearchAnchor() {
      this.$nextTick(() => {
        if (this._searchAnchorMeasureDisposed || this._measureSearchAnchorTimer) return
        // 布局更新后测量一次；重复轮询会积累选择器查询并阻塞小程序交互。
        this._measureSearchAnchorTimer = setTimeout(() => {
          this._measureSearchAnchorTimer = null
          this.measureSearchAnchor()
        }, 30)
      })
    },
    startListQueryState(options = {}) {
      const {
        message = '',
        searchLoadingAll = false,
        loading = true,
        resetProducts = false,
        resetScrollTop = 0
      } = options || {}
      this.searchLoadingAll = searchLoadingAll
      this.loading = loading
      this.loadingMore = false
      this._bottomLoadRequested = false
      this.paginationNeedsContinue = false
      this.loadMoreError = ''
      this.loadError = ''
      this.selectMsg = message
      if (resetProducts) {
        this.products = []
        this.resetListPaginationState()
        this.resetProductListScrollState(resetScrollTop)
        this.resetSearchAnchorMeasureState()
      }
    },
    applyListQueryResult(options = {}) {
      const {
        products = [],
        nextCursor = null,
        isLoadMore = false,
        emptyError = ''
      } = options || {}
      this.products = Array.isArray(products) ? products : []
      this.nextCursor = nextCursor
      this.isLoadMore = !!isLoadMore && !!nextCursor
      this.paginationNeedsContinue = !this.products.length && this.isLoadMore
      if (this.paginationNeedsContinue) this._paginationPausedGesture = this._listGestureVersion || 0
      this.applySelectAllModeToProducts(this.products, {
        replace: true
      })
      if (!this.products.length && !this.isLoadMore && emptyError) {
        this.loadError = emptyError
      }
    },
    finishListQueryState(requestId, options = {}) {
      if (!this.isProductQueryTaskActive(requestId)) return
      const {measureAnchor = false} = options || {}
      this.searchLoadingAll = false
      this.loading = false
      if (this._bottomLoadRequested) this.checkProductListBottom()
      if (measureAnchor) {
        this.scheduleMeasureSearchAnchor()
      }
    },
    setSearchPanelForm(nextRange = {}) {
      this.searchPanelForm = {
        ...this.createEmptySearchDateRange(),
        ...(nextRange || {}),
        migratedOnly: ''
      }
    },
    setSearchFilters(nextRange = {}) {
      this.searchFilters = {
        ...this.createEmptySearchDateRange(),
        ...(nextRange || {}),
        migratedOnly: ''
      }
    },
    applySelectAllModeToProducts(products = [], options = {}) {
      const { replace = false } = options || {}
      const mode = this.selectAllMode
      if (mode !== 'all' && mode !== 'none') return
      const list = Array.isArray(products) ? products : []
      if (mode === 'none') {
        if (replace || Object.keys(this.selectedIds || {}).length > 0) {
          this.selectedIds = {}
        }
        return
      }
      const nextIds = replace ? {} : Object.assign({}, this.selectedIds)
      for (let i = 0; i < list.length; i++) {
        const product = list[i] || {}
        const productId = product.id
        if (productId === undefined || productId === null || productId === '') continue
        nextIds[productId] = true
      }
      this.selectedIds = nextIds
    },
    resetSearchConditionsState() {
      this.searchInputKeyword = ''
      this.searchKeyword = ''
      this.setSearchFilters()
      this.setSearchPanelForm()
      this.activeTagFilter = null
    },
    getDateGroupCollapseStorageKey() {
      return 'moveProducts:dateGroupCollapsed:v2'
    },
    getLegacyDateGroupCollapseStorageKey() {
      const sourceKey = this.resourceUrl || this.albumId || ''
      const rawKey = [
        this.userId || 'guest',
        sourceKey
      ].join('|')
      let hash = 0
      for (let i = 0; i < rawKey.length; i += 1) {
        hash = ((hash << 5) - hash) + rawKey.charCodeAt(i)
        hash |= 0
      }
      return `moveProducts:dateGroupCollapsed:v1:${Math.abs(hash)}`
    },
    getDateGroupCollapseScopeKey() {
      return [
        this.userId || 'guest',
        this.resourceUrl || this.albumId || 'default'
      ].join('|')
    },
    normalizeDateGroupCollapseState(value) {
      let source = value
      if (typeof source === 'string') {
        try {
          source = JSON.parse(source)
        } catch (error) {
          source = {}
        }
      }
      if (!source || typeof source !== 'object' || Array.isArray(source)) return {}
      return Object.keys(source).reduce((acc, key) => {
        if (source[key]) acc[key] = true
        return acc
      }, {})
    },
    normalizeDateGroupCollapseMap(value) {
      let source = value
      if (typeof source === 'string') {
        try {
          source = JSON.parse(source)
        } catch (error) {
          source = {}
        }
      }
      if (!source || typeof source !== 'object' || Array.isArray(source)) return {}
      return Object.keys(source).reduce((acc, key) => {
        acc[key] = this.normalizeDateGroupCollapseState(source[key])
        return acc
      }, {})
    },
    restoreDateGroupCollapseState() {
      try {
        const savedMap = this.normalizeDateGroupCollapseMap(uni.getStorageSync(this.getDateGroupCollapseStorageKey()))
        const scopeKey = this.getDateGroupCollapseScopeKey()
        const scopedState = savedMap[scopeKey]
        const legacyState = scopedState ? null : uni.getStorageSync(this.getLegacyDateGroupCollapseStorageKey())
        this.collapsedDateGroups = Object.assign({}, this.normalizeDateGroupCollapseState(scopedState || legacyState))
        if (!scopedState && legacyState) {
          this.saveDateGroupCollapseState()
        }
      } catch (error) {
        this.collapsedDateGroups = {}
      }
    },
    saveDateGroupCollapseState() {
      try {
        const state = this.normalizeDateGroupCollapseState(this.collapsedDateGroups)
        const storageKey = this.getDateGroupCollapseStorageKey()
        const scopeKey = this.getDateGroupCollapseScopeKey()
        const nextMap = this.normalizeDateGroupCollapseMap(uni.getStorageSync(storageKey))
        nextMap[scopeKey] = state
        uni.setStorageSync(storageKey, nextMap)
        uni.setStorageSync(this.getLegacyDateGroupCollapseStorageKey(), state)
      } catch (error) {
      }
    },
    flushProgressiveSearchRender() {
      return new Promise(resolve => {
        setTimeout(resolve, 0)
      })
    },
    getProgressiveSearchActionText() {
      const hasKeyword = !!this.getNormalizedAppliedSearchKeyword()
      const hasFilter = !!(this.activeTagFilter || this.hasSearchDateRange)
      if (hasKeyword && hasFilter) return '搜索筛选'
      return hasFilter ? '筛选' : '搜索'
    },
    buildProgressiveSearchMessage(scannedCount = 0, matchedCount = 0) {
      return `正在${this.getProgressiveSearchActionText()}全部商品，已扫描 ${scannedCount} 条，命中 ${matchedCount} 条`
    },
    stopInlineProductVideo() {
      this.playingVideoId = null
    },
    playProductVideo(product) {
      this.playingVideoId = product && product.id !== undefined && product.id !== null ? product.id : null
    },
    ensureDetailPreviewOriginLinks(detailUrl) {
      if (!detailUrl || typeof window === 'undefined' || typeof document === 'undefined') return
      try {
        const origin = new URL(detailUrl, window.location.href).origin
        if (!origin) return
        const ensureLink = (rel, href) => {
          if (document.head.querySelector(`link[rel="${rel}"][href="${href}"]`)) return
          const link = document.createElement('link')
          link.rel = rel
          link.href = href
          if (rel === 'preconnect') {
            link.crossOrigin = 'anonymous'
          }
          document.head.appendChild(link)
        }
        ensureLink('dns-prefetch', origin)
        ensureLink('preconnect', origin)
      } catch (error) {
      }
    },
    warmupDetailPreviewUrl(detailUrl) {
      if (!detailUrl || typeof document === 'undefined') return
      const cachedState = this.detailPreviewCache[detailUrl] || {}
      if (cachedState.loaded || cachedState.warmed || cachedState.warming) return
      this.ensureDetailPreviewOriginLinks(detailUrl)
      this.cacheDetailPreviewState(detailUrl, {
        warming: true,
        warmError: false
      })
      const iframe = document.createElement('iframe')
      let finished = false
      const finish = payload => {
        if (finished) return
        finished = true
        clearTimeout(timeoutId)
        iframe.onload = null
        iframe.onerror = null
        if (iframe.parentNode) {
          iframe.parentNode.removeChild(iframe)
        }
        this.cacheDetailPreviewState(detailUrl, {
          warming: false,
          ...payload
        })
      }
      const timeoutId = setTimeout(() => {
        finish({
          warmed: true,
          warmedAt: Date.now(),
          warmTimedOut: true
        })
      }, 4500)
      iframe.onload = () => {
        finish({
          warmed: true,
          warmedAt: Date.now()
        })
      }
      iframe.onerror = () => {
        finish({
          warmed: false,
          warmError: true
        })
      }
      iframe.setAttribute('aria-hidden', 'true')
      iframe.setAttribute('tabindex', '-1')
      iframe.src = detailUrl
      iframe.style.position = 'fixed'
      iframe.style.width = '1px'
      iframe.style.height = '1px'
      iframe.style.opacity = '0'
      iframe.style.pointerEvents = 'none'
      iframe.style.left = '-9999px'
      iframe.style.bottom = '0'
      document.body.appendChild(iframe)
    },
    queueDetailPreviewWarmup(product, options = {}) {
      const detailUrl = typeof product === 'string' ? product : this.getProductDetailUrl(product)
      if (!detailUrl || typeof window === 'undefined' || typeof document === 'undefined') return
      const {
        immediate = false,
        delay = 0
      } = options || {}
      const cachedState = this.detailPreviewCache[detailUrl] || {}
      if (cachedState.loaded || cachedState.warmed || cachedState.warming) {
        this.ensureDetailPreviewOriginLinks(detailUrl)
        return
      }
      this.ensureDetailPreviewOriginLinks(detailUrl)
      if (immediate) {
        if (this._detailPreviewWarmupTimers && this._detailPreviewWarmupTimers[detailUrl]) {
          clearTimeout(this._detailPreviewWarmupTimers[detailUrl])
          delete this._detailPreviewWarmupTimers[detailUrl]
        }
        this.warmupDetailPreviewUrl(detailUrl)
        return
      }
      if (!this._detailPreviewWarmupTimers) {
        this._detailPreviewWarmupTimers = {}
      }
      if (this._detailPreviewWarmupTimers[detailUrl]) return
      this._detailPreviewWarmupTimers[detailUrl] = setTimeout(() => {
        if (this._detailPreviewWarmupTimers) {
          delete this._detailPreviewWarmupTimers[detailUrl]
        }
        this.warmupDetailPreviewUrl(detailUrl)
      }, delay)
    },
    scheduleInitialDetailPreviewWarmup(productList = []) {
      if (typeof window === 'undefined' || typeof document === 'undefined') return
      const products = Array.isArray(productList) ? productList : []
      const candidates = []
      for (let i = 0; i < products.length; i++) {
        const detailUrl = this.getProductDetailUrl(products[i])
        if (!detailUrl || candidates.includes(detailUrl)) continue
        candidates.push(detailUrl)
        if (candidates.length >= 4) break
      }
      if (candidates.length === 0) return
      if (this._detailPreviewWarmupBatchTimer) {
        clearTimeout(this._detailPreviewWarmupBatchTimer)
      }
      this._detailPreviewWarmupBatchTimer = setTimeout(() => {
        candidates.forEach((detailUrl, index) => {
          this.queueDetailPreviewWarmup(detailUrl, {
            delay: index * 180
          })
        })
      }, 80)
    },
    hasProductVideo(product) {
      return !!this.extractDisplayText(product && product.videoUrl)
    },
    resetDetailPreviewState() {
      this.clearDetailPreviewTimer()
      this._detailPreviewRemoteRequestId = (this._detailPreviewRemoteRequestId || 0) + 1
      // 小程序原生 video 会穿透 view 层，弹窗开启前先卸载列表视频，避免遮罩闪烁
      this.stopInlineProductVideo()
      this.suspendProductListForDetailModal = false
      this.showProductDetailModal = false
      this.detailPreviewProduct = null
      this.detailPreviewUrl = ''
      this.detailPreviewLoading = false
      this.detailPreviewError = ''
      this.detailPreviewFrameHeight = 0
      this.detailPreviewRemoteImages = []
      this.detailPreviewRemoteLoading = false
      this.detailPreviewRemoteError = ''
    },
    getProductCardImages(product) {
      const images = product && Array.isArray(product.imgs) ? product.imgs : []
      return images.filter(url => typeof url === 'string' && url.trim()).slice(0, 5)
    },
    formatProductCardTitle(product) {
      return String(product && product.title || '').replace(/\s+/g, ' ').trim()
    },
    handleProductCardImageTap(product, index) {
      const images = this.getProductCardImages(product)
      if (!Number.isInteger(index) || index < 0 || index >= images.length) return
      if (index === images.length - 1) {
        this.openProductDetailModal(product, {nativePreview: true})
        return
      }
      this.previewProductImages(product, index)
    },
    previewProductImages(product, index = 0) {
      const images = product && Array.isArray(product.imgs) ? product.imgs : []
      const urls = images.filter(url => typeof url === 'string' && url.trim())
      if (urls.length === 0) return
      const currentIndex = Number.isInteger(index) && index >= 0 && index < urls.length ? index : 0
      uni.previewImage({current: urls[currentIndex], urls})
    },
    previewDetailImages(index = 0) {
      const urls = this.detailPreviewResolvedImages
      if (!Array.isArray(urls) || urls.length === 0) return
      const currentIndex = index >= 0 && index < urls.length ? index : 0
      uni.previewImage({
        current: urls[currentIndex],
        urls
      })
    },
    // ---------- 日期辅助 ----------
    tsToDate(ts) {
      if (!ts) return '未知日期'
      const d = new Date(this.normalizeTimestamp(ts))
      const m = d.getMonth() + 1
      const day = d.getDate()
      return `${d.getFullYear()}年${m}月${day}日`
    },
    normalizeTimestamp(ts) {
      if (ts === undefined || ts === null || ts === '') return 0
      if (ts instanceof Date) return ts.getTime() || 0
      if (typeof ts === 'number') {
        if (!Number.isFinite(ts) || ts <= 0) return 0
        if (ts >= 1000000000000) return ts
        if (ts >= 100000000) return ts * 1000
        const s = String(ts)
        if (/^\d{8}$/.test(s)) {
          const y = parseInt(s.substring(0, 4), 10)
          const m = parseInt(s.substring(4, 6), 10)
          const d = parseInt(s.substring(6, 8), 10)
          if (y >= 1970 && m >= 1 && m <= 12 && d >= 1 && d <= 31) {
            return new Date(y, m - 1, d).getTime()
          }
        }
        if (/^\d{6}$/.test(s)) {
          const y = parseInt(s.substring(0, 4), 10)
          const m = parseInt(s.substring(4, 6), 10)
          if (y >= 1970 && m >= 1 && m <= 12) {
            return new Date(y, m - 1, 1).getTime()
          }
        }
        return ts * 1000
      }
      if (typeof ts === 'string') {
        const trimmed = ts.trim()
        if (!trimmed) return 0
        if (/^\d+$/.test(trimmed)) {
          const num = Number(trimmed)
          if (!Number.isFinite(num) || num <= 0) return 0
          if (trimmed.length >= 13) return num
          if (trimmed.length >= 10) return num * 1000
          if (trimmed.length === 8) {
            const y = parseInt(trimmed.substring(0, 4), 10)
            const m = parseInt(trimmed.substring(4, 6), 10)
            const d = parseInt(trimmed.substring(6, 8), 10)
            if (y >= 1970 && m >= 1 && m <= 12 && d >= 1 && d <= 31) {
              return new Date(y, m - 1, d).getTime()
            }
          }
          if (trimmed.length === 6) {
            const y = parseInt(trimmed.substring(0, 4), 10)
            const m = parseInt(trimmed.substring(4, 6), 10)
            if (y >= 1970 && m >= 1 && m <= 12) {
              return new Date(y, m - 1, 1).getTime()
            }
          }
          return num * 1000
        }
        const cnMatch = trimmed.match(/^(\d{4})[年\-\/\.](\d{1,2})[月\-\/\.](\d{1,2})/)
        if (cnMatch) {
          const y = parseInt(cnMatch[1], 10)
          const m = parseInt(cnMatch[2], 10)
          const d = parseInt(cnMatch[3], 10)
          if (y >= 1970 && m >= 1 && m <= 12 && d >= 1 && d <= 31) {
            return new Date(y, m - 1, d).getTime()
          }
        }
        const normalized = trimmed.replace(' ', 'T')
        const parsed = new Date(normalized)
        if (!isNaN(parsed.getTime())) return parsed.getTime()
        const fallback = new Date(trimmed)
        if (!isNaN(fallback.getTime())) return fallback.getTime()
        return 0
      }
      const fallback = new Date(ts)
      if (!isNaN(fallback.getTime())) return fallback.getTime()
      return 0
    },
    resolveProductTimestamp(product) {
      if (!product || typeof product !== 'object') return 0
      const candidates = [
        product.timeStamp,
        product.time_stamp,
        product.time,
        product.publishTime,
        product.publish_time,
        product.createTime,
        product.create_time,
        product.createdAt,
        product.updateTime,
        product.update_time,
        product.updatedAt,
        product.sourceTime,
        product.source_time,
        product.originTime,
        product.origin_time,
        product.relaCreateTime,
        product.moveTime,
        product.move_time,
        product.syncTime,
        product.date,
        product.dateValue
      ]
      for (let i = 0; i < candidates.length; i++) {
        const ts = this.normalizeTimestamp(candidates[i])
        if (ts > 0 && ts < 4102444800000) return ts
      }
      return 0
    },
    formatDateValue(input) {
      const date = input instanceof Date ? input : new Date(input)
      if (Number.isNaN(date.getTime())) return ''
      const year = date.getFullYear()
      const month = `${date.getMonth() + 1}`.padStart(2, '0')
      const day = `${date.getDate()}`.padStart(2, '0')
      return `${year}-${month}-${day}`
    },
    shiftDate(input, amount) {
      const next = new Date(input.getTime())
      next.setDate(next.getDate() + amount)
      return next
    },
    startOfMonth(input) {
      return new Date(input.getFullYear(), input.getMonth(), 1)
    },
    endOfMonth(input) {
      return new Date(input.getFullYear(), input.getMonth() + 1, 0)
    },
    startOfYear(input) {
      return new Date(input.getFullYear(), 0, 1)
    },
    endOfYear(input) {
      return new Date(input.getFullYear(), 11, 31)
    },
    getProductDateValue(product) {
      const ts = this.resolveProductTimestamp(product)
      if (!ts) return ''
      return this.formatDateValue(ts)
    },
    matchesProductDateFilter(product, context) {
      const searchContext = context && typeof context === 'object'
          ? context
          : this.createProductSearchContext()
      if (!searchContext.startDate && !searchContext.endDate) return true
      const productDate = this.getProductSearchMeta(product, searchContext).dateValue
      if (!productDate) return false
      if (searchContext.startDate && productDate < searchContext.startDate) return false
      if (searchContext.endDate && productDate > searchContext.endDate) return false
      return true
    },
    getProductTagFilterCandidates(source) {
      const parsed = this.parseStructuredValue(source)
      const value = parsed !== null ? parsed : source
      const candidates = []
      const pushCandidate = candidate => {
        if (candidate === undefined || candidate === null) return
        const text = String(candidate).trim()
        if (!text) return
        if (!candidates.includes(text)) {
          candidates.push(text)
        }
      }
      const walk = input => {
        if (input === undefined || input === null) return
        if (Array.isArray(input)) {
          input.forEach(item => walk(item))
          return
        }
        if (typeof input === 'object') {
          pushCandidate(input.tagId)
          pushCandidate(input.id)
          pushCandidate(input.value)
          pushCandidate(input.categoryId)
          pushCandidate(input.categoryTagId)
          pushCandidate(input.tagName)
          pushCandidate(input.name)
          pushCandidate(input.label)
          pushCandidate(input.categoryName)
          return
        }
        pushCandidate(input)
      }
      walk(value)
      return candidates
    },
    matchesProductTagFilter(product, context) {
      const searchContext = context && typeof context === 'object'
          ? context
          : this.createProductSearchContext()
      if (!searchContext.filterId && !searchContext.filterName) return true
      const filterId = searchContext.filterId
      const filterName = searchContext.filterName
      if (!filterId && !filterName) return true
      const searchMeta = this.getProductSearchMeta(product, searchContext)
      if (filterId && searchMeta.tagIds.includes(filterId)) return true
      if (filterName && searchMeta.tagNamesNormalized.includes(filterName)) return true
      return false
    },
    matchesProductMigratedFilter(product, context) {
      const searchContext = context && typeof context === 'object'
          ? context
          : this.createProductSearchContext()
      const migratedOnly = searchContext.migratedOnly || ''
      if (!migratedOnly) return true
      const hasMoved = !!(this.getProductMovedAt(product) || product.syncTime)
      if (migratedOnly === 'migrated') return hasMoved
      if (migratedOnly === 'notMigrated') return !hasMoved
      return true
    },
    matchesProductSearchConditions(product, keyword = this.searchKeyword) {
      const searchContext = keyword && typeof keyword === 'object'
          ? keyword
          : this.createProductSearchContext(keyword)
      if (!this.matchesProductTagFilter(product, searchContext)) return false
      if (!this.matchesProductDateFilter(product, searchContext)) return false
      return this.matchesProductKeyword(product, searchContext)
    },

    // ---------- 分类辅助 ----------
    startTaskStatusPolling() {
      if (this._taskStatusPollTimer) return
      this._taskStatusPollTimer = setInterval(() => {
        this.queryTaskStatus({
          silent: true,
          force: true
        })
      }, 5000)
    },
    stopTaskStatusPolling() {
      if (this._taskStatusPollTimer) {
        clearInterval(this._taskStatusPollTimer)
        this._taskStatusPollTimer = null
      }
    },
    prefetchSettingsData(options = {}) {
      const {force = false} = options || {}
      const tasks = []
      if (this.userId && this.resourceUrl) {
        tasks.push(this.queryConfig({
          silent: true,
          force
        }))
        if (force || !this.taskStatusLoaded) {
          tasks.push(this.queryTaskStatus({
            silent: true,
            force
          }))
        }
      }
      return Promise.all(tasks)
    },
    getNumericFieldValue(sourceList = [], keys = []) {
      return getNumericFieldValue(sourceList, keys)
    },
    getNumericFieldEntry(sourceList = [], keys = []) {
      return getNumericFieldEntry(sourceList, keys)
    },
    extractTaskLimitInfo(payload = {}, message = '') {
      return extractTaskLimitInfo(payload, message)
    },
    applyTaskLimitState(payload = {}, message = '') {
      const info = this.extractTaskLimitInfo(payload, message)
      this.taskLimitReached = info.limitReached
      this.taskLimitMessage = info.message || ''
      this.maxParallelTasks = info.maxParallelTasks
      this.currentRunningTasks = info.currentRunningTasks
      return info
    },
    clearTaskLimitState() {
      this.taskLimitReached = false
      this.taskLimitMessage = ''
      this.maxParallelTasks = 0
      this.currentRunningTasks = 0
    },
    getTaskLimitToastText(fallback = '当前搬家任务已达上限，请稍后重试') {
      return this.taskLimitMessage || fallback
    },
    async ensureTaskCapacity(options = {}) {
      const { fallbackMessage = '当前搬家任务已达上限，请稍后重试' } = options || {}
      if (this.userId && this.resourceUrl) {
        await this.queryTaskStatus({
          silent: true,
          force: true
        })
      }
      if (!this.taskLimitReached) return true
      uni.showToast({
        title: this.getTaskLimitToastText(fallbackMessage),
        icon: 'none'
      })
      return false
    },
    clearOneKeyTaskState(options = {}) {
      const {
        canStartMove = true,
        moveButtonDisabled = false
      } = options || {}
      this.hasOneKeyTask = false
      this.progress = ''
      this.queueStatus = ''
      this.queuePosition = 0
      this.peopleAhead = 0
      this.estimatedWaitSeconds = 0
      this.taskId = ''
      this.taskStatus = ''
      this.isExecuting = false
      this.isMoving = false
      this.canStartMove = canStartMove
      this.moveButtonDisabled = moveButtonDisabled
      this.cancelStatus = 'none'
      this.cancelAccepted = false
      this.cooldownSeconds = 0
      this.taskProgressText = ''
      this.taskProgressCurrent = 0
      this.taskProgressTotal = 0
      this.taskProgressPercent = 0
      this.finishedCount = 0
      this.moveProductCount = 0
      this.oneKeyTaskInfo = {}
    },
    getOneKeyTaskStatusLabel(status = '') {
      return getOneKeyTaskStatusLabel(status)
    },
    getOneKeyDisplayStatus(taskInfo = this.oneKeyTaskInfo) {
      return getOneKeyDisplayStatus(taskInfo)
    },
    isCanonicalOneKeyStatus(status = '') {
      return isCanonicalOneKeyStatus(status)
    },
    normalizeOneKeyTaskStatus(value = '') {
      return normalizeOneKeyTaskStatus(value)
    },
    getTextFieldValue(sourceList = [], keys = []) {
      return getTextFieldValue(sourceList, keys)
    },
    extractOneKeyTaskProgressInfo(taskData = {}) {
      return extractOneKeyTaskProgressInfo(taskData)
    },
    getOneKeyTaskStateInfo(taskData = {}) {
      return getOneKeyTaskStateInfo(taskData)
    },
    buildPendingCancelOneKeyTaskState(baseState = {}) {
      const source = baseState && typeof baseState === 'object' ? baseState : {}
      const taskId = source.taskId || source.task_id || this.taskId || ''
      const taskStatus = source.taskStatus || source.task_status || this.taskStatus || 'running'
      const queuePosition = source.queuePosition !== undefined
          ? source.queuePosition
          : (source.queue_position !== undefined ? source.queue_position : this.queuePosition)
      const peopleAhead = source.peopleAhead !== undefined
          ? source.peopleAhead
          : (source.people_ahead !== undefined ? source.people_ahead : this.peopleAhead)
      const estimatedWaitSeconds = source.estimatedWaitSeconds !== undefined
          ? source.estimatedWaitSeconds
          : (source.estimated_wait_seconds !== undefined ? source.estimated_wait_seconds : this.estimatedWaitSeconds)
      const progress = source.progress !== undefined ? source.progress : this.progress
      const finishedCount = source.finishedCount !== undefined
          ? source.finishedCount
          : (source.finished_count !== undefined ? source.finished_count : this.finishedCount)
      const moveProductCount = source.moveProductCount !== undefined
          ? source.moveProductCount
          : (source.move_product_count !== undefined ? source.move_product_count : this.moveProductCount)
      return {
        ...source,
        taskId,
        task_id: taskId,
        taskStatus,
        task_status: taskStatus,
        queueStatus: 'canceling',
        queue_status: 'canceling',
        displayStatus: 'canceling',
        cancelStatus: 'pending',
        cancel_status: 'pending',
        cancelAccepted: true,
        isExecuting: false,
        isMoving: true,
        canStartMove: false,
        moveButtonDisabled: true,
        queuePosition,
        queue_position: queuePosition,
        peopleAhead,
        people_ahead: peopleAhead,
        estimatedWaitSeconds,
        estimated_wait_seconds: estimatedWaitSeconds,
        progress,
        finishedCount,
        finished_count: finishedCount,
        moveProductCount,
        move_product_count: moveProductCount
      }
    },
    shouldPreservePendingCancelState(nextInfo = {}) {
      if (this.cancelStatus !== 'pending') return false
      if (!nextInfo || typeof nextInfo !== 'object') return false
      if (!nextInfo.hasTask || nextInfo.isTerminal || nextInfo.isCanceling) return false
      const nextTaskId = nextInfo.taskId || ''
      if (this.taskId && nextTaskId && this.taskId !== nextTaskId) return false
      return nextInfo.displayStatus === 'waiting' || nextInfo.displayStatus === 'running'
    },
    applyOneKeyTaskState(taskData = {}) {
      let info = this.getOneKeyTaskStateInfo(taskData)
      if (this.shouldPreservePendingCancelState(info)) {
        info = {
          ...info,
          taskId: info.taskId || this.taskId,
          taskStatus: info.taskStatus || this.taskStatus || 'running',
          queueStatus: 'canceling',
          displayStatus: 'canceling',
          cancelStatus: 'pending',
          cancelAccepted: true,
          isExecuting: false,
          isMoving: true,
          canStartMove: false,
          moveButtonDisabled: true
        }
      }
      if (!info.hasTask) {
        this.clearOneKeyTaskState({
          canStartMove: info.canStartMove !== false,
          moveButtonDisabled: !!info.moveButtonDisabled
        })
        return info
      }
      this.lastTaskTerminalSignature = ''
      this.hasOneKeyTask = true
      this.progress = info.progress
      // this.isAutoMove = taskData.auto_key === '0'
      this.queueStatus = info.queueStatus
      this.queuePosition = info.queuePosition
      this.peopleAhead = info.peopleAhead
      this.estimatedWaitSeconds = info.estimatedWaitSeconds
      this.taskId = info.taskId
      this.taskStatus = info.taskStatus
      this.isExecuting = info.isExecuting
      this.isMoving = info.isMoving
      this.canStartMove = info.canStartMove
      this.moveButtonDisabled = info.moveButtonDisabled
      this.cancelStatus = info.cancelStatus
      this.cancelAccepted = info.cancelAccepted
      this.cooldownSeconds = info.cooldownSeconds
      this.taskProgressText = info.progressText
      this.taskProgressCurrent = info.progressCurrent
      this.taskProgressTotal = info.progressTotal
      this.taskProgressPercent = info.progressPercent
      this.finishedCount = info.finishedCount
      this.moveProductCount = info.moveProductCount
      this.oneKeyTaskInfo = info
      return info
    },
    getTagById(tagId) {
      return this.tags.find(t => String(t.tagId) === String(tagId)) || null
    },
    normalizeImageUrl(url) {
      if (!url) return ''
      const value = String(url).trim()
      if (!value) return ''
      if (/^https?:\/\//i.test(value)) return value
      return `${uploadUrl}${value.replace(/\/uploads\//g, '')}`
    },
    resolveDetailImageUrl(url, detailUrl = '') {
      const raw = this.decodeHtmlEntities(url)
      if (!raw) return ''
      if (/^https?:\/\//i.test(raw)) return raw
      if (/^\/\//.test(raw)) {
        const protocol = typeof window !== 'undefined' && window.location && window.location.protocol ? window.location.protocol : 'https:'
        return `${protocol}${raw}`
      }
      const originMatch = String(detailUrl || '').trim().match(/^(https?:\/\/[^\/?#]+)(?:\/|$)/i)
      if (originMatch) {
        const origin = originMatch[1]
        const pathMatch = String(detailUrl || '').trim().match(/^(https?:\/\/[^\/?#]+)(\/[^?#]*)?/i)
        const basePath = pathMatch && pathMatch[2] ? pathMatch[2] : '/'
        const baseDir = basePath.endsWith('/') ? basePath : basePath.replace(/\/[^/]*$/, '/')
        const joined = raw.startsWith('/')
            ? `${origin}${raw}`
            : `${origin}${baseDir}${raw}`
        return joined.replace(/([^:]\/)\/+/g, '$1')
      }
      return this.normalizeImageUrl(raw)
    },
    decodeHtmlEntities(value) {
      const text = this.extractDisplayText(value)
      if (!text) return ''
      return text
          .replace(/&amp;/g, '&')
          .replace(/&quot;/g, '"')
          .replace(/&#39;/g, "'")
          .replace(/&lt;/g, '<')
          .replace(/&gt;/g, '>')
    },
    extractHtmlImageList(html) {
      if (!html || typeof html !== 'string') return []
      const result = []
      const patterns = [
        /<img[^>]+src=['"]([^'"]+)['"][^>]*>/gi,
        /<img[^>]+data-src=['"]([^'"]+)['"][^>]*>/gi,
        /<img[^>]+data-original=['"]([^'"]+)['"][^>]*>/gi,
        /<img[^>]+data-lazy-src=['"]([^'"]+)['"][^>]*>/gi
      ]
      patterns.forEach(regex => {
        let match = null
        while ((match = regex.exec(html)) !== null) {
          if (match[1]) result.push(match[1])
        }
      })
      return result
    },
    normalizeDetailImages(detailList, detailHtml, detailUrl = '') {
      const flatten = input => {
        if (!input) return []
        if (Array.isArray(input)) {
          return input.reduce((acc, item) => acc.concat(flatten(item)), [])
        }
        return [input]
      }

      const pickUrl = item => {
        if (!item) return ''
        if (typeof item === 'string') return item.trim()
        if (typeof item === 'object') {
          const candidate = item.filePath || item.url || item.src || item.path || item.image || item.img
          return typeof candidate === 'string' ? candidate.trim() : ''
        }
        return ''
      }

      let parsed = detailList
      if (typeof detailList === 'string') {
        const raw = detailList.trim()
        if (!raw) {
          parsed = []
        } else if (/<[a-z!][\s\S]*>/i.test(raw)) {
          parsed = []
        } else {
          try {
            parsed = JSON.parse(raw)
            if (typeof parsed === 'string') {
              const maybeJson = parsed.trim()
              if ((maybeJson.startsWith('[') && maybeJson.endsWith(']')) || (maybeJson.startsWith('{') && maybeJson.endsWith('}'))) {
                try {
                  parsed = JSON.parse(maybeJson)
                } catch (error) {
                }
              }
            }
          } catch (error) {
            if (raw.includes(',')) {
              parsed = raw.split(',').map(s => s.trim()).filter(Boolean)
            } else {
              parsed = [raw]
            }
          }
        }
      }

      let images = flatten(parsed).map(pickUrl).filter(Boolean)
      if (images.length <= 1) {
        images = images.concat(this.extractHtmlImageList(detailHtml))
      }

      const seen = new Set()
      return images.map(url => this.resolveDetailImageUrl(url, detailUrl)).filter(url => {
        const key = String(url || '').trim()
        if (!key || key === 'null' || key === 'undefined') return false
        if (seen.has(key)) return false
        seen.add(key)
        return true
      })
    },
    requestDetailPreviewHtml(detailUrl) {
      return new Promise((resolve, reject) => {
        if (!detailUrl) {
          reject(new Error('detailUrl is empty'))
          return
        }
        uni.request({
          url: detailUrl,
          method: 'GET',
          header: {
            Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8'
          },
          timeout: 12000,
          success: res => {
            if (res && res.statusCode >= 200 && res.statusCode < 300) {
              const data = res.data
              const html = typeof data === 'string'
                  ? data
                  : (data && typeof data.data === 'string'
                      ? data.data
                      : (data && typeof data.html === 'string' ? data.html : ''))
              if (html) {
                resolve(html)
                return
              }
            }
            reject(new Error('商品详情内容为空'))
          },
          fail: reject
        })
      })
    },
    async loadDetailPreviewSupplement(product = {}) {
      const detailUrl = this.getProductDetailUrl(product)
      const requestId = (this._detailPreviewRemoteRequestId || 0) + 1
      this._detailPreviewRemoteRequestId = requestId
      this.detailPreviewRemoteError = ''
      this.detailPreviewRemoteImages = []
      this.detailPreviewRemoteLoading = !!detailUrl
      if (!detailUrl) return
      try {
        const detailHtml = await this.requestDetailPreviewHtml(detailUrl)
        if (this._detailPreviewRemoteRequestId !== requestId || this.detailPreviewProduct !== product) return
        const detailListSource = product.detailList || product.detailImageList || product.detailImages || product.detailDocUrls || []
        this.detailPreviewRemoteImages = this.normalizeDetailImages(detailListSource, detailHtml, detailUrl)
      } catch (error) {
        if (this._detailPreviewRemoteRequestId !== requestId || this.detailPreviewProduct !== product) return
        this.detailPreviewRemoteError = '商品详情解析失败'
      } finally {
        if (this._detailPreviewRemoteRequestId === requestId) {
          this.detailPreviewRemoteLoading = false
        }
      }
    },
    pickFirstValidValue(candidates = []) {
      for (let i = 0; i < candidates.length; i++) {
        const current = candidates[i]
        if (current === undefined || current === null) continue
        const value = String(current).trim()
        if (value) return value
      }
      return ''
    },
    extractSourceShopInfo(payload = {}, firstProduct = {}) {
      const storeInfo = payload.storeInfo || {}
      const seller = firstProduct.seller || {}
      const user = firstProduct.user || {}
      const shop = firstProduct.shop || {}
      return {
        name: this.pickFirstValidValue([
          storeInfo.storeName,
          payload.shopName,
          payload.ownerNickname,
          payload.nickname,
          firstProduct.shopName,
          firstProduct.ownerNickname,
          firstProduct.sellerNickname,
          seller.nickname,
          user.nickname,
          shop.name
        ]),
        avatar: this.pickFirstValidValue([
          storeInfo.storeAvatar,
          payload.shopLogo,
          payload.ownerAvatar,
          payload.avatarUrl,
          payload.avatarName,
          firstProduct.shopLogo,
          firstProduct.ownerAvatar,
          firstProduct.sellerAvatar,
          seller.avatar,
          seller.avatarUrl,
          user.avatar,
          user.avatarUrl,
          user.userAvatar,
          shop.avatar,
          shop.logo
        ]),
        userId: this.pickFirstValidValue([
          payload.userId,
          payload.ownerUserId,
          firstProduct.userId,
          firstProduct.ownerUserId,
          seller.userId,
          user.userId,
          shop.userId
        ]),
        shopLink: this.pickFirstValidValue([
          payload.shopLink,
          firstProduct.shopLink,
          shop.shopLink,
          user.shopLink
        ])
      }
    },
    mergeSourceShopInfo(nextInfo = {}) {
      this.sourceShopInfo = {
        ...this.sourceShopInfo,
        ...Object.keys(nextInfo).reduce((acc, key) => {
          if (nextInfo[key] !== undefined && nextInfo[key] !== null && String(nextInfo[key]).trim() !== '') {
            acc[key] = nextInfo[key]
          }
          return acc
        }, {})
      }
    },
    getValidSourceCount(...values) {
      for (const value of values) {
        if (typeof value !== 'number' && typeof value !== 'string') continue
        if (typeof value === 'string' && !value.trim()) continue
        const count = Number(value)
        if (Number.isFinite(count) && count >= 0) return count
      }
      return null
    },
    applySourceShopPayload(payload = {}, options = {}) {
      const storeInfo = payload.storeInfo || {}
      const list = this.getPayloadItems(payload)
      const firstProduct = list[0] || {}
      this.mergeSourceShopInfo(this.extractSourceShopInfo(payload, firstProduct))
      const payloadListType = String(payload.listType || options.listType || this.getCurrentProductListType()).trim() || 'all'
      const payloadListTypeLabel = this.pickFirstValidValue([
        payload.listTypeLabel,
        options.listTypeLabel,
        this.getProductListTypeLabel(payloadListType)
      ])
      const payloadListTotal = this.getValidSourceCount(payload.total)
      if (payloadListTotal !== null) {
        this.sourceShopStats.currentListTotal = payloadListTotal
      }
      this.sourceShopStats.currentListType = payloadListType
      this.sourceShopStats.currentListTypeLabel = payloadListTypeLabel
      const payloadAllTotal = this.getValidSourceCount(payload.allTotal, storeInfo.totalItemCount)
      if (payloadAllTotal !== null) {
        this.sourceShopStats.totalProductCount = payloadAllTotal
      }
      const payloadNewTotal = this.getValidSourceCount(payload.newTotal, storeInfo.newItemCount)
      if (payloadNewTotal !== null) {
        this.sourceShopStats.newArrivalCount = payloadNewTotal
      }
      this.sourceShopStatsLoaded = this.getValidSourceCount(this.sourceShopStats.totalProductCount) !== null &&
          this.getValidSourceCount(this.sourceShopStats.newArrivalCount) !== null
    },
    async loadSourceShopStats() {
      if (this.sourceShopStatsLoaded) return
      const shopLink = this.pickFirstValidValue([this.sourceShopInfo.shopLink])
      const targetUserId = this.pickFirstValidValue([this.sourceShopInfo.userId])
      if (!shopLink && !targetUserId) return
      try {
        const url = shopLink
            ? `/public/shop/${encodeURIComponent(shopLink)}/stats/summary`
            : '/product/dynamic/stats'
        const params = shopLink ? {} : {
          userId: targetUserId
        }
        const res = await this.$get(url, params, {
          showLoading: false,
          showError: false
        })
        if (!res) return
        const payload = res.data || {}
        const totalDynamicCount = this.getValidSourceCount(payload.newTotal, payload.totalDynamicCount)
        if (totalDynamicCount !== null) {
          this.sourceShopStats.newArrivalCount = totalDynamicCount
        }
        const totalProductCount = this.getValidSourceCount(payload.allTotal, payload.totalProductCount, payload.productCount)
        if (totalProductCount !== null) {
          this.sourceShopStats.totalProductCount = totalProductCount
        }
        this.mergeSourceShopInfo(this.extractSourceShopInfo(payload))
        this.sourceShopStatsLoaded = this.getValidSourceCount(this.sourceShopStats.totalProductCount) !== null &&
            this.getValidSourceCount(this.sourceShopStats.newArrivalCount) !== null
      } catch (error) {
        console.warn('[moveProducts] loadSourceShopStats failed:', error)
      }
    },
    async switchContentTab(tab) {
      if (this.contentTab === tab) {
        this.scheduleMeasureSearchAnchor()
        return
      }
      this.contentTab = tab
      // #7: 切换 tab 不再强制渐进式全量扫描——商品多时逐条扫描会长时间占用
      // searchLoadingAll 并阻塞 loadMore，导致"置顶后上滑下滑加载不出商品"。
      // 无搜索/筛选条件时走普通分页加载，滚动即可 loadMore；有搜索条件时
      // 仍按需走渐进式搜索（searchAllProductsProgressively 已按页批量提速）。
      await this.runProductQuery({
        resetSelection: true,
        forceProgressive: false,
        syncSearchKeyword: false
      })
      this.scheduleMeasureSearchAnchor()
    },
    buildProductQueryParams(cursor = null, options = {}) {
      const {
        ignoreKeyword = false,
        ignoreTagFilter = false,
        ignoreDateRange = false
      } = options || {}
      const listType = this.getCurrentProductListType()
      const tagId = ignoreTagFilter ? null : (this.activeTagFilter ? this.activeTagFilter.tagId : null)
      const title = ignoreKeyword ? '' : (this.searchKeyword || '').trim()
      const startDate = ignoreDateRange ? '' : (this.searchFilters.startDate || '')
      const endDate = ignoreDateRange ? '' : (this.searchFilters.endDate || '')
      const pageNum = this.searchFilters.pageNum || 0
      this.searchFilters.pageNum = Number(pageNum) + 1
      return {
        listType,
        cursor,
        tagId,
        title,
        startDate,
        endDate
      }
    },
    shouldUseProgressiveSearch() {
      return !!(this.getNormalizedAppliedSearchKeyword() || this.hasSearchDateRange)
    },
    isRequestSuccess(res) {
      return !!(res && (res.success || res.code === 200))
    },
    getRequestMessage(res, fallback = '请求失败') {
      return (res && (res.message || res.msg)) || fallback
    },
    normalizeMoveWsPayload(message) {
      if (!message || typeof message !== 'object') return {}
      if (message.payload && typeof message.payload === 'object') {
        return message.payload
      }
      return message
    },
    extractMoveProductsFromPayload(payload) {
      const source = payload && typeof payload === 'object' ? payload : {}
      if (Array.isArray(source.data)) return source.data
      if (Array.isArray(source.products)) return source.products
      if (Array.isArray(source.items)) return source.items
      if (source.data && typeof source.data === 'object') {
        if (Array.isArray(source.data.products)) return source.data.products
        if (Array.isArray(source.data.items)) return source.data.items
      }
      if (source.data && typeof source.data === 'object' && !Array.isArray(source.data)) {
        return [source.data]
      }
      if (source.product && typeof source.product === 'object') return [source.product]
      return []
    },
    extractMoveSuccessCountFromPayload(payload) {
      const source = payload && typeof payload === 'object' ? payload : {}
      const countKeys = [
        'successCount',
        'success_count',
        'completedCount',
        'completed_count',
        'completeCount',
        'complete_count',
        'finishedCount',
        'finished_count',
        'movedCount',
        'moved_count',
        'current'
      ]
      for (let i = 0; i < countKeys.length; i += 1) {
        const key = countKeys[i]
        const value = Number(source[key])
        if (Number.isFinite(value) && value >= 0) {
          return value
        }
      }
      if (source.data && typeof source.data === 'object' && !Array.isArray(source.data)) {
        for (let i = 0; i < countKeys.length; i += 1) {
          const key = countKeys[i]
          const value = Number(source.data[key])
          if (Number.isFinite(value) && value >= 0) {
            return value
          }
        }
      }
      const productList = this.extractMoveProductsFromPayload(source)
      if (productList.length > 0) return productList.length
      return null
    },
    mergeMovedProducts(products) {
      if (!Array.isArray(products) || products.length === 0) return
      const merged = Array.isArray(this.movedProducts) ? this.movedProducts.slice() : []
      const keyIndexMap = {}
      for (let i = 0; i < merged.length; i += 1) {
        const item = merged[i] || {}
        const itemKey = item.id || item.productId || item.numIid || item.itemId || ''
        if (itemKey !== '') {
          keyIndexMap[String(itemKey)] = i
        }
      }
      products.forEach((item) => {
        if (!item || typeof item !== 'object') return
        const itemKey = item.id || item.productId || item.numIid || item.itemId || ''
        if (itemKey !== '' && keyIndexMap[String(itemKey)] !== undefined) {
          merged.splice(keyIndexMap[String(itemKey)], 1, item)
          return
        }
        if (itemKey !== '') {
          keyIndexMap[String(itemKey)] = merged.length
        }
        merged.push(item)
      })
      this.movedProducts = merged
    },
    // ---------- #17 本地已搬家标记 ----------
    getMovedStorageKey() {
      return `move_moved_products_${this.albumId || 'default'}`
    },
    // 与 mergeMovedProducts 保持一致的商品唯一键回退链
    getProductUniqueKey(p) {
      if (!p || typeof p !== 'object') return ''
      return String(p.id || p.productId || p.numIid || p.itemId || '')
    },
    loadMovedMap() {
      const raw = uni.getStorageSync(this.getMovedStorageKey())
      let map = {}
      if (raw && typeof raw === 'object' && !Array.isArray(raw)) {
        map = raw
      }
      this.movedMap = map
      this.refreshMovedBadges()
    },
    persistMovedMap() {
      try {
        uni.setStorageSync(this.getMovedStorageKey(), this.movedMap)
      } catch (e) {
        // localStorage 满等异常不阻塞搬家
      }
    },
    // 搬家成功后记录后端确认搬成功的商品
    recordMovedProducts(items) {
      if (!Array.isArray(items) || items.length === 0) return
      const map = Object.assign({}, this.movedMap)
      const now = Date.now()
      items.forEach((item) => {
        const key = this.getProductUniqueKey(item)
        if (key === '') return
        map[key] = {
          id: key,
          movedAt: now
        }
      })
      this.movedMap = map
      this.persistMovedMap()
      this.refreshMovedBadges()
    },
    getProductMovedAt(p) {
      if (!p || typeof p !== 'object') return null
      const key = this.getProductUniqueKey(p)
      if (key === '') return null
      const rec = this.movedMap[key]
      return rec && rec.movedAt ? rec.movedAt : null
    },
    // 刷新已加载商品上的 _movedAt 角标标记
    refreshMovedBadges() {
      if (!Array.isArray(this.products)) return
      const map = this.movedMap || {}
      for (let i = 0; i < this.products.length; i += 1) {
        const p = this.products[i]
        if (!p || typeof p !== 'object') continue
        const key = this.getProductUniqueKey(p)
        const rec = key !== '' ? map[key] : null
        const val = rec && rec.movedAt ? rec.movedAt : null
        if (p._movedAt !== val) {
          this.$set(p, '_movedAt', val)
        }
      }
      this.$forceUpdate()
    },
    getMovedTimeText(movedAt) {
      if (!movedAt) return ''
      const diff = Date.now() - movedAt
      if (diff < 0) return ''
      const minutes = Math.floor(diff / 60000)
      if (minutes < 1) return '刚刚'
      if (minutes < 60) return minutes + '分钟前'
      const hours = Math.floor(minutes / 60)
      if (hours < 24) return hours + '小时前'
      const days = Math.floor(hours / 24)
      if (days < 30) return days + '天前'
      const months = Math.floor(days / 30)
      if (months < 12) return months + '个月前'
      return Math.floor(months / 12) + '年前'
    },
    formatSyncTime(syncTime) {
      if (!syncTime) return ''
      const ts = typeof syncTime === 'number' ? syncTime : new Date(syncTime).getTime()
      if (isNaN(ts)) return ''
      const d = new Date(ts)
      const pad = n => n < 10 ? '0' + n : '' + n
      return (d.getMonth() + 1) + '/' + pad(d.getDate()) + ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes())
    },
    async loadLastMoveTime() {
      const userId = this.userId
      const resourceUrl = this.getInputText(this.resourceUrl).trim()
      const requestId = (this._lastMoveTimeRequestId || 0) + 1
      this._lastMoveTimeRequestId = requestId
      this.lastMoveTimeText = ''
      if (!userId || !resourceUrl) return
      try {
        const res = await querySingleMoveLastDone(resourceUrl)
        if (requestId !== this._lastMoveTimeRequestId
            || String(userId) !== String(this.userId)
            || resourceUrl !== this.getInputText(this.resourceUrl).trim()) return
        const data = res && res.success && res.data
        // 旧后台只返回账号最近一次记录，不能把其他来源的时间放到本店。
        if (!data || !data.hasLastDone || this.getInputText(data.resourceUrl).trim() !== resourceUrl) return
        this.lastMoveTimeText = this.formatSyncTime(data.lastDoneTime)
      } catch (e) {
        console.error('loadLastMoveTime error:', e)
      }
    },
    async loadLastOneKeyMoveTime() {
      const userId = this.userId
      const resourceUrl = this.getInputText(this.resourceUrl).trim()
      const requestId = (this._lastOneKeyMoveTimeRequestId || 0) + 1
      this._lastOneKeyMoveTimeRequestId = requestId
      this.lastOneKeyMoveTimeText = ''
      if (!userId || !resourceUrl) return
      try {
        const res = await queryLatestCompletedTask(userId, resourceUrl)
        if (requestId !== this._lastOneKeyMoveTimeRequestId
            || String(userId) !== String(this.userId)
            || resourceUrl !== this.getInputText(this.resourceUrl).trim()) return
        const record = res && res.success && res.data
        if (!record || this.getInputText(record.taskUrl).trim() !== resourceUrl
            || String(record.userId) !== String(userId)) return
        this.lastOneKeyMoveTimeText = this.formatSyncTime(record.endTime)
      } catch (e) {
        console.error('loadLastOneKeyMoveTime error:', e)
      }
    },
    clearMovedProducts() {
      this.movedMap = {}
      try {
        uni.removeStorageSync(this.getMovedStorageKey())
      } catch (e) {
        // 忽略清除异常
      }
      this.refreshMovedBadges()
    },
    handleClearMovedProducts() {
      const count = this.movedCount
      if (count <= 0) return
      const self = this
      uni.showModal({
        title: '清空已搬家标记',
        content: `将清除本店 ${count} 件商品的已搬家标记，清除后这些商品会显示为未搬家，确定继续？`,
        confirmText: '清空',
        confirmColor: '#e64340',
        success(res) {
          if (res.confirm) {
            self.clearMovedProducts()
            uni.showToast({
              title: '已清空标记',
              icon: 'none'
            })
          }
        }
      })
    },
    normalizeKeyword(value) {
      return String(value || '')
          .toLowerCase()
          .replace(/\s+/g, '')
          .replace(/[^\u4e00-\u9fa5a-z0-9]/gi, '')
    },
    createProductSearchContext(keyword = this.searchKeyword, options = {}) {
      const {ignoreTagFilter = false} = options || {}
      const normalizedKeyword = this.normalizeKeyword(keyword)
      const keywordTokens = normalizedKeyword
          ? String(keyword || '')
              .toLowerCase()
              .split(/\s+/)
              .map(item => this.normalizeKeyword(item))
              .filter(Boolean)
          : []
      const activeTagFilter = ignoreTagFilter ? null : (this.activeTagFilter || null)
      return {
        keyword: String(keyword || ''),
        normalizedKeyword,
        keywordTokens,
        startDate: this.searchFilters.startDate || '',
        endDate: this.searchFilters.endDate || '',
        filterId: activeTagFilter ? String(activeTagFilter.tagId || '').trim() : '',
        filterName: activeTagFilter ? this.normalizeKeyword(activeTagFilter.tagName || '') : ''
      }
    },
    getProductSearchMeta(product, context = {}) {
      if (!product || typeof product !== 'object') {
        return {
          searchTextRaw: '',
          searchTextNormalized: '',
          dateValue: '',
          tagIds: [],
          tagNamesNormalized: [],
          tagText: '',
          searchTextReady: true,
          dateReady: true,
          tagInfoReady: true
        }
      }
      const cacheKey = '__moveSearchMeta'
      let meta = product[cacheKey]
      if (!meta || meta.version !== 1) {
        meta = {
          version: 1,
          searchTextRaw: '',
          searchTextNormalized: '',
          dateValue: '',
          tagIds: [],
          tagNamesNormalized: [],
          tagText: '',
          searchTextReady: false,
          dateReady: false,
          tagInfoReady: false
        }
        try {
          Object.defineProperty(product, cacheKey, {
            value: meta,
            enumerable: false,
            configurable: true,
            writable: true
          })
        } catch (error) {
          product[cacheKey] = meta
        }
      }

      const needKeywordText = !!context.normalizedKeyword
      const needDateValue = !!(context.startDate || context.endDate)
      const needTagInfo = !!(context.filterId || context.filterName || context.normalizedKeyword)
      const buildTagInfo = () => {
        if (meta.tagInfoReady) return
        const tagSources = [
          product.tags,
          product.tagList,
          product.productTags,
          product.labels,
          product.tagName
        ]
        const tagIds = []
        const tagNames = []
        const tagNamesNormalized = []
        const seenTagIds = new Set()
        const seenTagNames = new Set()
        tagSources.forEach(source => {
          this.getProductTagFilterCandidates(source).forEach(candidate => {
            const value = String(candidate || '').trim()
            if (!value || seenTagIds.has(value)) return
            seenTagIds.add(value)
            tagIds.push(value)
          })
          this.getTagNamesFromValue(source).forEach(name => {
            const normalized = this.normalizeKeyword(name)
            if (!normalized || seenTagNames.has(normalized)) return
            seenTagNames.add(normalized)
            tagNames.push(name)
            tagNamesNormalized.push(normalized)
          })
        })
        meta.tagIds = tagIds
        meta.tagNamesNormalized = tagNamesNormalized
        meta.tagText = this.joinAttributeTexts(tagNames)
        meta.tagInfoReady = true
      }

      if (needDateValue && !meta.dateReady) {
        meta.dateValue = this.getProductDateValue(product)
        meta.dateReady = true
      }

      if (needTagInfo && !meta.tagInfoReady) {
        buildTagInfo()
      }

      if (needKeywordText && !meta.searchTextReady) {
        buildTagInfo()
        const attributeText = this.getProductAttributeText(product)
        const priceText = this.getProductPriceText(product)
        const tagText = meta.tagInfoReady ? meta.tagText : this.getProductTagText(product)
        const searchTextRaw = [
          product && product.title,
          product && product.remark,
          product && product.description,
          product && product.categoryName,
          tagText,
          attributeText,
          priceText,
          product && product.id
        ].filter(Boolean).join(' ')
        meta.searchTextRaw = searchTextRaw
        meta.searchTextNormalized = this.normalizeKeyword(searchTextRaw)
        meta.searchTextReady = true
      }

      return meta
    },
    matchesProductKeyword(product, keywordOrContext) {
      const context = keywordOrContext && typeof keywordOrContext === 'object'
          ? keywordOrContext
          : this.createProductSearchContext(keywordOrContext)
      if (!context.normalizedKeyword) return true
      const searchMeta = this.getProductSearchMeta(product, context)
      const searchText = searchMeta.searchTextNormalized
      if (!searchText) return false
      if (searchText.includes(context.normalizedKeyword)) return true
      if (context.keywordTokens.length > 1) {
        return context.keywordTokens.every(token => searchText.includes(token))
      }
      return false
    },
    async runProductQuery(options = {}) {
      const {
        resetSelection = false,
        forceProgressive = false,
        syncSearchKeyword = false,
        silentLoadRemaining = false,
        preserveScroll = false,
        resetScrollTop = this.contentTabsThresholdReady
            ? this.contentTabsScrollThreshold
            : this.getSearchAnchorFallbackTop()
      } = options
      if (syncSearchKeyword) {
        this.syncSearchKeywordFromInput()
      }
      const canForceProgressive = forceProgressive && !this.activeTagFilter && !this.hasSearchDateRange && !this.getNormalizedAppliedSearchKeyword()
      const useProgressiveSearch = canForceProgressive || this.shouldUseProgressiveSearch()
      const filters = this.searchFilters || {}
      const queryKey = JSON.stringify([
        this.albumId, this.getCurrentProductListType(), this.getNormalizedAppliedSearchKeyword(),
        this.activeTagFilter ? this.activeTagFilter.tagId : null,
        filters.startDate || '', filters.endDate || '', filters.migratedOnly || '', !!useProgressiveSearch
      ])
      const activeQuery = this._pendingProductQuery
      // 连点相同搜索时复用正在执行的查询，避免清空列表并作废首个请求。
      if (activeQuery && activeQuery.key === queryKey && this.isProductQueryTaskActive(activeQuery.requestId)) {
        return activeQuery.promise
      }
      if (resetSelection) {
        this._selectedIds = {}
        this._selectedCount = 0
        this._selectionVersion++
        this.selectAllMode = 'none'
        if (this.renderTimer) {
          clearTimeout(this.renderTimer)
          this.renderTimer = null
        }
      }
      // #8: 条件查询从结果区首屏开始；同一结果刷新可显式保留位置，追加仍走 loadMore。
      if (!preserveScroll) this.searchResultsScrollTop = resetScrollTop
      const gestureVersion = this._listGestureVersion || 0
      const preservedScrollTop = preserveScroll ? (this.productListScrollTop || 0) : resetScrollTop
      const minimumItems = preserveScroll && preservedScrollTop > 0
          ? Math.min(this.products.length, this.renderLimit || this.products.length)
          : 0
      let pendingQuery
      if (useProgressiveSearch) {
        pendingQuery = this.searchAllProductsProgressively(false, {minimumItems, resetProducts: !preserveScroll, resetScrollTop})
      } else {
        pendingQuery = this.loadProducts({
          silentLoadRemaining,
          minimumItems,
          resetProducts: !preserveScroll,
          resetScrollTop,
        })
      }
      const requestId = this._productQueryTaskId || 0
      const queryRecord = {key: queryKey, requestId, promise: pendingQuery}
      this._pendingProductQuery = queryRecord
      try {
        await pendingQuery
        if (!this.isProductQueryTaskActive(requestId)) return
        this.restoreScrollPosition(preservedScrollTop, requestId, gestureVersion, !preserveScroll)
      } finally {
        // 旧词查询结束时不能清掉后来新词的记录；失败后也允许重新点击。
        if (this._pendingProductQuery === queryRecord) this._pendingProductQuery = null
      }
    },
    async reloadProducts() {
      if (this.hasActiveQueryConditions) {
        await this.runProductQuery({
          resetSelection: true,
          syncSearchKeyword: false,
          preserveScroll: false
        })
        return
      }
      await this.loadProducts()
    },
    async searchAllProductsProgressively(ignoreKeyword, options = {}) {
      const requestId = this.beginProductQueryTask()
      const minimumItems = Math.max(1, Number(options.minimumItems) || 1)
      let scannedCount = 0
      let matchedCount = 0
      const searchContext = this.createProductSearchContext(this.searchKeyword, {
        ignoreTagFilter: true
      })
      const actionText = this.getProgressiveSearchActionText()
      this.startListQueryState({
        message: this.buildProgressiveSearchMessage(scannedCount, matchedCount),
        searchLoadingAll: true,
        loading: false,
        resetProducts: !!options.resetProducts,
        resetScrollTop: options.resetScrollTop
      })
      const baseParams = this.buildProductQueryParams(null, {
        ignoreKeyword: !!ignoreKeyword
      })
      let nextCursor = null
      let canLoadMore = true
      let pageNum = 1
      const matchedProducts = []
      try {
        while (canLoadMore) {
          if (!this.isProductQueryTaskActive(requestId)) return
          const requestParams = {
            ...baseParams,
            cursor: nextCursor,
            page: pageNum
          }
          const res = await getProducts(this.albumId, requestParams)
          if (!this.isProductQueryTaskActive(requestId)) return
          if (!this.isRequestSuccess(res)) {
            throw new Error(this.getRequestMessage(res, '获取商品失败'))
          }
          this.hasLoadedProductsOnce = true
          const payload = res.data || {}
          const pageItems = this.getPayloadItems(payload)
          scannedCount += pageItems.length
          this.applySourceShopPayload(payload, {
            listType: requestParams.listType
          })
          if (!this.sourceShopStatsLoaded) {
            this.loadSourceShopStats()
          }
          // #7/#13: 按页批量收集匹配商品后一次性 push，避免逐条 flush 渲染导致
          // 商品多时（>200）扫描极慢、searchLoadingAll 长时间占位、滚动加载更多被阻塞
          const matchedItems = []
          for (let i = 0; i < pageItems.length; i++) {
            if (!this.isProductQueryTaskActive(requestId)) return
            const product = pageItems[i]
            if (!this.matchesProductSearchConditions(product, searchContext)) continue
            matchedItems.push(product)
          }
          if (matchedItems.length > 0) {
            matchedProducts.push(...matchedItems)
            matchedCount += matchedItems.length
          }
          this.selectMsg = this.buildProgressiveSearchMessage(scannedCount, matchedCount)
          await this.flushProgressiveSearchRender()
          nextCursor = payload.nextCursor || null
          canLoadMore = !!payload.isLoadMore && !!nextCursor
          if (matchedItems.length === 0 || matchedCount >= minimumItems || !canLoadMore) break
          pageNum++
        }
        if (!this.isProductQueryTaskActive(requestId)) return
        // 补齐原来已显示的数量后再替换，避免第一批结果把中间位置挤回前面。
        this.products = matchedProducts
        this.renderLimit = Math.max(300, minimumItems)
        this.scheduleInitialDetailPreviewWarmup(matchedProducts)
        this.nextCursor = nextCursor
        this.isLoadMore = !!canLoadMore
        this.paginationNeedsContinue = matchedCount === 0 && this.isLoadMore
        if (this.paginationNeedsContinue) this._paginationPausedGesture = this._listGestureVersion || 0
        this.page = pageNum
        this.selectMsg = matchedCount > 0
            ? `${actionText}完成，共命中 ${matchedCount} 条商品`
            : `未${actionText}到符合条件的商品`
      } catch (e) {
        if (!this.isProductQueryTaskActive(requestId)) return
        this.loadError = this.getRequestMessage(e, '网络请求失败，请稍后重试')
        console.error('searchAllProductsProgressively error:', e)
      } finally {
        this.finishListQueryState(requestId, {
          measureAnchor: true
        })
        this._recalcBottomSpacer()
      }
    },
    getSearchInputValue(input) {
      if (input && typeof input === 'object' && input.detail) {
        const detailValue = input.detail.value
        return detailValue === undefined || detailValue === null ? '' : String(detailValue)
      }
      if (input === undefined || input === null) return ''
      return String(input)
    },
    handleSearchInput(e) {
      const nextValue = this.getSearchInputValue(e)
      const hadSearchState = !!(
          (this.searchInputKeyword || '').trim() ||
          (this.searchKeyword || '').trim() ||
          this.activeTagFilter ||
          this.hasSearchDateRange
      )
      this.searchInputKeyword = nextValue
      if (nextValue !== '' || !hadSearchState) return nextValue
      this.clearSearchConditions().catch(error => {
        console.error('clearSearchConditions error:', error)
      })
      return nextValue
    },
    async applySearchKeyword(event) {
      // 原生键盘确认携带的是最终输入值，不能只依赖之前的 input 事件。
      if (event && event.detail && typeof event.detail.value === 'string') {
        this.searchInputKeyword = this.getSearchInputValue(event)
      }
      if (!(this.searchInputKeyword || '').trim()) {
        return
      }
      const resetScrollTop = this.contentTabsThresholdReady
          ? this.contentTabsScrollThreshold
          : this.getSearchAnchorFallbackTop()
      this.searchResultsScrollTop = resetScrollTop
      await this.runProductQuery({
        resetSelection: true,
        syncSearchKeyword: true,
        preserveScroll: false,
        resetScrollTop
      })
    },
    handleProductListScroll(event) {
      const previousScrollTop = this.productListScrollTop
      const scrollTop = Number(event && event.detail ? event.detail.scrollTop : 0) || 0
      this.productListScrollTop = scrollTop
      const scrollHeight = Number(event && event.detail ? event.detail.scrollHeight : 0) || 0
      const viewportHeight = this.productListViewportHeight
      // H5组件首次滚动可能不发触底事件，按实际距离补一次，loadMore会挡住重复请求。
      if (scrollTop > previousScrollTop && viewportHeight > 0 && scrollHeight > 0
          && scrollTop + viewportHeight + 200 >= scrollHeight && !this.loadMoreError) {
        this.handleProductListBottom(false)
      }
    },
    handleProductListBottom(fromUser = true) {
      if (this.paginationNeedsContinue || this.loadMoreError) {
        if (!fromUser) return
        // 空页/错误必须等下一次上拉，当前手势的 touchend 不能再次连发请求。
        if (this._listGestureVersion !== undefined && this._paginationPausedGesture === this._listGestureVersion) return
      }
      this._bottomLoadRequested = true
      if (this.loading || this.searchLoadingAll || this.loadingMore) return
      if (this._growRenderLimitIfNeeded()) return
      this._bottomLoadRequested = false
      this.paginationNeedsContinue = false
      this.loadMore()
    },
    checkProductListBottom(fromUser = false) {
      if (this._searchAnchorMeasureDisposed) return
      const requestId = this._productQueryTaskId || 0
      if (this._bottomCheckPending) {
        const queued = this._bottomCheckQueued
        this._bottomCheckQueued = {
          requestId,
          fromUser: fromUser || !!(queued && queued.requestId === requestId && queued.fromUser)
        }
        return
      }
      this._bottomCheckPending = true
      this.$nextTick(() => {
        const query = uni.createSelectorQuery().in(this)
        query.select('.product-list').boundingClientRect()
        query.select('.scroll-content-inner').boundingClientRect()
        query.exec(res => {
          this._bottomCheckPending = false
          const queued = this._bottomCheckQueued
          this._bottomCheckQueued = null
          if (this._searchAnchorMeasureDisposed) return
          const currentRequestId = this._productQueryTaskId || 0
          const hasCurrentQueuedGesture = queued && queued.requestId === currentRequestId
          const viewport = res && res[0]
          const content = res && res[1]
          // 同一查询已确认触底就立即加载；连续上拉不能不断丢弃有效结果、等手停了才请求。
          if (requestId === currentRequestId && viewport && content && viewport.height
              && content.bottom - viewport.bottom <= 200) {
            this.handleProductListBottom(fromUser || !!(hasCurrentQueuedGesture && queued.fromUser))
            return
          }
          // 尚未测到触底时补测新手势；旧搜索的结果不能用于新查询。
          if (hasCurrentQueuedGesture) {
            this.checkProductListBottom(queued.fromUser || (requestId === currentRequestId && fromUser))
            return
          }
          if (requestId !== currentRequestId) return
          if (!viewport || !content || !viewport.height) return
          this._bottomLoadRequested = false
        })
      })
    },
    handleProductListTouchStart(event) {
      this._listGestureVersion = (this._listGestureVersion || 0) + 1
      const touch = event && event.touches && event.touches[0]
      this._listTouchStartY = touch ? touch.clientY : null
    },
    handleProductListScrollEnd(event) {
      const touch = event && event.changedTouches && event.changedTouches[0]
      const movedUp = touch && this._listTouchStartY != null
          ? this._listTouchStartY - touch.clientY > 8
          : !event
      if (movedUp) this.checkProductListBottom(true)
    },
    retryLoadMore() {
      this._listGestureVersion = (this._listGestureVersion || 0) + 1
      this.handleProductListBottom(true)
    },
    measureSearchAnchor(onMeasured) {
      const requestId = this._productQueryTaskId || 0
      const query = uni.createSelectorQuery().in(this)
      query.select('.product-list').boundingClientRect()
      query.select('.content-tabs-row').boundingClientRect()
      query.select('.product-list').scrollOffset()
      query.exec(res => {
        if (this._searchAnchorMeasureDisposed || requestId !== (this._productQueryTaskId || 0)) return
        const listRect = res && res[0]
        const tabsRect = res && res[1]
        const offset = res && res[2]
        if (listRect) this.productListViewportHeight = Number(listRect.height) || 0
        if (!listRect || !tabsRect || !offset) return
        // 同批测量的坐标和 scrollTop 配对；输入框吸顶后不再拿它计算显隐阈值。
        this.contentTabsScrollThreshold = Math.max(0, tabsRect.top - listRect.top + (Number(offset.scrollTop) || 0))
        this.contentTabsThresholdReady = true
        if (typeof onMeasured === 'function') onMeasured()
      })
    },
    async clearSearchConditions() {
      this.resetSearchConditionsState()
      await this.runProductQuery({
        resetSelection: true,
        syncSearchKeyword: false
      })
      this.scheduleMeasureSearchAnchor()
    },
    async removeTagFilter() {
      this.activeTagFilter = null
      if (this.hasActiveQueryConditions) {
        await this.runProductQuery({
          resetSelection: true,
          syncSearchKeyword: true
        })
      } else {
        this.resetSearchConditionsState()
        await this.runProductQuery({
          resetSelection: true,
          syncSearchKeyword: false
        })
      }
      this.scheduleMeasureSearchAnchor()
    },
    async removeDateRangeFilter() {
      this.setSearchFilters({ ...this.searchFilters, startDate: '', endDate: '' })
      if (this.hasActiveQueryConditions) {
        await this.runProductQuery({
          resetSelection: true,
          syncSearchKeyword: true
        })
      } else {
        this.resetSearchConditionsState()
        await this.runProductQuery({
          resetSelection: true,
          syncSearchKeyword: false
        })
      }
      this.scheduleMeasureSearchAnchor()
    },
    async removeMigratedFilter() {
      this.setSearchFilters({ ...this.searchFilters, migratedOnly: '' })
      if (this.hasActiveQueryConditions) {
        await this.runProductQuery({
          resetSelection: true,
          syncSearchKeyword: true
        })
      } else {
        this.resetSearchConditionsState()
        await this.runProductQuery({
          resetSelection: true,
          syncSearchKeyword: false
        })
      }
      this.scheduleMeasureSearchAnchor()
    },
    openSearchPanel() {
      this.setSearchPanelForm(this.searchFilters)
      this.showSearchPanel = true
    },
    closeSearchPanel() {
      this.showSearchPanel = false
    },
    closeDropdown() {
      this.showDropdown = false
    },
    onSearchDateChange(field, event) {
      this.setSearchPanelForm({
        ...this.searchPanelForm,
        [field]: event && event.detail ? event.detail.value : ''
      })
    },
    onSearchMigratedChange(value) {
      this.setSearchPanelForm({
        ...this.searchPanelForm,
        migratedOnly: value
      })
    },
    applySearchShortcut(type) {
      const now = new Date()
      let start = ''
      let end = ''
      switch (type) {
        case 'today':
          start = this.formatDateValue(now)
          end = start
          break
        case 'yesterday': {
          const yesterday = this.shiftDate(now, -1)
          start = this.formatDateValue(yesterday)
          end = start
          break
        }
        case 'thisMonth':
          start = this.formatDateValue(this.startOfMonth(now))
          end = this.formatDateValue(this.endOfMonth(now))
          break
        case 'lastMonth': {
          const lastMonth = new Date(now.getFullYear(), now.getMonth() - 1, 1)
          start = this.formatDateValue(this.startOfMonth(lastMonth))
          end = this.formatDateValue(this.endOfMonth(lastMonth))
          break
        }
        case 'thisYear':
          start = this.formatDateValue(this.startOfYear(now))
          end = this.formatDateValue(this.endOfYear(now))
          break
        case 'lastYear': {
          const lastYear = new Date(now.getFullYear() - 1, 0, 1)
          start = this.formatDateValue(this.startOfYear(lastYear))
          end = this.formatDateValue(this.endOfYear(lastYear))
          break
        }
        default:
          break
      }
      this.setSearchPanelForm({
        ...this.searchPanelForm,
        startDate: start,
        endDate: end
      })
    },
    resetSearchPanel() {
      this.setSearchPanelForm()
    },
    confirmSearchPanel() {
      let {
        startDate,
        endDate,
        migratedOnly
      } = this.searchPanelForm
      if (startDate && endDate && startDate > endDate) {
        const tmp = startDate
        startDate = endDate
        endDate = tmp
      }
      const nextFilters = {
        startDate,
        endDate,
        migratedOnly: migratedOnly || ''
      }
      const currentFilters = this.searchFilters || {}
      const hasKeywordChanged = this.hasPendingSearchKeywordChange()
      this.setSearchFilters(nextFilters)
      this.showSearchPanel = false
      if (
          (currentFilters.startDate || '') === nextFilters.startDate &&
          (currentFilters.endDate || '') === nextFilters.endDate &&
          (currentFilters.migratedOnly || '') === nextFilters.migratedOnly &&
          !hasKeywordChanged
      ) {
        return
      }
      this.runProductQuery({
        resetSelection: true,
        syncSearchKeyword: true
      })
    },
    isDateGroupCollapsed(date) {
      return !!this.collapsedDateGroups[date]
    },
    toggleDateGroup(date) {
      const nextGroups = Object.assign({}, this.collapsedDateGroups)
      if (nextGroups[date]) {
        delete nextGroups[date]
      } else {
        nextGroups[date] = true
      }
      this.collapsedDateGroups = nextGroups
      this.saveDateGroupCollapseState()
      this._recalcBottomSpacer()
    },
    getProductDateLabel(product) {
      if (product && product.isTop === 1) return '置顶'
      return this.tsToDate(this.resolveProductTimestamp(product))
    },
    getProductSearchText(product) {
      return this.getProductSearchMeta(product, {normalizedKeyword: true}).searchTextRaw
    },
    extractDisplayText(value) {
      if (value === undefined || value === null) return ''
      if (Array.isArray(value)) {
        return value.map(item => this.extractDisplayText(item)).filter(Boolean).join(' / ')
      }
      if (typeof value === 'object') {
        const candidates = [
          value.text,
          value.label,
          value.name,
          value.value,
          value.price,
          value.content
        ]
        for (let i = 0; i < candidates.length; i++) {
          const next = this.extractDisplayText(candidates[i])
          if (next) return next
        }
        return ''
      }
      const text = String(value).trim()
      return text === '' ? '' : text
    },
    joinAttributeTexts(values = []) {
      const uniqueTexts = []
      values.forEach(item => {
        const text = String(item || '').trim()
        if (!text) return
        if (!uniqueTexts.includes(text)) {
          uniqueTexts.push(text)
        }
      })
      return uniqueTexts.join(' / ')
    },
    getTagNamesFromValue(source) {
      const parsed = this.parseStructuredValue(source)
      const value = parsed !== null ? parsed : source
      if (value === undefined || value === null) return []

      if (Array.isArray(value)) {
        return Array.from(new Set(value.map(item => {
          if (!item) return ''
          if (typeof item === 'object') {
            return this.extractDisplayText(
                item.tagName ||
                item.name ||
                item.label ||
                item.categoryName
            )
          }
          return this.extractDisplayText(item)
        }).filter(Boolean)))
      }

      if (typeof value === 'object') {
        const singleTagName = this.extractDisplayText(
            value.tagName ||
            value.name ||
            value.label ||
            value.categoryName
        )
        return singleTagName ? [singleTagName] : []
      }

      const text = this.extractDisplayText(value)
      return text ? [text] : []
    },
    getProductTagText(product) {
      if (!product || typeof product !== 'object') return ''
      const tagSources = [
        product.tags,
        product.tagList,
        product.productTags,
        product.labels,
        product.tagName
      ]
      const tagNames = []
      tagSources.forEach(source => {
        this.getTagNamesFromValue(source).forEach(name => {
          if (!tagNames.includes(name)) {
            tagNames.push(name)
          }
        })
      })
      return this.joinAttributeTexts(tagNames)
    },
    getProductAttributeItems(product) {
      if (!product || typeof product !== 'object') return []
      const tagSources = [
        product.tags,
        product.tagList,
        product.productTags,
        product.labels,
        product.tagName
      ]
      const tagNames = []
      tagSources.forEach(source => {
        this.getTagNamesFromValue(source).forEach(name => {
          if (!tagNames.includes(name)) {
            tagNames.push(name)
          }
        })
      })
      if (tagNames.length > 0) return tagNames
      if (this.getProductSkuItems(product).length > 0) return []

      const fallbackText = this.getProductAttributeText(product)
      if (!fallbackText) return []
      return fallbackText.split('/').map(item => String(item || '').trim()).filter(Boolean)
    },
    getProductSkuItems(product) {
      if (!product || typeof product !== 'object') return []
      const skuSources = [
        product.skus,
        product.skuList
      ]
      const skuNames = []
      skuSources.forEach(source => {
        const parsed = this.parseStructuredValue(source)
        const value = parsed !== null ? parsed : source
        if (!Array.isArray(value)) return
        value.forEach(item => {
          const name = this.extractDisplayText(
              item && typeof item === 'object'
                  ? (item.name || item.value || item.label || item.text)
                  : item
          )
          if (name && !skuNames.includes(name)) {
            skuNames.push(name)
          }
        })
      })
      return skuNames
    },
    hasProductAttributeContent(product) {
      return this.getProductAttributeItems(product).length > 0 || this.getProductSkuItems(product).length > 0
    },
    getProductAttributeToggleKey(product) {
      if (!product || typeof product !== 'object') return ''
      return String(product.id || product.productId || product.goodsId || product.itemId || '')
    },
    isProductAttributeExpanded(product) {
      const key = this.getProductAttributeToggleKey(product)
      if (!key) return false
      return !!this.productAttributeExpandedMap[key]
    },
    toggleProductAttribute(product) {
      const key = this.getProductAttributeToggleKey(product)
      if (!key) return
      this.$set(this.productAttributeExpandedMap, key, !this.productAttributeExpandedMap[key])
    },
    formatNamedAttribute(name, value) {
      const label = this.extractDisplayText(name)
      const text = this.extractDisplayText(value)
      if (!text) return ''
      return label ? `${label}: ${text}` : text
    },
    parseStructuredValue(source) {
      if (source === undefined || source === null) return null
      if (Array.isArray(source) || (source && typeof source === 'object')) {
        return source
      }
      if (typeof source !== 'string') return null
      const text = source.trim()
      if (!text) return null

      const tryParseJson = raw => {
        try {
          return JSON.parse(raw)
        } catch (error) {
          return null
        }
      }

      let parsed = tryParseJson(text)
      if (parsed !== null) return parsed

      if ((text.startsWith('"') && text.endsWith('"')) || (text.startsWith("'") && text.endsWith("'"))) {
        const unwrapped = text.slice(1, -1).trim()
        parsed = tryParseJson(unwrapped)
        if (parsed !== null) return parsed
      }

      const specParsed = parseSpec(text)
      if (Array.isArray(specParsed) && specParsed.length > 0) {
        if (!(specParsed.length === 1 && specParsed[0] === text)) {
          return specParsed
        }
      }

      return null
    },
    getCheckedOrAllChildrenNames(children = []) {
      const list = Array.isArray(children) ? children : []
      const selected = list.filter(item => item && (item.isChecked || item.checked || item.selected))
      const fallback = selected.length > 0 ? selected : list
      return fallback.map(item => {
        if (!item || typeof item !== 'object') return this.extractDisplayText(item)
        return this.extractDisplayText(
            item.name ||
            item.value ||
            item.label ||
            item.text ||
            item.specValue ||
            item.subSpecValue
        )
      }).filter(Boolean)
    },
    buildAttributeTextFromSpecList(specListSource, specDetailSource) {
      const specList = this.parseStructuredValue(specListSource)
      const specDetailList = this.parseStructuredValue(specDetailSource)
      const rawList = Array.isArray(specList) ? specList.filter(Boolean) : []
      const rawDetails = Array.isArray(specDetailList) ? specDetailList.filter(Boolean) : []
      if (!rawList.length && !rawDetails.length) return ''

      const normalizeName = value => this.extractDisplayText(value)
      const uniqueNames = values => Array.from(new Set((values || []).map(normalizeName).filter(Boolean)))
      const detailsForBuild = rawDetails.length ? rawDetails : rawList.filter(item => item && (item.specValue || item.subSpecValue))
      const ruleNames = uniqueNames(detailsForBuild.map(item => item && (item.specValue ?? item.ruleValue ?? item.value)))
      const colorNames = uniqueNames(detailsForBuild.map(item => item && (item.subSpecValue ?? item.colorValue)))

      const hasOptionShape = rawList.some(item => item && Array.isArray(item.children))
      const isRuleSpec = spec => {
        const key = normalizeName(spec && (spec.key || spec.title || spec.name))
        return key === 'rule' || key === 'spec' || key === 'size' || key === '规格' || key === '尺码' || key === '规则'
      }
      const isColorSpec = spec => {
        const key = normalizeName(spec && (spec.key || spec.title || spec.name))
        return key === 'color' || key === '颜色'
      }

      const texts = []
      if (hasOptionShape) {
        rawList.forEach(spec => {
          if (!spec || !Array.isArray(spec.children)) return
          const label = normalizeName(spec.title || spec.name || spec.label)
          const childNames = this.getCheckedOrAllChildrenNames(spec.children)
          if (!childNames.length) return
          if (isRuleSpec(spec) || isColorSpec(spec)) {
            texts.push(this.formatNamedAttribute(label, childNames.join(' / ')))
            return
          }
          texts.push(this.formatNamedAttribute(label, childNames.join(' / ')))
        })
      }

      if (!texts.length) {
        if (ruleNames.length) {
          texts.push(this.formatNamedAttribute('规格', ruleNames.join(' / ')))
        }
        if (colorNames.length) {
          texts.push(this.formatNamedAttribute('颜色', colorNames.join(' / ')))
        }
      }

      return this.joinAttributeTexts(texts)
    },
    formatAttributeChildren(source = {}) {
      if (!source || !Array.isArray(source.children) || source.children.length === 0) return ''
      const label = this.extractDisplayText(source.title || source.name || source.label)
      const values = this.getCheckedOrAllChildrenNames(source.children)
      if (values.length === 0) return ''
      const joinedValue = this.joinAttributeTexts(values)
      return label ? `${label}: ${joinedValue}` : joinedValue
    },
    formatAttributeObject(source = {}) {
      if (!source || typeof source !== 'object' || Array.isArray(source)) return ''
      if (source.tagName !== undefined) {
        const tagText = this.extractDisplayText(source.tagName)
        if (tagText) return tagText
      }
      const childText = this.formatAttributeChildren(source)
      if (childText) return childText

      const pairDefinitions = [
        ['specName', 'specValue'],
        ['subSpecName', 'subSpecValue'],
        ['skuName', 'skuValue'],
        ['attrName', 'attrValue'],
        ['attributeName', 'attributeValue'],
        ['propertyName', 'propertyValue'],
        ['propertiesName', 'propertiesValue'],
        ['groupName', 'groupValue'],
        ['name', 'value'],
        ['label', 'value'],
        ['title', 'value']
      ]
      const pairTexts = pairDefinitions.map(([nameKey, valueKey]) => {
        return this.formatNamedAttribute(source[nameKey], source[valueKey])
      }).filter(Boolean)
      if (pairTexts.length > 0) {
        return this.joinAttributeTexts(pairTexts)
      }

      const plainValues = [
        source.specValue,
        source.subSpecValue,
        source.skuValue,
        source.attrValue,
        source.attributeValue,
        source.propertyValue,
        source.propertiesValue,
        source.text,
        source.content,
        source.remark
      ].map(item => this.extractDisplayText(item)).filter(Boolean)
      if (plainValues.length > 0) {
        return this.joinAttributeTexts(plainValues)
      }

      return ''
    },
    formatProductAttributeValue(source) {
      if (source === undefined || source === null) return ''
      if (Array.isArray(source)) {
        const texts = source.map(item => this.formatProductAttributeValue(item)).filter(Boolean)
        return this.joinAttributeTexts(texts)
      }
      if (typeof source === 'object') {
        return this.formatAttributeObject(source)
      }
      if (typeof source === 'string') {
        const text = source.trim()
        if (!text) return ''
        const parsedValue = this.parseStructuredValue(text)
        if (parsedValue !== null && parsedValue !== text) {
          const structuredText = this.formatProductAttributeValue(parsedValue)
          if (structuredText) return structuredText
        }
        return text
      }
      return this.extractDisplayText(source)
    },
    collectFallbackAttributeTexts(source, options = {}) {
      const {
        depth = 0,
        maxDepth = 2,
        parentKey = ''
      } = options || {}
      if (!source || typeof source !== 'object' || depth > maxDepth) return []

      const result = []
      const includeKeyPattern = /(spec|sku|attr|property|variant|model)/i
      const excludeKeyPattern = /(price|stock|weight|image|video|detail|desc|remark|content|cursor|loading|avatar|title|name$|nickname|link|url|count|total|time|date|id$|code$)/i

      Object.keys(source).forEach(key => {
        const value = source[key]
        const combinedKey = parentKey ? `${parentKey}.${key}` : key
        const shouldCheckCurrent = includeKeyPattern.test(key) && !excludeKeyPattern.test(key)
        if (shouldCheckCurrent) {
          const text = this.formatProductAttributeValue(value)
          if (text) {
            result.push(text)
          }
        }

        if (value && typeof value === 'object') {
          const nested = this.collectFallbackAttributeTexts(value, {
            depth: depth + 1,
            maxDepth,
            parentKey: combinedKey
          })
          if (nested.length) {
            result.push(...nested)
          }
        }
      })

      return result
    },
    getProductAttributeText(product) {
      if (!product || typeof product !== 'object') return ''

      const attributeTexts = []
      const specText = this.buildAttributeTextFromSpecList(
          product.specList,
          product.specDetailList || product.skuList || product.specification
      )
      if (specText) {
        attributeTexts.push(specText)
      }

      const tagText = this.getProductTagText(product)
      if (tagText) {
        attributeTexts.push(`${tagText}`)
      }

      const candidates = [
        product && product.specification,
        product && product.specifications,
        product && product.spec,
        product && product.skuName,
        product && product.skuValue,
        product && product.model,
        product && product.attribute,
        product && product.attributes,
        product && product.attr,
        product && product.attrs,
        product && product.goodsAttribute,
        product && product.goodsAttributes,
        product && product.properties,
        product && product.propertyList,
        product && product.attributeList,
        product && product.attrList,
        product && product.specList,
        product && product.skuList,
        product && product.specDetailList
      ]
      for (let i = 0; i < candidates.length; i++) {
        const matched = this.formatProductAttributeValue(candidates[i])
        if (matched) {
          attributeTexts.push(matched)
        }
      }

      const fallbackTexts = this.collectFallbackAttributeTexts(product)
      if (fallbackTexts.length) {
        attributeTexts.push(...fallbackTexts)
      }
      return this.joinAttributeTexts(attributeTexts)
    },
    getProductPriceText(product) {
      const displayPrice = this.extractDisplayText(getDisplayPriceText(product))
      if (displayPrice) return displayPrice
      const candidates = [
        product && product.price,
        product && product.salePrice,
        product && product.price1,
        product && product.price2,
        product && product.price3,
        product && product.price4,
        product && product.purchasePrice,
        product && product.wholesalePrice,
        product && product.bundlePrice,
        product && product.dropshipPrice
      ]
      for (let i = 0; i < candidates.length; i++) {
        const matched = this.extractDisplayText(candidates[i])
        if (matched) return matched
      }
      return ''
    },
    getProductTimeText(product) {
      if (!product) return ''
      if (product.time) return product.time
      const ts = this.resolveProductTimestamp(product)
      if (ts) return this.getProductDateLabel(product)
      return ''
    },
    formatProductPrice(price) {
      const text = this.extractDisplayText(price)
      if (!text) return ''
      if (/^[¥￥$]/.test(text)) return text
      const numeric = parseFirstNumber(text)
      if (numeric === null && !/^\d/.test(text)) return text
      return `¥${text}`
    },
    getProductDetailUrl(product) {
      return this.extractDisplayText(product && product.detailUrl)
    },
    clearDetailPreviewTimer() {
      if (this._detailPreviewTimer) {
        clearTimeout(this._detailPreviewTimer)
        this._detailPreviewTimer = null
      }
    },
    getFallbackDetailFrameHeight() {
      const viewportHeight = typeof window !== 'undefined' ? window.innerHeight : 900
      return Math.max(Math.round(viewportHeight * 1.35), 960)
    },
    cacheDetailPreviewState(url, payload = {}) {
      if (!url) return
      const current = this.detailPreviewCache[url] || {}
      this.$set(this.detailPreviewCache, url, {
        ...current,
        ...payload
      })
    },
    startDetailPreviewTimeout(detailUrl, hasCache = false) {
      this.clearDetailPreviewTimer()
      this._detailPreviewTimer = setTimeout(() => {
        if (this.detailPreviewUrl !== detailUrl || !this.showProductDetailModal || !this.detailPreviewLoading) return
        if (!this.detailPreviewFrameHeight) {
          this.detailPreviewFrameHeight = this.getFallbackDetailFrameHeight()
        }
        this.detailPreviewLoading = false
      }, hasCache ? 1200 : 3200)
    },
    handleProductCardTap(product) {
      this.openProductDetailModal(product)
    },
    openProductDetailModal(product, options = {}) {
      if (!product) return
      this.resetDetailPreviewState()
      const detailUrl = options.nativePreview ? '' : this.getProductDetailUrl(product)
      if (detailUrl) {
        this.queueDetailPreviewWarmup(detailUrl, {
          immediate: true
        })
      }
      const shouldSuspendProductList = this.hasProductVideo(product)
      if (shouldSuspendProductList) {
        this.suspendProductListForDetailModal = true
      }
      this.detailPreviewProduct = product
      // #ifndef H5
      this.loadDetailPreviewSupplement(product)
      // #endif
      const showModal = () => {
        if (this.detailPreviewProduct !== product) return
        this.showProductDetailModal = true
        // #ifdef H5
        if (detailUrl) {
          const cachedState = this.detailPreviewCache[detailUrl] || null
          const cachedFrameHeight = Number(cachedState && cachedState.frameHeight) || 0
          const canRenderImmediately = !!(cachedState && cachedState.loaded)
          this.detailPreviewFrameHeight = cachedFrameHeight > 0 ? cachedFrameHeight : 0
          this.detailPreviewLoading = !canRenderImmediately
          this.detailPreviewUrl = detailUrl
          if (this.detailPreviewLoading) {
            this.startDetailPreviewTimeout(detailUrl, cachedFrameHeight > 0 || !!(cachedState && cachedState.warmed))
          } else {
            this.clearDetailPreviewTimer()
          }
        }
        // #endif
        // #ifndef H5
        this.detailPreviewUrl = ''
        // #endif
      }
      // #ifdef MP-WEIXIN
      if (shouldSuspendProductList) {
        this.$nextTick(() => {
          setTimeout(() => {
            showModal()
          }, 80)
        })
        return
      }
      // #endif
      showModal()
    },

    closeProductDetailModal() {
      this.clearDetailPreviewTimer()
      this._detailPreviewRemoteRequestId = (this._detailPreviewRemoteRequestId || 0) + 1
      this.stopInlineProductVideo()
      this.suspendProductListForDetailModal = false
      this.showProductDetailModal = false
      this.detailPreviewProduct = null
      this.detailPreviewUrl = ''
      this.detailPreviewLoading = false
      this.detailPreviewError = ''
      this.detailPreviewFrameHeight = 0
      this.detailPreviewRemoteImages = []
      this.detailPreviewRemoteLoading = false
      this.detailPreviewRemoteError = ''
    },
    syncDetailFrameHeight() {
      // H5 same-origin 时读取内容高度，失败则回退到较大的展示高度
      const iframe = this.$refs.detailIframe
      if (!iframe) return
      const cropTop = 56
      try {
        const win = iframe.contentWindow
        const doc = win && win.document
        if (!doc || !doc.documentElement) throw new Error('iframe document unavailable')
        const body = doc.body || {}
        const html = doc.documentElement || {}
        const height = Math.max(
            body.scrollHeight || 0,
            body.offsetHeight || 0,
            html.clientHeight || 0,
            html.scrollHeight || 0,
            html.offsetHeight || 0
        )
        if (height > 0) {
          this.detailPreviewFrameHeight = Math.max(height - cropTop, 640)
          this.cacheDetailPreviewState(this.detailPreviewUrl, {
            frameHeight: this.detailPreviewFrameHeight
          })
          return
        }
      } catch (error) {
        this.detailPreviewFrameHeight = this.getFallbackDetailFrameHeight()
        this.cacheDetailPreviewState(this.detailPreviewUrl, {
          frameHeight: this.detailPreviewFrameHeight
        })
      }
    },
    handleDetailFrameLoad() {
      const detailUrl = this.detailPreviewUrl
      this.clearDetailPreviewTimer()
      this.detailPreviewLoading = false
      this.detailPreviewError = ''
      this.$nextTick(() => {
        setTimeout(() => {
          this.syncDetailFrameHeight()
          this.cacheDetailPreviewState(detailUrl, {
            loaded: true,
            frameHeight: this.detailPreviewFrameHeight || (this.detailPreviewCache[detailUrl] || {}).frameHeight || 0
          })
        }, 120)
      })
    },
    handleDetailFrameError() {
      this.clearDetailPreviewTimer()
      this.detailPreviewLoading = false
      this.detailPreviewError = '商品详情加载失败，请尝试点击下方按钮打开'
      this.detailPreviewFrameHeight = 0
    },


    // ---------- 选择商品 ----------
    isSelected(id) {
      if (this.selectAllMode === 'all') return true
      return !!this.selectedIds[id]
    },

    toggleSelect(product) {
      // 用 $set/$delete 增量更新，避免每次勾选都复制整个 selectedIds 对象（O(n)）
      // 商品 >200 时整对象复制 + 全量替换会加剧重渲染卡顿
      if (this.selectedIds[product.id]) {
        delete this.selectedIds[product.id]
      } else {
        this.selectedIds[product.id] = true
      }
      if (this.selectAllMode === 'none') {
        this.selectAllMode = 'no'
      } else {
        this.selectAllMode = 'none'
      }
    },

    toggleSelectAll() {
      const currentProducts = this.filteredProducts
      if (currentProducts.length === 0) return
      const shouldSelectAll = !this.allSelected
      if (shouldSelectAll) {
        const nextIds = {}
        this.selectAllMode = 'all'
        for (let i = 0; i < currentProducts.length; i++) {
          const product = currentProducts[i] || {}
          const productId = product.id
          if (productId === undefined || productId === null || productId === '') continue
          nextIds[productId] = true
        }
        this.selectedIds = nextIds
        return
      }
      this.selectAllMode = 'none'
      this.selectedIds = {}
    },

    _growRenderLimitIfNeeded() {
      const total = this.filteredProducts.length
      if (this.renderLimit >= total) return false
      // 先展示已取得的数据；仅在接近底部时扩展，避免每个 scroll 都大量渲染。
      this.renderLimit = Math.min(this.renderLimit + 100, total)
      this._recalcBottomSpacer()
      return true
    },
    _recalcBottomSpacer() {
      const requestId = this._productQueryTaskId || 0
      this.$nextTick(() => {
        setTimeout(() => {
          const query = uni.createSelectorQuery().in(this)
          query.select('.product-list').boundingClientRect()
          query.select('.scroll-content-inner').boundingClientRect()
          query.exec(res => {
            if (this._searchAnchorMeasureDisposed || requestId !== (this._productQueryTaskId || 0)) return
            if (!res || !res[0] || !res[1]) return
            const viewportH = res[0].height
            const currentSpacerH = this.bottomSpacerHeight || 0
            const realContentH = res[1].height - currentSpacerH
            this.bottomSpacerHeight = realContentH < viewportH ? Math.ceil(viewportH - realContentH + 60) : 0
            if (this._bottomLoadRequested) this.checkProductListBottom()
          })
        }, 80)
      })
    },
    // ---------- 商品加载 ----------
    async loadProducts(options = {}) {
      const {
        fetchAll = false,
        silentLoadRemaining = false,
        minimumItems = 0,
        resetProducts = false,
        resetScrollTop = 0
      } = options
      if (this.renderTimer) {
        clearTimeout(this.renderTimer)
        this.renderTimer = null
      }
      const requestId = this.beginProductQueryTask()
      const currentListLabel = this.getCurrentProductListLabel()
      this.startListQueryState({
        message: fetchAll ? `正在查询全部${currentListLabel}...` : `正在查询${currentListLabel}...`,
        searchLoadingAll: false,
        loading: true,
        resetProducts,
        resetScrollTop
      })
      const requestParams = this.buildProductQueryParams(null)
      requestParams.page = 1
      try {
        const firstRes = await getProducts(this.albumId, requestParams)
        if (!this.isProductQueryTaskActive(requestId)) return
        if (this.isRequestSuccess(firstRes)) {
          this.hasLoadedProductsOnce = true
          const payload = firstRes.data || {}
          const mergedProducts = this.getPayloadItems(payload).slice()
          let nextCursor = payload.nextCursor || null
          let canLoadMore = !!payload.isLoadMore
          this.applySourceShopPayload(payload, {
            listType: requestParams.listType
          })
          if (!this.sourceShopStatsLoaded) {
            this.loadSourceShopStats()
          }
          let loopPage = 1
          while ((fetchAll || mergedProducts.length < minimumItems) && canLoadMore && nextCursor) {
            loopPage++
            const nextQueryParams = this.buildProductQueryParams(nextCursor)
            nextQueryParams.page = loopPage
            const nextRes = await getProducts(this.albumId, nextQueryParams)
            if (!this.isProductQueryTaskActive(requestId)) return
            if (!this.isRequestSuccess(nextRes)) {
              throw new Error(this.getRequestMessage(nextRes, '获取商品失败'))
            }
            const nextPayload = nextRes.data || {}
            mergedProducts.push(...this.getPayloadItems(nextPayload))
            nextCursor = nextPayload.nextCursor || null
            canLoadMore = !!nextPayload.isLoadMore
            this.applySourceShopPayload(nextPayload, {
              listType: requestParams.listType
            })
          }
          if (!this.isProductQueryTaskActive(requestId)) return
          this.applyListQueryResult({
            products: mergedProducts,
            nextCursor,
            isLoadMore: canLoadMore,
            emptyError: '暂无商品数据'
          })
          this.page = loopPage
          this.renderLimit = Math.max(100, minimumItems)
          this.scheduleInitialDetailPreviewWarmup(mergedProducts)
          if (silentLoadRemaining && !fetchAll && payload.nextCursor && payload.isLoadMore) {
            this.$nextTick(() => {
              this.loadRemainingProductsSilently(requestId)
            })
          }
        } else {
          this.loadError = this.getRequestMessage(firstRes, '获取商品失败')
        }
      } catch (e) {
        if (!this.isProductQueryTaskActive(requestId)) return
        this.loadError = '网络请求失败，请检查后端服务是否启动'
        console.error('loadProducts error:', e)
      } finally {
        this.finishListQueryState(requestId, {
          measureAnchor: true
        })
        this._recalcBottomSpacer()
      }
    },
    async loadRemainingProductsSilently(requestId) {
      if (!this.isProductQueryTaskActive(requestId)) return
      if (!this.isLoadMore || !this.nextCursor) return
      this.loadingMore = true
      let silentPage = this.page || 1
      try {
        while (this.isProductQueryTaskActive(requestId) && this.isLoadMore && this.nextCursor) {
          const requestParams = this.buildProductQueryParams(this.nextCursor,{
            ignoreKeyword: false
          })
          requestParams.page = silentPage + 1
          const res = await getProducts(this.albumId, requestParams)
          if (!this.isProductQueryTaskActive(requestId)) return
          if (!this.isRequestSuccess(res)) {
            throw new Error(this.getRequestMessage(res, '获取商品失败'))
          }
          const payload = res.data || {}
          const pageItems = this.getPayloadItems(payload)
          silentPage++
          this.page = silentPage
          if (pageItems.length > 0) {
            // this.applySelectAllModeToProducts(pageItems)
            this.products = this.products.concat(pageItems)
            this.scheduleInitialDetailPreviewWarmup(pageItems)
          }
          this.nextCursor = payload.nextCursor || null
          this.isLoadMore = !!payload.isLoadMore
          this.applySourceShopPayload(payload, {
            listType: requestParams.listType
          })
          await this.flushProgressiveSearchRender()
          break;
        }
      } catch (e) {
        if (!this.isProductQueryTaskActive(requestId)) return
        console.error('loadRemainingProductsSilently error:', e)
      } finally {
        if (!this.isProductQueryTaskActive(requestId)) return
        this.loadingMore = false
        if (this._bottomLoadRequested) this.checkProductListBottom()
      }
    },

    async loadMore() {
      if (this.loading || this.searchLoadingAll) return
      if (this.loadingMore || !this.isLoadMore || !this.nextCursor) return
      const requestId = this._productQueryTaskId || this.beginProductQueryTask()
      this._bottomLoadRequested = true
      this.paginationNeedsContinue = false
      this.loadingMore = true
      this.loadMoreError = ''
      const searchContext = this.hasActiveQueryConditions ? this.createProductSearchContext(this.searchKeyword) : null
      try {
        const requestParams = this.buildProductQueryParams(this.nextCursor)
        const nextPage = (this.page || 1) + 1
        requestParams.page = nextPage
        const res = await getProducts(this.albumId, requestParams)
        if (!this.isProductQueryTaskActive(requestId)) return
        if (!this.isRequestSuccess(res)) {
          throw new Error(this.getRequestMessage(res, '获取商品失败'))
        }
        const payload = res.data || {}
        const pageItems = this.getPayloadItems(payload).filter(item => !searchContext || this.matchesProductSearchConditions(item, searchContext))
        if (pageItems.length > 0) {
          // this.applySelectAllModeToProducts(pageItems)
          this.products = this.products.concat(pageItems)
          // 本次分页随响应直接展示，避免加载结束后还要再次触底才显示新商品。
          this.renderLimit = Math.max(this.renderLimit, this.products.length)
          this.scheduleInitialDetailPreviewWarmup(pageItems)
        }
        this.page = nextPage
        this.nextCursor = payload.nextCursor || null
        this.isLoadMore = !!payload.isLoadMore && !!this.nextCursor
        this.paginationNeedsContinue = pageItems.length === 0 && this.isLoadMore
        if (this.paginationNeedsContinue) {
          this._paginationPausedGesture = this._listGestureVersion || 0
          this._bottomLoadRequested = false
        }
        this.applySourceShopPayload(payload, {
          listType: requestParams.listType
        })
      } catch (e) {
        if (!this.isProductQueryTaskActive(requestId)) return
        this._paginationPausedGesture = this._listGestureVersion || 0
        this._bottomLoadRequested = false
        this.loadMoreError = this.getRequestMessage(e, '加载失败，请重试')
        console.error('loadMore error:', e)
      } finally {
        if (!this.isProductQueryTaskActive(requestId)) return
        this.loadingMore = false
        this._recalcBottomSpacer()
      }
    },
    async loadByNum(num, pageNo, title) {
      if (this.countLoading) return
      const requestId = this.beginProductQueryTask()
      this.countLoading = true
      this.loading = true
      this.loadingMore = false
      this.searchLoadingAll = false
      this.loadError = ''
      let loadedPage = Number(this.page) || Number(pageNo) || 0
      try {
        while (this.isProductQueryTaskActive(requestId)
            && this.products.length <= num && this.isLoadMore && this.nextCursor) {
          this.selectMsg = `已读取第${loadedPage}页（${this.products.length}条），正在读取下一页，请稍候`
          const requestParams = this.buildProductQueryParams(this.nextCursor)
          requestParams.page = loadedPage + 1
          if (title) requestParams.title = title
          const res = await getProducts(this.albumId, requestParams)
          if (!this.isProductQueryTaskActive(requestId)) return
          if (!this.isRequestSuccess(res)) {
            this.loadError = this.getRequestMessage(res, '获取商品失败')
            return
          }
          const payload = res.data || {}
          const pageItems = this.getPayloadItems(payload)
          this.nextCursor = payload.nextCursor || null
          this.isLoadMore = !!payload.isLoadMore
          if (pageItems.length === 0) {
            this.isLoadMore = false
            break
          }
          this.applySelectAllModeToProducts(pageItems)
          this.products = this.products.concat(pageItems)
          loadedPage += 1
          this.page = loadedPage
          this.scheduleInitialDetailPreviewWarmup(pageItems)
          this.applySourceShopPayload(payload, {
            listType: requestParams.listType
          })
        }
      } catch (e) {
        if (!this.isProductQueryTaskActive(requestId)) return
        this.loadError = '网络请求失败，请稍后重试'
        console.error('loadByNum error:', e)
      } finally {
        this.countLoading = false
        if (this.isProductQueryTaskActive(requestId)) this.loading = false
      }
    },
    // ---------- 分类筛选 ----------
    openTagFilter() {
      this.showTagFilter = true
      // 如果标签数据未加载或为空，立即加载
      if (this.tags.length === 0 && !this.tagsLoading) {
        this.loadTags()
      }
    },
    closeTagFilter() {
      this.showTagFilter = false
    },

    async selectTagFilter(tag) {
      this.activeTagFilter = tag
      this.showTagFilter = false
      await this.runProductQuery({
        resetSelection: true,
        syncSearchKeyword: false
      })
    },

    // ---------- 分类标签 ----------
    loadTags() {
      this.tagsLoading = true
      getTags(this.albumId).then(res => {
        if (res.success) {
          this.tags = res.data.tags || []
          this.groups = res.data.groups || []
        }
      }).catch(e => {
        console.error('loadTags error:', e)
      }).finally(() => {
        this.tagsLoading = false
      })
    },

    // ---------- 设置弹窗 ----------
    async openSettings(isMove) {
      this.isMove = isMove
      if (isMove) {
        this.settingType = '0'
      }
      console.log('选中商品数量',this.selectedCount)
      if (isMove && (this.selectedCount === 0 || this.moving)) return
      if (!this.savedConfigLoaded) {
        uni.showLoading({title: '加载配置中', mask: true})
        try {
          // 复用进入页面时的预加载；成功无记录也会按默认配置完成初始化。
          await this.queryConfig({silent: true})
        } finally {
          uni.hideLoading()
        }
        if (!this.savedConfigLoaded) {
          uni.showToast({title: '配置加载失败，请重试', icon: 'none'})
          return
        }
      }
      this.showSettings = true
      if (this.categoryMode === 'custom' && this.customCategories.length === 0) {
        this.loadCustomCategories()
      }
    },

    closeSettings() {
      this.showSettings = false
      this.stopOneKeyTaskFlg = false
    },
    updateSettingsTab(tab) {
      this.markSettingsDraftChanged()
      this.settingsTab = tab || 'category'
    },

    onCategoryModeChange(mode) {
      this.markSettingsDraftChanged()
      this.categoryMode = mode
      if (mode === 'custom' && this.customCategories.length === 0) {
        this.loadCustomCategories()
      }
    },
    updateCategorySearchQuery(value) {
      this.categorySearchQuery = value === undefined || value === null ? '' : String(value)
    },

    openCategoryPicker() {
      this.$set(this, 'pickerSelected', [...this.selectedCustomCategories])
      this.categorySearchQuery = ''
      this.showCategoryPicker = true
    },

    handleCategoryPick(node) {
      if (!node.selectable) return
      const targetId = this.getCategoryItemId(node)
      const idx = this.pickerSelected.findIndex(n => this.getCategoryItemId(n) === targetId)
      if (idx >= 0) {
        const arr = [...this.pickerSelected]
        arr.splice(idx, 1)
        this.$set(this, 'pickerSelected', arr)
      } else {
        this.$set(this, 'pickerSelected', [...this.pickerSelected, node])
      }
    },

    confirmCategoryPicker() {
      this.markSettingsDraftChanged()
      this.$set(this, 'selectedCustomCategories', [...this.pickerSelected])
      this.showCategoryPicker = false
    },

    cancelCategoryPicker() {
      this.showCategoryPicker = false
    },

    loadCustomCategories(options = {}) {
      const {silent = false} = options || {}
      if (!this.userId) {
        if (!silent) {
          uni.showToast({
            title: '未获取到用户ID',
            icon: 'none'
          })
        }
        return Promise.resolve([])
      }
      if (this.customCategoriesLoading) {
        return this._loadCustomCategoriesPromise || Promise.resolve(this.customCategories || [])
      }
      if (Array.isArray(this.customCategories) && this.customCategories.length > 0) {
        return Promise.resolve(this.customCategories)
      }
      this.customCategoriesLoading = true
      let request = null
      request = getCategoryTree(this.userId).then(res => {
        if (res.success) {
          this.customCategories = res.data || []
          return this.customCategories
        } else {
          if (!silent) {
            uni.showToast({
              title: res.message || '加载分类失败',
              icon: 'none'
            })
          }
          return []
        }
      }).catch(e => {
        console.error('loadCustomCategories error:', e)
        if (!silent) {
          uni.showToast({
            title: '加载分类失败',
            icon: 'none'
          })
        }
        return []
      }).finally(() => {
        this.customCategoriesLoading = false
        if (this._loadCustomCategoriesPromise === request) {
          this._loadCustomCategoriesPromise = null
        }
      })
      this._loadCustomCategoriesPromise = request
      return request
    },

    setPriceMode(mode) {
      this.markSettingsDraftChanged()
      this.$set(this.priceConfig, 'mode', mode)
      if (mode !== 'change') {
        this.priceValueStr = ''
      }
    },
    setPriceChangeType(changeType) {
      this.markSettingsDraftChanged()
      this.$set(this.priceConfig, 'changeType', changeType || 'amount')
    },
    setPriceDirection(direction) {
      this.markSettingsDraftChanged()
      this.$set(this.priceConfig, 'direction', direction || 'add')
    },
    updatePriceValueStr(value) {
      this.markSettingsDraftChanged()
      this.priceValueStr = value === undefined || value === null ? '' : String(value)
    },
    updateMultiPriceUnit(unit) {
      this.markSettingsDraftChanged()
      this.multiPriceUnit = unit || 'amount'
    },

    setMpDir(idx, dir) {
      if (!this.multiPrices[idx]) return
      this.markSettingsDraftChanged()
      this.$set(this.multiPrices[idx], 'direction', dir)
    },
    updateMultiPriceValue(idx, value) {
      if (!this.multiPrices[idx]) return
      this.markSettingsDraftChanged()
      this.$set(this.multiPrices[idx], 'valueStr', value === undefined || value === null ? '' : String(value))
    },

    buildPriceConfig() {
      const cfg = {
        mode: this.priceConfig.mode
      }
      if (this.priceConfig.mode === 'change') {
        cfg.changeType = this.priceConfig.changeType
        if (this.priceConfig.changeType === 'amount' || this.priceConfig.changeType === 'ratio') {
          if (this.priceValueStr && this.priceValueStr.trim() !== '') {
            cfg.direction = this.priceConfig.direction
            cfg.value = parseFloat(this.priceValueStr) || 0
          }
        } else if (this.priceConfig.changeType === 'unified') {
          if (this.priceValueStr && this.priceValueStr.trim() !== '') {
            cfg.value = parseFloat(this.priceValueStr) || 0
          }
        } else if (this.priceConfig.changeType === 'multiple') {
          const filledMultiPrices = this.multiPrices
            .map(item => ({
              key: item.key,
              label: item.label,
              direction: item.direction,
              value: parseFloat(item.valueStr) || 0
            }))
            .filter(item => item.value > 0 || item.value < 0)
          if (filledMultiPrices.length > 0) {
            cfg.multiUnit = this.multiPriceUnit
            cfg.multiPriceMode = this.multiPriceUnit
            cfg.multiPrices = filledMultiPrices
          }
        }
      }
      cfg.removeDecimal = this.removeDecimal
      cfg.removeTextPrice = this.removeTextPrice
      cfg.removePrice = this.removePrice
      cfg.descPriceShield = !!this.descPriceShield
      cfg.descPriceExtract = !!this.descPriceExtract
      return cfg
    },
    extractSourceProductTagEntries(product) {
      if (!product || typeof product !== 'object') return []
      const fields = [
        product.tags,
        product.tagList,
        product.productTags,
        product.labels,
        product.categoryTags,
        product.categoryList,
        product.categories,
        product.tagName,
        product.categoryName
      ]
      const seenKeys = new Set()
      const entries = []
      const pushEntry = (tagId, tagName, groupId, groupName) => {
        const idKey = tagId !== undefined && tagId !== null ? String(tagId) : ''
        const nameKey = tagName ? String(tagName).trim() : ''
        const dedupeKey = idKey || ('name:' + nameKey)
        if (!dedupeKey || seenKeys.has(dedupeKey)) return
        seenKeys.add(dedupeKey)
        entries.push({
          tagId: idKey ? (isNaN(Number(idKey)) ? idKey : Number(idKey)) : null,
          tagName: nameKey,
          groupId: groupId !== undefined && groupId !== null
            ? (isNaN(Number(groupId)) ? groupId : Number(groupId))
            : null,
          groupName: groupName ? String(groupName).trim() : null
        })
      }
      const walk = (node, defaultGroupId, defaultGroupName) => {
        if (node === undefined || node === null) return
        if (Array.isArray(node)) {
          node.forEach(item => walk(item, defaultGroupId, defaultGroupName))
          return
        }
        if (typeof node === 'object') {
          const childGroupId = node.groupId ?? node.parentGroupId ?? defaultGroupId
          const childGroupName = node.groupName ?? node.parentGroupName ?? defaultGroupName
          const nodeTagId = node.tagId ?? node.id ?? node.value ?? node.categoryId ?? node.categoryTagId
          const nodeTagName = node.tagName ?? node.name ?? node.label ?? node.categoryName
          if (nodeTagId || nodeTagName) {
            pushEntry(nodeTagId, nodeTagName, childGroupId, childGroupName)
          }
          if (Array.isArray(node.childrenTag)) {
            node.childrenTag.forEach(cid => {
              const cidStr = String(cid).trim()
              if (cidStr && !isNaN(Number(cidStr))) {
                pushEntry(Number(cidStr), null, childGroupId, childGroupName)
              }
            })
          }
          if (Array.isArray(node.children)) {
            node.children.forEach(child => walk(child, childGroupId, childGroupName))
          }
          return
        }
        const str = String(node).trim()
        if (str) pushEntry(null, str, defaultGroupId, defaultGroupName)
      }
      fields.forEach(field => {
        walk(field, null, null)
      })
      if (entries.length === 0) {
        const directTagName = product.tagName || product.categoryName
        if (directTagName) pushEntry(null, directTagName, null, null)
      }
      return entries
    },
    buildCategories(selectedProducts) {
      const tagMap = new Map()
      ;(Array.isArray(selectedProducts) ? selectedProducts : []).forEach(product => {
        this.extractSourceProductTagEntries(product).forEach(entry => {
          const key = entry.tagId !== null && entry.tagId !== undefined
            ? Number(entry.tagId)
            : ('name_' + entry.tagName)
          if (!tagMap.has(key)) {
            tagMap.set(key, { tagId: entry.tagId, tagName: entry.tagName })
          }
        })
      })
      if (tagMap.size === 0) return []

      const children = []
      tagMap.forEach(({ tagId, tagName }) => {
        const tagObj = (tagId !== null && tagId !== undefined) ? this.getTagById(tagId) : null
        children.push({
          level: 2,
          tagId: tagId !== null && tagId !== undefined ? tagId : null,
          categoryName: tagName || '',
          categoryIcon: tagObj ? (tagObj.tagImage || null) : null,
          parentGroupId: null
        })
      })

      return [{
        level: 1,
        groupId: null,
        categoryName: '标签分类',
        categoryIcon: null,
        children
      }]
    },
    buildCategoriesForLevel(selectedProducts) {
      const tagMap = new Map()
      ;(Array.isArray(selectedProducts) ? selectedProducts : []).forEach(product => {
        this.extractSourceProductTagEntries(product).forEach(entry => {
          const key = entry.tagId !== null && entry.tagId !== undefined
            ? Number(entry.tagId)
            : ('name_' + entry.tagName)
          if (!tagMap.has(key)) {
            tagMap.set(key, {
              tagId: entry.tagId,
              tagName: entry.tagName,
              groupId: entry.groupId,
              groupName: entry.groupName
            })
          }
        })
      })
      if (tagMap.size === 0) return []

      const tagToGroup = new Map()
      this.groups.forEach(group => {
        ;(group.childrenTag || []).forEach(id => tagToGroup.set(Number(id), group))
      })

      const result = []
      const groupEntryMap = new Map()
      const nameGroupCache = new Map()

      const findGroupForEntry = (entry) => {
        if (entry.groupId !== null && entry.groupId !== undefined) {
          const directGroup = this.groups.find(g => Number(g.groupId) === Number(entry.groupId))
          if (directGroup) return directGroup
        }
        if (entry.tagId !== null && entry.tagId !== undefined) {
          const groupByTag = tagToGroup.get(Number(entry.tagId))
          if (groupByTag) return groupByTag
        }
        if (entry.groupName) {
          if (!nameGroupCache.has(entry.groupName)) {
            nameGroupCache.set(entry.groupName,
              this.groups.find(g => (g.groupName || '') === entry.groupName) || null
            )
          }
          const cached = nameGroupCache.get(entry.groupName)
          if (cached) return cached
        }
        return null
      }

      tagMap.forEach(({ tagId, tagName, groupName }) => {
        const numericTagId = (tagId !== null && tagId !== undefined) ? Number(tagId) : null
        const group = findGroupForEntry({ tagId, groupName })
        if (group) {
          if (!groupEntryMap.has(group.groupId)) {
            const entry = {
              level: 1,
              groupId: group.groupId,
              categoryName: group.groupName,
              categoryIcon: null,
              children: []
            }
            result.push(entry)
            groupEntryMap.set(group.groupId, entry)
          }
          const tagObj = numericTagId !== null ? this.getTagById(numericTagId) : null
          groupEntryMap.get(group.groupId).children.push({
            level: 2,
            tagId: numericTagId,
            categoryName: tagName || '',
            categoryIcon: tagObj ? (tagObj.tagImage || null) : null,
            parentGroupId: group.groupId
          })
        } else {
          const orphanKey = '__orphan_' + result.length
          if (!groupEntryMap.has(orphanKey)) {
            const orphanEntry = {
              level: 1,
              groupId: null,
              tagId: numericTagId,
              categoryName: tagName || '',
              categoryIcon: (this.getTagById(numericTagId) || {}).tagImage || null,
              children: null
            }
            result.push(orphanEntry)
            groupEntryMap.set(orphanKey, orphanEntry)
          }
        }
      })

      return result
    },
    applyTitleToProduct(product, cfg = {}) {
      let title = product && product.title ? product.title : ''

      if (cfg.mode === 'keyword') {
        ;(cfg.keywordRules || []).forEach(rule => {
          if (rule && rule.from && rule.from.trim()) {
            title = title.split(rule.from).join(rule.to || '')
          }
        })
      } else if (cfg.mode === 'fullReplace') {
        if (cfg.fullText && cfg.fullText.trim()) {
          title = cfg.fullText.trim()
        }
      } else if (cfg.mode === 'append') {
        if (cfg.appendText && cfg.appendText.trim()) {
          title = cfg.appendPosition === 'prefix'
              ? cfg.appendText.trim() + title
              : title + cfg.appendText.trim()
        }
      }

      return Object.assign({}, product, {
        title
      })
    },
    applyPriceToProduct(product, cfg = {}) {
      if (!product || typeof product !== 'object') return {}
      if (cfg.mode === 'keep') return Object.assign({}, product)
      if (cfg.mode === 'remove') {
        let title = product.title || ''
        if (this.removeTextPrice) {
          const patterns = [
            /[💰¥￥$€£]+\s*(\d+(?:\.\d{1,2})?)/u,
            /(\d+(?:\.\d{1,2})?)\s*[💰¥￥$€£]/u,
            /(\d+(?:\.\d{1,2})?)\s*(?:元|块|人民币|RMB)/u,
            /(?:元|块|价格|售价|现价)[：:]\s*(\d+(?:\.\d{1,2})?)/u,
            /(?:价格|售价|现价|活动价|促销价)[：:]\s*(\d+(?:\.\d{1,2})?)/u
          ]

          for (let i = 0; i < patterns.length; i++) {
            title = title.replace(patterns[i], '')
          }
        }
        if (this.removePrice) {
          return Object.assign({}, product, {
            price: null,
            title
          })
        }
        return Object.assign({}, product, {
          title
        })
      }

      const raw = parseFloat(String(product.price || '0').replace(/[^\d.]/g, '')) || 0

      if (cfg.changeType !== 'multiple') {
        let newPrice = raw
        if (cfg.changeType === 'amount') {
          newPrice = cfg.direction === 'add' ? raw + cfg.value : raw - cfg.value
        } else if (cfg.changeType === 'ratio') {
          const factor = cfg.value / 100
          newPrice = cfg.direction === 'add' ? raw * (1 + factor) : raw * (1 - factor)
        } else if (cfg.changeType === 'unified') {
          newPrice = cfg.value
        }
        return Object.assign({}, product, {
          price: String(Math.max(0, Math.round(newPrice * 100) / 100))
        })
      }

      const fieldMap = {
        purchase: 'purchasePrice',
        sale: 'price',
        wholesale: 'wholesalePrice',
        bundle: 'bundlePrice',
        dropship: 'dropshipPrice'
      }
      const extra = {}
      ;(cfg.multiPrices || []).forEach(item => {
        const field = fieldMap[item.key]
        if (!field) return
        if (item.value > 0) {
          let newPrice
          if (cfg.multiUnit === 'amount') {
            newPrice = item.direction === 'add' ? raw + item.value : raw - item.value
          } else {
            const factor = item.value / 100
            newPrice = item.direction === 'add' ? raw * (1 + factor) : raw * (1 - factor)
          }
          extra[field] = String(Math.max(0, Math.round(newPrice * 100) / 100))
        } else {
          extra[field] = null
        }
        if (this.removeDecimal && extra[field] !== null) {
          extra[field] = Math.floor(Number(extra[field]) || 0) + ''
        }
      })
      return Object.assign({}, product, extra)
    },
    normalizeAutoUpdateConfig(config = {}) {
      const source = this.parseConfigObject(config, {})
      const defaults = createDefaultAutoUpdateConfig()
      const normalized = {}
      Object.keys(defaults).forEach(key => {
        const fallback = defaults[key]
        const rawValue = source && Object.prototype.hasOwnProperty.call(source, key)
            ? source[key]
            : fallback
        if (rawValue === undefined || rawValue === null || rawValue === '') {
          normalized[key] = fallback
          return
        }
        if (rawValue === true || rawValue === false) {
          normalized[key] = rawValue
          return
        }
        if (rawValue === 'true') {
          normalized[key] = true
          return
        }
        if (rawValue === 'false') {
          normalized[key] = false
          return
        }
        normalized[key] = !!rawValue
      })
      return normalized
    },
    logAutoUpdateConfigDebug(stage, payload = {}) {
      try {
        console.log(`[moveProducts] ${stage}`, JSON.parse(JSON.stringify(payload)))
      } catch (error) {
        console.log(`[moveProducts] ${stage}`, payload)
      }
    },
    markSettingsDraftChanged() {
      this.configDraftVersion += 1
      this.savedConfigLoaded = true
    },
    resolveMoveStoreName() {
      const sourceShopInfo = this.sourceShopInfo || {}
      const userInfo = this.userInfo || {}
      return this.pickFirstValidValue([
        sourceShopInfo.name,
        userInfo.shopName,
        userInfo.nickname,
        userInfo.userName
      ])
    },
    resolveMoveStoreAvatar() {
      const sourceShopInfo = this.sourceShopInfo || {}
      const userInfo = this.userInfo || {}
      const rawAvatar = this.pickFirstValidValue([
        sourceShopInfo.avatar,
        userInfo.userAvatar,
        userInfo.avatarUrl,
        userInfo.avatar,
        userInfo.avatarName
      ])
      return this.normalizeImageUrl(rawAvatar) || rawAvatar || ''
    },
    buildRemarkConfigPayload() {
      const cfg = this.normalizeCopyConfig(this.copyConfig)
      return {
        mode: cfg.mode,
        keywordRules: cfg.keywordRules,
        fullText: cfg.fullText,
        appendPosition: cfg.appendPosition,
        appendText: cfg.appendText
      }
    },
    shouldCopyCategoryInfo() {
      return this.categoryMode !== 'productOnly'
    },
    parseConfigObject(value, fallback = null) {
      if (value && typeof value === 'object') {
        return value
      }
      if (typeof value !== 'string') {
        return fallback
      }
      const text = value.trim()
      if (!text) return fallback
      try {
        const parsed = JSON.parse(text)
        return parsed && typeof parsed === 'object' ? parsed : fallback
      } catch (error) {
        return fallback
      }
    },
    getCategoryItemId(item) {
      if (item === undefined || item === null || item === '') return ''
      if (typeof item === 'object') {
        const raw = item.id !== undefined && item.id !== null && item.id !== ''
            ? item.id
            : (item.tagId !== undefined && item.tagId !== null && item.tagId !== ''
                ? item.tagId
                : item.groupId)
        return this.getCategoryItemId(raw)
      }
      return String(item)
    },
    getSelectedCustomCategoryIds() {
      return (this.selectedCustomCategories || [])
          .map(item => Number(this.getCategoryItemId(item)))
          .filter(id => Number.isFinite(id) && id > 0)
    },
    getSelectedCustomCategoryNames() {
      return (this.selectedCustomCategories || [])
          .map(item => (item && (item.name || item.categoryName || '')) || '')
          .filter(Boolean)
    },
    normalizeSelectedCustomCategories() {
      return (this.selectedCustomCategories || []).map(item => ({
        level: item && item.level ? item.level : 2,
        groupId: item && item.groupId ? item.groupId : null,
        tagId: item && item.tagId ? item.tagId : null,
        categoryName: item && (item.name || item.categoryName) ? (item.name || item.categoryName) : '',
        categoryIcon: item && item.categoryIcon ? item.categoryIcon : '',
        parentGroupId: item && item.parentGroupId ? item.parentGroupId : null,
        children: null
      })).filter(item => item.categoryName)
    },
    validateCustomCategorySelection() {
      if (this.categoryMode !== 'custom') return true
      if ((this.selectedCustomCategories || []).length > 0) return true
      uni.showToast({
        title: '请先选择一个分类',
        icon: 'none'
      })
      return false
    },
    buildMoveCategories(selectedProducts = []) {
      if (!this.shouldCopyCategoryInfo()) return []
      if (this.categoryMode === 'custom') return this.normalizeSelectedCustomCategories()
      if (this.categoryMode === 'copyFriendLevel') {
        return this.buildCategoriesForLevel(selectedProducts)
      }
      return this.buildCategories(selectedProducts)
    },
    resolveCategoryModeFromConfig(config = {}) {
      if (config && config.categoryMode) {
        return config.categoryMode
      }
      if (config && config.copyCategoryInfo === false) {
        return 'productOnly'
      }
      if (Array.isArray(config && config.customCategoryIds) && config.customCategoryIds.length > 0) {
        return 'custom'
      }
      return 'productOnly'
    },
    buildMoveRequestPayload(options = {}) {
      const {
        selectedProducts = [],
        includeProducts = false,
        includeSettingsTab = false
      } = options || {}
      const normalizedAutoUpdateConfig = this.normalizeAutoUpdateConfig(this.autoUpdateConfig)
      const payload = {
        userId: this.userId,
        albumId: this.albumId,
        resourceUrl: this.resourceUrl,
        storeName: this.resolveMoveStoreName(),
        storeAvatar: this.resolveMoveStoreAvatar(),
        categoryMode: this.categoryMode,
        copyCategoryInfo: this.shouldCopyCategoryInfo(),
        customCategoryIds: this.categoryMode === 'custom'
            ? this.getSelectedCustomCategoryIds()
            : null,
        customCategoryNames: this.categoryMode === 'custom'
            ? this.getSelectedCustomCategoryNames()
            : null,
        categories: this.buildMoveCategories(selectedProducts),
        priceConfig: this.buildPriceConfig(),
        remarkConfig: this.buildRemarkConfigPayload(),
        autoUpdateConfig: {...normalizedAutoUpdateConfig},
        syncConfig: {...normalizedAutoUpdateConfig},
        // 空值表示不覆盖，0 是明确的库存设置。
        customInventory: this.getInputText(this.customInventory).trim(),
        zeroInventory: this.getInputText(this.zeroInventory).trim(),
        // #16 屏蔽联系方式 / 屏蔽联系图片（后端搬家处理时执行过滤）
        hideContact: !!this.hideContact,
        hideContactImage: !!this.hideContactImage
      }
      const cachedConfig = this._savedConfigCache || {}
      if (cachedConfig.sessionId) {
        payload.sessionId = cachedConfig.sessionId
      }
      if (includeSettingsTab) {
        payload.settingsTab = this.settingsTab ? this.settingsTab : 'category'
      }
      if (includeProducts) {
        payload.products = Array.isArray(selectedProducts) ? selectedProducts : []
      }
      return payload
    },
    loadSingleMovePromptConfig() {
      if (!this._singleMovePromptConfigPromise) {
        this._singleMovePromptConfigPromise = getSingleMovePromptConfig().then(res => {
          const config = res && res.data
          if (!res || !res.success || !config || !Number.isInteger(config.threshold) || config.threshold < 1) {
            throw new Error('单次搬家提示配置无效')
          }
          return config
        }).catch(error => {
          console.warn('单次搬家提示配置读取失败，使用默认阈值100', error)
          return {
            threshold: 100,
            title: '商品搬家任务已提交，后台正在处理',
            confirmText: '知道了'
          }
        })
      }
      return this._singleMovePromptConfigPromise
    },
    showSingleMoveSubmittedPrompt(productCount = this.progressTotal, config = this._singleMovePromptConfig) {
      // 提交确认与队列准入都完成才提示；waiting 期间始终保留排队展示。
      if (!this._singleMoveSubmitted || this.moveStatus !== 'progress' || this._singleMovePromptShown) return
      if (!config || productCount <= config.threshold) return
      this._singleMovePromptShown = true
      // 仅关闭前台进度展示，保留 WebSocket 和 moving 状态，后台任务继续处理。
      this.showProgress = false
      uni.showModal({
        title: config.title || '商品搬家任务已提交，后台正在处理',
        confirmText: config.confirmText || '知道了',
        showCancel: false
      })
    },
    // ---------- 搬家 ----------
    async startMove(options = {}) {
      const {skipTaskCapacityCheck = false} = options || {}
      if (this.selectedCount === 0 || this.moving) return
      if (!skipTaskCapacityCheck) {
        const hasCapacity = await this.ensureTaskCapacity({
          fallbackMessage: '当前搬家任务已达上限，请稍后再试'
        })
        if (!hasCapacity) {
          return
        }
      }

      this.cancelPendingMoveStart()
      const moveStartVersion = this._singleMoveStartVersion
      const rawSelected = this.products.filter(p => this.isSelected(p.id))
      this.moving = true
      this._singleMoveSubmitted = false
      this._singleMovePromptShown = false
      this._singleMovePromptConfig = null

      this.progressCurrent = 0
      this.progressTotal = rawSelected.length
      this.singleMoveQueuePosition = null
      this.progressMessage = '正在连接服务...'
      this.currentProduct = null
      this.progressLogs = []
      this.movedProducts = []
      this.moveSuccessCount = 0
      this.moveStatus = 'connecting'
      this.showProgress = true

      const promptConfig = await this.loadSingleMovePromptConfig()
      if (moveStartVersion !== this._singleMoveStartVersion) return
      this._singleMovePromptConfig = promptConfig

      const sid = 'sess_' + Date.now() + '_' + Math.random().toString(36).substr(2, 6)
      const movePayload = {
        // 提交原商品与设置，由后台统一处理价格、文案和联系方式。
        ...this.buildMoveRequestPayload({selectedProducts: rawSelected, includeProducts: true}),
        sessionId: sid
      }

      const service = getWebSocketService()
      service.disconnect()

      this._wsUnsubMove = service.subscribe('/move/progress', this.handleWsMessage)

      let submitted = false
      const failConnection = message => {
        if (submitted || moveStartVersion !== this._singleMoveStartVersion) return
        this.progressMessage = message
        this.moveStatus = 'connectionError'
        this.moving = false
        this._cleanupWs()
      }
      this._moveConnectTimer = setTimeout(() => {
        failConnection('连接超时，任务未提交，请稍后重试')
      }, 30000)
      if (typeof service.onDisconnect === 'function') {
        this._wsUnsubMoveDisconnect = service.onDisconnect(() => {
          failConnection('连接搬家服务失败，任务未提交，请检查网络后重试')
        })
      }
      this._wsUnsubMoveConnect = service.onConnect(() => {
        if (submitted || moveStartVersion !== this._singleMoveStartVersion) return
        submitted = true
        this.clearPendingMoveConnection()
        this.moveStatus = 'submitting'
        this.progressMessage = '正在提交搬家请求...'
        apiStartMove(movePayload).then(res => {
          if (moveStartVersion !== this._singleMoveStartVersion) return
          this.applyTaskLimitState(res, res && (res.message || res.msg) || '')
          if (!res.success) {
            this.progressMessage = this.taskLimitReached
                ? this.getTaskLimitToastText('当前搬家任务已达上限，请稍后再试')
                : (res.message || '启动搬家任务失败')
            this.moveStatus = 'error'
            this.moving = false
            this._cleanupWs()
          } else {
            this._singleMoveSubmitted = true
            if (this.moveStatus === 'submitting') {
              this.moveStatus = 'waiting'
              this.progressMessage = '排队中，等待调度'
            }
            this.showSingleMoveSubmittedPrompt(rawSelected.length, promptConfig)
          }
        }).catch(e => {
          if (moveStartVersion !== this._singleMoveStartVersion) return
          this.progressMessage = '请求失败：' + (e.message || '')
          this.moveStatus = 'error'
          this.moving = false
          this._cleanupWs()
        })
      })

      try {
        service.connect(`${getWsBaseUrl()}/ws/move?sessionId=${sid}`)
      } catch (e) {
        failConnection('连接搬家服务失败，任务未提交，请稍后重试')
      }
    },

    cancelPendingMoveStart() {
      this._singleMoveStartVersion = (this._singleMoveStartVersion || 0) + 1
      this.clearPendingMoveConnection()
    },
    clearPendingMoveConnection() {
      if (this._moveConnectTimer) {
        clearTimeout(this._moveConnectTimer)
        this._moveConnectTimer = null
      }
      if (this._wsUnsubMoveConnect) {
        this._wsUnsubMoveConnect()
        this._wsUnsubMoveConnect = null
      }
      if (this._wsUnsubMoveDisconnect) {
        this._wsUnsubMoveDisconnect()
        this._wsUnsubMoveDisconnect = null
      }
    },
    // ---------- ws 清理 ----------
    _cleanupWs() {
      this.cancelPendingMoveStart()
      if (this._wsUnsubMove) {
        this._wsUnsubMove()
        this._wsUnsubMove = null
      }
      getWebSocketService().disconnect()
    },

    handleWsMessage(data) {
      const payload = this.normalizeMoveWsPayload(data)
      if (payload.type === 'waiting') {
        // 开始/进度可能先于入队通知到达，旧排队消息不能覆盖执行状态。
        if (!['connecting', 'submitting', 'waiting'].includes(this.moveStatus)) return
        this.moveStatus = 'waiting'
        const position = Number(payload.queuePosition)
        if (Number.isInteger(position) && position > 0) this.singleMoveQueuePosition = position
        this.progressMessage = payload.message || '排队中，等待调度'
        return
      }
      if (['start', 'progress', 'success', 'error'].includes(payload.type)) this.singleMoveQueuePosition = null
      const payloadProducts = this.extractMoveProductsFromPayload(payload)
      const explicitSuccessCount = this.extractMoveSuccessCountFromPayload(payload)

      this.progressMessage = payload.message || ''
      this.progressCurrent = payload.current || 0
      this.progressTotal = payload.total || this.progressTotal

      if (payload.type === 'start') {
        this.moveStatus = 'progress'
        this.currentProduct = null
        if (this._singleMoveSubmitted) this.showSingleMoveSubmittedPrompt()
      } else if (payload.type === 'progress') {
        this.moveStatus = 'progress'
        if (this._singleMoveSubmitted) this.showSingleMoveSubmittedPrompt()
        this.currentProduct = payloadProducts[0] || payload.data || null
        this.mergeMovedProducts(payloadProducts)
        if (Number.isFinite(explicitSuccessCount) && explicitSuccessCount >= 0) {
          this.moveSuccessCount = explicitSuccessCount
        } else if (this.movedProducts.length > this.moveSuccessCount) {
          this.moveSuccessCount = this.movedProducts.length
        }
      } else if (payload.type === 'success') {
        this.moveStatus = 'success'
        this.moving = false
        // #22 记录最近一次搬家完成时间（本地），历史页展示"距离上次搬家完成多久"
        this.recordLastMoveAt()
        this._selectedIds = {}
        this.selectedIds = {}
        this._selectedCount = 0
        this._selectionVersion++
        if (this.selectAllMode === 'none') {
          this.selectAllMode = 'no'
        } else {
          this.selectAllMode = 'none'
        }
        this.$forceUpdate()
        this.currentProduct = null
        if (payloadProducts.length > 0) {
          this.movedProducts = []
          this.mergeMovedProducts(payloadProducts)
          // #17 搬家成功后把后端确认搬成功的商品写入本地已搬家标记
          this.recordMovedProducts(payloadProducts)
        }
        if (Number.isFinite(explicitSuccessCount) && explicitSuccessCount >= 0) {
          this.moveSuccessCount = explicitSuccessCount
        } else if (this.movedProducts.length > 0) {
          this.moveSuccessCount = this.movedProducts.length
        } else {
          this.moveSuccessCount = this.progressCurrent || this.progressTotal || this.moveSuccessCount
        }
        this._cleanupWs()
      } else if (payload.type === 'error') {
        this.moveStatus = 'error'
        this.moving = false
        this._cleanupWs()
      }
    },

    goToMoved() {
      this.showProgress = false
    },

    goToAlbum() {
      this.showProgress = false
      uni.navigateTo({
        url: `/subpages/user/user?userId=${this.userId}&fromSingleMove=1`
      })
    },

    closeProgress() {
      this.showProgress = false
      this.moving = false
      this._cleanupWs()
    },
    allCountChange() {
      this.showDropdown = true
    },
    async selectOption(e) {
      const sljValue = Number((e && e.detail ? e.detail.value : 0) || 0)
      this.showDropdown = false
      await this.loadByNum(sljValue, 0, this.searchKeyword)
    },
    changeRemoveTextPrice() {
      this.markSettingsDraftChanged()
      this.removeTextPrice = !this.removeTextPrice
    },
    // #20 描述价格屏蔽 / 描述价格提取
    changeDescPriceShield(e) {
      this.descPriceShield = e.checked
      this.markSettingsDraftChanged()
    },
    changeDescPriceExtract(e) {
      this.descPriceExtract = e.checked
      this.markSettingsDraftChanged()
    },
    // #16 屏蔽联系方式 / 屏蔽联系图片
    changeHideContact(e) {
      this.hideContact = e.checked
      this.markSettingsDraftChanged()
    },
    changeHideContactImage(e) {
      this.hideContactImage = e.checked
      this.markSettingsDraftChanged()
    },
    // #16 过滤商品描述中的联系方式（微信号 / 电话 / QQ），与 transferProduct 保持一致
    filterContactFromText(text) {
      if (!text) return text
      let r = String(text)
      r = r.replace(/(?:微信|wx|weixin|V信|v信|薇信|威信)[号:\s：]*[A-Za-z0-9_\-]{4,20}/gi, '')
      r = r.replace(/(?:QQ|qq|Qq)[号:\s：]*\d{5,12}/g, '')
      r = r.replace(/(?:电话|手机|tel|TEL|联系|咨询)[号:\s：]*1[3-9]\d{9}/g, '')
      r = r.replace(/1[3-9]\d{9}/g, '')
      return r.replace(/\n{3,}/g, '\n\n').trim()
    },
    // #16 提交前对商品描述应用屏蔽联系方式（文字部分前端可做；联系图片交由后端处理）
    applyContactToProduct(product) {
      if (!product || typeof product !== 'object') return product
      if (!this.hideContact) return product
      const desc = product.description
      if (!desc) return product
      const filtered = this.filterContactFromText(desc)
      if (filtered === desc) return product
      return Object.assign({}, product, {
        description: filtered
      })
    },
    // #21 库存设置
    changeInventoryFetch(e) {
      this.$set(this.autoUpdateConfig, 'inventory', e.checked)
      this.markSettingsDraftChanged()
    },
    updateCustomInventory(e) {
      const value = e && e.detail ? String(e.detail.value || '').trim() : ''
      this.customInventory = value
      this.markSettingsDraftChanged()
    },
    updateZeroInventory(e) {
      const value = e && e.detail ? String(e.detail.value || '').trim() : ''
      this.zeroInventory = value
      this.markSettingsDraftChanged()
    },
    // #20/#21 本地兜底持久化（后端字段就绪前保证配置刷新不丢）
    getAdvancedConfigStorageKey() {
      return `banjia_advanced_config_${this.userId || ''}_${encodeURIComponent(this.resourceUrl || '')}`
    },
    loadAdvancedConfigLocal() {
      try {
        const raw = uni.getStorageSync(this.getAdvancedConfigStorageKey())
        return raw && typeof raw === 'object' ? raw : {}
      } catch (error) {
        return {}
      }
    },
    saveAdvancedConfigLocal() {
      try {
        uni.setStorageSync(this.getAdvancedConfigStorageKey(), {
          descPriceShield: !!this.descPriceShield,
          descPriceExtract: !!this.descPriceExtract,
          hideContact: !!this.hideContact,
          hideContactImage: !!this.hideContactImage,
          customInventory: this.customInventory || '',
          zeroInventory: this.zeroInventory || ''
        })
      } catch (error) {
      }
    },
    // #22 记录最近搬家完成时间（本地），历史页据此展示"距离上次搬家完成多久"
    recordLastMoveAt() {
      try {
        const key = `banjia_last_move_at_${this.userId || ''}_${encodeURIComponent(this.resourceUrl || '')}`
        uni.setStorageSync(key, Date.now())
      } catch (error) {
      }
    },
    formatWaitTime(seconds) {
      if (!seconds || seconds <= 0) return '计算中...'
      if (seconds < 60) return seconds + '秒'
      const minutes = Math.floor(seconds / 60)
      const remainSeconds = seconds % 60
      if (minutes < 60) return remainSeconds > 0 ? `${minutes}分${remainSeconds}秒` : `${minutes}分钟`
      const hours = Math.floor(minutes / 60)
      const remainMinutes = minutes % 60
      return remainMinutes > 0 ? `${hours}小时${remainMinutes}分` : `${hours}小时`
    },
    extractQueryConfigPayload(rsp) {
      if (!rsp) return null
      const payload = rsp.data
      if (!payload) return null
      if (payload && typeof payload === 'object' && payload.data !== undefined) {
        if (payload.data && typeof payload.data === 'object') {
          return payload.data
        }
        if (typeof payload.data === 'string') {
          try {
            const parsed = JSON.parse(payload.data)
            if (parsed && typeof parsed === 'object') {
              return parsed
            }
          } catch (error) {
          }
        }
      }
      if (payload && typeof payload === 'object' && typeof payload.jsonConfig === 'string') {
        try {
          const parsed = JSON.parse(payload.jsonConfig)
          if (parsed && typeof parsed === 'object') {
            return parsed
          }
        } catch (error) {
        }
      }
      return payload && typeof payload === 'object' ? payload : null
    },
    getDefaultPriceConfig() {
      return {
        mode: 'change',
        changeType: 'amount',
        direction: 'add'
      }
    },
    getDefaultMultiPrices() {
      return [{
        key: 'purchase',
        label: '拿货价',
        direction: 'add',
        valueStr: ''
      }, {
        key: 'sale',
        label: '售价',
        direction: 'add',
        valueStr: ''
      }, {
        key: 'wholesale',
        label: '批发价',
        direction: 'add',
        valueStr: ''
      }, {
        key: 'bundle',
        label: '打包价',
        direction: 'add',
        valueStr: ''
      }, {
        key: 'dropship',
        label: '代发价',
        direction: 'add',
        valueStr: ''
      }]
    },
    getDefaultCopyConfig() {
      return {
        mode: 'keyword',
        keywordRules: [{
          from: '',
          to: ''
        }],
        fullText: '',
        appendText: '',
        appendPosition: 'suffix'
      }
    },
    getInputText(value) {
      if (value === undefined || value === null) return ''
      return String(value)
    },
    normalizeCopyConfig(config = {}) {
      const source = config && typeof config === 'object' ? config : {}
      const rules = Array.isArray(source.keywordRules) && source.keywordRules.length > 0
          ? source.keywordRules
          : [{from: '', to: ''}]
      return {
        ...this.getDefaultCopyConfig(),
        mode: source.mode || 'keyword',
        keywordRules: rules.map(rule => ({
          from: this.getInputText(rule && rule.from),
          to: this.getInputText(rule && rule.to)
        })),
        fullText: this.getInputText(source.fullText),
        appendPosition: source.appendPosition || 'suffix',
        appendText: this.getInputText(source.appendText)
      }
    },
    updateCopyConfig(config = {}) {
      this.markSettingsDraftChanged()
      this.copyConfig = this.normalizeCopyConfig(config)
    },
    toggleAutoUpdateField(fieldName) {
      if (!fieldName) return
      this.markSettingsDraftChanged()
      const currentValue = !!this.autoUpdateConfig[fieldName]
      this.$set(this.autoUpdateConfig, fieldName, !currentValue)
    },
    async loadMoveNotificationTemplate() {
      // #ifdef MP-WEIXIN
      try {
        const response = await getMoveNotificationTemplate()
        this._moveNotificationTemplate = response && response.success && response.data
          ? response.data.templateId || '' : ''
      } catch (e) {
        this._moveNotificationTemplate = ''
        console.warn('搬家通知模板加载失败', e)
      }
      // #endif
    },
    requestMoveNotification() {
      // 必须从用户点击回调直接调用，不能等保存配置等网络请求完成后才请求授权。
      // #ifdef MP-WEIXIN
      const templateId = this._moveNotificationTemplate
      if (templateId) {
        return new Promise(resolve => {
          uni.requestSubscribeMessage({
            tmplIds: [templateId],
            fail: error => console.warn('搬家订阅授权未完成', error),
            complete: resolve
          })
        }).catch(error => console.warn('搬家订阅授权调用失败', error))
      }
      // #endif
      return Promise.resolve()
    },
    async confirmMove() {
      if (!this.validateCustomCategorySelection()) {
        return
      }
      await this.requestMoveNotification()
      const hasCapacity = await this.ensureTaskCapacity({
        fallbackMessage: '当前搬家任务已达上限，请稍后再试'
      })
      if (!hasCapacity) {
        return
      }
      const saveRsp = await this.saveConfig({
        silent: true
      })
      if (!saveRsp || !saveRsp.success) {
        uni.showToast({
          title: (saveRsp && (saveRsp.message || saveRsp.msg)) || '配置保存失败',
          icon: 'none'
        })
        return
      }
      this.startMove({
        skipTaskCapacityCheck: true
      })
      // uni.showModal({
      // 	title: '确认搬家',
      // 	content: `确定将选中的 ${this.selectedCount} 件商品搬家？`,
      // 	confirmText: '确认',
      // 	cancelText: '取消',
      // 	success: (res) => {
      // 		if (res.confirm) {
      // 			this.showSettings = false
      // 			this.startMove()
      // 		}
      // 	}
      // })
    },
    saveConfig(options = {}) {
      const {silent = false} = options || {}
      const saveVersion = this.configDraftVersion
      const rawSelected = this.products.filter(p => this.isSelected(p.id))
      const movePayload = this.buildMoveRequestPayload({
        selectedProducts: rawSelected,
        includeSettingsTab: true
      })
      this.logAutoUpdateConfigDebug('saveConfig:payload', {
        autoUpdateConfig: movePayload.autoUpdateConfig,
        syncConfig: movePayload.syncConfig,
        settingsTab: movePayload.settingsTab,
        categoryMode: movePayload.categoryMode
      })
      const request = Promise.resolve(this.configSaveQueue)
          .catch(() => {
          })
          .then(() => saveConfigApi(movePayload))
          .then(rsp => {
            if (rsp && rsp.success) {
              this.configPersistedVersion = Math.max(this.configPersistedVersion, saveVersion)
              // 旧保存只确认对应版本，不能把当前草稿当作已保存配置缓存。
              if (saveVersion === this.configDraftVersion) {
                this._savedConfigCache = {
                  ...movePayload
                }
                this.savedConfigLoaded = true
                // #20/#21 本地兜底持久化
                this.saveAdvancedConfigLocal()
              }
            }
            if (silent) {
              return rsp
            }
            if (rsp && rsp.success) {
              uni.showToast({
                title: '配置保存成功',
                icon: 'none'
              })
            } else {
              uni.showToast({
                title: '配置保存失败',
                icon: 'none'
              })
            }
            return rsp
          })
          .catch(e => {
            if (!silent) {
              uni.showToast({
                title: '配置保存失败',
                icon: 'none'
              })
            }
            return {
              success: false,
              message: e && e.message ? e.message : '配置保存失败'
            }
          })
      this.configSaveQueue = request.catch(() => {
      })
      return request
    },
    queryConfig(options = {}) {
      const {silent = true, force = false} = options || {}
      if (!this.userId || !this.resourceUrl) {
        return Promise.resolve(null)
      }
      if (this.savedConfigLoading && this._queryConfigPromise) {
        return this._queryConfigPromise
      }
      if (this.savedConfigLoaded && !force) {
        return Promise.resolve(this._savedConfigCache || null)
      }
      this.savedConfigLoading = true
      // 查询最多读到发起时已确认保存的版本，不能代表当前未保存的草稿。
      const requestVersion = this.configPersistedVersion
      let request = null
      request = queryConfigApi(this.userId, this.resourceUrl).then(rsp => {
        if (!rsp || !rsp.success) {
          return null
        }
        const config = this.extractQueryConfigPayload(rsp)
        const normalizedAutoUpdateConfig = this.normalizeAutoUpdateConfig(config && (config.autoUpdateConfig || config.syncConfig))
        this.logAutoUpdateConfigDebug('queryConfig:response', {
          rawResponse: rsp,
          extractedConfig: config,
          incomingAutoUpdateConfig: config && (config.autoUpdateConfig || config.syncConfig),
          normalizedAutoUpdateConfig,
          currentAutoUpdateConfig: this.autoUpdateConfig
        })
        const normalizedConfig = config && typeof config === 'object'
            ? {
              ...config,
              autoUpdateConfig: {...normalizedAutoUpdateConfig},
              syncConfig: {...normalizedAutoUpdateConfig}
            }
            : config
        // 自动转图运行状态独立于配置草稿，仍需正常刷新。
        if (config && config.autoUpdateConfigFlag) {
          this.isAutoMove = !!config.autoUpdateConfigFlag
        }
        if (requestVersion !== this.configDraftVersion || this.configDraftVersion !== this.configPersistedVersion) {
          return normalizedConfig || null
        }
        this.savedConfigLoaded = true
        this._savedConfigCache = normalizedConfig || null
        if (normalizedConfig && typeof normalizedConfig === 'object' && Object.keys(normalizedConfig).length !== 0) {
          if (normalizedConfig.albumId !== undefined && normalizedConfig.albumId !== null && `${normalizedConfig.albumId}` !== '') {
            this.albumId = `${normalizedConfig.albumId}`
          }
          this.mergeSourceShopInfo({
            name: normalizedConfig.storeName,
            avatar: normalizedConfig.storeAvatar
          })
          this.settingsTab = normalizedConfig.settingsTab ? normalizedConfig.settingsTab : 'category'
          this.categoryMode = this.resolveCategoryModeFromConfig(normalizedConfig)
          if (this.categoryMode === 'custom' && this.customCategories.length === 0) {
            this.loadCustomCategories({
              silent: true
            })
          }
          if (normalizedConfig.customCategoryIds) {
            const tempList = normalizedConfig.customCategoryIds.map((item, index) => {
              return {
                id: `${item}`,
                name: normalizedConfig.customCategoryNames ? normalizedConfig.customCategoryNames[index] : ''
              }
            })
            this.selectedCustomCategories = tempList || []
          } else {
            this.selectedCustomCategories = []
          }
          const priceConfig = normalizedConfig.priceConfig || {}
          this.$set(this.priceConfig, 'mode', priceConfig.mode ? priceConfig.mode : 'change')
          this.removeDecimal = priceConfig.removeDecimal || false
          this.removeTextPrice = priceConfig.removeTextPrice || false
          this.removePrice = priceConfig.removePrice || false
          // #20/#21 描述价格屏蔽/提取、自定义库存：后端字段优先，缺失时用本地兜底
          const advancedLocal = this.loadAdvancedConfigLocal()
          this.descPriceShield = priceConfig.descPriceShield !== undefined
              ? !!priceConfig.descPriceShield
              : !!(advancedLocal && advancedLocal.descPriceShield)
          this.descPriceExtract = priceConfig.descPriceExtract !== undefined
              ? !!priceConfig.descPriceExtract
              : !!(advancedLocal && advancedLocal.descPriceExtract)
          // #16 屏蔽联系方式 / 屏蔽联系图片：后端配置优先，缺失时用本地兜底
          const readContactFlag = (cfgValue, localFlag) => {
            if (cfgValue !== undefined) return !!cfgValue
            if (localFlag !== undefined && localFlag !== null) return !!localFlag
            return false
          }
          this.hideContact = readContactFlag(normalizedConfig.hideContact, advancedLocal && advancedLocal.hideContact)
          this.hideContactImage = readContactFlag(normalizedConfig.hideContactImage, advancedLocal && advancedLocal.hideContactImage)
          const rawCustomInventory = normalizedConfig.customInventory !== undefined
              ? `${normalizedConfig.customInventory == null ? '' : normalizedConfig.customInventory}`
              : this.getInputText(advancedLocal && advancedLocal.customInventory)
          this.customInventory = rawCustomInventory
          const rawZeroInventory = normalizedConfig.zeroInventory !== undefined
              ? `${normalizedConfig.zeroInventory == null ? '' : normalizedConfig.zeroInventory}`
              : this.getInputText(advancedLocal && advancedLocal.zeroInventory)
          this.zeroInventory = rawZeroInventory
          this.$set(this.priceConfig, 'changeType', priceConfig.changeType ? priceConfig.changeType : 'amount')
          this.$set(this.priceConfig, 'direction', priceConfig.direction ? priceConfig.direction : 'add')
          this.priceValueStr = this.getInputText(priceConfig.value)
          if (priceConfig.multiPrices) {
            this.multiPrices = priceConfig.multiPrices.map(item => ({
              key: item.key,
              label: item.label,
              direction: item.direction,
              value: item.value,
              valueStr: item.value
            }))
          } else {
            this.multiPrices = this.getDefaultMultiPrices()
          }
          this.multiPriceUnit = priceConfig.multiPriceMode ? priceConfig.multiPriceMode : 'amount'
          this.copyConfig = this.normalizeCopyConfig(normalizedConfig.remarkConfig || {})
          this.autoUpdateConfig = normalizedAutoUpdateConfig
          this.logAutoUpdateConfigDebug('queryConfig:applied', {
            appliedAutoUpdateConfig: this.autoUpdateConfig,
            settingsTab: this.settingsTab,
            categoryMode: this.categoryMode
          })
        }
        return normalizedConfig || null
      }).catch(e => {
        console.log(e)
        if (!silent) {
          uni.showToast({
            title: '配置查询失败',
            icon: 'none'
          })
        }
        return null
      }).finally(() => {
        this.savedConfigLoading = false
        // #20/#21 本地兜底：后端暂无这些字段时，保证本地保存的开关状态刷新后不丢失
        if (requestVersion === this.configDraftVersion && this.configDraftVersion === this.configPersistedVersion) {
          this.applyAdvancedConfigLocalFallback()
        }
        if (this._queryConfigPromise === request) {
          this._queryConfigPromise = null
        }
      })
      this._queryConfigPromise = request
      return request
    },
    applyAdvancedConfigLocalFallback() {
      const advancedLocal = this.loadAdvancedConfigLocal()
      if (!advancedLocal || typeof advancedLocal !== 'object') return null
      const savedConfig = this._savedConfigCache || {}
      const priceConfig = savedConfig.priceConfig || {}
      // false 和空字符串也是已保存的值，不能据此判断字段缺失。
      ;['hideContact', 'hideContactImage', 'descPriceShield', 'descPriceExtract'].forEach(key => {
        const savedValue = key.startsWith('descPrice') ? priceConfig[key] : savedConfig[key]
        if (savedValue === undefined && advancedLocal[key] !== undefined) {
          this[key] = !!advancedLocal[key]
        }
      })
      ;['customInventory', 'zeroInventory'].forEach(key => {
        if (savedConfig[key] === undefined && advancedLocal[key] !== undefined) {
          const value = advancedLocal[key] == null ? '' : String(advancedLocal[key])
          this[key] = value
        }
      })
      return advancedLocal
    },
    async changeAutoMove(e) {
      const newValue = !!(e && e.detail && e.detail.value)
      if (newValue) {
        this.subtmitMove('1')
        return
      }
      if (this.stopAutoMoveFlg) {
        return
      }
      this.stopAutoMoveFlg = true
      try {
        const rsp = await stopTask(this.userId, this.resourceUrl, '1')
        if (rsp && rsp.success) {
          uni.showToast({
            title: '自动转图停止成功',
            icon: 'none'
          })
        } else {
          uni.showToast({
            title: '自动转图停止失败',
            icon: 'none'
          })
        }
        await this.queryTaskStatus({
          silent: true,
          force: true
        })
      } catch (e) {
        uni.showToast({
          title: '自动转图停止失败',
          icon: 'none'
        })
      } finally {
        this.stopAutoMoveFlg = false
      }
    },
    buildOneKeyTaskTerminalSignature(taskInfo = {}, fallbackMessage = '') {
      return [
        taskInfo.taskId || '',
        taskInfo.queueStatus || '',
        taskInfo.taskStatus || '',
        taskInfo.progress || '',
        taskInfo.cancelStatus || '',
        taskInfo.message || fallbackMessage || ''
      ].join('|')
    },
    consumeOneKeyTaskTerminalState(taskInfo = {}, fallbackMessage = '', options = {}) {
      const {notify = true} = options || {}
      this.stopTaskStatusPolling()
      const signature = this.buildOneKeyTaskTerminalSignature(taskInfo, fallbackMessage)
      const status = this.getOneKeyDisplayStatus(taskInfo)
      // #22 一键搬家完成时记录时间（本地），历史页展示"距离上次搬家完成多久"
      if (status === 'finished') {
        this.recordLastMoveAt()
      }
      const title = this.getOneKeyTaskStatusLabel(status) || taskInfo.message || fallbackMessage || '任务已结束'
      if (notify && signature && this.lastTaskTerminalSignature !== signature) {
        this.lastTaskTerminalSignature = signature
        uni.showToast({
          title,
          icon: 'none'
        })
      }
      this.clearOneKeyTaskState({
        canStartMove: true,
        moveButtonDisabled: false
      })
    },
    changeRemoveDecimal() {
      this.markSettingsDraftChanged()
      this.removeDecimal = !this.removeDecimal
    },
    changeRemovePrice() {
      this.markSettingsDraftChanged()
      this.removePrice = !this.removePrice
    },
    hasActiveOneKeyTaskState() {
      const status = this.getOneKeyDisplayStatus()
      return !!(
          this.hasOneKeyTask ||
          this.isExecuting ||
          this.isMoving ||
          status === 'waiting' ||
          status === 'running' ||
          status === 'canceling' ||
          this.cancelStatus === 'pending'
      )
    },
    buildOptimisticOneKeyTaskState(message = '') {
      const text = String(message || '').trim()
      return {
        taskId: '',
        taskStatus: 'running',
        queue_status: 'running',
        queueStatus: 'running',
        displayStatus: 'running',
        isExecuting: true,
        isMoving: true,
        canStartMove: false,
        moveButtonDisabled: true,
        queue_position: 0,
        people_ahead: 0,
        estimated_wait_seconds: 0,
        cancelStatus: 'none',
        cancelAccepted: false,
        message: text
      }
    },
    async moveTrigger(value) {
      this.settingType = value
      this.openSettings(false)
      if (value === '2' || this.hasOneKeyTask || !this.taskStatusLoaded) {
        this.queryTaskStatus({
          silent: true,
          force: true,
          silentChecking: value === '2' && !this.hasOneKeyTask
        })
      }
      if (!this.savedConfigLoaded && !this.savedConfigLoading) {
        this.queryConfig({
          silent: true
        })
      }
    },
    handleMoveQuotaError() {
      // 云空间已满：统一弹 VIP 弹窗（去扩容 / 先去清理）
      promptStorageFull(this, {
        content: '搬家会占用云空间，请先清理或扩容后再试'
      })
    },
    async subtmitMove(type) {
      if (this.stopAutoMoveFlg) {
        return
      }
      const isAutoMoveTask = String(type) === '1'
      if (!this.validateCustomCategorySelection()) {
        return
      }
      if (!isAutoMoveTask) await this.requestMoveNotification()
      const hasCapacity = await this.ensureTaskCapacity({
        fallbackMessage: isAutoMoveTask
            ? '当前自动转图任务已达上限，请稍后再试'
            : '当前一键搬家任务已达上限，请稍后再试'
      })
      if (!hasCapacity) {
        return
      }
      const saveRsp = await this.saveConfig({
        silent: true
      })
      if (!saveRsp || !saveRsp.success) {
        uni.showToast({
          title: (saveRsp && (saveRsp.message || saveRsp.msg)) || '配置保存失败',
          icon: 'none'
        })
        return
      }
      const rawSelected = this.products.filter(p => this.isSelected(p.id))
      if (!isAutoMoveTask) {
        const hadActiveTaskBeforeSubmit = this.hasActiveOneKeyTaskState()
        const movePayload = this.buildMoveRequestPayload({
          selectedProducts: rawSelected,
          includeProducts: true
        })
        this.oneKeySubmitting = true
        if (!hadActiveTaskBeforeSubmit) {
          this.applyOneKeyTaskState(this.buildOptimisticOneKeyTaskState(''))
        }
        try {
          const rsp = await oneKeyMove(movePayload)
          this.applyTaskLimitState(rsp, rsp && (rsp.message || rsp.msg || ''))
          if (rsp && rsp.success) {
            this.oneKeyDailyLimitReached = false
            const snapshot = rsp.data && typeof rsp.data === 'object' ? rsp.data : null
            const taskInfo = snapshot
                ? this.applyOneKeyTaskState(snapshot)
                : this.applyOneKeyTaskState(this.buildOptimisticOneKeyTaskState(rsp.message || rsp.msg || ''))
            if (taskInfo && taskInfo.isTerminal) {
              this.consumeOneKeyTaskTerminalState(taskInfo, rsp.message || taskInfo.message || '')
            } else {
              this.startTaskStatusPolling()
              uni.showToast({
                title: this.getOneKeyTaskStatusLabel(this.getOneKeyDisplayStatus(taskInfo)) || '一键搬家已提交',
                icon: 'none'
              })
            }
            return
          }
          if (!hadActiveTaskBeforeSubmit) {
            this.clearOneKeyTaskState({
              canStartMove: true,
              moveButtonDisabled: false
            })
          }
          await this.queryTaskStatus({
            silent: true,
            force: true
          })
          if (this.taskLimitReached) {
            uni.showToast({
              title: this.getTaskLimitToastText('当前一键搬家任务已达上限，请稍后再试'),
              icon: 'none'
            })
          } else if (this.hasActiveOneKeyTaskState()) {
            uni.showToast({
              title: this.getOneKeyTaskStatusLabel(this.getOneKeyDisplayStatus()) || '当前已有一键搬家任务',
              icon: 'none'
            })
          } else if (/空间不足|云空间|配额/.test(String((rsp && (rsp.message || rsp.msg)) || ''))) {
            this.handleMoveQuotaError((rsp && (rsp.message || rsp.msg)) || '')
          } else {
            uni.showToast({
              title: (rsp && (rsp.message || rsp.msg)) || '一键搬家开启失败',
              icon: 'none'
            })
          }
        } catch (e) {
          if (!hadActiveTaskBeforeSubmit) {
            this.clearOneKeyTaskState({
              canStartMove: true,
              moveButtonDisabled: false
            })
          }
          const errText = (e && (e.message || e.msg || e.errMsg)) || ''
          if (/空间不足|云空间|配额/.test(String(errText))) {
            this.handleMoveQuotaError(errText)
          } else {
          uni.showToast({
            title: '一键搬家开启失败',
            icon: 'none'
          })
          }
        } finally {
          this.oneKeySubmitting = false
        }
        return
      }
      const movePayload = this.buildMoveRequestPayload({
        selectedProducts: rawSelected
      })
      await autoMove(movePayload).then(rsp => {
        this.applyTaskLimitState(rsp, rsp && (rsp.message || rsp.msg || ''))
        if (rsp && rsp.success) {
          uni.showToast({
            title: '自动转图开启成功',
            icon: 'none'
          })
        } else if (this.taskLimitReached) {
          uni.showToast({
            title: this.getTaskLimitToastText('当前自动转图任务已达上限，请稍后再试'),
            icon: 'none'
          })
        } else {
          uni.showToast({
            title: (rsp && (rsp.message || rsp.msg)) || '自动转图开启失败',
            icon: 'none'
          })
        }
      }).catch(() => {
        uni.showToast({
          title: '自动转图开启失败',
          icon: 'none'
        })
      })
      await this.queryTaskStatus({
        silent: true,
        force: true
      })
    },
    submitOneKeyMove() {
      return this.subtmitMove('2')
    },
    async queryTaskStatus(options = {}) {
      const {force = false, silentChecking = false} = options || {}
      if (this._queryTaskStatusPending) {
        return null
      }
      const hadActiveTaskBeforeQuery = this.hasActiveOneKeyTaskState()
      if (!silentChecking) {
        this.taskStatusChecking = true
      }
      if (this.taskStatusLoaded && !force) {
        if (!silentChecking) {
          this.taskStatusChecking = false
        }
        return {
          hasOneKeyTask: this.hasOneKeyTask,
          taskStatus: this.taskStatus,
          queueStatus: this.queueStatus,
          queuePosition: this.queuePosition,
          peopleAhead: this.peopleAhead,
          estimatedWaitSeconds: this.estimatedWaitSeconds,
          isExecuting: this.isExecuting,
          isMoving: this.isMoving,
          canStartMove: this.canStartMove,
          moveButtonDisabled: this.moveButtonDisabled,
          progress: this.progress
        }
      }
      this._queryTaskStatusPending = true
      try {
        const rsp = await queryTask(this.userId, this.resourceUrl)
        const limitInfo = this.applyTaskLimitState(rsp, rsp && (rsp.message || rsp.msg || ''))
        this.taskStatusLoaded = true
        if (rsp && rsp.success) {
          if (rsp.data == null) {
            this.stopTaskStatusPolling()
            this.clearOneKeyTaskState({
              canStartMove: true,
              moveButtonDisabled: false
            })
            if (limitInfo && limitInfo.limitReached) {
              return {
                taskLimitReached: true,
                maxParallelTasks: limitInfo.maxParallelTasks,
                currentRunningTasks: limitInfo.currentRunningTasks
              }
            }
            return null
          }
          const taskData = rsp.data || {}
          const taskInfo = this.applyOneKeyTaskState(taskData)
          if (taskInfo && taskInfo.isTerminal) {
            this.consumeOneKeyTaskTerminalState(taskInfo, '', {
              notify: hadActiveTaskBeforeQuery
            })
            return taskData
          }
          if (taskInfo && taskInfo.hasTask) {
            this.oneKeyDailyLimitReached = false
            this.startTaskStatusPolling()
          } else {
            this.stopTaskStatusPolling()
          }
          return taskData
        }
        if (this.hasActiveOneKeyTaskState()) {
          this.startTaskStatusPolling()
          return {
            hasOneKeyTask: true,
            taskStatus: this.getOneKeyDisplayStatus() || this.taskStatus,
            queueStatus: this.queueStatus,
            queuePosition: this.queuePosition,
            peopleAhead: this.peopleAhead,
            estimatedWaitSeconds: this.estimatedWaitSeconds,
            isExecuting: this.isExecuting,
            isMoving: this.isMoving,
            canStartMove: this.canStartMove,
            moveButtonDisabled: this.moveButtonDisabled,
            progress: this.progress
          }
        }
        this.stopTaskStatusPolling()
        this.clearOneKeyTaskState({
          canStartMove: true,
          moveButtonDisabled: false
        })
        if (!(limitInfo && limitInfo.limitReached)) {
          this.clearTaskLimitState()
        }
        return null
      } catch (e) {
        console.log(e)
        if (this.hasActiveOneKeyTaskState()) {
          this.startTaskStatusPolling()
          return {
            hasOneKeyTask: true,
            taskStatus: this.getOneKeyDisplayStatus() || this.taskStatus,
            queueStatus: this.queueStatus,
            queuePosition: this.queuePosition,
            peopleAhead: this.peopleAhead,
            estimatedWaitSeconds: this.estimatedWaitSeconds,
            isExecuting: this.isExecuting,
            isMoving: this.isMoving,
            canStartMove: this.canStartMove,
            moveButtonDisabled: this.moveButtonDisabled,
            progress: this.progress
          }
        }
        return null
      } finally {
        this._queryTaskStatusPending = false
        if (!silentChecking) {
          this.taskStatusChecking = false
        }
      }
    },
    async stopMove() {
      if (this.stopOneKeyTaskFlg) {
        return
      }
      this.stopOneKeyTaskFlg = true
      const hadActiveTask = this.hasActiveOneKeyTaskState()
      this.stopTaskStatusPolling()
      try {
        const rsp = await stopTask(this.userId, this.resourceUrl, '2')
        if (!rsp || !rsp.success) {
          uni.showToast({
            title: '任务停止失败',
            icon: 'none'
          })
          if (this.hasActiveOneKeyTaskState()) {
            this.startTaskStatusPolling()
          }
          return
        }
        const applyPendingCancelState = (baseState = {}) => {
          const taskInfo = this.applyOneKeyTaskState(this.buildPendingCancelOneKeyTaskState(baseState))
          this.startTaskStatusPolling()
          return taskInfo
        }
        const snapshot = rsp.data && typeof rsp.data === 'object' ? rsp.data : null
        if (snapshot) {
          const taskInfo = this.applyOneKeyTaskState(snapshot)
          if (taskInfo.isTerminal) {
            this.consumeOneKeyTaskTerminalState(taskInfo, rsp.message || taskInfo.message || '')
            return
          }
          if (taskInfo.isCanceling) {
            this.startTaskStatusPolling()
            uni.showToast({
              title: this.getOneKeyTaskStatusLabel(this.getOneKeyDisplayStatus(taskInfo)) || '取消中',
              icon: 'none'
            })
            return
          }
          if (taskInfo.hasTask) {
            applyPendingCancelState(snapshot)
            uni.showToast({
              title: this.getOneKeyTaskStatusLabel(this.getOneKeyDisplayStatus(taskInfo)) || rsp.message || '任务状态已更新',
              icon: 'none'
            })
            return
          }
          this.clearOneKeyTaskState({
            canStartMove: taskInfo.canStartMove !== false,
            moveButtonDisabled: !!taskInfo.moveButtonDisabled
          })
          return
        }
        if (hadActiveTask) {
          applyPendingCancelState(this.oneKeyTaskInfo)
          uni.showToast({
            title: this.getOneKeyTaskStatusLabel('canceling') || rsp.message || '取消中',
            icon: 'none'
          })
          return
        }
        await this.queryTaskStatus({
          silent: true,
          force: true
        })
        if (this.hasActiveOneKeyTaskState()) {
          this.startTaskStatusPolling()
          uni.showToast({
            title: this.getOneKeyTaskStatusLabel(this.getOneKeyDisplayStatus()) || rsp.message || '取消请求已提交',
            icon: 'none'
          })
          return
        }
        uni.showToast({
          title: rsp.message || '当前无一键搬家任务',
          icon: 'none'
        })
      } catch (e) {
        console.log(e)
        uni.showToast({
          title: '任务停止失败',
          icon: 'none'
        })
      } finally {
        this.stopOneKeyTaskFlg = false
      }
    }
  }
}
</script>

<style scoped>
.page {
  height: 100vh;
  min-height: 100vh;
  /* #ifdef H5 */
  /* H5 端本页未设 navigationStyle:custom，存在 60px 原生导航栏
     (uni-page-head)。100vh 会把页面撑到视口之外导致 body 滚动。
     扣除导航栏高度，让页面正好占满可视区。 */
  height: calc(100vh - 60px);
  min-height: calc(100vh - 60px);
  /* #endif */
  display: flex;
  flex-direction: column;
  background: #f5f6fa;
  overflow: hidden;
}

.page-body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  position: relative;
}

/* 加载 */
.loading-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 200rpx 0;
}

/* 容器相对定位，用于绝对定位下拉菜单 */
.link-dropdown-container {
  position: relative;
  display: inline-block;
}

.dropdown-menu {
  position: absolute;
  top: calc(100% + 4px);
  left: 0;
  min-width: 140px;
  background: white;
  border-radius: 6px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.15);
  list-style: none;
  margin: 0;
  padding: 4px 0;
  z-index: 1000;
  overflow: hidden;
}

/* 下拉菜单选项样式 */
.dropdown-item {
  padding: 8px 16px;
  font-size: 14px;
  color: #2c3e50;
  cursor: pointer;
  transition: background 0.2s;
}

.dropdown-item:hover {
  background-color: #f5f7fa;
}

/* 当前选中项的样式 */
.dropdown-item.is-selected {
  color: #409eff;
  background-color: #ecf5ff;
}

/* 过渡动画 */
.dropdown-fade-enter-active,
.dropdown-fade-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.dropdown-fade-enter-from,
.dropdown-fade-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}

/* 链接样式 */
.link-trigger {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #409eff;
  /* 蓝色文字 */
  text-decoration: underline;
  /* 添加下划线 */
  text-decoration-color: #409eff;
  /* 下划线颜色与文字一致（可选） */
  text-decoration-thickness: 2px;
  /* 下划线粗细（可选） */
  font-size: 28rpx;
  padding: 8rpx 0;
}

.spinner {
  width: 80rpx;
  height: 80rpx;
  border: 6rpx solid #e0e4ff;
  border-top-color: #4F7EFF;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
  margin-bottom: 24rpx;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.loading-text {
  font-size: 28rpx;
  color: #888;
}

/* 错误 */
.error-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 120rpx 40rpx;
  gap: 24rpx;
}

.error-icon {
  font-size: 80rpx;
}

.error-text {
  font-size: 28rpx;
  color: #666;
  text-align: center;
}

.retry-btn {
  background: #4F7EFF;
  color: #fff;
  border-radius: 40rpx;
  font-size: 28rpx;
  padding: 16rpx 48rpx;
  border: none;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx 24rpx;
  background: #fff;
  border-bottom: 1rpx solid #eee;
  position: relative;
  z-index: 20;
}

.select-all {
  display: flex;
  align-items: center;
  gap: 16rpx;
}

.select-label {
  font-size: 28rpx;
  color: #333;
}

.count-text {
  font-size: 26rpx;
  color: #888;
}

/* 复选框 */
.checkbox {
  width: 44rpx;
  height: 44rpx;
  border-radius: 10rpx;
  border: 2rpx solid #ccc;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.checkbox.checked {
  background: #4F7EFF;
  border-color: #4F7EFF;
}

.check-mark {
  font-size: 26rpx;
  color: #fff;
  font-weight: bold;
}

/* 商品列表 */
.product-list-shell {
  position: relative;
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.product-list {
  /* #17/#18：scroll-view 宿主高度问题修复。
     H5 端：宿主 height:100% 在 flex 拉伸父级（.product-list-shell 为
     flex item）下解析失败，内部 wrap/main 被内容撑开，滚动容器高度
     异常、滚动条溢出视口、界面卡住。改用 flex 贯穿——宿主与内部
     wrap/main 通过 flex:1 相互填满，main 成为真正滚动容器
     （配合文件底部非 scoped H5 样式块）。
     微信小程序端：scroll-view 为原生组件，用 absolute 填满 shell
     提供确定高度即可正常滚动。 */
  /* #ifdef H5 */
  position: relative;
  flex: 1 1 0%;
  min-height: 0;
  /* #endif */
  /* #ifndef H5 */
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  /* #endif */
  background: #f6f7fb;
}
.scroll-content-inner {
  //min-height: 100%;
}
.content-panel {
  padding: 16rpx 20rpx 8rpx;
}

.search-anchor-wrap {
  position: sticky;
  top: 0;
  z-index: 30;
  padding: 14rpx 20rpx;
  background: #f6f7fb;
  box-sizing: border-box;
}

.filter-panel {
  padding: 0 20rpx;
}

.shop-summary-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: linear-gradient(180deg, #ffffff 0%, #f8fbff 100%);
  border-radius: 22rpx;
  padding: 20rpx;
  box-shadow: 0 8rpx 22rpx rgba(50, 82, 173, 0.08);
}

.shop-summary-avatar {
  width: 72rpx;
  height: 72rpx;
  border-radius: 24rpx;
  flex-shrink: 0;
  background: #e8edf7;
}

.shop-summary-main {
  min-width: 0;
  width: 100%;
  margin-top: 12rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.shop-summary-top {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
}

.shop-summary-name {
  font-size: 28rpx;
  font-weight: 600;
  color: #1f2937;
  line-height: 1.35;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  text-align: center;
}

.shop-summary-badge {
  padding: 6rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(79, 126, 255, 0.12);
  color: #4F7EFF;
  font-size: 20rpx;
  font-weight: 600;
  flex-shrink: 0;
}

.shop-summary-subtitle {
  display: block;
  margin-top: 6rpx;
  font-size: 20rpx;
  color: #7b8794;
  text-align: center;
}

.stats-board {
  display: flex;
  align-items: center;
  justify-content: space-around;
  background: #fff;
  border-radius: 20rpx;
  padding: 16rpx 18rpx;
  margin-top: 14rpx;
  box-shadow: 0 6rpx 18rpx rgba(15, 23, 42, 0.05);
}

.stats-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8rpx;
}

.stats-value {
  font-size: 30rpx;
  font-weight: 700;
  color: #111827;
  line-height: 1;
}

.stats-label {
  font-size: 20rpx;
  color: #6b7280;
}

.stats-divider {
  width: 2rpx;
  height: 38rpx;
  background: #edf1f5;
}

.content-tabs-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 14rpx;
}

.content-tabs {
  display: flex;
  align-items: center;
  gap: 24rpx;
}

.content-tab {
  font-size: 25rpx;
  color: #80889a;
  font-weight: 500;
  position: relative;
  padding-bottom: 4rpx;
}

.content-tab-active {
  color: #4F7EFF;
  font-weight: 700;
}

.content-tab-active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 6rpx;
  border-radius: 999rpx;
  background: #4F7EFF;
}

.content-filter-link,
.search-filter-link {
  font-size: 24rpx;
  color: #4F7EFF;
  font-weight: 600;
  flex-shrink: 0;
}

.search-row {
  display: flex;
  align-items: center;
  gap: 14rpx;
}

.search-action-group {
  display: flex;
  align-items: center;
  gap: 12rpx;
  flex-shrink: 0;
}

.search-box {
  flex: 1;
  display: flex;
  align-items: center;
  background: #ffffff;
  border-radius: 18rpx;
  padding: 0 18rpx;
  height: 68rpx;
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.05);
}

.search-icon {
  font-size: 24rpx;
  color: #a0a8b8;
  margin-right: 12rpx;
}

.search-input {
  flex: 1;
  font-size: 24rpx;
  color: #1f2937;
}

.search-action-btn {
  flex-shrink: 0;
  min-width: 98rpx;
  padding: 0 18rpx;
  height: 68rpx;
  border-radius: 18rpx;
  background: linear-gradient(135deg, #4F7EFF 0%, #3F6DF2 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8rpx 18rpx rgba(79, 126, 255, 0.24);
}

.search-action-btn-secondary {
  background: #ffffff;
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.08);
}

.search-action-text {
  font-size: 24rpx;
  color: #fff;
  font-weight: 600;
}

.search-action-text-secondary {
  color: #4F7EFF;
}

.active-filter-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-top: 12rpx;
}

.active-filter-chip {
  display: inline-flex;
  align-items: center;
  background: rgba(79, 126, 255, 0.12);
  border-radius: 999rpx;
  padding: 8rpx 16rpx;
}

.active-filter-chip-text {
  font-size: 22rpx;
  color: #4F7EFF;
}

.active-filter-chip-close {
  font-size: 20rpx;
  color: #4F7EFF;
  margin-left: 8rpx;
  padding: 4rpx 2rpx 4rpx 6rpx;
  line-height: 1;
  opacity: 0.7;
}
.list-section-state {
  min-height: 420rpx;
  margin: 16rpx 24rpx 0;
  padding: 24rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
}

.list-section-state-card {
  width: 100%;
  max-width: 420rpx;
  min-height: 220rpx;
  padding: 32rpx 24rpx;
  border-radius: 24rpx;
  background: #f6f7fb;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  box-sizing: border-box;
  gap: 16rpx;
}

.list-section-state-card-error {
  gap: 12rpx;
}

.list-section-state .loading-text,
.list-section-state .error-text {
  text-align: center;
}

.search-progress-wrap {
  margin: 16rpx 24rpx 0;
  padding: 18rpx 22rpx;
  max-width: 640rpx;
  border-radius: 18rpx;
  background: rgba(79, 126, 255, 0.08);
  box-shadow: 0 8rpx 20rpx rgba(79, 126, 255, 0.08);
}

.search-progress-text {
  font-size: 22rpx;
  color: #3F6DF2;
  line-height: 1.5;
  text-align: center;
}

.empty-result {
  margin: 28rpx 24rpx 0;
  padding: 48rpx 24rpx;
  border-radius: 24rpx;
  background: #fff;
  text-align: center;
  box-shadow: 0 8rpx 24rpx rgba(15, 23, 42, 0.05);
}

.empty-result-title {
  display: block;
  font-size: 28rpx;
  color: #1f2937;
  font-weight: 600;
}

.empty-result-desc {
  display: block;
  margin-top: 10rpx;
  font-size: 22rpx;
  color: #94a3b8;
}

.empty-result-btn {
  margin-top: 20rpx;
  min-width: 240rpx;
  height: 72rpx;
  padding: 0 28rpx;
  border-radius: 999rpx;
  border: none;
  background: linear-gradient(135deg, #4F7EFF 0%, #3F6DF2 100%);
  color: #fff;
  font-size: 26rpx;
  font-weight: 600;
}

.empty-result-btn::after {
  border: none;
}

.date-divider {
  display: flex;
  align-items: center;
  padding: 20rpx 24rpx;
  gap: 16rpx;
}

.date-divider-line {
  flex: 1;
  height: 1rpx;
  background: #e0e0e0;
}

.date-divider-text {
  font-size: 22rpx;
  color: #bbb;
  white-space: nowrap;
}

.date-header {
  background: rgba(246, 247, 251, 0.96);
  padding: 10rpx 24rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.date-header-text {
  font-size: 24rpx;
  color: #999;
  font-weight: 600;
}

.date-header-clickable {
  cursor: pointer;
}

.date-header-top {
  display: flex;
  align-items: center;
  gap: 8rpx;
}

.date-header-arrow {
  width: 0;
  height: 0;
  border-top: 10rpx solid transparent;
  border-bottom: 10rpx solid transparent;
  border-left: 14rpx solid #1f2937;
  flex-shrink: 0;
  transition: transform 0.2s ease;
}

.date-header-arrow-expanded {
  transform: rotate(90deg);
}

.product-card {
  display: flex;
  align-items: flex-start;
  flex-wrap: wrap;
  gap: 16rpx;
  background: #fff;
  margin: 14rpx 20rpx;
  padding: 16rpx;
  border-radius: 20rpx;
  box-shadow: 0 8rpx 20rpx rgba(15, 23, 42, 0.06);
}
.product-card.product-card-display{
  display:none;
}
.product-body {
  flex: 1;
  display: flex;
  align-items: flex-start;
  gap: 16rpx;
  min-width: 0;
}

.product-media {
  position: relative;
  flex-shrink: 0;
}

.product-gallery {
  width: 100%;
  display: flex;
  flex-direction: row;
  gap: 8rpx;
  margin-top: 12rpx;
  box-sizing: border-box;
}

.product-gallery-item {
  position: relative;
  width: calc((100% - 32rpx) / 5);
  height: 0;
  padding-top: calc((100% - 32rpx) / 5);
  flex-shrink: 0;
  overflow: hidden;
  background-color: #f5f5f5;
  border-radius: 8rpx;
}

.product-gallery-image {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  display: block;
  border-radius: 8rpx;
}

.product-gallery-more {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.45);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 36rpx;
  font-weight: 600;
}

.product-img {
  width: 144rpx;
  height: 144rpx;
  border-radius: 16rpx;
  background: #f0f0f0;
  display: block;
}

.product-img-placeholder {
  width: 144rpx;
  height: 144rpx;
  border-radius: 16rpx;
  background: #f0f2ff;
  display: flex;
  align-items: center;
  justify-content: center;
}

.placeholder-icon {
  font-size: 60rpx;
}

.video-thumb-wrap {
  position: relative;
  width: 144rpx;
  height: 144rpx;
  flex-shrink: 0;
}

.play-btn {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  width: 44rpx;
  height: 44rpx;
  background: rgba(0, 0, 0, 0.5);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
}

.play-triangle {
  width: 0;
  height: 0;
  border-top: 9rpx solid transparent;
  border-bottom: 9rpx solid transparent;
  border-left: 16rpx solid #fff;
  margin-left: 3rpx;
}

.video-badge {
  position: absolute;
  bottom: 8rpx;
  left: 8rpx;
  background: rgba(0, 0, 0, 0.55);
  border-radius: 6rpx;
  padding: 2rpx 8rpx;
}

.video-badge-text {
  font-size: 18rpx;
  color: #fff;
}

/* #17 本地已搬家标记角标 */
.moved-badge {
  margin-left: auto;
  flex-shrink: 0;
}

.moved-badge-text {
  background: rgba(230, 67, 64, 0.92);
  border-radius: 0 16rpx 0 12rpx;
  padding: 4rpx 10rpx;
  font-size: 20rpx;
  color: #fff;
  line-height: 1;
}

.product-sync-time {
  font-size: 22rpx;
  color: #999;
  margin-left: 12rpx;
}
/* #17 已搬家提示条 */
.moved-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12rpx 24rpx;
  background: #fff7e6;
  border-bottom: 1rpx solid #ffe1a8;
}

.moved-banner-text {
  font-size: 24rpx;
  color: #8a5a00;
  flex: 1;
  overflow: hidden;
}

.moved-banner-clear {
  font-size: 24rpx;
  color: #e64340;
  padding-left: 16rpx;
  flex-shrink: 0;
}

.product-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 10rpx;
  overflow: hidden;
  min-width: 0;
}

.product-title {
  font-size: 26rpx;
  color: #1f2937;
  font-weight: 600;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: normal;
  word-break: break-all;
  max-height: 78rpx;
  line-height: 1.5;
}

.product-attr-box {
  width: 100%;
  margin-top: 8rpx;
  box-sizing: border-box;
}

.product-attr-header {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-height: 34rpx;
  margin-bottom: 8rpx;
}

.product-attr-content {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}

.product-attr-tags-wrap {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10rpx 12rpx;
}

.product-attr-spec-row {
  display: flex;
  align-items: flex-start;
  gap: 8rpx;
  flex-wrap: nowrap;
}

.product-attr-spec-values {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8rpx 10rpx;
}

.product-attr-label {
  flex-shrink: 0;
  font-size: 22rpx;
  font-weight: 600;
  color: #556070;
}

.product-attr-arrow {
  width: 0;
  height: 0;
  border-top: 8rpx solid transparent;
  border-bottom: 8rpx solid transparent;
  border-left: 10rpx solid #6b7280;
  transition: transform 0.2s ease;
}

.product-attr-arrow-expanded {
  transform: rotate(90deg);
}

.product-attr-tag {
  display: inline-flex;
  align-items: center;
  min-height: 34rpx;
  padding: 6rpx 14rpx;
  border-radius: 8rpx;
  background: #eef4ff;
  color: #3f6df2;
  font-size: 22rpx;
  line-height: 1.2;
  border: 1rpx solid #dbe7ff;
}

.product-attr-spec-label {
  flex-shrink: 0;
  font-size: 24rpx;
  font-weight: 700;
  color: #262b33;
  line-height: 1.5;
}

.product-attr-spec-tag {
  display: inline-flex;
  align-items: center;
  min-height: 34rpx;
  padding: 0 2rpx;
  color: #444;
  font-size: 24rpx;
  line-height: 1.5;
  font-weight: 500;
}

.product-attr-spec-separator {
  color: #c5c9d3;
  font-size: 24rpx;
  line-height: 1.5;
  font-weight: 500;
}

.product-price {
  font-size: 28rpx;
  color: #ff4757;
  font-weight: 700;
}

.product-price-empty {
  font-size: 24rpx;
  color: #9ca3af;
}

.product-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12rpx;
}

.product-time {
  font-size: 20rpx;
  color: #94a3b8;
}

.img-count {
  font-size: 20rpx;
  color: #94a3b8;
  padding: 4rpx 10rpx;
  background: #f3f4f6;
  border-radius: 999rpx;
}

.product-footer {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-start;
  gap: 16rpx;
  margin-top: 4rpx;
}

.product-inventory {
  font-size: 24rpx;
  color: #64748b;
}

.bottom-placeholder {
  height: calc(130rpx + env(safe-area-inset-bottom));
}

.bottom-placeholder-searching {
  height: calc(220rpx + env(safe-area-inset-bottom));
}

/* 底部操作栏 */
.bottom-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  background: #fff;
  border-top: 1rpx solid #eee;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20rpx 30rpx;
  padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
  box-shadow: 0 -4rpx 20rpx rgba(0, 0, 0, 0.08);
}

.filter-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: #f4f4f4;
  border: 2rpx solid #e0e0e0;
  border-radius: 16rpx;
  padding: 10rpx 16rpx;
  width: 180rpx;
  flex-shrink: 0;
  line-height: 1.4;
}

.filter-btn-active {
  background: #eef2ff;
  border-color: #4F7EFF;
}

.filter-btn-icon {
  font-size: 32rpx;
  color: #444;
  line-height: 1;
}

.filter-btn-active .filter-btn-icon {
  color: #4F7EFF;
}

.filter-btn-text {
  font-size: 20rpx;
  color: #555;
  width: 160rpx;
  text-align: center;
  margin-top: 4rpx;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.filter-btn-active .filter-btn-text {
  color: #4F7EFF;
  font-weight: 600;
}

.bottom-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}

.bottom-move-status {
  font-size: 22rpx;
  color: #4266bd;
  text-align: center;
  line-height: 1.4;
  margin-top: 6rpx;
  padding: 0 8rpx;
}

.bottom-count {
  font-size: 28rpx;
  color: #333;
  font-weight: 600;
  white-space: nowrap;
}

.start-btn {
  flex-shrink: 0;
  background: linear-gradient(135deg, #4F7EFF, #6C5CE7);
  color: #fff;
  border-radius: 48rpx;
  font-size: 30rpx;
  font-weight: 700;
  padding: 0 60rpx;
  height: 90rpx;
  line-height: 90rpx;
  border: none;
}

.start-btn[disabled] {
  background: #ccc;
  color: #fff;
}

.start-btn::after {
  border: none;
}

/* 加载更多 */
.load-more-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 24rpx 0;
}

.load-more-wrap-searching {
  padding-bottom: calc(44rpx + env(safe-area-inset-bottom));
}

.load-more-btn {
  background: #f0f2ff;
  color: #4F7EFF;
  border-radius: 40rpx;
  font-size: 26rpx;
  padding: 0 60rpx;
  height: 72rpx;
  border: none;
}

.load-more-btn::after {
  border: none;
}

.no-more-text {
  text-align: center;
  font-size: 24rpx;
  color: #bbb;
}

.load-more-loading {
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.load-more-loading-text {
  font-size: 24rpx;
  color: #999;
}

.load-more-hint-text {
  font-size: 24rpx;
  color: #bbb;
}

/* 配置下滑数量选项的样式 */
.uni-list {
  background-color: #f5f6fa;
  right: 0;
  width: 40%;
  position: absolute;
  top: 8%;
  z-index: 90;
  opacity: 0.8;
}

.uni-list-cell {
  background-color: #ffffff;
  margin-top: 2rpx;
  display: flex;
  /* 使用 flex 布局 */
  flex-direction: row;
  /* 水平排列 */
  align-items: center;
  /* 垂直居中 */
  gap: 20rpx;
  /* 设置间距 */
}

.fab {
  position: fixed;
  bottom: 250rpx;
  right: 40rpx;
  width: 120rpx;
  height: 120rpx;
  background-color: #007AFF;
  border-radius: 50%;
  display: flex;
  justify-content: center;
  align-items: center;
  box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.3);
  z-index: 9999;


}

.fab:active {
  opacity: 0.8;
  transform: scale(0.95);
}

.fab-icon {
  color: #fff;
  font-size: 60rpx;
  font-weight: bold;
  line-height: 1;
}

/* 样式 index.wxss */
.opr_buttons {
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: center;
  padding: 15rpx 10rpx;
  gap: 12rpx;
  /* 按钮之间的间距 */
}

.opr_button {
  /* 按钮基础样式：浅灰圆角 */
  background: linear-gradient(135deg, #4F7EFF, #6C5CE7);
  border-radius: 24rpx;
  padding: 9rpx 20rpx;
  margin-left: 24rpx;
  /* 内部元素横向排列（虽只有一个文字，但保证扩展性） */
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: center;

  /* 过渡动画，让点击态更柔和 */
  transition: background-color 0.2s ease;
}

.opr_button_text {
  color: #000000;
  /* 淡蓝色文字 */
  font-size: 26rpx;
  font-weight: 300;
  line-height: 1.2;
  /* 保证文字不被选中 */
  user-select: none;
}
.checkbox .check-mark {
  display: none;
}
.checkbox.checked .check-mark {
  display: block;
}
/* 点击态：简洁但明显的底色变化（中灰色） */
.opr_button_hover {
  background-color: #d0d7de !important;
}
.last-move-time-bar {
  display: flex;
  align-items: center;
  flex-wrap: nowrap;
  margin: 8rpx 20rpx 0;
  padding: 10rpx 16rpx;
  background-color: #f0f9eb;
  border-radius: 8rpx;
  border: 1rpx solid #e0e0e0;
}
.last-move-time-icon {
  font-size: 26rpx;
  margin-right: 6rpx;
  flex-shrink: 0;
}
.last-move-time-label {
  font-size: 24rpx;
  color: #999;
  flex-shrink: 0;
}
.last-move-time-value {
  font-size: 24rpx;
  color: #333;
  font-weight: 500;
  flex-shrink: 0;
  margin-left: 4rpx;
}
.last-move-time-badge {
  flex-shrink: 0;
  font-size: 20rpx;
  color: #67c23a;
  background-color: #f0f9eb;
  border: 1rpx solid #67c23a;
  padding: 2rpx 12rpx;
  border-radius: 16rpx;
  margin-left: auto;
}
.last-move-time-text {
  font-size: 22rpx;
  color: #67c23a;
}
</style>

<style lang="scss">
/* #ifdef H5 */
/* ===== #17/#18 滚动容器高度修复（H5 端专用） =====
   scroll-view 组件内部 wrap/main 的 height:100% 在 flex 拉伸父级
   （.product-list-shell 为 flex item）下解析失败（CSS 规范：flex item
   的 used height 被拉伸但 computed height:auto，子元素百分比高度
   解析失败），导致 main 被内容撑开到数千像素、滚动条溢出视口、
   界面卡住、吸顶元素错位。
   用 flex 贯穿：wrap/main 通过 flex:1 相互填满，main 成为真正
   的滚动容器。main 的内联 height:100% 用 !important 覆盖。
   微信小程序端 scroll-view 为原生组件，不受影响。 */
body.subpages-shop-moveProducts-move-products .product-list .uni-scroll-view {
  height: auto !important;
  flex: 1 1 0%;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

body.subpages-shop-moveProducts-move-products .product-list .uni-scroll-view-content {
  height: auto;
}

/* #endif */
</style>
