<template>
  <el-card v-loading="healthLoading" shadow="never" class="health-card">
    <template #header>
      <div class="card-header">
        <div class="card-header-left">
          <span class="card-title">健康监控</span>
          <el-tag type="info" size="small">只读</el-tag>
          <span v-if="updatedAtText" class="updated-text">更新于 {{ updatedAtText }}</span>
        </div>
        <div class="header-actions">
          <el-switch v-model="autoRefresh" active-text="自动刷新" />
          <el-button :loading="healthLoading" @click="loadHealth">刷新</el-button>
        </div>
      </div>
    </template>

    <el-empty v-if="!health" description="暂无健康数据" :image-size="90" />

    <template v-else>
      <!-- ES 集群 -->
      <div class="health-block">
        <div class="health-title">
          <span>ES 集群</span>
          <el-tag :type="esStatusTag(esInfo.status)" size="small">{{ esStatusText(esInfo.status) }}</el-tag>
        </div>

        <el-alert
          v-if="addressPendingRestart"
          type="warning"
          :closable="false"
          show-icon
          class="inner-alert"
        >
          <template #title>地址已保存但尚未生效</template>
          <div class="alert-body">
            运行中使用的是 <b>{{ esInfo.url || '-' }}</b>，已将新地址 <b>{{ esInfo.configuredUrl }}</b> 保存到数据库。
            连接类参数需重启后端后才会切换。
          </div>
        </el-alert>

        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="运行中地址">{{ esInfo.url || '-' }}</el-descriptions-item>
          <el-descriptions-item label="已保存地址">{{ esInfo.configuredUrl || '-' }}</el-descriptions-item>
          <el-descriptions-item label="响应耗时">{{ numberText(esInfo.responseTimeMs, 'ms') }}</el-descriptions-item>
          <el-descriptions-item label="集群名称">{{ esInfo.clusterName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="节点数">{{ numberText(esInfo.numberOfNodes) }}</el-descriptions-item>
          <el-descriptions-item label="活跃分片">{{ numberText(esInfo.activeShards) }}</el-descriptions-item>
        </el-descriptions>
        <el-alert v-if="esInfo.error" type="error" :closable="false" show-icon class="inner-alert">
          <div class="alert-body">{{ esInfo.error }}</div>
        </el-alert>
      </div>

      <!-- Canal 采集 -->
      <div class="health-block">
        <div class="health-title">
          <span>Canal 采集</span>
          <el-tag :type="switches.collectEnabled ? 'success' : 'info'" size="small">
            {{ switches.collectEnabled ? '采集已启用' : '采集未启用' }}
          </el-tag>
          <el-tag
            v-if="canalServer"
            :type="canalServer.ok ? 'success' : 'danger'"
            size="small"
            effect="plain"
          >
            Server{{ canalServer.ok ? '连通' : '不通' }}
          </el-tag>
          <span class="health-hint">累计值重启清零；窗口增量为近 60s</span>
        </div>

        <!-- 链路活性：回答「到底有没有在采集」 -->
        <div class="sub-title">链路活性</div>
        <el-descriptions :column="4" border size="small" class="metric-desc">
          <el-descriptions-item label="收到事件">{{ metric('eventsReceivedTotal') }}</el-descriptions-item>
          <el-descriptions-item label="最近事件">{{ agoText(canalInfo.lastEventAgeSeconds) }}</el-descriptions-item>
          <el-descriptions-item label="最近写入成功">{{ agoText(canalInfo.lastFlushAgeSeconds) }}</el-descriptions-item>
          <el-descriptions-item label="Canal Server">{{ (canalServer && canalServer.server) || '-' }}</el-descriptions-item>
        </el-descriptions>

        <!-- 吞吐与积压 -->
        <div class="sub-title">吞吐与积压</div>
        <el-descriptions :column="4" border size="small" class="metric-desc">
          <el-descriptions-item label="近 60s 成功">
            <span :class="{ 'muted-text': !inspectionRan }">
              {{ inspectionRan ? metric('windowSuccessDelta') : '未运行' }}
            </span>
          </el-descriptions-item>
          <el-descriptions-item label="近 60s 失败">
            <span :class="{ 'danger-text': (canalInfo.windowFailureDelta || 0) > 0, 'muted-text': !inspectionRan }">
              {{ inspectionRan ? metric('windowFailureDelta') : '未运行' }}
            </span>
          </el-descriptions-item>
          <el-descriptions-item label="平均延迟">{{ latencyText }}</el-descriptions-item>
          <el-descriptions-item label="P95 延迟">{{ p95LatencyText }}</el-descriptions-item>
          <el-descriptions-item label="死信积压">
            <span :class="{ 'danger-text': (canalInfo.deadLetterSize || 0) > 0 }">
              {{ metric('deadLetterSize') }}
            </span>
          </el-descriptions-item>
          <el-descriptions-item label="批量缓冲">{{ metric('batchBufferSize') }}</el-descriptions-item>
          <el-descriptions-item label="累计成功">{{ metric('successTotal') }}</el-descriptions-item>
          <el-descriptions-item label="累计失败">{{ metric('failureTotal') }}</el-descriptions-item>
        </el-descriptions>

        <!-- 数据水位：MySQL 与 ES 的水位差（有符号：正数=ES 落后，负数=ES 超前） -->
        <div class="sub-title">
          数据水位（兜底巡检每 60s 比对一次）
          <span class="muted-text">· 正数=ES 落后，负数=ES 超前</span>
          <span v-if="!inspectionRan" class="muted-text">· 巡检未运行</span>
        </div>
        <el-descriptions :column="4" border size="small" class="metric-desc">
          <el-descriptions-item label="商品主键水位差">
            <span :class="diffClass(watermark.productIdLag, PRODUCT_ID_LAG_THRESHOLD)">
              {{ diffText(watermark.productIdLag, ' 条') }}
            </span>
          </el-descriptions-item>
          <el-descriptions-item label="商品时间水位差">
            <span :class="diffClass(watermark.productTimeLagMinutes, TIME_LAG_THRESHOLD_MINUTES)">
              {{ diffText(watermark.productTimeLagMinutes, ' 分钟') }}
            </span>
          </el-descriptions-item>
          <el-descriptions-item label="分类主键水位差">
            <span :class="diffClass(watermark.categoryIdLag, CATEGORY_ID_LAG_THRESHOLD)">
              {{ diffText(watermark.categoryIdLag, ' 条') }}
            </span>
          </el-descriptions-item>
          <el-descriptions-item label="上次巡检">
            <span :class="{ 'muted-text': !inspectionRan }">
              {{ inspectionRan ? timeText(watermark.lastInspectAt) : '未运行' }}
            </span>
          </el-descriptions-item>
          <el-descriptions-item label="商品巡检" :span="2">
            {{ watermark.productState || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="分类巡检" :span="2">
            {{ watermark.categoryState || '-' }}
          </el-descriptions-item>
        </el-descriptions>

        <el-alert v-if="canalInfo.error" type="error" :closable="false" show-icon class="inner-alert">
          <div class="alert-body">{{ canalInfo.error }}</div>
        </el-alert>
        <el-alert v-else-if="!switches.collectEnabled" type="warning" :closable="false" show-icon class="inner-alert">
          <div class="alert-body">
            采集未启用，ES 中的商品/分类数据不会更新。如需启用请打开「启用采集」开关并重启后端。
          </div>
        </el-alert>
        <el-alert
          v-else-if="canalServer && canalServer.ok === false"
          type="error"
          :closable="false"
          show-icon
          class="inner-alert"
        >
          <template #title>Canal Server 不可达</template>
          <div class="alert-body">
            {{ canalServer.server }} 连接失败：{{ canalServer.error }}。请确认 Canal Server 已启动、地址端口正确。
          </div>
        </el-alert>
        <el-alert v-if="!inspectionRan" type="info" :closable="false" show-icon class="inner-alert">
          <template #title>数据水位与窗口增量暂无数据</template>
          <div class="alert-body">
            这两项由后端定时任务每 60s 产生，当前该任务未运行。本地默认
            <b>app.scheduling.enabled=false</b>（避免十几个定时任务占满连接池），因此不会产生；
            如需查看，请将其设为 true 并重启后端。其余指标为实时值，不受影响。
          </div>
        </el-alert>
        <el-alert v-if="canalIdleWarning" type="warning" :closable="false" show-icon class="inner-alert">
          <template #title>采集已启用但未收到 binlog 事件</template>
          <div class="alert-body">{{ canalIdleWarning }}</div>
        </el-alert>
        <el-alert v-if="lastErrorText" type="warning" :closable="false" show-icon class="inner-alert">
          <template #title>最近一次同步失败</template>
          <div class="alert-body">
            {{ canalInfo.lastErrorOperation || '-' }} · {{ timeText(canalInfo.lastErrorAt) }} · {{ canalInfo.lastError }}
            事件已转入死信队列，由定时任务自动重试。
          </div>
        </el-alert>
        <el-alert
          v-if="(canalInfo.discardedTotal || 0) > 0"
          type="error"
          :closable="false"
          show-icon
          class="inner-alert"
        >
          <template #title>存在数据丢失风险</template>
          <div class="alert-body">
            死信重试超限被永久丢弃 {{ canalInfo.discardedTotal }} 条。请排查后调用全量同步接口修复。
          </div>
        </el-alert>
        <el-alert v-if="refillText" type="warning" :closable="false" show-icon class="inner-alert">
          <template #title>检测到同步停摆并已自动补齐</template>
          <div class="alert-body">{{ refillText }}</div>
        </el-alert>
      </div>

      <!-- 生效开关 -->
      <div class="health-block">
        <div class="health-title">
          <span>当前生效开关</span>
          <span class="health-hint">运行时读取，保存即刻生效，无需重启任何端</span>
        </div>
        <div class="switch-tags">
          <el-tag :type="switches.collectEnabled ? 'success' : 'info'">采集：{{ onOff(switches.collectEnabled) }}</el-tag>
          <el-tag :type="switches.esEnabled ? 'success' : 'info'">ES 查询：{{ onOff(switches.esEnabled) }}</el-tag>
          <el-tag :type="switches.productEnabled ? 'success' : 'info'">商品索引：{{ onOff(switches.productEnabled) }}</el-tag>
          <el-tag :type="switches.categoryEnabled ? 'success' : 'info'">分类索引：{{ onOff(switches.categoryEnabled) }}</el-tag>
          <el-tag :type="switches.mysqlFallbackEnabled ? 'success' : 'info'">
            查询降级：{{ onOff(switches.mysqlFallbackEnabled) }}
          </el-tag>
          <el-tag :type="fullSyncTagType">全量同步：{{ fullSyncTagText }}</el-tag>
        </div>
      </div>
    </template>
  </el-card>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { getEsCollectHealth } from '@/api'

const AUTO_REFRESH_MS = 30000
// 水位告警阈值，与后端 CanalEsFallbackTask 保持一致
const PRODUCT_ID_LAG_THRESHOLD = 2000
const CATEGORY_ID_LAG_THRESHOLD = 200
const TIME_LAG_THRESHOLD_MINUTES = 30
// 采集已启用但超过该时长未收到事件，视为疑似停摆
const NO_EVENT_WARN_SECONDS = 600

const healthLoading = ref(false)
const health = ref(null)
const autoRefresh = ref(false)
const updatedAt = ref(0)

let refreshTimer = null

const esInfo = computed(() => (health.value && health.value.es) || {})
const canalInfo = computed(() => (health.value && health.value.canal) || {})
const switches = computed(() => (health.value && health.value.switches) || {})
const canalServer = computed(() => canalInfo.value.server || null)
const watermark = computed(() => canalInfo.value.watermark || {})

const updatedAtText = computed(() => formatTime(updatedAt.value))

// 已保存地址与运行中地址不一致 → 提示需重启
const addressPendingRestart = computed(() => {
  const running = (esInfo.value.url || '').trim()
  const saved = (esInfo.value.configuredUrl || '').trim()
  return !!running && !!saved && running !== saved
})

const latencyText = computed(() => {
  const seconds = canalInfo.value.avgLatencySeconds
  return seconds === null || seconds === undefined ? '-' : `${Number(seconds).toFixed(2)} s`
})

const p95LatencyText = computed(() => {
  const seconds = canalInfo.value.p95LatencySeconds
  return seconds === null || seconds === undefined ? '-' : `${Number(seconds).toFixed(2)} s`
})

/** 采集已启用却长时间没有事件进来 —— 「在不在采」的核心提示 */
const canalIdleWarning = computed(() => {
  if (!switches.value.collectEnabled) return ''
  const age = canalInfo.value.lastEventAgeSeconds
  if (age === null || age === undefined) {
    return '自本次后端启动以来从未收到 binlog 事件。请确认 Canal Server 已启动、MySQL 已开启 binlog，'
      + '且订阅 filter 覆盖 sys_product / product_category；若期间确实无任何业务变更则属正常。'
  }
  if (Number(age) > NO_EVENT_WARN_SECONDS) {
    return `已 ${agoText(age)}未收到 binlog 事件。若业务表确有变更，说明 Canal 采集已停摆`
      + '（客户端断连、位点异常或开关未生效），请检查 Canal Server 与后端日志。'
  }
  return ''
})

const lastErrorText = computed(() => canalInfo.value.lastError || '')

/**
 * 后端兜底巡检是否至少跑过一次。
 *
 * 水位与「近 60s 增量」都由后端定时任务每 60s 产生；本地默认 app.scheduling.enabled=false
 * 会关闭全部定时任务，此时它们不会有值。这里据此显示「未运行」，
 * 而不是显示 0 让人误判成「采集了 0 条」。
 */
const inspectionRan = computed(() => (watermark.value.lastInspectAt || 0) > 0)

/** 全量同步状态：执行中 > 已开启（空闲） > 关闭 */
const fullSyncTagText = computed(() => {
  if (switches.value.fullSyncRunning) return '执行中'
  return switches.value.fullSyncEnabled ? '已开启' : '关'
})

const fullSyncTagType = computed(() => {
  if (switches.value.fullSyncRunning) return 'warning'
  return switches.value.fullSyncEnabled ? 'success' : 'info'
})

const refillText = computed(() => {
  const w = watermark.value
  // lastRefillAt 后端是 Long，会被全局序列化成字符串；字符串 "0" 在 JS 中为真值，
  // 必须先转数字再判断，否则从未发生补齐时也会渲染出「补齐 0 条 / 原因 -」这种无意义内容。
  const at = Number(w.lastRefillAt)
  if (!Number.isFinite(at) || at <= 0) return ''
  // lastRefillAt 现在也会记录「补写 0 条」的失败尝试（锁被占用 / 未查到数据），
  // 只有真正补到数据才渲染「已自动补齐」告警，避免出现「已自动补写 0 条」的误导。
  const count = Number(w.lastRefillCount)
  if (!Number.isFinite(count) || count <= 0) return ''
  const target = w.lastRefillTarget === 'products'
    ? '商品'
    : (w.lastRefillTarget === 'product_category' ? '分类' : '商品/分类')
  return `${timeText(at)} 兜底巡检发现${target}同步停摆（${w.lastRefillReason || '未知原因'}），`
    + `已按主键区间自动补写 ${Number(w.lastRefillCount) || 0} 条到 ES；`
    + `累计已补齐 ${Number(w.refillTotal) || 0} 条。`
})

// 时间戳可能被后端序列化为字符串（全局 ToStringSerializer(Long)），需先转数字
function formatTime(timestamp) {
  const value = typeof timestamp === 'string' ? Number(timestamp) : timestamp
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const pad = (n) => String(n).padStart(2, '0')
  return `${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function numberText(value, unit) {
  if (value === null || value === undefined || value === '') return '-'
  return unit ? `${value} ${unit}` : String(value)
}

function metric(key) {
  const value = canalInfo.value[key]
  return value === null || value === undefined ? '-' : String(value)
}

/** 距今多久（入参为秒）；null/undefined 表示从未发生 */
function agoText(seconds) {
  if (seconds === null || seconds === undefined) return '从未'
  const value = Number(seconds)
  if (!Number.isFinite(value)) return '-'
  if (value < 60) return `${value} 秒前`
  if (value < 3600) return `${Math.floor(value / 60)} 分钟前`
  if (value < 86400) return `${Math.floor(value / 3600)} 小时前`
  return `${Math.floor(value / 86400)} 天前`
}

function timeText(timestamp) {
  return formatTime(timestamp) || '-'
}

/**
 * 水位差是<b>有符号</b>值（MySQL − ES），不是单向的滞后量：
 * 正数 = ES 落后于 MySQL（真正的滞后风险），负数 = ES 超前于 MySQL（数据源可能不一致）。
 * 所以展示时必须带方向，只写「滞后」会让负数无法解释。
 */
function diffText(value, unit) {
  if (value === null || value === undefined) return '-'
  const n = Number(value)
  if (!Number.isFinite(n)) return '-'
  if (n === 0) return `0${unit}（对齐）`
  const abs = Math.abs(n).toLocaleString('zh-CN')
  return `${abs}${unit}（${n > 0 ? 'ES 落后' : 'ES 超前'}）`
}

/** 落后超阈值=红；超前超阈值=橙（同样是异常，只是方向相反）；小偏差=常规色 */
function diffClass(value, threshold) {
  if (value === null || value === undefined) return { 'muted-text': true }
  const n = Number(value)
  if (!Number.isFinite(n)) return {}
  if (n >= threshold) return { 'danger-text': true }
  if (n <= -threshold) return { 'warn-text': true }
  return {}
}

function onOff(value) {
  return value ? '开' : '关'
}

function esStatusTag(status) {
  if (status === 'green') return 'success'
  if (status === 'yellow') return 'success'
  if (status === 'red') return 'danger'
  return 'info'
}

function esStatusText(status) {
  if (status === 'green') return 'green 正常'
  if (status === 'yellow') return '单节点可用'
  if (status === 'red') return 'red 异常'
  return '不可达'
}

async function loadHealth() {
  healthLoading.value = true
  try {
    const res = await getEsCollectHealth()
    const data = (res && res.data && res.data.data) || null
    health.value = data
    updatedAt.value = (data && data.updatedAt) || Date.now()
  } catch (error) {
    console.error('获取健康状态失败:', error)
  } finally {
    healthLoading.value = false
  }
}

watch(autoRefresh, (enabled) => {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
  if (enabled) {
    refreshTimer = setInterval(loadHealth, AUTO_REFRESH_MS)
  }
})

onMounted(() => {
  loadHealth()
})

onUnmounted(() => {
  if (refreshTimer) {
    clearInterval(refreshTimer)
    refreshTimer = null
  }
})

// 供父页面（es-collect）在保存配置后主动触发刷新，避免切回健康监控时数据陈旧
defineExpose({ loadHealth })
</script>

<style lang="scss" scoped>
.health-card {
  margin-bottom: 16px;

  .card-header {
    display: flex;
    align-items: center;
    justify-content: space-between;

    .card-header-left {
      display: inline-flex;
      align-items: center;
      gap: 8px;

      .card-title {
        font-size: 15px;
        font-weight: 600;
      }

      .updated-text {
        font-size: 12px;
        color: #909399;
      }
    }

    .header-actions {
      display: inline-flex;
      align-items: center;
      gap: 12px;
    }
  }

  .health-block {
    margin-bottom: 18px;

    &:last-child {
      margin-bottom: 0;
    }

    .health-title {
      display: flex;
      align-items: center;
      gap: 8px;
      margin-bottom: 10px;
      font-size: 14px;
      font-weight: 600;
      color: #303133;

      .health-hint {
        font-size: 12px;
        font-weight: 400;
        color: #909399;
      }
    }

    .sub-title {
      margin: 10px 0 8px;
      font-size: 13px;
      font-weight: 600;
      color: #606266;
    }

    .metric-desc {
      margin-bottom: 10px;
    }

    .danger-text {
      color: #f56c6c;
      font-weight: 600;
    }

    .muted-text {
      color: #909399;
    }

    .warn-text {
      color: #e6a23c;
      font-weight: 600;
    }
  }

  .switch-tags {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }

  .inner-alert {
    margin-bottom: 10px;

    .alert-body {
      font-size: 13px;
      line-height: 20px;
      word-break: break-all;
    }
  }
}
</style>
