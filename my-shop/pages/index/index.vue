<template>
	<view class="u-page app-shell app-shell--tab app-primary-page">
        <template v-if="!marketingLandingTarget">
		<scroll-view class="page-container app-page-content" scroll-y lower-threshold="160"
			:scroll-top="scrollRestoreTop === null ? undefined : scrollRestoreTop"
			@scroll="handleListScroll" @scrolltolower="handleScrollToLowerSilent"
			:refresher-enabled="_refresherEnabled"
			<!-- #ifdef APP-PLUS -->
			:refresher-default-style="_appRefreshStyle"
			<!-- #endif -->
			:refresher-triggered="refreshTriggered"
			@refresherrefresh="onScrollViewRefresh">
		<!-- #ifdef APP-PLUS -->
		<view v-if="refreshTriggered" class="app-refresh-indicator">
			<view class="app-refresh-dot"></view>
			<view class="app-refresh-dot"></view>
			<view class="app-refresh-dot"></view>
		</view>
		<!-- #endif -->
			<view class="page-spacer" :style="{ height: topHight + 'px' }"></view>
			<view class="app-card app-card--hero home-hero">
				<FriendDynamics :allFriends="allFriends"></FriendDynamics>

				<!-- 顶部搜素 -->
				<view class="home-toolbar">
					<view class="box home-search" @click="goToSearchPage">
						<u-icon name="search" size="30" color="#8a8a8a"></u-icon>
						<view class="home-search-input home-search-input--placeholder">
							{{ searchKeyword || '标题/简称/搜索码/货号/条形码' }}
						</view>
						<!-- 需求5：搜图图标原来只有 88x26rpx / 30x30rpx 的可点区域，
						     点偏一点就落到父级的「跳搜索页」，表现为“搜图按钮点不动”。
						     外面包一层与搜索条同高的热区，图标尺寸与视觉完全不变。 -->
						<view class="toolbar-hit toolbar-hit--wide" @tap.stop="handleImageSearch">
							<image src="https://qaw.wwyxc.xyz/api/files/images/public/pzzt.png"
								class="toolbar-icon toolbar-icon--wide"></image>
						</view>
						<view class="toolbar-hit toolbar-hit--camera" @tap.stop="handleImageSearch">
							<image src="https://qaw.wwyxc.xyz/api/files/images/public/camera2.png"
								class="toolbar-icon toolbar-icon--camera" />
						</view>
						<!-- 2026-11-02 甲方要求：删除搜索框最右侧的文字「图」入口（连同其链路一起下线） -->
					</view>

					<view class="box toolbar-mailbox" @click="goToMailbox">
						<u-icon name="email" class="toolbar-mailbox-icon" size="40" color="#353c48"></u-icon>
						<view v-if="unreadMessageCount > 0" class="toolbar-badge">
							{{ unreadMessageCount > 99 ? '99+' : unreadMessageCount }}
						</view>
					</view>

					<ShopShareButton wrapperClass="box toolbar-share" iconName="share" :iconSize="40"
						iconColor="#353c48" @click="shareShop"></ShopShareButton>
				</view>

				<!-- 需求9（口径纠正）：搜图没结果/失败时**不跳结果页**，就在首页给提示。
				     点「关闭」或重新选图即清除，10s 后也会自动消失（不留残影）。
				     样式沿用商品列表 .image-search-notice 的既有视觉（同一套配色，不引入新底色）。 -->
				<view v-if="imageSearchTip" class="image-search-tip">
					<text class="image-search-tip__text">{{ imageSearchTip }}</text>
					<text class="image-search-tip__close" @click="clearImageSearchTip">关闭</text>
				</view>

				<!-- 个人信息 -->
				<view class="profile-row">
					<view class="profile-info">
						<view>
							<u-avatar
								:src="avatarUrl"
								:size="100"
								mode="circle" />
						</view>
						<view class="profile-meta">
							<view class="profile-name-row">
								<text v-if="shouldShowOneClickSetNickname" class="profile-name"
									@click="oneClickSetNickname">一键设置昵称</text>
								<text v-else class="profile-name">{{ userInfo.nickname || "登录中..." }}</text>
								<image v-if="userInfo.isVip" :src="userInfo.vipIconUrl || '/static/viptag.png'"
									style="width: 34rpx; height: 34rpx" />
								<image v-if="(userInfo.isAgent === 1 && userInfo.agentIconUrl) && badgeImageSource(userInfo.agentIconUrl)"
									:src="badgeImageSource(userInfo.agentIconUrl)" @error="onBadgeImageError(userInfo.agentIconUrl)" style="width: 34rpx; height: 34rpx" />
								<image v-if="(userInfo.hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" :src="badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/wxtag.png')"
									style="width: 34rpx; height: 20rpx" />
							</view>
							<view class="profile-memo">
								{{ userInfo.memo || "让生活变得简单" }}
							</view>
						</view>
					</view>
					<view class="profile-actions">
						<view class="publish-action" @click="publishGoods">
							<image src="https://qaw.wwyxc.xyz/api/files/images/public/addproduct.png"
								class="publish-action-icon"></image>
						</view>
						<!-- #ifndef MP-WEIXIN -->
						<view class="bill-action" @click="goMerchantBill">
							<text>商家开单</text>
						</view>
						<!-- #endif -->
						<view @click="myShop" class="album-action">
							<text>我的相册</text>
							<u-icon name="arrow-right" color="#fff" size="18"></u-icon>
						</view>
					</view>
				</view>

				<view class="stats-row">
					<view v-for="(item, index) in headerOptions" :key="index" class="stats-card" :style="{
						background: item.bg,
					}">
						<image :src="item.icon" class="stats-icon"></image>
						<view class="stats-value">
							{{ item.count }}
							<text class="stats-unit">{{ item.unit }}</text>
						</view>
						<view class="stats-title">{{ item.title }}</view>
					</view>
				</view>
			</view>


			<!-- 动态列表区域 -->
			<view class="dynamic-container">
				<view class="app-card dynamic-card">
					<view class="dynamic-tabs">
						<view v-for="(item, index) in tabList" :key="index" class="dynamic-tab"
							:class="{ 'dynamic-tab--active': currentTab == item.name }" @click="currentTabClcik(item)">
							<view class="dynamic-tab-label">
								{{ item.title }}
								<view class="tab-arrow" v-if="index == 5">
									<u-icon name="arrow-up" :size="15"></u-icon>
									<u-icon name="arrow-down" :size="15"></u-icon>
								</view>
							</view>
							<!-- <view
                class="underline"
                :style="{
                  transform:
                    currentTab == item.name ? 'scaleX(1)' : 'scaleX(0)',
                }"
              ></view> -->
						</view>
					</view>
				</view>
				<!-- 微信静默登录进行中：显示登录占位，避免白屏 -->
				<view class="unlogin-container app-card dynamic-login-card" v-if="silentLoginPending">
					<view class="login-pending">
						<u-loading mode="circle" size="40"></u-loading>
						<text class="login-pending-text">正在登录...</text>
					</view>
				</view>
				<!-- 未登录状态显示登录按钮 -->
				<view class="unlogin-container app-card dynamic-login-card" v-else-if="!isLoggedIn && isInitialized == true">
					<view class="login-prompt">
						<button class="app-primary-action" @click="gologin">
							<text>去登录</text>
						</button>
					</view>
				</view>
				<template v-else-if="showDynamicList">

					<DynamicList ref="dynamicListRef" use-page-timeline-locator
						@open-timeline-locator="handleDynamicTimelineOpen"
						@open-share-popup="handleDynamicShareOpen" :dynamicList="dynamicList" :mode="currentTab" @refresh-list="handleRefreshList"
						@open-spec="handleOpenSpec" @open-contact="handleOpenContact">
					</DynamicList>
					<!-- 加载更多提示 -->
					<view class="load-more-container" v-if="hasDynamicList || (isInitialized && !isLoading)">
						<view v-if="isLoading && hasMore" class="loading-text">
							<u-loading mode="circle" size="32"></u-loading>
							<text style="margin-left: 10rpx;">正在加载...</text>
						</view>
						<view v-else-if="!hasMore" class="loading-text">
							没有更多了
						</view>
					</view>
				</template>
				<view v-else-if="showListLoading"
					style="height: 260rpx; display: flex; align-items: center; justify-content: center;">
					<view class="loading-text">
						<u-loading mode="circle" size="32"></u-loading>
						<text style="margin-left: 10rpx;">正在加载...</text>
					</view>
				</view>
			</view>
		</scroll-view>

			<ProductTimelineLocator ref="productTimelineLocator"
				:new-count="shareStats.newCount" :hot-count="shareStats.hotCount"
				@close="handleDynamicTimelineClose"
				@product-tap="handleDynamicTimelineProductTap"
				@owner-action="handleDynamicTimelineOwnerAction"
				@visitor-action="handleDynamicTimelineVisitorAction" />

			<!-- 商品分享弹窗 -->
		<ProductSharePanel
			v-model="sharePanelVisible"
			:product="currentProduct"
			@close="handleSharePanelClose"
		/>

		<!-- 联系弹窗：选项列表（在 scroll-view 外，position:fixed 以页面为基准） -->
		<u-popup v-model="showContactAction" mode="bottom" border-radius="24" :safe-area-inset-bottom="false">
			<view class="contact-action-sheet">
				<view class="contact-action-item"
					v-for="(option, index) in contactActionOptions"
					:key="index"
					@tap="clickContactActionSheet(index)">
					{{ option.text }}
				</view>
				<view class="contact-action-divider"></view>
				<view class="contact-action-item contact-action-cancel" @tap="showContactAction=false">取消</view>
				<!-- <view class="contact-bottom-pad"></view> -->
			</view>
		</u-popup>
		<!-- 联系信息弹窗 -->
		<u-popup v-model="showContactInfo" mode="bottom" border-radius="24" :safe-area-inset-bottom="false">
			<view class="contact-info-sheet">
				<view class="contact-qrcode" v-if="contactQrCodeUrl">
					<image class="contact-qrcode-img" :src="contactQrCodeUrl" mode="aspectFit" show-menu-by-longpress>
					</image>
					<view class="contact-qrcode-tip">长按识别二维码</view>
				</view>
				<view class="contact-row" v-if="contactProfile && contactProfile.wxNumber">
					<view class="contact-label">微信号</view>
					<view class="contact-value">{{ contactProfile.wxNumber }}</view>
					<view class="contact-action" @tap="contactCopyText(contactProfile.wxNumber)">复制</view>
				</view>
				<view class="contact-row" v-if="contactProfile && contactProfile.qqNumber">
					<view class="contact-label">QQ号</view>
					<view class="contact-value">{{ contactProfile.qqNumber }}</view>
					<view class="contact-action" @tap="contactCopyText(contactProfile.qqNumber)">复制</view>
				</view>
				<view class="contact-row" v-if="contactProfile && contactProfile.phone">
					<view class="contact-label">手机号</view>
					<view class="contact-value">{{ contactProfile.phone }}</view>
					<view class="contact-action" @tap="contactCopyText(contactProfile.phone)">复制</view>
					<view class="contact-action primary" @tap="contactCallPhone(contactProfile.phone)">打电话</view>
				</view>
				<view class="contact-row" v-if="contactProfileLoading">
					<view class="contact-loading">加载中...</view>
				</view>
				<view class="contact-row"
					v-if="!contactProfileLoading && !contactQrCodeUrl && !(contactProfile && (contactProfile.wxNumber || contactProfile.phone || contactProfile.qqNumber))">
					<view class="contact-loading">暂无可展示的联系信息</view>
				</view>
				<view class="contact-cancel" @tap="showContactInfo=false">取消</view>
				<!-- <view class="contact-bottom-pad"></view> -->
			</view>
		</u-popup>

		<!-- 全局登录引导组件 -->
		<LoginGuide v-if="secondaryComponentsReady" :visible="showLoginGuide" :title="loginGuideTitle" :description="loginGuideDesc" :showClose="false"
			:showJiguangLogin="true" @close="showLoginGuide = false" @login-success="handleLoginSuccess" />

		<!-- 分享弹窗：延迟挂载，避免 FLOW_CREATE_NODE 渲染错误 -->
		<ShareModal v-if="shareModalReady && secondaryComponentsReady" ref="shareModal" :userInfo="userInfo" :stats="shareStats"
			:products="shareProductImages" />

		<u-popup v-if="secondaryComponentsReady" v-model="showNicknamePopup" mode="center" border-radius="24" width="84%">
			<view style="padding: 30rpx;">
				<view style="font-size: 32rpx; font-weight: bold;">设置昵称</view>
				<view style="margin-top: 20rpx;">
					<!-- #ifdef MP-WEIXIN -->
					<input type="nickname" v-model="nicknameInput" placeholder="点击输入框后可使用微信昵称"
						style="height: 80rpx; border: 1rpx solid #e5e5e5; border-radius: 12rpx; padding: 0 20rpx; font-size: 28rpx;" />
					<!-- #endif -->
					<!-- #ifndef MP-WEIXIN -->
					<input type="text" v-model="nicknameInput" placeholder="请输入昵称"
						style="height: 80rpx; border: 1rpx solid #e5e5e5; border-radius: 12rpx; padding: 0 20rpx; font-size: 28rpx;" />
					<!-- #endif -->
				</view>
				<view style="display: flex; justify-content: flex-end; gap: 20rpx; margin-top: 26rpx;">
					<button @click="showNicknamePopup = false"
						style="height: 72rpx; line-height: 72rpx; font-size: 28rpx; padding: 0 28rpx; border-radius: 12rpx; background: #f3f3f3; color: #333;">取消</button>
					<button @click="submitNickname"
						style="height: 72rpx; line-height: 72rpx; font-size: 28rpx; padding: 0 28rpx; border-radius: 12rpx; background: #3576f5; color: #fff;">保存</button>
				</view>
			</view>
		</u-popup>

		<!-- Vip发布 -->
		<VipRelease v-if="secondaryComponentsReady" ref="vip_release" />

		<!-- 规格选择弹窗 - 置于根级以解决 iOS 兼容性问题 -->
		<SelectSpecDialog v-if="secondaryComponentsReady" ref="selectSpecDialog" :currentProduct="currentSpecProduct"
			:show-marketing-original-price="currentTab === 'all'"
			@update:current-product="handleUpdateCurrentSpecProduct"></SelectSpecDialog>
		<!-- #ifdef MP-WEIXIN -->
		<!-- P0：全局登录弹窗 —— 先浏览后登录 -->
		<LoginPopup />
		<!-- #endif -->

		<!-- 搜图上传来源弹窗：苹果端（APP-PLUS）用共用组件，样式与小程序原生弹窗一致；
		     微信小程序 / H5 不渲染（仍走原生 showActionSheet，基准不动）。 -->
		<!-- #ifdef APP-PLUS -->
		<ImageSearchSourceSheet :visible.sync="imageSearchSourceSheetVisible"
			@select="handleImageSearchSourceSheetSelect" @cancel="handleImageSearchSourceSheetCancel" />
		<!-- #endif -->


        </template>
        <view v-else class="marketing-copy-landing" @tap="openMarketingLanding"><text v-if="marketingLandingError">{{marketingLandingError}} · 点击重试</text></view>

		<AppTabBar v-if="!marketingLandingTarget" active-path="pages/index/index" />
	</view>
</template>
<script>
import badgeImagesMixin from '@/utils/badgeImages.js';
import {consumeMarketingCopyEntry} from '@/utils/marketingNavigation.js';
import { createInventoryDisplayPageMixin } from '@/mixins/inventoryDisplayPageMixin.js';
import {
	initWebSocket,
	getWebSocketService
} from '@/utils/websocket.js';
import {
	applyWsOnlinePayload,
	friendUserId,
	mergeFriendOnlineFlags
} from '@/utils/onlineStatus.js';
import {
	parseSpec
} from '@/utils/validate.js';
import {
	getProductId,
	getProductOwnerId,
	parseTimelineDateGroupShareItem
} from '@/utils/productTimeline.js';
import { withAsyncShareCover } from '@/utils/shareCover.js';
import { buildShareShopUrl } from '@/utils/shareShopSession.js';
import { compressImageForSearch } from '@/utils/imageCompress.js';
	import {
		IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
		IMAGE_SEARCH_BENEFIT_NAME,
		IMAGE_SEARCH_NO_RESULT_TIP,
		IMAGE_SEARCH_REQUEST_TIMEOUT,
		IMAGE_SEARCH_TIMEOUT_TIP,
		buildImageSearchFormData,
		clearImageSearchResult,
		clearImageSearchTip as clearPageImageSearchTip,
		createImageSearchEntryGuard,
		createImageSearchTrace,
		getImageSearchError,
		getImageSearchResponseError,
		hasImageSearchResult,
		isImageSearchLoadingActive,
		markImageSearchStage,
		navigateToImageSearchResult,
		normalizeImageSearchMedia,
		normalizeImageSearchResponse,
		reportImageSearchTrace,
		showImageSearchTip as showPageImageSearchTip,
		startImageSearchLoading,
		uploadImageSearchWithRetry,
		writeImageSearchResult
} from '@/utils/imageSearch.js';
import { isImageSearchH5Runtime } from '@/utils/imageSearchMulti.js';
// #ifdef APP-PLUS
// 【2026-10-30 需求「APP 补齐【从微信聊天选择】图片选项」】App 端借道自家小程序选微信聊天图片
// （App 没有 wx.chooseMessageFile；方案见 utils/wxImportSession.js 顶部说明）。
// 仅 APP 编译：H5 / 小程序产物里不会引入该模块。
import { importOneImageSearchFileFromWechat } from '@/utils/wxImportSession.js';
// #endif
// 搜图「上传来源」弹窗：平台差异（小程序原生弹窗 / 苹果端共用组件）收敛在这个 mixin 里
import imageSearchSourceSheet from '@/mixins/imageSearchSourceSheet.js';
import { appendFxUserId, appendRefCode } from '@/utils/shareUtil.js'
import { loadShareConfig, resolveShopShareCard } from '@/utils/shareConfig.js'
import { tryAutoFollowFromShare } from '@/utils/autoFollow.js'
import FriendDynamics from "./components/FriendDynamics";
import LoginGuide from "@/components/LoginGuide/LoginGuide.vue";
import ShareModal from "@/components/ShareModal/ShareModal.vue";
import ProductSharePanel from "@/components/ProductSharePanel/ProductSharePanel.vue";
import { reportProductShare } from '@/api/share.js';
import ProductTimelineLocator from '@/components/ProductTimelineLocator/ProductTimelineLocator.vue';
import contactMixin from '@/mixins/contactMixin.js'
	import ShopShareButton from "@/components/ShopShareButton/ShopShareButton.vue";
	import baseURL, {
		uploadUrl,
		wsUrl
	} from '@/utils/BaseUrl';
import {
	upload as uploadFile
} from '@/utils/http.js';
import VipRelease from "@/components/Vip/release";
import SelectSpecDialog from "@/components/SelectSpecDialog/SelectSpecDialog.vue";
import { perfMonitor } from "@/utils/perfMonitor.js";
import { prefetchAlbumData } from '@/utils/albumPrefetch.js';
const publicImageBaseUrl = `${uploadUrl}images/public/`;
const defaultAvatarUrl = '/static/default-avatar.png';
// 发布/编辑/删除商品后由发布页写入，首页 onShow 消费：清空「全部 / 我的」tab 列表缓存并按需重拉。
// 之前只有「店铺首页发布」才写这个标记，从首页一键发布时首页收不到任何信号，
// 切到「我的」tab 仍命中 60s 内的旧缓存，表现为"刚发布的商品在动态里看不到，只有进店铺才有"。
const SHOP_PRODUCT_CHANGE_KEY = '__shop_product_change__';
// 本地持久化的 tab 列表缓存（冷启动首屏秒显用），每次列表变动都要一起清掉
const TAB_LIST_STORAGE_PREFIX = 'dy_tab_cache_v1_';
const TAB_LIST_CACHE_NAMES = ['all', 'mine', 'friend', 'new'];
// 首页「拍照搜同款」→ 搜图结果页的一次性图片交接 key。
// 必须与 utils/imageSearchHistory.js 的 IMAGE_SEARCH_PENDING_CAPTURE_KEY 完全一致（结果页用那个模块消费）；
// 首页在主包里、主包体积只剩几 KB，所以这里只写字面量，不 import 整个历史模块（理由见方法注释）。
const IMAGE_SEARCH_PENDING_CAPTURE_KEY = '__image_search_pending_capture__';
// 入口标记：只写进交接数据的 entry 字段，用于排查"这次搜图来自哪个入口"
const IMAGE_SEARCH_CAPTURE_ENTRY_HOME = 'home-native-camera';
const headerOptionTemplate = [{
	icon: 'https://qaw.wwyxc.xyz/api/files/images/public/index-icon-1.png',
	count: 0, // 修改：从API加载
	unit: "位",
	title: "我的粉丝",
	bg: `linear-gradient(to right top, #e16a49, #e88152)`,
},
{
	icon: 'https://qaw.wwyxc.xyz/api/files/images/public/index-icon-2.png',
	count: 0, // 修改：从API加载
	unit: "件",
	title: "今日上新",
	bg: `linear-gradient(to right top, #34a461, #50ba7a)`,
},
{
	icon: 'https://qaw.wwyxc.xyz/api/files/images/public/index-icon-3.png',
	count: 0, // 修改：从API加载
	unit: "件",
	title: "全部数量",
	bg: `linear-gradient(to right top, #3475f5, #3c7df6)`,
},
];

const createHeaderOptions = () => headerOptionTemplate.map((item) => ({
	...item
}));

export default {
	components: {
		FriendDynamics,
		LoginGuide,
		VipRelease,
		ShareModal,
			ProductSharePanel,
			ProductTimelineLocator,
			ShopShareButton,
		SelectSpecDialog
	},
	mixins: [badgeImagesMixin, contactMixin, imageSearchSourceSheet, createInventoryDisplayPageMixin(function () { return (this.dynamicList || []).map(item => item.createUserId || item.userId) })],
	data() {
		return {
			marketingLandingTarget: '',
            marketingLandingReady: false,
            marketingLandingOpening: false,
            marketingLandingError: '',
			latestListRequestId: 0,
			pendingListReload: false,
			pendingListReloadLite: false,
			imageSearchTrace: null,
			latestImageSearchRequestId: 0,
			// 需求9（口径纠正）：搜图没结果时留在首页显示提示（可关闭、会自动消失、重新选图即清除）
			imageSearchTip: '',
			imageSearchTipTimer: null,
			homeBootstrapPromise: null,
			statisticsPromise: null,
			shareProductImagesPromise: null,
			lastStatisticsLoadedAt: 0,
			hasDeferredStartupRun: false,
			deferredInitTimer: null,
			componentReadyTimer: null,
			onShowTimer: null,
			webSocketInitTimer: null,
			shareImagePrepareTimer: null,
			friendStatusRefreshTimer: null,
			dynamicShareCloseTimer: null,
			searchNavigateTimer: null,
			tabPrefetchTimer: null,
			tabPrefetchPromise: null,
			scrollRestoreTimer: null,
			lastListScrollTop: 0,
			pendingListScrollTop: 0,
			scrollRestoreTop: null,
			authReadyHandler: null,
			isPageActive: false,
			isWebSocketInitialized: false,
			connectionHandler: null,
			messageHandler: null,
			suppressIndexInfoOnce: false,
			currentSpecProduct: null,
			isLoggedIn: false,
			headerOptions: createHeaderOptions(),
			publicImageBaseUrl,
			defaultAvatarUrl,
			tabList: [{
				title: "全部",
				name: "all",
			},
			{
				title: "我的",
				name: "mine",
			},
				// {
				// 	title: "好友",
				// 	name: "friend",
				// },
				// {
				// 	title: "上新",
				// 	name: "new",
				// },
			],
			currentPage: 1, // 当前页码
			pageSize: 20, // 首屏优先返回较小批次，缩短接口响应与列表渲染时间
			totalPages: 0, // 总页数
			isInitialized: false, // 是否正在加载
			isLoading: false, // 是否正在加载
			hasMore: true, // 是否还有更多数据
			isRefreshing: false, // 是否正在下拉刷新
			silentLoginPending: false, // 微信静默登录进行中

			currentTab: "all",
			topHight: 0,
			shareData: {
				title: "默认标题",
				image: "/static/share.jpg",
			},
			userInfo: {}, // 用户信息
			showNicknamePopup: false,
			nicknameInput: '',
			dynamicList: [],
			// 仅在当前页面生命周期内缓存“全部 / 我的”列表，切换标签时可即时展示。
			tabListCache: {},
			tabListCacheMaxAge: 60000,
			// 已消费过的商品变更标记时间戳，避免同一条 add/edit 标记在每次 onShow 都触发重拉
			lastConsumedProductChangeAt: 0,
			// 本次停留在其它页期间发生过商品变更（SHOP_PRODUCT_CHANGED 事件），下次 onShow 必须重拉列表
			productListDirty: false,
			allFriends: [],
			currentTabFlag: 0,
			// 用户id
			userId: '',
			// 登录引导相关
			showLoginGuide: false,
			loginGuideTitle: '请先登录',
			loginGuideDesc: '登录后即可查看完整内容',
			// 搜索相关
			searchKeyword: '',
			searchPageNavigating: false,
			// 未读消息数
			unreadMessageCount: 0,
			// 分享弹窗状态
			showSharePopup: false,
			sharePanelVisible: false,
			currentProduct: null,
			currentProductImages: [],
			shareModalReady: false, // 延迟挂载，避免 FLOW 渲染错误
			secondaryComponentsReady: false, // 延迟挂载非核心组件以加速首屏
			shareProductImagesRemote: [],
			lastShareImagePrepareAt: 0, // 上次预生成分享封面的时间，避免页面连续 onShow 反复生成
			shopVisitCount: 0,
			shopVisitPollTimer: null,
			shopVisitPolling: false,
			// scroll-view 下拉刷新相关（此前模板已绑定但从未定义，导致下拉刷新一直失效）
			// 需求三-11「Web端移除上拉刷新逻辑；小程序、APP不受影响」：
			// 本页 data 里的同名属性优先级高于 main.js 全局 mixin 的 _refresherEnabled 计算属性
			// （mixin 里 #ifdef H5 已 return false，但这里写死 true 会把它压掉），
			// 于是 H5 端仍挂着 scroll-view 刷新指示器、一拖动就重拉整页数据。
			// 因此按平台分叉：H5 关闭刷新；小程序 / APP 维持 true，行为与改动前完全一致。
			// #ifdef H5
			_refresherEnabled: false, // Web（H5）端：按需求移除上拉刷新
			// #endif
			// #ifndef H5
			_refresherEnabled: true, // 启用下拉刷新（小程序 / APP）
			// #endif
			_appRefreshStyle: 'black', // App 端下拉刷新指示器样式
			refreshTriggered: false, // 下拉刷新指示器状态（结束后必须复位 false）
		}
	},
	computed: {
		shareStats() {
			return {
				newCount: this.headerOptions[2] ? this.headerOptions[2].count : 0,
				hotCount: this.shopVisitCount || 0
			};
		},
		hasDynamicList() {
			return Array.isArray(this.dynamicList) && this.dynamicList.length > 0;
		},
		showDynamicList() {
			return this.hasDynamicList || (this.isInitialized && !this.isLoading);
		},
		showListLoading() {
			return !this.isInitialized || this.isLoading;
		},
		shareProductImages() {
			if (this.shareProductImagesRemote && this.shareProductImagesRemote.length) {
				return this.shareProductImagesRemote.slice(0, 6);
			}
			// 远程素材不可用时的兜底：从当前列表派生分享封面图。
			// 用数组引用校验缓存，避免 dynamicList 每次变化（分页/刷新）都全量 map+filter。
			if (this._shareImagesCache && this._shareImagesCache.list === this.dynamicList) {
				return this._shareImagesCache.images;
			}
			const images = (Array.isArray(this.dynamicList) ? this.dynamicList : [])
				.map((item) => this.getShareItemDisplayImage(item))
				.filter(Boolean)
				.slice(0, 6);
			this._shareImagesCache = { list: this.dynamicList, images };
			return images;
		},
		// 用户头像，后端返回字段为 avatarUrl，兼容旧字段 userAvatar
		avatarUrl() {
			if (!this.userInfo) return defaultAvatarUrl;
			const raw = this.userInfo.avatarUrl || this.userInfo.userAvatar || '';
			return String(raw).trim().replace(/^`|`$/g, '') || defaultAvatarUrl;
		},
		shouldShowOneClickSetNickname() {
			return !!this.isLoggedIn && !!this.userInfo && this.userInfo.nickname === '微信用户'
		}
	},
	mounted() {
		uni.$off('cameraImage', this.handleCameraImage);
		uni.$on('cameraImage', this.handleCameraImage);
		// 发布/编辑/删除商品时发布页会广播该事件；首页此刻通常在后台，先标脏并清缓存，回来再重拉
		uni.$off('SHOP_PRODUCT_CHANGED', this.handleShopProductChanged);
		uni.$on('SHOP_PRODUCT_CHANGED', this.handleShopProductChanged);

		// (async () => {
		// 	await this.info();
		// 	this.calculateLayout();
		// 	this.initWebSocketConnection();
		// 	this.loadUnreadMessageCount();
		// 	this.loadStatistics();
		// })();
	},
	onReady() {
        this.marketingLandingReady=true;
        if(this.marketingLandingTarget){this.openMarketingLanding();return;}
		this.isPageActive = true;
		this.ensureSecondaryComponentsReady();
		// 性能埋点：首页首帧耗时（onLoad 起点 → onReady）
		if (this._perfStartAt) {
			try {
				perfMonitor.reportPage('home_first_frame', Date.now() - this._perfStartAt);
			} catch (e) { /* 埋点异常静默 */ }
		}
	},
	onHide() {
		this.isPageActive = false;
		this.stopShopVisitAutoRefresh();
		this.clearHomeTimers();
		// 页面隐藏时清理WebSocket监听
		this.cleanupWebSocketListeners();
	},

	onUnload() {
		this.isPageActive = false;
		this.stopShopVisitAutoRefresh();
		this.clearHomeTimers();
		// 页面卸载时完全清理
		this.cleanupWebSocketListeners();
		this.removePageListeners();
	},
	beforeDestroy() {
		this.isPageActive = false;
		this.stopShopVisitAutoRefresh();
		this.clearHomeTimers();
		this.cleanupWebSocketListeners();
		this.removePageListeners();
	},
	onLoad(options) {
        const marketingTarget=consumeMarketingCopyEntry(options || {});
        if(marketingTarget){this.marketingLandingTarget=marketingTarget;return;}
		this._perfStartAt = Date.now();
		this.calculateLayout();

		// 预取分享配置（管理端可配），供同步的 onShareAppMessage 使用
		loadShareConfig((url, params, opts) => this.$get(url, params, opts));
		// 分享落地页自动关注分享者（复用店铺页/商品详情那套现成逻辑，内部有 [自动关注] 日志）
		this.tryAutoFollowOnLanding();

		if (uni.getStorageSync('token')) {
			this.checkLoginStatus();
			this.bootstrapHomePage();
		} else {
			this.isInitialized = true;
			// 静默登录进行中：首帧展示"正在登录..."占位，避免登录期间白屏
			this.silentLoginPending = !!uni.getStorageSync('__silent_login_in_progress__');
			this.silentFailHandler = () => {
				this.silentLoginPending = false;
				this.silentFailHandler = null;
			};
			uni.$on('SILENT_LOGIN_FAILED', this.silentFailHandler);
			this.authReadyHandler = () => {
				uni.$off('AUTH_READY', this.authReadyHandler);
				this.authReadyHandler = null;
				if (this.silentFailHandler) {
					uni.$off('SILENT_LOGIN_FAILED', this.silentFailHandler);
					this.silentFailHandler = null;
				}
				console.log('登录成功，刷新一次数据');
				this.silentLoginPending = false;
				this.checkLoginStatus();
				this.bootstrapHomePage(true);
				// 静默登录完成后再试一次自动关注（未登录时上一轮会直接跳过）
				this.tryAutoFollowOnLanding();
			};
			uni.$on('AUTH_READY', this.authReadyHandler);
		}


		// fx_user_id 已统一在 App.vue 中捕获，此处无需重复处理

		// 处理推荐码（URL Link 直接携带 ref 参数，不经过 scene）
		if (options && options.ref) {
			console.log('收到推荐码(URL Link):', options.ref);
			const token = uni.getStorageSync('token');
			if (token) {
				// 已登录 = 老用户，不绑定，清除推荐码
				console.log('已登录用户点击拉新链接，忽略绑定');
			} else {
				// 未登录：保留推荐码，等注册登录后由 App.vue 处理绑定
				uni.setStorageSync('referral_code', options.ref);
			}
		}

		// 处理scene参数（扫码进入）
		if (options && options.scene) {
			try {
				const scene = decodeURIComponent(options.scene);
				console.log('解析scene参数:', scene);
				const params = {};
				scene.split('&').forEach(item => {
					const [key, value] = item.split('=');
					if (key && value) {
						params[key] = value;
					}
				});
				// 处理推荐码（小程序码场景值格式: ref=XXXXX）
				if (params.ref) {
					console.log('从scene解析到推荐码:', params.ref);
					const token = uni.getStorageSync('token');
					if (token) {
						// 已登录 = 老用户，不绑定
						console.log('已登录用户扫码进入，忽略绑定');
					} else {
						// 未登录：保留推荐码，等注册登录后由 App.vue 处理绑定
						uni.setStorageSync('referral_code', params.ref);
					}
				}
			} catch (e) {
				console.error('解析scene参数失败', e);
			}
		}
	},
	onShow() {
        const marketingTarget=consumeMarketingCopyEntry();
        if(marketingTarget)this.marketingLandingTarget=marketingTarget;
        if(this.marketingLandingTarget){
            uni.hideTabBar({animation:false});
            if(this.marketingLandingReady)this.openMarketingLanding();
            return;
        }
		this.isPageActive = true;
		this.ensureSecondaryComponentsReady();
		try { uni.showTabBar({ animation: false }); } catch (e) { }
		// #ifdef MP-WEIXIN
		try {
			uni.showShareMenu({ withShareTicket: true, menus: ['shareAppMessage', 'shareTimeline'] });
		} catch (e) {}
		// #endif
		if (this.onShowTimer) clearTimeout(this.onShowTimer);
		this.onShowTimer = setTimeout(() => {
			this.onShowTimer = null;
			if (!this.isPageActive) return;
			this.restoreFriendsFromCache(); // 优先用本地缓存秒显好友栏，避免闪一下才出现
			this.checkLoginStatus();
			const token = uni.getStorageSync('token');

			if (token) {
				this.startShopVisitAutoRefresh();
				prefetchAlbumData(this.userId);
				// 发布/编辑/删除商品返回首页：让「全部 / 我的」缓存失效并重拉当前 tab。
				// 不这么做的话切「我的」会命中 60s 内的旧列表，刚发布的商品"消失"，
				// 而店铺页因为有本地补拉机制反而能看到（客户反馈的现象）。
				const productChangeConsumed = this.consumeProductListChange();
				if (productChangeConsumed || this.productListDirty) {
					this.productListDirty = false;
					// 首屏还没有列表（冷启动）时交给下面的 bootstrapHomePage 直接拉最新，避免重复请求
					if (this.dynamicList.length > 0) {
						this.shopList(false, this.currentTab === 'all');
					}
				}
				if (this.suppressIndexInfoOnce) {
					this.suppressIndexInfoOnce = false;
					return;
				}
				if (!this.homeBootstrapPromise && this.dynamicList.length === 0) {
					this.bootstrapHomePage();
				} else if (!this.homeBootstrapPromise && !this.hasDeferredStartupRun) {
					// bootstrap 仍在进行时不要提前并发 deferred 请求（否则首屏 profile + 6 个请求
					// 同时打向服务器，拖慢「全部」列表）；bootstrap 完成会自行调度。
					this.scheduleDeferredStartupTasks(120);
				} else {
					// 从发布/删除动态返回首页时统计卡片需即时同步，绕过 30s 节流
					this.loadStatistics(true);
				}
			}

			this.isInitialized = true;
		}, 50);
	},
	methods: {
        openMarketingLanding(){
            if(!this.marketingLandingTarget || this.marketingLandingOpening)return;
            this.marketingLandingOpening=true;this.marketingLandingError='';
            uni.redirectTo({url:this.marketingLandingTarget,fail:error=>{
                this.marketingLandingOpening=false;
                this.marketingLandingError='活动页面打开失败';
                console.error('[marketing copy entry] 跳转失败',String(error && error.errMsg || '未知错误').replace(/shareToken=[^&\s]*/g,'shareToken=<redacted>'));
            }});
        },
		clearHomeTimers() {
			['deferredInitTimer', 'componentReadyTimer', 'onShowTimer', 'webSocketInitTimer', 'shareImagePrepareTimer', 'friendStatusRefreshTimer', 'dynamicShareCloseTimer', 'searchNavigateTimer', 'tabPrefetchTimer', 'scrollRestoreTimer']
				.forEach((key) => {
					if (this[key]) {
						clearTimeout(this[key]);
						this[key] = null;
					}
				});
			this.searchPageNavigating = false;
		},
		removePageListeners() {
			uni.$off('cameraImage', this.handleCameraImage);
			uni.$off('SHOP_PRODUCT_CHANGED', this.handleShopProductChanged);
			if (this.authReadyHandler) {
				uni.$off('AUTH_READY', this.authReadyHandler);
				this.authReadyHandler = null;
			}
		},
		ensureSecondaryComponentsReady() {
			if (this.shareModalReady && this.secondaryComponentsReady) return;
			if (this.componentReadyTimer) clearTimeout(this.componentReadyTimer);
			this.componentReadyTimer = setTimeout(() => {
				this.componentReadyTimer = null;
				if (!this.isPageActive) return;
				this.shareModalReady = true;
				this.secondaryComponentsReady = true;
			}, 300);
		},
		scheduleNativeShareImagePreparation(delay = 300) {
			if (this.shareImagePrepareTimer) clearTimeout(this.shareImagePrepareTimer);
			this.shareImagePrepareTimer = setTimeout(() => {
				this.shareImagePrepareTimer = null;
				if (this.isPageActive) this.prepareNativeShareImage();
			}, delay);
		},
		toDisplayImageUrl(value) {
			if (!value) return '';
			const raw = String(value).trim();
			if (/^https?:\/\//i.test(raw) || raw.startsWith('/static/')) return raw;
			const path = raw
				.replace(/^\/api\/files\//i, '')
				.replace(/^api\/files\//i, '')
				.replace(/^\/files\//i, '')
				.replace(/^files\//i, '')
				.replace(/^\/uploads\//i, '')
				.replace(/^uploads\//i, '')
				.replace(/^\/+/i, '');
			return `${uploadUrl}${path}`;
		},
		isVideoUrl(url) {
			const value = String(url || '').toLowerCase();
			return /\.(mp4|mov|avi|webm|m4v)(\?.*)?$/.test(value) || value.includes('/video/');
		},
		getShareItemDisplayImage(item) {
			if (!item || typeof item !== 'object') return '';
			const image = item.image || item.imageUrl || item.pic || item.cover;
			if (!image) return '';
			const raw = String(image).trim();
			if (!this.isVideoUrl(raw)) return this.toDisplayImageUrl(raw);
			if (raw.includes('/api/files/')) {
				return this.toDisplayImageUrl(raw.replace(/\.(mp4|mov|avi|webm|m4v)(\?.*)?$/i, '.jpeg'));
			}
			const imageList = parseSpec(item.imageList);
			const videoIndex = imageList.indexOf(image);
			return videoIndex !== -1 && imageList[videoIndex + 1]
				? this.toDisplayImageUrl(imageList[videoIndex + 1])
				: '';
		},
		startShopVisitAutoRefresh() {
			this.stopShopVisitAutoRefresh();
			if (!uni.getStorageSync('token')) return;
			this.refreshShopVisitCountSilently();
			this.shopVisitPollTimer = setInterval(() => {
				this.refreshShopVisitCountSilently();
			}, 60000);
		},
		stopShopVisitAutoRefresh() {
			if (this.shopVisitPollTimer) {
				clearInterval(this.shopVisitPollTimer);
				this.shopVisitPollTimer = null;
			}
			this.shopVisitPolling = false;
		},
		async refreshShopVisitCountSilently() {
			if (this.shopVisitPolling || !uni.getStorageSync('token')) return;
			this.shopVisitPolling = true;
			try {
				const res = await this.$get("/user/shop/visit-count", {}, {
					showLoading: false,
					showError: false
				});
				if (res && res.code === 200) {
					this.shopVisitCount = Number(res.data) || 0;
				}
			} catch (e) {
			} finally {
				this.shopVisitPolling = false;
			}
		},
		// DynamicList 点击「联系TA」→ 打开联系弹窗
		// 分享落地页自动关注分享者：复用 utils/autoFollow.js（与店铺页/商品详情同一套逻辑）
		tryAutoFollowOnLanding() {
			return tryAutoFollowFromShare(
				{
					get: (url, params, options) => this.$get(url, params, options),
					post: (url, params, options) => this.$post(url, params, options)
				},
				{ source: 'index-landing' }
			);
		},
		handleDynamicTimelineOpen(context) {
			this.$nextTick(() => {
				const locator = this.$refs.productTimelineLocator;
				if (!locator || locator.open(context) !== true) {
					uni.showToast({ title: '定位功能暂不可用，请稍后重试', icon: 'none' });
					return;
				}
				try { uni.hideTabBar({ animation: true }); } catch (e) {}
			});
		},
		handleDynamicTimelineClose() {
			try { uni.showTabBar({ animation: true }); } catch (e) {}
		},
		handleDynamicTimelineProductTap(item) {
			const locator = this.$refs.productTimelineLocator;
			if (locator) locator.close();
			const dynamicList = this.$refs.dynamicListRef;
			if (dynamicList) dynamicList.handleTimelineProductTap(item);
		},
		handleDynamicTimelineOwnerAction(payload) {
			const dynamicList = this.$refs.dynamicListRef;
			if (dynamicList) dynamicList.handleTimelineOwnerAction(payload);
		},
		handleDynamicTimelineVisitorAction(payload) {
			const dynamicList = this.$refs.dynamicListRef;
			if (dynamicList) dynamicList.handleTimelineVisitorAction(payload);
		},

		// DynamicList 点击「一键分享」
		handleDynamicShareOpen(item) {
			this.currentProduct = item || null;
			this.currentProductImages = [];
			this.$nextTick(() => {
				this.sharePanelVisible = true;
				try { uni.hideTabBar({ animation: true }); } catch(e) {}
			});
		},
		handleSharePanelClose() {
			this.sharePanelVisible = false;
			this.currentProduct = null;
			this.currentProductImages = [];
			try { uni.showTabBar({ animation: true }); } catch(e) {}
		},


		handleOpenContact(payload) {
			if (payload && payload.targetUserId) {
				// 第 4 个参数是商品信息：带了它，聊天页会把这个商品做成卡片带过来
				// （甲方 2026-09-28「联系TA → 在线聊天」带商品卡片）
				this.openContactOptions(payload.targetUserId, payload.chatTitle || '店主', '', payload.product || null);
			}
		},
		resetHomeBootstrapState() {
			if (this.deferredInitTimer) {
				clearTimeout(this.deferredInitTimer);
				this.deferredInitTimer = null;
			}
			this.homeBootstrapPromise = null;
			this.hasDeferredStartupRun = false;
		},
		restoreCachedUserInfo() {
			const cachedUserInfo = uni.getStorageSync('userInfo');
			if (!cachedUserInfo || typeof cachedUserInfo !== 'object') return;

			// 与资料接口保持相同优先级，避免旧 userAvatar 覆盖当前头像。
			let userAvatar = cachedUserInfo.avatarUrl || cachedUserInfo.userAvatar || '';
			if (!userAvatar && cachedUserInfo.avatarName) {
				const avatarName = String(cachedUserInfo.avatarName);
				userAvatar = /^https?:\/\//i.test(avatarName)
					? avatarName
					: `${uploadUrl}${avatarName.replace(/\/uploads\//g, '')}`;
			}

			this.userInfo = {
				...cachedUserInfo,
				userAvatar: userAvatar || defaultAvatarUrl
			};
			this.userId = cachedUserInfo.userId || this.userId;
		},
		async bootstrapHomePage(force = false) {
			const token = uni.getStorageSync('token');
			if (!token) {
				this.isInitialized = true;
				return;
			}

			if (force) {
				this.resetHomeBootstrapState();
			} else if (this.homeBootstrapPromise) {
				return this.homeBootstrapPromise;
			}

			this.restoreCachedUserInfo();
			// 冷启动立即用本地缓存渲染列表，防首屏空白（随后由网络请求覆盖为最新数据）
			this.hydrateTabListFromStorage(this.currentTab);

			this.homeBootstrapPromise = (async () => {
				const criticalTasks = [this.info()];
				if (force || this.dynamicList.length === 0) {
					criticalTasks.push(this.shopList(false, true));
				}

				await Promise.allSettled(criticalTasks);
				this.scheduleDeferredStartupTasks(120);
				this.isInitialized = true;
			})().finally(() => {
				this.homeBootstrapPromise = null;
			});

			return this.homeBootstrapPromise;
		},
		scheduleDeferredStartupTasks(delay = 120) {
			if (this.hasDeferredStartupRun) return;
			if (this.deferredInitTimer) {
				clearTimeout(this.deferredInitTimer);
			}
			this.deferredInitTimer = setTimeout(() => {
				this.deferredInitTimer = null;
				this.runDeferredStartupTasks();
			}, delay);
		},
		runDeferredStartupTasks() {
			const token = uni.getStorageSync('token');
			if (!token || this.hasDeferredStartupRun) return;

			this.hasDeferredStartupRun = true;
			Promise.allSettled([
				this.loadUnreadMessageCount(),
				this.loadStatistics(),
				this.fetchMyReferralCode(),
				this.loadFriends()
			]);

			if (this.webSocketInitTimer) clearTimeout(this.webSocketInitTimer);
			this.webSocketInitTimer = setTimeout(() => {
				this.webSocketInitTimer = null;
				if (this.isPageActive && uni.getStorageSync('token')) {
					this.initWebSocketConnection();
				}
			}, 400);
		},
		gologin() {
			// #ifdef MP-WEIXIN
			this.showLoginGuide = true
			// #endif
			// #ifndef MP-WEIXIN
			uni.navigateTo({
				url: '/subpages/login/login'
			})
			// #endif
		},
		oneClickSetNickname() {
			if (!this.checkLoginWithDesc('登录后即可设置昵称')) return;
			this.nicknameInput = ''
			this.showNicknamePopup = true
		},
		async submitNickname() {
			const nextNickname = (this.nicknameInput || '').trim()
			if (!nextNickname) {
				uni.showToast({
					title: '请输入昵称',
					icon: 'none'
				})
				return
			}

			try {
				uni.showLoading({
					title: '设置中...',
					mask: true
				})

				await this.$post('/user/profile', {
					nickname: nextNickname
				}, {
					showLoading: false
				})

				const storageUserInfo = uni.getStorageSync('userInfo') || {}
				uni.setStorageSync('userInfo', {
					...storageUserInfo,
					nickname: nextNickname
				})

				this.userInfo = {
					...this.userInfo,
					nickname: nextNickname
				}
				this.showNicknamePopup = false
				await this.info()
				uni.showToast({
					title: '设置成功',
					icon: 'success'
				})
			} catch (e) {
				uni.showToast({
					title: '设置失败',
					icon: 'none'
				})
			} finally {
				try {
					uni.hideLoading()
				} catch (e) { }
			}
		},
		checkLoginStatus() {
			const token = uni.getStorageSync('token');

			// 判断是否登录：只要有token就认为已登录
			if (token) {
				this.isLoggedIn = true;
				this.showLoginGuide = false;
			} else {
				this.isLoggedIn = false;
				this.showLoginGuide = false; // 不自动弹出，需要点击按钮
			}
		},
		indexInfo() {
			return this.bootstrapHomePage(true);
		},
		// 登录成功处理
		handleLoginSuccess() {
			// 登录成功后隐藏弹窗
			this.showLoginGuide = false;
			// 更新登录状态
			this.isLoggedIn = true;
			// 检查是否有待绑定的推荐码（后端会校验注册时间，老用户会被拒绝）
			const referralCode = uni.getStorageSync('referral_code');
			if (referralCode) {
				this.bindReferrer(referralCode);
				uni.removeStorageSync('referral_code');
			}
			// 加载数据
			this.indexInfo()
		},

		checkLoginAndShowGuide() {
			const token = uni.getStorageSync('token');

			if (!token) {
				this.showLoginGuide = true;
				this.loginGuideTitle = '请先登录';
				this.loginGuideDesc = '登录后即可继续操作';
				return false;
			}

			return true;
		},

		checkLoginWithDesc(desc = '登录后即可继续操作') {
			const token = uni.getStorageSync('token');

			if (!token) {
				this.showLoginGuide = true;
				this.loginGuideTitle = '请先登录';
				this.loginGuideDesc = desc;
				return false;
			}

			return true;
		},


		// 处理子组件请求刷新列表
		async handleRefreshList() {
			console.log('收到刷新列表请求，重新加载数据');
			this.clearTabListCache();
			// loadStatistics(true)：删除/下架/置顶动态后统计卡片需即时同步，绕过 30s 节流
			await Promise.allSettled([
				this.shopList(false),
				this.loadStatistics(true)
			]);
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
		calculateLayout() {
			const systemInfo = uni.getSystemInfoSync();
			// #ifdef APP-PLUS
			this.topHight = systemInfo.statusBarHeight || 0;
			// #endif
			// #ifndef APP-PLUS
			this.topHight = 0;
			// #endif
		},
		// WebSocket相关方法
		initWebSocketConnection() {
			if (!this.isPageActive || this.isWebSocketInitialized) return;
			this.isWebSocketInitialized = true;

			// 初始化WebSocket连接（全局单例）
			initWebSocket(wsUrl);

			const websocketService = getWebSocketService();

			// 订阅用户状态消息
			websocketService.subscribe('/topic/user-status', this.handleUserStatusMessage);

			// 监听连接事件
			this.connectionHandler = () => {
				console.log('WebSocket已连接');
			};

			// 监听全局消息事件
			this.messageHandler = (message) => {
				this.handleAllMessages(message);
			};

			// 注册事件监听
			uni.$on('websocket:connected', this.connectionHandler);
			uni.$on('websocket:message', this.messageHandler);
		},
		cleanupWebSocketListeners() {
			const websocketService = getWebSocketService();

			// 取消订阅
			websocketService.unsubscribe('/topic/user-status', this.handleUserStatusMessage);

			// 移除事件监听
			if (this.connectionHandler) {
				uni.$off('websocket:connected', this.connectionHandler);
			}
			if (this.messageHandler) {
				uni.$off('websocket:message', this.messageHandler);
			}
			this.connectionHandler = null;
			this.messageHandler = null;
			this.isWebSocketInitialized = false;
		},
		handleUserStatusMessage(message) {
			const payload = (message && message.payload) || message;
			if (payload) this.handleUserStatusChange(payload);
		},

		handleAllMessages(message) {
			console.log('收到消息:', message);
			// 可以根据message.destination分发到不同的处理方法
		},
		sendMessage() {
			if (this.$websocket && this.$websocket.getIsConnected()) {
				this.$websocket.sendMessage('/chat', {
					text: 'Hello'
				}, this.$websocket.MESSAGE_TYPES.TOPIC)
			} else {
				console.error('无法发送消息：WebSocket未连接');
				uni.showToast({
					title: '连接已断开，请重新连接',
					icon: 'none'
				});
			}
		},

		/**
		 * @param {Object} event
		 */
		handleuserFollowsMessage(event) {
			console.log('关注状态变化:', event)
		},
		/**
		 * 处理用户状态变化事件
		 */
		handleUserStatusChange(payload) {
			const event = applyWsOnlinePayload(payload);
			if (!event) return;
			const friends = this.allFriends || [];
			for (let i = 0; i < friends.length; i++) {
				const f = friends[i];
				if (friendUserId(f) !== event.userId) continue;
				this.$set(f, 'isOnline', event.online);
				this.$set(f, 'onlineStatus', event.online ? 1 : 0);
				break;
			}
		},
		/**
		 * 首屏先恢复本地缓存的好友列表（秒显），避免每次进入都要等 /user/follow/following
		 * 网络返回才渲染，消除好友栏"闪一下才出现"。loadFriends 成功后再后台刷新覆盖。
		 */
		restoreFriendsFromCache() {
			if (!uni.getStorageSync('token')) {
				this.allFriends = [];
				return;
			}
			if (Array.isArray(this.allFriends) && this.allFriends.length > 0) return;
			const cachedUser = uni.getStorageSync('userInfo') || {};
			const userId = this.userId || (this.userInfo && this.userInfo.userId) || cachedUser.userId || 'anonymous';
			try {
				const cached = uni.getStorageSync(`user_following_cache_${userId}`);
				if (Array.isArray(cached) && cached.length > 0) {
					this.allFriends = cached;
					this.applyFriendOnlineStatus();
				}
			} catch (e) {}
		},
		/**
		 * 加载好友列表
		 */
		async loadFriends() {
			try {
				const res = await this.$get("/user/follow/following", {}, {
					showLoading: false,
				});
				if (res.code === 200) {
					this.allFriends = res.data.list;
					this.applyFriendOnlineStatus();
					// 写入缓存，供下次首屏秒显
					try {
						const cachedUser = uni.getStorageSync('userInfo') || {};
						const userId = this.userId || (this.userInfo && this.userInfo.userId) || cachedUser.userId || 'anonymous';
						uni.setStorageSync(`user_following_cache_${userId}`, this.allFriends);
					} catch (e) {}
					console.log('我关注的在线好友', this.allFriends);
				}
			} catch (error) {
				console.error('加载好友列表失败', error);
			}
		},
		/**
		 * 合并接口在线标记与 WebSocket 集合。
		 * 集合为空时必须保留接口返回的 isOnline，否则顶部好友栏会全部变成灰点。
		 */
		applyFriendOnlineStatus() {
			mergeFriendOnlineFlags(this.allFriends, (friend, key, value) => {
				this.$set(friend, key, value);
			});
		},
		getTabFlag(tabName) {
			const flags = {
				mine: 1,
				friend: 2,
				new: 3
			};
			return flags[tabName] || 0;
		},
		getTabListCacheKey(tabName) {
			const cachedUser = uni.getStorageSync('userInfo') || {};
			const userId = this.userId || (this.userInfo && this.userInfo.userId) || cachedUser.userId || 'anonymous';
			return `${userId}:${tabName}`;
		},
		getTabListCache(tabName) {
			const entry = this.tabListCache[this.getTabListCacheKey(tabName)];
			if (!entry || !Array.isArray(entry.products)) return null;
			if (Date.now() - entry.cachedAt > this.tabListCacheMaxAge) return null;
			return entry;
		},
		applyTabListCache(entry) {
			this.dynamicList = entry.products.slice();
			this.currentPage = entry.currentPage;
			this.totalPages = entry.totalPages;
			this.hasMore = entry.hasMore;
		},
		cacheCurrentTabList(tabName) {
			const cacheKey = this.getTabListCacheKey(tabName);
			const entry = {
				products: (this.dynamicList || []).slice(),
				currentPage: this.currentPage,
				totalPages: this.totalPages,
				hasMore: this.hasMore,
				cachedAt: Date.now()
			};
			this.$set(this.tabListCache, cacheKey, entry);
			// 持久化到本地存储，供冷启动首屏秒显（防白屏）
			try {
				uni.setStorageSync('dy_tab_cache_v1_' + tabName, entry);
			} catch (e) { /* 存储失败忽略 */ }
		},
		// 冷启动时从本地存储同步读取上一次的商品列表，立即渲染，避免首屏空白
		hydrateTabListFromStorage(tabName) {
			try {
				if (this.dynamicList && this.dynamicList.length > 0) return;
				const cached = uni.getStorageSync('dy_tab_cache_v1_' + tabName);
				if (!cached || !Array.isArray(cached.products) || cached.products.length === 0) return;
				// 冷启动防白屏：允许稍旧的缓存（10分钟），避免一闪而过；正常在途的列表仍会覆盖为最新
				const maxAge = Math.max(this.tabListCacheMaxAge || 0, 600000);
				if (Date.now() - (Number(cached.cachedAt) || 0) > maxAge) return;
				this.applyTabListCache(cached);
			} catch (e) { /* 缓存异常静默 */ }
		},
		clearTabListCache(tabName) {
			if (!tabName) {
				this.tabListCache = {};
				// 内存缓存清了，本地持久化缓存也要一起清：否则冷启动会先把旧列表贴上去（最长 10 分钟）
				TAB_LIST_CACHE_NAMES.forEach((name) => {
					try {
						uni.removeStorageSync(TAB_LIST_STORAGE_PREFIX + name);
					} catch (e) { /* 存储异常忽略 */ }
				});
				return;
			}
			this.$delete(this.tabListCache, this.getTabListCacheKey(tabName));
		},
		/**
		 * 发布页广播的商品变更（add / edit / delete / pin）：标脏并清缓存，回到首页 onShow 再重拉。
		 * 与 consumeProductListChange 互补：事件是会话内即时信号，标记负责跨页面/跨启动的兜底。
		 */
		handleShopProductChanged(payload) {
			if (!payload || !payload.type) return;
			const ownerId = payload.ownerId || payload.userId || '';
			if (ownerId && this.userId && String(ownerId) !== String(this.userId)) return;
			this.productListDirty = true;
			this.clearTabListCache();
		},
		/**
		 * 消费发布页写入的商品变更标记（add / edit / delete / pin）。
		 * 命中则让「全部 / 我的」列表缓存全部失效，返回 true 供调用方决定是否重拉当前 tab。
		 * 只处理自己的商品：标记也可能由浏览他人店铺时的置顶/删除写入。
		 */
		consumeProductListChange() {
			let payload = null;
			try {
				payload = uni.getStorageSync(SHOP_PRODUCT_CHANGE_KEY);
			} catch (e) {
				return false;
			}
			if (!payload || !payload.type) return false;
			const ownerId = payload.ownerId || payload.userId || '';
			if (ownerId && this.userId && String(ownerId) !== String(this.userId)) return false;
			// 同一条标记只消费一次，避免每次 onShow 都触发重拉
			const changedAt = Number(payload.updatedAt) || 0;
			if (changedAt && changedAt <= this.lastConsumedProductChangeAt) return false;
			this.lastConsumedProductChangeAt = changedAt || Date.now();
			try {
				uni.removeStorageSync(SHOP_PRODUCT_CHANGE_KEY);
			} catch (e) { /* 存储异常忽略 */ }
			this.clearTabListCache();
			return true;
		},
		requestProductList(tabFlag, params) {
			if (tabFlag === 0) {
				return this.$get('/product/list/index/all', params, { showLoading: false });
			}
			if (tabFlag === 1) {
				// /product/my 异常时退到店铺列表接口：两者后端走同一段 ES 查询
				// （ProductEsServiceImpl#searchMyShopProducts），数据一致，店铺页已验证可用。
				if (this._mineListFallbackUsed && this.userId) {
					return this.$get(`/product/user/${this.userId}`, params, { showLoading: false });
				}
				return this.$get('/product/my', params, { showLoading: false });
			}
			if (tabFlag === 2) {
				return this.$get('/product/list', {
					...params,
					friendOnly: true
				}, { showLoading: false });
			}
			if (tabFlag === 3) {
				return this.$get('/product/new', params, { showLoading: false });
			}
			return Promise.resolve(null);
		},
		parseProductListResponse(data) {
			if (!data || data.code !== 200 || !data.data) {
				throw new Error((data && data.message) || '商品列表响应异常');
			}
			const payload = data.data;
			return {
				products: Array.isArray(payload) ? payload :
					(Array.isArray(payload.products) ? payload.products : (Array.isArray(payload.list) ? payload.list : [])),
				total: Number(payload.total)
			};
		},
		scheduleTabListPrefetch() {
			if (this.currentTab !== 'all' || !this.isPageActive || !uni.getStorageSync('token') || this.getTabListCache('mine')) return;
			if (this.tabPrefetchTimer) clearTimeout(this.tabPrefetchTimer);
			this.tabPrefetchTimer = setTimeout(() => {
				this.tabPrefetchTimer = null;
				if (this.isPageActive && this.currentTab === 'all') this.prefetchTabList('mine');
			}, 800);
		},
		async prefetchTabList(tabName) {
			if (this.tabPrefetchPromise || this.getTabListCache(tabName) || !uni.getStorageSync('token')) return;
			const tabFlag = this.getTabFlag(tabName);
			this.tabPrefetchPromise = this.requestProductList(tabFlag, {
				page: 1,
				size: this.pageSize
			}).then((data) => {
				const { products, total } = this.parseProductListResponse(data);
				const totalPages = Number.isFinite(total) && total >= 0 ? Math.ceil(total / this.pageSize) : 0;
				this.$set(this.tabListCache, this.getTabListCacheKey(tabName), {
					products,
					currentPage: 2,
					totalPages,
					hasMore: (totalPages === 0 || 1 < totalPages) && products.length >= this.pageSize,
					cachedAt: Date.now()
				});
			}).catch((error) => {
				console.warn(`预加载${tabName}列表失败`, error);
			}).finally(() => {
				this.tabPrefetchPromise = null;
			});
			return this.tabPrefetchPromise;
		},
		currentTabClcik(item) {
			const nextTab = item && item.name;
			if (!nextTab) return;

			// 切换前校验登录，避免未登录时标签高亮已切换、数据却未加载。
			if (nextTab !== 'all') {
				if (!this.checkLoginWithDesc('登录后即可查看该分类')) return;
			}
			if (nextTab === this.currentTab && this.dynamicList.length) return;

			this.currentTab = nextTab;
			console.log('切换标签:', nextTab);

			this.currentTabFlag = this.getTabFlag(nextTab);
			// 让切换前尚未返回的请求失效，避免覆盖新标签的数据。
			this.latestListRequestId++;
			this.pendingListReload = false;

			const cache = this.getTabListCache(nextTab);
			if (cache) {
				this.applyTabListCache(cache);
				return;
			}

			// 重置分页参数并重新加载数据
			this.currentPage = 1;
			this.hasMore = true;
			this.dynamicList = [];

			// 重新加载商品列表（切回「全部」首屏仍走 lite 轻量接口）
			this.shopList(false, nextTab === 'all');
		},
		/**
		 * 处理搜索输入（防抖）
		 */
		goToSearchPage() {
			if (!this.checkLoginWithDesc('\u767b\u5f55\u540e\u5373\u53ef\u641c\u7d22\u5546\u54c1')) return;
			if (this.searchPageNavigating) return;
			const pages = typeof getCurrentPages === 'function' ? getCurrentPages() : [];
			const currentRoute = Array.isArray(pages) && pages.length ? pages[pages.length - 1].route : '';
			if (currentRoute === 'subpages/search/searchCenter' || currentRoute === 'subpages/search/dynamicSearch') return;
			this.searchKeyword = '';
			this.searchPageNavigating = true;
			uni.navigateTo({
				url: '/subpages/search/searchCenter',
				complete: () => {
					if (this.searchNavigateTimer) clearTimeout(this.searchNavigateTimer);
					this.searchNavigateTimer = setTimeout(() => {
						this.searchNavigateTimer = null;
						this.searchPageNavigating = false;
					}, 300);
				}
			});
		},
		/**
		 * 执行搜索
		 */
		async handleSearch() {
			this.goToSearchPage();
		},
		async ensureImageSearchVip() {
			this.secondaryComponentsReady = true;
			await this.$nextTick();
			const vipRelease = this.$refs && this.$refs.vip_release;
			if (!vipRelease || typeof vipRelease.getconfig !== 'function') {
				console.warn('[image-search] vip component not ready, allow once');
				return true;
			}
			try {
				// 权益接口只负责提示，不应阻塞原生相册/相机入口。
				// 测试环境接口异常或超时时按原有组件的“默认放行”策略继续，
				// 避免用户点击后长时间没有任何反馈。
				const checkPromise = Promise.resolve(vipRelease.getconfig(IMAGE_SEARCH_BENEFIT_NAME));
				const timeoutPromise = new Promise((resolve) => {
					setTimeout(() => resolve(true), 1500);
				});
				return !!(await Promise.race([checkPromise, timeoutPromise]));
			} catch (e) {
				console.warn('[image-search] vip check failed, continue search', e);
				return true;
			}
		},
		/**
		 * 处理以图搜图
		 */
		async handleImageSearch() {
			console.log('[image-search] home camera tapped');
			if (!this.checkLoginWithDesc('登录后即可使用以图搜图功能')) {
				console.warn('[image-search] home 未登录：已弹登录引导');
				return;
			}

			this.imageSearchTrace = createImageSearchTrace('home');

			// 统一自定义弹窗（iOS/Android/H5/小程序样式一致），
			// 不能让它后面的会员校验或好友列表请求阻塞用户操作。
			this.openNativeImageSourceSheet();
		},

		/**
		 * 首页搜索框「拍照搜同款」按钮（2026-11-01 新增；同日二次调整：改用系统原生相机）。
		 *
		 * ⚠️ 2026-11-02：搜索框最右侧的「图」入口已按甲方要求整体下线（含按钮与样式），
		 *   本方法目前**没有任何按钮绑定**，作为"一键拍照直进结果页"的备用链路保留。
		 *   要恢复该交互，在 .home-search 里加回一个热区 view 并绑 handleImageSnapSearch 即可
		 *   （样式可参考 .toolbar-hit--camera 的写法）。
		 *
		 * 交互：点按钮 → 直接调起系统相机 → 拍完进入全新搜图结果页
		 *   （subpages/search/imageSearchPage：顶部历史图片条 + 下方商品列表）。
		 *
		 * 为什么不再走自研整页取景页（原 subpages/shop/camera/imageSearchCamera，已删除）：
		 *   App 端 <camera> 是原生组件，盖在它上面的 <cover-view> 在 App（尤其 Android）上
		 *   不会派发 click 事件，真机实测关闭 / 快门 / 翻转 / 闪光灯四个按钮全部点不动，
		 *   取景页等于"看得到、按不了"。改用系统相机后不再自绘取景 UI：
		 *   既不踩原生组件层级/事件的坑，交互也与微信拍照、拼多多「拍照搜同款」一致。
		 *
		 * 平台差异（三端都走同一个 API）：
		 *   · 小程序：uni.chooseImage 调起微信拍照；
		 *   · App：uni.chooseImage 调起系统相机；
		 *   · H5：移动端浏览器以 capture 方式调起系统相机（桌面浏览器会退化成选文件，可接受）。
		 *
		 * 失败与取消：用户取消拍照属于正常路径，静默返回；真正失败才 toast。
		 * 登录/权益不通过时由对应方法内部提示。
		 */
		async handleImageSnapSearch() {
			console.log('[image-search] home snap button tapped');
			if (!this.checkLoginWithDesc('登录后即可使用以图搜图功能')) {
				console.warn('[image-search] home snap 未登录：已弹登录引导');
				return;
			}
			// 权益校验沿用既有口径（按「以图搜图」权益名，1.5s 超时放行，
			// 保证接口慢/异常时用户点按钮也有反应，不会静默失败）
			if (!(await this.ensureImageSearchVip())) return;

			// 校验通过后才调相机：避免用户拍完才发现没权限（白拍一次体验很差）
			this.captureImageForImageSearch(IMAGE_SEARCH_CAPTURE_ENTRY_HOME);
		},

		/**
		 * 调系统相机拍一张，拍完直接进搜图结果页。
		 *
		 * 为什么"拍照 + 跳转"都收在首页做，而不是再开一个页面：
		 *   整条链路只有「拍一张 → 交给结果页」两步，自研页面只会多一层返回栈
		 *   和一套原生组件层级问题（见 handleImageSnapSearch 的注释）。
		 *
		 * @param {String} entry 入口标记，仅用于排查（写进待处理图片的 entry 字段）
		 * @returns {void}
		 */
		captureImageForImageSearch(entry) {
			// 极端兼容：个别旧基础库没有 chooseImage，给一句明确提示，不要静默失败
			if (typeof uni.chooseImage !== 'function') {
				uni.showToast({ title: '当前环境不支持拍照，请改用相册选图', icon: 'none' });
				return;
			}
			uni.chooseImage({
				count: 1,
				// compressed：相机原图动辄 3~8MB，选图时先压一次，配合结果页的
				// compressImageForSearch 二次压缩，能明显缩短"拍照 → 出结果"的等待
				sizeType: ['compressed'],
				// 只允许相机：本按钮语义就是"拍照搜同款"，相册入口走原来那个相机图标
				sourceType: ['camera'],
				success: (res) => {
					const filePath = res && res.tempFilePaths && res.tempFilePaths[0];
					if (!filePath) {
						uni.showToast({ title: '拍照失败，请重试', icon: 'none' });
						return;
					}
					// 先写交接再跳转：结果页 onShow 读一次并立刻删除（consume 语义），
					// 写不进去就别跳了，否则用户会进到一个空空的结果页
					if (!this.writePendingImageSearchCapture(filePath, entry)) {
						uni.showToast({ title: '拍照结果保存失败，请重试', icon: 'none' });
						return;
					}
					uni.navigateTo({ url: '/subpages/search/imageSearchPage?from=home-camera' });
				},
				fail: (err) => {
					// cancel（用户取消）与权限被拒 / 相机异常都会走 fail。
					// 错误信息里带 cancel 的视为正常取消（静默）；其余情况给一次提示，
					// 否则用户遇到「点了没反应」会以为按钮坏了。
					const message = String((err && (err.errMsg || err.message)) || '');
					if (!/cancel/i.test(message)) {
						uni.showToast({ title: '调起相机失败，请检查相机权限', icon: 'none' });
					}
				}
			});
		},

		/**
		 * 写「待处理图片」：首页拍的图交给搜图结果页（一次性交接）。
		 *
		 * 为什么不 import utils/imageSearchHistory.js：
		 *   那个模块 300 多行，首页在主包、主包体积只剩几 KB 余量；
		 *   首页只需要"写一次 storage"这一个动作，就地实现即可，不需要整套历史逻辑。
		 * ⚠️ key 字面量必须与 utils/imageSearchHistory.js 的
		 *   IMAGE_SEARCH_PENDING_CAPTURE_KEY（'__image_search_pending_capture__'）保持一致，
		 *   tests/imageSearchWiring.test.js 有断言守住这一点。
		 *
		 * @param {String} filePath 本地临时图片路径
		 * @param {String} entry 入口标记
		 * @returns {Boolean} 是否写入成功
		 */
		writePendingImageSearchCapture(filePath, entry) {
			const safePath = String(filePath || '').trim();
			if (!safePath) return false;
			try {
				uni.setStorageSync(IMAGE_SEARCH_PENDING_CAPTURE_KEY, {
					filePath: safePath,
					entry: entry === undefined || entry === null ? '' : String(entry),
					createdAt: Date.now()
				});
				return true;
			} catch (error) {
				console.warn('[image-search] 写入待处理图片失败：' + (error && error.message));
				return false;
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
				// 拍照 - 跳转到自定义相机页面
				this.suppressIndexInfoOnce = true;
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
						} catch (e) { }
					}
				});
				return;
			}
			if (key === 'wechatFile') {
				this.handleWechatFileUpload();
				return;
			}
			if (key !== 'album') return;
			// 统一走带 chooseImage 降级的相册选择，兼容旧版基础库/开发者工具。
			this.chooseAlbumMediaForImageSearch();
		},

		/**
		 * 从微信聊天（聊天图片/截图等）选择图片搜图（需求3.1）
		 *
		 * 【2026-10-30 需求「APP 补齐【从微信聊天选择】图片选项」】三个平台分支说明：
		 *   · 微信小程序（基准，逻辑与改动前完全一致）：原生 wx.chooseMessageFile，count:1；
		 *   · App：微信没有向 App 开放读聊天文件的能力，改走「借道自家小程序」——
		 *     建一次性导入会话 → URL Scheme 唤起微信小程序导入页 → 用户在那边选聊天图片并确认
		 *     → 回 App 取回文件（见 handleWechatChatImportOnApp / utils/wxImportSession.js）；
		 *   · H5：保持原有提示（不属于本次范围）。
		 */
		handleWechatFileUpload() {
			// #ifdef MP-WEIXIN
			uni.chooseMessageFile({
				count: 1,
				type: 'all',
				extensionType: ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'mp4', 'mov', 'm4v', 'avi', '3gp', 'wmv', 'flv'],
				success: async (fileRes) => {
					const file = fileRes && fileRes.tempFiles && fileRes.tempFiles[0];
					if (!file || !file.path) {
						return;
					}
					if (!this.imageSearchTrace) this.imageSearchTrace = createImageSearchTrace('home-wechat-file');
					markImageSearchStage(this.imageSearchTrace, 'selection');
					if (!(await this.ensureImageSearchVip())) return;
					const mediaType = this.getSearchMediaType(file, file.path);
					this.uploadAndSearchImage(file.path, mediaType === 'video' ? 'video' : 'image', mediaType === 'video' ? 'video' : 'image');
				},
				fail: () => {
					// 用户取消选择不提示
				}
			});
			// #endif
			// #ifdef APP-PLUS
			this.handleWechatChatImportOnApp();
			// #endif
			// #ifdef H5
			uni.showToast({ title: '请在小程序端从微信聊天选择', icon: 'none' });
			// #endif
		},

		// #ifdef APP-PLUS
		/**
		 * App 端：从微信聊天导入一张图片后直接搜图。
		 *
		 * <p>流程见 utils/wxImportSession.js：建会话 → 唤起微信小程序导入页 → 用户选图并「确认导入」
		 * → 本页轮询到结果后取回文件（已下载为本地临时路径）→ 与小程序端 count:1 的单图链路
		 * {@link #uploadAndSearchImage} 完全一致地继续（同样的 VIP 校验、同样的埋点阶段）。</p>
		 *
		 * <p>失败处理：未装微信 / 会话过期 / 超时（用户没在小程序里确认）都给一次 toast，
		 * 绝不静默返回，避免出现"点了没反应"。</p>
		 */
		async handleWechatChatImportOnApp() {
			if (!this.imageSearchTrace) this.imageSearchTrace = createImageSearchTrace('home-wechat-file');
			markImageSearchStage(this.imageSearchTrace, 'selection');
			const imported = await importOneImageSearchFileFromWechat();
			if (!imported || !imported.ok) {
				const message = (imported && imported.message) || '没有收到从微信导入的图片，请重试';
				uni.showToast({ title: message, icon: 'none' });
				return;
			}
			if (!(await this.ensureImageSearchVip())) return;
			this.uploadAndSearchImage(imported.file.tempFilePath, 'image', 'image');
		},
		// #endif

		getSearchMediaType(file, filePath) {
			const rawType = file && (file.fileType || file.type);
			if (rawType === 'video' || rawType === 'image') return rawType;
			const ext = String(filePath || '').split('?')[0].split('.').pop().toLowerCase();
			return ['mp4', 'mov', 'm4v', 'avi', '3gp', 'webm'].includes(ext) ? 'video' : 'image';
		},

		chooseAlbumMediaForImageSearch() {
			// 需求：相册里要能选到视频，选中视频时上传「视频封面（第一帧）」去搜图，
			// 而不是把整个视频传上去。小程序/App 走 chooseMedia（图片+视频混合可选，
			// 视频项自带 thumbTempFilePath 封面帧，由 normalizeImageSearchMedia 取用）；
			// H5 端 chooseMedia 能力不一致，仍按只选图片处理。
			if (typeof uni.chooseMedia === 'function' && !isImageSearchH5Runtime()) {
				uni.chooseMedia({
					count: 1,
					mediaType: ['image', 'video'],
					sourceType: ['album'],
					success: async (mediaRes) => {
						const media = normalizeImageSearchMedia(mediaRes);
						if (!media.ok) {
							uni.showToast({ title: media.message, icon: 'none' });
							return;
						}
						markImageSearchStage(this.imageSearchTrace, 'selection');
						if (!(await this.ensureImageSearchVip())) return;
						this.uploadAndSearchImage(media.filePath, 'image', media.sourceMediaType);
					},
					fail: (err) => {
						const searchError = getImageSearchError(err, '选择文件失败');
						if (!searchError.silent) uni.showToast({ title: searchError.message, icon: 'none' });
					}
				});
				return;
			}

			// 旧版基础库 / H5：chooseImage 只能选图片，兼容开发者工具。
			if (typeof uni.chooseImage === 'function') {
				uni.chooseImage({
					count: 1,
					sizeType: ['compressed'],
					sourceType: ['album'],
					success: async (imgRes) => {
						const filePath = imgRes && imgRes.tempFilePaths && imgRes.tempFilePaths[0];
						if (!filePath) {
							uni.showToast({ title: '未选择图片', icon: 'none' });
							return;
						}
						markImageSearchStage(this.imageSearchTrace, 'selection');
						if (!(await this.ensureImageSearchVip())) return;
						this.uploadAndSearchImage(filePath, 'image', 'image');
					},
					fail: (err) => {
						const searchError = getImageSearchError(err, '选择文件失败');
						if (!searchError.silent) uni.showToast({ title: searchError.message, icon: 'none' });
					}
				});
				return;
			}

			uni.showToast({ title: '当前基础库不支持相册选择', icon: 'none' });
		},

		/**
		 * 处理相机返回的图片
		 */
		async handleCameraImage(filePath) {
			console.log('收到相机图片:', filePath);
			if (!this.imageSearchTrace) this.imageSearchTrace = createImageSearchTrace('home-camera');
			markImageSearchStage(this.imageSearchTrace, 'selection');
			this.suppressIndexInfoOnce = true;
			if (!this.checkLoginWithDesc('登录后即可使用以图搜图功能')) return;
			const vipOk = await this.ensureImageSearchVip();
			if (!vipOk) return;
			this.uploadAndSearchImage(filePath, 'image', 'image', 'full');
		},
		getMediaType(file, filePath) {
			const rawType = file && (file.fileType || file.type);
			if (rawType === 'video' || rawType === 'image') return rawType;
			const ext = String(filePath || '').split('?')[0].split('.').pop().toLowerCase();
			return ['mp4', 'mov', 'm4v', 'avi', '3gp', 'webm'].includes(ext) ? 'video' : 'image';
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
			getImageSearchProductId(item) {
				if (!item) return '';
				const keys = ['id', 'productId', 'product_id', 'relaId', 'rela_id', 'goodsId', 'itemId'];
				const key = keys.find((name) => item[name] !== undefined && item[name] !== null && String(item[name]).trim());
				if (key) return String(item[key]).trim();
				return item.__imageSearch && item.__imageSearch.productId ? String(item.__imageSearch.productId) : '';
			},
			optimizeDynamicImageSearchItems(items) {
				// 后端已按“自己/关注用户每人一条”轮询排序；这里只去重，不能再按相似度全局重排。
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

		/**
		 * 上传图片并搜索
		 *
		 * 需求9（2026-09-23，口径纠正 2026-09-23）：入口页先判断"有没有结果"再决定跳不跳——
		 *   有结果 → 跳结果页（原逻辑）
		 *   空结果 → **不跳转**，就在首页显示「未找到相似商品…」提示条（可关闭/重新选图即清除）
		 *   失败   → **不跳转**，在首页显示可操作提示（与"服务暂时不可用"同一套文案）
		 * 遮罩（"识别中..."）用收口器统一闭合：成功/空结果/失败/超时/被新请求顶掉都会关，
		 * 且一律"先关遮罩再提示"，杜绝提示与遮罩同屏（甲方截图 bug）。
		 */
		async uploadAndSearchImage(filePath, mediaType = 'image', sourceMediaType = mediaType, queryVariant = '') {
			clearImageSearchResult();
			// 新一轮选图/重试：先把上一次的提示清掉，避免残留
			this.clearImageSearchTip();
			if (!this.imageSearchTrace) this.imageSearchTrace = createImageSearchTrace('home');
			const loadingSequence = startImageSearchLoading({
				title: '识别中...',
				mask: true
			});
			const guard = createImageSearchEntryGuard({
				sequence: loadingSequence,
				onTimeout: () => {
					// 超时：作废本轮（后到的响应会被 requestId 判断丢弃），留在首页提示可重试
					this.latestImageSearchRequestId += 1;
					reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: 'timeout' });
					this.imageSearchTrace = null;
					this.showImageSearchTip(IMAGE_SEARCH_TIMEOUT_TIP);
				}
			});

			const requestId = ++this.latestImageSearchRequestId;
			let uploadFilePath = filePath;
			try {
				uploadFilePath = mediaType === 'video' ? filePath : await compressImageForSearch(filePath);
				markImageSearchStage(this.imageSearchTrace, 'prepare');
			} catch (e) {
				guard.settle();
				reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: 'prepare_failed' });
				this.imageSearchTrace = null;
				this.showImageSearchTip('上传失败，请重试');
				return;
			}
			if (requestId !== this.latestImageSearchRequestId) {
				guard.settle();
				return;
			}

				const formData = buildImageSearchFormData({
					page: 1,
					size: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
					searchScope: 'dynamic',
					mediaType,
					queryVariant
				});

			uploadImageSearchWithRetry({
				url: baseURL + '/product/searchByImage',
				showLoading: false,
				timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
				filePath: uploadFilePath,
				name: 'image',
				header: {
					'Authorization': 'Bearer ' + uni.getStorageSync('token')
				},
				formData,
				success: (uploadFileRes) => {
					console.log('原始响应:', uploadFileRes);

					const result = normalizeImageSearchResponse(uploadFileRes);
					markImageSearchStage(this.imageSearchTrace, 'request');

					if (requestId !== this.latestImageSearchRequestId) {
						guard.settle();
						return;
					}

					if (result.ok) {
						console.log('图片搜索结果:', result.data);

						const items = this.optimizeDynamicImageSearchItems(result.items);
						markImageSearchStage(this.imageSearchTrace, 'normalize');
						const timings = reportImageSearchTrace(this.imageSearchTrace, { ok: true, count: items.length });
						// 需求9（口径纠正）：没结果**不跳转**，就在首页显示「未找到相似商品…」提示条，
						// 也不写缓存（避免结果页读到一条空数据集）
						if (!hasImageSearchResult(result)) {
							guard.settle();
							this.imageSearchTrace = null;
							this.showImageSearchTip(IMAGE_SEARCH_NO_RESULT_TIP);
							return;
						}
						const cacheOk = writeImageSearchResult({
							items,
								filePath: uploadFilePath,
								page: 1,
								pageSize: IMAGE_SEARCH_DEFAULT_PAGE_SIZE,
								total: result.total,
								formData,
								candidates: result.candidates,
								entry: 'home',
							mediaType,
							sourceMediaType,
							timings
						});
						this.imageSearchTrace = null;
						if (!cacheOk) {
							guard.settle();
							this.showImageSearchTip('搜索结果缓存失败，请重试');
							return;
						}
						// 遮罩由 guard 先行收口（finishLoading: null）：跳转链路不再二次关遮罩，
						// 否则会误关结果页自己刚显示的 loading
						guard.settle();
						this.clearImageSearchTip();
						navigateToImageSearchResult({
							toastTitle: `找到${items.length}个相似商品`,
							toastIcon: 'success',
							finishLoading: null
						});
					} else {
						guard.settle();
						const responseError = getImageSearchResponseError(result, '未找到相似商品');
						console.error('[image-search] server response', result.raw);
						reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: responseError.code });
						this.imageSearchTrace = null;
						// 需求9：失败同样不跳转，留在首页给可操作提示（文案与"服务暂时不可用"那套一致）
						this.showImageSearchTip(responseError.message);
					}
				},
				fail: (error) => {
					guard.settle();
					console.error('图片上传失败:', error);
					const searchError = getImageSearchError(error, '图片上传失败，请重试');
					reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: searchError.code });
					this.imageSearchTrace = null;
					if (!searchError.silent) this.showImageSearchTip(searchError.message);
				}
			});
		},
		/**
		 * 需求9（口径纠正）：把搜图「没结果 / 失败」的提示显示在首页上。
		 * 页面 data 里已声明 imageSearchTip / imageSearchTipTimer（Vue2 响应式要求）。
		 */
		showImageSearchTip(text) {
			return showPageImageSearchTip(this, text);
		},
		/** 需求9：清除首页搜图提示（重新选图、成功跳转、点「关闭」时调用，避免残留） */
		clearImageSearchTip() {
			clearPageImageSearchTip(this);
		},
		/**
		 * 获取未读消息数量
		 */
		async loadUnreadMessageCount() {
			const token = uni.getStorageSync('token');
			if (!token) {
				this.unreadMessageCount = 0;
				return;
			}

			try {
				const [inboxResult, chatResult] = await Promise.allSettled([
					this.$get("/inbox/unread/count", {}, {
						showLoading: false
					}),
					this.$get("/chat/unread/count", {}, {
						showLoading: false
					})
				]);

				const inboxCount = (inboxResult.status === 'fulfilled' && inboxResult.value && inboxResult.value.code === 200) ?
					(Number(inboxResult.value.data) || 0) :
					0;
				const chatCount = (chatResult.status === 'fulfilled' && chatResult.value && chatResult.value.code === 200) ?
					(Number(chatResult.value.data) || 0) :
					0;

				this.unreadMessageCount = inboxCount + chatCount;
				console.log('未读消息数:', this.unreadMessageCount);
			} catch (error) {
				console.error('获取未读消息数失败:', error);
				this.unreadMessageCount = 0;
			}
		},
		/**
		 * 绑定推荐人
		 */
		async bindReferrer(referralCode) {
			if (!referralCode) return;
			try {
				const res = await this.$post('/commission/bind-referrer', {
					referralCode: referralCode
				}, { showLoading: false, showError: false });
				if (res && res.code === 200) {
					console.log('绑定推荐人成功');
					// 绑定成功后清除存储的推荐码
					uni.removeStorageSync('referral_code');
				} else {
					console.log('绑定推荐人失败:', res && res.msg);
				}
			} catch (e) {
				console.error('绑定推荐人异常:', e);
			}
		},
		/**
		 * 获取并缓存当前用户的推荐码，供分享时使用
		 */
		async fetchMyReferralCode() {
			try {
				const res = await this.$get('/commission/referral-code', {}, { showLoading: false, showError: false });
				if (res && res.code === 200 && res.data && res.data.referralCode) {
					uni.setStorageSync('my_referral_code', res.data.referralCode);
				}
			} catch (e) {
				// 静默失败，不影响主流程
			}
		},
		/**
		 * 加载统计数据
		 */
		async loadStatistics(force = false) {
			if (!uni.getStorageSync('token')) return;
			if (this.statisticsPromise) return this.statisticsPromise;
			if (!force && this.lastStatisticsLoadedAt && Date.now() - this.lastStatisticsLoadedAt < 30000) return;

			if (!this.lastStatisticsLoadedAt) {
				const cacheData = uni.getStorageSync('user_homepage_statistics');
				if (Array.isArray(cacheData) && cacheData.length === this.headerOptions.length) {
					this.headerOptions = this.headerOptions.map((item, index) => ({
						...item,
						count: Number(cacheData[index] && cacheData[index].count) || 0
					}));
				}
			}

			this.statisticsPromise = (async () => {
				const userStats = await this.$get('/user/statistics', {}, {
					showLoading: false,
					showError: false
				});
				if (!userStats || userStats.code !== 200 || !userStats.data) return;

				this.headerOptions = this.headerOptions.map((item, index) => ({
					...item,
					count: Number([
						userStats.data.followersCount,
						userStats.data.dynamicsCount,
						userStats.data.productsCount
					][index]) || 0
				}));
				this.lastStatisticsLoadedAt = Date.now();
				uni.setStorageSync('user_homepage_statistics', this.headerOptions);
				this.scheduleNativeShareImagePreparation();
			})().catch((error) => {
				console.error('加载统计数据失败:', error);
			}).finally(() => {
				this.statisticsPromise = null;
			});

			return this.statisticsPromise;
		},
		/**
		 * 跳转到信箱
		 */
		goToMailbox() {
			if (!this.checkLoginAndShowGuide()) return;

			uni.switchTab({
				url: '/pages/mailbox/mailbox'
			});
		},
		/**
		 * 分享店铺
		 */
		async shareShop() {
			if (!this.checkLoginAndShowGuide()) return;

			// 分享入口可能早于首屏延迟组件挂载完成，点击时主动挂载，避免“第一次点不动”。
			this.shareModalReady = true;
			this.secondaryComponentsReady = true;
			await this.loadShareProductImages();
			await this.$nextTick();

			const shareModal = this.$refs.shareModal;
			if (shareModal && typeof shareModal.open === 'function') {
				shareModal.open();
				return;
			}
			uni.showToast({ title: '分享组件加载中，请稍后重试', icon: 'none' });
		},

		// 抽离：加载"最近上新图"作为分享封面三图素材，供弹窗分享与右上角原生分享菜单共用
		async loadShareProductImages() {
			if (this.shareProductImagesPromise) return this.shareProductImagesPromise;
			const userId = this.userId || (this.userInfo ? this.userInfo.userId : '');
			if (!userId) {
				this.shareProductImagesRemote = [];
				return;
			}

			this.shareProductImagesPromise = (async () => {
				const res = await this.$get(`/product/user/${userId}/latest-images`, {
					limit: 6
				}, {
					showLoading: false
				});
				const list = res && res.code === 200 && Array.isArray(res.data) ? res.data : [];
				this.shareProductImagesRemote = list
					.map((image) => {
						const raw = String(image || '').trim();
						return this.isVideoUrl(raw) && raw.includes('/api/files/')
							? raw.replace(/\.(mp4|mov|avi|webm|m4v)(\?.*)?$/i, '.jpeg')
							: raw;
					})
					.map((image) => this.toDisplayImageUrl(image))
					.filter(Boolean)
					.slice(0, 6);
			})().catch(() => {
				this.shareProductImagesRemote = [];
			}).finally(() => {
				this.shareProductImagesPromise = null;
			});

			return this.shareProductImagesPromise;
		},

		// 供右上角小程序原生分享菜单使用：后台预生成与弹窗中"分享给好友"按钮一致的分享封面图
		async prepareNativeShareImage() {
			try {
				if (!this.isPageActive || !this.userId) return;
				// 从子页面（如店铺页）返回会强制刷新统计并触发预生成；1 分钟内不重复执行，
				const now = Date.now();
				if (now - this.lastShareImagePrepareAt < 60000) return;
				this.lastShareImagePrepareAt = now;
				await this.loadShareProductImages();
				const modal = this.$refs && this.$refs.shareModal;
				if (modal && typeof modal.prepareShareCardImage === 'function') {
                                   await modal.prepareShareCardImage();
				}
			} catch (e) {
				// 预生成失败不影响页面，分享时会退回默认头像
			}
		},
           buildShopShareCard(options = {}) {
                   return resolveShopShareCard({
                           modal: this.$refs && this.$refs.shareModal,
                           datasetTitle: options.datasetTitle,
                           datasetImage: options.datasetImage,
                           shopName: (this.userInfo && this.userInfo.nickname) || '',
                           fallbackTitle: this.shareData.title,
                           fallbackImage: this.userInfo.userAvatar ? this.toDisplayImageUrl(this.userInfo.userAvatar) : this.shareData.image
                   });
           },
           buildAsyncShopSharePayload(base = {}, options = {}) {
                   const payload = {
                           ...base,
                           ...this.buildShopShareCard(options)
                   };
                   const modal = this.$refs && this.$refs.shareModal;
                   if (!modal || typeof modal.prepareShareCardImage !== 'function') {
                           return payload;
                   }
                   return {
                            ...payload,
                            promise: Promise.resolve()
                                    .then(() => modal.prepareShareCardImage({ force: true }))
                                    .then((imageUrl) => ({
                                            title: payload.title,
                                            path: payload.path,
                                            imageUrl: imageUrl || payload.imageUrl
                                    })).catch(() => ({
                                            title: payload.title,
                                            path: payload.path,
                                            imageUrl: payload.imageUrl
                                    }))
                   };
           },
		publishGoods() {
			console.log(' clicked publish');

			if (!this.checkLoginWithDesc('登录后即可发布商品')) return;

			uni.navigateTo({
				url: `/subpages/shop/addProduct/addProduct`,
			});
		},
		goMerchantBill() {
			if (!this.checkLoginWithDesc('登录后即可开单')) return;
			uni.navigateTo({
				url: '/subpages/order/merchantBill',
				fail: () => uni.showToast({ title: '打开开单页失败', icon: 'none' })
			});
		},
		// 我的相册
		myShop() {
			if (!this.checkLoginWithDesc('登录后即可查看我的相册')) return;
			prefetchAlbumData(this.userId);
			uni.navigateTo({
				url: `/subpages/user/user?userId=${this.userId}`,
			});
		},
		async shopList(isLoadMore = false, lite = false) {
			// 检查登录状态
			const token = uni.getStorageSync('token');

			// 如果是"全部"标签且未登录，可以显示一些公开数据
			if (this.currentTab === 'all' && !token) {
				// 可以显示一些示例数据或空状态
				this.dynamicList = [];
				this.isLoading = false;
				if (!isImageSearchLoadingActive()) uni.hideLoading();
				uni.stopPullDownRefresh();
				return;
			}

			// 其他标签需要登录
			if (this.currentTab !== 'all' && !token) {
				this.dynamicList = [];
				this.isLoading = false;
				if (!isImageSearchLoadingActive()) uni.hideLoading();
				uni.stopPullDownRefresh();
				return;
			}

			// 防止重复加载
			if (this.isLoading) {
				if (!isLoadMore) {
					this.pendingListReload = true;
					this.pendingListReloadLite = lite;
					this.latestListRequestId++;
				}
				return;
			}

			const requestId = ++this.latestListRequestId;
			const tabName = this.currentTab;
			const tabFlag = this.currentTabFlag;
			this.isLoading = true;

			try {
				// 如果不是加载更多，重置页码
				if (!isLoadMore) {
					this.currentPage = 1;
					this.hasMore = true;
				}

				let data = [];
				const params = {
					page: this.currentPage,
					size: this.pageSize
				};
				if (lite && !isLoadMore && tabFlag === 0) {
					params.lite = true;
				}

				data = await this.requestProductList(tabFlag, params);

				if (requestId !== this.latestListRequestId) return;
				const { products, total } = this.parseProductListResponse(data);

				this.totalPages = Number.isFinite(total) && total >= 0
					? Math.ceil(total / this.pageSize)
					: 0;
				this.dynamicList = isLoadMore
					? [...(Array.isArray(this.dynamicList) ? this.dynamicList : []), ...products]
					: products;
				this.hasMore = (this.totalPages === 0 || this.currentPage < this.totalPages) && products.length >= this.pageSize;
				this.currentPage++;
				this.cacheCurrentTabList(tabName);
				if (isLoadMore) this.restoreListScrollPosition(this.pendingListScrollTop);
				if (!isLoadMore && tabName === 'all') this.scheduleTabListPrefetch();
			} catch (error) {
				if (requestId !== this.latestListRequestId) return;
				console.error('加载商品列表失败:', error);
				// 「我的」接口异常（400/超时/响应结构异常）时，前端会保留旧列表，
				// 表现为"刚发布的商品看不到"。这里改用店铺列表接口重拉一次兜底。
				if (tabName === 'mine' && !this._mineListFallbackUsed && this.userId && !isLoadMore) {
					this._mineListFallbackUsed = true;
					this._mineFallbackPending = true;
					console.warn('[我的列表] /product/my 请求失败，改用店铺列表接口兜底：',
						(error && error.message) || error);
					return;
				}
				uni.showToast({
					title: '加载失败',
					icon: 'none'
				});
			} finally {
				const shouldStopPullDownRefresh = this.isRefreshing;
				this.isLoading = false;
				this.isRefreshing = false;

				// 隐藏加载状态
				if (!isImageSearchLoadingActive()) uni.hideLoading();
				if (shouldStopPullDownRefresh) uni.stopPullDownRefresh();

				if (this._mineFallbackPending) {
					this._mineFallbackPending = false;
					this.pendingListReload = false;
					this.shopList(false);
					return;
				}

				if (this.pendingListReload) {
					this.pendingListReload = false;
					// 保留 lite 标记：pending 重发若是首屏「全部」列表，仍走轻量接口，避免退化成全量拖慢首屏
					const reloadLite = this.pendingListReloadLite;
					this.pendingListReloadLite = false;
					this.shopList(false, reloadLite);
				}
			}
		},

		/**
		 * 页面触底事件
		 */
		handleListScroll(event) {
			const detail = event && event.detail;
			const scrollTop = detail && Number(detail.scrollTop);
			if (Number.isFinite(scrollTop) && scrollTop >= 0) {
				this.lastListScrollTop = scrollTop;
			}
		},
		restoreListScrollPosition(scrollTop) {
			const target = Number(scrollTop);
			if (!Number.isFinite(target) || target <= 0) return;

			this.$nextTick(() => {
				// 先写入相邻数值，确保小程序在列表 setData 后一定收到滚动恢复指令。
				this.scrollRestoreTop = target + 1;
				if (this.scrollRestoreTimer) clearTimeout(this.scrollRestoreTimer);
				this.scrollRestoreTimer = setTimeout(() => {
					this.scrollRestoreTimer = null;
					this.scrollRestoreTop = target;
				}, 16);
			});
		},
		handleScrollToLowerSilent() {
			if (this.isLoading || !this.hasMore) {
				return;
			}
			this.pendingListScrollTop = this.lastListScrollTop;
			this.shopList(true);
		},
		// 获取用户信息
		async info() {
			try {
				const data = await this.$get("/user/profile", {}, {
					showLoading: false,
				});

				if (data && data.data) {
					// 优先使用接口返回的 avatarUrl，其次根据 avatarName 拼接，最后使用本地兜底图
					const avatarName = String(data.data.avatarName || '');
					const avatarUrl = data.data.avatarUrl
						|| data.data.userAvatar
						|| (avatarName ? (/^https?:\/\//i.test(avatarName)
							? avatarName
							: `${uploadUrl}${avatarName.replace(/\/uploads\//g, '')}`) : '')
						|| defaultAvatarUrl;

					const nextUserInfo = {
						...data.data,
						userAvatar: avatarUrl
					};
					this.userInfo = nextUserInfo;
					this.userId = this.userInfo.userId
					uni.setStorageSync('userInfo', nextUserInfo);
				}
			} catch (err) {
				// 设置默认头像
				if (!this.userInfo.avatarUrl && !this.userInfo.userAvatar) {
					this.userInfo.userAvatar = defaultAvatarUrl;
				}
			}
		},
		async onScrollViewRefresh() {
			// #ifdef H5
			// 需求三-11「Web端移除上拉刷新逻辑；小程序、APP不受影响」：
			// H5 端不再执行任何刷新。上方 _refresherEnabled 已为 false（指示器不渲染、手势不响应），
			// 这里再兜底一次，防止后续代码通过 refreshTriggered / uni.startPullDownRefresh
			// 等方式把刷新流程带起来。
			// 只做早退：不清数据、不发请求；小程序 / APP 编译时本段被整体裁掉，走下方原逻辑。
			this.refreshTriggered = false;
			return;
			// #endif
			// #ifndef H5
			// 以下为原有刷新流程，仅小程序 / APP 编译（H5 产物里整段被裁掉）：
			// 复位指示器 -> 关闭残留 loading -> 并行重拉商品列表、未读数、好友、统计。
			this.refreshTriggered = true;
			this.isRefreshing = true;
			// 兜底：刷新属于静默操作，若之前有残留的全局 loading 弹窗，先关闭，避免“下拉刷新后一直加载”
			try {
				uni.hideLoading();
			} catch (e) { /* 没有显示 loading 时 hideLoading 为无害的空操作 */ }
			try {
				if (!uni.getStorageSync('token')) return;
				this.clearTabListCache();

				// 并行加载数据
				await Promise.all([
					this.shopList(false), // 重新加载商品列表
					this.loadUnreadMessageCount(), // 更新未读消息数
					this.loadFriends(), // 更新好友列表
					this.loadStatistics(true) // 更新首页统计卡片
				]);

			} catch (error) {
				console.error('刷新失败:', error);
				uni.showToast({
					title: '刷新失败',
					icon: 'none'
				});
			} finally {
				this.isRefreshing = false;
				// scroll-view 下拉刷新：结束后必须将 refresher-triggered 复位 false，否则指示器一直转
				this.refreshTriggered = false;
				uni.stopPullDownRefresh();
			}
			// #endif
		},
	},
	onShareAppMessage(res) {
		// #ifdef MP-WEIXIN
		// ✅ 处理ShareModal的自定义分享
		if (res.from === 'button' && res.target && res.target.dataset && (res.target.dataset.title || res.target.dataset.img)) {
			const { title, img } = res.target.dataset;
                   return this.buildAsyncShopSharePayload({
                           path: appendRefCode(this.userId ? `/subpages/user/user?userId=${this.userId}` : "/pages/index/index")
                   }, {
                           datasetTitle: title,
                           datasetImage: img
                   });
		}

		// 处理通过按钮触发的分享（如商品列表中的分享）
		if (res.from === 'button' && res.target && res.target.dataset && res.target.dataset.item) {
			const item = res.target.dataset.item;
			const dateShare = parseTimelineDateGroupShareItem(item);
			if (dateShare) {
				const query = [
					`userId=${encodeURIComponent(dateShare.userId)}`,
					`date=${encodeURIComponent(dateShare.date)}`,
					`title=${encodeURIComponent(dateShare.title)}`
				];
				if (dateShare.newCount) query.push(`newCount=${encodeURIComponent(dateShare.newCount)}`);
				if (dateShare.hotCount) query.push(`hotCount=${encodeURIComponent(dateShare.hotCount)}`);
				if (dateShare.shopLink) query.push(`shopLink=${encodeURIComponent(dateShare.shopLink)}`);
				query.push('from=share');
				const base = {
					title: dateShare.shareTitle,
					path: appendRefCode(`/subpages/user/dateProducts?${query.join('&')}`),
					imageUrl: dateShare.imageUrl || '/static/share.jpg'
				};
				// 用 canvas 把时间组前 3 件商品合成卡片封面（微信 promise 字段支持异步封面）
				return withAsyncShareCover({
					base,
					locator: this.$refs.productTimelineLocator,
					coverUrls: item.coverUrls
				});
			}
			console.log('分享商品:', item);

			// 获取第一张图片
			let imageUrl = '/static/share.jpg';

			// 优先使用生成的带价格的分享图
			if (item.shareImage) {
				imageUrl = item.shareImage;
			} else if (item.imageList) {
				const images = parseSpec(item.imageList);
				if (images && images.length > 0) {
					imageUrl = this.toDisplayImageUrl(images[0]);
				}
			} else if (item.image) {
				imageUrl = this.toDisplayImageUrl(item.image);
			}
			const rawTitle = (item && item.description ? String(item.description) : (item && item.name ? String(item.name) : '商品'));
			const cleanTitle = rawTitle.replace(/\s+/g, ' ').trim().slice(0, 30);
			// 动态/feed 场景：item.id 是动态ID，商品ID 在 productInfo.productId，分享跳转必须用商品ID
			const shareProductId = getProductId(item);
			if (!shareProductId) {
				console.warn('[onShareAppMessage] 无法解析分享商品ID，item:', item);
			}
			// 分享到微信（好友）埋点：带上 shareTarget，卖家统计的“微信分享次数”才会真实计数
			if (shareProductId) reportProductShare(shareProductId, 'WECHAT');
			const nestedShop = item && item.shop;
			const itemShopLink = (item && (item.shopLink || item.shop_link || item.storeLink)) ||
				(nestedShop && (nestedShop.shopLink || nestedShop.shop_link || nestedShop.link)) || '';
			return {
				title: cleanTitle,
				path: appendRefCode(buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
					id: shareProductId,
					userId: getProductOwnerId(item),
					shopUserId: getProductOwnerId(item),
					shopLink: itemShopLink,
					from: 'share'
				})),
				imageUrl: imageUrl
			};
		}
		// #endif

		// 当前正通过 ProductSharePanel 分享商品：从右上角菜单触发
		if (this.sharePanelVisible && this.currentProduct) {
			const item = this.currentProduct;
			const shareProductId = getProductId(item) || item.id;
			if (shareProductId) reportProductShare(shareProductId, 'WECHAT');
			let imageUrl = '/static/share.jpg';
			if (item.shareImage) {
				imageUrl = item.shareImage;
			} else if (item.imageList) {
				const images = parseSpec(item.imageList);
				if (images && images.length > 0) {
					imageUrl = this.toDisplayImageUrl(images[0]);
				}
			} else if (item.image) {
				imageUrl = this.toDisplayImageUrl(item.image);
			}
			const rawTitle = (item && item.description ? String(item.description) : (item && item.name ? String(item.name) : '商品'));
			const cleanTitle = rawTitle.replace(/\s+/g, ' ').trim().slice(0, 30);
			const nestedShop = item && item.shop;
			const itemShopLink = (item && (item.shopLink || item.shop_link || item.storeLink)) ||
				(nestedShop && (nestedShop.shopLink || nestedShop.shop_link || nestedShop.link)) || '';
			return {
				title: cleanTitle,
				path: appendRefCode(buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
					id: shareProductId,
					userId: getProductOwnerId(item),
					shopUserId: getProductOwnerId(item),
					shopLink: itemShopLink,
					from: 'share'
				})),
				imageUrl: imageUrl
			};
		}

		// 右上角小程序原生分享菜单：与弹窗中"分享给好友"按钮保持完全一致
		// 口径见 utils/shareConfig.js#resolveShopShareCard：
		// 用户自定义封面/文案 > 管理端配置（SHARE → shop）> 弹窗 Canvas 卡片/默认文案 > 兜底
		// 如果用户已登录且有店铺，分享店铺页面
		if (this.userId) {
                   return this.buildAsyncShopSharePayload({
                           path: appendRefCode(`/subpages/user/user?userId=${this.userId}`)
                   });
		}

		// 否则分享首页
           return this.buildAsyncShopSharePayload({
                   path: appendRefCode("/pages/index/index")
           });
	},
	provide() {
		return {
			root: this,
			getShopStatsForPoster: () => ({
				newCount: (this.headerOptions[2] && typeof this.headerOptions[2].count === 'number') ? this.headerOptions[2].count : 0,
				hotCount: this.shopVisitCount || 0
			})
		};
	},
};
</script>

<style scoped lang="scss">
.underline {
	position: relative;
	width: 100%;
	height: 2px;
	background-color: #3779f4;
	transform: scaleX(0);
	transform-origin: center;
	transition: transform 0.3s;
	margin-top: 10rpx;
}

.priceSelect {
	background-color: #8fb5ff;
	border: 1rpx solid #2e66d0;
	font-size: 18rpx;
	color: #fff;
	width: 80rpx;
	text-align: center;
	// padding: 5rpx;
	border-radius: 20rpx;
	margin: 20rpx 20rpx 0 0;
}

.priceSelectNnoe {
	background-color: #fff;
	font-size: 18rpx;
	border: 1rpx solid #eaeaea;
	color: #000;
	width: 80rpx;
	text-align: center;
	padding: 5rpx;
	border-radius: 30rpx;
	margin: 20rpx 20rpx 0 0;
}

.content-info {
	display: -webkit-box;
	-webkit-box-orient: vertical;
	overflow: hidden;
	word-break: break-all;
}

.content-info.collapsed {
	-webkit-line-clamp: 1;
	/* 限制为1行 */
	text-overflow: ellipsis;
}

.expand-btn {
	color: #576b95;
	margin-left: 4px;
	position: absolute;
	right: 0;
	bottom: 0;
	background-color: #fff;
	padding-left: 4px;
}

page {
	height: 100%;
}

.u-page {
	display: flex;
	flex-direction: column;
	height: 100vh;
	overflow: hidden;
	padding-bottom: 0 !important;
}

.page-spacer {
	padding: 2rpx 0;
	background-color: #fff;

}

.page-container {
	display: flex;
	flex-direction: column;
	flex: 1;
	min-height: 0;
	// padding: 80rpx 0 0;
	padding: var(--status-bar-height) 0 0;
	box-sizing: border-box;
	background-color: #fff;
}
/* #ifdef MP-WEIXIN */
.page-container {
	padding: 80rpx 0 0;
}
/* #endif */
/* #ifdef APP-PLUS */
.page-container {
	margin-top: -121rpx;
	height: calc(100vh - var(--window-bottom) + 121rpx);
	padding-bottom: 0;
	box-sizing: border-box;
}
/* #endif */

.home-hero {
	padding: 10rpx 30rpx 30rpx;
	transform: translateZ(0); // 防止 iOS Safari 长距滚动后回到顶部时 GPU 瓦片延迟导致白块
	// background: linear-gradient(180deg, rgba(255, 255, 255, 0.98), rgba(248, 251, 255, 0.94));
}
/* #ifdef APP-PLUS */
.home-hero {
	padding-top: 46rpx;
}
/* #endif */

.home-toolbar {
	display: flex;
	align-items: center;
	position: relative;
	margin-top: 5rpx;
}

.home-search {
	display: flex;
	align-items: center;
	gap: 12rpx;
	/* 还原 cc3a7784 之前的口径：搜索框回到 572rpx，右侧「信箱 + 分享」跟随其后，不右推。 */
	width: 572rpx;
	height: 56rpx;
	padding: 0 20rpx;
	border: 2rpx solid rgba(53, 118, 245, 0.75);
	border-radius: 100vh;
	background: rgba(255, 255, 255, 0.92);
	box-shadow: inset 0 0 0 1rpx rgba(53, 118, 245, 0.04);
}

.home-search-input {
	flex: 1;
	font-size: 26rpx;
	min-width: 0;
	border: none;
	outline: none;
	background: transparent;
}

.home-search-input--placeholder {
	color: #8a8a8a;
	overflow: hidden;
	white-space: nowrap;
	text-overflow: ellipsis;
}

.toolbar-icon {
	flex-shrink: 0;
}

/* 搜图图标的热区：与搜索条同高（56rpx），只放大可点范围，不改图标视觉尺寸。
   图五加固：56rpx≈28px 仍低于 44px 触控下限，这里用 padding 把真实热区撑到 88rpx，
   再用负 margin 抵消回来，布局高度仍是 56rpx、搜索条高度不变。 */
.toolbar-hit {
	display: flex;
	align-items: center;
	justify-content: center;
	flex-shrink: 0;
	position: relative;
	z-index: 2;
	height: 56rpx;
	padding: 16rpx 0;
	margin-top: -16rpx;
	margin-bottom: -16rpx;
	/* 热区宽度必须按「内容区」算：见下面两个修饰类的负 margin 抵消 */
	box-sizing: content-box;
}

/* P0 回归还原（甲方：搜图图标被挪了位置）：
   2f9ad0b7 把图标的占位宽度从「图标原始宽度」改成了热区盒子的固定宽度
   （相册 88→100rpx、相机 30→64rpx）。这两个盒子是 .home-search 里的 flex 项，
   而中间输入框是 flex:1，于是两个图标在搜索条里被整体挤左：
   相机图标左移 17rpx、相册图标左移 40rpx，输入框同时变窄 46rpx。
   现在把「布局宽度」还原成图标原始宽度，热区尺寸靠 padding + 等量负 margin 保住：
   - 相册：88rpx + 左右各 6rpx  → 热区 100rpx，布局仍占 88rpx
   - 相机：30rpx + 左右各 16rpx → 热区 62rpx，布局仍占 30rpx
     （原为左右各 29rpx；2026-11-02「图」入口下线后收到 16rpx，详见 .toolbar-hit--camera 注释）
   图标视觉尺寸、位置、搜索条高度与输入框宽度全部回到 2f9ad0b7 之前。 */
.toolbar-hit--wide {
	width: 88rpx;
	padding-left: 6rpx;
	padding-right: 6rpx;
	margin-left: -6rpx;
	margin-right: -6rpx;
}

.toolbar-hit--camera {
	width: 30rpx;
	/* 相机图标视觉 30rpx 宽，左右各借 16rpx → 热区 62rpx 宽，布局宽度仍是 30rpx。
	   2026-11-02：此前为了保证右侧「图」按钮的热区不压上来，借位一度是 29rpx；
	   现在「图」入口已整体下线，保留 16rpx 即可（热区 62rpx 仍高于 44rpx 触控下限），
	   图标位置与搜索条高度都不变。
	   左侧与相册图标的热区有重叠，但两者绑的是同一个 handleImageSearch，行为一致。 */
	padding-left: 16rpx;
	padding-right: 16rpx;
	margin-left: -16rpx;
	margin-right: -16rpx;
}

.toolbar-icon--clear {
	width: 28rpx;
	height: 28rpx;
}

.toolbar-icon--wide {
	width: 88rpx;
	height: 26rpx;
}

.toolbar-icon--camera {
	width: 30rpx;
	height: 30rpx;
}

.toolbar-mailbox {
	position: relative;
	margin-left: 12rpx;
}

.toolbar-mailbox-icon {
	margin: 0 20rpx;
}

.toolbar-badge {
	position: absolute;
	top: -8rpx;
	right: 12rpx;
	min-width: 20rpx;
	padding: 5rpx;
	border-radius: 30rpx;
	font-size: 12rpx;
	text-align: center;
	color: #fff;
	background-color: #eb6067;
}

.toolbar-share {
	display: flex;
	align-items: center;
	padding-bottom: 4rpx;
}

.profile-row {
	display: flex;
	align-items: center;
	justify-content: space-between;
	margin-top: 30rpx;
	gap: 20rpx;
}

.profile-info {
	display: flex;
	align-items: center;
	min-width: 0;
	flex: 1;
}

.profile-avatar {
	width: 120rpx;
	height: 120rpx;
	border-radius: 50%;
	box-shadow: 0 12rpx 24rpx rgba(34, 85, 170, 0.14);
}

.profile-meta {
	min-width: 0;
	margin-left: 30rpx;
}

.profile-name-row {
	display: flex;
	align-items: center;
	gap: 8rpx;
}

.profile-name {
	font-size: 36rpx;
	color: #3576f5;
}

.profile-memo {
	display: -webkit-box;
	margin-top: 10rpx;
	font-size: 24rpx;
	color: #8b8e94;
	-webkit-box-orient: vertical;
	-webkit-line-clamp: 2;
	overflow: hidden;
	text-overflow: ellipsis;
	word-break: break-all;
}

.profile-actions {
	display: flex;
	align-items: center;
	flex-shrink: 0;
}

.publish-action {
	display: flex;
	align-items: center;
	justify-content: center;
	width: 52rpx;
	height: 52rpx;
	margin-right: 15rpx;
	border-radius: 30rpx;
	background: linear-gradient(135deg, #0cbfff, #42d3ff);
	box-shadow: 0 12rpx 20rpx rgba(12, 191, 255, 0.22);
}

.publish-action-icon {
	width: 36rpx;
	height: 36rpx;
}

.bill-action {
	display: flex;
	align-items: center;
	justify-content: center;
	margin-right: 12rpx;
	padding: 0 18rpx;
	height: 52rpx;
	font-size: 18rpx;
	color: #fff;
	border-radius: 100vh;
	background: linear-gradient(135deg, #3576f5, #5b93ff);
	box-shadow: 0 12rpx 22rpx rgba(53, 118, 245, 0.22);
	white-space: nowrap;
}

.album-action {
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 6rpx;
	width: 131rpx;
	height: 52rpx;
	font-size: 18rpx;
	color: #fff;
	border-radius: 100vh;
	background: linear-gradient(135deg, #2a2f3a, #434958);
	box-shadow: 0 12rpx 22rpx rgba(48, 47, 53, 0.18);
}

.stats-row {
	display: flex;
	gap: 30rpx;
	margin-top: 30rpx;
}

.stats-card {
	position: relative;
	flex: 1;
	height: 163rpx;
	border-radius: 18rpx;
	overflow: hidden;
}

.stats-icon {
	position: absolute;
	top: 15rpx;
	right: 17rpx;
	width: 47rpx;
	height: 47rpx;
}

.stats-value {
	position: absolute;
	left: 20rpx;
	bottom: 50rpx;
	color: #fff;
	font-size: 40rpx;
	font-weight: bold;
	white-space: nowrap;
}

.stats-unit {
	margin-left: 8rpx;
	font-size: 17rpx;
}

.stats-title {
	position: absolute;
	left: 20rpx;
	bottom: 20rpx;
	font-size: 21rpx;
	color: #fff;
}

.header {
	display: flex;
	justify-content: space-between;
	align-items: center;
	padding: 0 30rpx;
	height: 88rpx;
	background-color: rgba(255, 255, 255, 0.98);
	border-bottom: 1px solid #eee;
	flex-shrink: 0;
}

.title {
	font-size: 16px;
	font-weight: 600;
	color: #333;
}

.publish-icon {
	width: 48rpx;
	height: 48rpx;
}

.dynamic-container {
	margin-top: 20rpx;
	background: #fff;
	// border: 1rpx solid rgba(53, 118, 245, 0.08);
	// border-radius: 28rpx;
	// box-shadow: 0 20rpx 48rpx rgba(34, 85, 170, 0.08);
	// overflow: hidden;
}

.dynamic-card {
	padding: 0 30rpx;
	background-color: transparent;
	border: none;
	border-radius: 0;
	box-shadow: none;
}

.dynamic-tabs {
	display: flex;
	gap: 20rpx;
	padding: 20rpx 0 16rpx;
	color: #a7a7a7;
}

.dynamic-tab {
	position: relative;
	padding: 0 10rpx 10rpx;
	border-radius: 5rpx;
	color: #a7a7a7;
}

.dynamic-tab--active {
	color: #3779f4;
	font-weight: 600;
}

.dynamic-tab-label {
	display: flex;
	align-items: center;
}

.tab-arrow {
	display: flex;
	flex-direction: column;
	align-items: center;
	margin-left: 4rpx;
}

.dynamic-login-card {
	margin-top: 0;
	padding: 36rpx 0 50rpx;
	background: transparent;
	border: none;
	border-radius: 0;
	box-shadow: none;
}

.login-prompt {
	display: flex;
	justify-content: center;
}

.login-pending {
	display: flex;
	flex-direction: column;
	align-items: center;
	gap: 20rpx;
	padding: 40rpx 0;
}

.login-pending-text {
	font-size: 26rpx;
	color: #a7a7a7;
}

.loading-text {
	font-size: 24rpx;
	font-weight: 600;
	color: #a7a7a7;
	margin-bottom: 16rpx;
	text-align: center;
}

/* ========== 联系弹窗 — 选项列表 ========== */
.contact-action-sheet {
	background: #ffffff;
}

.contact-action-item {
	height: 100rpx;
	line-height: 100rpx;
	text-align: center;
	font-size: 30rpx;
	color: #333333;
	border-bottom: 1rpx solid #f0f0f0;
}

.contact-action-divider {
	height: 12rpx;
	background: #f5f5f5;
}

.contact-action-cancel {
	color: #666666;
	border-bottom: none;
}

.contact-bottom-pad {
	// height: 100rpx;
}

/* ========== 联系信息弹窗 ========== */
.contact-info-sheet {
	background: #fff;
	padding: 20rpx 0 0 0;
}

.contact-qrcode {
	padding: 20rpx 30rpx;
	display: flex;
	flex-direction: column;
	align-items: center;
}

.contact-qrcode-img {
	width: 420rpx;
	height: 420rpx;
	background: #f6f6f6;
	border-radius: 20rpx;
}

.contact-qrcode-tip {
	margin-top: 16rpx;
	color: #888;
	font-size: 24rpx;
}

.contact-row {
	display: flex;
	align-items: center;
	padding: 24rpx 30rpx;
	border-top: 1rpx solid #f0f0f0;
	gap: 18rpx;
}

.contact-label {
	width: 110rpx;
	color: #666;
	font-size: 26rpx;
}

.contact-value {
	flex: 1;
	min-width: 0;
	color: #333;
	font-size: 28rpx;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}

.contact-action {
	color: #2d8cf0;
	font-size: 26rpx;
	padding: 10rpx 14rpx;
	border-radius: 12rpx;
	border: 1rpx solid #2d8cf0;
}

.contact-action.primary {
	background: #2d8cf0;
	color: #fff;
	border-color: #2d8cf0;
}

.contact-loading {
	width: 100%;
	text-align: center;
	color: #999;
	font-size: 26rpx;
}

.contact-cancel {
	height: 100rpx;
	line-height: 100rpx;
	background: #fff;
	text-align: center;
	color: #666;
	font-size: 30rpx;
	border-top: 12rpx solid #f5f5f5;
}

/* 需求9（口径纠正）：搜图没结果/失败时留在首页的提示条。
   配色沿用商品列表 .image-search-notice 的既有视觉（同一底色/圆角/字号），不引入第三套配色。 */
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

.marketing-copy-landing{min-height:100vh;background:#fff;color:#d83232;font-size:26rpx;text-align:center;padding-top:40rpx;box-sizing:border-box;}
</style>
