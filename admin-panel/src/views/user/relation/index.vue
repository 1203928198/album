<!--
 * 管理端-关系列表：推荐关系独立列表页
 * 将原「用户列表-调整推荐关系」弹窗入口升级为独立多行列表页，
 * 数据源 /admin/commission/referral/list（ReferralRelationVO），
 * 调整推荐关系能力复用 /admin/commission/user/{id}/referral + /admin/commission/user/referrer。
-->
<template>
  <div class="relation-list-container">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>关系列表</span>
          <el-button icon="Refresh" @click="fetchList">刷新</el-button>
        </div>
      </template>

      <el-form :inline="true" :model="searchForm" class="search-form" @submit.prevent>
        <el-form-item>
          <el-input
            v-model="searchForm.keyword"
            placeholder="下级或推荐人的 ID/昵称/手机号"
            clearable
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column label="下级用户" min-width="240">
          <template #default="{ row }">
            <div class="user-cell">
              <div class="user-cell-text">
                <div class="user-nickname">
                  {{ row.nickname || row.username || '未命名用户' }}
                  <el-tag :type="row.userStatus === 1 ? 'success' : 'danger'" size="small" class="status-tag">
                    {{ row.userStatus === 1 ? '正常' : '禁用' }}
                  </el-tag>
                </div>
                <div class="user-sub">
                  ID: {{ row.userId }}
                  <template v-if="row.username"> · 账号: {{ row.username }}</template>
                  <template v-if="row.phone"> · {{ row.phone }}</template>
                </div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="推荐人" min-width="240">
          <template #default="{ row }">
            <template v-if="row.referrerId">
              <div class="user-cell">
                <div class="user-cell-text">
                  <div class="user-nickname">{{ row.referrerNickname || row.referrerUsername || '未命名用户' }}</div>
                  <div class="user-sub">
                    ID: {{ row.referrerId }}
                    <template v-if="row.referrerUsername"> · 账号: {{ row.referrerUsername }}</template>
                    <template v-if="row.referrerPhone"> · {{ row.referrerPhone }}</template>
                  </div>
                </div>
              </div>
            </template>
            <el-tag v-else type="info" size="small">未绑定</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="directCount" label="直推下级数" width="110" align="center">
          <template #default="{ row }">{{ row.directCount || 0 }}</template>
        </el-table-column>
        <el-table-column prop="bindTime" label="绑定时间" width="170">
          <template #default="{ row }">{{ formatTime(row.bindTime) || '-' }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="注册时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleAdjust(row)">调整推荐关系</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrapper">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="fetchList"
          @current-change="fetchList"
        />
      </div>
    </el-card>

    <!-- 调整推荐关系对话框（逻辑复用自用户列表页） -->
    <el-dialog v-model="tzDialogVisible" title="调整推荐关系" width="600px">
      <div v-loading="referralLoading">
        <!-- 用户信息 -->
        <el-descriptions title="用户信息" :column="2" border v-if="referralDetail.userId">
          <el-descriptions-item label="用户ID">{{ referralDetail.userId }}</el-descriptions-item>
          <el-descriptions-item label="昵称">{{ referralDetail.nickname || '-' }}</el-descriptions-item>
          <el-descriptions-item label="手机号">{{ referralDetail.phone || '-' }}</el-descriptions-item>
          <el-descriptions-item label="直推下级">{{ referralDetail.directCount || 0 }}人</el-descriptions-item>
          <el-descriptions-item label="累计佣金">¥{{ referralDetail.totalCommission || '0.00' }}</el-descriptions-item>
          <el-descriptions-item label="可提现佣金">¥{{ referralDetail.availableCommission || '0.00' }}</el-descriptions-item>
        </el-descriptions>

        <!-- 当前推荐人信息 -->
        <el-descriptions title="当前推荐人" :column="2" border style="margin-top: 20px;" v-if="referralDetail.userId">
          <el-descriptions-item label="推荐人ID">{{ referralDetail.referrerId || '无' }}</el-descriptions-item>
          <el-descriptions-item label="推荐人昵称">{{ referralDetail.referrerNickname || '-' }}</el-descriptions-item>
          <el-descriptions-item label="推荐人手机">{{ referralDetail.referrerPhone || '-' }}</el-descriptions-item>
          <el-descriptions-item label="绑定时间">{{ formatTime(referralDetail.bindTime) || '-' }}</el-descriptions-item>
        </el-descriptions>

        <!-- 调整表单 -->
        <el-form label-width="120px" style="margin-top: 20px;">
          <el-form-item label="选择新推荐人">
            <el-select
              v-model="tzForm.newReferrerId"
              filterable
              remote
              clearable
              reserve-keyword
              placeholder="请搜索用户（留空表示取消推荐关系）"
              :remote-method="remoteMethodList"
              :loading="remoteLoading"
              style="width: 100%;"
            >
              <el-option
                v-for="item in remoteUserOptions"
                :key="item.id"
                :label="`${item.username} (ID: ${item.id}${item.phone ? ', ' + item.phone : ''})`"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-alert
              v-if="!tzForm.newReferrerId"
              title="留空将取消该用户的推荐关系"
              type="warning"
              :closable="false"
              show-icon
            />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="tzDialogVisible = false">取消</el-button>
          <el-button type="danger" @click="handleClearReferrer" v-if="referralDetail.referrerId">
            取消推荐关系
          </el-button>
          <el-button type="primary" @click="submitTzForm" :loading="tzSubmitting">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getReferralRelationList,
  getUserReferralDetail,
  adjustUserReferrer,
  getUserList
} from '@/api'

// ==================== 列表状态 ====================
// 后端 LocalDateTime 序列化为 ISO（2026-10-21T08:21:45），统一转成 yyyy-MM-dd HH:mm:ss
const formatTime = (t) => {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 19)
}

const loading = ref(false)
const list = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(20)
const searchForm = reactive({ keyword: '' })

const fetchList = async () => {
  loading.value = true
  try {
    const res = await getReferralRelationList({
      keyword: searchForm.keyword || undefined,
      page: currentPage.value,
      pageSize: pageSize.value
    })
    if (res.data && res.data.code === 200 && res.data.data) {
      list.value = res.data.data.items || res.data.data.records || []
      total.value = res.data.data.total || 0
    } else {
      ElMessage.error(res.data?.message || '获取关系列表失败')
    }
  } catch (error) {
    console.error('获取关系列表失败', error)
    ElMessage.error('获取关系列表失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  currentPage.value = 1
  fetchList()
}

const resetSearch = () => {
  searchForm.keyword = ''
  currentPage.value = 1
  fetchList()
}

// ==================== 调整推荐关系 ====================
const tzDialogVisible = ref(false)
const referralLoading = ref(false)
const tzSubmitting = ref(false)
const remoteLoading = ref(false)
const remoteUserOptions = ref([])
const referralDetail = reactive({
  userId: null,
  nickname: '',
  phone: '',
  referrerId: null,
  referrerNickname: '',
  referrerPhone: '',
  bindTime: '',
  directCount: 0,
  totalCommission: '0.00',
  availableCommission: '0.00'
})
const tzForm = reactive({
  userId: null,
  newReferrerId: null
})

const handleAdjust = async (row) => {
  tzDialogVisible.value = true
  tzForm.userId = row.userId
  tzForm.newReferrerId = null
  remoteUserOptions.value = []

  // 重置推荐关系详情
  Object.keys(referralDetail).forEach(key => {
    referralDetail[key] = key === 'directCount' ? 0
      : (key === 'totalCommission' || key === 'availableCommission' ? '0.00'
        : (key === 'userId' || key === 'referrerId' ? null : ''))
  })

  // 获取推荐关系详情
  referralLoading.value = true
  try {
    const res = await getUserReferralDetail(row.userId)
    if (res.data && res.data.code === 200 && res.data.data) {
      const data = res.data.data
      referralDetail.userId = data.userId
      referralDetail.nickname = data.nickname
      referralDetail.phone = data.phone
      referralDetail.referrerId = data.referrerId
      referralDetail.referrerNickname = data.referrerNickname
      referralDetail.referrerPhone = data.referrerPhone
      referralDetail.bindTime = data.bindTime
      referralDetail.directCount = data.directCount || 0
      referralDetail.totalCommission = data.totalCommission || '0.00'
      referralDetail.availableCommission = data.availableCommission || '0.00'
    } else {
      ElMessage.error(res.data?.message || '获取推荐关系详情失败')
    }
  } catch (error) {
    console.error('获取推荐关系详情失败', error)
    ElMessage.error('获取推荐关系详情失败，请稍后重试')
  } finally {
    referralLoading.value = false
  }
}

// 远程搜索用户作为新推荐人（排除当前用户，只搜启用用户）
const remoteMethodList = async (query) => {
  if (!query) {
    remoteUserOptions.value = []
    return
  }
  remoteLoading.value = true
  try {
    const res = await getUserList({
      page: 1,
      size: 20,
      keyword: query,
      status: 1
    })
    if (res.data && res.data.code === 200 && res.data.data) {
      const items = res.data.data.items || res.data.data.records || []
      remoteUserOptions.value = items.filter(item => item.id !== tzForm.userId)
    }
  } catch (error) {
    console.error('搜索用户失败', error)
  } finally {
    remoteLoading.value = false
  }
}

const submitTzForm = async () => {
  // 不能把自己设为推荐人
  if (tzForm.newReferrerId === tzForm.userId) {
    ElMessage.warning('不能将用户自己设为推荐人')
    return
  }

  // 推荐人未变化则无需操作
  if (tzForm.newReferrerId === referralDetail.referrerId) {
    ElMessage.info('推荐人未发生变化')
    tzDialogVisible.value = false
    return
  }

  tzSubmitting.value = true
  try {
    const res = await adjustUserReferrer({
      userId: tzForm.userId,
      newReferrerId: tzForm.newReferrerId || null
    })

    if (res.data && res.data.code === 200) {
      ElMessage.success(tzForm.newReferrerId ? '推荐关系调整成功' : '已取消推荐关系')
      tzDialogVisible.value = false
      fetchList()
    } else {
      ElMessage.error(res.data?.message || '调整失败')
    }
  } catch (error) {
    console.error('调整推荐关系失败', error)
    ElMessage.error('调整失败，请稍后重试')
  } finally {
    tzSubmitting.value = false
  }
}

const handleClearReferrer = () => {
  ElMessageBox.confirm(
    `确定要取消用户 ${referralDetail.nickname || referralDetail.userId} 与推荐人的绑定关系吗？`,
    '取消推荐关系',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(async () => {
    tzForm.newReferrerId = null
    await submitTzForm()
  }).catch(() => {
    // 用户取消操作
  })
}

// 初始加载
fetchList()
</script>

<style scoped>
.relation-list-container {
  padding: 20px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.search-form {
  margin-bottom: 10px;
}

.user-cell {
  display: flex;
  align-items: center;
}

.user-cell-text {
  min-width: 0;
}

.user-nickname {
  font-weight: 500;
  display: flex;
  align-items: center;
  gap: 6px;
}

.status-tag {
  flex-shrink: 0;
}

.user-sub {
  font-size: 12px;
  color: #909399;
  margin-top: 2px;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
