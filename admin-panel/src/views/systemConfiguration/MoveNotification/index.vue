<template>
  <div class="move-notification-container">
    <el-card v-loading="moveLoading" class="config-card">
      <template #header><span>小程序搬家通知</span></template>
      <el-alert v-if="moveLoadError" :title="moveLoadError" type="error" :closable="false" style="margin-bottom: 16px;" />
      <el-form :model="moveForm" label-width="160px" class="notification-form">
        <el-form-item label="启用搬家完成通知"><el-switch v-model="moveForm.enabled" /></el-form-item>
        <el-form-item label="订阅消息模板 ID"><el-input v-model="moveForm.templateId" placeholder="填写小程序后台的模板 ID" /></el-form-item>
        <el-form-item label="通知日期字段名"><el-input v-model="moveForm.dateField" placeholder="例如 time2" /></el-form-item>
        <el-form-item label="通知文案字段名"><el-input v-model="moveForm.textField" placeholder="例如 thing4" /></el-form-item>
        <el-form-item label="通知内容">
          <div>搬家完成，成功 {successCount} 件</div>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="moveSaving" :disabled="moveLoading || !!moveLoadError" @click="saveMove">保存搬家通知</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card v-loading="tplLoading" class="config-card">
      <template #header>
        <div class="card-header">
          <span>小程序订阅消息模板</span>
          <el-button type="primary" :loading="tplSaving" :disabled="tplLoading || !!tplLoadError" @click="saveTemplates">保存订阅模板</el-button>
        </div>
      </template>
      <el-alert v-if="tplLoadError" :title="tplLoadError" type="error" :closable="false" style="margin-bottom: 16px;" />
      <el-form :model="tplForm" label-width="180px" label-position="left" class="notification-form">
        <el-alert
          title="关闭后用户设置页对应开关不可开启，且不再下发该类型小程序订阅消息。默认全部开启，与上方搬家通知同一逻辑。"
          type="info"
          :closable="false"
          style="margin-bottom: 16px;"
        />

        <el-divider content-position="left">用户端消息开关（平台总控）</el-divider>
        <el-form-item label="发货提醒"><el-switch v-model="tplForm.platformShipping" /></el-form-item>
        <el-form-item label="下单成功"><el-switch v-model="tplForm.platformOrderPaid" /></el-form-item>
        <el-form-item label="交易通知"><el-switch v-model="tplForm.platformOrderTrade" /></el-form-item>
        <el-form-item label="物流轨迹"><el-switch v-model="tplForm.platformLogistics" /></el-form-item>
        <el-form-item label="提现通知"><el-switch v-model="tplForm.platformWithdraw" /></el-form-item>

        <el-divider content-position="left">模板 ID 与字段名</el-divider>
        <el-alert
          title="先开开关，再填模板 ID 和字段名。模板 ID 在微信公众平台「订阅消息」中申请。未开启或未填写的项，小程序端会跳过对应授权。"
          type="info"
          :closable="false"
          style="margin-bottom: 16px;"
        />

        <el-form-item label="发货提醒">
          <div class="tpl-row">
            <el-switch v-model="tplForm.shippingEnabled" />
            <el-input v-model="tplForm.shippingTemplateId" :disabled="!tplForm.shippingEnabled" placeholder="模板 ID" style="width: 360px;" autocomplete="off" />
          </div>
        </el-form-item>
        <el-form-item label="发货字段名">
          <div class="field-grid">
            <el-input v-model="tplForm.shippingProductField" placeholder="商品 thing1" />
            <el-input v-model="tplForm.shippingPaywayField" placeholder="支付方式 thing2" />
            <el-input v-model="tplForm.shippingAmountField" placeholder="金额 amount3" />
            <el-input v-model="tplForm.shippingReceiverField" placeholder="收货 thing4" />
            <el-input v-model="tplForm.shippingShopField" placeholder="店铺 name7" />
          </div>
        </el-form-item>
        <el-form-item label="订单已支付">
          <div class="tpl-row">
            <el-switch v-model="tplForm.orderPaidEnabled" />
            <el-input v-model="tplForm.orderPaidTemplateId" :disabled="!tplForm.orderPaidEnabled" placeholder="模板 ID" style="width: 360px;" autocomplete="off" />
          </div>
        </el-form-item>
        <el-form-item label="交易通知">
          <div class="tpl-row">
            <el-switch v-model="tplForm.orderTradeEnabled" />
            <el-input v-model="tplForm.orderTradeTemplateId" :disabled="!tplForm.orderTradeEnabled" placeholder="模板 ID" style="width: 360px;" autocomplete="off" />
          </div>
        </el-form-item>
        <el-form-item label="物流轨迹">
          <div class="tpl-row">
            <el-switch v-model="tplForm.logisticsEnabled" />
            <el-input v-model="tplForm.logisticsTemplateId" :disabled="!tplForm.logisticsEnabled" placeholder="模板 ID" style="width: 360px;" autocomplete="off" />
          </div>
        </el-form-item>
        <el-form-item label="物流字段名">
          <div class="field-grid">
            <el-input v-model="tplForm.logisticsTrackingField" placeholder="单号 character_string1" />
            <el-input v-model="tplForm.logisticsCompanyField" placeholder="快递 thing2" />
            <el-input v-model="tplForm.logisticsProductField" placeholder="商品 thing3" />
            <el-input v-model="tplForm.logisticsRemarkField" placeholder="备注 thing4" />
          </div>
        </el-form-item>
        <el-form-item label="自营提现">
          <div class="tpl-row">
            <el-switch v-model="tplForm.withdrawSelfEnabled" />
            <el-input v-model="tplForm.withdrawSelfTemplateId" :disabled="!tplForm.withdrawSelfEnabled" placeholder="模板 ID" style="width: 360px;" autocomplete="off" />
          </div>
        </el-form-item>
        <el-form-item label="佣金提现">
          <div class="tpl-row">
            <el-switch v-model="tplForm.withdrawCommissionEnabled" />
            <el-input v-model="tplForm.withdrawCommissionTemplateId" :disabled="!tplForm.withdrawCommissionEnabled" placeholder="模板 ID" style="width: 360px;" autocomplete="off" />
          </div>
        </el-form-item>
        <el-form-item label="提现字段名">
          <div class="field-grid">
            <el-input v-model="tplForm.withdrawAmountField" placeholder="金额 amount1" />
            <el-input v-model="tplForm.withdrawStatusField" placeholder="状态 thing2" />
            <el-input v-model="tplForm.withdrawNoField" placeholder="单号 character_string3" />
          </div>
          <div class="field-tip">字段名需与微信模板关键词一致，例如 amount1、thing2。</div>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { addSystemConfig, getMoveNotificationConfig, getSystemConfig, saveMoveNotificationConfig } from '@/api'

const moveForm = reactive({ enabled: false, templateId: '', dateField: 'time2', textField: 'thing4' })
const moveLoading = ref(false)
const moveSaving = ref(false)
const moveLoadError = ref('')

const tplForm = reactive({
  platformShipping: true,
  platformOrderPaid: true,
  platformOrderTrade: true,
  platformLogistics: true,
  platformWithdraw: true,
  shippingEnabled: true,
  orderPaidEnabled: true,
  orderTradeEnabled: true,
  logisticsEnabled: true,
  withdrawSelfEnabled: true,
  withdrawCommissionEnabled: true,
  shippingTemplateId: '',
  orderPaidTemplateId: '',
  orderTradeTemplateId: '',
  logisticsTemplateId: '',
  withdrawSelfTemplateId: '',
  withdrawCommissionTemplateId: '',
  shippingProductField: 'thing1',
  shippingPaywayField: 'thing2',
  shippingAmountField: 'amount3',
  shippingReceiverField: 'thing4',
  shippingShopField: 'name7',
  logisticsTrackingField: 'character_string1',
  logisticsCompanyField: 'thing2',
  logisticsProductField: 'thing3',
  logisticsRemarkField: 'thing4',
  withdrawAmountField: 'amount1',
  withdrawStatusField: 'thing2',
  withdrawNoField: 'character_string3',
})
const tplLoading = ref(false)
const tplSaving = ref(false)
const tplLoadError = ref('')

const flagDefaultTrue = (value) => {
  if (value == null || String(value).trim() === '') return true
  const s = String(value).trim().toLowerCase()
  return s === 'true' || s === '1' || s === 'yes'
}

async function loadMove() {
  moveLoading.value = true
  moveLoadError.value = ''
  try {
    const response = await getMoveNotificationConfig()
    Object.assign(moveForm, response.data.data)
  } catch (e) {
    moveLoadError.value = '加载搬家通知配置失败，请刷新重试'
  } finally {
    moveLoading.value = false
  }
}

async function loadTemplates() {
  tplLoading.value = true
  tplLoadError.value = ''
  try {
    const res = await getSystemConfig(9)
    if (res.data && res.data.code === 200 && res.data.data) {
      res.data.data.forEach((item) => {
        switch (item.configKey) {
          case 'wechat_notify_platform_shipping':
            tplForm.platformShipping = flagDefaultTrue(item.configValue)
            break
          case 'wechat_notify_platform_order_paid':
            tplForm.platformOrderPaid = flagDefaultTrue(item.configValue)
            break
          case 'wechat_notify_platform_order_trade':
            tplForm.platformOrderTrade = flagDefaultTrue(item.configValue)
            break
          case 'wechat_notify_platform_logistics':
            tplForm.platformLogistics = flagDefaultTrue(item.configValue)
            break
          case 'wechat_notify_platform_withdraw':
            tplForm.platformWithdraw = flagDefaultTrue(item.configValue)
            break
          case 'wechat_msg_template_shipping_enabled':
            tplForm.shippingEnabled = flagDefaultTrue(item.configValue)
            break
          case 'wechat_msg_template_order_paid_enabled':
            tplForm.orderPaidEnabled = flagDefaultTrue(item.configValue)
            break
          case 'wechat_msg_template_order_trade_enabled':
            tplForm.orderTradeEnabled = flagDefaultTrue(item.configValue)
            break
          case 'wechat_msg_template_logistics_enabled':
            tplForm.logisticsEnabled = flagDefaultTrue(item.configValue)
            break
          case 'wechat_msg_template_withdraw_self_enabled':
            tplForm.withdrawSelfEnabled = flagDefaultTrue(item.configValue)
            break
          case 'wechat_msg_template_withdraw_commission_enabled':
            tplForm.withdrawCommissionEnabled = flagDefaultTrue(item.configValue)
            break
          case 'wechat_msg_template_shipping':
            tplForm.shippingTemplateId = item.configValue || ''
            break
          case 'wechat_msg_template_order_paid':
            tplForm.orderPaidTemplateId = item.configValue || ''
            break
          case 'wechat_msg_template_order_trade':
            tplForm.orderTradeTemplateId = item.configValue || ''
            break
          case 'wechat_msg_template_logistics':
            tplForm.logisticsTemplateId = item.configValue || ''
            break
          case 'wechat_msg_template_withdraw_self':
            tplForm.withdrawSelfTemplateId = item.configValue || ''
            break
          case 'wechat_msg_template_withdraw_commission':
            tplForm.withdrawCommissionTemplateId = item.configValue || ''
            break
          case 'wechat_msg_shipping_product_field':
            tplForm.shippingProductField = item.configValue || 'thing1'
            break
          case 'wechat_msg_shipping_payway_field':
            tplForm.shippingPaywayField = item.configValue || 'thing2'
            break
          case 'wechat_msg_shipping_amount_field':
            tplForm.shippingAmountField = item.configValue || 'amount3'
            break
          case 'wechat_msg_shipping_receiver_field':
            tplForm.shippingReceiverField = item.configValue || 'thing4'
            break
          case 'wechat_msg_shipping_shop_field':
            tplForm.shippingShopField = item.configValue || 'name7'
            break
          case 'wechat_msg_logistics_tracking_field':
            tplForm.logisticsTrackingField = item.configValue || 'character_string1'
            break
          case 'wechat_msg_logistics_company_field':
            tplForm.logisticsCompanyField = item.configValue || 'thing2'
            break
          case 'wechat_msg_logistics_product_field':
            tplForm.logisticsProductField = item.configValue || 'thing3'
            break
          case 'wechat_msg_logistics_remark_field':
            tplForm.logisticsRemarkField = item.configValue || 'thing4'
            break
          case 'wechat_msg_withdraw_amount_field':
            tplForm.withdrawAmountField = item.configValue || 'amount1'
            break
          case 'wechat_msg_withdraw_status_field':
            tplForm.withdrawStatusField = item.configValue || 'thing2'
            break
          case 'wechat_msg_withdraw_no_field':
            tplForm.withdrawNoField = item.configValue || 'character_string3'
            break
        }
      })
    }
  } catch (e) {
    tplLoadError.value = '加载订阅消息模板失败，请刷新重试'
  } finally {
    tplLoading.value = false
  }
}

async function saveMove() {
  for (const key of ['templateId', 'dateField', 'textField']) moveForm[key] = (moveForm[key] || '').trim()
  if (moveForm.enabled && (!moveForm.templateId || !/^time[1-9]\d*$/.test(moveForm.dateField) || !/^thing[1-9]\d*$/.test(moveForm.textField))) {
    ElMessage.error('请填写模板 ID，以及 time、thing 加数字的字段名')
    return
  }
  moveSaving.value = true
  try {
    await saveMoveNotificationConfig({ ...moveForm })
    ElMessage.success('搬家通知保存成功')
  } catch (e) {
    ElMessage.error('保存搬家通知失败')
  } finally {
    moveSaving.value = false
  }
}

async function saveTemplates() {
  const saveData = [
    { groupData: 9, configKey: 'wechat_notify_platform_shipping', configValue: tplForm.platformShipping ? 'true' : 'false' },
    { groupData: 9, configKey: 'wechat_notify_platform_order_paid', configValue: tplForm.platformOrderPaid ? 'true' : 'false' },
    { groupData: 9, configKey: 'wechat_notify_platform_order_trade', configValue: tplForm.platformOrderTrade ? 'true' : 'false' },
    { groupData: 9, configKey: 'wechat_notify_platform_logistics', configValue: tplForm.platformLogistics ? 'true' : 'false' },
    { groupData: 9, configKey: 'wechat_notify_platform_withdraw', configValue: tplForm.platformWithdraw ? 'true' : 'false' },
    { groupData: 9, configKey: 'wechat_msg_template_shipping_enabled', configValue: tplForm.shippingEnabled ? 'true' : 'false' },
    { groupData: 9, configKey: 'wechat_msg_template_order_paid_enabled', configValue: tplForm.orderPaidEnabled ? 'true' : 'false' },
    { groupData: 9, configKey: 'wechat_msg_template_order_trade_enabled', configValue: tplForm.orderTradeEnabled ? 'true' : 'false' },
    { groupData: 9, configKey: 'wechat_msg_template_logistics_enabled', configValue: tplForm.logisticsEnabled ? 'true' : 'false' },
    { groupData: 9, configKey: 'wechat_msg_template_withdraw_self_enabled', configValue: tplForm.withdrawSelfEnabled ? 'true' : 'false' },
    { groupData: 9, configKey: 'wechat_msg_template_withdraw_commission_enabled', configValue: tplForm.withdrawCommissionEnabled ? 'true' : 'false' },
    { groupData: 9, configKey: 'wechat_msg_template_shipping', configValue: (tplForm.shippingTemplateId || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_template_order_paid', configValue: (tplForm.orderPaidTemplateId || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_template_order_trade', configValue: (tplForm.orderTradeTemplateId || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_template_logistics', configValue: (tplForm.logisticsTemplateId || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_template_withdraw_self', configValue: (tplForm.withdrawSelfTemplateId || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_template_withdraw_commission', configValue: (tplForm.withdrawCommissionTemplateId || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_shipping_product_field', configValue: (tplForm.shippingProductField || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_shipping_payway_field', configValue: (tplForm.shippingPaywayField || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_shipping_amount_field', configValue: (tplForm.shippingAmountField || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_shipping_receiver_field', configValue: (tplForm.shippingReceiverField || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_shipping_shop_field', configValue: (tplForm.shippingShopField || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_logistics_tracking_field', configValue: (tplForm.logisticsTrackingField || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_logistics_company_field', configValue: (tplForm.logisticsCompanyField || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_logistics_product_field', configValue: (tplForm.logisticsProductField || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_logistics_remark_field', configValue: (tplForm.logisticsRemarkField || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_withdraw_amount_field', configValue: (tplForm.withdrawAmountField || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_withdraw_status_field', configValue: (tplForm.withdrawStatusField || '').trim() },
    { groupData: 9, configKey: 'wechat_msg_withdraw_no_field', configValue: (tplForm.withdrawNoField || '').trim() },
  ]
  tplSaving.value = true
  try {
    const res = await addSystemConfig(saveData)
    if (res.data && res.data.code === 200) {
      ElMessage.success('订阅模板保存成功')
    } else {
      ElMessage.error((res.data && res.data.message) || '订阅模板保存失败')
    }
  } catch (e) {
    ElMessage.error('订阅模板保存失败')
  } finally {
    tplSaving.value = false
  }
}

onMounted(() => {
  loadMove()
  loadTemplates()
})
</script>

<style scoped>
.move-notification-container { padding: 20px; }
.config-card { margin-bottom: 20px; }
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}
.notification-form { max-width: 900px; margin-top: 8px; }
.tpl-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.field-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  max-width: 720px;
}
.field-grid .el-input { width: 220px; }
.field-tip {
  color: #909399;
  font-size: 12px;
  margin-top: 4px;
}
</style>
