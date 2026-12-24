<template>
  <div class="hot-products">
    <!-- 筛选：dateType 快捷 + 自定义范围 + 排序（时间范围/排序/分页三件套，需求13） -->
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
          <span class="topn-label">排序</span>
          <el-select v-model="sortBy" class="sort-select" @change="onSortChange">
            <el-option
              v-for="opt in sortOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
          <el-button :icon="Refresh" circle plain @click="fetchData" title="刷新" />
        </div>
        <div class="filter-hint">
          统计范围：{{ rangeText }}
          <template v-if="loading">（加载中...）</template>
          <template v-else>（共 {{ total }} 个商品）</template>
        </div>
      </div>
    </el-card>

    <el-card shadow="never" v-loading="loading">
      <el-table :data="list" style="width: 100%">
        <el-table-column label="排名" width="70" align="center">
          <template #default="scope">
            <span
              class="rank-no"
              :class="{
                'rank-first': rankOf(scope.$index) === 1,
                'rank-second': rankOf(scope.$index) === 2,
                'rank-third': rankOf(scope.$index) === 3
              }"
            >{{ rankOf(scope.$index) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="productId" label="商品ID" width="100" align="center">
          <template #default="scope">{{ scope.row.productId ?? '-' }}</template>
        </el-table-column>
        <el-table-column label="商品" min-width="260">
          <template #default="scope">
            <div class="product-cell">
              <el-image
                v-if="scope.row.productImage"
                :src="scope.row.productImage"
                fit="cover"
                class="product-img"
                :preview-src-list="[scope.row.productImage]"
                preview-teleported
              />
              <div v-else class="product-img product-img-placeholder">
                <el-icon><Picture /></el-icon>
              </div>
              <span class="product-name">{{ scope.row.productName || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="规格" min-width="150">
          <template #default="scope">{{ scope.row.productSpec || '-' }}</template>
        </el-table-column>
        <el-table-column label="销量(件)" prop="salesQuantity" width="130" align="right">
          <template #default="scope">{{ formatInt(scope.row.salesQuantity) }}</template>
        </el-table-column>
        <el-table-column label="销售额(元)" prop="salesAmount" width="160" align="right">
          <template #default="scope">{{ formatMoney(scope.row.salesAmount) }}</template>
        </el-table-column>
        <el-table-column label="订单数" prop="orderCount" width="120" align="right">
          <template #default="scope">{{ formatInt(scope.row.orderCount) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130" align="center" fixed="right">
          <template #default="scope">
            <el-button type="primary" link @click="openDealUsers(scope.row)">交易用户</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="该时间范围内暂无热销商品数据" :image-size="90" />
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

    <!-- 交易用户抽屉：某商品的去重买家数 + 买家明细（需求13“交易用户查看/计算”） -->
    <el-drawer
      v-model="drawerVisible"
      :title="drawerTitle"
      size="62%"
      class="deal-users-drawer"
    >
      <div v-loading="dealLoading" class="drawer-body">
        <el-alert
          v-if="!dealLoading && !dealError"
          type="info"
          :closable="false"
          show-icon
          class="drawer-alert"
        >
          <template #title>该商品交易用户（去重买家数）：{{ dealTotal }} 位</template>
          <div class="drawer-alert-body">
            统计范围：{{ rangeText }}；口径：窗口内已支付订单中买过该商品的去重买家（order_info.user_id），
            金额/件数只统计该商品本身
          </div>
        </el-alert>

        <el-alert
          v-if="dealError"
          type="error"
          :closable="false"
          show-icon
          class="drawer-alert"
        >
          <template #title>交易用户加载失败</template>
          <div class="drawer-alert-body">{{ dealError }}</div>
        </el-alert>

        <el-table v-if="!dealError" :data="dealList" style="width: 100%">
          <el-table-column prop="userId" label="用户ID" width="110" align="center">
            <template #default="scope">{{ scope.row.userId ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="用户" min-width="180">
            <template #default="scope">
              <div class="user-cell">
                <el-avatar :size="32" :src="scope.row.avatarUrl || ''" class="user-avatar">
                  <el-icon><UserFilled /></el-icon>
                </el-avatar>
                <span class="user-nickname">{{ scope.row.nickname || '-' }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="phone" label="手机号" width="140" align="center">
            <template #default="scope">{{ scope.row.phone || '-' }}</template>
          </el-table-column>
          <el-table-column label="成交订单" prop="orderCount" width="100" align="right">
            <template #default="scope">{{ formatInt(scope.row.orderCount) }}</template>
          </el-table-column>
          <el-table-column label="成交件数" prop="salesQuantity" width="100" align="right">
            <template #default="scope">{{ formatInt(scope.row.salesQuantity) }}</template>
          </el-table-column>
          <el-table-column label="成交额(元)" prop="salesAmount" width="130" align="right">
            <template #default="scope">{{ formatMoney(scope.row.salesAmount) }}</template>
          </el-table-column>
          <el-table-column prop="firstPayTime" label="首次支付" width="170" align="center">
            <template #default="scope">{{ scope.row.firstPayTime || '-' }}</template>
          </el-table-column>
          <el-table-column prop="lastPayTime" label="最近支付" width="170" align="center">
            <template #default="scope">{{ scope.row.lastPayTime || '-' }}</template>
          </el-table-column>
          <template #empty>
            <el-empty description="该商品的交易用户为空" :image-size="90" />
          </template>
        </el-table>

        <div v-if="!dealError" class="pagination-wrap">
          <el-pagination
            v-model:current-page="dealPage"
            v-model:page-size="dealSize"
            :total="dealTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            background
            small
            @current-change="fetchDealUsers"
            @size-change="onDealSizeChange"
          />
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { Refresh, Picture, UserFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getHotProductsPage, getHotProductDealUsers } from '@/api'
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

const sortOptions = [
  { label: '成交额', value: 'salesAmount' },
  { label: '销量', value: 'salesQuantity' },
  { label: '订单数', value: 'orderCount' }
]

const loading = ref(false)
const sortBy = ref('salesAmount')
const page = ref(1)
const size = ref(10)
const total = ref(0)
const list = ref([])

// 交易用户抽屉
const drawerVisible = ref(false)
const drawerTitle = ref('交易用户')
const dealLoading = ref(false)
const dealError = ref('')
const dealTotal = ref(0)
const dealPage = ref(1)
const dealSize = ref(10)
const dealList = ref([])
const currentProductId = ref(null)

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

const onSortChange = () => {
  page.value = 1
  fetchData()
}

const onSizeChange = () => {
  page.value = 1
  fetchData()
}

const onDealSizeChange = () => {
  dealPage.value = 1
  fetchDealUsers()
}

const rangeText = computed(() => {
  const labelMap = { today: '今日', yesterday: '昨日', last7days: '近7日', last30days: '近30日' }
  if (dateType.value === 'custom' && dateRange.value && dateRange.value.length === 2) {
    return `${dateRange.value[0]} ~ ${dateRange.value[1]}`
  }
  return labelMap[dateType.value] || dateType.value
})

/** 分页后的全局排名（第2页第1行 = size+1 名） */
const rankOf = (index) => (page.value - 1) * size.value + index + 1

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
    params.sortBy = sortBy.value
    params.page = page.value
    params.size = size.value
    const res = await getHotProductsPage(params)
    const body = res && res.data
    if (!body || body.code !== 200) {
      throw new Error((body && body.message) || '数据格式异常')
    }
    const data = body.data || {}
    list.value = Array.isArray(data.list) ? data.list : []
    total.value = Number(data.total) || 0
  } catch (err) {
    console.error('获取热销商品失败:', err)
    list.value = []
    total.value = 0
    ElMessage.error('获取热销商品失败：' + (err && err.message ? err.message : '网络异常'))
  } finally {
    loading.value = false
  }
}

/** 打开某商品的交易用户抽屉（去重买家数 = dealTotal） */
const openDealUsers = (row) => {
  currentProductId.value = row && row.productId ? row.productId : null
  drawerTitle.value = `交易用户 · ${(row && row.productName) || '商品'}${currentProductId.value ? ` #${currentProductId.value}` : ''}`
  dealPage.value = 1
  dealList.value = []
  dealTotal.value = 0
  dealError.value = ''
  drawerVisible.value = true
  fetchDealUsers()
}

const fetchDealUsers = async () => {
  if (!currentProductId.value) {
    dealError.value = '该行没有商品ID，无法查看交易用户'
    return
  }
  dealLoading.value = true
  dealError.value = ''
  try {
    const params = buildParams()
    params.productId = currentProductId.value
    params.page = dealPage.value
    params.size = dealSize.value
    const res = await getHotProductDealUsers(params)
    const body = res && res.data
    if (!body || body.code !== 200) {
      throw new Error((body && body.message) || '数据格式异常')
    }
    const data = body.data || {}
    dealList.value = Array.isArray(data.list) ? data.list : []
    dealTotal.value = Number(data.total) || 0
  } catch (err) {
    console.error('获取商品交易用户失败:', err)
    dealList.value = []
    dealTotal.value = 0
    dealError.value = err && err.message ? err.message : '网络异常'
  } finally {
    dealLoading.value = false
  }
}

onMounted(() => {
  fetchData()
})
</script>

<style lang="scss" scoped>
.hot-products {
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

        .topn-label {
          font-size: 13px;
          color: #606266;
        }

        .sort-select {
          width: 130px;
        }
      }

      .filter-hint {
        color: #909399;
        font-size: 13px;
      }
    }
  }

  .product-cell {
    display: flex;
    align-items: center;
    gap: 10px;

    .product-img {
      width: 48px;
      height: 48px;
      border-radius: 6px;
      flex-shrink: 0;
      display: inline-flex;
    }

    .product-img-placeholder {
      background: #f5f7fa;
      justify-content: center;
      align-items: center;
      color: #c0c4cc;
      font-size: 20px;
    }

    .product-name {
      color: #303133;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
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

  .drawer-body {
    .drawer-alert {
      margin-bottom: 12px;

      .drawer-alert-body {
        color: #909399;
        font-size: 13px;
        line-height: 1.6;
      }
    }
  }

  .pagination-wrap {
    display: flex;
    justify-content: flex-end;
    margin-top: 16px;
  }

  .rank-no {
    display: inline-block;
    width: 22px;
    height: 22px;
    line-height: 22px;
    border-radius: 50%;
    background: #f0f2f5;
    color: #606266;
    font-weight: 600;
    text-align: center;

    &.rank-first {
      background: #f56c6c;
      color: #fff;
    }

    &.rank-second {
      background: #e6a23c;
      color: #fff;
    }

    &.rank-third {
      background: #67c23a;
      color: #fff;
    }
  }
}
</style>
