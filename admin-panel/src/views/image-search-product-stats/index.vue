<template>
  <div class="image-search-product-stats-container">
    <el-tabs v-model="activeTab" class="sync-stats-tabs">
      <el-tab-pane label="商品同步统计" name="products">
    <!-- 筛选区 -->
    <el-card shadow="never" class="filter-card">
      <div class="filter-row">
        <div class="filter-group">
          <span class="filter-label">关键词</span>
          <el-input
            v-model.trim="query.keyword"
            placeholder="商品名模糊 / 纯数字按商品ID"
            clearable
            style="width: 240px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
        </div>
        <div class="filter-group">
          <span class="filter-label">商品状态</span>
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option
              v-for="item in productStatusOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </div>
        <div class="filter-group">
          <span class="filter-label">同步状态</span>
          <el-select v-model="query.syncState" placeholder="全部" clearable style="width: 180px">
            <el-option
              v-for="item in syncStateOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </div>
        <!--
          图片大小优化（甲方需求：「搜图同步向量图片大小优化最低（目前每个图片同步向量大小是多少kb）」）：
          这里的过滤是**服务端真实过滤**（后端按近 500 个商品窗口内的计数筛选，与同步状态同一套口径）。
        -->
        <div class="filter-group">
          <span class="filter-label">图片大小优化</span>
          <el-select v-model="query.sizeOptimized" placeholder="全部" clearable style="width: 190px">
            <el-option
              v-for="item in sizeOptimizedOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </div>
        <div class="filter-actions">
          <el-button type="primary" :loading="loading" @click="handleSearch">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </div>
      </div>

      <div class="filter-row">
        <span class="filter-label">时间范围</span>
        <el-radio-group v-model="query.dateType" class="date-type-group" @change="handleDateTypeChange">
          <el-radio-button label="total">全部</el-radio-button>
          <el-radio-button label="today">今日</el-radio-button>
          <el-radio-button label="yesterday">昨日</el-radio-button>
          <el-radio-button label="recent7">近7日</el-radio-button>
          <el-radio-button label="recent30">近30日</el-radio-button>
          <el-radio-button label="custom">自定义</el-radio-button>
        </el-radio-group>
        <el-config-provider v-if="query.dateType === 'custom'" :locale="zhCn">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            style="width: 260px"
            :clearable="false"
            @change="handleDateRangeChange"
          />
        </el-config-provider>
      </div>
    </el-card>

    <!-- 接口错误提示（展示后端 message/note，不白屏） -->
    <el-alert
      v-if="listError"
      type="error"
      :closable="false"
      show-icon
      class="error-alert"
    >
      <template #title>
        <span class="error-title">加载失败</span>
      </template>
      <div class="error-body">{{ listError }}</div>
    </el-alert>

    <!-- 列表 -->
    <el-card shadow="never" class="table-card" v-loading="loading">
      <template #header>
        <div class="card-header">
          <div class="card-title">
            <span>商品同步列表</span>
            <span class="total-text">共 {{ total }} 条</span>
          </div>
          <div class="card-actions">
            <el-button size="small" :loading="loading" @click="handleSearch">刷新</el-button>
          </div>
        </div>
      </template>

      <div v-if="noteText" class="note-bar">
        <el-icon class="note-icon"><InfoFilled /></el-icon>
        <span>{{ noteText }}</span>
      </div>

      <el-table :data="rows" border stripe class="stats-table">
        <el-table-column prop="productId" label="商品ID" width="96" align="center" />
        <el-table-column label="主图" width="84" align="center">
          <template #default="{ row }">
            <el-image
              v-if="getImage(row.mainImage)"
              class="product-thumb"
              :src="getImage(row.mainImage)"
              :preview-src-list="[getImage(row.mainImage)]"
              preview-teleported
              fit="cover"
              lazy
            >
              <template #error>
                <div class="img-error"><el-icon><PictureFilled /></el-icon></div>
              </template>
            </el-image>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="productName" label="商品名" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ productNameText(row) }}</template>
        </el-table-column>
        <el-table-column label="商品状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag :type="getProductStatusTagType(row.productStatus)" size="small">
              {{ row.productStatusLabel || row.productStatus || '-' }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column width="84" align="center">
          <template #header>
            <el-tooltip content="同步候选图片数（商品文档索引行数）" placement="top">
              <span class="col-header">候选图</span>
            </el-tooltip>
          </template>
          <template #default="{ row }">{{ num(row.candidateImages) }}</template>
        </el-table-column>
        <el-table-column width="84" align="center">
          <template #header>
            <el-tooltip content="向量处理数（已有向量同步结果行的图片）" placement="top">
              <span class="col-header">向量</span>
            </el-tooltip>
          </template>
          <template #default="{ row }">{{ num(row.vectorImages) }}</template>
        </el-table-column>
        <el-table-column width="80" align="center">
          <template #header>
            <el-tooltip content="已同步：sync_status=1 且未删除的图片" placement="top">
              <span class="col-header">已同步</span>
            </el-tooltip>
          </template>
          <template #default="{ row }">
            <span :class="{ 'num-success': num(row.syncedImages) > 0 }">{{ num(row.syncedImages) }}</span>
          </template>
        </el-table-column>
        <el-table-column width="76" align="center">
          <template #header>
            <el-tooltip content="失败：error_type/error_message 非空的图片" placement="top">
              <span class="col-header">失败</span>
            </el-tooltip>
          </template>
          <template #default="{ row }">
            <span :class="{ 'num-danger': num(row.failedImages) > 0 }">{{ num(row.failedImages) }}</span>
          </template>
        </el-table-column>
        <el-table-column width="84" align="center">
          <template #header>
            <el-tooltip content="待处理 = 向量数 - 已同步 - 失败（尚未完成的图片）" placement="top">
              <span class="col-header">待处理</span>
            </el-tooltip>
          </template>
          <template #default="{ row }">
            <span :class="{ 'num-warning': num(row.pendingImages) > 0 }">{{ num(row.pendingImages) }}</span>
          </template>
        </el-table-column>

        <!-- 图片大小优化：该商品有多少张图被等比缩略后再向量化（甲方需求「图片大小优化最低」） -->
        <el-table-column width="92" align="center">
          <template #header>
            <el-tooltip placement="top" content="图片大小优化：原图超过向量化像素上限（IMAGE_MAX_EMBED_PIXELS，默认 4,000,000≈2000×2000）被等比缩略后再喂 CLIP 的图片数；「原图」= 未超限、按原图向量化。未采集（历史行/迁移未执行）显示 0。">
              <span class="col-header">已缩略</span>
            </el-tooltip>
          </template>
          <template #default="{ row }">
            <span :class="{ 'num-success': num(row.optimizedImages) > 0 }">{{ num(row.optimizedImages) }}</span>
          </template>
        </el-table-column>
        <el-table-column width="84" align="center">
          <template #header>
            <el-tooltip placement="top" content="原图未超过向量化像素上限、直接按原图向量化的图片数（未触发图片大小优化）">
              <span class="col-header">原图</span>
            </el-tooltip>
          </template>
          <template #default="{ row }">{{ num(row.originalSizeImages) }}</template>
        </el-table-column>

        <el-table-column label="同步状态" width="150" align="center">
          <template #default="{ row }">
            <el-tag :type="getSyncStateTagType(row.syncState)" size="small">
              {{ row.syncStateLabel || row.syncState || '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最后同步时间" width="170">
          <template #default="{ row }">{{ formatTime(row.lastSyncTime) }}</template>
        </el-table-column>
        <el-table-column label="最后活动时间" width="170">
          <template #header>
            <el-tooltip content="商品最近活动：向量同步/索引/商品更新时间取最新" placement="top">
              <span class="col-header">最后活动时间</span>
            </el-tooltip>
          </template>
          <template #default="{ row }">{{ formatTime(row.lastActivityTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="86" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link @click="openDetail(row)">明细</el-button>
          </template>
        </el-table-column>

        <template #empty>
          <el-empty description="暂无数据" :image-size="80" />
        </template>
      </el-table>

      <div class="pagination-container">
        <el-pagination
          background
          layout="total, sizes, prev, pager, next, jumper"
          :current-page="query.page"
          :page-size="query.size"
          :page-sizes="[20, 50, 100]"
          :pager-count="5"
          :total="total"
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 商品图片明细抽屉 -->
    <el-drawer
      v-model="drawerVisible"
      :title="drawerTitle"
      size="78%"
      class="product-detail-drawer"
    >
      <div v-loading="detailLoading" class="drawer-body">
        <template v-if="detailError">
          <el-alert type="error" :closable="false" show-icon class="error-alert">
            <template #title>明细加载失败</template>
            <div class="error-body">{{ detailError }}</div>
          </el-alert>
          <div class="retry-row">
            <el-button type="primary" @click="loadDetail(currentProduct && currentProduct.productId)">重试</el-button>
          </div>
        </template>

        <template v-if="detail">
          <el-descriptions :column="3" border size="small" class="drawer-desc">
            <el-descriptions-item label="商品ID">{{ detail.productId }}</el-descriptions-item>
            <el-descriptions-item label="商品名" :span="2">{{ productNameText(detail) }}</el-descriptions-item>
            <el-descriptions-item label="商品状态">
              <el-tag :type="getProductStatusTagType(detail.productStatus)" size="small">
                {{ detail.productStatusLabel || detail.productStatus || '-' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="同步状态">
              <el-tag :type="getSyncStateTagType(detail.syncState)" size="small">
                {{ detail.syncStateLabel || detail.syncState || '-' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="拥有者用户ID">{{ detail.ownerUserId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="候选图">{{ num(detail.candidateImages) }}</el-descriptions-item>
            <el-descriptions-item label="向量">{{ num(detail.vectorImages) }}</el-descriptions-item>
            <el-descriptions-item label="已同步">
              <span :class="{ 'num-success': num(detail.syncedImages) > 0 }">{{ num(detail.syncedImages) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="失败">
              <span :class="{ 'num-danger': num(detail.failedImages) > 0 }">{{ num(detail.failedImages) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="待处理">
              <span :class="{ 'num-warning': num(detail.pendingImages) > 0 }">{{ num(detail.pendingImages) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="已缩略（图片大小优化）">
              <el-tooltip placement="top" content="原图超过向量化像素上限（IMAGE_MAX_EMBED_PIXELS，默认 4,000,000≈2000×2000）被等比缩略后再喂 CLIP 的图片数">
                <span :class="{ 'num-success': num(detail.optimizedImages) > 0 }">{{ num(detail.optimizedImages) }}</span>
              </el-tooltip>
            </el-descriptions-item>
            <el-descriptions-item label="原图直接向量化">{{ num(detail.originalSizeImages) }}</el-descriptions-item>
            <el-descriptions-item label="最后同步时间">{{ formatTime(detail.lastSyncTime) }}</el-descriptions-item>
            <el-descriptions-item label="最后活动时间">{{ formatTime(detail.lastActivityTime) }}</el-descriptions-item>
            <el-descriptions-item label="商品创建时间">{{ formatTime(detail.productCreateTime) }}</el-descriptions-item>
            <el-descriptions-item label="商品更新时间">{{ formatTime(detail.productUpdateTime) }}</el-descriptions-item>
          </el-descriptions>

          <el-alert
            v-if="detail.candidateNote"
            :type="getCandidateNoteType(detail.syncState)"
            :closable="false"
            show-icon
            class="candidate-note"
            :title="detail.candidateNote"
          />

          <!-- 商品图 -->
          <template v-if="detail.productImageList && detail.productImageList.length">
            <div class="section-title">商品图（{{ detail.productImageList.length }}）</div>
            <div class="product-image-strip">
              <el-image
                v-for="(url, index) in detail.productImageList"
                :key="index"
                class="strip-image"
                :src="getImage(url)"
                :preview-src-list="detail.productImageList.map(getImage).filter(Boolean)"
                preview-teleported
                fit="cover"
                lazy
              >
                <template #error>
                  <div class="img-error"><el-icon><PictureFilled /></el-icon></div>
                </template>
              </el-image>
            </div>
          </template>

          <!-- 图片索引行明细 -->
          <div class="section-title">
            图片明细（{{ detail.images ? detail.images.length : 0 }}）
            <span class="section-tip">按索引行输出，访问地址取最新文档内容</span>
          </div>
          <el-table :data="detail.images || []" border size="small" class="sub-table">
            <el-table-column label="图片" width="80" align="center">
              <template #default="{ row }">
                <el-image
                  v-if="getImage(row.accessUrl)"
                  class="row-thumb"
                  :src="getImage(row.accessUrl)"
                  :preview-src-list="[getImage(row.accessUrl)]"
                  preview-teleported
                  fit="cover"
                >
                  <template #error>
                    <div class="img-error"><el-icon><PictureFilled /></el-icon></div>
                  </template>
                </el-image>
                <span v-else class="muted">-</span>
              </template>
            </el-table-column>
            <el-table-column label="角色" width="90" align="center">
              <template #default="{ row }">{{ row.roleLabel || row.role || '-' }}</template>
            </el-table-column>
            <el-table-column prop="sortNum" label="排序" width="64" align="center" />
            <el-table-column prop="indexId" label="索引ID" width="96" align="center" />
            <el-table-column prop="docId" label="文档ID" width="96" align="center" />
            <!--
              图片大小优化（甲方需求：「目前每个图片同步向量大小是多少kb」）：
              数据来自 Worker 在既有取图/解码流程里实测写入 image_search_image_fact 的
              image_bytes/image_width/image_height/embed_*；未同步/未采集的行显示"-"。
            -->
            <el-table-column label="图片大小" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">
                <span v-if="row.imageSizeLabel">{{ row.imageSizeLabel }}</span>
                <span v-else class="muted">-</span>
              </template>
            </el-table-column>
            <el-table-column label="大小优化" width="140" align="center">
              <template #header>
                <el-tooltip placement="top" content="按实测原图宽高与当时生效的向量化像素上限（IMAGE_MAX_EMBED_PIXELS，默认 4,000,000≈2000×2000）判定：超过上限的图会先等比缩略再喂 CLIP。未同步/未采集的行显示“-”。">
                  <span class="col-header">大小优化</span>
                </el-tooltip>
              </template>
              <template #default="{ row }">
                <el-tooltip
                  v-if="row.sizeOptimized === true"
                  placement="top"
                  :content="sizeOptimizedTooltip(row)"
                >
                  <el-tag type="success" size="small">已缩略</el-tag>
                </el-tooltip>
                <el-tooltip
                  v-else-if="row.sizeOptimized === false"
                  placement="top"
                  :content="sizeOriginalTooltip(row)"
                >
                  <el-tag type="info" size="small">原图向量化</el-tag>
                </el-tooltip>
                <span v-else class="muted">-</span>
              </template>
            </el-table-column>
            <el-table-column label="同步状态" width="108" align="center">
              <template #default="{ row }">
                <div class="image-status-cell">
                  <el-tag :type="getImageSyncTag(row).type" size="small">{{ getImageSyncTag(row).text }}</el-tag>
                  <el-tag v-if="Number(row.factDocDeleted) === 1" type="info" size="small" class="doc-deleted-tag">文档已删除</el-tag>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="syncTime" label="同步时间" width="165">
              <template #default="{ row }">{{ formatTime(row.syncTime) }}</template>
            </el-table-column>
            <el-table-column prop="lastAttemptTime" label="最近尝试" width="165">
              <template #default="{ row }">{{ formatTime(row.lastAttemptTime) }}</template>
            </el-table-column>
            <el-table-column prop="errorType" label="错误类型" width="110" show-overflow-tooltip />
            <el-table-column prop="errorMessage" label="错误信息" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">
                <span v-if="row.errorMessage" class="error-text">{{ row.errorMessage }}</span>
                <span v-else class="muted">-</span>
              </template>
            </el-table-column>
            <el-table-column prop="qdrantPointId" label="Qdrant ID" width="130" show-overflow-tooltip />
            <el-table-column prop="embeddingId" label="向量ID" width="110" align="center" />
            <el-table-column label="访问地址" min-width="200">
              <template #default="{ row }">
                <a
                  v-if="getImage(row.accessUrl)"
                  :href="getImage(row.accessUrl)"
                  target="_blank"
                  rel="noopener"
                  class="url-link"
                >{{ getImage(row.accessUrl) }}</a>
                <span v-else class="muted">无（文档删除/失效）</span>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="该商品暂无图片索引行" :image-size="60" />
            </template>
          </el-table>

          <!-- 最近失败记录 -->
          <div class="section-title">最近失败记录（{{ recentFailures.length }}）</div>
          <el-table
            v-if="recentFailures.length"
            :data="recentFailures"
            border
            size="small"
            class="sub-table"
          >
            <el-table-column prop="indexId" label="索引ID" width="96" align="center" />
            <el-table-column prop="docId" label="文档ID" width="96" align="center" />
            <el-table-column prop="jobName" label="任务" width="150" show-overflow-tooltip />
            <el-table-column prop="errorType" label="错误类型" width="130" show-overflow-tooltip />
            <el-table-column prop="errorMessage" label="错误信息" min-width="200" show-overflow-tooltip />
            <el-table-column prop="retryCount" label="重试" width="70" align="center" />
            <el-table-column prop="firstFailTime" label="首次失败" width="165">
              <template #default="{ row }">{{ formatTime(row.firstFailTime) }}</template>
            </el-table-column>
            <el-table-column prop="lastFailTime" label="最近失败" width="165">
              <template #default="{ row }">{{ formatTime(row.lastFailTime) }}</template>
            </el-table-column>
          </el-table>
          <div v-else class="section-empty">暂无失败记录</div>

          <!-- 向量同步任务水位（参考） -->
          <div class="section-title">
            向量同步任务推进
            <span class="section-tip">job 级水位（vector_sync_state），非本商品专属，仅供参考</span>
          </div>
          <el-table
            v-if="vectorSyncJobs.length"
            :data="vectorSyncJobs"
            border
            size="small"
            class="sub-table"
          >
            <el-table-column prop="jobName" label="任务" min-width="160" />
            <el-table-column prop="lastId" label="游标ID" width="120" align="center" />
            <el-table-column prop="lastUpdateTime" label="最后推进时间" width="170">
              <template #default="{ row }">{{ formatTime(row.lastUpdateTime) }}</template>
            </el-table-column>
            <el-table-column prop="updateTime" label="更新时间" width="170">
              <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
            </el-table-column>
          </el-table>
          <div v-else class="section-empty">暂无任务水位数据</div>
        </template>

        <el-empty v-if="!detail && !detailError && !detailLoading" description="请选择商品查看明细" />
      </div>
    </el-drawer>
      </el-tab-pane>

      <el-tab-pane label="搜图健康监控" name="health" lazy>
        <ImageSearchHealthPanel />
      </el-tab-pane>

      <el-tab-pane label="动态参数配置" name="config" lazy>
        <ImageSearchSyncConfig />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import { getImageSearchSyncProductDetail, getImageSearchSyncProducts } from '@/api'
import { resolveAssetUrl } from '@/utils'
import ImageSearchHealthPanel from '@/components/ImageSearchHealthPanel.vue'
import ImageSearchSyncConfig from '@/views/image-search-sync-config/index.vue'

const activeTab = ref('products')

// ---------- 常量选项 ----------
const productStatusOptions = [
  { value: 0, label: '草稿' },
  { value: 1, label: '已发布' },
  { value: 2, label: '已下架' }
]

const syncStateOptions = [
  { value: 'no_image', label: '无图片/无索引候选' },
  { value: 'pending', label: '待向量同步' },
  { value: 'partial', label: '部分完成' },
  { value: 'failed', label: '同步失败' },
  { value: 'synced', label: '已同步' }
]

// 图片大小优化（甲方需求「搜图同步向量图片大小优化最低」）：
// optimized=原图超像素上限被等比缩略过；original=原图直接向量化（未触发缩略）。
// 这是**服务端真实过滤**（后端按近 500 个商品窗口内的计数筛选，与同步状态同口径）。
const sizeOptimizedOptions = [
  { value: 'optimized', label: '已被大小优化缩略' },
  { value: 'original', label: '原图直接向量化' }
]

// ---------- 列表状态 ----------
const loading = ref(false)
const listError = ref('')
const rows = ref([])
const total = ref(0)
const listNote = ref('')
const listPayload = ref(null)

const query = reactive({
  page: 1,
  size: 20,
  keyword: '',
  status: '',
  syncState: '',
  sizeOptimized: '',
  dateType: 'today'
})
const dateRange = ref([])

const noteText = computed(() => {
  const payload = listPayload.value || {}
  const parts = []
  if (payload.timeRange) {
    const { start, end } = payload.timeRange
    parts.push(start || end ? `时间窗：${start || '…'} ~ ${end || '…'}` : '时间窗：全部')
  }
  if (payload.statsSource) {
    parts.push(`数据源：${payload.statsSource}`)
  }
  if (parts.length) {
    parts.push('口径见后端说明')
  }
  if (listNote.value) {
    parts.push(`说明：${listNote.value}`)
  }
  return parts.join('；')
})

// ---------- 基础格式化 ----------
function num(value) {
  if (value === null || value === undefined || value === '') return 0
  const n = Number(value)
  return Number.isFinite(n) ? n : 0
}

/**
 * 商品名（商品昵称）展示口径 —— 前端唯一入口。
 *
 * 甲方需求第 10 条「商品详情：商品昵称应使用商品描述接口」：
 * 本库 sys_product.name 几乎全为空（实测 756,123 行里仅 24 行非空），真实标题在
 * sys_product.description，所以这里与后端 ProductDisplayNameSupport 保持同一顺序：
 * description 首行 → 后端已解析好的 productName → originalName → 商品ID 兜底。
 * 后端已经按 description 解析过 productName，这里的 candidates 只是让口径在
 * ES 侧字段缺失时也不会回落到"空"或"显示商品ID"。
 */
function productNameText(row) {
  if (!row) return '-'
  const candidates = [
    row.productDescription,
    row.description,
    row.productName,
    row.originalName,
    row.productId
  ]
  for (const candidate of candidates) {
    if (candidate !== null && candidate !== undefined && String(candidate).trim() !== '') {
      return String(candidate).trim()
    }
  }
  return '-'
}

function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ')
}

function getImage(raw) {
  return resolveAssetUrl(raw)
}

function extractErrorMessage(error) {
  const respMsg = error && error.response && error.response.data && error.response.data.message
  const msg = (respMsg || (error && error.message) || '').trim()
  return msg || '请求失败，请稍后重试'
}

function getProductStatusTagType(status) {
  if (status === 1) return 'success'
  if (status === 0) return 'info'
  if (status === 2) return 'danger'
  return 'warning'
}

function getSyncStateTagType(state) {
  if (state === 'synced') return 'success'
  if (state === 'failed') return 'danger'
  if (state === 'partial') return 'warning'
  if (state === 'no_image') return 'info'
  if (state === 'pending') return 'primary'
  return 'info'
}

function getCandidateNoteType(state) {
  if (state === 'failed') return 'error'
  if (state === 'partial') return 'warning'
  if (state === 'synced') return 'success'
  return 'info'
}

// 图片级同步状态：先看错误字段，再看 fact.sync_status(=1 已同步)，无 fact 行为待同步
function getImageSyncTag(row) {
  const hasError = Boolean(row && (row.errorType || row.errorMessage))
  if (hasError) {
    return { text: '失败', type: 'danger' }
  }
  if (row && row.syncStatus === 1) {
    return { text: '已同步', type: 'success' }
  }
  if (row && row.syncStatus !== null && row.syncStatus !== undefined) {
    return { text: '处理中', type: 'warning' }
  }
  return { text: '待同步', type: 'info' }
}

// 大小优化 tooltip：把"原图 → 缩略后"和当时的像素预算讲清楚，避免只看到一个标签
function sizeOptimizedTooltip(row) {
  if (!row) return ''
  const original = row.imageWidth && row.imageHeight ? `${row.imageWidth}×${row.imageHeight}` : '原图'
  const resized = row.embedWidth && row.embedHeight ? `${row.embedWidth}×${row.embedHeight}` : '缩略图'
  const budget = row.embedMaxPixels ? `，向量化像素上限 ${row.embedMaxPixels}` : ''
  return `原图 ${original} 超过像素上限，已等比缩略为 ${resized} 再喂 CLIP${budget}`
}

function sizeOriginalTooltip(row) {
  if (!row) return ''
  const budget = row.embedMaxPixels ? `（向量化像素上限 ${row.embedMaxPixels}）` : ''
  return `原图未超过像素上限${budget}，直接按原图向量化，未触发图片大小优化`
}

// ---------- 参数组装 ----------
function buildParams() {
  const params = {
    page: query.page,
    size: query.size,
    dateType: query.dateType
  }
  if (query.keyword) {
    params.keyword = query.keyword
  }
  if (query.status !== '' && query.status !== null && query.status !== undefined) {
    params.status = Number(query.status)
  }
  if (query.syncState) {
    params.syncState = query.syncState
  }
  if (query.sizeOptimized) {
    params.sizeOptimized = query.sizeOptimized
  }
  if (query.dateType === 'custom') {
    if (!dateRange.value || dateRange.value.length !== 2) {
      ElMessage.warning('选择“自定义”时间范围后，请先选择起止日期')
      return null
    }
    // 后端按 yyyy-MM-dd 解析，结束日期含当天
    params.startDate = dateRange.value[0]
    params.endDate = dateRange.value[1]
  }
  return params
}

// ---------- 列表加载 ----------
async function loadData() {
  const params = buildParams()
  if (!params) return
  loading.value = true
  listError.value = ''
  try {
    const res = await getImageSearchSyncProducts(params)
    const payload = (res && res.data && res.data.data) || {}
    rows.value = Array.isArray(payload.records) ? payload.records : []
    total.value = Number(payload.total) || 0
    listNote.value = payload.note || ''
    listPayload.value = payload
  } catch (error) {
    rows.value = []
    total.value = 0
    listError.value = extractErrorMessage(error)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.page = 1
  loadData()
}

function handleReset() {
  query.page = 1
  query.keyword = ''
  query.status = ''
  query.syncState = ''
  query.sizeOptimized = ''
  query.dateType = 'today'
  dateRange.value = []
  loadData()
}

function handlePageChange(page) {
  query.page = page
  loadData()
}

function handleSizeChange(size) {
  query.size = size
  query.page = 1
  loadData()
}

function handleDateRangeChange(value) {
  if (!value || value.length !== 2) {
    dateRange.value = []
    return
  }
  query.page = 1
  loadData()
}

function handleDateTypeChange(value) {
  query.page = 1
  if (value === 'custom') {
    dateRange.value = []
    return
  }
  dateRange.value = []
  loadData()
}

// ---------- 商品明细 ----------
const drawerVisible = ref(false)
const drawerTitle = ref('商品图片明细')
const detailLoading = ref(false)
const detail = ref(null)
const detailError = ref('')
const currentProduct = ref(null)

const recentFailures = computed(() => (detail.value && Array.isArray(detail.value.recentFailures) ? detail.value.recentFailures : []))
const vectorSyncJobs = computed(() => (detail.value && Array.isArray(detail.value.vectorSyncJobs) ? detail.value.vectorSyncJobs : []))

function openDetail(row) {
  currentProduct.value = row
  const name = (row && row.productName) || ''
  drawerTitle.value = `商品图片明细 #${row && row.productId}${name ? ` · ${name}` : ''}`
  drawerVisible.value = true
  loadDetail(row && row.productId)
}

async function loadDetail(productId) {
  if (!productId) return
  detailLoading.value = true
  detailError.value = ''
  detail.value = null
  try {
    const res = await getImageSearchSyncProductDetail(productId)
    const payload = (res && res.data && res.data.data) || {}
    detail.value = payload
  } catch (error) {
    detailError.value = extractErrorMessage(error)
  } finally {
    detailLoading.value = false
  }
}

onMounted(() => {
  loadData()
})
</script>

<style lang="scss" scoped>
.image-search-product-stats-container {
  .filter-card {
    margin-bottom: 14px;

    .filter-row {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 8px;

      & + .filter-row {
        margin-top: 12px;
      }

      .filter-group {
        display: inline-flex;
        align-items: center;
        gap: 6px;
      }

      .filter-label {
        color: #606266;
        font-size: 14px;
        white-space: nowrap;
      }
    }
  }

  .error-alert {
    margin-bottom: 14px;

    .error-title {
      font-weight: 600;
    }

    .error-body {
      font-size: 13px;
      word-break: break-all;
    }
  }

  .table-card {
    .card-header {
      display: flex;
      align-items: center;
      justify-content: space-between;

      .card-title {
        display: inline-flex;
        align-items: center;
        gap: 8px;

        .total-text {
          color: #909399;
          font-size: 13px;
        }
      }
    }

    .note-bar {
      display: flex;
      align-items: flex-start;
      gap: 6px;
      margin-bottom: 12px;
      padding: 8px 10px;
      border-radius: 4px;
      background: #f4f4f5;
      color: #909399;
      font-size: 12px;
      line-height: 18px;

      .note-icon {
        margin-top: 2px;
        flex-shrink: 0;
      }
    }

    .stats-table {
      .col-header {
        cursor: help;
        white-space: nowrap;
      }

      .num-danger {
        color: #f56c6c;
        font-weight: 600;
      }

      .num-warning {
        color: #e6a23c;
        font-weight: 600;
      }

      .num-success {
        color: #67c23a;
        font-weight: 600;
      }
    }

    .pagination-container {
      display: flex;
      justify-content: flex-end;
      margin-top: 12px;
    }
  }

  .product-thumb {
    width: 52px;
    height: 52px;
    border-radius: 4px;
    border: 1px solid #ebeef5;
    display: inline-flex;
    vertical-align: middle;
    cursor: zoom-in;
  }

  .img-error {
    width: 100%;
    height: 100%;
    display: flex;
    align-items: center;
    justify-content: center;
    background: #f5f7fa;
    color: #c0c4cc;
    font-size: 16px;
  }

  .muted {
    color: #c0c4cc;
  }

  // 明细抽屉
  .drawer-body {
    .retry-row {
      margin-top: 12px;
    }

    .drawer-desc {
      margin-bottom: 12px;

      .num-danger {
        color: #f56c6c;
        font-weight: 600;
      }

      .num-warning {
        color: #e6a23c;
        font-weight: 600;
      }

      .num-success {
        color: #67c23a;
        font-weight: 600;
      }
    }

    .candidate-note {
      margin-bottom: 14px;
    }

    .section-title {
      margin: 18px 0 10px;
      font-size: 14px;
      font-weight: 600;
      color: #303133;

      .section-tip {
        margin-left: 8px;
        font-size: 12px;
        font-weight: normal;
        color: #909399;
      }
    }

    .product-image-strip {
      display: flex;
      flex-wrap: wrap;
      gap: 8px;

      .strip-image {
        width: 72px;
        height: 72px;
        border-radius: 4px;
        border: 1px solid #ebeef5;
        cursor: zoom-in;
      }
    }

    .sub-table {
      margin-top: 8px;

      .row-thumb {
        width: 44px;
        height: 44px;
        border-radius: 4px;
        border: 1px solid #ebeef5;
        cursor: zoom-in;
      }

      .image-status-cell {
        display: flex;
        flex-direction: column;
        align-items: center;
        gap: 2px;
      }

      .error-text {
        color: #f56c6c;
      }

      .url-link {
        color: #409eff;
        text-decoration: none;
        word-break: break-all;

        &:hover {
          text-decoration: underline;
        }
      }
    }

    .section-empty {
      padding: 16px 0;
      color: #909399;
      font-size: 13px;
      text-align: center;
    }
  }
}
</style>
