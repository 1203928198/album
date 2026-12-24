<template>
	<view class="page">
		<view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-row">
				<view class="nav-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<view class="nav-title">店铺招牌</view>
				<view class="nav-right"></view>
			</view>
		</view>

		<scroll-view scroll-y class="content">
			<swiper
				class="preview-swiper"
				:current="currentIndex"
				previous-margin="100rpx"
				next-margin="100rpx"
				circular
				@change="onSwiperChange"
			>
				<swiper-item v-for="item in styleList" :key="item.id">
					<view class="card-wrap">
						<view class="mock-card" :class="'mock-card--' + item.id">
							<view class="mock-top"></view>
							<view class="mock-header-row">
								<view class="mock-search"></view>
								<view class="mock-icon-btn"></view>
								<view class="mock-icon-btn"></view>
							</view>
							<view class="mock-mid" :class="'mock-mid--' + item.id">
								<view class="mock-logo"></view>
								<view class="mock-lines">
									<view class="mock-line w1"></view>
									<view class="mock-line w2"></view>
								</view>
							</view>
							<view v-if="item.id === 'fullscreen'" class="mock-overlay-tip"></view>
						</view>
					</view>
				</swiper-item>
			</swiper>

			<view class="style-name">{{ currentStyle.name }}</view>
			<view class="dots">
				<view
					v-for="(item, idx) in styleList"
					:key="item.id"
					class="dot"
					:class="{ active: idx === currentIndex }"
					@click="currentIndex = idx"
				/>
			</view>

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
							v-for="(item, idx) in styleList"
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

			<view class="cell" @click="editShopInfo">
				<text class="cell-label">编辑店铺信息</text>
				<view class="cell-right">
					<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
				</view>
			</view>

			<view v-if="currentStyle.id !== 'minimal' && currentStyle.id !== 'fullscreen'" class="bg-block">
				<text class="bg-title">背景图</text>
				<view class="bg-uploader" @click="chooseBackground">
					<image v-if="localBgPath" :src="localBgPath" class="bg-img" mode="aspectFill" />
					<view v-else class="bg-empty">
						<u-icon name="camera" color="#9aa0a6" size="40"></u-icon>
					</view>
				</view>
			</view>

			<view v-if="currentStyle.id === 'fullscreen'" class="extra-block">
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

				<!-- 共用商品列表（统一样式） -->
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
							:src="getProductThumb(item)"
							mode="aspectFill"
						></image>
						<view v-else class="left-thumb"></view>
					</view>
					<input
						class="left-name-input"
						v-model="item.name"
						placeholder="导航名称"
						maxlength="10"
					/>
					<view
						class="right-select"
						@click="editProduct(idx)"
					>
						<text class="product-name-text">{{ truncateProductName(item) }}</text>
						<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
					</view>
					<u-icon name="trash" color="#bbb" size="30" @click="removeItem(idx)"></u-icon>
				</view>

				<!-- 添加按钮（列表最多 10 条，满员时隐藏入口并显示提示） -->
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
			<view class="done-btn" :class="{ disabled: isDoneBtnDisabled }" @click="finish">完成</view>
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

		<!-- 背景图来源选择弹窗 -->
		<u-popup v-model="showBgSourcePicker" mode="bottom" border-radius="24" :mask-close-able="true">
			<view class="add-menu-popup">
				<view class="add-menu-item" @click="onBgSourceSelect('camera')">
					<text class="add-menu-text">拍照</text>
				</view>
				<view class="add-menu-item" @click="onBgSourceSelect('album')">
					<text class="add-menu-text">从手机相册选择</text>
				</view>
				<view class="add-menu-cancel" @click="showBgSourcePicker = false">取消</view>
			</view>
		</u-popup>

		<!-- 素材库选择器 -->
		<MaterialLibraryPicker ref="materialLibrary" @confirm="onMaterialSelected" />

	</view>
</template>

<script>
import { uploadUrl } from '@/utils/BaseUrl';
import { normalizeImageUrl } from '@/utils/imageUrl.js';
import { SIGNBOARD_STYLE_LIST, TIME_OPTIONS } from './decorateShopConfig.js';
import MaterialLibraryPicker from './components/MaterialLibraryPicker.vue';

export default {
	components: { MaterialLibraryPicker },
	data() {
		return {
			data: {},
			statusBarHeight: 0,
			currentIndex: 0,
			bgDocId:null,
			bgFilePath:'',
			localBgPath: null,
			showStylePicker: false,
			addMode: 'single', // 'single' | 'batch'
			productItems: [], // 共用列表 [{ name: '', product: null }]
			maxItemCount: 10, // 列表长度上限（满员后隐藏添加入口）
			editingIndex: -1,
			styleList: SIGNBOARD_STYLE_LIST,
			showAddMenu: false,
			showBgSourcePicker: false,
			materialEditingIndex: -1,
			userId: null,
			// 拖动排序相关
			dragIndex: -1, // 当前拖动的索引（longpress 激活后才有效）
			pendingDragIndex: -1, // 长按前记录的触摸索引（touchstart 记录，longpress 激活时使用）
			dragStartY: 0, // 拖动起始Y坐标
			dragCurrentY: 0, // 拖动当前Y坐标
			dragItemHeight: 0, // 实际测量的item高度
			hasMoved: false, // 是否发生了拖动移动
		};
	},
	computed: {
		currentStyle() {
			return SIGNBOARD_STYLE_LIST[this.currentIndex] || SIGNBOARD_STYLE_LIST[0];
		},
		isDoneBtnDisabled() {
			return this.currentStyle.id === 'fullscreen' && (!this.productItems || this.productItems.length === 0);
		},
	},
	onLoad(options) {
		const eventChannel = this.getOpenerEventChannel();
		eventChannel.on('acceptDataFromOpenerPage', (data) => {
			this.data = data;

			// 设置 currentIndex
			const idx = SIGNBOARD_STYLE_LIST.findIndex((s) => s.id === data.style);
			if (idx >= 0) {
				this.currentIndex = idx;
			}

			// 设置 localBgPath
			if (data.bgFilePath) {
				this.localBgPath = normalizeImageUrl(data.bgFilePath, uploadUrl);
				this.bgFilePath = data.bgFilePath;	
			}

			// 设置 productItems（防御历史脏数据超出上限：加载时按 maxItemCount 截断，渲染/新增/保存均以截断后的列表为准）
			if (data.productItems) {
				this.productItems = data.productItems.slice(0, this.maxItemCount);

				// // 如果是全屏风格，需要从服务端获取完整商品信息
				// if (data.style === 'fullscreen') {
				// 	this.loadFullscreenProducts();
				// }
			}
			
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
			if (this.styleList[this.currentIndex] && this.styleList[this.currentIndex].id === 'fullscreen') {
				this.loadFullscreenProducts();
			}
		},
		chooseBackground() {
			this.showBgSourcePicker = true;
		},
		editShopInfo() {
			// 已设置背景图时，把展示地址带给店铺信息页展示
			const bgParam = this.localBgPath ? `?bgImg=${encodeURIComponent(this.localBgPath)}` : '';
			uni.navigateTo({
				url: `/subpages/shop/decorateShop/editShopInfo${bgParam}`,
				events: {
					// editShopInfo 上传背景图成功后同步最新状态
					editShopInfoBgChanged: (payload = {}) => {
						if (payload.bgFilePath) {
							this.bgFilePath = payload.bgFilePath;
							this.bgDocId = payload.bgDocId || null;
							// 同步本地预览路径，避免 finish() 误判"背景图有变化"重复上传
							this.localBgPath = normalizeImageUrl(payload.bgFilePath, uploadUrl);
						}
					},
				},
			});
		},
		onBgSourceSelect(source) {
			this.showBgSourcePicker = false;
			uni.chooseImage({
				count: 1,
				sizeType: ['compressed'],
				sourceType: [source], // 单一来源，避免 iOS 系统 ActionSheet 定位错乱
				success: (res) => {
					const temp = res.tempFilePaths && res.tempFilePaths[0];
					if (!temp) return;
					this.localBgPath = temp;
				},
			});
		},
		selectStyle(idx) {
			this.currentIndex = idx;
			this.showStylePicker = false;
		},
		addSingleItem() {
			// 列表满员时拦截
			if (this.productItems.length >= this.maxItemCount) {
				uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
				return;
			}
			// 点击 + 加一个 打开操作菜单
			this.showAddMenu = true;
		},
		onAddMenuSelect(type) {
			this.showAddMenu = false;
			// 传入 -1 表示"待新增"：选中内容后才添加一条，未选择不添加
			if (type === 'product') {
				this.openSelectProduct(-1);
			} else if (type === 'coverLibrary') {
				this.openMaterialLibrary(-1);
			} else {
				// 从手机相册选封面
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
			// 索引无效时（"加一个"新增），选择后添加一条
			if (idx < 0 || idx >= this.productItems.length) {
				if (this.productItems.length >= this.maxItemCount) {
					uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
					this.materialEditingIndex = -1;
					return;
				}
				this.productItems.push({ name: '', product: null });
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
					// 索引无效时（"加一个"新增），选择后添加一条
					if (idx < 0 || idx >= this.productItems.length) {
						if (this.productItems.length >= this.maxItemCount) {
							uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
							return;
						}
						this.productItems.push({ name: '', product: null });
						idx = this.productItems.length - 1;
					}
					// 选择之后保存到对应项的 coverPathTemp，完成时在 finish 中上传
					this.$set(this.productItems[idx], 'coverPathTemp', temp);
				},
			});
		},
		editProduct(idx) {
			this.openSelectProduct(idx);
		},
		/** 初始化时补全好友条目显示信息（保存的数据只存 friendId） */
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
				console.error('[signboardEditor] 补全好友信息失败:', e);
			}
		},
		/** 初始化时补全 PDF 条目显示信息（保存的数据只存 pdfId，按ID批量查询补全展示名/文件地址） */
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
						// coverPath 为空时，用 PDF 文件地址推导 jpg 封面（末尾 .pdf 替换为 .jpg）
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
				console.error('[signboardEditor] 补全PDF信息失败:', e);
			}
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
					// 索引无效时（"加一个"新增），选中内容后再添加一条
					if (this.editingIndex < 0 || this.editingIndex >= this.productItems.length) {
						if (this.productItems.length >= this.maxItemCount) {
							uni.showToast({ title: `最多添加${this.maxItemCount}个内容`, icon: 'none' });
							this.editingIndex = -1;
							return;
						}
						this.productItems.push({ name: '', product: null });
						this.editingIndex = this.productItems.length - 1;
					}
					// 单选时直接使用返回的实体 record，不再请求后台
					if (record) {
						const item = this.productItems[this.editingIndex];
						if (resultType === 'product') {
							item.product = record;
							item.productId = record.id;
							item.itemType = 'product';
						} else if (resultType === 'tag') {
							item.tag = record;
							item.tagId = record.id;
							item.itemType = 'tag';
						} else if (resultType === 'tagGroup') {
							item.tagGroup = record;
							item.tagGroupId = record.id;
							item.itemType = 'tagGroup';
						} else if (resultType === 'time') {
							// 时间类型：清理其他类型字段，只保留时间 key（名称显示时按 TIME_OPTIONS 关联）
							delete item.productId;
							delete item.product;
							delete item.tagId;
							delete item.tag;
							delete item.tagGroupId;
							delete item.tagGroup;
							delete item.timeName;
							item.timeKey = record.id;
							item.itemType = 'time';
						} else if (resultType === 'friend') {
							// 好友类型：清理其他类型字段，只保留好友信息
							delete item.productId;
							delete item.product;
							delete item.tagId;
							delete item.tag;
							delete item.tagGroupId;
							delete item.tagGroup;
							delete item.timeKey;
							delete item.timeName;
							item.friend = record;
							item.friendId = record.id;
							item.itemType = 'friend';
						} else if (resultType === 'pdf') {
							// PDF 类型：清理其他类型字段，只保留 PDF 记录信息（record.id 为 shop_pdf_file.id）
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
							item.pdf = record;
							item.pdfId = record.id;
							item.itemType = 'pdf';
							// coverPath/coverPathTemp 原始值优先级更高，仅都为空时按 docId 解析 PDF 地址并推导 jpg 封面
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
		removeItem(idx) {
			this.productItems.splice(idx, 1);
		},
		// 拖动排序相关方法（需长按 drag-handle 激活后才可拖动）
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

			// 计算跨越了多少个 item
			const itemHeight = this.dragItemHeight || 98;
			const moveItems = Math.floor(Math.abs(deltaY) / itemHeight);
			if (moveItems === 0) {
				// 记录是否发生了移动
				if (Math.abs(deltaY) > 5) {
					this.hasMoved = true;
				}
				return;
			}

			this.hasMoved = true;
			const direction = deltaY > 0 ? 1 : -1;
			const targetIndex = this.dragIndex + direction;

			if (targetIndex < 0 || targetIndex >= this.productItems.length) return;

			// 交换数据
			const temp = this.productItems[this.dragIndex];
			this.$set(this.productItems, this.dragIndex, this.productItems[targetIndex]);
			this.$set(this.productItems, targetIndex, temp);

			// 更新拖动索引和基准位置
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
				// 商品名称
				let title = '无标题';
				if (item.product.name && item.product.name.trim().replace(/[\u200B-\u200D\uFEFF]/g, '').length > 0) {
					title = item.product.name;
				} else if (item.product.description && item.product.description.trim().replace(/[\u200B-\u200D\uFEFF]/g, '').length > 0) {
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
		truncateProductName(item) {
			const full = this.getFullProductName(item);
			return full.length > 15 ? full.slice(0, 15) + '...' : full;
		},
		getProductThumb(item) {

			if (!item) return '';
			
			// coverPathTemp 手动指定新选择
			if (item.coverPathTemp && item.coverPathTemp.length > 0) return item.coverPathTemp;

			let img = ''
			if (item.coverPath && item.coverPath.length > 0) {
				img = item.coverPath
			} else if (item.itemType === 'product' && item.product) {
				const product = item.product;
				if (product.imageList && product.imageList.length > 0) {
					const imageList = JSON.parse(product.imageList)
					if (imageList.length > 0) {
						img = imageList[0]
					}
				}
			} else if (item.itemType === 'tag' && item.tag && item.tag.categoryIcon) {
				img = item.tag.categoryIcon;
			} else if (item.itemType === 'friend' && item.friend && item.friend.avatarName) {
				// 好友头像
				img = item.friend.avatarName.replace(/\/uploads\//g, '');

				console.log("好友头像", img)
			}
			// tagGroup 无图片，不处理
			return img && img.length > 0 ? normalizeImageUrl(img, uploadUrl) : '';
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
				const records = data && Array.isArray(data.records) ? data.records : [];
				if (records && records.length > 0) {
					// 多选时优先使用返回的实体 records，不再请求后台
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

		// 通用方法：根据ID列表批量查询商品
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
				console.error('[signboardEditor] 批量查询商品失败', e);
				if (options.showError !== false) {
					uni.showToast({
						title: '获取商品详情失败',
						icon: 'none',
					});
				}
			}

			return null;
		},

		// 根据ID列表批量查询商品详情（单选）
		async fetchProductDetails(ids, type = 'product') {
			if (!ids || ids.length === 0) {
				return;
			}

			try {
				if (type === 'product') {
					const products = await this.batchGetProductsByIds(ids, { showLoading: true });
					if (products && products.length > 0) {
						const item = this.productItems[this.editingIndex];
						item.product = products[0];
						item.productId = products[0].id;
						item.itemType = 'product';
					}
				} else if (type === 'tag') {
					const tags = await this.batchGetCategoriesByIds(ids, 'tag', { showLoading: true });
					if (tags && tags.length > 0) {
						const item = this.productItems[this.editingIndex];
						item.tag = tags[0];
						item.tagId = tags[0].id;
						item.itemType = 'tag';
					}
				} else if (type === 'tagGroup') {
					const tagGroups = await this.batchGetCategoriesByIds(ids, 'tagGroup', { showLoading: true });
					if (tagGroups && tagGroups.length > 0) {
						const item = this.productItems[this.editingIndex];
						item.tagGroup = tagGroups[0];
						item.tagGroupId = tagGroups[0].id;
						item.itemType = 'tagGroup';
					}
				}
			} finally {
				this.editingIndex = -1;
			}
		},

		// 批量选择时根据ID列表批量查询详情（records 缺失时的兜底）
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

		// 按类型把实体列表批量追加到条目中（受列表上限约束，超出部分截取）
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
					this.productItems.push({ name: '', product: record, productId: record.id, itemType: 'product' });
				} else if (type === 'tag') {
					this.productItems.push({ name: '', tag: record, tagId: record.id, itemType: 'tag' });
				} else if (type === 'tagGroup') {
					this.productItems.push({ name: '', tagGroup: record, tagGroupId: record.id, itemType: 'tagGroup' });
				} else if (type === 'time') {
					this.productItems.push({ name: '', timeKey: record.id, itemType: 'time' });
				} else if (type === 'friend') {
					this.productItems.push({ name: '', friend: record, friendId: record.id, itemType: 'friend' });
				} else if (type === 'pdf') {
					const pdfEntry = { name: '', pdf: record, pdfId: record.id, itemType: 'pdf' };
					this.productItems.push(pdfEntry);
					// record 无 fileUrl，按 docId 解析 PDF 地址后推导 jpg 封面
					if (record && record.docId) {
						this.resolvePdfCover(pdfEntry, record.docId);
					}
				}
			});
		},

		/** 按 docId 解析 PDF 文件地址（GET /doc/resolve），推导条目 jpg 封面（coverPath 原始值优先，仅在为空时设置） */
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
				console.warn('[signboardEditor] 解析PDF封面地址失败', e);
			}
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
					// 根据 ID 列表过滤出选中的分类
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
				console.error('[signboardEditor] 批量查询分类失败', e);
				if (options.showError !== false) {
					uni.showToast({
						title: '获取分类详情失败',
						icon: 'none',
					});
				}
			}

			return null;
		},

		// 全屏风格加载时，从服务端获取完整信息
		async loadFullscreenProducts() {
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

			// 好友条目：保存时只存 friendId，这里补全好友显示信息
			await this.hydrateFriendItems();
			// PDF 条目：保存时只存 pdfId，这里补全 PDF 显示信息
			await this.hydratePdfItems();
		},

		// 上传图片
		async uploadImage(filePath) {
			try {
				const result = await this.$image.upload('/local-file/upload/dto', filePath, {
					path: 'images/shop',
					sourceType: 2
				});
				if (result && result.data && result.data.filePath) {
					this.bgFilePath = result.data.filePath;
					this.bgDocId = result.data.docId;
					uni.showToast({
						title: '上传成功',
						icon: 'success'
					});
					return true;
				}
				uni.showToast({
					title: (result && result.message) || '上传失败',
					icon: 'none'
				});
				return false;
			} catch (e) {
				uni.showToast({
					title: '上传失败',
					icon: 'none'
				});
				return false;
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
			if (this.isDoneBtnDisabled) {
				uni.showToast({ title: '请添加内容', icon: 'none' });
				return;
			}

			// 全屏轮播
			if (this.currentStyle.id === 'fullscreen') {

				// 上传封面图：coverPathTemp -> coverPath
				for (const item of this.productItems) {
					if (item.coverPathTemp) {
						const res = await this.uploadCoverFile(item.coverPathTemp);
						if (!res) return; // 上传失败则中断保存
						item.coverPath = res.filePath;
						delete item.coverPathTemp;
					}
				}
				
				// 非全屏轮播
			} else {

				// 背景图有变化 上传背景图
				if (this.localBgPath && this.localBgPath !== normalizeImageUrl(this.bgFilePath, uploadUrl)) {
					if (!await this.uploadImage(this.localBgPath)) {
						return;
					}
				}
			}

			const payload = {
				style: this.currentStyle.id,
				bgDocId: this.bgDocId,
				bgFilePath: this.bgFilePath,
				productItems: this.productItems.map(item => ({
					name: item.name,
					productId: item.productId,
					tagId: item.tagId,
					tagGroupId: item.tagGroupId,
					timeKey: item.timeKey,
					friendId: item.friendId,
					pdfId: item.pdfId,
					itemType: item.itemType,
					coverPath: item.coverPath || '',
				})),
			};

			const channel = this.getOpenerEventChannel && this.getOpenerEventChannel();
			if (channel) {
				channel.emit('signboardEditorDone', payload);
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
.preview-swiper { height: 340rpx; }
.card-wrap { display: flex; justify-content: center; }
.mock-card { width: 520rpx; height: 300rpx; border-radius: 16rpx; background: #fff; box-shadow: 0 8rpx 24rpx rgba(0,0,0,.08); padding: 18rpx; box-sizing: border-box; display: flex; flex-direction: column; }
.mock-card--default { background: linear-gradient(180deg,#f5f6f7,#efefef); }
.mock-card--default2 { background: linear-gradient(180deg,#f6f7f8,#f0f1f2); }
.mock-card--classic { background: linear-gradient(180deg,#f8f9fb,#f1f2f4); }
.mock-card--minimal { background: #fafafa; }
.mock-card--fullscreen { background: linear-gradient(180deg,#efefef 0%, #dedede 62%, #d2d2d2 100%); }
.mock-top { height: 18rpx; width: 88%; margin: 0 auto 12rpx; border-radius: 9rpx; background: rgba(255,255,255,.65); }
.mock-header-row { display: flex; align-items: center; gap: 10rpx; margin-bottom: 14rpx; }
.mock-search { height: 38rpx; flex: 1; border-radius: 19rpx; background: rgba(255,255,255,.92); }
.mock-icon-btn { width: 32rpx; height: 32rpx; border-radius: 50%; background: rgba(255,255,255,.9); }
.mock-mid { margin-top: auto; height: 78rpx; border-radius: 12rpx; background: rgba(255,255,255,.95); display: flex; align-items: center; padding: 0 14rpx; box-sizing: border-box; }
.mock-logo { width: 42rpx; height: 42rpx; border-radius: 50%; background: #53c97a; flex-shrink: 0; }
.mock-lines { margin-left: 12rpx; flex: 1; }
.mock-line { height: 10rpx; border-radius: 6rpx; background: #e2e5e9; margin-bottom: 8rpx; }
.mock-line:last-child { margin-bottom: 0; }
.mock-line.w1 { width: 60%; }
.mock-line.w2 { width: 40%; }
.mock-mid--default { background: rgba(255,255,255,.92); }
.mock-mid--default2 { background: rgba(255,255,255,.93); }
.mock-mid--classic { background: rgba(255,255,255,.94); }
.mock-mid--minimal { background: #ffffff; border: 1rpx solid #f0f0f0; }
.mock-mid--fullscreen { background: rgba(255,255,255,.94); }
.mock-overlay-tip { margin-top: 8rpx; width: 34%; height: 8rpx; border-radius: 4rpx; background: rgba(255,255,255,.45); align-self: center; }
.style-name { text-align: center; font-size: 34rpx; color: #666; font-weight: 600; margin-top: 18rpx; }
.dots { display: flex; justify-content: center; gap: 16rpx; margin: 14rpx 0 24rpx; }
.dot { width: 14rpx; height: 14rpx; border-radius: 50%; background: #ddd; }
.dot.active { background: #43c16b; }
.cell { background: #fff; border-radius: 14rpx; margin-bottom: 16rpx; min-height: 90rpx; padding: 0 24rpx; display: flex; align-items: center; justify-content: space-between; }
.cell-label { font-size: 40rpx; color: #222; }
.cell-right { display: flex; align-items: center; gap: 10rpx; }
.cell-value { font-size: 40rpx; color: #333; font-weight: 400; }
.bg-block { margin-top: 6rpx; }
.bg-title { display: block; margin: 18rpx 0 10rpx; font-size: 28rpx; color: #bbb; }
.bg-uploader { width: 280rpx; height: 180rpx; border-radius: 12rpx; overflow: hidden; background: #efefef; }
.bg-img { width: 100%; height: 100%; }
.bg-empty { width: 100%; height: 100%; display: flex; align-items: center; justify-content: center; }
.extra-block { margin-top: 16rpx; }
.extra-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12rpx; }
.tip { font-size: 24rpx; color: #d7ddda; }
.mini-actions { display: flex; gap: 10rpx; }
.mini-btn { font-size: 24rpx; color: #999; background: #fff; padding: 8rpx 18rpx; border-radius: 20rpx; border: 2rpx solid #e5e5e5; }
.mini-btn.active { color: #42c36b; border-color: #42c36b; background: #f0faf4; }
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
.right-select { margin-left: auto; color: #999; font-size: 28rpx; flex-shrink: 0; max-width: 250rpx; display: flex; align-items: center; gap: 4rpx; }
.product-name-text { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; display: block; flex: 1; min-width: 0; }
.add-one { margin-top: 14rpx; height: 84rpx; border: 2rpx dashed #42c36b; border-radius: 12rpx; display: flex; align-items: center; justify-content: center; color: #42c36b; background: #fafffb; }

/* 批量添加区域 */
.batch-add-area { margin-top: 14rpx; height: 84rpx; border: 2rpx dashed #42c36b; border-radius: 12rpx; display: flex; align-items: center; justify-content: center; gap: 14rpx; background: #fafffb; }
.batch-add-text { font-size: 28rpx; color: #42c36b; }
/* 列表满员提示（替代添加入口） */
.limit-tip { margin-top: 14rpx; height: 84rpx; display: flex; align-items: center; justify-content: center; color: #b0b0b0; font-size: 26rpx; background: #fafafa; border-radius: 12rpx; }
.bottom-space { height: 30rpx; }
.footer { background: #fff; padding: 12rpx 18rpx 0; border-top: 1rpx solid #eee; }
.done-btn { height: 86rpx; border-radius: 43rpx; background: linear-gradient(135deg,#44c56d,#31ad55); color: #fff; font-size: 34rpx; font-weight: 600; display: flex; align-items: center; justify-content: center; }
.done-btn.disabled { background: #e0e0e0; color: #9e9e9e; }
.safe-area { height: env(safe-area-inset-bottom); }

/* 模块样式选择弹窗 */
.style-picker-popup { padding-bottom: env(safe-area-inset-bottom); }
.style-picker-list { padding: 0 32rpx; }
.style-picker-item { display: flex; align-items: center; justify-content: space-between; height: 100rpx; border-bottom: 1rpx solid #f0f0f0; }
.style-picker-item:last-child { border-bottom: none; }
.style-picker-text { font-size: 32rpx; color: #333; }
.style-picker-item.active .style-picker-text { color: #42c36b; font-weight: 600; }
.style-picker-cancel { margin: 20rpx 32rpx; height: 88rpx; border-radius: 44rpx; background: #f5f5f5; color: #666; font-size: 30rpx; display: flex; align-items: center; justify-content: center; }

/* 加一个操作菜单 */
.add-menu-popup {
	padding-bottom: env(safe-area-inset-bottom);
}
.add-menu-item {
	background: #fff;
	display: flex;
	align-items: center;
	justify-content: center;
	height: 110rpx;
	border-bottom: 1rpx solid #f0f0f0;
}
.add-menu-item:last-of-type {
	border-bottom: none;
}
.add-menu-text {
	font-size: 32rpx;
	color: #333;
}
.add-menu-cancel {
	background: #fff;
	margin-top: 16rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	height: 110rpx;
	font-size: 32rpx;
	color: #333;
}

</style>