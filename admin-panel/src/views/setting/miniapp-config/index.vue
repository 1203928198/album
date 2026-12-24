<template>
  <div class="miniapp-config-container">

    <el-card class="config-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>App支付配置</span>
          <el-button type="primary" @click="handleLaunchSave">保存App支付配置</el-button>
        </div>
      </template>

      <el-form :model="launchForm" label-width="180px" label-position="left" autocomplete="off">
        <el-alert
          title="这里配置的是 App支付 使用的微信小程序原始ID、默认商户名和版本类型，支付桥接会优先读取这里。"
          type="info"
          :closable="false"
          style="margin-bottom: 20px;"
        />

        <el-form-item label="小程序 AppId">
          <el-input v-model="launchForm.appId" placeholder="请输入微信小程序 AppId" style="width: 420px;" autocomplete="off" />
          <div class="field-tip">用于后台展示和核对，不影响 App支付 时的原始ID校验</div>
        </el-form-item>

        <el-form-item label="小程序原始ID">
          <el-input v-model="launchForm.originalId" placeholder="请输入 gh_xxx" style="width: 420px;" autocomplete="off" />
          <div class="field-tip">App支付 拉起微信小程序时实际使用这个原始ID</div>
        </el-form-item>

        <el-form-item label="默认支付商户名称">
          <el-input v-model="launchForm.paymentMerchantName" placeholder="桥接页默认展示的商户名称" style="width: 420px;" autocomplete="off" />
          <div class="field-tip">当订单未返回商户名称时，桥接支付页会回退展示这里的名称</div>
        </el-form-item>

        <el-form-item label="支付版本">
          <el-radio-group v-model="launchForm.launchType">
            <el-radio :label="1">开发版</el-radio>
            <el-radio :label="2">体验版</el-radio>
            <el-radio :label="0">正式版</el-radio>
          </el-radio-group>
          <div class="field-tip">建议与实际环境对应：DEV=开发版，TEST=体验版，PROD=正式版</div>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card class="config-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>小程序基础配置</span>
          <el-button type="primary" @click="handleBasicSave">保存基础配置</el-button>
        </div>
      </template>

      <el-form :model="configForm" label-width="180px" label-position="left" autocomplete="off">
        <input type="text" style="display:none" />
        <input type="password" style="display:none" />

        <el-alert
          title="小程序 AppID / AppSecret / 消息推送密钥。订阅消息模板已移至「三方配置 → 搬家通知配置」。"
          type="info"
          :closable="false"
          style="margin-bottom: 20px;"
        />

        <el-form-item label="小程序AppID">
          <el-input v-model="configForm.appId" placeholder="请输入小程序AppID" style="width: 400px;" autocomplete="off" />
          <div class="field-tip">微信小程序的AppID，同时用于微信支付</div>
        </el-form-item>

        <el-form-item label="小程序AppSecret">
          <el-input v-model="configForm.appSecret" type="password" show-password placeholder="请输入小程序AppSecret"
            style="width: 400px;" autocomplete="new-password" />
          <div class="field-tip">微信小程序的AppSecret，用于登录/授权/生成小程序码</div>
        </el-form-item>

        <el-form-item label="小程序码版本">
          <el-select v-model="configForm.envVersion" style="width: 400px;">
            <el-option label="正式版" value="release" />
            <el-option label="体验版" value="trial" />
            <el-option label="开发版" value="develop" />
          </el-select>
          <div class="field-tip">小程序码指向的版本环境</div>
        </el-form-item>

        <el-divider content-position="left">消息推送服务号配置</el-divider>
        <el-form-item label="小程序消息推送Token">
          <el-input v-model="configForm.msgToken" type="password" show-password placeholder="请输入小程序消息推送Token"
            style="width: 400px;" autocomplete="new-password" />
          <div class="field-tip">微信小程序的消息推送Token</div>
        </el-form-item>
        <el-form-item label="小程序消息推送密钥">
          <el-input v-model="configForm.msgSecret" type="password" show-password placeholder="请输入小程序消息推送密钥"
            style="width: 400px;" autocomplete="new-password" />
          <div class="field-tip">微信小程序的消息推送密钥</div>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { addSystemConfig, getMiniProgramLaunchConfig, getSystemConfig, updateMiniProgramLaunchConfig } from '@/api'

const launchForm = reactive({
  appId: '',
  originalId: '',
  paymentMerchantName: '',
  launchType: 1
})

const configForm = reactive({
  appId: '',
  appSecret: '',
  envVersion: 'release',
  msgToken: '',
  msgSecret: '',
})

const fetchLaunchConfig = () => {
  getMiniProgramLaunchConfig().then(res => {
    if (res.data && res.data.code === 200 && res.data.data) {
      const data = res.data.data
      launchForm.appId = data.appId || ''
      launchForm.originalId = data.originalId || ''
      launchForm.paymentMerchantName = data.paymentMerchantName || ''
      launchForm.launchType = [0, 1, 2].includes(Number(data.launchType)) ? Number(data.launchType) : 1
    }
  }).catch(error => {
    console.error('获取小程序拉起配置失败:', error)
  })
}

const fetchConfigs = () => {
  getSystemConfig(5).then(res => {
    if (res.data && res.data.code === 200 && res.data.data) {
      res.data.data.forEach(item => {
        if (item.configKey === 'wechat_pay_config_appid') {
          configForm.appId = item.configValue || ''
        }
      })
    }
  }).catch(error => {
    console.error('获取AppID配置失败:', error)
  })

  getSystemConfig(10).then(res => {
    if (res.data && res.data.code === 200 && res.data.data) {
      res.data.data.forEach(item => {
        switch (item.configKey) {
          case 'miniapp_app_secret':
            configForm.appSecret = item.configValue || ''
            break
          case 'miniapp_env_version':
            configForm.envVersion = item.configValue || 'release'
            break
        }
      })
    }
  }).catch(error => {
    console.error('获取小程序配置失败:', error)
  })

  getSystemConfig(9).then(res => {
    if (res.data && res.data.code === 200 && res.data.data) {
      res.data.data.forEach(item => {
        switch (item.configKey) {
          case 'wechat_miniapp_msg_token':
            configForm.msgToken = item.configValue || ''
            break
          case 'wechat_miniapp_msg_aes_key':
            configForm.msgSecret = item.configValue || ''
            break
        }
      })
    }
  }).catch(error => {
    console.error('获取消息推送配置失败:', error)
  })
}

const handleLaunchSave = () => {
  if (!launchForm.originalId) {
    ElMessage.warning('请输入小程序原始ID')
    return
  }

  updateMiniProgramLaunchConfig({
    appId: launchForm.appId,
    originalId: launchForm.originalId,
    paymentMerchantName: launchForm.paymentMerchantName,
    launchType: Number(launchForm.launchType)
  }).then(res => {
    if (res.data && res.data.code === 200) {
      ElMessage.success('App支付配置保存成功')
    }
  }).catch(error => {
    ElMessage.error('App支付配置保存失败: ' + error.message)
  })
}

const handleBasicSave = () => {
  const saveData = [
    { groupData: 5, configKey: 'wechat_pay_config_appid', configValue: configForm.appId },
    { groupData: 10, configKey: 'miniapp_app_secret', configValue: configForm.appSecret },
    { groupData: 10, configKey: 'miniapp_env_version', configValue: configForm.envVersion },
    { groupData: 9, configKey: 'wechat_miniapp_msg_token', configValue: configForm.msgToken },
    { groupData: 9, configKey: 'wechat_miniapp_msg_aes_key', configValue: configForm.msgSecret },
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
  fetchLaunchConfig()
  fetchConfigs()
})
</script>

<style scoped>
.miniapp-config-container {
  padding: 10px;
}

.config-card {
  margin-bottom: 20px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.field-tip {
  color: #909399;
  font-size: 12px;
  margin-top: 4px;
}
</style>
