<template>
	<view class="page">
		<view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-row">
				<view class="nav-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<view class="nav-title">开屏海报</view>
				<view class="nav-right"></view>
			</view>
		</view>

		<scroll-view scroll-y class="content">
			<!-- 预览区域 -->
			<view class="preview-section">
				<swiper
					class="preview-swiper"
					:current="currentIndex"
					previous-margin="80rpx"
					next-margin="80rpx"
					circular
					@change="onSwiperChange"
				>
					<swiper-item v-for="item in splashStyleList" :key="item.id">
						<view class="card-wrap">
							<!-- 全屏弹窗：海报铺满整屏 -->
							<view v-if="item.id === 'fullscreen'" class="schematic-screen schematic-screen--fullscreen">
								<view class="schematic-poster">
									<view class="schematic-image-icon"></view>
								</view>
							</view>
							<!-- 中间弹窗：中间悬浮一张海报卡片 -->
							<view v-else-if="item.id === 'center'" class="schematic-screen schematic-screen--center">
								<view class="schematic-poster">
									<view class="schematic-image-icon"></view>
								</view>
							</view>
						</view>
					</swiper-item>
				</swiper>

				<view class="style-name">{{ currentStyle.name }}<text v-if="currentStyle.tip" class="style-tip">（{{ currentStyle.tip }}）</text></view>
				<view class="dots">
					<view
						v-for="(item, idx) in splashStyleList"
						:key="item.id"
						class="dot"
						:class="{ active: idx === currentIndex }"
						@click="currentIndex = idx"
					/>
				</view>
			</view>

			<!-- 配置卡片 -->
			<view class="config-card">
				<view class="switch-row">
					<view class="switch-info">
						<text class="switch-title">开屏海报</text>
						<text class="switch-desc">开启后，客户进店先展示海报</text>
					</view>
					<u-switch v-model="enabled" activeColor="#42c36b" size="46"></u-switch>
				</view>

				<view v-if="enabled" class="config-cell" @click="showStylePicker = true">
					<text class="cell-dash">—</text>
					<text class="cell-label">海报样式</text>
					<view class="cell-right">
						<text class="cell-value">{{ currentStyle.name }}</text>
						<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
					</view>
				</view>

				<view v-if="enabled" class="config-cell" @click="showFrequencyPicker = true">
					<text class="cell-dash">—</text>
					<text class="cell-label">展示频率</text>
					<view class="cell-right">
						<text class="cell-value">{{ currentFrequency.name }}</text>
						<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
					</view>
				</view>

				<view v-if="enabled" class="config-cell config-cell--last" @click="showButtonInput = true">
					<text class="cell-dash">—</text>
					<text class="cell-label">按钮文案</text>
					<view class="cell-right">
						<text class="cell-value" :class="{ 'cell-value--placeholder': !buttonText }">{{ buttonText || '不填则不显示按钮' }}</text>
						<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
					</view>
				</view>
			</view>

			<!-- 海报样式选择弹窗 -->
			<u-popup v-model="showStylePicker" mode="bottom" border-radius="24" :mask-close-able="true">
				<view class="style-picker-popup">
					<view class="style-picker-list">
						<view
							v-for="(item, idx) in splashStyleList"
							:key="item.id"
							class="style-picker-item"
							:class="{ active: idx === currentIndex }"
							@click="selectStyle(idx)"
						>
							<text class="style-picker-text">{{ item.name }}</text>
							<u-icon v-if="idx === currentIndex" name="checkbox-mark" color="#42c36b" size="32"></u-icon>
						</view>
					</view>
					<view class="style-picker-cancel" @click="showStylePicker = false">取消</view>
				</view>
			</u-popup>

			<!-- 展示频率选择弹窗 -->
			<u-popup v-model="showFrequencyPicker" mode="bottom" border-radius="24" :mask-close-able="true">
				<view class="style-picker-popup">
					<view class="style-picker-list">
						<view
							v-for="(item, idx) in frequencyOptions"
							:key="item.id"
							class="style-picker-item"
							:class="{ active: item.id === frequency }"
							@click="selectFrequency(item.id)"
						>
							<text class="style-picker-text">{{ item.name }}</text>
							<u-icon v-if="item.id === frequency" name="checkbox-mark" color="#42c36b" size="32"></u-icon>
						</view>
					</view>
					<view class="style-picker-cancel" @click="showFrequencyPicker = false">取消</view>
				</view>
			</u-popup>

			<!-- 按钮文案输入弹窗 -->
			<u-popup v-model="showButtonInput" mode="bottom" border-radius="24" :mask-close-able="true">
				<view class="title-popup">
					<view class="title-popup-header">
						<text class="title-popup-title">按钮文案</text>
					</view>
					<view class="title-popup-body">
						<input
							class="title-input"
							v-model="buttonText"
							placeholder="不填则不显示按钮"
							maxlength="10"
						/>
					</view>
					<view class="title-popup-footer">
						<view class="title-cancel" @click="showButtonInput = false">取消</view>
						<view class="title-confirm" @click="showButtonInput = false">确定</view>
					</view>
				</view>
			</u-popup>

			<!-- 填充内容 -->
			<view v-if="enabled" class="extra-block">
				<view class="extra-head">
					<text class="tip">👇 按住图片可拖动排序</text>
					<view class="mini-actions">
						<text
							class="mini-btn"
							:class="{ active: addMode === 'single' }"
							@click="addMode = 'single'"
						>逐个添加</text>
						<text
							class="mini-btn"
							:class="{ active: addMode === 'batch' }"
							@click="addMode = 'batch'"
						>批量添加</text>
					</view>
				</view>

				<!-- 海报列表 -->
				<view
					v-for="(item, idx) in productItems"
					:key="idx"
					class="extra-item"
					:class="{ 'dragging': dragIndex === idx }"
				>
					<view
						class="drag-handle"
						@click.stop
						@touchstart="onDragTouchStart(idx, $event)"
						@longpress="onDragActivate"
						@touchmove.stop.prevent="onDragTouchMove($event)"
						@touchend="onDragTouchEnd"
						@touchcancel="onDragTouchEnd"
					>
						<u-icon name="list" color="#ccc" size="28"></u-icon>
					</view>
					<view @click="openMaterialLibrary(idx);">
						<image
							v-if="item.product || item.tag || item.friend || item.coverPath || item.coverPathTemp"
							class="left-thumb"
							:src="getPosterThumb(item)"
							mode="aspectFill"
						></image>
						<view v-else class="left-thumb"></view>
					</view>
					<view
						class="right-select"
						@click="editPoster(idx)"
					>
						<text class="product-name-text">{{ truncatePosterName(item) }}</text>
						<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
					</view>
					<u-icon name="trash" color="#bbb" size="30" @click="removeItem(idx)"></u-icon>
				</view>

				<!-- 添加按钮（列表最多 maxItemCount 条，满员时隐藏入口并显示提示） -->
				<view v-if="addMode === 'single' && productItems.length < maxItemCount" class="add-one" @click="addSingleItem">+ 加一个</view>
				<view v-else-if="addMode !== 'single' && productItems.length < maxItemCount" class="batch-add-area" @click="batchSelect">
					<u-icon name="plus" color="#42c36b" size="32"></u-icon>
					<text class="batch-add-text">选择商品/标签...</text>
				</view>
				<view v-else class="limit-tip">最多添加{{ maxItemCount }}个内容</view>
			</view>

			<view class="bottom-space"></view>
		</scroll-view>

		<view class="footer">
			<view class="done-btn" :class="{ disabled: !doneEnabled }" @click="finish">完成</view>
			<view class="safe-area"></view>
		</view>

		<!-- 加一个 操作菜单 -->
		<u-popup v-model="showAddMenu" mode="bottom" border-radius="24" :mask-close-able="true">
			<view class="add-menu-popup">
				<view class="add-menu-item" @click="onAddMenuSelect('coverLibrary')">
					<text class="add-menu-text">从素材库选封面</text>
				</view>
				<view class="add-menu-item" @click="onAddMenuSelect('coverAlbum')">
					<text class="add-menu-text">从手机相册选封面</text>
				</view>
				<view class="add-menu-item" @click="onAddMenuSelect('product')">
					<text class="add-menu-text">选择商品/标签...</text>
				</view>
				<view class="add-menu-cancel" @click="showAddMenu = false">取消</view>
			</view>
		</u-popup>

		<!-- 素材库选择器 -->
		<MaterialLibraryPicker ref="materialLibrary" @confirm="onMaterialSelected" />
	</view>
</template>

<script>
import { uploadUrl } from '@/utils/BaseUrl';
import { normalizeImageUrl } from '@/utils/imageUrl.js';
import { TIME_OPTIONS } from './decorateShopConfig.js';
import MaterialLibraryPicker from './components/MaterialLibraryPicker.vue';

// 开屏海报样式
const SPLASH_STYLE_LIST = [
	{ id: 'fullscreen', name: '全屏弹窗', tip: '建议尺寸1080×2340' },
	{ id: 'center', name: '中间弹窗', tip: '建议尺寸1080×1440' },
];

// 展示频率
const FREQUENCY_OPTIONS = [
	{ id: 'daily', name: '每日展示1次' },
	{ id: 'everyEnter', name: '每次进入展示' },
	{ id: 'once', name: '仅展示1次' },
];

export default {
	components: { MaterialLibraryPicker },
	data() {
		return {
			data: {},
			statusBarHeight: 0,
			currentIndex: 0,
			enabled: true,
			frequency: 'daily',
			buttonText: '',
			showStylePicker: false,
			showFrequencyPicker: false,
			showButtonInput: false,
			splashStyleList: SPLASH_STYLE_LIST,
			frequencyOptions: FREQUENCY_OPTIONS,
			addMode: 'single',
			productItems: [],
			maxItemCount: 10,
			editingIndex: -1,
			showAddMenu: false,
			materialEditingIndex: -1,
			// 拖动排序相关
			dragIndex: -1,
			pendingDragIndex: -1,
			dragStartY: 0,
			dragCurrentY: 0,
			dragItemHeight: 0,
			hasMoved: false,
		};
	},
	computed: {
		currentStyle() {
			return SPLASH_STYLE_LIST[this.currentIndex] || SPLASH_STYLE_LIST[0];
		},
		currentFrequency() {
			return FREQUENCY_OPTIONS.find((o) => o.id === this.frequency) || FREQUENCY_OPTIONS[0];
		},
		doneEnabled() {
			// 关闭状态可直接保存；开启时至少需要一个内容
			return !this.enabled || this.productItems.length >= 1;
		},
	},
	onLoad(options) {
		const sys = uni.getSystemInfoSync();
		this.statusBarHeight = sys.statusBarHeight || 0;

		const eventChannel = this.getOpenerEventChannel();
		eventChannel.on('acceptDataFromOpenerPage', (data = {}) => {
			this.data = data;

			if (data.enabled !== undefined && data.enabled !== null) {
				this.enabled = !!data.enabled;
			}
			const idx = SPLASH_STYLE_LIST.findIndex((s) => s.id === data.style);
			if (idx >= 0) {
				this.currentIndex = idx;
			}
			if (data.frequency) {
				this.frequency = data.frequency;
			}
			if (data.buttonText) {
				this.buttonText = data.buttonText;
			}
			if (data.productItems) {
				this.productItems = data.productItems;
			}

			this.loadPosterDetails();
		});
	},
	onUnload() {
		uni.$off('productSelected');
	},
	methods: {
		goBack() {
			uni.navigateBack();
		},
		onSwiperChange(e) {
			this.currentIndex = e.detail.current || 0;
		},
		selectStyle(idx) {
			this.currentIndex = idx;
			this.showStylePicker = false;
		},
		selectFrequency(id) {
			this.frequency = id;
			this.showFrequencyPicker = false;
		},
		addSingleItem() {
			if (this.productItems.length >= this.maxItemCount) {
				uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
				return;
			}
			this.showAddMenu = true;
		},
		onAddMenuSelect(type) {
			this.showAddMenu = false;
			if (type === 'product') {
				this.openSelectProduct(-1);
			} else if (type === 'coverLibrary') {
				this.openMaterialLibrary(-1);
			} else {
				this.chooseFromAlbum(-1);
			}
		},
		openMaterialLibrary(index = -1) {
			this.materialEditingIndex = index;
			this.$refs.materialLibrary.open();
		},
		/** 素材库选择器返回结果（source: 'library' | 'album'） */
		onMaterialSelected(img) {
			let idx = this.materialEditingIndex;
			if (idx < 0 || idx >= this.productItems.length) {
				if (this.productItems.length >= this.maxItemCount) {
					uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
					this.materialEditingIndex = -1;
					return;
				}
				this.productItems.push({ coverPath: '' });
				idx = this.productItems.length - 1;
			}
			if (img.source === 'album') {
				this.$set(this.productItems[idx], 'coverPathTemp', img.url);
			} else {
				this.$set(this.productItems[idx], 'coverPath', img.url);
				delete this.productItems[idx].coverPathTemp;
			}
			this.materialEditingIndex = -1;
		},
		chooseFromAlbum(index = -1) {
			uni.chooseImage({
				count: 1,
				sizeType: ['compressed'],
				sourceType: ['album'],
				success: (res) => {
					const temp = res.tempFilePaths && res.tempFilePaths[0];
					if (!temp) return;
					let idx = index;
					if (idx < 0 || idx >= this.productItems.length) {
						if (this.productItems.length >= this.maxItemCount) {
							uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
							return;
						}
						this.productItems.push({ coverPath: '' });
						idx = this.productItems.length - 1;
					}
					this.$set(this.productItems[idx], 'coverPathTemp', temp);
				},
			});
		},
		editPoster(idx) {
			this.openSelectProduct(idx);
		},
		openSelectProduct(idx) {
			this.editingIndex = idx;
			const item = this.productItems[idx];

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
					if (this.editingIndex < 0 || this.editingIndex >= this.productItems.length) {
						if (this.productItems.length >= this.maxItemCount) {
							uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
							this.editingIndex = -1;
							return;
						}
						this.productItems.push({ coverPath: '' });
						this.editingIndex = this.productItems.length - 1;
					}
					if (record) {
						const item = this.productItems[this.editingIndex];
						if (resultType === 'product') {
							this.$set(item, 'product', record);
							this.$set(item, 'productId', record.id);
							this.$set(item, 'itemType', 'product');
						} else if (resultType === 'tag') {
							this.$set(item, 'tag', record);
							this.$set(item, 'tagId', record.id);
							this.$set(item, 'itemType', 'tag');
						} else if (resultType === 'tagGroup') {
							this.$set(item, 'tagGroup', record);
							this.$set(item, 'tagGroupId', record.id);
							this.$set(item, 'itemType', 'tagGroup');
						} else if (resultType === 'time') {
							delete item.productId;
							delete item.product;
							delete item.tagId;
							delete item.tag;
							delete item.tagGroupId;
							delete item.tagGroup;
							delete item.timeName;
							this.$set(item, 'timeKey', record.id);
							this.$set(item, 'itemType', 'time');
						} else if (resultType === 'friend') {
							delete item.productId;
							delete item.product;
							delete item.tagId;
							delete item.tag;
							delete item.tagGroup;
							delete item.tagGroupId;
							delete item.timeKey;
							delete item.timeName;
							this.$set(item, 'friend', record);
							this.$set(item, 'friendId', record.id);
							this.$set(item, 'itemType', 'friend');
						} else if (resultType === 'pdf') {
							delete item.productId;
							delete item.product;
							delete item.tagId;
							delete item.tag;
							delete item.tagGroup;
							delete item.tagGroupId;
							delete item.timeKey;
							delete item.timeName;
							delete item.friendId;
							delete item.friend;
							this.$set(item, 'pdf', record);
							this.$set(item, 'pdfId', record.id);
							this.$set(item, 'itemType', 'pdf');
							if (!item.coverPath && !item.coverPathTemp && record && record.docId) {
								this.resolvePdfCover(item, record.docId);
							}
						}
						this.editingIndex = -1;
					} else {
						this.fetchProductDetails(ids, resultType);
					}
				} else if (this.editingIndex >= 0 && this.editingIndex < this.productItems.length) {
					delete this.productItems[this.editingIndex].productId;
					delete this.productItems[this.editingIndex].product;
					delete this.productItems[this.editingIndex].tagId;
					delete this.productItems[this.editingIndex].tag;
					delete this.productItems[this.editingIndex].tagGroupId;
					delete this.productItems[this.editingIndex].tagGroup;
					delete this.productItems[this.editingIndex].timeKey;
					delete this.productItems[this.editingIndex].timeName;
					delete this.productItems[this.editingIndex].friendId;
					delete this.productItems[this.editingIndex].friend;
					delete this.productItems[this.editingIndex].pdfId;
					delete this.productItems[this.editingIndex].pdf;
					this.$set(this.productItems[this.editingIndex], 'itemType', undefined);
				}
				uni.$off('productSelected');
			});

			uni.navigateTo({
				url: `/subpages/shop/decorateShop/selectProduct?mode=single&type=${type}${selectedIdParam}`,
			});
		},
		async fetchProductDetails(ids, type = 'product') {
			if (!ids || ids.length === 0) {
				return;
			}
			try {
				if (type === 'product') {
					const products = await this.batchGetProductsByIds(ids, { showLoading: true });
					if (products && products.length > 0 && this.editingIndex >= 0 && this.editingIndex < this.productItems.length) {
						const product = products[0];
						this.$set(this.productItems[this.editingIndex], 'product', product);
						this.$set(this.productItems[this.editingIndex], 'productId', product.id);
						this.$set(this.productItems[this.editingIndex], 'itemType', 'product');
					}
				} else if (type === 'tag') {
					const tags = await this.batchGetCategoriesByIds(ids, 'tag', { showLoading: true });
					if (tags && tags.length > 0 && this.editingIndex >= 0 && this.editingIndex < this.productItems.length) {
						const tag = tags[0];
						this.$set(this.productItems[this.editingIndex], 'tag', tag);
						this.$set(this.productItems[this.editingIndex], 'tagId', tag.id);
						this.$set(this.productItems[this.editingIndex], 'itemType', 'tag');
					}
				} else if (type === 'tagGroup') {
					const tagGroups = await this.batchGetCategoriesByIds(ids, 'tagGroup', { showLoading: true });
					if (tagGroups && tagGroups.length > 0 && this.editingIndex >= 0 && this.editingIndex < this.productItems.length) {
						const tagGroup = tagGroups[0];
						this.$set(this.productItems[this.editingIndex], 'tagGroup', tagGroup);
						this.$set(this.productItems[this.editingIndex], 'tagGroupId', tagGroup.id);
						this.$set(this.productItems[this.editingIndex], 'itemType', 'tagGroup');
					}
				}
			} finally {
				this.editingIndex = -1;
			}
		},
		removeItem(idx) {
			this.productItems.splice(idx, 1);
		},
		onDragTouchStart(index, event) {
			this.pendingDragIndex = index;
			this.dragStartY = event.touches[0].clientY;
			this.dragCurrentY = this.dragStartY;
			this.hasMoved = false;
			if (this.dragItemHeight <= 0) {
				this.measureItemHeight();
			}
		},
		onDragActivate() {
			if (this.pendingDragIndex === -1) return;
			this.dragIndex = this.pendingDragIndex;
			try {
				uni.vibrateShort({});
			} catch (e) { /* 部分平台不支持震动，静默 */ }
		},
		onDragTouchMove(event) {
			if (this.dragIndex === -1) return;
			this.dragCurrentY = event.touches[0].clientY;
			const deltaY = this.dragCurrentY - this.dragStartY;
			const itemHeight = this.dragItemHeight || 98;
			const moveItems = Math.floor(Math.abs(deltaY) / itemHeight);
			if (moveItems === 0) {
				if (Math.abs(deltaY) > 5) {
					this.hasMoved = true;
				}
				return;
			}
			this.hasMoved = true;
			const direction = deltaY > 0 ? 1 : -1;
			const targetIndex = this.dragIndex + direction;
			if (targetIndex < 0 || targetIndex >= this.productItems.length) return;
			const temp = this.productItems[this.dragIndex];
			this.$set(this.productItems, this.dragIndex, this.productItems[targetIndex]);
			this.$set(this.productItems, targetIndex, temp);
			this.dragIndex = targetIndex;
			this.dragStartY = this.dragCurrentY;
		},
		onDragTouchEnd() {
			this.dragIndex = -1;
			this.pendingDragIndex = -1;
			this.dragStartY = 0;
			this.dragCurrentY = 0;
		},
		measureItemHeight() {
			const query = uni.createSelectorQuery().in(this);
			query.select('.extra-item').boundingClientRect(rect => {
				if (rect && rect.height > 0) {
					this.dragItemHeight = rect.height;
				}
			}).exec();
		},
		getFullPosterName(item) {
			if (!item) return '选择产品/笔记...';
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
				const opt = TIME_OPTIONS.find((o) => o.key === item.timeKey);
				const name = (opt && opt.name) || '';
				return name ? `时间：${name}` : '选择时间...';
			}
			if (item.itemType === 'friend' && item.friend) {
				const name = item.friend.nickname || item.friend.memo || '';
				return name ? `好友：${name}` : '选择好友...';
			}
			if (item.itemType === 'pdf') {
				const name = item.pdf && (item.pdf.name || item.pdf.fileName);
				return name ? `PDF：${name}` : '选择PDF...';
			}
			return '选择产品/笔记...';
		},
		truncatePosterName(item) {
			return this.getFullPosterName(item).replace(/[\r\n]+/g, ' ');
		},
		getPosterThumb(item) {
			if (!item) return '';
			if (item.coverPathTemp && item.coverPathTemp.length > 0) return item.coverPathTemp;

			let img = '';
			if (item.coverPath && item.coverPath.length > 0) {
				img = item.coverPath;
			} else if (item.itemType === 'product' && item.product) {
				const product = item.product;
				if (product.imageList && product.imageList.length > 0) {
					try {
						const imageList = JSON.parse(product.imageList);
						if (Array.isArray(imageList) && imageList.length > 0) {
							img = imageList[0];
						}
					} catch (e) { /* imageList 非 JSON 字符串时忽略 */ }
				}
			} else if (item.itemType === 'tag' && item.tag && item.tag.categoryIcon) {
				img = item.tag.categoryIcon;
			} else if (item.itemType === 'friend' && item.friend && item.friend.avatarName) {
				img = item.friend.avatarName.replace(/\/uploads\//g, '');
			}

			return img && img.length > 0 ? normalizeImageUrl(img, uploadUrl) : '';
		},
		batchSelect() {
			if (this.productItems.length >= this.maxItemCount) {
				uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
				return;
			}
			uni.$off('productSelected');
			uni.$on('productSelected', (data) => {
				const ids = data && data.ids ? data.ids : [];
				const type = data && data.type ? data.type : 'product';
				const records = data && Array.isArray(data.records) ? data.records : [];
				if (records && records.length > 0) {
					this.appendBatchItems(records, type);
				} else if (ids && ids.length > 0) {
					this.fetchBatchProductDetails(ids, type);
				}
				uni.$off('productSelected');
			});
			uni.navigateTo({
				url: '/subpages/shop/decorateShop/selectProduct?mode=batch',
			});
		},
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
					uni.showToast({ title: '获取商品详情失败', icon: 'none' });
				}
			} catch (e) {
				console.error('[splashPosterEditor] 批量查询商品失败', e);
				if (options.showError !== false) {
					uni.showToast({ title: '获取商品详情失败', icon: 'none' });
				}
			}
			return null;
		},
		async fetchBatchProductDetails(ids, type = 'product') {
			if (!ids || ids.length === 0) {
				return;
			}
			if (type === 'product') {
				const products = await this.batchGetProductsByIds(ids, { showLoading: true });
				if (products && products.length > 0) {
					this.appendBatchItems(products, 'product');
				}
			} else if (type === 'tag') {
				const tags = await this.batchGetCategoriesByIds(ids, 'tag', { showLoading: true });
				if (tags && tags.length > 0) {
					this.appendBatchItems(tags, 'tag');
				}
			} else if (type === 'tagGroup') {
				const tagGroups = await this.batchGetCategoriesByIds(ids, 'tagGroup', { showLoading: true });
				if (tagGroups && tagGroups.length > 0) {
					this.appendBatchItems(tagGroups, 'tagGroup');
				}
			}
		},
		appendBatchItems(records, type = 'product') {
			const remaining = this.maxItemCount - this.productItems.length;
			if (remaining <= 0) {
				uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
				return;
			}
			if (records.length > remaining) {
				records = records.slice(0, remaining);
				uni.showToast({ title: `最多可再添加${remaining}个，已自动截取`, icon: 'none' });
			}
			records.forEach((record) => {
				if (type === 'product') {
					this.productItems.push({ coverPath: record.image || '', product: record, productId: record.id, itemType: 'product' });
				} else if (type === 'tag') {
					this.productItems.push({ coverPath: '', tag: record, tagId: record.id, itemType: 'tag' });
				} else if (type === 'tagGroup') {
					this.productItems.push({ coverPath: '', tagGroup: record, tagGroupId: record.id, itemType: 'tagGroup' });
				} else if (type === 'time') {
					this.productItems.push({ timeKey: record.id, itemType: 'time' });
				} else if (type === 'friend') {
					this.productItems.push({ coverPath: '', friend: record, friendId: record.id, itemType: 'friend' });
				} else if (type === 'pdf') {
					const pdfEntry = { coverPath: '', pdf: record, pdfId: record.id, itemType: 'pdf' };
					this.productItems.push(pdfEntry);
					if (record && record.docId) {
						this.resolvePdfCover(pdfEntry, record.docId);
					}
				}
			});
		},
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
					return res.data.filter((item) => idSet.has(item.id));
				}
				if (options.showError !== false) {
					uni.showToast({ title: '获取分类详情失败', icon: 'none' });
				}
			} catch (e) {
				console.error('[splashPosterEditor] 批量查询分类失败', e);
				if (options.showError !== false) {
					uni.showToast({ title: '获取分类详情失败', icon: 'none' });
				}
			}
			return null;
		},
		async loadPosterDetails() {
			if (!this.productItems || this.productItems.length === 0) {
				return;
			}
			const productIds = this.productItems
				.filter((item) => item.itemType === 'product' && item.productId)
				.map((item) => item.productId);
			if (productIds.length > 0) {
				const products = await this.batchGetProductsByIds(productIds, { showLoading: false, showError: false });
				if (products && products.length > 0) {
					const productMap = {};
					products.forEach((product) => {
						productMap[String(product.id)] = product;
					});
					this.productItems = this.productItems.map((item) => {
						if (item.itemType === 'product' && item.productId && productMap[item.productId]) {
							return { ...item, product: productMap[item.productId] };
						}
						return item;
					});
				}
			}

			const tagIds = this.productItems
				.filter((item) => item.itemType === 'tag' && item.tagId)
				.map((item) => item.tagId);
			if (tagIds.length > 0) {
				const tags = await this.batchGetCategoriesByIds(tagIds, 'tag', { showLoading: false, showError: false });
				if (tags && tags.length > 0) {
					const tagMap = {};
					tags.forEach((tag) => {
						tagMap[String(tag.id)] = tag;
					});
					this.productItems = this.productItems.map((item) => {
						if (item.itemType === 'tag' && item.tagId && tagMap[item.tagId]) {
							return { ...item, tag: tagMap[item.tagId] };
						}
						return item;
					});
				}
			}

			const tagGroupIds = this.productItems
				.filter((item) => item.itemType === 'tagGroup' && item.tagGroupId)
				.map((item) => item.tagGroupId);
			if (tagGroupIds.length > 0) {
				const tagGroups = await this.batchGetCategoriesByIds(tagGroupIds, 'tagGroup', { showLoading: false, showError: false });
				if (tagGroups && tagGroups.length > 0) {
					const tagGroupMap = {};
					tagGroups.forEach((tagGroup) => {
						tagGroupMap[String(tagGroup.id)] = tagGroup;
					});
					this.productItems = this.productItems.map((item) => {
						if (item.itemType === 'tagGroup' && item.tagGroupId && tagGroupMap[item.tagGroupId]) {
							return { ...item, tagGroup: tagGroupMap[item.tagGroupId] };
						}
						return item;
					});
				}
			}
			await this.hydrateFriendItems();
			await this.hydratePdfItems();
		},
		async hydrateFriendItems() {
			const needHydrate = this.productItems.some(
				(item) => item.itemType === 'friend' && item.friendId && !item.friend
			);
			if (!needHydrate) return;
			try {
				const res = await this.$get('/user/follow/following', { searchWords: '' }, { showLoading: false });
				const list = (res && res.code === 200 && res.data && res.data.list) || [];
				this.productItems = this.productItems.map((item) => {
					if (item.itemType === 'friend' && item.friendId && !item.friend) {
						const friend = list.find((f) => String(f.id) === String(item.friendId));
						if (friend) {
							return { ...item, friend };
						}
					}
					return item;
				});
			} catch (e) {
				console.error('[splashPosterEditor] 补全好友信息失败:', e);
			}
		},
		async hydratePdfItems() {
			const pdfIds = this.productItems
				.filter((item) => item.itemType === 'pdf' && item.pdfId && !item.pdf)
				.map((item) => item.pdfId);
			if (pdfIds.length === 0) return;
			try {
				const res = await this.$get('/shop/pdf/getByIds', { ids: pdfIds.join(',') }, { showLoading: false });
				const list = (res && res.code === 200 && res.data) || [];
				const pdfMap = {};
				list.forEach((pdf) => {
					pdfMap[String(pdf.id)] = { ...pdf, name: pdf.fileName || '未命名.pdf' };
				});
				this.productItems = this.productItems.map((item) => {
					if (item.itemType === 'pdf' && item.pdfId && !item.pdf && pdfMap[String(item.pdfId)]) {
						const info = pdfMap[String(item.pdfId)];
						const next = { ...item, pdf: info };
						if (!next.coverPath && info.fileUrl) {
							const fileUrl = String(info.fileUrl);
							if (/\.pdf$/i.test(fileUrl)) {
								next.coverPath = fileUrl.slice(0, -4) + '.jpg';
							}
						}
						return next;
					}
					return item;
				});
			} catch (e) {
				console.error('[splashPosterEditor] 补全PDF信息失败:', e);
			}
		},
		async resolvePdfCover(item, docId) {
			try {
				const res = await this.$get('/doc/resolve', { ids: docId }, { showLoading: false });
				if (!res || res.code !== 200 || !res.data) return;
				const fileUrl = res.data[String(docId)] || '';
				if (!fileUrl || item.coverPath || item.coverPathTemp) return;
				if (/\.pdf$/i.test(fileUrl)) {
					this.$set(item, 'coverPath', fileUrl.slice(0, -4) + '.jpg');
				}
			} catch (e) {
				console.warn('[splashPosterEditor] 解析PDF封面地址失败', e);
			}
		},
		async uploadCoverFile(filePath) {
			try {
				const result = await this.$image.upload('/local-file/upload/dto', filePath, {
					path: 'images/shop',
					sourceType: 2,
				});
				if (result && result.data && result.data.filePath) {
					return { filePath: result.data.filePath, docId: result.data.docId };
				}
				uni.showToast({ title: (result && result.message) || '上传失败', icon: 'none' });
				return null;
			} catch (e) {
				uni.showToast({ title: '上传失败', icon: 'none' });
				return null;
			}
		},
		async finish() {
			if (!this.doneEnabled) {
				uni.showToast({ title: '请至少添加一个内容', icon: 'none' });
				return;
			}

			// 上传封面图：coverPathTemp -> coverPath
			for (const item of this.productItems) {
				if (item.coverPathTemp) {
					const res = await this.uploadCoverFile(item.coverPathTemp);
					if (!res) return;
					item.coverPath = res.filePath;
					item.coverDocId = res.docId;
					delete item.coverPathTemp;
				}
			}

			const eventChannel = this.getOpenerEventChannel();
			eventChannel.emit('splashPosterEditorDone', {
				splashPosterConfig: {
					enabled: this.enabled,
					style: this.currentStyle.id,
					frequency: this.frequency,
					buttonText: this.buttonText,
					productItems: this.productItems,
				},
			});
			uni.navigateBack();
		},
	},
};
</script>

<style lang="scss" scoped>
.page {
	height: 100vh;
	display: flex;
	flex-direction: column;
	background: #f5f5f5;
}

.custom-navbar {
	background: #fff;
	border-bottom: 1rpx solid #eee;

	.navbar-row {
		display: flex;
		align-items: center;
		justify-content: space-between;
		height: 88rpx;
		padding: 0 24rpx;
	}

	.nav-left,
	.nav-right {
		width: 80rpx;
	}

	.nav-title {
		flex: 1;
		text-align: center;
		font-size: 32rpx;
		font-weight: 600;
		color: #1a1a1a;
	}
}

.content {
	flex: 1;
	height: 0;
	padding-bottom: 18rpx;
	box-sizing: border-box;
}

/* 预览区域 */
.preview-section {
	padding: 20rpx 0 24rpx;
	background-color: #f5f5f5;
}

.preview-swiper {
	height: 420rpx;
}

.card-wrap {
	display: flex;
	justify-content: center;
	align-items: center;
	height: 100%;
}

/* 示意图：手机屏幕外框 */
.schematic-screen {
	width: 240rpx;
	height: 400rpx;
	border-radius: 36rpx;
	background-color: #f2f2f2;
	border: 6rpx solid #e0e0e0;
	position: relative;
	overflow: hidden;
	box-shadow: 0 12rpx 40rpx rgba(0, 0, 0, 0.08);
}

/* 海报色块（两种样式共用，中性灰） */
.schematic-poster {
	background: linear-gradient(160deg, #c4c9d0, #a2a8b1);
	display: flex;
	align-items: center;
	justify-content: center;
}

/* 全屏弹窗：海报铺满整屏 */
.schematic-screen--fullscreen .schematic-poster {
	position: absolute;
	top: 0;
	left: 0;
	right: 0;
	bottom: 0;
}

/* 中间弹窗：半透明遮罩 + 居中卡片 */
.schematic-screen--center::before {
	content: '';
	position: absolute;
	top: 0;
	left: 0;
	right: 0;
	bottom: 0;
	background: rgba(0, 0, 0, 0.28);
}

.schematic-screen--center .schematic-poster {
	position: absolute;
	top: 50%;
	left: 50%;
	transform: translate(-50%, -50%);
	width: 72%;
	height: 52%;
	border-radius: 16rpx;
	background: linear-gradient(160deg, #d7dbe1, #bfc5cd);
	box-shadow: 0 8rpx 24rpx rgba(0, 0, 0, 0.25);
}

/* 中间卡片为浅灰，图标改用深灰以保证对比 */
.schematic-screen--center .schematic-image-icon::before {
	border-bottom-color: #8b929c;
}

.schematic-screen--center .schematic-image-icon::after {
	background: #8b929c;
}

/* 海报内的图片占位（山形+太阳，简洁示意） */
.schematic-image-icon {
	width: 72rpx;
	height: 54rpx;
	position: relative;

	&::before {
		content: '';
		position: absolute;
		bottom: 0;
		left: 50%;
		transform: translateX(-50%);
		width: 0;
		height: 0;
		border-left: 28rpx solid transparent;
		border-right: 28rpx solid transparent;
		border-bottom: 40rpx solid rgba(255, 255, 255, 0.9);
	}

	&::after {
		content: '';
		position: absolute;
		top: 2rpx;
		right: 6rpx;
		width: 14rpx;
		height: 14rpx;
		border-radius: 50%;
		background: rgba(255, 255, 255, 0.9);
	}
}

.style-name {
	text-align: center;
	font-size: 24rpx;
	color: #666;
	margin-top: 20rpx;
}

.style-tip {
	font-size: 22rpx;
	color: #999;
}

.dots {
	display: flex;
	justify-content: center;
	gap: 12rpx;
	margin-top: 16rpx;

	.dot {
		width: 12rpx;
		height: 12rpx;
		border-radius: 50%;
		background-color: #d0d0d0;
		transition: all 0.3s;

		&.active {
			background-color: #42c36b;
			width: 24rpx;
			border-radius: 6rpx;
		}
	}
}

/* 配置卡片 */
.config-card {
	margin: 20rpx 20rpx 0;
	background: #fff;
	border-radius: 16rpx;
	overflow: hidden;

	.switch-row {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 28rpx 30rpx;
		border-bottom: 1rpx solid #f2f2f2;

		.switch-info {
			display: flex;
			flex-direction: column;
			gap: 8rpx;
		}

		.switch-title {
			font-size: 30rpx;
			color: #333;
			font-weight: 600;
		}

		.switch-desc {
			font-size: 24rpx;
			color: #999;
		}
	}

	.config-cell {
		display: flex;
		align-items: center;
		padding: 30rpx;
		border-bottom: 1rpx solid #f2f2f2;

		&.config-cell--last {
			border-bottom: none;
		}

		.cell-dash {
			width: 40rpx;
			font-size: 28rpx;
			color: #ccc;
		}

		.cell-label {
			flex: 1;
			font-size: 30rpx;
			color: #333;
		}

		.cell-right {
			display: flex;
			align-items: center;
			gap: 8rpx;

			.cell-value {
				font-size: 28rpx;
				color: #333;
				max-width: 300rpx;
				overflow: hidden;
				text-overflow: ellipsis;
				white-space: nowrap;
			}

			.cell-value--placeholder {
				color: #bbb;
			}
		}
	}
}

/* 样式/频率选择弹窗 */
.style-picker-popup {
	padding: 30rpx;
	background-color: #fff;
	border-radius: 24rpx 24rpx 0 0;

	.style-picker-list {
		max-height: none;
	}

	.style-picker-item {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 30rpx 20rpx;
		border-bottom: 1rpx solid #f0f0f0;

		&.active {
			.style-picker-text {
				color: #42c36b;
			}
		}

		.style-picker-text {
			font-size: 30rpx;
			color: #333;
		}
	}

	.style-picker-cancel {
		text-align: center;
		padding: 30rpx;
		font-size: 30rpx;
		color: #999;
	}
}

/* 按钮文案输入弹窗 */
.title-popup {
	background-color: #fff;
	border-radius: 24rpx 24rpx 0 0;

	.title-popup-header {
		padding: 30rpx;
		border-bottom: 1rpx solid #f0f0f0;

		.title-popup-title {
			font-size: 32rpx;
			font-weight: 600;
			color: #333;
		}
	}

	.title-popup-body {
		padding: 30rpx;

		.title-input {
			width: 100%;
			height: 80rpx;
			background-color: #f5f5f5;
			border-radius: 12rpx;
			padding: 0 24rpx;
			font-size: 28rpx;
			color: #333;
		}
	}

	.title-popup-footer {
		display: flex;
		border-top: 1rpx solid #f0f0f0;

		.title-cancel,
		.title-confirm {
			flex: 1;
			text-align: center;
			padding: 30rpx;
			font-size: 30rpx;
		}

		.title-cancel {
			color: #999;
		}

		.title-confirm {
			color: #42c36b;
			border-left: 1rpx solid #f0f0f0;
		}
	}
}

/* 填充内容区域 */
.extra-block {
	margin-top: 20rpx;
	padding: 0 30rpx;

	.extra-head {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 30rpx 0;

		.tip {
			font-size: 24rpx;
			color: #ccc;
		}

		.mini-actions {
			display: flex;
			gap: 16rpx;

			.mini-btn {
				padding: 10rpx 28rpx;
				font-size: 26rpx;
				color: #999;
				background-color: #fff;
				border-radius: 30rpx;
				transition: all 0.2s;

				&.active {
					color: #42c36b;
					background-color: #fff;
					border: 2rpx solid #42c36b;
					font-weight: 600;
				}
			}
		}
	}

	.extra-item {
		background: #fff;
		border-radius: 12rpx;
		min-height: 86rpx;
		display: flex;
		align-items: center;
		padding: 0 16rpx;
		gap: 12rpx;
		margin-bottom: 12rpx;
		transition: transform 0.1s ease, box-shadow 0.1s ease;
		position: relative;

		&.dragging {
			transform: scale(1.01);
			box-shadow: 0 8rpx 24rpx rgba(0, 0, 0, 0.12);
			z-index: 100;
		}

		.drag-handle {
			width: 48rpx;
			height: 72rpx;
			display: flex;
			align-items: center;
			justify-content: center;
			flex-shrink: 0;
			margin-left: -8rpx;
			padding: 0 8rpx;
		}

		.left-thumb {
			width: 56rpx;
			height: 56rpx;
			border-radius: 8rpx;
			background: #efefef;
			flex-shrink: 0;
		}

		.right-select {
			flex: 1;
			display: flex;
			align-items: center;
			gap: 4rpx;
			color: #999;
			font-size: 28rpx;
			min-width: 0;

			.product-name-text {
				display: -webkit-box;
				-webkit-box-orient: vertical;
				-webkit-line-clamp: 2;
				line-clamp: 2;
				overflow: hidden;
				text-overflow: ellipsis;
				white-space: normal;
				word-break: break-all;
				flex: 1;
				min-width: 0;
			}
		}
	}

	.add-one {
		margin-top: 14rpx;
		height: 84rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		font-size: 28rpx;
		color: #42c36b;
		border: 2rpx dashed #42c36b;
		border-radius: 12rpx;
		background: #fafffb;
	}

	.limit-tip {
		margin-top: 14rpx;
		height: 84rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		color: #b0b0b0;
		font-size: 26rpx;
		background: #fafafa;
		border-radius: 12rpx;
	}

	.batch-add-area {
		margin-top: 14rpx;
		height: 84rpx;
		border: 2rpx dashed #42c36b;
		border-radius: 12rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 14rpx;
		background: #fafffb;

		.batch-add-text {
			font-size: 28rpx;
			color: #42c36b;
		}
	}
}

/* 底部 */
.bottom-space {
	height: 30rpx;
}

.footer {
	background: #fff;
	padding: 12rpx 18rpx 0;
	border-top: 1rpx solid #eee;

	.done-btn {
		height: 86rpx;
		border-radius: 43rpx;
		background: linear-gradient(135deg, #44c56d, #31ad55);
		color: #fff;
		font-size: 34rpx;
		font-weight: 600;
		display: flex;
		align-items: center;
		justify-content: center;

		&.disabled {
			background: #e2f6e9;
			color: #fff;
		}
	}

	.safe-area {
		height: env(safe-area-inset-bottom);
	}
}

/* 加一个操作菜单 */
.add-menu-popup {
	background-color: #fff;
	border-radius: 24rpx 24rpx 0 0;
	padding: 20rpx 0;

	.add-menu-item {
		padding: 30rpx;
		text-align: center;
		border-bottom: 1rpx solid #f5f5f5;

		.add-menu-text {
			font-size: 30rpx;
			color: #333;
		}
	}

	.add-menu-cancel {
		padding: 30rpx;
		text-align: center;
		font-size: 30rpx;
		color: #999;
	}
}
</style>
