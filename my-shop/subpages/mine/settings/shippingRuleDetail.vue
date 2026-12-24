<template>
	<view class="shipping-rule-detail">
		<view class="rule-tabs">
			<view v-for="tab in ruleTabs" :key="tab.value" 
				:class="{ active: currentRuleType === tab.value }" 
				class="tab-item" @click="currentRuleType = tab.value">
				<text class="tab-text">{{tab.label}}</text>
			</view>
		</view>

		<view class="rule-content">
			<view v-if="currentRuleType === 'free'" class="rule-form">
				<view class="free-tip">该区域对买家免运费（不再配置「满多少包邮」门槛）</view>
			</view>

			<view v-if="currentRuleType === 'fixed'" class="rule-form">
				<view class="form-row">
					<text class="form-label">运费金额</text>
					<view class="input-group">
						<input class="rule-input" type="number" v-model="fixedPrice" placeholder="请输入金额" />
						<text class="input-unit">元</text>
					</view>
				</view>
				<view class="toggle-row">
						<text class="toggle-label">满金额包邮</text>
						<switch :checked="conditionFreeByAmount" @change="e => conditionFreeByAmount = e.detail.value" />
					</view>
					<view v-if="conditionFreeByAmount" class="form-row free-condition-row">
						<text class="form-label">订单满</text>
						<view class="input-group">
							<input class="rule-input" type="digit" v-model="freeThreshold" placeholder="请输入金额" />
							<text class="input-unit">元</text>
						</view>
						<text class="form-label free-condition-suffix">包邮</text>
					</view>
					<view class="toggle-row">
						<text class="toggle-label">满件数包邮</text>
						<switch :checked="conditionFreeByQuantity" @change="e => conditionFreeByQuantity = e.detail.value" />
					</view>
					<view v-if="conditionFreeByQuantity" class="form-row free-condition-row">
						<text class="form-label">订单满</text>
						<view class="input-group">
							<input class="rule-input" type="number" v-model="freeQuantity" placeholder="请输入件数" />
							<text class="input-unit">件</text>
						</view>
						<text class="form-label free-condition-suffix">包邮</text>
					</view>
			</view>

			<view v-if="currentRuleType === 'byQuantity'" class="rule-form">
				<view class="form-row">
					<text class="form-label">不超过</text>
					<view class="input-group">
						<input class="rule-input" type="number" v-model="maxQuantity" placeholder="请输入件数" />
						<text class="input-unit">件</text>
					</view>
					<text class="form-label">运费为</text>
					<view class="input-group">
						<input class="rule-input" type="number" v-model="baseFee" placeholder="请输入金额" />
						<text class="input-unit">元</text>
					</view>
				</view>
				<view class="form-row">
					<text class="form-label">每增加</text>
					<view class="input-group">
						<input class="rule-input" type="number" v-model="addQuantity" placeholder="请输入件数" />
						<text class="input-unit">件</text>
					</view>
					<text class="form-label">运费加</text>
					<view class="input-group">
						<input class="rule-input" type="number" v-model="addFee" placeholder="请输入金额" />
						<text class="input-unit">元</text>
					</view>
				</view>
				<view class="toggle-row">
						<text class="toggle-label">满金额包邮</text>
						<switch :checked="conditionFreeByAmount" @change="e => conditionFreeByAmount = e.detail.value" />
					</view>
					<view v-if="conditionFreeByAmount" class="form-row free-condition-row">
						<text class="form-label">订单满</text>
						<view class="input-group">
							<input class="rule-input" type="digit" v-model="freeThreshold" placeholder="请输入金额" />
							<text class="input-unit">元</text>
						</view>
						<text class="form-label free-condition-suffix">包邮</text>
					</view>
					<view class="toggle-row">
						<text class="toggle-label">满件数包邮</text>
						<switch :checked="conditionFreeByQuantity" @change="e => conditionFreeByQuantity = e.detail.value" />
					</view>
					<view v-if="conditionFreeByQuantity" class="form-row free-condition-row">
						<text class="form-label">订单满</text>
						<view class="input-group">
							<input class="rule-input" type="number" v-model="freeQuantity" placeholder="请输入件数" />
							<text class="input-unit">件</text>
						</view>
						<text class="form-label free-condition-suffix">包邮</text>
					</view>
			</view>

			<view v-if="currentRuleType === 'byWeight'" class="rule-form">
				<view class="form-row">
					<text class="form-label">不超过</text>
					<view class="input-group">
						<input class="rule-input" type="number" v-model="maxWeight" placeholder="请输入重量" />
						<text class="input-unit">kg</text>
					</view>
					<text class="form-label">运费为</text>
					<view class="input-group">
						<input class="rule-input" type="number" v-model="baseFee" placeholder="请输入金额" />
						<text class="input-unit">元</text>
					</view>
				</view>
				<view class="form-row">
					<text class="form-label">每增加</text>
					<view class="input-group">
						<input class="rule-input" type="number" v-model="addWeight" placeholder="请输入重量" />
						<text class="input-unit">kg</text>
					</view>
					<text class="form-label">运费加</text>
					<view class="input-group">
						<input class="rule-input" type="number" v-model="addFee" placeholder="请输入金额" />
						<text class="input-unit">元</text>
					</view>
				</view>
				<view class="toggle-row">
						<text class="toggle-label">满金额包邮</text>
						<switch :checked="conditionFreeByAmount" @change="e => conditionFreeByAmount = e.detail.value" />
					</view>
					<view v-if="conditionFreeByAmount" class="form-row free-condition-row">
						<text class="form-label">订单满</text>
						<view class="input-group">
							<input class="rule-input" type="digit" v-model="freeThreshold" placeholder="请输入金额" />
							<text class="input-unit">元</text>
						</view>
						<text class="form-label free-condition-suffix">包邮</text>
					</view>
					<view class="toggle-row">
						<text class="toggle-label">满件数包邮</text>
						<switch :checked="conditionFreeByQuantity" @change="e => conditionFreeByQuantity = e.detail.value" />
					</view>
					<view v-if="conditionFreeByQuantity" class="form-row free-condition-row">
						<text class="form-label">订单满</text>
						<view class="input-group">
							<input class="rule-input" type="number" v-model="freeQuantity" placeholder="请输入件数" />
							<text class="input-unit">件</text>
						</view>
						<text class="form-label free-condition-suffix">包邮</text>
					</view>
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
	export default {
		data() {
			return {
				ruleTabs: [
					{ label: '包邮', value: 'free' },
					{ label: '固定运费', value: 'fixed' },
					{ label: '按件数', value: 'byQuantity' },
					{ label: '按重量', value: 'byWeight' }
				],
				currentRuleType: 'fixed',
				fixedPrice: 0,
				freeThreshold: 0,
				freeQuantity: 0,
				conditionFreeByAmount: false,
				conditionFreeByQuantity: false,
				maxQuantity: 0,
				baseFee: 0,
				addQuantity: 1,
				addFee: 0,
				maxWeight: 0,
				addWeight: 0,
				areaIndex: 0
			}
		},
		onLoad(options) {
			if (options && options.index !== undefined) {
				this.areaIndex = parseInt(options.index);
			}
			if (options && options.type) {
				this.currentRuleType = options.type;
			}
			const app = getApp();
			if (app.globalData && app.globalData.existingRuleData) {
				const data = app.globalData.existingRuleData;
				this.fixedPrice = data.fixedPrice || 0;
				this.freeThreshold = data.freeThreshold || 0;
				this.freeQuantity = data.freeQuantity || 0;
				// 独立开关：金额 / 件数包邮互不耦合
				this.conditionFreeByAmount = Number(data.freeThreshold) > 0;
				this.conditionFreeByQuantity = Number(data.freeQuantity) > 0;
				this.maxQuantity = data.maxQuantity || 0;
				this.baseFee = data.baseFee || 0;
				this.addQuantity = data.addQuantity || 1;
				this.addFee = data.addFee || 0;
				this.maxWeight = data.maxWeight || 0;
				this.addWeight = data.addWeight || 0;
				delete app.globalData.existingRuleData;
			}
		},
		methods: {
			saveRule() {
				if (this.currentRuleType === 'free') {
					this.conditionFreeByAmount = false;
					this.conditionFreeByQuantity = false;
					this.freeThreshold = 0;
					this.freeQuantity = 0;
				}
				// conditionFree 仅作兼容标记；真正生效靠 freeThreshold / freeQuantity 独立阈值
				let ruleData = {
					type: this.currentRuleType,
					conditionFree: this.conditionFreeByAmount || this.conditionFreeByQuantity,
					fixedPrice: Number(this.fixedPrice) || (this.currentRuleType === 'fixed' ? 8 : 0),
					freeThreshold: this.conditionFreeByAmount ? Number(this.freeThreshold) : 0,
					freeQuantity: this.conditionFreeByQuantity ? Number(this.freeQuantity) : 0,
					maxQuantity: Number(this.maxQuantity),
					baseFee: Number(this.baseFee),
					addQuantity: Number(this.addQuantity),
					addFee: Number(this.addFee),
					maxWeight: Number(this.maxWeight),
					addWeight: Number(this.addWeight)
				};

				switch(this.currentRuleType) {
					case 'free':
						ruleData.fixedPrice = 0;
						ruleData.freeThreshold = 0;
						ruleData.freeQuantity = 0;
						ruleData.conditionFree = false;
						break;
					case 'fixed':
						if (!this.fixedPrice) {
							this.$u.toast('请输入运费金额');
							return;
						}
						break;
					case 'byQuantity':
						if (!this.maxQuantity) {
							this.$u.toast('请输入件数');
							return;
						}
						if (!this.baseFee) {
							this.$u.toast('请输入运费金额');
							return;
						}
						break;
					case 'byWeight':
						if (!this.maxWeight) {
							this.$u.toast('请输入重量');
							return;
						}
						if (!this.baseFee) {
							this.$u.toast('请输入运费金额');
							return;
						}
						break;
				}

				if (this.conditionFreeByAmount && Number(this.freeThreshold) <= 0) {
					this.$u.toast('请输入包邮金额门槛');
					return;
				}
				if (this.conditionFreeByQuantity && Number(this.freeQuantity) <= 0) {
					this.$u.toast('请输入包邮件数门槛');
					return;
				}
				if (this.currentRuleType === 'free') {
					ruleData.conditionFree = false;
				}

				const app = getApp();
			if (!app.globalData) app.globalData = {};
			app.globalData.shippingRuleData = { index: this.areaIndex, rule: ruleData };
				this.$u.toast('保存成功');
				setTimeout(() => {
					uni.navigateBack();
				}, 500);
			}
		}
	}
</script>

<style>
	.shipping-rule-detail {
		min-height: 100vh;
		background: #f8f8f8;
		padding-bottom: 180rpx;
	}

	.free-tip {
		padding: 40rpx 24rpx;
		font-size: 26rpx;
		color: #666;
		line-height: 1.6;
		background: #fff;
	}

	.rule-tabs {
		display: flex;
		background: #fff;
		padding: 20rpx;
		border-bottom: 1rpx solid #f5f5f5;
	}

	.tab-item {
		flex: 1;
		display: flex;
		justify-content: center;
		padding: 20rpx 0;
		border-radius: 8rpx;
		background: #f5f5f5;
		margin: 0 10rpx;
	}

	.tab-item.active {
		background: #007AFF;
	}

	.tab-text {
		font-size: 28rpx;
		color: #666;
	}

	.tab-item.active .tab-text {
		color: #fff;
	}

	.rule-content {
		padding: 24rpx;
	}

	.rule-form {
		background: #fff;
		border-radius: 12rpx;
		padding: 32rpx;
	}

	.form-row {
		display: flex;
		align-items: center;
		margin-bottom: 32rpx;
	}

	.form-row:last-of-type {
		margin-bottom: 0;
	}

	.free-condition-row {
		margin: 28rpx 0 0;
		padding-top: 28rpx;
		border-top: 1rpx solid #f5f5f5;
	}

	.free-condition-suffix {
		margin: 0 0 0 16rpx;
	}

	.form-label {
		font-size: 28rpx;
		color: #999;
		margin-right: 16rpx;
	}

	.input-group {
		display: flex;
		align-items: center;
		background: #f8f8f8;
		border-radius: 8rpx;
		padding: 0 20rpx;
	}

	.rule-input {
		width: 120rpx;
		height: 72rpx;
		font-size: 30rpx;
		color: #333;
		text-align: center;
	}

	.input-unit {
		font-size: 26rpx;
		color: #666;
		margin-left: 8rpx;
	}

	.toggle-row {
		display: flex;
		justify-content: space-between;
		align-items: center;
		margin-top: 32rpx;
		padding-top: 24rpx;
		border-top: 1rpx solid #f5f5f5;
	}

	.toggle-label {
		font-size: 28rpx;
		color: #333;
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
