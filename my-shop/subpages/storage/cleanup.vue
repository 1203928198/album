<template>
	<view class="cleanup-container">
		<!-- 存储空间概览：进入清理页先看到已用/总量与可清理量，再往下按类别清理 -->
		<view class="storage-overview" v-if="overview">
			<view class="overview-header">
				<view class="used-info">
					<text class="used-label">已用空间</text>
					<view class="used-value">
						<text class="used-num">{{ overview.usedDisplay }}</text>
						<text class="total-num"> / {{ overview.totalDisplay }}</text>
					</view>
				</view>
				<view class="package-info">
					<view class="upgrade-btn" @click="navigateToUpgrade">
						<text>升级</text>
					</view>
				</view>
			</view>

			<!-- 进度条 -->
			<view class="progress-bar">
				<view class="progress-fill" :style="{ width: progressWidth }"></view>
			</view>

			<!-- 存储描述 -->
			<view class="storage-desc" v-if="overview.storageDescription">
				<text>{{ overview.storageDescription }}</text>
			</view>

			<!-- 到期日期 -->
			<view class="expire-info" v-if="overview.expireDate">
				<text>升级包到期：{{ overview.expireDate }}</text>
			</view>

			<!-- 空间分析 -->
			<view class="space-analysis">
				<view class="analysis-item">
					<view class="dot cleanable"></view>
					<text class="analysis-label">可清理</text>
					<text class="analysis-value">{{ overview.cleanableDisplay }}</text>
				</view>
			</view>
		</view>

		<!-- 底部 Tab -->
		<view class="bottom-tabs">
			<view class="tab-item" :class="{ active: currentTab === 'faq' }" @click="switchTab('faq')">
				<text>常见问题</text>
			</view>
			<view class="tab-item" :class="{ active: currentTab === 'manual' }" @click="switchTab('manual')">
				<text>手动清理</text>
			</view>
			<view class="tab-item" :class="{ active: currentTab === 'recycle' }" @click="switchTab('recycle')">
				<text>回收站</text>
			</view>
		</view>

		<!-- 清理分类列表 -->
		<view class="cleanup-categories" v-if="currentTab === 'manual'">
			<view class="section-title">清理释放空间</view>

			<!-- 保留原一键清理能力，统一放在清理页，不再挤在云空间主页容量卡上。 -->
			<view class="quick-clean-entry" @click="openQuickClean">
				<view class="quick-clean-entry__text">
					<text class="quick-clean-entry__title">一键清理</text>
					<text class="quick-clean-entry__desc">按类别批量清理，清理项进入回收站</text>
				</view>
				<u-icon name="arrow-right" size="28" color="#5B86E5"></u-icon>
			</view>

			<!-- 自动清理入口（固定第一行） -->
			<view class="category-item auto-cleanup-entry" @click="navigateToAutoCleanup">
				<view class="category-icon" style="background: #fff3e0;">
					<u-icon name="setting" size="40" color="#ff9500"></u-icon>
				</view>
				<view class="category-info">
					<view class="category-name">自动清理设置</view>
					<view class="category-note" v-if="autoCleanupEnabled && autoCleanupCategoryCount > 0">已开启 · 定时清理{{ autoCleanupCategoryCount }}类内容</view>
					<view class="category-note" v-else-if="autoCleanupEnabled">已开启 · 未选择清理内容</view>
					<view class="category-note" v-else>未开启</view>
				</view>
				<view class="category-stats">
					<text class="go-cleanup-btn">设置</text>
					<u-icon name="arrow-right" size="28" color="#999"></u-icon>
				</view>
			</view>

			<view
				class="category-item"
				v-for="(item, index) in categories"
				:key="index"
				@click="navigateToList(item)"
			>
				<view class="category-icon">
					<u-icon :name="getIconName(item.icon)" size="40" :color="getIconColor(item.icon)"></u-icon>
				</view>
				<view class="category-info">
					<view class="category-name">{{ item.categoryName }}</view>
					<view class="category-note" v-if="item.note">{{ item.note }}</view>
				</view>
				<view class="category-stats">
					<text class="file-count" v-if="item.fileCount > 0">{{ item.fileCount }}项</text>
					<text class="size-display">{{ item.sizeDisplay }}</text>
					<u-icon name="arrow-right" size="28" color="#999"></u-icon>
				</view>
			</view>

			<!-- 空状态 -->
			<view class="empty-state" v-if="categories.length === 0 && !loading">
				<u-icon name="empty-list" size="80" color="#ccc"></u-icon>
				<text class="empty-text">暂无可清理项目</text>
			</view>
		</view>

		<!-- 一键清理面板（勾选类别后按类批量清理，清理项进回收站） -->
		<view class="quick-clean-mask" v-if="quickCleanVisible" @click="closeQuickClean">
			<view class="quick-clean-panel" @click.stop>
				<view class="qc-header">
					<text class="qc-title">一键清理</text>
					<text class="qc-sub">按类别批量清理，清理项会先进入回收站</text>
				</view>

				<view
					class="qc-item"
					v-for="opt in quickCleanOptions"
					:key="opt.key"
					@click="toggleQuickCleanCategory(opt.key)"
				>
					<view class="qc-checkbox">
						<u-icon v-if="isQuickCleanSelected(opt.key)" name="checkmark-circle-fill" size="40" color="#5B86E5"></u-icon>
						<view v-else class="unchecked-circle"></view>
					</view>
					<view class="qc-info">
						<text class="qc-name">{{ opt.label }}</text>
						<text class="qc-note">{{ opt.fileCount > 0 ? '可清理' + opt.fileCount + '项/' + opt.sizeDisplay : '暂无可清理项' }}</text>
					</view>
				</view>

				<view class="qc-hint">
					<text>已排除 {{ excludeCount }} 个不允许清理的商品；商品图片、转存商品、搬家商品请逐类手动清理</text>
				</view>

				<view class="qc-actions">
					<view class="qc-cancel" @click="closeQuickClean">取消</view>
					<view class="qc-confirm" @click="doQuickClean">
						<text>{{ quickCleaning ? '清理中...' : '确认清理' }}</text>
					</view>
				</view>
			</view>
		</view>

		</view>
</template>

<script>
import { getStorageOverview, getCleanupCategories, getAutoCleanupConfig, executeCategoryCleanup } from '@/api/storage.js'

// 一键清理支持的类别：与后端 /storage/cleanup/by-categories 同口径（不含图文、商品图片/转存/搬家）
// key 为接口入参，statKey 为 /storage/cleanup/categories 的统计字段
const QUICK_CLEAN_CATEGORIES = [
	{ key: 'orphan', statKey: 'orphan', label: '孤立图片' },
	{ key: 'duplicate', statKey: 'duplicate', label: '重复图片' },
	{ key: 'has_video', statKey: 'has_video', label: '含视频的' },
	{ key: 'upstream_delisted', statKey: 'upstream_delisted', label: '上游已下架的' },
	{ key: 'no_view', statKey: 'no_view_6months', label: '近6个月无浏览的' }
]

export default {
	data() {
		return {
			loading: false,
			overview: null,
			categories: [],
			autoCleanupEnabled: false,
			autoCleanupCategoryCount: 0,
			currentTab: 'manual',
			// 一键清理：选中项默认取定时清理已配置的类别，未配置时全选
			quickCleanVisible: false,
			quickCleanSelected: [],
			quickCleaning: false,
			autoCleanupCategories: [],
			excludeProductIds: [],
			excludeCount: 0
		}
	},
	computed: {
		progressWidth() {
			if (!this.overview || !this.overview.usagePercent) return '0%'
			return Math.min(this.overview.usagePercent, 100) + '%'
		},
		quickCleanOptions() {
			const stats = {}
			;(this.categories || []).forEach(item => {
				stats[item.categoryType] = item
			})
			return QUICK_CLEAN_CATEGORIES.map(opt => {
				const stat = stats[opt.statKey]
				const fileCount = stat && stat.fileCount > 0 ? stat.fileCount : 0
				return {
					key: opt.key,
					label: opt.label,
					fileCount,
					sizeDisplay: fileCount > 0 ? stat.sizeDisplay : ''
				}
			})
		}
	},
	onShow() {
		this.loadData()
	},
	methods: {
		async loadData() {
			this.loading = true
			uni.showLoading({ title: '加载中...' })
			try {
				// 三个接口互相独立，任意一个失败（尤其首次进页面时聚合还在算）
				// 都不能把顶部「已用空间」整块打掉，因此各自 catch
				const [overviewRes, categoriesRes, configRes] = await Promise.all([
					getStorageOverview().catch(() => null),
					getCleanupCategories().catch(() => null),
					getAutoCleanupConfig().catch(() => null)
				])

				if (overviewRes && overviewRes.code === 200) {
					this.overview = overviewRes.data
				}
				if (categoriesRes && categoriesRes.code === 200) {
					// 保留既有分类清理清单，旧「X个月前的图文」能力仍由自动清理设置管理。
					this.categories = (categoriesRes.data || []).filter(item => {
						return !/^\d+个月前的图文$/.test(item.categoryName)
					})
				}
				if (configRes && configRes.code === 200 && configRes.data) {
					this.autoCleanupEnabled = configRes.data.enabled || false
					this.autoCleanupCategories = configRes.data.cleanupCategories || []
					this.autoCleanupCategoryCount = this.autoCleanupCategories.length
					this.excludeProductIds = configRes.data.excludeProductIds || []
					this.excludeCount = this.excludeProductIds.length
				}
			} catch (e) {
				console.error('加载清理分类失败:', e)
				uni.showToast({ title: '加载失败', icon: 'none' })
			} finally {
				this.loading = false
				uni.hideLoading()
			}
		},


		getIconName(icon) {
			const iconMap = {
				'clock': 'clock',
				'archive': 'file-text',
				'unlink': 'photo',
				'copy': 'grid',
				'video': 'play-circle',
				'cloud-download': 'download',
				'eye-off': 'eye',
				'share': 'share',
				'reload': 'reload',
				'setting': 'setting'
			}
			return iconMap[icon] || 'file-text'
		},

		getIconColor(icon) {
			const colorMap = {
				'clock': '#ff9500',
				'archive': '#34c759',
				'unlink': '#ff3b30',
				'copy': '#007aff',
				'video': '#5856d6',
				'cloud-download': '#ff6b6b',
				'eye-off': '#8e8e93',
				'share': '#007aff',
				'reload': '#34c759',
				'setting': '#ff9500'
			}
			return colorMap[icon] || '#666'
		},

		navigateToList(item) {
			if (item.fileCount <= 0) {
				uni.showToast({
					title: '暂无可清理项目',
					icon: 'none'
				})
				return
			}
			uni.navigateTo({
				url: `/subpages/user/cleanup-list?categoryType=${item.categoryType}&categoryName=${encodeURIComponent(item.categoryName)}`
			})
		},

		// 打开一键清理面板：默认勾选定时清理已配置的类别，未配置时全选
		openQuickClean() {
			const saved = (this.autoCleanupCategories || []).filter(key => {
				return QUICK_CLEAN_CATEGORIES.some(opt => opt.key === key)
			})
			this.quickCleanSelected = saved.length ? saved.slice() : QUICK_CLEAN_CATEGORIES.map(opt => opt.key)
			this.quickCleanVisible = true
		},

		closeQuickClean() {
			if (this.quickCleaning) return
			this.quickCleanVisible = false
		},

		isQuickCleanSelected(key) {
			return this.quickCleanSelected.indexOf(key) !== -1
		},

		toggleQuickCleanCategory(key) {
			if (this.quickCleaning) return
			const index = this.quickCleanSelected.indexOf(key)
			if (index === -1) {
				this.quickCleanSelected.push(key)
			} else {
				this.quickCleanSelected.splice(index, 1)
			}
		},

		doQuickClean() {
			if (this.quickCleaning) return
			if (this.quickCleanSelected.length === 0) {
				uni.showToast({ title: '请先勾选要清理的内容', icon: 'none' })
				return
			}
			const labels = this.quickCleanOptions
				.filter(opt => this.isQuickCleanSelected(opt.key))
				.map(opt => opt.label)
				.join('、')
			uni.showModal({
				title: '确认一键清理',
				content: `将清理：${labels}（排除${this.excludeCount}个不允许清理的商品），清理项进入回收站，确定吗？`,
				confirmText: '确认清理',
				confirmColor: '#ff3b30',
				success: async (res) => {
					if (!res.confirm) return
					this.quickCleaning = true
					try {
						const result = await executeCategoryCleanup({
							cleanupCategories: this.quickCleanSelected.slice(),
							noViewMonths: 6,
							excludeProductIds: this.excludeProductIds
						})
						if (result && result.code === 200) {
							const data = result.data || {}
							this.quickCleanVisible = false
							uni.showModal({
								title: '清理完成',
								content: `成功清理 ${data.cleanedCount || 0} 项，释放 ${data.cleanedDisplay || '0B'}，已移入回收站`,
								showCancel: false,
								success: () => {
									this.loadData()
								}
							})
						} else {
							uni.showToast({ title: (result && result.msg) || '清理失败', icon: 'none' })
						}
					} catch (e) {
						console.error('一键清理失败:', e)
						uni.showToast({ title: '清理失败', icon: 'none' })
					} finally {
						this.quickCleaning = false
					}
				}
			})
		},


		navigateToUpgrade() {
			uni.navigateTo({
				url: '/subpages/storage/buy-storage'
			})
		},

		navigateToAutoCleanup() {
			uni.navigateTo({
				url: '/subpages/storage/auto-cleanup'
			})
		},

		switchTab(tab) {
			if (tab === 'faq') {
				uni.navigateTo({ url: '/subpages/storage/faq' })
				return
			} else if (tab === 'recycle') {
				uni.navigateTo({ url: '/subpages/storage/recycle-bin' })
				return
			}
			this.currentTab = tab
		}
	}
}
</script>

<style lang="scss" scoped>
.cleanup-container {
	min-height: 100vh;
	background: #f5f5f5;
}

.storage-overview {
	margin: 20rpx;
	padding: 30rpx;
	background: linear-gradient(135deg, #36D1DC 0%, #5B86E5 100%);
	border-radius: 20rpx;
	color: #fff;

	.overview-header {
		display: flex;
		justify-content: space-between;
		align-items: flex-start;
		margin-bottom: 30rpx;

		.used-info {
			.used-label {
				font-size: 24rpx;
				opacity: 0.8;
			}
			.used-value {
				margin-top: 10rpx;
				.used-num {
					font-size: 48rpx;
					font-weight: bold;
				}
				.total-num {
					font-size: 28rpx;
					opacity: 0.8;
				}
			}
		}

		.package-info {
			display: flex;
			align-items: center;
			.package-name {
				font-size: 24rpx;
				margin-right: 16rpx;
				background: rgba(255, 255, 255, 0.2);
				padding: 6rpx 16rpx;
				border-radius: 20rpx;
			}
			.upgrade-btn {
				background: #fff;
				color: #5B86E5;
				font-size: 24rpx;
				padding: 8rpx 24rpx;
				border-radius: 20rpx;
				font-weight: 500;
			}
		}
	}

	.progress-bar {
		height: 16rpx;
		background: rgba(255, 255, 255, 0.3);
		border-radius: 8rpx;
		overflow: hidden;

		.progress-fill {
			height: 100%;
			background: #fff;
			border-radius: 8rpx;
			transition: width 0.3s ease;
		}
	}

	.storage-desc {
		margin-top: 16rpx;
		font-size: 22rpx;
		opacity: 0.8;
	}

	.expire-info {
		margin-top: 10rpx;
		font-size: 22rpx;
		opacity: 0.7;
	}

	.space-analysis {
		display: flex;
		margin-top: 24rpx;
		gap: 40rpx;

		.analysis-item {
			display: flex;
			align-items: center;

			.dot {
				width: 16rpx;
				height: 16rpx;
				border-radius: 50%;
				margin-right: 12rpx;

				&.in-use {
					background: #fff;
				}
				&.cleanable {
					background: rgba(255, 255, 255, 0.5);
				}
			}

			.analysis-label {
				font-size: 24rpx;
				opacity: 0.8;
				margin-right: 8rpx;
			}
			.analysis-value {
				font-size: 24rpx;
				font-weight: 500;
			}
		}
	}
}

.bottom-tabs {
	display: flex;
	margin: 20rpx 20rpx 0;
	background: #fff;
	border-radius: 20rpx 20rpx 0 0;
	overflow: hidden;

	.tab-item {
		flex: 1;
		text-align: center;
		padding: 24rpx 0;
		font-size: 28rpx;
		color: #666;
		position: relative;

		&.active {
			color: #5B86E5;
			font-weight: 600;

			&::after {
				content: '';
				position: absolute;
				bottom: 0;
				left: 50%;
				transform: translateX(-50%);
				width: 60rpx;
				height: 4rpx;
				background: #5B86E5;
				border-radius: 2rpx;
			}
		}
	}
}

.cleanup-categories {
	margin: 0 20rpx 20rpx;
	background: #fff;
	border-radius: 0 0 20rpx 20rpx;
	padding: 30rpx;

	.section-title {
		font-size: 32rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 24rpx;
	}

	.quick-clean-entry {
		display: flex;
		align-items: center;
		justify-content: space-between;
		margin-bottom: 18rpx;
		padding: 22rpx 24rpx;
		border-radius: 16rpx;
		background: #f3f7ff;

		&__text { display: flex; flex-direction: column; }
		&__title { color: #3f73d8; font-size: 28rpx; font-weight: 600; }
		&__desc { margin-top: 6rpx; color: #8a95a8; font-size: 22rpx; }
	}

	.auto-cleanup-entry {
		.go-cleanup-btn {
			font-size: 24rpx;
			color: #5B86E5;
			margin-right: 8rpx;
		}
	}

	.category-item {
		display: flex;
		align-items: center;
		padding: 24rpx 0;
		border-bottom: 1rpx solid #f0f0f0;

		&:last-child {
			border-bottom: none;
		}

		.category-icon {
			width: 80rpx;
			height: 80rpx;
			display: flex;
			align-items: center;
			justify-content: center;
			background: #f5f5f5;
			border-radius: 16rpx;
			margin-right: 24rpx;
		}

		.category-info {
			flex: 1;

			.category-name {
				font-size: 30rpx;
				color: #333;
			}

			.category-note {
				font-size: 24rpx;
				color: #999;
				margin-top: 6rpx;
			}
		}

		.category-stats {
			display: flex;
			align-items: center;

			.file-count {
				font-size: 26rpx;
				color: #666;
				margin-right: 12rpx;
			}

			.size-display {
				font-size: 26rpx;
				color: #ff9500;
				font-weight: 500;
				margin-right: 12rpx;
			}
		}
	}

	.empty-state {
		display: flex;
		flex-direction: column;
		align-items: center;
		padding: 80rpx 0;

		.empty-text {
			margin-top: 24rpx;
			font-size: 28rpx;
			color: #999;
		}
	}
}

/* 一键清理面板 */
.quick-clean-mask {
	position: fixed;
	left: 0;
	right: 0;
	top: 0;
	bottom: 0;
	background: rgba(0, 0, 0, 0.45);
	z-index: 999;
	display: flex;
	align-items: flex-end;
}

.quick-clean-panel {
	width: 100%;
	box-sizing: border-box;
	background: #fff;
	border-radius: 24rpx 24rpx 0 0;
	padding: 30rpx;
	padding-bottom: calc(30rpx + env(safe-area-inset-bottom));
	max-height: 82vh;
	overflow-y: auto;

	.qc-header {
		display: flex;
		flex-direction: column;
		margin-bottom: 12rpx;

		.qc-title {
			font-size: 34rpx;
			font-weight: 600;
			color: #333;
		}

		.qc-sub {
			margin-top: 8rpx;
			font-size: 22rpx;
			color: #999;
		}
	}

	.qc-item {
		display: flex;
		align-items: center;
		padding: 24rpx 0;
		border-bottom: 1rpx solid #f0f0f0;

		&:last-of-type {
			border-bottom: none;
		}

		.qc-checkbox {
			display: flex;
			align-items: center;
			margin-right: 16rpx;

			.unchecked-circle {
				width: 36rpx;
				height: 36rpx;
				border-radius: 50%;
				border: 3rpx solid #ccc;
				box-sizing: border-box;
			}
		}

		.qc-info {
			display: flex;
			flex-direction: column;
			flex: 1;

			.qc-name {
				font-size: 30rpx;
				color: #333;
			}

			.qc-note {
				margin-top: 6rpx;
				font-size: 22rpx;
				color: #999;
			}
		}
	}

	.qc-hint {
		margin-top: 20rpx;
		font-size: 22rpx;
		color: #999;
		line-height: 1.5;
	}

	.qc-actions {
		display: flex;
		margin-top: 30rpx;

		.qc-cancel,
		.qc-confirm {
			flex: 1;
			text-align: center;
			padding: 26rpx 0;
			border-radius: 44rpx;
			font-size: 30rpx;
		}

		.qc-cancel {
			background: #f5f5f5;
			color: #666;
			margin-right: 20rpx;
		}

		.qc-confirm {
			background: linear-gradient(135deg, #36D1DC 0%, #5B86E5 100%);
			color: #fff;
			font-weight: 600;
		}
	}
}
</style>
