<template>
  <el-dialog v-model="visible" title="订单详情" width="900px" @close="handleClose">
    <div v-if="orderData" class="order-detail" v-loading="loading">

      <!-- 订单基本信息 -->
      <div class="detail-section">
        <h3>订单信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="订单ID">
            {{ orderData.id }}
          </el-descriptions-item>
          <el-descriptions-item label="订单号">
            {{ orderData.orderNo }}
          </el-descriptions-item>
          <el-descriptions-item label="订单状态">
            <el-tag :type="getStatusTagType(orderData.orderStatus)" size="small">
              {{ getOrderStatusText(orderData.orderStatus, orderData) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="支付状态">
            <el-tag :type="getPayStatusTagType(orderData.payStatus)" size="small">
              {{ formatPayStatus(orderData.payStatus) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="下单时间">
            {{ orderData.createTime }}
          </el-descriptions-item>
          <el-descriptions-item label="更新时间">
            {{ orderData.updateTime }}
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 买卖双方信息 -->
      <div class="detail-section">
        <h3>交易双方</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="买家昵称">
            {{ orderData.buyerNickname || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="买家ID">
            {{ orderData.buyerId }}
          </el-descriptions-item>
          <el-descriptions-item label="卖家昵称">
            {{ orderData.sellerNickname || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="卖家ID">
            {{ orderData.sellerId }}
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 收货信息 -->
      <div class="detail-section">
        <h3>收货信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="收货人">
            {{ getReceiverName() }}
          </el-descriptions-item>
          <el-descriptions-item label="联系电话">
            {{ orderData.phone || getReceiverPhone() }}
          </el-descriptions-item>
          <el-descriptions-item label="收货地址" :span="2">
            {{ orderData.address || getReceiverAddress() }}
          </el-descriptions-item>
          <el-descriptions-item label="买家留言" :span="2">
            <div class="remark-content">
              {{ orderData.remark || '-' }}
            </div>
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 支付信息 -->
      <div class="detail-section">
        <h3>支付信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="支付方式">
            {{ formatPayType(orderData.payType) || formatPayMethod(orderData.payMethod) || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="支付渠道">
            {{ formatPayMethod(orderData.payMethod) || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="支付时间">
            {{ orderData.payTime || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="支付订单号">
            <span v-if="orderData.payOrderNo" class="transaction-id">
              {{ orderData.payOrderNo }}
            </span>
            <span v-else>-</span>
          </el-descriptions-item>
          <el-descriptions-item label="汇付流水号">
            <span v-if="orderData.thirdPayNo" class="transaction-id">
              {{ orderData.thirdPayNo }}
            </span>
            <span v-else>-</span>
          </el-descriptions-item>
          <el-descriptions-item label="微信交易单号">
            <span v-if="orderData.channelTradeNo" class="transaction-id">
              {{ orderData.channelTradeNo }}
            </span>
            <span v-else>-</span>
          </el-descriptions-item>
          <el-descriptions-item label="商户单号">
            <span v-if="orderData.partyOrderId" class="transaction-id">
              {{ orderData.partyOrderId }}
            </span>
            <span v-else>-</span>
          </el-descriptions-item>
          <el-descriptions-item label="消费者实付">
            <span v-if="orderData.payAmt != null" class="pay-amount">¥{{ orderData.payAmt }}</span>
            <span v-else>-</span>
          </el-descriptions-item>
          <el-descriptions-item label="手续费">
            <span v-if="orderData.feeAmount != null" class="fee-amount">¥{{ orderData.feeAmount }}</span>
            <span v-else>-</span>
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 物流信息 -->
      <div class="detail-section" v-if="orderData.orderStatus >= 2">
        <h3>物流信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="物流公司">
            {{ orderData.logisticsCompany || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="物流单号">
            <span v-if="orderData.trackingNumber">{{ orderData.trackingNumber }}</span>
            <span v-else>-</span>
          </el-descriptions-item>
          <el-descriptions-item label="发货时间">
            {{ orderData.shipTime || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="收货时间">
            {{ orderData.receiveTime || orderData.confirmTime || '-' }}
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 退货物流信息 -->
      <div class="detail-section" v-if="orderData.refundType === 2 && orderData.returnExpressNo">
        <h3>退货物流</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="退款单号">
            {{ orderData.refundNo || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="退款状态">
            <el-tag :type="getRefundStatusTagType(orderData.refundStatus)" size="small">
              {{ getRefundStatusText(orderData.refundStatus) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="快递公司">
            {{ orderData.returnExpressCompany || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="快递单号">
            <span class="transaction-id">{{ orderData.returnExpressNo }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="寄出时间">
            {{ orderData.returnShipTime || '-' }}
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 退款信息 -->
      <div class="detail-section" v-if="orderData.refundNo">
        <h3>退款信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="退款单号">
            {{ orderData.refundNo }}
          </el-descriptions-item>
          <el-descriptions-item label="退款状态">
            <el-tag :type="getRefundStatusTagType(orderData.refundStatus)" size="small">
              {{ getRefundStatusText(orderData.refundStatus) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="退款类型">
            {{ orderData.refundType === 2 ? '退货退款' : '仅退款' }}
          </el-descriptions-item>
          <el-descriptions-item label="退款金额">
            <span v-if="orderData.refundAmount" class="pay-amount">¥{{ orderData.refundAmount }}</span>
            <span v-else>-</span>
          </el-descriptions-item>
          <el-descriptions-item label="退款原因" :span="2">
            {{ orderData.refundReason || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="退款说明" :span="2" v-if="orderData.refundDescription">
            {{ orderData.refundDescription }}
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 平台介入/判决信息 -->
      <div class="detail-section" v-if="orderData.interventionNo">
        <h3>平台介入</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="介入编号">
            {{ orderData.interventionNo }}
          </el-descriptions-item>
          <el-descriptions-item label="介入状态">
            <el-tag :type="getInterventionStatusType(orderData.interventionStatus)" size="small">
              {{ getInterventionStatusText(orderData.interventionStatus) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="判决结果" v-if="orderData.judgmentResult">
            <el-tag :type="getJudgmentResultType(orderData.judgmentResult)" size="small">
              {{ orderData.judgmentResultText }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="退款金额" v-if="orderData.judgmentResult === 3 && orderData.compensationAmount">
            <span class="pay-amount">¥{{ orderData.compensationAmount }}</span>
            <el-tag type="warning" size="small" style="margin-left: 6px">部分退款</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="判决说明" :span="2" v-if="orderData.judgmentDesc">
            {{ orderData.judgmentDesc }}
          </el-descriptions-item>
          <el-descriptions-item label="判决时间" v-if="orderData.judgmentTime">
            {{ orderData.judgmentTime }}
          </el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 商品明细 -->
      <div class="detail-section">
        <h3>商品明细</h3>
        <el-table :data="orderData.orderItems || []" border>
          <el-table-column label="商品图片" width="100">
            <template #default="scope">
              <el-image
                style="width: 60px; height: 60px"
                :src="parseProductImageUrl(scope.row.productImage)"
                :preview-src-list="[parseProductImageUrl(scope.row.productImage)]"
                fit="cover"
              >
                <template #error>
                  <div class="image-slot">
                    <el-icon><Picture /></el-icon>
                  </div>
                </template>
              </el-image>
            </template>
          </el-table-column>
          <el-table-column prop="productName" label="商品名称" min-width="200" show-overflow-tooltip />
          <el-table-column prop="productSpec" label="规格" width="120" show-overflow-tooltip />
          <el-table-column prop="unitPrice" label="单价" width="100">
            <template #default="scope">¥{{ scope.row.unitPrice }}</template>
          </el-table-column>
          <el-table-column prop="quantity" label="数量" width="80" align="center" />
          <el-table-column label="小计" width="120">
            <template #default="scope">
              ¥{{ (scope.row.totalAmount || (scope.row.unitPrice * scope.row.quantity)).toFixed(2) }}
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- 金额汇总 -->
      <div class="detail-section amount-section">
        <div class="amount-item">
          <span>商品总额：</span>
          <span>¥{{ orderData.totalAmount || 0 }}</span>
        </div>
        <div class="amount-item" v-if="orderData.discountAmount && orderData.discountAmount > 0">
          <span>优惠金额：</span>
          <span class="discount">-¥{{ orderData.discountAmount }}</span>
        </div>
        <div class="amount-item" v-if="orderData.shippingFee && orderData.shippingFee > 0">
          <span>运费：</span>
          <span>¥{{ orderData.shippingFee }}</span>
        </div>
        <div class="amount-item total">
          <span>实付金额：</span>
          <span>¥{{ orderData.actualAmount || orderData.totalAmount || 0 }}</span>
        </div>
      </div>

      <!-- 订单时间线 -->
      <div class="detail-section" v-if="orderData.orderStatus >= 3 || orderData.orderStatus === 4">
        <h3>订单时间线</h3>
        <el-timeline>
          <el-timeline-item
            v-if="orderData.createTime"
            timestamp="创建订单"
            placement="top"
          >
            {{ orderData.createTime }}
          </el-timeline-item>
          <el-timeline-item
            v-if="orderData.payTime"
            timestamp="支付成功"
            placement="top"
            type="success"
          >
            {{ orderData.payTime }}
          </el-timeline-item>
          <el-timeline-item
            v-if="orderData.shipTime"
            timestamp="订单发货"
            placement="top"
            type="primary"
          >
            {{ orderData.shipTime }}
          </el-timeline-item>
          <el-timeline-item
            v-if="orderData.receiveTime || orderData.confirmTime"
            timestamp="确认收货"
            placement="top"
            type="success"
          >
            {{ orderData.receiveTime || orderData.confirmTime }}
          </el-timeline-item>
          <el-timeline-item
            v-if="orderData.cancelTime"
            timestamp="订单取消"
            placement="top"
            type="danger"
          >
            {{ orderData.cancelTime }}
            <div v-if="orderData.cancelReason" class="cancel-reason">
              取消原因: {{ orderData.cancelReason }}
            </div>
          </el-timeline-item>
        </el-timeline>
      </div>
    </div>

    <template #footer>
      <span class="dialog-footer">
        <el-button @click="visible = false">关闭</el-button>
      </span>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, watch, defineProps, defineEmits } from 'vue'
import { Picture } from '@element-plus/icons-vue'
import { getBaseURL } from '@/config/env'
import { getOrderDetail, getOrderDetailByOrderNo } from '@/api'
import { ElMessage } from 'element-plus'

const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false
  },
  orderId: {
    type: [Number, String],
    default: null
  },
  orderNo: {
    type: String,
    default: null
  }
})

const emit = defineEmits(['update:modelValue'])

const visible = ref(false)
const loading = ref(false)
const orderData = ref(null)

// 同步visible状态
watch(() => props.modelValue, (val) => {
  visible.value = val
  if (val && (props.orderId || props.orderNo)) {
    fetchOrderDetail()
  }
})

watch(visible, (val) => {
  emit('update:modelValue', val)
})

const handleClose = () => {
  orderData.value = null
}

// 获取订单详情
const fetchOrderDetail = async () => {
  loading.value = true
  try {
    // 优先使用orderId，如果没有则使用orderNo
    let res
    if (props.orderId) {
      res = await getOrderDetail(props.orderId)
    } else if (props.orderNo) {
      res = await getOrderDetailByOrderNo(props.orderNo)
    } else {
      ElMessage.error('缺少订单ID或订单号')
      return
    }
    if (res.data && res.data.code === 200) {
      orderData.value = res.data.data
      if (!orderData.value.orderItems) {
        orderData.value.orderItems = []
      }
    } else {
      ElMessage.error(res.data?.message || '获取订单详情失败')
    }
  } catch (error) {
    console.error('获取订单详情失败:', error)
    ElMessage.error('获取订单详情失败')
  } finally {
    loading.value = false
  }
}

// 获取订单状态文本
const getOrderStatusText = (status, row) => {
  // 状态9: 根据退货物流单号区分"退货中(待寄出)"和"买家已退货"
  if (status === 9 && row) {
    return row.returnExpressNo ? '买家已退货' : '退货中(待寄出)'
  }
  const statusMap = {
    0: '待付款', 1: '待发货', 2: '待收货', 3: '已完成', 4: '已取消',
    5: '退款申请中', 6: '退款中', 7: '已退款', 8: '退货申请中',
    9: '退货中', 10: '退货退款中', 11: '退货完成', 12: '平台介入中',
    13: '平台判决中', 14: '平台判决完成', 15: '交易关闭', 16: '超时取消',
    17: '部分退款'
  }
  return statusMap[status] || '未知'
}

// 获取订单状态标签类型
const getStatusTagType = (status) => {
  const statusMap = {
    0: 'warning', 1: 'primary', 2: 'info', 3: 'success', 4: 'info',
    5: 'warning', 6: 'warning', 7: 'success', 8: 'warning', 9: 'warning',
    10: 'warning', 11: 'success', 12: 'danger', 13: 'danger', 14: 'success',
    15: 'info', 16: 'info',
    17: 'warning'
  }
  return statusMap[status] || 'info'
}

// 格式化支付状态
const formatPayStatus = (payStatus) => {
  const status = Number(payStatus)
  const payStatusMap = { 0: '未支付', 1: '已支付', 2: '已退款', 3: '部分退款' }
  return payStatusMap[status] ?? '未支付'
}

// 获取支付状态标签类型
const getPayStatusTagType = (payStatus) => {
  const status = Number(payStatus)
  const tagTypeMap = { 0: 'info', 1: 'success', 2: 'warning', 3: 'warning' }
  return tagTypeMap[status] ?? 'info'
}

// 处理图片URL
const processImageUrl = (url) => {
  if (!url) return ''
  if (url.startsWith('http')) return url
  const path = url.startsWith('/') ? url : '/' + url
  return getBaseURL().replace('/api', '') + path
}

// 解析商品图片URL（处理JSON数组格式）
const parseProductImageUrl = (imageStr) => {
  if (!imageStr) return ''
  try {
    if (imageStr.startsWith('[')) {
      const images = JSON.parse(imageStr)
      if (Array.isArray(images) && images.length > 0) {
        return processImageUrl(images[0])
      }
      return ''
    }
    return processImageUrl(imageStr)
  } catch (e) {
    return processImageUrl(imageStr)
  }
}

// 解析收货人信息
const getReceiverName = () => {
  if (!orderData.value) return '-'
  if (orderData.value.receiverName) return orderData.value.receiverName
  if (orderData.value.receiverInfo) {
    try {
      const info = typeof orderData.value.receiverInfo === 'string'
        ? JSON.parse(orderData.value.receiverInfo)
        : orderData.value.receiverInfo
      return info.name || info.receiverName || '-'
    } catch (e) { /* ignore */ }
  }
  return '-'
}

const getReceiverPhone = () => {
  if (!orderData.value) return '-'
  if (orderData.value.receiverPhone) return orderData.value.receiverPhone
  if (orderData.value.receiverInfo) {
    try {
      const info = typeof orderData.value.receiverInfo === 'string'
        ? JSON.parse(orderData.value.receiverInfo)
        : orderData.value.receiverInfo
      return info.phone || info.mobile || '-'
    } catch (e) { /* ignore */ }
  }
  return '-'
}

const getReceiverAddress = () => {
  if (!orderData.value) return '-'
  if (orderData.value.receiverInfo) {
    try {
      const info = typeof orderData.value.receiverInfo === 'string'
        ? JSON.parse(orderData.value.receiverInfo)
        : orderData.value.receiverInfo
      const province = info.province || ''
      const city = info.city || ''
      const district = info.district || info.area || ''
      const detail = info.detail || info.detailAddress || ''
      return `${province}${city}${district}${detail}` || '-'
    } catch (e) { /* ignore */ }
  }
  return '-'
}

// 格式化支付方式
const formatPayMethod = (payMethod) => {
  if (!payMethod && payMethod !== 0) return ''
  const method = String(payMethod).toUpperCase()
  const payMethodMap = {
    'DOUGONG': '汇付支付', 'PLATFORM_WECHAT': '平台微信', 'WECHAT_MP': '微信支付',
    'WECHAT': '微信支付', 'ALIPAY_MP': '支付宝', 'ALIPAY': '支付宝',
    'BALANCE': '余额支付', 'OFFLINE': '线下支付',
    '0': '余额支付', '1': '微信支付', '2': '支付宝', '3': '汇付支付', '4': '线下支付'
  }
  return payMethodMap[method] || payMethod
}

// 退款状态文本
const getRefundStatusText = (status) => {
  const statusMap = {
    1: '申请中', 2: '退款中', 3: '退款成功', 4: '退款失败', 5: '已关闭', 6: '已撤销'
  }
  return statusMap[status] || '未知'
}

// 退款状态标签类型
const getRefundStatusTagType = (status) => {
  const tagMap = {
    1: 'warning', 2: 'primary', 3: 'success', 4: 'danger', 5: 'info', 6: 'info'
  }
  return tagMap[status] || 'info'
}

// 格式化实际支付方式
const formatPayType = (payType) => {
  if (!payType && payType !== 0) return ''
  const type = String(payType).toUpperCase()
  const payTypeMap = {
    'WECHAT': '微信支付', 'ALIPAY': '支付宝支付', 'UNIONPAY': '银联二维码支付',
    'DCEP': '数字人民币', 'DOUYIN': '抖音支付',
    '0': '余额支付', '1': '微信支付', '2': '支付宝支付', '3': '银联支付', '4': '汇付支付'
  }
  return payTypeMap[type] || payType
}

// 介入状态文本
const getInterventionStatusText = (status) => {
  const statusMap = {
    0: '待受理', 1: '处理中', 2: '待判决', 3: '已判决', 4: '已关闭'
  }
  return statusMap[status] || '未知'
}

// 介入状态标签类型
const getInterventionStatusType = (status) => {
  const tagMap = {
    0: 'info', 1: 'primary', 2: 'warning', 3: 'success', 4: 'info'
  }
  return tagMap[status] || 'info'
}

// 判决结果标签类型
const getJudgmentResultType = (result) => {
  const tagMap = {
    1: 'success', 2: 'danger', 3: 'warning', 4: 'success'
  }
  return tagMap[result] || 'info'
}
</script>

<style lang="scss" scoped>
.order-detail {
  .detail-section {
    margin-bottom: 25px;

    h3 {
      margin-top: 0;
      margin-bottom: 15px;
      font-size: 16px;
      font-weight: 600;
      border-left: 4px solid #409eff;
      padding-left: 12px;
      color: #303133;
    }
  }

  .remark-content {
    white-space: pre-wrap;
    word-break: break-word;
    line-height: 1.6;
    padding: 10px;
    background-color: #f5f7fa;
    border-radius: 4px;
  }

  .cancel-reason {
    margin-top: 5px;
    padding: 8px;
    background-color: #fef0f0;
    border-left: 3px solid #f56c6c;
    color: #f56c6c;
    font-size: 13px;
  }

  .amount-section {
    margin-top: 30px;
    padding: 15px;
    background-color: #f5f7fa;
    border-radius: 4px;

    .amount-item {
      display: flex;
      justify-content: flex-end;
      margin-bottom: 10px;
      font-size: 14px;

      span:first-child {
        margin-right: 20px;
        color: #606266;
        min-width: 80px;
        text-align: right;
      }

      span:last-child {
        font-weight: 500;
        color: #303133;
      }

      .discount {
        color: #67c23a;
      }

      &.total {
        margin-top: 15px;
        padding-top: 15px;
        border-top: 1px solid #dcdfe6;
        font-size: 18px;

        span:last-child {
          color: #f56c6c;
          font-weight: bold;
          font-size: 20px;
        }
      }
    }
  }

  .image-slot {
    display: flex;
    justify-content: center;
    align-items: center;
    width: 100%;
    height: 100%;
    background-color: #f5f7fa;
    color: #909399;
    font-size: 24px;
  }

  .transaction-id {
    font-family: 'Courier New', monospace;
    font-size: 13px;
    color: #606266;
    background-color: #f5f7fa;
    padding: 4px 8px;
    border-radius: 3px;
    word-break: break-all;
  }

  .pay-amount {
    color: #f56c6c;
    font-weight: bold;
    font-size: 16px;
  }

  .fee-amount {
    color: #e6a23c;
    font-weight: 500;
  }
}
</style>
