	<template>
	<view class="container search-surface" :class="searchSurfaceClass">
		<!-- 【2026-10-30 还原｜甲方要求「先还原，先不做」】需求三-9 子项
		     「列表头部复用店铺装修头部样式」已整体撤回，本页不再渲染：
		       · 自绘导航栏 .page-navbar（原 2026-10-23 新增，配合 pages.json navigationStyle=custom）
		       · 店铺装修门头（ShopDecorateView 组件，只传 sign-board、module-list 传空的那一版）
		       · 无门头时的 .page-navbar-placeholder 顶部占位
		     原因：甲方决定该子项暂不做，且要求三端表现一致；页首因此回到
		     「原生导航栏 + 搜索/筛选工具条」的原样，与 2026-10-23 之前逐行一致。
		     保留说明以便日后重启：门头数据来自公开接口 GET /public/shop/{shopLink} 的
		     signBoard 字段（该字段后端仍在，只是本页不再消费）。 -->

		<!-- 页面骨架与「日期商品」页（时间组，subpages/user/dateProducts）保持一致 -->
		<view class="date-toolbar">
			<view class="date-search">
				<u-icon name="search" size="28" color="#a0a4ab"></u-icon>
				<input v-model="searchText" confirm-type="search" placeholder="标题/搜索码/货号/条形码" @confirm="doSearch" />
				<u-icon v-if="searchText" name="close" size="22" color="#9da2aa" @tap="clearSearch"></u-icon>
				<!-- 相机入口与时间组页一致：跳搜图中心，搜完自动回跳本页（imageSearch=1）展示结果 -->
				<view class="date-search-camera" aria-label="拍摄或选择图片搜索" @tap.stop="openImageSearch">
					<u-icon name="camera" size="30" color="#7d8491"></u-icon>
				</view>
			</view>
			<!-- 2026-10-31 变更：删除「搜索框右侧」的筛选入口（原上图标 + 下文字「筛选」，点击 handleSearch）。
			     原来做什么：夹在搜索框与「搜索」按钮之间，是本页打开筛选弹窗
			     （SearchProductDialog：更新时间/来源/标签）的唯一入口，并按 hasActiveFilter 做高亮。
			     为什么删：甲方要求搜索框右侧只保留「搜索」按钮。
			     改成什么：工具栏变为「搜索框 + 搜索按钮」，搜索框因此获得更多横向空间。
			     后果（已与需求方确认后执行）：本页不再提供筛选弹窗入口，用户无法在本页手动修改
			     更新时间/来源/标签条件；既有条件（URL/分类入口带进来的、以及 searchForm 里的值）
			     仍照常参与请求拼装，只是界面上不能再改。
			     按确认意见，弹窗相关代码（handleSearch、SearchProductDialog 挂载、showSourceFilter /
			     showCategoryFilter、shopCategoryTree 等）一律保留不删；日后若想把入口挂到 tab 栏
			     右侧或别处，把这段 view 加回并指回 handleSearch 即可恢复。 -->
			<view class="date-search-action" @tap="doSearch">搜索</view>
		</view>

		<view class="date-tabs">
			<view v-for="(tab, index) in tabs" :key="tab.value" class="date-tab"
				:class="{ 'date-tab--active': tabIndex === index }" @tap="selectTab(index)">
				{{ tab.label }}
			</view>
		</view>

		<!-- 当前过滤上下文（分类名 / 关键词 / 搜图结果）+ 右上角分享入口（与时间组页同款） -->
		<view class="date-filter-row">
			<view v-if="filterContextText" class="date-filter-chip">
				<text>{{ filterContextText }}</text>
			</view>
			<!-- 分享入口：把当前宝贝页分享出去（点击走页面 onShareAppMessage 的店铺分享配置） -->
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
		<!-- 需求9（甲方 2026-09-30）：搜图没结果时**不换背景**，就在当前页顶上给一条可关闭的提示条。
		     样式沿用首页/搜图中心同一套 .image-search-tip（同一配色，不引入新底色）。 -->
		<view v-if="imageSearchTip" class="image-search-tip">
			<text class="image-search-tip__text">{{ imageSearchTip }}</text>
			<text class="image-search-tip__close" @click="clearImageSearchTip">关闭</text>
		</view>
		<!-- 多图候选：每张图一条，可单张删除、单张重试 -->
		<ImageSearchCandidateTabs
			v-if="imageSearchMode"
			:candidates="imageSearchCandidates"
			:active-index="activeImageSearchCandidateIndex"
			removable
			@select="handleImageSearchCandidateSelect"
			@remove="handleImageSearchCandidateRemove"
		/>
		<view v-if="imageSearchMode && imageSearchBatchNotice" class="image-search-notice">
			<text class="image-search-notice__text">{{ imageSearchBatchNotice }}</text>
			<text v-if="imageSearchHasFailedCandidate" class="image-search-notice__action"
				@click="imageSearchRetryFailedCandidate">重试</text>
		</view>
		<scroll-view scroll-y class="list-scroll" :lower-threshold="200" @scrolltolower="handleScrollLower"
			:scroll-into-view="locateViewId"
			scroll-with-animation
			:refresher-enabled="_refresherEnabled"
			:refresher-triggered="refreshTriggered"
			@refresherrefresh="onScrollViewRefresh">
		<!-- #ifdef APP-PLUS -->
		<view v-if="refreshTriggered" class="app-refresh-indicator">
			<view class="app-refresh-dot"></view>
			<view class="app-refresh-dot"></view>
			<view class="app-refresh-dot"></view>
		</view>
		<!-- #endif -->
			<!-- 加载中状态（仅首次空列表加载） -->
			<view v-if="loading && page === 1 && dynamicList.length === 0" class="loading-container">
				<u-loading mode="circle" size="36" color="#3475f5"></u-loading>
				<text class="loading-text">加载中...</text>
			</view>
			<view v-else-if="showImageSearchEmptyState" class="no-result no-result--image">
				<view class="no-result-title">暂无数据</view>
			</view>
			<!-- 店铺分类无商品：参考店铺页空商品展示 -->
			<view v-else-if="showCategoryEmptyState" class="category-empty-container">
				<u-icon name="file-text" size="72" color="#d6d6d6"></u-icon>
				<text class="category-empty-text">没有更多商品了</text>
			</view>
			<!-- 无结果状态 -->
			<view v-else-if="showNoResult" class="no-result">
				<view class="no-result-title">抱歉，暂时无相关结果</view>
				<view class="no-result-sub">建议换个关键字试试吧~</view>
			</view>
			<!-- 商品列表 -->
			<template v-else>
				<!-- 列表组件已是「日期商品」页同款 list 版式（左日期列 + 右商品行）；
				     visibleProducts 叠加 tab 过滤（小视频/图集为前端过滤），分页仍按 dynamicList 走。 -->
				<ProductList ref="productList" :userId="userId" :dynamicList="visibleProducts"
					:media-tab="activeTabValue"
					:divider-color="searchSurfaceDividerColor" @open-spec="handleOpenSpec"
					@owner-product-action="handleOwnerProductAction"></ProductList>
				<!-- 底部加载更多/到底提示 -->
				<view v-if="dynamicList.length > 0" class="list-footer">
					<view v-if="loadingMore" class="list-footer-loading">
						<u-loading mode="circle" size="28" color="#3475f5"></u-loading>
						<text class="list-footer-text">加载更多...</text>
					</view>
					<text v-else-if="finished && !loading" class="list-footer-text list-footer-text--end">没有更多商品了</text>
					<text v-else class="list-footer-text list-footer-text--hint">上拉加载更多...</text>
				</view>
			</template>
		</scroll-view>
		<!-- 【2026-10-29 修正｜本页有两条入口，筛选弹窗口径不同】
		     本页被两条路径复用，筛选条件必须按入口区分（判定逻辑见 data.filterFromCategoryEntry 注释）：
		       ① 分类入口：店铺分类（components/shopCategory/Category.vue → URL 带 id）、
		          店铺装修小/大分类（店铺页装修模块 → URL 带 category2Id / category1Id）；
		          此时用户是在"浏览某个分类"，弹窗**只保留「更新时间」**。
		       ② 店铺主页搜索框入口（user.vue → performKeywordSearch）：URL 只带 userId + keyword；
		          此时弹窗展示**「更新时间 / 来源 / 标签」**三项完整筛选。
		     实现：show-source / show-category 绑定 computed showSourceFilter / showCategoryFilter；
		     另新增两个 props 把"被浏览店铺"身份传给弹窗，保证「标签」用店铺分类树、
		     「来源」用该店商品来源，而不是登录用户自己的数据：
		       · category-tree=shopCategoryTree（见 loadShopCategoryTree）
		       · shop-user-id=userId / shop-link=pageShopLink（见 SelectSourceDialog 取数逻辑）
		     公共组件的改动都是新增可选 prop，不传即保持原行为（店铺页/时间组页/批量页/搜索页不受影响）。
		     内容筛选已移到「更多应用 → 隐藏设置2」。 -->
		<SearchProductDialog ref="searchProductDialog" :show-source="showSourceFilter"
			:show-category="showCategoryFilter" :category-tree="shopCategoryTree"
			:category-fallback="false" :shop-user-id="userId" :shop-link="pageShopLink"></SearchProductDialog>
		<!-- Vip发布 -->
		<VipRelease ref="vip_release" />



		<!-- 规格选择弹窗 - 置于根级以解决 iOS 兼容性问题 -->
		<SelectSpecDialog ref="selectSpecDialog" :currentProduct="currentSpecProduct"
			@update:current-product="handleUpdateCurrentSpecProduct"></SelectSpecDialog>

		<!-- 页面级分享面板：列表行内「一键分享」时由子组件经 setShareOverlayOpen 触发 -->
		<ProductSharePanel v-model="pageShareOverlayOpen" :product="pageShareItem"
			@close="closePageShareOverlay" />

	</view>
</template>

<script>
import { createHiddenSettings2Mixin } from '@/utils/hiddenSettings2.js';
import { contentFilterParams } from '@/utils/productListQuery.js';
import { createInventoryDisplayPageMixin } from '@/mixins/inventoryDisplayPageMixin.js';
import VipRelease from "@/components/Vip/release";
import ProductList from './components/ProductList/ProductList.vue';
import ImageCardComponent from './components/ProductList/ImageCardComponent.vue';
import SelectSpecDialog from "@/components/SelectSpecDialog/SelectSpecDialog.vue";
import ProductSharePanel from "@/components/ProductSharePanel/ProductSharePanel.vue";
import SearchProductDialog from "@/components/SearchProductDialog/SearchProductDialog.vue";
import ImageSearchCandidateTabs from '@/components/ImageSearchCandidateTabs/ImageSearchCandidateTabs.vue';
// 【2026-10-30 还原】需求三-9 子项「列表头部复用店铺装修头部样式」已撤回，
// 因此这里不再引入：
//   · components/ShopDecorateHeader/ShopDecorateHeader.vue（当初为绕开"微信禁止跨分包引用
//     组件"而复制的主包副本，已随本次还原删除）；
//   · @/utils/navbar 的状态栏/导航栏/胶囊常量（仅自绘导航栏使用，本页已回到原生导航栏）。
// 该子项若重启，需要一并恢复模板里的 .page-navbar 自绘导航栏与 ShopDecorateView 门头组件、
// 以及 pages.json 该页的 navigationStyle=custom（仅 H5）。
import imageSearchMulti from '@/mixins/imageSearchMulti.js';
import { buildImageSearchCacheCandidates } from '@/utils/imageSearchMulti.js';
import { getSearchSurfaceClass, getSearchSurfaceTokens, readSearchSurfaceStyle } from '@/utils/searchSurfaceStyle.js';
	import {
		IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
		IMAGE_SEARCH_BENEFIT_NAME,
		IMAGE_SEARCH_REQUEST_TIMEOUT,
		buildImageSearchFormData,
		// 【2026-10-29 恢复】来源/标签重新参与筛选，toImageSearchFilterCsv 恢复调用
		// （见 getImageSearchSortFilterParams），保证图搜请求与列表请求同一套筛选口径。
		toImageSearchFilterCsv,
		clearImageSearchResult,
		clearImageSearchTip as clearPageImageSearchTip,
		IMAGE_SEARCH_NO_RESULT_TIP,
		showImageSearchTip as showPageImageSearchTip,
		finishImageSearchLoading,
		getImageSearchError,
		getImageSearchResponseError,
		getImageSearchCandidateSelection,
		hasImageSearchResult,
		updateImageSearchCandidateResult,
		normalizeImageSearchResponse,
		readImageSearchResult,
		startImageSearchLoading,
		uploadImageSearchWithRetry,
		writeImageSearchResult,
	} from "@/utils/imageSearch.js";
import baseURL, { uploadUrl } from "@/utils/BaseUrl";
import {
	getCurrentUserId
} from "@/utils/contact.js";
import {
	initShareShopSession,
	updateShareShopSession,
	isGuestShopMode,
	getShareShopLink,
	buildShareShopUrl
} from "@/utils/shareShopSession.js";
import { appendFxUserId, shareMiniProgramToWeChatFriend } from "@/utils/shareUtil.js";
// 右上角转发复用店铺分享的管理端配置（marketing-config/SHARE → shop），与店铺页口径一致
import { loadShareConfig, getShareTitle } from "@/utils/shareConfig.js";
// 商品列表日期行的「时间组转发」：解析 data-item + 异步合成整组封面（与定位弹窗宿主页同款）
import { parseTimelineDateGroupShareItem } from "@/utils/productTimeline.js";
// 商品列表公共方法：与时间组页 / 店铺页 / 搜索页共用同一套解析、合并、分页与 tab 过滤口径
import {
	filterProductListByTab,
	getProductId,
	getProductMediaList,
	isVideoMedia,
	mergeProductListById,
	normalizeProductListResponse,
	PRODUCT_LIST_TABS,
	resolveProductListHasMore,
	// 【2026-10-29 恢复】来源/标签重新参与筛选，toFilterCsv 用于把弹窗多选的
	// 来源/标签数组拼成后端要的逗号 id 串（见 getSourceFilterValue / getCategoryFilterValue）。
	toFilterCsv
} from "@/utils/productListQuery.js";
import { normalizeImageUrl } from "@/utils/imageUrl.js";
// 单商品分享封面的视频截帧（与分享面板/海报/时间组页共用同一套口径）
import { generateVideoCoverUrl } from "@/components/PosterCanvas/services/shareUtils.js";
import { withAsyncShareCover } from "@/utils/shareCover.js";
// import { nextTick } from "vue/types/umd";
export default {
	mixins: [createHiddenSettings2Mixin(function () { return this.refreshData(); }), imageSearchMulti, createInventoryDisplayPageMixin(function () { return this.userId ? [this.userId] : (this.dynamicList || []).map(item => item.createUserId || item.userId) })],
	/**
	 * 一键分享（列表行内「一键分享」）交给页面级的 ProductSharePanel 承载。
	 *
	 * 与店铺页 subpages/user/user.vue 同口径：列表子组件里已删除自带的分享弹窗，
	 * 只通过 inject 拿到的 setShareOverlayOpen 把「要分享哪个商品」抛给页面
	 * （见子组件 watch showSharePopup）。之前本页没有 provide，注入为 null，
	 * 点「一键分享」就只是把 showSharePopup 置 true、什么都不发生。
	 */
	provide() {
		return {
			setShareOverlayOpen: (payload) => {
				this.pageShareOverlayOpen = !!(payload && payload.open);
				this.pageShareItem = (payload && payload.item) || null;
			}
		};
	},
	components: {
		VipRelease,
		ProductList,
		ImageCardComponent,
		SelectSpecDialog,
		ProductSharePanel,
		// 【2026-10-30 还原】原此处注册 ShopDecorateView（需求三-9 子项「列表头部复用装修门头」），
		// 该子项已按甲方要求撤回，组件注册一并移除。
		SearchProductDialog,
		ImageSearchCandidateTabs
	},
	data() {
		return {
			currentUserId: getCurrentUserId(),
			userId: null,
			fromShare: false,
			shareShopLink: "",
			// 【2026-10-30 还原】以下三个状态原为需求三-9 子项「列表头部复用店铺装修头部样式」服务，
			// 该子项已撤回，状态一并删除（避免留下永不更新的死数据）：
			//   · decorateReady / decorateSignBoard：门头是否就绪 + 门头招牌配置；
			//   · shopPublicInfo：公开店铺主页数据，仅供门头取昵称/头像/VIP/统计；
			//   · statusBarHeight / navbarNavbarHeight / navbarPaddingY / capsuleWidth /
			//     capsuleHeight / hasCapsule：自绘导航栏的尺寸常量（本页已回到原生导航栏）。
			isFirstLoad: true,
			latestImageSearchRequestId: 0,
			imageSearchTrace: null,
			latestTextRequestId: 0,
			sortType: "comprehensive",
			// 顶部 tab 与「日期商品」页一致：全部/上新/小视频/图集；小视频/图集为前端过滤
			tabIndex: 0,
			tabs: PRODUCT_LIST_TABS.map((tab) => ({ ...tab })),
			// 入口参数 title（分类名等），用于 chip 展示当前过滤上下文
			pageTitle: '',
			searchText: "",
			groupedProducts: [],
			dynamicList: [],
			SecondCategoryId: null,
			// 【2026-10 新增｜大分类入口】URL 参数 category1Id（店铺装修/分类页的一级分类）。
			// 背景：商品只挂"二级分类"，一级分类从来没有被挂到商品上，
			// 因此在后端加上"一级分类展开为自身+全部子分类"之前，把 category1Id 当二级分类下发必然查到空。
			// 现在后端已支持展开，本页只需把它作为分类筛选值下发即可（见 getCategoryFilterValue）。
			// 与 SecondCategoryId 分开存放：SecondCategoryId 是 URL 的 id 参数（分类页自身二级分类），
			// 两者的优先级、空态判定和标题来源都不同，混用一个字段会互相覆盖。
			Category1Id: null,
			/**
			 * 【2026-10-29 新增｜两条入口的筛选口径不同，必须先判定入口再决定弹窗内容】
			 *
			 * <p>本页有两条进入路径，需求对筛选弹窗的要求不一样：</p>
			 * <ul>
			 *   <li><b>分类入口</b>：店铺分类组件（URL 带 id）、店铺装修小分类/大分类
			 *       （URL 带 category2Id / category1Id）—— 用户是在"浏览某个分类"，
			 *       弹窗只保留「更新时间」，来源/标签隐藏；</li>
			 *   <li><b>店铺主页搜索框入口</b>：店铺页 user.vue 的搜索框跳转（URL 只带 userId + keyword）
			 *       —— 弹窗展示「更新时间 / 来源 / 标签」三项。</li>
			 * </ul>
			 *
			 * <p><b>为什么在 onLoad 里一次性固化、而不是用 computed 实时判断</b>：
			 * 本页确认筛选后会把 SecondCategoryId 置空（原有逻辑，见 handleSearch），
			 * 若实时判断，第二次打开弹窗时入口就被判成"搜索入口"，弹窗会突然多出两块，
			 * 用户看到的条件集合前后不一致。</p>
			 *
			 * <p>值为 true 时：弹窗隐藏来源/标签（showSourceFilter/showCategoryFilter 为 false），
			 * 并且来源/标签条件一律不下发（见 getSourceFilterValue / getCategoryFilterValue /
			 * buildProductListParams / getImageSearchSortFilterParams），保证"界面不显示 = 参数不生效"。</p>
			 */
			filterFromCategoryEntry: false,
			/**
			 * 【2026-10-29 新增｜「标签」筛选必须用被浏览店铺的分类，而不是登录用户自己的分类】
			 *
			 * <p>问题：SearchProductDialog 在父级没传 category-tree 时会回退请求
			 * {@code /product/category/level/2}，后端按 token 的登录用户查询 → 弹窗里列的是
			 * <b>用户自己的</b>二级分类。访客在别人店铺里选中后，拿自己的分类 id 去匹配这家店的商品，
			 * 基本必然筛空。</p>
			 *
			 * <p>现在本页自己拉「被浏览店铺」的分类树传进去，与店铺页 user.vue 同一口径：</p>
			 * <ul>
			 *   <li>分享/访客浏览（shareShopBrowseMode 且拿到 shopLink）→
			 *       {@code /public/shop/{shopLink}/categories}（公开接口，匿名可读）；</li>
			 *   <li>其它（店主/登录态，只有 userId）→ {@code /product/category/{userId}/tree}（需登录）。</li>
			 * </ul>
			 * <p>分类入口模式下弹窗不显示「标签」，因此不拉（见 loadShopCategoryTree 的提前返回）。</p>
			 */
			shopCategoryTree: [],
			/** 店铺分类树是否正在请求：避免连点筛选时并发拉多次 */
			shopCategoryTreeLoading: false,
			page: 1,
			size: 50,
			hasMore: true,
			finished: false,
			loadingMore: false,
			priceAscending: true,
			loading: false,
				imageSearchMode: false,
				imageSearchFilePath: "",
				// 从缓存恢复过上一轮结果：下一次选图替换它，之后的（多张）选择累加
				imageSearchCandidateSetRestored: false,
				// 商品列表复用的「动态界面」表面：动态风格(style2) / 经典风格(style1，读不到时兜底)
				searchSurfaceStyle: readSearchSurfaceStyle(),
				imageSearchTotal: 0,
				totalCount: 0,
				imageSearchPageSize: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
				imageSearchCandidates: [],
				activeImageSearchCandidateIndex: -1,
				imageSearchCandidateFallbackItems: [],
				imageSearchCandidateBaseMeta: {},
				candidateSearchLoading: false,
				// 需求9（甲方 2026-09-30）：搜图「没结果」时留在当前背景上显示的提示条。
				// Vue2 对未声明属性赋值不具响应性，这两个字段必须在这里声明。
				imageSearchTip: "",
				imageSearchTipTimer: null,
			searchForm: {
				startTime: "",
				endTime: "",
				sourceList: [],
				// 来源用户 id 列表：buildProductListParams 会把它作为 sourceUserId 传给后端；
				// 先在 data 里声明，避免 Vue2 下后续赋值不具响应性。
				sourceUserId: [],
				categoryList: [],
			},
			currentSpecProduct: null,
			productSearchCache: {},
			locateViewId: '',
			// 页面级分享面板（列表行内「一键分享」触发，见 provide 与子组件 watch showSharePopup）
			pageShareOverlayOpen: false,
			pageShareItem: null,
		};
	},
	computed: {
		/**
		 * 2026-10-31 变更：此处原有 hasActiveFilter / filterIconSrc 两个计算属性，已删除。
		 * 原来做什么：hasActiveFilter 判断「日期/来源/标签是否有值」，用于给搜索框右侧的
		 *   筛选入口做绿色高亮（曾于 2026-10-29 把 sourceList/categoryList 一并计入）；
		 *   filterIconSrc 按该状态返回灰色/高亮筛选图标。
		 * 为什么删：该筛选入口已按需求从模板移除，本页再无使用方（已全量检索确认）；留着就是
		 *   永不执行的死代码，容易让人误以为界面上还存在“已筛选中”的状态提示。
		 * 副作用：无。筛选条件是否生效只取决于 searchForm 与 contentFilterParams /
		 *   buildSearchParams 的拼装，与这两个纯展示用的计算属性无关。
		 * 注意：紧随其后的 showSourceFilter / showCategoryFilter **不属于**本次删除范围——
		 *   它们是 SearchProductDialog 的 props，弹窗代码按确认意见整体保留，未随入口一起下线。
		 * 【2026-11-01 合并 master 结论】master 侧把 hasActiveFilter 改成"含 contentFilterParams(hiddenSettings2)"
		 *   以配合「内容筛选迁移到隐藏设置2」，但那是给"筛选入口高亮"用的；本页模板里该入口已按需求删除，
		 *   合并结果中没有任何地方读它（已全量检索），故仍取"删除"这一侧，不保留死代码。
		 *   内容筛选本身不受影响：仍由 buildSearchParams 里的 contentFilterParams(this.hiddenSettings2) 生效。
		 */
		/**
		 * 【2026-10-29 新增】筛选弹窗是否展示「来源」/「标签」区块。
		 *
		 * 两条入口共用本页，口径不同（见 data.filterFromCategoryEntry）：
		 *   · 分类入口（URL 带 id / category2Id / category1Id）：只保留「更新时间」→ 两者 false；
		 *   · 店铺主页搜索框入口：三项全展示 → 两者 true。
		 *
		 * 传给公共组件 SearchProductDialog 的 show-source / show-category props。
		 * 组件侧在隐藏区块时会在 open() 里清空对应字段（sourceList/sourceUserId/categoryList），
		 * 因此这里返回 false 时也不会出现"看不见却被筛"的残留条件。
		 */
		showSourceFilter() {
			return !this.filterFromCategoryEntry;
		},
		showCategoryFilter() {
			return !this.filterFromCategoryEntry;
		},
		/** 当前顶部 tab 值（all/new/video/album）：传给列表组件驱动视频/图集网格版式 */
		activeTabValue() {
			const tab = this.tabs[this.tabIndex];
			return tab ? tab.value : 'all';
		},
		/** tab 过滤后的展示列表：小视频/图集为前端过滤（与「日期商品」页同口径），分页仍按全量列表走 */
		visibleProducts() {
			return filterProductListByTab(this.dynamicList, this.activeTabValue);
		},
		/** chip 展示的当前过滤上下文（分类名 / 关键词 / 搜图结果）；无上下文时隐藏该行 */
		filterContextText() {
			if (this.imageSearchMode) return '以图搜图结果';
			if (this.pageTitle) return this.pageTitle;
			return this.getNormalizedSearchText() || '';
		},
		// 【2026-10-30 还原】需求三-9 子项「列表头部复用店铺装修头部样式」已按甲方要求撤回，
		// 以下计算属性随门头/自绘导航栏一并删除（原逻辑可从提交 6b09fad6 取回）：
		//   · navbarStyle/navbarRowStyle/navbarPlaceholderStyle/navbarTitle：自绘导航栏样式与标题；
		//   · navbarLightContent/hasDecorateBg：门头底色相关的白字/兜底判断；
		//   · decorateUserInfo：传给门头组件的店主信息（昵称/头像/VIP/统计）。
		/** 当前生效风格对应的表面类名（页面底色 / 卡片间隙 / 分隔线同源） */
		searchSurfaceClass() {
			return getSearchSurfaceClass(this.searchSurfaceStyle);
		},
		/** 分组分隔线颜色跟随风格：动态风格用底色（不出现灰色缝），经典风格用浅灰线 */
		searchSurfaceDividerColor() {
			return getSearchSurfaceTokens(this.searchSurfaceStyle).divider;
		},
		isCheckedAll() {
			return this.groupedProducts.every((item) => item.isChecked);
		},
		checkedProducts() {
			return this.groupedProducts.filter((item) => item.isChecked);
		},
		checkedProductIds() {
			return this.checkedProducts.map((item) => item.id);
		},
		checkedLength() {
			return this.checkedProducts.length;
		},
		isSearchActive() {
			const keyword = (this.searchText || "").trim();
			const form = this.searchForm || {};
			const hasStartTime = !!form.startTime;
			const hasEndTime = !!form.endTime;
			// 【2026-10-29 恢复】来源/标签重新参与请求，也就重新属于"当前处于搜索/筛选态"：
			// 只筛来源或标签而结果为空时，应走"抱歉，暂时无相关结果"（isSearchActive 驱动 showNoResult），
			// 若不计入，页面会掉进分类空态/空白，用户以为没筛成功。
			const hasSource = Array.isArray(form.sourceList) && form.sourceList.length > 0;
			const hasCategory = Array.isArray(form.categoryList) && form.categoryList.length > 0;
			const hasSecondCategory = this.SecondCategoryId !== null && this.SecondCategoryId !== undefined;
			// 【2026-10 新增】大分类入口（category1Id）同样属于"分类浏览态"：
			// 计入后，一级分类下没有商品时走分类空态（"没有更多商品了"），
			// 而不是误报"抱歉，暂时无相关结果 / 建议换个关键字试试"——用户压根没输入过关键词。
			const hasFirstCategory = this.Category1Id !== null && this.Category1Id !== undefined && this.Category1Id !== '';
			return !!(this.imageSearchMode || keyword || hasStartTime || hasEndTime || hasSource || hasCategory || hasSecondCategory || hasFirstCategory);
		},
		showNoResult() {
			return !this.loading && this.isSearchActive && (!this.dynamicList || this.dynamicList.length === 0);
		},
		showImageSearchEmptyState() {
			return !this.loading && this.imageSearchMode && (!this.dynamicList || this.dynamicList.length === 0);
		},
		showCategoryEmptyState() {
			const hasSecondCategory = this.SecondCategoryId !== null && this.SecondCategoryId !== undefined;
			// 【2026-10 新增】大分类入口也使用分类空态：它的列表来自"分类筛选"而非关键词搜索，
			// 空结果的语义就是"这个分类下没有商品"，与二级分类入口完全一致。
			const hasFirstCategory = this.Category1Id !== null && this.Category1Id !== undefined && this.Category1Id !== '';
			const keyword = (this.searchText || "").trim();
			const form = this.searchForm || {};
			// 【2026-10-29 恢复】来源/标签重新参与请求，也就属于"有额外筛选"：
			// 带了这两类条件却查不到商品时，不该显示"这个分类下没有商品了"，
			// 而应交给 isSearchActive → showNoResult 的"暂时无相关结果"。
			const hasExtraSearch = !!(
				this.imageSearchMode ||
				keyword ||
				form.startTime ||
				form.endTime ||
				(Array.isArray(form.sourceList) && form.sourceList.length > 0) ||
				(Array.isArray(form.categoryList) && form.categoryList.length > 0)
			);
			return !this.loading && (hasSecondCategory || hasFirstCategory) && !hasExtraSearch && (!this.dynamicList || this.dynamicList.length === 0);
		},
		isOwner() {
			if (this.guestShopMode) return false;
			if (this.userId == null || this.currentUserId == null) return false;
			return String(this.userId) === String(this.currentUserId);
		},
		guestShopMode() {
			return this.fromShare && isGuestShopMode();
		},
		/**
		 * 【新增 2026-10-23｜需求三-9 串店修复】本页"权威 shopLink"。
		 *
		 * <p><b>为什么必须新增</b>：原先各处统一用 {@code getEffectiveShareShopLink()}，该方法在
		 * 本页参数缺失时会<b>回退到本地缓存的分享会话</b>（utils/shareShopSession.js 的
		 * {@code __share_shop_session__}）。只要缓存里存过某家店的链接（如 a31485i8「牛逼」），
		 * 之后打开<b>任何</b>店铺的分类页都会命中该缓存 —— 商品列表、搜图、分享、门头
		 * 全部查成那一家店（后端日志实测：分类 18538 属于别家店，商品请求仍是
		 * {@code shopLink=a31485i8}）。</p>
		 *
		 * <p><b>口径</b>：只认 onLoad 里由本页 URL 的 {@code options.shopLink} 赋值的
		 * {@code this.shareShopLink}，<b>绝不回退缓存</b>。拿不到就是空串 ——
		 * 此时本页按"店主/登录用户视角"走 {@code /product/user/{userId}}，不会串店。</p>
		 *
		 * <p>注意：只在本页收紧，{@code utils/shareShopSession.js} 的缓存机制保持不变
		 * （店铺页 subpages/user/user.vue 仍依赖它维持分享进店会话）。</p>
		 */
		pageShopLink() {
			return String(this.shareShopLink || '').trim();
		},
		/**
		 * 是否按"公开店铺浏览"口径请求（匿名访客 / 分享进店）。
		 * 【变更 2026-10-23】判断依据从 getEffectiveShareShopLink() 收紧为本页的 pageShopLink，
		 * 避免共享会话缓存把别家店的 shopLink 带进来导致串店。
		 */
		shareShopBrowseMode() {
			return this.fromShare && !!this.pageShopLink;
		}
	},
	methods: {
		/** tab 切换：上新换服务端排序重拉；全部/小视频/图集只是前端过滤（与「日期商品」页一致） */
		selectTab(index) {
			if (this.tabIndex === index) return;
			const previousTab = this.tabs[this.tabIndex] ? this.tabs[this.tabIndex].value : 'all';
			this.tabIndex = index;
			const nextTab = this.tabs[index] ? this.tabs[index].value : 'all';
			this.sortType = nextTab === 'new' ? 'new' : 'comprehensive';
			if (!this.imageSearchMode) this.fetchProducts(true);
		},
		/** 相机入口与时间组页一致：跳搜图中心（搜完自动回跳本页 imageSearch=1 展示结果） */
		openImageSearch() {
			// 2026-10 新增：把搜索框里当前输入的内容一起带到搜图中心（甲方要求：点相机做图搜要带上搜索框内容）。
			// 搜图中心会把它填进输入框，并作为 keyword 参数随 /product/searchByImage 请求发给后端。
			// 只带非空值，为空时 URL 与原来完全一致（不影响"只按图搜"的老用法）。
			const keyword = String(this.searchText || '').trim();
			const url = keyword
				? `/subpages/search/searchCenter?autoImageSearch=1&keyword=${encodeURIComponent(keyword)}`
				: '/subpages/search/searchCenter?autoImageSearch=1';
			uni.navigateTo({ url });
		},

		updateImageSearchPageState(pageData, pageNo, items) {
			const total = Number(pageData && pageData.total) || 0;
			this.imageSearchTotal = total;
			this.hasMore = total > 0 ? pageNo * this.imageSearchPageSize < total : items.length >= this.imageSearchPageSize;
			this.finished = !this.hasMore;
			this.page = this.hasMore ? pageNo + 1 : pageNo;
		},
		getMediaType(file, filePath) {
			const rawType = file && (file.fileType || file.type);
			if (rawType === "video" || rawType === "image") return rawType;
			const ext = String(filePath || "").split("?")[0].split(".").pop().toLowerCase();
			return ["mp4", "mov", "m4v", "avi", "3gp", "webm"].includes(ext) ? "video" : "image";
		},
		getShopCategoryImageSearchVisibleUserIds() {
			return this.userId ? String(this.userId) : "";
		},
		/**
		 * ⚠️【2026-10-23 已停用：禁止在本页再用】原"有效 shopLink"取值。
		 *
		 * 它会回退到本地缓存的分享会话（{@code getShareShopLink()}），导致本页在
		 * 没有 shopLink 参数时误用"上一次访问过的店铺"，进而把商品列表、搜图、分享、
		 * 门头全部查到别家店（实测：分类 18590 属别家店，商品请求仍是 shopLink=a31485i8）。
		 *
		 * 本页一律改用 {@link #pageShopLink}（只认 URL 参数）。保留本方法仅为兼容
		 * 可能的外部调用，内部逻辑不再使用；新增代码请勿引用。
		 */
		getEffectiveShareShopLink() {
			const candidates = [this.shareShopLink, getShareShopLink()];
			for (let i = 0; i < candidates.length; i++) {
				const v = candidates[i] == null ? "" : String(candidates[i]).trim();
				if (v) return v;
			}
			return "";
		},
		// 用第一个成功的本地路径——视频截帧 URL（后端 .jpeg 约定）与商品图都可能失效，
		// 直接把 URL 交给微信会显示破图（2026-10 用户在开发者工具实测）。全部失败回退 logo。
		buildItemShareMessage(item) {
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
				id: getProductId(item),
				userId: this.userId || '',
				shopLink: this.getEffectiveShareShopLink(),
				from: 'share'
			}));
			const candidates = [];
			if (videoUrl) {
				const snapshot = generateVideoCoverUrl(videoUrl);
				if (snapshot) candidates.push(snapshot);
			}
			candidates.push(...imageUrls);
			const verified = candidates.reduce((chain, url) => chain.then((found) => {
				if (found) return found;
				return new Promise((resolve) => {
					uni.getImageInfo({
						src: url,
						success: (res) => resolve((res && res.path) || ''),
						fail: () => resolve('')
					});
				});
			}), Promise.resolve(''));
			return {
				title,
				path,
				imageUrl: '/static/logo.jpg',
				promise: verified.then((coverPath) => ({ title, path, imageUrl: coverPath || '/static/logo.jpg' }))
			};
		},
		// APP/H5 端右上角分享入口：open-type=share 仅小程序生效，
		// 复用 onShareAppMessage 底部的店铺分享配置（管理端标题 + buildShareShopUrl 路径）发小程序卡片
		handleAppShareEntry() {
			// #ifdef APP-PLUS || APP
			const userId = this.userId || '';
			const shopLink = this.getEffectiveShareShopLink();
			const sharePath = userId
				? appendFxUserId(buildShareShopUrl('/subpages/user/user', { userId, shopLink }))
				: appendFxUserId('/pages/index/index');
			const title = getShareTitle({
				shopName: (this.userInfo && this.userInfo.nickname) || '',
				fallbackTitle: '来逛逛我的相册，肯定有你喜欢的宝贝！看上联系我~'
			});
			shareMiniProgramToWeChatFriend({
				title,
				summary: title,
				imageUrl: '/static/logo.jpg',
				path: sharePath
			}).catch(() => {});
			// #endif
		},

		/**
		 * 【2026-10-29 新增｜拉取"被浏览店铺"的分类树，供筛选弹窗的「标签」使用】
		 *
		 * <p><b>为什么必须由本页来拉</b>：公共组件 SearchProductDialog 在父级没传 category-tree 时，
		 * 会回退请求 {@code /product/category/level/2}，后端按 token 里的登录用户查询 →
		 * 弹窗里列的是<b>用户自己的</b>二级分类。访客在别人店铺里选中后，拿自己分类的 id 去匹配
		 * 这家店的商品 {@code categoryList}，基本必然筛空（界面有候选、结果是空）。
		 * 本页自己把「这家店」的分类树拉下来传进去，口径与店铺页 user.vue 完全一致。</p>
		 *
		 * <p><b>取数口径</b>：</p>
		 * <ul>
		 *   <li>分享/访客浏览（{@code shareShopBrowseMode} 且拿到 shopLink）→
		 *       {@code /public/shop/{shopLink}/categories}：公开接口、匿名可读，
		 *       后端还会校验私密店铺（403）；</li>
		 *   <li>其它（店主/登录态，只有 userId）→ {@code /product/category/{userId}/tree}：需登录。
		 *       与页面商品列表 {@code /product/user/{userId}} 的鉴权口径一致。</li>
		 * </ul>
		 *
		 * <p><b>容错</b>：失败只打日志并保持空数组 —— 弹窗会退化到组件自带兜底（自己的分类），
		 * 但绝不影响列表本身；分类入口模式下弹窗不显示「标签」，这里直接不请求。</p>
		 *
		 * @returns {Promise<Array>} 店铺分类树（一级分类带 children）
		 */
		async loadShopCategoryTree() {
			// 分类入口下弹窗只有「更新时间」，不需要标签候选，省掉一次请求
			if (!this.showCategoryFilter) return this.shopCategoryTree;
			// 已有结果或正在请求：直接返回，避免连点筛选时并发发多次
			if (this.shopCategoryTreeLoading) return this.shopCategoryTree;
			if (Array.isArray(this.shopCategoryTree) && this.shopCategoryTree.length > 0) {
				return this.shopCategoryTree;
			}
			const shopLink = this.pageShopLink;
			let url = '';
			if (this.shareShopBrowseMode && shopLink) {
				url = `/public/shop/${encodeURIComponent(shopLink)}/categories`;
			} else if (this.userId) {
				url = `/product/category/${this.userId}/tree`;
			}
			if (!url) return this.shopCategoryTree;
			this.shopCategoryTreeLoading = true;
			try {
				const res = await this.$get(url, {}, { showLoading: false, showError: false });
				// 兼容两种包装：res.data 直接是数组（公开接口），或 res.data.data 是数组
				const payload = res && res.data !== undefined ? res.data : res;
				const list = Array.isArray(payload)
					? payload
					: (payload && Array.isArray(payload.data) ? payload.data : []);
				this.shopCategoryTree = list;
			} catch (e) {
				console.warn('[宝贝页][筛选标签] 店铺分类树加载失败，弹窗将回退到默认口径:', e && e.message || e);
				this.shopCategoryTree = Array.isArray(this.shopCategoryTree) ? this.shopCategoryTree : [];
			} finally {
				this.shopCategoryTreeLoading = false;
			}
			return this.shopCategoryTree;
		},
		// 【2026-10-30 还原】需求三-9 子项「列表头部复用店铺装修头部样式」已按甲方要求撤回，
		// 此处及上一段原有的以下方法随门头一并删除（原逻辑可从提交 6b09fad6 取回）：
		//   · loadShopDecorate()/applyShopDecorate()：拉取公开店铺数据并装配门头；
		//   · normalizeSignBoardForListPage()：把 fullscreen/minimal 招牌降级给列表页用；
		//   · goBackFromList()/fallbackBackToShop()：自绘导航栏的返回与兜底跳转
		//     （本页已回到原生导航栏，返回由系统处理）。
		applyImageSearchCandidateSet(candidates, fallbackItems, meta = {}) {
			this.imageSearchCandidates = Array.isArray(candidates) ? candidates.filter(Boolean) : [];
			this.imageSearchCandidateFallbackItems = Array.isArray(fallbackItems) ? fallbackItems : [];
			this.imageSearchCandidateBaseMeta = { ...meta };
			return this.selectImageSearchCandidate(0, false);
		},
		selectImageSearchCandidate(index, fetchIfMissing = true) {
			const selection = getImageSearchCandidateSelection(
				this.imageSearchCandidates,
				index,
				{
					items: this.imageSearchCandidateFallbackItems,
					total: this.imageSearchCandidateBaseMeta.total
				}
			);
			this.activeImageSearchCandidateIndex = selection.index;
			const items = this.filterImageSearchItemsByPageScope(selection.items);
			this.page = 1;
			this.dynamicList = this.sortImageSearchItems(items);
			// 多图候选：每条候选带自己的查询图，翻页/重试都只用这一张的图
			this.imageSearchFilePath = (selection.candidate && selection.candidate.__sourceFilePath)
				|| this.imageSearchCandidateBaseMeta.filePath || this.imageSearchFilePath || "";
			this.imageSearchTotal = selection.total;
			if (selection.usesCandidateItems && selection.candidate.disableLoadMore !== false) {
				this.hasMore = false;
				this.finished = true;
			} else {
				const pageNo = Number(this.imageSearchCandidateBaseMeta.page) || 1;
				const pageSize = Number(this.imageSearchCandidateBaseMeta.pageSize) || this.imageSearchPageSize;
				this.updateImageSearchPageState({ total: selection.total }, pageNo, items);
			}
			if (fetchIfMissing && selection.candidate && !selection.usesCandidateItems) {
				this.fetchImageSearchCandidate(selection.index, selection.candidate);
			}
			// 需求9（甲方 2026-09-30）：真的拿到商品了，才把界面切换成"图搜结果界面"。
			// 切换动作集中放在这一个收敛点，多图串行时第一张有结果就切、后续不再重复切。
			if (items.length > 0) this.enterImageSearchModeWithResults();
			return items;
		},
		/**
		 * 需求9：本批搜索到底有没有商品。
		 *
		 * <p>**不能**再看 `dynamicList`：为了满足"加载中背景不变"，`dynamicList` 在出结果前
		 * 仍然是上一份列表（可能是普通商品列表），拿它判断会把"没搜到"误判成"搜到了 N 个"，
		 * 还会把错误的 items 写进结果缓存。</p>
		 *
		 * <p>口径与后端/结果页一致：候选自带 items（`hasOwnItems === true`）优先，
		 * 否则用整图聚合兜底 `imageSearchCandidateFallbackItems`；候选元信息本身不算结果。</p>
		 */
		imageSearchBatchItems() {
			const candidates = Array.isArray(this.imageSearchCandidates) ? this.imageSearchCandidates : [];
			const own = [];
			candidates.forEach((candidate) => {
				if (candidate && candidate.hasOwnItems === true && Array.isArray(candidate.items)) {
					own.push(...candidate.items);
				}
			});
			if (own.length) return own;
			return Array.isArray(this.imageSearchCandidateFallbackItems)
				? this.imageSearchCandidateFallbackItems
				: [];
		},
		fetchImageSearchCandidate(index, candidate) {
			// 独立候选：用这条候选自己的图；整图候选（__synthetic）没有后端 candidateId，直接重传图片
			const candidateFilePath = (candidate && candidate.__sourceFilePath) || this.imageSearchFilePath;
			const canUseCandidateId = !!candidate && candidate.__synthetic !== true
				&& candidate.__failed !== true;
			const candidateId = canUseCandidateId && candidate.id ? String(candidate.id) : "";
			if (!candidateFilePath) return;
			if (canUseCandidateId && !candidateId) return;
			const shopLink = this.shareShopBrowseMode ? this.pageShopLink : "";
			if (this.shareShopBrowseMode && !shopLink) return;
			const formData = this.shareShopBrowseMode
				? buildImageSearchFormData({
					page: 1,
					size: this.imageSearchPageSize,
					category: this.getCategoryFilterValue(),
					candidateId,
					// 图六：店铺匿名分支此前漏带排序/筛选，服务端静默忽略 → 筛选看起来无效
					...this.getImageSearchSortFilterParams(),
				})
				: buildImageSearchFormData({
					...this.getImageSearchFormData(1),
					candidateId,
				});
			const requestId = ++this.latestImageSearchRequestId;
			this.candidateSearchLoading = true;
			startImageSearchLoading({ title: "识别中...", mask: true });
			uploadImageSearchWithRetry({
				url: this.shareShopBrowseMode
					? baseURL + `/public/shop/${encodeURIComponent(shopLink)}/search-by-image`
					: baseURL + "/product/searchByImage",
				showLoading: false,
				timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
				filePath: candidateFilePath,
				name: "image",
				header: this.shareShopBrowseMode
					? {}
					: { Authorization: "Bearer " + uni.getStorageSync("token") },
				formData,
				success: (uploadFileRes) => {
					if (requestId !== this.latestImageSearchRequestId) return;
					const result = normalizeImageSearchResponse(uploadFileRes);
					if (!result.ok) {
						const error = getImageSearchResponseError(result, "候选图搜索失败，请重试");
						uni.showToast({ title: error.message, icon: "none" });
						return;
					}
					this.imageSearchCandidates = updateImageSearchCandidateResult(
						this.imageSearchCandidates,
						index,
						result.items,
						result.total
					);
					this.selectImageSearchCandidate(index, false);
				},
				fail: (error) => {
					if (requestId !== this.latestImageSearchRequestId) return;
					const searchError = getImageSearchError(error, "候选图搜索失败，请重试");
					if (!searchError.silent) uni.showToast({ title: searchError.message, icon: "none" });
				},
				complete: () => {
					if (requestId === this.latestImageSearchRequestId) {
						this.candidateSearchLoading = false;
					}
					finishImageSearchLoading();
				}
			});
		},
		/* ============ 图片搜索：多图共用契约（逻辑在 mixins/imageSearchMulti.js） ============ */
		imageSearchEntryName() {
			return "product-list";
		},
		imageSearchRecognizingText() {
			return "识别中...";
		},
		imageSearchUploadFallbackText() {
			return "图片上传失败，请重试";
		},
		/** 从缓存恢复的上一轮结果被新选图替换；之后的选择（多张/连续拍照）累加 */
		imageSearchPreparePickSlots() {
			if (!this.imageSearchCandidateSetRestored) return;
			this.imageSearchCandidateSetRestored = false;
			this.imageSearchResetImageSearchState();
		},
		imageSearchResetImageSearchState() {
			this.imageSearchCandidates = [];
			this.imageSearchCandidateFallbackItems = [];
			this.imageSearchPicks = [];
			this.activeImageSearchCandidateIndex = -1;
			this.imageSearchBatchNotice = "";
			// 需求9（甲方 2026-09-30）：这里**不再清空 dynamicList**。
			// 清空它 = "还没出结果就把背景换掉"（图搜态空列表 → 页面显示「暂无数据」），
			// 而甲方口径是"搜图加载中背景不变，有结果再换成结果界面"。
			// 新一批商品会在真的拿到结果时替换列表（selectImageSearchCandidate /
			// imageSearchAfterBatchSettled）。
		},
		imageSearchBuildFormData(pick) {
			// 新选图的首屏请求不能带旧候选的 candidateId，否则会拿到上一张候选的结果
			return buildImageSearchFormData({
				page: 1,
				size: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
				searchScope: "shop",
				targetUserId: String(this.userId),
				category: this.getCategoryFilterValue(),
				mediaType: (pick && pick.mediaType) || undefined,
				// 图六：图搜结果同样要带排序与筛选（与店铺匿名分支共用同一套取值）
				...this.getImageSearchSortFilterParams()
			});
		},
		/**
		 * 需求9（甲方 2026-09-30）：**搜图加载中，背景（当前列表）保持不变；有结果才换界面**。
		 *
		 * <p>本方法以前会立刻 `imageSearchMode = true` + 清空 `dynamicList` + 重置分页，
		 * 于是"选完图的那一瞬间"页面就从商品列表变成图搜态空列表，配合
		 * `showImageSearchEmptyState` 直接显示「暂无数据」，而遮罩还在转「识别中...」——
		 * 甲方看到的就是"还没出结果，背景就换了 / 就提示未找到相似"。</p>
		 *
		 * <p>现在这里只准备本批数据（候选集合、首图、分页元信息），**不碰界面**：
		 * 界面切换统一由 {@link enterImageSearchModeWithResults} 在真的拿到商品时执行；
		 * 没有结果时保持原背景，只在原背景上给「未找到相似商品」提示。</p>
		 */
		imageSearchBeforeBatchStart(picks) {
			// 新一轮搜图开始：先清掉上一轮的提示条，避免残留（与首页/搜图中心同一口径）
			this.clearImageSearchTip();
			clearImageSearchResult();
			const firstPick = (Array.isArray(picks) && picks[0]) || null;
			this.imageSearchPageSize = IMAGE_SEARCH_DEFAULT_PAGE_SIZE;
			this.imageSearchFilePath = (firstPick && firstPick.filePath) || "";
			// 本批替换上一批候选（候选条只在图搜态可见，所以这不影响"背景不变"）
			this.imageSearchCandidates = [];
			this.imageSearchCandidateFallbackItems = [];
			this.activeImageSearchCandidateIndex = -1;
			this.imageSearchCandidateBaseMeta = {
				filePath: (firstPick && firstPick.filePath) || "",
				page: 1,
				pageSize: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
				total: 0
			};
		},
		/**
		 * 需求9：真正拿到商品之后，才把界面切成"图搜结果界面"。
		 *
		 * <p>幂等：已经在图搜态时是空操作（多图串行时第一张有结果就切，后续不再重复切）。</p>
		 *
		 * @returns {Boolean} 本次调用是否执行了切换
		 */
		enterImageSearchModeWithResults() {
			if (this.imageSearchMode) return false;
			this.imageSearchMode = true;
			this.activeTab = "product";
			this.scrollTop = 0;
			return true;
		},
		/**
		 * 需求9（甲方 2026-09-30）：把「未找到相似商品」等提示显示在**当前背景上**。
		 *
		 * <p>与首页 / 店铺页 / 搜图中心共用同一套实现（utils/imageSearch.js），
		 * 因此文案、关闭行为、10s 自动消失完全一致；页面只需在 data 里声明
		 * `imageSearchTip` / `imageSearchTipTimer`（已声明）。</p>
		 */
		showImageSearchTip(text) {
			return showPageImageSearchTip(this, text);
		},
		/** 需求9：清除提示条（重新选图、拿到结果、点「关闭」时调用，避免残留） */
		clearImageSearchTip() {
			return clearPageImageSearchTip(this);
		},
		/** 单张上传：picks 串行调用；压缩、进度、失败隔离都由共用层负责 */
		imageSearchUploadPick(pick, uploadFilePath, callbacks) {
			// 访客（分享链接浏览）走匿名 shop 级接口；登录用户走带鉴权的通用接口
			const shopLink = this.shareShopBrowseMode ? this.pageShopLink : "";
			if (this.shareShopBrowseMode && !shopLink) {
				callbacks.fail({ errMsg: "uploadFile:fail 相册网址未就绪" });
				return null;
			}
			return uploadImageSearchWithRetry({
				url: this.shareShopBrowseMode
					? baseURL + `/public/shop/${encodeURIComponent(shopLink)}/search-by-image`
					: baseURL + "/product/searchByImage",
				showLoading: false,
				timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
				filePath: uploadFilePath,
				name: "image",
				header: this.shareShopBrowseMode
					? {}
					: { Authorization: "Bearer " + uni.getStorageSync("token") },
				formData: this.shareShopBrowseMode
					? buildImageSearchFormData({
						page: 1,
						size: this.imageSearchPageSize,
						searchScope: "shop",
						targetUserId: String(this.userId || ""),
						category: this.getCategoryFilterValue(),
						mediaType: (pick && pick.mediaType) || undefined,
						// 图六：店铺匿名分支同样带排序与筛选
						...this.getImageSearchSortFilterParams(),
					})
					: this.imageSearchBuildFormData(pick),
				success: (uploadFileRes) => callbacks.success(normalizeImageSearchResponse(uploadFileRes)),
				fail: (error) => callbacks.fail(error),
			});
		},
		/** 记下第一张成功结果的 items，供结果缓存首屏兜底 */
		imageSearchOnPickApplied(pick, candidates, payload) {
			if (this.imageSearchPrimaryPickResult) return;
			this.imageSearchPrimaryPickResult = {
				items: payload.result.items,
				total: payload.result.total,
				filePath: payload.uploadFilePath
			};
		},
		/**
		 * 一批处理完：写缓存（候选只写元信息）+ 结果提示。
		 *
		 * <p>需求9（甲方 2026-09-30）在这里落的规则：</p>
		 * <ul>
		 *   <li><b>有商品</b> → 切到图搜结果界面（其实第一张出结果时已切，见
		 *       {@link selectImageSearchCandidate}）+ 写缓存 + 「找到 N 个相似商品」；</li>
		 *   <li><b>全部成功但没有相似商品</b> → <b>不动背景</b>，只在原背景上提示
		 *       「未找到相似商品」，也**不写空缓存**（避免结果页读到一条空数据集）；</li>
		 *   <li><b>有失败</b> → 仍切到图搜态（否则没有缩略图可点重试），并按失败口径提示。</li>
		 * </ul>
		 */
		imageSearchAfterBatchSettled(metrics) {
			if (!metrics || !metrics.total) return;
			const primary = this.imageSearchPrimaryPickResult || {};
			// 结果口径：候选自带 items / 整图兜底 items（不再看 dynamicList，见 imageSearchBatchItems）
			const items = this.imageSearchBatchItems();
			const hasResult = items.length > 0;
			const succeeded = Number(metrics.succeeded) || 0;
			const failed = Number(metrics.failed) || 0;
			const cachedItems = Array.isArray(primary.items) && primary.items.length
				? primary.items
				: items;
			if (!hasResult) {
				this.imageSearchPrimaryPickResult = null;
				if (failed > 0) {
					// 有失败：保留图搜态（缩略图 + 「N 张失败，点击缩略图可重试」）这一既有入口
					this.enterImageSearchModeWithResults();
					uni.showToast({
						title: metrics.total === 1 ? "图片搜索失败，点击缩略图可重试"
							: failed + "张图片搜索失败，点击缩略图可重试",
						icon: "none"
					});
					return;
				}
				// 全部成功但真的没有相似商品：**背景不变**，就在当前页顶上给提示条
				// （不弹 toast —— toast 一闪而过，且这就是甲方"没结果要提示未找到相似"的原话口径）
				this.showImageSearchTip(IMAGE_SEARCH_NO_RESULT_TIP);
				return;
			}
			// 访客（分享链接）搜索不写本地缓存，与原来的访客流程保持一致
			const cacheOk = this.shareShopBrowseMode ? true : writeImageSearchResult({
				items: cachedItems,
				filePath: primary.filePath || this.imageSearchFilePath || "",
				page: 1,
				pageSize: this.imageSearchPageSize,
				total: Number(primary.total) || this.imageSearchTotal || 0,
				formData: this.getImageSearchFormData(1),
				candidates: buildImageSearchCacheCandidates(this.imageSearchCandidates),
				entry: this.imageSearchEntryName(),
				mediaType: "image",
				sourceMediaType: "image",
			});
			this.imageSearchPrimaryPickResult = null;
			if (!cacheOk) {
				this.showImageSearchToast("搜索结果缓存失败，请重试");
				return;
			}
			// 兜底切换：若本批结果只存在于整图兜底 items（没有走到 selectImageSearchCandidate），
			// 这里保证界面同样会切成结果界面。
			this.enterImageSearchModeWithResults();
			// 有结果了：清掉上一条「未找到相似商品」提示（避免"有结果还挂着没结果"的提示）
			this.clearImageSearchTip();
			// 当前选中的候选可能恰好是空的（例如首图是截图里没匹配到的区域），
			// 这时自动定位到第一个真的有商品的候选，避免"有结果却显示暂无数据"。
			if (!Array.isArray(this.dynamicList) || !this.dynamicList.length) {
				const fallbackIndex = (Array.isArray(this.imageSearchCandidates) ? this.imageSearchCandidates : [])
					.findIndex((candidate) => candidate && candidate.hasOwnItems === true
						&& Array.isArray(candidate.items) && candidate.items.length);
				if (fallbackIndex >= 0) this.selectImageSearchCandidate(fallbackIndex, false);
			}
			let title = "";
			let icon = "none";
			if (metrics.total === 1) {
				title = succeeded ? "找到" + items.length + "个相似商品" : "未找到相似商品";
				icon = succeeded ? "success" : "none";
			} else if (!succeeded) {
				title = failed ? failed + "张图片搜索失败，点击缩略图可重试" : "未找到相似商品";
			} else {
				title = succeeded + "张图片已出结果" + (failed ? "，" + failed + "张失败可点缩略图重试" : "");
				icon = "success";
			}
			if (title) uni.showToast({ title, icon });
		},
		/** 候选被删完 → 保持图搜态的空态（"暂无数据"），可重新选图 */
		imageSearchOnCandidatesEmptied() {
			this.dynamicList = [];
			this.imageSearchTotal = 0;
			this.imageSearchFilePath = "";
			this.imageSearchCandidateBaseMeta = {};
			this.imageSearchMode = true;
			this.hasMore = false;
			this.finished = true;
			this.loading = false;
			this.loadingMore = false;
		},
		loadMoreImageSearch() {
			if (!this.imageSearchMode || !this.imageSearchFilePath || this.loading || this.loadingMore || !this.hasMore) {
				return;
			}
			const pageNo = this.page;
			this.loadingMore = true;
			const requestId = ++this.latestImageSearchRequestId;
			const shopLink = this.shareShopBrowseMode ? this.pageShopLink : "";
			if (this.shareShopBrowseMode && !shopLink) {
				this.loadingMore = false;
				return;
			}
			const activeCandidate = this.activeImageSearchCandidateIndex >= 0
				? this.imageSearchCandidates[this.activeImageSearchCandidateIndex]
				: null;
			const formData = this.shareShopBrowseMode
				? buildImageSearchFormData({
					page: pageNo,
					size: this.imageSearchPageSize,
					category: this.getCategoryFilterValue(),
					candidateId: activeCandidate && activeCandidate.hasOwnItems ? activeCandidate.id : undefined,
					// 图六：翻页与首屏必须同口径，否则筛选/排序在第二页失效
					...this.getImageSearchSortFilterParams(),
				})
				: this.getImageSearchFormData(pageNo);
			uploadImageSearchWithRetry({
				url: this.shareShopBrowseMode
					? baseURL + `/public/shop/${encodeURIComponent(shopLink)}/search-by-image`
					: baseURL + "/product/searchByImage",
				timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
				filePath: this.imageSearchFilePath,
				name: "image",
				header: this.shareShopBrowseMode
					? {}
					: { Authorization: "Bearer " + uni.getStorageSync("token") },
				formData,
				success: (uploadFileRes) => {
					const result = normalizeImageSearchResponse(uploadFileRes);
					if (requestId !== this.latestImageSearchRequestId) {
						return;
					}
						if (result.ok) {
							const items = this.filterImageSearchItemsByPageScope(result.items);
							this.dynamicList = this.sortImageSearchItems(this.dynamicList.concat(items));
							this.updateImageSearchPageState({ total: result.total }, pageNo, items);
					} else {
						this.hasMore = false;
						this.finished = true;
					}
				},
				fail: () => {
					uni.showToast({
						title: "加载失败",
						icon: "none",
					});
				},
				complete: () => {
					if (requestId === this.latestImageSearchRequestId) {
						this.loadingMore = false;
					}
				},
			});
		},
		decodeQueryValue(value) {
			if (value == null) return "";
			const raw = String(value);
			const normalized = raw.replace(/\+/g, " ");
			try {
				return decodeURIComponent(normalized);
			} catch (e) {
				return normalized;
			}
		},
		getSortType() {
			return this.sortType || "comprehensive";
		},
		getNormalizedSearchText() {
			return String(this.searchText || "").trim();
		},
		getProductListUrl() {
			if (this.shareShopBrowseMode) {
				const shopLink = this.pageShopLink;
				return shopLink ? `/public/shop/${encodeURIComponent(shopLink)}/products` : "";
			}
			return this.userId ? `/product/user/${this.userId}` : "";
		},
		/**
		 * 分类/标签筛选值（后端 categoryList 参数，逗号分隔 id 串）。
		 *
		 * 优先级（保持本页原有口径，不改动其它参数的语义）：
		 *   1. SecondCategoryId：URL 的 id 参数（从店铺分类点进来的二级分类），分类页自身上下文；
		 *   2. Category1Id：URL 的 category1Id 参数（店铺装修大分类入口）；
		 *   3. 弹窗里手选的「标签」（searchForm.categoryList）。
		 *
		 * 【2026-10-29 恢复】第 3 支是本次恢复的分支：上一版弹窗隐藏了「标签」，
		 * 这里直接 return ""，导致用户即便选了标签也不会参与请求。现在标签重新可见，
		 * 无分类上下文时必须回退到它，否则出现相反方向的"幽灵条件"
		 * （弹窗里显示已选标签、请求里却没有）。
		 *
		 * 注意：标签项由 SelectCategoryGridDialog 产出，字段可能是 categoryId 或 id，
		 * 因此用 toFilterCsv 的 idFields 依次尝试，避免只认 id 时整串变空。
		 */
		getCategoryFilterValue() {
			if (this.SecondCategoryId !== null && this.SecondCategoryId !== undefined) return String(this.SecondCategoryId);
			// 【2026-10 新增｜大分类入口】URL 的 category1Id 直接作为分类筛选值下发。
			//
			// 为什么可以把它当分类参数：后端 ProductServiceImpl#expandCategoryWithDescendants 会把
			// 任意分类 id 展开成"自身 + 全部下级分类"，所以传一级分类 18567 时，
			// 实际参与匹配的集合是 [18567, 18568, 18574...]，能命中只挂了子分类的商品。
			// 改动前这里没有这一支，一级分类入口只能靠"把分组名当关键词"硬凑，
			// 而分组名（如「👟鞋子（莆田货）」）在商品标题/描述里根本不存在，于是列表恒为空。
			if (this.Category1Id !== null && this.Category1Id !== undefined && this.Category1Id !== '') {
				return String(this.Category1Id);
			}
			// 【2026-10-29 修正】分类入口（弹窗只显示「更新时间」）下不存在标签条件，
			// 也不允许回退到 searchForm.categoryList：否则残留的标签会和上面两支分类参数互相覆盖，
			// 出现"弹窗里看不到标签、请求却按标签筛"的幽灵条件。
			if (this.filterFromCategoryEntry) return "";
			// 店铺主页搜索框入口且无分类上下文时，回退到弹窗里手选的「标签」。
			return toFilterCsv(this.searchForm && this.searchForm.categoryList, ['categoryId', 'id']);
		},
		/**
		 * 来源筛选值（后端 sourceList 参数，逗号分隔用户 id 串）。
		 *
		 * 【2026-10-29 恢复】上一版为了让"隐藏来源 = 参数不生效"自洽，方法体直接 return ""；
		 * 现在来源区块重新出现在弹窗里，必须把用户选择真正下发，否则界面选了筛选却不生效。
		 * 来源项由 SelectSourceDialog 产出，统一结构为 { id, userId, nickname, ... }，
		 * 这里 idFields 传 ['id','userId'] 双兜底（与 searchForm.sourceUserId 的取值口径一致）。
		 */
		getSourceFilterValue() {
			// 【2026-10-29 修正】分类入口下弹窗不显示「来源」，该条件不得下发
			// （"界面不显示 = 参数不生效"）；只有店铺主页搜索框入口才读取用户选择。
			if (this.filterFromCategoryEntry) return "";
			return toFilterCsv(this.searchForm && this.searchForm.sourceList, ['id', 'userId']);
		},
		buildProductListParams(page = this.page) {
			const params = {
				sortType: this.getSortType(),
				priceAscending: this.priceAscending,
				keyword: this.getNormalizedSearchText(),
				page,
				size: this.size,
			};
			if (this.searchForm && this.searchForm.startTime) params.startTime = this.searchForm.startTime;
			if (this.searchForm && this.searchForm.endTime) params.endTime = this.searchForm.endTime;
			const categoryList = this.getCategoryFilterValue();
			// 【2026-10-29 修正】来源重新参与请求，但仅限"店铺主页搜索框入口"：
			// 分类入口下弹窗不显示来源，sourceList 由 getSourceFilterValue 返回空串，
			// 这里再对 sourceUserId 做同样的入口判断，避免只漏掉其中一个参数。
			// 两个参数名都保留（与店铺页 user.vue 口径一致），避免只支持其中一种的后端分支漏筛。
			const sourceList = this.getSourceFilterValue();
			if (categoryList) params.categoryList = categoryList;
			if (sourceList) params.sourceList = sourceList;
			const sourceUserId = !this.filterFromCategoryEntry && this.searchForm && Array.isArray(this.searchForm.sourceUserId) && this.searchForm.sourceUserId.length > 0 ? this.searchForm.sourceUserId : '';
			if (sourceUserId) params.sourceUserId = sourceUserId;
			Object.assign(params, contentFilterParams(this.hiddenSettings2));
            if (this.activeTabValue === 'video') params.hasVideo = 'true';
            if (this.activeTabValue === 'album') params.minImages = String(Math.max(1,Number(params.minImages)||0));
            return params;
		},
		buildProductSearchCacheKey(params = {}) {
			return JSON.stringify({
                    ...contentFilterParams(params),
				url: this.getProductListUrl(),
				userId: String(this.userId || ""),
				shareShopLink: this.shareShopBrowseMode ? this.pageShopLink : "",
				page: Number(params.page || 1),
				size: Number(params.size || this.size),
				sortType: params.sortType || "comprehensive",
				priceAscending: params.priceAscending !== false,
				keyword: String(params.keyword || "").trim(),
				startTime: params.startTime || "",
				endTime: params.endTime || "",
				categoryList: params.categoryList || "",
				sourceList: params.sourceList || "",
			});
		},
		readProductSearchCache(params = {}) {
			const cacheKey = this.buildProductSearchCacheKey(params);
			return this.productSearchCache[cacheKey] || null;
		},
		writeProductSearchCache(params = {}, payload = {}) {
			const cacheKey = this.buildProductSearchCacheKey(params);
			this.$set(this.productSearchCache, cacheKey, {
				list: Array.isArray(payload.list) ? payload.list.slice() : [],
				totalCount: Number(payload.totalCount || 0),
				hasMore: !!payload.hasMore,
				finished: !!payload.finished,
				nextPage: Number(payload.nextPage || 1),
			});
		},
		clearProductSearchCache() {
			this.productSearchCache = {};
		},
		applyProductSearchResult(payload = {}, reset = true) {
			const nextList = Array.isArray(payload.list) ? payload.list : [];
			this.dynamicList = reset ? nextList : mergeProductListById(this.dynamicList, nextList);
			this.hasMore = !!payload.hasMore;
			this.finished = !!payload.finished;
			this.page = Number(payload.nextPage || 1);
			if (payload.totalCount !== undefined && payload.totalCount !== null) {
				this.totalCount = Number(payload.totalCount) || 0;
			}
			if (reset && nextList.length && this.getNormalizedSearchText()) {
				const first = nextList[0];
				const hitId = first && (first.id || first.productId);
				this.locateViewId = '';
				this.$nextTick(() => {
					this.locateViewId = hitId ? `prod-${hitId}` : '';
				});
			}
		},
		async refreshData() {
			if (this.imageSearchMode) {
				uni.stopPullDownRefresh();
				return;
			}
			this.clearProductSearchCache();
			return this.fetchProducts(true);
		},
		/**
		 * 图六：图搜请求的排序/筛选参数（与主站 /product/searchByImage 同口径）。
		 * 店铺匿名分支、候选重搜与翻页都必须带同一套参数，否则服务端会按默认排序、
		 * 且完全不过滤，表现为"店铺小分类/大分类/时间组筛选无效"。
		 */
		getImageSearchSortFilterParams() {
			const form = this.imageSearchFilterForm || this.searchForm || {};
			return {
				sortType: this.sortType || "comprehensive",
				priceAscending: this.priceAscending !== false,
				startTime: form.startTime || "",
				endTime: form.endTime || "",
				// 【2026-10-29 修正】来源/标签只在"店铺主页搜索框入口"参与筛选；
				// 分类入口（弹窗只显示更新时间）下固定空串，与列表请求 buildProductListParams
				// 保持同一口径，避免图搜结果被看不见的条件筛掉。
				sourceList: this.filterFromCategoryEntry ? "" : toImageSearchFilterCsv(form.sourceList),
				categoryList: this.filterFromCategoryEntry ? "" : toImageSearchFilterCsv(form.categoryList),
			};
		},
		getImageSearchFormData(page = 1, pick) {
			const category = this.getCategoryFilterValue();
			const activeCandidate = this.activeImageSearchCandidateIndex >= 0
				? this.imageSearchCandidates[this.activeImageSearchCandidateIndex]
				: null;
			// 只有后端裁剪候选才有 candidateId；整图候选（__synthetic）/失败占位不能传
			const activeCandidateId = activeCandidate && activeCandidate.hasOwnItems === true
				&& activeCandidate.__synthetic !== true && activeCandidate.__failed !== true
				&& activeCandidate.id ? activeCandidate.id : undefined;
			return buildImageSearchFormData({
				page,
				size: this.imageSearchPageSize,
				searchScope: "shop",
				targetUserId: String(this.userId),
				category,
				mediaType: (pick && pick.mediaType) || undefined,
				candidateId: activeCandidateId,
				// 图六：候选重搜/翻页同样带排序与筛选，口径与首屏一致
				...this.getImageSearchSortFilterParams(),
			});
		},
		getImageSearchItemOwnerId(item) {
			if (!item) return "";
			const keys = ["createUserId", "userId", "sellerId", "ownerId", "shopUserId"];
			const key = keys.find((name) => item[name] !== undefined && item[name] !== null);
			const value = key ? item[key] : "";
			return value === undefined || value === null ? "" : String(value);
		},
		getImageSearchItemCategoryIds(item) {
			if (!item) return [];
			const values = [];
			const pushValue = (value) => {
				if (value === undefined || value === null || value === "") return;
				values.push(String(value));
			};
			pushValue(item.categoryId);
			pushValue(item.secondCategoryId);
			pushValue(item.category);
			pushValue(item.secondCategory);
			if (Array.isArray(item.categoryList)) {
				item.categoryList.forEach((category) => {
					if (category && typeof category === "object") {
						pushValue(category.id);
						pushValue(category.categoryId);
						pushValue(category.secondCategoryId);
					} else {
						pushValue(category);
					}
				});
			}
			return Array.from(new Set(values));
		},
			filterImageSearchItemsByPageScope(items) {
				let list = Array.isArray(items) ? items.filter(Boolean) : [];
				const ownerId = this.userId ? String(this.userId) : "";
				if (ownerId && !this.shareShopBrowseMode) {
					list = list.filter((item) => this.getImageSearchItemOwnerId(item) === ownerId);
				}
				return list;
			},
			getImageSearchSimilarity(item) {
				if (!item) return 0;
				const nestedScore = item.__imageSearch && item.__imageSearch.similarity;
				const raw = nestedScore !== undefined && nestedScore !== null ? nestedScore :
					item.relevanceScore !== undefined ? item.relevanceScore :
						item.similarityScore !== undefined ? item.similarityScore :
							item.score !== undefined ? item.score :
								item.similarity !== undefined ? item.similarity :
									item.confidence;
				const score = Number(raw);
				return Number.isFinite(score) ? score : 0;
			},
			// 与后端"上新"口径对齐：ProductEsServiceImpl 中 sortType=time（上新）按 create_time 排序，
			// 仅"综合"使用 update_time。原实现优先取 updateTime，导致搜图模式下切"上新"的顺序
			// 与普通列表（走后端排序）不一致，表现为"筛选无效"。
			getImageSearchItemTimestamp(item) {
				const raw = item && (item.createTime || item.updateTime || item.publishTime || item.relaCreateTime);
				if (!raw) return 0;
				const time = new Date(String(raw).replace(" ", "T")).getTime();
				return Number.isFinite(time) ? time : 0;
			},
			// 置顶标记：与列表页一致使用 isPinned==1，兼容 isTop/top 两种历史写法。
			getImageSearchItemPinned(item) {
				if (!item) return 0;
				const raw = item.isPinned !== undefined && item.isPinned !== null
					? item.isPinned
					: (item.isTop !== undefined && item.isTop !== null ? item.isTop : item.top);
				const value = Number(raw);
				return Number.isFinite(value) && value > 0 ? 1 : 0;
			},
			getImageSearchItemPrice(item) {
				const raw = item && (item.displayPriceNum || item.priceNum || item.displayPrice || item.fixedPrice || item.price);
				const match = String(raw === undefined || raw === null ? "" : raw).match(/[0-9]+(?:\.[0-9]+)?/);
				const value = match ? Number(match[0]) : 0;
				return Number.isFinite(value) ? value : 0;
			},
			sortImageSearchItems(items = this.dynamicList) {
				const rows = (Array.isArray(items) ? items : []).map((item, index) => ({ item, index }));
				rows.sort((a, b) => {
					// 与后端一致：置顶优先（ProductEsServiceImpl 中 Sort.Order.desc("isPinned") 排在最前）。
					// 原实现漏了置顶，导致搜图结果里置顶商品混在普通商品中。
					const pinnedDiff = this.getImageSearchItemPinned(b.item) - this.getImageSearchItemPinned(a.item);
					if (pinnedDiff) return pinnedDiff;
					if (this.sortType === "new") {
						return this.getImageSearchItemTimestamp(b.item) - this.getImageSearchItemTimestamp(a.item) ||
							this.getImageSearchSimilarity(b.item) - this.getImageSearchSimilarity(a.item) ||
							a.index - b.index;
					}
					if (this.sortType === "price") {
						const priceA = this.getImageSearchItemPrice(a.item);
						const priceB = this.getImageSearchItemPrice(b.item);
						const missingA = priceA <= 0;
						const missingB = priceB <= 0;
						if (missingA !== missingB) return missingA ? 1 : -1;
						const priceDiff = this.priceAscending ? priceA - priceB : priceB - priceA;
						return priceDiff ||
							this.getImageSearchSimilarity(b.item) - this.getImageSearchSimilarity(a.item) ||
							a.index - b.index;
					}
					return this.getImageSearchSimilarity(b.item) - this.getImageSearchSimilarity(a.item) ||
						a.index - b.index;
				});
				return rows.map((entry) => entry.item);
			},
			sortCurrentImageSearchList() {
				this.dynamicList = this.sortImageSearchItems(this.dynamicList);
			},
			async fetchProducts(reset = true) {
			this.searchText = this.getNormalizedSearchText();

			if (!this.userId && !this.shareShopBrowseMode) return;
			// reset 时不阻断（即使在 loadingMore 也允许重置）；非 reset 时已加载或没有更多就不再请求
			if (!reset && (this.loading || this.loadingMore || !this.hasMore)) return;
			const requestId = ++this.latestTextRequestId;
			const requestPage = reset ? 1 : this.page;
			const requestUrl = this.getProductListUrl();

			if (!requestUrl) {
				if (reset) {
					this.dynamicList = [];
					this.page = 1;
				}
				this.hasMore = false;
				this.finished = true;
				this.loading = false;
				this.loadingMore = false;
				return;
			}

			if (reset) {
				this.page = 1;
				this.hasMore = true;
				this.finished = false;
				this.loadingMore = false;
			}

			const params = this.buildProductListParams(requestPage);
			const cached = this.readProductSearchCache(params);
			if (cached) {
				this.applyProductSearchResult(cached, reset);
				this.loading = false;
				this.loadingMore = false;
				uni.stopPullDownRefresh();
				return;
			}
			this.loading = !!reset;
			this.loadingMore = !reset;
			try {
				const res = await this.$get(requestUrl, params, {
					showLoading: false,
				});

				if (requestId !== this.latestTextRequestId) {
					return;
				}
				const { list, totalCount } = normalizeProductListResponse(res);
				const mergedList = reset ? list : mergeProductListById(this.dynamicList, list);
				const loadedCount = Array.isArray(mergedList) ? mergedList.length : 0;
				// 空页兜底：total 为估算值时可能偏大，接口返回空页说明已加载到底，强制结束分页，
				// 避免 footer 一直显示「上拉加载更多...」但上拉再无新数据（2026-10 用户实测反馈）
				const pageIsEmpty = !Array.isArray(list) || list.length === 0;
				const hasMore = pageIsEmpty ? false : resolveProductListHasMore({ list, totalCount, loadedCount, size: this.size });
				const payload = {
					list,
					totalCount,
					hasMore,
					finished: !hasMore,
					nextPage: hasMore ? requestPage + 1 : requestPage,
				};
				// 是否还有更多：本次返回 < size 视为到底
				this.writeProductSearchCache(params, payload);
				this.applyProductSearchResult(payload, reset);
			} catch (e) {
				if (requestId !== this.latestTextRequestId) {
					return;
				}
				if (reset) this.dynamicList = [];
			} finally {
				if (requestId === this.latestTextRequestId) {
					this.loading = false;
					this.loadingMore = false;
					uni.stopPullDownRefresh();
				}
			}
		},
		handleScrollLower() {
			console.log('[productList] scrolltolower triggered', {
				imageSearchMode: this.imageSearchMode,
				loading: this.loading,
				loadingMore: this.loadingMore,
				hasMore: this.hasMore,
				page: this.page,
				listLen: this.dynamicList.length,
			});
			if (this.imageSearchMode) {
				this.loadMoreImageSearch();
				return;
			}
			this.fetchProducts(false);
		},
		setSortType(type) {
			const nextType = type || "comprehensive";
			if (nextType === "price" && this.sortType === "price") {
				this.priceAscending = !this.priceAscending;
			} else {
				this.sortType = nextType;
				if (nextType !== "price") {
					this.priceAscending = true;
				}
			}
				if (this.imageSearchMode) {
					this.sortCurrentImageSearchList();
					return;
				}
			this.fetchProducts(true);
		},
		doSearch() {
			this.imageSearchMode = false;
			this.fetchProducts(true);
		},
		clearSearch() {
			this.searchText = '';
			// 立即清空列表，给用户即时视觉反馈
			this.dynamicList = [];
			// 退出图搜模式，重置筛选和排序
			this.imageSearchMode = false;
			this.imageSearchFilePath = "";
			this.imageSearchTotal = 0;
			this.totalCount = 0;
			this.sortType = "comprehensive";
			this.priceAscending = true;
			this.page = 1;
			this.hasMore = true;
			this.finished = false;
			// 解除 loading 锁，防止上次请求未完成时刷新被跳过
			this.loading = false;
			this.loadingMore = false;
			this.fetchProducts(true);
		},
		async queryIdInfo() {
			console.log('[queryIdInfo] 调用，SecondCategoryId:', this.SecondCategoryId);
			await this.fetchProducts(true);
			// this.form = result.data;
			// this.categoryIconList = result.data.categoryIcon.split(',')
		},
		handleUpdate(item) {
			uni.navigateTo({
				url: "/subpages/shop/addProduct/addProduct",
			});
		},
		handleDelete(item) {
			uni.showToast({
				title: "【删除】" + item.title,
				icon: "none",
			});
		},
		handleSticky(item) {
			uni.showToast({
				title: "【置顶】" + item.title,
				icon: "none",
			});
		},
		handleDownload(item) {
			uni.showToast({
				title: "【下载】" + item.title,
				icon: "none",
			});
		},
		onCart(item) {
			uni.showToast({
				title: "加入购物车: " + item.title,
				icon: "none",
			});
		},
		onSave(item) {
			uni.showToast({
				title: "一键分享: " + item.title,
				icon: "none",
			});
		},
		onBuy(item) {
			uni.showToast({
				title: "购买: " + item.title,
				icon: "none",
			});
		},
		clickCheckAll() {
			const flag = !this.isCheckedAll;
			this.groupedProducts.forEach((item) => {
				item.isChecked = flag;
			});
		},
		/**
		 * 打开筛选弹窗（SearchProductDialog）并在确认后重拉列表。
		 *
		 * 2026-10-31 说明：本方法原本只被「搜索框右侧的筛选入口」调用，该入口已按需求移除，
		 * 因此当前模板里**没有任何地方触发它**（方法本身按确认意见保留，未删）。
		 * 保留原因：弹窗、props（showSourceFilter/showCategoryFilter）、分类树拉取等一整套链路
		 * 都依赖它，删掉就得连带拆分这些代码，风险高于收益；日后若恢复入口，指回本方法即可。
		 * 维护提示：这里不会被调用属于预期状态，静态检查报“未使用的方法”时不要误删。
		 */
		async handleSearch() {
			// 【2026-10-29 修正】弹窗展示哪些区块由入口决定（见 data.filterFromCategoryEntry）：
			// 店铺主页搜索框入口 → 「更新时间 / 来源 / 标签」三项；分类入口 → 只有「更新时间」。
			// 分类入口下这里先把来源/标签条件清空：组件 open() 隐藏区块时会清空它自己的副本，
			// 父级这里再清一次作为第二道保险，保证"界面不显示 = 参数不生效"。
			// 回填仍用 Object.assign 合并（弹窗 confirm 回传的是它内部 form 的引用）；
			// SecondCategoryId 置空这条保持本页原有口径不变（从分类入口进来后确认筛选 → 切到筛选态）。
			if (this.filterFromCategoryEntry) {
				this.searchForm.sourceList = [];
				this.searchForm.sourceUserId = [];
				this.searchForm.categoryList = [];
			}
			// 【2026-10-29 新增】标签区块可见但「被浏览店铺」的分类树还没到时，先等它：
			// 否则弹窗会回退请求 /product/category/level/2（登录用户自己的分类），
			// 访客选了也筛不出这家店的商品。加载失败不影响打开弹窗（只是回到兜底口径）。
			if (this.showCategoryFilter && (!Array.isArray(this.shopCategoryTree) || this.shopCategoryTree.length === 0)) {
				await this.loadShopCategoryTree();
			}
			this.$refs.searchProductDialog.open(this.searchForm).then((res) => {
				Object.assign(this.searchForm, res);
				this.SecondCategoryId = null;
				this.imageSearchMode = false;
				this.fetchProducts(true);
			});
		},
		handleOpenSpec({ item, mode }) {
			this.currentSpecProduct = item;
			this.$nextTick(() => {
				this.$refs.selectSpecDialog.open(mode);
			});
		},
		handleUpdateCurrentSpecProduct(updatedProduct) {
			this.currentSpecProduct = updatedProduct;
		},
		/**
		 * 关闭页面级分享面板。
		 *
		 * 必须顺带调子组件的 closeSharePopup：子组件是靠 watch showSharePopup 的「值变化」
		 * 来通知页面的，只在页面把面板关掉、子组件的 showSharePopup 还停在 true 的话，
		 * 下次再点「一键分享」赋同一个 true 不会再触发 watch，面板就打不开了。
		 */
		closePageShareOverlay() {
			const list = this.$refs && this.$refs.productList;
			if (list && typeof list.closeSharePopup === 'function') {
				list.closeSharePopup();
			}
			this.pageShareOverlayOpen = false;
			this.pageShareItem = null;
		},
		/**
		 * 店铺本人操作商品（置顶/取顶、刷新、下架、上架、删除）后就地更新列表。
		 *
		 * 只做数组内 splice、不整表重建：整表替换会让子组件走「非追加 → 渐进渲染归零到 12 条」，
		 * 列表高度瞬间塌陷、滚动位置就会跳（这也是 dateProducts.vue 需要静默重拉 + scrollTop 回写的原因）。
		 * 这里连重拉都不需要，滚动位置天然不动。
		 */
		handleOwnerProductAction(payload = {}) {
			const productId = payload && payload.productId;
			if (!productId) return;
			const list = this.dynamicList || [];
			const index = this.findProductIndexById(list, productId);
			if (index < 0) return;
			if (payload.type === "delete") {
				list.splice(index, 1);
				if (Number(this.totalCount) > 0) this.totalCount = Number(this.totalCount) - 1;
			} else {
				const patch = payload.patch || {};
				list.splice(index, 1, {
					...list[index],
					...patch
				});
				if (Object.prototype.hasOwnProperty.call(patch, "isPinned")) {
					this.resortProductByPinned(productId, patch.isPinned);
				}
			}
			// 列表已本地改过，清掉搜索缓存，避免下次 fetch 命中旧缓存把它覆盖回去
			this.clearProductSearchCache();
		},
		findProductIndexById(list, productId) {
			const expected = String(productId);
			return (Array.isArray(list) ? list : []).findIndex((item) => item &&
				String(item.id || item.productId || "") === expected);
		},
		/** 置顶/取顶后的就地排序（服务端口径 isPinned desc 优先）：置顶→移到最前，取顶→放回置顶区之后 */
		resortProductByPinned(productId, isPinned) {
			const list = this.dynamicList || [];
			const index = this.findProductIndexById(list, productId);
			if (index < 0) return;
			const target = list.splice(index, 1)[0];
			if (!target) return;
			if (isPinned == 1) {
				list.unshift(target);
				return;
			}
			let insertAt = list.findIndex((item) => !item || item.isPinned != 1);
			if (insertAt < 0) insertAt = list.length;
			list.splice(insertAt, 0, target);
		},
		// 编辑后刷新
		async consumeProductListChange() {
		  const key = "__shop_product_change__";
		  const payload = uni.getStorageSync(key);
		  if (!payload || !payload.type) return false;
		  uni.removeStorageSync(key);
		  // 详情页置顶/取顶：重拉该商品以同步最新 isPinned
		  if (payload.type === "pin" && payload.productId) {
		    await this.refreshSingleProduct(payload.productId);
		    return true;
		  }
		  if (payload.type === "edit" && payload.productId) {
		    await this.refreshSingleProduct(payload.productId);
		    return true;
		  }
		  return false;
		},
		/**
		 * 刷新单个商品
		 * @param {Object} productId
		 */
    async refreshSingleProduct(productId) {
      const idStr = String(productId);
      const index = (this.dynamicList || []).findIndex(
        (item) => item && String(item.id) === idStr
      );
      if (index < 0) return;
      try {
        const res = await this.$get(
          `/product/${encodeURIComponent(idStr)}`,
          {},
          {
            showLoading: false,
          }
        );
        const product = res && res.data ? res.data : null;
        if (!product) return;
        this.dynamicList.splice(index, 1, {
          ...this.dynamicList[index],
          ...product,
        });
        this.clearProductSearchCache();
      } catch (e) { }
    },
	},
	/**
	 * 右上角「…」转发：分享当前店铺。
	 *
	 * <p>与店铺页共用同一份管理端配置（marketing-config/SHARE → shop），
	 * 保证「店铺页分享」和「搜索页分享」的标题/封面一致；未配置时回落到原本文案。</p>
	 */
	onShareAppMessage(res) {
		// 分享面板（ProductSharePanel）内的 button open-type=share 触发时 target 上没有
		// dataset.item，用面板当前商品（pageShareItem）构造单商品分享，否则会错误落到底部的
		// 店铺分享（logo 图封面），表现为"面板预览有封面、发送后卡片封面没了"（2026-10 用户实测）
		if (res && res.from === 'button' && this.pageShareItem) {
			return this.buildItemShareMessage(this.pageShareItem);
		}
		// 商品列表日期行的「微信转发」按钮：按 data-item 里的时间组信息分享该组，并异步合成整组封面
		if (res && res.from === 'button' && res.target && res.target.dataset) {
			const shareItem = res.target.dataset.item;
			const dateShare = parseTimelineDateGroupShareItem(shareItem);
			// 没有归属店铺（跨店搜索页）时不按时间组分享，避免拼出无 userid 的链接
			const shareUserId = dateShare ? (dateShare.userId || this.userId || '') : '';
			if (shareUserId) {
				const base = {
					title: dateShare.shareTitle,
					path: appendFxUserId(buildShareShopUrl('/subpages/user/dateProducts', {
						userId: shareUserId,
						date: dateShare.date,
						title: dateShare.title,
						newCount: dateShare.newCount,
						hotCount: dateShare.hotCount,
						shopLink: dateShare.shopLink || this.pageShopLink,
						from: 'share'
					})),
					imageUrl: dateShare.imageUrl || '/static/logo.jpg'
				};
				return withAsyncShareCover({
					base,
					locator: this.$refs.productList,
					coverUrls: shareItem && shareItem.coverUrls
				});
			}
		}
		const userId = this.userId || '';
		// 【变更 2026-10-23｜需求三-9 串店修复】分享路径同样只认本页权威 shopLink，
		// 不再回退共享会话缓存 —— 否则会把访客分享到"上一次访问过的店铺"。
		const shopLink = this.pageShopLink;
		const sharePath = userId
			? appendFxUserId(buildShareShopUrl('/subpages/user/user', { userId, shopLink }))
			: appendFxUserId('/pages/index/index');
		return {
			title: getShareTitle({
				shopName: (this.userInfo && this.userInfo.nickname) || '',
				fallbackTitle: '来逛逛我的相册，肯定有你喜欢的宝贝！看上联系我~'
			}),
			path: sharePath,
			imageUrl: '/static/logo.jpg'
		};
	},
	async onLoad(options) {
		console.log('[onLoad] options:', options);
		// 预取管理端分享配置，供同步的 onShareAppMessage 使用（内部缓存 5 分钟）
		loadShareConfig((url, params, opts) => this.$get(url, params, opts));
		this.fromShare = options && options.from === "share";
		if (this.fromShare) {
			initShareShopSession({
				from: options.from,
				userId: options.userId,
				shopLink: options.shopLink
			});
			// 【修复 2026-10-23｜需求三-9 串店】原先从 initShareShopSession 的返回值取 shopLink，
			// 而该函数在本页没带 shopLink 时会**沿用缓存会话里的旧值**
			// （utils/shareShopSession.js: shopLink = options.shopLink || current.shopLink），
			// 于是"上次访问过的店铺"会被当成当前店铺 → 商品/门头/分享全查错店。
			// 这里改为**只认本页 URL 带来的 shopLink**；没带就是空，后续按 userId 口径走。
			this.shareShopLink = this.decodeQueryValue(options.shopLink) || "";
			if (this.shareShopLink) {
				updateShareShopSession({ shopLink: this.shareShopLink, userId: options.userId });
			}
		}
		const titleFromQuery = this.decodeQueryValue(options && options.title);
		const keywordFromQuery = this.decodeQueryValue(options && options.keyword);
		if (options && options.userId) {
			this.userId = options.userId;
		}
		// 【2026-10-29 新增｜入口判定】先固化"是否分类入口"，必须在下面各处写入分类状态之前判定，
		// 判定依据是本页两条入口各自的 URL 签名：
		//   · 分类入口：id（店铺分类组件 Category.vue）/ category2Id、category1Id（店铺装修小/大分类）；
		//   · 店铺主页搜索框入口：只有 userId（+ keyword 或 shopLink），不带任何分类参数。
		// 结果直接决定筛选弹窗是否显示「来源」「标签」（见 computed showSourceFilter/showCategoryFilter），
		// 以及来源/标签条件是否下发（见 getSourceFilterValue / getCategoryFilterValue）。
		// 只在 onLoad 算一次：确认筛选后 SecondCategoryId 会被置空，实时判断会导致口径翻转。
		this.filterFromCategoryEntry = !!(
			(options && options.id) ||
			(options && options.category2Id) ||
			(options && options.category1Id)
		);
		if (options && options.id) {
			this.SecondCategoryId = options.id;
		}
		// 【2026-10-29 说明】两个店铺装修入口（category2Id / category1Id）始终按"分类"下发，
		// 从不写 searchForm.categoryList：入口语义是分类浏览（点分组/小分类），
		// 若写成标签条件，用户一进页面弹窗里就会出现他从没选过的标签，且会和分类参数互相覆盖。
		//   · category2Id：店铺装修的"小分类/标签"入口（店铺页 / 装修页等处的分类入口跳转）
		//   · category1Id：店铺装修的"大分类/标签分组"入口
		if (options && options.category2Id) {
			// 小分类（店铺装修标签）只映射到 SecondCategoryId；不回填 searchForm.categoryList，
			// 保证"分类浏览"与"弹窗里手选的标签"两条链路互不干扰。
			const category2Id = this.decodeQueryValue(options.category2Id);
			if (category2Id && !this.SecondCategoryId) this.SecondCategoryId = category2Id;
		}
		if (options && options.category1Id) {
			// ===== 大分类（一级分类 / 标签分组）入口 =====
			//
			// 【2026-10 再次修正：改回"按分类筛选"，不再伪造关键词】
			// 演进过程：
			//   ① 最初：请求 /product/category/sub/{category1Id} 取子分类塞进 searchForm.categoryList 当「标签筛选」，
			//      后来本页隐藏了「标签」区块，这条路就被作废了；
			//   ② 上一版：把分组名（title）当成关键词搜索，指望"关键词能搜到"。实测行不通 ——
			//      sys_product 里商品标题基本为空、正文是商品描述，分组名（如「👟鞋子（莆田货）」）
			//      在 8.2 万条商品里匹配数为 0（emoji + 括号分词后更不可能命中），点进大分类永远是空列表；
			//   ③ 现在：直接把 category1Id 作为分类筛选值下发（见 getCategoryFilterValue），
			//      由后端把一级分类展开成"自身 + 全部子分类"后匹配商品，既能带出子分类商品，
			//      列表里也不会出现一个用户根本没输入过的"关键词"。
			//
			// 保留 title 只用于页面标题（分组名），不参与任何查询条件。
			const category1Id = this.decodeQueryValue(options.category1Id);
			const groupTitle = this.decodeQueryValue((options && options.title) || '');
			if (category1Id && !this.SecondCategoryId) {
				this.Category1Id = category1Id;
				// 分组名只做展示：清掉可能残留的关键词，避免"界面没输关键词、请求里却带着关键词"的幽灵条件
				if (!String(this.searchText || '').trim()) {
					this.searchText = '';
				}
				console.log('[productList] 大分类入口按分类筛选 category1Id=', category1Id, 'title=', groupTitle);
			}
		}
		// 【2026-10-29 说明】这里原来调用 stripUnavailableFilters 无条件清空标签/来源字段
		// （配合"弹窗只显示日期"的旧口径）。现在改为按入口区分：进页面时 searchForm 的
		// sourceList/sourceUserId/categoryList 本来就是 data() 初始化的空数组，无需清空；
		// 分类入口下若仍有残留，由 handleSearch 的清空 + getSourceFilterValue/getCategoryFilterValue
		// 的入口守卫兜住（参数不生效）。
		// 时间筛选参数：初始化 searchForm 的 startTime / endTime
		if (options && (options.startTime || options.endTime)) {
			if (!this.searchForm) {
				this.searchForm = {};
			}
			this.searchForm.startTime = this.decodeQueryValue(options.startTime) || "";
			this.searchForm.endTime = this.decodeQueryValue(options.endTime) || "";
		}
		if (options && options.shopLink) {
			this.shareShopLink = this.decodeQueryValue(options.shopLink);
			updateShareShopSession({ shopLink: this.shareShopLink, userId: this.userId });
		}
		// 【2026-10-30 还原】原此处调用 loadShopDecorate() 预拉装修门头（公开接口，
		// 匿名可读，2026-10-29 起仅 H5）；该子项已按甲方要求撤回，故不再发以下请求：
		// /shop/contact-user-id、/public/shop/*、/shop/decorate/*、/user/profile/*。
		// 三端的网络行为因此回到 2026-10-23 之前。
		// 【2026-10-29 新增】预拉「被浏览店铺」的分类树，供筛选弹窗的「标签」使用。
		// 异步、静默、不 await：失败不影响任何后续逻辑（弹窗退化为兜底口径）。
		// 放在 imageSearch 分支 return 之前，保证以图搜图结果页打开筛选时也有店铺标签；
		// 分类入口模式下该模式不显示标签，方法内部会直接返回、不发请求。
		this.loadShopCategoryTree();
		if (options && String(options.imageSearch) === "1") {
			this.imageSearchMode = true;
			this.isFirstLoad = false;
			const payload = readImageSearchResult();
			if (payload) {
				// 标记「这一轮结果来自缓存」：下一次选图会替换它，避免新旧结果混在一起
				this.imageSearchCandidateSetRestored = true;
				this.applyImageSearchCandidateSet(payload.candidates, payload.items, {
					filePath: payload.filePath,
					page: payload.page,
					pageSize: payload.pageSize,
					total: payload.total
				});
			} else {
				this.dynamicList = [];
				this.hasMore = false;
				this.finished = true;
			}
			uni.setNavigationBarTitle({
				title: "以图搜图结果",
			});
			return;
		}
		if (options.title) {
			this.pageTitle = titleFromQuery;
			uni.setNavigationBarTitle({
				title: titleFromQuery,
			});
		}
		// 2026-10 说明：大分类入口（category1Id + title=分组名）在上面已经用分组名填好 searchText，
		// 列表由 onShow 首帧的 fetchProducts 自然带上该关键词，这里不再额外请求（避免重复拉取）。
		if (options.keyword) {
			this.searchText = keywordFromQuery;
			uni.setNavigationBarTitle({
				title: keywordFromQuery,
			});
		}
	},
	async onShow() {
	    // 从设置页/相册网址页切回时风格可能已变化，跟随最新生效风格
	    this.searchSurfaceStyle = readSearchSurfaceStyle();
	    if (this.imageSearchMode) {
	      this.isFirstLoad = false;
	      return;
	    }
	    const consumedChange = await this.consumeProductListChange();
	    if (!consumedChange && this.isFirstLoad) {
			this.$nextTick(
				async () => {
					await this.fetchProducts(true);
					this.isFirstLoad = false;
				}
			)
	    }
	},
};
</script>

<style lang="scss" scoped>
// 复用「动态界面」表面：底色/间隙/分隔线同源（style/search-surface.scss）
@import '../../style/search-surface.scss';
.container {
	// 底色与时间组页（dateProducts .date-products-page）一致：纯白，
	// 覆盖 search-surface(--dynamic|--classic) 的经典风格灰白 #f6f7f9
	background: #ffffff;
	height: 100vh;
	// 【2026-10-30 还原】本页已恢复原生导航栏（pages.json 不再写 navigationStyle），
	// uni-h5 会重新渲染 44px 的原生标题栏，因此高度必须扣掉它，否则底部会多出 44px 空隙。
	// 这里回到 2026-10-23 之前的 calc(100vh - 44px) 口径。
	// #ifdef H5
	height: calc(100vh - 44px);
	// #endif
	display: flex;
	flex-direction: column;
	overflow: hidden;
}

/* 【2026-10-30 还原】需求三-9 子项「列表头部复用店铺装修头部样式」已按甲方要求撤回，
   原先这里的四组样式一并删除（原样式可从提交 6b09fad6 取回）：
     .shop-decorate-header（门头容器，flex-shrink:0）
     .page-navbar-placeholder（无门头时的顶部占位）
     无背景图时的蓝色渐变兜底 / compact 压缩门头的迁移说明注释
     .page-navbar / __back / __title / __title--light / __capsule（自绘导航栏）
   本页现在用 pages.json 的原生导航栏，页首直接是搜索/筛选工具条。 */
.list-scroll {
	flex: 1;
	min-height: 0;
	/* 与时间组页（dateProducts .date-products-scroll）同间距 */
	padding: 16rpx 24rpx 40rpx;
	box-sizing: border-box;

	/* 窄滚动条，避免挡住商品：Webkit / H5 有效；微信小程序原生滚动条已经是细长条 */
	::-webkit-scrollbar {
		width: 4rpx;
		height: 4rpx;
	}

	::-webkit-scrollbar-thumb {
		background: rgba(0, 0, 0, 0.15);
		border-radius: 4rpx;
	}

	::-webkit-scrollbar-track {
		background: transparent;
	}
}

/* 多图进度/失败提示条：颜色跟随当前风格，不额外引入第三种底色 */
.image-search-notice {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 16rpx;
	margin: 0 30rpx 16rpx;
	padding: 14rpx 20rpx;
	border-radius: 16rpx;
	background: rgba(53, 118, 245, 0.08);
}

.image-search-notice__text {
	flex: 1;
	font-size: 24rpx;
	color: #3576f5;
}

.image-search-notice__action {
	flex-shrink: 0;
	font-size: 24rpx;
	font-weight: 600;
	color: #2462d8;
}

.list-footer {
	padding: 24rpx 0 40rpx;
	display: flex;
	align-items: center;
	justify-content: center;
}

.list-footer-loading {
	display: flex;
	align-items: center;
	gap: 12rpx;
}

.list-footer-text {
	font-size: 24rpx;
	color: #999;

	&--end {
		color: #bbb;
	}

	&--hint {
		color: #999;
	}
}

.category-empty-container {
	min-height: 360rpx;
	padding: 100rpx 0;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	gap: 18rpx;
}

.category-empty-text {
	font-size: 28rpx;
	color: #999;
}

.page-footer {
	position: relative;
	height: calc(110rpx + env(safe-area-inset-bottom));
	padding: 0 20rpx env(safe-area-inset-bottom);
	border-top: 1px solid #ccc;
	display: flex;
	justify-content: space-between;
	align-items: center;
}

/* ===== 顶部骨架：与「日期商品」页（时间组，subpages/user/dateProducts）同款 ===== */
.date-toolbar {
	padding: 18rpx 28rpx 12rpx;
	display: flex;
	align-items: center;
	gap: 18rpx;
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

/* 2026-10-31 变更：此处原有 .search-filter-entry / __icon / __label / --active 四条样式，
   对应搜索框右侧那个「筛选」入口（上图标 + 下文字，已选条件时文字变绿）。
   该入口已按需求从模板移除，样式随之删除，避免留下无宿主的规则。
   注意：工具栏里「搜索」按钮用的是 .date-search-action，搜索框是 .date-search，均未改动。 */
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

.date-filter-chip {
	padding: 7rpx 18rpx;
	border-radius: 22rpx;
	background: #f5f6f8;
	font-size: 22rpx;
	line-height: 30rpx;
	color: #8c929d;
}

/* 分享入口（与时间组页 dateProducts 同款）：内联 SVG 图标，不走 uview 字体 */
.date-share-entry {
	flex-shrink: 0;
	width: 64rpx;
	height: 64rpx;
	margin: 0 3rpx 0 auto;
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

.date-share-entry__icon {
	width: 40rpx;
	height: 40rpx;
	background-repeat: no-repeat;
	background-position: center;
	background-size: 100% 100%;
	background-image: url("data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHZpZXdCb3g9IjAgMCAxMDI0IDEwMjQiPjxwYXRoIGZpbGw9IiMzMDMxMzMiIGQ9Ik03NjkuNTI5IDM2NC41ODZINTcwLjkxN3YzOS43MjRoMTk4LjYxMmMyMS45MzkgMCAzOS43MjIgMTcuNzg0IDM5LjcyMiAzOS43MnY0MzYuOTQ2YzAgMjEuOTM5LTE3Ljc4NCAzOS43MjQtMzkuNzIyIDM5LjcyNEgyNTMuMTM4Yy0yMS45MzkgMC0zOS43Mi0xNy43ODYtMzkuNzItMzkuNzI0VjQ0NC4wMzFjMC0yMS45MzcgMTcuNzgyLTM5LjcyIDM5LjcyLTM5LjcySDQ1MS43NXYtMzkuNzI0SDI1My4xMzhjLTQzLjg3NSAwLTc5LjQ0NSAzNS41NjktNzkuNDQ1IDc5LjQ0NXY0MzYuOTQ2YzAgNDMuODc1IDM1LjU2OSA3OS40NDUgNzkuNDQ1IDc5LjQ0NWg1MTYuMzkxYzQzLjg3NyAwIDc5LjQ0NS0zNS41NjkgNzkuNDQ1LTc5LjQ0NVY0NDQuMDMxYy0wLjAwMS00My44NzUtMzUuNTY4LTc5LjQ0NS03OS40NDUtNzkuNDQ1eiBtLTM4OC43LTEyMi4xNTRMNDkxLjQ3MiAxMzEuNzl2MzcxLjgyNWMwIDEwLjk3MSA4Ljg5MiAxOS44NjEgMTkuODYzIDE5Ljg2MSAxMC45NjcgMCAxOS44NTktOC44OSAxOS44NTktMTkuODYxVjEzNC4wNjNsMTA4LjE0IDEwOC4zNTNhMTkuNzk4IDE5Ljc5OCAwIDAgMCAxNC4wNjIgNS44MzcgMTkuODI2IDE5LjgyNiAwIDAgMCAxNC4wMjQtNS43OTljNy43NzgtNy43NTggNy43NzgtMjAuMzI4IDAuMDM4LTI4LjA4OEw1MjQuMjk5IDcwLjkxOWExOS44MTQgMTkuODE0IDAgMCAwLTE0LjA0Mi01LjgzOWgtMC4wMmExOS44NDUgMTkuODQ1IDAgMCAwLTE0LjA0IDUuODE3TDM1Mi43NDQgMjE0LjM0OGMtNy43NTggNy43NTgtNy43NTggMjAuMzI4IDAgMjguMDg0IDcuNzYgNy43NjIgMjAuMzI4IDcuNzYyIDI4LjA4NSAweiIvPjwvc3ZnPg==");
}

.no-result {
	min-height: 60vh;
	display: flex;
	flex-direction: column;
	justify-content: center;
	align-items: center;
	text-align: center;
	transform: translateY(-100rpx);
}

.no-result--image {
	transform: none;
}

.no-result-title {
	font-size: 30rpx;
	color: #333;
	font-weight: 600;
}

.no-result-sub {
	margin-top: 16rpx;
	font-size: 26rpx;
	color: #999;
}

.loading-container {
	flex: 1;
	display: flex;
	flex-direction: column;
	justify-content: center;
	align-items: center;
}

.loading-text {
	margin-top: 20rpx;
	font-size: 26rpx;
	color: #999;
}

/* 需求9（甲方 2026-09-30）：搜图没结果时留在当前背景上的提示条。
   与首页 / 搜图中心同一套视觉（同底色/圆角/字号），不引入第三套配色。 */
.image-search-tip {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 16rpx;
	margin: 16rpx 30rpx 0;
	padding: 14rpx 20rpx;
	border-radius: 16rpx;
	background: rgba(53, 118, 245, 0.08);
}

.image-search-tip__text {
	flex: 1;
	font-size: 24rpx;
	color: #3576f5;
}

.image-search-tip__close {
	flex-shrink: 0;
	font-size: 24rpx;
	font-weight: 600;
	color: #2462d8;
}
</style>
