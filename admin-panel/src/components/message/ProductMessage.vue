<template>
  <div v-if="card" class="product-message">
    <el-image v-if="card.productImg" :src="resolveAssetUrl(card.productImg)" :preview-src-list="[resolveAssetUrl(card.productImg)]" fit="cover" class="product-cover" />
    <div class="product-info">
      <div class="product-name" :title="card.productName">{{ card.productName || '商品' }}</div>
      <div v-if="card.productPrice !== ''" class="product-price">{{ priceText }}</div>
    </div>
  </div>
  <span v-else>{{ content || '[商品信息不可用]' }}</span>
</template>

<script setup>
import { computed } from 'vue'
import { resolveAssetUrl } from '@/utils'
import { parseChatProduct } from '@/utils/chatProductMessage'
const props = defineProps({ content: { type: String, default: '' } })
const card = computed(() => parseChatProduct(props.content))
const priceText = computed(() => {
  const price = String(card.value?.productPrice || '').trim()
  return /^\d/.test(price) ? `¥${price}` : price
})
</script>

<style scoped>
.product-message { display: flex; align-items: center; gap: 12px; max-width: 320px; }
.product-cover { width: 60px; height: 60px; flex-shrink: 0; border-radius: 4px; }
.product-info { min-width: 0; }
.product-name { overflow-wrap: anywhere; line-height: 1.5; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.product-price { color: #f56c6c; margin-top: 6px; }
</style>
