<template>
  <div class="refund-container">
    <el-card class="refund-card">
      <template #header>
        <div class="card-header">
          <span>退款管理</span>
          <div class="header-actions">
            <el-button type="primary" size="small" @click="handleBatchRefund" :disabled="selectedRefunds.length === 0">
              批量退款
            </el-button>
          </div>
        </div>
      </template>

      <div class="card-body">
        <!-- 搜索表单 -->
        <el-form :inline="true" :model="searchForm" class="search-form">
          <el-form-item>
            <el-input
              v-model="searchForm.keyword"
              placeholder="退款单号/订单号"
              clearable
              style="width: 200px;"
            />
          </el-form-item>
          <el-form-item>
            <el-select
              style="width: 130px"
              v-model="searchForm.refundStatus"
              placeholder="退款状态"
              clearable
            >
              <el-option label="全部" :value="null" />
              <el-option label="申请中" :value="1" />
              <el-option label="退款中" :value="2" />
              <el-option label="退款成功" :value="3" />
              <el-option label="退款失败" :value="4" />
              <el-option label="已关闭" :value="5" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-select
              style="width: 130px"
              v-model="searchForm.refundType"
              placeholder="退款类型"
              clearable
            >
              <el-option label="全部" :value="null" />
              <el-option label="仅退款" :value="1" />
              <el-option label="退货退款" :value="2" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-date-picker
              v-model="searchForm.dateRange"
              type="daterange"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              value-format="YYYY-MM-DD"
              style="width: 280px;"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleSearch">搜索</el-button>
            <el-button @click="resetSearch">重置</el-button>
          </el-form-item>
        </el-form>

        <!-- 统计卡片 -->
        <div class="stats-row">
          <el-row :gutter="16">
            <el-col :span="4">
              <div class="stat-card">
                <div class="stat-value">{{ statistics.totalCount }}</div>
                <div class="stat-label">总退款单</div>
              </div>
            </el-col>
            <el-col :span="4">
              <div class="stat-card pending">
                <div class="stat-value">{{ statistics.pendingCount }}</div>
                <div class="stat-label">待处理</div>
              </div>
            </el-col>
            <el-col :span="4">
              <div class="stat-card processing">
                <div class="stat-value">{{ statistics.processingCount }}</div>
                <div class="stat-label">退款中</div>
              </div>
            </el-col>
            <el-col :span="4">
              <div class="stat-card success">
                <div class="stat-value">{{ statistics.successCount }}</div>
                <div class="stat-label">已退款</div>
              </div>
            </el-col>
            <el-col :span="4">
              <div class="stat-card failed">
                <div class="stat-value">{{ statistics.failedCount }}</div>
                <div class="stat-label">退款失败</div>
              </div>
            </el-col>
            <el-col :span="4">
              <div class="stat-card">
                <div class="stat-value">¥{{ statistics.totalAmount || 0 }}</div>
                <div class="stat-label">退款总额</div>
              </div>
            </el-col>
          </el-row>
        </div>

        <!-- 表格 -->
        <div class="table-wrapper">
          <el-table
            :data="refundList"
            style="width: 100%"
            v-loading="loading"
            border
            @selection-change="handleSelectionChange"
          >
            <el-table-column type="selection" width="55" />
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column prop="refundNo" label="退款单号" min-width="180" />
            <el-table-column prop="bizOrderNo" label="订单号" min-width="180" />
            <el-table-column label="商品信息" min-width="220">
              <template #default="scope">
                <div class="product-info">
                  <el-image
                    :src="parseProductImageUrl(scope.row.productImage)"
                    style="width: 50px; height: 50px; flex-shrink: 0;"
                    fit="cover"
                  >
                    <template #error>
                      <div class="image-slot" style="width: 50px; height: 50px;">
                        <el-icon><Picture /></el-icon>
                      </div>
                    </template>
                  </el-image>
                  <span class="product-name-text">{{ scope.row.productName || '-' }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="refundAmount" label="退款金额" width="110">
              <template #default="scope">
                <span class="amount">¥{{ scope.row.refundAmount }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="refundTypeDesc" label="退款类型" width="100">
              <template #default="scope">
                <el-tag :type="scope.row.refundType === 1 ? 'info' : 'warning'" size="small">
                  {{ scope.row.refundTypeDesc }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="refundStatusDesc" label="退款状态" width="100">
              <template #default="scope">
                <el-tag :type="getStatusTagType(scope.row.refundStatus)" size="small">
                  {{ scope.row.refundStatusDesc }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="userNickname" label="买家" width="100" />
            <el-table-column prop="sellerNickname" label="卖家" width="100" />
            <el-table-column label="退货物流" width="160">
              <template #default="scope">
                <template v-if="scope.row.refundType === 2">
                  <div v-if="scope.row.returnExpressNo" class="return-logistics-info">
                    <el-tag type="success" size="small">已寄出</el-tag>
                    <div class="express-no">{{ scope.row.returnExpressNo }}</div>
                  </div>
                  <el-tag v-else type="info" size="small">待寄出</el-tag>
                </template>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="申请时间" width="180">
              <template #default="scope">
                {{ formatDateTime(scope.row.createTime) }}
              </template>
            </el-table-column>
            <el-table-column label="操作" width="200" fixed="right">
              <template #default="scope">
                <el-button type="primary" size="small" link @click="viewDetail(scope.row)">
                  详情
                </el-button>
                <el-button
                  v-if="scope.row.refundStatus === 1"
                  type="success"
                  size="small"
                  link
                  @click="handleAudit(scope.row, true)"
                >
                  通过
                </el-button>
                <el-button
                  v-if="scope.row.refundStatus === 1"
                  type="danger"
                  size="small"
                  link
                  @click="handleAudit(scope.row, false)"
                >
                  拒绝
                </el-button>
                <el-button
                  v-if="scope.row.refundStatus === 2 || scope.row.refundStatus === 4"
                  type="warning"
                  size="small"
                  link
                  @click="handleForceRefund(scope.row)"
                >
                  强制退款
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <!-- 分页 -->
        <div class="pagination-container">
          <el-pagination
            v-model:current-page="currentPage"
            v-model:page-size="pageSize"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next, jumper"
            :total="Number(total)"
            background
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
          />
        </div>
      </div>
    </el-card>

    <!-- 退款详情对话框 -->
    <el-dialog v-model="detailDialogVisible" title="退款详情" width="800px">
      <div v-if="currentRefund" class="refund-detail">
        <!-- 商品信息 -->
        <div class="product-detail-section" v-if="currentRefund.productName || currentRefund.productImage">
          <h4>商品信息</h4>
          <div class="product-detail-info">
            <el-image
              :src="parseProductImageUrl(currentRefund.productImage)"
              style="width: 80px; height: 80px; flex-shrink: 0; border-radius: 4px;"
              fit="cover"
            >
              <template #error>
                <div class="image-slot" style="width: 80px; height: 80px;">
                  <el-icon><Picture /></el-icon>
                </div>
              </template>
            </el-image>
            <div class="product-detail-text">
              <div class="product-detail-name">{{ currentRefund.productName || '-' }}</div>
              <div class="product-detail-spec" v-if="currentRefund.productSpec">规格: {{ currentRefund.productSpec }}</div>
              <div class="product-detail-qty" v-if="currentRefund.quantity">数量: {{ currentRefund.quantity }}</div>
            </div>
          </div>
        </div>

        <el-descriptions :column="2" border>
          <el-descriptions-item label="退款单号">{{ currentRefund.refundNo }}</el-descriptions-item>
          <el-descriptions-item label="订单号">
            <el-link type="primary" @click="viewOrderDetail(currentRefund.bizOrderNo)">
              {{ currentRefund.bizOrderNo }}
            </el-link>
          </el-descriptions-item>
          <el-descriptions-item label="退款金额">
            <span class="amount">¥{{ currentRefund.refundAmount }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="退款类型">{{ currentRefund.refundTypeDesc }}</el-descriptions-item>
          <el-descriptions-item label="退款状态">
            <el-tag :type="getStatusTagType(currentRefund.refundStatus)" size="small">
              {{ currentRefund.refundStatusDesc }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="申请时间">{{ formatDateTime(currentRefund.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="买家">{{ currentRefund.userNickname }} ({{ currentRefund.userPhone }})</el-descriptions-item>
          <el-descriptions-item label="卖家">{{ currentRefund.sellerNickname }} ({{ currentRefund.sellerPhone }})</el-descriptions-item>
          <el-descriptions-item label="退款原因" :span="2">{{ currentRefund.refundReason || '-' }}</el-descriptions-item>
          <el-descriptions-item label="退款说明" :span="2">{{ currentRefund.description || '-' }}</el-descriptions-item>
          <el-descriptions-item label="卖家回复" :span="2">{{ currentRefund.sellerResponse || '-' }}</el-descriptions-item>
          <el-descriptions-item label="审核备注" :span="2">{{ currentRefund.auditRemark || '-' }}</el-descriptions-item>
        </el-descriptions>

        <!-- 平台介入/判决信息 -->
        <div class="intervention-section" v-if="currentRefund.interventionNo">
          <h4>平台介入</h4>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="介入编号">{{ currentRefund.interventionNo }}</el-descriptions-item>
            <el-descriptions-item label="介入状态">
              <el-tag :type="getInterventionStatusType(currentRefund.interventionStatus)" size="small">
                {{ getInterventionStatusText(currentRefund.interventionStatus) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="判决结果" v-if="currentRefund.judgmentResult">
              <el-tag :type="getJudgmentResultType(currentRefund.judgmentResult)" size="small">
                {{ currentRefund.judgmentResultText || '已判决' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="判决退款金额" v-if="currentRefund.judgmentResult === 3 && currentRefund.compensationAmount">
              <span class="amount">¥{{ currentRefund.compensationAmount }}</span>
              <el-tag type="warning" size="small" style="margin-left: 8px">部分退款</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="判决说明" :span="2" v-if="currentRefund.judgmentDesc">
              {{ currentRefund.judgmentDesc }}
            </el-descriptions-item>
            <el-descriptions-item label="判决时间" v-if="currentRefund.judgmentTime">
              {{ currentRefund.judgmentTime }}
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <!-- 证据图片 -->
        <div v-if="currentRefund.evidenceImages" class="evidence-section">
          <h4>证据图片</h4>
          <div class="evidence-images">
            <el-image
              v-for="(img, index) in parseImages(currentRefund.evidenceImages)"
              :key="index"
              :src="img"
              style="width: 100px; height: 100px; margin: 4px;"
              fit="cover"
              :preview-src-list="parseImages(currentRefund.evidenceImages)"
            />
          </div>
        </div>

        <!-- 卖家凭证 -->
        <div v-if="currentRefund.sellerEvidenceImages" class="evidence-section">
          <h4>卖家凭证</h4>
          <div class="evidence-images">
            <el-image
              v-for="(img, index) in parseImages(currentRefund.sellerEvidenceImages)"
              :key="'seller-' + index"
              :src="img"
              style="width: 100px; height: 100px; margin: 4px;"
              fit="cover"
              :preview-src-list="parseImages(currentRefund.sellerEvidenceImages)"
            />
          </div>
        </div>

        <!-- 买卖双方补充凭证 -->
        <div v-if="currentRefund.refundEvidenceList?.length" class="supplement-evidence-section">
          <h4>补充凭证材料 ({{ currentRefund.refundEvidenceList.length }})</h4>
          <el-timeline>
            <el-timeline-item
              v-for="evidence in currentRefund.refundEvidenceList"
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
      </div>
      <template #footer>
        <el-button @click="detailDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 审核对话框 -->
    <el-dialog v-model="auditDialogVisible" :title="auditApproved ? '审核通过' : '审核拒绝'" width="500px">
      <el-form :model="auditForm" label-width="100px">
        <el-form-item label="退款单号">{{ auditForm.refundNo }}</el-form-item>
        <el-form-item label="申请金额">¥{{ auditForm.originalAmount }}</el-form-item>
        <el-form-item v-if="auditApproved" label="实际退款金额">
          <el-input-number
            v-model="auditForm.refundAmount"
            :min="0.01"
            :max="auditForm.originalAmount"
            :precision="2"
            :step="0.01"
            style="width: 200px"
          />
          <span v-if="auditForm.refundAmount < auditForm.originalAmount" style="color: #ff9900; margin-left: 8px; font-size: 12px;">部分退款</span>
        </el-form-item>
        <el-form-item label="审核备注">
          <el-input
            v-model="auditForm.auditRemark"
            type="textarea"
            :rows="3"
            :placeholder="auditApproved ? '请输入审核备注（选填）' : '请输入拒绝原因（必填）'"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditDialogVisible = false">取消</el-button>
        <el-button :type="auditApproved ? 'success' : 'danger'" @click="submitAudit">
          {{ auditApproved ? '确认通过' : '确认拒绝' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 强制退款对话框 -->
    <el-dialog v-model="forceRefundDialogVisible" title="强制退款" width="500px">
      <el-form :model="forceRefundForm" label-width="100px">
        <el-form-item label="退款单号">{{ forceRefundForm.refundNo }}</el-form-item>
        <el-form-item label="原退款金额">¥{{ forceRefundForm.originalAmount }}</el-form-item>
        <el-form-item label="实际退款金额">
          <el-input-number
            v-model="forceRefundForm.refundAmount"
            :min="0.01"
            :max="forceRefundForm.maxAmount"
            :precision="2"
            :step="0.01"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input
            v-model="forceRefundForm.remark"
            type="textarea"
            :rows="3"
            placeholder="请输入强制退款原因"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="forceRefundDialogVisible = false">取消</el-button>
        <el-button type="warning" @click="submitForceRefund">确认退款</el-button>
      </template>
    </el-dialog>

    <!-- 订单详情弹窗 -->
    <OrderDetailDialog
      v-model="orderDetailVisible"
      :order-no="selectedOrderNo"
    />
  </div>
</template>

<script>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Picture } from '@element-plus/icons-vue'
import request from '@/utils/request'
import { getBaseURL } from '@/config/env'
import OrderDetailDialog from '@/components/OrderDetailDialog.vue'

export default {
  name: 'RefundManagement',
  components: {
    OrderDetailDialog,
    Picture
  },
  setup() {
    const loading = ref(false)
    const refundList = ref([])
    const currentPage = ref(1)
    const pageSize = ref(10)
    const total = ref(0)
    const selectedRefunds = ref([])

    const searchForm = reactive({
      keyword: '',
      refundStatus: null,
      refundType: null,
      dateRange: null
    })

    const statistics = reactive({
      totalCount: 0,
      pendingCount: 0,
      processingCount: 0,
      successCount: 0,
      failedCount: 0,
      closedCount: 0,
      totalAmount: 0
    })

    // 详情对话框
    const detailDialogVisible = ref(false)
    const currentRefund = ref(null)

    // 审核对话框
    const auditDialogVisible = ref(false)
    const auditApproved = ref(true)
    const auditForm = reactive({
      refundNo: '',
      refundAmount: 0,
      originalAmount: 0,
      auditRemark: ''
    })

    // 强制退款对话框
    const forceRefundDialogVisible = ref(false)
    const forceRefundForm = reactive({
      refundNo: '',
      originalAmount: 0,
      refundAmount: 0,
      maxAmount: 0,
      remark: ''
    })

    // 订单详情弹窗
    const orderDetailVisible = ref(false)
    const selectedOrderNo = ref('')

    // 查看订单详情
    const viewOrderDetail = (orderNo) => {
      if (orderNo) {
        selectedOrderNo.value = orderNo
        orderDetailVisible.value = true
      }
    }

    const getStatusTagType = (status) => {
      const types = {
        1: 'warning',  // 申请中
        2: 'info',     // 退款中
        3: 'success',  // 退款成功
        4: 'danger',   // 退款失败
        5: 'info'      // 已关闭
      }
      return types[status] || 'info'
    }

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

    // 介入状态文本
    const getInterventionStatusText = (status) => {
      const statusMap = { 0: '待受理', 1: '处理中', 2: '待判决', 3: '已判决', 4: '已关闭' }
      return statusMap[status] || '未知'
    }

    // 介入状态标签类型
    const getInterventionStatusType = (status) => {
      const tagMap = { 0: 'info', 1: 'primary', 2: 'warning', 3: 'success', 4: 'info' }
      return tagMap[status] || 'info'
    }

    // 判决结果标签类型
    const getJudgmentResultType = (result) => {
      const tagMap = { 1: 'success', 2: 'danger', 3: 'warning', 4: 'success' }
      return tagMap[result] || 'info'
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

    // 格式化日期时间
    const formatDateTime = (dateTime) => {
      if (!dateTime) return '-'
      // 兼容数组格式 [year, month, day, hour, minute, second]
      if (Array.isArray(dateTime)) {
        const [y, m, d, h = 0, mi = 0, s = 0] = dateTime
        return `${y}-${String(m).padStart(2, '0')}-${String(d).padStart(2, '0')} ${String(h).padStart(2, '0')}:${String(mi).padStart(2, '0')}:${String(s).padStart(2, '0')}`
      }
      // 字符串格式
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

    const fetchRefundList = async () => {
      loading.value = true
      try {
        const params = {
          page: currentPage.value,
          pageSize: pageSize.value
        }
        if (searchForm.keyword) {
          if (searchForm.keyword.startsWith('REF')) {
            params.refundNo = searchForm.keyword
          } else {
            params.bizOrderNo = searchForm.keyword
          }
        }
        if (searchForm.refundStatus) params.refundStatus = searchForm.refundStatus
        if (searchForm.refundType) params.refundType = searchForm.refundType
        if (searchForm.dateRange && searchForm.dateRange.length === 2) {
          params.startTime = searchForm.dateRange[0] + ' 00:00:00'
          params.endTime = searchForm.dateRange[1] + ' 23:59:59'
        }

        const res = await request.get('/admin/refund/list', { params })
        if (res.data.code === 200) {
          refundList.value = res.data.data.items || res.data.data.list || []
          total.value = res.data.data.total || 0
        }
      } catch (error) {
        console.error('获取退款列表失败:', error)
        ElMessage.error('获取退款列表失败')
      } finally {
        loading.value = false
      }
    }

    const fetchStatistics = async () => {
      try {
        const res = await request.get('/admin/refund/statistics')
        if (res.data.code === 200 && res.data.data) {
          Object.assign(statistics, res.data.data)
        }
      } catch (error) {
        console.error('获取退款统计失败:', error)
      }
    }

    const handleSearch = () => {
      currentPage.value = 1
      fetchRefundList()
    }

    const resetSearch = () => {
      searchForm.keyword = ''
      searchForm.refundStatus = null
      searchForm.refundType = null
      searchForm.dateRange = null
      handleSearch()
    }

    const handleSizeChange = (val) => {
      pageSize.value = val
      fetchRefundList()
    }

    const handleCurrentChange = (val) => {
      currentPage.value = val
      fetchRefundList()
    }

    const handleSelectionChange = (selection) => {
      selectedRefunds.value = selection
    }

    const viewDetail = async (row) => {
      try {
        const res = await request.get(`/admin/refund/${row.refundNo}`)
        if (res.data.code === 200) {
          currentRefund.value = res.data.data
          detailDialogVisible.value = true
        }
      } catch (error) {
        ElMessage.error('获取退款详情失败')
      }
    }

    const handleAudit = (row, approved) => {
      auditApproved.value = approved
      auditForm.refundNo = row.refundNo
      auditForm.refundAmount = row.refundAmount
      auditForm.originalAmount = row.refundAmount
      auditForm.auditRemark = ''
      auditDialogVisible.value = true
    }

    const submitAudit = async () => {
      if (!auditApproved.value && !auditForm.auditRemark.trim()) {
        ElMessage.warning('请填写拒绝原因')
        return
      }
      try {
        const params = {
          refundNo: auditForm.refundNo,
          approved: auditApproved.value,
          auditRemark: auditForm.auditRemark
        }
        // 审核通过且金额有调整时，传递实际退款金额
        if (auditApproved.value && auditForm.refundAmount !== auditForm.originalAmount) {
          params.refundAmount = auditForm.refundAmount
        }
        const res = await request.post('/admin/refund/audit', params)
        if (res.data.code === 200) {
          ElMessage.success(auditApproved.value ? '审核通过' : '审核拒绝')
          auditDialogVisible.value = false
          fetchRefundList()
          fetchStatistics()
        } else {
          ElMessage.error(res.data.message || '操作失败')
        }
      } catch (error) {
        ElMessage.error('操作失败')
      }
    }

    const handleForceRefund = (row) => {
      forceRefundForm.refundNo = row.refundNo
      forceRefundForm.originalAmount = row.refundAmount
      forceRefundForm.refundAmount = row.refundAmount
      forceRefundForm.maxAmount = row.orderTotalAmount - (row.orderRefundedAmount || 0)
      forceRefundForm.remark = ''
      forceRefundDialogVisible.value = true
    }

    const submitForceRefund = async () => {
      if (!forceRefundForm.remark.trim()) {
        ElMessage.warning('请填写强制退款原因')
        return
      }
      try {
        const res = await request.post('/admin/refund/execute', {
          refundNo: forceRefundForm.refundNo,
          refundAmount: forceRefundForm.refundAmount,
          remark: forceRefundForm.remark
        })
        if (res.data.code === 200) {
          ElMessage.success('强制退款已提交')
          forceRefundDialogVisible.value = false
          fetchRefundList()
          fetchStatistics()
        } else {
          ElMessage.error(res.data.message || '操作失败')
        }
      } catch (error) {
        ElMessage.error('操作失败')
      }
    }

    const handleBatchRefund = async () => {
      const pendingRefunds = selectedRefunds.value.filter(r => r.refundStatus === 1 || r.refundStatus === 2)
      if (pendingRefunds.length === 0) {
        ElMessage.warning('请选择待处理的退款单')
        return
      }

      try {
        await ElMessageBox.confirm(
          `确定要批量执行 ${pendingRefunds.length} 笔退款吗？`,
          '批量退款确认',
          { type: 'warning' }
        )

        const res = await request.post('/admin/refund/batch-execute', {
          refundNos: pendingRefunds.map(r => r.refundNo)
        })
        if (res.data.code === 200) {
          ElMessage.success(`成功处理 ${res.data.data.successCount} 笔退款`)
          fetchRefundList()
          fetchStatistics()
        }
      } catch (error) {
        if (error !== 'cancel') {
          ElMessage.error('批量退款失败')
        }
      }
    }

    onMounted(() => {
      fetchRefundList()
      fetchStatistics()
    })

    return {
      loading,
      refundList,
      currentPage,
      pageSize,
      total,
      selectedRefunds,
      searchForm,
      statistics,
      detailDialogVisible,
      currentRefund,
      auditDialogVisible,
      auditApproved,
      auditForm,
      forceRefundDialogVisible,
      forceRefundForm,
      orderDetailVisible,
      selectedOrderNo,
      getStatusTagType,
      parseImages,
      parseProductImageUrl,
      formatDateTime,
      getInterventionStatusText,
      getInterventionStatusType,
      getJudgmentResultType,
      handleSearch,
      resetSearch,
      handleSizeChange,
      handleCurrentChange,
      handleSelectionChange,
      viewDetail,
      viewOrderDetail,
      handleAudit,
      submitAudit,
      handleForceRefund,
      submitForceRefund,
      handleBatchRefund
    }
  }
}
</script>

<style lang="scss" scoped>
.refund-container {
  padding: 20px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.search-form {
  margin-bottom: 20px;
}

.stats-row {
  margin-bottom: 20px;
}

.stat-card {
  background: #f5f7fa;
  border-radius: 8px;
  padding: 16px;
  text-align: center;

  &.pending {
    background: #fef0e6;
  }
  &.processing {
    background: #e6f4ff;
  }
  &.success {
    background: #e6f9e6;
  }
  &.failed {
    background: #fee6e6;
  }

  .stat-value {
    font-size: 24px;
    font-weight: bold;
    color: #303133;
  }

  .stat-label {
    font-size: 12px;
    color: #909399;
    margin-top: 4px;
  }
}

.table-wrapper {
  margin-bottom: 20px;
}

.pagination-container {
  display: flex;
  justify-content: flex-end;
}

.product-info {
  display: flex;
  align-items: center;
  gap: 8px;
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

.amount {
  color: #f56c6c;
  font-weight: bold;
}

.return-logistics-info {
  .express-no {
    font-size: 12px;
    color: #606266;
    margin-top: 4px;
    word-break: break-all;
  }
}

.refund-detail {
  .product-detail-section {
    margin-bottom: 20px;

    h4 {
      margin-bottom: 10px;
      color: #303133;
      font-size: 15px;
      border-left: 3px solid #409eff;
      padding-left: 10px;
    }

    .product-detail-info {
      display: flex;
      gap: 12px;
      padding: 12px;
      background: #f5f7fa;
      border-radius: 6px;
    }

    .product-detail-text {
      display: flex;
      flex-direction: column;
      justify-content: center;
      gap: 4px;
    }

    .product-detail-name {
      font-size: 14px;
      font-weight: 500;
      color: #303133;
    }

    .product-detail-spec,
    .product-detail-qty {
      font-size: 12px;
      color: #909399;
    }
  }

  .evidence-section {
    margin-top: 20px;

    h4 {
      margin-bottom: 10px;
      color: #303133;
    }

    .evidence-images {
      display: flex;
      flex-wrap: wrap;
    }
  }

  .intervention-section {
    margin-top: 20px;

    h4 {
      margin-bottom: 10px;
      color: #303133;
      font-size: 15px;
      border-left: 3px solid #e6a23c;
      padding-left: 10px;
    }
  }

  .supplement-evidence-section {
    margin-top: 20px;

    h4 {
      margin-bottom: 10px;
      color: #303133;
      font-size: 15px;
      border-left: 3px solid #409eff;
      padding-left: 10px;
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
