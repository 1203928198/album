<template>
  <div class="huifu-config-container">
    <el-form :model="configForm" label-width="180px" label-position="left" autocomplete="off">
      <!-- 隐藏字段防止浏览器自动填充 -->
      <input type="text" style="display:none" />
      <input type="password" style="display:none" />

      <el-alert
        title="汇付天下SDK配置，用于商户进件、支付等功能"
        type="info"
        :closable="false"
        style="margin-bottom: 20px;"
      />

      <el-form-item label="渠道商号">
        <el-input v-model="configForm.sysId" placeholder="请输入汇付渠道商商户号" style="width: 400px;"
                  autocomplete="off" />
        <div style="color: #909399; font-size: 12px; margin-top: 4px;">汇付天下渠道商商户号</div>
      </el-form-item>

      <el-form-item label="产品ID">
        <el-input v-model="configForm.productId" placeholder="请输入汇付产品ID" style="width: 400px;"
                  autocomplete="off" />
      </el-form-item>

      <el-form-item label="RSA签名私钥">
        <el-input v-model="configForm.rsaPrivateKey" type="textarea" :rows="4" placeholder="请输入RSA签名私钥" style="width: 400px;"
                  autocomplete="off" />
        <div style="color: #909399; font-size: 12px; margin-top: 4px;">汇付接口RSA签名私钥（PEM格式）</div>
      </el-form-item>

      <el-form-item label="RSA验签公钥">
        <el-input v-model="configForm.rsaPublicKey" type="textarea" :rows="4" placeholder="请输入RSA验签公钥" style="width: 400px;"
                  autocomplete="off" />
        <div style="color: #909399; font-size: 12px; margin-top: 4px;">汇付接口RSA验签公钥（PEM格式）</div>
      </el-form-item>

      <el-form-item label="调试模式">
        <el-switch v-model="configForm.debug"
                   active-value="true"
                   inactive-value="false" />
        <span style="margin-left: 10px; color: #909399; font-size: 14px;">开启后输出详细日志</span>
      </el-form-item>

      <el-form-item label="运行环境">
        <el-radio-group v-model="configForm.proMode">
          <el-radio label="sandbox">沙箱测试</el-radio>
          <el-radio label="prod">生产环境</el-radio>
        </el-radio-group>
      </el-form-item>

      <el-form-item>
        <el-button type="primary" @click="handleSave">保存设置</el-button>
      </el-form-item>
    </el-form>
  </div>
</template>

<script setup>
import { reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { addSystemConfig, getSystemConfig } from '@/api'

const configForm = reactive({
  sysId: '',
  productId: '',
  rsaPrivateKey: '',
  rsaPublicKey: '',
  debug: 'false',
  proMode: 'sandbox'
})

// 加载配置 group=11
const fetchConfigs = () => {
  getSystemConfig(11).then(res => {
    if (res.data && res.data.code === 200 && res.data.data) {
      res.data.data.forEach(item => {
        switch (item.configKey) {
          case 'huifu_sys_id':
            configForm.sysId = item.configValue || ''
            break
          case 'huifu_product_id':
            configForm.productId = item.configValue || ''
            break
          case 'huifu_rsa_private_key':
            configForm.rsaPrivateKey = item.configValue || ''
            break
          case 'huifu_rsa_public_key':
            configForm.rsaPublicKey = item.configValue || ''
            break
          case 'huifu_debug':
            configForm.debug = item.configValue || 'false'
            break
          case 'huifu_pro_mode':
            configForm.proMode = item.configValue || 'sandbox'
            break
        }
      })
    }
  }).catch(error => {
    console.error('获取汇付SDK配置失败:', error)
  })
}

// 保存所有设置
const handleSave = () => {
  const saveData = [
    { configKey: 'huifu_sys_id', configValue: configForm.sysId },
    { configKey: 'huifu_product_id', configValue: configForm.productId },
    { configKey: 'huifu_rsa_private_key', configValue: configForm.rsaPrivateKey },
    { configKey: 'huifu_rsa_public_key', configValue: configForm.rsaPublicKey },
    { configKey: 'huifu_debug', configValue: configForm.debug },
    { configKey: 'huifu_pro_mode', configValue: configForm.proMode }
  ]

  addSystemConfig(saveData).then(res => {
    if (res.data && res.data.code === 200) {
      ElMessage.success('设置保存成功')
    }
  }).catch(error => {
    ElMessage.error('设置保存失败: ' + error.message)
  })
}

onMounted(() => {
  fetchConfigs()
})
</script>

<style scoped>
.huifu-config-container {
  padding: 10px;
}
</style>
