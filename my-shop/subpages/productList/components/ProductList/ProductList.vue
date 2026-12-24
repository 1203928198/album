<template>
	<view class="group-list" :class="[{ 'is-self': !userId }]">
		<!-- 视频/图集 tab：公共网格版式（播放/转发/加购），其余 tab 走原列表版式 -->
		<ProductMediaGrid v-if="isMediaGridMode && dynamicList.length" :list="dynamicList" :mode="mediaTab"
			@cart-tap="onAddToCart" @share-tap="handleQuickShare"></ProductMediaGrid>
		<template v-else-if="dynamicList.length">
			<!-- 核心：隐藏截帧容器（移出屏幕，看不见） -->
			<view style="position:fixed;top:-9999rpx;left:-9999rpx;width:0;height:0;overflow:hidden;">
				<video id="captureVideo" ref="captureVideo" style="width:0;height:0;" :src="tempVideoSrc" muted
					:autoplay="false"></video>
				<canvas type="2d" id="captureCanvas" canvas-id="captureCanvas"
					style="width:600px;height:600px;"></canvas>
			</view>
			<!-- 列表版式与「日期商品」页（时间组，subpages/user/dateProducts）保持一致：
			     左侧日期列（同一天只在第一件商品上显示，点击跳该时间组）+ 右侧商品行。
			     宝贝页不引入该页的「置顶横条 / 连续纯图合并行」分组，保持一物一行。 -->
			<view v-for="(group, groupIndex) in visibleDynamicList" :key="getProductItemKey(group, groupIndex)"
				class="list-style-item list-style-item--date-top"
				:id="'prod-' + (group.id || group.productId || groupIndex)"
				@tap="gotoShopDetail(group, groupIndex)">
				<view class="list-style-date-col"
					:class="{ 'list-style-date-col--empty': !isDayFirst(group, groupIndex), 'list-style-date-col--today': getListStyleDate(group).label }">
					<template v-if="isDayFirst(group, groupIndex)">
						<view class="list-style-date-entry" @tap.stop="handleListStyleDateTap(group, groupIndex)">
							<template v-if="getListStyleDate(group).label">
								<text class="list-style-date-label">{{ getListStyleDate(group).label }}</text>
								<u-icon name="arrow-right" size="22" color="#7d8491"></u-icon>
							</template>
							<template v-else>
								<view class="list-style-date-line">
									<text class="list-style-day">{{ getListStyleDate(group).day }}</text>
									<text class="list-style-month">{{ getListStyleDate(group).month }}</text>
									<u-icon name="arrow-right" size="22" color="#7d8491"></u-icon>
								</view>
							</template>
						</view>
					</template>
				</view>
				<view class="list-style-body" :class="{ 'list-style-body--date-start': isDayFirst(group, groupIndex) }">
					<!-- 有媒体：左缩略图 + 右信息列（与「日期商品」页 ListStyleMediaRow 同版式） -->
					<view v-if="getProductMediaCards(group).length || group.mainImage" class="media-row-content">
						<view class="list-style-media-row" :class="{ 'list-style-media-row--visitor': !isOwnerView }">
							<view class="list-style-media" @tap.stop="gotoShopDetail(group, groupIndex)">
								<ImageCardComponent v-if="getProductMediaCards(group).length"
									:dataList="getProductMediaCards(group)"></ImageCardComponent>
								<image v-else class="list-style-media-fallback" :src="getImageUrl(group.mainImage)"
									mode="aspectFill" lazy-load :fade-show="false"></image>
								<view v-if="isProductOffShelf(group)" class="product-off-shelf">已下架</view>
							</view>
							<view class="list-style-info" :class="{ 'list-style-info--visitor': !isOwnerView }">
								<view v-if="getListStyleTitle(group)" class="product-title"
									@tap.stop="gotoShopDetail(group, groupIndex)"
									@longpress.stop="copyText(group.name || group.description)">{{ getListStyleTitle(group) }}</view>
								<view v-if="hasVisiblePrice(group)" class="list-style-price">¥{{ getDisplayPriceText(group) }}</view>
								<view v-if="formatListStyleShareTime(group)" class="list-style-share-time">{{ formatListStyleShareTime(group) }}</view>
								<view v-if="isOwnerView" class="list-style-owner-actions" @tap.stop>
									<text class="list-style-owner-action" @tap.stop="handleDelete(group, groupIndex)">删除</text>
									<text class="list-style-owner-action" @tap.stop="handleDownload(group, groupIndex)">下载</text>
									<text v-if="group.status==1" class="list-style-owner-action"
										@tap.stop="handleTakeOff(group, groupIndex)">下架</text>
									<text v-if="group.status==2" class="list-style-owner-action"
										@tap.stop="handleTakeOn(group, groupIndex)">上架</text>
									<text class="list-style-owner-action" @tap.stop="handleSticky(group, groupIndex)">{{group.isPinned==1?'取顶':'置顶'}}</text>
									<text class="list-style-owner-action" @tap.stop="handleRefresh(group, groupIndex)">刷新</text>
									<text class="list-style-owner-action" @tap.stop="handleUpdate(group, groupIndex)">编辑</text>
									<view class="list-style-owner-share" @tap.stop>
										<QuickShareButton variant="button" :item="group" text="分享" button-class="save-btn"
											button-style="height: 44rpx; line-height: 40rpx; min-width: 80rpx; padding: 0 16rpx; margin: 0; border-radius: 24rpx; border: 2rpx solid #f1c453; color: #e6a21a; background: #fffaf0; font-size: 22rpx; box-sizing: border-box; flex-shrink: 0;"
											@click="handleQuickShare"></QuickShareButton>
									</view>
								</view>
								<view v-else class="list-style-inline-actions">
									<view class="list-style-links">
										<text class="list-style-link" @tap.stop="handleDownload(group, groupIndex)">下载</text>
									</view>
									<view class="list-style-action-right">
										<view class="list-style-btn-group"
											:class="{ 'list-style-btn-group--single': !isBuyVisible(group) }">
											<view class="list-style-transfer-btn"
												:class="{ 'list-style-transfer-btn--single': !isBuyVisible(group) }"
												@tap.stop="ontRansfer(group, groupIndex)">一键转存</view>
											<view v-if="isBuyVisible(group)" class="list-style-buy-btn"
												@tap.stop="onBuy(group, groupIndex)">购买</view>
										</view>
									</view>
								</view>
							</view>
						</view>
					</view>
					<!-- 纯文案：灰底文案卡片 + 价格 + 操作（与「日期商品」页 list-style-text-row 同版式） -->
					<view v-else class="list-style-text-row" :class="{ 'list-style-text-row--visitor': !isOwnerView }">
						<view v-if="isProductOffShelf(group)" class="product-off-shelf product-off-shelf--list-text">已下架</view>
						<view v-if="getListStyleTitle(group)" class="list-style-text-card"
							@tap.stop="gotoShopDetail(group, groupIndex)"
							@longpress.stop="copyText(group.name || group.description)">
							<view class="list-style-text-card__inner">{{ getListStyleTitle(group) }}</view>
						</view>
						<view v-if="hasVisiblePrice(group)" class="list-style-price">¥{{ getDisplayPriceText(group) }}</view>
						<view v-if="formatListStyleShareTime(group)" class="list-style-share-time">{{ formatListStyleShareTime(group) }}</view>
						<view v-if="isOwnerView" class="list-style-owner-actions" @tap.stop>
							<text class="list-style-owner-action" @tap.stop="handleDelete(group, groupIndex)">删除</text>
							<text class="list-style-owner-action" @tap.stop="handleDownload(group, groupIndex)">下载</text>
							<text v-if="group.status==1" class="list-style-owner-action"
								@tap.stop="handleTakeOff(group, groupIndex)">下架</text>
							<text v-if="group.status==2" class="list-style-owner-action"
								@tap.stop="handleTakeOn(group, groupIndex)">上架</text>
							<text class="list-style-owner-action" @tap.stop="handleSticky(group, groupIndex)">{{group.isPinned==1?'取顶':'置顶'}}</text>
							<text class="list-style-owner-action" @tap.stop="handleRefresh(group, groupIndex)">刷新</text>
							<text class="list-style-owner-action" @tap.stop="handleUpdate(group, groupIndex)">编辑</text>
							<view class="list-style-owner-share" @tap.stop>
								<QuickShareButton variant="button" :item="group" text="分享" button-class="save-btn"
									button-style="height: 44rpx; line-height: 40rpx; min-width: 80rpx; padding: 0 16rpx; margin: 0; border-radius: 24rpx; border: 2rpx solid #f1c453; color: #e6a21a; background: #fffaf0; font-size: 22rpx; box-sizing: border-box; flex-shrink: 0;"
									@click="handleQuickShare"></QuickShareButton>
							</view>
						</view>
						<view v-else class="list-style-inline-actions">
							<view class="list-style-links">
								<text class="list-style-link" @tap.stop="handleDownload(group, groupIndex)">下载</text>
							</view>
							<view class="list-style-action-right">
								<view class="list-style-btn-group"
									:class="{ 'list-style-btn-group--single': !isBuyVisible(group) }">
									<view class="list-style-transfer-btn"
										:class="{ 'list-style-transfer-btn--single': !isBuyVisible(group) }"
										@tap.stop="ontRansfer(group, groupIndex)">一键转存</view>
									<view v-if="isBuyVisible(group)" class="list-style-buy-btn"
										@tap.stop="onBuy(group, groupIndex)">购买</view>
								</view>
							</view>
						</view>
					</view>
				<!-- 商品属性面板（与时间组页同款）：分类/货号/简称/颜色/规格/重量/库存/备注，店主额外显示价格组 -->
				<ProductAttributePanel :rows="getProductAttributeRows(group)"
					:price-rows="isOwnerView ? getOwnerPriceGroupRows(group) : []" variant="list"
					@copy="copyAttributeValue"></ProductAttributePanel>
				</view>
			</view>
		</template>
		<template v-else>
			<view class="empty-container">
				<view class="empty-content">
					<view class="empty-icon">

					</view>
					<view class="empty-text">
						暂无数据
					</view>
				</view>
			</view>
		</template>

		<canvas canvas-id="shareCanvas" class="share-hidden-canvas"></canvas>
		<!-- 时间组分享封面画布：移出可视区，仅供 generateGroupShareCover 合成「该组前 N 件商品」封面 -->
		<canvas :canvas-id="shareCoverCanvasId" class="share-cover-canvas"></canvas>

		<!-- 规格选择对话框 -->

	</view>
</template>

<script>
import { getDisplayPriceText as resolveDisplayPriceText } from '@/utils/price.js';
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		formatRelativeDayPrecise,
		formatRelativeTimePrecise,
		parseSpec
	} from '@/utils/validate.js'
	import {
		normalizeImageUrl
	} from '@/utils/imageUrl.js'
	import {
		isTabBarPage
	} from '@/utils/tabBar.js';
	import {
		isShareShopSession,
		getShareShopLink,
		getShareShopUserId,
		buildShareShopUrl
	} from '@/utils/shareShopSession.js';
	import SelectSpecDialog from '@/components/SelectSpecDialog/SelectSpecDialog.vue';
	import QuickShareButton from '@/components/QuickShareButton/QuickShareButton.vue';
	import ImageCardComponent from "./ImageCardComponent.vue";
	import ProductMediaGrid from '@/components/ProductMediaGrid/ProductMediaGrid.vue';
	import ProductAttributePanel from '../ProductAttributePanel/ProductAttributePanel.vue';
	import { getProductInventoryDisplayText } from '@/utils/productInventoryDisplay.js';
	import inventoryDisplayMixin from '@/mixins/inventoryDisplayMixin.js';
	import { checkUrlMediaType, clearupImageList } from "@/utils/MediaUtil.js";
	import { resolvePinnedState, createSingleFlight } from '@/utils/productAction.js';
	// 时间组（按天）分享：分享项构造、封面素材、批量页预勾选都复用定位弹窗同款工具，避免两套口径
	import {
		normalizeProductMedia,
		buildTimelineDateGroupShareItem,
		getTimelineGroupProductIds,
		saveTimelineTransferPreselect
	} from '@/utils/productTimeline.js';
	import { MAX_BATCH_SHARE_SELECTION, saveBatchShareSelection } from '@/utils/batchShareSelection.js';
	import {
		buildShareCover,
		DEFAULT_WIDTH,
		DEFAULT_HEIGHT,
		DEFAULT_COLUMNS
	} from '@/utils/shareCover.js';
	// 商品发布/分享时间候选字段：与「日期商品」页（时间组）同口径
	const PRODUCT_PUBLISH_TIME_FIELDS = [
		'publishedAt', 'published_at', 'publishedTime', 'published_time',
		'publishTime', 'publish_time', 'releaseTime', 'release_time',
		'putTime', 'put_time', 'createTime', 'create_time',
		'createdAt', 'created_at', 'relaCreateTime', 'rela_create_time',
		'updateTime', 'update_time'
	];
	const PRODUCT_SHARE_TIME_FIELDS = [
		'lastSharedAt', 'last_shared_at', 'lastShareTime', 'last_share_time',
		'shareTime', 'share_time'
	];
	export default {
		mixins: [inventoryDisplayMixin],
		components: {
			SelectSpecDialog,
			QuickShareButton,
			ImageCardComponent,
			ProductAttributePanel,
			ProductMediaGrid
		},
		inject: {
			//reloadProductData: {},
			setShareOverlayOpen: {
				default: null
			}
		},
		props: {
			userId: { // 传递过来的店铺用户id
				default: null,
			},
			actionMore: {
				default: false,
			},
			dynamicList: {
				default: []
			},
			reloadData: {
				type: Function,
				default: () => {}
			},
			// 分组分隔线颜色（跟随当前生效风格）；不传则沿用默认浅灰线
			dividerColor: {
				type: String,
				default: ""
			},
			// 当前顶部 tab 值（all/new/video/album）：video/album 时切换为公共网格版式
			mediaTab: {
				type: String,
				default: ""
			}
		},
		onReady() {
			// 创建 video 上下文
			this.videoContext = uni.createVideoContext('myVideo', this);
		},
		data() {
			return {
				tempVideoSrc: "",
				ctx: null,
				// 时间组分享封面画布 id（节点在模板底部，移出可视区）
				shareCoverCanvasId: "productListShareCover",


				showPlayIcon: true, // 控制图标显示/隐藏
				videoContext: null,
				currentUserId: uni.getStorageSync('id'), // 当前的用户id
				uploadsrc: uploadUrl,
				tabIndex: 0,
				searchText: "",

				// Share Data
				showSharePopup: false, // 控制分享弹窗显示
				currentShareItem: null, // 当前要分享的商品
				shareImageUrl: '', // 合成的分享图
				isGeneratingShareImage: false,

				currentProduct: null, // 当前选中商品，用于规格选择对话框
				progressiveRenderCount: 0,
				progressiveRenderTimer: null,
			};
		},
		watch: {
			dynamicList: {
				handler(list, previousList) {
					this.resetProgressiveRender(list, previousList);
				},
				immediate: true,
				deep: false
			},
			showSharePopup: {
				handler(val) {
					if (this.setShareOverlayOpen) {
						this.setShareOverlayOpen(val ? {
							open: true,
							item: this.currentShareItem
						} : {
							open: false
						});
					}
					if (val) {
						this.hideBottomBar();
					} else {
						this.showBottomBar();
						this.currentShareItem = null;
					}
				}
			}
		},
		computed: {
			isMediaGridMode() {
				return this.mediaTab === 'video' || this.mediaTab === 'album';
			},
			/** 分隔线样式：父级给出风格色时覆盖，未给出时保留原样式 */
			dividerStyle() {
				const color = String(this.dividerColor || "").trim();
				return color ? { borderColor: color } : {};
			},
			visibleDynamicList() {
				// 过滤接口/分页合并可能带进来的空项：空项渲染时会取 group.id 抛
				// "Cannot read properties of undefined (reading 'id')"，并使整次 setData 失败、
				// 页面停在上一帧（表现为按钮点了没反应）。这里滤掉后，行内 item 一定存在。
				return (this.dynamicList || []).filter(Boolean).slice(0, this.progressiveRenderCount);
			},
			usePageShareOverlay() {
				return typeof this.setShareOverlayOpen === 'function';
			},
			/** 是否店铺本人视角（与模板 userId!=currentUserId 同口径） */
			isOwnerView() {
				return !!this.userId && this.userId == this.currentUserId;
			},
			/** 时间组日期行分享图标：自店→朋友圈（批量分享），他店→转发（批量转存），与定位弹窗一致 */
			groupShareIcon() {
				return this.isOwnerView ? 'moments' : 'zhuanfa';
			}
		},
		created() {
			// 商品媒体卡片解析缓存：模板每行会多次调用 getProductMediaCards，按对象引用缓存避免重复解析
			this._mediaCardsByItem = typeof WeakMap === 'function' ? new WeakMap() : null;
		},
		beforeDestroy() {
			this.clearProgressiveRenderTimer();
		},
		onReady() {
			this.ctx = uni.createCanvasContext('captureCanvas', this)
			// this.initAllCover()
		},
		methods: {
			/**
			 * 【2026-10-26 新增｜修复串店】取"属于当前店铺"的分享会话 shopLink，不属于则返回空串。
			 *
			 * 背景：分享进店会话存在 localStorage 里，可能来自**上一个访问过的店铺**。
			 *   本组件多处跳转/分享原本直接用 getShareShopLink()，不看这个 shopLink 属于哪个店铺，
			 *   于是会话里 A 店的 shopLink 会被拼到 B 店的跳转 URL 上，
			 *   目标页按 A 店查商品 → 全部 404「店铺不存在」（实测：userId=1052 配 shopLink=uv4f782y）。
			 *
			 * 判定口径（与 subpages/user/components/ProductList/ProductList.vue#getOwnerShareShopLink 一致）：
			 *   - 没有会话 shopLink → 返回 '';
			 *   - 当前没有店铺 userId（拿不到归属）→ 原样返回会话 shopLink，保持既有行为不变；
			 *   - 会话 userId 与当前店铺 userId 一致 → 返回会话 shopLink（真正的分享进店）；
			 *   - 不一致 → 返回 ''（跨店铺，不能复用）。
			 *
			 * @returns {string} 可安全用于当前店铺跳转/分享的 shopLink，可能为空串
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
			/** 时间字段解析：后端时间可能是时间戳或 "yyyy-MM-dd HH:mm:ss"，iOS 对 T/斜杠混用解析会失败 */
			normalizeProductTime(raw) {
				if (raw === undefined || raw === null || raw === '') return '';
				if (raw instanceof Date) return raw;
				if (typeof raw === 'number') {
					const time = raw < 10000000000 ? raw * 1000 : raw;
					return new Date(time);
				}
				const text = String(raw).trim();
				if (!text) return '';
				if (/^\d+$/.test(text)) {
					const num = Number(text);
					if (Number.isFinite(num)) {
						return new Date(num < 10000000000 ? num * 1000 : num);
					}
				}
				return text;
			},
			parseProductDate(raw) {
				const normalizedTime = this.normalizeProductTime(raw);
				if (!normalizedTime) return null;
				if (normalizedTime instanceof Date) {
					return Number.isNaN(normalizedTime.getTime()) ? null : normalizedTime;
				}
				const text = String(normalizedTime).trim();
				if (!text) return null;
				const hasTimezone = /(?:Z|[+-]\d{2}:?\d{2})$/i.test(text);
				if (hasTimezone) {
					const zonedDate = new Date(text);
					if (!Number.isNaN(zonedDate.getTime())) return zonedDate;
				}
				// 后端当前返回 yyyy-MM-ddTHH:mm:ss。显式按本地时间构造，避免 iOS 对 T/斜杠混用解析失败。
				const localMatch = text.match(/^(\d{4})[-/](\d{1,2})[-/](\d{1,2})(?:[T\s]+(\d{1,2})(?::(\d{1,2}))?(?::(\d{1,2})(?:\.(\d{1,3}))?)?)?$/);
				if (localMatch) {
					const [, year, month, day, hour = '0', minute = '0', second = '0', millisecond = '0'] = localMatch;
					const date = new Date(
						Number(year), Number(month) - 1, Number(day),
						Number(hour), Number(minute), Number(second),
						Number(String(millisecond).padEnd(3, '0'))
					);
					return Number.isNaN(date.getTime()) ? null : date;
				}
				const date = new Date(text);
				return !date || Number.isNaN(date.getTime()) ? null : date;
			},
			/** 商品发布时间（与「日期商品」页同一套候选字段） */
			getProductDate(item) {
				if (!item || typeof item !== 'object') return null;
				for (let i = 0; i < PRODUCT_PUBLISH_TIME_FIELDS.length; i++) {
					const date = this.parseProductDate(item[PRODUCT_PUBLISH_TIME_FIELDS[i]]);
					if (date) return date;
				}
				return null;
			},
			getProductShareDate(item) {
				if (!item || typeof item !== 'object') return null;
				for (let i = 0; i < PRODUCT_SHARE_TIME_FIELDS.length; i++) {
					const date = this.parseProductDate(item[PRODUCT_SHARE_TIME_FIELDS[i]]);
					if (date) return date;
				}
				const shareInfo = item.shareInfo || item.share_info;
				if (shareInfo && typeof shareInfo === 'object') {
					for (let i = 0; i < PRODUCT_SHARE_TIME_FIELDS.length; i++) {
						const date = this.parseProductDate(shareInfo[PRODUCT_SHARE_TIME_FIELDS[i]]);
						if (date) return date;
					}
				}
				return null;
			},
			formatProductShareRelative(item) {
				const date = this.getProductShareDate(item);
				if (!date) return '';
				const relativeText = formatRelativeTimePrecise(date);
				if (!relativeText) return '';
				return String(relativeText).replace(/发布$/, '');
			},
			/** 「xx 前分享」：与「日期商品」页同口径 */
			formatListStyleShareTime(item) {
				const relativeText = this.formatProductShareRelative(item);
				if (!relativeText) return '';
				return `${relativeText}分享`;
			},
			/** 日期列展示：今天/昨天显示文字，其余显示「日 + 月」（与「日期商品」页同版式） */
			getListStyleDate(item) {
				let d = this.getProductDate(item);
				if (!d || Number.isNaN(d.getTime())) {
					d = new Date();
				}
				const day = String(d.getDate()).padStart(2, '0');
				const month = `${String(d.getMonth() + 1).padStart(2, '0')}月`;
				const today = new Date();
				const yesterday = new Date(today.getFullYear(), today.getMonth(), today.getDate() - 1);
				const key = `${d.getFullYear()}-${d.getMonth() + 1}-${d.getDate()}`;
				const todayKey = `${today.getFullYear()}-${today.getMonth() + 1}-${today.getDate()}`;
				const yesterdayKey = `${yesterday.getFullYear()}-${yesterday.getMonth() + 1}-${yesterday.getDate()}`;
				let label = '';
				if (key === todayKey) {
					label = '今天';
				} else if (key === yesterdayKey) {
					label = '昨天';
				}
				return { day, month, label, key };
			},
			isProductOffShelf(item) {
				return !!(item && String(item.status) === '2');
			},
			normalizeListStyleVisibleText(value) {
				if (value === undefined || value === null) return '';
				const text = String(value).replace(/[\u200B-\u200D\uFEFF]/g, '').trim();
				if (!text) return '';
				if (text === '暂无商品文案' || text === '商品没有描述' || text === '无商品文案') {
					return '';
				}
				return text;
			},
			/** 商品行标题：name/description/title 去重拼接（与「日期商品」页同口径） */
			getListStyleTitle(item) {
				if (!item) return '';
				const chunks = [];
				const seen = {};
				[item.name, item.description, item.title].forEach((value) => {
					const compareText = this.normalizeListStyleVisibleText(value);
					if (!compareText || seen[compareText]) return;
					seen[compareText] = true;
					chunks.push(compareText);
				});
				return chunks.length ? chunks.join('\n') : '';
			},
			/** 日期列点击：跳转「日期商品」页（时间组），与店铺页时间组列表同行为 */
			handleListStyleDateTap(item, index) {
				if (!this.isDayFirst(item, index)) return;
				const date = this.getProductDate(item);
				if (!date || Number.isNaN(date.getTime())) return;
				const year = date.getFullYear();
				const month = String(date.getMonth() + 1).padStart(2, '0');
				const day = String(date.getDate()).padStart(2, '0');
				const dateValue = `${year}-${month}-${day}`;
				const title = `${month}/${day}`;
				const params = {
					userId: this.userId || '',
					date: dateValue,
					title
				};
				// 【修复 2026-10-26｜串店】只认属于当前店铺的会话 shopLink，
				// 避免会话里上一个店铺的 shopLink 被拼进本店跳转 URL（详见 getOwnerShareShopLink 注释）。
				const sessionLink = this.getOwnerShareShopLink();
				const url = sessionLink
					? buildShareShopUrl('/subpages/user/dateProducts', {
						...params,
						shopLink: sessionLink
					})
					: `/subpages/user/dateProducts?userId=${encodeURIComponent(params.userId)}&date=${dateValue}&title=${encodeURIComponent(title)}`;
				uni.navigateTo({
					url,
					fail: () => {
						uni.showToast({ title: '日期商品打开失败', icon: 'none' });
					}
				});
			},
			/** 同一天用同一个 key：取 getProductDate 解析出的日期（与日期列展示同口径，
			 *  遍历 PRODUCT_PUBLISH_TIME_FIELDS 全部候选字段，不只认 createTime）。
			 *  不用「今天/昨天」这类展示文案当 key，避免跨年时两个 09/16 被并成一天。 */
			dayKeyOf(item) {
				let d = this.getProductDate(item);
				if (!d || Number.isNaN(d.getTime())) {
					d = new Date();
				}
				return `${d.getFullYear()}-${d.getMonth() + 1}-${d.getDate()}`;
			},
			/** 是否是该「天」的第一个商品：日期只在这一条上显示，同一天其余商品留白。 */
			isDayFirst(item, index) {
				const list = this.visibleDynamicList || [];
				const i = Number(index);
				if (!(i > 0)) return true;
				return this.dayKeyOf(list[i - 1]) !== this.dayKeyOf(item);
			},
			/** 是否是该「天」的最后一个商品：分隔线只在组末画，同一天商品之间不画。 */
			isDayLast(item, index) {
				const list = this.visibleDynamicList || [];
				const i = Number(index);
				if (!(i < list.length - 1)) return true;
				return this.dayKeyOf(list[i + 1]) !== this.dayKeyOf(item);
			},
			clearProgressiveRenderTimer() {
				if (this.progressiveRenderTimer) {
					clearTimeout(this.progressiveRenderTimer);
					this.progressiveRenderTimer = null;
				}
			},
			getProductItemKey(item, index) {
				if (!item || typeof item !== 'object') {
					return `product-item-${index}`;
				}
				const key = item.id || item.productId || item.dynamicId || item.goodsId || item.itemId || item.code;
				return key != null && key !== '' ? `product-item-${key}` : `product-item-${index}`;
			},
			resetProgressiveRender(list, previousList) {
				this.clearProgressiveRenderTimer();
				const total = Array.isArray(list) ? list.length : 0;
				const prevList = Array.isArray(previousList) ? previousList : [];
				const prevTotal = prevList.length;
				const isAppend = prevTotal > 0 &&
					total > prevTotal &&
					prevList.every((item, index) =>
						this.getProductItemKey(item, index) === this.getProductItemKey(list[index], index)
					);
				if (isAppend) {
					this.progressiveRenderCount = total;
					return;
				}
				this.progressiveRenderCount = Math.min(12, total);
				if (this.progressiveRenderCount < total) {
					this.scheduleProgressiveRender(total);
				}
			},
			scheduleProgressiveRender(total) {
				this.progressiveRenderTimer = setTimeout(() => {
					this.progressiveRenderCount = Math.min(this.progressiveRenderCount + 12, total);
					if (this.progressiveRenderCount < total) {
						this.scheduleProgressiveRender(total);
					} else {
						this.progressiveRenderTimer = null;
					}
				}, 40);
			},
			// 获取视频首帧封面图（核心方法）
			getVideoCoverUrl(videoUrl) {

				console.log(videoUrl + '?x-oss-process=video/snapshot,t_1000,w_0,h_0,f_jpg')
				// 方案1：后端生成首帧图，接口直接返回（推荐，最稳定）
				return videoUrl + '?x-oss-process=video/snapshot,t_1000,w_0,h_0,f_jpg'

				// 方案2：前端用视频第一帧作为封面（UniApp App端支持）
				// 这里替换为你后端生成的首帧图URL，或者用OSS等云服务的视频截帧功能
				// return videoUrl.replace('.mp4', '_cover.jpg') // 示例：视频名+_cover.jpg
			},
			// 纯前端：获取视频第一帧（无后端）
			getVideoFirstFrame(videoUrl) {
				console.log('99999999999988888888888')
				console.log(videoUrl)
				return new Promise(resolve => {
					this.tempVideoSrc = videoUrl
					let videoCtx = uni.createVideoContext('captureVideo', this)

					// 跳到0.5秒截帧
					videoCtx.seek(1.5)

					setTimeout(() => {
						// 绘制到canvas
						this.ctx.drawImage("#captureVideo", 0, 0, 600, 600)
						this.ctx.draw(false, () => {
							// canvas转图片临时路径
							uni.canvasToTempFilePath({
								canvasId: "captureCanvas",
								width: 600,
								height: 600,
								destWidth: 600,
								destHeight: 600,
								fileType: "jpg",
								success: (res) => {
									console.log('chengg')
									console.log(res)
									resolve(res.tempFilePath)
								},
								fail: () => {
									// 截帧失败兜底：用默认封面
									// 注意：static 下实际存在的是 default_video_cover.jpg，
									// 原引用的 .png 不存在（404 → 破损图），此处按真实文件名修正。
									resolve("/static/default_video_cover.jpg")
								}
							})
						})
					}, 800)
				})
			},
			copyText(text) {
				if (!text) {
					uni.showToast({
						title: '无内容可复制',
						icon: 'none'
					});
					return;
				}
				uni.setClipboardData({
					data: text,
					success: () => {
						uni.showToast({
							title: '文案已复制',
							icon: 'success'
						});
					},
					fail: () => {
						uni.showToast({
							title: '复制失败',
							icon: 'none'
						});
					}
				});
			},
			// 点击图标播放
			tapPlay() {
				this.videoContext.play();
			},
			// 监听视频播放事件
			onVideoPlay() {
				this.showPlayIcon = false;
			},
			// 监听视频暂停事件
			onVideoPause() {
				this.showPlayIcon = true;
			},
			// 监听视频播放结束事件
			onVideoEnded() {
				this.showPlayIcon = true;
			},
			isVideoUrl(url) {
				if (!url) return false;
				const u = url.toLowerCase();
				return u.endsWith('.mp4') || u.endsWith('.mov') || u.endsWith('.avi') || u.includes('/video/');
			},

			getDisplayPrice(item) {
				const tryParseNumber = (val) => {
					if (val === undefined || val === null) return null;
					if (typeof val === 'number') return Number.isFinite(val) ? val : null;
					const str = String(val).trim();
					if (!str) return null;
					const match = str.match(/[0-9]+(\.[0-9]+)?/);
					if (!match) return null;
					const n = Number(match[0]);
					return Number.isFinite(n) ? n : null;
				};

				const text = this.getDisplayPriceText(item);
				if (!text) return 0;

				const n1 = tryParseNumber(item.displayPriceNum);
				if (n1 !== null && n1 > 0) return n1;
				const n2 = tryParseNumber(item.priceNum);
				if (n2 !== null && n2 > 0) return n2;
				const n3 = tryParseNumber(text);
				if (n3 !== null && n3 > 0) return n3;
				return 0;
			},

			getDisplayPriceText(item) {
				if (!item) return '';
				if (Object.prototype.hasOwnProperty.call(item, 'displayPrice')) return resolveDisplayPriceText(item, { respectVisibility: true });
				const isOwnerView = !this.userId || String(this.userId) === String(this.currentUserId);
				if (!isOwnerView) {
					const direct = this.extractPriceText(item.displayPrice);
					if (direct) return direct;
				}

				const priorityFields = ['price', 'price2', 'price3', 'price4'];
				for (const field of priorityFields) {
					const text = this.extractPriceText(item[field]);
					if (this.isPositivePriceText(text)) return text;
				}

				const rangeText = this.getPriceRangeFromSpecDetails(item.specDetailList, priorityFields);
				if (rangeText) return rangeText;

				if (!isOwnerView) {
					const fallback = this.extractPriceText(item.price);
					if (fallback) return fallback;
				}
				const direct = this.extractPriceText(item.displayPrice);
				return direct || '';
			},

			hasVisiblePrice(item) {
				return !!this.getDisplayPriceText(item);
			},

			extractPriceText(input) {
				if (input === undefined || input === null) return '';
				if (typeof input === 'object') {
					const v = input && input.price !== undefined ? input.price : '';
					if (typeof v === 'object') return '';
					return this.formatPriceValue(v);
				}
				return this.formatPriceValue(input);
			},
			formatPriceValue(value) {
				if (value === undefined || value === null) return '';
				const str = String(value).trim();
				if (!str) return '';
				const num = parseFloat(str);
				if (isNaN(num)) return str;
				return num.toFixed(2);
			},

			parsePriceNumbers(text) {
				if (!text) return [];
				const matches = String(text).match(/[0-9]+(\.[0-9]+)?/g);
				if (!matches) return [];
				return matches.map(s => Number(s)).filter(n => Number.isFinite(n));
			},

			isPositivePriceText(text) {
				const nums = this.parsePriceNumbers(text);
				if (nums.length === 0) return false;
				if (nums.length === 1) return nums[0] > 0;
				const min = Math.min(...nums);
				const max = Math.max(...nums);
				return min > 0 && max > 0;
			},

			formatPriceNumber(n) {
				if (!Number.isFinite(n)) return '';
				if (Number.isInteger(n)) return String(n);
				return String(Math.round(n * 100) / 100).replace(/\.0+$|(\.\d*[1-9])0+$/, '$1');
			},

			getPriceRangeFromSpecDetails(specDetailList, priorityFields) {
				let list = specDetailList;
				if (!list) return '';
				if (typeof list === 'string') {
					try {
						list = JSON.parse(list);
					} catch (e) {
						return '';
					}
				}
				if (!Array.isArray(list) || list.length === 0) return '';

				for (const field of priorityFields) {
					const values = list
						.map(d => Number(d && d[field]))
						.filter(v => Number.isFinite(v) && v > 0);
					if (values.length === 0) continue;
					const min = Math.min(...values);
					const max = Math.max(...values);
					if (min === max) return this.formatPriceNumber(min);
					const minText = this.formatPriceNumber(min);
					const maxText = this.formatPriceNumber(max);
					if (!minText || !maxText) return '';
					return `${minText}~${maxText}`;
				}
				return '';
			},
			copyAttributeValue(text) {
				if (!text) return;
				uni.setClipboardData({
					data: text,
					success: () => uni.showToast({ title: '已复制', icon: 'none' }),
					fail: () => uni.showToast({ title: '复制失败', icon: 'none' })
				});
			},
			// 商品属性行（与时间组页同口径）：分类/货号/商品简称/颜色/规格/重量/库存/备注
			getProductAttributeRows(item) {
				if (!item) return [];
				const rows = [];
				const addRow = (label, type, values, options = {}) => {
					const normalizedValues = this.normalizeListStyleValues(values);
					if (!normalizedValues.length) return;
					rows.push({ label, type, values: normalizedValues, ...options });
				};

				addRow('分类', 'chips', this.getListStyleTagValues(item));
				addRow('货号', 'text', [
					item.productCode,
					item.product_code,
					item.skuCode,
					item.sku_code
				]);
				addRow('商品简称', 'text', [item.name, item.shortName, item.short_name, item.briefName, item.simpleName]);

				const specRows = this.getListStyleSpecRows(item);
				addRow('颜色', 'chips', specRows.colors);
				addRow('规格', 'chips', specRows.specs);

				const remarkObject = item.remark && typeof item.remark === 'object' ? item.remark : {};
				const weightValue = item.weight !== undefined && item.weight !== null ? item.weight : remarkObject.weight;
				const weightNumber = Number(weightValue);
				addRow('重量', 'text', [Number.isFinite(weightNumber) && weightNumber > 0 ? `${weightNumber} kg` : '']);

				const inventoryValue = item.inventory !== undefined && item.inventory !== null
					? item.inventory
					: (item.stock !== undefined && item.stock !== null ? item.stock : remarkObject.inventory);
				const inventoryText = getProductInventoryDisplayText(item, inventoryValue, this.inventoryDisplayConfig);
				addRow('库存', 'text', [inventoryText]);

				const remarkVisibilityType = this.getFieldVisibilityType(item, 'remark');
				const remarkVisible = typeof item.remarkVisible === 'boolean'
					? item.remarkVisible
					: (this.isOwnerView || !remarkVisibilityType || remarkVisibilityType === '1');
				if (remarkVisible) {
					addRow('备注', 'text', [this.getProductRemarkText(item)], { copyable: true });
				}
				return rows;
			},
			getProductRemarkText(item) {
				if (!item) return '';
				const direct = item.remark;
				if (direct && typeof direct === 'object') {
					return direct.remark || direct.text || direct.content || '';
				}
				if (typeof direct === 'string') {
					const text = direct.trim();
					if (text.charAt(0) === '{') {
						try {
							const parsed = JSON.parse(text);
							if (parsed && typeof parsed === 'object') {
								return parsed.remark || parsed.text || parsed.content || '';
							}
						} catch (e) {}
					}
					return direct;
				}
				return item.remarkText || item.remark_text || item.note || '';
			},
			// 店主价格组：售价/拿货价/批发价/打包价/代发价 + 可见性
			getOwnerPriceGroupRows(item) {
				if (!item || !this.isOwnerView) return [];
				return [
					{ label: '售价', field: 'price' },
					{ label: '拿货价', field: 'price1' },
					{ label: '批发价', field: 'price2' },
					{ label: '打包价', field: 'price3' },
					{ label: '代发价', field: 'price4' }
				].map((definition) => {
					const value = this.getListStylePriceText(item, definition.field);
					if (!value) return null;
					const visibilityType = this.getPriceGroupVisibilityType(item, definition.field);
					const isHidden = visibilityType === '2' || visibilityType === '4';
					return {
						...definition,
						value,
						visibilityLabel: this.getPriceGroupVisibilityLabel(visibilityType),
						visibilityIcon: isHidden ? 'eye-off' : 'eye',
						visibilityColor: visibilityType === '1' ? '#2f80ed' : '#969ba5'
					};
				}).filter(Boolean);
			},
			getPriceGroupVisibilityType(item, field) {
				const type = this.getFieldVisibilityType(item, field);
				if (!type && field === 'price1') return '2';
				return type;
			},
			getFieldVisibilityType(item, field) {
				if (!item) return '';
				const fieldValue = item[field];
				const directType = fieldValue && typeof fieldValue === 'object' ? fieldValue.type : undefined;
				const flatType = item[`${field}Type`] !== undefined ? item[`${field}Type`] : item[`${field}_type`];
				const type = directType !== undefined && directType !== null ? directType : flatType;
				if (type === undefined || type === null || type === '') return '';
				return String(type);
			},
			getPriceGroupVisibilityLabel(type) {
				return {
					'1': '公开',
					'2': '私密',
					'3': '部分可见',
					'4': '不给谁看'
				}[String(type || '')] || '暂无';
			},
			getListStylePriceText(item, field) {
				if (!item) return '';
				const direct = this.extractPriceText(item[field]);
				if (this.isPositivePriceText(direct)) {
					return direct;
				}
				const rangeText = this.getPriceRangeFromSpecDetails(item.specDetailList, [field]);
				if (rangeText && this.isPositivePriceText(rangeText)) {
					return rangeText;
				}
				if (field === 'price') {
					const displayText = this.getDisplayPriceText(item);
					if (this.isPositivePriceText(displayText)) {
						return displayText;
					}
				}
				return '';
			},
			getListStyleTagValues(item) {
				const values = [];
				if (item.categoryNames) {
					values.push(...String(item.categoryNames).split(/[,，]/));
				}
				const categoryList = this.parseSpecList(item.categoryList);
				categoryList.forEach(category => {
					if (typeof category === 'string') {
						values.push(category);
					} else if (category && typeof category === 'object') {
						values.push(category.categoryName || category.name || category.title || category.label);
					}
				});
				return this.normalizeListStyleValues(values);
			},
			getListStyleSpecRows(item) {
				const specs = this.parseSpecList(item.specDetailList);
				const colors = [];
				const specValues = [];
				specs.forEach(spec => {
					if (!spec || typeof spec !== 'object') return;
					const ruleValue = spec.specValue || spec.ruleValue || spec.size || spec.sizeName || spec.spec || '';
					const colorValue = spec.subSpecValue || spec.color || spec.colorName || spec.subSpec || '';
					const specName = String(spec.specName || '').trim();
					const subSpecName = String(spec.subSpecName || '').trim();

					if (specName.indexOf('颜色') !== -1) {
						colors.push(ruleValue);
						specValues.push(colorValue);
					} else if (subSpecName.indexOf('颜色') !== -1) {
						colors.push(colorValue);
						specValues.push(ruleValue);
					} else {
						colors.push(colorValue);
						specValues.push(ruleValue);
					}
				});
				return {
					colors: this.normalizeListStyleValues(colors),
					specs: this.normalizeListStyleValues(specValues)
				};
			},
			normalizeListStyleValues(values) {
				const result = [];
				const seen = {};
				const emptyTokens = ['null', 'undefined', '默认', '默认规格', '默认颜色', '默认分类', '无', '暂无', '未分类', '请选择'];
				(values || []).forEach(value => {
					const text = this.normalizeListStyleVisibleText(value);
					if (!text || emptyTokens.indexOf(text) !== -1) return;
					if (seen[text]) return;
					seen[text] = true;
					result.push(text);
				});
				return result;
			},
			/** 微信端 v-for 里的对象事件参数是经 key 反查列表项拿到的（编译产物 data-event-opts 的 $0 路径），
			 *  列表刷新/加载瞬间反查会失败并得到 undefined，点按钮就报
			 *  "Cannot read properties of undefined (reading 'id')"。
			 *  这里统一用 v-for 的 index 兜底取回当前行商品（与 DynamicList.toDynamicDetail 同口径）。 */
			resolveRowProduct(item, groupIndex) {
				if (item && typeof item === 'object') return item;
				const list = this.visibleDynamicList || [];
				const index = Number(groupIndex);
				return index >= 0 && index < list.length ? list[index] : null;
			},
			/** 店铺本人操作商品后通知宿主页就地更新列表（与店铺页组件同口径）。
			 *  宿主页只做数组内 splice，不整表重建，所以列表会立刻反映变化而滚动位置不动。 */
			notifyOwnerProductAction(payload) {
				if (!payload || !payload.type) return;
				this.$emit('owner-product-action', payload);
			},
			gotoShopDetail(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				console.log('[商品ID]', item && item.id);
				// 【修复 2026-10-26｜串店】同上：只带属于当前店铺的会话 shopLink
				const sessionLink = this.getOwnerShareShopLink();
				const url = sessionLink
					? buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
						id: item.id,
						userId: this.userId || '',
						shopLink: sessionLink
					})
					: `/subpages/shop/productDetail/productDetail?id=${item.id}`;
				uni.navigateTo({
					url,
				});
			},
			parseSpecList(specList) {
				return parseSpec(specList)
			},
			formatTime(updateTime) {
				return formatRelativeDayPrecise(updateTime);
			},
			handleUpdate(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				uni.navigateTo({
					url: `/subpages/shop/addProduct/addProduct?id=${item.id}&from=shopHome`,
				});
			},
			handleDelete(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				uni.showModal({
					title: "提示",
					content: "确定要删除该商品吗？",
					success: async (res) => {
						if (res.confirm) {
							const result = await this.$post(
								`/product/delete/${item.id}`, {}, {
									showLoading: false,
								}
							);
							console.log('resultresult', result)
							if (result.success) {
								uni.showToast({
									title: result.message || "删除成功",
									icon: "success",
								});
								// 通知宿主页就地移除该商品（不整表重建，滚动位置不动）
								this.notifyOwnerProductAction({
									type: "delete",
									productId: item.id || item.productId
								});
							} else {
								uni.showToast({
									title: result.message || "删除失败",
									icon: "none",
								});
							}
						}
					},
				});
			},
			async handleSticky(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				if (!this._pinFlight) this._pinFlight = createSingleFlight();
				// 后端 /pin 是 toggle 语义：连点会把状态来回切，且提示按点击瞬间的快照算，
				// 快照过期后就会冒出与实际不符的"取顶成功"。同一商品在途的请求直接忽略。
				await this._pinFlight(item.id, async () => {
					const wasPinned = item.isPinned == 1;
					try {
						const result = await this.$post(
							`/product/${item.id}/pin`, {}, {
								showLoading: false,
							}
						);
						if (result && result.success) {
							// 以服务端回写的真实状态为准，避免连点后本地快照过期造成状态/提示错位
							const nextPinned = resolvePinnedState(result, wasPinned ? 0 : 1);
							this.$set(item, 'isPinned', nextPinned);
							uni.showToast({
								title: nextPinned === 1 ? '置顶成功' : '取顶成功',
								icon: "success",
							});
							// 通知宿主页就地更新置顶状态与排序：置顶排最前，取顶回到置顶区之后
							this.notifyOwnerProductAction({
								type: "patch",
								productId: item.id || item.productId,
								patch: {
									isPinned: nextPinned
								},
								moveToTop: nextPinned === 1
							});
						} else {
							uni.showToast({
								title: (result && result.message) || "置顶失败",
								icon: "none",
							});
						}
					} catch (error) {
						console.error('[商品操作] 置顶失败', error);
						uni.showToast({ title: "置顶失败，请稍后重试", icon: "none" });
					}
				});
			},
			handleTakeOff(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				uni.showModal({
					title: "提示",
					content: "确定要下架该商品吗？",
					success: async (res) => {
						if (res.confirm) {
							const result = await this.$post(
								`/product/${item.id}/unpublish`, {}, {
									showLoading: false,
								}
							);
							console.log('resultresult', result)
							if (result.success) {
								uni.showToast({
									title: result.message || "下架成功",
									icon: "success",
								});
								// 通知宿主页就地更新状态
								this.notifyOwnerProductAction({
									type: "patch",
									productId: item.id || item.productId,
									patch: {
										status: 2
									}
								});
							} else {
								uni.showToast({
									title: result.message || "下架失败",
									icon: "none",
								});
							}
						}
					},
				});
			},
			async resolveRemoteImageToTempPath(remoteUrl, options = {}) {
				const {
					showFallbackToast = true
				} = options;
				const normalized = String(remoteUrl || '').trim();
				if (!normalized) return null;

				const directDownload = () =>
					new Promise((resolve, reject) => {
						uni.downloadFile({
							url: normalized,
							success: (res) => {
								if (res.statusCode === 200 && res.tempFilePath) {
									resolve(res.tempFilePath);
								} else {
									reject(new Error('downloadFile bad status'));
								}
							},
							fail: reject
						});
					});

				try {
					return await directDownload();
				} catch (e) {

					// 非本域或未配置 downloadFile 合法域名时走 服务端拉取
					try {
						const result = await this.$image.uploadFromUrl(normalized, 'images/product', 3, false, { showLoading: false });
						if (result && result.code === 200 && result.data) {
							const filePathOrUrl =
								result.data.filePath ?? result.data.path ?? result.data.url ?? '';
							if (filePathOrUrl) {
								const ourUrl = this.getImageUrl(filePathOrUrl);
								if (ourUrl) {
									return await new Promise((resolve, reject) => {
										uni.downloadFile({
											url: ourUrl,
											success: (sres) => {
												if (sres.statusCode === 200 && sres.tempFilePath) {
													resolve(sres.tempFilePath);
												} else {
													reject(new Error('downloadFile bad status'));
												}
											},
											fail: reject
										});
									});
								}
							}
						}
					} catch (e2) {
						console.error('resolveRemoteImageToTempPath uploadFromUrl:', e2);
					}
				}

				// #ifdef H5
				try {
					if (showFallbackToast) {
						if (typeof window !== 'undefined' && window.open) {
							window.open(normalized, '_blank');
						}
						uni.showToast({
							title: '已在新标签页打开图片，可右键另存为',
							icon: 'none',
							duration: 3000
						});
					}
				} catch (e3) {}
				return false;
				// #endif

				// #ifndef H5
				try {
					uni.setClipboardData({
						data: normalized
					});
				} catch (e3) {}
				if (showFallbackToast) {
					uni.showToast({
						title: '图片链接已复制，请在系统浏览器中打开保存',
						icon: 'none',
						duration: 3500
					});
				}
				return false;
				// #endif
			},
			handleDownload(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				const images = this.parseSpecList(item.imageList).slice();
				if (!images || images.length === 0) {
					uni.showToast({
						title: '暂无图片',
						icon: 'none'
					});
					return;
				}

				clearupImageList(images)

				const total = images.length;
				let successCount = 0;
				uni.showLoading({
					title: `正在下载 0/${total}`,
					mask: false
				});

				Promise.resolve()
					.then(async () => {
						for (let i = 0; i < total; i++) {
							uni.showLoading({
								title: `正在下载 ${i + 1}/${total}`,
								mask: false
							});

							const imageUrl = this.getImageUrl(images[i]);
							if (!imageUrl) continue;

							try {
								const tempPath = await this.resolveRemoteImageToTempPath(imageUrl, {
									showFallbackToast: false
								});
								if (tempPath === false) {
									fallbackCount++;
									fallbackUrls.push(imageUrl);
									continue;
								}
								if (!tempPath) continue;

								// 视频
								if (checkUrlMediaType(tempPath) === 'video') {
									await uni.saveVideoToPhotosAlbum({
										filePath: tempPath
									});

								// 图片
								} else if (checkUrlMediaType(tempPath) === 'image') {
									await uni.saveImageToPhotosAlbum({
										filePath: tempPath
									});
								} else {
									throw Error("文件类型不支持保存，请检查：" + tempPath)
								}

								successCount++;
							} catch (err) {
								console.error(`下载第${i + 1}张图片失败:`, err);
							}
						}
					})
					.finally(() => {
						uni.hideLoading();
						if (successCount > 0) {
							uni.showToast({
								title: `已保存${successCount}张图片`,
								icon: 'success',
								duration: 2000
							});
						} else {
							uni.showToast({
								title: '下载失败',
								icon: 'none'
							});
						}
					});

					// 延迟 0.5s 复制描述内容
					setTimeout(() => {
						this.copyText(item.description)
					}, 500)
			},
			handleTakeOn(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				uni.showModal({
					title: "提示",
					content: "确定要上架该商品吗？",
					success: async (res) => {
						if (res.confirm) {
							const result = await this.$post(
								`/product/${item.id}/publish`, {}, {
									showLoading: false,
								}
							);
							console.log('resultresult', result)
							if (result.success) {
								uni.showToast({
									title: result.message || "上架成功",
									icon: "success",
								});
								// 通知宿主页就地更新状态
								this.notifyOwnerProductAction({
									type: "patch",
									productId: item.id || item.productId,
									patch: {
										status: 1
									}
								});
							} else {
								uni.showToast({
									title: result.message || "上架失败",
									icon: "none",
								});
							}
						}
					},
				});
			},
			async handleRefresh(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				try {
					const result = await this.$post(
						`/product/${item.id}/refresh`, {}, {
							showLoading: false,
						}
					);
					console.log('刷新结果', result)
					if (result.success) {
						uni.showToast({
							title: result.message || "刷新成功",
							icon: "success",
						});
						// 通知宿主页就地更新刷新时间（原地刷新：不动顺序，所以位置不动）
						const now = Date.now();
						this.$set(item, "updateTime", now);
						this.$set(item, "update_time", now);
						this.$set(item, "relaCreateTime", now);
						this.$set(item, "rela_create_time", now);
						this.notifyOwnerProductAction({
							type: "refresh",
							productId: item.id || item.productId,
							patch: {
								updateTime: now,
								update_time: now,
								relaCreateTime: now,
								rela_create_time: now
							}
						});
					} else {
						uni.showToast({
							title: result.message || "刷新失败",
							icon: "none",
						});
					}
				} catch (error) {
					console.error('刷新商品失败', error);
					uni.showToast({
						title: "刷新失败",
						icon: "none",
					});
				}
			},
			handleMore(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				uni.showActionSheet({
					itemList: ["删除", "下架", "置顶", "刷新", "编辑"],
					success: ({
						tapIndex
					}) => {
						switch (tapIndex) {
							case 0:
								this.handleDelete(item);
								break;
							case 1:
								this.handleTakeOff(item);
								break;
							case 2:
								this.handleSticky(item);
								break;
							case 3:
								this.handleRefresh(item);
								break;
							case 4:
								this.handleUpdate(item);
								break;
							default:
								break;
						}
					},
				});
			},
			onCart(item) {
				uni.showToast({
					title: "加入购物车: " + item.title,
					icon: "none",
				});
			},
			onAddToCart(item) {
				console.log('[添加购物车] 商品:', item);
				const productItem = JSON.parse(JSON.stringify(item));
				productItem.selectedColor = null;
				productItem.selectedSize = null;
				if (!productItem.specDetailList) {
					const defaultSpecDetailList = [{
						specValue: "默认",
						subSpecValue: "默认",
						price: productItem.displayPrice || productItem.price || 0,
						stock: productItem.inventory || 999,
						image: []
					}];
					productItem.specDetailList = JSON.stringify(defaultSpecDetailList);
				} else {
					if (Array.isArray(productItem.specDetailList)) {
						productItem.specDetailList = productItem.specDetailList.map(spec => ({
							...spec,
							image: Array.isArray(spec.image) ? spec.image : []
						}));
						productItem.specDetailList = JSON.stringify(productItem.specDetailList);
					} else if (typeof productItem.specDetailList !== 'string') {
						const defaultSpecDetailList = [{
							specValue: "默认",
							subSpecValue: "默认",
							price: productItem.displayPrice || productItem.price || 0,
							stock: productItem.inventory || 999,
							image: []
						}];
						productItem.specDetailList = JSON.stringify(defaultSpecDetailList);
					}
				}

				this.currentProduct = productItem;
				this.$emit("open-spec", { item: productItem, mode: "cart" });
			},
			handleAddToCartSuccess(productData) {
				console.log('[添加购物车] 成功:', productData);
			},
			getImageUrl(img) {
				if (!img) return '';
				if (typeof img === 'object' && !Array.isArray(img)) {
					img = img.fileType === 'video'
						? (img.filePath ?? img.fileUrl ?? img.path ?? img.url ?? img.src ?? '')
						: (img.url ?? img.src ?? img.path ?? img.filePath ?? img.image ?? img.img ?? img.coverUrl ?? img.thumbUrl ?? img.fileUrl ?? '');
				}
				return img ? normalizeImageUrl(img, this.uploadsrc) : '';
			},
			getListThumbUrl(img) {
				const url = this.getImageUrl(img);
				if (!url) return '';
				if (url.includes('.myqcloud.com/') || url.includes('.cos.')) {
					return url.split('?')[0] + '?imageMogr2/thumbnail/400x/format/webp/quality/80';
				}
				return url;
			},
			getAvatarUrl(avatarName) {
				return avatarName ? normalizeImageUrl(avatarName, this.uploadsrc) :
					'https://qaw.wwyxc.xyz/api/files/images/public/avatar.png';
			},

			// --- 时间组（同一天）分享：与定位弹窗日期行同口径 ---

			/** 该日期组「已加载」的商品（宝贝页按 createTime 分天，分组口径与列表日期行一致） */
			getDayGroupProducts(dayKey) {
				return (this.dynamicList || []).filter((item) => item && this.dayKeyOf(item) === dayKey);
			},
			/** 拼出 buildTimelineDateGroupShareItem 需要的分组形状（补上归一化媒体 __timelineMedia） */
			buildDayGroup(item) {
				const dayKey = this.dayKeyOf(item);
				return {
					date: dayKey,
					products: this.getDayGroupProducts(dayKey).map((product) => ({
						...product,
						__timelineMedia: normalizeProductMedia(product)
					}))
				};
			},
			getDayGroupShareContext() {
				return {
					ownerUserId: this.userId,
					// 【修复 2026-10-26｜串店】分享上下文里的 shopLink 同样只认属于当前店铺的会话值，
					// 否则分享出去的卡片会指向上一个访问过的店铺。
					shopLink: this.getOwnerShareShopLink()
				};
			},
			/** 微信转发按钮的 data-item；日期非法（createTime 缺失）时为 null，宿主页会退回店铺分享 */
			getDayGroupShareItem(item) {
				return buildTimelineDateGroupShareItem(this.buildDayGroup(item), this.getDayGroupShareContext());
			},
			/** 供宿主页 onShareAppMessage 异步合成「时间组前 N 件商品」封面 */
			generateGroupShareCover(urls) {
				return buildShareCover({
					canvasId: this.shareCoverCanvasId,
					scope: this,
					// 素材是后端返回的原始路径，先补全域名再交给 canvas 下载
					urls: (Array.isArray(urls) ? urls : [])
						.map((url) => normalizeImageUrl(url, this.uploadsrc) || url)
						.filter(Boolean),
					width: DEFAULT_WIDTH,
					height: DEFAULT_HEIGHT,
					columns: DEFAULT_COLUMNS
				});
			},
			/** 日期行分享入口：自店跳批量分享页、他店跳批量转存页，并预勾选该时间组商品 */
			handleDayGroupShare(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				const ownerUserId = this.userId;
				if (!ownerUserId) {
					uni.showToast({ title: '商品信息不完整，请刷新后重试', icon: 'none' });
					return;
				}
				// 与定位弹窗访客口径一致：只用当前已加载的该组商品，不额外拉全当天
				const productIds = getTimelineGroupProductIds(this.buildDayGroup(item));
				if (!productIds.length) {
					uni.showToast({ title: '该时间组暂无商品', icon: 'none' });
					return;
				}
				const userId = encodeURIComponent(ownerUserId);
				if (this.isOwnerView) {
					const saved = saveBatchShareSelection({
						userId: String(ownerUserId),
						productIds: productIds.slice(0, MAX_BATCH_SHARE_SELECTION)
					});
					if (!saved) {
						uni.showToast({ title: '分享数据准备失败', icon: 'none' });
						return;
					}
					uni.navigateTo({ url: `/subpages/shop/batchShare/batchShare?userId=${userId}&prefill=1` });
					return;
				}
				const saved = saveTimelineTransferPreselect({
					userId: String(ownerUserId),
					productIds
				});
				if (!saved) {
					uni.showToast({ title: '转存数据准备失败', icon: 'none' });
					return;
				}
				uni.navigateTo({ url: `/subpages/shop/batchTransfer/batchTransfer?userId=${userId}&preselect=1` });
			},

			// --- Share & Poster Logic Synced from DynamicList.vue ---

			async handleQuickShare(item) {
				// 检查登录状态
				const token = uni.getStorageSync('token');
				if (!token && !isShareShopSession()) {
					uni.showToast({
						title: '请先登录',
						icon: 'none'
					});
					return;
				}

				this.currentShareItem = item;
				this.shareImageUrl = ''; // 重置
				this.showSharePopup = true;
				this.generateShareImage(item);
			},

			closeSharePopup() {
				if (this.setShareOverlayOpen) this.setShareOverlayOpen({
					open: false
				});
				this.showSharePopup = false;
			},

			onSharePopupClose() {
				this.showSharePopup = false;
			},

			hideBottomBar() {
				if (!isTabBarPage()) return;
				try {
					if (typeof uni.hideTabBar === 'function') {
						uni.hideTabBar({
							animation: true
						});
					}
				} catch (e) {}
			},

			showBottomBar() {
				if (!isTabBarPage()) return;
				try {
					if (typeof uni.showTabBar === 'function') {
						uni.showTabBar({
							animation: true
						});
					}
				} catch (e) {}
			},

			prepareShareData() {
				if (!this.currentShareItem) return null;
				const images = this.parseSpecList(this.currentShareItem.imageList);
				let imageUrl = images && images.length > 0 ? this.getImageUrl(images[0]) : '/static/share.jpg';
				// 如果有合成的带价格的分享图，优先使用
				if (this.shareImageUrl) {
					imageUrl = this.shareImageUrl;
				}

				// 【修复 2026-10-26｜串店】分享路径里的 shopLink 只认属于当前店铺的会话值，
				// 否则转发出去的卡片会指向另一个店铺。为空时 buildShareShopUrl 只带 userId，行为安全。
				const path = buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
					id: this.currentShareItem.id,
					userId: this.userId || '',
					shopLink: this.getOwnerShareShopLink()
				});
				const priceText = this.hasVisiblePrice(this.currentShareItem) ? this.getDisplayPriceText(this
					.currentShareItem) : '';
				const title = priceText ? `【￥${priceText}】${this.currentShareItem.name || '商品分享'}` : (this.currentShareItem
					.name || '商品分享');
				return {
					title,
					desc: this.currentShareItem.description || '分享一个好商品',
					imageUrl,
					path
				};
			},
			isBuyVisible(item) {
				return this.userId != this.currentUserId && this.hasVisiblePrice(item);
			},
			isSingleAction(item) {
				return !this.isBuyVisible(item);
			},

			async generateShareImage(item) {
				if (this.isGeneratingShareImage) return;
				this.isGeneratingShareImage = true;
				try {
					const images = this.parseSpecList(item.imageList);
					const rawImageUrl = images && images.length > 0 ? this.getImageUrl(images[0]) : '';
					if (!rawImageUrl) {
						this.isGeneratingShareImage = false;
						return;
					}

					// 画布尺寸 500x400 (5:4 比例，微信分享卡片标准)
					const canvasW = 500;
					const canvasH = 400;
					// 底部预留高度给价格
					const footerH = 80;
					// 图片区域高度
					const imageH = canvasH - footerH;

					const ctx = uni.createCanvasContext('shareCanvas', this);

					// 1. 绘制白色背景
					ctx.setFillStyle('#ffffff');
					ctx.fillRect(0, 0, canvasW, canvasH);

					// 2. 绘制图片 (Aspect Fill 填充到上方区域)
					const imgInfo = await this.getImageInfo(rawImageUrl);
					// 计算裁剪以填充图片区域
					const imgRatio = imgInfo.width / imgInfo.height;
					const targetRatio = canvasW / imageH;

					let sWidth, sHeight, sx, sy;
					if (imgRatio > targetRatio) {
						sHeight = imgInfo.height;
						sWidth = sHeight * targetRatio;
						sy = 0;
						sx = (imgInfo.width - sWidth) / 2;
					} else {
						sWidth = imgInfo.width;
						sHeight = sWidth / targetRatio;
						sx = 0;
						sy = (imgInfo.height - sHeight) / 2;
					}

					ctx.drawImage(imgInfo.path, sx, sy, sWidth, sHeight, 0, 0, canvasW, imageH);

					// 3. 绘制价格标签 (底部区域)
					if (this.hasVisiblePrice(item)) {
						const priceText = `¥${this.getDisplayPriceText(item)}`;

						// 绘制价格文字
						ctx.setFillStyle('#e64340'); // 红色
						ctx.setFontSize(40);
						ctx.font = 'bold 40px sans-serif';

						// 垂直居中
						ctx.fillText(priceText, 20, imageH + 55);
					}

					// 绘制完成
					ctx.draw(false, () => {
						setTimeout(() => {
							uni.canvasToTempFilePath({
								canvasId: 'shareCanvas',
								width: canvasW,
								height: canvasH,
								destWidth: canvasW,
								destHeight: canvasH,
								success: (res) => {
									console.log('分享图生成成功:', res.tempFilePath);
									this.shareImageUrl = res.tempFilePath;
									// 将生成的图片路径写入 item，以便父页面 onShareAppMessage 获取
									this.$set(item, 'shareImage', res.tempFilePath);
									if (this.currentShareItem && this.currentShareItem
										.id === item.id) {
										this.$set(this.currentShareItem, 'shareImage', res
											.tempFilePath);
									}
									this.isGeneratingShareImage = false;
								},
								fail: (err) => {
									console.error('分享图生成失败:', err);
									this.isGeneratingShareImage = false;
								}
							}, this);
						}, 200);
					});

				} catch (e) {
					console.error('生成分享图异常:', e);
					this.isGeneratingShareImage = false;
				}
			},

			saveImageToAlbum(url) {
				return new Promise((resolve, reject) => {
					uni.getImageInfo({
						src: url,
						success: (info) => {
							uni.saveImageToPhotosAlbum({
								filePath: info.path,
								success: () => resolve(),
								fail: (err) => reject(err)
							});
						},
						fail: (err) => {
							uni.downloadFile({
								url: url,
								success: (res) => {
									if (res.statusCode === 200) {
										uni.saveImageToPhotosAlbum({
											filePath: res.tempFilePath,
											success: () => resolve(),
											fail: (err2) => reject(err2)
										});
									} else {
										reject(new Error('下载失败'));
									}
								},
								fail: (err2) => reject(err2)
							});
						}
					});
				});
			},

			getImageInfo(src) {
				return new Promise((resolve, reject) => {
					uni.getImageInfo({
						src,
						success: resolve,
						fail: reject
					});
				});
			},

			//  一键转存图片缓存
			normalizeMediaListInputForTransfer(value) {
				if (value === null || value === undefined) return [];
				if (Array.isArray(value)) {
					return value
						.map((item) => {
							if (!item) return '';
							if (typeof item === 'object') {
								return (item.url ?? item.src ?? item.path ?? item.filePath ?? item.image ?? item.img ??
									'').toString().trim();
							}
							return String(item).trim();
						})
						.filter(Boolean);
				}
				if (typeof value === 'object') {
					const u = value.url ?? value.src ?? value.path ?? value.filePath ?? value.image ?? value.img;
					if (!u) return [];
					return [String(u).trim()].filter(Boolean);
				}
				if (typeof value === 'string') {
					const t = value.trim();
					if (!t) return [];
					if (t.startsWith('[') || t.startsWith('{')) {
						try {
							return this.normalizeMediaListInputForTransfer(JSON.parse(t));
						} catch (e) {
							// ignore
						}
					}
					if (t.includes(',')) {
						return t.split(',').map(s => s.trim()).filter(Boolean);
					}
					return [t];
				}
				return [];
			},
			downloadToTemp(url) {
				return new Promise((resolve, reject) => {
					uni.downloadFile({
						url,
						success: (res) => {
							if (res.statusCode === 200 && res.tempFilePath) {
								resolve(res.tempFilePath);
							} else {
								reject({
									message: 'downloadFile status not 200',
									statusCode: res.statusCode
								});
							}
						},
						fail: reject,
					});
				});
			},
			async uploadMediaListForTransfer(rawList) {
				const inputList = this.normalizeMediaListInputForTransfer(rawList);
				const list = (inputList || []).filter(Boolean).slice(0, 9);
				if (!list.length) return {
					uploadedList: [],
					uploadedDocIds: []
				};

				const metaFromBatchSlotItem = (slot) => {
					if (!slot || !slot.success || !slot.data) return {
						docId: null,
						filePathOrUrl: ''
					};
					const upRes = slot.data;
					const d = upRes.data;
					let first = null;
					if (Array.isArray(d) && d[0]) first = d[0];
					else if (d && d.data && Array.isArray(d.data) && d.data[0]) first = d.data[0];
					else if (d && typeof d === 'object' && !Array.isArray(d) && (d.docId || d.fileUrl || d
							.filePath)) first = d;
					if (!first) return {
						docId: null,
						filePathOrUrl: ''
					};
					const docId = first.docId ?? first.id ?? null;
					const filePathOrUrl = first.filePath ?? first.fileUrl ?? first.path ?? first.url ?? '';
					return {
						docId,
						filePathOrUrl
					};
				};

				const rows = await Promise.all(
					list.map(async (raw, index) => {
						const normalizedUrl = this.getImageUrl(raw);
						if (!normalizedUrl || typeof normalizedUrl !== 'string') return {
							index,
							skip: true
						};
						const trimmed = normalizedUrl.trim();
						if (!trimmed) return {
							index,
							skip: true
						};
						let temp = null;
						try {
							temp = await this.downloadToTemp(trimmed);
						} catch (e) {}
						return {
							index,
							trimmed,
							temp,
							skip: false
						};
					})
				);

				const slotResults = new Map();

				const noTemp = rows.filter((r) => !r.skip && !r.temp);
				await Promise.all(
					noTemp.map(async (r) => {
						try {
							const result = await this.$image.uploadFromUrl(r.trimmed, 'images/product', 3);
							if (result && result.code === 200 && result.data) {
								const docId = result.data.docId ?? result.data.id ?? null;
								const filePathOrUrl =
									result.data.filePath ??
									result.data.path ??
									result.data.fileUrl ??
									result.data.url ??
									'';
								const n = Number(docId);
								if (Number.isFinite(n) && n > 0 && filePathOrUrl) {
									slotResults.set(r.index, {
										n,
										displayUrl: this.getImageUrl(filePathOrUrl)
									});
								}
							}
						} catch (e2) {}
					})
				);

				const tempRows = rows.filter((r) => !r.skip && r.temp);
				if (tempRows.length) {
					try {
						const batchResult = await this.$image.uploadMultiple(
							'/local-file/upload/batch',
							tempRows.map((r) => r.temp), {
								path: 'images/product',
								sourceType: 3
							}, {
								showLoading: false,
								continueOnError: true
							}
						);
						await Promise.all(
							tempRows.map(async (r, i) => {
								const slot = batchResult.data[i];
								let meta = metaFromBatchSlotItem(slot);
								const ok =
									slot &&
									slot.success &&
									Number(meta.docId) > 0 &&
									meta.filePathOrUrl;
								if (!ok) {
									try {
										const upRes = await this.$image.upload(
											'/local-file/upload/dto',
											r.temp, {
												path: 'images/product',
												sourceType: 3
											}, {
												showLoading: false
											}
										);
										if (upRes && upRes.data) {
											meta = {
												docId: upRes.data.docId ?? upRes.data.id ?? null,
												filePathOrUrl: upRes.data.fileUrl ??
													upRes.data.filePath ??
													upRes.data.path ??
													upRes.data.url ??
													'',
											};
										}
									} catch (e2) {}
								}
								const n = Number(meta.docId);
								if (Number.isFinite(n) && n > 0 && meta.filePathOrUrl) {
									slotResults.set(r.index, {
										n,
										displayUrl: this.getImageUrl(meta.filePathOrUrl)
									});
								}
							})
						);
					} catch (batchErr) {
						await Promise.all(
							tempRows.map(async (r) => {
								if (slotResults.has(r.index)) return;
								try {
									const upRes = await this.$image.upload(
										'/local-file/upload/dto',
										r.temp, {
											path: 'images/product',
											sourceType: 3
										}, {
											showLoading: false
										}
									);
									if (upRes && upRes.data) {
										const docId = upRes.data.docId ?? upRes.data.id ?? null;
										const filePathOrUrl =
											upRes.data.fileUrl ??
											upRes.data.filePath ??
											upRes.data.path ??
											upRes.data.url ??
											'';
										const n = Number(docId);
										if (Number.isFinite(n) && n > 0 && filePathOrUrl) {
											slotResults.set(r.index, {
												n,
												displayUrl: this.getImageUrl(filePathOrUrl)
											});
										}
									}
								} catch (e) {}
							})
						);
					}
				}

				const sorted = [...slotResults.entries()].sort((a, b) => a[0] - b[0]);
				const uploadedList = [];
				const uploadedDocIds = [];
				for (const [, v] of sorted) {
					uploadedDocIds.push(v.n);
					uploadedList.push(v.displayUrl);
				}

				return {
					uploadedList,
					uploadedDocIds: uploadedDocIds.filter(Boolean),
				};
			},
			async cacheTransferMediaForItem(item, opts = {}) {
				const transferId = item && item.id ? item.id : null;
				if (!transferId) return;

				const storageKey = `transferProduct_media_${transferId}`;
				const existed = uni.getStorageSync(storageKey);
				if (existed && existed.__mediaUploaded && Array.isArray(existed.imageList) && existed.imageList
					.length > 0) {
					return;
				}

				const rawImageList = item.imageList ?? item.images ?? item.image ?? item.imageUrls ?? item.picUrls ??
					'';
				const rawDetailList = item.detailList ?? item.detailImages ?? item.detailImageList ?? '';

				const silent = opts.silent === true;
				if (!silent) {
					uni.showLoading({
						title: '转存图片中...',
						mask: true
					});
				}
				try {
					const [imagesRes, detailRes] = await Promise.all([
						this.uploadMediaListForTransfer(rawImageList),
						this.uploadMediaListForTransfer(rawDetailList),
					]);

					uni.setStorageSync(storageKey, {
						imageList: imagesRes.uploadedList,
						detailList: detailRes.uploadedList,
						imageDocIds: imagesRes.uploadedDocIds,
						detailDocIds: detailRes.uploadedDocIds,
						mainImageDocId: imagesRes.uploadedDocIds && imagesRes.uploadedDocIds.length ? imagesRes
							.uploadedDocIds[0] : null,
						__mediaUploaded: true,
						__mediaUploadedAt: Date.now(),
					});
				} catch (e) {
					throw e;
				} finally {
					if (!silent) {
						uni.hideLoading();
					}
				}
			},
			async ontRansfer(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				const token = uni.getStorageSync('token');
				if (!token) {
					uni.showToast({
						title: '请先登录',
						icon: 'none'
					});
					return;
				}

				const currentUserId = uni.getStorageSync('userId') || uni.getStorageSync('id');
				const ownerId = item?.createUserId || item?.createUserID || item?.userId || item?.ownerId;
				if (ownerId && currentUserId && String(ownerId) === String(currentUserId)) {
					uni.showToast({
						title: '这是您自己的商品',
						icon: 'none'
					});
					return;
				}

				if (!item || !item.id) {
					uni.showToast({
						title: '商品信息异常',
						icon: 'none'
					});
					return;
				}

				const displayPriceText = this.getDisplayPriceText(item);
				const displayPriceNum = Number.isFinite(Number(item && item.displayPriceNum)) ?
					Number(item.displayPriceNum) :
					(Number.isFinite(Number(item && item.priceNum)) ? Number(item.priceNum) : 0);
				const displayPriceLabel = item && item.displayPriceLabel !== undefined && item.displayPriceLabel !==
					null ?
					String(item.displayPriceLabel) : '';

				const query = [
					`transferId=${encodeURIComponent(item.id)}`,
					`displayPrice=${encodeURIComponent(displayPriceText || '')}`,
					`displayPriceNum=${encodeURIComponent(displayPriceNum || 0)}`,
					`displayPriceLabel=${encodeURIComponent(displayPriceLabel || '')}`,
				].join('&');

				// this.cacheTransferMediaForItem(item, {
				// 	silent: true
				// }).catch(() => {});

				uni.navigateTo({
					url: `/subpages/shop/transferProduct/transferProduct?${query}`
				});
			},
			onBuy(item, groupIndex) {
				item = this.resolveRowProduct(item, groupIndex);
				if (!item) return;
				const productItem = JSON.parse(JSON.stringify(item || {}));
				this.currentProduct = productItem;
				this.$emit("open-spec", { item: productItem, mode: "buy" });
			},
			//根据输入的数组，计算得到一个IMG对象 list为图片list index为要获取的图片位置，location为获取封面还是原文件
			getProductMediaSource(item) {
				if (!item) return [];
				const candidates = [
					item.imageList,
					item.images,
					item.image,
					item.imageUrls,
					item.picUrls,
					item.detailList,
					item.mainImage,
					item.mainImageUrl,
					item.productImage,
					item.cover,
					item.coverUrl,
					item.videoUrl,
				];
				for (let i = 0; i < candidates.length; i++) {
					const value = candidates[i];
					if (value === undefined || value === null) continue;
					if (Array.isArray(value) && value.length) return value;
					if (typeof value === 'string') {
						const trimmed = value.trim();
						if (trimmed && trimmed !== '[]') return trimmed;
					}
				}
				return [];
			},
			getProductMediaCards(item) {
				const cache = this._mediaCardsByItem;
				if (cache && item && typeof item === 'object') {
					const cached = cache.get(item);
					if (cached) return cached;
					const cards = this.praseImageListToObjList(this.getProductMediaSource(item));
					cache.set(item, cards);
					return cards;
				}
				return this.praseImageListToObjList(this.getProductMediaSource(item));
			},
			praseImageListToObjList(listStr) {
				let list = this.parseSpecList(listStr)
				//先将数组转为对象住宿
				let result = []
				for (var i = 0; i < list.length; i++) {
					const rawItem = list[i];
					let tempUrl = this.getImageUrl(rawItem);
					if (!tempUrl) continue;
					//根据链接，先判断是否是视频
					let isVideo = this.isVideoUrl(tempUrl)
					if (isVideo) {
						//判断文件是其他人服务器的还是本地服务器的
						let coverUrl = rawItem && typeof rawItem === 'object' && !Array.isArray(rawItem)
							? this.getImageUrl(rawItem.coverUrl || rawItem.thumbUrl || rawItem.poster)
							: "";
						if (tempUrl.includes('/api/files/')) {
							// 使用视频文件 URL 作为封面图 URL，将.mp4 改为.jpg
							coverUrl = coverUrl || tempUrl.replace(/\.(mp4|mov|m4v|avi|mkv|webm)$/i, '.jpeg');
						} else if (!coverUrl) {
							//远程图片，后面紧跟着的是封面
							coverUrl = this.getVideoCoverUrl(tempUrl)
						}
						result.push({
							fileUrl: tempUrl, //文件地址
							coverUrl: coverUrl, //封面地址
							fileType: "video"
						})
					} else {
						result.push({
							fileUrl: tempUrl, //文件地址
							coverUrl: "", //封面地址
							fileType: "image"
						})
					}
				}
				return result;
			},

		},
	};
</script>

<style lang="scss" scoped>
	@import "@/style/empty.scss";

	/* 包含商品卡片的分享弹窗样式 */
	.share-popup {
		position: fixed;
		top: 0;
		left: 0;
		right: 0;
		bottom: 0;
		background-color: rgba(0, 0, 0, 0.5);
		z-index: 1000;
		display: flex;
		align-items: flex-end;
		justify-content: center;
	}

	.share-card-container {
		width: 100%;
		max-width: 750rpx;
		background-color: #fff;
		border-radius: 32rpx 32rpx 0 0;
		overflow: hidden;
		box-shadow: 0 -10rpx 30rpx rgba(0, 0, 0, 0.1);
		display: flex;
		flex-direction: column;
	}

	/* 商品卡片容器 */
	.product-card-wrapper {
		display: flex;
		justify-content: center;
		padding: 40rpx 30rpx 30rpx;
		// z-index:1000;
	}

	/* 商品卡片样式 */
	.product-card {
		width: 100%;
		max-width: 500rpx;
		background: #fff;
		border-radius: 20rpx;
		padding: 30rpx;
		// box-shadow: 0 8rpx 20rpx rgba(0, 0, 0, 0.1);
		border: 1rpx solid #f0f0f0;
		position: fixed;
		top: 30%
	}

	.product-card-header {
		// display: flex;
		align-items: center;
	}

	.product-card-image {
		width: 430rpx;
		height: 300rpx;
		border-radius: 16rpx;
		margin-top: 20rpx;
		// margin-right: 24rpx;
		background-color: #f8f8f8;
	}

	.product-card-info {
		flex: 1;
		min-width: 0;
	}

	.product-card-title {
		font-size: 30rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 12rpx;
		overflow: hidden;
		text-overflow: ellipsis;
		display: -webkit-box;
		-webkit-line-clamp: 2;
		-webkit-box-orient: vertical;
	}

	.product-card-price {
		font-size: 34rpx;
		color: #e64340;
		font-weight: bold;
		margin-bottom: 8rpx;
	}

	.product-card-desc {
		font-size: 24rpx;
		color: #666;
		line-height: 1.4;
	}

	/* 分享区域放在底部 */
	.share-actions-bottom {
		background-color: #fff;
		border-top: 1rpx solid #f0f0f0;
		padding: 0 30rpx 20rpx;
	}

	.share-title-row {
		padding: 30rpx 0 20rpx;
		text-align: center;
	}

	.share-title {
		font-size: 30rpx;
		font-weight: bold;
		color: #333;
	}

	.share-grid {
		display: grid;
		grid-template-columns: repeat(3, 1fr);
		gap: 30rpx;
		margin-bottom: 20rpx;
	}

	.share-grid-item {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
	}

	.grid-icon-wrapper {
		width: 100rpx;
		height: 100rpx;
		border-radius: 50%;
		display: flex;
		align-items: center;
		justify-content: center;
		margin-bottom: 15rpx;
		transition: transform 0.2s;
	}

	.share-grid-item:active .grid-icon-wrapper {
		transform: scale(0.95);
	}

	.grid-icon {
		width: 50rpx;
		height: 50rpx;
	}

	.grid-label {
		font-size: 24rpx;
		color: #666;
		text-align: center;
		line-height: 1.4;
	}

	/* 调整最后一个项目的位置 */
	.share-grid {
		grid-template-columns: repeat(3, 1fr);
	}

	.share-grid-item:nth-child(5) {
		grid-column: 2;
	}

	.share-cancel {
		padding: 30rpx;
		text-align: center;
		background-color: #f8f8f8;
		font-size: 32rpx;
		color: #333;
		font-weight: bold;
		border-top: 1rpx solid #e5e5e5;
		margin-top: 10rpx;
	}

	.share-cancel:active {
		background-color: #e8e8e8;
	}

	/* 响应式调整 */
	@media (max-width: 750rpx) {
		.share-grid {
			grid-template-columns: repeat(2, 1fr);
			gap: 20rpx;
		}

		.share-grid-item:nth-child(5) {
			grid-column: 1;
			grid-row: 3;
		}

		.product-card {
			padding: 20rpx;
		}

		.product-card-image {
			width: 120rpx;
			height: 120rpx;
		}

		.product-card-title {
			font-size: 28rpx;
		}

		.product-card-price {
			font-size: 32rpx;
		}
	}

	.container {
		background: #fff;
		height: 100vh;
		/* 使用100vh确保全屏高度 */
		display: flex;
		flex-direction: column;
		overflow: hidden;
		/* 容器本身不滚动 */

		/* 确保所有子元素不超出容器 */
	}

	.tab-bar-row {
		display: flex;
		flex-direction: row;
		align-items: center;
		justify-content: space-between;
		padding: 26rpx 0 30rpx 20rpx;

		.tab-bar {
			display: flex;
			align-items: center;
			font-size: 24rpx;

			.updownarrow {
				width: 16rpx;
				height: 16rpx;
				// margin-top: 5rpx;
				margin-left: 10rpx;
			}

			text {
				margin-right: 40rpx;
				color: #999;

				&.active {
					color: #267aff;
				}
			}
		}
	}

	.search-bar-icon {
		display: flex;
		align-items: center;
		background: #fff;
	}

	.search-bar-inline {
		display: flex;
		align-items: center;
		border: 2rpx solid #ddd;
		border-radius: 40rpx;
		padding: 0 20rpx;
		height: 64rpx;
		background: #fff;
		width: 120rpx;

		.search-input {
			flex: 1;
			border: none;
			outline: none;
			font-size: 30rpx;
			background: transparent;
			height: 64rpx;
		}

		.search-icon {
			width: 36rpx;
			height: 36rpx;
			background: url("https://qaw.wwyxc.xyz/api/files/images/public/search-gray.svg") no-repeat center/contain;
			// background-color: #267aff;
			// color: #000;
			margin-left: 10rpx;
			display: inline-block;
		}
	}

	.index_shop {
		width: 100%;
		height: auto;
		display: flex;
		justify-content: space-between;
		flex-wrap: wrap;
	}

	.list {
		width: 50%;
		display: flex;
		justify-content: center;
		flex-wrap: wrap;
	}

	.shop_list {
		width: 90%;
		height: auto;
		padding: 5px;
		margin: 0 auto;
		margin-top: 10px;
		background-color: #ffffff;
		border-radius: 5px;
		display: flex;
		flex-direction: column;
		align-items: flex-start;
	}

	.shop_list image {
		width: 100%;
		height: auto;
		border-radius: 5px;
	}

	.group-list {
		flex: 1;
		overflow: auto;
	}

	/* ===== 与「日期商品」页（时间组，subpages/user/dateProducts）同款 list 版式 ===== */

	.list-style-item {
		display: flex;
		align-items: flex-start;
		gap: 14rpx;
		padding: 4rpx 0 10rpx;
		background: transparent;
		border-bottom: none;
	}

	/* 日期在上、内容在下；内容缩进 114rpx 与日期文字左缘对齐 */
	.list-style-item--date-top {
		flex-direction: column;
		align-items: flex-start;
		gap: 0;

		.list-style-date-col {
			width: auto;
			min-width: 0;
			margin-bottom: 10rpx;
		}

		.list-style-body {
			flex: none;
			width: 100%;
			box-sizing: border-box;
			padding-left: 114rpx;
		}
	}

	.list-style-date-col {
		width: 100rpx;
		min-width: 88rpx;
		display: flex;
		flex-direction: column;
		align-items: flex-start;
		justify-content: flex-start;
		gap: 4rpx;
		color: #2b2f36;
		line-height: 1;
		padding-top: 4rpx;
		box-sizing: border-box;
		pointer-events: none;
	}

	.list-style-date-col--empty {
		visibility: hidden;
		pointer-events: none;
	}

	.list-style-date-col--today {
		align-items: flex-start;
	}

	.list-style-date-line {
		display: flex;
		flex-direction: row;
		align-items: baseline;
		justify-content: flex-start;
		gap: 4rpx;
		min-width: 64rpx;
	}

	.list-style-date-entry {
		display: flex;
		align-items: center;
		gap: 6rpx;
		pointer-events: auto;
	}

	.list-style-day {
		font-size: 32rpx;
		line-height: 38rpx;
		font-weight: 700;
		color: #2b2f36;
	}

	.list-style-date-label {
		font-size: 30rpx;
		line-height: 38rpx;
		font-weight: 700;
		color: #2b2f36;
		white-space: nowrap;
	}

	.list-style-month {
		font-size: 22rpx;
		line-height: 28rpx;
		color: #3f4650;
		font-weight: 600;
		white-space: nowrap;
	}

	.list-style-body {
		flex: 1;
		min-width: 0;
	}

	.list-style-body--date-start {
		margin-top: 8rpx;
	}

	.media-row-content {
		display: flex;
		flex-direction: column;
	}

	.list-style-media-row {
		display: flex;
		align-items: stretch;
		gap: 16rpx;
		min-width: 0;
	}

	.list-style-media-row--visitor {
		gap: 18rpx;
	}

	.list-style-media {
		width: 160rpx;
		position: relative;
		flex-shrink: 0;
		border-radius: 8rpx;
		overflow: hidden;
	}

	.list-style-media-fallback {
		width: 100%;
		height: 160rpx;
		display: block;
	}

	.list-style-info {
		flex: 1;
		min-width: 0;
		min-height: 160rpx;
		display: flex;
		flex-direction: column;
	}

	.list-style-info--visitor {
		min-height: 160rpx;
		justify-content: flex-start;
	}

	.list-style-info--visitor .list-style-title {
		font-size: 28rpx;
		line-height: 40rpx;
		font-weight: 400;
		letter-spacing: 0;
	}

	.list-style-info--visitor .list-style-price {
		margin-top: 10rpx;
		font-size: 28rpx;
		line-height: 32rpx;
	}

	.product-title {
		width: 100%;
		min-width: 0;
		box-sizing: border-box;
		font-size: 26rpx;
		line-height: 36rpx;
		color: #222;
		white-space: pre-wrap;
		word-break: break-word;
		display: -webkit-box;
		-webkit-line-clamp: 2;
		-webkit-box-orient: vertical;
		overflow: hidden;
	}

	.list-style-price {
		margin-top: 6rpx;
		font-size: 30rpx;
		line-height: 36rpx;
		font-weight: 700;
		color: #ff4038;
	}

	.list-style-share-time {
		margin-top: 2rpx;
		font-size: 22rpx;
		line-height: 28rpx;
		font-weight: 400;
		color: #f0a044;
		white-space: nowrap;
	}

	.list-style-links {
		flex: 1 1 190rpx;
		display: flex;
		align-items: center;
		gap: 16rpx;
		flex-wrap: wrap;
		min-width: 0;
	}

	.list-style-link {
		height: 48rpx;
		min-height: 48rpx;
		padding-right: 18rpx;
		box-sizing: border-box;
		display: inline-flex;
		align-items: center;
		color: #267aff;
		font-size: 22rpx;
		line-height: 48rpx;
	}

	.list-style-link:active,
	.list-style-transfer-btn:active,
	.list-style-buy-btn:active {
		opacity: 0.72;
	}

	.list-style-inline-actions {
		position: relative;
		min-height: 48rpx;
		display: flex;
		align-items: center;
		justify-content: space-between;
		flex-wrap: wrap;
		gap: 16rpx;
		width: 100%;
		margin-top: 10rpx;
	}

	.list-style-media-row .list-style-inline-actions {
		margin-top: auto;
		padding-top: 8rpx;
	}

	.list-style-media-row--visitor .list-style-inline-actions {
		padding-top: 0;
	}

	.list-style-text-row {
		min-width: 0;
		position: relative;
	}

	.list-style-text-row--visitor {
		display: flex;
		flex-direction: column;
	}

	.list-style-text-card {
		width: 100%;
		min-width: 0;
		box-sizing: border-box;
		background: #f5f5f5;
		padding: 16rpx 18rpx;
		border-radius: 4rpx;
	}

	.list-style-text-card__inner {
		font-size: 28rpx;
		line-height: 40rpx;
		color: #727272;
		font-weight: 400;
		letter-spacing: 0;
		white-space: normal;
		word-break: break-word;
		display: -webkit-box;
		-webkit-line-clamp: 2;
		-webkit-box-orient: vertical;
		overflow: hidden;
		text-overflow: ellipsis;
	}

	.list-style-owner-actions {
		margin-top: 8rpx;
		display: flex;
		align-items: center;
		flex-wrap: wrap;
		gap: 8rpx 12rpx;
		width: 100%;
		min-width: 0;
	}

	.list-style-owner-share {
		margin-left: auto;
		display: flex;
		align-items: center;
		justify-content: flex-end;
		flex-shrink: 0;
		padding-left: 10rpx;
	}

	.list-style-media-row .list-style-owner-actions {
		margin-top: auto;
		padding-top: 4rpx;
	}

	.list-style-owner-action {
		height: 44rpx;
		padding: 0;
		box-sizing: border-box;
		display: inline-flex;
		align-items: center;
		justify-content: center;
		border: none;
		border-radius: 0;
		background: transparent;
		color: #202329;
		font-size: 20rpx;
		line-height: 44rpx;
		white-space: nowrap;
		flex-shrink: 0;
	}

	.list-style-owner-action:active {
		opacity: 0.72;
	}

	.list-style-action-right {
		display: flex;
		align-items: center;
		justify-content: flex-end;
		flex-shrink: 0;
		height: 48rpx;
		margin-left: auto;
	}

	.list-style-btn-group {
		height: 48rpx;
		display: flex;
		align-items: center;
		justify-content: flex-end;
		flex-shrink: 0;
		white-space: nowrap;
		box-sizing: border-box;
	}

	.list-style-transfer-btn {
		height: 48rpx;
		min-width: 0;
		padding: 0 10rpx;
		box-sizing: border-box;
		display: flex;
		align-items: center;
		justify-content: center;
		border: 2rpx solid #aee1e0;
		border-radius: 32rpx 0 0 32rpx;
		color: #6bbfc0;
		background: #f4ffff;
		font-size: 20rpx;
		line-height: 44rpx;
		white-space: nowrap;
	}

	.list-style-transfer-btn--single {
		border-radius: 32rpx;
	}

	.list-style-buy-btn {
		height: 48rpx;
		min-width: 0;
		padding: 0 32rpx;
		box-sizing: border-box;
		display: flex;
		align-items: center;
		justify-content: center;
		border: none;
		border-radius: 0 32rpx 32rpx 0;
		color: #ffffff;
		background: #267aff;
		font-size: 20rpx;
		line-height: 48rpx;
		white-space: nowrap;
	}

	/* 已下架角标（媒体图左上角 / 纯文案行内） */
	.product-off-shelf {
		position: absolute;
		top: 8rpx;
		left: 8rpx;
		z-index: 8;
		min-height: 42rpx;
		padding: 0 14rpx;
		box-sizing: border-box;
		display: inline-flex;
		align-items: center;
		justify-content: center;
		border-radius: 8rpx;
		background: rgba(32, 35, 41, 0.78);
		color: #ffffff;
		font-size: 22rpx;
		line-height: 30rpx;
		white-space: nowrap;
	}

	.product-off-shelf--list-text {
		position: static;
		margin-bottom: 8rpx;
		background: #70757d;
	}

	.share-scroll-view {
		width: 100%;
		white-space: nowrap;
		margin-bottom: 20rpx;

		/* 隐藏滚动条 */
		::-webkit-scrollbar {
			display: none;
		}

		.share-scroll-content {
			display: inline-flex;
			padding: 0 20rpx;
			gap: 40rpx;
			/* 增加间距，方便滑动 */
		}

		.share-scroll-item {
			display: flex;
			flex-direction: column;
			align-items: center;
			justify-content: center;
			flex-shrink: 0;
			/* 防止缩小 */
			width: 120rpx;
			/* 固定每个项目的宽度 */
		}

		.grid-icon-wrapper {
			width: 100rpx;
			height: 100rpx;
			border-radius: 50%;
			display: flex;
			align-items: center;
			justify-content: center;
			margin-bottom: 15rpx;
			transition: transform 0.2s;
		}

		.share-scroll-item:active .grid-icon-wrapper {
			transform: scale(0.95);
		}

		.grid-icon {
			width: 50rpx;
			height: 50rpx;
		}

		.grid-label {
			font-size: 24rpx;
			color: #666;
			text-align: center;
			line-height: 1.4;
			white-space: nowrap;
			/* 防止文字换行 */
			width: 100%;
			overflow: hidden;
			text-overflow: ellipsis;
		}
	}

	/* 如果需要更好的滑动效果，可以添加以下样式 */
	.share-scroll-view {
		-webkit-overflow-scrolling: touch;
		/* iOS 平滑滚动 */
		scroll-behavior: smooth;
		/* 平滑滚动 */
	}

	/* 响应式调整 */
	@media (max-width: 750rpx) {
		.share-scroll-item {
			width: 100rpx;
			/* 在小屏幕上减小宽度 */
		}

		.grid-icon-wrapper {
			width: 80rpx;
			height: 80rpx;
		}

		.grid-icon {
			width: 40rpx;
			height: 40rpx;
		}

		.grid-label {
			font-size: 20rpx;
		}

		.share-scroll-content {
			gap: 30rpx;
		}
	}

	// --- Styles synced from DynamicList.vue ---

	/* #ifdef MP-WEIXIN */
	button.share-btn-reset {
		background-color: transparent;
		padding: 0;
		margin: 0;
		line-height: inherit;
		border: none;
		outline: none;
		font-size: inherit;
		color: inherit;
		border-radius: 0;

		&::after {
			border: none;
		}
	}

	/* #endif */


	.safe-area-bottom {
		padding-bottom: constant(safe-area-inset-bottom);
		padding-bottom: env(safe-area-inset-bottom);
	}

	::v-deep .u-mode-center-box {
		background-color: transparent !important;
		min-width: 0 !important;
		min-height: 0 !important;
	}

	::v-deep .u-mode-center-box .u-drawer__scroll-view {
		overflow: visible !important;
	}

	.share-hidden-canvas {
		position: fixed;
		left: -99999px;
		top: -99999px;
		width: 500px;
		height: 400px;
	}

	/* 时间组分享封面画布：同样移出可视区 */
	.share-cover-canvas {
		position: fixed;
		left: -99999px;
		top: -99999px;
		width: 500px;
		height: 400px;
	}

	.thumb-video {
		width: 100%;
		height: 100%;
		background: rgba(0, 0, 0, 0.65);
		display: flex;
		align-items: center;
		justify-content: center;
		position: relative;
	}

	.play-btn {
		position: absolute;
		top: 50%;
		left: 50%;
		transform: translate(-50%, -50%);
		width: 32rpx;
		height: 32rpx;
		border-radius: 50%;
		background: rgba(0, 0, 0, 0.5);
		display: flex;
		align-items: center;
		justify-content: center;

		// 三角形
		&::after {
			content: '';
			width: 0;
			height: 0;
			border-style: solid;
			border-width: 9rpx 0 9rpx 15rpx;
			border-color: transparent transparent transparent #ffffff;
			margin-left: 4rpx;
		}
	}
	.product-video-thumb {
		width: 100%;
		height: 100%;
		position: relative;
		overflow: hidden;

		// box-sizing: border-box;
		/* 图标覆盖层：绝对定位居中 */
		.play-overlay {
			position: absolute;
			top: 0;
			left: 0;
			width: 100%;
			height: 100%;
			display: flex;
			justify-content: center;
			align-items: center;
			/* 半透明黑色背景，可选，如果不需要背景可以去掉 */
			/* background-color: rgba(0, 0, 0, 0.3); */
			z-index: 9;
		}

		.play-triangle {
			width: 0;
			height: 0;
			border-top: 9rpx solid transparent;
			border-bottom: 9rpx solid transparent;
			border-left: 16rpx solid #fff;
			margin-left: 3rpx;
		}
	}
</style>
