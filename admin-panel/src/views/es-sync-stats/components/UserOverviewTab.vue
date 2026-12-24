<template>
  <div class="user-overview-tab">
    <div class="table-toolbar">
      <el-input
        v-model="query.keyword"
        placeholder="用户ID/账号/昵称/手机"
        clearable
        style="width: 240px"
        @clear="search"
        @keyup.enter="search"
      />
      <el-select v-model="query.status" placeholder="同步状态" style="width: 140px" @change="search">
        <el-option label="全部" value="all" />
        <el-option label="有同步失败" value="failed" />
        <el-option label="有未同步" value="pending" />
        <el-option label="部分同步" value="partial" />
        <el-option label="全部已同步" value="synced" />
      </el-select>
      <el-button type="primary" @click="search">搜索</el-button>
      <el-button @click="reset">重置</el-button>
    </div>

    <el-table :data="rows" border v-loading="loading">
      <el-table-column prop="userId" label="用户ID" width="100" fixed="left" />
      <el-table-column label="账号" min-width="160">
        <template #default="{ row }">
          <div class="avatar-name">
            <el-avatar :size="24" :src="resolveAvatarSrc(row)" @error="handleAvatarError">
              {{ getAvatarInitial(row) }}
            </el-avatar>
            <span class="name" :title="row.username || '-'">{{ row.username || '-' }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="nickname" label="昵称" min-width="120" show-overflow-tooltip />
      <el-table-column prop="phone" label="手机" min-width="130" />
      <el-table-column label="今日上新" width="110" align="right">
        <template #default="{ row }">{{ formatFallbackNumber(row.newToday) }}</template>
      </el-table-column>
      <el-table-column label="一共" width="110" align="right">
        <template #default="{ row }">{{ formatNumber(row.totalProducts) }}</template>
      </el-table-column>
      <el-table-column label="我的关注" width="110" align="right">
        <template #default="{ row }">{{ formatNumber(row.followingCount) }}</template>
      </el-table-column>
      <el-table-column label="我的粉丝" width="110" align="right">
        <template #default="{ row }">{{ formatFallbackNumber(row.fansCount) }}</template>
      </el-table-column>
      <el-table-column label="人气统计" width="120" align="right">
        <template #default="{ row }">{{ formatNumber(row.popularity) }}</template>
      </el-table-column>
      <el-table-column label="已同步" width="110" align="right">
        <template #default="{ row }"><span class="ok">{{ formatEsNumber(row.syncedProducts) }}</span></template>
      </el-table-column>
      <el-table-column label="未同步" width="110" align="right">
        <template #default="{ row }"><span class="warn">{{ formatEsNumber(row.pendingProducts) }}</span></template>
      </el-table-column>
      <el-table-column label="同步失败" width="110" align="right">
        <template #default="{ row }">
          <span :class="{ danger: row.failedProducts > 0 }">{{ formatFailedNumber(row.failedProducts) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110" fixed="right">
        <template #default="{ row }">
          <el-tag :type="getStatusType(row.status)">{{ getStatusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无数据" :image-size="90" />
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
import axios from '@/utils/request'
import defaultAvatar from '@/assets/默认头像.svg'
import { getEsSyncStatsUsersOverview } from '@/api'

const props = defineProps({
  esOk: { type: Boolean, default: true }
})

const loading = ref(false)
const rows = ref([])
const total = ref(0)
/** 失败商品取数触到后端 5000 上限时为 true：此时失败数只是下界，显示 `≥` */
const failedTruncated = ref(false)
const query = reactive({ page: 1, size: 20, keyword: '', status: 'all' })

let requestId = 0

async function load() {
  const currentId = ++requestId
  loading.value = true
  try {
    const res = await getEsSyncStatsUsersOverview({
      page: query.page,
      size: query.size,
      keyword: query.keyword || undefined,
      status: query.status || 'all'
    })
    if (currentId !== requestId) return
    const data = unwrapPageData(res)
    rows.value = data.records || data.items || data.list || []
    total.value = getPageTotal(data, rows.value)
    failedTruncated.value = data.failedTruncated === true
  } catch (error) {
    if (currentId === requestId) {
      ElMessage.error(error.message || '加载用户经营总览失败')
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
  query.keyword = ''
  query.status = 'all'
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

function getStatusType(status) {
  if (!props.esOk) return 'info'
  if (status === 'success' || status === 'synced') return 'success'
  if (status === 'partial') return 'primary'
  if (status === 'failed') return 'danger'
  if (status === 'none') return 'info'
  return 'warning'
}

function getStatusText(status) {
  if (!props.esOk) return 'ES 不可用'
  if (status === 'success' || status === 'synced') return '已同步'
  if (status === 'partial') return '部分同步'
  if (status === 'failed') return '同步失败'
  if (status === 'none') return '无商品'
  return '未同步'
}

function formatNumber(value) {
  if (value === null || value === undefined || value === '') return 0
  const num = Number(value)
  if (Number.isNaN(num)) return 0
  return num.toLocaleString('en-US')
}

/**
 * 今日上新 / 我的粉丝：优先取搜索引擎预聚合值，未命中时改读数据库。
 * 两条来源都拿不到时后端返回 null（不是 0），这里必须显示 `-`，避免把「取不到」误读成「真的是 0」。
 */
function formatFallbackNumber(value) {
  if (value === null || value === undefined || value === '') return '-'
  return formatNumber(value)
}

/** 纯搜索引擎来源（已同步 / 未同步）：一律显示真实数值（含 0），ES 不可用由页面顶部告警条提示 */
function formatEsNumber(value) {
  return formatNumber(value)
}

/** 同步失败：触到 5000 取数上限时显示 `≥`，避免失败规模被静默少算 */
function formatFailedNumber(value) {
  const text = formatNumber(value)
  return failedTruncated.value ? `≥${text}` : text
}

// ==================== 用户头像 ====================
// 后端 avatarUrl 已是可访问地址（avatar_doc_id / avatar_url 由后端解析好）；
// 仍为相对路径时拼接基础域名，取不到时回落默认头像，加载失败再回落昵称首字母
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

/** 头像加载失败：静默，用昵称首字母兜底 */
function handleAvatarError() {}

// 父级用 v-if 控制挂载，切到本 Tab 时组件会重新创建，这里主动加载，
// 避免出现「切过去表格空白、要手点搜索」的问题。
onMounted(load)

defineExpose({ load })
</script>

<style lang="scss" scoped>
.user-overview-tab {
  .table-toolbar {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px;
    margin-bottom: 12px;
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

  .ok {
    color: #67c23a;
  }

  .warn {
    color: #e6a23c;
  }

  .danger {
    color: #f56c6c;
  }
}
</style>
