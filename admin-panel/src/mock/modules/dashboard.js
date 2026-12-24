import Mock from 'mockjs'

const Random = Mock.Random

// 获取数据统计
export function getDashboardData(config) {
  // 解析请求参数
  const { dateType, startDate, endDate } = config.query ? parseQueryParams(config.query) : { dateType: 'today' };
  
  // 根据时间类型生成日期范围
  let dates = [];
  let startDay = 0;
  let endDay = 0;
  
  switch(dateType) {
    case 'today':
      dates = [new Date().toISOString().split('T')[0]];
      break;
    case 'yesterday': {
      const yesterday = new Date();
      yesterday.setDate(yesterday.getDate() - 1);
      dates = [yesterday.toISOString().split('T')[0]];
      break;
    }
    case 'last7days':
      startDay = 6;
      endDay = 0;
      break;
    case 'last30days':
      startDay = 29;
      endDay = 0;
      break;
    case 'custom':
      if (startDate && endDate) {
        // 计算自定义日期范围内的所有日期
        const start = new Date(startDate);
        const end = new Date(endDate);
        const dayDiff = Math.floor((end - start) / (24 * 60 * 60 * 1000));
        
        for (let i = 0; i <= dayDiff; i++) {
          const date = new Date(start);
          date.setDate(date.getDate() + i);
          dates.push(date.toISOString().split('T')[0]);
        }
      }
      break;
    default:
      startDay = 6;
      endDay = 0;
  }
  
  // 如果日期数组为空（如default或last7days等），则生成日期范围
  if (dates.length === 0) {
    for (let i = startDay; i >= endDay; i--) {
      const date = new Date();
      date.setDate(date.getDate() - i);
      dates.push(date.toISOString().split('T')[0]);
    }
  }
  
  // 生成每日数据
  const dailyData = dates.map(date => {
    return {
      date,
      orders: Random.integer(20, 100),
      sales: Random.float(1000, 50000, 2, 2),
      users: Random.integer(5, 50),
      newUsers: Random.integer(1, 20),
      visits: Random.integer(50, 300),
      visitCount: Random.integer(80, 500),
      shares: Random.integer(5, 50),
      withdrawAmount: Random.float(500, 10000, 2, 2),
      settledAmount: Random.float(1000, 20000, 2, 2)
    }
  });
  
  // 计算总计数据
  const totalData = dailyData.reduce((total, current) => {
    return {
      totalSales: total.totalSales + current.sales,
      totalOrders: total.totalOrders + current.orders,
      totalUsers: total.totalUsers + current.users,
      totalNewUsers: total.totalNewUsers + current.newUsers,
      totalVisits: total.totalVisits + current.visits,
      totalVisitCount: total.totalVisitCount + current.visitCount,
      totalShares: total.totalShares + current.shares,
      avgOrderValue: total.totalSales / (total.totalOrders || 1),
      totalWithdrawAmount: total.totalWithdrawAmount + current.withdrawAmount,
      totalSettledAmount: total.totalSettledAmount + current.settledAmount
    };
  }, {
    totalSales: 0,
    totalOrders: 0,
    totalUsers: 0,
    totalNewUsers: 0,
    totalVisits: 0,
    totalVisitCount: 0,
    totalShares: 0,
    avgOrderValue: 0,
    totalWithdrawAmount: 0,
    totalSettledAmount: 0
  });
  
  // 商品分类数据
  const categoryData = [
    { name: '电子产品', value: Random.integer(100, 1000) },
    { name: '家居用品', value: Random.integer(100, 1000) },
    { name: '服装服饰', value: Random.integer(100, 1000) },
    { name: '食品饮料', value: Random.integer(100, 1000) },
    { name: '美妆个护', value: Random.integer(100, 1000) },
    { name: '母婴用品', value: Random.integer(100, 1000) }
  ];
  
  // 销售渠道数据
  const channelData = [
    { name: '官网商城', value: Random.integer(30, 45) },
    { name: '移动端', value: Random.integer(25, 40) },
    { name: '第三方平台', value: Random.integer(10, 20) },
    { name: '线下门店', value: Random.integer(5, 15) }
  ];
  
  return {
    code: 200,
    message: '获取成功',
    data: {
      // 统计数字
      statistics: {
        totalSales: totalData.totalSales.toFixed(2), // 总收入
        totalOrders: totalData.totalOrders, // 成交订单数量
        totalUsers: totalData.totalUsers, // 成交人数
        totalNewUsers: totalData.totalNewUsers, // 成交新用户
        totalVisits: totalData.totalVisits, // 访问人数
        totalVisitCount: totalData.totalVisitCount, // 访问次数
        totalShares: totalData.totalShares, // 朋友圈分享数量
        avgOrderValue: totalData.avgOrderValue.toFixed(2), // 客单价平均
        totalWithdrawAmount: totalData.totalWithdrawAmount.toFixed(2), // 提现金额
        totalSettledAmount: totalData.totalSettledAmount.toFixed(2), // 已结算金额
        todaySales: dailyData[dailyData.length - 1]?.sales || 0 // 今日销售额（最后一天）
      },
      // 趋势图数据
      trends: {
        dates,
        dailyData
      },
      // 商品分类数据
      categoryData,
      // 销售渠道数据
      channelData,
      // 热销商品
      hotProducts: Array.from({ length: 5 }, () => ({
        id: Random.id(),
        name: Random.ctitle(5, 10),
        sales: Random.integer(100, 999),
        amount: Random.float(10000, 100000, 2, 2)
      }))
    }
  };
}

// 解析查询参数
function parseQueryParams(query) {
  if (typeof query === 'string') {
    try {
      return JSON.parse(query);
    } catch (e) {
      const params = {};
      query.split('&').forEach(param => {
        const [key, value] = param.split('=');
        params[key] = decodeURIComponent(value);
      });
      return params;
    }
  }
  return query || {};
} 