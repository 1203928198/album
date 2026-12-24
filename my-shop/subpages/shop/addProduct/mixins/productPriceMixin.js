/**
 * 价格相关逻辑：加价规则、价格解析/格式化、手动价格变化处理
 * 依赖：this.product, this.transferId, this.calculatePriceRanges (来自 productSpecMixin)
 */
import { parseUserPrice } from '../helpers/priceHelpers.js';

export default {
	data() {
		return {
			hasAppliedPriceMarkupToSpecDetails: false
		};
	},

	watch: {
		'product.price.price'() {
			this.handleManualPriceChange();
		}
	},

	methods: {
		// 处理手动价格变化
		handleManualPriceChange() {
			if (this.product.specDetailList && this.product.specDetailList.length > 0 && this.transferId) {
				const userPrice = parseUserPrice(this.product.price.price);

				if (userPrice.single !== null) {
					this.product.specDetailList = this.product.specDetailList.map(item => ({
						...item,
						price: this.applyPriceMarkup(userPrice.single)
					}));
					this.hasAppliedPriceMarkupToSpecDetails = true;
					this.calculatePriceRanges();
				}
			}
		},

		// 获取用户加价规则
		async loadUserPriceMarkupRule() {
			try {
				console.log('我是加价的');
				const res = await this.$get('/user/settings/price-markup-rule', {}, {
					showLoading: false
				});

				if (res.success || res.code === 200) {
					this.product.priceMarkupType = res.data.priceMarkupType || 'fixed';
					this.product.priceMarkupFixed = res.data.priceMarkupFixed || 0;
					this.product.priceMarkupRatio = res.data.priceMarkupRatio || 0;

					console.log('加载用户加价规则成功:', res.data);
				}
			} catch (error) {
				console.error('加载用户加价规则失败:', error);
				this.product.priceMarkupType = 'fixed';
				this.product.priceMarkupFixed = 0;
				this.product.priceMarkupRatio = 0;
			}
		},

		// 应用加价规则
		applyPriceMarkup(basePrice) {
			if (!this.transferId) {
				return basePrice;
			}

			if (!basePrice || basePrice <= 0) return 0;

			let finalPrice = basePrice;

			if (this.product.priceMarkupType === 'fixed') {
				const markup = parseFloat(this.product.priceMarkupFixed) || 0;
				finalPrice = basePrice + markup;
			} else if (this.product.priceMarkupType === 'ratio') {
				const ratio = parseFloat(this.product.priceMarkupRatio) || 0;
				finalPrice = basePrice * (1 + ratio / 100);
			}

			return Math.round(finalPrice * 100) / 100;
		},

		// 编辑加价规则
		async handleEditPriceMarkup() {
			try {
				await this.loadUserPriceMarkupRule();

				const result = await this.$refs.editPriceMarkupDialog.open({
					priceMarkupType: this.product.priceMarkupType,
					priceMarkupFixed: this.product.priceMarkupFixed,
					priceMarkupRatio: this.product.priceMarkupRatio,
				});

				if (result) {
					this.product.priceMarkupType = result.priceMarkupType;
					this.product.priceMarkupFixed = result.priceMarkupFixed;
					this.product.priceMarkupRatio = result.priceMarkupRatio;

					await this.saveUserPriceMarkupRule(result);
				}
			} catch (error) {
				console.error('处理加价规则失败:', error);
			}
		},

		// 保存用户加价规则
		async saveUserPriceMarkupRule(rule) {
			try {
				const res = await this.$post('/user/settings/price-markup-rule', rule, {
					showLoading: false
				});

				if (res.success || res.code === 200) {
					console.log('保存用户加价规则成功');
					return true;
				} else {
					console.error('保存用户加价规则失败:', res.message);
					return false;
				}
			} catch (error) {
				console.error('保存用户加价规则异常:', error);
				return false;
			}
		}
	}
};
		