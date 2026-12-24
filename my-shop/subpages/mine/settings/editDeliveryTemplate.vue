<template>
	<view class="edit-template">
		<view v-if="isTemplateLoading" class="template-loading-hint">
			<view class="template-loading-dot"></view>
			<text>正在同步模板信息</text>
		</view>

		<view class="form-section form-section--basic">
			<text class="section-label">模板名称</text>
			<view class="input-row">
				<input class="template-input" v-model="templateName" placeholder="请输入模板名称" />
			</view>
		</view>

		<view class="form-section form-section--shipping">
			<view class="section-header">
				<text class="section-label">运费规则</text>
				<view class="add-area-btn" @click="addShippingArea">
					<text class="add-icon">+</text>
					<text class="add-text">新增指定地区</text>
				</view>
			</view>

			<view class="area-list">
				<view v-for="(area, index) in shippingAreas" :key="index" class="area-item">
					<view class="area-row" :class="{ locked: index === 0 }" @click="editArea(index)">
						<text class="area-label">所在地区</text>
						<text class="area-value">{{ index === 0 ? '默认全国（不可编辑）' : (area.name || '请选择地区') }}</text>
						<text v-if="index > 0" class="arrow">›</text>
						<text v-else class="lock-tag">全国</text>
					</view>
					<view class="rule-row" @click="editShippingRule(index)">
						<text class="area-label">运费规则</text>
						<text class="area-value">{{getRuleDesc(area)}}</text>
						<text class="arrow">›</text>
					</view>
					<view v-if="index > 0" class="delete-area" @click="removeArea(index)">
						<text class="delete-icon">删除</text>
					</view>
				</view>
			</view>
		</view>

		<view class="form-section form-section--link" @click="gotoShippingSettings">
			<view class="section-row">
				<text class="section-label">配送方式</text>
				<text class="section-placeholder">已迁移至发货设置（快递/自提/提示语）</text>
				<text class="arrow">›</text>
			</view>
		</view>

		<view class="form-section form-section--link" @click="goToNotDeliveryArea">
			<view class="section-row">
				<text class="section-label">不配送地区</text>
				<text v-if="notDeliveryAreaDesc" class="section-value">{{notDeliveryAreaDesc}}</text>
				<text v-else class="section-placeholder">可设置</text>
				<text class="arrow">›</text>
			</view>
		</view>

		<view class="form-section form-section--identity">
			<view class="toggle-row">
				<view class="toggle-info">
					<text class="toggle-label">需买家填写姓名、身份证号</text>
					<text class="toggle-desc">适用于跨境商品邮寄到国内时清关</text>
				</view>
				<switch :checked="requireIdCard" color="#3576f5" @change="e => requireIdCard = e.detail.value" />
			</view>
		</view>

		<view class="footer">
			<view class="save-btn" @click="saveTemplate">
				<text class="save-text">保存</text>
			</view>
		</view>
	</view>
</template>

<script>
	import { getTemplateWithAreas, createDeliveryTemplate, updateDeliveryTemplate } from '@/api/deliveryTemplate.js';
	
	export default {
		data() {
			return {
				templateId: null,
				templateName: '',
				requireIdCard: false,
				notDeliveryAreas: '',
				expressEnabled: 1,
				pickupEnabled: 0,
				expressOrderTip: '',
				pickupOrderTip: '',
				pickupNeedContact: 0,
				shippingAreas: [{
					name: '',
					provinces: '',
					type: 'fixed',
					fixedPrice: 8,
					freeThreshold: 0,
					freeQuantity: 0,
					conditionFree: false,
					maxQuantity: 0,
					baseFee: 0,
					addQuantity: 1,
					addFee: 0,
					maxWeight: 0,
					addWeight: 0
				}],
				isTemplateLoading: false
			}
		},
		onLoad(options) {
			if (options && options.id) {
				this.templateId = options.id;
				this.loadTemplate(options.id);
			}
		},
		onShow() {
			const app = getApp();
			if (!app.globalData) app.globalData = {};
			if (app.globalData.selectedAreas) {
				const index = app.globalData.selectedAreaIndex;
				if (index >= 0 && index < this.shippingAreas.length) {
					this.shippingAreas[index].name = app.globalData.selectedAreas.name;
					this.shippingAreas[index].provinces = JSON.stringify(app.globalData.selectedAreas.provinces);
				}
				delete app.globalData.selectedAreas;
				delete app.globalData.selectedAreaIndex;
			}
			if (app.globalData.notDeliveryAreas) {
				this.notDeliveryAreas = JSON.stringify(app.globalData.notDeliveryAreas);
				delete app.globalData.notDeliveryAreas;
			}
			if (app.globalData.shippingRuleData) {
				const ruleData = app.globalData.shippingRuleData;
				const index = ruleData.index;
				if (index >= 0 && index < this.shippingAreas.length) {
					Object.assign(this.shippingAreas[index], ruleData.rule);
				}
				delete app.globalData.shippingRuleData;
			}
		},
		computed: {
			notDeliveryAreaDesc() {
				if (!this.notDeliveryAreas) return '';
				try {
					const areas = JSON.parse(this.notDeliveryAreas);
					if (!Array.isArray(areas) || areas.length === 0) return '';
					if (areas.length > 3) {
						return areas.slice(0, 3).join('、') + '等';
					}
					return areas.join('、');
				} catch (e) {
					return '';
				}
			}
		},
		methods: {
			async loadTemplate(id) {
				this.isTemplateLoading = true;
				try {
					const result = await getTemplateWithAreas(id);
					if (result.success) {
						const data = result.data;
						this.templateName = data.name || '';
						this.requireIdCard = data.requireIdCard || false;
						this.notDeliveryAreas = data.notDeliveryAreas || '';
						this.expressEnabled = data.expressEnabled === undefined || data.expressEnabled === null ? 1 : Number(data.expressEnabled);
						this.pickupEnabled = data.pickupEnabled ? 1 : 0;
						this.expressOrderTip = data.expressOrderTip || '';
						this.pickupOrderTip = data.pickupOrderTip || '';
						this.pickupNeedContact = data.pickupNeedContact ? 1 : 0;
						this.shippingAreas = data.shippingAreas || [{
							name: '',
							provinces: '',
							type: 'fixed',
							fixedPrice: 0
						}];
					} else {
						this.$u.toast(result.message || '加载失败');
					}
				} catch (error) {
					console.error('加载模板失败:', error);
					this.$u.toast('加载失败');
				} finally {
					this.isTemplateLoading = false;
				}
			},
			getRuleDesc(area) {
				const conditionParts = [];
				if (area.conditionFree && Number(area.freeThreshold) > 0) conditionParts.push(`满${area.freeThreshold}元`);
				if (area.conditionFree && Number(area.freeQuantity) > 0) conditionParts.push(`满${area.freeQuantity}件`);
				const conditionFreeText = conditionParts.length ? `，${conditionParts.join('/')}包邮` : '';
				switch(area.type) {
					case 'free': {
						const parts = [];
						if (Number(area.freeThreshold) > 0) parts.push(`满${area.freeThreshold}元`);
						if (Number(area.freeQuantity) > 0) parts.push(`满${area.freeQuantity}件`);
						return parts.length ? parts.join('/') + '包邮' : '包邮';
					}
					case 'fixed':
						return `固定运费${area.fixedPrice}元${conditionFreeText}`;
					case 'byQuantity':
						return `${area.maxQuantity || 0}件内${area.baseFee || 0}元，每加${area.addQuantity}件加${area.addFee || 0}元${conditionFreeText}`;
					case 'byWeight':
						return `${area.maxWeight || 0}kg内${area.baseFee || 0}元，每加${area.addWeight}kg加${area.addFee || 0}元${conditionFreeText}`;
					default:
						return '未设置';
				}
			},
			addShippingArea() {
				this.shippingAreas.push({
					name: '',
					provinces: '',
					type: 'fixed',
					fixedPrice: 8,
					freeThreshold: 0,
					freeQuantity: 0,
					conditionFree: false,
					maxQuantity: 0,
					baseFee: 0,
					addQuantity: 1,
					addFee: 0,
					maxWeight: 0,
					addWeight: 0
				});
			},
			removeArea(index) {
				if (index === 0) {
					this.$u.toast('默认全国区域不可删除');
					return;
				}
				this.shippingAreas.splice(index, 1);
			},
			editArea(index) {
				if (index === 0) {
					this.$u.toast('默认全国区域不可编辑');
					return;
				}
				const app = getApp();
				if (!app.globalData) app.globalData = {};
				const area = this.shippingAreas[index];
				if (area.provinces) {
					try {
						app.globalData.existingProvinces = JSON.parse(area.provinces);
					} catch (e) {
						app.globalData.existingProvinces = [];
					}
				} else {
					app.globalData.existingProvinces = [];
				}
				uni.navigateTo({
					url: `/subpages/mine/settings/selectArea?index=${index}`
				});
			},
			gotoShippingSettings() {
				uni.navigateTo({
					url: '/subpages/mine/settings/shippingSettings'
				});
			},
			editShippingRule(index) {
				const app = getApp();
				if (!app.globalData) app.globalData = {};
				app.globalData.existingRuleData = this.shippingAreas[index];
				uni.navigateTo({
					url: `/subpages/mine/settings/shippingRuleDetail?index=${index}&type=${this.shippingAreas[index].type}`
				});
			},
			goToNotDeliveryArea() {
				const app = getApp();
				if (!app.globalData) app.globalData = {};
				if (this.notDeliveryAreas) {
					try {
						app.globalData.existingNotDeliveryAreas = JSON.parse(this.notDeliveryAreas);
					} catch (e) {
						app.globalData.existingNotDeliveryAreas = [];
					}
				} else {
					app.globalData.existingNotDeliveryAreas = [];
				}
				uni.navigateTo({
					url: '/subpages/mine/settings/notDeliveryArea'
				});
			},
			gotoPickupPoints() {
				uni.navigateTo({
					url: '/subpages/mine/settings/pickupPoints'
				});
			},
			async saveTemplate() {
				if (!this.templateName.trim()) {
					this.$u.toast('请输入模板名称');
					return;
				}

				try {
					uni.showLoading({ title: '保存中...' });
					// 保证首条为全国默认区
					if (this.shippingAreas && this.shippingAreas[0]) {
						this.shippingAreas[0].name = '';
						this.shippingAreas[0].provinces = '';
					}
					const firstArea = (this.shippingAreas && this.shippingAreas[0] && this.shippingAreas[0].type) || 'fixed';
					const firstFixedPrice = (this.shippingAreas && this.shippingAreas[0] && firstArea === 'fixed')
						? Number(this.shippingAreas[0].fixedPrice != null ? this.shippingAreas[0].fixedPrice : 8)
						: 8;
					const data = {
						name: this.templateName.trim(),
						type: firstArea,
						fixedPrice: firstFixedPrice,
						requireIdCard: this.requireIdCard,
						expressEnabled: this.expressEnabled === 0 ? false : true,
						pickupEnabled: this.pickupEnabled === 1,
						expressOrderTip: this.expressOrderTip || '',
						pickupOrderTip: this.pickupOrderTip || '',
						pickupNeedContact: this.pickupNeedContact === 1,
						notDeliveryAreas: this.notDeliveryAreas,
						shippingAreas: this.shippingAreas,
					};

					let result;
					if (this.templateId) {
						result = await updateDeliveryTemplate(this.templateId, data);
					} else {
						result = await createDeliveryTemplate(data);
					}

					if (result.success) {
						this.$u.toast('保存成功');
						setTimeout(() => {
							uni.navigateBack();
						}, 500);
					} else {
						this.$u.toast(result.message || '保存失败');
					}
				} catch (error) {
					console.error('保存模板失败:', error);
					this.$u.toast('保存失败');
				} finally {
					uni.hideLoading();
				}
			}
		}
	}
</script>

<style>
	.edit-template {
		--delivery-primary: var(--app-accent, #3576f5);
		--delivery-primary-light: rgba(53, 118, 245, 0.1);
		min-height: 100vh;
		box-sizing: border-box;
		padding: 24rpx 24rpx calc(156rpx + env(safe-area-inset-bottom));
		background: #f6f6f6;
		font-family: "PingFang SC", "Microsoft YaHei", sans-serif;
	}

	.template-loading-hint {
		display: flex;
		align-items: center;
		margin: -8rpx 0 16rpx;
		padding: 14rpx 18rpx;
		border-radius: 10rpx;
		background: var(--delivery-primary-light);
		font-size: 24rpx;
		color: var(--delivery-primary);
	}

	.template-loading-dot {
		width: 12rpx;
		height: 12rpx;
		margin-right: 10rpx;
		border-radius: 50%;
		background: var(--delivery-primary);
	}

	.form-section {
		display: flex;
		align-items: center;
		margin-bottom: 20rpx;
		padding: 26rpx 24rpx;
		box-sizing: border-box;
		background: #fff;
		border-radius: 14rpx;
	}

	.form-section--basic,
	.form-section--link,
	.form-section--identity {
		min-height: 104rpx;
	}

	.form-section--shipping {
		display: block;
		padding: 0 24rpx;
	}

	.section-label {
		flex-shrink: 0;
		font-size: 30rpx;
		font-weight: 500;
		color: #333;
	}

	.section-row {
		display: flex;
		align-items: center;
		flex: 1;
		min-width: 0;
	}

	.section-value {
		flex: 1;
		font-size: 28rpx;
		color: #666;
		text-align: right;
		margin-right: 12rpx;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.section-placeholder {
		flex: 1;
		font-size: 28rpx;
		color: #999;
		text-align: right;
		margin-right: 12rpx;
	}

	.arrow {
		flex-shrink: 0;
		font-size: 34rpx;
		font-weight: 300;
		line-height: 1;
		color: #b5b5b5;
	}

	.section-header {
		display: flex;
		justify-content: space-between;
		align-items: center;
		width: 100%;
		height: 94rpx;
		margin: 0;
		border-bottom: 1rpx solid #f2f2f2;
	}

	.add-area-btn {
		display: flex;
		align-items: center;
		padding: 10rpx 0 10rpx 14rpx;
	}

	.add-icon {
		font-size: 28rpx;
		font-weight: 400;
		line-height: 1;
		color: var(--delivery-primary);
		margin-right: 8rpx;
	}

	.add-text {
		font-size: 26rpx;
		color: var(--delivery-primary);
	}

	.input-row {
		flex: 1;
		min-width: 0;
		text-align: right;
	}

	.template-input {
		font-size: 30rpx;
		color: #333;
		text-align: right;
	}

	.area-list {
		width: 100%;
	}

	.area-item {
		position: relative;
		padding: 18rpx 0;
		border-bottom: 1rpx solid #f2f2f2;
	}

	.area-item:last-child {
		border-bottom: none;
	}

	.area-row,
	.rule-row {
		display: flex;
		align-items: center;
		min-height: 58rpx;
		padding: 8rpx 0;
		box-sizing: border-box;
	}

	.area-row.locked .area-value {
		color: #888;
	}

	.lock-tag {
		font-size: 22rpx;
		color: #3576f5;
		background: rgba(53, 118, 245, 0.1);
		padding: 2rpx 12rpx;
		border-radius: 8rpx;
	}

	.area-label {
		flex-shrink: 0;
		width: 128rpx;
		font-size: 28rpx;
		color: #999;
	}

	.area-value {
		flex: 1;
		min-width: 0;
		font-size: 28rpx;
		color: #333;
		margin-right: 12rpx;
		text-align: right;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.delete-area {
		display: flex;
		justify-content: flex-end;
		padding-top: 8rpx;
	}

	.delete-icon {
		padding: 10rpx 0 2rpx 24rpx;
		font-size: 24rpx;
		color: #dd524d;
	}

	.toggle-row {
		display: flex;
		justify-content: space-between;
		align-items: center;
		width: 100%;
	}

	.toggle-info {
		flex: 1;
		min-width: 0;
	}

	.toggle-label {
		display: block;
		font-size: 30rpx;
		color: #333;
		margin-bottom: 10rpx;
	}

	.toggle-desc {
		font-size: 26rpx;
		line-height: 1.45;
		color: #999;
	}

	.footer {
		position: fixed;
		bottom: 0;
		left: 0;
		right: 0;
		padding: 18rpx 24rpx calc(18rpx + env(safe-area-inset-bottom));
		background: #fff;
		border-top: 1rpx solid #ededed;
	}

	.save-btn {
		display: flex;
		justify-content: center;
		align-items: center;
		height: 88rpx;
		background: var(--delivery-primary);
		border-radius: 12rpx;
	}

	.save-text {
	font-size: 30rpx;
	color: #fff;
	font-weight: 500;
}

.tip-section {
	display: block;
	padding: 24rpx;
	margin-bottom: 20rpx;
	background: #fff;
	border-radius: 14rpx;
	box-sizing: border-box;
}

.tip-row {
	display: flex;
	flex-direction: column;
}

.tip-textarea {
	width: 100%;
	height: 120rpx;
	margin-top: 16rpx;
	padding: 12rpx;
	box-sizing: border-box;
	font-size: 26rpx;
	line-height: 1.4;
	color: #333;
	background: #f7f8fa;
	border-radius: 10rpx;
}
</style>
