<template>
  <div class="ocr-stats-container">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>转存OCR识别统计</span>
          <el-button :loading="overviewLoading" @click="loadAll">刷新</el-button>
        </div>
      </template>

      <el-alert v-if="overviewError" :title="overviewError" type="error" :closable="false" show-icon />
      <div v-loading="overviewLoading" element-loading-text="统计加载中...">
      <el-row :gutter="12" class="stat-row">
        <el-col :span="8">
          <div class="stat-box">
            <div class="stat-label">总识别任务</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(overview.taskCount) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="stat-box">
            <div class="stat-label">已识别</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(overview.recognized) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="stat-box danger">
            <div class="stat-label">识别失败</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(overview.failed) : '—' }}</div>
          </div>
        </el-col>
      </el-row>

      <el-row :gutter="12" class="stat-row">
        <el-col :span="6">
          <div class="stat-box">
            <div class="stat-label">屏蔽图片联系方式（待识别）</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(ocrTypeStats.imageContactMask) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="stat-box">
            <div class="stat-label">自动转存（待识别）</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(typeStats.autoTransfer) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="stat-box">
            <div class="stat-label">一键转存（待识别）</div>
            <div class="stat-value">{{ overviewReady && typeStats.singleTransfer != null ? formatNumber(typeStats.singleTransfer) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="stat-box">
            <div class="stat-label">批量转存（待识别）</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(typeStats.batchTransfer) : '—' }}</div>
          </div>
        </el-col>
      </el-row>

      <!-- 图片联系方式待识别统计已移至第二排，原分类统计行保留代码并暂停展示。
      <el-row :gutter="12" class="stat-row">
        <el-col :span="4">
          <div class="stat-box">
            <div class="stat-label">识别联系商品（待识别）</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(ocrTypeStats.contactProduct) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="4">
          <div class="stat-box">
            <div class="stat-label">描述价格屏蔽（待识别）</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(ocrTypeStats.descPriceMask) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="4">
          <div class="stat-box">
            <div class="stat-label">描述价格提取（待识别）</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(ocrTypeStats.descPriceExtract) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="4">
          <div class="stat-box">
            <div class="stat-label">屏蔽描述联系方式（待识别）</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(ocrTypeStats.descContactMask) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="4">
          <div class="stat-box">
            <div class="stat-label">屏蔽图片联系方式（待识别）</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(ocrTypeStats.imageContactMask) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="4">
          <div class="stat-box">
            <div class="stat-label">合计（待识别）</div>
            <div class="stat-value">{{ overviewReady ? formatNumber(ocrTypeStats.total) : '—' }}</div>
          </div>
        </el-col>
      </el-row>
      -->

      <!-- 暂停显示图片维度的三个统计项，保留原代码。
      <el-row :gutter="12" class="stat-row">
        <el-col :span="8">
          <div class="stat-box">
            <div class="stat-label">图片OCR调用量</div>
            <div class="stat-value">{{ overviewReady && overview.imageCallCount != null ? formatNumber(overview.imageCallCount) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="stat-box">
            <div class="stat-label">图片识别成功</div>
            <div class="stat-value">{{ overviewReady && overview.imageRecognized != null ? formatNumber(overview.imageRecognized) : '—' }}</div>
          </div>
        </el-col>
        <el-col :span="8">
          <div class="stat-box danger">
            <div class="stat-label">图片识别失败</div>
            <div class="stat-value">{{ overviewReady && overview.imageFailed != null ? formatNumber(overview.imageFailed) : '—' }}</div>
          </div>
        </el-col>
      </el-row>
      -->
      </div>

      <el-tabs v-model="activeTab" class="ocr-tabs" @tab-change="loadActiveTab">
        <el-tab-pane label="用户列表" name="users">
          <div class="table-toolbar">
            <div class="filter-group">
              <el-input
                v-model="userQuery.keyword"
                placeholder="用户ID/用户名/昵称/手机"
                clearable
                style="width: 240px"
                @keyup.enter="searchUsers"
              />
            </div>
            <div class="filter-group">
              <el-select
                v-model="userQuery.status"
                clearable
                placeholder="用户状态"
                style="width: 140px"
              >
                <el-option label="全部" value="all" />
                <el-option label="有识别失败" value="has_failed" />
                <el-option label="有待识别" value="has_pending" />
                <el-option label="部分识别" value="partial" />
                <el-option label="全部已识别" value="all_recognized" />
              </el-select>
            </div>
            <div class="filter-group">
              <el-date-picker
                v-model="userQuery.dateRange"
                type="daterange"
                range-separator="至"
                start-placeholder="开始日期"
                end-placeholder="结束日期"
                value-format="YYYY-MM-DD"
                style="width: 260px"
              />
            </div>
            <div class="filter-group">
              <el-button type="primary" :loading="userLoading" @click="searchUsers">查询</el-button>
              <el-button @click="resetUserQuery">重置</el-button>
            </div>
          </div>

          <el-table :data="userRows" border v-loading="userLoading">
            <el-table-column prop="userId" label="用户ID" width="100" />
            <el-table-column label="头像" width="70">
              <template #default="{ row }">
                <el-avatar :size="34" :src="resolveAssetUrl(row.avatar)">
                  {{ (row.username || '?').charAt(0) }}
                </el-avatar>
              </template>
            </el-table-column>
            <el-table-column prop="username" label="用户名" min-width="120" show-overflow-tooltip />
            <el-table-column prop="nickname" label="昵称" min-width="120" show-overflow-tooltip />
            <el-table-column prop="phone" label="手机号" min-width="130" />
            <el-table-column prop="pendingProducts" label="待识别" width="100">
              <template #default="{ row }">
                <span class="warning">{{ formatNumber(row.pendingProducts) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="recognizedProducts" label="已识别" width="100" />
            <el-table-column prop="failedProducts" label="识别失败" width="110">
              <template #default="{ row }">
                <span :class="{ 'danger': Number(row.failedProducts) > 0 }">{{ formatNumber(row.failedProducts) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="用户识别状态" width="120">
              <template #default="{ row }">
                <el-tag :type="getUserStatusType(row.status)">{{ getUserStatusText(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="lastRecognizeTime" label="最近识别" min-width="160">
              <template #default="{ row }">{{ formatTime(row.lastRecognizeTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="primary" @click="viewUserProducts(row)">查看商品</el-button>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty :description="userError ? '统计加载失败，请重试' : '暂无转存OCR识别记录'" :image-size="90" />
            </template>
          </el-table>

          <div class="pagination-container">
            <el-pagination
              background
              layout="total, sizes, prev, pager, next, jumper"
              v-model:current-page="userQuery.page"
              v-model:page-size="userQuery.size"
              :page-sizes="[10, 20, 50, 100]"
              :pager-count="5"
              :total="userTotal"
              :disabled="userLoading"
              @current-change="loadUsers"
              @size-change="handleUserSizeChange"
            />
          </div>
        </el-tab-pane>
        <el-tab-pane label="商品列表" name="products">
          <div class="table-toolbar">
            <div class="filter-group">
              <el-input
                v-model="productQuery.productId"
                placeholder="商品ID（精确匹配）"
                clearable
                style="width: 180px"
                @keyup.enter="searchProducts"
              />
              <el-input
                v-model="productQuery.productName"
                placeholder="商品名"
                clearable
                style="width: 200px"
                @keyup.enter="searchProducts"
              />
              <el-input
                v-model="productQuery.description"
                placeholder="描述"
                clearable
                style="width: 240px"
                @keyup.enter="searchProducts"
              />
            </div>
            <div class="filter-group">
              <el-input
                v-model="productQuery.userId"
                placeholder="用户ID"
                clearable
                style="width: 120px"
                @keyup.enter="searchProducts"
              />
            </div>
            <div class="filter-group">
              <el-select
                v-model="productQuery.productType"
                clearable
                placeholder="商品类型"
                style="width: 140px"
              >
                <el-option label="一键转存" value="single_transfer" />
                <el-option label="批量转存" value="batch_transfer" />
                <el-option label="自动转存" value="auto_transfer" />
              </el-select>
            </div>
            <div class="filter-group">
              <el-select
                v-model="productQuery.ocrType"
                clearable
                placeholder="识别类型"
                style="width: 160px"
              >
                <el-option label="识别联系商品" value="contact_product" />
                <el-option label="描述价格屏蔽" value="desc_price_mask" />
                <el-option label="描述价格提取" value="desc_price_extract" />
                <el-option label="屏蔽描述联系方式" value="desc_contact_mask" />
                <el-option label="屏蔽图片联系方式" value="image_contact_mask" />
              </el-select>
            </div>
            <div class="filter-group">
              <el-button type="primary" :loading="productLoading" @click="searchProducts">查询</el-button>
              <el-button @click="resetProductQuery">重置</el-button>
            </div>
          </div>

          <el-table :data="productRows" border v-loading="productLoading">
            <el-table-column prop="productId" label="商品ID" width="100" />
            <el-table-column label="商品描述" min-width="200" show-overflow-tooltip>
              <template #default="{ row }">
                <span :title="row.description">{{ row.description || '-' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="商品图片" width="90">
              <template #default="{ row }">
                <el-image
                  v-if="row.coverImage || row.image || row.coverUrl"
                  :src="resolveAssetUrl(row.coverImage || row.image || row.coverUrl)"
                  fit="cover"
                  :preview-src-list="[resolveAssetUrl(row.coverImage || row.image || row.coverUrl)]"
                  preview-teleported
                  class="product-thumb"
                />
                <span v-else class="no-image">-</span>
              </template>
            </el-table-column>
            <el-table-column label="商品链接" min-width="240" show-overflow-tooltip>
              <template #default="{ row }">

                <div class="product-links">
                  <el-link
                    v-if="resolveProductLink(row)"
                    :href="resolveProductLink(row).href"
                    target="_blank"
                    rel="noopener noreferrer"
                    type="primary"
                    :title="resolveProductLink(row).text"
                  >原商品链接</el-link>
                  <span v-else class="no-image">原链接未取得</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="userId" label="用户ID" width="90" />
            <el-table-column label="头像" width="64">
              <template #default="{ row }">
                <el-avatar :size="28" :src="resolveAssetUrl(row.userAvatar || row.avatar)">
                  {{ (row.username || '?').charAt(0) }}
                </el-avatar>
              </template>
            </el-table-column>
            <el-table-column prop="username" label="用户名" min-width="120" show-overflow-tooltip />
            <el-table-column label="商品类型" width="130">
              <template #default="{ row }">
                <el-tag :type="getProductTypeTag(row.productType)">{{ getProductTypeText(row.productType) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="识别类型" width="150">
              <template #default="{ row }">
                <el-tag :type="getOcrTypeTag(row.ocrType)">{{ getOcrTypeText(row.ocrType) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="识别状态" width="100">
              <template #default="{ row }">
                <el-tag :type="getOcrStatusTag(row.ocrStatus)">{{ getOcrStatusText(row.ocrStatus) }}</el-tag>
              </template>
            </el-table-column>

            <el-table-column label="识别结果" width="110" fixed="right">
              <template #default="{ row }">
                <el-button type="primary" link @click="viewResult(row)">查看结果</el-button>
              </template>
            </el-table-column>
            <el-table-column prop="updateTime" label="更新时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
            </el-table-column>
            <template #empty>
              <el-empty :description="productError ? '统计加载失败，请重试' : '暂无转存OCR识别记录'" :image-size="90" />
            </template>
          </el-table>

          <div class="pagination-container">
            <el-pagination
              background
              layout="total, sizes, prev, pager, next, jumper"
              v-model:current-page="productQuery.page"
              v-model:page-size="productQuery.size"
              :page-sizes="[10, 20, 50, 100]"
              :pager-count="5"
              :total="productTotal"
              :disabled="productLoading"
              @current-change="loadProducts"
              @size-change="handleProductSizeChange"
            />
          </div>
        </el-tab-pane>
        <el-tab-pane label="使用趋势" name="trend">
          <div class="table-toolbar">
            <div class="filter-group">
              <el-date-picker
                v-model="trendQuery.dateRange"
                type="daterange"
                range-separator="至"
                start-placeholder="开始日期"
                end-placeholder="结束日期"
                value-format="YYYY-MM-DD"
                style="width: 260px"
              />
            </div>
            <div class="filter-group">
              <el-radio-group v-model="trendQuery.granularity" size="default">
                <el-radio-button label="day">按日</el-radio-button>
                <el-radio-button label="hour">按小时</el-radio-button>
              </el-radio-group>
            </div>
            <div class="filter-group">
              <el-button type="primary" :loading="trendLoading" @click="loadTrend">查询</el-button>
            </div>
          </div>

          <el-row :gutter="12" class="stat-row">
            <el-col :span="6">
              <div class="stat-box">
                <div class="stat-label">期间识别任务</div>
                <div class="stat-value">{{ trendReady ? formatNumber(trendSummary.total) : '—' }}</div>
              </div>
            </el-col>
            <el-col :span="6">
              <div class="stat-box">
                <div class="stat-label">期间已识别</div>
                <div class="stat-value hit-number">{{ trendReady ? formatNumber(trendSummary.hit) : '—' }}</div>
              </div>
            </el-col>
            <el-col :span="6">
              <div class="stat-box">
                <div class="stat-label">期间失败</div>
                <div class="stat-value" :class="{ 'fail-number': Number(trendSummary.fail) > 0 }">
                  {{ trendReady ? formatNumber(trendSummary.fail) : '—' }}
                </div>
              </div>
            </el-col>
            <el-col :span="6">
              <div class="stat-box">
                <div class="stat-label">期间失败率</div>
                <div class="stat-value">{{ trendReady ? trendSummary.failRate + '%' : '—' }}</div>
              </div>
            </el-col>
          </el-row>

          <el-alert v-if="trendError" type="error" :closable="false" :title="trendError" />
          <div v-loading="trendLoading" ref="chartRef" class="trend-chart"></div>
        </el-tab-pane>
      </el-tabs>

      <el-dialog v-model="resultVisible" title="识别结果" width="min(860px, 95vw)" destroy-on-close>
        <div v-loading="resultLoading"><OcrResultDetails v-if="selectedResult" :row="selectedResult" /></div>
        <template #footer>
          <el-button @click="resultVisible = false">关闭</el-button>
        </template>
      </el-dialog>
    </el-card>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'
import { getTransferOcrStatsQuery, getTransferOcrStatsTrend, getTransferOcrStatsOverview, getTransferOcrStatsProducts } from '@/api'
import { resolveAssetUrl } from '@/utils'
import { getTransferOcrStatsResults } from '@/api'
import OcrResultDetails from '../ocr-stats/OcrResultDetails.vue'


const overviewLoading = ref(false)
const trendLoading = ref(false)
let overviewRequestId = 0
const userLoading = ref(false)
const productLoading = ref(false)
const activeTab = ref('users')

const overview = ref({})
const overviewReady = ref(false)
const overviewError = ref('')
const resultLoading = ref(false)
const userError = ref('')
const productError = ref('')
const trendError = ref('')
const trendReady = ref(false)
const userRows = ref([])
const userTotal = ref(0)
const productRows = ref([])
const productTotal = ref(0)
const resultVisible = ref(false)
const selectedResult = ref(null)

let resultRequestId = 0
async function viewResult(row) {
  const requestId = ++resultRequestId
  selectedResult.value = { ...row, resultRecords: [] }
  resultVisible.value = true
  resultLoading.value = true
  try {
    const response = await getTransferOcrStatsResults(row.ocrTaskId)
    if (requestId === resultRequestId && resultVisible.value && selectedResult.value?.ocrTaskId === row.ocrTaskId) {
      selectedResult.value = { ...row, resultRecords: response?.data?.data?.resultRecords || [] }
    }
  } catch (error) { ElMessage.error(error.message || '加载识别明细失败') }
  finally { if (requestId === resultRequestId) resultLoading.value = false }
}

const chartRef = ref(null)
let trendChart = null

const typeStats = computed(() => overview.value.typeStats || {})
const ocrTypeStats = computed(() => {
  const o = overview.value.ocrTypeStats || {}
  const total = (Number(o.contactProduct) || 0)
    + (Number(o.descPriceMask) || 0)
    + (Number(o.descPriceExtract) || 0)
    + (Number(o.descContactMask) || 0)
    + (Number(o.imageContactMask) || 0)
  return { ...o, total }
})

const userQuery = reactive({
  page: 1,
  size: 20,
  keyword: '',
  status: 'all',
  dateRange: []
})

const productQuery = reactive({
  page: 1,
  size: 20,
  productId: '',
  productName: '',
  description: '',
  userId: '',
  productType: '',
  ocrType: ''
})

const trendQuery = reactive({
  dateRange: [],
  granularity: 'day'
})

const trendSummary = reactive({
  total: 0,
  hit: 0,
  fail: 0,
  failRate: '0.00'
})

let userRequestId = 0
let productRequestId = 0
let trendRequestId = 0
const pendingUserRequests = new Map()
const pendingProductRequests = new Map()

function reusePendingRequest(pendingRequests, params, request) {
  const key = JSON.stringify(params)
  if (pendingRequests.has(key)) return pendingRequests.get(key)
  const pending = request(params)
  pendingRequests.set(key, pending)
  const cleanup = () => {
    if (pendingRequests.get(key) === pending) pendingRequests.delete(key)
  }
  pending.then(cleanup, cleanup)
  return pending
}

function formatDate(d) {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit'
  }).formatToParts(d)
  const value = type => parts.find(part => part.type === type).value
  return `${value('year')}-${value('month')}-${value('day')}`
}

function resolveProductLink(row) {
  const text = String(row && row.productLink || '').trim()
  if (!text) return null
  try {
    const url = new URL(text)
    if (url.protocol !== 'http:' && url.protocol !== 'https:') return null
    return { href: url.href, text }
  } catch {
    return null
  }
}


async function loadOverview() {
  const requestId = ++overviewRequestId
  overviewLoading.value = true
  overviewError.value = ''
  try {
    const res = await getTransferOcrStatsOverview()
    if (requestId !== overviewRequestId) return
    const data = unwrapStatsResponse(res)
    if (!['taskCount', 'pending', 'recognized', 'failed'].every(key => data[key] != null)) {
      throw new Error('转存OCR统计概览返回格式异常')
    }
    overview.value = data
    overviewReady.value = true
  } catch (error) {
    if (requestId !== overviewRequestId) return
    overviewReady.value = false
    overviewError.value = error.message || '加载统计失败'
  } finally {
    if (requestId === overviewRequestId) overviewLoading.value = false
  }
}

function buildUserParams() {
  const params = {
    page: userQuery.page,
    size: userQuery.size
  }
  if (userQuery.keyword) params.keyword = userQuery.keyword
  if (userQuery.status && userQuery.status !== 'all') params.status = userQuery.status
  if (userQuery.dateRange && userQuery.dateRange.length === 2) {
    params.startTime = userQuery.dateRange[0] + ' 00:00:00'
    params.endTime = userQuery.dateRange[1] + ' 23:59:59'
  }
  return params
}

async function loadUsers() {
  if (userLoading.value) return
  const params = buildUserParams()
  userError.value = ''
  const requestId = ++userRequestId
  userLoading.value = true
  try {
    const res = await reusePendingRequest(pendingUserRequests, params, getTransferOcrStatsQuery)
    if (requestId !== userRequestId) return
    const data = unwrapPageData(res)
    userRows.value = data.records || data.items || data.list || data.rows || []
    userTotal.value = getPageTotal(data, userRows.value)
  } catch (error) {
    if (requestId === userRequestId) {
      userError.value = error.message || '加载转存OCR用户统计失败'
      userRows.value = []
      userTotal.value = 0
      ElMessage.error(userError.value)
    }
  } finally {
    if (requestId === userRequestId) userLoading.value = false
  }
}

async function loadProducts() {
  if (productLoading.value) return
  const params = {
    page: productQuery.page,
    size: productQuery.size,
    productId: productQuery.productId?.trim() || undefined,
    productName: productQuery.productName?.trim() || undefined,
    description: productQuery.description?.trim() || undefined,
    userId: productQuery.userId || undefined,
    productType: productQuery.productType || undefined,
    ocrType: productQuery.ocrType || undefined
  }
  productError.value = ''
  const requestId = ++productRequestId
  productLoading.value = true
  try {
    const res = await reusePendingRequest(pendingProductRequests, params, getTransferOcrStatsProducts)
    if (requestId !== productRequestId) return
    const data = unwrapPageData(res)
    productRows.value = data.records || data.items || data.list || []
    productTotal.value = getPageTotal(data, productRows.value)
  } catch (error) {
    if (requestId === productRequestId) {
      productError.value = error.message || '加载转存OCR商品统计失败'
      productRows.value = []
      productTotal.value = 0
      ElMessage.error(productError.value)
    }
  } finally {
    if (requestId === productRequestId) productLoading.value = false
  }
}

function buildTrendParams() {
  const params = { granularity: trendQuery.granularity }
  if (trendQuery.dateRange && trendQuery.dateRange.length === 2) {
    params.startDay = trendQuery.dateRange[0]
    params.endDay = trendQuery.dateRange[1]
  } else {
    const endDay = formatDate(new Date())
    const start = new Date(`${endDay}T00:00:00+08:00`)
    start.setUTCDate(start.getUTCDate() - 29)
    params.startDay = formatDate(start)
    params.endDay = endDay
  }
  return params
}

async function loadTrend() {
  if (trendLoading.value) return
  trendError.value = ''
  const requestId = ++trendRequestId
  trendLoading.value = true
  try {
    const res = await getTransferOcrStatsTrend(buildTrendParams())
    if (requestId !== trendRequestId) return
    const data = unwrapStatsResponse(res)
    if (!Array.isArray(data.rows)) throw new Error('转存OCR趋势返回格式异常')
    const rows = data.rows
    renderTrendChart(rows)
    computeTrendSummary(rows)
    trendReady.value = true
  } catch (error) {
    if (requestId === trendRequestId) {
      trendReady.value = false
      trendError.value = error.message || '加载转存OCR趋势数据失败'
      renderTrendChart([])
      ElMessage.error(trendError.value)
    }
  } finally {
    if (requestId === trendRequestId) trendLoading.value = false
  }
}

function computeTrendSummary(rows) {
  if (!rows.length) {
    trendSummary.total = 0
    trendSummary.hit = 0
    trendSummary.fail = 0
    trendSummary.failRate = '0.00'
    return
  }
  trendSummary.total = rows.reduce((sum, row) => sum + Number(row.total || 0), 0)
  trendSummary.hit = rows.reduce((sum, row) => sum + Number(row.hit || 0), 0)
  trendSummary.fail = rows.reduce((sum, row) => sum + Number(row.fail || 0), 0)
  trendSummary.failRate = trendSummary.total > 0
    ? ((trendSummary.fail / trendSummary.total) * 100).toFixed(2)
    : '0.00'
}

function renderTrendChart(rows) {
  nextTick(() => {
    if (!chartRef.value) return
    if (!trendChart) trendChart = echarts.init(chartRef.value)

    const granularity = trendQuery.granularity
    const xData = rows.map(r => r.timeLabel || r.date || r.time || r.label || '')
    const totalData = rows.map(r => Number(r.total ?? r.callCount ?? 0))
    const hitData = rows.map(r => Number(r.hit ?? r.hitCount ?? 0))
    const failData = rows.map(r => Number(r.fail ?? r.failCount ?? 0))

    const option = {
      tooltip: { trigger: 'axis', axisPointer: { type: 'cross' } },
      legend: { data: ['识别任务数', '已识别', '识别失败'] },
      grid: { left: 50, right: 30, top: 50, bottom: 30 },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: xData,
        axisLabel: {
          interval: granularity === 'hour' ? 3 : 'auto',
          rotate: granularity === 'hour' ? 45 : 0
        }
      },
      yAxis: { type: 'value', minInterval: 1 },
      series: [
        {
          name: '识别任务数',
          type: 'line',
          smooth: true,
          data: totalData,
          itemStyle: { color: '#409EFF' },
          areaStyle: {
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: 'rgba(64,158,255,0.3)' },
              { offset: 1, color: 'rgba(64,158,255,0.02)' }
            ])
          }
        },
        {
          name: '已识别',
          type: 'line',
          smooth: true,
          data: hitData,
          itemStyle: { color: '#F56C6C' }
        },
        {
          name: '识别失败',
          type: 'line',
          smooth: true,
          data: failData,
          itemStyle: { color: '#67C23A' }
        }
      ]
    }
    trendChart.setOption(option, true)
  })
}

function loadActiveTab() {
  if (activeTab.value === 'users') {
    return loadUsers()
  }
  if (activeTab.value === 'products') {
    return loadProducts()
  }
  return loadTrend()
}

async function loadAll() {
  await Promise.allSettled([loadOverview(), loadActiveTab()])
}

function searchUsers() {
  if (userLoading.value) return
  userQuery.page = 1
  return loadUsers()
}

function searchProducts() {
  if (productLoading.value) return
  productQuery.page = 1
  return loadProducts()
}

function resetUserQuery() {
  ++userRequestId
  userLoading.value = false
  userRows.value = []
  userTotal.value = 0
  userError.value = ''
  userQuery.keyword = ''
  userQuery.status = 'all'
  userQuery.dateRange = []
  userQuery.page = 1
  return loadUsers()
}

function resetProductQuery(reload = true) {
  ++productRequestId
  productLoading.value = false
  productRows.value = []
  productTotal.value = 0
  productError.value = ''
  productQuery.productId = ''
  productQuery.productName = ''
  productQuery.description = ''
  productQuery.userId = ''
  productQuery.productType = ''
  productQuery.ocrType = ''
  productQuery.page = 1
  if (reload) return loadProducts()
}

function handleUserSizeChange(size) {
  if (userLoading.value) return
  userQuery.size = size; userQuery.page = 1
  return loadUsers()
}
function handleProductSizeChange(size) {
  if (productLoading.value) return
  productQuery.size = size; productQuery.page = 1
  return loadProducts()
}

function viewUserProducts(row) {
  resetProductQuery(false)
  activeTab.value = 'products'
  productQuery.userId = row && row.userId ? String(row.userId) : ''
  return searchProducts()
}

function getUserStatusType(status) {
  if (status === 'all_recognized') return 'success'
  if (status === 'partial') return 'primary'
  if (status === 'has_failed') return 'danger'
  if (status === 'has_pending') return 'warning'
  return 'info'
}

function getUserStatusText(status) {
  if (status === 'all_recognized') return '全部已识别'
  if (status === 'partial') return '部分识别'
  if (status === 'has_failed') return '有识别失败'
  if (status === 'has_pending') return '有待识别'
  return '-'
}

function getProductTypeTag(type) {
  const map = { single_transfer: 'primary', batch_transfer: 'primary', auto_transfer: 'success' }
  return map[type] || 'info'
}
function getProductTypeText(type) {
  const map = { single_transfer: '一键转存', batch_transfer: '批量转存', auto_transfer: '自动转存' }
  return map[type] || type || '-'
}

function getOcrTypeTag(type) {
  const map = {
    contact_product: 'primary',
    desc_price_mask: 'warning',
    desc_price_extract: 'success',
    desc_contact_mask: 'danger',
    image_contact_mask: 'danger'
  }
  return map[type] || 'info'
}
function getOcrTypeText(type) {
  const map = {
    contact_product: '识别联系商品',
    desc_price_mask: '描述价格屏蔽',
    desc_price_extract: '描述价格提取',
    desc_contact_mask: '屏蔽描述联系方式',
    image_contact_mask: '屏蔽图片联系方式'
  }
  return map[type] || type || '-'
}

function getOcrStatusTag(status) {
  if (status === 'recognized' || status === 'success') return 'success'
  if (status === 'failed') return 'danger'
  if (status === 'pending') return 'warning'
  return 'info'
}
function getOcrStatusText(status) {
  if (status === 'recognized' || status === 'success') return '已识别'
  if (status === 'failed') return '识别失败'
  if (status === 'pending') return '待识别'
  return status || '-'
}

function unwrapStatsResponse(res) {
  const data = res?.data?.data
  if (!data || typeof data !== 'object' || Array.isArray(data)) {
    throw new Error('转存OCR统计接口返回格式异常')
  }
  return data
}

function unwrapPageData(res) {
  const data = unwrapStatsResponse(res)
  if (!Array.isArray(data.records) || data.total == null) {
    throw new Error('转存OCR统计列表返回格式异常')
  }
  return data
}

function getPageTotal(data, rows) {
  const total = data && (data.total ?? data.totalElements ?? data.count)
  if (total !== undefined && total !== null && total !== '') return Number(total) || 0
  return Array.isArray(rows) ? rows.length : 0
}
function formatNumber(value) {
  if (value === null || value === undefined || value === '') return 0
  const num = Number(value)
  if (Number.isNaN(num)) return 0
  return num.toLocaleString('en-US')
}
function formatTime(value) {
  if (value === null || value === undefined || value === '') return '-'
  if (typeof value === 'number') {
    const d = new Date(value)
    return Number.isNaN(d.getTime()) ? String(value) : formatLocalDateTime(d)
  }
  const text = String(value).trim()
  if (!text) return '-'
  if (/^\d{4}-\d{2}-\d{2}$/.test(text)) return text
  const date = new Date(text.replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return text.replace('T', ' ')
  return formatLocalDateTime(date)
}
function formatLocalDateTime(date) {
  const pad = n => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} `
    + `${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function handleResize() { trendChart && trendChart.resize() }
watch(activeTab, (tab) => {
  if (tab === 'trend') nextTick(() => trendChart && trendChart.resize())
})

onMounted(() => {
  loadAll()
  window.addEventListener('resize', handleResize)
})
onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  if (trendChart) { trendChart.dispose(); trendChart = null }
})
</script>

<style lang="scss" scoped>
.ocr-stats-container {
  .card-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }
  .stat-row {
    margin-bottom: 12px;
  }
  .stat-box {
    padding: 14px 16px;
    border: 1px solid #ebeef5;
    border-radius: 4px;
    background: #fafafa;
  }
  .stat-box.danger .stat-value {
    color: #f56c6c;
  }
  .stat-label {
    color: #606266;
    font-size: 13px;
  }
  .stat-value {
    margin-top: 8px;
    color: #303133;
    font-size: 24px;
    font-weight: 600;
  }
  .stat-value.warning {
    color: #e6a23c;
  }
  .hit-number {
    color: #F56C6C;
  }
  .fail-number {
    color: #E6A23C;
  }
  .warning {
    color: #e6a23c;
    font-weight: 600;
  }
  .danger {
    color: #f56c6c;
    font-weight: 600;
  }
  .table-toolbar {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px;
    margin-bottom: 12px;
  }
  .filter-group {
    display: inline-flex;
    align-items: center;
    gap: 6px;
  }
  .pagination-container {
    display: flex;
    justify-content: flex-end;
    margin-top: 12px;
  }
  .product-thumb {
    width: 64px;
    height: 64px;
    border-radius: 4px;
    cursor: pointer;
  }
  .product-links {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 4px;
  }
  .no-image {
    color: #c0c4cc;
  }
  .trend-chart {
    width: 100%;
    height: 420px;
    margin-top: 12px;
  }
}
</style>
