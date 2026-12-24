<template>
  <div class="payment-info-container">
    <!-- 页头汇总卡 -->
    <el-row :gutter="16" class="stat-row">
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-value stat-total">{{ statistics.totalCount }}</div>
          <div class="stat-label">支付笔数</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-value stat-success">{{ formatMoneyText(statistics.successAmount) }}</div>
          <div class="stat-label">成功金额</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-value stat-fail">{{ statistics.failCount }}</div>
          <div class="stat-label">失败笔数</div>
        </div>
      </el-col>
      <el-col :span="6">
        <div class="stat-card">
          <div class="stat-value stat-refund">{{ formatMoneyText(statistics.refundAmount) }}</div>
          <div class="stat-label">退款金额</div>
        </div>
      </el-col>
    </el-row>

    <!-- 筛选区 -->
    <el-card shadow="never" class="filter-card">
      <el-form :model="searchForm" inline class="search-form">
        <el-form-item label="关键字">
          <el-input
            v-model="searchForm.keyword"
            placeholder="订单号/支付单号/渠道交易号/用户昵称"
            clearable
            style="width: 230px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="支付状态">
          <el-select
            v-model="searchForm.payStatus"
            placeholder="全部状态"
            clearable
            style="width: 130px"
          >
            <el-option
              v-for="opt in payStatusOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="支付方式">
          <el-select
            v-model="searchForm.payMethod"
            placeholder="全部渠道"
            clearable
            style="width: 150px"
          >
            <el-option
              v-for="opt in payMethodOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="时间快捷">
          <el-select
            v-model="searchForm.dateType"
            placeholder="全部时间"
            clearable
            style="width: 110px"
          >
            <el-option
              v-for="opt in dateQuickOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="searchForm.dateType === 'custom'" label="自定义日期">
          <el-date-picker
            v-model="searchForm.dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            style="width: 250px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 数据表格 -->
    <el-card shadow="never" class="table-card">
      <el-table
        :data="tableData"
        v-loading="loading"
        border
        stripe
      >
        <el-table-column prop="paymentId" label="支付ID" width="90" />
        <el-table-column prop="payOrderNo" label="支付单号" min-width="150" show-overflow-tooltip :formatter="formatCell" />
        <el-table-column prop="orderNo" label="订单号" min-width="140" show-overflow-tooltip :formatter="formatCell" />
        <el-table-column label="用户" min-width="130">
          <template #default="{ row }">
            <div>{{ row.userNickname || '-' }}</div>
            <div class="sub-text">ID: {{ isBlank(row.userId) ? '-' : row.userId }}</div>
          </template>
        </el-table-column>
        <el-table-column label="支付方式" width="110">
          <template #default="{ row }">
            <span>{{ formatPayMethod(row.payMethod) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="110" align="right">
          <template #default="{ row }">
            <span class="amount-text">{{ formatMoney(row.paymentAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="channelTradeNo" label="渠道交易号" min-width="150" show-overflow-tooltip :formatter="formatCell" />
        <el-table-column label="支付状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="payStatusTagType(row.payStatus)" size="small">
              {{ row.payStatusLabel || payStatusText(row.payStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="支付时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.payTime) }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="退款状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag
              v-if="!isBlank(row.refundStatus)"
              :type="refundStatusTagType(row.refundStatus)"
              size="small"
            >
              {{ row.refundStatusLabel || refundStatusText(row.refundStatus) }}
            </el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ row }">
            <el-button type="primary" link @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrapper">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="支付信息详情" size="820px">
      <div class="detail-body" v-loading="detailLoading">
        <template v-if="currentDetail">
          <h4 class="section-title">支付单信息</h4>
          <el-descriptions :column="2" border size="small" class="detail-descriptions">
            <el-descriptions-item v-for="item in paymentFieldGroups" :key="item.label" :label="item.label">
              <pre v-if="item.multiline" class="params-pre">{{ item.value }}</pre>
              <span v-else class="desc-value">{{ item.value }}</span>
            </el-descriptions-item>
          </el-descriptions>

          <h4 class="section-title">关联订单</h4>
          <template v-if="currentDetail.orderInfo">
            <el-descriptions :column="2" border size="small" class="detail-descriptions">
              <el-descriptions-item v-for="item in orderFieldGroups" :key="item.label" :label="item.label">
                <span class="desc-value">{{ item.value }}</span>
              </el-descriptions-item>
            </el-descriptions>
          </template>
          <el-empty v-else description="无关联订单信息" :image-size="70" />

          <h4 class="section-title">退款记录</h4>
          <template v-if="detailRefunds.length > 0">
            <div class="refund-table-wrap">
              <el-table :data="detailRefunds" border stripe size="small">
                <el-table-column prop="refundNo" label="退款单号" min-width="150" show-overflow-tooltip :formatter="formatCell" />
                <el-table-column label="退款类型" width="90">
                  <template #default="{ row }">{{ refundTypeText(row.refundType) }}</template>
                </el-table-column>
                <el-table-column label="退款状态" width="105" align="center">
                  <template #default="{ row }">
                    <el-tag :type="refundStatusTagType(row.refundStatus)" size="small">
                      {{ row.refundStatusLabel || refundStatusText(row.refundStatus) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="退款金额" width="110" align="right">
                  <template #default="{ row }">
                    <span class="amount-text">{{ formatMoney(row.refundAmount) }}</span>
                  </template>
                </el-table-column>
                <el-table-column prop="refundReason" label="退款原因" min-width="140" show-overflow-tooltip :formatter="formatCell" />
                <el-table-column prop="description" label="退款说明" min-width="120" show-overflow-tooltip :formatter="formatCell" />
                <el-table-column prop="thirdRefundNo" label="第三方退款流水号" min-width="170" show-overflow-tooltip :formatter="formatCell" />
                <el-table-column label="退款时间" width="160">
                  <template #default="{ row }">{{ formatDateTime(row.refundTime) }}</template>
                </el-table-column>
                <el-table-column prop="auditRemark" label="审核备注" min-width="120" show-overflow-tooltip :formatter="formatCell" />
                <el-table-column label="操作人ID" width="95">
                  <template #default="{ row }">{{ fmt(row.operatorId) }}</template>
                </el-table-column>
                <el-table-column label="创建时间" width="160">
                  <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
                </el-table-column>
              </el-table>
            </div>
          </template>
          <el-empty v-else description="暂无退款记录" :image-size="70" />
        </template>
        <el-empty v-else-if="!detailLoading" description="暂无详情数据" :image-size="80" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage } from 'element-plus'
import {
  getPaymentInfoList,
  getPaymentInfoStats,
  getPaymentInfoDetail
} from '@/api'

/* ---------------- 常量：状态文案/选项（与后端 PaymentStatus、需求文档一致） ---------------- */
const PAY_STATUS_TEXT = { 1: '待支付', 2: '支付中', 3: '支付成功', 4: '支付失败', 5: '已关闭', 6: '已退款', 7: '退款失败' }
const PAY_STATUS_TAG = { 1: 'warning', 2: 'primary', 3: 'success', 4: 'danger', 5: 'info', 6: 'warning', 7: 'danger' }
const REFUND_STATUS_TEXT = { 1: '申请中', 2: '退款中', 3: '退款成功', 4: '退款失败', 5: '已关闭' }
const REFUND_STATUS_TAG = { 1: 'warning', 2: 'primary', 3: 'success', 4: 'danger', 5: 'info' }
const ORDER_STATUS_TEXT = { 0: '待付款', 1: '待发货', 2: '待收货', 3: '已完成', 4: '已取消', 5: '退款中', 6: '已退款' }
const ORDER_PAY_STATUS_TEXT = { 0: '未支付', 1: '已支付', 2: '部分退款', 3: '全额退款' }
const ORDER_TYPE_TEXT = { 1: '商品订单', 2: '会员订单', 3: '代理商订单' }
const REFUND_TYPE_TEXT = { 1: '仅退款', 2: '退货退款' }
const PAY_METHOD_MAP = {
  DOUGONG: '汇付支付',
  PLATFORM_WECHAT: '平台微信',
  WECHAT_MP: '微信支付',
  WECHAT_VIRTUAL_PAY: '微信虚拟支付',
  WECHAT: '微信支付',
  ALIPAY_MP: '支付宝',
  ALIPAY: '支付宝',
  BALANCE: '余额支付',
  OFFLINE: '线下支付',
  '0': '余额支付',
  '1': '微信支付',
  '2': '支付宝',
  '3': '汇付支付',
  '4': '线下支付'
}
const PAY_TYPE_MAP = { WECHAT: '微信支付', ALIPAY: '支付宝支付', UNIONPAY: '银联', DCEP: '数字人民币', DOUYIN: '抖音支付' }

const payStatusOptions = [
  { label: '待支付', value: 1 },
  { label: '支付中', value: 2 },
  { label: '支付成功', value: 3 },
  { label: '支付失败', value: 4 },
  { label: '已关闭', value: 5 },
  { label: '已退款', value: 6 },
  { label: '退款失败', value: 7 }
]
const payMethodOptions = [
  { label: '汇付支付', value: 'DOUGONG' },
  { label: '平台微信', value: 'PLATFORM_WECHAT' },
  { label: '微信支付（直连）', value: 'WECHAT_MP' },
  { label: '微信虚拟支付', value: 'WECHAT_VIRTUAL_PAY' },
  { label: '余额支付', value: 'BALANCE' },
  { label: '线下支付', value: 'OFFLINE' }
]
const dateQuickOptions = [
  { label: '全部时间', value: '' },
  { label: '今日', value: 'today' },
  { label: '昨日', value: 'yesterday' },
  { label: '近7日', value: 'last7days' },
  { label: '近30日', value: 'last30days' },
  { label: '自定义', value: 'custom' }
]

/* ---------------- 格式化/工具函数 ---------------- */
const isBlank = (v) => v === null || v === undefined || v === ''
const fmt = (v) => (isBlank(v) ? '-' : v)

// el-table-column formatter：空值显示 '-'
const formatCell = (row, column, cellValue) => fmt(cellValue)

const formatMoney = (v) => {
  if (isBlank(v)) return '-'
  const n = Number(v)
  return Number.isFinite(n) ? '¥' + n.toFixed(2) : '-'
}
// 汇总卡金额：空值按 0 显示
const formatMoneyText = (v) => {
  const n = isBlank(v) ? 0 : Number(v)
  return '¥' + (Number.isFinite(n) ? n.toFixed(2) : '0.00')
}

const formatDateTime = (dateTime) => {
  if (!dateTime) return '-'
  // 兼容数组格式 [year, month, day, hour, minute, second]
  if (Array.isArray(dateTime)) {
    const [y, m, d, h = 0, mi = 0, s = 0] = dateTime
    return `${y}-${String(m).padStart(2, '0')}-${String(d).padStart(2, '0')} ${String(h).padStart(2, '0')}:${String(mi).padStart(2, '0')}:${String(s).padStart(2, '0')}`
  }
  const date = new Date(dateTime)
  if (isNaN(date.getTime())) return dateTime
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  const h = String(date.getHours()).padStart(2, '0')
  const mi = String(date.getMinutes()).padStart(2, '0')
  const s = String(date.getSeconds()).padStart(2, '0')
  return `${y}-${m}-${d} ${h}:${mi}:${s}`
}

const payStatusText = (code) => {
  if (isBlank(code)) return '-'
  return PAY_STATUS_TEXT[code] || ('未知(' + code + ')')
}
const payStatusTagType = (code) => (isBlank(code) ? 'info' : (PAY_STATUS_TAG[code] || 'info'))
const refundStatusText = (code) => {
  if (isBlank(code)) return '-'
  return REFUND_STATUS_TEXT[code] || ('未知(' + code + ')')
}
const refundStatusTagType = (code) => (isBlank(code) ? 'info' : (REFUND_STATUS_TAG[code] || 'info'))
const refundTypeText = (type) => (isBlank(type) ? '-' : (REFUND_TYPE_TEXT[type] || ('未知(' + type + ')')))
const formatPayMethod = (payMethod) => {
  if (isBlank(payMethod)) return '-'
  const key = String(payMethod).toUpperCase()
  return PAY_METHOD_MAP[key] || payMethod
}
const formatPayType = (payType) => {
  if (isBlank(payType)) return '-'
  const key = String(payType).toUpperCase()
  return PAY_TYPE_MAP[key] || payType
}
const orderStatusText = (code) => {
  if (isBlank(code)) return '-'
  return ORDER_STATUS_TEXT[code] || ('未知(' + code + ')')
}
const orderPayStatusText = (code) => {
  if (isBlank(code)) return '-'
  return ORDER_PAY_STATUS_TEXT[code] || ('未知(' + code + ')')
}
const orderTypeText = (type) => {
  if (isBlank(type)) return '-'
  return ORDER_TYPE_TEXT[type] || ('未知(' + type + ')')
}

/* ---------------- 页面状态 ---------------- */
const loading = ref(false)
const tableData = ref([])
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)

const searchForm = reactive({
  keyword: '',
  payStatus: null,
  payMethod: '',
  dateType: '',
  dateRange: null
})

const statistics = reactive({
  totalCount: 0,
  successAmount: 0,
  failCount: 0,
  refundAmount: 0
})

// 详情抽屉
const detailVisible = ref(false)
const detailLoading = ref(false)
const currentDetail = ref(null)

/* ---------------- 筛选参数 ---------------- */
const buildFilterParams = () => {
  const params = {}
  const keyword = (searchForm.keyword || '').trim()
  if (keyword) params.keyword = keyword
  if (!isBlank(searchForm.payStatus)) params.payStatus = searchForm.payStatus
  if (searchForm.payMethod) params.payMethod = searchForm.payMethod
  if (searchForm.dateType === 'custom') {
    params.dateType = 'custom'
    if (Array.isArray(searchForm.dateRange) && searchForm.dateRange.length === 2) {
      params.startDate = searchForm.dateRange[0]
      params.endDate = searchForm.dateRange[1]
    }
  } else if (searchForm.dateType) {
    params.dateType = searchForm.dateType
  }
  return params
}

/* ---------------- 数据加载 ---------------- */
const fetchList = async () => {
  loading.value = true
  try {
    const params = Object.assign(buildFilterParams(), {
      page: currentPage.value,
      size: pageSize.value
    })
    const res = await getPaymentInfoList(params)
    if (res.data.code === 200) {
      const data = res.data.data || {}
      tableData.value = data.items || data.list || []
      total.value = Number(data.total) || 0
    } else {
      ElMessage.error(res.data.message || '获取支付信息列表失败')
    }
  } catch (error) {
    console.error('获取支付信息列表失败:', error)
    ElMessage.error('获取支付信息列表失败')
  } finally {
    loading.value = false
  }
}

const fetchStats = async () => {
  try {
    const res = await getPaymentInfoStats(buildFilterParams())
    if (res.data.code === 200 && res.data.data) {
      const s = res.data.data
      statistics.totalCount = Number(s.totalCount) || 0
      statistics.successAmount = isBlank(s.successAmount) ? 0 : Number(s.successAmount)
      statistics.failCount = Number(s.failCount) || 0
      statistics.refundAmount = isBlank(s.refundAmount) ? 0 : Number(s.refundAmount)
    }
  } catch (error) {
    console.error('获取支付信息汇总失败:', error)
  }
}

const openDetail = async (row) => {
  const paymentId = row && row.paymentId
  if (isBlank(paymentId)) return
  detailVisible.value = true
  detailLoading.value = true
  currentDetail.value = null
  try {
    const res = await getPaymentInfoDetail(paymentId)
    if (res.data.code === 200) {
      currentDetail.value = res.data.data || null
    } else {
      ElMessage.error(res.data.message || '获取支付信息详情失败')
    }
  } catch (error) {
    console.error('获取支付信息详情失败:', error)
    ElMessage.error('获取支付信息详情失败')
  } finally {
    detailLoading.value = false
  }
}

/* ---------------- 详情展示分组 ---------------- */
const paymentFieldGroups = computed(() => {
  const po = (currentDetail.value && currentDetail.value.paymentOrder) || {}
  const g = (label, value, multiline = false) => ({ label, value, multiline })
  return [
    g('支付ID', fmt(po.id)),
    g('支付订单号', fmt(po.payOrderNo)),
    g('业务订单号', fmt(po.bizOrderNo)),
    g('付款用户ID', fmt(po.userId)),
    g('收款商户ID', fmt(po.merchantId)),
    g('商户号', fmt(po.merchantNo)),
    g('支付渠道', fmt(formatPayMethod(po.payMethod))),
    g('实际支付方式', fmt(formatPayType(po.payType))),
    g('支付场景', fmt(po.payScene)),
    g('支付状态', payStatusText(po.payStatus)),
    g('支付金额', formatMoney(po.paymentAmount)),
    g('实际支付金额', formatMoney(po.actualAmount)),
    g('消费者实付金额', formatMoney(po.payAmt)),
    g('结算金额', formatMoney(po.settlementAmt)),
    g('手续费', formatMoney(po.feeAmount)),
    g('借贷记标识', fmt(po.debitType)),
    g('通知类型', fmt(po.notifyType)),
    g('币种', fmt(po.currency)),
    g('渠道交易号', fmt(po.channelTradeNo)),
    g('第三方支付流水号', fmt(po.thirdPayNo)),
    g('用户账单商户订单号', fmt(po.partyOrderId)),
    g('预支付标识', fmt(po.prepayId)),
    g('支付完成时间', formatDateTime(po.payTime)),
    g('订单过期时间', formatDateTime(po.expireTime)),
    g('支付主题', fmt(po.subject)),
    g('支付描述', fmt(po.body)),
    g('附加数据', fmt(po.attach)),
    g('客户端IP', fmt(po.clientIp)),
    g('备注', fmt(po.remark)),
    g('回调次数', fmt(po.callbackCount)),
    g('最后回调时间', formatDateTime(po.lastCallbackTime)),
    g('创建时间', formatDateTime(po.createTime)),
    g('更新时间', formatDateTime(po.updateTime)),
    g('支付参数（原始）', isBlank(po.payParams) ? '-' : po.payParams, true)
  ]
})

const orderFieldGroups = computed(() => {
  const oi = (currentDetail.value && currentDetail.value.orderInfo) || {}
  if (isBlank(oi.orderNo) && isBlank(oi.orderId)) return []
  const g = (label, value) => ({ label, value })
  return [
    g('订单ID', fmt(oi.orderId)),
    g('订单号', fmt(oi.orderNo)),
    g('订单类型', orderTypeText(oi.orderType)),
    g('订单状态', orderStatusText(oi.orderStatus)),
    g('订单支付状态', orderPayStatusText(oi.orderPayStatus)),
    g('买家用户ID', fmt(oi.userId)),
    g('卖家用户ID', fmt(oi.sellerId)),
    g('商品ID', fmt(oi.productId)),
    g('商品名称', fmt(oi.productName)),
    g('购买数量', fmt(oi.quantity)),
    g('订单总金额', formatMoney(oi.totalAmount)),
    g('订单备注', fmt(oi.remark)),
    g('订单创建时间', formatDateTime(oi.createTime))
  ]
})

const detailRefunds = computed(() => {
  if (!currentDetail.value || !Array.isArray(currentDetail.value.refunds)) return []
  return currentDetail.value.refunds
})

/* ---------------- 交互 ---------------- */
const handleSearch = () => {
  currentPage.value = 1
  fetchList()
  fetchStats()
}

const handleReset = () => {
  searchForm.keyword = ''
  searchForm.payStatus = null
  searchForm.payMethod = ''
  searchForm.dateType = ''
  searchForm.dateRange = null
  handleSearch()
}

const handleSizeChange = (size) => {
  pageSize.value = size
  currentPage.value = 1
  fetchList()
}

const handleCurrentChange = (page) => {
  currentPage.value = page
  fetchList()
}

onMounted(() => {
  fetchList()
  fetchStats()
})
</script>

<style lang="scss" scoped>
.payment-info-container {
  .stat-row {
    margin-bottom: 16px;

    .stat-card {
      background: #f5f7fa;
      border-radius: 8px;
      padding: 16px;
      text-align: center;

      .stat-value {
        font-size: 24px;
        font-weight: bold;
        color: #303133;
        word-break: break-all;

        &.stat-total {
          color: #409eff;
        }
        &.stat-success {
          color: #67c23a;
        }
        &.stat-fail {
          color: #f56c6c;
        }
        &.stat-refund {
          color: #e6a23c;
        }
      }

      .stat-label {
        font-size: 13px;
        color: #909399;
        margin-top: 6px;
      }
    }
  }

  .filter-card {
    margin-bottom: 16px;

    .search-form {
      .el-form-item {
        margin-bottom: 0;
      }
    }
  }

  .table-card {
    .pagination-wrapper {
      margin-top: 16px;
      display: flex;
      justify-content: flex-end;
    }
  }

  .sub-text {
    font-size: 12px;
    color: #909399;
    margin-top: 2px;
  }

  .amount-text {
    color: #f56c6c;
    font-weight: bold;
  }
}

.detail-body {
  .section-title {
    margin: 0 0 12px;
    font-size: 15px;
    color: #303133;
    border-left: 3px solid #409eff;
    padding-left: 10px;

    &:not(:first-child) {
      margin-top: 24px;
    }
  }

  .detail-descriptions {
    .desc-value {
      word-break: break-all;
      white-space: pre-wrap;
    }

    .params-pre {
      margin: 0;
      font-family: Consolas, Menlo, monospace;
      font-size: 12px;
      white-space: pre-wrap;
      word-break: break-all;
      max-height: 160px;
      overflow-y: auto;
    }
  }

  .refund-table-wrap {
    overflow-x: auto;
  }
}
</style>
