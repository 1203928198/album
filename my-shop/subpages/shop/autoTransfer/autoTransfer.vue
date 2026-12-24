<template>
	<scroll-view scroll-y class="my-page" :style="{ height: '100vh' }"
		:refresher-enabled="_refresherEnabled"
		<!-- #ifdef APP-PLUS -->
		:refresher-default-style="_appRefreshStyle"
		<!-- #endif -->
		:refresher-triggered="refreshTriggered"
		@refresherrefresh="onScrollViewRefresh">
	<!-- #ifdef APP-PLUS -->
	<view v-if="refreshTriggered" class="app-refresh-indicator">
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
	</view>
	<!-- #endif -->
		<view class="page-body" style="padding: 20rpx 30rpx; background-color: #f0f0f0">
			<view class="top-box">
				<view class="content">
					<view class="item">
						<view class="icon">
							<image src="https://qaw.wwyxc.xyz/api/files/images/public/new-product.png"></image>
						</view>
						<view class="title">Ta上新啦~</view>
						<view class="product-list">
							<view class="product-item">
								<image :src="image1"></image>
								<view class="right">
									<view class="row"></view>
									<view class="row"></view>
									<view class="price">¥299</view>
								</view>
							</view>
							<view class="product-item">
								<image :src="image2"></image>
								<view class="right">
									<view class="row"></view>
									<view class="row"></view>
									<view class="price">¥299</view>
								</view>
							</view>
						</view>
					</view>
					<image src="https://qaw.wwyxc.xyz/api/files/images/public/sync.png"
						style="width: 50rpx; height: 50rpx"></image>
					<view class="item">
						<view class="icon">
							<image src="https://qaw.wwyxc.xyz/api/files/images/public/my-product.png"></image>
						</view>
						<view class="title">自动同步给我啦~</view>
						<view class="product-list">
							<view class="product-item">
								<image :src="image1"></image>
								<view class="right">
									<view class="row"></view>
									<view class="row"></view>
									<view class="price" style="color: #ff0000">¥299</view>
								</view>
							</view>
							<view class="product-item">
								<image :src="image2"></image>
								<view class="right">
									<view class="row"></view>
									<view class="row"></view>
									<view class="price" style="color: #ff0000">¥299</view>
								</view>
							</view>
						</view>
					</view>
				</view>
				<view class="desc">上新/下架自动跟，含图片、视频、文案、属性</view>
			</view>

			<view style="margin-top: 40rpx"></view>

			<u-cell-group>
				<u-cell-item title="上新自动跟" label="Ta每次上新/商品都自动跟" :arrow="false">
					<u-switch v-model="isAutoFollow" @change="handleAutoFollowChange"></u-switch>
				</u-cell-item>
				<template v-if="isAutoFollow">
					<!-- <u-cell-item title="— 自动跟图需确认" :arrow="false">
						<u-switch v-model="syncConfirmRequired" @change="handleSyncConfirmChange"></u-switch>
					</u-cell-item> -->
					<u-cell-item title="— 跟图自动加价" label="可改分类文案属性" :arrow="true" @click="handleBulkEdit">
						<template v-if="form.priceMarkupType === 'fixed'">
							去设置
						</template>
						<template v-else-if="form.priceMarkupType === 'ratio'">
							按比例 {{ form.priceMarkupValue }}%
						</template>
						<template v-else-if="form.priceMarkupType === 'uniform'">
							统一价 {{ form.uniformPriceValue }}元
						</template>
					</u-cell-item>
					<u-cell-item title="— 跟图过滤手机号/微信号/二维码" :arrow="true" @click="handleMerEdit">
						<template>
							<text :style="{ color: filterContactInfo ? '#2A78FF' : '#666' }">
								{{ filterContactInfo ? '已开启' : '去开启' }}
							</text>
						</template>
					</u-cell-item>
					<u-cell-item title="— Ta改价格/属性，自动更新" label="按下面配置同步更新" :arrow="false">
						<u-switch v-model="form.enableAutoUpdate" @change="handleEnableAutoUpdateChange"></u-switch>
					</u-cell-item>
					<u-cell-item v-if="form.enableAutoUpdate" :arrow="false">
						<view style="text-align: left;">
							<u-checkbox :customStyle="{ marginBottom: '8px' }" v-for="item in autoUpdateConfigList"
								:key="item.name" :name="item.name" :value="form.autoUpdateConfig[item.name]"
								@change="handleAutoUpdateConfigChange">
								{{ item.label }}
							</u-checkbox>
						</view>
					</u-cell-item>
				</template>
			</u-cell-group>

			<view style="margin-top: 20rpx"></view>

			<u-cell-group>
				<u-cell-item title="下架自动删" label="Ta每次下架/删除，都自动删除" :arrow="false">
					<u-switch v-model="isAutoDelete" @change="handleAutoDeleteChange"></u-switch>
				</u-cell-item>
				<template v-if="isAutoDelete">
					<!-- <u-cell-item title="— 自动删除需确认" :arrow="false">
						<u-switch v-model="deleteConfirmRequired" @change="handleDeleteConfirmChange"></u-switch>
					</u-cell-item> -->
					<!-- <u-cell-item title="— Ta之前已下架图文也自动删除" :arrow="false">
						<u-switch v-model="deleteHistoryAlso" @change="handleDeleteHistoryAlsoChange"></u-switch>
					</u-cell-item> -->
				</template>
			</u-cell-group>
			<view style="margin-top: 20rpx;">
				<u-button type="primary" @click="handleSave" :loading="loading">保存</u-button>
			</view>
		</view>
		<EditPriceMarkupDialog ref="editPriceMarkupDialog"></EditPriceMarkupDialog>
		<setting-dialog ref="settingDialog" @save="handleSettingSave"></setting-dialog>
		<SelectCategoryDialog ref="selectCategoryDialog" :dataList="dataList"></SelectCategoryDialog>
		<EditSpecDialog ref="editSpecDialog"></EditSpecDialog>
		<!-- Vip发布 -->
		<VipRelease ref="vip_release" />

	</scroll-view>
</template>

<script>
import featureEntriesMixin from '@/utils/featureEntries.js';

import SettingDialog from './components/SettingDialog.vue'
import VipRelease from "@/components/Vip/release";
import { getCurrentUserId } from "@/utils/contact.js";
import SelectCategoryDialog from "./components/SelectCategoryDialog/SelectCategoryDialog.vue";
import EditPriceMarkupDialog from "./components/EditPriceMarkupDialog/EditPriceMarkupDialog.vue";
import EditSpecDialog from "./components/EditSpecDialog.vue";
// 新规则沿用全选默认值；已有规则缺失的属性保持关闭。
function createAutoUpdateConfig(value, defaultChecked = false) {
	let config = value;
	if (typeof config === 'string') {
		try {
			config = JSON.parse(config);
		} catch (e) {
			config = null;
		}
	}
	const keys = ['price', 'imageList', 'detailList', 'description', 'categoryList',
		'specList', 'name', 'inventory', 'weight', 'barcode', 'productCode'];
	return keys.reduce((result, key) => {
		result[key] = config && typeof config === 'object' && !Array.isArray(config)
			&& Object.prototype.hasOwnProperty.call(config, key) ? config[key] === true : defaultChecked;
		return result;
	}, {});
}

export default {
  mixins: [featureEntriesMixin],
	provide() {
		return {
			root: this
		};
	},
	components: {
		SettingDialog,
		VipRelease,
		SelectCategoryDialog,
		EditPriceMarkupDialog,
		EditSpecDialog
	},
	data() {
		return {
			loading: false,
			sourceShopId: null,
			sourceShopName: '',
			dataList: [],
			_loadedCategoryList: false,
			isAutoFollow: false,
			isAutoDelete: false,
			syncConfirmRequired: false,
			deleteConfirmRequired: false,
			autoUpdatePrice: false,
			deleteHistoryAlso: false,
			// 新增：过滤联系方式开关
			filterContactInfo: false,
			image1: "https://img.alicdn.com/imgextra/i1/2050536474/O1CN01ENhrNW1xh9CCkFnoH_!!2050536474.png",
			image2: "https://img.alicdn.com/i4/2201501645608/O1CN01NVFqmm1rIWCEXXKJ6_!!2201501645608.jpg",
			autoUpdateConfigList: [
				{
					name: "price",
					label: "价格",
				},
				{
					name: "imageList",
					label: "商品图片",
				},
				{
					name: "detailList",
					label: "详情图片",
				},
				{
					name: "description",
					label: "文案",
				},
				{
					name: "categoryList",
					label: "标签",
				},
				{
					name: "specList",
					label: "规格",
				},
				{
					name: "name",
					label: "简称",
				},
				{
					name: "inventory",
					label: "库存",
				},
				{
					name: "weight",
					label: "重量",
				},
				{
					name: "barcode",
					label: "条形码",
				},
				{
					name: "productCode",
					label: "货号",
				},
			],
			form: {
				id: null,
				sourceShopId: null,
				sourceShopName: '',
				// 基础设置
				enableNewProductSync: false,
				enableDeleteSync: false,
				syncConfirmRequired: false,
				deleteConfirmRequired: false,
				// 价格设置
				priceMarkupType: "fixed", // fixed/ratio/uniform
				priceMarkupValue: 0,
				uniformPriceValue: 0, // 新增：统一价金额
				filterContactInfo: false,
				autoUpdatePrice: false,
				autoUpdateStock: false,
				enableAutoUpdate: false,
				autoUpdateConfig: createAutoUpdateConfig(null, true),
				autoFillPrice1: false,
				// 新增价格选项
				removeOriginalPrice: false, // 新增：去掉好友已填价格
				removeOfficialPrice: false, // 新增：去掉好友文案原价
				roundToTwoDecimal: true, // 新增：去掉小数点后两位
				// 批发设置
				wholesaleUnit: '件',
				wholesaleUnitQuantity: 1,
				wholesaleMinQuantity: 1,
				wholesalePurchaseType: '单款',
				// 分类和规格策略
				categoryStrategy: '复制好友分类',
				specStrategy: '复制好友规格',
				viewerStrategy: '所有人可见',
				customCategoryList: '[]',
				customSpecList: '[]',
				// 文案规则（JSON字符串）
				textReplaceRules: '[]',
				textAppendRules: '{}',
				multiPriceRules: '{}',
				// 状态
				syncStatus: 1
			},
			settingsUpdated: false, // 标记设置是否已更新
		};
	},
	onBackPress() {
		if (this.loading) {
			return true;
		}
		if (!this.settingsUpdated) {
			return false;
		}
		uni.showModal({
			title: '提示',
			content: '设置未保存，确定返回吗？',
			success: (res) => {
				if (res.confirm) {
					this.settingsUpdated = false;
					uni.navigateBack();
				}
			}
		});
		return true;
	},
	onLoad(options) {
		// 从店铺页面进入，获取店铺ID和名称
		if (options.sourceShopId) {
			const currentUserId = getCurrentUserId();
			if (currentUserId && String(currentUserId) === String(options.sourceShopId)) {
				uni.showToast({
					title: '不能同步自己的店铺',
					icon: 'none'
				});
				setTimeout(() => {
					uni.navigateBack();
				}, 1500);
				return;
			}
			this.sourceShopId = options.sourceShopId;
			this.sourceShopName = decodeURIComponent(options.sourceShopName || '');
			this.form.sourceShopId = options.sourceShopId;
			this.form.sourceShopName = decodeURIComponent(options.sourceShopName || '');

			console.log('自动转存页面加载，源店铺ID:', this.sourceShopId, '名称:', this.sourceShopName);

			this.loadCategoryList();
			// 加载该店铺的同步规则
			this.loadSyncRule();
		} else {
			uni.showToast({
				title: '参数错误',
				icon: 'none'
			});
			setTimeout(() => {
				uni.navigateBack();
			}, 1500);
		}
	},
	methods: {
		submit() {
			this.$refs.vip_release.getconfig()
		},
		coalesce(value, defaultValue) {
			return value === undefined || value === null ? defaultValue : value;
		},
		normalizeJsonString(value, fallback) {
			if (value === undefined || value === null) return fallback;
			if (typeof value === 'string') {
				const trimmed = value.trim();
				if (!trimmed) return fallback;
				let current = trimmed;
				for (let i = 0; i < 2; i++) {
					try {
						const parsed = JSON.parse(current);
						if (typeof parsed === 'string') {
							current = parsed.trim();
							continue;
						}
						return current;
					} catch (e) {
						return current;
					}
				}
				return current;
			}
			try {
				return JSON.stringify(value);
			} catch (e) {
				return fallback;
			}
		},
		toNumber(value, defaultValue = 0) {
			const num = Number(value);
			return Number.isFinite(num) ? num : defaultValue;
		},
		toInt(value, defaultValue = 1) {
			const num = parseInt(value, 10);
			return Number.isFinite(num) ? num : defaultValue;
		},
		// 加载全局商品转存设置（屏蔽价格/提取价格/屏蔽联系方式）
		// 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
		async refreshData() {
			await this.loadGlobalProductSettings();
			return this.loadSyncRule();
		},
		async loadGlobalProductSettings() {
			try {
				const settingsRes = await this.$get('/user/settings/transfer', {}, { showLoading: false });
				if (settingsRes && settingsRes.data) return settingsRes.data;
			} catch (e) {
				// ignore
			}
			const local = uni.getStorageSync('product_settings');
			return local || {};
		},

		// 加载同步规则 - 调用后端接口 GET /shopSync/rule/{sourceShopId}
		async loadSyncRule() {
			try {
				uni.showLoading({
					title: '加载中...'
				});

				// 调用后端接口获取特定店铺的同步规则
				const res = await this.$get(`/shopSync/rule/${this.sourceShopId}`);

				console.log('获取同步规则响应:', res);

				if (res && res.data) {
					this.fillFormData(res.data);
					uni.showToast({
						title: '规则加载成功',
						icon: 'none',
						duration: 1500
					});
					return;
				}

				console.log('未找到同步规则，使用默认值');
				this.resetFormToDefault();
				// 新建规则时：从全局设置加载三个转存默认值
				const globalSettings = await this.loadGlobalProductSettings();
				this.form.hideDescPrice = !!globalSettings.hideDescPrice;
				this.form.autoFillPrice = !!globalSettings.autoFillPrice;
				this.form.filterContactInfo = !!globalSettings.hideContact;
				this.filterContactInfo = this.form.filterContactInfo;
				uni.showToast({
					title: '新建同步规则',
					icon: 'none',
					duration: 1500
				});
			} catch (error) {
				console.error('加载同步规则失败:', error);
				const msg = String((error && (error.message || error.msg)) || error || '');
				if (msg.includes('未登录') || msg.includes('401')) {
					uni.showToast({
						title: '请先登录',
						icon: 'none'
					});
					return;
				}
				if (msg.includes('未找到同步规则')) {
					this.resetFormToDefault();
					const globalSettings = await this.loadGlobalProductSettings();
					this.form.hideDescPrice = !!globalSettings.hideDescPrice;
					this.form.autoFillPrice = !!globalSettings.autoFillPrice;
					this.form.filterContactInfo = !!globalSettings.hideContact;
					this.filterContactInfo = this.form.filterContactInfo;
					uni.showToast({
						title: '新建同步规则',
						icon: 'none',
						duration: 1500
					});
					return;
				}
				this.resetFormToDefault();
				uni.showToast({
					title: '加载失败，使用默认设置',
					icon: 'none'
				});
			} finally {
				uni.hideLoading();
			}
		},

		// 重置表单为默认值
		resetFormToDefault() {
			this.form = {
				id: null,
				sourceShopId: this.sourceShopId,
				sourceShopName: this.sourceShopName,
				// 基础设置
				enableNewProductSync: false,
				enableDeleteSync: false,
				syncConfirmRequired: false,
				deleteConfirmRequired: false,
				// 价格设置
				priceMarkupType: "fixed",
				priceMarkupValue: 0,
				uniformPriceValue: 0,
				filterContactInfo: false,
				autoUpdatePrice: false,
				autoUpdateStock: false,
				enableAutoUpdate: false,
				autoUpdateConfig: createAutoUpdateConfig(null, true),
				autoFillPrice1: false,
				// 新增价格选项
				removeOriginalPrice: false,
				removeOfficialPrice: false,
				roundToTwoDecimal: true,
				// 批发设置
				wholesaleUnit: '件',
				wholesaleUnitQuantity: 1,
				wholesaleMinQuantity: 1,
				wholesalePurchaseType: '单款',
				// 分类和规格策略
				categoryStrategy: '复制好友分类',
				specStrategy: '复制好友规格',
				viewerStrategy: '所有人可见',
				customCategoryList: '[]',
				customSpecList: '[]',
				// 文案规则
				textReplaceRules: '[]',
				textAppendRules: '{}',
				multiPriceRules: '{}',
				// 商品转存设置
				hideDescPrice: false,
				autoFillPrice: false,
				// 状态
				syncStatus: 1
			};

			// 更新显示状态
			this.isAutoFollow = false;
			this.isAutoDelete = false;
			this.syncConfirmRequired = false;
			this.deleteConfirmRequired = false;
			this.autoUpdatePrice = false;
			this.deleteHistoryAlso = false;
			this.filterContactInfo = false;
			this.settingsUpdated = false;
		},

		// 填充表单数据 - 将后端数据映射到前端显示
		fillFormData(ruleData) {
			console.log('填充表单数据:', ruleData);

			const wholesaleSettings = ruleData.wholesaleSettings || {};

			// 基本字段
			this.form.id = ruleData.id;
			this.form.sourceShopId = ruleData.sourceShopId;
			this.form.sourceShopName = ruleData.sourceShopName;
			this.form.enableAutoUpdate = ruleData.enableAutoUpdate === true;
			this.form.autoUpdateConfig = createAutoUpdateConfig(ruleData.autoUpdateConfig);

			// 同步开关状态
			this.isAutoFollow = !!ruleData.enableNewProductSync;
			this.isAutoDelete = !!ruleData.enableDeleteSync;
			this.syncConfirmRequired = !!ruleData.syncConfirmRequired;
			this.deleteConfirmRequired = !!ruleData.deleteConfirmRequired;
			this.autoUpdatePrice = !!ruleData.autoUpdatePrice;
			// 新增：过滤联系方式
			this.filterContactInfo = !!ruleData.filterContactInfo;


			// 同步到form
			this.form.enableNewProductSync = this.isAutoFollow;
			this.form.enableDeleteSync = this.isAutoDelete;
			this.form.syncConfirmRequired = this.syncConfirmRequired;
			this.form.deleteConfirmRequired = this.deleteConfirmRequired;
			this.form.autoUpdatePrice = this.autoUpdatePrice;

			// 价格设置
			this.form.priceMarkupType = this.coalesce(ruleData.priceMarkupType, 'fixed');
			this.form.priceMarkupValue = this.toNumber(this.coalesce(ruleData.priceMarkupValue, 0), 0);
			this.form.uniformPriceValue = this.toNumber(this.coalesce(ruleData.uniformPriceValue, 0), 0);
			this.form.filterContactInfo = !!ruleData.filterContactInfo;
			this.form.autoUpdateStock = !!ruleData.autoUpdateStock;
			this.form.autoFillPrice1 = !!ruleData.autoFillPrice1;

			// 新增价格选项
			this.form.removeOriginalPrice = !!ruleData.removeOriginalPrice;
			this.form.removeOfficialPrice = !!ruleData.removeOfficialPrice;
			this.form.roundToTwoDecimal = ruleData.roundToTwoDecimal !== false;

			// 商品转存设置
			this.form.hideDescPrice = !!ruleData.hideDescPrice;
			this.form.autoFillPrice = !!ruleData.autoFillPrice;

			// 批发设置
			this.form.wholesaleUnit = this.coalesce(wholesaleSettings.unit, '件');
			this.form.wholesaleUnitQuantity = this.coalesce(wholesaleSettings.unitQuantity, 1);
			this.form.wholesaleMinQuantity = this.coalesce(wholesaleSettings.minQuantity, 1);
			this.form.wholesalePurchaseType = this.coalesce(wholesaleSettings.purchaseType, '单款');

			// 分类和规格策略
			const categoryStrategyMap = {
				'复制好友标签': '复制好友分类',
				'自定义标签': '自定义分类',
				'复制好友标签和自定义标签': '复制好友分类和自定义分类',
				'custom': '自定义分类',
				'copyFriend': '复制好友分类',
				'copy_friend': '复制好友分类',
				'copy': '复制好友分类',
				'复制好友1-2级分类': '复制好友一二级分类',
				'复制好友1–2级分类': '复制好友一二级分类',
				'复制好友一二级分类': '复制好友一二级分类',
				'copyFriendLevel': '复制好友一二级分类',
				'copy_friend_level': '复制好友一二级分类',
				'copyAndCustom': '复制好友分类和自定义分类',
				'copyFriendAndCustom': '复制好友分类和自定义分类',
				'copy_and_custom': '复制好友分类和自定义分类',
			};
			const specStrategyMap = {
				'复制好友标签': '复制好友规格',
				'复制好友分类': '复制好友规格',
				'自定义标签': '自定义规格',
				'自定义分类': '自定义规格',
				'复制好友标签和自定义标签': '复制好友规格和自定义规格',
				'复制好友分类和自定义分类': '复制好友规格和自定义规格',
				'custom': '自定义规格',
				'copyFriend': '复制好友规格',
				'copy_friend': '复制好友规格',
				'copyAndCustom': '复制好友规格和自定义规格',
				'copyFriendAndCustom': '复制好友规格和自定义规格',
				'copy_and_custom': '复制好友规格和自定义规格',
			};

			const normalizedCategoryStrategy = categoryStrategyMap[ruleData.categoryStrategy] || ruleData.categoryStrategy;
			const normalizedSpecStrategy = specStrategyMap[ruleData.specStrategy] || ruleData.specStrategy;

			this.form.categoryStrategy = this.coalesce(normalizedCategoryStrategy, '复制好友分类');
			this.form.specStrategy = this.coalesce(normalizedSpecStrategy, '复制好友规格');
			this.form.viewerStrategy = this.coalesce(ruleData.viewerStrategy, '所有人可见');
			this.form.customCategoryList = this.normalizeJsonString(ruleData.customCategoryList, '[]');
			this.form.customSpecList = this.normalizeJsonString(ruleData.customSpecList, '[]');

			// 文案规则（JSON字符串）
			this.form.textReplaceRules = this.normalizeJsonString(ruleData.textReplaceRules, '[]');
			this.form.textAppendRules = this.normalizeJsonString(ruleData.textAppendRules, '{}');
			this.form.multiPriceRules = this.normalizeJsonString(ruleData.multiPriceRules, '{}');

			// 状态
			this.form.syncStatus = this.coalesce(ruleData.syncStatus, 1);
			this.settingsUpdated = false;
		},

		// 开关变化处理
		handleAutoFollowChange(value) {
			this.isAutoFollow = value;
			this.form.enableNewProductSync = value;
			this.settingsUpdated = true;
		},

		handleAutoDeleteChange(value) {
			this.isAutoDelete = value;
			this.form.enableDeleteSync = value;
			this.settingsUpdated = true;
		},

		handleSyncConfirmChange(value) {
			this.syncConfirmRequired = value;
			this.form.syncConfirmRequired = value;
			this.settingsUpdated = true;
		},

		handleDeleteConfirmChange(value) {
			this.deleteConfirmRequired = value;
			this.form.deleteConfirmRequired = value;
			this.settingsUpdated = true;
		},

		handleAutoUpdatePriceChange(value) {
			this.autoUpdatePrice = value;
			this.form.autoUpdatePrice = value;
			this.settingsUpdated = true;
		},

		handleEnableAutoUpdateChange(value) {

			this.form.enableAutoUpdate = value;
			this.settingsUpdated = true;
		},

		handleAutoUpdateConfigChange(e) {
			this.form.autoUpdateConfig = { ...this.form.autoUpdateConfig, [e.name]: e.value === true };
			this.settingsUpdated = true;
		},

		handleDeleteHistoryAlsoChange(value) {
			this.deleteHistoryAlso = value;
			uni.showToast({
				title: '该功能暂未支持',
				icon: 'none'
			});
			this.deleteHistoryAlso = false;
		},

		// 跟图自动加价弹窗
		handleBulkEdit() {
			// 准备传递给弹窗的数据
			const ruleData = {
				// 分类和规格策略
				categoryStrategy: this.form.categoryStrategy,
				specStrategy: this.form.specStrategy,
				viewerStrategy: this.form.viewerStrategy,
				customCategoryList: this.form.customCategoryList,
				customSpecList: this.form.customSpecList,
				// 价格设置
				priceMarkupType: this.form.priceMarkupType,
				priceMarkupValue: this.form.priceMarkupValue,
				uniformPriceValue: this.form.uniformPriceValue,
				// 价格选项
				removeOriginalPrice: this.form.removeOriginalPrice,
				removeOfficialPrice: this.form.removeOfficialPrice,
				roundToTwoDecimal: this.form.roundToTwoDecimal,
				// 批发设置
				wholesaleUnit: this.form.wholesaleUnit,
				wholesaleUnitQuantity: this.form.wholesaleUnitQuantity,
				wholesaleMinQuantity: this.form.wholesaleMinQuantity,
				wholesalePurchaseType: this.form.wholesalePurchaseType,
				// 文案规则
				textReplaceRules: this.form.textReplaceRules,
				textAppendRules: this.form.textAppendRules,
				multiPriceRules: this.form.multiPriceRules
			};

			// 打开设置弹窗
			this.$refs.settingDialog.open(ruleData).then((res) => {
				if (res) {
					// 处理返回的数据
					this.handleSettingSave(res);
				} else {
					console.log('用户取消了设置');
				}
			}).catch(error => {
				console.error('打开设置弹窗失败:', error);
			});
		},

		// 修改 handleSettingSave 方法，确保文案数据被正确保存
		handleSettingSave(settings) {
			console.log('接收到设置保存:', settings);

			// 标记设置已更新
			this.settingsUpdated = true;
			const has = (key) => Object.prototype.hasOwnProperty.call(settings, key);

			// 更新表单数据 - 确保文案数据被更新
			if (has('categoryStrategy')) this.form.categoryStrategy = settings.categoryStrategy;
			if (has('specStrategy')) this.form.specStrategy = settings.specStrategy;
			if (has('viewerStrategy')) this.form.viewerStrategy = settings.viewerStrategy;
			if (has('customCategoryList')) this.form.customCategoryList = this.normalizeJsonString(settings.customCategoryList, '[]');
			if (has('customSpecList')) this.form.customSpecList = this.normalizeJsonString(settings.customSpecList, '[]');
			if (has('priceMarkupType')) this.form.priceMarkupType = settings.priceMarkupType;
			if (has('priceMarkupValue')) this.form.priceMarkupValue = settings.priceMarkupValue;
			if (has('uniformPriceValue')) this.form.uniformPriceValue = settings.uniformPriceValue;
			if (has('removeOriginalPrice')) this.form.removeOriginalPrice = settings.removeOriginalPrice;
			if (has('removeOfficialPrice')) this.form.removeOfficialPrice = settings.removeOfficialPrice;
			if (has('roundToTwoDecimal')) this.form.roundToTwoDecimal = settings.roundToTwoDecimal;

			// 批发设置
			if (has('wholesaleUnit')) this.form.wholesaleUnit = settings.wholesaleUnit;
			if (has('wholesaleUnitQuantity')) this.form.wholesaleUnitQuantity = settings.wholesaleUnitQuantity;
			if (has('wholesaleMinQuantity')) this.form.wholesaleMinQuantity = settings.wholesaleMinQuantity;
			if (has('wholesalePurchaseType')) this.form.wholesalePurchaseType = settings.wholesalePurchaseType;

			// 关键修复：确保文案规则被保存
			if (has('textReplaceRules')) {
				this.form.textReplaceRules = this.normalizeJsonString(settings.textReplaceRules, '[]');
				console.log('保存文案替换规则:', settings.textReplaceRules);
			}

			if (has('textAppendRules')) {
				this.form.textAppendRules = this.normalizeJsonString(settings.textAppendRules, '{}');
				console.log('保存文案追加规则:', settings.textAppendRules);
			}

			if (has('multiPriceRules')) {
				this.form.multiPriceRules = this.normalizeJsonString(settings.multiPriceRules, '{}');
				console.log('保存多价格规则:', settings.multiPriceRules);
			}
		},


		// 跳转到商品素材设置 - 修改方法
		handleMerEdit() {
			// 传递当前是否开启的状态给商品素材页面
			const filterState = this.filterContactInfo ? 1 : 0;
			uni.navigateTo({
				url: `/subpages/shop/MerchandiseMaterials/MerchandiseMaterials?filterContactInfo=${filterState}`,
				events: {
					// 监听从商品素材页面返回的数据
					acceptDataFromOpenedPage: (data) => {
						if (data && data.filterContactInfo !== undefined) {
							this.handleFilterContactInfoChange(data.filterContactInfo);
						}
					}
				}
			});
		},

		// 过滤联系方式开关变化处理
		handleFilterContactInfoChange(value) {
			console.log('过滤联系方式开关变化:', value);
			this.filterContactInfo = value;
			this.form.filterContactInfo = value;
			this.settingsUpdated = true;
		},


		// 保存规则
		async handleSave() {
			// 检查VIP权益
			const vipOk = await this.$refs.vip_release.getconfig();
			if (!vipOk) return;

			if (!this.sourceShopId) {
				uni.showToast({
					title: '店铺信息错误',
					icon: 'none'
				});
				return;
			}

			await this.saveSyncRule();
		},

		// 保存同步规则到后端
		async saveSyncRule() {
            if (!this.allowFeatureEntry('autoTransfer')) return;
			this.loading = true;

			try {

				if (this.form.enableAutoUpdate === true) {

					// 校验 autoUpdateConfig 
					if (Object.values(this.form.autoUpdateConfig).every(v => v !== true)) {
						uni.showToast({
							title: "请选择更新属性"
						})
						return
					}
				}

				// 准备提交的数据，对应后端 ShopSyncRule 实体
				// 新建规则时不传 id，避免后端按 id=null 更新报错
				const hasId = this.form.id != null && this.form.id !== '';
				const submitData = {
					...((hasId) ? { id: this.form.id } : {}),
					sourceShopId: this.sourceShopId,
					sourceShopName: this.coalesce(this.sourceShopName, ''),
					// 基础设置
					enableNewProductSync: !!this.form.enableNewProductSync,
					enableDeleteSync: !!this.form.enableDeleteSync,
					syncConfirmRequired: !!this.form.syncConfirmRequired,
					deleteConfirmRequired: !!this.form.deleteConfirmRequired,
					// 价格设置
					priceMarkupType: this.coalesce(this.form.priceMarkupType, 'fixed'),
					priceMarkupValue: this.toNumber(this.form.priceMarkupValue, 0),
					uniformPriceValue: this.toNumber(this.form.uniformPriceValue, 0),
					filterContactInfo: !!this.form.filterContactInfo,
					// autoUpdatePrice: !!this.form.autoUpdatePrice,
					enableAutoUpdate: !!this.form.enableAutoUpdate,
					autoUpdateConfig: JSON.stringify(this.form.autoUpdateConfig),
					autoUpdateStock: !!this.form.autoUpdateStock,
					autoFillPrice1: !!this.form.autoFillPrice1,
					// 新增价格选项
					removeOriginalPrice: !!this.form.removeOriginalPrice,
					removeOfficialPrice: !!this.form.removeOfficialPrice,
					roundToTwoDecimal: this.form.roundToTwoDecimal !== false,
					// 批发设置
					wholesaleSettings: {
						unit: this.coalesce(this.form.wholesaleUnit, '件'),
						unitQuantity: Math.max(1, this.toInt(this.form.wholesaleUnitQuantity, 1)),
						minQuantity: Math.max(1, this.toInt(this.form.wholesaleMinQuantity, 1)),
						purchaseType: this.coalesce(this.form.wholesalePurchaseType, '单款'),
					},
					// 分类和规格策略
					categoryStrategy: this.coalesce(this.form.categoryStrategy, '复制好友分类'),
					specStrategy: this.coalesce(this.form.specStrategy, '复制好友规格'),
					viewerStrategy: this.coalesce(this.form.viewerStrategy, '所有人可见'),
					customCategoryList: this.normalizeJsonString(this.form.customCategoryList, '[]'),
					customSpecList: this.normalizeJsonString(this.form.customSpecList, '[]'),
					// 文案规则（JSON字符串）
					textReplaceRules: this.normalizeJsonString(this.form.textReplaceRules, '[]'),
					textAppendRules: this.normalizeJsonString(this.form.textAppendRules, '{}'),
					multiPriceRules: this.normalizeJsonString(this.form.multiPriceRules, '{}'),
					// 商品转存设置
					hideDescPrice: !!this.form.hideDescPrice,
					autoFillPrice: !!this.form.autoFillPrice,
					// 状态
					syncStatus: 1
				};

				console.log('提交的规则数据:', submitData);

				// 调用后端保存接口（showError: false 避免与下方 catch 重复弹窗）
				const res = await this.$post('/shopSync/rule/save', submitData, { showLoading: false, showError: false });

				console.log('保存响应:', res);

				if (res.code === 200) {
					// 更新本地ID
					this.form.id = res.data;
					// 重置更新标志位
					this.settingsUpdated = false;

					uni.showToast({
						title: '保存成功',
						icon: 'success',
						duration: 2000
					});

					// 返回上一页或提示
					setTimeout(() => {
						uni.navigateBack();
					}, 2000);
				} else {
					uni.showToast({
						title: res.message || '保存失败',
						icon: 'none',
						duration: 3000
					});
				}
			} catch (error) {
				console.error('保存失败:', error);
				const msg = String((error && (error.message || error.msg)) || error || '');
				if (msg.includes('未登录') || msg.includes('401')) {
					uni.showToast({
						title: '请先登录',
						icon: 'none'
					});
					return;
				}
				// 直接展示后端错误信息，避免重复「保存失败」前缀
				const errMsg = (error && (error.message || error.msg)) || '网络错误';
				uni.showToast({
					title: errMsg.indexOf('保存') !== -1 ? errMsg : '保存失败：' + errMsg,
					icon: 'none',
					duration: 3500
				});
			} finally {
				this.loading = false;
			}
		},

		async loadCategoryList() {
			if (this._loadedCategoryList) return;
			this._loadedCategoryList = true;
			try {
				const res = await this.$get(`/product/category/level/2`, {}, { showLoading: false });
				if (res && (res.success || res.code === 200)) {
					this.dataList = Array.isArray(res.data) ? res.data : [];
				} else {
					this.dataList = [];
				}
			} catch (e) {
				this.dataList = [];
			}
		},
	}
};
</script>

<style scoped lang="scss">
::v-deep .u-cell-box {
	border-radius: 32rpx;
	overflow: hidden;
}

.top-box {
	display: flex;
	flex-direction: column;
	align-items: center;
	margin-top: 40rpx;

	.content {
		display: flex;
		align-items: center;
		gap: 30rpx;

		.item {
			width: 240rpx;
			height: 300rpx;
			border: 1rpx solid #ddd;
			border-radius: 32rpx;
			background-color: #fff;
			display: flex;
			flex-direction: column;
			align-items: center;

			.icon {
				width: 80rpx;
				height: 80rpx;
				background-color: #fff;
				border-radius: 50%;
				margin-top: -40rpx;
				display: flex;
				justify-content: center;
				align-items: center;
				box-shadow: rgba(99, 99, 99, 0.2) 0px 2px 8px 0px;

				image {
					width: 70%;
					height: 70%;
				}
			}

			.title {
				font-size: 24rpx;
				color: #333;
				margin-top: 10rpx;
			}

			.product-list {
				display: flex;
				flex-direction: column;
				gap: 10rpx;
				margin-top: 20rpx;

				.product-item {
					display: flex;
					align-items: center;
					gap: 10rpx;

					image {
						width: 80rpx;
						height: 80rpx;
					}

					.right {
						flex: 1;
						overflow: hidden;
						display: flex;
						flex-direction: column;
						justify-content: center;

						.row {
							height: 12rpx;
							width: 100%;
							background-color: #f0f0f0;
							margin-bottom: 4rpx;

							&:nth-child(2) {
								width: 60%;
							}
						}

						.price {
							font-size: 24rpx;
							color: #333;
						}
					}
				}
			}
		}
	}

	.desc {
		margin-top: 20rpx;
		font-size: 26rpx;
		color: #999;
	}
}
</style>