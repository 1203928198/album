<template>
  <div class="withdraw-instructions-page">
    <h2>提现说明配置</h2>

    <el-card class="config-card" v-loading="loading">
      <template #header>自营提现</template>
      <el-form :model="form" label-width="100px">
        <el-form-item label="弹窗展示">
          <el-switch v-model="form.selfEnabled" active-text="开启" inactive-text="关闭" />
        </el-form-item>
        <el-form-item label="弹窗频次">
          <el-select v-model="form.selfFrequency">
            <el-option label="仅弹一次" value="ONCE" />
            <el-option label="每次登录一次" value="LOGIN" />
            <el-option label="每次" value="ALWAYS" />
          </el-select>
        </el-form-item>
        <el-form-item label="提现说明">
          <el-input v-model="form.selfInstructions" type="textarea" :rows="5" maxlength="5000"
            show-word-limit class="instructions-input" />
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="config-card" v-loading="loading">
      <template #header>佣金提现</template>
      <el-form :model="form" label-width="100px">
        <el-form-item label="弹窗展示">
          <el-switch v-model="form.commissionEnabled" active-text="开启" inactive-text="关闭" />
        </el-form-item>
        <el-form-item label="弹窗频次">
          <el-select v-model="form.commissionFrequency">
            <el-option label="仅弹一次" value="ONCE" />
            <el-option label="每次登录一次" value="LOGIN" />
            <el-option label="每次" value="ALWAYS" />
          </el-select>
        </el-form-item>
        <el-form-item label="提现说明">
          <el-input v-model="form.commissionInstructions" type="textarea" :rows="5" maxlength="5000"
            show-word-limit class="instructions-input" />
        </el-form-item>
      </el-form>
    </el-card>

    <div class="actions">
      <el-button type="primary" :loading="saving" :disabled="!loaded" @click="saveConfig">保存设置</el-button>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getWithdrawInstructionsConfig, updateWithdrawInstructionsConfig } from '@/api'

const form = reactive({
  selfEnabled: true,
  selfFrequency: 'ALWAYS',
  selfInstructions: '',
  commissionEnabled: true,
  commissionFrequency: 'ALWAYS',
  commissionInstructions: ''
})
const loading = ref(false)
const saving = ref(false)
const loaded = ref(false)

const loadConfig = async () => {
  loading.value = true
  try {
    const res = await getWithdrawInstructionsConfig()
    if (res.data?.code !== 200 || !res.data.data) throw new Error(res.data?.message || '加载失败')
    Object.assign(form, res.data.data)
    loaded.value = true
  } catch (error) {
    ElMessage.error(error.message || '加载提现说明配置失败')
  } finally {
    loading.value = false
  }
}

const saveConfig = async () => {
  if (!loaded.value) return
  saving.value = true
  try {
    const res = await updateWithdrawInstructionsConfig({ ...form })
    if (res.data?.code !== 200) throw new Error(res.data?.message || '保存失败')
    ElMessage.success('保存成功')
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(loadConfig)
</script>

<style lang="scss" scoped>
.withdraw-instructions-page {
  h2 { margin: 0 0 20px; font-size: 20px; font-weight: 500; }
  .config-card { margin-bottom: 20px; }
  .instructions-input { width: 600px; max-width: 100%; }
  .actions { display: flex; justify-content: flex-end; }
}
</style>
