<template>
	<view class="page">
		<view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-row">
				<view class="nav-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<view class="nav-title">商品橱窗</view>
				<view class="nav-right"></view>
			</view>
		</view>

		<scroll-view scroll-y class="content">
			
			<!-- 预览区域 -->
			<view class="preview-section">
				<swiper
					class="preview-swiper"
					:current="currentIndex"
					circular
					@change="onSwiperChange"
				>
					<swiper-item v-for="item in showcaseModeList" :key="item.id">
						<view class="preview-card" :class="'preview-card--' + item.id">
							<view class="preview-products" :class="'preview-products--' + item.id">
								<view v-for="i in getPreviewProductCount(item.id)" :key="i" class="preview-product">
									<view class="preview-image"></view>
									<view class="preview-title">商品标题示例</view>
									<view class="preview-price-row">
										<view class="preview-price">¥888</view>
										<view class="preview-cart-icon"></view>
									</view>
								</view>
							</view>
						</view>
					</swiper-item>
				</swiper>

				<view class="style-name">{{ currentMode.name }}</view>
				<view class="dots">
					<view
						v-for="(item, idx) in showcaseModeList"
						:key="item.id"
						class="dot"
						:class="{ active: idx === currentIndex }"
						@click="currentIndex = idx"
					/>
				</view>
			</view>

			<!-- 模块样式 -->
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
							v-for="(item, idx) in showcaseModeList"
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

			<!-- 模块标题 -->
			<view class="cell" @click="showTitleInput = true">
				<text class="cell-label">模块标题</text>
				<view class="cell-right">
					<text class="cell-value">{{ moduleTitle || '可不填' }}</text>
					<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
				</view>
			</view>

			<!-- 谁可以看 -->
			<view class="cell" @click="showPrivacyPicker = true">
				<text class="cell-label">谁可以看</text>
				<view class="cell-right">
					<text class="cell-value">{{ privacyLabel }}</text>
					<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
				</view>
			</view>

			<!-- 填充内容 -->
			<view class="extra-block">
				<view class="extra-head">
					<text class="tip">按住拖动调整顺序</text>
				</view>
				<!-- 商品/标签列表 -->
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
					<view class="left-thumb-wrap">
						<image
							v-if="item.product || item.tag || item.coverPath"
							class="left-thumb"
							:src="getProductThumb(item)"
							mode="aspectFill"
						></image>
						<view v-else class="left-thumb"></view>
						<view v-if="isItemVideo(item)" class="left-thumb-play" @click.stop="playVideo(item)"></view>
					</view>
					<view
						class="right-select"
						@click="editProduct(idx)"
					>
						<text class="product-name-text">{{ truncateProductName(item) }}</text>
						<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
					</view>
					<u-icon name="trash" color="#bbb" size="30" @click="removeItem(idx)"></u-icon>
				</view>

				<!-- 添加按钮（类型互斥：列表只能有一种类型；商品最多20条，标签/标签组最多1条） -->
				<view v-if="canAddMore" class="batch-add-area" @click="batchSelect">
					<u-icon name="plus" color="#42c36b" size="32"></u-icon>
					<text class="batch-add-text">选择商品/标签...</text>
				</view>
				<view v-else class="limit-tip">{{ limitTipText }}</view>
			</view>

			<view class="bottom-space"></view>
		</scroll-view>

		<!-- 底部完成按钮 -->
		<view class="footer">
			<view class="done-btn" :class="{ disabled: !doneEnabled }" @click="finish">完成</view>
			<view class="safe-area"></view>
		</view>

		<!-- 模块标题输入弹窗 -->
		<u-popup v-model="showTitleInput" mode="bottom" border-radius="24" :mask-close-able="true">
			<view class="title-input-popup">
				<view class="title-input-header">
					<text class="title-input-cancel" @click="showTitleInput = false">取消</text>
					<text class="title-input-title">模块标题</text>
					<text class="title-input-confirm" @click="confirmTitle">确定</text>
				</view>
				<view class="title-input-body">
					<input
						v-model="tempTitle"
						class="title-input-field"
						placeholder="请输入模块标题"
						maxlength="20"
					/>
				</view>
			</view>
		</u-popup>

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
import { SHOWCASE_MODE_LIST } from './decorateShopConfig.js';
import { uploadUrl } from '@/utils/BaseUrl';
import { normalizeImageUrl } from '@/utils/imageUrl.js';

export default {
	data() {
		return {
			statusBarHeight: 0,
			currentIndex: 0,
			showcaseModeList: SHOWCASE_MODE_LIST,
			moduleTitle: '',
			privacyType: 'public',
			productItems: [],
			maxItemCount: 20, // 列表长度上限（满员后隐藏添加入口）
			showModePicker: false,
			showPrivacyPicker: false,
			showTitleInput: false,
			tempTitle: '',
			editingIndex: -1,
			dragIndex: -1,
			pendingDragIndex: -1, // 长按前记录的触摸索引（touchstart 记录，longpress 激活时使用）
			dragStartY: 0, // 拖动起始Y坐标
			dragCurrentY: 0, // 拖动当前Y坐标
			dragItemHeight: 0, // 实际测量的item高度
			hasMoved: false, // 是否发生了拖动移动
			userId: null,
		};
	},
	computed: {
		currentMode() {
			return this.showcaseModeList[this.currentIndex] || this.showcaseModeList[0];
		},
		privacyLabel() {
			return this.privacyType === 'public' ? '公开：所有粉丝可见' : '私密：仅自己可见';
		},
		doneEnabled() {
			return this.productItems.length > 0;
		},
		// 列表当前类型（类型互斥：只允许一种类型）
		listType() {
			for (const item of this.productItems) {
				if (item.itemType) {
					return item.itemType;
				}
			}
			return null;
		},
		// 当前类型是否还能继续添加（商品最多20条，标签/标签组最多1条）
		canAddMore() {
			const t = this.listType;
			if (!t) return true;
			if (t === 'product') return this.productItems.length < this.maxItemCount;
			return false; // tag / tagGroup 最多1条
		},
		// 满员提示文案
		limitTipText() {
			const t = this.listType;
			if (t === 'product') return `最多添加${this.maxItemCount}个内容`;
			if (t === 'tag') return '最多添加1个标签';
			if (t === 'tagGroup') return '最多添加1个标签组';
			return '';
		},
	},
	onLoad(options) {
		const sys = uni.getSystemInfoSync();
		this.statusBarHeight = sys.statusBarHeight || 0;
		this.userId = uni.getStorageSync('id');

		const eventChannel = this.getOpenerEventChannel();
		eventChannel.on('acceptDataFromOpenerPage', (data) => {
			console.log('acceptDataFromOpenerPage', data);

			this.moduleTitle = data.moduleTitle || '';
			this.privacyType = data.privacyType || 'public';
			// 防御历史脏数据超出上限：按类型截断（商品最多 maxItemCount 条，标签/标签组最多 1 条），渲染/新增/保存均以截断后的列表为准
			const loadedItems = data.productItems || [];
			const loadedType = loadedItems.find(it => it.itemType);
			const loadedCap = (!loadedType || loadedType.itemType === 'product') ? this.maxItemCount : 1;
			this.productItems = loadedItems.slice(0, loadedCap);

			const modeIndex = SHOWCASE_MODE_LIST.findIndex(item => item.id === data.columnStyle);
			this.currentIndex = modeIndex >= 0 ? modeIndex : 0;

			this.loadProductItems();
		});
	},
	onUnload() {
		uni.$off('productSelected');
	},
	methods: {
		goBack() {
			uni.navigateBack();
		},
		async loadProductItems() {
			if (!this.productItems || this.productItems.length === 0) {
				return;
			}

			const productIds = this.productItems
				.filter(item => item.itemType === 'product' && item.productId)
				.map(item => item.productId);

			if (productIds.length > 0) {
				const products = await this.batchGetProductsByIds(productIds, { showLoading: false, showError: false });
				if (products && products.length > 0) {
					const productMap = {};
					products.forEach(product => {
						productMap[String(product.id)] = product;
					});

					this.productItems = this.productItems.map(item => {
						if (item.itemType === 'product' && item.productId && productMap[item.productId]) {
							return {
								...item,
								product: productMap[item.productId]
							};
						}
						return item;
					});
				}
			}

			const tagIds = this.productItems
				.filter(item => item.itemType === 'tag' && item.tagId)
				.map(item => item.tagId);

			if (tagIds.length > 0) {
				const tags = await this.batchGetCategoriesByIds(tagIds, 'tag', { showLoading: false, showError: false });
				if (tags && tags.length > 0) {
					const tagMap = {};
					tags.forEach(tag => {
						tagMap[String(tag.id)] = tag;
					});

					this.productItems = this.productItems.map(item => {
						if (item.itemType === 'tag' && item.tagId && tagMap[item.tagId]) {
							return {
								...item,
								tag: tagMap[item.tagId]
							};
						}
						return item;
					});
				}
			}

			const tagGroupIds = this.productItems
				.filter(item => item.itemType === 'tagGroup' && item.tagGroupId)
				.map(item => item.tagGroupId);

			if (tagGroupIds.length > 0) {
				const tagGroups = await this.batchGetCategoriesByIds(tagGroupIds, 'tagGroup', { showLoading: false, showError: false });
				if (tagGroups && tagGroups.length > 0) {
					const tagGroupMap = {};
					tagGroups.forEach(tagGroup => {
						tagGroupMap[String(tagGroup.id)] = tagGroup;
					});

					this.productItems = this.productItems.map(item => {
						if (item.itemType === 'tagGroup' && item.tagGroupId && tagGroupMap[item.tagGroupId]) {
							return {
								...item,
								tagGroup: tagGroupMap[item.tagGroupId]
							};
						}
						return item;
					});
				}
			}
		},
		onSwiperChange(e) {
			this.currentIndex = e.detail.current || 0;
		},
		getPreviewProductCount(modeId) {
			switch (modeId) {
				case 'single':
					return 1;
				case 'double':
					return 2;
				case 'triple':
					return 3;
				case 'slide':
					return 4;
				default:
					return 3;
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
		confirmTitle() {
			this.moduleTitle = this.tempTitle;
			this.showTitleInput = false;
		},
		onDragTouchStart(index, event) {
			// 仅记录待拖索引和起始位置，不激活拖拽（激活在 longpress 回调里）
			this.pendingDragIndex = index;
			this.dragStartY = event.touches[0].clientY;
			this.dragCurrentY = this.dragStartY;
			this.hasMoved = false;

			// 预测量 item 高度
			if (this.dragItemHeight <= 0) {
				this.measureItemHeight();
			}
		},
		/** 长按 drag-handle：激活拖拽模式（含震动反馈） */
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
		getFullProductName(item) {
			if (!item) return '选择商品/标签...';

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
			return '选择商品/标签...';
		},
		truncateProductName(item) {
			// 剔除换行符（连续换行折叠为一个空格），超出部分交由 CSS 多行省略（最多两行）处理
			return this.getFullProductName(item).replace(/[\r\n]+/g, ' ');
		},
		getProductThumb(item) {
			const img = this.getItemRawImage(item);
			// 列表缩略图很小（56rpx），视频截帧限到 120 宽即可，显著加快显示
			return img ? this.toDisplayImageUrl(img, 120) : '';
		},
		/** 缩略图原始地址：封面图 coverPath > 商品主图/首图 > 分类图标 */
		getItemRawImage(item) {
			if (!item) return '';
			if (item.coverPath && item.coverPath.length > 0) {
				return item.coverPath;
			}
			if (item.itemType === 'product' && item.product) {
				const product = item.product;
				if (product.imageList && product.imageList.length > 0) {
					try {
						const imageList = JSON.parse(product.imageList);
						if (Array.isArray(imageList) && imageList.length > 0) {
							return imageList[0];
						}
					} catch (e) {
						/* imageList 非 JSON 字符串时忽略 */
					}
				}
			}
			if (item.itemType === 'tag' && item.tag && item.tag.categoryIcon) {
				return item.tag.categoryIcon;
			}
			return '';
		},
		/** 内容项是否为视频（用于叠加播放按钮）：对原始地址判断后缀 */
		isItemVideo(item) {
			const raw = normalizeImageUrl(this.getItemRawImage(item), uploadUrl);
			if (!raw) return false;
			const cleanUrl = String(raw).split('?')[0].toLowerCase();
			return cleanUrl.endsWith('.mp4') || cleanUrl.endsWith('.mov') || cleanUrl.endsWith('.avi') || cleanUrl.endsWith('.m3u8');
		},
		/**
		 * 内容图片显示地址：url 为视频时转换为首帧封面（对齐 ShopDecorateView.toDisplayImageUrl）
		 * 1. 本地服务器文件（含 /api/files/）：后缀替换为 .jpeg（服务端视频抽帧同路径 jpg）
		 * 2. 其它（远程/OSS）：追加阿里云视频截帧参数
		 */
		toDisplayImageUrl(url, snapshotWidth = 200) {
			const raw = normalizeImageUrl(url, uploadUrl);
			if (!raw) return '';
			const cleanUrl = String(raw).split('?')[0].toLowerCase();
			const isVideo = cleanUrl.endsWith('.mp4') || cleanUrl.endsWith('.mov') || cleanUrl.endsWith('.avi') || cleanUrl.endsWith('.m3u8');
			if (!isVideo) return raw;
			if (raw.includes('/api/files/')) {
				return raw.replace(/\.(mp4|mov|m4v|avi|mkv|webm)$/i, '.jpeg');
			}
			// 截帧提速：m_fast 取就近关键帧（避免精确解码定位），w 限定输出宽度、h_0 等比缩放，远小于原分辨率大图
			return raw + '?x-oss-process=video/snapshot,t_1000,f_jpg,w_' + snapshotWidth + ',h_0,m_fast';
		},
		/** 点击缩略图上的播放按钮：用 uni.previewMedia 播放视频（对齐 ProductList ImageCardComponent），首帧封面作 poster */
		playVideo(item) {
			if (!this.isItemVideo(item)) return;
			const raw = this.getItemRawImage(item);
			const url = normalizeImageUrl(raw, uploadUrl);
			if (!url) return;
			uni.previewMedia({
				sources: [{ url, type: 'video', poster: this.toDisplayImageUrl(raw, 480) || '' }],
				current: 0,
				fail: () => {
					uni.showToast({ title: '视频播放失败', icon: 'none' });
				},
			});
		},
		editProduct(idx) {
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
				}
			}
			
			uni.$off('productSelected');
			uni.$on('productSelected', (data) => {
				const ids = data && data.ids ? data.ids : data;
				const resultType = data && data.type ? data.type : 'product';
				
				if (this.editingIndex >= 0 && this.editingIndex < this.productItems.length) {

					if (ids && ids.length > 0) {
						this.fetchProductDetails(ids, resultType);
					} else {

						delete this.productItems[this.editingIndex].productId;
						delete this.productItems[this.editingIndex].product;
						delete this.productItems[this.editingIndex].tagId;
						delete this.productItems[this.editingIndex].tag;
						delete this.productItems[this.editingIndex].tagGroupId;
						delete this.productItems[this.editingIndex].tagGroup;
						this.$set(this.productItems[this.editingIndex], 'itemType', undefined);
					}
				}
				uni.$off('productSelected');
			});

			// 按当前记录类型决定可见页签：product 只显示商品页签；tag/tagGroup 显示标签+标签组页签
			const tabs = type === 'product' ? 'product' : 'tag,tagGroup';
			uni.navigateTo({
				url: `/subpages/shop/decorateShop/selectProduct?mode=single&type=${type}&tabs=${tabs}${selectedIdParam}`,
			});
		},
		removeItem(idx) {
			this.productItems.splice(idx, 1);
		},
		batchSelect() {
			// 类型互斥 + 分类上限拦截
			if (!this.canAddMore) {
				uni.showToast({ title: this.limitTipText, icon: 'none' });
				return;
			}
			uni.$off('productSelected');
			uni.$on('productSelected', (data) => {
				const ids = data && data.ids ? data.ids : [];
				const type = data && data.type ? data.type : 'product';
				const typeChanged = !!(data && data.typeChanged);
				if (ids && ids.length > 0) {
					this.fetchBatchProductDetails(ids, type, typeChanged);
				}
				uni.$off('productSelected');
			});
			// 开放全部页签，允许切换类型（切换时由选择页弹窗确认后清空列表）
			const currentTypeParam = this.listType ? `&currentType=${this.listType}` : '';
			uni.navigateTo({
				url: `/subpages/shop/decorateShop/selectProduct?mode=batch&categoryMode=single&tabs=product,tag,tagGroup${currentTypeParam}`,
			});
		},
		async fetchProductDetails(ids, type = 'product') {
			if (!ids || ids.length === 0) {
				return;
			}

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
		},
		async fetchBatchProductDetails(ids, type = 'product', typeChanged = false) {
			if (!ids || ids.length === 0) {
				return;
			}

			// 类型切换（选择页已弹窗确认）：清空原列表
			if (typeChanged) {
				this.productItems = [];
			}

			// 分类上限：商品最多20条，标签/标签组最多1条
			const remaining = type === 'product' ? this.maxItemCount - this.productItems.length : 1 - this.productItems.length;
			if (remaining <= 0) {
				uni.showToast({ title: this.limitTipText, icon: 'none' });
				return;
			}
			if (ids.length > remaining) {
				ids = ids.slice(0, remaining);
				uni.showToast({ title: `最多可再添加${remaining}个，已自动截取`, icon: 'none' });
			}

			if (type === 'product') {
				const products = await this.batchGetProductsByIds(ids, { showLoading: true });
				if (products && products.length > 0) {
					products.forEach((product) => {
						this.productItems.push({ name: '', product, productId: product.id, itemType: 'product' });
					});
				}
			} else if (type === 'tag') {
				const tags = await this.batchGetCategoriesByIds(ids, 'tag', { showLoading: true });
				if (tags && tags.length > 0) {
					tags.forEach((tag) => {
						this.productItems.push({ name: '', tag, tagId: tag.id, itemType: 'tag' });
					});
				}
			} else if (type === 'tagGroup') {
				const tagGroups = await this.batchGetCategoriesByIds(ids, 'tagGroup', { showLoading: true });
				if (tagGroups && tagGroups.length > 0) {
					tagGroups.forEach((tagGroup) => {
						this.productItems.push({ name: '', tagGroup, tagGroupId: tagGroup.id, itemType: 'tagGroup' });
					});
				}
			}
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
					uni.showToast({
						title: '获取商品详情失败',
						icon: 'none',
					});
				}
			} catch (e) {
				console.error('[showcaseEditor] 批量查询商品失败', e);
				if (options.showError !== false) {
					uni.showToast({
						title: '获取商品详情失败',
						icon: 'none',
					});
				}
			}
			return null;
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
					return res.data.filter(item => idSet.has(item.id));
				}

				if (options.showError !== false) {
					uni.showToast({
						title: '获取分类详情失败',
						icon: 'none',
					});
				}
			} catch (e) {
				console.error('[showcaseEditor] 批量查询分类失败', e);
				if (options.showError !== false) {
					uni.showToast({
						title: '获取分类详情失败',
						icon: 'none',
					});
				}
			}
			return null;
		},
		async finish() {
			if (!this.doneEnabled) {
				uni.showToast({
					title: '请选择商品',
					icon: 'none',
				});
				return;
			}
			const payload = {
				showcaseConfig: {
					columnStyle: this.currentMode.id,
					moduleTitle: this.moduleTitle,
					privacyType: this.privacyType,
					visibility: this.privacyType === 'public' ? 'public_all_fans' : 'private_only_self',
					productItems: this.productItems.map(item => ({
						name: item.name,
						productId: item.productId,
						tagId: item.tagId,
						tagGroupId: item.tagGroupId,
						itemType: item.itemType,
						coverPath: item.coverPath || '',
					})),
				},
			};

			const channel = this.getOpenerEventChannel && this.getOpenerEventChannel();
			if (channel) {
				try {
					channel.emit('showcaseEditorDone', payload);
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

/* 预览区域 */
.preview-section { margin-bottom: 24rpx; }
.preview-swiper { height: 560rpx; }
.preview-swiper swiper-item {
	display: flex;
	align-items: center;
	justify-content: center;
}
.preview-card {
	margin: 0 auto;
	width: 400rpx;
	min-height: 280rpx;
	border-radius: 14rpx;
	background: #fff;
	box-shadow: 0 6rpx 20rpx rgba(0,0,0,.06);
	padding: 20rpx;
	box-sizing: border-box;
	overflow: hidden;
}
.preview-products {
	display: grid;
	gap: 16rpx;
}
.preview-products--single {
	grid-template-columns: 1fr;
}
.preview-products--double {
	grid-template-columns: repeat(2, 1fr);
}
.preview-card--double {
	width: 600rpx;
}
.preview-products--triple {
	grid-template-columns: repeat(3, 1fr);
}
.preview-card--triple {
	width: 650rpx;
}
.preview-card--slide {
	width: 600rpx;
}
.preview-products--slide {
	display: flex;
	overflow-x: auto;
	gap: 16rpx;
}
.preview-product {
	display: flex;
	flex-direction: column;
}
.preview-image {
	width: 100%;
	padding-top: 100%;
	background: #f0f0f0;
	border-radius: 8rpx;
	margin-bottom: 8rpx;
}
.preview-title {
	font-size: 22rpx;
	color: #333;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
	margin-bottom: 4rpx;
}
.preview-price-row {
	display: flex;
	align-items: center;
	justify-content: space-between;
}
.preview-price {
	font-size: 26rpx;
	color: #ff7a7a;
	font-weight: 600;
}
.preview-cart-icon {
	width: 32rpx;
	height: 32rpx;
	border: 2rpx solid #8bb2f5;
	border-radius: 50%;
	position: relative;
}
.preview-cart-icon::after {
	content: '';
	position: absolute;
	top: 50%;
	left: 50%;
	transform: translate(-50%, -50%);
	width: 12rpx;
	height: 12rpx;
	border-left: 2rpx solid #8bb2f5;
	border-bottom: 2rpx solid #8bb2f5;
}
.style-name { text-align: center; font-size: 34rpx; color: #666; font-weight: 600; margin-top: 18rpx; }
.dots { display: flex; justify-content: center; gap: 16rpx; margin: 14rpx 0 24rpx; }
.dot { width: 14rpx; height: 14rpx; border-radius: 50%; background: #ddd; }
.dot.active { background: #43c16b; }

/* 单元格 */
.cell { background: #fff; border-radius: 14rpx; margin-bottom: 16rpx; min-height: 90rpx; padding: 0 24rpx; display: flex; align-items: center; justify-content: space-between; }
.cell-label { font-size: 40rpx; color: #222; }
.cell-right { display: flex; align-items: center; gap: 10rpx; }
.cell-value { font-size: 40rpx; color: #333; font-weight: 400; }

/* 填充内容区域 */
.extra-block { margin-top: 16rpx; }
.extra-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12rpx; }
.tip { font-size: 24rpx; color: #d7ddda; }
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
}
.extra-item.dragging {
	transform: scale(1.01);
	box-shadow: 0 8rpx 24rpx rgba(0,0,0,0.12);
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
.left-thumb { width: 56rpx; height: 56rpx; border-radius: 8rpx; background: #efefef; }
/* 缩略图容器：视频项在首帧封面上叠加播放按钮（对齐 ShopDecorateView poster 表现） */
.left-thumb-wrap { position: relative; width: 56rpx; height: 56rpx; }
.left-thumb-play {
	position: absolute; top: 0; left: 0; right: 0; bottom: 0;
	display: flex; align-items: center; justify-content: center;
	background: rgba(0, 0, 0, 0.3); border-radius: 8rpx;
}
.left-thumb-play::after {
	content: ''; width: 0; height: 0;
	border-style: solid; border-width: 9rpx 0 9rpx 15rpx;
	border-color: transparent transparent transparent #ffffff; margin-left: 3rpx;
}
.left-name-input { 
	flex: 1; 
	min-width: 0; 
	font-size: 28rpx; 
	color: #444; 
	height: 60rpx; 
	background: transparent; 
	padding: 0 12rpx; 
	border-radius: 8rpx;
	transition: background-color 0.2s ease;
}
.left-name-input:focus {
	background-color: #f0faf4;
}
.right-select { flex: 1; display: flex; align-items: center; gap: 4rpx; color: #999; font-size: 28rpx; min-width: 0; }
.product-name-text { display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2; line-clamp: 2; overflow: hidden; text-overflow: ellipsis; white-space: normal; word-break: break-all; flex: 1; min-width: 0; }

/* 批量添加区域 */
.batch-add-area { margin-top: 14rpx; height: 84rpx; border: 2rpx dashed #42c36b; border-radius: 12rpx; display: flex; align-items: center; justify-content: center; gap: 14rpx; background: #fafffb; }
.batch-add-text { font-size: 28rpx; color: #42c36b; }
.limit-tip { margin-top: 14rpx; height: 84rpx; display: flex; align-items: center; justify-content: center; color: #b0b0b0; font-size: 26rpx; background: #fafafa; border-radius: 12rpx; }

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

/* 标题输入弹窗 */
.title-input-popup { padding-bottom: env(safe-area-inset-bottom); }
.title-input-header { display: flex; align-items: center; justify-content: space-between; padding: 24rpx 32rpx; border-bottom: 1rpx solid #f0f0f0; }
.title-input-cancel { font-size: 30rpx; color: #999; }
.title-input-title { font-size: 32rpx; color: #333; font-weight: 600; }
.title-input-confirm { font-size: 30rpx; color: #42c36b; }
.title-input-body { padding: 32rpx; }
.title-input-field { width: 100%; height: 80rpx; background: #f5f5f5; border-radius: 12rpx; padding: 0 24rpx; font-size: 32rpx; color: #333; box-sizing: border-box; }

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

/* 排序方式选择弹窗 */
.sort-picker-popup { padding-bottom: env(safe-area-inset-bottom); }
.sort-picker-list { padding: 0 32rpx; }
.sort-picker-item { display: flex; align-items: center; justify-content: space-between; height: 100rpx; border-bottom: 1rpx solid #f0f0f0; }
.sort-picker-item:last-child { border-bottom: none; }
.sort-picker-text { font-size: 32rpx; color: #333; }
.sort-picker-item.active .sort-picker-text { color: #42c36b; font-weight: 600; }
.sort-picker-cancel { margin: 20rpx 32rpx; height: 88rpx; border-radius: 44rpx; background: #f5f5f5; color: #666; font-size: 30rpx; display: flex; align-items: center; justify-content: center; }
</style>
