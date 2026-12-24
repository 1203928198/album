<template>
	<view class="chat-list-container">
		<!-- 顶部导航栏 -->
		<view class="header" :style="{ 'padding-top': statusBarHeight + 'px' }">
			<view class="nav-bar">
				<view class="back-icon" @click="goBack">
					<u-icon name="arrow-left" size="40"></u-icon>
				</view>
				<view class="title">聊天消息</view>
				<view class="right-icon" @click="showMoreActions">
					<u-icon name="more-dot-fill" size="40"></u-icon>
				</view>
			</view>
		</view>

		<!-- 搜索框 -->
		<view class="search-container">
			<u-search
				v-model="searchKeyword"
				placeholder="搜索聊天记录"
				:show-action="false"
				@search="handleSearch"
			></u-search>
		</view>

		<!-- 会话列表 -->
		<scroll-view
			scroll-y
			class="session-list"
			@scrolltolower="loadMore"
			:refresher-enabled="_refresherEnabled"
			<!-- #ifdef APP-PLUS -->
			:refresher-default-style="_appRefreshStyle"
			<!-- #endif -->
			:refresher-triggered="refreshing"
			@refresherrefresh="onRefresh"
		>
		<!-- #ifdef APP-PLUS -->
		<view v-if="refreshing" class="app-refresh-indicator">
			<view class="app-refresh-dot"></view>
			<view class="app-refresh-dot"></view>
			<view class="app-refresh-dot"></view>
		</view>
		<!-- #endif -->
			<view v-if="sessionList.length === 0 && !loading" class="empty-state">
				<image src="/static/empty-chat.png" class="empty-image" mode="aspectFit"></image>
				<text class="empty-text">暂无聊天记录</text>
			</view>

			<view
				v-for="session in filteredSessionList"
				:key="session.sessionId"
				class="session-item"
				@click="goToChat(session)"
			>
				<!-- 用户头像 -->
				<view class="avatar-wrapper">
					<image :src="getSessionAvatar(session)" class="avatar" mode="aspectFill"></image>
					<view v-if="getUnread(session) > 0" class="unread-badge">
						{{ getUnread(session) > 99 ? '99+' : getUnread(session) }}
					</view>
				</view>

				<!-- 聊天信息 -->
				<view class="session-info">
					<view class="session-top">
						<text class="nickname">{{ session.otherUserNickname || '未知用户' }}</text>
						<text class="time">{{ formatTime(session.lastMsgTime) }}</text>
					</view>
					<view class="session-bottom">
						<text class="last-message" :class="{ 'unread': getUnread(session) > 0 }">
							{{ formatLastMessage(session) }}
						</text>
						<u-icon
							v-if="session.isMuted"
							name="volume-off"
							size="32"
							color="#999"
						></u-icon>
					</view>
				</view>
			</view>

			<!-- 加载更多 -->
			<view v-if="loading" class="loading-more">
				<u-loading mode="circle"></u-loading>
				<text>加载中...</text>
			</view>

			<view v-if="!hasMore && sessionList.length > 0" class="no-more">
				没有更多了
			</view>
		</scroll-view>

		<!-- 操作菜单 -->
		<u-action-sheet
			:show="showActionSheet"
			:actions="actions"
			@close="showActionSheet = false"
			@select="handleActionSelect"
		></u-action-sheet>
	</view>
</template>

<script>
import { imageUtil } from '@/utils/imageUtil.js';
// 商品卡片消息（messageType=5）：content 是商品信息 JSON，预览显示「[商品] 名称」
import { parseProductCardContent, productCardListText } from '@/utils/chatProductCard.js';
export default {
	data() {
		return {
			statusBarHeight: 0,
			sessionList: [],
			searchKeyword: '',
			loading: false,
			refreshing: false,
			hasMore: true,
			page: 1,
			pageSize: 20,
			showActionSheet: false,
			actions: [
				{ name: '标为已读', id: 'markAllRead' },
				{ name: '清空会话', id: 'clearAll' }
			]
		};
	},
	computed: {
		filteredSessionList() {
			if (!this.searchKeyword) {
				return this.sessionList;
			}
			return this.sessionList.filter(session => {
				// 后端返回 lastMessageContent / otherUserNickname；历史代码读 lastMsgContent，
				// 字段取不到时 .includes 会直接抛 TypeError 把搜索打挂，这里统一兜底成空串。
				const nickname = String(session.otherUserNickname || '');
				const lastContent = String(session.lastMsgContent || session.lastMessageContent || '');
				return nickname.includes(this.searchKeyword) || lastContent.includes(this.searchKeyword);
			});
		}
	},
	onLoad() {
		// 获取状态栏高度
		this.statusBarHeight = uni.getSystemInfoSync().statusBarHeight;
		// 加载会话列表
		this.loadSessionList();

		// 监听新消息事件
		uni.$on('websocket:message', this.handleNewMessage);
	},
	onShow() {
		// 每次显示页面时刷新列表
		this.refreshSessionList();
	},
	onUnload() {
		// 移除事件监听
		uni.$off('websocket:message', this.handleNewMessage);
	},
	methods: {
		// 会话未读数
		getUnread(session) {
			if (!session) return 0;
			const value = session.myUnreadCount != null ? session.myUnreadCount : session.unreadCount;
			const num = Number(value);
			return Number.isFinite(num) && num > 0 ? num : 0;
		},
		setUnread(session, count) {
			if (!session) return;
			const num = Number(count) || 0;
			// 两个字段一起写，避免后面某处按旧字段名读又读不到
			session.myUnreadCount = num;
			session.unreadCount = num;
		},
		getSessionAvatar(session) {
			return imageUtil.getUserAvatar(session, '/static/default-avatar.png');
		},
		goBack() {
			uni.navigateBack();
		},

		async loadSessionList() {
			if (this.loading || !this.hasMore) return;

			this.loading = true;
			try {
				const res = await this.$get('/chat/session/list', {
					page: this.page,
					size: this.pageSize
				});

				if (res && res.code === 200) {
					const newSessions = res.data || [];

					if (this.page === 1) {
						this.sessionList = newSessions;
					} else {
						this.sessionList = [...this.sessionList, ...newSessions];
					}

					// 判断是否还有更多数据
					this.hasMore = newSessions.length >= this.pageSize;
					this.page++;
				}
			} catch (error) {
				console.error('加载会话列表失败:', error);
				uni.showToast({
					title: '加载失败，请重试',
					icon: 'none'
				});
			} finally {
				this.loading = false;
			}
		},

		async refreshSessionList() {
			this.page = 1;
			this.hasMore = true;
			this.sessionList = [];
			await this.loadSessionList();
		},

		async onRefresh() {
			// #ifdef APP-PLUS
			this._showCustomRefreshDots();
			// #endif
			this.refreshing = true;
			await this.refreshSessionList();
			this.refreshing = false;
			// #ifdef APP-PLUS
			this._hideCustomRefreshDots();
			// #endif
		},

		loadMore() {
			this.loadSessionList();
		},

		handleSearch() {
			// 搜索功能已通过computed实现
			console.log('搜索关键词:', this.searchKeyword);
		},

		goToChat(session) {
			uni.navigateTo({
				url: `/subpages/mailbox/messageDetail?sessionId=${session.sessionId}&title=${session.otherUserNickname}&toUserId=${session.otherUserId}`
			});
		},

		formatTime(timestamp) {
			if (!timestamp) return '';

			const now = new Date();
			const msgTime = new Date(timestamp);
			const diff = now - msgTime;

			// 今天内显示时间
			if (diff < 24 * 60 * 60 * 1000 && now.getDate() === msgTime.getDate()) {
				return this.$dayjs(msgTime).format('HH:mm');
			}
			// 昨天
			else if (diff < 48 * 60 * 60 * 1000 && now.getDate() - msgTime.getDate() === 1) {
				return '昨天';
			}
			// 本周内显示星期
			else if (diff < 7 * 24 * 60 * 60 * 1000) {
				const weekDays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
				return weekDays[msgTime.getDay()];
			}
			// 本年内显示月日
			else if (now.getFullYear() === msgTime.getFullYear()) {
				return this.$dayjs(msgTime).format('MM/DD');
			}
			// 跨年显示年月日
			else {
				return this.$dayjs(msgTime).format('YYYY/MM/DD');
			}
		},

		formatLastMessage(session) {
			// 后端 /chat/session/list 返回的是 lastMessageContent / lastMessageType，
			// 而 WS 增量更新写的是 lastMsgContent / lastMsgType —— 两个名字都要认，
			// 否则列表预览恒为空（既有缺陷）。
			// 消息撤回：lastMessageRecalled=1 时内容已被服务端清空，预览固定显示「消息已撤回」。
			if (session.lastMessageRecalled === 1 || session.lastMessageRecalled === true) {
				return '消息已撤回';
			}
			const content = session.lastMsgContent || session.lastMessageContent;
			const type = session.lastMsgType !== undefined && session.lastMsgType !== null
				? session.lastMsgType
				: session.lastMessageType;
			if (!content) return '';

			// 根据消息类型显示不同内容
			switch (type) {
				case 1: // 文字
					return content.length > 30
						? content.substring(0, 30) + '...'
						: content;
				case 2: // 图片
					return '[图片]';
				case 3: // 视频
					return '[视频]';
				case 4: // 语音
					return '[语音]';
				case 5: // 商品卡片
					return productCardListText(parseProductCardContent(content));
				default:
					return content;
			}
		},

		showMoreActions() {
			this.showActionSheet = true;
		},

		async handleActionSelect(item) {
			if (item.id === 'markAllRead') {
				await this.markAllAsRead();
			} else if (item.id === 'clearAll') {
				this.confirmClearAll();
			}
		},

		async markAllAsRead() {
			try {
				// 获取所有未读会话的ID（统一用 getUnread，避免读错字段漏掉会话）
				const unreadSessionIds = this.sessionList
					.filter(s => this.getUnread(s) > 0)
					.map(s => s.sessionId);

				if (unreadSessionIds.length === 0) {
					uni.showToast({
						title: '没有未读消息',
						icon: 'none'
					});
					return;
				}

				// 批量标记已读
				for (const sessionId of unreadSessionIds) {
					await this.$post('/chat/message/read', { sessionId });
				}

				// 更新本地状态
				this.sessionList.forEach(s => {
					this.setUnread(s, 0);
				});

				uni.showToast({
					title: '已全部标为已读',
					icon: 'success'
				});
			} catch (error) {
				console.error('标记已读失败:', error);
				uni.showToast({
					title: '操作失败',
					icon: 'none'
				});
			}
		},

		confirmClearAll() {
			uni.showModal({
				title: '提示',
				content: '确定要清空所有会话吗？此操作不可恢复',
				success: (res) => {
					if (res.confirm) {
						this.clearAllSessions();
					}
				}
			});
		},

		// ✅ P1-CHAT-3修复: 清空会话使用真实API（Promise.all并行调用）
		async clearAllSessions() {
			try {
				if (this.sessionList.length === 0) {
					uni.showToast({
						title: '没有会话',
						icon: 'none'
					});
					return;
				}

				uni.showLoading({ title: '清空中...' });

				// ✅ P1-CHAT-3修复: 并行调用所有删除请求
				await Promise.all(
					this.sessionList.map(session =>
						this.$post('/chat/session/delete', { sessionId: session.sessionId })
					)
				);

				uni.hideLoading();
				this.sessionList = [];
				uni.showToast({
					title: '已清空',
					icon: 'success'
				});
			} catch (error) {
				uni.hideLoading();
				console.error('清空会话失败:', error);
				uni.showToast({
					title: error.message || '操作失败',
					icon: 'none'
				});
			}
		},

		handleNewMessage(envelope) {
      // 收到新消息时更新会话列表
			const message = envelope && envelope.payload ? envelope.payload : envelope;
			if (!message) return;

			// 撤回事件：只刷新列表预览（内容已在服务端清空），不增加未读数
			if (message.type === 'RECALL') {
				this.refreshSessionList();
				return;
			}
			// 未读数推送：直接按服务端给的数字覆盖，不再本地累加（避免与真实值漂移）
			if (message.type === 'UNREAD_UPDATE') {
				const target = this.sessionList.find(s => s.sessionId === message.sessionId);
				if (target && message.unreadCount != null) {
					this.setUnread(target, message.unreadCount);
				}
				return;
			}

			if (!message.sessionId) return;

			// 收到新消息时更新会话列表
			const existingSession = this.sessionList.find(s => s.sessionId === message.sessionId);

			if (existingSession) {
				// 更新现有会话
				existingSession.lastMsgContent = message.content;
				existingSession.lastMsgType = message.messageType;
				existingSession.lastMsgTime = message.createTime || message.timestamp || Date.now();
				// 自己发出去的消息（多端同步）不应该给自己加未读
				const userInfo = uni.getStorageSync('userInfo');
				const currentUserId = userInfo && (userInfo.userId || userInfo.id);
				const isSelf = currentUserId != null
					&& message.fromUserId != null
					&& String(message.fromUserId) === String(currentUserId);
				if (!isSelf) {
					this.setUnread(existingSession, this.getUnread(existingSession) + 1);
				}

				// 将该会话移到顶部
				const index = this.sessionList.indexOf(existingSession);
				this.sessionList.splice(index, 1);
				this.sessionList.unshift(existingSession);
			} else {
				// 添加新会话（刷新列表）
				this.refreshSessionList();
			}
		}
	}
};
</script>

<style scoped lang="scss">
.chat-list-container {
	height: 100vh;
	display: flex;
	flex-direction: column;
	background-color: #f5f5f5;
}

.header {
	background-color: #fff;
	border-bottom: 1px solid #eee;
}

.nav-bar {
	height: 88rpx;
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 0 30rpx;
}

.back-icon, .right-icon {
	width: 88rpx;
	display: flex;
	align-items: center;
	justify-content: center;
}

.title {
	flex: 1;
	text-align: center;
	font-size: 36rpx;
	font-weight: 600;
	color: #333;
}

.search-container {
	background-color: #fff;
	padding: 20rpx 30rpx;
	border-bottom: 1px solid #eee;
}

.session-list {
	flex: 1;
	background-color: #fff;
}

.session-item {
	display: flex;
	padding: 24rpx 30rpx;
	border-bottom: 1px solid #f0f0f0;
	background-color: #fff;
	transition: background-color 0.3s;
}

.session-item:active {
	background-color: #f5f5f5;
}

.avatar-wrapper {
	position: relative;
	margin-right: 24rpx;
}

.avatar {
	width: 96rpx;
	height: 96rpx;
	border-radius: 16rpx;
}

.unread-badge {
	position: absolute;
	top: -8rpx;
	right: -8rpx;
	min-width: 36rpx;
	height: 36rpx;
	line-height: 36rpx;
	padding: 0 8rpx;
	background-color: #ff4d4f;
	color: #fff;
	font-size: 20rpx;
	border-radius: 18rpx;
	text-align: center;
	border: 2rpx solid #fff;
}

.session-info {
	flex: 1;
	display: flex;
	flex-direction: column;
	justify-content: space-between;
	min-width: 0;
}

.session-top {
	display: flex;
	justify-content: space-between;
	align-items: center;
	margin-bottom: 12rpx;
}

.nickname {
	font-size: 32rpx;
	font-weight: 500;
	color: #333;
	flex: 1;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}

.time {
	font-size: 24rpx;
	color: #999;
	margin-left: 16rpx;
	flex-shrink: 0;
}

.session-bottom {
	display: flex;
	justify-content: space-between;
	align-items: center;
}

.last-message {
	flex: 1;
	font-size: 28rpx;
	color: #999;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}

.last-message.unread {
	color: #333;
	font-weight: 500;
}

.empty-state {
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	padding: 200rpx 0;
}

.empty-image {
	width: 400rpx;
	height: 300rpx;
	margin-bottom: 40rpx;
	opacity: 0.6;
}

.empty-text {
	font-size: 28rpx;
	color: #999;
}

.loading-more {
	display: flex;
	align-items: center;
	justify-content: center;
	padding: 40rpx 0;
	font-size: 28rpx;
	color: #999;
}

.loading-more text {
	margin-left: 16rpx;
}

.no-more {
	text-align: center;
	padding: 40rpx 0;
	font-size: 28rpx;
	color: #ccc;
}
</style>
