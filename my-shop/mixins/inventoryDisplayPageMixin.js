import { loadInventoryDisplayConfig } from '@/services/inventoryDisplayService.js'

// 页面统一预读卖家配置，购买规格弹窗只消费缓存。
export function createInventoryDisplayPageMixin(resolveOwners) {
  return {
    computed: {
      inventoryPageOwnersKey() {
        return [...new Set((resolveOwners.call(this) || []).filter(Boolean).map(String))].sort().join(',')
      }
    },
    watch: {
      inventoryPageOwnersKey: {
        immediate: true,
        handler(value, previous) {
          const existing = new Set((previous || '').split(','))
          value.split(',').filter(id => id && !existing.has(id)).forEach(id => this.loadShopInventoryDisplay(id))
        }
      }
    },
    onShow() {
      if (this._inventoryPageShown) {
        this.inventoryPageOwnersKey.split(',').filter(Boolean).forEach(id => this.loadShopInventoryDisplay(id))
      }
      this._inventoryPageShown = true
    },
    methods: {
      loadShopInventoryDisplay(userId) {
        return loadInventoryDisplayConfig(userId, { force: true }).catch(error => {
          console.error('读取店主库存展示设置失败', userId, error)
        })
      }
    }
  }
}
