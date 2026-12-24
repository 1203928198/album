<template>
	<view>
		<u-popup v-model="show" mode="bottom" closeable :safe-area-inset-bottom="true" @close="cancel">
			<view class="dialog">
				<view class="dialog-title">批量定时{{ actionLabel }}</view>

				<view class="dialog-body">
					<!-- 动作 -->
					<view class="form-row">
						<view class="form-label">定时动作</view>
						<view class="opt-group">
							<view class="opt-chip" :class="{ active: form.action === 'publish' }"
								@click="form.action = 'publish'">定时上架</view>
							<view class="opt-chip" :class="{ active: form.action === 'unpublish' }"
								@click="form.action = 'unpublish'">定时下架</view>
						</view>
					</view>

					<!-- 执行时间 -->
					<view class="form-row">
						<view class="form-label">执行时间</view>
						<view class="time-pickers">
							<picker mode="date" :value="dateStr" :start="minDateStr" :end="maxDateStr"
								@change="onDateChange">
								<view class="time-box">{{ dateStr }}</view>
							</picker>
							<text class="time-sep">-</text>
							<picker mode="time" :value="timeStr" @change="onTimeChange">
								<view class="time-box">{{ timeStr }}</view>
							</picker>
						</view>
						<view class="form-tip">到点后系统自动{{ actionTip }}（执行时间需晚于当前时间）</view>
					</view>
				</view>

				<view class="dialog-footer">
					<u-button class="footer-btn" shape="circle" plain @click="cancel">取消</u-button>
					<u-button class="footer-btn" shape="circle" type="primary" @click="confirm">确定</u-button>
				</view>
				<view class="safe-area"></view>
			</view>
		</u-popup>
	</view>
</template>

<script>
	/**
	 * 批量定时上/下架弹层（POST /product/batch/schedule）
	 * 确认后返回 { action: 'publish'|'unpublish', executeTime: 'yyyy-MM-dd HH:mm:ss' }
	 */
	function pad2(num) {
		return num < 10 ? '0' + num : '' + num;
	}

	function toDateStr(date) {
		return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`;
	}

	function toTimeStr(date) {
		return `${pad2(date.getHours())}:${pad2(date.getMinutes())}`;
	}

	export default {
		name: 'BatchScheduleDialog',
		data() {
			const now = new Date();
			// 默认推后 1 小时（取整到分钟）
			const defaultTime = new Date(now.getTime() + 60 * 60 * 1000);
			return {
				show: false,
				dateStr: toDateStr(defaultTime),
				timeStr: toTimeStr(defaultTime),
				minDateStr: toDateStr(now),
				maxDateStr: toDateStr(new Date(now.getFullYear() + 5, 11, 31)),
				form: {
					action: 'unpublish'
				},
				_resolve: null
			};
		},
		computed: {
			actionLabel() {
				return this.form.action === 'publish' ? '上架' : '下架';
			},
			actionTip() {
				return this.form.action === 'publish' ? '批量上架' : '批量下架';
			}
		},
		methods: {
			open() {
				return new Promise((resolve) => {
					this._resolve = resolve;
					// 打开时重置默认时间为当前 1 小时后
					const now = new Date();
					const defaultTime = new Date(now.getTime() + 60 * 60 * 1000);
					this.dateStr = toDateStr(defaultTime);
					this.timeStr = toTimeStr(defaultTime);
					this.minDateStr = toDateStr(now);
					this.show = true;
				});
			},
			onDateChange(e) {
				this.dateStr = e.detail.value;
			},
			onTimeChange(e) {
				this.timeStr = e.detail.value;
			},
			buildExecuteTime() {
				return `${this.dateStr} ${this.timeStr}:00`;
			},
			validate() {
				const executeTime = this.buildExecuteTime();
				// 本地解析并校验必须晚于当前时间
				const picked = new Date(executeTime.replace(/-/g, '/'));
				if (Number.isNaN(picked.getTime()) || picked.getTime() <= Date.now()) {
					uni.showToast({ title: '执行时间需晚于当前时间', icon: 'none' });
					return false;
				}
				return true;
			},
			confirm() {
				if (!this.validate()) return;
				const payload = {
					action: this.form.action,
					executeTime: this.buildExecuteTime()
				};
				this.show = false;
				if (this._resolve) {
					this._resolve(payload);
					this._resolve = null;
				}
			},
			cancel() {
				this.show = false;
				if (this._resolve) {
					this._resolve(null);
					this._resolve = null;
				}
			}
		}
	};
</script>

<style lang="scss" scoped>
	.dialog {
		display: flex;
		flex-direction: column;

		.dialog-title {
			text-align: center;
			font-size: 36rpx;
			font-weight: bold;
			color: #333;
			padding: 30rpx 0 10rpx;
		}

		.dialog-body {
			padding: 10rpx 40rpx 20rpx;
		}

		.safe-area {
			padding-bottom: env(safe-area-inset-bottom);
		}
	}

	.form-row {
		margin-top: 26rpx;

		.form-label {
			font-size: 28rpx;
			color: #333;
			font-weight: 600;
			margin-bottom: 16rpx;
		}

		.form-tip {
			margin-top: 10rpx;
			font-size: 22rpx;
			color: #999;
			line-height: 32rpx;
		}

		.opt-group {
			display: flex;
			flex-wrap: wrap;
			gap: 16rpx;

			.opt-chip {
				padding: 12rpx 40rpx;
				font-size: 26rpx;
				color: #555;
				background: #f4f4f5;
				border-radius: 100rpx;
				border: 2rpx solid transparent;

				&.active {
					color: #267aff;
					background: rgba(38, 122, 255, 0.1);
					border-color: #267aff;
					font-weight: 600;
				}
			}
		}

		.time-pickers {
			display: flex;
			align-items: center;
			gap: 20rpx;

			.time-box {
				min-width: 260rpx;
				background: #f6f7f9;
				border-radius: 12rpx;
				height: 88rpx;
				line-height: 88rpx;
				text-align: center;
				font-size: 30rpx;
				color: #333;
			}

			.time-sep {
				color: #909399;
				font-size: 28rpx;
			}
		}
	}

	.dialog-footer {
		display: flex;
		gap: 24rpx;
		padding: 20rpx 40rpx 10rpx;
		border-top: 1rpx solid #f0f0f0;

		.footer-btn {
			flex: 1;
		}
	}
</style>
