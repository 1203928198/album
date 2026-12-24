<template>
	<view class="page-container feedback-management">
		<view style="
        padding: 20rpx 30rpx;
        display: flex;
        align-items: center;
        gap: 20rpx;
      ">
			<view style="
          height: 60rpx;
          display: flex;
          align-items: center;
          gap: 20rpx;
          background-color: #f3f3f3;
          border-radius: 100vh;
          padding: 0 20rpx;
          font-size: 24rpx;
          flex: 1;
          color: #666;
        ">
				<u-icon name="search" size="30"></u-icon>
				<input style="flex: 1; overflow: hidden" v-model="searchText" />
				<u-icon name="close" v-if="searchText" size="24" @click="searchText = ''"></u-icon>
			</view>
			<!-- 2026-10 新增：筛选入口，放在「搜索框」和「搜索」按钮之间。
			     外观与店铺页 user.vue 一致（上图标 + 下文字，已选条件时高亮），
			     交互复用其全局筛选弹窗：确定后回填 searchForm 并 reload 列表。 -->
			<view class="search-filter-entry" :class="{ 'search-filter-entry--active': hasActiveFilter }"
				@click="handleSearch">
				<image class="search-filter-entry__icon" :src="filterIconSrc" mode="aspectFit"></image>
				<text class="search-filter-entry__label">筛选</text>
			</view>
			<view>搜索</view>
		</view>
		<view class="tab-bar-row">
			<view class="tab-bar">
				<text :class="{ active: tabIndex === 0 }" @click="tabIndex = 0">综合</text>
				<text :class="{ active: tabIndex === 1 }" @click="tabIndex = 1">上新</text>
				<text :class="{ active: tabIndex === 2 }" @click="tabIndex = 2">价格
				</text>
			</view>
			<image style="width: 30rpx; height: 30rpx" src="https://qaw.wwyxc.xyz/api/files/images/public/filter.png"
				@click="handleSearch"></image>
		</view>
		<!-- 暂停新增转存选项，使用原有转存规则。 -->
		<!-- <ProductTransferOptions v-model="transferOptions" /> -->
		<view class="page-body">
			<local-z-paging ref="paging" v-model="productList" @query="queryList" :fixed="false">
				<ProductList></ProductList>
			</local-z-paging>
		</view>
		<view class="page-footer">
			<view class="footer-toolbar">
				<view class="footer-left">
					<view class="batch-circle-btn" :class="{ active: selectedCount > 0 }" @click="handleBatchToggle">
						<view class="circle-inner">
							<u-icon name="checkbox-mark" color="#267aff" size="14"></u-icon>
						</view>
					</view>
					<view class="select-trigger" @click.stop="showDropdown = true">
						<text>{{ selectedCount }}/{{ currentLimit === -1 ? allProductIds.length : currentLimit }}</text>
						<u-icon name="arrow-down"></u-icon>
					</view>
				</view>
				<view class="buttons">
					<view class="button" @click="handleSynchronization">同步</view>
					<view class="button" :class="{ disabled: selectedCount === 0 }" @click="handleShareSelected">分享选中</view>
				</view>
			</view>
			<view class="safe-area-inset-bottom"></view>
		</view>

		<!-- 规则设置弹窗（原有的修改加价弹窗） -->
		<SettingDialog ref="settingDialog"></SettingDialog>

		<!-- 同步确认弹窗 -->
		<u-modal v-model="showSyncConfirm" :show-cancel-button="true" confirm-text="继续同步" cancel-text="修改加价"
			:show-title="false" @confirm="handleContinueSync" @cancel="handleModifyPrice">
			<view class="sync-confirm-content">
				<view class="confirm-title">同步确认</view>
				<view class="confirm-desc">
					您将同步 {{ selectedCount }} 个商品
				</view>
				<!-- <view class="rule-info" v-if="userRule">
					<view class="info-title">当前规则：{{ userRule.ruleName || '默认规则' }}</view>
					<view class="info-detail">
						<text v-if="userRule.priceMarkupType === 'fixed'">
							加价类型：固定金额
						</text>
						<text v-if="userRule.priceMarkupType === 'ratio'">
							加价类型：比例
						</text>
						<text v-if="userRule.priceMarkupValue">
							加价值：{{ userRule.priceMarkupValue }}
							<span v-if="userRule.priceMarkupType === 'ratio'">%</span>
						</text>
					</view>
				</view> -->
			</view>
		</u-modal>

		<SelectCategoryDialog ref="selectCategoryDialog" :dataList="dataList"></SelectCategoryDialog>
		<SearchProductDialog ref="searchProductDialog" @change="handleSearchDialogChange"
			:show-source="canFilterSource"></SearchProductDialog>
		<EditSpecDialog ref="editSpecDialog"></EditSpecDialog>


		<!-- Vip发布 -->
		<VipRelease ref="vip_release" />

		<!-- 数量选择弹窗 -->
		<u-action-sheet :list="dropdownOptions" v-model="showDropdown" @click="handleDropdownChange"
			:cancel-btn="false"></u-action-sheet>

	</view>
</template>

<script>
import ProductList from "./components/ProductList.vue";
// import ProductTransferOptions from './components/ProductTransferOptions/ProductTransferOptions.vue';
// import { buildTransferOptions } from '@/utils/productBatchOptions.js';
import SynchronizationDialog from "./components/SynchronizationDialog.vue";
import SettingDialog from "./components/SettingDialog.vue";
import LocalZPaging from "@/uni_modules/z-paging/components/z-paging/z-paging.vue";
import VipRelease from "@/components/Vip/release";
import SelectCategoryDialog from "./components/SelectCategoryDialog/SelectCategoryDialog.vue";
// 2026-10 全局化：筛选弹窗改用全局组件（与店铺页 user.vue 同一份实现），
// 不再引用本分包下的旧副本，避免两套弹窗 UI/交互漂移。
import SearchProductDialog from "@/components/SearchProductDialog/SearchProductDialog.vue";
import EditSpecDialog from "./components/EditSpecDialog.vue";
import {
	MAX_BATCH_SHARE_SELECTION,
	saveBatchShareSelection
} from "@/utils/batchShareSelection.js";
import { consumeTimelineTransferPreselect } from "@/utils/productTimeline.js";
// 2026-10 新增：判断"是否本店店主"需要当前登录用户 id，与店铺页 user.vue 使用同一个工具方法，
// 避免各页各写一套读取 storage 的逻辑导致口径漂移。
import { getCurrentUserId } from "@/utils/contact.js";

export default {
	components: {
		// ProductTransferOptions,
		ProductList,
		SynchronizationDialog,
		SettingDialog,
		LocalZPaging,
		VipRelease,
		SelectCategoryDialog,
		SearchProductDialog,
		EditSpecDialog
	},
	data() {
		return {
			productList: [],
			// transferOptions: { codeStrategy: 'copy', visibility: '0', scheduleOption: 'none', customTime: '' },
			dataList: [],
			_loadedCategoryList: false,
			searchText: "",
			tabIndex: 0,
			searchTimer: null,
			searchForm: {
				startTime: "",
				endTime: "",
			},
			// 新增数据
			showSyncConfirm: false, // 同步确认弹窗
			userRule: null, // 用户保存的规则
			isLoadingRule: false,
			pendingSyncData: null, // 等待同步的商品数据
			userId: "",
			_autoSelectAllDone: false,   // 是否已自动全选（仅首次查询成功后执行一次）
			prefillMode: false,
			prefillProductIds: [],
			currentLimit: 100,           // 当前上限（来自下拉框）
			selectedCount: 0,             // 当前已选数量
			selectedProductIds: new Set(), // 已选商品ID集合
			allProductIds: [],            // 所有商品ID列表（按顺序）
			isLoadingAllIds: false,       // 加载中状态
			isAtLimit: false,             // 是否已达上限
			showDropdown: false,          // 下拉框显示状态
			dropdownOptions: [
				{ text: '100', value: 100 },
				{ text: '200', value: 200 },
				{ text: '500', value: 500 },
				{ text: '全部', value: -1 }
			]
		};
	},
	computed: {
		/**
		 * 2026-10 新增：当前访问者是否就是「被转存店铺」的店主。
		 *
		 * <p>判定口径与店铺页 user.vue 的 isOwner 一致：<b>本页 URL 带来的 userId（= 源店铺）</b>
		 * 与当前登录用户 id 相同即为店主。为什么单开一个属性而不直接用 this.isOwner：
		 * 本页没有现成的 isOwner，新增它不会影响其它逻辑，也让"店主/非店主"的判断点集中在一处。</p>
		 *
		 * <p>拿不到 userId（例如被人直接打开本页、没走店铺页的批量转存入口）时按<b>非店主</b>处理，
		 * 即隐藏来源筛选——甲方要求是"非店主隐藏"，没有店主身份依据时不应展示来源。</p>
		 *
		 * <p>当前用户 id 优先现取 getCurrentUserId()，取不到才回退 data 快照，
		 * 避免"进页面时未登录、之后才登录"导致店主被误判成访客。</p>
		 */
		isShopOwner() {
			const ownerId = this.userId ? String(this.userId) : '';
			if (!ownerId) return false;
			const currentId = getCurrentUserId() || uni.getStorageSync('userId') || '';
			return !!currentId && String(currentId) === ownerId;
		},
		/**
		 * 2026-10 新增：本页是否允许使用「来源」筛选（只有店主允许）。
		 * 同时作用于三处，保证"界面不显示 = 参数不生效"：
		 * ① 模板里 SearchProductDialog 的 show-source 属性（界面）；
		 * ② handleSearch / handleSearchDialogChange 对来源字段的剔除（回填）；
		 * ③ hasActiveFilter / buildSearchFormParams 里的参数拼装（请求）。
		 */
		canFilterSource() {
			return this.isShopOwner;
		},
		/**
		 * 筛选入口是否处于“已选条件”状态：日期/来源/标签任意一项有值即高亮，
		 * 与店铺页 user.vue 的 filter-icon--active 同义。
		 * 2026-10 变更：来源一项只在 canFilterSource（店主）时统计，
		 * 否则非店主会看到一个"弹窗里根本没有来源、却因旧来源条件而高亮"的筛选入口。
		 */
		hasActiveFilter() {
			const form = this.searchForm || {};
			const hasList = (value) => Array.isArray(value) && value.length > 0;
			return !!(
				(form.startTime && String(form.startTime).trim()) ||
				(form.endTime && String(form.endTime).trim()) ||
				(this.canFilterSource && hasList(form.sourceList)) ||
				hasList(form.categoryList)
			);
		},
		/** 筛选入口图标：未筛选用灰色图标，已筛选用高亮图标（与店铺页同一套静态图） */
		filterIconSrc() {
			return this.hasActiveFilter ? '/static/icons/filter-active.png' : '/static/icons/filter-gray.png';
		},
		isCheckedAll() {
			return (
				this.productList.length &&
				this.productList.every((item) => item.isChecked)
			);
		},
		checkedProducts() {
			return this.productList.filter((item) => item.isChecked);
		},
		checkedProductIds() {
			return [...this.selectedProductIds];
		},
		totalProductCount() {
			if (this.$refs.paging && typeof this.$refs.paging.total === 'number') {
				return this.$refs.paging.total;
			}
			return this.productList.length || 0;
		},
	},
	watch: {
		tabIndex(newVal, oldVal) {
			if (newVal !== oldVal) {
				this.$refs.paging.reload()
			}
		},
		userId(newVal, oldVal) {
			if (newVal !== oldVal) {
				this.allProductIds = [];
				this.clearSelection();
			}
		},
		searchText(newVal, oldVal) {
			if (this.searchTimer) {
				clearTimeout(this.searchTimer)
			}
			this.searchTimer = setTimeout(() => {
				this.$refs.paging.reload()
			}, 500)
		}
	},
	onShow() {
		// 页面显示时加载用户规则（仅首次）
		if (!this._hasLoadedRule) {
			this.loadUserRule();
		}
		this.loadCategoryList();
	},
	onHide() {
		// 离开页面时清除规则数据和加载标记
		this.userRule = null;
		this._hasLoadedRule = false;
		this._skipLoadRule = true; // 标记下次进入时使用空规则
	},
	onUnload() {
		// 离开页面时清除规则数据和加载标记
		this.userRule = null;
		this._hasLoadedRule = false;
		this._skipLoadRule = true; // 标记下次进入时使用空规则
	},
	async onLoad(query) {
		if (query.userId) {
			this.userId = query.userId;
		}
		if (query.preselect === "1" && this.userId) {
			const selection = consumeTimelineTransferPreselect(this.userId);
			if (selection && selection.productIds.length) {
				this.prefillMode = true;
				this.prefillProductIds = selection.productIds;
				this._autoSelectAllDone = true;
				this.selectedProductIds = new Set(selection.productIds);
				this.selectedCount = selection.productIds.length;
				this.currentLimit = Math.max(this.currentLimit, this.selectedCount);
			}
		}
	},
	methods: {
		handleShareSelected() {
			const productIds = [...this.selectedProductIds];
			if (productIds.length === 0) {
				uni.showToast({ title: '请先选择商品', icon: 'none' });
				return;
			}
			if (productIds.length > MAX_BATCH_SHARE_SELECTION) {
				uni.showToast({
					title: `批量分享最多选择${MAX_BATCH_SHARE_SELECTION}项`,
					icon: 'none'
				});
				return;
			}

			const saved = saveBatchShareSelection({
				userId: this.userId,
				productIds
			});
			if (!saved) {
				uni.showToast({ title: '分享数据准备失败', icon: 'none' });
				return;
			}

			uni.navigateTo({
				url: `/subpages/shop/batchShare/batchShare?userId=${encodeURIComponent(this.userId)}&prefill=1`
			});
		},
		async loadCategoryList() {
			if (this._loadedCategoryList) return;
			this._loadedCategoryList = true;
			try {
				const res = await this.$get(`/product/category/level/2`, {}, {
					showLoading: false
				});
				if (res && (res.success || res.code === 200)) {
					this.dataList = Array.isArray(res.data) ? res.data : [];
				} else {
					this.dataList = [];
				}
			} catch (e) {
				this.dataList = [];
			}
		},
		/**
		 * 计算商品改后价格（用于子组件调用）
		 */
		calculateModifiedPrice(product) {
			try {
				if (!this.userRule) {
					return product.price || product.displayPrice || '0.00';
				}

				const originalPrice = parseFloat(product.price || product.displayPrice || 0);
				let modifiedPrice = originalPrice;
				const rule = this.userRule;

				switch (rule.priceMarkupType) {
					case 'fixed':
						modifiedPrice = originalPrice + parseFloat(rule.priceMarkupValue || 0);
						break;
					case 'ratio':
						const ratio = parseFloat(rule.priceMarkupValue || 0) / 100;
						modifiedPrice = originalPrice * (1 + ratio);
						break;
					case 'uniform':
						modifiedPrice = parseFloat(rule.uniformPriceValue || originalPrice);
						break;
					default:
						modifiedPrice = originalPrice;
				}

				// 处理小数点
				if (rule.roundToTwoDecimal !== false) {
					return modifiedPrice.toFixed(2);
				}

				return modifiedPrice.toString();

			} catch (error) {
				console.error('价格计算错误:', error);
				return (product.price || product.displayPrice || '0.00').toString();
			}
		},
		/**
		 * 加载用户保存的批量转存规则
		 */
		async loadUserRule() {
			try {
				this.isLoadingRule = true;

				// 如果是离开后重新进入，或者首次进入，使用默认空规则而不从后端加载
				// 只有在页面内保存后才从后端加载
				if (this._skipLoadRule || !this._hasLoadedRule) {
					if (this._skipLoadRule) {
						this._skipLoadRule = false;
					}
					this.userRule = this.createDefaultEmptyRule();
					console.log('使用默认空规则');
					return;
				}

				const res = await this.$get('/product/batch/rule/get');
				if (res.code === 200 && res.data) {
					this.userRule = this.formatRuleForFrontend(res.data);
					console.log('加载用户规则成功:', this.userRule);
				} else {
					this.userRule = await this.createDefaultRule();
				}
				// 加载用户商品转存设置并合并
				try {
					const settingsRes = await this.$get('/user/settings/transfer', {}, {
						showLoading: false
					});
					if (settingsRes && settingsRes.data) {
						this.userRule.hideDescPrice = settingsRes.data.hideDescPrice || false;
						this.userRule.autoFillPrice = settingsRes.data.autoFillPrice || false;
						this.userRule.hideContact = settingsRes.data.hideContact || false;
					}
				} catch (e) {
					const local = uni.getStorageSync('product_settings');
					if (local) {
						this.userRule.hideDescPrice = local.hideDescPrice || false;
						this.userRule.autoFillPrice = local.autoFillPrice || false;
						this.userRule.hideContact = local.hideContact || false;
					}
				}
			} catch (error) {
				console.error('加载批量转存规则失败:', error);
				this.userRule = await this.createDefaultRule();
			} finally {
				this.isLoadingRule = false;
			}
		},

		/**
		 * 创建默认规则
		 */
		/**
		 * 创建默认规则
		 */
		async createDefaultRule() {
			const defaultRule = {
				ruleName: '默认规则',

				// 分类和规格策略
				categoryStrategy: '复制好友分类',
				specStrategy: '复制好友规格',
				viewerStrategy: '所有人可见',

				// 价格设置
				priceMarkupType: 'fixed',
				priceMarkupValue: 0,
				uniformPriceValue: 0,

				// 价格选项
				removeOriginalPrice: false,
				removeOfficialPrice: false,
				roundToTwoDecimal: true,

				// 文案规则
				textReplaceRules: '[]',
				textAppendRules: '{}',
				multiPriceRules: '{}',

				// 库存设置
				defaultInventory: 999,
				inventoryAdjustment: 0,

				// 联系方式过滤
				filterContactInfo: false,

				// 价格可见性
				price1VisibleType: 1,
				priceVisibleType: 1,
				price2VisibleType: 1,
				price3VisibleType: 1,
				price4VisibleType: 1,

				// 批发设置
				wholesaleUnit: '件',
				wholesaleUnitQuantity: 1,
				wholesaleMinQuantity: 1,
				wholesalePurchaseType: '单款',

				// 其他设置
				autoFillPrice1: false
			};

			// 保存默认规则到后端
			try {
				const res = await this.$post('/product/batch/rule/save', defaultRule);
				if (res.code === 200) {
					return {
						...defaultRule,
						id: res.data.ruleId
					};
				}
			} catch (e) {
				console.error('创建默认规则失败:', e);
			}

			return defaultRule;
		},

		/**
		 * 创建默认空规则（不保存到后端，仅用于内存中）
		 */
		createDefaultEmptyRule() {
			return {
				ruleName: '默认规则',

				// 分类和规格策略
				categoryStrategy: '复制好友分类',
				specStrategy: '复制好友规格',
				viewerStrategy: '所有人可见',

				// 价格设置
				priceMarkupType: 'fixed',
				priceMarkupValue: 0,
				uniformPriceValue: 0,

				// 价格选项
				removeOriginalPrice: false,
				removeOfficialPrice: false,
				roundToTwoDecimal: true,

				// 文案规则 - 空
				textReplaceRules: '[]',
				textAppendRules: '{}',
				multiPriceRules: '{}',

				// 库存设置
				defaultInventory: 999,
				inventoryAdjustment: 0,

				// 联系方式过滤
				filterContactInfo: false,

				// 价格可见性
				price1VisibleType: 1,
				priceVisibleType: 1,
				price2VisibleType: 1,
				price3VisibleType: 1,
				price4VisibleType: 1,

				// 批发设置
				wholesaleUnit: '件',
				wholesaleUnitQuantity: 1,
				wholesaleMinQuantity: 1,
				wholesalePurchaseType: '单款',

				// 其他设置
				autoFillPrice1: false
			};
		},

		/**
		 * 格式化规则数据，适配前端弹窗
		 */
		/**
		 * 格式化规则数据，适配前端弹窗
		 */
		formatRuleForFrontend(ruleData) {
			if (!ruleData) return null;

			console.log('格式化规则数据:', ruleData);

			let derived = {};
			const rawMultiPriceRules = ruleData.multiPriceRules || '{}';
			if (rawMultiPriceRules && rawMultiPriceRules !== '{}' && rawMultiPriceRules !== '"{}"') {
				try {
					const parsed = JSON.parse(rawMultiPriceRules);
					if (parsed && typeof parsed === 'object') {
						derived.roundToTwoDecimal = parsed.roundToTwo !== undefined ? parsed.roundToTwo : undefined;

						if (parsed.priceMode === 'keep') {
							derived.priceMarkupType = 'keep';
						} else if (parsed.priceMode === 'remove') {
							derived.priceMarkupType = 'remove';
							derived.removeOriginalPrice = parsed.removeOriginalPrice;
							derived.removeOfficialPrice = parsed.removeOfficialPrice;
						} else if (parsed.priceMode === 'change') {
							if (parsed.priceType === 'multi' || parsed.multiPriceConfig) {
								derived.priceMarkupType = 'multi';
							} else if (parsed.priceType === 'uniform') {
								derived.priceMarkupType = 'uniform';
								derived.uniformPriceValue = parsed.amount;
							} else if (parsed.priceType === 'ratio') {
								derived.priceMarkupType = 'ratio';
								const v = Number(parsed.amount || 0);
								derived.priceMarkupValue = parsed.priceMethod === 'subtract' ? -Math.abs(v) : Math.abs(
									v);
							} else if (parsed.priceType === 'fixed') {
								derived.priceMarkupType = 'fixed';
								const v = Number(parsed.amount || 0);
								derived.priceMarkupValue = parsed.priceMethod === 'subtract' ? -Math.abs(v) : Math.abs(
									v);
							}
						}
					}
				} catch (e) { }
			}

			return {
				id: ruleData.id,
				ruleName: ruleData.ruleName || '默认规则',

				// 分类和规格策略
				categoryStrategy: ruleData.categoryStrategy || '复制好友分类',
				specStrategy: ruleData.specStrategy || '复制好友规格',
				viewerStrategy: ruleData.viewerStrategy || '所有人可见',

				// 价格设置
				priceMarkupType: derived.priceMarkupType || ruleData.priceMarkupType || 'fixed',
				priceMarkupValue: derived.priceMarkupValue !== undefined ? derived.priceMarkupValue : (ruleData
					.priceMarkupValue || 0),
				uniformPriceValue: derived.uniformPriceValue !== undefined ? derived.uniformPriceValue : (ruleData
					.uniformPriceValue || 0),

				// 价格选项
				removeOriginalPrice: derived.removeOriginalPrice !== undefined ? derived.removeOriginalPrice : (
					ruleData.removeOriginalPrice || false),
				removeOfficialPrice: derived.removeOfficialPrice !== undefined ? derived.removeOfficialPrice : (
					ruleData.removeOfficialPrice || false),
				roundToTwoDecimal: derived.roundToTwoDecimal !== undefined ? derived.roundToTwoDecimal : (ruleData
					.roundToTwoDecimal !== false),

				// 文案规则
				textReplaceRules: ruleData.textReplaceRules || '[]',
				textAppendRules: ruleData.textAppendRules || '{}',
				multiPriceRules: rawMultiPriceRules || '{}',

				// 库存设置
				defaultInventory: ruleData.defaultInventory || 999,
				inventoryAdjustment: ruleData.inventoryAdjustment || 0,

				// 联系方式过滤
				filterContactInfo: ruleData.filterContactInfo || false,

				// 价格可见性
				price1VisibleType: ruleData.price1VisibleType || 1,
				priceVisibleType: ruleData.priceVisibleType || 1,
				price2VisibleType: ruleData.price2VisibleType || 1,
				price3VisibleType: ruleData.price3VisibleType || 1,
				price4VisibleType: ruleData.price4VisibleType || 1,

				// 批发设置
				wholesaleUnit: ruleData.wholesaleUnit || '件',
				wholesaleUnitQuantity: ruleData.wholesaleUnitQuantity || 1,
				wholesaleMinQuantity: ruleData.wholesaleMinQuantity || 1,
				wholesalePurchaseType: ruleData.wholesalePurchaseType || '单款',

				// 其他设置
				autoFillPrice1: ruleData.autoFillPrice1 || false
			};
		},

		async loadPrefillProducts() {
			if (!this.prefillProductIds.length) return [];
			try {
				const res = await this.$post("/product/batchGetByIds", this.prefillProductIds, {
					showLoading: false
				});
				return res && res.code === 200 && Array.isArray(res.data) ? res.data : [];
			} catch (error) {
				console.error("[batchTransfer] 加载预选商品失败:", error);
				return [];
			}
		},
		/**
		 * 查询商品列表
		 */
		async queryList(pageNo, pageSize) {
			try {
				const params = {
					page: pageNo,
					size: pageSize,
					status: 'published',
					keyword: this.searchText
				}

				this.applySearchFormParams(params);

				if (this.tabIndex === 1) {
					params.sortBy = 'createTime'
					params.sortOrder = 'desc'
				} else if (this.tabIndex === 2) {
					params.sortBy = 'price'
					params.sortOrder = 'asc'
				}

				const res = await this.$get(`/product/user/${this.userId}`, params)

				if (res && res.data.products) {
					let products = res.data.products;

					if (pageNo === 1 && this.prefillMode && this.prefillProductIds.length) {
						const prefillProducts = await this.loadPrefillProducts();
						const prefillIds = new Set(prefillProducts.map((item) => String(item && item.id)).filter((id) => id && id !== 'undefined' && id !== 'null'));
						const regularProducts = products.filter((item) => !prefillIds.has(String(item.id)));
						products = prefillProducts.concat(regularProducts);
					}

					// 自动全选：进入页面默认勾选该店全部商品，分页追加加载的新数据同样自动勾选。
					// 首次加载或追加分页时，先把本页商品同步并入选中集合，
					// 使列表渲染时每一条即处于勾选状态（不依赖渲染后再改列表项的联动刷新）。
					if (!this.prefillMode && (!this._autoSelectAllDone || pageNo > 1)) {
						const newSet = new Set(this.selectedProductIds);
						products.forEach(p => {
							if (p.id != null) newSet.add(String(p.id));
						});
						this.selectedProductIds = newSet;
						this.selectedCount = newSet.size;

						if (!this._autoSelectAllDone) {
							// 首次进入：标记自动全选已完成，并后台补齐全店商品（计数/上限/同步范围=全部）
							this._autoSelectAllDone = true;
							this.fillAllProductsSelection();
						} else if (this.selectedCount > this.currentLimit) {
							// 追加分页：若全量尚未成功补齐，逐步放宽上限，避免误判“已达上限”
							this.currentLimit = this.selectedCount;
							this.updateAtLimitStatus();
						}
					}

					const list = products.map(item => ({
						...item,
						isChecked: this.isProductIdSelected(item.id)
					}))

					this.$refs.paging.complete(list)
				} else {
					this.$refs.paging.complete([])
				}

			} catch (error) {
				console.error('[batchTransfer][queryList] 查询失败:', error)
				this.$refs.paging.complete(false)
				uni.showToast({
					title: error.message || '加载失败',
					icon: 'none'
				})
			}
		},

		/**
		 * 后台拉取该店全部已上架商品并入选中集合：
		 * 保证底部计数与同步范围=全部商品，后续分页加载的数据也自动命中勾选。
		 * 仅在首次查询成功后触发一次；拉取失败不影响已勾选的当前列表。
		 */
		async fillAllProductsSelection() {
			const allIds = await this.fetchAllProductIds();
			if (!Array.isArray(allIds) || !allIds.length) {
				// 全量补选失败不影响自动勾选：后续翻页仍会逐页并入新数据
				console.warn('[batchTransfer] 全量商品补选失败，将依赖分页渐进补选');
				return;
			}
			this.currentLimit = allIds.length;
			this.selectedProductIds = new Set(allIds);
			this.selectedCount = allIds.length;
			this.updateAtLimitStatus();
			this.updateProductListChecked();
		},

		/**
		 * 全选/取消全选
		 */
		clickCheckAll() {
			const flag = !this.isCheckedAll;
			this.productList.forEach((item) => {
				item.isChecked = flag;
			});
		},

		/**
		 * 获取用户所有商品ID列表
		 */
		async fetchAllProductIds() {
			this.isLoadingAllIds = true;
			this.allProductIds = [];
			try {
				const allIds = [];
				const seenIds = new Set();
				let page = 1;
				const pageSize = 20;
				let consecutiveEmptyPages = 0;
				const maxConsecutiveEmptyPages = 2;

				while (true) {
					const res = await this.$get(`/product/user/${this.userId}`, Object.assign({
						page: page,
						size: pageSize,
						status: 'published',
						keyword: this.searchText
					}, this.buildSearchFormParams()), { showLoading: false });

					if (res && res.data && res.data.products) {
						const products = res.data.products;
						if (products.length === 0) {
							consecutiveEmptyPages++;
							if (consecutiveEmptyPages >= maxConsecutiveEmptyPages) {
								break;
							}
						} else {
							consecutiveEmptyPages = 0;
							for (const p of products) {
								const strId = String(p.id);
								if (!seenIds.has(strId)) {
									seenIds.add(strId);
									allIds.push(strId);
								}
							}
							if (products.length < pageSize) {
								break;
							}
						}
					} else {
						break;
					}
					page++;
				}

				this.allProductIds = allIds;
				console.log('fetchAllProductIds 完成, 总数:', allIds.length);
				return allIds;
			} catch (error) {
				console.error('获取所有商品ID失败:', error);
				return [];
			} finally {
				this.isLoadingAllIds = false;
			}
		},

		/**
		 * 点击同步按钮
		 */
		async handleSynchronization() {
			try {
				// 先校验VIP权益，不通过则不继续
				const vipPass = await this.$refs.vip_release.getconfig()
				if (!vipPass) return

				// 1. 验证是否选择商品
				if (this.selectedProductIds.size === 0) {
					uni.showToast({
						title: '请先选择商品',
						icon: 'none'
					})
					return
				}

				// 2. 准备同步数据
				this.pendingSyncData = {
					totalCount: this.selectedProductIds.size
				};

				// 3. 显示同步确认弹窗
				this.showSyncConfirm = true;

			} catch (error) {
				console.error('准备同步失败:', error);
				uni.showToast({
					title: '操作失败',
					icon: 'none'
				})
			}
		},

		/**
		 * 修改加价（弹出现有规则弹窗）
		 */
		async handleModifyPrice() {
			try {
				// 关闭确认弹窗
				this.showSyncConfirm = false;
				this.pendingSyncData = null;

				// 延迟一下，避免弹窗冲突
				setTimeout(async () => {
					// 打开规则设置弹窗
					const result = await this.$refs.settingDialog.open(this.userRule);

					if (result) {
						await this.handleSaveRule(result);
					}
					// 如果用户取消，则不进行任何操作
				}, 300);

			} catch (error) {
				console.error('修改加价失败:', error);
			}
		},

		/**
		 * 继续同步（使用现有规则）
		 */
		async handleContinueSync() {
			try {
				// 关闭确认弹窗
				this.showSyncConfirm = false;

				// 验证是否有规则
				if (!this.userRule) {
					uni.showToast({
						title: '请先设置转存规则',
						icon: 'none'
					});
					return;
				}

				// 使用现有规则进行同步
				await this.executeSyncWithRule(this.userRule);

			} catch (error) {
				console.error('继续同步失败:', error);
			}
		},

		/**
		 * 保存规则
		 */
		async handleSaveRule(newRuleData) {
			try {
				// 显示加载
				uni.showLoading({
					title: '保存规则中...',
					mask: true
				});

				// 1. 保存规则到后端
				const saveResult = await this.saveRuleToBackend(newRuleData);

				if (saveResult) {
					// 2. 更新本地规则
					this.userRule = this.formatRuleForFrontend(saveResult);
					// 3. 标记已经加载过，用于下次离开后进入时判断
					this._hasLoadedRule = true;
				}

			} catch (error) {
				console.error('保存规则失败:', error);
				uni.showToast({
					title: '操作失败',
					icon: 'none'
				});
			}
		},

		/**
		 * 保存规则到后端
		 */
		async saveRuleToBackend(ruleData) {
			try {
				const res = await this.$post('/product/batch/rule/save', ruleData, {
					showLoading: false,
				});

				if (res.code === 200) {
					uni.showToast({
						title: '规则保存成功',
						icon: 'success'
					});

					return {
						...ruleData,
						id: res.data.ruleId
					};
				} else {
					throw new Error(res.message || '保存失败');
				}
			} catch (error) {
				console.error('保存规则失败:', error);
				throw error;
			}
		},

		/**
		 * 使用指定规则执行同步
		 */
		async executeSyncWithRule(rule) {
			try {
				// 验证是否有待同步的商品
				if (this.checkedProductIds.length === 0) {
					uni.showToast({
						title: '没有待同步的商品',
						icon: 'none'
					});
					return;
				}

				// 显示加载提示
				uni.showLoading({
					title: '同步中...',
					mask: true
				});

				console.log('当前规则:', rule);
				console.log('选中商品ID:', this.checkedProductIds);

				// 构建正确的请求参数
				const requestParams = {
					productIds: this.checkedProductIds, // 关键修改：改为 productIds
					// config: Object.assign({}, this.convertRuleToConfig(rule), buildTransferOptions(this.transferOptions))
					config: this.convertRuleToConfig(rule)
				};

				// 如果是使用批量转存规则
				if (rule.id) {
					requestParams.useBatchRule = true;
					requestParams.batchRuleId = rule.id;
				}

				console.log('批量转存请求参数:', requestParams);

				// 调用批量转存API
				const res = await this.$post('/product/transfer/batch', requestParams);

				uni.hideLoading();

				if (res && res.code === 200 && res.data) {
					// 处理成功结果
					const result = res.data;
					const selectedProductIds = [...this.checkedProductIds];
					this.handleBatchTransferResult(result, selectedProductIds);

					// 清空选中状态
					this.productList.forEach(item => {
						item.isChecked = false;
					});

					// 清空待同步数据
					this.pendingSyncData = null;

				} else {
					uni.showToast({
						title: res?.message || '同步失败',
						icon: 'none'
					});
				}

			} catch (error) {
				console.error('执行同步失败:', error);
				uni.hideLoading();
				uni.showToast({
					title: error.message || '同步失败',
					icon: 'none'
				});
			}
		},

		/**
		 * 将规则转换为配置
		 */
		convertRuleToConfig(rule) {
			if (!rule) return {};

			// 解析文本替换规则
			let replaceRules = [];
			try {
				if (rule.textReplaceRules && rule.textReplaceRules !== '[]') {
					replaceRules = JSON.parse(rule.textReplaceRules);
				}
			} catch (e) {
				console.warn('解析替换规则失败:', e);
			}

			// 解析文本追加规则
			let appendRules = null;
			try {
				if (rule.textAppendRules && rule.textAppendRules !== '{}') {
					appendRules = JSON.parse(rule.textAppendRules);
				}
			} catch (e) {
				console.warn('解析追加规则失败:', e);
			}

			return {
				// 价格设置
				priceMarkupType: rule.priceMarkupType || 'fixed',
				priceMarkupValue: rule.priceMarkupValue || 0,
				uniformPriceValue: rule.uniformPriceValue || null,
				multiPriceRules: rule.multiPriceRules || null,
				removeOriginalPrice: rule.removeOriginalPrice || false,
				removeOfficialPrice: rule.removeOfficialPrice || false,
				roundToTwoDecimal: rule.roundToTwoDecimal !== false,

				// 文案规则
				textReplaceRules: replaceRules,
				textAppendRules: appendRules,
				filterContactInfo: rule.filterContactInfo || false,

				// 自定义分类/规格
				customCategories: rule.customCategories || rule.customCategoryList || null,
				customSpecs: rule.customSpecs || rule.customSpecList || null,

				// 可见性设置
				price1VisibleType: rule.price1VisibleType || 1,
				priceVisibleType: rule.priceVisibleType || 1,
				price2VisibleType: rule.price2VisibleType || 1,
				price3VisibleType: rule.price3VisibleType || 1,
				price4VisibleType: rule.price4VisibleType || 1,
				viewerStrategy: rule.viewerStrategy || '所有人可见',

				// 分类和规格策略
				categoryStrategy: rule.categoryStrategy || '复制好友分类',
				specStrategy: rule.specStrategy || '复制好友规格',

				// 库存设置
				defaultInventory: rule.defaultInventory || 999,
				inventoryAdjustment: rule.inventoryAdjustment || 0,

				// 批发设置
				wholesaleUnit: rule.wholesaleUnit || '件',
				wholesaleUnitQuantity: rule.wholesaleUnitQuantity || 1,
				wholesaleMinQuantity: rule.wholesaleMinQuantity || 1,
				wholesalePurchaseType: rule.wholesalePurchaseType || '单款',

				// 其他设置
				autoFillPrice1: rule.autoFillPrice1 || false,

				// 商品转存设置（从用户设置读取）
				hideDescPrice: rule.hideDescPrice || false,
				autoFillPrice: rule.autoFillPrice || false,
				hideContact: rule.hideContact || false
			};
		},

		/**
		 * 处理批量转存结果
		 */
		handleBatchTransferResult(result, selectedProductIds = []) {
			const successCount = result.successCount || 0;
			const failedCount = result.failedCount || 0;
			const idsToRemove = this.getSuccessSourceProductIds(result, selectedProductIds);
			if (idsToRemove.length) {
				this.removeProductsByIds(idsToRemove);
			}

			if (failedCount === 0) {
				uni.showModal({
					title: '✅ 批量转存成功',
					content: `成功转存 ${successCount} 个商品`,
					showCancel: false,
					confirmText: '确定',
					success: () => { }
				});
			} else if (successCount === 0) {
				uni.showModal({
					title: '❌ 批量转存失败',
					content: '所有商品转存失败',
					showCancel: false,
					confirmText: '确定'
				});
			} else {
				uni.showModal({
					title: '⚠️ 部分转存成功',
					content: `成功: ${successCount} 个，失败: ${failedCount} 个`,
					confirmText: '查看详情',
					cancelText: '关闭',
					success: (modalRes) => {
						if (modalRes.confirm) {
							this.showBatchTransferDetails(result);
						}
					}
				});
			}
		},
		getSuccessSourceProductIds(result, selectedProductIds) {
			if (!result) return [];
			if ((result.failedCount || 0) === 0) return selectedProductIds || [];
			const details = Array.isArray(result.details) ? result.details : [];
			return details
				.filter(d => d && d.status === 'success' && d.sourceProductId !== undefined && d.sourceProductId !==
					null)
				.map(d => d.sourceProductId);
		},
		removeProductsByIds(productIds) {
			const ids = (productIds || []).map(v => Number(v)).filter(v => !Number.isNaN(v));
			if (!ids.length) return;
			const idSet = new Set(ids);
			this.productList = (this.productList || []).filter(item => !idSet.has(Number(item.id)));
		},

		/**
		 * 显示批量转存详情
		 */
		showBatchTransferDetails(result) {
			const details = result.details || [];
			let content = '转存详情：\n\n';

			details.forEach((detail, index) => {
				content += `${index + 1}. 商品ID: ${detail.sourceProductId} - `;
				if (detail.status === 'success') {
					content += `✅ 成功`;
					if (detail.newProductId) {
						content += ` (新ID: ${detail.newProductId})`;
					}
				} else {
					content += `❌ 失败: ${detail.error || '未知错误'}`;
				}
				content += '\n';
			});

			uni.showModal({
				title: '转存详情',
				content: content,
				showCancel: false,
				confirmText: '知道了'
			});
		},
		getCategoryFilterValue() {
			const list = this.searchForm && Array.isArray(this.searchForm.categoryList) ? this.searchForm.categoryList : [];
			if (list.length > 0 && list[0] && list[0].id != null)
				return list.map(item => item.id).filter(id => !!id).sort().join(',');
			return "";
		},
		getSourceFilterValue() {
			// 2026-10 变更：非店主（弹窗已隐藏来源）不产生来源参数，即使 searchForm 里残留旧值。
			if (!this.canFilterSource) return "";
			const list = this.searchForm && Array.isArray(this.searchForm.sourceList) ? this.searchForm.sourceList : [];
			if (list.length > 0 && list[0] && (list[0].id != null || list[0].userId != null))
				return list
					.map(item => (item && (item.id != null ? item.id : item.userId)))
					.filter(id => id !== null && id !== undefined && id !== '')
					.sort()
					.join(',');
			return "";
		},
		buildSearchFormParams() {
			const params = {};
			if (this.searchForm && this.searchForm.startTime) params.startTime = this.searchForm.startTime;
			if (this.searchForm && this.searchForm.endTime) params.endTime = this.searchForm.endTime;
			const categoryList = this.getCategoryFilterValue();
			// 2026-10 变更：来源参数只在店主视角下发（getSourceFilterValue 内部已按 canFilterSource 拦截，
			// 这里保持原写法即可；注释是为了说明"非店主不带来源"是有意为之，不是漏改）。
			const sourceList = this.getSourceFilterValue();
			if (categoryList) params.categoryList = categoryList;
			if (sourceList) params.sourceList = sourceList;
			return params;
		},
		applySearchFormParams(params) {
			Object.assign(params, this.buildSearchFormParams());
			return params;
		},
		/**
		 * 2026-10 新增：剔除来源筛选字段，返回新对象（不改入参）。
		 * 非店主时弹窗不展示来源，本页也不允许按来源筛选，故回填前统一清空 sourceList / sourceUserId。
		 * 形参不是对象时按空表单处理，避免异常数据把 undefined 写进 searchForm。
		 */
		stripSourceFilter(form) {
			const source = form && typeof form === 'object' ? form : {};
			return {
				...source,
				sourceList: [],
				sourceUserId: []
			};
		},
		handleSearchDialogChange(form) {
			const raw = form || {};
			// 2026-10 变更：非店主时把来源字段剔掉再回填，保证"界面不显示 = 参数不生效"
			// （buildSearchFormParams -> getSourceFilterValue 也会拦截一次，这里是不让 searchForm 留脏值）。
			const f = this.canFilterSource ? raw : this.stripSourceFilter(raw);
			if (!this.searchForm) {
				this.searchForm = {};
			}
			this.searchForm.startTime = f.startTime || "";
			this.searchForm.endTime = f.endTime || "";
			this.searchForm.sourceList = Array.isArray(f.sourceList) ? f.sourceList : [];
			this.searchForm.categoryList = Array.isArray(f.categoryList) ? f.categoryList : [];
			this.searchForm.sourceUserId = Array.isArray(f.sourceUserId) ? f.sourceUserId : [];
			this.$refs.paging.reload();
		},
		/**
		 * 打开搜索条件对话框
		 */
		handleSearch() {
			// 2026-10 新增：非店主时弹窗已隐藏来源区块，回显前先把旧的来源条件剔除，
			// 保证弹窗里看到的条件与列表实际生效的条件一致；确定后再兜底剔除一次。
			const baseForm = this.canFilterSource ? this.searchForm : this.stripSourceFilter(this.searchForm);
			if (baseForm !== this.searchForm) this.searchForm = baseForm;
			this.$refs.searchProductDialog.open(baseForm).then((res) => {
				if (!res) return;
				Object.assign(this.searchForm, this.canFilterSource ? res : this.stripSourceFilter(res));
				this.$refs.paging.reload();
			});
		},
		handleSelectCount(count) {
			this.showDropdown = false;
			uni.showLoading({ title: '加载中...', mask: true });
			this.handleSelectCountInner(count).finally(() => {
				uni.hideLoading();
			});
		},

		async handleSelectCountInner(count) {
			const allIds = await this.fetchAllProductIds();
			const total = allIds.length;

			if (count === -1) {
				this.currentLimit = total;
			} else {
				this.currentLimit = count;
			}

			if (this.selectedCount >= this.currentLimit) {
				return;
			}

			const newSet = new Set(this.selectedProductIds);
			const needToSelect = this.currentLimit - this.selectedCount;
			let selected = 0;

			for (const id of allIds) {
				if (selected >= needToSelect) break;
				if (!newSet.has(id)) {
					newSet.add(id);
					selected++;
				}
			}

			this.selectedProductIds = newSet;
			this.selectedCount = this.selectedProductIds.size;
			this.updateAtLimitStatus();
			this.updateProductListChecked();
		},

		updateAtLimitStatus() {
			this.isAtLimit = this.selectedCount >= this.currentLimit;
		},

		/**
		 * 判断商品是否已选中：列表接口可能返回数字 id，而选中集合中统一存字符串 id，
		 * 这里双类型匹配，避免已选商品显示为未勾选。
		 */
		isProductIdSelected(productId) {
			return this.selectedProductIds.has(productId) || this.selectedProductIds.has(String(productId));
		},

		updateProductListChecked() {
			this.productList.forEach(item => {
				item.isChecked = this.isProductIdSelected(item.id);
			});
		},

		handleBatchToggle() {
			console.log('handleBatchToggle called, selectedCount:', this.selectedCount, 'currentLimit:', this.currentLimit);
			if (this.selectedCount === 0) {
				console.log('分支1: handleSelectCount');
				this.handleSelectCount(this.currentLimit);
			} else if (this.selectedCount < this.currentLimit) {
				console.log('分支2: fillToLimit');
				this.fillToLimit();
			} else {
				console.log('分支3: clearSelection');
				this.clearSelection();
			}
		},

		fillToLimit() {
			const totalProducts = this.allProductIds.length;
			if (this.selectedCount >= totalProducts) {
				this.clearSelection();
				return;
			}

			uni.showLoading({ title: '加载中...', mask: true });
			this.fetchAllProductIds().then(() => {
				const needToSelect = this.currentLimit - this.selectedCount;
				if (needToSelect <= 0) {
					uni.hideLoading();
					return;
				}
				const newSet = new Set(this.selectedProductIds);
				let selected = 0;

				for (const id of this.allProductIds) {
					if (selected >= needToSelect) break;
					if (!newSet.has(id)) {
						newSet.add(id);
						selected++;
					}
				}

				this.selectedProductIds = newSet;
				this.selectedCount = this.selectedProductIds.size;
				this.updateAtLimitStatus();
				this.updateProductListChecked();
				uni.hideLoading();
			}).catch(() => {
				uni.hideLoading();
			});
		},

		clearSelection() {
			console.log('clearSelection called, selectedProductIds.size:', this.selectedProductIds.size);
			this.selectedProductIds = new Set();
			this.selectedCount = 0;
			this.isAtLimit = false;
			this.updateProductListChecked();
		},

		handleDropdownChange(index) {
			if (index === null || index === undefined) {
				return;
			}
			const option = this.dropdownOptions[index];
			if (option && option.value !== undefined) {
				if (option.value === -1) {
					this.selectAllProducts();
				} else {
					this.handleLimitChange(option.value);
				}
			}
		},

		selectAllProducts() {
			this.showDropdown = false;
			uni.showLoading({ title: '加载中...', mask: true });
			this.fetchAllProductIds().then(() => {
				const uniqueIds = [...new Set(this.allProductIds)];
				this.allProductIds = uniqueIds;
				console.log('去重后商品数量:', uniqueIds.length);
				this.currentLimit = this.allProductIds.length;
				const newSet = new Set(this.allProductIds);
				this.selectedProductIds = newSet;
				this.selectedCount = this.selectedProductIds.size;
				this.updateAtLimitStatus();
				this.updateProductListChecked();
				uni.hideLoading();
			}).catch(() => {
				uni.hideLoading();
				uni.showToast({ title: '加载失败', icon: 'none' });
			});
		},

		handleLimitChange(newLimit) {
			this.showDropdown = false;

			if (newLimit === -1) {
				newLimit = this.allProductIds.length;
			}

			const oldLimit = this.currentLimit;
			this.currentLimit = newLimit;

			if (this.selectedCount > newLimit) {
				this.smartTrim(newLimit);
			}

			this.updateAtLimitStatus();
		},

		smartTrim(newLimit) {
			const idsToKeep = new Set(this.allProductIds.slice(0, newLimit));
			const newSelected = new Set();

			for (const id of this.selectedProductIds) {
				if (idsToKeep.has(id)) {
					newSelected.add(id);
				}
			}

			this.selectedProductIds = newSelected;
			this.selectedCount = this.selectedProductIds.size;
			this.updateProductListChecked();
		},

		toggleProductSelection(productId) {
			if (this.isProductIdSelected(productId)) {
				this.removeProductSelection(productId);
			} else {
				this.addProductSelection(productId);
			}
		},

		addProductSelection(productId) {
			if (this.selectedCount >= this.currentLimit) {
				uni.showToast({
					title: '已达上限',
					icon: 'none'
				});
				return;
			}
			const strId = String(productId);
			console.log('addProductSelection:', productId, typeof productId, '->', strId, typeof strId);
			console.log('selectedProductIds has?', this.selectedProductIds.has(strId));
			const newSet = new Set(this.selectedProductIds);
			newSet.add(strId);
			this.selectedProductIds = newSet;
			this.selectedCount = this.selectedProductIds.size;
			this.updateAtLimitStatus();
			this.updateProductListChecked();
		},

		removeProductSelection(productId) {
			const newSet = new Set(this.selectedProductIds);
			newSet.delete(productId);
			newSet.delete(String(productId));
			this.selectedProductIds = newSet;
			this.selectedCount = this.selectedProductIds.size;
			this.updateAtLimitStatus();
			this.updateProductListChecked();
		},
	},
	provide() {
		return {
			root: this,
			calculatePrice: this.calculateModifiedPrice
		};
	},
};
</script>

<style scoped lang="scss">

/* 2026-10 新增：筛选入口（与店铺页 user.vue 同款，上图标 + 下文字），固定在搜索框左侧 */
.search-filter-entry {
	width: 62rpx;
	flex-shrink: 0;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	gap: 4rpx;
	color: #30343b;
}

.search-filter-entry__icon {
	width: 32rpx;
	height: 32rpx;
	display: block;
}

.search-filter-entry__label {
	font-size: 20rpx;
	line-height: 24rpx;
	color: #30343b;
	white-space: nowrap;
}

/* 已选筛选条件：文字高亮，提示当前列表被过滤过 */
.search-filter-entry--active .search-filter-entry__label {
	color: #11c784;
	font-weight: 500;
}

.page-container {
	/*
	 * 2026-10 修复（H5 底部按钮被截断）：
	 * H5 端 uni-page-head 会占据 44px 的布局高度，页面容器位于导航栏下方。
	 * 如果这里继续使用 100vh，容器会在导航栏下方再撑满一整屏，
	 * 底部 footer（同步 / 分享选中）被推出视口，只剩顶部一小截可见。
	 *
	 * --window-top / --window-bottom 由 uni-app 注入，分别表示顶部导航栏和
	 * 底部 tabbar 的占位高度；H5 下实测为 44px / 0px。变量未注入时回退 0px，
	 * 保证原生端仍按整屏高度布局。
	 */
	height: calc(100vh - var(--window-top, 0px) - var(--window-bottom, 0px));
	display: flex;
	flex-direction: column;

	.page-header {
		padding: 0 30rpx;
	}

	.page-body {
		flex: 1;
		overflow: hidden;
	}

	.page-footer {
		padding: 0 30rpx;
		border-top: 1px solid #eee;

		.safe-area-inset-bottom {
			height: env(safe-area-inset-bottom);
		}
	}
}

.footer-toolbar {
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 10rpx 0;

	.footer-left {
		display: flex;
		align-items: center;
		gap: 16rpx;
	}

	.batch-circle-btn {
		width: 48rpx;
		height: 48rpx;
		border-radius: 50%;
		border: 4rpx solid #d0d0d0;
		display: flex;
		align-items: center;
		justify-content: center;
		transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
		background-color: #fff;
		box-sizing: border-box;

		.circle-inner {
			width: 0;
			height: 0;
			border-radius: 50%;
			transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
		}

		.checkmark {
			position: absolute;
			width: 20rpx;
			height: 20rpx;
			opacity: 0;
			transform: scale(0.5);
			transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1);
		}

		&.active {
			border-color: #267aff;
			background-color: #267aff;
			box-shadow: 0 4rpx 12rpx rgba(38, 122, 255, 0.35);

			.circle-inner {
				width: 100%;
				height: 100%;
				background-color: #fff;
				transform: scale(0);
			}

			.checkmark {
				opacity: 1;
				transform: scale(1);
			}
		}

		&:active {
			transform: scale(0.92);
		}

		&:not(.active):hover {
			border-color: #267aff;
		}
	}

	.select-trigger {
		display: flex;
		align-items: center;
		gap: 8rpx;
		padding: 10rpx 20rpx;
		background-color: #f3f3f3;
		border-radius: 30rpx;
		font-size: 24rpx;
		color: #333;
	}

	.buttons {
		display: flex;

		.button {
			display: flex;
			align-items: center;
			justify-content: center;
			flex: 1;
			overflow: hidden;
			height: 80rpx;
			border: 1px solid #45a3fd;
			width: 250rpx;

			&:nth-child(1) {
				background-color: #fff;
				color: #45a3fd;
				border-radius: 80rpx 0 0 80rpx;
			}

			&:nth-child(2) {
				background-color: #45a3fd;
				color: #fff;
				border-radius: 0 80rpx 80rpx 0;
			}

			&.disabled {
				opacity: 0.5;
			}
		}
	}
}

.tab-bar-row {
	display: flex;
	flex-direction: row;
	align-items: center;
	justify-content: space-between;
	padding: 26rpx 30rpx 30rpx 30rpx;

	.tab-bar {
		display: flex;
		align-items: center;
		font-size: 24rpx;

		.updownarrow {
			width: 16rpx;
			height: 16rpx;
			margin-left: 10rpx;
		}

		text {
			margin-right: 40rpx;
			color: #999;

			&.active {
				color: #267aff;
			}
		}
	}
}

/* 同步确认弹窗样式 */
.sync-confirm-content {
	padding: 30rpx;
	text-align: center;

	.confirm-title {
		font-size: 36rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 20rpx;
	}

	.confirm-desc {
		font-size: 28rpx;
		color: #666;
		margin-bottom: 30rpx;
	}

	.rule-info {
		background-color: #f8f9fa;
		border-radius: 16rpx;
		padding: 20rpx;
		text-align: left;

		.info-title {
			font-size: 28rpx;
			color: #333;
			font-weight: 500;
			margin-bottom: 10rpx;
		}

		.info-detail {
			font-size: 24rpx;
			color: #666;
			line-height: 1.6;
		}
	}
}

@import "@/style/product-management.scss";
</style>
