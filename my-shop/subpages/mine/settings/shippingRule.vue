<template>
	<view class="shipping-rule">
		<view class="rule-section">
			<view class="section-header">
				<text class="section-title">运费叠加规则</text>
			</view>
			<view class="rule-option" @click="selectRule('stack')">
				<view class="radio-box" :class="{ checked: stackRule === 'stack' }">
					<text v-if="stackRule === 'stack'" class="check-mark">✓</text>
				</view>
				<text class="option-text">叠加运费</text>
				<text class="option-desc">针对不同商品设置不同运费，最终运费叠加计算</text>
			</view>
			<view class="rule-option" @click="selectRule('single')">
				<view class="radio-box" :class="{ checked: stackRule === 'single' }">
					<text v-if="stackRule === 'single'" class="check-mark">✓</text>
				</view>
				<text class="option-text">取最高运费</text>
				<text class="option-desc">针对不同商品设置不同运费，最终取最高运费</text>
			</view>
		</view>

		<view class="footer">
			<view class="save-btn" @click="saveRule">
				<text class="save-text">保存</text>
			</view>
		</view>
	</view>
</template>

<script>
	import { getShippingRule, saveShippingRule } from '@/api/deliveryTemplate.js';
	
	export default {
		data() {
			return {
				stackRule: 'stack',
				isLoading: false
			}
		},
		onLoad() {
			// 先用上次确认的规则完成首屏渲染，网络结果只负责静默校准。
			const cachedRule = uni.getStorageSync('shippingRule');
			if (cachedRule === 'stack' || cachedRule === 'single') {
				this.stackRule = cachedRule;
			}
			this.loadRule();
		},
		methods: {
			selectRule(rule) {
				this.stackRule = rule;
			},
			async loadRule() {
				try {
					this.isLoading = true;
					const result = await getShippingRule();
					
					if (result.success && result.data) {
						this.stackRule = result.data.stackRule || 'stack';
						uni.setStorageSync('shippingRule', this.stackRule);
					}
				} catch (error) {
					console.error('加载运费规则失败:', error);
				} finally {
					this.isLoading = false;
				}
			},
			async saveRule() {
				try {
					uni.showLoading({ title: '保存中...' });
					const result = await saveShippingRule({
						stackRule: this.stackRule
					});
					if (result.success) {
						uni.setStorageSync('shippingRule', this.stackRule);
						this.$u.toast('保存成功');
						setTimeout(() => {
							uni.navigateBack();
						}, 500);
					} else {
						this.$u.toast(result.message || '保存失败');
					}
				} catch (error) {
					console.error('保存运费规则失败:', error);
					this.$u.toast('保存失败');
				} finally {
					uni.hideLoading();
				}
			}
		}
	}
</script>

<style>
	.shipping-rule {
		min-height: 100vh;
		background: #f8f8f8;
		padding-bottom: 180rpx;
	}

	.rule-section {
		margin: 24rpx;
		background: #fff;
		border-radius: 12rpx;
		padding: 28rpx 32rpx;
	}

	.section-header {
		margin-bottom: 24rpx;
	}

	.section-title {
		font-size: 30rpx;
		color: #333;
		font-weight: 500;
	}

	.rule-option {
		display: flex;
		align-items: center;
		padding: 24rpx 0;
		border-bottom: 1rpx solid #f5f5f5;
	}

	.rule-option:last-child {
		border-bottom: none;
	}

	.radio-box {
		width: 44rpx;
		height: 44rpx;
		border: 2rpx solid #ccc;
		border-radius: 50%;
		display: flex;
		justify-content: center;
		align-items: center;
		margin-right: 20rpx;
	}

	.radio-box.checked {
		background: #007AFF;
		border-color: #007AFF;
	}

	.check-mark {
		font-size: 26rpx;
		color: #fff;
	}

	.option-text {
		font-size: 28rpx;
		color: #333;
		margin-right: 16rpx;
	}

	.option-desc {
		font-size: 24rpx;
		color: #999;
		flex: 1;
	}

	.footer {
		position: fixed;
		bottom: 0;
		left: 0;
		right: 0;
		padding: 24rpx 32rpx;
		background: #fff;
		border-top: 1rpx solid #eee;
	}

	.save-btn {
		display: flex;
		justify-content: center;
		align-items: center;
		background: #007AFF;
		border-radius: 48rpx;
		padding: 28rpx;
	}

	.save-text {
		font-size: 32rpx;
		color: #fff;
		font-weight: 500;
	}
</style>
