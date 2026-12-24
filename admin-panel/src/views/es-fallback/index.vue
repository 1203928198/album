<template>
  <div class="es-fallback-page">
    <el-card v-loading="loading" shadow="never" class="status-card">
      <template #header>
        <div class="card-header">
          <div class="header-left">
            <span class="title">ES 兜底巡检状态</span>
            <el-tag type="info" size="small" effect="plain">只读</el-tag>
            <span v-if="updatedText" class="updated">更新于 {{ updatedText }}</span>
          </div>
          <div class="header-right">
            <el-switch v-model="autoRefresh" active-text="自动刷新" />
            <el-button :loading="loading" @click="loadStatus">立即刷新</el-button>
          </div>
        </div>
      </template>

      <el-alert v-if="fetchError" type="error" :closable="false" show-icon class="fetch-alert">
        <template #title>数据获取失败</template>
        <div>{{ fetchError }}</div>
      </el-alert>

      <template v-if="status">
        <!-- 任务运行健康 -->
        <div class="section-title">
          <Monitor />
          <span>任务运行健康</span>
          <span class="section-hint">巡检周期 {{ secText(cfg.inspectIntervalMs) }}；判定口径：距上次巡检 ≤ {{ secText(cfg.staleThresholdMs) }} 视为在运行</span>
        </div>
        <el-row :gutter="16" class="health-row">
          <el-col :xs="24" :sm="8">
            <div class="metric-card">
              <div class="metric-label">最近巡检时间</div>
              <div class="metric-value">{{ tsText(task.lastInspectAt) }}</div>
              <div class="metric-sub">{{ task.lastInspectAt ? agoText(task.lastInspectAgeSeconds) : '尚未巡检' }}</div>
            </div>
          </el-col>
          <el-col :xs="24" :sm="8">
            <div class="metric-card">
              <div class="metric-label">任务是否在运行</div>
              <el-tag :type="runningTag.type" :effect="runningTag.effect" size="large" class="metric-tag">{{ runningTag.text }}</el-tag>
              <div class="metric-sub">
                调度开关：{{ task.schedulingEnabled ? '开' : '关' }}
                <span v-if="task.lastInspectAt"> · 距上次 {{ agoText(task.lastInspectAgeSeconds) }}</span>
              </div>
            </div>
          </el-col>
          <el-col :xs="24" :sm="8">
            <div class="metric-card">
              <div class="metric-label">是否持有锁</div>
              <el-tag :type="task.lockHeld ? 'warning' : 'success'" :effect="task.lockHeld ? 'dark' : 'light'" size="large" class="metric-tag">
                {{ task.lockHeld ? '持有锁（全量同步/补齐进行中）' : '未持有' }}
              </el-tag>
              <div class="metric-sub">Redis 键 canal:es:full-sync:lock</div>
            </div>
          </el-col>
        </el-row>

        <el-alert v-if="task.lastErrorAt" type="warning" :closable="false" show-icon class="error-alert">
          <template #title>最近一次巡检发生异常</template>
          <div>{{ task.lastErrorMessage || '未知异常' }} · 发生于 {{ agoText(task.lastErrorAgeSeconds) }}</div>
        </el-alert>

        <el-alert v-if="esAhead" type="error" :closable="false" show-icon class="ahead-alert">
          <template #title>水位异常：ES 高于 MySQL</template>
          <div>
            ES（商品/分类）最大 ID 高于 MySQL，正常不应发生。多为索引残留（全量同步只 upsert、从不删除旧文档）
            或 ES 与 DB 不同源（例如本地 ES 连了一张空表数据库）。这会让基于 ID 的停摆检测失真；
            建议核查两端是否同一环境，必要时清空索引后重建。
          </div>
        </el-alert>

        <!-- 判定阈值 -->
        <div class="section-title">
          <Setting />
          <span>判定阈值</span>
          <span class="section-hint">全部写死于后端常量（不可配置），此处只读展示，与巡检实际口径一致</span>
        </div>
        <el-descriptions :column="3" border size="small" class="threshold-desc">
          <el-descriptions-item label="巡检周期">{{ secText(cfg.inspectIntervalMs) }}</el-descriptions-item>
          <el-descriptions-item label="心跳判定阈值">
            {{ secText(cfg.staleThresholdMs) }}
            <span class="threshold-note">距上次巡检超过该值即判「未在运行」</span>
          </el-descriptions-item>
          <el-descriptions-item label="更新时间水位">
            {{ cfg.productUpdateTimeWatermarkEnabled ? '开启' : '关闭' }}
            <span class="threshold-note">{{ watermark.productUpdateTimeIndexReady ? '索引就绪，参与判定' : '索引未就绪，已降级为仅主键水位' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="商品主键阈值">
            {{ num(cfg.productIdLagThreshold) }} 条
            <span class="threshold-note">滞后达到才触发补齐；未达到视为健康，不处理</span>
          </el-descriptions-item>
          <el-descriptions-item label="分类主键阈值">
            {{ num(cfg.categoryIdLagThreshold) }} 条
            <span class="threshold-note">滞后达到才触发补齐；未达到视为健康，不处理</span>
          </el-descriptions-item>
          <el-descriptions-item label="时间水位阈值">
            {{ num(cfg.timeLagThresholdMinutes) }} 分钟
            <span class="threshold-note">覆盖「更新被漏」；商品侧需索引就绪才参与判定</span>
          </el-descriptions-item>
          <el-descriptions-item label="单轮补齐上限" :span="3">
            {{ num(cfg.refillMaxRecords) }} 条（{{ num(cfg.refillMaxBatches) }} 批 × {{ num(cfg.refillBatchSize) }} 条/批）
            <span class="threshold-note">滞后量超过上限时不会一轮补完，剩余部分由下一轮巡检继续，直至追平</span>
          </el-descriptions-item>
        </el-descriptions>

        <!-- 水位与补齐 -->
        <div class="section-title">
          <DataLine />
          <span>水位与补齐摘要</span>
          <span class="section-hint">水位为每轮巡检开始时的观察值；本轮刚发生的补齐，将在下一轮巡检（60s 后）反映到水位上</span>
        </div>
        <el-descriptions :column="3" border size="small" class="wm-desc">
          <el-descriptions-item label="商品 MySQL 最大ID">{{ num(watermark.productMysqlMaxId) }}</el-descriptions-item>
          <el-descriptions-item label="商品 ES 最大ID">{{ num(watermark.productEsMaxId) }}</el-descriptions-item>
          <el-descriptions-item label="商品主键水位差">
            <span :class="lagClass(watermark.productIdLag, 'product')">{{ num(watermark.productIdLag) }}</span>
            <span class="threshold-hint">{{ lagTriggerHint(watermark.productIdLag, 'product') }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="分类 MySQL 最大ID">{{ num(watermark.categoryMysqlMaxId) }}</el-descriptions-item>
          <el-descriptions-item label="分类 ES 最大ID">{{ num(watermark.categoryEsMaxId) }}</el-descriptions-item>
          <el-descriptions-item label="分类主键水位差">
            <span :class="lagClass(watermark.categoryIdLag, 'category')">{{ num(watermark.categoryIdLag) }}</span>
            <span class="threshold-hint">{{ lagTriggerHint(watermark.categoryIdLag, 'category') }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="商品时间水位差">
            <span :class="timeLagClass(watermark.productTimeLagMinutes)">{{ timeLagText(watermark.productTimeLagMinutes) }}</span>
            <span class="threshold-hint">阈值 {{ num(cfg.timeLagThresholdMinutes) }} 分钟{{ productTimeWatermarkActive ? '' : '（未生效，不参与判定）' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="分类时间水位差">
            <span :class="timeLagClass(watermark.categoryTimeLagMinutes)">{{ timeLagText(watermark.categoryTimeLagMinutes) }}</span>
            <span class="threshold-hint">阈值 {{ num(cfg.timeLagThresholdMinutes) }} 分钟（分类恒参与判定）</span>
          </el-descriptions-item>
        </el-descriptions>
        <el-row :gutter="16" class="state-row">
          <el-col :xs="24" :sm="12">
            <div class="state-line">
              <span class="state-key">商品状态</span>
              <el-tag size="small" :type="stateTag(watermark.productState)" :title="watermark.productState">{{ stateText(watermark.productState) }}</el-tag>
              <span v-if="watermark.productUpdateTimeIndexReady" class="state-extra">更新时间水位已生效（阈值 {{ num(cfg.timeLagThresholdMinutes) }} 分钟）</span>
              <span v-else class="state-extra state-extra-off">更新时间水位未生效（索引未就绪或开关关闭），仅主键水位参与判定</span>
            </div>
          </el-col>
          <el-col :xs="24" :sm="12">
            <div class="state-line">
              <span class="state-key">分类状态</span>
              <el-tag size="small" :type="stateTag(watermark.categoryState)" :title="watermark.categoryState">{{ stateText(watermark.categoryState) }}</el-tag>
              <span class="state-extra">时间水位恒参与判定（阈值 {{ num(cfg.timeLagThresholdMinutes) }} 分钟）</span>
            </div>
          </el-col>
        </el-row>
      </template>

      <el-empty v-else-if="!loading" description="暂无兜底巡检数据" :image-size="90" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { getEsFallbackStatus } from '@/api'
import { Monitor, DataLine, Setting } from '@element-plus/icons-vue'

const AUTO_REFRESH_MS = 30000
const loading = ref(false)
const status = ref(null)
const updatedAt = ref(0)
const autoRefresh = ref(true)
const fetchError = ref('')
let refreshTimer = null

const task = computed(() => (status.value && status.value.taskHealth) || {})
const watermark = computed(() => (status.value && status.value.watermark) || {})
const cfg = computed(() => (status.value && status.value.config) || {})
// ES 是 MySQL 的副本，正常应满足 ES 最大 id <= MySQL 最大 id；出现负水位差即为异常（索引残留 / 环境不一致）
const esAhead = computed(() => Number(watermark.value.productIdLag) < 0 || Number(watermark.value.categoryIdLag) < 0)

const updatedText = computed(() => (updatedAt.value ? formatTime(updatedAt.value) : ''))

const runningTag = computed(() => {
  const t = task.value
  // 心跳新鲜只代表任务在跑；最近一轮巡检失败时应展示异常，避免「虚假运行中」
  if (t.running && t.lastInspectSuccess === false) return { type: 'danger', effect: 'dark', text: '运行中（最近一轮异常）' }
  if (t.running) return { type: 'success', effect: 'dark', text: '运行中' }
  if (t.schedulingEnabled === false) return { type: 'info', effect: 'plain', text: '调度已关闭' }
  return { type: 'danger', effect: 'dark', text: '未在运行（疑似停滞）' }
})

async function loadStatus() {
  loading.value = true
  fetchError.value = ''
  try {
    const res = await getEsFallbackStatus()
    const data = (res && res.data && res.data.data) || null
    if (!data) {
      fetchError.value = '接口返回为空'
      return
    }
    status.value = data
    updatedAt.value = data.generatedAt || Date.now()
  } catch (e) {
    fetchError.value = (e && e.message) ? e.message : '请求失败'
    console.error('获取 ES 兜底巡检状态失败:', e)
  } finally {
    loading.value = false
  }
}

function formatTime(ts) {
  // 后端将 long/Long 序列化为字符串（保留大 ID 精度），裸数字字符串 new Date() 会得到 Invalid Date，
  // 因此先 Number() 归一化，兼容 number / 数字字符串两种形态。
  const n = Number(ts)
  if (!Number.isFinite(n)) return '—'
  const d = new Date(n)
  const p = (x) => String(x).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}
function tsText(ts) {
  const n = Number(ts)
  if (ts === null || ts === undefined || ts === '' || !Number.isFinite(n) || n <= 0) return '—'
  return formatTime(n)
}
function agoText(sec) {
  if (sec === null || sec === undefined) return '—'
  const s = Math.max(0, Math.floor(sec))
  if (s < 60) return `${s} 秒前`
  if (s < 3600) return `${Math.floor(s / 60)} 分钟前`
  return `${Math.floor(s / 3600)} 小时前`
}
function num(v) {
  return (v === null || v === undefined) ? '—' : v
}
// 补齐触发阈值以后端 config 为准（单一事实源：CanalEsFallbackTask 常量），取不到时回退默认值
function lagThreshold(kind) {
  const fallback = kind === 'category' ? 200 : 2000
  const v = Number(kind === 'category' ? cfg.value.categoryIdLagThreshold : cfg.value.productIdLagThreshold)
  return Number.isFinite(v) && v > 0 ? v : fallback
}
function lagClass(v, kind) {
  if (v === null || v === undefined) return {}
  const n = Number(v)
  if (!Number.isFinite(n)) return {}
  if (n < 0) return { 'anomaly-text': true } // ES 高于 MySQL：异常（索引残留/环境不一致）
  const threshold = lagThreshold(kind)
  if (n >= threshold) return { 'danger-text': true }
  if (n >= threshold / 10) return { 'warn-text': true }
  return { 'ok-text': true }
}
function refillMaxRecords() {
  const v = Number(cfg.value.refillMaxRecords)
  return Number.isFinite(v) && v > 0 ? v : 5000
}
function secText(ms) {
  const n = Number(ms)
  if (!Number.isFinite(n) || n <= 0) return '—'
  return n % 1000 === 0 ? `${n / 1000} 秒` : `${n} ms`
}
// 商品侧时间水位是否参与判定（开关 + idx_product_update_time 就绪）；分类侧恒参与（表小，无索引门槛）
const productTimeWatermarkActive = computed(() =>
  cfg.value.productUpdateTimeWatermarkEnabled === true && watermark.value.productUpdateTimeIndexReady === true)

function timeLagThreshold() {
  const v = Number(cfg.value.timeLagThresholdMinutes)
  return Number.isFinite(v) && v > 0 ? v : 30
}
function timeLagOf(kind) {
  const raw = kind === 'category' ? watermark.value.categoryTimeLagMinutes : watermark.value.productTimeLagMinutes
  const n = Number(raw)
  return Number.isFinite(n) ? n : null
}
function timeLagText(v) {
  if (v === null || v === undefined || v === '') return '—'
  const n = Number(v)
  return Number.isFinite(n) ? `${n} 分钟` : '—'
}
function timeLagClass(v) {
  if (v === null || v === undefined || v === '') return {}
  const n = Number(v)
  if (!Number.isFinite(n)) return {}
  if (n < 0) return { 'anomaly-text': true }
  const threshold = timeLagThreshold()
  if (n >= threshold) return { 'danger-text': true }
  if (n >= threshold / 3) return { 'warn-text': true }
  return { 'ok-text': true }
}
// 综合主键与时间两个维度判断「本轮会不会触发补齐」，并给出未触发的具体原因。
// 修复：此前只看主键阈值，时间水位已达标（如阈值 1 分钟、实际落后 2 分钟）时也显示
// 「未达阈值 2000 条，本轮不触发补齐」，与右侧补齐记录（时间水位触发、已补 N 条）自相矛盾。
// 后端判定顺序：主键 lag 先判，未达阈值再看时间水位（商品侧还需索引就绪），任一命中即触发。
function lagTriggerHint(v, kind) {
  if (v === null || v === undefined || v === '') return ''
  const n = Number(v)
  if (!Number.isFinite(n)) return ''
  if (n < 0) return 'ES 水位高于 MySQL，属异常（索引残留/环境不一致）'
  const isCategory = kind === 'category'
  const idThreshold = lagThreshold(kind)
  const timeActive = isCategory || productTimeWatermarkActive.value
  const timeLag = timeLagOf(kind)
  const timeThreshold = timeLagThreshold()
  const idReached = n >= idThreshold
  const timeReached = timeActive && timeLag !== null && timeLag >= timeThreshold
  if (idReached || timeReached) {
    const via = idReached && timeReached ? '主键与时间水位均' : (idReached ? '主键水位' : '时间水位')
    return `${via}已达阈值，触发定向补齐（单轮上限 ${refillMaxRecords()} 条，超出部分下轮继续）`
  }
  if (!timeActive) {
    return `未触发：主键滞后 ${n} 条未达阈值 ${idThreshold}，且更新时间水位未生效（索引未就绪或开关关闭），仅主键水位参与判定`
  }
  if (timeLag === null) {
    return `未触发：主键滞后 ${n} 条未达阈值 ${idThreshold}；时间水位未取到值（ES 侧无 updateTime 数据或查询失败）`
  }
  return `未触发：主键 ${n}/${idThreshold} 条、时间 ${timeLag}/${timeThreshold} 分钟，均未达阈值`
}
function stateTag(state) {
  if (!state) return 'info'
  if (state.startsWith('正常')) return 'success'
  if (state.startsWith('异常') || state.startsWith('告警') || state.startsWith('停摆')) return 'danger'
  if (state.startsWith('跳过')) return 'warning'
  return 'info'
}
function stateText(state) {
  if (!state) return '—'
  // 「正常(mysql=…, es=…, lag=…)」括号内的数字与上方描述表完全重复，展示时仅保留结论；
  // 其余状态（告警/停摆/跳过/异常）括号内含原因、条数等关键信息，保留全文。
  return state.startsWith('正常') ? '正常' : state
}

// immediate: true —— 初始化时就按默认值(autoRefresh=true)启动轮询，
// 否则仅靠 onMounted 拉取一次，开关虽显示"开"却永远不会自动刷新。
watch(autoRefresh, (enabled) => {
  if (refreshTimer) { clearInterval(refreshTimer); refreshTimer = null }
  if (enabled) refreshTimer = setInterval(loadStatus, AUTO_REFRESH_MS)
}, { immediate: true })

onMounted(() => { loadStatus() })

onUnmounted(() => {
  if (refreshTimer) { clearInterval(refreshTimer); refreshTimer = null }
})
</script>

<style lang="scss" scoped>
.es-fallback-page {
  padding: 16px;
  background: #f0f2f5;
  min-height: 100%;
}
.status-card {
  border-radius: 12px;
  .card-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    .header-left {
      display: inline-flex;
      align-items: center;
      gap: 10px;
      .title { font-size: 16px; font-weight: 600; color: #1f1f1f; }
      .updated { font-size: 12px; color: #8c8c8c; }
    }
    .header-right {
      display: inline-flex;
      align-items: center;
      gap: 12px;
    }
  }
}
.fetch-alert { margin-bottom: 16px; }
.section-title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 22px 0 12px;
  font-size: 14px;
  font-weight: 600;
  color: #1f1f1f;
  svg { width: 16px; height: 16px; flex-shrink: 0; color: #2F54EB; }
  .section-hint {
    font-size: 12px;
    font-weight: 400;
    color: #8c8c8c;
    margin-left: 4px;
  }
  &:first-of-type { margin-top: 4px; }
}
.health-row { margin-bottom: 4px; }
.metric-card {
  background: linear-gradient(135deg, #ffffff 0%, #f7f9ff 100%);
  border: 1px solid #eef0f5;
  border-radius: 10px;
  padding: 18px 16px;
  height: 100%;
  transition: box-shadow .2s, transform .2s;
  &:hover {
    box-shadow: 0 6px 18px rgba(47, 84, 235, .10);
    transform: translateY(-2px);
  }
  .metric-label { font-size: 13px; color: #8c8c8c; margin-bottom: 10px; }
  .metric-value { font-size: 18px; font-weight: 600; color: #1f1f1f; line-height: 1.3; }
  .metric-tag { font-size: 14px; }
  .metric-sub { font-size: 12px; color: #8c8c8c; margin-top: 10px; }
}
.wm-desc { margin-bottom: 4px; }
.state-row { margin-top: 12px; }
.state-line {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 0;
  .state-key { font-size: 13px; color: #8c8c8c; width: 72px; }
  .state-extra { font-size: 12px; color: #52c41a; }
  .state-extra-off { font-size: 12px; color: #faad14; }
}
.ok-text { color: #52c41a; font-weight: 600; }
.warn-text { color: #faad14; font-weight: 600; }
.danger-text { color: #ff4d4f; font-weight: 600; }
.anomaly-text { color: #722ed1; font-weight: 600; }
.threshold-desc { margin-bottom: 4px; }
.threshold-note { display: block; font-size: 12px; color: #8c8c8c; margin-top: 2px; }
.threshold-hint { display: block; font-size: 12px; margin-top: 2px; }
.error-alert { margin-top: 16px; }
.ahead-alert { margin-top: 16px; }
</style>
