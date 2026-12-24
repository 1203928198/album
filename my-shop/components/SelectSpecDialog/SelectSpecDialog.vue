<template>
	<u-popup v-model="show" mode="bottom" @close="onClose" border-radius="32" closeable width="100%">
		<scroll-view scroll-y style="max-height: 60vh;">
			<view style="padding: 30rpx 30rpx 0 30rpx">
				<view class="product-info">
					<view class="image">
						<image :src="getProductImage()" mode="aspectFill"></image>
						<view v-if="isCurrentProductVideo()" class="video-cover-play" aria-label="视频封面">
							<u-icon name="play-right-fill" size="24" color="#ffffff"></u-icon>
						</view>
					</view>
					<view class="right">
						<view class="price" v-if="getSelectedPrice() !== null">¥{{ getSelectedPrice() }}<text v-if="(stableMarketingPrice || showMarketingOriginalPrice) && marketingHasFlash && getSelectedPrice(true) !== null && Number(getSelectedPrice(true))!==Number(getSelectedPrice())" class="spec-original-price">¥{{getSelectedPrice(true)}}</text></view>
						<view class="price price-hidden" v-else>联系卖家</view>
						<view class="selected-spec"
							v-if="currentProduct && (currentProduct.selectedColor || currentProduct.selectedSize)">
							已选 “{{ currentProduct.selectedColor || '' }} {{ currentProduct.selectedSize || '' }}”
						</view>
						<view v-if="getStockInfo()" class="stock-label">库存: {{ getStockInfo() }}</view>
					</view>
				</view>

				<MarketingProductOffers v-if="show" :product="currentProduct" :context="preloadedMarketingContext" :show-seckill-label="false" @loaded="loadMarketingSku"/>
				<view v-if="marketingSkuError" class="select-marketing-error" @click="refreshMarketingSku">{{marketingSkuError}} · 点击重试</view>
				<!-- 动态生成规格选择 -->
				<view class="spec-list">
					<!-- 规格选择 -->
					<view class="spec-item" v-if="sizeOptions.length > 0">
						<view class="spec-name">选择规格</view>
						<view class="tag-list">
							<view class="tag-item" :class="{
                  active: currentProduct.selectedSize === size,
                  disabled: !isSizeAvailable(size)
								}" @tap.stop="selectSize(size)" v-for="(size, index) in sizeOptions" :key="index">
								{{ size }}
							</view>
						</view>
					</view>

					<!-- 颜色选择 -->
					<view class="spec-item" v-if="colorOptions.length > 0">
						<view class="spec-name">颜色</view>
						<view class="tag-list">
							<view class="tag-item color-tag" :class="{
					  active: currentProduct.selectedColor === color.name,
					  disabled: !isColorAvailable(color.name),
					  'has-image': !!color.imageUrl
									}" @tap.stop="selectColor(color.name)" v-for="(color, index) in colorImageOptions" :key="index">
								<image v-if="color.imageUrl" class="color-image" :src="color.imageUrl" mode="aspectFill"
									@tap.stop="selectColor(color.name)" />
								<text class="color-label">{{ color.name }}</text>
							</view>
						</view>
					</view>
				</view>

				<!-- 购买数量 -->
				<view class="quantity-row">
					<text class="quantity-label">购买数量</text>
					<u-number-box v-model="quantity" :min="1" :max="getMaxQuantity()" integer
						:disabled="getMaxQuantity() === 0"></u-number-box>
				</view>
			</view>
		</scroll-view>

		<view class="footer">
			<view class="footer-action" v-if="mode !== 'buy'">
				<u-button class="button cart-btn" shape="circle" type="default"
					:class="{ 'is-muted': !canSubmitPurchase }"
					@click="onCartClick">
					加入购物车
				</u-button>
			</view>
			<view class="footer-action" v-if="mode !== 'cart'">
				<u-button class="button buy-btn" shape="circle" type="primary"
					:class="{ 'is-muted': !canSubmitPurchase }"
					@click="onBuyClick">
					立即购买
				</u-button>
			</view>
		</view>
		<view class="safe-area-inset-bottom"></view>
	</u-popup>
</template>

<script>
	import {
		mapGetters
	} from 'vuex'; // ✅ P1 #27修复: 导入mapGetters
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		transformSpecData
	} from '@/utils/validate.js';
	import { hasUsableStock, isSuccessfulApiResponse, parseStockValue, sumDefinedSpecStocks } from '@/utils/productAction.js';
	import { resolvePriceVisibility, getActivePriceKey, parseFirstNumber } from '@/utils/price.js';
	import { getCurrentUserId } from '@/utils/contact.js';
	import inventoryDisplayMixin from '@/mixins/inventoryDisplayMixin.js';
	import { getProductInventoryDisplayText } from '@/utils/productInventoryDisplay.js';
	import MarketingProductOffers from '@/components/Marketing/MarketingProductOffers.vue';
	import {loadProductMarketing} from '@/utils/marketingShopPrices';
	import { toUserMessage } from '@/utils/errorMessages.js';
	import { normalizeImageUrl, parseMediaList, getMediaType } from '@/utils/imageUrl.js';
	export default {
		mixins: [inventoryDisplayMixin],
		components:{MarketingProductOffers},
		props: {
			stableMarketingPrice:{type:Boolean,default:false},
			showMarketingOriginalPrice:{type:Boolean,default:false},
			currentProduct: {
				type: Object,
				default: () => null
			}
		},
		data() {
			return {
				marketingProductPrice:null,marketingProductPrices:{},marketingOffers:[],marketingHasFlash:false,marketingSkuPrice:null,marketingSkuError:'',marketingSkuLoading:false,marketingSkuSequence:0,
				mode: "all", // all buy cart
				show: false,
				quantity: 1,
				remark: "",
				openPriceFallback: null, // 打开时列表已展示的价格；详情抹价后兜底
				addressInfo: null, // ✅ P1 #27修复: 从Store动态加载真实地址
				shippingInfo: "包邮 预计明天发货"
			};
		},
		watch:{marketingSkuKey(){this.refreshMarketingSku();},show(open){if(!open){this.marketingOffers=[];this.marketingProductPrice=null;this.marketingProductPrices={};this.marketingHasFlash=false;this.marketingSkuPrice=null;this.marketingSkuSequence++;}}},
		computed: {
			preloadedMarketingContext(){return this.stableMarketingPrice?{offers:this.marketingOffers,prices:this.marketingProductPrices}:null;},
			marketingSkuKey(){const p=this.currentProduct||{};return String(p.id||p.productId||'')+'|'+String(p.selectedColor||'')+' / '+String(p.selectedSize||'')+'|'+this.quantity;},
			uploadsrc() {
				return uploadUrl;
			},
			colorOptions() {
				if (!this.currentProduct || !this.currentProduct.specDetailList) return [];
				try {
					const specList = this.currentProduct.specDetailList;

					return transformSpecData(specList);
				} catch (e) {
					console.error('解析颜色规格失败:', e);
					return [];
				}
			},
			colorImageOptions() {
				// 图片来自该颜色的规格明细，沿用现有颜色/规格识别，兼容主副规格互换。
				const rows = this.specItems.map(row => {
					const group = transformSpecData([row])[0];
					return group ? { name: group.name, size: group.sizes[0].size,
						images: this.getSpecImageUrls(row.image) } : null;
				}).filter(Boolean);
				const selectedSize = this.currentProduct && this.currentProduct.selectedSize;
				return this.colorOptions.map(color => {
					const candidates = rows.filter(row => row.name === color.name && row.images.length);
					const chosen = candidates.find(row => String(row.size) === String(selectedSize)) || candidates[0];
					const imageUrls = chosen ? chosen.images : [];
					return { ...color, imageUrls, imageUrl: imageUrls[0] || '' };
				});
			},
			specItems() {
				if (!this.currentProduct || !this.currentProduct.specDetailList) return [];
				try {
					const raw = this.currentProduct.specDetailList;
					if (Array.isArray(raw)) return raw;
					if (typeof raw === 'string') return JSON.parse(raw);
					return [];
				} catch (e) {
					return [];
				}
			},
            hasColorSpec() {
                return this.colorOptions.some(group => group.name !== '默认');
            },
            hasSizeSpec() {
                return this.colorOptions.some(group => group.sizes.some(size => size.size !== '默认'));
            },
			sizeOptions() {
				if (!this.currentProduct || !this.currentProduct.specDetailList) return [];

				try {
					const specList = this.currentProduct.specDetailList;

					// 如果有选中的颜色，只显示该颜色对应的尺码
					if (!this.isBlankSpecValue(this.currentProduct.selectedColor)) {
						const colorData = transformSpecData(specList).find(
							color => color.name === this.currentProduct.selectedColor
						);
						return colorData ? colorData.sizes.map(size => size.size) : [];
					}

					// 如果没有选中的颜色，显示所有可能的尺码
					const allSizes = new Set();
					transformSpecData(specList).forEach(color => {
						color.sizes.forEach(size => {
							allSizes.add(size.size);
						});
					});
					return Array.from(allSizes).sort();
				} catch (e) {
					console.error('解析尺码规格失败:', e);
					return [];
				}
			},
			isSelectionComplete() {
				if (!this.currentProduct) {
					return false;
				}

				if (this.hasColorSpec && this.isBlankSpecValue(this.currentProduct.selectedColor)) return false;
				if (this.hasSizeSpec && this.isBlankSpecValue(this.currentProduct.selectedSize)) return false;

				const selectedSizeData = this.getSelectedSizeData();
				if (this.hasSizeSpec && (!selectedSizeData || !this.isSpecOptionAvailable(selectedSizeData))) {
					return false;
				}

				const price = Number(this.getSelectedPrice());
				return this.getMaxQuantity() > 0 && Number.isFinite(price) && (this.marketingSkuPrice!==null?price>=0:price>0);
			},
			// 秒杀价加载失败不阻断普通购买；仅加载中短暂禁用
			canSubmitPurchase() {
				return this.isSelectionComplete && !this.marketingSkuLoading;
			},
			// ✅ P1 #27修复: 从Vuex store获取默认地址
			...mapGetters('address', ['defaultAddress'])
		},
		methods: {
            loadMarketingSku(context){if(this.stableMarketingPrice)return;this.marketingOffers=context.offers;const p=this.currentProduct||{};this.marketingHasFlash=Object.prototype.hasOwnProperty.call(context.prices||{},String(p.id||p.productId));this.refreshMarketingSku();},
            async refreshMarketingSku(beforeOpen=false){
                if(this.stableMarketingPrice && !this.show && !beforeOpen)return;
                const sequence=++this.marketingSkuSequence;
                if(!this.stableMarketingPrice)this.marketingSkuPrice=null;
                this.marketingSkuError='';this.marketingSkuLoading=false;
                if((!this.show && !beforeOpen)||!this.currentProduct||!this.marketingHasFlash)return;
                const p=this.currentProduct;
                if((this.hasColorSpec&&!p.selectedColor)||(this.hasSizeSpec&&!p.selectedSize)){
                    if(this.stableMarketingPrice)this.marketingSkuPrice=null;
                    return;
                }
                this.marketingSkuLoading=true;
                try{
                    const r=await this.$post('/order/verify',{orderType:1,quoteToken:'',items:[{productId:p.id||p.productId,productSpec:(this.getSelectedSizeData()||{}).productSpec||'',quantity:this.quantity,price:String(this.getSelectedPrice()||0)}]},{showLoading:false,showError:false});
                    if(sequence!==this.marketingSkuSequence)return;
                    if(!r||r.code!==200||!r.data||!r.data.marketing)throw new Error((r&&r.message)||'商品价格加载失败，请重试');
                    const items=r.data.marketing.items;
                    if(!Array.isArray(items)||!items.length||!items[0])throw new Error('商品价格加载失败，请重试');
                    const item=items[0];
                    this.marketingSkuPrice=item.seckillActivityId?item.unitPrice:null;
                    if(this.stableMarketingPrice && !item.seckillActivityId){
                        this.marketingHasFlash=false;this.marketingProductPrice=null;this.marketingProductPrices={};
                    }
                }catch(e){if(sequence===this.marketingSkuSequence)this.marketingSkuError=toUserMessage(e,'加载价格');}
                finally{if(sequence===this.marketingSkuSequence)this.marketingSkuLoading=false;}
            },
			getPurchaseBlockReason() {
				if (this.marketingSkuLoading) return '价格加载中，请稍候';
				if (!this.currentProduct) return '商品信息异常';
				if (this.hasColorSpec && this.isBlankSpecValue(this.currentProduct.selectedColor)) return '请先选择颜色';
				if (this.hasSizeSpec && this.isBlankSpecValue(this.currentProduct.selectedSize)) return '请先选择规格';
				if (this.getSelectedPrice() === null) return '价格不可见，请联系卖家';
				if (this.getMaxQuantity() <= 0) return '库存不足，暂无法购买';
				if (!this.isSelectionComplete) return '请先选择规格';
				return '';
			},
			onCartClick() {
				if (!this.canSubmitPurchase) {
					uni.showToast({ title: this.getPurchaseBlockReason() || '暂无法加入购物车', icon: 'none' });
					return;
				}
				this.handleCart();
			},
			onBuyClick() {
				if (!this.canSubmitPurchase) {
					uni.showToast({ title: this.getPurchaseBlockReason() || '暂无法购买', icon: 'none' });
					return;
				}
				this.handleBuy();
			},
			isBlankSpecValue(value) {
				return value === null || value === undefined || String(value).trim() === '';
			},
			pickPriceText(raw) {
				if (raw === undefined || raw === null) return '';
				if (typeof raw === 'object') {
					const inner = raw.price !== undefined ? raw.price : (raw.value !== undefined ? raw.value : null);
					return inner === undefined || inner === null ? '' : String(inner).trim();
				}
				return String(raw).trim();
			},
			extractPositivePrice(raw) {
				const text = this.pickPriceText(raw);
				if (!text) return 0;
				const value = parseFirstNumber(text);
				return value !== null && value > 0 ? value : 0;
			},
			specListHasPrice(specDetailList) {
				let list = specDetailList;
				if (!list) return false;
				if (typeof list === 'string') {
					try { list = JSON.parse(list); } catch (e) { return false; }
				}
				if (!Array.isArray(list)) return false;
				const keys = ['price', 'price1', 'price2', 'price3', 'price4'];
				return list.some(row => row && keys.some(key => this.extractPositivePrice(row[key]) > 0));
			},
			getPriceFromSpecItems() {
				const keys = ['price', 'price1', 'price2', 'price3', 'price4'];
				const activeKey = getActivePriceKey(this.currentProduct && this.currentProduct.displayPriceLabel);
				const orderedKeys = [activeKey].concat(keys.filter(key => key !== activeKey));
				for (const row of this.specItems || []) {
					if (!row) continue;
					for (const key of orderedKeys) {
						const value = this.extractPositivePrice(row[key]);
						if (value > 0) return value;
					}
				}
				return 0;
			},
			getBaseProductPrice() {
				if (!this.currentProduct) return 0;
				const product = this.currentProduct;
				const candidates = [
					product.displayPriceNum,
					product.displayPrice,
					product.price,
					product.priceNum,
					product.price1,
					product.price2,
					product.price3,
					product.price4
				];
				for (const raw of candidates) {
					const value = this.extractPositivePrice(raw);
					if (value > 0) return value;
				}
				return this.getPriceFromSpecItems();
			},
			isPurchasePriceVisible() {
				const product = this.currentProduct;
				if (!product) return false;
				// 购买入口已放开（店主视角有价）或已能解析出价格时，弹窗直接展示，勿盖成「联系卖家」
				if (product.purchaseActionsVisible === true) return true;
				if (this.getBaseProductPrice() > 0) return true;
				if (Object.prototype.hasOwnProperty.call(product, 'displayPrice')) {
					const label = product.displayPriceLabel ? String(product.displayPriceLabel).trim() : '';
					if (label && label !== '价格私密' && label !== '暂无价格') return true;
				}
				const currentUserId = getCurrentUserId();
				const ownerUserId = product.createUserId || product.ownerId;
				const activeKey = getActivePriceKey(product.displayPriceLabel);
				return resolvePriceVisibility(product, activeKey, currentUserId, ownerUserId).visible;
			},
            isSpecOptionSelectable(sizeData) {
                return !!sizeData && hasUsableStock(sizeData.stock);
            },
			isSpecOptionAvailable(sizeData) {
				if (!sizeData || !hasUsableStock(sizeData.stock)) return false;
				if (!this.isPurchasePriceVisible()) return false;
				return this.getPriceValueFromSizeData(sizeData) > 0 || this.getBaseProductPrice() > 0;
			},
            getSelectedSizeData() {
                if (!this.currentProduct) return null;
                const {selectedColor, selectedSize} = this.currentProduct;
                if (this.hasColorSpec && this.isBlankSpecValue(selectedColor)) return null;
                if (this.hasSizeSpec && this.isBlankSpecValue(selectedSize)) return null;
                let selected = null;
                for (const row of this.specItems || []) {
                    for (const color of transformSpecData([row])) {
                        if (this.hasColorSpec && String(color.name) !== String(selectedColor)) continue;
                        for (const size of color.sizes) {
                            if (this.hasSizeSpec && String(size.size) !== String(selectedSize)) continue;
                            if (selected) return null;
                            selected = {...size, productSpec: [row.specValue, row.subSpecValue]
                                .filter(value => value != null && String(value).trim() !== '').join(' / ')};
                        }
                    }
                }
                return selected;
            },
			mergeProductDetail(snapshot, detail) {
				const merged = {
					...snapshot,
					...detail,
					selectedColor: snapshot.selectedColor || null,
					selectedSize: snapshot.selectedSize || null
				};
				const detailPrice = this.extractPositivePrice(detail && detail.displayPrice)
					|| this.extractPositivePrice(detail && detail.displayPriceNum)
					|| this.extractPositivePrice(detail && detail.price)
					|| this.extractPositivePrice(detail && detail.priceNum);
				const snapshotPrice = this.extractPositivePrice(snapshot && snapshot.displayPrice)
					|| this.extractPositivePrice(snapshot && snapshot.displayPriceNum)
					|| this.extractPositivePrice(snapshot && snapshot.price)
					|| this.extractPositivePrice(snapshot && snapshot.priceNum);
				// 详情对访客抹价后常变成「价格私密」；保留动态/列表已展示的价格，避免购买弹窗变「联系卖家」
				if (!detailPrice && snapshotPrice) {
					if (snapshot.displayPrice != null) merged.displayPrice = snapshot.displayPrice;
					if (snapshot.displayPriceNum != null) merged.displayPriceNum = snapshot.displayPriceNum;
					const snapLabel = snapshot.displayPriceLabel ? String(snapshot.displayPriceLabel).trim() : '';
					if (snapLabel && snapLabel !== '价格私密' && snapLabel !== '暂无价格') {
						merged.displayPriceLabel = snapLabel;
					} else if (!merged.displayPriceLabel || merged.displayPriceLabel === '价格私密') {
						merged.displayPriceLabel = '售价';
					}
					if (snapshot.price != null) merged.price = snapshot.price;
					if (snapshot.priceNum != null) merged.priceNum = snapshot.priceNum;
					if (this.specListHasPrice(snapshot.specDetailList) && !this.specListHasPrice(detail && detail.specDetailList)) {
						merged.specDetailList = this.mergeSpecPriceFallback(snapshot.specDetailList, detail && detail.specDetailList);
					}
				}
				return merged;
			},
			mergeSpecPriceFallback(snapshotSpecs, detailSpecs) {
				if (detailSpecs === null || detailSpecs === undefined) return snapshotSpecs;
				try {
					const previous = typeof snapshotSpecs === 'string' ? JSON.parse(snapshotSpecs) : snapshotSpecs;
					const latest = typeof detailSpecs === 'string' ? JSON.parse(detailSpecs) : detailSpecs;
					if (!Array.isArray(previous) || !Array.isArray(latest)) return detailSpecs;
					const valueKey = value => value === null || value === undefined ? '' : String(value);
					const rows = latest.map(row => {
						if (!row) return row;
						const matches = previous.filter(old => old && valueKey(old.specValue) === valueKey(row.specValue)
							&& valueKey(old.subSpecValue) === valueKey(row.subSpecValue));
						if (matches.length !== 1) return row;
						const merged = { ...row };
						// 价格兜底只补同组合的价格，图片、库存及组合列表始终以新详情为准。
						['price', 'price1', 'price2', 'price3', 'price4'].forEach(key => {
							if (!this.extractPositivePrice(merged[key]) && this.extractPositivePrice(matches[0][key])) {
								merged[key] = matches[0][key];
							}
						});
						return merged;
					});
					return typeof detailSpecs === 'string' ? JSON.stringify(rows) : rows;
				} catch (e) {
					return detailSpecs;
				}
			},
            async open(mode) {
                const sequence = this.specLoadSequence = (this.specLoadSequence || 0) + 1;
                const product = this.currentProduct;
                const productId = product && (product.id || product.productId);
				const snapshotPrice = this.getBaseProductPrice()
					|| this.pickPriceText(product && product.displayPrice)
					|| this.pickPriceText(product && product.price)
					|| '';
				this.openPriceFallback = snapshotPrice && snapshotPrice !== '价格私密' && snapshotPrice !== '暂无价格'
					? snapshotPrice
					: null;
                // 动态/列表快照常缺库存；拉详情补齐，但详情抹价时要保留快照里已展示的价格
                if (productId) {
                    try {
                        const res = await this.$get(`/product/${productId}`, {}, {showLoading: true, showError: false});
                        if (sequence !== this.specLoadSequence) return;
                        if (!isSuccessfulApiResponse(res) || !res.data) throw new Error((res && res.message) || '商品价格加载失败');
                        this.$emit('update:current-product', this.mergeProductDetail(product, res.data));
                        await this.$nextTick();
                    } catch (e) {
                        if (sequence === this.specLoadSequence) uni.showToast({title: e.message || '商品价格加载失败，请重试', icon: 'none'});
                        return;
                    }
                }
                if (sequence !== this.specLoadSequence) return;
                if(this.stableMarketingPrice){
                    this.mode=mode;this.quantity=1;this.remark='';
                    this.marketingSkuPrice=null;this.marketingProductPrice=null;this.marketingHasFlash=false;
                    try{
                        const context=await loadProductMarketing(this.currentProduct,u=>this.$get(u,{}, {showLoading:false,showError:false}),(u,d)=>this.$post(u,d,{showLoading:false,showError:false}));
                        if(sequence!==this.specLoadSequence)return;
                        this.marketingOffers=context.offers;this.marketingProductPrices=context.prices;
                        const id=String(this.currentProduct.id||this.currentProduct.productId);
                        this.marketingHasFlash=Object.prototype.hasOwnProperty.call(context.prices,id);
                        this.marketingProductPrice=this.marketingHasFlash?context.prices[id]:null;
                        this.checkAutoSelect();await this.$nextTick();
                        await this.refreshMarketingSku(true);
                        if(sequence!==this.specLoadSequence)return;
                    }catch(e){if(sequence===this.specLoadSequence)uni.showToast({title:e.message||'优惠加载失败，请重试',icon:'none'});return;}
                }
				this.show = true;
				this.mode = mode;
				this.quantity = 1;
				this.remark = "";

				// ✅ P1 #27修复: 加载默认地址
				this.loadDefaultAddress();

				this.$nextTick(() => {
					this.checkAutoSelect();
				});
			},
			close() {
                this.specLoadSequence = (this.specLoadSequence || 0) + 1;
				this.openPriceFallback = null;
				this.show = false;
			},
			onClose() {
				this.$emit('close');
			},
			/**
			 * ✅ P1 #27修复: 从Vuex store加载默认地址
			 */
			loadDefaultAddress() {
				try {
					const address = this.defaultAddress;
					if (address) {
						this.addressInfo = {
							name: address.name || '',
							mobile: address.mobile || '',
							province: address.province || '',
							city: address.city || '',
							area: address.area || '',
							address: address.address || ''
						};
						console.log('[规格对话框] 加载默认地址成功:', this.addressInfo);
					} else {
						console.warn('[规格对话框] 未找到默认地址');
						this.addressInfo = null;
					}
				} catch (error) {
					console.error('[规格对话框] 加载地址失败:', error);
					this.addressInfo = null;
				}
			},
			/**
			 * ✅ P1 #27修复: 获取完整地址字符串
			 */
			getFullAddress() {
				if (!this.addressInfo) return '';
				const {
					province,
					city,
					area,
					address
				} = this.addressInfo;
				return `${province || ''}${city || ''}${area || ''} ${address || ''}`.trim();
			},
			getSpecImageUrls(value) {
				const urls = parseMediaList(value).map(image => {
					const source = typeof image === 'string' ? image
						: (image && (image.fileUrl || image.filePath || image.url || image.path || image.src));
					if (!source || typeof source !== 'string' || getMediaType(image, this.uploadsrc) === 'video') return '';
					const url = source.trim();
					// 外链及签名原样使用；仅为本平台相对文件路径补齐访问地址。
					if (/^https?:\/\//i.test(url)) return url;
					return normalizeImageUrl(url.replace(/^\/(?=images\/)/, ''), this.uploadsrc);
				}).filter(Boolean);
				return Array.from(new Set(urls));
			},
			previewColorImages(color) {
				if (!color || !color.imageUrls || !color.imageUrls.length) return;
				// 预览与选色独立，避免看图时清空已选规格。
				uni.previewImage({ current: color.imageUrls[0], urls: color.imageUrls });
			},
			selectColor(colorName) {
				if (!this.currentProduct || !this.isColorAvailable(colorName)) return;
				console.log('selectColor', colorName, this.currentProduct.selectedColor);
				let newColor, newSize;

				if (this.currentProduct.selectedColor === colorName) {
					newColor = null;
					newSize = null;
				} else {
					newColor = colorName;
					newSize = null;
				}

				const updatedItem = {
					...this.currentProduct,
					selectedColor: newColor,
					selectedSize: newSize
				};

				// &#10060; 不要这样做：this.currentProduct = updatedItem;
				// 因为 currentProduct 是通过 props 传递的，不可直接修改

				// ✅ 生产级修复: 通过事件通知父组件更新
				// Vue 2的.sync修饰符对于kebab-case属性需要kebab-case事件名
				this.$emit('update:current-product', updatedItem);
				console.log('已发出 update:current-product 事件', updatedItem);
			},
			// selectSize(size) {
			// 	let newSize;

			// 	if (this.currentProduct.selectedSize === size) {
			// 		newSize = null;
			// 	} else {
			// 		newSize = size;
			// 	}

			// 	const updatedItem = {
			// 		...this.currentProduct,
			// 		selectedSize: newSize
			// 	};

			// 	// ✅ 生产级修复: 通过事件通知父组件更新
			// 	// Vue 2的.sync修饰符对于kebab-case属性需要kebab-case事件名
			// 	this.$emit('update:current-product', updatedItem);
			// },
			selectSize(size) {
				if (!this.currentProduct || !this.isSizeAvailable(size)) {
					uni.showToast({ title: '该规格暂无库存', icon: 'none' });
					return;
				}
				// 如果没有选中颜色，需要先自动选择一个有库存的颜色
				if (!this.currentProduct.selectedColor) {
					// 查找有该尺码库存的颜色
					for (const color of this.colorOptions) {
						const sizeData = color.sizes.find(s => String(s.size) === String(size) && this.isSpecOptionSelectable(s));
						if (sizeData) {
							// 自动选择第一个有库存的颜色
							const updatedItem = {
								...this.currentProduct,
								selectedColor: color.name,
								selectedSize: size
							};
							this.$emit('update:current-product', updatedItem);
							return;
						}
					}

					// 如果没有颜色有该尺码库存，提示用户
					uni.showToast({
						title: '该尺码暂无库存',
						icon: 'none'
					});
					return;
				}

				// 如果已经选中颜色，正常切换
				let newSize;
				if (this.currentProduct.selectedSize === size) {
					newSize = null;
				} else {
					newSize = size;
				}

				const updatedItem = {
					...this.currentProduct,
					selectedSize: newSize
				};

				this.$emit('update:current-product', updatedItem);
			},
			isColorAvailable(colorName) {
				const colorData = this.colorOptions.find(color => color.name === colorName);
				if (!colorData || !colorData.sizes || colorData.sizes.length === 0) return false;
				return colorData.sizes.some(s => this.isSpecOptionSelectable(s));
			},
			isSizeAvailable(size) {
				if (!this.currentProduct.selectedColor) {
					return this.colorOptions.some(color => {
						const sizeData = color.sizes && color.sizes.find(s => String(s.size) === String(size));
						return this.isSpecOptionSelectable(sizeData);
					});
				}

				// if (!this.currentProduct.selectedColor) {
				//    for (const color of this.colorOptions) {
				//      const sizeData = color.sizes.find(s => s.size === size);
				//      if (sizeData && sizeData.stock > 0) {
				//        return true;
				//      }
				//    }
				//    return false;
				//  }


				const colorData = this.colorOptions.find(color => color.name === this.currentProduct.selectedColor);
				if (!colorData) return false;

				const sizeData = colorData.sizes.find(s => String(s.size) === String(size));
				return this.isSpecOptionSelectable(sizeData);
			},
			getProductImage() {
				const media = this.getFirstProductMedia();
				if (!media) return 'https://static1.adidas.com.cn/ecp-product/cdn-image/article/GY6462/product/plp/0/GY6462_SLC_eCom_1659595644069.jpg?im=Resize=(1000,1000)';
				const video = this.isVideoMedia(media);
				const source = typeof media === 'string'
					? (video ? this.getVideoCoverUrl(media) : media)
					: (video
						? (media.coverUrl || media.thumbUrl || media.poster || this.getVideoCoverUrl(media.fileUrl || media.filePath || media.url))
						: (media.fileUrl || media.filePath || media.url || media.src || media.path));
				return this.getDisplayImageUrl(source) || 'https://static1.adidas.com.cn/ecp-product/cdn-image/article/GY6462/product/plp/0/GY6462_SLC_eCom_1659595644069.jpg?im=Resize=(1000,1000)';
			},
			getFirstProductMedia() {
				if (!this.currentProduct || !this.currentProduct.imageList) return null;
				try {
					const media = typeof this.currentProduct.imageList === 'string'
						? JSON.parse(this.currentProduct.imageList)
						: this.currentProduct.imageList;
					return Array.isArray(media) && media.length ? media[0] : null;
				} catch (e) {
					return null;
				}
			},
			isCurrentProductVideo() {
				return this.isVideoMedia(this.getFirstProductMedia());
			},
			isVideoMedia(media) {
				if (!media) return false;
				if (typeof media === 'object' && media.fileType === 'video') return true;
				const url = typeof media === 'string' ? media : (media.fileUrl || media.filePath || media.url || '');
				return /\.(mp4|mov|m4v|avi|mkv|webm|m3u8)(?:\?|$)/i.test(String(url));
			},
			getVideoCoverUrl(videoUrl) {
				const url = String(videoUrl || '').trim();
				if (!url) return '';
				if (url.includes('/api/files/')) return url.replace(/\.(mp4|mov|m4v|avi|mkv|webm)$/i, '.jpeg');
				return url + (url.includes('?') ? '&' : '?') + 'x-oss-process=video/snapshot,t_1000,w_0,h_0,f_jpg';
			},
			getDisplayImageUrl(value) {
				const url = String(value || '').trim();
				if (!url) return '';
				if (/^https?:\/\//i.test(url)) return url;
				return `${this.uploadsrc}${url.replace(/^\/?(?:uploads\/)?/, '')}`;
			},
			getSelectedPrice(original=false) {
                if(!original && this.marketingSkuPrice!==null)return this.marketingSkuPrice;
                if(!original && this.stableMarketingPrice && this.marketingHasFlash && this.marketingProductPrice!==null)return this.marketingProductPrice;
                if (!this.currentProduct) return null;
                if (!this.isPurchasePriceVisible() && !this.openPriceFallback) return null;

                const selected = this.getSelectedSizeData();
                if (selected) {
                    const price = this.getPriceValueFromSizeData(selected);
                    if (price > 0) return price;
					const baseFromSelected = this.getBaseProductPrice();
					if (baseFromSelected > 0) return baseFromSelected;
					return this.openPriceFallback || null;
                }
                if ((this.hasColorSpec || this.hasSizeSpec)
                    && (!this.hasColorSpec || !this.isBlankSpecValue(this.currentProduct.selectedColor))
                    && (!this.hasSizeSpec || !this.isBlankSpecValue(this.currentProduct.selectedSize))) return null;

				const displayPriceText = this.pickPriceText(this.currentProduct.displayPrice);
				if (displayPriceText && displayPriceText !== '价格私密' && displayPriceText !== '暂无价格') {
					return displayPriceText;
				}
				const priceText = this.pickPriceText(this.currentProduct.price);
				if (priceText && priceText !== '价格私密' && priceText !== '暂无价格') return priceText;
				const base = this.getBaseProductPrice();
				if (base > 0) return base;
				return this.openPriceFallback || null;
			},
			formatStockLabel(stock) {
				const parsed = parseStockValue(stock);
				// null = 未设置，按不限展示；仅明确 0 才是无货
				if (parsed === null) return this.inventoryDisplayConfig && this.inventoryDisplayConfig.mode === 'range' ? '库存充足' : '充足';
				if (parsed > 900000) return this.inventoryDisplayConfig && this.inventoryDisplayConfig.mode === 'range' ? '库存充足' : '充足';
				return getProductInventoryDisplayText(this.currentProduct, parsed, this.inventoryDisplayConfig);
			},
			toPurchaseMax(stock) {
				const parsed = parseStockValue(stock);
				if (parsed === null) return 999;
				if (parsed <= 0) return 0;
				if (parsed > 900000) return 999;
				return parsed;
			},
			resolveProductLevelStock() {
				const fromSpecs = sumDefinedSpecStocks(this.specItems);
				if (fromSpecs !== null) return fromSpecs;
				// 有规格但都未填库存 → 不限（勿当成 0/无货）
				if (this.specItems.length > 0) return null;
				const product = this.currentProduct || {};
				const raw = product.inventory !== undefined && product.inventory !== null
					? product.inventory
					: product.stock;
				return parseStockValue(raw);
			},
			notifyOutOfStock() {
				uni.showToast({ title: '库存不足，暂无法购买', icon: 'none' });
			},
			getStockInfo() {
				if (this.inventoryDisplayConfig && this.inventoryDisplayConfig.mode === 'hidden') return '';
				if (!this.currentProduct) return '充足';
				const single = !this.specItems.length || (!this.hasColorSpec && !this.hasSizeSpec);
				if (single) {
					return this.formatStockLabel(this.resolveProductLevelStock());
				}

				if (this.currentProduct.selectedSize != null) {
					try {
						const selectedSizeData = this.getSelectedSizeData();
						if (selectedSizeData) {
							return this.formatStockLabel(selectedSizeData.stock);
						}
					} catch (e) {
						console.error('获取库存信息失败:', e);
					}
				}

				return this.inventoryDisplayConfig && this.inventoryDisplayConfig.mode === 'range' ? '库存充足' : '充足';
			},
			getMaxQuantity() {
				if (!this.currentProduct) return 999;
				if (!this.specItems.length || (!this.hasColorSpec && !this.hasSizeSpec)) {
					return this.toPurchaseMax(this.resolveProductLevelStock());
				}

				if (this.currentProduct.selectedSize != null) {
					try {
						const selectedSizeData = this.getSelectedSizeData();
						if (selectedSizeData) {
							return this.toPurchaseMax(selectedSizeData.stock);
						}
					} catch (e) {
						console.error('获取最大数量失败:', e);
					}
				}

				return 999;
			},
			getPriceValueFromSizeData(sizeData) {
				if (!sizeData) return 0;
				const key = getActivePriceKey(this.currentProduct && this.currentProduct.displayPriceLabel);
				const raw = sizeData[key];
				const num = Number(raw);
				if (Number.isFinite(num) && num > 0) return num;
                return 0;
            },
			handleCart() {
				if (this.getMaxQuantity() <= 0) {
					this.notifyOutOfStock();
					return;
				}
				if (!this.currentProduct) {
					uni.showToast({ title: '商品信息异常', icon: 'none' });
					return;
				}
				if (this.getSelectedPrice() === null) {
					uni.showToast({ title: '价格不可见，请联系卖家', icon: 'none' });
					return;
				}
				if (!this.isSelectionComplete) {
					uni.showToast({
						title: '请先选择规格',
						icon: 'none'
					});
					return;
				}

				const productId = this.currentProduct.id || this.currentProduct.productId;
				if (!productId) {
					uni.showToast({ title: '商品信息异常，请刷新后重试', icon: 'none' });
					return;
				}

				const selectedColor = this.currentProduct.selectedColor;
				const selectedSize = this.currentProduct.selectedSize;
				const productSpec = (this.getSelectedSizeData() || {}).productSpec || '';

				const productData = {
					product: this.currentProduct,
					selectedColor: selectedColor,
					selectedSize: selectedSize,
					quantity: this.quantity,
					productId,
					price: this.getSelectedPrice(),
					productSpec
				};
				console.log('productData', productData)
				// 发送到后端进行登录验证
				this.$post('/cart/add', productData, {
					showLoading: false,
				}).then(data => {
					if (isSuccessfulApiResponse(data)) {
						uni.showToast({
							title: '加入成功',
							icon: 'success'
						});
						setTimeout(() => {
							this.$emit('add-to-cart', productData);
							this.close();
						}, 500);
					} else {
						uni.showToast({
							title: (data && data.message) || '加入失败，请重试',
							icon: 'none'
						});
					}
				}).catch(err => {
					let errMsg = '加入失败，请重试';
					if (err && err.message) {
						errMsg = err.message;
					}
					uni.showToast({
						title: errMsg,
						icon: 'none',
						duration: 2000
					});
				});

			},
			handleBuy() {
				console.log('[立即购买调试] 被调用', {
					isSelectionComplete: this.isSelectionComplete,
					hasColorSpec: this.hasColorSpec,
					hasSizeSpec: this.hasSizeSpec,
					selectedColor: this.currentProduct && this.currentProduct.selectedColor,
					selectedSize: this.currentProduct && this.currentProduct.selectedSize,
					maxQuantity: this.getMaxQuantity(),
					price: this.getSelectedPrice(),
					specDetailList: this.currentProduct && this.currentProduct.specDetailList ? String(this.currentProduct.specDetailList).slice(0, 120) : '',
					hasBuyNowListener: !!(this.$listeners && this.$listeners['buy-now'])
				});
				if (this.getMaxQuantity() <= 0) {
					this.notifyOutOfStock();
					return;
				}
				if (!this.currentProduct) {
					uni.showToast({ title: '商品信息异常', icon: 'none' });
					return;
				}
				if (this.getSelectedPrice() === null) {
					uni.showToast({ title: '价格不可见，请联系卖家', icon: 'none' });
					return;
				}
				if (!this.isSelectionComplete) {
					uni.showToast({
						title: '请先选择规格',
						icon: 'none'
					});
					return;
				}

				if (!this.quantity || this.quantity < 1) {
					uni.showToast({
						title: '请选择购买数量',
						icon: 'none'
					});
					return;
				}

				const product = this.currentProduct || {};
				const productId = product.id || product.productId;
				if (!productId) {
					uni.showToast({ title: '商品信息异常，请刷新后重试', icon: 'none' });
					return;
				}
				const orderData = {
					product,
					selectedColor: product.selectedColor,
					selectedSize: product.selectedSize,
					quantity: this.quantity,
					price: this.getSelectedPrice(),
					remark: this.remark,
                    productSpec: (this.getSelectedSizeData() || {}).productSpec || ''
				};

				if (this.$listeners && this.$listeners['buy-now']) {
					this.$emit('buy-now', orderData);
					this.close();
					return;
				}

				let productImage = '';
				if (Array.isArray(product.images) && product.images.length > 0) {
					productImage = product.images[0];
				} else if (product.imageList) {
					try {
						const parsed = typeof product.imageList === 'string' ? JSON.parse(product.imageList) : product.imageList;
						if (Array.isArray(parsed) && parsed.length > 0) {
							productImage = parsed[0];
						}
					} catch (e) {}
				} else if (product.productImage) {
					productImage = product.productImage;
				}

				const rawName = [product.name, product.productName, product.title, product.description]
					.map(value => String(value || '').replace(/\s+/g, ' ').trim())
					.find(value => value && value !== '未命名商品') || '';
				// 描述可能很长，地址栏只带一段标题；确认页会再按商品详情补全完整名称
				const productName = rawName.slice(0, 40);
				// 小程序 navigateTo URL 长度有限，图片只保留短路径，避免整段 description 撑爆参数
				const shortImage = String(productImage || '').trim().slice(0, 300);
				const confirmData = {
					source: 'buyNow',
					sellerId: product.createUserId || product.sellerId || null,
					buyerRemark: this.remark,
					items: [{
						productId,
						productName,
						productImage: shortImage,
						specText: orderData.productSpec,
						price: orderData.price,
						quantity: orderData.quantity
					}]
				};

				let url = '';
				try {
					url = `/subpages/order/confirm?data=${encodeURIComponent(JSON.stringify(confirmData))}`;
				} catch (e) {
					uni.showToast({
						title: '订单数据异常',
						icon: 'none'
					});
					return;
				}

				this.close();

				uni.showLoading({
					title: '跳转中...',
					mask: true
				});

				const fallback = (err) => {
					uni.hideLoading();
					console.error('[立即购买] 跳转确认页失败', err, url.length);
					uni.showToast({
						title: '跳转失败: ' + (err && err.errMsg ? err.errMsg : '未知错误'),
						icon: 'none',
						duration: 3000
					});
				};

				uni.navigateTo({
					url,
					success: () => {
						uni.hideLoading();
					},
					fail: (err) => {
						uni.redirectTo({
							url,
							success: () => {
								uni.hideLoading();
							},
							fail: fallback
						});
					}
				});
			},
			/**
			 * 检查并自动选中唯一的规格/颜色
			 */
			checkAutoSelect() {
				if (!this.currentProduct || !this.currentProduct.specDetailList) return;

				let updatedItem = {
					...this.currentProduct
				};
				let hasChange = false;

				// 1. 尝试自动选择颜色
				const colors = this.colorOptions;
				if (colors.length === 1 && !updatedItem.selectedColor) {
					updatedItem.selectedColor = colors[0].name;
					hasChange = true;
				}

				// 2. 尝试自动选择尺码
				let targetColor = updatedItem.selectedColor;
				let availableSizes = [];

				if (targetColor) {
					try {
						const specList = this.currentProduct.specDetailList;
						const specData = transformSpecData(specList);
						const colorData = specData.find(c => c.name === targetColor);
						if (colorData && colorData.sizes) {
							availableSizes = colorData.sizes.filter(s => this.isSpecOptionSelectable(s)).map(s => s.size);
						}
					} catch (e) {
						console.error('自动选择时解析规格失败', e);
					}
				} else {
					if (colors.length === 0) {
						availableSizes = this.sizeOptions;
					} else {
						availableSizes = [];
					}
				}

				if (availableSizes.length === 1 && !updatedItem.selectedSize) {
					updatedItem.selectedSize = availableSizes[0];
					hasChange = true;
				}

				if (hasChange) {
					this.$emit('update:current-product', updatedItem);
				}
			}
		}
	};
</script>

<style scoped lang="scss">
.spec-original-price{font-size:24rpx;color:#999;font-weight:400;text-decoration:line-through;margin-left:12rpx;}
	.footer {
		display: flex;
		padding: 20rpx 30rpx;
		gap: 20rpx;
		background: #fff;
		border-top: 1rpx solid #f0f0f0;

		.footer-action {
			flex: 1;
		}

		.button {
			width: 100%;
			font-size: 30rpx;
			height: 88rpx;

			&.is-muted {
				opacity: 0.55;
			}
		}
	}

	.quantity-row {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 30rpx 0;
		border-top: 1rpx solid #f5f5f5;
		margin-top: 10rpx;

		.quantity-label {
			font-size: 30rpx;
			font-weight: bold;
			color: #333;
		}
	}

	.address {
		display: flex;
		align-items: center;
		padding: 30rpx;
		background: #fff;

		.info {
			margin-left: 20rpx;
			flex: 1;

			.row-1 {
				font-size: 32rpx;
				font-weight: bold;
				color: #333;
				margin-bottom: 8rpx;
			}

			.row-2 {
				font-size: 26rpx;
				color: #666;
			}
		}
	}

	.product-info {
		display: flex;
		gap: 20rpx;
		margin-bottom: 30rpx;
		padding-bottom: 30rpx;
		border-bottom: 1rpx solid #f5f5f5;

		.image {
			position: relative;
			width: 160rpx;
			height: 160rpx;
			border-radius: 12rpx;
			overflow: hidden;
			background: #f0f0f0;
			flex-shrink: 0;

			image {
				width: 100%;
				height: 100%;
			}

			.video-cover-play {
				position: absolute;
				left: 50%;
				top: 50%;
				width: 48rpx;
				height: 48rpx;
				margin-left: -24rpx;
				margin-top: -24rpx;
				border-radius: 50%;
				background: rgba(0, 0, 0, 0.48);
				display: flex;
				align-items: center;
				justify-content: center;
				pointer-events: none;
			}
		}

		.right {
			flex: 1;
			display: flex;
			flex-direction: column;
			justify-content: center;

			.price {
				font-size: 40rpx;
				font-weight: bold;
				color: #e53e30;
				margin-bottom: 8rpx;
			}
			.price-hidden {
				font-size: 32rpx;
				font-weight: 500;
				color: #999;
				margin-bottom: 8rpx;
			}

			.selected-spec {
				font-size: 26rpx;
				color: #999;
				margin-bottom: 6rpx;
			}

			.stock-label {
				font-size: 26rpx;
				color: #999;
			}
		}
	}

	.spec-list {
		.spec-item {
			margin-bottom: 30rpx;

			.spec-name {
				font-size: 30rpx;
				font-weight: bold;
				margin-bottom: 20rpx;
				color: #333;
			}

			.tag-list {
				display: flex;
				flex-wrap: wrap;
				gap: 20rpx;

				.tag-item {
					box-sizing: border-box;
					padding: 0 24rpx;
					height: 60rpx;
					line-height: 58rpx;
					border-radius: 8rpx;
					border: 1rpx solid #c8c8c8;
					background-color: #fff;
					color: #333;
					font-size: 26rpx;
					text-align: center;
					min-width: 100rpx;

					&.active {
						background-color: #d9efff;
						border-color: #168ee3;
						box-shadow: inset 0 0 0 2rpx #168ee3;
						color: #185abd;
						position: relative;

						&::after {
							content: '';
							position: absolute;
							right: 0;
							bottom: 0;
							width: 0;
							height: 0;
							border-style: solid;
							border-width: 0 0 20rpx 20rpx;
							border-color: transparent transparent #fff transparent;
						}
					}

					&.disabled {
						background-color: #fff;
						color: #888;
						text-decoration: none;
					}

					&.color-tag {
						display: inline-flex;
						align-items: center;
						justify-content: flex-start;
						box-sizing: border-box;
						flex: 0 0 auto;
						width: auto;
						min-width: 120rpx;
						max-width: calc((100% - 60rpx) / 4);
						height: auto;
						min-height: 60rpx;
						line-height: 36rpx;
						padding: 12rpx 24rpx;
						color: #333;
						font-size: 26rpx;
						font-weight: 500;

						&.disabled {
							background-color: #fff;
							border-color: #c8c8c8;
							color: #666;
							text-decoration: none;
						}

						&.active {
							background-color: #d9efff;
							border-color: #168ee3;
							color: #185abd;
						}

						&.has-image {
							min-height: 88rpx;
							padding: 8rpx;
						}

						.color-image {
							width: 72rpx;
							height: 72rpx;
							flex-shrink: 0;
							margin-right: 12rpx;
							border-radius: 6rpx;
							background: #fff;
						}

						.color-label {
							flex: 1;
							min-width: 0;
							color: inherit;
							text-align: left;
							white-space: nowrap;
							overflow: hidden;
							text-overflow: ellipsis;
						}
					}
				}
			}
		}
	}

	.safe-area-inset-bottom {
		height: env(safe-area-inset-bottom);
		background: #fff;
	}
.select-marketing-error{color:#d83232;font-size:24rpx;padding:16rpx 0}
</style>
