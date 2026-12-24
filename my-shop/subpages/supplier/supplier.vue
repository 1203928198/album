<template>
	<view class="app-shell app-shell--tab">
		<view class="customer-page app-page-content">
			<view class="header-section">
				<view class="header-sticky-wrapper app-card">
					<view class="header-main-content">
						<view class="search-section">
							<view class="premium-search-box">
								<u-icon name="search" size="30" color="#94a3b8" class="search-icon"></u-icon>
								<input
									type="text"
									placeholder="搜索关键字"
									class="premium-search-input"
									v-model="searchText"
									@confirm="handleSearch"
									@input="handleInput"
									confirm-type="search"
									placeholder-style="color:#94a3b8;font-size:26rpx;"
								/>
								<u-icon
									name="close-circle-fill"
									@click="clearSearch"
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
			<view class="content-container">
<!--				<view class="menu-section category-list app-card">-->
<!--					<view class="menu-item">-->
<!--						<view class="menu-icon fans-menu-icon">-->
<!--							<u-icon name="man-add" color="#ff825c" size="34"></u-icon>-->
<!--						</view>-->
<!--						<text class="menu-text category-title">我邀请的粉丝</text>-->
<!--						<text class="menu-count category-count">{{ fansTotal }}个</text>-->
<!--					</view>-->
<!--				</view>-->
				<view class="friend-list app-page-content" v-if="myCustomerOrFansList.length > 0">
					<view class="friend-list-card app-card">
						<view v-for="item in myCustomerOrFansList" :key="item.id" class="friend-list-row">
							<view class="friend-item-wrapper">
								<view class="friend-info" @click="goToUser(item)">
									<image :src="getAvatarUrl(item.avatarName)" class="friend-avatar" />
									<view class="friend-detail">
										<view class="name-wrapper">
											<text class="friend-name">{{ item.nickname || item.nickName }}</text>
										</view>
										<text class="friend-signature text-ellipsis">个性签名: {{ item.memo || item.signature || "这个家伙很懒，什么也没留下！" }}</text>
									</view>
								</view>
							</view>
						</view>
					</view>
				</view>

				<!-- 加载更多提示 -->
				<view v-if="loading" class="loading-tip">
					<u-loading mode="circle" size="36" color="#999"></u-loading>
					<text>加载中...</text>
				</view>

				<view v-if="!loading && hasMore && myCustomerOrFansList.length > 0" class="load-more-tip">
					上拉加载更多
				</view>

				<view v-if="!loading && !hasMore && myCustomerOrFansList.length > 0" class="no-more-tip">
					已经到底了
				</view>

				<view v-if="!loading && myCustomerOrFansList.length === 0" class="empty-tip">
					暂无供应商
				</view>
			</view>
		</view>
	</view>
</template>

<script>
	import {
		uploadUrl
	} from '@/utils/BaseUrl';

	export default {
		data() {
			return {
				searchText: "",
				myCustomerOrFansList: [],
				fansTotal: 0,
				loading: false,
				page: 1,
				size: 20,
				hasMore: true,
				hasLoaded: false
			};
		},
		onLoad(options) {
			this.reloadList();
		},
		onShow() {
			if (this.hasLoaded) {
				this.reloadList();
			}
		},
		onPullDownRefresh() {
			this.reloadList().finally(() => {
				uni.stopPullDownRefresh();
			});
		},
		onReachBottom() {
			if (this.hasMore && !this.loading) {
				this.page++;
				this.loadDefaultList(true);
			}
		},
		methods: {
			goToUser(item) {
				uni.navigateTo({
					url: `/subpages/user/user?userId=${item.id}`,
				});
			},
			getAvatarUrl(avatarName) {
				if (!avatarName) {
					return '/static/tabbar/user.png';
				}
				// 处理头像路径
				const cleanPath = avatarName.replace(/\/uploads\//g, '');
				return `${uploadUrl}${cleanPath}`;
			},

			handleSearch() {
				if (this.searchText.trim()) {
					this.reloadList();
				}
			},

			handleInput() {
				if (!this.searchText.trim()) {
					this.reloadList();
				}
			},

			clearSearch() {
				this.searchText = "";
				this.reloadList();
			},
			resetListState() {
				this.page = 1;
				this.myCustomerOrFansList = [];
				this.hasMore = true;
			},
			reloadList() {
				this.resetListState();
				this.hasLoaded = true;
				return this.loadDefaultList();
			},

			loadDefaultList(isLoadMore = false) {
				if (this.loading) return Promise.resolve();

				this.loading = true;

				return this.$get("/customer/tag/suppliers", {
					page: this.page,
					size: this.size,
					searchWords: this.searchText.trim()
				}, {
					showLoading: !isLoadMore
				}).then((res) => {
					this.loading = false;

					if (res.code === 200) {
						const data = res.data;
						const newList = data.list || [];

						if (isLoadMore) {
							this.myCustomerOrFansList = [...this.myCustomerOrFansList, ...newList];
						} else {
							this.myCustomerOrFansList = newList;
						}

						this.fansTotal = data.total || 0;

						// 判断是否还有更多数据 - 更准确的判断
						const currentCount = isLoadMore ?
							this.myCustomerOrFansList.length :
							this.myCustomerOrFansList.length;

						this.hasMore = currentCount < this.fansTotal;

						// 如果当前页返回的数据量小于请求的size，说明没有更多了
						if (newList.length < this.size) {
							this.hasMore = false;
						}
					} else {
						uni.showToast({
							title: res.message || '加载失败',
							icon: 'none'
						});
						// 加载失败时，如果是在加载更多，需要回退页码
						if (isLoadMore) {
							this.page--;
						}
					}
				}).catch((error) => {
					this.loading = false;
					console.error('加载粉丝列表失败:', error);
					uni.showToast({
						title: '网络错误',
						icon: 'none'
					});
					// 加载失败时，如果是在加载更多，需要回退页码
					if (isLoadMore) {
						this.page--;
					}
				});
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
	.customer-page {
		display: flex;
		flex-direction: column;
		min-height: 100vh;
		background-color: #ffffff;
	}

	.header-section {
		margin: 0;
		padding: 0;
		background-color: #ffffff;
	}

	.header-sticky-wrapper {
		width: 100%;
		background-color: #ffffff;
		padding-bottom: 16rpx;
		margin: 0;
		box-shadow: 0 10rpx 0 rgba(220, 220, 220, 0.1);
	}

	.header-main-content {
		padding: 8rpx 20rpx 0;
	}

	.search-section {
		display: flex;
		align-items: center;
		margin-top: 8rpx;
		padding: 12rpx 0 0;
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
		position: relative;
		transition: all 0.2s ease;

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
		background-color: #ffffff;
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

	.fans-menu-icon {
		background-color: #fdf1e4;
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

	.friend-item-wrapper {
		display: flex;
		justify-content: space-between;
		padding: 13rpx 18rpx 20rpx 0rpx;
		margin-left: -7rpx;
		background-color: #fff;
	}

	.friend-list {
		flex: 1;
		padding: 0 20rpx 24rpx;
		box-sizing: border-box;
		background-color: transparent;
		-webkit-overflow-scrolling: touch;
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

	.friend-info {
		display: flex;
		align-items: center;
	}

	.friend-avatar {
		width: 70rpx;
		height: 70rpx;
		border-radius: 50%;
		flex-shrink: 0;
		margin-left: 6rpx;
	}

	.friend-detail {
		margin-left: 16rpx;
		display: flex;
		flex-direction: column;
		justify-content: center;
		min-width: 0;
	}

	.name-wrapper {
		display: flex;
		align-items: center;
	}

	.friend-name {
		font-size: 28rpx;
		font-weight: bold;
		color: #222;
	}

	.friend-signature {
		font-size: 24rpx;
		color: #888;
		margin-top: 8rpx;
	}

	.text-ellipsis {
		overflow: hidden;
		white-space: nowrap;
		text-overflow: ellipsis;
		max-width: 400rpx;
	}

	/* 加载状态样式 */
	.loading-tip {
		text-align: center;
		padding: 30rpx 0;
		color: #999;
		font-size: 26rpx;
		display: flex;
		flex-direction: column;
		align-items: center;

		text {
			margin-top: 10rpx;
		}
	}

	.load-more-tip {
		text-align: center;
		padding: 30rpx 0;
		color: #999;
		font-size: 26rpx;
	}

	.no-more-tip {
		text-align: center;
		padding: 30rpx 0;
		color: #999;
		font-size: 26rpx;
	}

	.empty-tip {
		text-align: center;
		margin-top: 100rpx;
		color: #999;
		font-size: 28rpx;
	}

	@supports (bottom: env(safe-area-inset-bottom)) {
		.customer-page {
			padding-bottom: env(safe-area-inset-bottom);
		}
	}
</style>
