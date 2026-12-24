<template>
  <div class="commission-income">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>佣金收入</span>
        </div>
      </template>

      <!-- 汇总统计 -->
      <div class="summary-cards">
        <div class="summary-card">
          <div class="summary-label">佣金总余额</div>
          <div class="summary-value" style="color: #409EFF">
            ¥{{ parseFloat(summaryData.totalAvailableBalance || 0).toFixed(2) }}
          </div>
        </div>
        <div class="summary-card">
          <div class="summary-label">待结算佣金总金额</div>
          <div class="summary-value" style="color: #E6A23C">
            ¥{{ parseFloat(summaryData.totalPendingAmount || 0).toFixed(2) }}
          </div>
        </div>
      </div>

      <!-- 搜索表单 -->
      <el-form :model="searchForm" inline class="search-form">
        <el-form-item label="获佣用户">
          <el-input
            v-model="searchForm.userKeyword"
            placeholder="用户ID / 昵称"
            clearable
            style="width: 160px"
          />
        </el-form-item>
        <el-form-item label="结算状态">
          <el-select
            v-model="searchForm.status"
            placeholder="全部"
            clearable
          >
            <el-option label="待结算" :value="0" />
            <el-option label="已结算" :value="1" />
            <el-option label="已扣除" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="佣金类型">
          <el-select
            v-model="searchForm.settleType"
            placeholder="全部"
            clearable
          >
            <el-option label="会员返现T+2" :value="1" />
            <el-option label="交易佣金T+10" :value="2" />
            <el-option label="代理商返佣T+2" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="时间范围">
          <el-date-picker
            v-model="searchForm.dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 数据表格 -->
      <el-table
        :data="tableData"
        style="width: 100%"
        v-loading="loading"
      >
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="userNickname" label="获佣用户" width="180">
          <template #default="scope">
            <div style="display: flex; align-items: center; gap: 8px">
              <el-avatar :size="32" :src="scope.row.userAvatar">
                <el-icon><UserFilled /></el-icon>
              </el-avatar>
              <div>
                <div>
                  {{ scope.row.userNickname }}
                  <el-tag v-if="scope.row.userDeleted" size="small" type="danger" style="margin-left: 4px">已删除</el-tag>
                </div>
                <div style="font-size: 12px; color: #999">ID: {{ scope.row.userId }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="sourceDescription" label="佣金来源" min-width="200" />
        <el-table-column prop="orderNo" label="关联订单" width="200" />
        <el-table-column prop="commissionAmount" label="佣金金额" width="110">
          <template #default="scope">
            <span style="color: #FF6A00; font-weight: 500">
              +{{ parseFloat(scope.row.commissionAmount).toFixed(2) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="balanceBefore" label="变动前金额" width="120">
          <template #default="scope">
            <span v-if="scope.row.balanceBefore != null">
              ¥{{ parseFloat(scope.row.balanceBefore).toFixed(2) }}
            </span>
            <span v-else style="color: #ccc">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="balanceAfter" label="变动后金额" width="120">
          <template #default="scope">
            <span v-if="scope.row.balanceAfter != null">
              ¥{{ parseFloat(scope.row.balanceAfter).toFixed(2) }}
            </span>
            <span v-else style="color: #ccc">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="baseAmount" label="商品价格" width="110">
          <template #default="scope">
            {{ scope.row.baseAmount ? parseFloat(scope.row.baseAmount).toFixed(2) : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="commissionRate" label="佣金比例" width="100">
          <template #default="scope">
            {{ scope.row.commissionRate ? (parseFloat(scope.row.commissionRate) * 100).toFixed(1) + '%' : '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="commissionLevel" label="层级" width="80">
          <template #default="scope">
            <el-tag size="small" :type="scope.row.commissionLevel === 1 ? '' : 'info'">
              {{ scope.row.commissionLevel === 1 ? '一级' : '二级' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="90">
          <template #default="scope">
            <el-tag :type="getStatusType(scope.row.status)" size="small">
              {{ scope.row.statusText }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="totalBalance" label="佣金总金额" width="120">
          <template #default="scope">
            <span style="color: #67C23A; font-weight: 500">
              ¥{{ parseFloat(scope.row.totalBalance || 0).toFixed(2) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="availableBalance" label="已结算佣金余额" width="130">
          <template #default="scope">
            <span style="color: #409EFF; font-weight: 500">
              ¥{{ parseFloat(scope.row.availableBalance || 0).toFixed(2) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="pendingAmount" label="待结算" width="110">
          <template #default="scope">
            <span style="color: #E6A23C; font-weight: 500">
              ¥{{ parseFloat(scope.row.pendingAmount || 0).toFixed(2) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="settleTypeText" label="结算类型" width="120">
          <template #default="scope">
            <el-tag size="small" type="info">{{ scope.row.settleTypeText }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="160" />
        <el-table-column prop="settleTime" label="结算时间" width="180">
          <template #default="scope">
            <template v-if="scope.row.settleTime">
              {{ scope.row.settleTime }}
            </template>
            <template v-else-if="scope.row.expectedSettleTime">
              <span style="color: #E6A23C">预计 {{ scope.row.expectedSettleTime }}</span>
            </template>
            <template v-else>-</template>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="scope">
            <el-button
              size="small"
              type="primary"
              link
              @click="handleViewDetails(scope.row)"
            >
              详情
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div class="pagination-container">
        <el-pagination
          :current-page="pagination.currentPage"
          :page-size="pagination.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="pagination.total"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 查看详情对话框 -->
    <el-dialog v-model="detailsDialogVisible" title="佣金收入详情" width="550px">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="记录ID">{{ currentRecord.id }}</el-descriptions-item>
        <el-descriptions-item label="获佣用户">
          <div style="display: flex; align-items: center; gap: 8px">
            <el-avatar :size="28" :src="currentRecord.userAvatar">
              <el-icon><UserFilled /></el-icon>
            </el-avatar>
            <span>
              {{ currentRecord.userNickname }}（ID: {{ currentRecord.userId }}）
              <el-tag v-if="currentRecord.userDeleted" size="small" type="danger" style="margin-left: 4px">已删除</el-tag>
            </span>
          </div>
        </el-descriptions-item>
        <el-descriptions-item label="佣金来源" :span="2">{{ currentRecord.sourceDescription }}</el-descriptions-item>
        <el-descriptions-item label="关联订单" :span="2">{{ currentRecord.orderNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="商品价格">
          {{ currentRecord.baseAmount ? parseFloat(currentRecord.baseAmount).toFixed(2) + ' 元' : '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="佣金比例">
          {{ currentRecord.commissionRate ? (parseFloat(currentRecord.commissionRate) * 100).toFixed(1) + '%' : '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="佣金金额">
          <span style="color: #FF6A00; font-weight: bold">
            {{ parseFloat(currentRecord.commissionAmount).toFixed(2) }} 元
          </span>
        </el-descriptions-item>
        <el-descriptions-item label="佣金层级">
          {{ currentRecord.commissionLevel === 1 ? '一级（直推）' : '二级（间推）' }}
        </el-descriptions-item>
        <el-descriptions-item label="结算状态">
          <el-tag :type="getStatusType(currentRecord.status)" size="small">
            {{ currentRecord.statusText }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="结算类型">{{ currentRecord.settleTypeText }}</el-descriptions-item>
        <el-descriptions-item label="佣金总金额">
          <span style="color: #67C23A; font-weight: 500">¥{{ parseFloat((parseFloat(currentRecord.availableBalance || 0) + parseFloat(currentRecord.pendingAmount || 0)).toFixed(2)) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="已结算佣金余额">
          <span style="color: #409EFF; font-weight: 500">¥{{ parseFloat(currentRecord.availableBalance || 0).toFixed(2) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="待结算">
          <span style="color: #E6A23C; font-weight: 500">¥{{ parseFloat(currentRecord.pendingAmount || 0).toFixed(2) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="变动前金额">
          <span v-if="currentRecord.balanceBefore != null">¥{{ parseFloat(currentRecord.balanceBefore).toFixed(2) }}</span>
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item label="变动后金额">
          <span v-if="currentRecord.balanceAfter != null">¥{{ parseFloat(currentRecord.balanceAfter).toFixed(2) }}</span>
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ currentRecord.createTime }}</el-descriptions-item>
        <el-descriptions-item label="预计结算">{{ currentRecord.expectedSettleTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="实际结算" v-if="currentRecord.settleTime">
          {{ currentRecord.settleTime }}
        </el-descriptions-item>
        <el-descriptions-item label="备注" v-if="currentRecord.remark" :span="2">
          {{ currentRecord.remark }}
        </el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from "vue";
import { ElMessage } from "element-plus";
import { UserFilled } from "@element-plus/icons-vue";
import { getCommissionSummary, getCommissionRecordList } from '@/api';

// 搜索表单
const searchForm = reactive({
  userKeyword: "",
  status: null,
  settleType: null,
  dateRange: null,
});

// 表格数据
const tableData = ref([]);
const loading = ref(false);

// 分页参数
const pagination = reactive({
  currentPage: 1,
  pageSize: 10,
  total: 0,
});

// 对话框控制
const detailsDialogVisible = ref(false);
const currentRecord = ref({});

// 汇总数据
const summaryData = reactive({
  totalAvailableBalance: 0,
  totalPendingAmount: 0,
});

// 获取汇总数据
const fetchSummary = async () => {
  try {
    const res = await getCommissionSummary();
    if (res.data.code === 200 && res.data.data) {
      summaryData.totalAvailableBalance = res.data.data.totalAvailableBalance || 0;
      summaryData.totalPendingAmount = res.data.data.totalPendingAmount || 0;
    }
  } catch (error) {
    console.error('获取佣金汇总失败:', error);
  }
};

// 获取分页数据
const fetchData = async () => {
  loading.value = true;

  try {
    const params = {
      page: pagination.currentPage,
      pageSize: pagination.pageSize
    };

    if (searchForm.userKeyword) {
      const keyword = searchForm.userKeyword.trim();
      if (/^\d+$/.test(keyword)) {
        params.userId = keyword;
      } else {
        params.userNickname = keyword;
      }
    }
    if (searchForm.status !== null && searchForm.status !== '') {
      params.status = searchForm.status;
    }
    if (searchForm.settleType !== null && searchForm.settleType !== '') {
      params.settleType = searchForm.settleType;
    }
    if (searchForm.dateRange && searchForm.dateRange.length === 2) {
      params.startTime = searchForm.dateRange[0] + ' 00:00:00';
      params.endTime = searchForm.dateRange[1] + ' 23:59:59';
    }

    const res = await getCommissionRecordList(params);

    if (res.data.code === 200 && res.data.data) {
      const data = res.data.data;
      tableData.value = data.list || data.items || data.records || [];
      pagination.total = data.total || 0;
    } else {
      ElMessage.error(res.data.message || '获取佣金记录失败');
      tableData.value = [];
      pagination.total = 0;
    }
  } catch (error) {
    console.error('获取佣金记录失败:', error);
    ElMessage.error('网络错误，请稍后重试');
    tableData.value = [];
    pagination.total = 0;
  } finally {
    loading.value = false;
  }
};

onMounted(() => {
  fetchData();
  fetchSummary();
});

// 状态标签类型
const getStatusType = (status) => {
  const typeMap = { 0: 'warning', 1: 'success', 2: 'danger' };
  return typeMap[status] || 'info';
};

// 搜索
const handleSearch = () => {
  pagination.currentPage = 1;
  fetchData();
};

// 重置
const handleReset = () => {
  searchForm.userKeyword = "";
  searchForm.status = null;
  searchForm.settleType = null;
  searchForm.dateRange = null;
  handleSearch();
};

// 分页
const handleSizeChange = (size) => {
  pagination.pageSize = size;
  fetchData();
};

const handleCurrentChange = (page) => {
  pagination.currentPage = page;
  fetchData();
};

// 查看详情
const handleViewDetails = (row) => {
  currentRecord.value = row;
  detailsDialogVisible.value = true;
};
</script>

<style lang="scss" scoped>
.commission-income {
  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    font-size: 18px;
    font-weight: bold;
  }

  .search-form {
    margin-bottom: 20px;
  }

  .summary-cards {
    display: flex;
    gap: 20px;
    margin-bottom: 20px;
  }

  .summary-card {
    flex: 1;
    padding: 16px 24px;
    background: #f9fafc;
    border-radius: 8px;
    border: 1px solid #ebeef5;
  }

  .summary-label {
    font-size: 13px;
    color: #909399;
    margin-bottom: 8px;
  }

  .summary-value {
    font-size: 24px;
    font-weight: 600;
  }

  .pagination-container {
    margin-top: 20px;
    display: flex;
    justify-content: flex-end;
  }
}
</style>