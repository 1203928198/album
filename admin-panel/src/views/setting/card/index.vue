<!--
 * 卡密管理页面
 * @author BlackJack
 * @date 2026-01-12
-->
<template>
  <div class="card-secret-container">
    <el-card class="card-secret-card">
      <template #header>
        <div class="card-header">
          <span>卡密管理</span>
          <el-button type="success" @click="handleExport" :loading="exportLoading">
            <el-icon><Download /></el-icon>
            导出Excel
          </el-button>
        </div>
      </template>

      <!-- 筛选条件 -->
      <el-form :inline="true" :model="queryForm" class="filter-form">
        <el-form-item label="套餐类型">
          <el-select v-model="queryForm.packageId" placeholder="全部" clearable style="width: 150px;">
            <el-option
                v-for="pkg in packageList"
                :key="pkg.id"
                :label="pkg.packageName"
                :value="pkg.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="代理商">
          <el-select v-model="queryForm.agentId" placeholder="全部" clearable filterable style="width: 150px;">
            <el-option
                v-for="agent in agentList"
                :key="agent.id"
                :label="agent.nickname || agent.username"
                :value="agent.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="卡密类型">
          <el-select v-model="queryForm.cardType" placeholder="全部" clearable style="width: 130px;">
            <el-option label="会员卡密" :value="1" />
            <el-option label="代理商卡密" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="queryForm.isActivated" placeholder="全部" clearable style="width: 120px;">
            <el-option label="未激活" :value="0" />
            <el-option label="已激活" :value="1" />
          </el-select>
        </el-form-item>
        <el-form-item label="创建时间">
          <el-date-picker
              v-model="queryForm.dateRange"
              type="datetimerange"
              range-separator="至"
              start-placeholder="开始时间"
              end-placeholder="结束时间"
              value-format="YYYY-MM-DD HH:mm:ss"
              style="width: 360px;"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">
            <el-icon><Search /></el-icon>
            查询
          </el-button>
          <el-button @click="handleReset">
            <el-icon><Refresh /></el-icon>
            重置
          </el-button>
        </el-form-item>
      </el-form>

      <!-- 卡密列表 -->
      <el-table :data="cardList" border style="width: 100%" v-loading="loading">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="maskedCardAccount" label="卡号" min-width="140">
          <template #default="scope">
            <span>{{ scope.row.maskedCardAccount }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="cardTypeText" label="卡密类型" width="110">
          <template #default="scope">
            <el-tag :type="scope.row.cardType === 2 ? 'warning' : ''">
              {{ scope.row.cardTypeText || '会员卡密' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="packageName" label="套餐名称" min-width="120" />
        <el-table-column prop="agentName" label="代理商" min-width="100">
          <template #default="scope">
            {{ scope.row.agentName || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="isActivated" label="状态" width="100">
          <template #default="scope">
            <el-tag :type="scope.row.isActivated === 1 ? 'success' : 'info'">
              {{ scope.row.activatedText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="userName" label="使用者" min-width="100">
          <template #default="scope">
            {{ scope.row.userName || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="170">
          <template #default="scope">
            {{ formatDateTime(scope.row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="scope">
            <el-button size="small" type="primary" @click="handleViewDetail(scope.row)">
              详情
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div class="pagination-container">
        <el-pagination
            background
            layout="total, sizes, prev, pager, next, jumper"
            :total="total"
            :page-sizes="[10, 20, 50, 100]"
            :page-size="queryForm.pageSize"
            :current-page="queryForm.page"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 卡密详情弹框 -->
    <el-dialog
        v-model="detailDialogVisible"
        title="卡密详情"
        width="500px"
    >
      <el-descriptions :column="1" border v-if="currentCard">
        <el-descriptions-item label="卡号">
          <span>{{ currentCard.cardAccount }}</span>
          <el-button size="small" type="primary" link @click="copyToClipboard(currentCard.cardAccount)">
            复制
          </el-button>
        </el-descriptions-item>
        <el-descriptions-item label="密码">
          <span>{{ currentCard.cardPassword || '-' }}</span>
          <el-button 
              v-if="currentCard.cardPassword" 
              size="small" 
              type="primary" 
              link 
              @click="copyToClipboard(currentCard.cardPassword)"
          >
            复制
          </el-button>
        </el-descriptions-item>
        <el-descriptions-item label="套餐名称">
          {{ currentCard.packageName }}
        </el-descriptions-item>
        <el-descriptions-item label="卡密类型">
          <el-tag :type="currentCard.cardType === 2 ? 'warning' : ''">
            {{ currentCard.cardTypeText || '会员卡密' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="代理商套餐" v-if="currentCard.cardType === 2">
          {{ currentCard.agentPackageName || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="代理商">
          {{ currentCard.agentName || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="批次号">
          {{ currentCard.batchNo || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="激活状态">
          <el-tag :type="currentCard.isActivated === 1 ? 'success' : 'info'">
            {{ currentCard.activatedText }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="使用者">
          {{ currentCard.userName || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="使用时间">
          {{ formatDateTime(currentCard.usedTime) || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="过期时间">
          {{ formatDateTime(currentCard.expireTime) || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="创建时间">
          {{ formatDateTime(currentCard.createTime) }}
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detailDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 卡密管理页面脚本
 * @author BlackJack
 * @date 2026-01-12
 */
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Download, Search, Refresh } from '@element-plus/icons-vue'
import { getCardSecretList, getCardSecretDetail, exportCardSecrets, getAdminPackageList, getUserList } from '@/api/index'

// 列表数据
const cardList = ref([])
const total = ref(0)
const loading = ref(false)
const exportLoading = ref(false)

// 下拉选项数据
const packageList = ref([])
const agentList = ref([])

// 查询表单
const queryForm = reactive({
  page: 1,
  pageSize: 10,
  packageId: null,
  agentId: null,
  isActivated: null,
  cardType: null,
  dateRange: null
})

// 详情弹框
const detailDialogVisible = ref(false)
const currentCard = ref(null)

/**
 * 获取卡密列表
 * @author BlackJack
 * @date 2026-01-12
 */
const fetchList = async () => {
  loading.value = true
  try {
    const params = {
      page: queryForm.page,
      pageSize: queryForm.pageSize,
      packageId: queryForm.packageId,
      agentId: queryForm.agentId,
      isActivated: queryForm.isActivated,
      cardType: queryForm.cardType
    }
    
    if (queryForm.dateRange && queryForm.dateRange.length === 2) {
      params.startTime = queryForm.dateRange[0]
      params.endTime = queryForm.dateRange[1]
    }
    
    const res = await getCardSecretList(params)
    // 【响应层级修复】getCardSecretList → GET /admin/cards（api/index.js:2112 直接 return request(...)），
    // utils/request.js:91 返回完整 axios response，业务码在 res.data.code、分页对象在 res.data.data。
    // 后端 AdminCardController.listCards → Result<PageResult<CardSecretVO>>（AdminCardController.java:65-92），
    // PageResult 的列表字段是 items、总数是 total（PageResult.java:13,19），records 仅作兜底保留。
    if (res.data && res.data.code === 200) {
      cardList.value = res.data.data?.items || res.data.data?.records || []
      total.value = res.data.data?.total || 0
    } else {
      ElMessage.error(res.data?.message || '获取卡密列表失败')
    }
  } catch (error) {
    console.error('获取卡密列表失败:', error)
    ElMessage.error('获取卡密列表失败')
  } finally {
    loading.value = false
  }
}

/**
 * 获取套餐列表（用于筛选下拉）
 * @author BlackJack
 * @date 2026-01-12
 */
const fetchPackageList = async () => {
  try {
    const res = await getAdminPackageList({ page: 1, limit: 100 })
    // 【响应层级修复】getAdminPackageList → GET /admin/package/list（api/index.js:1339 直接 return request(...)），
    // 业务码在 res.data.code。后端 AdminPackageController.getPackageList →
    // Result<PageResult<AdminPackageDTO>>（AdminPackageController.java:45-61），列表字段是 items，
    // records/list 仅作兜底保留（原先错读 res.data.records，必定拿到 undefined）。
    if (res.data && res.data.code === 200) {
      packageList.value = res.data.data?.items || res.data.data?.records || res.data.data?.list || res.data.data || []
    }
  } catch (error) {
    console.error('获取套餐列表失败:', error)
  }
}

/**
 * 获取代理商列表（用于筛选下拉）
 * @author BlackJack
 * @date 2026-01-12
 */
const fetchAgentList = async () => {
  try {
    const res = await getUserList({ page: 1, limit: 100, isAgent: 1 })
    // 【响应层级修复】getUserList → GET /admin/user/list（api/index.js:130 直接 return request(...)），
    // 业务码在 res.data.code。后端 AdminUserController.getUserList →
    // Result<PageResult<AdminUserDTO>>（AdminUserController.java:75-80），列表字段是 items，
    // records/list 仅作兜底保留（原先错读 res.data.records，必定拿到 undefined）。
    if (res.data && res.data.code === 200) {
      agentList.value = res.data.data?.items || res.data.data?.records || res.data.data?.list || res.data.data || []
    }
  } catch (error) {
    console.error('获取代理商列表失败:', error)
  }
}

/**
 * 查询
 * @author BlackJack
 * @date 2026-01-12
 */
const handleSearch = () => {
  queryForm.page = 1
  fetchList()
}

/**
 * 重置
 * @author BlackJack
 * @date 2026-01-12
 */
const handleReset = () => {
  queryForm.page = 1
  queryForm.packageId = null
  queryForm.agentId = null
  queryForm.isActivated = null
  queryForm.cardType = null
  queryForm.dateRange = null
  fetchList()
}

/**
 * 查看详情
 * @author BlackJack
 * @date 2026-01-12
 */
const handleViewDetail = async (row) => {
  try {
    const res = await getCardSecretDetail(row.id)
    // 【响应层级修复】getCardSecretDetail → GET /admin/cards/{id}（api/index.js:2126），业务码在 res.data.code；
    // 后端返回 Result<CardSecretVO>（路由表 GET /admin/cards/{id} → ResultCardSecretVO），详情在 res.data.data。
    if (res.data && res.data.code === 200) {
      currentCard.value = res.data.data
      detailDialogVisible.value = true
    } else {
      ElMessage.error(res.data?.message || '获取卡密详情失败')
    }
  } catch (error) {
    console.error('获取卡密详情失败:', error)
    ElMessage.error('获取卡密详情失败')
  }
}

/**
 * 导出Excel
 * @author BlackJack
 * @date 2026-01-12
 */
const handleExport = async () => {
  exportLoading.value = true
  try {
    const params = {
      packageId: queryForm.packageId,
      agentId: queryForm.agentId,
      isActivated: queryForm.isActivated
    }
    
    if (queryForm.dateRange && queryForm.dateRange.length === 2) {
      params.startTime = queryForm.dateRange[0]
      params.endTime = queryForm.dateRange[1]
    }
    
    const res = await exportCardSecrets(params)
    
    // 创建下载链接
    const blob = new Blob([res], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `卡密列表_${new Date().toISOString().slice(0, 10)}.xlsx`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    window.URL.revokeObjectURL(url)
    
    ElMessage.success('导出成功')
  } catch (error) {
    console.error('导出失败:', error)
    ElMessage.error('导出失败')
  } finally {
    exportLoading.value = false
  }
}

/**
 * 复制到剪贴板
 * @author BlackJack
 * @date 2026-01-12
 */
const copyToClipboard = async (text) => {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('复制成功')
  } catch (error) {
    // 降级方案
    const textarea = document.createElement('textarea')
    textarea.value = text
    document.body.appendChild(textarea)
    textarea.select()
    document.execCommand('copy')
    document.body.removeChild(textarea)
    ElMessage.success('复制成功')
  }
}

/**
 * 格式化日期时间
 * @author BlackJack
 * @date 2026-01-12
 */
const formatDateTime = (dateTime) => {
  if (!dateTime) return ''
  if (typeof dateTime === 'string') return dateTime
  const date = new Date(dateTime)
  return date.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit'
  }).replace(/\//g, '-')
}

/**
 * 分页大小变化
 * @author BlackJack
 * @date 2026-01-12
 */
const handleSizeChange = (size) => {
  queryForm.pageSize = size
  fetchList()
}

/**
 * 页码变化
 * @author BlackJack
 * @date 2026-01-12
 */
const handleCurrentChange = (page) => {
  queryForm.page = page
  fetchList()
}

onMounted(() => {
  fetchList()
  fetchPackageList()
  fetchAgentList()
})
</script>

<style scoped>
.card-secret-container {
  padding: 20px;
}

.card-secret-card {
  margin-bottom: 20px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.card-header span {
  font-size: 16px;
  font-weight: bold;
}

.filter-form {
  margin-bottom: 20px;
}

.pagination-container {
  margin-top: 20px;
  display: flex;
  justify-content: flex-end;
}
</style>
