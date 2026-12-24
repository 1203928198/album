<template>
  <div class="custom-domain-audit-container">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>自定义域名管理</span>
        </div>
      </template>

      <el-tabs v-model="activeTab">
        <el-tab-pane label="域名审核" name="audit">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="用户提交自有域名后在此审核。「检测」只做校验并把结论写进「审核说明」：审核模式为 AUTO 时检测通过即自动审核通过并创建部署任务；为 MANUAL（人工审核）时检测不会代替管理员拍板，需管理员确认后点「通过」才进入部署流程。"
        style="margin-bottom: 16px"
      />

      <el-table v-loading="loading" :data="submissionList" border stripe>
        <el-table-column prop="id" label="店铺ID" width="90" />
        <el-table-column prop="shopName" label="店铺" min-width="150" show-overflow-tooltip />
        <el-table-column prop="userId" label="用户ID" width="100" />
        <!-- 甲方第10条「域名绑定列表显示用户头像」：仅新增列，不改布局/文案。
             字段来自 GET /admin/shop-link-domains/submissions 的 userAvatar / userNickname
             （ShopInfo 上的非库字段，写法与「操作历史」页的用户列一致）。 -->
        <el-table-column label="用户" width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="user-cell">
              <el-avatar :size="28" :src="resolveAvatarSrc(row)">{{ avatarInitial(row) }}</el-avatar>
              <span class="user-name">{{ row.userNickname || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="相册网址链接" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.shopLink">{{ row.shopLink }}</span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="自定义域名" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <el-link
              v-if="formatDomain(row)"
              type="primary"
              :underline="false"
              @click="openDomain(row)"
            >{{ formatDomain(row) }}</el-link>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="协议" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="protocolTagType(row.customDomainProtocol)">
              {{ protocolText(row.customDomainProtocol) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="审核状态" width="100" fixed="left">
          <template #default="{ row }">
            <el-tag :type="auditTagType(row.customDomainAuditStatus)">
              {{ auditStatusText(row.customDomainAuditStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="customDomainAuditReason" label="审核说明" min-width="220" show-overflow-tooltip />
        <el-table-column label="审核时间" min-width="165">
          <template #default="{ row }">{{ formatTime(row.customDomainAuditTime) }}</template>
        </el-table-column>

        <el-table-column label="部署状态" width="110">
          <template #default="{ row }">
            <el-tag :type="deployTagType(row.customDomainDeployStatus)">
              {{ deployStatusText(row.customDomainDeployStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="customDomainDeployReason" label="部署说明" min-width="220" show-overflow-tooltip />
        <el-table-column label="部署时间" min-width="165">
          <template #default="{ row }">{{ formatTime(row.customDomainDeployTime) }}</template>
        </el-table-column>
        <el-table-column label="更新时间" min-width="165">
          <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
        </el-table-column>

        <el-table-column label="操作" width="330" fixed="right">
          <template #default="{ row }">
            <el-button
              size="small"
              type="warning"
              :loading="isBusy(row.id, 'audit')"
              :disabled="isBusy(row.id)"
              @click="handleAutoAudit(row)"
            >检测</el-button>
            <!-- 甲方第4条：审核已通过后「通过」不可再点（自动/人工模式同一条规则），
                 外层 span 是禁用态按钮承载 tooltip 所必需的（disabled 元素不派发鼠标事件）。 -->
            <el-tooltip
              :content="approveBlockedTip(row)"
              placement="top"
              :disabled="!isApproveBlocked(row)"
            >
              <span class="btn-tooltip-wrap">
                <el-button
                  size="small"
                  type="success"
                  :loading="isBusy(row.id, 'approve')"
                  :disabled="isBusy(row.id) || isApproveBlocked(row)"
                  @click="handleApprove(row)"
                >通过</el-button>
              </span>
            </el-tooltip>
            <el-button
              size="small"
              type="danger"
              :loading="isBusy(row.id, 'reject')"
              :disabled="isBusy(row.id)"
              @click="openRejectDialog(row)"
            >驳回</el-button>
            <!-- 甲方第4条：部署任务已创建 / 已生效后「部署」不可再点（避免重复部署）。 -->
            <el-tooltip
              :content="deployBlockedTip(row)"
              placement="top"
              :disabled="!isDeployBlocked(row)"
            >
              <span class="btn-tooltip-wrap">
                <el-button
                  size="small"
                  type="primary"
                  :loading="isBusy(row.id, 'deploy')"
                  :disabled="isBusy(row.id) || row.customDomainAuditStatus !== 'APPROVED' || !row.customDomain || isDeployBlocked(row)"
                  @click="handleDeploy(row)"
                >部署</el-button>
              </span>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>
        </el-tab-pane>
        <!-- 甲方第3条：原「相册网址域名」页（systemConfiguration/shop-link-domain）并入本页 -->
        <el-tab-pane label="相册网址域名" name="shop-link">
          <ShopLinkDomain />
        </el-tab-pane>
        <el-tab-pane label="操作历史（绑定/解绑/更换）" name="log">
          <OperationLog />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 驳回原因对话框 -->
    <el-dialog v-model="rejectDialogVisible" title="驳回自有域名" width="480px" :close-on-click-modal="false">
      <el-form ref="rejectFormRef" :model="rejectForm" :rules="rejectRules" label-width="100px">
        <el-alert
          v-if="rejectRow && formatDomain(rejectRow)"
          :title="`店铺：${rejectRow.shopName || ''}，域名：${formatDomain(rejectRow)}`"
          type="warning"
          :closable="false"
          style="margin-bottom: 12px"
        />
        <el-form-item label="驳回原因" prop="reason">
          <el-input
            v-model="rejectForm.reason"
            type="textarea"
            :rows="4"
            maxlength="200"
            show-word-limit
            placeholder="请输入驳回原因（必填），将展示给用户"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectDialogVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="handleReject">确认驳回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  autoAuditCustomDomain,
  deployCustomDomain,
  getCustomDomainSubmissions,
  reviewCustomDomain
} from '@/api'
import { resolveAssetUrl } from '@/utils'
import OperationLog from './operationLog.vue'
import ShopLinkDomain from './shopLinkDomain.vue'

const route = useRoute()

// 甲方第3条：合并后页内 Tab —— audit=域名审核 / shop-link=相册网址域名 / log=操作历史
const TAB_NAMES = ['audit', 'shop-link', 'log']
function resolveTabName(value) {
  const raw = Array.isArray(value) ? value[0] : value
  const name = String(raw === null || raw === undefined ? '' : raw).trim()
  return TAB_NAMES.includes(name) ? name : 'audit'
}

// 旧链接 /systemConfiguration/shop-link-domain 会带上 ?tab=shop-link 重定向到本页
const activeTab = ref(resolveTabName(route.query.tab))
watch(() => route.query.tab, (value) => {
  activeTab.value = resolveTabName(value)
})

const loading = ref(false)
const submissionList = ref([])
// 当前正在执行操作的行与动作，防止同一行并发操作
const busy = reactive({ shopId: null, action: '' })

const rejectDialogVisible = ref(false)
const rejectFormRef = ref(null)
const rejectForm = reactive({ reason: '' })
const rejectRow = ref(null)
const rejecting = ref(false)

const rejectRules = {
  reason: [
    { validator: (rule, value, callback) => (value && String(value).trim() ? callback() : callback(new Error('请输入驳回原因'))), trigger: 'blur' }
  ]
}

// ======================== 列表 ========================

async function loadSubmissions() {
  loading.value = true
  try {
    const res = await getCustomDomainSubmissions()
    const payload = res && res.data && res.data.data
    submissionList.value = Array.isArray(payload) ? payload : []
  } catch (error) {
    ElMessage.error(error.message || '获取自有域名申请失败')
  } finally {
    loading.value = false
  }
}

// 用后端返回的最新店铺数据原位更新该行，避免整表刷新导致状态不回显
function applyServerRow(serverRow) {
  if (!serverRow || serverRow.id == null) return
  const index = submissionList.value.findIndex((item) => item.id === serverRow.id)
  if (index !== -1) {
    submissionList.value.splice(index, 1, { ...submissionList.value[index], ...serverRow })
  }
}

function isBusy(shopId, action) {
  if (busy.shopId == null || busy.shopId !== shopId) return false
  return action ? busy.action === action : busy.action !== ''
}

function setBusy(shopId, action) {
  busy.shopId = shopId
  busy.action = action
}

function clearBusy() {
  busy.shopId = null
  busy.action = ''
}

// ======================== 按钮禁用（甲方第4条） ========================
// 自动模式（AUTO）检测通过会自动审核通过并建部署任务、人工模式（MANUAL）由管理员点「通过」，
// 两条路径的终态相同，因此这里只按「当前状态」判断，不区分模式：
//   审核已通过（APPROVED）        → 「通过」置灰，避免重复通过
//   部署任务已建（PENDING_DEPLOY）或已生效（ACTIVE） → 「部署」置灰，避免重复部署
// 失败态（DEPLOY_FAILED / REJECTED）不置灰，保留重试能力；只改禁用与提示，不动审核/部署业务逻辑。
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

// ======================== 操作 ========================

// 严格按接口真实结果解析"检测"结论：
// 只有 HTTP 200 + success=true + code=200 + 返回了店铺行 才算接口成功。
// 甲方反馈「人工审核模式下点检测就通过了」：后端已改为人工审核模式只检测、不代替管理员拍板，
// 因此这里要能区分三种结果，不能把「校验通过但等人工审核」当成失败：
//   autoApproved=true          → 自动审核模式下检测通过并已创建部署任务
//   checkPassed=true 且未自动通过 → 人工审核模式：校验通过，等待管理员点「通过」
//   checkPassed=false          → 校验未通过（审核说明列会给出具体原因）
function resolveAuditOutcome(res) {
  const body = res && res.data
  const row = body && body.data
  if (!body || body.success !== true || Number(body.code) !== 200 || !row) {
    return {
      level: 'error',
      message: `检测失败：${(body && body.message) || '接口未返回有效的检测结果'}`
    }
  }
  const reason = row.customDomainAuditReason || ''
  if (row.autoApproved === true || row.customDomainAuditStatus === 'APPROVED') {
    const tail = reason ? `：${reason}` : ''
    return {
      level: 'success',
      message: row.autoApproved === true ? `检测通过，已自动创建部署任务${tail}` : `该域名已审核通过${tail}`
    }
  }
  if (row.checkPassed === true) {
    return {
      level: 'info',
      message: `检测通过，等待人工审核（当前为人工审核模式，不会自动通过）${reason ? '：' + reason : ''}`
    }
  }
  if (row.checkPassed === false || row.customDomainAuditStatus === 'REJECTED') {
    return {
      level: 'error',
      message: `检测未通过：${reason || '后端未返回具体原因，请查看审核说明'}`
    }
  }
  return {
    level: 'warning',
    message: `检测状态未知（${row.customDomainAuditStatus || '空值'}）：${reason || '请刷新列表确认最新状态'}`
  }
}

async function handleAutoAudit(row) {
  setBusy(row.id, 'audit')
  try {
    const res = await autoAuditCustomDomain(row.id)
    const updated = res && res.data && res.data.data
    // 先回写行数据，审核说明列能立刻看到后端原因
    applyServerRow(updated)
    const outcome = resolveAuditOutcome(res)
    ElMessage({
      type: outcome.level,
      message: outcome.message,
      duration: outcome.level === 'success' ? 3000 : 8000,
      showClose: true
    })
  } catch (error) {
    ElMessage({
      type: 'error',
      message: `检测失败：${error.message || '请求异常'}`,
      duration: 8000,
      showClose: true
    })
  } finally {
    clearBusy()
  }
}

async function handleApprove(row) {
  try {
    await ElMessageBox.confirm(
      `确认审核通过店铺「${row.shopName || row.id}」的自有域名吗？通过后将自动创建部署任务。`,
      '审核通过',
      { confirmButtonText: '确认通过', cancelButtonText: '取消', type: 'success' }
    )
  } catch (error) {
    return
  }
  setBusy(row.id, 'approve')
  try {
    const res = await reviewCustomDomain(row.id, { approved: true, reason: '管理员审核通过' })
    const updated = res && res.data && res.data.data
    applyServerRow(updated)
    ElMessage.success('已通过，域名进入部署流程')
  } catch (error) {
    ElMessage.error(error.message || '审核操作失败')
  } finally {
    clearBusy()
  }
}

function openRejectDialog(row) {
  rejectRow.value = row
  rejectForm.reason = ''
  rejectDialogVisible.value = true
}

async function handleReject() {
  if (!rejectRow.value) return
  if (!rejectFormRef.value) return
  try {
    await rejectFormRef.value.validate()
  } catch (error) {
    return
  }
  const row = rejectRow.value
  const reason = rejectForm.reason.trim()
  setBusy(row.id, 'reject')
  rejecting.value = true
  try {
    const res = await reviewCustomDomain(row.id, { approved: false, reason })
    const updated = res && res.data && res.data.data
    applyServerRow(updated)
    ElMessage.success('已驳回')
    rejectDialogVisible.value = false
    rejectRow.value = null
  } catch (error) {
    ElMessage.error(error.message || '驳回操作失败')
  } finally {
    rejecting.value = false
    clearBusy()
  }
}

async function handleDeploy(row) {
  try {
    await ElMessageBox.confirm(
      `确认为店铺「${row.shopName || row.id}」重新创建部署任务吗？`,
      '部署域名',
      { confirmButtonText: '确认部署', cancelButtonText: '取消', type: 'warning' }
    )
  } catch (error) {
    return
  }
  setBusy(row.id, 'deploy')
  try {
    const res = await deployCustomDomain(row.id)
    const updated = res && res.data && res.data.data
    applyServerRow(updated)
    ElMessage.success('已创建部署任务')
  } catch (error) {
    ElMessage.error(error.message || '创建部署任务失败')
  } finally {
    clearBusy()
  }
}

// ======================== 展示辅助 ========================

function formatDomain(row) {
  const raw = String((row && row.customDomain) || '').trim()
  if (!raw) return ''
  if (/^https?:\/\//i.test(raw)) return raw
  const protocol = protocolText(row.customDomainProtocol) === 'http' ? 'http' : 'https'
  return `${protocol}://${raw}`
}

function openDomain(row) {
  const url = formatDomain(row)
  if (url) window.open(url, '_blank', 'noopener')
}

function protocolText(value) {
  return String(value || 'https').toLowerCase() === 'http' ? 'http' : 'https'
}

function protocolTagType(value) {
  return String(value || '').toLowerCase() === 'http' ? 'warning' : 'success'
}

function auditStatusText(status) {
  return { PENDING: '待审核', APPROVED: '已通过', REJECTED: '未通过' }[status] || '待审核'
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

function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ')
}

// ======================== 用户头像 / 昵称（甲方第10条） ========================
// 后端 userAvatar 已经是可访问地址（AdminShopLinkDomainConfigController 用 UserAvatarResolver
// 把 avatar_doc_id 文档URL / avatar_url / avatar_name 解析过一遍），这里再用公共
// resolveAssetUrl 兜一层相对路径；取不到就回落到首字母占位，保证这一列不空白。
function resolveAvatarSrc(row = {}) {
  return resolveAssetUrl(row.userAvatar)
}

function avatarInitial(row = {}) {
  const name = String(row.userNickname || '').trim()
  return name ? name.charAt(0).toUpperCase() : 'U'
}

onMounted(() => {
  loadSubmissions()
})
</script>

<style lang="scss" scoped>
.custom-domain-audit-container {
  padding: 20px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

/* 禁用态按钮的 tooltip 承载层（内容居中，不影响按钮原有间距 12px） */
.btn-tooltip-wrap {
  display: inline-block;
  margin-left: 12px;
  vertical-align: middle;
}

.btn-tooltip-wrap + .el-button {
  margin-left: 12px;
}

/* 「用户」列（头像 + 昵称）；与「操作历史」页的用户列排版一致 */
.user-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.user-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
