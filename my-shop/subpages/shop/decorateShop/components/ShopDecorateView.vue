<template>
	<view class="shop-decorate-view">
		<!-- 全屏轮播风格 -->
		<view v-if="shopSignboardStyle === 'fullscreen'" class="shop-header shop-header--fullscreen">
			<swiper 
				class="fullscreen-swiper"
				:indicator-dots="true"
				:autoplay="true"
				:interval="4000"
				:duration="500"
				:circular="true"
				indicator-color="rgba(255,255,255,0.4)"
				indicator-active-color="#fff"
				@change="onSwiperChange"
			>
				<swiper-item v-for="(item, index) in fullscreenImages" :key="index" @click="handleFullscreenItemClick(item)">
					<image 
						class="fullscreen-image" 
						:src="item.image" 
						mode="aspectFill"
					/>
					<view v-if="item.navName" class="fullscreen-nav-overlay">
						<text class="fullscreen-nav-name">{{ item.navName }}</text>
					</view>
				</swiper-item>
			</swiper>
			<view class="fullscreen-indicator-area">
				<view class="fullscreen-arrow" @click="scrollToContent">
					<u-icon name="arrow-up" color="#fff" size="36"></u-icon>
				</view>
			</view>
		</view>

		<!-- 非全屏风格：店铺招牌区域 -->
		<view
			v-else-if="shopSignboardStyle && shopSignboardStyle !== ''"
			class="shop-header"
			:class="{ 'shop-header--classic': shopSignboardStyle === 'classic', 'shop-header--minimal': shopSignboardStyle === 'minimal', 'shop-header--default2': shopSignboardStyle === 'default2' }"
			:style="{ paddingTop: shopSignboardStyle === 'minimal' ? 0 : paddingTop + 'px' }"
		>
			<image
				v-if="headerBackgroundUrl && shopSignboardStyle !== 'minimal'"
				:key="headerBackgroundUrl"
				class="shop-header-bg"
				:class="{ 'shop-header-bg-loaded': headerBgLoaded }"
				:src="headerBackgroundUrl"
				mode="aspectFill"
				@load="headerBgLoaded = true"
				@error="headerBgLoaded = false"
			/>
			<!-- <view class="status-bar-placeholder" :style="{ height: statusBarHeight + 'px' }"></view> -->

			<!-- 经典/极简风格：浮出卡片 -->
			<view v-if="shopSignboardStyle === 'classic' || shopSignboardStyle === 'minimal'" class="header-card" :class="{ 'header-card--minimal': shopSignboardStyle === 'minimal' }">
				<view class="user-info user-info--classic">
					<image class="avatar" :src="userInfo.avatarUrl || userInfo.avatar || ''" mode="aspectFill" />
					<view class="info-content">
						<view style="display: flex; align-items: center; gap: 8rpx">
							<text class="nickname">{{ userInfo.nickname || userInfo.shopName || '店铺' }}</text>
							<image v-if="userInfo && userInfo.isVip" :src="userInfo.vipIconUrl || '/static/viptag.png'" style="width: 34rpx; height: 34rpx" />
							<image v-if="(userInfo && userInfo.isAgent === 1 && userInfo.agentIconUrl) && badgeImageSource(userInfo.agentIconUrl)" :src="badgeImageSource(userInfo.agentIconUrl)" @error="onBadgeImageError(userInfo.agentIconUrl)" style="width: 34rpx; height: 34rpx" />
							<image v-if="(userInfo && userInfo.hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" :src="badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/wxtag.png')" style="width: 36rpx; height: 20rpx" />
						</view>
						<view class="status" style="display: flex; gap: 12rpx; margin-top: 10rpx">
							<view>动态 {{ userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount ? userInfo.pushStatus.todayDynamicCount : '--' }}</view>
							<view>上新 {{ userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount ? userInfo.pushStatus.totalDynamicCount : '--' }}</view>
							<view>人气 {{ userInfo.shopVisitCount ? userInfo.shopVisitCount : '--' }}</view>
						</view>
					</view>
				</view>
			</view>

			<!-- 默认/default2风格：原有布局 -->
			<view v-else class="header-content">
				<view class="user-info">
					<image class="avatar" :src="userInfo.avatarUrl || userInfo.avatar || ''" mode="aspectFill" />
					<view class="info-content">
						<view style="display: flex; align-items: center; gap: 8rpx">
							<text class="nickname">{{ userInfo.nickname || userInfo.shopName || '店铺' }}</text>
							<image v-if="userInfo && userInfo.isVip" :src="userInfo.vipIconUrl || '/static/viptag.png'" style="width: 34rpx; height: 34rpx" />
							<image v-if="(userInfo && userInfo.isAgent === 1 && userInfo.agentIconUrl) && badgeImageSource(userInfo.agentIconUrl)" :src="badgeImageSource(userInfo.agentIconUrl)" @error="onBadgeImageError(userInfo.agentIconUrl)" style="width: 34rpx; height: 34rpx" />
							<image v-if="(userInfo && userInfo.hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" :src="badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/wxtag.png')" style="width: 36rpx; height: 20rpx" />
						</view>
						<view class="status" style="display: flex; gap: 12rpx; margin-top: 10rpx">
							<view>动态 {{ userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount ? userInfo.pushStatus.todayDynamicCount : '--' }}</view>
							<view>上新 {{ userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount ? userInfo.pushStatus.totalDynamicCount : '--' }}</view>
							<view>人气 {{ userInfo.shopVisitCount ? userInfo.shopVisitCount : '--' }}</view>
						</view>
					</view>
				</view>
			</view>
		</view>

		<view class="shop-content">
			<!-- 全屏风格：用户信息卡片 -->
			<view v-if="shopSignboardStyle === 'fullscreen'" class="fullscreen-user-card">
				<view class="user-info user-info--fullscreen">
					<image class="avatar" :src="userInfo.avatarUrl || userInfo.avatar || ''" mode="aspectFill" />
					<view class="info-content">
						<view style="display: flex; align-items: center; gap: 8rpx">
							<text class="nickname">{{ userInfo.nickname || userInfo.shopName || '店铺' }}</text>
							<image v-if="userInfo && userInfo.isVip" :src="userInfo.vipIconUrl || '/static/viptag.png'" style="width: 34rpx; height: 34rpx" />
							<image v-if="(userInfo && userInfo.isAgent === 1 && userInfo.agentIconUrl) && badgeImageSource(userInfo.agentIconUrl)" :src="badgeImageSource(userInfo.agentIconUrl)" @error="onBadgeImageError(userInfo.agentIconUrl)" style="width: 34rpx; height: 34rpx" />
							<image v-if="(userInfo && userInfo.hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" :src="badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/wxtag.png')" style="width: 36rpx; height: 20rpx" />
						</view>
						<view class="status" style="display: flex; gap: 12rpx; margin-top: 10rpx">
							<view>动态 {{ userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount ? userInfo.pushStatus.todayDynamicCount : '--' }}</view>
							<view>上新 {{ userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount ? userInfo.pushStatus.totalDynamicCount : '--' }}</view>
							<view>人气 {{ userInfo.shopVisitCount ? userInfo.shopVisitCount : '--' }}</view>
						</view>
					</view>
				</view>
			</view>

			<!-- 模块区域：从 moduleList 动态渲染 -->
			<view :class="['module-region', shopSignboardStyle === 'classic' || shopSignboardStyle === 'default2' ? 'module-region--float' : '', shopSignboardStyle === 'minimal' ? 'module-region--minimal' : '']">
			<view style="height: 7rpx;"></view>
			<view v-for="(mod, modIdx) in visibleModuleList" :key="modIdx" class="module-block">
				<!-- 公告模块 announcement -->
				<view v-if="mod.moduleType === 'announcement' && mod.content" class="announcement-wrap">
					<!-- 单行：走马灯 -->
					<view v-if="mod.mode === 'single'" class="announcement-marquee">
						<u-icon name="volume-fill" color="#ff9400" size="28"></u-icon>
						<view class="announcement-marquee-content">
							<text class="announcement-marquee-text">{{ formatAnnouncementContent(mod.content) }}</text>
						</view>
					</view>
					<!-- 多行：静态显示 -->
					<view v-else-if="mod.mode === 'multi'" class="announcement-multi">
						<text class="announcement-multi-text">{{ mod.content }}</text>
					</view>
					<!-- 文字链接：单行可点击 -->
					<view v-else-if="mod.mode === 'link'" class="announcement-link" @click="handleAnnouncementLinkClick(mod)">
						<text class="announcement-link-text">{{ formatAnnouncementContent(mod.content) }}</text>
					</view>
				</view>

				<!-- 轮播图模块 carousel -->
				<view v-else-if="mod.moduleType === 'carousel' && mod.productItems && mod.productItems.length > 0" class="carousel-wrap">
					<view v-if="mod.moduleTitle" class="carousel-title">{{ mod.moduleTitle }}</view>
					<swiper
						class="carousel-swiper"
						:class="'carousel-swiper--' + (mod.layoutStyle || 'medium')"
						:indicator-dots="true"
						:autoplay="true"
						:interval="4000"
						:duration="500"
						:circular="true"
						indicator-color="rgba(255,255,255,0.4)"
						indicator-active-color="#fff"
					>
						<swiper-item v-for="(item, idx) in mod.productItems" :key="idx" @click="handleCarouselItemClick(item)">
							<image v-if="getItemImage(item)" class="carousel-item-img" :src="getItemImage(item)" mode="aspectFill" />
							<view v-else class="carousel-item-placeholder"></view>
						</swiper-item>
					</swiper>
				</view>

				<!-- 海报模块 poster -->
				<view v-else-if="mod.moduleType === 'poster' && mod.productItems && mod.productItems.length > 0" class="poster-wrap">
					<view v-if="mod.moduleTitle" class="poster-title">{{ mod.moduleTitle }}</view>

					<!-- 单列 -->
					<view v-if="mod.style === 'single'" class="poster-grid poster-grid--single">
						<view v-for="(item, idx) in getPosterDisplayItems(mod)" :key="idx" class="poster-item" @click="handlePosterItemClick(item)">
							<image v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="widthFix" />
							<view v-else class="poster-item-placeholder"></view>
						</view>
					</view>

					<!-- 双列 -->
					<view v-else-if="mod.style === 'double'" class="poster-grid poster-grid--double">
						<view v-for="(item, idx) in getPosterDisplayItems(mod)" :key="idx" class="poster-item" @click="handlePosterItemClick(item)">
							<image v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
							<view v-else class="poster-item-placeholder"></view>
						</view>
					</view>

					<!-- 三列 -->
					<view v-else-if="mod.style === 'multi'" class="poster-grid poster-grid--multi">
						<view v-for="(item, idx) in getPosterDisplayItems(mod)" :key="idx" class="poster-item" @click="handlePosterItemClick(item)">
							<image v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
							<view v-else class="poster-item-placeholder"></view>
						</view>
					</view>

					<!-- 多图滑动 -->
					<scroll-view v-else-if="mod.style === 'slide'" scroll-x class="poster-slide">
						<view class="poster-slide-inner">
							<view v-for="(item, idx) in mod.productItems" :key="idx" class="poster-slide-item" @click="handlePosterItemClick(item)">
								<image v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
								<view v-else class="poster-item-placeholder"></view>
							</view>
						</view>
					</scroll-view>

					<!-- 三图组合1 -->
					<view v-else-if="mod.style === 'combo1'" class="poster-combo poster-combo--combo1">
						<view class="poster-combo-left" @click="handlePosterItemClick(mod.productItems[0])">
						<image v-if="getItemImage(mod.productItems[0])" class="poster-item-img" :src="getItemImage(mod.productItems[0])" mode="aspectFill" />
						<view v-else class="poster-item-placeholder"></view>
					</view>
					<view class="poster-combo-right">
						<view v-for="(item, idx) in getPosterComboRightItems(mod)" :key="idx" class="poster-combo-right-item" @click="handlePosterItemClick(item)">
								<image v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
								<view v-else class="poster-item-placeholder"></view>
							</view>
						</view>
					</view>

					<!-- 三图组合2 -->
					<view v-else-if="mod.style === 'combo2'" class="poster-combo poster-combo--combo2">
						<view class="poster-combo-left">
							<view v-for="(item, idx) in getPosterComboLeftItems(mod)" :key="idx" class="poster-combo-left-item" @click="handlePosterItemClick(item)">
								<image v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
								<view v-else class="poster-item-placeholder"></view>
							</view>
						</view>
						<view class="poster-combo-right" @click="handlePosterItemClick(mod.productItems[2])">
							<image v-if="getItemImage(mod.productItems[2])" class="poster-item-img" :src="getItemImage(mod.productItems[2])" mode="aspectFill" />
							<view v-else class="poster-item-placeholder"></view>
						</view>
					</view>

					<!-- 三图组合3 -->
					<view v-else-if="mod.style === 'combo3'" class="poster-combo poster-combo--combo3">
						<view class="poster-combo-top" @click="handlePosterItemClick(mod.productItems[0])">
						<image v-if="getItemImage(mod.productItems[0])" class="poster-item-img" :src="getItemImage(mod.productItems[0])" mode="aspectFill" />
							<view v-else class="poster-item-placeholder"></view>
						</view>
						<view class="poster-combo-bottom">
							<view v-for="(item, idx) in getPosterBottomItems(mod)" :key="idx" class="poster-combo-bottom-item" @click="handlePosterItemClick(item)">
								<image v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
								<view v-else class="poster-item-placeholder"></view>
							</view>
						</view>
					</view>
				</view>

				<!-- 商品橱窗模块 showcase -->
				<view v-else-if="mod.moduleType === 'showcase' && mod.productItems && mod.productItems.length > 0" class="showcase-wrap">
					<!-- 模块标题 -->
					<view v-if="mod.moduleTitle" class="showcase-title">{{ mod.moduleTitle }}</view>

					<!-- 单列/双列/三列 -->
					<view v-if="mod.columnStyle === 'single' || mod.columnStyle === 'double' || mod.columnStyle === 'triple'" class="showcase-grid" :class="'showcase-grid--' + mod.columnStyle">
						<view
							v-for="(item, idx) in getShowcaseDisplayItems(mod)"
							:key="idx"
							class="showcase-item"
							@click="handleShowcaseItemClick(item)"
						>
							<view class="showcase-item-image-wrap">
								<image
									v-if="getItemImage(item)"
									class="showcase-item-image"
									:src="getItemImage(item)"
									:mode="mod.columnStyle === 'single' ? 'widthFix' : 'aspectFill'"
									width="100%"
									:height="mod.columnStyle === 'single' ? 'auto' : '300rpx'"
								></image>
								<view v-else class="showcase-item-placeholder"></view>
							</view>
							<view class="showcase-item-info">
								<text class="showcase-item-name">{{ getShowcaseItemName(item) }}</text>
								<text v-if="getShowcaseItemPrice(item)" class="showcase-item-price">¥{{ getShowcaseItemPrice(item) }}</text>
							</view>
						</view>
					</view>

					<!-- 滑动 -->
					<scroll-view v-else-if="mod.columnStyle === 'slide'" scroll-x class="showcase-slide">
						<view class="showcase-slide-content">
							<view
								v-for="(item, idx) in mod.productItems"
								:key="idx"
								class="showcase-slide-item"
								@click="handleShowcaseItemClick(item)"
							>
								<view class="showcase-item-image-wrap">
									<image
										v-if="getItemImage(item)"
										class="showcase-item-image"
										:src="getItemImage(item)"
										mode="aspectFill"
										width="100%"
										height="100%"
									></image>
									<view v-else class="showcase-item-placeholder"></view>
								</view>
								<view class="showcase-slide-item-info">
									<text class="showcase-item-name">{{ getShowcaseItemName(item) }}</text>
									<text v-if="getShowcaseItemPrice(item)" class="showcase-item-price">¥{{ getShowcaseItemPrice(item) }}</text>
								</view>
							</view>
						</view>
					</scroll-view>
				</view>

				<!-- 视频模块 video -->
				<view v-else-if="mod.moduleType === 'video' && mod.videoUrl" class="video-wrap">
					<view v-if="mod.moduleTitle" class="video-title">{{ mod.moduleTitle }}</view>
					<view class="video-player-wrap">
						<video
							class="video-player"
							:src="getVideoDisplayUrl(mod.videoUrl)"
							controls
							show-center-play-btn
							show-play-btn
							object-fit="cover"
						></video>
					</view>
				</view>

				<!-- 导航模块 nav -->
				<view v-else-if="mod.moduleType === 'nav' && mod.productItems && mod.productItems.length > 0" class="nav-wrap">
					<view v-if="mod.moduleTitle" class="nav-title">{{ mod.moduleTitle }}</view>
					<view class="nav-grid" :class="'nav-grid--' + (mod.style || 'row4')">
						<view v-for="(item, idx) in mod.productItems" :key="idx" class="nav-item" @click="handleCarouselItemClick(item)">
							<image v-if="getItemImage(item)" class="nav-item-icon" :src="getItemImage(item)" mode="aspectFill" />
							<view v-else class="nav-item-icon-placeholder"></view>
							<text class="nav-item-name">{{ item.name || '' }}</text>
						</view>
					</view>
				</view>
			</view>
			<view style="height: 14rpx;"></view>
		</view>

		</view>
	</view>
</template>

<script>
import badgeImagesMixin from '@/utils/badgeImages.js';
import { uploadUrl } from '@/utils/BaseUrl';
import { normalizeImageUrl } from '@/utils/imageUrl.js'
import { statusBarHeight } from '@/utils/navbar';
import { TIME_OPTIONS } from '../decorateShopConfig.js';
import { getShareShopLink } from '@/utils/shareShopSession.js';
import pdfCache from '@/utils/pdfCache.js';

const DECORATE_PREVIEW_KEY = '__shop_decorate_preview__';

export default {
  mixins: [badgeImagesMixin],
	name: 'ShopDecorateView',
	components: {},
	props: {
		userId: {
			type: String,
			default: null,
		},
		paddingTop: {
			type: Number,
			default: 10,
		},
		signBoard: {
			type: Object,
			default: null,
		},
		allProduct: {
			type: Object,
			default: null,
		},
		moduleList: {
			type: Array,
			default: () => [],
		},
		isMine: {
			type: Boolean,
			default: true,
		},
		decoratePreviewMode: {
			type: Boolean,
			default: false,
		},
		userInfo: {
			type: Object,
			default: () => ({}),
		},
		dynamicList: {
			type: Array,
			default: () => [],
		},
		isLoading: {
			type: Boolean,
			default: false,
		},
		hasMore: {
			type: Boolean,
			default: true,
		},
		dataInitialized: {
			type: Boolean,
			default: false,
		},
	},
	data() {
		return {
			statusBarHeight,
			headerBgLoaded: false,
			// PDF 信息缓存（id -> { name, fileUrl }），避免重复查询
			pdfInfoCache: {},
		};
	},
	computed: {
		visibleModuleList() {
			if (!this.moduleList || !Array.isArray(this.moduleList)) return [];
			return this.moduleList.filter((mod) => {
				const pt = mod && mod.privacyType ? mod.privacyType : 'public';
				if (pt === 'private') return !!this.isMine;
				return true;
			});
		},
		fullscreenImages() {
			if (!this.signBoard || !this.signBoard.productItems || !Array.isArray(this.signBoard.productItems)) {
				return [];
			}
			return this.signBoard.productItems.map((item, index) => {
				const itemType = item.itemType || 'product';
				let image = null;
				let navName = '';
				let itemId = null;

				// image 获取逻辑
				if (item.coverPath && item.coverPath.length > 0) {
					image = item.coverPath;
				} else {
					if (itemType === 'product' && item.product) {
						image = item.product.mainImage || item.product.imageList?.[0] || '';
					} else if (itemType === 'tag' && item.tag) {
						image = item.tag.categoryIcon || '';
					} else if (itemType === 'friend' && item.friend && item.friend.avatarName) {
						// 好友头像（与 signboardEditor 一致：去掉 /uploads/ 前缀后拼 uploadUrl）
						image = item.friend.avatarName.replace(/\/uploads\//g, '');
					}
				}

				// navName 获取逻辑：item.name 优先级最高
				if (item.name && item.name.length > 0) {
					navName = item.name;
				} else {
					if (itemType === 'product' && item.product) {
						navName = item.product.name || item.product.description || '';
					} else if (itemType === 'tag' && item.tag) {
						navName = item.tag.categoryName || '';
					} else if (itemType === 'tagGroup' && item.tagGroup) {
						navName = item.tagGroup.categoryName || '';
					} else if (itemType === 'friend' && item.friend) {
						navName = item.friend.nickname || item.friend.memo || '';
					} else if (itemType === 'pdf' && item.pdf) {
						navName = item.pdf.name || item.pdf.fileName || '';
					}
				}

				// itemId 获取逻辑
				if (itemType === 'product' && item.product) {
					itemId = item.productId;
				} else if (itemType === 'tag' && item.tag) {
					itemId = item.tagId;
				} else if (itemType === 'tagGroup' && item.tagGroup) {
					itemId = item.tagGroupId;
				} else if (itemType === 'friend' && item.friendId) {
					itemId = item.friendId;
				}

				// 时间类型：navName 按 TIME_OPTIONS 关联
				let timeKey = '';
				if (itemType === 'time' && item.timeKey) {
					timeKey = item.timeKey;
					const opt = TIME_OPTIONS.find((o) => o.key === timeKey);
					if (!navName && opt) {
						navName = opt.name;
					}
				}

				// PDF 类型：pdfId 映射（点击后按ID查询 fileUrl 打开）
				let pdfId = '';
				if (itemType === 'pdf' && item.pdfId) {
					pdfId = item.pdfId;
					if (!navName) {
						const cached = this.pdfInfoCache[String(pdfId)];
						navName = (cached && cached.name) || 'PDF文档';
					}
				}

				return {
					image: normalizeImageUrl(image, uploadUrl),
					navName: navName.length > 0 ? navName : '',
					itemType,
					itemId,
					timeKey,
					pdfId,
					rawItem: item,
					index
				};
			}).filter(item => item.image);
		},
		shopSignboardStyle() {
			console.log('this.signBoard', this.signBoard);
			if (this.signBoard && this.signBoard.style) {
				return this.signBoard.style;
			}
			return '';
		},
		headerBackgroundUrl() {
			if (this.signBoard && this.signBoard .bgFilePath) {
				return normalizeImageUrl(this.signBoard.bgFilePath, uploadUrl);
			}
			return '';
		},
	},
	watch: {
		signBoard: {
			handler() {
				// 数据由父组件控制
			},
			immediate: true,
		},
	},
	methods: {
		getPosterDisplayItems(mod) {
			if (!mod || !mod.productItems) return [];
			const items = mod.productItems;
			const style = mod.style;
			const limit = style === 'single' ? 1 : style === 'double' ? 2 : style === 'multi' ? 3 : items.length;
			return items.slice(0, limit);
		},
		getPosterComboRightItems(mod) {
			if (!mod || !mod.productItems) return [];
			return mod.productItems.slice(1, 3);
		},
		getPosterComboLeftItems(mod) {
			if (!mod || !mod.productItems) return [];
			return mod.productItems.slice(0, 2);
		},
		getPosterBottomItems(mod) {
			if (!mod || !mod.productItems) return [];
			return mod.productItems.slice(1, 3);
		},
		getItemImage(item) {
			if (!item) return '';
			if (item.coverPath && item.coverPath.length > 0) {
				return normalizeImageUrl(item.coverPath, uploadUrl);
			}
			if (item.itemType === 'product' && item.product) {
				const img = item.product.mainImage || (item.product.imageList && item.product.imageList[0]) || '';
				return img ? normalizeImageUrl(img, uploadUrl) : '';
			}
			if (item.itemType === 'tag' && item.tag) {
				const img = item.tag.categoryIcon || '';
				return img ? normalizeImageUrl(img, uploadUrl) : '';
			}
			if (item.itemType === 'tagGroup' && item.tagGroup) {
				const img = item.tagGroup.categoryIcon || '';
				return img ? normalizeImageUrl(img, uploadUrl) : '';
			}
			return '';
		},
		getPosterItemName(item) {
			if (!item) return '';
			if (item.name) return item.name;
			if (item.itemType === 'product' && item.product) {
				return item.product.name || item.product.description || '';
			}
			if (item.itemType === 'tag' && item.tag) {
				return item.tag.categoryName || '';
			}
			if (item.itemType === 'tagGroup' && item.tagGroup) {
				return item.tagGroup.categoryName || '';
			}
			return '';
		},
		handlePosterItemClick(item) {
			if (!item) return;
			if (item.itemType === 'product' && item.productId) {
				uni.navigateTo({
					url: `/subpages/shop/productDetail/productDetail?id=${item.productId}`
				});
			} else if (item.itemType === 'tag' && item.tagId) {
				const title = item.tag ? item.tag.categoryName : '';
				uni.navigateTo({
					url: `/subpages/productList/productList?category2Id=${item.tagId}&title=${title}&userId=${this.userId || ""}`
				});
			} else if (item.itemType === 'tagGroup' && item.tagGroupId) {
				const title = item.tagGroup ? item.tagGroup.categoryName : '';
				uni.navigateTo({
					url: `/subpages/productList/productList?category1Id=${item.tagGroupId}&title=${title}&userId=${this.userId || ""}`
				});
			} else if (item.itemType === 'time' && item.timeKey) {
				this.navigateToProductListByTime(item.timeKey);
			} else if (item.itemType === 'friend' && item.friendId) {
				this.navigateToFriendUser(item.friendId);
			} else if (item.itemType === 'pdf' && item.pdfId) {
				this.openPdfById(item.pdfId);
			}
		},
		handleCarouselItemClick(item) {
			if (!item) return;
			if (item.itemType === 'product' && item.productId) {
				uni.navigateTo({
					url: `/subpages/shop/productDetail/productDetail?id=${item.productId}`
				});
			} else if (item.itemType === 'tag' && item.tagId) {
				const title = item.tag ? item.tag.categoryName : '';
				uni.navigateTo({
					url: `/subpages/productList/productList?category2Id=${item.tagId}&title=${title}&userId=${this.userId || ""}`
				});
			} else if (item.itemType === 'tagGroup' && item.tagGroupId) {
				const title = item.tagGroup ? item.tagGroup.categoryName : '';
				uni.navigateTo({
					url: `/subpages/productList/productList?category1Id=${item.tagGroupId}&title=${title}&userId=${this.userId || ""}`
				});
			} else if (item.itemType === 'time' && item.timeKey) {
				this.navigateToProductListByTime(item.timeKey);
			} else if (item.itemType === 'friend' && item.friendId) {
				this.navigateToFriendUser(item.friendId);
			} else if (item.itemType === 'pdf' && item.pdfId) {
				this.openPdfById(item.pdfId);
			}
		},
		formatAnnouncementContent(content) {
			if (!content) return '';
			return String(content).replace(/\r\n|\r|\n/g, ' ');
		},
		getShowcaseDisplayItems(mod) {
			if (!mod || !mod.productItems) return [];
			const limit = mod.columnStyle === 'single' ? 1 : mod.columnStyle === 'double' ? 2 : 3;
			return mod.productItems.slice(0, limit);
		},
		getShowcaseItemName(item) {
			const clean = (s) => (s || '').replace(/[\r\n]/g, '');
			if (item.name) return clean(item.name);
			if (item.itemType === 'product' && item.product) {
				return clean(item.product.name || item.product.description || '无标题');
			}
			if (item.itemType === 'tag' && item.tag) {
				return clean(item.tag.categoryName || '未命名分类');
			}
			if (item.itemType === 'tagGroup' && item.tagGroup) {
				return clean(item.tagGroup.categoryName || '未命名分类');
			}
			return '商品/标签';
		},
		getShowcaseItemPrice(item) {
			if (item.itemType === 'product' && item.product) {
				return item.product.price || null;
			}
			return null;
		},
		onSwiperChange(e) {
			console.log('[ShopDecorateView] 轮播切换', e.detail.current);
		},
		handleShowcaseItemClick(item) {
			console.log('handleShowcaseItemClick item', item);

			if (item.itemType === 'product' && item.productId) {
				uni.navigateTo({
					url: `/subpages/shop/productDetail/productDetail?id=${item.productId}`
				});
			} else if (item.itemType === 'tag' && item.tagId) {
				const title = item.tag ? item.tag.categoryName : '';
				uni.navigateTo({
					url: `/subpages/productList/productList?category2Id=${item.tagId}&title=${title}&userId=${this.userId || ""}`
				});
			} else if (item.itemType === 'tagGroup' && item.tagGroupId) {
				const title = item.tagGroup ? item.tagGroup.categoryName : '';
				uni.navigateTo({
					url: `/subpages/productList/productList?category1Id=${item.tagGroupId}&title=${title}&userId=${this.userId || ""}`
				});
			} else if (item.itemType === 'time' && item.timeKey) {
				this.navigateToProductListByTime(item.timeKey);
			} else if (item.itemType === 'friend' && item.friendId) {
				this.navigateToFriendUser(item.friendId);
			} else if (item.itemType === 'pdf' && item.pdfId) {
				this.openPdfById(item.pdfId);
			}
		},
		handleFullscreenItemClick(item) {
			console.log('handleFullscreenItemClick item', item);

			if (item.itemType === 'product') {
				uni.navigateTo({
					url: `/subpages/shop/productDetail/productDetail?id=${item.itemId}`
				});
			} else if (item.itemType === 'tag') {
				uni.navigateTo({
					url: `/subpages/productList/productList?category2Id=${item.itemId}&title=${item.rawItem.tag.categoryName}&userId=${this.userId || ""}`
				});
			} else if (item.itemType === 'tagGroup') {
				uni.navigateTo({
					url: `/subpages/productList/productList?category1Id=${item.itemId}&title=${item.rawItem.tagGroup.categoryName}&userId=${this.userId || ""}`
				});
			} else if (item.itemType === 'time' && item.timeKey) {
				this.navigateToProductListByTime(item.timeKey);
			} else if (item.itemType === 'friend' && item.itemId) {
				this.navigateToFriendUser(item.itemId);
			} else if (item.itemType === 'pdf' && item.pdfId) {
				this.openPdfById(item.pdfId);
			}
		},
		handleAnnouncementLinkClick(mod) {
			const linkItem = mod.linkItem;
			if (!linkItem || !linkItem.itemType) return;

			if (linkItem.itemType === 'product' && linkItem.productId) {
				uni.navigateTo({
					url: `/subpages/shop/productDetail/productDetail?id=${linkItem.productId}`
				});
			} else if (linkItem.itemType === 'tag' && linkItem.tagId) {
				const title = linkItem.tag ? linkItem.tag.categoryName : '';
				uni.navigateTo({
					url: `/subpages/productList/productList?category2Id=${linkItem.tagId}&title=${title}&userId=${this.userId || ""}`
				});
			} else if (linkItem.itemType === 'tagGroup' && linkItem.tagGroupId) {
				const title = linkItem.tagGroup ? linkItem.tagGroup.categoryName : '';
				uni.navigateTo({
					url: `/subpages/productList/productList?category1Id=${linkItem.tagGroupId}&title=${title}&userId=${this.userId || ""}`
				});
			} else if (linkItem.itemType === 'time' && linkItem.timeKey) {
				this.navigateToProductListByTime(linkItem.timeKey);
			} else if (linkItem.itemType === 'friend' && linkItem.friendId) {
				this.navigateToFriendUser(linkItem.friendId);
			} else if (linkItem.itemType === 'pdf' && linkItem.pdfId) {
				this.openPdfById(linkItem.pdfId);
			}
		},
		/** 好友类型：跳转好友主页（参照 friend.vue goToUser） */
		navigateToFriendUser(friendId) {
			uni.navigateTo({
				url: `/subpages/user/user?userId=${friendId}`
			});
		},
				/** PDF 类型：按 pdfId 查询文件地址后打开（优先本地缓存，未命中下载后打开并回填缓存） */
		async openPdfById(pdfId) {
			if (!pdfId) return;
			uni.showLoading({ title: '打开中...' });
			try {
				let fileUrl = '';
				let docId = '';
				const cacheKey = String(pdfId);
				if (this.pdfInfoCache[cacheKey] && this.pdfInfoCache[cacheKey].fileUrl) {
					fileUrl = this.pdfInfoCache[cacheKey].fileUrl;
					docId = this.pdfInfoCache[cacheKey].docId || '';
				} else {
					const res = await this.$get('/shop/pdf/getByIds', { ids: pdfId }, { showLoading: false });
					const list = (res && res.code === 200 && res.data) || [];
					const info = list.find((p) => String(p.id) === String(pdfId));
					if (info && info.fileUrl) {
						const normalized = { ...info, name: info.fileName || '未命名.pdf' };
						this.pdfInfoCache = { ...this.pdfInfoCache, [cacheKey]: normalized };
						fileUrl = info.fileUrl;
						docId = info.docId || '';
					}
				}
				uni.hideLoading();
				if (!fileUrl) {
					uni.showToast({ title: 'PDF文件不存在', icon: 'none' });
					return;
				}
				// 本地缓存命中（按 docId）：直接打开本地文件，无需下载
				if (docId) {
					const cachedPath = pdfCache.get(docId);
					if (cachedPath) {
						uni.openDocument({
							filePath: cachedPath,
							fileType: 'pdf',
							showMenu: true,
							fail: () => {
								uni.showToast({ title: '打开PDF失败', icon: 'none' });
							}
						});
						return;
					}
				}
				if (!/^https?:\/\//i.test(fileUrl)) {
					fileUrl = uploadUrl + fileUrl;
				}
				uni.downloadFile({
					url: fileUrl,
					success: (dl) => {
						if (dl.statusCode !== 200) {
							uni.showToast({ title: 'PDF下载失败', icon: 'none' });
							return;
						}
						// 下载成功后按 docId 回填本地缓存，下次直接秒开
						if (docId) {
							pdfCache.save(docId, dl.tempFilePath);
						}
						uni.openDocument({
							filePath: dl.tempFilePath,
							fileType: 'pdf',
							showMenu: true,
							fail: () => {
								uni.showToast({ title: '打开PDF失败', icon: 'none' });
							}
						});
					},
					fail: () => {
						uni.showToast({ title: 'PDF下载失败', icon: 'none' });
					}
				});
			} catch (e) {
				uni.hideLoading();
				console.error('[ShopDecorateView] 打开PDF失败:', e);
				uni.showToast({ title: '打开PDF失败', icon: 'none' });
			}
		},
		/** 时间类型：跳转日期商品页（单日传 date；范围类型 TODO 暂不支持） */
		navigateToProductListByTime(timeKey) {
			const opt = TIME_OPTIONS.find((o) => o.key === timeKey);
			const title = (opt && opt.name) || '';
			const { startTime, endTime } = this.getTimeRangeByTimeKey(timeKey);
			// TODO: 范围类型（本周/本月/近N天/全部）dateProducts 暂不支持，先拦截提示
			if (!startTime || startTime !== endTime) {
				uni.showToast({ title: '该时间类型暂不支持', icon: 'none' });
				return;
			}
			uni.navigateTo({
				url: `/subpages/user/dateProducts?title=${encodeURIComponent(title)}&userId=${this.userId || ''}&shopLink=${encodeURIComponent(getShareShopLink() || '')}&date=${encodeURIComponent(startTime)}`
			});
		},
		/** 时间 key 换算为 startTime / endTime（格式 yyyy-MM-dd） */
		getTimeRangeByTimeKey(timeKey) {
			const pad = (n) => String(n).padStart(2, '0');
			const fmt = (d) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
			const startOfDay = (d) => { const x = new Date(d); x.setHours(0, 0, 0, 0); return x; };
			const endOfDay = (d) => { const x = new Date(d); x.setHours(23, 59, 59, 999); return x; };

			const now = new Date();
			// 全部：不限制时间
			if (timeKey === 'all' || !timeKey) {
				return { startTime: '', endTime: '' };
			}
			if (timeKey === 'today') {
				return { startTime: fmt(startOfDay(now)), endTime: fmt(endOfDay(now)) };
			}
			if (timeKey === 'week') {
				// 本周：周一 00:00:00 ~ 周日 23:59:59
				const day = now.getDay() === 0 ? 7 : now.getDay();
				const monday = new Date(now);
				monday.setDate(now.getDate() - (day - 1));
				const sunday = new Date(monday);
				sunday.setDate(monday.getDate() + 6);
				return { startTime: fmt(startOfDay(monday)), endTime: fmt(endOfDay(sunday)) };
			}
			if (timeKey === 'month') {
				// 本月：1 号 00:00:00 ~ 末号 23:59:59
				const first = new Date(now.getFullYear(), now.getMonth(), 1);
				const last = new Date(now.getFullYear(), now.getMonth() + 1, 0);
				return { startTime: fmt(startOfDay(first)), endTime: fmt(endOfDay(last)) };
			}
			const daysMap = { last7days: 7, last14days: 14, last30days: 30 };
			const days = daysMap[timeKey];
			if (days) {
				// 近 N 天：含今天，起始为 N-1 天前 00:00:00
				const start = new Date(now);
				start.setDate(now.getDate() - (days - 1));
				return { startTime: fmt(startOfDay(start)), endTime: fmt(endOfDay(now)) };
			}
			return { startTime: '', endTime: '' };
		},
		getVideoDisplayUrl(path) {
			if (!path) return '';
			if (/^https?:\/\//i.test(path)) return path;
			return normalizeImageUrl(path, uploadUrl);
		},
		scrollToContent() {
			uni.pageScrollTo({
				selector: '.shop-content',
				duration: 300
			});
		},
	},
};
</script>

<style scoped>
.shop-decorate-view {
	width: 100%;
}

/* 店铺招牌 */
.shop-header {
	height: 520rpx;
	background: linear-gradient(180deg, #f5f6f8 0%, #e9ebef 60%, #dee0e4 100%);
	background-size: cover;
	background-position: center;
	background-repeat: no-repeat;
	position: relative;
	z-index: 10;
	overflow: visible;
	display: flex;
	flex-direction: column;
	justify-content: flex-start;
	box-sizing: border-box;
}

.shop-header--fullscreen {
	position: relative;
	width: 100%;
	height: 90vh;
	overflow: hidden;
}

.fullscreen-swiper {
	width: 100%;
	height: 100%;
}

.fullscreen-image {
	width: 100%;
	height: 100%;
}

.fullscreen-nav-overlay {
	position: absolute;
	left: 50%;
	bottom: 180rpx;
	transform: translateX(-50%);
	background: transparent;
	border-radius: 16rpx;
	padding: 24rpx 48rpx;
	z-index: 10;
	max-width: 90%;
	width: 90%;
	text-align: center;
}

.fullscreen-nav-name {
	font-size: 36rpx;
	color: #fff;
	font-weight: bold;
	line-height: 1.6;
	display: -webkit-box;
	-webkit-box-orient: vertical;
	-webkit-line-clamp: 2;
	overflow: hidden;
	text-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.5);
}

.fullscreen-overlay {
	position: absolute;
	bottom: 200rpx;
	left: 30rpx;
	right: 30rpx;
	z-index: 10;
}

.fullscreen-indicator-area {
	position: absolute;
	bottom: 60rpx;
	left: 0;
	right: 0;
	display: flex;
	flex-direction: column;
	align-items: center;
	z-index: 10;
}

.fullscreen-arrow {
	width: 80rpx;
	height: 80rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	background: rgba(0, 0, 0, 0.3);
	border-radius: 50%;
	animation: bounce 1.5s infinite;
}

@keyframes bounce {
	0%, 100% {
		transform: translateY(0);
	}
	50% {
		transform: translateY(-10rpx);
	}
}

.fullscreen-user-card {
	padding: 30rpx;
	background: #fff;
}

.user-info--fullscreen {
	display: flex;
	align-items: center;
}

.user-info--fullscreen .avatar {
	width: 120rpx;
	height: 120rpx;
	border-radius: 50%;
	border: 3rpx solid #fff;
	box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.1);
}

.user-info--fullscreen .info-content {
	flex: 1;
	margin-left: 24rpx;
}

.user-info--fullscreen .nickname {
	font-size: 36rpx;
	font-weight: bold;
	color: #1a1a1a;
}

.user-info--fullscreen .status {
	font-size: 26rpx;
	color: #999;
}

.user-info--fullscreen .status-divider {
	color: #ddd;
}

.shop-header-bg {
	position: absolute;
	left: 0;
	top: 0;
	width: 100%;
	height: 100%;
	z-index: 0;
	opacity: 0;
	transition: opacity 0.3s ease;
}

.shop-header-bg-loaded {
	opacity: 1;
}

.header-content {
	position: relative;
	z-index: 1;
	flex: 1;
	display: flex;
	flex-direction: column;
	justify-content: flex-end;
	padding: 30rpx 30rpx 40rpx;
}

.user-info {
	z-index: 2;
	display: flex;
	align-items: center;
}

.user-info .avatar {
	width: 60px;
	height: 60px;
	border-radius: 50%;
	border: 2px solid #fff;
	background: rgba(255, 255, 255, 0.1);
}

.user-info .info-content {
	flex: 1;
	margin-left: 10px;
	color: #fff;
}

.user-info .nickname {
	font-size: 16px;
	font-weight: bold;
	display: block;
}

.user-info .status {
	font-size: 12px;
	display: block;
	margin-top: 3px;
}

/* 经典风格 */
.shop-header--classic {
	height: 420rpx;
	display: flex;
	flex-direction: column;
	justify-content: flex-end;
}

/* 经典风格：浮出卡片 */
.header-card {
	position: relative;
	z-index: 2;
	margin: 0 24rpx -40rpx;
	background: rgba(255, 255, 255, 0.95);
	border-radius: 16rpx;
	padding: 24rpx 28rpx;
	box-shadow: 0 4rpx 20rpx rgba(0, 0, 0, 0.08);
	backdrop-filter: blur(10px);
}

.user-info--classic {
	align-items: center;
}

.user-info--classic .avatar {
	width: 88rpx;
	height: 88rpx;
	border: 3rpx solid #fff;
	box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.1);
}

.user-info--classic .info-content {
	color: #333;
}

.user-info--classic .nickname {
	font-size: 32rpx;
	color: #1a1a1a;
}

.user-info--classic .status {
	font-size: 24rpx;
	color: #999;
}

.status-divider {
	color: #ddd;
	margin: 0 4rpx;
}

.vip-badge {
	background: linear-gradient(135deg, #f5c542 0%, #e8a820 100%);
	padding: 4rpx 10rpx;
	border-radius: 6rpx;
}

.vip-text {
	font-size: 20rpx;
	color: #fff;
	font-weight: 600;
}

/* 极简风格 */
.shop-header--minimal {
	background: #f5f6f8;
	height: auto;
}

/* 极简风格：浮出卡片 */
.header-card--minimal {
	margin: 0 24rpx;
	background: #fff;
	border-radius: 0 0 16rpx 16rpx;
	padding: 24rpx 28rpx;
	box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.06);
}

/* default2风格 */
.shop-header--default2 {
	height: 360rpx;
	background: linear-gradient(180deg, #f5f6f8 0%, #e9ebef 60%, #dee0e4 100%);
}

/* 店铺内容 */
.shop-content {
	padding: 0 20rpx;
}

/* 签名/公告 */
.signature-box {
	background-color: #faf5e8;
	color: #FF9400;
	padding: 16rpx 20rpx;
	border-radius: 16rpx;
}

.signature-box--empty {
	background-color: #f5f5f5;
	color: #bbb;
}

.signature-text {
	font-size: 24rpx;
	line-height: 1.5;
}

.signature-text--empty {
	color: #bbb;
}

/* 模块区域(浮出) */
.module-region--float {
	margin-top: 40rpx;
}
.module-region--minimal {
	margin-top: 16rpx;
}

/* 公告模块 - 从 moduleList 加载 */
.announcement-wrap {
	background-color: #fff5e6;
	border-radius: 16rpx;
	overflow: hidden;
}

/* 单行走马灯 */
.announcement-marquee {
	display: flex;
	align-items: center;
	padding: 14rpx 20rpx;
	gap: 12rpx;
	background-color: #fff5e6;
}

.announcement-marquee-content {
	flex: 1;
	overflow: hidden;
	position: relative;
	height: 36rpx;
}

.announcement-marquee-text {
	display: inline-block;
	white-space: nowrap;
	font-size: 26rpx;
	color: #ff9400;
	line-height: 36rpx;
	padding-left: 100%;
	animation: marquee 12s linear infinite;
}

@keyframes marquee {
	0% {
		transform: translateX(0);
	}
	100% {
		transform: translateX(-100%);
	}
}

/* 多行静态显示 */
.announcement-multi {
	background-color: #fff5e6;
	padding: 16rpx 20rpx;
}

.announcement-multi-text {
	font-size: 26rpx;
	color: #ff9400;
	line-height: 1.5;
	word-break: break-word;
	white-space: pre-wrap;
}

/* 文字链接模式 */
.announcement-link {
	background-color: #ffffff;
	border-radius: 16rpx;
	padding: 20rpx 24rpx;
}

.announcement-link-text {
	font-size: 28rpx;
	color: #7EC8E3;
	line-height: 1.5;
	white-space: nowrap;
	overflow: hidden;
	text-overflow: ellipsis;
	display: block;
}

/* 商品橱窗模块 */
.showcase-wrap {
	background: #fff;
	border-radius: 16rpx;
	padding: 20rpx;
}

.showcase-title {
	font-size: 32rpx;
	font-weight: 600;
	color: #333;
	margin-bottom: 20rpx;
	padding-left: 8rpx;
}

/* 网格布局 */
.showcase-grid {
	display: flex;
	flex-wrap: wrap;
	gap: 16rpx;
	width: 100%;
	box-sizing: border-box;
}

.showcase-grid--single {
	flex-direction: column;
}

.showcase-grid--double {
}

.showcase-grid--double .showcase-item {
	width: calc((100% - 16rpx) / 2);
}

.showcase-grid--triple {
}

.showcase-grid--triple .showcase-item {
	width: calc((100% - 32rpx) / 3);
}

.showcase-item {
	display: flex;
	flex-direction: column;
}

.showcase-item-image-wrap {
	position: relative;
	width: 100%;
	aspect-ratio: 1 / 1;
	border-radius: 12rpx;
	overflow: hidden;
	background: #f5f5f5;
}

.showcase-item-image {
	position: absolute;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
}

.showcase-item-placeholder {
	position: absolute;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
	background: #f0f0f0;
}

.showcase-item-info {
	padding: 12rpx 4rpx;
	display: flex;
	flex-direction: column;
}

.showcase-grid--single .showcase-item {
	width: 100%;
}

.showcase-grid--single .showcase-item-image-wrap {
	position: relative;
	width: 100%;
	height: auto;
	overflow: hidden;
}

.showcase-grid--single .showcase-item-image {
	position: relative;
	width: 100%;
	height: auto;
	display: block;
}

.showcase-grid--single .showcase-item-info {
	flex: 1;
	padding: 0;
}

.showcase-item-name {
	width: 100%;
	font-size: 26rpx;
	color: #333;
	line-height: 1.4;
	word-break: break-all;
	overflow: hidden;
	text-overflow: ellipsis;
	display: -webkit-box;
	-webkit-line-clamp: 2;
	-webkit-box-orient: vertical;
	margin-bottom: 8rpx;
}

.showcase-item-price {
	font-size: 28rpx;
	color: #ff4d4f;
	font-weight: 600;
	line-height: 1.4;
}

/* 滑动布局 */
.showcase-slide {
	white-space: nowrap;
}

.showcase-slide-content {
	display: inline-flex;
	gap: 16rpx;
	padding: 4rpx 0;
}

.showcase-slide-item {
	display: inline-flex;
	flex-direction: column;
	width: 220rpx;
	vertical-align: top;
}

.showcase-slide-item-info {
	padding: 12rpx 4rpx;
}

/* 海报模块 */
.poster-wrap {
	background: #fff;
	border-radius: 16rpx;
	padding: 20rpx;
}

.poster-title {
	font-size: 32rpx;
	font-weight: 600;
	color: #333;
	margin-bottom: 20rpx;
	padding-left: 8rpx;
}

.poster-grid {
	display: flex;
	gap: 16rpx;
	width: 100%;
	box-sizing: border-box;
}

.poster-item {
	position: relative;
	overflow: hidden;
	border-radius: 12rpx;
	background: #f5f5f5;
}

.poster-item-img {
	width: 100%;
	height: 100%;
}

.poster-item-placeholder {
	width: 100%;
	height: 100%;
	background: #f0f0f0;
}

/* 单列 */
.poster-grid--single {
	flex-direction: column;
}

.poster-grid--single .poster-item {
	width: 100%;
	height: auto;
}

.poster-grid--single .poster-item-img {
	width: 100%;
	height: auto;
	display: block;
}

.poster-grid--single .poster-item-placeholder {
	width: 100%;
	aspect-ratio: 1 / 1;
}

/* 双列 */
.poster-grid--double .poster-item {
	width: calc((100% - 16rpx) / 2);
	aspect-ratio: 1 / 1;
}

/* 三列 */
.poster-grid--multi {
	gap: 12rpx;
}

.poster-grid--multi .poster-item {
	width: calc((100% - 24rpx) / 3);
	aspect-ratio: 1 / 1;
}

.poster-grid--double .poster-item-img,
.poster-grid--multi .poster-item-img,
.poster-combo--combo1 .poster-item-img,
.poster-combo--combo2 .poster-item-img,
.poster-combo--combo3 .poster-item-img,
.poster-slide-item .poster-item-img {
	position: absolute;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
}

/* 多图滑动 */
.poster-slide {
	white-space: nowrap;
}

.poster-slide-inner {
	display: inline-flex;
	gap: 16rpx;
}

.poster-slide-item {
	position: relative;
	display: inline-flex;
	width: 220rpx;
	height: 220rpx;
	flex-shrink: 0;
	border-radius: 12rpx;
	overflow: hidden;
	background: #f5f5f5;
}

.poster-slide-item .poster-item-placeholder {
	width: 100%;
	height: 100%;
}

/* 三图组合1：左一大图(2/3宽) + 右两小图(1/3宽)，均为正方形 */
.poster-combo--combo1 {
	display: flex;
	flex-direction: row;
	gap: 16rpx;
	width: 100%;
}

.poster-combo--combo1 .poster-combo-left {
	position: relative;
	flex: 2;
	aspect-ratio: 1 / 1;
	border-radius: 12rpx;
	overflow: hidden;
	background: #f5f5f5;
}

.poster-combo--combo1 .poster-combo-right {
	flex: 1;
	display: flex;
	flex-direction: column;
	gap: 16rpx;
}

.poster-combo--combo1 .poster-combo-right-item {
	position: relative;
	width: 100%;
	aspect-ratio: 1 / 1;
	border-radius: 12rpx;
	overflow: hidden;
	background: #f5f5f5;
}

/* 三图组合2：左两小图(1/3宽) + 右一大图(2/3宽)，均为正方形 */
.poster-combo--combo2 {
	display: flex;
	flex-direction: row;
	gap: 16rpx;
	width: 100%;
}

.poster-combo--combo2 .poster-combo-left {
	flex: 1;
	display: flex;
	flex-direction: column;
	gap: 16rpx;
}

.poster-combo--combo2 .poster-combo-left-item {
	position: relative;
	width: 100%;
	aspect-ratio: 1 / 1;
	border-radius: 12rpx;
	overflow: hidden;
	background: #f5f5f5;
}

.poster-combo--combo2 .poster-combo-right {
	position: relative;
	flex: 2;
	aspect-ratio: 1 / 1;
	border-radius: 12rpx;
	overflow: hidden;
	background: #f5f5f5;
}

/* 三图组合3：上一大图(全宽正方形) + 下两小图(各1/2宽正方形) */
.poster-combo--combo3 {
	display: flex;
	flex-direction: column;
	gap: 16rpx;
	width: 100%;
}

.poster-combo--combo3 .poster-combo-top {
	position: relative;
	width: 100%;
	aspect-ratio: 1 / 1;
	border-radius: 12rpx;
	overflow: hidden;
	background: #f5f5f5;
}

.poster-combo--combo3 .poster-combo-bottom {
	display: flex;
	flex-direction: row;
	gap: 16rpx;
}

.poster-combo--combo3 .poster-combo-bottom-item {
	position: relative;
	flex: 1;
	aspect-ratio: 1 / 1;
	border-radius: 12rpx;
	overflow: hidden;
	background: #f5f5f5;
}

.poster-combo-left .poster-item-img,
.poster-combo-right .poster-item-img,
.poster-combo-top .poster-item-img,
.poster-combo-bottom-item .poster-item-img,
.poster-combo-left .poster-item-placeholder,
.poster-combo-right .poster-item-placeholder,
.poster-combo-top .poster-item-placeholder,
.poster-combo-bottom-item .poster-item-placeholder {
	width: 100%;
	height: 100%;
}

/* 轮播图模块 */
.carousel-wrap {
	background: #fff;
	border-radius: 16rpx;
	padding: 20rpx;
}

.carousel-title {
	font-size: 32rpx;
	font-weight: 600;
	color: #333;
	margin-bottom: 20rpx;
	padding-left: 8rpx;
}

.carousel-swiper {
	width: 100%;
	border-radius: 12rpx;
	overflow: hidden;
}

.carousel-swiper--small {
	height: 220rpx;
}

.carousel-swiper--medium {
	height: 520rpx;
}

.carousel-swiper--large {
	height: 800rpx;
}

.carousel-item-img {
	width: 100%;
	height: 100%;
}

.carousel-item-placeholder {
	width: 100%;
	height: 100%;
	background: #f0f0f0;
}

/* 导航模块 */
.video-wrap {
	background: #fff;
	border-radius: 16rpx;
	padding: 20rpx;
}

.video-title {
	font-size: 32rpx;
	font-weight: 600;
	color: #333;
	margin-bottom: 20rpx;
	padding-left: 8rpx;
}

.video-player-wrap {
	width: 100%;
	border-radius: 12rpx;
	overflow: hidden;
	background: #000;
}

.video-player {
	width: 100%;
	height: 420rpx;
}

.nav-wrap {
	background: #fff;
	border-radius: 16rpx;
	padding: 20rpx;
}

.nav-title {
	font-size: 32rpx;
	font-weight: 600;
	color: #333;
	margin-bottom: 20rpx;
	padding-left: 8rpx;
}

.nav-grid {
	display: flex;
	flex-wrap: wrap;
}

.nav-grid--row4 .nav-item {
	width: 25%;
}

.nav-grid--row5 .nav-item {
	width: 20%;
}

.nav-item {
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 16rpx 8rpx;
	box-sizing: border-box;
}

.nav-item-icon {
	width: 80rpx;
	height: 80rpx;
	border-radius: 16rpx;
	background: #f5f5f5;
}

.nav-item-icon-placeholder {
	width: 80rpx;
	height: 80rpx;
	border-radius: 16rpx;
	background: #f0f0f0;
}

.nav-item-name {
	font-size: 22rpx;
	color: #333;
	margin-top: 8rpx;
	text-align: center;
	line-height: 1.3;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
	max-width: 120rpx;
}
</style>