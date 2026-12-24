<template>
  <div class="payment-code-config-container">
    <el-card class="payment-code-config-card">
      <template #header>
        <div class="card-header">
          <span>收款码配置</span>
          <el-button @click="refreshList" style="margin-left: 10px;">刷新</el-button>
        </div>
      </template>

      <el-form :model="configForm" label-width="220px" label-position="left">
        <el-alert
          title="配置收款码相关的域名和服务号信息。修改后请点击保存按钮生效，请谨慎操作。"
          type="info"
          :closable="false"
          style="margin-bottom: 20px;"
        />

        <!-- 域名 -->
        <el-form-item label="域名">
          <el-input
            v-model="configForm.domain"
            placeholder="请输入域名，例如：https://example.com"
            clearable
            style="width: 400px;"
          />
          <div class="description">用于生成H5收银台收款码的域名地址，请确保域名可访问。</div>
        </el-form-item>

        <!-- 服务号应用ID -->
        <el-form-item label="服务号应用ID">
          <el-input
            v-model="configForm.appId"
            placeholder="请输入微信服务号应用ID"
            clearable
            style="width: 400px;"
          />
          <div class="description">微信公众号的AppID，用于H5收款码支付授权。</div>
        </el-form-item>

        <!-- 保存按钮 -->
        <el-form-item>
          <el-button type="primary" @click="handleSave">保存设置</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { addSystemConfig, getSystemConfig } from '@/api'

// 配置表单
const configForm = reactive({
  domain: '',
  appId: ''
})

// 加载配置（group_data = 12）
const fetchConfigList = () => {
  getSystemConfig(12).then(res => {
    if (res.data && res.data.code === 200 && res.data.data) {
      res.data.data.forEach(item => {
        switch (item.configKey) {
          case 'payment_code_domain':
            configForm.domain = item.configValue || ''
            break
          case 'payment_code_app_id':
            configForm.appId = item.configValue || ''
            break
        }
      })
    }
  }).catch(error => {
    console.error('获取收款码配置失败:', error)
    ElMessage.error('获取收款码配置失败')
  })
}

// 保存设置
const saveSettings = () => {
  const saveData = [
    {
      groupData: 12,
      configKey: 'payment_code_domain',
      configValue: configForm.domain
    },
    {
      groupData: 12,
      configKey: 'payment_code_app_id',
      configValue: configForm.appId
    }
  ]

  addSystemConfig(saveData).then(res => {
    if (res.data && res.data.code === 200) {
      ElMessage.success('设置保存成功')
    }
  }).catch(error => {
    ElMessage.error('设置保存失败: ' + error.message)
  })
}

// 处理保存按钮点击
const handleSave = () => {
  saveSettings()
}

// 刷新/重置
const refreshList = () => {
  fetchConfigList()
}

onMounted(() => {
  fetchConfigList()
})
</script>

<style lang="scss" scoped>
.payment-code-config-container {
  padding: 20px;

  .payment-code-config-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .description {
      color: #909399;
      font-size: 12px;
      margin-top: 4px;
      line-height: 1.5;
    }
  }
}
</style>
