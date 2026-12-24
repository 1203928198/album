<template>
	<view class="search-page search-surface" :class="searchSurfaceClass">
		<view class="search-toolbar search-surface__bar">
			<view class="search-box">
				<u-icon name="search" size="30" color="#8a8a8a"></u-icon>
				<input
					v-model="keyword"
					class="search-input"
					:placeholder="uiText.placeholder"
					confirm-type="search"
					@confirm="handleSearch"
				/>
				<u-icon
					v-if="keyword"
					name="close-circle-fill"
					size="28"
					color="#b7bfcc"
					@click="clearKeyword"
				></u-icon>
				<!-- 修复甲方反馈「内部搜图按钮点不动」：这两个图标原先只有 88rpx×26rpx / 30rpx×30rpx，
				     真机上热区过小、经常点不中。这里各包一层 76rpx 高的热区（视觉尺寸不变，仅扩大可点区域），
				     与 searchPage.vue 的 .search-icon-hit 口径一致。 -->
				<view class="search-icon-hit" @tap.stop="openImageSearchOptions">
					<image
						src="https://qaw.wwyxc.xyz/api/files/images/public/pzzt.png"
						mode="aspectFit"
						class="search-icon search-icon--album"
					></image>
				</view>
				<view class="search-icon-hit" @tap.stop="openImageSearchOptions">
					<image
						src="https://qaw.wwyxc.xyz/api/files/images/public/camera2.png"
						mode="aspectFit"
						class="search-icon search-icon--camera"
					></image>
				</view>
			</view>
			<view class="search-action" @click="handleSearch">{{ uiText.search }}</view>
		</view>

		<view class="search-entry-card">
		<view class="friend-search-tabs">
			<text @tap="openSearchEntry('friends')">好友</text>
			<text @tap="openSearchEntry('customers')">客户</text>
			<text @tap="openSearchEntry('orders')">订单</text>
		</view>
		<!-- 需求9（口径纠正）：搜图没结果/失败时**不跳结果页**，就在搜图中心给提示。
		     点「关闭」或重新选图即清除，10s 后自动消失；配色沿用 .image-search-notice 既有视觉。 -->
		<view v-if="imageSearchTip" class="image-search-tip">
			<text class="image-search-tip__text">{{ imageSearchTip }}</text>
			<text class="image-search-tip__close" @click="clearImageSearchTip">关闭</text>
		</view>

		<!-- 甲方需求（一-1-4）：上一页把来源/标签筛选带进来时明确告知，避免用户以为条件没生效 -->
		<view v-if="carriedFilterTip" class="carried-filter-tip">
			<text class="carried-filter-tip__text">{{ carriedFilterTip }}</text>
		</view>

		<view class="search-card">
			<view class="section-header">
				<text class="section-title">{{ uiText.historyTitle }}</text>
				<text v-if="historyList.length" class="section-action" @click="clearHistory">{{ uiText.clearAll }}</text>
			</view>
			<view v-if="historyList.length" class="history-list">
				<view
					v-for="(item, index) in historyList"
					:key="index"
					class="history-chip"
					@click="handleHistoryClick(index)"
				>
					<u-icon name="clock" size="22" color="#8d97a8"></u-icon>
					<text class="history-text">{{ item }}</text>
					<view class="history-remove" @tap.stop="removeHistoryItem(index)">
						<u-icon name="close" size="20" color="#9ca6b7"></u-icon>
					</view>
				</view>
			</view>
			<view v-else class="section-empty">{{ uiText.noHistory }}</view>
		</view>

		</view>

		<!-- <view class="search-card">
			<view class="section-header">
				<text class="section-title">{{ uiText.typeTitle }}</text>
				<text class="section-desc">{{ uiText.typeDesc }}</text>
			</view>
			<view v-if="categoryList.length" class="type-list">
				<view
					v-for="(item, index) in categoryList"
					:key="index"
					class="type-chip"
					:class="{ 'type-chip--active': selectedCategoryId === getCategoryId(item) }"
					@click="handleTypeSearch(index)"
				>
					<text class="type-chip-text">{{ getCategoryName(item) }}</text>
					<u-icon
						v-if="selectedCategoryId === getCategoryId(item)"
						name="checkbox-mark"
						size="20"
						color="#3576f5"
					></u-icon>
					<view v-else class="type-chip-checkbox-empty"></view>
				</view>
			</view>
			<view v-else class="section-empty">{{ uiText.noType }}</view>
		</view> -->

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
import baseURL from '@/utils/BaseUrl';
import { syncSearchHistory } from './searchHistory.js';
import { buildImageSearchCacheCandidates } from '@/utils/imageSearchMulti.js';
import imageSearchMulti from '@/mixins/imageSearchMulti.js';
// 搜图「上传来源」弹窗：平台差异（小程序原生弹窗 / 苹果端共用组件）收敛在这个 mixin 里
import imageSearchSourceSheet from '@/mixins/imageSearchSourceSheet.js';
import { getSearchSurfaceClass, readSearchSurfaceStyle } from '@/utils/searchSurfaceStyle.js';
import {
	IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
	IMAGE_SEARCH_BENEFIT_NAME,
	IMAGE_SEARCH_NO_RESULT_TIP,
	IMAGE_SEARCH_REQUEST_TIMEOUT,
	buildImageSearchFormData,
	toImageSearchFilterCsv,
	clearImageSearchResult,
	clearImageSearchTip as clearPageImageSearchTip,
	createImageSearchTrace,
	navigateToImageSearchResult,
	normalizeImageSearchResponse,
	showImageSearchTip as showPageImageSearchTip,
	uploadImageSearchWithRetry,
	writeImageSearchResult
} from '@/utils/imageSearch.js';
import VipRelease from '@/components/Vip/release';

const SEARCH_HISTORY_STORAGE_KEY = '__search_page_history__';

export default {
	mixins: [imageSearchMulti, imageSearchSourceSheet],
	components: {
		VipRelease
	},
	data() {
		return {
			// 搜索界面复用的「动态界面」表面：动态风格(style2) / 经典风格(style1，读不到时兜底)
			searchSurfaceStyle: readSearchSurfaceStyle(),
			uiText: {
				placeholder: '\u6807\u9898/\u7b80\u79f0/\u641c\u7d22\u7801/\u8d27\u53f7',
				search: '\u641c\u7d22',
				historyTitle: '\u641c\u7d22\u5386\u53f2',
				clearAll: '\u6e05\u7a7a',
				noHistory: '\u6682\u65e0\u5386\u53f2\u8bb0\u5f55',
				typeTitle: '\u6309\u7c7b\u578b\u641c\u7d22',
				typeDesc: '\u70b9\u51fb\u540e\u76f4\u63a5\u8fdb\u5165\u7ed3\u679c\u9875',
				noType: '\u6682\u65e0\u7c7b\u578b',
				loginRequired: '\u8bf7\u5148\u767b\u5f55',
				selectImageFailed: '\u9009\u62e9\u56fe\u7247\u5931\u8d25',
				selectFileFailed: '\u9009\u62e9\u6587\u4ef6\u5931\u8d25',
				uploadFailed: '\u56fe\u7247\u4e0a\u4f20\u5931\u8d25\uff0c\u8bf7\u91cd\u8bd5',
				recognizing: '\u8bc6\u522b\u4e2d...',
				noSimilar: '\u672a\u627e\u5230\u76f8\u4f3c\u5546\u54c1',
				loadTypeFailed: '\u5206\u7c7b\u52a0\u8f7d\u5931\u8d25',
				emptySearch: '\u8bf7\u8f93\u5165\u641c\u7d22\u5185\u5bb9\u6216\u9009\u62e9\u7c7b\u578b'
			},
			keyword: '',
			// 2026-10 新增：从上一页（时间组页/分类页/搜索页等）的搜索框带过来的关键词。
			// 用途：用户点相机图标跳到本页时，搜索框里的内容要一起带过来参与图搜。
			// 与 keyword 分开存，是因为 keyword 是用户在本页输入框里可改的实时值：
			// 图搜请求优先用关键字当前值，用户没在本页输入时才回退到这个入口值。
			entryKeyword: '',
			historyList: [],
			categoryList: [],
			selectedCategoryId: '',
			selectedCategoryName: '',
			// 甲方需求（一-1-4 第③点）：外部页面（如时间组页）带入的筛选条件，逗号串，
			// 仅用于图搜请求，不在本页展示为可编辑项（本页没有筛选弹窗）。
			filterCategoryIds: '',
			filterSourceIds: '',
			// 甲方需求（一-1-4 第③点）：筛选回传桥的 key，原样透传给结果页（本页不写桥）。
			filterKey: '',
			autoImageSearchPending: false,
			// 2026-10 新增：本轮图搜是否发生过"关键词未匹配、服务端回退为纯图搜"。
			// 由 imageSearchUploadPick 的 success 回调置位，跳结果页时随缓存一起传过去。
			// 2026-10-29：本页请求已传 keywordFallback=false（严格按关键词，空则空），
			// 正常情况下该标记恒为 false；保留字段只为继续兼容旧结果缓存。
			imageSearchKeywordIgnored: false,
			imageSearchTrace: null,
			// 需求9（口径纠正）：搜图没结果/失败时留在本页显示提示（可关闭、自动消失、重新选图即清除）
			imageSearchTip: '',
			imageSearchTipTimer: null,
			typeLoaded: false
		};
	},
	onLoad(options) {
		this.autoImageSearchPending = !!(options && String(options.autoImageSearch || '') === '1');
		if (options && options.keyword) {
			this.keyword = this.decodeQueryValue(options.keyword);
			// 2026-10 新增：同时记一份"入口关键词"。
			// 场景：用户从店铺时间组页/分类页的搜索框敲了内容后点相机图标跳过来，
			// 本页输入框会显示这段文字；若用户又手动清空了输入框，图搜请求仍应保留入口值
			// （见 imageSearchKeyword），避免"刚带过来的条件点一下就消失了"。
			this.entryKeyword = this.keyword;
		}
		if (options && options.categoryId) {
			this.selectedCategoryId = this.decodeQueryValue(options.categoryId);
			this.selectedCategoryName = this.decodeQueryValue(options.categoryName || '');
		}
		// 甲方需求（一-1-4）：从已设筛选条件的页面（如店铺时间组页 dateProducts）跳过来
		// 做图搜时，要把已设好的来源/标签条件接进来，并放进图搜请求，避免“设了条件、
		// 一搜图条件就丢了”。这里的值与商品列表接口同一口径（逗号串），由
		// imageSearchBuildFormData 透传给 /product/searchByImage。
		if (options && options.categoryList) {
			this.filterCategoryIds = String(this.decodeQueryValue(options.categoryList) || '');
		}
		if (options && options.sourceList) {
			this.filterSourceIds = String(this.decodeQueryValue(options.sourceList) || '');
		}
		// 甲方需求（一-1-4 第③点）：来源页会带一个 filterKey，用来把“结果页里改过的
		// 筛选条件”回传给来源页。本页不直接写桥，只负责把它透传到结果页 URL。
		if (options && options.filterKey) {
			this.filterKey = String(this.decodeQueryValue(options.filterKey) || '');
		}
	},
	onShow() {
		// 从设置页/相册网址页切回时风格可能已变化，跟随最新生效风格
		this.searchSurfaceStyle = readSearchSurfaceStyle();
		this.loadHistory();
		if (!this.typeLoaded) {
			this.fetchCategoryList();
		}
	},
	onReady() {
		if (!this.autoImageSearchPending) return;
		this.autoImageSearchPending = false;
		this.$nextTick(() => this.openImageSearchOptions());
	},
	computed: {
		/** 当前生效风格对应的表面类名（页面底色 / 卡片间隙 / 工具条底色同源） */
		searchSurfaceClass() {
			return getSearchSurfaceClass(this.searchSurfaceStyle);
		},
		/**
		 * 甲方需求（一-1-4）：从上一页带入的筛选条件的告知文案（只用于展示，不参与请求）。
		 * 展示成「来源 N 个 / 标签 N 个」，不要把 id 串直接给用户看。
		 */
		carriedFilterTip() {
			const parts = [];
			const sourceCount = this.filterSourceIds
				? this.filterSourceIds.split(',').filter(Boolean).length
				: 0;
			const categoryCount = this.filterCategoryIds
				? this.filterCategoryIds.split(',').filter(Boolean).length
				: 0;
			if (sourceCount > 0) parts.push(`来源 ${sourceCount} 个`);
			if (categoryCount > 0) parts.push(`标签 ${categoryCount} 个`);
			return parts.length > 0 ? `已带入筛选：${parts.join(' · ')}（搜图时自动生效）` : '';
		}
	},
	methods: {
		openSearchEntry(kind) {
			if (kind === 'friends') {
				uni.navigateTo({ url: '/subpages/friend/friendList' });
			} else if (kind === 'customers') {
				uni.navigateTo({ url: '/subpages/friend/myCustomerOrFans' });
			} else if (kind === 'orders') {
				uni.navigateTo({ url: '/subpages/order/order?index=0' });
			}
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
        async updateHistory(action, keyword) {
            try { const rows=await syncSearchHistory(this,action,keyword); if(rows) this.historyList=rows; }
            catch(error) { uni.showToast({title:error.message || '历史同步失败，请重试',icon:'none'}); }
        },
        loadHistory() { this.historyList=[]; return this.updateHistory('load'); },
        saveHistory(keyword) { if(String(keyword||'').trim()) return this.updateHistory('save',String(keyword).trim()); },
        removeHistoryItem(index) { return this.updateHistory('remove',this.historyList[index]); },
        clearHistory() { return this.updateHistory('clear'); },
		getCategoryId(item) {
			return String((item && (item.categoryId || item.id || item._id)) || '');
		},
		getCategoryName(item) {
			return String((item && (item.categoryName || item.name || item.title)) || '').trim();
		},
		async fetchCategoryList() {
			try {
				const res = await this.$get('/product/category/level/2', {}, {
					showLoading: false
				});
				if (res && (res.success || res.code === 200)) {
					this.categoryList = Array.isArray(res.data) ? res.data : [];
					this.typeLoaded = true;
					return;
				}
			} catch (error) {
				console.error('[searchCenter] load categories failed', error);
			}
			this.categoryList = [];
			uni.showToast({
				title: this.uiText.loadTypeFailed,
				icon: 'none'
			});
		},
		clearKeyword() {
			this.keyword = '';
		},
		handleHistoryClick(index) {
			const keyword = this.historyList[index];
			this.keyword = String(keyword || '').trim();
			this.handleSearch();
		},
		handleSearch() {
			this.keyword = (this.keyword || '').trim();
			if (!this.keyword && !this.selectedCategoryId) {
				uni.showToast({
					title: this.uiText.emptySearch,
					icon: 'none'
				});
				return;
			}
			this.navigateToResult();
		},
		handleTypeSearch(index) {
			const item = this.categoryList[index];
			this.selectedCategoryId = this.getCategoryId(item);
			this.selectedCategoryName = this.getCategoryName(item);
			this.navigateToResult({
				categoryId: this.selectedCategoryId,
				categoryName: this.selectedCategoryName
			});
		},
		navigateToResult(extra = {}) {
			const keyword = (extra.keyword !== undefined ? extra.keyword : this.keyword || '').trim();
			const categoryId = String(extra.categoryId !== undefined ? extra.categoryId : this.selectedCategoryId || '');
			const categoryName = String(extra.categoryName !== undefined ? extra.categoryName : this.selectedCategoryName || '');

			if (keyword) {
				this.saveHistory(keyword);
			}

			const query = [];
			if (keyword) query.push(`keyword=${encodeURIComponent(keyword)}`);
			if (categoryId) query.push(`categoryId=${encodeURIComponent(categoryId)}`);
			if (categoryName) query.push(`categoryName=${encodeURIComponent(categoryName)}`);
			const url = `/subpages/search/searchPage${query.length ? `?${query.join('&')}` : ''}`;
			uni.navigateTo({ url });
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
			console.log('[image-search] search-center camera tapped');
			if (!this.ensureLoggedIn()) {
				console.warn('[image-search] search-center 未登录：已提示并跳登录页');
				return;
			}

			if (!(await this.ensureImageSearchVip())) {
				console.warn('[image-search] search-center VIP 权益未通过：来源弹窗不弹（已弹 VIP 提示）');
				return;
			}
			console.log('[image-search] search-center vip passed');
			this.imageSearchTrace = createImageSearchTrace('search-center');
			// 统一自定义弹窗（iOS/Android/H5/小程序样式一致）
			this.openNativeImageSourceSheet();
		},
		/**
		 * 搜图 VIP 权益检查（含超时/异常兜底）。
		 *
		 * 修复「搜图按钮点不动」：原来 getconfig 抛异常或长时间 pending 时函数直接
		 * 静默 return，弹窗不弹也没有任何提示。这里与首页搜图入口保持一致，
		 * 接口异常或超过 1.5s 未返回时按放行处理，保证来源弹窗一定会出现。
		 */
		async ensureImageSearchVip() {
			const vipRelease = this.$refs && this.$refs.vip_release;
			if (!vipRelease || typeof vipRelease.getconfig !== 'function') {
				console.warn('[image-search] vip component not ready, allow once');
				return true;
			}
			try {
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
							const channel = navRes && navRes.eventChannel ? navRes.eventChannel : null;
							if (channel && channel.on) {
								channel.on('cameraImage', (filePath) => {
									this.handleCameraImage(filePath);
								});
							}
						} catch (error) {
							console.error('[searchCenter] bind camera channel failed', error);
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
			// 相册 / 微信聊天：一次可选多张（上限9张），每张各自上传搜索、各自失败重试
			this.handleImageSearchMultiSource(key);
		},
		/**
		 * 图片搜索：统一的「选图 → 串行上传 → 跳结果页」入口。
		 * 多选/串行/进度/单张失败隔离都在 mixins/imageSearchMulti.js + utils/imageSearchMulti.js，
		 * 三个入口（搜图中心 / 结果页 / 商品列表）共用同一份实现。
		 */
		imageSearchEntryName() {
			return 'search-center';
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
		/** 搜图中心每轮选择都是一次全新的搜索（结果页从缓存读候选） */
		imageSearchPreparePickSlots() {
			// 2026-10 新增：新一轮选图开始，清掉上一轮的"关键词被忽略"标记，
			// 避免上一轮的结果影响本轮提示（本轮关键词可能完全能匹配）。
			this.imageSearchKeywordIgnored = false;
			this.imageSearchPicks = [];
			this.imageSearchCandidates = [];
			this.imageSearchCandidateFallbackItems = [];
			this.imageSearchCandidateBaseMeta = null;
			this.imageSearchBatchNotice = '';
			this.imageSearchPrimaryPickResult = null;
			// 需求9（口径纠正）：新一轮选图/重试先清掉上一次的提示
			this.clearImageSearchTip();
		},
		imageSearchBuildFormData(pick) {
			return buildImageSearchFormData({
				page: 1,
				size: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
				searchScope: 'dynamic',
				mediaType: (pick && pick.mediaType) || 'image',
				// 图六：图搜结果同样要带排序与筛选
				sortType: this.sortType || 'comprehensive',
				priceAscending: this.priceAscending !== false,
				// 甲方需求（一-1-4）：把外部页面带进来的来源/标签筛选一并送进图搜请求。
				// buildImageSearchFormData 会跳过空串，所以没带筛选时不会多出空参数。
				// 这份 formData 还会写进图搜结果缓存，结果页续页/切图重搜沿用同一份条件。
				categoryList: this.filterCategoryIds || '',
				sourceList: this.filterSourceIds || '',
				// 2026-10 新增：搜索框关键词（甲方要求带搜索框输入内容一起搜图）。
				// 取本页输入框的实时值，为空时回退到入口页带过来的关键词（见 onLoad 的 entryKeyword）；
				// 两者都为空则不带该字段，保持"只按图搜"的原行为。
				keyword: this.imageSearchKeyword(),
				// 【2026-10-29 新增｜严格关键词】关键词没匹配到商品时结果页要空着。
				// 原来后端在"关键词把图搜结果全滤空"时会回退成纯图搜、返回全部相似商品，
				// 结果页只能提示"已展示全部相似商品"；甲方要求改为：没匹配到就显示空列表。
				// 传 false 后后端严格按关键词过滤（空则空），结果页走正常空态。
				// 本页搜完会写缓存并跳结果页，所以口径必须与结果页的 imageSearchBuildFormData 保持一致。
				keywordFallback: false
			});
		},
		/**
		 * 2026-10 新增：本次图搜要带的关键词。
		 * 优先级：本页输入框当前内容 > 入口页带过来的关键词。
		 * 为什么优先输入框：用户在搜图中心可能改了输入框内容再选图，此时应以眼前看到的内容为准，
		 * 而不是入口页传过来的旧值，避免出现"输入框里写着 A，结果却按 B 筛"的错位。
		 * 单测/后续复用时注意：返回值永远是不含首尾空白的字符串，不会返回 undefined。
		 */
		imageSearchKeyword() {
			const current = String(this.keyword || '').trim();
			if (current) return current;
			return String(this.entryKeyword || '').trim();
		},
		imageSearchBeforeBatchStart() {
			clearImageSearchResult();
			this.imageSearchPrimaryPickResult = null;
			this.imageSearchCandidateBaseMeta = {
				page: 1,
				pageSize: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
				total: 0,
				formData: this.imageSearchBuildFormData()
			};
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
					// 2026-10 新增：捕获服务端"关键词软过滤兜底"标记。
					// 带了搜索框关键词但关键词把所有图片召回结果都滤空时，服务端会退回纯图搜并置
					// keywordIgnored=true；这里记下来，写缓存时一起带给结果页（见下方 writeImageSearchResult）。
					const normalized = normalizeImageSearchResponse(uploadFileRes);
					if (normalized && normalized.keywordIgnored) {
						this.imageSearchKeywordIgnored = true;
					}
					callbacks.success(normalized);
				},
				fail: (error) => callbacks.fail(error)
			});
		},
		/** 记下第一张成功结果的 items，作为结果页首屏兜底数据 */
		imageSearchOnPickApplied(pick, candidates, payload) {
			if (this.imageSearchPrimaryPickResult) return;
			this.imageSearchPrimaryPickResult = {
				items: payload.result.items,
				total: payload.result.total,
				filePath: payload.uploadFilePath,
				formData: this.imageSearchBuildFormData(pick)
			};
		},
		/** 选图全部处理完：只有真的有结果才写缓存并跳结果页；空结果/全失败留在本页给提示（需求9） */
		async imageSearchAfterBatchSettled(metrics) {
			if (!metrics || !metrics.total || !this.imageSearchCandidates.length) return;
			const primary = this.imageSearchPrimaryPickResult || {};
			const items = Array.isArray(primary.items) ? primary.items : [];
			// 判定口径与后端一致：聚合 items + 候选自带的 items（candidates 只有元信息，不能当结果用）
			const hasResult = items.length > 0 || (Array.isArray(this.imageSearchCandidates)
				? this.imageSearchCandidates.some((candidate) => candidate && candidate.hasOwnItems === true
					&& Array.isArray(candidate.items) && candidate.items.length)
				: false);
			const failed = Number(metrics.failed) || 0;
			const allFailed = !metrics.succeeded;
			// 需求9（口径纠正）：没有结果就**不跳转**，就在搜图中心显示提示条
			// （也不写一条空缓存让结果页读到空态）
			if (!hasResult) {
				this.showImageSearchTip(allFailed
					? (failed + '张图片搜索失败，请重新选择图片重试')
					: IMAGE_SEARCH_NO_RESULT_TIP);
				return;
			}
			const cacheOk = writeImageSearchResult({
				items,
				filePath: primary.filePath || '',
				page: 1,
				pageSize: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
				total: Number(primary.total) || 0,
				formData: primary.formData || this.imageSearchBuildFormData(),
				// 候选只写元信息（本地图 + pick 元数据）：结果页按每张候选自己的图独立搜索/重试，
				// 避免把「N 张图 × 每页 50 条结果」一次性塞进 storage
				candidates: buildImageSearchCacheCandidates(this.imageSearchCandidates),
				entry: this.imageSearchEntryName(),
				mediaType: 'image',
				sourceMediaType: 'image',
				// 2026-10 新增：把"关键词被兜底忽略"的标记写进缓存，供结果页提示用户。
				// 结果页是另一个页面实例、只能从缓存读到这份结果，标记不进缓存就丢了。
				keywordIgnored: this.imageSearchKeywordIgnored === true
			});
			if (!cacheOk) {
				this.showImageSearchTip('搜索结果缓存失败，请重试');
				return;
			}
			this.clearImageSearchTip();
			const toastTitle = '找到' + items.length + '个相似商品' + (failed ? '，' + failed + '张失败' : '');
			// 2026-10 新增：跳结果页时把本次图搜用的关键词一起带上，让结果页搜索框回显同样的内容。
			// 不带的后果：结果页搜索框是空的，用户会以为"我在搜图中心输入的关键词没带过去"，
			// 而实际上结果列表已经是按关键词筛过的，前后观感不一致。
			// 原逻辑：只按 filterKey 拼 URL，其它情况是固定的 '?imageSearch=1'。
			const resultQuery = ['imageSearch=1'];
			const resultKeyword = this.imageSearchKeyword();
			if (resultKeyword) resultQuery.push(`keyword=${encodeURIComponent(resultKeyword)}`);
			if (this.filterKey) resultQuery.push(`filterKey=${encodeURIComponent(this.filterKey)}`);
			await navigateToImageSearchResult({
				// 甲方需求（一-1-4 第③点）：把 filterKey 带进结果页，结果页改了筛选后按它写桥，
				// 来源页返回时再读回来。没有 filterKey（如首页直接搜图）时 URL 只带关键词。
				url: `/subpages/search/searchPage?${resultQuery.join('&')}`,
				toastTitle,
				toastIcon: 'success',
				// 遮罩已由 mixins/imageSearchMulti.js 在进入本钩子之前收口，这里不再二次关
				finishLoading: null
			});
		},
		/**
		 * 需求9（口径纠正）：把搜图「没结果 / 失败」的提示显示在搜图中心上。
		 * 页面 data 里已声明 imageSearchTip / imageSearchTipTimer（Vue2 响应式要求）。
		 */
		showImageSearchTip(text) {
			return showPageImageSearchTip(this, text);
		},
		/** 需求9：清除搜图中心提示（重新选图、成功跳转、点「关闭」时调用，避免残留） */
		clearImageSearchTip() {
			clearPageImageSearchTip(this);
		},
		handleCameraImage(filePath) {
			// 拍照：一次快门一张 → 追加为一个候选（多张 = 连续拍照逐张加入）
			this.imageSearchSubmitSingleFile(filePath, { source: 'camera' });
		}
	}
};
</script>

<style scoped lang="scss">
.search-entry-card {
	margin-bottom: 24rpx;
	border-radius: 28rpx;
	background: #fff;
	box-shadow: 0 8rpx 24rpx rgba(31, 45, 61, 0.06);
	overflow: hidden;
}
.friend-search-tabs { display:flex;gap:36rpx;padding:24rpx 30rpx;background:#fff;font-size:28rpx;color:#8993a2;border-bottom:1rpx solid #f1f3f6; }
.friend-search-tabs text { padding:8rpx 0; }
// 复用「动态界面」表面：底色/间隙/分隔线同源（style/search-surface.scss）
@import '@/style/search-surface.scss';
.search-page {
	min-height: 100vh;
	padding: 20rpx;
	box-sizing: border-box;
}

.search-toolbar {
	position: sticky;
	top: 0;
	z-index: 20;
	display: flex;
	align-items: center;
	gap: 16rpx;
	padding: 8rpx 0 24rpx;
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
	min-width: 0;
	font-size: 28rpx;
	color: #1f2d3d;
}

.search-icon {
	flex-shrink: 0;
}

/* 扩大相册/相机图标的可点区域（视觉尺寸不变），修复"内部搜图按钮点不动"。
   图五加固：纵向用 padding 把真实热区撑到 88rpx（44px 触控下限），负 margin 抵消，
   布局高度仍是 76rpx；z-index 抬高，避免被同层的原生 input 抢走点击。 */
.search-icon-hit {
	display: flex;
	align-items: center;
	justify-content: center;
	flex-shrink: 0;
	position: relative;
	z-index: 2;
	height: 76rpx;
	padding: 6rpx 12rpx;
	margin-top: -6rpx;
	margin-bottom: -6rpx;
	/* P0 回归还原（同 pages/index/index.vue）：本热区盒没有固定宽度，原先只加了左右 padding
	   而没有负 margin，导致两个图标合计多占 48rpx、在搜索框内被整体挤左。
	   这里用等量负 margin 抵消左右 padding，布局宽度回到图标原始宽度（88/30rpx），
	   热区尺寸（112/54 × 88rpx）完全不变。 */
	margin-left: -12rpx;
	margin-right: -12rpx;
	box-sizing: content-box;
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

.search-card {
	margin-bottom: 24rpx;
	padding: 26rpx 24rpx;
	border-radius: 28rpx;
	background: #ffffff;
	box-shadow: 0 8rpx 24rpx rgba(31, 45, 61, 0.06);
}

.search-entry-card > .search-card {
	margin-bottom: 0;
	border-radius: 0;
	box-shadow: none;
}

.section-header {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 16rpx;
	margin-bottom: 20rpx;
}

.section-title {
	font-size: 30rpx;
	font-weight: 600;
	color: #223049;
}

.section-action,
.section-desc {
	font-size: 24rpx;
	color: #8d97a8;
}

.history-list,
.type-list {
	display: flex;
	flex-wrap: wrap;
	gap: 16rpx;
}

.history-chip,
.type-chip {
	display: inline-flex;
	align-items: center;
	gap: 10rpx;
	max-width: 100%;
	padding: 16rpx 22rpx;
	border-radius: 999rpx;
	background: #f4f7fc;
	color: #455269;
}

.history-remove {
	display: flex;
	align-items: center;
	justify-content: center;
	flex-shrink: 0;
	padding: 12rpx;
	margin: -12rpx;
}

.history-text,
.type-chip-text {
	max-width: 360rpx;
	font-size: 26rpx;
	overflow: hidden;
	white-space: nowrap;
	text-overflow: ellipsis;
}

.type-chip {
	border: 2rpx solid transparent;
	background: linear-gradient(180deg, #f8fbff 0%, #eef4ff 100%);
}

.type-chip--active {
	border-color: rgba(55, 121, 244, 0.28);
	background: rgba(55, 121, 244, 0.08);
	color: #2462d8;
}

.type-chip-checkbox-empty {
	width: 20rpx;
	height: 20rpx;
	border: 2rpx solid #c5cfdd;
	border-radius: 50%;
	box-sizing: border-box;
}

.section-empty {
	padding: 12rpx 0 6rpx;
	font-size: 26rpx;
	color: #9aa5b5;
}

/* 需求9（口径纠正）：搜图没结果/失败时留在本页的提示条。
   配色沿用商品列表 .image-search-notice 的既有视觉（同一底色/圆角/字号），不引入第三套配色；
   页面本身已有 20rpx 内边距，这里只补下间距。 */
.image-search-tip {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 16rpx;
	margin: 0 0 16rpx;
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

/**
 * 甲方需求（一-1-4）：上一页把筛选条件带进来时的告知条。
 * 与 .image-search-tip 同色系，但信息密度更低（一行文字），避免两种提示抢视觉。
 */
.carried-filter-tip {
	margin: 0 0 16rpx;
	padding: 14rpx 20rpx;
	border-radius: 16rpx;
	background: rgba(53, 118, 245, 0.06);
}

.carried-filter-tip__text {
	font-size: 24rpx;
	color: #3576f5;
}
</style>
