<template>
  <div class="message-container">
    <el-card class="search-card">
      <div class="search-form">
        <el-form :model="searchForm" inline>
          <el-form-item label="消息类型">
            <el-select v-model="searchForm.itemType" placeholder="请选择消息类型" clearable style="width: 150px;">
              <el-option label="全部" :value="null" />
              <el-option label="系统通知" :value="1" />
              <el-option label="订单消息" :value="2" />
              <el-option label="聊天消息" :value="3" />
              <el-option label="官方公告" :value="4" />
            </el-select>
          </el-form-item>
          <el-form-item label="已读状态">
            <el-select v-model="searchForm.isRead" placeholder="请选择状态" clearable style="width: 150px;">
              <el-option label="全部" :value="null" />
              <el-option label="未读" :value="0" />
              <el-option label="已读" :value="1" />
            </el-select>
          </el-form-item>
          <el-form-item label="用户ID">
            <el-input 
              v-model="searchForm.userId" 
              placeholder="输入用户ID" 
              clearable 
              type="number"
              style="width: 150px;"
            />
          </el-form-item>
          <el-form-item label="时间范围">
            <el-date-picker
              v-model="searchForm.dateRange"
              type="daterange"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              format="YYYY-MM-DD"
              value-format="YYYY-MM-DD"
              style="width: 280px;"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleSearch" :loading="loading">搜索</el-button>
            <el-button @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>
    </el-card>

    <el-card class="message-list-card">
      <template #header>
        <div class="card-header">
          <span>系统消息列表 (共 {{ total }} 条)</span>
          <div class="header-actions">
            <el-button 
              type="primary" 
              size="small" 
              @click="handleCreateMessage"
            >
              创建系统通知
            </el-button>
            <el-button 
              type="success" 
              size="small" 
              @click="handleBatchMarkRead"
              :disabled="selectedMessages.length === 0"
            >
              批量标记已读
            </el-button>
            <el-button 
              type="danger" 
              size="small" 
              @click="handleBatchDelete"
              :disabled="selectedMessages.length === 0"
            >
              批量删除
            </el-button>
          </div>
        </div>
      </template>

      <el-table
        :data="messageList"
        style="width: 100%"
        @selection-change="handleSelectionChange"
        v-loading="loading"
        border
      >
        <el-table-column type="selection" width="55" />
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column label="用户ID" width="100">
          <template #default="{ row }">
            <el-tag size="small">{{ row.userId }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="120">
          <template #default="{ row }">
            <el-tag
              :type="getTypeTagType(row.itemType)"
              size="small"
            >
              {{ getTypeText(row.itemType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="标题" min-width="200" show-overflow-tooltip />
        <el-table-column prop="content" label="内容" min-width="300" show-overflow-tooltip />
        <el-table-column label="优先级" width="100">
          <template #default="{ row }">
            <el-rate 
              v-model="row.priority" 
              disabled 
              :max="3" 
              size="small"
            />
          </template>
        </el-table-column>
        <el-table-column label="已读状态" width="100">
          <template #default="{ row }">
            <el-tag
              :type="row.isRead === 1 ? 'success' : 'warning'"
              size="small"
            >
              {{ row.isRead === 1 ? '已读' : '未读' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="180">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <div class="operation-buttons">
              <el-button
                type="primary"
                size="small"
                @click="handleViewDetail(row)"
              >
                查看
              </el-button>
              <el-button
                v-if="row.isRead === 0"
                type="success"
                size="small"
                @click="handleMarkRead(row)"
              >
                标为已读
              </el-button>
              <el-button
                type="danger"
                size="small"
                @click="handleDelete(row)"
              >
                删除
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="messageList.length === 0 && !loading" class="empty-messages">
        <el-empty description="暂无系统消息" />
      </div>

      <div class="pagination-container" v-if="total > 0">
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

    <!-- 消息详情对话框 -->
    <el-dialog
      v-model="detailDialogVisible"
      title="消息详情"
      width="600px"
    >
      <div v-if="currentMessage" class="message-detail">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="消息ID">
            {{ currentMessage.id }}
          </el-descriptions-item>
          <el-descriptions-item label="用户ID">
            <el-tag size="small">{{ currentMessage.userId }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="消息类型">
            <el-tag :type="getTypeTagType(currentMessage.itemType)" size="small">
              {{ getTypeText(currentMessage.itemType) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="优先级">
            <el-rate v-model="currentMessage.priority" disabled :max="3" />
          </el-descriptions-item>
          <el-descriptions-item label="标题">
            {{ currentMessage.title }}
          </el-descriptions-item>
          <el-descriptions-item label="内容">
            <div class="message-content">
              {{ currentMessage.content }}
            </div>
          </el-descriptions-item>
          <el-descriptions-item label="已读状态">
            <el-tag :type="currentMessage.isRead === 1 ? 'success' : 'warning'" size="small">
              {{ currentMessage.isRead === 1 ? '已读' : '未读' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="创建时间">
            {{ formatDateTime(currentMessage.createTime) }}
          </el-descriptions-item>
          <el-descriptions-item label="已读时间" v-if="currentMessage.readTime">
            {{ formatDateTime(currentMessage.readTime) }}
          </el-descriptions-item>
        </el-descriptions>
      </div>
      
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="detailDialogVisible = false">关闭</el-button>
          <el-button 
            v-if="currentMessage && currentMessage.isRead === 0" 
            type="success" 
            @click="handleMarkReadInDialog"
          >
            标为已读
          </el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 创建消息对话框 -->
    <el-dialog
      v-model="createDialogVisible"
      title="创建系统通知"
      width="600px"
    >
      <el-form :model="messageForm" :rules="messageRules" ref="messageFormRef" label-width="100px">
        <el-form-item label="目标用户ID" prop="targetUserId">
          <el-input 
            v-model="messageForm.targetUserId" 
            placeholder="请输入用户ID" 
            type="number"
          />
        </el-form-item>
        <el-form-item label="消息标题" prop="title">
          <el-input 
            v-model="messageForm.title" 
            placeholder="请输入消息标题"
            maxlength="100"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="消息内容" prop="content">
          <el-input 
            v-model="messageForm.content" 
            type="textarea"
            :rows="5"
            placeholder="请输入消息内容"
            maxlength="500"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="优先级" prop="priority">
          <el-radio-group v-model="messageForm.priority">
            <el-radio :label="1">低</el-radio>
            <el-radio :label="2">中</el-radio>
            <el-radio :label="3">高</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="createDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleSubmitMessage" :loading="submitting">
            {{ submitting ? '发送中...' : '发送' }}
          </el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, reactive, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { 
  getInboxMessageList,
  markInboxMessageRead,
  deleteInboxMessage,
  createSystemNotification
} from '@/api'

// 搜索表单
const searchForm = ref({
  itemType: null,
  isRead: null,
  userId: null,
  dateRange: null
})

// 消息列表
const messageList = ref([])
const selectedMessages = ref([])
const loading = ref(false)
const submitting = ref(false)

// 分页
const currentPage = ref(1)
const pageSize = ref(20)
const total = ref(0)

// 对话框
const detailDialogVisible = ref(false)
const createDialogVisible = ref(false)
const currentMessage = ref(null)

// 创建消息表单
const messageFormRef = ref(null)
const messageForm = reactive({
  targetUserId: null,
  title: '',
  content: '',
  priority: 2
})

const messageRules = {
  targetUserId: [
    { required: true, message: '请输入目标用户ID', trigger: 'blur' },
    { type: 'number', message: '用户ID必须为数字', trigger: 'blur', transform: (value) => Number(value) }
  ],
  title: [
    { required: true, message: '请输入消息标题', trigger: 'blur' },
    { min: 2, max: 100, message: '标题长度在 2 到 100 个字符', trigger: 'blur' }
  ],
  content: [
    { required: true, message: '请输入消息内容', trigger: 'blur' },
    { min: 5, max: 500, message: '内容长度在 5 到 500 个字符', trigger: 'blur' }
  ],
  priority: [
    { required: true, message: '请选择优先级', trigger: 'change' }
  ]
}

// 加载消息列表
const loadMessages = async () => {
  try {
    loading.value = true
    
    const params = {
      page: currentPage.value - 1, // 后端从0开始
      size: pageSize.value
    }
    
    // 添加过滤条件
    if (searchForm.value.itemType !== null) {
      params.itemType = searchForm.value.itemType
    }
    if (searchForm.value.isRead !== null) {
      params.isRead = searchForm.value.isRead
    }
    if (searchForm.value.userId) {
      params.userId = searchForm.value.userId
    }
    
    const res = await getInboxMessageList(params)

    // 【响应层级修复】getInboxMessageList → GET /inbox/list（api/index.js:1818 直接 return request(...)，
    // 未经 .then 脱壳），而 utils/request.js:91 的响应拦截器 return res 返回的是完整 axios response，
    // 所以业务码在 res.data.code、数据在 res.data.data。
    // 后端返回结构：InboxController.getInboxItems → Result<PageResult<InboxItemDTO>>（InboxController.java:33-42），
    // PageResult 的列表字段是 items、总数是 total（PageResult.java:13,19），没有 content/totalElements，
    // 故 items 优先，content/totalElements 仅作兜底保留。
    if (res.data && res.data.code === 200 && res.data.data) {
      messageList.value = res.data.data.items || res.data.data.content || []
      total.value = res.data.data.total || res.data.data.totalElements || messageList.value.length
      
      // 本地日期过滤（如果后端不支持）
      if (searchForm.value.dateRange && searchForm.value.dateRange.length === 2) {
        const [startDate, endDate] = searchForm.value.dateRange
        const start = new Date(startDate).getTime()
        const end = new Date(endDate + ' 23:59:59').getTime()
        messageList.value = messageList.value.filter(msg => {
          const msgTime = new Date(msg.createTime).getTime()
          return msgTime >= start && msgTime <= end
        })
        total.value = messageList.value.length
      }
      
      console.log('加载消息列表成功，共', total.value, '条')
    } else {
      console.warn('加载消息列表失败:', res.data?.message)
      ElMessage.warning(res.data?.message || '加载消息列表失败')
      messageList.value = []
      total.value = 0
    }
  } catch (error) {
    console.error('加载消息列表错误:', error)
    ElMessage.error('加载消息列表失败: ' + (error.message || '网络错误'))
    messageList.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

// 搜索
const handleSearch = () => {
  currentPage.value = 1
  loadMessages()
}

// 重置
const handleReset = () => {
  searchForm.value = {
    itemType: null,
    isRead: null,
    userId: null,
    dateRange: null
  }
  currentPage.value = 1
  loadMessages()
}

// 查看详情
const handleViewDetail = (row) => {
  currentMessage.value = { ...row }
  detailDialogVisible.value = true
}

// 标记已读
const handleMarkRead = async (row) => {
  try {
    const res = await markInboxMessageRead([row.id])

    // 【响应层级修复】POST /inbox/mark-read → ResultVoid（路由表），api/index.js:1851 直接 return request(...)，
    // 故业务码在 res.data.code。（第 2 处 / 共 7 处，同 loadMessages 的层级说明）
    if (res.data && res.data.code === 200) {
      row.isRead = 1
      row.readTime = new Date()
      ElMessage.success('标记已读成功')
    } else {
      ElMessage.error(res.data?.message || '标记已读失败')
    }
  } catch (error) {
    console.error('标记已读错误:', error)
    ElMessage.error('标记已读失败')
  }
}

// 在详情对话框中标记已读
const handleMarkReadInDialog = async () => {
  if (!currentMessage.value) return
  
  try {
    const res = await markInboxMessageRead([currentMessage.value.id])

    // 【响应层级修复】POST /inbox/mark-read → ResultVoid，业务码在 res.data.code（第 3 处 / 共 7 处）
    if (res.data && res.data.code === 200) {
      currentMessage.value.isRead = 1
      currentMessage.value.readTime = new Date()
      
      // 更新列表中的数据
      const index = messageList.value.findIndex(msg => msg.id === currentMessage.value.id)
      if (index !== -1) {
        messageList.value[index].isRead = 1
        messageList.value[index].readTime = new Date()
      }
      
      ElMessage.success('标记已读成功')
    } else {
      ElMessage.error(res.data?.message || '标记已读失败')
    }
  } catch (error) {
    console.error('标记已读错误:', error)
    ElMessage.error('标记已读失败')
  }
}

// 删除
const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm('确定要删除这条消息吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    
    const res = await deleteInboxMessage([row.id])

    // 【响应层级修复】POST /inbox/delete → ResultVoid，业务码在 res.data.code（第 4 处 / 共 7 处）
    if (res.data && res.data.code === 200) {
      ElMessage.success('删除成功')
      loadMessages()
    } else {
      ElMessage.error(res.data?.message || '删除失败')
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error('删除错误:', error)
      ElMessage.error('删除失败')
    }
  }
}

// 选择变化
const handleSelectionChange = (selection) => {
  selectedMessages.value = selection
}

// 批量标记已读
const handleBatchMarkRead = async () => {
  if (selectedMessages.value.length === 0) {
    ElMessage.warning('请选择要操作的消息')
    return
  }
  
  try {
    const ids = selectedMessages.value.map(msg => msg.id)
    const res = await markInboxMessageRead(ids)

    // 【响应层级修复】POST /inbox/mark-read → ResultVoid，业务码在 res.data.code（第 5 处 / 共 7 处）
    if (res.data && res.data.code === 200) {
      // 更新本地状态
      selectedMessages.value.forEach(msg => {
        msg.isRead = 1
        msg.readTime = new Date()
      })
      ElMessage.success('批量标记已读成功')
    } else {
      ElMessage.error(res.data?.message || '批量标记已读失败')
    }
  } catch (error) {
    console.error('批量标记已读错误:', error)
    ElMessage.error('批量标记已读失败')
  }
}

// 批量删除
const handleBatchDelete = async () => {
  if (selectedMessages.value.length === 0) {
    ElMessage.warning('请选择要删除的消息')
    return
  }
  
  try {
    await ElMessageBox.confirm(`确定要删除选中的 ${selectedMessages.value.length} 条消息吗？`, '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    
    const ids = selectedMessages.value.map(msg => msg.id)
    const res = await deleteInboxMessage(ids)

    // 【响应层级修复】POST /inbox/delete → ResultVoid，业务码在 res.data.code（第 6 处 / 共 7 处）
    if (res.data && res.data.code === 200) {
      ElMessage.success('批量删除成功')
      loadMessages()
    } else {
      ElMessage.error(res.data?.message || '批量删除失败')
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error('批量删除错误:', error)
      ElMessage.error('批量删除失败')
    }
  }
}

// 创建消息
const handleCreateMessage = () => {
  messageForm.targetUserId = null
  messageForm.title = ''
  messageForm.content = ''
  messageForm.priority = 2
  createDialogVisible.value = true
  
  nextTick(() => {
    if (messageFormRef.value) {
      messageFormRef.value.clearValidate()
    }
  })
}

// 提交消息
const handleSubmitMessage = async () => {
  if (!messageFormRef.value) return
  
  try {
    await messageFormRef.value.validate()
    
    submitting.value = true
    
    const data = {
      targetUserId: Number(messageForm.targetUserId),
      title: messageForm.title,
      content: messageForm.content,
      priority: messageForm.priority
    }
    
    const res = await createSystemNotification(data)

    // 【响应层级修复】POST /inbox/system-notification → ResultLong，业务码在 res.data.code（第 7 处 / 共 7 处）
    if (res.data && res.data.code === 200) {
      ElMessage.success('发送成功')
      createDialogVisible.value = false
      loadMessages()
    } else {
      ElMessage.error(res.data?.message || '发送失败')
    }
  } catch (error) {
    if (error !== false) { // 表单验证失败会返回false
      console.error('发送消息错误:', error)
      ElMessage.error('发送失败: ' + (error.message || '网络错误'))
    }
  } finally {
    submitting.value = false
  }
}

// 分页
const handleSizeChange = (val) => {
  pageSize.value = val
  currentPage.value = 1
  loadMessages()
}

const handleCurrentChange = (val) => {
  currentPage.value = val
  loadMessages()
}

// 格式化日期时间
const formatDateTime = (dateTime) => {
  if (!dateTime) return '-'
  const date = new Date(dateTime)
  return date.toLocaleString('zh-CN', { 
    year: 'numeric',
    month: '2-digit', 
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false
  })
}

// 获取类型文本
const getTypeText = (type) => {
  const types = {
    1: '系统通知',
    2: '订单消息',
    3: '聊天消息',
    4: '官方公告'
  }
  return types[type] || '未知'
}

// 获取类型标签类型
const getTypeTagType = (type) => {
  const tagTypes = {
    1: 'warning',
    2: 'success',
    3: 'primary',
    4: 'danger'
  }
  return tagTypes[type] || 'info'
}

// 初始化
onMounted(() => {
  loadMessages()
})
</script>

<style lang="scss" scoped>
.message-container {
  padding: 20px;
  
  .search-card {
    margin-bottom: 20px;
    
    .search-form {
      display: flex;
      flex-wrap: wrap;
    }
  }
  
  .message-list-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      
      .header-actions {
        display: flex;
        gap: 10px;
      }
    }
    
    .operation-buttons {
      display: flex;
      gap: 5px;
      flex-wrap: wrap;
    }
    
    .empty-messages {
      height: 400px;
      display: flex;
      justify-content: center;
      align-items: center;
    }
    
    .pagination-container {
      margin-top: 20px;
      display: flex;
      justify-content: flex-end;
    }
  }
  
  .message-detail {
    .message-content {
      white-space: pre-wrap;
      word-break: break-word;
      line-height: 1.6;
      padding: 10px;
      background-color: #f5f7fa;
      border-radius: 4px;
    }
  }
}
</style>
