import Mock from 'mockjs'
import { param2Obj } from '../utils'

const Random = Mock.Random

// 消息类型
const messageTypes = ['系统消息', '通知公告', '活动消息', '订单消息']

// 消息状态
const messageStatus = ['未读', '已读']

// 生成消息数据列表
const messageList = []
for (let i = 0; i < 100; i++) {
  messageList.push(Mock.mock({
    id: Random.id(),
    title: '@ctitle(5, 15)',
    content: '@cparagraph(1, 3)',
    'type|1': messageTypes,
    'status|1': messageStatus,
    createTime: '@datetime',
    readTime: function() {
      return this.status === '已读' ? Random.datetime() : null
    },
    'isTop|1': [0, 1],
    'sendToAll|1': [0, 1]
  }))
}

// 获取消息列表
export function getMessageList(options) {
  const { page = 1, limit = 10, type = '', status = '', keyword = '' } = options.url.split('?')[1].split('&').reduce((obj, item) => {
    const [key, value] = item.split('=')
    obj[key] = value
    return obj
  }, {})

  let filteredList = messageList
  if (type) {
    filteredList = filteredList.filter(item => item.type === decodeURIComponent(type))
  }
  
  if (status) {
    filteredList = filteredList.filter(item => item.status === decodeURIComponent(status))
  }
  
  if (keyword) {
    filteredList = filteredList.filter(item => {
      return item.title.includes(keyword) || item.content.includes(keyword)
    })
  }
  
  // 置顶消息排在前面
  filteredList.sort((a, b) => {
    if (a.isTop !== b.isTop) {
      return b.isTop - a.isTop
    }
    return new Date(b.createTime) - new Date(a.createTime)
  })
  
  const pageList = filteredList.filter((item, index) => index >= (page - 1) * limit && index < page * limit)
  
  return {
    code: 200,
    message: '获取成功',
    data: {
      total: filteredList.length,
      typeOptions: messageTypes,
      unreadCount: messageList.filter(item => item.status === '未读').length,
      list: pageList
    }
  }
}

// 模拟用户数据
const mockUsers = [
  {
    id: 'U10001',
    name: '张三',
    shopName: '张三的小店',
    avatar: 'https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png',
    phone: '13800138001',
    email: 'zhangsan@example.com'
  },
  {
    id: 'U10002',
    name: '李四',
    shopName: '',
    avatar: 'https://cube.elemecdn.com/3/7c/3ea6beec64369c2642b92c6726f1epng.png',
    phone: '13800138002',
    email: 'lisi@example.com'
  },
  {
    id: 'U10003',
    name: '王五',
    shopName: '五哥数码',
    avatar: 'https://cube.elemecdn.com/9/c2/f0ee8a3c7c9638a54940382568c9dpng.png',
    phone: '13800138003',
    email: 'wangwu@example.com'
  },
  {
    id: 'U10004',
    name: '赵六',
    shopName: '六六服饰',
    avatar: 'https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png',
    phone: '13800138004',
    email: 'zhaoliu@example.com'
  }
]

// 模拟聊天会话数据
const mockChatSessions = [
  {
    id: 'S001',
    user1Id: 'U10001',
    user2Id: 'U10002',
    lastActive: '2023-08-15 14:30:00'
  },
  {
    id: 'S002',
    user1Id: 'U10001',
    user2Id: 'U10003',
    lastActive: '2023-08-14 10:25:00'
  },
  {
    id: 'S003',
    user1Id: 'U10002',
    user2Id: 'U10004',
    lastActive: '2023-08-13 16:45:00'
  },
  {
    id: 'S004',
    user1Id: 'U10003',
    user2Id: 'U10004',
    lastActive: '2023-08-12 09:15:00'
  }
]

// 模拟聊天记录数据
const generateChatRecords = () => {
  const records = []
  
  // 张三和李四的对话
  records.push(
    { id: 'M0001', sessionId: 'S001', senderId: 'U10001', receiverId: 'U10002', content: '你好，李四，最近怎么样？', timestamp: '2023-08-15 10:00:00', status: 'read' },
    { id: 'M0002', sessionId: 'S001', senderId: 'U10002', receiverId: 'U10001', content: '张三，我挺好的，你呢？', timestamp: '2023-08-15 10:01:30', status: 'read' },
    { id: 'M0003', sessionId: 'S001', senderId: 'U10001', receiverId: 'U10002', content: '我也不错，我想咨询一下你们的产品', timestamp: '2023-08-15 10:03:45', status: 'read' },
    { id: 'M0004', sessionId: 'S001', senderId: 'U10002', receiverId: 'U10001', content: '好的，你想了解哪方面的产品呢？', timestamp: '2023-08-15 10:05:20', status: 'read' },
    { id: 'M0005', sessionId: 'S001', senderId: 'U10001', receiverId: 'U10002', content: '我对你们的新款手机很感兴趣', timestamp: '2023-08-15 10:08:10', status: 'read' },
    { id: 'M0006', sessionId: 'S001', senderId: 'U10002', receiverId: 'U10001', content: '我们最近推出了XYZ系列，性价比很高', timestamp: '2023-08-15 10:10:45', status: 'read' },
    { id: 'M0007', sessionId: 'S001', senderId: 'U10001', receiverId: 'U10002', content: '价格是多少？有什么配置？', timestamp: '2023-08-15 10:12:30', status: 'read' },
    { id: 'M0008', sessionId: 'S001', senderId: 'U10002', receiverId: 'U10001', content: '起价3999元，8+128GB配置，骁龙8系处理器，5000mAh电池', timestamp: '2023-08-15 10:15:00', status: 'read' },
    { id: 'M0009', sessionId: 'S001', senderId: 'U10001', receiverId: 'U10002', content: '听起来不错，有什么优惠吗？', timestamp: '2023-08-15 10:18:20', status: 'read' },
    { id: 'M0010', sessionId: 'S001', senderId: 'U10002', receiverId: 'U10001', content: '现在购买有满300减30的活动，还赠送价值199元的保护套', timestamp: '2023-08-15 10:20:15', status: 'read' },
    { id: 'M0011', sessionId: 'S001', senderId: 'U10001', receiverId: 'U10002', content: '好的，我考虑一下，过两天给你回复', timestamp: '2023-08-15 10:25:40', status: 'read' },
    { id: 'M0012', sessionId: 'S001', senderId: 'U10002', receiverId: 'U10001', content: '没问题，有问题随时咨询我', timestamp: '2023-08-15 10:30:00', status: 'read' }
  )
  
  // 张三和王五的对话
  records.push(
    { id: 'M0013', sessionId: 'S002', senderId: 'U10001', receiverId: 'U10003', content: '王五，你好，我想问一下你店里的笔记本电脑', timestamp: '2023-08-14 09:00:00', status: 'read' },
    { id: 'M0014', sessionId: 'S002', senderId: 'U10003', receiverId: 'U10001', content: '张三，你好！请问你对哪款感兴趣？', timestamp: '2023-08-14 09:05:10', status: 'read' },
    { id: 'M0015', sessionId: 'S002', senderId: 'U10001', receiverId: 'U10003', content: '我想买一款轻薄的，主要用来办公', timestamp: '2023-08-14 09:10:25', status: 'read' },
    { id: 'M0016', sessionId: 'S002', senderId: 'U10003', receiverId: 'U10001', content: '推荐你看看我们的ABC系列，1.3kg重量，性能足够办公使用', timestamp: '2023-08-14 09:15:30', status: 'read' },
    { id: 'M0017', sessionId: 'S002', senderId: 'U10001', receiverId: 'U10003', content: '电池续航怎么样？', timestamp: '2023-08-14 09:20:40', status: 'read' },
    { id: 'M0018', sessionId: 'S002', senderId: 'U10003', receiverId: 'U10001', content: '续航约10小时，足够一天的办公使用', timestamp: '2023-08-14 09:25:00', status: 'read' },
    { id: 'M0019', sessionId: 'S002', senderId: 'U10001', receiverId: 'U10003', content: '价格是？', timestamp: '2023-08-14 09:30:20', status: 'read' },
    { id: 'M0020', sessionId: 'S002', senderId: 'U10003', receiverId: 'U10001', content: '5999元起，现在有教师节优惠，直降300元', timestamp: '2023-08-14 09:35:30', status: 'read' },
    { id: 'M0021', sessionId: 'S002', senderId: 'U10001', receiverId: 'U10003', content: '可以，我这周末去你店里看看', timestamp: '2023-08-14 09:40:15', status: 'read' },
    { id: 'M0022', sessionId: 'S002', senderId: 'U10003', receiverId: 'U10001', content: '好的，欢迎光临，周末我会在店里', timestamp: '2023-08-14 09:45:00', status: 'read' },
    { id: 'M0023', sessionId: 'S002', senderId: 'U10001', receiverId: 'U10003', content: '谢谢，到时见', timestamp: '2023-08-14 09:50:40', status: 'read' },
    { id: 'M0024', sessionId: 'S002', senderId: 'U10003', receiverId: 'U10001', content: '不客气，到时见！', timestamp: '2023-08-14 10:00:00', status: 'read' }
  )
  
  // 李四和赵六的对话
  records.push(
    { id: 'M0025', sessionId: 'S003', senderId: 'U10002', receiverId: 'U10004', content: '赵六，你的衣服店上新了吗？', timestamp: '2023-08-13 14:00:00', status: 'read' },
    { id: 'M0026', sessionId: 'S003', senderId: 'U10004', receiverId: 'U10002', content: '李四，是的，上周新进了一批秋装', timestamp: '2023-08-13 14:10:20', status: 'read' },
    { id: 'M0027', sessionId: 'S003', senderId: 'U10002', receiverId: 'U10004', content: '有什么适合上班穿的休闲西装吗？', timestamp: '2023-08-13 14:20:10', status: 'read' },
    { id: 'M0028', sessionId: 'S003', senderId: 'U10004', receiverId: 'U10002', content: '有的，我们有几款很受欢迎的休闲西装，要看图片吗？', timestamp: '2023-08-13 14:30:45', status: 'read' },
    { id: 'M0029', sessionId: 'S003', senderId: 'U10002', receiverId: 'U10004', content: '好啊，发几张给我参考一下', timestamp: '2023-08-13 14:40:15', status: 'read' },
    { id: 'M0030', sessionId: 'S003', senderId: 'U10004', receiverId: 'U10002', content: '[图片1] 这是深灰色的', timestamp: '2023-08-13 14:50:20', status: 'read' },
    { id: 'M0031', sessionId: 'S003', senderId: 'U10004', receiverId: 'U10002', content: '[图片2] 这是藏蓝色的', timestamp: '2023-08-13 14:51:30', status: 'read' },
    { id: 'M0032', sessionId: 'S003', senderId: 'U10004', receiverId: 'U10002', content: '[图片3] 这是浅灰色的', timestamp: '2023-08-13 14:52:40', status: 'read' },
    { id: 'M0033', sessionId: 'S003', senderId: 'U10002', receiverId: 'U10004', content: '我比较喜欢藏蓝色的，多少钱？', timestamp: '2023-08-13 15:00:10', status: 'read' },
    { id: 'M0034', sessionId: 'S003', senderId: 'U10004', receiverId: 'U10002', content: '这款藏蓝色的598元，现在全场满500减50', timestamp: '2023-08-13 15:10:25', status: 'read' },
    { id: 'M0035', sessionId: 'S003', senderId: 'U10002', receiverId: 'U10004', content: '尺码有什么？我穿175/80', timestamp: '2023-08-13 15:20:35', status: 'read' },
    { id: 'M0036', sessionId: 'S003', senderId: 'U10004', receiverId: 'U10002', content: '有的，这个尺码我们有现货，要我帮你留一件吗？', timestamp: '2023-08-13 15:30:50', status: 'read' },
    { id: 'M0037', sessionId: 'S003', senderId: 'U10002', receiverId: 'U10004', content: '好，帮我留一件，我周五下班去取', timestamp: '2023-08-13 15:40:15', status: 'read' },
    { id: 'M0038', sessionId: 'S003', senderId: 'U10004', receiverId: 'U10002', content: '没问题，我记下了，周五见！', timestamp: '2023-08-13 15:50:30', status: 'read' },
    { id: 'M0039', sessionId: 'S003', senderId: 'U10002', receiverId: 'U10004', content: '谢谢，周五见！', timestamp: '2023-08-13 16:00:40', status: 'read' }
  )
  
  // 王五和赵六的对话
  records.push(
    { id: 'M0040', sessionId: 'S004', senderId: 'U10003', receiverId: 'U10004', content: '赵六，我想买几件T恤，有推荐吗？', timestamp: '2023-08-12 08:00:00', status: 'read' },
    { id: 'M0041', sessionId: 'S004', senderId: 'U10004', receiverId: 'U10003', content: '王五，欢迎！我们最近有几款纯棉T恤很受欢迎', timestamp: '2023-08-12 08:05:10', status: 'read' },
    { id: 'M0042', sessionId: 'S004', senderId: 'U10003', receiverId: 'U10004', content: '纯色的还是有图案的？', timestamp: '2023-08-12 08:10:15', status: 'read' },
    { id: 'M0043', sessionId: 'S004', senderId: 'U10004', receiverId: 'U10003', content: '两种都有，纯色的更百搭，图案的更有个性', timestamp: '2023-08-12 08:15:25', status: 'read' },
    { id: 'M0044', sessionId: 'S004', senderId: 'U10003', receiverId: 'U10004', content: '我喜欢简约风格，先看看纯色的吧', timestamp: '2023-08-12 08:20:30', status: 'read' },
    { id: 'M0045', sessionId: 'S004', senderId: 'U10004', receiverId: 'U10003', content: '[图片1] 黑色、白色、灰色套装', timestamp: '2023-08-12 08:25:40', status: 'read' },
    { id: 'M0046', sessionId: 'S004', senderId: 'U10004', receiverId: 'U10003', content: '[图片2] 藏青色、酒红色、墨绿色套装', timestamp: '2023-08-12 08:26:50', status: 'read' },
    { id: 'M0047', sessionId: 'S004', senderId: 'U10003', receiverId: 'U10004', content: '第一套不错，三件多少钱？', timestamp: '2023-08-12 08:30:00', status: 'read' },
    { id: 'M0048', sessionId: 'S004', senderId: 'U10004', receiverId: 'U10003', content: '单件99元，三件套打包价269元', timestamp: '2023-08-12 08:35:10', status: 'read' },
    { id: 'M0049', sessionId: 'S004', senderId: 'U10003', receiverId: 'U10004', content: '质量怎么样？容易起球吗？', timestamp: '2023-08-12 08:40:20', status: 'read' },
    { id: 'M0050', sessionId: 'S004', senderId: 'U10004', receiverId: 'U10003', content: '这款是精梳棉，质量很好，不容易起球，洗后也很挺括', timestamp: '2023-08-12 08:45:30', status: 'read' },
    { id: 'M0051', sessionId: 'S004', senderId: 'U10003', receiverId: 'U10004', content: '好，我要一套，尺码XL', timestamp: '2023-08-12 08:50:40', status: 'read' },
    { id: 'M0052', sessionId: 'S004', senderId: 'U10004', receiverId: 'U10003', content: '好的，我们有现货，你要自提还是需要配送？', timestamp: '2023-08-12 08:55:50', status: 'read' },
    { id: 'M0053', sessionId: 'S004', senderId: 'U10003', receiverId: 'U10004', content: '配送吧，送到我的数码店，地址你知道的', timestamp: '2023-08-12 09:00:00', status: 'read' },
    { id: 'M0054', sessionId: 'S004', senderId: 'U10004', receiverId: 'U10003', content: '好的，明天就能送到，需要开发票吗？', timestamp: '2023-08-12 09:05:10', status: 'read' },
    { id: 'M0055', sessionId: 'S004', senderId: 'U10003', receiverId: 'U10004', content: '不用了，谢谢！到时微信支付', timestamp: '2023-08-12 09:10:15', status: 'read' },
    { id: 'M0056', sessionId: 'S004', senderId: 'U10004', receiverId: 'U10003', content: '好的，已经记录了，明天见！', timestamp: '2023-08-12 09:15:20', status: 'read' }
  )
  
  return records
}

const chatRecords = generateChatRecords()

// 获取聊天记录列表
export function getChatRecords(config) {
  const { user1, user2, sessionId, startTime, endTime, keyword, page = 1, limit = 20 } = param2Obj(config.url)
  
  // 如果提供了sessionId，返回该会话的详细记录
  if (sessionId) {
    const sessionRecords = chatRecords.filter(r => r.sessionId === sessionId)
    
    // 按关键词筛选
    let filteredRecords = [...sessionRecords]
    if (keyword) {
      filteredRecords = filteredRecords.filter(r => r.content.includes(keyword))
    }
    
    // 按时间筛选
    if (startTime) {
      filteredRecords = filteredRecords.filter(r => new Date(r.timestamp) >= new Date(startTime))
    }
    
    if (endTime) {
      filteredRecords = filteredRecords.filter(r => new Date(r.timestamp) <= new Date(endTime))
    }
    
    // 按时间排序
    filteredRecords.sort((a, b) => new Date(a.timestamp) - new Date(b.timestamp))
    
    // 分页
    const startIndex = (page - 1) * limit
    const endIndex = startIndex + limit
    const pagedRecords = filteredRecords.slice(startIndex, endIndex)
    
    return {
      code: 200,
      data: {
        total: filteredRecords.length,
        records: pagedRecords
      }
    }
  }
  
  // 否则，返回会话列表
  // 首先过滤聊天记录
  let filteredRecords = [...chatRecords]
  
  // 按用户筛选
  if (user1) {
    const user = mockUsers.find(u => u.id.includes(user1) || u.name.includes(user1))
    if (user) {
      filteredRecords = filteredRecords.filter(r => r.senderId === user.id || r.receiverId === user.id)
    } else {
      filteredRecords = []
    }
  }
  
  if (user2) {
    const user = mockUsers.find(u => u.id.includes(user2) || u.name.includes(user2))
    if (user) {
      filteredRecords = filteredRecords.filter(r => r.senderId === user.id || r.receiverId === user.id)
    } else {
      filteredRecords = []
    }
  }
  
  // 按时间筛选
  if (startTime) {
    filteredRecords = filteredRecords.filter(r => new Date(r.timestamp) >= new Date(startTime))
  }
  
  if (endTime) {
    filteredRecords = filteredRecords.filter(r => new Date(r.timestamp) <= new Date(endTime))
  }
  
  // 按关键词筛选
  if (keyword) {
    filteredRecords = filteredRecords.filter(r => r.content.includes(keyword))
  }
  
  // 按时间排序
  filteredRecords.sort((a, b) => new Date(a.timestamp) - new Date(b.timestamp))
  
  // 将聊天记录按会话分组
  const sessionMap = new Map()
  
  for (const record of filteredRecords) {
    if (!sessionMap.has(record.sessionId)) {
      const session = mockChatSessions.find(s => s.id === record.sessionId)
      if (session) {
        const user1 = mockUsers.find(u => u.id === session.user1Id)
        const user2 = mockUsers.find(u => u.id === session.user2Id)
        
        if (user1 && user2) {
          sessionMap.set(record.sessionId, {
            id: session.id,
            user1,
            user2,
            messages: [],
            startTime: record.timestamp,
            endTime: record.timestamp,
            messageCount: 0
          })
        }
      }
    }
    
    const sessionData = sessionMap.get(record.sessionId)
    if (sessionData) {
      // 更新时间范围
      if (new Date(record.timestamp) < new Date(sessionData.startTime)) {
        sessionData.startTime = record.timestamp
      }
      
      if (new Date(record.timestamp) > new Date(sessionData.endTime)) {
        sessionData.endTime = record.timestamp
      }
      
      sessionData.messages.push(record)
      sessionData.messageCount = sessionData.messages.length
    }
  }
  
  // 将Map转换为数组
  const sessionsList = Array.from(sessionMap.values())
  
  // 按最近活动时间排序
  sessionsList.sort((a, b) => new Date(b.endTime) - new Date(a.endTime))
  
  // 分页
  const startIndex = (page - 1) * limit
  const endIndex = startIndex + limit
  const pagedSessions = sessionsList.slice(startIndex, endIndex)
  
  return {
    code: 200,
    data: {
      total: sessionsList.length,
      sessions: pagedSessions
    }
  }
}

// 获取聊天用户列表
export function getUserList() {
  return {
    code: 200,
    data: mockUsers
  }
}

export default {
  getChatRecords,
  getUserList
} 