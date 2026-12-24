<template>
  <div class="complaint-container">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>订单投诉</span>
        </div>
      </template>

      <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item>
          <el-input
            v-model="searchForm.orderNo"
            placeholder="订单号"
            clearable
          />
        </el-form-item>
        <el-form-item>
          <el-select
            style="width: 100px"
            v-model="searchForm.orderStatus"
            placeholder="订单状态"
            clearable
          >
            <el-option label="全部" value="" />
            <el-option label="待处理" value="待处理" />
            <el-option label="处理中" value="处理中" />
            <el-option label="已解决" value="已解决" />
            <el-option label="已关闭" value="已关闭" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-select
            style="width: 100px"
            v-model="searchForm.freezeStatus"
            placeholder="冻结状态"
            clearable
          >
            <el-option label="全部" value="" />
            <el-option label="已冻结" value="已冻结" />
            <el-option label="未冻结" value="未冻结" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="complaintList" style="width: 100%" v-loading="loading">
        <el-table-column prop="orderNo" label="订单号" min-width="150" />
        <el-table-column prop="userName" label="用户名称" min-width="120" />
        <el-table-column prop="merchantName" label="商家名称" min-width="120" />
        <el-table-column prop="productName" label="商品名称" min-width="150" />
        <el-table-column prop="orderAmount" label="订单金额" width="120">
          <template #default="scope"> ¥{{ scope.row.orderAmount }} </template>
        </el-table-column>
        <el-table-column prop="complaintType" label="投诉类型" width="120" />
        <el-table-column
          prop="complaintContent"
          label="投诉内容"
          min-width="200"
          show-overflow-tooltip
        />
        <el-table-column
          prop="negotiationCountdown"
          label="协商倒计时"
          width="120"
        >
          <template #default="scope">
            <el-tag v-if="scope.row.remainingHours <= 24" type="danger">
              {{ scope.row.remainingHours }}小时
            </el-tag>
            <span v-else>{{ scope.row.remainingHours }}小时</span>
          </template>
        </el-table-column>
        <el-table-column
          prop="complaintOrderNo"
          label="投诉订单号"
          min-width="150"
        />
<!--        <el-table-column prop="resolveTime" label="解决时间" width="180" />-->
        <el-table-column label="操作" width="350" fixed="right">
          <template #default="scope">
            <div class="operation-buttons">
              <div class="button-group">
                <el-button
                  type="primary"
                  link
                  @click="viewCommunicationRecord(scope.row)"
                  >沟通记录</el-button
                >
                <el-button
                  type="primary"
                  link
                  @click="viewOrderSnapshot(scope.row)"
                  >订单快照</el-button
                >
                <el-button
                  type="primary"
                  link
                  @click="showReplyDialog(scope.row)"
                  >回复信息</el-button
                >
              </div>
              <div class="button-group">
                <el-button type="success" link @click="judgeBuyerWin(scope.row)"
                  >判决买家胜利</el-button
                >
                <el-button type="info" link @click="judgeSellerWin(scope.row)"
                  >判决商家胜利</el-button
                >
                <el-badge
                  :value="scope.row.unreadCount || ''"
                  :hidden="!scope.row.unreadCount"
                >
                  <el-button
                    type="success"
                    link
                    @click="viewNotification(scope.row)"
                    >查看通知</el-button
                  >
                </el-badge>
              </div>
              <div class="button-group">
                <el-button
                  type="primary"
                  link
                  @click="delayedDelivery(scope.row)"
                  >延迟收货</el-button
                >
                <el-button
                  type="warning"
                  link
                  @click="platformIntervention(scope.row)"
                  >申请平台介入</el-button
                >
              </div>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination
          :current-page="currentPage"
          :page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 沟通记录对话框 -->
    <el-dialog
      v-model="communicationDialogVisible"
      title="沟通记录"
      width="60%"
    >
      <div v-if="currentComplaint" class="communication-record">
        <div class="record-header">
          <div>订单号: {{ currentComplaint.orderNo }}</div>
          <div>投诉时间: {{ currentComplaint.complaintTime }}</div>
          <!-- <el-button
            type="danger"
            @click="platformIntervention(currentComplaint)"
          >
            <el-icon :size="20">
              <Shop />
            </el-icon>
            平台介入
          </el-button> -->
        </div>

        <div class="messages-container">
          <div
            v-for="(message, index) in currentComplaint.messages"
            :key="index"
            :class="[
              'message-item',
              message.sender === 'user' ? 'user-message' : 'admin-message',
            ]"
          >
            <div class="message-sender">
              {{ message.sender === "user" ? "用户" : "客服" }}
            </div>
            <div class="message-time">{{ message.time }}</div>
            <div class="message-content">{{ message.content }}</div>
            <div
              v-if="message.images && message.images.length"
              class="message-images"
            >
              <el-image
                v-for="(img, imgIndex) in message.images"
                :key="imgIndex"
                :src="img"
                :preview-src-list="message.images"
                fit="cover"
                style="width: 100px; height: 100px; margin-right: 10px"
              />
            </div>
          </div>
        </div>

        <div class="reply-form">
          <el-input
            v-model="replyForm.content"
            type="textarea"
            rows="3"
            placeholder="请输入回复内容"
          />
          <div class="upload-container">
            <el-upload
              action="#"
              list-type="picture-card"
              :auto-upload="false"
              :on-preview="handlePictureCardPreview"
              :on-remove="handleRemove"
              :on-change="handleChange"
              multiple
            >
              <el-icon><Plus /></el-icon>
            </el-upload>
          </div>
          <div class="reply-actions">
            <el-button type="primary" @click="sendReply">发送</el-button>
          </div>
        </div>
      </div>
    </el-dialog>

    <!-- 订单快照对话框 -->
    <el-dialog v-model="snapshotDialogVisible" title="订单快照" width="50%">
      <div v-if="currentComplaint" class="order-snapshot">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="订单号">{{
            currentComplaint.orderNo
          }}</el-descriptions-item>
          <el-descriptions-item label="下单时间">{{
            currentComplaint.orderTime
          }}</el-descriptions-item>
          <el-descriptions-item label="商家">{{
            currentComplaint.merchantName
          }}</el-descriptions-item>
          <el-descriptions-item label="用户">{{
            currentComplaint.userName
          }}</el-descriptions-item>
          <el-descriptions-item label="订单金额"
            >¥{{ currentComplaint.orderAmount }}</el-descriptions-item
          >
          <el-descriptions-item label="支付方式">{{
            currentComplaint.paymentMethod
          }}</el-descriptions-item>
          <el-descriptions-item label="收货地址" :span="2">{{
            currentComplaint.address
          }}</el-descriptions-item>
        </el-descriptions>

        <div class="product-list">
          <h4>商品信息</h4>
          <el-table :data="currentComplaint.products" border>
            <el-table-column label="商品图片" width="100">
              <template #default="scope">
                <el-image
                  style="width: 60px; height: 60px"
                  :src="scope.row.imageUrl"
                  :preview-src-list="[scope.row.imageUrl]"
                  fit="cover"
                />
              </template>
            </el-table-column>
            <el-table-column prop="name" label="商品名称" min-width="200" />
            <el-table-column prop="price" label="单价" width="100">
              <template #default="scope">¥{{ scope.row.price }}</template>
            </el-table-column>
            <el-table-column prop="quantity" label="数量" width="80" />
            <el-table-column label="小计" width="100">
              <template #default="scope">
                ¥{{ (scope.row.price * scope.row.quantity).toFixed(2) }}
              </template>
            </el-table-column>
          </el-table>
        </div>
      </div>
    </el-dialog>

    <!-- 退款对话框 -->
    <el-dialog v-model="refundDialogVisible" title="订单退款" width="40%">
      <el-form
        :model="refundForm"
        ref="refundFormRef"
        label-width="100px"
        :rules="refundRules"
      >
        <el-form-item label="订单号">
          <span>{{ refundForm.orderNo }}</span>
        </el-form-item>
        <el-form-item label="退款金额" prop="amount">
          <el-input-number
            v-model="refundForm.amount"
            :precision="2"
            :min="0"
            :max="refundForm.maxAmount"
          />
          <span class="form-help"
            >最大可退金额: ¥{{ refundForm.maxAmount }}</span
          >
        </el-form-item>
        <el-form-item label="退款原因" prop="reason">
          <el-input
            v-model="refundForm.reason"
            type="textarea"
            rows="3"
            placeholder="请输入退款原因"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="refundDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitRefund">确认退款</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 通知对话框 -->
    <el-dialog v-model="notificationDialogVisible" title="查看通知" width="40%">
      <div v-if="currentNotifications.length" class="notification-list">
        <el-timeline>
          <el-timeline-item
            v-for="(notification, index) in currentNotifications"
            :key="index"
            :timestamp="notification.time"
            :type="notification.type"
          >
            <div class="notification-content">
              {{ notification.content }}
            </div>
          </el-timeline-item>
        </el-timeline>
      </div>
      <div v-else class="empty-notifications">暂无通知</div>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="notificationDialogVisible = false">关闭</el-button>
          <el-button type="primary" @click="markAllRead"
            >标记全部已读</el-button
          >
        </span>
      </template>
    </el-dialog>

    <!-- 判决买家胜利对话框 -->
    <el-dialog
      v-model="judgeBuyerDialogVisible"
      title="判决买家胜利"
      width="40%"
    >
      <el-form
        :model="judgeBuyerForm"
        ref="judgeBuyerFormRef"
        label-width="100px"
        :rules="judgementRules"
      >
        <el-form-item label="订单号">
          <span>{{ judgeBuyerForm.orderNo }}</span>
        </el-form-item>
        <el-form-item label="判决金额" prop="amount">
          <el-input-number
            v-model="judgeBuyerForm.amount"
            :precision="2"
            :min="0"
            :max="judgeBuyerForm.maxAmount"
          />
          <span class="form-help"
            >最大金额: ¥{{ judgeBuyerForm.maxAmount }}</span
          >
        </el-form-item>
        <el-form-item label="判决理由" prop="reason">
          <el-input
            v-model="judgeBuyerForm.reason"
            type="textarea"
            rows="3"
            placeholder="请输入判决理由"
          />
        </el-form-item>
        <el-form-item label="平台通知" prop="autoReply">
          <el-switch v-model="judgeBuyerForm.autoReply" />
          <span class="form-help">是否发送平台自动通知</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="judgeBuyerDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitBuyerJudgement"
            >确认判决</el-button
          >
        </span>
      </template>
    </el-dialog>

    <!-- 判决商家胜利对话框 -->
    <el-dialog
      v-model="judgeSellerDialogVisible"
      title="判决商家胜利"
      width="40%"
    >
      <el-form
        :model="judgeSellerForm"
        ref="judgeSellerFormRef"
        label-width="100px"
        :rules="judgementRules"
      >
        <el-form-item label="订单号">
          <span>{{ judgeSellerForm.orderNo }}</span>
        </el-form-item>
        <el-form-item label="判决理由" prop="reason">
          <el-input
            v-model="judgeSellerForm.reason"
            type="textarea"
            rows="3"
            placeholder="请输入判决理由"
          />
        </el-form-item>
        <el-form-item label="平台通知" prop="autoReply">
          <el-switch v-model="judgeSellerForm.autoReply" />
          <span class="form-help">是否发送平台自动通知</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="judgeSellerDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitSellerJudgement"
            >确认判决</el-button
          >
        </span>
      </template>
    </el-dialog>

    <!-- 回复信息对话框 -->
    <el-dialog v-model="replyDialogVisible" title="回复信息" width="50%">
      <el-form
        :model="replyForm"
        ref="replyFormRef"
        label-width="100px"
        :rules="replyRules"
      >
        <el-form-item label="订单号">
          <span>{{ currentComplaint?.orderNo }}</span>
        </el-form-item>
        <el-form-item label="回复内容" prop="content">
          <el-input
            v-model="replyForm.content"
            type="textarea"
            rows="4"
            placeholder="请输入回复内容"
          />
        </el-form-item>
        <el-form-item label="附加图片">
          <el-upload
            action="#"
            list-type="picture-card"
            :auto-upload="false"
            :on-preview="handlePictureCardPreview"
            :on-remove="handleRemove"
            :on-change="handleChange"
            multiple
          >
            <el-icon><Plus /></el-icon>
          </el-upload>
        </el-form-item>
        <el-form-item label="快捷回复">
          <div class="quick-reply-list">
            <el-button
              v-for="(item, index) in quickReplyList"
              :key="index"
              size="small"
              @click="selectQuickReply(item)"
            >
              {{ item.title }}
            </el-button>
          </div>
        </el-form-item>
        <el-form-item label="平台标识" prop="platformSign">
          <el-switch v-model="replyForm.platformSign" />
          <span class="form-help">标记为平台官方回复</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="replyDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitReply">发送回复</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 申请平台介入对话框 -->
    <el-dialog
      v-model="platformInterventionVisible"
      title="申请平台介入"
      width="50%"
    >
      <el-form
        :model="platformInterventionForm"
        ref="platformInterventionFormRef"
        label-width="100px"
        :rules="platformInterventionRules"
      >
        <el-form-item label="订单号">
          <span>{{ currentComplaint?.orderNo }}</span>
        </el-form-item>
        <el-form-item label="订单状态">
          <div class="quick-reply-list">
            <el-radio-group
              v-model="platformInterventionForm.orderType"
              size="large"
            >
              <el-radio-button label="退货退款" value="0" />
              <el-radio-button label="仅退款" value="1" />
            </el-radio-group>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="platformInterventionVisible = false"
            >取消</el-button
          >
          <el-button type="primary" @click="submitReply">确定</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 延迟收货对话框 -->
    <el-dialog v-model="delayedDeliveryVisible" title="延迟收货" width="50%">
      <el-form
        :model="delayedDeliveryForm"
        ref="delayedDeliveryRef"
        label-width="100px"
        :rules="delayedDeliveryRules"
      >
        <el-form-item label="延迟天数" prop="dayNum">
          <el-input
            type="number"
            v-model="delayedDeliveryForm.dayNum"
            placeholder="请输入延迟天数"
            @wheel.prevent
          >
            <template #append>天</template></el-input
          >
        </el-form-item>
        <el-form-item label="延迟理由" prop="content">
          <el-input
            v-model="delayedDeliveryForm.content"
            type="textarea"
            rows="4"
            placeholder="请输入延迟理由"
          />
        </el-form-item>
        <el-form-item label="附加图片">
          <el-upload
            action="#"
            list-type="picture-card"
            :auto-upload="false"
            :on-preview="handlePictureCardPreview"
            :on-remove="handleRemove"
            :on-change="handleChange"
            multiple
          >
            <el-icon><Plus /></el-icon>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="delayedDeliveryVisible = false">取消</el-button>
          <el-button type="primary" @click="submitReply">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { Plus } from "@element-plus/icons-vue";
import { getAdminComplaintList, judgeIntervention, startJudgment } from "@/api";

// 搜索表单
const searchForm = reactive({
  orderNo: "",
  orderStatus: "",
  freezeStatus: "",
});

// 分页参数
const currentPage = ref(1);
const pageSize = ref(10);
const total = ref(0);
const loading = ref(false);

// 投诉列表
const complaintList = ref([]);

// 当前选中的投诉
const currentComplaint = ref(null);

// 对话框控制
const communicationDialogVisible = ref(false);
const snapshotDialogVisible = ref(false);
const refundDialogVisible = ref(false);
const notificationDialogVisible = ref(false);
const judgeBuyerDialogVisible = ref(false);
const judgeSellerDialogVisible = ref(false);
const replyDialogVisible = ref(false);
const platformInterventionVisible = ref(false);
const delayedDeliveryVisible = ref(false);

// 当前通知列表
const currentNotifications = ref([]);

// 回复表单
const replyForm = reactive({
  content: "",
  images: [],
  platformSign: true,
});

// 平台干预表单
const platformInterventionForm = reactive({
  content: "",
  images: [],
  platformSign: true,
  orderType: 0,
});

// 延迟收货
const delayedDeliveryForm = reactive({
  content: "",
  dayNum: "",
});

// 退款表单
const refundForm = reactive({
  orderNo: "",
  amount: 0,
  maxAmount: 0,
  reason: "",
});

// 判决买家胜利表单
const judgeBuyerForm = reactive({
  orderNo: "",
  amount: 0,
  maxAmount: 0,
  reason: "",
  autoReply: true,
});

// 判决商家胜利表单
const judgeSellerForm = reactive({
  orderNo: "",
  reason: "",
  autoReply: true,
});

// 快捷回复列表
const quickReplyList = [
  {
    title: "正在处理",
    content: "您好，我们已收到您的投诉，正在积极处理中，请耐心等待。",
  },
  {
    title: "需要更多信息",
    content:
      "您好，为了更好地解决您的问题，请您提供更多相关信息，如订单详情、问题截图等。",
  },
  {
    title: "与商家协商",
    content: "您好，我们已联系商家协商解决方案，请稍等片刻。",
  },
  {
    title: "处理完成",
    content: "您好，您的投诉问题已处理完成，如有其他问题可随时联系我们。",
  },
  {
    title: "退款通知",
    content:
      "您好，根据投诉情况，我们已为您处理退款，款项将在1-3个工作日内原路返回。",
  },
];

const orderTypeList = [
  { id: 0, title: "退货退款" },
  { id: 1, title: "仅退款" },
];

// 退款表单验证规则
const refundRules = {
  amount: [
    { required: true, message: "请输入退款金额", trigger: "blur" },
    {
      validator: (rule, value, callback) => {
        if (value <= 0) {
          callback(new Error("退款金额必须大于0"));
        } else if (value > refundForm.maxAmount) {
          callback(new Error(`退款金额不能超过${refundForm.maxAmount}`));
        } else {
          callback();
        }
      },
      trigger: "blur",
    },
  ],
  reason: [
    { required: true, message: "请输入退款原因", trigger: "blur" },
    { min: 5, message: "退款原因不能少于5个字符", trigger: "blur" },
  ],
};

// 判决表单验证规则
const judgementRules = {
  amount: [
    { required: true, message: "请输入判决金额", trigger: "blur" },
    {
      validator: (rule, value, callback) => {
        if (value <= 0) {
          callback(new Error("判决金额必须大于0"));
        } else if (value > judgeBuyerForm.maxAmount) {
          callback(new Error(`判决金额不能超过${judgeBuyerForm.maxAmount}`));
        } else {
          callback();
        }
      },
      trigger: "blur",
    },
  ],
  reason: [
    { required: true, message: "请输入判决理由", trigger: "blur" },
    { min: 5, message: "判决理由不能少于5个字符", trigger: "blur" },
  ],
};

// 回复表单验证规则
const replyRules = {
  content: [
    { required: true, message: "请输入回复内容", trigger: "blur" },
    { min: 2, message: "回复内容不能少于2个字符", trigger: "blur" },
  ],
};
// 平台介入表单验证规则
const platformInterventionRules = {
  content: [
    { required: true, message: "请输入回复内容", trigger: "blur" },
    { min: 2, message: "回复内容不能少于2个字符", trigger: "blur" },
  ],
};

// 延迟收货表单验证规则
const delayedDeliveryRules = {
  content: [
    { required: true, message: "请输入延迟理由", trigger: "blur" },
    { min: 2, message: "回复内容不能少于2个字符", trigger: "blur" },
  ],
  dayNum: [
    { required: true, message: "请输入延迟天数", trigger: "blur" },
    { min: 1, message: "回复内容不能少于1个字符", trigger: "blur" },
  ],
};

// 图片相关
const handlePictureCardPreview = (file) => {
  // 图片预览
};

const handleRemove = (file, fileList) => {
  // 移除图片
  replyForm.images = fileList;
};

const handleChange = (file, fileList) => {
  // 图片变更
  replyForm.images = fileList;
};

// 搜索
const handleSearch = () => {
  currentPage.value = 1;
  fetchComplaintList();
};

// 重置搜索
const resetSearch = () => {
  searchForm.orderNo = "";
  searchForm.orderStatus = "";
  searchForm.freezeStatus = "";
  currentPage.value = 1;
  fetchComplaintList();
};

// 页码变化
const handleCurrentChange = (newPage) => {
  currentPage.value = newPage;
  fetchComplaintList();
};

// 每页条数变化
const handleSizeChange = (newSize) => {
  pageSize.value = newSize;
  currentPage.value = 1;
  fetchComplaintList();
};

// 获取投诉列表
const fetchComplaintList = async () => {
  loading.value = true;
  try {
    // 完整传递查询参数
    const params = {
      page: currentPage.value,
      limit: pageSize.value,
      orderNo: searchForm.orderNo,
      orderStatus: searchForm.orderStatus,
      freezeStatus: searchForm.freezeStatus
    };

    const res = await getAdminComplaintList(params);

    if(res.data && res.data.code === 200){
      // 灵活处理不同数据结构
      complaintList.value = res.data.data.items || res.data.data.list || res.data.data.records || [];
      total.value = res.data.data.total || 0;

      // 调试用：查看实际返回的数据结构
      console.log('API返回数据:', res.data);
      console.log('处理后的列表数据:', complaintList.value);
    } else {
      complaintList.value = [];
      total.value = 0;
      ElMessage.error(res.data?.message || "获取投诉列表失败");
    }
  } catch (error) {
    console.error("获取投诉列表失败", error);
    ElMessage.error("获取投诉列表失败: " + error.message);
    complaintList.value = [];
    total.value = 0;
  } finally {
    loading.value = false;
  }
};

// 查看沟通记录
const viewCommunicationRecord = (row) => {
  currentComplaint.value = row;
  communicationDialogVisible.value = true;
};

// 查看订单快照
const viewOrderSnapshot = (row) => {
  currentComplaint.value = row;
  snapshotDialogVisible.value = true;
};

// 处理退款
const handleRefund = (row) => {
  currentComplaint.value = row;
  refundForm.orderNo = row.orderNo;
  refundForm.amount = 0;
  refundForm.maxAmount = parseFloat(row.orderAmount);
  refundForm.reason = "";
  refundDialogVisible.value = true;
};

// 提交退款
const submitRefund = async () => {
  try {
    // 模拟退款处理
    ElMessageBox.confirm(
      `确定要退款 ¥${refundForm.amount} 到用户账户吗？`,
      "退款确认",
      {
        confirmButtonText: "确定",
        cancelButtonText: "取消",
        type: "warning",
      }
    ).then(() => {
      ElMessage.success("退款成功");
      refundDialogVisible.value = false;
      fetchComplaintList(); // 刷新列表
    });
  } catch (error) {
    console.error("退款处理失败", error);
    ElMessage.error("退款处理失败");
  }
};

// 发送回复
const sendReply = () => {
  if (!replyForm.content.trim()) {
    ElMessage.warning("请输入回复内容");
    return;
  }

  // 模拟发送回复
  currentComplaint.value.messages.push({
    sender: "admin",
    content: replyForm.content,
    time: new Date().toLocaleString(),
    images: replyForm.images.map((file) => URL.createObjectURL(file.raw)),
  });

  ElMessage.success("回复已发送");
  replyForm.content = "";
  replyForm.images = [];
};

// 查看通知
const viewNotification = (row) => {
  currentComplaint.value = row;

  // 模拟通知数据
  currentNotifications.value = Array(row.unreadCount || 0)
    .fill()
    .map((_, idx) => ({
      content: `订单${row.orderNo}有新的动态：${
        ["商家已回复", "系统提醒处理时限", "用户追加投诉内容"][
          Math.floor(Math.random() * 3)
        ]
      }`,
      time: new Date(
        Date.now() - Math.floor(Math.random() * 24) * 60 * 60 * 1000
      ).toLocaleString(),
      type: ["primary", "success", "warning", "danger"][
        Math.floor(Math.random() * 4)
      ],
    }));

  notificationDialogVisible.value = true;
};

const delayedDelivery = (row) => {
  delayedDeliveryVisible.value = true;
};

// 标记全部已读
const markAllRead = () => {
  if (currentComplaint.value) {
    currentComplaint.value.unreadCount = 0;
    ElMessage.success("已全部标记为已读");
    notificationDialogVisible.value = false;
  }
};

// 判决买家胜利
const judgeBuyerWin = (row) => {
  currentComplaint.value = row;
  judgeBuyerForm.orderNo = row.orderNo;
  judgeBuyerForm.amount = parseFloat(row.orderAmount);
  judgeBuyerForm.maxAmount = parseFloat(row.orderAmount);
  judgeBuyerForm.reason = "";
  judgeBuyerForm.autoReply = true;
  judgeBuyerDialogVisible.value = true;
};

// 提交买家胜利判决
const submitBuyerJudgement = async () => {
  try {
    await ElMessageBox.confirm(
      `确定判决买家胜利并退款 ¥${judgeBuyerForm.amount} 吗？`,
      "判决确认",
      {
        confirmButtonText: "确定",
        cancelButtonText: "取消",
        type: "warning",
      }
    );

    // 调用真实API执行判决
    const interventionNo = currentComplaint.value?.interventionNo;
    if (!interventionNo) {
      ElMessage.warning("该投诉暂无关联的介入记录");
      judgeBuyerDialogVisible.value = false;
      return;
    }

    // 先开始判决（如果尚未开始）
    await startJudgment(interventionNo);

    // 执行判决 - 支持买家 (judgmentResult=1)
    const res = await judgeIntervention(interventionNo, {
      judgmentResult: 1,
      judgmentDesc: judgeBuyerForm.reason,
      compensationAmount: judgeBuyerForm.amount
    });

    if (res.data && res.data.code === 200) {
      // 如果开启自动回复，添加平台自动回复到本地消息列表
      if (judgeBuyerForm.autoReply && currentComplaint.value) {
        currentComplaint.value.messages = currentComplaint.value.messages || [];
        currentComplaint.value.messages.push({
          sender: "admin",
          content: `系统通知：平台已判决买家胜诉，退款金额 ¥${judgeBuyerForm.amount}，理由：${judgeBuyerForm.reason}`,
          time: new Date().toLocaleString(),
          isPlatform: true,
          images: [],
        });
      }

      ElMessage.success("判决成功，已通知买家和商家");
      judgeBuyerDialogVisible.value = false;
      fetchComplaintList(); // 刷新列表
    } else {
      ElMessage.error(res.data?.message || "判决处理失败");
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error("判决处理失败", error);
      ElMessage.error("判决处理失败: " + (error.message || "网络错误"));
    }
  }
};

// 判决商家胜利
const judgeSellerWin = (row) => {
  currentComplaint.value = row;
  judgeSellerForm.orderNo = row.orderNo;
  judgeSellerForm.reason = "";
  judgeSellerForm.autoReply = true;
  judgeSellerDialogVisible.value = true;
};

// 提交商家胜利判决
const submitSellerJudgement = async () => {
  try {
    await ElMessageBox.confirm("确定判决商家胜利吗？", "判决确认", {
      confirmButtonText: "确定",
      cancelButtonText: "取消",
      type: "warning",
    });

    // 调用真实API执行判决
    const interventionNo = currentComplaint.value?.interventionNo;
    if (!interventionNo) {
      ElMessage.warning("该投诉暂无关联的介入记录");
      judgeSellerDialogVisible.value = false;
      return;
    }

    // 先开始判决（如果尚未开始）
    await startJudgment(interventionNo);

    // 执行判决 - 支持卖家 (judgmentResult=2)
    const res = await judgeIntervention(interventionNo, {
      judgmentResult: 2,
      judgmentDesc: judgeSellerForm.reason,
      compensationAmount: 0
    });

    if (res.data && res.data.code === 200) {
      // 如果开启自动回复，添加平台自动回复到本地消息列表
      if (judgeSellerForm.autoReply && currentComplaint.value) {
        currentComplaint.value.messages = currentComplaint.value.messages || [];
        currentComplaint.value.messages.push({
          sender: "admin",
          content: `系统通知：平台已判决商家胜诉，理由：${judgeSellerForm.reason}`,
          time: new Date().toLocaleString(),
          isPlatform: true,
          images: [],
        });
      }

      ElMessage.success("判决成功，已通知买家和商家");
      judgeSellerDialogVisible.value = false;
      fetchComplaintList(); // 刷新列表
    } else {
      ElMessage.error(res.data?.message || "判决处理失败");
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error("判决处理失败", error);
      ElMessage.error("判决处理失败: " + (error.message || "网络错误"));
    }
  }
};

// 申请平台介入
const platformIntervention = (row) => {
  currentComplaint.value = row;
  platformInterventionVisible.value = true;
};

// 显示回复对话框
const showReplyDialog = (row) => {
  currentComplaint.value = row;
  replyForm.content = "";
  replyForm.images = [];
  replyForm.platformSign = true;
  replyDialogVisible.value = true;
};

// 选择快捷回复
const selectQuickReply = (quickReply) => {
  replyForm.content = quickReply.content;
};

// 提交回复
const submitReply = () => {
  if (!replyForm.content.trim()) {
    ElMessage.warning("请输入回复内容");
    return;
  }

  // 添加回复到消息列表
  if (currentComplaint.value) {
    currentComplaint.value.messages.push({
      sender: "admin",
      content: replyForm.content,
      time: new Date().toLocaleString(),
      isPlatform: replyForm.platformSign,
      images: replyForm.images.map((file) => URL.createObjectURL(file.raw)),
    });

    ElMessage.success("回复已发送");
    replyDialogVisible.value = false;
  }
};

onMounted(() => {
  fetchComplaintList();
});
</script>

<style lang="scss" scoped>
.complaint-container {
  padding: 20px;

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .search-form {
    margin-bottom: 20px;
  }

  .pagination-container {
    margin-top: 20px;
    display: flex;
    justify-content: flex-end;
  }

  .communication-record {
    .record-header {
      margin-bottom: 20px;
      padding-bottom: 10px;
      border-bottom: 1px solid #eee;
      display: flex;
      justify-content: space-between;
    }

    .messages-container {
      max-height: 400px;
      overflow-y: auto;
      margin-bottom: 20px;

      .message-item {
        margin-bottom: 15px;
        padding: 10px;
        border-radius: 5px;
        position: relative;

        .message-sender {
          font-weight: bold;
          margin-bottom: 5px;
        }

        .message-time {
          font-size: 12px;
          color: #999;
          margin-bottom: 5px;
        }

        .message-content {
          line-height: 1.5;
        }

        .message-images {
          margin-top: 10px;
          display: flex;
          flex-wrap: wrap;
        }
      }

      .user-message {
        background-color: #f2f6fc;
        margin-right: 20%;
      }

      .admin-message {
        background-color: #ecf5ff;
        margin-left: 20%;
      }
    }

    .reply-form {
      .upload-container {
        margin: 10px 0;
      }

      .reply-actions {
        display: flex;
        justify-content: flex-end;
        margin-top: 10px;
      }
    }
  }

  .order-snapshot {
    .product-list {
      margin-top: 20px;

      h4 {
        margin-bottom: 10px;
      }
    }
  }

  .form-help {
    margin-left: 10px;
    color: #909399;
    font-size: 13px;
  }

  .notification-list {
    .notification-content {
      padding: 8px 0;
    }
  }

  .empty-notifications {
    text-align: center;
    padding: 30px 0;
    color: #909399;
  }
}

.quick-reply-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 10px;
}

.communication-record {
  .messages-container {
    .message-item {
      &.platform-message {
        background-color: #f0f9eb;
        margin-left: 20%;
        border-left: 3px solid #67c23a;
      }
    }
  }
}

.operation-buttons {
  display: flex;
  flex-direction: column;
  gap: 8px;

  .button-group {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }
}
</style> 