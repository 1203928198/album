<template>
  <div class="merchant-container">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>商家管理</span>
        </div>
      </template>

      <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item>
          <el-input v-model="searchForm.keyword" placeholder="商家名称/手机/邮箱" clearable />
        </el-form-item>
        <el-form-item>
          <el-select v-model="searchForm.status" placeholder="商家状态" clearable>
            <el-option label="全部" value="" />
            <el-option label="正常" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="merchantList" style="width: 100%" v-loading="loading">
        <el-table-column label="商家头像" width="80">
          <template #default="scope">
            <el-avatar :size="40"
              :src="scope.row.avatarName ? 'http://124.223.114.195:6777/avatar/' + scope.row.avatarName : '/images/default-avatar.png'"
              @error="handleAvatarError">
              {{ scope.row.username ? scope.row.username.charAt(0).toUpperCase() : 'M' }}
            </el-avatar>
          </template>
        </el-table-column>
        <el-table-column label="店铺头像" width="80">
          <template #default="scope">
            <el-avatar :size="40" :src="scope.row.shopAvatar || '/images/default-shop.png'" @error="handleAvatarError">
              {{ scope.row.shopName ? scope.row.shopName.charAt(0).toUpperCase() : 'S' }}
            </el-avatar>
          </template>
        </el-table-column>
        <el-table-column prop="id" label="商家编号" width="100" />
        <el-table-column prop="username" label="商家名称" />
        <el-table-column prop="shopName" label="店铺名称" />
        <el-table-column prop="phone" label="手机号" />
        <el-table-column prop="email" label="邮箱" />
        <el-table-column prop="membershipLevel" label="会员等级" width="120" />
        <el-table-column prop="productCount" label="商品数量" width="100" />
        <el-table-column prop="balance" label="账户余额" width="120">
          <template #default="scope">
            {{ formatCurrency(scope.row.balance) }}
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <el-tag :type="scope.row.enabled ? 'success' : 'danger'">
              {{ scope.row.enabled ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="注册时间" width="180" />
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="scope">
            <el-button type="primary" link @click="handleEdit(scope.row)">编辑</el-button>
            <el-button type="danger" link @click="handleStatusChange(scope.row)">
              {{ scope.row.enabled ? '禁用' : '启用' }}
            </el-button>
            <el-button type="danger" link @click="handleDelete(scope.row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination v-model:current-page="currentPage" v-model:page-size="pageSize" :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper" :total="total" @size-change="handleSizeChange"
          @current-change="handleCurrentChange" />
      </div>
    </el-card>

    <!-- 商家表单对话框 -->
    <el-dialog v-model="merchantDialogVisible" title="编辑商家信息" width="600px">
      <el-form ref="merchantFormRef" :model="merchantForm" :rules="merchantRules" label-width="120px">
        <el-form-item label="商家头像">
          <div class="avatar-uploader-container">
            <el-avatar :size="100" :src="merchantForm.avatar || '/images/default-avatar.png'"
              @error="handleAvatarError">
              {{ merchantForm.username ? merchantForm.username.charAt(0).toUpperCase() : 'M' }}
            </el-avatar>
            <el-upload class="avatar-uploader" action="#" :http-request="uploadMerchantAvatar" :show-file-list="false"
              :before-upload="beforeAvatarUpload">
              <el-button type="primary" size="small">更换头像</el-button>
            </el-upload>
          </div>
        </el-form-item>
        <el-form-item label="店铺头像">
          <div class="avatar-uploader-container">
            <el-avatar :size="100" :src="merchantForm.shopAvatar || '/images/default-shop.png'"
              @error="handleAvatarError">
              {{ merchantForm.shopName ? merchantForm.shopName.charAt(0).toUpperCase() : 'S' }}
            </el-avatar>
            <el-upload class="avatar-uploader" action="#" :http-request="uploadShopAvatar" :show-file-list="false"
              :before-upload="beforeAvatarUpload">
              <el-button type="primary" size="small">更换店铺头像</el-button>
            </el-upload>
          </div>
        </el-form-item>
        <el-form-item label="商家编号">
          <span>{{ merchantForm.id }}</span>
        </el-form-item>
        <el-form-item label="商家名称">
          <span>{{ merchantForm.username }}</span>
        </el-form-item>
        <el-form-item label="店铺名称" prop="shopName">
          <el-input v-model="merchantForm.shopName" placeholder="请输入店铺名称" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="merchantForm.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="merchantForm.email" placeholder="请输入邮箱" />
        </el-form-item>
        <el-form-item label="会员等级" prop="membershipLevel">
          <el-select v-model="merchantForm.membershipLevel" placeholder="请选择会员等级" style="width: 100%;">
            <el-option label="普通会员" value="普通会员" />
            <el-option label="高级会员" value="高级会员" />
            <el-option label="VIP会员" value="VIP会员" />
          </el-select>
        </el-form-item>
        <el-form-item label="账户余额" prop="balance">
          <el-input-number v-model="merchantForm.balance" :precision="2" :min="0" style="width: 100%;" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="merchantForm.status">
            <el-radio label="正常">正常</el-radio>
            <el-radio label="禁用">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="地址" prop="address">
          <el-input v-model="merchantForm.address" placeholder="请输入地址" type="textarea" rows="3" />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="merchantDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitMerchantForm">确定</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 状态变更原因弹窗 -->
    <el-dialog v-model="statusDialogVisible" :title="statusChangeForm.newStatus === '正常' ? '商家启用' : '商家禁用'"
      width="500px">
      <el-form ref="statusFormRef" :model="statusChangeForm" :rules="statusRules" label-width="120px">
        <el-form-item label="商家编号">
          <span>{{ statusChangeForm.id }}</span>
        </el-form-item>
        <el-form-item label="商家名称">
          <span>{{ statusChangeForm.username }}</span>
        </el-form-item>
        <el-form-item label="当前状态">
          <el-tag :type="statusChangeForm.currentStatus === '正常' ? 'success' : 'danger'">
            {{ statusChangeForm.currentStatus }}
          </el-tag>
        </el-form-item>
        <el-form-item label="变更为">
          <el-tag :type="statusChangeForm.newStatus === '正常' ? 'success' : 'danger'">
            {{ statusChangeForm.newStatus }}
          </el-tag>
        </el-form-item>
        <el-form-item label="变更原因" prop="reason">
          <el-input v-model="statusChangeForm.reason" type="textarea" :rows="4" placeholder="请输入状态变更原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="statusDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitStatusChange">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, nextTick } from 'vue'
import { getCommonUser, updateCommonUser, uploadImage, deleteCommonUser } from '@/api'
import { ElMessage, ElMessageBox } from 'element-plus'

// 查询表单
const searchForm = reactive({
  keyword: '',
  status: ''
})

// 分页参数
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)
const loading = ref(false)
const merchantList = ref([])

// 商家表单对话框
const merchantDialogVisible = ref(false)
const merchantFormRef = ref(null)
const merchantForm = reactive({
  id: '',
  username: '',
  phone: '',
  email: '',
  membershipLevel: '',
  balance: 0,
  status: '正常',
  address: '',
  avatar: '',
  shopName: '',
  shopAvatar: '',
  productCount: 0
})

// 状态变更对话框
const statusDialogVisible = ref(false)
const statusFormRef = ref(null)
const statusChangeForm = reactive({
  id: '',
  username: '',
  currentStatus: '',
  newStatus: '',
  reason: ''
})

// 商家表单验证规则
const merchantRules = {
  shopName: [
    { required: true, message: '请输入店铺名称', trigger: 'blur' },
    { min: 2, max: 30, message: '长度在 2 到 30 个字符', trigger: 'blur' }
  ],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号码', trigger: 'blur' }
  ],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }
  ],
  membershipLevel: [
    { required: true, message: '请选择会员等级', trigger: 'change' }
  ]
}

// 状态变更表单验证规则
const statusRules = {
  reason: [
    { required: true, message: '请输入状态变更原因', trigger: 'blur' },
    { min: 5, message: '原因描述不能少于5个字符', trigger: 'blur' }
  ]
}

// 格式化金额
const formatCurrency = (value) => {
  if (!value) return '¥0.00'
  return '¥' + parseFloat(value).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

// 获取商家列表
const fetchMerchantList = async () => {
  loading.value = true
  try {
    const res = await getCommonUser({
      page: currentPage.value,
      pageSize: pageSize.value,
      // 后端绑定对象 AdminMerchantQueryDTO 的分页字段是 page/size（size 默认 20），
      // 没有 pageSize（AdminMerchantQueryDTO.java:62,67）→ 补发 size，否则每页条数被静默忽略
      size: pageSize.value,
      keyword: searchForm.keyword,
      status: searchForm.status
    })

    // 后端 GET /admin/merchant/list 返回 Result<PageResult<AdminMerchantDTO>>
    // （AdminMerchantController.java:44 → AdminMerchantServiceImpl.java:130），
    // PageResult 的字段是 items/total，没有 content/totalElements
    const pageData = res.data?.data || {}
    merchantList.value = pageData.items || pageData.records || pageData.list || pageData.content || []
    total.value = pageData.total || pageData.totalElements || 0
    // if (res.code === 200) {
    //   merchantList.value = res.data.list
    //   total.value = res.data.total
    // } else {
    //   ElMessage.error(res.message || '获取商家列表失败')
    // }
  } catch (error) {
    console.error('获取商家列表失败', error)
    ElMessage.error('获取商家列表失败')
  } finally {
    loading.value = false
  }
}

// 搜索
const handleSearch = () => {
  currentPage.value = 1
  fetchMerchantList()
}

// 重置搜索
const resetSearch = () => {
  searchForm.keyword = ''
  searchForm.status = ''
  currentPage.value = 1
  fetchMerchantList()
}

// 页码变化
const handleCurrentChange = (newPage) => {
  currentPage.value = newPage
  fetchMerchantList()
}

// 每页条数变化
const handleSizeChange = (newSize) => {
  pageSize.value = newSize
  currentPage.value = 1
  fetchMerchantList()
}

// 处理头像加载失败
const handleAvatarError = () => {
  // 静默失败，使用名称首字母作为备用显示
}

// 上传头像前的验证
const beforeAvatarUpload = (file) => {
  const isImage = file.type.startsWith('image/')
  const isLt2M = file.size / 1024 / 1024 < 2

  if (!isImage) {
    ElMessage.error('头像必须是图片格式!')
    return false
  }
  if (!isLt2M) {
    ElMessage.error('头像大小不能超过 2MB!')
    return false
  }
  return true
}

// 上传商家头像
const uploadMerchantAvatar = async (options) => {
  try {
    const formData = new FormData()
    formData.append('avatar', options.file)

    const res = await uploadImage(formData)
    merchantForm.avatar = res.data.avatar
    console.log('商家头像上传：', res.data.avatar)
    // if (res.code === 200) {
    //   merchantForm.avatar = res.data.url
    //   ElMessage.success('商家头像上传成功')
    // } else {
    //   ElMessage.error(res.message || '头像上传失败')
    // }
  } catch (error) {
    console.error('头像上传失败', error)
    ElMessage.error('头像上传失败')
  }
}

// 上传店铺头像
const uploadShopAvatar = async (options) => {
  try {
    const formData = new FormData()
    formData.append('file', options.file)

    const res = await uploadImage(formData)
    // 【响应层级修复】uploadImage → POST /api/users/updateAvatar（api/index.js:310 直接 return request(...)），
    // utils/request.js:91 返回完整 axios response，业务码在 res.data.code、返回体在 res.data.data。
    // 注：该 URL 在 _backend_routes.txt 中不存在（api/index.js:303-309 已记录），目前请求必然 404 走 catch，
    // 本次只修正响应层级；字段名（url / fileUrl）与端点替换需与 src/api 协同，未擅改。
    if (res.data && res.data.code === 200) {
      merchantForm.shopAvatar = res.data.data?.url
      ElMessage.success('店铺头像上传成功')
    } else {
      ElMessage.error(res.data?.message || '头像上传失败')
    }
  } catch (error) {
    console.error('头像上传失败', error)
    ElMessage.error('头像上传失败')
  }
}

// 编辑商家
const handleEdit = (row) => {
  // 设置表单数据
  Object.assign(merchantForm, {
    id: row.id,
    username: row.username,
    phone: row.phone || '',
    email: row.email || '',
    membershipLevel: row.membershipLevel || '',
    balance: row.balance || 0,
    status: row.status || '正常',
    address: row.address || '',
    avatar: row.avatar || '',
    shopName: row.shopName || '',
    shopAvatar: row.shopAvatar || '',
    productCount: row.productCount || 0
  })

  // 显示对话框
  merchantDialogVisible.value = true

  // 重置表单验证状态
  nextTick(() => {
    merchantFormRef.value?.clearValidate()
  })
}

// 删除商家
const handleDelete = (row) => {
  ElMessageBox.confirm(
    `确定要删除商家 ${row.username} 吗？`,
    '提示',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(() => {
    // 在实际应用中，这里应该调用API删除商家
    // 模拟删除操作
    const index = merchantList.value.findIndex(item => item.id === row.id)
    if (index !== -1) {
      merchantList.value.splice(index, 1)
      total.value--
      deleteCommonUser([row.id])
      ElMessage.success('删除成功')
    }
  }).catch(() => {
    // 用户取消删除操作
  })
}

// 状态变更
const handleStatusChange = (row) => {
  const newStatus = row.status === '正常' ? '禁用' : '正常'

  // 设置状态变更表单数据
  statusChangeForm.id = row.id
  statusChangeForm.username = row.username
  statusChangeForm.currentStatus = row.status
  statusChangeForm.newStatus = newStatus
  statusChangeForm.reason = ''

  // 显示原因输入对话框
  statusDialogVisible.value = true

  // 重置表单验证状态
  nextTick(() => {
    statusFormRef.value?.clearValidate()
  })
}

// 提交状态变更
const submitStatusChange = async () => {
  if (!statusFormRef.value) return

  await statusFormRef.value.validate(async (valid, fields) => {
    if (valid) {
      try {
        // 在实际应用中，这里应该调用API更新商家状态
        const res = await updateCommonUser({
          id: statusChangeForm.id,
          status: statusChangeForm.newStatus,
          statusReason: statusChangeForm.reason
        })

        // 【响应层级修复】updateCommonUser → PUT /api/commUser（api/index.js:966 直接 return request(...)），
        // utils/request.js:91 返回完整 axios response，业务码在 res.data.code（原先错读 res.code，恒 undefined）。
        // 注：/api/commUser 在 _backend_routes.txt 中不存在（api/index.js:956-964 已记录该端点缺失），
        // URL 层面属 src/api 职责，本次不碰，仅修正响应层级。
        if (res.data && res.data.code === 200) {
          // 更新本地列表数据
          const index = merchantList.value.findIndex(item => item.id === statusChangeForm.id)
          if (index !== -1) {
            merchantList.value[index].status = statusChangeForm.newStatus
          }

          const actionText = statusChangeForm.newStatus === '正常' ? '启用' : '禁用'
          ElMessage.success(`商家${actionText}成功`)
          statusDialogVisible.value = false
        } else {
          ElMessage.error(res.data?.message || '状态更新失败')
        }
      } catch (error) {
        console.error('商家状态变更失败', error)
        ElMessage.error('商家状态变更失败')
      }
    }
  })
}

// 提交商家表单
const submitMerchantForm = async () => {
  if (!merchantFormRef.value) return

  await merchantFormRef.value.validate(async (valid, fields) => {
    if (valid) {
      try {
        // 在实际应用中，这里应该调用API保存商家数据
        const res = await updateCommonUser({
          id: merchantForm.id,
          phone: merchantForm.phone,
          email: merchantForm.email,
          membershipLevel: merchantForm.membershipLevel,
          balance: merchantForm.balance,
          status: merchantForm.status,
          address: merchantForm.address,
          avatar: merchantForm.avatar,
          shopName: merchantForm.shopName,
          shopAvatar: merchantForm.shopAvatar,
          nickName: merchantForm.username,
          username: merchantForm.username
        })
        ElMessage.success('商家信息更新成功')
        merchantDialogVisible.value = false
        fetchMerchantList() // 刷新列表
        // if (res.code === 200) {
        //   ElMessage.success('商家信息更新成功')
        //   merchantDialogVisible.value = false
        //   fetchMerchantList() // 刷新列表
        // } else {
        //   ElMessage.error(res.message || '更新商家信息失败')
        // }
      } catch (error) {
        console.error('保存商家失败', error)
        ElMessage.error('保存商家失败')
      }
    }
  })
}

onMounted(() => {
  fetchMerchantList()
})
</script>

<style lang="scss" scoped>
.merchant-container {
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

  .avatar-uploader-container {
    display: flex;
    flex-direction: column;
    align-items: center;
    margin-bottom: 10px;

    .el-avatar {
      margin-bottom: 10px;
    }
  }
}
</style>