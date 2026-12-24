<!--
 * 管理端-代理商管理
 * 查看名下全部卡密、激活记录（卡密激活状态/使用者/使用时间）、赠送卡密（划转记录）；
 * 支持修改代理商套餐、查看用户基础信息。
 * 卡密列表复用 GET /admin/cards?agentId={userId}（按 current_owner_id 过滤）；
 * 基础信息复用 GET /admin/user/{userId}。
 * 重写：原页面为纯 mock 原型（setTimeout 假数据），接通真实接口
-->
<template>
  <div class="agent-container">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>代理商管理</span>
          <el-button icon="Refresh" @click="fetchList">刷新</el-button>
        </div>
      </template>

      <el-form :inline="true" :model="searchForm" class="search-form" @submit.prevent>
        <el-form-item>
          <el-input
            v-model="searchForm.keyword"
            placeholder="用户ID/昵称/手机号"
            clearable
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-select v-model="searchForm.level" placeholder="代理商等级" clearable style="width: 140px;">
            <el-option label="一级代理商" :value="1" />
            <el-option label="二级代理商" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-select v-model="searchForm.status" placeholder="代理状态" clearable style="width: 140px;">
            <el-option label="有效" :value="1" />
            <el-option label="失效" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="userId" label="ID" width="80" />
        <el-table-column label="用户" min-width="150">
          <template #default="{ row }">
            <div class="user-cell">
              <el-avatar :size="32" :src="row.avatarUrl" v-if="row.avatarUrl" />
              <el-avatar :size="32" v-else>{{ (row.nickname || row.username || '?').slice(0, 1) }}</el-avatar>
              <div class="user-cell-text">
                <div class="user-nickname">{{ row.nickname || row.username || '-' }}</div>
                <div class="user-username">{{ row.username || '-' }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="125">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column label="等级" width="110">
          <template #default="{ row }">
            <el-tag :type="row.agentLevel === 1 ? 'success' : 'warning'" size="small">
              {{ row.agentLevel === 1 ? '一级代理' : (row.agentLevel === 2 ? '二级代理' : '-') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="代理商套餐" min-width="130">
          <template #default="{ row }">{{ row.agentPackageName || '-' }}</template>
        </el-table-column>
        <el-table-column label="代理状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.agentStatus === 1 ? 'success' : 'info'" size="small">
              {{ row.agentStatus === 1 ? '有效' : '失效' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="代理到期" width="110">
          <template #default="{ row }">
            <span v-if="row.expireTime">{{ formatTime(row.expireTime).slice(0, 10) }}</span>
            <span v-else class="text-muted">永久</span>
          </template>
        </el-table-column>
        <el-table-column label="名下卡密" width="110">
          <template #default="{ row }">
            <div class="card-count">
              <div>总 <span class="highlight">{{ row.totalCardCount ?? 0 }}</span></div>
              <div>已激活 <span class="highlight">{{ row.activatedCardCount ?? 0 }}</span></div>
              <div>未使用 <span class="highlight">{{ row.availableCardCount ?? 0 }}</span></div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="成为代理" width="110">
          <template #default="{ row }">
            <span v-if="row.becomeTime">{{ formatTime(row.becomeTime).slice(0, 10) }}</span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="openCardsDialog(row)">名下卡密</el-button>
            <el-button type="warning" link @click="openTransfersDialog(row)">赠送记录</el-button>
            <el-button type="success" link @click="openPackageDialog(row)">修改套餐</el-button>
            <el-button type="info" link @click="openDetailDialog(row)">基础信息</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination
          v-model:current-page="pagination.page"
          v-model:page-size="pagination.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="pagination.total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 名下卡密弹框（复用 /admin/cards?agentId=，含激活记录信息） -->
    <el-dialog v-model="cardsDialogVisible" :title="`名下卡密 - ${currentUser?.nickname || currentUser?.username || ''}（ID: ${currentUser?.userId}）`" width="900px">
      <el-form :inline="true" @submit.prevent>
        <el-form-item>
          <el-input v-model="cardsQuery.cardAccount" placeholder="卡号搜索" clearable @keyup.enter="fetchCards" />
        </el-form-item>
        <el-form-item>
          <el-select v-model="cardsQuery.isActivated" placeholder="激活状态" clearable style="width: 120px;">
            <el-option label="未激活" :value="0" />
            <el-option label="已激活" :value="1" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="fetchCards">查询</el-button>
        </el-form-item>
      </el-form>
      <el-table :data="cardsList" v-loading="cardsLoading" border size="small" max-height="420">
        <el-table-column prop="cardAccount" label="卡号" min-width="180" show-overflow-tooltip />
        <el-table-column prop="packageName" label="套餐" min-width="120" show-overflow-tooltip />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">{{ row.cardType === 2 ? '代理商卡密' : '会员卡密' }}</template>
        </el-table-column>
        <el-table-column label="激活状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.isActivated === 1 ? 'success' : 'info'" size="small">
              {{ row.isActivated === 1 ? '已激活' : '未激活' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="userName" label="使用者" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.userName || '-' }}</template>
        </el-table-column>
        <el-table-column label="使用时间" width="160">
          <template #default="{ row }">{{ formatTime(row.usedTime) || '-' }}</template>
        </el-table-column>
        <el-table-column label="转入时间" width="160">
          <template #default="{ row }">{{ formatTime(row.createTime) || '-' }}</template>
        </el-table-column>
      </el-table>
      <div class="pagination-container">
        <el-pagination
          v-model:current-page="cardsQuery.page"
          v-model:page-size="cardsQuery.pageSize"
          :total="cardsQuery.total"
          layout="total, prev, pager, next"
          @current-change="fetchCards"
        />
      </div>
    </el-dialog>

    <!-- 赠送记录弹框（agent_card_transfer） -->
    <el-dialog v-model="transfersDialogVisible" :title="`赠送卡密记录 - ${currentUser?.nickname || currentUser?.username || ''}（ID: ${currentUser?.userId}）`" width="850px">
      <el-table :data="transfersList" v-loading="transfersLoading" border size="small" max-height="460">
        <el-table-column prop="packageName" label="卡密套餐" min-width="130" show-overflow-tooltip />
        <el-table-column label="类型" width="100">
          <template #default="{ row }">{{ row.cardType === 2 ? '代理商卡密' : '会员卡密' }}</template>
        </el-table-column>
        <el-table-column label="接收方" min-width="150">
          <template #default="{ row }">
            <span>{{ row.targetUserNickname || '-' }}</span>
            <span class="text-muted">（ID: {{ row.targetUserId }}）</span>
          </template>
        </el-table-column>
        <el-table-column prop="targetUserPhone" label="接收方手机" width="120">
          <template #default="{ row }">{{ row.targetUserPhone || '-' }}</template>
        </el-table-column>
        <el-table-column label="金额" width="90">
          <template #default="{ row }">
            <span v-if="row.paymentAmount">¥{{ row.paymentAmount }}</span>
            <el-tag v-else type="success" size="small">赠送</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '-' }}</template>
        </el-table-column>
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ formatTime(row.createTime) || '-' }}</template>
        </el-table-column>
      </el-table>
      <div class="pagination-container">
        <el-pagination
          v-model:current-page="transfersQuery.page"
          v-model:page-size="transfersQuery.pageSize"
          :total="transfersQuery.total"
          layout="total, prev, pager, next"
          @current-change="fetchTransfers"
        />
      </div>
    </el-dialog>

    <!-- 修改套餐弹框 -->
    <el-dialog v-model="packageDialogVisible" title="修改代理商套餐" width="520px" :close-on-click-modal="false">
      <el-form :model="packageForm" label-width="100px">
        <el-form-item label="代理商">
          <span>{{ currentUser?.nickname || currentUser?.username || '-' }}（ID: {{ currentUser?.userId }}）</span>
        </el-form-item>
        <el-form-item label="当前套餐">
          <span v-if="currentUser?.agentPackageName">
            {{ currentUser.agentPackageName }}（{{ currentUser.agentLevel === 1 ? '一级' : '二级' }}），
            到期 {{ currentUser.expireTime ? formatTime(currentUser.expireTime).slice(0, 10) : '永久' }}
          </span>
          <span v-else class="text-muted">-</span>
        </el-form-item>
        <el-form-item label="目标套餐" required>
          <el-select v-model="packageForm.agentPackageId" placeholder="请选择代理商套餐" style="width: 100%;">
            <el-option
              v-for="item in agentPackageOptions"
              :key="item.id"
              :label="`${item.packageName}（${item.agentLevel === 1 ? '一级' : '二级'}代理）`"
              :value="item.id"
            />
          </el-select>
          <div class="form-tip">切换套餐将同步更新代理商等级（取自套餐配置）。</div>
        </el-form-item>
        <el-form-item label="到期时间">
          <el-date-picker
            v-model="packageForm.expireTime"
            type="datetime"
            placeholder="留空自动处理"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%;"
          />
          <div class="form-tip">
            留空时：代理仍在有效期则保留原到期时间；已失效则按「当前时间 + 套餐时长」自动计算。
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="packageDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="submitPackage">确定</el-button>
      </template>
    </el-dialog>

    <!-- 基础信息弹框（复用 /admin/user/{userId}） -->
    <el-dialog v-model="detailDialogVisible" title="用户基础信息" width="560px">
      <el-descriptions :column="2" border v-loading="detailLoading">
        <el-descriptions-item label="用户ID">{{ detail?.id ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="用户名">{{ detail?.username || '-' }}</el-descriptions-item>
        <el-descriptions-item label="昵称">{{ detail?.nickname || '-' }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ detail?.phone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ detail?.email || '-' }}</el-descriptions-item>
        <el-descriptions-item label="性别">{{ detail?.genderText || '-' }}</el-descriptions-item>
        <el-descriptions-item label="地区">
          {{ [detail?.country, detail?.province, detail?.city].filter(Boolean).join(' ') || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="账号状态">{{ detail?.statusText || (detail?.status === 1 ? '正常' : '禁用') }}</el-descriptions-item>
        <el-descriptions-item label="店铺">{{ detail?.shopName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="商品/订单">{{ detail?.productCount ?? 0 }} / {{ detail?.orderCount ?? 0 }}</el-descriptions-item>
        <el-descriptions-item label="注册时间">{{ detail?.createTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="更新时间">{{ detail?.updateTime || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
/**
 * 管理端-代理商管理页面脚本
 */
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  getAgentUserList,
  updateAgentUserPackage,
  getAgentUserTransfers,
  getCardSecretList,
  getAgentPackageList,
  getUserDetail
} from '@/api'

// 搜索与分页
const searchForm = reactive({ keyword: '', level: null, status: null })
const pagination = reactive({ page: 1, pageSize: 10, total: 0 })
const loading = ref(false)
const list = ref([])

const currentUser = ref(null)
const submitLoading = ref(false)

// 名下卡密弹框
const cardsDialogVisible = ref(false)
const cardsLoading = ref(false)
const cardsList = ref([])
const cardsQuery = reactive({ page: 1, pageSize: 10, total: 0, cardAccount: '', isActivated: null })

// 赠送记录弹框
const transfersDialogVisible = ref(false)
const transfersLoading = ref(false)
const transfersList = ref([])
const transfersQuery = reactive({ page: 1, pageSize: 10, total: 0 })

// 修改套餐弹框
const packageDialogVisible = ref(false)
const packageForm = reactive({ agentPackageId: null, expireTime: null })
const agentPackageOptions = ref([])

// 基础信息弹框
const detailDialogVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)

const formatTime = (t) => {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 19)
}

const fetchList = async () => {
  loading.value = true
  try {
    const res = await getAgentUserList({
      keyword: searchForm.keyword || undefined,
      level: searchForm.level ?? undefined,
      status: searchForm.status ?? undefined,
      page: pagination.page,
      pageSize: pagination.pageSize
    })
    if (res.data && res.data.code === 200) {
      list.value = res.data.data?.items || []
      pagination.total = res.data.data?.total || 0
    } else {
      ElMessage.error(res.data?.message || '获取代理商列表失败')
    }
  } catch (error) {
    console.error('获取代理商列表失败:', error)
    ElMessage.error('获取代理商列表失败')
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  pagination.page = 1
  fetchList()
}

const resetSearch = () => {
  searchForm.keyword = ''
  searchForm.level = null
  searchForm.status = null
  handleSearch()
}

const handleSizeChange = (size) => {
  pagination.pageSize = size
  fetchList()
}

const handleCurrentChange = (page) => {
  pagination.page = page
  fetchList()
}

// 名下卡密（含激活记录：使用者/使用时间）
const openCardsDialog = (row) => {
  currentUser.value = row
  cardsQuery.page = 1
  cardsQuery.total = 0
  cardsQuery.cardAccount = ''
  cardsQuery.isActivated = null
  cardsDialogVisible.value = true
  fetchCards()
}

const fetchCards = async () => {
  if (!currentUser.value) return
  cardsLoading.value = true
  try {
    const res = await getCardSecretList({
      agentId: currentUser.value.userId,
      cardAccount: cardsQuery.cardAccount || undefined,
      isActivated: cardsQuery.isActivated ?? undefined,
      page: cardsQuery.page,
      pageSize: cardsQuery.pageSize
    })
    if (res.data && res.data.code === 200) {
      cardsList.value = res.data.data?.items || []
      cardsQuery.total = res.data.data?.total || 0
    } else {
      ElMessage.error(res.data?.message || '获取卡密列表失败')
    }
  } catch (error) {
    console.error('获取卡密列表失败:', error)
    ElMessage.error('获取卡密列表失败')
  } finally {
    cardsLoading.value = false
  }
}

// 赠送卡密记录
const openTransfersDialog = (row) => {
  currentUser.value = row
  transfersQuery.page = 1
  transfersQuery.total = 0
  transfersDialogVisible.value = true
  fetchTransfers()
}

const fetchTransfers = async () => {
  if (!currentUser.value) return
  transfersLoading.value = true
  try {
    const res = await getAgentUserTransfers(currentUser.value.userId, {
      page: transfersQuery.page,
      pageSize: transfersQuery.pageSize
    })
    if (res.data && res.data.code === 200) {
      transfersList.value = res.data.data?.items || []
      transfersQuery.total = res.data.data?.total || 0
    } else {
      ElMessage.error(res.data?.message || '获取赠送记录失败')
    }
  } catch (error) {
    console.error('获取赠送记录失败:', error)
    ElMessage.error('获取赠送记录失败')
  } finally {
    transfersLoading.value = false
  }
}

// 修改代理商套餐
const openPackageDialog = async (row) => {
  currentUser.value = row
  packageForm.agentPackageId = row.agentPackageId
  packageForm.expireTime = null
  packageDialogVisible.value = true
  if (agentPackageOptions.value.length === 0) {
    try {
      const res = await getAgentPackageList({ page: 1, pageSize: 100 })
      if (res.data && res.data.code === 200) {
        agentPackageOptions.value = res.data.data?.items || []
      }
    } catch (error) {
      console.error('获取代理商套餐列表失败:', error)
    }
  }
}

const submitPackage = async () => {
  if (!packageForm.agentPackageId) {
    ElMessage.warning('请选择目标套餐')
    return
  }
  submitLoading.value = true
  try {
    const res = await updateAgentUserPackage(currentUser.value.userId, {
      agentPackageId: packageForm.agentPackageId,
      expireTime: packageForm.expireTime || null
    })
    if (res.data && res.data.code === 200) {
      ElMessage.success('套餐修改成功')
      packageDialogVisible.value = false
      fetchList()
    } else {
      ElMessage.error(res.data?.message || '套餐修改失败')
    }
  } catch (error) {
    console.error('套餐修改失败:', error)
    ElMessage.error(error?.message || '套餐修改失败')
  } finally {
    submitLoading.value = false
  }
}

// 用户基础信息
const openDetailDialog = async (row) => {
  detailDialogVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    const res = await getUserDetail(row.userId)
    if (res.data && res.data.code === 200) {
      detail.value = res.data.data
    } else {
      ElMessage.error(res.data?.message || '获取用户基础信息失败')
    }
  } catch (error) {
    console.error('获取用户基础信息失败:', error)
    ElMessage.error('获取用户基础信息失败')
  } finally {
    detailLoading.value = false
  }
}

onMounted(() => {
  fetchList()
})
</script>

<style lang="scss" scoped>
.agent-container {
  padding: 20px;

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;

    span {
      font-size: 16px;
      font-weight: bold;
    }
  }

  .search-form {
    margin-bottom: 6px;
  }

  .user-cell {
    display: flex;
    align-items: center;
    gap: 8px;

    .user-cell-text {
      min-width: 0;

      .user-nickname {
        font-weight: 500;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }

      .user-username {
        font-size: 12px;
        color: #909399;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }
    }
  }

  .card-count {
    font-size: 12px;
    line-height: 1.6;

    .highlight {
      color: #409eff;
      font-weight: bold;
    }
  }

  .text-muted {
    color: #909399;
  }

  .form-tip {
    font-size: 12px;
    color: #999;
    line-height: 1.5;
    margin-top: 4px;
  }

  .pagination-container {
    margin-top: 16px;
    display: flex;
    justify-content: flex-end;
  }
}
</style>
