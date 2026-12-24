<template>
  <div class="sms-config-container">
    <el-card class="sms-config-card">
      <template #header>
        <div class="card-header">
          <span>短信配置</span>
          <el-button @click="loadConfig">刷新</el-button>
        </div>
      </template>

      <el-alert
        title="此页面管理短信开关、签名、模板、限流与密钥。短信限流现已按“手机号 + 业务类型”分别统计，密钥脱敏展示并由后端加密存储。"
        type="info"
        :closable="false"
        class="config-alert"
      />

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="180px"
        class="sms-form"
      >
        <el-form-item label="启用短信" prop="enabled">
          <el-switch v-model="form.enabled" />
        </el-form-item>

        <el-form-item label="腾讯云 SDK AppId" prop="sdkAppId">
          <el-input v-model="form.sdkAppId" placeholder="请输入短信 SDK AppId" clearable />
        </el-form-item>

        <el-form-item label="SecretId" prop="secretId">
          <el-input v-model="form.secretId" placeholder="请输入 SecretId（脱敏显示）" show-password />
          <div class="field-tip">不修改请保留 **** 占位或原始脱敏值</div>
        </el-form-item>

        <el-form-item label="SecretKey" prop="secretKey">
          <el-input v-model="form.secretKey" placeholder="请输入 SecretKey（脱敏显示）" show-password />
          <div class="field-tip">不修改请保留 **** 占位或原始脱敏值</div>
        </el-form-item>

        <el-form-item label="短信签名" prop="signName">
          <el-input v-model="form.signName" placeholder="请输入短信签名" clearable />
        </el-form-item>

        <el-form-item label="Endpoint" prop="endpoint">
          <el-input v-model="form.endpoint" placeholder="sms.tencentcloudapi.com" clearable />
        </el-form-item>

        <el-form-item label="区域" prop="region">
          <el-input v-model="form.region" placeholder="例如 ap-guangzhou" clearable />
        </el-form-item>

        <el-divider content-position="left">测试模式</el-divider>

        <el-form-item label="测试模式" prop="testMode">
          <el-switch v-model="form.testMode" />
        </el-form-item>

        <el-form-item label="测试验证码" prop="testCode">
          <el-input v-model="form.testCode" placeholder="仅测试模式下生效，例如 123456" clearable />
        </el-form-item>

        <el-divider content-position="left">模板配置</el-divider>

        <el-form-item label="登录验证码模板" prop="templateCodeLogin">
          <el-input v-model="form.templateCodeLogin" placeholder="请输入登录模板 ID" clearable />
        </el-form-item>

        <el-form-item label="修改手机号模板" prop="templateCodePhone">
          <el-input v-model="form.templateCodePhone" placeholder="请输入修改手机号模板 ID" clearable />
        </el-form-item>

        <el-form-item label="首次绑定手机号模板" prop="templateCodeBindPhone">
          <el-input v-model="form.templateCodeBindPhone" placeholder="请输入首次绑定手机号模板 ID" clearable />
          <div class="field-tip">首次绑定手机号会单独使用此模板，不再回退复用“修改手机号模板”。</div>
        </el-form-item>

        <el-form-item label="修改账号模板" prop="templateCodeAccount">
          <el-input v-model="form.templateCodeAccount" placeholder="请输入修改账号模板 ID" clearable />
        </el-form-item>

        <el-form-item label="修改密码模板" prop="templateCodePwd">
          <el-input v-model="form.templateCodePwd" placeholder="请输入修改密码模板 ID" clearable />
        </el-form-item>

        <el-form-item label="自定义模板">
          <div class="custom-template-section">
            <div
              v-for="(item, index) in form.customTemplates"
              :key="`template-${index}`"
              class="template-row"
            >
              <el-input v-model="item.code" placeholder="业务编码，例如 ORDER_NOTICE" clearable />
              <el-input v-model="item.name" placeholder="模板名称" clearable />
              <el-input v-model="item.templateId" placeholder="模板 ID" clearable />
              <el-input v-model="item.description" placeholder="说明，可选" clearable />
              <el-button type="danger" plain @click="removeCustomTemplate(index)">删除</el-button>
            </div>
            <div class="field-tip">自定义模板可用于后续扩展新的短信业务类型，业务编码建议使用大写英文下划线。</div>
            <el-button type="primary" plain @click="addCustomTemplate">新增模板</el-button>
          </div>
        </el-form-item>

        <el-divider content-position="left">验证码与限流</el-divider>

        <el-form-item label="验证码有效期(分钟)" prop="codeExpireMinutes">
          <el-input-number v-model="form.codeExpireMinutes" :min="1" :max="60" />
        </el-form-item>

        <el-form-item label="验证码长度" prop="codeLength">
          <el-input-number v-model="form.codeLength" :min="4" :max="8" />
        </el-form-item>

        <el-form-item label="每分钟发送次数" prop="rateLimitPerMinute">
          <el-input-number v-model="form.rateLimitPerMinute" :min="1" :max="20" />
        </el-form-item>

        <el-form-item label="每小时发送次数" prop="rateLimitPerHour">
          <el-input-number v-model="form.rateLimitPerHour" :min="1" :max="100" />
        </el-form-item>

        <el-form-item label="每天发送次数" prop="rateLimitPerDay">
          <el-input-number v-model="form.rateLimitPerDay" :min="1" :max="200" />
          <div class="field-tip">限流按手机号和业务类型分别统计，例如登录、绑定手机号、修改手机号互不占用额度。</div>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">保存配置</el-button>
          <el-button @click="loadConfig">重新加载</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script>
import { ElMessage } from 'element-plus'
import { getSmsAdminConfig, updateSmsAdminConfig } from '@/api'

const createDefaultForm = () => ({
  enabled: true,
  testMode: false,
  testCode: '',
  sdkAppId: '',
  secretId: '****',
  secretKey: '****',
  signName: '',
  endpoint: 'sms.tencentcloudapi.com',
  region: 'ap-guangzhou',
  templateCodeLogin: '',
  templateCodePhone: '',
  templateCodeBindPhone: '',
  templateCodeAccount: '',
  templateCodePwd: '',
  customTemplates: [],
  codeExpireMinutes: 5,
  codeLength: 6,
  rateLimitPerMinute: 1,
  rateLimitPerHour: 5,
  rateLimitPerDay: 10
})

export default {
  name: 'SMSConfiguration',
  data() {
    return {
      form: createDefaultForm(),
      originalMasked: {
        secretId: '****',
        secretKey: '****'
      },
      saving: false,
      rules: {
        enabled: [{ required: true, message: '请选择是否启用短信', trigger: 'change' }],
        sdkAppId: [{ required: true, message: '请输入短信 SDK AppId', trigger: 'blur' }],
        signName: [{ required: true, message: '请输入短信签名', trigger: 'blur' }],
        endpoint: [{ required: true, message: '请输入 Endpoint', trigger: 'blur' }],
        region: [{ required: true, message: '请输入短信区域', trigger: 'blur' }],
        templateCodeLogin: [{ required: true, message: '请输入登录验证码模板 ID', trigger: 'blur' }],
        templateCodePhone: [{ required: true, message: '请输入修改手机号模板 ID', trigger: 'blur' }],
        templateCodeBindPhone: [{ required: true, message: '请输入首次绑定手机号模板 ID', trigger: 'blur' }],
        templateCodeAccount: [{ required: true, message: '请输入修改账号模板 ID', trigger: 'blur' }],
        templateCodePwd: [{ required: true, message: '请输入修改密码模板 ID', trigger: 'blur' }]
      }
    }
  },
  created() {
    this.loadConfig()
  },
  methods: {
    async loadConfig() {
      try {
        const res = await getSmsAdminConfig()
        const body = res.data
        if (body && body.code === 200 && body.data) {
          const data = body.data
          this.form = {
            enabled: !!data.enabled,
            testMode: !!data.testMode,
            testCode: data.testCode || '',
            sdkAppId: data.sdkAppId || '',
            secretId: data.secretId || '****',
            secretKey: data.secretKey || '****',
            signName: data.signName || '',
            endpoint: data.endpoint || 'sms.tencentcloudapi.com',
            region: data.region || 'ap-guangzhou',
            templateCodeLogin: data.templateCodeLogin || '',
            templateCodePhone: data.templateCodePhone || '',
            templateCodeBindPhone: data.templateCodeBindPhone || '',
            templateCodeAccount: data.templateCodeAccount || '',
            templateCodePwd: data.templateCodePwd || '',
            customTemplates: Array.isArray(data.customTemplates) ? data.customTemplates.map(item => ({
              code: item.code || '',
              name: item.name || '',
              templateId: item.templateId || '',
              description: item.description || ''
            })) : [],
            codeExpireMinutes: Number(data.codeExpireMinutes || 5),
            codeLength: Number(data.codeLength || 6),
            rateLimitPerMinute: Number(data.rateLimitPerMinute || 1),
            rateLimitPerHour: Number(data.rateLimitPerHour || 5),
            rateLimitPerDay: Number(data.rateLimitPerDay || 10)
          }
          this.originalMasked.secretId = this.form.secretId
          this.originalMasked.secretKey = this.form.secretKey
        }
      } catch (error) {
        console.error('加载短信配置失败:', error)
        ElMessage.error('加载短信配置失败')
      }
    },

    async handleSave() {
      try {
        await this.$refs.formRef.validate()
        if (!this.validateCustomTemplates()) {
          return
        }
        this.saving = true
        const payload = {
          enabled: !!this.form.enabled,
          testMode: !!this.form.testMode,
          testCode: this.form.testCode || '',
          sdkAppId: this.form.sdkAppId,
          // 密钥未修改则传占位符
          secretId: (this.form.secretId === this.originalMasked.secretId || (this.form.secretId || '').includes('****')) ? '****' : this.form.secretId,
          secretKey: (this.form.secretKey === this.originalMasked.secretKey || (this.form.secretKey || '').includes('****')) ? '****' : this.form.secretKey,
          signName: this.form.signName,
          endpoint: this.form.endpoint,
          region: this.form.region,
          templateCodeLogin: this.form.templateCodeLogin,
          templateCodePhone: this.form.templateCodePhone,
          templateCodeBindPhone: this.form.templateCodeBindPhone,
          templateCodeAccount: this.form.templateCodeAccount,
          templateCodePwd: this.form.templateCodePwd,
          customTemplates: this.form.customTemplates
            .map(item => ({
              code: (item.code || '').trim().toUpperCase(),
              name: (item.name || '').trim(),
              templateId: (item.templateId || '').trim(),
              description: (item.description || '').trim()
            }))
            .filter(item => item.code && item.templateId),
          codeExpireMinutes: Number(this.form.codeExpireMinutes || 5),
          codeLength: Number(this.form.codeLength || 6),
          rateLimitPerMinute: Number(this.form.rateLimitPerMinute || 1),
          rateLimitPerHour: Number(this.form.rateLimitPerHour || 5),
          rateLimitPerDay: Number(this.form.rateLimitPerDay || 10)
        }
        const res = await updateSmsAdminConfig(payload)
        if (res.data && res.data.code === 200) {
          ElMessage.success('短信配置保存成功')
          await this.loadConfig()
        } else {
          ElMessage.error((res.data && res.data.message) || '短信配置保存失败')
        }
      } catch (error) {
        if (error) {
          console.error('保存短信配置失败:', error)
        }
        if (error && error.message) {
          ElMessage.error('短信配置保存失败: ' + error.message)
        }
      } finally {
        this.saving = false
      }
    },

    addCustomTemplate() {
      this.form.customTemplates.push({
        code: '',
        name: '',
        templateId: '',
        description: ''
      })
    },

    validateCustomTemplates() {
      if ((this.form.templateCodePhone || '').trim() && (this.form.templateCodePhone || '').trim() === (this.form.templateCodeBindPhone || '').trim()) {
        ElMessage.warning('首次绑定手机号模板不能与修改手机号模板相同')
        return false
      }

      const seenCodes = new Set()
      for (const item of this.form.customTemplates) {
        const code = (item.code || '').trim().toUpperCase()
        const templateId = (item.templateId || '').trim()
        if (!code && !templateId && !(item.name || '').trim() && !(item.description || '').trim()) {
          continue
        }
        if (!code || !templateId) {
          ElMessage.warning('自定义模板需至少填写业务编码和模板 ID')
          return false
        }
        if (['LOGIN', 'CHANGE_PHONE', 'BIND_PHONE', 'CHANGE_USERNAME', 'CHANGE_PASSWORD'].includes(code)) {
          ElMessage.warning(`自定义模板业务编码不能与内置业务重复: ${code}`)
          return false
        }
        if (seenCodes.has(code)) {
          ElMessage.warning(`自定义模板业务编码重复: ${code}`)
          return false
        }
        seenCodes.add(code)
      }
      return true
    },

    removeCustomTemplate(index) {
      this.form.customTemplates.splice(index, 1)
    }
  }
}
</script>

<style lang="scss" scoped>
.sms-config-container {
  padding: 20px;

  .sms-config-card {
    max-width: 1000px;

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .config-alert {
      margin-bottom: 20px;
    }

    .sms-form {
      max-width: 760px;
    }
    .field-tip {
      color: #909399;
      font-size: 12px;
      margin-top: 4px;
    }

    .custom-template-section {
      width: 100%;
    }

    .template-row {
      display: grid;
      grid-template-columns: 1.2fr 1fr 1fr 1.4fr auto;
      gap: 12px;
      margin-bottom: 12px;
      align-items: center;
    }
  }
}
</style>
