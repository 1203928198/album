<template>
  <div class="online-page">
    <el-card shadow="never">
      <template #header>
        <div class="header-row">
          <div>
            <span class="title">在线人员统计</span>
            <span class="subtitle">按账号聚合；在线口径 = 未吊销、未过期且最近 5 分钟内有活动（前端每 60 秒心跳保活）</span>
          </div>
          <div class="actions">
            <el-button type="primary" :loading="loading" @click="loadSessions">刷新</el-button>
            <el-button
              type="danger"
              plain
              :disabled="totalSessions <= 1"
              :loading="kickingAll"
              @click="kickAllOnline"
            >全部踢下线</el-button>
          </div>
        </div>
      </template>

      <div class="summary">
        当前在线管理员：<strong>{{ people.length }}</strong> 人，共
        <strong>{{ totalSessions }}</strong> 个登录会话
        <span class="hint">（同一账号多设备/多次登录会合并成一行，展开可见每台设备）</span>
      </div>

      <el-table :data="people" v-loading="loading" border stripe row-key="adminId">
        <!-- 展开行：每个登录会话（IP / 设备 / 时间）单独一行，可单独踢 -->
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="session-detail">
              <el-table :data="row.sessions" size="small" border>
                <el-table-column prop="ipAddress" label="在线 IP" min-width="150" />
                <el-table-column prop="loginTime" label="登录时间" min-width="180" />
                <el-table-column prop="lastSeenTime" label="最近活动" min-width="180" />
                <el-table-column prop="userAgent" label="设备信息" min-width="280" show-overflow-tooltip />
                <el-table-column label="操作" width="120" fixed="right">
                  <template #default="{ row: session }">
                    <el-button type="danger" link @click="kickSession(row, session)">踢此会话</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </template>
        </el-table-column>

        <el-table-column prop="userName" label="登录账号" min-width="140">
          <template #default="{ row }">{{ row.userName || '（账号已删除）' }}</template>
        </el-table-column>
        <el-table-column prop="realName" label="姓名" min-width="120">
          <template #default="{ row }">{{ row.realName || '-' }}</template>
        </el-table-column>
        <el-table-column label="在线会话" width="110">
          <template #default="{ row }">
            <el-tag :type="row.sessionCount > 1 ? 'warning' : 'success'" size="small">
              {{ row.sessionCount }} 个
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="ipAddress" label="最近 IP" min-width="150" />
        <el-table-column prop="loginTime" label="本次登录时间" min-width="180" />
        <el-table-column prop="lastSeenTime" label="最近活动" min-width="180" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button type="danger" link @click="kickAll(row)">全部踢下线</el-button>
          </template>
        </el-table-column>
        <template #empty><el-empty description="暂无在线管理员" /></template>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminOnlineSessions, kickAdminOnlineSession, kickAllAdminOnlineSessions, kickAllOnlineSessions } from '@/api'

const loading = ref(false)
const kickingAll = ref(false)
const people = ref([])
let timer = null

const totalSessions = computed(() =>
  people.value.reduce((sum, item) => sum + (item.sessionCount || 0), 0)
)

const loadSessions = async () => {
  loading.value = true
  try {
    const response = await getAdminOnlineSessions()
    people.value = response?.data?.data || []
  } catch (error) {
    ElMessage.error(error.message || '加载在线人员失败')
  } finally {
    loading.value = false
  }
}

const isCancelled = (error) =>
  error === 'cancel' || error === 'close' || error?.message === '已取消操作码校验'

// 踢单个会话（展开行里）
const kickSession = async (person, session) => {
  try {
    await ElMessageBox.confirm(
      `确定强制「${person.userName || person.adminId}」在 ${session.ipAddress || '该设备'} 上的这次登录下线吗？`,
      '强制下线',
      { type: 'warning', confirmButtonText: '确认下线', cancelButtonText: '取消' }
    )
    await kickAdminOnlineSession(session.id)
    ElMessage.success('该登录会话已强制下线')
    await loadSessions()
  } catch (error) {
    if (!isCancelled(error)) ElMessage.error(error.message || '强制下线失败')
  }
}

// 踢该账号的全部会话
const kickAll = async (person) => {
  try {
    await ElMessageBox.confirm(
      `确定把「${person.userName || person.adminId}」的 ${person.sessionCount} 个在线会话全部踢下线吗？${person.sessionCount > 1 ? '（该账号需要重新登录）' : ''}`,
      '全部踢下线',
      { type: 'warning', confirmButtonText: '全部下线', cancelButtonText: '取消' }
    )
    const res = await kickAllAdminOnlineSessions(person.adminId)
    const count = res?.data?.data || 0
    ElMessage.success(`已踢下线 ${count} 个会话`)
    await loadSessions()
  } catch (error) {
    if (!isCancelled(error)) ElMessage.error(error.message || '全部下线失败')
  }
}

// 把所有在线会话一起踢下线（保留自己当前这次操作）
const kickAllOnline = async () => {
  try {
    await ElMessageBox.confirm(
      `确定把当前 ${totalSessions.value} 个在线会话全部踢下线吗？\n（你自己这次操作所在的会话会保留，其他人需要重新登录）`,
      '全部踢下线',
      { type: 'warning', confirmButtonText: '全部下线', cancelButtonText: '取消' }
    )
    kickingAll.value = true
    const res = await kickAllOnlineSessions()
    ElMessage.success(`已踢下线 ${res?.data?.data || 0} 个会话`)
    await loadSessions()
  } catch (error) {
    if (!isCancelled(error)) ElMessage.error(error.message || '全部下线失败')
  } finally {
    kickingAll.value = false
  }
}

onMounted(() => {
  loadSessions()
  timer = setInterval(loadSessions, 30000)
})
onUnmounted(() => clearInterval(timer))
</script>

<style scoped>
.online-page { padding: 20px; }
.header-row { display: flex; align-items: center; justify-content: space-between; }
.actions { display: flex; gap: 8px; }
.title { font-size: 18px; font-weight: 600; }
.subtitle { margin-left: 14px; color: #909399; font-size: 13px; }
.summary { margin-bottom: 16px; color: #606266; }
.summary .hint { margin-left: 8px; color: #a8abb2; font-size: 12px; }
.session-detail { padding: 8px 16px 8px 48px; background: #fafafa; }
</style>
