<template>
  <div class="product-autosync-config-container">
    <el-card class="product-autosync-config-card">
      <template #header>
        <div class="card-header">
          <span>商品自动转存</span>
          <el-button @click="refreshList" style="margin-left: 10px;">刷新</el-button>
        </div>
      </template>

      <el-form :model="configForm" label-width="220px" label-position="left">
        <el-alert
          title="商品自动转存同步相关配置。修改后请点击保存按钮生效，请谨慎操作。"
          type="info"
          :closable="false"
          style="margin-bottom: 20px;"
        />

        <!-- 性能级别 -->
        <el-form-item label="性能级别">
          <el-select v-model="configForm.performanceLevel" placeholder="请选择性能级别" style="width: 400px;">
            <el-option label="高" value="high"></el-option>
            <el-option label="中" value="medium"></el-option>
            <el-option label="低" value="low"></el-option>
          </el-select>
          <div class="description">用于设置商品自动转存同步速度。</div>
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
  performanceLevel: 'high',
})

// 加载配置（group_data = 13）
const fetchConfigList = () => {
  getSystemConfig(13).then(res => {
    if (res.data && res.data.code === 200 && res.data.data) {
      res.data.data.forEach(item => {
        switch (item.configKey) {
          case 'auto_sync_performance_level':
            configForm.performanceLevel = item.configValue || ''
            break
        }
      })
    }
  }).catch(error => {
    console.error('获取自动转存同步配置失败:', error)
    ElMessage.error('获取自动转存同步配置失败')
  })
}

// 保存设置
const saveSettings = () => {
  const saveData = [
    {
      groupData: 13,
      configKey: 'auto_sync_performance_level',
      configValue: configForm.performanceLevel
    },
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
.product-autosync-config-container {
  padding: 20px;

  .product-autosync-config-card {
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
