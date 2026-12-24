<!--
 * 提现审核管理页面
 * @author BlackJack
 * @date 2026-01-12
 * @update BlackJack 2026-01-12 增加提现审核设置区域、状态筛选、审核操作按钮
-->
<template>
  <div class="withdrawal-container">
    <!-- 自营收入汇总 -->
    <el-card class="summary-card" shadow="never">
      <template #header>
        <div class="card-header">
          <span>自营收入汇总</span>
          <el-button text size="small" @click="fetchSummary" :loading="summaryLoading">刷新</el-button>
        </div>
      </template>
      <div class="summary-grid">
        <div class="summary-item profit">
          <div class="summary-value">{{ formatMoney(summaryData.totalProfitAmount) }}</div>
          <div class="summary-label">自营总利润</div>
        </div>
        <div class="summary-item">
          <div class="summary-value">{{ formatMoney(summaryData.totalOrderAmount) }}</div>
          <div class="summary-label">自营订单总额</div>
        </div>
        <div class="summary-item">
          <div class="summary-value">{{ formatMoney(summaryData.totalRechargeAmount) }}</div>
          <div class="summary-label">充值总额</div>
        </div>
        <div class="summary-item">
          <div class="summary-value">{{ formatMoney(summaryData.totalWithdrawAmount) }}</div>
          <div class="summary-label">已提现总额</div>
        </div>
        <div class="summary-item">
          <div class="summary-value warn">{{ formatMoney(summaryData.pendingWithdrawAmount) }}</div>
          <div class="summary-label">待审核提现</div>
        </div>
        <div class="summary-item">
          <div class="summary-value warn">{{ formatMoney(summaryData.pendingSettlementAmount) }}</div>
          <div class="summary-label">待结算利润</div>
        </div>
        <div class="summary-item">
          <div class="summary-value">{{ formatInt(summaryData.orderCount) }}</div>
          <div class="summary-label">自营订单数</div>
        </div>
        <div class="summary-item">
          <div class="summary-value">{{ formatInt(summaryData.totalUserCount) }}</div>
          <div class="summary-label">参与用户数</div>
        </div>
      </div>
    </el-card>

    <!-- 提现审核设置区域 -->
    <el-card class="config-card">
      <template #header>
        <div class="card-header">
          <span>提现审核设置</span>
          <el-button type="primary" size="small" @click="saveConfig" :loading="configSaving">
            保存设置
          </el-button>
        </div>
      </template>
      <el-form :model="configForm" inline label-width="100px" v-loading="configLoading">
        <el-form-item label="审核开关">
          <el-switch
            v-model="configForm.reviewEnabled"
            active-text="启用"
            inactive-text="禁用"
          />
        </el-form-item>
        <el-form-item label="审核阈值">
          <el-input-number
            v-model="configForm.reviewThreshold"
            :min="0"
            :precision="2"
            :step="10"
            :disabled="!configForm.reviewEnabled"
          />
          <span class="threshold-tip">元（超过此金额需人工审核）</span>
        </el-form-item>
      </el-form>
      <div class="config-tip">
        <el-alert
          :title="configTipText"
          :type="configForm.reviewEnabled ? 'warning' : 'info'"
          :closable="false"
          show-icon
        />
      </div>
    </el-card>

    <!-- 提现列表 -->
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>提现记录</span>
        </div>
      </template>
      
      <!-- 搜索表单 -->
      <el-form :model="searchForm" inline class="search-form">
        <el-form-item label="用户ID">
          <el-input v-model="searchForm.userId" placeholder="请输入用户ID" clearable style="width: 150px" />
        </el-form-item>
        <el-form-item label="提现状态">
          <el-select v-model="searchForm.status" placeholder="全部状态" clearable style="width: 150px">
            <el-option label="全部" value="" />
            <el-option label="申请中" :value="1" />
            <el-option label="审核通过" :value="2" />
            <el-option label="审核拒绝" :value="3" />
            <el-option label="打款中" :value="4" />
            <el-option label="已完成" :value="5" />
            <el-option label="已取消" :value="6" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请时间">
          <el-date-picker
            v-model="searchForm.dateRange"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 360px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
      
      <!-- 数据表格 -->
      <el-table 
        :data="tableData" 
        style="width: 100%" 
        v-loading="loading"
      >
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="username" label="用户" width="180">
          <template #default="scope">
            <div style="display: flex; align-items: center; gap: 10px">
              <el-avatar :size="32" :src="scope.row.avatar || undefined">
                {{ (scope.row.nickname || scope.row.username || '用').slice(0, 1) }}
              </el-avatar>
              <div>
                <div>{{ scope.row.nickname || '-' }}</div>
                <div class="sub-text">ID: {{ scope.row.userId }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="amount" label="提现金额" width="120">
          <template #default="scope">
            <span class="amount-text">¥{{ formatAmount(scope.row.amount) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="accountType" label="收入类型" width="100">
          <template #default="scope">
            <el-tag :type="getIncomeTypeTag(scope.row.accountType)" size="small">
              {{ scope.row.accountTypeName || getIncomeTypeName(scope.row.accountType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <el-tag :type="getStatusType(scope.row.status)" size="small">
              {{ getStatusName(scope.row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="申请时间" width="170">
          <template #default="scope">
            {{ formatDateTime(scope.row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column prop="completeTime" label="处理时间" width="170">
          <template #default="scope">
            {{ formatDateTime(scope.row.completeTime) }}
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="150" show-overflow-tooltip>
          <template #default="scope">
            {{ scope.row.remark || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="scope">
            <el-button 
              size="small" 
              type="primary"
              link
              @click="handleViewDetails(scope.row)"
            >
              详情
            </el-button>
            <template v-if="scope.row.status === 1">
              <el-button 
                size="small" 
                type="success"
                link
                @click="handleApprove(scope.row)"
              >
                通过
              </el-button>
              <el-button 
                size="small" 
                type="danger"
                link
                @click="handleReject(scope.row)"
              >
                拒绝
              </el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
      
      <!-- 分页 -->
      <div class="pagination-container">
        <el-pagination
          :current-page="currentPage"
          :page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>
    
    <!-- 查看详情对话框 -->
    <el-dialog
      v-model="detailsDialogVisible"
      title="提现详情"
      width="550px"
    >
      <el-descriptions :column="2" border>
        <el-descriptions-item label="提现ID">{{ currentRecord.id }}</el-descriptions-item>
        <el-descriptions-item label="用户">
          <div>{{ currentRecord.nickname || '-' }}</div>
          <div class="sub-text">ID: {{ currentRecord.userId }}</div>
        </el-descriptions-item>
        <el-descriptions-item label="提现金额">
          <span class="amount-text">¥{{ formatAmount(currentRecord.amount) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="收入类型">
          <el-tag :type="getIncomeTypeTag(currentRecord.accountType)" size="small">
            {{ currentRecord.accountTypeName || getIncomeTypeName(currentRecord.accountType) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="提现状态">
          <el-tag :type="getStatusType(currentRecord.status)" size="small">
            {{ getStatusName(currentRecord.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="申请时间" :span="2">{{ formatDateTime(currentRecord.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="处理时间" :span="2">{{ formatDateTime(currentRecord.completeTime) }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ currentRecord.remark || '-' }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailsDialogVisible = false">关闭</el-button>
        <template v-if="currentRecord.status === 1">
          <el-button type="success" @click="handleApprove(currentRecord)">审核通过</el-button>
          <el-button type="danger" @click="handleReject(currentRecord)">审核拒绝</el-button>
        </template>
      </template>
    </el-dialog>
    
    <!-- 拒绝原因对话框 -->
    <el-dialog
      v-model="rejectDialogVisible"
      title="拒绝提现"
      width="450px"
    >
      <el-form :model="rejectForm" :rules="rejectRules" ref="rejectFormRef" label-width="80px">
        <el-form-item label="提现ID">
          <span>{{ rejectRecord.id }}</span>
        </el-form-item>
        <el-form-item label="提现金额">
          <span class="amount-text">¥{{ formatAmount(rejectRecord.amount) }}</span>
        </el-form-item>
        <el-form-item label="拒绝原因" prop="reason">
          <el-input 
            type="textarea" 
            v-model="rejectForm.reason" 
            placeholder="请输入拒绝原因（必填）" 
            :rows="3"
            maxlength="200"
            show-word-limit
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectDialogVisible = false">取消</el-button>
        <el-button type="danger" @click="submitReject" :loading="rejectLoading">确认拒绝</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { 
  getWithdrawalConfig, 
  updateWithdrawalConfig, 
  getWithdrawalList, 
  approveWithdrawal, 
  rejectWithdrawal,
  getWithdrawalSummary
} from '@/api'

// ======================== 提现审核配置 ========================

const configForm = reactive({
  reviewEnabled: false,
  reviewThreshold: 100
})
const configLoading = ref(false)
const configSaving = ref(false)

/**
 * 配置提示文本
 * @author BlackJack
 * @date 2026-01-12
 */
const configTipText = computed(() => {
  if (!configForm.reviewEnabled) {
    return '审核已关闭，所有提现申请将自动处理（直接调用微信商家转账API）'
  }
  return `审核已启用，提现金额超过 ${configForm.reviewThreshold} 元的申请需要人工审核`
})

// ======================== 自营收入汇总 ========================

const summaryData = reactive({
  totalProfitAmount: 0,
  totalOrderAmount: 0,
  totalRechargeAmount: 0,
  totalWithdrawAmount: 0,
  pendingWithdrawAmount: 0,
  pendingSettlementAmount: 0,
  orderCount: 0,
  totalUserCount: 0
})
const summaryLoading = ref(false)

const fetchSummary = async () => {
  summaryLoading.value = true
  try {
    const res = await getWithdrawalSummary()
    const body = res && res.data
    if (body && body.code === 200 && body.data) {
      Object.assign(summaryData, body.data)
    } else {
      ElMessage.warning((body && body.message) || '加载汇总数据失败')
    }
  } catch (error) {
    console.error('加载自营收入汇总失败:', error)
  } finally {
    summaryLoading.value = false
  }
}

const formatMoney = (value) => {
  if (value === null || value === undefined || value === '') return '¥0.00'
  const num = Number(value)
  if (Number.isNaN(num)) return '¥0.00'
  return '¥' + num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

const formatInt = (value) => {
  if (value === null || value === undefined || value === '') return '0'
  const num = Number(value)
  if (Number.isNaN(num)) return '0'
  return num.toLocaleString('zh-CN')
}

/**
 * 加载提现审核配置
 * @author BlackJack
 * @date 2026-01-12
 */
const loadConfig = async () => {
  configLoading.value = true
  try {
    const res = await getWithdrawalConfig()
    if (res.data && res.data.code === 200) {
      const data = res.data.data || {}
      configForm.reviewEnabled = data.reviewEnabled || false
      configForm.reviewThreshold = data.reviewThreshold || 100
    }
  } catch (error) {
    console.error('加载提现配置失败:', error)
    ElMessage.error('加载提现配置失败')
  } finally {
    configLoading.value = false
  }
}

/**
 * 保存提现审核配置
 * @author BlackJack
 * @date 2026-01-12
 */
const saveConfig = async () => {
  configSaving.value = true
  try {
    const res = await updateWithdrawalConfig({
      reviewEnabled: configForm.reviewEnabled,
      reviewThreshold: configForm.reviewThreshold
    })
    if (res.data && res.data.code === 200) {
      ElMessage.success('保存成功')
    } else {
      ElMessage.error(res.data?.message || '保存失败')
    }
  } catch (error) {
    console.error('保存提现配置失败:', error)
    ElMessage.error('保存失败')
  } finally {
    configSaving.value = false
  }
}

// ======================== 提现列表 ========================

const searchForm = reactive({
  userId: '',
  status: '',
  dateRange: null
})

const tableData = ref([])
const loading = ref(false)

// 分页参数（使用独立ref以确保响应性）
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)

/**
 * 加载提现列表
 * @author BlackJack
 * @date 2026-01-12
 */
const fetchData = async () => {
  loading.value = true
  try {
    const params = {
      page: currentPage.value,
      pageSize: pageSize.value
    }

    if (searchForm.userId) {
      params.userId = searchForm.userId
    }
    if (searchForm.status) {
      params.status = searchForm.status
    }
    if (searchForm.dateRange && searchForm.dateRange.length === 2) {
      params.startTime = searchForm.dateRange[0]
      params.endTime = searchForm.dateRange[1]
    }

    const res = await getWithdrawalList(params)
    console.log('提现列表响应:', res.data)
    if (res.data && res.data.code === 200) {
      const data = res.data.data || {}
      tableData.value = data.items || data.list || data.records || []
      total.value = Number(data.total) || 0
      console.log('分页信息:', { total: total.value, currentPage: currentPage.value, pageSize: pageSize.value })
    } else {
      ElMessage.error(res.data?.message || '获取提现列表失败')
      tableData.value = []
      total.value = 0
    }
  } catch (error) {
    console.error('获取提现列表失败:', error)
    ElMessage.error('网络错误，请稍后重试')
    tableData.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

// ======================== 工具函数 ========================

/**
 * 格式化金额
 * @author BlackJack
 * @date 2026-01-12
 */
const formatAmount = (amount) => {
  if (amount === null || amount === undefined) return '0.00'
  return parseFloat(amount).toFixed(2)
}

/**
 * 格式化时间
 */
const formatDateTime = (dateTime) => {
  if (!dateTime) return '-'
  const date = new Date(dateTime)
  if (isNaN(date.getTime())) return dateTime
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  const seconds = String(date.getSeconds()).padStart(2, '0')
  return `${year}-${month}-${day} ${hours}:${minutes}:${seconds}`
}

/**
 * 获取状态名称
 * @author BlackJack
 * @date 2026-01-12
 */
const getStatusName = (status) => {
  const statusMap = {
    1: '申请中',
    2: '审核通过',
    3: '审核拒绝',
    4: '打款中',
    5: '已完成',
    6: '已取消'
  }
  return statusMap[status] || '未知'
}

/**
 * 获取状态标签类型
 * @author BlackJack
 * @date 2026-01-12
 */
const getStatusType = (status) => {
  const typeMap = {
    1: 'warning',
    2: 'success',
    3: 'danger',
    4: 'primary',
    5: 'success',
    6: 'info'
  }
  return typeMap[status] || 'info'
}

/**
 * 获取收入类型名称
 * @author BlackJack
 * @date 2026-01-12
 */
const getIncomeTypeName = (type) => {
  const typeMap = {
    1: '自营收入',
    2: '佣金收入'
  }
  return typeMap[type] || '未知'
}

/**
 * 获取收入类型标签
 * @author BlackJack
 * @date 2026-01-12
 */
const getIncomeTypeTag = (type) => {
  const tagMap = {
    1: 'primary',
    2: 'success'
  }
  return tagMap[type] || 'info'
}

// ======================== 搜索与分页 ========================

const handleSearch = () => {
  currentPage.value = 1
  fetchData()
}

const handleReset = () => {
  searchForm.userId = ''
  searchForm.status = ''
  searchForm.dateRange = null
  handleSearch()
}

const handleSizeChange = (size) => {
  pageSize.value = size
  currentPage.value = 1
  fetchData()
}

const handleCurrentChange = (page) => {
  currentPage.value = page
  fetchData()
}

// ======================== 详情对话框 ========================

const detailsDialogVisible = ref(false)
const currentRecord = ref({})

const handleViewDetails = (row) => {
  currentRecord.value = { ...row }
  detailsDialogVisible.value = true
}

// ======================== 审核操作 ========================

/**
 * 审核通过
 * @author BlackJack
 * @date 2026-01-12
 */
const handleApprove = (row) => {
  ElMessageBox.confirm(
    `确定审核通过该提现申请吗？\n提现金额：¥${formatAmount(row.amount)}\n审核通过后将调用微信商家转账API完成打款。`,
    '审核通过确认',
    {
      confirmButtonText: '确定通过',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(async () => {
    try {
      const res = await approveWithdrawal(row.id, { remark: '管理员审核通过' })
      if (res.data && res.data.code === 200) {
        ElMessage.success('审核通过，已发起打款')
        detailsDialogVisible.value = false
        fetchData()
      } else {
        ElMessage.error(res.data?.message || '操作失败')
      }
    } catch (error) {
      console.error('审核通过失败:', error)
      ElMessage.error('操作失败，请稍后重试')
    }
  }).catch(() => {})
}

// ======================== 拒绝对话框 ========================

const rejectDialogVisible = ref(false)
const rejectRecord = ref({})
const rejectForm = reactive({
  reason: ''
})
const rejectRules = {
  reason: [
    { required: true, message: '请输入拒绝原因', trigger: 'blur' },
    { min: 2, max: 200, message: '拒绝原因长度为2-200个字符', trigger: 'blur' }
  ]
}
const rejectFormRef = ref(null)
const rejectLoading = ref(false)

/**
 * 打开拒绝对话框
 * @author BlackJack
 * @date 2026-01-12
 */
const handleReject = (row) => {
  rejectRecord.value = { ...row }
  rejectForm.reason = ''
  rejectDialogVisible.value = true
}

/**
 * 提交拒绝
 * @author BlackJack
 * @date 2026-01-12
 */
const submitReject = async () => {
  if (!rejectFormRef.value) return
  
  try {
    await rejectFormRef.value.validate()
    
    rejectLoading.value = true
    const res = await rejectWithdrawal(rejectRecord.value.id, { reason: rejectForm.reason })
    if (res.data && res.data.code === 200) {
      ElMessage.success('已拒绝该提现申请，金额已退回用户余额')
      rejectDialogVisible.value = false
      detailsDialogVisible.value = false
      fetchData()
    } else {
      ElMessage.error(res.data?.message || '操作失败')
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error('拒绝提现失败:', error)
      ElMessage.error('操作失败，请稍后重试')
    }
  } finally {
    rejectLoading.value = false
  }
}

// ======================== 初始化 ========================

onMounted(() => {
  fetchSummary()
  loadConfig()
  fetchData()
})
</script>

<style lang="scss" scoped>
.withdrawal-container {
  .summary-card {
    margin-bottom: 16px;

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      font-size: 15px;
      font-weight: 600;
    }

    .summary-grid {
      display: grid;
      grid-template-columns: repeat(8, 1fr);
      gap: 12px;

      .summary-item {
        text-align: center;
        padding: 14px 8px;
        border-radius: 8px;
        background: #fafbfc;
        border: 1px solid #ebeef5;
        transition: all 0.2s;

        &:hover {
          background: #ecf5ff;
          border-color: #b3d8ff;
        }

        &.profit {
          background: linear-gradient(135deg, #ecf5ff 0%, #d9ecff 100%);
          border-color: #b3d8ff;

          .summary-value {
            color: #409eff;
          }
        }

        .summary-value {
          font-size: 20px;
          font-weight: 700;
          color: #303133;
          line-height: 1.3;

          &.warn {
            color: #e6a23c;
          }
        }
        .summary-label {
          font-size: 12px;
          color: #909399;
          margin-top: 4px;
        }
      }
    }
  }

  .config-card {
    margin-bottom: 20px;
    
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      font-size: 16px;
      font-weight: bold;
    }
    
    .threshold-tip {
      margin-left: 10px;
      color: #909399;
      font-size: 13px;
    }
    
    .config-tip {
      margin-top: 15px;
    }
  }
  
  .box-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      font-size: 16px;
      font-weight: bold;
    }
  }
  
  .search-form {
    margin-bottom: 20px;
  }
  
  .pagination-container {
    margin-top: 20px;
    display: flex;
    justify-content: flex-end;
  }
  
  .amount-text {
    color: #f56c6c;
    font-weight: bold;
  }
  
  .sub-text {
    font-size: 12px;
    color: #909399;
  }
}
</style>
