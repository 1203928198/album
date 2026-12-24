/**
 * 规格相关逻辑：规格编辑、价格区间计算、模板转换
 * 依赖：this.product, this.applyPriceMarkup (来自 productPriceMixin)
 */
import { parseUserPrice, calculateRangePositive } from '../helpers/priceHelpers.js';
import { normalizeSpecListForUI } from '../helpers/specHelpers.js';

export default {
	data() {
		return {
		};
	},

	computed: {
		isMultiSpec() {
			return this.product.specDetailList && this.product.specDetailList.length > 1;
		},

		specView() {
			if (!this.product.specList || this.product.specList.length === 0) return '';

			const selectedNames = [];

			const ruleSpec = this.product.specList.find(s =>
				s.key === 'rule' || s.title === '规格' || s.title === '尺码'
			);
			if (ruleSpec) {
				const ruleSelected = ruleSpec.children
					.filter(child => child.isChecked)
					.map(child => child.name);
				if (ruleSelected.length > 0) {
					selectedNames.push(...ruleSelected);
				}
			}

			const colorSpec = this.product.specList.find(s =>
				s.key === 'color' || s.title === '颜色'
			);
			if (colorSpec) {
				const colorSelected = colorSpec.children
					.filter(child => child.isChecked)
					.map(child => child.name);
				if (colorSelected.length > 0) {
					selectedNames.push(...colorSelected);
				}
			}

			return selectedNames.join(",") || '';
		}
	},

	methods: {
		normalizeSpecListForUI,

		async handlePriceClick() {
			if (!this.isMultiSpec) return;
			const res = await this.$refs.editSpecDetailDialog.open(this.product.specDetailList);
			if (res) {
				this.product.specDetailList = res;
				this.calculatePriceRanges();
			}
		},

		async handleEditSpec() {
			try {
				const specList = normalizeSpecListForUI(this.product.specList || []);
				let specDetailList = this.product.specDetailList || [];
				console.warn('规格数据:', specList, specDetailList);

				const pickDefaultPrice = (fieldObj) => {
					const priceStr = fieldObj ? String(fieldObj.price ?? '').trim() : '';
					if (!priceStr) return 0;
					const parsed = parseUserPrice(priceStr);
					const n = parsed.single ?? parsed.min ?? 0;
					return Number.isFinite(n) && n > 0 ? n : 0;
				};

				const defaultPrices = {};
				const price0 = pickDefaultPrice(this.product.price);
				const price1 = pickDefaultPrice(this.product.price1);
				const price2 = pickDefaultPrice(this.product.price2);
				const price3 = pickDefaultPrice(this.product.price3);
				const price4 = pickDefaultPrice(this.product.price4);
				if (price0 > 0) defaultPrices.price = price0;
				if (price1 > 0) defaultPrices.price1 = price1;
				if (price2 > 0) defaultPrices.price2 = price2;
				if (price3 > 0) defaultPrices.price3 = price3;
				if (price4 > 0) defaultPrices.price4 = price4;

				const numericDefaultPrice = (() => {
					const prices = (Array.isArray(specDetailList) ? specDetailList : [])
						.map(d => parseFloat(d && d.price))
						.filter(v => Number.isFinite(v) && v > 0);
					if (prices.length > 0) return Math.min(...prices);

					const priceStr = this.product && this.product.price ? String(this.product.price.price ?? '').trim() : '';
					if (!priceStr) return 0;
					const parsed = parseUserPrice(priceStr);
					return parsed.single ?? parsed.min ?? 0;
				})();

				let safeSpecList = specList;
				if (!safeSpecList || safeSpecList.length === 0) {
					safeSpecList = [
						{ title: "规格", key: "rule", children: [] },
						{ title: "颜色", key: "color", children: [] }
					];
				}

				if (!specDetailList || !Array.isArray(specDetailList)) {
					specDetailList = [];
				}

				console.log('传递给规格弹窗的数据:');
				console.log('- specList:', safeSpecList);
				console.log('- specDetailList:', specDetailList);
				console.log('- defaultPrice:', numericDefaultPrice);
				console.log('- defaultStock:', this.product.remark.inventory || 0);

				const invForDefaultStock = (() => {
					const n = parseInt(this.product && this.product.remark ? this.product.remark.inventory : '', 10);
					if (Number.isFinite(n) && n > 900000) return '';
					if (Number.isFinite(n) && n > 0) return n;
					return 0;
				})();

				const result = await this.$refs.editSpecDialog.open(
					safeSpecList,
					specDetailList,
					defaultPrices.price || numericDefaultPrice,
					invForDefaultStock,
					{
						defaultPrices,
						fillOtherPricesFromDefault: false
					}
				);

				if (result && result.specList && result.specDetailList) {
					console.log('收到规格弹窗返回的数据:', result);
					this.product.specList = result.specList;
					this.product.specDetailList = (result.specDetailList || []).map((d) => {
						const n = parseInt(d && d.stock, 10);
						if (Number.isFinite(n) && n > 900000) {
							return { ...d, stock: '' };
						}
						const w = parseFloat(d && d.weight);
						if (Number.isFinite(w) && w <= 0) {
							return { ...d, weight: '' };
						}
						return d;
					});

					if (this.product.specDetailList && this.product.specDetailList.length > 0 && this.transferId) {
						this.product.specDetailList = this.product.specDetailList.map(item => {
							const basePrice = parseFloat(item.price) || 0;
							if (basePrice > 0) {
								return {
									...item,
									price: this.applyPriceMarkup(basePrice)
								};
							}
							return item;
						});
						this.hasAppliedPriceMarkupToSpecDetails = true;
					}

					this.calculatePriceRanges();

					uni.showToast({
						title: '规格设置成功',
						icon: 'success',
						duration: 1500
					});
				} else {
					console.log('用户取消了规格设置');
				}
			} catch (error) {
				console.error('规格设置失败:', error);
				uni.showToast({
					title: '规格设置失败',
					icon: 'none'
				});
			}
		},

		calculatePriceRanges() {
			const details = this.product.specDetailList;

			if (!details || details.length === 0) {
				console.log('没有规格明细，使用输入框值');
				return;
			}

			console.log('计算价格范围，规格明细数量:', details.length);

			const allPricesRaw = details.map(d => parseFloat(d.price) || 0);
			const allPrices = (this.transferId && !this.hasAppliedPriceMarkupToSpecDetails) ?
				allPricesRaw.map(p => this.applyPriceMarkup(p)) :
				allPricesRaw;

			const allPrice1 = details.map(d => parseFloat(d.price1) || 0);
			const allPrice2 = details.map(d => parseFloat(d.price2) || 0);
			const allPrice3 = details.map(d => parseFloat(d.price3) || 0);
			const allPrice4 = details.map(d => parseFloat(d.price4) || 0);

			console.log('应用加价后的价格数组:', {
				prices: allPrices,
				price1: allPrice1,
				price2: allPrice2,
				price3: allPrice3,
				price4: allPrice4
			});

			const priceRange = calculateRangePositive(allPrices);
			const priceRange1 = calculateRangePositive(allPrice1);
			const priceRange2 = calculateRangePositive(allPrice2);
			const priceRange3 = calculateRangePositive(allPrice3);
			const priceRange4 = calculateRangePositive(allPrice4);

			const totalStock = details.reduce((sum, item) => sum + (parseInt(item.stock) || 0), 0);
			const maxWeight = Math.max(...details.map(d => parseFloat(d.weight) || 0), 0);

			console.log('计算出的最低价:', {
				price: priceRange,
				price1: priceRange1,
				price2: priceRange2,
				price3: priceRange3,
				price4: priceRange4,
				totalStock,
				maxWeight
			});

			if (priceRange) this.product.price.price = priceRange;
			if (priceRange1) this.product.price1.price = priceRange1;
			if (priceRange2) this.product.price2.price = priceRange2;
			if (priceRange3) this.product.price3.price = priceRange3;
			if (priceRange4) this.product.price4.price = priceRange4;

			this.product.remark.inventory = totalStock;
			this.product.remark.weight = maxWeight > 0 ? maxWeight : "";
		}
	}
};

			