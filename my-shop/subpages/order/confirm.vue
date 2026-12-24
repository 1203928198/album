<template>
	<view class="confirm-container">
		<!-- 顶部导航栏 -->
		<view class="nav-bar" :style="{ 'padding-top': statusBarHeight + 'px' }">
			<view class="nav-content">
				<u-icon @click="goBack" style="position: absolute; left: 30rpx" name="arrow-left" size="45"></u-icon>
				<view class="nav-title">确认订单</view>
			</view>
		</view>

		<!-- 收货地址（自提时隐藏） -->
		<view v-if="deliveryType !== 'pickup'" class="address-section" @click="openAddressSelector">
			<view v-if="selectedAddress" class="address-card">
				<image src="https://qaw.wwyxc.xyz/api/files/images/public/address.png" class="address-icon"></image>
				<view class="address-info">
					<view class="name-phone">
						<text class="name">{{ selectedAddress.name }}</text>
						<text class="phone">{{ selectedAddress.mobile }}</text>
						<view v-if="selectedAddress.isDefault" class="default-tag">默认</view>
					</view>
					<view class="address-detail">{{ getAddressFullText(selectedAddress) }}</view>
					<text v-if="notDeliveryTip" class="not-delivery-tip">{{ notDeliveryTip }}</text>
				</view>
				<u-icon name="arrow-right" size="28" color="#999"></u-icon>
			</view>
			<view v-else class="no-address">
				<u-icon name="plus-circle" size="40" color="#3576f5"></u-icon>
				<text class="add-text">请添加收货地址</text>
				<u-icon name="arrow-right" size="28" color="#999"></u-icon>
			</view>
		</view>

		<!-- 配送方式：可点时显示为一行，点击弹出选择弹窗 -->
		<view v-if="requireDeliveryTypeSelector" class="delivery-row" @click="showDeliveryDialog = true">
			<view class="delivery-row-left">
				<text class="delivery-row-label">配送方式</text>
				<text class="delivery-row-value">{{ deliveryType === 'pickup' ? '自提' : '快递' }}</text>
			</view>
			<u-icon name="arrow-right" size="28" color="#999"></u-icon>
		</view>

		<!-- 无自提入口（店铺未开自提）时快递提示语直接展示 -->
		<view v-if="expressOrderTip && !requireDeliveryTypeSelector" class="order-tip-notice">
			<view class="order-tip-notice__header">
				<u-icon name="info-circle" size="26" color="#e67a22"></u-icon>
				<text>下单提示</text>
			</view>
			<text class="order-tip-notice__content">{{ expressOrderTip }}</text>
		</view>

		<!-- 已选快递：快递提示语展示在配送方式下方 -->
		<view v-if="expressOrderTip && requireDeliveryTypeSelector && deliveryType === 'express'" class="delivery-type-tip">
			<text class="delivery-type-tip-content">{{ expressOrderTip }}</text>
		</view>

		<!-- 已选自提：提货点列表勾选 + 地图 + 取货人 -->
		<view v-if="deliveryType === 'pickup'" class="pickup-brief">
			<view v-if="pickupOrderTip" class="delivery-type-tip">
				<text class="delivery-type-tip-content">{{ pickupOrderTip }}</text>
			</view>
			<view class="pickup-point-select">
				<text class="pickup-select-title">选择提货点</text>
				<view
					v-for="point in pickupPoints"
					:key="point.id"
					class="pickup-point-option"
					:class="{ active: selectedPickupPoint && selectedPickupPoint.id === point.id }"
					@click="selectPickupPoint(point)"
				>
					<view class="pickup-point-check">
						<u-icon
							:name="selectedPickupPoint && selectedPickupPoint.id === point.id ? 'checkmark-circle-fill' : 'checkmark-circle'"
							size="22"
							:color="selectedPickupPoint && selectedPickupPoint.id === point.id ? '#3576f5' : '#ccc'"
						></u-icon>
					</view>
					<view class="pickup-point-body">
						<text class="pickup-brief-name">{{ point.warehouseName || point.name }}</text>
						<text class="pickup-brief-addr">{{ formatPickupPointAddress(point) }}</text>
						<text v-if="point.phone" class="pickup-brief-addr">电话：{{ point.phone }}</text>
						<text v-if="point.businessHours" class="pickup-brief-addr">营业时间：{{ point.businessHours }}</text>
					</view>
				</view>
				<view v-if="!pickupPoints.length" class="pickup-brief-card" @click="loadPickupPoints">
					<text class="pickup-brief-name">暂无提货点，点击重试</text>
				</view>
			</view>
			<view v-if="selectedPickupPoint && selectedPickupPoint.latitude && selectedPickupPoint.longitude" class="pickup-map-block">
				<map
					class="pickup-map"
					:latitude="Number(selectedPickupPoint.latitude)"
					:longitude="Number(selectedPickupPoint.longitude)"
					:markers="pickupMapMarkers"
					:scale="15"
					show-location
				></map>
				<view class="pickup-nav-btn" @click="openPickupMap">打开地图导航</view>
			</view>
			<view class="pickup-contact-block">
				<text class="pickup-select-title">取货人信息</text>
				<view class="pickup-field">
					<text class="pickup-label">姓名{{ pickupNeedContact ? '*' : '' }}</text>
					<input class="pickup-input" v-model="pickupContactName" placeholder="请输入取货人姓名" />
				</view>
				<view class="pickup-field">
					<text class="pickup-label">手机号{{ pickupNeedContact ? '*' : '' }}</text>
					<input class="pickup-input" type="number" v-model="pickupContactPhone" placeholder="请输入取货人手机号" />
				</view>
			</view>
		</view>

		<!-- 配送方式选择弹窗 -->
		<u-popup v-model="showDeliveryDialog" mode="bottom" border-radius="24" :safe-area-inset-bottom="true">
			<view class="delivery-dialog">
				<view class="delivery-dialog-title">选择配送方式</view>
				<view class="delivery-dialog-body">
					<view v-if="deliveryOptions && deliveryOptions.expressEnabled" class="dlv-option" :class="{ 'dlv-option--active': deliveryType === 'express' }" @click="onDeliveryTypeChange('express')">
						<view class="dlv-option-head">
							<text class="dlv-option-name">快递</text>
							<u-icon v-if="deliveryType === 'express'" name="checkmark-circle-fill" size="20" color="#3576f5"></u-icon>
						</view>
						<view v-if="deliveryType === 'express' && expressOrderTip" class="delivery-type-tip">
							<text class="delivery-type-tip-content">{{ expressOrderTip }}</text>
						</view>
					</view>

					<view v-if="deliveryOptions && deliveryOptions.pickupEnabled" class="dlv-option" :class="{ 'dlv-option--active': deliveryType === 'pickup' }" @click="onDeliveryTypeChange('pickup')">
						<view class="dlv-option-head">
							<text class="dlv-option-name">自提</text>
							<u-icon v-if="deliveryType === 'pickup'" name="checkmark-circle-fill" size="20" color="#3576f5"></u-icon>
						</view>
						<view v-if="deliveryType === 'pickup'" class="dlv-pickup-form">
							<view v-if="pickupOrderTip" class="delivery-type-tip">
								<text class="delivery-type-tip-content">{{ pickupOrderTip }}</text>
							</view>
							<view class="pickup-field">
								<text class="pickup-label">提货点</text>
								<picker mode="selector" :range="pickupPoints" range-key="name" @change="onPickupPointChange">
									<view class="pickup-picker" :class="{ 'pickup-picker--empty': !selectedPickupPoint }">
										<view class="pickup-picker-info">
											<text class="pickup-picker-value">{{ selectedPickupPoint ? selectedPickupPoint.name : '请选择提货点' }}</text>
											<text v-if="selectedPickupPoint" class="pickup-picker-addr">{{ formatPickupPointAddress(selectedPickupPoint) }}</text>
											<text v-if="selectedPickupPoint && selectedPickupPoint.businessHours" class="pickup-picker-addr">营业时间：{{ selectedPickupPoint.businessHours }}</text>
										</view>
										<u-icon name="arrow-down" size="24" color="#999"></u-icon>
									</view>
								</picker>
							</view>
							<view v-if="pickupNeedContact" class="pickup-field">
								<text class="pickup-label">客户姓名<text class="pickup-required">*</text></text>
								<input class="pickup-input" v-model="pickupContactName" placeholder="请输入取货人姓名" />
							</view>
							<view v-if="pickupNeedContact" class="pickup-field">
								<text class="pickup-label">手机号<text class="pickup-required">*</text></text>
								<input class="pickup-input" type="number" v-model="pickupContactPhone" placeholder="请输入取货人手机号" />
							</view>
						</view>
					</view>
				</view>
				<view class="delivery-dialog-footer">
					<view class="dlv-confirm-btn" @click="showDeliveryDialog = false">完成</view>
				</view>
			</view>
		</u-popup>

		<!-- 卖家下单提示：随本次订单试算结果返回，保留原始换行 -->
		<view v-if="sellerOrderTip" class="order-tip-notice">
			<view class="order-tip-notice__header">
				<u-icon name="info-circle" size="26" color="#e67a22"></u-icon>
				<text>下单提示</text>
			</view>
			<text class="order-tip-notice__content">{{ sellerOrderTip }}</text>
		</view>

		<!-- 商品列表 -->
		<view class="goods-section">
			<view class="goods-list">
				<view v-for="(item, index) in orderItems" :key="index" class="goods-item">
					<view class="goods-media" @click="openOrderVideo(item.productImage)">
						<image :src="parseProductImage(item.productImage)" class="goods-image" mode="aspectFill"></image>
						<view v-if="getOrderMedia(item.productImage).videoUrl" class="goods-video-play"><view class="goods-video-triangle"></view></view>
					</view>
					<view class="goods-info">
						<view class="goods-name"><text v-if="isSeckillItem(item)" class="marketing-seckill-label">秒杀</text>{{ item.productName || '未命名商品' }}</view>
						<view class="goods-spec" v-if="item.specText">{{ item.specText }}</view>
						<view class="goods-price-row">
							<text class="goods-price">{{ $formatPrice(quotedUnitPrice(item, index)) }}</text>
							<view class="qty-stepper" @click.stop>
								<text class="qty-btn" @click="changeItemQuantity(index, -1)">-</text>
								<text class="qty-num">{{ item.quantity }}</text>
								<text class="qty-btn" @click="changeItemQuantity(index, 1)">+</text>
							</view>
						</view>
					</view>
				</view>
			</view>
		</view>

		<!-- 清关实名信息：由订单商品实际使用的运费模板决定是否显示 -->
		<view v-if="requireBuyerIdentity" class="identity-section">
			<view class="identity-header">
				<view>
					<view class="identity-title">清关实名信息</view>
					<view class="identity-tip">该商品的运费模板要求填写，用于清关核验</view>
				</view>
				<text class="identity-required">必填</text>
			</view>
			<view class="identity-field">
				<text class="identity-label">买家姓名</text>
				<input
					v-model="buyerRealName"
					class="identity-input"
					placeholder="请输入与身份证一致的姓名"
					placeholder-class="identity-placeholder"
					maxlength="64"
				/>
			</view>
			<view class="identity-field identity-field-last">
				<text class="identity-label">身份证号</text>
				<input
					v-model="buyerIdCard"
					class="identity-input"
					placeholder="请输入18位身份证号"
					placeholder-class="identity-placeholder"
					maxlength="18"
					@blur="normalizeBuyerIdCard"
				/>
			</view>
		</view>

		<!-- 订单备注 -->
		<view class="remark-section">
			<view class="remark-label">订单备注</view>
			<input
				type="text"
				v-model="buyerRemark"
				placeholder="选填，请先和卖家协商一致"
				placeholder-class="remark-placeholder"
				class="remark-input"
				maxlength="100"
			/>
		</view>

		<!-- 价格明细 -->
		<view class="price-section">
			<view class="price-row">
				<text class="price-label">商品总价</text>
				<text class="price-value">{{ $formatPrice(goodsTotalPrice) }}</text>
			</view>
			<view class="price-row">
					<view><text class="price-label">运费</text><text v-if="usesFreeShippingCoupon" class="marketing-shipping-badge">已使用包邮券</text></view>
					<text class="price-value">{{ shippingFeeLoading ? '计算中...' : (deliveryType === 'express' && !selectedAddress ? '选地址后计算' : (shippingFee > 0 ? $formatPrice(shippingFee) : '免运费')) }}</text>
				</view>
			<view class="price-row" @click="openMarketingSelector('promotion')">
				<text class="price-label">店铺活动</text>
				<text class="price-value">{{ promotionId ? ('减 ¥' + (marketingQuote ? marketingQuote.promotionDiscount : '—')) : '选择活动' }} ›</text>
			</view>
			<view class="price-row" @click="openMarketingSelector('coupon')">
				<text class="price-label">优惠券</text>
				<text class="price-value">{{ userCouponId ? ('减 ¥' + (marketingQuote ? marketingQuote.couponDiscount : '—')) : '选择优惠券' }} ›</text>
			</view>
			<view v-if="shippingQuoteError" class="marketing-error" @click="refreshShippingQuote()">{{ shippingQuoteError }} · 点击重试</view>
		</view>

		<view v-if="marketingSelector" class="marketing-mask" @click.self="closeMarketingSelector">
			<view class="marketing-sheet">
				<view class="marketing-sheet-header"><text>{{ marketingSelector === 'promotion' ? '选择活动' : '选择优惠券' }}</text><text @click="closeMarketingSelector">关闭</text></view>
				<view v-if="marketingOptionsLoading" class="marketing-note">正在核对可用条件…</view>
				<view v-if="marketingOptionsError" class="marketing-error" @click="openMarketingSelector(marketingSelector)">{{ marketingOptionsError }} · 点击重试</view>
				<view v-if="marketingSelector === 'coupon'" class="marketing-coupon-tabs">
					<text :class="{'marketing-coupon-tab-active': marketingCouponTab === 'available'}" @click="marketingCouponTab = 'available'">可用优惠券（{{ availableCouponCount }}）</text>
					<text :class="{'marketing-coupon-tab-active': marketingCouponTab === 'unavailable'}" @click="marketingCouponTab = 'unavailable'">不可用优惠券（{{ unavailableCouponCount }}）</text>
				</view>
				<scroll-view scroll-y class="marketing-options">
					<view v-if="marketingSelector !== 'coupon' || marketingCouponTab === 'available'" class="marketing-option" @click="selectMarketingOption(null, marketingSelector)">本次不使用 <text v-if="!(marketingSelector === 'promotion' ? promotionId : userCouponId)">✓</text></view>
					<view v-for="option in visibleMarketingOptions" :key="option.id" class="marketing-option" :class="{ 'marketing-option-disabled': option.reason }" @click="selectMarketingOption(option, marketingSelector)">
						<view>{{ option.title }} <text v-if="String(option.id) === String(marketingSelector === 'promotion' ? promotionId : userCouponId)">✓</text></view>
						<view class="marketing-note">{{ option.reason || ('优惠 ¥' + option.discount) }}</view>
					</view>
					<view v-if="!marketingOptionsLoading && !marketingOptionsError && !visibleMarketingOptions.length" class="marketing-note">暂无{{ marketingSelector === 'promotion' ? '活动' : (marketingCouponTab === 'available' ? '可用优惠券' : '不可用优惠券') }}</view>
				</scroll-view>
			</view>
		</view>

		<!-- 底部结算栏 -->
		<view class="bottom-bar" :class="{ 'bottom-bar-show': pageReady }">
			<view class="total-info">
				<text class="total-label">合计：</text>
				<text class="total-price">{{ $formatPrice(totalPrice) }}</text>
				<text v-if="totalDiscount>0" class="marketing-total-discount">共优惠 {{ $formatPrice(totalDiscount) }}</text>
			</view>
			<view class="submit-btn" :class="{ disabled: !canSubmit }" @click="submitOrder">
				提交订单
			</view>
		</view>

		<!-- 商户未开通收款弹窗 -->
		<view v-if="showMerchantTipModal" class="merchant-tip-mask" @click.self="closeMerchantTipModal">
			<view class="merchant-tip-modal">
				<view class="merchant-tip-title">提醒Ta开通在线收款</view>
				<view class="merchant-tip-content">Ta还未开通在线收款，开通后可以直接付款给Ta</view>
				<view class="merchant-tip-btns">
					<view class="merchant-tip-btn cancel-btn" @click="cancelMerchantTip">取消</view>
					<!-- #ifdef MP-WEIXIN -->
					<button class="merchant-tip-btn confirm-btn share-btn" open-type="share">提醒Ta开通</button>
					<!-- #endif -->
					<!-- #ifndef MP-WEIXIN -->
					<view class="merchant-tip-btn confirm-btn share-btn" @tap.stop="handleMerchantTipShare">提醒Ta开通</view>
					<!-- #endif -->
				</view>
			</view>
		</view>

		<view v-if="orderVideoUrl" class="order-video-mask">
			<view class="order-video-player">
				<video id="orderConfirmVideo" :src="orderVideoUrl" :poster="orderVideoPoster"
					:autoplay="false" :controls="true" :show-center-play-btn="true" class="order-video">
					<cover-view class="order-video-close" @click.stop="closeOrderVideo">关闭</cover-view>
				</video>
			</view>
		</view>

		<!-- 离屏Canvas用于生成分享图片 -->
		<canvas canvas-id="shareCanvas" style="position: fixed; left: -9999px; top: -9999px; width: 500px; height: 400px;"></canvas>

	</view>
</template>

<script>
import { imageUtil } from '@/utils/imageUtil.js';
import { launchAppMiniProgramPay, launchH5MiniProgramPay } from '@/utils/paymentBridge.js'
import { validateIdCard } from '@/utils/validate.js';
import { getSellerPickupPoints } from '@/api/deliveryTemplate.js';
import { isSeckillOrderItem } from '@/utils/marketingOrderDetail';
import { toUserMessage, logError } from '@/utils/errorMessages.js';
import { confirmPayThenRedirect } from '@/utils/waitPaymentConfirm.js';
import { shareMiniProgramToWeChatFriend } from '@/utils/shareUtil.js';

export default {
	data() {
		return {
			statusBarHeight: 0,
			// 页面是否准备好（用于延迟显示底部栏，避免页面切换时闪烁）
			pageReady: false,
			// 订单来源: buyNow / cart
			source: '',
			// 卖家ID
			sellerId: null,
			// 购物车项ID列表（购物车来源时使用）
			cartItemIds: [],
			// 商品列表
			orderItems: [],
			orderVideoUrl: '',
			orderVideoPoster: '',
			// 选中的地址
			selectedAddress: null,
			// 买家备注
			buyerRemark: '',
			// 当前订单所属卖家的下单提示，由服务端根据商品卖家返回
			sellerOrderTip: '',
			// 由商品所选运费模板决定是否必须填写的清关实名信息
			requireBuyerIdentity: false,
			buyerRealName: '',
			buyerIdCard: '',
			// 运费
			shippingFee: 0,
			// 运费由后端按模板和收货地址试算，未完成试算前不可提交
			shippingFeeLoading: false,
			shippingQuoteReady: false,
			shippingQuoteError: '',
			quoteRequestSequence: 0,
			marketingQuote: null,
			promotionId: null,
			userCouponId: null,
			marketingSelector: '',
			marketingCouponTab: 'available',
			marketingOptions: [],
			marketingOptionsLoading: false,
			marketingOptionsError: '',
			marketingOptionsSequence: 0,
			// 配送方式：express-快递 / pickup-自提
			deliveryType: 'express',
			// 配送方式选择弹窗
			showDeliveryDialog: false,
			// 服务端返回的配送方式配置
			deliveryOptions: {},
			expressOrderTip: '',
			pickupOrderTip: '',
			pickupNeedContact: false,
			notDeliveryTip: '',
			defaultDeliveryApplied: false,
			// 自提相关
			pickupPoints: [],
			selectedPickupPoint: null,
			pickupContactName: '',
			pickupContactPhone: '',
			// 是否正在提交
			submitting: false,
			// 商户未开通收款弹窗
			showMerchantTipModal: false,
			// 已创建的订单号（用于弹窗取消时跳转）
			createdOrderNo: '',
			// 分享图片路径
			shareImagePath: '',
			miniProgramPayReturnHandler: null,
			lastHandledMiniProgramPaySignature: ''
		};
	},

	computed: {
		availableCouponCount() { return this.marketingOptions.filter(option => !option.reason).length; },
		unavailableCouponCount() { return this.marketingOptions.filter(option => !!option.reason).length; },
		visibleMarketingOptions() {
			if (this.marketingSelector !== 'coupon') return this.marketingOptions;
			return this.marketingOptions.filter(option => this.marketingCouponTab === 'unavailable' ? !!option.reason : !option.reason);
		},
		usesFreeShippingCoupon() {
			const quote = this.marketingQuote;
			return !!(quote && quote.userCouponId && quote.couponRuleType === 'FREE_SHIPPING' && !quote.couponUnavailableReason);
		},
		totalDiscount() {
			if (!this.marketingQuote) return 0;
			return (Math.round(Number(this.marketingQuote.promotionDiscount)*100)+Math.round(Number(this.marketingQuote.couponDiscount)*100))/100;
		},
		// 商品总价
		goodsTotalPrice() {
			if (this.marketingQuote) return Number(this.marketingQuote.goodsTotalAmount);
			return this.orderItems.reduce((sum, item) => {
				return sum + parseFloat(item.price || 0) * (item.quantity || 1);
			}, 0);
		},
		// 订单总价
		totalPrice() {
			if (this.marketingQuote) return Number(this.marketingQuote.totalAmount);
			return this.goodsTotalPrice + this.shippingFee;
		},
		pickupMapMarkers() {
			const p = this.selectedPickupPoint;
			if (!p || p.latitude == null || p.longitude == null) return [];
			return [{
				id: 1,
				latitude: Number(p.latitude),
				longitude: Number(p.longitude),
				title: p.warehouseName || p.name || '提货点',
				width: 28,
				height: 28
			}];
		},
		// 是否可提交
		canSubmit() {
			const base = this.orderItems.length > 0 && this.shippingQuoteReady && !this.shippingFeeLoading && !this.submitting;
			if (!base) return false;
			if (this.deliveryType === 'pickup') {
				if (!this.selectedPickupPoint) return false;
				if (this.pickupNeedContact && (!String(this.pickupContactName || '').trim() || !String(this.pickupContactPhone || '').trim())) return false;
				return true;
			}
			return !!this.selectedAddress;
		},
		// 是否需要显示配送方式选择器
		requireDeliveryTypeSelector() {
			const options = this.deliveryOptions || {};
			if (!options.pickupEnabled) return false;
			return true;
		}
	},

	onLoad(options) {
		this.initNavBar();
		this.parseOrderData(options);
		this.loadDefaultAddress();

		this.miniProgramPayReturnHandler = (payload = {}) => {
			this.handleMiniProgramPayReturn(payload);
		};
		uni.$on('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler);

		// 监听地址选择事件
		uni.$on('addressSelected', this.onAddressSelected);
	},

	onHide() {
		this.closeOrderVideo();
	},

	onUnload() {
		this.quoteRequestSequence++;
		this.marketingOptionsSequence++;
		this.closeOrderVideo();
		// 移除事件监听
		uni.$off('addressSelected', this.onAddressSelected);
		if (this.miniProgramPayReturnHandler) {
			uni.$off('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler);
			this.miniProgramPayReturnHandler = null;
		}
	},

	onReady() {
		// 页面渲染完成后显示底部栏，避免页面切换时闪烁
		setTimeout(() => {
			this.pageReady = true;
		}, 300);
	},

	// 从地址编辑页返回时不需要重新加载，地址选择通过 addressSelected 事件处理
	onShow() {
		// 如果还没有选中地址，尝试加载默认地址
		if (!this.selectedAddress) {
			this.loadDefaultAddress();
		}
		this.consumeMiniProgramPayReturn();
	},

	methods: {
		consumeMiniProgramPayReturn() {
			const payload = uni.getStorageSync('__mini_program_pay_return__');
			if (payload) {
				this.handleMiniProgramPayReturn(payload);
			}
		},
		handleMiniProgramPayReturn(payload = {}) {
			if (!payload) {
				return false;
			}
			if (payload.payResult === 'cancel') {
				const signature = [
					payload.payResult || '',
					payload.bizType || '',
					payload.orderNo || '',
					payload.bridgeNo || ''
				].join('|');
				if (signature && signature === this.lastHandledMiniProgramPaySignature) {
					return false;
				}
				this.lastHandledMiniProgramPaySignature = signature;
				uni.removeStorageSync('__mini_program_pay_return__');
				try { uni.hideLoading(); } catch (e) {}
				this.submitting = false;
				uni.showToast({
					title: '你已取消支付',
					icon: 'none'
				});
				return true;
			}
			if (payload.payResult !== 'success') {
				return false;
			}
			if (payload.bizType === 'virtual_membership') {
				return false;
			}
			if (payload.orderNo && this.createdOrderNo && String(payload.orderNo) !== String(this.createdOrderNo)) {
				return false;
			}

			const signature = [
				payload.payResult || '',
				payload.bizType || '',
				payload.orderNo || '',
				payload.bridgeNo || ''
			].join('|');
			if (signature && signature === this.lastHandledMiniProgramPaySignature) {
				return false;
			}
			this.lastHandledMiniProgramPaySignature = signature;

			uni.removeStorageSync('__mini_program_pay_return__');
			try { uni.hideLoading(); } catch (e) {}
			this.submitting = false;
			uni.$emit('refreshOrderList');
			const targetOrderNo = payload.orderNo || this.createdOrderNo;
			if (targetOrderNo) {
				confirmPayThenRedirect(this, {
					orderNo: targetOrderNo,
					totalAmount: this.totalAmount
				});
			}
			return true;
		},
		goBack() {
			uni.navigateBack();
		},

		getOrderItemsPayload() {
			return this.orderItems.map(item => ({
				productId: item.productId,
				quantity: item.quantity || 1,
				price: String(item.price),
				productSpec: item.specText || ''
			}));
		},

		closeMarketingSelector() {
			this.marketingOptionsSequence++;
			this.marketingSelector = '';
		},

		quotedUnitPrice(item, index) {
			const row = this.marketingQuote && this.marketingQuote.items && this.marketingQuote.items[index];
			return row ? Number(row.unitPrice) : item.price;
		},
		isSeckillItem(item) {
			return isSeckillOrderItem(this.marketingQuote, {productId:item.productId,productSpec:item.specText || item.productSpec || ''});
		},

		async selectMarketingOption(option, type) {
			if (this.submitting || (option && option.reason)) return;
			if (type === 'promotion') {
				this.promotionId = option ? option.id : null;
				this.userCouponId = null;
			} else {
				this.userCouponId = option ? option.id : null;
			}
			this.closeMarketingSelector();
			await this.refreshShippingQuote();
		},

		async openMarketingSelector(type) {
			if (this.submitting || this.shippingFeeLoading) return;
			this.marketingSelector = type;
			this.marketingCouponTab = 'available';
			this.marketingOptions = [];
			this.marketingOptionsError = '';
			this.marketingOptionsLoading = true;
			const sequence = ++this.marketingOptionsSequence;
			try {
				const result = await this.$get(type === 'promotion' ? `/marketing/shop/${this.sellerId}` : `/marketing/coupons/${this.sellerId}`);
				if (!result || result.code !== 200) throw new Error((result && result.message) || '优惠加载失败');
				const rows = (result.data || []).filter(row => type !== 'promotion' || row.category === 'PROMOTION');
				const options = new Array(rows.length);
				let index = 0;
				// 每张券由同一后端报价判断范围、门槛和秒杀排除；限制同时请求数。
				await Promise.all(Array.from({length: Math.min(4, rows.length)}, async () => {
					while (index < rows.length && sequence === this.marketingOptionsSequence) {
						const current = index++;
						const row = rows[current];
						const option = {id: row.id, title: row.title || '优惠券', discount: 0, reason: ''};
						try {
							if (type === 'coupon') {
								let snapshot;
								try { snapshot = JSON.parse(row.definitionSnapshot); }
								catch (error) { logError('优惠券数据解析', error); throw new Error('优惠券信息有误，请联系店主'); }
								if (!snapshot || typeof snapshot !== 'object' || Array.isArray(snapshot)) throw new Error('优惠券信息有误，请联系店主');
								option.title = snapshot.title || '优惠券';
								if (row.status !== 'AVAILABLE') throw new Error('已使用');
							}
							const payload = {items: this.getOrderItemsPayload(), orderType: 1, channel: 'MINI_PROGRAM', deliveryType: this.deliveryType, quoteToken: '', promotionId: type === 'promotion' ? row.id : this.promotionId, userCouponId: type === 'coupon' ? row.id : null};
							if (this.deliveryType === 'express' && this.selectedAddress) payload.addressId = this.selectedAddress.id;
							if (this.deliveryType === 'pickup' && this.selectedPickupPoint) payload.pickupPointId = this.selectedPickupPoint.id;
							const verified = await this.$post('/order/verify', payload, {showError: false});
							if (!verified || verified.code !== 200 || !verified.data || !verified.data.marketing) throw new Error((verified && verified.message) || '无法核对可用条件');
							const quote = verified.data.marketing;
							option.discount = type === 'promotion' ? quote.promotionDiscount : quote.couponDiscount;
							option.reason = quote.couponUnavailableReason || (type === 'promotion' && Number(option.discount) <= 0 ? '未满足活动优惠条件' : '');
						} catch (error) {
							option.reason = toUserMessage(error, '加载优惠');
						}
						options[current] = option;
					}
				}));
				if (sequence === this.marketingOptionsSequence) this.marketingOptions = options.filter(Boolean);
			} catch (error) {
				if (sequence === this.marketingOptionsSequence) this.marketingOptionsError = toUserMessage(error, '加载优惠');
			} finally {
				if (sequence === this.marketingOptionsSequence) this.marketingOptionsLoading = false;
			}
		},

		async refreshShippingQuote(showError = true) {
			if (this.marketingSelector) this.closeMarketingSelector();
			const sequence = ++this.quoteRequestSequence;
			this.marketingQuote = null;
			if (!this.orderItems.length) {
				this.shippingFee = 0;
				this.shippingQuoteReady = false;
				this.sellerOrderTip = '';
				return false;
			}

			this.shippingFeeLoading = true;
			this.shippingQuoteReady = false;
			this.shippingQuoteError = '';
			try {
				const payload = {
					items: this.getOrderItemsPayload(),
					orderType: 1,
					channel: 'MINI_PROGRAM',
					deliveryType: this.deliveryType,
					promotionId: this.promotionId,
					userCouponId: this.userCouponId,
					quoteToken: ''
				};
				// 快递且已选地址时才传地址试算运费；未选地址也请求一次以拿到配送方式配置（自提入口）
				if (this.deliveryType === 'express' && this.selectedAddress) {
					payload.addressId = this.selectedAddress.id;
				}
				if (this.deliveryType === 'pickup' && this.selectedPickupPoint) payload.pickupPointId = this.selectedPickupPoint.id;
				// 已显示实名项时，试算接口会同步复核格式，防止只依赖前端校验。
				if (this.requireBuyerIdentity && this.buyerRealName.trim() && this.normalizedBuyerIdCard()) {
					payload.buyerRealName = this.buyerRealName.trim();
					payload.buyerIdCard = this.normalizedBuyerIdCard();
				}
				const result = await this.$post('/order/verify', payload);
				if (sequence !== this.quoteRequestSequence) return false;
				if (!result || result.code !== 200) {
					throw new Error((result && result.message) || '运费计算失败');
				}
				const marketing = result.data && result.data.marketing;
				if (!marketing || !marketing.quoteToken) throw new Error('优惠金额计算失败，请重试');
				if (marketing.couponUnavailableReason) throw new Error(marketing.couponUnavailableReason);
				this.marketingQuote = marketing;
				(marketing.items || []).forEach((quoted, index) => {
					const item = this.orderItems[index];
					if (item && String(item.productId) === String(quoted.productId) && quoted.productSpec != null) {
						item.specText = quoted.productSpec;
					}
				});
				this.shippingFee = Number((result.data && result.data.shippingFee) || 0);
				this.sellerOrderTip = (result.data && result.data.orderTip) || '';
				this.deliveryOptions = (result.data && result.data.deliveryOptions) || {};
				this.expressOrderTip = (result.data && result.data.expressOrderTip) || '';
				this.pickupOrderTip = (result.data && result.data.pickupOrderTip) || '';
				this.pickupNeedContact = Boolean(result.data && result.data.pickupNeedContact);
				this.notDeliveryTip = (result.data && result.data.notDeliveryTip) || '';
				// 仅首次按卖家默认配送方式勾选，避免覆盖用户手动切换
				if (!this.defaultDeliveryApplied && result.data && result.data.defaultDeliveryType) {
					const dd = result.data.defaultDeliveryType;
					const opts = this.deliveryOptions || {};
					if (dd === 'pickup' && opts.pickupEnabled) this.deliveryType = 'pickup';
					else if (dd === 'express' && (opts.expressEnabled !== false)) this.deliveryType = 'express';
					this.defaultDeliveryApplied = true;
				}
				const requireBuyerIdentity = Boolean(result.data && result.data.requireBuyerIdentity);
				this.requireBuyerIdentity = requireBuyerIdentity;
				if (requireBuyerIdentity && !this.buyerRealName && this.selectedAddress) {
					this.buyerRealName = this.selectedAddress.name || '';
				}
				if (!requireBuyerIdentity) {
					// 商品或模板变更后不再要求实名时，不保留本页已输入的身份证号。
					this.buyerRealName = '';
					this.buyerIdCard = '';
				}
				this.shippingQuoteReady = true;
				return true;
			} catch (error) {
				if (sequence !== this.quoteRequestSequence) return false;
				this.marketingQuote = null;
				this.shippingFee = 0;
				this.shippingQuoteError = toUserMessage(error, '计算优惠');
				if (showError) {
					uni.showToast({ title: this.shippingQuoteError, icon: 'none' });
				}
				return false;
			} finally {
				if (sequence === this.quoteRequestSequence) this.shippingFeeLoading = false;
			}
		},

		initNavBar() {
			const systemInfo = uni.getSystemInfoSync();
			this.statusBarHeight = systemInfo.statusBarHeight || 0;
		},

		/**
		 * 解析订单数据
		 */
		parseOrderData(options) {
			try {
				if (options.data) {
					const data = JSON.parse(decodeURIComponent(options.data));
					console.log('[订单确认] 接收到数据:', data);

					this.source = data.source || 'buyNow';
					this.sellerId = data.sellerId;
					this.cartItemIds = data.cartItemIds || [];
					this.orderItems = (data.items || []).map(item => ({ ...item, specText: item.specText || item.productSpec || '' }));
					this.promotionId = data.promotionId || null;
					this.userCouponId = data.userCouponId || null;
					this.buyerRemark = data.buyerRemark || '';
					this.fillProductDisplayNames();
				}
			} catch (error) {
				console.error('[订单确认] 解析数据失败:', error);
				uni.showToast({
					title: '数据解析失败',
					icon: 'none'
				});
			}
		},

		productDisplayName(product) {
			if (!product) return '';
			const text = [product.name, product.description, product.productName, product.title]
				.map(value => String(value || '').replace(/\s+/g, ' ').trim())
				.find(value => value && value !== '未命名商品');
			return text || '';
		},

		async fillProductDisplayNames() {
			const items = this.orderItems || [];
			await Promise.all(items.map(async (item, index) => {
				if (!item || !item.productId) return;
				try {
					const res = await this.$get(`/product/${item.productId}`, {}, { showLoading: false, showError: false });
					if (!res || res.code !== 200 || !res.data) return;
					const name = this.productDisplayName(res.data);
					if (!name) return;
					const current = this.orderItems[index];
					if (!current || String(current.productId) !== String(item.productId)) return;
					this.$set(this.orderItems, index, { ...current, productName: name });
				} catch (e) {}
			}));
		},

		/**
		 * 加载默认地址
		 */
		async loadDefaultAddress() {
			try {
				const addressList = await this.$store.dispatch('address/getAddressList', { vue: this, addressType: 0 });
				if (addressList && addressList.length > 0) {
					// 优先使用默认地址
					const defaultAddress = addressList.find(addr => addr.isDefault);
					this.selectedAddress = defaultAddress || addressList[0];
				}
				await this.refreshShippingQuote(false);
			} catch (error) {
				console.error('[订单确认] 加载地址失败:', error);
			}
		},

		/**
		 * 打开地址选择页面
		 */
		openAddressSelector() {
			const selectedId = this.selectedAddress ? this.selectedAddress.id : '';
			uni.navigateTo({
				url: `/subpages/mine/address/address-list?mode=select&selectedId=${selectedId}&addressType=0`
			});
		},

		/**
		 * 付款页调整购买数量后重新试算运费
		 */
		changeItemQuantity(index, delta) {
			const item = this.orderItems[index];
			if (!item) return;
			const next = Math.max(1, Math.min(999, Number(item.quantity || 1) + delta));
			if (next === item.quantity) return;
			this.$set(this.orderItems, index, { ...item, quantity: next });
			this.refreshShippingQuote(false);
		},

		/**
		 * 切换配送方式：快递 / 自提
		 */
		onDeliveryTypeChange(type) {
			if (this.deliveryType === type) return;
			this.deliveryType = type;
			if (type === 'pickup' && this.pickupPoints.length === 0) {
				this.loadPickupPoints();
			}
			this.refreshShippingQuote();
		},

		/**
		 * 选择提货点（弹窗 picker 兼容）
		 */
		onPickupPointChange(e) {
			const index = Number(e.detail.value);
			this.selectPickupPoint(this.pickupPoints[index] || null);
		},

		selectPickupPoint(point) {
			if (!point) return;
			this.selectedPickupPoint = point;
			this.refreshShippingQuote(false);
		},

		openPickupMap() {
			const p = this.selectedPickupPoint;
			if (!p || p.latitude == null || p.longitude == null) {
				uni.showToast({ title: '该提货点未设置地图坐标', icon: 'none' });
				return;
			}
			uni.openLocation({
				latitude: Number(p.latitude),
				longitude: Number(p.longitude),
				name: p.warehouseName || p.name || '提货点',
				address: this.formatPickupPointAddress(p)
			});
		},

		/**
		 * 加载店铺提货点列表
		 */
		async loadPickupPoints() {
			try {
				const result = await getSellerPickupPoints(this.sellerId);
				if (result && result.success) {
					this.pickupPoints = result.data || [];
					const defaultPoint = this.pickupPoints.find(p => p.isDefault == 1) || this.pickupPoints[0] || null;
					this.selectedPickupPoint = this.selectedPickupPoint || defaultPoint;
				}
			} catch (error) {
				console.error('[订单确认] 加载提货点失败:', error);
			}
		},

		/**
		 * 提货点完整地址
		 */
		formatPickupPointAddress(point) {
			if (!point) return '';
			const parts = [point.province, point.city, point.area, point.address].filter(Boolean);
			return parts.length ? parts.join(' ') : '';
		},

		/**
		 * 校验自提联系人信息
		 */
		validatePickupContact() {
			if (!this.selectedPickupPoint) {
				uni.showToast({ title: '请选择提货点', icon: 'none' });
				return false;
			}
			if (this.pickupNeedContact) {
				if (!this.pickupContactName.trim()) {
					uni.showToast({ title: '请填写取货人姓名', icon: 'none' });
					return false;
				}
				if (!this.pickupContactPhone.trim() || !/^1\d{10}$/.test(this.pickupContactPhone.trim())) {
					uni.showToast({ title: '请填写正确的手机号', icon: 'none' });
					return false;
				}
			}
			return true;
		},

		/**
		 * 地址选择回调
		 */
		onAddressSelected(address) {
			if (address) {
				this.selectedAddress = address;
				this.refreshShippingQuote();
			}
		},

		/**
		 * 获取完整地址文本
		 */
		getAddressFullText(address) {
			if (!address) return '';

			if (address.region && Array.isArray(address.region)) {
				const regionText = address.region.filter(r => r && r !== '直辖市').join(' ');
				return `${regionText} ${address.address || ''}`.trim();
			}

			const parts = [address.province, address.city, address.area].filter(p => p && p !== '直辖市');
			return `${parts.join(' ')} ${address.address || ''}`.trim();
		},

		/**
		 * 解析商品图片
		 */
		getOrderMedia(value) {
			let media = value;
			if (typeof media === 'string' && media.trim().startsWith('[')) {
				try { media = JSON.parse(media); } catch (e) { return { poster: '/static/logo.jpg', videoUrl: '' }; }
			}
			if (Array.isArray(media)) media = media[0];
			if (!media || media === 'null' || media === '[]') return { poster: '/static/logo.jpg', videoUrl: '' };
			const url = typeof media === 'string' ? media : (media.fileUrl || media.filePath || media.url || media.src || media.path || '');
			if (typeof url !== 'string' || !url.trim()) return { poster: '/static/logo.jpg', videoUrl: '' };
			const resolved = imageUtil.getImageUrl(url);
			const isVideo = (typeof media === 'object' && media.fileType === 'video') || /\.(mp4|mov|m4v|avi|mkv|webm|m3u8)(?:[?#]|$)/i.test(url);
			if (!isVideo) return { poster: resolved || '/static/logo.jpg', videoUrl: '' };
			let cover = typeof media === 'object' && (media.coverUrl || media.thumbUrl || media.poster);
			if (!cover) {
				if (resolved.includes('/api/files/')) cover = resolved.replace(/\.(mp4|mov|m4v|avi|mkv|webm)(?=[?#]|$)/i, '.jpeg');
				else if (/\.(myqcloud|cos)\./i.test(resolved)) cover = resolved + (resolved.includes('?') ? '&' : '?') + 'ci-process=snapshot&time=1&format=jpg&width=400';
				else cover = resolved + (resolved.includes('?') ? '&' : '?') + 'x-oss-process=video/snapshot,t_1000,w_0,h_0,f_jpg';
			}
			return { poster: imageUtil.getImageUrl(cover) || '/static/logo.jpg', videoUrl: resolved };
		},

		parseProductImage(value) {
			return this.getOrderMedia(value).poster;
		},

		openOrderVideo(value) {
			const media = this.getOrderMedia(value);
			if (!media.videoUrl) return;
			this.orderVideoPoster = media.poster;
			this.orderVideoUrl = media.videoUrl;
		},

		closeOrderVideo() {
			if (!this.orderVideoUrl) return;
			uni.createVideoContext('orderConfirmVideo', this).pause();
			this.orderVideoUrl = '';
			this.orderVideoPoster = '';
		},

		normalizedBuyerIdCard() {
			return String(this.buyerIdCard || '').replace(/\s+/g, '').toUpperCase();
		},

		normalizeBuyerIdCard() {
			this.buyerIdCard = this.normalizedBuyerIdCard();
		},

		validateBuyerIdentityInput() {
			this.buyerRealName = this.buyerRealName.trim();
			this.normalizeBuyerIdCard();
			if (!this.buyerRealName || this.buyerRealName.length < 2) {
				uni.showToast({ title: '请填写买家姓名', icon: 'none' });
				return false;
			}
			if (!validateIdCard(this.buyerIdCard)) {
				uni.showToast({ title: '请输入正确的18位身份证号', icon: 'none' });
				return false;
			}
			return true;
		},

		/**
		 * 提交订单
		 */
		async submitOrder() {
			if (!this.canSubmit) return;

			// 验证地址（自提时校验提货点与联系人）
			if (this.deliveryType === 'pickup') {
				if (!this.validatePickupContact()) {
					return;
				}
			} else if (!this.selectedAddress) {
				uni.showToast({
					title: '请选择收货地址',
					icon: 'none'
				});
				return;
			}

			if (this.requireBuyerIdentity && !this.validateBuyerIdentityInput()) {
				return;
			}

			// 提交前再次向后端试算，确保模板、地址和商品价格的最新状态已生效。
			const quoteReady = await this.refreshShippingQuote();
			if (!quoteReady) return;
			if (this.requireBuyerIdentity && !this.validateBuyerIdentityInput()) {
				return;
			}

			this.submitting = true;

			uni.showLoading({
				title: '正在创建订单...',
				mask: true
			});

			try {
				// 1. 创建订单
				const orderItems = this.getOrderItemsPayload();

				const orderPayload = {
					items: orderItems,
					sellerId: this.sellerId,
					orderType: 1,
					buyerRemark: this.buyerRemark,
					channel: 'MINI_PROGRAM',
					deliveryType: this.deliveryType,
					promotionId: this.promotionId,
					userCouponId: this.userCouponId,
					quoteToken: this.marketingQuote.quoteToken
				};
				if (this.deliveryType === 'express') {
					orderPayload.addressId = this.selectedAddress.id;
				} else {
					orderPayload.pickupPointId = this.selectedPickupPoint.id;
					orderPayload.pickupContactName = this.pickupContactName.trim();
					orderPayload.pickupContactPhone = this.pickupContactPhone.trim();
				}
				if (this.requireBuyerIdentity) {
					orderPayload.buyerRealName = this.buyerRealName;
					orderPayload.buyerIdCard = this.buyerIdCard;
				}
				const orderResult = await this.$post('/order/create', orderPayload);

				if (!orderResult || orderResult.code !== 200) {
					throw new Error(orderResult?.message || '创建订单失败');
				}

				console.log('[订单确认] 订单创建成功:', orderResult.data.orderNo);
				this.createdOrderNo = orderResult.data.orderNo;

				// #ifdef APP-PLUS
				uni.hideLoading();
				await launchAppMiniProgramPay(orderResult.data.orderNo, {
					returnPath: `/subpages/order/others/orderDetail?orderNo=${orderResult.data.orderNo}`
				});
				uni.showToast({
					title: '已打开微信支付页',
					icon: 'none',
					duration: 2500
				});
				return;
				// #endif

				// #ifdef H5
				uni.hideLoading();
				await launchH5MiniProgramPay(orderResult.data.orderNo, {
					returnPath: `/subpages/order/others/orderDetail?orderNo=${orderResult.data.orderNo}`
				});
				return;
				// #endif

				// 2. 获取微信code
				const wxLoginResult = await new Promise((resolve, reject) => {
					uni.login({
						provider: 'weixin',
						success: res => resolve(res),
						fail: err => reject(err)
					});
				});

				// 3. 调用支付接口（禁用自动 Toast，由 catch 块显示 Modal）
				const payResult = await this.$post('/order/pay', {
					orderNo: orderResult.data.orderNo,
					payMethod: 'DOUGONG',
					scene: 'MINI_PROGRAM',
					code: wxLoginResult.code
				}, { showError: false });

				uni.hideLoading();

				if (!payResult || payResult.code !== 200) {
					throw new Error(payResult?.message || '获取支付参数失败');
				}

				// 4. 调起支付
				await this.invokePayment({
					orderNo: orderResult.data.orderNo,
					totalAmount: orderResult.data.payAmount || this.totalPrice,
					paymentParams: payResult.data
				});

			} catch (error) {
				uni.hideLoading();
				console.error('[订单确认] 提交订单失败:', error);

				// 判断是否是商户未开通收款的错误
				const errorMsg = error.message || '';
				if (errorMsg.includes('未开通商户') || errorMsg.includes('未开通收款') || errorMsg.includes('请先进件')) {
					// 显示自定义弹窗
					this.showMerchantTipModal = true;
					this.generateShareImage();
				} else {
					// 显示普通 Modal 弹窗提示错误
					uni.showModal({
						title: '提示',
						content: errorMsg || '提交订单失败，请重试',
						showCancel: false
					});
				}
			} finally {
				this.submitting = false;
			}
		},

		/**
		 * 调起支付
		 */
		async invokePayment(orderData) {
			const DouhongPayment = (await import('@/utils/douhongPayment.js')).default;

			try {
				uni.showLoading({
					title: '正在调起支付...',
					mask: true
				});

				// 解析支付参数：优先从 payParams 字段获取（后端返回的是 JSON 字符串）
				const payData = orderData.paymentParams;
				let paymentParams = {};
				if (payData.payParams) {
					try {
						paymentParams = typeof payData.payParams === 'string'
							? JSON.parse(payData.payParams)
							: payData.payParams;
						console.log('[订单确认] 从 payParams 解析支付参数:', paymentParams);
					} catch (e) {
						console.error('[订单确认] 解析 payParams 失败:', e);
					}
				}

				// 构建最终支付参数
				const finalPayParams = {
					timeStamp: payData.timeStamp || paymentParams.timeStamp,
					nonceStr: payData.nonceStr || paymentParams.nonceStr,
					package: payData.package || paymentParams.package,
					signType: payData.signType || paymentParams.signType || 'RSA',
					paySign: payData.paySign || paymentParams.paySign
				};

				console.log('[订单确认] 最终支付参数:', finalPayParams);

				const paymentResult = await DouhongPayment.invokeMiniProgramPayment(finalPayParams);

				uni.hideLoading();

				console.log('[订单确认] 收银台返回成功，开始确认后端落库', paymentResult);

				// 如果是购物车来源，清除已购买的购物车项
				if (this.source === 'cart' && this.cartItemIds.length > 0) {
					await this.clearCartItems();
				}

				await confirmPayThenRedirect(this, {
					orderNo: orderData.orderNo,
					totalAmount: orderData.totalAmount
				});

			} catch (error) {
				uni.hideLoading();
				console.error('[订单确认] 支付失败:', error);

				if (error.type === 'cancel') {
					uni.showToast({
						title: '已取消支付',
						icon: 'none'
					});
					// 跳转到订单详情页
					setTimeout(() => {
						uni.redirectTo({
							url: `/subpages/order/others/orderDetail?orderNo=${orderData.orderNo}`
						});
					}, 1500);
				} else {
					const errorMessage = DouhongPayment.getUserFriendlyError(error);
					uni.showModal({
						title: '支付失败',
						content: errorMessage,
						confirmText: '查看订单',
						cancelText: '返回',
						success: res => {
							if (res.confirm) {
								uni.redirectTo({
									url: `/subpages/order/others/orderDetail?orderNo=${orderData.orderNo}`
								});
							} else {
								uni.navigateBack();
							}
						}
					});
				}
			}
		},

		/**
		 * 清除购物车中已购买的商品
		 */
		async clearCartItems() {
			try {
				if (this.cartItemIds.length > 0) {
					// 逐个删除购物车项（后端接口只支持单个删除）
					for (const cartItemId of this.cartItemIds) {
						await this.$post('/cart/remove', {
							cartItemId: cartItemId
						});
					}
					console.log('[订单确认] 已清除购物车项:', this.cartItemIds);
				}
			} catch (error) {
				console.error('[订单确认] 清除购物车失败:', error);
			}
		},

		/**
		 * 关闭商户未开通弹窗
		 */
		closeMerchantTipModal() {
			this.showMerchantTipModal = false;
		},

		/**
		 * 取消弹窗并跳转订单详情
		 */
		cancelMerchantTip() {
			this.showMerchantTipModal = false;
			if (this.createdOrderNo) {
				uni.redirectTo({
					url: `/subpages/order/others/orderDetail?orderNo=${this.createdOrderNo}`
				});
			}
		},

		/**
		 * 生成分享图片（Canvas绘制）
		 */
		generateShareImage() {
			const totalAmount = this.totalPrice ? Number(this.totalPrice).toFixed(2) : '0.00';
			const ctx = uni.createCanvasContext('shareCanvas', this);
			const w = 500, h = 400;

			// 白色背景
			ctx.setFillStyle('#ffffff');
			ctx.fillRect(0, 0, w, h);

			// 绿色边框
			ctx.setStrokeStyle('#07c160');
			ctx.setLineWidth(2);
			ctx.strokeRect(20, 20, w - 40, h - 40);

			// 标题：我的订单无法在线支付
			ctx.setFillStyle('#333333');
			ctx.setFontSize(30);
			ctx.setTextAlign('center');
			ctx.fillText('我的订单无法在线支付', w / 2, 120);

			// 待付金额标签
			ctx.setFillStyle('#999999');
			ctx.setFontSize(24);
			ctx.fillText('待付金额', w / 2 - 60, 180);

			// 金额数字（红色）
			ctx.setFillStyle('#ff4d4f');
			ctx.setFontSize(30);
			ctx.setTextAlign('left');
			ctx.fillText(`¥${totalAmount}`, w / 2, 180);

			// 绿色按钮
			const btnW = 240, btnH = 60;
			const btnX = (w - btnW) / 2, btnY = 230;
			const btnR = 30;
			ctx.setFillStyle('#07c160');
			ctx.beginPath();
			ctx.moveTo(btnX + btnR, btnY);
			ctx.lineTo(btnX + btnW - btnR, btnY);
			ctx.arcTo(btnX + btnW, btnY, btnX + btnW, btnY + btnR, btnR);
			ctx.lineTo(btnX + btnW, btnY + btnH - btnR);
			ctx.arcTo(btnX + btnW, btnY + btnH, btnX + btnW - btnR, btnY + btnH, btnR);
			ctx.lineTo(btnX + btnR, btnY + btnH);
			ctx.arcTo(btnX, btnY + btnH, btnX, btnY + btnH - btnR, btnR);
			ctx.lineTo(btnX, btnY + btnR);
			ctx.arcTo(btnX, btnY, btnX + btnR, btnY, btnR);
			ctx.closePath();
			ctx.fill();

			// 按钮文字
			ctx.setFillStyle('#ffffff');
			ctx.setFontSize(26);
			ctx.setTextAlign('center');
			ctx.fillText('开通在线收款', w / 2, btnY + 38);

			ctx.draw(false, () => {
				setTimeout(() => {
					uni.canvasToTempFilePath({
						canvasId: 'shareCanvas',
						success: (res) => {
							this.shareImagePath = res.tempFilePath;
							console.log('[订单确认] 分享图片生成成功:', res.tempFilePath);
						},
						fail: (err) => {
							console.error('[订单确认] 分享图片生成失败:', err);
						}
					}, this);
			}, 300);
		});
		},
		// APP/其他端「提醒Ta开通」：open-type=share 仅小程序生效，
		// 复用 onShareAppMessage 的同款分享数据发小程序卡片
		handleMerchantTipShare() {
			// #ifdef APP-PLUS || APP
			shareMiniProgramToWeChatFriend({
				title: 'Hi 老板，可以开通在线收款吗？我想直接在线付款！',
				summary: 'Hi 老板，可以开通在线收款吗？我想直接在线付款！',
				imageUrl: this.shareImagePath || '',
				path: '/subpages/maincertification/maincertification'
			}).catch(() => {});
			// #endif
		}
	},

	onShareAppMessage() {
		return {
			title: 'Hi 老板，可以开通在线收款吗？我想直接在线付款！',
			path: '/subpages/maincertification/maincertification',
			imageUrl: this.shareImagePath || ''
		};
	}
};
</script>

<style lang="scss" scoped>
.marketing-total-discount { color:#ff454b;font-size:22rpx;margin-left:12rpx; }
.marketing-shipping-badge { color:#ff8236;border:1rpx solid #ff8236;border-radius:3rpx;font-size:22rpx;margin-left:12rpx;padding:2rpx 6rpx; }
.marketing-coupon-tabs { display:flex;justify-content:space-around;padding:24rpx 0;color:#999;font-size:26rpx; }
.marketing-coupon-tab-active { color:#222;font-weight:600; }
.marketing-seckill-label { color:#fff;background:#ef5ccf;border-radius:6rpx;padding:3rpx 7rpx;margin-right:8rpx;font-size:22rpx; }
.marketing-mask { position: fixed; inset: 0; background: rgba(0,0,0,.4); z-index: 150; display: flex; align-items: flex-end; }
.marketing-sheet { width: 100%; background: #fff; border-radius: 30rpx 30rpx 0 0; padding: 30rpx 26rpx; padding-bottom: calc(30rpx + env(safe-area-inset-bottom)); box-sizing: border-box; }
.marketing-sheet-header { display: flex; justify-content: space-between; font-size: 32rpx; font-weight: 600; padding-bottom: 25rpx; }
.marketing-options { height: 650rpx; }
.marketing-option { padding: 28rpx 22rpx; margin-bottom: 18rpx; border: 1rpx solid #ffd7d0; background: #fff7f5; border-radius: 15rpx; }
.marketing-option-disabled { color: #999; background: #f7f7f7; border-color: #eee; }
.marketing-note { font-size: 25rpx; color: #888; margin-top: 12rpx; }
.marketing-error { color: #e84b43; font-size: 26rpx; padding: 16rpx 0; }
.goods-media { position: relative; flex-shrink: 0; width: 80px; height: 80px; margin-right: 12px; }
.goods-video-play { position: absolute; left: 50%; top: 50%; transform: translate(-50%, -50%); width: 48rpx; height: 48rpx; border-radius: 50%; background: rgba(0,0,0,.55); display: flex; align-items: center; justify-content: center; }
.goods-video-triangle { width: 0; height: 0; margin-left: 4rpx; border-top: 11rpx solid transparent; border-bottom: 11rpx solid transparent; border-left: 17rpx solid #fff; }
.order-video-mask { position: fixed; inset: 0; z-index: 10000; background: rgba(0,0,0,.9); display: flex; align-items: center; justify-content: center; }
.order-video-player { width: 100%; }
.order-video { width: 100%; height: 70vh; }
.order-video-close { position: absolute; top: 24rpx; right: 24rpx; padding: 16rpx 24rpx; border-radius: 28rpx; background: rgba(0,0,0,.7); color: #fff; font-size: 28rpx; }
.confirm-container {
	min-height: 100vh;
	background-color: #f5f5f5;
	padding-bottom: 120px;
}

/* 导航栏 */
.nav-bar {
	background: #fff;
}

.nav-content {
	display: flex;
	justify-content: center;
	align-items: center;
	position: relative;
	height: 44px;
}

.nav-title {
	font-size: 17px;
	font-weight: bold;
	color: #333;
}

/* 地址区域 */
.address-section {
	margin: 10px;
	background: #fff;
	border-radius: 16rpx;
	overflow: hidden;
}

.address-card {
	display: flex;
	align-items: center;
	padding: 15px;
}

.address-icon {
	width: 20px;
	height: 20px;
	margin-right: 10px;
}

.address-info {
	flex: 1;
	min-width: 0;
}

.name-phone {
	display: flex;
	align-items: center;
	margin-bottom: 6px;
}

.name {
	font-size: 16px;
	font-weight: 600;
	color: #333;
	margin-right: 10px;
}

.phone {
	font-size: 14px;
	color: #666;
	margin-right: 8px;
}

.default-tag {
	padding: 2px 6px;
	background: linear-gradient(135deg, #ff9500, #ff6700);
	color: #fff;
	font-size: 10px;
	border-radius: 3px;
}

.address-detail {
	font-size: 14px;
	color: #666;
	line-height: 1.4;
}

.no-address {
	display: flex;
	align-items: center;
	padding: 20px 15px;
}

.add-text {
	flex: 1;
	font-size: 15px;
	color: #333;
	margin-left: 10px;
}

/* 卖家下单提示 */
.order-tip-notice {
	margin: 10px;
	padding: 13px 15px;
	background: #fff9e8;
	border-radius: 12px;
	border: 1px solid #ffedc3;
}

.order-tip-notice__header {
	display: flex;
	align-items: center;
	gap: 5px;
	margin-bottom: 6px;
	font-size: 13px;
	font-weight: 600;
	color: #d96b13;
}

.order-tip-notice__content {
	display: block;
	font-size: 14px;
	line-height: 1.55;
	color: #9c5a22;
	white-space: pre-wrap;
	word-break: break-all;
}

/* 商品区域 */
.goods-section {
	margin: 10px;
	background: #fff;
	border-radius: 16rpx;
	padding: 15px;
}

.goods-list {
	display: flex;
	flex-direction: column;
}

.goods-item {
	display: flex;
	padding: 10px 0;
	border-bottom: 1px solid #f5f5f5;
}

.goods-item:last-child {
	border-bottom: none;
}

.goods-image {
	display: block;
	width: 80px;
	height: 80px;
	border-radius: 8px;
	background: #f5f5f5;
}

.goods-info {
	flex: 1;
	display: flex;
	flex-direction: column;
	justify-content: space-between;
	min-width: 0;
}

.goods-name {
	font-size: 14px;
	color: #333;
	line-height: 1.4;
	display: -webkit-box;
	-webkit-box-orient: vertical;
	-webkit-line-clamp: 2;
	overflow: hidden;
}

.goods-spec {
	font-size: 12px;
	color: #999;
	margin-top: 4px;
}

.goods-price-row {
	display: flex;
	justify-content: space-between;
	align-items: center;
	margin-top: auto;
}

.goods-price {
	font-size: 15px;
	color: #ff5500;
	font-weight: 600;
}

.goods-quantity {
	font-size: 13px;
	color: #999;
}

.qty-stepper {
	display: flex;
	align-items: center;
	gap: 16rpx;
}
.qty-btn {
	width: 44rpx;
	height: 44rpx;
	line-height: 44rpx;
	text-align: center;
	border-radius: 8rpx;
	background: #f2f3f5;
	color: #333;
	font-size: 28rpx;
}
.qty-num {
	min-width: 40rpx;
	text-align: center;
	font-size: 26rpx;
	color: #333;
}
.not-delivery-tip {
	display: block;
	margin-top: 8rpx;
	font-size: 22rpx;
	color: #999;
	line-height: 1.4;
}

/* 清关实名信息 */
.identity-section {
	margin: 10px;
	padding: 15px;
	background: #fff;
	border-radius: 12px;
}

.identity-header {
	display: flex;
	align-items: flex-start;
	justify-content: space-between;
	padding-bottom: 12px;
	border-bottom: 1px solid #f5f5f5;
}

.identity-title {
	font-size: 14px;
	font-weight: 600;
	color: #333;
}

.identity-tip {
	margin-top: 4px;
	font-size: 12px;
	color: #999;
}

.identity-required {
	padding: 2px 6px;
	font-size: 10px;
	line-height: 1.4;
	color: #ff6700;
	background: #fff5ee;
	border-radius: 4px;
}

.identity-field {
	display: flex;
	align-items: center;
	min-height: 46px;
	border-bottom: 1px solid #f5f5f5;
}

.identity-field-last {
	border-bottom: 0;
}

.identity-label {
	width: 78px;
	flex-shrink: 0;
	font-size: 14px;
	color: #333;
}

.identity-input {
	flex: 1;
	min-width: 0;
	font-size: 14px;
	color: #333;
}

.identity-placeholder {
	color: #c9c9c9;
}

/* 备注区域 */
.remark-section {
	margin: 10px;
	background: #fff;
	border-radius: 12px;
	padding: 15px;
	display: flex;
	align-items: center;
}

.remark-label {
	font-size: 14px;
	color: #333;
	white-space: nowrap;
	margin-right: 10px;
}

.remark-input {
	flex: 1;
	font-size: 14px;
	color: #333;
}

.remark-placeholder {
	color: #ccc;
}

/* 价格区域 */
.price-section {
	margin: 10px;
	background: #fff;
	border-radius: 12px;
	padding: 15px;
}

.price-row {
	display: flex;
	justify-content: space-between;
	align-items: center;
	padding: 6px 0;
}

.price-label {
	font-size: 14px;
	color: #666;
}

.price-value {
	font-size: 14px;
	color: #333;
}

/* 底部栏 */
.bottom-bar {
	position: fixed;
	left: 0;
	right: 0;
	bottom: 0;
	background: #fff;
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 10px 15px;
	padding-bottom: calc(10px + env(safe-area-inset-bottom));
	box-shadow: 0 -1px 5px rgba(0, 0, 0, 0.05);
	/* 初始隐藏，避免页面切换时闪烁 */
	opacity: 0;
	transform: translateY(100%);
	transition: opacity 0.2s ease, transform 0.2s ease;
}

.bottom-bar.bottom-bar-show {
	opacity: 1;
	transform: translateY(0);
}

.total-info {
	display: flex;
	align-items: baseline;
}

.total-label {
	font-size: 14px;
	color: #333;
}

.total-price {
	font-size: 20px;
	color: #ff5500;
	font-weight: 600;
}

.submit-btn {
	padding: 0 30px;
	height: 40px;
	line-height: 40px;
	background: linear-gradient(135deg, #ff9500, #ff6700);
	color: #fff;
	font-size: 15px;
	font-weight: 500;
	border-radius: 20px;
}

.submit-btn.disabled {
	background: #ccc;
}

.submit-btn:active {
	opacity: 0.8;
}

/* 商户未开通收款弹窗 */
.merchant-tip-mask {
	position: fixed;
	top: 0;
	left: 0;
	right: 0;
	bottom: 0;
	background: rgba(0, 0, 0, 0.5);
	display: flex;
	align-items: center;
	justify-content: center;
	z-index: 999;
}

.merchant-tip-modal {
	width: 560rpx;
	background: #fff;
	border-radius: 24rpx;
	padding: 50rpx 40rpx 0;
	text-align: center;
}

.merchant-tip-title {
	font-size: 34rpx;
	font-weight: 600;
	color: #333;
	margin-bottom: 24rpx;
}

.merchant-tip-content {
	font-size: 30rpx;
	color: #333;
	line-height: 1.5;
	margin-bottom: 40rpx;
}

.merchant-tip-btns {
	display: flex;
	border-top: 1rpx solid #eee;
}

.merchant-tip-btn {
	flex: 1;
	height: 100rpx;
	line-height: 100rpx;
	font-size: 34rpx;

	&:active {
		background: #f5f5f5;
	}
}

.cancel-btn {
	color: #333;
	border-right: 1rpx solid #eee;
}

.confirm-btn {
	color: #ff6700;
	font-weight: 500;
}

.share-btn {
	background: none;
	border: none;
	margin: 0;
	padding: 0;
	border-radius: 0;
	box-sizing: border-box;

	&::after {
		display: none;
	}
}

.delivery-type-section {
	margin: 20rpx 24rpx 0;
	padding: 24rpx;
	border-radius: 16rpx;
	background: #fff;
}

.delivery-type-title {
	font-size: 28rpx;
	font-weight: 600;
	color: #333;
}

.delivery-row {
	display: flex;
	align-items: center;
	justify-content: space-between;
	margin: 20rpx 24rpx 0;
	padding: 26rpx 24rpx;
	border-radius: 16rpx;
	background: #fff;
}

.delivery-row-left {
	display: flex;
	align-items: center;
}

.delivery-row-label {
	font-size: 28rpx;
	font-weight: 600;
	color: #333;
}

.delivery-row-value {
	margin-left: 20rpx;
	font-size: 28rpx;
	color: #3576f5;
}

.pickup-brief {
	margin: 20rpx 24rpx 0;
}

.pickup-brief-card {
	padding: 24rpx;
	border-radius: 16rpx;
	background: #fff;
}

.pickup-brief-name {
	display: block;
	font-size: 30rpx;
	font-weight: 600;
	color: #333;
}

.pickup-brief-addr {
	display: block;
	margin-top: 8rpx;
	font-size: 24rpx;
	line-height: 1.5;
	color: #999;
}

.pickup-point-select,
.pickup-contact-block,
.pickup-map-block {
	margin-top: 16rpx;
	padding: 24rpx;
	border-radius: 16rpx;
	background: #fff;
}

.pickup-select-title {
	display: block;
	margin-bottom: 16rpx;
	font-size: 28rpx;
	font-weight: 600;
	color: #333;
}

.pickup-point-option {
	display: flex;
	align-items: flex-start;
	gap: 16rpx;
	padding: 18rpx 0;
	border-top: 1rpx solid #f2f2f2;
}

.pickup-point-option:first-of-type {
	border-top: none;
}

.pickup-point-option.active .pickup-brief-name {
	color: #3576f5;
}

.pickup-point-check {
	padding-top: 4rpx;
}

.pickup-point-body {
	flex: 1;
	min-width: 0;
}

.pickup-map {
	width: 100%;
	height: 280rpx;
	border-radius: 12rpx;
	overflow: hidden;
}

.pickup-nav-btn {
	margin-top: 16rpx;
	height: 68rpx;
	line-height: 68rpx;
	text-align: center;
	border-radius: 34rpx;
	background: #f2f6ff;
	color: #3576f5;
	font-size: 26rpx;
}

.pickup-contact-block .pickup-field {
	margin-top: 12rpx;
}

.delivery-dialog {
	padding-bottom: calc(30rpx + env(safe-area-inset-bottom));
}

.delivery-dialog-title {
	padding: 30rpx 24rpx 10rpx;
	font-size: 32rpx;
	font-weight: 600;
	text-align: center;
	color: #333;
}

.delivery-dialog-body {
	max-height: 60vh;
	overflow: auto;
	padding: 10rpx 24rpx;
}

.dlv-option {
	padding: 24rpx;
	margin-bottom: 20rpx;
	border-radius: 16rpx;
	border: 2rpx solid #e5e6eb;
	background: #fff;
	transition: all 0.2s;
}

.dlv-option--active {
	border-color: #3576f5;
	background: rgba(53, 118, 245, 0.04);
}

.dlv-option-head {
	display: flex;
	align-items: center;
	justify-content: space-between;
}

.dlv-option-name {
	font-size: 30rpx;
	font-weight: 600;
	color: #333;
}

.dlv-pickup-form {
	margin-top: 20rpx;
	padding-top: 20rpx;
	border-top: 1rpx solid #f3f3f3;
}

.delivery-dialog-footer {
	padding: 20rpx 24rpx 10rpx;
}

.dlv-confirm-btn {
	display: flex;
	align-items: center;
	justify-content: center;
	height: 88rpx;
	border-radius: 12rpx;
	background: #3576f5;
	font-size: 30rpx;
	font-weight: 500;
	color: #fff;
}

.delivery-type-options {
	display: flex;
	gap: 20rpx;
	margin-top: 20rpx;
}

.delivery-type-option {
	flex: 1;
	display: flex;
	align-items: center;
	justify-content: center;
	height: 72rpx;
	border-radius: 12rpx;
	border: 2rpx solid #e5e6eb;
	font-size: 28rpx;
	color: #666;
	transition: all 0.2s;
}

.delivery-type-option.active {
	border-color: #3576f5;
	background: rgba(53, 118, 245, 0.08);
	color: #3576f5;
	font-weight: 600;
}

.delivery-type-tip {
	margin-top: 16rpx;
	padding: 16rpx 20rpx;
	border-radius: 10rpx;
	background: rgba(230, 122, 34, 0.08);
	font-size: 24rpx;
	line-height: 1.5;
	color: #e67a22;
}

.delivery-type-extend {
	margin-top: 20rpx;
	padding-top: 20rpx;
	border-top: 1rpx solid #f3f3f3;
}

.pickup-section {
	margin: 20rpx 24rpx 0;
	padding: 24rpx;
	border-radius: 16rpx;
	background: #fff;
}

.pickup-field {
	display: flex;
	align-items: center;
	padding: 22rpx 0;
	border-bottom: 1rpx solid #f3f3f3;
}

.pickup-field:last-child {
	border-bottom: none;
}

.pickup-label {
	width: 160rpx;
	flex-shrink: 0;
	font-size: 28rpx;
	color: #333;
}

.pickup-required {
	margin-left: 6rpx;
	color: #dd524d;
}

.pickup-picker {
	flex: 1;
	display: flex;
	align-items: center;
	justify-content: space-between;
	min-height: 56rpx;
}

.pickup-picker--empty .pickup-picker-value {
	color: #999;
}

.pickup-picker-info {
	flex: 1;
	min-width: 0;
}

.pickup-picker-value {
	display: block;
	font-size: 28rpx;
	color: #333;
	margin-right: 12rpx;
	word-break: break-all;
}

.pickup-picker-addr {
	display: block;
	margin-top: 4rpx;
	font-size: 22rpx;
	line-height: 1.4;
	color: #999;
	word-break: break-all;
}

.pickup-input {
	flex: 1;
	font-size: 28rpx;
	color: #333;
	text-align: right;
}
</style>
