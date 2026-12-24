<template>
  <div class="sync-config-container">
    <el-card shadow="never" class="config-card">
      <template #header>
        <div class="card-header">
          <div class="card-header-left">
            <span class="card-title">同步参数配置</span>
            <el-tag v-if="group" type="info" size="small" class="group-tag">配置分组 {{ group }}</el-tag>
          </div>
          <div class="header-actions">
            <el-button :loading="loading" @click="loadConfig">刷新</el-button>
            <el-button
              type="primary"
              :loading="saving"
              :disabled="!params.length || !!loadError"
              @click="handleSave"
            >保存</el-button>
          </div>
        </div>
      </template>

      <!-- 说明条 -->
      <el-alert type="info" :closable="false" show-icon class="info-alert">
        <template #title>全部参数保存后动态生效，无需重建容器</template>
        <div class="alert-body">
          管理端配置存储于 system_config（组 {{ group || '16' }}）。未保存过的参数当前为内置默认值
          （source=default），保存后写入库配置并即时生效（source 变更为 db）。
          图片安全阈值与上传/下载上限由 Python 热更线程每 10 秒同步一次，最迟 10 秒内生效；
          同步限速在下一批次边界生效；Worker 的轮询间隔/批次参数在下一轮任务结束后生效。
          以上均无需重启或重建容器。为免误改线上：<b>只提交本次改动过的参数</b>。
        </div>
      </el-alert>

      <!-- 加载错误 -->
      <el-alert v-if="loadError" type="error" :closable="false" show-icon class="error-alert">
        <template #title>加载失败</template>
        <div class="alert-body">{{ loadError }}</div>
      </el-alert>

      <!-- 保存失败：展示后端返回的失败键信息 -->
      <el-alert v-if="saveError" type="error" :closable="false" show-icon class="error-alert">
        <template #title>保存失败</template>
        <div class="alert-body">{{ saveError }}</div>
      </el-alert>

      <div v-loading="loading" element-loading-text="配置加载中..." class="form-wrapper">
        <template v-if="!loadError">
          <!-- Python 侧参数（图片大小优化 / 限速）：全部热更，保存后无需重建容器 -->
          <el-alert
            v-if="pythonParams.length"
            type="warning"
            :closable="false"
            show-icon
            class="info-alert"
          >
            <template #title>Python 向量服务参数</template>
            <div class="alert-body">
              下面这些键（图片大小优化阈值、解码/下载上限、同步限速）只有 Python 向量服务消费。
              图片阈值与上传/下载上限由热更线程<b>每 10 秒</b>从 system_config 同步到运行中的
              worker 与 API 进程，<b>保存后无需重建容器</b>；同步限速在下一批次边界生效；
              Worker 轮询间隔/批次参数在下一轮任务结束后生效（空闲等待间隔越大，延迟越久）。
              此处展示的是库中保存值，未配置时显示代码默认值。
            </div>
          </el-alert>

          <el-form
            v-if="allParams.length"
            :model="form"
            label-position="top"
            class="sync-config-form"
          >
            <el-form-item v-for="param in allParams" :key="param.key" class="param-form-item">
              <template #label>
                <div class="param-label">
                  <div class="param-name">
                    <el-tooltip
                      :content="param.description || param.key"
                      placement="top-start"
                      :show-after="120"
                    >
                      <span class="name-text">{{ param.name }}</span>
                    </el-tooltip>
                    <el-tooltip
                      :content="param.description || param.key"
                      placement="top-start"
                      :show-after="120"
                    >
                      <el-icon class="question-icon"><QuestionFilled /></el-icon>
                    </el-tooltip>
                  </div>
                  <div class="param-key">
                    {{ param.key }}
                    <span v-if="param.envKey" class="param-env">（环境变量 {{ param.envKey }}）</span>
                  </div>
                </div>
              </template>

              <div class="param-control">
                <el-input-number
                  v-if="isNumericParam(param)"
                  v-model="form[param.key]"
                  :min="toNumber(param.min)"
                  :max="toNumber(param.max)"
                  :step="numberStep(param)"
                  :precision="isFloatParam(param) ? 2 : 0"
                  controls-position="right"
                  class="number-input"
                  :placeholder="param.pythonSide && param.defaultValue ? `留空=不改（Python 代码默认 ${param.defaultValue}）` : '请输入'"
                />
                <el-switch
                  v-else
                  v-model="form[param.key]"
                  active-text="开启"
                  inactive-text="关闭"
                />

                <div class="param-meta">
                  <span class="meta-item">
                    当前值：<b>{{ param.value === '' || param.value === null || param.value === undefined
                      ? `未配置（Python 代码默认 ${param.defaultValue}）`
                      : param.value }}</b>
                  </span>
                  <span class="meta-item">默认值：{{ param.defaultValue }}</span>
                  <span v-if="isNumericParam(param)" class="meta-item">
                    范围：{{ param.min }} ~ {{ param.max }}
                  </span>
                  <el-tag v-if="param.pythonSide && param.requiresRestart" type="warning" size="small">Python 侧 · 需重建容器生效</el-tag>
                  <el-tag v-else-if="param.pythonSide" type="success" size="small">Python 侧 · 10秒内热生效</el-tag>
                  <el-tooltip
                    v-if="param.source === 'default'"
                    :content="param.effectiveNote || '该参数当前未在 system_config 中配置，生效值为内置默认；保存后将写入库配置（source 变更为 db）'"
                    placement="top"
                  >
                    <el-tag type="info" size="small">使用默认值</el-tag>
                  </el-tooltip>
                  <el-tag v-else type="success" size="small">已入库配置</el-tag>
                </div>
              </div>
            </el-form-item>
          </el-form>

          <el-empty v-else-if="!loading" description="暂无同步参数" :image-size="90" />
        </template>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getImageSearchSyncConfig, saveImageSearchSyncConfig } from '@/api'

// ---------- 状态 ----------
const loading = ref(false)
const saving = ref(false)
const loadError = ref('')
const saveError = ref('')
const group = ref('')
const params = ref([])
// Python 侧参数（图片大小优化阈值/上限/限速）：与 Java 侧分开展示。
// 2026-10-19 起全部热更：图片阈值由 Python 热更线程每 10 秒同步，保存后无需重建容器。
const pythonParams = ref([])
const form = reactive({})
// 加载时的原始值快照（key → 字符串）：保存时只提交**改动过的键**，
// 避免"打开页面点保存"就把 Python 侧参数写成库值、覆盖容器环境变量。
const initialValues = reactive({})

// 表单渲染顺序：Java 侧参数在前，Python 侧参数在后（同一套控件与校验）
const allParams = computed(() => [...params.value, ...pythonParams.value])

// ---------- 工具 ----------
function isNumericParam(param) {
  const type = param && param.type
  return type !== 'bool' && type !== 'boolean'
}

function isFloatParam(param) {
  return param && param.type === 'float'
}

function toNumber(value) {
  if (value === null || value === undefined || value === '') return undefined
  const n = Number(value)
  return Number.isFinite(n) ? n : undefined
}

function numberStep(param) {
  return String(param && param.key).endsWith('_ms') ? 1000 : 1
}

function extractErrorMessage(error) {
  const respMsg = error && error.response && error.response.data && error.response.data.message
  const msg = (respMsg || (error && error.message) || '').trim()
  return msg || '请求失败，请稍后重试'
}

// 将后端快照中的字符串 value 转成表单控件值（数值/布尔）
// Python 侧参数未配置时 value 为空串 → 返回 undefined（控件留空，
// 既不改动它、也不会把它当成 0 提交；见 handleSave 的"只提交改动"逻辑）。
function parseEffectiveValue(param) {
  const text = param && param.value !== null && param.value !== undefined
    ? String(param.value).trim()
    : ''
  if (isNumericParam(param)) {
    if (!text) return undefined
    const n = Number(text)
    return Number.isFinite(n) ? n : undefined
  }
  if (!text) return undefined
  return text === 'true' || text === '1' || text === 'yes' || text === 'on'
}

// 表单值 → 提交字符串；未填写时 present=false（= 不提交该键）
function serializeParam(param) {
  const rawValue = form[param.key]
  if (isNumericParam(param)) {
    const n = rawValue === null || rawValue === undefined || rawValue === ''
      ? NaN
      : Number(rawValue)
    if (!Number.isFinite(n)) {
      return { present: false, text: '', invalid: rawValue !== undefined && rawValue !== null && rawValue !== '' }
    }
    const min = toNumber(param.min)
    const max = toNumber(param.max)
    let value = n
    if (min !== undefined && value < min) value = min
    if (max !== undefined && value > max) value = max
    return { present: true, text: String(value), invalid: false }
  }
  if (rawValue === undefined || rawValue === null) {
    return { present: false, text: '', invalid: false }
  }
  return { present: true, text: rawValue === true || rawValue === 'true' ? 'true' : 'false', invalid: false }
}

// 应用后端快照：重建 params + form，并刷新 group / source
function applySnapshot(snapshot) {
  const payload = snapshot || {}
  const list = Array.isArray(payload.params) ? payload.params : []
  const pyList = Array.isArray(payload.pythonParams) ? payload.pythonParams : []
  group.value = payload.group !== null && payload.group !== undefined ? String(payload.group) : ''
  params.value = list
  pythonParams.value = pyList
  Object.keys(form).forEach((key) => {
    delete form[key]
  })
  Object.keys(initialValues).forEach((key) => {
    delete initialValues[key]
  })
  list.concat(pyList).forEach((param) => {
    if (!param || !param.key) return
    const value = parseEffectiveValue(param)
    form[param.key] = value
    // 原始值用于"只提交改动"：与控件序列化口径一致（数值/布尔 → 字符串）
    initialValues[param.key] = value === undefined
      ? ''
      : (typeof value === 'number' ? String(value) : (value ? 'true' : 'false'))
  })
}

// ---------- 加载 ----------
async function loadConfig() {
  loading.value = true
  loadError.value = ''
  saveError.value = ''
  try {
    const res = await getImageSearchSyncConfig()
    const payload = res && res.data && res.data.data ? res.data.data : {}
    applySnapshot(payload)
  } catch (error) {
    loadError.value = extractErrorMessage(error)
  } finally {
    loading.value = false
  }
}

// ---------- 保存 ----------
// 只提交"本次改动过"的键：
//   1) 避免打开页面点一次保存就把 Python 侧参数（图片大小优化阈值/限速）写成库值，
//      从而在下次重建容器时意外覆盖环境变量（例如线上 SYNC_IMAGES_PER_SECOND=12 被写成 4）；
//   2) Java 侧参数同理：未改动就不重复写库。
async function handleSave() {
  if (!allParams.value.length) return
  const body = {}
  for (const param of allParams.value) {
    const key = param.key
    const serialized = serializeParam(param)
    if (serialized.invalid) {
      ElMessage.warning(`「${param.name}」取值无效，请输入数字`)
      return
    }
    if (!serialized.present) continue
    if (serialized.text === (initialValues[key] ?? '')) continue
    body[key] = serialized.text
  }
  if (!Object.keys(body).length) {
    ElMessage.info('没有需要保存的改动')
    return
  }

  saving.value = true
  saveError.value = ''
  try {
    const res = await saveImageSearchSyncConfig(body)
    const snapshot = res && res.data && res.data.data
    if (snapshot) {
      applySnapshot(snapshot)
    }
    const changedKeys = Object.keys(body)
    // 提示文案按"生效机制"分三档，不能统一说 10 秒（审查结论）：
    //   * 图片阈值 4 项：Python 热更线程每 10 秒重读，最迟 10 秒；
    //   * 同步限速：Worker 在**批次边界**重建令牌桶，最迟约 10 秒；
    //   * interval/batch/claim_batch：由 Worker 主循环顶部的 _refresh_hot_config 应用，
    //     而循环尾部有 sleep(interval) → 最坏延迟是 interval+10s；把 interval 设成 3600
    //     后再改 batch，要等一小时，说"10 秒内生效"会误导现场。
    const IMAGE_KEYS = [
      'sync_image_max_embed_pixels',
      'sync_image_max_pixels',
      'sync_image_download_max_bytes',
      'sync_image_upload_max_bytes'
    ]
    const RHYTHM_KEYS = ['sync_interval_seconds', 'sync_batch_size', 'sync_task_claim_batch_size']
    const hasImage = changedKeys.some((key) => IMAGE_KEYS.includes(key))
    const hasRate = changedKeys.includes('sync_images_per_second')
    const hasRhythm = changedKeys.some((key) => RHYTHM_KEYS.includes(key))
    const pythonChanged = pythonParams.value.some((param) => param && changedKeys.includes(param.key))

    let tip = '保存成功，参数即时生效（最迟一个轮询周期）'
    if (pythonChanged && (hasImage || hasRate)) {
      tip = '保存成功；图片阈值/同步限速将在 10 秒内热更生效，无需重建容器'
    }
    if (hasRhythm) {
      tip = '保存成功；Worker 轮询/批次参数在下一轮任务结束后生效（空闲等待间隔越大，延迟越久），无需重建容器'
    }
    ElMessage.success(tip)
  } catch (error) {
    saveError.value = extractErrorMessage(error)
    ElMessage.error(`保存失败：${saveError.value}`)
  } finally {
    saving.value = false
  }
}

onMounted(loadConfig)
</script>

<style lang="scss" scoped>
.sync-config-container {
  .config-card {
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
      }
    }

    .info-alert {
      margin-bottom: 14px;

      .alert-body {
        font-size: 13px;
        line-height: 20px;
      }
    }

    .error-alert {
      margin-bottom: 14px;

      .alert-body {
        font-size: 13px;
        word-break: break-all;
      }
    }

    .form-wrapper {
      min-height: 140px;
    }

    .sync-config-form {
      .param-form-item {
        margin-bottom: 0;
        padding: 16px 0;
        border-bottom: 1px dashed #ebeef5;

        &:last-child {
          border-bottom: none;
        }

        :deep(.el-form-item__label) {
          padding-bottom: 8px;
        }
      }
    }

    .param-label {
      line-height: 1.4;

      .param-name {
        display: inline-flex;
        align-items: center;
        gap: 4px;

        .name-text {
          font-size: 14px;
          font-weight: 600;
          color: #303133;
        }

        .question-icon {
          font-size: 14px;
          color: #c0c4cc;
          cursor: help;
        }
      }

      .param-key {
        margin-top: 2px;
        font-size: 12px;
        color: #909399;
        word-break: break-all;

        .param-env {
          color: #a8abb2;
        }
      }
    }

    .param-control {
      .number-input {
        width: 280px;
      }

      .param-meta {
        display: flex;
        flex-wrap: wrap;
        align-items: center;
        gap: 14px;
        margin-top: 8px;
        font-size: 12px;
        color: #909399;

        b {
          font-weight: 600;
          color: #606266;
        }
      }
    }
  }
}
</style>
