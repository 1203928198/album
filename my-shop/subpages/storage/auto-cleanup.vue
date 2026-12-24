<template>
	<view class="auto-cleanup-container">
		<!-- 设置项 -->
		<view class="settings-section">
			<view class="setting-item checkbox-item" @click="toggleAutoCleanup">
				<view class="checkbox-wrap">
					<u-icon v-if="autoCleanupEnabled" name="checkmark-circle-fill" size="40" color="#5B86E5"></u-icon>
					<view v-else class="unchecked-circle"></view>
				</view>
				<text class="setting-label">自动清理（开启后每3天自动清理1次）</text>
			</view>

			<view class="setting-item" @click="navigateToExcludeProducts">
				<text class="setting-label">不允许清理的图文</text>
				<view class="setting-right">
					<text class="setting-value">{{ excludeCount }}个商品</text>
					<u-icon name="arrow-right" size="28" color="#999"></u-icon>
				</view>
			</view>
		</view>

		<!-- 定时清理类别可通过标题行展开或收起 -->
		<view class="settings-section">
			<view class="setting-item category-selector" @click="toggleCategoryList">
				<view class="category-summary">
					<text class="setting-label">定时清理内容</text>
					<text class="category-note">已选 {{ enabledCategories.length }} 类</text>
				</view>
				<view class="setting-right">
					<u-icon :name="categoryListExpanded ? 'arrow-up' : 'arrow-down'" size="28" color="#999"></u-icon>
				</view>
			</view>
			<view v-if="categoryListExpanded">
				<view
					class="setting-item checkbox-item"
					v-for="cat in categoryOptions"
					:key="cat.key"
					@click="toggleCategory(cat.key)"
				>
					<view class="checkbox-wrap">
						<u-icon v-if="isEnabled(cat.key)" name="checkmark-circle-fill" size="40" color="#5B86E5"></u-icon>
						<view v-else class="unchecked-circle"></view>
					</view>
					<view class="category-main">
						<text class="setting-label">{{ cat.label }}</text>
						<text class="category-note">{{ cat.note }}</text>
					</view>
				</view>
			</view>
		</view>

		<!-- 清理动作 -->
		<view class="cleanup-btn-wrap">
			<view class="cleanup-btn" @click="oneClickCleanup">
				<text>一键清理</text>
			</view>
			<view class="cleanup-tip">
				<text>仅清理上方勾选的内容，清理项将进入回收站</text>
			</view>
		</view>

	</view>
</template>

<script>
import { getAutoCleanupConfig, saveAutoCleanupConfig, executeCategoryCleanup } from '@/api/storage.js'

export default {
	data() {
		return {
			autoCleanupEnabled: false,
			excludeProductIds: [],
			excludeCount: 0,
			enabledCategories: [],
			categoryListExpanded: true,
			categoryOptions: [
				{ key: 'orphan', label: '孤立图文', note: '未关联任何商品的图片' },
				{ key: 'duplicate', label: '重复图文', note: '内容相同或高度相似的重复图片' },
				{ key: 'has_video', label: '含视频内容', note: '商品中的视频文件' },
				{ key: 'upstream_delisted', label: '上游已下架内容', note: '转存商品的上游已下架' },
				{ key: 'no_view', label: '近6个月无浏览内容', note: '超过6个月无人浏览的商品图片' }
			]
		}
	},
	onLoad() {
		this.loadData()
		// 监听排除商品返回事件
		uni.$on('excludeProductsSelected', (data) => {
			if (data && data.productIds) {
				this.excludeProductIds = data.productIds
				this.excludeCount = data.productIds.length
				this.saveConfig()
			}
		})
	},
	onShow() {
		// 非首次显示时（从保护商品等页面返回），重新拉取配置
		if (this._hasLoaded) {
			this.loadData()
		}
		this._hasLoaded = true
	},
	onUnload() {
		uni.$off('excludeProductsSelected')
	},
	methods: {
		async loadData() {
			uni.showLoading({ title: '加载中...' })
			try {
				const configRes = await getAutoCleanupConfig()
				if (configRes.code === 200 && configRes.data) {
					const config = configRes.data
					this.autoCleanupEnabled = config.enabled || false
					this.enabledCategories = config.cleanupCategories || []
					this.excludeProductIds = config.excludeProductIds || []
					this.excludeCount = this.excludeProductIds.length
				}
			} catch (e) {
				console.error('加载失败:', e)
			} finally {
				uni.hideLoading()
			}
		},

		isEnabled(key) {
			return this.enabledCategories.indexOf(key) !== -1
		},

		toggleCategoryList() {
			this.categoryListExpanded = !this.categoryListExpanded
		},

		navigateToExcludeProducts() {
			uni.navigateTo({
				url: `/subpages/storage/exclude-products?selected=${JSON.stringify(this.excludeProductIds)}`
			})
		},

		toggleCategory(key) {
			const index = this.enabledCategories.indexOf(key)
			if (index === -1) {
				this.enabledCategories.push(key)
			} else {
				this.enabledCategories.splice(index, 1)
			}
			this.saveConfig()
		},

		async toggleAutoCleanup() {
			if (!this.autoCleanupEnabled && this.enabledCategories.length === 0) {
				uni.showToast({ title: '请先勾选要定时清理的内容', icon: 'none' })
				return
			}
			this.autoCleanupEnabled = !this.autoCleanupEnabled
			await this.saveConfig()
		},

		async saveConfig() {
			try {
				await saveAutoCleanupConfig({
					enabled: this.autoCleanupEnabled,
					cleanupCategories: this.enabledCategories,
					noViewMonths: 6,
					excludeProductIds: this.excludeProductIds
				})
			} catch (e) {
				console.error('保存配置失败:', e)
			}
		},

		async oneClickCleanup() {
			if (this.enabledCategories.length === 0) {
				uni.showToast({ title: '请先勾选要清理的内容', icon: 'none' })
				return
			}
			const labels = this.categoryOptions
				.filter(cat => this.isEnabled(cat.key))
				.map(cat => cat.label)
				.join('、')
			uni.showModal({
				title: '确认一键清理',
				content: `将清理：${labels}（排除${this.excludeCount}个保护商品），清理项进入回收站，确定吗？`,
				confirmText: '确认清理',
				confirmColor: '#ff3b30',
				success: async (res) => {
					if (res.confirm) {
						uni.showLoading({ title: '清理中...' })
						try {
							const result = await executeCategoryCleanup({
								cleanupCategories: this.enabledCategories,
								noViewMonths: 6,
								excludeProductIds: this.excludeProductIds
							})
							uni.hideLoading()
							if (result.code === 200) {
								const data = result.data
								uni.showModal({
									title: '清理完成',
									content: `成功清理 ${data.cleanedCount} 项，释放 ${data.cleanedDisplay}，已移入回收站`,
									showCancel: false,
									success: () => {
										this.loadData()
									}
								})
							} else {
								uni.showToast({ title: result.msg || '清理失败', icon: 'none' })
							}
						} catch (e) {
							uni.hideLoading()
							uni.showToast({ title: '清理失败', icon: 'none' })
						}
					}
				}
			})
		}
	}
}
</script>

<style lang="scss" scoped>
.auto-cleanup-container {
	min-height: 100vh;
	background: #f5f5f5;
}

.settings-section {
	margin: 20rpx;
	background: #fff;
	border-radius: 20rpx;
	overflow: hidden;

	.section-header {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 24rpx 30rpx 0;

		.section-title {
			font-size: 30rpx;
			font-weight: 600;
			color: #333;
		}

		.section-note {
			font-size: 22rpx;
			color: #999;
		}
	}

	.setting-item {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 30rpx;
		border-bottom: 1rpx solid #f0f0f0;

		&:last-child {
			border-bottom: none;
		}

		.setting-label {
			font-size: 30rpx;
			color: #333;
		}

		.setting-right {
			display: flex;
			align-items: center;

			.setting-value {
				font-size: 28rpx;
				color: #999;
				margin-right: 8rpx;
			}
		}

		&.checkbox-item {
			justify-content: flex-start;

			.checkbox-wrap {
				margin-right: 16rpx;

				.unchecked-circle {
					width: 36rpx;
					height: 36rpx;
					border-radius: 50%;
					border: 3rpx solid #ccc;
					box-sizing: border-box;
				}
			}

			.category-main {
				display: flex;
				flex-direction: column;
				flex: 1;

				.category-note {
					margin-top: 6rpx;
					font-size: 22rpx;
					color: #999;
				}
			}
		}
	}
}

.category-selector {
	.category-summary {
		display: flex;
		flex-direction: column;

		.category-note {
			margin-top: 6rpx;
			font-size: 22rpx;
			color: #999;
		}
	}
}

.cleanup-btn-wrap {
	padding: 40rpx 20rpx;
	padding-bottom: calc(40rpx + env(safe-area-inset-bottom));

	.cleanup-btn {
		background: linear-gradient(135deg, #36D1DC 0%, #5B86E5 100%);
		color: #fff;
		font-size: 32rpx;
		font-weight: 600;
		text-align: center;
		padding: 28rpx 0;
		border-radius: 48rpx;
	}

	.cleanup-tip {
		margin-top: 16rpx;
		text-align: center;
		font-size: 22rpx;
		color: #999;
	}
}

</style>
