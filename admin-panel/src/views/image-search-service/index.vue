<template>
  <div class="image-search-service-container">
    <el-card v-if="currentView === 'list'">
      <template #header>
        <div class="card-header">
          <span>搜图服务</span>
          <div class="header-actions">
            <el-button type="primary" @click="handleAdd">新增服务</el-button>
          </div>
        </div>
      </template>

      <el-table v-loading="loading" :data="serviceList" border>
        <el-table-column prop="serviceName" label="服务名称" min-width="150" />
        <el-table-column prop="serviceCode" label="服务编码" width="140" />
        <el-table-column prop="baseUrl" label="Python API地址" min-width="220" show-overflow-tooltip />
        <el-table-column prop="searchProductsPath" label="接口路径" min-width="220" show-overflow-tooltip />
        <el-table-column label="启用" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '是' : '否' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="默认" width="80" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.isDefault" type="warning">默认</el-tag>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column prop="timeoutMs" label="超时(ms)" width="100" />
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="310" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" @click="handleView(row)">查看</el-button>
            <el-button size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button size="small" @click="handleTest(row)">测试</el-button>
            <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!--
      整页遮罩已去掉：统计区和两个 Tab 各自加载，慢的用户/明细请求不再挡住
      已经返回的 12 项统计。这里只保留卡片容器，不再挂 v-loading。
    -->
    <el-card
      v-if="currentView === 'detail'"
      class="sync-card"
    >
      <template #header>
        <div class="card-header">
          <div>
            <el-button class="back-button" @click="backToList">返回</el-button>
            <span>同步状态</span>
            <span v-if="selectedService" class="selected-service">
              {{ selectedService.serviceName }}（{{ selectedService.serviceCode }}）
            </span>
          </div>
          <el-button :loading="syncForceRefreshing" @click="forceRefreshSyncData">重新读取统计</el-button>
        </div>
      </template>

      <div class="sync-date-filter">
        <el-button-group>
          <el-button :type="syncDateType === 'total' ? 'primary' : ''" @click="changeSyncDate('total')">总计</el-button>
          <el-button :type="syncDateType === 'today' ? 'primary' : ''" @click="changeSyncDate('today')">今日</el-button>
          <el-button :type="syncDateType === 'yesterday' ? 'primary' : ''" @click="changeSyncDate('yesterday')">昨日</el-button>
          <el-button :type="syncDateType === 'last7days' ? 'primary' : ''" @click="changeSyncDate('last7days')">过去7日</el-button>
          <el-button :type="syncDateType === 'last30days' ? 'primary' : ''" @click="changeSyncDate('last30days')">过去30日</el-button>
          <el-button :type="syncDateType === 'custom' ? 'primary' : ''" @click="changeSyncDate('custom')">自定义</el-button>
        </el-button-group>
        <el-config-provider :locale="zhCn">
          <el-date-picker
            v-if="showSyncDatePicker"
            v-model="syncDateRange"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            format="YYYY-MM-DD HH:mm:ss"
            value-format="YYYY-MM-DD HH:mm:ss"
            :default-time="syncDateDefaultTime"
            @change="handleSyncDateRangeChange"
          />
        </el-config-provider>
      </div>

      <!--
        简易统计（甲方需求：「统计简易优化 总待同步 已同步 同步失败 一键转存待同步
        批量转存待同步 自动转存 搬家待同步 总用户 已完成用户 剩余用户 进度 最后同步时间」）。
        原来这里是 6 行共 25 个格子（水位、Qdrant、商品索引、各来源图片总数……），
        首屏要渲染 25 块 DOM 且一半是诊断项；现在只保留甲方点名的 12 项，
        其余收进下方「诊断信息」，首屏 DOM 数量减半。
      -->
      <div v-loading="syncLoading" element-loading-text="统计数据加载中..." class="simple-stats">
        <div
          v-for="card in statCards"
          :key="card.key"
          class="stat-card"
          :class="card.tone"
        >
          <div class="stat-label">
            <span>{{ card.label }}</span>
            <el-tooltip v-if="card.tip" :content="card.tip" placement="top">
              <el-icon class="stat-help"><QuestionFilled /></el-icon>
            </el-tooltip>
          </div>
          <div class="stat-value" :class="{ 'stat-value-text': card.key === 'lastSyncTime' }">{{ card.value }}</div>
          <div v-if="card.sub" class="stat-sub">{{ card.sub }}</div>
        </div>
      </div>

      <!--
        诊断项不再占用首屏：水位、Qdrant、商品索引这些数字运维才看，
        甲方要看的是上面 12 项。出现异常时仍给一条可见告警，细节收在折叠面板里。
      -->
      <el-alert
        v-if="overviewWarningText"
        class="stats-error"
        type="warning"
        :closable="false"
        show-icon
        :title="overviewWarningText"
      />

      <el-collapse class="diagnostics">
        <el-collapse-item title="诊断信息（水位 / Qdrant / 数据源 / 商品索引）" name="diagnostics">
          <div class="diag-grid">
            <span>最后ID：{{ syncOverview.lastId ?? 0 }}</span>
            <span>统计快照更新：{{ formatTime(syncOverview.snapshotUpdateTime || syncOverview.stateUpdateTime) }}</span>
            <span>总水位：{{ syncOverview.totalWatermark ?? 0 }}</span>
            <span>当前水位：{{ syncOverview.currentWatermark ?? syncOverview.lastId ?? 0 }}</span>
            <span>Qdrant向量：{{ formatNullable(syncOverview.qdrantVectorCount) }}</span>
            <span>Qdrant有效向量：{{ formatNullable(syncOverview.qdrantValidVectorCount) }}</span>
            <span>商品索引总数：{{ formatCount(syncOverview.totalProducts) }}</span>
            <span>搜图关联商品数：{{ formatCount(syncOverview.imageSearchProducts) }}</span>
            <span>数据源：{{ syncOverview.statsSource || '-' }}</span>
            <span v-if="syncOverview.qdrantCountSource === 'stats_canonical_qdrant_live'">Qdrant向量数为实时点数</span>
            <span v-if="syncOverview.qdrantStatsUrl" class="diag-wide">Qdrant统计接口：{{ syncOverview.qdrantStatsUrl }}</span>
          </div>
          <el-alert
            v-if="syncOverview.qdrantStatsError"
            class="stats-error"
            type="warning"
            :closable="false"
            :title="`Qdrant向量数读取失败：${syncOverview.qdrantStatsError}`"
          />
          <el-alert
            v-if="syncOverview.statsConsistent === false"
            class="stats-error"
            type="error"
            :closable="false"
            :title="`统计口径校验未通过：${(syncOverview.statsConsistencyIssues || []).join('；')}`"
          />
        </el-collapse-item>
      </el-collapse>

      <el-tabs v-model="activeSyncTab" class="sync-tabs" @tab-change="handleSyncTabChange">
        <el-tab-pane label="用户统计" name="users">
          <div class="table-toolbar">
            <div class="filter-group">
              <el-input v-model="userQuery.keyword" placeholder="用户ID/昵称/账号" clearable style="width: 240px" @clear="searchUserStats" @keyup.enter="searchUserStats" />
            </div>
            <div class="filter-group">
              <el-select v-model="userQuery.status" clearable placeholder="用户状态" style="width: 130px" @change="searchUserStats" @clear="searchUserStats">
                <el-option label="未完成" value="unfinished" />
                <el-option label="失败" value="failed" />
                <el-option label="已完成" value="completed" />
              </el-select>
            </div>
            <el-button @click="searchUserStats">搜索</el-button>
            <!--
              2026-11-02 新增（需求：用户统计/商品明细加两个刷新）：
              这里的「刷新」只重新拉取**当前列表**（沿用当前筛选条件与页码），
              不会调用 sync/refresh 重算后端统计快照——那是卡片右上角「重新读取统计」的职责。
              两者刻意分开：列表看的是"这一页现在是什么"，统计看的是"后端刚算出的汇总"。
            -->
            <el-tooltip content="仅重新拉取当前页数据（不重算统计）" placement="top">
              <el-button :loading="userStatsLoading" @click="loadUserStats()">刷新</el-button>
            </el-tooltip>
          </div>
          <!--
            2026-11-02 变更（需求：切换分页时要有 loading）：
            原来这张表没绑 v-loading——userStatsLoading 在切页/搜索时其实已被置 true（见 loadUserStats），
            但页面上没有任何反馈，用户会以为"点了没反应"，还会看到上一页数据挂在那里。
            现在把 loading 直接绑到表格上；静默轮询走 { background: true } 不会置该标记，
            所以后台定时刷新不会让表格莫名闪遮罩。
          -->
          <el-table v-loading="userStatsLoading" element-loading-text="加载中..." :data="userRows" border>
            <el-table-column prop="ownerUserId" label="用户ID" width="100" />
            <el-table-column prop="nickname" label="昵称" min-width="120" />
            <el-table-column prop="username" label="账号" min-width="140" />
            <el-table-column prop="totalImages" label="总图片" width="100" />
            <el-table-column prop="successImages" label="成功" width="100" />
            <el-table-column prop="normalImages" label="普通商品" width="100" />
            <el-table-column prop="moveImages" label="搬家" width="100" />
            <el-table-column prop="oneClickTransferImages" label="一键转存" width="100" />
            <el-table-column prop="batchTransferImages" label="批量转存" width="100" />
            <el-table-column prop="autoTransferImages" label="自动转存" width="100" />
            <el-table-column label="手动发布" width="100">
              <template #default="{ row }">{{ formatNumber(row.manualPublishImages) }}</template>
            </el-table-column>
            <el-table-column prop="pendingImages" label="剩余" width="100" />
            <el-table-column prop="failedImages" label="失败" width="100" />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="row.completed ? 'success' : 'warning'">{{ row.completed ? '完成' : '未完成' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="latestImageUpdateTime" label="最后图片更新时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.latestImageUpdateTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="100" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="primary" @click="viewUserImages(row)">查看图片</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="pagination-container">
            <el-pagination
              background
              layout="total, sizes, prev, pager, next, jumper"
              v-model:current-page="userQuery.page"
              v-model:page-size="userQuery.size"
              :page-sizes="[20, 50, 100]"
              :pager-count="5"
              :total="userTotal"
              :hide-on-single-page="false"
              @current-change="handleUserPageChange"
              @size-change="handleUserSizeChange"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="商品图片明细" name="images">
          <div class="table-toolbar">
            <div class="filter-group">
              <el-input v-model="imageQuery.keyword" placeholder="商品ID/文档ID/商品名/文件名" clearable style="width: 280px" @clear="searchImageItems" @keyup.enter="searchImageItems" />
            </div>
            <div class="filter-group">
              <el-input v-model="imageQuery.userId" placeholder="用户ID" clearable style="width: 120px" @clear="searchImageItems" />
            </div>
            <div class="filter-group">
              <el-input v-model="imageQuery.nickname" placeholder="昵称/账号" clearable style="width: 140px" @clear="searchImageItems" @keyup.enter="searchImageItems" />
            </div>
            <div class="filter-group">
              <el-select v-model="imageQuery.status" clearable placeholder="同步状态" style="width: 130px" @clear="searchImageItems" @change="searchImageItems">
                <el-option label="成功" value="success" />
                <el-option label="剩余" value="pending" />
                <el-option label="失败" value="failed" />
              </el-select>
            </div>
            <!--
              图片大小优化可见性（甲方需求：「目前每个图片同步向量大小是多少kb」）。
              本页数据来自 ES search_stat（Python /stats/images），而图片大小是 Worker 实测写入
              MySQL 的图片大小列，由 Java 在返回前按当前页 indexId 补齐；
              ES 侧无法按该字段过滤，所以这里明确标注"本页筛选"，不做成假的服务端筛选。
            -->
            <div class="filter-group">
              <el-select v-model="imageQuery.sizeOptimized" clearable placeholder="大小优化(本页筛选)" style="width: 170px" @clear="searchImageItems" @change="searchImageItems">
                <el-option label="已被大小优化缩略" value="optimized" />
                <el-option label="原图直接向量化" value="original" />
              </el-select>
            </div>
            <div class="filter-group">
              <el-select v-model="imageQuery.transferSourceType" clearable placeholder="来源" style="width: 130px" @clear="searchImageItems" @change="searchImageItems">
                <el-option label="普通商品" value="normal" />
                <el-option label="搬家商品" value="move" />
                <el-option label="一键转存" value="one_click_transfer" />
                <el-option label="批量转存" value="batch_transfer" />
                <el-option label="自动转存" value="auto_transfer" />
                <el-option label="手动发布" value="manual_publish" />
                <el-option label="旧商品" value="old" />
              </el-select>
            </div>
            <el-button @click="searchImageItems">搜索</el-button>
            <!--
              2026-11-02 新增（需求：用户统计/商品明细加两个刷新）：
              与「用户统计」Tab 的刷新同口径——只重拉当前页（保留关键字/用户ID/昵称/状态/来源/
              大小优化等筛选与页码），不触发 sync/refresh 重算统计。
            -->
            <el-tooltip content="仅重新拉取当前页数据（不重算统计）" placement="top">
              <el-button :loading="imageItemsLoading" @click="loadImageItems()">刷新</el-button>
            </el-tooltip>
          </div>
          <!--
            2026-11-02 变更（需求：切换分页时要有 loading）：
            同「用户统计」Tab——imageItemsLoading 已由 loadImageItems 在切页/搜索时置位，
            这里把它绑到表格上，切页不再出现"没有反馈 + 旧数据"的状态；
            静默轮询（{ background: true }）不置位，不会闪遮罩。
          -->
          <el-table v-loading="imageItemsLoading" element-loading-text="加载中..." :data="imageRowsView" border>
            <el-table-column prop="indexId" label="索引ID" width="90" />
            <el-table-column prop="productId" label="商品ID" width="100" />
            <el-table-column prop="productName" label="商品名" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ getProductNameText(row) }}</template>
            </el-table-column>
            <el-table-column prop="docId" label="文档ID" width="100" />
            <el-table-column prop="ownerUserId" label="用户ID" width="100" />
            <el-table-column prop="nickname" label="昵称" min-width="120" show-overflow-tooltip />
            <el-table-column prop="mimeType" label="类型" width="120" />
            <el-table-column label="来源" width="110">
              <template #default="{ row }">
                <el-tag :type="getTransferSourceType(row.transferSourceType)">
                  {{ row.transferSourceText || getTransferSourceText(row.transferSourceType) }}
                </el-tag>
              </template>
            </el-table-column>
            <!--
              扩展名：ES 侧的 ext 字段实测为空，后端已用同一行已返回的 mimeType（如 jpg）
              派生补齐（不额外拉图/不额外取数）；仍取不到时才显示 "-"，不再留空白单元格。
            -->
            <el-table-column label="扩展名" width="90">
              <template #default="{ row }">
                <span v-if="row.ext">{{ row.ext }}</span>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <!-- 图片大小优化：Worker 实测的"这张图同步向量时多大"，以及是否被缩略 -->
            <el-table-column label="图片大小" min-width="170" show-overflow-tooltip>
              <template #default="{ row }">
                <span v-if="row.imageSizeLabel">{{ row.imageSizeLabel }}</span>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="大小优化" width="150" align="center">
              <template #header>
                <el-tooltip placement="top" content="按 Worker 实测的原图宽高与当时生效的向量化像素上限（IMAGE_MAX_EMBED_PIXELS，默认 4,000,000≈2000×2000）判定：超过上限的图会先等比缩略再喂 CLIP。仅统计已同步过的图片；迁移/采集之前的历史行显示“-”。">
                  <span>大小优化 <el-icon><QuestionFilled /></el-icon></span>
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
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="图片" width="100">
              <template #default="{ row }">
                <button
                  v-if="getImageUrl(row)"
                  type="button"
                  class="image-thumb-button"
                  @click="openImagePreview(row)"
                >
                  <el-image
                    class="image-thumb"
                    :src="getThumbnailUrl(row)"
                    fit="cover"
                    lazy
                  />
                </button>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="图片链接" min-width="260" show-overflow-tooltip>
              <template #default="{ row }">
                <a
                  v-if="getImageUrl(row)"
                  :href="getImageUrl(row)"
                  target="_blank"
                  class="image-url-link"
                >
                  {{ getImageUrl(row) }}
                </a>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="getSyncStatusType(row.syncStatus)">{{ getSyncStatusText(row.syncStatus) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="effectiveUpdateTime" label="更新时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.effectiveUpdateTime) }}</template>
            </el-table-column>
            <el-table-column prop="errorType" label="失败类型" width="130" />
            <el-table-column prop="errorMessage" label="失败原因" min-width="180" show-overflow-tooltip />
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button
                  v-if="row.syncStatus === 'failed'"
                  type="warning"
                  link
                  size="small"
                  :loading="retryingIndexId === row.indexId"
                  @click="handleRetryImage(row)"
                >
                  重试
                </el-button>
                <span v-else>-</span>
              </template>
            </el-table-column>
          </el-table>
          <div class="pagination-container">
            <el-pagination
              background
              layout="total, sizes, prev, pager, next, jumper"
              v-model:current-page="imageQuery.page"
              v-model:page-size="imageQuery.size"
              :page-sizes="[20, 50, 100]"
              :pager-count="5"
              :total="imageTotal"
              :hide-on-single-page="false"
              @current-change="handleImagePageChange"
              @size-change="handleImageSizeChange"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑搜图服务' : '新增搜图服务'"
      width="620px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="130px">
        <el-alert
          class="endpoint-tip"
          type="info"
          :closable="false"
          title="默认服务地址由 Java 商品搜图和管理端统计共同使用，保存后无需重启 Java。"
        />
        <el-form-item label="服务名称" prop="serviceName">
          <el-input v-model="form.serviceName" placeholder="如：正式搜图服务" />
        </el-form-item>
        <el-form-item label="服务编码" prop="serviceCode">
          <el-input v-model="form.serviceCode" placeholder="如：prod、test" :disabled="isEdit" />
        </el-form-item>
        <el-form-item label="Python API地址" prop="baseUrl">
          <el-input v-model="form.baseUrl" placeholder="如：https://1.100xc.top" />
        </el-form-item>
        <el-form-item label="商品搜图路径" prop="searchProductsPath">
          <el-input v-model="form.searchProductsPath" placeholder="/image-proud/search/products" />
        </el-form-item>
        <el-form-item label="请求超时" prop="timeoutMs">
          <el-input-number v-model="form.timeoutMs" :min="1000" :max="60000" :step="500" />
          <span class="unit-text">毫秒</span>
        </el-form-item>
        <el-form-item label="启用服务">
          <el-switch v-model="form.enabled" @change="handleEnabledChange" />
        </el-form-item>
        <el-form-item label="设为默认">
          <el-switch v-model="form.isDefault" :disabled="!form.enabled" />
          <span class="unit-text">实际搜图默认使用该服务</span>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" placeholder="请输入备注" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="imagePreviewVisible"
      width="760px"
      custom-class="image-preview-dialog"
      append-to-body
    >
      <div class="image-preview-wrap">
        <img v-if="previewImageUrl" :src="previewImageUrl" class="image-preview" alt="图片预览" />
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import {
  createImageSearchService,
  deleteImageSearchService,
  getImageSearchServiceList,
  getImageSearchSyncImages,
  getImageSearchSyncOverview,
  getImageSearchSyncUsers,
  refreshImageSearchSyncStats,
  retryImageSearchSync,
  testImageSearchService,
  updateImageSearchService
} from '@/api'
import { resolveAssetUrl } from '@/utils'
import { getCurrentApiOrigin, getLocalApiOrigin } from '@/config/env'

const loading = ref(false)
const saving = ref(false)
const syncLoading = ref(false)
const syncForceRefreshing = ref(false)
const userStatsLoading = ref(false)
const imageItemsLoading = ref(false)
const currentView = ref('list')
const dialogVisible = ref(false)
const imagePreviewVisible = ref(false)
const previewImageUrl = ref('')
const isEdit = ref(false)
const formRef = ref(null)
const serviceList = ref([])
const selectedService = ref(null)
const syncOverview = ref({})
// 首次概览返回前，12 张卡片显示「—」而不是 0：
// 否则页面一打开会先闪一排 0，看起来像"统计全是 0"。
const syncOverviewLoaded = ref(false)
const syncDateType = ref('total')
const showSyncDatePicker = ref(false)
const syncDateRange = ref([])
const syncDateDefaultTime = [new Date(2000, 0, 1, 0, 0, 0), new Date(2000, 0, 1, 23, 59, 59)]
const activeSyncTab = ref('users')
const userRows = ref([])
const userTotal = ref(0)
const imageRows = ref([])
const imageTotal = ref(0)
const retryingIndexId = ref(null)
// 概览和明细各自加载：慢的明细请求不能再用整页遮罩挡住已经返回的统计卡片。
const syncPageLoading = computed(() => syncLoading.value)
let syncRefreshTimer = null
let syncTableRefreshTimer = null
let syncRefreshing = false
let syncTableRefreshing = false
let syncDataRequestId = 0
let syncOverviewRequestId = 0
let syncOverviewInFlight = false
let userStatsRequestId = 0
let imageItemsRequestId = 0
let previewImageRequestSeq = 0

const userQuery = reactive({
  page: 1,
  size: 20,
  keyword: '',
  status: ''
})

const imageQuery = reactive({
  page: 1,
  size: 20,
  keyword: '',
  userId: '',
  nickname: '',
  status: '',
  transferSourceType: '',
  // 仅本页筛选（图片大小由 Java 读取 MySQL 实测值补齐，ES 侧无法过滤），见 loadImageItems 注释
  sizeOptimized: ''
})

const defaultForm = {
  id: null,
  serviceName: '',
  serviceCode: '',
  baseUrl: '',
  searchProductsPath: '/image-proud/search/products',
  enabled: true,
  isDefault: false,
  timeoutMs: 3000,
  remark: ''
}

const form = reactive({ ...defaultForm })

const rules = {
  serviceName: [{ required: true, message: '请输入服务名称', trigger: 'blur' }],
  serviceCode: [{ required: true, message: '请输入服务编码', trigger: 'blur' }],
  baseUrl: [{ required: true, message: '请输入服务地址', trigger: 'blur' }],
  searchProductsPath: [{ required: true, message: '请输入商品搜图路径', trigger: 'blur' }]
}

function normalizeRow(row = {}) {
  return {
    ...row,
    enabled: row.enabled === true || row.enabled === 1,
    isDefault: row.isDefault === true || row.isDefault === 1
  }
}

function resetForm(row) {
  Object.assign(form, defaultForm, row ? normalizeRow(row) : {})
}

function handleEnabledChange(enabled) {
  if (!enabled) {
    form.isDefault = false
  }
}

async function loadList() {
  loading.value = true
  try {
    const res = await getImageSearchServiceList()
    const data = res && res.data && res.data.data
    serviceList.value = Array.isArray(data) ? data.map(normalizeRow) : []
  } catch (error) {
    ElMessage.error(error.message || '获取搜图服务配置失败')
  } finally {
    loading.value = false
  }
}

function handleAdd() {
  isEdit.value = false
  resetForm()
  dialogVisible.value = true
}

function handleEdit(row) {
  isEdit.value = true
  resetForm(row)
  dialogVisible.value = true
}

function handleView(row) {
  selectedService.value = normalizeRow(row)
  currentView.value = 'detail'
  loadSyncData()
  startSyncAutoRefresh()
}

function backToList() {
  currentView.value = 'list'
  stopSyncAutoRefresh()
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    const payload = { ...form }
    if (isEdit.value) {
      await updateImageSearchService(form.id, payload)
    } else {
      await createImageSearchService(payload)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadList()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.serviceName}」吗？`, '提示', {
      type: 'warning'
    })
  } catch (error) {
    return
  }

  try {
    await deleteImageSearchService(row.id)
    ElMessage.success('删除成功')
    loadList()
  } catch (error) {
    ElMessage.error(error.message || '删除失败')
  }
}

async function handleTest(row) {
  try {
    await testImageSearchService(row.id)
    ElMessage.success('连接正常')
  } catch (error) {
    ElMessage.error(error.message || '连接测试失败')
  }
}

async function loadSyncData() {
  const requestId = ++syncDataRequestId
  syncLoading.value = true
  // 明细接口内部独立处理 loading/error；先并行发出，但整页遮罩只等待概览。
  const detailPromise = activeSyncTab.value === 'images' ? loadImageItems() : loadUserStats()
  try {
    await loadSyncOverview({ force: true })
    if (requestId !== syncDataRequestId) return
  } catch (error) {
    ElMessage.error(error.message || '加载同步概览失败')
  } finally {
    if (requestId === syncDataRequestId) {
      syncLoading.value = false
    }
  }
  await detailPromise
}

async function forceRefreshSyncData() {
  if (syncForceRefreshing.value) return
  const requestId = ++syncDataRequestId
  syncForceRefreshing.value = true
  syncLoading.value = true
  try {
    await refreshImageSearchSyncStats({
      serviceId: selectedService.value?.id
    })
    if (requestId !== syncDataRequestId) return
    await loadSyncOverview({ force: true })
    if (requestId !== syncDataRequestId) return
    if (activeSyncTab.value === 'images') {
      await loadImageItems()
    } else {
      await loadUserStats()
    }
    ElMessage.success('统计数据已重新读取')
  } catch (error) {
    ElMessage.error(error.message || '刷新同步数据失败')
  } finally {
    if (requestId === syncDataRequestId) {
      syncLoading.value = false
    }
    syncForceRefreshing.value = false
  }
}

async function refreshSyncDataQuietly() {
  if (currentView.value !== 'detail' || syncRefreshing || syncPageLoading.value || syncForceRefreshing.value) return
  if (typeof document !== 'undefined' && document.hidden) return
  syncRefreshing = true
  try {
    await loadSyncOverview()
  } finally {
    syncRefreshing = false
  }
}

async function refreshActiveSyncTableQuietly() {
  const tableLoading = activeSyncTab.value === 'images' ? imageItemsLoading.value : userStatsLoading.value
  if (currentView.value !== 'detail' || syncTableRefreshing || tableLoading || syncForceRefreshing.value) return
  if (typeof document !== 'undefined' && document.hidden) return
  syncTableRefreshing = true
  try {
    if (activeSyncTab.value === 'images') {
      await loadImageItems({ background: true })
    } else {
      await loadUserStats({ background: true })
    }
  } finally {
    syncTableRefreshing = false
  }
}

function startSyncAutoRefresh() {
  stopSyncAutoRefresh()
  // 轮询节奏（甲方需求「优化页面加载速度」）：
  // 原来概览 5 秒一次、明细表 15 秒一次，一次概览在 Java 侧会串行打到
  // Python /stats/overview（必要时再加 /stats/canonical 实时读 Qdrant），
  // 页面开着不动也持续压后端，而且每次返回都会整块重渲染 25 个统计格。
  // 现在：概览 30 秒、明细 60 秒，且页面切到后台（document.hidden）时直接跳过。
  syncRefreshTimer = window.setInterval(refreshSyncDataQuietly, 30000)
  syncTableRefreshTimer = window.setInterval(refreshActiveSyncTableQuietly, 60000)
}

function stopSyncAutoRefresh() {
  if (syncRefreshTimer) {
    window.clearInterval(syncRefreshTimer)
    syncRefreshTimer = null
  }
  if (syncTableRefreshTimer) {
    window.clearInterval(syncTableRefreshTimer)
    syncTableRefreshTimer = null
  }
}

function handleSyncTabChange(tabName) {
  if (tabName === 'images') {
    loadImageItems()
  } else if (tabName === 'users') {
    loadUserStats()
  }
}

async function loadSyncOverview(options = {}) {
  // 静默轮询时同一时刻只允许一个概览请求：旧实现只用 requestId 丢弃过期结果，
  // 请求本身仍会全部打到 Java→Python，页面卡顿时反而越堆越多。
  // 显式操作（进页、切日期、重新读取统计）用 force 绕过，保证点了一定会刷新。
  if (syncOverviewInFlight && !options.force) return
  const requestId = ++syncOverviewRequestId
  syncOverviewInFlight = true
  try {
    const res = await getImageSearchSyncOverview({
      serviceId: selectedService.value && selectedService.value.id,
      ...getSyncDateParams()
    })
    if (requestId !== syncOverviewRequestId) return
    syncOverview.value = res && res.data && res.data.data ? res.data.data : {}
    syncOverviewLoaded.value = true
  } finally {
    syncOverviewInFlight = false
  }
}

async function loadUserStats({ background = false } = {}) {
  const requestId = ++userStatsRequestId
  if (!background) {
    userStatsLoading.value = true
  }
  const params = {
    serviceId: selectedService.value && selectedService.value.id,
    ...userQuery,
    status: userQuery.status || undefined,
    ...getSyncDateParams()
  }
  try {
    const res = await getImageSearchSyncUsers(params)
    if (requestId !== userStatsRequestId) return
    const data = unwrapPageData(res)
    userRows.value = data.records || data.items || data.list || []
    userTotal.value = getPageTotal(data, userRows.value)
  } catch (error) {
    if (!background && requestId === userStatsRequestId) {
      ElMessage.error(error.message || '加载用户统计失败')
    }
  } finally {
    if (!background && requestId === userStatsRequestId) {
      userStatsLoading.value = false
    }
  }
}

function searchUserStats() {
  userQuery.page = 1
  loadUserStats()
}

async function loadImageItems({ background = false } = {}) {
  const requestId = ++imageItemsRequestId
  if (!background) {
    imageItemsLoading.value = true
  }
  const params = {
    serviceId: selectedService.value && selectedService.value.id,
    keyword: imageQuery.keyword,
    page: imageQuery.page,
    size: imageQuery.size,
    userId: imageQuery.userId || undefined,
    nickname: imageQuery.nickname || undefined,
    status: imageQuery.status || undefined,
    transferSourceType: imageQuery.transferSourceType || undefined,
    ...getSyncDateParams()
  }
  try {
    const res = await getImageSearchSyncImages(params)
    if (requestId !== imageItemsRequestId) return
    const data = unwrapPageData(res)
    imageRows.value = data.records || data.items || data.list || []
    imageTotal.value = getPageTotal(data, imageRows.value)
  } catch (error) {
    if (!background && requestId === imageItemsRequestId) {
      ElMessage.error(error.message || '加载商品图片明细失败')
    }
  } finally {
    if (!background && requestId === imageItemsRequestId) {
      imageItemsLoading.value = false
    }
  }
}

function searchImageItems() {
  imageQuery.page = 1
  loadImageItems()
}

function handleUserPageChange(page) {
  userQuery.page = page
  loadUserStats()
}

function handleUserSizeChange(size) {
  userQuery.size = size
  userQuery.page = 1
  loadUserStats()
}

function handleImagePageChange(page) {
  imageQuery.page = page
  loadImageItems()
}

function handleImageSizeChange(size) {
  imageQuery.size = size
  imageQuery.page = 1
  loadImageItems()
}

async function handleRetryImage(row) {
  const indexId = row && (row.indexId ?? row.index_id)
  if (!indexId) {
    ElMessage.warning('缺少索引ID，无法重试')
    return
  }
  const serviceId = selectedService.value && selectedService.value.id
  try {
    await ElMessageBox.confirm(
      `确认重试该失败图片吗？\n（indexId=${indexId}，将重置为待同步）`,
      '失败重试',
      { type: 'warning', confirmButtonText: '重试', cancelButtonText: '取消' }
    )
  } catch (canceled) {
    return
  }
  retryingIndexId.value = indexId
  try {
    const res = await retryImageSearchSync(serviceId, [indexId])
    const data = res.data || res
    const resetCount = Number(data.reset ?? data.data?.reset ?? 0)
    if (resetCount > 0) {
      ElMessage.success(`已加入重试队列（重置 ${resetCount} 条）`)
      loadImageItems()
      loadSyncOverview()
    } else {
      ElMessage.info('该图片不在永久失败队列中（可能已自动重试中），已刷新列表')
      loadImageItems()
    }
  } catch (error) {
    ElMessage.error(error.message || '重试失败，请稍后再试')
  } finally {
    retryingIndexId.value = null
  }
}

function viewUserImages(row) {
  activeSyncTab.value = 'images'
  imageQuery.page = 1
  imageQuery.userId = row && row.ownerUserId ? String(row.ownerUserId) : ''
  imageQuery.status = ''
  imageQuery.keyword = ''
  imageQuery.nickname = ''
  imageQuery.transferSourceType = ''
  imageQuery.sizeOptimized = ''
  loadImageItems()
}

const SYNC_CUSTOM_DEFAULT_DAYS = 7

function hasValidSyncDateRange(range = syncDateRange.value) {
  return Array.isArray(range) && range.length === 2 && !!range[0] && !!range[1]
}

function buildDefaultSyncDateRange() {
  const end = new Date()
  const start = new Date()
  start.setDate(start.getDate() - (SYNC_CUSTOM_DEFAULT_DAYS - 1))
  start.setHours(0, 0, 0, 0)
  end.setHours(23, 59, 59, 0)
  return [formatDateTime(start), formatDateTime(end)]
}

function changeSyncDate(type) {
  syncDateType.value = type
  showSyncDatePicker.value = type === 'custom'
  if (type === 'custom') {
    // 自定义：先给一个合理默认区间（近7天）再立即查询，
    // 否则只弹选择器不下发查询，且 syncDateType 已为 custom 时后端会按"仅今天"算
    if (!hasValidSyncDateRange()) {
      syncDateRange.value = buildDefaultSyncDateRange()
    }
    loadSyncData()
    return
  }
  syncDateRange.value = []
  loadSyncData()
}

function handleSyncDateRangeChange(value) {
  if (hasValidSyncDateRange(value)) {
    syncDateType.value = 'custom'
    loadSyncData()
    return
  }
  // 清空/只选了一端：退回总计，绝不能停留在 custom（后端把 custom 当"仅今天"）
  syncDateType.value = 'total'
  syncDateRange.value = []
  loadSyncData()
}

function getSyncDateParams() {
  if (syncDateType.value === 'custom') {
    if (hasValidSyncDateRange()) {
      return {
        dateType: 'custom',
        startDate: formatDateTime(syncDateRange.value[0]),
        endDate: formatDateTime(syncDateRange.value[1])
      }
    }
    // 兜底：没有合法区间就不下发 custom。
    // 静默轮询（5s/15s）也走这里，避免持续带着坏参数请求
    return { dateType: 'total' }
  }
  return { dateType: syncDateType.value || 'total' }
}

function formatDateTime(value) {
  if (!value) return ''
  if (typeof value === 'string') return value
  const date = new Date(value)
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  const hours = String(date.getHours()).padStart(2, '0')
  const minutes = String(date.getMinutes()).padStart(2, '0')
  const seconds = String(date.getSeconds()).padStart(2, '0')
  return `${year}-${month}-${day} ${hours}:${minutes}:${seconds}`
}

function unwrapPageData(res) {
  if (!res) return {}
  if (res.data && res.data.data) return res.data.data
  if (res.data) return res.data
  return res
}

function getPageTotal(data, rows) {
  const total = data && (data.total ?? data.totalElements ?? data.count)
  if (total !== undefined && total !== null && total !== '') {
    return Number(total) || 0
  }
  return Array.isArray(rows) ? rows.length : 0
}

function getSyncStatusType(status) {
  if (status === 'success') return 'success'
  if (status === 'failed') return 'danger'
  return 'warning'
}

function getSyncStatusText(status) {
  if (status === 'success') return '成功'
  if (status === 'failed') return '失败'
  return '剩余'
}

// 图片大小优化（甲方需求「目前每个图片同步向量大小是多少kb」）：
// - imageRows 保存后端返回的原始行（含 Java 从 MySQL 补齐的 imageSizeLabel/sizeOptimized）
// - imageRowsView 只是**本页筛选**结果：ES 侧没有这些字段，无法做真正的服务端过滤，
//   因此筛选框明确标注"本页筛选"，避免出现"筛选后永远 0 条"的误解。
const imageRowsView = computed(() => {
  const filter = imageQuery.sizeOptimized
  if (!filter) return imageRows.value
  return imageRows.value.filter((row) => {
    if (filter === 'optimized') return row && row.sizeOptimized === true
    if (filter === 'original') return row && row.sizeOptimized === false
    return true
  })
})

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

/**
 * 12 项简易统计卡片（甲方需求点名的字段，顺序即页面顺序）。
 *
 * 数据全部来自后端同一次 /sync/overview：
 * - 总待同步 / 已同步 / 同步失败 = pendingImages / successImages / failedImages（sync_status 0/1/2）
 * - 四个来源待同步 = transferPendingStats.*PendingImages（Python 按 source_type + sync_status=0 聚合）
 * - 总用户 / 已完成 / 剩余 = totalUsers / completedUsers / remainingUsers
 * - 进度 = userProgressPercent（用户完成率，Java 侧算好；不再用图片级 progressPercent）
 * - 最后同步时间 = lastSyncTime
 *
 * 「取不到」一律显示 `-`：旧镜像不返回 transferPendingStats 时，四个来源卡是 `-` 而不是 0。
 */
const statCards = computed(() => {
  const overview = syncOverview.value || {}
  const pendingStats = overview.transferPendingStats || {}
  const pendingAvailable = pendingStats.available !== false && overview.transferPendingStats != null
  const countText = (value) => (syncOverviewLoaded.value ? formatCount(value) : '—')
  const pendingText = (key) => {
    if (!pendingAvailable) return '-'
    const raw = pendingStats[key]
    return raw === null || raw === undefined ? '-' : formatCount(raw)
  }
  const progress = userProgressPercent.value
  return [
    {
      key: 'pending',
      label: '总待同步',
      value: countText(overview.pendingImages),
      tone: 'warn',
      tip: 'sync_status=0 的图片关联数：已进入待同步队列、还没同步成功的图片（不含已删除商品、已删除文档、视频、旧商品）'
    },
    {
      key: 'synced',
      label: '已同步',
      value: countText(overview.successImages),
      tone: 'ok',
      tip: 'sync_status=1 的图片关联数：已经生成向量并写入 Qdrant 的图片'
    },
    {
      key: 'failed',
      label: '同步失败',
      value: countText(overview.failedImages),
      tone: 'danger',
      tip: 'sync_status=2 的图片关联数：进入永久失败队列，需要在「商品图片明细」里重试'
    },
    {
      key: 'oneClickPending',
      label: '一键转存待同步',
      value: pendingText('oneClickPendingImages'),
      tone: 'warn',
      tip: '来源=一键转存 且 sync_status=0 的图片数'
    },
    {
      key: 'batchPending',
      label: '批量转存待同步',
      value: pendingText('batchPendingImages'),
      tone: 'warn',
      tip: '来源=批量转存 且 sync_status=0 的图片数'
    },
    {
      key: 'autoPending',
      label: '自动转存',
      value: pendingText('autoPendingImages'),
      tone: 'warn',
      tip: '自动转存来源里还没同步的图片数（sync_status=0）'
    },
    {
      key: 'movePending',
      label: '搬家待同步',
      value: pendingText('movePendingImages'),
      tone: 'warn',
      tip: '来源=搬家商品 且 sync_status=0 的图片数'
    },
    {
      key: 'totalUsers',
      label: '总用户',
      value: countText(overview.totalUsers),
      tone: '',
      tip: '名下有图片关联记录的用户数（按 owner_user_id 去重）'
    },
    {
      key: 'completedUsers',
      label: '已完成用户',
      value: countText(overview.completedUsers),
      tone: 'ok',
      tip: '名下图片全部同步成功（没有待同步、也没有失败）的用户数'
    },
    {
      key: 'remainingUsers',
      label: '剩余用户',
      value: countText(overview.remainingUsers),
      tone: 'warn',
      tip: '还有待同步或失败图片的用户数；总用户 = 已完成用户 + 剩余用户'
    },
    {
      key: 'progress',
      label: '进度',
      value: progress === null ? '-' : `${progress}%`,
      tone: 'ok',
      tip: '用户完成率 = 已完成用户 ÷ 总用户；剩余用户为 0 时显示 100%'
    },
    {
      key: 'lastSyncTime',
      label: '最后同步时间',
      value: syncOverviewLoaded.value
        ? formatTime(overview.lastSyncTime || overview.lastUpdateTime)
        : '—',
      tone: '',
      tip: 'Worker 最近一次成功同步的时间（取快照与运行时进度里较新的一个）'
    }
  ]
})

/**
 * 用户完成率。
 *
 * 优先用后端算好的 userProgressPercent（Java 已按 已完成用户/总用户 固化为两位小数）；
 * 老后端没有该字段时按同一口径在前端兜底，绝不回落到图片级 progressPercent。
 */
const userProgressPercent = computed(() => {
  const overview = syncOverview.value || {}
  const raw = overview.userProgressPercent
  if (raw !== null && raw !== undefined && raw !== '') {
    const parsed = Number(raw)
    return Number.isFinite(parsed) ? Math.round(parsed * 100) / 100 : null
  }
  const total = Number(overview.totalUsers)
  const completed = Number(overview.completedUsers)
  if (!Number.isFinite(total) || !Number.isFinite(completed)) return null
  if (total <= 0) return 100
  return Math.round((completed * 10000) / total) / 100
})

/**
 * 顶部一行告警：只在「数据可信度有问题」时出现，细节在下方诊断折叠面板里。
 */
const overviewWarningText = computed(() => {
  const overview = syncOverview.value || {}
  const parts = []
  if (overview.statsConsistent === false) {
    parts.push('统计口径校验未通过（展开「诊断信息」查看明细）')
  }
  if (overview.qdrantStatsError) {
    parts.push('Qdrant 向量数读取失败，其余统计不受影响')
  }
  if (overview.transferPendingStats && overview.transferPendingStats.available === false) {
    parts.push('当前搜图服务未返回「按来源待同步」，四个来源卡片显示为「-」')
  }
  return parts.join('；')
})

/**
 * 商品名（商品昵称）展示口径 —— 与后端 ProductDisplayNameSupport 同一个顺序。
 *
 * 甲方需求第 8/10 条：本页明细行来自 ES search_stat，ES 侧**不存商品名**
 * （productName/originalName 实测恒为 null），所以历史上前端只能退到 productId，
 * 「商品名」列显示的就是一串数字ID —— 看起来就是"商品名没统计"。
 * 现在：后端按当前页 productId 从 sys_product.description 补齐商品名（description 首行优先），
 * 前端这里只在后端字段缺失时才继续往后退，并且把 description 排在 productName 之前，
 * 保证与「搜图同步统计」页的名字口径完全一致。
 */
function getProductNameText(row) {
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

function getTransferSourceText(type) {
  if (type === 'move') return '搬家商品'
  if (type === 'one_click_transfer') return '一键转存'
  if (type === 'auto_transfer') return '自动转存'
  if (type === 'batch_transfer') return '批量转存'
  if (type === 'manual_publish') return '手动发布'
  if (type === 'old') return '旧商品'
  return '普通商品'
}

function getTransferSourceType(type) {
  if (type === 'auto_transfer') return 'success'
  if (type === 'one_click_transfer') return 'primary'
  if (type === 'move') return 'info'
  if (type === 'batch_transfer') return 'warning'
  if (type === 'manual_publish') return 'primary'
  if (type === 'old') return 'danger'
  return 'info'
}

function getImageUrl(row) {
  const raw = row && row.imageUrl
  if (!raw) return ''
  // 后端 image_base_url 为空时返回 /api/files/xxx 相对路径，交给全局资源解析器补全
  // （域名来自 config/env.js 的环境配置，不硬编码 IP）
  const resolved = resolveAssetUrl(String(raw))
  if (!resolved) return ''
  // 开发服务器可能通过 .env.development 的 VUE_APP_API_ENV 直连 test/online 后端，
  // 此时通用解析器会把相对/本机地址落到 127.0.0.1（本机没有服务），需改回当前后端域名
  const apiOrigin = getCurrentApiOrigin()
  const localOrigin = getLocalApiOrigin()
  if (apiOrigin && localOrigin && apiOrigin !== localOrigin && resolved.startsWith(`${localOrigin}/`)) {
    return `${apiOrigin}${resolved.slice(localOrigin.length)}`
  }
  return resolved
}

function getThumbnailUrl(row) {
  return getImageUrl(row)
}

function withPreviewCacheBuster(url) {
  if (!url) return ''
  if (/^(data|blob):/i.test(url)) return url
  const separator = url.indexOf('?') === -1 ? '?' : '&'
  return `${url}${separator}_t=${Date.now()}`
}

function findImageRowByIndexId(indexId) {
  if (indexId === null || indexId === undefined || indexId === '') return null
  const key = String(indexId)
  return imageRows.value.find(item => String((item && (item.indexId ?? item.index_id)) ?? '') === key) || null
}

async function openImagePreview(row) {
  const indexId = row && (row.indexId ?? row.index_id)
  const cachedUrl = getImageUrl(row)
  if (cachedUrl) {
    // 先用列表行里的 URL 立即出图（带时间戳查询串，绕开浏览器对同 URL 换图的旧缓存）
    previewImageUrl.value = withPreviewCacheBuster(cachedUrl)
    imagePreviewVisible.value = true
  }
  // 列表行只是上一次查询的快照；点开时按 indexId 静默重拉一次列表再取最新行。
  // 后端没有单条图片明细接口（/sync/images 只接受 page/size/筛选参数，没有 indexId），
  // 所以只能整页静默刷新，靠 indexId 定位最新那条。
  const requestSeq = ++previewImageRequestSeq
  await loadImageItems({ background: true })
  if (requestSeq !== previewImageRequestSeq) return
  const latestRow = findImageRowByIndexId(indexId)
  const latestUrl = latestRow ? getImageUrl(latestRow) : cachedUrl
  if (!latestUrl) {
    if (!cachedUrl) ElMessage.warning('未获取到该图片地址，请稍后重试')
    return
  }
  previewImageUrl.value = withPreviewCacheBuster(latestUrl)
  imagePreviewVisible.value = true
}

function formatTime(value) {
  if (value === null || value === undefined || value === '') return '-'
  if (typeof value === 'number') {
    const fromTimestamp = new Date(value)
    return Number.isNaN(fromTimestamp.getTime()) ? String(value) : formatLocalDateTime(fromTimestamp)
  }
  const text = String(value).trim()
  if (!text) return '-'
  // 纯日期串不含时刻：JS 会把 date-only 当 UTC 零点解析，本地化会凭空多出 8 小时，故原样返回
  if (/^\d{4}-\d{2}-\d{2}$/.test(text)) return text
  // 带时区标记（Z / ±HH:MM / 毫秒偏移）的串按绝对时刻解析后本地化（UTC → 北京时间 +8）；
  // 不带时区标记的串按本地时间解析，输出与原值一致，不会重复偏移
  const date = new Date(text.replace(' ', 'T'))
  if (Number.isNaN(date.getTime())) return text.replace('T', ' ')
  return formatLocalDateTime(date)
}

function formatNumber(value) {
  const number = Number(value)
  return Number.isFinite(number) ? number : 0
}

/**
 * 统计卡片用的计数格式：千分位 + 四舍五入。
 *
 * 统计卡片上出现的是百万级数字（待同步 54 万+），不加千分位甲方根本数不清位数；
 * 明细表里的 formatNumber 保持返回数字，避免影响表格排序/对齐。
 */
function formatCount(value) {
  const number = Number(value)
  if (!Number.isFinite(number)) return '0'
  return Math.round(number).toLocaleString('zh-CN')
}

function formatLocalDateTime(date) {
  const pad = number => String(number).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} `
    + `${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function formatNullable(value) {
  return value === null || value === undefined || value === '' ? '-' : value
}

onMounted(() => {
  loadList()
})

onUnmounted(() => {
  stopSyncAutoRefresh()
})
</script>

<style lang="scss" scoped>
.image-search-service-container {
  .sync-card {
    margin-top: 16px;
  }

  .card-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  .header-actions {
    display: flex;
    gap: 8px;
  }

  .back-button {
    margin-right: 12px;
  }

  .selected-service {
    margin-left: 12px;
    color: #606266;
    font-size: 13px;
  }

  .sync-date-filter {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 14px;
  }

  /* ---------- 12 项简易统计 ---------- */
  /* auto-fill + minmax：宽屏一行 6 个，窄屏自动折成 4/3/2 个，不需要写响应式断点 */
  .simple-stats {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
    gap: 10px;
    margin-bottom: 10px;
    min-height: 88px;
  }

  .stat-card {
    padding: 12px 14px;
    border: 1px solid #ebeef5;
    border-left: 3px solid #dcdfe6;
    border-radius: 4px;
    background: #fafafa;
    transition: border-color 0.2s, box-shadow 0.2s;

    &:hover {
      box-shadow: 0 2px 8px rgba(64, 158, 255, 0.08);
    }

    &.warn {
      border-left-color: #e6a23c;
    }

    &.ok {
      border-left-color: #67c23a;
    }

    &.danger {
      border-left-color: #f56c6c;
    }

  }

  .stat-label {
    display: flex;
    align-items: center;
    gap: 4px;
    color: #606266;
    font-size: 13px;
    line-height: 18px;
    white-space: nowrap;

    .stat-help {
      color: #c0c4cc;
      font-size: 13px;
      cursor: help;
    }
  }

  .stat-value {
    margin-top: 6px;
    color: #303133;
    font-size: 22px;
    font-weight: 600;
    line-height: 1.25;
    word-break: break-all;

    /* 时间文本用小一号字并允许在空格处折行，和其它数字卡片视觉重量对齐 */
    &.stat-value-text {
      margin-top: 8px;
      font-size: 13px;
      font-weight: 500;
      color: #606266;
      line-height: 18px;
      word-break: normal;
    }
  }

  .stat-card.warn .stat-value {
    color: #e6a23c;
  }

  .stat-card.ok .stat-value {
    color: #67c23a;
  }

  .stat-card.danger .stat-value {
    color: #f56c6c;
  }

  .stat-sub {
    margin-top: 4px;
    color: #909399;
    font-size: 12px;
    line-height: 16px;
  }

  /* ---------- 诊断信息 ---------- */
  .diagnostics {
    margin: 4px 0 16px;
    border-top: none;

    :deep(.el-collapse-item__header) {
      height: 36px;
      color: #909399;
      font-size: 13px;
      border-bottom: none;
    }

    :deep(.el-collapse-item__wrap) {
      border-bottom: none;
    }
  }

  .diag-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
    gap: 6px 16px;
    padding: 4px 0 8px;
    color: #606266;
    font-size: 13px;

    .diag-wide {
      grid-column: 1 / -1;
      word-break: break-all;
    }
  }

  .stats-error {
    margin: 8px 0 12px;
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

  .image-thumb-button {
    display: inline-flex;
    width: 56px;
    height: 56px;
    padding: 0;
    border: 1px solid #ebeef5;
    border-radius: 4px;
    background: #fff;
    cursor: zoom-in;
    overflow: hidden;
    vertical-align: middle;
  }

  .image-thumb {
    width: 56px;
    height: 56px;
    display: block;
  }

  .image-url-link {
    color: #409eff;
    text-decoration: none;
  }

  .image-url-link:hover {
    text-decoration: underline;
  }

  .image-preview-wrap {
    display: flex;
    justify-content: center;
    align-items: center;
    min-height: 320px;
  }

  .image-preview {
    display: block;
    max-width: 100%;
    max-height: 72vh;
    object-fit: contain;
  }

  .pagination-container {
    display: flex;
    justify-content: flex-end;
    margin-top: 12px;
  }

  .unit-text {
    margin-left: 10px;
    color: #606266;
  }
}
</style>
