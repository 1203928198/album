<template>
  <div class="log-list-container">
    <el-card class="log-list-card">
      <template #header>
        <div class="card-header">
          <span>日志操作记录</span>
          <div class="button-group">
            <el-button type="primary" size="small" @click="handleRefresh">刷新</el-button>
            <el-button type="success" size="small" @click="handleExportLogs">导出日志</el-button>
          </div>
        </div>
      </template>

      <!-- 搜索筛选区域 -->
      <el-form :model="searchForm" inline class="search-form">
        <el-form-item label="日志类型">
          <el-select v-model="searchForm.logType" placeholder="请选择日志类型" clearable style="width: 180px;">
            <el-option label="用户端操作日志" value="userOperation" />
            <el-option label="管理端操作日志" value="adminOperation" />
            <el-option label="用户端异常日志" value="userException" />
            <el-option label="管理端异常日志" value="adminException" />
          </el-select>
        </el-form-item>

        <el-form-item label="操作类型">
          <el-select v-model="searchForm.operationType" placeholder="请选择操作类型" clearable style="width: 150px;">
            <el-option v-for="option in currentOperationTypeOptions" :key="option.value"
              :label="option.label" :value="option.value" />
          </el-select>
        </el-form-item>

        <el-form-item label="状态">
          <el-select v-model="searchForm.status" placeholder="请选择状态" clearable style="width: 120px;">
            <el-option label="成功" value="success" />
            <el-option label="失败" value="failed" />
          </el-select>
        </el-form-item>

        <el-form-item label="用户类型">
          <el-select v-model="searchForm.userType" placeholder="请选择用户类型" clearable style="width: 130px;">
            <el-option label="普通用户" :value="0" />
            <el-option label="管理员" :value="1" />
          </el-select>
        </el-form-item>

        <el-form-item label="关键词">
          <el-input v-model="searchForm.keyword" placeholder="用户名/操作描述" clearable style="width: 200px;" />
        </el-form-item>

        <el-form-item label="IP地址">
          <el-input v-model="searchForm.ipAddress" placeholder="请输入IP地址" clearable style="width: 150px;" />
        </el-form-item>

        <el-form-item label="时间范围">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            style="width: 260px;"
          />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 日志列表表格 -->
      <el-table :data="logList" border style="width: 100%" v-loading="loading">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="createTime" label="时间" width="180" sortable />
        <el-table-column prop="logTypeText" label="日志类型" width="140">
          <template #default="scope">
            <el-tag :type="getLogTypeTag(scope.row.logType)">{{ scope.row.logTypeText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="operationTypeText" label="操作类型" width="130">
          <template #default="scope">
            <el-tag :type="getOperationTypeTag(scope.row.operationType)" size="small">
              {{ scope.row.operationTypeText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="userName" label="用户" width="130" />
        <el-table-column prop="userTypeText" label="用户类型" width="100" />
        <el-table-column prop="action" label="操作描述" min-width="200" show-overflow-tooltip />
        <el-table-column prop="ipAddress" label="IP地址" width="140" />
        <el-table-column prop="device" label="设备" width="80" />
        <el-table-column prop="statusText" label="状态" width="80">
          <template #default="scope">
            <el-tag :type="scope.row.status === 'success' ? 'success' : 'danger'" size="small">
              {{ scope.row.statusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="scope">
            <el-button type="primary" size="small" @click="handleViewDetail(scope.row)">详情</el-button>
            <el-button type="danger" size="small" @click="handleDelete(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div class="pagination-container">
        <el-pagination
          background
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          :page-size="pageSize"
          :current-page="currentPage"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 日志详情对话框 -->
    <el-dialog v-model="detailVisible" title="日志详情" width="60%" top="5vh">
      <div class="log-detail" v-if="currentLog">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="日志ID">{{ currentLog.id }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ currentLog.createTime }}</el-descriptions-item>
          <el-descriptions-item label="日志类型">{{ currentLog.logTypeText }}</el-descriptions-item>
          <el-descriptions-item label="操作类型">{{ currentLog.operationTypeText }}</el-descriptions-item>
          <el-descriptions-item label="用户ID">{{ currentLog.userId }}</el-descriptions-item>
          <el-descriptions-item label="用户名">{{ currentLog.userName }}</el-descriptions-item>
          <el-descriptions-item label="用户类型">{{ currentLog.userTypeText }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="currentLog.status === 'success' ? 'success' : 'danger'">
              {{ currentLog.statusText }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="IP地址">{{ currentLog.ipAddress }}</el-descriptions-item>
          <el-descriptions-item label="设备">{{ currentLog.device }}</el-descriptions-item>
          <el-descriptions-item label="模块">{{ currentLog.module || '-' }}</el-descriptions-item>
          <el-descriptions-item label="耗时">{{ currentLog.duration ? currentLog.duration + 'ms' : '-' }}</el-descriptions-item>
          <el-descriptions-item label="操作描述" :span="2">{{ currentLog.action }}</el-descriptions-item>
          <el-descriptions-item label="请求方法" :span="2" v-if="currentLog.requestMethod">
            {{ currentLog.requestMethod }} {{ currentLog.requestUrl }}
          </el-descriptions-item>
          <el-descriptions-item label="用户代理" :span="2" v-if="currentLog.userAgent">
            <div class="text-wrap">{{ currentLog.userAgent }}</div>
          </el-descriptions-item>
          <el-descriptions-item label="设备信息" :span="2" v-if="currentLog.deviceInfo">
            <pre class="json-pre">{{ formatJson(currentLog.deviceInfo) }}</pre>
          </el-descriptions-item>
          <el-descriptions-item label="请求参数" :span="2" v-if="currentLog.requestParams">
            <pre class="json-pre">{{ formatJson(currentLog.requestParams) }}</pre>
          </el-descriptions-item>
          <el-descriptions-item label="响应数据" :span="2" v-if="currentLog.responseData">
            <pre class="json-pre">{{ formatJson(currentLog.responseData) }}</pre>
          </el-descriptions-item>
          <el-descriptions-item label="错误信息" :span="2" v-if="currentLog.errorMessage">
            <div class="error-message">{{ currentLog.errorMessage }}</div>
          </el-descriptions-item>
          <el-descriptions-item label="堆栈跟踪" :span="2" v-if="currentLog.stackTrace">
            <pre class="stack-trace">{{ currentLog.stackTrace }}</pre>
          </el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="detailVisible = false">关闭</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getOperationLogList, getOperationLogDetail, deleteOperationLog } from '@/api'

// 搜索表单
const searchForm = reactive({
  logType: '',
  operationType: '',
  status: '',
  userType: null,
  keyword: '',
  ipAddress: '',
  startTime: '',
  endTime: ''
})

// 日期范围
const dateRange = ref([])

// 列表数据
const logList = ref([])
const loading = ref(false)
const total = ref(0)
const pageSize = ref(10)
const currentPage = ref(1)

// 详情对话框
const detailVisible = ref(false)
const currentLog = ref(null)

// 操作类型选项映射
const operationTypeOptions = {
  userOperation: [
    { label: '登录/登出', value: 'login' },
    { label: '个人信息变更', value: 'profile' },
    { label: '密码修改', value: 'password' },
    { label: '订单操作', value: 'order' },
    { label: '支付相关', value: 'payment' },
    { label: '账户变更', value: 'account' }
  ],
  adminOperation: [
    { label: '登录/登出', value: 'login' },
    { label: '用户管理', value: 'user' },
    { label: '订单管理', value: 'order' },
    { label: '支付管理', value: 'payment' },
    { label: '提现管理', value: 'withdrawal' },
    { label: '系统配置', value: 'config' },
    { label: '商品管理', value: 'product' }
  ],
  userException: [
    { label: '支付异常', value: 'payment' },
    { label: '订单异常', value: 'order' },
    { label: '接口异常', value: 'api' },
    { label: '认证异常', value: 'auth' },
    { label: '其他异常', value: 'other' }
  ],
  adminException: [
    { label: '登录异常', value: 'login' },
    { label: '权限异常', value: 'permission' },
    { label: '操作异常', value: 'operation' },
    { label: '系统异常', value: 'system' }
  ]
}

// 当前操作类型选项
const currentOperationTypeOptions = computed(() => {
  if (!searchForm.logType) {
    return []
  }
  return operationTypeOptions[searchForm.logType] || []
})

// 获取日志列表
const fetchLogList = () => {
  loading.value = true

  // 处理日期范围
  if (dateRange.value && dateRange.value.length === 2) {
    searchForm.startTime = dateRange.value[0]
    searchForm.endTime = dateRange.value[1]
  } else {
    searchForm.startTime = ''
    searchForm.endTime = ''
  }

  const params = {
    page: currentPage.value,
    limit: pageSize.value,
    ...searchForm
  }

  getOperationLogList(params).then(res => {
    if (res.data && res.data.code === 200) {
      logList.value = res.data.data.items || []
      total.value = res.data.data.total || 0
    }
  }).catch(error => {
    ElMessage.error('获取日志列表失败: ' + error.message)
  }).finally(() => {
    loading.value = false
  })
}

// 搜索
const handleSearch = () => {
  currentPage.value = 1
  fetchLogList()
}

// 重置
const handleReset = () => {
  Object.keys(searchForm).forEach(key => {
    if (key === 'userType') {
      searchForm[key] = null
    } else {
      searchForm[key] = ''
    }
  })
  dateRange.value = []
  currentPage.value = 1
  fetchLogList()
}

// 刷新
const handleRefresh = () => {
  fetchLogList()
}

// 查看详情
const handleViewDetail = (row) => {
  getOperationLogDetail(row.id).then(res => {
    if (res.data && res.data.code === 200) {
      currentLog.value = res.data.data
      detailVisible.value = true
    }
  }).catch(error => {
    ElMessage.error('获取日志详情失败: ' + error.message)
  })
}

// 删除日志
const handleDelete = (row) => {
  ElMessageBox.confirm(
    `确定要删除该条日志记录吗？`,
    '警告',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(() => {
    deleteOperationLog(row.id).then(() => {
      ElMessage.success('日志删除成功')
      fetchLogList()
    }).catch(error => {
      ElMessage.error('删除失败: ' + error.message)
    })
  }).catch(() => {})
}

// 导出日志
const handleExportLogs = () => {
  ElMessage.info('导出功能开发中')
}

// 分页
const handleSizeChange = (size) => {
  pageSize.value = size
  fetchLogList()
}

const handleCurrentChange = (page) => {
  currentPage.value = page
  fetchLogList()
}

// 获取日志类型标签样式
const getLogTypeTag = (logType) => {
  const typeMap = {
    userOperation: 'primary',
    adminOperation: 'success',
    userException: 'warning',
    adminException: 'danger'
  }
  return typeMap[logType] || 'info'
}

// 获取操作类型标签样式
const getOperationTypeTag = (operationType) => {
  const typeMap = {
    login: 'info',
    profile: 'success',
    password: 'warning',
    order: 'primary',
    payment: 'success',
    account: 'warning',
    user: 'primary',
    withdrawal: 'danger',
    config: 'info',
    product: 'success',
    api: 'danger',
    auth: 'warning',
    permission: 'danger',
    operation: 'warning',
    system: 'danger'
  }
  return typeMap[operationType] || 'info'
}

// 格式化JSON
const formatJson = (jsonStr) => {
  try {
    const obj = typeof jsonStr === 'string' ? JSON.parse(jsonStr) : jsonStr
    return JSON.stringify(obj, null, 2)
  } catch (e) {
    return jsonStr
  }
}

// 组件挂载时加载数据
onMounted(() => {
  fetchLogList()
})
</script>

<style lang="scss" scoped>
.log-list-container {
  padding: 20px;

  .log-list-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;

      .button-group {
        display: flex;
        gap: 10px;
      }
    }

    .search-form {
      margin-bottom: 20px;
    }

    .pagination-container {
      margin-top: 20px;
      display: flex;
      justify-content: center;
    }
  }

  .log-detail {
    max-height: 600px;
    overflow-y: auto;

    .text-wrap {
      word-break: break-all;
      white-space: normal;
    }

    .json-pre {
      background-color: #f5f7fa;
      padding: 10px;
      border-radius: 4px;
      overflow-x: auto;
      max-height: 300px;
      margin: 0;
      font-size: 12px;
      line-height: 1.5;
    }

    .error-message {
      color: #f56c6c;
      font-weight: bold;
    }

    .stack-trace {
      background-color: #f5f7fa;
      padding: 10px;
      border-radius: 4px;
      overflow-x: auto;
      max-height: 200px;
      margin: 0;
      font-size: 11px;
      line-height: 1.4;
      color: #e6a23c;
    }
  }
}
</style>
