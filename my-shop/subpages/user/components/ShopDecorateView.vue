<template>
	<view class="shop-decorate-view" :class="{ 'shop-decorate-view--modules-only': modulesOnly }">
		<!-- 全屏轮播风格 -->
		<view v-if="!modulesOnly && shopSignboardStyle === 'fullscreen'" class="shop-header shop-header--fullscreen" :style="{ height: fullscreenHeaderHeight ? fullscreenHeaderHeight + 'px' : '' }">
			<swiper
				class="fullscreen-swiper"
				:indicator-dots="true"
				:autoplay="fullscreenAutoplayStarted"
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
						lazy-load
						:src="isSlideReady(index) ? getFullscreenSlideSrc(item) : ''" 
						mode="aspectFill"
						@load="onFullscreenImageLoad(index)"
						@error="onFullscreenImageError(index)"
					/>
					<view v-if="item.navName" class="fullscreen-nav-overlay">
						<text class="fullscreen-nav-name">{{ item.navName }}</text>
					</view>
				</swiper-item>
			</swiper>
			<!-- <view class="fullscreen-indicator-area">
				<view class="fullscreen-arrow" @click="scrollToContent">
					<u-icon name="arrow-up" color="#fff" size="36"></u-icon>
				</view>
			</view> -->
		</view>

		<!-- 非全屏风格：店铺招牌区域 -->
		<view
			v-else-if="!modulesOnly && shopSignboardStyle && shopSignboardStyle !== ''"
			class="shop-header"
			:class="{ 'shop-header--classic': shopSignboardStyle === 'classic', 'shop-header--minimal': shopSignboardStyle === 'minimal', 'shop-header--default2': shopSignboardStyle === 'default2' }"
			:style="{ paddingTop: shopSignboardStyle === 'minimal' ? minimalHeaderPadding + 'px' : paddingTop + 'px' }"
		>
			<image lazy-load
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

			<!-- 经典风格：浮出卡片（极简风格的卡片移至导航功能条下方，见 module-region 内） -->
			<view v-if="shopSignboardStyle === 'classic'" class="header-card">
				<view class="user-info user-info--classic">
					<image lazy-load class="avatar" :src="avatarSrc" @error="onAvatarError" mode="aspectFill" />
					<view class="info-content">
						<view style="display: flex; align-items: center; gap: 8rpx">
							<text class="nickname">{{ userInfo.nickname || userInfo.shopName || '店铺' }}</text>
							<image lazy-load v-if="userInfo && userInfo.isVip && !vipUseTextBadge" :src="vipIconSrc" @error="onVipIconError" style="width: 34rpx; height: 34rpx" />
							<text v-else-if="userInfo && userInfo.isVip" class="vip-badge vip-text">VIP</text>
							<image lazy-load v-if="(userInfo && userInfo.isAgent === 1 && userInfo.agentIconUrl) && badgeImageSource(userInfo.agentIconUrl)" :src="badgeImageSource(userInfo.agentIconUrl)" @error="onBadgeImageError(userInfo.agentIconUrl)" style="width: 34rpx; height: 34rpx" />
							<image lazy-load v-if="(userInfo && userInfo.hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" :src="badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/wxtag.png')" style="width: 36rpx; height: 20rpx" />
						</view>
						<view class="status" v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount) || hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount) || hasPositiveStatValue(userInfo.shopVisitCount)" style="display: flex; gap: 12rpx; margin-top: 10rpx">
								<view v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount)">上新 {{ statsNumber(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount) }}</view>
								<view v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount)">总数 {{ statsNumber(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount) }}</view>
								<view v-if="hasPositiveStatValue(userInfo.shopVisitCount)">人气 {{ statsNumber(userInfo.shopVisitCount) }}</view>
						</view>
					</view>
					<slot name="header-actions"></slot>
				</view>
			</view>

			<!-- 默认/default2风格：原有布局（minimal 卡片已移至导航条下方，招牌区不渲染用户信息） -->
			<view v-else-if="shopSignboardStyle === 'default' || shopSignboardStyle === 'default2'" class="header-content">
				<view class="user-info">
					<image lazy-load class="avatar" :src="avatarSrc" @error="onAvatarError" mode="aspectFill" />
					<view class="info-content">
						<view style="display: flex; align-items: center; gap: 8rpx">
							<text class="nickname">{{ userInfo.nickname || userInfo.shopName || '店铺' }}</text>
							<image lazy-load v-if="userInfo && userInfo.isVip && !vipUseTextBadge" :src="vipIconSrc" @error="onVipIconError" style="width: 34rpx; height: 34rpx" />
							<text v-else-if="userInfo && userInfo.isVip" class="vip-badge vip-text">VIP</text>
							<image lazy-load v-if="(userInfo && userInfo.isAgent === 1 && userInfo.agentIconUrl) && badgeImageSource(userInfo.agentIconUrl)" :src="badgeImageSource(userInfo.agentIconUrl)" @error="onBadgeImageError(userInfo.agentIconUrl)" style="width: 34rpx; height: 34rpx" />
							<image lazy-load v-if="(userInfo && userInfo.hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" :src="badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/wxtag.png')" style="width: 36rpx; height: 20rpx" />
						</view>
						<view class="status" v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount) || hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount) || hasPositiveStatValue(userInfo.shopVisitCount)" style="display: flex; gap: 12rpx; margin-top: 10rpx">
								<view v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount)">上新 {{ statsNumber(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount) }}</view>
								<view v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount)">总数 {{ statsNumber(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount) }}</view>
								<view v-if="hasPositiveStatValue(userInfo.shopVisitCount)">人气 {{ statsNumber(userInfo.shopVisitCount) }}</view>
						</view>
					</view>
					<slot name="header-actions"></slot>
				</view>
			</view>
		</view>

		<view class="shop-content">
			<!-- 全屏风格：用户信息卡片 -->
			<view v-if="!modulesOnly && shopSignboardStyle === 'fullscreen'" class="fullscreen-user-card">
				<view class="user-info user-info--fullscreen">
					<image lazy-load class="avatar" :src="avatarSrc" @error="onAvatarError" mode="aspectFill" />
					<view class="info-content">
						<view style="display: flex; align-items: center; gap: 8rpx">
							<text class="nickname">{{ userInfo.nickname || userInfo.shopName || '店铺' }}</text>
							<image lazy-load v-if="userInfo && userInfo.isVip && !vipUseTextBadge" :src="vipIconSrc" @error="onVipIconError" style="width: 34rpx; height: 34rpx" />
							<text v-else-if="userInfo && userInfo.isVip" class="vip-badge vip-text">VIP</text>
							<image lazy-load v-if="(userInfo && userInfo.isAgent === 1 && userInfo.agentIconUrl) && badgeImageSource(userInfo.agentIconUrl)" :src="badgeImageSource(userInfo.agentIconUrl)" @error="onBadgeImageError(userInfo.agentIconUrl)" style="width: 34rpx; height: 34rpx" />
							<image lazy-load v-if="(userInfo && userInfo.hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" :src="badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/wxtag.png')" style="width: 36rpx; height: 20rpx" />
						</view>
						<view class="status" v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount) || hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount) || hasPositiveStatValue(userInfo.shopVisitCount)" style="display: flex; gap: 12rpx; margin-top: 10rpx">
								<view v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount)">上新 {{ statsNumber(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount) }}</view>
								<view v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount)">总数 {{ statsNumber(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount) }}</view>
								<view v-if="hasPositiveStatValue(userInfo.shopVisitCount)">人气 {{ statsNumber(userInfo.shopVisitCount) }}</view>
						</view>
					</view>
					<slot name="header-actions"></slot>
				</view>
			</view>

			<!-- 模块区域：从 moduleList 动态渲染 -->
			<!-- default2 无卡片下沉，不命中 float（40rpx 间隙会在招牌底形成偏大空白），仅 classic 上浮配合 -->
			<view :class="['module-region', shopSignboardStyle === 'classic' ? 'module-region--float' : '', shopSignboardStyle === 'minimal' ? 'module-region--minimal' : '']">
			<view style="height: 7rpx;"></view>
			<!-- 极简风格兜底：未配置导航模块时，用户卡片渲染在模块区顶部 -->
			<view v-if="!modulesOnly && shopSignboardStyle === 'minimal' && !minimalHasNavModule" class="header-card header-card--minimal-nav">
				<view class="user-info user-info--classic">
					<image lazy-load class="avatar" :src="avatarSrc" @error="onAvatarError" mode="aspectFill" />
					<view class="info-content">
						<view style="display: flex; align-items: center; gap: 8rpx">
							<text class="nickname">{{ userInfo.nickname || userInfo.shopName || '店铺' }}</text>
							<image lazy-load v-if="userInfo && userInfo.isVip && !vipUseTextBadge" :src="vipIconSrc" @error="onVipIconError" style="width: 34rpx; height: 34rpx" />
							<text v-else-if="userInfo && userInfo.isVip" class="vip-badge vip-text">VIP</text>
							<image lazy-load v-if="(userInfo && userInfo.isAgent === 1 && userInfo.agentIconUrl) && badgeImageSource(userInfo.agentIconUrl)" :src="badgeImageSource(userInfo.agentIconUrl)" @error="onBadgeImageError(userInfo.agentIconUrl)" style="width: 34rpx; height: 34rpx" />
							<image lazy-load v-if="(userInfo && userInfo.hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" :src="badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/wxtag.png')" style="width: 36rpx; height: 20rpx" />
						</view>
						<view class="status" v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount) || hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount) || hasPositiveStatValue(userInfo.shopVisitCount)" style="display: flex; gap: 12rpx; margin-top: 10rpx">
							<view v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount)">上新 {{ statsNumber(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount) }}</view>
							<view v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount)">总数 {{ statsNumber(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount) }}</view>
							<view v-if="hasPositiveStatValue(userInfo.shopVisitCount)">人气 {{ statsNumber(userInfo.shopVisitCount) }}</view>
						</view>
					</view>
					<slot name="header-actions"></slot>
				</view>
			</view>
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
						<text v-if="hasAnnouncementLink(mod)" class="announcement-link-arrow">></text>
					</view>
				</view>

				<!-- 轮播图模块 carousel -->
				<view v-else-if="mod.moduleType === 'carousel' && mod.productItems && mod.productItems.length > 0" class="carousel-wrap">
					<view v-if="mod.moduleTitle" class="carousel-title">{{ mod.moduleTitle }}</view>
					<swiper
						class="carousel-swiper"
						:class="'carousel-swiper--' + (mod.layoutStyle || 'medium')"
						:indicator-dots="mod.productItems && mod.productItems.length > 1"
						:autoplay="true"
						:interval="4000"
						:duration="500"
						:circular="true"
						indicator-color="rgba(255,255,255,0.4)"
						indicator-active-color="#fff"
					>
						<swiper-item v-for="(item, idx) in mod.productItems" :key="idx" @click="handleCarouselItemClick(item)">
							<image lazy-load v-if="getItemImage(item)" class="carousel-item-img" :src="getItemImage(item)" mode="aspectFill" />
							<view v-else class="carousel-item-placeholder"></view>
							<view v-if="isVideoItem(item)" class="decorate-play-btn" @click.stop="tryPlayVideo(item)"></view>
						</swiper-item>
					</swiper>
				</view>

				<!-- 海报模块 poster -->
				<view v-else-if="mod.moduleType === 'poster' && mod.productItems && mod.productItems.length > 0" class="poster-wrap">
					<view v-if="mod.moduleTitle" class="poster-title">{{ mod.moduleTitle }}</view>

					<!-- 单列（轮播 swiper） -->
					<swiper
						v-if="mod.style === 'single'"
						class="poster-swiper"
						:indicator-dots="getPosterDisplayItems(mod).length > 1"
						:autoplay="true"
						:interval="4000"
						:duration="500"
						:circular="true"
						indicator-color="rgba(0,0,0,0.3)"
						indicator-active-color="#fff"
					>
						<swiper-item v-for="(item, idx) in getPosterDisplayItems(mod)" :key="idx" class="poster-item" @click="handlePosterItemClick(item)">
							<image lazy-load v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
							<view v-else class="poster-item-placeholder"></view>
							<view v-if="isVideoItem(item)" class="decorate-play-btn" @click.stop="tryPlayVideo(item)"></view>
						</swiper-item>
					</swiper>

					<!-- 双列 -->
					<view v-else-if="mod.style === 'double'" class="poster-grid poster-grid--double">
						<view v-for="(item, idx) in getPosterDisplayItems(mod)" :key="idx" class="poster-item" @click="handlePosterItemClick(item)">
							<image lazy-load v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
							<view v-else class="poster-item-placeholder"></view>
							<view v-if="isVideoItem(item)" class="decorate-play-btn" @click.stop="tryPlayVideo(item)"></view>
						</view>
					</view>

					<!-- 三列 -->
					<view v-else-if="mod.style === 'multi'" class="poster-grid poster-grid--multi">
						<view v-for="(item, idx) in getPosterDisplayItems(mod)" :key="idx" class="poster-item" @click="handlePosterItemClick(item)">
							<image lazy-load v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
							<view v-else class="poster-item-placeholder"></view>
							<view v-if="isVideoItem(item)" class="decorate-play-btn" @click.stop="tryPlayVideo(item)"></view>
						</view>
					</view>

					<!-- 多图滑动 -->
					<scroll-view v-else-if="mod.style === 'slide'" scroll-x class="poster-slide">
						<view class="poster-slide-inner">
							<view v-for="(item, idx) in mod.productItems" :key="idx" class="poster-slide-item" @click="handlePosterItemClick(item)">
								<image lazy-load v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
								<view v-else class="poster-item-placeholder"></view>
								<view v-if="isVideoItem(item)" class="decorate-play-btn" @click.stop="tryPlayVideo(item)"></view>
							</view>
						</view>
					</scroll-view>

					<!-- 三图组合1 -->
					<view v-else-if="mod.style === 'combo1'" class="poster-combo poster-combo--combo1">
						<view class="poster-combo-left" @click="handlePosterItemClick(mod.productItems[0])">
						<image lazy-load v-if="getItemImage(mod.productItems[0])" class="poster-item-img" :src="getItemImage(mod.productItems[0])" mode="aspectFill" />
						<view v-else class="poster-item-placeholder"></view>
						<view v-if="isVideoItem(mod.productItems[0])" class="decorate-play-btn" @click.stop="tryPlayVideo(mod.productItems[0])"></view>
					</view>
					<view class="poster-combo-right">
						<view v-for="(item, idx) in getPosterComboRightItems(mod)" :key="idx" class="poster-combo-right-item" @click="handlePosterItemClick(item)">
								<image lazy-load v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
								<view v-else class="poster-item-placeholder"></view>
								<view v-if="isVideoItem(item)" class="decorate-play-btn" @click.stop="tryPlayVideo(item)"></view>
							</view>
						</view>
					</view>

					<!-- 三图组合2 -->
					<view v-else-if="mod.style === 'combo2'" class="poster-combo poster-combo--combo2">
						<view class="poster-combo-left">
							<view v-for="(item, idx) in getPosterComboLeftItems(mod)" :key="idx" class="poster-combo-left-item" @click="handlePosterItemClick(item)">
								<image lazy-load v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
								<view v-else class="poster-item-placeholder"></view>
								<view v-if="isVideoItem(item)" class="decorate-play-btn" @click.stop="tryPlayVideo(item)"></view>
							</view>
						</view>
						<view class="poster-combo-right" @click="handlePosterItemClick(mod.productItems[2])">
							<image lazy-load v-if="getItemImage(mod.productItems[2])" class="poster-item-img" :src="getItemImage(mod.productItems[2])" mode="aspectFill" />
							<view v-else class="poster-item-placeholder"></view>
							<view v-if="isVideoItem(mod.productItems[2])" class="decorate-play-btn" @click.stop="tryPlayVideo(mod.productItems[2])"></view>
						</view>
					</view>

					<!-- 三图组合3 -->
					<view v-else-if="mod.style === 'combo3'" class="poster-combo poster-combo--combo3">
						<view class="poster-combo-top" @click="handlePosterItemClick(mod.productItems[0])">
						<image lazy-load v-if="getItemImage(mod.productItems[0])" class="poster-item-img" :src="getItemImage(mod.productItems[0])" mode="aspectFill" />
							<view v-else class="poster-item-placeholder"></view>
							<view v-if="isVideoItem(mod.productItems[0])" class="decorate-play-btn" @click.stop="tryPlayVideo(mod.productItems[0])"></view>
						</view>
						<view class="poster-combo-bottom">
							<view v-for="(item, idx) in getPosterBottomItems(mod)" :key="idx" class="poster-combo-bottom-item" @click="handlePosterItemClick(item)">
								<image lazy-load v-if="getItemImage(item)" class="poster-item-img" :src="getItemImage(item)" mode="aspectFill" />
								<view v-else class="poster-item-placeholder"></view>
								<view v-if="isVideoItem(item)" class="decorate-play-btn" @click.stop="tryPlayVideo(item)"></view>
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
								<image lazy-load
									v-if="getItemImage(item)"
									class="showcase-item-image"
									:src="getItemImage(item)"
									mode="aspectFill"
									width="100%"
									height="100%"
								></image>
								<view v-else class="showcase-item-placeholder"></view>
								<view v-if="isVideoItem(item)" class="decorate-play-btn" @click.stop="tryPlayVideo(item)"></view>
								<!-- 商品卡片右上角分享按钮（样式对齐 Product.vue 商城模式 mall-card-share） -->
								<view v-if="isShowcaseShareable(item)" class="showcase-share-btn" @tap.stop="handleShowcaseQuickShare(item.product)">
									<image class="showcase-share-btn-icon" src="../static/share-02.svg" mode="aspectFit" />
								</view>
							</view>
							<view class="showcase-item-info">
								<text class="showcase-item-name">{{ getShowcaseItemName(item) }}</text>
								<view v-if="getShowcaseItemPrice(item)" class="showcase-item-price-row">
									<text class="showcase-item-price">¥{{ getShowcaseItemPrice(item) }}</text>
									<!-- 有价格商品购买按钮（动作对齐商城模式 onBuy → open-spec buy） -->
									<view v-if="isShowcaseBuyable(item)" class="showcase-buy-btn" @tap.stop="handleShowcaseBuy(item.product)">
										<u-icon name="shopping-cart" color="#333333" size="30"></u-icon>
									</view>
								</view>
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
									<image lazy-load
										v-if="getItemImage(item)"
										class="showcase-item-image"
										:src="getItemImage(item)"
										mode="aspectFill"
										width="100%"
										height="100%"
									></image>
									<view v-else class="showcase-item-placeholder"></view>
									<!-- 商品卡片右上角分享按钮（样式对齐 Product.vue 商城模式 mall-card-share） -->
									<view v-if="isShowcaseShareable(item)" class="showcase-share-btn" @tap.stop="handleShowcaseQuickShare(item.product)">
										<image class="showcase-share-btn-icon" src="../static/share-02.svg" mode="aspectFit" />
									</view>
								</view>
								<view class="showcase-slide-item-info">
									<text class="showcase-item-name">{{ getShowcaseItemName(item) }}</text>
									<text v-if="getShowcaseItemPrice(item)" class="showcase-item-price">¥{{ getShowcaseItemPrice(item) }}</text>
								</view>
							</view>
						</view>
					</scroll-view>
				</view>

				<!-- 视频比例取元数据；按钮复用商品详情样式，原生进度条和全屏控制保留。 -->
				<view v-else-if="mod.moduleType === 'video' && mod.videoUrl" class="video-wrap">
					<view v-if="mod.moduleTitle" class="video-head">
						<text v-if="mod.moduleTitle" class="video-title">{{ mod.moduleTitle }}</text>
					</view>
					<view class="video-player-wrap" :style="decorationVideoStyleMap[modIdx]">
						<video
							:key="mod.videoUrl"
							class="video-player"
							:id="'decoration-video-' + modIdx"
							:src="getVideoDisplayUrl(mod.videoUrl)"
							:poster="getDecorationVideoPoster(mod, modIdx)"
							:muted="isVideoMuted(modIdx)"
							:object-fit="isDecorationVideoFullscreen(mod, modIdx) ? 'contain' : 'cover'"
							:autoplay="false"
							:controls="true"
							:show-center-play-btn="isDecorationVideoFullscreen(mod, modIdx)"
							:show-play-btn="isDecorationVideoFullscreen(mod, modIdx)"
							:show-fullscreen-btn="isDecorationVideoFullscreen(mod, modIdx)"
							:show-mute-btn="true"
							:enable-progress-gesture="false"
							:page-gesture="false"
							:vslide-gesture="false"
							@loadedmetadata="onDecorationVideoLoaded(mod, modIdx, $event)"
							@play="setDecorationVideoPlaying(mod, modIdx, true)"
							@pause="setDecorationVideoPlaying(mod, modIdx, false)"
							@ended="setDecorationVideoPlaying(mod, modIdx, false)"
							@error="setDecorationVideoPlaying(mod, modIdx, false)"
							@fullscreenchange="onDecorationVideoFullscreen(mod, modIdx, $event)"
						>
							<!-- #ifdef MP-WEIXIN -->
							<cover-view v-if="!isDecorationVideoPlaying(mod, modIdx) && !isDecorationVideoFullscreen(mod, modIdx)" class="feedback-video-center" @tap.stop="toggleDecorationVideo(mod, modIdx)"><cover-view class="feedback-video-triangle"></cover-view></cover-view>
							<cover-view v-if="!isDecorationVideoFullscreen(mod, modIdx)" class="feedback-video-controls decoration-video-controls">
								<cover-view class="feedback-video-button" @tap.stop="toggleVideoMute(modIdx)">{{ isVideoMuted(modIdx) ? '有声' : '静音' }}</cover-view>
								<cover-view class="feedback-video-button" @tap.stop="toggleDecorationVideo(mod, modIdx)"><cover-view v-if="isDecorationVideoPlaying(mod, modIdx)" class="feedback-video-pause"><cover-view class="feedback-video-pause-bar"></cover-view><cover-view class="feedback-video-pause-bar"></cover-view></cover-view><cover-view v-else class="feedback-video-play"></cover-view></cover-view>
								<cover-view class="feedback-video-button" @tap.stop="fullscreenDecorationVideo(modIdx)"><cover-view class="feedback-video-fullscreen"><cover-view class="feedback-video-corner feedback-video-corner--tl"></cover-view><cover-view class="feedback-video-corner feedback-video-corner--tr"></cover-view><cover-view class="feedback-video-corner feedback-video-corner--bl"></cover-view><cover-view class="feedback-video-corner feedback-video-corner--br"></cover-view></cover-view></cover-view>
							</cover-view>
							<!-- #endif -->
						</video>
						<!-- #ifndef MP-WEIXIN -->
						<cover-view v-if="!isDecorationVideoPlaying(mod, modIdx) && !isDecorationVideoFullscreen(mod, modIdx)" class="feedback-video-center" @tap.stop="toggleDecorationVideo(mod, modIdx)"><cover-view class="feedback-video-triangle"></cover-view></cover-view>
						<cover-view v-if="!isDecorationVideoFullscreen(mod, modIdx)" class="feedback-video-controls decoration-video-controls">
							<cover-view class="feedback-video-button" @tap.stop="toggleVideoMute(modIdx)">{{ isVideoMuted(modIdx) ? '有声' : '静音' }}</cover-view>
							<cover-view class="feedback-video-button" @tap.stop="toggleDecorationVideo(mod, modIdx)"><cover-view v-if="isDecorationVideoPlaying(mod, modIdx)" class="feedback-video-pause"><cover-view class="feedback-video-pause-bar"></cover-view><cover-view class="feedback-video-pause-bar"></cover-view></cover-view><cover-view v-else class="feedback-video-play"></cover-view></cover-view>
							<cover-view class="feedback-video-button" @tap.stop="fullscreenDecorationVideo(modIdx)"><cover-view class="feedback-video-fullscreen"><cover-view class="feedback-video-corner feedback-video-corner--tl"></cover-view><cover-view class="feedback-video-corner feedback-video-corner--tr"></cover-view><cover-view class="feedback-video-corner feedback-video-corner--bl"></cover-view><cover-view class="feedback-video-corner feedback-video-corner--br"></cover-view></cover-view></cover-view>
						</cover-view>
						<!-- #endif -->
					</view>
				</view>

				<!-- 导航模块 nav -->
				<view v-else-if="mod.moduleType === 'nav' && mod.productItems && mod.productItems.length > 0" class="nav-wrap">
					<view v-if="mod.moduleTitle" class="nav-title">{{ mod.moduleTitle }}</view>
					<view class="nav-grid" :class="'nav-grid--' + (mod.style || 'row4')">
						<view v-for="(item, idx) in mod.productItems" :key="idx" class="nav-item" @click="handleCarouselItemClick(item)">
							<image lazy-load v-if="getItemImage(item)" class="nav-item-icon" :src="getItemImage(item, navIconThumbWidth)" mode="aspectFill" />
							<view v-else class="nav-item-icon-placeholder"></view>
							<text class="nav-item-name">{{ getNavDisplayName(item) }}</text>
						</view>
					</view>
					</view>

					<!-- 极简风格：用户信息卡片（置于导航功能条下方） -->
					<view v-if="!modulesOnly && shopSignboardStyle === 'minimal' && mod.moduleType === 'nav' && mod.productItems && mod.productItems.length > 0" class="header-card header-card--minimal-nav">
						<view class="user-info user-info--classic">
							<image lazy-load class="avatar" :src="avatarSrc" @error="onAvatarError" mode="aspectFill" />
							<view class="info-content">
								<view style="display: flex; align-items: center; gap: 8rpx">
									<text class="nickname">{{ userInfo.nickname || userInfo.shopName || '店铺' }}</text>
									<image lazy-load v-if="userInfo && userInfo.isVip && !vipUseTextBadge" :src="vipIconSrc" @error="onVipIconError" style="width: 34rpx; height: 34rpx" />
									<text v-else-if="userInfo && userInfo.isVip" class="vip-badge vip-text">VIP</text>
									<image lazy-load v-if="(userInfo && userInfo.isAgent === 1 && userInfo.agentIconUrl) && badgeImageSource(userInfo.agentIconUrl)" :src="badgeImageSource(userInfo.agentIconUrl)" @error="onBadgeImageError(userInfo.agentIconUrl)" style="width: 34rpx; height: 34rpx" />
									<image lazy-load v-if="(userInfo && userInfo.hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" :src="badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/wxtag.png')" style="width: 36rpx; height: 20rpx" />
								</view>
								<view class="status" v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount) || hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount) || hasPositiveStatValue(userInfo.shopVisitCount)" style="display: flex; gap: 12rpx; margin-top: 10rpx">
									<view v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount)">上新 {{ statsNumber(userInfo.pushStatus && userInfo.pushStatus.todayDynamicCount) }}</view>
									<view v-if="hasPositiveStatValue(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount)">总数 {{ statsNumber(userInfo.pushStatus && userInfo.pushStatus.totalDynamicCount) }}</view>
									<view v-if="hasPositiveStatValue(userInfo.shopVisitCount)">人气 {{ statsNumber(userInfo.shopVisitCount) }}</view>
								</view>
							</view>
							<slot name="header-actions"></slot>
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
import { normalizeImageUrl, getListThumbUrl, getVideoPosterUrl, DEFAULT_VIDEO_COVER } from '@/utils/imageUrl.js'
import { statusBarHeight, navbarNavbarHeight } from '@/utils/navbar';
import { TIME_OPTIONS } from '../../shop/decorateShop/decorateShopConfig.js';
import { getShareShopLink } from '@/utils/shareShopSession.js';
import pdfCache from '@/utils/pdfCache.js';
import { getCompressedImageUrl } from '@/utils/shareUtil.js';

const DECORATE_PREVIEW_KEY = '__shop_decorate_preview__';

// 缩略图目标宽度（px）：内容图走 /api/files/thumb/{width} 或 CDN 缩放，显著降低下载体积
const DEFAULT_THUMB_WIDTH = 750;
// 导航小图标缩略图宽度（显示尺寸小，取小图更快）
const NAV_ICON_THUMB_WIDTH = 160;
// 全屏轮播 hero 图缩略图宽度
const FULLSCREEN_THUMB_WIDTH = 750;

export default {
  mixins: [badgeImagesMixin],
	name: 'ShopDecorateView',
	components: {},
	props: {
		modulesOnly: {type:Boolean,default:false},
		userId: {
			type: String,
			default: null,
		},
		paddingTop: {
			type: Number,
			default: 10,
		},
		/** 全屏风格招牌高度（px）：由父页量取 .scroll-view-container 实际渲染高度后传入，
		 *  与首屏视口同源——避免写死 100vh 或 windowHeight（两者在安卓/iOS APP 上口径不一致，
		 *  会导致招牌底部露出一条白边）；0 时回退 CSS 的 100vh */
		fullscreenHeaderHeight: {
			type: Number,
			default: 0,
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
		/**
		 * 访客按钮门控（由店铺页传入 ensureLoginForGuest）。
		 * 返回 false 表示本次点击已被登录引导或小程序跳转接管，装饰组件必须停止原跳转。
		 */
		guestLoginGuard: {
			type: Function,
			default: null,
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
			// 极简风格顶部占位：fixed 导航栏总高（状态栏+导航栏），卡片紧贴导航栏下方
			minimalHeaderPadding: statusBarHeight + navbarNavbarHeight,
			headerBgLoaded: false,
			// 加载失败过的头像缩略图地址：按地址记录，避免同一张图反复重试，也不会影响切换店铺后的新头像
			avatarThumbFailed: '',
			// PDF 信息缓存（id -> { name, fileUrl }），避免重复查询
			pdfInfoCache: {},
			// 全屏轮播首图延迟：进店先停留展示首图，首图就绪后再开启自动轮播
			fullscreenAutoplayStarted: false,
			// 全屏轮播当前页索引 + 是否已放开全部 slide 的 src（首帧只解码首/相邻张，限制并发解码抢渲染线程）
			swiperCurrent: 0,
			readyAll: false,
			// 【合并说明 2026-10-22】两侧都是各自新增的 data 字段，语义无关、互不冲突，全部保留：
			//   · vipIconFallback（ours/genter/1.0.0）：需求7 店铺页 VIP 标识的降级开关；
			//   · fullscreenThumbFailed / videoMutedMap（theirs/master）：全屏轮播缩略图失败回退
			//     与视频模块静音状态。
			// 三者分别被 vipUseTextBadge、buildFullscreenImage、isVideoMuted 读取，
			// 删掉任何一个都会让对应模板分支拿到 undefined。
			// 需求7：VIP 图标降级开关。远程套餐图（userInfo.vipIconUrl）加载失败时置 true，
			// vipUseTextBadge 随之返回 true，模板把 VIP 标识切成文字徽章，
			// 保证店铺页 VIP 标识不会因为一张远程图挂了就消失。
			vipIconFallback: false,
			// 加载失败过的全屏轮播缩略图地址：按地址记录，命中后回退原图，避免空图
			fullscreenThumbFailed: [],
			// 视频模块静音状态（modIdx -> boolean）：默认有声，点击切换；按模块索引隔离
			videoMutedMap: {},
			decorationVideoRatios: {},
			decorationVideoStates: {},
		};
	},
	computed: {
		/** 头像地址：优先缩略图，缩略图不可用时自动回退原图 */
		avatarSrc() {
			return this.buildAvatarSrc(this.userInfo);
		},
		/** 需求7：VIP 套餐图标地址。
		 *  仅在后端返回了套餐图标（userInfo.vipIconUrl）时才会被模板使用；
		 *  兜底场景（无图标 / 图标加载失败）一律由 vipUseTextBadge 切到文字徽章，
		 *  所以这里不再回退本地 viptag.png，避免出现图片与文字徽章混用的割裂感。 */
		vipIconSrc() {
			return (this.userInfo && this.userInfo.vipIconUrl) || '';
		},
		/** 需求7：是否用「VIP」文字徽章代替套餐图标图片。
		 *  返回 true 的两种场景：
		 *  1. 后端未配置套餐图标（userInfo.vipIconUrl 为空）；
		 *  2. 远程图标加载失败（onVipIconError 已把 vipIconFallback 置为 true）。
		 *  背景：本地 /static/viptag.png 是 112x96 位图，昵称旁只有 34rpx 高，
		 *  放大发虚、缩小看不清；且部分环境 ownerVipIconUrl 指向的 sys_doc 文件缺失会 404。
		 *  文字徽章为矢量渲染，任何屏幕都清晰，底色取 viptag.png 实测主色 #D59A00。 */
		vipUseTextBadge() {
			if (this.vipIconFallback) return true;
			return !(this.userInfo && this.userInfo.vipIconUrl);
		},
		visibleModuleList() {
			if (!this.moduleList || !Array.isArray(this.moduleList)) return [];
			return this.moduleList.filter((mod) => {
				const pt = mod && mod.privacyType ? mod.privacyType : 'public';
				if (pt === 'private') return !!this.isMine;
				return true;
			});
		},
		// mp-weixin 的 :style 不支持函数调用表达式。预先把每个模块的视频占位样式算成按索引的数组，
		// 模板用 decorationVideoStyleMap[modIdx] 成员表达式查表绑定。依赖 decorationVideoRatios（响应式）会自动重算。
		decorationVideoStyleMap() {
			const list = this.visibleModuleList || [];
			return list.map((mod, index) => this.buildDecorationVideoStyle(mod, index));
		},
		/** 极简风格是否存在可用的导航模块（决定用户卡片渲染在导航条后还是模块区顶部兜底） */
		minimalHasNavModule() {
			return this.visibleModuleList.some((mod) => mod && mod.moduleType === 'nav' && mod.productItems && mod.productItems.length > 0);
		},
		fullscreenImages() {
			if (!this.signBoard || !this.signBoard.productItems || !Array.isArray(this.signBoard.productItems)) {
				return [];
			}
			return this.signBoard.productItems.map((item, index) => {
				const itemType = item.itemType || 'product';
				let image = null;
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
						// 好友头像：相对路径去掉 /uploads/ 前缀（末尾统一由 normalizeImageUrl 拼 uploadUrl）
						const rawAvatar = item.friend.avatarName;
						image = rawAvatar.replace(/\/uploads\//g, '');
					}
				}

				// navName 获取逻辑：item.name 优先，未设置时回退跳转目标名称（与导航模块共用）
				const navName = this.getNavDisplayName(item);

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

				// 时间类型 / PDF 类型：仅取跳转所需 id（名称解析已统一到 getNavDisplayName）
				const timeKey = itemType === 'time' && item.timeKey ? item.timeKey : '';
				const pdfId = itemType === 'pdf' && item.pdfId ? item.pdfId : '';

				return {
					image: this.isVideoUrl(image)
						? getVideoPosterUrl({ ...(item.product || item), fileUrl: image }, uploadUrl)
						: this.toDisplayImageUrl(image),
					navName: navName.length > 0 ? navName : '',
					itemType,
					itemId,
					timeKey,
					pdfId,
					rawItem: item,
					index
				};
			}).filter(item => item.image || this.isVideoItem(item.rawItem));
		},
		shopSignboardStyle() {
			if (this.signBoard && this.signBoard.style) {
				return this.signBoard.style;
			}
			return '';
		},
		headerBackgroundUrl() {
			if (this.signBoard && this.signBoard.bgFilePath) {
				return this.thumbify(normalizeImageUrl(this.signBoard.bgFilePath, uploadUrl), DEFAULT_THUMB_WIDTH);
			}
			return '';
		},
		// 暴露模块级常量给模板（模板无法直接访问 script 顶层 const）
		navIconThumbWidth() {
			return NAV_ICON_THUMB_WIDTH;
		},
	},
	watch: {
		signBoard: {
			handler() {
				// 数据由父组件控制
			},
			immediate: true,
		},
		shopSignboardStyle: {
			handler() {
				this.scheduleFullscreenAutoplay();
			},
			immediate: true,
		},
		/** 图片集真正变化（如切换店铺）时重置并发解码限流，重新以首图为基准限流 */
		fullscreenImages(newVal, oldVal) {
			const same =
				newVal && oldVal &&
				newVal.length === oldVal.length &&
				newVal.every((it, i) => it.image === (oldVal[i] && oldVal[i].image));
			if (same) return;
			this.readyAll = false;
			this.swiperCurrent = 0;
			this.scheduleFullscreenAutoplay();
		},
	},
	mounted() {
		// 首次渲染完成：通知父级开启下方内容区的单独门控
		this.$emit('ready');
	},
	beforeDestroy() {
		if (this._fullscreenAutoplayTimer) {
			clearTimeout(this._fullscreenAutoplayTimer);
			this._fullscreenAutoplayTimer = null;
		}
		this.pauseDecorationVideos();
	},
	methods: {
		/** 视频ID使用可见模块索引；原生上下文必须绑定到实际渲染视频的子组件。 */
		pauseDecorationVideos() {
			if (typeof uni.createVideoContext !== 'function') return;
			(this.visibleModuleList || []).forEach((mod, index) => {
				if (!mod || mod.moduleType !== 'video' || !mod.videoUrl) return;
				try {
					const context = uni.createVideoContext('decoration-video-' + index, this);
					if (context && typeof context.pause === 'function') context.pause();
					this.setDecorationVideoPlaying(mod, index, false);
				} catch (error) {
					// 某个视频已销毁时继续暂停其余视频，避免打断页面退出清理。
					console.warn('[店铺装修] 暂停视频失败', error);
				}
			});
		},
		// 视频模块封面：截帧地址取不到（未知源站/无约定）时兜底默认封面，避免白屏
		getDecorationVideoPoster(mod) {
			if (!mod) return '';
			return getVideoPosterUrl({ fileUrl: mod.videoUrl, coverUrl: mod.videoCoverUrl || mod.coverUrl,
				poster: mod.poster || mod.coverPath }, uploadUrl) || DEFAULT_VIDEO_COVER;
		},
		isCurrentDecorationVideo(mod, index) {
			const current = this.visibleModuleList[index];
			return !!current && current.videoUrl === mod.videoUrl;
		},
		// 仅供 decorationVideoStyleMap 计算属性调用；模板不再直接调用（mp-weixin :style 不支持函数调用）。
		buildDecorationVideoStyle(mod, index) {
			const size = this.decorationVideoRatios[index];
			const ratio = size && size.source === mod.videoUrl ? size.ratio : 9 / 16;
			return `height:0;padding-top:${ratio * 100}%;`;
		},
		onDecorationVideoLoaded(mod, index, event) {
			if (!this.isCurrentDecorationVideo(mod, index)) return;
			const detail = (event && event.detail) || {};
			const width = detail.videoWidth || detail.width;
			const height = detail.videoHeight || detail.height;
			if (Number(width) > 0 && Number(height) > 0 && Number.isFinite(Number(width)) && Number.isFinite(Number(height))) {
				this.$set(this.decorationVideoRatios, index, { source: mod.videoUrl, ratio: Number(height) / Number(width) });
			}
		},
		getDecorationVideoState(mod, index) {
			const state = this.decorationVideoStates[index];
			return state && state.source === mod.videoUrl ? state : {};
		},
		isDecorationVideoPlaying(mod, index) { return !!this.getDecorationVideoState(mod, index).playing; },
		isDecorationVideoFullscreen(mod, index) { return !!this.getDecorationVideoState(mod, index).fullscreen; },
		setDecorationVideoPlaying(mod, index, playing) {
			if (!this.isCurrentDecorationVideo(mod, index)) return;
			this.$set(this.decorationVideoStates, index, { ...this.getDecorationVideoState(mod, index), source: mod.videoUrl, playing });
		},
		toggleDecorationVideo(mod, index) {
			if (!this.isCurrentDecorationVideo(mod, index)) return;
			const context = uni.createVideoContext('decoration-video-' + index, this);
			if (this.isDecorationVideoPlaying(mod, index)) context.pause();
			else context.play();
		},
		fullscreenDecorationVideo(index) {
			uni.createVideoContext('decoration-video-' + index, this).requestFullScreen();
		},
		onDecorationVideoFullscreen(mod, index, event) {
			if (!this.isCurrentDecorationVideo(mod, index)) return;
			this.$set(this.decorationVideoStates, index, { ...this.getDecorationVideoState(mod, index), source: mod.videoUrl, fullscreen: !!(event && event.detail && event.detail.fullScreen) });
		},
		/** 全屏轮播自动播放保底看门狗：正常由首图 @load 提前开启；
		 *  800ms 内首图仍未触发（网络异常/边界）则放行，避免永不轮播 */
		scheduleFullscreenAutoplay() {
			if (this._fullscreenAutoplayTimer) {
				clearTimeout(this._fullscreenAutoplayTimer);
				this._fullscreenAutoplayTimer = null;
			}
			if (this.shopSignboardStyle !== 'fullscreen' || this.fullscreenAutoplayStarted) return;
			if (!Array.isArray(this.fullscreenImages) || this.fullscreenImages.length < 2) return;
			this._fullscreenAutoplayTimer = setTimeout(() => {
				this._fullscreenAutoplayTimer = null;
				if (this.shopSignboardStyle === 'fullscreen' && this.fullscreenImages.length >= 2) {
					this.startFullscreenAutoplay();
				}
			}, 800);
		},
		/** 统一开启自动轮播并放开全部 slide 的 src（首图已就绪或看门狗保底） */
		startFullscreenAutoplay() {
			this.fullscreenAutoplayStarted = true;
			this.readyAll = true;
			if (this._fullscreenAutoplayTimer) {
				clearTimeout(this._fullscreenAutoplayTimer);
				this._fullscreenAutoplayTimer = null;
			}
		},
		/** slide 是否应绑定真实 src：首图/当前相邻张先加载，其余待首图就绪后放开 */
		isSlideReady(i) {
			return this.readyAll || i === 0 || Math.abs(i - this.swiperCurrent) <= 1;
		},
		onFullscreenImageLoad(index) {
			if (index === 0) this.startFullscreenAutoplay();
		},
		onFullscreenImageError(index) {
			// 缩略图加载失败：记录该地址，下次渲染回退原图，避免停在空图
			const slide = this.fullscreenImages[index];
			if (slide && slide.image) {
				const thumb = this.thumbify(slide.image, FULLSCREEN_THUMB_WIDTH);
				if (thumb && thumb !== slide.image && !this.fullscreenThumbFailed.includes(thumb)) {
					this.fullscreenThumbFailed.push(thumb);
				}
			}
			// 首图加载失败也放行，避免永久停在空图不轮播、其余 slide 也被限制不加载
			if (index === 0) this.startFullscreenAutoplay();
		},
		/** 全屏轮播图片显示地址：优先缩略图（/api/files/thumb/{width}），加载失败自动回退原图 */
		getFullscreenSlideSrc(item) {
			const original = (item && item.image) || '';
			if (!original) return '';
			const thumb = this.thumbify(original, FULLSCREEN_THUMB_WIDTH);
			if (!thumb || thumb === original || this.fullscreenThumbFailed.includes(thumb)) return original;
			return thumb;
		},
		/** 统计数值归一：可转为有限数字则返回数字，否则 null（对齐原店铺页 user.vue 逻辑） */
		normalizeShopStatValue(value) {
			const num = Number(value);
			return Number.isFinite(num) ? num : null;
		},
		/** 统计是否已加载到真实数值（number 即视为已加载，含 0） */
		hasPositiveStatValue(value) {
			return typeof value === "number";
		},
		/** 统计数值格式化：null/undefined/空串尚未加载显示 "-" */
		statsNumber(value) {
			if (value === null || value === undefined || value === "") return "-";
			const n = this.normalizeShopStatValue(value);
			return n === null ? "-" : n;
		},
		/** 头像原始地址 */
		rawAvatarUrl(info) {
			return (info && (info.avatarUrl || info.avatar)) || '';
		},
		/**
		 * 组装头像地址：优先走缩略图，真机上可显著减小下载体积、缩短等待时间。
		 * getListThumbUrl 只改写 /api/files/images/ 下的本地图片（COS 走 imageMogr2），
		 * 其它地址原样返回，因此不会引入新的失败面。
		 */
		buildAvatarSrc(info) {
			const raw = this.rawAvatarUrl(info);
			const thumb = getListThumbUrl(raw, uploadUrl, 200) || raw;
			if (thumb === raw || thumb === this.avatarThumbFailed) return raw;
			return thumb;
		},
		/** 缩略图加载失败：记录该地址并回退到原图，绝不出现空白头像 */
		onAvatarError() {
			const thumb = getListThumbUrl(this.rawAvatarUrl(this.userInfo), uploadUrl, 200);
			if (thumb) {
				this.avatarThumbFailed = thumb;
			}
		},
		/** 需求7：VIP 套餐图标加载失败时切换到「VIP」文字徽章。
		 *  背景：ownerVipIconUrl 指向的 sys_doc 记录在部分环境（如本地库缺文件）会 404，
		 *  此前 image 直接空着，用户看不到任何 VIP 标识；现在由 vipUseTextBadge 接管渲染。 */
		onVipIconError() {
			if (this.vipIconFallback) return;
			this.vipIconFallback = true;
			console.warn('[ShopDecorateView] VIP 套餐图标加载失败，降级为 VIP 文字徽章');
		},
		getPosterDisplayItems(mod) {
			if (!mod || !mod.productItems) return [];
			// 单列/双列/三列不限制显示张数，展示全部内容
			return mod.productItems;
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
		/**
		 * 内容图片显示地址：url 为视频时转换为封面缩略图（参照 DynamicList 视频封面推导）
		 * 封面统一由媒体工具处理；未知外链不自行追加存储厂商参数。
		 */
		toDisplayImageUrl(url, snapshotWidth = 750) {
			const raw = normalizeImageUrl(url, uploadUrl);
			if (!raw) return '';
			const cleanUrl = String(raw).split('?')[0].toLowerCase();
			const isVideo = cleanUrl.endsWith('.mp4') || cleanUrl.endsWith('.mov') || cleanUrl.endsWith('.avi') || cleanUrl.endsWith('.m3u8');
			if (!isVideo) return raw;
			return getVideoPosterUrl(raw, uploadUrl);
		},
		thumbify(url, width = DEFAULT_THUMB_WIDTH) {
			if (!url) return '';
			const s = String(url);
			// 视频截帧参数（video/snapshot）不能被图片缩放覆盖；已是缩略图地址不重复处理
			if (s.indexOf('x-oss-process=video/snapshot') >= 0 || /[?&]ci-process=snapshot(?:&|$)/i.test(s)) return url;
			if (s.indexOf('/api/files/thumb/') >= 0) return url;
			// 【2026-10-29 修复｜装修/门头图片空白】本地存储的图片不走缩略图接口：
			// 本地图片由图片服务（isc-imgserver 假 CDN:19999，线上是宝塔静态站点）提供，
			// 它只映射了 /api/files/images/，没有 /api/files/thumb/ 路由，拼出来的缩略图地址必然 404，
			// 表现为先空白再回退原图（视觉上就是闪烁/空白）。这里直接返回原图，
			// 仅云存储（COS/OSS 等外部图床）才继续补压缩参数。
			if (s.indexOf('/api/files/') >= 0) return url;
			return getCompressedImageUrl(s, { width }) || url;
		},
		getItemImage(item, width = DEFAULT_THUMB_WIDTH) {
			const raw = this.getItemRawImage(item);
			if (this.isVideoUrl(raw)) {
				// 截帧地址取不到时兜底默认封面，避免无兜底的展示位（showcase/poster/carousel）显示裂图/空白
				return getVideoPosterUrl({ ...(item && item.product || item || {}), fileUrl: raw }, uploadUrl) || DEFAULT_VIDEO_COVER;
			}
			return this.thumbify(this.toDisplayImageUrl(raw), width);
		},
		/** 内容项原始图片地址（未做视频封面转换） */
		getItemRawImage(item) {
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
			if (item.itemType === 'friend' && item.friend && item.friend.avatarName) {
				// 好友头像：相对路径去掉 /uploads/ 前缀（末尾统一由 normalizeImageUrl 拼 uploadUrl）
				const img = String(item.friend.avatarName).replace(/\/uploads\//g, '');
				return img ? normalizeImageUrl(img, uploadUrl) : '';
			}
			return '';
		},
		/** 是否为视频地址（参照 DynamicList.isVideoUrl） */
		isVideoUrl(url) {
			const raw = normalizeImageUrl(url, uploadUrl);
			if (!raw) return false;
			const cleanUrl = String(raw).split('?')[0].toLowerCase();
			return cleanUrl.endsWith('.mp4') || cleanUrl.endsWith('.mov') || cleanUrl.endsWith('.avi') || cleanUrl.endsWith('.m3u8');
		},
		/** 内容项是否为视频（用于显示播放按钮/点击播放） */
		isVideoItem(item) {
			return this.isVideoUrl(this.getItemRawImage(item));
		},
		/** 视频项点击：通知页面打开播放弹层并返回 true（供各点击处理器拦截原跳转） */
		tryPlayVideo(item) {
			const raw = this.getItemRawImage(item);
			if (!this.isVideoUrl(raw)) return false;
			const media = item && item.product || item || {};
			this.$emit('video-play', { url: raw, poster: getVideoPosterUrl({ ...media, fileUrl: raw }, uploadUrl) });
			return true;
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
		/** 导航/招牌名称解析：优先自定义名称，未设置时回退所选跳转目标的名称
		 * （全屏轮播 fullscreenImages 与导航模块共用同一口径） */
		getNavDisplayName(item) {
			if (!item) return '';
			if (item.name && item.name.length > 0) return item.name;
			const itemType = item.itemType || 'product';
			if (itemType === 'product' && item.product) {
				return item.product.name || item.product.description || '';
			}
			if (itemType === 'tag' && item.tag) {
				return item.tag.categoryName || '';
			}
			if (itemType === 'tagGroup' && item.tagGroup) {
				return item.tagGroup.categoryName || '';
			}
			if (itemType === 'friend' && item.friend) {
				return item.friend.nickname || item.friend.memo || '';
			}
			if (itemType === 'time' && item.timeKey) {
				const opt = TIME_OPTIONS.find((o) => o.key === item.timeKey);
				if (opt) return opt.name;
			}
			if (itemType === 'pdf') {
				if (item.pdf) return item.pdf.name || item.pdf.fileName || '';
				if (item.pdfId) {
					const cached = this.pdfInfoCache[String(item.pdfId)];
					return (cached && cached.name) || 'PDF文档';
				}
			}
			return '';
		},
		/** 统一走访客按钮门控；没有传门控（店主预览/装修页）时直接放行。 */
		ensureGuestButtonAllowed(actionName, pathOverride) {
			if (typeof this.guestLoginGuard !== 'function') return true;
			return this.guestLoginGuard(actionName, { pathOverride }) !== false;
		},
		/** 装饰模块里的商品点击统一入口：先过“商品详情”门控，再跳转。 */
		navigateToProductDetail(productId) {
			if (!productId) return;
			const url = `/subpages/shop/productDetail/productDetail?id=${productId}`;
			if (!this.ensureGuestButtonAllowed('product_detail', url)) return;
			uni.navigateTo({ url });
		},
		handlePosterItemClick(item) {
			if (!item) return;
			if (item.itemType === 'product' && item.productId) {
				this.navigateToProductDetail(item.productId);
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
				this.navigateToProductDetail(item.productId);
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
			// 全量平铺：按列数自然换行，不再截取一组；展示数量上限：单列/双列 20，三列 18
			const limit = mod.columnStyle === 'triple' ? 18 : 20;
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
			return '';
		},
		getShowcaseItemPrice(item) {
			if (item.itemType === 'product' && item.product) {
				const price = item.product.price;
				if (price === null || price === undefined || price === '') return null;
				// 价格为 0（含 "0"/"0.00" 等字符串形式）视为无价格，不展示价格行与购买按钮
				const num = typeof price === 'number' ? price : parseFloat(price);
				if (isNaN(num) || num <= 0) return null;
				return price;
			}
			return null;
		},
		onSwiperChange(e) {
			this.swiperCurrent = e.detail.current;
		},
		/** 橱窗卡片是否显示分享按钮（仅商品项且带商品数据） */
		isShowcaseShareable(item) {
			return !!(item && item.itemType === 'product' && item.product);
		},
		/** 橱窗卡片分享：通知页面打开分享面板（动作对齐 ProductList 列表分享） */
		handleShowcaseQuickShare(product) {
			this.$emit('quick-share', product);
		},
		/** 橱窗卡片是否显示购买按钮（对齐商城模式卡片口径：访客视角 + 有价格展示；弹层数据由页面侧拉最新商品保证可用） */
		isShowcaseBuyable(item) {
			return !this.isMine && !!(item && item.itemType === 'product' && item.product && this.getShowcaseItemPrice(item));
		},
		/** 橱窗卡片购买：通知页面打开规格弹层（动作对齐商城模式 onBuy → open-spec buy） */
		handleShowcaseBuy(product) {
			this.$emit('buy', product);
		},
		handleShowcaseItemClick(item) {
			if (!item) return;

			if (item.itemType === 'product' && item.productId) {
				this.navigateToProductDetail(item.productId);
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
			if (!item) return;

			if (item.itemType === 'product' && item.itemId) {
				this.navigateToProductDetail(item.itemId);
			} else if (item.itemType === 'tag' && item.itemId) {
				const title = item.rawItem && item.rawItem.tag ? item.rawItem.tag.categoryName : '';
				uni.navigateTo({
					url: `/subpages/productList/productList?category2Id=${item.itemId}&title=${title}&userId=${this.userId || ""}`
				});
			} else if (item.itemType === 'tagGroup' && item.itemId) {
				const title = item.rawItem && item.rawItem.tagGroup ? item.rawItem.tagGroup.categoryName : '';
				uni.navigateTo({
					url: `/subpages/productList/productList?category1Id=${item.itemId}&title=${title}&userId=${this.userId || ""}`
				});
			} else if (item.itemType === 'time' && item.timeKey) {
				this.navigateToProductListByTime(item.timeKey);
			} else if (item.itemType === 'friend' && item.itemId) {
				this.navigateToFriendUser(item.itemId);
			} else if (item.itemType === 'pdf' && item.pdfId) {
				this.openPdfById(item.pdfId);
			}
		},
		/** 公告文字链接是否有有效跳转目标（与 handleAnnouncementLinkClick 分支一致：有 itemType 且对应 id 存在） */
		hasAnnouncementLink(mod) {
			const linkItem = mod && mod.linkItem;
			if (!linkItem || !linkItem.itemType) return false;
			switch (linkItem.itemType) {
				case 'product':
					return !!linkItem.productId;
				case 'tag':
					return !!linkItem.tagId;
				case 'tagGroup':
					return !!linkItem.tagGroupId;
				case 'time':
					return !!linkItem.timeKey;
				case 'friend':
					return !!linkItem.friendId;
				case 'pdf':
					return !!linkItem.pdfId;
				default:
					return false;
			}
		},
		handleAnnouncementLinkClick(mod) {
			const linkItem = mod.linkItem;
			if (!linkItem || !linkItem.itemType) return;

			if (linkItem.itemType === 'product' && linkItem.productId) {
				this.navigateToProductDetail(linkItem.productId);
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
			const url = `/subpages/user/dateProducts?title=${encodeURIComponent(title)}&userId=${this.userId || ''}&shopLink=${encodeURIComponent(getShareShopLink() || '')}&date=${encodeURIComponent(startTime)}`;
			// 需求 8：装饰模块的时间入口统一走“时间组”门控；
			// 模式2 的 pathOverride 带上当前店铺与日期，目标小程序可直接打开对应列表。
			if (!this.ensureGuestButtonAllowed('time_group', url)) return;
			uni.navigateTo({ url });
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
		/** 视频模块是否静音（按模块索引隔离，默认有声） */
		isVideoMuted(modIdx) {
			return !!this.videoMutedMap[modIdx];
		},
		/** 切换视频模块静音状态 */
		toggleVideoMute(modIdx) {
			this.$set(this.videoMutedMap, modIdx, !this.videoMutedMap[modIdx]);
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
.shop-decorate-view--modules-only > .shop-content { padding:0; }
/* 换肤配色：本组件渲染在共享 ShopPage.vue 的 .shop-page 根容器内，根节点通过 :style 挂了
   --skin-* 自定义属性（见 ShopPage.vue skinStyleVars）。CSS 变量按 DOM 继承穿透 scoped，
   故各装修表面直接用 var(--skin-*, 原默认值) 消费：无皮肤时回退原样，命中皮肤时随配色联动。 */
.shop-decorate-view {
	width: 100%;
}

/* 店铺招牌 */
.shop-header {
	height: 520rpx;
	background: var(--skin-header-bg, linear-gradient(180deg, #f5f6f8 0%, #e9ebef 60%, #dee0e4 100%));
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
	height: 100vh;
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

/* .fullscreen-indicator-area {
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
} */

.fullscreen-user-card {
	padding: 30rpx 30rpx 6rpx;
	background: var(--skin-card-bg, #fff);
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
	color: var(--skin-text, #1a1a1a);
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

/* 经典风格：浮出卡片（压在招牌图上的半透明毛玻璃浮层，不随皮肤卡片色融入页面底，始终保留白色半透明） */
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
	color: var(--skin-text, #333);
}

.user-info--classic .nickname {
	font-size: 32rpx;
	color: var(--skin-text, #1a1a1a);
}

.user-info--classic .status {
	font-size: 24rpx;
	color: #999;
}

.status-divider {
	color: #ddd;
	margin: 0 4rpx;
}

/* 需求7：VIP 文字徽章（套餐图标缺失或加载失败时的兜底样式）。
   底色取自本地 /static/viptag.png 实测主色 #D59A00（PNG 像素统计 9617/10752 占比最高），
   上下 padding 与 line-height 合计 34rpx，与相邻代理图标、微信支付图标同高，避免昵称行被撑高。 */
.vip-badge {
	background: #D59A00;
	padding: 3rpx 8rpx;
	border-radius: 6rpx;
	line-height: 28rpx;
	flex-shrink: 0;
}

.vip-text {
	font-size: 20rpx;
	color: #fff;
	font-weight: 600;
}

/* 极简风格 */
/* 极简风格：顶部占位区底色与皮肤卡片色一致（无皮肤回退白色），保证状态栏-导航栏-卡片视觉连续 */
.shop-header--minimal {
	background: var(--skin-card-bg, #ffffff);
	height: auto;
}

/* 极简风格：浮出卡片 */
.header-card--minimal {
	margin: 0 24rpx;
	background: var(--skin-card-bg, #f9fafb);
	border-radius: 0 0 16rpx 16rpx;
	padding: 24rpx 28rpx;
	box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.06);
}

/* 极简风格：导航功能条下方的用户卡片（四角圆角，紧贴上方元素） */
.header-card--minimal-nav {
	margin: 0;
	background: var(--skin-card-bg, #f9fafb);
	border-radius: 16rpx;
	padding: 24rpx 28rpx;
	box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.06);
}

/* default2风格 */
.shop-header--default2 {
	height: 360rpx;
	background: var(--skin-header-bg, linear-gradient(180deg, #f5f6f8 0%, #e9ebef 60%, #dee0e4 100%));
}

/* 店铺内容 */
.shop-content {
	padding: 0 20rpx;
	background-color: var(--skin-page-bg, transparent);
}

/* 签名/公告 */
.signature-box {
	background-color: var(--skin-announcement-bg, #faf5e8);
	color: var(--skin-announcement-text, #FF9400);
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
	margin-top: 0;
}

/* 公告模块 - 从 moduleList 加载 */
.announcement-wrap {
	background-color: var(--skin-announcement-bg, #fff5e6);
	border-radius: 16rpx;
	overflow: hidden;
}

/* 单行走马灯 */
.announcement-marquee {
	display: flex;
	align-items: center;
	padding: 14rpx 20rpx;
	gap: 12rpx;
	background-color: var(--skin-announcement-bg, #fff5e6);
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
	color: var(--skin-announcement-text, #ff9400);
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
	background-color: var(--skin-announcement-bg, #fff5e6);
	padding: 16rpx 20rpx;
}

.announcement-multi-text {
	font-size: 26rpx;
	color: var(--skin-announcement-text, #ff9400);
	line-height: 1.5;
	word-break: break-word;
	white-space: pre-wrap;
}

/* 文字链接模式（公告模块的一种，皮肤下与其余公告形态统一用公告底色，不随卡片色融入页面底） */
.announcement-link {
	background-color: var(--skin-announcement-bg, #ffffff);
	border-radius: 16rpx;
	padding: 20rpx 24rpx;
	display: flex;
	align-items: center;
	gap: 8rpx;
}

.announcement-link-text {
	font-size: 28rpx;
	color: var(--skin-primary, #7EC8E3);
	line-height: 1.5;
	white-space: nowrap;
	overflow: hidden;
	text-overflow: ellipsis;
	flex: 1;
	min-width: 0;
}

.announcement-link-arrow {
	font-size: 28rpx;
	color: var(--skin-primary, #7EC8E3);
	line-height: 1.5;
	flex-shrink: 0;
}

/* 商品橱窗模块 */
.showcase-wrap {
	background: var(--skin-card-bg, #fff);
	border-radius: 16rpx;
	padding: 20rpx;
}

.showcase-title {
	font-size: 32rpx;
	font-weight: 600;
	color: var(--skin-module-title, #333);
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

/* ===== 内容视频：播放按钮 + 播放弹层（参照 DynamicList thumb-video/play-btn） ===== */
.carousel-swiper swiper-item,
.poster-item,
.poster-slide-item,
.poster-combo-left,
.poster-combo-left-item,
.poster-combo-right,
.poster-combo-right-item,
.poster-combo-top,
.poster-combo-bottom-item {
	position: relative;
}
.decorate-play-btn {
	position: absolute;
	top: 50%;
	left: 50%;
	transform: translate(-50%, -50%);
	width: 64rpx;
	height: 64rpx;
	border-radius: 50%;
	background: rgba(0, 0, 0, 0.45);
	display: flex;
	align-items: center;
	justify-content: center;
	z-index: 3;
}

/* 三角形 */
.decorate-play-btn::after {
	content: '';
	width: 0;
	height: 0;
	border-style: solid;
	border-width: 16rpx 0 16rpx 26rpx;
	border-color: transparent transparent transparent #ffffff;
	margin-left: 6rpx;
}

/* 橱窗商品卡片右上角分享按钮（样式对齐 Product.vue 商城模式 mall-card-share） */
.showcase-share-btn {
	position: absolute;
	top: 12rpx;
	right: 12rpx;
	z-index: 12;
	width: 48rpx;
	height: 48rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	border-radius: 999rpx;
	background: rgba(0, 0, 0, 0.28);
	border: 1rpx solid rgba(255, 255, 255, 0.24);
	box-shadow: 0 6rpx 16rpx rgba(0, 0, 0, 0.16);
}
.showcase-share-btn-icon {
	width: 26rpx;
	height: 26rpx;
	display: block;
	filter: brightness(0) invert(1);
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

/* 单列图片与双列/三列一致：正方形容器 + 绝对铺满 + aspectFill 裁切，
   避免横向图/视频封面在 widthFix 下下方漏出空白（回落到基础样式，不再单列覆盖） */

.showcase-grid--single .showcase-item-info {
	flex: 1;
	padding: 0;
}

.showcase-item-name {
	width: 100%;
	font-size: 26rpx;
	color: var(--skin-text, #333);
	line-height: 1.4;
	word-break: break-all;
	overflow: hidden;
	text-overflow: ellipsis;
	display: -webkit-box;
	-webkit-line-clamp: 2;
	-webkit-box-orient: vertical;
	margin-bottom: 8rpx;
}

/* 价格行：价格 + 购买按钮右对齐 */
.showcase-item-price-row {
	display: flex;
	align-items: center;
	justify-content: space-between;
}

/* 购买按钮：深色购物车图标，无背景 */
.showcase-buy-btn {
	display: flex;
	align-items: center;
	justify-content: center;
	padding-left: 12rpx;
}

.showcase-item-price {
	font-size: 28rpx;
	color: var(--skin-primary, #ff4d4f);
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
	background: var(--skin-card-bg, #fff);
	border-radius: 16rpx;
	padding: 20rpx;
}

.poster-title {
	font-size: 32rpx;
	font-weight: 600;
	color: var(--skin-module-title, #333);
	margin-bottom: 20rpx;
	padding-left: 8rpx;
}

.poster-grid {
	display: flex;
	flex-wrap: wrap;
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

/* 单列（轮播 swiper） */
.poster-swiper {
	width: 100%;
	height: 900rpx;
	border-radius: 12rpx;
	overflow: hidden;
}

.poster-swiper .poster-item {
	width: 100%;
	height: 100%;
}

.poster-swiper .poster-item-img,
.poster-swiper .poster-item-placeholder {
	width: 100%;
	height: 100%;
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
	background: var(--skin-card-bg, #fff);
	border-radius: 16rpx;
	padding: 20rpx;
}

.carousel-title {
	font-size: 32rpx;
	font-weight: 600;
	color: var(--skin-module-title, #333);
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
	background: var(--skin-card-bg, #fff);
	border-radius: 16rpx;
	padding: 20rpx;
}

.video-head {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 16rpx;
	margin-bottom: 20rpx;
	padding-left: 8rpx;
}

.video-title {
	flex: 1;
	min-width: 0;
	font-size: 32rpx;
	font-weight: 600;
	color: var(--skin-module-title, #333);
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}

/* 视频播放器容器：背景用皮肤卡片色（无皮肤回退白色） */
.video-player-wrap {
	position: relative;
	width: 100%;
	height: 0;
	padding-top: 56.25%;
	border-radius: 12rpx;
	overflow: hidden;
	background: var(--skin-card-bg, #fff);
}

.video-player {
	position: absolute;
	left: 0;
	top: 0;
	width: 100%;
	height: 100%;
}

.nav-wrap {
	background: var(--skin-card-bg, #fff);
	border-radius: 16rpx;
	padding: 20rpx;
}

.nav-title {
	font-size: 32rpx;
	font-weight: 600;
	color: var(--skin-module-title, #333);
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
	width: 108rpx;
	height: 108rpx;
	border-radius: 20rpx;
	background: var(--skin-card-bg, #f5f5f5);
}

.nav-item-icon-placeholder {
	width: 108rpx;
	height: 108rpx;
	border-radius: 20rpx;
	background: #f0f0f0;
}

.nav-item-name {
	font-size: 22rpx;
	color: var(--skin-nav-label, #333);
	margin-top: 8rpx;
	text-align: center;
	line-height: 1.3;
	display: -webkit-box;
	-webkit-box-orient: vertical;
	-webkit-line-clamp: 2;
	line-clamp: 2;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: normal;
	word-break: break-all;
	max-width: 120rpx;
}
</style>

<style scoped src="../../shop/components/feedbackVideoControls.css"></style>
