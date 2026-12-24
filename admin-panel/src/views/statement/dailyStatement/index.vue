<template>
  <div class="daily-statement-container">
    <!-- 对账单生成时间点设置 -->
    <el-card shadow="never" class="setting-card">
      <template #header>
        <div class="card-header">
          <span>对账单生成设置</span>
          <span class="card-header-tip">定时任务每小时检查一次，到点后生成「前一日」对账单；修改后立即生效</span>
        </div>
      </template>

      <el-form :inline="true" class="setting-form" @submit.prevent>
        <el-form-item label="对账单生成时间点">
          <el-select
            v-model="statementHour"
            :loading="hourLoading"
            style="width: 140px"
          >
            <el-option
              v-for="h in hourOptions"
              :key="h"
              :label="`${h} 点`"
              :value="h"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="hourSaving" @click="saveStatementHour">
            保存
          </el-button>
          <el-button :loading="hourLoading" @click="fetchHour">刷新</el-button>
        </el-form-item>
        <el-form-item>
          <span class="current-tip">当前生效：每天 {{ savedHour }} 点</span>
        </el-form-item>
      </el-form>

      <el-alert type="info" :closable="false" show-icon>
        <template #default>
          时间点保存在系统配置 <b>daily_statement_hour</b>（默认 2 点）中，定时任务每小时整点读取该值，
          到达配置小时后的第一个整点生成前一日对账单（已有对账单不会重复生成，需要补或重算请用下方「手工生成 / 重算」）。
          后端仅提供查询接口 <b>GET /admin/daily-statement/hour</b>，未提供写入接口，
          因此本页通过系统配置接口按 configKey 更新该值。
        </template>
      </el-alert>
    </el-card>

    <!-- 对账单列表 -->
    <el-card shadow="never" class="list-card">
      <template #header>
        <div class="card-header">
          <span>自营每日对账单</span>
          <div class="card-header-actions">
            <el-date-picker
              v-model="generateDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择对账日期"
              :disabled-date="disableFutureDate"
              style="width: 160px"
            />
            <el-button type="warning" :loading="generating" @click="handleGenerate">
              手工生成 / 重算
            </el-button>
          </div>
        </div>
      </template>

      <el-form :inline="true" class="search-form" @submit.prevent>
        <el-form-item label="对账日期">
          <el-date-picker
            v-model="searchForm.dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            style="width: 260px"
          />
        </el-form-item>
        <el-form-item label="用户ID">
          <el-input
            v-model="searchForm.userId"
            placeholder="可选"
            clearable
            style="width: 140px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table
        v-loading="loading"
        :data="statementList"
        border
        style="width: 100%"
        empty-text="暂无对账单数据"
      >
        <el-table-column prop="statDate" label="对账日期" width="115" fixed="left">
          <template #default="scope">{{ scope.row.statDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="用户ID" width="95" fixed="left">
          <template #default="scope">{{ scope.row.userId ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="用户" min-width="130" show-overflow-tooltip>
          <template #default="scope">{{ userName(scope.row) }}</template>
        </el-table-column>
        <el-table-column label="成交额" min-width="120" align="right">
          <template #default="scope">{{ formatMoney(scope.row.orderAmount) }}</template>
        </el-table-column>
        <el-table-column label="成交单数" min-width="100" align="right">
          <template #default="scope">{{ formatInt(scope.row.orderCount) }}</template>
        </el-table-column>
        <el-table-column label="退款" min-width="110" align="right">
          <template #default="scope">{{ formatMoney(scope.row.refundAmount) }}</template>
        </el-table-column>
        <el-table-column label="拿货价成本" min-width="120" align="right">
          <template #default="scope">{{ formatMoney(scope.row.costAmount) }}</template>
        </el-table-column>
        <el-table-column label="利润" min-width="120" align="right">
          <template #default="scope">
            <span :class="{ 'money-negative': isNegative(scope.row.profitAmount) }">
              {{ formatMoney(scope.row.profitAmount) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="充值" min-width="110" align="right">
          <template #default="scope">{{ formatMoney(scope.row.rechargeAmount) }}</template>
        </el-table-column>
        <el-table-column label="提现" min-width="110" align="right">
          <template #default="scope">{{ formatMoney(scope.row.withdrawAmount) }}</template>
        </el-table-column>
        <el-table-column label="佣金" min-width="110" align="right">
          <template #default="scope">{{ formatMoney(scope.row.commissionAmount) }}</template>
        </el-table-column>
        <el-table-column label="资金加" min-width="110" align="right">
          <template #default="scope">{{ formatMoney(scope.row.fundInAmount) }}</template>
        </el-table-column>
        <el-table-column label="资金减" min-width="110" align="right">
          <template #default="scope">{{ formatMoney(scope.row.fundOutAmount) }}</template>
        </el-table-column>
        <el-table-column label="资金加减" min-width="120" align="right">
          <template #default="scope">
            <span :class="{ 'money-negative': isNegative(scope.row.fundAdjustAmount) }">
              {{ formatMoney(scope.row.fundAdjustAmount) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="待结算" min-width="120" align="right">
          <template #default="scope">{{ formatMoney(scope.row.pendingSettlementAmount) }}</template>
        </el-table-column>
        <el-table-column label="已结算待打款" min-width="130" align="right">
          <template #default="scope">{{ formatMoney(scope.row.settledAmount) }}</template>
        </el-table-column>
        <el-table-column label="结算状态" width="105" fixed="right">
          <template #default="scope">
            <el-tag
              v-if="settlementInfo(scope.row.settlementStatus).tag"
              :type="settlementInfo(scope.row.settlementStatus).tag"
            >
              {{ settlementInfo(scope.row.settlementStatus).text }}
            </el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          :pager-count="5"
          background
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  generateDailyStatement,
  getDailyStatementHour,
  getDailyStatementList,
  updateDailyStatementHour
} from '@/api'

// ==================== 生成时间点设置 ====================
const HOUR_OPTIONS_MIN = 0
const HOUR_OPTIONS_MAX = 23
const DEFAULT_HOUR = 2

const hourOptions = Array.from(
  { length: HOUR_OPTIONS_MAX - HOUR_OPTIONS_MIN + 1 },
  (_, i) => HOUR_OPTIONS_MIN + i
)

const statementHour = ref(DEFAULT_HOUR)
const savedHour = ref(DEFAULT_HOUR)
const hourLoading = ref(false)
const hourSaving = ref(false)

const fetchHour = async () => {
  hourLoading.value = true
  try {
    const res = await getDailyStatementHour()
    const body = res && res.data
    if (body && body.code === 200 && body.data) {
      const hour = Number(body.data.hour)
      if (!Number.isNaN(hour) && hour >= 0 && hour <= 23) {
        statementHour.value = hour
        savedHour.value = hour
        return
      }
    }
    throw new Error((body && body.message) || '数据格式异常')
  } catch (err) {
    // 读取失败时回退默认 2 点，避免页面不可用
    statementHour.value = DEFAULT_HOUR
    savedHour.value = DEFAULT_HOUR
    ElMessage.error('获取对账单生成时间点失败：' + (err && err.message ? err.message : '网络异常'))
  } finally {
    hourLoading.value = false
  }
}

const saveStatementHour = async () => {
  if (statementHour.value === null || statementHour.value === undefined) {
    ElMessage.warning('请选择对账单生成时间点')
    return
  }
  hourSaving.value = true
  try {
    const res = await updateDailyStatementHour(statementHour.value)
    const body = res && res.data
    if (!body || body.code !== 200) {
      throw new Error((body && body.message) || '保存失败')
    }
    savedHour.value = Number(statementHour.value)
    ElMessage.success('已生效：对账单生成时间点已更新为每天 ' + savedHour.value + ' 点')
  } catch (err) {
    ElMessage.error('保存失败：' + (err && err.message ? err.message : '网络异常'))
  } finally {
    hourSaving.value = false
  }
}

// ==================== 列表查询 ====================
const searchForm = reactive({
  dateRange: [],
  userId: ''
})

const statementList = ref([])
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)
const loading = ref(false)

const buildParams = () => {
  const params = {
    page: currentPage.value,
    size: pageSize.value
  }
  const range = searchForm.dateRange
  if (range && range.length === 2) {
    params.startDate = range[0]
    params.endDate = range[1]
  }
  const userId = String(searchForm.userId || '').trim()
  if (userId && !Number.isNaN(Number(userId))) {
    params.userId = Number(userId)
  }
  return params
}

const fetchList = async () => {
  loading.value = true
  try {
    const res = await getDailyStatementList(buildParams())
    const body = res && res.data
    if (!body || body.code !== 200 || !body.data) {
      throw new Error((body && body.message) || '数据格式异常')
    }
    const data = body.data
    statementList.value = Array.isArray(data.list) ? data.list : []
    total.value = Number(data.total) || 0
  } catch (err) {
    statementList.value = []
    total.value = 0
    ElMessage.error('获取对账单列表失败：' + (err && err.message ? err.message : '网络异常'))
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  currentPage.value = 1
  fetchList()
}

const handleReset = () => {
  searchForm.dateRange = []
  searchForm.userId = ''
  currentPage.value = 1
  fetchList()
}

const handleSizeChange = (size) => {
  pageSize.value = size
  currentPage.value = 1
  fetchList()
}

const handleCurrentChange = (page) => {
  currentPage.value = page
  fetchList()
}

// ==================== 手工生成 / 重算 ====================
const yesterday = () => {
  const d = new Date()
  d.setDate(d.getDate() - 1)
  const month = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${month}-${day}`
}

const generateDate = ref(yesterday())
const generating = ref(false)

const disableFutureDate = (date) => date.getTime() > Date.now()

const handleGenerate = async () => {
  const date = generateDate.value
  if (!date) {
    ElMessage.warning('请选择要生成的对账日期')
    return
  }
  try {
    await ElMessageBox.confirm(
      `将按 ${date} 的订单/资金数据重新生成对账单（同一天同一账户会被覆盖为最新结果），是否继续？`,
      '手工生成 / 重算',
      {
        confirmButtonText: '确定生成',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  } catch (e) {
    return
  }

  generating.value = true
  try {
    const res = await generateDailyStatement(date)
    const body = res && res.data
    if (!body || body.code !== 200) {
      throw new Error((body && body.message) || '生成失败')
    }
    const count = (body.data && body.data.count) || 0
    ElMessage.success(`已生成 ${date} 的对账单，共 ${count} 条`)
    currentPage.value = 1
    await fetchList()
  } catch (err) {
    ElMessage.error('生成对账单失败：' + (err && err.message ? err.message : '网络异常'))
  } finally {
    generating.value = false
  }
}

// ==================== 展示格式化 ====================
const formatMoney = (value) => {
  if (value === undefined || value === null || value === '') return '-'
  const num = Number(value)
  if (Number.isNaN(num)) return '-'
  return '¥' + num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

const formatInt = (value) => {
  if (value === undefined || value === null || value === '') return '-'
  const num = Number(value)
  if (Number.isNaN(num)) return '-'
  return num.toLocaleString('zh-CN')
}

const isNegative = (value) => {
  if (value === undefined || value === null || value === '') return false
  const num = Number(value)
  return !Number.isNaN(num) && num < 0
}

const userName = (row) => {
  const nickname = row && row.nickname ? String(row.nickname) : ''
  const phone = row && row.phone ? String(row.phone) : ''
  if (nickname && phone) return `${nickname}(${phone})`
  return nickname || phone || '-'
}

// 结算状态：0-待结算 1-已结算
const settlementInfo = (value) => {
  if (value === undefined || value === null || value === '') return { text: '-', tag: '' }
  const code = Number(value)
  if (code === 1) return { text: '已结算', tag: 'success' }
  if (code === 0) return { text: '待结算', tag: 'warning' }
  return { text: `状态${value}`, tag: 'info' }
}

onMounted(() => {
  fetchHour()
  fetchList()
})
</script>

<style lang="scss" scoped>
.daily-statement-container {
  .setting-card {
    margin-bottom: 16px;

    .setting-form {
      margin-bottom: 12px;
    }

    .current-tip {
      color: #909399;
      font-size: 13px;
    }
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;

    .card-header-tip {
      color: #909399;
      font-size: 13px;
      font-weight: 400;
    }

    .card-header-actions {
      display: flex;
      align-items: center;
      gap: 10px;
    }
  }

  .search-form {
    margin-bottom: 16px;
  }

  .money-negative {
    color: var(--el-color-danger);
  }

  .pagination-container {
    margin-top: 20px;
    display: flex;
    justify-content: flex-end;
  }
}
</style>
