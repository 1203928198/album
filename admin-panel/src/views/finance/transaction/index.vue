<template>
  <div class="transaction-container">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>交易记录</span>
        </div>
      </template>
      
      <el-form :model="searchForm" inline class="search-form">
        <el-form-item label="订单号">
          <el-input v-model="searchForm.keyword" placeholder="请输入订单号" clearable />
        </el-form-item>
        <el-form-item label="用户名">
          <el-input v-model="searchForm.username" placeholder="请输入用户名" clearable />
        </el-form-item>
        <el-form-item label="交易类型">
          <el-select v-model="searchForm.transactionType" placeholder="请选择交易类型" clearable>
            <el-option label="全部" value="" />
            <el-option label="收入" value="income" />
            <el-option label="支出" value="expense" />
            <el-option label="退款" value="refund" />
          </el-select>
        </el-form-item>
        <el-form-item label="交易时间">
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
      
      <el-table :data="transactionList" style="width: 100%" v-loading="loading">
        <el-table-column prop="transactionNo" label="交易流水号" />
        <el-table-column prop="transactionType" label="交易类型" >
          <template #default="scope">
            <el-tag :type="getTransactionType(scope.row.transactionType)">{{ scope.row.transactionType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="amount" label="交易金额" />
        <el-table-column prop="status" label="交易状态">
          <template #default="scope">
            <el-tag :type="getTransactionStatus(scope.row.status)">{{ scope.row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="交易时间" />
        <el-table-column label="操作" width="150">
          <template #default="scope">
<!--            <el-button size="small" @click="viewDetails(scope.row)">查看详情</el-button>-->
            <el-button type="primary" link @click="viewDetail(scope.row)"
            >查看详情</el-button
            >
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
    
    <el-dialog
      v-model="dialogVisible"
      title="交易详情"
      width="50%"
    >
      <div v-if="currentTransaction">
        <h3>基本信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="交易号">{{ currentTransaction.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="交易金额">{{ currentTransaction.amount }}</el-descriptions-item>
          <el-descriptions-item label="交易类型">{{ currentTransaction.typeName }}</el-descriptions-item>
          <el-descriptions-item label="交易时间">{{ currentTransaction.createTime }}</el-descriptions-item>
        </el-descriptions>
        
        <h3>用户信息</h3>
        <el-descriptions :column="2" border>
          <el-descriptions-item label="用户名">{{ currentTransaction.username }}</el-descriptions-item>
          <el-descriptions-item label="手机号">{{ currentTransaction.phone }}</el-descriptions-item>
        </el-descriptions>
        
        <h3>交易详情</h3>
        <el-descriptions :column="1" border>
          <el-descriptions-item label="交易描述">{{ currentTransaction.description }}</el-descriptions-item>
        </el-descriptions>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue';
import { getTransactionList } from "@/api";
import { ElMessage, ElMessageBox } from "element-plus";

// 搜索表单
const searchForm = ref({
  transactionNo: '',
  username: '',
  type: '',
  dateRange: []
})
// 分页参数
const currentPage = ref(1);
const pageSize = ref(10);
const total = ref(0);
const loading = ref(false);
const transactionList = ref([]);

// 对话框控制
const dialogVisible = ref(false)
const currentTransaction = ref(null)

// 获取交易列表
const fetchTransactionList = async () => {
  transactionList.value = [
    {
      keyword: '订单编号',
      transactionType: '交易类型',
      amount: '交易金额',
      status: '交易状态',
      createTime: '交易时间'
    },
  ];
  total.value = 15;
  try {
    const res = await getTransactionList({
      page: currentPage.value,
      limit: pageSize.value
      // transactionNo: searchForm.transactionNo,
      // username: searchForm.username,
      // type: searchForm.type,
      // startDate: searchForm.dateRange && searchForm.dateRange[0] ? searchForm.dateRange[0] : '',
      // endDate: searchForm.dateRange && searchForm.dateRange[1] ? searchForm.dateRange[1] : ''
    })

    if (res.data && res.data.code === 200) {
      console.log("订单列表------", res.data)
      transactionList.value = res.data.data.items;
      total.value = res.data.data.total
      // 更新订单状态选项
      // if (res.data.statusOptions && res.data.statusOptions.length > 0) {
      //   statusOptions.value = res.data.statusOptions
      // }
    } else {
      ElMessage.error(res.message || '获取订单列表失败')
    }
  } catch (error) {
    console.error('获取订单列表失败', error)
    ElMessage.error('获取订单列表失败')
  } finally {
    loading.value = false
  }
};

// 查看交易详情
const viewDetails = (row) => {
  currentTransaction.value = row
  dialogVisible.value = true
}

// 获取交易类型标签
const getTransactionType = (type) => {
  const typeMap = {
    income: 'success',
    expense: 'danger',
    refund: 'warning'
  }
  return typeMap[type] || 'info'
}

// 获取交易状态标签
const getTransactionStatus = (status) => {
  const statusMap = {
    success: 'success',
    pending: 'warning',
    failed: 'danger'
  }
  return statusMap[status] || 'info'
}

// 搜索操作
const handleSearch = () => {
  currentPage.value = 1
  fetchTransactionList()
}

// 重置搜索条件
const handleReset = () => {
  searchForm.value.orderNo = ''
  searchForm.value.username = ''
  searchForm.value.type = ''
  searchForm.value.dateRange = []
  handleSearch()
}

// 分页尺寸变化
const handleSizeChange = (size) => {
  pageSize.value = size
  // fetchTransactionList()
}

// 页码变化
const handleCurrentChange = (page) => {
  currentPage.value = page
  // fetchTransactionList()
}

// 组件挂载时获取数据
onMounted(() => {
  fetchTransactionList()
})
</script>

<style lang="scss" scoped>
.transaction-container {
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
  
  .pagination-container {
    margin-top: 20px;
    display: flex;
    justify-content: flex-end;
  }
  
  h3 {
    margin-top: 20px;
    margin-bottom: 10px;
    font-size: 16px;
  }
}
</style>