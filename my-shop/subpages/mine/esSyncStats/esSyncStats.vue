<template>
	<view class="es-sync-page">
		<scroll-view
			scroll-y
			class="es-scroll"
			:refresher-enabled="_refresherEnabled"
			<!-- #ifdef APP-PLUS -->
			:refresher-default-style="_appRefreshStyle"
			<!-- #endif -->
			:refresher-triggered="isRefreshing"
			:lower-threshold="400"
			@refresherrefresh="onPullRefresh"
			@scrolltolower="loadMore">
			<!-- #ifdef APP-PLUS -->
			<view v-if="isRefreshing" class="app-refresh-indicator">
				<view class="app-refresh-dot"></view>
				<view class="app-refresh-dot"></view>
				<view class="app-refresh-dot"></view>
			</view>
			<!-- #endif -->

			<!-- 聚合统计概览 -->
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
						:class="['stat-' + item.type, { active: item.active }]"
						@click="onSummaryTap(item)">
						<text class="summary-value">{{ displayValue(item) }}</text>
						<text class="summary-label">{{ item.label }}</text>
					</view>
				</view>
				<view class="summary-tip" :class="{ warn: !esAvailable }">
					<text>{{ summaryTip }}</text>
				</view>
			</view>

			<!-- 列表切换 -->
			<view class="tab-bar">
				<view
					class="tab-item"
					v-for="(tab, index) in tabs"
					:key="index"
					:class="{ active: activeTab === tab.value }"
					@click="switchTab(tab.value)">
					<text>{{ tab.label }}</text>
				</view>
			</view>

			<!-- 搜索框 -->
			<view class="search-bar">
				<u-search
					v-model="keyword"
					:placeholder="searchPlaceholder"
					:show-action="false"
					:clearabled="true"
					:height="64"
					@search="onKeywordSearch"
					@custom="onKeywordSearch"
					@change="onKeywordChange"
					@clear="onKeywordClear">
				</u-search>
			</view>

			<!-- 筛选 -->
			<view class="status-filter-bar">
				<view
					class="status-filter-item"
					v-for="(opt, index) in filterOptions"
					:key="index"
					:class="{ active: activeFilterValue === opt.value }"
					@click="onFilterChange(opt.value)">
					<text>{{ opt.label }}</text>
				</view>
			</view>

			<!-- 商品列表 -->
			<view class="list-area" v-if="activeTab === 'product'">
				<!-- 下拉刷新保留列表（下拉动画即反馈）；首次/搜索/筛选/切 Tab 只给「加载中...」文案，
				     不再放 u-loading 转圈（客户要求去掉转圈动效） -->
				<view v-if="productFirstLoading && !keepListOnRefresh" class="state-box">
					<text class="state-text">加载中...</text>
				</view>

				<view v-else-if="productList.length === 0" class="empty-wrap">
					<!-- 合并口径：保留主分支 EmptyState 组件能力（描述文案 + 「刷新同步」按钮），
					     图标按本分支甲方需求1 换成矢量空态字形 empty-data（size=180 / color=#c9cdd4），
					     避免原 /static/empty-box.png 放大到 280rpx 发虚，与 vectorSync.vue 保持一致。 -->
					<EmptyState
						icon-type="empty-data"
						icon-size="180"
						icon-color="#c9cdd4"
						:text="emptyText"
						:description="productEmptyDescription"
						show-button
						button-text="刷新同步"
						button-type="primary"
						@action="onPullRefresh">
					</EmptyState>
				</view>

				<view v-else class="sync-list">
					<!-- key 用下标：小程序端事件传参按 key 的属性名回列表找行数据，
					     写成「属性名 || index」这类表达式会编译出查不到的属性名，导致行点击取不到商品 -->
					<view class="sync-item" v-for="(item, index) in productList" :key="index" @click="openProduct(item)">
						<view class="item-body">
							<view class="item-top">
								<!-- 商品名取后端 productName（描述优先），最多 3 行，超出省略号 -->
								<text class="item-name item-name-clamp3">{{ item.productName }}</text>
								<!-- 大分类/小分类标签：与「分类列表」tab 同一样式（level-tag） -->
								<view class="level-tag" v-if="item.categoryLevel" :class="'level-' + item.categoryLevel">
									<text>{{ item.categoryLevelText }}</text>
								</view>
							</view>
							<text class="item-meta">{{ item.metaText }}</text>
							<!-- 多图展示，与 vectorSync.vue 复用同一套 ImageCardComponent
							     （最多 5 张、第 5 张出 +N 遮罩，尺寸/圆角/间距由该组件决定） -->
							<ImageCardComponent
								v-if="item.imageCards.length"
								:dataList="item.imageCards"
							></ImageCardComponent>
							<!-- 商品无图：占位块与单张图卡同尺寸（118rpx / 8rpx 圆角 / #f5f5f5 底），中间放矢量图标 -->
							<view v-else class="item-image-placeholder">
								<u-icon name="photo" color="#cfcfcf" size="56"></u-icon>
							</view>
							<view class="item-footer">
								<text class="item-time">最后更新：{{ item.updateText }}</text>
								<!-- 同步状态移到右下角，避免与大/小分类标签在右上角位置冲突 -->
								<view class="sync-tag" :class="'sync-tag-' + item.syncClass">
									<text>{{ item.syncStatusText }}</text>
								</view>
							</view>
						</view>
					</view>

					<view class="load-more" v-if="productHasMore">
						<text>{{ productLoadingMore ? '加载中...' : '上拉加载更多' }}</text>
					</view>
					<view class="load-more no-more" v-else>
						<!-- 扫描被截断时说明「已到扫描范围末尾」而不是「没有更多了」，避免误导 -->
						<text>{{ productTruncated ? ('已扫描 ' + productScanned + ' 件商品，结果可能不完整') : '没有更多了' }}</text>
					</view>
				</view>
			</view>

			<!-- 分类列表 -->
			<view class="list-area" v-else>
				<!-- 同商品列表：只保留「加载中...」文案，去掉转圈 -->
				<view v-if="categoryFirstLoading && !keepListOnRefresh" class="state-box">
					<text class="state-text">加载中...</text>
				</view>

				<view v-else-if="categoryList.length === 0" class="empty-wrap">
					<!-- 合并口径：同上，保留主分支 EmptyState + 「刷新同步」按钮，图标为矢量 empty-data -->
					<EmptyState
						icon-type="empty-data"
						icon-size="180"
						icon-color="#c9cdd4"
						:text="emptyText"
						description="分类数据同步中，下拉可刷新"
						show-button
						button-text="刷新同步"
						button-type="primary"
						@action="onPullRefresh">
					</EmptyState>
				</view>

				<view v-else class="sync-list">
					<view class="sync-item category-item" v-for="(item, index) in categoryList" :key="item.categoryId || index">
						<image v-if="item.categoryIcon" class="category-thumb" :src="item.categoryIcon" mode="aspectFill"></image>
						<!-- 分类无图标：占位块与有图分类同尺寸（88rpx / 12rpx 圆角 / #f5f5f5 底） -->
						<view v-else class="category-thumb category-thumb-placeholder">
							<u-icon name="photo" color="#cfcfcf" size="42"></u-icon>
						</view>
						<view class="item-main">
							<view class="item-top">
								<text class="item-name">{{ item.displayName }}</text>
								<view class="level-tag" :class="'level-' + item.level">
									<text>{{ item.levelText }}</text>
								</view>
							</view>
							<text class="item-meta" v-if="item.isLevel1">含其下 {{ item.childCount }} 个小分类</text>
							<!-- 小分类无此行文案：同高占位，保证与大分类行高一致 -->
							<view class="item-meta item-meta-holder" v-else></view>
							<!-- 分类自身同步状态：左下最后更新、右下状态标签 -->
							<view class="item-footer">
								<text class="item-time">最后更新：{{ item.updateText }}</text>
								<view class="sync-tag" :class="'sync-tag-' + item.syncClass">
									<text>{{ item.syncStatusText }}</text>
								</view>
							</view>
						</view>
					</view>

					<view class="load-more" v-if="categoryHasMore">
						<text>{{ categoryLoadingMore ? '加载中...' : '上拉加载更多' }}</text>
					</view>
					<view class="load-more no-more" v-else>
						<text>没有更多了</text>
					</view>
				</view>
			</view>

			<view class="bottom-safe-area"></view>
		</scroll-view>

		<!-- 商品同步详情弹层 -->
		<u-popup v-model="showDetail" mode="bottom" border-radius="20">
			<view class="detail-modal" v-if="detailProduct">
				<view class="modal-header">
					<text class="modal-title">商品同步详情</text>
					<u-icon name="close" size="26" color="#666" @click="showDetail = false"></u-icon>
				</view>
				<scroll-view scroll-y class="modal-content">
					<view class="detail-summary">
						<!-- 主图是视频：深色底 + 抽帧封面 + 播放角标（只展示封面、不播放）；
						     封面取不到/加载失败时保留深色底，不退回浅色占位白图 -->
						<view v-if="detailProduct.coverFileType === 'video'" class="detail-cover detail-cover-video">
							<image
								v-if="detailProduct.cover && !coverFailed"
								class="video-poster"
								:src="detailProduct.cover"
								mode="aspectFill"
								:fade-show="false"
								@error="coverFailed = true"></image>
							<view class="play-btn"></view>
						</view>
						<!-- 无封面：占位块与列表里的占位样式一致（#f5f5f5 底 + 矢量图标） -->
						<image
							v-else-if="detailProduct.cover && !coverFailed"
							class="detail-cover"
							:src="detailProduct.cover"
							mode="aspectFill"
							@error="coverFailed = true"></image>
						<view v-else class="detail-cover detail-cover-placeholder">
							<u-icon name="photo" color="#cfcfcf" size="64"></u-icon>
						</view>
						<view class="detail-summary-info">
							<text class="detail-name">{{ detailProduct.productName }}</text>
							<text class="detail-meta">{{ detailProduct.metaText }}</text>
							<view class="sync-tag" :class="'sync-tag-' + detailProduct.syncClass">
								<text>{{ detailProduct.syncStatusText }}</text>
							</view>
						</view>
					</view>

					<!-- 详情里复用同一套多图组件（>1 张才展示，单图保持原封面样式）；
					     与列表同一份数据、同一套封面逻辑（<image> + 默认封面回退） -->
					<ImageCardComponent
						v-if="detailProduct.imageCards && detailProduct.imageCards.length > 1"
						:dataList="detailProduct.imageCards"
					></ImageCardComponent>

					<view class="detail-section">
						<text class="section-title">同步信息</text>
						<view class="detail-list">
							<view class="detail-item">
								<text class="detail-label">商品ID</text>
								<text class="detail-value">{{ detailProduct.productId }}</text>
							</view>
							<view class="detail-item">
								<text class="detail-label">所属分类</text>
								<text class="detail-value">{{ detailProduct.categoryName }}</text>
							</view>
							<view class="detail-item">
								<text class="detail-label">商品状态</text>
								<text class="detail-value">{{ detailProduct.productStatusLabel }}</text>
							</view>
							<view class="detail-item">
								<text class="detail-label">ES 同步状态</text>
								<text class="detail-value">{{ detailProduct.syncStatusText }}</text>
							</view>
							<view class="detail-item">
								<text class="detail-label">最后更新时间</text>
								<text class="detail-value">{{ detailProduct.updateText }}</text>
							</view>
						</view>
					</view>
				</scroll-view>
			</view>
			<view class="modal-safe-area"></view>
		</u-popup>
	</view>
</template>

<script>
import { getListThumbUrl, getMediaType, getVideoPosterUrl } from '@/utils/imageUrl.js';
import { uploadUrl } from '@/utils/BaseUrl';
import EmptyState from '@/subpages/mine/components/EmptyState/EmptyState.vue';
// 多图展示组件：与「批量分享」页同款实现。小程序分包之间不能互相引用自定义组件，
// 故在本分包（subpages/mine）内维护一份契约一致的副本，避免跨包引用导致图片不显示。
import ImageCardComponent from '@/subpages/mine/components/ImageCardComponent.vue';

const SYNC_STATUS_TEXT = {
	success: '已同步',
	pending: '未同步',
	failed: '同步失败'
};

const PRODUCT_STATUS_TEXT = {
	0: '草稿',
	1: '已上架',
	2: '已下架'
};

const TAB_PRODUCT = 'product';
const TAB_CATEGORY = 'category';

export default {
	components: {
		EmptyState,
		ImageCardComponent
	},
	data() {
		return {
			// 概览
			esAvailable: true,
			summary: {
				total: 0,
				synced: 0,
				pending: 0,
				failed: 0,
				level1Categories: 0,
				level2Categories: 0,
				// 失败数在后端受 FAILED_ID_LIMIT 上限约束：触顶时 failed 会偏低，
				// 必须显示「≥上限」而不是静默少算（与管理端同一口径）
				failedTruncated: false,
				failedLimit: 0
			},
			// 列表切换
			activeTab: TAB_PRODUCT,
			tabs: [
				{ label: '商品列表', value: TAB_PRODUCT },
				{ label: '分类列表', value: TAB_CATEGORY }
			],
			// 商品维度
			productKeyword: '',
			productFilter: '',
			productFilterOptions: [
				{ label: '全部', value: '' },
				{ label: '已同步', value: 'synced' },
				{ label: '未同步', value: 'pending' },
				{ label: '同步失败', value: 'failed' }
			],
			productList: [],
			productTotal: 0,
			productPage: 1,
			productPageSize: 20,
			productHasMore: true,
			productFetching: false,
			productLoadingMore: false,
			productFirstLoading: true,
			// 同步状态筛选是「扫描窗口内验证」而非全量统计：截断时结果可能不完整，
			// 由后端 truncated / scanned 如实告知，前端不得把 0 条当成「真的没有」
			productTruncated: false,
			productScanned: 0,
			// 分类维度
			categoryKeyword: '',
			categoryLevel: null,
			categoryFilterOptions: [
				{ label: '全部', value: null },
				{ label: '大分类', value: 1 },
				{ label: '小分类', value: 2 }
			],
			categoryList: [],
			categoryTotal: 0,
			categoryPage: 1,
			categoryPageSize: 20,
			categoryHasMore: true,
			categoryFetching: false,
			categoryLoadingMore: false,
			categoryFirstLoading: true,
			// 分类索引：开关是否开启、状态是否可信（不可信时状态标签显示 --）
			categoryEsEnabled: true,
			categoryEsAvailable: true,
			// 公共
			searchTimer: null,
			isRefreshing: false,
			// 下拉刷新期间保留列表（下拉动画即是反馈）；搜索/筛选改条件时置 false，需要 loading
			keepListOnRefresh: false,
			// 两个列表各自维护请求序号：共用一个会导致「另开一个 Tab 的请求」把在途响应判为过期，
			// 而 finally 里的 loading 标记又被跳过，页面会一直卡在「加载中」
			productReqSeq: 0,
			categoryReqSeq: 0,
			// 详情弹层
			showDetail: false,
			detailProduct: null,
			// 详情封面加载失败（本地未抽帧/远程失效）：置 true 后改显占位块，不留裂图
			coverFailed: false
			};
	},
	computed: {
		/** 搜索关键词按 Tab 分别维护，避免「商品名」与「分类名」互相污染 */
		keyword: {
			get() {
				return this.activeTab === TAB_CATEGORY ? this.categoryKeyword : this.productKeyword;
			},
			set(value) {
				if (this.activeTab === TAB_CATEGORY) {
					this.categoryKeyword = value;
				} else {
					this.productKeyword = value;
				}
			}
		},
		searchPlaceholder() {
			return this.activeTab === TAB_CATEGORY ? '搜索分类名称' : '商品名/描述/货号';
		},
		filterOptions() {
			return this.activeTab === TAB_CATEGORY ? this.categoryFilterOptions : this.productFilterOptions;
		},
		activeFilterValue() {
			return this.activeTab === TAB_CATEGORY ? this.categoryLevel : this.productFilter;
		},
		summaryTip() {
			if (!this.esAvailable) {
				return 'ES 同步服务暂不可用，已同步 / 未同步等数字暂无法获取';
			}
			// 分类索引不可信（开关未开 / 查询失败）：行内显示 --，这里说明原因
			if (this.activeTab === TAB_CATEGORY && !this.categoryEsAvailable) {
				return this.categoryEsEnabled
					? '分类索引查询失败，分类同步状态暂无法获取'
					: '分类索引开关未开启（管理端「系统设置 → ES采集配置」），分类同步状态暂无法获取';
			}
			const s = this.summary || {};
			// 失败数触顶时数字只代表「至少这么多」，必须写清楚，否则会被当成精确值
			if (s.failedTruncated && Number(s.failedLimit) > 0) {
				return `统计口径：商品总数 = 已同步 + 未同步 + 同步失败；同步失败已达统计上限 ${s.failedLimit}，实际更多`;
			}
			return '统计口径：商品总数 = 已同步 + 未同步 + 同步失败';
		},
		summaryCells() {
			const s = this.summary || {};
			const cells = [
				{ type: 'total', label: '商品总数', value: s.total || 0, stable: true, tab: TAB_PRODUCT, filter: '' },
				{ type: 'success', label: '已同步', value: s.synced || 0, tab: TAB_PRODUCT, filter: 'synced' },
				{ type: 'pending', label: '未同步', value: s.pending || 0, tab: TAB_PRODUCT, filter: 'pending' },
				{ type: 'failed', label: '同步失败', value: s.failed || 0, tab: TAB_PRODUCT, filter: 'failed',
					failedTruncated: s.failedTruncated === true, failedLimit: Number(s.failedLimit) || 0 },
				{ type: 'level1', label: '大分类', value: s.level1Categories || 0, stable: true, tab: TAB_CATEGORY, level: 1 },
				{ type: 'level2', label: '小分类', value: s.level2Categories || 0, stable: true, tab: TAB_CATEGORY, level: 2 }
			];
			return cells.map(item => ({
				...item,
				// 只有依赖 ES 的数字在 ES 不可用时显示 -
				esDependent: !item.stable && !this.esAvailable,
				active: item.tab === this.activeTab && (item.tab === TAB_CATEGORY
					? item.level === this.categoryLevel
					: item.filter === this.productFilter)
			}));
		},
		emptyText() {
			if (this.activeTab === TAB_CATEGORY) {
				if (this.categoryKeyword) return '未找到相关分类';
				if (this.categoryLevel) {
					const opt = this.categoryFilterOptions.find(o => o.value === this.categoryLevel);
					return `暂无${(opt && opt.label) || ''}`;
				}
				return '暂无分类';
			}
			if (this.productKeyword) return '未找到相关商品';
			if (this.productFilter) {
				const opt = this.productFilterOptions.find(o => o.value === this.productFilter);
				return `暂无${(opt && opt.label) || ''}的商品`;
			}
			return '暂无商品';
		},
		/** 商品列表空态描述：筛选被截断（truncated）时空列表只代表「窗口内没找到」，
		 *  不能写成「暂无未同步的商品」，否则与概览卡片的未同步数字直接矛盾。 */
		productEmptyDescription() {
			if (this.activeTab === TAB_PRODUCT && this.productFilter && this.productTruncated) {
				return `商品数量较大，已扫描 ${this.productScanned} 件商品未找到符合条件记录，可用关键词缩小范围`;
			}
			if (!this.keyword && !this.productFilter) return '下拉可刷新同步状态，或点击按钮手动同步';
			return '';
		}
	},
	async onLoad() {
		// 首屏不再调用 uni.showLoading（客户要求去掉「进页面时转圈的动效」：
		// 那个深色圆角卡片 + 转圈 + 遮罩会整页挡住一会儿）。
		// 加载反馈改由列表区「加载中...」文案承担；概览与首个列表并行拉取，
		// 两个接口内部各自 catch，不会互相阻塞，也就不需要再兜底关 loading。
		await Promise.all([this.loadSummary(), this.loadProducts(true)]);
	},
	onUnload() {
		this.clearSearchTimer();
	},
	methods: {
		/** ES 不可用时，依赖 ES 的数字显示 - 而不是 0（0 会被误读成「真的是 0」）；
		 *  失败数触到后端取数上限时显示「≥上限」，避免把「少算了」显示成精确值 */
		formatThousands(num) {
			return String(num).replace(/\B(?=(\d{3})+(?!\d))/g, ',');
		},
		displayValue(item) {
			if (item.esDependent) return '-';
			if (item.failedTruncated && item.failedLimit > 0) return '≥' + this.formatThousands(item.failedLimit);
			return this.formatThousands(item.value);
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
				this.reloadActive();
			}, 450);
		},
		onKeywordSearch() {
			this.clearSearchTimer();
			this.reloadActive();
		},
		onKeywordChange() {
			this.scheduleKeywordSearch();
		},
		onKeywordClear() {
			this.keyword = '';
			this.clearSearchTimer();
			this.reloadActive();
		},
		onFilterChange(value) {
			if (this.activeFilterValue === value) return;
			if (this.activeTab === TAB_CATEGORY) {
				this.categoryLevel = value;
			} else {
				this.productFilter = value;
			}
			this.reloadActive();
		},
		/** 点击概览卡片：切到对应 Tab 并带上筛选条件 */
		onSummaryTap(item) {
			if (item.tab === TAB_CATEGORY) {
				if (this.activeTab === TAB_CATEGORY && this.categoryLevel === item.level) return;
				this.activeTab = TAB_CATEGORY;
				this.categoryLevel = item.level;
				this.loadCategories(true);
				return;
			}
			if (this.activeTab === TAB_PRODUCT && this.productFilter === item.filter) return;
			this.activeTab = TAB_PRODUCT;
			this.productFilter = item.filter || '';
			this.loadProducts(true);
		},
		switchTab(tab) {
			if (this.activeTab === tab) return;
			this.activeTab = tab;
			this.closeProduct();
			if (tab === TAB_CATEGORY && !this.categoryList.length) {
				this.loadCategories(true);
			}
		},
		reloadActive() {
			return this.activeTab === TAB_CATEGORY
				? this.loadCategories(true)
				: this.loadProducts(true);
		},
		/** 下拉刷新：概览 + 当前 Tab 列表 */
		async onPullRefresh() {
			this.isRefreshing = true;
			this.keepListOnRefresh = true;
			try {
				await Promise.all([this.loadSummary(), this.reloadActive()]);
			} catch (e) {
				console.error('[ES同步统计] 刷新失败:', e);
			}
			this.isRefreshing = false;
			this.keepListOnRefresh = false;
		},
		/** 触底加载 */
		loadMore() {
			if (this.activeTab === TAB_CATEGORY) {
				if (this.categoryFetching || this.categoryLoadingMore || this.categoryFirstLoading || !this.categoryHasMore) return;
				this.categoryPage += 1;
				this.loadCategories(false);
				return;
			}
			if (this.productFetching || this.productLoadingMore || this.productFirstLoading || !this.productHasMore) return;
			this.productPage += 1;
			this.loadProducts(false);
		},
		/** 概览接口 */
		async loadSummary() {
			try {
				const res = await this.$get('/user/es-sync-stats/overview', {}, { showLoading: false });
				if (res && res.code === 200 && res.data) {
					const d = res.data;
					if (typeof d.esAvailable === 'boolean') this.esAvailable = d.esAvailable;
					this.summary = {
						total: Number(d.total) || 0,
						synced: Number(d.synced) || 0,
						pending: Number(d.pending) || 0,
						failed: Number(d.failed) || 0,
						level1Categories: Number(d.level1Categories) || 0,
						level2Categories: Number(d.level2Categories) || 0,
						// 失败数触顶标记（后端 FAILED_ID_LIMIT）：true 时卡片显示「≥failedLimit」
						failedTruncated: d.failedTruncated === true,
						failedLimit: Number(d.failedLimit) || 0
					};
				}
			} catch (e) {
				console.error('[ES同步统计] 加载概览失败:', e);
			}
		},
		/** 商品列表接口 */
		async loadProducts(reset) {
			if (!reset && (this.productFetching || !this.productHasMore)) return;
			const epoch = ++this.productReqSeq;
			this.productFetching = true;
			if (reset) {
				this.productPage = 1;
				this.productHasMore = true;
				this.productFirstLoading = true;
				this.productLoadingMore = false;
				// 重置时清掉上一轮的截断/扫描数，避免旧状态串到新筛选
				this.productTruncated = false;
				this.productScanned = 0;
			} else {
				this.productLoadingMore = true;
			}
			try {
				const params = { page: this.productPage, size: this.productPageSize };
				const kw = (this.productKeyword || '').trim();
				if (kw) params.keyword = kw;
				if (this.productFilter) params.syncStatus = this.productFilter;

				const res = await this.$get('/user/es-sync-stats/products', params, { showLoading: false });
				// 期间发生过新的重置请求，丢弃过期响应，避免旧筛选结果覆盖新列表
				if (epoch !== this.productReqSeq) return;
				if (res && res.code === 200 && res.data) {
					const data = res.data || {};
					if (typeof data.esAvailable === 'boolean') this.esAvailable = data.esAvailable;
					// 筛选态：后端会带上「扫描是否被截断 / 扫了多少件」，用于区分
					// 「确实没有未同步商品」与「只在窗口内没找到」
					if (typeof data.truncated === 'boolean') this.productTruncated = data.truncated;
					if (typeof data.scanned === 'number') this.productScanned = data.scanned;
					const items = Array.isArray(data.items) ? data.items
						: (Array.isArray(data.records) ? data.records : []);
					const formatted = items.map(item => this.normalizeProduct(item));
					if (this.productPage === 1) {
						this.productList = formatted;
					} else if (formatted.length) {
						this.productList.push(...formatted);
					}
					this.productTotal = Number(data.total) || this.productList.length;
					this.productHasMore = this.productList.length < this.productTotal;
				} else if (reset && res && res.message) {
					uni.showToast({ title: res.message, icon: 'none' });
				}
			} catch (e) {
				if (epoch === this.productReqSeq) {
					console.error('[ES同步统计] 加载商品列表失败:', e);
				}
			} finally {
				if (epoch === this.productReqSeq) {
					this.productFetching = false;
					this.productLoadingMore = false;
					this.productFirstLoading = false;
				}
			}
		},
		/** 分类列表接口 */
		async loadCategories(reset) {
			if (!reset && (this.categoryFetching || !this.categoryHasMore)) return;
			const epoch = ++this.categoryReqSeq;
			this.categoryFetching = true;
			if (reset) {
				this.categoryPage = 1;
				this.categoryHasMore = true;
				this.categoryFirstLoading = true;
				this.categoryLoadingMore = false;
			} else {
				this.categoryLoadingMore = true;
			}
			try {
				const params = { page: this.categoryPage, size: this.categoryPageSize };
				const kw = (this.categoryKeyword || '').trim();
				if (kw) params.keyword = kw;
				if (this.categoryLevel) params.level = this.categoryLevel;

				const res = await this.$get('/user/es-sync-stats/categories', params, { showLoading: false });
				if (epoch !== this.categoryReqSeq) return;
				if (res && res.code === 200 && res.data) {
					const data = res.data || {};
					if (typeof data.esAvailable === 'boolean') this.esAvailable = data.esAvailable;
					// 分类索引：开关与状态可信标记
					if (typeof data.categoryEsEnabled === 'boolean') this.categoryEsEnabled = data.categoryEsEnabled;
					if (typeof data.categoryEsAvailable === 'boolean') {
						this.categoryEsAvailable = data.categoryEsAvailable;
					}
					const items = Array.isArray(data.items) ? data.items
						: (Array.isArray(data.records) ? data.records : []);
					const formatted = items.map(item => this.normalizeCategory(item));
					if (this.categoryPage === 1) {
						this.categoryList = formatted;
					} else if (formatted.length) {
						this.categoryList.push(...formatted);
					}
					this.categoryTotal = Number(data.total) || this.categoryList.length;
					this.categoryHasMore = this.categoryList.length < this.categoryTotal;
				} else if (reset && res && res.message) {
					uni.showToast({ title: res.message, icon: 'none' });
				}
			} catch (e) {
				if (epoch === this.categoryReqSeq) {
					console.error('[ES同步统计] 加载分类列表失败:', e);
				}
			} finally {
				if (epoch === this.categoryReqSeq) {
					this.categoryFetching = false;
					this.categoryLoadingMore = false;
					this.categoryFirstLoading = false;
				}
			}
		},
		/** 商品字段归一化 */
		normalizeProduct(raw) {
			const item = raw || {};
			const syncStatus = String(item.syncStatus || '').toUpperCase();
			const productName = item.productName || item.productTitle;
			const category = item.categoryName ? String(item.categoryName).trim() : '';
			const productStatusText = PRODUCT_STATUS_TEXT[Number(item.productStatus)] || '';
			// ES 不可用时后端拿不到「是否已同步」，此时逐行状态未知：
			// 统一显示 -- ，避免整屏商品被标成「未同步」（与概览卡片的 - 保持一致）
			const esReady = this.esAvailable;

			const metaParts = [];
			if (category) metaParts.push(category);
			if (productStatusText) metaParts.push(productStatusText);

			// 多图卡片先算：封面（main_image）为空时（本地新建商品后端不写该列），
			// 详情弹层封面回退到多图首张，避免「列表有图、详情空白」
			const imageCards = this.toImageCards(item.images, item.mainImage);
			// 详情封面：主图是视频时用抽帧封面 + 视频样式（深色底 + 播放角标），
			// 抽帧取不到也不再退回浅色占位，避免视频封面显示成一张白图
			let cover = '';
			let coverFileType = 'image';
			if (item.mainImage) {
				if (getMediaType(item.mainImage, uploadUrl) === 'video') {
					coverFileType = 'video';
					const poster = getVideoPosterUrl(item.mainImage, uploadUrl);
					cover = poster ? getListThumbUrl(poster, uploadUrl, 360) : '';
				} else {
					cover = getListThumbUrl(item.mainImage, uploadUrl, 360);
				}
			}
			// 主图为空或视频抽帧不可用：优先回退多图里的首张图片，全是视频则保持视频样式
			if (!cover) {
				const firstImageCard = imageCards.find(card => card.fileType !== 'video' && !!card.fileUrl);
				if (firstImageCard) {
					cover = firstImageCard.fileUrl;
					coverFileType = 'image';
				} else if (imageCards.length) {
					const firstCard = imageCards[0];
					coverFileType = firstCard.fileType || 'image';
					cover = coverFileType === 'video' ? (firstCard.coverUrl || '') : firstCard.fileUrl;
				}
			}

			return {
				productId: item.productId,
				productName,
				cover,
				// 封面媒体类型：video 时模板按深色底 + 播放角标渲染（只展示封面，不播放）
				coverFileType,
				// 多图：后端 images[] 为可直接访问的 URL 列表时优先使用；
				// 只有主图时退回封面，保证多图卡片始终有内容可渲染
				images: Array.isArray(item.images) ? item.images : [],
				imageCards,
				categoryLevel: Number(item.categoryLevel) === 2 ? 2 : (Number(item.categoryLevel) === 1 ? 1 : 0),
				categoryLevelText: Number(item.categoryLevel) === 2 ? '小分类' : '大分类',
				categoryName: category || '未分类',
				productStatusLabel: productStatusText || '--',
				syncStatus,
				syncClass: esReady && syncStatus ? syncStatus.toLowerCase().replace(/_/g, '-') : 'unknown',
				// SYNC_STATUS_TEXT 的键是小写（success/pending/failed），而 syncStatus 已被
				// toUpperCase——必须转回小写查表，否则永远查不到而兜底成「未同步」
				// （已同步的商品也会被标成「未同步」，标签颜色却是对的）
				syncStatusText: esReady ? (SYNC_STATUS_TEXT[syncStatus.toLowerCase()] || '未同步') : '--',
				metaText: metaParts.length ? metaParts.join(' · ') : '未分类',
				updateText: this.formatTime(item.updateTime)
			};
			},
			/** URL 列表 → ImageCardComponent 入参（{fileUrl, fileType, coverUrl}）：图片为空时退回封面，
			* 封面也没有则返回空数组，由模板渲染占位块。图片统一转 360 缩略图；
			* 视频保留视频类型并携带抽帧封面，按原样式（深色底 + 播放角标）展示，不做播放。
			* 列表与详情共用同一份数据，保证两处展示一致。 */
			toImageCards(images, cover) {
			const urls = (Array.isArray(images) ? images : [])
				.map(url => getListThumbUrl(url, uploadUrl, 360))
				.filter(url => !!url);
			if (!urls.length && cover) urls.push(getListThumbUrl(cover, uploadUrl, 360));
			return urls
				.map(url => this.buildMediaCard(url))
				.filter(card => card && !!card.fileUrl);
			},
			/** 单条 URL → 图卡入参：图片走 360 缩略图；视频保留视频类型并带抽帧封面，
			 *  由 ImageCardComponent 按「深色底 + 封面 + 播放角标」展示（只展示封面、不播放） */
			buildMediaCard(url) {
				const thumbUrl = getListThumbUrl(url, uploadUrl, 360);
				if (getMediaType(url, uploadUrl) === 'video') {
					const poster = getVideoPosterUrl(url, uploadUrl);
					return {
						fileUrl: thumbUrl || url,
						fileType: 'video',
						coverUrl: poster ? getListThumbUrl(poster, uploadUrl, 360) : ''
					};
				}
				return { fileUrl: thumbUrl, fileType: 'image' };
			},
		/** 分类字段归一化 */
		normalizeCategory(raw) {
			const item = raw || {};
			const level = Number(item.level) === 2 ? 2 : 1;
			const name = item.categoryName ? String(item.categoryName).trim() : '未命名分类';
			const parentName = item.parentName ? String(item.parentName).trim() : '';
			// 分类是否已同步：true/false = ES 分类索引命中与否，null = 取不到（显示 --）
			const categorySynced = item.categorySynced === true ? true
				: (item.categorySynced === false ? false : null);
			return {
				categoryId: item.categoryId,
				categoryIcon: getListThumbUrl(item.categoryIcon, uploadUrl, 200),
				categoryName: name,
				level,
				isLevel1: level === 1,
				levelText: level === 1 ? '大分类' : '小分类',
				// 小分类展示为「大分类 / 小分类」，与管理端商品列表的分类展示保持一致
				displayName: level === 2 && parentName ? `${parentName} / ${name}` : name,
				childCount: Number(item.childCount) || 0,
				updateText: this.formatTime(item.updateTime),
				categorySynced,
				syncClass: categorySynced === true ? 'success'
					: (categorySynced === false ? 'pending' : 'unknown'),
				syncStatusText: categorySynced === true ? '已同步'
					: (categorySynced === false ? '未同步' : '--')
			};
		},
		/** 时间展示：后端 LocalDateTime 序列化为 ISO（2026-09-20T12:33:45），需把中间的 T 换成空格。 */
		formatTime(value) {
			if (value === null || value === undefined || value === '') return '--';
			const raw = String(value).trim();
			if (!raw) return '--';
			const normalized = raw.replace('T', ' ');
			const matched = normalized.match(/^(\d{4}-\d{2}-\d{2})(?: (\d{2}:\d{2}))?/);
			if (matched) {
				return matched[2] ? `${matched[1]} ${matched[2]}` : matched[1];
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
		/** 打开商品同步详情弹层 */
		openProduct(item) {
			if (!item) return;
			this.coverFailed = false;
			this.detailProduct = item;
			this.showDetail = true;
		},
		closeProduct() {
			this.showDetail = false;
			this.detailProduct = null;
		}
	}
};
</script>

<style lang="scss" scoped>
.es-sync-page {
	position: relative;
	background-color: #f5f6f8;
	height: 100vh;
	overflow: hidden;
}

.es-scroll {
	height: 100vh;
	background-color: #f5f6f8;
	box-sizing: border-box;
}

/* 概览卡片 */
.summary-card {
	margin: 20rpx 24rpx 0;
	padding: 26rpx 24rpx 18rpx;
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
			border: 2rpx solid transparent;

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

			&.stat-pending .summary-value {
				color: #ff9900;
			}

			&.stat-failed .summary-value {
				color: #f56c6c;
			}

			&.stat-level1 .summary-value,
			&.stat-level2 .summary-value {
				color: #3475f5;
			}

			&.active {
				background: #eef4ff;
				border: 2rpx solid #3475f5;
			}
		}
	}

	.summary-tip {
		margin-top: 6rpx;
		font-size: 22rpx;
		line-height: 1.5;
		color: #98a2b3;

		&.warn {
			color: #ff9900;
		}
	}
}

/* 列表切换 */
.tab-bar {
	display: flex;
	margin: 20rpx 24rpx 0;
	padding: 8rpx;
	background: #ffffff;
	border-radius: 16rpx;
	box-sizing: border-box;

	.tab-item {
		flex: 1;
		text-align: center;
		padding: 14rpx 0;
		border-radius: 12rpx;
		font-size: 28rpx;
		color: #596273;

		&.active {
			background: #3475f5;
			color: #ffffff;
			font-weight: 500;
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

/* 筛选 */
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

/* 列表 */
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
		margin-top: 20rpx;
		font-size: 28rpx;
		color: #909399;
	}
}

.empty-wrap {
	display: flex;
	align-items: center;
	justify-content: center;
	min-height: 52vh;
	padding: 20rpx 0;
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

		&.category-item {
			align-items: center;

			/* 小分类无 meta 文案，用同高占位对齐行高 */
			.item-meta {
				line-height: 32rpx;
			}

			.item-meta-holder {
				min-height: 32rpx;
			}
		}

		.category-thumb {
			width: 88rpx;
			height: 88rpx;
			border-radius: 12rpx;
			flex-shrink: 0;
			margin-right: 20rpx;
			background-color: #eef1f5;
		}

		/* 分类无图标的占位块：尺寸/圆角与有图分类一致 */
		.category-thumb-placeholder {
			display: flex;
			align-items: center;
			justify-content: center;
			background-color: #f5f5f5;
		}

		/* 商品行改为「整行多图」布局（原来只有左侧一张 160rpx 封面），
		   多图由共用的 ImageCardComponent 渲染，这里只负责行容器；
		   分类行（category-item）仍走 .item-main */
		.item-body {
			flex: 1;
			min-width: 0;
		}

		.item-main {
			flex: 1;
			min-width: 0;
		}

		/* 无图商品占位块：尺寸/圆角/间距与 ImageCardComponent 的单张图卡一致 */
		.item-image-placeholder {
			width: 118rpx;
			height: 118rpx;
			margin-top: 12rpx;
			flex-shrink: 0;
			display: flex;
			align-items: center;
			justify-content: center;
			background-color: #f5f5f5;
			border-radius: 8rpx;
		}

		/* 名称最多 3 行，标签顶部对齐 */
		.item-top {
			display: flex;
			align-items: flex-start;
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

			/* 商品名最多 3 行，超出省略号；须显式 display: -webkit-box，
			   并写在 .item-name 之后靠源码顺序覆盖其 nowrap */
			.item-name-clamp3 {
				display: -webkit-box;
				-webkit-box-orient: vertical;
				-webkit-line-clamp: 3;
				line-clamp: 3;
				white-space: normal;
				word-break: break-word;
				line-height: 40rpx;
				overflow: hidden;
				text-overflow: ellipsis;
			}
		}

		.sync-tag {
			flex-shrink: 0;
			padding: 6rpx 14rpx;
			border-radius: 999rpx;
			font-size: 22rpx;
			line-height: 1.3;

			&.sync-tag-success {
				background-color: #e8f5e9;
				color: #19be6b;
			}

			&.sync-tag-pending {
				background-color: #fff7e6;
				color: #ff9900;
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

		.level-tag {
			flex-shrink: 0;
			padding: 6rpx 14rpx;
			border-radius: 999rpx;
			font-size: 22rpx;
			line-height: 1.3;

			&.level-1 {
				background-color: #eef4ff;
				color: #3475f5;
			}

			&.level-2 {
				background-color: #f3f4f6;
				color: #596273;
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

		.item-footer {
			display: flex;
			align-items: center;
			justify-content: space-between;
			gap: 16rpx;
			margin-top: 14rpx;

			.item-time {
				flex: 1;
				min-width: 0;
				font-size: 22rpx;
				color: #98a2b3;
				overflow: hidden;
				text-overflow: ellipsis;
				white-space: nowrap;
			}

			/* 同步状态标签固定在行右下角 */
			.sync-tag {
				flex-shrink: 0;
			}
		}
	}
}

.load-more {
	text-align: center;
	padding: 24rpx 0;
	font-size: 24rpx;
	color: #909399;

	&.no-more {
		color: #c0c4cc;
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

			/* 无封面占位块：与列表里的占位同款（#f5f5f5 底 + 居中矢量图标） */
			.detail-cover-placeholder {
				display: flex;
				align-items: center;
				justify-content: center;
				background-color: #f5f5f5;
			}

			/* 视频封面：深色底 + 抽帧封面 + 播放角标（封面缺失时只留深色底，不显示白图） */
			.detail-cover-video {
				position: relative;
				display: flex;
				align-items: center;
				justify-content: center;
				overflow: hidden;
				background: rgba(0, 0, 0, 0.65);

				.video-poster {
					width: 100%;
					height: 100%;
					display: block;
				}

				.play-btn {
					position: absolute;
					top: 50%;
					left: 50%;
					transform: translate(-50%, -50%);
					width: 44rpx;
					height: 44rpx;
					border-radius: 50%;
					background: rgba(0, 0, 0, 0.5);
					display: flex;
					align-items: center;
					justify-content: center;

					&::after {
						content: '';
						width: 0;
						height: 0;
						border-style: solid;
						border-width: 12rpx 0 12rpx 20rpx;
						border-color: transparent transparent transparent #ffffff;
						margin-left: 5rpx;
					}
				}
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
