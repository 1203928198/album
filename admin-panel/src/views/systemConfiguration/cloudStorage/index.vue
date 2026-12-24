<template>
  <div class="cloud-storage-container">
    <el-card class="cloud-storage-card">
      <template #header>
        <div class="card-header">
          <span>云储配置</span>
        </div>
      </template>

      <el-form
        ref="formRef"
        :model="form"
        label-width="180px"
        class="cloud-storage-form"
      >
        <!-- 储存类型 -->
        <el-form-item label="储存类型">
          <el-input
            v-model="form.type"
            placeholder="请输入储存类型"
            style="width: 300px"
          />
        </el-form-item>

        <!-- 储存空间名称 -->
        <el-form-item label="储存空间名称">
          <el-input
            v-model="form.name"
            placeholder="请输入储存空间名称"
            style="width: 300px"
          />
        </el-form-item>

        <!-- ACCESS_KEY -->
        <el-form-item label="ACCESS_KEY">
          <el-input
            v-model="form.accessKey"
            placeholder="请输入ACCESS_KEY"
            style="width: 300px"
          />
        </el-form-item>

        <!-- SECRET_KEY -->
        <el-form-item label="SECRET_KEY">
          <el-input
            v-model="form.secretKey"
            placeholder="请输入SECRET_KEY"
            style="width: 300px"
            show-password
          />
        </el-form-item>

        <!-- 空间域名 -->
        <el-form-item label="空间域名">
          <el-input
            v-model="form.domain"
            placeholder="请输入空间域名"
            style="width: 300px"
          />
        </el-form-item>

        <!-- 存储区域 -->
        <el-form-item label="存储区域">
          <el-input
            v-model="form.region"
            placeholder="请输入存储区域"
            style="width: 300px"
          />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
        </el-form-item>
      </el-form>

    </el-card>
  </div>
</template>

<script>
import { getSystemConfig, addSystemConfig } from '@/api/index.js'
import { ElMessage } from 'element-plus'

// 云储配置分组ID
const CLOUD_STORAGE_GROUP = 8

export default {
  name: 'CloudStorage',
  data() {
    return {
      form: {
        type: '',
        name: '',
        accessKey: '',
        secretKey: '',
        domain: '',
        region: ''
      },
      configList: [],
      saving: false
    }
  },
  created() {
    this.loadConfig()
  },
  methods: {
    async loadConfig() {
      try {
        // 加载云储配置分组
        const res = await getSystemConfig(CLOUD_STORAGE_GROUP)
        // 【响应层级修复】getSystemConfig → GET /admin/system-config/by-group/{group}（api/index.js:1217
        // 直接 return request(...)），utils/request.js:91 返回完整 axios response，业务码在 res.data.code。
        // 后端 SystemConfig.getConfigsByGroup → Result<List<SystemConfig>>（路由表），
        // 配置数组在 res.data.data（原先错读 res.data，拿到 Result 对象，forEach 无值 → 表单恒为空）。
        const body = res.data
        if (body && body.code === 200 && body.data) {
          this.configList = body.data
          const configMap = {}
          body.data.forEach(item => {
            configMap[item.configKey] = item
          })
          if (configMap['cloud_storage_type']) this.form.type = configMap['cloud_storage_type'].configValue || ''
          if (configMap['cloud_storage_name']) this.form.name = configMap['cloud_storage_name'].configValue || ''
          if (configMap['cloud_storage_access_key']) this.form.accessKey = configMap['cloud_storage_access_key'].configValue || ''
          if (configMap['cloud_storage_secret_key']) this.form.secretKey = configMap['cloud_storage_secret_key'].configValue || ''
          if (configMap['cloud_storage_domain']) this.form.domain = configMap['cloud_storage_domain'].configValue || ''
          if (configMap['cloud_storage_region']) this.form.region = configMap['cloud_storage_region'].configValue || ''
        }
      } catch (e) {
        console.error('加载配置失败:', e)
      }
    },

    async handleSave() {
      this.saving = true
      try {
        // 保存云储配置（批量更新）
        const configs = this.buildConfigList()
        if (configs.length > 0) {
          await addSystemConfig(configs)
        }

        ElMessage.success('保存成功')
      } catch (e) {
        console.error('保存失败:', e)
        ElMessage.error('保存失败')
      } finally {
        this.saving = false
      }
    },

    findConfigInList(key) {
      return this.configList.find(item => item.configKey === key)
    },

    buildConfigList() {
      const keyMap = {
        'cloud_storage_type': { value: this.form.type, name: '储存类型' },
        'cloud_storage_name': { value: this.form.name, name: '储存空间名称' },
        'cloud_storage_access_key': { value: this.form.accessKey, name: 'ACCESS_KEY' },
        'cloud_storage_secret_key': { value: this.form.secretKey, name: 'SECRET_KEY' },
        'cloud_storage_domain': { value: this.form.domain, name: '空间域名' },
        'cloud_storage_region': { value: this.form.region, name: '存储区域' }
      }

      const configs = []
      for (const [key, info] of Object.entries(keyMap)) {
        const existing = this.findConfigInList(key)
        configs.push({
          ...(existing || {}),
          configKey: key,
          configValue: info.value || '',
          name: info.name,
          groupData: CLOUD_STORAGE_GROUP
        })
      }
      return configs
    }
  }
}
</script>

<style lang="scss" scoped>
.cloud-storage-container {
  padding: 20px;

  .cloud-storage-card {
    max-width: 900px;

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .cloud-storage-form {
      margin-bottom: 20px;
    }
  }
}
</style>
