<template>
	<view class="app-shell app-shell--tab app-primary-page">
		<!-- 顶部导航区 -->
		<view class="header-section">
			<view class="header-sticky-wrapper app-card">
				<view class="header-main-content">
					<view class="title-section" :style="{paddingTop: statusBarHeight + 'px', height: navBarHeight + 'px'}">
						<view class="title-left">
							<u-icon name="man-add" size="45" top="4" color="#000" bold></u-icon>
							<text class="premium-title">好友</text>
						</view>
					</view>

					<!-- 搜索框 -->
					<view class="search-section">
						<view class="premium-search-box">
							<u-icon name="search" size="30" color="#94a3b8" class="search-icon"></u-icon>
							<input
								type="text"
								placeholder="搜索好友"
								class="premium-search-input"
								v-model="searchText"
								@confirm="handleSearch"
								@input="handleInput"
								confirm-type="search"
								placeholder-style="color:#94a3b8;font-size:26rpx;"
							/>
							<u-icon
								@click="clearSearch"
								name="close-circle-fill"
								size="34"
								color="#cbd5e1"
								class="clear-icon"
								v-show="searchText.trim().length > 0"
							></u-icon>
							<view class="search-action" @tap="handleSearch">搜索</view>
						</view>
					</view>
				</view>
			</view>
		</view>

		<scroll-view scroll-y class="friend-page app-page-content app-tab-scroll"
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
		<view class="content-container">
		<!-- 功能菜单 -->
		<view class="menu-section category-list app-card">
			<view class="menu-item" v-for="(item, index) in menuItems" :key="index" @click="to_url(item.to_url)">
				<view class="menu-icon category-icon" :style="{ backgroundColor: item.bgColor }">
					<u-icon :name="item.iconName" :color="item.iconColor" size="34"></u-icon>
				</view>
				<text class="menu-text category-title">{{ item.text }}</text>
				<text class="menu-count category-count" v-if="item.count">{{ item.count}}个</text>
			</view>
		</view>

		<!-- 好友列表 -->
		<!-- 未登录状态显示登录按钮 -->
				<view class="unlogin-container" style="margin-top: 50rpx;" v-if="!isLoggedIn && !miniProgramAuthPending">
					<view class="login-prompt">
						<button class="app-primary-action" @click="showLoginGuide = true">
						  <text>去登录</text>
						</button>
					</view>
				</view>

				<!-- 已登录状态显示好友列表 -->
				<view v-else-if="!miniProgramAuthPending">
					<view v-if="followLoading && followingList.length === 0" class="friend-loading">
						<u-loading mode="circle" size="40" color="#3475f5"></u-loading>
						<text class="friend-loading-text">加载中...</text>
					</view>
					<!-- 好友列表 -->
					<view class="no-friend-list" style="text-align: center; padding-top: 100rpx; color: #999"
						v-else-if="followingList.length === 0">
						暂无关注的好友
					</view>
					<view v-else class="friend-list app-page-content">
						<view class="friend-list-card app-card">
							<view v-for="(item, index) in followingList" :key="item.id" class="friend-list-row">
								<view class="friend-item-wrapper">
									<view class="friend-info" @click="goToUser(item)">
										<view class="friend-avatar-wrap">
											<image :src="getFriendAvatar(item)" mode="aspectFill" lazy-load webp class="friend-avatar" />
											<view class="friend-online-dot" :class="item.isOnline ? 'online' : 'offline'"></view>
											<image v-if="item.isVip" class="friend-vip-mark"
												:src="item.vipIconUrl || '/static/mine/vip-icon.png'" mode="aspectFit" />
										</view>
										<view class="friend-detail">
											<view class="name-wrapper">
												<text class="friend-name">{{ item.nickname}}</text>
											</view>
											<text class="friend-signature">个性签名: {{ item.memo || "暂无签名" }}</text>
										</view>
									</view>
									<!-- <view class="action-btn" :class="{ unfollow: item.isFollowing }" @click.stop="toggleFollow(item)">
								{{ item.isFollowing ? "取消关注" : "关注" }}
							</view> -->
								</view>
								<scroll-view scroll-x class="goods-scroll goods-container" :show-scrollbar="false">
									<image v-for="(img, imgIndex) in item.goodsImages" :key="imgIndex" class="goods-image" :src="img"
										mode="aspectFill" lazy-load webp />
								</scroll-view>
							</view>
						</view>
					</view>
				</view>
			</view>
	</scroll-view>
		<LoginGuide
			:visible="showLoginGuide"
			:title="loginGuideTitle"
			:description="loginGuideDesc"
			:showClose="false"
			:showJiguangLogin="true"
			@close="showLoginGuide = false"
			@login-success="handleLoginSuccess"
		/>
		<AppTabBar active-path="pages/friend/friend" />
	</view>
</template>

<script>
// #ifdef MP-WEIXIN
import { createMiniProgramSessionMixin } from '@/mixins/miniProgramSessionMixin.js';
const miniProgramSessionMixin = createMiniProgramSessionMixin(function () { this.restoreFollowCache(); this.loadFollowData(); }, function () {
      this.followingList = []; this.menuItems.forEach(item => { item.count = 0; }); this.followLoading = false;
    });
// #endif
	import LoginGuide from "@/components/LoginGuide/LoginGuide.vue";
	import { readMineNavbar } from '@/utils/mineNavbar.js';
	// 其他页面
	import {
		getWebSocketService
	} from '@/utils/websocket.js';
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import { imageUtil } from '@/utils/imageUtil.js';
	import { friendUserId, mergeFriendOnlineFlags } from '@/utils/onlineStatus.js';

	const FRIEND_PAGE_CACHE_PREFIX = 'friend_page_cache_';
	// 【秒加载优化】TTL 从 60s 提升到 5min：过期前 onShow 直接用缓存秒开，之后由 loadFollowData 静默刷新校正
	const FRIEND_PAGE_CACHE_TTL = 5 * 60 * 1000;

	export default {
    // #ifdef MP-WEIXIN
    mixins: [miniProgramSessionMixin],
    // #endif
		components: {
			LoginGuide,
		},
		data() {
			return {
				isLoggedIn: false,
				miniProgramAuthPending: false,
				showLoginGuide: false,  // 确保这个存在且默认值为false
			    loginGuideTitle: "请先登录",
			    loginGuideDesc: "登录后即可查看完整内容和好友动态",
				uploadsrc: uploadUrl,
				fansCount: 0, // 粉丝数量
				followingCount: 0, // 关注数量
				followingList: [], // 关注列表（已按在线状态排序）
				...readMineNavbar(),
				capsuleHeight: 0,
				searchText: "",
				isRefreshing: false,
				followLoading: true,
				followCountLoading: false,
				menuItems: [{
						iconName: "man-add",
						iconColor: "#ff825c",
						bgColor: "#fdf1e4",
						text: "我的客户/粉丝",
						to_url: "/subpages/friend/myCustomerOrFans",
						count: 0, // 初始化为0
					},
					{
						iconName: "plus-people-fill",
						iconColor: "#5df231",
						bgColor: "#fdf1e4",
						text: "供应商",
						to_url: "/subpages/supplier/supplier",
						count: 0, // 初始化为0
					},
					{
						iconName: "heart-fill",
						iconColor: "#f26666",
						bgColor: "#fde8e8",
						text: "我关注的好友",
						count: 0, // 初始化为0
					},
				],
				friendList: [],
				myFans: {},
				// 添加WebSocket相关数据
				followStatusHandler: null,
				onlineStatusHandler: null,
				friendIndexMap: {}, // 好友索引映射
			};
		},
		mounted() {
			this.calculateNavBarHeight();
			const websocketService = getWebSocketService();

			// 订阅消息
			websocketService.subscribe('/topic/chat', this.handleChatMessage);

			// 监听连接事件
			uni.$on('websocket:connected', this.handleConnected);
			this.onlineStatusHandler = (data) => {
				if (!data) return;
				const userId = String(data.userId || '');
				const isOnline = !!data.online;
				const index = this.friendIndexMap[userId];
				if (index === undefined || !this.followingList[index]) return;
				this.$set(this.followingList[index], 'isOnline', isOnline);
				this.$set(this.followingList[index], 'onlineStatus', isOnline ? 1 : 0);
				this.sortFollowingList();
			};
			uni.$on('user-status-change', this.onlineStatusHandler);
		},
		onShow() {
            // #ifdef MP-WEIXIN
            this.calculateNavBarHeight();
            try { uni.showTabBar({ animation: false }); } catch (e) {}
            return this.prepareMiniProgramSession();
            // #endif
			this.calculateNavBarHeight();
			try { uni.showTabBar({ animation: false }); } catch(e) {}
			// 先检查登录状态，再决定是否拉取数据，避免首次进入空态闪烁
			this.checkLoginStatus();

			if (this.isLoggedIn) {
				this.restoreFollowCache();
				this.loadFollowData();
			} else {
				this.followingList = [];
				this.menuItems[0].count = 0;
				this.menuItems[1].count = 0;
				this.menuItems[2].count = 0;
				this.followLoading = false;
			}
		},
		beforeDestroy() {
			const websocketService = getWebSocketService();
			websocketService.unsubscribe('/topic/chat', this.handleChatMessage);
			uni.$off('websocket:connected', this.handleConnected);
			if (this.onlineStatusHandler) {
				uni.$off('user-status-change', this.onlineStatusHandler);
			}
		},
		methods: {
			getFriendAvatar(item) {
				return imageUtil.getUserAvatar(item, '/static/tabbar/user.png');
			},
			// 下拉刷新入口
			async refreshData() {
				await this.loadFollowData();
			},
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

			// 登录成功处理
			handleLoginSuccess() {
                // #ifdef MP-WEIXIN
                return this.completeMiniProgramLogin();
                // #endif
				console.log('[好友页面] 登录成功');
				// 登录成功后隐藏弹窗
				this.showLoginGuide = false;
				// 更新登录状态
				this.isLoggedIn = true;
				// 加载数据
				this.loadFollowData();
			},

			handleChatMessage(message) {
				console.log('收到聊天消息:', message);
			},

			handleConnected() {
				console.log('WebSocket已连接');
			},
			getFriendCacheKey() {
				const userInfo = uni.getStorageSync('userInfo') || {};
				return `${FRIEND_PAGE_CACHE_PREFIX}${userInfo.userId || 'guest'}`;
			},
			restoreFollowCache() {
				if (this.searchText.trim()) return false;
				try {
					const cacheRaw = uni.getStorageSync(this.getFriendCacheKey());
					if (!cacheRaw) return false;
					const cache = typeof cacheRaw === 'string' ? JSON.parse(cacheRaw) : cacheRaw;
					if (!cache || !cache.timestamp || Date.now() - cache.timestamp > FRIEND_PAGE_CACHE_TTL) {
						return false;
					}
					// 只恢复列表，不恢复数量，完全避免数量跳变
					this.followingList = Array.isArray(cache.followingList) ? cache.followingList : [];
					this.followingCount = this.followingList.length;
					if (cache.followerCount != null) this.menuItems[0].count = cache.followerCount;
					if (cache.followingCount != null) this.menuItems[2].count = cache.followingCount;
					this.buildFriendIndexMap();
					this.updateOnlineStatus();
					this.followLoading = false;
					return true;
				} catch (error) {
					console.error('[好友页面] 恢复缓存失败', error);
					return false;
				}
			},
			saveFollowCache() {
				if (this.searchText.trim()) return;
				try {
					uni.setStorageSync(this.getFriendCacheKey(), {
						timestamp: Date.now(),
						followerCount: this.menuItems[0].count || 0,
						followingCount: this.followingCount || 0,
						followingList: this.followingList || []
					});
				} catch (error) {
					console.error('[好友页面] 写入缓存失败', error);
				}
			},
			buildFriendIndexMap() {
				this.friendIndexMap = {};
				this.followingList.forEach((friend, index) => {
					const sid = friendUserId(friend);
					if (sid) this.friendIndexMap[sid] = index;
					if (friend && friend.id != null) this.friendIndexMap[String(friend.id)] = index;
				});
			},
			// // 初始化WebSocket监听
			// initWebSocketListeners() {
			// 	// 关注状态变化监听
			// 	this.followStatusHandler = (data) => {
			// 		if (data.type === 'follow') {
			// 			// 有人关注我，粉丝数量+1
			// 			this.fansCount += 1;
			// 			this.menuItems[0].count = this.fansCount;
			// 		} else if (data.type === 'unfollow') {
			// 			// 有人取消关注，粉丝数量-1
			// 			this.fansCount = Math.max(0, this.fansCount - 1);
			// 			this.menuItems[0].count = this.fansCount;
			// 		}
			// 	};

			// 	// 用户在线状态变化监听
			// 	this.onlineStatusHandler = (data) => {
			// 		const userId = data.userId;
			// 		const isOnline = data.online;

			// 		// 更新关注列表中的在线状态
			// 		const index = this.friendIndexMap[userId];
			// 		if (index !== undefined) {
			// 			this.$set(this.followingList[index], 'isOnline', isOnline);
			// 			this.$set(this.followingList[index], 'onlineStatus', isOnline ? 1 : 0);
			// 			this.$set(this.followingList[index], 'lastActiveTime', data.timestamp);

			// 			// 重新排序：在线用户在前
			// 			this.sortFollowingList();
			// 		}
			// 	};

			// 	// 注册事件监听
			// 	uni.$on('follow-status-change', this.followStatusHandler);
			// 	uni.$on('user-status-change', this.onlineStatusHandler);
			// },

			// // 移除WebSocket监听
			// removeWebSocketListeners() {
			// 	if (this.followStatusHandler) {
			// 		uni.$off('follow-status-change', this.followStatusHandler);
			// 	}
			// 	if (this.onlineStatusHandler) {
			// 		uni.$off('user-status-change', this.onlineStatusHandler);
			// 	}
			// },

			// 加载关注数据
			async loadFollowData() {
				if (!this.isLoggedIn) return;
				if (this.followingList.length === 0) {
					this.followLoading = true;
				}
				this.followCountLoading = true;

				const countPromise = this.$get("/user/follow/count", {}, {
					showLoading: false,
				});
				const followingPromise = this.$get("/user/follow/following", {
					searchWords: this.searchText.trim()
				}, {
					showLoading: false,
				});
				const supplierPromise = this.$get("/customer/tag/suppliers/count", {
					searchWords: this.searchText.trim()
				}, {
					showLoading: false,
				});

				try {
					// 同时等待两个请求完成
					const [followingRes, fansRes,supplierRes] = await Promise.all([followingPromise, countPromise,supplierPromise]);

					// 先处理关注列表
					if (followingRes.code === 200) {
						this.followingList = followingRes.data.list || [];
						this.followingCount = this.followingList.length;
						this.buildFriendIndexMap();
						this.updateOnlineStatus();
					}

					// 先处理供应商数量
					if (supplierRes.code === 200) {
						this.menuItems[1].count = supplierRes.data;
					}

					// 再统一处理数量显示，只在数量变化时才更新，避免闪烁
					if (fansRes.code === 200) {
						this.fansCount = fansRes.data;
						const newFollowerCount = this.fansCount.followerCount;
						const newFollowingCount = this.searchText.trim()
							? this.followingCount
							: (this.fansCount.followingCount || this.followingCount);

						// 只有数量确实不同时才更新，避免闪烁
						if (this.menuItems[0].count !== newFollowerCount) {
							this.menuItems[0].count = newFollowerCount;
						}
						if (this.menuItems[2].count !== newFollowingCount) {
							this.menuItems[2].count = newFollowingCount;
						}
					}

					this.saveFollowCache();
				} catch (error) {
					console.error('加载关注数据失败', error);
				} finally {
					this.followLoading = false;
					this.followCountLoading = false;
				}
			},

			// 更新在线状态并排序
			updateOnlineStatus() {
				mergeFriendOnlineFlags(this.followingList, (friend, key, value) => {
					this.$set(friend, key, value);
				});
				this.sortFollowingList();
			},

			// 排序关注列表：在线用户在前
			sortFollowingList() {
				this.followingList.sort((a, b) => {
					// 在线状态优先
					if (a.isOnline && !b.isOnline) return -1;
					if (!a.isOnline && b.isOnline) return 1;

					// 其次按名称排序
					const an = (a && (a.nickname || a.name || a.nickName)) || '';
					const bn = (b && (b.nickname || b.name || b.nickName)) || '';
					return String(an).localeCompare(String(bn));
				});
			},

			// 搜索相关方法
			handleSearch() {
				if (this.searchText.trim()) {
					this.loadFollowData();
					// this.$get("/comm/follow", {
					// 	blurry: this.searchText.trim(),
					// }).then((res) => {
					// 	if (res.content) {
					// 		res.content.forEach((item) => {
					// 			item.isFollowing = true;
					// 		});
					// 		this.friendList = res.content;
					// 	}
					// });
				}
			},

			handleInput() {
				if (!this.searchText.trim()) {
					// this.loadDefaultList();
					this.loadFollowData();
				}
			},

			clearSearch() {
				this.searchText = "";
				// this.loadDefaultList();
				this.loadFollowData();
			},

			loadDefaultList() {
				this.$get("/api/comm/follow", {
					page: 1,
					size: 10,
					userId: uni.getStorageSync("userInfo").userId,
				}).then((data) => {
					data.content.forEach((item) => {
						item.isFollowing = true;
					});
					this.friendList = data.content;
				});
			},

			goToUser(item) {
				console.log(item);
				uni.navigateTo({
					url: `/subpages/user/user?userId=${item.id}`,
				});
			},
			to_url(url) {
				if (url) {
					uni.navigateTo({
						url: url + "?data=" + encodeURIComponent(JSON.stringify(this.myFans)),
					});
				}
			},
			calculateNavBarHeight() {
				Object.assign(this, readMineNavbar());
			},
			toggleFollow(item) {
				// 后端真实存在的关注体系是 /user/follow（UserFollowController，线上 spec 620-626/1121-1122）：
				//   关注 = POST /user/follow/{followingId}/yes（可选 remark(query)）
				//   取关 = POST /user/follow/{followingId}/no
				// 旧路径 GET /api/comm/follow 、/api/comm/follow/unfollow/{id} 后端【完全没有实现】：
				//   线上实测 GET /api/comm/follow → 404，spec 里也不存在任何 /comm/** 路由；
				//   且 baseURL 已含 /api 且不做去重，实际请求会变成 /api/api/comm/follow。
				// 另外本页列表项来自 GET /user/follow/following → FollowUserDTO，
				// 其用户ID字段是 id（FollowUserDTO.java:9），没有 refUserId（旧代码传的是 undefined）。
				const targetUserId = item.id || item.userId || item.refUserId;
				if (!targetUserId) {
					uni.showToast({ title: '缺少用户ID', icon: 'none' });
					return;
				}
				if (item.isFollowing) {
					this.$post(
						`/user/follow/${targetUserId}/no`, {}, {
							// loadingText: '加载中...'
						}
					).then((data) => {
						item.isFollowing = !item.isFollowing;
						// 取消关注后，关注数量减少
						this.followingCount = Math.max(0, this.followingCount - 1);
						this.menuItems[2].count = this.followingCount;
					});
				} else {
					this.$post(
						`/user/follow/${targetUserId}/yes`, {}, {
							// loadingText: '加载中...'
						}
					).then((data) => {
						item.isFollowing = !item.isFollowing;
						// 关注后，关注数量增加
						this.followingCount += 1;
						this.menuItems[2].count = this.followingCount;
					});
				}
			},
		},
	};
</script>
<style lang="scss">
	page {
		background-color: #ffffff;
	}
</style>

<style lang="scss" scoped>
	.friend-page {
		display: flex;
		flex-direction: column;
		height: 100vh;
		margin: 0;
		padding: 0;
		background-color: transparent;
		box-sizing: border-box;
	}
	/* #ifdef APP-PLUS */
	.friend-page {
		height: calc(100vh - var(--window-bottom));
	}
	/* #endif */

	.header-section {
		flex-shrink: 0;
		margin: 0;
		padding: 0;
		background-color: #ffffff;
	}

	.header-sticky-wrapper {
		top: 0;
		width: 100%;
		background-color: #ffffff;
		padding-bottom: 16rpx;
		margin: 0;
		box-shadow: 0 10rpx 0 rgba(220, 220, 220, 0.1);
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
		/* 恢复旧 App 标题按内容撑高，只加一次系统状态栏占位。 */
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
	}

	.premium-title {
		font-size: 41rpx;
		font-weight: bold;
		color: #1a1a1a;
		letter-spacing: -0.5rpx;
	}

	.search-section {
		display: flex;
		align-items: center;
		margin-top: 15rpx;
		padding: 20rpx 0 0;
		gap: 20rpx;
	}

	.premium-search-box {
		flex: 1;
		height: 65rpx;
		background-color: #ffffff;
		border: 2rpx solid rgba(53, 118, 245, 0.75);
		border-radius: 40rpx;
		padding: 0 20rpx 10rpx;
		display: flex;
		align-items: center;
		transition: all 0.2s ease;
		position: relative;

		&:focus-within {
			background: #ffffff;
			border-color: #3b82f6;
			box-shadow: 0 0 0 2rpx rgba(59, 130, 246, 0.1);
		}
	}

	.search-icon {
		padding-top: 10rpx;
		flex-shrink: 0;
	}

	.clear-icon {
		position: absolute;
		right: 122rpx;
		top: 50%;
		transform: translateY(-42%);
		z-index: 3;
		background-color: #ffffff;
		border-radius: 50%;
	}

	.premium-search-input {
		flex: 1;
		height: 100%;
		margin: 0 16rpx;
		padding-top: 10rpx;
		padding-right: 150rpx;
		font-size: 28rpx;
		color: #334155;
	}

	.search-action {
		position: absolute;
		right: 6rpx;
		top: 50%;
		transform: translateY(-50%);
		height: 54rpx;
		line-height: 54rpx;
		padding: 0 24rpx;
		border-radius: 30rpx;
		background: linear-gradient(135deg, #4f8dff 0%, #3475f5 100%);
		color: #fff;
		font-size: 24rpx;
	}

	.content-container {
		flex: 1;
		height: 0;
		background-color: transparent;
	}

	.menu-section {
		background-color: #fff;
		overflow: hidden;
		margin: 10rpx 0 6rpx;
		box-shadow: 0 4rpx 1rpx rgba(244, 244, 244, 0);
	}

	.menu-item {
		display: flex;
		align-items: center;
		padding: 24rpx;
		border-bottom: 1rpx solid #f0f0f0;
		position: relative;

		&:last-child {
			border-bottom: none;
		}

		&:active {
			background-color: rgba(53, 118, 245, 0.04);
			transform: scale(0.985);
		}
	}

	.menu-icon {
		width: 48rpx;
		height: 48rpx;
		margin-right: 18rpx;
		padding: 12rpx;
		border-radius: 14rpx;
		display: flex;
		justify-content: center;
		align-items: center;
		box-sizing: border-box;
		flex-shrink: 0;
	}

	.menu-text {
		flex: 1;
		font-size: 28rpx;
		font-weight: 500;
		color: #333;
	}

	.menu-count {
		color: #888;
		font-size: 30rpx;
		margin-left: 16rpx;
		font-family: 'DIN Alternate', sans-serif;
	}

	.friend-list {
		flex: 1;
		padding: 0 20rpx 24rpx;
		box-sizing: border-box;
		background-color: transparent;
		-webkit-overflow-scrolling: touch;
	}

	.friend-loading {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		padding-top: 140rpx;
		color: #999;
	}

	.friend-loading-text {
		margin-top: 20rpx;
		font-size: 26rpx;
		color: #999;
	}

	.unlogin-container {
		padding: 0 20rpx;
		background-color: transparent;
	}

	.friend-list-card {
		background: #ffffff;
		box-shadow: 0 4rpx 1rpx rgba(244, 244, 244, 0);
		overflow: hidden;
		margin: 0 0 24rpx 0;
		border-radius: 12rpx;
	}

	.friend-list-row {
		&:last-child {
			.goods-scroll {
				padding-bottom: 20rpx;
			}
		}
	}

	.login-prompt {
		display: flex;
		justify-content: center;
	}

	.friend-item-wrapper {
		display: flex;
		justify-content: space-between;
		padding: 13rpx 18rpx 20rpx 0rpx;
		margin-left: -7rpx;
		background-color: #fff;
	}

	.friend-info {
		display: flex;
		align-items: center;
		/* 需求「好友界面文案长一点」：整行给足宽度，昵称/签名用满剩余空间，不再被 400rpx 截断 */
		flex: 1;
		min-width: 0;
	}

	.friend-avatar-wrap {
		position: relative;
		width: 70rpx;
		height: 70rpx;
		flex-shrink: 0;
		margin-left: 6rpx;
	}

	.friend-avatar {
		width: 70rpx;
		height: 70rpx;
		border-radius: 50%;
	}
	.friend-online-dot {
		position: absolute;
		left: -2rpx;
		bottom: -2rpx;
		width: 16rpx;
		height: 16rpx;
		border-radius: 50%;
		border: 3rpx solid #fff;
		box-sizing: border-box;
	}
	.friend-online-dot.online {
		background-color: #49c167;
	}
	.friend-online-dot.offline {
		background-color: #cccccc;
	}

	.friend-vip-mark {
		position: absolute;
		right: -4rpx;
		bottom: -4rpx;
		width: 28rpx;
		height: 28rpx;
	}

	.friend-detail {
		margin-left: 16rpx;
		display: flex;
		flex-direction: column;
		justify-content: center;
		/* 撑满头像右侧的剩余宽度，长文案才有地方折行（之前 max-width:400rpx 会提前省略） */
		flex: 1;
		min-width: 0;
		width: 0;
	}

	.name-wrapper {
		display: flex;
		align-items: center;
	}

	.friend-name {
		font-size: 28rpx;
		font-weight: bold;
		color: #222;
		// 好友界面文案最多两行，与签名同口径收敛到两行，超出省略；宽度交给父级 flex 撑满。
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 2;
		line-clamp: 2;
		overflow: hidden;
		word-break: break-word;
		overflow-wrap: anywhere;
	}

	.vip-badge {
		margin-left: 10rpx;
		font-size: 20rpx;
		color: #ff9900;
		border: 1px solid #ff9900;
		padding: 2rpx 10rpx;
		border-radius: 20rpx;
	}

	.friend-signature {
		font-size: 24rpx;
		color: #888;
		margin-top: 8rpx;
		/* 需求「好友界面文案长一点」：去掉 400rpx 限宽，签名占满整行，仍最多两行超出省略 */
		width: 100%;
		overflow: hidden;
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 2;
		line-clamp: 2;
		word-break: break-word;
		overflow-wrap: anywhere;
		// 好友界面文案最多两行,用行高 + max-height 兜底，保证跨端都只占两行。
		line-height: 34rpx;
		max-height: 68rpx;
	}

	.text-ellipsis {
		overflow: hidden;
		white-space: nowrap;
		text-overflow: ellipsis;
		max-width: 400rpx;
	}

	.goods-container {
		// padding: 20rpx;
	}

	.goods-scroll {
		white-space: nowrap;
		width: 100%;
		margin-top: 0;
		padding: 0 18rpx 12rpx 0rpx;
		margin-left: -10rpx;
		background-color: #fff;
	}

	.goods-image {
		width: 92rpx;
		height: 92rpx;
		border-radius: 10rpx;
		margin-right: 20rpx;
	}

	.action-btn {
		align-self: flex-start;
		font-size: 25rpx;
		background-color: #3778f5;
		color: #fff;
		padding: 10rpx 20rpx;
		border-radius: 20rpx;
		margin-top: 10rpx;
	}

	.unfollow {
		background-color: #ebebeb;
		color: #666;
	}

	.no-friend-list {
		padding: 120rpx 20rpx 0;
		text-align: center;
		color: #999;
		font-size: 28rpx;
	}

	@supports (bottom: env(safe-area-inset-bottom)) {
		/* #ifndef APP-PLUS */
		.friend-page {
			padding-bottom: env(safe-area-inset-bottom);
		}
		/* #endif */
	}
</style>
