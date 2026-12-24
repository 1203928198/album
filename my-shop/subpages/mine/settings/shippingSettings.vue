<template>
	<view class="shipping-settings">
		<view class="page-tip">
			<text class="tip-text">快递 / 自提开关与下单提示在此统一配置，运费金额仍在「运费模板」中维护</text>
		</view>

		<view class="settings-card">
			<view class="card-title">配送方式</view>
			<view class="toggle-row">
				<view class="toggle-info">
					<text class="toggle-label">支持快递</text>
					<text class="toggle-desc">快递 / 快运 / 物流 / 跑腿</text>
				</view>
				<switch :checked="expressEnabled === 1" color="#3576f5" @change="e => expressEnabled = e.detail.value ? 1 : 0" />
			</view>
			<view v-if="expressEnabled === 1" class="tip-block">
				<text class="tip-label">快递下单提示语</text>
				<textarea class="tip-textarea" v-model="expressOrderTip" placeholder="买家选快递结算时展示（可留空）" maxlength="200" />
				<view class="default-check" @click="defaultDeliveryType = 'express'">
					<view class="check-box" :class="{ checked: defaultDeliveryType === 'express' }"></view>
					<text>设为默认配送方式</text>
				</view>
			</view>

			<view class="toggle-row">
				<view class="toggle-info">
					<text class="toggle-label">支持自提</text>
					<text class="toggle-desc">开启后建议先维护提货点</text>
				</view>
				<switch :checked="pickupEnabled === 1" color="#3576f5" @change="e => pickupEnabled = e.detail.value ? 1 : 0" />
			</view>
			<view v-if="pickupEnabled === 1" class="tip-block">
				<text class="tip-label">自提下单提示语</text>
				<textarea class="tip-textarea" v-model="pickupOrderTip" placeholder="买家选自提结算时展示（可留空）" maxlength="200" />
				<view class="toggle-row nested">
					<view class="toggle-info">
						<text class="toggle-label">自提需填姓名手机号</text>
					</view>
					<switch :checked="pickupNeedContact === 1" color="#3576f5" @change="e => pickupNeedContact = e.detail.value ? 1 : 0" />
				</view>
				<view class="default-check" @click="defaultDeliveryType = 'pickup'">
					<view class="check-box" :class="{ checked: defaultDeliveryType === 'pickup' }"></view>
					<text>设为默认配送方式</text>
				</view>
			</view>
		</view>

		<view class="settings-card link-card" @click="goPickupPoints">
			<text class="row-title">提货点管理</text>
			<text class="row-desc">名称 / 地址 / 电话 / 营业时间</text>
			<text class="arrow">›</text>
		</view>

		<view class="settings-card link-card" @click="goDeliveryTemplates">
			<text class="row-title">运费模板</text>
			<text class="row-desc">默认模板、固定运费、指定地区</text>
			<text class="arrow">›</text>
		</view>

		<view class="footer">
			<view class="save-btn" @click="saveSettings">保存</view>
		</view>
	</view>
</template>

<script>
	import {
		getDeliveryTemplates,
		getTemplateWithAreas,
		updateDeliveryTemplate,
		createDeliveryTemplate,
		getShippingRule,
		saveShippingRule
	} from '@/api/deliveryTemplate.js';

	export default {
		data() {
			return {
				loading: false,
				templateId: null,
				templateSnapshot: null,
				expressEnabled: 1,
				pickupEnabled: 0,
				expressOrderTip: '',
				pickupOrderTip: '',
				pickupNeedContact: 0,
				defaultDeliveryType: 'express'
			};
		},
		onShow() {
			this.loadSettings();
		},
		methods: {
			/** 过滤误粘贴进提示语的日志/堆栈（曾出现 logback FileAppender 报错文案） */
			sanitizeOrderTip(raw) {
				const tip = raw == null ? '' : String(raw).trim();
				if (!tip) return '';
				const bad = /logback|FileAppender|SpringBoot|ht-backend|Exception|at\s+[\w.$]+\(|堆栈|根因：/i;
				if (bad.test(tip)) return '';
				return tip.length > 200 ? tip.slice(0, 200) : tip;
			},
			async loadSettings() {
				this.loading = true;
				try {
					const listRes = await getDeliveryTemplates();
					const list = (listRes && listRes.success && listRes.data) ? listRes.data : [];
					let target = list.find(t => t.isDefault) || list[0];
					if (!target) {
						// 无模板时先创建一个默认模板（固定运费 8 元）
						const created = await createDeliveryTemplate({
							name: '默认运费模板',
							type: 'fixed',
							fixedPrice: 8,
							isDefault: true,
							expressEnabled: true,
							pickupEnabled: false,
							shippingAreas: [{
								name: '',
								provinces: '',
								type: 'fixed',
								fixedPrice: 8,
								freeThreshold: 0,
								freeQuantity: 0,
								conditionFree: false
							}]
						});
						if (created && created.success && created.data) {
							this.templateId = created.data;
							target = { id: created.data };
						}
					}
					if (target && target.id) {
						this.templateId = target.id;
						const detail = await getTemplateWithAreas(target.id);
						if (detail && detail.success && detail.data) {
							const data = detail.data;
							this.templateSnapshot = data;
							this.expressEnabled = data.expressEnabled === 0 ? 0 : 1;
							this.pickupEnabled = data.pickupEnabled ? 1 : 0;
							this.expressOrderTip = this.sanitizeOrderTip(data.expressOrderTip);
							this.pickupOrderTip = this.sanitizeOrderTip(data.pickupOrderTip);
							this.pickupNeedContact = data.pickupNeedContact ? 1 : 0;
						}
					}
					// 默认配送方式存在 shipping 设置里（与叠加规则同表）
					try {
						const ruleRes = await getShippingRule();
						const dd = ruleRes && ruleRes.data && ruleRes.data.defaultDeliveryType;
						if (dd === 'pickup' || dd === 'express') {
							this.defaultDeliveryType = dd;
						}
					} catch (e) { /* ignore */ }
				} catch (e) {
					console.error('加载发货设置失败', e);
					this.$u.toast('加载失败');
				} finally {
					this.loading = false;
				}
			},
			async saveSettings() {
				if (!this.expressEnabled && !this.pickupEnabled) {
					this.$u.toast('请至少开启一种配送方式');
					return;
				}
				if (this.defaultDeliveryType === 'express' && this.expressEnabled !== 1) {
					this.defaultDeliveryType = this.pickupEnabled === 1 ? 'pickup' : 'express';
				}
				if (this.defaultDeliveryType === 'pickup' && this.pickupEnabled !== 1) {
					this.defaultDeliveryType = this.expressEnabled === 1 ? 'express' : 'pickup';
				}
				if (!this.templateId) {
					this.$u.toast('未找到运费模板');
					return;
				}
				try {
					uni.showLoading({ title: '保存中...' });
					const snap = this.templateSnapshot || {};
					const payload = {
						name: snap.name || '默认运费模板',
						type: snap.type || 'fixed',
						fixedPrice: snap.fixedPrice != null ? snap.fixedPrice : 8,
						isDefault: true,
						requireIdCard: !!snap.requireIdCard,
						notDeliveryAreas: snap.notDeliveryAreas || '',
						shippingAreas: snap.shippingAreas || [{
							name: '',
							provinces: '',
							type: 'fixed',
							fixedPrice: 8
						}],
						expressEnabled: this.expressEnabled === 1,
						pickupEnabled: this.pickupEnabled === 1,
						expressOrderTip: this.sanitizeOrderTip(this.expressOrderTip),
						pickupOrderTip: this.sanitizeOrderTip(this.pickupOrderTip),
						pickupNeedContact: this.pickupNeedContact === 1
					};
					const result = await updateDeliveryTemplate(this.templateId, payload);
					// 附带保存默认配送方式（不影响叠加规则）
					try {
						const ruleRes = await getShippingRule();
						const stackRule = (ruleRes && ruleRes.data && ruleRes.data.stackRule) || 'stack';
						await saveShippingRule({
							stackRule,
							defaultDeliveryType: this.defaultDeliveryType
						});
					} catch (e) { /* optional */ }
					if (result && result.success) {
						this.$u.toast('保存成功');
					} else {
						this.$u.toast((result && result.message) || '保存失败');
					}
				} catch (e) {
					console.error('保存发货设置失败', e);
					this.$u.toast('保存失败');
				} finally {
					uni.hideLoading();
				}
			},
			goPickupPoints() {
				uni.navigateTo({ url: '/subpages/mine/settings/pickupPoints' });
			},
			goDeliveryTemplates() {
				uni.navigateTo({ url: '/subpages/mine/settings/deliveryTemplates' });
			}
		}
	};
</script>

<style>
	.shipping-settings {
		min-height: 100vh;
		padding: 24rpx 24rpx calc(160rpx + env(safe-area-inset-bottom));
		box-sizing: border-box;
		background: #f6f6f6;
	}
	.page-tip {
		padding: 0 8rpx 20rpx;
	}
	.tip-text {
		font-size: 24rpx;
		color: #888;
		line-height: 1.5;
	}
	.settings-card {
		background: #fff;
		border-radius: 16rpx;
		padding: 8rpx 24rpx;
		margin-bottom: 20rpx;
	}
	.card-title {
		font-size: 28rpx;
		font-weight: 600;
		color: #333;
		padding: 20rpx 0 8rpx;
	}
	.toggle-row {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 22rpx 0;
		border-top: 1rpx solid #f2f2f2;
	}
	.toggle-row.nested {
		border-top: none;
		padding: 12rpx 0 0;
	}
	.toggle-info {
		flex: 1;
		min-width: 0;
		padding-right: 20rpx;
	}
	.toggle-label {
		display: block;
		font-size: 28rpx;
		color: #333;
	}
	.toggle-desc {
		display: block;
		margin-top: 6rpx;
		font-size: 22rpx;
		color: #999;
	}
	.tip-block {
		padding: 0 0 20rpx;
	}
	.tip-label {
		display: block;
		font-size: 24rpx;
		color: #666;
		margin-bottom: 10rpx;
	}
	.tip-textarea {
		width: 100%;
		min-height: 120rpx;
		padding: 16rpx;
		box-sizing: border-box;
		background: #f7f8fa;
		border-radius: 12rpx;
		font-size: 26rpx;
		color: #333;
	}
	.default-check {
		display: flex;
		align-items: center;
		gap: 12rpx;
		margin-top: 16rpx;
		font-size: 24rpx;
		color: #555;
	}
	.check-box {
		width: 28rpx;
		height: 28rpx;
		border-radius: 50%;
		border: 2rpx solid #ccc;
		box-sizing: border-box;
	}
	.check-box.checked {
		border-color: #3576f5;
		background: #3576f5;
		box-shadow: inset 0 0 0 6rpx #fff;
	}
	.link-card {
		display: flex;
		align-items: center;
		padding: 28rpx 24rpx;
	}
	.row-title {
		font-size: 28rpx;
		color: #333;
		margin-right: 16rpx;
	}
	.row-desc {
		flex: 1;
		font-size: 22rpx;
		color: #999;
	}
	.arrow {
		color: #bbb;
		font-size: 32rpx;
	}
	.footer {
		position: fixed;
		left: 0;
		right: 0;
		bottom: 0;
		padding: 20rpx 24rpx calc(20rpx + env(safe-area-inset-bottom));
		background: #fff;
		box-shadow: 0 -4rpx 20rpx rgba(0,0,0,0.04);
	}
	.save-btn {
		height: 84rpx;
		line-height: 84rpx;
		text-align: center;
		border-radius: 42rpx;
		background: linear-gradient(135deg, #3576f5, #2158d8);
		color: #fff;
		font-size: 30rpx;
	}
</style>
