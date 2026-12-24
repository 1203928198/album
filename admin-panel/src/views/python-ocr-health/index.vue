<template>
  <div class="python-ocr-health">
    <el-card shadow="never" class="overview-card">
      <template #header><div class="page-header">Python OCR服务健康检查</div></template>
      <el-alert v-if="overviewError" :title="overviewError" type="error" show-icon :closable="false" />
      <div class="overview-heading"><span>总览</span><small>最近24小时 · 已汇总 {{ overview ? overviewMachineCount : 0 }} 台</small></div>
      <div class="summary-grid">
        <div class="stat-tile"><div>请求总数</div><strong>{{ count(overview?.total) }}</strong><small>所有机器请求合计</small></div>
        <div class="stat-tile"><div>请求成功</div><strong class="success-number">{{ count(overview?.success) }}</strong><small>所有机器成功合计</small></div>
        <div class="stat-tile"><div>请求失败</div><strong class="failure-number">{{ count(overview?.failure) }}</strong><small>所有机器失败合计</small></div>
        <div class="stat-tile"><div>请求成功率</div><strong>{{ overview?.successRate == null ? '—' : overview.successRate.toFixed(2) + '%' }}</strong><small>成功请求合计 ÷ 请求总数合计</small></div>
      </div>
    </el-card>
    <el-card shadow="never">
      <template #header>
        <div class="page-header">
          <div class="title-actions">
            <label class="precision-label">识别精度</label>
            <el-select :model-value="health?.ocrSize" class="precision-select" aria-label="识别精度"
              :disabled="precisionDisabled" :loading="configSaving" placeholder="未知" @change="changePrecision">
              <el-option v-for="option in precisionOptions" :key="option.value" :value="option.value" :label="option.label" />
            </el-select>
            <span v-if="health?.ocrConfigPending" class="config-pending">等待生效：{{ precisionLabel(health.requestedOcrSize) }}</span>
          </div>
          <div class="header-actions">
            <el-checkbox v-model="autoRefresh">自动刷新</el-checkbox>
            <el-button :loading="loading" @click="loadHealth(false, true)">刷新</el-button>
            <el-select v-model="selectedMachine" class="machine-select" placeholder="选择机器" @change="changeMachine">
              <el-option v-for="machine in machines" :key="machine.machineId" :value="machine.machineId"
                :label="machineLabel(machine)" />
            </el-select>
          </div>
        </div>
      </template>

      <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />
      <el-alert v-else-if="health?.stale" title="Python OCR 心跳已过期，当前运行状态不可用" type="warning" show-icon :closable="false" />
      <el-alert v-if="configError" :title="configError" type="error" show-icon :closable="false" />
      <div class="status-row">
        <span class="service-status"><i :class="['status-dot', { healthy: health && !health.stale && health.readyCount === health.workerCount }]" />{{ serviceStatus }}</span>
        <span>最近24小时</span>
        <span v-if="health" class="updated-at">更新于 {{ formatTime(health.capturedAt) }}</span>
      </div>

      <div v-if="health" class="machine-identity">
        IP：{{ health.hostIp || '未上报' }} · Docker 容器：{{ health.containerName || '未上报' }}
      </div>

      <div class="summary-grid">
        <div class="stat-tile"><div>请求总数</div><strong>{{ count(health?.total) }}</strong><small>{{ windowLabel }}</small></div>
        <div class="stat-tile"><div>请求成功</div><strong class="success-number">{{ count(health?.success) }}</strong><small>正常完成的请求</small></div>
        <div class="stat-tile"><div>请求失败</div><strong class="failure-number">{{ count(health?.failure) }}</strong><small>含拒绝、超时及处理异常</small></div>
        <div class="stat-tile"><div>请求成功率</div><strong>{{ health?.successRate == null ? '—' : health.successRate.toFixed(2) + '%' }}</strong><small>按请求结果统计</small></div>
      </div>

      <div class="queue-row">
        <span><b>全局等待队列</b> <small>{{ health?.queueLength == null ? '—' : health.queueLength }} / {{ health?.queueLimit ?? 50 }}</small></span>
        <el-progress :percentage="health?.queuePercent ?? 0" :show-text="false" :stroke-width="8" :color="queueColor" />
        <span>{{ health?.queuePercent == null ? '—' : health.queuePercent + '%' }}</span>
      </div>

      <div class="section-heading">Worker运行状态</div>
      <div class="worker-grid">
        <div v-for="group in groups" :key="group.id" class="worker-tile">
          <div class="worker-heading"><span>Worker {{ group.id }}</span><el-tag size="small" :type="groupType(group)">{{ groupStatus(group) }}</el-tag></div>
          <el-progress type="circle" :width="112" :stroke-width="7" :percentage="group.busyPercent ?? 0" :color="group.busyPercent >= 80 ? '#e6a23c' : '#409eff'">
            <template #default><strong class="ring-value">{{ group.busyPercent == null ? '—' : group.busyPercent + '%' }}</strong><span class="ring-label">近1分钟繁忙度</span></template>
          </el-progress>
        </div>
      </div>

      <el-tabs v-model="activeTab" class="monitor-tabs">
        <el-tab-pane label="请求趋势" name="trend">
          <div class="chart-heading">最近24小时请求量</div>
          <div v-if="health" ref="trendElement" class="trend-chart" />
          <el-empty v-else description="暂无监控数据" :image-size="70" />
        </el-tab-pane>
        <el-tab-pane label="失败分布" name="failures">
          <el-table :data="failureRows" border empty-text="暂无监控数据">
            <el-table-column prop="label" label="失败原因" />
            <el-table-column label="请求数" width="140"><template #default="{ row }">{{ count(row.value) }}</template></el-table-column>
            <el-table-column label="占失败比例" width="140"><template #default="{ row }">{{ row.percent }}</template></el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import { getPythonOcrHealth, getPythonOcrMachines, setPythonOcrConfig } from '@/api'

const health = ref(null)
const machines = ref([])
const overview = ref(null)
const overviewError = ref('')
const overviewMachineCount = ref(0)
let overviewController = null
let overviewRequestVersion = 0
const selectedMachine = ref('')
const configSaving = ref(false)
const configError = ref('')
let configController = null
let configRequestVersion = 0
const precisionDisabled = computed(() => !health.value || health.value.stale || !health.value.ocrConfigurable || configSaving.value)
const precisionPresets = [512, 736, 960, 1280, 0]
function precisionLabel(size) { return size === 0 ? '原版自适应' : `${size}px` }
const precisionOptions = computed(() => {
  const sizes = [...precisionPresets]
  if (health.value?.ocrSize != null && !sizes.includes(health.value.ocrSize)) sizes.push(health.value.ocrSize)
  return sizes.map(value => ({ value, label: precisionLabel(value) }))
})
let requestVersion = 0
const error = ref('')
const loading = ref(false)
const autoRefresh = ref(true)
const activeTab = ref('trend')
const trendElement = ref(null)
let timer = null
let disposed = false
let controller = null
let chart = null

const groups = computed(() => health.value?.groups?.length > 0 ? health.value.groups : Array.from({ length: 4 }, (_, index) => ({ id: index + 1, busyPercent: null, onlineCount: null, busyCount: null, processes: [] })))
const serviceStatus = computed(() => !health.value ? '运行状态未知' : health.value.stale ? '服务心跳过期' : `${groups.value.filter(group => group.onlineCount === (group.expectedCount ?? 2)).length}/${groups.value.length} 计算进程 ${health.value.readyCount}/${health.value.workerCount} 计算线程就绪`)
const windowLabel = computed(() => health.value ? `${formatTime(health.value.windowStart)} — ${formatTime(health.value.windowEnd)}` : '最近24小时')
const queueColor = computed(() => health.value?.queuePercent >= 100 ? '#f56c6c' : health.value?.queuePercent >= 80 ? '#e6a23c' : '#409eff')
const failureRows = computed(() => !health.value ? [] : [
  ['queue_full', '队列已满，服务拒绝'], ['invalid_input', '参数或图片无效'],
  ['processing_error', '推理处理异常'], ['timeout_cancelled', '超时或请求取消']
].map(([key, label]) => ({ label, value: health.value.failures[key], percent: health.value.failure ? (health.value.failures[key] * 100 / health.value.failure).toFixed(2) + '%' : '—' })))

function count(value) { return value == null ? '—' : Number(value).toLocaleString() }
function summarizeHealth(rows) {
  const total = rows.reduce((sum, row) => sum + Number(row.total), 0)
  const success = rows.reduce((sum, row) => sum + Number(row.success), 0)
  const failure = rows.reduce((sum, row) => sum + Number(row.failure), 0)
  return { total, success, failure, successRate: total ? Math.round(success * 10000 / total) / 100 : null }
}
async function loadOverview(machineList) {
  const machineIds = machineList.filter(machine => machine.machineId !== 'legacy').map(machine => machine.machineId)
  const version = ++overviewRequestVersion
  if (overviewController) overviewController.abort()
  const activeController = new AbortController()
  overviewController = activeController
  overviewError.value = ''
  try {
    if (!machineIds.length) throw new Error('尚未收到 OCR 机器监控数据')
    const responses = await Promise.all(machineIds.map(machineId => getPythonOcrHealth({ machineId, signal: activeController.signal })))
    if (disposed || version !== overviewRequestVersion) return
    const rows = responses.map((response, index) => {
      if (!response.data?.success || !response.data.data || response.data.data.machineId !== machineIds[index]) {
        throw new Error('总览机器监控数据不可用')
      }
      return response.data.data
    })
    overview.value = summarizeHealth(rows)
    overviewMachineCount.value = rows.length
  } catch (failure) {
    if (!disposed && version === overviewRequestVersion) {
      overview.value = null
      overviewMachineCount.value = 0
      overviewError.value = failure.message || '总览监控数据不可用'
    }
  } finally {
    if (version === overviewRequestVersion) overviewController = null
  }
}
function formatTime(value) {
  if (value == null) return '—'
  const timestamp = typeof value === 'string' && /^\d+$/.test(value) ? Number(value) : value
  const date = new Date(timestamp)
  if (Number.isNaN(date.getTime())) return '—'
  const two = number => String(number).padStart(2, '0')
  return `${two(date.getMonth() + 1)}-${two(date.getDate())} ${two(date.getHours())}:${two(date.getMinutes())}`
}
function groupStatus(group) {
  if (group.onlineCount == null) return '状态未知'
  if (!group.onlineCount) return '离线'
  return group.onlineCount === (group.expectedCount ?? 2) ? '在线' : '异常'
}
function groupType(group) { return group.onlineCount === (group.expectedCount ?? 2) ? 'success' : group.onlineCount > 0 ? 'warning' : 'info' }

function machineLabel(machine) {
  return `${machine.hostIp || 'IP未上报'} / ${machine.containerName || '容器名未上报'}${machine.stale ? ' · 离线' : ''}`
}
function clearHealth() {
  health.value = null
  if (chart) { chart.dispose(); chart = null }
}
function changeMachine() {
  if (controller) controller.abort()
  if (configController) configController.abort()
  configRequestVersion++
  configSaving.value = false
  configError.value = ''
  clearHealth()
  error.value = ''
  loadHealth(true)
}
async function changePrecision(size) {
  if (precisionDisabled.value) return
  const machineId = selectedMachine.value
  const version = ++configRequestVersion
  const activeController = new AbortController()
  configController = activeController
  configSaving.value = true
  configError.value = ''
  try {
    const response = await setPythonOcrConfig(machineId, size, { signal: activeController.signal })
    if (disposed || version !== configRequestVersion || machineId !== selectedMachine.value) return
    if (!response.data?.success) throw new Error(response.data?.message || '识别档位保存失败')
    // Keep showing the runtime value; the next snapshot confirms the effective version.
    if (controller) controller.abort()
    await loadHealth(true)
  } catch (failure) {
    if (!disposed && version === configRequestVersion && machineId === selectedMachine.value) configError.value = failure.message || '识别档位保存失败'
  } finally {
    if (version === configRequestVersion) { configSaving.value = false; configController = null }
  }
}
async function loadHealth(force = false, refreshMachines = false) {
  if ((loading.value && !force) || disposed) return
  const version = ++requestVersion
  loading.value = true
  const activeController = new AbortController()
  controller = activeController
  try {
    if (refreshMachines) {
      const discovery = await getPythonOcrMachines({ signal: activeController.signal })
      if (disposed || version !== requestVersion) return
      if (!discovery.data?.success || !Array.isArray(discovery.data.data)) throw new Error(discovery.data?.message || '机器列表不可用')
      machines.value = discovery.data.data.filter(machine => machine.machineId !== 'legacy')
    }
    if (!selectedMachine.value) selectedMachine.value = machines.value[0]?.machineId || ''
    const machineId = selectedMachine.value
    if (!machineId) throw new Error('尚未收到 Python OCR 机器监控数据')
    loadOverview(machines.value)
    const response = await getPythonOcrHealth({ signal: activeController.signal, machineId })
    if (disposed || version !== requestVersion || machineId !== selectedMachine.value) return
    if (!response.data?.success || !response.data.data) throw new Error(response.data?.message || '监控数据不可用')
    if (response.data.data.machineId !== machineId) throw new Error('监控数据与所选机器不一致')
    health.value = response.data.data
    error.value = ''
    await nextTick()
    if (!disposed && version === requestVersion) drawTrend()
  } catch (failure) {
    if (!disposed && version === requestVersion) {
      clearHealth()
      error.value = failure.message || 'Python OCR 监控数据不可用'
    }
  } finally {
    if (version === requestVersion) {
      loading.value = false
      controller = null
    }
  }
}

function drawTrend() {
  if (disposed || !trendElement.value || !health.value || activeTab.value !== 'trend') return
  if (!chart) chart = echarts.init(trendElement.value)
  const points = health.value.trend
  const labels = points.map(point => formatTime(point.timestamp))
  chart.setOption({
    animation: false,
    color: ['#67c23a', '#f56c6c'],
    tooltip: { trigger: 'axis', confine: true },
    legend: { top: 0, right: 0, data: ['成功', '失败'] },
    grid: [{ top: 44, left: 64, right: 24, height: 148 }, { top: 246, left: 64, right: 24, height: 76 }],
    xAxis: [0, 1].map(gridIndex => ({ type: 'category', gridIndex, data: labels, boundaryGap: gridIndex === 1,
      axisLabel: { hideOverlap: true, show: gridIndex === 1, formatter: value => value.replace(' ', '\n') } })),
    yAxis: [{ type: 'value', name: '成功（次/小时）', minInterval: 1 }, { type: 'value', gridIndex: 1, name: '失败（次/小时）', minInterval: 1 }],
    series: [{ name: '成功', type: 'line', data: points.map(p => p.success), areaStyle: { opacity: .08 }, symbolSize: 5 },
      { name: '失败', type: 'bar', xAxisIndex: 1, yAxisIndex: 1, data: points.map(p => p.failure), barMaxWidth: 18 }]
  })
  chart.resize()
}
function resizeChart() { if (chart) chart.resize() }
function configurePolling() {
  if (timer !== null) clearInterval(timer)
  timer = autoRefresh.value && !disposed ? setInterval(loadHealth, 5000) : null
}
watch(autoRefresh, configurePolling)
watch(activeTab, async () => { await nextTick(); drawTrend() })
onMounted(() => {
  loadHealth(false, true)
  configurePolling()
  window.addEventListener('resize', resizeChart)
})
onUnmounted(() => {
  disposed = true
  if (timer !== null) clearInterval(timer)
  if (controller) controller.abort()
  if (overviewController) overviewController.abort()
  if (configController) configController.abort()
  if (chart) chart.dispose()
  window.removeEventListener('resize', resizeChart)
})
</script>

<style scoped>
.python-ocr-health { padding: 20px; }
.overview-card { margin-bottom: 20px; }
.overview-heading { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; margin-bottom: 16px; font-size: 16px; color: #303133; flex-wrap: wrap; }
.overview-heading small { font-size: 12px; color: #909399; }
.machine-select { width: 300px; }
.title-actions { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.precision-label, .config-pending { font-size: 13px; color: #606266; }
.precision-select { width: 150px; }
.machine-identity { color: #606266; font-size: 13px; margin-bottom: 16px; overflow-wrap: anywhere; }
.page-header, .header-actions, .status-row, .worker-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.page-header { font-size: 20px; flex-wrap: wrap; }
.status-row { justify-content: flex-start; color: #909399; font-size: 13px; padding: 0 0 16px; flex-wrap: wrap; }
.el-alert { margin-bottom: 16px; }
.updated-at { margin-left: auto; }
.service-status { display: flex; align-items: center; gap: 7px; }
.status-dot { width: 7px; height: 7px; border-radius: 50%; background: #909399; }
.status-dot.healthy { background: #67c23a; }
.summary-grid, .worker-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 16px; }
.stat-tile { background: #f8f9fb; border: 1px solid #ebeef5; border-radius: 4px; padding: 18px; color: #909399; }
.stat-tile strong { display: block; font-size: 28px; font-weight: 500; color: #303133; margin: 12px 0; font-variant-numeric: tabular-nums; }
.stat-tile strong.success-number { color: #67c23a; }
.stat-tile strong.failure-number { color: #f56c6c; }
.stat-tile small { font-size: 12px; }
.queue-row { display: flex; align-items: center; gap: 24px; background: #f8f9fb; border: 1px solid #ebeef5; border-radius: 4px; margin: 22px 0; padding: 18px; font-size: 14px; }
.queue-row .el-progress { flex: 1; min-width: 40px; }
.queue-row small { color: #909399; margin-left: 8px; }
.section-heading { font-size: 16px; color: #303133; margin: 24px 0 16px; }
.worker-tile { border: 1px solid #ebeef5; border-radius: 4px; padding: 16px; text-align: center; min-width: 0; }
.worker-heading { font-size: 14px; margin-bottom: 20px; flex-wrap: wrap; }
.ring-value { display: block; font-size: 25px; font-weight: 500; color: #303133; }
.ring-label { display: block; font-size: 12px; color: #909399; margin-top: 6px; }
.monitor-tabs { margin-top: 24px; }
.chart-heading { font-size: 14px; margin: 10px 0; }
.trend-chart { height: 380px; width: 100%; }
@media (max-width: 1100px) { .summary-grid, .worker-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 560px) {
  .python-ocr-health { padding: 10px; }
  .summary-grid, .worker-grid { grid-template-columns: minmax(0, 1fr); }
  .queue-row { gap: 12px; flex-wrap: wrap; }
  .queue-row > span:first-child { width: 100%; }
}
</style>
