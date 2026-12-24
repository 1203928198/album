<template>
  <div class="intervention-container">
    <!-- 搜索区域 -->
    <el-card class="search-card" shadow="never">
      <el-form :model="searchForm" inline>
        <el-form-item label="介入单号">
          <el-input v-model="searchForm.interventionNo" placeholder="请输入介入单号" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item label="退款单号">
          <el-input v-model="searchForm.refundNo" placeholder="请输入退款单号" clearable style="width: 180px" />
        </el-form-item>
        <el-form-item label="处理状态">
          <el-select v-model="searchForm.status" placeholder="全部状态" clearable style="width: 140px">
            <el-option label="待受理" :value="0" />
            <el-option label="受理中" :value="1" />
            <el-option label="判决中" :value="2" />
            <el-option label="已判决" :value="3" />
            <el-option label="已关闭" :value="4" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请时间">
          <el-date-picker
            v-model="searchForm.dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            style="width: 240px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 统计卡片 -->
    <el-row :gutter="16" class="stat-row">
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-content">
            <div class="stat-value pending">{{ statistics.pending }}</div>
            <div class="stat-label">待处理</div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-content">
            <div class="stat-value processing">{{ statistics.processing }}</div>
            <div class="stat-label">处理中</div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-content">
            <div class="stat-value completed">{{ statistics.completed }}</div>
            <div class="stat-label">已完成</div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="never" class="stat-card">
          <div class="stat-content">
            <div class="stat-value closed">{{ statistics.closed }}</div>
            <div class="stat-label">已关闭</div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 数据表格 -->
    <el-card shadow="never" class="table-card">
      <el-table :data="tableData" v-loading="loading" stripe>
        <el-table-column prop="interventionNo" label="介入单号" width="180" />
        <el-table-column prop="refundNo" label="关联退款单" width="180" />
        <el-table-column prop="orderNo" label="订单号" width="180" />
        <el-table-column label="商品信息" min-width="200">
          <template #default="{ row }">
            <div style="display: flex; align-items: center; gap: 8px;">
              <el-image
                style="width: 40px; height: 40px; flex-shrink: 0;"
                :src="parseProductImageUrl(row.productImage)"
                fit="cover"
              >
                <template #error>
                  <div class="image-slot" style="width: 40px; height: 40px;">
                    <el-icon><Picture /></el-icon>
                  </div>
                </template>
              </el-image>
              <span class="product-name-text">{{ row.productName || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="申请人" width="120">
          <template #default="{ row }">
            <div>{{ row.buyerName || '-' }}</div>
            <div class="sub-text">ID: {{ row.buyerId }}</div>
          </template>
        </el-table-column>
        <el-table-column label="被申请人" width="120">
          <template #default="{ row }">
            <div>{{ row.sellerName || '-' }}</div>
            <div class="sub-text">ID: {{ row.sellerId }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="申请原因" min-width="200" show-overflow-tooltip />
        <el-table-column label="争议金额" width="100" align="right">
          <template #default="{ row }">
            <span class="amount">{{ row.disputeAmount?.toFixed(2) || '0.00' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="退款金额" width="110" align="right">
          <template #default="{ row }">
            <template v-if="row.judgmentResult === 3 && row.compensationAmount">
              <span class="amount">{{ row.compensationAmount?.toFixed(2) }}</span>
              <div class="sub-text">部分退款</div>
            </template>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="140" align="center">
          <template #default="{ row }">
            <el-tag :type="getStatusType(row.status)">{{ getStatusText(row.status) }}</el-tag>
            <el-tag v-if="row.status === 4 && row.result && row.result.includes('主动撤销')" type="warning" size="small" style="margin-left: 4px;">用户撤销</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="订单/退款状态" width="160" align="center">
          <template #default="{ row }">
            <div>{{ formatOrderStatus(row) }}</div>
            <div class="sub-text">{{ row.refundStatusText || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="申请时间" width="170">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="handleView(row)">查看详情</el-button>
            <el-button v-if="row.status === 0" type="primary" link @click="handleProcess(row)">受理</el-button>
            <el-button v-if="row.status === 1 || row.status === 2" type="success" link @click="handleJudge(row)">判决</el-button>
            <el-button v-if="row.status <= 2" type="danger" link @click="handleClose(row)">关闭</el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div class="pagination-wrapper">
        <el-pagination
          v-model:current-page="pagination.page"
          v-model:page-size="pagination.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 详情弹窗 -->
    <el-dialog v-model="detailVisible" title="介入详情" width="800px" destroy-on-close>
      <el-descriptions :column="2" border v-if="currentIntervention">
        <el-descriptions-item label="介入单号">{{ currentIntervention.interventionNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="getStatusType(currentIntervention.status)">{{ getStatusText(currentIntervention.status) }}</el-tag>
          <el-tag v-if="currentIntervention.status === 4 && currentIntervention.result && currentIntervention.result.includes('主动撤销')" type="warning" size="small" style="margin-left: 8px;">用户撤销</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="退款单号">
          <el-link v-if="currentIntervention.refundNo" type="primary" @click="viewRefundDetail(currentIntervention.refundNo)">
            {{ currentIntervention.refundNo }}
          </el-link>
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item label="订单号">
          <el-link type="primary" @click="viewOrderDetail(currentIntervention.orderNo)">
            {{ currentIntervention.orderNo }}
          </el-link>
        </el-descriptions-item>
        <el-descriptions-item label="订单状态">
          {{ formatOrderStatus(currentIntervention) }}
        </el-descriptions-item>
        <el-descriptions-item label="退款状态">
          {{ currentIntervention.refundStatusText || (currentIntervention.refundStatus === 2 ? '退款中' : '-') }}
        </el-descriptions-item>
        <el-descriptions-item label="发货单号">
          <span v-if="currentIntervention.trackingNo">
            {{ currentIntervention.logisticsCompany ? currentIntervention.logisticsCompany + ' ' : '' }}{{ currentIntervention.trackingNo }}
          </span>
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item label="商品信息" :span="2">
          <div style="display: flex; align-items: center; gap: 10px;">
            <el-image
              style="width: 60px; height: 60px; flex-shrink: 0; border-radius: 4px;"
              :src="parseProductImageUrl(currentIntervention.productImage)"
              :preview-src-list="[parseProductImageUrl(currentIntervention.productImage)]"
              fit="cover"
            >
              <template #error>
                <div class="image-slot" style="width: 60px; height: 60px;">
                  <el-icon><Picture /></el-icon>
                </div>
              </template>
            </el-image>
            <span>{{ currentIntervention.productName || '-' }}</span>
          </div>
        </el-descriptions-item>
        <el-descriptions-item label="申请人">{{ currentIntervention.buyerName }} (ID: {{ currentIntervention.buyerId }})</el-descriptions-item>
        <el-descriptions-item label="被申请人">{{ currentIntervention.sellerName }} (ID: {{ currentIntervention.sellerId }})</el-descriptions-item>
        <el-descriptions-item label="争议金额">
          <span class="amount">{{ currentIntervention.disputeAmount?.toFixed(2) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="退款金额" v-if="currentIntervention.judgmentResult === 3 && currentIntervention.compensationAmount">
          <span class="amount">{{ currentIntervention.compensationAmount?.toFixed(2) }}</span>
          <el-tag type="warning" size="small" style="margin-left: 8px">部分退款</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="申请时间">{{ formatDateTime(currentIntervention.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="申请原因" :span="2">{{ currentIntervention.reason }}</el-descriptions-item>
        <!-- <el-descriptions-item label="买家说明" :span="2">{{ currentIntervention.buyerDescription || '-' }}</el-descriptions-item>
        <el-descriptions-item label="卖家说明" :span="2">{{ currentIntervention.sellerDescription || '-' }}</el-descriptions-item> -->
      </el-descriptions>

      <!-- 申请介入前证据（判决后仍保留展示） -->
      <div
        v-if="(currentIntervention?.evidenceImages?.length || currentIntervention?.applyEvidenceImages?.length || currentIntervention?.evidenceDesc || currentIntervention?.applyEvidenceDesc)"
        class="evidence-section"
      >
        <h4>申请平台介入之前提交的证据</h4>
        <p v-if="currentIntervention.evidenceDesc || currentIntervention.applyEvidenceDesc" class="evidence-desc-text">
          {{ currentIntervention.evidenceDesc || currentIntervention.applyEvidenceDesc }}
        </p>
        <el-image
          v-for="(img, idx) in (currentIntervention.evidenceImages || currentIntervention.applyEvidenceImages || [])"
          :key="'apply-ev-' + idx"
          :src="img"
          :preview-src-list="currentIntervention.evidenceImages || currentIntervention.applyEvidenceImages"
          :initial-index="idx"
          fit="cover"
          class="evidence-img"
        />
      </div>

      <!-- 买卖双方补充证据 -->
      <div v-if="currentIntervention?.supplementEvidenceList?.length" class="supplement-evidence-section">
        <h4>补充证据材料 ({{ currentIntervention.supplementEvidenceList.length }})</h4>
        <el-timeline>
          <el-timeline-item
            v-for="evidence in currentIntervention.supplementEvidenceList"
            :key="evidence.id"
            :timestamp="formatDateTime(evidence.createTime)"
            placement="top"
          >
            <el-card shadow="never">
              <div class="evidence-header-row">
                <el-tag :type="evidence.submitterType === 1 ? 'primary' : evidence.submitterType === 2 ? 'warning' : 'success'" size="small">
                  {{ evidence.submitterType === 1 ? '买家提交' : evidence.submitterType === 2 ? '卖家提交' : '平台提交' }}
                </el-tag>
                <span class="evidence-submitter-id">提交人ID: {{ evidence.submitterId }}</span>
              </div>
              <p v-if="evidence.description" class="evidence-desc-text">{{ evidence.description }}</p>
              <div v-if="evidence.images?.length" class="evidence-images-row">
                <el-image
                  v-for="(img, imgIdx) in evidence.images"
                  :key="imgIdx"
                  :src="img"
                  :preview-src-list="evidence.images"
                  :initial-index="imgIdx"
                  fit="cover"
                  class="record-img"
                />
              </div>
            </el-card>
          </el-timeline-item>
        </el-timeline>
      </div>

      <!-- 处理记录 -->
      <div v-if="currentIntervention?.processRecords?.length" class="process-records">
        <h4>处理记录</h4>
        <el-timeline>
          <el-timeline-item
            v-for="record in currentIntervention.processRecords"
            :key="record.id"
            :timestamp="formatDateTime(record.createTime)"
            placement="top"
          >
            <el-card shadow="never">
              <p><strong>{{ record.operatorName }}</strong> {{ record.action }}</p>
              <p v-if="record.remark">{{ record.remark }}</p>
              <div v-if="record.images?.length" class="record-images">
                <el-image
                  v-for="(img, idx) in record.images"
                  :key="idx"
                  :src="img"
                  :preview-src-list="record.images"
                  :initial-index="idx"
                  fit="cover"
                  class="record-img"
                />
              </div>
            </el-card>
          </el-timeline-item>
        </el-timeline>
      </div>

      <!-- 回复按钮 -->
      <div v-if="currentIntervention && currentIntervention.status <= 2" class="reply-action">
        <el-button type="primary" @click="openReplyDialog">回复</el-button>
      </div>

      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 判决弹窗 -->
    <el-dialog v-model="judgeVisible" title="介入判决" width="600px" destroy-on-close>
      <el-form :model="judgeForm" :rules="judgeRules" ref="judgeFormRef" label-width="100px">
        <el-alert type="info" :closable="false" style="margin-bottom: 20px">
          <template #title>
            <div>介入单号: {{ currentIntervention?.interventionNo }}</div>
            <div>争议金额: <span class="amount">{{ currentIntervention?.disputeAmount?.toFixed(2) }}</span></div>
          </template>
        </el-alert>

        <el-form-item label="判决结果" prop="result">
          <el-radio-group v-model="judgeForm.result">
            <el-radio :label="1">支持买家(仅退款)</el-radio>
            <el-radio :label="4">支持买家(退货退款)</el-radio>
            <el-radio :label="2">支持卖家(驳回退款)</el-radio>
            <el-radio :label="3">部分退款</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item v-if="judgeForm.result === 3" label="退款金额" prop="refundAmount">
          <el-input-number
            v-model="judgeForm.refundAmount"
            :min="0.01"
            :max="currentIntervention?.disputeAmount || 0"
            :precision="2"
            :step="1"
            style="width: 200px"
          />
        </el-form-item>

        <el-form-item label="判决说明" prop="remark">
          <el-input
            v-model="judgeForm.remark"
            type="textarea"
            :rows="4"
            placeholder="请输入判决说明"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="judgeVisible = false">取消</el-button>
        <el-button type="primary" @click="submitJudge" :loading="judgeLoading">确认判决</el-button>
      </template>
    </el-dialog>

    <!-- 关闭弹窗 -->
    <el-dialog v-model="closeVisible" title="关闭介入" width="500px" destroy-on-close>
      <el-form :model="closeForm" :rules="closeRules" ref="closeFormRef" label-width="100px">
        <el-form-item label="关闭原因" prop="reason">
          <el-input
            v-model="closeForm.reason"
            type="textarea"
            :rows="4"
            placeholder="请输入关闭原因"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="closeVisible = false">取消</el-button>
        <el-button type="danger" @click="submitClose" :loading="closeLoading">确认关闭</el-button>
      </template>
    </el-dialog>

    <!-- 回复弹窗 -->
    <el-dialog v-model="replyVisible" title="回复介入" width="600px" destroy-on-close>
      <el-form :model="replyForm" :rules="replyRules" ref="replyFormRef" label-width="100px">
        <el-form-item label="回复类型" prop="replyType">
          <el-radio-group v-model="replyForm.replyType">
            <el-radio :label="1">普通回复</el-radio>
            <el-radio :label="2">要求买家补充</el-radio>
            <el-radio :label="3">要求卖家补充</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="回复内容" prop="content">
          <el-input
            v-model="replyForm.content"
            type="textarea"
            :rows="4"
            placeholder="请输入回复内容"
          />
        </el-form-item>

        <el-form-item label="附件图片">
          <el-upload
            :file-list="replyForm.imageFiles"
            list-type="picture-card"
            :auto-upload="false"
            :limit="5"
            accept="image/*"
            @change="onReplyImageChange"
            @remove="onReplyImageRemove"
          >
            <el-icon><Plus /></el-icon>
          </el-upload>
          <div class="upload-tip">最多上传5张图片</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReply" :loading="replyLoading">提交回复</el-button>
      </template>
    </el-dialog>

    <!-- 订单详情弹窗 -->
    <OrderDetailDialog
      v-model="orderDetailVisible"
      :order-no="selectedOrderNo"
    />

    <!-- 退款详情弹窗 -->
    <RefundDetailDialog
      v-model="refundDetailVisible"
      :refund-no="selectedRefundNo"
    />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Picture } from '@element-plus/icons-vue'
import request from '@/utils/request'
import { getBaseURL } from '@/config/env'
import OrderDetailDialog from '@/components/OrderDetailDialog.vue'
import RefundDetailDialog from '@/components/RefundDetailDialog.vue'

// 搜索表单
const searchForm = reactive({
  interventionNo: '',
  refundNo: '',
  status: null,
  dateRange: []
})

// 统计数据
const statistics = reactive({
  pending: 0,
  processing: 0,
  completed: 0,
  closed: 0
})

// 表格数据
const tableData = ref([])
const loading = ref(false)

// 分页
const pagination = reactive({
  page: 1,
  pageSize: 10,
  total: 0
})

// 详情
const detailVisible = ref(false)
const currentIntervention = ref(null)

// 判决
const judgeVisible = ref(false)
const judgeFormRef = ref(null)
const judgeLoading = ref(false)
const judgeForm = reactive({
  result: 1,
  refundAmount: 0,
  remark: ''
})
const judgeRules = {
  result: [{ required: true, message: '请选择判决结果', trigger: 'change' }],
  refundAmount: [{ required: true, message: '请输入退款金额', trigger: 'blur' }],
  remark: [{ required: true, message: '请输入判决说明', trigger: 'blur' }]
}

// 关闭
const closeVisible = ref(false)
const closeFormRef = ref(null)
const closeLoading = ref(false)
const closeForm = reactive({
  reason: ''
})
const closeRules = {
  reason: [{ required: true, message: '请输入关闭原因', trigger: 'blur' }]
}

// 回复
const replyVisible = ref(false)
const replyFormRef = ref(null)
const replyLoading = ref(false)
const replyForm = reactive({
  replyType: 1,
  content: '',
  imageFiles: []
})
const replyRules = {
  replyType: [{ required: true, message: '请选择回复类型', trigger: 'change' }],
  content: [{ required: true, message: '请输入回复内容', trigger: 'blur' }]
}

// 订单详情弹窗
const orderDetailVisible = ref(false)
const selectedOrderNo = ref('')

// 退款详情弹窗
const refundDetailVisible = ref(false)
const selectedRefundNo = ref('')

// 查看订单详情
const viewOrderDetail = (orderNo) => {
  if (orderNo) {
    selectedOrderNo.value = orderNo
    orderDetailVisible.value = true
  }
}

// 查看退款详情
const viewRefundDetail = (refundNo) => {
  if (refundNo) {
    selectedRefundNo.value = refundNo
    refundDetailVisible.value = true
  }
}

// 状态映射
const getStatusType = (status) => {
  const map = { 0: 'warning', 1: 'primary', 2: 'primary', 3: 'success', 4: 'info' }
  return map[status] || 'info'
}

const getStatusText = (status) => {
  const map = { 0: '待受理', 1: '受理中', 2: '判决中', 3: '已判决', 4: '已关闭' }
  return map[status] || '未知'
}

/** 订单状态文案兜底（避免判决后仅显示数字或空白） */
const ORDER_STATUS_TEXT = {
  0: '待付款', 1: '待发货', 2: '待收货', 3: '已完成', 4: '已取消',
  5: '退款申请中', 6: '退款中', 7: '已退款', 8: '退货申请中', 9: '退货中',
  10: '退货退款中', 11: '退货完成', 12: '平台介入中', 13: '平台判决中',
  14: '平台判决完成', 15: '交易关闭', 16: '超时取消', 17: '部分退款'
}
const formatOrderStatus = (row) => {
  if (!row) return '-'
  const raw = row.orderStatus != null ? row.orderStatus : row.order_status
  const code = Number(raw)
  const text = row.orderStatusText || row.order_status_text
  if (text && String(text).trim() && text !== '未知状态' && text !== 'null') {
    return String(text).trim()
  }
  if (Number.isFinite(code) && ORDER_STATUS_TEXT[code]) {
    return ORDER_STATUS_TEXT[code]
  }
  if (Number.isFinite(code)) return `状态${code}`
  return '-'
}

// 加载数据
const loadData = async () => {
  loading.value = true
  try {
    const params = {
      page: pagination.page,
      pageSize: pagination.pageSize,
      interventionNo: searchForm.interventionNo || undefined,
      refundNo: searchForm.refundNo || undefined,
      status: searchForm.status ?? undefined,
      startDate: searchForm.dateRange?.[0] || undefined,
      endDate: searchForm.dateRange?.[1] || undefined
    }
    const res = await request.get('/admin/intervention/list', { params })
    // axios response 结构: res.data 是后端返回的完整响应
    const response = res.data
    if (response.code === 200) {
      // 后端 AdminInterventionController.getList → OrderInterventionService.getInterventionList
      // 装配的 key 是 records/total/page/pageSize（OrderInterventionService.java:1036-1042），
      // 与这里一致；list 只是防御性兜底（那是 /pending 接口用的 key，本页不调）。
      tableData.value = response.data?.records || response.data?.items || []
      pagination.total = response.data?.total || 0
    }
  } catch (error) {
    console.error('加载介入列表失败:', error)
    ElMessage.error('加载失败')
  } finally {
    loading.value = false
  }
}

// 加载统计
const loadStatistics = async () => {
  try {
    const res = await request.get('/admin/intervention/statistics')
    const response = res.data
    if (response.code === 200 && response.data) {
      // 映射后端字段到前端
      statistics.pending = response.data.pendingCount || 0
      statistics.processing = (response.data.acceptingCount || 0) + (response.data.judgingCount || 0)
      statistics.completed = response.data.judgedCount || 0
      statistics.closed = 0 // 后端暂未返回已关闭数量
    }
  } catch (error) {
    console.error('加载统计失败:', error)
  }
}

// 搜索
const handleSearch = () => {
  pagination.page = 1
  loadData()
}

// 重置
const handleReset = () => {
  searchForm.interventionNo = ''
  searchForm.refundNo = ''
  searchForm.status = null
  searchForm.dateRange = []
  handleSearch()
}

// 分页
const handleSizeChange = (size) => {
  pagination.pageSize = size
  loadData()
}

const handleCurrentChange = (page) => {
  pagination.page = page
  loadData()
}

// 解析图片JSON字符串
const parseImages = (imagesStr) => {
  if (!imagesStr) return []
  if (Array.isArray(imagesStr)) return imagesStr
  try {
    const parsed = JSON.parse(imagesStr)
    return Array.isArray(parsed) ? parsed : []
  } catch (e) {
    return []
  }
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

// 格式化时间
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

// 查看详情
const handleView = async (row) => {
  try {
    const res = await request.get(`/admin/intervention/${row.interventionNo}`)
    const response = res.data
    if (response.code === 200) {
      const data = response.data
      // 解析证据图片JSON字符串为数组（申请时证据判决后仍保留）
      if (data.evidenceImages && typeof data.evidenceImages === 'string') {
        data.evidenceImages = parseImages(data.evidenceImages)
      }
      if (data.applyEvidenceImages && typeof data.applyEvidenceImages === 'string') {
        data.applyEvidenceImages = parseImages(data.applyEvidenceImages)
      }
      // 解析处理记录中的图片
      if (data.processRecords) {
        data.processRecords.forEach(record => {
          if (record.images && typeof record.images === 'string') {
            record.images = parseImages(record.images)
          }
        })
      }
      currentIntervention.value = data
      detailVisible.value = true
    }
  } catch (error) {
    console.error('加载详情失败:', error)
    ElMessage.error('加载详情失败')
  }
}

// 受理
const handleProcess = async (row) => {
  try {
    await ElMessageBox.confirm('确认受理此介入申请？', '提示', { type: 'warning' })
    const res = await request.post('/admin/intervention/accept', { interventionNo: row.interventionNo })
    const response = res.data
    if (response.code === 200) {
      ElMessage.success('受理成功')
      loadData()
      loadStatistics()
    } else {
      ElMessage.error(response.message || '操作失败')
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error('受理失败:', error)
      ElMessage.error('操作失败')
    }
  }
}

// 打开判决弹窗
const handleJudge = (row) => {
  currentIntervention.value = row
  judgeForm.result = 1
  judgeForm.refundAmount = row.disputeAmount
  judgeForm.remark = ''
  judgeVisible.value = true
}

// 提交判决
const submitJudge = async () => {
  try {
    await judgeFormRef.value.validate()
    judgeLoading.value = true

    // 如果状态是1(受理中)，需要先调用开始判决接口
    if (currentIntervention.value.status === 1) {
      const startRes = await request.post('/admin/intervention/start-judgment', {
        interventionNo: currentIntervention.value.interventionNo
      })
      if (startRes.data.code !== 200) {
        ElMessage.error(startRes.data.message || '开始判决失败')
        return
      }
    }

    const data = {
      interventionNo: currentIntervention.value.interventionNo,
      judgmentResult: judgeForm.result,
      // 支持买家(1): 不传额外补偿，使用退款单金额
      // 支持卖家(2): 不退款
      // 部分退款(3): 传用户输入的退款金额
      compensationAmount: judgeForm.result === 3 ? judgeForm.refundAmount : null,
      judgmentDesc: judgeForm.remark
    }

    const res = await request.post('/admin/intervention/judge', data)
    const response = res.data
    if (response.code === 200) {
      ElMessage.success('判决成功')
      judgeVisible.value = false
      loadData()
      loadStatistics()
    } else {
      ElMessage.error(response.message || '判决失败')
    }
  } catch (error) {
    if (error !== false) {
      console.error('判决失败:', error)
      ElMessage.error('操作失败')
    }
  } finally {
    judgeLoading.value = false
  }
}

// 打开关闭弹窗
const handleClose = (row) => {
  currentIntervention.value = row
  closeForm.reason = ''
  closeVisible.value = true
}

// 提交关闭
const submitClose = async () => {
  try {
    await closeFormRef.value.validate()
    closeLoading.value = true

    const res = await request.post('/admin/intervention/close', {
      interventionNo: currentIntervention.value.interventionNo,
      reason: closeForm.reason
    })
    const response = res.data
    if (response.code === 200) {
      ElMessage.success('关闭成功')
      closeVisible.value = false
      loadData()
      loadStatistics()
    } else {
      ElMessage.error(response.message || '关闭失败')
    }
  } catch (error) {
    if (error !== false) {
      console.error('关闭失败:', error)
      ElMessage.error('操作失败')
    }
  } finally {
    closeLoading.value = false
  }
}

// 打开回复弹窗
const openReplyDialog = () => {
  replyForm.replyType = 1
  replyForm.content = ''
  replyForm.imageFiles = []
  replyVisible.value = true
}

// 回复图片变更
const onReplyImageChange = (file) => {
  replyForm.imageFiles.push(file)
}

// 回复图片移除
const onReplyImageRemove = (file) => {
  const idx = replyForm.imageFiles.indexOf(file)
  if (idx > -1) {
    replyForm.imageFiles.splice(idx, 1)
  }
}

// 提交回复
const submitReply = async () => {
  try {
    await replyFormRef.value.validate()
    replyLoading.value = true

    // 【请求参数位置修复】AdminInterventionController.replyIntervention（AdminInterventionController.java:359-370）
    // 用 @RequestParam 读 interventionNo / replyType / content，另收
    // @RequestParam(required = false) MultipartFile[] images，方法注释明确写着
    // 「接收 multipart/form-data 格式（支持图片文件上传）」。
    // 原写法把三个文本字段放进 params（即拼进请求行 query）：长回复会超出 Tomcat 默认
    // maxHttpHeaderSize=8192 → 请求行过长被直接 400（回复框没有 maxlength，管理员写长回复即中招）。
    // 现改为三个文本字段一起塞进 FormData：multipart 文本部件同样能被 @RequestParam 绑定
    // （实测依据：POST /api/product/searchByImage 用 uni.uploadFile 以 multipart 发
    //  page/size/sortType/priceAscending，后端已进入类型转换并报
    //  "Failed to convert value of type 'java.lang.String' to required type 'java.lang.Boolean'"，
    //  说明文本部件绑定成功、只是布尔值转换失败，那个 bug 已另修），且不受请求行长度限制。
    // URL 保持 /admin/intervention/reply 不变，images 仍是文件部件。
    const formData = new FormData()
    formData.append('interventionNo', currentIntervention.value.interventionNo)
    formData.append('replyType', replyForm.replyType)
    formData.append('content', replyForm.content)
    replyForm.imageFiles.forEach((file) => {
      if (file.raw) {
        formData.append('images', file.raw)
      }
    })

    const res = await request.post('/admin/intervention/reply', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    const response = res.data
    if (response.code === 200) {
      ElMessage.success('回复成功')
      replyVisible.value = false
      // 刷新详情
      const detailRes = await request.get(`/admin/intervention/${currentIntervention.value.interventionNo}`)
      if (detailRes.data.code === 200) {
        const refreshData = detailRes.data.data
        if (refreshData.evidenceImages && typeof refreshData.evidenceImages === 'string') {
          refreshData.evidenceImages = parseImages(refreshData.evidenceImages)
        }
        if (refreshData.applyEvidenceImages && typeof refreshData.applyEvidenceImages === 'string') {
          refreshData.applyEvidenceImages = parseImages(refreshData.applyEvidenceImages)
        }
        if (refreshData.processRecords) {
          refreshData.processRecords.forEach(record => {
            if (record.images && typeof record.images === 'string') {
              record.images = parseImages(record.images)
            }
          })
        }
        currentIntervention.value = refreshData
      }
    } else {
      ElMessage.error(response.message || '回复失败')
    }
  } catch (error) {
    if (error !== false) {
      console.error('回复失败:', error)
      ElMessage.error('操作失败')
    }
  } finally {
    replyLoading.value = false
  }
}

onMounted(() => {
  loadData()
  loadStatistics()
})
</script>

<style scoped>
.intervention-container {
  padding: 20px;
}

.search-card {
  margin-bottom: 16px;
}

.stat-row {
  margin-bottom: 16px;
}

.stat-card {
  text-align: center;
}

.stat-content {
  padding: 10px 0;
}

.stat-value {
  font-size: 28px;
  font-weight: bold;
}

.stat-value.pending {
  color: #e6a23c;
}

.stat-value.processing {
  color: #409eff;
}

.stat-value.completed {
  color: #67c23a;
}

.stat-value.closed {
  color: #909399;
}

.stat-label {
  color: #909399;
  margin-top: 8px;
}

.table-card {
  margin-bottom: 16px;
}

.sub-text {
  font-size: 12px;
  color: #909399;
}

.amount {
  color: #f56c6c;
  font-weight: bold;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.evidence-section {
  margin-top: 20px;
}

.evidence-section h4 {
  margin-bottom: 12px;
  color: #303133;
}

.evidence-img {
  width: 100px;
  height: 100px;
  margin-right: 10px;
  margin-bottom: 10px;
  border-radius: 4px;
}

.process-records {
  margin-top: 20px;
}

.process-records h4 {
  margin-bottom: 12px;
  color: #303133;
}

.record-images {
  margin-top: 10px;
}

.record-img {
  width: 80px;
  height: 80px;
  margin-right: 8px;
  margin-bottom: 8px;
  border-radius: 4px;
}

.reply-action {
  margin-top: 16px;
  text-align: right;
}

.supplement-evidence-section {
  margin-top: 20px;
}

.supplement-evidence-section h4 {
  margin-bottom: 12px;
  color: #303133;
}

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

.upload-tip {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}

.product-name-text {
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  font-size: 13px;
  line-height: 1.4;
}

.image-slot {
  display: flex;
  justify-content: center;
  align-items: center;
  background-color: #f5f7fa;
  color: #909399;
  font-size: 20px;
}
</style>
