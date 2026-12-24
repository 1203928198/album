<template>
  <div class="sync-detail-container">
    <!-- 面包屑 -->
    <div class="breadcrumb-bar">
      <el-button link type="primary" @click="goBack">
        <el-icon><ArrowLeft /></el-icon> 返回规则列表
      </el-button>
    </div>

    <!-- 规则详细信息 -->
    <el-card shadow="hover" class="info-card" v-loading="infoLoading">
      <template #header>
        <div class="card-header">
          <span>规则详情</span>
          <span class="rule-id" v-if="ruleDetail.id">规则ID：{{ ruleDetail.id }}</span>
        </div>
      </template>
      <el-descriptions :column="2" border>
          <el-descriptions-item label="店铺ID">{{ ruleDetail.userId }}</el-descriptions-item>
          <el-descriptions-item label="店铺"><div class="shop-identity"><el-avatar :size="32" :src="ruleDetail.userAvatarUrl || ''">店</el-avatar><span>{{ ruleDetail.userNickname || '-' }}</span></div></el-descriptions-item>
          <el-descriptions-item label="源店铺ID">{{ ruleDetail.sourceShopId }}</el-descriptions-item>
          <el-descriptions-item label="源店铺"><div class="shop-identity"><el-avatar :size="32" :src="ruleDetail.sourceShopAvatarUrl || ''">店</el-avatar><span>{{ ruleDetail.sourceShopName || '-' }}</span></div></el-descriptions-item>
          <el-descriptions-item label="上新自动同步">
            <el-tag :type="ruleDetail.enableNewProductSync ? 'success' : 'info'" size="small">
              {{ ruleDetail.enableNewProductSync ? '开启' : '关闭' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="下架自动删除">
            <el-tag :type="ruleDetail.enableDeleteSync ? 'success' : 'info'" size="small">
              {{ ruleDetail.enableDeleteSync ? '开启' : '关闭' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="自动更新">
            <el-tag :type="ruleDetail.enableAutoUpdate ? 'success' : 'info'" size="small">
              {{ ruleDetail.enableAutoUpdate ? '开启' : '关闭' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="同步状态">
            <el-tag :type="ruleDetail.syncStatus === 1 ? 'success' : 'danger'" size="small">
              {{ ruleDetail.syncStatus === 1 ? '启用' : '停用' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ ruleDetail.createTime || '-' }}</el-descriptions-item>
          <el-descriptions-item label="最后同步时间">{{ ruleDetail.lastSyncTime || '-' }}</el-descriptions-item>
        </el-descriptions>
    </el-card>

    <!-- 同步数量统计 -->
    <el-card shadow="hover" class="stats-card" v-loading="statsLoading">
      <template #header>
        <div class="card-header">
          <span>同步数量统计</span>
          <el-button @click="fetchStats" :loading="statsLoading" size="small">刷新</el-button>
        </div>
      </template>
      <el-row :gutter="20">
        <el-col :span="8" v-for="item in statItems" :key="item.key">
          <div class="stat-item" :class="item.className">
            <div class="stat-icon"><el-icon><component :is="item.icon" /></el-icon></div>
            <div class="stat-info">
              <div class="stat-label">{{ item.label }}</div>
              <div class="stat-value">{{ formatNumber(stats[item.key]) }}</div>
            </div>
          </div>
        </el-col>
      </el-row>
      <div class="success-rate-bar">
        <div class="rate-label">同步成功率 <span class="rate-value">{{ successRate }}%</span></div>
        <el-progress :percentage="successRate" :color="successRateColor" :stroke-width="16" />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getSyncRuleDetail, getSyncRuleStats } from '@/api'
import { ArrowLeft, Clock, CircleCheck, CircleClose } from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()

const ruleId = computed(() => route.query.id)
const infoLoading = ref(true)
const statsLoading = ref(false)

// 规则详情
const ruleDetail = reactive({
  id: '',
  userId: '',
  userNickname: '',
  userAvatarUrl: '',
  sourceShopAvatarUrl: '',
  sourceShopId: '',
  sourceShopName: '',
  enableNewProductSync: 0,
  enableDeleteSync: 0,
  enableAutoUpdate: 0,
  syncStatus: 1,
  lastSyncTime: '',
  createTime: ''
})

const stats = reactive({ pendingSyncCount: 0, successSyncCount: 0, failedSyncCount: 0 })
const statItems = [
  { key: 'pendingSyncCount', label: '待同步商品数量', className: 'pending', icon: Clock },
  { key: 'successSyncCount', label: '同步成功数量', className: 'success', icon: CircleCheck },
  { key: 'failedSyncCount', label: '同步失败数量', className: 'failed', icon: CircleClose }
]
const successRate = computed(() => {
  const success = Number(stats.successSyncCount) || 0
  const failed = Number(stats.failedSyncCount) || 0
  return success + failed ? Number((success * 100 / (success + failed)).toFixed(1)) : 0
})
const successRateColor = computed(() => successRate.value >= 90 ? '#67c23a' : successRate.value >= 70 ? '#e6a23c' : '#f56c6c')

const formatNumber = (num) => {
  if (num === null || num === undefined) return 0
  return Number(num).toLocaleString()
}

// 获取基本信息
const fetchInfo = async () => {
  if (!ruleId.value) return
  infoLoading.value = true
  try {
    const res = await getSyncRuleDetail(ruleId.value)
    if (res.data && res.data.code === 200) {
      const data = res.data.data
      Object.assign(ruleDetail, {
        id: data.id,
        userId: data.userId,
        userNickname: data.userNickname || '',
        userAvatarUrl: data.userAvatarUrl || '',
        sourceShopAvatarUrl: data.sourceShopAvatarUrl || '',
        sourceShopId: data.sourceShopId || '',
        sourceShopName: data.sourceShopName || '',
        enableNewProductSync: data.enableNewProductSync,
        enableDeleteSync: data.enableDeleteSync,
        enableAutoUpdate: data.enableAutoUpdate,
        syncStatus: data.syncStatus,
        lastSyncTime: data.lastSyncTime || '',
        createTime: data.createTime || ''
      })
    }
  } catch (error) {
    console.error('获取规则基本信息失败:', error)
  } finally {
    infoLoading.value = false
  }
}

// 获取同步统计
const fetchStats = async () => {
  if (!ruleId.value) return
  statsLoading.value = true
  try {
    const res = await getSyncRuleStats(ruleId.value)
    if (res.data && res.data.code === 200) {
      const data = res.data.data
      stats.pendingSyncCount = data.pendingSyncCount ?? 0
      stats.successSyncCount = data.successSyncCount ?? 0
      stats.failedSyncCount = data.failedSyncCount ?? 0
    }
  } catch (error) {
    console.error('获取同步统计失败:', error)
  } finally {
    statsLoading.value = false
  }
}

const goBack = () => {
  router.push('/sync-rule')
}

onMounted(() => {
  fetchInfo()
  fetchStats()
})

watch(ruleId, (newId) => {
  if (newId) {
    fetchInfo()
    fetchStats()
  }
})
</script>

<style lang="scss" scoped>
.sync-detail-container {
  padding: 20px;
  .shop-identity { display: flex; align-items: center; gap: 8px; }

  .breadcrumb-bar {
    margin-bottom: 16px;
  }

  .info-card {
    margin-bottom: 20px;

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;

      .rule-id {
        font-size: 13px;
        color: #909399;
      }
    }
  }

  .stats-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .stat-item {
      display: flex;
      align-items: center;
      gap: 16px;
      padding: 24px;
      border-radius: 8px;
      background: #f5f7fa;

      &.pending { border-left: 4px solid #e6a23c; }
      &.success { border-left: 4px solid #67c23a; }
      &.failed { border-left: 4px solid #f56c6c; }

      .stat-icon {
        width: 48px;
        height: 48px;
        border-radius: 10px;
        display: flex;
        align-items: center;
        justify-content: center;
        font-size: 24px;
        flex-shrink: 0;
      }

      &.pending .stat-icon { background: #fdf6ec; color: #e6a23c; }
      &.success .stat-icon { background: #f0f9eb; color: #67c23a; }
      &.failed .stat-icon { background: #fef0f0; color: #f56c6c; }

      .stat-info {
        flex: 1;
      }

      .stat-label {
        font-size: 14px;
        color: #909399;
        margin-bottom: 6px;
      }

      .stat-value {
        font-size: 26px;
        font-weight: bold;
        color: #303133;
      }
    }
  }

  .success-rate-bar {
    margin-top: 28px;
    padding: 0 4px;

    .rate-label {
      font-size: 14px;
      color: #606266;
      margin-bottom: 10px;

      .rate-value {
        font-size: 18px;
        font-weight: bold;
        margin-left: 8px;
        color: #303133;
      }
    }
  }
}
</style>
