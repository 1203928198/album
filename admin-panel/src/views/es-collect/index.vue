<template>
  <div class="es-collect-container">
    <!-- 顶部操作条：常驻吸顶，切到任意分组都能刷新 / 测试 / 保存 -->
    <div class="page-toolbar">
      <div class="toolbar-left">
        <span class="page-title">ES 采集配置</span>
        <el-tag v-if="group" type="info" size="small" effect="plain">分组 {{ group }}</el-tag>
        <el-tag v-if="changedCount" type="danger" size="small" effect="dark">
          {{ changedCount }} 项未保存
        </el-tag>
        <span v-else class="toolbar-hint">无未保存修改</span>
      </div>
      <div class="toolbar-right">
        <el-button :loading="loading" @click="loadConfig">刷新</el-button>
        <el-button :loading="testing" :disabled="!!loadError" @click="handleTest">测试连接</el-button>
        <el-button
          type="primary"
          :loading="saving"
          :disabled="!params.length || !!loadError"
          @click="handleSave"
        >保存{{ changedCount ? `（${changedCount} 项）` : '' }}</el-button>
      </div>
    </div>

    <!-- 生效方式说明：默认一行，详情收进弹层，避免顶部占用过多高度 -->
    <div class="notice-strip">
      <el-icon class="notice-icon"><InfoFilled /></el-icon>
      <span class="notice-text">
        配置存于 system_config（分组 {{ group || 17 }}）。连接类与 Canal 参数保存后需重启
        <b>后端 Java 服务</b>才生效；运行时开关保存即刻生效。
      </span>
      <el-popover placement="bottom-end" :width="520" trigger="click">
        <template #reference>
          <el-button link type="primary" size="small">详情</el-button>
        </template>
        <div class="notice-detail">
          <p>
            需要重启的是<b>后端 Java 服务（my-shop-backend）</b>，不是 ES 集群 / Canal Server。
            连接类与 Canal 采集类参数由 Spring / Canal 在<b>启动期</b>绑定，保存后需重启后端 Java 服务才生效。
          </p>
          <p>
            <b>ES 集群与 Canal Server 是独立进程，不需要也不应该被重启</b>；管理端、小程序端同样无需重启。
          </p>
          <p>运行时开关由 ElasticsearchConfig 实时读取，保存即刻生效。每个配置项上均已标注其生效方式。</p>
        </div>
      </el-popover>
    </div>

    <!-- 本次改动中需要重启的项：单行提示，名称过长时省略 -->
    <div v-if="changedRestartParams.length" class="notice-strip is-warning">
      <el-icon class="notice-icon"><WarningFilled /></el-icon>
      <span class="notice-text">
        {{ changedRestartParams.length }} 项改动需重启后端 Java 服务后生效：
        <b>{{ changedRestartNamesText }}</b>
      </span>
      <el-tooltip content="ES 集群、Canal Server、管理端、小程序端均无需重启" placement="top">
        <el-icon class="notice-icon notice-help"><QuestionFilled /></el-icon>
      </el-tooltip>
    </div>

    <el-alert v-if="loadError" type="error" :closable="false" show-icon class="state-alert">
      <template #title>加载失败</template>
      <div class="alert-body">{{ loadError }}</div>
    </el-alert>

    <el-alert v-if="saveError" type="error" :closable="false" show-icon class="state-alert">
      <template #title>保存失败</template>
      <div class="alert-body">{{ saveError }}</div>
    </el-alert>

    <el-card v-loading="loading" element-loading-text="配置加载中..." shadow="never" class="main-card">
      <!-- 健康监控与三个配置分组平铺为标签页：同屏只渲染一组，避免页面被拉长 -->
      <el-tabs v-model="activeTab" class="section-tabs" @tab-change="onTabChange">
        <el-tab-pane name="health">
          <template #label>
            <span class="tab-label">健康监控</span>
          </template>
          <div class="health-pane">
            <es-health-monitor ref="healthMonitor" />
          </div>
        </el-tab-pane>

        <el-tab-pane v-for="section in sections" :key="section.group" :name="section.group">
          <template #label>
            <span class="tab-label">
              {{ section.title }}
              <el-tag v-if="section.changedCount" type="danger" size="small" effect="dark" round>
                {{ section.changedCount }}
              </el-tag>
              <span v-else class="tab-count">{{ section.params.length }}</span>
            </span>
          </template>

          <div class="section-header">
            <span class="section-title">{{ section.title }}</span>
            <el-tag v-if="section.restartRequired" type="warning" size="small" effect="plain">
              含需重启项 → 需重启{{ section.restartTarget }}
            </el-tag>
            <el-tag v-else type="success" size="small" effect="plain">保存即生效</el-tag>
            <span class="section-count">共 {{ section.params.length }} 项</span>
          </div>

          <el-form :model="form" label-position="top" class="config-form">
            <el-row :gutter="12" class="param-grid">
              <el-col
                v-for="param in section.params"
                :key="param.key"
                :xs="24"
                :sm="24"
                :md="section.cols.md"
                :lg="section.cols.lg"
                :xl="section.cols.xl"
                class="param-col"
              >
                <el-form-item
                  class="param-form-item"
                  :class="{ 'is-changed': isChanged(param) }"
                  :for="param.type === 'bool' ? '' : undefined"
                >
                  <template #label>
                    <div class="param-label">
                      <div class="param-label-row">
                        <el-tooltip
                          :content="param.description || param.key"
                          placement="top-start"
                          :show-after="150"
                        >
                          <span class="param-name-wrap">
                            <span class="name-text">{{ param.name }}</span>
                            <el-icon class="question-icon"><QuestionFilled /></el-icon>
                          </span>
                        </el-tooltip>
                        <!-- 生效方式收进 tooltip，原因说明也随之折叠，减少固定占高 -->
                        <el-tooltip
                          v-if="restartTarget(param)"
                          :content="`需重启：${restartTarget(param)}。${restartReason(param)}`"
                          placement="top"
                          :show-after="150"
                        >
                          <el-tag type="warning" size="small" effect="plain" class="effect-tag">需重启</el-tag>
                        </el-tooltip>
                        <el-tag v-else type="success" size="small" effect="plain" class="effect-tag">
                          即生效
                        </el-tag>
                        <el-tag v-if="isChanged(param)" type="danger" size="small" effect="dark">
                          已修改
                        </el-tag>
                      </div>
                      <div class="param-key">{{ param.key }}</div>
                    </div>
                  </template>

                  <div class="param-control">
                    <el-input-number
                      v-if="param.type === 'number'"
                      v-model="form[param.key]"
                      :min="param.min"
                      :max="param.max"
                      :precision="0"
                      controls-position="right"
                      class="number-input"
                      placeholder="请输入"
                    />
                    <el-switch
                      v-else-if="param.type === 'bool'"
                      v-model="form[param.key]"
                      active-text="开启"
                      inactive-text="关闭"
                      class="core-only-switch"
                    />
                    <!--
                      autocomplete 必须显式声明：浏览器密码管理器会静默填充账号/密码框，
                      导致用户什么都没做却被判定为「已修改」（密码框显示圆点，用户看不出来）。
                      new-password 阻止填充，不影响手动输入。
                    -->
                    <el-input
                      v-else
                      v-model="form[param.key]"
                      :show-password="param.type === 'password'"
                      :autocomplete="param.type === 'password' ? 'new-password' : 'off'"
                      :placeholder="param.type === 'password' ? '留空表示不修改' : '请输入'"
                      class="text-input"
                    />

                    <div class="param-meta">
                      <span class="meta-item">默认：{{ param.defaultValue || '（空）' }}</span>
                      <span v-if="param.type === 'number'" class="meta-item">
                        范围：{{ param.min }} ~ {{ param.max }}
                      </span>
                      <el-tooltip
                        v-if="param.source === 'default'"
                        content="该参数尚未入库，生效值为内置默认；保存后写入库配置"
                        placement="top"
                      >
                        <el-tag type="info" size="small" class="meta-tag">默认值</el-tag>
                      </el-tooltip>
                    </div>
                  </div>
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
        </el-tab-pane>

        <!--
          本轮全量同步结果：开启「全量同步」后可直接在此查看进度与统计。
          lazy：进页面时不要挂载它 —— 否则一进 /#/es-collect 就会在后台打 health + rounds + categories
          三个请求，再叠加 4s 一轮的宽限轮询，十几个请求把首屏和后续点击一起拖慢。
          代价是同步在后台结束时可能收不到面板的 finished 事件，由 onTabChange 补一次快照刷新。
        -->
        <el-tab-pane name="rounds" lazy>
          <template #label>
            <span class="tab-label">同步轮次</span>
          </template>
          <full-sync-round-panel :refresh-token="roundRefreshToken" @finished="loadConfig" />
        </el-tab-pane>
      </el-tabs>

      <el-empty v-if="!params.length && !loading && !loadError" description="暂无配置项" :image-size="90" />
    </el-card>

    <el-dialog v-model="testDialogVisible" title="连通性测试结果" width="620px" destroy-on-close>
      <template v-if="testResult">
        <el-descriptions title="ES 集群" :column="2" border size="small">
          <el-descriptions-item label="状态">
            <el-tag :type="testResult.es && testResult.es.ok ? 'success' : 'danger'" size="small">
              {{ testResult.es && testResult.es.ok ? '连通' : '不通' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="耗时">
            {{ numberText(testResult.es && testResult.es.responseTimeMs, 'ms') }}
          </el-descriptions-item>
          <el-descriptions-item label="运行中地址" :span="2">{{ (testResult.es && testResult.es.url) || '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="testResult.es && testResult.es.error" label="错误" :span="2">
            {{ testResult.es.error }}
          </el-descriptions-item>
        </el-descriptions>

        <el-descriptions title="Canal 服务" :column="2" border size="small" class="test-block">
          <el-descriptions-item label="状态">
            <el-tag :type="testResult.canal && testResult.canal.ok ? 'success' : 'danger'" size="small">
              {{ testResult.canal && testResult.canal.ok ? '连通' : '不通' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="耗时">
            {{ numberText(testResult.canal && testResult.canal.responseTimeMs, 'ms') }}
          </el-descriptions-item>
          <el-descriptions-item label="地址" :span="2">
            {{ (testResult.canal && testResult.canal.server) || '-' }}
          </el-descriptions-item>
          <el-descriptions-item v-if="testResult.canal && testResult.canal.error" label="错误" :span="2">
            {{ testResult.canal.error }}
          </el-descriptions-item>
        </el-descriptions>

        <el-alert type="info" :closable="false" show-icon class="inner-alert">
          <div class="alert-body">
            测试使用<b>运行中生效的配置</b>。若刚修改地址且未重启，结果仍反映旧地址，属正常现象。
          </div>
        </el-alert>
      </template>
      <template #footer>
        <el-button type="primary" @click="testDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { InfoFilled, QuestionFilled, WarningFilled } from '@element-plus/icons-vue'
import {
  getEsCollectConfig,
  saveEsCollectConfig,
  testEsCollectConnection
} from '@/api'
import EsHealthMonitor from '@/components/EsHealthMonitor.vue'
import FullSyncRoundPanel from '@/views/es-collect/components/FullSyncRoundPanel.vue'

const PASSWORD_MASK = '******'
/** 打开该开关后，保存完成即跳到「同步轮次」标签页看本轮进度与统计 */
const FULL_SYNC_ENABLED_KEY = 'es_collect_full_sync_enabled'
const SECTION_META = {
  // cols：该分组每行展示列数（24 栅格）。开关项占高小，可以更密
  connection: { title: 'ES 集群连接', order: 1, cols: { md: 12, lg: 12, xl: 8 } },
  canal: { title: 'Canal 采集', order: 2, cols: { md: 12, lg: 12, xl: 8 } },
  switch: { title: '运行时开关', order: 3, cols: { md: 12, lg: 8, xl: 6 } }
}
const DEFAULT_COLS = { md: 12, lg: 12, xl: 8 }

/**
 * 「改完要重启哪个端」。
 *
 * <p><b>重启目标只有一个：后端 Java 服务（my-shop-backend）整个进程。</b>
 * 不存在「只重启 ES 连接部分」这种粒度 —— 配置项由 Spring / Canal 在启动期绑定，
 * 改完必须重启整个 JVM 才会重新读取。</p>
 *
 * <p>注意：<b>ES 集群与 Canal Server 是独立进程，不需要也不应该被重启</b>；
 * 管理端与小程序端读的是运行时接口，同样无需重启。</p>
 *
 * <p>后端接口已逐项返回 restartRequired，前端据此判断即可，无需后端改动。</p>
 */
const RESTART_TARGET = '后端 Java 服务'

/**
 * 「为什么需要重启」—— 说明后端里哪块在启动期绑定了该参数。
 * 这只是原因说明，不代表可以只重启这一部分。
 */
const RESTART_REASON_BY_GROUP = {
  connection: 'ES 连接的地址 / 账号 / 超时由 Spring 在启动时绑定',
  canal: 'Canal 客户端与订阅规则在启动时注册'
}
// 落在 switch 分组但需要重启的特例
const RESTART_REASON_BY_KEY = {
  es_collect_enabled: 'Canal Handler 的 Bean 在启动时注册',
  es_collect_full_sync_on_boot: '启动监听器在 ApplicationReadyEvent 读取该值决定是否自动同步'
}
const RESTART_REASON_FALLBACK = '该参数由后端在启动时绑定'

const loading = ref(false)
const saving = ref(false)
const testing = ref(false)
const loadError = ref('')
const saveError = ref('')
const group = ref('')
const params = ref([])
const form = reactive({})
const initial = ref({})
const activeTab = ref('health')
const testDialogVisible = ref(false)
const testResult = ref(null)
/** 每次保存并跳转到「同步轮次」时自增，触发面板强制刷新并选中最新一轮 */
const roundRefreshToken = ref(0)
/** 健康监控子组件引用：保存配置后主动触发其刷新，避免切回健康监控标签时数据陈旧 */
const healthMonitor = ref(null)

const sections = computed(() => {
  const map = {}
  for (const param of params.value) {
    const key = param.group || 'other'
    if (!map[key]) {
      const meta = SECTION_META[key] || {}
      map[key] = {
        group: key,
        title: meta.title || key,
        cols: meta.cols || DEFAULT_COLS,
        params: [],
        changedCount: 0,
        restartRequired: false,
        restartTarget: ''
      }
    }
    map[key].params.push(param)
    if (isChanged(param)) {
      map[key].changedCount += 1
    }
    const target = restartTarget(param)
    if (target) {
      map[key].restartRequired = true
      // 同一分组内取第一个非空目标作为分组级提示
      if (!map[key].restartTarget) {
        map[key].restartTarget = target
      }
    }
  }
  return Object.values(map).sort(
    (a, b) => ((SECTION_META[a.group] || {}).order || 9) - ((SECTION_META[b.group] || {}).order || 9)
  )
})

// 连通性测试结果弹窗仍在使用
function numberText(value, unit) {
  if (value === null || value === undefined || value === '') return '-'
  return unit ? `${value} ${unit}` : String(value)
}

function extractErrorMessage(error) {
  const respMsg = error && error.response && error.response.data && error.response.data.message
  const msg = (respMsg || (error && error.message) || '').trim()
  return msg || '请求失败，请稍后重试'
}

// 表单控件值 <-> 提交值
function toControlValue(param) {
  if (param.type === 'bool') return String(param.value) === 'true'
  if (param.type === 'number') {
    const n = Number(param.value)
    return Number.isFinite(n) ? n : undefined
  }
  return param.value === null || param.value === undefined ? '' : String(param.value)
}

function toSubmitValue(param, value) {
  if (param.type === 'bool') return value ? 'true' : 'false'
  if (param.type === 'number') return value === null || value === undefined || value === '' ? '' : String(value)
  return value === null || value === undefined ? '' : String(value)
}

// 密码项：掩码视为未修改
function isChanged(param) {
  if (param.type === 'password') {
    const current = form[param.key]
    return !!current && current !== PASSWORD_MASK
  }
  return toSubmitValue(param, form[param.key]) !== (initial.value[param.key] || '')
}

const changedCount = computed(() => params.value.filter((p) => isChanged(p)).length)

/**
 * 该项改动后需要重启哪个端；返回空串表示保存即生效、无需重启。
 *
 * 重启目标统一为后端 Java 服务整个进程（不存在只重启某部分的粒度）。
 * 依据后端已返回的 restartRequired 判断。
 */
function restartTarget(param) {
  return param.restartRequired ? RESTART_TARGET : ''
}

/** 需要重启的原因（说明后端哪块在启动期绑定了该参数） */
function restartReason(param) {
  if (!param.restartRequired) return ''
  return (
    RESTART_REASON_BY_KEY[param.key] ||
    RESTART_REASON_BY_GROUP[param.group] ||
    RESTART_REASON_FALLBACK
  )
}

/** 已改动、且需要重启才生效的项 */
const changedRestartParams = computed(() => params.value.filter((p) => isChanged(p) && restartTarget(p)))

const changedRestartNamesText = computed(() => {
  const names = changedRestartParams.value.map((p) => p.name)
  const text = names.join('、')
  return names.length > 4 ? `${names.slice(0, 4).join('、')} 等 ${names.length} 项` : text
})

function applySnapshot(snapshot) {
  const payload = snapshot || {}
  const list = Array.isArray(payload.params) ? payload.params : []
  group.value = payload.group !== null && payload.group !== undefined ? String(payload.group) : ''
  params.value = list
  Object.keys(form).forEach((key) => delete form[key])
  const snapshotInitial = {}
  for (const param of list) {
    // 密码类不回填后端返回的掩码（******），否则输入框预填星号、小眼睛点开仍是星号；
    // 留空表示「不修改」，真实值由 meta「当前值」以掩码展示
    form[param.key] = param.type === 'password' ? '' : toControlValue(param)
    snapshotInitial[param.key] = param.type === 'password'
      ? (param.value ? PASSWORD_MASK : '')
      : toSubmitValue(param, toControlValue(param))
  }
  initial.value = snapshotInitial
}

async function loadConfig() {
  loading.value = true
  loadError.value = ''
  saveError.value = ''
  try {
    const res = await getEsCollectConfig()
    applySnapshot(res && res.data && res.data.data)
  } catch (error) {
    loadError.value = extractErrorMessage(error)
  } finally {
    loading.value = false
  }
}

async function handleSave() {
  const payload = {}
  // 保存前先记录「需要重启的项」，保存后 isChanged 会复位，之后就取不到了
  const restartRequiredNames = []
  for (const param of params.value) {
    if (!isChanged(param)) continue
    payload[param.key] = toSubmitValue(param, form[param.key])
    if (restartTarget(param)) {
      restartRequiredNames.push(param.name)
    }
  }
  if (!Object.keys(payload).length) {
    ElMessage.info('没有需要保存的修改')
    return
  }
  // 「全量同步」开关有变动就切到「同步轮次」：
  // 开启 → 看实时进度；关闭 → 看本轮结果（关闭即本轮结束，开关随后会由后端自动置回关闭）
  if (Object.prototype.hasOwnProperty.call(payload, FULL_SYNC_ENABLED_KEY)) {
    activeTab.value = 'rounds'
    // 跳到同步轮次后强制刷新并选中最新一轮（而非停留上一轮）
    roundRefreshToken.value++
  }
  saving.value = true
  saveError.value = ''
  try {
    const res = await saveEsCollectConfig(payload)
    const snapshot = res && res.data && res.data.data
    if (snapshot) applySnapshot(snapshot)
    // 保存后主动刷新健康监控（含「当前生效开关」），否则切回健康监控标签时数据仍是旧的
    healthMonitor.value?.loadHealth?.()
    if (restartRequiredNames.length) {
      ElMessage.success({
        message: `已保存 ${restartRequiredNames.length} 项需重启的配置，需重启后端 Java 服务后生效：${restartRequiredNames.join('、')}；ES 集群与 Canal Server 无需重启`,
        duration: 8000
      })
    } else {
      ElMessage.success('保存成功，已立即生效（无需重启）')
    }
  } catch (error) {
    saveError.value = extractErrorMessage(error)
    ElMessage.error(`保存失败：${saveError.value}`)
  } finally {
    saving.value = false
  }
}

async function handleTest() {
  testing.value = true
  try {
    const res = await testEsCollectConnection()
    testResult.value = (res && res.data && res.data.data) || null
    testDialogVisible.value = true
  } catch (error) {
    ElMessage.error(`测试失败：${extractErrorMessage(error)}`)
  } finally {
    testing.value = false
  }
}

/**
 * 切到「同步轮次」时补一次配置快照刷新。
 *
 * <p>该面板现在是 lazy 的：用户全程没打开过它时不会挂载，同步在后台结束（例如重启自动触发的
 * 那一轮）就收不到它的 finished 事件，开关页快照会停在「开启」。这里在切到该页时补一次。</p>
 *
 * <p><b>有未保存修改时必须跳过</b>：loadConfig → applySnapshot 会整体重建 form，
 * 直接调用会把用户正在编辑、还没保存的值冲掉。</p>
 */
function onTabChange(name) {
  if (name !== 'rounds') return
  if (changedCount.value) return
  loadConfig()
}

onMounted(() => {
  loadConfig()
})
</script>

<style lang="scss" scoped>
.es-collect-container {
  // 操作条吸顶：切到任意分组都能看到未保存数量并直接保存
  .page-toolbar {
    position: sticky;
    top: 0;
    z-index: 10;
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 8px 12px;
    margin-bottom: 12px;
    padding: 10px 14px;
    background: #fff;
    border: 1px solid #ebeef5;
    border-radius: 8px;
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);

    .toolbar-left {
      display: inline-flex;
      align-items: center;
      gap: 8px;

      .page-title {
        font-size: 15px;
        font-weight: 600;
      }

      .toolbar-hint {
        font-size: 12px;
        color: #909399;
      }
    }

    .toolbar-right {
      display: inline-flex;
      align-items: center;
      gap: 8px;
    }
  }

  // 单行提示条：替代原来的大块 alert
  .notice-strip {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 10px;
    padding: 8px 12px;
    font-size: 13px;
    line-height: 20px;
    color: #606266;
    background: #f4f4f5;
    border: 1px solid #e9e9eb;
    border-radius: 6px;

    .notice-icon {
      flex: none;
      font-size: 15px;
      color: #909399;
    }

    .notice-help {
      cursor: help;
    }

    .notice-text {
      flex: 1;
      min-width: 0;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;

      b {
        color: #303133;
      }
    }

    &.is-warning {
      color: #a15c00;
      background: #fdf6ec;
      border-color: #faecd8;

      .notice-icon {
        color: #e6a23c;
      }
    }
  }

  // 生效方式说明的详情（收进 popover，默认不占页面高度）
  .notice-detail {
    font-size: 13px;
    line-height: 20px;
    color: #606266;

    p {
      margin: 0 0 8px;

      &:last-child {
        margin-bottom: 0;
      }
    }

    b {
      color: #303133;
    }
  }

  .state-alert {
    margin-bottom: 10px;

    .alert-body {
      font-size: 13px;
      word-break: break-all;
    }
  }

  .main-card {
    :deep(.el-card__body) {
      padding-top: 8px;
    }
  }

  // 去掉健康监控自身卡片的外框，避免标签页内出现双层卡片
  .health-pane {
    :deep(.health-card) {
      margin-bottom: 0;
      border: none;
      box-shadow: none;
      background: transparent;
    }

    :deep(.el-card__header) {
      padding-left: 0;
      padding-right: 0;
    }

    :deep(.el-card__body) {
      padding: 0;
    }
  }

  .section-tabs {
    .tab-label {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      font-size: 14px;
    }

    .tab-count {
      padding: 0 6px;
      font-size: 12px;
      color: #909399;
      background: #f4f4f5;
      border-radius: 9px;
    }
  }

  .config-form {
    .section-header {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      gap: 8px;
      margin: 0 0 12px;
      padding-bottom: 8px;
      border-bottom: 1px solid #ebeef5;

      .section-title {
        font-size: 14px;
        font-weight: 600;
        color: #303133;
      }

      .section-count {
        font-size: 12px;
        color: #909399;
      }
    }

    .param-grid {
      margin-bottom: 4px;
    }

    .param-col {
      margin-bottom: 12px;
    }

    .param-form-item {
      margin-bottom: 0;
      padding: 10px 12px;
      background: #fafafa;
      border: 1px solid #ebeef5;
      border-radius: 8px;
      transition: background 0.2s, border-color 0.2s, box-shadow 0.2s;

      &:hover {
        background: #fff;
        border-color: #c0c4cc;
      }

      // 已改动的高亮，便于在密集网格里快速定位
      &.is-changed {
        background: #fef6f6;
        border-color: #fbc4c4;
        box-shadow: 0 0 0 2px rgba(245, 108, 108, 0.08);
      }

      :deep(.el-form-item__label) {
        width: 100%;
        padding-bottom: 4px;
      }
    }
  }

  .param-label {
    line-height: 1.35;

    .param-label-row {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      gap: 6px;

      .param-name-wrap {
        display: inline-flex;
        align-items: center;
        gap: 4px;
        cursor: help;
      }

      .name-text {
        font-size: 14px;
        font-weight: 600;
        color: #303133;
      }

      .question-icon {
        font-size: 14px;
        color: #c0c4cc;
      }

      .effect-tag {
        cursor: help;
      }
    }

    .param-key {
      margin-top: 2px;
      font-size: 12px;
      color: #a8abb2;
      word-break: break-all;
    }
  }

  .param-control {
    // 开关：仅点击开关本体可切换，点击两侧文字/上下留白不生效
    .core-only-switch {
      pointer-events: none;

      :deep(.el-switch__core) {
        pointer-events: auto;
      }
    }

    .number-input,
    .text-input {
      width: 100%;
    }

    .param-meta {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 2px 12px;
      margin-top: 6px;
      font-size: 12px;
      color: #909399;

      b {
        font-weight: 600;
        color: #606266;
      }

      .meta-tag {
        cursor: help;
      }
    }
  }

  .test-block {
    margin-top: 16px;
  }
}
</style>

