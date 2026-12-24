<template>
  <el-dialog v-model="visible" title="退款详情" width="800px" @close="handleClose">
    <div v-if="refundData" class="refund-detail" v-loading="loading">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="退款单号">{{ refundData.refundNo }}</el-descriptions-item>
        <el-descriptions-item label="订单号">
          <el-link type="primary" @click="viewOrder">{{ refundData.bizOrderNo }}</el-link>
        </el-descriptions-item>
        <el-descriptions-item label="退款金额">
          <span class="amount">¥{{ refundData.refundAmount }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="退款类型">
          <el-tag :type="refundData.refundType === 1 ? 'info' : 'warning'" size="small">
            {{ refundData.refundTypeDesc || getRefundTypeText(refundData.refundType) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="退款状态">
          <el-tag :type="getStatusTagType(refundData.refundStatus)" size="small">
            {{ refundData.refundStatusDesc || getRefundStatusText(refundData.refundStatus) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ refundData.createTime }}</el-descriptions-item>
        <el-descriptions-item label="买家">
          {{ refundData.userNickname || '-' }}
          <span v-if="refundData.userPhone">({{ refundData.userPhone }})</span>
        </el-descriptions-item>
        <el-descriptions-item label="卖家">
          {{ refundData.sellerNickname || '-' }}
          <span v-if="refundData.sellerPhone">({{ refundData.sellerPhone }})</span>
        </el-descriptions-item>
        <el-descriptions-item label="退款原因" :span="2">{{ refundData.refundReason || '-' }}</el-descriptions-item>
        <el-descriptions-item label="退款说明" :span="2">{{ refundData.description || '-' }}</el-descriptions-item>
        <el-descriptions-item label="卖家回复" :span="2">{{ refundData.sellerResponse || '-' }}</el-descriptions-item>
        <el-descriptions-item label="审核备注" :span="2">{{ refundData.auditRemark || '-' }}</el-descriptions-item>
      </el-descriptions>

      <!-- 商品信息 -->
      <div v-if="refundData.productImage || refundData.productName" class="product-section">
        <h4>退款商品</h4>
        <div class="product-info">
          <el-image
            v-if="refundData.productImage"
            :src="refundData.productImage"
            style="width: 80px; height: 80px; margin-right: 12px;"
            fit="cover"
          />
          <div class="product-detail">
            <div class="product-name">{{ refundData.productName || '-' }}</div>
            <div class="product-price">¥{{ refundData.productPrice || refundData.refundAmount }}</div>
          </div>
        </div>
      </div>

      <!-- 退货物流信息 -->
      <div v-if="refundData.refundType === 2 && refundData.returnExpressNo" class="logistics-section">
        <h4>退货物流</h4>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="快递公司">{{ refundData.returnExpressCompany || '-' }}</el-descriptions-item>
          <el-descriptions-item label="快递单号">{{ refundData.returnExpressNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="发货时间">{{ refundData.returnShipTime || '-' }}</el-descriptions-item>
          <el-descriptions-item label="备注">{{ refundData.returnRemark || '-' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 证据图片 -->
      <div v-if="refundData.evidenceImages" class="evidence-section">
        <h4>证据图片</h4>
        <div class="evidence-images">
          <el-image
            v-for="(img, index) in parseImages(refundData.evidenceImages)"
            :key="index"
            :src="img"
            style="width: 100px; height: 100px; margin: 4px;"
            fit="cover"
            :preview-src-list="parseImages(refundData.evidenceImages)"
          />
        </div>
      </div>

      <!-- 补充凭证 -->
      <div v-if="refundData.supplementImages" class="evidence-section">
        <h4>补充凭证</h4>
        <div v-if="refundData.supplementDescription" style="margin-bottom: 8px; color: #666; font-size: 14px;">
          {{ refundData.supplementDescription }}
        </div>
        <div class="evidence-images">
          <el-image
            v-for="(img, index) in parseImages(refundData.supplementImages)"
            :key="'supp-' + index"
            :src="img"
            style="width: 100px; height: 100px; margin: 4px;"
            fit="cover"
            :preview-src-list="parseImages(refundData.supplementImages)"
          />
        </div>
        <div v-if="refundData.supplementTime" style="margin-top: 4px; color: #999; font-size: 12px;">
          提交时间: {{ refundData.supplementTime }}
        </div>
      </div>

      <!-- 卖家凭证 -->
      <div v-if="refundData.sellerEvidenceImages" class="evidence-section">
        <h4>卖家凭证</h4>
        <div class="evidence-images">
          <el-image
            v-for="(img, index) in parseImages(refundData.sellerEvidenceImages)"
            :key="'seller-' + index"
            :src="img"
            style="width: 100px; height: 100px; margin: 4px;"
            fit="cover"
            :preview-src-list="parseImages(refundData.sellerEvidenceImages)"
          />
        </div>
      </div>

      <!-- 买卖双方补充凭证 -->
      <div v-if="refundData.refundEvidenceList?.length" class="supplement-evidence-section">
        <h4>补充凭证材料 ({{ refundData.refundEvidenceList.length }})</h4>
        <el-timeline>
          <el-timeline-item
            v-for="evidence in refundData.refundEvidenceList"
            :key="evidence.id"
            :timestamp="formatDateTime(evidence.createTime)"
            placement="top"
          >
            <el-card shadow="never">
              <div class="evidence-header-row">
                <el-tag :type="evidence.submitterType === 1 ? 'primary' : 'warning'" size="small">
                  {{ evidence.submitterType === 1 ? '买家提交' : '卖家提交' }}
                </el-tag>
                <span class="evidence-submitter-id">提交人ID: {{ evidence.submitterId }}</span>
              </div>
              <p v-if="evidence.description" class="evidence-desc-text">{{ evidence.description }}</p>
              <div v-if="parseImages(evidence.images)?.length" class="evidence-images-row">
                <el-image
                  v-for="(img, imgIdx) in parseImages(evidence.images)"
                  :key="imgIdx"
                  :src="img"
                  :preview-src-list="parseImages(evidence.images)"
                  :initial-index="imgIdx"
                  fit="cover"
                  class="record-img"
                />
              </div>
            </el-card>
          </el-timeline-item>
        </el-timeline>
      </div>

      <!-- 时间线 -->
      <div class="timeline-section">
        <h4>处理进度</h4>
        <el-timeline>
          <el-timeline-item
            v-if="refundData.createTime"
            timestamp="申请退款"
            placement="top"
          >
            {{ refundData.createTime }}
          </el-timeline-item>
          <el-timeline-item
            v-if="refundData.sellerResponseTime"
            :timestamp="refundData.sellerResponse && refundData.sellerResponse.includes('拒绝') ? '卖家拒绝' : '卖家同意'"
            placement="top"
            :type="refundData.sellerResponse && refundData.sellerResponse.includes('拒绝') ? 'danger' : 'success'"
          >
            {{ refundData.sellerResponseTime }}
          </el-timeline-item>
          <el-timeline-item
            v-if="refundData.returnShipTime"
            timestamp="买家发货"
            placement="top"
            type="primary"
          >
            {{ refundData.returnShipTime }}
          </el-timeline-item>
          <el-timeline-item
            v-if="refundData.auditTime"
            timestamp="平台审核"
            placement="top"
            type="warning"
          >
            {{ refundData.auditTime }}
          </el-timeline-item>
          <el-timeline-item
            v-if="refundData.refundTime"
            timestamp="退款完成"
            placement="top"
            type="success"
          >
            {{ refundData.refundTime }}
          </el-timeline-item>
        </el-timeline>
      </div>
    </div>

    <template #footer>
      <el-button @click="visible = false">关闭</el-button>
    </template>
  </el-dialog>

  <!-- 订单详情弹窗 -->
  <OrderDetailDialog
    v-model="orderDetailVisible"
    :order-no="refundData?.bizOrderNo"
  />
</template>

<script setup>
import { ref, watch, defineProps, defineEmits } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import OrderDetailDialog from './OrderDetailDialog.vue'

const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false
  },
  refundNo: {
    type: String,
    default: null
  }
})

const emit = defineEmits(['update:modelValue'])

const visible = ref(false)
const loading = ref(false)
const refundData = ref(null)
const orderDetailVisible = ref(false)

// 同步visible状态
watch(() => props.modelValue, (val) => {
  visible.value = val
  if (val && props.refundNo) {
    fetchRefundDetail()
  }
})

watch(visible, (val) => {
  emit('update:modelValue', val)
})

const handleClose = () => {
  refundData.value = null
}

// 获取退款详情
const fetchRefundDetail = async () => {
  loading.value = true
  try {
    const res = await request.get(`/admin/refund/${props.refundNo}`)
    if (res.data.code === 200) {
      refundData.value = res.data.data
    } else {
      ElMessage.error(res.data?.message || '获取退款详情失败')
    }
  } catch (error) {
    console.error('获取退款详情失败:', error)
    ElMessage.error('获取退款详情失败')
  } finally {
    loading.value = false
  }
}

// 查看订单详情
const viewOrder = () => {
  if (refundData.value?.bizOrderNo) {
    orderDetailVisible.value = true
  }
}

// 获取退款类型文本
const getRefundTypeText = (type) => {
  const typeMap = { 1: '仅退款', 2: '退货退款' }
  return typeMap[type] || '未知'
}

// 获取退款状态文本
const getRefundStatusText = (status) => {
  const statusMap = { 1: '申请中', 2: '退款中', 3: '退款成功', 4: '退款失败', 5: '已关闭' }
  return statusMap[status] || '未知'
}

// 获取状态标签类型
const getStatusTagType = (status) => {
  const types = { 1: 'warning', 2: 'info', 3: 'success', 4: 'danger', 5: 'info' }
  return types[status] || 'info'
}

// 解析图片JSON
const parseImages = (images) => {
  if (!images) return []
  if (Array.isArray(images)) return images
  try {
    const parsed = JSON.parse(images)
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

// 格式化日期时间
const formatDateTime = (dateTime) => {
  if (!dateTime) return '-'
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
</script>

<style lang="scss" scoped>
.refund-detail {
  h4 {
    margin: 20px 0 10px 0;
    font-size: 14px;
    font-weight: 600;
    color: #303133;
    border-left: 3px solid #409eff;
    padding-left: 10px;
  }

  .amount {
    color: #f56c6c;
    font-weight: bold;
    font-size: 16px;
  }

  .product-section {
    margin-top: 20px;

    .product-info {
      display: flex;
      align-items: center;
      padding: 12px;
      background: #f5f7fa;
      border-radius: 4px;

      .product-detail {
        .product-name {
          font-size: 14px;
          color: #303133;
          margin-bottom: 8px;
        }
        .product-price {
          font-size: 16px;
          color: #f56c6c;
          font-weight: bold;
        }
      }
    }
  }

  .logistics-section {
    margin-top: 20px;
  }

  .evidence-section {
    margin-top: 20px;

    .evidence-images {
      display: flex;
      flex-wrap: wrap;
    }
  }

  .timeline-section {
    margin-top: 20px;
  }

  .supplement-evidence-section {
    margin-top: 20px;

    .evidence-header-row {
      display: flex;
      align-items: center;
      gap: 10px;
      margin-bottom: 8px;
    }

    .evidence-submitter-id {
      font-size: 12px;
      color: #909399;
    }

    .evidence-desc-text {
      margin: 8px 0;
      color: #606266;
      line-height: 1.6;
    }

    .evidence-images-row {
      margin-top: 8px;
    }

    .record-img {
      width: 80px;
      height: 80px;
      margin-right: 8px;
      margin-bottom: 8px;
      border-radius: 4px;
    }
  }
}
</style>
