<template>
  <div class="fetch-config-container">
    <el-card class="fetch-config-card">
      <template #header>
        <div class="card-header">
          <span>商品抓取配置</span>
          <el-button :loading="loading" @click="loadConfig">刷新</el-button>
        </div>
      </template>

      <el-alert
        title="页面初始化会读取当前抓取配置；保存时按当前表单内容提交。"
        type="info"
        :closable="false"
        class="page-tip"
      />

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="220px"
        class="fetch-config-form"
      >
        <el-form-item label="商品列表抓取接口基础地址" prop="apiBase">
          <el-input
            v-model="form.apiBase"
            type="textarea"
            :rows="3"
            placeholder="请输入商品列表抓取接口基础地址"
          />
        </el-form-item>

        <el-form-item label="新品商品列表抓取接口基础地址" prop="newApiBase">
          <el-input
            v-model="form.newApiBase"
            type="textarea"
            :rows="3"
            placeholder="请输入新品商品列表抓取接口基础地址"
          />
        </el-form-item>

        <el-form-item label="商品标签抓取接口基础地址" prop="tagsApi">
          <el-input
            v-model="form.tagsApi"
            type="textarea"
            :rows="3"
            placeholder="请输入商品标签抓取接口基础地址"
          />
        </el-form-item>

        <el-form-item label="抓取请求 Cookie" prop="cookie">
          <el-input
            v-model="form.cookie"
            type="textarea"
            :autosize="{ minRows: 6, maxRows: 12 }"
            placeholder="请输入抓取请求使用的 Cookie"
          />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">保存配置</el-button>
          <el-button @click="handleReset">恢复当前配置</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script>
import { getMoveFetchConfig, updateMoveFetchConfig } from '@/api/index.js'
import { ElMessage } from 'element-plus'

function createEmptyForm() {
  return {
    apiBase: '',
    newApiBase: '',
    tagsApi: '',
    cookie: ''
  }
}

export default {
  name: 'ApiTokenConfig',
  data() {
    return {
      form: createEmptyForm(),
      initialForm: createEmptyForm(),
      rules: {
        apiBase: [{ required: true, message: '请输入商品列表抓取接口基础地址', trigger: 'blur' }],
        newApiBase: [{ required: true, message: '请输入新品商品列表抓取接口基础地址', trigger: 'blur' }],
        tagsApi: [{ required: true, message: '请输入商品标签抓取接口基础地址', trigger: 'blur' }],
        cookie: [{ required: true, message: '请输入抓取请求使用的 Cookie', trigger: 'blur' }]
      },
      loading: false,
      saving: false
    }
  },
  created() {
    this.loadConfig()
  },
  methods: {
    async loadConfig() {
      this.loading = true
      try {
        const res = await getMoveFetchConfig()
        const payload = res?.data

        if (payload?.code === 200) {
          const nextForm = this.normalizeForm(payload.data)
          this.form = { ...nextForm }
          this.initialForm = { ...nextForm }
          return
        }

        ElMessage.error(payload?.msg || '加载配置失败')
      } catch (error) {
        console.error('load move fetch config failed:', error)
      } finally {
        this.loading = false
      }
    },

    async handleSave() {
      const valid = await this.$refs.formRef.validate().catch(() => false)
      if (!valid) {
        return
      }

      const params = this.buildUpdateParams()
      this.saving = true
      try {
        const res = await updateMoveFetchConfig(params)
        const payload = res?.data

        if (payload?.code === 200) {
          ElMessage.success(payload.data || payload.msg || '保存成功')
          await this.loadConfig()
          return
        }

        ElMessage.error(payload?.msg || '保存失败')
      } catch (error) {
        console.error('save move fetch config failed:', error)
      } finally {
        this.saving = false
      }
    },

    handleReset() {
      this.form = { ...this.initialForm }
    },

    normalizeForm(data) {
      const source = data && typeof data === 'object' ? data : {}

      return {
        apiBase: this.toStringValue(source.apiBase),
        newApiBase: this.toStringValue(source.newApiBase),
        tagsApi: this.toStringValue(source.tagsApi),
        cookie: this.toStringValue(source.cookie)
      }
    },

    buildUpdateParams() {
      const fields = ['apiBase', 'newApiBase', 'tagsApi', 'cookie']
      const params = {}

      fields.forEach((field) => {
        params[field] = this.toStringValue(this.form[field]).trim()
      })

      return params
    },

    toStringValue(value) {
      return value === null || value === undefined ? '' : String(value)
    }
  }
}
</script>

<style lang="scss" scoped>
.fetch-config-container {
  padding: 20px;

  .fetch-config-card {
    max-width: 1120px;
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .page-tip {
    margin-bottom: 20px;
  }

  .fetch-config-form {
    :deep(.el-textarea__inner) {
      font-family: Consolas, Monaco, monospace;
      line-height: 1.5;
    }
  }
}
</style>
