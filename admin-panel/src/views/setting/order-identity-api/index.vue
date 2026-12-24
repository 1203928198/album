<template>
  <div class="order-identity-api-container">
    <el-card class="order-identity-api-card">
      <template #header>
        <div class="card-header">
          <span>订单实名信息 API 配置</span>
          <el-button style="margin-left: 10px;" @click="loadConfig">刷新</el-button>
        </div>
      </template>

      <el-alert
        title="仅允许配置免费服务商。收费第三方二要素核验接口不可选用。当前默认 LOCAL：本地校验姓名非空与身份证号格式/校验位。"
        type="info"
        :closable="false"
        style="margin-bottom: 20px;"
      />

      <el-form v-loading="loading" :model="form" label-width="180px" label-position="left">
        <el-form-item label="启用实名校验">
          <el-switch v-model="form.enabled" active-text="开" inactive-text="关" />
          <div class="description">关闭后仍要求买家填写实名信息，但跳过格式/校验位核验。</div>
        </el-form-item>

        <el-form-item label="服务商">
          <el-select v-model="form.provider" placeholder="请选择免费服务商" style="width: 360px;">
            <el-option
              v-for="item in providerOptions"
              :key="item.code"
              :label="item.name"
              :value="item.code"
              :disabled="item.free === false"
            >
              <span>{{ item.name }}</span>
              <span class="option-desc">{{ item.description }}</span>
            </el-option>
          </el-select>
          <div class="description">收费服务商不会出现在可选列表中。</div>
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
import { getOrderIdentityApiConfig, updateOrderIdentityApiConfig } from '@/api'

const loading = ref(false)
const saving = ref(false)
const providerOptions = ref([])
const form = reactive({
  provider: 'LOCAL',
  enabled: true
})

const loadConfig = async () => {
  loading.value = true
  try {
    const res = await getOrderIdentityApiConfig()
    const data = res?.data?.data || res?.data
    if (res?.data?.code !== 200 && res?.data?.code !== undefined) {
      ElMessage.error(res?.data?.message || '获取配置失败')
      return
    }
    const cfg = data && data.provider !== undefined ? data : (res?.data || {})
    form.provider = (cfg.provider || 'LOCAL').toUpperCase()
    form.enabled = cfg.enabled !== false
    providerOptions.value = Array.isArray(cfg.availableProviders) && cfg.availableProviders.length
      ? cfg.availableProviders.filter((p) => p && p.free !== false)
      : [{
          code: 'LOCAL',
          name: '本地校验（免费）',
          description: '校验姓名非空与身份证号格式/校验位，不调用收费第三方接口',
          free: true
        }]
  } catch (e) {
    console.error(e)
    ElMessage.error('获取订单实名 API 配置失败')
  } finally {
    loading.value = false
  }
}

const handleSave = async () => {
  if (!form.provider) {
    ElMessage.warning('请选择服务商')
    return
  }
  saving.value = true
  try {
    const res = await updateOrderIdentityApiConfig({
      provider: form.provider,
      enabled: form.enabled
    })
    if (res?.data?.code === 200 || res?.data === true || res?.data?.data === true) {
      ElMessage.success('保存成功')
      loadConfig()
    } else {
      ElMessage.error(res?.data?.message || '保存失败')
    }
  } catch (e) {
    console.error(e)
    ElMessage.error(e?.response?.data?.message || e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(loadConfig)
</script>

<style scoped>
.order-identity-api-container {
  padding: 12px;
}
.card-header {
  display: flex;
  align-items: center;
}
.description {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
}
.option-desc {
  float: right;
  color: #909399;
  font-size: 12px;
  max-width: 280px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-left: 12px;
}
</style>
