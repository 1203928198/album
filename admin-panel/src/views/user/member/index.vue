<!--
 * 管理端-会员云空间：用户套餐管理
 * 查看用户基础信息与当前会员套餐，支持修改用户套餐 / 取消会员。
 * 用户全量基础信息详情复用 /admin/user/{userId}（AdminUserController）。
-->
<template>
  <div class="member-user-container">
    <el-card class="box-card">
      <template #header>
        <div class="card-header">
          <span>会员云空间</span>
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
          <el-checkbox v-model="searchForm.onlyVip">仅看VIP</el-checkbox>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="userId" label="ID" width="80" />
        <el-table-column label="用户" min-width="160">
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
        <el-table-column prop="phone" label="手机号" width="130">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column label="会员状态" width="100">
          <template #default="{ row }">
            <el-tag :type="isVipValid(row) ? 'success' : 'info'" size="small">
              {{ isVipValid(row) ? 'VIP' : (row.isVip === 1 ? '已过期' : '普通') }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="当前套餐" min-width="140">
          <template #default="{ row }">
            <span v-if="row.packageName">{{ row.packageName }}</span>
            <span v-else class="text-muted">无</span>
          </template>
        </el-table-column>
        <el-table-column prop="packageLevel" label="套餐等级" width="90">
          <template #default="{ row }">{{ row.packageLevel ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="VIP到期时间" width="170">
          <template #default="{ row }">
            <span v-if="row.vipExpireTime">{{ formatTime(row.vipExpireTime) }}</span>
            <span v-else class="text-muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="注册时间" width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" link @click="openPackageDialog(row)">修改套餐</el-button>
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

    <!-- 修改套餐弹框 -->
    <el-dialog v-model="packageDialogVisible" title="修改用户套餐" width="520px" :close-on-click-modal="false">
      <el-form ref="packageFormRef" :model="packageForm" label-width="100px">
        <el-form-item label="用户">
          <span>{{ currentUser?.nickname || currentUser?.username || '-' }}（ID: {{ currentUser?.userId }}）</span>
        </el-form-item>
        <el-form-item label="当前套餐">
          <span v-if="currentUser?.packageName">
            {{ currentUser.packageName }}，到期 {{ formatTime(currentUser.vipExpireTime) || '无' }}
          </span>
          <span v-else class="text-muted">普通用户</span>
        </el-form-item>
        <el-form-item label="目标套餐" required>
          <el-select v-model="packageForm.packageId" placeholder="请选择套餐" style="width: 100%;">
            <el-option label="取消会员" :value="0" />
            <el-option
              v-for="item in packageOptions"
              :key="item.id"
              :label="`${item.packageName}（¥${item.price} / ${item.validDays}天）`"
              :value="item.id"
            />
          </el-select>
          <div class="form-tip">选择「取消会员」将把用户标记为普通用户并清空套餐。</div>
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
            留空时：用户会员仍在有效期则保留原到期时间；已过期/无会员则按「当前时间 + 套餐有效期」自动计算。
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
 * 管理端-会员云空间页面脚本（BUG-35）
 */
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  getMemberUserList,
  updateMemberUserPackage,
  getUserDetail,
  getAdminPackageList
} from '@/api'

// 搜索与分页
const searchForm = reactive({ keyword: '', onlyVip: false })
const pagination = reactive({ page: 1, pageSize: 10, total: 0 })
const loading = ref(false)
const list = ref([])

// 套餐选项（启用中的会员套餐）
const packageOptions = ref([])

// 修改套餐弹框
const packageDialogVisible = ref(false)
const submitLoading = ref(false)
const currentUser = ref(null)
const packageForm = reactive({ packageId: null, expireTime: null })
const packageFormRef = ref(null)

// 基础信息弹框
const detailDialogVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)

const isVipValid = (row) => {
  if (row.isVip !== 1) return false
  if (!row.vipExpireTime) return true
  return new Date(row.vipExpireTime.replace(' ', 'T')).getTime() > Date.now()
}

const formatTime = (t) => {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 19)
}

const fetchList = async () => {
  loading.value = true
  try {
    const res = await getMemberUserList({
      keyword: searchForm.keyword || undefined,
      onlyVip: searchForm.onlyVip || undefined,
      page: pagination.page,
      pageSize: pagination.pageSize
    })
    if (res.data && res.data.code === 200) {
      list.value = res.data.data?.items || []
      pagination.total = res.data.data?.total || 0
    } else {
      ElMessage.error(res.data?.message || '获取用户会员列表失败')
    }
  } catch (error) {
    console.error('获取用户会员列表失败:', error)
    ElMessage.error('获取用户会员列表失败')
  } finally {
    loading.value = false
  }
}

const fetchPackageOptions = async () => {
  if (packageOptions.value.length > 0) return
  try {
    const res = await getAdminPackageList({ page: 1, limit: 100, status: 1 })
    if (res.data && res.data.code === 200) {
      packageOptions.value = res.data.data?.items || []
    }
  } catch (error) {
    console.error('获取会员套餐列表失败:', error)
  }
}

const handleSearch = () => {
  pagination.page = 1
  fetchList()
}

const resetSearch = () => {
  searchForm.keyword = ''
  searchForm.onlyVip = false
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

const openPackageDialog = async (row) => {
  currentUser.value = row
  packageForm.packageId = row.packageId || 0
  packageForm.expireTime = null
  packageDialogVisible.value = true
  fetchPackageOptions()
}

const submitPackage = async () => {
  if (packageForm.packageId === null || packageForm.packageId === undefined) {
    ElMessage.warning('请选择目标套餐')
    return
  }
  submitLoading.value = true
  try {
    const res = await updateMemberUserPackage(currentUser.value.userId, {
      packageId: packageForm.packageId,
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
.member-user-container {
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
    margin-top: 20px;
    display: flex;
    justify-content: flex-end;
  }
}
</style>
