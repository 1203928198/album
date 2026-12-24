<script>
	import FriendDynamics from "./components/FriendDynamics";
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	export default {
		components: {
			FriendDynamics,
		},
		data() {
			return {
				headerOptions: [{
						icon: "https://qaw.wwyxc.xyz/api/files/images/public/index-icon-1.png",
						count: 539,
						unit: "位",
						title: "我的粉丝",
						bg: `linear-gradient(to right top, #e16a49, #e88152)`,
					},
					{
						icon: "https://qaw.wwyxc.xyz/api/files/images/public/index-icon-2.png",
						count: 69,
						unit: "件",
						title: "全部动态",
						bg: `linear-gradient(to right top, #34a461, #50ba7a)`,
					},
					{
						icon: "https://qaw.wwyxc.xyz/api/files/images/public/index-icon-3.png",
						count: 8,
						unit: "件",
						title: "我的动态",
						bg: `linear-gradient(to right top, #3475f5, #3c7df6)`,
					},
				],
				tabList: [{
						title: "全部",
						name: "all",
					},
					{
						title: "我的",
						name: "mine",
					},
					{
						title: "上新",
						name: "new",
					},
				],
				currentTab: "all",
				type: "warning",
				value: 100,
				topHight: 0,
				isRefreshing: false,
				shareData: {
					title: "默认标题",
					image: "/static/share.jpg",
				},
				userInfo: {}, // 用户信息
				dynamicList: [],
				onlineFriends: [], // 在线好友
				friendIndexMap: {},
				allFriends: []
			}
		},

		mounted() {
			let app = uni.getSystemInfoSync();
			this.topHight = app.statusBarHeight;
			console.log("顶部安全距离", this.topHight);
		},
		onLoad() {
			this.loadFriends();
			this.initWebSocket();

			// 创建好友索引映射（使用普通对象）
			this.friendIndexMap = {};
		},
		onUnload() {
			// 页面卸载时移除监听器
			this.removeWebSocketListeners();
		},
		onShow() {
			// 获取用户信息
			this.info();
			// 获取商量列表
			this.shopList()
			// 页面显示时重新过滤在线好友
			if (this.allFriends && this.allFriends.length > 0) {
				this.filterOnlineFriends();
			}
		},
		methods: {
			/**
			 * 初始化 WebSocket 连接和监听
			 */
			initWebSocket() {
				// 移除旧的监听器，避免重复监听
				this.removeWebSocketListeners();
				if (this.$websocket && this.$websocket.getIsConnected()) {
					console.log('WebSocket已连接，无需重新初始化');
					return;
				}

				// 状态变化监听
				this.statusChangeHandler = (event) => {
					console.log('WebSocket状态变化:', event);
					if (event.type === 'connected') {
						console.log('WebSocket连接成功');
						// 连接成功后可以执行一些操作
					} else if (event.type === 'disconnected') {
						console.log('WebSocket断开连接');
						// 断开连接后的处理
					}
				};

				if (this.$websocket) {
					this.$websocket.addStatusChangeListener(this.statusChangeHandler);
				}

				// 消息监听
				this.messageHandler = this.handleChatMessage.bind(this);
				this.userStatusHandler = this.handleUserStatusChange.bind(this);
				this.ackHandler = this.handleAckMessage.bind(this);
				this.unreadHandler = this.handleUnreadUpdate.bind(this);

				// 注册事件监听
				uni.$on('chat-message', this.messageHandler);
				uni.$on('user-status-change', this.userStatusHandler);
				uni.$on('chat-ack', this.ackHandler);
				uni.$on('unread-update', this.unreadHandler);

				// 连接WebSocket
				const token = uni.getStorageSync('token');
				if (token && this.$websocket) {
					this.$websocket.connect(token);
				}
			},

			/**
			 * 移除 WebSocket 监听器
			 */
			removeWebSocketListeners() {
				// 移除状态监听
				if (this.statusChangeHandler && this.$websocket) {
					this.$websocket.removeStatusChangeListener(this.statusChangeHandler);
				}

				// 移除消息监听
				if (this.messageHandler) {
					uni.$off('chat-message', this.messageHandler);
				}
				if (this.userStatusHandler) {
					uni.$off('user-status-change', this.userStatusHandler);
				}
				if (this.ackHandler) {
					uni.$off('chat-ack', this.ackHandler);
				}
				if (this.unreadHandler) {
					uni.$off('unread-update', this.unreadHandler);
				}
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

						// 更新好友索引映射（使用普通对象）
						this.friendIndexMap = {};
						this.allFriends.forEach((friend, index) => {
							this.friendIndexMap[friend.id] = index;
						});

						this.filterOnlineFriends();
					}
				} catch (error) {
					console.error('加载好友列表失败', error);
				}
			},

			/**
			 * 过滤在线好友
			 */
			filterOnlineFriends() {
				const app = getApp();
				if (!app.globalData || !app.globalData.onlineUsers) {
					this.onlineFriends = [];
					return;
				}

				this.onlineFriends = this.allFriends.filter(friend => {
					// 检查onlineUsers是否存在并包含好友ID
					return app.globalData.onlineUsers && app.globalData.onlineUsers.has(friend.id);
				});
			},

			/**
			 * 处理用户状态变化事件
			 */
			handleUserStatusChange(event) {
				const index = this.friendIndexMap[event.userId];
				if (index !== undefined) {
					// 使用Vue.set确保响应式更新
					this.$set(this.allFriends[index], 'isOnline', event.online ? 1 : 0);
					this.$set(this.allFriends[index], 'onlineStatus', event.online ? 1 : 0);
					this.$set(this.allFriends[index], 'lastActiveTime', event.timestamp);

					this.filterOnlineFriends();

					// 使用nextTick避免频繁更新
					this.$nextTick(() => {
						this.$forceUpdate();
					});
				}
			},
			handleChatMessage() {
				// 方法实现
			},
			handleAckMessage() {
				// 方法实现
			},

			handleUnreadUpdate() {
				// 方法实现
			},
			// 我的店铺
			myShop() {
				uni.navigateTo({
					url: `/subpages/user/user`,
				});
			},
			async shopList() {
				const data = await this.$get("/product/list", {}, {
					showLoading: false,
				});
				console.log('稳定', data)
				this.dynamicList = [...data.data]
			},
			// 获取用户信息
			async info() {
				try {
					// 先显示加载中的占位图
					this.userInfo.userAvatar = '';

					const data = await this.$get("/user/profile", {}, {
						showLoading: false,
					});

					if (data && data.data) {
						// 先设置基本用户信息
						this.userInfo = {
							...data.data,
							userAvatar: '' // 先清空，等待URL获取
						};

						// 如果有头像文件名，获取头像URL
						if (data.data.avatarName) {
							this.userInfo.userAvatar =
								`${uploadUrl}${data.data.avatarName.replace(/\/uploads\//g, '')}`
						} else {
							// 如果没有头像，设置默认头像
							this.userInfo.userAvatar =
								'https://foruda.gitee.com/avatar/1712499563041832938/964290_cjlgb_1712499563.png';
						}
					}
				} catch (err) {
					// 设置默认头像
					this.userInfo.userAvatar =
						'https://foruda.gitee.com/avatar/1712499563041832938/964290_cjlgb_1712499563.png';
				}
			},
			onRefresh() {
				this.isRefreshing = true;
				console.log(1);
				setTimeout(() => {
					console.log(2);
					this.isRefreshing = false;
				}, 1000);
			},
		},
		onShareAppMessage() {
			return {
				title: this.shareData.title,
				path: "/pages/index/index",
				imageUrl: this.shareData.image,
			};
		},
		provide() {
			return {
				root: this,
			};
		},
	};
</script>

