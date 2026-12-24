<template>
	<!-- :style="{ paddingTop: statusBarHeight + 'px' }" -->
	<view class="app-shell app-shell--tab app-primary-page" @tap="closeSearchDropdown">
			<!-- 沉浸式高级头部 -->
			<view class="header-section" @tap.stop style="position: relative; z-index: 100;">
			<view class="header-sticky-wrapper app-card" :class="{ 'header-no-shadow': searchFlag }">
				<!-- <view class="header-bg-glass"></view> -->
				<!-- <view :style="{ height: statusBarHeight + 'px' }"></view> -->

				<view class="header-main-content">
					<view class="title-section" :style="{ paddingTop: statusBarHeight + 'px', height: navBarHeight + 'px' }">
						<view class="title-left">
							<u-icon name="chat" size="45" top="4" color="#000" bold></u-icon>
							<text class="premium-title">信箱</text>

						</view>
						<!-- <view class="title-right"> -->
							<!-- 预留操作位，如"全部已读" -->
							<!-- <u-icon v-if="stats.unreadCount > 0" name="checkmark-circle" size="38" color="#999" -->
								<!-- @click="markAllAsReadConfirm"></u-icon> -->
						<!-- </view> -->
					</view>

					<view class="search-section">
						<view class="premium-search-box">
							<u-icon style="padding-top: 10rpx;" name="search" size="30" color="#94a3b8"></u-icon>
							<input class="premium-search-input" placeholder="搜索聊天记录..." @focus="searchFocus"
								@confirm="toSearch" v-model="searchValue"
								placeholder-style="color:#94a3b8;font-size:26rpx;" confirm-type="search" />
							<u-icon v-if="searchValue" style="padding-top: 10rpx;" name="close-circle-fill" size="34" color="#cbd5e1"
								@click="clearSearch"></u-icon>
						</view>
					</view>
				</view>
			</view>

			<!-- 搜索历史下拉弹窗 -->
			<view class="search-dropdown" v-if="searchFlag" @tap.stop>
				<view class="search-history-header">
					<text>历史搜索</text>
					<u-icon name="trash" size="40" @click="clearHistory"></u-icon>
				</view>
				<view class="search-history-list" v-if="mailBoxSearchHistory.length > 0">
					<text v-for="(item, index) in mailBoxSearchHistory" :key="index" class="search-history-item"
						@click="searchHistoryItem(item)">{{ item }}</text>
				</view>
				<view class="empty-history" v-else>暂无历史记录</view>
				<view class="divider-line"></view>
				<view v-if="searching" class="empty-result">搜索中...</view>
				<view v-else-if="isSearchD && searchResultList.length > 0">
					<view class="search-result-list">
						<view v-for="(item, index) in searchResultList" :key="index" class="search-result-item"
							@click="onSearchResultTap(item)">
							<image class="search-result-avatar" :src="getSearchResultAvatar(item)" mode="aspectFill" />
							<view class="search-result-main">
								<view class="search-result-head">
									<text class="search-result-title">{{ getSearchResultTitle(item) }}</text>
									<text class="search-result-time">{{ formatDate(item.createTime) }}</text>
								</view>
								<text class="search-result-desc">{{ getSearchResultDesc(item) }}</text>
							</view>
						</view>
					</view>
				</view>
				<view v-else-if="isSearchD" class="empty-result">暂无相关信息</view>
			</view>
		</view>

		<scroll-view scroll-y class="mailbox-scroll app-tab-scroll" @scrolltolower="loadMore"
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
		<view class="mailbox-page app-page-content" @tap="closeSearchDropdown">
			<!-- 内容区域 -->
			<view class="content-container" :style="{ opacity: searchFlag ? 0.4 : 1, minHeight: searchFlag ? '100vh' : 'auto' }">

				<!-- 分类消息 -->
				<view class="category-list app-card">
					<view class="category-item" @click="toOfficialNotice">
						<image class="category-icon blue-bg"
							src="https://img.icons8.com/color/48/000000/verified-badge.png" mode="aspectFit" />
						<text class="category-title">官方通知</text>
						<view class="category-count">{{ stats.announcementUnreadCount || 0 }}</view>
						<view v-if="stats.announcementUnreadCount > 0" class="category-dot" />
					</view>
					<!-- <view class="category-item" @click="toPushDynamic">
						<image class="category-icon orange-bg"
							src="https://img.icons8.com/color/48/000000/star--v1.png" mode="aspectFit" />
						<view class="category-content">
							<text class="category-title">推送动态</text>
							<view class="category-other">{{ systemNotificationContent }}</view>
						</view>
						<view class="category-count">{{ stats.systemUnreadCount || 0 }}</view>
						<view v-if="stats.systemUnreadCount > 0" class="category-dot" />
					</view> -->
					<view class="category-item" @click="toTransactionNoticePage">
						<image class="category-icon red-bg" src="https://img.icons8.com/color/48/000000/delivery.png"
							mode="aspectFit" />
						<text class="category-title">交易通知</text>
						<view class="category-count">{{ stats.orderUnreadCount || 0 }}</view>
						<view v-if="stats.orderUnreadCount > 0" class="category-dot" />
					</view>
					<!-- <view class="category-item" @click="toChatList">
						<image class="category-icon green-bg"
							src="https://img.icons8.com/color/48/000000/paper-plane.png" />
						<text class="category-title">聊天消息</text>
						<view class="category-count">{{ stats.chatUnreadCount || 0 }}</view>
						<view v-if="stats.chatUnreadCount > 0" class="category-dot" />
					</view> -->
				</view>

				<!-- 消息列表 -->
				<view class="unlogin-container" style="margin-top: 50rpx;" v-if="!isLoggedIn && !miniProgramAuthPending">
					<view class="login-prompt">
						<button class="app-primary-action" @click="showLoginGuide = true">
							<text>去登录</text>
						</button>
					</view>
				</view>

				<view class="msg-list app-card" v-else-if="!miniProgramAuthPending">
					<uni-swipe-action>
						<uni-swipe-action-item v-for="(item, index) in msgList" :key="index"
							:right-options="swipeOptions" @click="handleSwipeClick($event, item)">
							<view class="msg-item" @click="toMessageDetail(item)">
								<view class="msg-avatar-wrap">
									<image class="msg-avatar" :src="getAvatar(item)" mode="aspectFill" />
								</view>
								<view class="msg-content">
									<view class="msg-title">{{ item.otherUserNickname || '未知用户' }}</view>
									<view class="msg-desc">{{ formatContent(item.lastMessageContent, item.lastMessageRecalled) }}</view>
								</view>
								<view class="msg-meta">
									<text class="msg-date">{{ formatDate(item.lastMsgTime) }}</text>
									<view v-if="item.myUnreadCount > 0" class="msg-badge">{{ item.myUnreadCount }}
									</view>
								</view>
							</view>
						</uni-swipe-action-item>
					</uni-swipe-action>
				</view>

				<!-- 加载更多 -->
				<view v-if="loading" class="loading-wrapper">
					<text class="loading-text">加载中...</text>
				</view>
<!-- 				<view v-if="noMore" class="no-more-wrapper">
					<text class="no-more-text">没有更多数据了</text>
				</view> -->

				<!-- 底部安全区域 -->
				<view class="safe-area"></view>
			</view>

			<LoginGuide :visible="showLoginGuide" :title="loginGuideTitle" :description="loginGuideDesc" :showClose="false"
			:showJiguangLogin="true" @close="showLoginGuide = false" @login-success="handleLoginSuccess" />
	</view>
	</scroll-view>
		<AppTabBar active-path="pages/mailbox/mailbox" />
	</view>
</template>

<script>
// #ifdef MP-WEIXIN
import { createMiniProgramSessionMixin } from '@/mixins/miniProgramSessionMixin.js';
const miniProgramSessionMixin = createMiniProgramSessionMixin(function () { this.audience = null; this.restoreMailboxCache(); this.refreshData(); this.startListening(); }, function () {
      this.stopListening(); this.msgList = [];
      this.stats = { totalCount:0, unreadCount:0, systemUnreadCount:0, orderUnreadCount:0, chatUnreadCount:0, announcementUnreadCount:0 };
    });
// #endif
import LoginGuide from "@/components/LoginGuide/LoginGuide.vue";
import { readMineNavbar } from '@/utils/mineNavbar.js';
import {
	uploadUrl
} from '@/utils/BaseUrl';
import {
	getWebSocketService
} from '@/utils/websocket.js';
import { imageUtil } from '@/utils/imageUtil.js';
// 信箱未读数量展示  tabBar 未读角标同步
import { setMailboxUnreadBadge } from '@/utils/tabBar.js';
// 商品卡片消息（messageType=5）的 content 解析：列表预览要显示「[商品] 名称」而不是一坨 JSON
import { parseProductCardContent, productCardListText } from '@/utils/chatProductCard.js';

/*
 * 【秒加载优化】信箱会话列表 + 未读数本地缓存。
 * 与好友页 (pages/friend/friend.vue) 的 FRIEND_PAGE_CACHE_* 同一套模式：
 * onShow 先用 storage 缓存瞬间渲染列表（TTL 内有效），再静默请求后端覆盖，避免白屏等待接口。
 */
const MAILBOX_PAGE_CACHE_PREFIX = 'mailbox_page_cache_';
const MAILBOX_PAGE_CACHE_TTL = 5 * 60 * 1000;
/*
 * 【2026-10-21 新增】公告未读进度线工具。
 * 背景：官方通知的数据源已从 inbox_item 改为管理端公告 admin_article（公开接口 /public/announcements），
 * 原角标 announcementUnreadCount 读的是 inbox_item 的未读消息，与新列表不是同一份数据，
 * 会出现“列表里没有新公告、红点却有数字”。这里改为用本地进度线向后端要公告未读数。
 */
import { getAnnouncementSeenTime } from '@/utils/announcementSeen.js';

/* 搜索结果里信箱条目的分类头像：/inbox/list 只返回 id/itemType/relatedId，拿不到用户信息，按 itemType 给图标 */
const SEARCH_RESULT_TYPE_ICONS = {
	1: 'https://img.icons8.com/color/48/000000/star--v1.png',
	2: 'https://img.icons8.com/color/48/000000/star--v1.png',
	3: 'https://img.icons8.com/color/48/000000/paper-plane.png',
	4: 'https://img.icons8.com/color/48/000000/verified-badge.png'
};

export default {
    // #ifdef MP-WEIXIN
    mixins: [miniProgramSessionMixin],
    // #endif
	components: {
		LoginGuide,
	},
	data() {
		return {
			uploadUrl: uploadUrl,
			isLoggedIn: false,
			miniProgramAuthPending: false,
				showLoginGuide: false,  // 确保这个存在且默认值为false
			loginGuideTitle: "请先登录",
			loginGuideDesc: "登录后即可查看完整内容和好友动态",
			searchValue: "",
			isSearchD: false,
			searchResultList: [],
			searching: false, // 信箱搜索无响应: 搜索请求在途标记，用于区分「搜索中」和「无结果」
			searchFlag: false,
			...readMineNavbar(),
			mailBoxSearchHistory: [],
			msgList: [],
			stats: {
				totalCount: 0,
				unreadCount: 0,
				systemUnreadCount: 0,
				orderUnreadCount: 0,
				chatUnreadCount: 0,
				announcementUnreadCount: 0
			},
			loading: false,
			noMore: false,
			// 需求 50.1-4（缺口2）：当前身份对应的「公告对象」（1=买家公告，2=卖家公告）。
			// 【2026-10-21】解析失败时不再为 null（null 会让后端不按身份过滤），改为默认买家，
			// 具体见 resolveAudience 的注释。
			audience: 1,
			pageParams: {
				page: 1,
				size: 10,
				total: 0
			},
			systemNotificationContent: "暂无系统通知",
			swipeOptions: [{
				text: "标记已读",
				style: {
					backgroundColor: "#007aff",
				},
			}],
		};
	},
	onLoad() {
		this.calculateNavBarHeight();
		this.mailBoxSearchHistory = uni.getStorageSync("mailBoxSearchHistory") || [];
	},
	onShow() {
        // #ifdef MP-WEIXIN
        this.calculateNavBarHeight();
        try { uni.showTabBar({ animation: false }); } catch (e) {}
        return this.prepareMiniProgramSession();
        // #endif
		this.calculateNavBarHeight();
		try { uni.showTabBar({ animation: false }); } catch (e) { }
		this.checkLoginStatus();
		// 需求 50.1-4（缺口2）：每次进入页面重新解析买家/卖家身份，
		// 保证「切换买家/切换卖家」后官方公告未读数立即按新身份统计。
		// 【2026-10-21】置为 null 表示“重新解析”，resolveAudience 内部会兜底到本地身份/买家，
		// 不再出现“解析不到就不过滤”的情况。
		this.audience = null;

		if (this.isLoggedIn) {
			// 【秒加载优化】先恢复本地缓存瞬时渲染，再静默刷新最新数据
			this.restoreMailboxCache();
			this.refreshData();
			this.startListening();
		} else {
			this.msgList = [];
			this.stats = {
				totalCount: 0,
				unreadCount: 0,
				systemUnreadCount: 0,
				orderUnreadCount: 0,
				chatUnreadCount: 0,
				announcementUnreadCount: 0
			};
		}
	},
	onHide() {
		this.stopListening();
	},
	onPullDownRefresh() {
		this.checkLoginStatus();
		if (this.isLoggedIn) {
			this.refreshData();
		} else {
			uni.stopPullDownRefresh();
		}
	},
	methods: {
		checkLoginStatus() {
			const token = uni.getStorageSync('token');
			const userInfo = uni.getStorageSync('userInfo');

			console.log('[好友页面] 检查登录状态 - token:', token ? '存在' : '不存在', 'userInfo:', userInfo ? '存在' : '不存在');

			// 判断是否登录：只要有token就认为已登录
			if (token) {
				console.log('[好友页面] 已登录');
				this.isLoggedIn = true;
				this.showLoginGuide = false;
			} else {
				console.log('[好友页面] 未登录');
				this.isLoggedIn = false;
				this.showLoginGuide = false; // 不自动弹出，需要点击按钮
			}
		},

		handleLoginSuccess() {
                // #ifdef MP-WEIXIN
                return this.completeMiniProgramLogin();
                // #endif
			console.log('[信箱页面] 登录成功，刷新页面数据');
			// 登录成功后隐藏弹窗
			this.showLoginGuide = false;
			// 更新登录状态
			this.checkLoginStatus();
			if (this.isLoggedIn) this.refreshData();
		},
		// 需求 50.1-4（缺口2）：解析当前身份对应的「公告对象」（1=买家公告，2=卖家公告）。
		//
		// 【2026-10-21】原实现只读 /user/view-mode，失败返回 null；调用方拿到 null 就不传 audience，
		// 后端因此“不过滤”，导致买家/卖家公告混看、角标按全量计算。
		// 【2026-10-26 重写】甲方实测「切到卖家后官方通知仍显示买家公告」，根因是本地身份与服务端
		// sys_user_pref.view_mode 不同步（切换的 POST 失败被静默吞掉，而 /public/announcements
		// 对已登录用户只认服务端 view_mode）。现在统一交给 store 的 ensureSellerStatusConsistent：
		// 服务端为权威 → 两端不一致时按本地意图补推一次（自愈）→ 补推失败则把本地回滚成服务端值，
		// 保证「界面身份 = 列表/角标的过滤口径」；未登录或接口异常时退回本地身份，最后兜底买家。
		//
		// @returns {Promise<Number>} 1=买家公告，2=卖家公告
		async resolveAudience() {
			if (this.audience) return this.audience;
			try {
				const store = this.$store;
				if (store && typeof store.dispatch === 'function') {
					const isSeller = await store.dispatch('ensureSellerStatusConsistent');
					this.audience = isSeller ? 2 : 1;
					return this.audience;
				}
			} catch (e) {
				console.warn('[信箱] 解析买卖家身份失败，改用本地身份兜底:', e);
			}
			// 本地兜底：store.state.isSeller 由「我的 → 切换买家/切换卖家」维护
			try {
				const store = this.$store;
				if (store && store.state && typeof store.state.isSeller === 'boolean') {
					this.audience = store.state.isSeller ? 2 : 1;
					return this.audience;
				}
			} catch (e) {
				/* store 不可用时走默认值 */
			}
			// 默认买家：宁可少给，也不能把卖家公告的未读数算给买家
			this.audience = 1;
			return this.audience;
		},

		// 【秒加载优化】按用户维度生成缓存 key，退出登录后不会串数据
		getMailboxCacheKey() {
			const userInfo = uni.getStorageSync('userInfo') || {};
			return `${MAILBOX_PAGE_CACHE_PREFIX}${userInfo.userId || 'guest'}`;
		},

		// 【秒加载优化】onShow 时先恢复缓存：列表 + 未读数瞬时上屏，随后 refreshData 静默覆盖
		restoreMailboxCache() {
			try {
				const cacheRaw = uni.getStorageSync(this.getMailboxCacheKey());
				if (!cacheRaw) return false;
				const cache = typeof cacheRaw === 'string' ? JSON.parse(cacheRaw) : cacheRaw;
				if (!cache || !cache.timestamp || Date.now() - cache.timestamp > MAILBOX_PAGE_CACHE_TTL) {
					return false;
				}
				const cachedList = Array.isArray(cache.msgList) ? cache.msgList : [];
				if (this.msgList.length === 0 && cachedList.length > 0) {
					this.msgList = cachedList;
				}
				// 未读数缓存只在上次保存之后没有新变化时才有意义，直接恢复即可（后台刷新会校正）
				if (cache.stats && typeof cache.stats === 'object') {
					this.stats = Object.assign({}, this.stats, cache.stats);
					setMailboxUnreadBadge(this.stats.unreadCount);
				}
				return true;
			} catch (error) {
				console.error('[信箱] 恢复缓存失败', error);
				return false;
			}
		},

		// 【秒加载优化】数据加载成功后写缓存，供下次 onShow 秒开
		saveMailboxCache() {
			if (!this.msgList.length) return;
			try {
				uni.setStorageSync(this.getMailboxCacheKey(), {
					timestamp: Date.now(),
					msgList: this.msgList,
					stats: this.stats
				});
			} catch (error) {
				console.error('[信箱] 写入缓存失败', error);
			}
		},

		// 加载信箱统计信息
		async loadInboxStats() {
			try {
				/*
				 * 【2026-10-21 修改】官方通知角标改为读新接口。
				 * 原逻辑：/inbox/stats?audience=xx 的 announcementUnreadCount，统计 inbox_item 中
				 * item_type=4 的未读消息；而官方通知列表已改为展示管理端公告（admin_article），
				 * 两者数据源不同，会出现“列表没有新公告，角标却有数字”或反之。
				 * 现逻辑：/public/announcements/unread-count?audience=&lastSeenTime=，
				 * 后端只数比本地进度线更新的公告；进度线由官方通知页在成功加载第一页后写入。
				 * 其它分类（系统/订单/聊天）未读数仍走 /inbox/stats，口径不变。
				 */
				const audience = await this.resolveAudience();
				const seenTime = getAnnouncementSeenTime(audience);
				const announcementParams = { audience };
				if (seenTime) {
					announcementParams.lastSeenTime = seenTime;
				}
				// 【合并说明 2026-10-22】两侧都在改「加载信箱统计」这同一段，必须真正融合而不是二选一：
				//   · ours（genter/1.0.0）：公告未读数改读 /public/announcements/unread-count，
				//     与官方通知列表（admin_article）同一数据源，解决“列表没有新公告、红点却有数字”；
				//   · theirs（master）：拿 /inbox/stats 的 unreadCount 同步 tabBar 角标。
				// 合并后：两个接口并行请求，/inbox/stats 负责系统/订单/聊天等分类的角标基数与
				// tabBar 角标，公告未读数再用新接口的结果单独覆盖 announcementUnreadCount。
				// 注意：theirs 原来引用了一个 params 变量（本侧已不存在），这里改用 audience，
				// 与新接口参数保持同一身份口径，避免遗留未定义变量。
				const [inboxRes, announcementRes] = await Promise.all([
					this.$get('/inbox/stats', { audience }, {
						showLoading: false
					}),
					this.$get('/public/announcements/unread-count', announcementParams, {
						showLoading: false,
						showError: false
					})
				]);

				if (inboxRes && inboxRes.code === 200 && inboxRes.data) {
					this.stats = inboxRes.data;
					// 信箱未读数量展示: 同步 tabBar 角标，让首页/好友页也能看到信箱未读数
					setMailboxUnreadBadge(inboxRes.data.unreadCount);
				}
				// 公告未读数单独覆盖；接口失败时保留 /inbox/stats 的旧值，避免红点闪成 0
				if (announcementRes && announcementRes.code === 200 && announcementRes.data) {
					const count = Number(announcementRes.data.count) || 0;
					this.stats = Object.assign({}, this.stats, {
						announcementUnreadCount: count
					});
				}
				this.saveMailboxCache();
			} catch (error) {
				console.error('获取信箱统计信息失败:', error);
			}
		},

		// 加载会话列表
		async loadSessionList(options = {}) {
			if (this.loading) return;

			this.loading = true;
			try {
				const showLoading = options.showLoading !== undefined ? options.showLoading : !this.msgList.length;
				const res = await this.$get('/chat/session/list', {}, {
					showLoading: showLoading
				});

				if (res && res.code === 200) {
					this.msgList = res.data || [];
					this.noMore = true; // 会话列表暂不支持分页
					this.saveMailboxCache();
				}
			} catch (error) {
				console.error('获取会话列表失败:', error);
			} finally {
				this.loading = false;
				uni.stopPullDownRefresh();
			}
		},

		// 开启 WebSocket 监听
		startListening() {
			const websocketService = getWebSocketService();
			if (!websocketService) return;

			// 监听新消息
			websocketService.subscribe('/queue/messages', this.handleNewMessage);
			// 监听未读数更新
			websocketService.subscribe('/queue/unread', this.handleUnreadUpdate);
		},

		// 停止 WebSocket 监听
		stopListening() {
			const websocketService = getWebSocketService();
			if (!websocketService) return;

			websocketService.unsubscribe('/queue/messages', this.handleNewMessage);
			websocketService.unsubscribe('/queue/unread', this.handleUnreadUpdate);
		},

		// 处理新消息
		handleNewMessage(message) {
			console.log('[信箱] 收到新消息:', message);
			// 简单处理：收到新消息直接刷新列表，静默刷新
			this.loadSessionList({ showLoading: false });
			this.loadInboxStats();
		},

		// 处理未读数更新
		handleUnreadUpdate(message) {
			console.log('[信箱] 收到未读数更新:', message);
			// 刷新列表以更新未读数
			this.loadSessionList({ showLoading: false });
			this.loadInboxStats();
		},

		// 刷新数据
		refreshData() {
			if (!this.isLoggedIn) return;
			this.pageParams.page = 1;
			this.noMore = false;
			this.loadInboxStats();
			this.loadSessionList();
		},

		// 加载更多
		loadMore() {
			// 会话列表暂无分页，暂不处理
		},

		// 标记消息已读
		async markAsRead(item) {
			try {
				const res = await this.$post('/chat/message/read', {
					sessionId: item.sessionId
				}, {
					showLoading: true
				});

				if (res && (res.code === 200 || res.success)) {
					uni.showToast({
						title: '已标记已读',
						icon: 'success'
					});

					// 更新本地数据
					const index = this.msgList.findIndex(i => i.sessionId === item.sessionId);
					if (index !== -1) {
						this.msgList[index].myUnreadCount = 0;
					}

					// 重新加载统计信息
					this.loadInboxStats();
				}
			} catch (error) {
				console.error('标记已读失败:', error);
				// 即使失败，如果后端实际上成功了(void返回可能没code)，也更新前端
				// 这里假设失败就是真失败
			}
		},

		// 删除消息
		async deleteItems(ids) {
			// 暂不支持删除会话
		},

		// 处理滑动操作
		handleSwipeClick(e, item) {
			if (e.index === 0) {
				// 标记已读操作
				this.markAsRead(item);
			}
		},

		// 格式化内容
		formatContent(content, recalled) {
			// 消息撤回：会话预览显示「消息已撤回」，不能把兜底内容或空串直接丢给用户
			if (recalled === 1 || recalled === true || recalled === '1') return '消息已撤回';
			if (!content) return '';
			// 商品卡片消息：content 是商品信息 JSON，预览只显示文案，不能把 JSON 原样丢给用户
			const card = parseProductCardContent(content);
			if (card) return productCardListText(card);
			return content.length > 30 ? content.substring(0, 30) + '...' : content;
		},

		// 格式化日期
		formatDate(dateStr) {
			if (!dateStr) return '';

			let date;
			// 兼容 iOS 格式转换 (yyyy-MM-dd -> yyyy/MM/dd)
			if (typeof dateStr === 'string') {
				date = new Date(dateStr.replace(/-/g, '/'));
			} else {
				date = new Date(dateStr);
			}

			if (isNaN(date.getTime())) return '';

			const now = new Date();
			const isToday = date.getDate() === now.getDate() &&
				date.getMonth() === now.getMonth() &&
				date.getFullYear() === now.getFullYear();

			if (isToday) {
				// 今天显示时分 HH:mm
				const hours = date.getHours().toString().padStart(2, '0');
				const minutes = date.getMinutes().toString().padStart(2, '0');
				return `${hours}:${minutes}`;
			}

			const yesterday = new Date(now);
			yesterday.setDate(yesterday.getDate() - 1);
			const isYesterday = date.getDate() === yesterday.getDate() &&
				date.getMonth() === yesterday.getMonth() &&
				date.getFullYear() === yesterday.getFullYear();

			if (isYesterday) {
				return '昨天';
			}

			// 其他时间显示 MM月dd日
			const month = date.getMonth() + 1;
			const day = date.getDate();
			return `${month}月${day}日`;
		},

		// 获取头像
		getAvatar(item) {
			return imageUtil.getUserAvatar(item, 'https://img.icons8.com/color/48/000000/administrator-male.png');
		},

		// 获取角标文本
		getBadgeText(item) {
			return item.myUnreadCount > 99 ? '99+' : item.myUnreadCount;
		},

		clearSearch() {
			this.searchValue = "";
			this.isSearchD = false;
			this.searching = false; // 信箱搜索无响应: 清空时同步复位搜索中标记
			this.searchResultList = [];
			this.searchFlag = false;
		},

		clearHistory() {
			uni.showModal({
				title: "提示",
				content: "确定要清空搜索历史吗？",
				success: (res) => {
					if (res.confirm) {
						this.mailBoxSearchHistory = [];
						uni.setStorageSync("mailBoxSearchHistory", []);
					}
				},
			});
		},

		searchHistoryItem(item) {
			this.searchValue = item;
			this.toSearch();
		},

		async toSearch() {
			const keyword = String(this.searchValue || "").trim();
			if (!keyword) {
				uni.showToast({ title: "请输入搜索关键词", icon: "none" });
				return;
			}
			// 信箱搜索无响应: 搜索结果面板只受 searchFlag 控制，
			// 而 searchFlag 只在 input @focus 时置 true。点历史记录、或键盘收起后再次回车时
			this.searchFlag = true;
			this.isSearchD = true;
			this.searching = true;
			this.searchResultList = [];
			try {
				const params = {
					// 后端 InboxQueryDTO 的搜索参数名是 keyword（搜标题或内容）；
					keyword: keyword,
					page: 1,
					size: 20
				};

				// 这里不能用全局 loading：原生遮罩会盖住整个下拉面板，用户看不到面板内的
				const res = await this.$get('/inbox/list', params, {
					showLoading: false,
					showError: false
				});

				const data = (res && res.code === 200) ? (res.data || {}) : {};
				const inboxHits = (data.items || data.list || []).map((item) => ({
					...item,
					// 标记来源，点击时按 inbox 类型路由（聊天消息/公告/动态）
					__hitType: 'inbox'
				}));
				const userHits = (this.msgList || []).filter((item) => {
					const name = String(item.otherUserNickname || '');
					const last = String(item.lastMessageContent || '');
					return name.indexOf(keyword) !== -1 || last.indexOf(keyword) !== -1;
				}).map((item) => ({
					...item,
					__hitType: 'chat',
					title: item.otherUserNickname || '会话',
					createTime: item.lastMsgTime
				}));

				const merged = [];
				const seen = {};
				userHits.concat(inboxHits).forEach((row) => {
					const key = `${row.__hitType}-${row.id || row.title || ''}`;
					if (seen[key]) return;
					seen[key] = true;
					merged.push(row);
				});
				this.searchResultList = merged;

				let mailBoxSearchHistory = this.mailBoxSearchHistory;
				const index = mailBoxSearchHistory.indexOf(keyword);
				if (index > -1) {
					mailBoxSearchHistory.splice(index, 1);
				}

				mailBoxSearchHistory.unshift(keyword);
				if (mailBoxSearchHistory.length > 10) {
					mailBoxSearchHistory.pop();
				}

				this.mailBoxSearchHistory = mailBoxSearchHistory;
				uni.setStorageSync("mailBoxSearchHistory", mailBoxSearchHistory);
			} catch (error) {
				console.error('搜索失败:', error);
				// 信箱搜索无响应: 请求失败也要有提示，否则同样是「点了没反应」
				uni.showToast({ title: '搜索失败，请稍后重试', icon: 'none' });
			} finally {
				this.searching = false;
			}
		},

		/**
		 * <p>之前所有结果都直接调 toMessageDetail，但 /inbox/list 返回的是信箱条目
		 * （只有 id/itemType/relatedId，没有 sessionId/otherUserId），跳过去 sessionId 是 undefined，
		 * messageDetail 直接提示「参数错误」再返回上一页 —— 用户感受就是「点搜索结果没反应」。
		 * 这里按来源分流：会话命中走聊天页，信箱命中按 itemType 走对应分类页。</p>
		 */
		onSearchResultTap(item) {
			if (!item) return;
			if (item.__hitType === 'chat' && item.sessionId) {
				this.searchFlag = false;
				this.toMessageDetail(item);
				return;
			}
			const itemType = Number(item.itemType);
			// itemType: 3=聊天会话，4=官方公告，1/2=推送动态
			if (itemType === 3 && item.relatedId) {
				this.searchFlag = false;
				uni.navigateTo({
					url: `/subpages/mailbox/messageDetail?sessionId=${item.relatedId}&title=${encodeURIComponent(item.title || '聊天')}`,
				});
				return;
			}
			if (itemType === 4) {
				this.searchFlag = false;
				uni.navigateTo({ url: "/subpages/mailbox/officialNotice?type=4" });
				return;
			}
			if (itemType === 1 || itemType === 2) {
				this.searchFlag = false;
				uni.navigateTo({ url: "/subpages/mailbox/pushDynamic?type=1" });
				return;
			}
			uni.showToast({ title: '该消息请在对应分类中查看', icon: 'none' });
		},

		/**
		 * 搜索结果头像。
		 * 直接复用会话列表的 getAvatar；信箱命中（/inbox/list）只有 id/itemType/relatedId，
		 * 拿不到用户信息，按条目类型给分类图标，避免全部挤成同一个默认头像、也便于区分来源
		 */
		getSearchResultAvatar(item) {
			if (item && item.__hitType === 'chat') return this.getAvatar(item);
			// 兜底交给 getAvatar：imageUtil.getUserAvatar 内部已处理空对象并返回默认头像
			return SEARCH_RESULT_TYPE_ICONS[Number(item && item.itemType)] || this.getAvatar();
		},

		/** 搜索结果标题：会话命中显示对方昵称，信箱命中显示条目标题 */
		getSearchResultTitle(item) {
			if (!item) return '';
			if (item.__hitType === 'chat') return item.otherUserNickname || '未知用户';
			return item.title || '消息';
		},

		/** 搜索结果副标题：会话命中显示最后一条消息，信箱命中显示命中内容摘要 */
		getSearchResultDesc(item) {
			if (!item) return '';
			if (item.__hitType === 'chat') {
				return this.formatContent(item.lastMessageContent, item.lastMessageRecalled);
			}
			return this.formatContent(item.content || item.summary || '', item.isRecalled);
		},

		searchFocus() {
			this.searchFlag = true;
		},

		// 点击搜索下拉外的遮罩区域，关闭下拉
		closeSearchDropdown() {
			this.searchFlag = false;
			this.isSearchD = false;
		},

		toPushDynamic() {
			if (!this.isLoggedIn) {
				this.showLoginGuide = true;
				return;
			}

			uni.navigateTo({
				url: "/subpages/mailbox/pushDynamic?type=1",
			});
		},
		toOfficialNotice() {
			uni.navigateTo({
				url: "/subpages/mailbox/officialNotice?type=4",
			});
		},

		toChatList() {
			uni.navigateTo({
				url: "/subpages/mailbox/chatList?type=3",
			});
		},

		toMessageDetail(item) {
			// 信箱搜索无响应: 没有 sessionId 的条目跳聊天页必然「参数错误」，
			// 这里前置拦截并提示，避免跳过去再弹错返回（用户看到的就是「点了没反应」）。
			if (!item || !item.sessionId) {
				uni.showToast({ title: '该消息无法打开会话', icon: 'none' });
				return;
			}
			// 如果有未读，先标记已读（也可以进入详情页后自动标记，这里保留预标记）
			if (item.myUnreadCount > 0) {
				this.markAsRead(item);
			}

			// toUserId 可能是 undefined（/inbox/list 命中的条目、以及老缓存数据都没有 otherUserId）。
			// 直接拼进 URL 会变成字面量 "undefined"，messageDetail 里 parseInt 得到 NaN，
			// 之后的「是否缺少接收方」「发送消息」判断都会跟着错。这里只在拿到有效 ID 时才带该参数，
			// 缺失时交给 messageDetail 用 sessionId 反解（parseToUserIdFromSession）。
			const query = [
				`sessionId=${item.sessionId}`,
				`title=${encodeURIComponent(item.otherUserNickname || '聊天')}`
			];
			const toUserId = Number(item.otherUserId || item.toUserId || 0);
			if (toUserId > 0) query.push(`toUserId=${toUserId}`);
			uni.navigateTo({
				url: `/subpages/mailbox/messageDetail?${query.join('&')}`,
			});
		},

		calculateNavBarHeight() {
			Object.assign(this, readMineNavbar());
		},

		toTransactionNoticePage() {
			uni.navigateTo({
				url: "/subpages/shop/TransactionNotice/TransactionNotice?type=2",
			});
		},

		markAllAsReadConfirm() {
			uni.showModal({
				title: '提示',
				content: '是否将所有消息标记为已读？',
				success: async (res) => {
					if (res.confirm) {
						try {
							// 后端不存在 POST /chat/message/read-all（ChatHttpController 无该路由，
							// 线上 spec / jar 常量均无此路径）。等价能力是按会话清零自己一侧的未读：
							// POST /chat/message/read，body = ReadDTO{sessionId(@NotBlank), lastReadMessageId?}
							// （ChatHttpController:292-312；ChatServiceImpl.read 只用 sessionId 把 unread_a/b 置 0）。
							// 注意：/chat/message/batch-read 需要的是【消息ID列表 serverMsgIds】，
							// 本页 msgList 来自 GET /chat/session/list，拿不到消息ID，因此不能用它。
							// 写法与 subpages/mailbox/chatList.vue:307-309 的批量已读保持一致。
							const targets = (this.msgList || [])
								.filter(item => item && item.sessionId && item.myUnreadCount > 0);

							if (!targets.length) {
								uni.showToast({ title: '没有未读消息', icon: 'none' });
								return;
							}

							for (const item of targets) {
								await this.$post('/chat/message/read', { sessionId: item.sessionId });
							}

							uni.showToast({ title: '已全部标记已读', icon: 'success' });
							this.refreshData();
						} catch (e) {
							console.error('一键已读失败:', e);
							uni.showToast({ title: '操作失败', icon: 'none' });
						}
					}
				}
			});
		}
	},
};
</script>

<style lang="scss" scoped>
.mailbox-page {
	display: flex;
	flex-direction: column;
	min-height: 100vh;
	margin: 0;
	padding: 0;
	background-color: transparent;
}

.header-section {
	flex-shrink: 0;
	margin: 0;
	padding: 0;
	background-color: #ffffff;
	top: 0;
}

.header-sticky-wrapper {
	position: sticky;
	top: 0;
	width: 100%;
	// border-radius: 28rpx;
	background-color: #ffffff;
	padding-bottom: 16rpx;
	margin: 0;
	// box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.02);
	box-shadow: 0 10rpx 0 rgba(220, 220, 220, 0.1);
}

.header-no-shadow {
	box-shadow: none;
}

.header-bg-glass {
	position: absolute;
	top: 0;
	left: 0;
	right: 0;
	bottom: 0;
	background: rgba(255, 255, 255, 0.96);
	// border: 10rpx solid var(--app-border);
	backdrop-filter: blur(20rpx);
	-webkit-backdrop-filter: blur(20rpx);
	z-index: -1;
}

.header-main-content {
	padding: 0 20rpx;
	/* #ifdef APP-PLUS */
	padding-top: 7rpx;
	/* #endif */
}

.title-section {
	box-sizing: border-box;
	/* #ifdef APP-PLUS */
	height: auto !important;
	/* #endif */
	display: flex;
	align-items: center;
	justify-content: space-between;
}

.title-left {
	display: flex;
	align-items: center;
	margin-left: 10rpx;
	// padding-top: 0rpx;
	// margin-top: 0rpx;
	// top: 0;
}

.title-right{
	display: flex;
	align-items: center;
	margin-right: 180rpx;
}

.premium-title {
	font-size: 41rpx;

	font-weight: bold;
	color: #1a1a1a;
	letter-spacing: -0.5rpx;
}

.unread-badge-pulse {
	background: #f43f5e;
	color: #ffffff;
	font-size: 20rpx;
	font-weight: 700;
	padding: 2rpx 12rpx;
	border-radius: 100rpx;
	min-width: 32rpx;
	text-align: center;
	box-shadow: 0 0 12rpx rgba(244, 63, 94, 0.4);
	animation: badge-pulse 2s infinite;
}

@keyframes badge-pulse {
	0% {
		transform: scale(1);
		box-shadow: 0 0 0 0 rgba(244, 63, 94, 0.4);
	}

	70% {
		transform: scale(1.05);
		box-shadow: 0 0 0 10rpx rgba(244, 63, 94, 0);
	}

	100% {
		transform: scale(1);
		box-shadow: 0 0 0 0 rgba(244, 63, 94, 0);
	}
}

.search-section {
	display: flex;
	align-items: center;
	margin-top: 15rpx;
	padding: 20rpx 0rpx 0;
	gap: 20rpx;
}

.premium-search-box {
	flex: 1;
	height: 65rpx;
	background-color: #ffffff;  /* 白色背景 */
	border: 2rpx solid rgba(53, 118, 245, 0.75);  /* 边框 */
	border-radius: 40rpx;
	padding: 16rpx 24rpx;
	display: flex;
	align-items: center;
	padding: 0 20rpx 10rpx;
	transition: all 0.2s ease;

	&:focus-within {
		background: #ffffff;
		border-color: #3b82f6;
		box-shadow: 0 0 0 2rpx rgba(59, 130, 246, 0.1);
	}
}

.premium-search-input {
	flex: 1;
	margin: 0 16rpx;
	padding-top: 10rpx;
	font-size: 28rpx;
	color: #334155;
}

.search-cancel-btn {
	font-size: 28rpx;
	color: #64748b;
	font-weight: 500;
	padding: 10rpx 0;
}

.divider {
	width: 100%;
	height: 5rpx;
	background-color: #f5f5f5;
}

.blue-bg {
	background: linear-gradient(135deg, #e3f8ff 0%, #b3e5fc 100%);
}

.orange-bg {
	background: linear-gradient(135deg, #fdf1e4 0%, #ffe0b2 100%);
}

.red-bg {
	background: linear-gradient(135deg, #fbe7e1 0%, #ffcdd2 100%);
}

.green-bg {
	background: linear-gradient(135deg, #e1fbe6 0%, #c8e6c9 100%);
}

.empty-history {
	text-align: center;
	color: #999;
	font-size: 28rpx;
	padding: 30rpx 0;
}

.divider-line {
	width: 100%;
	height: 2rpx;
	background-color: #f5f5f5;
	margin: 20rpx 0;
}

.empty-result {
	text-align: center;
	color: #999;
	font-size: 28rpx;
	padding: 30rpx 0;
}

/* 分类消息 */
.category-list {
	background-color: #ffffff;
	// backdrop-filter: blur(20rpx);
	// border-radius: 28rpx;
	overflow: hidden;
	margin: 10rpx 0 6rpx;
	// box-shadow: 0 4rpx 1rpx rgba(0, 0, 0, 0.05);
	// border: 1rpx solid var(--app-border);
	// border: 10rpx solid black;
	box-shadow: 0 4rpx 1rpx rgba(244, 244, 244, 0.0);
}

.category-item {
	display: flex;
	align-items: center;
	padding: 24rpx 24rpx;
	border-bottom: 1rpx solid #f0f0f0;
	position: relative;
	transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1);
	&:active {
		background-color: rgba(53, 118, 245, 0.04);
		transform: scale(0.985);
	}

	&:last-child {
		border-bottom: none;
	}
}

.category-icon {
	width: 42rpx;
	height: 42rpx;
	margin-right: 16rpx;
	padding: 10rpx;
	border-radius: 12rpx;
	border: none;
	outline: none;
	box-sizing: border-box;
	flex-shrink: 0;
	// box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
}

.category-content {
	flex: 1;
}

.category-title {
	flex: 1;
	font-size: 24rpx;
	// font-weight: 600;
	// color: var(--app-text);
	color: #333;
}

.category-other {
	margin-top: 10rpx;
	font-size: 20rpx;
	color: #999;
}

.category-count {
	color: #888;
	font-size: 28rpx;
	margin-left: 16rpx;
	font-family: 'DIN Alternate', sans-serif;
}

.category-dot {
	width: 16rpx;
	height: 16rpx;
	background: #ff3b30;
	border-radius: 50%;
	position: absolute;
	left: 53rpx;
	top: 20rpx;
	border: 4rpx solid #fff;
	box-shadow: 0 0 10rpx rgba(255, 59, 48, 0.4);
	animation: dot-pulse 2s infinite;
}

@keyframes dot-pulse {
	0% {
		transform: scale(1);
		opacity: 1;
	}

	50% {
		transform: scale(1.2);
		opacity: 0.8;
	}

	100% {
		transform: scale(1);
		opacity: 1;
	}
}

/* 消息列表 - 与分类列表间距一致 */
.msg-list {
	background: #f8f9fa;
	box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
	overflow: hidden;
	margin: 0 0 24rpx 0;
	border-radius: 12rpx;
}

.unlogin-container {
	padding: 0 20rpx;
}

.login-prompt {
	display: flex;
	justify-content: center;
}

.msg-item {
	display: flex;
	align-items: center;
	padding: 13rpx 18rpx 20rpx;
	// margin: 0%;
	// border-bottom: 1rpx solid #f0f0f0;
	background-color: #fff;

	&:last-child {
		border-bottom: none;
	}
}

.msg-avatar-wrap {
	width: 70rpx;
	height: 70rpx;
	border-radius: 50%;
	margin-right: 16rpx;
	margin-left: 0;
	flex-shrink: 0;
	overflow: hidden;
	display: flex;
	align-items: center;
	justify-content: center;
	background-color: #f0f0f0;
}

.msg-avatar {
	width: 100%;
	height: 100%;
	border-radius: 50%;
	display: block;
}

.msg-content {
	flex: 1;
	min-width: 0;
}

.msg-title {
	font-size: 28rpx;
	font-weight: bold;
	color: #222;
	white-space: nowrap;
	overflow: hidden;
	text-overflow: ellipsis;
}

.msg-desc {
	font-size: 24rpx;
	color: #888;
	margin-top: 8rpx;
	white-space: nowrap;
	overflow: hidden;
	text-overflow: ellipsis;
	width: 90%;
}

.msg-meta {
	display: flex;
	flex-direction: column;
	align-items: flex-end;
	margin-left: 20rpx;
	flex-shrink: 0;
}

.msg-date {
	color: #bbb;
	font-size: 24rpx;
	margin-bottom: 12rpx;
	white-space: nowrap;
}

.msg-badge {
	background: #ff3b30;
	color: #fff;
	border-radius: 24rpx;
	padding: 2rpx 12rpx;
	font-size: 20rpx;
	min-width: 32rpx;
	text-align: center;
}

/* 加载更多 */
.loading-wrapper,
.no-more-wrapper {
	padding: 30rpx 0;
	text-align: center;
}

.loading-text,
.no-more-text {
	font-size: 24rpx;
	color: var(--app-text-muted);
	opacity: 0.6;
	letter-spacing: 2rpx;
}

/* 搜索历史下拉弹窗 */
.search-dropdown {
	position: absolute;
	top: 100%;
	left: 0;
	right: 0;
	background: #fff;
	border-radius: 0 0 20rpx 20rpx;
	padding: 20rpx;
	// box-shadow: 0 8rpx 20rpx rgba(0, 0, 0, 0.08);
	z-index: 999;
	max-height: 500rpx;
	overflow-y: auto;
}

.search-history-header {
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 20rpx 0;
	font-size: 28rpx;
	font-weight: bold;
}

.search-history-list {
	display: flex;
	flex-wrap: wrap;
}

.search-history-item {
	padding: 10rpx 20rpx;
	background-color: #f5f5f5;
	border-radius: 30rpx;
	margin: 10rpx 10rpx 10rpx 0;
	font-size: 24rpx;
	color: #666;
}

.search-result-list {
	margin-top: 20rpx;
}

.search-result-item {
	padding: 20rpx 0;
	border-bottom: 1rpx solid #f0f0f0;
	display: flex;
	align-items: center;
}

.search-result-avatar {
	width: 72rpx;
	height: 72rpx;
	border-radius: 50%;
	margin-right: 20rpx;
	flex-shrink: 0;
	background-color: #f2f4f7;
}

.search-result-main {
	flex: 1;
	/* 不加 min-width: 0，内部文字的省略号在 flex 子项里不会生效 */
	min-width: 0;
	display: flex;
	flex-direction: column;
}

.search-result-head {
	display: flex;
	align-items: center;
	justify-content: space-between;
}

.search-result-title {
	font-size: 28rpx;
	color: #333;
	font-weight: 500;
	flex: 1;
	min-width: 0;
	margin-right: 20rpx;
	white-space: nowrap;
	overflow: hidden;
	text-overflow: ellipsis;
}

.search-result-time {
	font-size: 24rpx;
	color: #999;
	flex-shrink: 0;
}

.search-result-desc {
	margin-top: 6rpx;
	font-size: 24rpx;
	color: #94a3b8;
	white-space: nowrap;
	overflow: hidden;
	text-overflow: ellipsis;
}

/* 底部安全区域 */
.safe-area {
	height: env(safe-area-inset-bottom);
	height: constant(safe-area-inset-bottom);
}
</style>
