<template>
  <div class="merchant-onboard-container">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>商家申请管理</span>
          <el-button type="success" size="small" @click="handleRefresh">刷新</el-button>
        </div>
      </template>

      <!-- 搜索筛选区域 -->
      <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item label="申请单号">
          <el-input v-model="searchForm.applyNo" placeholder="请输入申请单号" clearable style="width: 200px;" />
        </el-form-item>
        <el-form-item label="商户号">
          <el-input v-model="searchForm.merchantNo" placeholder="请输入商户号" clearable style="width: 200px;" />
        </el-form-item>
        <el-form-item label="商家名称">
          <el-input v-model="searchForm.merchantName" placeholder="请输入商家名称" clearable style="width: 200px;" />
        </el-form-item>
        <el-form-item label="商家类型">
          <el-select v-model="searchForm.merchantType" placeholder="请选择商家类型" clearable style="width: 150px;">
            <el-option label="企业" value="ENTERPRISE" />
            <el-option label="个体工商户" value="INDIVIDUAL" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="searchForm.status" placeholder="请选择状态" clearable style="width: 150px;">
            <el-option label="待提交" value="PENDING" />
            <el-option label="已提交" value="SUBMITTED" />
            <el-option label="已通过" value="APPROVED" />
            <el-option label="已拒绝" value="REJECTED" />
            <el-option label="补充中" value="SUPPLEMENTING" />
            <el-option label="已冻结" value="FROZEN" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 统计卡片 -->
      <div class="statistics-cards">
        <el-row :gutter="20">
          <el-col :span="4">
            <el-card shadow="hover" class="stat-card">
              <div class="stat-item">
                <div class="stat-label">待提交</div>
                <div class="stat-value">{{ statistics.PENDING || 0 }}</div>
              </div>
            </el-card>
          </el-col>
          <el-col :span="4">
            <el-card shadow="hover" class="stat-card">
              <div class="stat-item">
                <div class="stat-label">已提交</div>
                <div class="stat-value">{{ statistics.SUBMITTED || 0 }}</div>
              </div>
            </el-card>
          </el-col>
          <el-col :span="4">
            <el-card shadow="hover" class="stat-card">
              <div class="stat-item">
                <div class="stat-label">已通过</div>
                <div class="stat-value success-text">{{ statistics.APPROVED || 0 }}</div>
              </div>
            </el-card>
          </el-col>
          <el-col :span="4">
            <el-card shadow="hover" class="stat-card">
              <div class="stat-item">
                <div class="stat-label">已拒绝</div>
                <div class="stat-value danger-text">{{ statistics.REJECTED || 0 }}</div>
              </div>
            </el-card>
          </el-col>
          <el-col :span="4">
            <el-card shadow="hover" class="stat-card">
              <div class="stat-item">
                <div class="stat-label">补充中</div>
                <div class="stat-value warning-text">{{ statistics.SUPPLEMENTING || 0 }}</div>
              </div>
            </el-card>
          </el-col>
          <el-col :span="4">
            <el-card shadow="hover" class="stat-card">
              <div class="stat-item">
                <div class="stat-label">今日新增</div>
                <div class="stat-value">{{ statistics.todayCount || 0 }}</div>
              </div>
            </el-card>
          </el-col>
        </el-row>
      </div>

      <!-- 列表表格 -->
      <el-table :data="onboardList" style="width: 100%" v-loading="loading" border>
        <el-table-column prop="applyNo" label="申请单号" width="200" />
        <el-table-column prop="merchantNo" label="商户号" width="180" />
        <el-table-column prop="merchantName" label="商家名称" width="200" show-overflow-tooltip />
        <el-table-column prop="merchantType" label="商家类型" width="120">
          <template #default="scope">
            <el-tag :type="scope.row.merchantType === 'ENTERPRISE' ? 'primary' : 'success'" size="small">
              {{ scope.row.merchantType === 'ENTERPRISE' ? '企业' : '个体工商户' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="statusDesc" label="状态" width="120">
          <template #default="scope">
            <el-tag :type="getStatusTagType(scope.row.status)" size="small">
              {{ scope.row.statusDesc }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="启用的支付通道" width="180">
          <template #default="scope">
            <div v-if="scope.row.enabledChannels && scope.row.enabledChannels.length > 0">
              <el-tag
                v-for="channel in scope.row.enabledChannels"
                :key="channel.channelCode"
                size="small"
                style="margin-right: 5px; margin-bottom: 5px;"
              >
                {{ channel.channelName }}
              </el-tag>
            </div>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="申请时间" width="180" />
        <el-table-column prop="updateTime" label="更新时间" width="180" />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="scope">
            <el-button type="primary" link @click="handleViewDetail(scope.row)">查看详情</el-button>
            <el-button type="success" link @click="handleEdit(scope.row)">修改资料</el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div class="pagination-container">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 详情对话框 -->
    <el-dialog v-model="detailVisible" title="商家进件详情" width="70%" top="5vh">
      <div class="detail-content" v-if="currentOnboard">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="申请单号">{{ currentOnboard.applyNo }}</el-descriptions-item>
          <el-descriptions-item label="商户号">{{ currentOnboard.merchantNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="用户ID">{{ currentOnboard.userId }}</el-descriptions-item>
          <el-descriptions-item label="商家名称">{{ currentOnboard.merchantName }}</el-descriptions-item>
          <el-descriptions-item label="商家简称">{{ currentOnboard.shortName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="商家类型">
            <el-tag :type="currentOnboard.merchantType === 'ENTERPRISE' ? 'primary' : 'success'" size="small">
              {{ currentOnboard.merchantType === 'ENTERPRISE' ? '企业' : '个体工商户' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="经营类目">{{ currentOnboard.mcc || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="getStatusTagType(currentOnboard.status)" size="small">
              {{ currentOnboard.statusDesc }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="省份">{{ currentOnboard.province || '-' }}</el-descriptions-item>
          <el-descriptions-item label="城市">{{ currentOnboard.city || '-' }}</el-descriptions-item>
          <el-descriptions-item label="区县">{{ currentOnboard.district || '-' }}</el-descriptions-item>
          <el-descriptions-item label="详细地址" :span="2">{{ currentOnboard.address || '-' }}</el-descriptions-item>
          <el-descriptions-item label="启用的支付通道" :span="2">
            <div v-if="currentOnboard.enabledChannels && currentOnboard.enabledChannels.length > 0">
              <el-tag
                v-for="channel in currentOnboard.enabledChannels"
                :key="channel.channelCode"
                size="small"
                style="margin-right: 5px; margin-bottom: 5px;"
              >
                {{ channel.channelName }} ({{ channel.channelCode }})
              </el-tag>
            </div>
            <span v-else>-</span>
          </el-descriptions-item>
          <el-descriptions-item label="拒绝原因" :span="2" v-if="currentOnboard.rejectReason">
            <div class="reject-reason">{{ currentOnboard.rejectReason }}</div>
          </el-descriptions-item>
          <el-descriptions-item label="审核人">{{ currentOnboard.reviewerName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="审核时间">{{ currentOnboard.reviewTime || '-' }}</el-descriptions-item>
          <el-descriptions-item label="审核备注" :span="2" v-if="currentOnboard.reviewComment">
            {{ currentOnboard.reviewComment }}
          </el-descriptions-item>
          <el-descriptions-item label="补件次数">{{ currentOnboard.supplementCount || 0 }}</el-descriptions-item>
          <el-descriptions-item label="申请时间">{{ currentOnboard.createTime }}</el-descriptions-item>
          <el-descriptions-item label="更新时间">{{ currentOnboard.updateTime }}</el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="detailVisible = false">关闭</el-button>
          <el-button type="success" @click="handleEditFromDetail">修改资料</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 修改资料对话框 -->
    <el-dialog v-model="editVisible" title="修改商家资料" width="600px">
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="120px">
        <el-form-item label="申请单号">
          <span>{{ editForm.applyNo }}</span>
        </el-form-item>
        <el-form-item label="商家名称" prop="merchantName">
          <el-input v-model="editForm.merchantName" placeholder="请输入商家名称" />
        </el-form-item>
        <el-form-item label="商家简称" prop="shortName">
          <el-input v-model="editForm.shortName" placeholder="请输入商家简称" />
        </el-form-item>
        <el-form-item label="经营类目" prop="mcc">
          <el-input v-model="editForm.mcc" placeholder="请输入经营类目编码" />
        </el-form-item>
        <el-form-item label="省份" prop="province">
          <el-input v-model="editForm.province" placeholder="请输入省份" />
        </el-form-item>
        <el-form-item label="城市" prop="city">
          <el-input v-model="editForm.city" placeholder="请输入城市" />
        </el-form-item>
        <el-form-item label="区县" prop="district">
          <el-input v-model="editForm.district" placeholder="请输入区县" />
        </el-form-item>
        <el-form-item label="详细地址" prop="address">
          <el-input v-model="editForm.address" type="textarea" :rows="3" placeholder="请输入详细地址" />
        </el-form-item>
        <el-form-item label="修改原因" prop="editReason">
          <el-input v-model="editForm.editReason" type="textarea" :rows="3" placeholder="请输入修改原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="editVisible = false">取消</el-button>
          <el-button type="primary" @click="submitEdit">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getMerchantOnboardList,
  getMerchantOnboardDetail,
  updateMerchantOnboardInfo,
  getMerchantOnboardStatistics
} from '@/api'

// 搜索表单
const searchForm = reactive({
  applyNo: '',
  merchantNo: '',
  merchantName: '',
  merchantType: '',
  status: ''
})

// 分页参数
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)
const loading = ref(false)
const onboardList = ref([])

// 统计数据
const statistics = ref({})

// 详情对话框
const detailVisible = ref(false)
const currentOnboard = ref(null)

// 修改资料对话框
const editVisible = ref(false)
const editFormRef = ref(null)
const editForm = reactive({
  applyNo: '',
  merchantName: '',
  shortName: '',
  mcc: '',
  province: '',
  city: '',
  district: '',
  address: '',
  editReason: ''
})

// 修改资料表单验证规则
const editRules = {
  merchantName: [
    { required: true, message: '请输入商家名称', trigger: 'blur' },
    { min: 2, max: 100, message: '长度在 2 到 100 个字符', trigger: 'blur' }
  ],
  shortName: [
    { required: true, message: '请输入商家简称', trigger: 'blur' },
    { min: 2, max: 50, message: '长度在 2 到 50 个字符', trigger: 'blur' }
  ],
  address: [
    { required: true, message: '请输入详细地址', trigger: 'blur' }
  ],
  editReason: [
    { required: true, message: '请输入修改原因', trigger: 'blur' },
    { min: 5, message: '修改原因不能少于5个字符', trigger: 'blur' }
  ]
}

// 获取状态标签类型
const getStatusTagType = (status) => {
  const typeMap = {
    PENDING: 'info',
    SUBMITTED: 'primary',
    APPROVED: 'success',
    REJECTED: 'danger',
    SUPPLEMENTING: 'warning',
    FROZEN: 'info'
  }
  return typeMap[status] || 'info'
}

// 获取商家进件列表
const fetchOnboardList = async () => {
  loading.value = true
  try {
    const params = {
      current: currentPage.value,
      size: pageSize.value,
      ...searchForm
    }

    const res = await getMerchantOnboardList(params)
    if (res.data && res.data.code === 200) {
      onboardList.value = res.data.data.records || []
      total.value = res.data.data.total || 0
    }
  } catch (error) {
    console.error('获取商家进件列表失败', error)
    ElMessage.error('获取商家进件列表失败')
  } finally {
    loading.value = false
  }
}

// 获取统计数据
const fetchStatistics = async () => {
  try {
    const res = await getMerchantOnboardStatistics()
    if (res.data && res.data.code === 200) {
      statistics.value = {
        ...res.data.data.statusStatistics,
        todayCount: res.data.data.todayCount
      }
    }
  } catch (error) {
    console.error('获取统计数据失败', error)
  }
}

// 搜索
const handleSearch = () => {
  currentPage.value = 1
  fetchOnboardList()
}

// 重置搜索
const resetSearch = () => {
  searchForm.applyNo = ''
  searchForm.merchantNo = ''
  searchForm.merchantName = ''
  searchForm.merchantType = ''
  searchForm.status = ''
  currentPage.value = 1
  fetchOnboardList()
}

// 刷新
const handleRefresh = () => {
  fetchOnboardList()
  fetchStatistics()
}

// 查看详情
const handleViewDetail = async (row) => {
  try {
    const res = await getMerchantOnboardDetail(row.applyNo)
    if (res.data && res.data.code === 200) {
      currentOnboard.value = res.data.data
      detailVisible.value = true
    }
  } catch (error) {
    console.error('获取商家进件详情失败', error)
    ElMessage.error('获取商家进件详情失败')
  }
}

// 修改资料
const handleEdit = (row) => {
  editForm.applyNo = row.applyNo
  editForm.merchantName = row.merchantName
  editForm.shortName = row.shortName || ''
  editForm.mcc = row.mcc || ''
  editForm.province = row.province || ''
  editForm.city = row.city || ''
  editForm.district = row.district || ''
  editForm.address = row.address || ''
  editForm.editReason = ''

  editVisible.value = true
}

// 从详情对话框打开修改对话框
const handleEditFromDetail = () => {
  if (currentOnboard.value) {
    handleEdit(currentOnboard.value)
    detailVisible.value = false
  }
}

// 提交修改
const submitEdit = async () => {
  if (!editFormRef.value) return

  await editFormRef.value.validate(async (valid) => {
    if (valid) {
      try {
        const res = await updateMerchantOnboardInfo({
          applyNo: editForm.applyNo,
          merchantName: editForm.merchantName,
          shortName: editForm.shortName,
          mcc: editForm.mcc,
          province: editForm.province,
          city: editForm.city,
          district: editForm.district,
          address: editForm.address,
          editReason: editForm.editReason
        })

        if (res.data && res.data.code === 200) {
          ElMessage.success('商家资料修改成功')
          editVisible.value = false
          fetchOnboardList()
        } else {
          ElMessage.error(res.data.message || '修改失败')
        }
      } catch (error) {
        console.error('修改商家资料失败', error)
        ElMessage.error('修改商家资料失败')
      }
    }
  })
}

// 分页
const handleSizeChange = (size) => {
  pageSize.value = size
  fetchOnboardList()
}

const handleCurrentChange = (page) => {
  currentPage.value = page
  fetchOnboardList()
}

// 组件挂载时加载数据
onMounted(() => {
  fetchOnboardList()
  fetchStatistics()
})
</script>

<style lang="scss" scoped>
.merchant-onboard-container {
  padding: 20px;

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .search-form {
    margin-bottom: 20px;
  }

  .statistics-cards {
    margin-bottom: 20px;

    .stat-card {
      cursor: pointer;
      transition: all 0.3s;

      &:hover {
        transform: translateY(-5px);
      }

      .stat-item {
        text-align: center;
        padding: 10px 0;

        .stat-label {
          font-size: 14px;
          color: #909399;
          margin-bottom: 10px;
        }

        .stat-value {
          font-size: 28px;
          font-weight: bold;
          color: #303133;

          &.success-text {
            color: #67c23a;
          }

          &.danger-text {
            color: #f56c6c;
          }

          &.warning-text {
            color: #e6a23c;
          }
        }
      }
    }
  }

  .pagination-container {
    margin-top: 20px;
    display: flex;
    justify-content: flex-end;
  }

  .detail-content {
    max-height: 600px;
    overflow-y: auto;

    .reject-reason {
      color: #f56c6c;
      font-weight: bold;
    }
  }
}
</style>
