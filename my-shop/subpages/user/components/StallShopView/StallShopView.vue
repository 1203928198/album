<template>
	<view class="stall-shop" :class="{ 'stall-shop--wide': isWide }">
		<!-- ========== 顶部：搜索（名称 / 货号）+ 共N条 + 每行数量 ========== -->
		<view class="stall-searchbar">
			<view class="stall-search">
				<u-icon name="search" size="28" color="#9aa3b2"></u-icon>
				<input class="stall-search-input" v-model="stallKeyword" placeholder="搜商品名称 / 货号" placeholder-style="color:#a6aeb9;"
					confirm-type="search" confirm-hold @confirm="onConfirmSearch" />
				<view v-if="stallKeyword" class="stall-search-clear" @tap.stop="onClearSearch">
					<u-icon name="close-circle-fill" size="28" color="#c6ccd6"></u-icon>
				</view>
			</view>
			<view class="stall-tools">
				<!-- 自适应：计数占满剩余宽度并可省略，右边「N 列/行」密度控件 flex:none 恒定不被挤出 -->
				<view class="stall-count">
					<text class="stall-count-num">共 {{ displayTotal }} 条</text>
					<text v-if="clientFilterOn" class="stall-count-tip">（当前列表范围内）</text>
				</view>
				<!-- 每行数量（密度）：1~12，改变只重排不重新请求 -->
				<view class="stall-density">
					<view class="stall-density-btn" :class="{ 'is-disabled': columns <= minColumns }"
						@tap.stop="changeColumns(-1)">－</view>
					<text class="stall-density-text">{{ columns }} 列/行</text>
					<view class="stall-density-btn" :class="{ 'is-disabled': columns >= maxColumns }"
						@tap.stop="changeColumns(1)">＋</view>
				</view>
			</view>
		</view>

		<!-- ========== 分类横向快捷条（店内分类） ==========
		     自适应重排：整条仍是横向滚动条（分类可能上百个），但每个胶囊有宽度上限，
		     「全部」/短类目保持原样、不被压扁；超长类目名在胶囊内省略号截断，
		     不再让单个胶囊宽到 600+px 把整条工具栏撑爆（甲方图二）。 -->
		<scroll-view v-if="categoryChips.length" scroll-x class="stall-chips-scroll" :show-scrollbar="false">
			<view class="stall-chips">
				<view class="stall-chip" :class="{ active: !activeCategory }" @tap="chooseCategory(null)">
					<text class="stall-pill-text">全部</text>
				</view>
				<view v-for="(cat, ci) in categoryChips" :key="ci" class="stall-chip"
					:class="{ active: activeCategory && String(activeCategory.id) === String(cat.id) }"
					@tap="chooseCategory(cat)">
					<text class="stall-pill-text">{{ cat.categoryName || cat.name || '分类' }}</text>
				</view>
			</view>
		</scroll-view>

		<!-- ========== 排序 / 筛选条 ========== -->
		<view class="stall-filter-row">
			<view class="stall-filter-item" :class="{ active: sortType === 'time' }" @tap="chooseSort('time')">
				<text class="stall-filter-text">近上新</text>
			</view>
			<view class="stall-filter-item" :class="{ active: isLowPriceSort }" @tap="choosePriceSort">
				<text class="stall-filter-text">低价</text>
				<u-icon :name="isLowPriceSort ? 'arrow-down' : 'arrow-down'" size="22"
					:color="isLowPriceSort ? '#0272E3' : '#616161'"></u-icon>
			</view>
			<view class="stall-filter-item" :class="{ active: !!sizeFilter }" @tap="toggleSizePanel">
				<text class="stall-filter-text">尺码{{ sizeFilter ? ':' + sizeFilter : '' }}</text>
				<u-icon :name="sizePanelOpen ? 'arrow-up' : 'arrow-down'" size="22"
					:color="sizeFilter ? '#0272E3' : '#616161'"></u-icon>
			</view>
			<view class="stall-filter-item" :class="{ active: inStockOnly }" @tap="toggleStock">
				<text class="stall-filter-text">库存</text>
				<u-icon name="checkmark-circle-fill" size="22" :color="inStockOnly ? '#0272E3' : '#c6ccd6'"></u-icon>
			</view>
			<view class="stall-filter-item" @tap="remindArrival">
				<text class="stall-filter-text">到货提醒</text>
			</view>
		</view>

		<!-- 尺码选择面板 -->
		<view v-if="sizePanelOpen" class="stall-size-panel">
			<scroll-view scroll-x class="stall-size-scroll" :show-scrollbar="false">
				<view class="stall-size-row">
					<view class="stall-size-chip" :class="{ active: !sizeFilter }" @tap="chooseSize('')">不限</view>
					<view v-for="(sz, si) in allSizes" :key="si" class="stall-size-chip"
						:class="{ active: sizeFilter === sz }" @tap="chooseSize(sz)">{{ sz }}</view>
				</view>
			</scroll-view>
		</view>

		<!-- 尺码/有货等为“当前已加载列表”内的本地筛选说明 -->
		<view v-if="clientFilterOn" class="stall-filter-tip">
			<text>当前按“{{ clientFilterText }}”过滤已加载的 {{ products.length }} 条，滚动加载更多后可继续筛</text>
			<text class="stall-filter-reset" @tap="resetClientFilters">重置</text>
		</view>

		<!-- ========== 品牌栏 + 日期分组网格 ========== -->
		<view class="stall-body">
			<!-- 品牌栏：数据为空时整条不渲染；宽屏为左侧竖列，窄屏为横向滚动 chips -->
			<view v-if="brands.length" class="stall-brandbar">
				<scroll-view v-if="!isWide" scroll-x class="stall-brand-scroll" :show-scrollbar="false">
					<view class="stall-brand-chips">
						<view v-for="(brand, bi) in brands" :key="bi" class="stall-brand-chip"
							:class="{ active: brandKeyword === brand.name }"
							@tap="chooseBrand(brand.name)">
							<text class="stall-pill-text">{{ brand.name }}</text>
						</view>
					</view>
				</scroll-view>
				<view v-else class="stall-brand-list">
					<view v-for="(brand, bi) in brands" :key="bi" class="stall-brand-item"
						:class="{ active: brandKeyword === brand.name }"
						@tap="chooseBrand(brand.name)">{{ brand.name }}</view>
				</view>
			</view>

			<view class="stall-content">
				<!-- 按日期分组：组标题为日期，组内按当前密度网格排布 -->
				<view v-for="group in groupedProducts" :key="group.key" class="stall-group">
					<view class="stall-group-title">{{ group.label }}</view>
					<view class="stall-grid" :style="gridStyle">
						<view v-for="(item, idx) in group.items" :key="rowKey(item) || idx" class="stall-cell"
							@tap="onRowTap(item)" @longpress="onRowLongPress(item)">
							<view class="stall-cell-media">
								<!-- 有可用封面才渲染图片；无图 / 图片加载失败 → 首字母占位块（不再显示像“破损图”的兜底图） -->
								<image v-if="coverSrcOf(item)" class="stall-cell-img" :src="coverSrcOf(item)"
									mode="aspectFill" lazy-load @error="onCoverError(item)" />
								<view v-else class="stall-cell-ph">
									<text class="stall-cell-ph-text">{{ initialOf(item) }}</text>
								</view>
							</view>
							<text class="stall-cell-name">{{ titleOf(item) }}</text>
							<ProductMarketingLabels :activities="marketingActivities" :prices="marketingPrices" :product="item" @select="$emit('marketing-select',$event)" />
							<view class="stall-cell-line">
								<text class="stall-cell-code">{{ codeOf(item) }}</text>
							</view>
							<view class="stall-cell-line">
								<text class="stall-cell-price">¥{{ marketingDisplayPrice(item,priceTextOf(item)) }}</text>
							</view>
							<view class="stall-cell-line">
								<text class="stall-cell-size">{{ sizesText(item) }}</text>
							</view>
						</view>
					</view>
				</view>

				<!-- 加载 / 空 / 没有更多 -->
				<view v-if="loading" class="stall-state-row">
					<u-loading mode="circle" size="30" color="#0272E3"></u-loading>
					<text class="stall-state-text">加载中...</text>
				</view>
				<view v-else-if="initialized && !hasMore && displayProducts.length > 0" class="stall-state-row">
					<text class="stall-state-text">没有更多商品了</text>
				</view>
				<view v-else-if="initialized && displayProducts.length === 0" class="stall-state-row stall-state-row--empty">
					<u-icon name="file-text" size="56" color="#d6d6d6"></u-icon>
					<text class="stall-state-text">{{ emptyText }}</text>
				</view>
				<view v-if="!initialized && !loading" class="stall-state-row stall-state-row--empty">
					<u-icon name="file-text" size="56" color="#d6d6d6"></u-icon>
					<text class="stall-state-text">数据准备中...</text>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
import {marketingPriceText} from "@/utils/marketingShopPrices";
import ProductMarketingLabels from "@/components/Marketing/ProductMarketingLabels.vue";
	import { parseSpec, transformSpecData } from '@/utils/validate.js';
	import { normalizeImageUrl, getListThumbUrl, getVideoPosterUrl, getMediaType, parseMediaList } from '@/utils/imageUrl.js';
	import { hasUsableStock } from '@/utils/productAction.js';
	import { uploadUrl } from '@/utils/BaseUrl';

	/**
	 * 档口批发风格（需求11.1 风格2；需求11.1-28 正式形态：网格 + 品牌侧栏）
	 *
	 * 形态：顶部既有搜索 + 店内分类快捷条 + 排序/筛选 + 共N条/每行数量，
	 * 下面按「日期分组」的网格排布商品；宽屏（≥768px，需求2）左侧再加一条品牌竖列，窄屏为横向 chips。
	 *
	 * 商品数据与现有 Product/ProductList 完全同源（父级 dynamicList）；搜索/排序/分类/品牌筛选
	 * 都只 emit 给父级，由父级带参数重新拉列表（组件内不直接请求商品列表）。
	 * 唯一自己发起的请求是 GET /public/shop/{shopLink}/brands（品牌栏数据），
	 * 非公开接口场景（店主/登录态）直接跳过、不显示品牌栏，不报错。
	 */
	const MIN_COLUMNS = 1;
	const MAX_COLUMNS = 12;
	const DEFAULT_COLUMNS_NARROW = 2;
	/**
	 * 需求2：宽屏布局层断点。
	 * 取 768px —— 与仓库既有 H5 断点习惯一致（subpages/user/components/Product.vue:2061
	 * 的瀑布流栅格同样是 `@media screen and (min-width: 768px)` 起步、1200px 再进一档）。
	 * 改前这里是 900px 且只做 JS 判定：768~899px 的平板 / 窄笔记本窗口仍走手机版 2 列，
	 * 视觉上就是"手机窄屏居中"，不满足"宽屏铺满 + 多列"。
	 */
	const WIDE_MIN_WIDTH = 768;
	/** 宽屏最小列数：手机端存下来的小额列数（如 1~2 列）在宽屏大图墙上过疏，宽屏下限抬到 4 列 */
	const WIDE_MIN_COLUMNS = 4;
	/**
	 * 宽屏默认列数按视口宽度自适应（需求2 的「4~6 列自适应」）：
	 * ≥768px → 4 列，≥1280px → 5 列，≥1600px → 6 列。数组按 minWidth 从大到小排列，命中即取。
	 */
	const WIDE_COLUMNS_STEPS = [
		{ minWidth: 1600, columns: 6 },
		{ minWidth: 1280, columns: 5 },
		{ minWidth: WIDE_MIN_WIDTH, columns: 4 },
	];
	const COLUMNS_STORAGE_KEY = 'stall_shop_columns';
	const UNKNOWN_DATE_LABEL = '未知日期';

	export default {
		name: "StallShopView",
    components: { ProductMarketingLabels },
		props: {
    marketingActivities: { type: Array, default: () => [] },
    marketingPrices: { type: Object, default: () => ({}) },
			products: { type: Array, default: () => [] },
			totalCount: { type: Number, default: 0 },
			loading: { type: Boolean, default: false },
			hasMore: { type: Boolean, default: true },
			initialized: { type: Boolean, default: false },
			categories: { type: Array, default: () => [] },
			isOwner: { type: Boolean, default: false },
			// 需求11.1-28：品牌栏数据来自公开接口 /public/shop/{shopLink}/brands，
			// 因此需要父级告知店铺短链；拿不到短链时不显示品牌栏（不留死 UI、不报错）。
			shopLink: { type: String, default: "" },
		},
		data() {
			return {
				minColumns: MIN_COLUMNS,
				maxColumns: MAX_COLUMNS,
				stallKeyword: "",
				sortType: "time",
				priceAsc: false,
				sizePanelOpen: false,
				sizeFilter: "", // 选中的尺码（本地筛选）
				inStockOnly: false,
				activeCategory: null, // 店内分类（交给父级服务端筛选）
				brands: [], // 品牌栏数据（空数组 = 整条品牌栏不渲染）
				brandKeyword: "", // 当前选中的品牌（交给父级服务端筛选）
				columns: DEFAULT_COLUMNS_NARROW, // 每行数量（1~12）
				isWide: false,
				brandsLoadedFor: "", // 已按哪个 shopLink 拉过品牌栏，避免重复请求
				brokenCovers: {}, // 封面加载失败的商品（key -> true），失败后走首字母占位块
			};
		},
		created() {
			// 需求2：initLayout + 视口监听一起绑（宽度变化时只重算列数/isWide，不重新请求数据）
			this.bindWideViewport();
			this.loadBrands();
		},
		beforeDestroy() {
			this.unbindWideViewport();
		},
		watch: {
			// 分享短链/店铺短链常在首屏之后才就绪，就绪后再拉一次品牌栏
			shopLink() {
				this.loadBrands();
			},
		},
		computed: {
			categoryChips() {
				const list = Array.isArray(this.categories) ? this.categories : [];
				// 只取根分类（parentId 为空/0）作为快捷条，与服务端 categoryList 参数语义一致
				return list.filter((c) => c && (c.parentId == null || Number(c.parentId) === 0));
			},
			isLowPriceSort() {
				return this.sortType === "price" && this.priceAsc;
			},
			clientFilterOn() {
				return !!this.sizeFilter || this.inStockOnly;
			},
			clientFilterText() {
				const parts = [];
				if (this.sizeFilter) parts.push(`尺码 ${this.sizeFilter}`);
				if (this.inStockOnly) parts.push("有货");
				return parts.join("、");
			},
			allSizes() {
				const set = new Set();
				(Array.isArray(this.products) ? this.products : []).forEach((item) => {
					this.colorGroupsOf(item).forEach((grp) => {
						(grp.sizes || []).forEach((s) => {
							const t = String(s.size == null ? "" : s.size).trim();
							if (t) set.add(t);
						});
					});
				});
				return Array.from(set).sort((a, b) => this.sizeWeight(a) - this.sizeWeight(b));
			},
			displayProducts() {
				const list = Array.isArray(this.products) ? this.products : [];
				let out = list;
				if (this.sizeFilter) {
					out = out.filter((item) =>
						this.colorGroupsOf(item).some((grp) =>
							(grp.sizes || []).some((s) => String(s.size) === this.sizeFilter)
						)
					);
				}
				if (this.inStockOnly) {
					out = out.filter((item) => this.hasAnyUsableStock(item));
				}
				return out;
			},
			// 按创建日期分组：日期倒序（新的在前），日期为空/异常的归入「未知日期」并放最后。
			// 组内保持 displayProducts 的现有顺序（即父级/服务端当前排序），不重排。
			groupedProducts() {
				const buckets = new Map();
				const order = [];
				this.displayProducts.forEach((item) => {
					const key = this.dateKeyOf(item);
					if (!buckets.has(key)) {
						buckets.set(key, []);
						order.push(key);
					}
					buckets.get(key).push(item);
				});
				const dated = [];
				let unknown = null;
				order.forEach((key) => {
					const items = buckets.get(key) || [];
					if (!key) {
						unknown = { key: "__unknown__", label: UNKNOWN_DATE_LABEL, items };
						return;
					}
					dated.push({ key, label: key, items });
				});
				dated.sort((a, b) => (a.key === b.key ? 0 : a.key < b.key ? 1 : -1));
				if (unknown) dated.push(unknown);
				return dated;
			},
			// 网格列数：卡片按数量自适应（列宽 = 可用宽 / 列数）
			gridStyle() {
				return { gridTemplateColumns: `repeat(${this.columns}, 1fr)` };
			},
			displayTotal() {
				if (!this.clientFilterOn) return Number(this.totalCount) || this.products.length || 0;
				return this.displayProducts.length;
			},
			emptyText() {
				if (this.stallKeyword) return "没有找到相关商品，换个关键词试试";
				if (this.clientFilterOn) return "没有符合条件的商品";
				return "该店铺暂无商品";
			},
		},
		methods: {
    marketingDisplayPrice(item, original) { return marketingPriceText(item,this.marketingPrices,original); },
			/* ===== 需求11.1-28：布局 / 品牌栏 ===== */
			/* ===== 需求2：宽屏布局层（媒体查询 + 视口监听） ===== */
			// 当前视口宽度：H5 优先 window.innerWidth（能感知桌面浏览器窗口缩放），其它端退回 uni API
			readViewportWidth() {
				try {
					if (typeof window !== 'undefined' && Number(window.innerWidth) > 0) {
						return Number(window.innerWidth);
					}
				} catch (e) { }
				try {
					const info = uni.getSystemInfoSync() || {};
					return Number(info.windowWidth) || 0;
				} catch (e) {
					return 0;
				}
			},
			initLayout() {
				const width = this.readViewportWidth();
				const isWide = width >= WIDE_MIN_WIDTH;
				this.isWide = isWide;
				this.columns = this.resolveColumns(isWide, width);
			},
			// 宽屏默认列数：按视口宽度落到 4/5/6 列（断点口径与样式里的宽屏媒体查询一致）
			resolveWideColumns(width) {
				const w = Number(width) || 0;
				let columns = WIDE_MIN_COLUMNS;
				for (let i = 0; i < WIDE_COLUMNS_STEPS.length; i++) {
					const step = WIDE_COLUMNS_STEPS[i];
					if (w >= step.minWidth) {
						columns = step.columns;
						break;
					}
				}
				return Math.min(MAX_COLUMNS, Math.max(WIDE_MIN_COLUMNS, columns));
			},
			// 每行数量：优先用户上次的选择（uni.setStorageSync 持久化），
			// 没有则窄屏 2 列 / 宽屏按视口宽度自适应 4~6 列。
			resolveColumns(isWide, width) {
				let stored = 0;
				try {
					stored = Number(uni.getStorageSync(COLUMNS_STORAGE_KEY));
				} catch (e) {
					stored = 0;
				}
				const hasStored = Number.isFinite(stored) && stored >= MIN_COLUMNS && stored <= MAX_COLUMNS;
				// 窄屏：完全保持改动前行为
				if (!isWide) {
					return hasStored ? Math.floor(stored) : DEFAULT_COLUMNS_NARROW;
				}
				// 宽屏：没手动调过就按宽度自适应；调过则尊重，但下限抬到 4 列
				if (!hasStored) return this.resolveWideColumns(width);
				return Math.min(MAX_COLUMNS, Math.max(WIDE_MIN_COLUMNS, Math.floor(stored)));
			},
			// 监听视口宽度变化：H5 用 matchMedia（与样式里的 @media 同一判定口径，避免 JS 与 CSS 漂移），
			// 小程序 / 无 matchMedia 时退回 uni.onWindowResize。
			bindWideViewport() {
				this.initLayout();
				try {
					if (typeof window !== 'undefined' && typeof window.matchMedia === 'function') {
						this._wideMql = window.matchMedia(`(min-width: ${WIDE_MIN_WIDTH}px)`);
						this._wideMqlHandler = () => this.initLayout();
						if (typeof this._wideMql.addEventListener === 'function') {
							this._wideMql.addEventListener('change', this._wideMqlHandler);
						} else if (typeof this._wideMql.addListener === 'function') {
							// 旧版 Safari / 部分 webview 只支持已废弃的 addListener
							this._wideMql.addListener(this._wideMqlHandler);
						}
						// 桌面浏览器拖动窗口不一定触发 mql change（如代理窗口），再挂一层 resize 兜底
						if (typeof window.addEventListener === 'function') {
							this._windowResizeHandler = () => this.initLayout();
							window.addEventListener('resize', this._windowResizeHandler);
						}
						return;
					}
				} catch (e) {
					console.warn('[档口风格] matchMedia 不可用，退回 onWindowResize:', e);
				}
				try {
					this._uniResizeHandler = () => this.initLayout();
					uni.onWindowResize(this._uniResizeHandler);
				} catch (e) { }
			},
			unbindWideViewport() {
				try {
					if (this._wideMql && this._wideMqlHandler) {
						if (typeof this._wideMql.removeEventListener === 'function') {
							this._wideMql.removeEventListener('change', this._wideMqlHandler);
						} else if (typeof this._wideMql.removeListener === 'function') {
							this._wideMql.removeListener(this._wideMqlHandler);
						}
					}
					if (this._windowResizeHandler && typeof window !== 'undefined'
						&& typeof window.removeEventListener === 'function') {
						window.removeEventListener('resize', this._windowResizeHandler);
					}
				} catch (e) { }
				try {
					if (this._uniResizeHandler && typeof uni.offWindowResize === 'function') {
						uni.offWindowResize(this._uniResizeHandler);
					}
				} catch (e) { }
				this._wideMql = null;
				this._wideMqlHandler = null;
				this._windowResizeHandler = null;
				this._uniResizeHandler = null;
			},
			changeColumns(delta) {
				const next = Math.min(MAX_COLUMNS, Math.max(MIN_COLUMNS, this.columns + delta));
				if (next === this.columns) return;
				// 只改列数 → 网格即时重排，不重新请求列表
				this.columns = next;
				try {
					uni.setStorageSync(COLUMNS_STORAGE_KEY, next);
				} catch (e) { }
			},
			// 品牌栏数据：GET /public/shop/{shopLink}/brands（公开、免登录；配置为全站配置）。
			// 拿不到店铺短链 → 整条品牌栏不渲染；请求失败/返回非数组 → 同样空数组，绝不报错。
			async loadBrands() {
				const link = String(this.shopLink || "").trim();
				if (!link) {
					this.brands = [];
					this.brandsLoadedFor = "";
					return;
				}
				if (this.brandsLoadedFor === link) return;
				this.brandsLoadedFor = link;
				try {
					const res = await this.$get(
						`/public/shop/${encodeURIComponent(link)}/brands`, {},
						{ showLoading: false, showError: false, resolveOnBusinessError: true }
					);
					const list = res && Array.isArray(res.data) ? res.data : [];
					this.brands = list.filter((brand) => brand && String(brand.name || "").trim());
				} catch (e) {
					console.warn("[档口风格] 加载品牌筛选列表失败，已隐藏品牌栏：", e);
					this.brands = [];
				}
			},
			// 选中品牌 → 通知父级带 brand 重新拉列表（服务端筛选）；再点一次取消
			chooseBrand(name) {
				const next = this.brandKeyword === name ? "" : String(name || "");
				this.brandKeyword = next;
				this.resetClientFilters();
				this.$emit("brand", { brand: next });
			},
			// 日期 key（yyyy-MM-dd）；解析不出来返回 ""（归入「未知日期」）
			dateKeyOf(item) {
				if (!item) return "";
				const candidates = [item.createTime, item.create_time, item.createDate, item.create_date];
				for (let i = 0; i < candidates.length; i++) {
					const key = this.normalizeDateKey(candidates[i]);
					if (key) return key;
				}
				return "";
			},
			normalizeDateKey(raw) {
				if (raw === undefined || raw === null || raw === "") return "";
				if (typeof raw === "number" && Number.isFinite(raw)) {
					const d = new Date(raw);
					return Number.isFinite(d.getTime())
						? `${d.getFullYear()}-${this.pad2(d.getMonth() + 1)}-${this.pad2(d.getDate())}`
						: "";
				}
				const text = String(raw).trim();
				if (!text) return "";
				// 后端 create_time 是 ISO（2026-09-01T12:34:56），直接取日期段，避免时区/解析差异
				const matched = text.match(/^(\d{4})-(\d{2})-(\d{2})/);
				if (matched) return `${matched[1]}-${matched[2]}-${matched[3]}`;
				const fallback = new Date(text.replace(/-/g, "/"));
				return Number.isFinite(fallback.getTime())
					? `${fallback.getFullYear()}-${this.pad2(fallback.getMonth() + 1)}-${this.pad2(fallback.getDate())}`
					: "";
			},
			pad2(n) {
				const v = Number(n);
				return v < 10 ? `0${v}` : String(v);
			},

			/* ===== 工具 ===== */
			rowKey(item) {
				return item && (item.id || item.productId || item.product_id) != null
					? String(item.id || item.productId || item.product_id)
					: "";
			},
			titleOf(item) {
				if (!item) return "";
				const raw = item.name || item.shortName || item.short_name || item.title || item.description || "";
				return String(raw).replace(/\s+/g, " ").trim() || "商品";
			},
			codeOf(item) {
				if (!item) return "";
				const raw = item.productCode || item.product_code || item.skuCode || item.sku_code || item.code || "";
				return String(raw).trim();
			},
			/* 媒体/封面：与 Product.vue 同源字段兼容 */
			mediaListOf(item) {
				if (!item) return [];
				const candidates = [
					item.imageList, item.images, item.image, item.imageUrls, item.picUrls,
					item.detailList, item.mainImage, item.mainImageUrl, item.productImage,
					item.cover, item.coverUrl, item.imageListThumbnail, item.mainImageThumbnail,
				];
				for (let i = 0; i < candidates.length; i++) {
					const list = parseMediaList(candidates[i]);
					if (list.length) return list;
				}
				return [];
			},
			isVideoUrl(url) {
				return typeof url === 'string' && getMediaType(url, uploadUrl) === 'video';
			},
			isVideoMedia(media) {
				return !!media && (String(media.fileType || '').toLowerCase() === 'video' || getMediaType(media, uploadUrl) === 'video');
			},
			imgSrcOf(img) {
				if (!img) return "";
				if (img && typeof img === "object" && !Array.isArray(img)) {
					img = img.fileType === "video"
						? (img.filePath ?? img.fileUrl ?? img.path ?? img.url ?? img.src ?? "")
						: (img.url ?? img.src ?? img.path ?? img.filePath ?? img.image ?? img.img ?? img.fileUrl ?? img.coverUrl ?? img.thumbUrl ?? "");
				}
				return img ? normalizeImageUrl(img, uploadUrl) : "";
			},
			coverOf(item) {
				const url = this.originalCoverOf(item);
				return url ? (getListThumbUrl(url, uploadUrl, 360) || url) : '';
			},
			originalCoverOf(item) {
				try {
					const list = this.mediaListOf(item);
					const first = Array.isArray(list) ? list[0] : "";
					if (!first) return "";
					if (this.isVideoMedia(first)) {
						// 先使用接口明确给出的封面；无封面时仅取非视频商品图或统一工具支持的截图。
						if (typeof first === 'object' && (first.coverUrl || first.thumbUrl || first.poster || first.thumbnailUrl || first.cover)) {
							return getVideoPosterUrl(first, uploadUrl);
						}
						const image = list.slice(1).find(media => !this.isVideoMedia(media));
						return image ? this.imgSrcOf(image) : getVideoPosterUrl(first, uploadUrl);
					}
					return this.imgSrcOf(first);
				} catch (e) {
					return "";
				}
			},
			/* 封面兜底：无可用封面（或该条封面已加载失败）时返回 ""，模板走首字母占位块 */
			coverKeyOf(item) {
				return this.rowKey(item) || this.titleOf(item);
			},
			coverSrcOf(item) {
				const key = this.coverKeyOf(item);
				const state = key && this.brokenCovers[key];
				if (state === true) return "";
				if (state === 'original') return this.originalCoverOf(item);
				return this.coverOf(item);
			},
			// 缩略图失败先试原图；原图也不可用才展示白色占位。
			onCoverError(item) {
				const key = this.coverKeyOf(item);
				if (!key || this.brokenCovers[key] === true) return;
				try {
					const original = this.originalCoverOf(item);
					const canUseOriginal = original && original !== this.coverSrcOf(item) && this.brokenCovers[key] !== 'original';
					this.$set(this.brokenCovers, key, canUseOriginal ? 'original' : true);
				} catch (e) { }
			},
			// 占位块文字：商品名首字（无标题时给「无图」）
			// 用 Array.from 按码点取首字符：标题以 emoji（代理对）开头时 slice(0,1) 会截出半个字符（乱码）
			initialOf(item) {
				const title = String(this.titleOf(item) || "").trim();
				if (!title) return "无图";
				const chars = Array.from(title);
				return chars[0] || "无图";
			},
			/* 规格 */
			colorGroupsOf(item) {
				try {
					if (!item || !item.specDetailList) return [];
					const raw = item.specDetailList;
					const list = typeof raw === "string" ? JSON.parse(raw) : raw;
					if (!Array.isArray(list)) return [];
					return transformSpecData(list) || [];
				} catch (e) {
					return [];
				}
			},
			sizeWeight(size) {
				const n = Number(String(size).trim().replace(/[^0-9.]/g, ""));
				return Number.isFinite(n) ? n : 999;
			},
			/* 尺码区间文本，如 39-48 */
			sizesText(item) {
				const set = new Set();
				this.colorGroupsOf(item).forEach((grp) => {
					(grp.sizes || []).forEach((s) => {
						const t = String(s.size == null ? "" : s.size).trim();
						if (t) set.add(t);
					});
				});
				const sizes = Array.from(set).sort((a, b) => this.sizeWeight(a) - this.sizeWeight(b));
				if (!sizes.length) return "";
				if (sizes.length === 1) return sizes[0];
				if (sizes.length === 2) return sizes.join("/");
				const minW = this.sizeWeight(sizes[0]);
				const maxW = this.sizeWeight(sizes[sizes.length - 1]);
				const sizeCount = sizes.length;
				// 大致连续（差值≤个数+2）时用区间，否则列关键尺码
				if (maxW - minW <= sizeCount + 2) return `${this.fmtSize(sizes[0])}-${this.fmtSize(sizes[sizes.length - 1])}`;
				const head = sizes.slice(0, 3).map((s) => this.fmtSize(s)).join("/");
				return `${head}…${this.fmtSize(sizes[sizes.length - 1])}`;
			},
			fmtSize(size) {
				const n = Number(size);
				return Number.isFinite(n) && Number.isInteger(n) ? String(n) : String(size);
			},
			/* 价格：与 Product.vue getDisplayPriceText 同优先级，档口为批发客看货价 */
			extractNumeric(input) {
				if (input === undefined || input === null) return "";
				if (typeof input === "object") {
					if (input.price === undefined || input.price === null) return "";
					return this.extractNumeric(input.price);
				}
				return String(input).trim();
			},
			toNumber(raw) {
				const n = Number(String(raw == null ? "" : raw).replace(/[^\d.-]/g, ""));
				return Number.isFinite(n) ? n : NaN;
			},
			moneyOf(input) {
				if (input === undefined || input === null) return "";
				const str = String(input).trim();
				if (!str) return "";
				const nums = str.match(/[0-9]+(\.[0-9]+)?/g);
				if (!nums) return "";
				const n = Number(nums[nums.length - 1]);
				if (!Number.isFinite(n) || n <= 0) return "";
				return n % 1 === 0 ? String(n) : String(Math.round(n * 100) / 100);
			},
			priceNumbers(fieldValues) {
				const out = [];
				(fieldValues || []).forEach((v) => {
					if (v === undefined || v === null) return;
					if (Array.isArray(v)) {
						v.forEach((vv) => out.push(...this.priceNumbers([vv])));
						return;
					}
					if (typeof v === "object") {
						out.push(...this.priceNumbers([v.price]));
						return;
					}
					const n = Number(String(v).replace(/[^\d.-]/g, ""));
					if (Number.isFinite(n) && n > 0) out.push(n);
				});
				return out;
			},
			priceTextOf(item) {
				if (!item) return "--";
				const fields = [];
				if (!this.isOwner) fields.push(this.extractNumeric(item.displayPrice));
				fields.push(
					this.extractNumeric(item.price),
					this.extractNumeric(item.price2),
					this.extractNumeric(item.price3),
					this.extractNumeric(item.price4)
				);
				let nums = this.priceNumbers(fields);
				if (!nums.length) {
					// 兜底：从 specDetailList 里取
					const rows = this.specRowsOf(item);
					["price", "price2", "price3", "price4"].forEach((f) => {
						if (!nums.length) nums = rows.map((r) => this.toNumber(r && r[f])).filter((n) => Number.isFinite(n) && n > 0);
					});
				}
				if (!nums.length) {
					if (!this.isOwner) {
						const fb = this.toNumber(this.extractNumeric(item.price));
						if (Number.isFinite(fb) && fb > 0) nums = [fb];
					}
					if (!nums.length) {
						const dp = this.toNumber(this.extractNumeric(item.displayPrice));
						if (Number.isFinite(dp) && dp > 0) nums = [dp];
					}
				}
				if (!nums.length) return "--";
				const min = Math.min(...nums);
				const max = Math.max(...nums);
				if (min === max) return this.moneyOf(min);
				return `${this.moneyOf(min)}~${this.moneyOf(max)}`;
			},
			specRowsOf(item) {
				try {
					if (!item || !item.specDetailList) return [];
					const raw = item.specDetailList;
					const list = typeof raw === "string" ? JSON.parse(raw) : raw;
					return Array.isArray(list) ? list : [];
				} catch (e) {
					return [];
				}
			},
			/* 库存（仅用于父级既有筛选，不在单元格里展示） */
			hasAnyUsableStock(item) {
				if (!item) return false;
				const groups = this.colorGroupsOf(item);
				if (groups.length) {
					return groups.some((g) => (g.sizes || []).some((s) => hasUsableStock(s.stock)));
				}
				return hasUsableStock(item.stock !== undefined ? item.stock : item.inventory);
			},

			/* ===== 交互（商品列表数据/动作均走父级，组件内不直接请求列表） ===== */
			onConfirmSearch() {
				this.resetClientFilters();
				this.$emit("search", { keyword: String(this.stallKeyword || "").trim() });
			},
			onClearSearch() {
				this.stallKeyword = "";
				this.resetClientFilters();
				this.$emit("search", { keyword: "" });
			},
			chooseSort(sortType) {
				if (this.sortType === sortType) return;
				this.sortType = sortType;
				this.priceAsc = false;
				this.resetClientFilters();
				this.$emit("sort", { sortType, priceAscending: false });
			},
			choosePriceSort() {
				const next = !(this.sortType === "price" && this.priceAsc);
				this.sortType = next ? "price" : "time";
				this.priceAsc = next;
				this.resetClientFilters();
				this.$emit("sort", { sortType: this.sortType, priceAscending: next });
			},
			toggleSizePanel() {
				this.sizePanelOpen = !this.sizePanelOpen;
			},
			chooseSize(size) {
				this.sizeFilter = size || "";
				this.sizePanelOpen = false;
			},
			toggleStock() {
				this.inStockOnly = !this.inStockOnly;
			},
			resetClientFilters() {
				this.sizeFilter = "";
				this.inStockOnly = false;
				this.sizePanelOpen = false;
			},
			chooseCategory(cat) {
				this.activeCategory = cat || null;
				this.resetClientFilters();
				this.stallKeyword = "";
				// 交给父级以服务端 categoryList 参数筛选（与现有筛选弹窗同渠道）
				this.$emit("category", cat ? [cat] : []);
			},
			remindArrival() {
				uni.showToast({ title: "到货提醒功能开发中，可先联系商家", icon: "none", duration: 2000 });
			},
			onOpenSpec(item, mode) {
				this.$emit("open-spec", { item, mode });
			},
			onRowTap(item) {
				if (!item) return;
				this.$emit("detail", item);
			},
			// 网格单元格没有行卡片那种按钮位置：长按 = 加购（保留既有 open-spec 事件链路）
			onRowLongPress(item) {
				if (!item) return;
				this.onOpenSpec(item, "cart");
			},
		},
	};
</script>

<style lang="scss" scoped>
	/* ==========================================================================
	   配色（需求11.1-28 参考图实测）：
	   页面底 #F5F5F7 · 卡片/侧栏 #FFFFFF · 品牌名 #444446 · 商品名与货号 #343436
	   价格 #AF4338 · 尺码 #86868B · 计数 #0272E3 · 日期组标题 #3A4653 · 顶部按钮文字 #616161
	   窄屏用 rpx；宽屏（≥768px，需求2）起用 px 覆盖为桌面尺寸。
	   ========================================================================== */
	.stall-shop {
		width: 100%;
		box-sizing: border-box;
		background: #F5F5F7;
		padding-bottom: 8rpx;
	}

	/* 搜索 */
	.stall-searchbar {
		background: #ffffff;
		padding: 16rpx 20rpx 12rpx;
	}
	.stall-search {
		display: flex;
		align-items: center;
		gap: 10rpx;
		height: 68rpx;
		padding: 0 18rpx;
		background: #f2f2f4;
		border-radius: 34rpx;
	}
	.stall-search-input {
		flex: 1;
		min-width: 0;
		height: 68rpx;
		font-size: 25rpx;
		color: #343436;
	}
	.stall-search-clear {
		flex: none;
		display: flex;
		align-items: center;
	}
	.stall-tools {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: 16rpx;
		margin-top: 12rpx;
		min-width: 0;
	}
	/* 自适应：计数区占满剩余宽度；计数本身不压缩，右侧说明文字可省略，
	   保证右边的「N 列/行」密度控件（flex:none）在任何宽度下都不被挤出/压扁 */
	.stall-count {
		flex: 1 1 auto;
		min-width: 0;
		display: flex;
		align-items: baseline;
		gap: 8rpx;
		overflow: hidden;
		font-size: 25rpx;
		color: #0272E3;
		font-weight: 500;
	}
	.stall-count-num {
		flex: none;
		white-space: nowrap;
	}
	.stall-count-tip {
		flex: 1 1 auto;
		min-width: 0;
		display: block;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
		font-size: 20rpx;
		color: #9aa3b2;
		font-weight: normal;
	}

	/* 每行数量（密度） */
	.stall-density {
		flex: none;
		display: flex;
		align-items: center;
		gap: 8rpx;
	}
	.stall-density-btn {
		width: 44rpx;
		height: 44rpx;
		line-height: 42rpx;
		text-align: center;
		border: 1rpx solid #e0e0e2;
		border-radius: 8rpx;
		background: #ffffff;
		color: #616161;
		font-size: 26rpx;
	}
	.stall-density-btn.is-disabled {
		color: #c6ccd6;
	}
	.stall-density-text {
		font-size: 24rpx;
		color: #616161;
		white-space: nowrap;
	}

	/* 分类快捷条 */
	.stall-chips-scroll {
		width: 100%;
		background: #ffffff;
		white-space: nowrap;
	}
	.stall-chips {
		display: inline-flex;
		align-items: center;
		gap: 14rpx;
		padding: 10rpx 20rpx 14rpx;
		box-sizing: border-box;
		max-width: 100%;
	}
	.stall-chip {
		flex: none;
		display: inline-flex;
		align-items: center;
		/* 自适应核心：胶囊不被压扁（flex:none），但也不允许单个胶囊无限变宽 ——
		   超过视口 60% 的分类名在胶囊内省略号截断，工具栏不再被一个长类目名撑爆 */
		min-width: 0;
		max-width: 60vw;
		overflow: hidden;
		padding: 8rpx 24rpx;
		border-radius: 999rpx;
		background: #f2f2f4;
		font-size: 24rpx;
		color: #444446;
		white-space: nowrap;
	}
	.stall-chip.active {
		background: #e8f1fd;
		color: #0272E3;
		font-weight: 600;
	}
	/* 胶囊内文本：单行 + 省略号（短胶囊完全不截断，长类目名截断） */
	.stall-pill-text {
		display: block;
		min-width: 0;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	/* 筛选条 */
	.stall-filter-row {
		display: flex;
		align-items: center;
		flex-wrap: nowrap;
		gap: 6rpx;
		background: #ffffff;
		padding: 6rpx 12rpx 16rpx;
		border-bottom: 1rpx solid #eef0f4;
	}
	.stall-filter-item {
		display: flex;
		align-items: center;
		gap: 4rpx;
		/* 自适应：5 项平分且允许收缩，但内容不换行、超出即省略，避免项与项互相压字 */
		flex: 1 1 0;
		min-width: 0;
		overflow: hidden;
		justify-content: center;
		height: 56rpx;
		border-radius: 10rpx;
		font-size: 24rpx;
		color: #616161;
	}
	.stall-filter-text {
		flex: 0 1 auto;
		min-width: 0;
		display: block;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}
	.stall-filter-item.active {
		color: #0272E3;
		font-weight: 600;
	}
	.stall-size-panel {
		background: #ffffff;
		padding: 8rpx 20rpx 18rpx;
		border-bottom: 1rpx solid #eef0f4;
	}
	.stall-size-scroll {
		white-space: nowrap;
		width: 100%;
	}
	.stall-size-row {
		display: inline-flex;
		align-items: center;
		gap: 12rpx;
		padding: 6rpx 0;
	}
	.stall-size-chip {
		flex: none;
		min-width: 72rpx;
		text-align: center;
		padding: 8rpx 18rpx;
		border-radius: 8rpx;
		background: #f2f2f4;
		font-size: 23rpx;
		color: #444446;
	}
	.stall-size-chip.active {
		background: #0272E3;
		color: #ffffff;
	}
	.stall-filter-tip {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: 12rpx;
		padding: 10rpx 20rpx;
		background: #fff8e6;
		font-size: 21rpx;
		color: #a06a00;
	}
	.stall-filter-reset {
		flex: none;
		color: #0272E3;
		padding: 4rpx 0 4rpx 12rpx;
	}

	/* 品牌栏 + 内容区（窄屏上下排；宽屏左右排） */
	.stall-body {
		display: block;
	}
	.stall-content {
		width: 100%;
		box-sizing: border-box;
	}

	/* 品牌栏（窄屏：横向滚动 chips） */
	.stall-brandbar {
		background: #ffffff;
	}
	.stall-brand-scroll {
		width: 100%;
		white-space: nowrap;
	}
	.stall-brand-chips {
		display: inline-flex;
		align-items: center;
		gap: 12rpx;
		padding: 12rpx 16rpx;
		max-width: 100%;
	}
	.stall-brand-chip {
		flex: none;
		display: inline-flex;
		align-items: center;
		min-width: 0;
		max-width: 52vw;
		overflow: hidden;
		padding: 8rpx 22rpx;
		border-radius: 999rpx;
		background: #f2f2f4;
		font-size: 24rpx;
		color: #444446;
		white-space: nowrap;
	}
	.stall-brand-chip.active {
		background: #e8f1fd;
		color: #0272E3;
		font-weight: 600;
	}
	.stall-brand-list {
		display: block;
	}
	.stall-brand-item {
		display: block;
		font-size: 15px;
		color: #444446;
	}
	.stall-brand-item.active {
		color: #0272E3;
		font-weight: 600;
	}

	/* 日期分组 + 网格 */
	.stall-group {
		margin-top: 16rpx;
	}
	.stall-group-title {
		padding: 0 16rpx 10rpx;
		font-size: 26rpx;
		font-weight: 600;
		color: #3A4653;
	}
	.stall-grid {
		display: grid;
		gap: 12rpx;
		padding: 0 16rpx;
	}
	.stall-cell {
		background: #ffffff;
		border-radius: 8rpx;
		padding: 8rpx;
		box-sizing: border-box;
		overflow: hidden;
	}
	/* 等比方形图片 */
	.stall-cell-media {
		position: relative;
		width: 100%;
		padding-top: 100%;
		background: #ffffff;
		border-radius: 6rpx;
		overflow: hidden;
	}
	.stall-cell-img {
		position: absolute;
		top: 0;
		left: 0;
		width: 100%;
		height: 100%;
	}
	/* 无图 / 图裂兜底：首字母占位块（方形，与图片同尺寸，绝对定位在 .stall-cell-media 内） */
	.stall-cell-ph {
		position: absolute;
		top: 0;
		left: 0;
		width: 100%;
		height: 100%;
		display: flex;
		align-items: center;
		justify-content: center;
		background: #fff;
	}
	.stall-cell-ph-text {
		font-size: 40rpx;
		line-height: 1;
		color: #c6ccd6;
		font-weight: 600;
	}
	.stall-cell-name {
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 2;
		overflow: hidden;
		margin-top: 8rpx;
		font-size: 24rpx;
		line-height: 32rpx;
		min-height: 32rpx;
		color: #343436;
	}
	.stall-cell-line {
		display: block;
		min-height: 30rpx;
	}
	/* 卡片内单行文本统一省略号：窄列（宽屏 5~6 列）下不会横向冲出卡片 */
	.stall-cell-code {
		display: block;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
		font-size: 22rpx;
		line-height: 30rpx;
		color: #343436;
	}
	.stall-cell-price {
		display: block;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
		font-size: 26rpx;
		line-height: 30rpx;
		font-weight: 600;
		color: #AF4338;
	}
	.stall-cell-size {
		display: block;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
		font-size: 22rpx;
		line-height: 30rpx;
		color: #86868B;
	}

	/* 状态行 */
	.stall-state-row {
		display: flex;
		flex-direction: column;
		align-items: center;
		gap: 10rpx;
		padding: 48rpx 0 60rpx;
	}
	.stall-state-text {
		font-size: 24rpx;
		color: #98a2b3;
	}

	/* ==========================================================================
	   需求2：宽屏布局层（媒体查询自适应）
	   断点直接沿用仓库既有 H5 断点习惯（subpages/user/components/Product.vue:2061 / :2067
	   的瀑布流栅格同样 768px 起步、1200px 再进一档）：
	     ≥768px  → 铺满 + 多列大图墙 + 左侧品牌栏竖列
	     ≥1200px → 再加宽留白 / 加大留白与侧栏
	   <768px（手机）一条都不命中，手机端样式与改动前逐条一致。

	   列数（每行数量）为什么由 JS 给而不是写死在 CSS：列数要跟顶部「每行数量 ±」密度控件
	   联动，且宽屏默认值要按视口宽度自适应 4→5→6 列（见 WIDE_COLUMNS_STEPS），
	   CSS 写死会与用户手动调过的列数打架。CSS 这一层负责的是留白、字号、栅格间距、
	   品牌栏左右分栏这些纯布局项，因此「宽屏铺满 + 多列」的视觉效果由两者共同保证。

	   JS 判定（isWide）与这里的媒体查询用的是同一个 768px 口径，且 JS 用 matchMedia
	   绑定（见 bindWideViewport），保证两边不会漂移。
	   配色沿用本组件原有色值，未参考外部站点配色。
	   ========================================================================== */
	@media screen and (min-width: 768px) {
		.stall-searchbar {
			padding: 16px 10px 12px;
		}
		.stall-search {
			height: 40px;
			padding: 0 14px;
			border-radius: 20px;
		}
		.stall-search-input {
			height: 40px;
			font-size: 15px;
		}
		.stall-tools {
			margin-top: 10px;
		}
		.stall-count {
			font-size: 15px;
		}
		.stall-count-tip {
			font-size: 12px;
		}
		.stall-density-btn {
			width: 24px;
			height: 24px;
			line-height: 22px;
			font-size: 14px;
		}
		.stall-density-text {
			font-size: 14px;
		}
		.stall-chips {
			gap: 10px;
			padding: 8px 10px 10px;
		}
		.stall-chip {
			padding: 5px 16px;
			font-size: 14px;
			/* 宽屏用固定上限（不随视口 60vw 放大），一个长类目名最多占 320px */
			max-width: 320px;
		}
		.stall-brand-chip {
			max-width: 220px;
		}
		.stall-cell-ph-text {
			font-size: 22px;
		}
		/* 筛选条：宽屏不再让 5 个按钮平分整屏宽（flex:1 会在 1600px 上被拉成 5 个巨块），
		   改为按内容宽度左对齐成一条，符合参考站"顶部筛选条"的信息层级。
		   自适应补充：`flex: 0 1 auto`（而不是 flex:none）——按内容定宽，但当容器比内容窄
		   （例如同一份 CSS 落在被 414px 限宽的容器里）时仍可收缩 + 省略号，绝不横向溢出。 */
		.stall-filter-row {
			gap: 8px;
			padding: 4px 10px 12px;
		}
		.stall-filter-item {
			flex: 0 1 auto;
			min-width: 0;
			height: 32px;
			padding: 0 18px;
			font-size: 14px;
		}
		.stall-size-panel {
			padding: 8px 10px 14px;
		}
		.stall-size-chip {
			min-width: 48px;
			padding: 5px 12px;
			font-size: 13px;
		}
		.stall-filter-tip {
			padding: 8px 10px;
			font-size: 12px;
		}

		/* 多列大图墙：列数由 JS 定（gridStyle = repeat(columns, 1fr)），
		   这里只收紧间距；不再写 grid-auto-rows 固定行高 —— 固定 292px 是按旧版
		   8 列（列宽≈185px）标定的，4/5/6 列下列宽变化会让行高出现大片空白，
		   交给 auto 由内容撑高，同一行卡片仍会被 grid 拉伸成等高。 */
		.stall-grid {
			gap: 10px;
			padding: 0;
		}
		.stall-group {
			margin-top: 12px;
		}
		.stall-group-title {
			padding: 0 0 8px;
			font-size: 15px;
		}
		.stall-cell {
			padding: 9px;
			border-radius: 4px;
		}
		.stall-cell-name {
			margin-top: 0;
			font-size: 15px;
			line-height: 26px;
			min-height: 26px;
		}
		.stall-cell-line {
			min-height: 26px;
		}
		.stall-cell-code {
			font-size: 15px;
			line-height: 26px;
		}
		.stall-cell-price {
			font-size: 15px;
			line-height: 26px;
		}
		.stall-cell-size {
			font-size: 15px;
			line-height: 26px;
		}
		.stall-state-text {
			font-size: 14px;
		}

		/* 品牌栏竖列 + 内容区左右分栏。
		   模板用 v-if="!isWide" 在「横向 chips」与「竖列」两套 markup 之间切换，
		   所以这部分一并挂 .stall-shop--wide（JS 标记），保证 CSS 与 JS 判定万一不同步时
		   不会把横向 chips 当成竖列渲染。 */
		.stall-shop--wide {
			.stall-body {
				display: flex;
				align-items: flex-start;
				padding: 0 10px;
			}
			.stall-brandbar {
				flex: none;
				align-self: stretch;
				width: 150px;
				box-sizing: border-box;
				padding: 14px 0;
			}
			.stall-brand-item {
				height: 37px;
				line-height: 37px;
				padding: 0 16px;
				font-size: 15px;
				color: #444446;
				white-space: nowrap;
				overflow: hidden;
				text-overflow: ellipsis;
			}
			.stall-content {
				flex: 1;
				min-width: 0;
				padding-left: 10px;
			}
		}
	}

	/* 更大宽度（≥1200px，与 Product.vue:2067 第二档断点同步）：留白与侧栏再放宽一档。
	   列数在同一档由 JS 提到 5~6 列，这里不重复声明。 */
	@media screen and (min-width: 1200px) {
		.stall-searchbar {
			padding: 16px 20px 12px;
		}
		.stall-chips {
			padding: 8px 20px 10px;
		}
		.stall-filter-row {
			padding: 4px 20px 12px;
		}
		.stall-filter-item {
			padding: 0 22px;
		}
		.stall-size-panel {
			padding: 8px 20px 14px;
		}
		.stall-filter-tip {
			padding: 8px 20px;
		}
		.stall-shop--wide {
			.stall-body {
				padding: 0 20px;
			}
			.stall-brandbar {
				width: 200px;
			}
			.stall-cell {
				padding: 10px;
			}
		}
	}
</style>
