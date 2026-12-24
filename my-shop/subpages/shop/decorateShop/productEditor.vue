<template>
	<view class="page">
		<view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-row">
				<view class="nav-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<view class="nav-title">全部商品</view>
				<view class="nav-right"></view>
			</view>
		</view>

		<scroll-view scroll-y class="content">
			<swiper
				class="preview-swiper"
				:current="currentIndex"
				previous-margin="80rpx"
				next-margin="80rpx"
				circular
				@change="onSwiperChange"
			>
				<swiper-item v-for="item in displayStyles" :key="item.value">
					<view class="card-wrap">
						<view class="preview-large-card" :class="'preview-large-card--' + item.value">
							<view class="large-card-topbar">
								<view class="large-tab-row">
									<text class="large-tab active">全部</text>
									<text class="large-tab">上新</text>
									<text class="large-tab">小视频</text>
									<text class="large-tab">图集</text>
								</view>
								<view class="large-grid-icon"></view>
							</view>
							<view class="large-card-body">
								<view class="preview-waterfall-large" v-if="item.value === 'waterfall'">
									<view class="waterfall-large-item"></view>
									<view class="waterfall-large-item"></view>
								</view>
								<view class="preview-mall-large" v-else-if="item.value === 'shoujihao'">
									<view class="mall-large-card">
										<view class="mall-large-img"></view>
										<view class="mall-large-title"></view>
										<view class="mall-large-title mall-large-title--short"></view>
										<view class="mall-large-price-row">
											<view class="mall-large-price"></view>
											<view class="mall-large-cart"></view>
										</view>
									</view>
									<view class="mall-large-card">
										<view class="mall-large-img"></view>
										<view class="mall-large-title"></view>
										<view class="mall-large-title mall-large-title--short"></view>
										<view class="mall-large-price-row">
											<view class="mall-large-price"></view>
											<view class="mall-large-cart"></view>
										</view>
									</view>
								</view>
								<view class="preview-moments-large" v-else-if="item.value === 'moments'">
									<view class="moments-large-item">
										<view class="moments-large-avatar"></view>
										<view class="moments-large-content">
											<view class="moments-large-name"></view>
											<view class="moments-large-text moments-large-text--long"></view>
											<view class="moments-large-text"></view>
											<view class="moments-large-grid">
												<view class="moments-large-photo"></view>
												<view class="moments-large-photo moments-large-photo--2"></view>
												<view class="moments-large-photo moments-large-photo--3"></view>
											</view>
											<view class="moments-large-footer">
												<view class="moments-large-time"></view>
												<view class="moments-large-dots"></view>
											</view>
										</view>
									</view>
								</view>
								<view class="preview-list-large" v-else-if="item.value === 'list'">
									<view class="list-large-row">
										<view class="list-large-date-col">
											<view class="list-large-day"></view>
											<view class="list-large-month"></view>
										</view>
										<view class="list-large-thumb"></view>
										<view class="list-large-info">
											<view class="list-large-title"></view>
											<view class="list-large-title list-large-title--short"></view>
											<view class="list-large-price"></view>
											<view class="list-large-action-row">
												<view class="list-large-link"></view>
												<view class="list-large-btn"></view>
											</view>
										</view>
									</view>
									<view class="list-large-row list-large-row--divider">
										<view class="list-large-date-col">
											<view class="list-large-day list-large-day--2"></view>
											<view class="list-large-month"></view>
										</view>
										<view class="list-large-thumb list-large-thumb--2"></view>
										<view class="list-large-info">
											<view class="list-large-title"></view>
											<view class="list-large-title list-large-title--short"></view>
											<view class="list-large-price"></view>
											<view class="list-large-action-row">
												<view class="list-large-link"></view>
												<view class="list-large-btn"></view>
											</view>
										</view>
									</view>
								</view>
							</view>
						</view>
					</view>
				</swiper-item>
			</swiper>

			<view class="style-name">{{ currentStyle.name }}</view>
			<view class="dots">
				<view
					v-for="(item, idx) in displayStyles"
					:key="item.value"
					class="dot"
					:class="{ active: idx === currentIndex }"
					@click="currentIndex = idx"
				/>
			</view>

			<view class="cell" @click="showSortPicker = true">
				<text class="cell-label">排序方式</text>
				<view class="cell-right">
					<text class="cell-value">{{ sortLabel }}</text>
					<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
				</view>
			</view>

			<view class="cell" @click="showPrivacyPicker = true">
				<text class="cell-label">谁可以看</text>
				<view class="cell-right">
					<text class="cell-value">{{ privacyLabel }}</text>
					<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
				</view>
			</view>

			<view class="panel">
				<view class="row" @click="showDisplayPicker = true">
					<text class="cell-label">默认展示方式</text>
					<view class="cell-right">
						<text class="cell-value">{{ defaultShow }}</text>
						<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
					</view>
				</view>
				<view v-if="isCardCategory" class="divider"></view>
				<view v-if="isCardCategory" class="row">
					<text class="row-left">— 显示更多标题内容</text>
					<u-switch v-model="showMoreTitle" active-color="#43c16b"></u-switch>
				</view>
			</view>

			<view class="bottom-space"></view>
		</scroll-view>

		<view class="footer">
			<view class="done-btn" @click="finish">完成</view>
			<view class="safe-area"></view>
		</view>

		<!-- 排序方式选择弹窗 -->
		<view v-if="showSortPicker" class="picker-mask" @click="showSortPicker = false"></view>
		<view class="picker-popup" :class="{ show: showSortPicker }">
			<view class="picker-option" :class="{ active: sortType === 'updated' }" @click="selectSort('updated')">
				<text class="option-text">按更新时间排序</text>
				<u-icon v-if="sortType === 'updated'" name="checkmark-circle-fill" color="#43c16b" size="32"></u-icon>
			</view>
			<view class="picker-option" :class="{ active: sortType === 'created' }" @click="selectSort('created')">
				<text class="option-text">按发布时间排序</text>
				<u-icon v-if="sortType === 'created'" name="checkmark-circle-fill" color="#43c16b" size="32"></u-icon>
			</view>
			<view class="picker-cancel" @click="showSortPicker = false">取消</view>
		</view>

		<!-- 隐私设置选择弹窗 -->
		<view v-if="showPrivacyPicker" class="picker-mask" @click="showPrivacyPicker = false"></view>
		<view class="privacy-popup" :class="{ show: showPrivacyPicker }">
			<view class="privacy-item" @click="selectPrivacy('public')">
				<view class="radio" :class="{ active: privacyType === 'public' }">
					<view v-if="privacyType === 'public'" class="radio-inner"></view>
				</view>
				<view class="privacy-info">
					<view class="privacy-title">
						<u-icon name="lock" :color="privacyType === 'public' ? '#43c16b' : '#666'" size="32"></u-icon>
						<text class="title-text">{{ privacyType === 'public' ? '公开' : '公开' }}</text>
					</view>
					<text class="privacy-desc">所有粉丝可见</text>
				</view>
			</view>
			<view class="privacy-item" @click="selectPrivacy('private')">
				<view class="radio" :class="{ active: privacyType === 'private' }">
					<view v-if="privacyType === 'private'" class="radio-inner"></view>
				</view>
				<view class="privacy-info">
					<view class="privacy-title">
						<u-icon name="lock" :color="privacyType === 'private' ? '#43c16b' : '#666'" size="32"></u-icon>
						<text class="title-text">{{ privacyType === 'private' ? '私密' : '私密' }}</text>
					</view>
					<text class="privacy-desc">仅自己可见</text>
				</view>
			</view>
			<view class="privacy-confirm" @click="confirmPrivacy">确定</view>
		</view>

		<!-- 展示方式选择弹窗 -->
		<view v-if="showDisplayPicker" class="picker-mask" @click="showDisplayPicker = false"></view>
		<view class="style-popup" :class="{ show: showDisplayPicker }">
			<view class="style-popup-header">
				<view class="style-title-area">
					<text class="title">切换展示风格</text>
					<text class="desc">可按店铺场景自由切换</text>
				</view>
				<view class="close-btn" @click="showDisplayPicker = false">
					<u-icon name="close" size="36" color="#999"></u-icon>
				</view>
			</view>
			<view class="style-grid">
				<view v-for="(style, index) in displayStyles" :key="index" class="style-card"
					:class="{ active: displayMode === style.value }" @click="selectStyle(style.value)">
					<view class="card-preview" :class="'card-preview--' + style.value">
						<view class="preview-topbar"></view>
						<view class="preview-waterfall" v-if="style.value === 'waterfall'">
							<view class="waterfall-item"></view>
							<view class="waterfall-item"></view>
						</view>
						<view class="preview-mall" v-else-if="style.value === 'shoujihao'">
							<view class="mall-card">
								<view class="card-img"></view>
								<view class="card-title"></view>
								<view class="card-price"></view>
							</view>
							<view class="mall-card">
								<view class="card-img"></view>
								<view class="card-title"></view>
								<view class="card-price"></view>
							</view>
						</view>
						<view class="preview-moments" v-else-if="style.value === 'moments'">
							<view class="moments-feed-item">
								<view class="moments-avatar"></view>
								<view class="moments-content">
									<view class="moments-name"></view>
									<view class="moments-text moments-text--long"></view>
									<view class="moments-text"></view>
									<view class="moments-photo-row">
										<view class="moments-photo"></view>
										<view class="moments-photo"></view>
										<view class="moments-photo"></view>
									</view>
									<view class="moments-footer-line">
										<view class="moments-time"></view>
										<view class="moments-more-dot"></view>
									</view>
								</view>
							</view>
						</view>
						<view class="preview-list" v-else-if="style.value === 'list'">
							<view class="list-date">
								<view class="list-day"></view>
								<view class="list-month"></view>
							</view>
							<view class="list-thumb"></view>
							<view class="list-info">
								<view class="list-title"></view>
								<view class="list-title list-title--short"></view>
								<view class="list-price"></view>
								<view class="list-actions">
									<view class="list-link"></view>
									<view class="list-btn"></view>
								</view>
							</view>
						</view>
					</view>
					<view class="style-name-wrapper">
						<text class="style-name">{{ style.name }}</text>
						<text class="style-tip">{{ style.tip || '可按店铺场景自由切换' }}</text>
					</view>
					<view class="check-icon" v-if="displayMode === style.value">
						<u-icon name="checkmarkempty" size="28" color="#fff"></u-icon>
					</view>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
import { GOODS_DISPLAY_STYLE_LIST } from './decorateShopConfig';

export default {
	data() {
		return {
			statusBarHeight: 0,
			currentIndex: 1,
			displayMode: 'shoujihao',
			sortType: 'updated',
			defaultShow: '商城',
			showMoreTitle: false,
			showSortPicker: false,
			privacyType: 'public',
			showPrivacyPicker: false,
			showDisplayPicker: false,
		};
	},
	computed: {
		sortLabel() {
			return this.sortType === 'updated' ? '按更新时间排序' : '按发布时间排序';
		},
		privacyLabel() {
			return this.privacyType === 'public' ? '公开：所有粉丝可见' : '私密：仅自己可见';
		},
		displayStyles() {
			return GOODS_DISPLAY_STYLE_LIST.map(item => ({
				name: item.name,
				value: item.id,
				tip: item.tip,
			}));
		},
		currentStyle() {
			return this.displayStyles[this.currentIndex] || this.displayStyles[0];
		},
		isCardCategory() {
			return ['waterfall', 'shoujihao'].includes(this.displayMode);
		},
	},
	onLoad(options) {
		const sys = uni.getSystemInfoSync();
		this.statusBarHeight = sys.statusBarHeight || 0;
		if (options && options.mode) {
			this.displayMode = decodeURIComponent(options.mode);
			console.log('displayMode', this.displayMode);
			const matched = GOODS_DISPLAY_STYLE_LIST.find(m => m.id === this.displayMode);
			if (matched) {
				this.defaultShow = matched.name;
				const idx = GOODS_DISPLAY_STYLE_LIST.findIndex(m => m.id === this.displayMode);
				if (idx >= 0) this.currentIndex = idx;
			}
		}
		if (options && options.showMoreTitle) this.showMoreTitle = options.showMoreTitle === '1';
		if (options && options.sortType) this.sortType = options.sortType;
	},
	methods: {
		onSwiperChange(e) {
			const idx = e.detail.current || 0;
			this.currentIndex = idx;
			const item = this.displayStyles[idx];
			if (item) {
				this.displayMode = item.value;
				this.defaultShow = item.name;
			}
		},
		goBack() {
			uni.navigateBack();
		},
		selectSort(type) {
			this.sortType = type;
			this.showSortPicker = false;
		},
		selectPrivacy(type) {
			this.privacyType = type;
		},
		confirmPrivacy() {
			this.showPrivacyPicker = false;
		},
		selectStyle(value) {
			const matched = GOODS_DISPLAY_STYLE_LIST.find(m => m.id === value);
			if (matched) {
				this.defaultShow = matched.name;
				this.displayMode = matched.id;
				const idx = GOODS_DISPLAY_STYLE_LIST.findIndex(m => m.id === value);
				if (idx >= 0) this.currentIndex = idx;
			}
			this.showDisplayPicker = false;
		},
		finish() {
			const channel = this.getOpenerEventChannel && this.getOpenerEventChannel();
			if (channel) {
				channel.emit('productEditorDone', {
					displayMode: this.displayMode,
					privacyType: this.privacyType,
					sortType: this.sortType,
					showMoreTitle: this.showMoreTitle,
				});
			}
			uni.navigateBack();
		},
	},
};
</script>

<style scoped lang="scss">
.page { height: 100vh; display: flex; flex-direction: column; background: #f8f8f8; }
.custom-navbar { background: #fff; border-bottom: 1rpx solid #eee; }
.navbar-row { height: 88rpx; display: flex; align-items: center; justify-content: space-between; padding: 0 24rpx; }
.nav-left, .nav-right { width: 80rpx; }
.nav-title { flex: 1; text-align: center; font-size: 34rpx; font-weight: 600; color: #1a1a1a; }
.content { flex: 1; height: 0; padding: 18rpx 20rpx 0; box-sizing: border-box; }

/* Swiper 预览区 */
.preview-swiper { height: 420rpx; }
.card-wrap { display: flex; justify-content: center; align-items: center; height: 100%; }
.preview-large-card {
	width: 540rpx;
	height: 380rpx;
	border-radius: 20rpx;
	background: #fff;
	box-shadow: 0 10rpx 32rpx rgba(0,0,0,.08);
	padding: 18rpx;
	box-sizing: border-box;
	display: flex;
	flex-direction: column;
	transition: transform 0.25s ease;
}
.preview-large-card--waterfall { background: linear-gradient(180deg, #fafbff 0%, #f3f1ff 100%); }
.preview-large-card--shoujihao { background: linear-gradient(180deg, #fffbf5 0%, #fff1e6 100%); }
.preview-large-card--moments { background: linear-gradient(180deg, #f7fbff 0%, #eef4ff 100%); }
.preview-large-card--list { background: linear-gradient(180deg, #fafbfc 0%, #f0f2f5 100%); }

.large-card-topbar {
	display: flex;
	align-items: center;
	justify-content: space-between;
	margin-bottom: 16rpx;
}
.large-tab-row { display: flex; align-items: center; gap: 20rpx; }
.large-tab { font-size: 24rpx; color: #9ca3af; line-height: 1; }
.large-tab.active { color: #4b5563; font-weight: 600; }
.large-grid-icon {
	width: 32rpx;
	height: 32rpx;
	display: grid;
	grid-template-columns: repeat(3, 1fr);
	grid-template-rows: repeat(3, 1fr);
	gap: 3rpx;
	&::before {
		content: '';
		grid-column: 1 / 4;
		grid-row: 1;
		background: #c4cad4;
		border-radius: 2rpx;
	}
	&::after {
		content: '';
		grid-column: 1 / 4;
		grid-row: 2 / 4;
		background: #c4cad4;
		border-radius: 2rpx;
	}
}
.large-card-body { flex: 1; display: flex; min-height: 0; }

/* 瀑布流大预览 */
.preview-waterfall-large {
	width: 100%;
	flex: 1;
	display: flex;
	flex-direction: column;
	gap: 16rpx;
	justify-content: space-between;
	padding: 4rpx 2rpx;
}
.waterfall-large-item {
	width: 100%;
	height: 140rpx;
	background: linear-gradient(135deg, #8f7cff 0%, #c7b6ff 100%);
	border-radius: 16rpx;
	box-shadow: 0 6rpx 16rpx rgba(143, 124, 255, 0.22);

	&:last-child {
		width: 82%;
	}
}

/* 商城大预览 */
.preview-mall-large {
	width: 100%;
	display: grid;
	grid-template-columns: 1fr 1fr;
	gap: 14rpx;
	padding: 4rpx 2rpx;
}
.mall-large-card {
	background: #fff;
	border-radius: 14rpx;
	padding: 10rpx;
	box-shadow: 0 4rpx 14rpx rgba(15, 23, 42, 0.07);
	display: flex;
	flex-direction: column;
	gap: 8rpx;
}
.mall-large-img {
	height: 120rpx;
	border-radius: 10rpx;
	background: linear-gradient(135deg, #ffb86b 0%, #ff7a7a 100%);
}
.mall-large-title {
	height: 12rpx;
	border-radius: 999rpx;
	background: linear-gradient(90deg, #d1d5db 0%, #e5e7eb 100%);
}
.mall-large-title--short { width: 65%; }
.mall-large-price-row {
	display: flex;
	align-items: center;
	justify-content: space-between;
	margin-top: auto;
}
.mall-large-price {
	width: 80rpx;
	height: 16rpx;
	border-radius: 999rpx;
	background: linear-gradient(90deg, #ff4d43 0%, #ff8a72 100%);
}
.mall-large-cart {
	width: 28rpx;
	height: 28rpx;
	border-radius: 50%;
	background: rgba(139, 178, 245, 0.2);
	display: flex;
	align-items: center;
	justify-content: center;
	&::before {
		content: '';
		width: 14rpx;
		height: 14rpx;
		border: 2rpx solid #6ea8f2;
		border-radius: 3rpx;
	}
}

/* 朋友圈大预览 */
.preview-moments-large {
	width: 100%;
	padding: 8rpx 4rpx;
}
.moments-large-item {
	display: flex;
	align-items: flex-start;
	gap: 16rpx;
	background: rgba(255,255,255,0.72);
	border-radius: 16rpx;
	padding: 14rpx;
	box-shadow: inset 0 0 0 1rpx rgba(52, 117, 245, 0.06);
}
.moments-large-avatar {
	width: 64rpx;
	height: 64rpx;
	border-radius: 16rpx;
	flex-shrink: 0;
	background:
		radial-gradient(circle at 35% 32%, rgba(255,255,255,0.9) 0 18%, transparent 19%),
		linear-gradient(135deg, #57c7ff 0%, #3475f5 58%, #7d8cff 100%);
	box-shadow: 0 6rpx 14rpx rgba(52, 117, 245, 0.22);
}
.moments-large-content {
	flex: 1;
	min-width: 0;
	display: flex;
	flex-direction: column;
	gap: 10rpx;
}
.moments-large-name {
	width: 45%;
	height: 16rpx;
	border-radius: 999rpx;
	background: linear-gradient(90deg, #315d9f 0%, #5b84c5 100%);
}
.moments-large-text {
	width: 65%;
	height: 10rpx;
	border-radius: 999rpx;
	background: linear-gradient(90deg, rgba(49, 93, 159, 0.20) 0%, rgba(52, 117, 245, 0.07) 100%);
}
.moments-large-text--long { width: 92%; }
.moments-large-grid {
	display: grid;
	grid-template-columns: repeat(3, 1fr);
	gap: 8rpx;
	margin-top: 4rpx;
}
.moments-large-photo {
	height: 72rpx;
	border-radius: 10rpx;
	background: linear-gradient(135deg, #9ee7ff 0%, #5bb8ff 48%, #6d8cff 100%);
	box-shadow: 0 3rpx 8rpx rgba(52, 117, 245, 0.14);
}
.moments-large-photo--2 { background: linear-gradient(135deg, #c9f4dc 0%, #65d7a0 48%, #4facfe 100%); }
.moments-large-photo--3 { background: linear-gradient(135deg, #d7d8ff 0%, #8b8dff 45%, #57c7ff 100%); }
.moments-large-footer {
	display: flex;
	align-items: center;
	justify-content: space-between;
	margin-top: 4rpx;
	width: 92%;
}
.moments-large-time {
	width: 70rpx;
	height: 10rpx;
	border-radius: 999rpx;
	background: rgba(49, 93, 159, 0.18);
}
.moments-large-dots {
	width: 40rpx;
	height: 12rpx;
	border-radius: 999rpx;
	background:
		radial-gradient(circle at 10rpx 50%, #8aa6d4 0 3rpx, transparent 4rpx),
		radial-gradient(circle at 20rpx 50%, #8aa6d4 0 3rpx, transparent 4rpx),
		radial-gradient(circle at 30rpx 50%, #8aa6d4 0 3rpx, transparent 4rpx),
		rgba(52, 117, 245, 0.08);
}

/* 列表大预览 */
.preview-list-large {
	width: 100%;
	padding: 4rpx 2rpx;
	display: flex;
	flex-direction: column;
	gap: 16rpx;
}
.list-large-row {
	display: flex;
	align-items: flex-start;
	gap: 14rpx;
	background: #fff;
	border-radius: 14rpx;
	padding: 14rpx;
	box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.06);
}
.list-large-date-col {
	width: 52rpx;
	display: flex;
	flex-direction: column;
	align-items: flex-start;
	gap: 8rpx;
	flex-shrink: 0;
	padding-top: 2rpx;
}
.list-large-day {
	width: 40rpx;
	height: 22rpx;
	border-radius: 8rpx;
	background: linear-gradient(90deg, #2d3748 0%, #5b6472 100%);
}
.list-large-day--2 { background: linear-gradient(90deg, #4a5568 0%, #718096 100%); }
.list-large-month {
	width: 32rpx;
	height: 12rpx;
	border-radius: 999rpx;
	background: #a7b0bd;
}
.list-large-thumb {
	width: 80rpx;
	height: 80rpx;
	border-radius: 14rpx;
	flex-shrink: 0;
	background: linear-gradient(135deg, #fff4d5 0%, #ffb86b 48%, #ff7a7a 100%);
	box-shadow: 0 6rpx 14rpx rgba(255, 122, 122, 0.18);
}
.list-large-thumb--2 { background: linear-gradient(135deg, #e0f2ff 0%, #7bc8ff 48%, #8b7dff 100%); }
.list-large-info {
	flex: 1;
	min-width: 0;
	display: flex;
	flex-direction: column;
	gap: 8rpx;
}
.list-large-title {
	height: 12rpx;
	width: 95%;
	border-radius: 999rpx;
	background: linear-gradient(90deg, #454b55 0%, #a8b0bd 100%);
}
.list-large-title--short {
	width: 62%;
	background: linear-gradient(90deg, #cdd4de 0%, #eef2f7 100%);
}
.list-large-price {
	width: 70rpx;
	height: 14rpx;
	border-radius: 999rpx;
	background: linear-gradient(90deg, #ff4d43 0%, #ff8a72 100%);
}
.list-large-action-row {
	display: flex;
	align-items: center;
	justify-content: space-between;
	width: 96%;
	margin-top: 2rpx;
}
.list-large-link {
	width: 60rpx;
	height: 10rpx;
	border-radius: 999rpx;
	background: #576b95;
}
.list-large-btn {
	width: 56rpx;
	height: 28rpx;
	border-radius: 8rpx;
	border: 3rpx solid #2eb451;
	box-sizing: border-box;
}

.style-name { text-align: center; font-size: 34rpx; color: #374151; font-weight: 600; margin-top: 18rpx; }
.dots { display: flex; justify-content: center; gap: 16rpx; margin: 14rpx 0 24rpx; }
.dot { width: 14rpx; height: 14rpx; border-radius: 50%; background: #ddd; transition: all 0.2s ease; }
.dot.active { background: #43c16b; width: 28rpx; border-radius: 7rpx; }

.cell { background: #fff; border-radius: 14rpx; margin-bottom: 16rpx; min-height: 96rpx; padding: 0 24rpx; display: flex; align-items: center; justify-content: space-between; }
.cell-label { font-size: 36rpx; color: #222; font-weight: 400; }
.cell-right { display: flex; align-items: center; gap: 8rpx; max-width: 65%; }
.cell-value { font-size: 34rpx; color: #333; font-weight: 400; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }

.panel { background: #fff; border-radius: 14rpx; overflow: hidden; margin-bottom: 16rpx; }
.row { min-height: 96rpx; padding: 0 24rpx; display: flex; align-items: center; justify-content: space-between; }
.divider { height: 1rpx; background: #f1f1f1; margin: 0 24rpx; }
.row-left { font-size: 34rpx; color: #333; }

.bottom-space { height: 30rpx; }
.footer { background: #fff; padding: 12rpx 18rpx 0; border-top: 1rpx solid #eee; }
.done-btn { height: 86rpx; border-radius: 43rpx; background: linear-gradient(135deg,#44c56d,#31ad55); color: #fff; font-size: 34rpx; font-weight: 500; display: flex; align-items: center; justify-content: center; }
.safe-area { height: env(safe-area-inset-bottom); }

/* 排序选择弹窗 */
.picker-mask {
	position: fixed;
	top: 0;
	left: 0;
	right: 0;
	bottom: 0;
	background: rgba(0, 0, 0, 0.5);
	z-index: 100;
}

.picker-popup {
	position: fixed;
	bottom: 0;
	left: 0;
	right: 0;
	background: #fff;
	border-radius: 24rpx 24rpx 0 0;
	padding-bottom: env(safe-area-inset-bottom);
	z-index: 101;
	transform: translateY(100%);
	transition: transform 0.3s ease;

	&.show {
		transform: translateY(0);
	}
}

.picker-option {
	display: flex;
	align-items: center;
	justify-content: space-between;
	height: 100rpx;
	padding: 0 32rpx;
	font-size: 34rpx;
	color: #333;

	&.active {
		.option-text {
			color: #43c16b;
		}
	}
}

.option-text {
	font-size: 34rpx;
	color: #333;
}

.picker-cancel {
	height: 100rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	font-size: 34rpx;
	color: #999;
	border-top: 1rpx solid #f1f1f1;
	margin-top: 12rpx;
}

/* 隐私设置弹窗 */
.privacy-popup {
	position: fixed;
	bottom: 0;
	left: 0;
	right: 0;
	background: #fff;
	border-radius: 24rpx 24rpx 0 0;
	padding: 32rpx;
	padding-bottom: calc(32rpx + env(safe-area-inset-bottom));
	z-index: 101;
	transform: translateY(100%);
	transition: transform 0.3s ease;

	&.show {
		transform: translateY(0);
	}
}

.privacy-item {
	display: flex;
	align-items: center;
	gap: 24rpx;
	padding: 24rpx 0;

	&:first-child {
		border-bottom: 1rpx solid #f1f1f1;
	}
}

.radio {
	width: 44rpx;
	height: 44rpx;
	border: 3rpx solid #ddd;
	border-radius: 50%;
	display: flex;
	align-items: center;
	justify-content: center;
	flex-shrink: 0;

	&.active {
		border-color: #43c16b;
	}
}

.radio-inner {
	width: 24rpx;
	height: 24rpx;
	background: #43c16b;
	border-radius: 50%;
}

.privacy-info {
	flex: 1;
}

.privacy-title {
	display: flex;
	align-items: center;
	gap: 12rpx;
	margin-bottom: 8rpx;
}

.title-text {
	font-size: 36rpx;
	color: #333;
	font-weight: 500;
}

.privacy-desc {
	font-size: 28rpx;
	color: #999;
}

.privacy-confirm {
	height: 96rpx;
	background: #43c16b;
	border-radius: 48rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	font-size: 36rpx;
	color: #fff;
	font-weight: 500;
	margin-top: 16rpx;
}

/* 展示方式选择弹窗 - 风格预览卡片 */
.style-popup {
	position: fixed;
	bottom: 0;
	left: 0;
	right: 0;
	background: #f8fafb;
	z-index: 101;
	transform: translateY(100%);
	transition: transform 0.3s ease;
	border-radius: 28rpx 28rpx 0 0;
	padding-bottom: env(safe-area-inset-bottom);

	&.show {
		transform: translateY(0);
	}
}

.style-popup-header {
	display: flex;
	align-items: flex-start;
	justify-content: space-between;
	padding: 28rpx 28rpx 12rpx;
}

.style-title-area {
	display: flex;
	flex-direction: column;
	gap: 6rpx;

	.title {
		font-size: 34rpx;
		font-weight: 600;
		color: #1a1a1a;
	}

	.desc {
		font-size: 24rpx;
		color: #999;
	}
}

.close-btn {
	width: 56rpx;
	height: 56rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	border-radius: 50%;
	background: #f3f4f6;
}

.style-grid {
	display: flex;
	flex-wrap: wrap;
	justify-content: space-between;
	align-content: flex-start;
	gap: 14rpx;
	padding: 16rpx 20rpx 28rpx;
}

.style-card {
	display: flex;
	flex-direction: column;
	align-items: center;
	width: calc((100% - 42rpx) / 4);
	min-width: 0;
	padding: 0;
	background: #fff;
	border: 2rpx solid #ebedf2;
	border-radius: 18rpx;
	transition: all 0.3s ease;
	position: relative;
	overflow: hidden;
	box-shadow: 0 6rpx 18rpx rgba(31, 41, 55, 0.06);

	&.active {
		background: linear-gradient(180deg, #f8fbff 0%, #eef6ff 100%);
		border-color: #3b82f6;
		box-shadow: 0 10rpx 24rpx rgba(59, 130, 246, 0.16);
		transform: translateY(-2rpx);

		.check-icon {
			opacity: 1;
			transform: scale(1);
		}

		.style-name {
			color: #1867c0;
		}

		.style-tip {
			color: #5f89bf;
		}
	}

	.card-preview {
		width: 100%;
		height: 108rpx;
		background: linear-gradient(180deg, #f7f9fc 0%, #eef2f9 100%);
		display: flex;
		flex-direction: column;
		align-items: stretch;
		justify-content: flex-start;
		padding: 10rpx;
		box-sizing: border-box;
		position: relative;
		gap: 8rpx;

		.preview-topbar {
			width: 42%;
			height: 10rpx;
			border-radius: 999rpx;
			background: linear-gradient(90deg, #d9dee8 0%, #eef2f7 100%);
		}

		&--waterfall {
			.preview-topbar {
				width: 46%;
			}
		}

		&--shoujihao {
			.preview-topbar {
				width: 34%;
			}
		}

		&--moments {
			gap: 7rpx;

			.preview-topbar {
				width: 30%;
			}
		}

		&--list {
			flex-direction: row;
			align-items: flex-start;
			gap: 7rpx;

			.preview-topbar {
				display: none;
			}
		}
	}

	.preview-list {
		width: 100%;
		flex: 1;
		display: flex;
		align-items: flex-start;
		gap: 7rpx;
		padding: 5rpx 2rpx 0;
		box-sizing: border-box;

		.list-date {
			width: 25rpx;
			display: flex;
			flex-direction: column;
			align-items: flex-start;
			gap: 5rpx;
			flex-shrink: 0;
		}

		.list-day {
			width: 22rpx;
			height: 12rpx;
			border-radius: 5rpx;
			background: linear-gradient(90deg, #2d3748 0%, #5b6472 100%);
		}

		.list-month {
			width: 17rpx;
			height: 7rpx;
			border-radius: 999rpx;
			background: #a7b0bd;
		}

		.list-thumb {
			width: 38rpx;
			height: 38rpx;
			border-radius: 7rpx;
			background: linear-gradient(135deg, #fff4d5 0%, #ffb86b 48%, #ff7a7a 100%);
			box-shadow: 0 4rpx 10rpx rgba(255, 122, 122, 0.18);
			flex-shrink: 0;
		}

		.list-info {
			flex: 1;
			min-width: 0;
			display: flex;
			flex-direction: column;
			gap: 5rpx;
		}

		.list-title {
			height: 7rpx;
			width: 92%;
			border-radius: 999rpx;
			background: linear-gradient(90deg, #454b55 0%, #a8b0bd 100%);
		}

		.list-title--short {
			width: 64%;
			background: linear-gradient(90deg, #cdd4de 0%, #eef2f7 100%);
		}

		.list-price {
			width: 34rpx;
			height: 8rpx;
			border-radius: 999rpx;
			background: linear-gradient(90deg, #ff4d43 0%, #ff8a72 100%);
		}

		.list-actions {
			margin-top: 1rpx;
			display: flex;
			align-items: center;
			justify-content: space-between;
			width: 94%;
		}

		.list-link {
			width: 28rpx;
			height: 6rpx;
			border-radius: 999rpx;
			background: #576b95;
		}

		.list-btn {
			width: 24rpx;
			height: 13rpx;
			border-radius: 5rpx;
			border: 2rpx solid #2eb451;
			box-sizing: border-box;
		}
	}

	.preview-waterfall {
		width: 100%;
		flex: 1;
		display: flex;
		flex-direction: column;
		gap: 8rpx;
		justify-content: space-between;

		.waterfall-item {
			width: 100%;
			height: 34rpx;
			background: linear-gradient(135deg, #8f7cff 0%, #c7b6ff 100%);
			border-radius: 10rpx;

			&:last-child {
				width: 82%;
			}
		}
	}

	.preview-mall {
		width: 100%;
		flex: 1;
		display: flex;
		gap: 8rpx;
		justify-content: center;
		align-items: stretch;

		.mall-card {
			display: flex;
			flex-direction: column;
			gap: 5rpx;
			background-color: #fff;
			padding: 6rpx;
			border-radius: 8rpx;
			box-shadow: 0 3rpx 8rpx rgba(15, 23, 42, 0.08);
			flex: 1;
			max-width: 62rpx;

			.card-img {
				width: 100%;
				height: 42rpx;
				background: linear-gradient(135deg, #ffb86b 0%, #ff7a7a 100%);
				border-radius: 6rpx;
			}

			.card-title {
				height: 8rpx;
				background: linear-gradient(90deg, #dde2ea 0%, #f4f6fa 100%);
				border-radius: 999rpx;
			}

			.card-price {
				height: 7rpx;
				width: 60%;
				background: linear-gradient(90deg, #ff7b6d 0%, #ff9d76 100%);
				border-radius: 999rpx;
			}
		}
	}

	.preview-moments {
		width: 100%;
		flex: 1;
		display: flex;
		align-items: stretch;
		justify-content: center;

		.moments-feed-item {
			display: flex;
			align-items: flex-start;
			gap: 7rpx;
			width: 100%;
			min-height: 72rpx;
			padding: 4rpx 5rpx 5rpx;
			box-sizing: border-box;
			border-radius: 10rpx;
			background: linear-gradient(180deg, rgba(255, 255, 255, 0.72) 0%, rgba(235, 244, 255, 0.62) 100%);
			box-shadow: inset 0 0 0 1rpx rgba(52, 117, 245, 0.06);
		}

		.moments-avatar {
			width: 24rpx;
			height: 24rpx;
			border-radius: 7rpx;
			background:
				radial-gradient(circle at 35% 32%, rgba(255,255,255,0.9) 0 18%, transparent 19%),
				linear-gradient(135deg, #57c7ff 0%, #3475f5 58%, #7d8cff 100%);
			flex-shrink: 0;
			box-shadow: 0 3rpx 8rpx rgba(52, 117, 245, 0.22);
		}

		.moments-content {
			flex: 1;
			min-width: 0;
			display: flex;
			flex-direction: column;
			gap: 5rpx;
		}

		.moments-name {
			width: 50%;
			height: 8rpx;
			border-radius: 999rpx;
			background: linear-gradient(90deg, #315d9f 0%, #5b84c5 100%);
		}

		.moments-text {
			width: 66%;
			height: 6rpx;
			border-radius: 999rpx;
			background: linear-gradient(90deg, rgba(49, 93, 159, 0.20) 0%, rgba(52, 117, 245, 0.07) 100%);
		}

		.moments-text--long {
			width: 88%;
		}

		.moments-photo-row {
			display: flex;
			gap: 5rpx;
			margin-top: 2rpx;
		}

		.moments-photo {
			width: 23rpx;
			height: 23rpx;
			border-radius: 6rpx;
			background: linear-gradient(135deg, #9ee7ff 0%, #5bb8ff 48%, #6d8cff 100%);
			box-shadow: 0 2rpx 5rpx rgba(52, 117, 245, 0.14);

			&:nth-child(2) {
				background: linear-gradient(135deg, #c9f4dc 0%, #65d7a0 48%, #4facfe 100%);
			}

			&:nth-child(3) {
				background: linear-gradient(135deg, #d7d8ff 0%, #8b8dff 45%, #57c7ff 100%);
			}
		}

		.moments-footer-line {
			margin-top: 0;
			display: flex;
			align-items: center;
			justify-content: space-between;
			width: 94%;
		}

		.moments-time {
			width: 28rpx;
			height: 5rpx;
			border-radius: 999rpx;
			background: rgba(49, 93, 159, 0.18);
		}

		.moments-more-dot {
			width: 17rpx;
			height: 8rpx;
			border-radius: 999rpx;
			background:
				radial-gradient(circle at 5rpx 50%, #8aa6d4 0 2rpx, transparent 2.5rpx),
				radial-gradient(circle at 12rpx 50%, #8aa6d4 0 2rpx, transparent 2.5rpx),
				rgba(52, 117, 245, 0.08);
		}
	}

	.style-name-wrapper {
		width: 100%;
		padding: 12rpx 10rpx 14rpx;
		text-align: center;
		box-sizing: border-box;
		display: flex;
		flex-direction: column;
		gap: 4rpx;

		.style-name {
			font-size: 22rpx;
			color: #1f2937;
			font-weight: 600;
		}

		.style-tip {
			font-size: 18rpx;
			color: #98a2b3;
			line-height: 1.3;
		}
	}

	.check-icon {
		position: absolute;
		top: 10rpx;
		right: 10rpx;
		width: 30rpx;
		height: 30rpx;
		background: linear-gradient(135deg, #3b82f6 0%, #60a5fa 100%);
		border-radius: 50%;
		display: flex;
		align-items: center;
		justify-content: center;
		opacity: 0;
		transform: scale(0);
		transition: all 0.3s ease;
		z-index: 10;
	}
}
</style>