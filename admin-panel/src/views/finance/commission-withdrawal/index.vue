<!--
 * 佣金提现管理页面
 * @author BlackJack
 * @date 2026-02-18
 * 参照 finance/withdrawal/index.vue 复刻，使用独立的佣金提现API
 * 查询 commission_withdraw 表，与自营提现（withdraw_record 表）完全隔离
-->
<template>
  <div class="withdrawal-container">
    <!-- 佣金提现设置区域 -->
    <el-card class="config-card">
      <template #header>
        <div class="card-header">
          <span>佣金提现设置</span>
          <el-button type="primary" size="small" @click="saveConfig" :loading="configSaving">
            保存设置
          </el-button>
        </div>
      </template>
      <el-form :model="configForm" inline label-width="120px" v-loading="configLoading">
        <el-form-item label="API自动打款">
          <el-switch
            v-model="configForm.autoPayEnabled"
            active-text="开启"
            inactive-text="关闭"
          />
        </el-form-item>
        <el-form-item label="审核阈值">
          <el-input-number
            v-model="configForm.reviewThreshold"
            :min="0"
            :precision="2"
            :step="10"
            :disabled="!configForm.autoPayEnabled"
          />
          <span class="threshold-tip">元（大于等于此金额需人工审核）</span>
        </el-form-item>
      </el-form>
      <div class="config-tip">
        <el-alert
          :title="configTipText"
          :type="configForm.autoPayEnabled ? 'warning' : 'info'"
          :closable="false"
          show-icon
        />
      </div>
    </el-card>

    <!-- 佣金提现列表 -->
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>佣金提现记录</span>
        </div>
      </template>

      <!-- 搜索表单 -->
      <el-form :model="searchForm" inline class="search-form">
        <el-form-item label="用户">
          <el-input v-model="searchForm.userKeyword" placeholder="用户ID / 昵称" clearable style="width: 160px" />
        </el-form-item>
        <el-form-item label="提现状态">
          <el-select v-model="searchForm.status" placeholder="全部状态" clearable style="width: 150px">
            <el-option label="全部" value="" />
            <el-option label="待审核" :value="0" />
            <el-option label="处理中" :value="1" />
            <el-option label="已完成" :value="2" />
            <el-option label="已拒绝" :value="3" />
            <el-option label="已取消" :value="4" />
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
            <div style="display: flex; align-items: center; gap: 8px">
              <el-avatar :size="32" :src="scope.row.avatarUrl">
                <el-icon><UserFilled /></el-icon>
              </el-avatar>
              <div>
                <div>
                  {{ scope.row.nickname || '-' }}
                  <el-tag v-if="scope.row.userDeleted" size="small" type="danger" style="margin-left: 4px">已删除</el-tag>
                </div>
                <div style="font-size: 12px; color: #999">ID: {{ scope.row.userId }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="withdrawAmount" label="提现金额" width="110">
          <template #default="scope">
            <span class="amount-text">¥{{ formatAmount(scope.row.withdrawAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="feeAmount" label="手续费" width="100">
          <template #default="scope">
            <span>¥{{ formatAmount(scope.row.feeAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="actualAmount" label="实际到账" width="110">
          <template #default="scope">
            <span class="amount-text">¥{{ formatAmount(scope.row.actualAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="提现方式" width="100">
          <template #default>
            <el-tag type="success" size="small">微信零钱</el-tag>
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
        <el-table-column prop="completeTime" label="到账时间" width="170">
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
            <template v-if="scope.row.status === 0">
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
      title="佣金提现详情"
      width="550px"
    >
      <el-descriptions :column="2" border>
        <el-descriptions-item label="提现ID">{{ currentRecord.id }}</el-descriptions-item>
        <el-descriptions-item label="提现单号">{{ currentRecord.withdrawNo }}</el-descriptions-item>
        <el-descriptions-item label="用户">
          <div style="display: flex; align-items: center; gap: 8px">
            <el-avatar :size="28" :src="currentRecord.avatarUrl">
              <el-icon><UserFilled /></el-icon>
            </el-avatar>
            <span>
              {{ currentRecord.nickname || '-' }}（ID: {{ currentRecord.userId }}）
              <el-tag v-if="currentRecord.userDeleted" size="small" type="danger" style="margin-left: 4px">已删除</el-tag>
            </span>
          </div>
        </el-descriptions-item>
        <el-descriptions-item label="提现方式">
          <el-tag type="success" size="small">微信零钱</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="提现金额">
          <span class="amount-text">¥{{ formatAmount(currentRecord.withdrawAmount) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="手续费">
          <span>¥{{ formatAmount(currentRecord.feeAmount) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="实际到账">
          <span class="amount-text">¥{{ formatAmount(currentRecord.actualAmount) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="提现状态">
          <el-tag :type="getStatusType(currentRecord.status)" size="small">
            {{ getStatusName(currentRecord.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="申请时间" :span="2">{{ formatDateTime(currentRecord.createTime) }}</el-descriptions-item>
        <!-- <el-descriptions-item label="处理时间" :span="2">{{ formatDateTime(currentRecord.auditTime) }}</el-descriptions-item> -->
        <el-descriptions-item label="到账时间" :span="2">{{ formatDateTime(currentRecord.completeTime) }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ currentRecord.remark || '-' }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailsDialogVisible = false">关闭</el-button>
        <template v-if="currentRecord.status === 0">
          <el-button type="success" @click="handleApprove(currentRecord)">审核通过</el-button>
          <el-button type="danger" @click="handleReject(currentRecord)">审核拒绝</el-button>
        </template>
      </template>
    </el-dialog>

    <!-- 拒绝原因对话框 -->
    <el-dialog
      v-model="rejectDialogVisible"
      title="拒绝佣金提现"
      width="450px"
    >
      <el-form :model="rejectForm" :rules="rejectRules" ref="rejectFormRef" label-width="80px">
        <el-form-item label="提现ID">
          <span>{{ rejectRecord.id }}</span>
        </el-form-item>
        <el-form-item label="提现金额">
          <span class="amount-text">¥{{ formatAmount(rejectRecord.withdrawAmount) }}</span>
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
import { UserFilled } from '@element-plus/icons-vue'
import {
  getCommissionWithdrawConfig,
  updateCommissionWithdrawConfig,
  getCommissionWithdrawList,
  auditCommissionWithdraw
} from '@/api'

// ======================== 佣金提现配置 ========================

const configForm = reactive({
  autoPayEnabled: true,
  reviewThreshold: 500
})
const configLoading = ref(false)
const configSaving = ref(false)

const configTipText = computed(() => {
  if (!configForm.autoPayEnabled) {
    return 'API自动打款已关闭，所有佣金提现申请需人工审核后操作'
  }
  return `API自动打款已开启，提现金额 ≥ ${configForm.reviewThreshold} 元的申请需要人工审核，低于此金额自动打款至微信零钱`
})

const loadConfig = async () => {
  configLoading.value = true
  try {
    const res = await getCommissionWithdrawConfig()
    if (res.data && res.data.code === 200) {
      const data = res.data.data || {}
      configForm.autoPayEnabled = data.autoPayEnabled !== false
      configForm.reviewThreshold = data.reviewThreshold || 500
    }
  } catch (error) {
    console.error('加载佣金提现配置失败:', error)
    ElMessage.error('加载佣金提现配置失败')
  } finally {
    configLoading.value = false
  }
}

const saveConfig = async () => {
  configSaving.value = true
  try {
    const res = await updateCommissionWithdrawConfig({
      autoPayEnabled: configForm.autoPayEnabled,
      reviewThreshold: configForm.reviewThreshold
    })
    if (res.data && res.data.code === 200) {
      ElMessage.success('保存成功')
    } else {
      ElMessage.error(res.data?.message || '保存失败')
    }
  } catch (error) {
    console.error('保存佣金提现配置失败:', error)
    ElMessage.error('保存失败')
  } finally {
    configSaving.value = false
  }
}

// ======================== 佣金提现列表 ========================

const searchForm = reactive({
  userKeyword: '',
  status: '',
  dateRange: null
})

const tableData = ref([])
const loading = ref(false)

const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)

const fetchData = async () => {
  loading.value = true
  try {
    const params = {
      page: currentPage.value,
      pageSize: pageSize.value
    }

    if (searchForm.userKeyword) {
      const keyword = searchForm.userKeyword.trim()
      if (/^\d+$/.test(keyword)) {
        params.userId = keyword
      } else {
        params.userNickname = keyword
      }
    }
    if (searchForm.status !== '' && searchForm.status !== null) {
      params.status = searchForm.status
    }
    if (searchForm.dateRange && searchForm.dateRange.length === 2) {
      params.startTime = searchForm.dateRange[0]
      params.endTime = searchForm.dateRange[1]
    }

    const res = await getCommissionWithdrawList(params)
    if (res.data && res.data.code === 200) {
      const data = res.data.data || {}
      tableData.value = data.items || data.list || data.records || []
      total.value = Number(data.total) || 0
    } else {
      ElMessage.error(res.data?.message || '获取佣金提现列表失败')
      tableData.value = []
      total.value = 0
    }
  } catch (error) {
    console.error('获取佣金提现列表失败:', error)
    ElMessage.error('网络错误，请稍后重试')
    tableData.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

// ======================== 工具函数 ========================

const formatAmount = (amount) => {
  if (amount === null || amount === undefined) return '0.00'
  return parseFloat(amount).toFixed(2)
}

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

const getStatusName = (status) => {
  const statusMap = {
    0: '待审核',
    1: '处理中',
    2: '已完成',
    3: '已拒绝',
    4: '已取消'
  }
  return statusMap[status] || '未知'
}

const getStatusType = (status) => {
  const typeMap = {
    0: 'warning',
    1: 'primary',
    2: 'success',
    3: 'danger',
    4: 'danger'
  }
  return typeMap[status] || 'info'
}

// ======================== 搜索与分页 ========================

const handleSearch = () => {
  currentPage.value = 1
  fetchData()
}

const handleReset = () => {
  searchForm.userKeyword = ''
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

const handleApprove = (row) => {
  ElMessageBox.confirm(
    `确定审核通过该佣金提现申请吗？\n提现金额：¥${formatAmount(row.withdrawAmount)}\n审核通过后将调用微信商家转账API完成打款。`,
    '审核通过确认',
    {
      confirmButtonText: '确定通过',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(async () => {
    try {
      const res = await auditCommissionWithdraw(row.id, {
        auditResult: 1,
        remark: '管理员审核通过'
      })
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

const handleReject = (row) => {
  rejectRecord.value = { ...row }
  rejectForm.reason = ''
  rejectDialogVisible.value = true
}

const submitReject = async () => {
  if (!rejectFormRef.value) return

  try {
    await rejectFormRef.value.validate()

    rejectLoading.value = true
    const res = await auditCommissionWithdraw(rejectRecord.value.id, {
      auditResult: 2,
      rejectReason: rejectForm.reason
    })
    if (res.data && res.data.code === 200) {
      ElMessage.success('已拒绝该提现申请，金额已退回用户佣金余额')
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
  loadConfig()
  fetchData()
})
</script>

<style lang="scss" scoped>
.withdrawal-container {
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
