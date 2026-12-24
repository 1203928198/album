<template>
	<u-popup v-model="show" mode="bottom" closeable @close="onClose">
		<view style="padding: 20rpx 30rpx" @click="closeDropdowns">
			<u-tabs :list="tabList" :is-scroll="false" :current="currentTab" @change="onChangeTab"
				:show-bar="false"></u-tabs>
			<view class="setting-list" v-if="currentTab === 0">
				<u-cell-group>
					<u-cell-item title="文案" :arrow="true" @click="clickOfficial" :label="textRuleSummary"></u-cell-item>
					<u-cell-item title="标签类型" :arrow="false" :label="hasCustomCategory(selectItem.value) ? '分类' : ''">
						<view class="tagRight" @click.stop="openTag">
							{{selectItem.title}}
							<u-icon name="arrow-down" size="28"></u-icon>
							<view class="list" @click.stop v-if="tagShow">
								<view class="listItem" v-for="i in optionListData" :key="i.title"
									@click.stop="changeType(i)">
									{{i.title}}<uni-icons :type="i.value==selectItem.value?'checkmarkempty':''"
										size="12"></uni-icons>
								</view>
							</view>
						</view>
						<view class="customerTag" v-if="hasCustomCategory(selectItem.value)">
							<text>{{selectedCategoryCount > 0 ? '已选' + selectedCategoryCount + '个分类' : ''}}</text>
							<view class="addTag" @click="handleSettingCategory">
								分类 <uni-icons type="plusempty" size="10"></uni-icons>
							</view>
						</view>
					</u-cell-item>
					<u-cell-item title="商品规格" :arrow="false">
						<view class="tagRight" @click.stop="openGoods">
							{{goodsSelectItem.title}}
							<u-icon name="arrow-down" size="28"></u-icon>
							<view class="list" @click.stop v-if="goodsShow">
								<view class="listItem" v-for="i in availableGoodsOptions" :key="i.title"
									@click.stop="changeGoods(i)">
									{{i.title}}<uni-icons :type="i.value==goodsSelectItem.value?'checkmarkempty':''"
										size="12"></uni-icons>
								</view>
							</view>
						</view>
					</u-cell-item>
					<u-cell-item title="是否可见" :arrow="false">
						<view class="new-form-item" @click="showViewerPicker = true">
							<view class="body">
								<view class="content" style="text-align: right">
									<text v-if="!viewerStrategy" style="color: #666"> 请选择 </text>
									{{ viewerStrategy }}
									<u-icon class="arrow-right" name="arrow-right"></u-icon>
								</view>
							</view>
						</view>
					</u-cell-item>
				</u-cell-group>
			</view>

			<view class="setting-list" v-if="currentTab === 1">
				<view style="padding: 20rpx 30rpx">
					<view class="price-setting">
						<u-subsection :list="priceModeList" :current="priceModeIndex"
							@change="handleChangePriceMode"></u-subsection>
						<view class="tip" v-if="priceModeIndex===1">
							<text>*</text>
							<text>转发时，保留好友所有的商价（含文案价）</text>
						</view>
						<view class="tip" v-if="priceModeIndex===2">
							<u-checkbox v-model="removeOriginalPrice">去掉好友已填价格</u-checkbox>
							<u-checkbox v-model="removeOfficialPrice">去掉好友文案原价</u-checkbox>
						</view>
						<view class="price-type" v-if="priceModeIndex===0">
							<view class="type-title">改价类型</view>
							<u-subsection :list="priceTypeList" :current="priceTypeIndex"
								@change="handleChangePriceType"></u-subsection>
						</view>
						<view class="price-method" v-if="priceModeIndex===0 && [0,1].includes(priceTypeIndex)">
							<view class="method-title">改价方式</view>
							<u-subsection :list="priceMethodList" :current="priceMethodIndex"
								@change="handleChangePriceMethod"></u-subsection>
						</view>
						<view class="price-options" v-if="priceModeIndex===0 && [0,1,3].includes(priceTypeIndex)">
							<u-checkbox v-model="roundToTwoDecimal">去掉小数点后两位</u-checkbox>
						</view>
						<view class="price-options" v-if="priceModeIndex===0 && priceTypeIndex===2">
							<text>*</text>
							<text>转发时，多给组商设置统一价格</text>
						</view>
						<view class="price-input" v-if="priceModeIndex===0 && priceTypeIndex===0">
							<text>￥</text> <u-input prefixIcon="rmb" class="myInput"
								prefixIconStyle="font-size: 22px;color: #909399;flex:1" v-model="fixedAmount"
								type="number" placeholder="请填写金额（选填）" @blur="handleFixedAmountBlur"></u-input>
						</view>
						<view class="price-input" v-if="priceModeIndex===0 && priceTypeIndex===1">
							<u-input prefixIcon="rmb" class="myInput"
								prefixIconStyle="font-size: 22px;color: #909399;flex:1" v-model="ratioAmount"
								type="number" placeholder="请填写比例（选填）" @blur="handleRatioAmountBlur"></u-input>
							<text>%</text>
						</view>
						<view class="price-input" v-if="priceModeIndex===0 && priceTypeIndex===2">
							<text>￥</text><u-input prefixIcon="rmb" class="myInput"
								prefixIconStyle="font-size: 22px;color: #909399;flex:1" v-model="uniformAmount"
								type="number" placeholder="请填写统一价（选填）" @blur="handleUniformAmountBlur"></u-input>
						</view>
						<view class="price-setting" v-if="priceModeIndex===0 && priceTypeIndex===3"
							@click="toSettingPrice">
							<text>多价格</text>
							<view class="rightBox">
								<text class="setting">设置</text>
								<uni-icons type="right" size="17" style="color: #afafaf;"></uni-icons>

							</view>
						</view>
					</view>
				</view>
			</view>
		</view>
		<view class="safe-area-inset-bottom">
			<u-button type="primary" @click="handleSubmit">完成</u-button>
		</view>
		<u-select v-model="showViewerPicker" :list="viewers" @confirm="confirmViewerPicker"></u-select>
	</u-popup>
</template>

<script>
	export default {
		inject: ["root"],
		computed: {
			availableGoodsOptions() {
				// 保留完整策略用于历史配置回显，只屏蔽自定义规格入口。
				return this.goodsOptionListData.filter(item => item.value !== '自定义规格');
			},
			selectedCategoryCount() {
				try {
					const list = JSON.parse(this.ruleData?.customCategoryList || '[]');
					return Array.isArray(list) ? list.length : 0;
				} catch (e) {
					return 0;
				}
			},
			selectedSpecCount() {
				try {
					const list = JSON.parse(this.ruleData?.customSpecList || '[]');
					return Array.isArray(list) ? list.length : 0;
				} catch (e) {
					return 0;
				}
			},
			previewTextShort() {
				if (!this.previewText) return '未设置';
				const text = this.previewText.replace(/\n/g, ' ');
				return text.length > 20 ? text.substring(0, 20) + '...' : text;
			},
			textRuleSummary() {
				const textData = this.textRuleData || this.ruleData;
				const hasTextReplaceRules = textData?.textReplaceRules && textData.textReplaceRules !== '[]';
				const hasTextAppendRules = textData?.textAppendRules && textData.textAppendRules !== '{}';
				if (!hasTextReplaceRules && !hasTextAppendRules) return '';

				const ruleNames = [];

				try {
					const replaceRules = JSON.parse(textData?.textReplaceRules || '[]');
					if (Array.isArray(replaceRules) && replaceRules.length > 0) {
						if (replaceRules.length === 1 && replaceRules[0].originalText === '.*') {
							ruleNames.push('全文替换');
						} else {
							ruleNames.push('关键词替换');
						}
					}
				} catch (e) {
					console.warn('解析替换规则失败:', e);
				}

				try {
					const appendRules = JSON.parse(textData?.textAppendRules || '{}');
					if (appendRules && appendRules.appendText && appendRules.appendText.trim()) {
						const positionText = appendRules.position === 'begin' ? '文首追加' : '文末追加';
						ruleNames.push(positionText);
					}
				} catch (e) {
					console.warn('解析追加规则失败:', e);
				}

				if (ruleNames.length === 0) return '';
				return '标题 ' + ruleNames.join('、');
			}
		},
		data() {
			return {
				show: false,
				showViewerPicker: false,
				_resolve: null,
				_hasResolved: false,
				// 弹窗接收的数据
				ruleData: null,
				// 界面显示数据
				viewerStrategy: "所有人可见",
				tabList: [{
						name: "基础设置",
					},
					{
						name: "价格设置",
					},
				],
				currentTab: 0,
				tagShow: false,
				goodsShow: false,
				selectItem: {
					title: "自定义分类",
					value: "自定义分类"
				},
				optionListData: [{
						title: '自定义分类',
						value: '自定义分类'
					},
					{
						title: '复制好友分类',
						value: '复制好友分类'
					},
					{
						title: '复制好友一二级分类',
						value: '复制好友一二级分类'
					}
				],
				goodsSelectItem: {
					title: "复制好友规格",
					value: "复制好友规格"
				},
				goodsOptionListData: [{
					title: '自定义规格',
					value: '自定义规格'
				}, {
					title: '复制好友规格',
					value: '复制好友规格'
				}, {
					title: '复制好友规格和自定义规格',
					value: '复制好友规格和自定义规格'
				}],
				viewers: [{
						label: "所有人可见",
						value: "所有人可见",
					},
					{
						label: "好友可见",
						value: "好友可见",
					},
					{
						label: "仅自己可见",
						value: "仅自己可见",
					},
				],
				// 价格设置相关
				priceModeList: ['改价', '保留原样', '去掉原价'],
				priceTypeList: ['金额', '比例', '统一价', '多价格'],
				priceMethodList: ['加价', '减价'],
				priceModeIndex: 0, // 0-改价, 1-保留原样, 2-去掉原价
				priceTypeIndex: 0, // 0-金额, 1-比例, 2-统一价, 3-多价格
				priceMethodIndex: 0, // 0-加价, 1-减价
				// 价格输入值
				fixedAmount: '',
				ratioAmount: '',
				uniformAmount: '',
				// 选项
				removeOriginalPrice: false,
				removeOfficialPrice: false,
				roundToTwoDecimal: true,
				textRuleData: null, // 存储文案设置数据
				multiPriceData: null, // 存储多价格设置数据
				previewText: '', // 预览文案
				hasTextRuleModified: false, // 标记文案是否被修改并保存
			};
		},
		methods: {
			open(ruleData) {
				console.log('弹窗接收的ruleData:', ruleData);

				this._hasResolved = false;

				const cloned = ruleData ? { ...ruleData } : {};
				this.ruleData = this.normalizeRuleData(cloned);

				// 保留本地数据（如果之前有编辑过）
				// this.textRuleData = null;
				// this.multiPriceData = null;
				// this.hasTextRuleModified = false;

				// 初始化预览文案
				this.previewText = this.generatePreviewText(this.ruleData);

				// 初始化弹窗显示
				this.initFromRuleData(this.ruleData);

				this.currentTab = 0;
				this.tagShow = false;
				this.goodsShow = false;
				this.showViewerPicker = false;
				this.show = true;

				// 返回Promise以便调用者可以等待结果
				return new Promise((resolve) => {
					this._resolve = resolve;
				});
			},

			onClose() {
				this.finalize(null);
			},

			finalize(result) {
				if (this._hasResolved) return;
				this._hasResolved = true;

				this.show = false;
				this.tagShow = false;
				this.goodsShow = false;
				this.showViewerPicker = false;

				const resolve = this._resolve;
				this._resolve = null;
				if (resolve) resolve(result);
			},

			closeDropdowns() {
				this.tagShow = false;
				this.goodsShow = false;
			},

			normalizeRuleData(ruleData) {
				const normalized = ruleData || {};

				normalized.textReplaceRules = this.normalizeJsonString(normalized.textReplaceRules, '[]');
				normalized.textAppendRules = this.normalizeJsonString(normalized.textAppendRules, '{}');
				normalized.multiPriceRules = this.normalizeJsonString(normalized.multiPriceRules, '{}');
				normalized.customCategoryList = this.normalizeJsonString(normalized.customCategoryList, '[]');
				normalized.customSpecList = this.normalizeJsonString(normalized.customSpecList, '[]');

				if (normalized.priceMarkupValue !== undefined && normalized.priceMarkupValue !== null) {
					const v = Number(normalized.priceMarkupValue);
					normalized.priceMarkupValue = Number.isFinite(v) ? v : 0;
				}
				if (normalized.uniformPriceValue !== undefined && normalized.uniformPriceValue !== null) {
					const v = Number(normalized.uniformPriceValue);
					normalized.uniformPriceValue = Number.isFinite(v) ? v : 0;
				}

				return normalized;
			},

			normalizeJsonString(value, fallback) {
				if (typeof value !== 'string') return fallback;
				let v = value.trim();
				if (!v) return fallback;

				for (let i = 0; i < 2; i++) {
					if (v === 'null' || v === 'undefined') return fallback;
					if (!(v.startsWith('"') && v.endsWith('"'))) break;
					try {
						const parsed = JSON.parse(v);
						if (typeof parsed === 'string') {
							v = parsed.trim();
							continue;
						}
						break;
					} catch (e) {
						break;
					}
				}

				return v || fallback;
			},

			normalizeCategoryStrategy(value) {
				if (!value) return value;
				const map = {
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
				return map[value] || value;
			},

			normalizeSpecStrategy(value) {
				if (!value) return value;
				const map = {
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
				return map[value] || value;
			},

			hasCustomSpec(strategy) {
				if (!strategy) return false;
				const normalized = this.normalizeSpecStrategy(strategy);
				return normalized === '自定义规格' || normalized === '复制好友规格和自定义规格';
			},

			hasCustomCategory(strategy) {
				if (!strategy) return false;
				const normalized = this.normalizeCategoryStrategy(strategy);
				return normalized === '自定义分类' || normalized === '复制好友分类和自定义分类';
			},

			// 根据规则数据初始化弹窗显示
			initFromRuleData(ruleData) {
				if (!ruleData) {
					ruleData = {};
				}

				console.log('初始化弹窗数据，规则数据:', ruleData);

				// 1. 设置分类策略
				const normalizedCategoryStrategy = this.normalizeCategoryStrategy(ruleData.categoryStrategy);

				const categoryItem = normalizedCategoryStrategy
					? this.optionListData.find(item => item.value === normalizedCategoryStrategy)
					: null;
				this.selectItem = categoryItem || this.optionListData[1];

				// 2. 设置规格策略
				const normalizedSpecStrategy = this.normalizeSpecStrategy(ruleData.specStrategy);

				const specItem = normalizedSpecStrategy
					? this.goodsOptionListData.find(item => item.value === normalizedSpecStrategy)
					: null;
				this.goodsSelectItem = specItem || this.goodsOptionListData[1];

				// 3. 设置可见性策略
				if (ruleData.viewerStrategy) {
					this.viewerStrategy = ruleData.viewerStrategy;
				} else {
					this.viewerStrategy = '所有人可见';
				}

				// 4. 初始化价格设置 - 使用新的方法
				this.initPriceSettingsFromRuleData(ruleData);

				// 5. 初始化文案数据（用于弹窗内多次打开时保持数据）
				// 如果 textRuleData 已存在（之前编辑过），不要覆盖
				if (!this.textRuleData) {
					const hasTextReplaceRules = ruleData.textReplaceRules && ruleData.textReplaceRules !== '[]';
					const hasTextAppendRules = ruleData.textAppendRules && ruleData.textAppendRules !== '{}';
					if (hasTextReplaceRules || hasTextAppendRules) {
						this.textRuleData = {
							textReplaceRules: ruleData.textReplaceRules || '[]',
							textAppendRules: ruleData.textAppendRules || '{}'
						};
					}
				}

				// 6. 初始化多价格数据（用于弹窗内多次打开时保持数据）
				// 如果 multiPriceData 已存在（之前编辑过），不要覆盖
				if (!this.multiPriceData) {
					if (ruleData.multiPriceRules && ruleData.multiPriceRules !== '{}') {
						this.multiPriceData = {
							multiPriceRules: ruleData.multiPriceRules
						};
					}
				}

				// 7. 设置价格选项
				if (ruleData.removeOriginalPrice !== undefined) {
					this.removeOriginalPrice = ruleData.removeOriginalPrice;
				}
				if (ruleData.removeOfficialPrice !== undefined) {
					this.removeOfficialPrice = ruleData.removeOfficialPrice;
				}
				if (ruleData.roundToTwoDecimal !== undefined) {
					this.roundToTwoDecimal = ruleData.roundToTwoDecimal;
				} else {
					this.roundToTwoDecimal = true; // 默认值
				}
			},
			// 新增：更简单的价格设置初始化方法
			initPriceSettingsFromRuleData(ruleData) {
				console.log('初始化价格设置，规则数据:', ruleData);

				// 重置所有值
				this.fixedAmount = '';
				this.ratioAmount = '';
				this.uniformAmount = '';
				this.priceModeIndex = 0;
				this.priceTypeIndex = 0;
				this.priceMethodIndex = 0;

				// 重置选项
				this.removeOriginalPrice = false;
				this.removeOfficialPrice = false;
				this.roundToTwoDecimal = true;

				// 首先检查 multiPriceRules
				if (ruleData.multiPriceRules && ruleData.multiPriceRules !== '{}') {
					try {
						const multiPrice = JSON.parse(ruleData.multiPriceRules);
						console.log('发现multiPriceRules:', multiPrice);

						// 设置价格模式
						if (multiPrice.priceMode === 'keep') {
							this.priceModeIndex = 1;
						} else if (multiPrice.priceMode === 'remove') {
							this.priceModeIndex = 2;
						}

						const hasMultiConfig = !!(multiPrice && multiPrice.multiPriceConfig && multiPrice.multiPriceConfig.calculations);

						if (hasMultiConfig || ruleData.priceMarkupType === 'multi' || multiPrice.priceType === 'multi') {
							this.priceTypeIndex = 3;
						} else if (multiPrice.priceType === 'fixed') {
							this.priceTypeIndex = 0;
							if (multiPrice.amount) {
								this.fixedAmount = multiPrice.amount.toString();
							}
						} else if (multiPrice.priceType === 'ratio') {
							this.priceTypeIndex = 1;
							if (multiPrice.amount) {
								this.ratioAmount = multiPrice.amount.toString();
							}
						} else if (multiPrice.priceType === 'uniform') {
							this.priceTypeIndex = 2;
							if (multiPrice.amount) {
								this.uniformAmount = multiPrice.amount.toString();
							}
						} else {
							this.initSimplePriceSettings(ruleData);
							return;
						}

						// 设置价格方法
						if (multiPrice.priceMethod === 'subtract') {
							this.priceMethodIndex = 1;
						}

						// 设置选项
						if (multiPrice.removeOriginalPrice !== undefined) {
							this.removeOriginalPrice = multiPrice.removeOriginalPrice;
						}
						if (multiPrice.removeOfficialPrice !== undefined) {
							this.removeOfficialPrice = multiPrice.removeOfficialPrice;
						}
						if (multiPrice.roundToTwo !== undefined) {
							this.roundToTwoDecimal = multiPrice.roundToTwo;
						}
					} catch (e) {
						console.error('解析multiPriceRules失败，尝试普通规则:', e);
						this.initSimplePriceSettings(ruleData);
					}
				} else {
					// 使用普通价格设置
					this.initSimplePriceSettings(ruleData);
				}

				console.log('初始化后的价格设置:', {
					priceModeIndex: this.priceModeIndex,
					priceTypeIndex: this.priceTypeIndex,
					priceMethodIndex: this.priceMethodIndex,
					fixedAmount: this.fixedAmount,
					ratioAmount: this.ratioAmount,
					uniformAmount: this.uniformAmount
				});
			},

			parseMultiPriceRules(multiPriceRules) {
				if (!multiPriceRules || multiPriceRules === '{}') {
					return;
				}

				try {
					const multiPrice = JSON.parse(multiPriceRules);
					console.log('解析multiPriceRules:', multiPrice);

					// 设置价格模式
					if (multiPrice.priceMode === 'keep') {
						this.priceModeIndex = 1;
					} else if (multiPrice.priceMode === 'remove') {
						this.priceModeIndex = 2;
					}

					// 设置价格类型
					if (multiPrice.priceType === 'ratio') {
						this.priceTypeIndex = 1;
						if (multiPrice.amount) {
							this.ratioAmount = multiPrice.amount.toString();
						}
					} else if (multiPrice.priceType === 'uniform') {
						this.priceTypeIndex = 2;
						if (multiPrice.amount) {
							this.uniformAmount = multiPrice.amount.toString();
						}
					}

					// 设置价格方法
					if (multiPrice.priceMethod === 'subtract') {
						this.priceMethodIndex = 1;
					}

					// 设置选项
					if (multiPrice.removeOriginalPrice !== undefined) {
						this.removeOriginalPrice = multiPrice.removeOriginalPrice;
					}
					if (multiPrice.removeOfficialPrice !== undefined) {
						this.removeOfficialPrice = multiPrice.removeOfficialPrice;
					}
					if (multiPrice.roundToTwo !== undefined) {
						this.roundToTwoDecimal = multiPrice.roundToTwo;
					}

				} catch (e) {
					console.error('解析multiPriceRules失败:', e);
				}
			},

			// 初始化价格设置（重点修复）
			initPriceSettings(ruleData) {
				// 首先重置所有值
				this.fixedAmount = '';
				this.ratioAmount = '';
				this.uniformAmount = '';
				this.priceModeIndex = 0;
				this.priceTypeIndex = 0;
				this.priceMethodIndex = 0;

				// 检查是否有multi_price_rules
				if (ruleData.multiPriceRules && ruleData.multiPriceRules !== '{}') {
					try {
						const multiPrice = JSON.parse(ruleData.multiPriceRules);
						console.log('解析multiPriceRules:', multiPrice);

						// 根据priceMode设置priceModeIndex
						if (multiPrice.priceMode === 'change') {
							this.priceModeIndex = 0;
						} else if (multiPrice.priceMode === 'keep') {
							this.priceModeIndex = 1;
						} else if (multiPrice.priceMode === 'remove') {
							this.priceModeIndex = 2;
							// 设置去掉原价选项
							if (multiPrice.removeOriginalPrice !== undefined) {
								this.removeOriginalPrice = multiPrice.removeOriginalPrice;
							}
							if (multiPrice.removeOfficialPrice !== undefined) {
								this.removeOfficialPrice = multiPrice.removeOfficialPrice;
							}
						}

						// 根据priceType设置priceTypeIndex
						if (multiPrice.priceType === 'fixed') {
							this.priceTypeIndex = 0;
						} else if (multiPrice.priceType === 'ratio') {
							this.priceTypeIndex = 1;
						} else if (multiPrice.priceType === 'uniform') {
							this.priceTypeIndex = 2;
						} else if (multiPrice.priceType === 'multi') {
							this.priceTypeIndex = 3;
						}

						// 根据priceMethod设置priceMethodIndex
						if (multiPrice.priceMethod === 'add') {
							this.priceMethodIndex = 0;
						} else if (multiPrice.priceMethod === 'subtract') {
							this.priceMethodIndex = 1;
						}

						// 设置金额值
						if (multiPrice.amount) {
							if (this.priceTypeIndex === 0) {
								this.fixedAmount = multiPrice.amount.toString();
							} else if (this.priceTypeIndex === 1) {
								this.ratioAmount = multiPrice.amount.toString();
							} else if (this.priceTypeIndex === 2) {
								this.uniformAmount = multiPrice.amount.toString();
							}
						}

						// 设置选项
						if (multiPrice.roundToTwo !== undefined) {
							this.roundToTwoDecimal = multiPrice.roundToTwo;
						}

					} catch (e) {
						console.error('解析multiPriceRules失败:', e);
						// 解析失败，使用普通价格设置
						this.initSimplePriceSettings(ruleData);
					}
				} else {
					// 没有multi_price_rules，使用普通价格设置
					this.initSimplePriceSettings(ruleData);
				}

				console.log('初始化后的价格设置:', {
					priceModeIndex: this.priceModeIndex,
					priceTypeIndex: this.priceTypeIndex,
					priceMethodIndex: this.priceMethodIndex,
					fixedAmount: this.fixedAmount,
					ratioAmount: this.ratioAmount,
					uniformAmount: this.uniformAmount
				});
			},

			// 初始化简单价格设置（从priceMarkupType和priceMarkupValue）
			initSimplePriceSettings(ruleData) {
				console.log('使用简单价格设置:', ruleData);

				if (ruleData.multiPriceRules && ruleData.multiPriceRules !== '{}') {
					try {
						const mp = JSON.parse(ruleData.multiPriceRules);
						if (mp && mp.priceMode === 'keep') {
							this.priceModeIndex = 1;
							return;
						}
						if (mp && mp.priceMode === 'remove') {
							this.priceModeIndex = 2;
							if (mp.removeOriginalPrice !== undefined) this.removeOriginalPrice = mp.removeOriginalPrice;
							if (mp.removeOfficialPrice !== undefined) this.removeOfficialPrice = mp.removeOfficialPrice;
							if (mp.roundToTwo !== undefined) this.roundToTwoDecimal = mp.roundToTwo;
							return;
						}
					} catch (e) {}
				}

				// 根据 priceMarkupType 设置
				if (ruleData.priceMarkupType === 'fixed') {
					this.priceTypeIndex = 0;
					if (ruleData.priceMarkupValue) {
						const v = Number(ruleData.priceMarkupValue);
						if (!isNaN(v) && v !== 0) {
							this.priceMethodIndex = v < 0 ? 1 : 0;
							this.fixedAmount = Math.abs(v).toString();
						}
					}
				} else if (ruleData.priceMarkupType === 'ratio') {
					this.priceTypeIndex = 1;
					if (ruleData.priceMarkupValue) {
						const v = Number(ruleData.priceMarkupValue);
						if (!isNaN(v) && v !== 0) {
							this.priceMethodIndex = v < 0 ? 1 : 0;
							this.ratioAmount = Math.abs(v).toString();
						}
					}
				} else if (ruleData.priceMarkupType === 'uniform') {
					this.priceTypeIndex = 2;
					if (ruleData.uniformPriceValue) {
						this.uniformAmount = ruleData.uniformPriceValue.toString();
					}
				} else if (ruleData.priceMarkupType === 'multi') {
					this.priceTypeIndex = 3;
				} else if (ruleData.priceMarkupType === 'keep') {
					this.priceModeIndex = 1;
				} else if (ruleData.priceMarkupType === 'remove') {
					this.priceModeIndex = 2;
				}

				// 设置选项
				if (ruleData.removeOriginalPrice !== undefined) {
					this.removeOriginalPrice = ruleData.removeOriginalPrice;
				}
				if (ruleData.removeOfficialPrice !== undefined) {
					this.removeOfficialPrice = ruleData.removeOfficialPrice;
				}
				if (ruleData.roundToTwoDecimal !== undefined) {
					this.roundToTwoDecimal = ruleData.roundToTwoDecimal;
				}
			},

			openTag() {
				this.tagShow = !this.tagShow;
				if (this.tagShow) this.goodsShow = false;
			},

			openGoods() {
				this.goodsShow = !this.goodsShow;
				if (this.goodsShow) this.tagShow = false;
			},

			handleSettingCategory() {
				const run = async () => {
					if (!(this.root && this.root.$refs && this.root.$refs.selectCategoryDialog)) {
						return;
					}
					let currentSelected = [];
					try {
						currentSelected = JSON.parse(this.ruleData?.customCategoryList || '[]') || [];
					} catch (e) {
						currentSelected = [];
					}
					const res = await this.root.$refs.selectCategoryDialog.open(currentSelected);
					if (res && this.ruleData) {
						this.ruleData.customCategoryList = JSON.stringify(res || []);
					}
				};
				run();
			},

			handleSettingSpec() {
				const run = async () => {
					if (!(this.root && this.root.$refs && this.root.$refs.editSpecDialog)) {
						return;
					}
					let currentSpecList = [];
					try {
						currentSpecList = JSON.parse(this.ruleData?.customSpecList || '[]') || [];
					} catch (e) {
						currentSpecList = [];
					}
					const res = await this.root.$refs.editSpecDialog.open(currentSpecList, [], 0, 0, {
						openSpecDetail: false,
					});
					if (res && res.specList && this.ruleData) {
						this.ruleData.customSpecList = JSON.stringify(res.specList || []);
					}
				};
				run();
			},

			onChangeTab(e) {
				const index = typeof e === 'number' ? e : (e && e.index !== undefined ? e.index : 0);
				this.currentTab = index;
				this.closeDropdowns();
			},

			changeGoods(item) {
				this.goodsSelectItem = item;
				this.goodsShow = false;
				if (this.ruleData) {
					this.ruleData.specStrategy = item.value;
					if (this.hasCustomSpec(item.value)) {
						this.handleSettingSpec();
					}
				}
			},

			changeType(item) {
				this.selectItem = item;
				this.tagShow = false;
				if (this.ruleData) {
					this.ruleData.categoryStrategy = item.value;
					if (this.hasCustomCategory(item.value)) {
						this.handleSettingCategory();
					}
				}
			},

			confirmViewerPicker(e) {
				this.viewerStrategy = e[0].value;
				// 更新规则数据
				if (this.ruleData) {
					this.ruleData.viewerStrategy = e[0].value;
				}
			},

			handleChangePriceMode(e) {
				this.priceModeIndex = e;
			},

			handleChangePriceType(e) {
				this.priceTypeIndex = e;
			},

			handleChangePriceMethod(e) {
				this.priceMethodIndex = e;
			},

			handleFixedAmountBlur(e) {
				// 处理固定金额输入
				const value = parseFloat(this.fixedAmount);
				if (isNaN(value) || value === 0) {
					this.fixedAmount = '';
					return;
				}
				this.fixedAmount = Math.abs(value).toFixed(2);
			},

			handleRatioAmountBlur(e) {
				// 处理比例输入
				const value = parseFloat(this.ratioAmount);
				if (isNaN(value) || value === 0) {
					this.ratioAmount = '';
					return;
				}
				this.ratioAmount = Math.abs(value).toString();
			},

			handleUniformAmountBlur(e) {
				// 处理统一价输入
				const value = parseFloat(this.uniformAmount);
				if (isNaN(value) || value === 0) {
					this.uniformAmount = '';
					return;
				}
				this.uniformAmount = Math.abs(value).toFixed(2);
			},

			clickOfficial() {
				let textReplaceRules = '[]';
				let textAppendRules = '{}';

				if (this.textRuleData) {
					if (typeof this.textRuleData.textReplaceRules === 'string') {
						textReplaceRules = this.textRuleData.textReplaceRules;
					} else if (Array.isArray(this.textRuleData.textReplaceRules)) {
						textReplaceRules = JSON.stringify(this.textRuleData.textReplaceRules);
					}

					if (typeof this.textRuleData.textAppendRules === 'string') {
						textAppendRules = this.textRuleData.textAppendRules;
					} else if (typeof this.textRuleData.textAppendRules === 'object' && this.textRuleData.textAppendRules !== null) {
						textAppendRules = JSON.stringify(this.textRuleData.textAppendRules);
					}
				} else if (this.ruleData) {
					if (typeof this.ruleData.textReplaceRules === 'string') {
						textReplaceRules = this.ruleData.textReplaceRules;
					} else if (Array.isArray(this.ruleData.textReplaceRules)) {
						textReplaceRules = JSON.stringify(this.ruleData.textReplaceRules);
					}

					if (typeof this.ruleData.textAppendRules === 'string') {
						textAppendRules = this.ruleData.textAppendRules;
					} else if (typeof this.ruleData.textAppendRules === 'object' && this.ruleData.textAppendRules !== null) {
						textAppendRules = JSON.stringify(this.ruleData.textAppendRules);
					}
				}

				const textRuleData = {
					textReplaceRules,
					textAppendRules
				};

				console.log('传递给文案设置页面的数据:', textRuleData);

				uni.navigateTo({
					url: `/subpages/shop/batchTransfer/official`,
					events: {
						// 监听子页面返回的数据
						acceptDataFromOpenedPage: (data) => {
							console.log('收到文案设置返回数据:', data);
							this.handleTextRuleSave(data);
						}
					},
					success: (res) => {
						// 通过eventChannel向子页面传递数据
						res.eventChannel.emit('textRuleData', textRuleData);
					},
					fail: (error) => {
						console.error('跳转到文案设置页面失败:', error);
						uni.showToast({
							title: '跳转失败',
							icon: 'none'
						});
					}
				});
			},

			// 新增处理保存的方法
			handleTextRuleSave(data) {
				console.log('收到文案设置返回数据:', data);

				if (!data) {
					console.warn('文案设置返回数据为空');
					return;
				}

				// 更新弹窗数据
				this.ruleData = {
					...this.ruleData,
					textReplaceRules: data.textReplaceRules || this.ruleData.textReplaceRules || '[]',
					textAppendRules: data.textAppendRules || this.ruleData.textAppendRules || '{}'
				};

				// 保存本地副本
				this.textRuleData = {
					...data,
					// 确保有默认值
					textReplaceRules: data.textReplaceRules || this.ruleData.textReplaceRules || '[]',
					textAppendRules: data.textAppendRules || this.ruleData.textAppendRules || '{}'
				};

				// 更新预览文案（如果没有返回previewText，则根据规则生成）
				if (typeof data.previewText === 'string') {
					this.previewText = data.previewText;
				} else {
					// 兜底：根据规则生成预览文案
					this.previewText = this.generatePreviewText(this.ruleData);
				}

				// 标记文案已被修改并保存
				this.hasTextRuleModified = true;

				uni.showToast({
					title: '文案设置已更新',
					icon: 'none',
					duration: 1500
				});
			},

			// 修改 toSettingPrice 方法
			toSettingPrice() {
				// 准备传递给多价格设置页面的数据
				const multiPriceData = {
					multiPriceRules: this.ruleData?.multiPriceRules || '{}',
					priceMarkupType: this.ruleData?.priceMarkupType || 'fixed',
					// 传递外部设置的简单价格值，用于初始化
					priceMarkupValue: this.ruleData?.priceMarkupValue || 0,
					uniformPriceValue: this.ruleData?.uniformPriceValue || 0
				};

				console.log('传递给多价格设置页面的数据:', multiPriceData);

				uni.navigateTo({
					url: `/subpages/shop/manyProduct/manyProduct`,
					events: {
						// 监听子页面返回的数据
						acceptDataFromOpenedPage: (data) => {
							console.log('收到多价格设置返回数据:', data);
							this.handleMultiPriceSave(data);
						}
					},
					success: (res) => {
						// 通过eventChannel向子页面传递数据
						res.eventChannel.emit('multiPriceData', multiPriceData);
					},
					fail: (error) => {
						console.error('跳转到多价格设置页面失败:', error);
						uni.showToast({
							title: '跳转失败',
							icon: 'none'
						});
					}
				});
			},

			// 修改 handleMultiPriceSave 方法
			handleMultiPriceSave(data) {
				console.log('收到多价格设置返回数据:', data);

				if (!data) {
					console.warn('多价格设置返回数据为空');
					return;
				}

				// 更新弹窗数据
				this.ruleData = {
					...this.ruleData,
					multiPriceRules: data.multiPriceRules || this.ruleData.multiPriceRules || '{}',
					priceMarkupType: data.priceMarkupType || this.ruleData.priceMarkupType || 'fixed',
					priceMarkupValue: data.priceMarkupValue !== undefined ? data.priceMarkupValue : this.ruleData.priceMarkupValue,
					uniformPriceValue: data.uniformPriceValue !== undefined ? data.uniformPriceValue : this.ruleData.uniformPriceValue
				};

				// 保存本地副本
				this.multiPriceData = {
					...data,
					// 确保有默认值
					multiPriceRules: data.multiPriceRules || this.ruleData.multiPriceRules || '{}',
					priceMarkupType: data.priceMarkupType || this.ruleData.priceMarkupType || 'fixed',
					priceMarkupValue: data.priceMarkupValue !== undefined ? data.priceMarkupValue : this.ruleData.priceMarkupValue,
					uniformPriceValue: data.uniformPriceValue !== undefined ? data.uniformPriceValue : this.ruleData.uniformPriceValue
				};

				// 更新弹窗显示
				this.initPriceSettingsFromRuleData(this.ruleData);

				uni.showToast({
					title: '多价格设置已更新',
					icon: 'none',
					duration: 1500
				});
			},

			// 修改 handleSubmit 方法
			handleSubmit() {
				if (this.priceModeIndex === 0 && this.priceTypeIndex === 3) {
					const rules = this.multiPriceData?.multiPriceRules || this.ruleData?.multiPriceRules || '{}';
					if (!rules || rules === '{}' || rules === '"{}"') {
						uni.showToast({
							title: '请先设置多价格',
							icon: 'none'
						});
						return;
					}
				}

				// 准备返回的数据（合并所有设置）
				const result = {
					// 分类和规格策略
					categoryStrategy: this.selectItem.value,
					specStrategy: this.goodsSelectItem.value,
					viewerStrategy: this.viewerStrategy,
					customCategoryList: this.ruleData?.customCategoryList || '[]',
					customSpecList: this.ruleData?.customSpecList || '[]',
					customCategories: this.ruleData?.customCategoryList || '[]',
					customSpecs: this.ruleData?.customSpecList || '[]',

					// 价格设置
					priceMarkupType: this.getPriceMarkupType(),
					priceMarkupValue: this.getPriceMarkupValue(),
					uniformPriceValue: this.getUniformPriceValue(),

					// 价格选项
					removeOriginalPrice: this.removeOriginalPrice,
					removeOfficialPrice: this.removeOfficialPrice,
					roundToTwoDecimal: this.roundToTwoDecimal,

					// 多价格规则 - 优先使用multiPriceData
					multiPriceRules: this.getMultiPriceRulesForSubmit(),

					// 文案规则 - 关键修复：确保返回正确的文案数据
					textReplaceRules: this.getTextReplaceRules(),
					textAppendRules: this.getTextAppendRules()
				};

				console.log('弹窗提交的数据:', result);

				// 关键修复：触发保存事件
				this.$emit('save', result);

				this.finalize(result);
			},

			// 新增：获取文案替换规则的方法
			getTextReplaceRules() {
				// 优先使用从文案设置页面返回的数据
				if (this.textRuleData?.textReplaceRules) {
					return this.normalizeJsonString(this.textRuleData.textReplaceRules, '[]');
				}

				// 其次使用弹窗接收的规则数据
				if (this.ruleData?.textReplaceRules) {
					return this.normalizeJsonString(this.ruleData.textReplaceRules, '[]');
				}

				// 最后返回默认值
				return '[]';
			},

			// 新增：获取文案追加规则的方法
			getTextAppendRules() {
				// 优先使用从文案设置页面返回的数据
				if (this.textRuleData?.textAppendRules) {
					return this.normalizeJsonString(this.textRuleData.textAppendRules, '{}');
				}

				// 其次使用弹窗接收的规则数据
				if (this.ruleData?.textAppendRules) {
					return this.normalizeJsonString(this.ruleData.textAppendRules, '{}');
				}

				// 最后返回默认值
				return '{}';
			},

			// 生成预览文案
			generatePreviewText(ruleData) {
				if (!ruleData) return '';
				
				const sampleText = '这里是示例文案：原价100元，现价80元';
				let result = sampleText;
				
				// 应用替换规则
				let replaceRules = [];
				try {
					const rulesStr = ruleData.textReplaceRules || '[]';
					if (rulesStr && rulesStr !== '[]') {
						replaceRules = JSON.parse(rulesStr);
					}
				} catch (e) {
					console.warn('解析替换规则失败:', e);
				}
				
				// 检查是否是全文替换
				if (replaceRules.length === 1 && replaceRules[0].originalText === '.*') {
					result = replaceRules[0].replaceText || '';
				} else {
					// 关键词替换
					replaceRules.forEach(rule => {
						if (rule.originalText && rule.replaceText && rule.enabled !== false) {
							const escaped = rule.originalText.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
							const regex = new RegExp(escaped, 'gi');
							result = result.replace(regex, rule.replaceText);
						}
					});
				}
				
				// 应用追加规则
				let appendRules = null;
				try {
					const appendStr = ruleData.textAppendRules || '{}';
					if (appendStr && appendStr !== '{}') {
						appendRules = JSON.parse(appendStr);
					}
				} catch (e) {
					console.warn('解析追加规则失败:', e);
				}
				
				if (appendRules && appendRules.appendText) {
					const appendContent = appendRules.appendText;
					if (appendRules.position === 'begin') {
						result = appendContent + '\n\n' + result;
					} else {
						result = result + '\n\n' + appendContent;
					}
				}
				
				return result;
			},

			// 获取价格加价类型
			getPriceMarkupType() {
				if (this.priceModeIndex === 0) { // 改价模式
					if (this.priceTypeIndex === 0) {
						return 'fixed'; // 金额
					} else if (this.priceTypeIndex === 1) {
						return 'ratio'; // 比例
					} else if (this.priceTypeIndex === 2) {
						return 'uniform'; // 统一价
					} else if (this.priceTypeIndex === 3) {
						return 'multi'; // 多价格
					}
				} else if (this.priceModeIndex === 1) { // 保留原样
					return 'keep';
				} else if (this.priceModeIndex === 2) { // 去掉原价
					return 'remove';
				}
				return 'fixed'; // 默认
			},

			// 获取价格加价值
			getPriceMarkupValue() {
				if (this.priceModeIndex === 0 && this.priceTypeIndex === 0 && this.fixedAmount) {
					const v = parseFloat(this.fixedAmount) || 0;
					return this.priceMethodIndex === 1 ? -Math.abs(v) : Math.abs(v);
				} else if (this.priceModeIndex === 0 && this.priceTypeIndex === 1 && this.ratioAmount) {
					const v = parseFloat(this.ratioAmount) || 0;
					return this.priceMethodIndex === 1 ? -Math.abs(v) : Math.abs(v);
				}
				return 0;
			},

			// 获取统一价金额
			getUniformPriceValue() {
				if (this.priceModeIndex === 0 && this.priceTypeIndex === 2 && this.uniformAmount) {
					return parseFloat(this.uniformAmount) || 0;
				}
				return 0;
			},

			// 构建多价格规则JSON
			buildMultiPriceRules() {
				const multiPriceRule = {
					priceMode: this.getPriceModeString(),
					priceType: this.getPriceTypeString(),
					priceMethod: this.getPriceMethodString(),
					amount: this.getCurrentAmount(),
					roundToTwo: this.roundToTwoDecimal,
					removeOriginalPrice: this.removeOriginalPrice,
					removeOfficialPrice: this.removeOfficialPrice
				};

				return JSON.stringify(multiPriceRule);
			},

			getMultiPriceRulesForSubmit() {
				if (this.priceModeIndex === 1) {
					return JSON.stringify({
						priceMode: 'keep',
						priceType: 'fixed',
						priceMethod: 'add',
						amount: 0,
						roundToTwo: this.roundToTwoDecimal,
						removeOriginalPrice: false,
						removeOfficialPrice: false
					});
				}

				if (this.priceModeIndex === 2) {
					return JSON.stringify({
						priceMode: 'remove',
						priceType: 'fixed',
						priceMethod: 'add',
						amount: 0,
						roundToTwo: this.roundToTwoDecimal,
						removeOriginalPrice: this.removeOriginalPrice,
						removeOfficialPrice: this.removeOfficialPrice
					});
				}

				if (this.priceModeIndex === 0 && this.priceTypeIndex === 3) {
					return this.multiPriceData?.multiPriceRules ||
						this.normalizeJsonString(this.ruleData?.multiPriceRules, '{}');
				}

				if (this.priceModeIndex === 0) {
					return JSON.stringify({
						priceMode: 'change',
						priceType: this.getPriceTypeString(),
						priceMethod: this.getPriceMethodString(),
						amount: this.getCurrentAmount(),
						roundToTwo: this.roundToTwoDecimal,
						removeOriginalPrice: false,
						removeOfficialPrice: false
					});
				}

				return '{}';
			},

			// 获取价格模式字符串
			getPriceModeString() {
				if (this.priceModeIndex === 0) return 'change';
				if (this.priceModeIndex === 1) return 'keep';
				if (this.priceModeIndex === 2) return 'remove';
				return 'change';
			},

			// 获取价格类型字符串
			getPriceTypeString() {
				if (this.priceTypeIndex === 0) return 'fixed';
				if (this.priceTypeIndex === 1) return 'ratio';
				if (this.priceTypeIndex === 2) return 'uniform';
				if (this.priceTypeIndex === 3) return 'multi';
				return 'fixed';
			},

			// 获取价格方法字符串
			getPriceMethodString() {
				if (this.priceMethodIndex === 0) return 'add';
				if (this.priceMethodIndex === 1) return 'subtract';
				return 'add';
			},

			// 获取当前金额
			getCurrentAmount() {
				if (this.priceTypeIndex === 0 && this.fixedAmount) {
					return parseFloat(this.fixedAmount) || 0;
				} else if (this.priceTypeIndex === 1 && this.ratioAmount) {
					return parseFloat(this.ratioAmount) || 0;
				} else if (this.priceTypeIndex === 2 && this.uniformAmount) {
					return parseFloat(this.uniformAmount) || 0;
				}
				return 0;
			}
		}
	};
</script>

<style scoped lang="scss">
	.preview-text {
		color: #999;
		font-size: 24rpx;
		margin-left: 10rpx;
		white-space: nowrap;
		overflow: hidden;
		text-overflow: ellipsis;
		max-width: 200rpx;
	}
	
	/* 保持原有样式完全不变 */
	.setting-list {
		height: 800rpx;

		.setting-item {
			display: flex;
			align-items: center;
			height: 180rpx;
			gap: 30rpx;

			&+.setting-item {
				border-top: 1px solid #eee;
			}

			.icon {
				width: 60rpx;
				height: 60rpx;
				background-color: #f0f0f0;
				display: none;
			}

			.left {
				flex: 1;
				overflow: hidden;

				.title {
					font-size: 32rpx;
					color: #333;
				}

				.desc {
					font-size: 24rpx;
					color: #999;
					margin-top: 20rpx;
				}
			}

			.right {
				input {
					width: 100rpx;
					background-color: #f0f0f0;
					text-align: center;
				}
			}
		}

		.tagRight {
			.list {
				position: absolute;
				display: flex;
				flex-direction: column;
				align-items: center;
				top: 0;
				width: 400rpx;
				right: 70rpx;
				padding: 20rpx;
				z-index: 1000;
				box-shadow: rgba(100, 100, 111, 0.2) 0px 7px 29px 0px;
				background-color: #fff;

				.listItem {
					width: 100%;
					height: 60rpx;
					display: flex;
					align-items: center;
					justify-content: space-between;
				}
			}
		}

		.customerTag {
			display: flex;
			justify-content: space-between;
			width: 100%;

			.addTag {
				padding: 0rpx 14rpx;
				border: 1px dashed #ccc;
				border-radius: 32px;
			}
		}
	}

	.btn-wrapper {
		margin-top: 40rpx;
		padding: 0 20rpx;
	}

	.safe-area-inset-bottom {
		height: env(safe-area-inset-bottom);
		background-color: #fff;
		padding: 20rpx;
	}

	.price-setting {
		.title {
			font-size: 32rpx;
			font-weight: bold;
			margin-bottom: 30rpx;
		}

		.tip {
			padding: 5px;

			text:nth-child(1) {
				color: red;
			}
		}

		.price-type,
		.price-method {
			margin-bottom: 30rpx;

			.type-title,
			.method-title {
				font-size: 28rpx;
				margin: 20rpx 0;
			}

			::v-deep .u-radio-group {
				display: flex;
				flex-wrap: wrap;
				gap: 20rpx;
			}
		}

		.price-options {
			margin-bottom: 30rpx;

			text:nth-child(1) {
				color: red;
			}
		}

		.price-input {
			margin-bottom: 40rpx;
			display: flex;
			align-items: center;
			border-bottom: 1px solid #F6F6F6;

			text {
				font-size: 44rpx;
				color: #000000;
				margin-bottom: 10rpx;
				display: block;
			}

			.myInput {
				flex: 1;
				min-width: 0;
			}
		}

		.price-setting {
			width: 100%;
			height: 60rpx;
			display: flex;
			align-items: center;
			font-size: 25rpx;
			justify-content: space-between;
			border-bottom: 1px solid #F6F6F6;

			.rightBox {
				height: 100%;
				display: flex;
				align-items: center;

				text {
					color: #afafaf;
				}

				.uni-icons {
					color: #afafaf;
				}
			}
		}
	}

	.safe-area-inset-bottom {
		padding: 0 20rpx;
		height: env(safe-area-inset-bottom) -15rpx;
		background-color: #fff;
	}
</style>
