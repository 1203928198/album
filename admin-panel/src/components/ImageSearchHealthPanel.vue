<template>
  <el-card v-loading="loading" shadow="never" class="health-panel">
    <template #header>
      <div class="panel-header">
        <div>
          <div class="panel-title">搜图健康监控</div>
          <div class="panel-subtitle">独立探测 Python 搜图服务及其依赖，不以 Worker 心跳代替 API 状态</div>
        </div>
        <div class="panel-actions">
          <el-select
            v-model="selectedServiceId"
            placeholder="选择搜图服务"
            style="width: 220px"
            @change="loadHealth"
          >
            <el-option
              v-for="service in services"
              :key="service.id"
              :label="serviceLabel(service)"
              :value="service.id"
            />
          </el-select>
          <el-button :loading="loading" @click="loadHealth">刷新</el-button>
        </div>
      </div>
    </template>

    <div class="api-title-row">
      <div>
        <div class="api-title">Python API</div>
        <div class="panel-subtitle">当前搜图中间件运行状态</div>
      </div>
      <el-tag :type="statusTagType">{{ statusText }}</el-tag>
    </div>

    <el-descriptions :column="3" border size="small" class="health-descriptions">
      <el-descriptions-item label="所在 IP">{{ health.nodeIp || '-' }}</el-descriptions-item>
      <el-descriptions-item label="最近心跳">{{ formatDateTime(health.lastHeartbeatTime) }}</el-descriptions-item>
      <el-descriptions-item label="API 版本">{{ health.version || '-' }}</el-descriptions-item>
      <el-descriptions-item label="启动时间">{{ formatDateTime(health.startedAt) }}</el-descriptions-item>
      <el-descriptions-item label="运行时长">{{ health.startedAt ? formatDuration(health.uptimeSeconds) : '-' }}</el-descriptions-item>
      <el-descriptions-item label="健康响应">{{ formatMilliseconds(health.responseTimeMs) }}</el-descriptions-item>
      <el-descriptions-item label="依赖状态">
        MySQL {{ dependencyText(health.mysqlOk) }} / Qdrant {{ dependencyText(health.qdrantOk) }}
      </el-descriptions-item>
      <el-descriptions-item label="API并发/排队">
        {{ health.admission.active || 0 }} / {{ health.admission.waiting || 0 }}
        （上限 {{ health.admission.concurrency || 0 }}）
      </el-descriptions-item>
      <el-descriptions-item label="查询缓存">
        命中 {{ health.queryCache.hits || 0 }} / 未命中 {{ health.queryCache.misses || 0 }}
      </el-descriptions-item>
      <el-descriptions-item label="模型保温">
        {{ health.keepWarm.enabled ? (health.keepWarm.running ? '运行中' : '已停止') : '未启用' }}
      </el-descriptions-item>
    </el-descriptions>

    <el-alert
      v-if="health.error"
      :title="health.error"
      type="error"
      :closable="false"
      show-icon
      class="health-error"
    />
  </el-card>
</template>

<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { getImageSearchServiceList, getImageSearchServiceStatus } from '@/api'

const loading = ref(false)
const services = ref([])
const selectedServiceId = ref(null)
const health = reactive({
  ok: false,
  status: 'unknown',
  nodeIp: '',
  lastHeartbeatTime: '',
  version: '',
  startedAt: '',
  uptimeSeconds: 0,
  mysqlOk: null,
  qdrantOk: null,
  responseTimeMs: 0,
  admission: {},
  queryCache: {},
  keepWarm: {},
  error: ''
})

const statusText = computed(() => health.ok && health.status === 'active' ? '运行中' : '异常')
const statusTagType = computed(() => health.ok && health.status === 'active' ? 'success' : 'danger')
let refreshTimer = null
let requestInFlight = false

function serviceLabel(service = {}) {
  const name = service.serviceName || service.name || service.serviceCode
  return name ? `${name}（ID: ${service.id}）` : `搜图服务（ID: ${service.id}）`
}

function dependencyText(value) {
  if (value === true) return '正常'
  if (value === false) return '异常'
  return '未知'
}

function formatDateTime(value) {
  return value ? String(value).replace('T', ' ').replace(/\+00:00$/, '') : '-'
}

function formatDuration(seconds) {
  const value = Math.max(0, Number(seconds) || 0)
  const days = Math.floor(value / 86400)
  const hours = Math.floor((value % 86400) / 3600)
  const minutes = Math.floor((value % 3600) / 60)
  if (days) return `${days}天${hours}小时`
  if (hours) return `${hours}小时${minutes}分`
  return `${minutes}分钟`
}

function formatMilliseconds(value) {
  const number = Number(value)
  return Number.isFinite(number) && number > 0 ? `${Math.round(number)} ms` : '-'
}

async function loadServices() {
  const response = await getImageSearchServiceList()
  const rows = response && response.data && response.data.data
  services.value = Array.isArray(rows) ? rows : []
  if (!selectedServiceId.value && services.value.length) {
    selectedServiceId.value = services.value[0].id
  }
}

async function loadHealth(options = {}) {
  if (!selectedServiceId.value || requestInFlight) return
  requestInFlight = true
  if (!options.silent) loading.value = true
  try {
    const response = await getImageSearchServiceStatus(selectedServiceId.value)
    const data = response && response.data && response.data.data || {}
    let body = {}
    if (typeof data.body === 'string' && data.body.trim()) {
      try {
        body = JSON.parse(data.body)
      } catch {
        body = {}
      }
    }
    const ok = data.ok === true
    health.ok = ok
    health.status = data.apiStatus || body.status || (ok ? 'active' : 'error')
    health.nodeIp = data.apiNodeIp || body.node_ip || ''
    health.lastHeartbeatTime = data.lastHeartbeatTime || body.last_heartbeat_time || ''
    health.version = data.apiVersion || body.version || ''
    health.startedAt = data.startedAt || body.started_at || ''
    health.uptimeSeconds = Number(data.uptimeSeconds ?? body.uptime_seconds ?? 0)
    health.mysqlOk = data.mysqlOk ?? body.mysql_ok ?? null
    health.qdrantOk = data.qdrantOk ?? body.qdrant_ok ?? null
    health.responseTimeMs = Number(data.responseTimeMs || 0)
    health.admission = data.admission || body.admission || {}
    health.queryCache = ((data.queryRegions || body.query_regions || {}).cache) || {}
    health.keepWarm = data.keepWarm || body.keep_warm || {}
    health.error = ok ? '' : (data.error || 'Python API 健康检查未通过')
  } catch (error) {
    health.ok = false
    health.status = 'error'
    health.error = error.message || '获取 Python API 状态失败'
  } finally {
    requestInFlight = false
    loading.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    await loadServices()
    await loadHealth({ silent: true })
  } catch (error) {
    health.error = error.message || '加载搜图服务失败'
  } finally {
    loading.value = false
  }
  refreshTimer = window.setInterval(() => loadHealth({ silent: true }), 15000)
})

onUnmounted(() => {
  if (refreshTimer) window.clearInterval(refreshTimer)
})
</script>

<style scoped lang="scss">
.health-panel {
  .panel-header,
  .api-title-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
  }

  .panel-title,
  .api-title {
    color: #303133;
    font-size: 18px;
    font-weight: 600;
  }

  .api-title {
    font-size: 16px;
  }

  .panel-subtitle {
    margin-top: 5px;
    color: #909399;
    font-size: 13px;
  }

  .panel-actions {
    display: flex;
    align-items: center;
    gap: 10px;
  }

  .api-title-row {
    padding-bottom: 16px;
  }

  .health-descriptions {
    width: 100%;
  }

  .health-error {
    margin-top: 16px;
  }
}
</style>
