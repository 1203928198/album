<template>
  <div class="deal-users">
    <!-- 筛选：dateType 快捷 + 自定义范围（成交用户按支付时间窗口统计） -->
    <el-card shadow="never" class="filter-card">
      <div class="filter-bar">
        <div class="filter-left">
          <el-button-group>
            <el-button
              v-for="t in quickTypes"
              :key="t.value"
              :type="dateType === t.value ? 'primary' : ''"
              @click="onQuick(t.value)"
            >{{ t.label }}</el-button>
            <el-button
              :type="dateType === 'custom' ? 'primary' : ''"
              @click="onCustom"
            >自定义</el-button>
          </el-button-group>
          <el-date-picker
            v-if="showDatePicker"
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            class="date-range-picker"
            @change="onRangeChange"
          />
          <el-button :icon="Refresh" circle plain @click="fetchData" title="刷新" />
        </div>
        <div class="filter-hint">统计范围：{{ rangeText }}（共 {{ total }} 位成交用户）</div>
      </div>
    </el-card>

    <el-card shadow="never" v-loading="loading">
      <el-table :data="list" style="width: 100%">
        <el-table-column prop="userId" label="用户ID" width="110" align="center">
          <template #default="scope">{{ scope.row.userId ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="用户" min-width="200">
          <template #default="scope">
            <div class="user-cell">
              <el-avatar
                :size="36"
                :src="scope.row.avatarUrl || ''"
                class="user-avatar"
              >
                <el-icon><UserFilled /></el-icon>
              </el-avatar>
              <span class="user-nickname">{{ scope.row.nickname || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="140" align="center">
          <template #default="scope">{{ scope.row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column prop="orderCount" label="销售订单" width="100" align="right">
          <template #default="scope">{{ formatInt(scope.row.orderCount) }}</template>
        </el-table-column>
        <el-table-column prop="payAmount" label="成交金额(元)" width="140" align="right">
          <template #default="scope">{{ formatMoney(scope.row.payAmount) }}</template>
        </el-table-column>
        <el-table-column prop="pendingShipment" label="待发货" width="95" align="right">
          <template #default="scope">{{ formatInt(scope.row.pendingShipment) }}</template>
        </el-table-column>
        <el-table-column prop="shipped" label="已发货" width="95" align="right">
          <template #default="scope">{{ formatInt(scope.row.shipped) }}</template>
        </el-table-column>
        <el-table-column prop="afterSalesCount" label="售后" width="90" align="right">
          <template #default="scope">{{ formatInt(scope.row.afterSalesCount) }}</template>
        </el-table-column>
        <el-table-column prop="refundAmount" label="退款(元)" width="130" align="right">
          <template #default="scope">{{ formatMoney(scope.row.refundAmount) }}</template>
        </el-table-column>
        <el-table-column prop="profitAmount" label="利润(元)" width="130" align="right">
          <template #default="scope">{{ formatMoney(scope.row.profitAmount) }}</template>
        </el-table-column>
        <el-table-column prop="firstPayTime" label="首次支付时间" width="175" align="center">
          <template #default="scope">{{ scope.row.firstPayTime || '-' }}</template>
        </el-table-column>
        <el-table-column prop="lastPayTime" label="最近支付时间" width="175" align="center">
          <template #default="scope">{{ scope.row.lastPayTime || '-' }}</template>
        </el-table-column>
        <template #empty>
          <el-empty description="该时间范围内暂无成交用户数据" :image-size="90" />
        </template>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="fetchData"
          @size-change="onSizeChange"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { Refresh, UserFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getDealUsers } from '@/api'
import { useDateRange } from './useDateRange'

const {
  quickTypes,
  dateType,
  showDatePicker,
  dateRange,
  selectQuick,
  openCustomPicker,
  applyCustomRange,
  buildParams
} = useDateRange('last7days')

const loading = ref(false)
const page = ref(1)
const size = ref(10)
const total = ref(0)
const list = ref([])

const onQuick = (type) => {
  selectQuick(type)
  page.value = 1
  fetchData()
}

const onCustom = () => {
  openCustomPicker()
}

const onRangeChange = (val) => {
  if (applyCustomRange(val)) {
    page.value = 1
    fetchData()
  }
}

const onSizeChange = () => {
  page.value = 1
  fetchData()
}

const rangeText = computed(() => {
  const labelMap = { today: '今日', yesterday: '昨日', last7days: '近7日', last30days: '近30日' }
  if (dateType.value === 'custom' && dateRange.value && dateRange.value.length === 2) {
    return `${dateRange.value[0]} ~ ${dateRange.value[1]}`
  }
  return labelMap[dateType.value] || dateType.value
})

const formatMoney = (value) => {
  if (value === undefined || value === null || value === '') return '¥0.00'
  const num = Number(value)
  if (Number.isNaN(num)) return '¥0.00'
  return '¥' + num.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

const formatInt = (value) => {
  if (value === undefined || value === null || value === '') return '0'
  const num = Number(value)
  if (Number.isNaN(num)) return '0'
  return num.toLocaleString('zh-CN')
}

const fetchData = async () => {
  loading.value = true
  try {
    const params = buildParams()
    params.page = page.value
    params.size = size.value
    const res = await getDealUsers(params)
    const body = res && res.data
    if (!body || body.code !== 200) {
      throw new Error((body && body.message) || '数据格式异常')
    }
    const data = body.data || {}
    list.value = Array.isArray(data.list) ? data.list : []
    total.value = Number(data.total) || 0
  } catch (err) {
    console.error('获取成交用户失败:', err)
    list.value = []
    total.value = 0
    ElMessage.error('获取成交用户失败：' + (err && err.message ? err.message : '网络异常'))
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchData()
})
</script>

<style lang="scss" scoped>
.deal-users {
  .filter-card {
    margin-bottom: 16px;

    .filter-bar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      flex-wrap: wrap;
      gap: 10px;

      .filter-left {
        display: flex;
        align-items: center;
        gap: 12px;
        flex-wrap: wrap;

        .date-range-picker {
          width: 260px;
        }
      }

      .filter-hint {
        color: #909399;
        font-size: 13px;
      }
    }
  }

  .user-cell {
    display: flex;
    align-items: center;
    gap: 10px;

    .user-avatar {
      flex-shrink: 0;
      background: #e6ebf5;
    }

    .user-nickname {
      color: #303133;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
  }

  .pagination-wrap {
    display: flex;
    justify-content: flex-end;
    margin-top: 16px;
  }
}
</style>
