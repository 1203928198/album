<template>
  <div class="stats-cards">
    <!-- ============ 1. 增量同步（近实时） ============ -->
    <div v-if="showIncremental" class="stats-section">
      <div class="section-head">
        <span class="section-badge live">增量同步 · 近实时（≤{{ incremental.ttlSeconds || 30 }} 秒）</span>
        <span class="section-desc">
          统计商品新增 / 变更 / 下架的同步事件，独立缓存，点「刷新」即为当场数据
        </span>
        <span v-if="incremental.dataTime" class="section-desc">增量统计时间：{{ formatTime(incremental.dataTime) }}</span>
        <span v-if="incremental.lastSyncTime" class="section-desc">最近一条记录：{{ formatTime(incremental.lastSyncTime) }}</span>
        <span v-if="!incrementalAvailable" class="section-estimated">
          增量统计暂不可用：product_sync_record 数据量过大，二维分组查询超时（不影响「全量统计快照」各项）
        </span>
      </div>
      <div class="stat-flex">
        <div v-for="card in incrementalCards" :key="card.label" class="stat-box">
          <div class="stat-label">{{ card.label }}</div>
          <div class="stat-value" :class="card.color">{{ incrementalText(card.value) }}</div>
          <div class="stat-sub">{{ card.hint }}</div>
        </div>
      </div>
    </div>

    <!-- ============ 2. ES 全量快照 · 总量 ============ -->
    <div v-if="showFull" class="stats-section">
      <div class="section-head">
        <span class="section-badge full">全量统计快照</span>
        <span class="section-desc">
          一共 = 数据库里的商品数，已同步 = 搜索引擎里已存在的商品数
        </span>
        <span class="section-desc">快照时间：{{ snapshotAt || '-' }}</span>
      </div>
      <div class="stat-flex">
        <div class="stat-box">
          <div class="stat-label">一共（数据库商品数）</div>
          <div class="stat-value">{{ formatNumber(total) }}</div>
          <div class="stat-sub">已删除的商品不计入</div>
        </div>
        <div class="stat-box">
          <div class="stat-label">已同步</div>
          <div class="stat-value ok">{{ formatEsNumber(synced) }}</div>
          <div class="stat-sub">ES 中实际存在且未删除的文档</div>
        </div>
        <div class="stat-box">
          <div class="stat-label">未同步</div>
          <div class="stat-value warn">{{ formatEsNumber(pending) }}</div>
          <div class="stat-sub">
            商品 {{ formatNumber(pending) }} · 大分类 {{ formatEsNumber(level1.pending) }} · 小分类 {{ formatEsNumber(level2.pending) }}
          </div>
        </div>
        <div class="stat-box">
          <div class="stat-label">同步失败</div>
          <div class="stat-value danger">{{ formatFailedCount(failed.products) }}</div>
          <div class="stat-sub">
            商品 {{ formatFailedCount(failed.products) }} · 大分类 {{ formatEsNumber(failed.level1Categories) }} · 小分类
            {{ formatEsNumber(failed.level2Categories) }}
          </div>
          <div v-if="failedTruncated" class="stat-sub">
            已达统计上限 {{ formatNumber(failed.limit) }}（取最近失败记录），实际更多；用户列表与分类列表的失败数同此口径
          </div>
        </div>
        <div v-if="esExtraDocuments > 0" class="stat-box">
          <div class="stat-label">ES 多余文档</div>
          <div class="stat-value warn">{{ formatEsNumber(esExtraDocuments) }}</div>
          <div class="stat-sub">搜索引擎里还有、数据库里已经没有的商品（历史残留），已从「未同步」中剔除</div>
        </div>
      </div>
    </div>

    <!-- ============ 3. ES 全量快照 · 商品类型 ============ -->
    <div v-if="showFull" class="stats-section">
      <div class="section-head">
        <span class="section-badge full">商品类型</span>
        <span class="section-desc">
          按商品的来源类型统计；未同步 = 总数 − 已同步 − 失败
        </span>
      </div>
      <el-alert
        v-if="typeStats.partial"
        class="stats-tip"
        type="info"
        :closable="false"
        :title="`「未标记」= 商品没有记录来源类型（历史商品未回填），因此无法归到上面任何一个类型；其中已有 ${formatNumber(typeStats.unmarkedSynced)} 个同步到搜索引擎，但同样没有类型信息，无法拆分到具体类型下`"
      />
      <div class="stat-flex">
        <div v-for="item in typeItems" :key="item.key" class="stat-box">
          <div class="stat-label">{{ item.name }}</div>
          <div class="stat-value">{{ formatNumber(item.total) }}</div>
          <div class="stat-sub">
            <span class="ok">已同步 {{ formatEsNumber(item.synced) }}</span>
            <span class="warn">未同步 {{ formatEsNumber(item.pending) }}</span>
            <span v-if="item.failed" class="danger">失败 {{ formatEsNumber(item.failed) }}</span>
          </div>
        </div>
      </div>
    </div>

    <!-- ============ 4. ES 全量快照 · 分类 ============ -->
    <div v-if="showFull" class="stats-section">
      <div class="section-head">
        <span class="section-badge full">分类</span>
        <span class="section-desc">
          分类是否已写入分类索引（product_category）；只统计分类本身，与分类下的商品无关
        </span>
        <span v-if="!categorySelfAvailable" class="section-estimated">
          分类索引不可用（开关未开启或查询失败），暂无法获取分类自身同步状态
        </span>
      </div>
      <div class="stat-flex">
        <div class="stat-box">
          <div class="stat-label">大分类</div>
          <div class="stat-value">{{ categorySelfText(categorySelfLevel1.total) }}</div>
          <div class="stat-sub">
            <span class="ok">已同步 {{ categorySelfText(categorySelfLevel1.synced) }}</span>
            <span class="warn">未同步 {{ categorySelfText(categorySelfLevel1.pending) }}</span>
          </div>
        </div>
        <div class="stat-box">
          <div class="stat-label">小分类</div>
          <div class="stat-value">{{ categorySelfText(categorySelfLevel2.total) }}</div>
          <div class="stat-sub">
            <span class="ok">已同步 {{ categorySelfText(categorySelfLevel2.synced) }}</span>
            <span class="warn">未同步 {{ categorySelfText(categorySelfLevel2.pending) }}</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  overview: { type: Object, default: () => ({}) },
  esOk: { type: Boolean, default: true },
  /** all / full / incremental：控制「增量实时」与「ES 全量」两段是否展示，便于分别测试 */
  mode: { type: String, default: 'all' }
})

const showIncremental = computed(() => props.mode !== 'full' && props.overview.incrementalEnabled !== false)
const showFull = computed(() => props.mode !== 'incremental')

const total = computed(() => props.overview.total)
const synced = computed(() => props.overview.synced)
const pending = computed(() => props.overview.pending)
const snapshotAt = computed(() => props.overview.snapshotAt)
const failed = computed(() => props.overview.failed || {})
const failedTruncated = computed(() => failed.value.truncated === true)
const esExtraDocuments = computed(() => Number(props.overview.esExtraDocuments) || 0)
const typeStats = computed(() => props.overview.typeStats || {})
const incremental = computed(() => props.overview.incremental || {})
const byType = computed(() => incremental.value.byType || {})
/**
 * 增量块是否可用。
 *
 * 后端在 product_sync_record 全表二维分组超时（表已达千万行级）时会返回
 * `available: false` 且所有数字为 null。此时必须显示 `-` 而不是 0 ——
 * 否则「取不到」会被误读成「真的没有增量事件」。字段缺省时按可用处理（兼容旧响应）。
 */
const incrementalAvailable = computed(() => incremental.value.available !== false)
// 商品口径的分类维度（大分类含其下小分类的商品数/已同步）：仅用于总量卡「未同步」副行的商品拆分
const categoryStats = computed(() => props.overview.categoryStats || {})
const level1 = computed(() => categoryStats.value.level1 || {})
const level2 = computed(() => categoryStats.value.level2 || {})
// 分类「自身」同步状态（分类是否已写入 product_category 索引），与「分类下商品」无关
const categorySelf = computed(() => props.overview.categorySelfSync || {})
const categorySelfAvailable = computed(() => categorySelf.value.available === true)
const categorySelfLevel1 = computed(() => categorySelf.value.level1 || {})
const categorySelfLevel2 = computed(() => categorySelf.value.level2 || {})

const typeItems = computed(() => (typeStats.value.items || []))

const incrementalCards = computed(() => {
  const inc = incremental.value
  const types = byType.value
  const other = Number(types.other) || 0
  return [
    {
      label: '增量记录总数',
      value: inc.recordTotal,
      hint: other > 0
        ? `每次商品变更记一条，同一商品可能多条；其中其他类型 ${other}`
        : '每次商品变更记一条，同一商品可能多条',
      color: ''
    },
    { label: '增量同步成功', value: inc.success, hint: '已成功写入搜索引擎的事件数', color: 'ok' },
    { label: '增量同步失败', value: inc.failed, hint: '写入失败、已记录待排查的事件数', color: 'danger' },
    { label: '增量待同步', value: inc.pending, hint: '还在排队、尚未写入搜索引擎的事件数', color: 'warn' },
    { label: '新增', value: types.create, hint: '在搜索引擎里新增商品的事件数', color: '' },
    { label: '更新', value: types.update, hint: '在搜索引擎里更新商品的事件数', color: '' },
    { label: '下架', value: types.remove, hint: '从搜索引擎里移除商品的事件数', color: '' }
  ]
})

/**
 * 分类自身同步指标文案。
 *
 * 分类索引不可用（开关未开 / 查询失败）时统一显示 `-`，而不是 0 ——
 * 否则「取不到」会被误读成「真的一个都没同步」。
 */
function categorySelfText(value) {
  if (!categorySelfAvailable.value) return '-'
  return formatNumber(value)
}

/**
 * 增量指标文案。
 *
 * 后端全表分组超时（product_sync_record 数据量过大）时返回 available=false 且数字为 null，
 * 此时统一显示 `-`，不要把「取不到」渲染成「真的 0」。
 */
function incrementalText(value) {
  if (!incrementalAvailable.value) return '-'
  return formatNumber(value)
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

/**
 * 同步失败数。
 *
 * 后端取数 SQL 带 5000 条上限，触顶时只是一个下界，必须显示成 `≥5000`
 * 而不是照常显示 5000 —— 否则失败规模被静默少算。
 */
function formatFailedCount(value) {
  const text = formatNumber(value)
  return failedTruncated.value ? `≥${text}` : text
}

function formatTime(value) {
  if (value === null || value === undefined || value === '') return '-'
  const text = String(value).trim()
  if (!text) return '-'
  return text.replace('T', ' ')
}
</script>

<style lang="scss" scoped>
.stats-cards {
  .stats-section {
    margin-bottom: 18px;
  }

  .section-head {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px;
    margin-bottom: 10px;
  }

  .section-badge {
    padding: 2px 10px;
    border-radius: 10px;
    font-size: 12px;
    font-weight: 600;
    letter-spacing: 0.5px;

    &.full {
      color: #337ecc;
      background: #ecf5ff;
      border: 1px solid #d9ecff;
    }

    &.live {
      color: #b88230;
      background: #fdf6ec;
      border: 1px solid #faecd8;
    }
  }

  .section-desc {
    color: #909399;
    font-size: 12px;
  }

  .section-estimated {
    color: #e6a23c;
    font-size: 12px;
  }

  .stats-tip {
    margin-bottom: 10px;
  }

  .stat-flex {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
    gap: 12px;
  }

  .stat-box {
    padding: 14px 16px;
    border: 1px solid #ebeef5;
    border-radius: 4px;
    background: #fafafa;
    transition: border-color 0.2s, box-shadow 0.2s, transform 0.2s;

    &:hover {
      border-color: #c6e2ff;
      box-shadow: 0 2px 10px rgba(64, 158, 255, 0.1);
      transform: translateY(-1px);
    }
  }

  .stat-label {
    color: #606266;
    font-size: 13px;
  }

  .stat-value {
    margin-top: 8px;
    color: #303133;
    font-size: 20px;
    font-weight: 600;
    line-height: 1.2;

    &.ok {
      color: #67c23a;
    }

    &.warn {
      color: #e6a23c;
    }

    &.danger {
      color: #f56c6c;
    }
  }

  .stat-sub {
    display: flex;
    flex-wrap: wrap;
    gap: 10px;
    margin-top: 8px;
    color: #909399;
    font-size: 12px;
    line-height: 1.5;

    .ok {
      color: #67c23a;
    }

    .warn {
      color: #e6a23c;
    }

    .danger {
      color: #f56c6c;
    }
  }
}
</style>
