<template>
  <div class="history-page">
    <el-card shadow="never">
      <template #header>
        <div class="header-row">
          <div>
            <span class="title">登录历史记录</span>
            <span class="subtitle">记录每次管理端账号密码登录成功的信息</span>
          </div>
          <el-button type="primary" :loading="loading" @click="loadHistory">刷新</el-button>
        </div>
      </template>

      <el-form :inline="true" :model="query" class="query-form">
        <el-form-item label="管理员">
          <el-input v-model="query.keyword" clearable placeholder="账号或姓名" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="登录IP">
          <el-input v-model="query.ipAddress" clearable placeholder="输入完整或部分IP" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="登录时间">
          <el-date-picker
            v-model="timeRange"
            type="datetimerange"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            range-separator="至"
            clearable
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="records" v-loading="loading" border stripe>
        <el-table-column prop="userName" label="登录账号" min-width="150" />
        <el-table-column prop="realName" label="姓名" min-width="120">
          <template #default="{ row }">{{ row.realName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="ipAddress" label="登录IP" min-width="150" />
        <el-table-column prop="loginTime" label="登录时间" min-width="180" />
        <el-table-column prop="userAgent" label="浏览器/设备信息" min-width="320" show-overflow-tooltip />
        <template #empty><el-empty description="暂无登录记录" /></template>
      </el-table>

      <div class="pagination">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="loadHistory"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAdminLoginHistory } from '@/api'

const loading = ref(false)
const records = ref([])
const total = ref(0)
const timeRange = ref([])
const query = reactive({ keyword: '', ipAddress: '', page: 1, pageSize: 20 })

const loadHistory = async () => {
  loading.value = true
  try {
    const params = {
      ...query,
      startTime: timeRange.value?.[0] || undefined,
      endTime: timeRange.value?.[1] || undefined
    }
    const response = await getAdminLoginHistory(params)
    const data = response?.data?.data || {}
    records.value = data.records || []
    total.value = Number(data.total || 0)
  } catch (error) {
    ElMessage.error(error.message || '加载登录历史失败')
  } finally {
    loading.value = false
  }
}

const search = () => {
  query.page = 1
  loadHistory()
}

const reset = () => {
  query.keyword = ''
  query.ipAddress = ''
  query.page = 1
  timeRange.value = []
  loadHistory()
}

const handleSizeChange = () => {
  query.page = 1
  loadHistory()
}

onMounted(loadHistory)
</script>

<style scoped>
.history-page { padding: 20px; }
.header-row { display: flex; align-items: center; justify-content: space-between; }
.title { font-size: 18px; font-weight: 600; }
.subtitle { margin-left: 14px; color: #909399; font-size: 13px; }
.query-form { margin-bottom: 4px; }
.pagination { display: flex; justify-content: flex-end; margin-top: 18px; }
</style>
