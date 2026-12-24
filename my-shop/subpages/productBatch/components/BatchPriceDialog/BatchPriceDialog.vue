<template>
	<view>
		<u-popup v-model="show" mode="bottom" closeable :safe-area-inset-bottom="true" @close="cancel">
			<view class="dialog">
				<view class="dialog-title">批量修改价格</view>

				<view class="dialog-body">
					<!-- 作用范围 -->
					<view class="form-row">
						<view class="form-label">作用范围</view>
						<view class="opt-group">
							<view v-for="item in scopeOptions" :key="item.value" class="opt-chip"
								:class="{ active: form.scope === item.value }" @click="form.scope = item.value">
								{{ item.label }}
							</view>
						</view>
						<view class="form-tip">主档：商品五档价格列；规格：按规格(SKU)明细价格调整</view>
					</view>

					<!-- 价格档位 -->
					<view class="form-row">
						<view class="form-label">价格档位</view>
						<view class="opt-group">
							<view v-for="item in priceFieldOptions" :key="item.value" class="opt-chip"
								:class="{ active: form.priceField === item.value }" @click="form.priceField = item.value">
								{{ item.label }}
							</view>
						</view>
					</view>

					<!-- 调整方式 -->
					<view class="form-row">
						<view class="form-label">调整方式</view>
						<view class="opt-group">
							<view v-for="item in modeOptions" :key="item.value" class="opt-chip"
								:class="{ active: form.mode === item.value }" @click="handleModeChange(item.value)">
								{{ item.label }}
							</view>
						</view>
					</view>

					<!-- 方向（设为指定价时不需要） -->
					<view class="form-row" v-if="form.mode !== 'set'">
						<view class="form-label">调整方向</view>
						<view class="opt-group">
							<view v-for="item in directionOptions" :key="item.value" class="opt-chip"
								:class="{ active: form.direction === item.value }" @click="form.direction = item.value">
								{{ item.label }}
							</view>
						</view>
					</view>

					<!-- 数值 -->
					<view class="form-row">
						<view class="form-label">{{ valueLabel }}</view>
						<view class="value-input-wrap">
							<input class="value-input" type="digit" v-model="form.value"
								:placeholder="valuePlaceholder" placeholder-class="ph" />
							<text class="value-unit">{{ valueUnit }}</text>
						</view>
						<view class="form-tip">{{ valueTip }}</view>
					</view>

					<!-- 保留两位小数 -->
					<view class="form-row switch-row">
						<view class="switch-label">结果保留两位小数</view>
						<u-switch v-model="form.roundToTwo" size="44"></u-switch>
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
	 * 批量改价弹层（POST /product/batch/price）
	 * 确认后返回 { scope, priceField, mode, direction, value, roundToTwo }
	 */
	export default {
		name: 'BatchPriceDialog',
		data() {
			return {
				show: false,
				scopeOptions: [
					{ label: '主档价格', value: 'main' },
					{ label: '规格价格', value: 'spec' },
					{ label: '主档+规格', value: 'all' }
				],
				priceFieldOptions: [
					{ label: '售价', value: 'price' },
					{ label: '拿货价', value: 'price1' },
					{ label: '批发价', value: 'price2' },
					{ label: '打包价', value: 'price3' },
					{ label: '代发价', value: 'price4' },
					{ label: '全部档位', value: 'all' }
				],
				modeOptions: [
					{ label: '金额', value: 'amount' },
					{ label: '比例', value: 'ratio' },
					{ label: '设为指定价', value: 'set' }
				],
				directionOptions: [
					{ label: '加', value: 'increase' },
					{ label: '减', value: 'decrease' }
				],
				form: {
					scope: 'main',
					priceField: 'price',
					mode: 'amount',
					direction: 'increase',
					value: '',
					roundToTwo: true
				},
				_resolve: null,
				_reject: null
			};
		},
		computed: {
			valueLabel() {
				if (this.form.mode === 'ratio') return '调整比例';
				if (this.form.mode === 'set') return '目标价格';
				return this.form.direction === 'decrease' ? '减少金额' : '增加金额';
			},
			valueUnit() {
				if (this.form.mode === 'ratio') return '%';
				return '元';
			},
			valuePlaceholder() {
				if (this.form.mode === 'ratio') return '请输入比例，如 10 表示 10%';
				if (this.form.mode === 'set') return '请输入目标价格（可为0）';
				return '请输入金额';
			},
			valueTip() {
				if (this.form.mode === 'ratio') return '按当前价格比例调整，10 表示 10%';
				if (this.form.mode === 'set') return '将选中档位价格统一设为该值';
				return '在现有价格基础上加/减该金额';
			}
		},
		methods: {
			open() {
				return new Promise((resolve, reject) => {
					this._resolve = resolve;
					this._reject = reject;
					this.show = true;
				});
			},
			handleModeChange(mode) {
				this.form.mode = mode;
				if (mode === 'set') {
					this.form.direction = 'set';
				} else if (this.form.direction === 'set') {
					this.form.direction = 'increase';
				}
			},
			validate() {
				const value = String(this.form.value === undefined || this.form.value === null ? '' : this.form.value).trim();
				if (value === '') {
					uni.showToast({ title: '请输入数值', icon: 'none' });
					return false;
				}
				const num = Number(value);
				if (!Number.isFinite(num)) {
					uni.showToast({ title: '数值格式不正确', icon: 'none' });
					return false;
				}
				if (this.form.mode === 'amount' || this.form.mode === 'ratio') {
					if (num <= 0) {
						uni.showToast({ title: this.form.mode === 'ratio' ? '比例需大于0' : '金额需大于0', icon: 'none' });
						return false;
					}
				} else {
					if (num < 0) {
						uni.showToast({ title: '目标价格不能为负数', icon: 'none' });
						return false;
					}
					if (num > 9999999.99) {
						uni.showToast({ title: '目标价格超出上限', icon: 'none' });
						return false;
					}
				}
				return true;
			},
			confirm() {
				if (!this.validate()) return;
				const payload = {
					scope: this.form.scope,
					priceField: this.form.priceField,
					mode: this.form.mode,
					direction: this.form.direction,
					value: Number(String(this.form.value).trim()),
					roundToTwo: !!this.form.roundToTwo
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
		max-height: 80vh;

		.dialog-title {
			text-align: center;
			font-size: 36rpx;
			font-weight: bold;
			color: #333;
			padding: 30rpx 0 10rpx;
		}

		.dialog-body {
			flex: 1;
			overflow-y: auto;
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
				padding: 12rpx 30rpx;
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

		.value-input-wrap {
			display: flex;
			align-items: center;
			background: #f6f7f9;
			border-radius: 12rpx;
			height: 88rpx;
			padding: 0 24rpx;

			.value-input {
				flex: 1;
				font-size: 30rpx;
				color: #333;
			}

			.ph {
				color: #b5b5b5;
				font-size: 26rpx;
			}

			.value-unit {
				margin-left: 12rpx;
				font-size: 26rpx;
				color: #909399;
			}
		}

		&.switch-row {
			display: flex;
			align-items: center;
			justify-content: space-between;
			margin-bottom: 20rpx;

			.switch-label {
				font-size: 28rpx;
				color: #333;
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
