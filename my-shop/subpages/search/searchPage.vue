<template>
	<!-- 包裹层：弹窗/对话框必须放在 scroll-view 之外。
	     小程序中 scroll-view 内的 position:fixed 元素会受滚动容器影响，
	     导致弹窗位置/层级与其它页面（首页、商品列表、店铺页）不一致。
	     此处结构与 index.vue / productList.vue / user.vue 保持一致。 -->
	<view class="search-page-wrap">
	<scroll-view scroll-y class="search-page search-surface" :class="searchSurfaceClass"
		:style="{ height: '100vh' }"
		:refresher-enabled="_refresherEnabled"
		<!-- #ifdef APP-PLUS -->
		:refresher-default-style="_appRefreshStyle"
		<!-- #endif -->
		:refresher-triggered="refreshTriggered"
		:lower-threshold="120"
		@refresherrefresh="onScrollViewRefresh"
		@scrolltolower="handleScrollToLower">
	<!-- #ifdef APP-PLUS -->
	<view v-if="refreshTriggered" class="app-refresh-indicator">
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
	</view>
	<!-- #endif -->
		<view class="search-toolbar search-surface__bar">
			<view class="search-box">
				<u-icon name="search" size="30" color="#8a8a8a"></u-icon>
				<input v-model="keyword" class="search-input" :placeholder="uiText.placeholder" confirm-type="search"
					@input="resetPhoneSearch" @confirm="handleSearch" />
				<u-icon v-if="keyword" name="close-circle-fill" size="28" color="#b7bfcc"
					@click="clearKeyword"></u-icon>
				<!-- 需求5：搜图图标原来只有 88x26rpx / 30x30rpx 的可点区域，
				     点偏一点就落到输入框/搜索按钮上，表现为“搜图按钮点不动”。
				     外面包一层与搜索框同高的热区，图标尺寸与视觉完全不变。 -->
				<view class="search-icon-hit search-icon-hit--album" @tap.stop="openImageSearchOptions">
					<image src="https://qaw.wwyxc.xyz/api/files/images/public/pzzt.png" mode="aspectFit"
						class="search-icon search-icon--album"></image>
				</view>
				<view class="search-icon-hit search-icon-hit--camera" @tap.stop="openImageSearchOptions">
					<image src="https://qaw.wwyxc.xyz/api/files/images/public/camera2.png" mode="aspectFit"
						class="search-icon search-icon--camera"></image>
				</view>
			</view>
			<!-- 2026-10-31 变更：删除「搜索框右侧」的筛选入口（原上图标 + 下文字「筛选」，点击 openFilterDialog）。
			     原来做什么：夹在搜索框与「搜索」按钮之间，作为本页进入全局筛选弹窗的第二个入口，
			     并按 hasActiveFilter 高亮提示“当前结果已被条件过滤”。
			     为什么删：甲方要求搜索框右侧只保留「搜索」按钮，不再显示筛选入口。
			     改成什么：这里只剩「搜索」按钮；搜索框因此获得更多横向空间，布局与结构不动。
			     副作用：筛选能力本身没有删除——排序栏右侧的 filter-icon 仍调用 openFilterDialog，
			     日期/来源/价格等筛选参数与筛选桥（saveBridgedFilter）逻辑完全不变；
			     随之 computed 里的 hasActiveFilter / filterIconSrc 已无使用方，一并删除；
			     仅用于该入口的 .search-filter-entry* 样式也已删除。 -->
			<view class="search-action" @click="handleSearch">{{ uiText.search }}</view>
			<view class="search-close" @click="closeToSearchHub">
				<u-icon name="close" size="26" color="#6d7789"></u-icon>
			</view>
		</view>

		<view v-if="resultMode !== 'phone'" class="sort-bar search-surface__bar">
			<view class="sort-tabs">
				<view class="sort-tab" :class="{ 'sort-tab--active': sortType === 'comprehensive' }"
					@click="setSortType('comprehensive')">
					{{ uiText.comprehensive }}
				</view>
				<view class="sort-tab" :class="{ 'sort-tab--active': sortType === 'new' }" @click="setSortType('new')">
					{{ uiText.newest }}
				</view>
				<view class="sort-tab sort-tab--price" :class="{ 'sort-tab--active': sortType === 'price' }"
					@click="setSortType('price')">
					{{ uiText.price }}
					<view class="sort-arrows">
						<u-icon name="arrow-up" size="16"
							:color="sortType === 'price' && priceAscending ? '#3576f5' : '#a6afbf'"></u-icon>
						<u-icon name="arrow-down" size="16"
							:color="sortType === 'price' && !priceAscending ? '#3576f5' : '#a6afbf'"></u-icon>
					</view>
				</view>
			</view>
			<text class="search-layout-toggle" @tap="toggleResultLayout">{{compactResults ? '图文模式' : '简洁列表'}}</text>
			<image src="https://qaw.wwyxc.xyz/api/files/images/public/filter.png" class="filter-icon"
				@click="openFilterDialog"></image>
		</view>

		<!--
			2026-11-02 新增：搜图切片条（需求「AI 识别拆分整件商品与各个细节局部」）。
			为什么放在这里：搜索栏与排序栏固定不动，切片条紧贴结果区顶部，
			用户上传图片后第一眼就能看到「整件商品 + 细节1/2/3」的横向缩略图。
			只在上传了「一张图且后端拆出了细节候选」时显示：
			  · 多图合并搜索仍用原来的合并列表，切片条会与“合并”语义冲突；
			  · 单图没有细节候选时只显示原来的单个候选项，不额外占一行。
			点击切片的事件统一交给 handleImageSearchSliceSelect，由它决定是
			“用整件商品搜”还是“用选中局部图搜”。
		-->
		<view v-if="showImageSearchSliceStrip" class="image-search-slice-wrap">
			<ImageSearchSliceStrip
				:slices="imageSearchSlices"
				:active-key="activeImageSearchSliceKey"
				:loading-key="imageSearchSliceLoadingKey"
				@select="handleImageSearchSliceSelect"
			/>
		</view>

		<view v-if="resultMode === 'image'" class="result-mode-tag">
			{{ uiText.imageResult }}
		</view>
		<!-- 图七：多图时改为「合并去重 + 按相似度统一排序」的单一列表。
		     候选 tab（切换/删除）会与合并语义冲突，故合并态不再显示可切换的 tab；
		     但**必须让用户看见自己上传的图**（甲方反馈：首页传图搜完跳到本页看不到上传的图），
		     所以这里补一条只读的「查询图」缩略条（图八：点某张 = 看这张图自己的结果，
		     再点同一张回合并视图；不可切换的缩略图仍走放大预览）。 -->
		<!-- 切片条已经承担“切图/选局部”的职责时，隐藏旧的候选 tab，避免同一屏出现两套缩略图 -->
		<view
			v-if="resultMode === 'image' && !imageSearchUseMergedList && !showImageSearchSliceStrip"
			class="search-candidate-wrap"
		>
			<ImageSearchCandidateTabs
				:candidates="imageSearchCandidates"
				:active-index="activeImageSearchCandidateIndex"
				removable
				@select="handleImageSearchCandidateSelect"
				@remove="handleImageSearchCandidateRemove"
			/>
		</view>
		<!-- 查询图缩略条：合并态（tab 已隐藏）或候选条只显示「后端裁剪块」时展示，避免用户以为图没传上去 -->
		<view
			v-if="resultMode === 'image' && showQueryImageStrip && !showImageSearchSliceStrip"
			class="query-image-strip"
			:class="{ 'query-image-strip--standalone': !imageSearchUseMergedList }"
		>
			<text class="query-image-strip__label">查询图</text>
			<scroll-view scroll-x class="query-image-strip__scroll" :show-scrollbar="false">
				<view class="query-image-strip__content">
					<image
						v-for="item in imageSearchQueryImages"
						:key="item.key"
						class="query-image-thumb"
						:class="{
							'query-image-thumb--failed': item.failed,
							'query-image-thumb--active': item.key === imageSearchActiveQueryImageKey
						}"
						:src="item.filePath"
						mode="aspectFill"
						@click="toggleQueryImageResult(item)"
						@longpress="previewQueryImages(item.key)"
					></image>
				</view>
			</scroll-view>
		</view>
		<view v-if="resultMode === 'image' && imageSearchUseMergedList" class="result-merged-notice">
			<text class="result-merged-notice__text">{{ imageSearchMergedNoticeText }}</text>
			<text v-if="imageSearchMergedFetching" class="result-merged-notice__loading">合并中…</text>
		</view>
		<view v-if="resultMode === 'image' && imageSearchBatchNotice" class="result-batch-notice">
			<text class="result-batch-notice__text">{{ imageSearchBatchNotice }}</text>
			<text v-if="imageSearchHasFailedCandidate" class="result-batch-notice__action"
				@click="imageSearchRetryFailedCandidate">{{ uiText.retry }}</text>
		</view>

		<view v-if="resultMode === 'phone'" class="phone-search-results">
			<text class="phone-search-title">用户搜索结果</text>
			<view v-if="phoneSearchLoading" class="phone-search-state">搜索中…</view>
			<view v-else-if="phoneSearchError" class="phone-search-state" @tap="searchPhoneFriend">{{phoneSearchError}} · 点击重试</view>
			<template v-else>
				<view v-for="friend in phoneFriends" :key="friend.id" class="phone-search-row" @tap="openPhoneFriend(friend)">
					<image :src="friend.avatarUrl || '/static/default-avatar.png'" mode="aspectFill" />
					<text class="phone-search-name">{{friend.nickname || '用户'}}</text>
					<text class="phone-search-entry">{{friend.isFollowing ? '已关注 · 进入店铺 ›' : '进入店铺 ›'}}</text>
				</view>
				<view v-if="phoneSearchDone && !phoneFriends.length" class="phone-search-state">未找到用户</view>
				<view v-else-if="!phoneSearchDone" class="phone-search-state">输入完整手机号后点击搜索</view>
			</template>
		</view>
		<view v-else class="result-list search-surface__list">
			<!-- 图搜从“选完图”到“接口返回”期间也算初始化中：此时列表可能为空，
			     必须显示 loading 而不是“未找到相似商品”空态，避免二次搜图先闪空态。 -->
			<view v-if="!initialized || ((loading || imageSearchPending || imageSearchBatchRunning) && dynamicList.length === 0)" class="result-initializing">
				<u-loading mode="circle" size="38"></u-loading>
			</view>
			<view v-else-if="showImageSearchEmptyState" class="result-empty">
				<text class="result-empty__title">{{ imageSearchEmptyTitle }}</text>
				<text class="result-empty__sub">{{ imageSearchEmptySubTitle }}</text>
			</view>
			<template v-else>
				<DynamicList :dynamicList="dynamicList" :compact="compactResults" mode="all" owner-aware-actions is-page
						@refresh-list="handleListRefresh"
						@progressive-render-complete="handleImageSearchListRenderComplete"></DynamicList>
					<u-loadmore v-if="dynamicList.length > 0 && (resultMode !== 'image' || imageSearchListRenderComplete)" :status="loadStatus" margin-top="24"
						margin-bottom="30" />
			</template>
		</view>

	</scroll-view>

		<!-- 2026-10 新增：show-category=false 隐藏「标签」区块（甲方要求搜索页不提供标签筛选），
		     隐藏后本页也不再下发 categoryList（见 buildTextSearchParams）。
		     2026-10-31 同步修订：原文还指向 hasActiveFilter，该计算属性因「搜索框右侧筛选入口」
		     被移除而一并删除，故此处改为只指向 buildTextSearchParams，避免注释指向不存在的东西。
		     2026-11-01 合并 master 结论：对方把内容筛选整体搬到「更多应用 → 隐藏设置2」，
		     并删除了 SearchProductDialog 的 show-content-filters 声明（现 props 只剩
		     categoryTree/shopUserId/shopLink/showDate/showSource/showCategory）。
		     继续传一个不存在的 prop 等于死参数、还会让人误以为本页仍能切内容筛选，
		     因此按 master 侧去掉该 prop；内容筛选的开关请到「隐藏设置2」里设置。 -->
		<SearchProductDialog ref="searchProductDialog" :show-category="false"></SearchProductDialog>
		<VipRelease ref="vip_release" />

		<!-- 搜图上传来源弹窗：苹果端（APP-PLUS）用共用组件，样式与小程序原生弹窗一致；
		     微信小程序 / H5 不渲染（仍走原生 showActionSheet，基准不动）。 -->
		<!-- #ifdef APP-PLUS -->
		<ImageSearchSourceSheet :visible.sync="imageSearchSourceSheetVisible"
			@select="handleImageSearchSourceSheetSelect" @cancel="handleImageSearchSourceSheetCancel" />
		<!-- #endif -->

	</view>
</template>

<script>
import { createHiddenSettings2Mixin } from '@/utils/hiddenSettings2.js';
import { contentFilterParams } from '@/utils/productListQuery.js';
import { syncSearchHistory } from './searchHistory.js';
	import baseURL from '@/utils/BaseUrl';
	import {
		IMAGE_SEARCH_BENEFIT_NAME,
		IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
		IMAGE_SEARCH_REQUEST_TIMEOUT,
		buildImageSearchFormData,
		toImageSearchFilterCsv,
		clearImageSearchResult,
		createImageSearchTrace,
		finishImageSearchLoading,
		getImageSearchError,
		getImageSearchResponseError,
		getImageSearchCandidateSelection,
		updateImageSearchCandidateResult,
		normalizeImageSearchResponse,
		readImageSearchResult,
		startImageSearchLoading,
		uploadImageSearchWithRetry
	} from '@/utils/imageSearch.js';
	// 搜图切片条（整件商品 + 细节局部）：纯函数生成视图模型，组件只负责展示。
	// 与后端 candidates 的映射规则、稳定 key 规则全部收敛在 utils/imageSearchSlices.js，
	// 页面只做“点哪片就用哪片搜”的接线，避免把易错的 key 拼装散落在模板里。
	import {
		buildImageSearchSlices,
		resolveActiveImageSearchSliceKey
	} from '@/utils/imageSearchSlices.js';
	import ImageSearchCandidateTabs from '@/components/ImageSearchCandidateTabs/ImageSearchCandidateTabs.vue';
	// 放在子包内（subpages/search/components/…）：主包已接近 2MB 上限，
	// 与 ImageSearchHistoryStrip 的存放口径一致，避免主包体积报警。
	import ImageSearchSliceStrip from '@/subpages/search/components/ImageSearchSliceStrip/ImageSearchSliceStrip.vue';
	import SearchProductDialog from '@/components/SearchProductDialog/SearchProductDialog.vue';
	import VipRelease from '@/components/Vip/release';
	import imageSearchMulti from '@/mixins/imageSearchMulti.js';
	// 搜图「上传来源」弹窗：平台差异（小程序原生弹窗 / 苹果端共用组件）收敛在这个 mixin 里
	import imageSearchSourceSheet from '@/mixins/imageSearchSourceSheet.js';
	import { getSearchSurfaceClass, readSearchSurfaceStyle } from '@/utils/searchSurfaceStyle.js';
	// 【合并说明 2026-10-22】两侧新增的是两个互不替代的工具模块，必须都保留：
	//   · ours（genter/1.0.0）：筛选桥，本页改了筛选后写进 storage，来源页返回时读回；
	//   · theirs（master）：商品列表公共方法，响应解析/分页判定/筛选 CSV 与其它列表页共用口径。
	// 下方代码同时用到 saveBridgedFilter（改筛选时写入）与 normalizeProductListResponse 等
	// （解析列表响应、判断是否还有下一页），少任何一个都会在运行时抛未定义。
	// 甲方需求（一-1-4 第③点）：本页改了筛选后写进筛选桥，来源页返回时读回。
	import { saveBridgedFilter } from '@/utils/searchFilterBridge.js';
	// 商品列表公共方法：响应解析 / 分页判定 / 筛选 CSV 与店铺页、时间组页、分类页共用一套口径
	import {
		normalizeProductListResponse,
		resolveProductListHasMore,
		toFilterCsv
	} from '@/utils/productListQuery.js';

	const getDefaultSearchForm = () => ({
		startTime: '',
		endTime: '',
		sourceList: [],
		// 来源用户的 id 列表：请求参数会用到（见 buildTextSearchParams），
		// 之前只存在于弹窗返回值里、回填时被丢掉，导致「来源」筛选实际不生效。
		sourceUserId: [],
		// 2026-10 变更：本页筛选弹窗已隐藏「标签」（show-category=false），标签条件不再生效。
		// 字段仍保留声明，因为筛选弹窗 open()/confirm 会读写它、把返回值原样回填；
		// 去掉声明会在 Vue2 下让后续赋值失去响应性并触发多余告警。
		// 真正生效的拦截点：onLoad 不再按 categoryId 预置、buildTextSearchParams 不再下发、
		// openFilterDialog 回填时强制清空（见各处注释）。
		categoryList: []
	});
	const SEARCH_HISTORY_STORAGE_KEY = '__search_page_history__';

	export default {
		mixins: [createHiddenSettings2Mixin(function () { return this.refreshData(); }), imageSearchMulti, imageSearchSourceSheet],
		components: {
			ImageSearchCandidateTabs,
			ImageSearchSliceStrip,
			SearchProductDialog,
			VipRelease
		},
		data() {
			return {
				uiText: {
					placeholder: '\u6807\u9898/\u7b80\u79f0/\u641c\u7d22\u7801/\u8d27\u53f7',
					search: '\u641c\u7d22',
					loadFailed: '\u52a0\u8f7d\u5931\u8d25',
					loginRequired: '\u8bf7\u5148\u767b\u5f55',
					selectImageFailed: '\u9009\u62e9\u56fe\u7247\u5931\u8d25',
					selectFileFailed: '\u9009\u62e9\u6587\u4ef6\u5931\u8d25',
					retry: '\u91cd\u8bd5',
					imageFailed: '\u56fe\u7247\u641c\u7d22\u5931\u8d25',
					emptyImage: '\u6682\u65e0\u4ee5\u56fe\u641c\u56fe\u7ed3\u679c',
					emptyImageFailedTip: '\u70b9\u51fb\u4e0a\u65b9\u7ea2\u6846\u7f29\u7565\u56fe\u53ef\u91cd\u8bd5\u8be5\u5f20',
					emptyImageTip: '\u53ef\u70b9\u51fb\u641c\u7d22\u6846\u4e2d\u7684\u76f8\u673a\u56fe\u6807\u91cd\u65b0\u9009\u62e9\u56fe\u7247',
					uploadFailed: '\u56fe\u7247\u4e0a\u4f20\u5931\u8d25\uff0c\u8bf7\u91cd\u8bd5',
					recognizing: '\u8bc6\u522b\u4e2d...',
					noSimilar: '\u672a\u627e\u5230\u76f8\u4f3c\u5546\u54c1',
					// 2026-10-29 新增：关键词没匹配到任何商品时的提示（此时列表为空，不再回退展示相似商品）
					keywordNotMatched: '关键词未匹配到商品',
					imageResult: '\u4ee5\u56fe\u641c\u56fe\u7ed3\u679c',
					comprehensive: '\u7efc\u5408',
					newest: '\u4e0a\u65b0',
					price: '\u4ef7\u683c'
				},
				keyword: '',
				dynamicList: [],
				imageSearchItems: [],
				imageSearchCandidates: [],
				activeImageSearchCandidateIndex: -1,
				imageSearchCandidateFallbackItems: [],
				imageSearchCandidateBaseMeta: null,
				candidateSearchLoading: false,
				imageSearchFilePath: '',
				// 结果页从缓存恢复过上一轮结果：下一次选图替换它，之后的选择累加（多图）
				imageSearchCandidateSetRestored: false,
				// 图七：多图「合并去重 + 按相似度统一排序」的合并池。
				// 同一商品在多张图里都命中时，只保留相似度最高的那一条。
				imageSearchMergedItems: [],
				// 正在后台把其余图片的结果补进合并池（防止并发重复请求）
				imageSearchMergedFetching: false,
				// 图八：用户当前点开的是「哪一张查询图自己的结果」（值为 imageSearchQueryImages 里的 key）。
				// 默认 null = 合并视图，进入结果页的默认行为（合并去重 + 按相似度排序）完全不变。
				imageSearchActiveQueryImageKey: null,
				// 切进单图视图之前记录的合并视图分页/元信息；切回合并视图时原样还原，
				// 免得把某一张图的 page/hasMore/候选 id 残留在合并视图上。
				imageSearchMergedViewSnapshot: null,
				// 搜索界面复用的「动态界面」表面：动态风格(style2) / 经典风格(style1，读不到时兜底)
				searchSurfaceStyle: readSearchSurfaceStyle(),
				compactResults: uni.getStorageSync('search_result_layout_' + (uni.getStorageSync('id') || 'guest')) === 'list',
				imageSearchTotal: 0,
				imageSearchListRenderComplete: true,
				// 以图搜图首页与续页必须使用同一页大小；接口首屏返回 50 条时，
				// 底部“加载更多”应在这 50 条全部渲染完成后才出现。
				imageSearchPageSize: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
				imageSearchFormData: null,
				// 2026-10 新增：服务端"关键词软过滤兜底"标记。
				// true 表示本轮图搜带的关键词把所有图片召回结果都滤空了，服务端已回退为纯图搜。
				// 用途：本轮结束时给用户一句明确提示，避免他以为"关键词生效了但没东西"或"搜图坏了"。
				imageSearchKeywordIgnored: false,
				resultMode: 'text',
				phoneFriends: [],
				phoneSearchLoading: false,
				phoneSearchDone: false,
				phoneSearchError: '',
				phoneSearchRequestId: 0,
				phoneSearchKeyword: '',
				sortType: 'comprehensive',
				priceAscending: true,
				searchForm: getDefaultSearchForm(),
				// 甲方需求（一-1-4 第③点）：来源页带过来的筛选回传桥 key（空 = 无需回传，
				// 例如从首页直接搜图）。本页改筛选后按它写桥。
				filterKey: '',
				page: 1,
				pageSize: 10,
				loading: false,
				hasMore: true,
				loadStatus: 'loadmore',
				latestRequestId: 0,
					latestImageSearchRequestId: 0,
					imageSearchTrace: null,
				initialized: false,
				textSearchCache: {}
			};
		},
		onLoad(options) {
			this._phoneSearchDisposed = false;
			if (options && options.keyword) {
				this.keyword = this.decodeQueryValue(options.keyword);
			}
			// 2026-10 变更：本页筛选弹窗已隐藏「标签」，标签筛选整体停用，
			// 原来这里会按 URL 的 categoryId/categoryName 预置 searchForm.categoryList，
			// 现在保持 categoryList 为空（getDefaultSearchForm 的初值），
			// 既不会让入口高亮，也不会再进入 buildTextSearchParams 下发 categoryList。
			// categoryId/categoryName 参数本身保留在 URL 上不报错（兼容旧链接），只是不再参与筛选。
			//
			// 【风险提示】搜索中心（subpages/search/searchCenter）"按分类搜索"会带 categoryId 跳到本页
			// （searchCenter.navigateToResult）。按本次需求本页标签筛选一律不生效：
			// 传了 categoryId 时本页会改为"按分类名作为关键词搜索"（见下方兜底），
			// 这是不新增接口参数前提下成本最低的替代，避免该入口点了没反应。
			// 若后续要求严格按分类过滤，应改为把 categoryId 换成专门的接口参数（而不是走筛选弹窗的标签）。

			// 2026-10 新增：带 categoryId 跳进来时，用分类名兜底作为搜索关键词。
			// 原行为：onLoad 把 categoryId 写进 searchForm.categoryList 当标签筛选。
			// 改后：标签不再参与任何请求，若该 URL 不带关键词（搜索中心只点分类不输关键词的情况），
			// 页面会停在空白初始态、什么都不搜。这里把分类名填进关键词，保证进页就有结果列表。
			// 有关键词时保持原行为（关键词优先，绝不覆盖用户输入的关键词）。
			const entryCategoryId = options && options.categoryId
				? this.decodeQueryValue(options.categoryId)
				: '';
			if (entryCategoryId && !String(this.keyword || '').trim()) {
				const entryCategoryName = options && options.categoryName
					? this.decodeQueryValue(options.categoryName)
					: '';
				if (entryCategoryName) this.keyword = entryCategoryName;
			}
			if (options && String(options.imageSearch) === '1') {
				this.restoreImageSearchResults();
				this.initialized = true;
			}
			// 甲方需求（一-1-4 第③点）：来源页（如店铺时间组页）带过来的筛选回传桥 key。
			// 本页改筛选后按它写桥，来源页返回时读回，实现“搜图时改的筛选同样作用于后续文字搜索”。
			if (options && options.filterKey) {
				this.filterKey = this.decodeQueryValue(options.filterKey);
			}
		},
		onShow() {
			// 从设置页/相册网址页切回时风格可能已变化，跟随最新生效风格
			this.searchSurfaceStyle = readSearchSurfaceStyle();
			if (!this.initialized) {
				this.initialized = true;
				this.refreshData();
			}
			else if (this.resultMode === 'phone') this.refreshData();
		},
		onHide() { if (this.resultMode === 'phone') this.resetPhoneSearch(); },
		onUnload() { this._phoneSearchDisposed = true; this.resetPhoneSearch(); this.latestRequestId++; this.latestImageSearchRequestId++; },
		onPullDownRefresh() {
			if (this.resultMode === 'image') {
				uni.stopPullDownRefresh();
				return;
			}
			this.refreshData();
		},
		onReachBottom() {
			if (this.resultMode === 'image') {
				this.loadMoreImageSearch();
				return;
			}
			this.loadMore();
		},
		computed: {
			/**
			 * 2026-10-31 变更：此处原有 hasActiveFilter / filterIconSrc 两个计算属性，已删除。
			 * 原来做什么：hasActiveFilter 判断「日期/来源/价格等内容条件是否有值」，用于给搜索框
			 *   右侧的筛选入口做绿色高亮；filterIconSrc 按该状态返回灰色/高亮筛选图标。
			 * 为什么删：那个筛选入口已按需求移除，两者在模板中再无使用方（已全量检索确认，
			 *   本页其余逻辑不读取它们），保留会成为永远为假的死代码，容易误导后续维护。
			 * 副作用：无。筛选是否生效只取决于 searchForm 与 buildTextSearchParams /
			 *   contentFilterParams，与这两个“仅用于展示状态”的计算属性无关；
			 *   排序栏右侧 filter-icon 的点击仍然直接调用 openFilterDialog()。
			 * 若将来重新需要“已筛选中”的视觉提示，应从 searchForm 重新派生，不要恢复旧引用。
			 * 【2026-11-01 合并 master 结论】master 侧把 hasActiveFilter 改成"含
			 *   contentFilterParams(hiddenSettings2)"，用于给搜索框右侧的筛选入口做高亮；
			 *   但本页那处入口已在 2026-10-31 按需求移除（模板与 .search-filter-entry* 样式都不在了），
			 *   合并结果中这两个计算属性没有任何使用方，故仍取"删除"这一侧。
			 *   内容筛选的生效方式不受影响：由 buildTextSearchParams / contentFilterParams 负责，
			 *   开关已迁到「更多应用 → 隐藏设置2」。
			 */
			/** 当前生效风格对应的表面类名（页面底色 / 卡片间隙 / 工具条底色同源） */
			searchSurfaceClass() {
				return getSearchSurfaceClass(this.searchSurfaceStyle);
			},
			/** 图搜模式下没有可展示结果时的空态（含「候选被全部删除」与「该图搜索失败」两种） */
			showImageSearchEmptyState() {
				// 本轮搜图从选图到接口返回前都算“未完成”：imageSearchPending 覆盖
				// “选图后、批次启动前”的空窗期，imageSearchBatchRunning 覆盖批次执行期。
				// 这两个标记为 true 时即使列表为空也不能渲染空态，否则二次搜图会先闪
				// “未找到相似商品”，等接口返回后才被结果替换。
				return this.resultMode === 'image' && this.initialized && !this.loading
					&& !this.imageSearchPending && !this.imageSearchBatchRunning
					&& (!this.dynamicList || this.dynamicList.length === 0);
			},
			imageSearchEmptyTitle() {
				return this.imageSearchHasFailedCandidate ? this.uiText.imageFailed : this.uiText.noSimilar;
			},
			imageSearchEmptySubTitle() {
				return this.imageSearchHasFailedCandidate ? this.uiText.emptyImageFailedTip : this.uiText.emptyImageTip;
			},
			/**
			 * 图七：是否用「多图合并列表」展示。
			 * 只有图搜模式且确实选了多张图时才合并；单图仍走原来的单条候选逻辑，
			 * 避免改变单图搜图的既有行为。
			 *
			 * 2026-11-02 修正：判断口径从「候选数量 > 1」改为「上传图片张数 > 1」。
			 * 原口径把「一张图被后端拆成多个局部」误判成多图，导致：
			 *   ① 顶部候选条被隐藏，用户看不到自己上传的图 / 拆出来的局部；
			 *   ② 各局部结果被合并成一个列表，无法“点某一片只搜这一片”。
			 * 现在单图拆片走切片条（showImageSearchSliceStrip），多图仍走合并列表。
			 */
			imageSearchUseMergedList() {
				if (this.resultMode !== 'image') return false;
				return this.imageSearchUploadedImageCount > 1;
			},
			/** 本次图搜实际用到的上传图片张数（按 pickId / 原图路径去重） */
			imageSearchUploadedImageCount() {
				return this.countImageSearchUploadedImages(this.imageSearchCandidates);
			},
			/**
			 * 候选里是否存在「后端裁剪出来的细节局部」。
			 *
			 * 判定条件刻意排除：
			 *   · __synthetic：页面为整件商品/单图兜底生成的合成候选，不是后端裁剪块；
			 *   · __sliceKind === 'full'：整件商品切片本身；
			 *   · __failed：失败占位没有可用的裁剪图。
			 * 只有真正带 imageUrl 的后端裁剪候选才算“细节”，否则普通单图搜索
			 * 也会被误判成拆片模式，平白多出一条没有细节的切片条。
			 */
			imageSearchHasDetailCandidates() {
				const candidates = Array.isArray(this.imageSearchCandidates)
					? this.imageSearchCandidates.filter(Boolean) : [];
				return candidates.some((candidate) => {
					if (!candidate || candidate.__failed) return false;
					if (candidate.__synthetic || candidate.__sliceKind === 'full') return false;
					return !!String(candidate.imageUrl || '').trim();
				});
			},
			/**
			 * 是否处于「单图拆片」模式。
			 * 只有一张上传图、且后端确实裁出了细节局部时才成立；
			 * 多图（合并列表）与普通单图（无细节）都保持原行为。
			 */
			imageSearchSliceMode() {
				if (this.resultMode !== 'image') return false;
				if (this.imageSearchUploadedImageCount > 1) return false;
				return this.imageSearchHasDetailCandidates;
			},
			/**
			 * 顶部切片条数据：整件商品 + 细节1/2/3。
			 * 生成规则集中在 utils/imageSearchSlices.js（纯函数、可单测），
			 * 这里只负责把「当前这张上传图的原图路径」传进去做整件兜底。
			 */
			imageSearchSlices() {
				if (!this.imageSearchSliceMode) return [];
				const candidates = Array.isArray(this.imageSearchCandidates)
					? this.imageSearchCandidates.filter(Boolean) : [];
				const fullCandidate = candidates.find((candidate) => candidate && candidate.__sliceKind === 'full');
				const sourceFilePath = (fullCandidate && fullCandidate.__sourceFilePath)
					|| (candidates[0] && candidates[0].__sourceFilePath)
					|| this.imageSearchFilePath
					|| '';
				return buildImageSearchSlices(candidates, { sourceFilePath });
			},
			/** 是否展示顶部切片条：至少要有「整件商品 + 1 个细节」才值得占一行 */
			showImageSearchSliceStrip() {
				return this.imageSearchSliceMode && this.imageSearchSlices.length > 1;
			},
			/** 当前选中的切片 key（'full' 或 'detail:<候选id>'），驱动切片条高亮 */
			activeImageSearchSliceKey() {
				return resolveActiveImageSearchSliceKey(
					this.imageSearchCandidates,
					this.activeImageSearchCandidateIndex
				);
			},
			/**
			 * 正在重新识别的切片 key。
			 * candidateSearchLoading 是所有候选补拉共用的全局标记，页面上同时只会有一个
			 * 切片在加载（点击后立即请求），因此直接高亮当前选中项即可。
			 */
			imageSearchSliceLoadingKey() {
				if (!this.candidateSearchLoading) return '';
				return this.activeImageSearchSliceKey;
			},
			/**
			 * 本次图搜实际用到的「上传图片」列表（按 __pickId / 原图路径归并去重）。
			 *
			 * 关键点一：一个候选 ≠ 一张图。一张截图可能切出 3 个区域，就是 3 个候选，
			 *   但用户眼里只上传了 1 张图。必须按「图片」维度归并，否则文案会骗人
			 *   （"已合并 3 张图" 而用户只传了 1 张）。
			 *
			 * 关键点二：首页传图这条路（pages/index → writeImageSearchResult）写进缓存的
			 *   candidates 是**后端原始候选**，只有 {id, label:"候选图N", imageUrl: 裁剪块base64}，
			 *   **没有** __sourceFilePath / __pickId。此时必须回退到
			 *   this.imageSearchFilePath（缓存里的 filePath，即用户真正上传的那张原图），
			 *   否则缩略条会拿裁剪块当"上传的图"显示，且一张图会被数成 N 张。
			 */
			imageSearchQueryImages() {
				const candidates = Array.isArray(this.imageSearchCandidates)
					? this.imageSearchCandidates.filter(Boolean) : [];
				// 兜底原图：缓存/上一轮上传的原图路径（首页传图这条路唯一的原图来源）
				const fallbackSource = String(this.imageSearchFilePath || '');
				const map = new Map();
				candidates.forEach((candidate, index) => {
					// 优先原图；只有在完全没有原图信息时才退化成候选自带的图（可能是裁剪块）
					const sourceFilePath = (candidate && candidate.__sourceFilePath)
						|| fallbackSource
						|| '';
					const filePath = sourceFilePath || (candidate && candidate.imageUrl) || '';
					// 去重键：有 pickId 用 pickId；否则用原图路径（同一张图的多个裁剪块会归并成 1 张）；
					// 连原图都没有时只能按候选逐条列出
					const key = String((candidate && candidate.__pickId)
						|| sourceFilePath
						|| `${filePath}#${index}`);
					if (map.has(key)) {
						// 同一张图只要有一个候选成功，就算这张图识别成功
						const exist = map.get(key);
						if (!candidate.__failed) exist.failed = false;
						if (!exist.filePath && filePath) exist.filePath = filePath;
						return;
					}
					map.set(key, {
						key,
						filePath,
						label: (candidate && (candidate.__pickLabel || candidate.label)) || `图${map.size + 1}`,
						index,
						failed: !!candidate.__failed
					});
				});
				// 补一条「缓存里的上传原图」：普通商品图后端 candidates 为空（Java 只在识别出多块内容时
				// 才下发裁剪候选），此时候选条与候选列表都没有任何图 —— 用户就完全看不到自己传的图。
				if (fallbackSource) {
					const covered = Array.from(map.values()).some((item) => item.filePath === fallbackSource);
					// 多图路径的每个候选都自带 __sourceFilePath，各自已入列，不要再补一张
					const candidatesHaveOwnSource = candidates.some((candidate) => candidate && candidate.__sourceFilePath);
					if (!covered && !candidatesHaveOwnSource) {
						map.set(fallbackSource, {
							key: fallbackSource,
							filePath: fallbackSource,
							label: '图1',
							index: -1,
							failed: false
						});
					}
				}
				return Array.from(map.values());
			},
			/**
			 * 图八：当前选中的查询图（null = 合并视图）。
			 * 用 key 反查而不是直接用 key 判断，是为了在候选集变化（key 失效）时自动回落到
			 * 合并视图，不会因为一个脏 key 把列表卡在某张图上。
			 */
			imageSearchActiveQueryImage() {
				if (!this.imageSearchActiveQueryImageKey) return null;
				const images = Array.isArray(this.imageSearchQueryImages) ? this.imageSearchQueryImages : [];
				return images.find((item) => item && item.key === this.imageSearchActiveQueryImageKey) || null;
			},
			/**
			 * 列表数据源：true = 合并池，false = 「当前选中这张图」自己的结果。
			 *
			 * 注意 imageSearchUseMergedList 的语义是「本次是多图（所以隐藏候选 tab、显示合并提示条）」，
			 * 它不表示「列表一定要用合并池」。用户点了某张查询图后要看的是那一张自己的结果，
			 * 所以只在这里收窄数据源；tab / 提示文案 / 布局仍全部沿用 imageSearchUseMergedList，UI 不变。
			 */
			imageSearchShowMergedPool() {
				return this.imageSearchUseMergedList && !this.imageSearchActiveQueryImage;
			},
			/** 合并视图的说明文案：让用户知道「为什么只有一个列表」，且按图片数计数 */
			imageSearchMergedNoticeText() {
				const images = this.imageSearchQueryImages;
				const failedCount = images.filter((item) => item.failed).length;
				const okCount = images.length - failedCount;
				return `已合并${okCount}张图的识别结果，按相似度排序`
					+ (failedCount ? `（${failedCount}张识别失败）` : '');
			},
			/**
			 * 候选条（ImageSearchCandidateTabs）是否已经在展示「用户上传的原图」。
			 *
			 * 后端识别出多块内容时会下发裁剪候选，其 imageUrl 是**裁剪块的 base64 data URL**，
			 * 标题也是「候选图N」——用户看到的是裁剪块而不是自己上传的那张图，
			 * 这正是甲方反馈「传图搜索后看不到我上传的图」的根因之一。
			 */
			imageSearchCandidateShowsSourceImage() {
				const candidates = Array.isArray(this.imageSearchCandidates)
					? this.imageSearchCandidates.filter(Boolean) : [];
				if (!candidates.length) return false;
				return candidates.every((candidate) => {
					const own = candidate && candidate.__sourceFilePath ? String(candidate.__sourceFilePath) : '';
					if (!own) return false;
					return String(candidate.imageUrl || '') === own;
				});
			},
			/** 是否需要单独的「查询图」缩略条（合并态 tab 已隐藏，或候选条只显示裁剪块） */
			showQueryImageStrip() {
				// 切片条已经展示整件商品与各局部缩略图，再显示“查询图”会重复且占高度
				if (this.showImageSearchSliceStrip) return false;
				if (!this.imageSearchQueryImages.length) return false;
				return this.imageSearchUseMergedList || !this.imageSearchCandidateShowsSourceImage;
			}
		},
		methods: {
			toggleResultLayout() {
				this.compactResults = !this.compactResults;
				uni.setStorageSync('search_result_layout_' + (uni.getStorageSync('id') || 'guest'), this.compactResults ? 'list' : 'card');
			},
			/**
			 * 计算本次图搜实际用到的上传图片张数。
			 *
			 * 为什么不能直接用候选数量：后端会把一张图拆成多个局部候选，
			 * 单图拆 3 片就有 3 个候选，但用户只上传了 1 张图。
			 * 这里按下面三个来源取最大值，覆盖实时搜索、缓存恢复、多图三条路径：
			 *   ① imageSearchPicks.length：本次会话选择过的图片数量（最可靠）；
			 *   ② 候选上的 __pickId 去重数量：多图候选各自携带自己的 pickId；
			 *   ③ 候选上的 __sourceFilePath 去重数量：缓存恢复时可能没有 pickId，
			 *      但同一张图的多个裁剪块共用一个原图路径，仍能正确归并。
			 *
			 * @param {Array} candidates 候选列表
			 * @returns {number} 上传图片张数（无法判断时返回 0）
			 */
			countImageSearchUploadedImages(candidates) {
				const list = Array.isArray(candidates) ? candidates.filter(Boolean) : [];
				const pickIds = new Set();
				const sourcePaths = new Set();
				list.forEach((candidate) => {
					const pickId = candidate && candidate.__pickId ? String(candidate.__pickId) : '';
					if (pickId) {
						pickIds.add(pickId);
						return;
					}
					const sourcePath = candidate && candidate.__sourceFilePath
						? String(candidate.__sourceFilePath)
						: '';
					if (sourcePath) sourcePaths.add(sourcePath);
				});
				const pickCount = Array.isArray(this.imageSearchPicks) ? this.imageSearchPicks.length : 0;
				return Math.max(pickCount, pickIds.size, sourcePaths.size);
			},
			/**
			 * 图八：点击「查询图」缩略条里的某一张。
			 *
			 * - 多图合并态下 index >= 0（这张图确实有自己的候选）→ 结果列表切到「这张图自己的结果」；
			 * - 再点同一张 → 清掉选中态，回到原来的合并视图；
			 * - 这张图是失败态 → 与候选 tab 一致：点它 = 直接重试这一张，不切过去看空态；
			 * - index < 0：候选列表里没有这张图对应的可切换候选（单图无候选时的兜底条目），
			 *   切过去只会拿到一份空结果、还会把用户从合并列表里踢出去，所以**不切换**，
			 *   仍然保留原来的放大预览行为。
			 * - 非合并态（候选 tab 还在显示）本来就能直接用 tab 切换，这里同样保持预览，不改既有行为。
			 */
			toggleQueryImageResult(item) {
				if (!item || item.key === undefined || item.key === null) return;
				const imageIndex = Number(item.index);
				if (!this.imageSearchUseMergedList || !(imageIndex >= 0)) {
					this.previewQueryImages(item.key);
					return;
				}
				// 失败态判定：缩略图带 failed，或这张图对应的候选标了 __failed
				const candidates = Array.isArray(this.imageSearchCandidates) ? this.imageSearchCandidates : [];
				const candidate = candidates[imageIndex];
				if (item.failed || (candidate && candidate.__failed === true)) {
					// 与候选 tab 的既有行为一致：点失败的那张 = 直接重试这一张，不切过去看空态。
					// 重试入口不可用（imageSearchBatchRunning → 「正在识别中，请稍候」、图片已失效等）
					// 时 mixin 自己会给提示，页面层不再补文案。
					// 这里**不改** imageSearchActiveQueryImageKey：重试成功后 mixin 会自动选中该候选，
					// 若此刻改选中态，会出现「高亮的缩略图」与「列表内容」对不上的错位，所以选中态保持原样。
					this.imageSearchRetryCandidate(imageIndex);
					return;
				}
				// 再点一次同一张：清空选中态即回到合并视图（展示由 applyImageSearchView 复用合并池与统一排序还原）
				if (this.imageSearchActiveQueryImageKey === item.key) {
					this.exitSingleQueryImageView();
					return;
				}
				this.enterSingleQueryImageView(item, imageIndex);
			},
			/**
			 * 点击顶部切片条中的某一片（2026-11-02 新增）。
			 *
			 * 两种切片的区别：
			 *   · 整件商品：用用户上传的原图检索（不额外裁剪）；
			 *   · 细节局部：用原图 + 该候选的 candidateId 检索。后端按同一坐标
			 *     重新裁出这块局部再算向量，等价于“拿选中的局部图去搜”，
			 *     同时避免三端把 base64 裁剪块转成本地文件再上传的兼容问题。
			 *
			 * 失败态：细节候选如果在之前补拉时失败，点它等同于点失败缩略图重试，
			 * 不会把用户切到一个空列表上。
			 *
			 * @param {Object} slice buildImageSearchSlices 产出的切片项
			 */
			handleImageSearchSliceSelect(slice) {
				if (!slice || !slice.key) return;
				if (slice.kind === 'full') {
					this.selectImageSearchFullSlice(slice);
					return;
				}
				// 失败切片：复用既有“单张重试”能力，避免用户看到空态却不知道能重试
				if (slice.failed) {
					this.imageSearchRetryCandidate(slice.candidateIndex);
					return;
				}
				// 已经选中这一片时不再重复请求（避免弱网下重复上传同一张图）
				if (slice.candidateIndex === this.activeImageSearchCandidateIndex) return;
				// fetchIfMissing=true：后端裁剪候选首次点开时不自带结果，需要按 candidateId 补拉
				this.selectImageSearchCandidate(slice.candidateIndex, true);
			},
			/**
			 * 切换到「整件商品」切片。
			 *
			 * 实时搜索路径：页面在候选装饰阶段已把整件商品插入候选数组（candidateIndex >= 0），
			 * 直接复用既有候选切换即可，首屏结果已经随上传响应带回，不会多发请求。
			 *
			 * 缓存恢复路径：缓存里只有后端裁剪块，没有整件候选（candidateIndex = -1），
			 * 此时用缓存随附的整图结果 imageSearchCandidateFallbackItems 渲染，
			 * 不能调用 selectImageSearchCandidate(-1)，否则会被内部安全索引夹到第 0 个局部，
			 * 造成“点整件商品却看到细节1”的错位。
			 */
			selectImageSearchFullSlice(slice) {
				const candidateIndex = slice && Number.isFinite(Number(slice.candidateIndex))
					? Number(slice.candidateIndex)
					: -1;
				if (candidateIndex >= 0) {
					if (candidateIndex !== this.activeImageSearchCandidateIndex) {
						this.selectImageSearchCandidate(candidateIndex, false);
					}
					return;
				}
				// 虚拟整件切片：已经是整件视图时不做无意义重绘
				if (this.activeImageSearchCandidateIndex === -1 && this.imageSearchSliceMode) return;
				const baseMeta = this.imageSearchCandidateBaseMeta || {};
				this.activeImageSearchCandidateIndex = -1;
				this.applyImageSearchResults(this.imageSearchCandidateFallbackItems, {
					...baseMeta,
					page: 1,
					total: baseMeta.total,
					filePath: baseMeta.filePath || this.imageSearchFilePath,
					formData: baseMeta.formData,
					// 整件商品可以继续翻页；翻页时 activeIndex=-1 不会带 candidateId，
					// 与上传时的整图检索口径一致。
					disableLoadMore: false
				});
			},
			/**
			 * 局部切片请求失败后的兜底：仅当用户当前仍停在这片失败项时才回退。
			 *
			 * 为什么要判断 activeIndex：用户可能在请求返回前已经切到别的切片，
			 * 这时旧请求的失败不应把用户从新切片上拽回整件商品。
			 *
			 * @param {number} index 失败的候选下标
			 */
			restoreFullSliceAfterDetailFailure(index) {
				if (!this.imageSearchSliceMode) return;
				if (this.activeImageSearchCandidateIndex !== index) return;
				const candidates = Array.isArray(this.imageSearchCandidates)
					? this.imageSearchCandidates : [];
				const fullIndex = candidates.findIndex((candidate) => {
					return !!(candidate && candidate.__sliceKind === 'full');
				});
				this.selectImageSearchFullSlice({ candidateIndex: fullIndex });
			},
			/** 切到某张图自己的结果：复用既有候选切换（自带该图的图与 candidateId，缺结果时补拉） */
			enterSingleQueryImageView(item, imageIndex) {
				// 只在「从合并视图首次切进单图视图」时记录合并视图状态，连续点别的图不覆盖快照
				if (!this.imageSearchActiveQueryImageKey) {
					this.imageSearchMergedViewSnapshot = this.captureImageSearchMergedViewState();
				}
				this.imageSearchActiveQueryImageKey = item.key;
				// fetchIfMissing=true：该候选还没有自己的结果（hasOwnItems=false）时按现有机制补拉；
				// 内部走 applyImageSearchResults → applyImageSearchView，此时选中态已生效，列表即这张图的结果。
				this.selectImageSearchCandidate(imageIndex, true);
			},
			/** 回到合并视图：先清选中态，再还原合并视图的分页/元信息 */
			exitSingleQueryImageView() {
				this.imageSearchActiveQueryImageKey = null;
				this.restoreImageSearchMergedViewState();
				// 合并池全程没被动过（单图结果只是并进去，本来就属于合并结果），
				// 这里照搬既有「合并去重 + 按相似度排序」逻辑重新渲染即可，不另写一套。
				this.applyImageSearchView();
			},
			/** 合并视图分页/元信息快照（切回合并视图时还原，保证与从未切换过的状态一致） */
			captureImageSearchMergedViewState() {
				return {
					page: this.page,
					hasMore: this.hasMore,
					loadStatus: this.loadStatus,
					total: this.imageSearchTotal,
					filePath: this.imageSearchFilePath,
					formData: this.imageSearchFormData,
					activeIndex: this.activeImageSearchCandidateIndex
				};
			},
			restoreImageSearchMergedViewState() {
				const snapshot = this.imageSearchMergedViewSnapshot;
				this.imageSearchMergedViewSnapshot = null;
				if (!snapshot) return;
				this.page = snapshot.page;
				this.hasMore = snapshot.hasMore;
				this.loadStatus = snapshot.loadStatus;
				this.imageSearchTotal = snapshot.total;
				this.imageSearchFilePath = snapshot.filePath;
				this.imageSearchFormData = snapshot.formData;
				this.activeImageSearchCandidateIndex = snapshot.activeIndex;
			},
			/** 清掉「查看某张图」的选中态（新一轮搜图/结果重置时必须调用，否则会残留单图视图） */
			resetActiveQueryImageView() {
				this.imageSearchActiveQueryImageKey = null;
				this.imageSearchMergedViewSnapshot = null;
			},
			/**
			 * 点击「查询图」缩略条 → 预览本次上传的图片（可左右滑动看全部）。
			 * 现在作为兜底保留：只有不可切换的缩略图（index < 0，或非合并态）才走这里，
			 * 让用户仍能确认「我传的到底是哪张图」。
			 */
			previewQueryImages(currentKey) {
				const images = Array.isArray(this.imageSearchQueryImages) ? this.imageSearchQueryImages : [];
				const urls = images.map((item) => item.filePath).filter(Boolean);
				if (!urls.length) return;
				const currentPath = (images.find((item) => item.key === currentKey) || images[0] || {}).filePath;
				const current = currentPath && urls.indexOf(currentPath) >= 0 ? currentPath : urls[0];
				uni.previewImage({
					urls,
					current,
					indicator: 'number',
					loop: true
				});
			},
			getCurrentUserId() {
				let currentUserId = uni.getStorageSync('id');
				if (!currentUserId || currentUserId === 'null' || currentUserId === 'undefined') {
					currentUserId = uni.getStorageSync('userId');
				}
				if (!currentUserId || currentUserId === 'null' || currentUserId === 'undefined') {
					const userInfo = uni.getStorageSync('userInfo');
					currentUserId = userInfo && (userInfo.userId || userInfo.id);
				}
				return String(currentUserId || '');
			},
			markOwnerFields(items) {
				const currentUserId = this.getCurrentUserId();
				return (Array.isArray(items) ? items : []).map((item) => {
					if (!item) {
						return item;
					}
					const ownerUserId = String(
						item.__ownerUserId ||
						item.createUserId ||
						item.createUserID ||
						item.sellerId ||
						item.userId ||
						item.ownerId ||
						''
					);
					return {
						...item,
						__ownerUserId: ownerUserId,
						__isSelfOwnedItem: !!currentUserId && !!ownerUserId && currentUserId === ownerUserId
					};
				});
			},
			decodeQueryValue(value) {
				if (value == null) return '';
				const normalized = String(value).replace(/\+/g, ' ');
				try {
					return decodeURIComponent(normalized);
				} catch (error) {
					return normalized;
				}
			},
            saveKeywordHistory(keyword) {
                const word=String(keyword||'').trim(); if(!word)return;
                return syncSearchHistory(this,'save',word).catch(()=>{uni.showToast({title:'搜索历史同步失败',icon:'none'});});
            },
			handleSearch() {
				this.keyword = (this.keyword || '').trim();
				this.saveKeywordHistory(this.keyword);
				// 2026-10 新增：双向带上搜索条件。
				// 原行为：搜索按钮永远走文字搜索（/product/list），把已经选好的图片丢掉，
				//         表现为"搜图出结果后，在搜索框改个关键词回车，图就没了"。
				// 甲方要求：有图的时候用关键词搜，也要把图带上。
				// 改法：当前处于图搜态且手上还有那张图时，改为"图 + 当前关键词/筛选"重新调图搜接口
				//       （后端 searchByImage 已支持 keyword 参数，与图片相似度是"且"的关系）；
				//       其余情况维持原来的纯文字搜索，行为完全不变。
				// 副作用：图搜态下点搜索会重新上传一次图片（几百 KB），比纯文字搜索慢，
				//       但语义正确——用户看到的是"图 + 词"共同筛选的结果。
				if (this.shouldReSearchWithImage()) {
					this.imageSearchReSearchWithKeyword();
					return;
				}
				this.refreshData();
			},
			getPhoneSearchAccountKey() {
				return String(uni.getStorageSync('id') || '') + ':' + String(uni.getStorageSync('__account_epoch__') || 0);
			},
			resetPhoneSearch() {
				this.phoneSearchRequestId++;
				this.phoneFriends = [];
				this.phoneSearchLoading = false;
				this.phoneSearchDone = false;
				this.phoneSearchError = '';
				this.phoneSearchKeyword = '';
			},
			async searchPhoneFriend() {
				const phone = String(this.keyword || '').trim();
				if (this._phoneSearchDisposed) return;
				if (!/^1[3-9]\d{9}$/.test(phone)) { this.phoneSearchError = '请输入完整的11位手机号'; return; }
				if (this.resultMode === 'phone' && this.phoneSearchLoading && this.phoneSearchKeyword === phone) return;
				this.latestRequestId++;
				this.latestImageSearchRequestId++;
				this.resultMode = 'phone';
				this.dynamicList = [];
				this.loading = false;
				this.hasMore = false;
				this.resetPhoneSearch();
				const requestId = this.phoneSearchRequestId;
				const accountKey = this.getPhoneSearchAccountKey();
				const current = () => !this._phoneSearchDisposed && this.resultMode === 'phone' && requestId === this.phoneSearchRequestId && accountKey === this.getPhoneSearchAccountKey();
				this.phoneSearchKeyword = phone;
				this.phoneSearchLoading = true;
				try {
					const res = await this.$get('/user/follow/search-by-phone', { phone }, { showLoading:false, showError:false });
					if (!current()) return;
					if (!res || res.code !== 200 || res.success === false) throw new Error((res && res.message) || '搜索失败，请重试');
					this.phoneFriends = Array.isArray(res.data) ? res.data : [];
					this.phoneSearchDone = true;
				} catch (error) {
					if (current()) this.phoneSearchError = error.message || '搜索失败，请重试';
				} finally {
					if (current()) { this.phoneSearchLoading = false; uni.stopPullDownRefresh(); }
				}
			},
			openPhoneFriend(friend) {
				uni.navigateTo({url:'/subpages/user/user?userId=' + encodeURIComponent(friend.id)});
			},
			/**
			 * 当前是否应该用"图 + 关键词"重新搜索。
			 *
			 * 判定条件（必须同时满足）：
			 * ① 当前是图搜态（resultMode === 'image'）——用户正看着一屏图搜结果；
			 * ② 手上还有那份图（imageSearchFilePath 非空）——它可能是从缓存恢复的本地路径。
			 * 任一不满足就走纯文字搜索，保证非图搜场景的行为与改动前完全一致。
			 *
			 * 说明：这里只做"有没有图"的判断，不校验文件是否还存在；
			 * 文件失效由 imageSearchReSearchWithKeyword 的上传失败分支降级处理。
			 */
			shouldReSearchWithImage() {
				return this.resultMode === 'image' && !!String(this.imageSearchFilePath || '').trim();
			},
			/**
			 * 用"已选的图 + 当前关键词/筛选条件"重新搜索（2026-10 新增）。
			 *
			 * 为什么复用 searchByImage 而不是 /product/list：
			 * 后端没有"图+文一次请求"的复合接口，searchByImage 已经支持 keyword、
			 * sourceList、startTime/endTime、sortType 等参数，把关键词作为其中一个条件下发，
			 * 语义正好是"先按图召回、再按关键词与筛选收窄"，与需求一致。
			 *
			 * 复用 imageSearchBuildFormData 的好处：关键词、来源、时间、排序都会自动取当前值，
			 * 不用在这里再拼一遍参数，避免与选图那次的口径漂移。
			 *
			 * 多图场景：图搜结果页是"合并视图"（多张图的结果去重合并），
			 * 这里用主图（imageSearchFilePath，即用户第一次上传的那张）重搜，
			 * 与"重新点相机再选同一张图"的行为一致，不会因为多图导致结果口径突变。
			 *
			 * 失败降级：图文件可能已被系统清理（缓存恢复的本地临时文件尤其常见）。
			 * 上传失败时不能让用户卡在"点了搜索没反应"，这里自动退回纯文字搜索并提示一次。
			 */
			async imageSearchReSearchWithKeyword() {
				const filePath = String(this.imageSearchFilePath || '').trim();
				if (!filePath) {
					// 兜底：正常不会走到（shouldReSearchWithImage 已保证），防御未来被别处直接调用
					this.refreshData();
					return;
				}
				if (this.loading) return;
				this.loading = true;
				this.loadStatus = 'loading';
				// 新一轮请求开始：清掉上一轮的"关键词被兜底忽略"标记，避免旧提示残留
				this.imageSearchKeywordIgnored = false;
				const requestId = ++this.latestImageSearchRequestId;
				const formData = this.imageSearchBuildFormData();
				uploadImageSearchWithRetry({
					url: baseURL + '/product/searchByImage',
					showLoading: false,
					timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
					filePath,
					name: 'image',
					header: { Authorization: 'Bearer ' + uni.getStorageSync('token') },
					formData,
					success: (uploadFileRes) => {
						if (requestId !== this.latestImageSearchRequestId) return;
						const result = normalizeImageSearchResponse(uploadFileRes);
						if (!result.ok) {
							// 接口层面的失败（超时/服务不可用等）：保持图搜态，提示后让用户重试，
							// 不要悄悄切成文字搜索——否则结果来源和用户看到的状态不一致。
							const error = getImageSearchResponseError(result, this.uiText.imageFailed);
							uni.showToast({ title: error.message, icon: 'none' });
							return;
						}
						if (result.keywordIgnored) this.imageSearchKeywordIgnored = true;
						const items = this.normalizeImageSearchItems(result.items);
						this.applyImageSearchResults(items, {
							page: 1,
							pageSize: this.imageSearchPageSize,
							total: result.total,
							filePath,
							formData
						});
						// 关键词把图搜结果全滤空、服务端回退纯图搜时：
						// 【2026-10-29 变更】原来只弹提示、列表照旧显示"全部相似商品"，
						// 现在按需求改为列表清空（关键词没匹配到 → 空列表）。
						if (this.imageSearchKeywordIgnored) {
							this.applyKeywordNotMatchedEmpty();
						}
					},
					fail: () => {
						if (requestId !== this.latestImageSearchRequestId) return;
						// 图片已失效/上传失败：降级为纯文字搜索，并明确告诉用户为什么
						console.warn('[searchPage] 重新搜图失败，降级为文字搜索, filePath=', filePath);
						uni.showToast({ title: '图片已失效，已改为按关键词搜索', icon: 'none' });
						this.refreshData();
					},
					complete: () => {
						if (requestId === this.latestImageSearchRequestId) {
							this.loading = false;
						}
					}
				});
			},
			closeToSearchHub() {
				const pages = typeof getCurrentPages === 'function' ? getCurrentPages() : [];
				const prevRoute = Array.isArray(pages) && pages.length > 1 ? pages[pages.length - 2].route : '';
				if (prevRoute === 'subpages/search/searchCenter' || prevRoute === 'subpages/search/dynamicSearch') {
					uni.navigateBack({
						delta: 1
					});
					return;
				}
				uni.redirectTo({
					url: '/subpages/search/searchCenter'
				});
			},
			clearKeyword() {
				this.keyword = '';
				this.refreshData();
			},
			handleListRefresh(payload) {
				if (this.resultMode === 'image') {
					this.syncImageSearchItems(payload);
					this.applyImageSearchView();
					return;
				}
				this.textSearchCache = {};
				this.refreshData();
			},
			syncImageSearchItems(payload) {
				const action = payload && payload.action ? payload.action : '';
				const itemId = payload && payload.itemId !== undefined && payload.itemId !== null ?
					String(payload.itemId) :
					'';
				if (!action || !itemId) {
					return;
				}

				if (action === 'delete' || action === 'takeoff') {
					this.imageSearchItems = this.imageSearchItems.filter((item) => String(item && item.id) !== itemId);
					return;
				}

				if (action === 'sticky') {
					this.imageSearchItems = this.imageSearchItems.map((item) => {
						if (String(item && item.id) !== itemId) {
							return item;
						}
						return {
							...item,
							isPinned: payload.isPinned
						};
					});
				}
			},
			setSortType(nextType) {
				if (nextType === 'price' && this.sortType === 'price') {
					this.priceAscending = !this.priceAscending;
				} else {
					this.sortType = nextType;
				}

				if (nextType !== 'price') {
					this.sortType = nextType;
				}

				if (this.resultMode === 'image') {
					this.applyImageSearchView();
					return;
				}
				this.refreshData();
			},
			openFilterDialog() {
				if (!this.$refs.searchProductDialog || !this.$refs.searchProductDialog.open) {
					return;
				}

				this.$refs.searchProductDialog.open({
					...this.searchForm
				}).then((form) => {
					this.searchForm = {
                        ...contentFilterParams(form),
						startTime: form.startTime || '',
						endTime: form.endTime || '',
						sourceList: Array.isArray(form.sourceList) ? form.sourceList : [],
						// 2026-10 修复：来源筛选真正参与请求的是 sourceUserId，回填时必须一起保留，
						// 否则选了来源后请求参数里没有它，表现为「选了没效果」。
						sourceUserId: Array.isArray(form.sourceUserId) ? form.sourceUserId : [],
						// 2026-10 变更：本页弹窗已隐藏「标签」（show-category=false），
						// 标签条件一律清空，不保留任何旧值，保证"界面不显示 = 参数不生效"。
						categoryList: []
					};

					// 甲方需求（一-1-4 第③点）：本页改完筛选后写进桥，来源页（如时间组页）
					// 返回时读回并作用于它的文字搜索。没有 filterKey（首页直接搜图）时是空操作。
					saveBridgedFilter(this.filterKey, this.searchForm);

					if (this.resultMode === 'image') {
						this.applyImageSearchView();
						return;
					}
					this.refreshData();
				});
			},
			ensureLoggedIn() {
				const token = uni.getStorageSync('token');
				if (token) {
					return true;
				}

				uni.showToast({
					title: this.uiText.loginRequired,
					icon: 'none'
				});
				setTimeout(() => {
					uni.navigateTo({
						url: '/subpages/login/login'
					});
				}, 300);
				return false;
			},
			async openImageSearchOptions() {
				console.log('[image-search] search-result camera tapped');
				if (!this.ensureLoggedIn()) {
					console.warn('[image-search] search-result 未登录：已提示并跳登录页');
					return;
				}

				if (!(await this.ensureImageSearchVip())) {
					console.warn('[image-search] search-result VIP 权益未通过：来源弹窗不弹（已弹 VIP 提示）');
					return;
				}
				this.imageSearchTrace = createImageSearchTrace('search-result');

				// 统一自定义弹窗（iOS/Android/H5/小程序样式一致）
				this.openNativeImageSourceSheet();
			},
			/**
			 * 搜图 VIP 权益检查。
			 *
			 * 修复「内部搜图按钮点不动」：原来这里调用 getconfig() 不带权益名，
			 * 走的是 VipRelease 里另一条「按当前页面路径检查」的逻辑，配置不匹配或
			 * 接口挂起时会静默 return，用户看到的就是点了没任何反应。
			 * 现在与其他搜图入口统一按「以图搜图」权益名检查，并加超时兜底，
			 * 保证最坏情况（接口慢/异常）也一定会把来源弹窗弹出来。
			 */
			async ensureImageSearchVip() {
				try {
					const vipRelease = this.$refs.vip_release;
					if (!vipRelease || typeof vipRelease.getconfig !== 'function') return true;
					const checkPromise = Promise.resolve(vipRelease.getconfig(IMAGE_SEARCH_BENEFIT_NAME));
					const timeoutPromise = new Promise((resolve) => {
						setTimeout(() => resolve(true), 1500);
					});
					return !!(await Promise.race([checkPromise, timeoutPromise]));
				} catch (error) {
					console.warn('[image-search] vip check failed, continue search', error);
					return true;
				}
			},
			/**
			 * 打开「图片来源」弹窗。
			 * 小程序：原生 showActionSheet（基准）；苹果端（APP-PLUS）：共用组件 ImageSearchSourceSheet，
			 * 两者文案与样式一致（见 mixins/imageSearchSourceSheet.js）。
			 * 选中后交给 handleImageSourceSelect(key) 统一处理（camera / album / wechatFile）。
			 */
			async openNativeImageSourceSheet() {
				// 统一走 mixin：弹窗打不开时（仅原生路径可能）给一次提示，不再静默 return
				const key = await this.openImageSearchSourceSheet();
				if (key) this.handleImageSourceSelect(key);
			},
			handleImageSourceSelect(key) {
				if (key === 'camera') {
					uni.navigateTo({
						url: '/subpages/shop/camera/camera',
						success: (navRes) => {
							try {
								const channel = navRes && navRes.eventChannel ? navRes
									.eventChannel : null;
								if (channel && channel.on) {
									channel.on('cameraImage', (filePath) => {
										this.handleCameraImage(filePath);
									});
								}
							} catch (error) {
								console.error(
									'[searchPage] bind camera channel failed',
									error);
							}
						}
					});
					return;
				}
				if (key === 'wechatFile') {
					this.handleImageSearchMultiSource(key);
					return;
				}
				if (key !== 'album') return;
				// 相册：一次可选多张（上限9张），每张各自上传搜索、各自失败重试
				this.handleImageSearchMultiSource(key);
			},
			/** 相机拍照：一次快门一张，追加为一个候选（多张 = 连续拍照逐张加入） */
			handleCameraImage(filePath) {
				this.imageSearchSubmitSingleFile(filePath, { source: 'camera' });
			},
			restoreImageSearchResults() {
				const payload = readImageSearchResult();
				const items = payload && Array.isArray(payload.items) ? payload.items : [];
				const meta = {
					filePath: payload && payload.filePath ? payload.filePath : '',
					page: payload && payload.page ? Number(payload.page) : 1,
					pageSize: payload && payload.pageSize ? Number(payload.pageSize) : IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
					total: payload && payload.total ? Number(payload.total) : 0,
					formData: payload && payload.formData ? payload.formData : null
				};

				if (payload) {
					// 标记「这一轮结果来自缓存」：下一次选图会替换它，避免新旧结果混在一起
					this.imageSearchCandidateSetRestored = true;
					// 2026-10 新增：从搜图中心带过来的缓存里恢复"关键词被兜底忽略"的标记。
					// 搜图中心是"搜完写缓存 → 跳本页 → 本页读缓存"，标记必须随缓存一起传，
					// 否则本页不知道这次结果是"关键词没匹配、回退成纯图搜"得到的。
					this.imageSearchKeywordIgnored = payload.keywordIgnored === true;
					this.applyImageSearchCandidateSet(payload.candidates, items, meta);
					this.finishImageSearchLoadingAfterRender();
					// 延迟一点再提示：onLoad 阶段立刻 showToast 会被随后的页面渲染/loading 收口冲掉。
					// 【2026-10-29 变更】识别到"关键词没匹配到"时不再只提示，而是把缓存里的
					// 纯图搜兜底结果一起清空（详见 applyKeywordNotMatchedEmpty 注释）。
					if (this.imageSearchKeywordIgnored) {
						setTimeout(() => {
							this.applyKeywordNotMatchedEmpty();
						}, 300);
					}
					return;
				}

				this.applyImageSearchResults([]);
				this.finishImageSearchLoadingAfterRender();
			},
			applyImageSearchCandidateSet(candidates, fallbackItems, meta = {}) {
				const list = Array.isArray(candidates) ? candidates.filter(Boolean) : [];
				this.imageSearchCandidates = list;
				this.imageSearchCandidateFallbackItems = Array.isArray(fallbackItems) ? fallbackItems : [];
				this.imageSearchCandidateBaseMeta = { ...meta };
				// 图七：新一轮候选集 → 合并池必须重置，否则会混进上一轮的结果
				this.imageSearchMergedItems = [];
				const singleImage = this.countImageSearchUploadedImages(list) <= 1;
				const hasFullCandidate = list.some((candidate) => candidate && candidate.__sliceKind === 'full');
				// 单图拆片 + 缓存里只有后端裁剪块（没有整件候选）时，默认展示“整件商品”，
				// 用缓存随附的整图结果兜底；不能默认选中第 0 个局部，否则用户一进页面
				// 看到的就是细节1的结果，与顶部切片条的高亮也对不上。
				const hasDetailCandidate = list.some((candidate) => {
					if (!candidate || candidate.__failed) return false;
					if (candidate.__synthetic || candidate.__sliceKind === 'full') return false;
					return !!String(candidate.imageUrl || '').trim();
				});
				let items;
				if (singleImage && hasDetailCandidate && !hasFullCandidate) {
					this.activeImageSearchCandidateIndex = -1;
					items = this.imageSearchCandidateFallbackItems;
					this.applyImageSearchResults(items, {
						...meta,
						page: 1,
						total: Math.max(0, Number(meta.total) || items.length),
						filePath: meta.filePath || this.imageSearchFilePath,
						formData: meta.formData,
						disableLoadMore: false
					});
				} else {
					items = this.selectImageSearchCandidate(0, false);
				}
				// 多图：进入结果页就把其余几张图的结果补齐（合并展示不再有候选 tab）
				if (!singleImage) {
					this.$nextTick(() => {
						this.fetchRemainingImageSearchCandidatesIntoPool();
					});
				}
				return items;
			},
			selectImageSearchCandidate(index, fetchIfMissing = true) {
				const baseMeta = this.imageSearchCandidateBaseMeta || {};
				const selection = getImageSearchCandidateSelection(
					this.imageSearchCandidates,
					index,
					{
						items: this.imageSearchCandidateFallbackItems,
						total: baseMeta.total
					}
				);
				this.activeImageSearchCandidateIndex = selection.index;
				// 多图候选：每条候选自带自己的查询图，翻页/重试都只用这一张的图
				const candidateFilePath = (selection.candidate && selection.candidate.__sourceFilePath)
					|| baseMeta.filePath
					|| this.imageSearchFilePath;
				// __synthetic（整图候选）和 __failed（失败占位）没有后端 candidateId，不能当 candidateId 传
				const candidateId = selection.candidate && selection.candidate.id
					&& selection.candidate.__synthetic !== true
					&& selection.candidate.__failed !== true ? String(selection.candidate.id) : '';
				const formData = selection.usesCandidateItems && candidateId ? {
					...(baseMeta.formData || {}),
					candidateId
				} : baseMeta.formData;
				this.applyImageSearchResults(selection.items, {
					...baseMeta,
					page: 1,
					total: selection.total,
					formData,
					filePath: candidateFilePath,
					disableLoadMore: selection.usesCandidateItems && selection.candidate.disableLoadMore !== false
				});
				if (fetchIfMissing && selection.candidate && !selection.usesCandidateItems) {
					this.fetchImageSearchCandidate(selection.index, selection.candidate);
				}
				return selection.items;
			},
			fetchImageSearchCandidate(index, candidate) {
				// 独立候选：用这条候选自己的图；整图候选（__synthetic）没有后端 candidateId，直接重传图片
				const candidateFilePath = (candidate && candidate.__sourceFilePath) || this.imageSearchFilePath;
				const canUseCandidateId = !!candidate && candidate.__synthetic !== true
					&& candidate.__failed !== true;
				const candidateId = canUseCandidateId && candidate.id ? String(candidate.id) : '';
				if (!candidateFilePath) return;
				if (canUseCandidateId && !candidateId) return;
				const baseMeta = this.imageSearchCandidateBaseMeta || {};
				const formData = buildImageSearchFormData({
					...(baseMeta.formData || {}),
					page: 1,
					size: this.imageSearchPageSize,
					candidateId
				});
				const requestId = ++this.latestImageSearchRequestId;
				this.candidateSearchLoading = true;
				startImageSearchLoading({ title: this.uiText.recognizing, mask: true });
				uploadImageSearchWithRetry({
					url: baseURL + '/product/searchByImage',
					showLoading: false,
					timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
					filePath: candidateFilePath,
					name: 'image',
					header: { Authorization: 'Bearer ' + uni.getStorageSync('token') },
					formData,
					success: (uploadFileRes) => {
						if (requestId !== this.latestImageSearchRequestId) return;
						const result = normalizeImageSearchResponse(uploadFileRes);
						if (!result.ok) {
							const error = getImageSearchResponseError(result, this.uiText.noSimilar);
							uni.showToast({ title: error.message, icon: 'none' });
							this.restoreFullSliceAfterDetailFailure(index);
							return;
						}
						this.imageSearchCandidates = updateImageSearchCandidateResult(
							this.imageSearchCandidates,
							index,
							result.items,
							result.total
						);
						// 切片条允许用户在上一条局部结果返回前就切走（例如点了细节1后马上点
						// 整件商品）。结果仍写回候选缓存，但只有“用户当前仍停在这一片”时才
						// 切换列表，否则会把用户刚选中的整件视图又顶回细节，出现高亮与内容错位。
						if (this.activeImageSearchCandidateIndex === index) {
							this.selectImageSearchCandidate(index, false);
						}
					},
					fail: (error) => {
						if (requestId !== this.latestImageSearchRequestId) return;
						const searchError = getImageSearchError(error, this.uiText.uploadFailed);
						if (!searchError.silent) uni.showToast({ title: searchError.message, icon: 'none' });
						// 切片模式下局部请求失败：把选中态退回“整件商品”，否则顶部高亮
						// 停在失败的细节上、列表却还是整件结果，用户会以为点了没反应。
						this.restoreFullSliceAfterDetailFailure(index);
					},
					complete: () => {
						if (requestId === this.latestImageSearchRequestId) {
							this.candidateSearchLoading = false;
						}
						finishImageSearchLoading();
					}
				});
			},
			finishImageSearchLoadingAfterRender() {
				this.$nextTick(() => finishImageSearchLoading(120));
			},
			normalizeImageSearchItems(items) {
				return this.markOwnerFields((Array.isArray(items) ? items : []).filter((item) => {
					if (!item) {
						return false;
					}
					if (item.deleted === 1 || item.deleted === '1') {
						return false;
					}
					if (item.status !== undefined && item.status !== null && Number(item.status) !== 1) {
						return false;
					}
					return true;
				}).map((item) => {
					const imageList = Array.isArray(item.imageList) && item.imageList.length ?
						item.imageList :
						item.mainImage ?
						[item.mainImage] :
						[];
					const priceValue = item.displayPrice || item.fixedPrice || item.price || '';
					const priceNum = Number(item.priceNum || item.displayPriceNum || item.fixedPrice || item
						.price || 0) || 0;
					return {
						...item,
						imageList,
						userNickname: item.userNickname || item.sellerNickname || '',
						createUserId: item.createUserId || item.sellerId || null,
						avatarName: item.avatarName || '',
						categoryNames: Array.isArray(item.categoryList) ? item.categoryList.join(',') : (item
							.categoryNames || ''),
						categoryList: Array.isArray(item.categoryList) ? item.categoryList : [],
						price: priceValue,
						displayPrice: priceValue,
						priceNum,
						displayPriceNum: priceNum,
						updateTime: item.updateTime || item.createTime || ''
					};
				}));
			},
			/**
			 * 【2026-10-29 新增】"关键词没匹配到商品 → 列表必须是空的"统一处理。
			 *
			 * <p><b>为什么需要它</b>：原来后端在关键词把图搜结果全滤空时会自动回退成纯图搜，
			 * 把全部相似商品返回并置 {@code keywordIgnored=true}；前端只弹一句
			 * "关键词未匹配到商品，已展示全部相似商品"，用户看到的是与自己关键词无关的一大堆商品，
			 * 等于"改了关键词没用"。现在请求已带 {@code keywordFallback=false}（见
			 * imageSearchBuildFormData），服务端会严格按关键词返回空结果；
			 * 本方法用于兜住"旧版本后端 / 旧缓存仍回了纯图搜结果"的情况。</p>
			 *
			 * <p><b>清空范围</b>：当前结果列表（applyImageSearchResults 会连带重置分页状态、
			 * hasMore/loadStatus）+ 多图合并池 + 候选兜底列表。
			 * 后两者必须一起清 —— 合并视图与候选切换会把池里的旧结果重新合回来。</p>
			 */
			applyKeywordNotMatchedEmpty() {
				this.imageSearchKeywordIgnored = true;
				this.applyImageSearchResults([], {
					page: 1,
					pageSize: this.imageSearchPageSize || IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
					total: 0,
					filePath: this.imageSearchFilePath,
					formData: this.imageSearchFormData,
					// 明确禁止"加载更多"：否则上拉会用同一份 formData 再请求，
					// 旧后端又会回一页无关的相似商品。
					disableLoadMore: true
				});
				this.imageSearchMergedItems = [];
				this.imageSearchCandidateFallbackItems = [];
				uni.showToast({ title: this.uiText.keywordNotMatched, icon: 'none' });
			},
			applyImageSearchResults(items, meta = {}) {
				this.latestRequestId += 1;
				this.resultMode = 'image';
				this.imageSearchListRenderComplete = false;
				this.page = Number(meta.page) || 1;
				this.imageSearchPageSize = Number(meta.pageSize) || IMAGE_SEARCH_DEFAULT_PAGE_SIZE;
				this.imageSearchTotal = Number(meta.total) || 0;
				this.imageSearchFilePath = meta.filePath || this.imageSearchFilePath || '';
				this.imageSearchFormData = meta.formData || null;
				this.imageSearchItems = this.optimizeImageSearchItems(this.normalizeImageSearchItems(items));
				// 图七：每张图的结果都并进合并池，多图时由 applyImageSearchView 统一去重排序
				this.mergeImageSearchItemsIntoPool(this.imageSearchItems);
				this.hasMore = meta.disableLoadMore ? false : resolveProductListHasMore({
					list: this.imageSearchItems,
					totalCount: this.imageSearchTotal,
					page: this.page,
					size: this.imageSearchPageSize,
					pageBased: true
				});
				this.loadStatus = this.hasMore ? 'loadmore' : 'nomore';
				if (this.hasMore) {
					this.page += 1;
				}
				this.applyImageSearchView();
			},
			getItemTimestamp(item) {
				const raw = item && (item.updateTime || item.createTime);
				if (!raw) return 0;
				const normalized = String(raw).replace(' ', 'T');
				const time = new Date(normalized).getTime();
				return Number.isFinite(time) ? time : 0;
			},
			getItemPrice(item) {
				const raw = item && (item.displayPriceNum || item.priceNum || item.displayPrice || item.price);
				const num = Number(raw);
				return Number.isFinite(num) ? num : 0;
			},
			getImageSearchItemOwnerId(item) {
				if (!item) return '';
				const keys = ['createUserId', 'userId', 'sellerId', 'ownerId', 'shopUserId'];
				const key = keys.find((name) => item[name] !== undefined && item[name] !== null);
				const value = key ? item[key] : '';
				return value === undefined || value === null ? '' : String(value);
			},
			getImageSearchSimilarity(item) {
				if (!item) return 0;
				const raw = item.relevanceScore !== undefined ? item.relevanceScore :
					item.similarityScore !== undefined ? item.similarityScore :
						item.score !== undefined ? item.score :
							item.similarity !== undefined ? item.similarity :
								item.confidence;
				const score = Number(raw);
				return Number.isFinite(score) ? score : 0;
			},
			getImageSearchProductId(item) {
				if (!item) return '';
				const keys = ['id', 'productId', 'product_id', 'relaId', 'rela_id', 'goodsId', 'itemId'];
				const key = keys.find((name) => item[name] !== undefined && item[name] !== null && String(item[name]).trim());
				if (key) return String(item[key]).trim();
				return item.__imageSearch && item.__imageSearch.productId ?
					String(item.__imageSearch.productId) : '';
			},
			optimizeImageSearchItems(items) {
				// 结果页按商品去重，而不是按店铺去重。接口这一页 50 条可以全部来自同一店铺，
				// 按店铺去重会把它们错误地压缩成 1 条，导致“加载更多”紧跟在第一张卡片后。
				// 后端已按用户轮询排序，前端仅在原位置保留同商品的最高分结果，不能全局重排。
				const result = [];
				const positionByProduct = new Map();
				(Array.isArray(items) ? items : []).forEach((item, index) => {
					if (!item) return;
					const productId = this.getImageSearchProductId(item);
					const productKey = productId || `__unknown_${item.id || index}`;
					const score = this.getImageSearchSimilarity(item);
					const previous = positionByProduct.get(productKey);
					if (!previous) {
						positionByProduct.set(productKey, { index: result.length, score });
						result.push(item);
					} else if (score > previous.score) {
						result[previous.index] = item;
						previous.score = score;
					}
				});
				return result;
			},
			/* ============ 图七：多图结果「合并去重 + 按相似度统一排序」 ============ */

			/** 合并池的去重键：优先商品 id，其次条目自身 id */
			getImageSearchPoolKey(item, fallbackIndex = 0) {
				const productId = this.getImageSearchProductId(item);
				if (productId) return `p:${productId}`;
				const rawId = item && (item.id || item.__id);
				return rawId ? `i:${rawId}` : `x:${fallbackIndex}`;
			},
			/** 把一批结果并入合并池；同一商品只保留相似度更高的那条 */
			mergeImageSearchItemsIntoPool(items) {
				const incoming = Array.isArray(items) ? items.filter(Boolean) : [];
				if (!incoming.length) return;
				const pool = Array.isArray(this.imageSearchMergedItems) ? this.imageSearchMergedItems : [];
				const indexByKey = new Map();
				pool.forEach((item, index) => {
					const key = this.getImageSearchPoolKey(item, index);
					if (!indexByKey.has(key)) indexByKey.set(key, index);
				});
				incoming.forEach((item) => {
					const key = this.getImageSearchPoolKey(item, pool.length);
					const existing = indexByKey.get(key);
					if (existing === undefined) {
						indexByKey.set(key, pool.length);
						pool.push(item);
						return;
					}
					if (this.getImageSearchSimilarity(item) > this.getImageSearchSimilarity(pool[existing])) {
						pool[existing] = item;
					}
				});
				this.imageSearchMergedItems = pool;
			},
			/**
			 * 把「其余图片」的结果也拉一遍补进合并池。
			 *
			 * 为什么必须主动拉：跳转结果页时为了不撞小程序 storage 1MB 上限，
			 * 候选里的 items 被刻意剥离了（见 buildImageSearchCacheCandidates），
			 * 原实现只在用户点某条候选 tab 时才去拉那一张的结果。
			 * 图七改成合并展示后不再有 tab，所以进页面时要把每张图都补齐。
			 */
			async fetchRemainingImageSearchCandidatesIntoPool() {
				if (this.imageSearchMergedFetching) return;
				const candidates = Array.isArray(this.imageSearchCandidates)
					? this.imageSearchCandidates.filter(Boolean) : [];
				if (candidates.length < 2) return;
				this.imageSearchMergedFetching = true;
				try {
					// 第 1 张的结果随缓存一起带进来了，从第 2 张开始；
					// 串行请求：弱网下同时上传多张会把首屏拖慢，也容易触发后端限流
					for (let index = 1; index < candidates.length; index += 1) {
						const candidate = candidates[index];
						if (!candidate || candidate.__failed) continue;
						const cached = Array.isArray(candidate.items) ? candidate.items : [];
						if (cached.length) {
							this.mergeImageSearchItemsIntoPool(this.normalizeImageSearchItems(cached));
							continue;
						}
						await this.fetchImageSearchCandidateIntoPool(index, candidate);
					}
				} finally {
					this.imageSearchMergedFetching = false;
					this.applyImageSearchView();
				}
			},
			/** 拉单张候选的结果，只并入合并池，不切换当前选中项 */
			fetchImageSearchCandidateIntoPool(index, candidate) {
				return new Promise((resolve) => {
					const candidateFilePath = (candidate && candidate.__sourceFilePath)
						|| this.imageSearchFilePath;
					const canUseCandidateId = !!candidate && candidate.__synthetic !== true
						&& candidate.__failed !== true;
					const candidateId = canUseCandidateId && candidate.id ? String(candidate.id) : '';
					if (!candidateFilePath || (canUseCandidateId && !candidateId)) {
						resolve(false);
						return;
					}
					const baseMeta = this.imageSearchCandidateBaseMeta || {};
					const formData = buildImageSearchFormData({
						...(baseMeta.formData || {}),
						page: 1,
						size: this.imageSearchPageSize,
						candidateId
					});
					let settled = false;
					const finish = (ok) => {
						if (settled) return;
						settled = true;
						resolve(ok);
					};
					uploadImageSearchWithRetry({
						url: baseURL + '/product/searchByImage',
						showLoading: false,
						timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
						filePath: candidateFilePath,
						name: 'image',
						header: { Authorization: 'Bearer ' + uni.getStorageSync('token') },
						formData,
						success: (uploadFileRes) => {
							const result = normalizeImageSearchResponse(uploadFileRes);
							if (!result.ok) {
								finish(false);
								return;
							}
							this.imageSearchCandidates = updateImageSearchCandidateResult(
								this.imageSearchCandidates,
								index,
								result.items,
								result.total
							);
							this.mergeImageSearchItemsIntoPool(this.normalizeImageSearchItems(result.items));
							this.applyImageSearchView();
							finish(true);
						},
						fail: () => finish(false),
						complete: () => finish(false)
					});
				});
			},
			applyImageSearchView() {
				if (this.resultMode === 'image') {
					this.imageSearchListRenderComplete = false;
				}
				// 图七：多图时列表取自「合并池」（所有图片结果去重后的并集），
				// 单图与文字搜索维持原有逻辑。
				// 图八：多图态下用户点了某张查询图 → 只看那一张自己的结果（数据源换成该候选的结果），
				// 筛选/排序仍复用本方法后面同一套逻辑。
				const useMerged = this.imageSearchShowMergedPool;
				let list = useMerged
					? (Array.isArray(this.imageSearchMergedItems) ? [...this.imageSearchMergedItems] : [])
					: (Array.isArray(this.imageSearchItems) ? [...this.imageSearchItems] : []);
				const form = this.searchForm || {};
				const imageForm = this.imageSearchFormData || {};

				if (form.startTime && form.endTime) {
					const start = new Date(`${form.startTime}T00:00:00`).getTime();
					const end = new Date(`${form.endTime}T23:59:59`).getTime();
					list = list.filter((item) => {
						const time = this.getItemTimestamp(item);
						// 图六：时间戳缺失时不在本地误杀（改由后端按时间窗筛选），
						// 否则筛选一开就整页空白，表现为「时间筛选出不来数据」。
						if (!time) return true;
						return time >= start && time <= end;
					});
				}

				const selectedSources = Array.isArray(form.sourceList) ? form.sourceList : [];
				if (selectedSources.length) {
					const sourceIds = new Set(
						selectedSources
						.map((item) => item && (item.id || item.userId || item.followingId))
						.filter((item) => item !== null && item !== undefined)
						.map((item) => String(item))
					);
					const sourceNames = new Set(
						selectedSources
						.map((item) => String((item && (item.nickname || item.name)) || '').trim())
						.filter(Boolean)
					);
					list = list.filter((item) => {
						const userId = String(item.createUserId || item.sellerId || '');
						const nickname = String(item.userNickname || item.sellerNickname || '').trim();
						return sourceIds.has(userId) || sourceNames.has(nickname);
					});
				}

				// 2026-10 变更：本页筛选弹窗已隐藏「标签」（show-category=false），标签条件不再生效，
				// 图搜结果的客户端二次过滤同样去掉这一段，避免"来源页带进来的标签"把图搜结果悄悄筛掉。
				// 原逻辑：取 form.categoryList 的分类名，命中商品分类的才保留。

				// 图六：按所选排序生效。原实现只做筛选、从不排序，
				// 所以「综合/上新/价格」点了没有任何变化。
				// 综合=保持后端相似度顺序；上新=创建时间倒序；价格=按价格升/降序（再点价格切换升降）。
				const sortType = this.sortType || 'comprehensive';
				if (sortType === 'new') {
					list.sort((a, b) => this.getItemTimestamp(b) - this.getItemTimestamp(a));
				} else if (sortType === 'price') {
					const ascending = this.priceAscending !== false;
					list.sort((a, b) => {
						const diff = this.getItemPrice(a) - this.getItemPrice(b);
						return ascending ? diff : -diff;
					});
				} else if (useMerged) {
					// 图七：合并视图下「综合」= 跨图按相似度统一倒序
					// （同一商品已在合并池里去重，这里只保最高分那条）
					list.sort((a, b) => this.getImageSearchSimilarity(b) - this.getImageSearchSimilarity(a));
				}

				this.dynamicList = this.optimizeImageSearchItems(list);
			},
			handleImageSearchListRenderComplete() {
				if (this.resultMode === 'image') {
					this.imageSearchListRenderComplete = true;
				}
			},
			loadMore() {
				if (this.loading || !this.hasMore || this.resultMode !== 'text') {
					return;
				}
				this.page += 1;
				this.loadStatus = 'loading';
				this.fetchList(true);
			},
			handleScrollToLower() {
				if (this.resultMode === 'image') {
					this.loadMoreImageSearch();
					return;
				}
				this.loadMore();
			},
			getImageSearchFormData(page = 1) {
				const base = this.imageSearchFormData && typeof this.imageSearchFormData === 'object'
					? { ...this.imageSearchFormData }
					: {};
				// 当前候选若来自后端裁剪（有自己的结果），翻页继续带上它自己的 candidateId
				const activeCandidate = this.activeImageSearchCandidateIndex >= 0
					? this.imageSearchCandidates[this.activeImageSearchCandidateIndex]
					: null;
				const activeCandidateId = activeCandidate && activeCandidate.hasOwnItems === true
					&& activeCandidate.__synthetic !== true && activeCandidate.__failed !== true
					&& activeCandidate.id ? String(activeCandidate.id) : '';
				return buildImageSearchFormData({
					...base,
					page,
					size: this.imageSearchPageSize,
					searchScope: base.searchScope || 'dynamic',
					similarityThreshold: base.similarityThreshold !== undefined ? base.similarityThreshold : 0.7,
					candidateId: activeCandidateId || undefined
				});
			},
			loadMoreImageSearch() {
				if (this.loading || !this.hasMore || !this.imageSearchFilePath) {
					return;
				}
				const pageNo = this.page;
				this.loading = true;
				this.loadStatus = 'loading';
				const requestId = ++this.latestImageSearchRequestId;
				uploadImageSearchWithRetry({
					url: baseURL + '/product/searchByImage',
					showLoading: false,
					timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
					filePath: this.imageSearchFilePath,
					name: 'image',
					header: {
						Authorization: 'Bearer ' + uni.getStorageSync('token')
					},
					formData: this.getImageSearchFormData(pageNo),
					success: (uploadFileRes) => {
						const result = normalizeImageSearchResponse(uploadFileRes);
						if (requestId !== this.latestImageSearchRequestId) {
							return;
						}
						if (result.ok) {
							const items = this.normalizeImageSearchItems(result.items);
							this.imageSearchItems = this.optimizeImageSearchItems(this.imageSearchItems.concat(items));
							// 图七：翻页拿到的新结果同样并进合并池
							this.mergeImageSearchItemsIntoPool(items);
							const total = result.total;
							this.imageSearchTotal = total;
							this.hasMore = resolveProductListHasMore({
								list: items,
								totalCount: total,
								page: pageNo,
								size: this.imageSearchPageSize,
								pageBased: true
							});
							this.loadStatus = this.hasMore ? 'loadmore' : 'nomore';
							this.page = this.hasMore ? pageNo + 1 : pageNo;
							this.applyImageSearchView();
						} else {
							this.hasMore = false;
							this.loadStatus = 'nomore';
						}
					},
					fail: () => {
						this.loadStatus = 'loadmore';
						uni.showToast({
							title: this.uiText.loadFailed,
							icon: 'none'
						});
					},
					complete: () => {
						if (requestId === this.latestImageSearchRequestId) {
							this.loading = false;
						}
					}
				});
			},
			getNormalizedKeyword() {
				return String(this.keyword || '').trim();
			},
			buildTextSearchParams(page = this.page) {
				const params = {
					page,
					size: this.pageSize,
					keyword: this.getNormalizedKeyword(),
					sortType: this.sortType,
					priceAscending: this.priceAscending,
					includeSelf: true
				};
				const form = this.searchForm || {};
				if (form.startTime) params.startTime = form.startTime;
				if (form.endTime) params.endTime = form.endTime;
				// 来源既可能给 id 也可能给 userId，按顺序取第一个可用值
				const source = toFilterCsv(form.sourceList, ['id', 'userId']);
				// 2026-10 变更：本页筛选弹窗已隐藏「标签」（show-category=false），
				// 标签参数不再下发，保证"界面不显示 = 参数不生效"。
				// 原逻辑：const category = toFilterCsv(form.categoryList); if (category) params.categoryList = category;
				if (source) params.sourceList = source;
				const sourceUserId = Array.isArray(form.sourceUserId) && form.sourceUserId.length > 0 ? form.sourceUserId : '';
				if (sourceUserId) params.sourceUserId = sourceUserId;
				// 2026-10 变更：本页筛选弹窗已隐藏「标签」（show-category=false），标签参数不再下发，
				// 保证"界面不显示 = 参数不生效"（对应 const category 已移除）。
				// 【2026-10-30 合并】9.10websock 的内容筛选参数（来源/标签/价格区间等）继续合并进查询。
				Object.assign(params, contentFilterParams(this.hiddenSettings2));
				return params;
			},
			buildTextSearchCacheKey(params = {}) {
				return JSON.stringify({
                    ...contentFilterParams(params),
					page: Number(params.page || 1),
					size: Number(params.size || this.pageSize),
					keyword: String(params.keyword || '').trim(),
					sortType: params.sortType || 'comprehensive',
					priceAscending: params.priceAscending !== false,
					startTime: params.startTime || '',
					endTime: params.endTime || '',
					sourceList: params.sourceList || '',
					categoryList: params.categoryList || ''
				});
			},
			readTextSearchCache(params = {}) {
				const cacheKey = this.buildTextSearchCacheKey(params);
				return this.textSearchCache[cacheKey] || null;
			},
			writeTextSearchCache(params = {}, payload = {}) {
				const cacheKey = this.buildTextSearchCacheKey(params);
				this.$set(this.textSearchCache, cacheKey, {
					list: Array.isArray(payload.list) ? payload.list.slice() : [],
					total: Number(payload.total || 0),
					hasMore: !!payload.hasMore,
					loadStatus: payload.loadStatus || 'nomore'
				});
			},
			applyTextSearchResult(payload = {}, isAppend) {
				const list = Array.isArray(payload.list) ? payload.list : [];
				this.dynamicList = isAppend ? [...this.dynamicList, ...list] : list;
				this.hasMore = !!payload.hasMore;
				this.loadStatus = payload.loadStatus || (this.hasMore ? 'loadmore' : 'nomore');
			},
			getSearchParams() {
				return this.buildTextSearchParams(this.page);
			},
			// 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
			async refreshData() {
				if (/^1[3-9]\d{9}$/.test(String(this.keyword || '').trim())) return this.searchPhoneFriend();
				this.resetPhoneSearch();
				this.resultMode = 'text';
				this.keyword = this.getNormalizedKeyword();
				this.page = 1;
				this.hasMore = true;
				this.loadStatus = 'loading';
				return this.fetchList(false);
			},
			async fetchList(isAppend) {
				if (this.resultMode === 'phone') return;
				if (isAppend && this.loading) {
					return;
				}

				const params = this.getSearchParams();
				const cached = this.readTextSearchCache(params);
				if (cached) {
					this.applyTextSearchResult(cached, isAppend);
					uni.stopPullDownRefresh();
					return;
				}

				const requestId = ++this.latestRequestId;
				this.loading = true;

				try {
					const res = await this.$get('/product/list', params, {
						showLoading: !isAppend
					});

					if (requestId !== this.latestRequestId) {
						return;
					}

					const { list: rawList, totalCount } = normalizeProductListResponse(res);
					// 搜索结果必须是上架且未删除的商品（列表其余入口由服务端保证）
					const list = rawList.filter((item) => {
						if (!item) {
							return false;
						}
						if (item.deleted === 1 || item.deleted === '1') {
							return false;
						}
						if (item.status !== undefined && item.status !== null && Number(item.status) !== 1) {
							return false;
						}
						return true;
					});

					const markedList = this.markOwnerFields(list);
					const total = totalCount;
					const hasMore = resolveProductListHasMore({
						list,
						totalCount: total,
						page: this.page,
						size: this.pageSize,
						pageBased: true
					});
					const payload = {
						list: markedList,
						total,
						hasMore,
						loadStatus: hasMore ? 'loadmore' : 'nomore'
					};
					this.writeTextSearchCache(params, payload);
					this.applyTextSearchResult(payload, isAppend);
				} catch (error) {
					console.error('[searchPage] load failed', error);
					if (requestId !== this.latestRequestId) {
						return;
					}
					this.loadStatus = 'nomore';
					if (!isAppend) {
						this.dynamicList = [];
					}
					uni.showToast({
						title: this.uiText.loadFailed,
						icon: 'none'
					});
				} finally {
					if (requestId === this.latestRequestId) {
						this.loading = false;
						uni.stopPullDownRefresh();
					}
				}
			},
			/* ============ 图片搜索：多图共用契约（逻辑在 mixins/imageSearchMulti.js） ============ */
			imageSearchEntryName() {
				return 'search-result';
			},
			imageSearchRecognizingText() {
				return this.uiText.recognizing;
			},
			imageSearchUploadFallbackText() {
				return this.uiText.uploadFailed;
			},
			imageSearchSelectFallbackText(source) {
				return source === 'wechatFile' ? this.uiText.selectFileFailed : this.uiText.selectImageFailed;
			},
			/** 从缓存恢复的上一轮结果，被新一次选图替换；之后的选择（多张/多次拍照）累加 */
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
				this.imageSearchBatchNotice = '';
				this.imageSearchItems = [];
				// 图七：合并池同属「上一轮结果」，必须一起清掉
				this.imageSearchMergedItems = [];
				// 图八：新一轮搜图的候选是全新的，不能把上一轮「在看哪张图」的选中态带过来
				this.resetActiveQueryImageView();
				// 注意：这里不再清空 dynamicList。保留上一轮列表直到接口返回，
				// 否则选完图的瞬间结果区会变成空列表，露出页面底色（背景闪烁），
				// 并可能在新一轮 pending 标记生效前先闪出「未找到相似商品」空态。
			},
			/**
			 * 候选装饰钩子（由 mixins/imageSearchMulti.js 在自动选中之前调用）。
			 *
			 * 需求（2026-11-02）：上传图片后，顶部横向展示「整件商品 + 各个细节局部」。
			 * 后端 candidates 只下发“内容区域裁剪块”（且会过滤掉整图），没有整件商品这一项；
			 * 这里在单图拆片场景把整件商品补成候选数组的第一项：
			 *   · hasOwnItems=true + items=首屏整图结果 → 自动选中后立即渲染整件结果，不再多发请求；
			 *   · __synthetic=true → 后续点击/翻页不会把它当后端 candidateId 传给接口；
			 *   · __sliceKind='full' → 顶部切片条能识别出“这一片是整件商品”。
			 *
			 * 多图搜索不插入：多图仍走合并去重列表，若每张图都插一个“整件商品”，
			 * 候选数量会翻倍，合并口径和提示文案都会跟着变化。
			 *
			 * @param {Object} pick 本次上传的 pick
			 * @param {Array} candidates 后端裁剪候选（已挂 __pickId 等元信息）
			 * @param {Object} payload { result, uploadFilePath }
			 * @returns {Array} 装饰后的候选列表
			 */
			imageSearchDecorateCandidates(pick, candidates, payload) {
				const list = Array.isArray(candidates) ? candidates.filter(Boolean) : [];
				// 没有后端裁剪候选：普通单图搜索，保持原行为（不额外插入整件候选）
				if (!list.length) return list;
				// 多图：每张图都可能被裁剪，插入整件候选会让“图片张数”与“候选数量”更乱，
				// 且多图本来就以合并列表展示，不需要切片条。
				if (this.imageSearchPickCount > 1) return list;
				// 重试/重复装饰时避免出现两个整件商品
				if (list.some((candidate) => candidate && candidate.__sliceKind === 'full')) return list;

				const result = payload && payload.result ? payload.result : null;
				const items = result && Array.isArray(result.items) ? result.items : [];
				const sourceFilePath = (pick && (pick.uploadFilePath || pick.filePath))
					|| this.imageSearchFilePath
					|| '';
				const pickId = pick && pick.id ? String(pick.id) : '';
				const pickIndex = Math.max(0, Math.floor(Number(pick && pick.pickIndex) || 0));
				const fullCandidate = {
					// id 只用于切片 key 与调试，不会被当作 candidateId 下发（__synthetic=true）
					id: `full-${pickId || pickIndex}`,
					label: '整件商品',
					imageUrl: sourceFilePath,
					hasOwnItems: true,
					disableLoadMore: false,
					total: Math.max(0, Number(result && result.total) || items.length),
					items,
					__synthetic: true,
					__sliceKind: 'full',
					__pickId: pickId,
					__pickIndex: pickIndex,
					__pickLabel: (pick && pick.label) || `图${pickIndex + 1}`,
					__sourceFilePath: sourceFilePath,
					__sourceMediaType: (pick && pick.sourceMediaType) || 'image',
					__source: (pick && pick.source) || ''
				};
				return [fullCandidate].concat(list);
			},
			/**
			 * 单图拆片的首屏结果回填（由 mixins/imageSearchMulti.js 在自动选中后调用）。
			 *
			 * 为什么还需要这一步：
			 *   装饰阶段插入的「整件商品」候选自带首屏结果，mixin 的
			 *   imageSearchApplyPickFallback 会因此提前返回，不再写 fallback 列表。
			 *   但用户点「细节1」时，selectImageSearchCandidate 在补拉结果返回前需要一份
			 *   兜底列表；没有兜底就会先把列表清空（虽然遮罩盖住了，但弱网下会闪空态）。
			 *   这里把整件商品的聚合结果同时记为兜底，保证切到细节的过渡期仍有内容。
			 */
			imageSearchOnPickApplied(pick, candidates, payload) {
				if (this.imageSearchPickCount > 1) return;
				if (!this.imageSearchHasDetailCandidates) return;
				const result = payload && payload.result ? payload.result : null;
				const items = result && Array.isArray(result.items) ? result.items : [];
				if (!items.length) return;
				this.imageSearchCandidateFallbackItems = items;
				const baseMeta = this.imageSearchCandidateBaseMeta || {};
				this.imageSearchCandidateBaseMeta = {
					...baseMeta,
					page: 1,
					total: Math.max(0, Number(result.total) || items.length),
					filePath: (pick && (pick.uploadFilePath || pick.filePath)) || baseMeta.filePath || '',
					formData: baseMeta.formData
				};
			},
			imageSearchBuildFormData(pick) {
				const form = this.searchForm || {};
				return buildImageSearchFormData({
					page: 1,
					size: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
					searchScope: 'dynamic',
					mediaType: (pick && pick.mediaType) || 'image',
					// 图六：图搜结果同样要带排序与筛选，否则「综合/上新/价格」和时间/分类/来源筛选不生效
					sortType: this.sortType || 'comprehensive',
					priceAscending: this.priceAscending !== false,
					startTime: form.startTime || '',
					endTime: form.endTime || '',
					sourceList: toImageSearchFilterCsv(form.sourceList),
					// 2026-10 变更：标签筛选已在本页隐藏，图搜请求也不再带 categoryList，
					// 与文字搜索（buildTextSearchParams）保持同一口径：界面不显示 = 参数不生效。
					categoryList: '',
					// 2026-10 新增：把搜索框里当前输入的内容带进图搜请求（甲方要求）。
					// 取 this.keyword 的实时值（含刚输入、还没点搜索的文字），只做 trim；
					// 为空时 buildImageSearchFormData 会跳过该字段，不影响"只按图搜"的原行为。
					// 注意：本函数的返回值会写入 imageSearchCandidateBaseMeta.formData 与结果缓存，
					// 后续翻页/单图候选补拉都从这份 base 继承，因此这里改一处即可让整轮图搜口径一致。
					keyword: String(this.keyword || '').trim(),
					// 【2026-10-29 新增｜严格关键词】关键词没匹配到商品时，列表必须是空的。
					// 原来后端在"关键词把图搜结果全滤空"时会自动回退为纯图搜，把全部相似商品塞回来，
					// 前端只能弹一句"已展示全部相似商品"——用户改了关键词却看到无关结果，等于搜索无效。
					// 传 false 后后端严格按关键词：过滤后为空就返回空结果（total=0、无 keywordIgnored），
					// 本页自然渲染"未找到相似商品"空态。
					keywordFallback: false
				});
			},
			/** 进入图搜态：清掉上一轮聚合结果，等本轮每张候选自己的结果 */
			imageSearchBeforeBatchStart(picks) {
				clearImageSearchResult();
				// 2026-10 新增：新一轮图搜开始，先把上一轮的"关键词被忽略"标记清掉，
				// 否则上一轮的提示会残留到本轮（本轮关键词可能完全能匹配）。
				this.imageSearchKeywordIgnored = false;
				const firstPick = (Array.isArray(picks) && picks[0]) || null;
				const formData = this.imageSearchBuildFormData(firstPick);
				this.resultMode = 'image';
				this.imageSearchPageSize = IMAGE_SEARCH_DEFAULT_PAGE_SIZE;
				this.imageSearchFormData = formData;
				this.imageSearchCandidateBaseMeta = {
					page: 1,
					pageSize: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
					total: 0,
					filePath: (firstPick && firstPick.filePath) || '',
					formData
				};
				this.imageSearchItems = [];
				// 图七：新一轮搜图开始 → 清空合并池与「补拉中」标记
				this.imageSearchMergedItems = [];
				this.imageSearchMergedFetching = false;
				// 图八：同一批新图开始 → 清掉上一轮的单图选中态，回到合并视图
				this.resetActiveQueryImageView();
				// 同上：保留上一轮列表作为加载期间的背景，等接口返回后由
				// applyImageSearchResults/applyImageSearchView 整体替换，避免空列表导致背景闪烁。
				this.imageSearchTotal = 0;
				this.hasMore = false;
				this.loadStatus = 'nomore';
				this.loading = false;
				// 保留旧列表时先隐藏底部 loadmore，避免加载期间闪出“没有更多了”；
				// 新列表渲染完成（或批次结束）后会再置回 true。
				this.imageSearchListRenderComplete = false;
			},
			/** 单张上传：picks 串行调用；压缩、进度、失败隔离都由共用层负责 */
			imageSearchUploadPick(pick, uploadFilePath, callbacks) {
				return uploadImageSearchWithRetry({
					url: baseURL + '/product/searchByImage',
					showLoading: false,
					timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
					filePath: uploadFilePath,
					name: 'image',
					header: {
						Authorization: 'Bearer ' + uni.getStorageSync('token')
					},
					formData: this.imageSearchBuildFormData(pick),
					success: (uploadFileRes) => {
						// 2026-10 新增、2026-10-29 调整：捕获服务端的"关键词软过滤兜底"标记。
						// 本页请求已带 keywordFallback=false（严格按关键词），正常情况下不会置位；
						// 这里仍保留识别，用于兼容旧后端/旧缓存返回的兜底结果（置位后列表会被清空）。
						const normalized = normalizeImageSearchResponse(uploadFileRes);
						if (normalized && normalized.keywordIgnored) {
							this.imageSearchKeywordIgnored = true;
						}
						callbacks.success(normalized);
					},
					fail: (error) => callbacks.fail(error)
				});
			},
			/** 一批处理完：单张时保持原来的「找到N个相似商品」提示，多张给汇总 */
			imageSearchAfterBatchSettled(metrics) {
				if (!metrics || !metrics.total) return;
				this.imageSearchListRenderComplete = true;
				const succeeded = Number(metrics.succeeded) || 0;
				const failed = Number(metrics.failed) || 0;
				const found = Array.isArray(this.dynamicList) ? this.dynamicList.length : 0;
				let title = '';
				let icon = 'none';
				if (metrics.total === 1) {
					title = succeeded ? (found ? `找到${found}个相似商品` : this.uiText.noSimilar)
						: this.uiText.uploadFailed;
					icon = succeeded && found ? 'success' : 'none';
				} else if (!succeeded) {
					title = failed ? `${failed}张图片搜索失败，点击缩略图可重试` : this.uiText.noSimilar;
				} else {
					title = `${succeeded}张图片已出结果` + (failed ? `，${failed}张失败可点缩略图重试` : '');
					icon = found ? 'success' : 'none';
				}
				// 【2026-10-29 变更】关键词未匹配到任何商品时：不再"展示全部相似商品 + 提示"，
				// 而是把列表清空（需求：没匹配到就显示空列表），并给出对应提示。
				if (this.imageSearchKeywordIgnored) {
					this.applyKeywordNotMatchedEmpty();
					return;
				}
				uni.showToast({ title, icon });
			},
			/** 候选被全部删除（或全部失败）→ 停留在图搜态的空态，可重新选图 */
			imageSearchOnCandidatesEmptied() {
				this.imageSearchItems = [];
				// 图七：候选被删空 → 合并池也要清掉，否则空态下还留着旧结果
				this.imageSearchMergedItems = [];
				// 图八：候选都没了，「在看哪张图」的选中态也要一起清掉
				this.resetActiveQueryImageView();
				this.dynamicList = [];
				this.imageSearchTotal = 0;
				this.hasMore = false;
				this.loadStatus = 'nomore';
				this.imageSearchFilePath = '';
				this.imageSearchFormData = null;
				this.imageSearchCandidateBaseMeta = null;
				this.resultMode = 'image';
				this.imageSearchListRenderComplete = true;
			}
		}
	};
</script>

<style scoped lang="scss">
.phone-search-results { margin:24rpx; padding:28rpx; background:#fff; border-radius:18rpx; }
.phone-search-title { font-size:28rpx; font-weight:600; color:#263142; }
.phone-search-row { display:flex; align-items:center; gap:20rpx; padding:28rpx 0; }
.phone-search-row image { width:80rpx; height:80rpx; border-radius:50%; flex-shrink:0; }
.phone-search-name { flex:1; min-width:0; font-size:28rpx; color:#263142; word-break:break-all; }
.phone-search-entry { flex-shrink:0; font-size:24rpx; color:#3475f5; }
.phone-search-state { padding:36rpx 0; font-size:26rpx; color:#8993a2; text-align:center; }
.search-layout-toggle { padding:20rpx 12rpx;color:#3475f5;font-size:24rpx;white-space:nowrap; }
	// 复用「动态界面」表面：底色/间隙/分隔线同源（style/search-surface.scss）
	@import '@/style/search-surface.scss';
	.search-page {
		// 底色由 search-surface(--dynamic|--classic) 提供；内边距下放到各区域，
		// 结果列表才能按风格决定是否通栏（动态风格与首页动态界面一致）
		box-sizing: border-box;
	}

	.search-toolbar {
		position: sticky;
		top: 0;
		z-index: 30;
		display: flex;
		align-items: center;
		gap: 16rpx;
		padding: 16rpx 20rpx 20rpx;
		// 底色由 search-surface__bar 提供：与页面底色同色且不透明，滚动时不叠出第三种"缝"色
	}

	.search-box {
		display: flex;
		align-items: center;
		flex: 1;
		gap: 12rpx;
		height: 76rpx;
		padding: 0 24rpx;
		border: 2rpx solid rgba(55, 121, 244, 0.16);
		border-radius: 999rpx;
		background: #ffffff;
		box-shadow: 0 12rpx 28rpx rgba(31, 45, 61, 0.06);
	}

	.search-input {
		flex: 1;
		font-size: 28rpx;
		color: #1f2d3d;
	}

	.search-icon {
		flex-shrink: 0;
	}

	/* 搜图图标热区：与搜索框同高（76rpx），只放大可点范围，不改图标视觉尺寸。
	   图五加固：纵向用 padding 把真实热区撑到 88rpx（44px 触控下限），再用负 margin
	   抵消回来，布局高度仍是 76rpx；z-index 抬高避免被同层元素抢走点击。 */
	.search-icon-hit {
		display: flex;
		align-items: center;
		justify-content: center;
		flex-shrink: 0;
		position: relative;
		z-index: 2;
		height: 76rpx;
		padding: 6rpx 0;
		margin-top: -6rpx;
		margin-bottom: -6rpx;
		box-sizing: content-box;
	}

	/* P0 回归还原（同 pages/index/index.vue）：热区盒的「布局宽度」必须等于图标原始宽度，
	   2f9ad0b7 写成 100/64rpx 会把两个图标在搜索框内整体挤左，现改回 88/30 并用
	   padding + 等量负 margin 保住原有热区尺寸（100/88 × 88rpx）。 */
	.search-icon-hit--album {
		width: 88rpx;
		/* 相册图标视觉 88rpx 宽，左右各借 6rpx → 热区 100rpx，布局仍占 88rpx */
		padding-left: 6rpx;
		padding-right: 6rpx;
		margin-left: -6rpx;
		margin-right: -6rpx;
	}

	.search-icon-hit--camera {
		width: 30rpx;
		/* 相机图标视觉 30rpx 宽，左右各借 29rpx → 热区 88rpx 宽，布局宽度仍是 30rpx */
		padding-left: 29rpx;
		padding-right: 29rpx;
		margin-left: -29rpx;
		margin-right: -29rpx;
	}

	.search-icon--album {
		width: 88rpx;
		height: 26rpx;
	}

	.search-icon--camera {
		width: 30rpx;
		height: 30rpx;
	}

	.search-action {
		flex-shrink: 0;
		height: 76rpx;
		padding: 0 30rpx;
		border-radius: 999rpx;
		background: $search-surface-accent;
		line-height: 76rpx;
		font-size: 28rpx;
		color: #fff;
		box-shadow: 0 10rpx 22rpx rgba(55, 121, 244, 0.22);
	}

	/* 2026-10-31 变更：此处原有 .search-filter-entry / __icon / __label / --active 四条样式，
	   用于「搜索框右侧筛选入口」（上图标 + 下文字、已选条件时文字变绿）。
	   该入口已按需求从模板移除，样式随之删除，避免留下无宿主的规则。
	   注意：排序栏右侧 filter-icon 用的是 .filter-icon 规则（本文件另一处），未受影响。 */
	.search-close {
		display: flex;
		align-items: center;
		justify-content: center;
		width: 76rpx;
		height: 76rpx;
		flex-shrink: 0;
		border-radius: 999rpx;
		background: #ffffff;
		box-shadow: 0 10rpx 22rpx rgba(31, 45, 61, 0.06);
	}

	.sort-bar {
		position: sticky;
		top: 100rpx;
		z-index: 25;
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 0 32rpx 20rpx;
	}

	.sort-tabs {
		display: flex;
		align-items: center;
		gap: 34rpx;
	}

	.sort-tab {
		display: flex;
		align-items: center;
		gap: 6rpx;
		font-size: 28rpx;
		color: #7d8798;
	}

	.sort-tab--active {
		color: $search-surface-accent;
		font-weight: 600;
	}

	.sort-tab--price {
		gap: 4rpx;
	}

	.sort-arrows {
		display: flex;
		flex-direction: column;
		line-height: 1;
	}

	.filter-icon {
		width: 30rpx;
		height: 30rpx;
		flex-shrink: 0;
	}

	.result-mode-tag {
		display: inline-flex;
		align-items: center;
		margin: 0 0 18rpx 32rpx;
		padding: 8rpx 18rpx;
		border-radius: 999rpx;
		background: rgba(55, 121, 244, 0.12);
		font-size: 24rpx;
		color: $search-surface-accent;
	}

	/* 候选缩略条：与结果列表同样的左右边距 */
	.search-candidate-wrap {
		padding: 0 24rpx;
	}

	/* 顶部切片条容器：组件内部自带左右 padding，这里只负责与下方结果区留出间距 */
	.image-search-slice-wrap {
		margin-bottom: 10rpx;
	}

	.result-list {
		padding-bottom: calc(env(safe-area-inset-bottom) + 20rpx);
	}

	.result-initializing {
		display: flex;
		align-items: center;
		justify-content: center;
		min-height: 320rpx;
	}

	/* 多图进度/失败提示条：底色跟随当前风格表面色，不额外引入第三种颜色 */
	.result-batch-notice {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: 16rpx;
		margin: 0 32rpx 18rpx;
		padding: 14rpx 20rpx;
		border-radius: 16rpx;
		background: rgba(55, 121, 244, 0.08);
	}

	.result-batch-notice__text {
		flex: 1;
		font-size: 24rpx;
		color: $search-surface-accent;
	}

	.result-batch-notice__action {
		flex-shrink: 0;
		font-size: 24rpx;
		font-weight: 600;
		color: #2462d8;
	}

	/* 图七：多图合并结果提示条（替代原来的候选 tab 行） */
	.result-merged-notice {
		display: flex;
		align-items: center;
		justify-content: space-between;
		flex-wrap: wrap;
		gap: 16rpx;
		margin: 0 32rpx 18rpx;
		padding: 14rpx 20rpx;
		border-radius: 16rpx;
		background: rgba(55, 121, 244, 0.08);
	}

	/* 合并态下的只读「查询图」缩略条：让用户看得见自己上传的图（可点击放大） */
	.query-image-strip {
		display: flex;
		align-items: center;
		gap: 12rpx;
		margin: 0 32rpx 18rpx;
	}

	.query-image-strip--standalone {
		margin-top: 12rpx;
	}

	.query-image-strip__label {
		flex-shrink: 0;
		font-size: 22rpx;
		color: #8d97a8;
	}

	.query-image-strip__scroll {
		flex: 1;
		min-width: 0;
		/* 小程序 scroll-view 需要有确定高度，否则横向滚动区会塌成 0 高 */
		height: 84rpx;
		white-space: nowrap;
	}

	.query-image-strip__content {
		display: inline-flex;
		align-items: center;
		gap: 12rpx;
		padding: 2rpx 4rpx 6rpx;
	}

	.query-image-thumb {
		width: 72rpx;
		height: 72rpx;
		flex-shrink: 0;
		border-radius: 12rpx;
		background: #eef1f6;
		border: 2rpx solid rgba(55, 121, 244, 0.25);
	}

	.query-image-thumb--failed {
		border-color: rgba(226, 76, 76, 0.55);
		opacity: 0.65;
	}

	/* 图八：当前正在查看「这张图自己的结果」的缩略图（沿用缩略条既有的蓝色系描边） */
	.query-image-thumb--active {
		border-color: rgba(55, 121, 244, 0.95);
		box-shadow: 0 0 0 3rpx rgba(55, 121, 244, 0.16);
	}

	.result-merged-notice__text {
		flex: 1;
		min-width: 260rpx;
		font-size: 24rpx;
		color: $search-surface-accent;
	}

	.result-merged-notice__loading {
		flex-shrink: 0;
		font-size: 22rpx;
		color: #8d97a8;
	}

	/* 图搜空态（候选被删完 / 未找到相似商品） */
	.result-empty {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		gap: 14rpx;
		min-height: 360rpx;
		padding: 60rpx 40rpx;
		text-align: center;
	}

	.result-empty__title {
		font-size: 30rpx;
		font-weight: 600;
		color: #4a5566;
	}

	.result-empty__sub {
		font-size: 24rpx;
		color: #9aa5b5;
	}
</style>
