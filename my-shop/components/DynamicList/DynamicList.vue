<template>
	<view class="dynamic-list" :class="{ 'dynamic-list--compact': compact }">
		<view v-if="marketingError" class="dynamic-marketing-error" @tap="loadDynamicMarketing">{{marketingError}} · 点击重试</view>
		<!-- 推上新按钮 -->
		<view v-if="mode === 'new' && isPage" class="push-new-btn"
			@click="navigateTo('/subpages/shop/pushNewProduct/pushNewProduct')">
			我也要推上新
		</view>
		<template v-if="dynamicList.length">
			<!-- 动态项循环 -->
			<view v-for="(item, index) in visibleDynamicList" :key="getDynamicItemKey(item, index)" class="dynamic-item">
				<!-- 用户头像 -->
				<image class="avatar" :src="getListAvatarUrl(item)" mode="aspectFill" lazy-load
					@error="handleAvatarLoadError(item)" @tap.stop="goToUser(index)" />

				<!-- 更多操作图标 -->
				<u-icon class="more" name="more-dot-fill" color="#bbbbbb" size="34"></u-icon>

				<!-- 用户信息 -->
				<view class="user-info" @tap.stop="goToUser(index)">
					<view class="username">{{ item.userNickname }}</view>
					<image v-if='item.isVip'
						:src="item.vipIconUrl || 'https://qaw.wwyxc.xyz/api/files/images/public/viptag.png'"
						class="vip-tag"></image>
					<image v-if="item.isAgent === 1 && badgeImageSource(item.agentIconUrl)" :src="badgeImageSource(item.agentIconUrl)" @error="onBadgeImageError(item.agentIconUrl)" class="agent-tag">
					</image>
				</view>

				<!-- 时间与排序键同源：列表默认按更新时间排序，优先展示更新时间（编辑/刷新后会变化），老数据回落发布时间 -->
				<view class="time-row">
					<view class="time">{{ formatTime(getDynamicDisplayTime(item)) }}</view>
					<view v-if="canOpenTimelineLocator(item)" class="timeline-trigger" role="button"
						aria-label="查看商品时间线" @tap.stop="openTimelineLocator(index)">
						<u-icon name="map" size="32" color="#7d8491" style="pointer-events: none;"></u-icon>
					</view>
				</view>

				<!-- 动态内容区 -->
				<view class="content" :data-product-id="getDynamicProductId(item)" @tap="toDynamicDetail(item, index)">
					<view class="content-text" @longpress.stop="copyText(item.name)">{{item.name}}</view>
					<view class="content-desc" v-if="getDynamicDescription(item)" @longpress.stop="copyText(getDynamicDescription(item))">
						<!-- 动态文案行数 -->
						{{ getDynamicDisplayDescription(item, index) }}
						<text v-if="shouldShowDynamicExpand(item)" class="expand-btn"
							@tap.stop="handleExpand(item, index)">
							{{ isDynamicExpanded(item, index) ? '收起' : '... 展开' }}
						</text>
					</view>

					<!-- 图片展示 -->
					<view class="image-grid" v-if="hasDynamicMedia(item)">
						<view class="image-item"
							v-for="(img, imgIndex) in getDynamicMediaView(item).visibleItems"
							:key="imgIndex" @tap.stop="toDynamicDetail(item, index, imgIndex)">
							<view v-if="img.fileType !== 'video'" class="media-layer media-layer--image">
								<image v-if="shouldLoadDynamicMedia(item, img, imgIndex)"
									:src="getDynamicMediaRemoteUrl(item, img, imgIndex)" mode="aspectFill"
									class="content-image media-remote" lazy-load
									@load="handleDynamicMediaLoaded(item, img, imgIndex)"
									@error="handleDynamicMediaLoadError(item, img, imgIndex)" />
								<image v-else :src="defaultProductImage" mode="aspectFill"
									class="content-image media-fallback" />
							</view>
							<view v-else class="thumb-video media-layer media-layer--video" :data-product-id="getDynamicProductId(item)">
								<image v-if="shouldLoadDynamicMedia(item, img, imgIndex)"
									:src="getDynamicMediaRemoteUrl(item, img, imgIndex)" class="content-image media-remote"
									mode="aspectFill" lazy-load
									@load="handleDynamicMediaLoaded(item, img, imgIndex)"
									@error="handleDynamicMediaLoadError(item, img, imgIndex)">
								</image>
								<image v-else :src="defaultVideoCover" class="content-image media-fallback"
									mode="aspectFill"></image>
								<view class="play-btn"></view>
							</view>
							<view v-if="isDynamicMediaLoading(item, img, imgIndex)" class="media-load-status">加载中</view>
							<view v-else-if="failedDynamicImageKeys[getDynamicMediaKey(item, img, imgIndex)]"
								class="media-load-status media-load-status--retry" @tap.stop="retryDynamicMedia(item, img, imgIndex)">加载失败 · 重试</view>
							<view class="mask" v-if="getDynamicMediaView(item).extraCount > 0">
								<u-icon name="plus"></u-icon>
								<text>{{getDynamicMediaView(item).extraCount}}</text>
							</view>
						</view>
					</view>
				</view>

				<MarketingFlashRibbon v-if="getDynamicFlash(item)" :flash="getDynamicFlash(item)" countdown-only/>

				<!-- 商品信息和购买区域 -->
				<view class="product-info-section" v-if="shouldShowProductInfo(item)">
					<view class="spec">
						<view class="spec-header" v-if="item.specDetailList">
							<!-- 分类 -->
							<view class="spec-item" v-if="item.categoryNames">
								<!-- <text class="spec-label">颜色</text> -->
								<view class="tag-list">
									<view v-for="(colorItem, colorIndex) in item.categoryNames.split(',')"
										:key="colorIndex" class="tag-item color-tag">
										{{colorItem}}
									</view>
								</view>
							</view>
							<!-- 颜色选择 -->
							<view class="spec-item">
								<view class="tag-list">
									<view v-for="(colorItem, colorIndex) in transformSpecDataList(item)"
										:key="colorIndex" class="tag-item color-tag"
										:class="{'active': item.selectedColor === colorItem.name}">
										{{colorItem.name}}
									</view>
								</view>
							</view>

							<!-- 尺码选择 -->
							<view class="spec-item">
								<view class="tag-list">
									<view v-for="(sizeItem, sizeIndex) in getAllSizes(item)" :key="sizeIndex"
										class="tag-item size-tag" :class="{
					                  'active': item.selectedSize === sizeItem
					                }">
										{{sizeItem}}
									</view>
								</view>
							</view>
						</view>
						<!-- 价格和购买按钮 -->
						<view class="spec-footer" v-if="hasVisiblePrice(item)">
							<view class="price">￥{{getDisplayPriceText(item)}}</view>
							<view class="purchase-btn">
								<view @tap.stop="handleCart(index)" class="btn-part cart-part">
									<image src="/static/images/cart-blue.png"
										class="cart-icon"></image>
								</view>
								<view @tap.stop="handleBuy(index)" class="btn-part buy-part">
									购买
								</view>
							</view>
						</view>

						<!-- 购买按钮 -->
						<!-- <view class="purchase-actions">
						<view @click.stop="handleCart(item)" class="action-btn cart-btn">
							<image src="/static/images/cart-blue.png" class="btn-icon"></image>
							<text>加购物车</text>
						</view>
						<view @click.stop="handleBuy(item)" class="action-btn buy-btn">
							<text>立即购买</text>
						</view>
					</view> -->
					</view>
				</view>
				<!-- 互动区域 -->
				<view class="interaction_cont">
					<view class="interaction">
						<template v-if="shouldUseAllActions(item)">
							<!-- #ifdef MP-WEIXIN -->
							<button class="action-item share-btn-reset" open-type="share" :data-item="item" @tap.stop>
								<view class="icon">
									<image src="https://qaw.wwyxc.xyz/api/files/images/public/wx.png"
										class="publish-icon" />
								</view>
								<text>分享</text>
							</button>
							<!-- #endif -->
							<!-- #ifndef MP-WEIXIN -->
							<view class="action-item" @tap.stop="handleShareToFriend(index)">
								<view class="icon">
									<image src="https://qaw.wwyxc.xyz/api/files/images/public/wx.png"
										class="publish-icon" />
								</view>
								<text>分享</text>
							</view>
							<!-- #endif -->
							<!-- <view class="action-item" @click.stop="handleCollect(item)">
								<view class="icon">
									<image :src="item.isCollected ? 'https://qaw.wwyxc.xyz/api/files/images/public/collect-icon.png' : 'https://qaw.wwyxc.xyz/api/files/images/public/collect.png'"
										class="publish-icon" />
								</view>
								<text>{{ item.isCollected ? '已收藏' : '收藏' }}</text>
							</view> -->
							<view class="action-item" @tap.stop="handleContact(index)">
								<view class="icon">
									<image src="https://qaw.wwyxc.xyz/api/files/images/public/book.png"
										class="publish-icon" />
								</view>
								<text>联系TA</text>
							</view>
							<view class="action-item" @tap.stop="handleDownload(index)">
								<view class="icon">
									<image :src="downloadIconUrl" class="publish-icon" />
								</view>
								<text>下载</text>
							</view>
						</template>
						<template v-else-if="shouldUseMineActions(item)">
							<view class="action-item" @tap.stop="handleUpdate(index)">
								<view class="icon">
									<u-icon name="edit-pen"></u-icon>
								</view>
								<text>编辑</text>
							</view>
							<view class="action-item" @tap.stop="handleDelete(index)">
								<view class="icon">
									<u-icon name="minus-circle"></u-icon>
								</view>
								<text>删除</text>
							</view>
							<view class="action-item" @tap.stop="handleSticky(index)">
								<view class="icon">
									<u-icon name="arrow-upward"></u-icon>
								</view>
								<text>{{ item.isPinned == 1 ? '取顶' : '置顶' }}</text>
							</view>
							<view class="action-item" @tap.stop="handleTakeOff(index)">
								<view class="icon">
									<u-icon name="download"></u-icon>
								</view>
								<text>下架</text>
							</view>
							<view class="action-item" @tap.stop="handleDownload(index)">
								<view class="icon">
									<u-icon name="arrow-downward"></u-icon>
								</view>
								<text>下载</text>
							</view>
						</template>
					</view>
					<view class="right-btns">
						<QuickShareButton v-if="shouldUseMineActions(item)" variant="icon" :item="item"
							wrapper-class="interaction_btn share-btn" @click="handleQuickShare"></QuickShareButton>
						<view class="interaction_btn" v-else-if="mode === 'new'"
							@tap.stop="handleBatchTransfer(index)">
							<image src="https://qaw.wwyxc.xyz/api/files/images/public/share-green.png" class="share-icon">
							</image>
							<text>批量转存</text>
						</view>
						<view class="interaction_btn" @tap.stop="handleTransfer(index)" v-else-if="featureEntryEnabled('oneClickTransfer')">
							<image src="https://qaw.wwyxc.xyz/api/files/images/public/share-green.png" class="share-icon">
							</image>
							<text>一键转存</text>
						</view>
						<view class="interaction_btn more-btn" v-if="mode === 'new'" @tap.stop="handleViewMore(index)">
							<u-icon name="more-circle" color="#3879f5"></u-icon>
							<text>查看更多</text>
						</view>
					</view>
				</view>
		</view>
			</template>
			<!-- 列表无数据时不再显示“暂无数据”空态占位 -->


		<!-- <u-popup v-model="showPosterPopup" mode="center" border-radius="24" width="580" :mask-close-able="true"
			@close="closePosterPopup">
			<view class="poster-modal-container" v-if="currentShareItem">
				<view class="poster-root">
					<image class="poster-top-bg" :src="posterTopBg" mode="aspectFill"></image>
					<view class="poster-top-overlay">
						<view class="poster-user-row">
							<image class="poster-user-avatar" :src="posterOwnerAvatar" mode="aspectFill"></image>
							<view class="poster-user-meta">
								<view class="poster-user-name-line">
									<text class="poster-user-name">{{ posterOwnerName }}</text>
									<u-icon name="checkmark-circle-fill" color="#2EB451" size="30"></u-icon>
								</view>
								<text class="poster-user-tag">向你分享好物</text>
							</view>
						</view>
					</view>

					<view class="poster-card">
						<view class="poster-stats-row">
							<view class="poster-stat">
								<text class="poster-stat-num">{{ posterNewCount }}</text>
								<text class="poster-stat-label">上新</text>
							</view>
							<view class="poster-stat-divider"></view>
							<view class="poster-stat">
								<text class="poster-stat-num">{{ posterHotCount }}</text>
								<text class="poster-stat-label">人气</text>
							</view>
						</view>

						<view class="poster-grid">
							<view class="poster-grid-item" v-for="(slot, idx) in posterPreviewSlots" :key="idx">
								<view class="poster-grid-img-wrap">
									<image v-if="slot.src" :src="slot.src" mode="aspectFill" class="poster-grid-image">
									</image>
								</view>
							</view>
						</view>


					</view>
					<view class="poster-footer">
						<view class="poster-footer-left">
							<text class="poster-quote">“</text>
							<view class="poster-footer-text">
								<view class="poster-footer-title">来自好友的分享！</view>
								<view class="poster-footer-sub">长按识别小程序，查看宝贝</view>
							</view>
						</view>
						<view class="poster-footer-right">
							<view class="poster-qrcode-wrap">
								<image v-if="posterQrCodeUrl" :src="posterQrCodeUrl" class="poster-qrcode"
									mode="aspectFill"></image>
								<view class="poster-qrcode-badge">
									<u-icon name="weixin-fill" size="22" color="#fff"></u-icon>
								</view>
							</view>
						</view>
					</view>
				</view>

			</view>
		</u-popup> -->

		<!-- <view v-if="showPosterPopup" class="poster-save-btn-fixed" @click.stop="handleSavePoster">保存到相册</view>

		<canvas canvas-id="productPosterCanvas" class="poster-hidden-canvas" :style="posterCanvasStyle"
			:width="posterCanvasWidthPx" :height="posterCanvasHeightPx"></canvas>
		<canvas canvas-id="shareCanvas" class="share-hidden-canvas"></canvas> -->

		<!-- App 小程序卡片分享封面居中裁剪画布 -->
		<ShareCoverCrop ref="shareCoverCrop" />

		<ProductTimelineLocator v-if="!usePageTimelineLocator" ref="productTimelineLocator"
			@product-tap="handleTimelineProductTap"
			@owner-action="handleTimelineOwnerAction"
			@visitor-action="handleTimelineVisitorAction" />



	</view>
</template>

<script>
import badgeImagesMixin from '@/utils/badgeImages.js';
	import QuickShareButton from '@/components/QuickShareButton/QuickShareButton.vue';
	import ShareCoverCrop from '@/components/ProductSharePanel/ShareCoverCrop.vue';
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		formatRelativeTimePrecise,
		parseSpec,
		transformSpecData
	} from '@/utils/validate.js'
	import {
		normalizeImageUrl,
		parseMediaList,
		getMediaType,
		getVideoPosterUrl as resolveVideoPosterUrl,
		getListThumbUrl as buildListThumbUrl
	} from '@/utils/imageUrl.js'
	import {
		isTabBarPage
	} from '@/utils/tabBar.js'
	import {
		buildLocatorContext,
		canBuildLocatorContext,
		formatBusinessDate,
		getProductId,
		getProductOwnerId,
		groupTimelineProductsByOwner,
		selectTimelineInitialProducts,
		resolveProductPublishTimestamp
	} from '@/utils/productTimeline.js';
	import ProductTimelineLocator from '@/components/ProductTimelineLocator/ProductTimelineLocator.vue';
	import { clearProductTimelineCache } from '@/services/productTimelineService.js';
	import { perfMonitor } from '@/utils/perfMonitor.js';
	import {
		buildShareShopUrl,
		getShareShopLink,
		isShareShopSession
	} from '@/utils/shareShopSession.js';
	import { appendFxUserId, shareMiniProgramToWeChatFriend } from '@/utils/shareUtil.js';
	const defaultProductImage = '/static/default-product.jpg';
	const defaultVideoCover = '/static/default_video_cover.jpg';
	const defaultAvatarImage = '/static/default-avatar.png';
	import { batchDownloadMedia, formatDownloadLoadingTitle, resolveDownloadMediaType } from '@/utils/downloadUtil.js';
	import { isSuccessfulApiResponse, resolvePinnedState, createSingleFlight } from '@/utils/productAction.js';
	import { getListThumbUrl as posterListThumbUrl } from '@/components/PosterCanvas/services';

	import MarketingFlashRibbon from '@/components/Marketing/MarketingFlashRibbon.vue';
	import {loadFeedMarketing,productFlash,marketingPriceText} from '@/utils/marketingShopPrices';

	import featureEntriesMixin from '@/utils/featureEntries.js';
	export default {
		mixins: [badgeImagesMixin, featureEntriesMixin],
		components: {
			MarketingFlashRibbon,
			QuickShareButton,
			ProductTimelineLocator,
			ShareCoverCrop
		},
		created() {
			this._dynamicMediaItemsCache = Object.create(null);
			this._progressiveRenderStartAt = Date.now();
		},
		onReady() {
			// 创建 video 上下文
			this.videoContext = uni.createVideoContext('myVideo', this);
		},
		props: {
			compact: { type: Boolean, default: false },
			mode: {
				type: String,
				default: "all", // all mine new
			},
			isPage: {
				type: Boolean,
				default: false,
			},
			dynamicList: {
				type: Array,
				default: () => []
			},
			ownerAwareActions: {
				type: Boolean,
				default: false
			},
			usePageTimelineLocator: {
				type: Boolean,
				default: false
			}
		},
		inject: {
			getShopStatsForPoster: {
				default: null
			}
		},
		data() {
			return {
				marketingContexts: {},
				marketingError: '',
				showPlayIcon: true, // 控制图标显示/隐藏
				videoContext: null,
				uploadsrc: uploadUrl,
				currentProduct: null,
				showSharePopup: false, // 控制分享弹窗显示
				currentShareItem: null, // 当前要分享的商品
				shareImageUrl: '', // 合成的分享图
				isGeneratingShareImage: false,
				showPosterPopup: false,
				generatedPosterQrCode: '',
				isSwitchingToPoster: false,
				posterOwner: {},
				posterCanvasWidthPx: 1,
				posterCanvasHeightPx: 1,
				downloadIconUrl: 'https://qaw.wwyxc.xyz/api/files/images/public/down.png',
				expandedItemKeys: [],
				progressiveRenderCount: 0,
				progressiveRenderTimer: null,
				defaultProductImage,
				defaultVideoCover,
				failedDynamicImageKeys: {},
				fallbackDynamicMediaKeys: {},
				loadedDynamicMediaKeys: {},
				failedAvatarKeys: {},
			};
		},
		watch: {
			mode(){this.loadDynamicMarketing();},
			dynamicList: {
				handler(newVal, oldVal) {
					this.loadDynamicMarketing();
					// 首页触底分页会把“原列表 + 下一页数据”重新赋值给该 prop。
					// 若每次都从 4 条重新渐进渲染，已在屏幕上的卡片会先被移除，
					// scroll-view 会重新锚定位置，从而产生明显的页面跳动。
					if (this.isDynamicListAppend(newVal, oldVal)) {
						this.continueProgressiveRender(newVal);
						return;
					}

					this.clearDynamicMediaItemsCache();
					this.failedDynamicImageKeys = {};
					this.fallbackDynamicMediaKeys = {};
					this.loadedDynamicMediaKeys = {};
					this.failedAvatarKeys = {};
					this.resetProgressiveRender(newVal);
				},
				immediate: true,
				deep: false // 绝对不能开 deep
			},
			showSharePopup: {
				handler(val) {
					if (val) {
						this.hideBottomBar();
					} else {
						if (!this.showPosterPopup && !this.isSwitchingToPoster) {
							this.showBottomBar();
						}
						if (!this.showPosterPopup && !this.isSwitchingToPoster) {
							this.currentShareItem = null;
						}
					}
				}
			},
			showPosterPopup: {
				handler(val) {
					if (val) {
						this.hideBottomBar();
					} else if (!this.showSharePopup) {
						this.showBottomBar();
					}
				}
			}
		},
		computed: {
			visibleDynamicList() {
				return (this.dynamicList || []).slice(0, this.progressiveRenderCount);
			},
			timelineProductsByOwner() {
				return groupTimelineProductsByOwner(this.dynamicList);
			},
			posterCanvasStyle() {
				const w = Number(this.posterCanvasWidthPx) || 1;
				const h = Number(this.posterCanvasHeightPx) || 1;
				return `width:${w}px;height:${h}px;`;
			},
			posterQrCodeUrl() {
				return this.generatedPosterQrCode || '';
			},
			posterTopBg() {
				const slots = this.posterPreviewSlots;
				return (slots[0] && slots[0].src) ? slots[0].src : '';
			},
			posterOwnerName() {
				return this.posterOwner?.nickname || this.posterOwner?.userNickname || this.currentShareItem
					?.userNickname || '店主';
			},
			posterOwnerAvatar() {
				const owner = this.posterOwner || {};
				// 统一经 getAvatarUrl 归一化：userAvatar/avatarUrl/avatar 可能是带前缀的相对路径，
				// 直接返回会导致海报头像空白；getAvatarUrl 对空值回退 defaultAvatarImage。
				const direct = owner.userAvatar || owner.avatarUrl || owner.avatar;
				if (direct) return this.getAvatarUrl(direct);
				if (owner.avatarName) return this.getAvatarUrl(owner.avatarName);

				// 尝试使用当前商品发布者的头像
				const item = this.currentShareItem || {};
				if (item.avatarName) return this.getAvatarUrl(item.avatarName);

				return 'https://qaw.wwyxc.xyz/api/files/images/public/avatar.png';
			},
			posterNewCount() {
				if (typeof this.getShopStatsForPoster === 'function') {
					try {
						const stats = this.getShopStatsForPoster();
						if (stats && typeof stats.newCount === 'number') {
							return stats.newCount;
						}
					} catch (e) {
						console.warn('[海报] 获取上新数据失败，使用本地计算', e);
					}
				}
				return (this.dynamicList && this.dynamicList.length) ? this.dynamicList.length : 0;
			},
			posterHotCount() {
				if (typeof this.getShopStatsForPoster === 'function') {
					try {
						const stats = this.getShopStatsForPoster();
						if (stats && typeof stats.hotCount === 'number') {
							return stats.hotCount;
						}
					} catch (e) {
						console.warn('[海报] 获取人气数据失败，使用本地计算', e);
					}
				}
				if (this.dynamicList && this.dynamicList.length) {
					return this.dynamicList.reduce((sum, item) => {
						return sum + (item.viewCount || item.readCount || item.likeCount || 0);
					}, 0);
				}
				const item = this.currentShareItem || {};
				return item.viewCount || item.readCount || item.likeCount || item.collectCount || 0;
			},
			posterPreviewSlots() {
				const item = this.currentShareItem || {};
				const images = item.imageList ? (this.parseSpecList(item.imageList) || []) : [];
				const urlList = images.map(img => this.getImageUrl(img)).filter(Boolean);
				// 最多显示4张，不足4张留白（即只返回存在的图片）
				return urlList.slice(0, 4).map((src) => ({
					src
				}));
			}
		},
		beforeDestroy() {
			this.clearProgressiveRenderTimer();
		},
		methods: {
			requireDynamicActionItem(itemOrIndex) {
				if (itemOrIndex && typeof itemOrIndex === 'object' && !itemOrIndex.currentTarget) {
					return itemOrIndex;
				}
				const rawIndex = Number(itemOrIndex);
				if (Number.isInteger(rawIndex) && rawIndex >= 0 && rawIndex < this.visibleDynamicList.length) {
					return this.visibleDynamicList[rawIndex];
				}
				const dataset = itemOrIndex && itemOrIndex.currentTarget && itemOrIndex.currentTarget.dataset;
				const productId = dataset && (dataset.productId || dataset.productid);
				if (productId !== undefined && productId !== null && productId !== '') {
					return (this.dynamicList || []).find(item => this.getDynamicProductId(item) === String(productId)) || null;
				}
				return null;
			},
			getSharePreview(item) {
				const images = item && item.imageList ? this.parseSpecList(item.imageList) : [];
				return {
					image: images.length ? (this.getImageUrl(images[0]) || '') : '',
					showPrice: !!this.hasVisiblePrice(item),
					price: this.hasVisiblePrice(item) ? this.getDisplayPriceText(item) : ''
				};
			},
			executeShareAction(action, item) {
				if (!item) return false;
				this.currentShareItem = item;
				const actionHandlers = {
					friend: this.shareToFriend,
					moments: this.handleShareToMoments,
					poster: this.generatePoster,
					copy: this.copyFriendLink
				};
				const handler = actionHandlers[action];
				if (typeof handler !== 'function') return false;
				handler.call(this);
				return true;
			},
			clearProgressiveRenderTimer() {
				if (this.progressiveRenderTimer) {
					clearTimeout(this.progressiveRenderTimer);
					this.progressiveRenderTimer = null;
				}
			},
			isDynamicListAppend(nextList, previousList) {
				if (!Array.isArray(nextList) || !Array.isArray(previousList)) return false;
				if (!previousList.length || nextList.length <= previousList.length) return false;

				// 使用稳定业务键识别分页追加，即使父组件重建了已有对象也不重置首屏。
				return previousList.every((item, index) =>
					this.getDynamicItemKey(item, index) === this.getDynamicItemKey(nextList[index], index)
				);
			},
			continueProgressiveRender(list) {
				this.clearProgressiveRenderTimer();
				const total = Array.isArray(list) ? list.length : 0;
				// 已在底部触发分页，新增卡片全部位于当前视口之后；一次性挂载可避免
				// 80ms 分段改变列表高度，进一步降低 scroll-view 的重排和闪动。
				this.progressiveRenderCount = total;
				this.emitProgressiveRenderComplete(total);
			},
			resetProgressiveRender(list) {
				this.clearProgressiveRenderTimer();
				const total = Array.isArray(list) ? list.length : 0;
				this.progressiveRenderCount = Math.min(4, total);
				if (this.progressiveRenderCount < total) {
					this.scheduleProgressiveRender(total);
					return;
				}
				this.emitProgressiveRenderComplete(total);
			},
			scheduleProgressiveRender(total) {
				this.progressiveRenderTimer = setTimeout(() => {
					this.progressiveRenderCount = Math.min(this.progressiveRenderCount + 4, total);
					if (this.progressiveRenderCount < total) {
						this.scheduleProgressiveRender(total);
					} else {
						this.progressiveRenderTimer = null;
						this.emitProgressiveRenderComplete(total);
					}
				}, 80);
			},
			emitProgressiveRenderComplete(total) {
				// 性能埋点：列表渐进渲染完成耗时（created → 全部卡片挂载）
				try {
					if (this._progressiveRenderStartAt) {
						perfMonitor.reportRender('dynamic_list_render', Date.now() - this._progressiveRenderStartAt, { total: Number(total) || 0 });
					}
				} catch (e) { /* 埋点异常静默 */ }
				this.$emit('progressive-render-complete', {
					total: Number(total) || 0
				});
			},
			clearDynamicMediaItemsCache() {
				this._dynamicMediaItemsCache = Object.create(null);
			},
			getDynamicDescription(item) {
				if (!item || item.description === undefined || item.description === null) return '';
				// 去除零宽不可见字符及两端空白，避免出现"trim 后仍是空串/长度异常"的情况
				const raw = String(item.description);
				const cleaned = raw.replace(/[\u200B-\u200D\u2060-\u2064\uFEFF]/g, '').trim();
				return cleaned;
			},
			getDynamicExpandKey(item, index) {
				if (item) {
					const id = item.id || item.productId || item.product_id || item.relaId || item.rela_id;
					if (id !== undefined && id !== null && String(id)) return `id_${id}`;
					const time = item.createTime || item.create_time || item.updateTime || item.update_time;
					if (time !== undefined && time !== null && String(time)) {
						return `time_${time}_${index}`;
					}
				}
				return `index_${index}`;
			},
			isDynamicExpanded(item, index) {
				const key = this.getDynamicExpandKey(item, index);
				return this.expandedItemKeys.indexOf(key) !== -1;
			},
			shouldShowDynamicExpand(item) {
				return this.getDynamicDescription(item).length > 90;
			},
			getDynamicDisplayDescription(item, index) {
				const description = this.getDynamicDescription(item);
				if (this.isDynamicExpanded(item, index) || description.length <= 90) return description;
				return description.substring(0, 90);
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
			isImage(url) {
				let s = url;
				if (url && typeof url === 'object') {
					s = url.url || url.src || url.path || '';
				}
				s = typeof s === 'string' ? s : String(s || '');
				const imgExt = ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'svg', 'tiff', 'psd'];
				const noQuery = s.split(/[?#]/)[0];
				const ext = noQuery.split('.').pop().toLowerCase();
				return imgExt.includes(ext);
			},
			handleUpdateCurrentProduct(updatedProduct) {
				// 使用 Vue.set 确保响应式更新
				this.$set(this.currentProduct, 'selectedColor', updatedProduct.selectedColor);
				this.$set(this.currentProduct, 'selectedSize', updatedProduct.selectedSize);
			},
			// 初始化选中状态
			initializeSelections() {
				this.dynamicList.forEach(item => {
					if (!item.hasOwnProperty('selectedColor')) {
						this.$set(item, 'selectedColor', null);
					}
					if (!item.hasOwnProperty('selectedSize')) {
						this.$set(item, 'selectedSize', null);
					}
				});
			},

			shouldShowProductInfo(item) {
				return this._getItemMemo(item, 'showProductInfo_' + this.mode, () => {
					if (this.isZeroPriceProduct(item)) return false;
					if (this.hasVisiblePrice(item)) return true;
					if (item.categoryNames) return true;
					const specs = this.parseSpecList(item.specDetailList);
					return Array.isArray(specs) && specs.length > 0;
				});
			},

			// 工具方法
			getAvatarUrl(avatarName) {
				return avatarName ?
					normalizeImageUrl(avatarName, this.uploadsrc) :
					defaultAvatarImage;
			},
			getDynamicProductId(itemOrEvent) {
				const dataset = itemOrEvent && itemOrEvent.currentTarget && itemOrEvent.currentTarget.dataset;
				const datasetId = dataset && (dataset.productId || dataset.productid);
				if (datasetId !== undefined && datasetId !== null && String(datasetId).trim()) {
					return String(datasetId).trim();
				}
				// 顶层字段解析 + 嵌套包装对象兜底（id/productId/goodsId/itemId…），见 utils/productTimeline.js
				try {
					return getProductId(itemOrEvent);
				} catch (error) {
					console.error('[动态列表] 解析商品ID失败', error);
					return '';
				}
			},
			// 调试用：安全序列化任意对象，避免循环引用/深层对象导致 JSON.stringify 抛错。
			safeJsonDump(value) {
				if (value === undefined || value === null) return String(value);
				const seen = new WeakSet();
				const serialize = (input, depth) => {
					if (input === null) return null;
					const type = typeof input;
					if (type === 'string' || type === 'number' || type === 'boolean') return input;
					if (type === 'undefined' || type === 'function' || type === 'symbol') return `[${type}]`;
					if (depth > 3) return '[深度截断]';
					if (seen.has(input)) return '[循环引用]';
					seen.add(input);
					if (Array.isArray(input)) return input.slice(0, 30).map(value => serialize(value, depth + 1));
					const output = {};
					Object.keys(input).slice(0, 40).forEach((key) => {
						try {
							output[key] = serialize(input[key], depth + 1);
						} catch (error) {
							output[key] = `[读取失败: ${error && error.message}]`;
						}
					});
					return output;
				};
				try {
					const text = JSON.stringify(serialize(value, 0));
					return text && text.length > 1500 ? `${text.slice(0, 1500)}...(截断)` : text;
				} catch (error) {
					return `[序列化失败: ${error && error.message}]`;
				}
			},
			getDynamicItemKey(item, index = 0) {
				if (!item || typeof item !== 'object') return `dynamic-item-${index}`;
				const key = item.id || item.productId || item.dynamicId || item.goodsId || item.itemId ||
					item.code || item.createUserId || item.userId || item.name;
				return key !== undefined && key !== null && String(key)
					? `dynamic-item-${key}`
					: `dynamic-item-${index}`;
			},
			getSafeMediaStateKey(value, prefix) {
				const text = String(value || 'unknown');
				let hashA = 5381;
				let hashB = 52711;
				for (let index = 0; index < text.length; index++) {
					const code = text.charCodeAt(index);
					hashA = ((hashA * 33) ^ code) >>> 0;
					hashB = ((hashB * 33) ^ (code * (index + 1))) >>> 0;
				}
				return `${prefix}_${hashA.toString(36)}_${hashB.toString(36)}`;
			},
			getListAvatarUrl(item) {
				const key = this.getSafeMediaStateKey(this.getDynamicItemKey(item), 'avatar');
				if (this.failedAvatarKeys[key]) return defaultAvatarImage;
				// 「全部」feed 项的头像真实存在于 userAvatar/avatarUrl/avatar/shopLogo/ownerAvatar
				// 或嵌套 item.shop.avatar/logo/avatarUrl，avatarName 常缺省。
				// 复用 getTimelineShopAvatar 读取与时间轴定位器一致的全字段链，经 getAvatarUrl 归一化。
				if (!item || typeof item !== 'object') return defaultAvatarImage;
				if (!this._avatarUrlCache) this._avatarUrlCache = new WeakMap();
				const raw = this.getTimelineShopAvatar(item);
				const entry = this._avatarUrlCache.get(item);
				if (entry && entry.raw === raw) return entry.url;
				const url = this.getAvatarUrl(raw);
				this._avatarUrlCache.set(item, { raw, url });
				return url;
			},
			handleAvatarLoadError(item) {
				const key = this.getSafeMediaStateKey(this.getDynamicItemKey(item), 'avatar');
				if (!this.failedAvatarKeys[key]) this.$set(this.failedAvatarKeys, key, true);
			},
			getDynamicMediaItems(item) {
				if (!item || typeof item !== 'object') return [];
				const media = item.imageList || item.images || item.image || item.imageUrl || item.pic || '';
				const thumbnails = item.imageListThumbnail || '';
				// 快速路径：同一 item 引用且 media 原始值未变时直接命中，
				// 避免渐进渲染每帧对已显示卡片重复 JSON.stringify + 字符串哈希。
				if (!this._dynamicMediaItemCache) this._dynamicMediaItemCache = new WeakMap();
				const entry = this._dynamicMediaItemCache.get(item);
				if (entry && entry.media === media && entry.thumbnails === thumbnails) return entry.items;
				const rawMedia = typeof media === 'string' ? media : JSON.stringify(media || '');
				const rawThumbnails = typeof thumbnails === 'string' ? thumbnails : JSON.stringify(thumbnails || '');
				const cacheKey = this.getSafeMediaStateKey(
					`${this.getDynamicItemKey(item)}:${rawMedia}:${rawThumbnails}`,
					'dynamic_media_items'
				);
				const cache = this._dynamicMediaItemsCache || (this._dynamicMediaItemsCache = Object.create(null));
				let mediaItems = cache[cacheKey];
				if (!mediaItems) {
					mediaItems = this.praseImageListToObjList(media);
					const thumbnailList = parseMediaList(thumbnails);
					// 服务端缩略图与原列表一一对应时直接使用，避免又退回外链原图。
					if (thumbnailList.length === mediaItems.length) {
						mediaItems.forEach((mediaItem, index) => {
							const candidate = thumbnailList[index];
							const thumb = this.getImageUrl(candidate);
							if (!thumb) return;
							if (mediaItem.fileType === 'video' && !mediaItem.hasExplicitCover) {
								const cover = resolveVideoPosterUrl({ fileUrl: mediaItem.fileUrl, fileType: 'video', coverUrl: thumb }, this.uploadsrc);
								if (cover) mediaItem.coverUrl = cover;
							} else if (mediaItem.fileType !== 'video' && !mediaItem.thumbUrl && getMediaType(thumb, this.uploadsrc) !== 'video') {
								mediaItem.thumbUrl = thumb;
							}
						});
					}
					cache[cacheKey] = mediaItems;
				}
				this._dynamicMediaItemCache.set(item, { media, thumbnails, items: mediaItems });
				return mediaItems;
			},
			// 图片网格渲染视图：一次取齐 visibleItems / extraCount，
			// 消除模板内对同一 item 的 getDynamicMediaItems 重复调用与重复 slice/length。
			getDynamicMediaView(item) {
				if (!item || typeof item !== 'object') {
					return { items: [], visibleItems: [], extraCount: 0 };
				}
				if (!this._mediaViewCache) this._mediaViewCache = new WeakMap();
				const items = this.getDynamicMediaItems(item);
				const entry = this._mediaViewCache.get(item);
				// 以 getDynamicMediaItems 的数组引用为校验：media 变化时自动重建，避免陈旧缓存
				if (entry && entry.items === items) return entry;
				const view = {
					items,
					visibleItems: items.slice(0, 6),
					extraCount: Math.max(0, items.length - 6)
				};
				this._mediaViewCache.set(item, view);
				return view;
			},
			hasDynamicMedia(item) {
				return this.getDynamicMediaItems(item).length > 0;
			},
			getDynamicMediaKey(item, img, imgIndex) {
				const mediaUrl = img && (img.fileUrl || img.coverUrl) ? (img.fileUrl || img.coverUrl) : 'empty';
				return this.getSafeMediaStateKey(`${this.getDynamicItemKey(item)}:${imgIndex}:${mediaUrl}`, 'media');
			},
			getDynamicMediaSource(img) {
				if (!img) return '';
				return img.fileType === 'video'
					? (resolveVideoPosterUrl(img, this.uploadsrc) || '')
					: img.fileUrl;
			},
			// 按 img 对象缓存原图/缩略图 URL 对：img 来自媒体缓存数组（引用稳定），
			// 避免渐进渲染每帧对每张图重复 resolveProductImageUrl 正则 + buildListThumbUrl。
			getDynamicMediaUrlPair(img) {
				if (!img || typeof img !== 'object') return null;
				if (!this._mediaUrlCache) this._mediaUrlCache = new WeakMap();
				const cached = this._mediaUrlCache.get(img);
				if (cached) return cached;
				const source = this.getDynamicMediaSource(img);
				const originalUrl = source ? this.getImageUrl(source) : '';
				const pair = {
					originalUrl,
					// 视频封面已是截图图像，不能再按普通图片生成缩略图，否则部分存储服务会返回空白图。
					thumbUrl: originalUrl
						? (img.fileType === 'video' ? originalUrl : (this.getImageUrl(img.thumbUrl) || this.getListThumbUrl(source)))
						: ''
				};
				this._mediaUrlCache.set(img, pair);
				return pair;
			},
			getDynamicMediaRemoteUrl(item, img, imgIndex) {
				const pair = this.getDynamicMediaUrlPair(img);
				const originalUrl = pair ? pair.originalUrl : '';
				if (!originalUrl) return '';
				const key = this.getDynamicMediaKey(item, img, imgIndex);
				return this.fallbackDynamicMediaKeys[key] ? originalUrl : (pair ? pair.thumbUrl : '');
			},
			shouldLoadDynamicMedia(item, img, imgIndex) {
				const key = this.getDynamicMediaKey(item, img, imgIndex);
				return !this.failedDynamicImageKeys[key] && !!this.getDynamicMediaRemoteUrl(item, img, imgIndex);
			},
			isDynamicMediaLoading(item, img, imgIndex) {
				return this.shouldLoadDynamicMedia(item, img, imgIndex) && !this.loadedDynamicMediaKeys[this.getDynamicMediaKey(item, img, imgIndex)];
			},
			handleDynamicMediaLoaded(item, img, imgIndex) {
				this.$set(this.loadedDynamicMediaKeys, this.getDynamicMediaKey(item, img, imgIndex), true);
			},
			retryDynamicMedia(item, img, imgIndex) {
				const key = this.getDynamicMediaKey(item, img, imgIndex);
				this.$delete(this.failedDynamicImageKeys, key);
				this.$delete(this.fallbackDynamicMediaKeys, key);
				this.$delete(this.loadedDynamicMediaKeys, key);
			},
			handleDynamicMediaLoadError(item, img, imgIndex) {
				const key = this.getDynamicMediaKey(item, img, imgIndex);
				const pair = this.getDynamicMediaUrlPair(img);
				const originalUrl = pair ? pair.originalUrl : '';
				const thumbUrl = pair ? pair.thumbUrl : '';
				this.$delete(this.loadedDynamicMediaKeys, key);
				if (!this.fallbackDynamicMediaKeys[key] && thumbUrl && thumbUrl !== originalUrl) {
					this.$set(this.fallbackDynamicMediaKeys, key, true);
					return;
				}
				if (!this.failedDynamicImageKeys[key]) this.$set(this.failedDynamicImageKeys, key, true);
			},

			resolveProductImageUrl(img) {
				if (img == null || img === '') return '';
				let raw = img;
				if (typeof raw === 'object' && raw !== null && !Array.isArray(raw)) {
					raw = raw.fileUrl || raw.filePath || raw.url || raw.src || raw.path || raw.image || '';
				}
				let url = String(raw).trim();
				if (!url) return '';
				const embeddedHttpIndex = url.search(/https?:\/\//i);
				if (embeddedHttpIndex > 0) {
					url = url.slice(embeddedHttpIndex);
				}
				while (url.includes('/files/files/')) {
					url = url.replace(/\/files\/files\//g, '/files/');
				}
				if (/^https?:\/\//i.test(url)) return url;
				if (url.startsWith('//')) return `https:${url}`;
				return normalizeImageUrl(url, this.uploadsrc);
			},
			getImageUrl(img) {
				return img ? this.resolveProductImageUrl(img) : '';
			},
			getListThumbUrl(img) {
				return buildListThumbUrl(img, this.uploadsrc, 400);
			},

			parseSpecList(specList) {
				return parseSpec(specList)
			},
			//根据输入的数组，计算得到一个IMG对象 list为图片list index为要获取的图片位置，location为获取封面还是原文件
			praseImageListToObjList(listStr) {
				let list = parseMediaList(listStr)
				//先将数组转为对象住宿
				let result = []
				for (var i = 0; i < list.length; i++) {
					const rawMedia = list[i];
					const mediaObject = rawMedia && typeof rawMedia === 'object' && !Array.isArray(rawMedia)
						? rawMedia
						: null;
					let tempUrl = mediaObject
						? (mediaObject.fileUrl || mediaObject.filePath || mediaObject.url || mediaObject.src || mediaObject.path || '')
						: rawMedia;
					// 保留原图地址。缩略图仅在列表渲染时按需生成，加载失败才能正确回退原图。
					tempUrl = this.getImageUrl(tempUrl)
					//根据链接，先判断是否是视频
					let isVideo = getMediaType(mediaObject || tempUrl, this.uploadsrc) === 'video'
					if (isVideo) {
						const coverUrl = resolveVideoPosterUrl(Object.assign({}, mediaObject || {}, { fileUrl: tempUrl }), this.uploadsrc);
						result.push({
							fileUrl: tempUrl, //文件地址
							coverUrl: coverUrl, //封面地址
							hasExplicitCover: !!(mediaObject && (mediaObject.coverUrl || mediaObject.thumbUrl || mediaObject.poster || mediaObject.thumbnailUrl || mediaObject.cover)),
							fileType: "video"
						})
					} else {
						result.push({
							fileUrl: tempUrl, //文件地址
							coverUrl: "", //封面地址
							thumbUrl: mediaObject ? this.getImageUrl(mediaObject.thumbUrl || mediaObject.thumbnailUrl || mediaObject.thumbnail) : '',
							fileType: "image"
						})
					}
				}
				return result;
			},
			isVideoUrl(img) {
				return getMediaType(img, this.uploadsrc) === 'video';
			},
			formatTime(updateTime) {
				return formatRelativeTimePrecise(updateTime);
			},
			// 动态卡片展示时间：与列表排序键同源（后端默认按 updateTime 倒序），
			// 缺 updateTime 的老数据回落 createTime，避免"排序靠前却显示很老的发布时间"的观感
			getDynamicDisplayTime(item) {
				if (!item) return '';
				return item.updateTime || item.update_time || item.createTime || item.create_time || '';
			},
			getTimelineOwnerId(item) {
				return getProductOwnerId(item);
			},
			getTimelineShopLink(item) {
				const nestedShop = item && item.shop;
				const direct = item && (item.shopLink || item.shop_link || item.storeLink);
				const nested = nestedShop && (nestedShop.shopLink || nestedShop.shop_link || nestedShop.link);
				return String(direct || nested || (isShareShopSession() ? getShareShopLink() : '') || '').trim();
			},
			getTimelineShopAvatar(item) {
				const nestedShop = item && item.shop;
				return String((item && (item.userAvatar || item.avatarUrl || item.avatar || item.shopLogo || item.ownerAvatar || item.avatarName)) ||
					(nestedShop && (nestedShop.avatar || nestedShop.logo || nestedShop.avatarUrl)) || '').trim();
			},
			getTimelineShopName(item) {
				const nestedShop = item && item.shop;
				return String((item && (item.userNickname || item.nickname || item.shopName || item.ownerNickname)) ||
					(nestedShop && (nestedShop.name || nestedShop.nickname)) || '').trim();
			},
			getTimelineInitialProducts(item) {
				const ownerId = this.getTimelineOwnerId(item);
				if (!ownerId) return selectTimelineInitialProducts([], item);
				const sameOwner = this.timelineProductsByOwner[ownerId] || [];
				return selectTimelineInitialProducts(sameOwner, item);
			},
			getTimelineLocatorContext(item) {
				if (this.mode !== 'all' && this.mode !== 'mine') return null;
				const ownerUserId = this.getTimelineOwnerId(item);
				const publish = resolveProductPublishTimestamp(item);
				return buildLocatorContext(item, {
					ownerUserId,
					shopLink: this.getTimelineShopLink(item),
					shopAvatar: this.getTimelineShopAvatar(item),
					shopName: this.getTimelineShopName(item),
					source: this.mode === 'mine' ? 'dynamic-mine' : 'dynamic-all',
					isOwner: this.isSelfOwnedItem(item),
					anchorDate: formatBusinessDate(item.createTime) || formatBusinessDate(publish.date),
					initialProducts: this.getTimelineInitialProducts(item)
				});
			},
			canOpenTimelineLocator(item) {
				if (this.mode !== 'all' && this.mode !== 'mine') return false;
				return canBuildLocatorContext(item, {
					ownerUserId: this.getTimelineOwnerId(item),
					shopLink: this.getTimelineShopLink(item)
				});
			},
			openTimelineLocator(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				const context = this.getTimelineLocatorContext(item);
				if (!context) {
					uni.showToast({ title: '商品信息不完整，请刷新后重试', icon: 'none' });
					return;
				}
				if (this.usePageTimelineLocator) {
					this.$emit('open-timeline-locator', context);
					return;
				}
				if (!this.$refs.productTimelineLocator) {
					uni.showToast({ title: '定位功能暂不可用，请稍后重试', icon: 'none' });
					return;
				}
				this.$refs.productTimelineLocator.open(context);
			},
			handleTimelineProductTap(item) {
				if (this.$refs.productTimelineLocator) this.$refs.productTimelineLocator.close();
				this.toDynamicDetail(item);
			},
				handleTimelineOwnerAction(payload) {
				const action = payload && payload.action;
				const item = payload && payload.item;
				if (!action || !item) return;
				if (action === 'edit') this.handleUpdate(item);
				else if (action === 'delete') this.handleDelete(item);
				else if (action === 'pin') this.handleSticky(item);
				else if (action === 'takeoff') this.handleTakeOff(item);
				else if (action === 'takeon') this.handleTakeOn(item);
				else if (action === 'refresh') this.handleRefresh(item);
				else if (action === 'download') this.handleDownload(item);
				else if (action === 'share') this.handleQuickShare(item);
				else if (action === 'buy') this.handleBuy(item);
				else if (action === 'cart') this.handleCart(item);
			},
			handleTimelineVisitorAction(payload) {
				const action = payload && payload.action;
				const item = payload && payload.item;
				if (!action || !item) return;
				if (action === 'download') this.handleDownload(item);
				else if (action === 'transfer') this.handleTransfer(item);
				else if (action === 'share') this.handleQuickShare(item);
				else if (action === 'buy') this.handleBuy(item);
				else if (action === 'cart') this.handleCart(item);
			},
			/**
			 * 通知定位弹窗「这个商品变了」，让它原地静默刷新。
			 *
			 * <p>走全局广播而不是 ref：动态列表在首页是被页面级弹窗接管的（本组件内的弹窗被
			 * v-if 关掉），拿不到 ref；搜索页 / 推送动态页用的才是本组件内的弹窗。
			 * 广播让两种情况都能生效，弹窗不在场时也自然无人响应。</p>
			 *
			 * @param {Object} payload { type: 'delete' | 'patch', productId, patch }
			 */
			notifyTimelineProductChanged(payload) {
				if (!payload || !payload.productId) return;
				uni.$emit('SHOP_PRODUCT_CHANGED', payload);
			},

			// 导航方法
			goToUser(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				const ownerUserId = this.getTimelineOwnerId(item);
				if (!item || !ownerUserId) return;
				uni.navigateTo({
					url: `/subpages/user/user?userId=${ownerUserId}`,
				});
			},

			toDynamicDetail(itemOrIndex, index, mediaIndex) {
				// 微信端 v-for 内对象参数经 key 反查列表项（见编译产物 data-event-opts 的 $0 查找路径），
				// 列表刷新/加载瞬间反查失败会得到 undefined/null，此时用 v-for 的 index 兜底取回当前项，
				// 避免误报"商品信息异常"。
				let item = null;
				if (itemOrIndex === null || itemOrIndex === undefined) {
					const idx = Number(index);
					if (Number.isInteger(idx) && idx >= 0 && idx < this.visibleDynamicList.length) {
						item = this.visibleDynamicList[idx];
					}
				} else {
					item = this.requireDynamicActionItem(itemOrIndex);
				}
				const productId = this.getDynamicProductId(item);
				if (!productId) {
					console.error('[动态列表] 商品ID解析失败，弹出"商品信息异常"');
					console.error('[动态列表] item=', this.safeJsonDump(item),
						'| dataset=', item && item.currentTarget && item.currentTarget.dataset);
					uni.showToast({ title: '商品信息异常，请刷新后重试', icon: 'none' });
					return;
				}
				const ownerUserId = this.getTimelineOwnerId(item);
				const url = buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
					id: productId,
					userId: ownerUserId,
					shopUserId: ownerUserId,
					shopLink: this.getTimelineShopLink(item),
					from: 'share',
					mediaIndex: Number.isInteger(mediaIndex) && mediaIndex > 0 ? mediaIndex : 0
				});
				uni.navigateTo({ url });
			},

			navigateTo(url) {
				uni.navigateTo({
					url,
				});
			},

			isSelfOwnedItem(item) {
				if (item && item.__isSelfOwnedItem === true) {
					return true;
				}
				let currentUserId = uni.getStorageSync('id');
				if (!currentUserId || currentUserId === 'null' || currentUserId === 'undefined') {
					currentUserId = uni.getStorageSync('userId');
				}
				if (!currentUserId || currentUserId === 'null' || currentUserId === 'undefined') {
					const userInfo = uni.getStorageSync('userInfo');
					currentUserId = userInfo && (userInfo.userId || userInfo.id);
				}
				const itemUserId = String((item && (
					item.__ownerUserId ||
					getProductOwnerId(item)
				)) || '');
				currentUserId = String(currentUserId || '');
				return !!currentUserId && !!itemUserId && currentUserId === itemUserId;
			},

			shouldUseMineActions(item) {
				return this.mode === 'mine' || (this.ownerAwareActions && this.mode === 'all' && this.isSelfOwnedItem(
					item));
			},

			shouldUseAllActions(item) {
				return this.mode === 'all' && !this.shouldUseMineActions(item);
			},

			// 内容展开/收起：状态保存在组件内部，避免直接修改父组件传入的 prop。
			handleExpand(item, index) {
				const key = this.getDynamicExpandKey(item, index);
				if (this.expandedItemKeys.indexOf(key) !== -1) {
					this.expandedItemKeys = this.expandedItemKeys.filter(itemKey => itemKey !== key);
				} else {
					this.expandedItemKeys = this.expandedItemKeys.concat(key);
				}
			},

			// 图片预览：直接预览原图，不再让点击事件穿透到详情页或输入控件。
			previewDynamicMedia(itemOrIndex, imgIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				if (!item) return;
				if (typeof uni.hideKeyboard === 'function') uni.hideKeyboard();
				const media = this.getDynamicMediaItems(item);
				const selected = media[imgIndex];
				if (!selected || !this.isImage(selected.fileUrl)) {
					this.toDynamicDetail(item);
					return;
				}
				const imageRows = media
					.map((mediaItem, index) => ({ mediaItem, index }))
					.filter(row => this.isImage(row.mediaItem.fileUrl));
				const urls = imageRows
					.map(row => this.getImageUrl(row.mediaItem.fileUrl))
					.filter(Boolean);
				const selectedIndex = imageRows.findIndex(row => row.index === imgIndex);
				if (!urls.length) return;
				uni.previewImage({
					urls,
					current: urls[Math.max(0, selectedIndex)],
					fail: err => console.error('❌ 预览失败原因:', err)
				});
			},
			previewImageArr(items, imgIndex) {
				const urls = (Array.isArray(items) ? items : []).map(url => this.getImageUrl(url)).filter(Boolean);
				if (!urls.length) return;
				uni.previewImage({ urls, current: urls[Math.min(imgIndex, urls.length - 1)] });
			},

			// 操作处理
			handleUpdate(item) {
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				uni.navigateTo({
					url: `/subpages/shop/addProduct/addProduct?id=${productId}`,
				});
			},
			requireProductActionId(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				const productId = getProductId(item);
				if (productId) return productId;
				console.error('[动态列表] 商品ID解析失败（编辑/删除），弹出"商品信息异常"');
				console.error('[动态列表] item=', this.safeJsonDump(item),
					'| dataset=', item && item.currentTarget && item.currentTarget.dataset);
				uni.showToast({ title: '商品信息异常，请刷新后重试', icon: 'none' });
				return '';
			},

			/**
			 * 删除商品
			 * @param {Object} item - 商品对象
			 */
			async handleDelete(item) {
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				uni.showModal({
					title: "提示",
					content: "确定要删除该商品吗？",
					success: async (res) => {
						if (res.confirm) {
							// 用户确认后先让弹窗里的商品立刻消失，不等接口返回；失败再回滚
							this.notifyTimelineProductChanged({ type: 'delete', productId });
							try {
								const result = await this.$post(
									`/product/delete/${productId}`, {}, {
										showLoading: false,
									}
								);
								if (isSuccessfulApiResponse(result)) {
									uni.showToast({
										title: result.message || "删除成功",
										icon: "success",
									});

									// 通知父组件刷新列表
									this.$emit('refresh-list', {
										action: 'delete',
										itemId: productId
									});
								} else {
									this.notifyTimelineProductChanged({ type: 'restore', productId });
									uni.showToast({
										title: (result && (result.message || result.msg)) || "删除失败",
										icon: "none",
									});
								}
							} catch (error) {
								this.notifyTimelineProductChanged({ type: 'restore', productId });
								console.error('[商品操作] 删除失败', error);
								uni.showToast({ title: '删除失败，请稍后重试', icon: 'none' });
							}
						}
					},
				});
			},


			/**
			 * 置顶商品
			 * @param {Object} item - 商品对象
			 */
			async handleSticky(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				if (!this._pinFlight) this._pinFlight = createSingleFlight();
				// 后端 /pin 是 toggle 语义：连点会把状态来回切，且提示按点击瞬间的快照算，
				// 快照过期后就会冒出与实际不符的"取顶成功"。同一商品在途的请求直接忽略。
				await this._pinFlight(productId, async () => {
					const isPinned = item && item.isPinned == 1;
					try {
						const result = await this.$post(
							`/product/${productId}/pin`, {}, {
								showLoading: false,
							}
						);
						if (isSuccessfulApiResponse(result)) {
							// 以服务端回写的真实状态为准，避免连点后本地快照过期造成状态/提示错位
							const nextPinned = resolvePinnedState(result, isPinned ? 0 : 1);
							this.$set(item, 'isPinned', nextPinned);
							uni.showToast({
								title: nextPinned === 1 ? '置顶成功' : '取顶成功',
								icon: "success",
							});
							// 通知父组件刷新列表
							this.$emit('refresh-list', {
								action: 'sticky',
								itemId: productId,
								isPinned: nextPinned
							});
							this.notifyTimelineProductChanged({
								type: 'patch',
								productId,
								patch: { isPinned: nextPinned }
							});
						} else {
							uni.showToast({
								title: (result && (result.message || result.msg)) || (isPinned ? '取顶失败' : '置顶失败'),
								icon: "none",
							});
						}
					} catch (error) {
						console.error('[商品操作] 置顶失败', error);
						uni.showToast({ title: '置顶失败，请稍后重试', icon: 'none' });
					}
				});
			},

			/**
			 * 上架/下架商品
			 * @param {Object} item - 商品对象
			 */
			async handleTakeOff(item) {
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				uni.showModal({
					title: "提示",
					content: "确定要下架该商品吗？",
					success: async (res) => {
						if (res.confirm) {
							try {
								const result = await this.$post(
									`/product/${productId}/unpublish`, {}, {
										showLoading: false,
									}
								);
								if (isSuccessfulApiResponse(result)) {
									this.$set(item, 'status', 2);
									uni.showToast({
										title: result.message || "下架成功",
										icon: "success",
									});
									// 通知父组件刷新列表
									this.$emit('refresh-list', {
										action: 'takeoff',
										itemId: productId
									});
									this.notifyTimelineProductChanged({ type: 'patch', productId, patch: { status: 2 } });
								} else {
									uni.showToast({
										title: (result && (result.message || result.msg)) || "下架失败",
										icon: "none",
									});
								}
							} catch (error) {
								console.error('[商品操作] 下架失败', error);
								uni.showToast({ title: '下架失败，请稍后重试', icon: 'none' });
							}
						}
					},
				});
			},

			handleTakeOn(item) {
				const productId = getProductId(item);
				if (!productId) return;
				uni.showModal({
					title: '提示',
					content: '确定要上架该商品吗？',
					success: async (modalResult) => {
						if (!modalResult.confirm) return;
						try {
							const result = await this.$post(`/product/${productId}/publish`, {}, { showLoading: false });
							if (isSuccessfulApiResponse(result)) {
								this.$set(item, 'status', 1);
								uni.showToast({ title: result.message || '上架成功', icon: 'success' });
								this.$emit('refresh-list', { action: 'takeon', itemId: productId });
								this.notifyTimelineProductChanged({ type: 'patch', productId, patch: { status: 1 } });
								return;
							}
							uni.showToast({ title: (result && result.message) || '上架失败', icon: 'none' });
						} catch (error) {
							console.error('[商品操作] 上架失败', error);
							uni.showToast({ title: '上架失败，请稍后重试', icon: 'none' });
						}
					}
				});
			},

			async handleRefresh(item) {
				const productId = getProductId(item);
				if (!productId) return;
				try {
					const result = await this.$post(`/product/${productId}/refresh`, {}, { showLoading: false });
					if (isSuccessfulApiResponse(result)) {
						const now = Date.now();
						this.$set(item, 'updateTime', now);
						this.$set(item, 'update_time', now);
						this.$set(item, 'relaCreateTime', now);
						this.$set(item, 'rela_create_time', now);
						uni.showToast({ title: result.message || '刷新成功', icon: 'success' });
						this.$emit('refresh-list', { action: 'refresh', itemId: productId, moveToTop: true });
						return;
					}
					uni.showToast({ title: (result && result.message) || '刷新失败', icon: 'none' });
				} catch (error) {
					console.error('[商品操作] 刷新失败', error);
					uni.showToast({ title: '刷新失败，请稍后重试', icon: 'none' });
				}
			},

			// 纯派生结果记忆化：以 item 对象引用为键（WeakMap，不触发 Vue 响应式），
			// 避免渐进渲染每帧对已显示卡片全量重算规格/价格。
			_getItemMemo(item, key, factory) {
				if (!item || typeof item !== 'object') {
					return typeof factory === 'function' ? factory() : undefined;
				}
				if (!this._itemDerivedCache) {
					this._itemDerivedCache = new WeakMap();
				}
				let slot = this._itemDerivedCache.get(item);
				if (!slot) {
					slot = {};
					this._itemDerivedCache.set(item, slot);
				}
				if (!(key in slot)) {
					slot[key] = factory();
				}
				return slot[key];
			},

			// 规格处理
			transformSpecDataList(item) {
				const specList = item && item.specDetailList;
				if (!specList) return [];
				return this._getItemMemo(item, 'specData', () => transformSpecData(specList));
			},

			// 获取所有尺码（去重）
			getAllSizes(item) {
				if (!item || !item.specDetailList) {
					return [];
				}
				return this._getItemMemo(item, 'allSizes', () => {
					const allSizes = new Set();
					const colorData = this.transformSpecDataList(item);

					colorData.forEach(color => {
						if (color && color.sizes) {
							color.sizes.forEach(size => {
								if (size && size.size) { // 修复：应该是 size.size 而不是 size.name
									allSizes.add(size.size);
								}
							});
						}
					});

					return Array.from(allSizes).sort();
				});
			},


			hasVisiblePrice(item) {
				if(this.getDynamicFlash(item))return true;
				// mode 影响可见性判断，纳入缓存键
				return this._getItemMemo(item, 'hasVisiblePrice_' + this.mode, () => {
					if (this.isZeroPriceProduct(item)) return false;
					const priceText = this.getDisplayPriceText(item);
					if (!priceText) return false;

					const priceNum = this.getDisplayPriceNum(item);

					if (this.mode === 'mine') {
						return priceNum > 0;
					}

					return true;
				});
			},

			isZeroPriceProduct(item) {
				return this._getItemMemo(item, 'isZeroPrice', () => {
					if (!item) return false;

					const parsePrice = (raw) => {
						if (raw === undefined || raw === null || raw === '') return null;
						if (typeof raw === 'object') {
							if (raw.price !== undefined) return parsePrice(raw.price);
							if (raw.value !== undefined) return parsePrice(raw.value);
							return null;
						}

						const value = String(raw).trim();
						if (!value) return null;
						const match = value.match(/-?[0-9]+(?:\.[0-9]+)?/);
						if (!match) return null;
						const price = Number(match[0]);
						return Number.isFinite(price) ? price : null;
					};

					const candidates = [
						item.displayPrice,
						item.price,
						item.displayPriceNum,
						item.priceNum,
						item.fixedPrice
					];

					for (const candidate of candidates) {
						const price = parsePrice(candidate);
						if (price !== null) return price === 0;
					}

					return false;
				});
			},

            async loadDynamicMarketing(){
                const products=this.dynamicList,mode=this.mode;
                this.marketingError='';
                if(mode!=='all' && mode!=='mine'){this.marketingContexts={};return;}
                try{
                    const contexts=await loadFeedMarketing(products,u=>this.$get(u,{}, {showLoading:false,showError:false}),(u,d)=>this.$post(u,d,{showLoading:false,showError:false}));
                    if(products===this.dynamicList && mode===this.mode)this.marketingContexts=contexts;
                }catch(e){if(products===this.dynamicList && mode===this.mode){this.marketingContexts={};this.marketingError=e.message||'优惠加载失败';}}
            },
            getDynamicMarketing(item){return (this.mode==='all'||this.mode==='mine')?this.marketingContexts[getProductOwnerId(item)]||{offers:[],prices:{}}:{offers:[],prices:{}};},
            getDynamicFlash(item){const context=this.getDynamicMarketing(item);return productFlash(item,context.offers,context.prices);},
            getDisplayPriceText(item){return marketingPriceText(item,this.getDynamicMarketing(item).prices,this.getOriginalPriceText(item));},

			getOriginalPriceText(item) {
				return this._getItemMemo(item, 'displayPriceText', () => {
					if (!item) return '';
					const pickTextValue = (raw) => {
						if (raw === undefined || raw === null) return '';
						if (typeof raw === 'object') {
							const v = raw && (raw.price !== undefined ? raw.price : (raw.value !== undefined ? raw.value :
								null));
							if (v === undefined || v === null) return '';
							if (typeof v === 'object') return '';
							return String(v).trim();
						}
						return String(raw).trim();
					};
					const displayPriceText = pickTextValue(item.displayPrice);
					if (displayPriceText) return displayPriceText;
					const priceText = pickTextValue(item.price);
					if (priceText) return priceText;
					return '';
				});
			},

			getDisplayPriceNum(item) {
				return this._getItemMemo(item, 'displayPriceNum', () => {
					if (!item) return 0;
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

					const n1 = tryParseNumber(item.displayPriceNum);
					if (n1 !== null) return n1;
					const n2 = tryParseNumber(item.priceNum);
					if (n2 !== null) return n2;
					const n3 = tryParseNumber(item.displayPrice);
					if (n3 !== null) return n3;
					const n4 = tryParseNumber(item.price);
					if (n4 !== null) return n4;
					return 0;
				});
			},

			// 获取规格概览（例如：3色5码）
			getSpecSummary(item) {
				if (!item.specDetailList || item.specDetailList.length === 0) {
					return '';
				}
				return this._getItemMemo(item, 'specSummary', () => {
					try {
						const specData = this.transformSpecDataList(item);
						const colorCount = specData.length;

						const allSizes = new Set();
						specData.forEach(color => {
							if (color.sizes && color.sizes.length > 0) {
								color.sizes.forEach(size => {
									allSizes.add(size.size);
								});
							}
						});

						return `${colorCount}色${allSizes.size}码`;
					} catch (e) {
						console.error('获取规格概览失败:', e);
						return '';
					}
				});
			},

			handleCart(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				const productId = getProductId(item);
				if (!item || !productId) return;
				// 直接设置当前商品并打开规格选择弹窗
				this.currentProduct = {
					...item,
					id: productId,
					selectedColor: null,
					selectedSize: null
				};
				this.$emit("open-spec", { item: this.currentProduct, mode: "cart" });
			},

			handleBuy(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				const productId = getProductId(item);
				if (!item || !productId) return;
				// 直接设置当前商品并打开规格选择弹窗
				this.currentProduct = {
					...item,
					id: productId,
					selectedColor: null,
					selectedSize: null
				};
				this.$emit("open-spec", { item: this.currentProduct, mode: "buy" });
			},

			/**
			 * 分享商品
			 */
			async handleShare(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				if (!item || !item.id) return;
				try {
					// 获取第一张图片
					const images = this.parseSpecList(item.imageList);
					const imageUrl = images && images.length > 0 ?
						this.getImageUrl(images[0]) :
						'/static/share.jpg';

					// 微信小程序分享
					uni.showShareMenu({
						withShareTicket: true,
						menus: ['shareAppMessage', 'shareTimeline']
					});

					// 提示用户点击右上角分享
					uni.showToast({
						title: '请点击右上角分享',
						icon: 'none',
						duration: 2000
					});

					// 设置分享内容（通过onShareAppMessage）
					// 动态/feed 场景：item.id 是动态ID，商品ID 在 productInfo.productId，跳转必须用商品ID
					const shareProductId = getProductId(item);
					this.$emit('set-share-data', {
						title: item.name,
						path: buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
							id: shareProductId,
							userId: this.getTimelineOwnerId(item),
							shopUserId: this.getTimelineOwnerId(item),
							shopLink: this.getTimelineShopLink(item),
							from: 'share'
						}),
						imageUrl: imageUrl
					});
				} catch (error) {
					console.error('分享失败:', error);
					uni.showToast({
						title: '分享失败',
						icon: 'none'
					});
				}
			},
			/**
			 * 直接分享商品给微信好友
			 */
			async handleShareToFriend(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				if (!item || !item.id) return;
				// 获取第一张图片（走缩略图压缩，减小分享卡片体积）
				const images = this.parseSpecList(item.imageList);
				const imageUrl = images && images.length > 0 ?
					posterListThumbUrl(images[0]) :
					'/static/share.jpg';

				// 构建完整的分享链接（动态/feed 场景：item.id 是动态ID，跳转必须用商品ID）
				const shareProductId = getProductId(item);
				if (!shareProductId) {
					console.warn('[handleShareToFriend] 无法解析分享商品ID，item:', item);
				}
				const sharePath = buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
					id: shareProductId,
					userId: this.getTimelineOwnerId(item),
					shopUserId: this.getTimelineOwnerId(item),
					shopLink: this.getTimelineShopLink(item),
					from: 'share'
				});
				const fullPath = `${uploadUrl}${sharePath}`;
				const shareTitle = item.name;
				const shareDesc = item.description;

				// #ifdef APP-PLUS
				try {
					await this.$refs.shareCoverCrop.share({
						title: shareTitle,
						summary: shareDesc,
						imageUrl: imageUrl,
						path: sharePath
					});
				} catch (error) {
					console.error('分享处理失败:', error);
				}
				// #endif

				// #ifdef H5
				const h5ShareUrl = `${window.location.origin}/#${sharePath}`;

				// 优先使用 Web Share API
				if (navigator.share) {
					try {
						await navigator.share({
							title: shareTitle,
							text: shareDesc,
							url: h5ShareUrl,
						});
						uni.showToast({
							title: '分享成功',
							icon: 'success',
							duration: 2000
						});
					} catch (err) {
						// 用户取消分享不进这里（AbortError），仅在真正失败时降级
						if (err.name !== 'AbortError') {
							console.error('Web Share 失败:', err);
							this.copyShareLink(h5ShareUrl);
						}
					}
				} else {
					this.copyShareLink(h5ShareUrl);
				}
				// #endif
			},

			/**
			 * H5 降级：复制链接到剪贴板
			 */
			copyShareLink(url) {
				if (navigator.clipboard) {
					navigator.clipboard.writeText(url).then(() => {
						uni.showToast({
							title: '链接已复制，去粘贴分享吧',
							icon: 'none',
							duration: 2000
						});
					}).catch(() => {
						uni.showToast({
							title: '复制失败',
							icon: 'none',
							duration: 2000
						});
					});
				} else {
					// 兼容旧浏览器
					const input = document.createElement('input');
					input.value = url;
					input.style.position = 'fixed';
					input.style.opacity = '0';
					document.body.appendChild(input);
					input.select();
					try {
						document.execCommand('copy');
						uni.showToast({
							title: '链接已复制，去粘贴分享吧',
							icon: 'none',
							duration: 2000
						});
					} catch (e) {
						uni.showToast({
							title: '复制失败',
							icon: 'none',
							duration: 2000
						});
					}
					document.body.removeChild(input);
				}
			},

			/**
			 * 收藏/取消收藏商品
			 * ✅ 修复: 增强错误处理和参数验证
			 */
			async handleCollect(item) {
				// ✅ 修复: 检查商品ID是否存在
				if (!item || !item.id) {
					console.error('❌ 收藏失败: 商品ID不存在', item);
					uni.showToast({
						title: '商品信息错误',
						icon: 'none'
					});
					return;
				}

				// 检查登录状态
				const token = uni.getStorageSync('token');
				if (!token) {
					uni.showToast({
						title: '请先登录',
						icon: 'none',
						duration: 2000
					});
					// ✅ 修复: 提示登录后跳转到登录页
					setTimeout(() => {
						uni.navigateTo({
							url: '/subpages/auth/login'
						});
					}, 1500);
					return;
				}

				try {
					// ✅ 修复: 显示加载提示
					uni.showLoading({
						title: '处理中...',
						mask: true
					});

					console.log(' 发送收藏请求:', {
						productId: item.id,
						isCollected: item.isCollected
					});

					// 调用后端收藏API
					const res = await this.$post('/product/collect', {
						productId: item.id
					}, {
						showLoading: false
					});

					console.log(' 收藏响应:', res);

					// ✅ 修复: 更完善的响应判断
					if (isSuccessfulApiResponse(res)) {
						// 切换收藏状态
						const newStatus = !item.isCollected;
						this.$set(item, 'isCollected', newStatus);

						uni.hideLoading();
						uni.showToast({
							title: newStatus ? '收藏成功' : '取消收藏',
							icon: 'success',
							duration: 1500
						});
					} else {
						// ✅ 修复: 显示具体错误信息
						throw new Error(res?.message || res?.msg || '操作失败');
					}
				} catch (error) {
					uni.hideLoading();
					console.error('❌ 收藏操作失败:', error);

					// ✅ 修复: 更友好的错误提示
					let errorMsg = '操作失败';
					if (error && error.message) {
						errorMsg = error.message;
					} else if (error && error.errMsg) {
						errorMsg = error.errMsg;
					}

					uni.showToast({
						title: errorMsg,
						icon: 'none',
						duration: 2000
					});
				}
			},

			/**
			 * 联系商品发布者
			 * ✅ 修复: 修正页面路径和sessionId生成，增强userId获取
			 */
			async handleContact(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				const ownerUserId = this.getTimelineOwnerId(item);
				if (!item || !getProductId(item) || !ownerUserId) {
					uni.showToast({
						title: '商品信息错误',
						icon: 'none'
					});
					return;
				}

				// 检查登录状态
				const token = uni.getStorageSync('token');
				if (!token) {
					uni.showToast({
						title: '请先登录',
						icon: 'none',
						duration: 2000
					});
					setTimeout(() => {
						uni.navigateTo({
							url: '/subpages/auth/login'
						});
					}, 1500);
					return;
				}

				const chatTitle = item.userNickname || item.name || item.productName || '店主';
				// 甲方（2026-09-28）：「联系TA → 在线聊天」要把**这个商品**做成卡片带进聊天。
				// 列表 item 字段不一定全（部分来源很薄），所以这里允许"按商品ID回查详情补全"，
				// 补不全就不带商品（绝不发一张"商品 + 灰占位图"的残缺卡片）。
				const product = await this.resolveContactProductPayload(item);
				this.$emit('open-contact', {
					targetUserId: ownerUserId,
					chatTitle: chatTitle,
					product: product
				});
			},

			/** 商品卡片信息是否可用（ID + 名称 + 真实图片，三者缺一不发） */
			isContactProductUsable(product) {
				if (!product) return false;
				if (!product.productId) return false;
				if (!product.productName) return false;
				const img = String(product.productImg || '');
				if (!/^(https?:)?\/\//i.test(img)) return false;
				if (img === '/static/default-product.jpg') return false;
				return true;
			},

			/**
			 * 组装「联系TA」要带进聊天的商品信息；列表 item 字段不全时按商品ID回查详情补全。
			 * @returns {Promise<Object|null>} 不可用则返回 null（调用方据此不带商品）
			 */
			async resolveContactProductPayload(item) {
				let payload = this.buildContactProductPayload(item);
				if (this.isContactProductUsable(payload)) return payload;

				const productId = (payload && payload.productId) || getProductId(item) || (item && item.id);
				if (!productId) {
					console.warn('[商品卡片] 列表 item 拿不到商品ID，本次不带商品', item && item.id);
					return null;
				}
				try {
					const res = await this.$get(`/product/${productId}`, {}, {
						showLoading: false,
						showError: false
					});
					const detail = res && (res.data || null);
					if (detail) {
						const merged = this.buildContactProductPayload(Object.assign({}, item, detail, {
							id: detail.id || productId
						}));
						if (this.isContactProductUsable(merged)) {
							console.log('[商品卡片] 已按商品ID回查补全', productId);
							return merged;
						}
						payload = merged || payload;
					}
				} catch (e) {
					console.warn('[商品卡片] 按商品ID回查详情失败:', productId, e);
				}
				console.warn('[商品卡片] 商品信息不完整，本次不带商品（避免发出残缺卡片）:', payload);
				return null;
			},

			/**
			 * 「联系TA」带进聊天的商品信息。
			 *
			 * 字段名与 utils/chatProductCard.js 的卡片结构一致；聊天页要求
			 * 图片 + 名称同时有值才弹卡片，所以商品没图时用默认图兜底。
			 */
			buildContactProductPayload(item) {
				if (!item || typeof item !== 'object') return null;

				// 图片：候选地址按"列表卡片自己渲染成功的那个"优先，逐个校验必须是可用的 http(s) 地址。
				// 之前只取原图，某些来源（搜索结果/推送动态）的 item 里图片字段为空或不是 http 地址，
				// 结果卡片渲染成一块空白灰底。
				const mediaItems = this.getDynamicMediaItems(item);
				const first = mediaItems && mediaItems.length ? mediaItems[0] : null;
				const candidates = [
					first ? this.getDynamicMediaRemoteUrl(item, first, 0) : '',
					first ? this.getDynamicMediaSource(first) : '',
					item.mainImage,
					item.coverUrl,
					item.cover,
					item.imageUrl,
					item.pic,
					item.thumbUrl
				];
				let productImg = '';
				for (let i = 0; i < candidates.length; i++) {
					const url = this.getImageUrl(candidates[i]);
					if (url && /^(https?:)?\/\//i.test(url)) {
						productImg = url;
						break;
					}
				}

				// 标题：与本组件卡片同一口径（`name` 为空回退 `description`），压成单行。
				// 实测线上有商品 name 就是空的、标题在 description 里（形如
				// "#上身合集图\nChrome Hearts/克罗心 拼皮伐木长裤-黑"）。
				const rawName = item.name || item.productName || item.title ||
					this.getDynamicDescription(item) || item.description || '';
				const name = String(rawName).replace(/\s+/g, ' ').trim();

				// 注意：这里**不做 '商品' / 默认图 兜底** —— 兜底会让"YouTube空的商品对象"
				// 也发出一张"商品 + 灰占位图"的残缺卡片（消息里点「去购买」还会报信息不全）。
				// 是否可用交给调用方 isContactProductUsable 判断，不可用则回查详情或干脆不发。
				const priceLabel = item.displayPriceLabel ? String(item.displayPriceLabel).trim() : '';
				return {
					productId: getProductId(item) || item.id || '',
					productName: name,
					productImg: productImg,
					productPrice: this.hasVisiblePrice(item) ? this.getDisplayPriceText(item) : priceLabel
				};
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
						if (isSuccessfulApiResponse(result) && result.data) {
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

			/**
			 * 下载商品图片（适配小程序 / APP / H5）
			 */
			async handleDownload(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				if (!item) return;
				const images = this.parseSpecList(item.imageList).slice();

				if (!images || images.length === 0) {
					uni.showToast({ title: '暂无图片', icon: 'none' });
					return;
				}

				const downloads = images.map(media => {
					const url = this.getImageUrl(media);
					return url ? { url, type: resolveDownloadMediaType(media, url) } : null;
				}).filter(Boolean);
				const urls = downloads.map(media => media.url);
				const total = urls.length;

				uni.showLoading({ title: `正在下载 0/${total}`, mask: false });

				const { successCount, fallbackCount, fallbackUrls } = await batchDownloadMedia(urls, {
					getType: (url, i) => downloads[i].type,
					getFilename: (url, i) => {
						const ext = downloads[i].type === 'video' ? '.mp4' : '.jpg';
						return `product_${i + 1}_${Date.now()}${ext}`;
					},
					resolveUrl: async (url) => {
						try {
							const result = await this.$image.uploadFromUrl(url, 'images/product', 3, false, { showLoading: false });
							if (isSuccessfulApiResponse(result) && result.data) {
								const filePath = result.data.filePath ?? result.data.path ?? result.data.url ?? '';
								return filePath ? this.getImageUrl(filePath) : '';
							}
						} catch (e) {}
						return '';
					},
					onProgress: (current, count, detail) => {
						uni.showLoading({ title: formatDownloadLoadingTitle(current, count, detail), mask: false });
					}
				});

				uni.hideLoading();

				if (successCount > 0) {
					// #ifdef H5
					uni.showToast({ title: `已触发${successCount}个文件下载`, icon: 'success', duration: 2000 });
					// #endif
					// #ifndef H5
					uni.showToast({ title: `已保存${successCount}张图片`, icon: 'success', duration: 2000 });
					// #endif
				} else if (fallbackCount > 0) {
					// #ifdef H5
					try {
						if (fallbackUrls.length && typeof window !== 'undefined' && window.open) {
							window.open(fallbackUrls[0], '_blank');
						}
					} catch (e) {}
					if (fallbackUrls.length > 1) {
						try { uni.setClipboardData({ data: fallbackUrls.join('\n') }); } catch (e) {}
					}
					uni.showToast({
						title: fallbackUrls.length > 1
							? '已打开首图，全部链接已复制' : '已在新标签页打开图片，可右键另存为',
						icon: 'none', duration: 3500
					});
					// #endif
					// #ifndef H5
					try {
						if (fallbackUrls.length) { uni.setClipboardData({ data: fallbackUrls.join('\n') }); }
					} catch (e) {}
					uni.showToast({
						title: '图片链接已复制，请在系统浏览器中打开保存',
						icon: 'none', duration: 3500
					});
					// #endif
				} else {
					uni.showToast({ title: '下载失败', icon: 'none' });
				}

				setTimeout(() => {
					this.copyText(item.description);
				}, 500);
			},

			/**
			 * 一键转存商品到自己店铺
			 * 跳转到转存页面进行加价设置后转存
			 */
			//一键转存图片缓存
			collapseDuplicateFilesInString(s) {
				if (s == null || typeof s !== 'string') return s;
				let out = s;
				while (out.includes('/files/files/')) {
					out = out.replace(/\/files\/files\//g, '/files/');
				}
				return out;
			},
			collapseDuplicateFilesInMediaRaw(value) {
				if (value === null || value === undefined) return value;
				if (typeof value === 'string') {
					return this.collapseDuplicateFilesInString(value);
				}
				if (Array.isArray(value)) {
					return value.map((item) => {
						if (item == null) return item;
						if (typeof item === 'string') return this.collapseDuplicateFilesInString(item);
						if (typeof item === 'object' && !Array.isArray(item)) {
							const o = {
								...item
							};
							['url', 'src', 'path', 'filePath', 'image', 'img'].forEach((k) => {
								if (typeof o[k] === 'string') {
									o[k] = this.collapseDuplicateFilesInString(o[k]);
								}
							});
							return o;
						}
						return item;
					});
				}
				if (typeof value === 'object') {
					const o = {
						...value
					};
					['url', 'src', 'path', 'filePath', 'image', 'img'].forEach((k) => {
						if (typeof o[k] === 'string') {
							o[k] = this.collapseDuplicateFilesInString(o[k]);
						}
					});
					return o;
				}
				return value;
			},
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
			/**
			 * 一键转存：优先 downloadFile → batch → dto；若 download 失败（如外链不在合法域名列表），
			 * 与 handleDownload 相同：改由 uploadFromUrl 服务端拉取；展示地址优先 filePath。
			 */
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
						if (!/^https?:\/\//i.test(trimmed)) return {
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
							if (isSuccessfulApiResponse(result) && result.data) {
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
						// await Promise.all(
						// 	tempRows.map(async (r, i) => {
						// 		const slot = batchResult.data[i];
						// 		let meta = metaFromBatchSlotItem(slot);
						// 		const ok =
						// 			slot &&
						// 			slot.success &&
						// 			Number(meta.docId) > 0 &&
						// 			meta.filePathOrUrl;
						// 		if (!ok) {
						// 			try {
						// 				const upRes = await this.$image.upload(
						// 					'/local-file/upload/dto',
						// 					r.temp,
						// 					{ path: 'images/product', sourceType: 3 },
						// 					{ showLoading: false }
						// 				);
						// 				if (upRes && upRes.data) {
						// 					meta = {
						// 						docId: upRes.data.docId ?? upRes.data.id ?? null,
						// 						filePathOrUrl:
						// 							upRes.data.fileUrl ??
						// 							upRes.data.filePath ??
						// 							upRes.data.path ??
						// 							upRes.data.url ??
						// 							'',
						// 					};
						// 				}
						// 			} catch (e2) {}
						// 		}
						// 		const n = Number(meta.docId);
						// 		if (Number.isFinite(n) && n > 0 && meta.filePathOrUrl) {
						// 			slotResults.set(r.index, { n, displayUrl: this.getImageUrl(meta.filePathOrUrl) });
						// 		}
						// 	})
						// );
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
				const rawImageList = this.collapseDuplicateFilesInMediaRaw(
					item.imageList ?? item.images ?? item.image ?? item.imageUrls ?? item.picUrls ?? ''
				);
				const rawDetailList = this.collapseDuplicateFilesInMediaRaw(
					item.detailList ?? item.detailImages ?? item.detailImageList ?? ''
				);
				const needMain = this.normalizeMediaListInputForTransfer(rawImageList).length;
				const needDetail = this.normalizeMediaListInputForTransfer(rawDetailList).length;
				const hadCachedSomething =
					existed &&
					((Array.isArray(existed.imageList) && existed.imageList.length > 0) ||
						(Array.isArray(existed.detailList) && existed.detailList.length > 0));
				if (existed && existed.__mediaUploaded && hadCachedSomething) {
					return;
				}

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
					
					console.log("imagesRes", imagesRes)
					console.log("detailRes", detailRes)

					const gotAny =
						imagesRes.uploadedList.length > 0 || detailRes.uploadedList.length > 0;
					const nothingToUpload = needMain === 0 && needDetail === 0;
					const markDone = nothingToUpload || gotAny;

					uni.setStorageSync(storageKey, {
						imageList: imagesRes.uploadedList,
						detailList: detailRes.uploadedList,
						imageDocIds: imagesRes.uploadedDocIds,
						detailDocIds: detailRes.uploadedDocIds,
						mainImageDocId: imagesRes.uploadedDocIds && imagesRes.uploadedDocIds.length ? imagesRes
							.uploadedDocIds[0] : null,
						__mediaUploaded: markDone,
						__mediaUploadedAt: Date.now(),
					});

					// 错误提示可能没有用 暂时去掉
					// if (!nothingToUpload && !gotAny) {
					// 	uni.showToast({
					// 		title: '图片转存失败，转存页将使用原图链接',
					// 		icon: 'none',
					// 		duration: 2500,
					// 	});
					// }
				} catch (e) {
					throw e;
				} finally {
					if (!silent) {
						uni.hideLoading();
					}
				}
			},

			async handleTransfer(itemOrIndex) {
				if (!this.allowFeatureEntry('oneClickTransfer')) return;
				const item = this.requireDynamicActionItem(itemOrIndex);
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				// 检查登录状态
				const token = uni.getStorageSync('token');
				if (!token) {
					uni.showToast({
						title: '请先登录',
						icon: 'none'
					});
					return;
				}

				// 检查是否是自己的商品
				if (this.isSelfOwnedItem(item)) {
					uni.showToast({
						title: '这是您自己的商品',
						icon: 'none'
					});
					return;
				}

				const displayPriceText = this.getDisplayPriceText(item);
				const displayPriceNum = this.getDisplayPriceNum(item);
				const displayPriceLabel = item && item.displayPriceLabel !== undefined && item.displayPriceLabel !==
					null ? String(item.displayPriceLabel) : '';

				const query = [
					`transferId=${encodeURIComponent(productId)}`,
					`displayPrice=${encodeURIComponent(displayPriceText || '')}`,
					`displayPriceNum=${encodeURIComponent(displayPriceNum || 0)}`,
					`displayPriceLabel=${encodeURIComponent(displayPriceLabel || '')}`,
				].join('&');

				// 转存页优先请求最新详情；若测试库结构尚未同步导致详情接口失败，
				// 使用首页当前已展示的完整商品数据兜底，避免页面直接加载失败。
				try {
					const cachedProduct = JSON.parse(JSON.stringify(item));
					uni.setStorageSync(`transferProduct_source_${productId}`, {
						data: cachedProduct,
						ts: Date.now()
					});
				} catch (error) {
					console.warn('[一键转存] 缓存来源商品失败', error);
				}

				// // 后台转存图片（不阻塞跳转），转存页会轮询 apply 缓存
				// this.cacheTransferMediaForItem(item, {
				// 	silent: true
				// }).catch(() => {});

				uni.navigateTo({
					url: `/subpages/shop/transferProduct/transferProduct?${query}`
				});
			},

			/**
			 * 一键分享商品（我的模块）
			 * 支持分享到微信好友和朋友圈
			 */
			async handleQuickShare(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				const productId = getProductId(item);
				if (!item || !productId) return;
				if (!item.id) this.$set(item, 'id', productId);
				// 检查登录状态
				const token = uni.getStorageSync('token');
				if (!token) {
					uni.showToast({
						title: '请先登录',
						icon: 'none'
					});
					return;
				}

				this.currentShareItem = item;
				this.shareImageUrl = ''; // 重置
				this.$emit('open-share-popup', item);
				// this.generateShareImage(item);
			},

			// 关闭分享弹窗
			closeSharePopup() {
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

				// 动态/feed 场景：currentShareItem.id 是动态ID，分享跳转必须用商品ID
				const shareProductId = getProductId(this.currentShareItem);
				const path = buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
					id: shareProductId,
					userId: this.getTimelineOwnerId(this.currentShareItem),
					shopUserId: this.getTimelineOwnerId(this.currentShareItem),
					shopLink: this.getTimelineShopLink(this.currentShareItem),
					from: 'share'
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
					const priceText = this.hasVisiblePrice(item) ? `¥${this.getDisplayPriceText(item)}` : '价格私密';

					// 绘制价格文字
					ctx.setFillStyle('#e64340'); // 红色
					ctx.setFontSize(40);
					ctx.font = 'bold 40px sans-serif';

					// 垂直居中
					// 文字基线在底部，大概在 y = imageH + (footerH + fontSize)/2 - 稍微调整
					// 或者更简单的：imageH + footerH/2 + 10
					ctx.fillText(priceText, 20, imageH + 55);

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

			handleWeixinShareButtonClick() {
				if (!this.currentShareItem) return;
				setTimeout(() => {
					this.closeSharePopup();
				}, 300);
			},

			handleShareToMoments() {
				const item = this.currentShareItem;
				if (!item) return;
				this.closeSharePopup();

				// 修复：只使用 description，如果没有 description 则使用 name，避免重复
				// 修复：不包含价格标签
				const shareText = item.description || item.name || '商品分享';

				uni.setClipboardData({
					data: shareText,
					success: () => {
						this.downloadImagesForShare(item);
						uni.showToast({
							title: '文字已复制，图片已批量下载',
							icon: 'none',
							duration: 2000
						});
					}
				});
			},

			// 分享给好友
			shareToFriend() {
				if (!this.currentShareItem) return;

				// 构建分享数据
				const shareData = this.prepareShareData();
				if (!shareData) return;

				// #ifdef MP-WEIXIN
				uni.showShareMenu({
					withShareTicket: true,
					menus: ['shareAppMessage', 'shareTimeline']
				});
				this.$emit('set-share-data', {
					title: shareData.title,
					path: shareData.path,
					imageUrl: shareData.imageUrl
				});
				uni.showToast({
					title: '请点击右上角分享',
					icon: 'none',
					duration: 2000
				});
				return;
				// #endif

				// #ifdef APP-PLUS
				// 统一方案：与小程序端一致发小程序卡片（type:5）。
				// 旧的 type:0 网页分享 href 是相对路径，微信里打开是死链，已废弃
				shareMiniProgramToWeChatFriend({
					title: shareData.title,
					summary: shareData.desc,
					imageUrl: shareData.imageUrl,
					path: appendFxUserId(shareData.path),
					onSuccess: () => {
						uni.showToast({ title: '已分享给好友', icon: 'none' });
					}
				}).catch(() => {});
				// #endif

				// #ifdef H5
				this.h5Share(shareData);
				// #endif
			},

			// 分享到朋友圈
			shareToMoment() {
				if (!this.currentShareItem) return;

				const shareData = this.prepareShareData();
				if (!shareData) return;

				// #ifdef MP-WEIXIN
				uni.showShareMenu({
					withShareTicket: true,
					menus: ['shareAppMessage', 'shareTimeline']
				});
				this.$emit('set-share-data', {
					title: shareData.title,
					path: shareData.path,
					imageUrl: shareData.imageUrl
				});
				uni.showToast({
					title: '请点击右上角分享 -> 分享到朋友圈',
					icon: 'none',
					duration: 2000
				});
				return;
				// #endif

				// #ifdef APP-PLUS
				uni.share({
					provider: "weixin",
					scene: "WXSenceTimeline",
					type: 0,
					title: shareData.title,
					imageUrl: shareData.imageUrl,
					success: () => {
						uni.showToast({
							title: "已分享到朋友圈",
							icon: "success"
						});
					},
					fail: (err) => {
						console.error('分享失败:', err);
						uni.showToast({
							title: "分享失败",
							icon: "none"
						});
					}
				});
				// #endif

				// #ifdef H5
				this.h5Share(shareData);
				// #endif
			},

			/**
			 * H5 端分享（Web Share API + 降级复制链接）
			 */
			async h5Share(shareData) {
				const h5Url = `${window.location.origin}/#${shareData.path}`;

				if (navigator.share) {
					try {
						await navigator.share({
							title: shareData.title,
							text: shareData.desc,
							url: h5Url,
						});
						uni.showToast({
							title: '分享成功',
							icon: 'success',
							duration: 2000
						});
					} catch (err) {
						if (err.name !== 'AbortError') {
							console.error('Web Share 失败:', err);
							this.copyShareLink(h5Url);
						}
					}
				} else {
					this.copyShareLink(h5Url);
				}
			},

			// 复制标题和描述并下载图片
			copyFriendLink() {
				if (!this.currentShareItem) return;

				// 关闭分享面板
				this.showSharePopup = false;

				const item = this.currentShareItem;
				// 拼接文案：标题 + 换行 + 描述
				const content = `${item.name}\n${item.description || ''}`;

				uni.setClipboardData({
					data: content,
					success: () => {
						// 开始下载图片
						this.downloadImagesForShare(item);

						uni.showToast({
							title: '复制并下载成功',
							icon: 'success'
						});
					}
				});
			},

			// 批量下载图片（静默/后台）
			async downloadImagesForShare(item) {
				const images = this.parseSpecList(item.imageList);
				if (!images || images.length === 0) return;

				for (let i = 0; i < images.length; i++) {
					const imageUrl = this.getImageUrl(images[i]);
					if (!imageUrl) continue;
					try {
						const tempPath = await this.resolveRemoteImageToTempPath(imageUrl, {
							showFallbackToast: false
						});
						if (!tempPath || tempPath === false) continue;

						await uni.saveImageToPhotosAlbum({
							filePath: tempPath
						});
					} catch (e) {
						console.error('自动下载图片失败:', e);
					}
				}
			},

			// 生成海报
			generatePoster() {
				this.isSwitchingToPoster = true;
				this.showSharePopup = false;
				setTimeout(() => {
					this.openPosterPopup();
					this.isSwitchingToPoster = false;
				}, 260);
			},

			openPosterPopup() {
				const raw = uni.getStorageSync('userInfo');
				if (typeof raw === 'string') {
					try {
						this.posterOwner = JSON.parse(raw) || {};
					} catch (e) {
						this.posterOwner = {};
					}
				} else {
					this.posterOwner = raw || {};
				}
				this.showPosterPopup = true;
				this.generatePosterQrCode();
			},

			closePosterPopup() {
				this.showPosterPopup = false;
				this.currentShareItem = null;
			},

			async generatePosterQrCode() {
				if (this.generatedPosterQrCode) return;
				try {
					const res = await this.$get('/user/qrcode/follow', {}, {
						showLoading: false
					});
					if (isSuccessfulApiResponse(res)) {
						const qrCodeData = res.data;
						const qrCodeUrl = qrCodeData && qrCodeData.qrCodeUrl;
						if (qrCodeUrl) {
							this.generatedPosterQrCode = this.getImageUrl(qrCodeUrl);
						}
					}
				} catch (e) {}
			},

			getRpxToPx(rpx) {
				const sys = uni.getSystemInfoSync();
				return Math.round((Number(rpx) * sys.screenWidth) / 750);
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

			// async drawPosterToCanvas() {
			// 	const item = this.currentShareItem;
			// 	if (!item) throw new Error('no item');
			// 	const qrUrl = this.posterQrCodeUrl;
			// 	const imgUrls = this.posterPreviewSlots.map(s => s.src).filter(Boolean);
			// 	const topBgUrl = this.posterTopBg;
			// 	const avatarUrl = this.posterOwnerAvatar;
			// 	const ownerName = this.posterOwnerName;
			// 	const newCount = this.posterNewCount;
			// 	const hotCount = this.posterHotCount;

			// 	const canvasWidth = this.getRpxToPx(580);
			// 	const topBgHeight = this.getRpxToPx(320);
			// 	const cardRadius = this.getRpxToPx(24);
			// 	const cardTopOverlap = this.getRpxToPx(84);
			// 	const cardTop = topBgHeight - cardTopOverlap;
			// 	const overlayPadding = this.getRpxToPx(24);
			// 	const userRowMarginLeft = this.getRpxToPx(20);
			// 	const userRowMarginBottom = this.getRpxToPx(84);
			// 	const userRowGap = this.getRpxToPx(16);
			// 	const avatarSize = this.getRpxToPx(76);
			// 	const cardMarginX = this.getRpxToPx(40);
			// 	const cardLeft = cardMarginX;
			// 	const cardWidth = canvasWidth - cardMarginX * 2;
			// 	const cardPadding = this.getRpxToPx(20);
			// 	const statsPaddingLeft = this.getRpxToPx(6);
			// 	const statsPaddingTop = this.getRpxToPx(8);
			// 	const statsPaddingBottom = this.getRpxToPx(18);
			// 	const gridGap = this.getRpxToPx(30);
			// 	const contentWidth = cardWidth - cardPadding * 2;
			// 	const cellSize = Math.floor((contentWidth - gridGap) / 2);

			// 	const statsLineHeight = this.getRpxToPx(34);
			// 	const statsNumFontSize = this.getRpxToPx(34);
			// 	const statsLabelFontSize = this.getRpxToPx(22);
			// 	const statsY = cardTop + cardPadding + statsPaddingTop;
			// 	const gridTop = statsY + statsLineHeight + statsPaddingBottom;
			// 	const imgCount = Math.min(4, imgUrls.length);
			// 	const gridRows = Math.ceil(imgCount / 2);
			// 	const gridHeight = gridRows > 0 ? (gridRows * cellSize + (gridRows - 1) * gridGap) : 0;
			// 	const gridBottom = gridTop + gridHeight;
			// 	const cardPaddingBottom = this.getRpxToPx(30);
			// 	const cardBottom = gridBottom + cardPaddingBottom;
			// 	const footerTop = cardBottom + this.getRpxToPx(50);
			// 	const footerContentTop = footerTop + this.getRpxToPx(14);
			// 	const qrSize = this.getRpxToPx(150);
			// 	const qrY = footerContentTop;
			// 	const canvasHeight = Math.ceil(qrY + qrSize + this.getRpxToPx(40));

			// 	this.posterCanvasWidthPx = canvasWidth;
			// 	this.posterCanvasHeightPx = canvasHeight;
			// 	await new Promise((resolve) => this.$nextTick(resolve));
			// 	await new Promise((resolve) => setTimeout(resolve, 30));

			// 	const ctx = uni.createCanvasContext('productPosterCanvas', this);

			// 	// 绘制全屏圆角路径并剪切，实现整体圆角效果
			// 	ctx.save();
			// 	ctx.beginPath();
			// 	const totalRadius = this.getRpxToPx(24);
			// 	ctx.moveTo(totalRadius, 0);
			// 	ctx.lineTo(canvasWidth - totalRadius, 0);
			// 	ctx.arcTo(canvasWidth, 0, canvasWidth, totalRadius, totalRadius);
			// 	ctx.lineTo(canvasWidth, canvasHeight - totalRadius);
			// 	ctx.arcTo(canvasWidth, canvasHeight, canvasWidth - totalRadius, canvasHeight, totalRadius);
			// 	ctx.lineTo(totalRadius, canvasHeight);
			// 	ctx.arcTo(0, canvasHeight, 0, canvasHeight - totalRadius, totalRadius);
			// 	ctx.lineTo(0, totalRadius);
			// 	ctx.arcTo(0, 0, totalRadius, 0, totalRadius);
			// 	ctx.closePath();
			// 	ctx.clip();

			// 	// 恢复白色背景，因为用户说的“灰底”可能是指网格的底色，而整个卡片应该是白的
			// 	ctx.setFillStyle('#ffffff');
			// 	ctx.fillRect(0, 0, canvasWidth, canvasHeight);

			// 	if (topBgUrl) {
			// 		try {
			// 			const topBgInfo = await this.getImageInfo(topBgUrl);
			// 			// AspectFill
			// 			const sWidth = topBgInfo.width;
			// 			const sHeight = topBgInfo.height;
			// 			const dWidth = canvasWidth;
			// 			const dHeight = topBgHeight;
			// 			const scale = Math.max(dWidth / sWidth, dHeight / sHeight);
			// 			const drawW = sWidth * scale;
			// 			const drawH = sHeight * scale;
			// 			const dx = (dWidth - drawW) / 2;
			// 			const dy = (dHeight - drawH) / 2;

			// 			// ctx.save(); // 不需要再次save
			// 			// ctx.beginPath();
			// 			// ctx.rect(0, 0, canvasWidth, topBgHeight);
			// 			// ctx.clip();
			// 			ctx.drawImage(topBgInfo.path, dx, dy, drawW, drawH);
			// 			// ctx.restore();
			// 		} catch (e) {}
			// 	}

			// 	// 绘制顶部遮罩（渐变）
			// 	const gradient = ctx.createLinearGradient(0, 0, 0, topBgHeight);
			// 	gradient.addColorStop(0, 'rgba(0, 0, 0, 0.05)');
			// 	gradient.addColorStop(1, 'rgba(0, 0, 0, 0.45)');
			// 	ctx.setFillStyle(gradient);
			// 	ctx.fillRect(0, 0, canvasWidth, topBgHeight);

			// 	// 绘制卡片圆角背景
			// 	const shadowOffsetY = this.getRpxToPx(14);
			// 	const shadowBlur = this.getRpxToPx(28);
			// 	if (typeof ctx.setShadow === 'function') {
			// 		ctx.setShadow(0, shadowOffsetY, shadowBlur, 'rgba(0,0,0,0.12)');
			// 	}
			// 	ctx.setFillStyle('#ffffff');
			// 	ctx.beginPath();
			// 	ctx.moveTo(cardLeft, cardTop + cardRadius);
			// 	ctx.arcTo(cardLeft, cardTop, cardLeft + cardRadius, cardTop, cardRadius);
			// 	ctx.arcTo(cardLeft + cardWidth, cardTop, cardLeft + cardWidth, cardTop + cardRadius, cardRadius);
			// 	ctx.lineTo(cardLeft + cardWidth, cardBottom);
			// 	ctx.lineTo(cardLeft, cardBottom);
			// 	ctx.closePath();
			// 	ctx.fill();
			// 	if (typeof ctx.setShadow === 'function') {
			// 		ctx.setShadow(0, 0, 0, 'rgba(0,0,0,0)');
			// 	}

			// 	if (avatarUrl) {
			// 		try {
			// 			const avatarInfo = await this.getImageInfo(avatarUrl);
			// 			const avatarX = overlayPadding + userRowMarginLeft;
			// 			const avatarY = topBgHeight - overlayPadding - userRowMarginBottom - avatarSize;

			// 			// 头像白边
			// 			ctx.save();
			// 			ctx.beginPath();
			// 			ctx.arc(avatarX + avatarSize / 2, avatarY + avatarSize / 2, avatarSize / 2 + this.getRpxToPx(
			// 				4), 0, Math.PI * 2);
			// 			ctx.setFillStyle('rgba(255,255,255,0.8)');
			// 			ctx.fill();

			// 			ctx.beginPath();
			// 			ctx.arc(avatarX + avatarSize / 2, avatarY + avatarSize / 2, avatarSize / 2, 0, Math.PI * 2);
			// 			ctx.clip();
			// 			ctx.drawImage(avatarInfo.path, avatarX, avatarY, avatarSize, avatarSize);
			// 			ctx.restore();
			// 		} catch (e) {}
			// 	}

			// 	ctx.setFillStyle('#ffffff');
			// 	ctx.setFontSize(this.getRpxToPx(30));
			// 	const ownerNameWidth = ctx.measureText(ownerName || '店主').width;
			// 	const ownerNameX = overlayPadding + userRowMarginLeft + avatarSize + userRowGap;
			// 	const ownerNameY = topBgHeight - overlayPadding - userRowMarginBottom - avatarSize + this.getRpxToPx(
			// 		30);
			// 	ctx.fillText(ownerName || '店主', ownerNameX, ownerNameY);

			// 	// 绘制绿色勾选图标
			// 	const checkIconX = ownerNameX + ownerNameWidth + this.getRpxToPx(10);
			// 	const checkIconY = ownerNameY - this.getRpxToPx(10);
			// 	const checkIconR = this.getRpxToPx(15);

			// 	// 绿色圆底
			// 	ctx.beginPath();
			// 	ctx.arc(checkIconX + checkIconR, checkIconY, checkIconR, 0, Math.PI * 2);
			// 	ctx.setFillStyle('#2EB451');
			// 	ctx.fill();

			// 	// 白色勾号
			// 	ctx.beginPath();
			// 	ctx.setLineWidth(this.getRpxToPx(3));
			// 	ctx.setStrokeStyle('#ffffff');
			// 	ctx.moveTo(checkIconX + checkIconR * 0.5, checkIconY);
			// 	ctx.lineTo(checkIconX + checkIconR * 0.9, checkIconY + checkIconR * 0.5);
			// 	ctx.lineTo(checkIconX + checkIconR * 1.5, checkIconY - checkIconR * 0.5);
			// 	ctx.stroke();

			// 	ctx.setFillStyle('rgba(231,138,15,0.85)');
			// 	ctx.setFontSize(this.getRpxToPx(22));
			// 	ctx.fillText('向你分享好物', ownerNameX, ownerNameY + this.getRpxToPx(28));

			// 	// 统计数据
			// 	ctx.setTextBaseline('top');
			// 	ctx.setFillStyle('#111111');
			// 	ctx.setFontSize(statsNumFontSize);
			// 	ctx.font = `bold ${statsNumFontSize}px sans-serif`;
			// 	const newCountWidth = ctx.measureText(String(newCount || 0)).width;
			// 	ctx.fillText(String(newCount || 0), cardLeft + cardPadding + statsPaddingLeft, statsY);

			// 	ctx.setFillStyle('#777777');
			// 	ctx.setFontSize(statsLabelFontSize);
			// 	ctx.font = `${statsLabelFontSize}px sans-serif`;
			// 	ctx.fillText('上新', cardLeft + cardPadding + statsPaddingLeft + newCountWidth + this.getRpxToPx(10),
			// 		statsY + Math.floor((statsLineHeight - statsLabelFontSize) / 2));

			// 	// 分割线
			// 	const dividerX = cardLeft + cardPadding + statsPaddingLeft + newCountWidth + this.getRpxToPx(80);
			// 	ctx.setFillStyle('#e8e8e8');
			// 	const dividerW = this.getRpxToPx(2);
			// 	const dividerH = this.getRpxToPx(26);
			// 	ctx.fillRect(dividerX, statsY + Math.floor((statsLineHeight - dividerH) / 2), dividerW, dividerH);

			// 	// 人气
			// 	const hotX = dividerX + this.getRpxToPx(30);
			// 	ctx.setFillStyle('#111111');
			// 	ctx.setFontSize(statsNumFontSize);
			// 	ctx.font = `bold ${statsNumFontSize}px sans-serif`;
			// 	const hotCountWidth = ctx.measureText(String(hotCount || 0)).width;
			// 	ctx.fillText(String(hotCount || 0), hotX, statsY);

			// 	ctx.setFillStyle('#777777');
			// 	ctx.setFontSize(statsLabelFontSize);
			// 	ctx.font = `${statsLabelFontSize}px sans-serif`;
			// 	ctx.fillText('人气', hotX + hotCountWidth + this.getRpxToPx(10), statsY + Math.floor((statsLineHeight -
			// 		statsLabelFontSize) / 2));
			// 	ctx.setTextBaseline('alphabetic');

			// 	// 图片网格
			// 	// gridTop 已在上方按布局计算完成
			// 	const imgInfos = await Promise.all(imgUrls.slice(0, imgCount).map(u => this.getImageInfo(u)));
			// 	for (let i = 0; i < Math.min(imgCount, imgInfos.length); i++) {
			// 		const row = Math.floor(i / 2);
			// 		const col = i % 2;
			// 		const x = cardLeft + cardPadding + col * (cellSize + gridGap);
			// 		const y = gridTop + row * (cellSize + gridGap);

			// 		// 绘制圆角图片
			// 		ctx.save();
			// 		ctx.beginPath();
			// 		// 圆角矩形
			// 		const r = this.getRpxToPx(18);
			// 		ctx.moveTo(x + r, y);
			// 		ctx.lineTo(x + cellSize - r, y);
			// 		ctx.arcTo(x + cellSize, y, x + cellSize, y + r, r);
			// 		ctx.lineTo(x + cellSize, y + cellSize - r);
			// 		ctx.arcTo(x + cellSize, y + cellSize, x + cellSize - r, y + cellSize, r);
			// 		ctx.lineTo(x + r, y + cellSize);
			// 		ctx.arcTo(x, y + cellSize, x, y + cellSize - r, r);
			// 		ctx.lineTo(x, y + r);
			// 		ctx.arcTo(x, y, x + r, y, r);
			// 		ctx.closePath();
			// 		ctx.clip();

			// 		ctx.drawImage(imgInfos[i].path, x, y, cellSize, cellSize);
			// 		ctx.restore();
			// 	}

			// 	// 底部
			// 	const footerPaddingX = cardLeft;
			// 	const footerQuoteFontSize = this.getRpxToPx(56);
			// 	const footerTitleFontSize = this.getRpxToPx(24);
			// 	const footerSubFontSize = this.getRpxToPx(22);
			// 	const footerTextGap = this.getRpxToPx(6);
			// 	const footerLeftGap = this.getRpxToPx(14);
			// 	const footerTextMarginLeft = -this.getRpxToPx(69);
			// 	const leftTextBlockHeight = footerTitleFontSize + footerTextGap + footerSubFontSize;
			// 	const leftBlockHeight = Math.max(footerQuoteFontSize, leftTextBlockHeight);
			// 	const leftBlockTop = qrY + qrSize - leftBlockHeight;

			// 	ctx.setTextBaseline('top');

			// 	// 引号
			// 	ctx.setFillStyle('#d8d8d8');
			// 	ctx.setFontSize(footerQuoteFontSize);
			// 	ctx.font = `bold ${footerQuoteFontSize}px sans-serif`;
			// 	const quoteText = '“';
			// 	const quoteWidth = ctx.measureText(quoteText).width;
			// 	ctx.fillText(quoteText, footerPaddingX, leftBlockTop);

			// 	// 文字
			// 	const textLeft = footerPaddingX + quoteWidth + footerLeftGap + footerTextMarginLeft;
			// 	ctx.setFillStyle('#444444');
			// 	ctx.setFontSize(footerTitleFontSize);
			// 	ctx.font = `${footerTitleFontSize}px sans-serif`;
			// 	ctx.fillText('来自好友的分享！', textLeft, leftBlockTop);

			// 	ctx.setFillStyle('#888888');
			// 	ctx.setFontSize(footerSubFontSize);
			// 	ctx.font = `${footerSubFontSize}px sans-serif`;
			// 	ctx.fillText('长按识别小程序，查看宝贝', textLeft, leftBlockTop + footerTitleFontSize + footerTextGap);

			// 	// 二维码
			// 	if (qrUrl) {
			// 		try {
			// 			const qrInfo = await this.getImageInfo(qrUrl);
			// 			const qrX = canvasWidth - footerPaddingX - qrSize;

			// 			const qrR = this.getRpxToPx(22);
			// 			ctx.setFillStyle('#ffffff');
			// 			ctx.beginPath();
			// 			ctx.moveTo(qrX + qrR, qrY);
			// 			ctx.lineTo(qrX + qrSize - qrR, qrY);
			// 			ctx.arcTo(qrX + qrSize, qrY, qrX + qrSize, qrY + qrR, qrR);
			// 			ctx.lineTo(qrX + qrSize, qrY + qrSize - qrR);
			// 			ctx.arcTo(qrX + qrSize, qrY + qrSize, qrX + qrSize - qrR, qrY + qrSize, qrR);
			// 			ctx.lineTo(qrX + qrR, qrY + qrSize);
			// 			ctx.arcTo(qrX, qrY + qrSize, qrX, qrY + qrSize - qrR, qrR);
			// 			ctx.lineTo(qrX, qrY + qrR);
			// 			ctx.arcTo(qrX, qrY, qrX + qrR, qrY, qrR);
			// 			ctx.closePath();
			// 			ctx.fill();

			// 			ctx.save();
			// 			ctx.beginPath();
			// 			ctx.moveTo(qrX + qrR, qrY);
			// 			ctx.lineTo(qrX + qrSize - qrR, qrY);
			// 			ctx.arcTo(qrX + qrSize, qrY, qrX + qrSize, qrY + qrR, qrR);
			// 			ctx.lineTo(qrX + qrSize, qrY + qrSize - qrR);
			// 			ctx.arcTo(qrX + qrSize, qrY + qrSize, qrX + qrSize - qrR, qrY + qrSize, qrR);
			// 			ctx.lineTo(qrX + qrR, qrY + qrSize);
			// 			ctx.arcTo(qrX, qrY + qrSize, qrX, qrY + qrSize - qrR, qrR);
			// 			ctx.lineTo(qrX, qrY + qrR);
			// 			ctx.arcTo(qrX, qrY, qrX + qrR, qrY, qrR);
			// 			ctx.closePath();
			// 			ctx.clip();
			// 			ctx.drawImage(qrInfo.path, qrX, qrY, qrSize, qrSize);
			// 			ctx.restore();

			// 			ctx.beginPath();
			// 			ctx.moveTo(qrX + qrR, qrY);
			// 			ctx.lineTo(qrX + qrSize - qrR, qrY);
			// 			ctx.arcTo(qrX + qrSize, qrY, qrX + qrSize, qrY + qrR, qrR);
			// 			ctx.lineTo(qrX + qrSize, qrY + qrSize - qrR);
			// 			ctx.arcTo(qrX + qrSize, qrY + qrSize, qrX + qrSize - qrR, qrY + qrSize, qrR);
			// 			ctx.lineTo(qrX + qrR, qrY + qrSize);
			// 			ctx.arcTo(qrX, qrY + qrSize, qrX, qrY + qrSize - qrR, qrR);
			// 			ctx.lineTo(qrX, qrY + qrR);
			// 			ctx.arcTo(qrX, qrY, qrX + qrR, qrY, qrR);
			// 			ctx.closePath();
			// 			ctx.setStrokeStyle('#f0f0f0');
			// 			ctx.setLineWidth(this.getRpxToPx(1));
			// 			ctx.stroke();

			// 			// 微信标
			// 			const iconR = this.getRpxToPx(15);
			// 			const badgeOffset = this.getRpxToPx(10);
			// 			const iconX = qrX + qrSize - badgeOffset - iconR * 2;
			// 			const iconY = qrY + qrSize - badgeOffset - iconR * 2;
			// 			ctx.beginPath();
			// 			ctx.arc(iconX + iconR, iconY + iconR, iconR, 0, Math.PI * 2);
			// 			ctx.setFillStyle('#2EB451');
			// 			ctx.fill();

			// 			ctx.setFillStyle('#ffffff');
			// 			ctx.setFontSize(this.getRpxToPx(18));
			// 			ctx.setTextAlign('center');
			// 			ctx.setTextBaseline('middle');
			// 			ctx.fillText('W', iconX + iconR, iconY + iconR + this.getRpxToPx(1));
			// 			ctx.setTextAlign('left');
			// 			ctx.setTextBaseline('alphabetic');

			// 		} catch (e) {}
			// 	}

			// 	ctx.draw(false, () => {
			// 		setTimeout(() => {
			// 			uni.canvasToTempFilePath({
			// 				canvasId: 'productPosterCanvas',
			// 				width: canvasWidth,
			// 				height: canvasHeight,
			// 				destWidth: canvasWidth,
			// 				destHeight: canvasHeight,
			// 				fileType: 'jpg',
			// 				quality: 0.9,
			// 				success: (res) => {
			// 					if (!res.tempFilePath) {
			// 						uni.hideLoading();
			// 						uni.showToast({
			// 							title: '生成失败',
			// 							icon: 'none'
			// 						});
			// 						return;
			// 					}
			// 					uni.saveImageToPhotosAlbum({
			// 						filePath: res.tempFilePath,
			// 						success: () => {
			// 							uni.hideLoading();
			// 							uni.showToast({
			// 								title: '已保存到相册',
			// 								icon: 'success'
			// 							});
			// 						},
			// 						fail: (err) => {
			// 							uni.hideLoading();
			// 							console.error('save fail', err);
			// 							if (err.errMsg && err.errMsg.includes(
			// 									'auth')) {
			// 								uni.showModal({
			// 									title: '提示',
			// 									content: '请开启相册权限',
			// 									showCancel: false,
			// 									success: () => uni
			// 										.openSetting()
			// 								});
			// 							} else {
			// 								uni.showToast({
			// 									title: '保存失败',
			// 									icon: 'none'
			// 								});
			// 							}
			// 						}
			// 					});
			// 				},
			// 				fail: (err) => {
			// 					console.error('export fail', err);
			// 					uni.hideLoading();
			// 					uni.showToast({
			// 						title: '生成失败',
			// 						icon: 'none'
			// 					});
			// 				}
			// 			}, this);
			// 		}, 500);
			// 	});
			// },

			// async handleSavePoster() {
			// 	uni.showLoading({
			// 		title: '海报生成中...',
			// 		mask: true
			// 	});
			// 	try {
			// 		// 逻辑移入 drawPosterToCanvas 内部，这里只负责触发
			// 		await this.drawPosterToCanvas();
			// 	} catch (e) {
			// 		console.error('Generate poster error:', e);
			// 		uni.hideLoading();
			// 		uni.showToast({
			// 			title: '生成失败',
			// 			icon: 'none'
			// 		});
			// 	}
			// },

			async handleSaveImage() {
				if (!this.currentShareItem) return;
				const images = this.parseSpecList(this.currentShareItem.imageList);
				const imageUrl = images && images.length > 0 ? this.getImageUrl(images[0]) : '';
				if (!imageUrl) {
					uni.showToast({
						title: '暂无图片',
						icon: 'none'
					});
					return;
				}

				uni.showLoading({
					title: '保存中...',
					mask: true
				});

				try {
					const tempPath = await this.resolveRemoteImageToTempPath(imageUrl, {
						showFallbackToast: true
					});
					if (tempPath === false) {
						uni.hideLoading();
						return;
					}
					if (!tempPath) {
						uni.hideLoading();
						uni.showToast({
							title: '图片下载失败',
							icon: 'none'
						});
						return;
					}

					await uni.saveImageToPhotosAlbum({
						filePath: tempPath
					});
					uni.hideLoading();
					uni.showToast({
						title: '已保存到相册',
						icon: 'success'
					});
					this.closeSharePopup();
				} catch (e) {
					uni.hideLoading();
					uni.showToast({
						title: '保存失败',
						icon: 'none'
					});
				}
			},

			/**
			 * 批量转存（上新模块）
			 * 暂不支持真正的批量操作，只转存当前商品
			 */
			async handleBatchTransfer(itemOrIndex) {
				// 直接调用已有的单个转存方法
				await this.handleTransfer(itemOrIndex);

				// TODO: 未来可以扩展为选择多个商品批量转存
				// 需要添加复选框UI和批量选择逻辑
			},

			/**
			 * 查看更多（上新模块）
			 * 跳转到商品详情页
			 */
			handleViewMore(itemOrIndex) {
				const item = this.requireDynamicActionItem(itemOrIndex);
				const productId = getProductId(item);
				if (!item || !productId) return;
				uni.navigateTo({
					url: buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
						id: productId,
						userId: this.getTimelineOwnerId(item),
						shopUserId: this.getTimelineOwnerId(item),
						shopLink: this.getTimelineShopLink(item),
						from: 'share'
					})
				});
			},
		},
	};
</script>

<style scoped lang="scss">


.dynamic-marketing-error{color:#d83232;font-size:24rpx;padding:16rpx;}
	@import "@/style/empty.scss";

	.dynamic-list {
		position: relative;

		.push-new-btn {
			color: #2e66d0;
			font-size: 28rpx;
			position: absolute;
			right: 30rpx;
			top: -30px;
			z-index: 10;
		}

		.dynamic-item {
			position: relative;
			padding: 30rpx;
			padding-left: 75rpx;
			background-color: #fff;
			box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
			padding-right: 134rpx;
			margin-bottom: 20rpx;

			.avatar {
				position: absolute;
				top: 30rpx;
				left: 30rpx;
				width: 40rpx;
				height: 40rpx;
				border-radius: 50%;
				z-index: 3;
			}

			.more {
				position: absolute;
				top: 36rpx;
				right: 30rpx;
			}

			.user-info {
				position: relative;
				z-index: 2;
				display: flex;
				height: 40rpx;
				gap: 10rpx;
				align-items: center;

				.username {
					font-size: 26rpx;
					font-weight: bold;
					color: #41609d;
				}

				.vip-tag {
					width: 34rpx;
					height: 34rpx;
				}

				.agent-tag {
					width: 34rpx;
					height: 34rpx;
					margin-left: 4rpx;
				}
			}

			.time {
				font-size: 24rpx;
				color: #999;
				margin-top: 8rpx;
			}

			.time-row {
				display: flex;
				align-items: center;
				gap: 8rpx;
			}

			.timeline-trigger {
				width: 48rpx;
				height: 44rpx;
				margin-top: 8rpx;
				display: flex;
				align-items: center;
				justify-content: center;
				border-radius: 22rpx;
				background: #f2f4f7;

				&:active {
					background: #e4e9f1;
					transform: scale(0.94);
				}
			}

			.content {
				margin: 10rpx 0 15rpx;

				.content-text {
					font-size: 28rpx;
					color: #333;
					line-height: 1.6;
				}

				.content-desc {
					font-size: 26rpx;
					color: #727272;
					line-height: 1.6;
					margin-bottom: 20rpx;
					white-space: pre-wrap;
					word-wrap: break-word;
				}

				.expand-btn {
					color: #3a7af6;
					display: inline;
					margin-left: 10rpx;
				}

				.image-grid {
					display: grid;
					grid-gap: 10rpx;
					grid-template-columns: repeat(3, 1fr);
					margin-top: 20rpx;

					.image-item {
						width: 100%;
						height: 187rpx;
						border-radius: 12rpx;
						overflow: hidden;
						position: relative;

						.media-layer {
							position: relative;
							width: 100%;
							height: 100%;
							background-color: #fff;
						}

						.content-image {
							width: 100%;
							height: 100%;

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

							/* 图标样式，根据你的图片大小调整 */
							.play-icon {
								width: 80rpx;
								height: 80rpx;
								/* 增加点击反馈，可选 */
								opacity: 0.9;
							}
						}

						.media-remote {
							position: absolute;
							top: 0;
							left: 0;
						}

						.media-remote {
							z-index: 2;
							background: transparent;
						}

						.mask {
							display: none;
							position: absolute;
							top: 0;
							left: 0;
							bottom: 0;
							right: 0;
							background-color: rgba(0, 0, 0, 0.4);
							color: #fff;
							gap: 10rpx;
							align-items: center;
							justify-content: center;
							font-weight: bold;
							font-size: 30rpx;
						}

						&:last-child {
							.mask {
								display: flex;
							}
						}
					}
				}
			}

			.product-info-section {
				background-color: #f8f8f8;
				// padding: 20rpx;
				border-radius: 12rpx;
				margin-top: 20rpx;

				.price-spec-row {
					display: flex;
					justify-content: space-between;
					align-items: center;
					margin-bottom: 15rpx;

					.price-area {
						display: flex;
						align-items: baseline;

						.price-symbol {
							font-size: 24rpx;
							color: #e53e30;
							font-weight: bold;
						}

						.price-value {
							font-size: 40rpx;
							color: #e53e30;
							font-weight: bold;
							margin: 0 4rpx;
						}

						.price-suffix {
							font-size: 24rpx;
							color: #e53e30;
						}
					}

					.spec-summary {
						font-size: 24rpx;
						color: #666;
						background-color: #fff;
						padding: 8rpx 16rpx;
						border-radius: 20rpx;
					}
				}

				.tags-row {
					display: flex;
					gap: 12rpx;
					margin-bottom: 15rpx;

					.category-tag,
					.friend-tag {
						display: inline-flex;
						align-items: center;
						gap: 6rpx;
						font-size: 22rpx;
						padding: 6rpx 16rpx;
						border-radius: 20rpx;
					}

					.category-tag {
						background-color: #fff3e0;
						color: #f57c00;
					}

					.friend-tag {
						background-color: #e6f0ff;
						color: #3779F4;
					}
				}

				.purchase-actions {
					display: flex;
					gap: 15rpx;

					.action-btn {
						flex: 1;
						height: 60rpx;
						border-radius: 30rpx;
						display: flex;
						align-items: center;
						justify-content: center;
						gap: 8rpx;
						font-size: 26rpx;

						&.cart-btn {
							background-color: #d4e3ff;
							color: #3576f5;
							border: 1rpx solid #3576f5;

							.btn-icon {
								width: 28rpx;
								height: 28rpx;
							}
						}

						&.buy-btn {
							background-color: #3576f5;
							color: #fff;
							font-weight: bold;
						}
					}
				}
			}

			.interaction_cont {
				display: flex;
				align-items: center;
				position: relative;
				z-index: 3;
				margin-top: 40rpx;
				height: 64rpx;

				.interaction {
					display: flex;
				}

				.right-btns {
					position: absolute;
					right: 20rpx;
					z-index: 1;
					display: flex;
					gap: 12rpx;

					.interaction_btn {
						text-align: right;
						display: flex;
						align-items: center;
						justify-content: center;
						gap: 12rpx;
						width: 156rpx;
						height: 53rpx;
						color: #5bc8cf;
						border: 1rpx solid #5bc8cf;
						border-radius: 100vh;
						background-color: #e8f7f8;
						font-size: 20rpx;

						.share-icon {
							width: 20rpx;
							height: 20rpx;
						}

						&.share-btn {
							color: orange;
							border-color: orange;
							background-color: rgba(255, 166, 0, 0.2);
						}

						&.more-btn {
							color: #3879f5;
							border-color: #3879f5;
							background-color: rgba(55, 119, 236, 0.2);
						}
					}
				}

				.action-item {
					display: flex;
					flex-direction: column;
					align-items: center;
					margin-right: 30rpx;

					.icon {
						width: 40rpx;
						height: 40rpx;
						display: flex;
						align-items: center;
						justify-content: center;

						.publish-icon {
							width: 33rpx;
							height: 28rpx;

							&[src*="collect"] {
								width: 34rpx;
								height: 32rpx;
							}

							&[src*="book"] {
								width: 35rpx;
								height: 32rpx;
							}

							&[src*="down"] {
								width: 34rpx;
								height: 29rpx;
							}
						}
					}

					text {
						font-size: 18rpx;
					}
				}
			}
		}
	}

	.tag-item {
		padding: 0 20rpx;
		border-radius: 100vh;
		background-color: #fff;
		color: #302f35;
		font-size: 24rpx;
		height: 40rpx;
		border: 1px solid #eaeaea;
		display: flex;
		align-items: center;
		justify-content: center;
		min-width: 80rpx;

		&.active {
			background-color: #e6f0ff;
			color: #4d87f7;
			border-color: #4d87f7;
		}

		&.disabled {
			background-color: #f9f9f9;
			color: #ccc;
			border-color: #ccc;
		}
	}

	.spec {
		background-color: #f2f2f2;
		padding: 20rpx;
		border-radius: 10rpx;
		border: 1px solid #eaeaea;

		.spec-header {
			// padding-bottom: 20rpx;
			border-bottom: 2rpx solid #ccc;
		}

		.spec-item {
			margin-bottom: 20rpx;

			.spec-label {
				font-size: 28rpx;
				display: block;
				margin-bottom: 10rpx;
			}

			.tag-list {
				display: flex;
				flex-wrap: wrap;
				gap: 15rpx;
			}
		}

		.spec-footer {
			display: flex;
			justify-content: space-between;
			margin-top: 20rpx;
			align-items: center;

			.price {
				color: #df1f1f;
				font-size: 38rpx;
				font-weight: bold;
			}

			.purchase-btn {
				font-size: 20rpx;
				color: #fff;
				background: linear-gradient(to right, #8fb5ff, #4d87f7);
				padding: 0 10rpx;
				border-radius: 100vh;
				width: 156rpx;
				height: 53rpx;
				margin-left: 10rpx;
				display: inline-flex;
				align-items: center;
				overflow: hidden;
				border: 1rpx solid #2e66d0;

				.btn-part {
					height: 100%;
					display: flex;
					align-items: center;
					justify-content: center;

					&.cart-part {
						background-color: #8fb5ff;
						padding: 0 15rpx;
						border-right: 1rpx solid #2e66d0;

						.cart-icon {
							width: 24rpx;
							height: 24rpx;
						}
					}

					&.buy-part {
						background-color: #4d87f7;
						padding: 0 15rpx;
						width: 98rpx;
					}
				}
			}
		}
	}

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

	.poster-hidden-canvas {
		position: fixed;
		left: 0;
		top: 0;
		z-index: -9999;
		opacity: 1;
		display: block;
	}

	.share-hidden-canvas {
		position: fixed;
		left: -99999px;
		top: -99999px;
		width: 500px;
		height: 400px;
	}

	.poster-modal-container {
		background-color: #fefefe;
		padding: 0;
		padding-bottom: calc(24rpx + constant(safe-area-inset-bottom));
		padding-bottom: calc(24rpx + env(safe-area-inset-bottom));
		width: 580rpx;
		max-width: 580rpx;
		position: relative;
	}

	.poster-root {
		background-color: #fefefe;
		border-radius: 24rpx;
		overflow: hidden;
		box-shadow: none;
		position: relative;
	}

	.poster-top-bg {
		width: 100%;
		height: 320rpx;
		background-color: #e9e9e9;
	}

	.poster-top-overlay {
		position: absolute;
		left: 0;
		right: 0;
		top: 0;
		height: 320rpx;
		padding: 24rpx;
		display: flex;
		align-items: flex-end;
		background: linear-gradient(to bottom, rgba(0, 0, 0, 0.05), rgba(0, 0, 0, 0.45));
	}

	.poster-user-row {
		display: flex;
		align-items: center;
		gap: 16rpx;
		margin-block: 84rpx;
		margin-left: 20rpx;
	}

	.poster-user-avatar {
		width: 76rpx;
		height: 76rpx;
		border-radius: 50%;
		border: 4rpx solid rgba(255, 255, 255, 0.8);
		background-color: #fff;
	}

	.poster-user-meta {
		display: flex;
		flex-direction: column;
		gap: 6rpx;
	}

	.poster-user-name-line {
		display: flex;
		align-items: center;
		gap: 10rpx;
	}

	.poster-user-name {
		color: #fff;
		font-size: 30rpx;
		font-weight: 600;
	}

	.poster-user-tag {
		color: rgba(231, 138, 15, 0.85);
		font-size: 22rpx;
	}

	.poster-card {
		background-color: #fefefe;
		padding: 20rpx 20rpx 30rpx;
		margin-top: -84rpx;
		border-radius: 24rpx 24rpx 0 0;
		position: relative;
		z-index: 1;
		margin-left: 40rpx;
		margin-right: 40rpx;
		// - 字体与 canvas 分享封面（shareCover.js CARD_FONT_FAMILY）保持一致
		font-family: "DIN Alternate", "sans-serif-condensed", sans-serif;
		box-shadow: 0 4px 8px 0 rgba(0, 0, 0, 0.2),
			0 6px 20px 0 rgba(0, 0, 0, 0.19);
	}

	.poster-grid {
		display: grid;
		grid-template-columns: repeat(2, 1fr);
		gap: 30rpx;
	}

	.poster-grid.cols-1 {
		grid-template-columns: 1fr;
	}

	.poster-grid-item {
		width: 100%;
	}

	.poster-grid-img-wrap {
		width: 100%;
		aspect-ratio: 1 / 1;
		overflow: hidden;
		border-radius: 18rpx;
		background-color: transparent;
	}

	.poster-grid-image {
		width: 100%;
		height: 100%;
	}

	.poster-grid-text {
		padding-top: 10rpx;
	}

	.poster-grid-title {
		font-size: 24rpx;
		color: #333;
		line-height: 1.35;
		display: -webkit-box;
		-webkit-line-clamp: 2;
		-webkit-box-orient: vertical;
		overflow: hidden;
	}

	.poster-grid-sub {
		margin-top: 6rpx;
		font-size: 24rpx;
		color: #e64340;
		font-weight: 600;
	}

	.poster-stats-row {
		display: flex;
		align-items: center;
		gap: 20rpx;
		padding: 8rpx 6rpx 18rpx;
	}

	.poster-stat {
		display: flex;
		align-items: center;
		gap: 8rpx;
	}

	.poster-stat-num {
		font-size: 34rpx;
		line-height: 34rpx;
		font-weight: 700;
		color: #111;
	}

	.poster-stat-label {
		font-size: 22rpx;
		line-height: 34rpx;
		color: #777;
	}

	.poster-stat-divider {
		width: 2rpx;
		height: 26rpx;
		background-color: #e8e8e8;
	}

	.poster-footer {
		display: flex;
		justify-content: space-between;
		align-items: flex-end;
		margin-top: 50rpx;
		padding-top: 14rpx;
	}

	.poster-footer-left {
		display: flex;
		align-items: flex-start;
		gap: 14rpx;
		flex: 1;
		min-width: 0;
	}

	.poster-quote {
		font-size: 56rpx;
		color: #d8d8d8;
		line-height: 1;
	}

	.poster-footer-text {
		display: flex;
		flex-direction: column;
		gap: 6rpx;
		margin-left: 0rpx;
	}

	.poster-footer-title {
		font-size: 24rpx;
		color: #444;
	}

	.poster-footer-sub {
		font-size: 22rpx;
		color: #888;
	}

	.poster-footer-right {
		display: flex;
		align-items: flex-end;
	}

	.poster-qrcode-wrap {
		width: 150rpx;
		height: 150rpx;
		border-radius: 22rpx;
		overflow: hidden;
		background-color: #fefefe;
		border: 1rpx solid #f0f0f0;
		position: relative;
		margin-right: 45rpx;
	}

	.poster-qrcode {
		width: 100%;
		height: 100%;
	}

	.poster-qrcode-badge {
		position: absolute;
		right: 10rpx;
		bottom: 10rpx;
		width: 30rpx;
		height: 30rpx;
		border-radius: 50%;
		background-color: #2EB451;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.poster-save-btn-fixed {
		position: fixed;
		bottom: calc(40rpx + constant(safe-area-inset-bottom));
		bottom: calc(40rpx + env(safe-area-inset-bottom));
		left: 50%;
		transform: translateX(-50%);
		width: 580rpx;
		height: 88rpx;
		line-height: 88rpx;
		background-color: #3576f5;
		color: #fff;
		text-align: center;
		border-radius: 44rpx;
		font-size: 30rpx;
		font-weight: 600;
		z-index: 10080;
	}

	.poster-save-btn {
		display: none;
	}

	.thumb-video {
		width: 100%;
		height: 100%;
		background: #fff;
		display: flex;
		align-items: center;
		justify-content: center;
		position: relative;
	}

	.media-load-status {
		position: absolute;
		left: 0;
		right: 0;
		bottom: 6rpx;
		z-index: 4;
		font-size: 20rpx;
		line-height: 32rpx;
		text-align: center;
		color: #8b929b;
		background: rgba(255, 255, 255, 0.94);
		pointer-events: none;
	}

	.media-load-status--retry {
		pointer-events: auto;
		color: #3475f5;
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
		z-index: 3;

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


.dynamic-list.dynamic-list--compact .dynamic-item { margin:16rpx 24rpx;padding:26rpx;border-radius:18rpx;background:#fff; }
.dynamic-list.dynamic-list--compact .user-info { margin-left:52rpx; }
.dynamic-list.dynamic-list--compact .time-row { margin-left:52rpx; }
.dynamic-list.dynamic-list--compact .content { margin-top:22rpx;display:grid;grid-template-columns:180rpx minmax(0,1fr);grid-template-rows:auto 1fr;gap:12rpx 22rpx;min-height:180rpx; }
.dynamic-list.dynamic-list--compact .content .content-text { grid-column:2;grid-row:1;overflow:hidden;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;font-size:28rpx;font-weight:600; }
.dynamic-list.dynamic-list--compact .content .content-desc { grid-column:2;grid-row:2;overflow:hidden;max-height:84rpx;margin-bottom:0;font-size:24rpx; }
.dynamic-list.dynamic-list--compact .content .image-grid { grid-column:1;grid-row:1/3;display:block;overflow:hidden;margin-top:0;width:180rpx;height:180rpx; }
.dynamic-list.dynamic-list--compact .content .image-grid .image-item { width:180rpx;height:180rpx; }
.dynamic-list.dynamic-list--compact .content .image-grid .image-item:nth-child(n+2) { display:none; }
.dynamic-list.dynamic-list--compact .time-row { margin-bottom:0; }
</style>
