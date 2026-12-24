<template>
	<view class="manyProductContainer">
		<view class="goods">
			<text>好友的商品的</text>
			<view class="select" @click="handleOpen">
				<text>{{selectItem.title}}</text>
				<uni-icons :type="isShow?'up':'down'" size="18"></uni-icons>
				<view class="optionList" v-if="isShow">
					<view class="optionItem" v-for="i in optionListData" :key="i.titel" @click="changeType(i)">
						{{i.titel}}
					</view>
				</view>
			</view>
		</view>
		<view class="my-price">
			<view class="headerBox">
				<text>我的价格计算</text>
				<u-subsection :list="listType" :current="priceTypeIndex" @change="handleChangePriceType"></u-subsection>
			</view>
			<view class="content">
				<view class="price-item" v-for="(calc, index) in priceCalculations" :key="calc.priceType">
					<view class="price-item-left">
						<text>{{calc.priceType}}</text>
						<text>= 原{{selectItem.value}}</text>
					</view>
					<view class="" style="width: 100px; margin: 0 30rpx;">
						<uni-data-select v-model="calc.operation" :clear="false" :localdata="operationOptions"
							@change="handleCalculationChange(index, 'operation')"></uni-data-select>
					</view>
					<view class="inputBox">
						<input type="number" placeholder="请输入" v-model="calc.amount"
							@blur="handleCalculationChange(index, 'amount')" />
						<text>{{priceTypeIndex==0?'元':'%'}}</text>
					</view>
				</view>
			</view>
		</view>
		<view class="save-btn-container">
			<button class="save-btn" @click="saveMultiPriceRules">保存</button>
		</view>
	</view>
</template>

<script>
	export default {
		components: {},
		data() {
			return {
				isShow: false,
				optionListData: [{
						titel: '最低价',
						value: '最低价'
					},
					{
						titel: '售价',
						value: '售价'
					},
					{
						titel: '批发价',
						value: '批发价'
					},
					{
						titel: '打包价',
						value: '打包价'
					},
					{
						titel: '代发价',
						value: '代发价'
					},
					{
						titel: '所有价',
						value: '所有价'
					},
				],
				selectItem: {
					title: "售价",
					value: "售价"
				},
				listType: ['金额', '比例'],
				priceTypeIndex: 0,
				priceCalculations: [{
						priceType: '拿货价',
						operation: 'add',
						amount: '',
					},
					{
						priceType: '售价',
						operation: 'add',
						amount: '',
					},
					{
						priceType: '批发价',
						operation: 'add',
						amount: '',
					},
					{
						priceType: '打包价',
						operation: 'add',
						amount: '',
					},
					{
						priceType: '代发价',
						operation: 'add',
						amount: '',
					},
				],
				operationOptions: [{
						value: 'add',
						text: "加价"
					},
					{
						value: 'subtract',
						text: "减价"
					}
				],
				// 从上一页传来的数据
				multiPriceData: null
			}
		},
		onLoad(options) {
			// 接收从弹窗传递过来的数据
			const eventChannel = this.getOpenerEventChannel();

			if (eventChannel) {
				eventChannel.on('multiPriceData', (data) => {
					console.log('接收到多价格数据:', data);
					this.multiPriceData = data;
					this.initFromMultiPriceData(data);
				});
			} else if (options.data) {
				// 兼容旧的URL传参方式
				try {
					this.multiPriceData = JSON.parse(decodeURIComponent(options.data));
					console.log('接收到多价格数据:', this.multiPriceData);
					this.initFromMultiPriceData(this.multiPriceData);
				} catch (e) {
					console.error('解析多价格数据失败:', e);
				}
			}
		},
		onUnload() {
			// 页面卸载时返回数据给上一页
			this.returnDataToParent();
		},
		methods: {
			// 从多价格数据初始化
			initFromMultiPriceData(multiPriceData) {
				console.log('初始化多价格数据:', multiPriceData);

				// 确保有默认值
				multiPriceData = multiPriceData || {};

				// 首先设置默认值，避免null
				this.priceTypeIndex = 0;
				this.selectItem = {
					title: "售价",
					value: "售价"
				};

				// 重置价格计算规则
				this.priceCalculations = [{
					priceType: '拿货价',
					operation: 'add',
					amount: '',
				}, {
					priceType: '售价',
					operation: 'add',
					amount: '',
				}, {
					priceType: '批发价',
					operation: 'add',
					amount: '',
				}, {
					priceType: '打包价',
					operation: 'add',
					amount: '',
				}, {
					priceType: '代发价',
					operation: 'add',
					amount: '',
				}];

				// 解析外部设置的普通价格规则
				let externalPriceValue = '';
				let externalPriceType = 'fixed';

				// 首先检查是否有外部设置的简单价格
				if (multiPriceData.priceMarkupType) {
					externalPriceType = multiPriceData.priceMarkupType;
					if (externalPriceType === 'fixed' && multiPriceData.priceMarkupValue) {
						externalPriceValue = multiPriceData.priceMarkupValue.toString();
					} else if (externalPriceType === 'ratio' && multiPriceData.priceMarkupValue) {
						externalPriceValue = multiPriceData.priceMarkupValue.toString();
						this.priceTypeIndex = 1; // 切换到比例
					} else if (externalPriceType === 'uniform' && multiPriceData.uniformPriceValue) {
						externalPriceValue = multiPriceData.uniformPriceValue.toString();
					}
				}

				if (multiPriceData.multiPriceRules && multiPriceData.multiPriceRules !== '{}') {
					try {
						const multiPriceRule = JSON.parse(multiPriceData.multiPriceRules);
						console.log('解析multiPriceRule成功:', multiPriceRule);

						// 设置价格类型
						if ((multiPriceRule.multiPriceConfig && multiPriceRule.multiPriceConfig.calcType === 'ratio') || multiPriceRule.priceType === 'ratio') {
							this.priceTypeIndex = 1;
						}

						// 设置基准价格 - 确保有值
						if (multiPriceRule.multiPriceConfig && multiPriceRule.multiPriceConfig.basePrice) {
							const basePriceValue = multiPriceRule.multiPriceConfig.basePrice;
							const baseItem = this.optionListData.find(item =>
								item.value === basePriceValue || item.titel === basePriceValue
							);
							if (baseItem) {
								this.selectItem = baseItem;
							}
						}

						// 设置价格计算规则
						if (multiPriceRule.multiPriceConfig && multiPriceRule.multiPriceConfig.calculations) {
							const calculations = multiPriceRule.multiPriceConfig.calculations;

							// 创建映射，方便查找
							const calcMap = new Map();
							calculations.forEach(calc => {
								if (calc && calc.priceType) {
									calcMap.set(calc.priceType, calc);
								}
							});

							// 更新每个价格类型的计算规则
							this.priceCalculations.forEach((calc, index) => {
								const foundCalc = calcMap.get(calc.priceType);
								if (foundCalc) {
									calc.operation = foundCalc.operation || 'add';
									calc.amount = foundCalc.amount ? foundCalc.amount.toString() : '';
								} else if (externalPriceValue) {
									// 如果没有找到特定规则，使用外部设置的通用值
									calc.amount = externalPriceValue;
								}
							});
						} else if (externalPriceValue) {
							// 如果没有calculations，使用外部设置的通用值
							this.priceCalculations.forEach(calc => {
								calc.amount = externalPriceValue;
							});
						}

					} catch (e) {
						console.error('解析multiPriceRule失败:', e, '原始数据:', multiPriceData.multiPriceRules);

						// 解析失败时，使用外部设置的通用值
						if (externalPriceValue) {
							this.priceCalculations.forEach(calc => {
								calc.amount = externalPriceValue;
							});
						}
					}
				} else if (externalPriceValue) {
					// 没有multiPriceRules，但有外部设置的价格
					this.priceCalculations.forEach(calc => {
						calc.amount = externalPriceValue;
					});
				}
			},

			handleOpen() {
				this.isShow = !this.isShow;
			},

			changeType(item) {
				this.selectItem = item;
				this.isShow = false;
			},

			handleChangePriceType(e) {
				this.priceTypeIndex = e;
			},

			handleCalculationChange(index, field) {
				// 如果是金额输入，确保是数字
				if (field === 'amount' && this.priceCalculations[index].amount) {
					const value = parseFloat(this.priceCalculations[index].amount);
					if (!isNaN(value)) {
						this.priceCalculations[index].amount = value.toString();
					}
				}
			},

			// 保存多价格规则
			saveMultiPriceRules() {
				// 过滤有效的计算规则
				const validCalculations = this.priceCalculations
					.filter(calc => calc.amount && !isNaN(parseFloat(calc.amount)) && parseFloat(calc.amount) !== 0)
					.map(calc => ({
						priceType: calc.priceType,
						operation: calc.operation,
						amount: parseFloat(calc.amount)
					}));

				if (validCalculations.length === 0) {
					uni.showToast({
						title: '请至少填写一个有效的价格计算规则',
						icon: 'none'
					});
					return;
				}

				// 构建多价格配置
				const multiPriceConfig = {
					basePrice: this.selectItem.value || '售价', // 确保有值
					calcType: this.priceTypeIndex === 0 ? 'fixed' : 'ratio',
					calculations: validCalculations
				};

				// 构建完整的multiPriceRules
				const multiPriceRule = {
					priceMode: 'change',
					priceType: 'multi',
					priceMethod: 'add',
					amount: 0,
					roundToTwo: false,
					removeOriginalPrice: false,
					removeOfficialPrice: false,
					multiPriceConfig: multiPriceConfig
				};

				const multiPriceRules = JSON.stringify(multiPriceRule);
				console.log('保存多价格规则:', multiPriceRules);

				// 构建返回数据
				const returnData = {
					multiPriceRules: multiPriceRules,
					priceMarkupType: 'multi',
					// 保留原有的简单价格设置，用于回显
					priceMarkupValue: this.priceTypeIndex === 0 ?
						(validCalculations[0]?.amount || 0) : (validCalculations[0]?.amount || 0),
					uniformPriceValue: 0
				};

				// 返回数据给父页面
				this.returnDataToParent(returnData);

				uni.showToast({
					title: '保存成功',
					icon: 'success'
				});

				// 延迟返回上一页
				setTimeout(() => {
					uni.navigateBack();
				}, 1500);
			},

			// 返回数据给父页面
			returnDataToParent(data) {
				// 获取当前页面的eventChannel
				const eventChannel = this.getOpenerEventChannel();
				if (eventChannel) {
					// 返回数据给上一页
					eventChannel.emit('acceptDataFromOpenedPage', data);
				}
			}
		}
	}
</script>

<style lang="scss" scoped>
	.manyProductContainer {
		width: 100%;
		height: 100vh;
		display: flex;
		flex-direction: column;
		background-color: #F4F4F4;
		align-items: center;

		.goods {
			width: 96%;
			height: 80rpx;
			margin-top: 10rpx;
			background-color: #fff;
			display: flex;
			align-items: center;
			justify-content: space-between;
			border-radius: 10rpx;
			padding: 20rpx;

			.select {
				position: relative;
				display: flex;
				align-items: center;
			}

			.optionList {
				position: absolute;
				top: 56rpx;
				display: flex;
				flex-direction: column;
				border-radius: 10rpx;
				padding: 10rpx;
				width: 260rpx;
				background-color: #fff;
				right: -18rpx;
				box-shadow: rgba(100, 100, 111, 0.2) 0px 7px 29px 0px;
				z-index: 11111;

				.optionItem {
					display: flex;
					align-items: center;
					justify-content: center;
					height: 80rpx;
					min-width: 0;
					width: 100%;
					border-bottom: 1rpx solid #CDCDCD;
					cursor: pointer;

					&:last-child {
						border-bottom: none;
					}
				}
			}
		}

		.my-price {
			width: 96%;
			display: flex;
			flex-direction: column;
			margin-top: 21rpx;

			.headerBox {
				height: 100rpx;
				width: 100%;
				display: flex;
				align-items: center;
				justify-content: space-between;
				padding: 10rpx;
				background-color: #fff;
				border-radius: 10rpx;
			}

			.content {
				width: 100%;
				display: flex;
				flex-direction: column;
				background-color: #fff;
				padding: 10rpx;

				.price-item {
					width: 100%;
					height: 60px;
					display: flex;
					align-items: center;
					border-bottom: 1px solid #F4F4F4;

					.price-item-left {
						display: flex;
						align-items: center;
						width: 200rpx;
						justify-content: space-between;
						white-space: nowrap;
					}

					&:last-child {
						border-bottom: none;
					}

					.inputBox {
						flex: 1;
						min-width: 0;
						display: flex;
						align-items: center;
						margin-left: 40rpx;

						input {
							flex: 1;
							min-width: 0;
							height: 60rpx;
							border: 1rpx solid #e1e1e1;
							border-radius: 8rpx;
							padding: 0 20rpx;
						}

						text {
							width: auto !important;
							margin-left: 20rpx;
						}
					}
				}
			}
		}

		.save-btn-container {
			width: 96%;
			margin-top: 40rpx;
			padding: 20rpx;

			.save-btn {
				width: 100%;
				height: 80rpx;
				background-color: #2A78FF;
				color: white;
				border-radius: 40rpx;
				display: flex;
				align-items: center;
				justify-content: center;
				font-size: 32rpx;
				border: none;
			}
		}
	}
</style>
