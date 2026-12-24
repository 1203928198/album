<template>
	<view class="page">
		<view class="header-wrap">
			<view class="status-bar-place" :style="{ height: statusBarHeight + 'px' }" />
			<view class="header-inner">
				<u-icon
					class="back"
					name="arrow-left"
					color="#1a1a1a"
					size="44"
					@click="goBack"
				/>
				<text class="title">选择店铺模板</text>
			</view>
		</view>

		<scroll-view
			scroll-y
			class="scroll-body"
			:style="{ height: scrollHeightPx + 'px' }"
			:show-scrollbar="true"
		>
			<view class="scroll-inner">
			<view class="grid-wrap">
				<view
					v-for="item in templates"
					:key="item.id"
					class="card"
					:class="{ 'card--active': selectedId === item.id }"
					@click="selectTemplate(item.id)"
				>
					<view class="preview" :class="'preview--' + item.id">
						<view v-if="appliedId === item.id" class="in-use-badge">使用中</view>
						<view class="preview-inner">
							<template v-if="item.id === 'default'">
								<view class="mock-banner" />
								<view class="mock-tabs">
									<view class="mock-tab" />
									<view class="mock-tab" />
									<view class="mock-tab" />
								</view>
								<view class="mock-grid">
									<view v-for="n in 8" :key="n" class="mock-cell" />
								</view>
							</template>
							<template v-else-if="item.id === 'brand'">
								<text class="mock-brand-sale">SALE</text>
								<text class="mock-brand-sub">全屏轮播 · 品牌氛围</text>
							</template>
							<template v-else-if="item.id === 'taobao'">
								<view class="mock-cats">
									<view v-for="n in 10" :key="n" class="mock-cat" />
								</view>
								<view class="mock-grid mock-grid--sm">
									<view v-for="n in 8" :key="n" class="mock-cell" />
								</view>
							</template>
							<template v-else>
								<view class="mock-side">
									<view v-for="n in 6" :key="n" class="mock-side-item" />
								</view>
								<view class="mock-main-col">
									<view v-for="n in 7" :key="n" class="mock-row" />
								</view>
							</template>
						</view>
					</view>
					<view class="card-footer">
						<view class="radio" :class="{ 'radio--on': selectedId === item.id }">
							<view v-if="selectedId === item.id" class="radio-dot" />
						</view>
						<text class="name">{{ item.name }}</text>
					</view>
				</view>
			</view>
			</view>
		</scroll-view>

		<view class="footer safe-bottom">
			<button class="btn-skip" hover-class="btn-skip--hover" @click="onSkip">跳过</button>
			<button class="btn-next" hover-class="btn-next--hover" @click="onNext">下一步</button>
		</view>
	</view>
</template>

<script>
const STORAGE_KEY = 'shop_home_template'
const TEMPLATE_INIT_KEY = 'shop_template_initialized'

export default {
	data() {
		return {
			statusBarHeight: 0,
			/** 小程序 scroll-view 必须精确高度，否则易占满整屏遮挡底部按钮 */
			scrollHeightPx: 300,
			selectedId: 'default',
			appliedId: 'default',
			templates: [
				{ id: 'default', name: '默认风格' },
				{ id: 'brand', name: '品牌风格' },
				{ id: 'taobao', name: '淘宝风格' },
				{ id: 'meituan', name: '美团风格' },
			],
		}
	},
	onLoad() {
		const sys = uni.getSystemInfoSync()
		this.statusBarHeight = sys.statusBarHeight || 0
		const saved = uni.getStorageSync(STORAGE_KEY)
		if (saved && this.templates.some((t) => t.id === saved)) {
			this.appliedId = saved
			this.selectedId = saved
		}
	},
	onReady() {
		this.$nextTick(() => this.calcScrollHeight())
	},
	onResize() {
		this.calcScrollHeight()
	},
	methods: {
		calcScrollHeight() {
			try {
				const sys = uni.getSystemInfoSync()
				const winH = sys.windowHeight || 667
				const w = sys.windowWidth || 375
				const rpxPx = w / 750
				const status = sys.statusBarHeight || 0
				const navRowPx = 88 * rpxPx
				const headerTotal = status + navRowPx
				const safeBottom = sys.safeAreaInsets?.bottom || 0
				const footerVerticalPx = 40 * rpxPx + 88 * rpxPx + safeBottom
				const h = winH - headerTotal - footerVerticalPx
				this.scrollHeightPx = Math.max(Math.floor(h), 120)
			} catch (e) {
				console.warn('[shopEntry] calcScrollHeight', e)
			}
		},
		goBack() {
			uni.navigateBack()
		},
		selectTemplate(id) {
			this.selectedId = id
		},
		/** 跳过：不保留当前勾选，强制使用「默认风格」并写本地 */
		onSkip() {
			const id = 'default'
			uni.setStorageSync(STORAGE_KEY, id)
			uni.setStorageSync(TEMPLATE_INIT_KEY, true)
			this.selectedId = id
			this.appliedId = id
			uni.redirectTo({
				url: `/subpages/shop/decorateShop/decorateShop?template=${id}`,
				fail: () => {
					uni.showToast({ title: '已使用默认风格', icon: 'none' })
					uni.navigateBack()
				},
			})
		},
		/** 下一步：使用当前选中的模板 */
		onNext() {
			const id = this.selectedId
			uni.setStorageSync(STORAGE_KEY, id)
			uni.setStorageSync(TEMPLATE_INIT_KEY, true)
			this.appliedId = id
			uni.redirectTo({
				url: `/subpages/shop/decorateShop/decorateShop?template=${encodeURIComponent(id)}`,
				fail: () => {
					uni.showToast({ title: '已保存风格，稍后可在装修页继续', icon: 'none' })
				},
			})
		},
	},
}
</script>

<style lang="scss" scoped>
$green: #1bb56d;
$green-dark: #159a5e;
$bg: #e8ece9;

.page {
	height: 100vh;
	display: flex;
	flex-direction: column;
	background: $bg;
	box-sizing: border-box;
	overflow: hidden;
}

.header-wrap {
	flex-shrink: 0;
	background: #fff;
	box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
	z-index: 10;
}

.status-bar-place {
	width: 100%;
	flex-shrink: 0;
}

.header-inner {
	position: relative;
	height: 88rpx;
	display: flex;
	align-items: center;
	justify-content: center;
}

.back {
	position: absolute;
	left: 12rpx;
}

.title {
	font-size: 34rpx;
	font-weight: 600;
	color: #1a1a1a;
}

.scroll-body {
	flex-shrink: 0;
	width: 100%;
	box-sizing: border-box;
}

.scroll-inner {
	padding-top: 12rpx;
	padding-bottom: 32rpx;
	box-sizing: border-box;
}

.grid-wrap {
	display: flex;
	flex-wrap: wrap;
	padding: 16rpx 24rpx 0;
	box-sizing: border-box;
}

.card {
	position: relative;
	width: 50%;
	box-sizing: border-box;
	padding: 14rpx 16rpx;
}

.card--active .preview {
	border-color: $green;
	box-shadow: 0 8rpx 28rpx rgba(27, 181, 109, 0.22);
}

.preview {
	position: relative;
	background: #fff;
	border-radius: 20rpx;
	border: 3rpx solid transparent;
	overflow: hidden;
	box-shadow: 0 10rpx 28rpx rgba(0, 0, 0, 0.08);
	transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

/* 再加高预览区，使 2×2 卡片区明显超出可视高度，便于体现纵向滑动 */
.preview-inner {
	min-height: 620rpx;
	height: 620rpx;
	padding: 22rpx;
	box-sizing: border-box;
	position: relative;
}

.in-use-badge {
	position: absolute;
	top: 12rpx;
	left: 0;
	z-index: 2;
	background: linear-gradient(135deg, $green, $green-dark);
	color: #fff;
	font-size: 20rpx;
	padding: 6rpx 16rpx;
	border-radius: 0 12rpx 12rpx 0;
	transform: rotate(-6deg);
	transform-origin: left center;
	box-shadow: 0 4rpx 12rpx rgba(27, 181, 109, 0.35);
}

.mock-banner {
	height: 88rpx;
	border-radius: 12rpx;
	background: linear-gradient(90deg, #5ad0a3, $green);
	margin-bottom: 18rpx;
}

.mock-tabs {
	display: flex;
	gap: 10rpx;
	margin-bottom: 16rpx;
}

.mock-tab {
	flex: 1;
	height: 22rpx;
	border-radius: 6rpx;
	background: #dfe6e3;
}

.mock-tab:first-child {
	background: rgba(27, 181, 109, 0.35);
}

.mock-grid {
	display: flex;
	flex-wrap: wrap;
	gap: 10rpx;
	align-content: flex-start;
}

.mock-grid--sm .mock-cell {
	width: calc(50% - 5rpx);
	height: 78rpx;
}

.mock-cell {
	width: calc(50% - 5rpx);
	height: 94rpx;
	border-radius: 10rpx;
	background: #e8eeeb;
}

.preview--brand .preview-inner {
	background: linear-gradient(160deg, #2d3436 0%, #636e72 40%, #b2bec3 100%);
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	padding: 24rpx;
}

.mock-brand-sale {
	color: #fff;
	font-size: 52rpx;
	font-weight: 800;
	letter-spacing: 6rpx;
}

.mock-brand-sub {
	color: rgba(255, 255, 255, 0.88);
	font-size: 22rpx;
	margin-top: 16rpx;
}

.mock-cats {
	display: flex;
	flex-wrap: wrap;
	gap: 8rpx;
	margin-bottom: 14rpx;
}

.mock-cat {
	width: calc(20% - 7rpx);
	height: 36rpx;
	border-radius: 8rpx;
	background: #dfe6e3;
}

.preview--meituan .preview-inner {
	display: flex;
	gap: 12rpx;
	padding: 16rpx;
}

.mock-side {
	width: 68rpx;
	flex-shrink: 0;
	display: flex;
	flex-direction: column;
	gap: 10rpx;
}

.mock-side-item {
	flex: 1;
	min-height: 32rpx;
	background: #dfe6e3;
	border-radius: 8rpx;
}

.mock-side-item:first-child {
	background: rgba(27, 181, 109, 0.35);
}

.mock-main-col {
	flex: 1;
	display: flex;
	flex-direction: column;
	gap: 10rpx;
}

.mock-row {
	height: 58rpx;
	border-radius: 10rpx;
	background: #e8eeeb;
}

.card-footer {
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 22rpx 8rpx 20rpx;
}

.radio {
	width: 36rpx;
	height: 36rpx;
	border-radius: 50%;
	border: 3rpx solid #c5ccc8;
	display: flex;
	align-items: center;
	justify-content: center;
	box-sizing: border-box;
}

.radio--on {
	border-color: $green;
}

.radio-dot {
	width: 20rpx;
	height: 20rpx;
	border-radius: 50%;
	background: $green;
}

.name {
	margin-top: 10rpx;
	font-size: 26rpx;
	color: #333;
	font-weight: 500;
}

.footer {
	flex-shrink: 0;
	position: relative;
	z-index: 10;
	display: flex;
	align-items: center;
	gap: 20rpx;
	padding: 20rpx 24rpx;
	padding-bottom: calc(20rpx + constant(safe-area-inset-bottom));
	padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
	background: #fff;
	box-shadow: 0 -4rpx 24rpx rgba(0, 0, 0, 0.06);
}

.safe-bottom {
	box-sizing: border-box;
}

.btn-skip {
	flex: 0 0 200rpx;
	height: 88rpx;
	line-height: 88rpx;
	margin: 0;
	padding: 0;
	font-size: 28rpx;
	color: #555;
	background: #e8ecea;
	border-radius: 44rpx;
	border: none;
}

.btn-skip--hover {
	opacity: 0.88;
}

.btn-next {
	flex: 1;
	height: 88rpx;
	line-height: 88rpx;
	margin: 0;
	padding: 0;
	font-size: 30rpx;
	font-weight: 600;
	color: #fff;
	background: linear-gradient(135deg, $green, $green-dark);
	border-radius: 44rpx;
	border: none;
	box-shadow: 0 8rpx 24rpx rgba(27, 181, 109, 0.35);
}

.btn-next--hover {
	opacity: 0.92;
}

button::after {
	border: none;
}
</style>
