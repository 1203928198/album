<template>
  <div class="order-config-container">
    <el-card class="order-config-card">
      <template #header>
        <div class="card-header">
          <span>订单配置</span>
          <el-button @click="refreshList" style="margin-left: 10px;">刷新</el-button>
        </div>
      </template>

      <el-form :model="configForm" label-width="220px" label-position="left">
        <el-alert
          title="配置订单相关的自动化规则和售后策略。修改后立即生效，请谨慎操作。"
          type="info"
          :closable="false"
          style="margin-bottom: 20px;"
        />

        <!-- 售后期限 -->
        <el-form-item label="售后期限（确认收货后）">
          <el-input-number
            v-model="configForm.afterSaleDays"
            :min="0"
            :max="90"
            controls-position="right"
            style="width: 200px;"
            @change="() => saveSettings(['order_after_sale_days'])"
          />
          <span class="unit">天</span>
          <div class="description">确认收货后允许申请售后的天数。设为 0 表示不限制售后期限。</div>
        </el-form-item>

        <!-- 自动确认收货 -->
        <el-form-item label="自动确认收货（发货后）">
          <el-input-number
            v-model="configForm.autoConfirmDays"
            :min="1"
            :max="60"
            controls-position="right"
            style="width: 200px;"
            @change="() => saveSettings(['order_auto_confirm_days'])"
          />
          <span class="unit">天</span>
          <div class="description">发货后超过指定天数，系统自动确认收货。最小值为 1 天。</div>
        </el-form-item>

        <!-- 退款自动同意 -->
        <el-form-item label="退款自动同意（卖家未处理）">
          <el-input-number
            v-model="configForm.refundAutoApproveHours"
            :min="0"
            :max="720"
            controls-position="right"
            style="width: 200px;"
            @change="() => saveSettings(['order_refund_auto_approve_hours'])"
          />
          <span class="unit">小时</span>
          <div class="description">卖家未处理退款申请超过指定小时后，系统自动同意退款。设为 0 表示不自动同意。</div>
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
  afterSaleDays: 7,
  autoConfirmDays: 10,
  refundAutoApproveHours: 48
})

// 加载配置（group_data = 8）
const fetchConfigList = () => {
  getSystemConfig(8).then(res => {
    if (res.data && res.data.code === 200 && res.data.data) {
      res.data.data.forEach(item => {
        switch (item.configKey) {
          case 'order_after_sale_days':
            configForm.afterSaleDays = parseInt(item.configValue) || 7
            break
          case 'order_auto_confirm_days':
            configForm.autoConfirmDays = parseInt(item.configValue) || 10
            break
          case 'order_refund_auto_approve_hours':
            configForm.refundAutoApproveHours = parseInt(item.configValue) || 48
            break
        }
      })
    }
  }).catch(error => {
    console.error('获取订单配置失败:', error)
    ElMessage.error('获取订单配置失败')
  })
}

// 保存设置
const saveSettings = (specificKeys) => {
  const configMap = {
    'order_after_sale_days': configForm.afterSaleDays,
    'order_auto_confirm_days': configForm.autoConfirmDays,
    'order_refund_auto_approve_hours': configForm.refundAutoApproveHours
  }

  const saveData = specificKeys.map(key => ({
    configKey: key,
    configValue: configMap[key]
  }))

  addSystemConfig(saveData).then(res => {
    if (res.data && res.data.code === 200) {
      ElMessage.success('设置保存成功')
    }
  }).catch(error => {
    ElMessage.error('设置保存失败: ' + error.message)
  })
}

// 刷新
const refreshList = () => {
  fetchConfigList()
}

onMounted(() => {
  fetchConfigList()
})
</script>

<style lang="scss" scoped>
.order-config-container {
  padding: 20px;

  .order-config-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .unit {
      margin-left: 10px;
      color: #606266;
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
