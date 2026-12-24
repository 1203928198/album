<template>
  <div class="full-sync-round-panel">
    <!--
      轮次下拉：拉最近 ROUNDS_LIMIT(10) 轮供切换，可回看历史轮次的统计与分类明细。
      选项不展示轮次号（#id 对使用者无意义），以「起始时间 + 结果 + 条数」标识一轮；
      更早的历史后端仍保留（分页列表接口不变），本页只取最近 10 轮。
    -->
    <div class="round-toolbar">
      <el-select
        v-if="rounds.length"
        v-model="selectedRoundId"
        class="round-select"
        size="small"
      >
        <el-option
          v-for="round in rounds"
          :key="round.id"
          :label="roundOptionLabel(round)"
          :value="round.id"
        />
      </el-select>
      <el-tooltip
        v-if="rounds.length"
        content="仅显示最近 10 次（更早历史已归档保留）"
        placement="top"
      >
        <el-icon class="rounds-help-icon"><QuestionFilled /></el-icon>
      </el-tooltip>
      <!--
        当前选中轮次：结束方式 + 起始时间 / 条数 / 触发方式。
        currentRound 为空（刚开启、后端还没落库）时只显示「同步运行中」，此时确实没有信息可展示。
      -->
      <template v-if="currentRound">
        <el-tag :type="outcomeTagType(currentRound.outcome)" size="small" effect="dark">
          {{ outcomeText(currentRound.outcome) }}
        </el-tag>
        <span class="round-meta">
          <span>{{ timeText(currentRound.startTime) }} 起</span>
          <span>同步 {{ num(currentRound.synced) }} 条</span>
          <span v-if="currentRound.failed" class="meta-failed">失败 {{ num(currentRound.failed) }}</span>
          <span>{{ triggerText(currentRound.triggerSource) }}</span>
        </span>
      </template>
      <el-tag v-if="isRunning" type="warning" size="small" effect="plain">同步运行中</el-tag>

      <span class="toolbar-spacer" />
      <el-button
        :loading="loading"
        title="仅在同步运行期间自动刷新；空闲时可手动点击刷新"
        @click="onRefresh"
      >刷新</el-button>
    </div>

    <!-- 运行中进度（仅当选中的正是运行中那一轮时展示，查看历史轮次时不套用运行时数字） -->
    <div v-if="isViewingRunningRound && currentRound" class="running-bar">
      <el-progress :percentage="runningPercent" :stroke-width="10" />
      <div class="running-text">
        已同步 <b>{{ num(currentRound.synced) }}</b> 条 / 本轮待处理 <b>{{ num(currentRound.totalCount) }}</b> 条
        <span v-if="backendProgress.lastId != null"> / 实时续跑锚点 <b>ID {{ backendProgress.lastId }}</b></span>
        <span class="running-hint">（开关关闭即中断，已同步部分保留，可再次开启续跑）</span>
      </div>
    </div>

    <el-empty v-if="!currentRound" description="暂无同步轮次，开启「全量同步」后这里会生成一份本轮统计" :image-size="90" />

    <template v-else>
      <!-- 简易总览 -->
      <div class="stat-cards">
        <div class="stat-card">
          <div class="stat-label">本轮已同步</div>
          <div class="stat-value primary">{{ num(currentRound.synced) }}</div>
          <div class="stat-sub">条商品写入 ES</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">失败</div>
          <div class="stat-value" :class="{ danger: num(currentRound.failed) > 0 }">
            {{ num(currentRound.failed) }}
          </div>
          <div class="stat-sub">实际未写入 ES 的商品，已跳过并继续</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">耗时</div>
          <div class="stat-value">{{ durationText(currentRound.durationMs) }}</div>
          <div class="stat-sub">{{ timeText(currentRound.startTime) }} 起</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">结束方式</div>
          <div class="stat-value small">
            <el-tag :type="outcomeTagType(currentRound.outcome)" size="small" effect="dark">
              {{ outcomeText(currentRound.outcome) }}
            </el-tag>
          </div>
          <div class="stat-sub">{{ outcomeReason(currentRound.outcome) }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">触发方式</div>
          <div class="stat-value small">{{ triggerText(currentRound.triggerSource) }}</div>
          <div class="stat-sub">本轮如何被启动</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">
            本轮范围
            <el-tooltip
              content="并行同步下每个分段独立推进游标；「续跑锚点」为各分段游标的最小值（全局已同步连续前沿），是断点续跑的安全起点，并非单段扫描终点。轮次进行中尚未收尾时显示「同步进行中」。"
              placement="top"
            >
              <el-icon class="label-help"><QuestionFilled /></el-icon>
            </el-tooltip>
          </div>
          <div class="stat-value small">{{ rangeLabel }}</div>
          <div class="stat-sub">
            <div>{{ rangeSubLine1 }}</div>
            <div v-if="rangeSubLine2">{{ rangeSubLine2 }}</div>
          </div>
        </div>
        <!--
          未归类：ES 与数据库的「当前」存量（不是本轮结果），故与其它本轮卡片区分标注。
          ES 侧是裸存量（含数据库已删除的残留文档），与「ES同步统计」页的
          uncategorizedSynced（钳位口径）不是同一个指标，两者对不平属正常 —— 写在 tooltip 里。
        -->
        <div class="stat-card">
          <div class="stat-label">
            未归类（ES / 数据库）
            <el-tooltip
              content="ES 侧 = products 索引当前 deleted=0 且无有效 categoryId 的文档（含数据库已删除的残留）；数据库侧 = sys_product 中 deleted=0 且 category_id 为空/0 的商品。两者定义与数据源均不同，差值正常"
              placement="top"
            >
              <el-icon class="label-help"><QuestionFilled /></el-icon>
            </el-tooltip>
          </div>
          <div class="stat-value small">
            <span>{{ uncatEsText }}</span>
            <span class="slash">/</span>
            <span>{{ uncatDbText }}</span>
          </div>
          <div class="stat-sub">当前存量，非本轮结果</div>
        </div>
        <!--
          本轮口径的分类数：小 / 大分类，来自已拉回的分类明细，不发额外请求。
          与下方「分类维度」表的「共 N 个X分类」是同一个值。
          注意：明细在本轮结束后才生成，同步运行中显示 0；现已去掉单轮 3000 行截断，分类数很大时由后端分页返回。

          「本轮一共」（currentRound.totalCount）已刻意移除：它是<b>开启那一刻</b>的 COUNT 快照，
          而同步期间新入库的商品会被后续批次扫到并同步，实际已同步数会超过它
          （实测 已同步 1,499,435 > 快照 1,499,433）。两者并排显示像算错了，
          且它作为分母的价值也被削弱。分母只在运行中进度条里使用。
        -->
        <div class="stat-card">
          <div class="stat-label">小分类</div>
          <div class="stat-value">{{ num(smallTotal) }}</div>
          <div class="stat-sub">{{ isViewingRunningRound ? '本轮结束后生成' : '本轮出现过的二级分类' }}</div>
        </div>
        <div class="stat-card">
          <div class="stat-label">大分类</div>
          <div class="stat-value">{{ num(bigTotal) }}</div>
          <div class="stat-sub">{{ isViewingRunningRound ? '本轮结束后生成' : '本轮出现过的一级分类' }}</div>
        </div>
      </div>

      <!-- 续跑 / 失败说明 -->
      <el-alert
        v-if="currentRound.resumed"
        type="info"
        :closable="false"
        show-icon
        class="round-alert"
      >
        <div class="alert-body">
          本轮为<b>断点续跑</b>，只处理了 ID {{ currentRound.startLastId }} 之后的商品，
          「本轮已同步」<b>不等于</b>全库总量。要查看完整全量的进度，请对比多轮记录。
        </div>
      </el-alert>
      <el-alert
        v-if="currentRound.outcome === 'failed'"
        type="error"
        :closable="false"
        show-icon
        class="round-alert"
      >
        <template #title>本轮因连续错误中断</template>
        <div class="alert-body">
          {{ summarizeError(currentRound.errorMessage) }}
        </div>
      </el-alert>
      <el-alert
        v-if="currentRound.outcome === 'skipped'"
        type="warning"
        :closable="false"
        show-icon
        class="round-alert"
      >
        <template #title>本轮未执行同步</template>
        <div class="alert-body">
          {{ currentRound.errorMessage || '前置条件未满足。' }}
          请确认「商品索引」开关已打开后再次开启「全量同步」。
        </div>
      </el-alert>
      <el-alert
        v-if="currentRound.outcome === 'locked'"
        type="error"
        :closable="false"
        show-icon
        class="round-alert"
      >
        <template #title>本轮因锁被占用而未执行</template>
        <div class="alert-body">
          开启时已有其它任务持有全量同步锁（另一次全量同步，或兜底巡检正在定向补数据），
          本轮<b>一条都没同步</b>。锁释放后再次开启「全量同步」即可。
        </div>
      </el-alert>
      <el-alert v-if="hasError" type="error" :closable="false" show-icon class="round-alert">
        <template #title>本轮统计未完整落库</template>
        <div class="alert-body">{{ errorText }}</div>
      </el-alert>

      <!-- 分类维度 -->
      <div class="category-block">
        <div class="category-header">
          <span class="block-title">分类维度</span>
          <!--
            大/小分类通过 level 参数下推后端过滤并分页返回，切换会触发一次服务端重取。
            这是去掉「3000 行截断」后必要的取舍：分类数可能很大，必须分页，无法再像以前那样本地全量过滤。
            后端按 batch_id 索引取当前页（默认 50 行），网络往返与 loading 仅作用于当前页。
          -->
          <el-radio-group v-model="level" size="small">
            <el-radio-button :value="1">大分类</el-radio-button>
            <el-radio-button :value="2">小分类</el-radio-button>
          </el-radio-group>
          <span v-if="isViewingRunningRound" class="block-hint">
            本轮同步进行中，分类明细将在结束后生成
          </span>
          <span v-else class="block-hint">
            共 {{ level === 1 ? bigTotal : smallTotal }} 个{{ level === 1 ? '大' : '小' }}分类
          </span>
        </div>

        <el-table
          v-loading="categoryLoading"
          :data="pageRows"
          size="small"
          border
          height="420"
          class="category-table"
          :default-sort="{ prop: 'totalCount', order: 'descending' }"
          @sort-change="onSortChange"
        >
          <el-table-column prop="userId" label="用户ID" width="100" align="right" />
          <el-table-column label="用户" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">
              <div class="avatar-name" v-if="row.userId">
                <el-avatar :size="24" :src="resolveAvatarSrc(row)" @error="handleAvatarError">
                  {{ getAvatarInitial(row) }}
                </el-avatar>
                <span class="name" :title="row.nickname || '-'">{{ row.nickname || '-' }}</span>
              </div>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column prop="categoryName" label="分类名" min-width="160" show-overflow-tooltip />
          <el-table-column label="分类ID" width="100" align="right">
            <template #default="{ row }">{{ categoryIdText(row.categoryId) }}</template>
          </el-table-column>
          <el-table-column v-if="level === 2" label="所属大分类" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ parentName(row) }}</template>
          </el-table-column>
          <!--
            sortable="custom"：表格已分页，内置排序只会排当前页、翻页后乱序。
            改为自定义排序，在全量上排完再切片；default-sort 只对齐后端 ORDER BY total_count DESC 的观感。
          -->
          <el-table-column
            prop="totalCount"
            label="本轮同步"
            width="100"
            align="right"
            sortable="custom"
          />
          <el-table-column prop="successCount" label="成功" width="90" align="right" />
          <el-table-column prop="failedCount" label="失败" width="90" align="right">
            <template #default="{ row }">
              <span :class="{ 'danger-text': row.failedCount > 0 }">{{ row.failedCount }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="deleteCount" label="其中已删除" width="100" align="right" />
          <el-table-column label="占比" min-width="180">
            <template #default="{ row }">
              <div class="ratio-cell">
                <el-progress
                  :percentage="ratioPercent(row)"
                  :stroke-width="8"
                  :show-text="false"
                  class="ratio-bar"
                />
                <span class="ratio-text">{{ ratioText(row) }}%</span>
              </div>
            </template>
          </el-table-column>

          <template #empty>
            <span class="table-empty">
              {{
                categoryError
                  || (!currentRound.synced && !currentRound.failed
                    ? '本轮同步 0 条，不产生分类分布'
                    : '本轮没有分类明细数据')
              }}
            </span>
          </template>
        </el-table>

        <div class="pagination-container">
          <el-pagination
            :key="`${roundId}-${level}`"
            background
            layout="total, sizes, prev, pager, next, jumper"
            v-model:current-page="categoryPage"
            v-model:page-size="categorySize"
            :page-sizes="[20, 50, 100, 200]"
            :pager-count="5"
            :total="categoryTotal"
            :hide-on-single-page="false"
            @current-change="onPageChange"
            @size-change="onSizeChange"
          />
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { QuestionFilled } from '@element-plus/icons-vue'
import {
  getEsCollectHealth,
  getEsFullSyncRoundCategories,
  getEsFullSyncRounds,
  getEsSyncStatsUncategorized
} from '@/api'
import defaultAvatar from '@/assets/默认头像.svg'

/** 运行中轮询间隔 */
const POLL_RUNNING_MS = 4000
/**
 * 挂载后的宽限轮询次数。
 * 覆盖「刚点开启、后端还没把轮次落库」的短暂窗口；宽限内若始终空闲就停止轮询，
 * 避免页面在没有同步任务时仍然不停请求（表现为一直在刷新）。
 */
const GRACE_TICKS = 5

const OUTCOME_META = {
  completed: { text: '跑完', type: 'success' },
  // 中性文案：除了手动停止，「商品索引开关被关闭」也会落到这个 outcome
  stopped: { text: '已停止', type: 'info' },
  failed: { text: '中断', type: 'danger' },
  skipped: { text: '未执行', type: 'warning' },
  locked: { text: '锁被占用', type: 'danger' },
  interrupted: { text: '进程中断', type: 'warning' }
}
const TRIGGER_TEXT = {
  switch: '管理端开关触发',
  manual: '手动接口触发',
  startup: '后端重启自动触发'
}
/** 结束方式对应的「如何结束」说明，避免把触发方式（开关触发）误当成结束方式 */
const OUTCOME_REASON = {
  completed: '正常跑完',
  stopped: '开关被关闭，主动停止',
  failed: '连续错误达上限，自动停止',
  skipped: '前置条件未满足，未执行',
  locked: '锁被占用，未执行',
  interrupted: '进程被 kill/重启，启动时修正'
}

/** 父页面（保存并跳转到同步轮次时）通过递增该 token 触发本面板刷新并选中最新一轮 */
const props = defineProps({
  refreshToken: { type: Number, default: 0 }
})
/** 本轮由「运行中」变为「已结束」时抛出，父页面据此刷新配置快照（开关已被后端自动置回关闭） */
const emit = defineEmits(['finished'])

const loading = ref(false)
const categoryLoading = ref(false)
/** 轮次下拉展示的轮数上限（按客户要求只显示最近 10 次） */
const ROUNDS_LIMIT = 10
/** 最近 ROUNDS_LIMIT 轮（按 ID 倒序，第一条为最新） */
const rounds = ref([])
/** 当前选中的轮次ID：默认最新一轮，切换下拉即切换统计与分类明细 */
const selectedRoundId = ref(null)
/** 已见过的最大轮次ID：用于识别「出现了一轮比之前都新的轮次」并自动选中最新 */
const lastMaxRoundId = ref(null)
/** 选中轮次（选中项不在列表时兜底最新一轮，正常不会发生） */
const currentRound = computed(() =>
  rounds.value.find((round) => round.id === selectedRoundId.value) || rounds.value[0] || null
)
const level = ref(1)
/** 当前页分类行（服务端分页返回，已含用户字段与所属大分类名） */
const pageRows = ref([])
/** 当前页所属轮次ID：用于判断这份明细是不是「当前选中轮次」的 */
const categoriesRoundId = ref(null)
/** 后端返回的本轮各级总数（分页用，统计卡片也用它） */
const categoryTotal = ref(0)
const bigTotal = ref(0)
const smallTotal = ref(0)
/** 分类明细取数失败的可见提示（只在一条数据都没有时给，避免被读成「本轮没有明细」） */
const categoryError = ref('')
/** 后端真实运行状态（health.switches.fullSyncRunning） */
const backendRunning = ref(false)
/** 运行中的实时进度快照（health.switches.fullSyncProgress）：含实时续跑锚点 lastId */
const backendProgress = ref({})

let timer = null
let graceTicks = 0
let categoryRequestId = 0

/** 当前轮次ID（没有轮次时为 null）：分类明细与分页重置都按它走 */
const roundId = computed(() => (currentRound.value ? currentRound.value.id : null))

/**
 * 是否处于运行中。
 *
 * <p>以<b>后端真实运行状态</b>为准，而不是只看数据库里的 batch_status：
 * 进程在同步途中被重启时 close() 来不及执行，批次会永远停在 running，
 * 只看 batch_status 会让页面永久显示「同步运行中」并不停轮询。</p>
 *
 * <p>两者取或：后端刚 start() 但轮次尚未落库时，只有 backendRunning 为真；
 * 反之极端情况下 health 采样滞后时，batch_status 也能兜住。</p>
 */
const isRunning = computed(() => backendRunning.value
  || (!!currentRound.value && currentRound.value.batchStatus === 'running'))

/**
 * 正在运行的那一轮（可能是历史轮次以外的最新一轮）。
 *
 * <p>切换到历史轮次查看时，进度条 / 「结束后生成」等运行时提示只对运行中那一轮有意义，
 * 不应套在用户正在查看的历史轮次上。</p>
 */
const runningRound = computed(() => {
  if (!isRunning.value) return null
  const running = rounds.value.find((round) => round.batchStatus === 'running')
  // 后端刚 start() 但批次状态尚未落库时，视为最新一轮在跑
  return running || rounds.value[0] || null
})

/** 当前选中的是否正是「运行中那一轮」 */
const isViewingRunningRound = computed(() =>
  !!runningRound.value && !!currentRound.value && runningRound.value.id === currentRound.value.id
)

const runningPercent = computed(() => {
  const round = currentRound.value
  if (!round || !round.totalCount) return 0
  const done = (round.synced || 0) + (round.failed || 0)
  return Math.min(100, Math.round((done * 100) / round.totalCount))
})

/**
 * 「本轮范围」卡片：断点续跑 / 全量 的文案。
 *
 * <p>并行同步下 {@code endLastId} 是各分段游标的最小值（minCursor，全局已同步连续前沿 / 续跑锚点），
 * 并非单段扫描终点；且它在轮次进行中尚未收尾时为 null（序列化后被整键剔除，前端读到 undefined）。
 * 因此这里：运行中不渲染「→ undefined」，改用「同步进行中」；收尾后标明「续跑锚点」而非误导性箭头。</p>
 */
const rangeLabel = computed(() =>
  currentRound.value && currentRound.value.resumed ? '断点续跑' : '全量'
)
const rangeSubLine1 = computed(() => {
  const r = currentRound.value
  if (!r) return ''
  if (!r.resumed) return '从头开始（全量扫描）'
  // startLastId 是本轮的「扫描下界」（= 最初那轮的基准 ID），续跑时它不变，
  // 所以不能写成「从 ID X 续跑」——真正的续跑位置见下方「续跑锚点」。
  return `本轮扫描下界 ID ${r.startLastId}`
})
const rangeSubLine2 = computed(() => {
  const r = currentRound.value
  if (!r || !r.resumed) return ''
  const end = r.endLastId
  // endLastId 为 null/undefined（轮次进行中尚未收尾）→ 不显示 undefined
  if (end == null || end === '') {
    return '同步进行中'
  }
  return `续跑锚点 ID ${end}`
})

/**
 * 分类表的分页与排序均由后端完成。
 *
 * <p><b>为什么要后端分页</b>：去掉了原先「单轮明细 3000 行截断」的硬上限（避免静默丢数据），
 * 一轮分类数可能很大；前端只渲染当前页（el-table 无虚拟滚动，整表渲染会卡），其余交给 LIMIT/OFFSET。</p>
 *
 * <p><b>为什么排序要 custom 且下推后端</b>：内置 sortable 只对已传数组排序，分页后变成「页内排序」，
 * 翻页即乱序。所以排序字段回传后端（白名单校验），在全量上排完再取当前页。</p>
 */
const categoryPage = ref(1)
const categorySize = ref(20)
const sortProp = ref('')
const sortOrder = ref(null)

/** el-table 列名 → 后端排序字段（白名单，避免注入） */
const SORT_FIELD_MAP = {
  categoryId: 'category_id',
  totalCount: 'total_count',
  successCount: 'success_count',
  failedCount: 'failed_count',
  deleteCount: 'delete_count',
  id: 'id'
}

/**
 * 切层级 / 改每页条数 / 翻页 / 排序 都会触发服务端重取。
 *
 * <p>轮询不会改这些状态，故不会打扰用户已翻到的页码；只有显式切轮次 / 层级 / 分页 / 排序才重载。</p>
 */
watch([level, categorySize], () => {
  categoryPage.value = 1
  loadCategories()
})

// 切换轮次后立即重取该轮次的分类明细：
// 轮询只在「明细缺失」时补拉，覆盖不了用户在下拉里手动切到历史轮次的场景
watch(roundId, () => {
  if (categoriesRoundId.value !== roundId.value) {
    categoryPage.value = 1
    loadCategories()
  }
})

// 父页面保存并跳转后通过 token 触发：刷新并选中最新一轮（而非停留上一轮）
watch(
  () => props.refreshToken,
  () => {
    refreshAndSelectLatest()
  }
)

function onSortChange({ prop, order }) {
  sortProp.value = order ? prop : ''
  sortOrder.value = order || null
  categoryPage.value = 1
  loadCategories()
}

/** 翻页（用户点击分页器）：仅重取当前页，不打扰其它状态 */
function onPageChange(page) {
  categoryPage.value = page
  loadCategories()
}

/** 改每页条数：回到第 1 页并重取（watch(categorySize) 也会触发，这里显式兜底，避免遗漏） */
function onSizeChange(size) {
  categorySize.value = size
  categoryPage.value = 1
  loadCategories()
}

/**
 * 未归类商品的双口径基线：ES 存量 / 数据库当前值。
 *
 * <p>与卡片区其它「本轮」数字不同源 —— 这两个是「此刻」的存量，与同步轮次无关。
 * <b>ES 侧是裸存量</b>（products 索引 deleted=0 且无有效 categoryId 的文档），含数据库已删除的
 * 残留文档，因此与「ES同步统计」页的 uncategorizedSynced（被数据库数钳过的「成员关系」口径）
 * <b>不是同一个指标</b>，两者不相等属预期，不要互相平账。</p>
 *
 * <p>不参与 4 秒轮询：这两个数字不随同步推进而变化，只在 挂载 / 手动刷新 / 本轮结束时 拉取。</p>
 */
const uncat = ref({})
const uncatLoading = ref(true)

async function loadUncategorized() {
  try {
    const res = await getEsSyncStatsUncategorized()
    const data = (res && res.data && res.data.data) || {}
    // 成功但 payload 为空时保留旧值，不让一次异常把已显示的数字清空
    if (Object.keys(data).length) {
      uncat.value = data
    }
  } catch (error) {
    console.error('加载未归类基线失败:', error)
  } finally {
    uncatLoading.value = false
  }
}

/**
 * 取不到就显示「—」，绝不能显示 0。
 *
 * <p>0 会被读成「真的没有未归类商品」，而真实含义可能是「没查到 / ES 不可用」——
 * 这正是本次要消灭的那种假 0（num() 的兜底值是 '0'，直接用会把失败态显示成 0）。</p>
 */
function dashText(value, available = true) {
  if (!available || value === null || value === undefined || value === '') return '—'
  return num(value)
}

const uncatEsText = computed(() => (uncatLoading.value
  ? '…'
  : dashText(uncat.value.esUncategorized, uncat.value.esAvailable)))
const uncatDbText = computed(() => (uncatLoading.value
  ? '…'
  : dashText(uncat.value.dbUncategorized)))

/** 统计落库失败时，后端会在 errorMessage 里回写 [异常] 标记 —— 单独高亮便于直接看到原因 */
const ERROR_MARK = '[异常]'
const hasError = computed(() => {
  const msg = (currentRound.value && currentRound.value.errorMessage) || ''
  return msg.includes(ERROR_MARK)
})
/** 技术细节兜底：即便后端混入异常类名 / SQL 报错，也不透出给用户 */
const TECH_DETAIL_PATTERN = /(Exception|Error|SQL|java\.|org\.|com\.example|Column '|cannot be null)/i
const FALLBACK_ERROR_TEXT = '本轮统计未能完整记录，商品同步结果不受影响；详情请查看后端日志'

const errorText = computed(() => {
  const msg = (currentRound.value && currentRound.value.errorMessage) || ''
  return msg
    .split(' | ')
    .filter((part) => part.includes(ERROR_MARK))
    .map((part) => {
      const clean = part.replace(ERROR_MARK, '').trim()
      return TECH_DETAIL_PATTERN.test(clean) ? FALLBACK_ERROR_TEXT : clean
    })
    .join('；')
})

/**
 * 把后端回写的详细异常（MyBatis/MySQL 整段堆栈）压缩成一句话摘要，
 * 避免把堆栈直接透给用户。按异常类名/关键字匹配友好文案，匹配不到则回退到通用提示。
 */
const ERROR_SUMMARY_RULES = [
  {
    test: /(MySQLTimeoutException|Statement cancelled due to timeout|Lock wait timeout|timeout or client request)/i,
    text: '数据库查询超时（MySQL 连接/查询超时），同步被中断但进度已保存，可重新开启「全量同步」从断点继续；如频繁出现请检查数据库与 ES 负载。'
  },
  {
    test: /(NoNodeAvailableException|Connection refused|ConnectTimeoutException|远程主机强迫关闭|ConnectException|节点|elasticsearch|RestClient|EsRejected)/i,
    text: 'Elasticsearch 连接异常，请确认 ES 服务可用、网络通畅后重新开启「全量同步」继续。'
  },
  {
    test: /(InterruptedException|被中断|interrupt)/i,
    text: '同步被中断（可能是手动关闭了开关），进度已保存，可重新开启「全量同步」继续。'
  },
  {
    test: /(Communications link failure|CommunicationsException|MySQLTransactionRollback|Deadlock|SQLException|com\.mysql)/i,
    text: '数据库访问异常，请检查数据库连通性后重新开启「全量同步」继续。'
  }
]
const FALLBACK_SUMMARY = '同步过程中发生异常，进度已保存，可重新打开「全量同步」开关从断点继续。'
function summarizeError(raw) {
  const msg = (raw || '').toString()
  if (!msg.trim()) return FALLBACK_SUMMARY
  for (const rule of ERROR_SUMMARY_RULES) {
    if (rule.test.test(msg)) return rule.text
  }
  return FALLBACK_SUMMARY
}

/**
 * 小分类行回显所属大分类名。
 *
 * <p>父分类名由后端在分页查询时 LEFT JOIN 同轮次父行得到（见后端 selectCategoriesPage），
 * 不再依赖前端本地全量明细，因此服务端分页下也能正确显示。</p>
 */
function parentName(row) {
  if (!row || !row.parentId) return '-'
  return row.parentName ? row.parentName : `ID ${row.parentId}`
}

/**
 * 分类ID 展示。
 *
 * <p>未归类那行的 categoryId 是占位值 {@code 0}（{@code ProductSyncBatchCategory.UNCATEGORIZED_ID}），
 * 不是真实分类，显示成 0 会让人以为存在一个 ID 为 0 的分类，故统一显示 {@code -}。</p>
 *
 * <p>刻意<b>不</b>用 {@code row.categoryId || '-'}：那只挡得住数字 0，
 * 后端若把 Long 序列化成字符串 {@code "0"}，非空字符串是 truthy，仍会显示 0。</p>
 */
function categoryIdText(value) {
  const n = Number(value)
  return Number.isFinite(n) && n > 0 ? String(n) : '-'
}

function ratioPercent(row) {
  const round = currentRound.value
  const total = (round && (round.synced || 0) + (round.failed || 0)) || 0
  if (!total || !row || !row.totalCount) return 0
  return Math.min(100, (row.totalCount * 100) / total)
}
/** 占比文案：保留 1 位小数，避免小分类（占比 <1%）被 Math.round 取整成 0% */
function ratioText(row) {
  const p = ratioPercent(row)
  return p === 0 ? '0' : p.toFixed(1)
}

function num(value) {
  const n = Number(value)
  return Number.isFinite(n) ? n.toLocaleString('zh-CN') : '0'
}

// ==================== 用户头像 ====================
// 后端 avatarUrl 已是可访问地址（avatar_doc_id / avatar_url 由后端解析好）；
// 仍为相对路径时拼接基础域名，取不到时回落默认头像，加载失败再回落昵称首字母
function normalizeImageUrl(url) {
  if (!url) return ''
  const trimmed = String(url).trim()
  if (/^https?:\/\//i.test(trimmed)) return trimmed
  const base = window.location.origin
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

/** 后端 LocalDateTime 可能序列化为数组 / ISO 字符串 / 时间戳，统一兜底 */
function toDate(value) {
  if (!value) return null
  if (Array.isArray(value)) {
    const [y, m, d, h, mi, s] = value
    return new Date(y || 1970, (m || 1) - 1, d || 1, h || 0, mi || 0, s || 0)
  }
  if (typeof value === 'number') return new Date(value)
  if (typeof value === 'string') {
    const date = new Date(value.replace(' ', 'T'))
    return Number.isNaN(date.getTime()) ? null : date
  }
  return null
}

function timeText(value) {
  const date = toDate(value)
  if (!date) return '-'
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function durationText(ms) {
  const value = Number(ms)
  if (!Number.isFinite(value) || value <= 0) return '-'
  const seconds = Math.round(value / 1000)
  if (seconds < 60) return `${seconds} 秒`
  const minutes = Math.floor(seconds / 60)
  const rest = seconds % 60
  if (minutes < 60) return rest ? `${minutes} 分 ${rest} 秒` : `${minutes} 分`
  const hours = Math.floor(minutes / 60)
  return `${hours} 小时 ${minutes % 60} 分`
}

function outcomeText(outcome) {
  return (OUTCOME_META[outcome] || {}).text || outcome || '-'
}
function outcomeReason(outcome) {
  return OUTCOME_REASON[outcome] || ''
}

function outcomeTagType(outcome) {
  return (OUTCOME_META[outcome] || {}).type || 'info'
}

function triggerText(trigger) {
  return TRIGGER_TEXT[trigger] || trigger || '-'
}

/**
 * 拉取最近 {@link ROUNDS_LIMIT} 轮供下拉切换（按 ID 倒序，第一条最新）。
 *
 * <p>选项刻意<b>不展示轮次号</b>：#id 对使用者无意义，用「起始时间 + 结果 + 条数」标识一轮。</p>
 *
 * <p>选中轮次在刷新间保持不变；仅当它被挤出最近 10 轮（或已被清理）时回落到最新一轮 ——
 * 例如新一轮开始把旧选中项顶出列表的场景。</p>
 *
 * <p>刻意<b>不</b>用 {@code /full-sync/last-round}：它会附带返回大 / 小分类明细（单轮最多 3000 行），
 * 而本页每 4 秒轮询一次，白拉这份明细纯属浪费。</p>
 */
async function loadRounds() {
  loading.value = true
  try {
    const res = await getEsFullSyncRounds(1, ROUNDS_LIMIT)
    const data = (res && res.data && res.data.data) || {}
    const list = Array.isArray(data.list) ? data.list : []
    rounds.value = list
    const newestId = list.length ? list[0].id : null
    // 出现比已知都新的轮次（新开全量同步 / 后端重启自动触发）：自动选中最新一轮，避免停留上一轮；
    // 否则仅在「当前选中项被挤出最近 10 轮」时回落最新，保留用户手动查看的历史选择。
    if (newestId != null && (lastMaxRoundId.value == null || newestId > lastMaxRoundId.value)) {
      selectedRoundId.value = newestId
    } else if (!list.some((round) => round.id === selectedRoundId.value)) {
      selectedRoundId.value = newestId
    }
    lastMaxRoundId.value = newestId
  } catch (error) {
    console.error('加载全量同步轮次失败:', error)
  } finally {
    loading.value = false
  }
}

/** 直接选中最新一轮（列表按 ID 倒序，第一条即最新） */
function selectLatestRound() {
  if (rounds.value.length) {
    selectedRoundId.value = rounds.value[0].id
  }
}

/** 刷新全部（health + 轮次 + 分类明细）并选中最新一轮：供父页面保存后跳转到同步轮次页调用 */
async function refreshAndSelectLatest() {
  await onRefresh()
  selectLatestRound()
  // 重启宽限轮询：覆盖「保存已返回、但后端尚未把新轮次落库」的短暂窗口。
  // 否则停在上一轮（如出错中断）时轮询早已停止，新轮次出现后不会被自动选中，须手动刷新才更新。
  scheduleTimer()
}

/** 下拉选项文案：不展示轮次号，用「起始时间 + 结果 + 条数」标识一轮 */
function roundOptionLabel(round) {
  const parts = [timeText(round.startTime), outcomeText(round.outcome), `同步 ${num(round.synced)} 条`]
  if (round.failed) parts.push(`失败 ${num(round.failed)}`)
  return parts.join(' · ')
}

/**
 * 拉取当前轮次的分类明细（后端分页 + 排序下推 + 用户字段补全）。
 *
 * <p>大/小分类通过 level 参数下推后端过滤；分页、总数、各级合计都由后端返回。
 * 调用点：切层级 / 翻页 / 改每页条数 / 排序 / 切轮次 / 轮询补拉。</p>
 */
async function loadCategories() {
  if (!roundId.value) {
    pageRows.value = []
    categoryTotal.value = 0
    bigTotal.value = 0
    smallTotal.value = 0
    categoriesRoundId.value = null
    categoryError.value = ''
    return
  }
  // 竞态保护：快速连续刷新时旧响应不得覆盖新响应
  const requestId = ++categoryRequestId
  categoryLoading.value = true
  try {
    const sortField = SORT_FIELD_MAP[sortProp.value] || null
    const sortOrderParam =
      sortOrder.value === 'ascending' ? 'ASC' : (sortOrder.value === 'descending' ? 'DESC' : null)
    const res = await getEsFullSyncRoundCategories(
      roundId.value, level.value, categoryPage.value, categorySize.value, sortField, sortOrderParam
    )
    if (requestId !== categoryRequestId) return
    const data = (res && res.data && res.data.data) || {}
    pageRows.value = Array.isArray(data.list) ? data.list : []
    // 分页总数：取「当前层级计数」与「后端 total」的较大值，并强制数值化。
    // - bigTotal/smallTotal 是当前层级的分页总数，与顶部「共 N 个大/小分类」同源；
    // - data.total 作为兜底；两者任一异常（缺失 / 字符串 / 被写成当页行数）都不会把分页压成 1 页。
    const toNum = (v) => {
      const n = Number(v)
      return Number.isFinite(n) && n > 0 ? n : 0
    }
    const bigCount = toNum(data.bigTotal)
    const smallCount = toNum(data.smallTotal)
    const levelCount = Number(level.value) === 1 ? bigCount : smallCount
    categoryTotal.value = Math.max(levelCount, toNum(data.total))
    bigTotal.value = bigCount
    smallTotal.value = smallCount
    categoriesRoundId.value = roundId.value
    categoryError.value = ''
  } catch (error) {
    if (requestId !== categoryRequestId) return
    console.error('加载轮次分类明细失败:', error)
    // 已有数据时保留旧值，不让一次失败把整张表清空；轮询会在宽限次数内自动重试
    if (!pageRows.value.length) {
      categoryError.value = '分类明细加载失败，请点「刷新」重试'
    }
  } finally {
    if (requestId === categoryRequestId) {
      categoryLoading.value = false
    }
  }
}

/** 拉取后端真实运行状态，避免只看数据库字段导致的僵尸「运行中」 */
async function loadHealth() {
  try {
    const res = await getEsCollectHealth()
    const data = (res && res.data && res.data.data) || {}
    backendRunning.value = !!(data.switches && data.switches.fullSyncRunning)
    backendProgress.value = (data.switches && data.switches.fullSyncProgress) || {}
  } catch (error) {
    console.error('加载 ES 采集健康状态失败:', error)
  }
}

/**
 * 三个串行 await 是<b>故意</b>的，不要顺手并成 Promise.all：
 * loadCategories 用的是 loadRounds 写入的轮次ID，并行会让它拿到 null 而拉不到数据。
 * （另注：loadHealth 内含 ES HTTP 探测与 Canal 的 3 秒超时 TCP 探测，耗时不可控，
 * 若要优化它必须先处理 backendRunning 时序对 isRunning / finished 事件的影响。）
 */
async function refreshAll() {
  await loadHealth()
  await loadRounds()
  await loadCategories()
}

/**
 * 手动刷新。
 *
 * <p>未归类基线<b>刻意不 await</b>：它是静态存量，且数据库侧要扫一次覆盖索引，
 * await 会把本轮轮次 / 分类明细的刷新一起拖住。失败由 loadUncategorized 内部消化。</p>
 */
async function onRefresh() {
  loadUncategorized()
  await refreshAll()
}

function stopTimer() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

/**
 * 只在确有同步任务时轮询。
 *
 * <p>空闲状态下不再定时刷新（此前空闲也按 15s 轮询，页面会一直动），
 * 只保留挂载后的 {@link GRACE_TICKS} 次宽限轮询；宽限内仍空闲即彻底停止，
 * 后续靠「刷新」按钮或切换轮次手动加载。</p>
 */
function scheduleTimer() {
  stopTimer()
  graceTicks = 0
  timer = setInterval(async () => {
    await loadHealth()
    await loadRounds()
    // 分类明细是已结束轮次的静态快照，每次轮询都拉拿回的是同一份数据（后端按 batch_id 取当前页），
    // 只在「当前轮次的明细还没取到」时补一次：覆盖首屏失败重试、以及轮次刚结束明细尚未落库的窗口。
    // 用 categoriesRoundId 而不是 pageRows 是否为空来判断 —— 后者在「新一轮开始、最近一轮变了」
    // 时会误判成「已取到」，拿上一轮的明细充数。
    if (!isRunning.value && categoriesRoundId.value !== roundId.value) {
      await loadCategories()
    }
    graceTicks += 1
    if (!isRunning.value && graceTicks >= GRACE_TICKS) {
      stopTimer()
    }
  }, POLL_RUNNING_MS)
}

// 运行状态变化时调整轮询频率；由「运行中」切到「结束」时立刻补一次明细
watch(isRunning, (running, previous) => {
  scheduleTimer()
  if (previous && !running) {
    loadRounds().then(loadCategories)
    // 本轮刚结束，ES 侧存量已变化 —— 这正是最需要看这组数字的时机，补拉一次
    loadUncategorized()
    emit('finished')
  }
})

onMounted(() => {
  loadUncategorized()
  refreshAll().then(() => {
    scheduleTimer()
    // 若挂载时父页面已触发过跳转（token>0，例如保存后初次进入同步轮次页），直接选中最新一轮
    if (props.refreshToken > 0) selectLatestRound()
  })
})

onUnmounted(() => {
  stopTimer()
})
</script>

<style lang="scss" scoped>
.full-sync-round-panel {
  .round-toolbar {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
    margin-bottom: 12px;

    // 轮次下拉：选项文案较长（时间 + 结果 + 条数），给足宽度避免截断
    .round-select {
      width: 340px;
      max-width: 100%;
    }

    .rounds-help-icon {
      color: #c0c4cc;
      cursor: help;
    }

    .round-meta {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      gap: 10px;
      font-size: 12px;
      color: #909399;

      .meta-failed {
        color: #f56c6c;
      }
    }

    .toolbar-spacer {
      flex: 1;
    }
  }

  .running-bar {
    margin-bottom: 12px;
    padding: 12px 14px;
    background: #fdf6ec;
    border: 1px solid #faecd8;
    border-radius: 8px;

    .running-text {
      margin-top: 8px;
      font-size: 13px;
      color: #606266;

      b {
        color: #303133;
      }
    }

    .running-hint {
      margin-left: 6px;
      font-size: 12px;
      color: #a8abb2;
    }
  }

  .stat-cards {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
    gap: 10px;
    margin-bottom: 12px;

    .stat-card {
      padding: 10px 12px;
      background: #fafafa;
      border: 1px solid #ebeef5;
      border-radius: 8px;

      .stat-label {
        font-size: 12px;
        color: #909399;
      }

      .stat-value {
        margin-top: 4px;
        font-size: 20px;
        font-weight: 600;
        line-height: 1.3;
        color: #303133;

        &.primary {
          color: #409eff;
        }

        &.danger {
          color: #f56c6c;
        }

        &.small {
          font-size: 14px;
        }
      }

      .stat-sub {
        margin-top: 4px;
        font-size: 12px;
        color: #a8abb2;
      }

      // 未归类卡片：口径说明图标 + 两个数字之间的分隔符
      .label-help {
        margin-left: 2px;
        color: #c0c4cc;
        vertical-align: -2px;
        cursor: help;
      }

      .slash {
        margin: 0 4px;
        color: #c0c4cc;
        font-weight: 400;
      }
    }
  }

  .round-alert {
    margin-bottom: 12px;

    .alert-body {
      font-size: 13px;
      line-height: 20px;
    }
  }

  .category-block {
    .category-header {
      display: flex;
      align-items: center;
      gap: 10px;
      margin-bottom: 10px;

      .block-title {
        font-size: 14px;
        font-weight: 600;
        color: #303133;
      }

      .block-hint {
        font-size: 12px;
        color: #909399;
      }
    }

    .category-table {
      width: 100%;
    }

    // 与项目其它列表一致：分页条样式每个文件 scoped 自带一份
    .pagination-container {
      display: flex;
      justify-content: flex-end;
      margin-top: 12px;
    }

    .ratio-cell {
      display: flex;
      align-items: center;
      gap: 8px;

      .ratio-bar {
        flex: 1;
        min-width: 60px;
      }

      .ratio-text {
        flex: none;
        width: 38px;
        font-size: 12px;
        color: #606266;
        text-align: right;
      }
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

    .danger-text {
      color: #f56c6c;
      font-weight: 600;
    }

    .table-empty {
      font-size: 13px;
      color: #909399;
    }
  }
}
</style>
