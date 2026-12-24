<template>
  <div v-loading="loading" class="text-regex-config">
    <el-alert
      v-if="loadError"
      :title="loadError"
      type="error"
      :closable="false"
      class="load-error"
    />
    <el-button v-if="loadError" :loading="loading" @click="loadConfig">重新加载</el-button>
    <template v-if="ready">
      <el-card v-for="group in groups" :key="group.key" shadow="never" class="rule-card">
        <template #header>
          <div class="group-header">
            <span class="group-title">{{ group.title }}</span>
            <el-radio-group v-model="group.mode" :disabled="saving" @change="changeMode(group)">
              <el-radio-button label="default">默认规则</el-radio-button>
              <el-radio-button label="custom">自定义规则</el-radio-button>
            </el-radio-group>
            <el-button :disabled="saving || group.mode === 'default'" @click="restoreDefault(group)">恢复默认</el-button>
          </div>
        </template>
        <p v-if="group.mode === 'default' && group.key !== 'imageContact'" class="rule-note">使用各业务链路的代码默认规则；以下仅为普通转存链路的默认规则参考。</p>
        <p v-if="group.key === 'imageContact'" class="rule-note">对图片识别出的文字匹配，任意一条命中即视为包含联系方式；二维码独立检测。保存后当前服务立即生效，其他服务最多 5 分钟生效。</p>
        <p v-if="['priceExtract', 'barcodeExtract', 'productCodeExtract'].includes(group.key)" class="rule-note">第 1 个捕获组用于提取结果。识别规则保存后当前服务立即生效，其他服务最多 5 分钟生效。</p>
        <ol class="rule-list">
          <li v-for="(rule, index) in group.mode === 'custom' ? group.custom : group.defaults" :key="index" class="rule-row">
            <span class="rule-number">{{ index + 1 }}.</span>
            <template v-if="group.mode === 'custom'">
              <el-input
                v-model="group.custom[index]"
                type="textarea"
                :autosize="{ minRows: 1, maxRows: 5 }"
                :disabled="saving"
                :aria-label="`${group.title}第${index + 1}条规则`"
                placeholder="请输入正则表达式"
              />
              <div class="rule-actions">
                <el-button :disabled="saving || index === 0" :aria-label="`上移第${index + 1}条规则`" @click="moveRule(group, index, -1)">上移</el-button>
                <el-button :disabled="saving || index === group.custom.length - 1" :aria-label="`下移第${index + 1}条规则`" @click="moveRule(group, index, 1)">下移</el-button>
                <el-button type="danger" plain :disabled="saving" :aria-label="`删除第${index + 1}条规则`" @click="group.custom.splice(index, 1)">删除</el-button>
              </div>
            </template>
            <pre v-else class="default-rule">{{ rule }}</pre>
          </li>
        </ol>
        <el-button v-if="group.mode === 'custom'" :disabled="saving" @click="group.custom.push('')">添加规则</el-button>
      </el-card>
      <el-button type="primary" :loading="saving" :disabled="!ready || loading" @click="saveConfig">保存设置</el-button>
    </template>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getTextRegexConfig, saveTextRegexConfig } from '@/api/textRegexConfig'

const groups = reactive([
  { key: 'contactMask', title: '文案联系方式屏蔽', mode: 'default', defaults: [], custom: [] },
  { key: 'priceMask', title: '描述价格屏蔽', mode: 'default', defaults: [], custom: [] },
  { key: 'priceExtract', title: '描述价格提取', mode: 'default', defaults: [], custom: [] },
  { key: 'imageContact', title: '图片联系方式匹配', mode: 'default', defaults: [], custom: [] },
  { key: 'barcodeExtract', title: '条形码识别策略', mode: 'default', defaults: [], custom: [] },
  { key: 'productCodeExtract', title: '货号识别策略', mode: 'default', defaults: [], custom: [] }
])
const loading = ref(false)
const ready = ref(false)
const saving = ref(false)
const loadError = ref('')

function resultData(response) {
  const result = response?.data
  if (result?.code !== 200 || result.success !== true) {
    throw new Error(result?.message || '请求失败')
  }
  return result.data
}

function errorMessage(error, fallback) {
  return error?.response?.data?.message || error?.message || fallback
}

async function loadConfig() {
  if (loading.value || saving.value) return
  loading.value = true
  ready.value = false
  loadError.value = ''
  try {
    const data = resultData(await getTextRegexConfig())
    const valid = groups.every(group => {
      const rules = data?.rules?.[group.key]
      const defaults = data?.defaults?.[group.key]
      return Array.isArray(defaults) && defaults.every(rule => typeof rule === 'string') &&
        (rules === null || (Array.isArray(rules) && rules.length > 0 && rules.every(rule => typeof rule === 'string')))
    })
    if (!valid) throw new Error('正则匹配配置格式错误')
    groups.forEach(group => {
      group.defaults = [...data.defaults[group.key]]
      const rules = data.rules[group.key]
      group.mode = rules === null ? 'default' : 'custom'
      group.custom = [...(rules === null ? group.defaults : rules)]
    })
    ready.value = true
  } catch (error) {
    loadError.value = errorMessage(error, '读取失败')
    ElMessage.error(loadError.value)
  } finally {
    loading.value = false
  }
}

function changeMode(group) {
  if (group.mode === 'custom' && group.custom.length === 0) {
    group.custom = group.defaults.length ? [...group.defaults] : ['']
  }
}

function restoreDefault(group) {
  group.mode = 'default'
  group.custom = [...group.defaults]
}

function moveRule(group, index, direction) {
  const target = index + direction
  if (target < 0 || target >= group.custom.length) return
  const [rule] = group.custom.splice(index, 1)
  group.custom.splice(target, 0, rule)
}

async function saveConfig() {
  if (!ready.value || loading.value || saving.value) return
  const rules = {}
  for (const group of groups) {
    if (group.mode === 'custom' && (!group.custom.length || group.custom.some(rule => !rule.trim()))) {
      ElMessage.error(`${group.title}：请至少填写一条非空规则`)
      return
    }
    rules[group.key] = group.mode === 'default' ? null : [...group.custom]
  }
  saving.value = true
  try {
    resultData(await saveTextRegexConfig({ rules }))
    ElMessage.success('设置保存成功')
  } catch (error) {
    ElMessage.error(errorMessage(error, '保存失败'))
  } finally {
    saving.value = false
  }
}

onMounted(loadConfig)
</script>

<style scoped>
.text-regex-config {
  max-width: 1200px;
  min-height: 160px;
}
.rule-card, .load-error {
  margin-bottom: 20px;
}
.group-header, .rule-row, .rule-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.group-header {
  flex-wrap: wrap;
}
.group-title {
  margin-right: auto;
  font-weight: 600;
}
.rule-note {
  margin: 0 0 16px;
  color: var(--el-text-color-regular);
}
.rule-list {
  list-style: none;
  margin: 0;
  padding: 0;
}
.rule-row {
  margin-bottom: 12px;
  align-items: flex-start;
}
.rule-number {
  min-width: 24px;
  line-height: 32px;
  color: var(--el-text-color-secondary);
}
.rule-row :deep(textarea), .default-rule {
  font-family: monospace;
}
.rule-actions {
  gap: 8px;
  flex-shrink: 0;
}
.rule-actions .el-button {
  margin-left: 0;
}
.default-rule {
  margin: 0;
  padding: 6px 10px;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  min-width: 0;
  flex: 1;
  background: var(--el-fill-color-light);
  border-radius: 4px;
  line-height: 1.5;
}
@media (max-width: 900px) {
  .rule-row {
    flex-wrap: wrap;
  }
  .rule-row .el-textarea {
    width: calc(100% - 36px);
  }
  .rule-actions {
    margin-left: 36px;
  }
}
</style>
