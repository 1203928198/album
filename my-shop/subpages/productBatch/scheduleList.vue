<template>
	<view class="page">
		<!-- 状态筛选 -->
		<view class="status-filter">
			<view v-for="item in statusOptions" :key="item.value" class="filter-chip"
				:class="{ active: currentStatus === item.value }" @click="switchStatus(item.value)">
				{{ item.label }}
			</view>
		</view>

		<!-- 列表 -->
		<scroll-view scroll-y class="list-scroll" :refresher-enabled="true" :refresher-triggered="isRefreshing"
			@refresherrefresh="onRefresh" @scrolltolower="loadMore">
			<view v-if="taskList.length" class="task-list">
				<view v-for="task in taskList" :key="task.id" class="task-card">
					<view class="task-main">
						<view class="task-head">
							<text class="task-action" :class="task.action === 1 ? 'is-publish' : 'is-unpublish'">
								{{ task.action === 1 ? '定时上架' : (task.action === 3 ? '定时公开' : '定时下架') }}
							</text>
							<text class="task-status" :class="'status-' + task.status">{{ statusText(task.status) }}</text>
						</view>
						<view class="task-line">
							<text class="task-label">商品ID</text>
							<text class="task-value">#{{ task.productId }}</text>
						</view>
						<view class="task-line">
							<text class="task-label">计划执行</text>
							<text class="task-value">{{ formatTime(task.executeTime) }}</text>
						</view>
						<view class="task-line" v-if="task.executedTime">
							<text class="task-label">实际执行</text>
							<text class="task-value">{{ formatTime(task.executedTime) }}</text>
						</view>
						<view class="task-line" v-if="task.failReason">
							<text class="task-label">执行结果</text>
							<text class="task-value task-fail">{{ task.failReason }}</text>
						</view>
					</view>
					<view class="task-actions" v-if="task.status === 0">
						<u-button size="mini" shape="circle" plain type="warning" @click="cancelTask(task)">取消</u-button>
					</view>
				</view>
				<view v-if="!hasMore && taskList.length" class="no-more">没有更多定时任务了</view>
			</view>

			<view v-else-if="!loading" class="empty">
				<view class="empty-icon">
					<u-icon name="clock" size="80" color="#c8c9cc"></u-icon>
				</view>
				<view class="empty-text">{{ emptyText }}</view>
				<view class="empty-sub">可在“批量管理 → 定时上/下架”中创建任务</view>
			</view>

			<view v-if="loading" class="loading-tip">
				<u-loading size="32"></u-loading>
				<text>加载中...</text>
			</view>
		</scroll-view>
	</view>
</template>

<script>
	/**
	 * 定时任务列表页（GET /product/schedule/list, POST /product/schedule/cancel）
	 * 状态：0-待执行 1-执行中 2-已执行 3-已取消
	 */
	export default {
		data() {
			return {
				statusOptions: [
					{ label: '全部', value: '' },
					{ label: '待执行', value: 0 },
					{ label: '执行中', value: 1 },
					{ label: '已执行', value: 2 },
					{ label: '已取消', value: 3 }
				],
				currentStatus: '',
				taskList: [],
				loading: false,
				isRefreshing: false,
				limit: 200,
				hasMore: true,
				_reqId: 0
			};
		},
		computed: {
			emptyText() {
				return this.currentStatus === '' ? '暂无定时任务' : '该状态下暂无任务';
			}
		},
		onLoad() {
			this.loadTasks();
		},
		methods: {
			statusText(status) {
				const map = {
					0: '待执行',
					1: '执行中',
					2: '已执行',
					3: '已取消'
				};
				return map[status] !== undefined ? map[status] : '未知';
			},
			formatTime(time) {
				if (time === null || time === undefined || time === '') return '';
				return String(time).replace('T', ' ').slice(0, 19);
			},
			switchStatus(status) {
				if (this.currentStatus === status) return;
				this.currentStatus = status;
				this.taskList = [];
				this.loadTasks();
			},
			async loadTasks() {
				const reqId = ++this._reqId;
				this.loading = true;
				try {
					const params = { limit: this.limit };
					if (this.currentStatus !== '') params.status = this.currentStatus;
					const res = await this.$get('/product/schedule/list', params, { showLoading: false });
					if (reqId !== this._reqId) return;
					if (res && res.code === 200) {
						this.taskList = Array.isArray(res.data) ? res.data : [];
						this.hasMore = this.taskList.length >= this.limit;
					} else {
						this.taskList = [];
					}
				} catch (e) {
					console.error('[定时任务] 加载失败:', e);
					if (reqId === this._reqId) this.taskList = [];
				} finally {
					this.loading = false;
					this.isRefreshing = false;
				}
			},
			onRefresh() {
				this.isRefreshing = true;
				this.loadTasks();
			},
			loadMore() {
				// 后端无分页参数（limit 上限 200），无需追加
			},
			cancelTask(task) {
				uni.showModal({
					title: '取消定时任务',
					content: `确定取消商品 #${task.productId} 的定时${task.action === 1 ? '上架' : '下架'}任务吗？`,
					success: async (res) => {
						if (!res.confirm) return;
						try {
							uni.showLoading({ title: '取消中...', mask: true });
							const response = await this.$post('/product/schedule/cancel', { scheduleIds: [task.id] }, {
								showLoading: false,
								showError: false,
								resolveOnBusinessError: true
							});
							uni.hideLoading();
							if (response && response.code === 200) {
								uni.showToast({ title: '已取消', icon: 'success' });
								this.loadTasks();
							} else {
								uni.showToast({ title: (response && response.message) || '取消失败', icon: 'none' });
							}
						} catch (e) {
							uni.hideLoading();
							console.error('[定时任务] 取消失败:', e);
							uni.showToast({ title: '网络错误，请重试', icon: 'none' });
						}
					}
				});
			}
		}
	};
</script>

<style lang="scss" scoped>
	.page {
		background: #f7f8fa;
		min-height: 100vh;
		display: flex;
		flex-direction: column;
	}

	.status-filter {
		display: flex;
		align-items: center;
		gap: 14rpx;
		padding: 20rpx 30rpx;
		background: #fff;
		overflow-x: auto;
		white-space: nowrap;

		.filter-chip {
			flex-shrink: 0;
			padding: 10rpx 28rpx;
			font-size: 26rpx;
			color: #555;
			background: #f4f4f5;
			border-radius: 100rpx;

			&.active {
				color: #fff;
				background: #267aff;
				font-weight: 600;
			}
		}
	}

	.list-scroll {
		flex: 1;
		overflow: hidden;
	}

	.task-list {
		padding: 20rpx 30rpx 40rpx;
	}

	.task-card {
		background: #fff;
		border-radius: 16rpx;
		padding: 24rpx 24rpx 16rpx;
		margin-bottom: 20rpx;
		display: flex;

		.task-main {
			flex: 1;
			overflow: hidden;
		}

		.task-head {
			display: flex;
			align-items: center;
			justify-content: space-between;
			margin-bottom: 12rpx;

			.task-action {
				font-size: 30rpx;
				font-weight: bold;

				&.is-publish {
					color: #19be6b;
				}

				&.is-unpublish {
					color: #fa3534;
				}
			}

			.task-status {
				font-size: 22rpx;
				padding: 4rpx 16rpx;
				border-radius: 100rpx;

				&.status-0 {
					color: #267aff;
					background: rgba(38, 122, 255, 0.1);
				}

				&.status-1 {
					color: #f90;
					background: rgba(255, 153, 0, 0.12);
				}

				&.status-2 {
					color: #19be6b;
					background: rgba(25, 190, 107, 0.12);
				}

				&.status-3 {
					color: #909399;
					background: rgba(144, 147, 153, 0.12);
				}
			}
		}

		.task-line {
			display: flex;
			margin-top: 8rpx;
			font-size: 25rpx;

			.task-label {
				color: #909399;
				width: 140rpx;
				flex-shrink: 0;
			}

			.task-value {
				color: #333;
				word-break: break-all;
			}

			.task-fail {
				color: #fa3534;
			}
		}

		.task-actions {
			display: flex;
			align-items: flex-start;
			margin-left: 16rpx;
			padding-top: 4rpx;
		}
	}

	.no-more {
		text-align: center;
		color: #999;
		font-size: 24rpx;
		padding: 20rpx 0;
	}

	.empty {
		display: flex;
		flex-direction: column;
		align-items: center;
		padding-top: 220rpx;

		.empty-text {
			margin-top: 20rpx;
			font-size: 28rpx;
			color: #666;
		}

		.empty-sub {
			margin-top: 12rpx;
			font-size: 24rpx;
			color: #b2b2b2;
		}
	}

	.loading-tip {
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 16rpx;
		padding: 80rpx 0;
		color: #999;
		font-size: 26rpx;
	}
</style>
