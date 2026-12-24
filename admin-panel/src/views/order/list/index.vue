<template>
  <div class="order-container">
    <el-card class="order-card">
      <template #header>
        <div class="card-header">
          <span>订单列表</span>
          <el-button type="success" size="small" @click="handleExportOrders" :disabled="orderList.length === 0">
            导出订单
          </el-button>
        </div>
      </template>

      <div class="card-body">
        <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item>
          <el-input
            v-model="searchForm.keyword"
            placeholder="订单号/用户名/手机号/微信交易单号"
            clearable
            style="width: 320px;"
          />
        </el-form-item>
        <el-form-item>
          <el-select
            style="width: 130px"
            v-model="searchForm.orderStatus"
            placeholder="订单状态"
            clearable
          >
            <el-option label="全部" :value="null" />
            <el-option label="待付款" :value="0" />
            <el-option label="待发货" :value="1" />
            <el-option label="待收货" :value="2" />
            <el-option label="已完成" :value="3" />
            <el-option label="已取消" :value="4" />
            <el-option label="退款申请中" :value="5" />
            <el-option label="退款中" :value="6" />
            <el-option label="已退款" :value="7" />
            <el-option label="退货申请中" :value="8" />
            <el-option label="退货中" :value="9" />
            <el-option label="退货退款中" :value="10" />
            <el-option label="退货完成" :value="11" />
            <el-option label="平台介入中" :value="12" />
            <el-option label="平台判决中" :value="13" />
            <el-option label="平台判决完成" :value="14" />
            <el-option label="交易关闭" :value="15" />
            <el-option label="超时取消" :value="16" />
            <el-option label="部分退款" :value="17" />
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

        <div class="table-wrapper">
          <el-table :data="orderList" style="width: 100%" v-loading="loading" border>
        <el-table-column prop="id" label="订单ID" width="80" />
        <el-table-column prop="orderNo" label="订单号" min-width="180" />
        <el-table-column prop="buyerNickname" label="买家" width="120" />
        <el-table-column prop="sellerNickname" label="卖家" width="120" />
        <el-table-column label="商品信息" min-width="220">
          <template #default="scope">
            <div style="display: flex; align-items: center; gap: 8px;">
              <el-image
                style="width: 40px; height: 40px; flex-shrink: 0;"
                :src="parseProductImageUrl(scope.row.productImage)"
                fit="cover"
              >
                <template #error>
                  <div class="image-slot" style="width: 40px; height: 40px;">
                    <el-icon><Picture /></el-icon>
                  </div>
                </template>
              </el-image>
              <span class="product-name-text">{{ scope.row.productName || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="totalAmount" label="订单金额" width="110">
          <template #default="scope"> ¥{{ scope.row.totalAmount }} </template>
        </el-table-column>
        <el-table-column label="退款金额" width="110">
          <template #default="scope">
            <span v-if="scope.row.refundAmount" class="refund-amount">¥{{ scope.row.refundAmount }}</span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="orderStatus" label="订单状态" width="100">
          <template #default="scope">
            <el-tag :type="getStatusTagType(scope.row.orderStatus)" size="small">
              {{ getOrderStatusText(scope.row.orderStatus, scope.row) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="支付方式" width="120">
          <template #default="scope">
            <div>{{ formatPayType(scope.row.payType) || formatPayMethod(scope.row.payMethod) || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="支付状态" width="100">
          <template #default="scope">
            <el-tag :type="getPayStatusTagType(scope.row.payStatus)" size="small">
              {{ formatPayStatus(scope.row.payStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="下单时间" width="180" />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="scope">
            <el-button type="primary" size="small" link @click="viewDetail(scope.row)">
              查看详情
            </el-button>
            <el-button
              v-if="scope.row.orderStatus === 1"
              type="success"
              size="small"
              link
              @click="handleShipOrder(scope.row)"
            >
              发货
            </el-button>
            <el-button
              v-if="scope.row.orderStatus === 0"
              type="danger"
              size="small"
              link
              @click="handleCancelOrder(scope.row)"
            >
              取消
            </el-button>
          </template>
        </el-table-column>
      </el-table>
        </div>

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

    <!-- 订单详情对话框 -->
    <el-dialog v-model="detailDialogVisible" title="订单详情" width="900px">
      <div v-if="currentOrder" class="order-detail">

        <div class="detail-section">
          <h3>订单信息</h3>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="订单ID">
              {{ currentOrder.id }}
            </el-descriptions-item>
            <el-descriptions-item label="订单号">
              {{ currentOrder.orderNo }}
            </el-descriptions-item>
            <el-descriptions-item label="订单状态">
              <el-tag :type="getStatusTagType(currentOrder.orderStatus)" size="small">
                {{ getOrderStatusText(currentOrder.orderStatus, currentOrder) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="支付状态">
              <el-tag :type="getPayStatusTagType(currentOrder.payStatus)" size="small">
                {{ formatPayStatus(currentOrder.payStatus) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="下单时间">
              {{ currentOrder.createTime }}
            </el-descriptions-item>
            <el-descriptions-item label="更新时间">
              {{ currentOrder.updateTime }}
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="detail-section">
          <h3>交易双方</h3>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="买家昵称">
              {{ currentOrder.buyerNickname || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="买家ID">
              {{ currentOrder.buyerId }}
            </el-descriptions-item>
            <el-descriptions-item label="卖家昵称">
              {{ currentOrder.sellerNickname || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="卖家ID">
              {{ currentOrder.sellerId }}
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="detail-section">
          <h3>收货信息</h3>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="收货人">
              {{ getReceiverName() }}
            </el-descriptions-item>
            <el-descriptions-item label="联系电话">
              {{ currentOrder.phone || getReceiverPhone() }}
            </el-descriptions-item>
            <el-descriptions-item label="收货地址" :span="2">
              {{ currentOrder.address || getReceiverAddress() }}
            </el-descriptions-item>
            <el-descriptions-item label="买家留言" :span="2">
              <div class="remark-content">
                {{ currentOrder.remark || '-' }}
              </div>
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="detail-section">
          <h3>支付信息</h3>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="支付方式">
              {{ formatPayType(currentOrder.payType) || formatPayMethod(currentOrder.payMethod) || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="支付渠道">
              {{ formatPayMethod(currentOrder.payMethod) || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="支付时间">
              {{ currentOrder.payTime || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="支付订单号">
              <span v-if="currentOrder.payOrderNo" class="transaction-id">
                {{ currentOrder.payOrderNo }}
              </span>
              <span v-else>-</span>
            </el-descriptions-item>
            <el-descriptions-item label="汇付流水号">
              <span v-if="currentOrder.thirdPayNo" class="transaction-id">
                {{ currentOrder.thirdPayNo }}
              </span>
              <span v-else>-</span>
            </el-descriptions-item>
            <el-descriptions-item label="微信交易单号">
              <span v-if="currentOrder.channelTradeNo" class="transaction-id">
                {{ currentOrder.channelTradeNo }}
              </span>
              <span v-else>-</span>
            </el-descriptions-item>
            <el-descriptions-item label="商户单号">
              <span v-if="currentOrder.partyOrderId" class="transaction-id">
                {{ currentOrder.partyOrderId }}
              </span>
              <span v-else>-</span>
            </el-descriptions-item>
            <el-descriptions-item label="消费者实付">
              <span v-if="currentOrder.payAmt != null" class="pay-amount">¥{{ currentOrder.payAmt }}</span>
              <span v-else>-</span>
            </el-descriptions-item>
            <el-descriptions-item label="手续费">
              <span v-if="currentOrder.feeAmount != null" class="fee-amount">¥{{ currentOrder.feeAmount }}</span>
              <span v-else>-</span>
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="detail-section" v-if="currentOrder.orderStatus >= 2">
          <h3>物流信息</h3>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="物流公司">
              {{ currentOrder.logisticsCompany || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="物流单号">
              <el-link
                v-if="currentOrder.trackingNumber"
                type="primary"
                :underline="false"
                @click="handleTrackingQuery(currentOrder.trackingNumber)"
              >
                {{ currentOrder.trackingNumber }}
              </el-link>
              <span v-else>-</span>
            </el-descriptions-item>
            <el-descriptions-item label="发货时间">
              {{ currentOrder.shipTime || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="收货时间">
              {{ currentOrder.receiveTime || currentOrder.confirmTime || '-' }}
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <!-- 退货物流信息 -->
        <div class="detail-section" v-if="currentOrder.refundType === 2 && currentOrder.returnExpressNo">
          <h3>退货物流</h3>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="退款单号">
              {{ currentOrder.refundNo || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="退款状态">
              <el-tag :type="getRefundStatusTagType(currentOrder.refundStatus)" size="small">
                {{ getRefundStatusText(currentOrder.refundStatus) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="快递公司">
              {{ currentOrder.returnExpressCompany || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="快递单号">
              <span class="transaction-id">{{ currentOrder.returnExpressNo }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="寄出时间">
              {{ currentOrder.returnShipTime || '-' }}
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <!-- 退款信息 -->
        <div class="detail-section" v-if="currentOrder.refundNo">
          <h3>退款信息</h3>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="退款单号">{{ currentOrder.refundNo }}</el-descriptions-item>
            <el-descriptions-item label="退款状态">
              <el-tag :type="getRefundStatusTagType(currentOrder.refundStatus)" size="small">
                {{ getRefundStatusText(currentOrder.refundStatus) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="退款类型">
              {{ currentOrder.refundType === 1 ? '仅退款' : currentOrder.refundType === 2 ? '退货退款' : '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="退款金额">
              <span class="amount">¥{{ currentOrder.refundAmount }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="退款原因" :span="2">{{ currentOrder.refundReason || '-' }}</el-descriptions-item>
            <el-descriptions-item label="退款说明" :span="2">{{ currentOrder.refundDescription || '-' }}</el-descriptions-item>
          </el-descriptions>
        </div>

        <!-- 平台介入/判决 -->
        <div class="detail-section" v-if="currentOrder.interventionNo">
          <h3>平台介入</h3>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="介入编号">{{ currentOrder.interventionNo }}</el-descriptions-item>
            <el-descriptions-item label="介入状态">
              <el-tag :type="getInterventionStatusType(currentOrder.interventionStatus)" size="small">
                {{ getInterventionStatusText(currentOrder.interventionStatus) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="判决结果" v-if="currentOrder.judgmentResult">
              <el-tag :type="getJudgmentResultType(currentOrder.judgmentResult)" size="small">
                {{ currentOrder.judgmentResultText || getJudgmentResultText(currentOrder.judgmentResult) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="判决退款金额" v-if="currentOrder.judgmentResult === 3 && currentOrder.compensationAmount">
              <span class="amount">¥{{ currentOrder.compensationAmount }}</span>
              <el-tag type="warning" size="small" style="margin-left: 8px">部分退款</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="判决说明" :span="2" v-if="currentOrder.judgmentDesc">
              {{ currentOrder.judgmentDesc }}
            </el-descriptions-item>
            <el-descriptions-item label="判决时间" v-if="currentOrder.judgmentTime">
              {{ currentOrder.judgmentTime }}
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="detail-section">
          <h3>商品明细</h3>
          <el-table :data="currentOrder.orderItems || []" border>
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

        <div class="detail-section amount-section">
          <div class="amount-item">
            <span>商品总额：</span>
            <span>¥{{ currentOrder.totalAmount || 0 }}</span>
          </div>
          <div class="amount-item" v-if="currentOrder.discountAmount && currentOrder.discountAmount > 0">
            <span>优惠金额：</span>
            <span class="discount">-¥{{ currentOrder.discountAmount }}</span>
          </div>
          <div class="amount-item" v-if="currentOrder.shippingFee && currentOrder.shippingFee > 0">
            <span>运费：</span>
            <span>¥{{ currentOrder.shippingFee }}</span>
          </div>
          <div class="amount-item total">
            <span>实付金额：</span>
            <span>¥{{ currentOrder.actualAmount || currentOrder.totalAmount || 0 }}</span>
          </div>
        </div>

        <div class="detail-section" v-if="currentOrder.orderStatus >= 3 || currentOrder.orderStatus === 4">
          <h3>订单时间线</h3>
          <el-timeline>
            <el-timeline-item
              v-if="currentOrder.createTime"
              timestamp="创建订单"
              placement="top"
            >
              {{ currentOrder.createTime }}
            </el-timeline-item>
            <el-timeline-item
              v-if="currentOrder.payTime"
              timestamp="支付成功"
              placement="top"
              type="success"
            >
              {{ currentOrder.payTime }}
            </el-timeline-item>
            <el-timeline-item
              v-if="currentOrder.shipTime"
              timestamp="订单发货"
              placement="top"
              type="primary"
            >
              {{ currentOrder.shipTime }}
            </el-timeline-item>
            <el-timeline-item
              v-if="currentOrder.receiveTime || currentOrder.confirmTime"
              timestamp="确认收货"
              placement="top"
              type="success"
            >
              {{ currentOrder.receiveTime || currentOrder.confirmTime }}
            </el-timeline-item>
            <el-timeline-item
              v-if="currentOrder.cancelTime"
              timestamp="订单取消"
              placement="top"
              type="danger"
            >
              {{ currentOrder.cancelTime }}
              <div v-if="currentOrder.cancelReason" class="cancel-reason">
                取消原因: {{ currentOrder.cancelReason }}
              </div>
            </el-timeline-item>
          </el-timeline>
        </div>
      </div>

      <template #footer>
        <span class="dialog-footer">
          <el-button @click="detailDialogVisible = false">关闭</el-button>
          <el-button
            v-if="currentOrder && currentOrder.orderStatus === 1"
            type="primary"
            @click="handleShipOrderInDialog"
          >
            确认发货
          </el-button>
          <el-button
            v-if="currentOrder && currentOrder.orderStatus === 0"
            type="danger"
            @click="handleCancelOrderInDialog"
          >
            取消订单
          </el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 发货对话框 -->
    <el-dialog v-model="shipDialogVisible" title="订单发货" width="500px" @open="loadDeliveryList">
      <el-form
        :model="shipForm"
        ref="shipFormRef"
        label-width="100px"
        :rules="shipRules"
      >
        <el-form-item label="订单号">
          <el-input v-model="shipForm.orderNo" disabled />
        </el-form-item>
        <el-form-item label="物流公司" prop="logisticsCompany">
          <el-select
            v-model="shipForm.logisticsCompany"
            style="width: 100%"
            placeholder="请选择物流公司"
            @change="handleDeliveryChange"
          >
            <el-option
              v-for="item in deliveryList"
              :key="item.deliveryId"
              :label="item.deliveryName"
              :value="item.deliveryName"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="物流单号" prop="trackingNumber">
          <el-input
            v-model="shipForm.trackingNumber"
            placeholder="请输入物流单号"
          />
        </el-form-item>
        <el-form-item label="发货备注">
          <el-input
            v-model="shipForm.shipRemark"
            type="textarea"
            :rows="3"
            placeholder="可选填写发货备注"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="shipDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="confirmShipOrder" :loading="shipping">
            {{ shipping ? '发货中...' : '确认发货' }}
          </el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 取消订单对话框 -->
    <el-dialog v-model="cancelDialogVisible" title="取消订单" width="500px">
      <el-form :model="cancelForm" ref="cancelFormRef" label-width="100px" :rules="cancelRules">
        <el-form-item label="订单号">
          <el-input v-model="cancelForm.orderNo" disabled />
        </el-form-item>
        <el-form-item label="取消原因" prop="reason">
          <el-input
            v-model="cancelForm.reason"
            type="textarea"
            :rows="4"
            placeholder="请输入取消原因"
            maxlength="200"
            show-word-limit
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelDialogVisible = false">取消</el-button>
          <el-button type="danger" @click="confirmCancelOrder" :loading="canceling">
            {{ canceling ? '取消中...' : '确认取消订单' }}
          </el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 物流查询对话框 -->
    <el-dialog v-model="logisticsDialogVisible" title="物流信息" width="600px">
      <div v-loading="logisticsLoading">
        <div class="logistics-header">
          <div class="logistics-info">
            <span class="label">物流公司：</span>
            <span class="value">{{ logisticsInfo.company || '-' }}</span>
          </div>
          <div class="logistics-info">
            <span class="label">物流单号：</span>
            <span class="value">{{ logisticsInfo.trackingNumber || '-' }}</span>
          </div>
        </div>

        <el-divider />

        <div v-if="logisticsInfo.timeline && logisticsInfo.timeline.length > 0">
          <el-timeline>
            <el-timeline-item
              v-for="(item, index) in logisticsInfo.timeline"
              :key="index"
              :timestamp="item.time"
              placement="top"
              :type="index === 0 ? 'primary' : ''"
            >
              {{ item.context }}
            </el-timeline-item>
          </el-timeline>
        </div>
        <el-empty v-else description="暂无物流轨迹信息" />
      </div>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="logisticsDialogVisible = false">关闭</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from "vue"
import { getOrderList, getOrderDetail, shipOrder, cancelOrder, queryLogisticsByNo, getDeliveryList, queryLogisticsDetail } from "@/api"
import { ElMessage, ElMessageBox } from "element-plus"
import { Picture } from '@element-plus/icons-vue'
import { getBaseURL } from '@/config/env'
import * as XLSX from 'xlsx'

// 查询表单
const searchForm = reactive({
  keyword: "",
  orderStatus: null,
  dateRange: [],
})

// 分页参数
const currentPage = ref(1)
const pageSize = ref(20)
const total = ref(0)
const loading = ref(false)
const orderList = ref([])

// 订单详情
const detailDialogVisible = ref(false)
const currentOrder = ref(null)

// 发货相关
const shipDialogVisible = ref(false)
const shipFormRef = ref(null)
const shipping = ref(false)
const deliveryList = ref([])  // 微信快递公司列表
const shipForm = reactive({
  id: null,
  orderNo: "",
  logisticsCompany: "",
  deliveryId: "",             // 微信运力公司编码
  trackingNumber: "",
  shipRemark: "",
})

const shipRules = {
  logisticsCompany: [
    { required: true, message: "请选择物流公司", trigger: "change" },
  ],
  trackingNumber: [
    { required: true, message: "请输入物流单号", trigger: "blur" },
    { min: 6, message: "物流单号长度不能小于6位", trigger: "blur" },
  ],
}

// 取消订单相关
const cancelDialogVisible = ref(false)
const cancelFormRef = ref(null)
const canceling = ref(false)
const cancelForm = reactive({
  id: null,
  orderNo: "",
  reason: "",
})

const cancelRules = {
  reason: [
    { required: true, message: "请输入取消原因", trigger: "blur" },
    { min: 5, max: 200, message: "原因长度在 5 到 200 个字符", trigger: "blur" },
  ],
}

// 物流查询弹窗相关
const logisticsDialogVisible = ref(false)
const logisticsLoading = ref(false)
const logisticsInfo = reactive({
  company: '',
  trackingNumber: '',
  timeline: []
})

// 获取订单状态文本 (完整17态: 0-16，状态9根据returnExpressNo细分)
const getOrderStatusText = (status, row) => {
  // 状态9: 根据退货物流单号区分"退货中(待寄出)"和"买家已退货"
  if (status === 9 && row) {
    return row.returnExpressNo ? '买家已退货' : '退货中(待寄出)'
  }
  const statusMap = {
    0: '待付款',
    1: '待发货',
    2: '待收货',
    3: '已完成',
    4: '已取消',
    5: '退款申请中',
    6: '退款中',
    7: '已退款',
    8: '退货申请中',
    9: '退货中',
    10: '退货退款中',
    11: '退货完成',
    12: '平台介入中',
    13: '平台判决中',
    14: '平台判决完成',
    15: '交易关闭',
    16: '超时取消',
    17: '部分退款'
  }
  return statusMap[status] || '未知'
}

// 获取订单状态对应的标签类型 (完整18态: 0-17)
const getStatusTagType = (status) => {
  const statusMap = {
    0: 'warning',   // 待付款 - 橙色
    1: 'primary',   // 待发货 - 蓝色
    2: 'info',      // 待收货 - 灰色
    3: 'success',   // 已完成 - 绿色
    4: 'info',      // 已取消 - 灰色
    5: 'warning',   // 退款申请中 - 橙色
    6: 'warning',   // 退款中 - 橙色
    7: 'success',   // 已退款 - 绿色
    8: 'warning',   // 退货申请中 - 橙色
    9: 'warning',   // 退货中 - 橙色
    10: 'warning',  // 退货退款中 - 橙色
    11: 'success',  // 退货完成 - 绿色
    12: 'danger',   // 平台介入中 - 红色
    13: 'danger',   // 平台判决中 - 红色
    14: 'success',  // 平台判决完成 - 绿色
    15: 'info',     // 交易关闭 - 灰色
    16: 'info',     // 超时取消 - 灰色
    17: 'warning'   // 部分退款 - 橙色
  }
  return statusMap[status] || 'info'
}

// 格式化支付状态
const formatPayStatus = (payStatus) => {
  // 转为数字进行比较，兼容字符串和数字类型
  const status = Number(payStatus)

  const payStatusMap = {
    0: '未支付',
    1: '已支付',
    2: '已退款',
    3: '部分退款'
  }

  return payStatusMap[status] ?? '未支付'
}

// 获取支付状态标签类型
const getPayStatusTagType = (payStatus) => {
  const status = Number(payStatus)

  const tagTypeMap = {
    0: 'info',      // 未支付 - 灰色
    1: 'success',   // 已支付 - 绿色
    2: 'warning',   // 已退款 - 橙色
    3: 'warning'    // 部分退款 - 橙色
  }

  return tagTypeMap[status] ?? 'info'
}

// 处理图片URL
const processImageUrl = (url) => {
  if (!url) return ''
  if (url.startsWith('http')) return url

  // 确保以/开头
  const path = url.startsWith('/') ? url : '/' + url
  return getBaseURL().replace('/api', '') + path
}

// 解析商品图片URL（处理JSON数组格式，与小程序端 parseProductImage 逻辑一致）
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

// 解析收货人信息（从receiverInfo JSON字段）
const getReceiverName = () => {
  if (!currentOrder.value) return '-'
  
  if (currentOrder.value.receiverName) {
    return currentOrder.value.receiverName
  }
  
  if (currentOrder.value.receiverInfo) {
    try {
      const info = typeof currentOrder.value.receiverInfo === 'string' 
        ? JSON.parse(currentOrder.value.receiverInfo) 
        : currentOrder.value.receiverInfo
      return info.name || info.receiverName || '-'
    } catch (e) {
      console.warn('解析收货人信息失败:', e)
    }
  }
  
  return '-'
}

const getReceiverPhone = () => {
  if (!currentOrder.value) return '-'
  
  if (currentOrder.value.receiverPhone) {
    return currentOrder.value.receiverPhone
  }
  
  if (currentOrder.value.receiverInfo) {
    try {
      const info = typeof currentOrder.value.receiverInfo === 'string' 
        ? JSON.parse(currentOrder.value.receiverInfo) 
        : currentOrder.value.receiverInfo
      return info.phone || info.mobile || '-'
    } catch (e) {
      console.warn('解析收货人电话失败:', e)
    }
  }
  
  return '-'
}

const getReceiverAddress = () => {
  if (!currentOrder.value) return '-'
  
  if (currentOrder.value.receiverInfo) {
    try {
      const info = typeof currentOrder.value.receiverInfo === 'string' 
        ? JSON.parse(currentOrder.value.receiverInfo) 
        : currentOrder.value.receiverInfo
      
      // 拼接完整地址
      const province = info.province || ''
      const city = info.city || ''
      const district = info.district || info.area || ''
      const detail = info.detail || info.detailAddress || ''
      
      return `${province}${city}${district}${detail}` || '-'
    } catch (e) {
      console.warn('解析收货地址失败:', e)
    }
  }
  
  return '-'
}

// 物流查询
const handleTrackingQuery = async (trackingNumber) => {
  if (!trackingNumber) {
    ElMessage.warning('暂无物流单号')
    return
  }

  // 获取当前订单的物流公司
  const company = currentOrder.value?.logisticsCompany || ''

  logisticsInfo.company = company
  logisticsInfo.trackingNumber = trackingNumber
  logisticsInfo.timeline = []

  logisticsLoading.value = true
  logisticsDialogVisible.value = true

  try {
    const res = await queryLogisticsByNo(company, trackingNumber)

    if (res.data && res.data.code === 200 && res.data.data) {
      const data = res.data.data
      // 解析快递100返回的物流数据
      logisticsInfo.company = getCompanyName(data.com) || company
      if (data.data && Array.isArray(data.data)) {
        logisticsInfo.timeline = data.data.map(item => ({
          time: item.ftime || item.time || '',
          context: item.context || ''
        }))
      }
    } else {
      ElMessage.warning(res.data?.message || '暂无物流轨迹信息')
    }
  } catch (error) {
    console.error('查询物流信息失败:', error)
    ElMessage.error('查询物流信息失败')
  } finally {
    logisticsLoading.value = false
  }
}

// 获取快递公司名称
const getCompanyName = (code) => {
  const companyMap = {
    'shunfeng': '顺丰速运',
    'zhongtong': '中通快递',
    'yuantong': '圆通速递',
    'shentong': '申通快递',
    'yunda': '韵达快递',
    'jitu': '极兔速递',
    'baishi': '百世快递',
    'ems': '邮政EMS',
    'jd': '京东物流'
  }
  return companyMap[code] || code
}

// 格式化支付渠道
const formatPayMethod = (payMethod) => {
  if (!payMethod && payMethod !== 0) return ''

  // 转为字符串处理
  const method = String(payMethod).toUpperCase()

  const payMethodMap = {
    'DOUGONG': '汇付支付',
    'PLATFORM_WECHAT': '平台微信',
    'WECHAT_MP': '微信支付',
    'WECHAT': '微信支付',
    'ALIPAY_MP': '支付宝',
    'ALIPAY': '支付宝',
    'BALANCE': '余额支付',
    'OFFLINE': '线下支付',
    // 数字枚举兼容
    '0': '余额支付',
    '1': '微信支付',
    '2': '支付宝',
    '3': '汇付支付',
    '4': '线下支付'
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

// 判决结果文本
const getJudgmentResultText = (result) => {
  const resultMap = { 1: '支持买家(仅退款)', 2: '支持卖家', 3: '部分退款', 4: '支持买家(退货退款)' }
  return resultMap[result] || '未知'
}

// 判决结果标签类型
const getJudgmentResultType = (result) => {
  const tagMap = { 1: 'success', 2: 'danger', 3: 'warning', 4: 'success' }
  return tagMap[result] || 'info'
}

const formatPayType = (payType) => {
  if (!payType && payType !== 0) return ''

  // 转为字符串处理
  const type = String(payType).toUpperCase()

  const payTypeMap = {
    'WECHAT': '微信支付',
    'ALIPAY': '支付宝支付',
    'UNIONPAY': '银联二维码支付',
    'DCEP': '数字人民币',
    'DOUYIN': '抖音支付',
    // 数字枚举兼容
    '0': '余额支付',
    '1': '微信支付',
    '2': '支付宝支付',
    '3': '银联支付',
    '4': '汇付支付'
  }

  return payTypeMap[type] || payType
}

// 获取订单列表
const fetchOrderList = async () => {
  loading.value = true
  try {
    const params = {
      page: currentPage.value,
      size: pageSize.value, // 修正: limit -> size
      keyword: searchForm.keyword || undefined,
      orderStatus: searchForm.orderStatus !== null ? searchForm.orderStatus : undefined,
      startDate: searchForm.dateRange && searchForm.dateRange[0] ? searchForm.dateRange[0] : undefined,
      endDate: searchForm.dateRange && searchForm.dateRange[1] ? searchForm.dateRange[1] : undefined
    }
    
    // 移除undefined的参数
    Object.keys(params).forEach(key => params[key] === undefined && delete params[key])
    
    const res = await getOrderList(params)
    console.log('订单列表返回:', res)

    if (res.data && res.data.code === 200) {
      orderList.value = res.data.data.items || res.data.data.content || []
      total.value = res.data.data.total || res.data.data.totalElements || 0
      console.log('订单列表加载成功，共', total.value, '条')
      // 打印第一条订单的支付相关字段，用于调试
      if (orderList.value.length > 0) {
        const first = orderList.value[0]
        console.log('第一条订单支付字段:', {
          payType: first.payType,
          payMethod: first.payMethod,
          payStatus: first.payStatus,
          payWay: first.payWay,
          payChannel: first.payChannel,
          全部字段: first
        })
      }
    } else {
      ElMessage.error(res.data?.message || '获取订单列表失败')
      orderList.value = []
      total.value = 0
    }
  } catch (error) {
    console.error('获取订单列表失败', error)
    ElMessage.error('获取订单列表失败: ' + (error.message || '网络错误'))
    orderList.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

// 查看订单详情
const viewDetail = async (order) => {
  try {
    console.log('查看订单详情, ID:', order.id)

    const res = await getOrderDetail(order.id)
    console.log('订单详情返回:', res)

    if (res.data && res.data.code === 200) {
      currentOrder.value = res.data.data

      // 打印订单详情的支付相关字段，用于调试
      console.log('订单详情支付字段:', {
        payType: currentOrder.value.payType,
        payMethod: currentOrder.value.payMethod,
        payStatus: currentOrder.value.payStatus,
        payWay: currentOrder.value.payWay,
        payChannel: currentOrder.value.payChannel,
        全部字段: currentOrder.value
      })

      // 确保orderItems存在
      if (!currentOrder.value.orderItems || currentOrder.value.orderItems.length === 0) {
        currentOrder.value.orderItems = []
      }

      // 计算实付金额（如果后端未返回）
      if (!currentOrder.value.actualAmount && currentOrder.value.orderItems.length > 0) {
        let actualAmount = 0
        currentOrder.value.orderItems.forEach(item => {
          actualAmount += Number(item.totalAmount || (item.unitPrice * item.quantity))
        })
        currentOrder.value.actualAmount = actualAmount.toFixed(2)
      }

      detailDialogVisible.value = true
      console.log('订单详情加载成功')
    } else {
      ElMessage.error(res.data?.message || '获取订单详情失败')
    }
  } catch (error) {
    console.error("获取订单详情失败", error)
    ElMessage.error("获取订单详情失败: " + (error.message || '网络错误'))
  }
}

// 处理发货操作（从列表）
const handleShipOrder = (order) => {
  shipForm.id = order.id
  shipForm.orderNo = order.orderNo
  shipForm.logisticsCompany = ""
  shipForm.trackingNumber = ""
  shipForm.shipRemark = ""
  shipDialogVisible.value = true

  setTimeout(() => {
    shipFormRef.value?.clearValidate()
  }, 0)
}

// 处理发货操作（从详情对话框）
const handleShipOrderInDialog = () => {
  if (!currentOrder.value) return

  shipForm.id = currentOrder.value.id
  shipForm.orderNo = currentOrder.value.orderNo
  shipForm.logisticsCompany = ""
  shipForm.deliveryId = ""
  shipForm.trackingNumber = ""
  shipForm.shipRemark = ""

  detailDialogVisible.value = false
  shipDialogVisible.value = true

  setTimeout(() => {
    shipFormRef.value?.clearValidate()
  }, 0)
}

// 加载快递公司列表
const loadDeliveryList = async () => {
  // 如果已经加载过，不重复请求
  if (deliveryList.value.length > 0) return

  try {
    const res = await getDeliveryList()
    if (res.data && res.data.code === 200 && res.data.data) {
      deliveryList.value = res.data.data
    } else {
      // 降级使用本地列表
      useLocalDeliveryList()
    }
  } catch (error) {
    console.error('获取快递公司列表失败:', error)
    // 降级使用本地列表
    useLocalDeliveryList()
  }
}

// 降级使用本地快递公司列表
const useLocalDeliveryList = () => {
  deliveryList.value = [
    { deliveryId: 'SF', deliveryName: '顺丰速运' },
    { deliveryId: 'ZTO', deliveryName: '中通快递' },
    { deliveryId: 'YTO', deliveryName: '圆通速递' },
    { deliveryId: 'YD', deliveryName: '韵达快递' },
    { deliveryId: 'STO', deliveryName: '申通快递' },
    { deliveryId: 'JTSD', deliveryName: '极兔速递' },
    { deliveryId: 'JD', deliveryName: '京东物流' },
    { deliveryId: 'EMS', deliveryName: '邮政EMS' },
    { deliveryId: 'DBL', deliveryName: '德邦快递' }
  ]
}

// 处理快递公司选择变化
const handleDeliveryChange = (value) => {
  const selected = deliveryList.value.find(item => item.deliveryName === value)
  shipForm.deliveryId = selected ? selected.deliveryId : ''
}

// 确认发货
const confirmShipOrder = async () => {
  if (!shipFormRef.value) return

  await shipFormRef.value.validate(async (valid) => {
    if (valid) {
      try {
        shipping.value = true

        const res = await shipOrder({
          orderNo: shipForm.orderNo,
          logisticsCompany: shipForm.logisticsCompany,
          trackingNo: shipForm.trackingNumber
        })

        if (res.data && res.data.code === 200) {
          ElMessage.success("订单发货成功")
          shipDialogVisible.value = false
          fetchOrderList() // 刷新列表
        } else {
          ElMessage.error(res.data?.message || "发货失败")
        }
      } catch (error) {
        console.error("订单发货失败", error)
        ElMessage.error("订单发货失败: " + (error.message || '网络错误'))
      } finally {
        shipping.value = false
      }
    }
  })
}

// 处理取消订单（从列表）
const handleCancelOrder = (order) => {
  cancelForm.id = order.id
  cancelForm.orderNo = order.orderNo
  cancelForm.reason = ""
  cancelDialogVisible.value = true

  setTimeout(() => {
    cancelFormRef.value?.clearValidate()
  }, 0)
}

// 处理取消订单（从详情对话框）
const handleCancelOrderInDialog = () => {
  if (!currentOrder.value) return

  cancelForm.id = currentOrder.value.id
  cancelForm.orderNo = currentOrder.value.orderNo
  cancelForm.reason = ""

  detailDialogVisible.value = false
  cancelDialogVisible.value = true

  setTimeout(() => {
    cancelFormRef.value?.clearValidate()
  }, 0)
}

// 确认取消订单
const confirmCancelOrder = async () => {
  if (!cancelFormRef.value) return

  await cancelFormRef.value.validate(async (valid) => {
    if (valid) {
      try {
        await ElMessageBox.confirm('确定要取消该订单吗？', '提示', {
          confirmButtonText: '确定',
          cancelButtonText: '取消',
          type: 'warning'
        })
        
        canceling.value = true
        
        const res = await cancelOrder({
          id: cancelForm.id,
          reason: cancelForm.reason
        })

        if (res.data && res.data.code === 200) {
          ElMessage.success("订单取消成功")
          cancelDialogVisible.value = false
          fetchOrderList() // 刷新列表
        } else {
          ElMessage.error(res.data?.message || "取消订单失败")
        }
      } catch (error) {
        if (error !== 'cancel') {
          console.error("取消订单失败", error)
          ElMessage.error("取消订单失败: " + (error.message || '网络错误'))
        }
      } finally {
        canceling.value = false
      }
    }
  })
}

// 导出订单
const handleExportOrders = () => {
  try {
    if (orderList.value.length === 0) {
      ElMessage.warning('没有可导出的订单')
      return
    }
    
    const exportData = orderList.value.map(order => ({
      '订单ID': order.id,
      '订单号': order.orderNo,
      '买家昵称': order.buyerNickname || '-',
      '买家ID': order.buyerId,
      '卖家昵称': order.sellerNickname || '-',
      '卖家ID': order.sellerId,
      '商品名称': order.productName,
      '订单金额': order.totalAmount,
      '实付金额': order.actualAmount || order.totalAmount,
      '订单状态': getOrderStatusText(order.orderStatus, order),
      '支付方式': formatPayType(order.payType) || formatPayMethod(order.payMethod) || '-',
      '支付渠道': formatPayMethod(order.payMethod) || '-',
      '下单时间': order.createTime,
      '支付时间': order.payTime || '-',
      '发货时间': order.shipTime || '-',
      '收货时间': order.receiveTime || order.confirmTime || '-'
    }))
    
    const worksheet = XLSX.utils.json_to_sheet(exportData)
    const workbook = XLSX.utils.book_new()
    XLSX.utils.book_append_sheet(workbook, worksheet, '订单列表')
    
    const fileName = `订单列表_${new Date().getTime()}.xlsx`
    XLSX.writeFile(workbook, fileName)
    
    ElMessage.success('导出成功')
  } catch (error) {
    console.error('导出失败:', error)
    ElMessage.error('导出失败')
  }
}

// 搜索
const handleSearch = () => {
  currentPage.value = 1
  fetchOrderList()
}

// 重置搜索
const resetSearch = () => {
  searchForm.keyword = ""
  searchForm.orderStatus = null
  searchForm.dateRange = []
  currentPage.value = 1
  fetchOrderList()
}

// 页码变化
const handleCurrentChange = (newPage) => {
  currentPage.value = newPage
  fetchOrderList()
}

// 每页条数变化
const handleSizeChange = (newSize) => {
  pageSize.value = newSize
  currentPage.value = 1
  fetchOrderList()
}

onMounted(() => {
  fetchOrderList()
})
</script>

<style lang="scss" scoped>
.order-container {
  height: calc(100vh - 120px);
  display: flex;
  flex-direction: column;

  .order-card {
    flex: 1;
    display: flex;
    flex-direction: column;
    overflow: hidden;

    :deep(.el-card__body) {
      flex: 1;
      display: flex;
      flex-direction: column;
      overflow: hidden;
      padding: 20px;
    }
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .card-body {
    flex: 1;
    display: flex;
    flex-direction: column;
    overflow: hidden;
  }

  .search-form {
    flex-shrink: 0;
    margin-bottom: 20px;
  }

  .table-wrapper {
    flex: 1;
    overflow: auto;
    min-height: 200px;
  }

  .pagination-container {
    flex-shrink: 0;
    margin-top: 20px;
    padding: 10px 0;
    display: flex;
    justify-content: flex-end;
    background: #fff;
    border-top: 1px solid #ebeef5;
  }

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

  // 物流弹窗样式
  .logistics-header {
    display: flex;
    gap: 30px;
    margin-bottom: 10px;

    .logistics-info {
      .label {
        color: #909399;
        font-size: 14px;
      }
      .value {
        color: #303133;
        font-size: 14px;
        font-weight: 500;
      }
    }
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

  .refund-amount {
    color: #f56c6c;
    font-weight: bold;
  }

  .amount {
    color: #f56c6c;
    font-weight: bold;
  }
}
</style>
