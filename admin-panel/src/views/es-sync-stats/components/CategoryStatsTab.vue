<template>
  <div class="category-stats-tab">
    <div class="table-toolbar">
      <el-radio-group v-model="query.level" @change="search">
        <el-radio-button label="全部" :value="0" />
        <el-radio-button label="大分类" :value="1" />
        <el-radio-button label="小分类" :value="2" />
      </el-radio-group>
      <el-input
        v-model="query.userId"
        placeholder="用户ID"
        clearable
        style="width: 120px"
        @clear="search"
        @keyup.enter="search"
      />
      <el-input
        v-model="query.keyword"
        placeholder="分类名称"
        clearable
        style="width: 200px"
        @clear="search"
        @keyup.enter="search"
      />
      <el-button type="primary" @click="search">搜索</el-button>
      <el-button @click="reset">重置</el-button>
    </div>

    <div class="filter-tip">
      本列表展示<strong>分类本身</strong>是否已写入分类索引（product_category），与分类下的商品无关；
      行来自数据库分类清单，同步状态由分类索引判定
      <span v-if="!categoryEsAvailable">
        （当前<strong>分类索引不可用</strong>：开关未开启或查询失败，状态统一显示「ES 不可用」）
      </span>
    </div>

    <el-table :data="rows" border v-loading="loading">
      <el-table-column prop="categoryId" label="分类ID" width="100" />
      <el-table-column label="分类名称" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">
          {{ row.categoryName || '-' }}
          <el-tag v-if="row.level === 1" size="small" type="primary" effect="plain">大</el-tag>
          <el-tag v-else size="small" type="info" effect="plain">小</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="父分类" min-width="150" show-overflow-tooltip>
        <template #default="{ row }">{{ row.parentName || (row.level === 1 ? '一级分类' : '-') }}</template>
      </el-table-column>
      <el-table-column label="归属用户" min-width="180">
        <template #default="{ row }">
          <div v-if="row.userId" class="avatar-name">
            <el-avatar :size="24" :src="resolveAvatarSrc(row)" @error="handleAvatarError">
              {{ getAvatarInitial(row) }}
            </el-avatar>
            <span class="name" :title="ownerTitle(row)">{{ ownerName(row) }}</span>
          </div>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="子分类数" width="100" align="right">
        <template #default="{ row }">
          <span v-if="row.level === 1">{{ row.childCount }}</span>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="分类自身同步" width="120">
        <template #default="{ row }">
          <el-tag :type="getStatusType(row)">{{ getStatusText(row) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" min-width="160">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无分类数据" :image-size="90" />
      </template>
    </el-table>

    <div class="pagination-container">
      <el-pagination
        background
        layout="total, sizes, prev, pager, next, jumper"
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        :page-sizes="[20, 50, 100]"
        :pager-count="5"
        :total="total"
        @current-change="load"
        @size-change="handleSizeChange"
      />
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getEsSyncStatsCategories } from '@/api'
import axios from '@/utils/request'
import defaultAvatar from '@/assets/默认头像.svg'

const props = defineProps({
  esOk: { type: Boolean, default: true },
  /** 父组件跳转带入的初始筛选：用户ID（空串表示不筛选） */
  initialUserId: { type: [String, Number], default: '' },
  /** 父组件跳转带入的初始层级：0=全部 1=大分类 2=小分类 */
  initialLevel: { type: Number, default: 0 }
})

const loading = ref(false)
const rows = ref([])
const total = ref(0)
// 分类索引是否可用（后端返回）：false 时状态列统一显示「ES 不可用」
const categoryEsAvailable = ref(true)
const query = reactive({ page: 1, size: 20, level: 0, userId: '', keyword: '' })

let requestId = 0

async function load() {
  const currentId = ++requestId
  loading.value = true
  try {
    const params = {
      page: query.page,
      size: query.size,
      userId: query.userId || undefined,
      keyword: query.keyword || undefined
    }
    // level = 0 表示不限层级，其余按大/小分类过滤
    if (query.level) {
      params.level = query.level
    }
    const res = await getEsSyncStatsCategories(params)
    if (currentId !== requestId) return
    const data = unwrapPageData(res)
    rows.value = data.records || data.items || data.list || []
    total.value = getPageTotal(data, rows.value)
    categoryEsAvailable.value = data.categoryEsAvailable !== false
  } catch (error) {
    if (currentId === requestId) {
      ElMessage.error(error.message || '加载分类统计失败')
    }
  } finally {
    if (currentId === requestId) {
      loading.value = false
    }
  }
}

function search() {
  query.page = 1
  load()
}

function reset() {
  query.page = 1
  query.level = 0
  query.userId = ''
  query.keyword = ''
  load()
}

function handleSizeChange(size) {
  query.size = size
  query.page = 1
  load()
}

function unwrapPageData(res) {
  if (!res) return {}
  if (res.data && res.data.data) return res.data.data
  if (res.data) return res.data
  return res
}

function getPageTotal(data, list) {
  const value = data && (data.total ?? data.totalElements ?? data.count)
  if (value !== undefined && value !== null && value !== '') {
    return Number(value) || 0
  }
  return Array.isArray(list) ? list.length : 0
}

function getStatusType(row) {
  // 分类索引不可用 / 该行状态未知：不做任何推断，统一按「未知」展示
  if (!categoryEsAvailable.value) return 'info'
  if (row.categorySynced === true) return 'success'
  if (row.categorySynced === false) return 'warning'
  return 'info'
}

function getStatusText(row) {
  if (!categoryEsAvailable.value) return 'ES 不可用'
  if (row.categorySynced === true) return '已同步'
  if (row.categorySynced === false) return '未同步'
  return '未知'
}

function formatTime(value) {
  if (value === null || value === undefined || value === '') return '-'
  const text = String(value).trim()
  if (!text) return '-'
  return text.replace('T', ' ')
}

// ==================== 归属用户头像 ====================
// 与「用户列表」Tab 同一套口径：avatarUrl 相对路径拼基础域名，取不到回落默认头像 / 昵称首字母
function normalizeImageUrl(url) {
  if (!url) return ''
  const trimmed = String(url).trim()
  if (!trimmed) return ''
  if (/^(https?:)?\/\//i.test(trimmed)) return trimmed
  const base = (axios.defaults?.baseURL || '').replace(/\/+$/, '')
  return base + (trimmed.startsWith('/') ? trimmed : '/' + trimmed)
}

function resolveAvatarSrc(row = {}) {
  return normalizeImageUrl(row.avatarUrl) || defaultAvatar
}

function getAvatarInitial(row = {}) {
  const name = row.nickname || row.username || ''
  return name ? name.charAt(0).toUpperCase() : 'U'
}

/** 列内展示名：优先账号（username），缺失回落昵称，再回落 #用户ID */
function ownerName(row = {}) {
  return row.username || row.nickname || `#${row.userId}`
}

/** hover 提示：把 用户ID / 账号 / 昵称 都带上，避免只看到账号时无法对应 */
function ownerTitle(row = {}) {
  const parts = []
  if (row.userId) parts.push(`#${row.userId}`)
  if (row.username) parts.push(row.username)
  if (row.nickname) parts.push(row.nickname)
  return parts.join(' ') || '-'
}

/** 头像加载失败：静默，用昵称首字母兜底 */
function handleAvatarError() {}

// 父级用 v-if 控制挂载，因此切到本 Tab 时组件会重新创建，这里必须主动加载，
// 否则表格一直是空的、要手动点「搜索」才有数据。
onMounted(() => {
  // 用户列表「查看大/小分类」跳转带入的初始筛选：仅在组件新挂载时生效一次，
  // 之后用户在 Tab 内的搜索/重置仍以本地 query 为准，不受 props 残留影响
  if (props.initialUserId !== '' && props.initialUserId !== null && props.initialUserId !== undefined) {
    query.userId = String(props.initialUserId)
  }
  if (props.initialLevel === 1 || props.initialLevel === 2) {
    query.level = props.initialLevel
  }
  load()
})

defineExpose({ load })
</script>

<style lang="scss" scoped>
.category-stats-tab {
  .table-toolbar {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px;
    margin-bottom: 12px;
  }

  .filter-tip {
    margin-bottom: 12px;
    color: #909399;
    font-size: 12px;
    line-height: 1.6;

    strong {
      color: #606266;
    }
  }

  .pagination-container {
    display: flex;
    justify-content: flex-end;
    margin-top: 12px;
  }

  .avatar-name {
    display: flex;
    align-items: center;
    gap: 8px;

    .name {
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
  }
}
</style>
