<template>
  <div class="stats-overview">
    <!-- 时间范围筛选（统一驱动指标卡片与图表刷新） -->
    <el-card shadow="never" class="filter-card">
      <div class="filter-bar">
        <div class="filter-left">
          <el-button-group>
            <el-button
              v-for="t in quickTypes"
              :key="t.value"
              :type="dateType === t.value ? 'primary' : ''"
              @click="onQuick(t.value)"
            >{{ t.label }}</el-button>
            <el-button
              :type="dateType === 'custom' ? 'primary' : ''"
              @click="onCustom"
            >自定义</el-button>
          </el-button-group>
          <el-date-picker
            v-if="showDatePicker"
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            class="date-range-picker"
            @change="onRangeChange"
          />
          <el-button :icon="Refresh" circle plain @click="fetchData" title="刷新" />
        </div>
        <div class="filter-hint">统计范围：{{ rangeText }}</div>
      </div>
    </el-card>

    <div v-loading="loading" element-loading-text="经营数据加载中...">
      <!-- 指标卡片（字段均来自 /admin/statistics/dashboard → statistics） -->
      <section v-for="group in statGroups" :key="group.title" class="stat-section">
        <div class="section-title">{{ group.title }}</div>
        <div class="stat-grid">
          <div
            v-for="card in group.cards"
            :key="card.key"
            class="stat-card"
            :title="card.tip ? `${card.label}：${card.tip}` : card.label"
          >
            <div class="stat-icon" :style="{ backgroundColor: group.color }">
              <el-icon><component :is="card.icon" /></el-icon>
            </div>
            <div class="stat-info">
              <div class="stat-label">{{ card.label }}</div>
              <div class="stat-value">{{ statText(card) }}</div>
            </div>
          </div>
        </div>
      </section>

      <!-- 图表：销售趋势 + 订单状态分布 -->
      <el-row :gutter="20" class="chart-row">
        <el-col :xs="24" :md="14">
          <el-card shadow="never" class="chart-card">
            <template #header>销售趋势（订单数 / 销售额 / 新增用户）</template>
            <div class="chart-body">
              <el-empty
                v-if="trendEmpty"
                description="暂无趋势数据"
                :image-size="70"
              />
              <div v-show="!trendEmpty" ref="trendRef" class="chart-box"></div>
            </div>
          </el-card>
        </el-col>
        <el-col :xs="24" :md="10">
          <el-card shadow="never" class="chart-card">
            <template #header>订单状态分布</template>
            <div class="chart-body">
              <el-empty
                v-if="statusEmpty"
                description="暂无订单状态数据"
                :image-size="70"
              />
              <div v-show="!statusEmpty" ref="statusRef" class="chart-box"></div>
            </div>
          </el-card>
        </el-col>
      </el-row>

      <!-- 订单分布：订单总数 / 待付款 / 待发货 / 已发货 的横向占比 -->
      <el-card shadow="never" class="order-dist-card">
        <template #header>
          <div class="card-header">
            <span>订单分布（按订单总数占比）</span>
            <span class="dist-total">订单总数：{{ formatInt(statistics.orderCount) }}</span>
          </div>
        </template>
        <el-empty
          v-if="orderDistEmpty"
          description="暂无订单数据"
          :image-size="70"
        />
        <div v-else class="dist-list">
          <div v-for="item in orderDistribution" :key="item.key" class="dist-item">
            <div class="dist-label">
              <span class="dist-dot" :style="{ backgroundColor: item.color }"></span>
              <span class="dist-name">{{ item.label }}</span>
            </div>
            <div class="dist-bar">
              <el-progress
                :percentage="item.percent"
                :color="item.color"
                :stroke-width="14"
                :show-text="false"
              />
            </div>
            <div class="dist-value">
              <span class="dist-count">{{ formatInt(item.count) }}</span>
              <span class="dist-percent">{{ formatPercent(item.percent) }}</span>
            </div>
          </div>
        </div>
      </el-card>

      <!-- 热销商品 Top（窗口内真实数据） -->
      <el-card shadow="never" class="hot-card">
        <template #header>
          <div class="card-header">
            <span>热销商品 Top{{ hotProducts.length }}</span>
            <el-button type="primary" link @click="goHotProducts">查看完整榜单 →</el-button>
          </div>
        </template>
        <el-table :data="hotProducts" style="width: 100%">
          <el-table-column label="排名" width="70" align="center">
            <template #default="scope">
              <span
                class="rank-no"
                :class="{
                  'rank-first': scope.$index === 0,
                  'rank-second': scope.$index === 1,
                  'rank-third': scope.$index === 2
                }"
              >{{ scope.$index + 1 }}</span>
            </template>
          </el-table-column>
          <el-table-column label="商品" min-width="220">
            <template #default="scope">
              <div class="product-cell">
                <el-image
                  v-if="scope.row.productImage"
                  :src="scope.row.productImage"
                  fit="cover"
                  class="product-img"
                  :preview-src-list="[scope.row.productImage]"
                  preview-teleported
                />
                <div v-else class="product-img product-img-placeholder">
                  <el-icon><Picture /></el-icon>
                </div>
                <span class="product-name">{{ scope.row.productName || '-' }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="规格" min-width="140">
            <template #default="scope">{{ scope.row.productSpec || '-' }}</template>
          </el-table-column>
          <el-table-column label="销量(件)" width="110" align="right">
            <template #default="scope">{{ formatInt(scope.row.salesQuantity) }}</template>
          </el-table-column>
          <el-table-column label="销售额" width="140" align="right">
            <template #default="scope">{{ formatMoney(scope.row.salesAmount) }}</template>
          </el-table-column>
          <el-table-column label="订单数" width="110" align="right">
            <template #default="scope">{{ formatInt(scope.row.orderCount) }}</template>
          </el-table-column>
        </el-table>
      </el-card>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { Refresh, Picture } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { getDashboardData } from '@/api'
import { useDateRange } from './useDateRange'

const router = useRouter()

// ==================== 时间筛选 ====================
const {
  quickTypes,
  dateType,
  showDatePicker,
  dateRange,
  selectQuick,
  openCustomPicker,
  applyCustomRange,
  buildParams
} = useDateRange('today')

const loading = ref(false)
const dashboardData = ref({
  statistics: {},
  trends: { dates: [], dailyData: [] },
  hotProducts: []
})

// 后端返回的实际统计窗口（yyyy-MM-dd），用于范围文案
const respRange = ref(null)

const statistics = computed(() => dashboardData.value.statistics || {})
const trends = computed(() => dashboardData.value.trends || { dates: [], dailyData: [] })
const hotProducts = computed(() => {
  const list = dashboardData.value.hotProducts || (statistics.value.hotProducts) || []
  return Array.isArray(list) ? list : []
})

const onQuick = (type) => {
  selectQuick(type)
  fetchData()
}

const onCustom = () => {
  openCustomPicker()
}

const onRangeChange = (val) => {
  if (applyCustomRange(val)) {
    fetchData()
  }
}

const rangeText = computed(() => {
  if (respRange.value && respRange.value.startDate && respRange.value.endDate) {
    return `${respRange.value.startDate} ~ ${respRange.value.endDate}`
  }
  const labelMap = { today: '今日', yesterday: '昨日', last7days: '近7日', last30days: '近30日' }
  if (dateType.value === 'custom' && dateRange.value && dateRange.value.length === 2) {
    return `${dateRange.value[0]} ~ ${dateRange.value[1]}`
  }
  return labelMap[dateType.value] || dateType.value
})

// ==================== 指标卡片 ====================
const statGroups = [
  {
    title: '销售与成交',
    color: '#409eff',
    cards: [
      { key: 'salesAmount', label: '销售额(元)', kind: 'money', icon: 'Money' },
      { key: 'dealOrderCount', label: '成交订单数', kind: 'int', icon: 'ShoppingCart' },
      { key: 'dealUserCount', label: '成交人数', kind: 'int', icon: 'User' },
      { key: 'newDealUserCount', label: '成交新用户', kind: 'int', icon: 'UserFilled' },
      { key: 'newRegisterUserCount', label: '新增注册用户', kind: 'int', icon: 'CirclePlus' },
      { key: 'avgOrderValue', label: '客单价(元)', kind: 'money', icon: 'Coin' }
    ]
  },
  {
    title: '订单与商品',
    color: '#e6a23c',
    cards: [
      { key: 'orderCount', label: '订单数', kind: 'int', icon: 'Tickets' },
      { key: 'pendingPayCount', label: '待付款', kind: 'int', icon: 'Timer' },
      { key: 'pendingShipCount', label: '待发货', kind: 'int', icon: 'Box' },
      {
        key: 'shippedCount',
        label: '已发货(含已完成)',
        kind: 'int',
        icon: 'Van',
        tip: '待收货(2) ∪ 已完成(3) ∪ 已有发货时间，与卖家端口径一致；已排除待付款/已取消/交易关闭/超时取消'
      },
      { key: 'productSalesQuantity', label: '商品销量(件)', kind: 'int', icon: 'Goods' }
    ]
  },
  {
    title: '资金概况',
    color: '#67c23a',
    cards: [
      {
        key: 'withdrawAmount',
        label: '提现金额(元)',
        kind: 'money',
        icon: 'Download',
        tip: '窗口内 withdraw_record 打款中(4)/打款完成(5) 的金额（按打款完成时间归窗口，不读 transaction_record）'
      },
      // 甲方口径的“已结算金额”= 已结算待打款（快照）——主位保留此卡
      {
        key: 'settledPendingAmount',
        label: '已结算待打款(元)',
        kind: 'money',
        icon: 'Wallet',
        tip: '自营账户快照：wallet_account 余额 + 提现中冻结，当前快照，不随时间窗变化'
      },
      {
        key: 'commissionPendingAmount',
        label: '佣金账户待打款(元)',
        kind: 'money',
        icon: 'Wallet',
        tip: 'commission_account 可提现余额 + 冻结（当前快照）；是否与上一张卡合并为“已结算待打款”待甲方确认'
      },
      // 窗口入账流水，与上面的快照口径不同，故改名以示区分（避免页面上两个“已结算”互相矛盾）
      {
        key: 'settledAmount',
        label: '已结算入账(窗口)',
        kind: 'money',
        icon: 'CircleCheck',
        tip: '窗口内商品结算金额(payment_order 结算) + 佣金(commission_record 已结算/已提现)，不含提现；与“已结算待打款”快照口径不同，勿混用'
      },
      {
        key: 'fundInAmount',
        label: '资金流入/充值(元)',
        kind: 'money',
        icon: 'Upload',
        tip: '窗口内充值成功金额（recharge_record.status=3 支付成功，按支付时间归窗口）'
      },
      {
        key: 'goodsIncomeAmount',
        label: '商品销售收入(元)',
        kind: 'money',
        icon: 'ShoppingCart',
        tip: '窗口内 payment_order 支付成功(pay_status=3)实付金额，是“资金加”的组成部分'
      },
      { key: 'fundOutAmount', label: '资金流出/退款(元)', kind: 'money', icon: 'Download', tip: '窗口内订单退款成功金额（refund_order.refund_status=3）' },
      {
        key: 'fundIncreaseAmount',
        label: '资金加(元)',
        kind: 'money',
        icon: 'Top',
        tip: '＝ 充值 + 佣金 + 商品销售收入（账户级流入合计：余额支付的订单其资金已在充值口径计入）'
      },
      { key: 'fundDecreaseAmount', label: '资金减(元)', kind: 'money', icon: 'Bottom', tip: '＝ 提现 + 退款' },
      { key: 'fundAdjust', label: '资金加减(元)', kind: 'money', icon: 'Switch', tip: '＝ 资金加 − 资金减' },
      { key: 'commissionAmount', label: '佣金(元)', kind: 'money', icon: 'Coin', tip: '窗口内 commission_record 已结算(1)/已提现(2) 的佣金金额' },
      { key: 'profitAmount', label: '利润(元)', kind: 'money', icon: 'TrendCharts', tip: '商品成交额 − 拿货价成本（成本＝明细数量 × sys_product.price1_num）' }
    ]
  },
  {
    title: '流量·分享·售后',
    color: '#8e44ad',
    cards: [
      { key: 'visitUserCount', label: '访问人数(UV)', kind: 'int', icon: 'View' },
      { key: 'visitCount', label: '访问次数(PV)', kind: 'int', icon: 'Monitor' },
      { key: 'productViewerCount', label: '看货人数', kind: 'int', icon: 'ShoppingBag' },
      { key: 'shareUserCount', label: '分享人数', kind: 'int', icon: 'Share' },
      { key: 'shareCount', label: '分享次数', kind: 'int', icon: 'Share' },
      { key: 'momentsShareCount', label: '朋友圈分享次数', kind: 'int', icon: 'ChatLineSquare' },
      { key: 'wechatShareCount', label: '微信分享次数', kind: 'int', icon: 'ChatDotRound' },
      { key: 'complaintCount', label: '售后投诉数', kind: 'int', icon: 'Warning' }
    ]
  }
]

// 后端某字段缺失/为空时回退为 0 或 "-"
const statValue = (key) => {
  const v = statistics.value[key]
  return v === undefined || v === null || v === '' ? null : v
}

const statText = (card) => {
  const v = statValue(card.key)
  if (card.kind === 'money') return formatMoney(v)
  return v === null ? '0' : formatInt(v)
}

const formatMoney = (value) => {
  if (value === undefined || value === null || value === '') return '¥0.00'
  const num = Number(value)
  if (Number.isNaN(num)) return '¥0.00'
  return '¥' + num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

const formatInt = (value) => {
  if (value === undefined || value === null || value === '') return '0'
  const num = Number(value)
  if (Number.isNaN(num)) return '0'
  return num.toLocaleString('zh-CN')
}

const formatPercent = (value) => {
  const num = Number(value)
  if (Number.isNaN(num)) return '0.0%'
  return num.toFixed(1) + '%'
}

// ==================== 订单分布（占比） ====================
// 分母统一取 orderCount（订单总数）；orderCount 为 0/空时占比一律按 0 处理，避免 NaN
const ORDER_DIST_META = [
  { key: 'orderCount', label: '订单总数', color: '#909399' },
  { key: 'pendingPayCount', label: '待付款', color: '#e6a23c' },
  { key: 'pendingShipCount', label: '待发货', color: '#409eff' },
  { key: 'shippedCount', label: '已发货(含已完成)', color: '#19a2f1' }
]

const toSafeNumber = (value) => {
  if (value === undefined || value === null || value === '') return 0
  const num = Number(value)
  return Number.isNaN(num) ? 0 : num
}

const orderDistribution = computed(() => {
  const total = toSafeNumber(statistics.value.orderCount)
  return ORDER_DIST_META.map((meta) => {
    const count = toSafeNumber(statistics.value[meta.key])
    // 占比超过 100%（数据口径差异）时按 100% 显示，进度条不溢出
    const percent = total > 0 ? Math.min(100, (count / total) * 100) : 0
    return { ...meta, count, percent }
  })
})

const orderDistEmpty = computed(() => orderDistribution.value.every((item) => item.count === 0))

const goHotProducts = () => {
  router.push('/dashboard/hot-products')
}

// ==================== 订单状态分布 ====================
const ORDER_STATUS_META = [
  { code: 0, label: '待付款', color: '#e6a23c' },
  { code: 1, label: '待发货', color: '#409eff' },
  { code: 2, label: '待收货', color: '#19a2f1' },
  { code: 3, label: '已完成', color: '#67c23a' },
  { code: 4, label: '已取消', color: '#909399' },
  { code: 5, label: '退款申请中', color: '#f39c12' },
  { code: 6, label: '退款中', color: '#f39c12' },
  { code: 7, label: '已退款', color: '#67c23a' },
  { code: 8, label: '退货申请中', color: '#f39c12' },
  { code: 9, label: '退货中', color: '#f39c12' },
  { code: 10, label: '退货退款中', color: '#f39c12' },
  { code: 11, label: '退货完成', color: '#67c23a' },
  { code: 12, label: '平台介入中', color: '#f56c6c' },
  { code: 13, label: '平台判决中', color: '#f56c6c' },
  { code: 14, label: '平台判决完成', color: '#f56c6c' },
  { code: 15, label: '交易关闭', color: '#909399' },
  { code: 16, label: '超时取消', color: '#909399' },
  { code: 17, label: '部分退款', color: '#e6a23c' }
]

const statusChartData = computed(() => {
  const counts = statistics.value.orderStatusCounts || {}
  const list = []
  ORDER_STATUS_META.forEach((meta) => {
    const v = counts[meta.code] ?? counts[String(meta.code)]
    if (v !== undefined && v !== null && Number(v) > 0) {
      list.push({ name: meta.label, value: Number(v), color: meta.color })
    }
  })
  // 未知状态码也展示
  Object.keys(counts).forEach((code) => {
    const numCode = Number(code)
    if (!ORDER_STATUS_META.some((m) => m.code === numCode) && Number(counts[code]) > 0) {
      list.push({ name: `状态${code}`, value: Number(counts[code]), color: '#c0c4cc' })
    }
  })
  return list.sort((a, b) => b.value - a.value)
})

const statusEmpty = computed(() => statusChartData.value.length === 0)

// ==================== 图表 ====================
const trendRef = ref(null)
const statusRef = ref(null)
let trendChart = null
let statusChart = null

const trendEmpty = computed(() => {
  const dates = trends.value.dates || []
  return dates.length === 0
})

const renderTrendChart = () => {
  if (trendEmpty.value || !trendRef.value) {
    if (trendChart) { trendChart.dispose(); trendChart = null }
    return
  }
  if (trendChart) trendChart.dispose()
  trendChart = echarts.init(trendRef.value)

  const dates = trends.value.dates || []
  const dailyData = trends.value.dailyData || []

  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['订单数', '销售额', '新增用户'] },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'category', data: dates },
    yAxis: [
      { type: 'value', name: '订单/用户', splitLine: { lineStyle: { type: 'dashed' } } },
      { type: 'value', name: '销售额(元)', axisLabel: { formatter: '{value}' }, splitLine: { show: false } }
    ],
    series: [
      {
        name: '订单数',
        type: 'bar',
        barMaxWidth: 24,
        itemStyle: { color: '#409eff', borderRadius: [3, 3, 0, 0] },
        data: dailyData.map((d) => (d.orders === undefined ? 0 : Number(d.orders)))
      },
      {
        name: '销售额',
        type: 'line',
        yAxisIndex: 1,
        smooth: true,
        itemStyle: { color: '#67c23a' },
        data: dailyData.map((d) => (d.sales === undefined ? 0 : Number(d.sales)))
      },
      {
        name: '新增用户',
        type: 'line',
        smooth: true,
        itemStyle: { color: '#e6a23c' },
        data: dailyData.map((d) => (d.users === undefined ? 0 : Number(d.users)))
      }
    ]
  })
}

const renderStatusChart = () => {
  if (statusEmpty.value || !statusRef.value) {
    if (statusChart) { statusChart.dispose(); statusChart = null }
    return
  }
  if (statusChart) statusChart.dispose()
  statusChart = echarts.init(statusRef.value)

  const data = statusChartData.value
  statusChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    legend: {
      orient: 'vertical',
      right: 0,
      top: 'middle',
      type: 'scroll',
      itemWidth: 10,
      itemHeight: 10,
      textStyle: { fontSize: 12 }
    },
    color: data.map((d) => d.color),
    series: [
      {
        name: '订单状态',
        type: 'pie',
        radius: ['45%', '68%'],
        center: ['35%', '50%'],
        avoidLabelOverlap: true,
        itemStyle: { borderRadius: 4, borderColor: '#fff', borderWidth: 1 },
        label: { show: false },
        emphasis: {
          label: { show: true, fontSize: 13, fontWeight: 'bold', formatter: '{b}\n{c}' }
        },
        data: data.map((d) => ({ name: d.name, value: d.value }))
      }
    ]
  })
}

const renderCharts = () => {
  nextTick(() => {
    renderTrendChart()
    renderStatusChart()
  })
}

const handleResize = () => {
  trendChart && trendChart.resize()
  statusChart && statusChart.resize()
}

// ==================== 数据加载 ====================
const fetchData = async () => {
  loading.value = true
  try {
    const res = await getDashboardData(buildParams())
    const body = res && res.data
    if (!body || body.code !== 200 || !body.data) {
      throw new Error((body && body.message) || '数据格式异常')
    }
    dashboardData.value = body.data
    respRange.value = {
      startDate: body.data.startDate,
      endDate: body.data.endDate
    }
  } catch (err) {
    console.error('获取经营概览失败:', err)
    // 出错不白屏：清空数据并提示
    dashboardData.value = { statistics: {}, trends: { dates: [], dailyData: [] }, hotProducts: [] }
    respRange.value = null
    ElMessage.error('获取经营统计失败：' + (err && err.message ? err.message : '网络异常'))
  } finally {
    loading.value = false
    renderCharts()
  }
}

onMounted(() => {
  fetchData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  if (trendChart) { trendChart.dispose(); trendChart = null }
  if (statusChart) { statusChart.dispose(); statusChart = null }
})
</script>

<style lang="scss" scoped>
.stats-overview {
  .filter-card {
    margin-bottom: 16px;

    .filter-bar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      flex-wrap: wrap;
      gap: 10px;

      .filter-left {
        display: flex;
        align-items: center;
        gap: 12px;
        flex-wrap: wrap;

        .date-range-picker {
          width: 260px;
        }
      }

      .filter-hint {
        color: #909399;
        font-size: 13px;
      }
    }
  }

  .stat-section {
    margin-bottom: 16px;
    .section-title {
      font-size: 15px;
      font-weight: 600;
      color: #303133;
      padding: 0 2px 10px;
      border-left: 3px solid #409eff;
      padding-left: 10px;
      margin-bottom: 12px;
    }

    .stat-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
      gap: 14px;
    }

    .stat-card {
      background: #fff;
      border-radius: 8px;
      padding: 16px;
      display: flex;
      align-items: center;
      box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);

      .stat-icon {
        width: 46px;
        height: 46px;
        border-radius: 10px;
        display: flex;
        justify-content: center;
        align-items: center;
        margin-right: 12px;
        flex-shrink: 0;

        .el-icon {
          font-size: 24px;
          color: #fff;
        }
      }

      .stat-info {
        min-width: 0;

        .stat-label {
          font-size: 13px;
          color: #909399;
          margin-bottom: 4px;
          white-space: nowrap;
          overflow: hidden;
          text-overflow: ellipsis;
        }

        .stat-value {
          font-size: 20px;
          font-weight: 700;
          color: #303133;
          white-space: nowrap;
          overflow: hidden;
          text-overflow: ellipsis;
        }
      }
    }
  }

  .chart-row {
    margin-bottom: 16px;

    .chart-card {
      margin-bottom: 16px;

      :deep(.chart-body) {
        position: relative;
        height: 320px;

        .el-empty {
          height: 100%;
        }
      }

      .chart-box {
        width: 100%;
        height: 100%;
      }
    }
  }

  .order-dist-card {
    margin-bottom: 16px;

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      flex-wrap: wrap;
      gap: 8px;

      .dist-total {
        color: #909399;
        font-size: 13px;
        font-weight: 400;
      }
    }

    .dist-list {
      display: flex;
      flex-direction: column;
      gap: 14px;
    }

    .dist-item {
      display: flex;
      align-items: center;
      gap: 12px;

      .dist-label {
        width: 130px;
        flex-shrink: 0;
        display: flex;
        align-items: center;
        gap: 6px;
        color: #606266;
        font-size: 13px;

        .dist-dot {
          width: 8px;
          height: 8px;
          border-radius: 2px;
          flex-shrink: 0;
        }

        .dist-name {
          overflow: hidden;
          text-overflow: ellipsis;
          white-space: nowrap;
        }
      }

      .dist-bar {
        flex: 1;
        min-width: 0;

        :deep(.el-progress-bar__outer) {
          background-color: #f5f7fa;
        }
      }

      .dist-value {
        width: 140px;
        flex-shrink: 0;
        display: flex;
        justify-content: flex-end;
        align-items: baseline;
        gap: 8px;

        .dist-count {
          font-size: 14px;
          font-weight: 600;
          color: #303133;
        }

        .dist-percent {
          font-size: 13px;
          color: #909399;
          min-width: 52px;
          text-align: right;
        }
      }
    }
  }

  .hot-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .product-cell {
      display: flex;
      align-items: center;
      gap: 10px;

      .product-img {
        width: 44px;
        height: 44px;
        border-radius: 6px;
        flex-shrink: 0;
        display: inline-flex;
      }

      .product-img-placeholder {
        background: #f5f7fa;
        justify-content: center;
        align-items: center;
        color: #c0c4cc;
        font-size: 20px;
      }

      .product-name {
        color: #303133;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
      }
    }

    .rank-no {
      display: inline-block;
      width: 22px;
      height: 22px;
      line-height: 22px;
      border-radius: 50%;
      background: #f0f2f5;
      color: #606266;
      font-weight: 600;
      text-align: center;

      &.rank-first {
        background: #f56c6c;
        color: #fff;
      }

      &.rank-second {
        background: #e6a23c;
        color: #fff;
      }

      &.rank-third {
        background: #67c23a;
        color: #fff;
      }
    }
  }
}
</style>
