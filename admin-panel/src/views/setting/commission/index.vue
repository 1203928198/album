<!--
 * 推荐返佣设置页面
 * @author BlackJack
 * @date 2026-01-12
 * @update BlackJack 2026-01-12 集成新的返佣配置API
-->
<template>
  <div class="commission-container">
    <el-card class="commission-card">
      <template #header>
        <div class="card-header">
          <span>推荐返佣设置</span>
          <!-- <el-button @click="refreshList" style="margin-left: 10px;">刷新</el-button> -->
          <el-switch
              v-model="commissionEnabled"
              inactive-text="禁用推荐返佣"
              active-text="启用推荐返佣"
              @change="handleToggleCommission"
              :loading="toggleLoading"
          />
        </div>
      </template>

      <div v-if="commissionEnabled">
        <el-alert type="info" :closable="false" show-icon>
          <div class="alert-content">
            <h4>推荐返佣说明：</h4>
            <p>1. 用户通过邀请链接注册并开通会员，邀请人可获得相应返佣</p>
            <p>2. 返佣比例可按照会员套餐等级设置不同的比例</p>
            <p>3. 返佣金额 = 会员套餐价格 × 返佣比例</p>
          </div>
        </el-alert>

        <!-- 会员返佣比例设置 -->
        <div class="settings-section">
          <h3>会员返佣比例设置</h3>
          <div class="commission-table">
            <el-table :data="packageCommissions" border style="width: 100%" v-loading="tableLoading">
              <el-table-column prop="packageId" label="套餐ID" width="100" />
              <el-table-column prop="packageName" label="套餐名称" min-width="180" />
              <el-table-column prop="packagePrice" label="套餐价格" width="120">
                <template #default="scope">
                  {{ formatPrice(scope.row.packagePrice) }}
                </template>
              </el-table-column>
              <el-table-column prop="commissionRate" label="返佣比例" width="220">
                <template #default="scope">
                  <el-input-number
                      v-model="scope.row.commissionRate"
                      :min="0"
                      :max="100"
                      :precision="2"
                      :step="0.5"
                      controls-position="right"
                      size="small"
                      style="width: 140px;"
                  />
                  <span class="unit">%</span>
                </template>
              </el-table-column>
              <el-table-column label="预计返佣金额" width="180">
                <template #default="scope">
                  <div class="commission-amount">
                    {{ calculateCommissionAmount(scope.row) }}
                  </div>
                </template>
              </el-table-column>
              <el-table-column prop="status" label="状态" width="140">
                <template #default="scope">
                  <div class="status-cell">
                    <el-tag
                        :type="scope.row.status === 1 ? 'success' : 'info'"
                        size="small"
                        effect="light"
                    >
                      {{ scope.row.status === 1 ? '已启用' : '已禁用' }}
                    </el-tag>
                    <el-switch
                        v-model="scope.row.status"
                        :active-value="1"
                        :inactive-value="0"
                        size="small"
                        style="margin-left: 8px;"
                    />
                  </div>
                </template>
              </el-table-column>
            </el-table>
          </div>
          <div class="table-actions">
            <el-button type="primary" @click="saveCommissionConfig" :loading="saveLoading">
              保存会员返佣配置
            </el-button>
          </div>
        </div>

        <!-- 代理商返佣比例设置 -->
        <div class="settings-section">
          <h3>代理商返佣比例设置</h3>
          <div class="commission-table">
            <el-table :data="agentPackageCommissions" border style="width: 100%" v-loading="agentTableLoading">
              <el-table-column prop="packageId" label="套餐ID" width="100" />
              <el-table-column prop="packageName" label="套餐名称" min-width="180" />
              <el-table-column prop="packagePrice" label="套餐价格" width="120">
                <template #default="scope">
                  {{ formatPrice(scope.row.packagePrice) }}
                </template>
              </el-table-column>
              <el-table-column prop="commissionRate" label="返佣比例" width="220">
                <template #default="scope">
                  <el-input-number
                      v-model="scope.row.commissionRate"
                      :min="0"
                      :max="100"
                      :precision="2"
                      :step="0.5"
                      controls-position="right"
                      size="small"
                      style="width: 140px;"
                  />
                  <span class="unit">%</span>
                </template>
              </el-table-column>
              <el-table-column label="预计返佣金额" width="180">
                <template #default="scope">
                  <div class="commission-amount">
                    {{ calculateCommissionAmount(scope.row) }}
                  </div>
                </template>
              </el-table-column>
              <el-table-column prop="status" label="状态" width="140">
                <template #default="scope">
                  <div class="status-cell">
                    <el-tag
                        :type="scope.row.status === 1 ? 'success' : 'info'"
                        size="small"
                        effect="light"
                    >
                      {{ scope.row.status === 1 ? '已启用' : '已禁用' }}
                    </el-tag>
                    <el-switch
                        v-model="scope.row.status"
                        :active-value="1"
                        :inactive-value="0"
                        size="small"
                        style="margin-left: 8px;"
                    />
                  </div>
                </template>
              </el-table-column>
            </el-table>
          </div>
          <div class="table-actions">
            <el-button type="primary" @click="saveAgentCommissionConfig" :loading="agentSaveLoading">
              保存代理商返佣配置
            </el-button>
          </div>
        </div>

        <!-- 提示弹窗设置 -->
        <div class="settings-section">
          <h3>提示弹窗设置</h3>
          <el-form label-width="180px" :model="commissionSettings" class="commission-form">
            <!-- <el-form-item label="最低提现金额">
              <el-input-number
                  v-model="commissionSettings.minWithdrawAmount"
                  :min="0"
                  :precision="2"
                  :step="10"
                  controls-position="right"
                  style="width: 200px;"
                  @change="() => saveSettings(['rebate_rule_setting_min_amount'])"
              />
              <span class="unit">元</span>
              <span class="hint">用户累计返佣达到此金额才能提现</span>
            </el-form-item>

            <el-form-item label="返佣结算周期">
              <el-select v-model="commissionSettings.settlementPeriod" style="width: 200px;"
                         @change="() => saveSettings(['rebate_rule_setting_billing_cycle'])">
                <el-option label="实时结算" value="0" />
                <el-option label="每日结算" value="1" />
                <el-option label="每周结算" value="2" />
                <el-option label="每月结算" value="3" />
              </el-select>
              <span class="hint">设置返佣金额结算到用户账户的周期</span>
            </el-form-item>

            <el-form-item label="有效期">
              <el-input-number
                  v-model="commissionSettings.validDays"
                  :min="0"
                  :max="365"
                  :step="1"
                  controls-position="right"
                  style="width: 200px;"
                  @change="saveSettings(['rebate_rule_setting_validity'])"
              />
              <span class="unit">天</span>
              <span class="hint">邀请链接的有效追踪期限，0表示永久有效</span>
            </el-form-item>

            <el-form-item label="佣金冻结时间">
              <el-input-number
                  v-model="commissionSettings.freezeDays"
                  :min="0"
                  :max="90"
                  :step="1"
                  controls-position="right"
                  style="width: 200px;"
                  @change="saveSettings(['rebate_rule_setting_freeze_time'])"
              />
              <span class="unit">天</span>
              <span class="hint">返佣金额冻结期，防止恶意注册提现</span>
            </el-form-item>

            <el-form-item label="邀请人是否必须为会员">
              <el-switch
                  v-model="commissionSettings.inviterMustBeMember"
                  @change="saveSettings(['rebate_rule_setting_is_member'])"
              />
              <span class="hint">开启后，只有会员用户才能获得邀请返佣</span>
            </el-form-item>

            <el-form-item label="邀请人数上限">
              <el-input-number
                  v-model="commissionSettings.maxInvitesPerUser"
                  :min="0"
                  :step="1"
                  controls-position="right"
                  style="width: 200px;"
                  @change="saveSettings(['rebate_rule_setting_upper_limit'])"
              />
              <span class="unit">人</span>
              <span class="hint">单个用户最多可邀请的用户数量，0表示无限制</span>
            </el-form-item>

            <el-form-item label="推荐提示弹窗">
              <el-switch
                  v-model="commissionSettings.tipEnabled"
                  @change="saveSettings(['commission_tip_enabled'])"
              />
              <span class="hint">开启后，用户进入推荐返佣页面时弹出温馨提示</span>
            </el-form-item> -->

            <el-form-item label="提示弹窗文案">
              <el-input
                  v-model="commissionSettings.tipContent"
                  type="textarea"
                  :rows="3"
                  maxlength="200"
                  show-word-limit
                  placeholder="请输入弹窗提示内容"
                  style="width: 400px;"
                  @blur="saveSettings(['commission_tip_content'])"
              />
            </el-form-item>
          </el-form>
        </div>

        <!-- 多级返佣设置（已注释）
        <div class="settings-section">
          <h3>多级返佣设置</h3>
          <div class="multi-level-form">
            <el-form label-width="180px" :model="commissionSettings">
              <el-form-item label="启用多级返佣">
                <el-switch
                    v-model="commissionSettings.enableMultiLevel"
                    @change="handleMultiLevelChange"
                />
                <span class="hint">开启后，可设置多级邀请返佣比例</span>
              </el-form-item>

              <div v-if="commissionSettings.enableMultiLevel" class="multi-level-settings">
                <el-form-item label="二级返佣比例">
                  <el-input-number
                      v-model="commissionSettings.secondLevelRate"
                      :min="0"
                      :max="100"
                      :precision="1"
                      :step="0.1"
                      controls-position="right"
                      style="width: 200px;"
                      @change="saveSettings(['multi_level_commission_setting_two'])"
                  />
                  <span class="unit">%</span>
                  <span class="hint">被邀请人邀请的新用户开通会员，原邀请人获得的返佣比例</span>
                </el-form-item>

                <el-form-item label="三级返佣比例">
                  <el-input-number
                      v-model="commissionSettings.thirdLevelRate"
                      :min="0"
                      :max="100"
                      :precision="1"
                      :step="0.1"
                      controls-position="right"
                      style="width: 200px;"
                      @change="saveSettings(['multi_level_commission_setting_three'])"
                  />
                  <span class="unit">%</span>
                  <span class="hint">三级邀请链获得的返佣比例</span>
                </el-form-item>
              </div>
            </el-form>
          </div>
        </div>
        -->
      </div>

      <div v-else class="disabled-state">
        <el-empty description="推荐返佣功能已关闭">
          <template #description>
            <p>推荐返佣功能已关闭，开启后可设置会员推荐返佣比例</p>
          </template>
          <el-button type="primary" @click="handleToggleCommission(true)" :loading="toggleLoading">
            启用推荐返佣
          </el-button>
        </el-empty>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  addSystemConfig,
  getSystemConfig,
  getCommissionConfig,
  toggleCommissionEnabled,
  updateCommissionConfig,
  getAgentCommissionConfig,
  updateAgentCommissionConfig
} from "@/api"

// 返佣功能开关
const commissionEnabled = ref(false)
const toggleLoading = ref(false)
const tableLoading = ref(false)
const saveLoading = ref(false)

// 会员套餐返佣配置列表
const packageCommissions = ref([])

// 代理商套餐返佣配置列表
const agentPackageCommissions = ref([])
const agentTableLoading = ref(false)
const agentSaveLoading = ref(false)

// 返佣设置数据
const commissionSettings = reactive({
  minWithdrawAmount: 0,
  settlementPeriod: '0',
  validDays: 0,
  freezeDays: 0,
  inviterMustBeMember: false,
  maxInvitesPerUser: 0,
  enableMultiLevel: false,
  secondLevelRate: 0,
  thirdLevelRate: 0,
  tipEnabled: false,
  tipContent: ''
})

/**
 * 获取会员返佣配置
 */
const fetchCommissionConfig = async () => {
  tableLoading.value = true
  try {
    const res = await getCommissionConfig()
    if (res.data && res.data.code === 200 && res.data.data) {
      const config = res.data.data
      commissionEnabled.value = config.enabled
      packageCommissions.value = config.configs || []
    }
  } catch (error) {
    console.error('获取返佣配置失败:', error)
    ElMessage.error('获取返佣配置失败')
  } finally {
    tableLoading.value = false
  }
}

/**
 * 获取代理商返佣配置
 */
const fetchAgentCommissionConfig = async () => {
  agentTableLoading.value = true
  try {
    const res = await getAgentCommissionConfig()
    if (res.data && res.data.code === 200 && res.data.data) {
      agentPackageCommissions.value = res.data.data.configs || []
    }
  } catch (error) {
    console.error('获取代理商返佣配置失败:', error)
    ElMessage.error('获取代理商返佣配置失败')
  } finally {
    agentTableLoading.value = false
  }
}

/**
 * 切换返佣功能开关
 */
const handleToggleCommission = async (enabled) => {
  toggleLoading.value = true
  try {
    const res = await toggleCommissionEnabled(enabled)
    if (res.data && res.data.code === 200) {
      commissionEnabled.value = enabled
      ElMessage.success(enabled ? '返佣功能已启用' : '返佣功能已关闭')
      if (enabled) {
        await fetchCommissionConfig()
        await fetchAgentCommissionConfig()
      }
    }
  } catch (error) {
    console.error('切换返佣功能失败:', error)
    ElMessage.error('切换返佣功能失败')
    commissionEnabled.value = !enabled
  } finally {
    toggleLoading.value = false
  }
}

/**
 * 保存会员返佣配置
 */
const saveCommissionConfig = async () => {
  saveLoading.value = true
  try {
    const configs = packageCommissions.value.map(item => ({
      packageId: item.packageId,
      commissionRate: item.commissionRate,
      status: item.status
    }))
    const res = await updateCommissionConfig(configs)
    if (res.data && res.data.code === 200) {
      ElMessage.success('会员返佣配置保存成功')
      await fetchCommissionConfig()
    }
  } catch (error) {
    console.error('保存返佣配置失败:', error)
    ElMessage.error('保存返佣配置失败')
  } finally {
    saveLoading.value = false
  }
}

/**
 * 保存代理商返佣配置
 */
const saveAgentCommissionConfig = async () => {
  agentSaveLoading.value = true
  try {
    const configs = agentPackageCommissions.value.map(item => ({
      packageId: item.packageId,
      commissionRate: item.commissionRate,
      status: item.status
    }))
    const res = await updateAgentCommissionConfig(configs)
    if (res.data && res.data.code === 200) {
      ElMessage.success('代理商返佣配置保存成功')
      await fetchAgentCommissionConfig()
    }
  } catch (error) {
    console.error('保存代理商返佣配置失败:', error)
    ElMessage.error('保存代理商返佣配置失败')
  } finally {
    agentSaveLoading.value = false
  }
}

// 查询返佣规则设置
const fetchRebateList = () => {
  getSystemConfig(6).then(res => {
    if(res.data && res.data.code === 200 && res.data.data) {
      const configMap = {
        'rebate_rule_setting_min_amount': 'minWithdrawAmount',
        'rebate_rule_setting_billing_cycle': 'settlementPeriod',
        'rebate_rule_setting_validity': 'validDays',
        'rebate_rule_setting_freeze_time': 'freezeDays',
        'rebate_rule_setting_is_member': 'inviterMustBeMember',
        'rebate_rule_setting_upper_limit': 'maxInvitesPerUser',
        'multi_level_commission_setting_status': 'enableMultiLevel',
        'multi_level_commission_setting_two': 'secondLevelRate',
        'multi_level_commission_setting_three': 'thirdLevelRate',
        'commission_tip_enabled': 'tipEnabled',
        'commission_tip_content': 'tipContent'
      };

      res.data.data.forEach(item => {
        const key = configMap[item.configKey];
        if (key) {
          if (key === 'validDays' || key === 'freezeDays' || key === 'maxInvitesPerUser') {
            commissionSettings[key] = parseInt(item.configValue) || 0;
          } else if (key === 'minWithdrawAmount' || key === 'secondLevelRate' || key === 'thirdLevelRate') {
            commissionSettings[key] = parseFloat(item.configValue) || 0;
          } else if (key === 'inviterMustBeMember' || key === 'enableMultiLevel' || key === 'tipEnabled') {
            commissionSettings[key] = item.configValue === 'true' || item.configValue === true;
          } else {
            commissionSettings[key] = item.configValue;
          }
        }
      });
    }
  }).catch(error => {
    console.error('获取返佣规则设置失败:', error);
  })
}

/**
 * 刷新方法
 */
const refreshList = () => {
  fetchCommissionConfig()
  fetchAgentCommissionConfig()
  fetchRebateList()
}

// 保存返佣规则设置
const saveSettings = (specificKeys = null) => {
  const configMap = {
    'rebate_rule_setting_min_amount': commissionSettings.minWithdrawAmount,
    'rebate_rule_setting_billing_cycle': commissionSettings.settlementPeriod,
    'rebate_rule_setting_validity': commissionSettings.validDays,
    'rebate_rule_setting_freeze_time': commissionSettings.freezeDays,
    'rebate_rule_setting_is_member': commissionSettings.inviterMustBeMember,
    'rebate_rule_setting_upper_limit': commissionSettings.maxInvitesPerUser,
    'multi_level_commission_setting_status': commissionSettings.enableMultiLevel,
    'multi_level_commission_setting_two': commissionSettings.secondLevelRate,
    'multi_level_commission_setting_three': commissionSettings.thirdLevelRate,
    'commission_tip_enabled': commissionSettings.tipEnabled,
    'commission_tip_content': commissionSettings.tipContent
  };

  let saveData;
  if (specificKeys && Array.isArray(specificKeys) && specificKeys.length > 0) {
    saveData = specificKeys.map(key => ({
      configKey: key,
      configValue: String(configMap[key])
    }));
  } else {
    saveData = Object.keys(configMap).map(key => ({
      configKey: key,
      configValue: String(configMap[key])
    }));
  }

  addSystemConfig(saveData).then(res => {
    if(res.data && res.data.code === 200) {
      ElMessage.success('设置保存成功')
    }
  }).catch(error => {
    ElMessage.error('设置保存失败: ' + error.message)
  })
}

/**
 * 格式化价格
 */
const formatPrice = (price) => {
  if (price === null || price === undefined) return '¥0.00'
  return `¥${Number(price).toFixed(2)}`
}

/**
 * 计算返佣金额
 */
const calculateCommissionAmount = (row) => {
  const price = row.packagePrice || 0
  const rate = row.commissionRate || 0
  const amount = price * (rate / 100)
  return `¥${amount.toFixed(2)}`
}

// 组件加载时初始化数据
onMounted(() => {
  fetchCommissionConfig()
  fetchAgentCommissionConfig()
  fetchRebateList()
})
</script>

<style lang="scss" scoped>
.commission-container {
  padding: 20px;

  .commission-card {
    margin-bottom: 20px;

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .alert-content {
      h4 {
        margin-top: 0;
        margin-bottom: 10px;
      }

      p {
        margin: 5px 0;
      }
    }

    .settings-section {
      margin-top: 30px;

      h3 {
        margin-top: 0;
        margin-bottom: 20px;
        padding-bottom: 10px;
        border-bottom: 1px solid #ebeef5;
        font-size: 16px;
      }
    }

    .commission-table {
      margin-bottom: 20px;

      .unit {
        margin-left: 5px;
        color: #606266;
      }

      .commission-amount {
        color: #f56c6c;
        font-weight: bold;
      }

      .status-cell {
        display: flex;
        align-items: center;
      }
    }

    .table-actions {
      margin-top: 20px;
      text-align: right;
    }

    .commission-form {
      max-width: 800px;

      .unit {
        margin-left: 5px;
        color: #606266;
      }

      .hint {
        margin-left: 10px;
        color: #909399;
        font-size: 13px;
      }
    }

    .multi-level-form {
      max-width: 800px;

      .multi-level-settings {
        margin-top: 20px;
        padding-top: 20px;
        border-top: 1px dashed #ebeef5;
      }

      .unit {
        margin-left: 5px;
        color: #606266;
      }

      .hint {
        margin-left: 10px;
        color: #909399;
        font-size: 13px;
      }
    }

    .disabled-state {
      padding: 40px 0;
      text-align: center;

      p {
        margin: 10px 0;
        color: #909399;
      }
    }
  }
}
</style>
