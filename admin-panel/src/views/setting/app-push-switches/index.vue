<template>
  <div class="app-push-switches-container">
    <el-card class="app-push-switches-card">
      <template #header>
        <div class="card-header">
          <span>APP 实时推送开关</span>
          <el-button style="margin-left: 10px;" @click="loadConfig">刷新</el-button>
        </div>
      </template>

      <el-alert
        title="控制 APP 交易类实时通知。下方填写极光 API 参数（MasterSecret 保存后回显为 ****）。用户设置页也可关闭交易推送。"
        type="info"
        :closable="false"
        style="margin-bottom: 20px;"
      />

      <el-form v-loading="loading" :model="form" label-width="180px" label-position="left">
        <el-form-item label="总开关">
          <el-switch v-model="form.enabled" active-text="开" inactive-text="关" />
          <div class="description">关闭后下述细分开关均不推送。</div>
        </el-form-item>

        <el-form-item label="佣金收入通知">
          <el-switch v-model="form.commissionIncome" :disabled="!form.enabled" />
          <div class="description">示例文案：您的佣金收款（0.01元）</div>
        </el-form-item>

        <el-form-item label="自营收入通知">
          <el-switch v-model="form.selfOperatedIncome" :disabled="!form.enabled" />
          <div class="description">示例文案：您的商品收款（0.01元）</div>
        </el-form-item>

        <el-form-item label="收款码收款通知">
          <el-switch v-model="form.paymentCodeIncome" :disabled="!form.enabled" />
          <div class="description">示例文案：收款码 收款（0.01元）</div>
        </el-form-item>

        <el-form-item label="允许用户接收">
          <el-switch v-model="form.allowUser" :disabled="!form.enabled" />
          <div class="description">关闭后用户无法开启交易推送，APP 也不再发送。</div>
        </el-form-item>

        <el-divider content-position="left">极光 API 参数</el-divider>
        <el-form-item label="启用极光推送">
          <el-switch v-model="jiguang.enabled" />
        </el-form-item>
        <el-form-item label="AppKey">
          <el-input v-model="jiguang.appKey" :disabled="!jiguang.enabled" style="width: 420px;" autocomplete="off" />
        </el-form-item>
        <el-form-item label="MasterSecret">
          <el-input v-model="jiguang.masterSecret" type="password" show-password :disabled="!jiguang.enabled"
            style="width: 420px;" autocomplete="new-password" placeholder="已保存时显示 ****，不改请保持" />
        </el-form-item>
        <el-form-item label="API 地址">
          <el-input v-model="jiguang.apiUrl" :disabled="!jiguang.enabled" style="width: 420px;" />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">保存设置</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { addSystemConfig, getSystemConfig, getSystemConfigByKey, getJiguangPushConfig, saveJiguangPushConfig } from '@/api'

const GROUP = 18
const loading = ref(false)
const saving = ref(false)
const form = reactive({
  enabled: false,
  commissionIncome: false,
  selfOperatedIncome: false,
  paymentCodeIncome: false,
  allowUser: true
})
const jiguang = reactive({
  enabled: false,
  appKey: '',
  masterSecret: '',
  apiUrl: 'https://api.jpush.cn/v3/push'
})

const KEY_MAP = {
  app_push_trade_enabled: 'enabled',
  app_push_commission_income: 'commissionIncome',
  app_push_self_operated_income: 'selfOperatedIncome',
  app_push_payment_code_income: 'paymentCodeIncome',
  app_push_allow_user: 'allowUser'
}

const boolFromConfig = (value) => {
  if (value == null) return false
  const s = String(value).trim().toLowerCase()
  return s === 'true' || s === '1' || s === 'yes'
}

const applyItem = (configKey, configValue) => {
  const field = KEY_MAP[configKey]
  if (field) form[field] = boolFromConfig(configValue)
}

const loadConfig = async () => {
  loading.value = true
  try {
    const res = await getSystemConfig(GROUP)
    let hit = false
    if (res.data && res.data.code === 200 && Array.isArray(res.data.data)) {
      res.data.data.forEach((item) => {
        if (KEY_MAP[item.configKey]) {
          applyItem(item.configKey, item.configValue)
          hit = true
        }
      })
    }
    // 兼容历史：配置可能未落在 group=18，按 key 再读一遍
    if (!hit) {
      await Promise.all(Object.keys(KEY_MAP).map(async (key) => {
        try {
          const r = await getSystemConfigByKey(key)
          if (r.data && r.data.code === 200) applyItem(key, r.data.data)
        } catch (e) { /* key 不存在时忽略 */ }
      }))
    }
    try {
      const jRes = await getJiguangPushConfig()
      const payload = jRes.data && jRes.data.code === 200 ? jRes.data.data : jRes.data
      if (payload) {
        jiguang.enabled = !!payload.enabled
        jiguang.appKey = payload.appKey || ''
        jiguang.masterSecret = payload.masterSecret || ''
        jiguang.apiUrl = payload.apiUrl || 'https://api.jpush.cn/v3/push'
      }
    } catch (e) {
      console.warn('加载极光配置失败', e)
    }
  } catch (e) {
    console.error(e)
    ElMessage.error('获取 APP 推送开关失败')
  } finally {
    loading.value = false
  }
}

const handleSave = () => {
  saving.value = true
  const saveData = [
    {
      groupData: GROUP,
      configKey: 'app_push_trade_enabled',
      configValue: form.enabled ? 'true' : 'false',
      name: 'APP交易推送总开关',
      configDesc: '关闭后佣金/自营/收款码推送均不发送'
    },
    {
      groupData: GROUP,
      configKey: 'app_push_commission_income',
      configValue: form.commissionIncome ? 'true' : 'false',
      name: '佣金收入推送',
      configDesc: 'APP 佣金收入实时通知'
    },
    {
      groupData: GROUP,
      configKey: 'app_push_self_operated_income',
      configValue: form.selfOperatedIncome ? 'true' : 'false',
      name: '自营收入推送',
      configDesc: 'APP 自营商品收款实时通知'
    },
    {
      groupData: GROUP,
      configKey: 'app_push_payment_code_income',
      configValue: form.paymentCodeIncome ? 'true' : 'false',
      name: '收款码收款推送',
      configDesc: 'APP 收款码收款实时通知'
    },
    {
      groupData: GROUP,
      configKey: 'app_push_allow_user',
      configValue: form.allowUser ? 'true' : 'false',
      name: '允许用户接收交易推送',
      configDesc: '关闭后用户端无法开启，APP 不再发送交易推送'
    }
  ]

  Promise.all([
    addSystemConfig(saveData),
    saveJiguangPushConfig({ ...jiguang })
  ]).then(([res]) => {
    if (res.data && res.data.code === 200) {
      ElMessage.success('保存成功')
      loadConfig()
    } else {
      ElMessage.error(res.data?.message || '保存失败')
    }
  }).catch((e) => {
    console.error(e)
    ElMessage.error(e.response?.data?.message || e.message || '保存失败')
  }).finally(() => {
    saving.value = false
  })
}

onMounted(loadConfig)
</script>

<style scoped>
.app-push-switches-container {
  padding: 12px;
}
.card-header {
  display: flex;
  align-items: center;
  font-weight: 600;
}
.description {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
}
</style>
