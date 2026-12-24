<template>
  <div class="review-container">
    <el-card>
      <template #header>
        <div class="card-header">
          <span>评价管理</span>
        </div>
      </template>

      <!-- 搜索表单 -->
      <el-form :inline="true" :model="searchForm" class="search-form">
        <el-form-item>
          <el-input
            v-model="searchForm.orderNo"
            placeholder="订单号"
            clearable
            style="width: 180px"
          />
        </el-form-item>
        <el-form-item>
          <el-input
            v-model="searchForm.keyword"
            placeholder="关键词(评价内容/商品名/用户名)"
            clearable
            style="width: 220px"
          />
        </el-form-item>
        <el-form-item>
          <el-select
            v-model="searchForm.status"
            placeholder="状态"
            clearable
            style="width: 120px"
          >
            <el-option label="全部" :value="null" />
            <el-option label="正常显示" :value="1" />
            <el-option label="已隐藏" :value="0" />
            <el-option label="待审核" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-select
            v-model="searchForm.rating"
            placeholder="评分"
            clearable
            style="width: 100px"
          >
            <el-option label="全部" :value="null" />
            <el-option label="5星" :value="5" />
            <el-option label="4星" :value="4" />
            <el-option label="3星" :value="3" />
            <el-option label="2星" :value="2" />
            <el-option label="1星" :value="1" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="resetSearch">重置</el-button>
        </el-form-item>
      </el-form>

      <!-- 统计信息 -->
      <div class="stats-row" v-if="stats">
        <el-tag type="info">总评价: {{ stats.totalCount }}</el-tag>
        <el-tag type="success">正常: {{ stats.normalCount }}</el-tag>
        <el-tag type="warning">待审核: {{ stats.pendingCount }}</el-tag>
        <el-tag type="danger">已隐藏: {{ stats.hiddenCount }}</el-tag>
        <el-tag>好评率: {{ stats.goodRate }}%</el-tag>
      </div>

      <!-- 批量操作 -->
      <div class="batch-actions" v-if="selectedRows.length > 0">
        <el-button type="danger" size="small" @click="batchDelete">
          批量删除 ({{ selectedRows.length }})
        </el-button>
      </div>

      <!-- 表格 -->
      <el-table
        :data="reviewList"
        style="width: 100%"
        v-loading="loading"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="50" />
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column label="商品信息" min-width="200">
          <template #default="scope">
            <div class="product-info">
              <el-image
                v-if="scope.row.productImage"
                :src="scope.row.productImage"
                style="width: 50px; height: 50px"
                fit="cover"
              />
              <div class="product-detail">
                <div class="product-name">{{ scope.row.productName }}</div>
                <div class="product-spec" v-if="scope.row.productSpec">
                  {{ scope.row.productSpec }}
                </div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="评价人" width="120">
          <template #default="scope">
            <div class="user-info">
              <el-avatar
                v-if="scope.row.userAvatar"
                :src="scope.row.userAvatar"
                :size="30"
              />
              <span>{{ scope.row.userName }}</span>
              <el-tag v-if="scope.row.isAnonymous === 1" size="small" type="info">
                匿名
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="评分" width="150">
          <template #default="scope">
            <div class="rating-info">
              <el-rate v-model="scope.row.rating" disabled />
              <span class="rating-text">{{ scope.row.rating }}分</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="content" label="评价内容" min-width="200" show-overflow-tooltip />
        <el-table-column label="图片" width="100">
          <template #default="scope">
            <div v-if="scope.row.images" class="image-list">
              <el-image
                v-for="(img, index) in parseImages(scope.row.images).slice(0, 3)"
                :key="index"
                :src="img"
                :preview-src-list="parseImages(scope.row.images)"
                style="width: 30px; height: 30px; margin-right: 4px"
                fit="cover"
              />
              <span v-if="parseImages(scope.row.images).length > 3">
                +{{ parseImages(scope.row.images).length - 3 }}
              </span>
            </div>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="商家回复" min-width="150" show-overflow-tooltip>
          <template #default="scope">
            <span v-if="scope.row.replyContent">{{ scope.row.replyContent }}</span>
            <el-tag v-else type="info" size="small">未回复</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="scope">
            <el-tag v-if="scope.row.status === 1" type="success">正常</el-tag>
            <el-tag v-else-if="scope.row.status === 0" type="danger">已隐藏</el-tag>
            <el-tag v-else-if="scope.row.status === 2" type="warning">待审核</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="置顶" width="80">
          <template #default="scope">
            <el-switch
              v-model="scope.row.isTop"
              :active-value="1"
              :inactive-value="0"
              @change="handleToggleTop(scope.row)"
            />
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="评价时间" width="160" />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="scope">
            <el-button type="primary" link @click="viewDetail(scope.row)">
              详情
            </el-button>
            <el-button
              v-if="scope.row.status === 0"
              type="success"
              link
              @click="handleRestore(scope.row)"
            >
              恢复
            </el-button>
            <el-button
              v-if="scope.row.status === 1"
              type="warning"
              link
              @click="handleHide(scope.row)"
            >
              隐藏
            </el-button>
            <el-button type="danger" link @click="handleDelete(scope.row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <el-pagination
        v-model:current-page="pagination.page"
        v-model:page-size="pagination.size"
        :page-sizes="[10, 20, 50, 100]"
        :total="pagination.total"
        layout="total, sizes, prev, pager, next, jumper"
        class="pagination"
        @size-change="handleSizeChange"
        @current-change="handlePageChange"
      />
    </el-card>

    <!-- 详情对话框 -->
    <el-dialog v-model="detailVisible" title="评价详情" width="700px">
      <div class="review-detail" v-if="currentReview">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="评价编号">
            {{ currentReview.reviewNo }}
          </el-descriptions-item>
          <el-descriptions-item label="订单号">
            {{ currentReview.orderNo }}
          </el-descriptions-item>
          <el-descriptions-item label="评价人">
            {{ currentReview.userName }}
            <el-tag v-if="currentReview.isAnonymous === 1" size="small" type="info">
              匿名
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="评价时间">
            {{ currentReview.createTime }}
          </el-descriptions-item>
          <el-descriptions-item label="商品名称" :span="2">
            {{ currentReview.productName }}
          </el-descriptions-item>
          <el-descriptions-item label="综合评分">
            <el-rate v-model="currentReview.rating" disabled />
          </el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag v-if="currentReview.status === 1" type="success">正常</el-tag>
            <el-tag v-else-if="currentReview.status === 0" type="danger">已隐藏</el-tag>
            <el-tag v-else-if="currentReview.status === 2" type="warning">待审核</el-tag>
          </el-descriptions-item>
        </el-descriptions>

        <!-- 细分评分 -->
        <div class="sub-ratings" v-if="currentReview.ratingQuality || currentReview.ratingService || currentReview.ratingLogistics">
          <h4>细分评分</h4>
          <el-row :gutter="20">
            <el-col :span="8" v-if="currentReview.ratingQuality">
              <span>商品质量:</span>
              <el-rate v-model="currentReview.ratingQuality" disabled size="small" />
            </el-col>
            <el-col :span="8" v-if="currentReview.ratingService">
              <span>卖家服务:</span>
              <el-rate v-model="currentReview.ratingService" disabled size="small" />
            </el-col>
            <el-col :span="8" v-if="currentReview.ratingLogistics">
              <span>物流速度:</span>
              <el-rate v-model="currentReview.ratingLogistics" disabled size="small" />
            </el-col>
          </el-row>
        </div>

        <!-- 评价内容 -->
        <div class="content-section">
          <h4>评价内容</h4>
          <p>{{ currentReview.content || '无文字评价' }}</p>
        </div>

        <!-- 评价图片 -->
        <div class="images-section" v-if="currentReview.images">
          <h4>评价图片</h4>
          <div class="image-list">
            <el-image
              v-for="(img, index) in parseImages(currentReview.images)"
              :key="index"
              :src="img"
              :preview-src-list="parseImages(currentReview.images)"
              style="width: 100px; height: 100px; margin-right: 10px"
              fit="cover"
            />
          </div>
        </div>

        <!-- 商家回复 -->
        <div class="reply-section" v-if="currentReview.replyContent">
          <h4>商家回复</h4>
          <p>{{ currentReview.replyContent }}</p>
          <small>回复时间: {{ currentReview.replyTime }}</small>
        </div>

        <!-- 追评 -->
        <div class="append-section" v-if="currentReview.appendContent">
          <h4>追加评价</h4>
          <p>{{ currentReview.appendContent }}</p>
          <small>追评时间: {{ currentReview.appendTime }}</small>
          <div class="append-images" v-if="currentReview.appendImages">
            <el-image
              v-for="(img, index) in parseImages(currentReview.appendImages)"
              :key="index"
              :src="img"
              :preview-src-list="parseImages(currentReview.appendImages)"
              style="width: 80px; height: 80px; margin-right: 10px"
              fit="cover"
            />
          </div>
          <div class="append-reply" v-if="currentReview.appendReply">
            <h5>商家回复追评</h5>
            <p>{{ currentReview.appendReply }}</p>
            <small>回复时间: {{ currentReview.appendReplyTime }}</small>
          </div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getReviewList,
  getReviewDetail,
  getReviewStatistics,
  updateReviewStatus,
  toggleReviewTop,
  deleteReview,
  batchDeleteReviews
} from '@/api/review'

// 搜索表单
const searchForm = ref({
  orderNo: '',
  keyword: '',
  status: null,
  rating: null
})

// 列表数据
const reviewList = ref([])
const loading = ref(false)
const selectedRows = ref([])

// 分页
const pagination = ref({
  page: 1,
  size: 10,
  total: 0
})

// 统计数据
const stats = ref(null)

// 详情对话框
const detailVisible = ref(false)
const currentReview = ref(null)

// 加载评价列表
const loadReviewList = async () => {
  loading.value = true
  try {
    const params = {
      page: pagination.value.page,
      size: pagination.value.size,
      ...searchForm.value
    }
    const res = await getReviewList(params)
    // 响应拦截器返回的是完整 axios response（src/utils/request.js:91 `return res`），
    // 业务码在 res.data.code，分页数据在 res.data.data
    const body = res.data || {}
    if (body.code === 200) {
      // 后端 GET /admin/review/list 返回 Result<IPage<OrderReview>>
      // （AdminReviewController.java:39），MyBatis-Plus IPage 的列表字段是 records/total
      const pageData = body.data || {}
      reviewList.value = pageData.records || pageData.items || []
      pagination.value.total = pageData.total || 0
    }
  } catch (error) {
    console.error('加载评价列表失败', error)
  } finally {
    loading.value = false
  }
}

// 加载统计数据
const loadStatistics = async () => {
  try {
    const res = await getReviewStatistics()
    const body = res.data || {}
    if (body.code === 200) {
      stats.value = body.data
    }
  } catch (error) {
    console.error('加载统计数据失败', error)
  }
}

// 解析图片JSON
const parseImages = (imagesJson) => {
  if (!imagesJson) return []
  try {
    return JSON.parse(imagesJson)
  } catch (e) {
    return []
  }
}

// 搜索
const handleSearch = () => {
  pagination.value.page = 1
  loadReviewList()
}

// 重置搜索
const resetSearch = () => {
  searchForm.value = {
    orderNo: '',
    keyword: '',
    status: null,
    rating: null
  }
  handleSearch()
}

// 分页变化
const handleSizeChange = () => {
  pagination.value.page = 1
  loadReviewList()
}

const handlePageChange = () => {
  loadReviewList()
}

// 选择变化
const handleSelectionChange = (rows) => {
  selectedRows.value = rows
}

// 查看详情
const viewDetail = async (row) => {
  try {
    const res = await getReviewDetail(row.id)
    const body = res.data || {}
    if (body.code === 200) {
      currentReview.value = body.data
      detailVisible.value = true
    }
  } catch (error) {
    ElMessage.error('获取详情失败')
  }
}

// 切换置顶
const handleToggleTop = async (row) => {
  try {
    await toggleReviewTop(row.id, { isTop: row.isTop })
    ElMessage.success(row.isTop === 1 ? '已置顶' : '已取消置顶')
  } catch (error) {
    ElMessage.error('操作失败')
    row.isTop = row.isTop === 1 ? 0 : 1
  }
}

// 隐藏评价
const handleHide = async (row) => {
  try {
    await ElMessageBox.confirm('确定要隐藏这条评价吗？', '提示', {
      type: 'warning'
    })
    await updateReviewStatus(row.id, { status: 0 })
    ElMessage.success('已隐藏')
    loadReviewList()
    loadStatistics()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('操作失败')
    }
  }
}

// 恢复评价
const handleRestore = async (row) => {
  try {
    await updateReviewStatus(row.id, { status: 1 })
    ElMessage.success('已恢复')
    loadReviewList()
    loadStatistics()
  } catch (error) {
    ElMessage.error('操作失败')
  }
}

// 删除评价
const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm('确定要删除这条评价吗？删除后将无法恢复', '警告', {
      type: 'warning'
    })
    await deleteReview(row.id)
    ElMessage.success('删除成功')
    loadReviewList()
    loadStatistics()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('操作失败')
    }
  }
}

// 批量删除
const batchDelete = async () => {
  try {
    await ElMessageBox.confirm(
      `确定要删除选中的 ${selectedRows.value.length} 条评价吗？`,
      '警告',
      { type: 'warning' }
    )
    const ids = selectedRows.value.map((row) => row.id)
    await batchDeleteReviews({ ids })
    ElMessage.success('批量删除成功')
    loadReviewList()
    loadStatistics()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('操作失败')
    }
  }
}

// 初始化
onMounted(() => {
  loadReviewList()
  loadStatistics()
})
</script>

<style scoped lang="scss">
.review-container {
  padding: 20px;

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .search-form {
    margin-bottom: 20px;
  }

  .stats-row {
    margin-bottom: 20px;
    display: flex;
    gap: 15px;
  }

  .batch-actions {
    margin-bottom: 15px;
  }

  .product-info {
    display: flex;
    align-items: center;
    gap: 10px;

    .product-detail {
      .product-name {
        font-weight: 500;
        margin-bottom: 4px;
      }

      .product-spec {
        font-size: 12px;
        color: #999;
      }
    }
  }

  .user-info {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .rating-info {
    display: flex;
    align-items: center;
    gap: 8px;

    .rating-text {
      font-size: 14px;
      color: #ff9900;
    }
  }

  .image-list {
    display: flex;
    align-items: center;
  }

  .pagination {
    margin-top: 20px;
    justify-content: flex-end;
  }
}

.review-detail {
  .sub-ratings {
    margin: 20px 0;
    padding: 15px;
    background: #f5f5f5;
    border-radius: 8px;

    h4 {
      margin-bottom: 15px;
    }
  }

  .content-section,
  .reply-section,
  .append-section {
    margin-top: 20px;

    h4 {
      margin-bottom: 10px;
      color: #333;
    }

    p {
      color: #666;
      line-height: 1.6;
    }

    small {
      color: #999;
    }
  }

  .images-section {
    margin-top: 20px;

    h4 {
      margin-bottom: 10px;
    }

    .image-list {
      display: flex;
      flex-wrap: wrap;
    }
  }

  .append-section {
    background: #fafafa;
    padding: 15px;
    border-radius: 8px;

    .append-images {
      margin-top: 10px;
      display: flex;
      flex-wrap: wrap;
    }

    .append-reply {
      margin-top: 15px;
      padding-top: 15px;
      border-top: 1px dashed #ddd;

      h5 {
        margin-bottom: 8px;
        color: #666;
      }
    }
  }
}
</style>
