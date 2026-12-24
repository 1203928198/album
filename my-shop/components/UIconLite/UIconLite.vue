<template>
  <view
    class="u-icon u-icon-lite"
    :class="[`u-icon--${labelPos}`]"
    :style="wrapperStyle"
    @tap="handleTap"
  >
    <image
      v-if="isImg"
      class="u-icon__img"
      :src="name"
      :mode="imgMode"
      :style="imgStyle"
    />
    <text
      v-else
      :class="iconClass"
      class="u-icon__icon"
      :style="iconStyle"
      :hover-class="hoverClass"
      @touchstart="touchstart"
    >{{ iconText }}</text>
    <text v-if="label !== ''" class="u-icon__label" :style="labelStyle">{{ label }}</text>
  </view>
</template>

<script>
const SYMBOL_MAP = {
  'arrow-right': '›',
  'arrow-left': '‹',
  'arrow-up': '⌃',
  'arrow-down': '⌄',
  'arrow-rightward': '→',
  'arrow-leftward': '←',
  'arrow-upward': '↑',
  'arrow-downward': '↓',
  'arrow-down-fill': '▾',
  'arrow-up-fill': '▴',
  'nav-back-arrow': '‹',
  close: '×',
  'close-circle': '⊗',
  'close-circle-fill': '✕',
  checkmark: '✓',
  'checkbox-mark': '✓',
  'checkmark-circle': '✓',
  'checkmark-circle-fill': '✓',
  'check-circle': '✓',
  plus: '+',
  'plus-circle': '+',
  'plus-circle-fill': '+',
  minus: '−',
  'minus-circle': '−',
  search: '⌕',
  photo: '▧',
  'photo-fill': '▧',
  image: '▧',
  camera: '▣',
  'camera-fill': '▣',
  'camera-filled': '▣',
  'file-text': '☰',
  file: '□',
  folder: '▣',
  'folder-open': '▤',
  list: '☰',
  bars: '☰',
  'list-dot': '☷',
  category: '▦',
  product: '▧',
  recommend: '★',
  new: '新',
  friend: '友',
  barcode: '▥',
  description: '☰',
  inventory: '▦',
  price: '¥',
  weight: 'g',
  'more-dot-fill': '⋯',
  'more-circle': '⋯',
  share: '↗',
  attach: '⌁',
  paperclip: '⌁',
  link: '⌁',
  edit: '✎',
  'edit-pen': '✎',
  'edit-pen-fill': '✎',
  trash: '⌫',
  delete: '⌫',
  account: '👤',
  person: '👤',
  'account-fill': '👤',
  'man-add': '+',
  'man-add-fill': '+',
  'md-person-add': '+',
  'plus-people-fill': '+',
  chat: '💬',
  'chat-fill': '💬',
  email: '✉',
  phone: '☎',
  'phone-fill': '☎',
  'kefu-ermai': '☏',
  weixin: '微',
  'weixin-fill': '微',
  home: '⌂',
  'home-fill': '⌂',
  lock: '🔒',
  'lock-fill': '🔒',
  'lock-open': '🔓',
  clock: '◷',
  'clock-fill': '◷',
  calendar: '▦',
  'calendar-fill': '▦',
  bell: '🔔',
  'bell-fill': '🔔',
  'bell-off': '🔕',
  reload: '↻',
  loading: '↻',
  setting: '⚙',
  'setting-fill': '⚙',
  star: '★',
  'star-fill': '★',
  heart: '♡',
  'heart-fill': '♥',
  eye: '◉',
  'eye-fill': '◉',
  'eye-off': '◌',
  map: '⌖',
  'map-fill': '⌖',
  car: '🚚',
  order: '☰',
  bag: '▣',
  'bag-fill': '▣',
  'shopping-cart': '🛒',
  'shopping-cart-fill': '🛒',
  grid: '▦',
  'grid-fill': '▦',
  gift: '🎁',
  'gift-fill': '🎁',
  download: '↓',
  upload: '↑',
  scan: '▣',
  mic: '🎙',
  play: '▶',
  'play-circle': '▶',
  'play-circle-fill': '▶',
  pause: 'Ⅱ',
  'pause-circle': 'Ⅱ',
  volume: '🔊',
  'volume-fill': '🔊',
  'red-packet-fill': '¥',
  'rmb-circle': '¥',
  'rmb-circle-fill': '¥',
  wallet: '¥',
  'wallet-filled': '¥',
  zhifubao: '付',
  'info-circle': 'i',
  'info-circle-fill': 'i',
  'info-filled': 'i',
  'question-circle': '?',
  'error-circle': '!',
  error: '!',
  success: '✓',
  hourglass: '⌛',
  'empty-search': '⌕',
  'empty-list': '☰',
  'wifi-off': '!',
  zuojiantou: '‹'
}


const UVIEW_ICON_NAMES = new Set(["account", "account-fill", "android-circle-fill", "android-fill", "apple-fill", "arrow-down", "arrow-down-fill", "arrow-downward", "arrow-left", "arrow-left-double", "arrow-leftward", "arrow-right", "arrow-right-double", "arrow-rightward", "arrow-up", "arrow-up-fill", "arrow-upward", "attach", "backspace", "bag", "bag-fill", "baidu", "baidu-circle-fill", "bell", "bell-fill", "bookmark", "bookmark-fill", "calendar", "calendar-fill", "camera", "camera-fill", "car", "car-fill", "chat", "chat-fill", "checkbox-mark", "checkmark", "checkmark-circle", "checkmark-circle-fill", "chrome-circle-fill", "clock", "clock-fill", "close", "close-circle", "close-circle-fill", "column-line", "coupon", "coupon-fill", "cut", "download", "edit-pen", "edit-pen-fill", "email", "email-fill", "empty-address", "empty-car", "empty-coupon", "empty-data", "empty-favor", "empty-history", "empty-list", "empty-message", "empty-news", "empty-order", "empty-page", "empty-permission", "empty-search", "empty-wifi", "en", "error", "error-circle", "error-circle-fill", "eye", "eye-fill", "eye-off", "eye-off-outline", "facebook", "facebook-circle-fill", "file-text", "file-text-fill", "fingerprint", "gift", "gift-fill", "github-circle-fill", "google", "google-circle-fill", "grid", "grid-fill", "heart", "heart-fill", "home", "home-fill", "hourglass", "hourglass-half-fill", "ie", "info", "info-circle", "info-circle-fill", "integral", "integral-fill", "kefu-ermai", "level", "list", "list-dot", "lock", "lock-fill", "lock-open", "lock-opened-fill", "man", "man-add", "man-add-fill", "man-delete", "map", "map-fill", "md-person-add", "md-person-fill", "mic", "mic-off", "minus", "minus-circle", "minus-circle-fill", "minus-people-fill", "minus-square-fill", "moments", "moments-circel-fill", "more-circle", "more-circle-fill", "more-dot-fill", "nav-back", "nav-back-arrow", "order", "pause", "pause-circle", "pause-circle-fill", "person-delete-fill", "phone", "phone-fill", "photo", "photo-fill", "play-circle", "play-circle-fill", "play-left", "play-left-fill", "play-right", "play-right-fill", "plus", "plus-circle", "plus-circle-fill", "plus-people-fill", "plus-square-fill", "pushpin", "pushpin-fill", "qq-circle-fill", "qq-fill", "question", "question-circle", "question-circle-fill", "qzone", "qzone-circle-fill", "red-packet", "red-packet-fill", "reload", "rewind-left", "rewind-left-fill", "rewind-right", "rewind-right-fill", "rmb", "rmb-circle", "rmb-circle-fill", "scan", "search", "server-fill", "server-man", "setting", "setting-fill", "share", "share-fill", "shopping-cart", "shopping-cart-fill", "skip-back-left", "skip-forward-right", "star", "star-fill", "tags", "tags-fill", "taobao", "taobao-circle-fill", "thumb-down", "thumb-down-fill", "thumb-up", "thumb-up-fill", "trash", "trash-fill", "twitter", "twitter-circle-fill", "volume", "volume-fill", "volume-off", "volume-off-fill", "volume-up", "volume-up-fill", "warning", "warning-fill", "weibo", "weibo-circle-fill", "weixin-circle-fill", "weixin-fill", "wifi", "wifi-off", "woman", "zh", "zhifubao", "zhifubao-circle-fill", "zhihu", "zhihu-circle-fill", "zhuanfa"])

function addUnit(value, unit = 'rpx') {
  if (value === 'inherit' || value === 'auto') return value
  const raw = String(value == null || value === '' ? '' : value)
  if (!raw) return ''
  return /rpx|px|em|rem|%|vh|vw$/.test(raw) ? raw : `${raw}${unit}`
}

export default {
  name: 'UIconLite',
  props: {
    name: { type: String, default: '' },
    color: { type: String, default: '' },
    size: { type: [Number, String], default: 'inherit' },
    bold: { type: Boolean, default: false },
    index: { type: [Number, String], default: '' },
    hoverClass: { type: String, default: '' },
    customPrefix: { type: String, default: 'uicon' },
    label: { type: [String, Number], default: '' },
    labelPos: { type: String, default: 'right' },
    labelSize: { type: [String, Number], default: '28' },
    labelColor: { type: String, default: '#606266' },
    marginLeft: { type: [String, Number], default: '6' },
    marginTop: { type: [String, Number], default: '6' },
    marginRight: { type: [String, Number], default: '6' },
    marginBottom: { type: [String, Number], default: '6' },
    imgMode: { type: String, default: 'widthFix' },
    customStyle: {
      type: Object,
      default() { return {} }
    },
    width: { type: [String, Number], default: '' },
    height: { type: [String, Number], default: '' },
    top: { type: [String, Number], default: 0 }
  },
  computed: {
    normalizedName() {
      return String(this.name || '').trim()
    },
    usesUviewFont() {
      return this.customPrefix === 'uicon' && UVIEW_ICON_NAMES.has(this.normalizedName)
    },
    iconClass() {
      if (this.usesUviewFont) return [`uicon-${this.normalizedName}`, 'u-iconfont']
      if (this.customPrefix && this.customPrefix !== 'uicon') {
        return [`${this.customPrefix}-${this.normalizedName}`, this.customPrefix]
      }
      return []
    },
    iconSymbol() {
      return SYMBOL_MAP[this.normalizedName] || '•'
    },
    iconText() {
      return this.usesUviewFont ? '' : this.iconSymbol
    },
    isImg() {
      return /\//.test(this.normalizedName)
    },
    wrapperStyle() {
      return Object.assign({}, this.customStyle || {})
    },
    iconStyle() {
      const style = {
        fontSize: this.size === 'inherit' ? 'inherit' : addUnit(this.size),
        fontWeight: this.bold ? 'bold' : 'normal',
        top: addUnit(this.top),
        color: this.color || 'inherit'
      }
      return style
    },
    imgStyle() {
      const size = this.size === 'inherit' ? '32' : this.size
      return {
        width: this.width ? addUnit(this.width) : addUnit(size),
        height: this.height ? addUnit(this.height) : addUnit(size)
      }
    },
    labelStyle() {
      return {
        color: this.labelColor,
        fontSize: addUnit(this.labelSize),
        marginLeft: this.labelPos === 'right' ? addUnit(this.marginLeft) : 0,
        marginTop: this.labelPos === 'bottom' ? addUnit(this.marginTop) : 0,
        marginRight: this.labelPos === 'left' ? addUnit(this.marginRight) : 0,
        marginBottom: this.labelPos === 'top' ? addUnit(this.marginBottom) : 0
      }
    }
  },
  methods: {
    touchstart(event) {
      this.$emit('touchstart', event)
    },
    handleTap(event) {
      this.$emit('click', this.index)
      this.$emit('tap', event)
    }
  }
}
</script>

<style>
@import "@/uview-ui/iconfont.css";
.u-icon-lite {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  line-height: 1;
  vertical-align: middle;
}
.u-icon--left {
  flex-direction: row-reverse;
}
.u-icon--right {
  flex-direction: row;
}
.u-icon--top {
  flex-direction: column-reverse;
}
.u-icon--bottom {
  flex-direction: column;
}
.u-icon__icon {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 1em;
  min-height: 1em;
  text-align: center;
}
.u-icon__img {
  display: block;
}
.u-icon__label {
  line-height: 1;
}
</style>
