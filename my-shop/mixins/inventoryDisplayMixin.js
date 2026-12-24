import { getCachedInventoryDisplayConfig } from '@/services/inventoryDisplayService.js'

export default {
  computed: {
    inventoryDisplayConfig() {
      const product = this.currentProduct
      const ownerId = product
        ? (product.createUserId || product.createUserID || product.ownerId || product.userId || this.userId)
        : this.userId
      return getCachedInventoryDisplayConfig(ownerId)
    }
  }
}
