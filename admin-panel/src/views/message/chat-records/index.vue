<template>
  <div class="chat-records-page">
    <div class="page-header">
      <div class="header-left">
        <h2>聊天记录查询</h2>
        <span class="header-sub">管理端查看用户间聊天记录</span>
      </div>
      <div class="header-right">
        <el-button :icon="Refresh" @click="refreshAll" :loading="refreshing">刷新全部</el-button>
      </div>
    </div>

    <el-row :gutter="16" class="main-row">
      <el-col :span="7" class="left-col">
        <el-card class="sessions-card" shadow="never">
          <template #header>
            <div class="card-header">
              <span>会话列表 ({{ sessionTotal }})</span>
            </div>
          </template>

          <div class="session-search">
            <el-input
              v-model="sessionKeyword"
              placeholder="输入用户ID/昵称搜索"
              :prefix-icon="Search"
              clearable
              @keyup.enter="loadSessions"
              @clear="loadSessions"
            />
            <el-select
              v-model="sessionTypeFilter"
              placeholder="全部类型"
              clearable
              style="margin-top: 8px; width: 100%"
              @change="loadSessions"
            >
              <el-option label="全部" value="" />
              <el-option label="用户间" value="user2user" />
              <el-option label="客服/系统" value="admin2user" />
            </el-select>
          </div>

          <div class="session-list" v-loading="sessionsLoading">
            <div
              v-for="s in sessions"
              :key="s.sessionId"
              class="session-item"
              :class="{ active: currentSession?.sessionId === s.sessionId }"
              @click="selectSession(s)"
            >
              <el-avatar :size="40" :src="resolveAvatar(s)" class="session-avatar">
                {{ resolveNickname(s)?.charAt(0) || '?' }}
              </el-avatar>
              <div class="session-info">
                <div class="session-title">
                  <span class="nickname">{{ resolveNickname(s) }}</span>
                  <span class="user-ids">
                    ({{ s.userA }} ↔ {{ s.userB }})
                  </span>
                  <el-tag v-if="isAdminSession(s)" type="primary" size="small" effect="plain">客服</el-tag>
                </div>
                <div class="session-preview">
                  <span class="preview-text">{{ truncate(chatMessagePreview(s.lastMessageType, s.lastMessageContent), 40) }}</span>
                  <span class="session-time">{{ formatRelTime(s.lastMsgTime) }}</span>
                </div>
              </div>
              <el-badge v-if="(s.unreadA || 0) + (s.unreadB || 0) > 0" :value="(s.unreadA || 0) + (s.unreadB || 0)" class="session-badge" />
            </div>

            <el-empty v-if="!sessionsLoading && sessions.length === 0" description="没有匹配的会话" :image-size="60" />

            <div v-if="sessions.length > 0" class="session-pagination">
              <el-pagination
                small
                layout="prev, pager, next"
                :current-page="sessionPage"
                :page-size="sessionPageSize"
                :total="sessionTotal"
                @current-change="loadSessions"
              />
            </div>
          </div>
        </el-card>
      </el-col>

      <el-col :span="17" class="right-col">
        <el-card class="messages-card" shadow="never">
          <template #header>
            <div class="card-header">
              <span v-if="currentSession">
                消息记录 — {{ resolveNickname(currentSession) }}
                <span class="session-sub">
                  ({{ currentSession.userA }} ↔ {{ currentSession.userB }})
                </span>
              </span>
              <span v-else class="muted">请在左侧选择一个会话</span>
              <div class="header-actions" v-if="currentSession">
                <el-tag :type="isAdminSession(currentSession) ? 'primary' : 'success'" effect="light">
                  {{ isAdminSession(currentSession) ? '客服会话' : '用户会话' }}
                </el-tag>
              </div>
            </div>
          </template>

          <div class="filter-bar">
            <el-input
              v-model="filterForm.keyword"
              placeholder="搜索消息内容关键词"
              :prefix-icon="Search"
              clearable
              style="width: 220px"
              @keyup.enter="handleFilter"
            />
            <el-select v-model="filterForm.messageType" placeholder="消息类型" clearable style="width: 130px">
              <el-option label="全部" :value="null" />
              <el-option label="文本" :value="1" />
              <el-option label="图片" :value="2" />
              <el-option label="视频" :value="3" />
              <el-option label="语音" :value="4" />
              <el-option label="商品" :value="5" />
            </el-select>
            <el-select v-model="filterForm.isRead" placeholder="已读状态" clearable style="width: 130px">
              <el-option label="全部" :value="null" />
              <el-option label="已读" :value="1" />
              <el-option label="未读" :value="0" />
            </el-select>
            <el-date-picker
              v-model="filterForm.dateRange"
              type="datetimerange"
              start-placeholder="开始时间"
              end-placeholder="结束时间"
              range-separator="到"
              value-format="YYYY-MM-DD HH:mm:ss"
              style="width: 360px"
            />
            <el-button type="primary" :icon="Search" @click="handleFilter">搜索</el-button>
            <el-button :icon="RefreshRight" @click="handleResetFilter">重置</el-button>
          </div>

          <el-table
            v-loading="messagesLoading"
            :data="filteredMessages"
            stripe
            height="calc(100vh - 380px)"
            empty-text="暂无消息记录"
          >
            <el-table-column label="时间" width="170" fixed>
              <template #default="{ row }">
                <div class="time-cell">
                  {{ formatDateTime(row.createTime) }}
                </div>
              </template>
            </el-table-column>

            <el-table-column label="消息内容" min-width="280">
              <template #default="{ row }">
                <div class="content-cell">
                  <span v-if="row.messageType === 1" class="text-msg">{{ row.content }}</span>
                  <div v-else-if="row.messageType === 2" class="media-msg">
                    <el-image :src="resolveAssetUrl(row.mediaUrl)" :preview-src-list="[resolveAssetUrl(row.mediaUrl)]" fit="cover"
                      style="width: 60px; height: 60px; border-radius: 4px" />
                    <el-link :href="resolveAssetUrl(row.mediaUrl)" target="_blank" type="primary" class="media-link">查看图片</el-link>
                  </div>
                  <div v-else-if="row.messageType === 3 || row.messageType === 4" class="media-msg">
                    <el-link :href="row.messageType === 3 ? resolveChatVideoUrl(row.mediaUrl) : resolveAssetUrl(row.mediaUrl)" target="_blank" type="primary">
                      {{ row.messageType === 3 ? '▶ 视频' : '🎤 语音' }}
                      <span v-if="row.duration">({{ row.duration }}s)</span>
                    </el-link>
                  </div>
                  <ProductMessage v-else-if="row.messageType === 5" :content="row.content" />
                  <span v-else class="muted">[未知类型]</span>
                </div>
              </template>
            </el-table-column>

            <el-table-column label="发送方" width="140">
              <template #default="{ row }">
                <div class="user-cell">
                  <el-tag :type="row.isAdmin ? 'primary' : 'info'" size="small" effect="plain">
                    {{ row.fromUserId }}
                  </el-tag>
                </div>
              </template>
            </el-table-column>

            <el-table-column label="接收方" width="140">
              <template #default="{ row }">
                <div class="user-cell">
                  <el-tag :type="row.toIsAdmin ? 'primary' : 'info'" size="small" effect="plain">
                    {{ row.toUserId }}
                  </el-tag>
                </div>
              </template>
            </el-table-column>

            <el-table-column label="类型" width="80" align="center">
              <template #default="{ row }">
                <el-tag :type="msgTypeTag(row.messageType)" size="small">{{ msgTypeLabel(row.messageType) }}</el-tag>
              </template>
            </el-table-column>


            <el-table-column label="已读" width="80" align="center">
              <template #default="{ row }">
                <el-tag :type="row.isRead === 1 ? 'success' : 'warning'" size="small">{{ row.isRead === 1 ? '已读' : '未读' }}</el-tag>
              </template>
            </el-table-column>

            <el-table-column label="操作" width="80" fixed="right">
              <template #default="{ row }">
                <el-button type="danger" link size="small" @click="handleDeleteMsg(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="table-pagination" v-if="messagesTotal > 0">
            <el-pagination
              layout="total, sizes, prev, pager, next, jumper"
              :current-page="messagePage"
              :page-size="messagePageSize"
              :page-sizes="[20, 50, 100, 200]"
              :total="messagesTotal"
              @size-change="handleMsgSizeChange"
              @current-change="handleMsgPageChange"
            />
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, Refresh, RefreshRight } from '@element-plus/icons-vue'
import { resolveAssetUrl } from '@/utils'
import { resolveChatVideoUrl } from '@/utils/chatVideoUrl'
import ProductMessage from '@/components/message/ProductMessage.vue'
import { chatMessagePreview } from '@/utils/chatProductMessage'
import {
  getAllChatSessions,
  deleteAdminChatMessage,
  searchAdminChatMessages
} from '@/api'

const refreshing = ref(false)

const sessions = ref([])
const sessionsLoading = ref(false)
const sessionPage = ref(1)
const sessionPageSize = ref(20)
const sessionTotal = ref(0)
const sessionKeyword = ref('')
const sessionTypeFilter = ref('')

const currentSession = ref(null)
const messages = ref([])
const messagesLoading = ref(false)
const messagePage = ref(1)
const messagePageSize = ref(20)
const messagesTotal = ref(0)

const filterForm = reactive({
  keyword: '',
  messageType: null,
  isRead: null,
  dateRange: null
})

// Search and filters apply to the whole history on the server, before pagination.
const filteredMessages = computed(() => messages.value || [])

function resolveNickname(s) {
  if (!s) return ''
  if (isAdminSession(s)) {
    return `管理员 ↔ 用户${s.userB || s.userA}`
  }
  return s.userANickname || s.userBNickname || `用户${s.userA}/${s.userB}`
}

function resolveAvatar(s) {
  if (!s) return ''
  return s.userBAvatar || s.userAAvatar || ''
}

function isAdminSession(s) {
  if (!s) return false
  return String(s.userA) === '0' || String(s.userB) === '0' ||
    String(s.userA) === 'admin' || String(s.userB) === 'admin' ||
    s.isAdminSession === true
}

function truncate(s, n) {
  if (!s) return ''
  return s.length > n ? s.slice(0, n) + '…' : s
}

function formatRelTime(t) {
  if (!t) return ''
  const d = new Date(t)
  if (isNaN(d.getTime())) return ''
  const diff = Date.now() - d.getTime()
  const m = Math.floor(diff / 60000)
  if (m < 1) return '刚刚'
  if (m < 60) return `${m}分钟前`
  const h = Math.floor(m / 60)
  if (h < 24) return `${h}小时前`
  const days = Math.floor(h / 24)
  if (days < 7) return `${days}天前`
  return d.toLocaleDateString('zh-CN')
}

function formatDateTime(t) {
  if (!t) return '-'
  const d = new Date(t)
  if (isNaN(d.getTime())) return '-'
  return d.toLocaleString('zh-CN', {
    year: 'numeric', month: '2-digit', day: '2-digit',
    hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false
  })
}

function msgTypeLabel(t) {
  return { 1: '文本', 2: '图片', 3: '视频', 4: '语音', 5: '商品' }[t] || '未知'
}
function msgTypeTag(t) {
  return { 1: '', 2: 'success', 3: 'warning', 4: 'info' }[t] || 'info'
}

async function loadSessions(page = 1) {
  sessionPage.value = typeof page === 'number' ? page : 1
  sessionsLoading.value = true
  try {
    const params = {
      page: sessionPage.value,
      size: sessionPageSize.value,
      paginated: true,
      sessionType: sessionTypeFilter.value || undefined,
      keyword: sessionKeyword.value || undefined
    }
    const { data: res } = await getAllChatSessions(params)
    if (res.code === 200) {
      const data = res.data || {}
      const list = Array.isArray(data) ? data : (Array.isArray(data.items) ? data.items : (Array.isArray(data.data) ? data.data : (Array.isArray(data.records) ? data.records : [])))
      sessions.value = list
      sessionTotal.value = data.total ?? list.length
    } else {
      ElMessage.warning(res.message || '加载会话失败')
    }
  } catch (e) {
    console.error(e)
    ElMessage.error('加载会话失败: ' + (e.message || e))
  } finally {
    sessionsLoading.value = false
  }
}

async function selectSession(s) {
  currentSession.value = s
  messagePage.value = 1
  await loadMessages()
}

async function loadMessages() {
  messagesLoading.value = true
  try {
    const { data: res } = await searchAdminChatMessages({
      sessionId: currentSession.value?.sessionId,
      keyword: filterForm.keyword || undefined,
      messageType: typeof filterForm.messageType === 'number' ? filterForm.messageType : undefined,
      isRead: typeof filterForm.isRead === 'number' ? filterForm.isRead : undefined,
      startTime: filterForm.dateRange?.[0],
      endTime: filterForm.dateRange?.[1],
      page: messagePage.value,
      size: messagePageSize.value
    })
    if (res.code === 200) {
      const data = res.data || {}
      let list = Array.isArray(data.items) ? data.items
        : Array.isArray(data.records) ? data.records
        : Array.isArray(data.content) ? data.content
        : Array.isArray(data) ? data : []
      list = list.map(m => ({
        ...m,
        isAdmin: String(m.fromUserId) === '0' || String(m.fromUserId) === 'admin',
        toIsAdmin: String(m.toUserId) === '0' || String(m.toUserId) === 'admin'
      }))
      messages.value = list
      messagesTotal.value = data.total ?? list.length
    } else {
      ElMessage.warning(res.message || '加载消息失败')
      messages.value = []
      messagesTotal.value = 0
    }
  } catch (e) {
    console.error(e)
    ElMessage.error('加载消息失败: ' + (e.message || e))
    messages.value = []
    messagesTotal.value = 0
  } finally {
    messagesLoading.value = false
  }
}

async function handleFilter() {
  if (!currentSession.value && !filterForm.keyword && !filterForm.messageType && typeof filterForm.isRead !== 'number' && !filterForm.dateRange) {
    ElMessage.info('请先在左侧选择一个会话，或设置条件全局搜索')
    return
  }
  messagePage.value = 1
  await loadMessages()
}

function handleResetFilter() {
  filterForm.keyword = ''
  filterForm.messageType = null
  filterForm.isRead = null
  filterForm.dateRange = null
  messagePage.value = 1
  if (currentSession.value) return loadMessages()
  messages.value = []
  messagesTotal.value = 0
}

function handleMsgSizeChange(v) {
  messagePageSize.value = v
  messagePage.value = 1
  return loadMessages()
}
function handleMsgPageChange(v) {
  messagePage.value = v
  return loadMessages()
}

async function handleDeleteMsg(row) {
  try {
    await ElMessageBox.confirm('确定删除这条消息吗？', '提示', { type: 'warning' })
  } catch { return }
  try {
    const res = await deleteAdminChatMessage(row.id)
    if (res.code === 200) {
      ElMessage.success('删除成功')
      await loadMessages()
    } else {
      ElMessage.warning(res.message || '删除失败')
    }
  } catch (e) {
    ElMessage.error('删除失败: ' + (e.message || e))
  }
}

async function refreshAll() {
  refreshing.value = true
  try {
    await loadSessions(sessionPage.value)
    if (currentSession.value) await loadMessages()
    ElMessage.success('刷新成功')
  } finally {
    refreshing.value = false
  }
}

onMounted(() => {
  loadSessions()
})
</script>

<style lang="scss" scoped>
.chat-records-page {
  padding: 16px 20px;
  min-height: calc(100vh - 80px);
  background: #f5f7fa;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;

  h2 {
    margin: 0;
    font-size: 20px;
    color: #303133;
  }
  .header-sub {
    margin-left: 12px;
    color: #909399;
    font-size: 13px;
  }
}

.main-row {
  align-items: flex-start;
}

.sessions-card {
  :deep(.el-card__header) {
    padding: 12px 16px;
    font-weight: 600;
    background: #fafbfc;
  }
  :deep(.el-card__body) {
    padding: 12px;
  }
}

.session-search {
  margin-bottom: 12px;
}

.session-list {
  max-height: calc(100vh - 280px);
  overflow-y: auto;
}

.session-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px;
  border-radius: 8px;
  cursor: pointer;
  margin-bottom: 6px;
  transition: background 0.15s;
  position: relative;

  &:hover {
    background: #ecf5ff;
  }
  &.active {
    background: #d9ecff;
  }

  .session-info {
    flex: 1;
    min-width: 0;
  }
  .session-title {
    display: flex;
    align-items: center;
    gap: 6px;
    font-size: 13px;
    font-weight: 500;
    color: #303133;

    .nickname {
      max-width: 120px;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    .user-ids {
      font-size: 11px;
      color: #909399;
      font-weight: 400;
    }
  }
  .session-preview {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-top: 3px;
    font-size: 12px;
    color: #606266;

    .preview-text {
      flex: 1;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
      margin-right: 6px;
    }
    .session-time {
      color: #c0c4cc;
      font-size: 11px;
      flex-shrink: 0;
    }
  }
  .session-badge {
    position: absolute;
    top: 6px;
    right: 6px;
  }
}

.session-pagination {
  display: flex;
  justify-content: center;
  margin-top: 12px;
}

.messages-card {
  :deep(.el-card__header) {
    padding: 12px 16px;
    font-weight: 600;
    background: #fafbfc;
  }
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;

  .session-sub {
    font-size: 12px;
    color: #909399;
    font-weight: 400;
    margin-left: 6px;
  }
  .muted {
    color: #909399;
    font-weight: 400;
  }
}

.filter-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 14px;
  padding: 12px;
  background: #fafbfc;
  border-radius: 6px;
}

.time-cell {
  font-family: 'Consolas', monospace;
  font-size: 12px;
  color: #606266;
}

.user-cell {
  display: flex;
  align-items: center;
}

.content-cell {
  word-break: break-word;

  .text-msg {
    font-size: 13px;
    color: #303133;
  }
  .media-msg {
    display: flex;
    align-items: center;
    gap: 10px;
  }
  .media-link {
    font-size: 12px;
  }
  .muted {
    color: #909399;
  }
}

.table-pagination {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}

.header-actions {
  display: flex;
  gap: 8px;
}
</style>