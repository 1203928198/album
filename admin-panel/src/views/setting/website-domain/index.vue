<template>
  <div class="domain-container">
    <el-card class="domain-card">
      <template #header>
        <div class="card-header">
          <span>官网域名配置</span>
          <el-button @click="refreshList" style="margin-left: 10px;">刷新</el-button>
          <el-button type="primary" size="small" @click="handleAddDomain">添加域名</el-button>
        </div>
      </template>

      <el-table :data="domainList" border style="width: 100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="domain" label="域名" min-width="180" />
        <el-table-column prop="type" label="类型" width="120">
          <template #default="scope">
            <el-tag :type="scope.row.type === 'primary' ? 'danger' : 'success'">
              {{ scope.row.type === 'primary' ? '主域名' : '辅助域名' }}
            </el-tag>
          </template>
        </el-table-column>
<!--        <el-table-column prop="ssl" label="SSL状态" width="120">
          <template #default="scope">
            <el-tag :type="scope.row.ssl ? 'success' : 'info'">
              {{ scope.row.ssl ? '已配置' : '未配置' }}
            </el-tag>
          </template>
        </el-table-column>-->
        <!-- 修改状态列的处理 -->
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <el-switch
                v-model="scope.row.status"
                :active-value="'1'"
                :inactive-value="'0'"
                @change="handleStatusChange(scope.row)"
            />
          </template>
        </el-table-column>
        <!-- 修改操作列的主域名判断 -->
        <el-table-column label="操作" width="250" fixed="right">
          <template #default="scope">
            <el-button
                v-if="scope.row.type !== 'primary'"
                type="primary"
                size="small"
                @click="handleSetPrimary(scope.row)"
            >
              设为主域名
            </el-button>
            <el-button
                type="danger"
                size="small"
                @click="handleDeleteDomain(scope.row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination
            background
            layout="total, sizes, prev, pager, next, jumper"
            :total="total"
            :page-size="pageSize"
            :current-page="currentPage"
            @size-change="debouncedFetchDomain"
            @current-change="debouncedFetchDomain"
        />
      </div>
    </el-card>

    <!-- 添加/编辑域名对话框 -->
    <el-dialog
        v-model="domainDialogVisible"
        :title="dialogType === 'add' ? '添加域名' : '编辑域名'"
        width="600px"
    >
      <el-form
          ref="domainFormRef"
          :model="domainForm"
          :rules="domainRules"
          label-width="120px"
      >
        <el-form-item label="域名" prop="domain">
          <el-input
              v-model="domainForm.domain"
              placeholder="请输入域名，例如：example.com"
          />
        </el-form-item>
        <el-form-item label="类型" prop="type">
          <el-radio-group v-model="domainForm.type">
            <el-radio label="primary">主域名</el-radio>
            <el-radio label="secondary">辅助域名</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="domainForm.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="domainForm.remark" type="textarea" rows="3" placeholder="请输入备注" />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="domainDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitDomainForm">确认</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- SSL配置对话框 -->
    <el-dialog
        v-model="sslDialogVisible"
        title="SSL证书配置"
        width="600px"
    >
      <el-form
          ref="sslFormRef"
          :model="sslForm"
          :rules="sslRulesComputed"
          label-width="120px"
      >
        <el-form-item label="域名">
          <span>{{ currentDomain }}</span>
        </el-form-item>
        <el-form-item label="证书类型" prop="type">
          <el-radio-group v-model="sslForm.type">
            <el-radio label="manual">手动上传</el-radio>
            <el-radio label="auto">自动申请</el-radio>
          </el-radio-group>
        </el-form-item>

        <template v-if="sslForm.type === 'manual'">
          <el-form-item label="SSL证书" prop="cert">
            <el-input
                v-model="sslForm.cert"
                type="textarea"
                rows="4"
                placeholder="请粘贴SSL证书内容"
            />
          </el-form-item>
          <el-form-item label="私钥" prop="key">
            <el-input
                v-model="sslForm.key"
                type="textarea"
                rows="4"
                placeholder="请粘贴私钥内容"
            />
          </el-form-item>
        </template>

        <template v-else>
          <el-alert
              title="系统将自动为该域名申请免费的Let's Encrypt SSL证书，请确保域名已正确解析到本服务器。"
              type="info"
              :closable="false"
              style="margin-bottom: 20px;"
          />
          <el-form-item label="邮箱地址" prop="email">
            <el-input
                v-model="sslForm.email"
                placeholder="请输入邮箱地址用于接收证书到期通知"
            />
          </el-form-item>
        </template>

        <el-form-item label="启用HTTPS" prop="enableHttps">
          <el-switch v-model="sslForm.enableHttps" />
        </el-form-item>
        <el-form-item label="HTTP重定向" prop="httpRedirect" v-if="sslForm.enableHttps">
          <el-switch v-model="sslForm.httpRedirect" />
          <span class="description" v-if="sslForm.httpRedirect">
            将HTTP请求自动重定向至HTTPS
          </span>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="sslDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitSSLForm">确认</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import {ref, reactive, onMounted, computed} from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAdminDomainList,
  addAdminDomain,
  updateAdminDomain,
  deleteAdminDomain,
  getSSLConfig
} from '@/api'

// 域名列表数据
const domainList = ref([])

// 分页相关
const total = ref(0)
const pageSize = ref(10)
const currentPage = ref(1)

// 域名表单对话框
const domainDialogVisible = ref(false)
const dialogType = ref('add') // 'add' 或 'edit'
const domainFormRef = ref(null)
const domainForm = reactive({
  domain: '',
  type: 'secondary',
  status: 1,
  remark: ''
})

// 域名表单验证规则
const domainRules = {
  domain: [
    { required: true, message: '请输入域名', trigger: 'blur' },
    { pattern: /^([a-zA-Z0-9]([a-zA-Z0-9\-]{0,61}[a-zA-Z0-9])?\.)+[a-zA-Z]{2,}$/, message: '请输入有效的域名格式', trigger: 'blur' }
  ],
  type: [
    { required: true, message: '请选择域名类型', trigger: 'change' }
  ],
  status: [
    { required: true, message: '请选择状态', trigger: 'change' }
  ]
}

// SSL对话框
const sslDialogVisible = ref(false)
const sslFormRef = ref(null)
const currentDomain = ref('')
const sslForm = reactive({
  type: 'auto',
  cert: '',
  key: '',
  email: '',
  enableHttps: true,
  httpRedirect: true
})

// SSL表单验证规则
const sslRules = {
  type: [
    { required: true, message: '请选择证书类型', trigger: 'change' }
  ],
  cert: [
    { required: true, message: '请输入SSL证书内容', trigger: 'blur' }
  ],
  key: [
    { required: true, message: '请输入私钥内容', trigger: 'blur' }
  ],
  email: [
    { required: true, message: '请输入邮箱地址', trigger: 'blur' },
    { type: 'email', message: '请输入有效的邮箱地址', trigger: 'blur' }
  ]
}

// 计算属性：根据证书类型动态调整验证规则
const sslRulesComputed = computed(() => {
  const rules = { ...sslRules }
  if (sslForm.type === 'manual') {
    rules.cert[0].required = true
    rules.key[0].required = true
    rules.email[0].required = false
  } else {
    rules.cert[0].required = false
    rules.key[0].required = false
    rules.email[0].required = true
  }
  return rules
})

// 获取域名配置
const fetchDomain = () => {
  getAdminDomainList({
    page: currentPage.value,
    limit: pageSize.value
  }).then(res => {
    console.log('API Response:', res);
    if(res.data && res.data.code === 200){
      // 确保用户列表数据格式正确
      domainList.value = Array.isArray(res.data.data.items) ? res.data.data.items : [];
      // 确保总数是有效的数字
      const totalCount = parseInt(res.data.data.total);
      total.value = isNaN(totalCount) ? 0 : totalCount;
    }
  }).catch(error => {
    ElMessage.error('获取域名配置失败: ' + error.message)
  })
}

// 防抖函数
const debounce = (func, delay) => {
  let timer
  return (...args) => {
    clearTimeout(timer)
    timer = setTimeout(() => func.apply(this, args), delay)
  }
}

const debouncedFetchDomain = debounce(() => {
  fetchDomain()
}, 300)

// 页面初始化时加载数据
onMounted(() => {
  fetchDomain()
})

// 添加域名
const handleAddDomain = () => {
  dialogType.value = 'add'
  resetDomainForm()
  domainDialogVisible.value = true
  setTimeout(() => {
    domainFormRef.value?.resetFields()
  }, 0)
}

// 重置域名表单
const resetDomainForm = () => {
  domainForm.domain = ''
  domainForm.type = 'secondary'
  domainForm.status = 1
  domainForm.remark = ''
}

// 删除域名
const handleDeleteDomain = (row) => {
  if (row.type === 'primary') {
    ElMessage.warning('主域名不能删除')
    return
  }
  ElMessageBox.confirm(
      `确定要删除域名 ${row.domain} 吗？`,
      '警告',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }
  ).then(() => {
    deleteAdminDomain(row.id).then((res) => {
      if(res.data && res.data.code === 200){
        ElMessage.success('域名删除成功')
        fetchDomain()
      }else{
        ElMessage.error(res.data.message || '域名删除失败')
      }
    }).catch(error => {
      ElMessage.error('域名删除失败: ' + error.message)
    })
  }).catch(() => {})
}

// 设置主域名
const handleSetPrimary = (row) => {
  ElMessageBox.confirm(
      `确定要将 ${row.domain} 设置为主域名吗？`,
      '提示',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }
  ).then(() => {
    row.type = 'primary'
    updateAdminDomain(row).then((res) => {
      if(res.data && res.data.code === 200){
        ElMessage.success('已成功设置主域名')
        fetchDomain()
      }else{
        ElMessage.error(res.data.message || '设置主域名失败')
      }
    }).catch(error => {
      ElMessage.error('设置主域名失败: ' + error.message)
    })
  }).catch(() => {})
}

// 配置SSL
const handleConfigSSL = (row) => {
  currentDomain.value = row.domain
  getSSLConfig(row.id).then((res) => {
    if(res.data && res.data.code === 200){
      const config = res.data.data
      sslForm.type = config.type || 'auto'
      sslForm.cert = config.cert || ''
      sslForm.key = config.key || ''
      sslForm.email = config.email || ''
      sslForm.enableHttps = config.enableHttps || true
      sslForm.httpRedirect = config.httpRedirect || true
    }else{
      resetSSLForm()
    }
  }).catch(() => {
    resetSSLForm()
  }).finally(() => {
    sslDialogVisible.value = true
    setTimeout(() => {
      sslFormRef.value?.resetFields()
    }, 0)
  })
}

// 重置SSL表单
const resetSSLForm = () => {
  sslForm.type = 'auto'
  sslForm.cert = ''
  sslForm.key = ''
  sslForm.email = ''
  sslForm.enableHttps = true
  sslForm.httpRedirect = true
}

// 提交域名表单
const submitDomainForm = () => {
  domainFormRef.value.validate((valid) => {
    if (valid) {
      const apiCall = dialogType.value === 'add' ? addAdminDomain : updateAdminDomain
      const successMessage = dialogType.value === 'add' ? '添加成功' : '更新成功'
      apiCall(domainForm).then((res) => {
        if(res.data && res.data.code === 200) {
          ElMessage.success(successMessage)
          domainDialogVisible.value = false
          fetchDomain()
        }else {
          ElMessage.error(res.data.message || (dialogType.value === 'add' ? '添加域名失败' : '更新域名失败'))
        }
      }).catch(error => {
        ElMessage.error((dialogType.value === 'add' ? '域名添加失败' : '域名更新失败') + ': ' + error.message)
      })
    }
  })
}

// 刷新方法
const refreshList = () => {
  fetchDomain()
}

// 提交SSL表单
const submitSSLForm = async () => {
  if (!sslFormRef.value) return

  await sslFormRef.value.validate((valid) => {
    if (valid) {
      // 在实际应用中，这里应该调用API配置SSL
      ElMessage.success('SSL证书配置成功')
      sslDialogVisible.value = false
    }
  })
}

// 状态变更
const handleStatusChange = (row) => {
  if (row.status === 0) {
    row.status = 1
  } else if (row.status === 1){
    row.status = 0
  }
  // 在实际应用中，这里应该调用API修改状态
  updateAdminDomain(row).then(res => {
    if(res.data && res.data.code === 200){
      ElMessage.success(`域名 ${row.domain} 已${row.status === '1' ? '启用' : '禁用'}`)
    }else{
      ElMessage.error(res.data.message || `域名 ${row.domain} 状态变更失败`)
    }
    fetchDomain()
  })
}

// 分页相关
const handleSizeChange = (size) => {
  pageSize.value = size
  debouncedFetchDomain()
}

const handleCurrentChange = (page) => {
  currentPage.value = page
  debouncedFetchDomain()
}
</script>

<style lang="scss" scoped>
.domain-container {
  padding: 20px;

  .domain-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
  }

  .pagination-container {
    margin-top: 20px;
    display: flex;
    justify-content: center;
  }

  .description {
    margin-left: 10px;
    color: #909399;
    font-size: 14px;
  }
}
</style>