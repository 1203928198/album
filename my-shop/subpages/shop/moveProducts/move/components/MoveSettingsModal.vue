<template>
  <view v-if="visible" class="modal-mask" @tap="$emit('close')">
    <view class="settings-modal" :class="{ 'settings-modal-compact': isMove || settingType === '2', 'settings-modal-auto-fit': !isMove && settingType === '1' }" @tap.stop>
      <view class="drag-handle"></view>

      <view class="settings-header">
        <view class="settings-header-left" @tap="$emit('save-config')">
          <image style="width: 48rpx; height: 48rpx;" src="/subpages/shop/moveProducts/static/saveimag.png"></image>
          <text style="font-size: 24rpx;">保存配置</text>
        </view>
        <text class="settings-title">{{ settingsTitle }}</text>
        <view class="settings-close-wrap" @tap="$emit('close')">
          <text class="settings-close-icon">×</text>
        </view>
      </view>

      <view class="settings-tabs">
        <view :class="['stab', settingsTab === 'category' ? 'stab-active' : '']"
              @tap="$emit('update-settings-tab', 'category')">分类设置</view>
        <view :class="['stab', settingsTab === 'price' ? 'stab-active' : '']"
              @tap="$emit('update-settings-tab', 'price')">价格设置</view>
        <view :class="['stab', settingsTab === 'copy' ? 'stab-active' : '']"
              @tap="$emit('update-settings-tab', 'copy')">文案设置</view>
        <view :class="['stab', settingsTab === 'inventory' ? 'stab-active' : '']"
              @tap="$emit('update-settings-tab', 'inventory')">库存设置</view>
        <view :class="['stab', settingsTab === 'shield' ? 'stab-active' : '']"
              @tap="$emit('update-settings-tab', 'shield')">屏蔽设置</view>
      </view>

      <scroll-view :key="isCompact ? settingsTab : 'auto-settings'" class="settings-scroll" scroll-y
                   :scroll-top="settingsScrollTop" @scroll="onSettingsScroll">
      <!-- 隐藏页保留普通占位参与等高布局，原生输入框仅在当前页创建，避免微信占位文字穿透。 -->
      <view :class="{ 'settings-tab-stack': isCompact }">
      <view v-show="isCompact || settingsTab === 'category'" class="tab-content settings-tab-panel"
            :class="{ 'settings-tab-inactive': isCompact && settingsTab !== 'category' }" :aria-hidden="settingsTab !== 'category'">
        <view class="cat-mode-list">
          <view :class="['cat-mode-row', categoryMode === 'productOnly' ? 'cat-mode-row-active' : '']"
                @tap="$emit('change-category-mode', 'productOnly')">
            <view class="cat-mode-radio">
              <view v-if="categoryMode === 'productOnly'" class="cat-mode-radio-dot"></view>
            </view>
            <view class="cat-mode-info">
              <text class="cat-mode-name">只复制商品</text>
              <text class="cat-mode-desc">不复制任何分类信息</text>
            </view>
          </view>
          <view :class="['cat-mode-row', categoryMode === 'custom' ? 'cat-mode-row-active' : '']"
                @tap="$emit('change-category-mode', 'custom')">
            <view class="cat-mode-radio">
              <view v-if="categoryMode === 'custom'" class="cat-mode-radio-dot"></view>
            </view>
            <view class="cat-mode-info">
              <text class="cat-mode-name">自定义分类</text>
              <text class="cat-mode-desc">在我的分类中选择一个分类</text>
            </view>
          </view>
          <view :class="['cat-mode-row', categoryMode === 'copyFriend' ? 'cat-mode-row-active' : '']"
                @tap="$emit('change-category-mode', 'copyFriend')">
            <view class="cat-mode-radio">
              <view v-if="categoryMode === 'copyFriend'" class="cat-mode-radio-dot"></view>
            </view>
            <view class="cat-mode-info">
              <text class="cat-mode-name">复制好友分类</text>
              <text class="cat-mode-desc">复制好友二级分类（标签）</text>
            </view>
          </view>
          <view :class="['cat-mode-row', categoryMode === 'copyFriendLevel' ? 'cat-mode-row-active' : '']"
                @tap="$emit('change-category-mode', 'copyFriendLevel')">
            <view class="cat-mode-radio">
              <view v-if="categoryMode === 'copyFriendLevel'" class="cat-mode-radio-dot"></view>
            </view>
            <view class="cat-mode-info">
              <text class="cat-mode-name">复制好友一二级分类</text>
              <text class="cat-mode-desc">复制好友标签和标签分组</text>
            </view>
          </view>
        </view>

        <view v-if="categoryMode === 'custom'" class="custom-cat-trigger-wrap">
          <view v-if="customCategoriesLoading" class="tags-loading">
            <text class="tags-loading-text">正在加载分类...</text>
          </view>
          <view v-else class="custom-cat-trigger" @tap="$emit('open-category-picker')">
            <view class="custom-cat-trigger-left">
              <text :class="['custom-cat-trigger-name', selectedCustomCategories.length === 0 ? 'custom-cat-trigger-placeholder' : '']">
                {{ selectedCustomCategories.length > 0 ? '已选 ' + selectedCustomCategories.length + ' 个分类' : '请选择分类' }}
              </text>
            </view>
            <text class="custom-cat-trigger-arrow">›</text>
          </view>
          <text v-if="selectedCustomCategories.length === 0" class="cat-required-tip">* 请选择一个分类</text>
        </view>
      </view>

      <view v-show="isCompact || settingsTab === 'price'" class="tab-content settings-tab-panel"
            :class="{ 'settings-tab-inactive': isCompact && settingsTab !== 'price' }" :aria-hidden="settingsTab !== 'price'">
        <view class="price-modes">
          <view v-for="mode in priceModes" :key="mode.value"
                :class="['price-mode-btn', priceConfig.mode === mode.value ? 'price-mode-active' : '']"
                @tap.stop="$emit('set-price-mode', mode.value)">
            <text>{{ mode.label }}</text>
          </view>
        </view>

        <view v-if="priceConfig.mode === 'change'" class="change-options">
          <text class="change-type-label">改价类型</text>
          <view class="change-types">
            <view v-for="ct in changeTypes" :key="ct.value"
                  :class="['change-type-btn', priceConfig.changeType === ct.value ? 'change-type-active' : '']"
                  @tap.stop="$emit('set-price-change-type', ct.value)">
              <text>{{ ct.label }}</text>
            </view>
          </view>

          <view v-if="priceConfig.changeType === 'amount'" class="change-input-row">
            <view class="direction-btns">
              <view :class="['dir-btn', priceConfig.direction === 'add' ? 'dir-active' : '']"
                    @tap.stop="$emit('set-price-direction', 'add')">加价</view>
              <view :class="['dir-btn', priceConfig.direction === 'subtract' ? 'dir-active' : '']"
                    @tap.stop="$emit('set-price-direction', 'subtract')">减价</view>
            </view>
            <input v-if="settingsTab === 'price'" class="price-input" :value="priceValueStr" type="digit" placeholder="请输入" @input="$emit('update-price-value-str', $event.detail.value)" />
            <view v-else class="price-input" aria-hidden="true"></view>
            <text class="price-unit">元</text>
          </view>

          <view v-if="priceConfig.changeType === 'ratio'" class="change-input-row">
            <view class="direction-btns">
              <view :class="['dir-btn', priceConfig.direction === 'add' ? 'dir-active' : '']"
                    @tap.stop="$emit('set-price-direction', 'add')">加价</view>
              <view :class="['dir-btn', priceConfig.direction === 'subtract' ? 'dir-active' : '']"
                    @tap.stop="$emit('set-price-direction', 'subtract')">减价</view>
            </view>
            <input v-if="settingsTab === 'price'" class="price-input" :value="priceValueStr" type="digit" placeholder="请输入" @input="$emit('update-price-value-str', $event.detail.value)" />
            <view v-else class="price-input" aria-hidden="true"></view>
            <text class="price-unit">%</text>
          </view>

          <view v-if="priceConfig.changeType === 'unified'" class="change-input-row">
            <text class="input-prefix">¥</text>
            <input v-if="settingsTab === 'price'" class="price-input" :value="priceValueStr" type="digit" placeholder="请填写统一价（选填）" @input="$emit('update-price-value-str', $event.detail.value)" />
            <view v-else class="price-input" aria-hidden="true"></view>
          </view>

          <view v-if="priceConfig.changeType === 'multiple'" class="multi-price-wrap">
            <view class="checkbox-item" @tap.stop="$emit('toggle-remove-decimal')">
              <view class="checkbox-wrapper">
                <view v-if="removeDecimal" class="checkbox-checked">✓</view>
                <view v-else class="checkbox-unchecked"></view>
              </view>
              <text>去掉小数点后两位</text>
            </view>
            <view class="multi-unit-row">
              <view :class="['unit-btn', multiPriceUnit === 'amount' ? 'unit-active' : '']"
                    @tap.stop="$emit('update-multi-price-unit', 'amount')">金额</view>
              <view :class="['unit-btn', multiPriceUnit === 'ratio' ? 'unit-active' : '']"
                    @tap.stop="$emit('update-multi-price-unit', 'ratio')">比例</view>
            </view>
            <view v-for="(item, mpIdx) in multiPrices" :key="item.key" class="mp-row">
              <text class="mp-label">{{ item.label }} = 原售价</text>
              <view class="mp-dir-wrap">
                <view :class="['mp-dir', item.direction === 'add' ? 'mp-dir-active' : '']"
                      @tap.stop="$emit('set-mp-dir', mpIdx, 'add')">加价</view>
                <view :class="['mp-dir', item.direction === 'subtract' ? 'mp-dir-active' : '']"
                      @tap.stop="$emit('set-mp-dir', mpIdx, 'subtract')">减价</view>
              </view>
              <input v-if="settingsTab === 'price'" class="mp-input" :value="item.valueStr || ''" type="digit" placeholder="请输入"
                     @input="$emit('update-multi-price-value', mpIdx, $event.detail.value)" />
              <view v-else class="mp-input" aria-hidden="true"></view>
              <text class="mp-unit">{{ multiPriceUnit === 'amount' ? '元' : '%' }}</text>
            </view>
          </view>
        </view>
        <view v-if="priceConfig.mode === 'remove'" class="change-options">
          <view class="checkbox-item" @tap.stop="$emit('toggle-remove-text-price')">
            <view class="checkbox-wrapper">
              <view v-if="removeTextPrice" class="checkbox-checked">✓</view>
              <view v-else class="checkbox-unchecked"></view>
            </view>
            <text>去掉好友文案原价</text>
          </view>
          <view class="checkbox-item" @tap.stop="$emit('toggle-remove-price')">
            <view class="checkbox-wrapper">
              <view v-if="removePrice" class="checkbox-checked">✓</view>
              <view v-else class="checkbox-unchecked"></view>
            </view>
            <text>去掉好友已填价格</text>
          </view>
        </view>

      </view>

      <!-- 屏蔽设置 -->
      <view v-show="isCompact || settingsTab === 'shield'" class="tab-content shield-content settings-tab-panel"
            :class="{ 'settings-tab-inactive': isCompact && settingsTab !== 'shield' }" :aria-hidden="settingsTab !== 'shield'">
        <view class="desc-price-section">
          <text class="section-title">描述价格</text>
          <label class="switch-item">
            <view class="switch-item-info">
              <text class="switch-item-name">描述价格屏蔽</text>
              <text class="switch-item-desc">搬家时屏蔽商品描述中的价格文字</text>
            </view>
            <switch :checked="descPriceShield" color="#007aff" @change="onSwitchChange('toggle-desc-price-shield', $event)" />
          </label>
          <label class="switch-item">
            <view class="switch-item-info">
              <text class="switch-item-name">描述价格提取</text>
              <text class="switch-item-desc">搬家时提取描述中的价格信息</text>
            </view>
            <switch :checked="descPriceExtract" color="#007aff" @change="onSwitchChange('toggle-desc-price-extract', $event)" />
          </label>
        </view>

        <view class="desc-price-section">
          <text class="section-title">联系方式</text>
          <label class="switch-item">
            <view class="switch-item-info">
              <text class="switch-item-name">屏蔽联系方式</text>
              <text class="switch-item-desc">搬家时隐藏商品描述中的微信号/电话/QQ</text>
            </view>
            <switch :checked="hideContact" color="#007aff" @change="onSwitchChange('toggle-hide-contact', $event)" />
          </label>
          <label class="switch-item">
            <view class="switch-item-info">
              <text class="switch-item-name">屏蔽联系图片</text>
              <text class="switch-item-desc">搬家时过滤带联系方式的图片（如二维码/水印图）</text>
            </view>
            <switch :checked="hideContactImage" color="#007aff" @change="onSwitchChange('toggle-hide-contact-image', $event)" />
          </label>
        </view>
      </view>

      <!-- #21 库存设置（库存抓取 + 自定义库存数量，放到系统设置） -->
      <view v-show="isCompact || settingsTab === 'inventory'" class="tab-content settings-tab-panel"
            :class="{ 'settings-tab-inactive': isCompact && settingsTab !== 'inventory' }" :aria-hidden="settingsTab !== 'inventory'">
        <view class="inventory-section">
          <label class="switch-item">
            <view class="switch-item-info">
              <text class="switch-item-name">库存抓取</text>
              <text class="switch-item-desc">搬家时抓取源商品库存数量</text>
            </view>
            <switch :checked="isInventoryFetchEnabled" color="#007aff" @change="onSwitchChange('toggle-inventory-fetch', $event)" />
          </label>
          <view class="inventory-custom-row">
            <view class="switch-item-info">
              <text class="switch-item-name">自定义库存数量</text>
              <text class="switch-item-desc">搬家时所有商品统一设置为该库存（不填则保持原库存）</text>
            </view>
            <input v-if="settingsTab === 'inventory'" class="inventory-input" :value="customInventory" type="digit" placeholder="不填" @input="$emit('update-custom-inventory', $event)" />
            <view v-else class="inventory-input" aria-hidden="true"></view>
            <text class="inventory-unit">件</text>
          </view>
          <view class="inventory-custom-row">
            <view class="switch-item-info">
              <text class="switch-item-name">零库存设置</text>
              <text class="switch-item-desc">源商品库存为0时，搬家后库存设置</text>
            </view>
            <input v-if="settingsTab === 'inventory'" class="inventory-input" :value="zeroInventory" type="digit" placeholder="不填" @input="$emit('update-zero-inventory', $event)" />
            <view v-else class="inventory-input" aria-hidden="true"></view>
            <text class="inventory-unit">件</text>
          </view>
        </view>
      </view>

      <view v-show="isCompact || settingsTab === 'copy'" class="tab-content settings-tab-panel"
            :class="{ 'settings-tab-inactive': isCompact && settingsTab !== 'copy' }" :aria-hidden="settingsTab !== 'copy'">
        <view class="copy-modes">
          <view v-for="cm in copyModes" :key="cm.value"
                :class="['copy-mode-btn', copyConfig.mode === cm.value ? 'copy-mode-active' : '']"
                @tap.stop="setCopyMode(cm.value)"><text>{{ cm.label }}</text></view>
        </view>

        <view v-if="copyConfig.mode === 'keyword'" class="copy-section">
          <view class="kw-header">
            <text class="kw-col kw-col-from">原文</text>
            <text class="kw-arrow">替换为</text>
            <text class="kw-col kw-col-to">关键词</text>
          </view>
          <view v-for="(rule, idx) in copyConfig.keywordRules" :key="idx" class="kw-row">
            <input v-if="settingsTab === 'copy'" class="kw-input" :value="rule.from || ''" placeholder="原文"
                   @input="updateKeywordRule(idx, 'from', $event)" />
            <view v-else class="kw-input" aria-hidden="true"></view>
            <text class="kw-arrow">→</text>
            <input v-if="settingsTab === 'copy'" class="kw-input" :value="rule.to || ''" placeholder="关键词"
                   @input="updateKeywordRule(idx, 'to', $event)" />
            <view v-else class="kw-input" aria-hidden="true"></view>
            <text v-if="copyConfig.keywordRules.length > 1" class="kw-del"
                  @tap.stop="removeKeywordRule(idx)">✕</text>
          </view>
          <view class="add-rule" @tap.stop="addKeywordRule">
            <text class="add-rule-text">添加规则</text>
            <text class="add-rule-icon">⊕</text>
          </view>
        </view>

        <view v-if="copyConfig.mode === 'fullReplace'" class="copy-section">
          <text class="copy-tip">将所有选中商品标题替换为以下文案</text>
          <textarea v-if="settingsTab === 'copy'" class="copy-textarea" :value="copyConfig.fullText || ''" placeholder="输入替换文案"
                    :maxlength="200" @input="updateCopyField('fullText', $event)"></textarea>
          <view v-else class="copy-textarea" style="height: 150px;" aria-hidden="true"></view>
        </view>

        <view v-if="copyConfig.mode === 'append'" class="copy-section">
          <text class="copy-tip">在商品标题的前面或后面追加文案</text>
          <view class="append-pos-row">
            <view :class="['ap-btn', copyConfig.appendPosition === 'prefix' ? 'ap-active' : '']"
                  @tap.stop="updateCopyField('appendPosition', 'prefix')">前缀</view>
            <view :class="['ap-btn', copyConfig.appendPosition === 'suffix' ? 'ap-active' : '']"
                  @tap.stop="updateCopyField('appendPosition', 'suffix')">后缀</view>
          </view>
          <input v-if="settingsTab === 'copy'" class="copy-input-full" :value="copyConfig.appendText || ''" placeholder="输入追加文案"
                 @input="updateCopyField('appendText', $event)" />
          <view v-else class="copy-input-full" aria-hidden="true"></view>
          <text v-if="copyConfig.appendText" class="copy-preview-label">预览：</text>
          <text v-if="copyConfig.appendText" class="copy-preview">
            {{ copyConfig.appendPosition === 'prefix' ? copyConfig.appendText + '商品标题示例' : '商品标题示例' + copyConfig.appendText }}
          </text>
        </view>
      </view>

      </view>
      <view v-if="!isMove && settingType === '1'" class="auto-sync-scroll-content">
        <view class="auto-sync-panel">
          <text class="auto-sync-tip">按下面配置同步更新</text>
          <view class="auto-sync-grid">
            <view v-for="item in autoUpdateConfigList" :key="item.name" class="auto-sync-item"
                  @tap="$emit('toggle-auto-update-field', item.name)">
              <view :class="['auto-sync-check', isAutoUpdateEnabled(item.name) ? 'auto-sync-check-active' : '']">
                <text v-if="isAutoUpdateEnabled(item.name)" class="auto-sync-check-mark">✓</text>
              </view>
              <text class="auto-sync-label">{{ item.label }}</text>
            </view>
          </view>
        </view>
      </view>

      </scroll-view>

      <view v-if="isMove && settingType === '0'" class="confirm-btn-wrap">
        <button class="confirm-move-btn" @tap="$emit('confirm-move')">
          确认搬家 {{ selectedCount }} 件商品
        </button>
        <view v-if="singleLastMoveTimeText" class="last-move-time-row">
          <text class="last-move-time-text">🕐 上次单次搬家 {{ singleLastMoveTimeText }} 已完成</text>
        </view>
      </view>
      <view v-if="!isMove && settingType === '1'" class="confirm-btn-wrap">
        <view class="confirm-move-btn">
          <text style="margin-right: 30rpx;">自动转图</text><switch :checked="isAutoMove" :disabled="autoMoveStopping" @change="$emit('change-auto-move', $event)" />
        </view>
      </view>
      <view v-if="!isMove && settingType === '2'" class="confirm-btn-wrap">
        <button v-if="displayHasOneKeyTask && oneKeyCancelVisible" class="confirm-move-btn" :disabled="oneKeyCancelDisabled" @tap="$emit('stop-one-key')">
          {{ oneKeyCancelText }}
        </button>
        <view v-if="displayHasOneKeyTask && oneKeyStatusText !== '取消中'" class="queue-info">
          <text class="queue-info-text">{{ oneKeyStatusText }}</text>
          <text v-for="(item, idx) in oneKeyStatusDetails" :key="`one-key-status-${idx}`" class="queue-info-text">
            {{ item }}
          </text>
        </view>
        <button v-if="!displayHasOneKeyTask || (displayHasOneKeyTask && !oneKeyCancelVisible)" class="confirm-move-btn" style="margin-top: 10rpx;" :disabled="oneKeySubmitDisabled" @tap="$emit('submit-one-key')">
          {{ oneKeyActionText }}
        </button>
        <view v-if="lastMoveTimeText && (!displayHasOneKeyTask || (displayHasOneKeyTask && !oneKeyCancelVisible))" class="last-move-time-row">
          <text class="last-move-time-text">🕐 上次一键搬家 {{ lastMoveTimeText }} 已完成</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script>
export default {
  name: 'MoveSettingsModal',
  data() {
    return {
      settingsScrollTop: 0,
      displayHasOneKeyTask: false,
      hideOneKeyTaskTimer: null
    }
  },
  props: {
    visible: Boolean,
    settingsTitle: {
      type: String,
      default: ''
    },
    settingsTab: {
      type: String,
      default: 'category'
    },
    categoryMode: {
      type: String,
      default: 'productOnly'
    },
    customCategoriesLoading: Boolean,
    selectedCustomCategories: {
      type: Array,
      default: () => []
    },
    priceModes: {
      type: Array,
      default: () => []
    },
    changeTypes: {
      type: Array,
      default: () => []
    },
    priceConfig: {
      type: Object,
      default: () => ({})
    },
    priceValueStr: {
      type: String,
      default: ''
    },
    multiPriceUnit: {
      type: String,
      default: 'amount'
    },
    multiPrices: {
      type: Array,
      default: () => []
    },
    removeDecimal: Boolean,
    removeTextPrice: Boolean,
    removePrice: Boolean,
    descPriceShield: Boolean,
    descPriceExtract: Boolean,
    hideContact: Boolean,
    hideContactImage: Boolean,
    customInventory: {
      type: String,
      default: ''
    },
    zeroInventory: {
      type: String,
      default: ''
    },
    copyModes: {
      type: Array,
      default: () => []
    },
    copyConfig: {
      type: Object,
      default: () => ({})
    },
    isMove: Boolean,
    settingType: {
      type: String,
      default: '0'
    },
    selectedCount: {
      type: Number,
      default: 0
    },
    isAutoMove: Boolean,
    autoMoveStopping: Boolean,
    autoUpdateConfigList: {
      type: Array,
      default: () => []
    },
    autoUpdateConfig: {
      type: Object,
      default: () => ({})
    },
    hasOneKeyTask: Boolean,
    oneKeyCancelDisabled: Boolean,
    oneKeyCancelText: {
      type: String,
      default: ''
    },
    oneKeyCancelVisible: {
      type: Boolean,
      default: false
    },
    oneKeyStatusText: {
      type: String,
      default: ''
    },
    oneKeyStatusDetails: {
      type: Array,
      default: () => []
    },
    oneKeySubmitDisabled: Boolean,
    oneKeyActionText: {
      type: String,
      default: ''
    },
    singleLastMoveTimeText: {
      type: String,
      default: ''
    },
    lastMoveTimeText: {
      type: String,
      default: ''
    }
  },
  computed: {
    isCompact() {
      return this.isMove || this.settingType === '2'
    },
    isInventoryFetchEnabled() {
      return this.isAutoUpdateEnabled('inventory')
    }
  },
  watch: {
    settingsTab() {
      if (!this.isCompact) return
      // 先同步实际位置，再回到顶部，确保原生scroll-view也能响应重复的0目标。
      this.settingsScrollTop = this._settingsScrollTop || 0
      this.$nextTick(() => {
        this.settingsScrollTop = 0
        this._settingsScrollTop = 0
      })
    },
    hasOneKeyTask: {
      immediate: true,
      handler(value) {
        if (value) {
          this.clearOneKeyTaskHideTimer()
          this.displayHasOneKeyTask = true
          return
        }
        if (!this.displayHasOneKeyTask) {
          return
        }
        this.clearOneKeyTaskHideTimer()
        this.hideOneKeyTaskTimer = setTimeout(() => {
          this.displayHasOneKeyTask = false
          this.hideOneKeyTaskTimer = null
        }, 300)
      }
    },
    autoUpdateConfig: {
      immediate: true,
      deep: true,
      handler(value) {
        this.logAutoUpdateConfigState('prop-change', value)
      }
    }
  },
  beforeDestroy() {
    this.clearOneKeyTaskHideTimer()
  },
  methods: {
    onSettingsScroll(event) {
      this._settingsScrollTop = Number(event.detail.scrollTop) || 0
    },
    onSwitchChange(eventName, event) {
      // 在事件发生时取值，避免小程序把模板对象里的 $event 当作渲染数据求值。
      this.$emit(eventName, { checked: event.detail.value })
    },
    logAutoUpdateConfigState(stage, value = this.autoUpdateConfig) {
      const rawValue = value && typeof value === 'object' ? value : {}
      const summary = (this.autoUpdateConfigList || []).map(item => ({
        name: item.name,
        raw: rawValue[item.name],
        checked: this.isAutoUpdateEnabled(item.name)
      }))
      try {
        console.log(`[MoveSettingsModal] ${stage}`, JSON.parse(JSON.stringify({
          rawValue,
          summary
        })))
      } catch (error) {
        console.log(`[MoveSettingsModal] ${stage}`, {
          rawValue,
          summary
        })
      }
    },
    isAutoUpdateEnabled(fieldName) {
      const value = this.autoUpdateConfig && this.autoUpdateConfig[fieldName]
      return value === true || value === 'true' || value === 1 || value === '1'
    },
    getInputValue(eventOrValue) {
      if (eventOrValue && typeof eventOrValue === 'object' && eventOrValue.detail) {
        const value = eventOrValue.detail.value
        return value === undefined || value === null ? '' : String(value)
      }
      if (eventOrValue === undefined || eventOrValue === null) return ''
      return String(eventOrValue)
    },
    normalizeCopyConfig(config = this.copyConfig) {
      const source = config && typeof config === 'object' ? config : {}
      const rules = Array.isArray(source.keywordRules) && source.keywordRules.length > 0
        ? source.keywordRules
        : [{ from: '', to: '' }]
      return {
        mode: source.mode || 'keyword',
        keywordRules: rules.map(rule => ({
          from: this.getInputValue(rule && rule.from),
          to: this.getInputValue(rule && rule.to)
        })),
        fullText: this.getInputValue(source.fullText),
        appendPosition: source.appendPosition || 'suffix',
        appendText: this.getInputValue(source.appendText)
      }
    },
    emitCopyConfig(nextConfig) {
      this.$emit('update-copy-config', this.normalizeCopyConfig(nextConfig))
    },
    setCopyMode(mode) {
      this.emitCopyConfig({
        ...this.normalizeCopyConfig(),
        mode: mode || 'keyword'
      })
    },
    updateKeywordRule(index, field, event) {
      const current = this.normalizeCopyConfig()
      const rules = current.keywordRules.slice()
      const target = rules[index] || { from: '', to: '' }
      rules.splice(index, 1, {
        ...target,
        [field]: this.getInputValue(event)
      })
      this.emitCopyConfig({
        ...current,
        mode: 'keyword',
        keywordRules: rules
      })
    },
    addKeywordRule() {
      const current = this.normalizeCopyConfig()
      this.emitCopyConfig({
        ...current,
        mode: 'keyword',
        keywordRules: [...current.keywordRules, { from: '', to: '' }]
      })
    },
    removeKeywordRule(index) {
      const current = this.normalizeCopyConfig()
      if (current.keywordRules.length <= 1) return
      const rules = current.keywordRules.slice()
      rules.splice(index, 1)
      this.emitCopyConfig({
        ...current,
        mode: 'keyword',
        keywordRules: rules
      })
    },
    updateCopyField(field, eventOrValue) {
      this.emitCopyConfig({
        ...this.normalizeCopyConfig(),
        [field]: this.getInputValue(eventOrValue)
      })
    },
    clearOneKeyTaskHideTimer() {
      if (!this.hideOneKeyTaskTimer) return
      clearTimeout(this.hideOneKeyTaskTimer)
      this.hideOneKeyTaskTimer = null
    }
  }
}
</script>

<style scoped>
.modal-mask {
  position: fixed;
  inset: 0;
  top: var(--window-top, 0px);
  background: rgba(0, 0, 0, 0.6);
  display: flex;
  align-items: flex-end;
  z-index: 100;
}

.settings-modal {
  width: 100%;
  background: #f8f9fc;
  border-radius: 40rpx 40rpx 0 0;
  height: 96vh;
  max-height: 96%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.settings-modal-compact {
  height: auto;
  max-height: 72vh;
}

.settings-modal-auto-fit {
  height: auto;
}

.settings-modal-auto-fit .confirm-btn-wrap {
  padding-top: 12rpx;
}

.settings-tab-stack {
  display: grid;
}

.settings-tab-stack > .settings-tab-panel {
  grid-area: 1 / 1;
  min-width: 0;
}

.settings-tab-inactive {
  visibility: hidden;
  pointer-events: none;
}

.settings-modal-auto-fit .settings-scroll,
.settings-modal-compact .settings-scroll {
  flex: 0 1 auto;
  height: auto;
  overflow-y: auto;
}

.settings-modal-compact .settings-tabs {
  margin-bottom: 4rpx;
}

.settings-modal-compact .shield-content .desc-price-section {
  margin-top: 4rpx;
  padding-top: 0;
}

.settings-modal-compact .shield-content .desc-price-section:first-child {
  margin-top: 0;
}

.settings-modal-compact .shield-content .section-title {
  padding-top: 8rpx;
}

.drag-handle {
  width: 72rpx;
  height: 8rpx;
  background: #dde0e8;
  border-radius: 4rpx;
  margin: 12rpx auto 0;
  flex-shrink: 0;
}

.settings-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12rpx 32rpx 10rpx;
  flex-shrink: 0;
}

.settings-header-left {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.settings-title {
  font-size: 34rpx;
  font-weight: 700;
  color: #1a1a2e;
  text-align: center;
  flex: 1;
}

.settings-close-wrap {
  width: 56rpx;
  height: 56rpx;
  background: #eef0f5;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
}

.settings-close-icon {
  font-size: 36rpx;
  color: #888;
  line-height: 1;
}

.settings-tabs {
  display: flex;
  background: #eef0f5;
  border-radius: 20rpx;
  padding: 6rpx;
  margin: 0 32rpx 12rpx;
  flex-shrink: 0;
}

.stab {
  flex: 1;
  text-align: center;
  padding: 14rpx 0;
  font-size: 26rpx;
  color: #888;
  border-radius: 14rpx;
}

.stab-active {
  background: #fff;
  color: #1a1a2e;
  font-weight: 700;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.08);
}

.settings-scroll {
  flex: 1;
  height: 0;
  min-height: 0;
}

.tab-content {
  padding: 0 32rpx;
}

.tags-loading {
  padding: 20rpx 0;
}

.tags-loading-text {
  font-size: 26rpx;
  color: #aaa;
}

.cat-mode-list {
  display: flex;
  flex-direction: column;
  gap: 8rpx;
  margin-bottom: 16rpx;
}

.cat-mode-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
  background: #fff;
  border-radius: 16rpx;
  padding: 14rpx 20rpx;
  border: 2rpx solid transparent;
}

.cat-mode-row-active {
  border-color: #4F7EFF;
  background: #f0f4ff;
}

.cat-mode-radio {
  width: 32rpx;
  height: 32rpx;
  border-radius: 50%;
  border: 3rpx solid #ccc;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.cat-mode-row-active .cat-mode-radio {
  border-color: #4F7EFF;
}

.cat-mode-radio-dot {
  width: 16rpx;
  height: 16rpx;
  background: #4F7EFF;
  border-radius: 50%;
}

.cat-mode-info {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}

.cat-mode-name {
  font-size: 24rpx;
  font-weight: 600;
  color: #1a1a2e;
}

.cat-mode-desc {
  font-size: 20rpx;
  color: #999;
}

.custom-cat-trigger-wrap {
  margin-top: 4rpx;
}

.custom-cat-trigger {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-radius: 16rpx;
  padding: 24rpx 20rpx;
  border: 2rpx solid #e8e8e8;
}

.custom-cat-trigger-left {
  display: flex;
  align-items: center;
  flex: 1;
  overflow: hidden;
}

.custom-cat-trigger-name {
  font-size: 28rpx;
  color: #222;
  flex: 1;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.custom-cat-trigger-placeholder {
  color: #bbb;
}

.custom-cat-trigger-arrow {
  font-size: 40rpx;
  color: #bbb;
  margin-left: 16rpx;
  flex-shrink: 0;
}

.cat-required-tip {
  font-size: 24rpx;
  color: #ff4444;
  margin-top: 12rpx;
}

.price-modes {
  display: flex;
  gap: 0;
  background: #f5f6fa;
  border-radius: 16rpx;
  padding: 6rpx;
  margin-bottom: 20rpx;
}

.price-mode-btn {
  flex: 1;
  text-align: center;
  padding: 16rpx 0;
  border-radius: 12rpx;
  font-size: 26rpx;
  color: #888;
}

.price-mode-active {
  background: #fff;
  color: #333;
  font-weight: 700;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.08);
}

.change-options {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}

.change-type-label {
  font-size: 24rpx;
  color: #999;
}

.change-types {
  display: flex;
  gap: 0;
  background: #f5f6fa;
  border-radius: 16rpx;
  padding: 6rpx;
}

.change-type-btn {
  flex: 1;
  text-align: center;
  padding: 14rpx 0;
  border-radius: 12rpx;
  font-size: 26rpx;
  color: #888;
}

.change-type-active {
  background: #fff;
  color: #333;
  font-weight: 700;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.08);
}

.change-input-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-top: 4rpx;
}

.direction-btns {
  display: flex;
  gap: 0;
  background: #f5f6fa;
  border-radius: 12rpx;
  padding: 4rpx;
}

.dir-btn {
  padding: 12rpx 22rpx;
  border-radius: 10rpx;
  font-size: 26rpx;
  color: #888;
}

.dir-active {
  background: #fff;
  color: #333;
  font-weight: 700;
  box-shadow: 0 2rpx 6rpx rgba(0, 0, 0, 0.08);
}

.price-input {
  flex: 1;
  height: 72rpx;
  background: #f5f6fa;
  border: none;
  border-radius: 12rpx;
  padding: 0 16rpx;
  font-size: 28rpx;
  color: #333;
}

.price-unit {
  font-size: 26rpx;
  color: #666;
  min-width: 24rpx;
}

.input-prefix {
  font-size: 30rpx;
  color: #ff4757;
  font-weight: 700;
}

.multi-price-wrap {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
  margin-top: 4rpx;
}

.multi-unit-row {
  display: flex;
  gap: 0;
  background: #f5f6fa;
  border-radius: 12rpx;
  padding: 4rpx;
  align-self: flex-start;
}

.unit-btn {
  padding: 10rpx 36rpx;
  border-radius: 10rpx;
  font-size: 26rpx;
  color: #888;
}

.unit-active {
  background: #fff;
  color: #333;
  font-weight: 700;
  box-shadow: 0 2rpx 6rpx rgba(0, 0, 0, 0.08);
}

.mp-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  padding: 16rpx 0;
  border-bottom: 1rpx solid #f0f0f0;
}

.mp-label {
  font-size: 26rpx;
  color: #333;
  min-width: 180rpx;
  flex-shrink: 0;
}

.mp-dir-wrap {
  display: flex;
  gap: 0;
  background: #f5f6fa;
  border-radius: 10rpx;
  padding: 3rpx;
  flex-shrink: 0;
}

.mp-dir {
  padding: 8rpx 16rpx;
  border-radius: 8rpx;
  font-size: 22rpx;
  color: #999;
}

.mp-dir-active {
  background: #fff;
  color: #333;
  font-weight: 600;
  box-shadow: 0 1rpx 4rpx rgba(0, 0, 0, 0.08);
}

.mp-input {
  flex: 1;
  height: 64rpx;
  background: #f5f6fa;
  border: none;
  border-radius: 10rpx;
  padding: 0 12rpx;
  font-size: 26rpx;
  color: #333;
  min-width: 0;
}

.mp-unit {
  font-size: 24rpx;
  color: #666;
  min-width: 20rpx;
  flex-shrink: 0;
}

.copy-modes {
  display: flex;
  gap: 0;
  background: #f5f6fa;
  border-radius: 16rpx;
  padding: 6rpx;
  margin-bottom: 24rpx;
}

.copy-mode-btn {
  flex: 1;
  text-align: center;
  padding: 14rpx 0;
  border-radius: 12rpx;
  font-size: 25rpx;
  color: #888;
}

.copy-mode-active {
  background: #fff;
  color: #333;
  font-weight: 700;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.08);
}

.copy-section {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}

.copy-tip {
  font-size: 22rpx;
  color: #aaa;
}

.kw-header {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding-bottom: 8rpx;
  border-bottom: 1rpx solid #f0f0f0;
}

.kw-col {
  flex: 1;
  font-size: 22rpx;
  color: #bbb;
  text-align: center;
}

.kw-arrow {
  font-size: 22rpx;
  color: #bbb;
  min-width: 80rpx;
  text-align: center;
  flex-shrink: 0;
}

.kw-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}

.kw-input {
  flex: 1;
  height: 68rpx;
  background: #f5f6fa;
  border-radius: 10rpx;
  padding: 0 14rpx;
  font-size: 26rpx;
  color: #333;
  border: none;
  min-width: 0;
}

.kw-del {
  font-size: 28rpx;
  color: #ccc;
  padding: 8rpx;
  flex-shrink: 0;
}

.add-rule {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  padding: 16rpx 0;
}

.add-rule-text {
  font-size: 26rpx;
  color: #4F7EFF;
}

.add-rule-icon {
  font-size: 30rpx;
  color: #4F7EFF;
}

.copy-textarea {
  width: 100%;
  min-height: 160rpx;
  background: #f5f6fa;
  border: none;
  border-radius: 12rpx;
  padding: 16rpx;
  font-size: 26rpx;
  color: #333;
  box-sizing: border-box;
  line-height: 1.6;
}

.append-pos-row {
  display: flex;
  gap: 0;
  background: #f5f6fa;
  border-radius: 12rpx;
  padding: 4rpx;
  align-self: flex-start;
}

.ap-btn {
  padding: 10rpx 48rpx;
  border-radius: 10rpx;
  font-size: 26rpx;
  color: #888;
}

.ap-active {
  background: #fff;
  color: #333;
  font-weight: 700;
  box-shadow: 0 2rpx 6rpx rgba(0, 0, 0, 0.08);
}

.copy-input-full {
  width: 100%;
  height: 72rpx;
  background: #f5f6fa;
  border: none;
  border-radius: 12rpx;
  padding: 0 16rpx;
  font-size: 26rpx;
  color: #333;
  box-sizing: border-box;
}

.copy-preview-label {
  font-size: 22rpx;
  color: #aaa;
  margin-top: 4rpx;
}

.copy-preview {
  font-size: 26rpx;
  color: #4F7EFF;
  background: #eef2ff;
  border-radius: 10rpx;
  padding: 12rpx 16rpx;
  line-height: 1.5;
}

.confirm-btn-wrap {
  padding: 20rpx 32rpx calc(20rpx + env(safe-area-inset-bottom));
  background: #f8f9fc;
  flex-shrink: 0;
}

.auto-sync-scroll-content {
  padding: 12rpx 32rpx 0;
}

.auto-sync-panel {
  padding: 24rpx 28rpx;
  background: #fff;
  border-radius: 28rpx;
  box-shadow: 0 8rpx 24rpx rgba(15, 23, 42, 0.06);
}

.auto-sync-tip {
  display: block;
  margin-bottom: 18rpx;
  font-size: 24rpx;
  color: #8a94a6;
}

.auto-sync-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 20rpx 28rpx;
}

.auto-sync-item {
  display: inline-flex;
  align-items: center;
  min-width: 140rpx;
}

.auto-sync-check {
  width: 40rpx;
  height: 40rpx;
  border-radius: 10rpx;
  border: 2rpx solid #d7deea;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #fff;
  flex-shrink: 0;
}

.auto-sync-check-active {
  border-color: #2f7af8;
  background: #2f7af8;
}

.auto-sync-check-mark {
  color: #fff;
  font-size: 26rpx;
  font-weight: 700;
}

.auto-sync-label {
  margin-left: 14rpx;
  font-size: 28rpx;
  color: #4b5567;
}

.queue-info {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 16rpx 0;
  gap: 8rpx;
}

.queue-info-text {
  font-size: 26rpx;
  color: #6d7789;
}

.confirm-move-btn {
  display: flex;
  justify-content: center;
  align-items: center;
  background: linear-gradient(135deg, #4F7EFF 0%, #6C5CE7 100%);
  color: #fff;
  border-radius: 48rpx;
  font-size: 32rpx;
  font-weight: 700;
  height: 100rpx;
  border: none;
  width: 100%;
  box-shadow: 0 8rpx 24rpx rgba(79, 126, 255, 0.4);
}

.confirm-move-btn::after {
  border: none;
}

.checkbox-item {
  display: flex;
  align-items: center;
  padding: 20rpx;
}

.checkbox-wrapper {
  margin-right: 20rpx;
}

.checkbox-checked {
  width: 40rpx;
  height: 40rpx;
  background-color: #007aff;
  border-radius: 8rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 28rpx;
}

.checkbox-unchecked {
  width: 40rpx;
  height: 40rpx;
  border: 2rpx solid #ddd;
  border-radius: 8rpx;
}

/* #20 描述价格 / #21 库存设置 */
.desc-price-section {
  margin-top: 20rpx;
  border-top: 2rpx solid #f1f2f6;
  padding-top: 8rpx;
}

.shield-content .desc-price-section {
  margin-top: 12rpx;
  padding-top: 4rpx;
}

.shield-content .switch-item {
  padding-top: 12rpx;
  padding-bottom: 12rpx;
}

.inventory-section {
  padding-top: 8rpx;
}

.section-title {
  display: block;
  padding: 16rpx 20rpx 4rpx;
  font-size: 26rpx;
  font-weight: 600;
  color: #1a1a2e;
}

.switch-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20rpx;
}

.switch-item-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  margin-right: 20rpx;
  min-width: 0;
}

.switch-item-name {
  font-size: 28rpx;
  color: #1a1a2e;
}

.switch-item-desc {
  margin-top: 8rpx;
  font-size: 22rpx;
  color: #9aa3b2;
  line-height: 1.4;
}

.inventory-custom-row {
  display: flex;
  align-items: center;
  padding: 20rpx;
}

.inventory-input {
  width: 150rpx;
  height: 64rpx;
  border: 2rpx solid #e2e5ec;
  border-radius: 12rpx;
  text-align: center;
  font-size: 28rpx;
  color: #1a1a2e;
  flex-shrink: 0;
}

.inventory-unit {
  margin-left: 12rpx;
  font-size: 26rpx;
  color: #9aa3b2;
  flex-shrink: 0;
}

.last-move-time-row {
  display: flex;
  justify-content: center;
  padding: 16rpx 0 0;
}

.last-move-time-text {
  font-size: 22rpx;
  color: #67c23a;
  text-align: center;
}
</style>
