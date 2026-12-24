<template>
	<view class="date-products-page">
		<view class="date-toolbar">
			<view class="date-search">
				<u-icon name="search" size="28" color="#a0a4ab"></u-icon>
					<input v-model="keyword" confirm-type="search" placeholder="标题/搜索码/货号/条形码"
						@confirm="reloadProducts" />
					<u-icon v-if="keyword" name="close" size="22" color="#9da2aa" @tap="clearKeyword"></u-icon>
					<view class="date-search-camera" aria-label="拍摄或选择图片搜索" @tap.stop="openImageSearch">
						<u-icon name="camera" size="30" color="#7d8491"></u-icon>
					</view>
			</view>
			<!-- 2026-10 筛选入口：与店铺页 user.vue 的入口同款（上图标 + 下文字），
			     放在「搜索框」和「搜索」按钮之间；已选条件时图标/文字变绿，提示当前有筛选生效。 -->
			<view class="date-filter-entry" :class="{ 'date-filter-entry--active': hasActiveFilter }" @tap="openFilter">
				<image class="date-filter-entry__icon" :src="filterIconSrc" mode="aspectFit"></image>
				<text class="date-filter-entry__label">筛选</text>
			</view>
			<view class="date-search-action" @tap="reloadProducts">搜索</view>
		</view>

		<view class="date-tabs">
			<view v-for="(tab, index) in tabs" :key="tab.value" class="date-tab"
				:class="{ 'date-tab--active': tabIndex === index }" @tap="selectTab(index)">
				{{ tab.label }}
			</view>
		</view>

		<view class="date-filter-row">
			<view class="date-filter-main">
				<view class="date-filter-chip">
					<text>{{ collectionFilterText }}</text>
				</view>
				<!-- 店主视角：时间组批量操作（批量编辑仅非小程序端展示，小程序端流程不完整故隐藏） -->
				<view v-if="showOwnerBatchActions" class="date-batch-actions">
					<view class="date-batch-btn" @tap="goBatchEditAction">
						<text>批量编辑</text>
					</view>
					<view class="date-batch-btn date-batch-btn--share" @tap="goBatchShareAction">
						<text>批量分享</text>
					</view>
				</view>
				<!-- 他人视角：时间组批量操作（图标+文字小胶囊，与列表行内「批量转存」同款） -->
				<view v-if="showVisitorBatchActions" class="date-batch-actions">
					<view class="date-batch-btn" @tap="goBatchTransferAction">
						<text>批量转存</text>
					</view>
					<view class="date-batch-btn" @tap="goAutoTransferAction">
						<text>自动转存</text>
					</view>
					<view class="date-batch-btn date-batch-btn--share" @tap="goBatchShareAction">
						<text>批量分享</text>
					</view>
				</view>
			</view>
			<!-- 分享入口：把当前时间组的商品分享出去，封面由 canvas 合成前 3 件商品图 -->
			<!-- #ifdef MP-WEIXIN -->
			<button class="date-share-entry" open-type="share" @tap.stop>
				<view class="date-share-entry__icon"></view>
			</button>
			<!-- #endif -->
			<!-- #ifndef MP-WEIXIN -->
			<button class="date-share-entry" @tap.stop="handleAppShareEntry">
				<view class="date-share-entry__icon"></view>
			</button>
			<!-- #endif -->
		</view>

		<scroll-view scroll-y class="date-products-scroll" :lower-threshold="160"
			:scroll-top="scrollRestoreTop" @scroll="onListScroll" @scrolltolower="loadMore">
			<view v-if="loading && page === 1" class="date-state">
				<u-loading mode="circle" size="34" color="#3475f5"></u-loading>
				<text>加载中...</text>
			</view>
			<view v-else-if="!visibleProducts.length" class="date-state date-state--empty">{{ emptyStateText }}</view>
			<ProductList v-else ref="productListRef" :user-id="userId" :dynamic-list="visibleProducts" current-style="list"
			:media-tab="activeTabValue"
			:sort-type="effectiveSortType" :is-mine="isOwner" :hide-pinned-section="true"
			@open-spec="handleOpenSpec" @open-share-panel="handleOpenSharePanel"
			@owner-product-action="handleOwnerProductAction" />
			<view v-if="visibleProducts.length && loadingMore" class="date-list-footer">加载中...</view>
			<view v-else-if="visibleProducts.length && finished" class="date-list-footer">没有更多内容了</view>
		</scroll-view>

		<!-- 筛选弹窗：与店铺页共用全局组件，本页只保留「日期」和「来源」两个筛选维度 -->
		<!-- 2026-10 新增：show-source 只对店主为 true（非店主隐藏来源）。
		     判定见 canFilterSource：非店主时界面不显示来源，且本页请求也不再带 sourceList/sourceUserId。 -->
		<!-- 2026-10-25 变更（需求追加）：日期重新显示出来（show-date=true）。
		     原行为：show-date=false，弹窗只有「来源 + 标签」，日期被隐藏。
		     原因：hidden 日期是基于"页面已锁定单日、再选日期会冲突"的旧判断，
		     甲方现在要求时间组页也能按日期区间筛选，因此放开日期并让列表跟随日期重查
		     （见 dateFilterStart / dateFilterEnd 与 fetchProducts）。
		     同时按同一需求去掉了「标签」区块（show-category=false）。
		     为什么只关界面不下线的字段：searchForm.categoryList / getCategoryFilterValue 保留不动，
		     ① 图搜结果页会通过 searchFilterBridge 回传带标签的筛选条件（mergeBridgedFilter），
		        若这里把字段删掉会引发结构不一致；
		     ② 弹窗 showCategory=false 时，组件 open() 内部本就会把 categoryList 兜底清空
		        （见 SearchProductDialog.vue 注释），所以「界面不显示 = 参数不生效」已经成立，
		        这里无需再通过 stripCategoryFilter 重复剔除。 -->
		<SearchProductDialog ref="searchProductDialog" :show-date="true"
			:show-category="false" :show-source="canFilterSource"></SearchProductDialog>

		<!-- 规格/加购弹窗：网格右下角加购（cart-tap → ProductList.onAddToCart → open-spec）落到这里 -->
		<SelectSpecDialog ref="selectSpecDialog" :currentProduct="currentSpecProduct"
			@update:current-product="handleUpdateCurrentSpecProduct"></SelectSpecDialog>

		<!-- 页面级分享面板：网格视频右上转发（share-tap → ProductList.handleQuickShare → open-share-panel）落到这里，
		     与分类页 productList.vue / 店铺页 user.vue 同一份组件 -->
		<ProductSharePanel v-model="pageSharePanelOpen" :product="pageShareItem" @close="closePageSharePanel" />

		<!-- 分享封面合成画布：移出可视区，仅用于生成分享卡片封面 -->
		<canvas canvas-id="dateShareCover" class="date-share-canvas"
			:style="{ width: shareCoverWidth + 'px', height: shareCoverHeight + 'px' }"></canvas>
	</view>
</template>

<script>
import { createHiddenSettings2Mixin } from '@/utils/hiddenSettings2.js';
import { contentFilterParams } from '@/utils/productListQuery.js';
import ProductList from './components/ProductList/ProductList.vue';
// 2026-10 新增：筛选弹窗复用店铺页的全局组件（含来源/标签筛选），与 user.vue 同一份实现。
import SearchProductDialog from '@/components/SearchProductDialog/SearchProductDialog.vue';
// 视频/图集网格右下角加购的规格选择弹窗（与分类页 productList.vue 同一份）
import SelectSpecDialog from '@/components/SelectSpecDialog/SelectSpecDialog.vue';
// 页面级分享面板：网格转发入口（与分类页/店铺页同一份）
import ProductSharePanel from '@/components/ProductSharePanel/ProductSharePanel.vue';
import { getCurrentUserId } from '@/utils/contact.js';
import {
	buildShareShopUrl,
	clearShareShopSession,
	getShareShopLink,
	getShareShopUserId,
	getShareShopSession,
	initShareShopSession,
	isShareShopSession
} from '@/utils/shareShopSession.js';
import { appendFxUserId, shareMiniProgramToWeChatFriend } from '@/utils/shareUtil.js';
import { uploadUrl } from '@/utils/BaseUrl.js';
import { normalizeImageUrl } from '@/utils/imageUrl.js';
import {
	buildTimelineShareTitle,
	collectTimelineShareCoverUrls,
	saveTimelineTransferPreselect
} from '@/utils/productTimeline.js';
import { MAX_BATCH_SHARE_SELECTION, saveBatchShareSelection } from '@/utils/batchShareSelection.js';
import {
	filterProductListByTab,
	getProductId,
	getProductMediaList,
	isVideoMedia,
	mergeProductListById,
	normalizeProductListResponse,
	PRODUCT_LIST_TABS,
	resolveProductListHasMore
} from '@/utils/productListQuery.js';
// 单商品分享封面的视频截帧（与分享面板/海报共用同一套口径）
import { generateVideoCoverUrl } from '@/components/PosterCanvas/services/shareUtils.js';
import { buildShareCover as drawShareCover, DEFAULT_HEIGHT, DEFAULT_WIDTH } from '@/utils/shareCover.js';
// 甲方需求（一-1-4 第③点）：图搜时改的筛选条件要能回传给本页的文字搜索。
// 本页图搜是跳搜图中心 → 结果页完成的，两边各有一份 searchForm，故用 storage 桥按
// filterKey 传递；同页内完成图搜的页面（user.vue / productList.vue）不需要这个桥。
import {
	createFilterKey,
	readBridgedFilter,
	mergeBridgedFilter,
	isSameFilter,
	clearBridgedFilter
} from '@/utils/searchFilterBridge.js';

// 分享封面合成画布与防抖延迟
const SHARE_COVER_CANVAS_ID = 'dateShareCover';
const SHARE_COVER_BUILD_DELAY = 300;

export default {
    mixins: [createHiddenSettings2Mixin(function () { return this.fetchProducts(true); }, true)],
	components: { ProductList, SearchProductDialog, SelectSpecDialog, ProductSharePanel },
	data() {
		return {
			fromShare: false,
			collectionMode: 'date',
			userId: '',
			currentUserId: getCurrentUserId(),
			dateValue: '',
			// 日期基准口径，由来源列表页按当前排序传入：created=按发布时间，其余=按更新时间。
			sortType: '',
			keyword: '',
			// 2026-10 新增：筛选条件（来源/标签），结构、回填与请求参数口径与店铺页 user.vue 完全一致。
			// startTime/endTime 在本页不使用（时间组已锁定单日，弹窗也隐藏了日期区块）。
			searchForm: {
				startTime: '',
				endTime: '',
				sourceList: [],
				sourceUserId: [],
				categoryList: []
			},
			// 筛选确认时若列表正在请求，先记标记，等当前请求收尾后补一次重载（见 openFilter）
			_filterReloadPending: false,
			// 甲方需求（一-1-4 第③点）：本次图搜的筛选桥 key。
			// 打开图搜时生成、随 URL 传给搜图中心/结果页；返回时按同一 key 读回条件。
			// 必须在 data 里声明，否则 onShow 读取时不是响应式的（虽然本字段只做中转）。
			imageSearchFilterKey: '',
			tabIndex: 0,
			tabs: PRODUCT_LIST_TABS.map((tab) => ({ ...tab })),
			products: [],
			page: 1,
			size: 50,
			loading: false,
			loadingMore: false,
			finished: false,
			// 静默刷新时用于还原滚动位置（scroll-view 的 scroll-top）
			scrollRestoreTop: 0,
			// 用户在列表中的真实滚动位置缓存
			scrollTopCache: 0,
			// 分享封面画布尺寸与合成结果
			shareCoverWidth: DEFAULT_WIDTH,
			shareCoverHeight: DEFAULT_HEIGHT,
			shareStats: {
				newCount: 0,
				hotCount: 0
			},
			shareCoverPath: '',
			shareCoverTimer: null,
			// 规格/加购弹窗当前商品（网格右下角加购 → open-spec）
			currentSpecProduct: null,
			// 页面级分享面板（网格转发 → open-share-panel）
			pageSharePanelOpen: false,
			pageShareItem: null
		};
	},
	computed: {
		isOwner() {
			return !!this.userId && !!this.currentUserId && String(this.userId) === String(this.currentUserId);
		},
		/**
		 * 2026-10 新增：当前访问者是否就是本店店主。
		 * 与 isOwner 同一口径，但"当前用户 id"优先现取 getCurrentUserId()、取不到才回退 data 里的快照：
		 * 访客可能是进店后才登录的，此时 data 里的 currentUserId 仍是进店时的空值，
		 * 若只看快照会把"其实是店主"误判成访客、连带把来源筛选隐藏掉。
		 * 任何异常都按"非店主"处理（宁可多隐藏，也不要让访客看到别人的来源筛选）。
		 */
		isShopOwner() {
			const currentId = getCurrentUserId() || this.currentUserId;
			return !!this.userId && !!currentId && String(this.userId) === String(currentId);
		},
		/**
		 * 2026-10 新增：本页是否允许使用「来源」筛选。
		 * 甲方需求：时间组页只有店主能看到来源筛选，非店主（访客视角）隐藏。
		 * 该判断同时作用于三处，保证"界面不显示 = 参数不生效"：
		 * ① 弹窗的 show-source 属性（界面）；
		 * ② openFilter 里对来源字段的剔除（回填）；
		 * ③ hasActiveFilter / fetchProducts 里的参数拼装（请求）。
		 */
		canFilterSource() {
			return this.isShopOwner;
		},
		/**
		 * 筛选入口是否处于“已选条件”状态。
		 * 命中任一条件即点亮入口，让用户知道当前列表是被筛选过的
		 * （与店铺页 user.vue 的 filter-icon--active 同义）。
		 * 2026-10 变更：来源一项只在 canFilterSource 为真时统计，否则非店主会看到一个
		 * 点不开任何来源条件的高亮筛选入口。
		 * 2026-10-25 变更：
		 *   ① 弹窗去掉标签区块（show-category=false），标签不再参与本页筛选，删掉 categoryList 统计；
		 *   ② 日期重新放开，但**不算作"已筛选"**：dateValue 是页面出生的那天，
		 *      若把它当筛选条件，用户一进来入口就是高亮的，反而没有提示意义。
		 *      只有用户主动把区间改成与原始日期不同时，才算一次筛选。
		 */
		hasActiveFilter() {
			const form = this.searchForm || {};
			const hasList = (value) => Array.isArray(value) && value.length > 0;
			const hasSource = this.canFilterSource && hasList(form.sourceList);
			// 日期是否被用户改过：只有当 searchForm 里显式填了区间、且与页面原始日期不一致时才算。
			// 用 dateValue 兜底比较，避免"进页面就高亮"和"改了区间却不提示"两种误判。
			const hasCustomDate = this.dateFilterText !== (this.dateValue || '');
			// 【2026-10-30 合并冲突解决｜兼容双方】theirs(9.10websock) 新增的内容筛选（价格区间等）
			// 也要计入"已筛选"高亮，否则用户设了价格区间但入口还是灰的。
			const hasContentFilters = Object.keys(contentFilterParams(this.hiddenSettings2)).length > 0;
			return !!(hasSource || hasCustomDate || hasContentFilters);		},
		/** 筛选入口图标：未筛选用灰色图标，已筛选用高亮图标（与店铺页同一套静态图） */
		filterIconSrc() {
			return this.hasActiveFilter ? '/static/icons/filter-active.png' : '/static/icons/filter-gray.png';
		},
		// 【合并说明 2026-10-22】下面是 master 侧新增的“他人视角批量操作入口”，与上面的筛选入口
		// 属于两个互不相关的 computed，冲突只是因为两边都在 isOwner 之后追加了内容。
		// 模板第 15/16 行用 hasActiveFilter + filterIconSrc，第 35 行用 showVisitorBatchActions，
		// 三者都要保留，否则筛选入口图标或批量操作按钮会失效。
		// 店主视角：时间组批量操作入口（批量编辑 / 批量分享）
		showOwnerBatchActions() {
			return this.isOwner && !!this.userId;
		},
		// 他人视角的批量操作入口：必须先确认是哪个店铺（保存预选、跳转都依赖它）
		showVisitorBatchActions() {
			return !this.isOwner && !!this.userId;
		},
		/** 当前顶部 tab 值（all/new/video/album）：传给列表组件驱动视频/图集网格版式 */
		activeTabValue() {
			const tab = this.tabs[this.tabIndex];
			return tab ? tab.value : 'all';
		},
		visibleProducts() {
			return filterProductListByTab(this.products, this.activeTabValue);
		},
		// 服务端实际下发的排序口径：与 fetchProducts 保持一致，供列表式日期列取同一日期基准
		effectiveSortType() {
			return this.activeTabValue === 'new' ? 'new' : (this.sortType || 'comprehensive');
		},
		collectionFilterText() {
			return this.collectionMode === 'pinned' ? '置顶商品' : this.dateFilterText;
		},
		/**
		 * 2026-10-25 新增：列表实际使用的日期区间（YYYY-MM-DD）。
		 *
		 * 【为什么要有这两个 computed，而不是直接读 this.dateValue】
		 *   dateValue 是"进页面时那一天的快照"，来自路由参数 date，同时被分享卡片、
		 *   页面标题、日期列等多处引用。放开日期筛选后，用户可以在弹窗里改区间，
		 *   此时列表要按新区间查，但 dateValue 作为"这个时间组的原始归属"仍需保留，
		 *   否则分享出去的链接会变成用户随手选的一个区间，而不是他从哪个时间组点进来的。
		 *
		 * 【取值优先级】
		 *   1) searchForm 里显式选了日期（弹窗「开始/结束时间」或「今天/昨天/本月」快捷按钮）
		 *      → 用用户选的；
		 *   2) 没选 → 回落到 dateValue（页面原始单日），保证默认行为与改动前完全一致。
		 *   两个边界：只填了一头时，另一头用同一个值补齐（单日查询），避免出现
		 *   只传 startTime 不传 endTime 的半开区间（后端需要成对使用）。
		 *
		 * 【置顶模式】collectionMode=pinned 时本页是"置顶商品"专列表，
		 *   不带日期条件（见 fetchProducts），这两个值只是给弹窗回显用，不参与请求。
		 */
		dateFilterStart() {
			const form = this.searchForm || {};
			const start = String(form.startTime || '').trim();
			const end = String(form.endTime || '').trim();
			if (start) return start;
			if (end) return end;
			return this.dateValue || '';
		},
		dateFilterEnd() {
			const form = this.searchForm || {};
			const start = String(form.startTime || '').trim();
			const end = String(form.endTime || '').trim();
			if (end) return end;
			if (start) return start;
			return this.dateValue || '';
		},
		/**
		 * 2026-10-25 新增：日期筛选的展示文案，供页面顶部「时间组」标识与分享标题使用。
		 * 单日显示为 2026-10-24；跨区间显示为 2026-10-01 ~ 2026-10-24。
		 * 未选日期时退回 dateValue（可能为空字符串，由调用方兜底）。
		 */
		dateFilterText() {
			const start = this.dateFilterStart;
			const end = this.dateFilterEnd;
			if (!start && !end) return '';
			if (!start || !end || start === end) return start || end;
			return `${start} ~ ${end}`;
		},
		emptyStateText() {
			return this.collectionMode === 'pinned' ? '暂无置顶商品' : '当天暂无商品';
		},
		// 分享卡片标题：与定位弹窗的时间组分享共用同一套文案。
		// 2026-10-25 变更：改用 dateFilterText（可能跨区间），保证分享出去的标题与用户当前看到的区间一致。
		shareCardTitle() {
			return buildTimelineShareTitle(this.dateFilterText || this.dateValue);
		},
		// 分享封面素材：当前时间组前 N 件商品的主图（与定位弹窗共用同一套口径）
		coverSourceUrls() {
			return collectTimelineShareCoverUrls(this.visibleProducts);
		},
		shareCoverStats() {
			return [
				{ label: '总数', value: this.shareStats.newCount },
				{ label: '人气', value: this.shareStats.hotCount }
			];
		}
	},
	watch: {
		// 列表变化（首屏 / 切 tab / 分页）后重建封面，防抖避免频繁绘制
		visibleProducts() {
			this.scheduleBuildShareCover();
		},
		shareStats: {
			handler() {
				this.scheduleBuildShareCover();
			},
			deep: true
		}
	},
	methods: {
		// 网格加购 → ProductList.onAddToCart 规格归一化后抛 open-spec，这里负责开弹窗（与分类页同款）
		handleOpenSpec({ item, mode }) {
			this.currentSpecProduct = item;
			this.$nextTick(() => {
				this.$refs.selectSpecDialog.open(mode);
			});
		},
		handleUpdateCurrentSpecProduct(updatedProduct) {
			this.currentSpecProduct = updatedProduct;
		},
		// 网格/列表转发 → 打开页面级分享面板（与分类页 closePageShareOverlay 同款收尾）
		handleOpenSharePanel(item) {
			this.pageShareItem = item || null;
			this.pageSharePanelOpen = true;
		},
		closePageSharePanel() {
			const list = this.$refs && this.$refs.productListRef;
			if (list && typeof list.closeSharePopup === 'function') {
				list.closeSharePopup();
			}
			this.pageSharePanelOpen = false;
			this.pageShareItem = null;
		},
		// 单商品分享消息：列表行内按钮（dataset.item）与分享面板（pageShareItem）共用。
		// 封面策略（onShareAppMessage 的 promise 最多等 3 秒，同步 imageUrl 恒为兜底值）：
		// - 图集商品（图片素材 ≥2）：复用时间组封面方案，canvas 合成组内前 3 张图
		// - 视频商品：截帧 URL 先 getImageInfo 下载验证再用（后端 .jpeg 约定不保证存在，
		//   直接把 URL 交给微信会显示破图），失败回退组内图片
		// - 同步兜底只给已验证过的来源：shareImage > 首图 > 默认图，绝不给截帧 URL
		buildItemShareMessage(item) {
			const productId = getProductId(item);
			const productList = this.$refs && this.$refs.productListRef;
			if (productList && typeof productList.markProductShared === 'function') {
				productList.markProductShared(item);
			}
			const mediaList = getProductMediaList(item);
			const toUrl = (media) => normalizeImageUrl(
				typeof media === 'string' ? media : (media.fileUrl || media.url || media.path || ''),
				uploadUrl
			);
			const imageUrls = mediaList.filter((m) => !isVideoMedia(m)).map(toUrl).filter(Boolean);
			const firstVideo = mediaList.find((m) => isVideoMedia(m)) || null;
			const videoUrl = firstVideo ? toUrl(firstVideo) : '';
			const rawTitle = item.description || item.name || '商品';
			const title = String(rawTitle).replace(/\s+/g, ' ').trim().slice(0, 30) || '商品';
			const path = appendFxUserId(buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
				id: productId,
				userId: this.userId || '',
				// 【2026-10-30 合并冲突解决】串店修复：分享路径里的 shopLink 只认属于本店的会话值
				shopLink: this.getOwnerShareShopLink(),
				from: 'share'
			}));
			const fallback = item.shareImage || imageUrls[0] || '/static/logo.jpg';
			const base = { title, path, imageUrl: fallback };
			// 图集商品：canvas 合成组内前 3 张图（与时间组分享封面同一套方案）
			if (imageUrls.length >= 2) {
				base.promise = this.buildItemCover(imageUrls).then((coverPath) => ({
					title,
					path,
					imageUrl: coverPath || fallback
				}));
				return base;
			}
			// 单图/纯视频商品：候选 URL 逐个下载验证，用第一个成功的本地路径
			base.promise = this.resolveVerifiedCover(videoUrl, imageUrls).then((coverPath) => ({
				title,
				path,
				imageUrl: coverPath || fallback
			}));
			return base;
		},
		// 下载验证封面候选：微信分享卡片对无效 URL 直接显示破图，先 getImageInfo
		// 验证并换成本地临时路径；全部失败返回空串（由调用方兜底）
		resolveVerifiedCover(videoUrl, imageUrls) {
			const candidates = [];
			if (videoUrl) {
				const snapshot = generateVideoCoverUrl(videoUrl);
				if (snapshot) candidates.push(snapshot);
			}
			candidates.push(...(Array.isArray(imageUrls) ? imageUrls : []));
			if (!candidates.length) return Promise.resolve('');
			return candidates.reduce((chain, url) => chain.then((found) => {
				if (found) return found;
				return new Promise((resolve) => {
					uni.getImageInfo({
						src: url,
						success: (res) => resolve((res && res.path) || ''),
						fail: () => resolve('')
					});
				});
			}), Promise.resolve(''));
		},
		// 图集商品 canvas 封面：复用时间组封面合成（dateShareCover canvas 串行队列），
		// 单商品分享不展示「总数/人气」统计（那是整组口径），传空数组只渲染图组
		buildItemCover(imageUrls) {
			const owner = this.resolveCoverOwner();
			const previous = this._shareCoverQueue || Promise.resolve();
			const run = previous.then(() => drawShareCover({
				canvasId: SHARE_COVER_CANVAS_ID,
				scope: this,
				urls: (Array.isArray(imageUrls) ? imageUrls : []).slice(0, 3),
				avatar: owner.avatar,
				nickname: owner.nickname,
				stats: []
			}).catch(() => ''));
			this._shareCoverQueue = run.then(() => undefined);
			return run;
		},
		decodeQueryValue(value) {
			if (value === undefined || value === null) return '';
			try {
				return decodeURIComponent(String(value).replace(/\+/g, ' '));
			} catch (e) {
				return String(value);
			}
		},
		// - 统计加载幂等：分享前可能被多次触发，in-flight Promise 防重复请求
		loadShareStats() {
			if (this._shareStatsPromise) return this._shareStatsPromise;
			this._shareStatsPromise = (async () => {
				try {
					const shopLink = getShareShopLink();
					if (!shopLink && !this.userId) return;
					const usePublic = shopLink && this.fromShare;
					const statsUrl = usePublic
						? `/public/shop/${encodeURIComponent(shopLink)}/stats/summary`
						: '/shop/stats/summary';
					const statsParams = usePublic ? {} : { userId: this.userId };
					const response = await this.$get(statsUrl, statsParams, {
						showLoading: false,
						showError: false
					});
					if (response && response.code === 200 && response.data) {
						// - 人气与店铺页同口径：summary 与 visit-count 两个接口可能不同步，
						//   user.vue 用 max 合并（mergeShopVisitCount），这里保持同一规则
						const summaryHot = Number(response.data.shopVisitCount) || 0;
						const visitCount = await this.loadVisitCount(usePublic);
						this.shareStats = {
							newCount: Number(response.data.totalDynamicCount) || 0,
							hotCount: Math.max(summaryHot, visitCount)
						};
						return;
					}
					await this.loadFallbackShareStats();
				} catch (error) {
					await this.loadFallbackShareStats();
				} finally {
					this._shareStatsPromise = null;
				}
			})();
			return this._shareStatsPromise;
		},
		// - 人气数独立拉取（与 user.vue 的 loadShopVisitCount 同接口同参数）；
		//   失败返回 0，不影响 summary 已拿到的值
		async loadVisitCount(usePublic) {
			try {
				const shopLink = getShareShopLink();
				if (usePublic && !shopLink) return 0;
				if (!usePublic && !this.userId) return 0;
				const visitUrl = usePublic
					? `/public/shop/${encodeURIComponent(shopLink)}/visit-count`
					: '/user/shop/visit-count';
				const visitParams = usePublic ? {} : { userId: this.userId };
				const visitResponse = await this.$get(visitUrl, visitParams, {
					showLoading: false,
					showError: false,
					resolveOnBusinessError: true
				});
				return visitResponse && visitResponse.code === 200 ? (Number(visitResponse.data) || 0) : 0;
			} catch (error) {
				return 0;
			}
		},
		// - 兜底沿用店铺页同款接口；全部失败时保留 URL 统计
		async loadFallbackShareStats() {
			try {
				const shopLink = getShareShopLink();
				if (!shopLink && !this.userId) return;
				const usePublic = shopLink && this.fromShare;
				const dynamicUrl = usePublic
					? `/public/shop/${encodeURIComponent(shopLink)}/dynamic/stats`
					: '/product/dynamic/stats';
				const dynamicParams = usePublic ? {} : { userId: this.userId };
				const response = await this.$get(dynamicUrl, dynamicParams, {
					showLoading: false,
					showError: false,
					resolveOnBusinessError: true
				});
				if (response && response.data) {
					this.shareStats = {
						...this.shareStats,
						newCount: Number(response.data.totalDynamicCount) || 0
					};
				}
				const visitCount = await this.loadVisitCount(usePublic);
				if (visitCount > 0) {
					this.shareStats = {
						...this.shareStats,
						hotCount: visitCount
					};
				}
			} catch (error) {
				// - 全部失败时保留 URL 携带的统计兜底
			}
		},
		selectTab(index) {
			if (this.tabIndex === index) return;
			const previousTab = this.tabs[this.tabIndex] ? this.tabs[this.tabIndex].value : 'all';
			this.tabIndex = index;
			const nextTab = this.tabs[index] ? this.tabs[index].value : 'all';
			this.reloadProducts();
		},
		/**
		 * 相机图标：跳搜图中心并直接进入以图搜索。
		 *
		 * 甲方需求（一-1-4）：点相机图标做搜图时，当前筛选弹窗里已经设好的条件要自动带入
		 * 搜图请求。这里按商品列表接口同一口径（逗号串）把「来源」拼进 URL，
		 * searchCenter 收到后写进图搜 formData（见其 imageSearchBuildFormData）。
		 *
		 * 2026-10 变更（原注释为"只带筛选条件，不带关键字"）：甲方改为要求把搜索框里输入的内容
		 * 一并带进图搜请求。因此这里把 this.keyword（搜索框实时内容，trim 后非空才带）拼进 URL，
		 * searchCenter 会把它填进输入框并放进 /product/searchByImage 的 keyword 参数
		 * （后端按 标题/搜索码/货号 模糊匹配，与图片相似度是"且"的关系）。
		 */
		openImageSearch() {
			const query = ['autoImageSearch=1'];
			// 2026-10-25 变更：原行为会把 categoryList 也拼进图搜 URL。
			// 本页弹窗已按甲方要求去掉标签（show-category=false），列表请求也不再下发 categoryList，
			// 若图搜继续带标签，就会出现「同一个页面、列表和搜图两套条件」的口径分裂。
			// 因此这里只保留来源，与 fetchProducts 的参数拼装保持一致。
			// 2026-10 变更：非店主（弹窗已隐藏来源）不再把来源条件带进图搜请求，口径与列表请求一致。
			const sourceList = this.canFilterSource ? this.getSourceFilterValue() : '';
			if (sourceList) query.push(`sourceList=${encodeURIComponent(sourceList)}`);
			// 2026-10 新增：搜索框关键词一起带过去（甲方要求）。
			// 取搜索框实时值而不是"已提交的关键词"，因为用户可能刚输入还没来得及点搜索就点了相机。
			const keyword = String(this.keyword || '').trim();
			if (keyword) query.push(`keyword=${encodeURIComponent(keyword)}`);
			// 甲方需求（一-1-4 第③点）：带一个本次图搜专属的 filterKey。
			// 结果页改了筛选后按这个 key 写桥，本页 onShow 读回来合并，实现
			// “搜图时改的筛选同样作用于后续文字搜索”。scope 用 userId 把不同店铺隔开。
			this.imageSearchFilterKey = createFilterKey('dateProducts', this.userId);
			query.push(`filterKey=${encodeURIComponent(this.imageSearchFilterKey)}`);
			uni.navigateTo({ url: `/subpages/search/searchCenter?${query.join('&')}` });
		},
		clearKeyword() {
			this.keyword = '';
			this.reloadProducts();
		},
		/**
		 * 甲方需求（一-1-4 第③点）：把图搜结果页回传的筛选条件合并进本页 searchForm。
		 *
		 * 触发时机：onShow（用户从结果页返回时）。只有条件确实变化才重载列表，
		 * 否则每次切回页面都会白刷一次。
		 * 用完即清桥，避免下次进页面被上一轮的旧条件覆盖。
		 */
		applyBridgedImageSearchFilter() {
			const key = this.imageSearchFilterKey;
			if (!key) return;
			const bridged = readBridgedFilter(key);
			if (!bridged || !bridged.form) return;
			if (isSameFilter(bridged.form, this.searchForm)) {
				// 条件没变：只清桥，不重载
				clearBridgedFilter(key);
				return;
			}
			// 2026-10 新增：结果页回传的条件里若带来源，非店主照样要剔除
			// （结果页那边来源筛选对任何人可见，但本页非店主不展示来源，隐藏即不生效）。
			const mergedForm = mergeBridgedFilter(bridged.form, this.searchForm);
			this.searchForm = this.canFilterSource ? mergedForm : this.stripSourceFilter(mergedForm);
			clearBridgedFilter(key);
			this.reloadProducts();
		},
		/**
		 * 【2026-10-26 新增｜修复串店】取"属于当前店铺"的分享会话 shopLink，不属于则返回空串。
		 *
		 * 背景：分享进店会话存在 localStorage 里，可能来自**上一个访问过的店铺**。
		 *   本页分享卡片原本直接用 getShareShopLink()，不校验归属，
		 *   会造成分享出去的链接指向别的店铺（实测：userId=1052 配 shopLink=uv4f782y → 店铺不存在）。
		 *
		 * 判定口径（与两个 ProductList 组件里的同名方法一致）：
		 *   - 没有会话 shopLink → '';
		 *   - 当前没有店铺 userId（无从判断归属）→ 原样返回，保持既有行为；
		 *   - 会话 userId 与当前店铺 userId 一致 → 返回会话 shopLink（真正的分享进店）；
		 *   - 不一致 → ''（跨店铺，不能复用）。
		 *
		 * @returns {string} 可安全用于本页分享的 shopLink，可能为空串
		 */
		getOwnerShareShopLink() {
			const sessionLink = getShareShopLink();
			if (!sessionLink) return '';
			const sessionUserId = getShareShopUserId();
			const currentUserId = this.userId == null ? '' : String(this.userId).trim();
			if (!currentUserId || !sessionUserId || currentUserId === String(sessionUserId).trim()) {
				return sessionLink;
			}
			return '';
		},
		/**
		 * 打开筛选弹窗（与店铺页同一套交互）。
		 *
		 * 弹窗内部维护自己的表单，open() 传入当前条件做回显；用户点「确定」后
		 * 把结果回填到本页 searchForm，再重置分页重新拉取本时间组商品。
		 * 点「取消/关闭」时 Promise 不会 resolve，保持原条件不变。
		 */
		openFilter() {
			const dialog = this.$refs && this.$refs.searchProductDialog;
			if (!dialog || typeof dialog.open !== 'function') return;
			// 2026-10 新增：非店主没有来源筛选（弹窗已隐藏来源区块），这里先把旧的来源条件剔除再回显，
			// 保证弹窗里的条件和列表实际生效的条件一致；确定后回填时再兜底剔除一次。
			let baseForm = this.canFilterSource ? this.searchForm : this.stripSourceFilter(this.searchForm);
			// 2026-10-25 新增（日期筛选放开配套）：回显前确保 startTime/endTime 与列表正在用的区间一致。
			// 为什么需要：用户从店铺页点某一天进来时，searchForm 里的 startTime/endTime 是空的
			//   （页面靠 dateValue 单独记住这一天，见 onLoad），若原样回显，弹窗里两个日期框会是空白，
			//   用户会以为"没筛选"，但列表其实只显示那一天 —— 界面与事实不符。
			// 改法：用 dateFilterStart/End（内部已把"只填一头"补齐成单日）补齐到回显表单里。
			// 只在两者都为空时补，避免覆盖用户已经选好的区间。
			const start = this.dateFilterStart;
			const end = this.dateFilterEnd;
			if (start || end) {
				baseForm = {
					...baseForm,
					startTime: String((baseForm && baseForm.startTime) || start || ''),
					endTime: String((baseForm && baseForm.endTime) || end || '')
				};
			}
			if (baseForm !== this.searchForm) this.searchForm = baseForm;
			dialog.open(baseForm).then((res) => {
				if (!res) return;
				// 2026-10 新增：非店主时即使弹窗返回了来源字段也一律丢弃，避免参数被带进请求。
				const confirmed = this.canFilterSource ? { ...this.searchForm, ...res } : this.stripSourceFilter({ ...this.searchForm, ...res });
				this.searchForm = confirmed;
				// 2026-10-25 新增：日期区间变了要同步导航栏标题，否则用户选了 10-01~10-24，
				// 顶部标题还停留在进页面时那一天，与列表内容对不上。
				// 置顶模式标题固定为「置顶商品」，不受日期影响（见 onLoad / onShareAppMessage 同一口径）。
				if (this.collectionMode !== 'pinned') {
					uni.setNavigationBarTitle({ title: this.dateFilterText || this.dateValue || '日期商品' });
				}
				// fetchProducts(true) 在 loading 时会被守卫直接 return（避免并发首屏请求），
				// 若用户正好在列表请求途中点「确定」，条件已更新但列表不会重拉。
				// 这里打一个待重载标记，由当前请求的 finally 收尾后补拉一次，避免“点了筛选没反应”。
				if (this.loading) this._filterReloadPending = true;
				this.reloadProducts();
			});
		},
		/**
		 * 2026-10 新增：剔除来源筛选字段，返回新对象（不改入参）。
		 * 用于非店主场景：界面无来源区块，条件也不能生效，所以 sourceList / sourceUserId 一律清空。
		 * 形参不是对象时按空表单处理，保证调用方（包括桥接回填的异常数据）不会因此报错。
		 */
		stripSourceFilter(form) {
			const source = form && typeof form === 'object' ? form : {};
			return {
				...source,
				sourceList: [],
				sourceUserId: []
			};
		},
		/**
		 * 标签筛选值：与店铺页 user.vue#getCategoryFilterValue 同口径，
		 * 取已选标签的 id 去空后排序拼成逗号串，供后端 categoryList 参数使用。
		 *
		 * 【2026-10-25 已停用】本页弹窗按甲方要求去掉标签区块（show-category=false）后，
		 * 列表请求与图搜请求都不再调用本方法。之所以保留而不删除：
		 *   ① searchForm 结构（含 categoryList）与店铺页、图搜桥接共用，
		 *      删除取值方法容易让人误以为字段也废弃了，后续恢复标签筛选时又要重写；
		 *   ② 保留方法不影响运行期行为（无调用即为死代码，不会产生任何请求参数）。
		 * 若后续确认本页永久不做标签筛选，可连同 searchForm.categoryList 一起清理。
		 */
		getCategoryFilterValue() {
			const list = this.searchForm && Array.isArray(this.searchForm.categoryList)
				? this.searchForm.categoryList
				: [];
			if (list.length > 0 && list[0] && list[0].id != null)
				return list.map(item => item.id).filter(id => !!id).sort().join(',');
			return '';
		},
		/**
		 * 来源筛选值：与店铺页 user.vue#getSourceFilterValue 同口径，
		 * 取已选来源的 id（或 userId）去空后排序拼成逗号串，供后端 sourceList 参数使用。
		 */
		getSourceFilterValue() {
			const list = this.searchForm && Array.isArray(this.searchForm.sourceList)
				? this.searchForm.sourceList
				: [];
			if (list.length > 0 && list[0] && list[0].id != null)
				return list.map(item => item.id).filter(id => !!id).sort().join(',');
			return '';
		},
		reloadProducts() {
			this.fetchProducts(true);
		},
		loadMore() {
			this.fetchProducts(false);
		},
		onListScroll(event) {
			const detail = event && event.detail ? event.detail : event || {};
			const top = Number(detail.scrollTop);
			if (Number.isFinite(top) && top >= 0) this.scrollTopCache = top;
		},
		/**
		 * 置顶/取顶后静默同步服务端顺序：
		 * 不进 loading 态（loading 会把列表替换成加载占位，导致滚动被拉回顶部）、不清空列表，
		 * 拉完再把滚动位置还原到用户原先的位置。
		 */
		async resortProductsSilently() {
			const size = Math.max(Array.isArray(this.products) ? this.products.length : 0, this.size);
			const keepTop = this.scrollTopCache;
			await this.fetchProducts(true, { silent: true, size });
			await this.restoreScrollTop(keepTop);
		},
		async restoreScrollTop(top) {
			if (!top || top <= 0) return;
			try {
				await this.$nextTick();
				// scroll-view 只在 scroll-top 变化时滚动，先归零再回写目标值
				this.scrollRestoreTop = 0;
				await this.$nextTick();
				this.scrollRestoreTop = top;
			} catch (e) { /* ignore */ }
		},
		async fetchProducts(reset, opts = {}) {
			const silent = !!(opts && opts.silent);
			const sizeOverride = opts && opts.size ? opts.size : 0;
			if ((this.collectionMode !== 'pinned' && !this.dateValue) || (!this.userId && !getShareShopLink())) return;
			let mode = 'more';
			if (reset) {
				if (silent) {
					// 静默重排：不允许并发，且不能触碰 loading（loading 会替换掉列表 DOM）
					if (this._silentResorting) return;
					this._silentResorting = true;
					mode = 'silent';
				} else {
					if (this.loading) return;
					this.loading = true;
					mode = 'reset';
				}
				this.page = 1;
				this.finished = false;
			} else {
				if (this.loading || this.loadingMore || this.finished) return;
				this.loadingMore = true;
			}
			const size = sizeOverride || this.size;
			try {
				const params = {
                    ...contentFilterParams(this.hiddenSettings2),
					page: this.page,
					size,
					keyword: String(this.keyword || '').trim(),
					// 日期范围过滤字段跟随来源列表的排序基准（'上新' tab 本身即按发布时间）
					sortType: this.effectiveSortType,
					priceAscending: true
				};
                if (this.activeTabValue === 'video') params.hasVideo = 'true';
                if (this.activeTabValue === 'album') params.minImages = String(Math.max(1,Number(params.minImages)||0));
				if (this.effectiveSortType === 'updated') params.sortScope = 'update';
				// 2026-10 新增：来源筛选，参数名与店铺页 user.vue 完全一致。
				// 只在用户真的选了条件时才带上，避免给公开店铺接口塞空参数。
				// 2026-10 变更：来源两项只在 canFilterSource（店主）时下发；非店主界面无来源筛选，
				// 即便 searchForm 里残留旧值也不能参与请求（甲方要求：隐藏即不生效）。
				// 2026-10-25 变更：标签筛选已按甲方要求从本页弹窗移除（show-category=false），
				// 这里不再下发 categoryList —— 原行为会带上图搜结果页桥接回来的标签条件，
				// 造成「弹窗里没有标签、列表却被标签筛着」的幽灵条件。
				// 注意 categoryList 字段本身仍保留在 searchForm 里（桥接结构兼容），只是不再参与本页请求。
				const sourceList = this.canFilterSource ? this.getSourceFilterValue() : '';
				if (sourceList) params.sourceList = sourceList;
				const sourceUserId = this.canFilterSource && Array.isArray(this.searchForm.sourceUserId)
					? this.searchForm.sourceUserId
					: [];
				if (sourceUserId.length > 0) params.sourceUserId = sourceUserId;
				// 2026-10-25 变更：日期区间改为读 dateFilterStart / dateFilterEnd，不再写死 dateValue。
				// 原行为：startTime = endTime = dateValue，列表被页面最初那一天锁死，
				//   用户在弹窗里改日期也不会生效。
				// 现行为：优先用弹窗里选的区间，没选才回落到 dateValue（保持默认口径不变）。
				// 两个边界：
				//   ① 置顶模式不带日期（置顶是跨日期的集合，加日期会把它筛没）；
				//   ② dateFilterStart/End 内部已做"只填一头则补齐成单日"，这里传出去一定是成对的值。
				if (this.collectionMode !== 'pinned') {
					const start = this.dateFilterStart;
					const end = this.dateFilterEnd;
					if (start) params.startTime = start;
					if (end) params.endTime = end;
				}
				const shopLink = getShareShopLink();
			const isPinnedMode = this.collectionMode === 'pinned';
			// 置顶模式走新接口（已保证只返回置顶商品，无需客户端过滤）；
			// 非置顶模式走现有商品列表接口。
			// 【变更 2026-10-23｜需求三-9「置顶商品 web 展示异常」】
			// 原逻辑：置顶模式固定请求 `/product/user/{userId}/pinned`（需登录）。
			// 问题：外链 Web 店铺访客没有 token，该接口在后端 JWT 匿名白名单与前端 http.js
			//   匿名白名单里都没有 → 401 / 被鉴权门卫拦下不发，置顶列表页恒为「暂无置顶商品」。
			// 改法：置顶模式也按"有没有公开 shopLink"分流，与下面非置顶分支同一口径：
			//   分享进店会话（有 shopLink）→ GET /public/shop/{shopLink}/pinned；
			//   否则（店主/登录用户进入）→ 原 /product/user/{id}/pinned，行为完全不变。
			// 两个接口都返回 ProductPageResult，下面的解析/分页逻辑不受影响。
			// 【2026-10-29｜平台范围收窄（仅 Web）】上面这条"匿名访客走公开置顶接口"的分流只保留给 H5：
			// 甲方要求本批需求只改 Web，小程序 / APP 必须与 2026-10-23 改动之前一致
			// （置顶模式固定请求店主侧 /product/user/{id}/pinned）。因此端上 usePublicPinned=false。
			let usePublicPinned = false;
			// #ifdef H5
			usePublicPinned = true;
			// #endif
			const response = isPinnedMode
				? (usePublicPinned && this.fromShare && isShareShopSession() && shopLink
					? await this.$get(`/public/shop/${encodeURIComponent(shopLink)}/pinned`, params, { showLoading: false })
					: await this.$get(`/product/user/${this.userId}/pinned`, params, { showLoading: false }))				: (this.fromShare && isShareShopSession() && shopLink
					? await this.$get(`/public/shop/${encodeURIComponent(shopLink)}/products`, params, { showLoading: false })
					: await this.$get(`/product/user/${this.userId}`, params, { showLoading: false }));
			const { list } = normalizeProductListResponse(response);
			this.products = reset ? list : mergeProductListById(this.products, list);
			const hasMore = resolveProductListHasMore({ list, size });
			this.finished = !hasMore;
			if (hasMore) this.page += 1;
			} catch (error) {
				console.error('[日期商品] 加载失败', error);
				if (reset && !silent) this.products = [];
				if (!silent) uni.showToast({ title: '当天商品加载失败', icon: 'none' });
			} finally {
				if (mode === 'silent') this._silentResorting = false;
				else if (mode === 'reset') {
					this.loading = false;
					// 见 openFilter：筛选条件在请求途中被确认时，这里补一次按新条件的重载
					if (this._filterReloadPending) {
						this._filterReloadPending = false;
						this.reloadProducts();
					}
				} else this.loadingMore = false;
			}
		},
		handleOwnerProductAction(payload) {
			if (!payload || !payload.productId) return;
			const id = String(payload.productId);
			if (payload.type === 'delete') {
				this.products = this.products.filter(item => getProductId(item) !== id);
				this.recordShopProductDeletion(id);
				return;
			}
			const index = this.products.findIndex(item => getProductId(item) === id);
			if (index < 0) return;
			const patch = payload.patch || {};
			// 只更新字段、不本地挪位置：顺序交给服务端，避免商品瞬间跳到列表首位造成画面突变
			const next = this.products.slice();
			next.splice(index, 1, { ...next[index], ...patch });
			this.products = next;
			// 置顶/取顶（patch 里带 isPinned）都按服务端顺序静默重排，并保持当前滚动位置
			if (Object.prototype.hasOwnProperty.call(patch, 'isPinned')) {
				this.resortProductsSilently();
				return;
			}
			if (payload.resortFromServer) this.resortProductsSilently();
		},
		/* ===== 时间组批量操作（店主：批量编辑 / 批量分享；他人：批量转存 / 自动转存 / 批量分享） ===== */
		// 当前可见时间组的商品 id（与 tab 过滤后的列表一致）
		getBatchActionProductIds() {
			const ids = (this.visibleProducts || [])
				.map(item => getProductId(item))
				.filter(Boolean);
			return Array.from(new Set(ids));
		},
		// 与商品列表子组件同款登录拦截：未登录先提示，再跳登录页
		ensureBatchActionLogin() {
			if (uni.getStorageSync('token')) return true;
			uni.showToast({ title: '请先登录', icon: 'none', duration: 2000 });
			setTimeout(() => {
				uni.navigateTo({ url: '/subpages/login/login' });
			}, 1200);
			return false;
		},
		buildActionUrl(path, params = {}) {
			const query = Object.keys(params)
				.filter(key => params[key] !== undefined && params[key] !== null && params[key] !== '')
				.map(key => `${key}=${encodeURIComponent(params[key])}`)
				.join('&');
			return query ? `${path}?${query}` : path;
		},
		// 批量编辑：跳批量管理页（与店铺页 user.vue#handleBatch 同一入口口径，按 userId 拉全店商品）
		goBatchEditAction() {
			if (!this.ensureBatchActionLogin()) return;
			uni.navigateTo({
				url: this.buildActionUrl('/subpages/shop/batchProduct/batchProduct', {
					userId: this.userId
				})
			});
		},
		// 批量转存：写预选数据后跳转（与定位弹窗 / 日期行分享同一套协议）
		goBatchTransferAction() {
			if (!this.ensureBatchActionLogin()) return;
			const productIds = this.getBatchActionProductIds();
			if (!productIds.length) {
				uni.showToast({ title: '该时间组暂无商品', icon: 'none' });
				return;
			}
			if (!saveTimelineTransferPreselect({ userId: this.userId, productIds })) {
				uni.showToast({ title: '转存数据准备失败', icon: 'none' });
				return;
			}
			uni.navigateTo({
				url: this.buildActionUrl('/subpages/shop/batchTransfer/batchTransfer', {
					userId: this.userId,
					preselect: 1
				})
			});
		},
		// 自动转存：与店铺页同参数口径（源店铺 id + 名称）
		goAutoTransferAction() {
			if (!this.ensureBatchActionLogin()) return;
			const owner = this.resolveCoverOwner();
			const shopName = owner && owner.nickname && owner.nickname !== '店主' ? owner.nickname : '';
			uni.navigateTo({
				url: this.buildActionUrl('/subpages/shop/autoTransfer/autoTransfer', {
					sourceShopId: this.userId,
					sourceShopName: shopName
				})
			});
		},
		// 批量分享：预选上限 60（与批量分享页一致）
		goBatchShareAction() {
			if (!this.ensureBatchActionLogin()) return;
			const productIds = this.getBatchActionProductIds().slice(0, MAX_BATCH_SHARE_SELECTION);
			if (!productIds.length) {
				uni.showToast({ title: '该时间组暂无商品', icon: 'none' });
				return;
			}
			if (!saveBatchShareSelection({ userId: this.userId, productIds })) {
				uni.showToast({ title: '分享数据准备失败', icon: 'none' });
				return;
			}
			uni.navigateTo({
				url: this.buildActionUrl('/subpages/shop/batchShare/batchShare', {
					userId: this.userId,
					prefill: 1
				})
			});
		},
		// 防抖重建分享封面：列表变化频繁，等稳定后再绘制
		scheduleBuildShareCover() {
			// - 列表已变化：立即废弃上一组的绘制结果，避免分享时先拿到旧封面
			this.shareCoverPath = '';
			this._shareCoverRequestId = (this._shareCoverRequestId || 0) + 1;
			this._shareCoverPromise = null;
			this._shareCoverKey = '';
			if (this.shareCoverTimer) clearTimeout(this.shareCoverTimer);
			this.shareCoverTimer = setTimeout(() => {
				this.shareCoverTimer = null;
				this.buildShareCover();
			}, SHARE_COVER_BUILD_DELAY);
		},
		// 封面卡片上的分享者信息：商品带发布者字段时优先用，取不到就退回纯图版式
		resolveCoverOwner() {
			const anchor = this.visibleProducts[0] || this.products[0] || {};
			const nickname = anchor.userNickname || anchor.nickname || anchor.shopName || anchor.ownerNickname || '';
			const rawAvatar = anchor.userAvatar || anchor.avatarUrl || anchor.avatar
				|| anchor.shopLogo || anchor.ownerAvatar || anchor.avatarName || '';
			return {
				nickname: String(nickname || '店主').trim(),
				avatar: rawAvatar ? (normalizeImageUrl(rawAvatar, uploadUrl) || String(rawAvatar)) : ''
			};
		},
		// 用 canvas 把前 N 件商品主图合成 5:4 的分享卡片封面
		buildShareCover() {
			// 封面素材是后端的原始路径，必须先补成完整地址，getImageInfo 才下载得下来
			const urls = this.coverSourceUrls
				.map(url => normalizeImageUrl(url, uploadUrl) || url)
				.filter(Boolean);
			if (!urls.length) {
				this.shareCoverPath = '';
				return Promise.resolve('');
			}
			const owner = this.resolveCoverOwner();
			const stats = this.shareCoverStats;
			const coverKey = [
				urls.join('\n'),
				owner.nickname,
				owner.avatar,
				stats.map(item => `${item.label}:${item.value}`).join('|')
			].join('\n');
			if (this._shareCoverPromise && this._shareCoverKey === coverKey) return this._shareCoverPromise;

			const requestId = (this._shareCoverRequestId || 0) + 1;
			this._shareCoverRequestId = requestId;
			this._shareCoverKey = coverKey;
			// - canvas 只允许串行绘制；新请求排在旧请求之后，列表已变化时旧请求会直接跳过
			const previous = this._shareCoverQueue || Promise.resolve();
			const promise = previous.then(async () => {
				if (requestId !== this._shareCoverRequestId) return '';
				try {
					const coverPath = await drawShareCover({
						canvasId: SHARE_COVER_CANVAS_ID,
						scope: this,
						urls,
						avatar: owner.avatar,
						nickname: owner.nickname,
						stats
					});
					if (requestId !== this._shareCoverRequestId) return '';
					this.shareCoverPath = coverPath;
					return coverPath;
				} catch (error) {
					console.warn('[日期商品] 分享封面生成失败', error);
					if (requestId === this._shareCoverRequestId) this.shareCoverPath = '';
					return '';
				}
			});
			this._shareCoverPromise = promise;
			this._shareCoverQueue = promise.then(() => undefined);
			promise.then(coverPath => {
				if (!coverPath && this._shareCoverPromise === promise) {
					this._shareCoverPromise = null;
					this._shareCoverKey = '';
				}
			});
			return promise;
		},
		// APP/H5 端右上角分享入口：open-type=share 仅小程序生效，
		// 这里复用 onShareAppMessage 的同款分享数据（时间组路径 + from=share + fx_user_id）发小程序卡片
		handleAppShareEntry() {
			const base = {
				title: this.collectionMode === 'pinned' ? '置顶商品' : this.shareCardTitle,
				path: appendFxUserId(buildShareShopUrl('/subpages/user/dateProducts', {
					userId: this.userId || '',
					date: this.dateValue,
					mode: this.collectionMode === 'pinned' ? 'pinned' : '',
					title: this.dateValue ? this.dateValue.slice(5).replace('-', '/') : '',
					sortType: this.sortType || '',
					newCount: this.shareStats.newCount,
					hotCount: this.shareStats.hotCount,
					shopLink: getShareShopLink(),
					from: 'share'
				})),
				imageUrl: this.shareCoverPath
					|| normalizeImageUrl(this.coverSourceUrls[0], uploadUrl)
					|| '/static/logo.jpg'
			};
			const doShare = (imageUrl) => shareMiniProgramToWeChatFriend({
				title: base.title,
				summary: base.title,
				imageUrl,
				path: base.path
			}).catch(() => {});
			// 封面现场合成，失败时回落到组内首图兜底值
			Promise.resolve(typeof this.buildShareCover === 'function' ? this.buildShareCover() : '')
				.then(coverPath => doShare(coverPath || base.imageUrl))
				.catch(() => doShare(base.imageUrl));
		},
		recordShopProductDeletion(productId) {
			const id = productId === undefined || productId === null ? '' : String(productId);
			if (!id) return;
			const key = '__shop_product_change__';
			try {
				const pending = uni.getStorageSync(key);
				const pendingIds = pending && pending.type === 'delete'
					? (Array.isArray(pending.productIds) ? pending.productIds : [pending.productId])
					: [];
				const productIds = pendingIds
					.concat(id)
					.filter(value => value !== undefined && value !== null && String(value))
					.map(value => String(value))
					.filter((value, index, list) => list.indexOf(value) === index);
				uni.setStorageSync(key, {
					type: 'delete',
					productId: id,
					productIds,
					userId: this.userId,
					updatedAt: Date.now()
				});
			} catch (error) {
				console.warn('[置顶商品] 记录删除状态失败', error);
			}
		},
		applyPendingShopProductDeletion() {
			try {
				const payload = uni.getStorageSync('__shop_product_change__');
				if (!payload || payload.type !== 'delete') return false;
				const productIds = (Array.isArray(payload.productIds)
					? payload.productIds
					: [payload.productId]
				)
					.filter(value => value !== undefined && value !== null && String(value))
					.map(value => String(value));
				if (!productIds.length) return false;
				const deletedIds = new Set(productIds);
				this.products = (this.products || []).filter(item => !deletedIds.has(getProductId(item)));
				// 不在这里消费 storage；返回店铺主页后还需要由 user.vue 同步移除同一商品。
				return true;
			} catch (error) {
				console.warn('[置顶商品] 应用删除状态失败', error);
				return false;
			}
		}
	},
	onLoad(options) {
		const query = options || {};
		// 【修复 2026-10-26｜串店：所有接口报「店铺不存在」】
		//
		// 原行为：
		//   this.fromShare = query.from === 'share' || !!query.shopLink || isShareShopSession();
		//   const session = this.fromShare ? initShareShopSession({ ...query, from: 'share' }) : null;
		//   this.userId = this.decodeQueryValue(query.userId || (session && session.userId));
		// 问题：
		//   第三个条件 isShareShopSession() 只判断 localStorage 里有没有分享会话，**不看本页 URL**。
		//   于是"之前从 A 店分享进来过"的用户，之后直接打开 B 店的普通链接（如 ?userId=1473）
		//   也会被判为分享态；而 initShareShopSession 在没有 url shopLink 时会沿用缓存旧值
		//   （utils/shareShopSession.js: shopLink = options.shopLink || current.shopLink），
		//   把 A 店的 shopLink 当成当前店铺 → 公开接口按错误 shopLink 查 → 全部 404「店铺不存在」。
		//   旧库里 A 店恰好存在，所以只表现为"商品不对"；换成 mock 数据后 A 店不存在，才暴露成报错。
		//
		// 改法（与 subpages/productList/productList.vue:1964 的既有修复同一口径）：
		//   只认**本页 URL 是否真的带了分享参数**（from=share 或 shopLink）。
		//   缓存会话不再单独构成"进入分享态"的理由，避免上次访问的店铺被当成当前店铺。
		//
		// 影响与边界：
		//   ① 真正的分享链接（带 from=share&shopLink=xxx）行为完全不变；
		//   ② 仅带 userId 的普通链接（?userId=1473）回到非分享态，走登录接口 /product/user/{id}，
		//      与改动前"没有缓存时"的行为一致；
		//   ③ 下面 userId 的取值仍优先用 URL，session 只作为兜底（分享链接一定同时带 userId，
		//      见 onShareAppMessage 里 buildShareShopUrl 的参数），不会因为不再读缓存而丢 userId。
		this.fromShare = query.from === 'share' || !!query.shopLink;
		// 【修复 2026-10-26 配套】不让缓存里"别的店铺"的 shopLink 粘到本页。
		//
		// 为什么必须处理：initShareShopSession 在 options 没带 shopLink 时，
		//   会用 current.shopLink（上一次访问的店铺）顶上
		//   （utils/shareShopSession.js: shopLink = normalizeValue(options.shopLink) || normalizeValue(current.shopLink)）。
		//   本页后续多处通过 getShareShopLink() 直接读会话（图搜、统计、分享卡片），
		//   一旦旧值残留就会继续串店。所以进入分享态但 URL 没带 shopLink 时，先把会话清掉再重建。
		// 注意：不能用 updateShareShopSession({ shopLink: '' }) 来清 ——
		//   该函数会把空值字段从 patch 里删掉（不改原值），传空串等于什么都没做（见 shareShopSession.js:40-42）。
		// 边界：真正带 shopLink 的分享链接不会走到 clear，行为不变。
		if (this.fromShare && !query.shopLink) {
			clearShareShopSession();
		}
		const session = this.fromShare ? initShareShopSession({ ...query, from: 'share' }) : null;
		this.userId = this.decodeQueryValue(query.userId || (session && session.userId));
		this.collectionMode = query.mode === 'pinned' ? 'pinned' : 'date';
		this.dateValue = this.decodeQueryValue(query.date);
		this.sortType = this.decodeQueryValue(query.sortType);
		this.shareStats = {
			newCount: Number(this.decodeQueryValue(query.newCount)) || 0,
			hotCount: Number(this.decodeQueryValue(query.hotCount)) || 0
		};
		const title = this.decodeQueryValue(query.title) || (this.collectionMode === 'pinned' ? '置顶' : (this.dateValue || '日期商品'));
		uni.setNavigationBarTitle({ title });
		this.fetchProducts(true);
		this.loadShareStats();
	},
	onShow() {
		this.applyPendingShopProductDeletion();
		// 甲方需求（一-1-4 第③点）：从图搜结果页返回时，把那边改过的筛选条件读回来。
		// 只有真的变了才合并 + 重载，避免每次 onShow 都白刷一次列表。
		this.applyBridgedImageSearchFilter();
	},
	onUnload() {
		if (this.shareCoverTimer) {
			clearTimeout(this.shareCoverTimer);
			this.shareCoverTimer = null;
		}
	},
	onPullDownRefresh() {
		this.fetchProducts(true).finally(() => uni.stopPullDownRefresh());
	},
	onShareAppMessage(res) {
		// #ifdef MP-WEIXIN
		// 分享面板（ProductSharePanel）内的 button open-type=share 触发时 target 上没有
		// dataset.item，用面板当前商品（pageShareItem）构造单商品分享，否则会错误落到底部的
		// 时间组整体分享，表现为"面板预览有封面、发送后卡片封面变成时间组封面/没有封面"。
		if (res && res.from === 'button' && this.pageShareItem) {
			return this.buildItemShareMessage(this.pageShareItem);
		}
		if (res && res.from === 'button' && res.target && res.target.dataset && res.target.dataset.item) {
			return this.buildItemShareMessage(res.target.dataset.item);
		}
		// #endif
		// 2026-10-25 变更：分享出去的日期要跟随当前筛选区间，而不是页面原始 dateValue。
		// 原因：getSharePath/onShareAppMessage 表达的是"我现在看到的这批商品"，
		//   用户把区间改成 10-01~10-24 后分享，接收方点开却只看到原来那一天，两边内容对不上。
		// 兼容性：目标页 onLoad 只认单个 date（dateValue），所以：
		//   ① 单日区间 → date=该日，行为与改动前完全一致；
		//   ② 跨区间 → date 传开始日（保证接收方能进到一个有数据的页面），
		//      额外带上 startTime/endTime 两个参数，由 dateProducts 后续版本按需读取；
		//      当前版本未读取这两个参数，属"向后兼容的多带参数"，不影响老逻辑。
		const shareStart = this.dateFilterStart || '';
		const shareEnd = this.dateFilterEnd || '';
		const shareDate = shareStart || shareEnd || this.dateValue || '';
		const shareDateTitle = shareDate ? shareDate.slice(5).replace('-', '/') : '';
		const base = {
			title: this.collectionMode === 'pinned' ? '置顶商品' : this.shareCardTitle,
			path: appendFxUserId(buildShareShopUrl('/subpages/user/dateProducts', {
				userId: this.userId || '',
				date: shareDate,
				mode: this.collectionMode === 'pinned' ? 'pinned' : '',
				title: this.collectionMode === 'pinned' ? '置顶' : shareDateTitle,
				sortType: this.sortType || '',
				newCount: this.shareStats.newCount,
				hotCount: this.shareStats.hotCount,
				// 跨区间时额外带上，供后续版本还原筛选区间；单日时与 date 相同，冗余无害
				startTime: shareStart && shareStart !== shareEnd ? shareStart : '',
				endTime: shareEnd && shareStart !== shareEnd ? shareEnd : '',
				// 【修复 2026-10-26｜串店】分享卡片路径里的 shopLink 只认属于本店的会话值。
				// 为空时 buildShareShopUrl 只带 userId，接收方按 userId 口径进店，不会串到别的店铺。
					shopLink: this.getOwnerShareShopLink(),
					from: 'share'
			})),
			// - 同步兜底：现场合成还没回来时先用组内首图，原始路径需补全域名
			imageUrl: this.shareCoverPath
				|| normalizeImageUrl(this.coverSourceUrls[0], uploadUrl)
				|| '/static/logo.jpg'
		};
		// 微信的 promise 字段最多等 3 秒，超时自动沿用上面的兜底值。
		return {
			...base,
			promise: this.buildShareCover().then(coverPath => ({
				title: base.title,
				path: base.path,
				imageUrl: coverPath || base.imageUrl
			}))
		};
	}
};
</script>

<style lang="scss" scoped>
.date-products-page {
	height: 100vh;
	background: #ffffff;
	display: flex;
	flex-direction: column;
}

.date-toolbar {
	padding: 18rpx 28rpx 12rpx;
	display: flex;
	align-items: center;
	gap: 18rpx;
}

/* 筛选入口（与店铺页 user.vue 同款）：上图标 + 下文字，固定宽度不参与搜索框的伸缩 */
.date-filter-entry {
	width: 62rpx;
	flex-shrink: 0;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	gap: 4rpx;
	color: #30343b;
}

.date-filter-entry__icon {
	width: 32rpx;
	height: 32rpx;
	display: block;
}

.date-filter-entry__label {
	font-size: 20rpx;
	line-height: 24rpx;
	color: #30343b;
	white-space: nowrap;
}

/* 已选筛选条件：文字/图标统一高亮，提示当前列表被过滤过 */
.date-filter-entry--active .date-filter-entry__label {
	color: #11C784;
	font-weight: 500;
}

.date-search {
	height: 60rpx;
	flex: 1;
	padding: 0 18rpx;
	box-sizing: border-box;
	display: flex;
	align-items: center;
	gap: 12rpx;
	background: #f5f6f8;
	border-radius: 30rpx;
	color: #3f4650;
}

.date-search input {
	flex: 1;
	min-width: 0;
	font-size: 24rpx;
}

.date-search-camera {
	width: 48rpx;
	height: 48rpx;
	margin-right: -8rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	flex-shrink: 0;
}

.date-search-camera:active {
	opacity: 0.62;
}

.date-search-action {
	font-size: 24rpx;
	color: #30343b;
}

.date-tabs {
	height: 76rpx;
	padding: 0 34rpx;
	display: flex;
	align-items: center;
	justify-content: space-between;
	border-bottom: 1rpx solid #f1f2f4;
}

.date-tab {
	height: 76rpx;
	padding: 0 10rpx;
	box-sizing: border-box;
	display: flex;
	align-items: center;
	position: relative;
	font-size: 25rpx;
	color: #969ba4;
}

.date-tab--active {
	color: #20242a;
	font-weight: 600;
}

.date-tab--active::after {
	content: '';
	position: absolute;
	left: 50%;
	bottom: 0;
	width: 42rpx;
	height: 5rpx;
	border-radius: 3rpx;
	background: #31c782;
	transform: translateX(-50%);
}

.date-filter-row {
	margin: 12rpx 28rpx 8rpx;
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 16rpx;
}

/* 左侧「筛选上下文 + 批量操作」整体占满剩余宽度，分享图标固定在最右 */
.date-filter-main {
	flex: 1;
	min-width: 0;
	display: flex;
	align-items: center;
	gap: 12rpx;
}

.date-filter-chip {
	flex-shrink: 1;
	min-width: 0;
	overflow: hidden;
	white-space: nowrap;
	text-overflow: ellipsis;
	padding: 7rpx 18rpx;
	border-radius: 22rpx;
	background: #f5f6f8;
	font-size: 22rpx;
	line-height: 30rpx;
	color: #8c929d;
}

/* 批量操作按钮（店主 / 他人视角共用）。口径同列表行内操作按钮（components/DynamicList .interaction_btn）：
   51rpx 高描边小胶囊 + 图标 + 20rpx 文字，常规操作青绿、分享类橙色 */
.date-batch-actions {
	margin-left: auto;
	display: flex;
	align-items: center;
	gap: 8rpx;
	flex-shrink: 0;
}

.date-batch-btn {
	height: 53rpx;
	padding: 0 12rpx;
	box-sizing: border-box;
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 8rpx;
	border: 1rpx solid #5bc8cf;
	border-radius: 100vh;
	background-color: #e8f7f8;
	color: #5bc8cf;
	font-size: 20rpx;
	white-space: nowrap;
}

.date-batch-btn--share {
	color: orange;
	border-color: orange;
	background-color: rgba(255, 166, 0, 0.2);
}

.date-batch-btn:active {
	opacity: 0.7;
}

/* 分享入口：把当前时间组的商品分享出去 */
.date-share-entry {
	flex-shrink: 0;
	width: 64rpx;
	height: 64rpx;
	margin: 0;
	padding: 0;
	display: flex;
	align-items: center;
	justify-content: center;
	border: 0;
	background: transparent;
	line-height: 1;
}

.date-share-entry::after {
	border: 0;
}

.date-share-entry:active {
	opacity: 0.6;
}

/* 分享图标：内联 SVG（data URI），不走 uview 图标字体。
   uview 字体是远程 CDN 加载的，share-square 这类字形容易缺字符渲染成空白。 */
.date-share-entry__icon {
	width: 40rpx;
	height: 40rpx;
	background-repeat: no-repeat;
	background-position: center;
	background-size: 100% 100%;
	background-image: url("data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCAxMDI0IDEwMjQiPjxwYXRoIGZpbGw9IiMzMDMxMzMiIGQ9Ik03NjkuNTI5IDM2NC41ODZINTcwLjkxN3YzOS43MjRoMTk4LjYxMmMyMS45MzkgMCAzOS43MjIgMTcuNzg0IDM5LjcyMiAzOS43MnY0MzYuOTQ2YzAgMjEuOTM5LTE3Ljc4NCAzOS43MjQtMzkuNzIyIDM5LjcyNEgyNTMuMTM4Yy0yMS45MzkgMC0zOS43Mi0xNy43ODYtMzkuNzItMzkuNzI0VjQ0NC4wMzFjMC0yMS45MzcgMTcuNzgyLTM5LjcyIDM5LjcyLTM5LjcySDQ1MS43NXYtMzkuNzI0SDI1My4xMzhjLTQzLjg3NSAwLTc5LjQ0NSAzNS41NjktNzkuNDQ1IDc5LjQ0NXY0MzYuOTQ2YzAgNDMuODc1IDM1LjU2OSA3OS40NDUgNzkuNDQ1IDc5LjQ0NWg1MTYuMzkxYzQzLjg3NyAwIDc5LjQ0NS0zNS41NjkgNzkuNDQ1LTc5LjQ0NVY0NDQuMDMxYy0wLjAwMS00My44NzUtMzUuNTY4LTc5LjQ0NS03OS40NDUtNzkuNDQ1eiBtLTM4OC43LTEyMi4xNTRMNDkxLjQ3MiAxMzEuNzl2MzcxLjgyNWMwIDEwLjk3MSA4Ljg5MiAxOS44NjEgMTkuODYzIDE5Ljg2MSAxMC45NjcgMCAxOS44NTktOC44OSAxOS44NTktMTkuODYxVjEzNC4wNjNsMTA4LjE0IDEwOC4zNTNhMTkuNzk4IDE5Ljc5OCAwIDAgMCAxNC4wNjIgNS44MzcgMTkuODI2IDE5LjgyNiAwIDAgMCAxNC4wMjQtNS43OTljNy43NzgtNy43NTggNy43NzgtMjAuMzI4IDAuMDM4LTI4LjA4OEw1MjQuMjk5IDcwLjkxOWExOS44MTQgMTkuODE0IDAgMCAwLTE0LjA0Mi01LjgzOWgtMC4wMmExOS44NDUgMTkuODQ1IDAgMCAwLTE0LjA0IDUuODE3TDM1Mi43NDQgMjE0LjM0OGMtNy43NTggNy43NTgtNy43NTggMjAuMzI4IDAgMjguMDg0IDcuNzYgNy43NjIgMjAuMzI4IDcuNzYyIDI4LjA4NSAweiIvPjwvc3ZnPg==");
}

/* 分享封面合成画布：移出可视区，只参与绘制 */
.date-share-canvas {
	position: fixed;
	left: -9999px;
	top: 0;
	z-index: -1;
}

.date-products-scroll {
	flex: 1;
	min-height: 0;
	box-sizing: border-box;
	padding: 16rpx 24rpx 40rpx;
}

.date-state {
	min-height: 300rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 12rpx;
	font-size: 24rpx;
	color: #8c929d;
}

.date-state--empty {
	color: #a4a8af;
}

.date-list-footer {
	padding: 28rpx 0 20rpx;
	text-align: center;
	font-size: 22rpx;
	color: #b0b3b8;
}

</style>
