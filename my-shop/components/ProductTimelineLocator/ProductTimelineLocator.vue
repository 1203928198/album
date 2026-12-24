<template>
	<view v-if="visible" class="timeline-locator">
		<view class="timeline-locator__mask" @tap.stop="close" @touchmove.stop.prevent></view>
		<view class="timeline-locator__panel" :style="panelStyle" @tap.stop @touchmove.stop>
			<view class="timeline-locator__handle" @tap.stop="close"></view>
			<view class="timeline-locator__header">
				<view class="timeline-locator__shop">
					<image class="timeline-locator__avatar" :src="avatarUrl" mode="aspectFill"></image>
					<text class="timeline-locator__shop-name">{{ displayShopName }}</text>
				</view>
			</view>

			<scroll-view id="timeline-locator-scroll" class="timeline-locator__scroll"
				:class="{ 'timeline-locator__scroll--pending': locating }" scroll-y :show-scrollbar="false"
				:scroll-top="scrollTop"
				:lower-threshold="180" @scroll="handleScroll" @scrolltolower="handleScrollToLower"
				@touchmove.stop="handleUserScrollMove">
				<view v-if="loading && !groups.length" class="timeline-locator__state">
					<u-loading mode="circle" size="34" color="#3475f5"></u-loading>
					<text>正在定位商品...</text>
				</view>
				<view v-else-if="error && !groups.length" class="timeline-locator__state">
					<text>{{ error }}</text>
					<view class="timeline-locator__retry" @tap.stop="retry">重试</view>
				</view>
				<view v-else-if="!groups.length" class="timeline-locator__state">暂无商品动态</view>
				<template v-else>
					<block v-for="block in renderBlocks" :key="block.key">
					<view v-if="block.type === 'date'" class="timeline-locator__group"
						:id="'timeline-date-' + block.group.date">
						<view class="timeline-locator__date">
							<view class="timeline-locator__date-main">
								<text class="timeline-locator__date-label">{{ block.group.label }}</text>
								<u-icon name="arrow-right" size="20" color="#31343a"></u-icon>
							</view>
							<view class="timeline-locator__date-actions" @tap.stop>
								<button class="timeline-locator__date-action timeline-locator__date-action--wechat"
									open-type="share" :data-item="getGroupShareItem(block.group)"
									@tap.stop="handleGroupWechatShare(block.group)">
									<u-icon name="weixin-fill" size="29" color="#a8adb5"></u-icon>
								</button>
								<view class="timeline-locator__date-action" @tap.stop="handleGroupShare(block.group)">
									<u-icon :name="groupShareIcon" size="29" color="#a8adb5"></u-icon>
								</view>
							</view>
						</view>
					</view>
					<!-- 连续的纯图单图商品：合并成一行并排的小图（与店铺列表做法一致） -->
					<view v-else-if="block.type === 'row'" class="timeline-locator__image-row">
						<view v-for="rowItem in block.items" :key="rowItem.__timelineId"
							:id="getProductNodeId(rowItem)"
							class="timeline-locator__image-cell"
							:class="{ 'timeline-locator__image-cell--selected': isSelected(rowItem) }"
							@tap.stop="selectProduct(rowItem)">
							<image class="timeline-locator__image-cell-img" lazy-load
								:src="getPreviewUrls(rowItem)[0]" mode="aspectFill"></image>
							<view v-if="isItemOffline(rowItem)" class="timeline-locator__offline-tag">已下架</view>
						</view>
					</view>
					<view v-else
						:id="getProductNodeId(block.item)"
						class="timeline-locator__item"
						:class="{
							'timeline-locator__item--selected': isSelected(block.item),
							'timeline-locator__item--desc': isDescOnly(block.item),
							'timeline-locator__item--owner': isOwnerView
						}"
						@tap.stop="selectProduct(block.item)">
						<!-- 已下架标识（无图纯描述卡）：文字上方 static 标签，对齐店铺 --list-text 版式 -->
						<view v-if="isItemOffline(block.item) && isDescOnly(block.item)"
							class="timeline-locator__offline timeline-locator__offline--list-text">已下架</view>
						<!-- 缩略图外壳：承接布局与 relative 定位，下架标识盖在图片区左上角（复用店铺样式） -->
						<view v-if="hasMedia(block.item)" class="timeline-locator__media">
							<view v-if="getPreviewUrls(block.item).length === 1"
								class="timeline-locator__media-grid timeline-locator__media-grid--1">
								<image v-for="(url, mediaIndex) in getPreviewUrls(block.item)" :key="mediaIndex" lazy-load
									class="timeline-locator__media-image" :src="url" mode="aspectFill"></image>
							</view>
							<view v-else-if="getPreviewUrls(block.item).length === 2"
								class="timeline-locator__media-grid timeline-locator__media-grid--2">
								<image v-for="(url, mediaIndex) in getPreviewUrls(block.item)" :key="mediaIndex" lazy-load
									class="timeline-locator__media-image" :src="url" mode="aspectFill"></image>
							</view>
							<view v-else-if="getPreviewUrls(block.item).length === 3"
								class="timeline-locator__media-grid timeline-locator__media-grid--3">
								<image v-for="(url, mediaIndex) in getPreviewUrls(block.item)" :key="mediaIndex" lazy-load
									class="timeline-locator__media-image" :src="url" mode="aspectFill"></image>
							</view>
							<view v-else-if="getPreviewUrls(block.item).length === 4"
								class="timeline-locator__media-grid timeline-locator__media-grid--4">
								<image v-for="(url, mediaIndex) in getPreviewUrls(block.item)" :key="mediaIndex" lazy-load
									class="timeline-locator__media-image" :src="url" mode="aspectFill"></image>
							</view>
							<view v-if="isItemOffline(block.item)" class="timeline-locator__offline">已下架</view>
						</view>
						<view class="timeline-locator__item-body"
								:class="{
									'timeline-locator__item-body--desc': isDescOnly(block.item),
									'timeline-locator__item-body--owner': isOwnerView,
									'timeline-locator__item-body--no-copy': !hasItemCopy(block.item)
								}">
								<view v-if="hasMedia(block.item) && getTitle(block.item)" class="timeline-locator__item-content">
								<text class="timeline-locator__title">{{ getTitle(block.item) }}</text>
							</view>
							<view v-else-if="!hasMedia(block.item) && getItemTitle(block.item)" class="timeline-locator__item-content">
								<text class="timeline-locator__title">{{ getItemTitle(block.item) }}</text>
							</view>
							<view v-else-if="isDescOnly(block.item) && getItemDescription(block.item)" class="timeline-locator__item-desc">
								<text class="timeline-locator__desc">{{ getItemDescription(block.item) }}</text>
							</view>
							<!-- 有价格才显示；价格为 0 或未设置时不渲染。
							     有操作区时价格并入操作区左列第一行（与右侧「购物车/购买」按钮同行对齐，
							     见 .timeline-locator__action-left）；纯描述卡无操作区，仍在文案下方显示 -->
							<view v-if="getItemPriceText(block.item) && !shouldShowActions(block.item)"
								class="timeline-locator__price">
								<text class="timeline-locator__price-symbol">¥</text>
								<text class="timeline-locator__price-value">{{ getItemPriceText(block.item) }}</text>
							</view>
							<view v-if="shouldShowActions(block.item)" class="timeline-locator__actions" @tap.stop>
								<!-- 左列：第一行价格、第二行「下载」等次要操作；行高 42rpx + 行距 8rpx，
								     与右侧按钮列（购买 / 一键转存）逐行对齐 -->
								<view class="timeline-locator__action-left">
									<view v-if="getItemPriceText(block.item)" class="timeline-locator__price">
										<text class="timeline-locator__price-symbol">¥</text>
										<text class="timeline-locator__price-value">{{ getItemPriceText(block.item) }}</text>
									</view>
									<view class="timeline-locator__secondary-actions">
										<view v-for="action in getSecondaryActions(block.item)" :key="action.key"
											class="timeline-locator__action"
											:class="{ 'timeline-locator__action--download': action.key === 'download' }"
											@tap.stop="emitTimelineAction(block.item, action)">
											<text>{{ action.label }}</text>
										</view>
									</view>
								</view>
								<view class="timeline-locator__action-right">
									<!-- 有价格的商品：购买/购物车按钮，与主操作按钮（他人视角「一键转存」/
									     自己视角「一键分享」）上下排列并拉伸等宽等高（stretch）。
									     点击经 owner-action/visitor-action 转发宿主既有 open-spec 规格弹窗链路 -->
									<view v-if="getItemPriceText(block.item)" class="timeline-locator__purchase" @tap.stop>
										<view class="timeline-locator__purchase-cart"
											@tap.stop="emitTimelineAction(block.item, { key: 'cart', label: '加入购物车' })">
											<image class="timeline-locator__purchase-cart-icon" src="/static/images/cart-blue.png"
												mode="aspectFit"></image>
										</view>
										<view class="timeline-locator__purchase-buy"
											@tap.stop="emitTimelineAction(block.item, { key: 'buy', label: '购买' })">
											<text>购买</text>
										</view>
									</view>
									<view v-if="getPrimaryAction(block.item)" class="timeline-locator__primary-action"
										:class="getPrimaryAction(block.item).key === 'share' ? 'timeline-locator__primary-action--share' : 'timeline-locator__primary-action--transfer'"
										@tap.stop="emitTimelineAction(block.item, getPrimaryAction(block.item))">
										<text>{{ getPrimaryAction(block.item).label }}</text>
									</view>
								</view>
							</view>
						</view>
					</view>
					</block>
					<view v-if="loadingMore" class="timeline-locator__footer">
						<u-loading mode="circle" size="22" color="#a1a7b0"></u-loading>
						<text>继续查找中...</text>
					</view>
					<view v-else-if="error" class="timeline-locator__footer timeline-locator__footer--error" @tap.stop="retry">
						加载失败，点击重试
					</view>
					<view v-else-if="finished" class="timeline-locator__footer">没有更多内容了</view>
				</template>
			</scroll-view>
			<!-- 定位完成前盖住列表：列表先渲染但不显示，避免"先露出顶部再跳过去" -->
			<view v-if="locating" class="timeline-locator__state timeline-locator__state--locating">
				<u-loading mode="circle" size="34" color="#3475f5"></u-loading>
				<text>正在定位商品...</text>
			</view>

		</view>

		<!-- 分享封面合成画布：移出可视区，仅用于生成「时间组前 N 件商品」的卡片封面 -->
		<canvas canvas-id="timelineShareCover" class="timeline-locator__share-canvas"
			:style="{ width: shareCoverWidth + 'px', height: shareCoverHeight + 'px' }"></canvas>
	</view>
</template>

<script>
import { uploadUrl } from '@/utils/BaseUrl.js';
import { getListThumbUrl, normalizeImageUrl } from '@/utils/imageUrl.js';
import {
	getProductDisplayTitle,
	getProductId,
	getTimelineMediaPreviewUrl,
	getTimelineActionItems,
	getTimelineDisplayPrice,
	getTimelineGroupProductIds,
	groupProductsByDate,
	normalizeTimelineProducts,
	resolveTimelineProductSelection,
	saveTimelineTransferPreselect,
	buildTimelineDateGroupShareItem,
	parseTimelineDateGroupShareItem,
	shiftBusinessDate,
	markLocatorShareTap
} from '@/utils/productTimeline.js';
import { appendRefCode, shareMiniProgramToWeChatFriend } from '@/utils/shareUtil.js';
import {
	MAX_BATCH_SHARE_SELECTION,
	saveBatchShareSelection
} from '@/utils/batchShareSelection.js';
import {
	DEFAULT_PAGE_SIZE,
	loadProductTimelinePage,
	mergeTimelineProducts
} from '@/services/productTimelineService.js';
import { buildShareCover, DEFAULT_COLUMNS, DEFAULT_HEIGHT, DEFAULT_WIDTH } from '@/utils/shareCover.js';

// 分享封面合成画布 id
const SHARE_COVER_CANVAS_ID = 'timelineShareCover';

export default {
	name: 'ProductTimelineLocator',
	props: {
		shopAvatar: { type: String, default: '' },
		shopName: { type: String, default: '' },
		// 封面卡片上的「总数 / 人气」：宿主没有对应口径时传空，卡片上数字留白
		newCount: { type: [String, Number], default: '' },
		hotCount: { type: [String, Number], default: '' }
	},
	data() {
		return {
			visible: false,
			context: null,
			products: [],
			groups: [],
			renderBlocks: [],
			loading: false,
			loadingMore: false,
			finished: false,
			error: '',
			page: 0,
			selectedProductId: '',
			requestToken: 0,
			locating: false,
			scrollTop: 0,
			userScrolled: false,
			// 面板几何：打开时按当前 windowHeight 锁成 px（top + height），不再依赖 vh，
			// 避免微信分享面板开合导致视口高度变化时弹窗上下跳动
			panelStyle: {},
			// 打开时定格宿主的展示数据：弹窗打开后宿主刷新/轮询更新 props 也不会引起重渲染抖动
			snapshotShopAvatar: '',
			snapshotShopName: '',
			snapshotNewCount: '',
			snapshotHotCount: '',
			// 分享封面画布尺寸（与 utils/shareCover.js 的默认值一致）
			shareCoverWidth: DEFAULT_WIDTH,
			shareCoverHeight: DEFAULT_HEIGHT
		};
	},
	computed: {
		avatarUrl() {
			const contextAvatar = this.context && this.context.shopAvatar;
			return normalizeImageUrl(contextAvatar || this.snapshotShopAvatar || this.shopAvatar, uploadUrl) || 'https://qaw.wwyxc.xyz/api/files/images/public/avatar.png';
		},
		displayShopName() {
			return this.snapshotShopName || (this.context && this.context.shopName) || this.shopName || '店铺动态';
		},
		// 封面卡片数据区：口径与店铺页海报卡片一致（总数 = 动态总数，人气 = 访问量）
		shareStats() {
			return [
				{ label: '总数', value: this.snapshotNewCount },
				{ label: '人气', value: this.snapshotHotCount }
			];
		},
		// 自己店铺→批量分享（朋友圈），他人店铺→批量转存（转发）
		groupShareIcon() {
			return this.context && this.context.isOwner === true ? 'moments' : 'zhuanfa';
		},
		isOwnerView() {
			return this.context && this.context.isOwner === true;
		}
	},
	mounted() {
		// 全局广播订阅：宿主执行完店铺同款操作后通知商品变更，弹窗原地静默刷新。
		// 用广播而不是直接调 ref，是为了让「弹窗由页面持有」（店铺页 / 首页 / 商品详情）
		// 和「弹窗在 DynamicList 内部」（搜索页 / 推送动态页）两种情况都能收到。
		// 弹窗没打开时 applyOwnerAction 内部会自行忽略。
		uni.$on('SHOP_PRODUCT_CHANGED', this.applyOwnerAction);
	},
	beforeDestroy() {
		uni.$off('SHOP_PRODUCT_CHANGED', this.applyOwnerAction);
	},
	methods: {
		open(context) {
			const valid = context && context.anchorProductId && context.anchorDate &&
				(context.ownerUserId || context.shopLink);
			if (!valid) return false;
			this.requestToken += 1;
			this.context = {
				...context,
				loadMode: 'day',
				queryEndDate: context.anchorDate
			};
			// - 定格宿主展示数据：打开后不再随宿主 props 变化而重渲染（分享返回后台刷新不穿透）
			this.snapshotShopAvatar = this.shopAvatar;
			this.snapshotShopName = this.shopName;
			this.snapshotNewCount = this.newCount;
			this.snapshotHotCount = this.hotCount;
			// - 面板几何用 rpx 锁定（基准=视口宽）：真机证实分享返回时视口高度瞬变
			//   200ms 后量取真实渲染精锁（vh 基准与 windowHeight 有偏差，须实测校准）
			const sys = uni.getSystemInfoSync();
			this._windowWidth = Number(sys.windowWidth) || 375;
			const estHeight = sys.windowHeight * 0.82;
			const estTop = sys.windowHeight - estHeight;
			this.panelStyle = this.buildRpxPanelStyle(estTop, estHeight);
			this.visible = true;
			this.products = normalizeTimelineProducts(context.initialProducts || []);
			this.selectedProductId = String(context.anchorProductId || '');
			this.locating = true;
			this.scrollTop = 0;
			this.userScrolled = false;
			// - 本次打开只允许自动定位一次，定位完成（或用户已接管滚动）后不再回跳
			this._locateDone = false;
			// - 复位滚动相关缓存，避免上次弹窗的滚动位置影响本次定位
			this._lastScrollTop = 0;
			// - 分享封面缓存随会话重建（商品可能已变更）
			this._shareCoverCache = {};
			if (this._scrollSettleTimer) {
				clearTimeout(this._scrollSettleTimer);
				this._scrollSettleTimer = null;
			}
			this._programmaticScrollAt = Date.now();
			// - 清掉上一次弹窗缓存的待回滚商品
			this._removedProducts = {};
			this.ensureAnchorProduct();
			this.syncGroups();
			this.loading = true;
			this.loadingMore = false;
			this.finished = false;
			this.error = '';
			this.page = 0;
			this.loadFirstPage(this.requestToken);
			this.$nextTick(() => {
				setTimeout(() => this.lockPanelGeometry(), 60);
			});
			return true;
		},
		/**
		 * 把面板的渲染结果量成 px 后锁死（top + height，并释放 bottom）。
		 */
		lockPanelGeometry(attempt = 0) {
			if (!this.visible) return;
			const query = uni.createSelectorQuery().in(this);
			query.select('.timeline-locator__panel').boundingClientRect();
			query.exec(rects => {
				if (!this.visible) return;
				const rect = rects && rects[0];
				const top = rect && Number(rect.top);
				const height = rect && Number(rect.height);
				const valid = Number.isFinite(top) && Number.isFinite(height) && height >= 100 && top >= 0;
				// 节点还没渲染出来时重试两次，避免没锁上导致分享返回时仍依赖 vh
				if (!valid) {
					if (attempt < 2) setTimeout(() => this.lockPanelGeometry(attempt + 1), 120);
					return;
				}
				// 与已锁 rpx 值换算成 px 后比较，差 ≤1px 视为已锁准，不重写
				const scale = this.getRpxScale();
				const lockedHeightRpx = Number.parseFloat(this.panelStyle && this.panelStyle.height);
				const lockedTopRpx = Number.parseFloat(this.panelStyle && this.panelStyle.top);
				if (Number.isFinite(lockedHeightRpx) && Number.isFinite(lockedTopRpx) &&
					Math.abs(lockedHeightRpx * scale - height) < 1 && Math.abs(lockedTopRpx * scale - top) < 1) return;
				this.panelStyle = this.buildRpxPanelStyle(top, height);
			});
		},
		// - rpx 换算比例（1rpx 对应的 px 数）：视口宽 750 等分
		getRpxScale() {
			return (Number(this._windowWidth) || 375) / 750;
		},
		// - 把 px 几何换算成 rpx 面板样式：视口高度瞬变期间 rpx 渲染值不变
		buildRpxPanelStyle(topPx, heightPx) {
			const scale = this.getRpxScale();
			return {
				top: `${Math.round(topPx / scale)}rpx`,
				height: `${Math.round(heightPx / scale)}rpx`,
				// 释放底边锚点，避免视口高度变化时面板被 bottom 牵动
				bottom: 'auto'
			};
		},
		close() {
			this.requestToken += 1;
			this.visible = false;
			this.selectedProductId = '';
			this.locating = false;
			this.scrollTop = 0;
			this.userScrolled = false;
			this._locateDone = true;
			this._lastScrollTop = 0;
			this._shareCoverCache = {};
			if (this._scrollSettleTimer) {
				clearTimeout(this._scrollSettleTimer);
				this._scrollSettleTimer = null;
			}
			this.loading = false;
			this.loadingMore = false;
			this.$emit('close');
		},
		async loadFirstPage(token) {
			try {
				const result = await loadProductTimelinePage({
					request: (url, params, options) => this.$get(url, params, options),
					context: this.context,
					page: 1,
					size: DEFAULT_PAGE_SIZE
				});
				if (token !== this.requestToken || !this.visible) return;
				this.page = result.page;
				this.syncScrollTopBeforeRender();
				this.products = mergeTimelineProducts(this.products, result.products);
				this.syncGroups();
				this.finished = result.finished;
				this.error = '';
				this.loading = false;
				await this.ensureSelectedVisible(token);
			} catch (error) {
				if (token !== this.requestToken || !this.visible) return;
				this.loading = false;
				this.locating = false;
				this.error = '商品时间轴加载失败';
				console.error('[商品时间轴] 首次加载失败', error);
			}
		},
		async loadNextPage(token) {
			if (this.loadingMore || this.finished) return;
			this.loadingMore = true;
			try {
				const result = await loadProductTimelinePage({
					request: (url, params, options) => this.$get(url, params, options),
					context: this.context,
					page: this.page + 1,
					size: DEFAULT_PAGE_SIZE
				});
				if (token !== this.requestToken || !this.visible) return;
				this.page = result.page;
				this.syncScrollTopBeforeRender();
				this.products = mergeTimelineProducts(this.products, result.products);
				this.syncGroups();
				this.finished = result.finished;
				this.error = '';
			} catch (error) {
				if (token === this.requestToken) {
					this.error = '商品时间轴加载失败';
					console.error('[商品时间轴] 分页加载失败', error);
				}
			} finally {
				this.loadingMore = false;
			}
		},
		handleScrollToLower() {
			if (!this.context || this.loadingMore || this.locating) return;
			// - 只有用户主动下滑才继续加载，避免数据追加后 scrolltolower 自动级联触发
			if (!this.userScrolled) return;
			this.userScrolled = false;
			if (!this.finished) {
				this.loadNextPage(this.requestToken);
				return;
			}
			if (this.context.loadMode === 'day') {
				const prev = shiftBusinessDate(this.context.anchorDate, -1);
				if (!prev) return;
				this.context = {
					...this.context,
					loadMode: 'below',
					queryEndDate: prev
				};
				this.finished = false;
				this.page = 0;
				this.loadNextPage(this.requestToken);
			}
		},
		retry() {
			if (!this.context) return;
			this.error = '';
			this.loading = true;
			this.loadFirstPage(this.requestToken);
		},
		getProductNodeId(item) {
			const id = item && (item.__timelineId || getProductId(item));
			return `timeline-product-${id || item.__timelineTimestamp}`;
		},
		isSelected(item) {
			return !!item && String(item.__timelineId || getProductId(item)) === String(this.selectedProductId || '');
		},
		hasSelectedProduct() {
			const id = String(this.selectedProductId || '');
			if (!id) return false;
			return (this.products || []).some(item =>
				String((item && (item.__timelineId || getProductId(item))) || '') === id
			);
		},
		ensureAnchorProduct() {
			const item = this.context && this.context.anchorItem;
			if (!item || this.hasSelectedProduct()) return;
			this.products = mergeTimelineProducts(this.products, [item]);
		},
		async ensureSelectedVisible(token) {
			let pages = 0;
			while (
				token === this.requestToken &&
				this.visible &&
				this.context &&
				this.context.loadMode === 'day' &&
				!this.hasSelectedProduct() &&
				!this.finished &&
				pages < 20
			) {
				pages += 1;
				await this.loadNextPage(token);
			}
			if (token !== this.requestToken || !this.visible) return;
			this.ensureAnchorProduct();
			this.syncGroups();
			this.scrollToSelected();
		},
		handleScroll(event) {
			const detail = event && event.detail ? event.detail : {};
			const top = Number(detail.scrollTop);
			const nextTop = Number.isFinite(top) ? top : 0;
			// - 记录真实滚动位置，供追加数据触发重新渲染前同步，避免 scroll-view 回跳旧值
			this._lastScrollTop = nextTop;
			// - 定位阶段（或程序主动设置的位置）产生的滚动不算用户主动滑动
			if (!this.locating && Date.now() - (Number(this._programmaticScrollAt) || 0) > 150) {
				this.userScrolled = true;
			}
			// - 每次滚动事件都重置停稳计时器，确保只有真正停下（180ms 无事件）才回写，
			//   不会在惯性滑动中被写值打断。且必须重新量一次真实偏移再回写：闭包里的
			//   nextTop 可能落后于实际位置，直接回写会把列表从顶部/底部硬拽回旧位置
			//   （这正是"滑到顶部又被重新定位"的原因）。
			if (this._scrollSettleTimer) clearTimeout(this._scrollSettleTimer);
			this._scrollSettleTimer = setTimeout(() => {
				this._scrollSettleTimer = null;
				if (!this.visible || this.locating) return;
				const query = uni.createSelectorQuery().in(this);
				query.select('#timeline-locator-scroll').scrollOffset();
				query.exec(rects => {
					if (!this.visible || this.locating) return;
					const offset = rects && rects[0] ? Number(rects[0].scrollTop) : NaN;
					if (!Number.isFinite(offset)) return;
					this._lastScrollTop = offset;
					// 用户没有接管滚动时（仍处于自动定位结果上）无需回写
					if (!this.userScrolled) return;
					if (Math.abs(Number(this.scrollTop) - offset) < 1) return;
					this._programmaticScrollAt = Date.now();
					this.scrollTop = offset;
				});
			}, 180);
		},
		// - 手机端只有真正拖动列表才算"用户主动滑动"，单纯点击不应中断自动定位
		handleUserScrollMove() {
			this.userScrolled = true;
		},
		syncScrollTopBeforeRender() {
			if (this.locating) return;
			const top = Number(this._lastScrollTop);
			if (Number.isFinite(top)) {
				this._programmaticScrollAt = Date.now();
				this.scrollTop = top;
			}
		},
		// 把选中商品滚到可视区中部；上方内容不足时自然贴顶（scrollTop 被夹到 0）。
		// 列表在定位期间就一直渲染着（只是被遮罩盖住），所以这里能直接测量；
		// 等 scrollTop 真正生效后再撤掉遮罩，避免用户看到"先在顶部露一下再跳过去"。
		scrollToSelected() {
			// - 每次打开只自动定位一次：定位成功后任何后续重试/加载都不得再回跳
			if (this._locateDone) return;
			const id = String(this.selectedProductId || '');
			if (!id) {
				this._locateDone = true;
				this.locating = false;
				return;
			}
			// - 用户已主动滑动时不再自动定位，避免加载更多后把列表拽回选中商品
			if (this.userScrolled) {
				this._locateDone = true;
				this.locating = false;
				return;
			}
			const nodeId = `timeline-product-${id}`;
			let attempt = 0;
			const run = () => {
				attempt += 1;
				if (!this.visible || String(this.selectedProductId || '') !== id) return;
				// - 异步窗口内（60ms 延迟 + 重试）用户可能已经开始滑动，此时必须立即放弃定位，
				if (this.userScrolled) {
					this._locateDone = true;
					this.locating = false;
					return;
				}
				this.centerProductNode(nodeId, id, success => {
					if (this.userScrolled) {
						this._locateDone = true;
						this.locating = false;
						return;
					}
					if (!success && attempt < 6) {
						setTimeout(run, 120);
						return;
					}
					this._locateDone = true;
					setTimeout(() => {
						if (this.visible && String(this.selectedProductId || '') === id) this.locating = false;
					}, 120);
				});
			};
			this.$nextTick(() => {
				setTimeout(run, 60);
			});
		},
		centerProductNode(nodeId, productId, done) {
			const query = uni.createSelectorQuery().in(this);
			query.select('#timeline-locator-scroll').boundingClientRect();
			query.select('#timeline-locator-scroll').scrollOffset();
			query.select(`#${nodeId}`).boundingClientRect();
			query.exec(rects => {
				const scrollRect = rects && rects[0];
				const scrollOffset = rects && rects[1];
				const itemRect = rects && rects[2];
				if (!scrollRect || !itemRect || !scrollRect.height || !itemRect.height) {
					if (typeof done === 'function') done(false);
					return;
				}
				if (!this.visible || String(this.selectedProductId || '') !== productId) return;
				// - 测量期间用户已接管滚动：不再写 scrollTop，避免把列表拉回锚点
				if (this.userScrolled) {
					if (typeof done === 'function') done(false);
					return;
				}
				// - 用节点真实滚动偏移计算，避免依赖可能滞后的滚动事件值（二次打开时尤易失真）
				const rawOffset = scrollOffset && Number(scrollOffset.scrollTop);
				const baseScrollTop = Number.isFinite(rawOffset) ? rawOffset : (Number(this._lastScrollTop) || 0);
				const itemTopInContent = baseScrollTop + (itemRect.top - scrollRect.top);
				const centered = itemTopInContent - Math.max(0, (scrollRect.height - itemRect.height) / 2);
				const nextScrollTop = Math.max(0, Math.round(centered));
				this._programmaticScrollAt = Date.now();
				this.scrollTop = nextScrollTop;
				if (typeof done === 'function') done(true);
			});
		},
		syncGroups() {
			const context = this.context || {};
			const groups = groupProductsByDate(this.products || [], new Date(), {
				anchorDate: context.anchorDate
			}).map(group => {
				// - 组内置顶优先：置顶/取顶之后组内顺序立刻变化，日期组顺序保持不变
				const products = this.sortPinnedFirst(group.products);
				return {
					...group,
					products,
					blocks: this.getGroupBlocks({ ...group, products })
				};
			});
			// - APP 端对日期内嵌套循环渲染不稳定，预展开为单一列表，分组数据保持不变
			this.renderBlocks = groups.reduce((blocks, group) => {
				blocks.push({
					key: `date-${group.date}`,
					type: 'date',
					group
				});
				group.blocks.forEach(block => {
					if (block.type === 'row') {
						blocks.push({
							key: `date-${group.date}-${block.key}`,
							type: 'row',
							items: block.items
						});
						return;
					}
					blocks.push({
						key: `date-${group.date}-${block.key}`,
						type: 'item',
						item: block.items[0]
					});
				});
				return blocks;
			}, []);
			this.groups = groups;
		},
		/**
		 * 组内排序：置顶商品在前，其余保持原顺序（sort 稳定，不改变同状态商品的相对次序）。
		 *
		 * @param {Array<Object>} products 组内商品
		 * @returns {Array<Object>} 新数组，不改原数组
		 */
		sortPinnedFirst(products) {
			const list = Array.isArray(products) ? products.slice() : [];
			const pinnedRank = item => (item && item.isPinned == 1 ? 1 : 0);
			return list.sort((prev, next) => pinnedRank(next) - pinnedRank(prev));
		},
		/**
		 * 纯图单图商品：只有一张图片（且不是视频封面）、没有任何标题/描述文字。
		 *
		 * <p>判定口径对齐店铺列表的 isListStyleSingleImageWithoutText —— 这类商品在店铺页
		 * 会合并成一行并排的小图（不带操作按钮），弹窗也照同样规则处理，见 getGroupBlocks。</p>
		 */
		isPureSingleImageItem(item) {
			if (!item) return false;
			const urls = this.getPreviewUrls(item);
			if (urls.length !== 1) return false;
			const mediaList = Array.isArray(item.__timelineMedia) ? item.__timelineMedia : [];
			if (mediaList.length && mediaList[0] && mediaList[0].fileType === 'video') return false;
			return !this.hasTimelineItemText(item);
		},
		/** 过滤零宽字符与「暂无商品文案」这类占位文案，口径与店铺列表 normalizeListStyleVisibleText 一致 */
		normalizeTimelineVisibleText(value) {
			if (value === undefined || value === null) return '';
			const text = String(value).replace(/[\u200B-\u200D\uFEFF]/g, '').trim();
			if (!text) return '';
			if (text === '暂无商品文案' || text === '商品没有描述' || text === '无商品文案') return '';
			return text;
		},
		/** 商品是否带可见的主文案（名称 / 描述 / 标题），口径与店铺列表 hasListStyleMainText 一致 */
		hasTimelineItemText(item) {
			if (!item) return false;
			return [item.name, item.description, item.title]
				.some(value => !!this.normalizeTimelineVisibleText(value));
		},
		/**
		 * 组内渲染块：把「连续的纯图单图商品」合并成一行（对应店铺列表的
		 * horizontal-single-image-group），其余商品各自保留一个完整卡片。
		 *
		 * <p>组内商品不再折叠（原日期组折叠入口已废弃），这里直接基于完整列表切块。</p>
		 *
		 * @param {Object} group 日期组
		 * @returns {Array<Object>} [{ key, type: 'row' | 'item', items }]
		 */
		getGroupBlocks(group) {
			const items = group && Array.isArray(group.products) ? group.products : [];
			const blocks = [];
			let pendingImages = [];
			const flushImages = () => {
				if (!pendingImages.length) return;
				blocks.push({
					key: `row-${group.date}-${this.getProductNodeId(pendingImages[0])}`,
					type: 'row',
					items: pendingImages
				});
				pendingImages = [];
			};
			items.forEach(item => {
				if (this.isPureSingleImageItem(item)) {
					pendingImages.push(item);
					return;
				}
				flushImages();
				blocks.push({
					key: `item-${this.getProductNodeId(item)}`,
					type: 'item',
					items: [item]
				});
			});
			flushImages();
			return blocks;
		},
		getPreviewUrls(item) {
			const mediaList = item && Array.isArray(item.__timelineMedia) ? item.__timelineMedia : [];
			return mediaList.slice(0, 4).map(media => {
				const source = getTimelineMediaPreviewUrl(media);
				if (!source) return '';
				return media.fileType === 'video' ? (normalizeImageUrl(source, uploadUrl) || source)
					: (getListThumbUrl(source, uploadUrl, 160) || source);
			}).filter(Boolean);
		},
		getTitle(item) {
			return getProductDisplayTitle(item);
		},
		// 无图商品：优先展示标题（name/title），没有标题时展示描述
		getItemTitle(item) {
			const value = item && (item.name || item.title);
			return value === undefined || value === null ? '' : String(value).trim();
		},
		getItemDescription(item) {
			const value = item && item.description;
			return value === undefined || value === null ? '' : String(value).trim();
		},
		hasMedia(item) {
			return this.getPreviewUrls(item).length > 0;
		},
		// 无图且无标题：仅描述展示的卡片，高度贴合内容
		isDescOnly(item) {
			return !this.hasMedia(item) && !this.getItemTitle(item);
		},
		hasItemCopy(item) {
			if (this.isDescOnly(item)) return !!this.getItemDescription(item);
			if (this.hasMedia(item)) return !!this.getTitle(item);
			return !!this.getItemTitle(item);
		},
		getActionItems(item) {
			return getTimelineActionItems(this.context, item);
		},
		getGroupShareItem(group) {
			return buildTimelineDateGroupShareItem(group, {
				...(this.context || {}),
				// 读打开时的快照，保证分享出去的统计与卡片上显示的一致
				newCount: this.snapshotNewCount,
				hotCount: this.snapshotHotCount
			});
		},
		// 供宿主页面的 onShareAppMessage 异步合成「时间组前 N 件商品」封面。
		// 按素材签名缓存：点分享按钮时已预热（见 handleGroupWechatShare），
		// 等用户在分享面板选完联系人点「发送」时封面早已就绪，
		// 避免 canvas 导出与分享面板关闭动画撞在一起导致弹窗闪动
		generateGroupShareCover(urls) {
			const list = (Array.isArray(urls) ? urls : []).filter(Boolean);
			if (!list.length) return Promise.resolve('');
			const key = list.join('|');
			if (!this._shareCoverCache) this._shareCoverCache = {};
			if (!this._shareCoverCache[key]) {
				this._shareCoverCache[key] = this.buildGroupShareCover(list).catch(() => '');
			}
			return this._shareCoverCache[key];
		},
		buildGroupShareCover(urls) {
			return buildShareCover({
				canvasId: SHARE_COVER_CANVAS_ID,
				scope: this,
				// 素材是后端返回的原始路径，先补全域名再交给 canvas 下载
				urls: urls.map(url => normalizeImageUrl(url, uploadUrl) || url),
				width: DEFAULT_WIDTH,
				height: DEFAULT_HEIGHT,
				columns: DEFAULT_COLUMNS,
				// 卡片封面上的分享者信息（店铺头像/昵称）与总数/人气
				avatar: this.avatarUrl,
				nickname: this.displayShopName,
				stats: this.shareStats
			});
		},
		// - 发送重放防护（分享跳动候选修复）：tap 分享瞬间把真实滚动位置同步进 data，
		//   分享返回触发重渲染时 scroll-top 重放的就是当前位置而非过期值
		syncScrollTopBeforeShare() {
			const query = uni.createSelectorQuery().in(this);
			query.select('#timeline-locator-scroll').scrollOffset();
			query.exec(rects => {
				if (!this.visible) return;
				const offset = rects && rects[0] ? Number(rects[0].scrollTop) : NaN;
				if (!Number.isFinite(offset)) return;
				this._lastScrollTop = offset;
				if (Math.abs(Number(this.scrollTop) - offset) < 1) return;
				this._programmaticScrollAt = Date.now();
				this.scrollTop = offset;
			});
		},
		/**
		 * 日期行「微信」按钮：小程序由 button open-type="share" 原生唤起，
		 * APP 端 open-type 不生效，这里用 uni.share 发同一张时间组小程序卡片。
		 *
		 * @param {Object} group 日期组
		 */
		async handleGroupWechatShare(group) {
			// #ifdef MP-WEIXIN
			// - 小程序端交给原生分享面板（宿主页 onShareAppMessage 处理）。
			//   趁用户在分享面板里挑选联系人的几秒，提前开始合成封面（结果进缓存，
			//   onShareAppMessage 的 promise 会直接命中），否则微信在点「发送」瞬间
			//   才开始 await 封面合成，canvas 导出与面板关闭动画撞车会引起弹窗闪动
			this.syncScrollTopBeforeShare();
			// - 标记分享窗口：点「发送」后 App/页面 onShow 的刷新链路会推迟执行，
			//   避免统计刷新/canvas 预生成与分享面板关闭动画叠加造成抖动
			markLocatorShareTap();
			const shareItem = this.getGroupShareItem(group);
			this.generateGroupShareCover(shareItem && shareItem.coverUrls);
			return;
			// #endif
			// #ifdef APP-PLUS
			const shareItem = this.getGroupShareItem(group);
			const dateShare = parseTimelineDateGroupShareItem(shareItem);
			if (!dateShare) {
				uni.showToast({ title: '分享信息不完整，请稍后重试', icon: 'none' });
				return;
			}
			const query = [
				`userId=${encodeURIComponent(dateShare.userId)}`,
				`date=${encodeURIComponent(dateShare.date)}`,
				`title=${encodeURIComponent(dateShare.title)}`
			];
			if (dateShare.newCount) query.push(`newCount=${encodeURIComponent(dateShare.newCount)}`);
			if (dateShare.hotCount) query.push(`hotCount=${encodeURIComponent(dateShare.hotCount)}`);
			if (dateShare.shopLink) query.push(`shopLink=${encodeURIComponent(dateShare.shopLink)}`);
			query.push('from=share');
			let imageUrl = dateShare.imageUrl;
			try {
				// - 与小程序同款封面：把时间组前几件商品合成卡片封面
				const cover = await this.generateGroupShareCover(shareItem && shareItem.coverUrls);
				if (cover) imageUrl = cover;
			} catch (error) {
				console.warn('[商品时间轴] 分享封面合成失败，改用商品首图', error);
			}
			try {
				await shareMiniProgramToWeChatFriend({
					title: dateShare.shareTitle,
					imageUrl,
					path: appendRefCode(`/subpages/user/dateProducts?${query.join('&')}`)
				});
			} catch (error) {
				console.error('[商品时间轴] 分享到微信失败', error);
			}
			// #endif
		},
		// 日期行分享入口：自己店铺（owner）跳“批量分享”页并预勾选该时间组，他人店铺（访客）跳“批量转存”页
		async handleGroupShare(group) {
			const context = this.context || {};
			const ownerUserId = context.ownerUserId;
			if (!ownerUserId) {
				uni.showToast({ title: '商品信息不完整，请刷新后重试', icon: 'none' });
				return;
			}
			const userId = encodeURIComponent(ownerUserId);
			if (context.isOwner === true) {
				// 弹窗列表只加载了该组的第一页商品，直接取 group.products 会漏掉后面的。
				// 这里先把该时间组补全（最多 60 个），否则批量分享页只会预勾选到已加载的那部分。
				uni.showLoading({ title: '准备中...', mask: true });
				let productIds = [];
				try {
					productIds = await this.loadGroupProductIds(group && group.date, MAX_BATCH_SHARE_SELECTION);
				} catch (error) {
					console.error('[商品时间轴] 时间组商品加载失败', error);
				} finally {
					uni.hideLoading();
				}
				if (!productIds.length) {
					uni.showToast({ title: '该时间组暂无商品', icon: 'none' });
					return;
				}
				const saved = saveBatchShareSelection({
					userId: String(ownerUserId),
					productIds
				});
				if (!saved) {
					uni.showToast({ title: '分享数据准备失败', icon: 'none' });
					return;
				}
				this.close();
				uni.navigateTo({ url: `/subpages/shop/batchShare/batchShare?userId=${userId}&prefill=1` });
				return;
			}
			// 访客批量转存：客户确认该需求先不做，保持原有口径（已加载商品）
			const groupProductIds = getTimelineGroupProductIds(group);
			if (!groupProductIds.length) {
				uni.showToast({ title: '该时间组暂无商品', icon: 'none' });
				return;
			}
			const saved = saveTimelineTransferPreselect({
				userId: String(ownerUserId),
				productIds: groupProductIds
			});
			if (!saved) {
				uni.showToast({ title: '转存数据准备失败', icon: 'none' });
				return;
			}
			this.close();
			uni.navigateTo({ url: `/subpages/shop/batchTransfer/batchTransfer?userId=${userId}&preselect=1` });
		},
		/**
		 * 拉取某个日期组的商品 id，最多 limit 个。
		 *
		 * <p>先并入弹窗已加载的该组商品（不浪费请求），不足时再按「天」模式继续翻页，
		 * 直到凑够 limit 或该组到底。按天查询带 30s 缓存，重复翻页不会重复打接口。</p>
		 *
		 * @param {String} date 日期组 yyyy-MM-dd
		 * @param {Number} limit 需要的上限
		 * @returns {Promise<Array<String>>} 商品 id 列表
		 */
		async loadGroupProductIds(date, limit) {
			const max = Math.max(1, Number(limit) || MAX_BATCH_SHARE_SELECTION);
			const ids = [];
			const seen = new Set();
			const pushProducts = list => {
				(Array.isArray(list) ? list : []).forEach(item => {
					const id = getProductId(item);
					if (!id || seen.has(id)) return;
					seen.add(id);
					ids.push(id);
				});
			};
			const loadedGroup = (this.groups || []).find(group => group && group.date === date);
			if (loadedGroup) pushProducts(loadedGroup.products);

			// 从第 1 页开始按「天」模式翻页，直到凑够 limit 或该组到底
			let page = 1;
			// 兜底页数上限：正常 60 个最多 3~4 页，防止接口异常时无限翻页
			const maxPages = page + Math.ceil(max / DEFAULT_PAGE_SIZE) + 2;
			while (ids.length < max && page <= maxPages) {
				const result = await loadProductTimelinePage({
					request: (url, params, options) => this.$get(url, params, options),
					context: { ...this.context, anchorDate: date, loadMode: 'day' },
					page,
					size: DEFAULT_PAGE_SIZE
				});
				const pageProducts = result && Array.isArray(result.products) ? result.products : [];
				if (!pageProducts.length) break;
				pushProducts(pageProducts);
				if (result && result.finished) break;
				page += 1;
			}
			return ids.slice(0, max);
		},
		getPrimaryAction(item) {
			const actions = this.getActionItems(item);
			return actions.find(action => action.key === 'transfer' || action.key === 'share') || null;
		},
		getSecondaryActions(item) {
			const primaryAction = this.getPrimaryAction(item);
			return this.getActionItems(item).filter(action => !primaryAction || action.key !== primaryAction.key);
		},
		shouldShowActions(item) {
			if (this.isDescOnly(item)) return false;
			return !!(this.getSecondaryActions(item).length || this.getPrimaryAction(item));
		},
		// 商品价格文案：口径与店铺列表一致，价格为 0 / 无值时返回空串，卡片上不渲染
		getItemPriceText(item) {
			return getTimelineDisplayPrice(item, this.isOwnerView);
		},
		// 已下架标识：店主视角下 status=2 的商品显示「已下架」
		isItemOffline(item) {
			return this.isOwnerView && !!item && Number(item.status) === 2;
		},
		emitTimelineAction(item, action) {
			if (!item || !action || !action.key) return;
			const eventName = this.context && this.context.isOwner ? 'owner-action' : 'visitor-action';
			// 操作后不关闭定位弹窗：由宿主页面执行店铺同款逻辑，弹窗保持在原位置便于连续操作；
			// 操作成功后宿主会回调 applyOwnerAction，把结果原地同步回弹窗（不重排、不跳位）。
			this.$emit(eventName, { action: action.key, item });
		},
		/**
		 * 宿主执行完店铺同款操作后，把结果同步进来，实现「商品原地静默刷新」。
		 *
		 * <p>弹窗不关闭、商品位置不变，只按商品 id 原地更新：
		 * 删除就移除该商品，补丁（置顶 / 上架下架等）就原地改字段，
		 * 操作按钮文案随之切换（置顶 ↔ 取顶、下架 ↔ 上架），无需重新拉列表。</p>
		 *
		 * @param {Object} payload { type: 'delete' | 'restore' | 'edit' | 'patch', productId, productIds, patch }
		 */
		applyOwnerAction(payload) {
			if (!payload || !this.visible) return;
			const toId = value => (value === undefined || value === null ? '' : String(value));

			if (payload.type === 'delete') {
				const rawIds = Array.isArray(payload.productIds) ? payload.productIds : [payload.productId];
				const ids = rawIds.map(toId).filter(Boolean);
				if (!ids.length) return;
				const removed = [];
				this.products = this.products.filter(item => {
					if (ids.indexOf(toId(getProductId(item))) < 0) return true;
					removed.push(item);
					return false;
				});
				// - 记下被移除的商品，删除接口失败时用它原地回滚
				if (removed.length) {
					if (!this._removedProducts) this._removedProducts = {};
					removed.forEach(item => { this._removedProducts[toId(getProductId(item))] = item; });
				}
				this.syncGroups();
				return;
			}

			if (payload.type === 'restore') {
				// - 删除失败回滚：把刚才移除的商品补回列表（已在列表里就忽略）
				const restoreId = toId(payload.productId);
				const stash = this._removedProducts || {};
				const item = stash[restoreId];
				if (!restoreId || !item) return;
				delete stash[restoreId];
				const exists = (this.products || []).some(product => toId(getProductId(product)) === restoreId);
				if (exists) return;
				this.products = mergeTimelineProducts(this.products, [item]);
				this.syncGroups();
				return;
			}

			if (payload.type === 'edit') {
				// - 编辑成功：只重拉这一个商品，原地覆盖展示内容（不重排、不跳位）
				this.refreshTimelineProduct(payload.productId);
				return;
			}

			if (payload.type === 'patch') {
				const targetId = toId(payload.productId);
				if (!targetId) return;
				const target = this.products.find(item => toId(getProductId(item)) === targetId);
				if (!target) return;
				const patch = payload.patch && typeof payload.patch === 'object' ? payload.patch : {};
				Object.keys(patch).forEach(key => this.$set(target, key, patch[key]));
				this.syncGroups();
			}
		},
		/**
		 * 编辑成功后的静默刷新：重新拉取该商品详情，原地覆盖卡片上的文案/图片/价格。
		 *
		 * <p>只替换展示字段，保留原来的时间轴归属（__timelineDate / __timelineTimestamp），
		 * 避免编辑后商品跳到别的日期组。</p>
		 *
		 * @param {String|Number} productId 商品 id
		 */
		async refreshTimelineProduct(productId) {
			const targetId = productId === undefined || productId === null ? '' : String(productId);
			if (!targetId) return;
			const target = (this.products || [])
				.find(item => String(getProductId(item) || '') === targetId);
			if (!target) return;
			try {
				const result = await this.$get(`/product/detail/${targetId}`, {}, { showLoading: false });
				if (!this.visible) return;
				const fresh = normalizeTimelineProducts([(result && result.data) || {}])[0];
				if (!fresh) return;
				['__timelineId', '__timelineDate', '__timelineTimestamp'].forEach(key => {
					if (fresh[key] !== undefined) delete fresh[key];
				});
				Object.keys(fresh).forEach(key => this.$set(target, key, fresh[key]));
				this.syncGroups();
			} catch (error) {
				console.error('[商品时间轴] 编辑后刷新商品失败', error);
			}
		},
		formatItemTime(item) {
			const timestamp = Number(item && item.__timelineTimestamp);
			if (!Number.isFinite(timestamp)) return '';
			const date = new Date(timestamp);
			return `${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`;
		},
		selectProduct(item) {
			if (!item) return;
			// - 手动点击：不亮起选中态（不更新 selectedProductId），直接跳转商品详情
			const selection = resolveTimelineProductSelection('', item);
			if (!selection.selectedProductId) return;
			this.$emit('product-tap', item);
		}
	}
};
</script>

<style scoped lang="scss" src="./ProductTimelineLocator.scss"></style>
