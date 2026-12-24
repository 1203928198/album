<template>
  <div class="chat-container">
    <el-card class="chat-card">
      <template #header>
        <div class="card-header">
          <span>用户聊天列表</span>
          <el-button type="primary" size="small" @click="handleCreateChat">发起新会话</el-button>
        </div>
      </template>
      
      <div class="chat-layout">
        <!-- 会话列表 -->
        <div class="chat-sidebar">
          <div class="search-box">
            <el-input
              v-model="searchKeyword"
              placeholder="搜索用户名"
              prefix-icon="Search"
              clearable
              @input="handleSearch"
            />
          </div>
          
          <div class="conversation-list" v-loading="sessionsLoading">
            <div
              v-for="item in filteredConversations"
              :key="item.sessionId"
              class="conversation-item"
              :class="{ active: currentConversation && currentConversation.sessionId === item.sessionId }"
              @click="handleSelectConversation(item)"
            >
              <el-avatar :size="40" :src="item.otherUserAvatar || defaultAvatar" />
              <div class="conversation-info">
                <div class="conversation-header">
                  <span class="conversation-name">{{ item.otherUserNickname || '未知用户' }}</span>
                  <span class="conversation-time">{{ formatTime(item.lastMsgTime) }}</span>
                </div>
                <div class="conversation-preview">
                  <span class="conversation-message">{{ formatLastMessage(item) }}</span>
                  <el-badge v-if="item.myUnreadCount > 0" :value="item.myUnreadCount" type="danger" />
                </div>
              </div>
            </div>
            
            <div v-if="filteredConversations.length === 0 && !sessionsLoading" class="empty-conversations">
              <el-empty description="暂无会话" />
            </div>
          </div>
        </div>
        
        <!-- 聊天内容区 -->
        <div class="chat-content">
          <template v-if="currentConversation">
            <div class="chat-header">
              <div class="user-info">
                <span class="user-name">{{ currentConversation.otherUserNickname || '未知用户' }}</span>
                <span class="user-id">(ID: {{ currentConversation.otherUserId }})</span>
              </div>
              <div class="header-actions">
                <el-dropdown trigger="click" @command="handleAction">
                  <el-button type="text">
                    <el-icon><MoreFilled /></el-icon>
                  </el-button>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="markAllRead">标记所有消息为已读</el-dropdown-item>
                      <el-dropdown-item command="clearChat" divided>清空聊天记录</el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </div>
            </div>
            
            <div class="message-list" ref="messageListRef" v-loading="messagesLoading">
              <div v-for="(message, index) in currentMessages" :key="message.id" class="message-item">
                <div class="message-date" v-if="showDateDivider(message, index)">
                  {{ formatDate(message.createTime) }}
                </div>
                <div :class="['message-bubble', message.isSelf ? 'self' : 'other']">
                  <el-avatar 
                    v-if="!message.isSelf" 
                    :src="currentConversation.otherUserAvatar || defaultAvatar" 
                    :size="36" 
                    class="message-avatar"
                  />
                  <div class="message-content">
                    <!-- 文本消息 -->
                    <div v-if="message.messageType === 1" class="message-text">{{ message.content }}</div>
                    <!-- 图片消息 -->
                    <div v-else-if="message.messageType === 2" class="message-image">
                      <el-image 
                        :src="resolveAssetUrl(message.mediaUrl)"
                        :preview-src-list="[resolveAssetUrl(message.mediaUrl)]"
                        fit="cover"
                        style="max-width: 200px; max-height: 200px; border-radius: 4px;"
                      />
                    </div>
                    <video v-else-if="message.messageType === 3" :src="resolveChatVideoUrl(message.mediaUrl)" controls preload="metadata" style="max-width: 280px; max-height: 200px; border-radius: 4px;" />
                    <audio v-else-if="message.messageType === 4" :src="resolveAssetUrl(message.mediaUrl)" controls preload="metadata" style="max-width: 280px;" />
                    <ProductMessage v-else-if="message.messageType === 5" :content="message.content" />
                    <!-- 其他类型 -->
                    <div v-else class="message-text">[不支持的消息类型]</div>
                    <div class="message-time">{{ formatMessageTime(message.createTime) }}</div>
                  </div>
                  <el-avatar 
                    v-if="message.isSelf" 
                    :src="adminAvatar" 
                    :size="36" 
                    class="message-avatar"
                  />
                </div>
              </div>
              
              <div v-if="currentMessages.length === 0 && !messagesLoading" class="empty-messages">
                <el-empty description="暂无消息" />
              </div>
            </div>
            
            <div class="message-input">
              <el-input
                v-model="inputMessage"
                type="textarea"
                :rows="3"
                resize="none"
                placeholder="请输入消息..."
                @keyup.enter.ctrl="sendTextMessage"
              />
              <div class="input-actions">
                <div class="left-actions">
                  <el-upload
                    :action="uploadUrl"
                    :headers="uploadHeaders"
                    :show-file-list="false"
                    :before-upload="beforeImageUpload"
                    :on-success="handleImageUploadSuccess"
                    :on-error="handleImageUploadError"
                    accept="image/*"
                  >
                    <el-button size="small" :icon="Picture" :loading="uploading">发送图片</el-button>
                  </el-upload>
                  <span class="tips">按 Ctrl + Enter 发送文本</span>
                </div>
                <el-button type="primary" @click="sendTextMessage" :disabled="!inputMessage.trim() || sending">
                  {{ sending ? '发送中...' : '发送' }}
                </el-button>
              </div>
            </div>
          </template>
          
          <div v-else class="no-conversation">
            <el-empty description="请选择一个会话" />
          </div>
        </div>
      </div>
    </el-card>
    
    <!-- 创建新会话对话框 -->
    <el-dialog
      v-model="newChatDialogVisible"
      title="发起新会话"
      width="600px"
    >
      <el-form :model="newChatForm" label-width="80px">
        <el-form-item label="用户ID">
          <el-input
            v-model="newChatForm.toUserId"
            placeholder="请输入要聊天的用户ID"
            clearable
            type="number"
          />
        </el-form-item>
      </el-form>
      
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="newChatDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleStartNewChat" :disabled="!newChatForm.toUserId">
            开始聊天
          </el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { MoreFilled, Picture } from '@element-plus/icons-vue'
import { 
  getAllChatSessions,
  getAdminChatMessageList,
  sendChatMessage,
  markChatMessageRead,
  getOrCreateChatSession
} from '@/api'
import { getBaseURL } from '@/config/env'
import { resolveAssetUrl } from '@/utils'
import { resolveChatVideoUrl } from '@/utils/chatVideoUrl'
import ProductMessage from '@/components/message/ProductMessage.vue'
import { chatMessagePreview } from '@/utils/chatProductMessage'

// 对话列表
const conversations = ref([])
const searchKeyword = ref('')
const sessionsLoading = ref(false)
const messagesLoading = ref(false)
const currentConversation = ref(null)
const currentMessages = ref([])
const inputMessage = ref('')
const messageListRef = ref(null)
const sending = ref(false)
const uploading = ref(false)

// 默认头像
const defaultAvatar = 'https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png'
// 管理员头像（从localStorage获取或使用默认）
const adminAvatar = ref(localStorage.getItem('adminAvatar') || defaultAvatar)

// 上传配置
const uploadUrl = `${getBaseURL()}/local-file/upload`
const uploadHeaders = {
  'Authorization': 'Bearer ' + localStorage.getItem('token')
}

// 对话框控制
const newChatDialogVisible = ref(false)
const newChatForm = ref({
  toUserId: null
})

// 过滤后的会话列表
const filteredConversations = computed(() => {
  if (!searchKeyword.value) {
    return conversations.value
  }
  
  const keyword = searchKeyword.value.toLowerCase()
  return conversations.value.filter(item => {
    return (item.otherUserNickname && item.otherUserNickname.toLowerCase().includes(keyword)) ||
           (item.otherUserId && String(item.otherUserId).includes(keyword))
  })
})

// 搜索会话
const handleSearch = () => {
  // 实时过滤，无需额外操作
}

// 加载会话列表
const loadSessions = async () => {
  try {
    sessionsLoading.value = true
    console.log('==== 开始加载会话列表 ====')
    
    const res = await getAllChatSessions({
      page: 1,
      size: 100
    })
    
    console.log('1. API返回完整结果:', JSON.stringify(res, null, 2))
    console.log('2. res.data (服务器返回):', res.data)
    console.log('3. res.data.code:', res.data?.code)
    console.log('4. res.data.data:', res.data?.data)
    console.log('5. Array.isArray(res.data?.data):', Array.isArray(res.data?.data))
    
    // axios响应被包装了一层，需要访问 res.data.code 和 res.data.data
    const serverData = res.data || {}
    
    if (serverData.code === 200 && serverData.data) {
      console.log('6. 进入数据处理逻辑')
      
      // 处理管理端返回的数据格式
      const sessions = Array.isArray(serverData.data) ? serverData.data : []
      console.log('7. 提取到的会话数组:', sessions)
      console.log('8. 会话数量:', sessions.length)
      
      // 过滤掉无效数据并处理
      const validSessions = sessions.filter(session => {
        const isValid = session && session.sessionId
        if (!isValid) {
          console.warn('发现无效会话数据:', session)
        }
        return isValid
      })
      
      console.log('9. 有效会话数量:', validSessions.length)
      
      conversations.value = validSessions.map((session, index) => {
        console.log(`10.${index} 处理会话:`, session.sessionId)
        
        // 管理端返回的是所有会话，默认显示 userB 的信息
        // 如果需要显示双方信息，可以在UI上展示 userA vs userB
        const processed = {
          ...session,
          sessionId: session.sessionId,
          otherUserId: session.userB || session.userA, // 优先显示userB，如果没有则显示userA
          otherUserNickname: session.userBNickname || session.userANickname || `用户${session.userB || session.userA}`,
          otherUserAvatar: session.userBAvatar || session.userAAvatar || defaultAvatar,
          lastMessageContent: session.lastMessageContent || '暂无消息',
          lastMsgTime: session.lastMsgTime || new Date().toISOString(),
          myUnreadCount: (session.unreadA || 0) + (session.unreadB || 0), // 显示总未读数
          isSelf: false
        }
        
        console.log(`11.${index} 处理后的会话:`, processed)
        return processed
      })
      
      console.log('12. 最终conversations.value:', conversations.value)
      console.log('13. ✅ 加载会话列表成功，共', conversations.value.length, '个会话')
      
      if (conversations.value.length === 0) {
        ElMessage.info('当前没有任何会话记录')
      } else {
        ElMessage.success(`成功加载 ${conversations.value.length} 个会话`)
      }
    } else {
      console.warn('❌ 响应数据格式不正确:')
      console.warn('- res:', res)
      console.warn('- serverData:', serverData)
      console.warn('- serverData.code:', serverData.code)
      console.warn('- serverData.data:', serverData.data)
      ElMessage.warning(serverData.message || '加载会话列表失败：数据格式错误')
      conversations.value = []
    }
  } catch (error) {
    console.error('❌ 加载会话列表错误:', error)
    console.error('错误类型:', error.name)
    console.error('错误消息:', error.message)
    console.error('错误堆栈:', error.stack)
    
    // 更详细的错误提示
    let errorMsg = '加载会话列表失败'
    if (error.response) {
      // 服务器返回了错误响应
      console.error('服务器响应错误:', error.response)
      errorMsg = `服务器错误: ${error.response.status} ${error.response.statusText}`
      if (error.response.data && error.response.data.message) {
        errorMsg += ` - ${error.response.data.message}`
      }
    } else if (error.request) {
      // 请求已发出但没有收到响应
      console.error('请求错误:', error.request)
      errorMsg = '网络错误: 无法连接到服务器，请检查网络或后端服务是否启动'
    } else {
      // 其他错误
      errorMsg = `加载失败: ${error.message || '未知错误'}`
    }
    
    ElMessage.error(errorMsg)
    conversations.value = []
  } finally {
    sessionsLoading.value = false
    console.log('==== 加载会话列表结束 ====')
  }
}

// 选择会话并加载消息
const handleSelectConversation = async (conversation) => {
  currentConversation.value = conversation
  currentMessages.value = []
  
  try {
    messagesLoading.value = true
    
    // 获取聊天历史
    const res = await getAdminChatMessageList({
      sessionId: conversation.sessionId,
      pageSize: 100
    })
    
    // 【响应层级修复】getAdminChatMessageList → GET /chat/message/list（api/index.js:1714 直接 return request(...)），
    // utils/request.js:91 返回完整 axios response，业务码在 res.data.code、分页对象在 res.data.data。
    // 后端 ChatHttpController.history → Result<PageResult<ChatMessageDTO>>（ChatHttpController.java:158-174），
    // PageResult.of(items, nextCursor) 只装 items + nextCursor（PageResult.java:13,39），没有 content，
    // 故 items 优先，content/原数组仅作兜底保留。
    if (res.data && res.data.code === 200 && res.data.data) {
      const messages = res.data.data.items || res.data.data.content || res.data.data || []
      
      // 获取当前登录用户ID（假设管理员登录后存储了）
      const currentUserId = localStorage.getItem('adminUserId') || localStorage.getItem('userId')
      
      currentMessages.value = messages.map(msg => ({
        ...msg,
        isSelf: msg.fromUserId && currentUserId && String(msg.fromUserId) === String(currentUserId)
      })).reverse() // 反转数组，使最新消息在下方
      
      console.log('加载消息成功，共', currentMessages.value.length, '条')
      
      // 标记该会话为已读
      if (conversation.myUnreadCount > 0) {
        try {
          await markChatMessageRead({ sessionId: conversation.sessionId })
          conversation.myUnreadCount = 0
        } catch (error) {
          console.warn('标记已读失败:', error)
        }
      }
      
      // 滚动到底部
      nextTick(() => {
        scrollToBottom()
      })
    } else {
      console.warn('加载消息失败:', res.data?.message)
    }
  } catch (error) {
    console.error('加载消息错误:', error)
    ElMessage.error('加载消息失败')
  } finally {
    messagesLoading.value = false
  }
}

// 发送文本消息
const sendTextMessage = async () => {
  if (!inputMessage.value.trim() || sending.value) return
  if (!currentConversation.value) {
    ElMessage.warning('请先选择一个会话')
    return
  }
  
  try {
    sending.value = true
    
    const messageData = {
      toUserId: currentConversation.value.otherUserId,
      clientMsgId: 'admin_' + Date.now() + '_' + Math.random().toString(36).substr(2, 9),
      messageType: 1, // 文本消息
      content: inputMessage.value.trim(),
      sessionId: currentConversation.value.sessionId
    }
    
    const res = await sendChatMessage(messageData)
    
    // 【响应层级修复】sendChatMessage → POST /chat/send（api/index.js:1723 直接 return request(...)），
    // 业务码在 res.data.code；后端返回 ResultString（路由表 POST /chat/send → ResultString），
    // 即消息ID在 res.data.data，原写法 res.data 拿到的是整个 Result 对象。
    if (res.data && res.data.code === 200) {
      // 添加到本地消息列表
  currentMessages.value.push({
    id: Date.now(),
        serverMsgId: res.data.data,
        content: messageData.content,
        messageType: 1,
    isSelf: true,
        createTime: new Date(),
        fromUserId: localStorage.getItem('adminUserId') || localStorage.getItem('userId'),
        toUserId: messageData.toUserId
  })
  
  // 更新会话的最后一条消息
      const sessionIndex = conversations.value.findIndex(s => s.sessionId === currentConversation.value.sessionId)
      if (sessionIndex !== -1) {
        conversations.value[sessionIndex].lastMessageContent = messageData.content
        conversations.value[sessionIndex].lastMsgTime = new Date()
    
    // 将该会话移到顶部
        const session = conversations.value.splice(sessionIndex, 1)[0]
        conversations.value.unshift(session)
        currentConversation.value = conversations.value[0]
  }
  
  // 清空输入框
  inputMessage.value = ''
  
  // 滚动到底部
  nextTick(() => {
    scrollToBottom()
  })
  
      console.log('发送消息成功')
    } else {
      ElMessage.error(res.data?.message || '发送消息失败')
    }
  } catch (error) {
    console.error('发送消息错误:', error)
    ElMessage.error('发送消息失败: ' + (error.message || '网络错误'))
  } finally {
    sending.value = false
  }
}

// 图片上传前检查
const beforeImageUpload = (file) => {
  const isImage = file.type.startsWith('image/')
  const isLt5M = file.size / 1024 / 1024 < 5
  
  if (!isImage) {
    ElMessage.error('只能上传图片文件!')
    return false
  }
  if (!isLt5M) {
    ElMessage.error('图片大小不能超过 5MB!')
    return false
  }
  
  uploading.value = true
  return true
}

// 图片上传成功
const handleImageUploadSuccess = async (response, file) => {
  uploading.value = false
  
  if (!currentConversation.value) {
    ElMessage.warning('请先选择一个会话')
    return
  }
  
  try {
    // 从响应中获取图片URL
    let imageUrl = ''
    if (response.data && response.data.url) {
      imageUrl = response.data.url
    } else if (response.data && typeof response.data === 'string') {
      imageUrl = response.data
    } else if (response.url) {
      imageUrl = response.url
    }
    
    if (!imageUrl) {
      ElMessage.error('获取图片地址失败')
      return
    }
    
    // 发送图片消息
    const messageData = {
      toUserId: currentConversation.value.otherUserId,
      clientMsgId: 'admin_img_' + Date.now() + '_' + Math.random().toString(36).substr(2, 9),
      messageType: 2, // 图片消息
      mediaUrl: imageUrl,
      sessionId: currentConversation.value.sessionId
    }
    
    const res = await sendChatMessage(messageData)
    
    // 【响应层级修复】sendChatMessage → POST /chat/send → ResultString，业务码在 res.data.code、
    // 消息ID在 res.data.data（同上）
    if (res.data && res.data.code === 200) {
      // 添加到本地消息列表
    currentMessages.value.push({
        id: Date.now(),
        serverMsgId: res.data.data,
        mediaUrl: imageUrl,
        messageType: 2,
        isSelf: true,
        createTime: new Date(),
        fromUserId: localStorage.getItem('adminUserId') || localStorage.getItem('userId'),
        toUserId: messageData.toUserId
      })
      
      // 更新会话的最后一条消息
      const sessionIndex = conversations.value.findIndex(s => s.sessionId === currentConversation.value.sessionId)
      if (sessionIndex !== -1) {
        conversations.value[sessionIndex].lastMessageContent = '[图片]'
        conversations.value[sessionIndex].lastMessageType = 2
        conversations.value[sessionIndex].lastMsgTime = new Date()
        
        // 将该会话移到顶部
        const session = conversations.value.splice(sessionIndex, 1)[0]
        conversations.value.unshift(session)
        currentConversation.value = conversations.value[0]
    }
    
    // 滚动到底部
    nextTick(() => {
      scrollToBottom()
    })
      
      ElMessage.success('图片发送成功')
    } else {
      ElMessage.error(res.data?.message || '发送图片消息失败')
    }
  } catch (error) {
    console.error('发送图片消息错误:', error)
    ElMessage.error('发送图片消息失败')
  }
}

// 图片上传失败
const handleImageUploadError = (error) => {
  uploading.value = false
  console.error('图片上传失败:', error)
  ElMessage.error('图片上传失败')
}

// 滚动到底部
const scrollToBottom = () => {
  if (messageListRef.value) {
    messageListRef.value.scrollTop = messageListRef.value.scrollHeight
  }
}

// 创建新会话
const handleCreateChat = () => {
  newChatForm.value = { toUserId: null }
  newChatDialogVisible.value = true
}

// 开始新会话
const handleStartNewChat = async () => {
  if (!newChatForm.value.toUserId) {
    ElMessage.warning('请输入用户ID')
    return
  }
  
  try {
    // 获取或创建会话
    const res = await getOrCreateChatSession(newChatForm.value.toUserId)

    // 【响应层级修复】getOrCreateChatSession → GET /chat/session/get-or-create（api/index.js:1766），
    // 业务码在 res.data.code；后端返回 ResultString（路由表），会话ID在 res.data.data。
    if (res.data && res.data.code === 200 && res.data.data) {
      const sessionId = res.data.data
      
      // 检查会话是否已存在
      let existingSession = conversations.value.find(s => s.sessionId === sessionId)
      
      if (existingSession) {
        // 已存在，选择该会话
        handleSelectConversation(existingSession)
      } else {
        // 重新加载会话列表
        await loadSessions()
        // 选择新创建的会话
        existingSession = conversations.value.find(s => s.sessionId === sessionId)
        if (existingSession) {
          handleSelectConversation(existingSession)
        }
      }
      
      newChatDialogVisible.value = false
      ElMessage.success('会话已创建')
    } else {
      ElMessage.error(res.data?.message || '创建会话失败')
    }
  } catch (error) {
    console.error('创建会话错误:', error)
    ElMessage.error('创建会话失败')
  }
}

// 处理更多操作
const handleAction = async (command) => {
  switch (command) {
    case 'markAllRead':
      if (currentConversation.value) {
        try {
          await markChatMessageRead({ sessionId: currentConversation.value.sessionId })
          currentConversation.value.myUnreadCount = 0
      ElMessage.success('已将所有消息标记为已读')
        } catch (error) {
          console.error('标记已读失败:', error)
          ElMessage.error('标记已读失败')
        }
      }
      break
    case 'clearChat':
      ElMessageBox.confirm('确定要清空所有聊天记录吗？此操作不可撤销', '警告', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        currentMessages.value = []
        ElMessage.success('聊天记录已清空（仅本地清空）')
      }).catch(() => {})
      break
  }
}

// 格式化最后一条消息
const formatLastMessage = (session) => {
  return chatMessagePreview(session.lastMessageType, session.lastMessageContent)
}

// 格式化时间
const formatTime = (timestamp) => {
  if (!timestamp) return ''
  
  const now = new Date()
  const date = new Date(timestamp)
  
  // 同一天显示时间
  if (date.toDateString() === now.toDateString()) {
    return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  }
  
  // 昨天
  const yesterday = new Date(now)
  yesterday.setDate(now.getDate() - 1)
  if (date.toDateString() === yesterday.toDateString()) {
    return '昨天'
  }
  
  // 一周内显示星期
  const weekDays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  const diffDays = Math.floor((now - date) / (24 * 3600 * 1000))
  if (diffDays < 7) {
    return weekDays[date.getDay()]
  }
  
  // 更久以前显示日期
  return `${date.getMonth() + 1}/${date.getDate()}`
}

// 格式化消息日期
const formatDate = (timestamp) => {
  if (!timestamp) return ''
  
  const date = new Date(timestamp)
  const now = new Date()
  
  // 今天
  if (date.toDateString() === now.toDateString()) {
    return '今天'
  }
  
  // 昨天
  const yesterday = new Date(now)
  yesterday.setDate(now.getDate() - 1)
  if (date.toDateString() === yesterday.toDateString()) {
    return '昨天'
  }
  
  // 一周内
  const weekDays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  const diffDays = Math.floor((now - date) / (24 * 3600 * 1000))
  if (diffDays < 7) {
    return `${weekDays[date.getDay()]}`
  }
  
  // 今年内
  if (date.getFullYear() === now.getFullYear()) {
    return `${date.getMonth() + 1}月${date.getDate()}日`
  }
  
  // 更早
  return `${date.getFullYear()}年${date.getMonth() + 1}月${date.getDate()}日`
}

// 格式化消息时间
const formatMessageTime = (timestamp) => {
  if (!timestamp) return ''
  
  const date = new Date(timestamp)
  return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
}

// 判断是否显示日期分隔线
const showDateDivider = (message, index) => {
  if (index === 0) return true
  
  const prevTimestamp = new Date(currentMessages.value[index - 1].createTime)
  const currTimestamp = new Date(message.createTime)
  
  return prevTimestamp.toDateString() !== currTimestamp.toDateString()
}

// 初始化数据
onMounted(() => {
  loadSessions()
})
</script>

<style lang="scss" scoped>
.chat-container {
  padding: 20px;
  
  .chat-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    
    .chat-layout {
      display: flex;
      height: 600px;
      margin-top: 10px;
      
      .chat-sidebar {
        width: 280px;
        border-right: 1px solid #e4e7ed;
        display: flex;
        flex-direction: column;
        
        .search-box {
          padding: 10px;
          border-bottom: 1px solid #e4e7ed;
        }
        
        .conversation-list {
          flex: 1;
          overflow-y: auto;
          
          .conversation-item {
            display: flex;
            padding: 12px;
            cursor: pointer;
            transition: background-color 0.3s;
            
            &:hover {
              background-color: #f5f7fa;
            }
            
            &.active {
              background-color: #ecf5ff;
            }
            
            .conversation-info {
              flex: 1;
              margin-left: 12px;
              overflow: hidden;
              
              .conversation-header {
                display: flex;
                justify-content: space-between;
                margin-bottom: 6px;
                
                .conversation-name {
                  font-weight: bold;
                  color: #303133;
                }
                
                .conversation-time {
                  font-size: 12px;
                  color: #909399;
                }
              }
              
              .conversation-preview {
                display: flex;
                justify-content: space-between;
                align-items: center;
                
                .conversation-message {
                  color: #606266;
                  font-size: 13px;
                  white-space: nowrap;
                  overflow: hidden;
                  text-overflow: ellipsis;
                  max-width: 180px;
                }
              }
            }
          }
          
          .empty-conversations {
            height: 100%;
            display: flex;
            justify-content: center;
            align-items: center;
            color: #909399;
          }
        }
      }
      
      .chat-content {
        flex: 1;
        display: flex;
        flex-direction: column;
        
        .chat-header {
          height: 60px;
          border-bottom: 1px solid #e4e7ed;
          padding: 0 20px;
          display: flex;
          justify-content: space-between;
          align-items: center;
          
          .user-info {
            .user-name {
              font-size: 16px;
              font-weight: bold;
              margin-right: 5px;
            }
            
            .user-id {
              font-size: 14px;
              color: #909399;
            }
          }
          
          .header-actions {
            .el-button {
              font-size: 20px;
            }
          }
        }
        
        .message-list {
          flex: 1;
          padding: 20px;
          overflow-y: auto;
          background-color: #f5f7fa;
          
          .message-date {
            text-align: center;
            margin: 15px 0;
            color: #909399;
            font-size: 12px;
            position: relative;
            
            &::before, &::after {
              content: '';
              position: absolute;
              top: 50%;
              width: 15%;
              height: 1px;
              background-color: #dcdfe6;
            }
            
            &::before {
              left: 25%;
            }
            
            &::after {
              right: 25%;
            }
          }
          
          .message-bubble {
            display: flex;
            margin-bottom: 15px;
            
            &.self {
              flex-direction: row-reverse;
              
              .message-content {
                margin-right: 10px;
                margin-left: 0;
                
                .message-text {
                  background-color: #409EFF;
                  color: #ffffff;
                }
                
                .message-image {
                  background-color: transparent;
                }
                
                .message-time {
                  text-align: right;
                }
              }
            }
            
            &.other {
              .message-content {
                margin-left: 10px;
                
                .message-text {
                  background-color: #ffffff;
                  color: #333;
                  border: 1px solid #e4e7ed;
                }
                
                .message-image {
                  background-color: transparent;
                }
              }
            }
            
            .message-content {
              max-width: 60%;
              
              .message-text {
                padding: 10px 15px;
                border-radius: 8px;
                word-break: break-word;
                line-height: 1.6;
              }
              
              .message-image {
                border-radius: 8px;
                overflow: hidden;
              }
              
              .message-time {
                font-size: 12px;
                color: #909399;
                margin-top: 5px;
                padding: 0 5px;
              }
            }
          }
          
          .empty-messages {
            display: flex;
            justify-content: center;
            align-items: center;
            height: 100%;
            color: #909399;
          }
        }
        
        .message-input {
          padding: 15px;
          border-top: 1px solid #e4e7ed;
          background-color: #ffffff;
          
          .input-actions {
            display: flex;
            justify-content: space-between;
            align-items: center;
            margin-top: 10px;
            
            .left-actions {
              display: flex;
              align-items: center;
              gap: 10px;
            
            .tips {
              color: #909399;
              font-size: 12px;
              }
            }
          }
        }
        
        .no-conversation {
          flex: 1;
          display: flex;
          justify-content: center;
          align-items: center;
          color: #909399;
        }
      }
    }
  }
}
</style> 
