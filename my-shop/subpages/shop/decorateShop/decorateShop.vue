<template>
	<view class="page-container">
		<!-- 自定义导航栏：标题随模板（默认风格页） -->
		<view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view
				class="navbar-content"
				:style="{
					height: navbarNavbarHeight + 'px',
					padding: `${navbarPaddingY}px ${navbarPaddingX}px`,
				}"
			>
				<view class="navbar-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<view class="navbar-title">{{ pageTitle }}</view>
				<view class="navbar-right-placeholder"></view>
			</view>
		</view>

		<scroll-view scroll-y class="main-content">
			<!-- 顶部五个快捷入口 -->
			<view class="quick-actions">
				<view class="qa-item" @click="onSplashPoster">
					<view class="qa-icon-wrap">
						<u-icon name="photo" color="#42b966" size="40"></u-icon>
					</view>
					<text class="qa-label">开屏海报</text>
				</view>
				<view class="qa-item" @click="onDetailDecorate">
					<view class="qa-icon-wrap">
						<u-icon name="order" color="#42b966" size="40"></u-icon>
					</view>
					<text class="qa-label">详情装修</text>
				</view>
				<view class="qa-item" @click="onHidePopularity">
					<view class="qa-icon-wrap">
						<u-icon name="eye-off" color="#42b966" size="40"></u-icon>
					</view>
					<text class="qa-label">隐藏人气</text>
				</view>
				<view class="qa-item" @click="onOneClickSkin">
					<view class="qa-icon-wrap">
						<u-icon name="star" color="#42b966" size="40"></u-icon>
					</view>
					<text class="qa-label">一键换肤</text>
				</view>
				<view class="qa-item" @click="onMoreTools">
					<view class="qa-icon-wrap">
						<u-icon name="more-dot-fill" color="#42b966" size="40"></u-icon>
					</view>
					<text class="qa-label">更多</text>
				</view>
			</view>

			<!-- 模块：店铺招牌 -->
			<view class="module-card" @click="openSignboardEditor">
				<view class="module-thumb">
					<image
						v-if="formData.signboard"
						:src="formData.signboard"
						mode="aspectFill"
						class="module-thumb-img"
					/>
					<view v-else class="module-thumb-mock module-thumb-mock--banner"></view>
				</view>
				<view class="module-body">
					<text class="module-name">店铺招牌</text>
					<text class="module-desc">{{ signboardStyleLabel }}</text>
				</view>
				<view class="module-edit" @click.stop="openSignboardEditor">
					<u-icon name="edit-pen" color="#888" size="36"></u-icon>
				</view>
			</view>

			<block v-for="(mod, modIdx) in moduleEditList" :key="modIdx">
				<view class="module-card module-card--no-click">
					<view class="module-thumb" @click="mod.editable ? onEditModule(mod) : undefined">
						<view class="module-thumb-mock" :class="mod.thumbClass">
							<view v-if="mod.thumbInner === 'lines'" v-for="i in (mod.thumbLines || 0)" :key="i" class="mock-line"></view>
							<view v-if="mod.thumbInner === 'nav'" v-for="i in (mod.thumbDotCount || 0)" :key="i" class="mock-nav-dot"></view>
							<view v-if="mod.thumbInner === 'showcase'" v-for="i in (mod.thumbColCount || 0)" :key="i" class="mock-showcase-col"></view>
						</view>
					</view>
					<view class="module-body" @click="onEditModule(mod)">
						<text class="module-name module-name--clip">{{ mod.name }}</text>
						<text class="module-desc">{{ mod.desc }}</text>
					</view>
					<view class="module-actions-row">
						<view class="ma-btn" @click.stop="onEditModule(mod)">
							<u-icon name="edit-pen" color="#666" size="34"></u-icon>
						</view>
						<view
							class="ma-btn"
							:class="{ 'ma-btn--muted': homeModuleMoveUpDisabled(modIdx) }"
							@click.stop="moveHomeModule(modIdx, 'up')"
						>
							<u-icon
								name="arrow-up"
								:color="homeModuleMoveUpDisabled(modIdx) ? '#bfc6c3' : '#666'"
								size="34"
							></u-icon>
						</view>
						<view
							class="ma-btn"
							:class="{ 'ma-btn--muted': homeModuleMoveDownDisabled(modIdx) }"
							@click.stop="moveHomeModule(modIdx, 'down')"
						>
							<u-icon
								name="arrow-down"
								:color="homeModuleMoveDownDisabled(modIdx) ? '#bfc6c3' : '#666'"
								size="34"
							></u-icon>
						</view>
						<view class="ma-btn" @click.stop="onDeleteModule(mod, modIdx)">
							<u-icon name="trash" color="#666" size="34"></u-icon>
						</view>
					</view>
				</view>
			</block>

			<view v-if="templateId !== 'meituan'" class="add-module-btn" @click="onAddModule">
				<u-icon name="plus" color="#42b966" size="36"></u-icon>
				<text class="add-module-text">添加新模块</text>
			</view>

			<!-- 模块：全部商品 -->
			<view class="module-card" @click="onAllProductsModule">
				<view class="module-thumb">
					<view class="module-thumb-mock module-thumb-mock--grid4">
						<view v-for="i in 4" :key="i" class="mock-gcell"></view>
					</view>
				</view>
				<view class="module-body">
					<text class="module-name">全部商品</text>
					<text class="module-desc">{{ productDisplayLabel }}</text>
				</view>
				<view v-if="templateId !== 'meituan'" class="module-actions-row module-actions-row--tight">
					<view class="ma-btn" @click.stop="onAllProductsModule">
						<u-icon name="edit-pen" color="#666" size="34"></u-icon>
					</view>
					<view class="ma-btn" @click.stop="onDeleteAllProductsMock">
						<u-icon name="trash" color="#666" size="34"></u-icon>
					</view>
				</view>
			</view>

			<view class="content-bottom-space"></view>
		</scroll-view>

		<!-- 底部：重置 / 换风格 / 预览 + 保存 -->
		<view class="bottom-bar">
			<view class="bottom-bar-inner">
				<view class="bottom-mini" @click="resetDecoration">
					<u-icon name="reload" color="#666" size="36"></u-icon>
					<text>重置</text>
				</view>
				<view class="bottom-mini" @click="changeStyle">
					<u-icon name="grid" color="#666" size="36"></u-icon>
					<text>换风格</text>
				</view>
				<view class="bottom-mini" @click="previewStyle">
					<u-icon name="eye" color="#666" size="36"></u-icon>
					<text>预览</text>
				</view>
				<view class="save-btn" @click="saveDecoration">
					<text>保存</text>
				</view>
			</view>
			<view class="safe-area"></view>
		</view>
	</view>
</template>

<script>
import {
	hasCapsule,
	capsuleWidth,
	capsuleHeight,
	navbarPaddingY,
	navbarPaddingX,
	statusBarHeight,
	navbarNavbarHeight,
	navbarCenterWidth,
} from '@/utils/navbar';
import {
	uploadUrl
} from '@/utils/BaseUrl';
import { getCurrentUserId } from '@/utils/contact.js';
import { MODULE_TYPES, MODULE_EDIT_CONFIG, MODULE_EDIT_DEFAULT, SIGNBOARD_STYLE_LIST, DISPLAY_MODE_LIST, ANNOUNCEMENT_MODE_LIST, GOODS_DISPLAY_STYLE_LIST } from './decorateShopConfig.js';
import { DEFAULT_TEMPLATE } from './decorateTemplate.js';


const DECORATE_PREVIEW_KEY = '__shop_decorate_preview__';
const SHOP_DECORATION_SAVED_FLAG = '__shop_decoration_just_saved__';
const SHOP_LAST_SAVED_SIGNBOARD_KEY = '__shop_last_saved_signboard__';
const TEMPLATE_CONFIG_KEY = 'shop_template_configs_v1';
/** 公告编辑页完成时写入，装修页 onShow 读取；避免微信端 emit 与 navigateBack 竞态导致父页未收到数据 */
const ANNOUNCEMENT_EDITOR_RESULT_KEY = '__shop_announcement_editor_result__';
const NAV_EDITOR_RESULT_KEY = '__shop_nav_editor_result__';
const CAROUSEL_EDITOR_RESULT_KEY = '__shop_carousel_editor_result__';
const SHOWCASE_EDITOR_RESULT_KEY = '__shop_showcase_editor_result__';
const SIGNBOARD_EDITOR_RESULT_KEY = '__shop_signboard_editor_result__';


export default {
	data() {
		return {
			hasCapsule,
			capsuleWidth,
			capsuleHeight,
			navbarPaddingY,
			navbarPaddingX,
			statusBarHeight,
			navbarNavbarHeight,
			navbarCenterWidth,
			/** 与 shopEntry 模板 id 一致：default | brand | taobao | meituan */
			templateId: 'default',
			signboardStyle: 'default',
			userId: uni.getStorageSync('id'),
			shopInfo: null,
			signboardFilePath: '',
			signboardDocId: null,
			bannerDirty: false,
			themeBase: 'default',
			// 表单数据
			formData: {
				signboard: '', // 招牌图片
			},

			/** SignboardEditor 返回的完整数据 */
			signboardEditorData: {
			},

			/** 开屏海报配置（splashPosterEditor 返回） */
			splashPosterConfig: null,

			/** 一键换肤配置（skinEditor 返回）：{ autoSwitch: Boolean, templateKey: String } */
			skinConfig: null,

			// 公告数据
			announcementData: {
				type: 'multi', // single 单行, multi 多行
				content: '',
				color: '#333333'
			},
			productConfig: {
				displayMode: '',
				showMoreTitle: false,
				sortType: 'updated',
			},
			/** 品牌/淘宝导航：仅本地模板配置，随 shop_template_configs_v1 按模板保存 */
			navConfig: {
				colsPerRow: 4,
				moduleTitle: '',
				items: [],
			},
			/** 品牌店轮播模块（本地模板配置） */
			carouselConfig: {
				layoutStyle: 'large',
				moduleTitle: '',
				visibility: 'public_all_fans',
				items: [],
			},
			/** 淘宝风格：商品橱窗（单列/双列/三列） */
			showcaseConfig: {
				columnStyle: 'triple',
				moduleTitle: '',
				visibility: 'public_all_fans',
				fillSummary: '',
				sortType: 'by_selection',
			},
			
			/** 中间可排序模块 id 列表；null 表示用模板默认顺序 */
			homeModuleOrder: null,
			/** 模块编辑列表（数据驱动，由 buildModuleEditList() 构建） */
			moduleEditList: [],
			// 预设颜色
			presetColors: ['#333333', '#666666', '#999999', '#45A3FD', '#FF5722', '#4CAF50'],
		};
	},
	computed: {
		pageTitle() {
			const m = {
				default: '默认风格',
				brand: '品牌风格',
				taobao: '淘宝风格',
				meituan: '美团风格',
			};
			return m[this.templateId] || '店铺装修';
		},
		signboardStyleLabel() {
			const styleId = this.signboardEditorData?.style;
			const item = SIGNBOARD_STYLE_LIST.find(s => s.id === styleId);
			return item ? item.name : '默认';
		},
		productDisplayLabel() {
			if (this.productConfig && this.productConfig.displayMode) {
				const displayMode = this.productConfig.displayMode;
				const style = GOODS_DISPLAY_STYLE_LIST.find(m => m.id === displayMode);
				if (style) return style.name;
				const mode = DISPLAY_MODE_LIST.find(m => m.id === displayMode);
				return mode ? mode.name : '商城';
			}
			return this.templateId === 'meituan' ? '标签式' : '列表式';
		},
		/** 装修页中间模块渲染顺序（招牌、全部商品固定，不参与） */
		decorateMiddleModuleList() {
			return this.normalizeHomeModuleOrder(this.homeModuleOrder, this.templateId);
		},
	},
	onShow() {
		// editShopInfo 上传背景图后返回：以后端数据为准同步背景图字段。
		// 标记仅作触发信号（可能残留：进程被杀时未来得及删除），即使残留也只会
		// 多一次静默请求，不会用过期数据覆盖后端最新值（多设备安全）。
		const bgUpdated = uni.getStorageSync('__shop_bg_updated__');
		if (!bgUpdated) return;
		uni.removeStorageSync('__shop_bg_updated__');
		this.$get(`/shop/decorate/${this.userId}`, {}, { showLoading: false }).then(res => {
			if (!(res && res.code === 200 && res.data && res.data.signBoard)) return;
			const sb = JSON.parse(res.data.signBoard);
			if (this.signboardEditorData && sb.bgFilePath) {
				this.signboardEditorData.bgDocId = sb.bgDocId || null;
				this.signboardEditorData.bgFilePath = sb.bgFilePath;
			}
		}).catch(() => {});
	},
	onLoad(options) {

		const decoratePromise = this.$get(`/shop/decorate/${this.userId}`, {}, { showLoading: false }).then(res => {

			// TODO: 处理店铺装修配置回调
			console.log('获取店铺装修配置成功', res)

			if (res.code === 200) {

				// TODO: 处理店铺装修配置回调
				if (res.data) {

					// signboardEditorData
					if (res.data.signBoard && res.data.signBoard.length > 0) {
						this.signboardEditorData = JSON.parse(res.data.signBoard);
					}

					// productConfig
					if (res.data.allProduct && res.data.allProduct.length > 0) {
						const productConfig = JSON.parse(res.data.allProduct);
						delete productConfig.displayMode;
						this.productConfig = {
								...this.productConfig,
								...productConfig,
						}
					}

					// moduleList
					if (res.data.moduleList && res.data.moduleList.length > 0) {
						this.buildModuleEditList(JSON.parse(res.data.moduleList));
					}

					// splashPoster 开屏海报
					if (res.data.splashPoster && res.data.splashPoster.length > 0) {
						try {
							this.splashPosterConfig = JSON.parse(res.data.splashPoster);
						} catch (e) {
							console.warn('[decorateShop] 解析开屏海报配置失败', e);
						}
					}

					// skinConfig 一键换肤
					if (res.data.skinConfig && res.data.skinConfig.length > 0) {
						try {
							this.skinConfig = JSON.parse(res.data.skinConfig);
						} catch (e) {
							console.warn('[decorateShop] 解析换肤配置失败', e);
						}
					}

				// 无信息 从模板初始化
				} else {
					const defaultTemplate = DEFAULT_TEMPLATE()
					this.signboardEditorData = defaultTemplate.signboardEditor
				}
			}

		}).catch(err => {
			console.error('获取店铺装修配置失败', err);
		});

		// 读取 shop.theme（和 user.vue 中 /shop/{link} 同结构），回填 productConfig.displayMode
		const shopHomePromise = this.$get('/shop', { shopId: 'mine' }, { showLoading: false })
			.then(res => {
				if (res && res.code === 200 && res.data) {
					if (res.data.theme) {
						this.productConfig.displayMode = res.data.theme
					}
				}
			})
			.catch(err => {
				console.warn('获取店铺主题失败，沿用已保存 displayMode：', err);
			});

		Promise.all([decoratePromise, shopHomePromise]).finally(() => {
			// 如后续有首屏初始化逻辑，可放在这里
		});
	},
	methods: {
		/** 构建模块编辑列表（按类型从 MODULE_EDIT_CONFIG 加载配置） */
		buildModuleEditList(list) {

			if (!list || list.length === 0) {
				this.moduleEditList = [];
				return 	
			}
			this.moduleEditList = list.map(

				item => {
					const moduleType = MODULE_TYPES.find(m => m.type === item.moduleType);
					let name = moduleType ? moduleType.name : item.moduleType;
					let styleLabel = '';

					switch (item.moduleType) {
						case 'announcement': {

							// init
							if (!item.mode || item.mode === '') {
								item.mode = 'single'
							}
							if (!item.privacyType || item.privacyType === '') {
								item.privacyType = 'public'
							}
							if (!item.content || item.content === '') {
								item.content = ''
							}


							// display
							if (item.content.length > 0) {
								name = item.content
							} else {
								name = moduleType ? moduleType.name : item.moduleType
							}

							const mode = ANNOUNCEMENT_MODE_LIST.find(m => m.id === item.mode);
							styleLabel = mode ? mode.name : '';
							break;
						}
						case 'showcase': {
							if (!item.columnStyle || item.columnStyle === '') {
								item.columnStyle = 'triple'
							}
							if (!item.privacyType || item.privacyType === '') {
								item.privacyType = 'public'
							}
							if (!item.sortType || item.sortType === '') {
								item.sortType = 'by_selection'
							}

							if (item.moduleTitle && item.moduleTitle.length > 0) {
								name = item.moduleTitle
							} else {
								name = moduleType ? moduleType.name : item.moduleType
							}

							const cs = item.columnStyle;
							const dm = { single: '单列', double: '双列', triple: '三列', slide: '滑动' };
							styleLabel = dm[cs] || '三列';
							break;
						}
						case 'poster': {
							if (!item.style || item.style === '') {
								item.style = 'single'
							}
							if (!item.privacyType || item.privacyType === '') {
								item.privacyType = 'public'
							}

							if (item.moduleTitle && item.moduleTitle.length > 0) {
								name = item.moduleTitle
							} else {
								name = moduleType ? moduleType.name : item.moduleType
							}

							const ps = item.style;
							const pm = { single: '单列', double: '双列', multi: '三列', slide: '多图滑动', combo1: '三图组合1', combo2: '三图组合2', combo3: '三图组合3' };
							styleLabel = pm[ps] || '单列';
							break;
						}
						case 'carousel': {
							if (!item.layoutStyle || item.layoutStyle === '') {
								item.layoutStyle = 'small'
							}
							if (!item.privacyType || item.privacyType === '') {
								item.privacyType = 'public'
							}
							if (!item.items || !Array.isArray(item.items)) {
								item.items = []
							}

							if (item.moduleTitle && item.moduleTitle.length > 0) {
								name = item.moduleTitle
							} else {
								name = moduleType ? moduleType.name : item.moduleType
							}

							const ls = item.layoutStyle;
							const lm = { small: '小图', medium: '中图', large: '大图' };
							styleLabel = lm[ls] || '小图';
							break;
						}
						case 'nav': {
							if (!item.style || item.style === '') {
								item.style = 'row4'
							}
							if (!item.privacyType || item.privacyType === '') {
								item.privacyType = 'public'
							}
							if (!item.productItems || !Array.isArray(item.productItems)) {
								item.productItems = []
							}

							if (item.moduleTitle && item.moduleTitle.length > 0) {
								name = item.moduleTitle
							} else {
								name = moduleType ? moduleType.name : item.moduleType
							}

							const ns = item.style;
							const nm = { row4: '每行4个', row5: '每行5个' };
							styleLabel = nm[ns] || '每行4个';
							break;
						}
						case 'video': {
							if (!item.style || item.style === '') {
								item.style = 'default'
							}
							if (!item.privacyType || item.privacyType === '') {
								item.privacyType = 'public'
							}

							if (item.moduleTitle && item.moduleTitle.length > 0) {
								name = item.moduleTitle
							} else {
								name = moduleType ? moduleType.name : item.moduleType
							}

							styleLabel = '模板';
							break;
						}
					}
					return {
						...item,
						// 第一行固定：模块类型：样式标签 styleLabel；第二行：按类型显示自定义标题
						name: (moduleType ? moduleType.name : item.moduleType) + '：' + styleLabel,
						desc: item.moduleTitle || item.content || '',
					}
				}
			);
		},
		/** 保存后不用 navigateBack：栈底店铺页实例未销毁会残留旧布局；reLaunch 新开店铺页与进相册再回一致 */
		reopenOwnShopPageAfterSave() {
			try {
				const uid =
					this.userId ||
					uni.getStorageSync('id') ||
					getCurrentUserId();
				if (!uid) {
					uni.navigateBack();
					return;
				}
				const u = encodeURIComponent(String(uid));
				uni.reLaunch({
					url: `/subpages/user/user?userId=${u}&fromDecorateSave=1`,
					fail: () => {
						try {
							uni.setStorageSync(SHOP_DECORATION_SAVED_FLAG, Date.now());
						} catch (e) { /* ignore */ }
						uni.navigateBack();
					},
				});
			} catch (e) {
				uni.navigateBack();
			}
		},
		getDefaultNavConfigForTemplate() {
			const t = this.templateId || 'default';
			if (t === 'taobao') {
				return {
					colsPerRow: 5,
					moduleTitle: '',
					items: [],
					taobaoNavStyle: 'row5',
				};
			}
			return {
				colsPerRow: 4,
				moduleTitle: '',
				items: [],
			};
		},
		normalizeNavConfigFromPayload(nc) {
			if (!nc || typeof nc !== 'object') return this.getDefaultNavConfigForTemplate();
			const tid = this.templateId || 'default';
			const items = Array.isArray(nc.items)
				? nc.items.map((x, i) => ({
						id: x.id != null ? x.id : 'n' + i,
						name: typeof x.name === 'string' ? x.name : '',
						icon: typeof x.icon === 'string' ? x.icon : '',
						linkType: typeof x.linkType === 'string' ? x.linkType : '',
						linkId: typeof x.linkId === 'string' ? x.linkId : '',
						linkLabel: typeof x.linkLabel === 'string' ? x.linkLabel : '',
				  }))
				: [];
			const out = {
				colsPerRow: nc.colsPerRow ? Number(nc.colsPerRow) : tid === 'taobao' ? 5 : 4,
				moduleTitle: typeof nc.moduleTitle === 'string' ? nc.moduleTitle : '',
				items,
			};
			if (tid === 'taobao') {
				const s = nc.taobaoNavStyle;
				if (s === 'two_rows_ten') {
					out.taobaoNavStyle = 'two_rows_ten';
					out.colsPerRow = 5;
				} else if (s === 'row4') {
					out.taobaoNavStyle = 'row4';
					out.colsPerRow = 4;
				} else if (s === 'row5') {
					out.taobaoNavStyle = 'row5';
					out.colsPerRow = 5;
				} else if (s === 'single_row') {
					const c = out.colsPerRow === 4 ? 4 : 5;
					out.colsPerRow = c;
					out.taobaoNavStyle = c === 4 ? 'row4' : 'row5';
				} else {
					const c = out.colsPerRow === 4 ? 4 : 5;
					out.colsPerRow = c;
					out.taobaoNavStyle = c === 4 ? 'row4' : 'row5';
				}
			}
			return out;
		},
		getDefaultShowcaseConfig() {
			return {
				columnStyle: 'triple',
				moduleTitle: '',
				visibility: 'public_all_fans',
				fillSummary: '',
				sortType: 'by_selection',
			};
		},
		getDefaultTemplateState(templateId) {
			const currentTemplate = templateId || this.templateId || 'default';
			const presetSignboard = {
				default: 'default',
				brand: 'fullscreen',
				taobao: 'minimal',
				meituan: 'minimal',
			};
			return {
				signboardStyle: presetSignboard[currentTemplate] || 'default',
				formData: {
					signboard: '',
				},
				signboardFilePath: '',
				signboardDocId: null,
				bannerDirty: false,
				announcementData: {
					type: currentTemplate === 'default' ? 'multi' : 'single',
					content: '',
					color: '#333333',
				},
				productConfig: {
					displayMode: currentTemplate === 'meituan' ? '标签式' : '列表式',
					showMoreTitle: false,
					sortType: 'updated',
				},
				navConfig:
					currentTemplate === 'taobao'
						? {
								colsPerRow: 5,
								moduleTitle: '',
								items: [],
								taobaoNavStyle: 'row5',
						  }
						: {
								colsPerRow: 4,
								moduleTitle: '',
								items: [],
						  },
				carouselConfig: {
					layoutStyle: 'large',
					moduleTitle: '',
					visibility: 'public_all_fans',
					items: [],
				},
				showcaseConfig: this.getDefaultShowcaseConfig(),
				homeModuleOrder: this.defaultHomeModuleOrder(currentTemplate),
			};
		},
		getCurrentTemplateStateSnapshot() {
			return {
				signboardStyle: this.signboardStyle || 'default',
				formData: {
					signboard: this.formData && this.formData.signboard ? this.formData.signboard : '',
				},
				signboardFilePath: this.signboardFilePath || '',
				signboardDocId: this.signboardDocId || null,
				bannerDirty: !!this.bannerDirty,
				announcementData: {
					type: this.announcementData && this.announcementData.type ? this.announcementData.type : 'multi',
					content: this.announcementData && typeof this.announcementData.content === 'string' ? this.announcementData.content : '',
					color: this.announcementData && this.announcementData.color ? this.announcementData.color : '#333333',
				},
				productConfig: {
					displayMode: this.productConfig && this.productConfig.displayMode ? this.productConfig.displayMode : '',
					showMoreTitle: !!(this.productConfig && this.productConfig.showMoreTitle),
					sortType: this.productConfig && this.productConfig.sortType ? this.productConfig.sortType : 'updated',
				},
				navConfig: (() => {
					const tid = this.templateId || 'default';
					const items = Array.isArray(this.navConfig && this.navConfig.items)
						? this.navConfig.items.map((x, i) => ({
								id: x.id != null ? x.id : 'n' + i,
								name: typeof x.name === 'string' ? x.name : '',
								icon: typeof x.icon === 'string' ? x.icon : '',
								linkType: typeof x.linkType === 'string' ? x.linkType : '',
								linkId: typeof x.linkId === 'string' ? x.linkId : '',
								linkLabel: typeof x.linkLabel === 'string' ? x.linkLabel : '',
						  }))
						: [];
					const o = {
						colsPerRow: this.navConfig && this.navConfig.colsPerRow ? Number(this.navConfig.colsPerRow) : 4,
						moduleTitle: this.navConfig && typeof this.navConfig.moduleTitle === 'string' ? this.navConfig.moduleTitle : '',
						items,
					};
					if (tid === 'taobao') {
						const s = this.navConfig && this.navConfig.taobaoNavStyle;
						if (s === 'two_rows_ten' || s === 'row4' || s === 'row5') {
							o.taobaoNavStyle = s;
						} else if (s === 'single_row') {
							o.taobaoNavStyle = o.colsPerRow === 4 ? 'row4' : 'row5';
						} else {
							o.taobaoNavStyle = o.colsPerRow === 4 ? 'row4' : 'row5';
						}
						if (o.taobaoNavStyle === 'two_rows_ten') o.colsPerRow = 5;
						if (o.taobaoNavStyle === 'row4') o.colsPerRow = 4;
						if (o.taobaoNavStyle === 'row5') o.colsPerRow = 5;
					}
					return o;
				})(),
				carouselConfig: (() => {
					const cc = this.carouselConfig;
					const items = Array.isArray(cc && cc.items)
						? cc.items.map((x, i) => ({
								id: x.id != null ? x.id : 'car' + i,
								image: typeof x.image === 'string' ? x.image : '',
								linkLabel: typeof x.linkLabel === 'string' ? x.linkLabel : '',
						  }))
						: [];
					const ls = cc && cc.layoutStyle;
					return {
						layoutStyle: ls === 'small' || ls === 'medium' || ls === 'large' ? ls : 'large',
						moduleTitle: cc && typeof cc.moduleTitle === 'string' ? cc.moduleTitle : '',
						visibility:
							cc && typeof cc.visibility === 'string' && cc.visibility
								? cc.visibility
								: 'public_all_fans',
						items,
					};
				})(),
				showcaseConfig: (() => {
					const sc = this.showcaseConfig;
					const cs =
						sc && (sc.columnStyle === 'single' || sc.columnStyle === 'double' || sc.columnStyle === 'triple')
							? sc.columnStyle
							: 'triple';
					return {
						columnStyle: cs,
						moduleTitle: sc && typeof sc.moduleTitle === 'string' ? sc.moduleTitle : '',
						visibility:
							sc && typeof sc.visibility === 'string' && sc.visibility
								? sc.visibility
								: 'public_all_fans',
						fillSummary:
							sc && typeof sc.fillSummary === 'string' ? sc.fillSummary : '',
						sortType:
							sc && sc.sortType === 'by_updated' ? 'by_updated' : 'by_selection',
					};
				})(),
				homeModuleOrder: this.normalizeHomeModuleOrder(this.homeModuleOrder, this.templateId),
			};
		},
		getTemplateConfigMap() {
			try {
				const cache = uni.getStorageSync(TEMPLATE_CONFIG_KEY);
				return cache && typeof cache === 'object' ? cache : {};
			} catch (e) {
				return {};
			}
		},
		setTemplateConfigMap(map) {
			try {
				uni.setStorageSync(TEMPLATE_CONFIG_KEY, map || {});
			} catch (e) { /* ignore */ }
		},
		mergeServerShopDescIntoAnnouncementIfNeeded() {
			const serverDesc =
				this.shopInfo && typeof this.shopInfo.shopDesc === 'string'
					? String(this.shopInfo.shopDesc).trim()
					: '';
			if (!serverDesc) return;
			const local = (
				this.announcementData && typeof this.announcementData.content === 'string'
					? this.announcementData.content
					: ''
			).trim();
			if (local) return;
			this.announcementData = {
				...this.announcementData,
				content: serverDesc,
			};
			this.persistCurrentTemplateState();
		},
		persistCurrentTemplateState() {
			const map = this.getTemplateConfigMap();
			const key = this.templateId || 'default';
			map[key] = this.getCurrentTemplateStateSnapshot();
			this.setTemplateConfigMap(map);
		},
		applyTemplatePreset() {
			const preset = {
				default: 'default',
				brand: 'fullscreen',
				taobao: 'minimal',
				meituan: 'minimal',
			};
			this.signboardStyle = preset[this.templateId] || 'default';
			this.themeBase = this.templateId || 'default';
		},
		loadShopTemplateFromStorage() {
			try {
				const key = 'shop_home_template';
				const v = uni.getStorageSync(key);
				if (v && typeof v === 'string') this.templateId = v;
			} catch (e) { /* ignore */ }
		},
		toDisplayUrl(pathOrUrl) {
			if (!pathOrUrl) return '';
			if (/^https?:\/\//i.test(pathOrUrl)) return pathOrUrl;
			return `${uploadUrl}${String(pathOrUrl).replace(/\/uploads\//g, '')}`;
		},
		parseTheme(theme) {
			const raw = (theme || '').trim();
			if (!raw) {
				return {
					base: 'default',
					type: 'multi',
					color: '#333333',
					style: ''
				};
			}
			const parts = raw.split('|');
			const base = parts[0] ? parts[0].trim() : 'default';
			const type = parts[1] && (parts[1] === 'single' || parts[1] === 'multi') ? parts[1] : 'multi';
			const color = parts[2] ? parts[2].trim() : '#333333';
			const style = parts[3] ? parts[3].trim() : '';
			return {
				base: base || 'default',
				type,
				color,
				style
			};
		},
		buildTheme(base, type, color, style) {
			const safeBase = (base || 'default').trim() || 'default';
			const safeType = (type === 'single' || type === 'multi') ? type : 'multi';
			const safeColor = (color || '#333333').trim() || '#333333';
			const safeStyle = (style || '').trim();
			const stylePart = safeStyle ? `|${safeStyle}` : '';
			return `${safeBase}|${safeType}|${safeColor}${stylePart}`.slice(0, 64);
		},
		normalizeThemeBaseForCurrentTemplate(base) {
			// 「默认风格」不应落到 tb_* 商城骨架；强制用 default，避免店铺页把 banner 当轮播再渲染一遍
			const tid = (this.templateId || 'default').trim() || 'default';
			if (tid === 'default') return 'default';
			const b = (base || '').trim();
			return b || tid;
		},
		openShopLanding() {
			uni.navigateTo({
				url: '/subpages/shop/shopLanding/shopLanding',
			});
		},
		goBack() {
			uni.navigateBack();
		},
		onSplashPoster() {
			uni.navigateTo({
				url: '/subpages/shop/decorateShop/splashPosterEditor',
				success: (res) => {
					res.eventChannel.emit('acceptDataFromOpenerPage', this.splashPosterConfig || {});
					res.eventChannel.on('splashPosterEditorDone', (payload = {}) => {
						if (payload && payload.splashPosterConfig) {
							this.splashPosterConfig = payload.splashPosterConfig;
						}
					});
				},
				fail: (err) => {
					console.error('[decorateShop] navigateTo splashPosterEditor', err && err.errMsg);
					uni.showToast({
						title: '开屏海报页未注册或需重新编译',
						icon: 'none',
						duration: 2500,
					});
				},
			});
		},
		onDetailDecorate() {
			uni.showToast({ title: '详情装修开发中', icon: 'none' });
		},
		onHidePopularity() {
			uni.showToast({ title: '隐藏人气开发中', icon: 'none' });
		},
		onOneClickSkin() {
			uni.navigateTo({
				url: '/subpages/shop/decorateShop/skinEditor',
				success: (res) => {
					res.eventChannel.emit('acceptDataFromOpenerPage', this.skinConfig || {});
					res.eventChannel.on('skinEditorDone', (payload = {}) => {
						if (payload && payload.skinConfig) {
							this.skinConfig = payload.skinConfig;
						}
					});
				},
				fail: (err) => {
					console.error('[decorateShop] navigateTo skinEditor', err && err.errMsg);
					uni.showToast({
						title: '换肤页未注册或需重新编译',
						icon: 'none',
						duration: 2500,
					});
				},
			});
		},
		onMoreTools() {
			uni.showToast({ title: '更多功能开发中', icon: 'none' });
		},
		onAddModule() {
			const currentModuleTypes = this.moduleEditList
				.map(item => item && item.moduleType)
				.filter(Boolean);
			const currentModules = JSON.stringify(currentModuleTypes);
			uni.navigateTo({
				url: '/subpages/shop/decorateShop/addModule?modules=' + encodeURIComponent(currentModules),
				success: (res) => {
					res.eventChannel.on('moduleSelected', (data) => {
						console.log('[decorateShop] moduleSelected', data);
						if (data && data.type) {
							// 店铺招牌只能添加一个，其它模块可添加多次
							const hasSignboard = this.moduleEditList.some(
								item => item && item.moduleType === 'signboard'
							);
							if (data.type === 'signboard' && hasSignboard) return;
							this.moduleEditList.push({
								moduleType: data.type
							});
							this.buildModuleEditList(this.moduleEditList);
						}
					});
				},
			});
		},
		onNavModule(mod) {
			uni.navigateTo({
				url: '/subpages/shop/decorateShop/navEditor',
				success: (res) => {
					res.eventChannel.emit('acceptDataFromOpenerPage', mod);

					res.eventChannel.on('navEditorDone', (payload = {}) => {
						if (payload && payload.navConfig) {
							const nc = payload.navConfig;
							mod.style = nc.style || 'row4';
							mod.moduleTitle = nc.moduleTitle || '';
							mod.privacyType = nc.privacyType || 'public';
							mod.productItems = nc.productItems || [];
							this.buildModuleEditList(this.moduleEditList);
						}
					});
				},
				fail: (err) => {
					console.error('[decorateShop] navigateTo navEditor', err && err.errMsg);
					uni.showToast({
						title: '导航页未注册或需重新编译',
						icon: 'none',
						duration: 2500,
					});
				},
			});
		},
		defaultHomeModuleOrder(templateId) {
			const t = templateId || 'default';
			if (t === 'brand') return ['announcement', 'nav', 'carousel'];
			if (t === 'taobao') return ['announcement', 'nav', 'showcase'];
			return ['announcement'];
		},
		normalizeHomeModuleOrder(order, templateId) {
			const def = this.defaultHomeModuleOrder(templateId);
			const allow = {};
			for (let i = 0; i < def.length; i++) allow[def[i]] = true;
			const src = Array.isArray(order) && order.length ? order : def;
			const filtered = src.filter((x) => allow[x]);
			const seen = {};
			const out = [];
			for (let i = 0; i < filtered.length; i++) {
				const x = filtered[i];
				if (!seen[x]) {
					seen[x] = true;
					out.push(x);
				}
			}
			for (let i = 0; i < def.length; i++) {
				const x = def[i];
				if (!seen[x]) out.push(x);
			}
			return out;
		},
		homeModuleMoveUpDisabled(index) {
			return index <= 0;
		},
		homeModuleMoveDownDisabled(index) {
			const list = this.moduleEditList;
			return index < 0 || index >= list.length - 1;
		},
		moveHomeModule(index, dir) {
			if (dir === 'up' && this.homeModuleMoveUpDisabled(index)) return;
			if (dir === 'down' && this.homeModuleMoveDownDisabled(index)) return;
			
			const list = this.moduleEditList.slice();
			const j = dir === 'up' ? index - 1 : index + 1;
			if (j < 0 || j >= list.length) return;
			
			const temp = list[index];
			list[index] = list[j];
			list[j] = temp;
			
			this.moduleEditList = list;
			this.saveModuleListToServer();
		},
		/** 根据模块类型分发编辑操作 */
		onEditModule(mod) {
			const moduleType = mod.moduleType
			const handlers = {
				announcement: 'editAnnouncement',
				nav: 'onNavModule',
				carousel: 'onCarouselModule',
				showcase: 'onShowcaseModule',
				poster: 'onPosterModule',
				video: 'onVideoModule',
			};

			console.log('onEditModule moduleType', moduleType);
			const handler = handlers[moduleType];
			if (handler && typeof this[handler] === 'function') {
				this[handler](mod);
			}
		},
		/** 根据模块类型分发删除操作 */
		onDeleteModule(mod, index) {
			const moduleType = mod.moduleType;
			
			uni.showModal({
				title: '确认删除',
				content: `确定要删除「${mod.name}」模块吗？`,
				success: (res) => {
					if (res.confirm) {
						const list = this.moduleEditList.slice();
						list.splice(index, 1);
						this.moduleEditList = list;
						this.saveModuleListToServer();
						uni.showToast({ title: '删除成功', icon: 'success' });
					}
				}
			});
		},
		deleteNavModule() {
			uni.showToast({ title: '导航模块不可删除', icon: 'none' });
		},
		async saveModuleListToServer() {
			try {
				const payload = {
					shopId: this.userId,
					signBoard: JSON.stringify(this.signboardEditorData),
					allProduct: JSON.stringify(this.productConfig),
					moduleList: JSON.stringify(this.moduleEditList),
					splashPoster: JSON.stringify(this.splashPosterConfig || {}),
					skinConfig: JSON.stringify(this.skinConfig || {}),
				};
				await this.$post('/shop/decorate', payload, {
					showLoading: false
				});
			} catch (err) {
				console.error('保存模块列表失败', err);
				uni.showToast({ title: '保存失败', icon: 'none' });
			}
		},
		onCarouselModule(mod) {
			uni.navigateTo({
				url: '/subpages/shop/decorateShop/carouselEditor',
				success: (res) => {
					res.eventChannel.emit('acceptDataFromOpenerPage', mod);

					res.eventChannel.on('carouselEditorDone', (payload = {}) => {
						if (payload && payload.carouselConfig) {
							const cc = payload.carouselConfig;
							mod.layoutStyle = cc.layoutStyle || 'large';
							mod.moduleTitle = cc.moduleTitle || '';
							mod.privacyType = cc.privacyType || 'public';
							mod.productItems = cc.productItems || [];
							this.buildModuleEditList(this.moduleEditList);
						}
					});
				},
				fail: (err) => {
					console.error('[decorateShop] navigateTo carouselEditor', err && err.errMsg);
					uni.showToast({
						title: '轮播图页未注册或需重新编译',
						icon: 'none',
						duration: 2500,
					});
				},
			});
		},
		buildPreviewBannerList() {
			const snap = this.getCurrentTemplateStateSnapshot();
			const cc = snap.carouselConfig;
			const fromCarousel =
				cc && Array.isArray(cc.items)
					? cc.items.map((x) => (x && x.image ? String(x.image) : '')).filter(Boolean)
					: [];
			// 预览页头部背景（shopHome.banner[0]）优先展示「店铺招牌」；
			// 轮播模块用 carouselConfig 渲染，避免招牌被轮播第一张“覆盖”导致两处都显示同一张图。
			if (this.formData.signboard) return [this.formData.signboard];
			return fromCarousel;
		},
		deleteCarouselModule() {
			uni.showToast({ title: '轮播图模块不可删除', icon: 'none' });
		},
		onShowcaseModule(mod) {
			uni.navigateTo({
				url: '/subpages/shop/decorateShop/showcaseEditor',
				success: (res) => {

					// 向页面传递参数数据
					res.eventChannel.emit('acceptDataFromOpenerPage', mod);

					// 接收页面返回数据
					res.eventChannel.on('showcaseEditorDone', (payload = {}) => {
						if (payload && payload.showcaseConfig) {
							const sc = payload.showcaseConfig;
							mod.columnStyle = sc.columnStyle || 'triple';
							mod.moduleTitle = sc.moduleTitle || '';
							mod.privacyType = sc.privacyType || 'public';
							mod.productItems = sc.productItems || [];
							this.buildModuleEditList(this.moduleEditList);
						}
					});
				},
				fail: (err) => {
					console.error('[decorateShop] navigateTo showcaseEditor', err && err.errMsg);
					uni.showToast({
						title: '商品橱窗页未注册或需重新编译',
						icon: 'none',
						duration: 2500,
					});
				},
			});
		},
		deleteShowcaseModule() {
			uni.showToast({ title: '商品橱窗模块不可删除', icon: 'none' });
		},
		onPosterModule(mod) {
			uni.navigateTo({
				url: '/subpages/shop/decorateShop/posterEditor',
				success: (res) => {
					res.eventChannel.emit('acceptDataFromOpenerPage', mod);

					res.eventChannel.on('posterEditorDone', (payload = {}) => {
						if (payload && payload.posterConfig) {
							const pc = payload.posterConfig;
							mod.style = pc.style || 'single';
							mod.moduleTitle = pc.moduleTitle || '';
							mod.privacyType = pc.privacyType || 'public';
							mod.productItems = pc.productItems || [];
							this.buildModuleEditList(this.moduleEditList);
						}
					});
				},
				fail: (err) => {
					console.error('[decorateShop] navigateTo posterEditor', err && err.errMsg);
					uni.showToast({
						title: '海报页未注册或需重新编译',
						icon: 'none',
						duration: 2500,
					});
				},
			});
		},
		deletePosterModule() {
			uni.showToast({ title: '海报模块不可删除', icon: 'none' });
		},
		onVideoModule(mod) {
			uni.navigateTo({
				url: '/subpages/shop/decorateShop/videoEditor',
				success: (res) => {
					res.eventChannel.emit('acceptDataFromOpenerPage', mod);

					res.eventChannel.on('videoEditorDone', (payload = {}) => {
						if (payload && payload.videoConfig) {
							const vc = payload.videoConfig;
							mod.style = vc.style || 'default';
							mod.moduleTitle = vc.moduleTitle || '';
							mod.privacyType = vc.privacyType || 'public';
							mod.visibility = vc.visibility || '';
							mod.videoUrl = vc.videoUrl || '';
							mod.videoName = vc.videoName || '';
							mod.videoSize = vc.videoSize || 0;
							this.buildModuleEditList(this.moduleEditList);
						}
					});
				},
				fail: (err) => {
					console.error('[decorateShop] navigateTo videoEditor', err && err.errMsg);
					uni.showToast({
						title: '视频页未注册或需重新编译',
						icon: 'none',
						duration: 2500,
					});
				},
			});
		},
		deleteVideoModule() {
			uni.showToast({ title: '视频模块不可删除', icon: 'none' });
		},
		changeStyle() {
			uni.redirectTo({
				url: '/subpages/account/shopEntry',
				fail: () => uni.navigateBack(),
			});
		},
		deleteAnnouncement() {
			uni.showModal({
				title: '提示',
				content: '确定清空公告内容？',
				success: (res) => {
					if (res.confirm) {
						this.announcementData = {
							...this.announcementData,
							content: '',
						};
						this.persistCurrentTemplateState();
						uni.showToast({ title: '已清空', icon: 'none' });
					}
				},
			});
		},
		onAllProductsModule() {
			uni.navigateTo({
				url: `/subpages/shop/decorateShop/productEditor?mode=${encodeURIComponent(this.productConfig.displayMode)}&showMoreTitle=${this.productConfig.showMoreTitle ? '1' : '0'}&sortType=${encodeURIComponent(this.productConfig.sortType || 'updated')}`,
				success: (res) => {
					res.eventChannel.on('productEditorDone', (payload = {}) => {
						this.productConfig = {
							...this.productConfig,
							...payload,
						};
						this.persistCurrentTemplateState();
					});
				},
			});
		},
		onDeleteAllProductsMock() {
			uni.showToast({ title: '固定展示模块不可删除', icon: 'none' });
		},
		previewStyle() {
			uni.navigateTo({
				url: `/subpages/user/previewShop`,
				success: (res) => {
					const config = {
						signBoard: this.signboardEditorData || null,
						allProduct: this.productConfig || null,
						moduleList: this.moduleEditList || [],
					};
					res.eventChannel.emit('acceptDecorateConfig', config);
				},
				fail: () => {
					uni.showToast({ title: '预览打开失败', icon: 'none' });
				},
			});
		},

		// 重置装修
		resetDecoration() {
			uni.showModal({
				title: '提示',
				content: '确定要恢复为默认模板吗？',
				success: (res) => {
					if (res.confirm) {
						const defaultTemplate = DEFAULT_TEMPLATE()
						this.signboardEditorData = defaultTemplate.signboardEditor
						this.moduleEditList = [
							{
								moduleType: "announcement"
							}
						]
						this.buildModuleEditList(this.moduleEditList);
						this.productConfig = {
							displayMode: '',
							showMoreTitle: false,
							sortType: 'updated',
						}

						uni.showToast({
							title: '已恢复当前模板默认配置',
							icon: 'success'
						});
					}
				}
			});
		},

		// 编辑公告
		editAnnouncement(module) {
			// const mode = this.announcementData.type === 'multi' ? 'multi' : 'single';
			uni.navigateTo({
				url: `/subpages/shop/decorateShop/announcementEditor`,
				success: (res) => {

					// 向页面传递参数数据
					res.eventChannel.emit('acceptDataFromOpenerPage', module);

					// 接收页面返回数据
					res.eventChannel.on('announcementEditorDone', (payload = {}) => {
						module.mode = payload.mode;
						module.content = payload.content;
						module.privacyType = payload.privacyType;
						module.linkItem = payload.linkItem;
						this.buildModuleEditList(this.moduleEditList);
					});
				},
			});
		},


		// 加载店铺装修数据
		async loadDecoration() {
			try {
				const res = await this.$get('/shop', {
					shopId: 'mine'
				}, {
					showLoading: false
				});

				if (!res || !res.data) {
					return;
				}

				this.shopInfo = res.data;

				const bannerList = Array.isArray(res.data.banner) ? res.data.banner : [];
				const bannerDocIds = Array.isArray(res.data.bannerDocIds) ? res.data.bannerDocIds : [];
				const firstBanner = bannerList.length > 0 ? bannerList[0] : '';
				this.signboardFilePath = firstBanner || '';
				this.formData.signboard = this.toDisplayUrl(firstBanner);
				this.signboardDocId = bannerDocIds.length > 0 ? bannerDocIds[0] : null;
				this.bannerDirty = false;

				const themeInfo = this.parseTheme(res.data.theme);
				this.themeBase = this.normalizeThemeBaseForCurrentTemplate(themeInfo.base);
				if (themeInfo.style) this.signboardStyle = themeInfo.style;
				this.announcementData = {
					type: themeInfo.type,
					content: res.data.shopDesc || '',
					color: themeInfo.color
				};

			} catch (error) {
				console.error('[加载装修数据] 失败:', error);
			}
		},

		// 上传招牌
		openSignboardEditor() {
			uni.navigateTo({
				url: `/subpages/shop/decorateShop/signboardEditor`,
				success: (res) => {

					// 向页面传递参数数据
					res.eventChannel.emit('acceptDataFromOpenerPage', this.signboardEditorData);

					// 接收页面返回数据
					res.eventChannel.on('signboardEditorDone', (payload = {}) => {

						console.log('[接收页面返回数据] signboardEditorDone', payload);
						this.signboardEditorData = payload;
						// if (payload.style) this.signboardStyle = payload.style;
						// this.persistCurrentTemplateState();
						// if (payload.localBgPath) this.uploadImage(payload.localBgPath);
					});
				},
			});
		},

		// 上传图片
		async uploadImage(filePath) {
			try {
				const result = await this.$image.upload('/local-file/upload/dto', filePath, {
					path: 'images/shop',
					sourceType: 2
				});
				if (result && result.data && result.data.filePath) {
					this.signboardFilePath = result.data.filePath;
					this.formData.signboard = this.toDisplayUrl(result.data.filePath);
					this.signboardDocId = result.data.docId;
					this.bannerDirty = true;
					this.persistCurrentTemplateState();
					uni.showToast({
						title: '上传成功',
						icon: 'success'
					});
					return;
				}
				uni.showToast({
					title: (result && result.message) || '上传失败',
					icon: 'none'
				});
			} catch (e) {
				uni.showToast({
					title: '上传失败',
					icon: 'none'
				});
			}
		},

		// 保存装修设置
		async saveDecoration() {

			try {

				// 剔除详情前先快照一份带 product/tag/tagGroup 详情的配置：保存成功后写入装修缓存，
				// 店铺页（user.vue）下次进店首帧即可用新配置渲染（参照 user.vue 的 saveDecorateConfigCache）
				let cachedSignBoardSnapshot = null;
				let cachedModuleListSnapshot = [];
				try {
					cachedSignBoardSnapshot = this.signboardEditorData
						? JSON.parse(JSON.stringify(this.signboardEditorData))
						: null;
					cachedModuleListSnapshot = Array.isArray(this.moduleEditList)
						? JSON.parse(JSON.stringify(this.moduleEditList))
						: [];
				} catch (e) {
					/* 快照失败不影响保存主流程 */
				}

				// signBoard 剔除 productItems product tag tagGroup friend
				if (this.signboardEditorData && this.signboardEditorData.productItems && this.signboardEditorData.productItems.length > 0) {
					this.signboardEditorData.productItems.forEach(item => {
						delete item.product;
						delete item.tag;
						delete item.tagGroup;
						delete item.friend;
					});
				}

				// moduleist
				if (this.moduleEditList && this.moduleEditList.length > 0) {
					this.moduleEditList.forEach(mod => {

						// announcement 剔除 linkItem product tag tagGroup friend
						if (mod.moduleType === 'announcement') {

							if (mod.linkItem) {
								delete mod.linkItem.product;
								delete mod.linkItem.tag;
								delete mod.linkItem.tagGroup;
								delete mod.linkItem.friend;
							}
						}

						if (mod.productItems && mod.productItems.length > 0) {
							mod.productItems.forEach(item => {
								delete item.product;
								delete item.tag;
								delete item.tagGroup;
								delete item.friend;
							});
						}
					});
				}

				// splashPoster 剔除 productItems product tag tagGroup friend
				if (this.splashPosterConfig && this.splashPosterConfig.productItems && this.splashPosterConfig.productItems.length > 0) {
					this.splashPosterConfig.productItems.forEach(item => {
						delete item.product;
						delete item.tag;
						delete item.tagGroup;
						delete item.friend;
					});
				}
				const payload = {
					shopId: this.userId,
					signBoard: JSON.stringify(this.signboardEditorData),
					allProduct: JSON.stringify(this.productConfig),
					moduleList: JSON.stringify(this.moduleEditList),
					splashPoster: JSON.stringify(this.splashPosterConfig || {}),
					skinConfig: JSON.stringify(this.skinConfig || {}),
				}

				const decorateSavePromise = this.$post('/shop/decorate', payload, {
					showLoading: true
				});

				// 并行保存 theme（displayMode → shop.theme），这样 user.vue 读取 shopHome.theme 时与装修一致
				const themeSavePromise = this.productConfig && this.productConfig.displayMode
					? this.$post('/shop/update', { theme: this.productConfig.displayMode }, { showLoading: false }).catch(err => {
							console.warn('保存店铺 theme 失败（displayMode → theme）：', err);
							return null;
						})
					: Promise.resolve(null);

				const [res, themeRes] = await Promise.all([decorateSavePromise, themeSavePromise]);

				if (!res || res.success === false || (res.code && res.code !== 200)) {
					uni.showToast({
						title: (res && res.message) || '保存失败',
						icon: 'none'
					});
					return;
				}

				// 通知店铺页强制刷新轻量头部和完整店铺数据，避免命中旧背景缓存。
				try {
					uni.setStorageSync(SHOP_DECORATION_SAVED_FLAG, Date.now());
					uni.removeStorageSync(`shop_header_data_user_${this.userId || ''}`);
					const savedShopLink =
						this.shopInfo && this.shopInfo.shopLink
							? String(this.shopInfo.shopLink).trim()
							: '';
					if (savedShopLink) {
						uni.removeStorageSync(`shop_header_data_link_${savedShopLink}`);
					}
					const savedBackground =
						this.signboardEditorData && this.signboardEditorData.bgFilePath
							? String(this.signboardEditorData.bgFilePath)
							: '';
					if (savedBackground) {
						uni.setStorageSync(SHOP_LAST_SAVED_SIGNBOARD_KEY, {
						at: Date.now(),
						url: savedBackground,
						docId:
							this.signboardEditorData && this.signboardEditorData.bgDocId
								? this.signboardEditorData.bgDocId
								: null,
						templateId: this.templateId || 'default',
					});
					}
					// 保存成功后刷新装修配置本地缓存（key 与 user.vue 的 shop_decorate_config_${userId} 一致），
					// 店铺页下次进店首帧即渲染新配置，避免旧缓存闪现
					uni.setStorageSync(`shop_decorate_config_${this.userId}`, {
						signBoard: cachedSignBoardSnapshot,
						moduleList: cachedModuleListSnapshot,
						cachedAt: Date.now(),
					});

					try {
						uni.setStorageSync(SHOP_DECORATION_SAVED_FLAG, Date.now());
					} catch (e) { /* ignore */ }
			} catch (e) {
				/* ignore */
			}

				uni.showToast({
					title: '保存成功',
					icon: 'success',
					duration: 1500,
				});
				// setTimeout(() => {
				// 	this.reopenOwnShopPageAfterSave();
				// }, 350);
			} catch (error) {
				console.error('[保存装修设置] 失败:', error);
				uni.showToast({
					title: '保存失败',
					icon: 'none',
					duration: 1500
				});
			}
		}
	}
};
</script>

<style scoped lang="scss">
$shop-green: #42b966;
$shop-green-dark: #36a056;

.page-container {
	height: 100vh;
	display: flex;
	flex-direction: column;
	background: #f8f8f8;
	overflow: hidden;
	width: 100%;
	box-sizing: border-box;
}

.custom-navbar {
	background-color: #fff;
	border-bottom: 1rpx solid #eee;
	width: 100%;
	box-sizing: border-box;
	flex-shrink: 0;
	box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);

	.navbar-content {
		display: flex;
		align-items: center;
		justify-content: space-between;
		width: 100%;
		box-sizing: border-box;

		.navbar-left {
			width: 80rpx;
			height: 100%;
			display: flex;
			align-items: center;
			flex-shrink: 0;
		}

		.navbar-title {
			flex: 1;
			text-align: center;
			font-size: 34rpx;
			font-weight: 600;
			color: #1a1a1a;
			min-width: 0;
		}

		.navbar-right-placeholder {
			width: 80rpx;
			flex-shrink: 0;
		}
	}
}

.main-content {
	flex: 1;
	height: 0;
	min-height: 0;
	padding: 20rpx 24rpx 24rpx;
	width: 100%;
	box-sizing: border-box;
}

.quick-actions {
	display: flex;
	align-items: flex-start;
	justify-content: space-between;
	padding: 8rpx 0 28rpx;
	gap: 8rpx;
}

.qa-item {
	flex: 1;
	display: flex;
	flex-direction: column;
	align-items: center;
	min-width: 0;
}

.qa-icon-wrap {
	width: 72rpx;
	height: 72rpx;
	border-radius: 16rpx;
	background: rgba(66, 185, 102, 0.12);
	display: flex;
	align-items: center;
	justify-content: center;
	margin-bottom: 10rpx;
}

.qa-label {
	font-size: 22rpx;
	color: #666;
	text-align: center;
	line-height: 1.25;
}

.module-card {
	display: flex;
	align-items: center;
	background: #fff;
	border-radius: 16rpx;
	padding: 20rpx;
	margin-bottom: 20rpx;
	box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.05);
	box-sizing: border-box;
	transition: opacity 0.2s;

	&:active {
		opacity: 0.92;
	}
}

.module-card--no-click:active {
	opacity: 1;
}

.module-thumb {
	width: 112rpx;
	height: 112rpx;
	border-radius: 12rpx;
	overflow: hidden;
	flex-shrink: 0;
	background: #f0f2f1;
}

.module-thumb-img {
	width: 100%;
	height: 100%;
}

.module-thumb-mock--banner {
	width: 100%;
	height: 100%;
	background: linear-gradient(180deg, #5ad0a3, $shop-green);
}

.module-thumb-mock--lines {
	width: 100%;
	height: 100%;
	padding: 14rpx;
	box-sizing: border-box;
	display: flex;
	flex-direction: column;
	justify-content: center;
	gap: 10rpx;
}

.mock-line {
	height: 10rpx;
	border-radius: 4rpx;
	background: #dde3e0;
}

.module-thumb-mock--grid4 {
	width: 100%;
	height: 100%;
	padding: 10rpx;
	box-sizing: border-box;
	display: flex;
	flex-wrap: wrap;
	gap: 8rpx;
	align-content: center;
	justify-content: center;
}

.module-thumb-mock--nav {
	width: 100%;
	height: 100%;
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 8rpx;
	padding: 10rpx;
	box-sizing: border-box;
}

.module-thumb-mock--nav-taobao {
	width: 100%;
	height: 100%;
	display: flex;
	flex-wrap: wrap;
	align-content: center;
	justify-content: center;
	gap: 6rpx;
	padding: 8rpx;
	box-sizing: border-box;
}

.mock-nav-dot {
	width: 14rpx;
	height: 14rpx;
	border-radius: 50%;
	background: #cfd8d3;
}

.module-thumb-mock--carousel {
	width: 100%;
	height: 100%;
	background: linear-gradient(120deg, #9fd9bf 0%, #58c38a 42%, #3ba563 100%);
}

.module-thumb-mock--showcase {
	width: 100%;
	height: 100%;
	display: flex;
	gap: 6rpx;
	padding: 8rpx;
	box-sizing: border-box;
}

.mock-showcase-col {
	flex: 1;
	border-radius: 6rpx;
	background: #dce3df;
}

.mock-gcell {
	width: calc(50% - 4rpx);
	height: calc(50% - 4rpx);
	border-radius: 6rpx;
	background: #dfe6e3;
}

.module-body {
	flex: 1;
	min-width: 0;
	padding: 0 20rpx;
	display: flex;
	flex-direction: column;
	justify-content: center;
	gap: 8rpx;
}

.module-name {
	font-size: 30rpx;
	font-weight: 600;
	color: #1a1a1a;
}

.module-name--clip {
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}

.module-desc {
	font-size: 24rpx;
	color: #999;
}

.module-edit {
	flex-shrink: 0;
	padding: 8rpx;
}

.module-actions-row {
	display: flex;
	align-items: center;
	gap: 8rpx;
	flex-shrink: 0;
}

.module-actions-row--tight {
	gap: 4rpx;
}

.ma-btn {
	padding: 8rpx;
}

.ma-btn--muted {
	opacity: 0.55;
}

.add-module-btn {
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 12rpx;
	margin-bottom: 20rpx;
	padding: 28rpx;
	border-radius: 16rpx;
	border: 2rpx dashed $shop-green;
	background: rgba(66, 185, 102, 0.06);
	box-sizing: border-box;

	&:active {
		opacity: 0.88;
	}
}

.add-module-text {
	font-size: 28rpx;
	font-weight: 500;
	color: $shop-green;
}

.content-bottom-space {
	height: 24rpx;
}

.bottom-bar {
	background-color: #fff;
	border-top: 1rpx solid #eee;
	width: 100%;
	box-sizing: border-box;
	flex-shrink: 0;
	box-shadow: 0 -4rpx 20rpx rgba(0, 0, 0, 0.06);
}

.bottom-bar-inner {
	display: flex;
	align-items: center;
	padding: 16rpx 20rpx;
	gap: 12rpx;
	box-sizing: border-box;
}

.bottom-mini {
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	gap: 4rpx;
	width: 88rpx;
	flex-shrink: 0;
	font-size: 20rpx;
	color: #666;

	&:active {
		opacity: 0.7;
	}
}

.bottom-bar .save-btn {
	flex: 1;
	height: 88rpx;
	margin-left: 8rpx;
	background: linear-gradient(135deg, $shop-green 0%, $shop-green-dark 100%);
	color: #fff;
	font-size: 30rpx;
	font-weight: 600;
	border-radius: 44rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	box-shadow: 0 6rpx 18rpx rgba(66, 185, 102, 0.35);
	min-width: 0;
	transition: transform 0.2s, opacity 0.2s;

	&:active {
		transform: scale(0.98);
		opacity: 0.95;
	}
}

.safe-area {
	height: env(safe-area-inset-bottom);
}

// 弹窗通用样式
.popup-container {
	background-color: #fff;
	border-radius: 20rpx 20rpx 0 0;
	padding: 0;
	width: 100%;
	box-sizing: border-box;
	max-width: 100vw;

	.popup-title {
		padding: 36rpx 24rpx 24rpx;
		text-align: center;
		font-size: 32rpx;
		font-weight: 600;
		color: #333;
		border-bottom: 1rpx solid #f0f0f0;
		box-sizing: border-box;
		width: 100%;
	}

	.popup-body {
		padding: 30rpx 24rpx;
		max-height: 60vh;
		overflow-y: auto;
		width: 100%;
		box-sizing: border-box;
	}

	.popup-footer {
		padding: 20rpx 24rpx;
		display: flex;
		gap: 20rpx;
		border-top: 1rpx solid #f0f0f0;
		width: 100%;
		box-sizing: border-box;

		.popup-btn {
			flex: 1;
			height: 80rpx;
			border-radius: 40rpx;
			display: flex;
			align-items: center;
			justify-content: center;
			font-size: 28rpx;
			font-weight: 500;
			min-width: 0;
			box-sizing: border-box;
			transition: all 0.2s;

			&.cancel {
				background-color: #f5f5f5;
				color: #666;

				&:active {
					background-color: #eee;
				}
			}

			&.confirm {
				background: linear-gradient(135deg, #45A3FD 0%, #2D8CEF 100%);
				color: #fff;
				box-shadow: 0 4rpx 12rpx rgba(69, 163, 253, 0.3);

				&:active {
					transform: scale(0.98);
				}
			}
		}
	}
}

// 表单组
.form-group {
	margin-bottom: 32rpx;

	.form-label {
		font-size: 28rpx;
		color: #333;
		margin-bottom: 16rpx;
		font-weight: 500;
	}

	.type-tabs {
		display: flex;
		background-color: #f5f5f5;
		border-radius: 12rpx;
		padding: 6rpx;

		.type-tab {
			flex: 1;
			text-align: center;
			padding: 20rpx;
			font-size: 26rpx;
			color: #666;
			border-radius: 10rpx;
			transition: all 0.3s;

			&.active {
				background-color: #fff;
				color: #45A3FD;
				font-weight: 500;
				box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.06);
			}
		}
	}

	.color-list {
		display: flex;
		gap: 20rpx;
		flex-wrap: wrap;

		.color-item {
			width: 64rpx;
			height: 64rpx;
			border-radius: 50%;
			display: flex;
			align-items: center;
			justify-content: center;
			border: 3rpx solid transparent;
			transition: transform 0.2s, border-color 0.2s;
			will-change: transform;
			transform: translateZ(0);

			&.active {
				border-color: #45A3FD;
				transform: scale(1.1);
			}
		}
	}
}
</style>