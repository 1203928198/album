<template>
	<view v-if="visible" class="result-mask" @click.self="close">
		<view class="result-panel">
			<view class="result-header">
				<view class="result-icon" :class="resultIconClass">{{ resultIconText }}</view>
				<view class="result-title">{{ title }}</view>
				<view class="result-summary">
					共{{ totalCount }}款，成功{{ successCount }}款，失败{{ failedCount }}款
				</view>
			</view>

			<view class="result-body">
				<template v-if="failRows.length">
					<view class="fail-title">失败明细（每行：商品ID + 原因）</view>
					<scroll-view scroll-y class="fail-list">
						<view v-for="(row, index) in failRows" :key="index" class="fail-row">
							<text class="fail-id">商品{{ row.productId }}</text>
							<text class="fail-reason">{{ row.reason || '操作失败' }}</text>
						</view>
					</scroll-view>
				</template>
				<view v-else class="success-tip">
					所选商品已全部{{ doneText }}，无需拦截提示。
				</view>
			</view>

			<view class="result-footer">
				<u-button shape="circle" type="primary" @click="close">{{ failedCount > 0 ? '我知道了' : '完成' }}</u-button>
			</view>
		</view>
	</view>
</template>

<script>
	/**
	 * 批量操作结果统一弹层（50.1-7）
	 * - 用于展示 批量价格/文案/可见性/上下架/定时 的结果与拦截明细
	 * - failReasons: [{ productId, reason }]，每行展示 productId + reason
	 */
	export default {
		name: 'BatchResultPopup',
		data() {
			return {
				visible: false,
				title: '批量操作',
				totalCount: 0,
				successCount: 0,
				failedCount: 0,
				failRows: [],
				doneText: '处理完成',
				_resolve: null
			};
		},
		computed: {
			resultIconClass() {
				return this.failedCount > 0 && this.successCount === 0
					? 'is-error'
					: this.failedCount > 0
						? 'is-warn'
						: 'is-ok';
			},
			resultIconText() {
				return this.failedCount > 0 && this.successCount === 0
					? '!'
					: this.failedCount > 0
						? '!'
						: '✓';
			}
		},
		methods: {
			/**
			 * 打开结果弹层
			 * @param {Object} payload { title, doneText, totalCount, successCount, failedCount, successIds, failedIds, failReasons }
			 * @returns {Promise} 关闭时 resolve
			 */
			show(payload = {}) {
				return new Promise((resolve) => {
					this._resolve = resolve;
					this.title = payload.title || '批量操作';
					this.doneText = payload.doneText || '处理完成';
					this.totalCount = payload.totalCount || 0;
					this.successCount = payload.successCount || 0;
					this.failedCount = payload.failedCount || 0;
					this.failRows = this.normalizeFailRows(payload);
					this.visible = true;
				});
			},
			normalizeFailRows(payload) {
				const reasons = Array.isArray(payload.failReasons) ? payload.failReasons : [];
				const failedIds = Array.isArray(payload.failedIds) ? payload.failedIds : [];
				const rows = reasons.map((item) => ({
					productId: item.productId !== undefined && item.productId !== null ? String(item.productId) : '',
					reason: item.reason || '操作失败'
				}));
				if (rows.length === 0) {
					// 后端未返回 failReasons 时的兜底（兼容 publish/unpublish/delete 等旧接口）
					failedIds.forEach((id) => {
						rows.push({
							productId: String(id),
							reason: '操作失败，请稍后重试或联系客服'
						});
					});
				}
				return rows;
			},
			close() {
				this.visible = false;
				if (this._resolve) {
					this._resolve();
					this._resolve = null;
				}
			}
		}
	};
</script>

<style lang="scss" scoped>
	.result-mask {
		position: fixed;
		left: 0;
		top: 0;
		right: 0;
		bottom: 0;
		background: rgba(0, 0, 0, 0.55);
		z-index: 9999;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.result-panel {
		width: 620rpx;
		max-height: 76vh;
		background: #ffffff;
		border-radius: 24rpx;
		overflow: hidden;
		display: flex;
		flex-direction: column;
	}

	.result-header {
		padding: 40rpx 40rpx 24rpx;
		display: flex;
		flex-direction: column;
		align-items: center;
		border-bottom: 1rpx solid #f0f0f0;
	}

	.result-icon {
		width: 88rpx;
		height: 88rpx;
		border-radius: 50%;
		display: flex;
		align-items: center;
		justify-content: center;
		font-size: 52rpx;
		font-weight: bold;
		color: #ffffff;

		&.is-ok {
			background: #19be6b;
		}

		&.is-warn {
			background: #f90;
		}

		&.is-error {
			background: #fa3534;
		}
	}

	.result-title {
		margin-top: 20rpx;
		font-size: 34rpx;
		font-weight: bold;
		color: #333;
	}

	.result-summary {
		margin-top: 12rpx;
		font-size: 26rpx;
		color: #666;
	}

	.result-body {
		flex: 1;
		min-height: 120rpx;
		padding: 20rpx 40rpx;
		overflow: hidden;
		display: flex;
		flex-direction: column;

		.success-tip {
			padding: 40rpx 0;
			text-align: center;
			font-size: 28rpx;
			color: #19be6b;
		}

		.fail-title {
			font-size: 26rpx;
			color: #909399;
			padding-bottom: 16rpx;
		}

		.fail-list {
			flex: 1;
			max-height: 40vh;
		}

		.fail-row {
			display: flex;
			flex-direction: column;
			padding: 16rpx 20rpx;
			background: #fafafa;
			border-radius: 12rpx;
			margin-bottom: 14rpx;

			.fail-id {
				font-size: 24rpx;
				color: #909399;
			}

			.fail-reason {
				margin-top: 6rpx;
				font-size: 26rpx;
				color: #fa3534;
				line-height: 36rpx;
				word-break: break-all;
			}
		}
	}

	.result-footer {
		padding: 20rpx 40rpx 40rpx;
	}
</style>
