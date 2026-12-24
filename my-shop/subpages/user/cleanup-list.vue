<template>
	<view class="cleanup-list-container">
		<!-- 选择操作栏 -->
		<view class="action-bar" v-if="images.length > 0">
			<view class="select-all" @click="toggleSelectAll">
				<u-icon v-if="isAllSelected" name="checkmark-circle-fill" size="40" color="#5B86E5"></u-icon>
				<view v-else class="unchecked-circle"></view>
				<text class="select-text">全选</text>
			</view>
			<view class="selected-info">
				<text>已选 {{ selectedCount }} 项</text>
				<text class="selected-size" v-if="selectedSize > 0">（{{ formatBytes(selectedSize) }}）</text>
			</view>
		</view>

		<!-- 图片列表 -->
		<view class="image-list">
			<!-- 首屏骨架屏：不再用全屏「加载中」遮罩挡住整页，进页面立刻能看到列表结构。
			     重复图片查重要在后端算一次分组（已做快照缓存），骨架比遮罩更不容易让人以为卡死。 -->
			<view v-if="initialLoading" class="skeleton-list">
				<view class="skeleton-row" v-for="i in 6" :key="'skeleton-' + i">
					<view class="skeleton-block skeleton-checkbox"></view>
					<view class="skeleton-block skeleton-thumb"></view>
					<view class="skeleton-lines">
						<view class="skeleton-block skeleton-line skeleton-line--title"></view>
						<view class="skeleton-block skeleton-line skeleton-line--meta"></view>
					</view>
				</view>
			</view>
			<!-- 商品图片直接复用店铺列表式的日期、正文、价格、属性和媒体拼图。 -->
			<view v-if="isProductView && marketingError" class="marketing-error" @tap="refreshMarketing">
				{{ marketingError }} · 点击重试
			</view>
			<ProductList v-if="isProductView && products.length"
				:dynamic-list="products" :is-mine="true" :user-id="currentUserId"
				:marketing-activities="marketingActivities" :marketing-prices="marketingPrices"
				current-style="list" sort-type="updated" :hide-pinned-section="false"
				:cleanup-mode="true" :selected-product-ids="selectedProductIds"
				@cleanup-select="toggleCleanupProduct"></ProductList>
			<view
				v-for="(row, index) in legacyDisplayList"
				:key="row._key"
			>
				<!-- 日期分隔行 -->
				<view v-if="row._type === 'date'" class="date-divider">
					<text class="date-text">{{ row.dateLabel }}</text>
				</view>
				<!-- 图片行 -->
				<view v-else class="product-row" @click="toggleSelectRow(row)">
					<!-- checkbox -->
					<view class="checkbox-wrap">
						<u-icon v-if="isRowSelected(row)" name="checkmark-circle-fill" size="40" color="#5B86E5"></u-icon>
						<view v-else class="unchecked-circle"></view>
					</view>
					<!-- 图片/视频缩略图：多图行最多展示 3 张（104rpx 宫格），剩余数量 +N 角标，避免横向挤压 -->
					<view class="thumb-list">
						<view class="thumb-wrap" v-for="(thumb, tIdx) in getDisplayThumbs(row)" :key="tIdx">
							<image
								class="product-thumb"
								:src="imageUtil.getImageUrl(thumb.thumbnailUrl)"
								mode="aspectFill"
								lazy-load
							></image>
							<view v-if="thumb.mimeType && thumb.mimeType.startsWith('video/')" class="video-play-icon">
								<text class="play-icon">▶</text>
							</view>
						</view>
						<view v-if="getExtraThumbCount(row) > 0" class="thumb-more">
							<text>+{{ getExtraThumbCount(row) }}</text>
						</view>
					</view>
					<!-- 商品信息 -->
					<view class="product-detail" v-if="row.productId">
						<view class="product-info-price">
							<view class="product-info">
								<text class="product-title">{{ row.productName }}</text>
							</view>
							<view class="product-price-col" v-if="row.productPrice != null">
								<text class="price-symbol">¥</text>
								<text class="price-value">{{ row.productPrice }}</text>
							</view>
						</view>
						<view class="product-meta">
							<text class="meta-size">{{ row.sizeDisplay || '' }}</text>
							<text class="status-tag status-deleted" v-if="row.productDeleted == 1">已删除</text>
							<text class="status-tag" :class="row.productStatus == 1 ? 'status-on' : 'status-off'" v-else-if="row.productStatus != null">{{ row.productStatus == 1 ? '上架' : '下架' }}</text>
							<text class="meta-time" v-if="row.productUpdateTime && row.productDeleted == 1">下架：{{ formatProductTime(row.productUpdateTime) }}</text>
							<text class="meta-time" v-else-if="row.productUpdateTime && row.productStatus == 2">下架：{{ formatProductTime(row.productUpdateTime) }}</text>
							<text class="meta-time" v-else-if="row.productUpdateTime && row.productStatus == 1">上架：{{ formatProductTime(row.productUpdateTime) }}</text>
						</view>
					</view>
					<!-- 未关联商品 -->
					<view class="product-detail" v-else>
						<view class="product-info-price">
							<view class="product-info">
								<text class="product-title orphan-title">未关联商品</text>
							</view>
						</view>
						<view class="product-meta">
							<text class="meta-size">{{ row.sizeDisplay || '' }}</text>
						</view>
					</view>
				</view>
			</view>

			<!-- 加载更多 -->
			<view class="load-more" v-if="hasMore && images.length > 0 && loading">
				<u-loading mode="circle"></u-loading>
				<text style="margin-left: 10rpx;">加载中...</text>
			</view>
			<view class="no-more" v-else-if="!hasMore && images.length > 0">
				<text>没有更多了</text>
			</view>

			<!-- 空状态 -->
			<view class="empty-state" v-if="images.length === 0 && !loading">
				<u-icon name="photo" size="80" color="#ccc"></u-icon>
				<text class="empty-text">暂无可清理的{{ isProductView ? '商品' : '图片' }}</text>
			</view>

			<!-- 底部占位 -->
			<view class="bottom-placeholder" v-if="images.length > 0"></view>
		</view>

		<!-- 底部操作栏 -->
		<view class="bottom-bar" v-if="images.length > 0">
			<view class="clean-info">
				<text class="clean-label">可释放空间</text>
				<text class="clean-size">{{ formatBytes(selectedSize) }}</text>
			</view>
			<view
				class="clean-btn"
				:class="{ disabled: selectedCount === 0 || cleaning || loading }"
				@click="confirmCleanup"
			>
				清理选中（{{ selectedCount }}）
			</view>
		</view>
	</view>
</template>

<script>
import { getCleanupImages, getCleanupProducts, cleanupImages } from '@/api/storage.js'
import { formatRelativeDayPrecise } from '@/utils/validate.js'
import { imageUtil } from '@/utils/imageUtil.js'
import ProductList from '@/subpages/user/components/ProductList/ProductList.vue'
import { loadFeedMarketing } from '@/utils/marketingShopPrices.js'

export default {
	components: { ProductList },
	data() {
		return {
			imageUtil,
			categoryType: '',
			categoryName: '',
			months: null,
			images: [],
			products: [],
			currentUserId: uni.getStorageSync('id'),
			totalCount: 0,
			page: 1,
			pageSize: 40,
			hasMore: true,
			loading: false,
			cleaning: false,
			listGeneration: 0,
			marketingActivities: [],
			marketingPrices: {},
			marketingError: ''
		}
	},
	computed: {
		isProductView() {
			// 商品维度分类走商品分页 + 店铺 ProductList 列表式：商品图片、转存商品、搬家商品。
			// 文件维度分类（孤立图片 / 重复图片 / 含视频的 / 上游已下架 / 近6月无浏览）保持原有文件行版式不变。
			return ['user_delisted', 'transferred', 'moved'].includes(this.categoryType)
		},
		/** 首屏加载中（还没有任何数据）——用于展示骨架屏而不是全屏遮罩 */
		initialLoading() {
			return this.loading && this.images.length === 0 && this.products.length === 0
		},
		selectedProductIds() {
			const selected = new Set(this.selectedImages.map(item => String(item.docId)))
			return this.products.filter(product => product.cleanupDocIds.length > 0 &&
				product.cleanupDocIds.every(id => selected.has(String(id)))).map(product => product.id)
		},
		legacyDisplayList() {
			return this.isProductView ? [] : this.displayList
		},
		displayList() {
			const list = []
			if (this.categoryType === 'duplicate') {
				// 优先按后端返回的 groupId 分组（pHash 模式）
				// 如果没有 groupId，回退到 sha256 分组（兼容旧逻辑）
				const hasGroupId = this.images.some(item => item.groupId != null)

				if (hasGroupId) {
					let lastGroupId = null
					this.images.forEach((item, idx) => {
						if (item.groupId !== lastGroupId) {
							lastGroupId = item.groupId
							list.push({
								_type: 'date',
								_key: 'group-' + item.groupId,
								dateLabel: '相似组 ' + item.groupId
							})
						}
						list.push({ ...item, _type: 'image', _key: 'img-' + idx, _index: idx })
					})
				} else {
					// 回退：按 sha256 分组（原逻辑不变）
					let lastSha = ''
					let groupIndex = 0
					this.images.forEach((item, idx) => {
						if (item.sha256 && item.sha256 !== lastSha) {
							groupIndex++
							list.push({ _type: 'date', _key: 'sha-' + idx, dateLabel: '重复组 ' + groupIndex })
							lastSha = item.sha256
						}
						list.push({ ...item, _type: 'image', _key: 'img-' + idx, _index: idx })
					})
				}
			} else {
				let lastLabel = ''
				this.images.forEach((item, idx) => {
					const label = formatRelativeDayPrecise(item.createTime || item.uploadTime) || '更早'
					if (label !== lastLabel) {
						list.push({ _type: 'date', _key: 'date-' + idx, dateLabel: label })
						lastLabel = label
					}
					list.push({ ...item, _type: 'image', _key: 'img-' + idx, _index: idx })
				})
			}
			return this.mergeCleanupProductRows(list)
		},
		selectedImages() {
			return this.images.filter(item => item.selected)
		},
		selectedCount() {
			return this.selectedImages.length
		},
		selectedSize() {
			return this.selectedImages.reduce((sum, item) => sum + (Number(item.sizeBytes) || 0), 0)
		},
		isAllSelected() {
			return this.images.length > 0 && this.images.every(item => item.selected)
		}
	},
	onLoad(options) {
		this.categoryType = options.categoryType || ''
		this.categoryName = decodeURIComponent(options.categoryName || '清理列表')
		if (options.months) {
			this.months = parseInt(options.months)
		}
		uni.setNavigationBarTitle({ title: this.categoryName })
		this.loadData()
	},
	onShow() {
		// 首次 onLoad 正在加载时不能清空列表；返回此页才重新加载。
		if (this._hasLoaded && !this.loading && !this.cleaning) {
			this.resetList()
			this.loadData()
		}
		this._hasLoaded = true
	},
	onReachBottom() {
		this.loadMore()
	},
	onUnload() {
		this.listGeneration++
	},
	methods: {
		async loadData() {
			const generation = this.listGeneration
			this.loading = true
			try {
				await this.loadImages()
			} catch (e) {
				if (generation === this.listGeneration) {
					console.error('加载数据失败:', e)
					uni.showToast({ title: '加载失败', icon: 'none' })
				}
			} finally {
				if (generation === this.listGeneration) {
					this.loading = false
				}
			}
		},

		resetList() {
			this.listGeneration++
			this.marketingActivities = []
			this.marketingPrices = {}
			this.marketingError = ''
			this.images = []
			this.products = []
			this.totalCount = 0
			this.page = 1
			this.hasMore = true
		},

		async loadImages(page = this.page) {
			if (!this.hasMore || this.cleaning) return
			const generation = this.listGeneration
			const params = { page, size: this.pageSize }
			let res
			if (this.isProductView) {
				res = await getCleanupProducts({ ...params, sortType: 'updated', categoryType: this.categoryType })
			} else {
				params.categoryType = this.categoryType
				if (this.months) params.months = this.months
				res = await getCleanupImages(params)
			}
			//  清理后重置/离页时丢弃旧分页响应，防止已清理文件和旧页号回灌。
			if (generation !== this.listGeneration) return
			if (!res || res.code !== 200) throw new Error((res && res.msg) || '加载失败')

			const data = res.data || {}
			const list = Array.isArray(data) ? data : (data.items || data.list || [])
			if (this.isProductView) {
				//  展示最多四格但选择覆盖完整文件集合；共享文件跨商品/跨页只计一次。
				const seenDocs = new Set(this.images.map(item => String(item.docId)))
				const seenProducts = new Set(this.products.map(item => String(item.id)))
				const addedDocs = []
				const addedProducts = []
				list.forEach(row => {
					const product = row.product
					if (!product || product.id == null) return
					const uniqueDocs = new Map()
					;(row.cleanupDocs || []).forEach(doc => {
						if (doc && doc.docId != null) uniqueDocs.set(String(doc.docId), doc)
					})
					const docs = Array.from(uniqueDocs.values())
					docs.forEach(doc => {
						const key = String(doc.docId)
						if (seenDocs.has(key)) return
						seenDocs.add(key)
						addedDocs.push({ ...doc, selected: false })
					})
					if (seenProducts.has(String(product.id))) return
					seenProducts.add(String(product.id))
					addedProducts.push({
						...product,
						cleanupDocIds: docs.map(doc => doc.docId),
						cleanupFileCount: docs.length,
						cleanupSizeDisplay: this.formatBytes(docs.reduce((sum, doc) => sum + (Number(doc.sizeBytes) || 0), 0))
					})
				})
				this.images = this.images.concat(addedDocs)
				this.products = this.products.concat(addedProducts)
				this.hasMore = data.hasMore === true
			} else {
				if (page === 1 && !Array.isArray(data) && data.total != null) this.totalCount = data.total
				const newImages = list.map(item => ({ ...item, selected: false }))
				this.images = this.images.concat(newImages)
				this.hasMore = newImages.length >= this.pageSize
			}
			this.page = page
			if (this.isProductView) await this.refreshMarketing(generation)
		},

		async refreshMarketing(generation = this.listGeneration) {
			//  活动与秒杀展示价沿用店铺公共查询；失败明确提示，不伪称基础价为活动价。
			if (!this.isProductView || !this.products.length || this.cleaning) return
			if (typeof generation !== 'number') generation = this.listGeneration
			try {
				const contexts = await loadFeedMarketing(this.products,
					(path) => this.$get(path, {}, { showLoading: false, showError: false }),
					(path, ids) => this.$post(path, ids, { showLoading: false, showError: false }))
				if (generation !== this.listGeneration) return
				const context = contexts[String(this.currentUserId)] || Object.values(contexts)[0] || {}
				this.marketingActivities = context.offers || []
				this.marketingPrices = context.prices || {}
				this.marketingError = ''
			} catch (e) {
				if (generation !== this.listGeneration) return
				this.marketingError = '优惠加载失败，当前为基础展示价'
				console.error('商品优惠加载失败:', e)
			}
		},

		async loadMore() {
			if (this.loading || this.cleaning || !this.hasMore) return
			const generation = this.listGeneration
			this.loading = true
			try {
				await this.loadImages(this.page + 1)
			} catch (e) {
				if (generation === this.listGeneration) {
					console.error('加载下一页失败:', e)
					uni.showToast({ title: '加载失败，请重试', icon: 'none' })
				}
			} finally {
				if (generation === this.listGeneration) this.loading = false
			}
		},

		toggleCleanupProduct(product) {
			if (this.cleaning) return
			const ids = new Set((product.cleanupDocIds || []).map(String))
			const docs = this.images.filter(item => ids.has(String(item.docId)))
			if (!docs.length) return
			const selected = !docs.every(item => item.selected)
			this.images = this.images.map(item => ids.has(String(item.docId)) ? { ...item, selected } : item)
		},

		mergeCleanupProductRows(list) {
			const out = []
			list.forEach(row => {
				if (row._type !== 'image') {
					out.push(row)
					return
				}
				const last = out[out.length - 1]
				if (row.productId != null && last && last._type === 'image' && last.productId != null
					&& String(last.productId) === String(row.productId)) {
					last.thumbs.push(row)
					last._indexes.push(row._index)
				} else {
					out.push({
						...row,
						thumbs: [row],
						_indexes: [row._index]
					})
				}
			})
			return out
		},

		isRowSelected(row) {
			const indexes = (row && row._indexes) || [row._index]
			return indexes.every(i => this.images[i] && this.images[i].selected)
		},

		// 文件维度分类（孤立图片/重复图片/含视频的等）沿用原有 3 图拼格版式
		getDisplayThumbs(row) {
			const list = row.thumbs && row.thumbs.length ? row.thumbs : [row]
			return list.slice(0, 3)
		},
		getExtraThumbCount(row) {
			const list = row.thumbs && row.thumbs.length ? row.thumbs : [row]
			return Math.max(0, list.length - 3)
		},

		toggleSelectRow(row) {
			if (this.cleaning) return
			const indexes = (row && row._indexes) || [row._index]
			const next = !this.isRowSelected(row)
			indexes.forEach(i => {
				if (this.images[i]) {
					this.$set(this.images, i, {
						...this.images[i],
						selected: next
					})
				}
			})
		},

		toggleSelectAll() {
			if (this.cleaning) return
			const newValue = !this.isAllSelected
			this.images = this.images.map(item => ({
				...item,
				selected: newValue
			}))
		},

		formatBytes(bytes) {
			if (!bytes || bytes === 0) return '0B'
			const units = ['B', 'KB', 'MB', 'GB', 'TB']
			let unitIndex = 0
			let size = bytes
			while (size >= 1024 && unitIndex < units.length - 1) {
				size /= 1024
				unitIndex++
			}
			return size.toFixed(size === Math.floor(size) ? 0 : 2) + units[unitIndex]
		},

		formatProductTime(timeStr) {
			if (!timeStr) return ''
			const date = new Date(timeStr)
			const year = date.getFullYear()
			const month = (date.getMonth() + 1).toString().padStart(2, '0')
			const day = date.getDate().toString().padStart(2, '0')
			return `${year}-${month}-${day}`
		},

		confirmCleanup() {
			if (this.cleaning || this.loading) return
			if (this.selectedCount === 0) {
				uni.showToast({ title: '请选择要清理的图片', icon: 'none' })
				return
			}

			uni.showModal({
				title: '确认清理',
				content: `确定要清理选中的 ${this.selectedCount} 个文件吗？预计释放 ${this.formatBytes(this.selectedSize)} 空间。文件将移入回收站，关联商品的图片或视频可能不可用。`,
				confirmText: '确认清理',
				confirmColor: '#ff3b30',
				success: (res) => {
					if (res.confirm) {
						this.doCleanup()
					}
				}
			})
		},

		async doCleanup() {
			if (this.cleaning || this.loading) return
			const docIds = Array.from(new Set(this.selectedImages.map(item => item.docId)))
			if (!docIds.length) return
			this.cleaning = true
			this.listGeneration++
			let cleanedCount = 0
			let cleanedBytes = 0
			let skippedCount = 0
			const reasons = new Set()
			let failure = ''
			uni.showLoading({ title: '清理中...' })
			try {
				//  商品页可能超过100个文件，遵守现有接口上限串行处理，失败立即停止。
				for (let i = 0; i < docIds.length; i += 100) {
					const res = await cleanupImages(docIds.slice(i, i + 100))
					if (!res || res.code !== 200) throw new Error((res && res.msg) || '清理失败')
					const result = res.data || {}
					cleanedCount += Number(result.cleanedCount) || 0
					cleanedBytes += Number(result.cleanedBytes) || 0
					skippedCount += Number(result.skippedCount) || 0
					if (result.skippedReason) reasons.add(result.skippedReason)
				}
			} catch (e) {
				console.error('清理失败:', e)
				failure = e.message || '清理失败'
			} finally {
				uni.hideLoading()
			}
			let message = `成功清理 ${cleanedCount} 个文件，释放 ${this.formatBytes(cleanedBytes)} 空间`
			if (skippedCount > 0) message += `\n${skippedCount} 个文件跳过：${Array.from(reasons).join('；') || '文件当前无法清理'}`
			if (failure) message += `\n${failure}，后续批次已停止。请刷新核对，已完成的清理不会回滚。`
			uni.showModal({
				title: failure ? '清理未全部完成' : '清理完成',
				content: message,
				showCancel: false,
				complete: () => {
					this.cleaning = false
					this.resetList()
					this.loadData()
				}
			})
		}
	}
}
</script>

<style lang="scss" scoped>
.cleanup-list-container {
	min-height: 100vh;
	background: #f5f5f5;
}

.marketing-error {
	padding: 18rpx 30rpx;
	font-size: 24rpx;
	color: #b94848;
	background: #fff;
}

.action-bar {
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 20rpx 30rpx;
	background: #fff;
	border-bottom: 1rpx solid #f0f0f0;
	position: sticky;
	top: 0;
	z-index: 9;

	.select-all {
		display: flex;
		align-items: center;

		.select-text {
			margin-left: 12rpx;
			font-size: 28rpx;
			color: #333;
		}
	}

	.selected-info {
		font-size: 26rpx;
		color: #666;

		.selected-size {
			color: #ff9500;
		}
	}
}

.unchecked-circle {
	width: 36rpx;
	height: 36rpx;
	border-radius: 50%;
	border: 3rpx solid #ccc;
	box-sizing: border-box;
}

/* 日期分隔 */
.date-divider {
	padding: 24rpx 30rpx 12rpx;

	.date-text {
		font-size: 25rpx;
		font-weight: bold;
		color: #222;
	}
}

/* 文件行：沿用原有版式（checkbox + 最多 3 张 104rpx 宫格 + 商品信息），
   商品图片/转存商品/搬家商品走 ProductList，其余文件维度分类保持此样式 */
.product-row {
	display: flex;
	align-items: flex-start;
	padding: 20rpx 30rpx;
	background: #fff;
	border-bottom: 1rpx solid #f0f0f0;

	.checkbox-wrap {
		margin-right: 16rpx;
		flex-shrink: 0;
		padding-top: 10rpx;
	}

	.thumb-list {
		display: flex;
		flex-wrap: nowrap;
		align-items: center;
		gap: 8rpx;
		margin-right: 16rpx;
		flex: 0 0 auto;
		min-width: 0;
		height: 160rpx;
	}

	.thumb-wrap {
		position: relative;
		width: 104rpx;
		height: 104rpx;
		flex-shrink: 0;
		border-radius: 8rpx;
		overflow: hidden;

		.video-play-icon {
			position: absolute;
			top: 50%;
			left: 50%;
			transform: translate(-50%, -50%);
			width: 60rpx;
			height: 60rpx;
			border-radius: 50%;
			background: rgba(0, 0, 0, 0.5);
			display: flex;
			align-items: center;
			justify-content: center;

			.play-icon {
				font-size: 28rpx;
				color: #fff;
				margin-left: 4rpx;
			}
		}
	}

	.product-thumb {
		display: block;
		width: 100%;
		height: 100%;
		border-radius: 8rpx;
		background: #eee;
	}

	.thumb-more {
		flex-shrink: 0;
		width: 104rpx;
		height: 104rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		background: rgba(0, 0, 0, 0.45);
		border-radius: 8rpx;

		text {
			color: #fff;
			font-size: 24rpx;
			font-weight: 500;
		}
	}

	.product-detail {
		flex: 1;
		min-width: 0;
		display: flex;
		flex-direction: column;
		justify-content: space-between;
		height: 160rpx;

		.product-info-price {
			display: flex;
			justify-content: space-between;
			align-items: flex-start;

			.product-info {
				flex: 1;
				min-width: 0;
				margin-right: 16rpx;

				.product-title {
					font-size: 26rpx;
					color: #222;
					font-weight: 500;
					display: -webkit-box;
					-webkit-box-orient: vertical;
					-webkit-line-clamp: 2;
					overflow: hidden;
					text-overflow: ellipsis;
					line-height: 1.4;
				}
			}

			.product-price-col {
				flex-shrink: 0;
				display: flex;
				align-items: center;

				.price-symbol {
					font-size: 24rpx;
					color: #e33b2e;
					font-weight: bold;
				}

				.price-value {
					font-size: 36rpx;
					color: #e33b2e;
					font-weight: bold;
				}
			}
		}

		.product-meta {
			display: flex;
			align-items: center;
			gap: 12rpx;

			.meta-size {
				font-size: 22rpx;
				color: #999;
			}

			.status-tag {
				font-size: 20rpx;
				padding: 2rpx 12rpx;
				border-radius: 6rpx;
			}

			.status-on {
				color: #52c41a;
				background: #f6ffed;
			}

			.status-off {
				color: #999;
				background: #f5f5f5;
			}

			.status-deleted {
				color: #ff4d4f;
				background: #fff2f0;
			}

			.meta-time {
				font-size: 20rpx;
				color: #999;
			}
		}

		.orphan-title {
			color: #999;
		}
	}
}

.load-more,
.no-more {
	display: flex;
	justify-content: center;
	align-items: center;
	padding: 30rpx 0;
	font-size: 24rpx;
	color: #999;
}

/* 首屏骨架屏：与 .product-row 同版式（checkbox + 104rpx 缩略图 + 两行文字），加载完成时不跳动 */
.skeleton-list {
	background: #fff;
}

.skeleton-row {
	display: flex;
	align-items: flex-start;
	padding: 20rpx 30rpx;
	border-bottom: 1rpx solid #f0f0f0;
}

.skeleton-block {
	background: linear-gradient(90deg, #f2f3f5 25%, #e9eaec 37%, #f2f3f5 63%);
	background-size: 400% 100%;
	animation: cleanup-skeleton-shimmer 1.4s ease infinite;
	border-radius: 8rpx;
}

.skeleton-checkbox {
	width: 40rpx;
	height: 40rpx;
	border-radius: 50%;
	margin: 30rpx 16rpx 0 0;
	flex-shrink: 0;
}

.skeleton-thumb {
	width: 104rpx;
	height: 104rpx;
	margin: 28rpx 16rpx 0 0;
	flex-shrink: 0;
	border-radius: 8rpx;
}

.skeleton-lines {
	flex: 1;
	min-width: 0;
	display: flex;
	flex-direction: column;
	gap: 16rpx;
	padding-top: 40rpx;
}

.skeleton-line {
	height: 26rpx;

	&--title {
		width: 70%;
	}

	&--meta {
		width: 40%;
		height: 22rpx;
	}
}

@keyframes cleanup-skeleton-shimmer {
	0% {
		background-position: 100% 50%;
	}
	100% {
		background-position: 0 50%;
	}
}

.empty-state {
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 100rpx 0;

	.empty-text {
		margin-top: 24rpx;
		font-size: 28rpx;
		color: #999;
	}
}

.bottom-placeholder {
	height: calc(130rpx + env(safe-area-inset-bottom));
}

.bottom-bar {
	position: fixed;
	bottom: 0;
	left: 0;
	right: 0;
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 20rpx 30rpx;
	padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
	background: #fff;
	border-top: 1rpx solid #f0f0f0;
	z-index: 10;

	.clean-info {
		.clean-label {
			font-size: 24rpx;
			color: #999;
		}
		.clean-size {
			font-size: 32rpx;
			color: #ff9500;
			font-weight: bold;
			margin-left: 8rpx;
		}
	}

	.clean-btn {
		background: linear-gradient(135deg, #ff6b6b 0%, #ff3b30 100%);
		color: #fff;
		font-size: 28rpx;
		padding: 20rpx 40rpx;
		border-radius: 40rpx;
		font-weight: 500;

		&.disabled {
			background: #ccc;
		}
	}
}
</style>
