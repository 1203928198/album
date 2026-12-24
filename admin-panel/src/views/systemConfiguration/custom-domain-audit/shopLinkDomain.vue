<template>
  <!--
    甲方第3条（合并域名界面）：
    原「相册网址域名」页（systemConfiguration/shop-link-domain/index.vue）的
    「相册网址主域名」表格 + 新增/编辑对话框整体搬到这里，作为「自定义域名」页内的一个 Tab。
    字段、校验规则、接口调用与原页面完全一致（getShopLinkDomainList / createShopLinkDomain /
    updateShopLinkDomain / deleteShopLinkDomain），没有任何业务逻辑改动。
    原页面第二块「用户自有域名申请」与「域名审核」Tab 是同一份数据（同接口
    GET /admin/shop-link-domains/submissions，字段为其子集），故未在页内重复摆放。
  -->
  <div class="shop-link-domain-panel">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>相册网址主域名</span>
          <el-button type="primary" @click="handleAdd">新增域名</el-button>
        </div>
      </template>

      <el-table v-loading="loading" :data="domainList" border>
        <el-table-column prop="domainName" label="名称" min-width="150" />
        <el-table-column prop="baseUrl" label="主域名" min-width="240" show-overflow-tooltip />
        <el-table-column prop="dnsRecord" label="解析 IP" min-width="150" show-overflow-tooltip />
        <el-table-column label="审核模式" width="110">
          <template #default="{ row }">
            <el-tag :type="row.auditMode === 'AUTO' ? 'success' : 'info'">
              {{ row.auditMode === 'AUTO' ? '自动审核' : '手动审核' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="sortOrder" label="排序" width="90" />
        <el-table-column label="启用" width="90">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'info'">
              {{ row.enabled ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="小程序显示" width="120">
          <template #default="{ row }">
            <el-tag v-if="row.isDefault" type="warning">默认显示</el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column prop="updateTime" label="更新时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑相册网址域名' : '新增相册网址域名'"
      width="560px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item label="名称" prop="domainName">
          <el-input v-model="form.domainName" placeholder="如：正式相册网址域名" />
        </el-form-item>
        <el-form-item label="主域名" prop="baseUrl">
          <el-input v-model="form.baseUrl" placeholder="如：https://3.wwyxc.xyz" />
        </el-form-item>
        <el-form-item label="解析 IP" prop="dnsRecord">
          <el-input v-model="form.dnsRecord" placeholder="多个 IP 使用逗号分隔" />
        </el-form-item>
        <el-form-item label="审核模式">
          <el-radio-group v-model="form.auditMode">
            <el-radio label="AUTO">自动审核</el-radio>
            <el-radio label="MANUAL">手动审核</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="验证路径">
          <el-input v-model="form.verificationPath" placeholder="如：/health" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :max="9999" />
        </el-form-item>
        <el-form-item label="启用状态">
          <el-switch v-model="form.enabled" active-text="启用" inactive-text="禁用" />
        </el-form-item>
        <el-form-item label="默认显示">
          <el-switch v-model="form.isDefault" active-text="是" inactive-text="否" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="请输入备注" />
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createShopLinkDomain,
  deleteShopLinkDomain,
  getShopLinkDomainList,
  updateShopLinkDomain
} from '@/api'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref(null)
const domainList = ref([])

const defaultForm = {
  id: null,
  domainName: '',
  baseUrl: '',
  dnsRecord: '',
  auditMode: 'MANUAL',
  verificationPath: '/',
  enabled: true,
  isDefault: false,
  sortOrder: 0,
  remark: ''
}

const form = reactive({ ...defaultForm })

const rules = {
  domainName: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  baseUrl: [{ required: true, message: '请输入主域名', trigger: 'blur' }]
}

function normalizeRow(row = {}) {
  return {
    ...row,
    enabled: row.enabled === true || row.enabled === 1,
    isDefault: row.isDefault === true || row.isDefault === 1,
    auditMode: row.auditMode || 'MANUAL',
    verificationPath: row.verificationPath || '/'
  }
}

function resetForm(row) {
  Object.assign(form, defaultForm, row ? normalizeRow(row) : {})
}

async function loadList() {
  loading.value = true
  try {
    const res = await getShopLinkDomainList()
    const data = res && res.data && res.data.data
    domainList.value = Array.isArray(data) ? data.map(normalizeRow) : []
  } catch (error) {
    ElMessage.error(error.message || '获取相册网址域名失败')
  } finally {
    loading.value = false
  }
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
  await formRef.value.validate()

  saving.value = true
  try {
    const payload = { ...form }
    if (isEdit.value) {
      await updateShopLinkDomain(form.id, payload)
    } else {
      delete payload.id
      await createShopLinkDomain(payload)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadList()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定要删除 ${row.domainName} 吗？`, '提示', {
    type: 'warning'
  })

  try {
    await deleteShopLinkDomain(row.id)
    ElMessage.success('删除成功')
    loadList()
  } catch (error) {
    ElMessage.error(error.message || '删除失败')
  }
}

function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ')
}

onMounted(() => {
  loadList()
})
</script>

<style scoped lang="scss">
/* 作为 Tab 内容，不再自带 20px 页面内边距（外层 el-card 已提供留白） */
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
</style>
