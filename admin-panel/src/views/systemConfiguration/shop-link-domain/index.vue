<template>
  <!--
    甲方第3条（合并域名界面，2026-09-22）：
    本页功能已并入「三方配置 → 自定义域名」页（systemConfiguration/custom-domain-audit）：
      · 相册网址主域名表格/对话框 → 该页 Tab「相册网址域名」（custom-domain-audit/shopLinkDomain.vue）
      · 用户自有域名申请（审核）→ 该页 Tab「域名审核」（同接口、字段为其超集，故未重复摆放）
    路由 /systemConfiguration/shop-link-domain 已改为重定向到合并页（带 ?tab=shop-link），
    侧边栏不再出现本页入口；本文件保留仅作兜底（如需回退合并，把路由改回 component 即可），
    按钮禁用规则与合并页保持一致，避免两处逻辑漂移。
  -->
  <div class="shop-link-domain-container">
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

    <el-card class="submission-card">
      <template #header>
        <div class="card-header">
          <span>用户自有域名申请</span>
          <el-button :loading="submissionLoading" @click="loadSubmissions">刷新</el-button>
        </div>
      </template>

      <el-table v-loading="submissionLoading" :data="submissionList" border>
        <el-table-column prop="userId" label="用户 ID" width="100" />
        <el-table-column prop="shopName" label="店铺" min-width="150" show-overflow-tooltip />
        <el-table-column label="提交域名" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            {{ formatSubmittedDomain(row) }}
          </template>
        </el-table-column>
        <el-table-column label="审核状态" width="110">
          <template #default="{ row }">
            <el-tag :type="auditTagType(row.customDomainAuditStatus)">
              {{ auditStatusText(row.customDomainAuditStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="customDomainAuditReason" label="审核说明" min-width="260" show-overflow-tooltip />
        <el-table-column label="部署状态" width="120">
          <template #default="{ row }">
            <el-tag :type="deployTagType(row.customDomainDeployStatus)">
              {{ deployStatusText(row.customDomainDeployStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="customDomainDeployReason" label="部署说明" min-width="240" show-overflow-tooltip />
        <el-table-column label="审核时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.customDomainAuditTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="330" fixed="right">
          <template #default="{ row }">
            <el-button size="small" :loading="auditingShopId === row.id" @click="handleAutoAudit(row)">自动检测</el-button>
            <!-- 甲方第4条：审核已通过后「通过」置灰（外层 span 为禁用态按钮承载 tooltip） -->
            <el-tooltip
              :content="approveBlockedTip(row)"
              placement="top"
              :disabled="!isApproveBlocked(row)"
            >
              <span class="btn-tooltip-wrap">
                <el-button size="small" type="success" :disabled="isApproveBlocked(row)"
                  @click="handleReview(row, true)">通过</el-button>
              </span>
            </el-tooltip>
            <el-button size="small" type="danger" @click="handleReview(row, false)">驳回</el-button>
            <!-- 甲方第4条：部署任务已创建 / 已生效后「重新部署」置灰 -->
            <el-tooltip
              :content="deployBlockedTip(row)"
              placement="top"
              :disabled="!isDeployBlocked(row)"
            >
              <span class="btn-tooltip-wrap">
                <el-button size="small" type="primary"
                  :disabled="row.customDomainAuditStatus !== 'APPROVED' || isDeployBlocked(row)"
                  @click="handleDeploy(row)">重新部署</el-button>
              </span>
            </el-tooltip>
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
  deployCustomDomain,
  autoAuditCustomDomain,
  getCustomDomainSubmissions,
  getShopLinkDomainList,
  reviewCustomDomain,
  updateShopLinkDomain
} from '@/api'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const isEdit = ref(false)
const formRef = ref(null)
const domainList = ref([])
const submissionList = ref([])
const submissionLoading = ref(false)
const auditingShopId = ref(null)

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

async function loadSubmissions() {
  submissionLoading.value = true
  try {
    const res = await getCustomDomainSubmissions()
    const data = res && res.data && res.data.data
    submissionList.value = Array.isArray(data) ? data : []
  } catch (error) {
    ElMessage.error(error.message || '获取自有域名申请失败')
  } finally {
    submissionLoading.value = false
  }
}

// 严格按接口真实结果解析"自动检测"结论：
// 只有 HTTP 200 + success=true + code=200 + 返回了店铺行 才算接口成功；
// APPROVED=通过，REJECTED=明确失败，其余状态归为"未知"并按失败处理。
// 修复前这里无条件弹"自动检测完成"，后端判定未通过时前端仍显示绿色。
function resolveAuditOutcome(res) {
  const body = res && res.data
  const row = body && body.data
  if (!body || body.success !== true || Number(body.code) !== 200 || !row) {
    return { ok: false, known: false, reason: (body && body.message) || '接口未返回有效的检测结果' }
  }
  if (row.customDomainAuditStatus === 'APPROVED') {
    return { ok: true, known: true, reason: row.customDomainAuditReason || '' }
  }
  if (row.customDomainAuditStatus === 'REJECTED') {
    return {
      ok: false,
      known: true,
      reason: row.customDomainAuditReason || '后端未返回具体原因，请查看审核说明'
    }
  }
  return {
    ok: false,
    known: false,
    reason: `检测状态未知（${row.customDomainAuditStatus || '空值'}）：${row.customDomainAuditReason || '请刷新列表确认最新状态'}`
  }
}

async function handleAutoAudit(row) {
  auditingShopId.value = row.id
  try {
    const res = await autoAuditCustomDomain(row.id)
    const outcome = resolveAuditOutcome(res)
    if (outcome.ok) {
      ElMessage.success(`检测通过${outcome.reason ? '：' + outcome.reason : ''}`)
    } else {
      ElMessage({
        type: outcome.known ? 'error' : 'warning',
        message: `检测未通过：${outcome.reason}`,
        duration: 8000,
        showClose: true
      })
    }
    loadSubmissions()
  } catch (error) {
    ElMessage({
      type: 'error',
      message: `自动检测失败：${error.message || '请求异常'}`,
      duration: 8000,
      showClose: true
    })
  } finally {
    auditingShopId.value = null
  }
}

async function handleReview(row, approved) {
  try {
    let reason = approved ? '管理员审核通过' : ''
    if (!approved) {
      const result = await ElMessageBox.prompt('请输入驳回原因', '驳回自有域名', {
        inputValidator: value => Boolean(value && value.trim()),
        inputErrorMessage: '请输入驳回原因'
      })
      reason = result.value.trim()
    }
    await reviewCustomDomain(row.id, { approved, reason })
    ElMessage.success(approved ? '已通过' : '已驳回')
    loadSubmissions()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '审核操作失败')
    }
  }
}

async function handleDeploy(row) {
  try {
    await deployCustomDomain(row.id)
    ElMessage.success('已创建部署任务')
    loadSubmissions()
  } catch (error) {
    ElMessage.error(error.message || '创建部署任务失败')
  }
}

function auditStatusText(status) {
  return { PENDING: '待审核', APPROVED: '已通过', REJECTED: '未通过' }[status] || '待审核'
}

// ======================== 按钮禁用（甲方第4条，与合并页同规则） ========================
// 审核已通过 → 「通过」置灰；部署任务已建（PENDING_DEPLOY）或已生效（ACTIVE）→ 「重新部署」置灰。
// 失败态（DEPLOY_FAILED / REJECTED）保留重试能力；只改禁用与提示，不动业务逻辑。
function isApproveBlocked(row) {
  return Boolean(row) && row.customDomainAuditStatus === 'APPROVED'
}

function isDeployBlocked(row) {
  const status = String((row && row.customDomainDeployStatus) || '')
  return status === 'PENDING_DEPLOY' || status === 'ACTIVE'
}

function approveBlockedTip(row) {
  if (!isApproveBlocked(row)) return ''
  const time = row && row.customDomainAuditTime ? `（${formatTime(row.customDomainAuditTime)} 已通过）` : ''
  return `该域名已审核通过${time}，无需重复通过`
}

function deployBlockedTip(row) {
  const status = String((row && row.customDomainDeployStatus) || '')
  if (status === 'ACTIVE') return '部署已完成（已生效），无需重复部署'
  if (status === 'PENDING_DEPLOY') return '已创建部署任务（等待部署），无需重复部署'
  return ''
}

function auditTagType(status) {
  return { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' }[status] || 'warning'
}

function deployStatusText(status) {
  return {
    PENDING_DEPLOY: '等待部署',
    ACTIVE: '已生效',
    DEPLOY_FAILED: '部署失败'
  }[status] || '未部署'
}

function deployTagType(status) {
  return {
    PENDING_DEPLOY: 'warning',
    ACTIVE: 'success',
    DEPLOY_FAILED: 'danger'
  }[status] || 'info'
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

function formatSubmittedDomain(row) {
  const raw = String(row && row.customDomain ? row.customDomain : '').trim()
  if (!raw) return '-'
  if (/^https?:\/\//i.test(raw)) return raw
  const protocol = String(row && row.customDomainProtocol ? row.customDomainProtocol : 'https').toLowerCase() === 'http' ? 'http' : 'https'
  return `${protocol}://${raw}`
}

onMounted(() => {
  loadList()
  loadSubmissions()
})
</script>

<style scoped lang="scss">
.shop-link-domain-container {
  padding: 20px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.submission-card {
  margin-top: 20px;
}

/* 禁用态按钮的 tooltip 承载层（保持按钮原有 12px 间距） */
.btn-tooltip-wrap {
  display: inline-block;
  margin-left: 12px;
  vertical-align: middle;
}

.btn-tooltip-wrap + .el-button {
  margin-left: 12px;
}
</style>
