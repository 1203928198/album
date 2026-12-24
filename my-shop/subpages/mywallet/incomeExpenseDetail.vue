<template>
	<scroll-view scroll-y class="wallet-outer-scroll" :style="{ height: 'calc(100vh - var(--window-top, 0px))' }"
		:refresher-enabled="_refresherEnabled"
		<!-- #ifdef APP-PLUS -->
		:refresher-default-style="_appRefreshStyle"
		<!-- #endif -->
		:refresher-triggered="refreshTriggered"
		@scrolltolower="accountTab === 0 && loadMoreSelf()"
		@refresherrefresh="onScrollViewRefresh">
	<!-- #ifdef APP-PLUS -->
	<view v-if="refreshTriggered" class="app-refresh-indicator">
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
	</view>
	<!-- #endif -->
	<view class="detail-container">

		<!-- 账户类型切换 -->
		<view class="account-tabs">
			<view class="account-tab" :class="{active: accountTab === 0}" @click="switchAccount(0)">
				<text>自营收支</text>
				<view class="tab-line" v-if="accountTab === 0"></view>
			</view>
			<view class="account-tab" :class="{active: accountTab === 1}" @click="switchAccount(1)">
				<text>佣金收支</text>
				<view class="tab-line" v-if="accountTab === 1"></view>
			</view>
		</view>

		<!-- 自营收支筛选 -->
		<view class="filter-section" v-if="accountTab === 0">
			<view class="filter-item" :class="{active: selfFilter === 0}" @click="changeSelfFilter(0)">全部</view>
			<view class="filter-item" :class="{active: selfFilter === 1}" @click="changeSelfFilter(1)">收入</view>
			<view class="filter-item" :class="{active: selfFilter === 2}" @click="changeSelfFilter(2)">支出</view>
		</view>

		<!-- 佣金收支筛选 -->
		<view class="filter-section" v-if="accountTab === 1">
			<view class="filter-item" :class="{active: commissionFilter === -1}" @click="changeCommissionFilter(-1)">全部</view>
			<view class="filter-item" :class="{active: commissionFilter === 0}" @click="changeCommissionFilter(0)">待结算</view>
			<view class="filter-item" :class="{active: commissionFilter === 1}" @click="changeCommissionFilter(1)">已结算</view>
			<view class="filter-item" :class="{active: commissionFilter === 2}" @click="changeCommissionFilter(2)">已扣除</view>
		</view>

		<!-- 自营明细列表 -->
		<view v-if="accountTab === 0" class="record-list">
			<view class="month-section" v-for="(month, mi) in groupedSelfRecords" :key="mi">
				<view class="month-title">{{ month.month }}</view>
				<view class="record-item" v-for="(item, index) in month.records" :key="index" @click="showDetail(item)">
					<view class="item-left">
						<image class="item-avatar" :src="walletAvatar(item.userAvatar)" mode="aspectFill" @error="onRecordAvatarError(item)"></image>
						<view class="item-info">
							<text class="item-title">{{ item.title }}</text>
							<text class="item-time" v-if="item.createTime">{{ item.businessType === 4 ? '申请时间' : '交易时间' }}: {{ item.createTime }}</text>
							<text class="item-time" v-if="item.completeTime">完成: {{ item.completeTime }}</text>
						</view>
					</view>
					<view class="item-right">
						<text class="item-amount" :style="{color: item.amountColor}">{{ item.amount }}</text>
						<text class="item-status" :style="{color: item.statusColor}">{{ item.statusText }}</text>
					</view>
				</view>
			</view>
			<view class="load-more">
				<text v-if="selfLoading">加载中...</text>
				<text v-else-if="selfNoMore && selfRecordList.length > 0">没有更多了</text>
				<text v-else-if="!selfLoading && selfRecordList.length === 0">暂无记录</text>
			</view>
		</view>

		<!-- 佣金明细列表 -->
		<view v-if="accountTab === 1" class="record-list">
			<view class="record-card" v-for="item in commissionList" :key="item.id">
				<view class="item-left">
					<image class="item-avatar" :src="walletAvatar(item.userAvatar)" mode="aspectFill" @error="onRecordAvatarError(item)"></image>
					<view class="item-info">
						<text class="item-title">{{ item.sourceDescription }}</text>
						<text class="item-time">{{ item.createTime }}</text>
						<text class="item-settle-info" v-if="item.status === 0 && item.expectedSettleTime">
							预计 {{ item.expectedSettleTime }} 结算
						</text>
						<text class="item-settle-info settled" v-if="item.status === 1 && item.settleTime">
							{{ item.settleTime }} 已结算到余额
						</text>
						<text class="item-settle-info revoked" v-if="item.status === 2 && item.remark">
							{{ item.remark }}
						</text>
					</view>
				</view>
				<view class="item-right">
					<text class="item-amount" :class="{'revoked': item.status === 2 || item.status === 3}" :style="{color: (item.status === 2 || item.status === 3) ? '#F56C6C' : '#FF6A00'}">
						{{ (item.status === 2 || item.status === 3) ? '-' : '+' }}{{ item.commissionAmount }}
					</text>
					<view class="item-tags">
						<text class="item-status" :style="{color: getCommissionStatusColor(item.status)}">{{ item.statusText }}</text>
						<text class="item-type-tag">{{ item.settleTypeText }}</text>
					</view>
				</view>
			</view>
			<view class="load-more">
				<text v-if="commissionLoading">加载中...</text>
				<text v-else-if="commissionNoMore && commissionList.length > 0">没有更多了</text>
				<text v-else-if="!commissionLoading && commissionList.length === 0">暂无佣金记录</text>
			</view>
		</view>
	</view>
	</scroll-view>
</template>

<script>
	import { normalizeImageUrl } from '@/utils/imageUrl.js';
	import { uploadUrl } from '@/utils/BaseUrl.js';
	export default {
		data() {
			return {
				accountTab: 0, // 0-自营 1-佣金

				// 自营相关
				selfFilter: 0, // 0-全部 1-收入 2-支出
				selfLoading: false,
				selfNoMore: false,
				selfPage: 1,
				selfRecordList: [],

				// 佣金相关
				commissionFilter: -1, // -1全部 0待结算 1已结算 2已扣除
				commissionLoading: false,
				commissionNoMore: false,
				commissionPage: 1,
				commissionList: [],

				pageSize: 20
			}
		},
		computed: {
			// 自营记录按月份分组
			groupedSelfRecords() {
				const groups = {};
				let list = this.selfRecordList;
				if (this.selfFilter === 1) {
					list = list.filter(item => item.type === 'income');
				} else if (this.selfFilter === 2) {
					list = list.filter(item => item.type === 'expense');
				}
				list.forEach(item => {
					if (!groups[item.month]) {
						groups[item.month] = { month: item.month, records: [] };
					}
					groups[item.month].records.push(item);
				});
				return Object.values(groups);
			}
		},
		onLoad(options) {
			if (options && options.tab == 1) {
				this.accountTab = 1;
				this.loadCommissionData();
			} else {
				this.loadSelfData();
			}
		},
		methods: {
			walletAvatar(value) {
				const url = value == null ? '' : String(value).trim();
				return (/^https?:\/\//i.test(url) ? url : normalizeImageUrl(url, uploadUrl)) || '/static/default-avatar.png';
			},
			onRecordAvatarError(item) {
				this.$set(item, 'userAvatar', '');
			},
			// 切换账户类型
			switchAccount(tab) {
				if (this.accountTab === tab) return;
				this.accountTab = tab;
				if (tab === 0 && this.selfRecordList.length === 0) {
					this.loadSelfData();
				} else if (tab === 1 && this.commissionList.length === 0) {
					this.loadCommissionData();
				}
			},

			// ========== 自营相关 ==========
			async loadSelfData() {
				if (this.selfLoading || this.selfNoMore) return;
				this.selfLoading = true;
				const filter = this.selfFilter;
				try {
					const page = this.selfPage;
					const params = { accountType: 1, page, size: this.pageSize };
					if (this.selfFilter === 1) params.transactionType = 1;
					else if (this.selfFilter === 2) params.transactionType = 2;

					const res = await this.$post('/wallet/transactions/search', params, {
						showLoading: this.selfPage === 1
					});
					if (filter !== this.selfFilter) return;
					if (res.code !== 200 || !res.data) throw new Error(res.message || '加载失败');
					if (res.code === 200 && res.data) {
						const newRecords = res.data.records.map(record => ({
							id: record.id,
							recordType: record.recordType || 'transaction',
							businessType: record.businessType,
							userAvatar: record.userAvatar,
							title: record.title,
							createTime: record.createTime || null,
							completeTime: null,
							amount: record.amount,
							amountColor: record.amountColor,
							type: record.transactionType === 1 ? 'income' : 'expense',
							status: record.status,
							statusText: record.statusText,
							statusColor: record.statusColor,
							month: this.formatMonth(record.createTime || record.time)
						}));
						if (this.selfPage === 1) {
							this.selfRecordList = newRecords;
						} else {
							this.selfRecordList = [...this.selfRecordList, ...newRecords];
						}
						this.selfNoMore = !res.data.hasNext;
						this.selfPage = page + 1;
					}
				} catch (error) {
					console.error('加载自营记录失败:', error);
					uni.showToast({ title: '加载失败', icon: 'none' });
				} finally {
					this.selfLoading = false;
					if (filter !== this.selfFilter) this.loadSelfData();
				}
			},

			changeSelfFilter(index) {
				this.selfFilter = index;
				this.selfPage = 1;
				this.selfNoMore = false;
				this.selfRecordList = [];
				this.loadSelfData();
			},

			loadMoreSelf() {
				if (this.selfLoading || this.selfNoMore) return;
				this.loadSelfData();
			},

			formatMonth(dateStr) {
				if (!dateStr) return '未知';
				const date = new Date(dateStr);
				return `${date.getFullYear()}年${date.getMonth() + 1}月`;
			},

			showDetail(item) {
				uni.navigateTo({ url: `/subpages/mywallet/recordDetail?id=${item.id}&recordType=${item.recordType || 'transaction'}` });
			},

			// ========== 佣金相关 ==========
			async loadCommissionData() {
				if (this.commissionLoading || this.commissionNoMore) return;
				this.commissionLoading = true;
				try {
					const params = { page: this.commissionPage, pageSize: this.pageSize };
					if (this.commissionFilter >= 0) {
						params.status = this.commissionFilter;
					}
					const res = await this.$get('/commission/detail/list', params);
					if (res.code === 200 && res.data) {
						const newRecords = res.data.items || res.data.list || res.data.records || [];
						if (this.commissionPage === 1) {
							this.commissionList = newRecords;
						} else {
							this.commissionList = [...this.commissionList, ...newRecords];
						}
						if (newRecords.length < this.pageSize) this.commissionNoMore = true;
					}
				} catch (error) {
					console.error('加载佣金记录失败:', error);
					uni.showToast({ title: '加载失败', icon: 'none' });
				} finally {
					this.commissionLoading = false;
				}
			},

			changeCommissionFilter(status) {
				this.commissionFilter = status;
				this.commissionPage = 1;
				this.commissionNoMore = false;
				this.commissionList = [];
				this.loadCommissionData();
			},

			loadMoreCommission() {
				if (this.commissionLoading || this.commissionNoMore) return;
				this.commissionPage++;
				this.loadCommissionData();
			},

			getCommissionStatusColor(status) {
				const map = { 0: '#E6A23C', 1: '#67C23A', 2: '#F56C6C', 3: '#F56C6C' };
				return map[status] || '#999';
			}
		}
	}
</script>

<style scoped>
	.detail-container {
		padding: 20rpx 20rpx 100rpx;
		background-color: #f5f5f5;
	}

	/* 账户类型切换 */
	.account-tabs {
		display: flex;
		background-color: #fff;
		border-radius: 12rpx;
		margin-bottom: 16rpx;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
	}
	.account-tab {
		flex: 1;
		text-align: center;
		padding: 24rpx 0;
		font-size: 30rpx;
		color: #666;
		position: relative;
	}
	.account-tab.active {
		color: #3a7bd5;
		font-weight: bold;
	}
	.tab-line {
		position: absolute;
		bottom: 0;
		left: 50%;
		transform: translateX(-50%);
		width: 80rpx;
		height: 6rpx;
		background-color: #3a7bd5;
		border-radius: 3rpx;
	}

	/* 筛选区域 */
	.filter-section {
		display: flex;
		background-color: #fff;
		padding: 20rpx 0;
		margin-bottom: 20rpx;
		border-radius: 12rpx;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
	}
	.filter-item {
		flex: 1; text-align: center; font-size: 28rpx;
		color: #666; padding: 15rpx 0;
	}
	.filter-item.active {
		color: #3a7bd5; font-weight: bold; position: relative;
	}
	.filter-item.active:after {
		content: ''; position: absolute; bottom: 0; left: 50%;
		transform: translateX(-50%); width: 60rpx; height: 6rpx;
		background-color: #3a7bd5; border-radius: 3rpx;
	}

	/* 明细列表 */
	.record-list { }

	/* 自营-按月分组 */
	.month-section {
		background-color: #fff; border-radius: 12rpx;
		margin-bottom: 20rpx;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
	}
	.month-title {
		padding: 20rpx 30rpx; font-size: 26rpx;
		color: #999; border-bottom: 1rpx solid #f5f5f5;
	}
	.record-item {
		display: flex; justify-content: space-between; align-items: center;
		padding: 25rpx 30rpx; border-bottom: 1rpx solid #f5f5f5;
	}
	.record-item:last-child { border-bottom: none; }

	/* 佣金-卡片式 */
	.record-card {
		display: flex; justify-content: space-between; align-items: flex-start;
		padding: 25rpx 30rpx; background: #fff; border-radius: 12rpx;
		margin-bottom: 16rpx;
		box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.04);
	}

	.item-left { display: flex; align-items: center; flex: 1; }
	.item-avatar { width: 64rpx; height: 64rpx; border-radius: 50%; margin-right: 16rpx; flex-shrink: 0; }
	.item-info { display: flex; flex-direction: column; }
	.item-title { font-size: 28rpx; color: #333; margin-bottom: 8rpx; }
	.item-time { font-size: 24rpx; color: #999; display: block; }
	.item-settle-info { font-size: 22rpx; color: #E6A23C; margin-top: 6rpx; }
	.item-settle-info.settled { color: #67C23A; }
	.item-settle-info.revoked { color: #F56C6C; }

	.item-right { display: flex; flex-direction: column; align-items: flex-end; flex-shrink: 0; }
	.item-amount { font-size: 32rpx; font-weight: 500; }
	.item-amount.revoked { color: #F56C6C; text-decoration: line-through; }
	.item-status { font-size: 24rpx; margin-top: 8rpx; }
	.item-tags { display: flex; gap: 8rpx; margin-top: 8rpx; }
	.item-type-tag {
		font-size: 20rpx; color: #909399; background: #f4f4f5;
		padding: 2rpx 10rpx; border-radius: 4rpx;
	}

	.load-more { text-align: center; padding: 30rpx; font-size: 26rpx; color: #999; }
</style>
