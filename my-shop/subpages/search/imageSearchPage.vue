<template>
	<!--
		搜图结果页（全新页面，对标拼多多"按图搜同款"）

		需求背景（2026-11-01）：甲方要求「全部新增搜图入口交互统一，参考拼多多截图多图搜图效果」。
		入口链路：首页搜索框「拍照搜同款」按钮 → 整页取景相机 → 拍照 → 本页。
		本页结构（2026-11-02 按甲方新截图重排）：
		  ① 顶部导航：左「×」关闭 +「搜图片同款」+ 右侧可左右滑动的历史搜图缩略图条
		     （当前这张红框高亮，末尾「+」可再拍/再选；点任意一张 = 用它重新搜、刷新列表）
		  ② 筛选栏：综合 / 上新 / 价格（升降序）/ 筛选（日期、来源），四个等宽项
		  ③ 下方：两列商品网格（封面 + 红色分类角标 + 两行标题 + 红色价格 + 店铺名）
		截图里还有「销量」「品牌」两项和「已拼 N 件」「N 人收藏」，后端没有对应字段，
		按甲方"没有的字段先不做"的口径先不展示。

		为什么不复用 subpages/search/searchPage.vue：
		  老的搜索页同时承担"文字搜索 / 多图候选 / 筛选回传桥"等一堆职责，页面体积与状态都很大；
		  本页是"单图搜同款"的专页，交互更轻（顶部图片条直接换图重搜），
		  单独成页既符合甲方"这是一个全新的页面"的口径，也不会让老搜索页的回归面变大。
		  两边共用同一套底层能力：utils/imageSearch.js（上传/解析/重试）、
		  utils/imageSearchHistory.js（历史）、subpages/search/components/ImageSearchHistoryStrip（图片条）。
	-->
	<view class="isp">
		<!--
			自定义导航栏（2026-11-02 按甲方新截图重排）：
			  左「×」（灰色）→ 标题「搜图片同款」居中 → 右侧等宽占位块（保证标题真正居中）
			本页在 pages.json 里是 navigationStyle: custom，状态栏高度要自己让出来。
			搜图历史图片条不再放在导航栏里，而是单独一行放在标题下方（见下方 .isp__strip）。
		-->
		<view class="isp__header" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="isp__header-bar">
				<view class="isp__close" @click="goBack">
					<text class="isp__close-icon">×</text>
				</view>
				<text class="isp__title">搜图片同款</text>
				<!-- 与左侧「×」等宽的占位块：保证标题在导航栏里真正居中（不渲染可点内容） -->
				<view class="isp__header-ghost"></view>
			</view>
		</view>
		<!--
			搜图历史图片条（按甲方要求放在标题下方独立一行）：
			可左右滑动；点击任意一张 = 用它重新搜一次并刷新整个商品列表；
			长按 = 删除该条记录；末尾「+」= 拍摄 / 相册 / 微信选图。
		-->
		<view class="isp__strip">
			<ImageSearchHistoryStrip
				:items="stripItems"
				:active-id="stripActiveId"
				:show-add="true"
				class="isp__strip-inner"
				@select="handleHistorySelect"
				@remove="handleHistoryRemove"
				@add="handleAddImage"
			/>
		</view>

		<!--
			筛选栏（对齐截图：四个等宽项、选中项红色加粗、价格带升降箭头）。
			截图里的「销量」「品牌」需要商品销量与品牌字段，后端当前没有对应数据，
			按甲方"没有的字段先不做"的口径，这里用现有能力落位：
			  综合（后端相似度顺序）/ 上新（更新时间倒序）/ 价格（升降序）/ 筛选（日期、来源弹窗）。
			排序仍只作用于已加载数据（不重新请求），与老搜索页同一口径。
		-->
		<view class="isp__filters">
			<view class="isp__filter" :class="{ 'isp__filter--active': sortType === 'comprehensive' }"
				@click="setSortType('comprehensive')">
				<text class="isp__filter-text">综合</text>
			</view>
			<view class="isp__filter" :class="{ 'isp__filter--active': sortType === 'new' }"
				@click="setSortType('new')">
				<text class="isp__filter-text">上新</text>
			</view>
			<view class="isp__filter" :class="{ 'isp__filter--active': sortType === 'price' }"
				@click="setSortType('price')">
				<text class="isp__filter-text">价格</text>
				<view class="isp__filter-arrows">
					<u-icon name="arrow-up" size="14"
						:color="sortType === 'price' && priceAscending ? '#e02e24' : '#b7bfcc'"></u-icon>
					<u-icon name="arrow-down" size="14"
						:color="sortType === 'price' && !priceAscending ? '#e02e24' : '#b7bfcc'"></u-icon>
				</view>
			</view>
			<!-- 筛选：只要有生效的条件（日期/来源），漏斗图标变绿，提示"当前有筛选在起作用" -->
			<view class="isp__filter" :class="{ 'isp__filter--filtered': hasActiveFilters }" @click="openFilterDialog">
				<text class="isp__filter-text">筛选</text>
				<!--
					2026-11-02 改为可换色的内联 SVG 漏斗（原来用的是固定的灰色 filter.png，<image> 无法改色）：
					默认灰、有筛选条件时绿；形状与原来的漏斗图标保持一致。
				-->
				<view class="isp__filter-icon"></view>
			</view>
		</view>

		<!--
			商品列表滚动区（2026-11-02 甲方要求：只让「筛选栏以下」滚动，标题/图片条/筛选栏固定）。
			高度由外层 .isp 的 flex 列布局分配（flex:1），不再写死 100vh ——
			写死 100vh 会让整页（含筛选栏）一起滚，且底部会多出一屏的空白。
		-->
		<scroll-view
			scroll-y
			class="isp__scroll"
			:lower-threshold="160"
			@scrolltolower="handleScrollToLower"
		>

			<!-- 识别中 / 空态 / 两列商品网格 -->
			<view v-if="loading && !dynamicList.length" class="isp__state">
				<u-loading mode="circle" size="38"></u-loading>
				<text class="isp__state-text">{{ uiText.recognizing }}</text>
			</view>
			<view v-else-if="!loading && !dynamicList.length" class="isp__state isp__state--empty">
				<text class="isp__state-title">{{ emptyTitle }}</text>
				<text class="isp__state-tip">{{ emptyTip }}</text>
				<view class="isp__state-btn" @click="handleAddImage">{{ uiText.pickAgain }}</view>
			</view>
			<template v-else>
				<!--
					两列商品网格（对齐截图）：封面 1:1 + 左上角红色分类角标 + 两行标题 + 红色价格 + 店铺名。
					不再复用 DynamicList：它是单列大卡，还带「删除/下架/置顶」等卖家操作，
					而截图里没有这些入口；点击卡片统一进商品详情页。
					卡片数据由 computed cardList 预先算好，模板里不做重复计算。
				-->
				<view class="isp__grid">
					<view class="isp__card" v-for="card in cardList" :key="card.key" @click="openProductDetail(card.raw)">
						<view class="isp__card-cover">
							<image class="isp__card-img" :src="card.cover" mode="aspectFill" lazy-load
								@error="handleCardCoverError(card)"></image>
							<view v-if="card.tags.length" class="isp__card-tags">
								<text v-for="(tag, tagIndex) in card.tags" :key="tagIndex" class="isp__card-tag">{{ tag }}</text>
							</view>
						</view>
						<view class="isp__card-body">
							<text class="isp__card-title">{{ card.title }}</text>
							<view class="isp__card-price">
								<text class="isp__card-price-symbol">¥</text>
								<text class="isp__card-price-value">{{ card.price }}</text>
							</view>
							<view class="isp__card-shop">
								<text class="isp__card-shop-name">{{ card.shop }}</text>
							</view>
						</view>
					</view>
				</view>
				<u-loadmore v-if="dynamicList.length" :status="loadStatus" margin-top="24" margin-bottom="30" />
			</template>
		</scroll-view>

		<!-- 筛选弹窗：与搜索页共用同一个组件，标签区块同样关闭（本页不提供标签筛选） -->
		<SearchProductDialog ref="searchProductDialog" :show-category="false"></SearchProductDialog>
		<VipRelease ref="vip_release" />

		<!-- 来源选择弹窗：苹果端用共用组件（与小程序原生弹窗样式一致），其它端走原生 showActionSheet -->
		<!-- #ifdef APP-PLUS -->
		<ImageSearchSourceSheet :visible.sync="imageSearchSourceSheetVisible"
			@select="handleImageSearchSourceSheetSelect" @cancel="handleImageSearchSourceSheetCancel" />
		<!-- #endif -->
	</view>
</template>

<script>
	// 商品卡封面需要把库里存的相对路径/文档地址补成可访问 URL；
	// uploadUrl 是上传域名基线（不传会被兜底，但显式传更稳，与其它页面一致）。
	import baseURL, { uploadUrl } from '@/utils/BaseUrl';
	import { normalizeImageUrl } from '@/utils/imageUrl.js';
	// 商品详情跳转统一走「店铺分享会话」拼参（与 DynamicList 原来的跳转口径完全一致：
	// id + userId/shopUserId + shopLink + from=share），否则详情页拿不到店主信息。
	import { buildShareShopUrl } from '@/utils/shareShopSession.js';
	import {
		IMAGE_SEARCH_BENEFIT_NAME,
		IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
		IMAGE_SEARCH_REQUEST_TIMEOUT,
		buildImageSearchFormData,
		toImageSearchFilterCsv,
		createImageSearchTrace,
		getImageSearchError,
		getImageSearchResponseError,
		markImageSearchStage,
		normalizeImageSearchResponse,
		reportImageSearchTrace,
		uploadImageSearchWithRetry
	} from '@/utils/imageSearch.js';
	import { compressImageForSearch } from '@/utils/imageCompress.js';
	import { isImageSearchH5Runtime, importOneImageSearchFileFromWechat } from '@/utils/imageSearchMulti.js';
	import {
		consumePendingImageSearchCapture,
		readImageSearchHistory,
		recordImageSearchHistory,
		removeImageSearchHistory
	} from '@/utils/imageSearchHistory.js';
	import { resolveProductListHasMore } from '@/utils/productListQuery.js';
	// 来源弹窗的平台差异（小程序原生弹窗 / 苹果端共用组件）统一收敛在这个 mixin 里
	import imageSearchSourceSheet from '@/mixins/imageSearchSourceSheet.js';
	// 组件放在本子包内（subpages/search/components/…）：主包已接近 2MB 体积上限，
	// 放到 components/ 会额外占用主包体积（构建时会提示"建议移动到子包"）。
	import ImageSearchHistoryStrip from '@/subpages/search/components/ImageSearchHistoryStrip/ImageSearchHistoryStrip.vue';
	import SearchProductDialog from '@/components/SearchProductDialog/SearchProductDialog.vue';
	import VipRelease from '@/components/Vip/release';

	/** 筛选表单默认值（与搜索页口径一致：只保留本页生效的日期与来源） */
	const getDefaultSearchForm = () => ({
		startTime: '',
		endTime: '',
		sourceList: [],
		sourceUserId: [],
		// 本页不提供标签筛选：字段仍声明，避免筛选弹窗回填时在 Vue2 下丢响应性
		categoryList: []
	});

	export default {
		mixins: [imageSearchSourceSheet],
		components: { ImageSearchHistoryStrip, SearchProductDialog, VipRelease },
		data() {
			return {
				uiText: {
					recognizing: '识别中...',
					pickAgain: '添加图片',
					loginRequired: '请先登录',
					uploadFailed: '图片上传失败，请重试',
					noSimilar: '未找到相似商品',
					imageFailed: '图片已失效，请重新选择',
					historyInvalid: '该历史图片已失效，已为你移除'
				},
				/** 历史搜图图片（最新在前），由 utils/imageSearchHistory.js 提供 */
				historyList: [],
				/**
				 * 本次运行内搜过的图（按添加顺序，新图追加在末尾，已有图原地保留位置）。
				 * 与 historyList 合并后渲染图片条：storage 读不回时也不会出现"新图覆盖旧图"。
				 * 记录成功时存的是持久化路径（与 historyList 同 key，不会重复）。
				 */
				sessionHistory: [],
				/** 当前正在使用的那条历史记录 id（用于图片条高亮）；从相机新拍时为空 */
				activeHistoryId: '',
				/** 当前查询图在本地的路径：翻页时需要对同一张图重复上传（接口按 multipart 收图） */
				currentFilePath: '',
				/**
				 * 当前查询图写入历史后拿到的**持久化路径**（saveFile 之后）。
				 * 图片条判重/高亮时要用它：历史里存的是持久化路径，而 currentFilePath 是
				 * 压缩后的临时路径，两者字符串不同，只比一个会把同一张图显示成两张。
				 */
				currentRecordPath: '',
				/** 商品列表 */
				dynamicList: [],
				/** 首屏是否正在识别（区分 loading 与"真的没结果"，避免闪空态） */
				loading: false,
				/** 是否正在加载下一页 */
				loadingMore: false,
				page: 1,
				pageSize: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
				total: 0,
				hasMore: false,
				loadStatus: 'loadmore',
				/** 空态文案：首次进入（还没选图）引导拍/选图；搜过之后才是"未找到相似商品" */
				emptyTitle: '拍张照片，搜索同款',
				emptyTip: '也可以点顶部「+」从相册选一张',
				/** 排序：综合=保持后端相似度顺序；上新=按更新时间倒序；价格=可切升降序 */
				sortType: 'comprehensive',
				priceAscending: true,
				/** 筛选条件（日期 / 来源）：改完直接重新发起一次图搜，参数由后端过滤 */
				searchForm: getDefaultSearchForm(),
				/** 请求序号：切图/翻页时旧响应必须丢弃，否则会覆盖新结果（串图） */
				requestId: 0,
				/** 状态栏高度（px）：navigationStyle=custom 时要自己让出 */
				statusBarHeight: 20,
				/** 埋点：记录选图→上传→解析各阶段耗时，用于"优化搜图接口响应速度"的量化 */
				imageSearchTrace: null,
				/**
				 * 封面加载失败的卡片键集合（key = 商品id@店主id）。
				 * 命中后该卡片改用占位图：图搜结果里商品图 404（被删/被清理）很常见，
				 * 直接留裂图会让整个网格显得"坏了"。
				 * 用独立对象而不是改 item.mainImage：列表数据同时参与排序/去重/合并，
				 * 就地改字段会污染后续分页去重逻辑。
				 */
				brokenCoverKeys: {}
			};
		},
		computed: {
			/**
			 * 当前筛选栏是否有"生效的筛选条件"（日期区间 / 来源）。
			 *
			 * 用途：筛选按钮的漏斗图标在这两种状态下要区分颜色 —— 没筛选是灰色，
			 * 有筛选是绿色（甲方要求），让用户一眼看出"列表正被条件过滤着"，
			 * 不至于以为是搜图结果少了。
			 * 口径与 openFilterDialog 回填、buildFormData 下发的字段保持一致：
			 * 只有 startTime / endTime / sourceList / sourceUserId 会真正影响请求。
			 */
			hasActiveFilters() {
				const form = this.searchForm || {};
				const hasDate = !!String(form.startTime || '').trim() || !!String(form.endTime || '').trim();
				const hasSource = (Array.isArray(form.sourceList) && form.sourceList.length > 0)
					|| (Array.isArray(form.sourceUserId) && form.sourceUserId.length > 0);
				return hasDate || hasSource;
			},
			/**
			 * 图片条要展示的条目 = 本次运行内搜过的图（sessionHistory）+ 账号历史（historyList）。
			 *
			 * 【2026-11-02 修复：选第 2 张图时第 1 张被覆盖】
			 * 历史持久化依赖 storage，个别端会出现"写得进、读不回"或"读回来的形态解析不了"，
			 * 一旦 record 返回的列表只有 1 条，图片条就只剩最新那张，看起来像被覆盖。
			 * 这里在页面内再维护一份"本次运行搜过的图"，与历史合并去重：
			 *   · 记录成功时，session 里存的是**持久化后的路径**，与 historyList 的条目同 key，
			 *     合并后不会出现重复缩略图；
			 *   · 记录失败时，session 里存的是本地路径，至少保证"搜过的图都还在图片条上"。
			 * 页面重新进入时 session 为空，展示的就是账号历史本身。
			 */
			stripItems() {
				const session = Array.isArray(this.sessionHistory) ? this.sessionHistory : [];
				const stored = Array.isArray(this.historyList) ? this.historyList : [];
				const merged = [];
				const seen = {};
				const pushItem = (item) => {
					if (!item) return;
					const path = String(item.filePath || '').trim();
					if (!path || seen[path]) return;
					seen[path] = true;
					merged.push(item);
				};
				/*
				 * 顺序：**先账号历史、再会话缓存**。
				 * 历史里的顺序就是添加顺序（storage 里怎么存就怎么渲染），会话缓存只用来补
				 * "storage 没写成功、历史里还没有"的图，必须排在后面，
				 * 否则刚搜的图会被顶到第一位（甲方明确要求保留原有位置）。
				 */
				stored.forEach(pushItem);
				session.forEach(pushItem);
				/*
				 * 兜底：当前正在搜的这张图如果既不在历史、也不在会话缓存里（记录还没回来），
				 * 才补一条在最末尾。
				 *
				 * 【2026-11-02 修复：加号左边多出一张图】
				 * 之前这里只拿 currentFilePath（临时/压缩路径）去判重，而历史里存的是
				 * 持久化后的路径（saveFile 后的 wxfile:// / uniapp_save 路径），两者字符串不同，
				 * 于是同一张图被当成两张：历史里一条 + 这里补的一条 —— 加号左边就多出一张。
				 * 现在同步记录"这张图持久化后的路径"（currentRecordPath），两个路径任意一个命中即视为已存在。
				 */
				const current = String(this.currentFilePath || '').trim();
				const recorded = String(this.currentRecordPath || '').trim();
				const currentExists = (current && seen[current]) || (recorded && seen[recorded]);
				if (current && !currentExists) {
					merged.push({
						id: '__current_image__',
						filePath: current,
						mediaType: 'image',
						createdAt: Date.now()
					});
				}
				return merged.slice(0, 20);
			},

			/** 图片条高亮项：优先按"当前图的路径"匹配，匹配不到再退回历史记录 id */
			stripActiveId() {
				const current = String(this.currentFilePath || '').trim();
				const recorded = String(this.currentRecordPath || '').trim();
				const items = this.stripItems || [];
				// 历史里存的是持久化路径，当前图可能是临时路径，两个都要比对，否则高亮会落空
				for (let i = 0; i < items.length; i += 1) {
					const path = String(items[i].filePath || '');
					if (path && (path === current || path === recorded)) return items[i].id;
				}
				if (this.activeHistoryId) return this.activeHistoryId;
				return current ? '__current_image__' : '';
			},

			/**
			 * 两列网格卡片的视图模型（原始商品项 → 渲染字段）。
			 *
			 * 为什么放在 computed 而不是模板里直接调方法：
			 * 微信小程序的模板表达式每次 setData/渲染都会重新求值，
			 * 卡片里的封面地址归一化、分类清洗都是字符串遍历，直接写在 v-for 里
			 * 会随列表长度成倍放大渲染开销；这里只在 dynamicList 变化时算一次。
			 *
			 * 展示口径（全部来自接口已有字段，不新造数据）：
			 *   cover  ← mainImage，缺失时退 imageList[0]，再缺失用商品占位图
			 *   tags   ← categoryList 前两个（截图里的红色角标位置）
			 *   title  ← name，缺失退 description（本库不少商品只有描述）
			 *   price  ← displayPrice（后端已按价格可见性算好），缺失退 price，再缺失显示「面议」
			 *   shop   ← sellerNickname，缺失显示「进店看看」
			 * 截图里的「已拼 N 件 / N 人收藏」需要销量与收藏字段，后端没有，按甲方口径先不做。
			 */
			cardList() {
				const list = Array.isArray(this.dynamicList) ? this.dynamicList : [];
				return list.map((item, index) => {
					// getItemKey 为空（商品 id 缺失的脏数据）时退回下标，
					// 否则多个卡片共用空字符串 key，Vue 会告警且复用错卡片
					const key = this.getItemKey(item) || `card-${index}`;
					return {
						key,
						raw: item,
						// 该卡片封面已经 404 过 → 直接用占位图，避免反复请求同一张坏图
						cover: this.brokenCoverKeys[key] ? '/static/empty-product.png' : this.getCardCover(item),
						tags: this.getCardTags(item),
						title: this.getCardTitle(item),
						price: this.getCardPrice(item),
						shop: this.getCardShop(item)
					};
				});
			}
		},
		onLoad() {
			/*
			 * 自定义导航栏：计算给固定头让出的顶部高度（甲方要求：标题栏必须贴在屏幕最顶端）。
			 *
			 * 【2026-11-02 最终口径】
			 *   · App（APP-PLUS）：补 0。App 的页面 webview 起始位置已经由系统/uni-app 处理好
			 *     （非全屏时在状态栏下方、全屏时不显示状态栏），这里再按 statusBarHeight 补一次，
			 *     只会在标题栏上方凭空多出一条空白 —— 甲方连续两次反馈的就是这段空白。
			 *     若以后 App 改成"显示状态栏 + 全屏 webview"，改成补 statusBarHeight 即可。
			 *   · 小程序（navigationStyle: custom）：页面从屏幕最顶端开始画，必须自己让出状态栏高度，
			 *     否则标题会被右上角的时间/电量压住。
			 */
			try {
				// #ifdef APP-PLUS
				this.statusBarHeight = 0;
				// #endif
				// #ifndef APP-PLUS
				const systemInfo = uni.getSystemInfoSync() || {};
				const statusBar = Number(systemInfo.statusBarHeight) || 0;
				if (statusBar > 0) {
					this.statusBarHeight = statusBar;
				}
				// #endif
			} catch (error) {
				// 读不到设备信息不影响使用，保持默认值
			}
		},
		onShow() {
			// 每次回到本页都刷新一次图片条：用户可能刚从相册删过文件，或相机页刚写入新图
			this.loadHistory();
			// 消费"相机页拍完"的交接数据（含从本页点「+」再拍一张返回的情况）。
			// 放在 onShow 而不是 onLoad：相机页返回时不会重新触发 onLoad，只有 onShow 会。
			const pending = consumePendingImageSearchCapture();
			if (pending && pending.filePath) {
				this.startSearchWithImage(pending.filePath, { entry: pending.entry || 'camera' });
			}
		},
		methods: {
			/** 返回上一页；极端情况（栈里没有其它页面）回首页，避免停在一个空白页上 */
			goBack() {
				const pages = getCurrentPages();
				if (Array.isArray(pages) && pages.length > 1) {
					uni.navigateBack();
					return;
				}
				uni.reLaunch({ url: '/pages/index/index' });
			},

			/* ========================= 历史图片条 ========================= */

			/** 读取当前账号的搜图历史（未登录 / 无记录时为空数组，图片条只显示「+」） */
			loadHistory() {
				this.historyList = readImageSearchHistory();
			},

			/**
			 * 点击历史图：用这张图重新搜同款。
			 *
			 * 先校验文件还在不在：App 重启或系统清理缓存后，历史里的临时路径可能已经失效，
			 * 这时直接上传会得到一条看不懂的"上传失败"，不如明确告诉用户"图片已失效"并移除该条。
			 */
			async handleHistorySelect(item) {
				if (!item || !item.filePath) return;
				if (this.loading) return;
				const exists = await this.checkFileExists(item.filePath);
				if (!exists) {
					uni.showToast({ title: this.uiText.historyInvalid, icon: 'none' });
					this.historyList = removeImageSearchHistory(item.id);
					// 会话缓存里也要摘掉，否则图片条上还留着一个点不开的失效条目
					this.sessionHistory = (this.sessionHistory || []).filter((record) => record.id !== item.id);
					if (this.activeHistoryId === item.id) this.activeHistoryId = '';
					return;
				}
				this.activeHistoryId = item.id;
				// 历史里保存的就是上次真正上传的那份文件（已压缩过），因此不再二次压缩
				this.runSearch(item.filePath, { compressed: true, addToHistory: false });
			},

			/**
			 * 长按删除某条历史（组件里已做二次确认，这里只做数据删除）。
			 *
			 * 2026-11-02 甲方要求：如果删掉的正是"当前选中的那张"，要把剩下的**第 1 张**设为已选择。
			 * 这里不只是改高亮：还会用第 1 张重新搜一次（等价于用户手动点它），
			 * 否则会出现"图片条高亮的是 A、下面列出的却是已删掉的 B 的结果"这种前后矛盾的画面。
			 * 删光（一张都不剩）时只清空选中态，列表保持原样，等用户再选图。
			 */
			handleHistoryRemove(item) {
				if (!item || !item.id) return;
				// 判断这条是不是"当前正在用"的：id 命中，或路径命中（临时路径 / 持久化路径都算）
				const removedPath = String(item.filePath || '').trim();
				const wasActive = this.activeHistoryId === item.id
					|| (!!removedPath && (removedPath === String(this.currentFilePath || '')
						|| removedPath === String(this.currentRecordPath || '')));

				this.historyList = removeImageSearchHistory(item.id);
				// 同步清理会话缓存（历史图重搜时会写进 session，不清理会在图片条上"删不掉"）
				this.sessionHistory = (this.sessionHistory || []).filter((record) => record.id !== item.id);

				if (!wasActive) return;
				this.activeHistoryId = '';
				// stripItems 是 computed：上面两处赋值后它已经是"删除之后"的列表
				const remaining = this.stripItems || [];
				if (!remaining.length) return;
				// 复用点击历史图那条链路：设置选中 + 重新搜一次，保证高亮与列表结果一致
				this.handleHistorySelect(remaining[0]);
			},

			/**
			 * 判断本地文件是否还存在。
			 *
			 * 用 uni.getFileSystemManager().access；H5 / 部分平台没有这个能力时直接返回 true
			 * （宁可按"存在"处理，让上传去发现真实问题，也不要误删用户的历史记录）。
			 */
			checkFileExists(filePath) {
				return new Promise((resolve) => {
					let fs = null;
					try {
						fs = typeof uni !== 'undefined' && typeof uni.getFileSystemManager === 'function'
							? uni.getFileSystemManager()
							: null;
					} catch (error) {
						fs = null;
					}
					if (!fs || typeof fs.access !== 'function') {
						resolve(true);
						return;
					}
					try {
						fs.access({
							path: filePath,
							success: () => resolve(true),
							fail: () => resolve(false)
						});
					} catch (error) {
						resolve(true);
					}
				});
			},

			/* ========================= 新增图片 ========================= */

			/**
			 * 「+」按钮：弹出图片来源选择（拍摄 / 从手机相册选择 / 从微信聊天选择）。
			 * 文案与样式沿用既有搜图入口（mixins/imageSearchSourceSheet.js），保证"所有入口一套交互"。
			 */
			async handleAddImage() {
				if (!this.ensureLoggedIn()) return;
				if (!(await this.ensureImageSearchVip())) return;
				const key = await this.openImageSearchSourceSheet();
				if (key) this.handleImageSourceSelect(key);
			},

			/** 来源选择后的分发 */
			handleImageSourceSelect(key) {
				if (key === 'camera') {
					// 用系统原生相机再拍一张（不再进自研取景页：App 端 <camera> 上的
					// <cover-view> 收不到点击事件，取景页按钮全部点不动，该页面已删除）。
					// 拍完直接在本页发起搜图，不需要 storage 交接。
					this.captureFromSystemCamera();
					return;
				}
				if (key === 'wechatFile') {
					this.pickFromWechat();
					return;
				}
				if (key === 'album') this.pickFromAlbum();
			},

			/**
			 * 系统相机拍照（「+」→ 拍摄）。
			 *
			 * 拍完与相册选图汇入同一条 startSearchWithImage 流程
			 * （压缩 → 记历史 → 发起搜图），所以这里只负责"拿到一张图"，
			 * 不重复实现压缩与历史写入。
			 * 用户取消拍照属于正常路径，静默返回。
			 *
			 * @returns {void}
			 */
			captureFromSystemCamera() {
				if (typeof uni.chooseImage !== 'function') {
					uni.showToast({ title: '当前环境不支持拍照，请从相册选择', icon: 'none' });
					return;
				}
				uni.chooseImage({
					count: 1,
					// 与首页入口同口径：先压一次，进流程后再有 compressImageForSearch 兜底
					sizeType: ['compressed'],
					sourceType: ['camera'],
					success: (res) => {
						const filePath = res && res.tempFilePaths && res.tempFilePaths[0];
						if (!filePath) return;
						this.startSearchWithImage(filePath, { entry: 'page-camera' });
					},
					fail: (err) => {
						// 取消拍照（errMsg 带 cancel）静默；权限 / 相机异常才提示，避免「点了没反应」
						const message = String((err && (err.errMsg || err.message)) || '');
						if (!/cancel/i.test(message)) {
							uni.showToast({ title: '调起相机失败，请检查相机权限', icon: 'none' });
						}
					}
				});
			},

			/**
			 * 相册选图。
			 *
			 * 走 chooseMedia（可同时选到视频，视频取封面帧搜图，与老入口口径一致）；
			 * H5 端 chooseMedia 能力不一致，退回 chooseImage 只选图片。
			 */
			pickFromAlbum() {
				if (typeof uni.chooseMedia === 'function' && !isImageSearchH5Runtime()) {
					uni.chooseMedia({
						count: 1,
						mediaType: ['image', 'video'],
						sourceType: ['album'],
						success: (mediaRes) => {
							const file = mediaRes && mediaRes.tempFiles && mediaRes.tempFiles[0];
							if (!file) return;
							// 视频取封面帧（thumbTempFilePath），与 utils/imageSearch.js 的 normalizeImageSearchMedia 同一口径
							const isVideo = file.fileType === 'video';
							const filePath = isVideo ? file.thumbTempFilePath : file.tempFilePath;
							if (!filePath) {
								uni.showToast({ title: '视频封面获取失败', icon: 'none' });
								return;
							}
							this.startSearchWithImage(filePath, { entry: 'page-album' });
						},
						fail: () => {
							// 用户取消选择：静默
						}
					});
					return;
				}
				if (typeof uni.chooseImage === 'function') {
					uni.chooseImage({
						count: 1,
						sizeType: ['compressed'],
						sourceType: ['album'],
						success: (res) => {
							const filePath = res && res.tempFilePaths && res.tempFilePaths[0];
							if (!filePath) return;
							this.startSearchWithImage(filePath, { entry: 'page-album' });
						},
						fail: () => {}
					});
					return;
				}
				uni.showToast({ title: '当前基础库不支持相册选择', icon: 'none' });
			},

			/**
			 * 从微信聊天选图。
			 * 小程序端用原生 chooseMessageFile；App 端走"借道自家小程序"的导入会话
			 * （见 utils/wxImportSession.js）；H5 不支持，给一句提示。
			 */
			async pickFromWechat() {
				// #ifdef MP-WEIXIN
				uni.chooseMessageFile({
					count: 1,
					type: 'image',
					success: (fileRes) => {
						const file = fileRes && fileRes.tempFiles && fileRes.tempFiles[0];
						if (!file || !file.path) return;
						this.startSearchWithImage(file.path, { entry: 'page-wechat' });
					},
					fail: () => {}
				});
				return;
				// #endif
				// #ifdef APP-PLUS
				const imported = await importOneImageSearchFileFromWechat();
				if (!imported || !imported.ok) {
					uni.showToast({ title: (imported && imported.message) || '没有收到从微信导入的图片，请重试', icon: 'none' });
					return;
				}
				this.startSearchWithImage(imported.file.tempFilePath, { entry: 'page-wechat' });
				return;
				// #endif
				// #ifdef H5
				uni.showToast({ title: '请在小程序端从微信聊天选择', icon: 'none' });
				// #endif
			},

			/* ========================= 搜图主流程 ========================= */

			/**
			 * 新图片（相机 / 相册 / 微信）：压缩后发起搜图，并把这张图记进历史。
			 *
			 * 压缩只在这里做一次：相机拍的原图动辄 3~8MB，直接上传会明显拖慢"搜图响应"；
			 * compressImageForSearch 内部按长边 1080 / 质量 60~72 处理，失败会原图兜底（不会卡住流程）。
			 *
			 * @param {String} filePath 原始图片路径
			 * @param {Object} options { entry } 入口标记（只用于埋点排查）
			 */
			async startSearchWithImage(filePath, options = {}) {
				if (!this.ensureLoggedIn()) return;
				const rawPath = String(filePath || '').trim();
				if (!rawPath) return;
				// 新图进来先清掉高亮：这条图还没进历史（搜成功后才会写入）
				this.activeHistoryId = '';
				let uploadPath = rawPath;
				try {
					uploadPath = await compressImageForSearch(rawPath);
				} catch (error) {
					uploadPath = rawPath;
				}
				this.runSearch(uploadPath, { compressed: true, addToHistory: true, entry: options.entry || 'page' });
			},

			/**
			 * 发起一次图搜（首屏）。
			 *
			 * @param {String} filePath 要上传的图片路径（已压缩）
			 * @param {Object} options
			 * @param {Boolean} options.addToHistory 成功后是否写入搜图历史（新图 true，历史图重搜 false）
			 * @param {String} options.entry 入口标记
			 */
			runSearch(filePath, options = {}) {
				const uploadPath = String(filePath || '').trim();
				if (!uploadPath) return;
				// 请求序号自增：历史图快速连点 / 翻页与切图交叉时，旧响应会被下面的判断丢弃
				this.requestId += 1;
				const requestId = this.requestId;
				this.currentFilePath = uploadPath;
				// 新一轮搜图：持久化路径还没生成，先清掉，避免图片条用上一张图的路径去判重
				this.currentRecordPath = '';
				this.loading = true;
				this.loadingMore = false;
				this.page = 1;
				this.total = 0;
				this.hasMore = false;
				this.loadStatus = 'loadmore';
				this.emptyTitle = this.uiText.noSimilar;
				this.emptyTip = '可点击顶部「+」换一张图片再试';
				this.imageSearchTrace = createImageSearchTrace('image-search-page');
				markImageSearchStage(this.imageSearchTrace, 'selection');

				uploadImageSearchWithRetry({
					url: baseURL + '/product/searchByImage',
					showLoading: false,
					timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
					filePath: uploadPath,
					name: 'image',
					header: {
						Authorization: 'Bearer ' + uni.getStorageSync('token')
					},
					formData: this.buildFormData(1),
					success: (uploadFileRes) => {
						// 已经切到别的图 / 又发起了新一轮：直接丢弃这次响应
						if (requestId !== this.requestId) return;
						markImageSearchStage(this.imageSearchTrace, 'request');
						const result = normalizeImageSearchResponse(uploadFileRes);
						if (!result.ok) {
							const responseError = getImageSearchResponseError(result, this.uiText.noSimilar);
							console.error('[image-search-page] server response', result.raw);
							reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: responseError.code });
							this.applyFailure(responseError.message);
							return;
						}
						const items = this.normalizeItems(result.items);
						this.total = Number(result.total) || items.length;
						this.dynamicList = this.applySort(items);
						this.hasMore = resolveProductListHasMore({
							list: items,
							totalCount: this.total,
							page: 1,
							size: this.pageSize,
							pageBased: true
						});
						// 首屏成功后才把页码推进到 2；没有更多时保持 1，避免多余请求
						this.page = this.hasMore ? 2 : 1;
						this.loadStatus = this.hasMore ? 'loadmore' : 'nomore';
						this.loading = false;
						reportImageSearchTrace(this.imageSearchTrace, { ok: true, count: items.length });
						// 写历史：新图（相机/相册/微信）必写；历史图重搜一般是"已经在历史里"，
						// 只在历史为空时才补写一条兜底（否则每次点同一张历史图都会再落一份持久文件、
						// 生成一条新路径，反而在图片条里出现重复缩略图）。写失败不影响展示。
						if (options.addToHistory !== false || !this.historyList.length) {
							this.pushHistoryFile(uploadPath, options.entry);
						}
					},
					fail: (error) => {
						if (requestId !== this.requestId) return;
						const searchError = getImageSearchError(error, this.uiText.uploadFailed);
						reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: searchError.code });
						if (!searchError.silent) this.applyFailure(searchError.message);
						else this.loading = false;
					},
					complete: () => {
						if (requestId === this.requestId) this.loading = false;
					}
				});
			},

			/**
			 * 加载下一页。
			 *
			 * 图搜接口按 multipart 收图，翻页时仍需把同一张图再传一次（后端用 page/size 分页），
			 * 因此这里复用 currentFilePath；没有当前图（空态）时直接返回，不发空请求。
			 */
			handleScrollToLower() {
				if (!this.hasMore || this.loadingMore || this.loading || !this.currentFilePath) return;
				this.requestId += 1;
				const requestId = this.requestId;
				const nextPage = this.page;
				this.loadingMore = true;
				this.loadStatus = 'loading';
				uploadImageSearchWithRetry({
					url: baseURL + '/product/searchByImage',
					showLoading: false,
					timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
					filePath: this.currentFilePath,
					name: 'image',
					header: {
						Authorization: 'Bearer ' + uni.getStorageSync('token')
					},
					formData: this.buildFormData(nextPage),
					success: (uploadFileRes) => {
						if (requestId !== this.requestId) return;
						const result = normalizeImageSearchResponse(uploadFileRes);
						if (!result.ok) {
							this.loadingMore = false;
							this.loadStatus = this.hasMore ? 'loadmore' : 'nomore';
							return;
						}
						const incoming = this.normalizeItems(result.items);
						const merged = this.mergeItems(this.dynamicList, incoming);
						this.dynamicList = this.applySort(merged);
						this.total = Math.max(this.total, Number(result.total) || 0);
						this.hasMore = incoming.length > 0 && resolveProductListHasMore({
							list: incoming,
							totalCount: this.total,
							page: nextPage,
							size: this.pageSize,
							pageBased: true
						});
						this.page = nextPage + 1;
						this.loadingMore = false;
						this.loadStatus = this.hasMore ? 'loadmore' : 'nomore';
					},
					fail: () => {
						if (requestId !== this.requestId) return;
						// 翻页失败只回退状态，不动已渲染的列表：否则用户滑到底部会突然"全部消失"
						this.loadingMore = false;
						this.loadStatus = 'loadmore';
					},
					complete: () => {
						// 兜底复位：序号不匹配说明用户已经切图（新一轮 runSearch 会整体重置状态），
						// 匹配时才需要在这里确认"加载更多"已结束，避免底部一直转圈。
						if (requestId === this.requestId) this.loadingMore = false;
					}
				});
			},

			/** 首屏失败：给出可读的空态文案（不弹全屏遮罩，用户能直接点「+」重试） */
			applyFailure(message) {
				this.loading = false;
				this.loadingMore = false;
				this.dynamicList = [];
				this.hasMore = false;
				this.loadStatus = 'nomore';
				this.emptyTitle = message || this.uiText.noSimilar;
				this.emptyTip = '可点击顶部「+」重新选择图片';
			},

			/**
			 * 组装图搜请求参数（口径与老搜索页 imageSearchBuildFormData 一致）。
			 *
			 * 注意：buildImageSearchFormData 是"显式白名单"，未列出的字段会被丢弃，
			 * 所以这里把排序、日期、来源一次性带齐，翻页时复用同一个方法保证口径一致。
			 */
			buildFormData(page) {
				const form = this.searchForm || {};
				return buildImageSearchFormData({
					page: page || 1,
					size: this.pageSize,
					searchScope: 'dynamic',
					mediaType: 'image',
					sortType: this.sortType || 'comprehensive',
					priceAscending: this.priceAscending !== false,
					startTime: form.startTime || '',
					endTime: form.endTime || '',
					sourceList: toImageSearchFilterCsv(form.sourceList),
					categoryList: '',
					// 本页没有关键词输入框：显式传空串，函数内部会跳过该字段
					keyword: ''
				});
			},

			/* ========================= 列表数据的清洗 / 排序 ========================= */

			/**
			 * 清洗后端返回的商品：过滤已删除 / 已下架，并补上渲染需要的 owner 标记。
			 *
			 * 与老搜索页 normalizeImageSearchItems 保持同一口径：
			 *   · deleted=1 或 status≠1 的商品绝对不进列表（否则点进详情会 404）；
			 *   · 其它字段原样保留，交给本页的两列网格卡片（cardList）渲染。
			 */
			normalizeItems(items) {
				return (Array.isArray(items) ? items : []).filter((item) => {
					if (!item) return false;
					if (item.deleted === 1 || item.deleted === '1') return false;
					if (item.status !== undefined && item.status !== null && Number(item.status) !== 1) return false;
					return true;
				});
			},

			/** 商品唯一键：商品 id + 归属人，避免不同店主的同号商品被误判成重复 */
			getItemKey(item) {
				if (!item) return '';
				const id = item.id !== undefined && item.id !== null ? String(item.id) : '';
				const owner = this.getItemOwnerId(item);
				return id ? id + '@' + owner : '';
			},

			/** 商品归属人 id（列表卡片上的"我的/关注"操作依赖它） */
			getItemOwnerId(item) {
				if (!item) return '';
				const keys = ['createUserId', 'userId', 'sellerId', 'ownerId', 'shopUserId'];
				const key = keys.find((name) => item[name] !== undefined && item[name] !== null);
				const value = key ? item[key] : '';
				return value === undefined || value === null ? '' : String(value);
			},

			/**
			 * 合并翻页结果：按 getItemKey 去重，保留已有的那一条。
			 * 后端分页偶发会重复返回同一条（相似度边界的商品），不去重就会出现"同一个商品连着两行"。
			 */
			mergeItems(existing, incoming) {
				const seen = new Set();
				const merged = [];
				[...(Array.isArray(existing) ? existing : []), ...(Array.isArray(incoming) ? incoming : [])]
					.forEach((item) => {
						const key = this.getItemKey(item);
						if (!key || seen.has(key)) return;
						seen.add(key);
						merged.push(item);
					});
				return merged;
			},

			/** 商品更新时间戳（"上新"排序用） */
			getItemTimestamp(item) {
				const raw = item && (item.updateTime || item.createTime);
				if (!raw) return 0;
				const time = new Date(String(raw).replace(' ', 'T')).getTime();
				return Number.isFinite(time) ? time : 0;
			},

			/** 商品价格（价格排序用；取不到按 0 处理，不参与"NaN"比较） */
			getItemPrice(item) {
				const raw = item && (item.displayPriceNum || item.priceNum || item.displayPrice || item.price);
				const num = Number(raw);
				return Number.isFinite(num) ? num : 0;
			},

			/**
			 * 按当前排序规则加工列表。
			 * 综合 = 保持后端相似度顺序（图搜的核心结果，禁止在前端重排）；
			 * 上新 = 更新时间倒序；价格 = 升/降序（再点一次价格切换）。
			 */
			applySort(list) {
				const result = Array.isArray(list) ? [...list] : [];
				const sortType = this.sortType || 'comprehensive';
				if (sortType === 'new') {
					result.sort((a, b) => this.getItemTimestamp(b) - this.getItemTimestamp(a));
				} else if (sortType === 'price') {
					const ascending = this.priceAscending !== false;
					result.sort((a, b) => {
						const diff = this.getItemPrice(a) - this.getItemPrice(b);
						return ascending ? diff : -diff;
					});
				}
				return result;
			},

			/** 切换排序：只影响已加载数据，不重新请求（与老搜索页一致） */
			setSortType(nextType) {
				if (!nextType) return;
				if (nextType === 'price' && this.sortType === 'price') {
					this.priceAscending = !this.priceAscending;
				} else {
					this.sortType = nextType;
					if (nextType === 'price') this.priceAscending = true;
				}
				this.dynamicList = this.applySort(this.dynamicList);
			},

			/* ========================= 两列卡片：字段归一化 ========================= */

			/**
			 * 卡片封面地址。
			 * 优先 mainImage（首图），没有就取 imageList 第一张；两者都空时用项目统一的
			 * 空商品占位图，避免卡片顶部出现一块白色空洞。
			 * 走 normalizeImageUrl 是因为库里可能存相对路径或 loopback 地址，
			 * 小程序 <image> 直接拿相对路径会 404。
			 */
			getCardCover(item) {
				if (!item) return '/static/empty-product.png';
				const imageList = Array.isArray(item.imageList) ? item.imageList : [];
				const raw = item.mainImage || imageList[0] || '';
				return normalizeImageUrl(raw, uploadUrl) || '/static/empty-product.png';
			},

			/**
			 * 封面加载失败：把该卡片记为"坏图"，cardList 会改用占位图渲染。
			 * 用 $set 而不是直接赋值：brokenCoverKeys 是运行时新增的键，
			 * Vue2 侦测不到新增属性，不 $set 的话视图不会刷新。
			 */
			handleCardCoverError(card) {
				if (!card || !card.key) return;
				if (this.brokenCoverKeys[card.key]) return;
				this.$set(this.brokenCoverKeys, card.key, true);
				console.warn('[image-search-page] 商品封面加载失败，已使用占位图', card.key, card.cover);
			},

			/**
			 * 卡片上的分类列表（统一成数组）。
			 *
			 * 兼容两种形态：正常是数组；个别接口/缓存会把整个 JSON 串成字符串，
			 * 这里一并 parse 掉，避免后续遍历出错。
			 */
			getCategoryList(item) {
				const raw = item ? item.categoryList : null;
				if (Array.isArray(raw)) return raw;
				if (typeof raw === 'string' && raw.trim()) {
					try {
						const parsed = JSON.parse(raw);
						return Array.isArray(parsed) ? parsed : [];
					} catch (error) {
						return [];
					}
				}
				return [];
			},

			/**
			 * 单个分类值 → 用于展示的分类名。
			 *
			 * 【2026-11-02 修复：卡片上出现红色 JSON 文本】
			 * 根因：sys_product.category_list 存的是对象数组
			 *   [{"id":20001,"name":"[MOCK]鞋类"}, …]
			 * 而接口 DTO 的 categoryList 是 List<String>，返回时每个元素被序列化成了
			 * **JSON 字符串**（如 "{\"id\":20001,\"name\":\"[MOCK]鞋类\"}"）。
			 * 之前直接把这个字符串当分类名渲染，于是卡片角标显示成
			 * `{"id":20278,"n…` 这种红色 JSON 文本。
			 * 现在统一解析出 name 字段再展示；解析失败就返回空（宁可不显示，
			 * 也不能把原始 JSON 甩给用户看）。
			 */
			parseCategoryName(value) {
				if (value === null || value === undefined) return '';
				// 对象形态：直接取常见名称字段
				if (typeof value === 'object') {
					const name = value.name || value.categoryName || value.label || '';
					return String(name).trim();
				}
				const raw = String(value).trim();
				if (!raw) return '';
				// 字符串形态：只有以 { / [ 开头才尝试 JSON 解析，普通分类名直接返回
				const head = raw.charAt(0);
				if (head === '{' || head === '[') {
					try {
						const parsed = JSON.parse(raw);
						if (Array.isArray(parsed)) {
							// 极少数情况下每个元素又是整段数组，取第一个能解析出名称的
							for (let i = 0; i < parsed.length; i += 1) {
								const name = this.parseCategoryName(parsed[i]);
								if (name) return name;
							}
							return '';
						}
						return this.parseCategoryName(parsed);
					} catch (error) {
						// 解析不了就不要展示（否则又是一段红色的 JSON 文本）
						return '';
					}
				}
				return raw;
			},

			/**
			 * 图片左上角的红色角标：取分类前两个（去重、去空）。
			 * 再多会盖住图片主体，也不利于两列卡片对齐。
			 */
			getCardTags(item) {
				const list = this.getCategoryList(item);
				const tags = [];
				for (let i = 0; i < list.length && tags.length < 2; i += 1) {
					const text = this.parseCategoryName(list[i]);
					if (text && tags.indexOf(text) === -1) tags.push(text);
				}
				return tags;
			},

			/** 卡片标题：name 优先，缺名退 description；两行截断由样式负责 */
			getCardTitle(item) {
				if (!item) return '';
				const title = item.name || item.description || '';
				return String(title).trim() || '未命名商品';
			},

			/**
			 * 卡片价格：displayPrice 是后端按"当前查看者可见性"算好的展示价（含批发价/隐藏价规则），
			 * 缺失时才退原始 price；两者都没有就显示「面议」，不显示 0（0 会被误解成免费）。
			 */
			getCardPrice(item) {
				if (!item) return '面议';
				const raw = item.displayPrice !== undefined && item.displayPrice !== null && item.displayPrice !== ''
					? item.displayPrice
					: item.price;
				if (raw === undefined || raw === null || String(raw).trim() === '') return '面议';
				return String(raw).trim();
			},

			/** 卡片店铺名：sellerNickname 优先；没有昵称时用中性文案，不显示空行 */
			getCardShop(item) {
				if (!item) return '';
				const name = item.sellerNickname || item.avatarName || '';
				return String(name).trim() || '进店看看';
			},

			/**
			 * 点击卡片进商品详情。
			 * 参数与 DynamicList 原来调用的完全一致（id + userId/shopUserId + shopLink + from=share），
			 * 这样详情页的"归属人/是否本人商品/分享店铺"判断口径不会因为换了列表而漂移。
			 * mediaIndex 固定 0：图搜结果默认看首图。
			 */
			openProductDetail(item) {
				const productId = item && item.id !== undefined && item.id !== null ? String(item.id) : '';
				if (!productId) return;
				const ownerUserId = this.getItemOwnerId(item);
				uni.navigateTo({
					url: buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
						id: productId,
						userId: ownerUserId,
						shopUserId: ownerUserId,
						from: 'share',
						mediaIndex: 0
					})
				});
			},

			/* ========================= 筛选 ========================= */

			/** 打开筛选弹窗（日期 / 来源）；确认后按新条件重新搜一次 */
			openFilterDialog() {
				if (!this.$refs.searchProductDialog || !this.$refs.searchProductDialog.open) return;
				this.$refs.searchProductDialog.open({ ...this.searchForm }).then((form) => {
					this.searchForm = {
						startTime: form.startTime || '',
						endTime: form.endTime || '',
						sourceList: Array.isArray(form.sourceList) ? form.sourceList : [],
						sourceUserId: Array.isArray(form.sourceUserId) ? form.sourceUserId : [],
						// 本页不提供标签筛选：一律清空，保证"界面不显示 = 参数不生效"
						categoryList: []
					};
					// 没选过图（空态）时只记条件，等选图时带上
					if (!this.currentFilePath) return;
					this.runSearch(this.currentFilePath, { compressed: true, addToHistory: false });
				});
			},

			/* ========================= 账号 / 权益 ========================= */

			/** 登录校验：未登录提示并跳登录页 */
			ensureLoggedIn() {
				const token = uni.getStorageSync('token');
				if (token) return true;
				uni.showToast({ title: this.uiText.loginRequired, icon: 'none' });
				setTimeout(() => {
					uni.navigateTo({ url: '/subpages/login/login' });
				}, 300);
				return false;
			},

			/**
			 * 搜图 VIP 权益校验。
			 *
			 * 与首页 / 老搜索页同一套口径：按权益名「以图搜图」检查，并加 1.5s 超时兜底，
			 * 保证接口慢或异常时也不会把用户卡在"点了没反应"。
			 */
			async ensureImageSearchVip() {
				try {
					const vipRelease = this.$refs.vip_release;
					if (!vipRelease || typeof vipRelease.getconfig !== 'function') return true;
					const timeoutPromise = new Promise((resolve) => {
						setTimeout(() => resolve(true), 1500);
					});
					return !!(await Promise.race([Promise.resolve(vipRelease.getconfig(IMAGE_SEARCH_BENEFIT_NAME)), timeoutPromise]));
				} catch (error) {
					console.warn('[image-search-page] vip check failed, continue search', error);
					return true;
				}
			},

			/* ========================= 历史写入 ========================= */

			/**
			 * 把本次搜图用的图片写进历史（按账号隔离，最多 20 条），并刷新图片条。
			 * 写失败（未登录 / storage 满）不影响结果展示，只打日志。
			 */
			pushHistoryFile(filePath, entry) {
				const localPath = String(filePath || '').trim();
				// 先乐观写入"本次运行内搜过的图"：用户选完图立刻能在图片条上看到这张，
				// 不依赖 storage 是否写入成功（历史读不回时也不会只剩最新一张）。
				this.addSessionImage({
					id: 'session-' + Date.now() + '-' + Math.random().toString(36).slice(2, 8),
					filePath: localPath,
					mediaType: 'image',
					createdAt: Date.now()
				});
				recordImageSearchHistory({ filePath, mediaType: 'image', entry: entry || 'image-search-page' })
					.then((result) => {
						if (result && result.ok && Array.isArray(result.items)) {
							this.historyList = result.items;
							// 新拍的这张图要立刻在图片条上高亮：否则用户拍完看到的是"没有任何一张被选中"，
							// 会误以为自己拍的图没进结果页
							if (result.record && result.record.id) this.activeHistoryId = result.record.id;
							// 记住持久化路径：图片条判重/高亮要用它和当前临时路径对齐，
							// 否则同一张图会同时以"临时路径 + 持久化路径"出现两条。
							if (result.record && result.record.filePath) {
								this.currentRecordPath = String(result.record.filePath);
							}
							// 记录成功后路径会从临时路径变成持久路径：把会话里那条临时条目替换掉，
							// 否则同一张图会出现两个缩略图（临时路径 + 持久路径各一条）。
							if (result.record) this.replaceSessionImage(localPath, result.record);
						}
					})
					.catch((error) => {
						console.warn('[image-search-page] record history failed', error);
					});
			},

			/**
			 * 把一条记录并入"本次运行内搜过的图"。
			 *
			 * 2026-11-02（甲方要求：选择图片后不要把已选图片移到第一位）：
			 * 已有同一张图 → 原地替换（位置不变）；没有 → 追加到末尾。
			 */
			addSessionImage(record) {
				if (!record || !String(record.filePath || '').trim()) return;
				const path = String(record.filePath).trim();
				const list = (this.sessionHistory || []).slice();
				const index = list.findIndex((item) => String(item.filePath || '') === path);
				if (index >= 0) {
					list.splice(index, 1, { ...record, filePath: path });
				} else {
					list.push({ ...record, filePath: path });
				}
				this.sessionHistory = list.slice(0, 20);
			},

			/**
			 * 用持久化后的记录替换会话里那条临时路径的记录。
			 * 替换后如果与既有条目路径重复，保留新记录并去掉重复项。
			 */
			replaceSessionImage(localPath, record) {
				const from = String(localPath || '').trim();
				const target = record && String(record.filePath || '').trim();
				if (!from || !target) return;
				const list = [];
				(this.sessionHistory || []).forEach((item) => {
					const path = String(item.filePath || '').trim();
					if (path === from) {
						list.push(record);
						return;
					}
					if (path === target) return; // 已有同路径条目，交给后面的 record 去重
					list.push(item);
				});
				// 再按路径去重一次（替换后可能与原条目位置重复）
				const seen = {};
				const deduped = [];
				list.forEach((item) => {
					const path = String(item.filePath || '').trim();
					if (!path || seen[path]) return;
					seen[path] = true;
					deduped.push(item);
				});
				this.sessionHistory = deduped.slice(0, 20);
			}
		}
	};
</script>

<style lang="scss" scoped>
	.isp {
		/*
			2026-11-02（甲方要求：只让「筛选栏以下」滚动）：
			整页改成"定高 + flex 纵向布局"——导航栏/图片条/筛选栏都是固定高度的 flex 项，
			只有最后的商品列表 scroll-view 拿 flex:1 去吃剩余高度，页面本身不再滚动。
			overflow:hidden 防止定高容器里因为内容溢出产生第二层滚动条。
		*/
		height: 100vh;
		display: flex;
		flex-direction: column;
		overflow: hidden;
		background: #f6f7f9;
	}

	/* ---------- 自定义导航栏 ---------- */
	.isp__header {
		// 不再 fixed：现在由父级 flex 列布局定位，避免再叠加"固定头 + 占位块"那套补偿逻辑
		flex: none;
		background: #ffffff;
	}

	.isp__header-bar {
		height: 44px;
		display: flex;
		align-items: center;
		// 结构：左「×」+ 居中标题 + 等宽占位块（左右对称，标题才会真正居中）
		padding: 0 16rpx;
	}

	.isp__close {
		// 触控热区 56rpx（≥28px），比图标本身大，点偏一点也能关掉
		width: 56rpx;
		height: 56rpx;
		// flex:0 0 56rpx：既不被压缩也不参与放大，左右两侧宽度才能严格对称
		flex: 0 0 56rpx;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.isp__close-icon {
		font-size: 46rpx;
		line-height: 46rpx;
		// 2026-11-02 甲方要求：关闭按钮做成灰色，弱化它、突出标题与内容
		color: #999999;
	}

	.isp__title {
		// 标题占据中间的剩余宽度并居中（甲方要求：标题在顶部居中）
		flex: 1;
		text-align: center;
		font-size: 30rpx;
		color: #333333;
		font-weight: 600;
	}

	/* 与左侧「×」完全等宽的占位块，保证标题在整条导航栏的正中（而不是偏左） */
	.isp__header-ghost {
		width: 56rpx;
		flex: 0 0 56rpx;
	}

	.isp__scroll {
		// 只剩这一块滚动：吃掉导航栏/图片条/筛选栏之外的全部高度
		flex: 1;
		min-height: 0;
		width: 100%;
	}

	.isp__strip {
		/*
			2026-11-02 甲方要求：历史图片条单独占一行放在标题下方（横向可滑动）。
			背景与筛选栏一致用白色，底部一条细分隔与下方筛选栏区分；
			内边距与网格左右边距（16rpx）对齐，缩略图不会贴着屏幕边缘。
			min-height 与内容高度对齐（96rpx 缩略图 + 上下 12rpx 内边距 = 120rpx）：
			scroll-view 在部分机型上会出现"没有内容就没有高度"的塌陷，
			写死最小高度可以保证这一行始终可见、不会被下面的筛选栏顶掉。
		*/
		background: #ffffff;
		padding: 12rpx 16rpx;
		border-bottom: 1rpx solid #f0f0f0;
		min-height: 120rpx;
		box-sizing: content-box;
		// flex 项：不参与伸缩，高度由内容（96rpx 缩略图 + 上下内边距）决定
		flex: none;
		// 用普通块级布局而不是 flex：自定义组件的宿主节点在 flex 里会按内容收缩，
		// 宽度一塌缩就只剩一张缩略图可见（后面的图被挤到滚动区外，
		// 表现就是"搜第二张时第一张被覆盖掉了"）。块级布局下宿主撑满整行。
		display: block;
		width: 100%;
	}

	/* 图片条组件宿主节点：显式撑满整行，保证缩略图横向排开而不是挤在一格宽里 */
	.isp__strip-inner {
		display: block;
		width: 100%;
	}

	/* ---------- 筛选栏（截图：四个等宽项，选中项红色加粗） ---------- */
	.isp__filters {
		display: flex;
		align-items: center;
		height: 84rpx;
		// 固定高度、不参与伸缩：滚动只发生在它下面的商品列表里
		flex: none;
		background: #ffffff;
		// 与下方两列网格留一点缝，避免白色连成一片看不出分界
		border-bottom: 1rpx solid #f0f0f0;
	}

	.isp__filter {
		// 四项等宽均分（截图里就是这样排的），比固定 margin 更适应不同屏宽
		flex: 1;
		display: flex;
		align-items: center;
		justify-content: center;

		&--active {
			.isp__filter-text {
				color: #e02e24;
				font-weight: 600;
			}
		}
	}

	.isp__filter-text {
		font-size: 27rpx;
		color: #333333;
	}

	.isp__filter-arrows {
		display: flex;
		flex-direction: column;
		margin-left: 4rpx;
	}

	.isp__filter-icon {
		/*
			2026-11-02：漏斗图标改为内联 SVG（base64 data URI），这样才能按状态换色。
			原来用的是固定的灰色 filter.png，<image> 没法改颜色，只能整体换图。
			形状与原图一致（上宽下窄的漏斗 + 短柄）；默认灰色 #b7bfcc。
			用 base64 而不是裸 utf8 编码：小程序各基础库对后者支持不一致，base64 最稳。
		*/
		width: 26rpx;
		height: 26rpx;
		margin-left: 4rpx;
		background-repeat: no-repeat;
		background-position: center;
		background-size: contain;
		background-image: url("data:image/svg+xml;base64,PHN2ZyB4bWxucz0naHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmcnIHZpZXdCb3g9JzAgMCAyNCAyNCcgZmlsbD0nbm9uZScgc3Ryb2tlPScjYjdiZmNjJyBzdHJva2Utd2lkdGg9JzInIHN0cm9rZS1saW5lY2FwPSdyb3VuZCcgc3Ryb2tlLWxpbmVqb2luPSdyb3VuZCc+PHBhdGggZD0nTTMgNWgxOGwtNyA4djZsLTQtMnYtNHonLz48L3N2Zz4=");
	}

	/* 有筛选条件时：漏斗变绿色（甲方要求），颜色用微信绿 #07c160，与"已生效"语义一致 */
	.isp__filter--filtered .isp__filter-icon {
		background-image: url("data:image/svg+xml;base64,PHN2ZyB4bWxucz0naHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmcnIHZpZXdCb3g9JzAgMCAyNCAyNCcgZmlsbD0nbm9uZScgc3Ryb2tlPScjMDdjMTYwJyBzdHJva2Utd2lkdGg9JzInIHN0cm9rZS1saW5lY2FwPSdyb3VuZCcgc3Ryb2tlLWxpbmVqb2luPSdyb3VuZCc+PHBhdGggZD0nTTMgNWgxOGwtNyA4djZsLTQtMnYtNHonLz48L3N2Zz4=");
	}

	/* ---------- 两列商品网格 ---------- */
	.isp__grid {
		display: flex;
		flex-wrap: wrap;
		// 左右 16rpx 与卡片间距一致，边缘不会出现"贴边"的观感
		padding: 16rpx 16rpx 8rpx;
	}

	.isp__card {
		// 两列：整行宽度减去中间 16rpx 间距后对半分
		width: calc((100% - 16rpx) / 2);
		margin: 0 16rpx 16rpx 0;
		background: #ffffff;
		border-radius: 12rpx;
		overflow: hidden;
		// 用卡片自身做圆角裁剪，封面图不需要再单独设圆角
		box-sizing: border-box;

		// 每行第 2 个卡片去掉右间距，保证两列对齐且右侧不贴边
		&:nth-child(2n) {
			margin-right: 0;
		}
	}

	.isp__card-cover {
		position: relative;
		width: 100%;
		// padding-top:100% 撑出 1:1 正方形：不同屏宽下都保持方形，不用写死高度
		padding-top: 100%;
		background: #f2f4f7;
	}

	.isp__card-img {
		position: absolute;
		left: 0;
		top: 0;
		width: 100%;
		height: 100%;
		display: block;
	}

	/* 图片左上角红色分类角标（截图同位置），最多两个，超出由 JS 截断 */
	.isp__card-tags {
		position: absolute;
		left: 0;
		top: 0;
		display: flex;
		flex-wrap: wrap;
		max-width: 100%;
	}

	.isp__card-tag {
		max-width: 160rpx;
		padding: 3rpx 8rpx;
		font-size: 18rpx;
		line-height: 1.4;
		color: #ffffff;
		background: #e02e24;
		// 左下角留圆角，和图片左上角贴合时更自然
		border-radius: 0 0 8rpx 0;
		overflow: hidden;
		white-space: nowrap;
		text-overflow: ellipsis;
	}

	.isp__card-body {
		padding: 12rpx 12rpx 14rpx;
	}

	.isp__card-title {
		// 两行截断：先 -webkit-box，微信/App 两端都支持
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 2;
		overflow: hidden;
		font-size: 26rpx;
		line-height: 1.4;
		color: #333333;
		// 固定两行高度：标题一行/两行的卡片价格行不会上下错位，网格看起来才整齐
		height: 2.8em;
	}

	.isp__card-price {
		display: flex;
		align-items: baseline;
		margin-top: 10rpx;
	}

	.isp__card-price-symbol {
		font-size: 22rpx;
		color: #e02e24;
	}

	.isp__card-price-value {
		font-size: 34rpx;
		font-weight: bold;
		color: #e02e24;
		// 价格过长（多档位价）时截断，不撑破卡片
		overflow: hidden;
		white-space: nowrap;
		text-overflow: ellipsis;
	}

	.isp__card-shop {
		margin-top: 8rpx;
		display: flex;
		align-items: center;
	}

	.isp__card-shop-name {
		flex: 1;
		min-width: 0;
		font-size: 20rpx;
		color: #999999;
		overflow: hidden;
		white-space: nowrap;
		text-overflow: ellipsis;
	}

	.isp__state {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		padding: 160rpx 48rpx;
	}

	.isp__state-text {
		margin-top: 24rpx;
		font-size: 26rpx;
		color: #8a94a6;
	}

	.isp__state--empty {
		padding-top: 200rpx;
	}

	.isp__state-title {
		font-size: 30rpx;
		color: #353c48;
	}

	.isp__state-tip {
		margin-top: 16rpx;
		font-size: 24rpx;
		color: #9aa4b5;
	}

	.isp__state-btn {
		margin-top: 40rpx;
		height: 72rpx;
		padding: 0 48rpx;
		border-radius: 36rpx;
		// 跟随本页新的主色（拼多多红），与筛选选中态、价格色统一
		border: 1rpx solid #e02e24;
		color: #e02e24;
		font-size: 26rpx;
		display: flex;
		align-items: center;
		justify-content: center;
	}
</style>
