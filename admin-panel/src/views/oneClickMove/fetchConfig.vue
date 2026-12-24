<template>
  <div class="fetch-config-container">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>搬家抓取源配置</span>
          <el-button :loading="loading" @click="handleRefresh">刷新</el-button>
        </div>
      </template>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="160px">
        <el-form-item label="全部商品抓取接口" prop="apiBase">
          <el-input v-model="form.apiBase" placeholder="请输入全部商品抓取接口地址" />
        </el-form-item>

        <el-form-item label="新上架商品接口" prop="newApiBase">
          <el-input v-model="form.newApiBase" placeholder="请输入新上架商品抓取接口地址" />
        </el-form-item>

        <el-form-item label="标签抓取接口" prop="tagsApi">
          <el-input v-model="form.tagsApi" placeholder="请输入标签抓取接口地址" />
        </el-form-item>

        <el-form-item label="抓取登录 Cookie" prop="cookie">
          <el-input
            v-model="form.cookie"
            type="textarea"
            :rows="4"
            placeholder="请输入抓取时使用的登录 Cookie，例如：token=xxxxxx;"
          />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">保存配置</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script>
import { getMoveFetchConfig, updateMoveFetchConfig } from '@/api/index.js'
import { ElMessage } from 'element-plus'

export default {
  name: 'MoveFetchConfig',
  data() {
    return {
      loading: false,
      saving: false,
      form: {
        apiBase: '',
        newApiBase: '',
        tagsApi: '',
        cookie: ''
      },
      rules: {
        apiBase: [{ required: true, message: '请输入全部商品抓取接口', trigger: 'blur' }],
        newApiBase: [{ required: true, message: '请输入新上架商品接口', trigger: 'blur' }],
        tagsApi: [{ required: true, message: '请输入标签抓取接口', trigger: 'blur' }],
        cookie: [{ required: true, message: '请输入 Cookie', trigger: 'blur' }]
      },
      originalForm: {}
    }
  },
  created() {
    this.loadConfig()
  },
  methods: {
    async handleRefresh() {
      await this.loadConfig()
    },
    async loadConfig() {
      this.loading = true
      try {
        const res = await getMoveFetchConfig()
        const payload = res?.data
        if (payload?.success === true && payload?.code === 200) {
          const data = payload.data || {}
          this.form = {
            apiBase: data.apiBase || '',
            newApiBase: data.newApiBase || '',
            tagsApi: data.tagsApi || '',
            cookie: data.cookie || ''
          }
          this.originalForm = { ...this.form }
          return
        }
        ElMessage.error(payload?.message || '加载配置失败')
      } catch (error) {
        console.error('load fetch config failed:', error)
      } finally {
        this.loading = false
      }
    },
    async handleSave() {
      this.$refs.formRef?.validate(async (valid) => {
        if (!valid) return
        this.saving = true
        try {
          const params = this.buildUpdateParams()
          const res = await updateMoveFetchConfig(params)
          const payload = res?.data
          if (payload?.success === true && payload?.code === 200) {
            ElMessage.success(payload.message || '保存成功')
            this.originalForm = { ...this.form }
            return
          }
          ElMessage.error(payload?.message || '保存失败')
        } catch (error) {
          console.error('save fetch config failed:', error)
        } finally {
          this.saving = false
        }
      })
    },
    handleReset() {
      this.form = { ...this.originalForm }
    },
    buildUpdateParams() {
      const params = {}
      Object.keys(this.form).forEach((key) => {
        const val = this.form[key]
        if (val !== undefined && val !== null && val !== '') {
          params[key] = val
        }
      })
      return params
    }
  }
}
</script>

<style lang="scss" scoped>
.fetch-config-container {
  padding: 20px;

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .el-form {
    max-width: 900px;
  }
}
</style>