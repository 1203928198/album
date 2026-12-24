import Mock from 'mockjs'

const Random = Mock.Random

// 财务记录类型
const financeTypes = ['订单收入', '退款支出', '提现', '充值', '佣金支出', '佣金收入']

// 财务状态
const financeStatus = ['处理中', '已完成', '已失败']

// 生成财务数据列表
const financeList = []
for (let i = 0; i < 100; i++) {
  financeList.push(Mock.mock({
    id: Random.id(),
    no: 'FIN' + Random.date('yyyyMMdd') + Random.string('number', 8),
    userId: Random.id(),
    username: '@cname',
    'type|1': financeTypes,
    amount: '@float(10, 10000, 2, 2)',
    balance: '@float(100, 100000, 2, 2)',
    'status|1': financeStatus,
    remark: '@cparagraph(1)',
    createTime: '@datetime',
    updateTime: '@datetime'
  }))
}

// 获取财务列表
export function getFinanceList(options) {
  const { page = 1, limit = 10, type = '', status = '', keyword = '' } = options.url.split('?')[1].split('&').reduce((obj, item) => {
    const [key, value] = item.split('=')
    obj[key] = value
    return obj
  }, {})

  let filteredList = financeList
  if (type) {
    filteredList = filteredList.filter(item => item.type === decodeURIComponent(type))
  }
  
  if (status) {
    filteredList = filteredList.filter(item => item.status === decodeURIComponent(status))
  }
  
  if (keyword) {
    filteredList = filteredList.filter(item => {
      return item.no.includes(keyword) || item.username.includes(keyword)
    })
  }
  
  const pageList = filteredList.filter((item, index) => index >= (page - 1) * limit && index < page * limit)
  
  // 统计数据
  const income = financeList.filter(item => ['订单收入', '佣金收入', '充值'].includes(item.type)).reduce((sum, item) => sum + item.amount, 0).toFixed(2)
  const expense = financeList.filter(item => ['退款支出', '提现', '佣金支出'].includes(item.type)).reduce((sum, item) => sum + item.amount, 0).toFixed(2)
  const balance = (income - expense).toFixed(2)
  
  return {
    code: 200,
    message: '获取成功',
    data: {
      total: filteredList.length,
      typeOptions: financeTypes,
      statusOptions: financeStatus,
      statistics: {
        income,
        expense,
        balance
      },
      list: pageList
    }
  }
} 