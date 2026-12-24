<template>
  <div class="worker-stats-page">
    <el-card>
      <template #header>
        <div class="card-header">
          <div>
            <div class="title">Worker 同步统计</div>
            <div class="subtitle">主节点与副本节点独立统计，不再根据共享队列差额估算</div>
          </div>
          <div class="header-actions">
            <el-select
              v-model="selectedServiceId"
              placeholder="选择搜图服务"
              style="width: 220px"
              @change="loadAllStats"
            >
              <el-option
                v-for="service in services"
                :key="service.id"
                :label="serviceLabel(service)"
                :value="service.id"
              />
            </el-select>
            <el-button :loading="loading || apiStatusLoading || historyLoading" @click="loadAllStats">刷新</el-button>
          </div>
        </div>
      </template>

      <el-row :gutter="12" class="summary-row">
        <el-col :span="6"><div class="summary-card"><span>节点总数</span><strong>{{ summary.total }}</strong></div></el-col>
        <el-col :span="6"><div class="summary-card success"><span>运行节点</span><strong>{{ summary.active }}</strong></div></el-col>
        <el-col :span="6"><div class="summary-card"><span>任务/小时</span><strong>{{ formatNumber(summary.processedPerHour) }}</strong></div></el-col>
        <el-col :span="6"><div class="summary-card"><span>唯一向量/小时</span><strong>{{ formatNumber(summary.vectorsPerHour) }}</strong></div></el-col>
      </el-row>

      <el-alert
        type="info"
        :closable="false"
        show-icon
        class="metric-definition"
        :title="rateWindowTitle"
        description="顶部只汇总运行中的节点，已暂停和心跳超时节点不计入速度。任务是 Worker 成功完成的一条图片同步任务（失败另行统计），不是商品数；唯一向量是去重后实际完成并写入 Qdrant 的向量数，相同内容复用已有向量不会重复计数。下方每小时历史才按自然小时统计。"
      />

      <el-alert
        v-if="summary.stale > 0"
        :title="`${summary.stale} 个节点心跳超时，请检查容器或网络`"
        type="warning"
        show-icon
        :closable="false"
        class="warning"
      />

      <el-card v-loading="apiStatusLoading" shadow="never" class="api-status-card">
        <template #header>
          <div class="api-status-header">
            <div>
              <div class="api-status-title">Python API</div>
              <div class="subtitle">独立探测当前搜图中间件，不以 Worker 心跳代替 API 状态</div>
            </div>
            <el-tag :type="pythonApiTagType">{{ pythonApiStatusText }}</el-tag>
          </div>
        </template>
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="所在 IP">{{ pythonApi.nodeIp || '-' }}</el-descriptions-item>
          <el-descriptions-item label="最近心跳">{{ formatDateTime(pythonApi.lastHeartbeatTime) }}</el-descriptions-item>
          <el-descriptions-item label="API 版本">{{ pythonApi.version || '-' }}</el-descriptions-item>
          <el-descriptions-item label="启动时间">{{ formatDateTime(pythonApi.startedAt) }}</el-descriptions-item>
          <el-descriptions-item label="运行时长">{{ pythonApi.startedAt ? formatDuration(pythonApi.uptimeSeconds) : '-' }}</el-descriptions-item>
          <el-descriptions-item label="健康响应">{{ formatMilliseconds(pythonApi.responseTimeMs) }}</el-descriptions-item>
          <el-descriptions-item label="依赖状态">
            MySQL {{ dependencyText(pythonApi.mysqlOk) }} / Qdrant {{ dependencyText(pythonApi.qdrantOk) }}
          </el-descriptions-item>
          <el-descriptions-item label="API并发/排队">
            {{ pythonApi.admission.active || 0 }} / {{ pythonApi.admission.waiting || 0 }}
            （上限 {{ pythonApi.admission.concurrency || 0 }}）
          </el-descriptions-item>
          <el-descriptions-item label="查询缓存">
            命中 {{ pythonApi.queryCache.hits || 0 }} / 未命中 {{ pythonApi.queryCache.misses || 0 }}
          </el-descriptions-item>
          <el-descriptions-item label="模型保温">
            {{ pythonApi.keepWarm.enabled ? (pythonApi.keepWarm.running ? '运行中' : '已停止') : '未启用' }}
          </el-descriptions-item>
        </el-descriptions>
        <el-alert
          v-if="pythonApi.error"
          :title="pythonApi.error"
          type="error"
          :closable="false"
          show-icon
          class="api-status-error"
        />
      </el-card>

      <el-table v-loading="loading" :data="workers" border empty-text="暂无 Worker 上报数据">
        <el-table-column type="expand" width="45">
          <template #default="{ row }">
            <div class="runtime-detail">
              <div class="detail-title">最近 256 次阶段耗时 P95</div>
              <el-descriptions :column="5" border size="small">
                <el-descriptions-item label="图片下载">{{ formatMilliseconds(row.downloadP95Ms) }}</el-descriptions-item>
                <el-descriptions-item label="图片解码">{{ formatMilliseconds(row.decodeP95Ms) }}</el-descriptions-item>
                <el-descriptions-item label="模型推理">{{ formatMilliseconds(row.embeddingP95Ms) }}</el-descriptions-item>
                <el-descriptions-item label="Qdrant写入">{{ formatMilliseconds(row.qdrantP95Ms) }}</el-descriptions-item>
                <el-descriptions-item label="MySQL收尾">{{ formatMilliseconds(row.mysqlFinalizeP95Ms) }}</el-descriptions-item>
              </el-descriptions>
              <div class="detail-title failure-title">本次启动失败分类</div>
              <el-descriptions :column="7" border size="small">
                <el-descriptions-item label="下载">{{ row.failureDownloadTotal || 0 }}</el-descriptions-item>
                <el-descriptions-item label="解码">{{ row.failureDecodeTotal || 0 }}</el-descriptions-item>
                <el-descriptions-item label="模型">{{ row.failureEmbeddingTotal || 0 }}</el-descriptions-item>
                <el-descriptions-item label="Qdrant">{{ row.failureQdrantTotal || 0 }}</el-descriptions-item>
                <el-descriptions-item label="MySQL">{{ row.failureMysqlFinalizeTotal || 0 }}</el-descriptions-item>
                <el-descriptions-item label="租约">{{ row.failureLeaseTotal || 0 }}</el-descriptions-item>
                <el-descriptions-item label="其他">{{ row.failureOtherTotal || 0 }}</el-descriptions-item>
              </el-descriptions>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="workerNodeId" label="节点" min-width="150" />
        <el-table-column label="IP" min-width="145">
          <template #default="{ row }">{{ row.workerNodeIp || '-' }}</template>
        </el-table-column>
        <el-table-column label="角色" width="100">
          <template #default="{ row }">{{ roleText(row.workerRole) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)">
              {{ statusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="任务/小时" min-width="120" align="right">
          <template #default="{ row }">{{ formatNumber(row.processedPerHour) }}</template>
        </el-table-column>
        <el-table-column label="唯一向量/小时" min-width="135" align="right">
          <template #default="{ row }">{{ formatNumber(row.vectorsPerHour) }}</template>
        </el-table-column>
        <el-table-column label="本次启动累计任务" min-width="145" align="right">
          <template #default="{ row }">{{ formatNumber(row.processedTotal) }}</template>
        </el-table-column>
        <el-table-column label="本次启动累计向量" min-width="145" align="right">
          <template #default="{ row }">{{ formatNumber(row.vectorCompletedTotal) }}</template>
        </el-table-column>
        <el-table-column label="失败/循环错误" width="125" align="center">
          <template #default="{ row }">{{ row.failureTotal || 0 }} / {{ row.loopErrorTotal || 0 }}</template>
        </el-table-column>
        <el-table-column label="批次/并发" width="115" align="center">
          <template #default="{ row }">{{ row.syncBatchSize || 0 }} / {{ row.imageDownloadConcurrency || 0 }}</template>
        </el-table-column>
        <el-table-column label="运行时长" width="120">
          <template #default="{ row }">{{ formatDuration(row.uptimeSeconds) }}</template>
        </el-table-column>
        <el-table-column prop="lastHeartbeatTime" label="最后心跳" min-width="185" />
      </el-table>

      <div class="footnote">页面每 15 秒自动刷新；顶部速度仅汇总当前运行节点，暂停或心跳超时节点不参与计算。</div>
    </el-card>

    <el-card class="history-card">
      <template #header>
        <div class="card-header">
          <div>
            <div class="title">每小时历史</div>
            <div class="subtitle">按自然小时汇总各 Worker 实际处理任务、生成唯一向量和失败数量</div>
          </div>
          <div class="header-actions">
            <el-select v-model="historyHours" style="width: 130px" @change="loadWorkerHistory">
              <el-option label="最近 24 小时" :value="24" />
              <el-option label="最近 7 天" :value="168" />
              <el-option label="最近 30 天" :value="720" />
            </el-select>
            <el-button :loading="historyLoading" @click="loadWorkerHistory">刷新历史</el-button>
          </div>
        </div>
      </template>

      <el-alert
        v-if="historyRows.length === 0 && !historyLoading"
        title="暂无小时历史。新版本 Worker 上线后会从当前小时开始记录，不会伪造历史数据。"
        type="info"
        :closable="false"
        show-icon
        class="history-empty"
      />
      <div ref="historyChartRef" v-loading="historyLoading" class="history-chart" />

      <el-table
        v-loading="historyLoading"
        :data="historyTableRows"
        border
        max-height="520"
        empty-text="暂无小时历史"
        class="history-table"
      >
        <el-table-column type="expand" width="45">
          <template #default="{ row }">
            <div class="node-detail">
              <el-table :data="row.nodes || []" size="small" border empty-text="本小时无节点处理记录">
                <el-table-column prop="workerNodeId" label="节点" min-width="150" />
                <el-table-column label="IP" min-width="145">
                  <template #default="{ row: node }">{{ node.workerNodeIp || '-' }}</template>
                </el-table-column>
                <el-table-column label="角色" width="100">
                  <template #default="{ row: node }">{{ roleText(node.workerRole) }}</template>
                </el-table-column>
                <el-table-column label="处理任务" min-width="110" align="right">
                  <template #default="{ row: node }">{{ formatNumber(node.processedCount) }}</template>
                </el-table-column>
                <el-table-column label="唯一向量" min-width="110" align="right">
                  <template #default="{ row: node }">{{ formatNumber(node.vectorCompletedCount) }}</template>
                </el-table-column>
                <el-table-column label="失败" width="90" align="right">
                  <template #default="{ row: node }">{{ formatNumber(node.failureCount) }}</template>
                </el-table-column>
                <el-table-column label="循环错误" width="100" align="right">
                  <template #default="{ row: node }">{{ formatNumber(node.loopErrorCount) }}</template>
                </el-table-column>
              </el-table>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="小时" min-width="165">
          <template #default="{ row }">{{ formatHour(row.bucketHour, true) }}</template>
        </el-table-column>
        <el-table-column label="处理任务" min-width="120" align="right">
          <template #default="{ row }">{{ formatNumber(row.processedCount) }}</template>
        </el-table-column>
        <el-table-column label="唯一向量" min-width="120" align="right">
          <template #default="{ row }">{{ formatNumber(row.vectorCompletedCount) }}</template>
        </el-table-column>
        <el-table-column label="失败" width="100" align="right">
          <template #default="{ row }">{{ formatNumber(row.failureCount) }}</template>
        </el-table-column>
        <el-table-column label="循环错误" width="110" align="right">
          <template #default="{ row }">{{ formatNumber(row.loopErrorCount) }}</template>
        </el-table-column>
        <el-table-column label="上报节点" width="100" align="right">
          <template #default="{ row }">{{ (row.nodes || []).length }}</template>
        </el-table-column>
      </el-table>

      <div class="footnote">历史数据每 60 秒自动刷新；展开小时行可查看主节点、副本节点和第三节点的独立处理量。</div>
    </el-card>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import {
  getImageSearchServiceList,
  getImageSearchServiceStatus,
  getImageSearchWorkerHistory,
  getImageSearchWorkerStats
} from '@/api'

const loading = ref(false)
const services = ref([])
const selectedServiceId = ref(null)
const workers = ref([])
const apiStatusLoading = ref(false)
const historyHours = ref(24)
const historyLoading = ref(false)
const historyRows = ref([])
const historyChartRef = ref(null)
const historyTableRows = computed(() => [...historyRows.value].reverse())
const summary = reactive({
  total: 0,
  active: 0,
  stale: 0,
  processedPerHour: 0,
  vectorsPerHour: 0,
  rateWindowMode: '',
  rateWindowSeconds: 0
})
const rateWindowTitle = computed(() => {
  if (summary.rateWindowMode === 'rolling_60m') {
    if (summary.rateWindowSeconds > 0 && summary.rateWindowSeconds < 3600) {
      return `顶部速度口径：Worker 启动以来 ${formatDuration(summary.rateWindowSeconds)}的完成量，折算为每小时`
    }
    return '顶部速度口径：最近滚动 60 分钟（不是自然小时）'
  }
  if (summary.rateWindowMode === 'no_worker') return '顶部速度口径：当前没有运行中的 Worker'
  return '顶部速度口径：部分 Worker 未上报滚动窗口，当前包含生命周期均值回退值'
})
const pythonApi = reactive({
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
const pythonApiStatusText = computed(() => pythonApi.ok && pythonApi.status === 'active' ? '运行中' : '异常')
const pythonApiTagType = computed(() => pythonApi.ok && pythonApi.status === 'active' ? 'success' : 'danger')
let refreshTimer = null
let historyRefreshTimer = null
let requestInFlight = false
let apiStatusRequestInFlight = false
let historyRequestInFlight = false
let historyChart = null

function applySummary(data = {}) {
  summary.total = Number(data.total || 0)
  summary.active = Number(data.active || 0)
  summary.stale = Number(data.stale || 0)
  summary.processedPerHour = Number(data.processedPerHour || 0)
  summary.vectorsPerHour = Number(data.vectorsPerHour || 0)
  summary.rateWindowMode = String(data.rateWindowMode || '')
  summary.rateWindowSeconds = Number(data.rateWindowSeconds || 0)
}

async function loadServices() {
  const response = await getImageSearchServiceList()
  const rows = response && response.data && response.data.data
  services.value = Array.isArray(rows) ? rows : []
  if (!selectedServiceId.value && services.value.length) {
    selectedServiceId.value = services.value[0].id
  }
}

async function loadWorkerStats(options = {}) {
  if (!selectedServiceId.value || requestInFlight) return
  requestInFlight = true
  if (!options.silent) loading.value = true
  try {
    const response = await getImageSearchWorkerStats({ serviceId: selectedServiceId.value })
    const data = response && response.data && response.data.data
    workers.value = data && Array.isArray(data.items) ? data.items : []
    applySummary(data)
  } catch (error) {
    if (!options.silent) ElMessage.error(error.message || '获取 Worker 统计失败')
  } finally {
    requestInFlight = false
    loading.value = false
  }
}

async function loadPythonApiStatus(options = {}) {
  if (!selectedServiceId.value || apiStatusRequestInFlight) return
  apiStatusRequestInFlight = true
  if (!options.silent) apiStatusLoading.value = true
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
    pythonApi.ok = ok
    pythonApi.status = data.apiStatus || body.status || (ok ? 'active' : 'error')
    pythonApi.nodeIp = data.apiNodeIp || body.node_ip || ''
    pythonApi.lastHeartbeatTime = data.lastHeartbeatTime || body.last_heartbeat_time || ''
    pythonApi.version = data.apiVersion || body.version || ''
    pythonApi.startedAt = data.startedAt || body.started_at || ''
    pythonApi.uptimeSeconds = Number(data.uptimeSeconds ?? body.uptime_seconds ?? 0)
    pythonApi.mysqlOk = data.mysqlOk ?? body.mysql_ok ?? null
    pythonApi.qdrantOk = data.qdrantOk ?? body.qdrant_ok ?? null
    pythonApi.responseTimeMs = Number(data.responseTimeMs || 0)
    pythonApi.admission = data.admission || body.admission || {}
    pythonApi.queryCache = ((data.queryRegions || body.query_regions || {}).cache) || {}
    pythonApi.keepWarm = data.keepWarm || body.keep_warm || {}
    pythonApi.error = ok ? '' : (data.error || 'Python API 健康检查未通过')
  } catch (error) {
    pythonApi.ok = false
    pythonApi.status = 'error'
    pythonApi.error = error.message || '获取 Python API 状态失败'
  } finally {
    apiStatusRequestInFlight = false
    apiStatusLoading.value = false
  }
}

function serviceLabel(service = {}) {
  const name = service.serviceName || service.name || service.serviceCode
  return name ? `${name}（ID: ${service.id}）` : `搜图服务（ID: ${service.id}）`
}

async function loadWorkerHistory(options = {}) {
  if (!selectedServiceId.value || historyRequestInFlight) return
  historyRequestInFlight = true
  if (!options.silent) historyLoading.value = true
  try {
    const response = await getImageSearchWorkerHistory({
      serviceId: selectedServiceId.value,
      hours: historyHours.value
    })
    const data = response && response.data && response.data.data
    historyRows.value = data && Array.isArray(data.items) ? data.items : []
    await nextTick()
    renderHistoryChart()
  } catch (error) {
    if (!options.silent) ElMessage.error(error.message || '获取 Worker 小时历史失败')
  } finally {
    historyRequestInFlight = false
    historyLoading.value = false
  }
}

async function loadAllStats(options = {}) {
  await Promise.all([
    loadWorkerStats(options),
    loadPythonApiStatus(options),
    loadWorkerHistory(options)
  ])
}

function renderHistoryChart() {
  if (!historyChartRef.value) return
  if (!historyChart) historyChart = echarts.init(historyChartRef.value)
  const rows = historyRows.value
  const nodeIds = Array.from(new Set(rows.flatMap(row => (row.nodes || []).map(node => node.workerNodeId))))
  const nodeSeries = nodeIds.map(nodeId => ({
    name: nodeId,
    type: 'bar',
    stack: 'processed',
    barMaxWidth: 34,
    data: rows.map(row => {
      const node = (row.nodes || []).find(item => item.workerNodeId === nodeId)
      return Number(node && node.processedCount || 0)
    })
  }))
  historyChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { type: 'scroll', top: 0 },
    grid: { left: 20, right: 30, top: 48, bottom: 55, containLabel: true },
    xAxis: {
      type: 'category',
      data: rows.map(row => formatHour(row.bucketHour, false)),
      axisLabel: { rotate: rows.length > 48 ? 45 : 0 }
    },
    yAxis: { type: 'value', minInterval: 1 },
    dataZoom: rows.length > 48 ? [{ type: 'inside' }, { type: 'slider', height: 18 }] : [],
    series: [
      ...nodeSeries,
      {
        name: '唯一向量合计',
        type: 'line',
        smooth: true,
        symbolSize: 5,
        data: rows.map(row => Number(row.vectorCompletedCount || 0))
      }
    ]
  }, true)
}

function formatNumber(value) {
  return Math.round(Number(value || 0)).toLocaleString('zh-CN')
}

function formatDuration(value) {
  const seconds = Math.max(0, Number(value || 0))
  const hours = Math.floor(seconds / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  return hours > 0 ? `${hours}小时${minutes}分` : `${minutes}分钟`
}

function formatMilliseconds(value) {
  const milliseconds = Number(value || 0)
  if (milliseconds <= 0) return '-'
  return milliseconds >= 1000
    ? `${(milliseconds / 1000).toFixed(2)} 秒`
    : `${milliseconds.toFixed(2)} 毫秒`
}

function formatDateTime(value) {
  if (!value) return '-'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false
  }).format(date)
}

function dependencyText(value) {
  if (value === true) return '正常'
  if (value === false) return '异常'
  return '未知'
}

function formatHour(value, full) {
  if (!value) return '-'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const options = {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  }
  if (full) options.year = 'numeric'
  return new Intl.DateTimeFormat('zh-CN', options).format(date)
}

function roleText(role) {
  if (role === 'primary') return '主节点'
  if (role === 'secondary') return '副本节点'
  return role || 'Worker'
}

// 被主动暂停（SYNC_WORKER_PAUSED=true）的节点是我们按批准停掉消费的，不是失联：
// 只把状态文案从「心跳超时」改成「已暂停」，否则运维会照着假告警去查容器和网络。
// 后端 /stats/workers 已把 paused 单独计数且不计入 stale（见 search_stat_repo.worker_stats），
// 因此这里的 paused 分支只是让行内展示与汇总口径一致。
function statusText(status) {
  if (status === 'active') return '运行中'
  if (status === 'paused') return '已暂停'
  return '心跳超时'
}

function statusTagType(status) {
  if (status === 'active') return 'success'
  if (status === 'paused') return 'info'
  return 'warning'
}

onMounted(async () => {
  try {
    await loadServices()
    await loadAllStats()
  } catch (error) {
    ElMessage.error(error.message || '初始化 Worker 统计失败')
  }
  refreshTimer = window.setInterval(() => {
    loadWorkerStats({ silent: true })
    loadPythonApiStatus({ silent: true })
  }, 15000)
  historyRefreshTimer = window.setInterval(() => loadWorkerHistory({ silent: true }), 60000)
  window.addEventListener('resize', resizeHistoryChart)
})

onUnmounted(() => {
  if (refreshTimer) window.clearInterval(refreshTimer)
  if (historyRefreshTimer) window.clearInterval(historyRefreshTimer)
  window.removeEventListener('resize', resizeHistoryChart)
  if (historyChart) {
    historyChart.dispose()
    historyChart = null
  }
})

function resizeHistoryChart() {
  if (historyChart) historyChart.resize()
}
</script>

<style scoped>
.worker-stats-page { padding: 16px; }
.card-header { display: flex; align-items: center; justify-content: space-between; gap: 16px; }
.title { font-size: 18px; font-weight: 600; }
.subtitle { margin-top: 4px; color: #909399; font-size: 13px; }
.header-actions { display: flex; gap: 10px; }
.summary-row { margin-bottom: 16px; }
.summary-card { display: flex; flex-direction: column; gap: 8px; padding: 18px; border: 1px solid #ebeef5; border-radius: 6px; background: #fafafa; color: #606266; }
.summary-card strong { color: #303133; font-size: 28px; }
.summary-card.success strong { color: #67c23a; }
.warning { margin-bottom: 16px; }
.metric-definition { margin-bottom: 16px; }
.api-status-card { margin-bottom: 16px; }
.api-status-header { display: flex; align-items: center; justify-content: space-between; gap: 16px; }
.api-status-title { color: #303133; font-size: 16px; font-weight: 600; }
.api-status-error { margin-top: 12px; }
.history-card { margin-top: 16px; }
.history-chart { width: 100%; height: 340px; }
.history-table { margin-top: 16px; }
.history-empty { margin-bottom: 12px; }
.node-detail { padding: 8px 24px; }
.runtime-detail { padding: 8px 24px 16px; }
.detail-title { margin-bottom: 8px; color: #606266; font-size: 13px; font-weight: 600; }
.failure-title { margin-top: 16px; }
.footnote { margin-top: 12px; color: #909399; font-size: 12px; }
</style>
