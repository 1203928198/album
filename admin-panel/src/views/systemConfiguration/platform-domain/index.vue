<template>
  <div class="platform-domain-container">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>平台域名库</span>
          <el-button type="primary" @click="handleAdd">新增域名</el-button>
        </div>
      </template>

      <!-- 查询区 -->
      <el-form :inline="true" class="search-form" @submit.prevent>
        <el-form-item label="域名">
          <el-input
            v-model="query.domain"
            placeholder="域名关键字"
            clearable
            style="width: 220px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="query.type" placeholder="全部" clearable style="width: 150px" @change="handleSearch">
            <el-option v-for="opt in typeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 130px" @change="handleSearch">
            <el-option v-for="opt in statusOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="domainList" border stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="domain" label="域名" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <el-link v-if="row.domain" type="primary" :underline="false" @click="openDomain(row)">{{ row.domain }}</el-link>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="140">
          <template #default="{ row }">
            <el-tag :type="typeTagType(row.type)">{{ typeText(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="sslStatus" label="SSL状态" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.sslStatus">{{ row.sslStatus }}</span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="修改时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.modifyTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          background
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          @size-change="fetchList"
          @current-change="fetchList"
        />
      </div>
    </el-card>

    <!-- 新增/编辑域名对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑域名' : '新增域名'"
      width="540px"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="域名" prop="domain">
          <el-input v-model="form.domain" placeholder="如：example.com" clearable @blur="trimDomain" />
        </el-form-item>
        <el-form-item label="类型" prop="type">
          <el-select
            v-model="form.type"
            filterable
            allow-create
            default-first-option
            clearable
            placeholder="请选择或输入类型"
            style="width: 100%"
          >
            <el-option v-for="opt in typeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <div class="form-tip">平台内置类型：primary（主域名）/ secondary（辅助域名），也可直接输入其它类型</div>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio label="1">启用</el-radio>
            <el-radio label="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="SSL状态" prop="sslStatus">
          <el-select
            v-model="form.sslStatus"
            filterable
            allow-create
            default-first-option
            clearable
            placeholder="请选择或输入 SSL 状态"
            style="width: 100%"
          >
            <el-option v-for="opt in sslOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  addAdminDomain,
  deleteAdminDomain,
  getAdminDomainList,
  updateAdminDomain
} from '@/api'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref(null)

const domainList = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)

const query = reactive({
  domain: '',
  type: '',
  status: ''
})

const typeOptions = [
  { value: 'primary', label: '主域名（primary）' },
  { value: 'secondary', label: '辅助域名（secondary）' }
]

const statusOptions = [
  { value: '1', label: '启用' },
  { value: '0', label: '停用' }
]

// 从已有数据里提取类型/SSL状态，方便录入时选择
const sslOptions = computed(() => {
  const values = new Map()
  domainList.value.forEach((row) => {
    if (row.sslStatus) values.set(row.sslStatus, row.sslStatus)
  })
  return Array.from(values.values()).map((value) => ({ value, label: value }))
})

const defaultForm = {
  id: null,
  domain: '',
  type: '',
  status: '1',
  sslStatus: ''
}

const form = reactive({ ...defaultForm })

const rules = {
  domain: [
    { required: true, message: '请输入域名', trigger: 'blur' },
    { validator: validateDomain, trigger: 'blur' },
    { validator: validateDomainUnique, trigger: 'blur' }
  ],
  type: [{ required: true, message: '请选择或输入域名类型', trigger: 'change' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }]
}

function validateDomain(rule, value, callback) {
  if (!value || !String(value).trim()) {
    callback(new Error('请输入域名'))
    return
  }
  const domain = String(value).trim()
  // 允许最前面带 *.（泛解析）或标准域名；不允许协议/路径
  if (/^https?:\/\//i.test(domain)) {
    callback(new Error('域名不需要 http(s):// 前缀'))
    return
  }
  const pattern = /^(\*\.)?([a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\.)+[a-zA-Z]{2,}$/
  callback(pattern.test(domain) ? undefined : new Error('请输入有效的域名格式，如 example.com'))
}

function validateDomainUnique(rule, value, callback) {
  if (!value || !String(value).trim()) {
    callback()
    return
  }
  const domain = String(value).trim().toLowerCase()
  const duplicated = domainList.value.some(
    (row) => row.domain && row.domain.trim().toLowerCase() === domain && row.id !== form.id
  )
  callback(duplicated ? new Error('该域名已存在，请勿重复添加') : undefined)
}

function trimDomain() {
  form.domain = form.domain ? form.domain.trim() : ''
}

// ======================== 列表 ========================

async function fetchList() {
  loading.value = true
  try {
    const params = {
      page: page.value,
      pageSize: pageSize.value
    }
    if (query.domain) params.domain = query.domain.trim()
    if (query.type) params.type = query.type
    if (query.status) params.status = query.status

    const res = await getAdminDomainList(params)
    const payload = res && res.data && res.data.data
    if (payload && Array.isArray(payload.items)) {
      domainList.value = payload.items
      const count = payload.total != null ? Number(payload.total) : Number(payload.nextCursor)
      total.value = Number.isFinite(count) && count > 0 ? count : payload.items.length
    } else {
      domainList.value = []
      total.value = 0
    }
  } catch (error) {
    ElMessage.error(error.message || '获取域名列表失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  fetchList()
}

function handleReset() {
  query.domain = ''
  query.type = ''
  query.status = ''
  page.value = 1
  fetchList()
}

// ======================== 新增/编辑 ========================

function resetForm(row) {
  Object.assign(form, defaultForm, row ? { ...row, sslStatus: row.sslStatus || '' } : {})
}

function handleAdd() {
  isEdit.value = false
  resetForm()
  dialogVisible.value = true
}

function handleEdit(row) {
  isEdit.value = true
  resetForm(row)
  dialogVisible.value = true
}

async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (error) {
    return
  }

  saving.value = true
  try {
    const payload = {
      domain: form.domain.trim(),
      type: form.type || null,
      status: form.status,
      sslStatus: form.sslStatus ? form.sslStatus.trim() : null
    }
    if (isEdit.value) {
      payload.id = form.id
      await updateAdminDomain(payload)
      ElMessage.success('更新成功')
    } else {
      await addAdminDomain(payload)
      ElMessage.success('添加成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

// ======================== 删除 ========================

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `确定要删除域名「${row.domain}」吗？删除后不可恢复。`,
      '删除域名',
      { confirmButtonText: '确定删除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch (error) {
    return
  }
  try {
    await deleteAdminDomain(row.id)
    ElMessage.success('删除成功')
    // 删除当前页最后一条时回退一页
    if (domainList.value.length === 1 && page.value > 1) {
      page.value -= 1
    }
    fetchList()
  } catch (error) {
    ElMessage.error(error.message || '删除失败')
  }
}

// ======================== 展示辅助 ========================

function openDomain(row) {
  if (!row.domain) return
  window.open(`https://${row.domain}`, '_blank', 'noopener')
}

function typeText(type) {
  return { primary: '主域名', secondary: '辅助域名' }[type] || type || '-'
}

function typeTagType(type) {
  return { primary: 'danger', secondary: 'success' }[type] || 'info'
}

function statusText(status) {
  const value = String(status)
  return { '1': '启用', '0': '停用' }[value] || status || '-'
}

function statusTagType(status) {
  const value = String(status)
  return { '1': 'success', '0': 'info' }[value] || 'info'
}

function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ')
}

onMounted(() => {
  fetchList()
})
</script>

<style lang="scss" scoped>
.platform-domain-container {
  padding: 20px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.search-form {
  margin-bottom: 4px;

  .el-form-item {
    margin-bottom: 12px;
  }
}

.form-tip {
  width: 100%;
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
}

.pagination-container {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
