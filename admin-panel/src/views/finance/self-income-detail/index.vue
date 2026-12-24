<template>
  <div class="self-income-detail">
    <el-card>
      <template #header><span>自营收入明细</span></template>

      <el-form inline @submit.prevent="search">
        <el-form-item label="用户名">
          <el-input v-model="filters.username" placeholder="请输入用户名" clearable @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="交易类型">
          <el-select v-model="filters.transactionType" placeholder="全部" style="width: 120px">
            <el-option label="全部" value="" />
            <el-option label="收入" :value="1" />
            <el-option label="支出" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="交易时间">
          <el-date-picker
            v-model="filters.dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">搜索</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="rows" v-loading="loading" style="width: 100%">
        <el-table-column prop="transactionNo" label="交易流水号" min-width="190">
          <template #default="scope">{{ scope.row.transactionNo || '-' }}</template>
        </el-table-column>
        <el-table-column prop="orderNo" label="订单号" min-width="210">
          <template #default="scope">{{ scope.row.orderNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="用户" min-width="210">
          <template #default="scope">
            <div class="user-cell">
              <el-avatar :size="32" :src="scope.row.avatarUrl || undefined">
                {{ (scope.row.nickname || scope.row.username || '用').slice(0, 1) }}
              </el-avatar>
              <div>
                <div>{{ scope.row.nickname || scope.row.username || '-' }}</div>
                <div class="secondary">{{ scope.row.username || '-' }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="交易类型" width="110">
          <template #default="scope">
            <el-tag :type="scope.row.transactionType === 1 ? 'success' : 'info'">
              {{ scope.row.transactionType === 1 ? '收入' : scope.row.transactionType === 2 ? '支出' : '其他' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="交易内容" min-width="320" show-overflow-tooltip>
          <template #default="scope">
            <div class="transaction-content">
              <el-avatar v-if="scope.row.orderRelated" :size="32" :src="buyerAvatarSrc(scope.row.buyerAvatar)">
                <img :src="defaultAvatar" alt="默认买家头像" />
              </el-avatar>
              <span>{{ scope.row.title }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="交易金额" width="140">
          <template #default="scope">
            <span :class="scope.row.transactionType === 1 ? 'income' : 'expense'">
              {{ scope.row.transactionType === 1 ? '+' : '-' }}¥{{ money(scope.row.amount) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="交易状态" width="120">
          <template #default="scope">{{ scope.row.statusText || '-' }}</template>
        </el-table-column>
        <el-table-column label="交易时间" width="180">
          <template #default="scope">{{ dateTime(scope.row.createTime) }}</template>
        </el-table-column>
      </el-table>

      <div class="pagination">
        <el-pagination
          :current-page="page"
          :page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          :total="total"
          @size-change="changeSize"
          @current-change="changePage"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminSelfIncomeRecords } from '@/api'
import { getBaseURL } from '@/config/env'
import defaultAvatar from '@/assets/默认头像.svg'

const filters = reactive({ username: '', transactionType: '', dateRange: [] })
const rows = ref([])
const loading = ref(false)
const page = ref(1)
const pageSize = ref(10)
const total = ref(0)

const buyerAvatarSrc = value => {
  const url = String(value || '').trim()
  if (!url) return defaultAvatar
  if (/^(https?:)?\/\//i.test(url)) return url
  return getBaseURL().replace(/\/+$/, '') + (url.startsWith('/') ? url : '/' + url)
}

const money = value => Number(value || 0).toFixed(2)
const dateTime = value => value ? String(value).replace('T', ' ').slice(0, 19) : '-'

async function load() {
  loading.value = true
  try {
    const params = { page: page.value, pageSize: pageSize.value }
    if (filters.username.trim()) params.username = filters.username.trim()
    if (filters.transactionType !== '') params.transactionType = filters.transactionType
    if (filters.dateRange?.length === 2) {
      params.startDate = filters.dateRange[0]
      params.endDate = filters.dateRange[1]
    }
    const response = await getAdminSelfIncomeRecords(params)
    const body = response?.data
    if (body?.code !== 200) throw new Error(body?.message || '加载自营收入明细失败')
    rows.value = body.data?.items || []
    total.value = Number(body.data?.total) || 0
  } catch (error) {
    rows.value = []
    total.value = 0
    ElMessage.error(error.message || '加载自营收入明细失败')
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function reset() {
  filters.username = ''
  filters.transactionType = ''
  filters.dateRange = []
  search()
}

function changeSize(size) {
  pageSize.value = size
  page.value = 1
  load()
}

function changePage(nextPage) {
  page.value = nextPage
  load()
}

onMounted(load)
</script>

<style scoped>
.transaction-content { display: flex; align-items: center; gap: 10px; }
.transaction-content .el-avatar { flex-shrink: 0; }
.user-cell { display: flex; align-items: center; gap: 10px; }
.secondary { color: #909399; font-size: 12px; }
.income { color: #67c23a; }
.expense { color: #f56c6c; }
.pagination { display: flex; justify-content: flex-end; margin-top: 20px; }
</style>
