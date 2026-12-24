<template>
	<view class="delivery-templates">
		<view class="page-tip">
			<text class="tip-title">配送说明</text>
			<text class="tip-text">运费模板仅对快递、快运、物流、跑腿配送方式生效</text>
		</view>

		<view class="settings-card rule-row" @tap="goToShippingRule">
			<view class="row-content">
				<text class="row-title">运费规则</text>
				<text class="row-desc">多商品订单的运费计算方式</text>
			</view>
			<view class="row-right">
				<text class="row-value">{{ shippingRuleLabel }}</text>
				<text class="arrow">›</text>
			</view>
		</view>

		<view class="section-header">
			<text class="section-title">运费模板</text>
			<text class="section-count">共 {{ templates.length }} 个</text>
		</view>

		<view v-if="isTemplatesLoading && templates.length === 0" class="template-list">
			<view v-for="item in 2" :key="item" class="skeleton-card">
				<view class="skeleton-line skeleton-line--long"></view>
				<view class="skeleton-line skeleton-line--short"></view>
			</view>
		</view>

		<view v-else-if="templates.length === 0" class="empty-state">
			<text class="empty-title">暂无运费模板</text>
			<text class="empty-desc">点击下方按钮创建运费模板</text>
		</view>

		<view v-else class="template-list">
			<view v-for="template in templates" :key="template.id" class="template-card">
				<view class="template-head">
					<text class="template-name">{{ template.name || '未命名模板' }}</text>
					<text v-if="template.isDefault" class="default-tag">默认</text>
				</view>
				<view class="template-detail">
					<text class="detail-label">计费方式</text>
					<text class="detail-value">{{ getTemplateTypeLabel(template) }}</text>
				</view>
				<view class="template-detail">
					<text class="detail-label">默认运费</text>
					<text class="detail-value detail-value--price">{{ getTemplateFee(template) }}</text>
					<text class="detail-desc">{{ getTemplateDesc(template) }}</text>
				</view>
				<view class="template-actions">
					<text
						v-if="!template.isDefault"
						class="default-action"
						@tap="setAsDefault(template)"
					>设为默认</text>
					<text
						v-if="!template.isDefault"
						class="delete-action"
						@tap="deleteTemplate(template)"
					>删除</text>
					<text v-else class="default-locked">默认不可删</text>
					<view class="edit-action" @tap="editTemplate(template)">
						<text>编辑</text><text class="arrow">›</text>
					</view>
				</view>
			</view>
		</view>

		<view class="footer">
			<view class="add-btn" @tap="createTemplate">新建运费模板</view>
		</view>
	</view>
</template>

<script>
	import { getDeliveryTemplates, deleteDeliveryTemplate, setDefaultDeliveryTemplate, getShippingRule } from '@/api/deliveryTemplate.js';

	export default {
		data() {
			return {
				templates: [],
				isTemplatesLoading: false,
				shippingRuleLabel: '叠加运费',
				isShippingRulePrefetching: false
			};
		},
		onShow() {
			this.loadTemplates();
			this.prefetchShippingRule();
		},
		methods: {
			async loadTemplates() {
				this.isTemplatesLoading = this.templates.length === 0;
				try {
					const result = await getDeliveryTemplates();
					if (result && result.success) {
						this.templates = result.data || [];
					} else {
						this.$u.toast((result && result.message) || '加载失败');
					}
				} catch (error) {
					console.error('加载运费模板失败:', error);
					this.$u.toast('加载失败');
				} finally {
					this.isTemplatesLoading = false;
				}
			},
			getShippingRuleLabel(stackRule) {
				return stackRule === 'single' ? '取最高运费' : '叠加运费';
			},
			async prefetchShippingRule() {
				const cachedRule = uni.getStorageSync('shippingRule');
				if (cachedRule) this.shippingRuleLabel = this.getShippingRuleLabel(cachedRule);
				if (this.isShippingRulePrefetching) return;
				this.isShippingRulePrefetching = true;
				try {
					// 预取结果会被规则页复用，用户点击后无需重新等待相同请求。
					const result = await getShippingRule();
					if (result && result.success && result.data) {
						const stackRule = result.data.stackRule || 'stack';
						uni.setStorageSync('shippingRule', stackRule);
						this.shippingRuleLabel = this.getShippingRuleLabel(stackRule);
					}
				} catch (error) {
					console.warn('预取运费规则失败:', error);
				} finally {
					this.isShippingRulePrefetching = false;
				}
			},
			getTemplateTypeLabel(template) {
				const labels = {
					free: '包邮',
					fixed: '固定运费',
					byWeight: '按重量计费',
					byQuantity: '按件数计费',
					piece: '按件数计费' // 兼容历史数据（旧版创建时写死 piece）
				};
				return labels[template && template.type] || '未设置';
			},
			getTemplateFee(template) {
				if (!template) return '--';
				if (template.type === 'free') return '包邮';
				if (template.type === 'fixed') return `¥${Number(template.fixedPrice || 0).toFixed(2)}`;
				return '阶梯计费';
			},
			getTemplateDesc(template) {
				switch (template && template.type) {
					case 'fixed': return '按固定金额收取';
					case 'free': return '订单免运费';
					case 'byWeight': return '按商品重量计算';
					case 'byQuantity': return '按商品数量计算';
					default: return '';
				}
			},
			goToShippingRule() {
				uni.navigateTo({ url: '/subpages/mine/settings/shippingRule' });
			},
			createTemplate() {
				uni.navigateTo({ url: '/subpages/mine/settings/editDeliveryTemplate' });
			},
			editTemplate(template) {
				if (!template || !template.id) return;
				uni.navigateTo({ url: `/subpages/mine/settings/editDeliveryTemplate?id=${template.id}` });
			},
			async setAsDefault(template) {
				if (!template || !template.id) return;
				try {
					uni.showLoading({ title: '设置中...' });
					const result = await setDefaultDeliveryTemplate(template.id);
					if (result && (result.success || result.code === 200)) {
						this.$u.toast('已设为默认');
						this.loadTemplates();
					} else {
						this.$u.toast((result && result.message) || '设置失败');
					}
				} catch (error) {
					console.error('设为默认失败:', error);
					this.$u.toast('设置失败');
				} finally {
					uni.hideLoading();
				}
			},
			deleteTemplate(template) {
				if (!template || !template.id) return;
				if (template.isDefault) {
					this.$u.toast('默认运费模板不可删除');
					return;
				}
				uni.showModal({
					title: '确认删除',
					content: '确定要删除这个运费模板吗？',
					success: async (res) => {
						if (!res.confirm) return;
						try {
							uni.showLoading({ title: '删除中...' });
							const result = await deleteDeliveryTemplate(template.id);
							if (result && (result.success || result.code === 200)) {
								this.$u.toast('删除成功');
								this.loadTemplates();
							} else {
								this.$u.toast((result && (result.message || result.msg)) || '删除失败');
							}
						} catch (error) {
							console.error('删除运费模板失败:', error);
							this.$u.toast('删除失败');
						} finally {
							uni.hideLoading();
						}
					}
				});
			}
		}
	};
</script>

<style>
	.delivery-templates {
		--delivery-primary: var(--app-accent, #3576f5);
		--delivery-primary-strong: var(--app-accent-strong, #2158d8);
		--delivery-primary-light: rgba(53, 118, 245, 0.1);
		min-height: 100vh;
		padding: 24rpx 24rpx calc(152rpx + env(safe-area-inset-bottom));
		box-sizing: border-box;
		background: #f6f6f6;
		font-family: "PingFang SC", "Microsoft YaHei", sans-serif;
	}

	.page-tip {
		display: flex;
		align-items: baseline;
		padding: 2rpx 6rpx 26rpx;
	}

	.tip-title {
		flex-shrink: 0;
		margin-right: 16rpx;
		font-size: 28rpx;
		font-weight: 600;
		color: #303030;
	}

	.tip-text {
		font-size: 23rpx;
		line-height: 1.5;
		color: #919191;
	}

	.settings-card,
	.template-card,
	.skeleton-card,
	.empty-state {
		border-radius: 14rpx;
		background: #fff;
	}

	.rule-row {
		display: flex;
		align-items: center;
		justify-content: space-between;
		min-height: 112rpx;
		padding: 24rpx;
		box-sizing: border-box;
	}

	.row-content {
		flex: 1;
		min-width: 0;
	}

	.row-title {
		display: block;
		font-size: 29rpx;
		font-weight: 600;
		color: #303030;
	}

	.row-desc {
		display: block;
		margin-top: 8rpx;
		font-size: 23rpx;
		color: #999;
	}

	.row-right {
		display: flex;
		align-items: center;
		margin-left: 18rpx;
	}

	.row-value {
		font-size: 25rpx;
		color: var(--delivery-primary);
	}

	.arrow {
		margin-left: 10rpx;
		font-size: 34rpx;
		font-weight: 300;
		line-height: 1;
		color: #b5b5b5;
	}

	.section-header {
		display: flex;
		align-items: center;
		justify-content: space-between;
		margin: 34rpx 6rpx 16rpx;
	}

	.section-title {
		font-size: 29rpx;
		font-weight: 600;
		color: #303030;
	}

	.section-count {
		font-size: 23rpx;
		color: #999;
	}

	.template-card {
		margin-bottom: 16rpx;
		overflow: hidden;
	}

	.template-head {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 24rpx 24rpx 20rpx;
	}

	.template-name {
		overflow: hidden;
		font-size: 29rpx;
		font-weight: 600;
		text-overflow: ellipsis;
		white-space: nowrap;
		color: #303030;
	}

	.default-tag {
		margin-left: 16rpx;
		padding: 4rpx 10rpx;
		border-radius: 6rpx;
		background: var(--delivery-primary-light);
		font-size: 20rpx;
		color: var(--delivery-primary);
	}

	.template-detail {
		display: flex;
		align-items: center;
		padding: 0 24rpx 16rpx;
	}

	.detail-label {
		width: 120rpx;
		font-size: 23rpx;
		color: #999;
	}

	.detail-value {
		font-size: 24rpx;
		color: #555;
	}

	.detail-value--price {
		font-size: 27rpx;
		font-weight: 600;
		color: var(--delivery-primary-strong);
	}

	.detail-desc {
		margin-left: 12rpx;
		font-size: 22rpx;
		color: #aaa;
	}

	.template-actions {
		display: flex;
		align-items: center;
		justify-content: flex-end;
		height: 70rpx;
		padding: 0 24rpx;
		border-top: 1rpx solid #f3f3f3;
	}

	.delete-action,
	.default-action,
	.default-locked,
	.edit-action {
		display: flex;
		align-items: center;
		font-size: 24rpx;
	}

	.default-action {
		margin-right: 24rpx;
		color: var(--delivery-primary);
	}

	.default-locked {
		margin-right: 24rpx;
		color: #999;
	}

	.delete-action {
		margin-right: 30rpx;
		color: #dd524d;
	}

	.edit-action {
		font-weight: 500;
		color: var(--delivery-primary);
	}

	.edit-action .arrow {
		font-size: 30rpx;
		color: var(--delivery-primary);
	}

	.empty-state {
		display: flex;
		flex-direction: column;
		align-items: center;
		padding: 90rpx 24rpx;
	}

	.empty-title {
		font-size: 28rpx;
		font-weight: 500;
		color: #666;
	}

	.empty-desc {
		margin-top: 14rpx;
		font-size: 23rpx;
		color: #aaa;
	}

	.skeleton-card {
		margin-bottom: 16rpx;
		padding: 26rpx 24rpx;
	}

	.skeleton-line {
		height: 18rpx;
		border-radius: 9rpx;
		background: #f0f0f0;
	}

	.skeleton-line--long { width: 54%; }
	.skeleton-line--short { width: 34%; margin-top: 24rpx; }

	.footer {
		position: fixed;
		bottom: 0;
		left: 0;
		right: 0;
		padding: 18rpx 24rpx calc(18rpx + env(safe-area-inset-bottom));
		border-top: 1rpx solid #ededed;
		background: #fff;
	}

	.add-btn {
		display: flex;
		align-items: center;
		justify-content: center;
		height: 84rpx;
		border-radius: 12rpx;
		background: var(--delivery-primary);
		font-size: 29rpx;
		font-weight: 500;
		color: #fff;
	}
</style>
