<template>
  <div class="sync-rule-container">
    <el-card v-if="permissionsReady && canViewRules" class="overview-card" v-loading="overviewLoading">
      <template #header>
        <div class="overview-header">
          <span>自动转存总览</span>
          <div class="overview-actions">
            <el-checkbox v-model="overviewAutoRefresh">自动刷新（30秒）</el-checkbox>
            <el-button :loading="overviewLoading" @click="fetchOverview">刷新</el-button>
          </div>
        </div>
      </template>
      <el-alert v-if="overviewError" :title="overviewError" type="error" :closable="false" show-icon />
      <el-row :gutter="20">
        <el-col v-for="item in overviewItems" :key="item.key" :span="8">
          <div class="overview-item">
            <div class="overview-label">{{ item.label }}</div>
            <div class="overview-value">{{ overviewValue(item.key) }}</div>
          </div>
        </el-col>
      </el-row>
    </el-card>
    <el-card v-if="permissionsReady && (canViewRules || canViewTasks)" class="box-card">
      <template #header>
        <el-tabs v-model="activeTab" class="section-tabs">
          <el-tab-pane v-if="canViewRules" label="商品同步规则" name="rules" />
          <el-tab-pane v-if="canViewTasks" label="商品同步列表" name="current" />
        </el-tabs>
      </template>

      <div v-if="activeTab === 'rules' && canViewRules">
      <!-- 搜索区域 -->
      <div class="toolbar">
        <el-input
          v-model="searchKeyword"
          placeholder="请输入关键词搜索"
          clearable
          style="width: 280px"
          @keyup.enter="handleSearch"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
        </el-input>
        <el-button type="primary" @click="handleSearch">搜索</el-button>
        <el-button @click="handleRefresh">刷新</el-button>
      </div>

      <el-alert v-if="ruleListError" :title="ruleListError" type="error" :closable="false" show-icon />
      <!-- 数据表格 -->
      <el-table :data="ruleList" style="width: 100%" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="80" align="center" />
        <el-table-column prop="userId" label="店铺ID" width="100" align="center" />
        <el-table-column label="店铺" min-width="180" show-overflow-tooltip>
          <template #default="scope">
            <div class="shop-identity">
              <el-avatar :size="32" :src="scope.row.userAvatarUrl || ''">店</el-avatar>
              <span>{{ scope.row.userNickname || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="sourceShopId" label="源店铺ID" width="100" align="center" />

        <el-table-column label="源店铺" min-width="180" show-overflow-tooltip>
          <template #default="scope">
            <div class="shop-identity">
              <el-avatar :size="32" :src="scope.row.sourceShopAvatarUrl || ''">店</el-avatar>
              <span>{{ scope.row.sourceShopName || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="上新自动同步" width="120" align="center">
          <template #default="scope">
            <el-tag :type="scope.row.enableNewProductSync ? 'success' : 'info'" size="small">
              {{ scope.row.enableNewProductSync ? '开启' : '关闭' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="下架自动删除" width="120" align="center">
          <template #default="scope">
            <el-tag :type="scope.row.enableDeleteSync ? 'success' : 'info'" size="small">
              {{ scope.row.enableDeleteSync ? '开启' : '关闭' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="自动更新" width="100" align="center">
          <template #default="scope">
            <el-tag :type="scope.row.enableAutoUpdate ? 'success' : 'info'" size="small">
              {{ scope.row.enableAutoUpdate ? '开启' : '关闭' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="同步状态" width="100" align="center">
          <template #default="scope">
            <el-tag :type="scope.row.syncStatus === 1 ? 'success' : 'danger'" size="small">
              {{ scope.row.syncStatus === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="pendingSyncCount" label="待同步" width="100" align="center">
          <template #default="scope">{{ pendingValue(scope.row) }}</template>
        </el-table-column>
        <el-table-column prop="successSyncCount" label="已同步" width="100" align="center" />
        <el-table-column prop="failedSyncCount" label="同步失败" width="100" align="center" />
        <el-table-column prop="lastSyncTime" label="最后同步时间" width="170" align="center" />
        <el-table-column prop="createTime" label="创建时间" width="170" align="center" />
        <el-table-column label="操作" width="100" align="center" fixed="right">
          <template #default="scope">
            <el-button type="primary" link @click="handleViewStats(scope.row)">
              查看
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div class="pagination-container">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          :pager-count="5"
          background
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
      </div>
      <SyncRuleItems v-else-if="activeTab === 'current' && canViewTasks" />
    </el-card>
    <el-empty v-else-if="permissionsReady" description="暂无自动转存查看权限" />
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, onActivated, onDeactivated, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { getSyncRuleList, getSyncRuleOverview, getCurrentAdminPermissions } from '@/api'
import SyncRuleItems from './items.vue'

const router = useRouter()
const route = useRoute()
const requestedTab = ['rules', 'current'].includes(route.query.tab) ? route.query.tab : 'rules'
const activeTab = ref(requestedTab)
const permissionCodes = ref(null)
const permissionsReady = ref(false)
const canViewRules = computed(() => permissionCodes.value === null || permissionCodes.value.includes('sync:rules'))
const canViewTasks = computed(() => permissionCodes.value === null || permissionCodes.value.includes('sync:tasks'))
const allowedTab = tab => {
  if (tab === 'rules' && canViewRules.value) return tab
  if (tab === 'current' && canViewTasks.value) return tab
  return canViewRules.value ? 'rules' : canViewTasks.value ? 'current' : ''
}

// 搜索关键词
const searchKeyword = ref('')

// 分页参数
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)
const loading = ref(false)
const ruleList = ref([])
const overviewLoading = ref(false)
const overview = ref(null)
const overviewError = ref('')
const ruleListError = ref('')
const pendingValue = stats => {
  if (!stats) return '—'
  return stats.pendingSyncCount == null ? '—' : Number(stats.pendingSyncCount).toLocaleString()
}
const overviewValue = key => {
  if (key === 'pendingSyncCount') return pendingValue(overview.value)
  const value = overview.value?.[key]
  return value == null ? '—' : Number(value).toLocaleString()
}
const overviewItems = [
  { key: 'pendingSyncCount', label: '总待同步' },
  { key: 'successSyncCount', label: '已同步' },
  { key: 'failedSyncCount', label: '同步失败' }
]

const overviewAutoRefresh = ref(true)
let ruleTimer = null
let overviewTimer = null
let overviewDisposed = false
let overviewActive = true
const configureOverviewPolling = () => {
  if (overviewTimer !== null) clearInterval(overviewTimer)
  overviewTimer = !overviewDisposed && overviewActive && overviewAutoRefresh.value && permissionsReady.value && canViewRules.value
    ? setInterval(fetchOverview, 30000) : null
}
const configureRulePolling = () => {
  if (ruleTimer !== null) clearInterval(ruleTimer)
  ruleTimer = !overviewDisposed && overviewActive && permissionsReady.value && canViewRules.value && activeTab.value === 'rules'
    ? setInterval(fetchRuleList, 30000) : null
}
watch(overviewAutoRefresh, configureOverviewPolling)
onDeactivated(() => { overviewActive = false; configureOverviewPolling(); configureRulePolling() })
onActivated(() => {
  overviewActive = true
  configureOverviewPolling()
  configureRulePolling()
  if (permissionsReady.value && canViewRules.value) fetchOverview()
})
onUnmounted(() => { overviewDisposed = true; if (overviewTimer !== null) clearInterval(overviewTimer); if (ruleTimer !== null) clearInterval(ruleTimer) })

const fetchOverview = async () => {
  if (overviewLoading.value) return
  overviewLoading.value = true
  try {
    const res = await getSyncRuleOverview()
    if (res.data?.code !== 200 || !res.data.data) throw new Error(res.data?.message || '获取自动转存总览失败')
    overview.value = res.data.data
    overviewError.value = ''
  } catch (error) {
    overviewError.value = error.response?.data?.message || error.message || '获取自动转存总览失败'
    console.error('获取自动转存总览失败:', error)
  } finally {
    overviewLoading.value = false
  }
}

// 获取列表数据
const fetchRuleList = async () => {
  if (loading.value) return
  loading.value = true
  try {
    const params = {
      page: currentPage.value,
      size: pageSize.value
    }
    if (searchKeyword.value) params.keyword = searchKeyword.value

    const res = await getSyncRuleList(params)
    if (res.data && res.data.code === 200) {
      ruleList.value = res.data.data.items || []
      total.value = parseInt(res.data.data.total) || 0
      ruleListError.value = ''
    } else {
      throw new Error(res.data?.message || '获取同步规则列表失败')
    }
  } catch (error) {
    ruleListError.value = error.response?.data?.message || error.message || '获取同步规则列表失败'
    console.error('获取同步规则列表失败:', error)
  } finally {
    loading.value = false
  }
}

// 搜索
const handleSearch = () => {
  currentPage.value = 1
  fetchRuleList()
}

// 刷新
const handleRefresh = () => {
  fetchRuleList()
}

// 跳转统计详情
const handleViewStats = (row) => {
  router.push({ path: '/sync-rule/dashboard', query: { id: row.id } })
}

// 分页变化
const handleCurrentChange = (newPage) => {
  currentPage.value = newPage
  fetchRuleList()
}

const handleSizeChange = (newSize) => {
  pageSize.value = newSize
  currentPage.value = 1
  fetchRuleList()
}

// 初始加载
watch(activeTab, tab => {
  configureRulePolling()
  if (permissionsReady.value && tab === 'rules' && canViewRules.value) fetchRuleList()
})
watch(() => route.query.tab, tab => {
  if (permissionsReady.value) activeTab.value = allowedTab(tab || 'rules')
})

onMounted(async () => {
  try {
    const response = await getCurrentAdminPermissions()
    permissionCodes.value = response?.data?.data?.permissionCodes || []
  } catch (error) {
    console.error('读取自动转存菜单权限失败:', error)
  }
  if (overviewDisposed) return
  activeTab.value = allowedTab(activeTab.value)
  permissionsReady.value = true
  configureOverviewPolling()
  configureRulePolling()
  if (overviewActive && canViewRules.value) {
    fetchOverview()
    if (activeTab.value === 'rules') fetchRuleList()
  }
})
</script>

<style lang="scss" scoped>
.sync-rule-container {
  padding: 20px;

  .overview-header { display: flex; align-items: center; justify-content: space-between; }
  .overview-actions { display: flex; align-items: center; gap: 12px; }
  .overview-card { margin-bottom: 20px; }
  .overview-item { padding: 20px; background: #f5f7fa; border-radius: 8px; }
  .overview-label { color: #909399; margin-bottom: 8px; }
  .overview-value { color: #303133; font-size: 26px; font-weight: bold; }

  .section-tabs :deep(.el-tabs__header) { margin-bottom: 0; }

  .shop-identity { display: flex; align-items: center; gap: 8px; }

  .toolbar {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-bottom: 16px;
  }

  .pagination-container {
    display: flex;
    justify-content: flex-end;
    margin-top: 20px;
  }
}
</style>
