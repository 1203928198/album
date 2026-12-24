<template>
	<view class="page">
		<view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-row">
				<view class="nav-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<view class="nav-title">公告和文本</view>
				<view class="nav-right"></view>
			</view>
		</view>

		<scroll-view scroll-y class="content">
			<swiper
				class="preview-swiper"
				:current="currentIndex"
				circular
				@change="onSwiperChange"
			>
				<swiper-item v-for="item in modeList" :key="item.id">
					<view class="preview-card">
						<text class="preview-text" :class="'preview-text--' + item.id">{{ item.sample }}</text>
					</view>
				</swiper-item>
			</swiper>

			<view class="style-name">{{ currentMode.name }}</view>
			<view class="dots">
				<view
					v-for="(item, idx) in modeList"
					:key="item.id"
					class="dot"
					:class="{ active: idx === currentIndex }"
					@click="currentIndex = idx"
				/>
			</view>

			<view class="cell" @click="showModePicker = true">
				<text class="cell-label">模块样式</text>
				<view class="cell-right">
					<text class="cell-value">{{ currentMode.name }}</text>
					<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
				</view>
			</view>

			<!-- 模块样式选择弹窗 -->
			<u-popup v-model="showModePicker" mode="bottom" border-radius="24" :mask-close-able="true">
				<view class="style-picker-popup">
					<view class="style-picker-list">
						<view
							v-for="(item, idx) in modeList"
							:key="item.id"
							class="style-picker-item"
							:class="{ active: idx === currentIndex }"
							@click="selectMode(idx)"
						>
							<text class="style-picker-text">{{ item.name }}</text>
							<u-icon v-if="idx === currentIndex" name="checkbox-mark" color="#42c36b" size="32"></u-icon>
						</view>
					</view>
					<view class="style-picker-cancel" @click="showModePicker = false">取消</view>
				</view>
			</u-popup>

			<view class="cell" @click="showPrivacyPicker = true">
				<text class="cell-label">谁可以看</text>
				<view class="cell-right">
					<text class="cell-value">{{ privacyLabel }}</text>
					<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
				</view>
			</view>

			<view class="input-wrap">
				<textarea
					v-model="content"
					class="text-input"
					:placeholder="currentMode.placeholder"
					maxlength="200"
				/>
				<text class="count">{{ contentLength }}/200</text>
			</view>

			<view v-if="currentMode.id === 'link'" class="cell" @click="selectLinkPage">
				<text class="cell-label">跳转页面</text>
				<view class="cell-right">
					<text class="cell-value">{{ linkItem ? truncateLinkItemName(linkItem) : '可不选（可填充活动）' }}</text>
					<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
				</view>
			</view>

			<view class="bottom-space"></view>
		</scroll-view>

		<view class="footer">
			<view class="done-btn" :class="{ disabled: !doneEnabled }" @click="finish">完成</view>
			<view class="safe-area"></view>
		</view>

		<!-- 隐私设置选择弹窗 -->
		<view v-if="showPrivacyPicker" class="picker-mask" @click="showPrivacyPicker = false"></view>
		<view v-if="showPrivacyPicker" class="privacy-popup show">
			<view class="privacy-item" @click="selectPrivacy('public')">
				<view class="radio" :class="{ active: privacyType === 'public' }">
					<view v-if="privacyType === 'public'" class="radio-inner"></view>
				</view>
				<view class="privacy-info">
					<view class="privacy-title">
						<u-icon name="lock" :color="privacyType === 'public' ? '#43c16b' : '#666'" size="32"></u-icon>
						<text class="title-text">公开</text>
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
						<text class="title-text">私密</text>
					</view>
					<text class="privacy-desc">仅自己可见</text>
				</view>
			</view>
			<view class="privacy-confirm" @click="confirmPrivacy">确定</view>
		</view>
	</view>
</template>

<script>
import { ANNOUNCEMENT_MODE_LIST, TIME_OPTIONS } from './decorateShopConfig.js';

export default {
	data() {
		return {
			statusBarHeight: 0,
			currentIndex: 0,
			content: '',
			showModePicker: false,
			modeList: ANNOUNCEMENT_MODE_LIST,
			privacyType: 'public',
			showPrivacyPicker: false,
			linkItem: null,
		};
	},
	computed: {
		currentMode() {
			return this.modeList[this.currentIndex] || this.modeList[0];
		},
		contentLength() {
			return (this.content || '').length;
		},
		doneEnabled() {
			return this.contentLength > 0;
		},
		privacyLabel() {
			return this.privacyType === 'public' ? '公开：所有粉丝可见' : '私密：仅自己可见';
		},
	},
	onLoad(options) {
			const sys = uni.getSystemInfoSync();
			this.statusBarHeight = sys.statusBarHeight || 0;

			const eventChannel = this.getOpenerEventChannel();
			eventChannel.on('acceptDataFromOpenerPage', (data) => {
				console.log('acceptDataFromOpenerPage', data);

				this.content = data.content || '';
				this.privacyType = data.privacyType || 'public';
				this.currentIndex = ANNOUNCEMENT_MODE_LIST.findIndex(item => item.id === data.mode);
				this.linkItem = data.linkItem || null;
			});
		},
	methods: {
		goBack() {
			uni.navigateBack();
		},
		onSwiperChange(e) {
			this.currentIndex = e.detail.current || 0;
			if (this.modeList[this.currentIndex] && this.modeList[this.currentIndex].id === 'link') {
				this.loadLinkItemDetail();
			}
		},
		selectMode(idx) {
			this.currentIndex = idx;
			this.showModePicker = false;
		},
		selectPrivacy(type) {
			this.privacyType = type;
		},
		confirmPrivacy() {
			this.showPrivacyPicker = false;
		},
		getFullLinkItemName(item) {
			if (!item) return '可不选（可填充活动）';

			if (item.itemType === 'product' && item.product) {
				
				let title = '无标题';
				if (item.product.name && item.product.name.length > 0) {
					title = item.product.name;
				} else if (item.product.description && item.product.description.length > 0) {
					title = item.product.description;
				}
				return `商品：${title}`;
			}
			if (item.itemType === 'tag' && item.tag) return `标签：${item.tag.categoryName || '未命名分类'}`;
			if (item.itemType === 'tagGroup' && item.tagGroup) return `标签组：${item.tagGroup.categoryName || '未命名分类'}`;
			if (item.itemType === 'time') {
				// 时间类型：按 timeKey 从 TIME_OPTIONS 关联显示名称
				const opt = TIME_OPTIONS.find((o) => o.key === item.timeKey);
				const name = (opt && opt.name) || '';
				return name ? `时间：${name}` : '可不选（可填充活动）';
			}
			if (item.itemType === 'friend') {
				const name = (item.friend && (item.friend.nickname || item.friend.memo)) || '';
				return name ? `好友：${name}` : '可不选（可填充活动）';
			}
			if (item.itemType === 'pdf') {
				const name = item.pdf && (item.pdf.name || item.pdf.fileName);
				return name ? `PDF：${name}` : '可不选（可填充活动）';
			}
			return '可不选（可填充活动）';
		},
		truncateLinkItemName(item) {
			const full = this.getFullLinkItemName(item);
			return full.length > 15 ? full.slice(0, 10) + '...' : full;
		},
		selectLinkPage() {
			const item = this.linkItem;
			
			let type = 'product';
			let selectedIdParam = '';
			
			if (item) {
				if (item.itemType === 'product' && item.productId) {
					type = 'product';
					selectedIdParam = `&selectedProductId=${item.productId}`;
				} else if (item.itemType === 'tag' && item.tagId) {
					type = 'tag';
					selectedIdParam = `&selectedTagId=${item.tagId}`;
				} else if (item.itemType === 'tagGroup' && item.tagGroupId) {
					type = 'tagGroup';
					selectedIdParam = `&selectedTagGroupId=${item.tagGroupId}`;
				} else if (item.itemType === 'time' && item.timeKey) {
					type = 'time';
					selectedIdParam = `&selectedTimeKey=${item.timeKey}`;
				} else if (item.itemType === 'friend' && item.friendId) {
					type = 'friend';
					selectedIdParam = `&selectedFriendId=${item.friendId}`;
				} else if (item.itemType === 'pdf' && item.pdfId) {
					type = 'pdf';
					selectedIdParam = `&selectedPdfId=${item.pdfId}`;
				}
			}
			
			uni.$off('productSelected');
			uni.$on('productSelected', (data) => {
				const ids = data && data.ids ? data.ids : data;
				const resultType = data && data.type ? data.type : 'product';
				const records = data && Array.isArray(data.records) ? data.records : [];
				const record = records.length ? records[0] : null;
				
				if (ids && ids.length > 0) {
					// 单选时优先直接使用返回的实体 record，不再请求后台
					if (record) {
						this.applySelectedRecord(record, resultType);
					} else {
						this.fetchProductDetails(ids, resultType);
					}
				} else {
					this.linkItem = null;
				}
				uni.$off('productSelected');
			});

			uni.navigateTo({
				url: `/subpages/shop/decorateShop/selectProduct?mode=single&type=${type}${selectedIdParam}`,
			});
		},

		// 单选返回实体时直接构建 linkItem（清理其他类型字段，只保留当前类型）
		applySelectedRecord(record, type) {
			if (type === 'product') {
				this.linkItem = { product: record, productId: record.id, itemType: 'product' };
			} else if (type === 'tag') {
				this.linkItem = { tag: record, tagId: record.id, itemType: 'tag' };
			} else if (type === 'tagGroup') {
				this.linkItem = { tagGroup: record, tagGroupId: record.id, itemType: 'tagGroup' };
			} else if (type === 'time') {
				// 时间类型：只保留时间 key（名称显示时按 TIME_OPTIONS 关联）
				this.linkItem = { timeKey: record.id, itemType: 'time' };
			} else if (type === 'friend') {
				this.linkItem = { friend: record, friendId: record.id, itemType: 'friend' };
			} else if (type === 'pdf') {
				this.linkItem = { pdf: record, pdfId: record.id, itemType: 'pdf' };
			}
		},

		// 根据ID列表批量查询商品详情（单选）
		async loadLinkItemDetail() {
			if (!this.linkItem || !this.linkItem.itemType) {
				return;
			}
			const type = this.linkItem.itemType;

			if (type === 'product') {
				if (!this.linkItem.productId) {
					return;
				}
				const ids = [this.linkItem.productId];
				const products = await this.batchGetProductsByIds(ids, { showLoading: true });
				if (products && products.length > 0) {
					this.linkItem = {
						...this.linkItem,
						product: products[0],
					}
				}
			} else if (type === 'tag') {
				if (!this.linkItem.tagId) {
					return;
				}
				const ids = [this.linkItem.tagId];
				const tags = await this.batchGetCategoriesByIds(ids, 'tag', { showLoading: true });
				if (tags && tags.length > 0) {
					this.linkItem = {
						...this.linkItem,
						tag: tags[0],
					}
				}
			} else if (type === 'tagGroup') {
				if (!this.linkItem.tagGroupId) {
					return;
				}
				const ids = [this.linkItem.tagGroupId];
				const tagGroups = await this.batchGetCategoriesByIds(ids, 'tagGroup', { showLoading: true });
				if (tagGroups && tagGroups.length > 0) {
					this.linkItem = {
						...this.linkItem,
						tagGroup: tagGroups[0],
					}
				}
			} else if (type === 'time') {
				// 时间类型：仅存 timeKey，展示名按 TIME_OPTIONS 关联，无需请求后台
				return;
			} else if (type === 'friend') {
				if (!this.linkItem.friendId) {
					return;
				}
				try {
					const res = await this.$get('/user/follow/following', { searchWords: '' }, { showLoading: true });
					const list = (res && res.code === 200 && res.data && res.data.list) || [];
					const friend = list.find((f) => String(f.id) === String(this.linkItem.friendId));
					if (friend) {
						this.linkItem = {
							...this.linkItem,
							friend,
						}
					}
				} catch (e) {
					console.error('[announcementEditor] 补全好友信息失败', e);
				}
			} else if (type === 'pdf') {
				if (!this.linkItem.pdfId) {
					return;
				}
				try {
					const res = await this.$get('/shop/pdf/getByIds', { ids: [this.linkItem.pdfId].join(',') }, { showLoading: true });
					const list = (res && res.code === 200 && res.data) || [];
					if (list.length > 0) {
						const pdf = { ...list[0], name: list[0].fileName || '未命名.pdf' };
						this.linkItem = {
							...this.linkItem,
							pdf,
						}
					}
				} catch (e) {
					console.error('[announcementEditor] 补全PDF信息失败', e);
				}
			}
		},

		// 根据ID列表批量查询商品详情（单选）
		async fetchProductDetails(ids, type = 'product') {
			if (!ids || ids.length === 0) {
				this.linkItem = null;
				return;
			}

			if (type === 'product') {
				const products = await this.batchGetProductsByIds(ids, { showLoading: true });
				if (products && products.length > 0) {
					this.linkItem = {
						product: products[0],
						productId: products[0].id,
						itemType: 'product'
					};
				}
			} else if (type === 'tag') {
				const tags = await this.batchGetCategoriesByIds(ids, 'tag', { showLoading: true });
				if (tags && tags.length > 0) {
					this.linkItem = {
						tag: tags[0],
						tagId: tags[0].id,
						itemType: 'tag'
					};
				}
			} else if (type === 'tagGroup') {
				const tagGroups = await this.batchGetCategoriesByIds(ids, 'tagGroup', { showLoading: true });
				if (tagGroups && tagGroups.length > 0) {
					this.linkItem = {
						tagGroup: tagGroups[0],
						tagGroupId: tagGroups[0].id,
						itemType: 'tagGroup'
					};
				}
			}
		},
		// 根据ID列表批量查询商品
		async batchGetProductsByIds(productIds, options = {}) {
			if (!productIds || productIds.length === 0) {
				return null;
			}

			try {
				const res = await this.$post('/product/batchGetByIds', productIds, {
					showLoading: options.showLoading !== undefined ? options.showLoading : false,
				});

				if (res && res.code === 200 && res.data && res.data.length > 0) {
					return res.data;
				}

				if (options.showError !== false) {
					uni.showToast({
						title: '获取商品详情失败',
						icon: 'none',
					});
				}
			} catch (e) {
				console.error('[announcementEditor] 批量查询商品失败', e);
				if (options.showError !== false) {
					uni.showToast({
						title: '获取商品详情失败',
						icon: 'none',
					});
				}
			}
			return null;
		},
		// 根据ID列表批量查询分类（标签/标签组）
		async batchGetCategoriesByIds(ids, type, options = {}) {
			if (!ids || ids.length === 0) {
				return null;
			}

			const api = type === 'tag' ? '/product/category/level/2' : '/product/category/level/1';

			try {
				const res = await this.$get(api, {}, {
					showLoading: options.showLoading !== undefined ? options.showLoading : false,
				});

				if (res && res.success && res.data && Array.isArray(res.data)) {
					const idSet = new Set(ids);
					return res.data.filter(item => idSet.has(item.id));
				}

				if (options.showError !== false) {
					uni.showToast({
						title: '获取分类详情失败',
						icon: 'none',
					});
				}
			} catch (e) {
				console.error('[announcementEditor] 批量查询分类失败', e);
				if (options.showError !== false) {
					uni.showToast({
						title: '获取分类详情失败',
						icon: 'none',
					});
				}
			}
			return null;
		},
		finish() {
			if (!this.doneEnabled) return;
			const payload = {
				mode: this.currentMode.id,
				content: this.content,
				privacyType: this.privacyType,
				linkItem: this.linkItem,
			};
			const channel = this.getOpenerEventChannel && this.getOpenerEventChannel();
			if (channel) {
				try {
					channel.emit('announcementEditorDone', payload);
				} catch (e) { /* ignore */ }
			}
			setTimeout(() => {
				uni.navigateBack();
			}, 50);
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
.preview-swiper { height: 220rpx; }
.preview-card {
	margin: 0 auto;
	width: 500rpx;
	min-height: 92rpx;
	border-radius: 14rpx;
	background: #fff;
	box-shadow: 0 6rpx 20rpx rgba(0,0,0,.06);
	padding: 16rpx 20rpx;
	box-sizing: border-box;
	overflow: hidden;
	display: flex;
	align-items: center;
}
.preview-text {
	font-size: 26rpx;
	font-weight: 500;
	line-height: 1.45;
	word-break: break-word;
	width: 100%;
}
.preview-text--single, .preview-text--multi { color: #ffb266; }
.preview-text--link { color: #7aa9de; }
.preview-text--single,
.preview-text--link {
	white-space: nowrap;
	overflow: hidden;
	text-overflow: ellipsis;
}
.preview-text--multi {
	white-space: normal;
	display: -webkit-box;
	-webkit-line-clamp: 2;
	-webkit-box-orient: vertical;
	overflow: hidden;
}
.style-name { text-align: center; font-size: 34rpx; color: #666; font-weight: 600; margin-top: 18rpx; }
.dots { display: flex; justify-content: center; gap: 16rpx; margin: 14rpx 0 24rpx; }
.dot { width: 14rpx; height: 14rpx; border-radius: 50%; background: #ddd; }
.dot.active { background: #43c16b; }
.cell { background: #fff; border-radius: 14rpx; margin-bottom: 16rpx; min-height: 90rpx; padding: 0 24rpx; display: flex; align-items: center; justify-content: space-between; }
.cell-label { font-size: 40rpx; color: #222; }
.cell-right { display: flex; align-items: center; gap: 10rpx; }
.cell-value { font-size: 40rpx; color: #333; font-weight: 400; }
.input-wrap {
	position: relative;
	background: #fff;
	border-radius: 14rpx;
	min-height: 290rpx;
	padding: 20rpx;
	box-sizing: border-box;
	margin-bottom: 16rpx;
}
.text-input {
	width: 100%;
	min-height: 220rpx;
	font-size: 34rpx;
	line-height: 1.5;
	color: #333;
	font-weight: 400;
}
.count { position: absolute; right: 20rpx; bottom: 16rpx; font-size: 32rpx; color: #c7c7c7; }
.bottom-space { height: 30rpx; }
.footer { background: #fff; padding: 12rpx 18rpx 0; border-top: 1rpx solid #eee; }
.done-btn { height: 86rpx; border-radius: 43rpx; background: linear-gradient(135deg,#44c56d,#31ad55); color: #fff; font-size: 34rpx; font-weight: 600; display: flex; align-items: center; justify-content: center; }
.done-btn.disabled { background: #e2f6e9; color: #fff; }
.safe-area { height: env(safe-area-inset-bottom); }

/* 模块样式选择弹窗 */
.style-picker-popup { padding-bottom: env(safe-area-inset-bottom); }
.style-picker-list { padding: 0 32rpx; }
.style-picker-item { display: flex; align-items: center; justify-content: space-between; height: 100rpx; border-bottom: 1rpx solid #f0f0f0; }
.style-picker-item:last-child { border-bottom: none; }
.style-picker-text { font-size: 32rpx; color: #333; }
.style-picker-item.active .style-picker-text { color: #42c36b; font-weight: 600; }
.style-picker-cancel { margin: 20rpx 32rpx; height: 88rpx; border-radius: 44rpx; background: #f5f5f5; color: #666; font-size: 30rpx; display: flex; align-items: center; justify-content: center; }

/* 隐私设置弹窗 */
.picker-mask {
	position: fixed; left: 0; top: 0; right: 0; bottom: 0;
	background: rgba(0,0,0,0.45);
	z-index: 100;
}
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
}
.privacy-item {
	display: flex;
	align-items: center;
	gap: 24rpx;
	padding: 24rpx 0;
}
.privacy-item:first-child {
	border-bottom: 1rpx solid #f1f1f1;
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
}
.radio.active {
	border-color: #43c16b;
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
</style>