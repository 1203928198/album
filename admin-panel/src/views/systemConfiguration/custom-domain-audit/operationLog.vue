<template>
  <div class="domain-operation-log">
    <div class="log-toolbar">
      <el-input
        v-model="query.userId"
        placeholder="按用户ID筛选"
        clearable
        style="width: 150px"
        @keyup.enter="loadLog"
        @clear="loadLog"
      />
      <el-input
        v-model="query.shopId"
        placeholder="按店铺ID筛选"
        clearable
        style="width: 150px"
        @keyup.enter="loadLog"
        @clear="loadLog"
      />
      <el-select v-model="query.action" placeholder="操作类型" clearable style="width: 130px" @change="loadLog" @clear="loadLog">
        <el-option label="绑定" value="BIND" />
        <el-option label="解绑" value="UNBIND" />
        <el-option label="更换域名" value="CHANGE" />
      </el-select>
      <el-button type="primary" @click="loadLog">查询</el-button>
      <el-button @click="refresh">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="shopId" label="店铺ID" width="90" />
      <el-table-column prop="userId" label="用户ID" width="100" />
      <!-- 需求「历史列表用户昵称 头像显示出来」：仅新增列，不改布局 -->
      <el-table-column label="用户" width="160" show-overflow-tooltip>
        <template #default="{ row }">
          <div class="user-cell">
            <el-avatar :size="28" :src="resolveAvatarSrc(row)">{{ avatarInitial(row) }}</el-avatar>
            <span class="user-name">{{ row.userNickname || '-' }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="100">
        <template #default="{ row }">
          <el-tag :type="actionType(row.action)">{{ actionText(row.action) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="domainName" label="域名" min-width="220" show-overflow-tooltip />
      <!-- 需求「历史记录显示管理员审核状态 部署状态」：仅新增列，文案与「域名审核」Tab 一致 -->
      <el-table-column label="审核状态" width="100">
        <template #default="{ row }">
          <el-tag :type="auditTagType(row.auditStatus)">{{ auditStatusText(row) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="auditReason" label="审核说明" min-width="200" show-overflow-tooltip />
      <el-table-column label="部署状态" width="100">
        <template #default="{ row }">
          <el-tag :type="deployTagType(row.deployStatus)">{{ deployStatusText(row) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="operator" label="操作方" width="90" />
      <el-table-column prop="remark" label="备注" min-width="200" show-overflow-tooltip />
      <el-table-column label="时间" min-width="165">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getShopDomainOperationLog } from '@/api'
import { resolveAssetUrl } from '@/utils'

const rows = ref([])
const loading = ref(false)
const query = reactive({ userId: '', shopId: '', action: '' })

function actionText(action) {
  return { BIND: '绑定', UNBIND: '解绑', CHANGE: '更换' }[action] || action || '-'
}

function actionType(action) {
  return { BIND: 'success', UNBIND: 'danger', CHANGE: 'warning' }[action] || 'info'
}

// ==================== 用户昵称 / 头像 ====================
// 后端 userAvatar 已是可访问地址（后端用 UserAvatarResolver 把 sys_doc 文档URL/avatarUrl/avatarName
// 解析过一遍），这里再用公共 resolveAssetUrl 兜一层相对路径。
function resolveAvatarSrc(row = {}) {
  return resolveAssetUrl(row.userAvatar)
}

function avatarInitial(row = {}) {
  const name = String(row.userNickname || '').trim()
  return name ? name.charAt(0).toUpperCase() : 'U'
}

// ==================== 审核状态 / 部署状态 ====================
// 文案优先用后端下发的 auditStatusText / deployStatusText（保证前后端一字不差），
// 后端未下发时按同源字典兜底；确实取不到就显示 '-'，不再默认成「待审核」以免误读。
function auditStatusText(row = {}) {
  if (row.auditStatusText) return row.auditStatusText
  return { PENDING: '待审核', APPROVED: '已通过', REJECTED: '未通过' }[row.auditStatus] || '-'
}

function auditTagType(status) {
  return { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' }[status] || 'info'
}

function deployStatusText(row = {}) {
  if (row.deployStatusText) return row.deployStatusText
  return {
    DEPLOYING: '部署中',
    SUCCESS: '成功',
    FAILED: '失败',
    CANCELLED: '已取消',
    NOT_DEPLOYED: '未部署'
  }[row.deployStatus] || '-'
}

function deployTagType(status) {
  return {
    DEPLOYING: 'warning',
    SUCCESS: 'success',
    FAILED: 'danger',
    CANCELLED: 'info',
    NOT_DEPLOYED: 'info'
  }[status] || 'info'
}

function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 19)
}

async function loadLog() {
  loading.value = true
  try {
    const res = await getShopDomainOperationLog({
      userId: query.userId || undefined,
      shopId: query.shopId || undefined,
      action: query.action || undefined
    })
    const data = res.data || res
    rows.value = data.data || data.items || data || []
  } catch (error) {
    ElMessage.error(error.message || '加载域名操作历史失败')
  } finally {
    loading.value = false
  }
}

function refresh() {
  loadLog()
}

onMounted(loadLog)
</script>

<style scoped>
.log-toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}

/* 「用户」列（头像 + 昵称）；与其它页面的用户列保持一致的排版 */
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
