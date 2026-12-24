<template>
	<view class="vector-sync-page">
		<scroll-view
			scroll-y
			class="vs-scroll"
			:style="{ height: '100vh' }"
			:refresher-enabled="_refresherEnabled"
			<!-- #ifdef APP-PLUS -->
			:refresher-default-style="_appRefreshStyle"
			<!-- #endif -->
			:refresher-triggered="isRefreshing"
			@refresherrefresh="onPullRefresh"
			@scrolltolower="loadMore">
			<!-- #ifdef APP-PLUS -->
			<view v-if="isRefreshing" class="app-refresh-indicator">
				<view class="app-refresh-dot"></view>
				<view class="app-refresh-dot"></view>
				<view class="app-refresh-dot"></view>
			</view>
			<!-- #endif -->

			<!-- 汇总概览 -->
			<view class="summary-card">
				<view class="summary-head">
					<text class="summary-title">同步概览</text>
					<view class="summary-refresh" @click="onPullRefresh">
						<u-icon name="reload" size="26" color="#7b8494"></u-icon>
						<text class="summary-refresh-text">刷新</text>
					</view>
				</view>
				<view class="summary-grid">
					<view
						class="summary-cell"
						v-for="(item, index) in summaryCells"
						:key="index"
						:class="['stat-' + item.type, { active: isSummaryActive(item) }]"
						@click="onSummaryTap(item)">
						<text class="summary-value">{{ item.count }}</text>
						<text class="summary-label">{{ item.label }}</text>
					</view>
				</view>
				<!-- 甲方需求6：图片维度指标（自己的图片数量 / 已同步图片数量）。
				     口径：search_stat 里 owner_user_id = 当前登录账号的图片行 ——
				     本系统一个账号对应一个店铺，因此等同「本店铺」口径；
				     且只含**已经进入搜图索引**的图片，未进索引的图片不计入。
				     数字不新造：直接取后端 /stats/users 已返回的 totalImages/successImages。 -->
				<view class="image-metrics">
					<view class="image-metric">
						<text class="image-metric-label">自己的图片数量</text>
						<text class="image-metric-value">{{ summary.totalImages }}</text>
					</view>
					<view class="image-metric ok">
						<text class="image-metric-label">已同步图片数量</text>
						<text class="image-metric-value">{{ summary.successImages }}</text>
					</view>
				</view>
				<view class="image-metrics-hint">
					<!-- 2026-10 口径文案对齐：本页所有数字都只统计当前登录账号（= 本店铺），
					     原文案写「不按店铺」容易被读成"不是店铺数据"，故改为明确的本店铺表述。 -->
					<text>口径：按当前登录账号（本店铺）统计已进入搜图索引的图片；其中待同步 {{ summary.pendingImages }} 张 · 失败 {{ summary.failedImages }} 张</text>
				</view>
			</view>

			<!-- 甲方需求（搜图同步统计）：同步数量（每小时 / 每天）。
			     数据源：/user/vector-sync/sync-history —— 后端强制以当前登录账号作为 owner_user_id
			     查询 search_stat 的小时桶，只返回本店铺数据，不再返回全平台 Worker 汇总；
			     「每天」= 同一批小时桶按手机本地时区求和。 -->
			<view class="trend-card">
				<view class="trend-head">
					<text class="trend-title">同步数量</text>
					<view class="trend-switch">
						<view
							class="trend-switch-item"
							:class="{ active: trendMode === 'hour' }"
							@click="switchTrend('hour')">
							<text>每小时</text>
						</view>
						<view
							class="trend-switch-item"
							:class="{ active: trendMode === 'day' }"
							@click="switchTrend('day')">
							<text>每天</text>
						</view>
					</view>
				</view>

				<!-- 自己的按天同步数量：复用管理端「搜图图片统计」的 dateType 窗口口径
				     （search_stat 上 owner_user_id = 当前登录用户 + sync_time 落在窗口内）。 -->
				<view class="mine-daily">
					<view class="mine-daily-item" v-for="(item, index) in mineDailyCells" :key="index">
						<text class="mine-daily-label">{{ item.label }}</text>
						<text class="mine-daily-value">{{ item.value }}</text>
					</view>
				</view>
				<view class="mine-daily-hint">
					<text>上方为「本店铺」图片同步数量（口径：本账号已同步图片里 sync_time 落在该窗口内的张数，复用管理端「今日 / 近7天 / 近30天」窗口口径）；下方趋势同样只统计本店铺，不含其它店铺。</text>
				</view>

				<view v-if="trendLoading" class="trend-empty">
					<text>加载中...</text>
				</view>
				<view v-else-if="trendRows.length === 0" class="trend-empty">
					<!-- 口径已改为本店铺：小时桶由本账号的 sync_time 聚合而来，
					     没有数据只代表本店铺在该时间段内没有同步记录，与全平台 Worker 无关。 -->
					<text>暂无同步历史（本店铺在所选时间段内没有图片同步记录）</text>
				</view>
				<view v-else class="trend-list">
					<view class="trend-row" v-for="(row, index) in trendRows" :key="index">
						<text class="trend-label">{{ row.label }}</text>
						<view class="trend-bar-wrap">
							<view class="trend-bar" :style="{ width: row.percent + '%' }"></view>
						</view>
						<view class="trend-counts">
							<text class="trend-value">同步 {{ row.processed }}</text>
							<text class="trend-value ok">完成 {{ row.completed }}</text>
							<text class="trend-value bad" v-if="row.failed > 0">失败 {{ row.failed }}</text>
						</view>
					</view>
				</view>

				<view class="trend-tip">
					<text>{{ trendTip }}</text>
				</view>
			</view>

			<!-- 搜索框 -->
			<view class="search-bar">
				<u-search
					v-model="keyword"
					placeholder="搜索商品名称/描述/货号"
					:show-action="false"
					:clearabled="true"
					:height="64"
					@search="onKeywordSearch"
					@custom="onKeywordSearch"
					@change="onKeywordChange"
					@clear="onKeywordClear">
				</u-search>
			</view>

			<!-- 状态筛选 -->
			<view class="status-filter-bar">
				<view
					class="status-filter-item"
					v-for="(opt, index) in filterOptions"
					:key="index"
					:class="{ active: activeFilter === opt.value }"
					@click="onFilterChange(opt.value)">
					<text>{{ opt.label }}</text>
				</view>
			</view>

			<!-- 列表 / 加载 / 空态 -->
			<view class="list-area">
				<!-- 统计服务不可用（后端返回 503）：明确提示，绝不显示成全 0 -->
				<view v-if="statsUnavailable" class="state-box">
					<text class="state-text">{{ statsUnavailableText }}</text>
					<text class="state-tip">下拉可重试</text>
				</view>

				<!-- 【2026-11-02 修复】请求失败的兜底态：以前 $get 对非 200 业务码是 reject，
				     loadList 的 catch 只 console.error，列表就停在上一次的 []，
				     页面最终显示「暂无同步记录」，把「加载失败」伪装成「真的没有数据」。
				     现在只要拿不到成功响应就走这里，只有「成功响应 + 确实 0 条」
				     才显示下面的空态。 -->
				<!-- 注意还要判 productList.length：下拉刷新失败时列表里可能还有上一次的数据，
				     那种情况保留旧列表更友好，不能因为一次失败就把已有内容清空。 -->
				<view v-else-if="loadFailed && productList.length === 0" class="state-box">
					<text class="state-text">{{ loadFailedText }}</text>
					<text class="state-tip">下拉可重试</text>
				</view>

				<view v-else-if="firstLoading" class="state-box">
					<text class="state-text">加载中...</text>
				</view>

				<view v-else-if="productList.length === 0" class="state-box">
					<!-- 甲方需求1：空态图标换成与项目风格一致的矢量空态图标。
					     原来的 /static/empty-box.png 只有 120×96，被拉伸到 280rpx 会发虚，
					     且是自动生成的灰色占位图；这里改用全项目主流的 uView 空态字形
					     （与 CartContent.vue 的 empty-car、cleanup.vue 的 empty-list 同一用法），
					     零外部依赖、不会出现 404 图。 -->
					<view class="empty-icon">
						<u-icon name="empty-data" size="180" color="#c9cdd4"></u-icon>
					</view>
					<text class="state-text">{{ emptyText }}</text>
					<text class="state-tip" v-if="!keyword && !activeFilter">下拉可刷新同步状态</text>
				</view>

				<view v-else class="sync-list">
					<view class="sync-item" v-for="(item, index) in productList" :key="index" @click="openDetail(item)">
						<view class="item-body">
							<view class="item-top">
								<text class="item-name">{{ item.productName }}</text>
								<view class="sync-tag" :class="'sync-tag-' + item.syncClass">
									<text>{{ item.syncStatusText }}</text>
								</view>
							</view>
							<text class="item-meta">{{ item.metaText }}</text>
							<!-- 甲方需求2：多图展示，复用「批量分享」页同一套组件
							     （ImageCardComponent，最多 5 张、第 5 张出 +N 遮罩，
							     尺寸/圆角/间距都由该组件决定，不另写一套会漂移的实现）。 -->
							<ImageCardComponent
								v-if="item.imageCards.length"
								:dataList="item.imageCards"
							></ImageCardComponent>
							<view class="item-progress">
								<text class="pg pg-ok">成功 {{ item.syncedCount }}</text>
								<text class="pg-sep">/</text>
								<text class="pg pg-bad" :class="{ strong: item.failedCount > 0 }">失败 {{ item.failedCount }}</text>
								<text class="pg-sep">/</text>
								<text class="pg pg-total">共 {{ item.imageTotalCount }}</text>
								<text class="pg pg-run" v-if="item.syncingCount > 0">同步中 {{ item.syncingCount }}</text>
								<text class="pg pg-wait" v-if="item.pendingCount > 0">待同步 {{ item.pendingCount }}</text>
							</view>
							<view class="item-footer">
								<text class="item-time">最后同步：{{ item.lastSyncText }}</text>
								<view v-if="item.failedCount > 0" class="item-fail">
									<view class="fail-dot"></view>
									<text class="fail-text">{{ item.lastFailReason || '点击查看失败原因' }}</text>
									<u-icon name="arrow-right" size="22" color="#f56c6c"></u-icon>
								</view>
							</view>
						</view>
					</view>

					<!-- 加载更多 -->
					<view class="load-more" v-if="hasMore">
						<text>{{ loadingMore ? '加载中...' : '上拉加载更多' }}</text>
					</view>
					<view class="load-more no-more" v-if="!hasMore">
						<text>没有更多了</text>
					</view>
				</view>
			</view>

			<view class="bottom-safe-area"></view>
		</scroll-view>

		<!-- 同步详情弹层 -->
		<u-popup v-model="showDetail" mode="bottom" border-radius="20">
			<view class="detail-modal" v-if="detailProduct">
				<view class="modal-header">
					<text class="modal-title">同步详情</text>
					<u-icon name="close" size="26" color="#666" @click="showDetail = false"></u-icon>
				</view>
				<scroll-view scroll-y class="modal-content">
					<!-- 商品概要 -->
					<view class="detail-summary">
						<image class="detail-cover" :src="detailProduct.cover || defaultCover" mode="aspectFill"></image>
						<view class="detail-summary-info">
							<text class="detail-name">{{ detailProduct.productName }}</text>
							<text class="detail-meta">{{ detailProduct.metaText }}</text>
							<view class="sync-tag" :class="'sync-tag-' + detailProduct.syncClass">
								<text>{{ detailProduct.syncStatusText }}</text>
							</view>
						</view>
					</view>

					<!-- 甲方需求2：详情里复用同一套多图组件（>1 张才展示，单图保持原封面样式） -->
					<ImageCardComponent
						v-if="detailProduct.imageCards && detailProduct.imageCards.length > 1"
						:dataList="detailProduct.imageCards"
					></ImageCardComponent>

					<!-- 进度 -->
					<view class="detail-section">
						<text class="section-title">同步进度</text>
						<view class="detail-progress">
							<view class="progress-cell">
								<text class="progress-value">{{ detailProduct.imageTotalCount }}</text>
								<text class="progress-label">图片总数</text>
							</view>
							<view class="progress-cell ok">
								<text class="progress-value">{{ detailProduct.syncedCount }}</text>
								<text class="progress-label">成功</text>
							</view>
							<view class="progress-cell bad">
								<text class="progress-value">{{ detailProduct.failedCount }}</text>
								<text class="progress-label">失败</text>
							</view>
							<view class="progress-cell run">
								<text class="progress-value">{{ detailProduct.syncingCount }}</text>
								<text class="progress-label">同步中</text>
							</view>
							<view class="progress-cell wait">
								<text class="progress-value">{{ detailProduct.pendingCount }}</text>
								<text class="progress-label">待同步</text>
							</view>
							<view class="progress-cell retry">
								<text class="progress-value">{{ detailProduct.retryCount }}</text>
								<text class="progress-label">重试次数</text>
							</view>
						</view>
					</view>

					<!-- 时间信息 -->
					<view class="detail-section">
						<text class="section-title">同步信息</text>
						<view class="detail-list">
							<view class="detail-item">
								<text class="detail-label">最后同步时间</text>
								<text class="detail-value">{{ detailProduct.lastSyncText }}</text>
							</view>
							<view class="detail-item">
								<text class="detail-label">最近尝试时间</text>
								<text class="detail-value">{{ detailProduct.lastAttemptText }}</text>
							</view>
							<view class="detail-item">
								<text class="detail-label">创建时间</text>
								<text class="detail-value">{{ detailProduct.createText }}</text>
							</view>
						</view>
					</view>

					<!-- 失败原因 -->
					<view class="detail-section" v-if="detailProduct.failedCount > 0">
						<text class="section-title">失败原因</text>
						<view class="fail-reason-box">
							<text class="fail-reason-text">{{ detailProduct.lastFailReason || '暂无失败原因详情' }}</text>
						</view>
					</view>
				</scroll-view>
			</view>
			<view class="modal-safe-area"></view>
		</u-popup>
	</view>
</template>

<script>
import { normalizeImageUrl } from '@/utils/imageUrl.js';
import { uploadUrl } from '@/utils/BaseUrl';
// 甲方需求2：多图展示直接复用「批量分享」页的同一套组件，避免另写一套后样式漂移
import ImageCardComponent from '@/subpages/shop/batchShare/ImageCardComponent.vue';

const SYNC_STATUS_TEXT = {
	NOT_SYNCED: '未同步',
	PENDING: '待同步',
	SYNCING: '同步中',
	SUCCESS: '成功',
	FAILED: '失败'
};

const PRODUCT_STATUS_TEXT = {
	0: '草稿',
	1: '已上架',
	2: '已下架'
};

export default {
	components: {
		ImageCardComponent
	},
	data() {
		return {
			defaultCover: '/static/empty-product.png',
			// 汇总
			summary: {
				totalProducts: 0,
				notSyncedCount: 0,
				pendingCount: 0,
				syncingCount: 0,
				successCount: 0,
				failedCount: 0,
				// 甲方需求6：图片维度（口径见模板注释与服务端注释）
				totalImages: 0,
				successImages: 0,
				pendingImages: 0,
				failedImages: 0
			},
			// 搜索
			keyword: '',
			searchTimer: null,
			// 状态筛选
			activeFilter: '',
			filterOptions: [
				{ label: '全部', value: '' },
				{ label: '未同步', value: 'NOT_SYNCED' },
				{ label: '待同步', value: 'PENDING' },
				{ label: '同步中', value: 'SYNCING' },
				{ label: '成功', value: 'SUCCESS' },
				{ label: '失败', value: 'FAILED' }
			],
			// 列表
			productList: [],
			totalCount: 0,
			page: 1,
			pageSize: 10,
			hasMore: true,
			fetching: false,
			loadingMore: false,
			firstLoading: true,
			isRefreshing: false,
			reqSeq: 0,
			// 统计服务不可用（后端 503）：显示明确提示，不把失败显示成全 0
			statsUnavailable: false,
			statsUnavailableText: '统计服务暂不可用，请稍后重试',
			// 列表加载失败（非 503 的其它错误：500 / 400 / 网络失败等）。
			// 【2026-11-02 修复】与「真的没有数据」严格区分开：
			//   - 请求失败 → loadFailed = true，页面提示「加载失败，下拉可重试」；
			//   - 请求成功但 0 条 → 才显示「暂无同步记录 / 暂无XX的商品」。
			// 旧实现里两者都会落到空态，甲方看到的就是「明明有商品却提示暂无同步记录」。
			loadFailed: false,
			loadFailedText: '同步数据加载失败，请下拉重试',
			// 甲方需求5：同步数量（每小时 / 每天）
			// trendBuckets 存后端返回的本店铺小时桶原始数据（一次拉 7 天 = 168 桶）
			trendMode: 'hour',
			trendBuckets: [],
			trendLoading: true,
			trendUnavailable: false,
			// 自己的按天同步数量（后端 mine：today/7d/30d；拿不到时该格为空 → 显示 --）
			mineDaily: null,
			// 详情弹层
			showDetail: false,
			detailProduct: null
		};
	},
	computed: {
		summaryCells() {
			const s = this.summary || {};
			return [
				{ type: 'total', label: '商品总数', count: s.totalProducts || 0, filter: '' },
				{ type: 'success', label: '成功', count: s.successCount || 0, filter: 'SUCCESS' },
				{ type: 'failed', label: '失败', count: s.failedCount || 0, filter: 'FAILED' },
				{ type: 'syncing', label: '同步中', count: s.syncingCount || 0, filter: 'SYNCING' },
				{ type: 'pending', label: '待同步', count: s.pendingCount || 0, filter: 'PENDING' },
				{ type: 'notsynced', label: '未同步', count: s.notSyncedCount || 0, filter: 'NOT_SYNCED' }
			];
		},
		emptyText() {
			if (this.keyword) return '未找到相关商品';
			if (this.activeFilter) {
				const opt = this.filterOptions.find(o => o.value === this.activeFilter);
				return `暂无${(opt && opt.label) || ''}的商品`;
			}
			return '暂无同步记录';
		},
		/**
		 * 甲方需求：同步数量（每小时 / 每天）。
		 *
		 * 「每小时」= 后端按本店铺（当前登录账号）聚合的小时桶原样（最近 24 个，倒序，越新越靠上）。
		 * 「每天」  = 把同一批小时桶按**手机本地时区**归集成自然日再求和 ——
		 *           与管理端统计页用浏览器本地时区渲染小时桶是同一约定，
		 *           只是换了桶宽，没有新造统计口径。
		 * 进度条宽度按当前视图内最大值归一化，只用于看趋势，不参与任何数字。
		 */
		trendRows() {
			const buckets = Array.isArray(this.trendBuckets) ? this.trendBuckets : [];
			if (!buckets.length) return [];
			if (this.trendMode === 'day') {
				const byDay = new Map();
				buckets.forEach(bucket => {
					const label = this.toLocalDate(bucket.bucketHour);
					if (!label) return;
					const acc = byDay.get(label) || {
						label: label.slice(5), processed: 0, completed: 0, failed: 0
					};
					acc.processed += Number(bucket.processedCount) || 0;
					acc.completed += Number(bucket.vectorCompletedCount) || 0;
					acc.failed += Number(bucket.failureCount) || 0;
					byDay.set(label, acc);
				});
				const rows = Array.from(byDay.values());
				return this.withPercent(rows.reverse());
			}
			const rows = buckets.slice(-24).reverse().map(bucket => ({
				label: this.toLocalHourLabel(bucket.bucketHour),
				processed: Number(bucket.processedCount) || 0,
				completed: Number(bucket.vectorCompletedCount) || 0,
				failed: Number(bucket.failureCount) || 0
			}));
			return this.withPercent(rows);
		},
		trendTip() {
			if (this.trendUnavailable) {
				return '同步数量暂不可用（搜图统计服务未就绪），下拉可重试';
			}
			// 2026-10 口径文案对齐：接口 /user/vector-sync/sync-history 已按当前登录账号
			// （owner_user_id）聚合，返回的就是本店铺数据，不再展示全平台 Worker 汇总，
			// 因此这里不能再写"全平台所有店铺合计"。
			return '口径：只统计本店铺（当前登录账号）的图片同步记录，按自然小时汇总，不含其它店铺与全平台汇总；时间按手机本地时区显示。';
		},
		/** 「自己的按天同步数量」三个格子：今日 / 近7天 / 近30天（拿不到显示 --，不显示成 0） */
		mineDailyCells() {
			const mine = this.mineDaily || {};
			const pick = value => (value === null || value === undefined ? '--' : value);
			return [
				{ label: '今日', value: pick(mine.today) },
				{ label: '近7天', value: pick(mine['7d']) },
				{ label: '近30天', value: pick(mine['30d']) }
			];
		}
	},
	onLoad() {
		this.loadSummary();
		this.loadList(true);
		this.loadTrend();
	},
	onUnload() {
		this.clearSearchTimer();
	},
	methods: {
		/** 视图内按最大值归一化进度条宽度（纯展示，不产生任何统计数字） */
		withPercent(rows) {
			const max = rows.reduce((acc, row) => Math.max(acc, row.processed || 0), 0);
			return rows.map(row => ({
				...row,
				percent: max > 0 ? Math.max(4, Math.round((row.processed || 0) * 100 / max)) : 0
			}));
		},
		/** ISO 时间（UTC）→ 手机本地时区的「年-月-日」，用于「每天」归集 */
		toLocalDate(value) {
			const date = this.parseDate(value);
			if (!date) return '';
			const pad = n => String(n).padStart(2, '0');
			return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
		},
		/** ISO 时间（UTC）→ 手机本地时区的「月-日 时:00」 */
		toLocalHourLabel(value) {
			const date = this.parseDate(value);
			if (!date) return '--';
			const pad = n => String(n).padStart(2, '0');
			return `${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:00`;
		},
		parseDate(value) {
			if (!value) return null;
			const date = new Date(String(value));
			return isNaN(date.getTime()) ? null : date;
		},
		switchTrend(mode) {
			if (this.trendMode === mode) return;
			this.trendMode = mode;
		},
		/**
		 * 甲方需求：拉取本店铺同步数量历史（/user/vector-sync/sync-history）。
		 *
		 * 一次拉 7 天（168 桶）：「每小时」视图用最后 24 桶，「每天」视图把 168 桶按本地时区
		 * 归集成 7 天，切换视图不再发请求。hours 上限 720 与后端一致，这里用 168 是
		 * 因为小程序端只展示 7 天趋势，避免一次拉过多数据。
		 */
		async loadTrend() {
			this.trendLoading = true;
			try {
				// 【2026-11-02 修复】与列表/汇总同一处问题：不传 resolveOnBusinessError 时，
				// 后端业务码 503 会被 http.js 的 handleError 直接 reject，
				// 下面的 code===503 分支是死代码，趋势图只能静默停在空态。
				const res = await this.$get('/user/vector-sync/sync-history', { hours: 168 }, {
					showLoading: false,
					resolveOnBusinessError: true
				});
				if (res && res.code === 503) {
					this.trendUnavailable = true;
					this.trendBuckets = [];
					this.mineDaily = null;
					return;
				}
				if (res && res.code === 200 && res.data) {
					this.trendUnavailable = false;
					const items = res.data.items;
					this.trendBuckets = Array.isArray(items) ? items : [];
					this.mineDaily = res.data.mine || null;
				} else if (res && res.code !== 200) {
					// 其它业务错误（400/500 等）：按「同步数量暂不可用」提示（趋势卡片自带文案），
					// 不能让它继续显示成「本店铺在该时间段内没有同步记录」，那是把故障当事实。
					this.trendUnavailable = true;
					this.trendBuckets = [];
					this.mineDaily = null;
					console.warn('[同步状态] 同步数量接口返回业务错误:', res.code, res.message);
				}
			} catch (e) {
				console.error('[同步状态] 加载同步数量历史失败:', e);
				// 网络失败/超时同样标成不可用，避免趋势区显示成「没有同步记录」
				this.trendUnavailable = true;
			} finally {
				this.trendLoading = false;
			}
		},
		clearSearchTimer() {
			if (this.searchTimer) {
				clearTimeout(this.searchTimer);
				this.searchTimer = null;
			}
		},
		scheduleKeywordSearch() {
			this.clearSearchTimer();
			this.searchTimer = setTimeout(() => {
				this.doReload();
			}, 450);
		},
		onKeywordSearch() {
			this.clearSearchTimer();
			this.doReload();
		},
		onKeywordChange() {
			this.scheduleKeywordSearch();
		},
		onKeywordClear() {
			this.keyword = '';
			this.clearSearchTimer();
			this.doReload();
		},
		onFilterChange(value) {
			if (this.activeFilter === value) return;
			this.activeFilter = value;
			this.doReload();
		},
		isSummaryActive(item) {
			return this.activeFilter === item.filter;
		},
		onSummaryTap(item) {
			if (this.activeFilter === item.filter) return;
			this.activeFilter = item.filter;
			this.doReload();
		},
		/** 重置分页并重新拉取列表 + 汇总 */
		doReload() {
			this.page = 1;
			this.hasMore = true;
			this.productList = [];
			// 重新加载前清掉上一次的失败标记，避免「上次失败」的提示压在本次结果上
			this.loadFailed = false;
			this.loadSummary();
			this.loadList(true);
		},
		/** 下拉刷新 */
		async onPullRefresh() {
			this.isRefreshing = true;
			this.page = 1;
			this.hasMore = true;
			this.loadFailed = false;
			try {
				await Promise.all([this.loadSummary(), this.loadList(true), this.loadTrend()]);
			} catch (e) {
				console.error('[同步状态] 刷新失败:', e);
			}
			this.isRefreshing = false;
		},
		/** 汇总接口 */
		async loadSummary() {
			try {
				const params = {};
				const kw = (this.keyword || '').trim();
				if (kw) params.keyword = kw;
				// 【2026-11-02 修复】必须带 resolveOnBusinessError：
				// utils/http.js 的 handleResponse 只在 code===200 时 resolve，
				// 其它业务码（如后端返回的 503「统计服务暂不可用」）会走 handleError 直接 reject，
				// 导致下面所有 res.code===503 的分支变成永远执行不到的死代码，
				// 失败最终被 catch 吞掉、页面显示成全 0 / 暂无同步记录。
				// 加上该选项后，HTTP 2xx + 业务码非 200 会原样 resolve，交给页面自己判断。
				const res = await this.$get('/user/vector-sync/products/summary', params, {
					showLoading: false,
					resolveOnBusinessError: true
				});
				if (res && res.code === 503) {
					// 统计源（ES/统计服务）不可用：后端已如实返回失败，
					// 这里给明确提示，而不是把概览画成一片 0。
					this.statsUnavailable = true;
					return;
				}
				if (res && res.code === 200 && res.data) {
					const d = res.data;
					this.statsUnavailable = false;
					this.summary = {
						totalProducts: Number(d.totalProducts) || 0,
						notSyncedCount: Number(d.notSyncedCount) || 0,
						pendingCount: Number(d.pendingCount) || 0,
						syncingCount: Number(d.syncingCount) || 0,
						successCount: Number(d.successCount) || 0,
						failedCount: Number(d.failedCount) || 0,
						// 甲方需求6：「自己的图片数量 / 已同步图片数量」。
						// 口径：owner_user_id = 当前登录账号的图片行（本系统一个账号=一个店铺，
						// 即本店铺口径），只含已进入 search_stat（搜图索引）的图片；后端直接取
						// /stats/users 已返回的字段，未新造口径。
						totalImages: Number(d.totalImages) || 0,
						successImages: Number(d.successImages) || 0,
						pendingImages: Number(d.pendingImages) || 0,
						failedImages: Number(d.failedImages) || 0
					};
				} else {
					// 非 200 且非 503 的业务错误（例如 400/500）：概览数字保持上一次的值不动，
					// 只记录日志。列表区由 loadList 统一负责给出「加载失败」提示，
					// 避免概览和列表各弹一个互相矛盾的提示。
					console.warn('[同步状态] 汇总接口返回业务错误:', res && res.code, res && res.message);
				}
			} catch (e) {
				// 网络失败 / 401 / 超时等：这里不覆盖列表的失败提示（由 loadList 统一处理），
				// 只记录日志，避免同一个页面出现两条不一致的错误文案。
				console.error('[同步状态] 加载汇总失败:', e);
			}
		},
		/** 列表接口 */
		async loadList(reset) {
			if (!reset) {
				if (this.fetching || !this.hasMore) return;
			}
			const epoch = ++this.reqSeq;
			this.fetching = true;
			if (reset) {
				this.firstLoading = true;
				this.loadingMore = false;
				// 重置加载时先清掉失败态：本次请求结束前页面显示「加载中...」，
				// 不能再残留上一次的「加载失败」。
				this.loadFailed = false;
			} else {
				this.loadingMore = true;
			}

			try {
				const params = {
					page: this.page,
					size: this.pageSize,
					sortType: 'lastSyncTimeDesc'
				};
				const kw = (this.keyword || '').trim();
				if (kw) params.keyword = kw;
				if (this.activeFilter) params.status = this.activeFilter;

				// 【2026-11-02 修复】同 loadSummary：不传 resolveOnBusinessError 时，
				// 后端业务码 503/500 会被 utils/http.js 的 handleError 直接 reject，
				// 下面的 503 分支永远进不来，最终被 catch 吞成「暂无同步记录」。
				const res = await this.$get('/user/vector-sync/products', params, {
					showLoading: false,
					resolveOnBusinessError: true
				});

				// 期间发生过新的重置请求，丢弃过期响应，避免旧筛选结果覆盖新列表
				if (epoch !== this.reqSeq) return;

				if (res && res.code === 503) {
					// 统计服务不可用：如实提示，不显示成"暂无同步记录"（那是另一种假象）
					this.statsUnavailable = true;
					this.loadFailed = false;
					if (reset) this.productList = [];
					return;
				}

				if (res && res.code === 200 && res.data) {
					const data = res.data || {};
					let items = data.items || [];
					if (!Array.isArray(items) && Array.isArray(data)) items = data;
					const formatted = (items || []).map(item => this.normalizeItem(item));

					this.statsUnavailable = false;
					this.loadFailed = false;
					if (this.page === 1) {
						this.productList = formatted;
					} else {
						this.productList = this.productList.concat(formatted);
					}
					this.totalCount = Number(data.total) || this.productList.length;
					this.hasMore = this.productList.length < this.totalCount;
				} else {
					// 拿到响应但不是成功码（400/401/500 等）：明确标记为「加载失败」，
					// 不能把「没查到」当成「没有数据」。401 由 http.js 统一跳登录，
					// 这里同样标记失败，避免页面停留在一个看似正常的空态上。
					// 只有「第一页/重置加载」失败才整块显示失败态；翻页失败时把页码回退，
					// 保留已经渲染出来的列表，用户再上拉可以重试同一页。
					if (this.page === 1) {
						this.loadFailed = true;
					} else {
						this.page = Math.max(1, this.page - 1);
					}
					console.warn('[同步状态] 列表接口返回业务错误:', res && res.code, res && res.message);
				}
			} catch (e) {
				if (epoch === this.reqSeq) {
					console.error('[同步状态] 加载列表失败:', e);
					// catch 到的是 http.js 抛出的 { code, message }（网络失败 code=-1，
					// 业务/HTTP 失败 code=4xx/5xx）。503 仍然按「统计服务不可用」提示，
					// 其余一律按「加载失败」提示，绝不再静默显示成「暂无同步记录」。
					if (e && Number(e.code) === 503) {
						this.statsUnavailable = true;
						this.loadFailed = false;
					} else if (this.page === 1) {
						this.loadFailed = true;
					} else {
						// 翻页失败：回退页码，保留已加载内容，避免列表被清空
						this.page = Math.max(1, this.page - 1);
					}
				}
			} finally {
				if (epoch === this.reqSeq) {
					this.fetching = false;
					this.loadingMore = false;
					this.firstLoading = false;
				}
			}
		},
		/** 触底加载 */
		loadMore() {
			if (this.fetching || this.loadingMore || this.firstLoading || !this.hasMore) return;
			this.page += 1;
			this.loadList(false);
		},
		/** 列表字段归一化 */
		normalizeItem(raw) {
			const item = raw || {};
			const failedCount = Number(item.failedCount) || 0;
			const syncingCount = Number(item.syncingCount) || 0;
			const pendingCount = Number(item.pendingCount) || 0;
			const syncedCount = Number(item.syncedCount) || 0;
			const imageTotalCount = Number(item.imageTotalCount) || 0;

			const syncStatus = String(item.syncStatus || '').toUpperCase();
			const productStatus = Number(item.status);
			const category = item.category ? String(item.category).trim() : '';

			const metaParts = [];
			if (category) metaParts.push(category);
			const statusText = PRODUCT_STATUS_TEXT[productStatus];
			if (statusText !== undefined) metaParts.push(statusText);

			const cover = normalizeImageUrl(item.cover, uploadUrl);

			return {
				productId: item.productId,
				productName: item.productName || '未命名商品',
				cover,
				// 甲方需求2：多图。后端 images[] 已是可直接访问的 URL 列表（最多 5 张，
				// 口径与批量分享一致：image_list → image_doc_ids → 封面兜底）；
				// 这里只把 URL 转成 ImageCardComponent 需要的 {fileUrl} 结构，
				// 样式与布局完全交给该共用组件，避免另写一套漂移。
				images: Array.isArray(item.images) ? item.images : [],
				imageCards: this.toImageCards(item.images, cover),
				category,
				status: productStatus,
				syncStatus,
				syncClass: syncStatus ? syncStatus.toLowerCase().replace(/_/g, '-') : 'unknown',
				syncStatusText: item.syncStatusText || SYNC_STATUS_TEXT[syncStatus] || '未知',
				imageTotalCount,
				syncedCount,
				failedCount,
				syncingCount,
				pendingCount,
				retryCount: Number(item.retryCount) || 0,
				lastSyncText: this.formatTime(item.lastSyncTime),
				lastAttemptText: this.formatTime(item.lastAttemptTime),
				createText: this.formatTime(item.createTime),
				lastFailReason: item.lastFailReason ? String(item.lastFailReason).trim() : '',
				metaText: metaParts.join(' · ')
			};
		},
		/**
		 * URL 列表 → 批量分享 ImageCardComponent 的入参结构（{fileUrl, fileType}）。
		 * 图片位为空时退回封面，保证卡片永远有内容可渲染；封面也没有才返回空数组。
		 */
		toImageCards(images, cover) {
			const urls = (Array.isArray(images) ? images : [])
				.map(url => normalizeImageUrl(url, uploadUrl))
				.filter(url => !!url);
			if (!urls.length && cover) urls.push(cover);
			return urls.map(url => ({ fileUrl: url, fileType: 'image' }));
		},
		/** 时间展示 */
		formatTime(value) {
			if (value === null || value === undefined || value === '') return '--';
			const raw = String(value).trim();
			if (!raw) return '--';
			if (/^\d{4}-\d{2}-\d{2}/.test(raw)) {
				return raw.length > 16 ? raw.slice(0, 16) : raw;
			}
			let date = null;
			if (/^\d+$/.test(raw)) {
				const num = Number(raw);
				date = new Date(num > 1e12 ? num : num * 1000);
			} else {
				date = new Date(raw);
			}
			if (!date || isNaN(date.getTime())) return raw;
			const pad = n => String(n).padStart(2, '0');
			return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
		},
		/** 打开详情弹层 */
		openDetail(item) {
			this.detailProduct = item;
			this.showDetail = true;
		}
	}
};
</script>

<style lang="scss" scoped>
.vector-sync-page {
	position: relative;
	background-color: #f5f6f8;
	height: 100vh;
	overflow: hidden;
}

.vs-scroll {
	height: 100vh;
	background-color: #f5f6f8;
	box-sizing: border-box;
}

/* 顶部内容间距 */
.summary-card {
	margin: 20rpx 24rpx 0;
	padding: 26rpx 24rpx 12rpx;
	background: #ffffff;
	border-radius: 16rpx;
	box-sizing: border-box;

	.summary-head {
		display: flex;
		align-items: center;
		justify-content: space-between;
		margin-bottom: 16rpx;

		.summary-title {
			font-size: 30rpx;
			font-weight: 600;
			color: #172033;
		}

		.summary-refresh {
			display: flex;
			align-items: center;
			gap: 6rpx;
			padding: 6rpx 16rpx;
			background: #f3f5f8;
			border-radius: 999rpx;

			.summary-refresh-text {
				font-size: 24rpx;
				color: #596273;
			}
		}
	}

	.summary-grid {
		display: flex;
		flex-wrap: wrap;

		.summary-cell {
			width: calc((100% - 20rpx) / 3);
			margin-right: 10rpx;
			margin-bottom: 10rpx;
			display: flex;
			flex-direction: column;
			align-items: center;
			padding: 14rpx 0;
			border-radius: 12rpx;
			box-sizing: border-box;

			&:nth-child(3n) {
				margin-right: 0;
			}

			.summary-value {
				font-size: 32rpx;
				font-weight: bold;
				line-height: 1.3;
				color: #172033;
			}

			.summary-label {
				margin-top: 4rpx;
				font-size: 22rpx;
				color: #7b8494;
			}

			&.stat-success .summary-value {
				color: #19be6b;
			}

			&.stat-failed .summary-value {
				color: #f56c6c;
			}

			&.stat-syncing .summary-value {
				color: #1989fa;
			}

			&.stat-pending .summary-value {
				color: #ff9900;
			}

			&.stat-notsynced .summary-value {
				color: #909399;
			}

			&.active {
				background: #eef4ff;
				border: 2rpx solid #3475f5;
			}
		}
	}
}

/* 搜索 */
.search-bar {
	margin-top: 20rpx;
	padding: 0 24rpx;

	::v-deep .u-search {
		background-color: #ffffff;
		border-radius: 16rpx;

		.u-content {
			background-color: #f3f5f8;
		}
	}
}

/* 状态筛选 */
.status-filter-bar {
	display: flex;
	flex-wrap: wrap;
	gap: 16rpx;
	margin: 20rpx 24rpx 0;
	padding: 20rpx 24rpx;
	background: #ffffff;
	border-radius: 16rpx;
	box-sizing: border-box;

	.status-filter-item {
		padding: 10rpx 24rpx;
		border-radius: 999rpx;
		font-size: 26rpx;
		color: #596273;
		background-color: #f3f5f8;

		&.active {
			background-color: #3475f5;
			color: #ffffff;
			font-weight: 500;
		}
	}
}

/* 列表区域 */
.list-area {
	padding: 20rpx 24rpx 0;
}

.state-box {
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 120rpx 0 80rpx;

	/* 甲方需求1：矢量空态图标（u-icon empty-data），只留间距，不再用会发虚的位图 */
	.empty-icon {
		margin-bottom: 24rpx;
		line-height: 0;
	}

	.state-text {
		font-size: 28rpx;
		color: #909399;
	}

	.state-tip {
		margin-top: 16rpx;
		font-size: 24rpx;
		color: #c0c4cc;
	}
}

.sync-list {
	.sync-item {
		display: flex;
		align-items: flex-start;
		background: #ffffff;
		border-radius: 16rpx;
		padding: 24rpx;
		margin-bottom: 20rpx;
		box-sizing: border-box;
		box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.04);

		/* 甲方需求2：一行商品改成「整行多图」布局（原来只有左侧一张 160rpx 封面）。
		   多图由共用的 ImageCardComponent 渲染，这里只负责行容器。 */
		.item-body {
			flex: 1;
			min-width: 0;
		}

		.item-main {
			flex: 1;
			min-width: 0;
		}

		.item-top {
			display: flex;
			align-items: center;
			justify-content: space-between;
			gap: 16rpx;

			.item-name {
				flex: 1;
				min-width: 0;
				font-size: 28rpx;
				font-weight: 500;
				color: #172033;
				overflow: hidden;
				text-overflow: ellipsis;
				white-space: nowrap;
			}
		}

		.sync-tag {
			flex-shrink: 0;
			padding: 6rpx 14rpx;
			border-radius: 999rpx;
			font-size: 22rpx;
			line-height: 1.3;

			&.sync-tag-not-synced {
				background-color: #f3f4f6;
				color: #909399;
			}

			&.sync-tag-pending {
				background-color: #fff7e6;
				color: #ff9900;
			}

			&.sync-tag-syncing {
				background-color: #e8f3ff;
				color: #1989fa;
			}

			&.sync-tag-success {
				background-color: #e8f5e9;
				color: #19be6b;
			}

			&.sync-tag-failed {
				background-color: #fef0f0;
				color: #f56c6c;
			}

			&.sync-tag-unknown {
				background-color: #f3f4f6;
				color: #909399;
			}
		}

		.item-meta {
			display: block;
			margin-top: 10rpx;
			font-size: 22rpx;
			color: #98a2b3;
			overflow: hidden;
			text-overflow: ellipsis;
			white-space: nowrap;
		}

		.item-progress {
			display: flex;
			align-items: center;
			flex-wrap: wrap;
			gap: 4rpx;
			margin-top: 12rpx;
			font-size: 24rpx;

			.pg {
				color: #596273;

				&.pg-ok {
					color: #19be6b;
				}

				&.pg-bad {
					color: #909399;

					&.strong {
						color: #f56c6c;
						font-weight: 500;
					}
				}

				&.pg-total {
					color: #596273;
					font-weight: 500;
				}

				&.pg-run {
					color: #1989fa;
					background-color: #e8f3ff;
					padding: 0 10rpx;
					border-radius: 8rpx;
				}

				&.pg-wait {
					color: #ff9900;
					background-color: #fff7e6;
					padding: 0 10rpx;
					border-radius: 8rpx;
				}
			}

			.pg-sep {
				color: #d0d5dd;
				margin: 0 4rpx;
			}
		}

		.item-footer {
			margin-top: 14rpx;

			.item-time {
				display: block;
				font-size: 22rpx;
				color: #98a2b3;
			}

			.item-fail {
				display: flex;
				align-items: center;
				gap: 8rpx;
				margin-top: 10rpx;
				padding: 10rpx 14rpx;
				background-color: #fef6f6;
				border-radius: 10rpx;

				.fail-dot {
					width: 10rpx;
					height: 10rpx;
					border-radius: 50%;
					background-color: #f56c6c;
					flex-shrink: 0;
				}

				.fail-text {
					flex: 1;
					min-width: 0;
					font-size: 22rpx;
					color: #f56c6c;
					overflow: hidden;
					text-overflow: ellipsis;
					white-space: nowrap;
				}
			}
		}
	}
}

/* 加载更多 */
.load-more {
	text-align: center;
	padding: 24rpx 0;
	font-size: 24rpx;
	color: #909399;

	&.no-more {
		color: #c0c4cc;
	}
}

/* 甲方需求6：图片维度指标（自己的图片数量 / 已同步图片数量）
   配色沿用本页既有语义色：#19be6b=成功、#172033=主数字、#98a2b3=说明文案 */
.image-metrics {
	display: flex;
	margin-top: 8rpx;
	padding-top: 18rpx;
	border-top: 1rpx solid #f0f1f3;

	.image-metric {
		flex: 1;
		display: flex;
		flex-direction: column;
		align-items: center;

		.image-metric-label {
			font-size: 22rpx;
			color: #7b8494;
		}

		.image-metric-value {
			margin-top: 6rpx;
			font-size: 36rpx;
			font-weight: bold;
			line-height: 1.2;
			color: #172033;
		}

		&.ok .image-metric-value {
			color: #19be6b;
		}
	}
}

.image-metrics-hint {
	margin-top: 10rpx;
	font-size: 20rpx;
	line-height: 1.5;
	color: #98a2b3;
}

/* 甲方需求5：同步数量（每小时 / 每天） */
.trend-card {
	margin: 20rpx 24rpx 0;
	padding: 26rpx 24rpx 18rpx;
	background: #ffffff;
	border-radius: 16rpx;
	box-sizing: border-box;

	.trend-head {
		display: flex;
		align-items: center;
		justify-content: space-between;
		margin-bottom: 12rpx;

		.trend-title {
			font-size: 30rpx;
			font-weight: 600;
			color: #172033;
		}

		.trend-switch {
			display: flex;
			padding: 4rpx;
			background: #f3f5f8;
			border-radius: 999rpx;

			.trend-switch-item {
				padding: 8rpx 22rpx;
				border-radius: 999rpx;
				font-size: 24rpx;
				color: #596273;

				&.active {
					background-color: #3475f5;
					color: #ffffff;
					font-weight: 500;
				}
			}
		}
	}

	.trend-empty {
		padding: 40rpx 0;
		text-align: center;
		font-size: 24rpx;
		color: #909399;
	}

	/* 自己的按天同步数量（今日 / 近7天 / 近30天） */
	.mine-daily {
		display: flex;
		margin-bottom: 14rpx;
		padding: 12rpx 0;
		background-color: #f7f9fc;
		border-radius: 12rpx;

		.mine-daily-item {
			flex: 1;
			display: flex;
			flex-direction: column;
			align-items: center;

			.mine-daily-label {
				font-size: 22rpx;
				color: #7b8494;
			}

			.mine-daily-value {
				margin-top: 6rpx;
				font-size: 30rpx;
				font-weight: bold;
				line-height: 1.2;
				color: #3475f5;
			}
		}
	}

	.mine-daily-hint {
		margin-bottom: 12rpx;
		font-size: 20rpx;
		line-height: 1.5;
		color: #98a2b3;
	}

	.trend-list {
		.trend-row {
			display: flex;
			align-items: center;
			flex-wrap: wrap;
			gap: 10rpx;
			padding: 10rpx 0;

			.trend-label {
				width: 150rpx;
				flex-shrink: 0;
				font-size: 22rpx;
				color: #7b8494;
			}

			.trend-bar-wrap {
				flex: 1;
				min-width: 120rpx;
				height: 14rpx;
				background-color: #f3f5f8;
				border-radius: 999rpx;
				overflow: hidden;

				.trend-bar {
					height: 100%;
					background-color: #3475f5;
					border-radius: 999rpx;
				}
			}

			.trend-counts {
				width: 100%;
				display: flex;
				flex-wrap: wrap;
				gap: 16rpx;
				padding-left: 150rpx;
				box-sizing: border-box;

				.trend-value {
					font-size: 22rpx;
					color: #596273;

					&.ok {
						color: #19be6b;
					}

					&.bad {
						color: #f56c6c;
					}
				}
			}
		}
	}

	.trend-tip {
		margin-top: 10rpx;
		font-size: 20rpx;
		line-height: 1.5;
		color: #98a2b3;
	}
}

.bottom-safe-area {
	height: calc(40rpx + env(safe-area-inset-bottom));
}

/* 详情弹层 */
.detail-modal {
	width: 100%;
	max-height: 80vh;
	background-color: #ffffff;
	border-radius: 20rpx 20rpx 0 0;
	box-sizing: border-box;
	overflow: hidden;
	display: flex;
	flex-direction: column;

	.modal-header {
		flex-shrink: 0;
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 28rpx 30rpx;
		border-bottom: 1rpx solid #f0f1f3;

		.modal-title {
			font-size: 32rpx;
			font-weight: 600;
			color: #172033;
		}
	}

	.modal-content {
		flex: 1;
		max-height: 62vh;
		padding: 24rpx 30rpx 30rpx;
		box-sizing: border-box;

		.detail-summary {
			display: flex;
			align-items: center;
			padding: 20rpx;
			background-color: #f7f9fc;
			border-radius: 12rpx;

			.detail-cover {
				width: 140rpx;
				height: 140rpx;
				border-radius: 10rpx;
				flex-shrink: 0;
				background-color: #eef1f5;
			}

			.detail-summary-info {
				flex: 1;
				min-width: 0;
				margin-left: 20rpx;
				display: flex;
				flex-direction: column;
				align-items: flex-start;

				.detail-name {
					font-size: 30rpx;
					font-weight: 600;
					color: #172033;
					display: -webkit-box;
					-webkit-box-orient: vertical;
					-webkit-line-clamp: 2;
					overflow: hidden;
					margin-bottom: 8rpx;
				}

				.detail-meta {
					font-size: 24rpx;
					color: #98a2b3;
					margin-bottom: 12rpx;
				}
			}
		}

		.detail-section {
			margin-top: 30rpx;

			.section-title {
				display: block;
				font-size: 28rpx;
				font-weight: 600;
				color: #172033;
				margin-bottom: 16rpx;
			}

			.detail-progress {
				display: flex;
				flex-wrap: wrap;
				background-color: #f7f9fc;
				border-radius: 12rpx;
				padding: 8rpx 0;

				.progress-cell {
					width: 33.33%;
					display: flex;
					flex-direction: column;
					align-items: center;
					padding: 18rpx 0;

					.progress-value {
						font-size: 30rpx;
						font-weight: bold;
						color: #172033;
					}

					.progress-label {
						margin-top: 6rpx;
						font-size: 22rpx;
						color: #98a2b3;
					}

					&.ok .progress-value {
						color: #19be6b;
					}

					&.bad .progress-value {
						color: #f56c6c;
					}

					&.run .progress-value {
						color: #1989fa;
					}

					&.wait .progress-value {
						color: #ff9900;
					}

					&.retry .progress-value {
						color: #909399;
					}
				}
			}

			.detail-list {
				background-color: #f7f9fc;
				border-radius: 12rpx;
				padding: 6rpx 20rpx;

				.detail-item {
					display: flex;
					align-items: center;
					justify-content: space-between;
					gap: 20rpx;
					padding: 18rpx 0;
					border-bottom: 1rpx solid #eef1f5;

					&:last-child {
						border-bottom: none;
					}

					.detail-label {
						flex-shrink: 0;
						font-size: 25rpx;
						color: #7b8494;
					}

					.detail-value {
						flex: 1;
						text-align: right;
						font-size: 25rpx;
						color: #344054;
						word-break: break-all;
					}
				}
			}

			.fail-reason-box {
				padding: 20rpx;
				background-color: #fef6f6;
				border-radius: 12rpx;

				.fail-reason-text {
					font-size: 25rpx;
					line-height: 1.6;
					color: #d64545;
					word-break: break-all;
				}
			}
		}
	}

	.modal-safe-area {
		flex-shrink: 0;
		height: env(safe-area-inset-bottom);
	}
}

/* APP 下拉刷新指示器（与全局风格一致） */
.app-refresh-indicator {
	display: flex;
	justify-content: center;
	align-items: center;
	gap: 12rpx;
	padding: 20rpx 0 10rpx;

	.app-refresh-dot {
		width: 12rpx;
		height: 12rpx;
		border-radius: 50%;
		background-color: #3475f5;
		animation: appRefreshBounce 1s ease-in-out infinite;

		&:nth-child(2) {
			animation-delay: 0.2s;
		}

		&:nth-child(3) {
			animation-delay: 0.4s;
		}
	}
}

@keyframes appRefreshBounce {
	0%,
	100% {
		transform: translateY(0);
		opacity: 0.5;
	}

	50% {
		transform: translateY(-10rpx);
		opacity: 1;
	}
}
</style>
