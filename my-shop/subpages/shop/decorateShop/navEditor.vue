<template>
	<view class="page">
		<view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-row">
				<view class="nav-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<view class="nav-title">导航</view>
				<view class="nav-right"></view>
			</view>
		</view>

		<scroll-view scroll-y class="content">
			<!-- 预览区域 -->
			<view class="preview-section">
				<swiper
					class="preview-swiper"
					:current="currentIndex"
					previous-margin="100rpx"
					next-margin="100rpx"
					circular
					@change="onSwiperChange"
				>
					<swiper-item v-for="item in navStyleList" :key="item.id">
						<view class="card-wrap">
							<!-- 每行4个 -->
							<view v-if="item.id === 'row4'" class="mock-card mock-card--nav">
								<view class="mock-nav-row">
									<view v-for="i in 4" :key="i" class="mock-nav-slot">
										<view class="mock-nav-circle"></view>
										<view class="mock-nav-label"></view>
									</view>
								</view>
							</view>
							<!-- 每行5个 -->
							<view v-else-if="item.id === 'row5'" class="mock-card mock-card--nav">
								<view class="mock-nav-row">
									<view v-for="i in 5" :key="i" class="mock-nav-slot">
										<view class="mock-nav-circle"></view>
										<view class="mock-nav-label"></view>
									</view>
								</view>
							</view>
						</view>
					</swiper-item>
				</swiper>

				<view class="style-name">{{ currentStyle.name }}<text v-if="currentStyle.tip" class="style-tip">（{{ currentStyle.tip }}）</text></view>
				<view class="dots">
					<view
						v-for="(item, idx) in navStyleList"
						:key="item.id"
						class="dot"
						:class="{ active: idx === currentIndex }"
						@click="currentIndex = idx"
					/>
				</view>
			</view>

			<!-- 模块样式 -->
			<view class="cell" @click="showStylePicker = true">
				<text class="cell-label">模块样式</text>
				<view class="cell-right">
					<text class="cell-value">{{ currentStyle.name }}</text>
					<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
				</view>
			</view>

			<!-- 模块样式选择弹窗 -->
			<u-popup v-model="showStylePicker" mode="bottom" border-radius="24" :mask-close-able="true">
				<view class="style-picker-popup">
					<view class="style-picker-list">
						<view
							v-for="(item, idx) in navStyleList"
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

				<!-- 导航列表 -->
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
						<view class="left-thumb-wrap">
							<image
								v-if="item.product || item.tag || item.tagGroup || item.friend || item.coverPath || item.coverPathTemp"
								class="left-thumb"
								:src="getNavThumb(item)"
								mode="aspectFill"
							></image>
							<view v-else class="left-thumb"></view>
							<!-- 视频：缩略图上叠加播放按钮（参照 showcaseEditor） -->
							<view v-if="isNavVideo(item)" class="left-thumb-play" @click.stop="playNavVideo(item)"></view>
						</view>
					</view>
					<input
						class="left-name-input"
						v-model="item.name"
						placeholder="名称（可选）"
						placeholder-class="name-ph"
						maxlength="10"
					/>
					<view
						class="right-select"
						@click="editNavItem(idx)"
					>
						<text class="product-name-text">{{ truncateNavName(item) }}</text>
						<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
					</view>
					<u-icon name="trash" color="#bbb" size="30" @click="removeItem(idx)"></u-icon>
				</view>

				<!-- 添加按钮（列表最多 N 条，满员时隐藏入口并显示提示） -->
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
			<view class="done-btn" @click="finish">完成</view>
			<view class="safe-area"></view>
		</view>

		<!-- 模块标题输入弹窗 -->
		<u-popup v-model="showTitleInput" mode="bottom" border-radius="24" :mask-close-able="true">
			<view class="title-popup">
				<view class="title-popup-header">
					<text class="title-popup-title">模块标题</text>
				</view>
				<view class="title-popup-body">
					<input
						class="title-input"
						v-model="moduleTitle"
						placeholder="请输入模块标题（可选）"
						maxlength="20"
					/>
				</view>
				<view class="title-popup-footer">
					<view class="title-cancel" @click="showTitleInput = false">取消</view>
					<view class="title-confirm" @click="showTitleInput = false">确定</view>
				</view>
			</view>
		</u-popup>

		<!-- 谁可以看选择弹窗 -->
		<u-popup v-model="showPrivacyPicker" mode="bottom" border-radius="24" :mask-close-able="true">
			<view class="privacy-popup">
				<view class="privacy-list">
					<view
						v-for="(item, idx) in privacyOptions"
						:key="idx"
						class="privacy-item"
						:class="{ active: privacy === item.value }"
						@click="selectPrivacy(item.value)"
					>
						<text class="privacy-text">{{ item.label }}</text>
						<u-icon v-if="privacy === item.value" name="checkbox-mark" color="#42c36b" size="32"></u-icon>
					</view>
				</view>
				<view class="privacy-cancel" @click="showPrivacyPicker = false">取消</view>
			</view>
		</u-popup>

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

// 导航样式列表
const NAV_STYLE_LIST = [
	{ id: 'row4', name: '每行4个', tip: '建议尺寸 160x160' },
	{ id: 'row5', name: '每行5个', tip: '建议尺寸 128x128' },
];

export default {
	components: { MaterialLibraryPicker },
	data() {
		return {
			data: {},
			statusBarHeight: 0,
			currentIndex: 0,
			showStylePicker: false,
			showTitleInput: false,
			moduleTitle: '',
			showPrivacyPicker: false,
			privacy: 'public',
			privacyOptions: [
				{ label: '公开：所有粉丝可见', value: 'public' },
				{ label: '私密：仅自己可见', value: 'private' },
			],
			addMode: 'single',
			productItems: [],
			editingIndex: -1,
			navStyleList: NAV_STYLE_LIST,
			showAddMenu: false,
			materialEditingIndex: -1,
			userId: null,
			maxItemCount: 10, // 列表长度上限（满员后隐藏添加入口）
			// 拖动排序相关
			dragIndex: -1,
			pendingDragIndex: -1, // 长按前记录的触摸索引（touchstart 记录，longpress 激活时使用）
			dragStartY: 0,
			dragCurrentY: 0,
			dragItemHeight: 0,
			hasMoved: false,
		};
	},
	computed: {
		currentStyle() {
			return NAV_STYLE_LIST[this.currentIndex] || NAV_STYLE_LIST[0];
		},
		privacyLabel() {
			const option = this.privacyOptions.find(o => o.value === this.privacy);
			return option ? option.label : '公开：所有粉丝可见';
		},
	},
	onLoad(options) {
		const eventChannel = this.getOpenerEventChannel();
		eventChannel.on('acceptDataFromOpenerPage', (data) => {
			this.data = data;

			// 设置 currentIndex
			const idx = NAV_STYLE_LIST.findIndex((s) => s.id === data.style);
			if (idx >= 0) {
				this.currentIndex = idx;
			}

			// 设置 moduleTitle
			if (data.moduleTitle) {
				this.moduleTitle = data.moduleTitle;
			}

			// 设置 privacy
			if (data.privacyType) {
				this.privacy = data.privacyType;
			}

			// 设置 productItems
			if (data.productItems) {
				this.productItems = data.productItems;
			}

			// 加载详情列表
			this.loadNavDetails();
		});
		
		const sys = uni.getSystemInfoSync();
		this.statusBarHeight = sys.statusBarHeight || 0;
		
		this.userId = uni.getStorageSync('id');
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
		selectPrivacy(value) {
			this.privacy = value;
			this.showPrivacyPicker = false;
		},
		addSingleItem() {
			// 列表满员时拦截
			if (this.productItems.length >= this.maxItemCount) {
				uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
				return;
			}
			this.showAddMenu = true;
		},
		onAddMenuSelect(type) {
			this.showAddMenu = false;
			// 传入 -1 表示"待新增"：选中内容后才添加一条，未选择不添加（对齐 posterEditor）
			if (type === 'product') {
				this.openSelectProduct(-1);
			} else if (type === 'coverLibrary') {
				this.openMaterialLibrary(-1);
			} else {
				this.chooseFromAlbum(-1);
			}
		},
		openMaterialLibrary(index = 0) {
			this.materialEditingIndex = index;
			this.$refs.materialLibrary.open();
		},
		/** 素材库选择器返回结果（source: 'library' | 'album'） */
		onMaterialSelected(img) {
			let idx = this.materialEditingIndex;
			// 索引无效时（"加一个"待新增），选择后才添加一条
			if (idx < 0 || idx >= this.productItems.length) {
				if (this.productItems.length >= this.maxItemCount) {
					uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
					this.materialEditingIndex = -1;
					return;
				}
				this.productItems.push({ name: '', coverPath: '' });
				idx = this.productItems.length - 1;
			}
			if (img.source === 'album') {
				// 相册临时图，完成时在 finish 中上传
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
					// 索引无效时（"加一个"待新增），选择后才添加一条
					if (idx < 0 || idx >= this.productItems.length) {
						if (this.productItems.length >= this.maxItemCount) {
							uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
							return;
						}
						this.productItems.push({ name: '', coverPath: '' });
						idx = this.productItems.length - 1;
					}
					// 相册临时图，完成时在 finish 中上传
					this.$set(this.productItems[idx], 'coverPathTemp', temp);
				},
			});
		},
		editNavItem(idx) {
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
					// 索引无效时（“加一个”待新增），选中内容后才添加一条
					if (this.editingIndex < 0 || this.editingIndex >= this.productItems.length) {
						if (this.productItems.length >= this.maxItemCount) {
							uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
							this.editingIndex = -1;
							return;
						}
						this.productItems.push({ name: '', coverPath: '' });
						this.editingIndex = this.productItems.length - 1;
					}
					// 单选优先使用返回的实体 record，不再请求后台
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
							delete item.tagGroupId;
							delete item.tagGroup;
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
							delete item.tagGroupId;
							delete item.tagGroup;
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
					// 未选择内容：仅清空已有条目，不新增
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
		/** 解析PDF封面：取 /doc/resolve 得到 pdf 地址，转成同名 jpg 作为 coverPath */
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
				console.warn('[navEditor] 解析PDF封面地址失败', e);
			}
		},
		removeItem(idx) {
			this.productItems.splice(idx, 1);
		},
		onDragTouchStart(index, event) {
			// 仅记录待拖索引和起始位置，不激活拖拽（激活在 longpress 回调里）
			this.pendingDragIndex = index;
			this.dragStartY = event.touches[0].clientY;
			this.dragCurrentY = this.dragStartY;
			this.hasMoved = false;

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
		handleItemClick(index) {
			if (this.hasMoved) {
				this.hasMoved = false;
				return;
			}
		},
		measureItemHeight() {
			const query = uni.createSelectorQuery().in(this);
			query.select('.extra-item').boundingClientRect(rect => {
				if (rect && rect.height > 0) {
					this.dragItemHeight = rect.height;
				}
			}).exec();
		},
		getFullNavName(item) {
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
			return '选择商品/标签...';
		},
		truncateNavName(item) {
			// 剔除换行符（连续换行折叠为一个空格），超出部分交由 CSS 多行省略（最多两行）处理
			return this.getFullNavName(item).replace(/[\r\n]+/g, ' ');
		},
		getNavThumb(item) {
			if (!item) return '';
			// 相册临时封面恒为图片，直接返回
			if (item.coverPathTemp && item.coverPathTemp.length > 0) return item.coverPathTemp;
			const img = this.getNavRawImage(item);
			// 视频转首帧作缩略图（列表很小，截帧限 120 宽提速）
			return img ? this.toNavDisplayImageUrl(img, 120) : '';
		},
		/** 缩略图原始地址：封面图 coverPath > 商品主图/首图 > 分类图标 > 好友头像 */
		getNavRawImage(item) {
			if (!item) return '';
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
					} catch (e) {
						/* imageList 非 JSON 字符串时忽略 */
					}
				}
			} else if (item.itemType === 'tag' && item.tag && item.tag.categoryIcon) {
				img = item.tag.categoryIcon;
			} else if (item.itemType === 'tagGroup' && item.tagGroup && item.tagGroup.categoryIcon) {
				img = item.tagGroup.categoryIcon;
			} else if (item.itemType === 'friend' && item.friend && item.friend.avatarName) {
				// 好友头像：相对路径去掉 /uploads/ 前缀（末尾统一由 normalizeImageUrl 拼 uploadUrl）
				img = String(item.friend.avatarName).replace(/\/uploads\//g, '');
			}
			// time/pdf 等类型无实体图，缩略图统一走上面的 coverPath（pdf 封面在选择时写入 coverPath）
			return img;
		},
		/** 内容项是否为视频（叠加播放按钮用）：相册临时封面恒为图片，直接排除 */
		isNavVideo(item) {
			if (!item) return false;
			if (item.coverPathTemp && item.coverPathTemp.length > 0) return false;
			const raw = normalizeImageUrl(this.getNavRawImage(item), uploadUrl);
			if (!raw) return false;
			const cleanUrl = String(raw).split('?')[0].toLowerCase();
			return cleanUrl.endsWith('.mp4') || cleanUrl.endsWith('.mov') || cleanUrl.endsWith('.avi') || cleanUrl.endsWith('.m3u8');
		},
		/**
		 * 图片显示地址：url 为视频时转换为首帧封面（对齐 showcaseEditor/ShopDecorateView）
		 * 1. 本地服务器文件（含 /api/files/）：后缀替换为 .jpeg（服务端视频抽帧同路径 jpg）
		 * 2. 其它（远程/OSS）：追加阿里云视频截帧参数
		 */
		toNavDisplayImageUrl(url, snapshotWidth = 200) {
			const raw = normalizeImageUrl(url, uploadUrl);
			if (!raw) return '';
			const cleanUrl = String(raw).split('?')[0].toLowerCase();
			const isVideo = cleanUrl.endsWith('.mp4') || cleanUrl.endsWith('.mov') || cleanUrl.endsWith('.avi') || cleanUrl.endsWith('.m3u8');
			if (!isVideo) return raw;
			if (raw.includes('/api/files/')) {
				return raw.replace(/\.(mp4|mov|m4v|avi|mkv|webm)$/i, '.jpeg');
			}
			// 截帧提速：m_fast 取就近关键帧，w 限定输出宽度、h_0 等比缩放
			return raw + '?x-oss-process=video/snapshot,t_1000,f_jpg,w_' + snapshotWidth + ',h_0,m_fast';
		},
		/** 点击缩略图播放按钮：uni.previewMedia 播放视频，首帧封面作 poster */
		playNavVideo(item) {
			if (!this.isNavVideo(item)) return;
			const raw = this.getNavRawImage(item);
			const url = normalizeImageUrl(raw, uploadUrl);
			if (!url) return;
			uni.previewMedia({
				sources: [{ url, type: 'video', poster: this.toNavDisplayImageUrl(raw, 480) || '' }],
				current: 0,
				fail: () => {
					uni.showToast({ title: '视频播放失败', icon: 'none' });
				},
			});
		},
		batchSelect() {
			// 列表满员时拦截
			if (this.productItems.length >= this.maxItemCount) {
				uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
				return;
			}
			uni.$off('productSelected');
			uni.$on('productSelected', (data) => {
				const ids = data && data.ids ? data.ids : [];
				const type = data && data.type ? data.type : 'product';
				if (ids && ids.length > 0) {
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
					uni.showToast({
						title: '获取商品详情失败',
						icon: 'none',
					});
				}
			} catch (e) {
				console.error('[navEditor] 批量查询商品失败', e);
				if (options.showError !== false) {
					uni.showToast({
						title: '获取商品详情失败',
						icon: 'none',
					});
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
					products.forEach((product) => {
						this.productItems.push({ name: '', coverPath: product.image || '', product, productId: product.id, itemType: 'product' });
					});
				}
			} else if (type === 'tag') {
				const tags = await this.batchGetCategoriesByIds(ids, 'tag', { showLoading: true });
				if (tags && tags.length > 0) {
					tags.forEach((tag) => {
						this.productItems.push({ name: '', coverPath: '', tag, tagId: tag.id, itemType: 'tag' });
					});
				}
			} else if (type === 'tagGroup') {
				const tagGroups = await this.batchGetCategoriesByIds(ids, 'tagGroup', { showLoading: true });
				if (tagGroups && tagGroups.length > 0) {
					tagGroups.forEach((tagGroup) => {
						this.productItems.push({ name: '', coverPath: '', tagGroup, tagGroupId: tagGroup.id, itemType: 'tagGroup' });
					});
				}
			}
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
				console.error('[navEditor] 批量查询分类失败', e);
				if (options.showError !== false) {
					uni.showToast({
						title: '获取分类详情失败',
						icon: 'none',
					});
				}
			}
			return null;
		},

		// 加载详情列表
		async loadNavDetails() {
			if (!this.productItems || this.productItems.length === 0) {
				return;
			}

			// 提取商品 ID 列表（itemType === 'product'）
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

			// 提取标签 ID 列表（itemType === 'tag'）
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

			// 提取标签组 ID 列表（itemType === 'tagGroup'）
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

		// 上传封面图，返回 { filePath, docId } 或 null
		async uploadCoverFile(filePath) {
			try {
				const result = await this.$image.upload('/local-file/upload/dto', filePath, {
					path: 'images/shop',
					sourceType: 2
				});
				if (result && result.data && result.data.filePath) {
					return { filePath: result.data.filePath, docId: result.data.docId };
				}
				uni.showToast({
					title: (result && result.message) || '上传失败',
					icon: 'none'
				});
				return null;
			} catch (e) {
				uni.showToast({
					title: '上传失败',
					icon: 'none'
				});
				return null;
			}
		},

		async finish() {
			// 上传封面图：coverPathTemp -> coverPath
			for (const item of this.productItems) {
				if (item.coverPathTemp) {
					const res = await this.uploadCoverFile(item.coverPathTemp);
					if (!res) return; // 上传失败则中断保存
					item.coverPath = res.filePath;
					item.coverDocId = res.docId;
					delete item.coverPathTemp;
				}
			}

			const eventChannel = this.getOpenerEventChannel();
			eventChannel.emit('navEditorDone', {
				navConfig: {
					style: this.currentStyle.id,
					moduleTitle: this.moduleTitle,
					privacyType: this.privacy,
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
	padding: 18rpx 20rpx 0;
	box-sizing: border-box;
}

/* 预览区域 */
.preview-section {
	padding: 20rpx 0 10rpx;
	background-color: #f5f5f5;
}

.preview-swiper {
	height: 260rpx;
}

.card-wrap {
	display: flex;
	justify-content: center;
	align-items: center;
	height: 100%;
}

.mock-card {
	width: 500rpx;
	height: 240rpx;
	background-color: #fff;
	border-radius: 16rpx;
	padding: 20rpx 16rpx;
	box-shadow: 0 12rpx 40rpx rgba(0, 0, 0, 0.1);
	display: flex;
	justify-content: center;
	align-items: center;
}

.mock-card--nav {
	width: 480rpx;
	height: 200rpx;
}

.mock-nav-row {
	display: flex;
	flex-direction: row;
	justify-content: space-between;
	align-items: flex-start;
	width: 100%;
}

.mock-nav-slot {
	display: flex;
	flex-direction: column;
	align-items: center;
	width: 22%;
}

.mock-nav-circle {
	width: 64rpx;
	height: 64rpx;
	border-radius: 50%;
	background: linear-gradient(180deg, #f0f0f0, #e4e4e4);
	border: 1rpx solid #e8e8e8;
}

.mock-nav-label {
	width: 48rpx;
	height: 16rpx;
	border-radius: 4rpx;
	background: #e8e8e8;
	margin-top: 10rpx;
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

/* 单元格 */
.cell {
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 32rpx 30rpx;
	background-color: #fff;
	margin-bottom: 2rpx;

	.cell-label {
		font-size: 30rpx;
		color: #333;
	}

	.cell-right {
		display: flex;
		align-items: center;
		gap: 12rpx;

		.cell-value {
			font-size: 28rpx;
			color: #999;
		}
	}
}

/* 样式选择弹窗 */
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

/* 标题输入弹窗 */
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

/* 隐私选择弹窗 */
.privacy-popup {
	background-color: #fff;
	border-radius: 24rpx 24rpx 0 0;

	.privacy-list {
		max-height: 400rpx;
		overflow-y: auto;
	}

	.privacy-item {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 30rpx 30rpx;
		border-bottom: 1rpx solid #f0f0f0;

		&.active {
			.privacy-text {
				color: #42c36b;
			}
		}

		.privacy-text {
			font-size: 30rpx;
			color: #333;
		}
	}

	.privacy-cancel {
		text-align: center;
		padding: 30rpx;
		font-size: 30rpx;
		color: #999;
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

		.left-thumb {
			width: 56rpx;
			height: 56rpx;
			border-radius: 8rpx;
			background: #efefef;
		}

		.left-thumb-wrap {
			position: relative;
			width: 56rpx;
			height: 56rpx;
		}

		.left-thumb-play {
			position: absolute;
			top: 0;
			left: 0;
			right: 0;
			bottom: 0;
			display: flex;
			align-items: center;
			justify-content: center;
			background: rgba(0, 0, 0, 0.3);
			border-radius: 8rpx;
		}

		.left-thumb-play::after {
			content: '';
			width: 0;
			height: 0;
			border-style: solid;
			border-width: 9rpx 0 9rpx 15rpx;
			border-color: transparent transparent transparent #ffffff;
			margin-left: 3rpx;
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
		margin: 30rpx 0;
		padding: 24rpx;
		text-align: center;
		font-size: 30rpx;
		color: #42c36b;
		border: 2rpx dashed #42c36b;
		border-radius: 12rpx;
		background-color: rgba(66, 195, 107, 0.05);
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

/* 素材库弹窗 */
.material-popup {
	height: 100%;
	display: flex;
	flex-direction: column;
	background-color: #fff;
	border-radius: 24rpx 24rpx 0 0;

	.material-header {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 30rpx;
		border-bottom: 1rpx solid #f0f0f0;

		.material-close {
			width: 60rpx;
		}

		.material-title {
			flex: 1;
			text-align: center;
			font-size: 32rpx;
			font-weight: 600;
			color: #333;
		}

		.material-album {
			display: flex;
			align-items: center;
			gap: 8rpx;
			width: 200rpx;
			justify-content: flex-end;

			.material-album-text {
				font-size: 24rpx;
				color: #333;
			}
		}
	}

	.material-tabs {
		display: flex;
		border-bottom: 1rpx solid #f0f0f0;

		.material-tab {
			flex: 1;
			text-align: center;
			padding: 24rpx 0;
			position: relative;

			&.active {
				.material-tab-text {
					color: #42c36b;
					font-weight: 600;
				}
			}

			.material-tab-text {
				font-size: 28rpx;
				color: #666;
			}

			.material-tab-line {
				position: absolute;
				bottom: 0;
				left: 50%;
				transform: translateX(-50%);
				width: 60rpx;
				height: 4rpx;
				background-color: #42c36b;
				border-radius: 2rpx;
			}
		}
	}

	.category-tabs-wrap {
		white-space: nowrap;
		padding: 20rpx 30rpx;
		border-bottom: 1rpx solid #f0f0f0;

		.category-tabs {
			display: inline-flex;
			gap: 20rpx;

			.category-tab {
				padding: 12rpx 24rpx;
				border-radius: 30rpx;
				background-color: #f5f5f5;

				&.active {
					background-color: #42c36b;

					.category-tab-text {
						color: #fff;
					}
				}

				.category-tab-text {
					font-size: 24rpx;
					color: #666;
				}
			}
		}
	}

	.material-search {
		display: flex;
		align-items: center;
		gap: 16rpx;
		padding: 20rpx 30rpx;
		border-bottom: 1rpx solid #f0f0f0;

		.material-search-input {
			flex: 1;
			height: 64rpx;
			background-color: #f5f5f5;
			border-radius: 32rpx;
			padding: 0 24rpx;
			font-size: 26rpx;
			color: #333;
		}

		.material-search-filter {
			width: 64rpx;
			height: 64rpx;
			display: flex;
			justify-content: center;
			align-items: center;
			background-color: #f5f5f5;
			border-radius: 32rpx;
		}
	}

	.material-content {
		flex: 1;
		overflow-y: auto;
	}

	.material-grid {
		display: flex;
		flex-wrap: wrap;
		padding: 20rpx;
		gap: 20rpx;

		.material-grid-item {
			width: calc((100% - 40rpx) / 3);
			position: relative;
			border-radius: 12rpx;
			overflow: hidden;

			&.active {
				&::after {
					content: '';
					position: absolute;
					top: 0;
					left: 0;
					right: 0;
					bottom: 0;
					border: 4rpx solid #42c36b;
					border-radius: 12rpx;
					pointer-events: none;
				}
			}

			.material-grid-img {
				width: 100%;
				height: 200rpx;
			}

			.material-grid-img-wrap {
				position: relative;

				.material-grid-img {
					width: 100%;
					height: 200rpx;
				}
			}

			.material-grid-name {
				display: block;
				padding: 12rpx 8rpx;
				font-size: 22rpx;
				color: #666;
				text-align: center;
				overflow: hidden;
				text-overflow: ellipsis;
				white-space: nowrap;
			}

			.material-check {
				position: absolute;
				top: 8rpx;
				right: 8rpx;
				width: 36rpx;
				height: 36rpx;
				background-color: #42c36b;
				border-radius: 50%;
				display: flex;
				justify-content: center;
				align-items: center;
			}
		}
	}

	.material-loading,
	.material-empty {
		width: 100%;
		padding: 40rpx 0;
		text-align: center;

		.loading-text,
		.material-empty-text {
			font-size: 24rpx;
			color: #999;
		}
	}

	.material-footer {
		padding: 20rpx 30rpx;
		padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
		border-top: 1rpx solid #f0f0f0;

		.material-confirm {
			height: 88rpx;
			line-height: 88rpx;
			text-align: center;
			background-color: #42c36b;
			border-radius: 44rpx;
			font-size: 32rpx;
			color: #fff;
			font-weight: 600;
		}

		.safe-area {
			height: env(safe-area-inset-bottom);
		}
	}
}

.name-ph {
	color: #bbb;
	font-size: 28rpx;
}
</style>