<template>
  <u-icon
    v-if="mappedName"
    :name="mappedName"
    :size="normalizedSize"
    :color="color"
    :custom-style="customStyle"
    :class="customClass"
    @click="handleClick"
  />
  <text
    v-else
    class="uni-icons-lite"
    :class="customClass"
    :style="textStyle"
    @tap="handleClick"
  >{{ fallbackSymbol }}</text>
</template>

<script>
const ICON_MAP = {
  right: 'arrow-right',
  arrowright: 'arrow-right',
  left: 'arrow-left',
  arrowleft: 'arrow-left',
  up: 'arrow-up',
  down: 'arrow-down',
  close: 'close',
  closeempty: 'close',
  clear: 'close-circle-fill',
  checkmarkempty: 'checkmark',
  checkbox: 'checkbox-mark',
  'checkbox-filled': 'checkmark-circle-fill',
  search: 'search',
  camera: 'camera',
  'camera-filled': 'camera-fill',
  scan: 'scan',
  eye: 'eye',
  'eye-filled': 'eye-fill',
  locked: 'lock',
  'locked-filled': 'lock-fill',
  minus: 'minus',
  plus: 'plus',
  plusempty: 'plus',
  trash: 'trash',
  download: 'download',
  'download-filled': 'download',
  chat: 'chat',
  'chat-filled': 'chat-fill',
  weixin: 'weixin-fill',
  person: 'account',
  shop: 'bag',
  paperclip: 'attach',
  file: 'file-text',
  folder: 'file-text',
  'folder-open': 'file-text',
  barcode: 'scan',
  category: 'grid',
  product: 'bag',
  recommend: 'star',
  description: 'file-text',
  inventory: 'grid',
  price: 'rmb',
  weight: 'tags',
  zhifubao: 'zhifubao',
  heart: 'heart',
  'heart-filled': 'heart-fill',
  success: 'checkmark-circle-fill',
  error: 'error',
  hourglass: 'hourglass',
  info: 'info-circle',
  'info-filled': 'info-circle-fill',
  'more-filled': 'more-dot-fill',
  more: 'more-dot-fill',
  redo: 'reload',
  refresh: 'reload',
  refreshempty: 'reload',
  'spinner-cycle': 'reload',
  list: 'list',
  bars: 'list',
  'grid-fill': 'grid-fill',
  circle: 'more-circle',
  star: 'star',
  'star-filled': 'star-fill',
  gift: 'gift',
  'gift-filled': 'gift-fill',
  calendar: 'calendar',
  'calendar-filled': 'calendar-fill',
  compose: 'edit-pen',
  wallet: 'rmb-circle',
  'wallet-filled': 'rmb-circle-fill',
  link: 'attach',
  location: 'map',
  'location-filled': 'map-fill',
  personadd: 'plus-people-fill',
  'personadd-filled': 'plus-people-fill',
}

const SYMBOL_MAP = {
  'paperplane-filled': '↗',
  'fire-filled': '🔥',
  'vip-filled': '👑',
  weibo: '微',
  'cloud-upload-filled': '☁',
  'folder-add-filled': '＋',
  'notification-filled': '🔔',
  'image-filled': '▧',
  'hand-up-filled': '👍',
  'medal-filled': '🏅',
  'gear-filled': '⚙',
}

export default {
  name: 'UniIconsLite',
  props: {
    type: {
      type: String,
      default: ''
    },
    size: {
      type: [String, Number],
      default: 24
    },
    color: {
      type: String,
      default: '#333'
    },
    customPrefix: {
      type: String,
      default: ''
    },
    customStyle: {
      type: Object,
      default() {
        return {}
      }
    }
  },
  computed: {
    normalizedType() {
      return String(this.type || '').trim()
    },
    mappedName() {
      return ICON_MAP[this.normalizedType] || ''
    },
    fallbackSymbol() {
      return SYMBOL_MAP[this.normalizedType] || '•'
    },
    normalizedSize() {
      const raw = String(this.size || 24)
      return /rpx|px|em|rem|%$/.test(raw) ? raw : Number(raw) * 2
    },
    textStyle() {
      const raw = String(this.size || 24)
      const fontSize = /rpx|px|em|rem|%$/.test(raw) ? raw : `${Number(raw) * 2}rpx`
      return Object.assign({
        color: this.color,
        fontSize,
        lineHeight: fontSize,
      }, this.customStyle || {})
    },
    customClass() {
      return this.$attrs.class || ''
    }
  },
  methods: {
    handleClick(event) {
      this.$emit('click', event)
    }
  }
}
</script>

<style scoped>
.uni-icons-lite {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  vertical-align: middle;
}
</style>
