<template>
	<view class="cart-root" :class="{ 'cart-root--tab': showTabBar }">
		<view class="custom-nav-bar app-topbar-surface" :style="{
			height: navBarHeight + 'px',
			'padding-top': statusBarHeight + 'px'
		}">
			<view class="nav-content" :style="{height: navContentHeight + 'px'}">
				<view style="display: flex; align-items: center">
					<view v-if="canBack" @click="goBack" style="margin-right: 8rpx; display: flex; align-items: center;">
						<u-icon name="arrow-left" size="44" color="#555"></u-icon>
					</view>
					<view class="nav-title" style="display: flex; align-items: center">
						<view style="display: flex; align-items: center;">
							<u-icon name="bag-fill" size="45" top="4" color="#000" bold style="margin: 0 10rpx"></u-icon>
							<text style="line-height: 1;">购物车</text>
						</view>
					</view>
				</view>
				<view class="nav-right" :style="{ width: rightSafeArea + 'px' }"></view>
			</view>
		</view>

		<view class="search-bar">
			<view class="filter-btn" @click="clearSearch">
				<text>全部</text>
			</view>
			<view class="search-input" @click="focusSearch">
				<u-icon name="search" size="24" color="#999"></u-icon>
				<input
					ref="searchInput"
					type="text"
					placeholder="搜索商品"
					v-model="searchKeyword"
					@confirm="handleSearch"
					@input="onSearchInput"
					confirm-type="search"
				/>
				<u-icon v-if="searchKeyword" name="close-circle-fill" size="28" color="#999" @click.stop="clearSearch"></u-icon>
			</view>
			<view class="manage-btn" @click="toggleManage">
				<text>{{ manageFlag ? '管理' : '完成' }}</text>
			</view>
		</view>

		<scroll-view
			scroll-y="true"
			class="list-scroll"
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
			<view class="goods-list app-page-content">
			<view v-for="(item, index) in cartList" :key="index" class="shop-card app-card">
				<view class="shop-header">
					<view class="shop-checkbox" :data-g="index" @tap.stop="onShopTap">
						<view class="checkbox-circle" :class="item.shopPick ? 'is-on' : ''">
							<text v-if="item.shopPick" class="checkbox-mark">✓</text>
						</view>
					</view>
					<view class="shop-avatar">
						<image v-if="getShopAvatar(item)" class="shop-avatar-img" :src="getShopAvatar(item)" mode="aspectFill"></image>
						<u-icon v-else name="account" size="24" color="#999"></u-icon>
					</view>
					<view class="shop-info" @click.stop="goToUser(item)">
						<text class="shop-name">{{ item.sellerName }}</text>
						<u-icon name="arrow-right" size="20" color="#999"></u-icon>
					</view>
				</view>

				<view v-if="item.marketingError" class="cart-marketing-error" @click="loadMarketing(item)">{{item.marketingError}} · 点击重试</view>
				<!-- 有效商品列表 -->
				<view class="goods-item" v-for="(goods, idx) in item.validItems" :key="idx">
					<view class="item-checkbox" :data-g="index" :data-i="idx" @tap.stop="onItemTap">
						<view class="checkbox-circle" :class="goods.pickOn ? 'is-on' : ''">
							<text v-if="goods.pickOn" class="checkbox-mark">✓</text>
						</view>
					</view>

					<view class="item-content" @click="goShop(goods)">
						<view class="item-image-wrapper">
							<image
								class="item-image"
								:src="getProductDisplayImage(goods)"
								mode="aspectFill"
								lazy-load="true"
								@error="handleImageError(goods)">
							</image>
							<view v-if="isProductVideo(goods.productImage)" class="video-play-overlay">
								<view class="play-icon"></view>
							</view>
						</view>

						<view class="item-info">
							<text class="item-title">{{ goods.productName || '未命名商品' }}</text>
							<ProductMarketingLabels wrap :product="{id:goods.productId}" :activities="item.marketingOffers || []" :prices="item.marketingPrices" @select="openMarketing"/>
							<view v-if="cartFlash(item,goods)" class="cart-marketing-flash" @click.stop="openMarketing(cartFlash(item,goods))">秒杀　{{cartFlashTime(item,goods)}}</view>
							<view class="item-spec">
								<text>{{ formatSpec(goods.productSpec) }}</text>
							</view>
							<view class="item-bottom">
								<text class="item-price">¥{{ cartUnitPrice(item,goods) }}</text>
								<view class="quantity-control">
									<view class="qty-btn" @click.stop="decreaseCount(goods)">
										<text>－</text>
									</view>
									<text class="qty-num">{{ goods.quantity }}</text>
									<view class="qty-btn" @click.stop="increaseCount(goods)">
										<text>＋</text>
									</view>
								</view>
							</view>
						</view>
					</view>

					<!-- 管理模式下显示删除图标 -->
					<view v-if="!manageFlag" class="delete-icon" @click.stop="deleteGoods(goods.id)">
						<u-icon name="trash" color="#999" size="28"></u-icon>
					</view>
				</view>

				<!-- 失效商品区域 -->
				<view class="invalid-section" v-if="item.invalidItems && item.invalidItems.length > 0">
					<view class="invalid-header" @click="toggleInvalidItems(item)">
						<view class="invalid-left">
							<text class="invalid-text">已失效商品({{ item.invalidItems.length }})</text>
							<u-icon :name="item.showInvalid ? 'arrow-up' : 'arrow-down'" size="24" color="#999"></u-icon>
						</view>
						<view class="invalid-actions">
							<text class="action-link" @click.stop="toggleInvalidItems(item)">{{ item.showInvalid ? '收起' : '查看全部' }}</text>
							<text class="action-link clear" @click.stop="clearInvalidItems(item)">清空</text>
						</view>
					</view>

					<view v-if="item.showInvalid" class="invalid-list">
						<view class="goods-item invalid" v-for="(goods, goodsIndex) in item.invalidItems" :key="goods.id || goodsIndex">
							<view class="item-checkbox">
								<view class="checkbox-circle disabled"></view>
							</view>

							<view class="item-content">
								<view class="invalid-image-wrapper">
									<image
										class="item-image"
										:src="getProductDisplayImage(goods)"
										mode="aspectFill"
										lazy-load="true"
										@error="handleImageError(goods)">
									</image>
									<view v-if="isProductVideo(goods.productImage)" class="video-play-overlay">
										<view class="play-icon"></view>
									</view>
									<view class="invalid-mask">
										<text>已失效</text>
									</view>
								</view>

								<view class="item-info">
									<text class="item-title invalid-title">{{ goods.productName }}</text>
									<view class="item-spec">
										<text>{{ goods.productSpec || '默认规格' }}</text>
									</view>
									<view class="item-bottom">
										<text class="item-price invalid-price">¥{{ goods.productPrice }}</text>
										<text class="invalid-qty">x{{ goods.quantity }}</text>
									</view>
								</view>
							</view>

							<view class="delete-icon" @click.stop="deleteGoods(goods.id)">
								<u-icon name="trash" color="#999" size="28"></u-icon>
							</view>
						</view>
					</view>
				</view>
			</view>
			<view v-if="initialized && cartList.length > 0" class="no-more">没有更多了</view>
			<view v-if="initialized && !miniProgramAuthPending && cartList.length === 0" class="empty-wrapper">
				<view class="empty-cart-icon">
					<image class="empty-cart-img" src="/static/images/empty-cart.png" mode="widthFix"></image>
				</view>
				<text class="empty-text">购物车空空如也</text>
			</view>
			</view>
		</scroll-view>
		<AddressSelector ref="addressSelector"></AddressSelector>
		<LoginGuide
			:visible="showLoginGuide"
			:title="loginGuideTitle"
			:description="loginGuideDesc"
			:showClose="false"
			:showJiguangLogin="true"
			@close="showLoginGuide = false"
			@login-success="handleLoginSuccess"
		/>
<!-- 底部操作栏 -->
		<view class="footer-bar app-bottom-bar" :class="{ 'footer-bar--tab': showTabBar }">
			<view class="footer-left" @tap.stop="handleAllCheck(!isAllChecked)">
				<view class="checkbox-circle" :class="{ 'is-on': isAllChecked }">
					<text v-if="isAllChecked" class="checkbox-mark">✓</text>
				</view>
				<text class="select-all-text">全选</text>
			</view>

			<view class="footer-right">
				<view v-if="manageFlag" class="total-info">
					<text class="total-label">总计</text>
					<text class="total-price">{{ selectedMarketingLoading ? '计算中…' : selectedMarketingError ? '—' : '¥' + totalPrice }}</text>
				</view>
				<view v-if="manageFlag" class="settle-btn" :class="{disabled: selectedCount === 0 || selectedMarketingLoading || selectedMarketingError}" @click.stop="handleSettle">
					结算{{ selectedCount > 0 ? `(${selectedCount})` : '' }}
				</view>
				<view v-if="!manageFlag" class="settle-btn delete-batch-btn" :class="{disabled: selectedItemCount === 0}" @click.stop="deleteAllGoods">
					删除{{ selectedItemCount > 0 ? `(${selectedItemCount})` : '' }}
				</view>
			</view>
		</view>
	</view>
</template>

<script>
// #ifdef MP-WEIXIN
import { createMiniProgramSessionMixin } from '@/mixins/miniProgramSessionMixin.js';
const miniProgramSessionMixin = createMiniProgramSessionMixin(function () { this.getCartList(); }, function () { this.cartList = []; this.initialized = true; this.showLoginGuide = true; });
// #endif
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import { imageUtil } from '@/utils/imageUtil.js';
	import AddressSelector from '@/components/AddressSelector/AddressSelector.vue';  // ✅ 新增
	import ErrorHandler from '@/utils/errorHandler.js';  // ✅ 新增
	import LoginGuide from "@/components/LoginGuide/LoginGuide.vue";
	import ProductMarketingLabels from '@/components/Marketing/ProductMarketingLabels.vue';
	import {loadCartMarketing,marketingSkuKey,marketingSpecText} from '@/utils/marketingCart';
	import {activityTimingText} from '@/utils/marketingForm';
	import {activityUsePath} from '@/utils/marketingNavigation';
	import { appendFxUserId } from '@/utils/shareUtil.js'
	import { readMineNavbar } from '@/utils/mineNavbar.js';

	export default {
    // #ifdef MP-WEIXIN
    mixins: [miniProgramSessionMixin],
    // #endif
		components: {
			ProductMarketingLabels,
			AddressSelector,
			LoginGuide
		},
		props: {
			pageShowVersion: {
				type: Number,
				default: 0
			},
			showTabBar: {
				type: Boolean,
				default: true
			}
		},
		data() {
			return {
				cartContentReady: false,
				handledPageShowVersion: 0,
				miniProgramAuthPending: false,
				showLoginGuide: false,  // 确保这个存在且默认值为false
				loginGuideTitle: "请先登录",
				loginGuideDesc: "登录后即可查看完整内容和好友动态",
				uploadsrc: uploadUrl,
				avatar: "",
				...readMineNavbar(40),
				manageFlag: true,
				cartList: [],
				initialized: false,
				updateTimer: null,
				loading: false,
				selectedAddress: null,
				paymentRetryCount: 0,
				searchKeyword: '',
				searchTimer: null,
				canBack: false,
				videoImageFallback: {},
				marketingNow: Date.now(),
                marketingClock: null,
                marketingRequestSequence: 0
			};
		},
		watch: {
			pageShowVersion(version) {
				if (!this.cartContentReady || version <= this.handledPageShowVersion) return;
				const firstShow = this.handledPageShowVersion === 0;
				this.handledPageShowVersion = version;
				// 首次请求由 mounted 发起；兼容小程序初始 prop 晚于 mounted 到达。
				if (!firstShow) this.handlePageVisible();
			}
		},
		computed: {
            selectedMarketingLoading() { return this.cartList.some(group => group.marketingLoading && (group.validItems || []).some(item => item.pickOn)); },
            selectedMarketingError() { return this.cartList.some(group => group.marketingError && (group.validItems || []).some(item => item.pickOn)); },
			isAllChecked: {
				get() {
					let has = false;
					const allOn = this.cartList.every(group => {
						const items = group.validItems || [];
						if (!items.length) return true;
						has = true;
						return items.every(item => item.pickOn);
					});
					return has && allOn;
				},
				set(value) {
					this.handleAllCheck(value);
				}
			},
			totalPrice() {
				let total = 0;
				this.cartList.forEach(group => {
					(group.validItems || []).forEach(item => {
						if (item.pickOn) {
							total += Number(this.cartUnitPrice(group,item)) * item.quantity;
						}
					});
				});
				return total.toFixed(2);
			},
			selectedCount() {
				let count = 0;
				this.cartList.forEach(group => {
					(group.validItems || []).forEach(item => {
						if (item.pickOn) {
							count += item.quantity;
						}
					});
				});
				return count;
			},
			selectedItemCount() {
				let count = 0;
				this.cartList.forEach(group => {
					(group.validItems || []).forEach(item => {
						if (item.pickOn) {
							count += 1;
						}
					});
				});
				return count;
			},
			totalCount() {
				let count = 0;
				this.cartList.forEach(group => {
					if (group.validItems) {
						count += group.validItems.length;
					}
					if (group.invalidItems) {
						count += group.invalidItems.length;
					}
				});
				return count;
			},
			invalidCount() {
				let count = 0;
				this.cartList.forEach(group => {
					if (group.invalidItems) {
						count += group.invalidItems.length;
					}
				});
				return count;
			},
		},
		beforeDestroy(){clearInterval(this.marketingClock);},
        mounted() {
			this.handledPageShowVersion = this.pageShowVersion;
			this.cartContentReady = true;
            this.marketingClock=setInterval(()=>{this.marketingNow=Date.now();},1000);
			this.calculateNavBarHeight();
			this.checkCanBack();
            // #ifdef MP-WEIXIN
            this.prepareMiniProgramSession();
            return;
            // #endif
			this.checkLoginStatus();
			if (this.showLoginGuide) {
				this.cartList = [];
				this.initialized = true;
				return;
			}
			this.getCartList();
		},
		methods: {
            async loadMarketing(group) {
                const sequence = ++this.marketingRequestSequence;
                this.$set(group, 'marketingRequestSequence', sequence);
                this.$set(group, 'marketingLoading', true);
                this.$set(group, 'marketingError', '');
                const currentGroup = () => this.cartList.find(item => String(item.sellerId) === String(group.sellerId) && item.marketingRequestSequence === sequence);
                try {
                    const data = await loadCartMarketing(group, url => this.$get(url, {}, {showLoading:false,showError:false}), (url, body) => this.$post(url, body, {showLoading:false,showError:false}));
                    const current = currentGroup();
                    if (!current) return;
                    this.$set(current, 'marketingOffers', data.offers);
                    this.$set(current, 'marketingPrices', data.prices);
                    this.$set(current, 'marketingSkuPrices', data.skuPrices);
                } catch (e) {
                    const current = currentGroup();
                    if (current) this.$set(current, 'marketingError', e.message || '购物车优惠加载失败');
                } finally {
                    const current = currentGroup();
                    if (current) this.$set(current, 'marketingLoading', false);
                }
            },
            cartUnitPrice(group,item){const key=marketingSkuKey(item.productId,item.productSpec);return Object.prototype.hasOwnProperty.call(group.marketingSkuPrices||{},key)?group.marketingSkuPrices[key]:item.productPrice;},
            cartFlash(group,item){return Object.prototype.hasOwnProperty.call(group.marketingPrices||{},String(item.productId))?(group.marketingOffers||[]).find(a=>a.category==='SECKILL'&&(a.scope==='ALL'||(a.productIds||[]).some(id=>String(id)===String(item.productId)))):null;},
            cartFlashTime(group,item){return activityTimingText(this.cartFlash(group,item),this.marketingNow);},
            openMarketing(activity){uni.navigateTo({url:activityUsePath(activity)});},
			// onPageShow 是 uni-app 生命周期名，不能作为 ref 可调用的普通方法。
			handlePageVisible() {
				this.calculateNavBarHeight();
				if (this.showTabBar) {
					try { uni.showTabBar({ animation: false }); } catch (e) { }
				}
				// #ifdef MP-WEIXIN
                return this.prepareMiniProgramSession();
                // #endif
                this.checkLoginStatus();
				if (this.showLoginGuide) {
					this.cartList = [];
					this.initialized = true;
					return;
				}
				this.getCartList();
			},
			checkCanBack() {
				const pages = getCurrentPages();
				this.canBack = pages.length > 1;
			},
			goBack() {
				uni.navigateBack({
					delta: 1
				});
			},
			checkLoginStatus() {
                // #ifdef MP-WEIXIN
                this.showLoginGuide = !this.miniProgramAuthPending && !uni.getStorageSync('token');
                return;
                // #endif
				const token = uni.getStorageSync('token');
				const userInfo = uni.getStorageSync('userInfo');

				console.log('[首页] 检查登录状态 - token:', token ? '存在' : '不存在', 'userInfo:', userInfo ? '存在' : '不存在');

				// ✅ 修复：增加更严格的判断条件，同时检查token和userInfo
				// 只有当两者都不存在时才认为未登录
				if (!token && !userInfo) {
					console.log('[首页] 未登录，显示登录引导');
					// 未登录，显示登录引导
					this.showLoginGuide = true;
					this.loginGuideTitle = '请先登录';
					this.loginGuideDesc = '登录后即可查看完整内容和好友动态';
				} else if (token) {
					// ✅ 有token就认为已登录，隐藏登录引导
					console.log('[首页] 已登录，隐藏登录引导');
					this.showLoginGuide = false;
				} else {
					// ✅ 边界情况：有userInfo但没token，可能是token刚保存，延迟再检查一次
					console.log('[首页] 边界情况：有userInfo但没token，延迟再检查');
					setTimeout(() => {
						const retryToken = uni.getStorageSync('token');
						if (!retryToken) {
							console.log('[首页] 二次检查仍无token，显示登录引导');
							this.showLoginGuide = true;
						} else {
							console.log('[首页] 二次检查发现token，隐藏登录引导');
							this.showLoginGuide = false;
						}
					}, 500);
				}
			},
			// 登录成功处理
			handleLoginSuccess() {
                // #ifdef MP-WEIXIN
                return this.completeMiniProgramLogin();
                // #endif
				// 登录成功后隐藏弹窗并加载数据
				this.showLoginGuide = false;
				this.getCartList();
				// this.loadFollowData();
			},
			goShopping() {
				uni.switchTab({
					url: '/pages/index/index'
				});
			},
			// 搜索商品
			handleSearch() {
				this.getCartList(this.searchKeyword);
			},
			// 输入时实时搜索（防抖）
			onSearchInput() {
				clearTimeout(this.searchTimer);
				this.searchTimer = setTimeout(() => {
					this.getCartList(this.searchKeyword);
				}, 500);
			},
			// 清空搜索，显示全部
			clearSearch() {
				this.searchKeyword = '';
				this.getCartList();
			},
			// 聚焦搜索框
			focusSearch() {
				// 点击搜索区域时自动聚焦
			},
			// 格式化规格显示，过滤null值
			formatSpec(spec) {
				if (!spec) return '默认规格';
				// 过滤掉包含null的规格项
				const parts = spec.split('|').filter(part => {
					return part && !part.includes('null');
				});
				return parts.length > 0 ? parts.join(' | ') : '默认规格';
			},
			getProductImage(img) {
				if (!img) return '/static/logo.jpg';

				let imagePath = '';

				if (typeof img === 'string') {
					try {
						const parsed = JSON.parse(img);
						if (Array.isArray(parsed) && parsed.length > 0) {
							imagePath = parsed[0];
						} else {
							imagePath = img;
						}
					} catch (e) {
						imagePath = img;
					}
				} else if (Array.isArray(img)) {
					imagePath = img[0] || '';
				} else {
					imagePath = img;
				}

				const url = imageUtil.getImageUrl(imagePath);
				if (this.isVideoUrl(url)) {
					return this.getVideoSnapshotUrl(imagePath);
				}
				return url;
			},
			isVideoUrl(url) {
				if (!url) return false;
				const cleanUrl = String(url).split('?')[0].toLowerCase();
				return cleanUrl.endsWith('.mp4') || cleanUrl.endsWith('.mov') || cleanUrl.endsWith('.avi') || cleanUrl.endsWith('.m3u8');
			},
			getVideoSnapshotUrl(videoUrl) {
				const url = imageUtil.getImageUrl(videoUrl);
				if (!url) return '';
				const cleanUrl = url.split('?')[0];
				if (cleanUrl.includes('.myqcloud.com/') || cleanUrl.includes('.cos.')) {
					return cleanUrl + '?ci-process=snapshot&time=1&format=jpg&width=400';
				}
				if (cleanUrl.includes('/api/files/')) {
					return cleanUrl.replace(/\.(mp4|mov|avi|m3u8)$/i, '.jpeg');
				}
				return url + '?ci-process=snapshot&time=1&format=jpg';
			},
			isProductVideo(img) {
				if (!img) return false;
				let imagePath = '';
				if (typeof img === 'string') {
					try {
						const parsed = JSON.parse(img);
						if (Array.isArray(parsed) && parsed.length > 0) {
							imagePath = parsed[0];
						} else {
							imagePath = img;
						}
					} catch (e) {
						imagePath = img;
					}
				} else if (Array.isArray(img)) {
					imagePath = img[0] || '';
				} else {
					imagePath = img;
				}
				return this.isVideoUrl(imageUtil.getImageUrl(imagePath));
			},
			getProductVideoUrl(img) {
				if (!img) return '';
				let imagePath = '';
				if (typeof img === 'string') {
					try {
						const parsed = JSON.parse(img);
						if (Array.isArray(parsed) && parsed.length > 0) {
							imagePath = parsed[0];
						} else {
							imagePath = img;
						}
					} catch (e) {
						imagePath = img;
					}
				} else if (Array.isArray(img)) {
					imagePath = img[0] || '';
				} else {
					imagePath = img;
				}
				return imageUtil.getImageUrl(imagePath);
			},
			getShopAvatar(group) {
				return imageUtil.getUserAvatar(group);
			},
			getProductDisplayImage(item) {
				if (this.videoImageFallback[item.id]) {
					return this.getVideoPlaceholder();
				}
				return this.getProductImage(item.productImage);
			},
			handleImageError(item) {
				if (this.isProductVideo(item.productImage)) {
					this.$set(this.videoImageFallback, item.id, true);
				}
			},
			getVideoPlaceholder() {
				return 'data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iNDAwIiBoZWlnaHQ9IjQwMCIgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvc3ZnIj48cmVjdCB3aWR0aD0iMTAwJSIgaGVpZ2h0PSIxMDAlIiBmaWxsPSIjMWExYTFhIi8+PGNpcmNsZSBjeD0iMjAwIiBjeT0iMjAwIiByPSI1MCIgZmlsbD0icmdiYSgyNTUsMjU1LDI1NSwwLjMpIi8+PHBhdGggZD0iTTE4NSAxNjBsNjAgMzAtNjAgMzBaIiBmaWxsPSJyZ2JhKDI1NSwyNTUsMjU1LDAuOCkiLz48L3N2Zz4=';
			},
			goShop(item) {
				uni.navigateTo({
					url: `/subpages/shop/productDetail/productDetail?id=${item.productId}`,
				});
			},
			// 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
		async refreshData() {
			return this.getCartList(this.searchKeyword);
		},
		async getCartList(keyword = '') {
				try {
					this.loading = true;

					const res = await this.$get("/cart/list", {
						keyword: keyword.trim()
					}, {
						showLoading: false
					});

					const processItems = (array) => {
						return array.map(group => {
							if (group.items && Array.isArray(group.items)) {
								const validItems = [];
								const invalidItems = [];

								group.items.forEach(row => {
									const processedItem = { ...row, pickOn: false };
									delete processedItem.checked;
									if (row.productStatus === 0 || row.productStatus === 2) {
										invalidItems.push(processedItem);
									} else {
										validItems.push(processedItem);
									}
								});

								const processedGroup = {
									...group,
									shopPick: false,
									validItems: validItems,
									invalidItems: invalidItems,
									showInvalid: false,
									items: group.items
								};
								delete processedGroup.checked;
								return processedGroup;
							} else {
								const emptyGroup = {
									...group,
									validItems: [],
									invalidItems: [],
									showInvalid: false
								};
								delete emptyGroup.checked;
								return emptyGroup;
							}
						});
					};

					this.cartList = processItems(Array.isArray(res.data) ? res.data : []);
					await Promise.all(this.cartList.map(group => this.loadMarketing(group)));

					if (keyword && this.cartList.length === 0) {
						uni.showToast({
							title: '未找到相关商品',
							icon: 'none',
							duration: 2000
						});
					}

					console.log('[购物车] 加载成功，店铺数:', this.cartList.length);

				} catch (error) {
					console.error('[购物车] 加载失败:', error);
					uni.showToast({
						title: '加载失败，请重试',
						icon: 'none'
					});
				} finally {
					this.loading = false;
					this.initialized = true;
				}
			},
			toggleManage() {
				this.manageFlag = !this.manageFlag;
			},
			onItemTap(e) {
				const ds = (e.currentTarget && e.currentTarget.dataset) || {};
				this.toggleItemAt(Number(ds.g), Number(ds.i));
			},
			onShopTap(e) {
				const ds = (e.currentTarget && e.currentTarget.dataset) || {};
				this.toggleShopAt(Number(ds.g));
			},
			cloneCart() {
				return this.cartList.map(group => ({
					...group,
					validItems: (group.validItems || []).map(item => ({ ...item })),
					invalidItems: (group.invalidItems || []).map(item => ({ ...item }))
				}));
			},
			toggleItemAt(gIndex, iIndex) {
				const next = this.cloneCart();
				const group = next[gIndex];
				if (!group || !group.validItems || !group.validItems[iIndex]) {
					return;
				}
				group.validItems[iIndex].pickOn = !group.validItems[iIndex].pickOn;
				group.shopPick = group.validItems.length > 0 && group.validItems.every(item => item.pickOn);
				this.cartList = next;
			},
			toggleShopAt(gIndex) {
				const next = this.cloneCart();
				const group = next[gIndex];
				if (!group || !group.validItems) {
					return;
				}
				const on = !group.shopPick;
				group.validItems.forEach(item => {
					item.pickOn = on;
				});
				group.shopPick = on && group.validItems.length > 0;
				this.cartList = next;
			},
			handleAllCheck(value) {
				const next = this.cloneCart();
				next.forEach(group => {
					(group.validItems || []).forEach(item => {
						item.pickOn = value;
					});
					group.shopPick = value && (group.validItems || []).length > 0;
				});
				this.cartList = next;
			},
			toggleInvalidItems(group) {
				group.showInvalid = !group.showInvalid;
			},
			async clearInvalidItems(group) {
				if (!group.invalidItems || group.invalidItems.length === 0) {
					return;
				}

				uni.showModal({
					title: '提示',
					content: '确定要清空失效商品吗？',
					success: async (res) => {
						if (res.confirm) {
							const invalidIds = group.invalidItems.map(item => item.id);
							try {
								await this.$post('/cart/batchRemove', {
									cartItemIds: invalidIds
								}, {
									loadingText: '清空中...'
								});

								uni.showToast({
									title: '清空成功',
									icon: 'none'
								});

								this.getCartList();
							} catch (error) {
								console.error('[购物车] 清空失效商品失败:', error);
								uni.showToast({
									title: '清空失败，请重试',
									icon: 'none'
								});
							}
						}
					}
				});
			},
			changeQuantity(item, newQuantity) {
				if (newQuantity < 1) {
					newQuantity = 1;
				}
				if (newQuantity > item.productStock) {
					uni.showToast({
						title: "已达到最大购买数量",
						icon: "none",
					});
					return;
				}
				item.quantity = newQuantity;

				clearTimeout(this.updateTimer);
				this.updateTimer = setTimeout(() => {
					this.updateCartQuantity(item.id, newQuantity);
				}, 500);
			},

			async updateCartQuantity(cartItemId, quantity) {
				try {
					await ErrorHandler.retryOnError(async () => {
						await this.$post("/cart/update", {
							cartItemId,
							quantity
						}, {
							showLoading: false,
						});
					}, 3, 1000);

					console.log('[购物车] 数量更新成功');

				} catch (err) {
					ErrorHandler.handleApiError(err, {
						showToast: true,
						logError: true,
						context: '更新商品数量'
					});

					this.getCartList();
				}
			},

			increaseCount(item) {
				this.changeQuantity(item, item.quantity + 1);
			},

			decreaseCount(item) {
				this.changeQuantity(item, item.quantity - 1);
			},
			deleteGoods(id) {
				uni.showModal({
					title: "提示",
					content: "确定要删除该商品吗？",
					success: (res) => {
						if (res.confirm) {
							this.$post("/cart/remove", {
								cartItemId: id
							}, {
								loadingText: "删除中...",
							}).then(() => {
								uni.showToast({
									icon: 'none',
									title: '删除成功',
								});
								this.getCartList()
							});
						}
					},
				});
			},

			deleteAllGoods() {
				const selectedIds = [];
				this.cartList.forEach(group => {
					(group.validItems || []).forEach(item => {
						if (item.pickOn) {
							selectedIds.push(item.id);
						}
					});
				});
				if (selectedIds.length === 0) {
					uni.showToast({
						title: "请选择要删除的商品",
						icon: "none",
					});
					return;
				}
				uni.showModal({
					title: "提示",
					content: `确定要删除选中的 ${selectedIds.length} 件商品吗？`,
					success: (res) => {
						if (res.confirm) {
							this.$post("/cart/batchRemove", {
								cartItemIds: selectedIds
							}, {
								loadingText: "删除中...",
							}).then(() => {
								uni.showToast({
									icon: 'none',
									title: '删除成功',
								});
								this.getCartList()
							});
						}
					},
				});
			},
			async handleSettle() {
                if (this.selectedMarketingLoading || this.selectedMarketingError) {
                    uni.showToast({title: this.selectedMarketingLoading ? '优惠计算中，请稍候' : '优惠加载失败，请重试', icon: 'none'});
                    return;
                }
				const selectedItems = [];
				const selectedSellers = new Set();
				let totalAmount = 0;
				let selectedSellerName = '';

				this.cartList.forEach(group => {
					if (group.validItems && group.validItems.length > 0) {
						group.validItems.forEach(item => {
							if (item.pickOn) {
								selectedItems.push({
									cartItemId: item.id,
									productId: item.productId,
									productName: item.productName,
									productImage: item.productImage,
									specText: marketingSpecText(item.productSpec),
									price: this.cartUnitPrice(group,item),
									quantity: item.quantity,
									subtotal: Number(this.cartUnitPrice(group,item)) * item.quantity,
									sellerId: group.sellerId
								});
								totalAmount += Number(this.cartUnitPrice(group,item)) * item.quantity;
								selectedSellers.add(group.sellerId);
								selectedSellerName = group.sellerName;
							}
						});
					}
				});

				if (selectedItems.length === 0) {
					uni.showToast({
						title: "请选择要结算的商品",
						icon: "none",
					});
					return;
				}

				if (selectedSellers.size > 1) {
					uni.showModal({
						title: '提示',
						content: '暂不支持同时结算多个店铺的商品，请分开结算',
						showCancel: false,
						confirmText: '知道了'
					});
					return;
				}

				const orderData = {
					source: 'cart',
					sellerId: Array.from(selectedSellers)[0],
					cartItemIds: selectedItems.map(item => item.cartItemId),
					items: selectedItems
				};

				uni.navigateTo({
					url: `/subpages/order/confirm?data=${encodeURIComponent(JSON.stringify(orderData))}`
				});
			},

			async createMergeOrder(params) {
				try {
					const orderItems = params.items.map(item => ({
						productId: item.productId,
						quantity: item.quantity,
						price: String(item.price),
						productSpec: item.productSpec || ''
					}));

					const result = await this.$post('/order/create', {
						items: orderItems,
						addressId: params.shippingAddressId,
						orderType: 1,
						buyerRemark: '',
						channel: 'MINI_PROGRAM'
					});

					console.log('[购物车] 创建订单成功:', result);
					return result;

				} catch (error) {
					console.error('[购物车] 创建订单失败:', error);
					throw error;
				}
			},

			async invokeDouhongPayment(orderData) {
				const DouhongPayment = (await import('@/utils/douhongPayment.js')).default;

				try {
					uni.showLoading({
						title: '正在调起支付...',
						mask: true
					});

					const paymentResult = await DouhongPayment.invokeMiniProgramPayment(
						orderData.paymentParams
					);

					uni.hideLoading();

					console.log('[购物车] 支付成功', paymentResult);

					uni.showToast({
						title: '支付成功',
						icon: 'success',
						duration: 2000
					});

					await this.clearSelectedItems();

					setTimeout(() => {
						uni.redirectTo({
							url: `/subpages/order/others/paySuccess?orderNo=${orderData.orderNo}&totalAmount=${orderData.totalAmount}`
						});
					}, 2000);

				} catch (error) {
					uni.hideLoading();

					console.error('[购物车] 支付失败:', error);

					if (error.type === 'cancel') {
						uni.showToast({
							title: '已取消支付',
							icon: 'none',
							duration: 2000
						});
					} else {
						const errorMessage = DouhongPayment.getUserFriendlyError(error);

						uni.showModal({
							title: '支付失败',
							content: errorMessage,
							confirmText: '重新支付',
							cancelText: '取消',
							success: (res) => {
								if (res.confirm) {
									if (this.paymentRetryCount >= 3) {
										uni.showToast({
											title: '支付失败次数过多，请稍后再试',
											icon: 'none',
											duration: 3000
										});
										return;
									}

									this.paymentRetryCount++;

									this.invokeDouhongPayment(orderData);
								} else {
									uni.showToast({
										title: '订单已创建，可在订单列表中查看',
										icon: 'none',
										duration: 3000
									});
								}
							}
						});
					}
				}
			},

			async clearSelectedItems() {
				const selectedIds = [];
				this.cartList.forEach(group => {
					(group.validItems || []).forEach(item => {
						if (item.pickOn) {
							selectedIds.push(item.id);
						}
					});
				});

				if (selectedIds.length > 0) {
					try {
						await this.$post('/cart/batchRemove', {
							cartItemIds: selectedIds
						});

						console.log('[购物车] 已清空选中项');

						this.getCartList();

					} catch (error) {
						console.error('[购物车] 清空购物车失败:', error);
					}
				}
			},
			handleShare() {
				const selectedGoods = [];
				this.cartList.forEach(group => {
					(group.validItems || []).forEach(item => {
						if (item.pickOn) {
							selectedGoods.push(item);
						}
					});
				});
				if (selectedGoods.length === 0) {
					uni.showToast({
						title: "请选择要分享的商品",
						icon: "none",
					});
					return;
				}

				uni.showModal({
					title: '分享提示',
					content: '请点击右上角的"..."按钮，选择"转发"分享给好友',
					showCancel: false,
					confirmText: '知道了'
				});
			},
			goToUser(item) {
				uni.navigateTo({
					url: `/subpages/user/user?userId=${item.sellerId}`,
				});
			},
			handleShareAppMessage(res) {
				return {
					title: "自定义标题",
					path: appendFxUserId("/pages/index/index?id=123"),
					imageUrl: "https://qaw.wwyxc.xyz/api/files/images/public/fenxiang1.png",
				};
			},
			calculateNavBarHeight() {
				Object.assign(this, readMineNavbar(40));
			},
		},
	};
</script>

<style lang="scss" scoped>
	.cart-root {
		height: 100vh;
		min-height: 0;
		background-color: #f5f5f5;
		display: flex;
		flex-direction: column;
		box-sizing: border-box;
	}
	.cart-root.cart-root--tab {
		height: 100%;
	}

	.list-scroll {
		width: 100%;
		height: 0;
		min-height: 0;
		flex: 1;
		background-color: #f5f5f5;
	}

	.container {
		display: flex;
		flex-direction: column;
		height: 100vh;
		background-color: #f5f5f5;
		box-sizing: border-box;
	}

	/* 自定义导航栏 */
	.custom-nav-bar {
		width: 100%;
		box-sizing: border-box;
		background-color: #fff;
		flex-shrink: 0;

		.nav-content {
			display: flex;
			align-items: center;
			justify-content: space-between;
			padding: 0 20rpx;
			position: relative;
			/* #ifdef APP-PLUS */
			height: 100% !important;
			top: -8rpx;
			/* #endif */

			.nav-title {
				font-size: 41rpx;
				font-weight: bold;
				color: #1a1a1a;
				letter-spacing: -0.5rpx;
			}

			.nav-right {
				min-width: 80rpx;
			}
		}
	}

	/* 搜索栏样式 */
	.search-bar {
		display: flex;
		align-items: center;
		margin: 0;
		padding: 18rpx 20rpx;
		background-color: #ffffff;
		border-bottom: 1rpx solid #f0f1f3;
		flex-shrink: 0;
	}

	.filter-btn {
		padding: 10rpx 22rpx;
		margin-right: 14rpx;
		background-color: #f5f6f8;
		border-radius: 28rpx;

		text {
			font-size: 26rpx;
			color: #4b5058;
		}
	}

	.search-input {
		flex: 1;
		display: flex;
		align-items: center;
		padding: 12rpx 20rpx;
		background-color: #f5f6f8;
		border-radius: 28rpx;
		gap: 8rpx;

		input {
			flex: 1;
			font-size: 26rpx;
			color: #1f2329;
		}
	}

	.manage-btn {
		margin-left: 16rpx;
		text {
			font-size: 28rpx;
			color: #333;
		}
	}

	/* 商品列表 */
	.goods-list {
		width: 100%;
		min-height: 100%;
		margin: 0 auto;
		padding: 20rpx 20rpx 0;
		display: flex;
		flex-direction: column;
		box-sizing: border-box;
	}

	/* 店铺卡片 */
	.shop-card {
		background-color: #ffffff;
		border-radius: 24rpx;
		margin-bottom: 20rpx;
		box-shadow: 0 4rpx 16rpx rgba(31, 45, 61, 0.06);
		overflow: hidden;
	}

	/* 店铺头部 */
	.shop-header {
		display: flex;
		align-items: center;
		padding: 20rpx 20rpx 10rpx;
	}

	.shop-checkbox {
		margin-right: 12rpx;
	}

	.checkbox-circle {
		width: 40rpx;
		height: 40rpx;
		border: 2rpx solid #d6dae1;
		border-radius: 50%;
		display: flex;
		align-items: center;
		justify-content: center;

		&.is-on {
			background-color: #3475f5;
			border-color: #3475f5;
		}

		&.disabled {
			background-color: #f2f3f5;
			border-color: #e6e8eb;
		}
	}

	.checkbox-mark {
		font-size: 24rpx;
		line-height: 1;
		color: #fff;
		font-weight: 700;
	}

	.shop-avatar {
		width: 52rpx;
		height: 52rpx;
		border-radius: 50%;
		background-color: #f2f3f5;
		display: flex;
		align-items: center;
		justify-content: center;
		margin-right: 12rpx;
		overflow: hidden;
	}

	.shop-avatar-img {
		width: 52rpx;
		height: 52rpx;
		border-radius: 50%;
	}

	.shop-info {
		flex: 1;
		min-width: 0;
		display: flex;
		align-items: center;
		gap: 10rpx;
	}

	.shop-name {
		min-width: 0;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
		font-size: 28rpx;
		color: #1f2329;
		font-weight: 600;
	}

	/* 商品项 */
	.goods-item {
		display: flex;
		align-items: flex-start;
		padding: 12rpx 20rpx 24rpx;
		border-bottom: 1rpx solid #f2f3f5;

		&:last-child {
			border-bottom: none;
		}

		&.invalid {
			opacity: 0.7;
		}
	}

	.item-checkbox {
		flex-shrink: 0;
		padding: 20rpx 12rpx 20rpx 0;
		margin-right: 6rpx;
		position: relative;
		z-index: 20;
	}

	.item-content {
		flex: 1;
		min-width: 0;
		display: flex;
		gap: 18rpx;
	}

		.item-image-wrapper {
			position: relative;
			width: 160rpx;
			height: 160rpx;
			border-radius: 16rpx;
			overflow: hidden;
			flex-shrink: 0;
		}

		.item-image-wrapper .item-image {
			width: 100%;
			height: 100%;
		}

		.item-image-wrapper .item-video {
			width: 100%;
			height: 100%;
			border-radius: 16rpx;
		}

		.item-image {
			width: 160rpx;
			height: 160rpx;
			border-radius: 16rpx;
			flex-shrink: 0;
		}

		.video-play-overlay {
			position: absolute;
			top: 50%;
			left: 50%;
			transform: translate(-50%, -50%);
			display: flex;
			align-items: center;
			justify-content: center;
		}

		.play-icon {
			width: 44rpx;
			height: 44rpx;
			border-radius: 50%;
			background: rgba(0, 0, 0, 0.5);
			position: relative;
			display: flex;
			align-items: center;
			justify-content: center;
		}

		.play-icon::after {
			content: '';
			width: 0;
			height: 0;
			border-style: solid;
			border-width: 10rpx 0 10rpx 18rpx;
			border-color: transparent transparent transparent #fff;
			margin-left: 4rpx;
		}

	.item-info {
		flex: 1;
		min-width: 0;
		display: flex;
		flex-direction: column;
		justify-content: space-between;
		min-height: 160rpx;
	}

	.item-title {
		max-width: 100%;
		white-space: normal;
		word-break: break-all;
		overflow-wrap: anywhere;
		font-size: 28rpx;
		color: #1f2329;
		font-weight: 500;
		line-height: 1.42;
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 2;
		overflow: hidden;

		&.invalid-title {
			color: #999;
		}
	}

	.item-spec {
		max-width: 100%;
		min-width: 0;
		display: inline-flex;
		padding: 4rpx 12rpx;
		background-color: #f2f3f5;
		border-radius: 8rpx;
		margin-top: 10rpx;
		align-self: flex-start;

		text {
			font-size: 22rpx;
			color: #8b919a;
			min-width: 0;
			white-space: normal;
			word-break: break-all;
		}
	}

	.item-bottom {
		display: flex;
		flex-wrap: wrap;
		gap: 8rpx;
		justify-content: space-between;
		align-items: center;
		margin-top: auto;
		padding-top: 8rpx;
	}

	.item-price {
		font-size: 32rpx;
		color: #fc5252;
		font-weight: bold;

		&.invalid-price {
			color: #999;
			text-decoration: line-through;
		}
	}

	.invalid-qty {
		font-size: 24rpx;
		color: #8b919a;
	}

	/* 数量控制器 */
	.quantity-control {
		display: flex;
		flex-shrink: 0;
		margin-left: auto;
		align-items: center;
		border: 1rpx solid #e6e8eb;
		border-radius: 12rpx;
		overflow: hidden;
	}

	.qty-btn {
		width: 52rpx;
		height: 48rpx;
		display: flex;
		justify-content: center;
		align-items: center;
		background-color: #f5f6f8;

		text {
			font-size: 26rpx;
			color: #4b5058;
		}
	}

	.qty-num {
		min-width: 56rpx;
		height: 48rpx;
		line-height: 48rpx;
		text-align: center;
		font-size: 26rpx;
		color: #1f2329;
		background-color: #fff;
		border-left: 1rpx solid #e6e8eb;
		border-right: 1rpx solid #e6e8eb;
	}

	/* 删除图标：与商品图垂直居中对齐 */
	.delete-icon {
		display: flex;
		align-items: center;
		align-self: center;
		padding-left: 12rpx;
	}

	/* 失效商品 */
	.invalid-section {
		padding: 12rpx 20rpx 20rpx;
		border-top: 1rpx solid #f2f3f5;
	}

	.invalid-header {
		display: flex;
		justify-content: space-between;
		align-items: center;
	}

	.invalid-left {
		display: flex;
		align-items: center;
		gap: 8rpx;
	}

	.invalid-text {
		font-size: 24rpx;
		color: #8b919a;
	}

	.invalid-actions {
		display: flex;
		align-items: center;
		gap: 24rpx;
	}

	.action-link {
		font-size: 24rpx;
		color: #3475f5;

		&.clear {
			color: #8b919a;
		}
	}

	.invalid-list {
		margin-top: 10rpx;
	}

	.invalid-image-wrapper {
		position: relative;
		width: 160rpx;
		height: 160rpx;
		border-radius: 16rpx;
		overflow: hidden;
		flex-shrink: 0;
	}

	.invalid-image-wrapper .item-image {
		width: 100%;
		height: 100%;
	}

	.invalid-mask {
		position: absolute;
		top: 0;
		left: 0;
		right: 0;
		bottom: 0;
		background-color: rgba(31, 45, 61, 0.55);
		border-radius: 16rpx;
		display: flex;
		justify-content: center;
		align-items: center;

		text {
			color: #ffffff;
			font-size: 22rpx;
		}
	}

	/* 空购物车 */
	.empty-wrapper {
		flex: 1;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: flex-start;
		padding: 220rpx 40rpx 80rpx;
	}

	.empty-cart-icon {
		display: flex;
		align-items: center;
		justify-content: center;
		margin-bottom: 30rpx;
	}

	.empty-cart-img {
		width: 320rpx;
	}

	.empty-text {
		font-size: 28rpx;
		color: #8b919a;
	}

	.no-more {
		padding: 20rpx 0 40rpx;
		text-align: center;
		font-size: 22rpx;
		color: #b0b5bd;
	}

	/* 底部操作栏 */
	.footer-bar {
		width: 100%;
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 14rpx 20rpx;
		padding-bottom: calc(14rpx + env(safe-area-inset-bottom));
		box-sizing: border-box;
		background-color: #ffffff;
		box-shadow: 0 -2rpx 12rpx rgba(0, 0, 0, 0.04);
		flex-shrink: 0;
		position: relative;
		z-index: 999;
	}
	.footer-bar.footer-bar--tab {
		// 主导航页已在外层为底栏和安全区预留空间。
		padding-bottom: 14rpx;
	}

	.footer-left {
		display: flex;
		align-items: center;
		gap: 12rpx;
	}

	.select-all-text {
		font-size: 28rpx;
		color: #1f2329;
	}

	.footer-right {
		display: flex;
		align-items: center;
		gap: 20rpx;
	}

	.total-info {
		display: flex;
		align-items: baseline;
		gap: 8rpx;
	}

	.total-label {
		font-size: 26rpx;
		color: #1f2329;
	}

	.total-price {
		font-size: 32rpx;
		color: #fc5252;
		font-weight: bold;
	}

	.settle-btn {
		min-width: 176rpx;
		height: 72rpx;
		line-height: 72rpx;
		text-align: center;
		background: linear-gradient(to right, #ff6b6b, #fc5252);
		color: #ffffff;
		border-radius: 36rpx;
		font-size: 28rpx;
		font-weight: 500;

		&.disabled {
			opacity: 0.6;
		}
	}

	.delete-batch-btn {
		background: linear-gradient(to right, #ff8a65, #e53935);
	}
.cart-marketing-error{color:#d83232;font-size:24rpx;padding:16rpx}.cart-marketing-flash{color:#ff4d55;font-size:22rpx;padding-bottom:8rpx}
</style>

<style lang="scss">
	.cart-native-check--lock {
		pointer-events: none;
	}

	checkbox.cart-native-check .wx-checkbox-input {
		width: 36rpx;
		height: 36rpx;
		border-radius: 50% !important;
		border: 1px solid #ddd !important;
		background: #fff !important;
	}

	checkbox.cart-native-check .wx-checkbox-input.wx-checkbox-input-checked {
		background: #000 !important;
		border-color: #000 !important;
	}

	checkbox.cart-native-check .wx-checkbox-input.wx-checkbox-input-checked::before {
		color: #fff !important;
	}
</style>
