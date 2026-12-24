<template>
  <div class="es-sync-stats-container">
    <el-card v-loading="loading" element-loading-text="数据加载中...">
      <template #header>
        <div class="card-header">
          <div class="header-left">
            <span class="title">ES同步统计</span>
            <span v-if="overview.snapshotAt" class="header-sub">全量快照：{{ overview.snapshotAt }}</span>
            <span v-if="overview.costMillis" class="header-sub">快照耗时 {{ overview.costMillis }} ms</span>
            <!-- 商品表侧分母（一共 / 类型 / 分类 / 未归类）走独立 60 秒缓存，可能与快照不同刻 -->
            <span v-if="overview.denominatorAgeSeconds !== undefined && overview.denominatorAgeSeconds !== null"
                  class="header-sub">分母统计：{{ overview.denominatorAgeSeconds }} 秒前</span>
          </div>
          <div class="header-right">
            <!-- 口径单选只用于「全量快照 / 增量块」分别测试：
                 增量区块被后端开关关闭时整组隐藏 —— 此时三种口径的结果完全一样，
                 留着只剩一个「仅全量」按钮，既没有可切换的意义、又容易被误读成功能缺失 -->
            <el-radio-group v-if="incrementalEnabled" v-model="mode" size="small" @change="loadOverview">
              <el-radio-button label="全量 + 增量" value="all" />
              <el-radio-button label="仅全量" value="full" />
              <el-radio-button label="仅增量" value="incremental" />
            </el-radio-group>
            <el-button type="primary" :loading="snapshotLoading" @click="generateSnapshot">{{ snapshotButtonText }}</el-button>
          </div>
        </div>
      </template>

      <el-alert
        v-if="!esOk"
        class="stats-tip"
        type="warning"
        :closable="false"
        title="搜索引擎未启用或连接失败，同步状态不可用（其余指标仍为实时值）"
      />

      <el-collapse class="caliber-collapse">
        <el-collapse-item name="caliber">
          <template #title>
            <span class="caliber-title">统计口径说明（一共 / 已同步 / 未同步 / 同步失败 / 未标记）</span>
          </template>
          <ul class="caliber-list">
            <li><strong>一共</strong>：数据库里未删除的商品数量（不是搜索引擎里的文档数量）。</li>
            <li>
              <strong>已同步</strong>：搜索引擎里<strong>能与数据库对应上</strong>的商品数 —— 按分类逐个把搜索引擎里的文档数钳到该分类的数据库商品数之下再求和，
              未归类商品同理，因此搜索引擎里对不上数据库的残留不会被算进来；分类聚合被截断时回退为搜索引擎里的文档总数。
            </li>
            <li>
              <strong>未同步</strong>：一共 −「已同步」（最多按一共计入）− 同步失败，<strong>只扣商品维度的失败数</strong>。
              同一张卡副行的「大分类 / 小分类 未同步」是「该维度商品总数 − 已同步」，<b>不扣失败</b>。
            </li>
            <li>
              <strong>卡片区「分类」与「分类统计列表」</strong>：统计的是<strong>分类本身</strong>是否已写入分类索引
              （<code>product_category</code>）——大分类、小分类各自独立判定（大分类的同步状态<b>不含</b>其下小分类）。
              它与「分类下商品的同步」是<b>两件事</b>，后者在「商品类型」「商品列表」等处体现。
              列表行来自数据库分类清单（否则「未同步的分类」无法成行），同步状态由分类索引判定；
              分类索引不可用（开关未开启或查询失败）时，卡片数字显示 <code>-</code>、列表状态显示「ES 不可用」并附说明文案，<b>不降级数据库</b>。
            </li>
            <li>
              <strong>ES 多余文档</strong>：搜索引擎文档数 −「已同步」，即搜索引擎里对不上数据库的那部分残留（数据库里已删除、
              或分类内多出来的历史文档）。它单列成一张卡，不计入「已同步」，也不再混进「未同步」；
              「未同步」按「已同步最多算到一共」计算，因此残留再多也不会把它垫成负数。
            </li>
            <li>
              <strong>同步失败</strong>：写入搜索引擎失败、并且目前仍未写入成功的商品。按「商品 / 大分类 / 小分类」分别统计，
              商品所属分类下有失败商品时，该分类即计为失败分类（大分类包含它下面的小分类）。
              最多统计最近 5000 条失败记录（按去重后的商品 id 取最近 5000 个），达到上限时「商品」失败数显示为
              <code>≥5000</code>（实际更多；大 / 小分类数由这同一批失败商品上卷而来，同样是下限）。
              这三个数不互斥：同一件商品会同时计入它所属的大分类和小分类。
            </li>
            <li>
              <strong>未标记</strong>：商品没有记录来源类型的那部分（历史商品未回填）。
            </li>
            <li>
              <strong>「采集」里为什么混着手动发布</strong>：旧版发布入口没有给商品记录来源类型，与链接采集的商品记成了同一个值；
              两条路径也都不记录来源商品，所以历史数据无法区分。现在发布商品会记为「手动发布」，
              因此「手动发布」只统计本次修复之后的新数据，历史那批仍计入「采集」。
            </li>
            <li>
              <strong>两套口径的区别</strong>：<strong>增量</strong>统计的是商品新增 / 变更 / 下架的同步事件，独立缓存 30 秒
              （区块内单独标注「增量统计时间」），点「刷新」拿到的基本是当场数据；该区块受后端开关控制，
              关闭（或查询超时不可用）时整块不显示。
              <strong>全量</strong>是数据库与搜索引擎汇总出来的快照，缓存 60 秒；页面每 60 秒自动拉取一次。
              需要「此刻最新」时可以点右上角「刷新」：它会重算搜索引擎侧数据与失败集合、并刷新当前列表，
              商品表侧的分母（一共 / 类型 / 分类 / 未归类）变化很慢，仍沿用 60 秒缓存，页面顶部会标注「分母统计：N 秒前」。
            </li>
          </ul>
        </el-collapse-item>
      </el-collapse>

      <!-- 冷启动只盖卡片区：表格/筛选/分页照常可见可操作，不再整页黑屏等十几秒 -->
      <div v-loading="overviewComputing" :element-loading-text="cardLoadingText">
        <StatsCards :overview="overview" :es-ok="esOk" :mode="mode" />
      </div>

      <OcrSyncStats ref="ocrSyncStatsRef" />

      <div class="watermark">
        <span>最后同步ID：{{ formatNullable(watermark.lastSyncId) }}</span>
        <span>最后同步：{{ formatTime(watermark.lastSyncTime) }}</span>
        <span>统计更新：{{ formatTime(watermark.snapshotUpdateTime) }}</span>
        <span>搜索引擎文档数：{{ formatEsNumber(watermark.esDocCount) }}</span>
      </div>

      <el-tabs v-model="activeTab" class="sync-tabs" @tab-change="handleTabChange">
        <el-tab-pane label="用户列表" name="users">
          <div class="table-toolbar">
            <el-input
              v-model="userQuery.keyword"
              placeholder="用户ID/账号/昵称/手机"
              clearable
              style="width: 240px"
              @clear="searchUsers"
              @keyup.enter="searchUsers"
            />
            <el-button @click="searchUsers">搜索</el-button>
          </div>
          <el-table :data="userRows" border v-loading="tableLoading">
            <el-table-column prop="userId" label="用户ID" width="100" />
            <el-table-column label="账号" min-width="160">
              <template #default="{ row }">
                <div class="avatar-name">
                  <el-avatar :size="24" :src="resolveAvatarSrc(row)" @error="handleAvatarError">
                    {{ getAvatarInitial(row) }}
                  </el-avatar>
                  <span class="name" :title="row.username || '-'">{{ row.username || '-' }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="nickname" label="昵称" min-width="120" show-overflow-tooltip />
            <el-table-column prop="phone" label="手机" min-width="130" />
            <el-table-column prop="totalProducts" label="商品总数" width="110" align="right" />
            <el-table-column label="商品已同步" width="110" align="right">
              <template #default="{ row }"><span class="ok">{{ formatEsCell(row.syncedProducts) }}</span></template>
            </el-table-column>
            <el-table-column label="大分类总数" width="110" align="right">
              <template #default="{ row }">{{ formatNumber(row.level1Categories) }}</template>
            </el-table-column>
            <el-table-column label="大分类已同步" width="120" align="right">
              <template #default="{ row }"><span :class="categorySyncedClass(row.level1SyncedCategories)">{{ formatCategorySynced(row.level1SyncedCategories) }}</span></template>
            </el-table-column>
            <el-table-column label="小分类总数" width="110" align="right">
              <template #default="{ row }">{{ formatNumber(row.level2Categories) }}</template>
            </el-table-column>
            <el-table-column label="小分类已同步" width="120" align="right">
              <template #default="{ row }"><span :class="categorySyncedClass(row.level2SyncedCategories)">{{ formatCategorySynced(row.level2SyncedCategories) }}</span></template>
            </el-table-column>
            <el-table-column label="查看商品" width="90" align="center">
              <template #default="{ row }">
                <el-button link type="primary" @click="viewUserProducts(row)">商品</el-button>
              </template>
            </el-table-column>
            <el-table-column label="查看小分类" width="100" align="center">
              <template #default="{ row }">
                <el-button link type="primary" @click="viewUserCategories(row, 2)">小分类</el-button>
              </template>
            </el-table-column>
            <el-table-column label="查看大分类" width="100" align="center">
              <template #default="{ row }">
                <el-button link type="primary" @click="viewUserCategories(row, 1)">大分类</el-button>
              </template>
            </el-table-column>
            <template #empty>
              <!-- 冷启动时列表要等统计算完，这时别显示「暂无数据」误导用户 -->
              <el-empty :description="overviewComputing ? '统计计算中，完成后会自动刷新' : '暂无数据'" :image-size="90" />
            </template>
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
              @current-change="loadUsers"
              @size-change="handleUserSizeChange"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="用户经营总览" name="usersOverview">
          <UserOverviewTab v-if="activeTab === 'usersOverview'" ref="userOverviewRef" :es-ok="esOk" />
        </el-tab-pane>

        <el-tab-pane label="商品列表" name="products">
          <div class="table-toolbar">
            <el-input
              v-model="productQuery.keyword"
              placeholder="商品ID/名称/描述"
              clearable
              style="width: 240px"
              @clear="searchProducts"
              @keyup.enter="searchProducts"
            />
            <el-input v-model="productQuery.userId" placeholder="用户ID" clearable style="width: 120px" @clear="searchProducts" @keyup.enter="searchProducts" />
            <el-select v-model="productQuery.syncStatus" placeholder="同步状态" style="width: 130px" @change="searchProducts">
              <el-option label="全部" value="all" />
              <el-option label="已同步" value="synced" />
              <el-option label="未同步" value="pending" />
              <el-option label="同步失败" value="failed" />
            </el-select>
            <el-select v-model="productQuery.sourceType" placeholder="商品类型" style="width: 140px" @change="searchProducts">
              <el-option label="全部" value="" />
              <el-option label="采集" value="0" />
              <el-option label="搬家" value="1" />
              <el-option label="一键转存" value="2" />
              <el-option label="批量转存" value="3" />
              <el-option label="自动转存" value="4" />
              <el-option label="手动发布" value="5" />
            </el-select>
            <el-select v-model="productQuery.sortType" placeholder="排序" style="width: 150px" @change="searchProducts">
              <el-option label="最近变更优先" value="updated" />
              <el-option label="商品ID倒序" value="id" />
            </el-select>
            <el-button @click="searchProducts">搜索</el-button>
          </div>
          <div class="filter-tip">
            商品名一列展示的是<strong>商品描述</strong>（描述为空时回退商品名称）；关键词匹配 <strong>商品ID</strong> 与 <strong>名称/描述</strong>（描述片段即可，不含货号/条码），
            单独用关键词做全局模糊搜索较慢，建议配合<strong>用户ID</strong>或<strong>商品类型</strong>一起筛选；
            默认按<strong>最近变更</strong>排序（编辑/下架/删除/改分类过的商品置顶，可切换回商品ID倒序）
          </div>
          <el-alert
            v-if="productKeywordTruncated"
            class="cap-tip"
            type="warning"
            :closable="false"
            show-icon
            :title="`关键词命中过多，仅展示前 ${productTotal} 条`"
            description="已按商品ID倒序（最新优先）截取；请加长关键词，或配合用户ID/商品类型缩小范围。"
          />
          <el-alert
            v-if="productTotalSampled"
            class="cap-tip"
            type="warning"
            :closable="false"
            show-icon
            :title="`筛选结果是抽样下限（共 ${formatNumber(productTotal)} 条，真实数量可能更大）`"
            :description="productSampledDescription"
          />
          <el-alert
            v-if="productSyncedRowsTruncated"
            class="cap-tip"
            type="warning"
            :closable="false"
            show-icon
            title="当前页已超出搜索引擎可分页范围"
            :description="`本页取不到数据（「已同步」最多只能翻到前 ${formatNumber(PRODUCT_ES_MAX_OFFSET)} 条）。请通过用户ID或商品类型缩小查询范围。`"
          />
          <el-alert
            v-if="productOffsetTipVisible"
            class="cap-tip"
            type="info"
            :closable="false"
            show-icon
            title="已限制翻页范围"
            :description="productOffsetTip"
          />
          <el-table :data="productRows" border v-loading="tableLoading">
            <el-table-column prop="productId" label="商品ID" width="100" />
            <el-table-column label="商品描述" min-width="220" show-overflow-tooltip>
              <template #default="{ row }">
                <span>{{ row.productName || '-' }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="userId" label="用户ID" width="100" />
            <el-table-column label="商品类型" width="110">
              <template #default="{ row }">
                <el-tag :type="getSourceTypeTag(row.sourceType)">{{ row.sourceTypeText }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="分类" min-width="170" show-overflow-tooltip>
              <template #default="{ row }">{{ row.categoryName || '未归类' }}</template>
            </el-table-column>
            <el-table-column label="同步状态" width="110">
              <template #default="{ row }">
                <el-tag :type="getStatusType(row.syncStatus)">{{ getStatusText(row.syncStatus) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="变更事件" width="200">
              <template #header>
                <span title="该商品在同步明细表（product_sync_record）里的变更记录数，显示为「总数 · 更新 · 下架」，恒有 总数 = 更新 + 下架。「更新」= 非下架的变更（新增已并入，原因见下）；「下架」来自真实的删除事件，最可信。刻意不单列「新增」：它并非真实操作类型，而是按「创建后 1 小时窗口」推断的 —— 刚创建的商品编辑几次就会被计成多条「新增」，而搬家导入（创建时间沿用源商品）或首次回填的老商品则恒为 0，单列容易误读。注意它不是 ES 文档写入次数——后者含全量同步/重跑/重试，且同一批处理内的多次变更会被合并为一次写入。">变更事件</span>
              </template>
              <template #default="{ row }">
                <div class="change-cell">
                  <span class="change-total">{{ formatEsCellOrDash(row.changeTotal) }}</span>
                  <span class="change-detail">
                    <span>更新 {{ changeUpdateDisplay(row) }}</span>
                    <span class="change-sep">·</span>
                    <span class="warn">下架 {{ formatEsCellOrDash(row.changeRemove) }}</span>
                  </span>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="updateTime" label="更新时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
            </el-table-column>
            <template #empty>
              <!-- 冷启动时列表要等统计算完，这时别显示「暂无数据」误导用户 -->
              <el-empty :description="overviewComputing ? '统计计算中，完成后会自动刷新' : '暂无数据'" :image-size="90" />
            </template>
          </el-table>
          <div class="pagination-container">
            <!-- 抽样结果加「≥」前缀：数字是下限，不能让「共 0 条」被读成精确值 -->
            <span class="pagination-total">
              共 {{ productTotalSampled ? '≥ ' : '' }}{{ formatNumber(productTotal) }} 条
            </span>
            <el-pagination
              background
              layout="sizes, prev, pager, next, jumper"
              v-model:current-page="productQuery.page"
              v-model:page-size="productQuery.size"
              :page-sizes="[20, 50, 100]"
              :pager-count="5"
              :total="productPagerTotal"
              @current-change="loadProducts"
              @size-change="handleProductSizeChange"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="分类统计列表" name="categories">
          <CategoryStatsTab
            v-if="activeTab === 'categories'"
            ref="categoryStatsRef"
            :es-ok="esOk"
            :initial-user-id="categoryFilter.userId"
            :initial-level="categoryFilter.level"
          />
        </el-tab-pane>
        <el-tab-pane label="OCR 同步列表" name="ocrTasks">
          <OcrSyncTasks v-if="activeTab === 'ocrTasks'" ref="ocrSyncTasksRef" />
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onActivated, onDeactivated, onMounted, onUnmounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  getEsSyncStatsOverview,
  getEsSyncStatsProducts,
  getEsSyncStatsUsers,
  refreshEsSyncStatsSnapshot
} from '@/api'
import axios from '@/utils/request'
import defaultAvatar from '@/assets/默认头像.svg'
import StatsCards from './components/StatsCards.vue'
import OcrSyncStats from './components/OcrSyncStats.vue'
import OcrSyncTasks from './components/OcrSyncTasks.vue'
const ocrSyncTasksRef = ref(null)
const ocrSyncStatsRef = ref(null)
import UserOverviewTab from './components/UserOverviewTab.vue'
import CategoryStatsTab from './components/CategoryStatsTab.vue'

const loading = ref(false)
const tableLoading = ref(false)
const snapshotLoading = ref(false)
/** 是否正在轮询「强制重算」的结果：用于屏蔽 60 秒自动刷新，避免两套轮询互相覆盖 */
const pollingRecompute = ref(false)
const activeTab = ref('users')
/** 统计口径：all = 全量快照 + 增量块；full = 仅全量；incremental = 仅增量（用于分别测试） */
const mode = ref('all')

const overview = ref({})
/**
 * 增量区块是否启用（后端 feature.es-sync-stats.incremental-enabled）。
 *
 * 关闭时页面只展示「全量统计快照」，口径单选与增量区块一并收敛。
 * 字段缺省按启用处理，兼容尚未返回该字段的旧响应。
 */
const incrementalEnabled = computed(() => overview.value.incrementalEnabled !== false)
const userRows = ref([])
const userTotal = ref(0)
// 分类索引是否可用：false 时「大/小分类已同步」列统一显示「-」（后端 categoryEsAvailable）
const categoryEsAvailable = ref(true)
const productRows = ref([])
const productTotal = ref(0)
// 关键字命中触到后端候选上限（cap）时为 true → 列表顶部提示"仅展示前 N 条"
const productKeywordTruncated = ref(false)
// 「未同步」只能抽样验证：后端返回 totalSampled=true 时 total 是下限而非真实总数
const productTotalSampled = ref(false)
// 抽样路径实际验证过的商品数（用于提示"仅扫描了前 N 件"）
const productScannedProducts = ref(0)
// 「已同步」本页超出 ES from+size 窗口（1 万）：本页取不到数据，需明确提示
const productSyncedRowsTruncated = ref(false)

// ==================== 可翻页上限（深分页防护） ====================
// 与后端 EsSyncStatsServiceImpl 的两个常量保持一致；上限内部按「条数」卡，
// 界面上的「前 N 页」由当前页大小换算而来（页大小可切 20/50/100，按页数卡会失效）。
const PRODUCT_MAX_OFFSET = 20000
// 「已同步」走 ES 分页，受 ES from+size 窗口硬约束（index.max_result_window 默认 1 万，超了直接报错）
const PRODUCT_ES_MAX_OFFSET = 10000
// 后端判定「页码超出可翻页范围」时置 true（直接调接口被拦时会出现）
const productOffsetExceeded = ref(false)
/**
 * 当前筛选是否走 ES 分页（与后端 esDrivenSynced 判定保持一致）：
 * 「已同步」+ 无关键字 + 无商品类型。这三项一致才能正确预期上限是 1 万还是 2 万。
 */
const productUsesEsPaging = computed(() => productQuery.syncStatus === 'synced'
  && String(productQuery.keyword || '').trim() === ''
  && String(productQuery.sourceType || '').trim() === '')
/** 当前筛选下的可翻页上限（条数） */
const productMaxOffset = computed(() => (
  productUsesEsPaging.value ? PRODUCT_ES_MAX_OFFSET : PRODUCT_MAX_OFFSET
))
/** 上限换算成页数（按当前页大小，仅用于展示） */
const productMaxPages = computed(() => Math.max(
  1, Math.ceil(productMaxOffset.value / Math.max(1, Number(productQuery.size) || 20))
))
/** 分页器上界：不展示超限部分，用户点不到必然空/极慢的页 */
const productPagerTotal = computed(() => Math.min(productTotal.value, productMaxOffset.value))
/** 结果超过可翻页范围时才提示（结果本来就没那么多 → 不打扰用户） */
const productOffsetTipVisible = computed(() => (
  productOffsetExceeded.value || productTotal.value > productMaxOffset.value
))
/** 超限提示文案：按当前筛选路径说明上限，并引导改用筛选 */
const productOffsetTip = computed(() => {
  const pages = productMaxPages.value
  const max = formatNumber(productMaxOffset.value)
  if (productUsesEsPaging.value) {
    return `「已同步」结果过多，只显示前 ${pages} 页（共 ${max} 条）的分页数据，后面的数据不展示。请通过用户ID或商品类型缩小查询范围。`
  }
  return `结果过多，只显示前 ${pages} 页（共 ${max} 条）的分页数据，后面的数据不展示。请通过用户ID、商品类型或关键词缩小查询范围。`
})
/**
 * 抽样提示文案。
 *
 * 「未同步」在 DB 侧无法表达（要拿商品逐个去 ES 确认），后端只能扫一批验一批，
 * 因此 total 只是「样本里命中的条数」= 真实值的**下限**。这里如实说明扫描量，
 * 避免把「样本里没找到」读成「平台没有未同步商品」。
 */
const productSampledDescription = computed(() => {
  if (productScannedProducts.value > 0) {
    return `「未同步」需要拿商品逐个到搜索引擎确认，本次仅验证了前 ${productScannedProducts.value} 件商品，真实数量可能远大于此。建议配合用户ID或商品类型缩小范围后再看。`
  }
  return '「未同步」需要拿商品逐个到搜索引擎确认，无法给出精确总数；当前数字仅为抽样下限，请配合用户ID或商品类型缩小范围后再看。'
})

// ES 是否可用：后端返回 esAvailable=false 表示 ES 开关未开或调用失败（如被网关 403）
const esOk = computed(() => overview.value.esAvailable !== false)
const watermark = computed(() => overview.value.watermark || {})

/**
 * 卡片区是否该盖「加载中」蒙层：只在「还没有任何可信快照」时盖（否则会显示一片 0）；
 * 点「刷新」时旧快照还在，不盖蒙层，页面照常可看可翻。
 */
const overviewComputing = computed(() => !!overview.value.computing && !overview.value.snapshotAt)

/** 「计算中」已耗时（秒）：把「感觉很慢」变成可报的数字，排障时直接看这个值即可 */
const recomputeElapsed = ref(0)
let recomputeTimer = null

function startElapsedTick() {
  if (recomputeTimer) clearInterval(recomputeTimer)
  const t0 = Date.now()
  recomputeElapsed.value = 0
  recomputeTimer = setInterval(() => {
    recomputeElapsed.value = Math.floor((Date.now() - t0) / 1000)
  }, 1000)
}

function stopElapsedTick() {
  if (!recomputeTimer) return
  clearInterval(recomputeTimer)
  recomputeTimer = null
}

/** 刷新按钮文案：计算中显示已耗时 */
const snapshotButtonText = computed(() => (snapshotLoading.value ? `重算中… ${recomputeElapsed.value}s` : '刷新'))
/** 卡片区蒙层文案：首次统计时把耗时也显示出来 */
const cardLoadingText = computed(() => (overviewComputing.value
  ? `首次统计计算中…（已 ${recomputeElapsed.value}s）`
  : '数据加载中...'))

const userQuery = reactive({ page: 1, size: 20, keyword: '', status: 'all' })
const productQuery = reactive({ page: 1, size: 20, keyword: '', userId: '', syncStatus: 'all', sourceType: '', sortType: 'updated' })
/** 用户列表「查看大/小分类」跳转到分类统计 Tab 时带入的筛选（组件 v-if 重新挂载时读取一次） */
const categoryFilter = reactive({ userId: '', level: 0 })

// 两个自包含 Tab（用户经营总览 / 分类统计列表）自己负责取数，
// 这里持有它们的引用，让顶部「刷新」也能刷新当前可见的表格
const userOverviewRef = ref(null)
const categoryStatsRef = ref(null)

let overviewRequestId = 0
let userRequestId = 0
let productRequestId = 0

async function loadOverview() {
  // 与列表一致：快速切换顶部「口径」单选时，旧响应可能后到并覆盖新响应
  const requestId = ++overviewRequestId
  const res = await getEsSyncStatsOverview({ mode: mode.value })
  if (requestId !== overviewRequestId) return
  applyOverview((res && res.data && res.data.data) || {})
}

/**
 * 写回概览数据：后端在「还没有可信快照」时只回状态字段，整对象覆盖会把卡片打成一片 0，
 * 因此这种情况只合并状态字段，数字保留原值。
 */
function applyOverview(data) {
  if (!data || typeof data !== 'object') return
  convergeModeWhenIncrementalDisabled(data)
  if (!data.snapshotAt && data.computing) {
    overview.value = {
      ...overview.value,
      computing: true,
      esAvailable: data.esAvailable,
      // 冷启动回执也带该字段，必须一并写回，否则首次加载时增量区块会闪一下再消失
      incrementalEnabled: data.incrementalEnabled,
      snapshotSeq: data.snapshotSeq,
      pendingTargetSeq: data.pendingTargetSeq
    }
    return
  }
  overview.value = data
}

/**
 * 增量区块被后端开关关闭时，把口径收敛到「仅全量」。
 *
 * 否则单选会停在「全量 + 增量」，而页面其实只有全量内容，
 * 容易被误认为「增量数字丢了」而不是「增量区块被关掉了」。
 */
function convergeModeWhenIncrementalDisabled(data) {
  if (data && data.incrementalEnabled === false && mode.value !== 'full') {
    mode.value = 'full'
  }
}

async function loadUsers() {
  const requestId = ++userRequestId
  tableLoading.value = true
  try {
    const res = await getEsSyncStatsUsers({ ...userQuery })
    if (requestId !== userRequestId) return
    const data = unwrapPageData(res)
    userRows.value = data.records || data.items || data.list || []
    userTotal.value = getPageTotal(data, userRows.value)
    categoryEsAvailable.value = data.categoryEsAvailable !== false
  } catch (error) {
    if (requestId === userRequestId) {
      ElMessage.error(error.message || '加载用户统计失败')
    }
  } finally {
    if (requestId === userRequestId) {
      tableLoading.value = false
    }
  }
}

async function loadProducts() {
  // 页码钳制：el-pagination 的 jumper 允许输入任意值，不夹的话会直接发出「第 23 万页」这种请求
  // （后端已在查库前拦下，但没必要白跑一次往返）。同时按「可翻页上限」与「当前总数」夹取，
  // 避免用户停在一个必然为空的页上。
  const size = Math.max(1, Number(productQuery.size) || 20)
  const maxPageByOffset = Math.max(1, Math.ceil(productMaxOffset.value / size))
  const maxPageByTotal = productTotal.value > 0
    ? Math.max(1, Math.ceil(productTotal.value / size))
    : Number.MAX_SAFE_INTEGER
  const safePage = Math.min(
    Math.max(1, Number(productQuery.page) || 1),
    Math.min(maxPageByOffset, maxPageByTotal)
  )
  if (safePage !== productQuery.page) {
    productQuery.page = safePage
  }

  const requestId = ++productRequestId
  tableLoading.value = true
  try {
    const params = {
      ...productQuery,
      userId: productQuery.userId || undefined,
      sourceType: productQuery.sourceType || undefined
    }
    const res = await getEsSyncStatsProducts(params)
    if (requestId !== productRequestId) return
    const data = unwrapPageData(res)
    productRows.value = data.records || data.items || data.list || []
    productTotal.value = getPageTotal(data, productRows.value)
    productKeywordTruncated.value = !!data.keywordTruncated
    productTotalSampled.value = data.totalSampled === true
    productScannedProducts.value = Number(data.scannedProducts) || 0
    productSyncedRowsTruncated.value = data.syncedRowsTruncated === true
    productOffsetExceeded.value = data.offsetExceeded === true
  } catch (error) {
    if (requestId === productRequestId) {
      ElMessage.error(error.message || '加载商品统计失败')
    }
  } finally {
    if (requestId === productRequestId) {
      tableLoading.value = false
    }
  }
}

async function loadAll() {
  loading.value = true
  // 列表并行发起但不参与整卡蒙层（表格有自己的 tableLoading），否则首屏会被一起蒙住；
  // 显式 catch：不 await 时失败会冒成未处理的 rejection
  Promise.resolve(loadActiveTab()).catch(error => {
    if (process.env.NODE_ENV === 'development') {
      console.warn('[es-sync-stats] 列表加载失败', error)
    }
  })
  try {
    await loadOverview()
  } catch (error) {
    ElMessage.error((error && error.message) || '加载 ES 同步统计失败')
  } finally {
    loading.value = false
  }
  // 冷启动（还没有可信快照）时跟进取数，卡片区已有自己的「计算中」蒙层
  followRecomputeIfNeeded()
}

/**
 * 加载当前 Tab 的表格。
 *
 * 「用户经营总览」与「分类统计列表」是自包含 Tab（父级 v-if 挂载、组件内 onMounted 自取数），
 * 这里通过组件暴露的 load() 让顶部「刷新」也能刷新当前可见的表格，避免出现
 * 「点了刷新但当前表格没变」的困惑。
 */
// 顶部「刷新」同时刷新当前 Tab 表格时复用；单独导出便于 generateSnapshot 调用。
function loadActiveTab() {
  if (activeTab.value === 'ocrTasks') return ocrSyncTasksRef.value ? ocrSyncTasksRef.value.load() : Promise.resolve()
  if (activeTab.value === 'products') return loadProducts()
  if (activeTab.value === 'users') return loadUsers()
  if (activeTab.value === 'usersOverview') {
    return userOverviewRef.value ? userOverviewRef.value.load() : Promise.resolve()
  }
  if (activeTab.value === 'categories') {
    return categoryStatsRef.value ? categoryStatsRef.value.load() : Promise.resolve()
  }
  return Promise.resolve()
}

/** 轮询后端重算结果的间隔：间隔取 1.5s，把「重算完成后到界面更新」的粒度损失压到最小 */
const POLL_INTERVAL = 1500

/**
 * 顶部「刷新」：提交一次重算（后端异步返回回执），凭 pendingTargetSeq 轮询到结果就绪，
 * 同时刷新当前 Tab 的列表，避免只更新卡片区而表格不变。
 * mode=incremental 时增量块本身 30s 缓存、近实时，走轻量概览即可。
 */
async function generateSnapshot() {
  snapshotLoading.value = true
  // OCR自行跟进其后台快照，不阻塞或改变同级商品统计的刷新流程。
  if (ocrSyncStatsRef.value) ocrSyncStatsRef.value.refresh()
  // 让已在飞行中的 loadOverview（含自动刷新）响应作废：否则它后到会用旧快照覆盖这次强制重算的结果
  overviewRequestId++
  try {
    if (mode.value === 'incremental') {
      const res = await getEsSyncStatsOverview({ mode: 'incremental' })
      applyOverview((res && res.data && res.data.data) || {})
      ElMessage.success('已刷新')
      await loadActiveTab()
      return
    }
    const res = await refreshEsSyncStatsSnapshot()
    const data = (res && res.data && res.data.data) || {}
    const targetSeq = Number(data.pendingTargetSeq || 0)
    if (!targetSeq && data.snapshotAt) {
      // 兼容尚未升级的后端（仍同步返回整份快照）：直接采用，不再轮询
      applyOverview(data)
      ElMessage.success('已刷新')
      await loadActiveTab()
      return
    }
    pollingRecompute.value = true
    startElapsedTick()
    const pollMode = mode.value
    // targetSeq 为 0（后端未给出序号）时退化为「以拿到快照为准」，见 waitSnapshot 说明
    const done = await waitSnapshot(targetSeq, pollMode)
    if (done) {
      ElMessage.success('已刷新')
      await loadActiveTab()
    } else if (mode.value === pollMode) {
      // 用户中途切了口径就不提示失败：那次轮询已被主动放弃，不是故障
      ElMessage.warning('后台重算未完成或失败，请稍后重试（详见服务端日志）')
    }
  } catch (error) {
    ElMessage.error(error.message || '刷新失败')
  } finally {
    stopElapsedTick()
    pollingRecompute.value = false
    snapshotLoading.value = false
  }
}

/**
 * 轮询概览直到本次重算达成：优先等 snapshotSeq 追平 targetSeq（传 0 表示以「拿到快照」为准）。
 * 后端已收尾却仍没拿到结果时继续等下一轮 —— 这次 GET 本身会驱动后端重新提交重算。
 *
 * @returns {Promise<boolean>} true = 已拿到目标结果；false = 失败 / 口径被切换
 */
async function waitSnapshot(targetSeq, pollMode) {
  for (;;) {
    await sleep(POLL_INTERVAL)
    const res = await getEsSyncStatsOverview({ mode: pollMode })
    const data = (res && res.data && res.data.data) || {}
    // 用户中途切了口径：本次轮询作废，且不覆盖界面（界面已由 loadOverview 按新口径刷新）
    if (mode.value !== pollMode) return false
    applyOverview(data)
    const seq = Number(data.snapshotSeq || 0)
    if (targetSeq > 0 ? seq >= targetSeq : !!data.snapshotAt) return true
    // 响应里没有重算状态字段（例如「仅增量」口径）→ 直接结束，避免无意义空转
    if (data.computing === undefined) return false
    // 有旧快照可展示、而这次重算已收尾却没推进序号 → 本次刷新失败，立刻返回提示，不空等
    if (data.computing === false && data.snapshotAt) return false
  }
}

/** 冷启动跟进：还没有可信快照时后台继续等数字补齐（不依赖 pendingTargetSeq，避免卡片一直停在加载中）。 */
async function followRecomputeIfNeeded() {
  if (pollingRecompute.value) return
  if (!overviewComputing.value) return
  pollingRecompute.value = true
  startElapsedTick()
  try {
    await waitSnapshot(0, mode.value)
  } catch (error) {
    if (process.env.NODE_ENV === 'development') {
      console.warn('[es-sync-stats] 冷启动跟进重算失败，等待下一次自动刷新', error)
    }
  } finally {
    stopElapsedTick()
    pollingRecompute.value = false
  }
}

function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms))
}

function searchUsers() {
  userQuery.page = 1
  loadUsers()
}

function searchProducts() {
  productQuery.page = 1
  loadProducts()
}

function handleUserSizeChange(size) {
  userQuery.size = size
  userQuery.page = 1
  loadUsers()
}

function handleProductSizeChange(size) {
  productQuery.size = size
  productQuery.page = 1
  loadProducts()
}

function handleTabChange(tabName) {
  if (tabName === 'products') {
    loadProducts()
  } else if (tabName === 'users') {
    loadUsers()
  }
}

/**
 * 用户列表「查看商品」：切到商品列表 Tab，并把该用户的ID填进搜索条件栏。
 *
 * 商品列表 Tab 一直挂在 DOM 上（父级没有 v-if），所以切过去后要显式 loadProducts()；
 * 其余筛选条件一并还原，保证看到的就是「该用户全部商品」。
 */
function viewUserProducts(row) {
  productQuery.userId = row.userId === null || row.userId === undefined ? '' : String(row.userId)
  productQuery.keyword = ''
  productQuery.syncStatus = 'all'
  productQuery.sourceType = ''
  productQuery.page = 1
  activeTab.value = 'products'
  loadProducts()
}

/**
 * 用户列表「查看大/小分类」：切到分类统计 Tab，带入用户ID + 层级（1=大分类 2=小分类）。
 *
 * 分类统计 Tab 是 v-if 挂载的：这里先写好 categoryFilter 再切 Tab，
 * 组件重新创建时在 onMounted 里读取并自动搜索。
 */
function viewUserCategories(row, level) {
  categoryFilter.userId = row.userId === null || row.userId === undefined ? '' : String(row.userId)
  categoryFilter.level = level
  activeTab.value = 'categories'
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

function getStatusType(status) {
  // ES 不可用时，后端列表里的 synced/failed 全是 0、pending 等于总数，
  // 若照常渲染会让每个用户/商品都显示成「未同步」，属误导，故统一标为不可用。
  if (!esOk.value) return 'info'
  if (status === 'success' || status === 'synced') return 'success'
  // 部分同步用蓝色，与「未同步」的橙色区分开
  if (status === 'partial') return 'primary'
  if (status === 'failed') return 'danger'
  if (status === 'none') return 'info'
  return 'warning'
}

function getStatusText(status) {
  if (!esOk.value) return 'ES 不可用'
  if (status === 'success' || status === 'synced') return '已同步'
  if (status === 'partial') return '部分同步'
  if (status === 'failed') return '同步失败'
  if (status === 'none') return '无商品'
  return '未同步'
}

/**
 * 商品类型标签配色。
 *
 * Element Plus 只有 5 种 tag type，而类型有 7 种取值，无法做到两两不同色：
 * 0(采集) 与 5(手动发布) 同用 success、4(自动转存) 与 null(未标记) 同用 info，
 * 依靠标签文字区分（历史上 0 与 5 也确实是同一件事被拆开）。
 */
function getSourceTypeTag(type) {
  if (type === 0) return 'success'
  if (type === 1) return 'warning'
  if (type === 2) return 'primary'
  if (type === 3) return 'danger'
  if (type === 4) return 'info'
  if (type === 5) return 'success'
  return 'info'
}

function formatNumber(value) {
  if (value === null || value === undefined || value === '') return 0
  const num = Number(value)
  if (Number.isNaN(num)) return 0
  return num.toLocaleString('en-US')
}

/**
 * 同步相关指标一律显示真实数值（含 0），不再用 `-` 表示 ES 不可用，
 * 否则「确实是 0」会被误渲染成「取不到」。ES 不可用由页面顶部告警条统一提示。
 */
function formatEsNumber(value) {
  return formatNumber(value)
}

/** 列表单元格版：同样显示真实数值（含 0），ES 不可用由页面顶部告警条统一提示 */
function formatEsCell(value) {
  return formatNumber(value)
}

/**
 * 「大/小分类已同步」单元格。
 *
 * 分类索引不可用（后端 categoryEsAvailable=false）或字段缺失时显示 `-`，
 * 避免把「取不到」误读成「已同步 0 个」；正常时显示真实数值（含 0），
 * 口径与「分类统计列表」Tab 的分类自身同步状态一致。
 */
function formatCategorySynced(value) {
  if (!categoryEsAvailable.value) return '-'
  if (value === null || value === undefined || value === '') return '-'
  return formatNumber(value)
}

/** 「大/小分类已同步」配色：与「商品已同步」一致（有值用绿色；索引不可用显示「-」时保持默认色） */
function categorySyncedClass(value) {
  if (!categoryEsAvailable.value) return ''
  if (value === null || value === undefined || value === '') return ''
  return 'ok'
}

/**
 * 「变更事件」列里「更新」的展示值 = **总数 − 下架**。
 *
 * 刻意不用后端原生的 `changeUpdate`：原生口径里「新增」是按「创建后 1 小时窗口」推断的，
 * 既不可靠又反直觉（刚创建的商品编辑几次就会计成多条新增、搬家导入的老商品则恒为 0），
 * 所以界面不再单独展示它。但 `changeTotal` 是所有类型之和，若「更新」仍取原生值，
 * 就会出现「总数 ≠ 更新 + 下架」（差额正是那些被隐藏的新增记录），看起来像数据算错。
 *
 * 这里把「新增（以及历史脏数据里的未知类型）」一并并入「更新」，即「非下架的变更」，
 * 使 `总数 = 更新 + 下架` 由构造保证恒成立。
 */
function changeUpdateDisplay(row = {}) {
  const total = Number(row.changeTotal) || 0
  const remove = Number(row.changeRemove) || 0
  return formatNumber(Math.max(0, total - remove))
}

/** ES 侧计数：取不到（null）显示 `-`，否则千分位（如「ES 写入次数」） */
function formatEsCellOrDash(value) {
  if (value === null || value === undefined || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : num.toLocaleString('en-US')
}

function formatNullable(value) {
  return value === null || value === undefined || value === '' ? '-' : value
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

// ==================== 用户头像 ====================
// 后端 avatarUrl 已是可访问地址（avatar_doc_id / avatar_url 由后端解析好）；
// 仍为相对路径时拼接基础域名，取不到时回落默认头像，加载失败再回落昵称首字母
function normalizeImageUrl(url) {
  if (!url) return ''
  const trimmed = String(url).trim()
  if (!trimmed) return ''
  if (/^(https?:)?\/\//i.test(trimmed)) return trimmed
  const base = (axios.defaults?.baseURL || '').replace(/\/+$/, '')
  return base + (trimmed.startsWith('/') ? trimmed : '/' + trimmed)
}

function resolveAvatarSrc(row = {}) {
  return normalizeImageUrl(row.avatarUrl) || defaultAvatar
}

function getAvatarInitial(row = {}) {
  const name = row.nickname || row.username || ''
  return name ? name.charAt(0).toUpperCase() : 'U'
}

/** 头像加载失败：静默，用昵称首字母兜底 */
function handleAvatarError() {}

/**
 * 卡片区自动刷新间隔（毫秒）。
 *
 * 后端全量快照是 60 秒缓存，页面本身又没有定时拉取：用户停在页面上看数字，
 * 要等到手动点「刷新」才会变，很容易被读成「统计卡死」。这里同频做一次轻量拉取
 * （只取概览，不动表格/不强制重算），命中缓存时几乎无开销。
 */
const AUTO_REFRESH_INTERVAL = 60000
let autoRefreshTimer = null

/**
 * 自动刷新专用：失败不能冒出去。
 *
 * loadOverview 被 loadAll 包在 allSettled 里会统一处理，但定时器是独立调用点，
 * 鉴权过期 / 网络抖动时会变成未处理的 Promise rejection（控制台报错且没有任何提示意义）。
 * 这里吞掉，等下一次轮询即可。
 */
async function silentLoadOverview() {
  try {
    await loadOverview()
    // 若这次拉到的仍是「后端还在重算、且还没有快照」的状态，继续跟进 ——
    // 否则卡片会一直停在「数据加载中...」，要等用户手动再点一次刷新
    followRecomputeIfNeeded()
  } catch (error) {
    if (process.env.NODE_ENV === 'development') {
      console.warn('[es-sync-stats] 自动刷新概览失败，等待下次轮询', error)
    }
  }
}

function startAutoRefresh() {
  if (autoRefreshTimer) return
  autoRefreshTimer = setInterval(() => {
    // 页面不可见、正在提交刷新、或正在轮询重算结果时跳过：避免两套轮询互相覆盖，也避免无意义请求
    if (document.hidden || snapshotLoading.value || pollingRecompute.value) return
    silentLoadOverview()
  }, AUTO_REFRESH_INTERVAL)
}

function stopAutoRefresh() {
  if (!autoRefreshTimer) return
  clearInterval(autoRefreshTimer)
  autoRefreshTimer = null
}

/**
 * 该路由被 keep-alive 缓存，首次挂载时先 mounted 后 activated：加载只挂 onActivated
 * （首次与切回都会触发），onMounted 只启定时器，避免首屏把请求发两遍。
 */
onMounted(() => {
  startAutoRefresh()
})

onActivated(() => {
  loadAll()
  startAutoRefresh()
})

onDeactivated(() => {
  stopAutoRefresh()
})

onUnmounted(() => {
  stopAutoRefresh()
})
</script>

<style lang="scss" scoped>
.es-sync-stats-container {
  .card-header {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
  }

  .header-left {
    display: flex;
    flex-wrap: wrap;
    align-items: baseline;
    gap: 12px;
  }

  .title {
    font-size: 16px;
    font-weight: 600;
  }

  .header-sub {
    color: #909399;
    font-size: 12px;
  }

  .header-right {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px;
  }

  .stats-tip {
    margin-bottom: 12px;
  }

  .caliber-collapse {
    margin-bottom: 14px;

    .caliber-title {
      color: #606266;
      font-size: 13px;
    }
  }

  .caliber-list {
    margin: 0;
    padding-left: 18px;
    color: #606266;
    font-size: 13px;
    line-height: 1.9;

    code {
      padding: 1px 5px;
      border-radius: 3px;
      background: #f5f7fa;
      color: #337ecc;
      font-family: Consolas, Monaco, monospace;
    }
  }

  .watermark {
    margin: 8px 0 16px;
    color: #606266;
    font-size: 13px;

    span {
      margin-right: 16px;
    }
  }

  .table-toolbar {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px;
    margin-bottom: 12px;
  }

  .filter-tip {
    margin-bottom: 12px;
    color: #909399;
    font-size: 12px;
    line-height: 1.6;

    strong {
      color: #606266;
    }
  }

  .cap-tip {
    margin-bottom: 12px;
  }

  .pagination-container {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    margin-top: 12px;
  }

  /* 商品列表的自定义「共 N 条」：抽样结果显示为「≥ N」，与 el-pagination 自带的 total 相比可加前缀 */
  .pagination-total {
    margin-right: auto;
    color: #606266;
    font-size: 13px;
  }

  .avatar-name {
    display: flex;
    align-items: center;
    gap: 8px;

    .name {
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
  }

  .ok {
    color: #67c23a;
  }

  .warn {
    color: #e6a23c;
  }

  .danger {
    color: #f56c6c;
  }

  /* 商品列表「变更事件」列：总数强调 + 明细小字，在窄列内一行放下三步
     「新增 / 更新 / 下架」，避免为 3 个类型各开一列把表格撑到横向滚动。 */
  .change-cell {
    display: flex;
    flex-direction: column;
    line-height: 1.35;
  }

  .change-total {
    font-weight: 600;
  }

  .change-detail {
    font-size: 12px;
    color: #909399;
    white-space: nowrap;
  }

  .change-sep {
    margin: 0 2px;
    color: #dcdfe6;
  }
}
</style>
