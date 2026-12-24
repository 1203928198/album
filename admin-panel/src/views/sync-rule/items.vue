<template>
  <div class="sync-items-container" v-loading="loading">
    <div class="toolbar">
      <el-input v-model="targetShop" placeholder="店铺 ID或名称" clearable style="width: 190px" @keyup.enter="search" />
      <el-input v-model="sourceShop" placeholder="源店铺 ID或名称" clearable style="width: 190px" @keyup.enter="search" />
      <el-input v-model="ruleId" placeholder="规则ID" clearable style="width: 150px" @keyup.enter="search" />
      <el-select v-model="status" placeholder="同步状态" style="width: 140px">
        <el-option label="全部" value="" />
        <el-option label="待同步" :value="0" />
        <el-option label="处理中" :value="1" />
        <el-option label="待确认" :value="4" />
        <el-option label="无需更新" :value="5" />
        <el-option label="成功" :value="2" />
        <el-option label="失败" :value="3" />
      </el-select>
      <el-input v-model="description" placeholder="商品描述" clearable style="width: 220px" @keyup.enter="search" />
      <el-button type="primary" @click="search">查询</el-button>
      <el-button @click="reset">重置</el-button>
    </div>
    <el-table :data="items" row-key="id" border stripe style="width: 100%">
      <el-table-column prop="ruleId" label="规则ID" width="100" />
      <el-table-column label="店铺" min-width="190" show-overflow-tooltip>
        <template #default="{ row }">
          <div class="shop-identity">
            <el-avatar :size="32" :src="resolveAssetUrl(row.targetShopAvatarUrl || '')">店</el-avatar>
            <span>{{ row.targetShopName || row.targetShopId || '—' }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="源店铺" min-width="190" show-overflow-tooltip>
        <template #default="{ row }">
          <div class="shop-identity">
            <el-avatar :size="32" :src="resolveAssetUrl(row.sourceShopAvatarUrl || '')">店</el-avatar>
            <span>{{ row.sourceShopName || row.sourceShopId || '—' }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="sourceProductId" label="商品ID" width="100" />
      <el-table-column label="商品描述" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">
          <span :title="row.description">{{ row.description || '—' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="商品图片" width="90">
        <template #default="{ row }">
          <el-image v-if="row.mainImage" :src="resolveAssetUrl(row.mainImage)" :preview-src-list="[resolveAssetUrl(row.mainImage)]" preview-teleported fit="cover" class="product-image">
            <template #error><span class="image-empty">图片加载失败</span></template>
          </el-image>
          <span v-else class="secondary">—</span>
        </template>
      </el-table-column>
      <el-table-column label="商品链接" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">
          <el-link v-if="productHref(row.productLink)" :href="productHref(row.productLink)" target="_blank" rel="noopener noreferrer" type="primary" :underline="false">原商品链接</el-link>
          <span v-else class="secondary">暂无商品链接</span>
        </template>
      </el-table-column>
      <el-table-column label="同步状态" width="130" align="center">
        <template #default="{ row }">
          <el-tooltip :content="row.errorMsg || ''" :disabled="!row.errorMsg" placement="top">
            <el-tag :type="statusTypes[row.status] || 'info'">{{ statusNames[row.status] || '未知' }}</el-tag>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="处理时间" width="180">
        <template #default="{ row }">{{ formatDateTime(row.completeTime) }}</template>
      </el-table-column>
    </el-table>
    <el-pagination v-model:current-page="page" v-model:page-size="size" :page-sizes="[10, 20, 50, 100]" :total="total" layout="total, sizes, prev, pager, next" @current-change="fetchItems" @size-change="search" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getSyncRuleItems } from '@/api'
import { resolveAssetUrl as resolveAsset } from '@/utils'
import { getCurrentApiOrigin } from '@/config/env'

const resolveAssetUrl = value => resolveAsset(value, getCurrentApiOrigin())

const ruleId = ref('')
const sourceShop = ref('')
const targetShop = ref('')
const status = ref('')
const description = ref('')
const page = ref(1)
const size = ref(20)
const total = ref(0)
const items = ref([])
const loading = ref(false)
const statusNames = { 0: '待同步', 1: '处理中', 2: '同步成功', 3: '同步失败', 4: '待确认', 5: '无需更新' }
const statusTypes = { 0: 'info', 1: 'warning', 2: 'success', 3: 'danger', 4: 'warning', 5: 'info' }
const formatDateTime = value => value ? String(value).replace('T', ' ').slice(0, 19) : '—'
const productHref = value => {
  try {
    const url = new URL(String(value || '').trim())
    return ['http:', 'https:'].includes(url.protocol) ? url.href : null
  } catch {
    return null
  }
}
const fetchItems = async () => {
  loading.value = true
  try {
    const response = await getSyncRuleItems({
      page: page.value,
      size: size.value,
      ...(ruleId.value.trim() ? { ruleId: ruleId.value.trim() } : {}),
      ...(sourceShop.value.trim() ? { shopA: sourceShop.value.trim() } : {}),
      ...(targetShop.value.trim() ? { shopB: targetShop.value.trim() } : {}),
      ...(status.value !== '' ? { status: status.value } : {}),
      ...(description.value.trim() ? { description: description.value.trim() } : {})
    })
    const body = response.data
    if (body?.code !== 200) throw new Error(body?.message || '读取商品同步列表失败')
    items.value = body.data.items || []
    total.value = Number(body.data.total) || 0
  } catch (error) {
    ElMessage.error(error.message || '读取商品同步列表失败')
  } finally {
    loading.value = false
  }
}
const search = () => { page.value = 1; return fetchItems() }
const reset = () => { ruleId.value = ''; sourceShop.value = ''; targetShop.value = ''; status.value = ''; description.value = ''; return search() }
onMounted(fetchItems)
</script>

<style scoped>
.toolbar { display: flex; flex-wrap: wrap; gap: 12px; margin: 16px 0; }
.shop-identity { display: flex; align-items: center; gap: 8px; }
.shop-identity :deep(.el-avatar) { flex-shrink: 0; }
.product-image { width: 64px; height: 64px; border-radius: 4px; }
.secondary { color: #909399; font-size: 12px; }
.image-empty { display: flex; align-items: center; justify-content: center; color: #909399; background: #f5f7fa; font-size: 12px; }
.el-pagination { margin-top: 20px; justify-content: flex-end; }
</style>
