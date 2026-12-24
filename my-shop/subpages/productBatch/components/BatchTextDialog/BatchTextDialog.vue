<template>
	<view>
		<u-popup v-model="show" mode="bottom" closeable :safe-area-inset-bottom="true" @close="cancel">
			<view class="dialog">
				<view class="dialog-title">批量修改文案</view>

				<view class="dialog-body">
					<!-- 目标字段 -->
					<view class="form-row">
						<view class="form-label">目标字段</view>
						<view class="opt-group">
							<view v-for="item in fieldOptions" :key="item.value" class="opt-chip"
								:class="{ active: form.field === item.value }" @click="form.field = item.value">
								{{ item.label }}
							</view>
						</view>
					</view>

					<!-- 操作 -->
					<view class="form-row">
						<view class="form-label">操作方式</view>
						<view class="opt-group">
							<view v-for="item in actionOptions" :key="item.key" class="opt-chip"
								:class="{ active: form.operation === item.key }" @click="form.operation = item.key">
								{{ item.label }}
							</view>
						</view>
					</view>

					<!-- 旧内容（仅整体替换显示） -->
					<view class="form-row" v-if="form.operation === 'replace'">
						<view class="form-label">旧内容（被替换）</view>
						<input class="text-input" v-model="form.oldValue" placeholder="请输入需要被替换的旧内容"
							placeholder-class="ph" />
					</view>

					<!-- 新内容 -->
					<view class="form-row">
						<view class="form-label">{{ valueLabel }}</view>
						<textarea class="text-area" v-model="form.value" :placeholder="valuePlaceholder"
							placeholder-class="ph" :maxlength="-1"></textarea>
						<view class="form-tip">{{ valueTip }}</view>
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
	 * 批量改文案弹层（POST /product/batch/text）
	 * 确认后返回 { field, action, value, oldValue }
	 *  - 整体替换（旧值→新值）: action=replaceAll + oldValue
	 *  - 全部替换为（整字段替换）: action=replaceAll（不带 oldValue）
	 *  - 前缀/后缀追加: action=prepend/append
	 */
	export default {
		name: 'BatchTextDialog',
		data() {
			return {
				show: false,
				fieldOptions: [
					{ label: '名称', value: 'name' },
					{ label: '描述', value: 'description' },
					{ label: '货号', value: 'productCode' },
					{ label: '条形码', value: 'barcode' }
				],
				actionOptions: [
					{ key: 'replace', label: '整体替换(旧→新)', value: 'replaceAll' },
					{ key: 'overwrite', label: '全部替换为', value: 'replaceAll' },
					{ key: 'prepend', label: '前缀追加', value: 'prepend' },
					{ key: 'append', label: '后缀追加', value: 'append' }
				],
				form: {
					field: 'name',
					operation: 'prepend',
					oldValue: '',
					value: ''
				},
				_resolve: null
			};
		},
		computed: {
			valueLabel() {
				if (this.form.operation === 'prepend' || this.form.operation === 'append') return '追加内容';
				if (this.form.operation === 'replace') return '新内容（替换为）';
				return '替换后的完整内容';
			},
			valuePlaceholder() {
				if (this.form.operation === 'prepend' || this.form.operation === 'append') return '请输入要追加的内容';
				if (this.form.operation === 'replace') return '请输入替换后的新内容（可为空表示删除旧内容）';
				return '请输入替换后的完整内容（可为空清空字段）';
			},
			valueTip() {
				if (this.form.operation === 'replace') {
					return '将字段中所有匹配的“旧内容”替换为“新内容”';
				}
				if (this.form.operation === 'overwrite') {
					return '整段覆盖原内容，不传旧内容';
				}
				if (this.form.operation === 'prepend') {
					return '在原内容最前面插入该内容';
				}
				return '在原内容最后面追加该内容';
			}
		},
		methods: {
			open() {
				return new Promise((resolve) => {
					this._resolve = resolve;
					this.show = true;
				});
			},
			validate() {
				const value = (this.form.value || '').trim();
				if (this.form.operation === 'prepend' || this.form.operation === 'append') {
					if (!value) {
						uni.showToast({ title: '请输入追加内容', icon: 'none' });
						return false;
					}
				}
				if (this.form.operation === 'replace') {
					if (!(this.form.oldValue || '').trim()) {
						uni.showToast({ title: '请输入旧内容', icon: 'none' });
						return false;
					}
				}
				return true;
			},
			confirm() {
				if (!this.validate()) return;
				const payload = {
					field: this.form.field,
					action: 'replaceAll',
					value: this.form.value || ''
				};
				if (this.form.operation === 'replace') {
					payload.action = 'replaceAll';
					payload.oldValue = (this.form.oldValue || '').trim();
				} else if (this.form.operation === 'prepend') {
					payload.action = 'prepend';
				} else if (this.form.operation === 'append') {
					payload.action = 'append';
				} else {
					payload.action = 'replaceAll';
					delete payload.oldValue;
				}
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
				padding: 12rpx 24rpx;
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

		.text-input {
			background: #f6f7f9;
			border-radius: 12rpx;
			height: 80rpx;
			padding: 0 24rpx;
			font-size: 28rpx;
			color: #333;
		}

		.text-area {
			width: 100%;
			height: 200rpx;
			background: #f6f7f9;
			border-radius: 12rpx;
			padding: 20rpx 24rpx;
			font-size: 28rpx;
			color: #333;
			box-sizing: border-box;
			line-height: 40rpx;
		}

		.ph {
			color: #b5b5b5;
			font-size: 26rpx;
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
