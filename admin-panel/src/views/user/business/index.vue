<template>
  <div class="business-container">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>商家申请审核</span>
          <el-button type="primary" @click="handleBatchApprove" :disabled="selectedRows.length === 0">
            批量审核通过
          </el-button>
        </div>
      </template>

      <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item label="商家名称">
          <el-input v-model="searchForm.name" placeholder="商家名称/联系人" clearable />
        </el-form-item>
        <el-form-item label="审核状态">
          <el-select v-model="searchForm.status" placeholder="请选择" clearable>
            <el-option label="全部" value="" />
            <el-option label="待审核" value="pending" />
            <el-option label="已通过" value="approved" />
            <el-option label="已拒绝" value="rejected" />
          </el-select>
        </el-form-item>
        <el-form-item label="申请时间">
          <el-date-picker
            v-model="searchForm.dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            format="YYYY-MM-DD"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table
        :data="businessList"
        style="width: 100%"
        v-loading="loading"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" />
        <el-table-column prop="id" label="申请ID" width="100" />
        <el-table-column label="商家信息" min-width="200">
          <template #default="scope">
            <div class="business-info">
              <el-avatar :size="40" :src="scope.row.avatar" />
              <div class="info-detail">
                <div class="name">{{ scope.row.businessName }}</div>
                <div class="contact">联系人：{{ scope.row.contactName }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="联系电话" width="130" />
        <el-table-column prop="email" label="邮箱" width="180" />
        <el-table-column prop="businessType" label="经营类型" width="120">
          <template #default="scope">
            <el-tag>{{ getBusinessType(scope.row.businessType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="审核状态" width="100">
          <template #default="scope">
            <el-tag :type="getStatusTagType(scope.row.status)">
              {{ getStatusText(scope.row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="applyTime" label="申请时间" width="180" />
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="scope">
            <el-button type="primary" link @click="handleViewDetail(scope.row)">查看详情</el-button>
            <el-button
              v-if="scope.row.status === 'pending'"
              type="success"
              link
              @click="handleApprove(scope.row)"
            >
              审核通过
            </el-button>
            <el-button
              v-if="scope.row.status === 'pending'"
              type="danger"
              link
              @click="handleReject(scope.row)"
            >
              拒绝
            </el-button>
            <el-button
              v-if="scope.row.status === 'approved'"
              type="info"
              link
              disabled
            >
              已通过
            </el-button>
            <el-button
              v-if="scope.row.status === 'rejected'"
              type="info"
              link
              disabled
            >
              已拒绝
            </el-button>
          </template>
        </el-table-column>
      </el-table>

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
    <el-dialog
      v-model="detailDialogVisible"
      title="商家申请详情"
      width="700px"
    >
      <div v-if="currentBusiness" class="detail-content">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="申请ID">{{ currentBusiness.id }}</el-descriptions-item>
          <el-descriptions-item label="申请状态">
            <el-tag :type="getStatusTagType(currentBusiness.status)">
              {{ getStatusText(currentBusiness.status) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="商家名称">{{ currentBusiness.businessName }}</el-descriptions-item>
          <el-descriptions-item label="经营类型">{{ getBusinessType(currentBusiness.businessType) }}</el-descriptions-item>
          <el-descriptions-item label="联系人">{{ currentBusiness.contactName }}</el-descriptions-item>
          <el-descriptions-item label="联系电话">{{ currentBusiness.phone }}</el-descriptions-item>
          <el-descriptions-item label="电子邮箱" :span="2">{{ currentBusiness.email }}</el-descriptions-item>
          <el-descriptions-item label="营业执照号" :span="2">{{ currentBusiness.businessLicense }}</el-descriptions-item>
          <el-descriptions-item label="经营地址" :span="2">{{ currentBusiness.address }}</el-descriptions-item>
          <el-descriptions-item label="经营范围" :span="2">{{ currentBusiness.businessScope }}</el-descriptions-item>
          <el-descriptions-item label="申请时间" :span="2">{{ currentBusiness.applyTime }}</el-descriptions-item>
        </el-descriptions>

        <div class="license-images" v-if="currentBusiness.licenseImages && currentBusiness.licenseImages.length">
          <h4>营业执照图片</h4>
          <div class="image-list">
            <el-image
              v-for="(img, index) in currentBusiness.licenseImages"
              :key="index"
              :src="img"
              :preview-src-list="currentBusiness.licenseImages"
              :initial-index="index"
              fit="cover"
              class="license-img"
            />
          </div>
        </div>

        <div v-if="currentBusiness.rejectReason && currentBusiness.status === 'rejected'" class="reject-reason">
          <h4>拒绝原因</h4>
          <p>{{ currentBusiness.rejectReason }}</p>
        </div>

        <div v-if="currentBusiness.approveNote && currentBusiness.status === 'approved'" class="approve-note">
          <h4>审核备注</h4>
          <p>{{ currentBusiness.approveNote }}</p>
        </div>
      </div>

      <template #footer>
        <span class="dialog-footer">
          <el-button @click="detailDialogVisible = false">关闭</el-button>
          <el-button
            v-if="currentBusiness && currentBusiness.status === 'pending'"
            type="success"
            @click="handleApprove(currentBusiness)"
          >
            审核通过
          </el-button>
          <el-button
            v-if="currentBusiness && currentBusiness.status === 'pending'"
            type="danger"
            @click="handleReject(currentBusiness)"
          >
            拒绝申请
          </el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 拒绝原因对话框 -->
    <el-dialog
      v-model="rejectDialogVisible"
      title="拒绝申请"
      width="500px"
    >
      <el-form :model="rejectForm" label-width="100px">
        <el-form-item label="拒绝原因" required>
          <el-input
            v-model="rejectForm.reason"
            type="textarea"
            :rows="4"
            placeholder="请输入拒绝原因，将通知申请人"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="rejectDialogVisible = false">取消</el-button>
          <el-button type="danger" @click="submitReject">确定拒绝</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 审核通过对话框 -->
    <el-dialog
      v-model="approveDialogVisible"
      title="审核通过"
      width="500px"
    >
      <el-form :model="approveForm" label-width="100px">
        <el-form-item label="审核备注">
          <el-input
            v-model="approveForm.note"
            type="textarea"
            :rows="3"
            placeholder="可选：输入审核备注信息"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="approveDialogVisible = false">取消</el-button>
          <el-button type="success" @click="submitApprove">确定通过</el-button>
        </span>
      </template>
    </el-dialog>
	</div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

// 搜索表单
const searchForm = reactive({
  name: '',
  status: '',
  dateRange: []
})

// 分页参数
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)
const loading = ref(false)
const businessList = ref([])
const selectedRows = ref([])

// 对话框控制
const detailDialogVisible = ref(false)
const rejectDialogVisible = ref(false)
const approveDialogVisible = ref(false)
const currentBusiness = ref(null)

// 拒绝表单
const rejectForm = reactive({
  reason: ''
})

// 审核表单
const approveForm = reactive({
  note: ''
})

// 获取商家申请列表
const getBusinessList = () => {
  loading.value = true

  // 模拟API请求
  setTimeout(() => {
    // 模拟数据
    businessList.value = [
      {
        id: 'BA001',
        businessName: '张三食品店',
        contactName: '张三',
        phone: '13800138001',
        email: 'zhangsan@example.com',
        businessType: 'food',
        status: 'pending',
        applyTime: '2025-04-20 10:23:45',
        avatar: 'https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png',
        businessLicense: '440106123456789',
        address: '广东省广州市天河区某某路123号',
        businessScope: '食品销售、餐饮服务',
        licenseImages: [
          'https://via.placeholder.com/300x200?text=营业执照正面',
          'https://via.placeholder.com/300x200?text=营业执照副本'
        ]
      },
      {
        id: 'BA002',
        businessName: '李四服装店',
        contactName: '李四',
        phone: '13900139002',
        email: 'lisi@example.com',
        businessType: 'clothing',
        status: 'approved',
        applyTime: '2025-04-19 14:35:12',
        avatar: 'https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png',
        businessLicense: '440106987654321',
        address: '广东省广州市海珠区某某街456号',
        businessScope: '服装零售、服装批发',
        approveNote: '资料齐全，审核通过',
        licenseImages: [
          'https://via.placeholder.com/300x200?text=营业执照正面'
        ]
      },
      {
        id: 'BA003',
        businessName: '王五数码商城',
        contactName: '王五',
        phone: '13600136003',
        email: 'wangwu@example.com',
        businessType: 'electronics',
        status: 'rejected',
        applyTime: '2025-04-18 09:15:30',
        avatar: 'https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png',
        businessLicense: '440106555555555',
        address: '广东省广州市白云区某某大道789号',
        businessScope: '电子产品销售、维修服务',
        rejectReason: '营业执照图片不清晰，请重新上传',
        licenseImages: [
          'https://via.placeholder.com/300x200?text=营业执照模糊'
        ]
      },
      {
        id: 'BA004',
        businessName: '赵六家居馆',
        contactName: '赵六',
        phone: '13700137004',
        email: 'zhaoliu@example.com',
        businessType: 'home',
        status: 'pending',
        applyTime: '2025-04-17 16:48:22',
        avatar: 'https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png',
        businessLicense: '440106666666666',
        address: '广东省广州市番禺区某某路321号',
        businessScope: '家具销售、家居用品零售',
        licenseImages: [
          'https://via.placeholder.com/300x200?text=营业执照正面',
          'https://via.placeholder.com/300x200?text=营业执照副本'
        ]
      }
    ]
    
    total.value = businessList.value.length
    loading.value = false
  }, 500)
}

// 获取经营类型文本
const getBusinessType = (type) => {
  const map = {
    food: '餐饮食品',
    clothing: '服装鞋帽',
    electronics: '数码电器',
    home: '家居家装',
    beauty: '美妆个护',
    sports: '运动户外',
    books: '图书文娱',
    other: '其他'
  }
  return map[type] || '未知'
}

// 获取状态文本
const getStatusText = (status) => {
  const map = {
    pending: '待审核',
    approved: '已通过',
    rejected: '已拒绝'
  }
  return map[status] || '未知'
}

// 获取状态标签类型
const getStatusTagType = (status) => {
  const map = {
    pending: 'warning',
    approved: 'success',
    rejected: 'danger'
  }
  return map[status] || ''
}

// 搜索操作
const handleSearch = () => {
  currentPage.value = 1
  getBusinessList()
}

// 重置搜索
const resetSearch = () => {
  searchForm.name = ''
  searchForm.status = ''
  searchForm.dateRange = []
  handleSearch()
}

// 分页尺寸变化
const handleSizeChange = (size) => {
  pageSize.value = size
  getBusinessList()
}

// 页码变化
const handleCurrentChange = (page) => {
  currentPage.value = page
  getBusinessList()
}

// 选择变化
const handleSelectionChange = (selection) => {
  selectedRows.value = selection
}

// 查看详情
const handleViewDetail = (row) => {
  currentBusiness.value = row
  detailDialogVisible.value = true
}

// 审核通过
const handleApprove = (row) => {
  currentBusiness.value = row
  approveForm.note = ''
  approveDialogVisible.value = true
}

// 提交审核通过
const submitApprove = () => {
  if (!currentBusiness.value) return

  // 模拟API请求
  setTimeout(() => {
    const index = businessList.value.findIndex(item => item.id === currentBusiness.value.id)
    if (index !== -1) {
      businessList.value[index].status = 'approved'
      businessList.value[index].approveNote = approveForm.note || '审核通过'
    }
    
    ElMessage.success(`商家申请 ${currentBusiness.value.businessName} 审核通过`)
    approveDialogVisible.value = false
    detailDialogVisible.value = false
  }, 300)
}

// 拒绝申请
const handleReject = (row) => {
  currentBusiness.value = row
  rejectForm.reason = ''
  rejectDialogVisible.value = true
}

// 提交拒绝
const submitReject = () => {
  if (!rejectForm.reason.trim()) {
    ElMessage.warning('请输入拒绝原因')
    return
  }

  if (!currentBusiness.value) return

  // 模拟API请求
  setTimeout(() => {
    const index = businessList.value.findIndex(item => item.id === currentBusiness.value.id)
    if (index !== -1) {
      businessList.value[index].status = 'rejected'
      businessList.value[index].rejectReason = rejectForm.reason
    }
    
    ElMessage.success(`已拒绝商家申请 ${currentBusiness.value.businessName}`)
    rejectDialogVisible.value = false
    detailDialogVisible.value = false
  }, 300)
}

// 批量审核通过
const handleBatchApprove = () => {
  const pendingRows = selectedRows.value.filter(row => row.status === 'pending')
  
  if (pendingRows.length === 0) {
    ElMessage.warning('请选择待审核的申请')
    return
  }

  ElMessageBox.confirm(
    `确定要批量通过 ${pendingRows.length} 个商家申请吗？`,
    '批量审核',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(() => {
    // 模拟API请求
    setTimeout(() => {
      pendingRows.forEach(row => {
        const index = businessList.value.findIndex(item => item.id === row.id)
        if (index !== -1) {
          businessList.value[index].status = 'approved'
          businessList.value[index].approveNote = '批量审核通过'
        }
      })
      
      ElMessage.success(`已批量通过 ${pendingRows.length} 个商家申请`)
    }, 300)
  }).catch(() => {})
}

// 页面初始化
onMounted(() => {
  getBusinessList()
})
</script>

<style lang="scss" scoped>
.business-container {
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

  .business-info {
    display: flex;
    align-items: center;
    gap: 12px;

    .info-detail {
      .name {
        font-weight: bold;
        margin-bottom: 4px;
      }

      .contact {
        font-size: 12px;
        color: #909399;
      }
    }
  }

  .detail-content {
    .license-images {
      margin-top: 20px;

      h4 {
        margin-bottom: 10px;
      }

      .image-list {
        display: flex;
        gap: 10px;
        flex-wrap: wrap;

        .license-img {
          width: 150px;
          height: 100px;
          cursor: pointer;
        }
      }
    }

    .reject-reason,
    .approve-note {
      margin-top: 20px;
      padding: 15px;
      background-color: #f5f7fa;
      border-radius: 4px;

      h4 {
        margin-bottom: 10px;
      }

      p {
        line-height: 1.6;
        color: #606266;
      }
    }

    .reject-reason {
      background-color: #fef0f0;
      border-left: 3px solid #f56c6c;
    }

    .approve-note {
      background-color: #f0f9ff;
      border-left: 3px solid #67c23a;
    }
  }
}
</style>