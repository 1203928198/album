<!--
 * 代理商设置页面
 * 管理代理商功能开关和代理商套餐
 * @author BlackJack
 * @date 2026-01-12
-->
<template>
  <div class="agent-setting-container">
    <!-- 代理商功能开关 -->
    <el-card class="agent-switch-card">
      <template #header>
        <div class="card-header">
          <span>代理商功能设置</span>
        </div>
      </template>
      <el-form label-width="150px" label-position="left">
        <el-form-item label="代理商功能">
          <el-switch
            v-model="agentEnabled"
            :loading="switchLoading"
            @change="handleToggleAgentEnabled"
          />
          <span class="switch-label">{{ agentEnabled ? '已启用' : '已禁用' }}</span>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 代理商套餐列表 -->
    <el-card class="agent-package-card" v-if="agentEnabled">
      <template #header>
        <div class="card-header">
          <span>代理商套餐列表</span>
          <div>
            <el-button @click="refreshList" icon="Refresh">刷新</el-button>
            <el-button type="primary" @click="handleAddPackage" icon="Plus">添加套餐</el-button>
          </div>
        </div>
      </template>

      <el-table :data="packageList" v-loading="tableLoading" border stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="packageName" label="套餐名称" min-width="120" />
        <el-table-column label="等级" width="120">
          <template #default="{ row }">
            <el-tag :type="row.agentLevel === 1 ? '' : 'success'" size="small">
              {{ row.agentLevel === 1 ? '一级代理商' : '二级代理商' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="packagePrice" label="原价" width="120">
          <template #default="{ row }">
            ¥{{ row.packagePrice?.toFixed(2) || '0.00' }}
          </template>
        </el-table-column>
        <el-table-column label="售价" width="120">
          <template #default="{ row }">
            <span v-if="row.activityPrice" style="color: #f56c6c">¥{{ row.activityPrice.toFixed(2) }}</span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="discountRate" label="批发折扣" width="120">
          <template #default="{ row }">
            {{ row.discountRate ? (row.discountRate * 10).toFixed(1) + '折' : '-' }}
          </template>
        </el-table-column>
        <el-table-column label="套餐时长" width="120">
          <template #default="{ row }">
            <span v-if="row.durationValue">
              {{ row.durationValue }}{{ {1:'天', 2:'个月', 3:'年'}[row.durationType] }}
            </span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="cardCount" label="包含卡密" width="100">
          <template #default="{ row }">
            {{ row.cardCount || 0 }}张
          </template>
        </el-table-column>
        <el-table-column label="卡密配置" min-width="220">
          <template #default="{ row }">
            <div v-if="row.cardConfigs && row.cardConfigs.length > 0">
              <el-tag
                v-for="(config, ci) in row.cardConfigs"
                :key="ci"
                :type="config.cardType === 2 ? 'warning' : ''"
                size="small"
                style="margin-right: 5px; margin-bottom: 5px;"
              >
                <template v-if="config.cardType === 2">
                  [代理商] {{ config.targetAgentPackageName }}×{{ config.cardCount }}
                </template>
                <template v-else>
                  {{ config.membershipPackageName }}×{{ config.cardCount }}
                </template>
              </el-tag>
            </div>
            <span v-else class="text-muted">未配置</span>
          </template>
        </el-table-column>
        <el-table-column prop="sortOrder" label="排序" width="120">
          <template #default="{ row }">
            <el-input-number
              v-model="row.sortOrder"
              :min="0"
              :max="9999"
              size="small"
              controls-position="right"
              style="width: 100px;"
              @blur="() => handleSortOrderBlur(row)"
            />
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-switch
              v-model="row.status"
              :active-value="1"
              :inactive-value="0"
              @change="handleToggleStatus(row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleEditPackage(row)">编辑</el-button>
            <el-button type="warning" link @click="handleGenerateCards(row)">生成卡密</el-button>
            <el-button type="danger" link @click="handleDeletePackage(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div class="pagination-container">
        <el-pagination
          v-model:current-page="pagination.page"
          v-model:page-size="pagination.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 套餐编辑弹框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="700px"
      :close-on-click-modal="false"
    >
      <el-form
        ref="packageFormRef"
        :model="packageForm"
        :rules="packageRules"
        label-width="120px"
      >
        <el-form-item label="套餐名称" prop="packageName">
          <el-input v-model="packageForm.packageName" placeholder="请输入套餐名称" />
        </el-form-item>
        <el-form-item label="套餐图片">
          <el-upload
            class="package-image-uploader"
            :show-file-list="false"
            :http-request="customPackageImageUpload"
            accept="image/*"
          >
            <el-image
              v-if="packageForm.packageImage"
              :src="packageForm.packageImage"
              style="width: 80px; height: 80px;"
              fit="contain"
            />
            <el-icon v-else class="package-image-uploader-icon" :size="28"><Plus /></el-icon>
          </el-upload>
          <el-button
            v-if="packageForm.packageImage"
            type="danger"
            link
            @click="packageForm.packageImage = ''"
            style="margin-left: 10px;"
          >删除图片</el-button>
        </el-form-item>
        <el-form-item label="代理商等级" prop="agentLevel">
          <el-select v-model="packageForm.agentLevel" placeholder="请选择代理商等级">
            <el-option label="一级代理商" :value="1" />
            <el-option label="二级代理商" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="售价" prop="activityPrice">
          <el-input-number
            v-model="packageForm.activityPrice"
            :min="0"
            :precision="2"
            :controls="false"
            placeholder="请输入售价"
            style="width: 200px;"
          />
          <span class="unit">元</span>
        </el-form-item>
        <el-form-item label="原价" prop="packagePrice">
          <el-input-number
            v-model="packageForm.packagePrice"
            :min="0"
            :precision="2"
            style="width: 200px;"
          />
          <span class="unit">元</span>
        </el-form-item>
        <!-- <el-form-item label="活动时间" v-if="packageForm.activityPrice">
          <el-date-picker
            v-model="packageForm.activityTimeRange"
            type="datetimerange"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
          />
        </el-form-item> -->
        <el-form-item label="套餐时长">
          <el-input-number v-model="packageForm.durationValue" :min="1" style="width: 120px;" />
          <el-select v-model="packageForm.durationType" style="width: 100px; margin-left: 10px;">
            <el-option label="天" :value="1" />
            <el-option label="月" :value="2" />
            <el-option label="年" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="批发折扣" prop="discountRate">
          <el-input-number
            v-model="packageForm.discountRate"
            :min="0.01"
            :max="1"
            :precision="2"
            :step="0.05"
            style="width: 200px;"
          />
          <span class="unit">（如0.85表示8.5折）</span>
        </el-form-item>
        <el-form-item label="套餐描述" prop="description">
          <el-input
            v-model="packageForm.description"
            type="textarea"
            :rows="3"
            placeholder="请输入套餐描述"
          />
        </el-form-item>
        <el-form-item label="返佣比例">
          <el-input-number
            v-model="packageForm.rebateRatio"
            :min="0"
            :max="100"
            :precision="2"
            @change="calcEstimatedRebate"
            style="width: 200px;"
          />
          <span class="unit">%</span>
          <span style="margin-left: 15px; color: #f56c6c; font-weight: bold;">
            预计返佣金额：¥{{ estimatedRebate.toFixed(2) }}
          </span>
        </el-form-item>
        <el-form-item label="排序" prop="sortOrder">
          <el-input-number
            v-model="packageForm.sortOrder"
            :min="0"
            style="width: 200px;"
          />
          <span class="unit">（数字越小越靠前）</span>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="packageForm.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-divider content-position="left">卡密配置</el-divider>
        <el-form-item label="包含卡密">
          <el-table :data="packageForm.cardConfigs" border size="small" style="width: 100%;">
            <el-table-column label="卡密类型" width="140">
              <template #default="{ row }">
                <el-select v-model="row.cardType" placeholder="类型" @change="onCardTypeChange(row)">
                  <el-option label="会员卡密" :value="1" />
                  <el-option v-if="packageForm.agentLevel === 1" label="代理商卡密" :value="2" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="关联套餐" min-width="180">
              <template #default="{ row, $index }">
                <!-- cardType=1：选择会员套餐 -->
                <el-select
                  v-if="!row.cardType || row.cardType === 1"
                  v-model="row.membershipPackageId"
                  placeholder="请选择会员套餐"
                  style="width: 100%;"
                >
                  <el-option
                    v-for="item in membershipOptions"
                    :key="item.id"
                    :label="item.packageName"
                    :value="item.id"
                    :disabled="isMembershipSelected(item.id, $index)"
                  />
                </el-select>
                <!-- cardType=2：选择2级代理商套餐 -->
                <el-select
                  v-if="row.cardType === 2"
                  v-model="row.targetAgentPackageId"
                  placeholder="请选择2级代理商套餐"
                  style="width: 100%;"
                >
                  <el-option
                    v-for="item in level2AgentPackages"
                    :key="item.id"
                    :label="item.packageName"
                    :value="item.id"
                  />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="卡密数量" width="150">
              <template #default="{ row }">
                <el-input-number
                  v-model="row.cardCount"
                  :min="1"
                  size="small"
                  style="width: 100%;"
                />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80">
              <template #default="{ $index }">
                <el-button
                  type="danger"
                  link
                  @click="handleRemoveCardConfig($index)"
                >
                  删除
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-button
            type="primary"
            plain
            size="small"
            @click="handleAddCardConfig"
            style="margin-top: 10px;"
            icon="Plus"
          >
            添加卡密配置
          </el-button>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>

    <!-- 生成卡密弹框 -->
    <el-dialog
      v-model="generateCardDialogVisible"
      title="生成代理商卡密"
      width="450px"
      :close-on-click-modal="false"
    >
      <el-form label-width="100px">
        <el-form-item label="套餐名称">
          <span>{{ generateCardForm.packageName }}</span>
        </el-form-item>
        <el-form-item label="生成数量" required>
          <el-input-number
            v-model="generateCardForm.quantity"
            :min="1"
            :max="1000"
            :step="10"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="generateCardDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="generateCardLoading" @click="confirmGenerateCards">
          确认生成
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>


<script setup>
import { uploadedImageUrl } from '@/utils/uploadResult'
/**
 * 代理商设置页面脚本
 * @author BlackJack
 * @date 2026-01-12
 */
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAgentPackageList,
  getAgentPackageDetail,
  createAgentPackage,
  updateAgentPackage,
  deleteAgentPackage,
  toggleAgentPackageStatus,
  getAgentStatus,
  toggleAgentEnabled,
  getAdminPackageList,
  generateAgentCards,
  getEnabledAgentPackageList,
  upLoadImg
} from '@/api'

// 代理商功能开关
const agentEnabled = ref(false)
const switchLoading = ref(false)

// 表格数据
const packageList = ref([])
const tableLoading = ref(false)
const originalSortOrderMap = ref({})

// 分页
const pagination = reactive({
  page: 1,
  pageSize: 10,
  total: 0
})

// 会员套餐选项
const membershipOptions = ref([])
// 2级代理商套餐选项（用于cardType=2时选择）
const level2AgentPackages = ref([])

// 弹框相关
const dialogVisible = ref(false)
const dialogTitle = computed(() => packageForm.id ? '编辑代理商套餐' : '添加代理商套餐')
const submitLoading = ref(false)
const packageFormRef = ref(null)
const estimatedRebate = ref(0)

// 套餐表单
const packageForm = reactive({
  id: null,
  packageName: '',
  agentLevel: 1,
  packagePrice: 0,
  activityPrice: null,
  activityTimeRange: null,
  durationType: 2,
  durationValue: 1,
  discountRate: 0.85,
  description: '',
  sortOrder: 0,
  status: 1,
  packageImage: '',
  rebateRatio: 0,
  estimatedRebate: 0,
  cardConfigs: []
})

// 表单验证规则
const packageRules = {
  packageName: [
    { required: true, message: '请输入套餐名称', trigger: 'blur' }
  ],
  agentLevel: [
    { required: true, message: '请选择代理商等级', trigger: 'change' }
  ],
  packagePrice: [
    { required: true, message: '请输入原价', trigger: 'blur' }
  ],
  activityPrice: [
    { required: true, message: '请输入售价', trigger: 'change' }
  ],
  discountRate: [
    { required: true, message: '请输入批发折扣', trigger: 'blur' }
  ]
}

// 生成卡密相关
const generateCardDialogVisible = ref(false)
const generateCardLoading = ref(false)
const generateCardForm = reactive({
  agentPackageId: null,
  packageName: '',
  quantity: 10
})

const calcEstimatedRebate = () => {
  if (!packageForm.activityPrice || !packageForm.rebateRatio) {
    estimatedRebate.value = 0
  } else {
    estimatedRebate.value = Math.round(packageForm.activityPrice * (packageForm.rebateRatio / 100) * 100) / 100
  }
}

/**
 * 获取代理商功能状态
 * @author BlackJack
 * @date 2026-01-12
 */
const fetchAgentStatus = async () => {
  try {
    const res = await getAgentStatus()
    if (res.data && res.data.code === 200) {
      agentEnabled.value = res.data.data.enabled
    }
  } catch (error) {
    console.error('获取代理商功能状态失败:', error)
  }
}

/**
 * 切换代理商功能开关
 * @author BlackJack
 * @date 2026-01-12
 */
const handleToggleAgentEnabled = async (value) => {
  switchLoading.value = true
  try {
    const res = await toggleAgentEnabled(value)
    if (res.data && res.data.code === 200) {
      ElMessage.success(value ? '代理商功能已启用' : '代理商功能已禁用')
      if (value) {
        fetchPackageList()
      }
    } else {
      agentEnabled.value = !value
      ElMessage.error(res.data?.message || '操作失败')
    }
  } catch (error) {
    agentEnabled.value = !value
    ElMessage.error('操作失败: ' + error.message)
  } finally {
    switchLoading.value = false
  }
}

/**
 * 获取代理商套餐列表
 * @author BlackJack
 * @date 2026-01-12
 */
const fetchPackageList = async () => {
  tableLoading.value = true
  try {
    const res = await getAgentPackageList({
      page: pagination.page,
      pageSize: pagination.pageSize
    })
    if (res.data && res.data.code === 200) {
      packageList.value = res.data.data.items || []
      packageList.value.forEach(item => {
        originalSortOrderMap.value[item.id] = item.sortOrder
      })
      pagination.total = res.data.data.total || 0
    }
  } catch (error) {
    console.error('获取代理商套餐列表失败:', error)
    ElMessage.error('获取代理商套餐列表失败')
  } finally {
    tableLoading.value = false
  }
}

/**
 * 获取会员套餐列表
 * @author BlackJack
 * @date 2026-01-12
 * @update 2026-02-12 只获取启用状态的套餐，避免配置时报错
 */
const fetchMembershipList = async () => {
  try {
    const res = await getAdminPackageList({ page: 1, limit: 100, status: 1 })
    if (res.data && res.data.code === 200) {
      membershipOptions.value = res.data.data.items || []
    }
  } catch (error) {
    console.error('获取会员套餐列表失败:', error)
  }
}

/**
 * 获取启用的2级代理商套餐列表（用于cardType=2配置选项）
 */
const fetchLevel2AgentPackages = async () => {
  try {
    const res = await getEnabledAgentPackageList()
    if (res.data && res.data.code === 200) {
      const allPackages = res.data.data || []
      level2AgentPackages.value = allPackages.filter(p => p.agentLevel === 2)
    }
  } catch (error) {
    console.error('获取2级代理商套餐列表失败:', error)
  }
}


/**
 * 刷新列表
 * @author BlackJack
 * @date 2026-01-12
 */
const refreshList = () => {
  fetchPackageList()
}

/**
 * 分页大小改变
 * @author BlackJack
 * @date 2026-01-12
 */
const handleSizeChange = (size) => {
  pagination.pageSize = size
  fetchPackageList()
}

/**
 * 页码改变
 * @author BlackJack
 * @date 2026-01-12
 */
const handleCurrentChange = (page) => {
  pagination.page = page
  fetchPackageList()
}

/**
 * 切换套餐状态
 * @author BlackJack
 * @date 2026-01-12
 */
const handleToggleStatus = async (row) => {
  try {
    const res = await toggleAgentPackageStatus(row.id, row.status)
    if (res.data && res.data.code === 200) {
      ElMessage.success('状态更新成功')
    } else {
      row.status = row.status === 1 ? 0 : 1
      ElMessage.error(res.data?.message || '状态更新失败')
    }
  } catch (error) {
    row.status = row.status === 1 ? 0 : 1
    ElMessage.error('状态更新失败: ' + error.message)
  }
}

/**
 * 排序值失焦保存
 * @param {object} row 当前行
 */
const handleSortOrderBlur = async (row) => {
  const newOrder = row.sortOrder
  const originalOrder = originalSortOrderMap.value[row.id]

  if (newOrder === originalOrder) {
    return
  }

  if (newOrder === null || newOrder === undefined || newOrder < 0) {
    ElMessage.warning('排序值必须为非负整数')
    row.sortOrder = originalOrder ?? 0
    return
  }

  try {
    const res = await updateAgentPackage(row.id, { sortOrder: newOrder })
    if (res.data && res.data.code === 200) {
      ElMessage.success('排序更新成功')
      originalSortOrderMap.value[row.id] = newOrder
    } else {
      ElMessage.error(res.data?.message || '排序更新失败')
      row.sortOrder = originalOrder
    }
  } catch (error) {
    row.sortOrder = originalOrder
    ElMessage.error('排序更新失败: ' + error.message)
  }
}

/**
 * 重置表单
 * @author BlackJack
 * @date 2026-01-12
 */
const resetForm = () => {
  packageForm.id = null
  packageForm.packageName = ''
  packageForm.agentLevel = 1
  packageForm.packagePrice = 0
  packageForm.activityPrice = null
  packageForm.activityTimeRange = null
  packageForm.durationType = 2
  packageForm.durationValue = 1
  packageForm.discountRate = 0.85
  packageForm.description = ''
  packageForm.sortOrder = 0
  packageForm.status = 1
  packageForm.packageImage = ''
  packageForm.rebateRatio = 0
  packageForm.estimatedRebate = 0
  estimatedRebate.value = 0
  packageForm.cardConfigs = []
}

/**
 * 添加套餐
 * @author BlackJack
 * @date 2026-01-12
 */
const handleAddPackage = () => {
  resetForm()
  fetchMembershipList()
  fetchLevel2AgentPackages()
  dialogVisible.value = true
}

/**
 * 编辑套餐
 * @author BlackJack
 * @date 2026-01-12
 */
const handleEditPackage = async (row) => {
  resetForm()
  fetchMembershipList()
  fetchLevel2AgentPackages()

  try {
    const res = await getAgentPackageDetail(row.id)
    if (res.data && res.data.code === 200) {
      const data = res.data.data
      packageForm.id = data.id
      packageForm.packageName = data.packageName
      packageForm.agentLevel = data.agentLevel || 1
      packageForm.packagePrice = data.packagePrice
      packageForm.activityPrice = data.activityPrice || null
      packageForm.durationType = data.durationType || 2
      packageForm.durationValue = data.durationValue || 1
      packageForm.discountRate = data.discountRate
      packageForm.description = data.description
      packageForm.sortOrder = data.sortOrder
      packageForm.status = data.status
      packageForm.packageImage = data.packageImage || ''
      packageForm.rebateRatio = data.rebateRatio || 0
      calcEstimatedRebate()
      // 活动时间范围（统一转为空格分隔格式，与value-format一致）
      if (data.activityStartTime && data.activityEndTime) {
        packageForm.activityTimeRange = [
          data.activityStartTime.replace('T', ' '),
          data.activityEndTime.replace('T', ' ')
        ]
      } else {
        packageForm.activityTimeRange = null
      }
      // 卡密配置回显（兼容cardType）
      packageForm.cardConfigs = (data.cardConfigs || []).map(config => ({
        cardType: config.cardType || 1,
        membershipPackageId: config.membershipPackageId,
        targetAgentPackageId: config.targetAgentPackageId,
        cardCount: config.cardCount
      }))
      dialogVisible.value = true
    }
  } catch (error) {
    ElMessage.error('获取套餐详情失败: ' + error.message)
  }
}

/**
 * 删除套餐
 * @author BlackJack
 * @date 2026-01-12
 */
const handleDeletePackage = (row) => {
  ElMessageBox.confirm(
    `确定要删除代理商套餐"${row.packageName}"吗？`,
    '警告',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(async () => {
    try {
      const res = await deleteAgentPackage(row.id)
      if (res.data && res.data.code === 200) {
        ElMessage.success('删除成功')
        fetchPackageList()
      } else {
        ElMessage.error(res.data?.message || '删除失败')
      }
    } catch (error) {
      ElMessage.error('删除失败: ' + error.message)
    }
  }).catch(() => {})
}


/**
 * 添加卡密配置
 * @author BlackJack
 * @date 2026-01-12
 */
const handleAddCardConfig = () => {
  packageForm.cardConfigs.push({
    cardType: 1,
    membershipPackageId: null,
    targetAgentPackageId: null,
    cardCount: 1
  })
}

/**
 * 删除卡密配置
 * @author BlackJack
 * @date 2026-01-12
 */
const handleRemoveCardConfig = (index) => {
  packageForm.cardConfigs.splice(index, 1)
}

/**
 * 卡密类型切换时清空关联字段
 */
const onCardTypeChange = (row) => {
  row.membershipPackageId = null
  row.targetAgentPackageId = null
}

/**
 * 检查会员套餐是否已被选择（同类型去重）
 * @author BlackJack
 * @date 2026-01-12
 */
const isMembershipSelected = (packageId, currentIndex) => {
  return packageForm.cardConfigs.some((config, index) =>
    index !== currentIndex && config.cardType === 1 && config.membershipPackageId === packageId
  )
}

/**
 * 提交表单
 * @author BlackJack
 * @date 2026-01-12
 */
const handleSubmit = async () => {
  if (!packageFormRef.value) return

  await packageFormRef.value.validate(async (valid) => {
    if (!valid) return

    // 验证卡密配置
    const validConfigs = packageForm.cardConfigs.filter(config => {
      if (config.cardType === 2) {
        return config.targetAgentPackageId && config.cardCount > 0
      }
      return config.membershipPackageId && config.cardCount > 0
    })

    submitLoading.value = true
    try {
      const submitData = {
        packageName: packageForm.packageName,
        agentLevel: packageForm.agentLevel,
        packagePrice: packageForm.packagePrice,
        activityPrice: packageForm.activityPrice,
        activityStartTime: packageForm.activityTimeRange ? packageForm.activityTimeRange[0] : null,
        activityEndTime: packageForm.activityTimeRange ? packageForm.activityTimeRange[1] : null,
        durationType: packageForm.durationType,
        durationValue: packageForm.durationValue,
        discountRate: packageForm.discountRate,
        description: packageForm.description,
        sortOrder: packageForm.sortOrder,
        status: packageForm.status,
        packageImage: packageForm.packageImage || null,
        rebateRatio: packageForm.rebateRatio,
        estimatedRebate: estimatedRebate.value,
        cardConfigs: validConfigs.map(c => ({
          cardType: c.cardType || 1,
          membershipPackageId: c.cardType === 2 ? null : c.membershipPackageId,
          targetAgentPackageId: c.cardType === 2 ? c.targetAgentPackageId : null,
          cardCount: c.cardCount
        }))
      }

      let res
      if (packageForm.id) {
        res = await updateAgentPackage(packageForm.id, submitData)
      } else {
        res = await createAgentPackage(submitData)
      }

      if (res.data && res.data.code === 200) {
        ElMessage.success(packageForm.id ? '更新成功' : '创建成功')
        dialogVisible.value = false
        fetchPackageList()
      } else {
        ElMessage.error(res.data?.message || '操作失败')
      }
    } catch (error) {
      ElMessage.error('操作失败: ' + error.message)
    } finally {
      submitLoading.value = false
    }
  })
}

/**
 * 上传套餐图片
 */
const customPackageImageUpload = async (options) => {
  const formData = new FormData()
  formData.append('file', options.file)
  formData.append('path', '/images/')
  formData.append('fileType', 'images/agent-package')

  try {
    const response = await upLoadImg(formData)
    packageForm.packageImage = uploadedImageUrl(response)
    options.onSuccess?.(response.data)
    ElMessage.success('图片上传成功，保存套餐后生效')
  } catch (error) {
    options.onError?.(error)
    ElMessage.error('图片上传失败: ' + (error.message || '未知错误'))
  }
}

// 页面初始化
onMounted(() => {
  fetchAgentStatus()
  fetchPackageList()
})

/**
 * 打开生成卡密弹框
 * @author BlackJack
 * @date 2026-02-15
 */
const handleGenerateCards = (row) => {
  generateCardForm.agentPackageId = row.id
  generateCardForm.packageName = row.packageName
  generateCardForm.quantity = 10
  generateCardDialogVisible.value = true
}

/**
 * 确认生成代理商卡密
 * @author BlackJack
 * @date 2026-02-15
 */
const confirmGenerateCards = async () => {
  if (!generateCardForm.quantity || generateCardForm.quantity < 1) {
    ElMessage.warning('请输入有效的生成数量')
    return
  }
  generateCardLoading.value = true
  try {
    const res = await generateAgentCards({
      agentPackageId: generateCardForm.agentPackageId,
      quantity: generateCardForm.quantity
    })
    if (res.data && res.data.code === 200) {
      ElMessage.success(`成功生成 ${res.data.data} 张代理商卡密`)
      generateCardDialogVisible.value = false
    } else {
      ElMessage.error(res.data?.message || '生成失败')
    }
  } catch (error) {
    ElMessage.error('生成失败: ' + error.message)
  } finally {
    generateCardLoading.value = false
  }
}
</script>

<style lang="scss" scoped>
.agent-setting-container {
  padding: 20px;

  .agent-switch-card {
    margin-bottom: 20px;

    .switch-label {
      margin-left: 10px;
      color: #606266;
    }
  }

  .agent-package-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .text-muted {
      color: #909399;
    }

    .pagination-container {
      margin-top: 20px;
      display: flex;
      justify-content: flex-end;
    }
  }

  .unit {
    margin-left: 10px;
    color: #606266;
    font-size: 14px;
  }

  .package-image-uploader {
    :deep(.el-upload) {
      border: 1px dashed #d9d9d9;
      border-radius: 6px;
      cursor: pointer;
      position: relative;
      overflow: hidden;
      width: 80px;
      height: 80px;
      display: flex;
      align-items: center;
      justify-content: center;
      transition: border-color 0.3s;

      &:hover {
        border-color: #409eff;
      }
    }
  }

  .package-image-uploader-icon {
    color: #8c939d;
  }
}
</style>
