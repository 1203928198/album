<template>
	<view class="product-detail-root" :class="{ 'product-detail-root--feed': isProductDetailStyle2 }">
	<view v-if="!productDetailReady && !privateAccessDenied && !productLoadError" class="product-detail-boot">
		<view class="top-icons" :style="{
			height: capsuleHeight + 'px',
			top: statusBarHeight + navbarPaddingY + 'px',
			right: capsuleWidth + navbarPaddingX * 2 + 'px',
		}">
			<view class="left">
				<view class="icon" @click="onBackClick" :style="{
					width: capsuleHeight + 'px',
					height: capsuleHeight + 'px',
				}">
					<image src="https://qaw.wwyxc.xyz/api/files/images/public/arrow-left.png" mode="aspectFit"></image>
				</view>
				<view class="icon detail-style-toggle" role="button"
					:aria-label="isProductDetailStyle2 ? '切换到经典风格' : '切换到动态风格'"
					hover-class="detail-style-toggle--pressed" @tap.stop="toggleProductDetailStyle(isOwnProduct)" :style="{
					width: capsuleHeight + 'px',
					height: capsuleHeight + 'px',
				}">
					<u-icon :name="isProductDetailStyle2 ? 'photo' : 'list-dot'" size="32"
						:color="isProductDetailStyle2 ? '#3576f5' : '#ffffff'"></u-icon>
				</view>
			</view>
		</view>
		<view class="product-detail-boot__body">
			<u-loading mode="circle" size="36" color="#3475f5"></u-loading>
			<text class="product-detail-boot__text">加载中...</text>
		</view>
	</view>
	<view v-else-if="productLoadError && !privateAccessDenied" class="private-product-blocked">
		<view class="private-product-blocked__title">商品不存在或已下架</view>
		<view class="private-product-blocked__desc">请返回店铺后重新打开</view>
		<view class="private-product-blocked__back" @tap="onBackClick">返回</view>
	</view>
	<!-- 导航独立于商品滚动区域，避免下滑后返回按钮跟随内容移到时间栏。 -->
			<view v-if="productDetailReady" class="top-icons" :style="{
        height: capsuleHeight + 'px',
        top: statusBarHeight + navbarPaddingY + 'px',
        right: capsuleWidth + navbarPaddingX * 2 + 'px',
      }">
					<view class="left">
						<view class="icon" :class="{ 'icon--video-placeholder': useInlineVideoBack }" @click="onBackClick" :style="{
			            width: capsuleHeight + 'px',
			            height: capsuleHeight + 'px',
			          }">
							<image src="https://qaw.wwyxc.xyz/api/files/images/public/arrow-left.png" mode="aspectFit"></image>
						</view>
						<view class="icon detail-style-toggle" role="button"
							:aria-label="isProductDetailStyle2 ? '切换到经典风格' : '切换到动态风格'"
							hover-class="detail-style-toggle--pressed" @tap.stop="toggleProductDetailStyle(isOwnProduct)" :style="{
			            width: capsuleHeight + 'px',
			            height: capsuleHeight + 'px',
			          }">
							<u-icon :name="isProductDetailStyle2 ? 'photo' : 'list-dot'" size="32"
								:color="isProductDetailStyle2 ? '#3576f5' : '#ffffff'"></u-icon>
						</view>
					</view>
				<view v-if="isProductDetailStyle2" class="feed-nav-title">动态详情</view>
				<view class="right">
					<view class="similar-search-entry" @tap.stop="searchSimilarProduct">{{isSearchingSimilar ? '搜索中' : '搜同款'}}</view>
					<view class="icon" :style="{
		            width: capsuleHeight + 'px',
		            height: capsuleHeight + 'px',
		          }" @click="viewCart">
						<image v-if="!isProductDetailStyle2" src="https://qaw.wwyxc.xyz/api/files/images/public/cart-white.png" mode="aspectFit"></image>
						<u-icon v-else name="shopping-cart" size="34" color="#212028"></u-icon>
					</view>
			</view>
		</view>

	<!-- 商品详情数据（含 goodDetailStyle）返回前不渲染商品主体，返回后一次性渲染最终风格，避免 style1→style2 闪烁 -->
	<scroll-view v-if="productDetailReady" scroll-y class="product-detail-page" :style="{ height: '100vh' }"
		:refresher-enabled="_refresherEnabled"
		<!-- #ifdef APP-PLUS -->
		:refresher-default-style="_appRefreshStyle"
		<!-- #endif -->
		:refresher-triggered="refreshTriggered"
		@refresherrefresh="onScrollViewRefresh"
		@scroll="onProductDetailScroll">
	<!-- #ifdef APP-PLUS -->
	<view v-if="refreshTriggered" class="app-refresh-indicator">
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
	</view>
	<!-- #endif -->

			<view v-if="!isProductDetailStyle2" class="page-content">
			<!-- 商品图片轮播 -->
			<view class="swiper-container">
				<swiper :key="swiperRenderKey" class="product-swiper" :current="currentIndex" @change="onSwiperChange">

					<swiper-item v-for="(media, idx) in productMediaList" :key="idx">
						<view v-if="media.fileType === 'video'" class="video-wrapper">
							<!-- #ifdef APP-PLUS -->
							<!-- App 原生 video 不嵌入 scroll-view/swiper；复用页级播放器，避免上拉时原生层悬浮、挡住内容。 -->
							<view class="app-swiper-video-cover" :data-index="idx"
								@click.stop="activateAppSwiperVideo">
								<image v-if="getVideoPosterUrl(media)" :src="getVideoPosterUrl(media)"
									mode="aspectFill" class="app-swiper-video-poster"></image>
								<view class="swiper-video-center-play feedback-video-center">
									<view class="swiper-video-center-triangle feedback-video-triangle"></view>
								</view>
                                <view class="feedback-video-controls">
                                  <view class="feedback-video-button" @tap.stop="toggleProductVideoMute">{{ isProductVideoMuted ? '有声' : '静音' }}</view>
                                  <view class="feedback-video-button" :data-index="idx" @tap.stop="activateAppSwiperVideo"><view class="feedback-video-play"></view></view>
                                  <view class="feedback-video-button" :data-index="idx" @tap.stop="activateAppSwiperVideo"><view class="feedback-video-fullscreen"><view class="feedback-video-corner feedback-video-corner--tl"></view><view class="feedback-video-corner feedback-video-corner--tr"></view><view class="feedback-video-corner feedback-video-corner--bl"></view><view class="feedback-video-corner feedback-video-corner--br"></view></view></view>
                                </view>
							</view>
							<!-- #endif -->
<!-- #ifndef APP-PLUS -->
<video v-if="shouldMountSwiperVideo(idx)" :key="'swiper-video-' + idx + '-' + getSwiperVideoState(idx).session + '-' + getSwiperVideoLoading(idx).attempt" :id="`video-swiper-${idx}`"
 :src="getImageUrl(media.fileUrl)" :poster="getVideoPosterUrl(media)" :controls="false" :autoplay="getSwiperVideoWantsPlaying(idx)" :initial-time="getSwiperVideoInitialTime(idx)" :muted="isProductVideoMuted" object-fit="cover"
 :show-fullscreen-btn="false" :show-center-play-btn="false" :show-play-btn="false" :enable-progress-gesture="false" :page-gesture="false" :vslide-gesture="false" class="swiper-native-video"
 :data-index="idx" :data-session="getSwiperVideoState(idx).session" :data-attempt="getSwiperVideoLoading(idx).attempt"
 @timeupdate="onSwiperVideoTimeUpdate" @loadedmetadata="onSwiperVideoLoaded" @play="onSwiperVideoPlay" @pause="onSwiperVideoPause"
 @waiting="onSwiperVideoWaiting" @error="onSwiperVideoError" @ended="onSwiperVideoEnded">
<!-- #ifdef MP-WEIXIN -->
<cover-view v-if="shouldShowSwiperVideoCover(idx)" class="video-first-frame-cover" :data-index="idx" @tap.stop="onSwiperVideoToggleTap">
 <cover-image v-if="getVideoPosterUrl(media)" class="video-first-frame-poster" :style="getVideoPosterStyle(media)" :src="getVideoPosterUrl(media)" :data-url="media.fileUrl" @error="onVideoPosterError"></cover-image>
 <cover-view v-else class="video-load-label">{{ getVideoLoadingText(getSwiperVideoLoading(idx), getSwiperVideoState(idx).playing) }}</cover-view>
</cover-view>
<cover-view class="swiper-video-tap-layer" :data-index="idx" @tap.stop="onSwiperVideoToggleTap"></cover-view>
<cover-view v-if="!getSwiperVideoState(idx).playing" class="swiper-video-center-play feedback-video-center" :data-index="idx" role="button" aria-label="播放视频" @tap.stop="onSwiperVideoToggleTap"><cover-view class="swiper-video-center-triangle feedback-video-triangle"></cover-view></cover-view>
<cover-view v-if="useInlineVideoBack" class="swiper-video-close" :style="productVideoBackButtonStyle" role="button" aria-label="返回" @tap.stop="onBackClick"><cover-image class="swiper-video-close__icon" src="https://qaw.wwyxc.xyz/api/files/images/public/arrow-left.png"></cover-image></cover-view>
<cover-view class="swiper-video-controls swiper-video-controls--cover feedback-video-controls">
 <cover-view class="swiper-video-mute feedback-video-button" role="button" :aria-label="isProductVideoMuted ? '开启声音' : '静音'" @tap.stop="toggleProductVideoMute">{{ isProductVideoMuted ? '有声' : '静音' }}</cover-view>
 <cover-view class="swiper-video-play-btn feedback-video-button" :data-index="idx" role="button" :aria-label="getSwiperVideoState(idx).playing ? '暂停视频' : '播放视频'" @tap.stop="onSwiperVideoToggleTap"><cover-view v-if="getSwiperVideoState(idx).playing" class="swiper-video-pause-icon feedback-video-pause"><cover-view class="swiper-video-pause-bar feedback-video-pause-bar"></cover-view><cover-view class="swiper-video-pause-bar feedback-video-pause-bar"></cover-view></cover-view><cover-view v-else class="swiper-video-play-icon feedback-video-play"></cover-view></cover-view>
 <cover-view class="custom-video-fullscreen-btn feedback-video-button" :data-index="idx" role="button" aria-label="放大视频" @tap.stop="onSwiperVideoFullscreenTap"><cover-view class="custom-video-fullscreen-icon feedback-video-fullscreen"><cover-view class="custom-video-fullscreen-corner custom-video-fullscreen-corner--tl feedback-video-corner feedback-video-corner--tl"></cover-view><cover-view class="custom-video-fullscreen-corner custom-video-fullscreen-corner--tr feedback-video-corner feedback-video-corner--tr"></cover-view><cover-view class="custom-video-fullscreen-corner custom-video-fullscreen-corner--bl feedback-video-corner feedback-video-corner--bl"></cover-view><cover-view class="custom-video-fullscreen-corner custom-video-fullscreen-corner--br feedback-video-corner feedback-video-corner--br"></cover-view></cover-view></cover-view>
</cover-view>
<cover-view v-if="shouldShowVideoNotice(getSwiperVideoLoading(idx))" class="video-load-notice" :data-index="idx" @tap.stop="onSwiperVideoCoverTap">{{ getVideoLoadingText(getSwiperVideoLoading(idx), true) }}</cover-view>
<!-- #endif -->
</video>
<!-- #ifndef MP-WEIXIN -->
<view v-if="shouldShowSwiperVideoCover(idx)" class="video-first-frame-cover" :data-index="idx" @tap.stop="onSwiperVideoToggleTap"><image v-if="getVideoPosterUrl(media)" class="video-first-frame-poster" :style="getVideoPosterStyle(media)" mode="aspectFill" :src="getVideoPosterUrl(media)" :data-url="media.fileUrl" @error="onVideoPosterError"></image><view v-else class="video-load-label">{{ getVideoLoadingText(getSwiperVideoLoading(idx), getSwiperVideoState(idx).playing) }}</view></view>
<view class="swiper-video-tap-layer" :data-index="idx" @tap.stop="onSwiperVideoToggleTap"></view>
<view v-if="!getSwiperVideoState(idx).playing" class="swiper-video-center-play feedback-video-center" :data-index="idx" @tap.stop="onSwiperVideoToggleTap"><view class="swiper-video-center-triangle feedback-video-triangle"></view></view>
<view class="swiper-video-controls feedback-video-controls feedback-video-controls--timeline"><view class="swiper-video-mute feedback-video-button" role="button" @tap.stop="toggleProductVideoMute">{{ isProductVideoMuted ? '有声' : '静音' }}</view><view class="swiper-video-play-btn feedback-video-button" :data-index="idx" @tap.stop="onSwiperVideoToggleTap"><view v-if="getSwiperVideoState(idx).playing" class="feedback-video-pause"><view class="feedback-video-pause-bar"></view><view class="feedback-video-pause-bar"></view></view><view v-else class="feedback-video-play"></view></view><slider class="swiper-video-slider" :value="getSwiperVideoProgress(idx)" min="0" max="100" block-size="12" activeColor="#fff" :data-index="idx" @change="onSwiperVideoSliderChange"/><view class="custom-video-fullscreen-btn feedback-video-button" :data-index="idx" role="button" aria-label="放大视频" @tap.stop="onSwiperVideoFullscreenTap"><view class="custom-video-fullscreen-icon feedback-video-fullscreen"><view class="custom-video-fullscreen-corner custom-video-fullscreen-corner--tl feedback-video-corner feedback-video-corner--tl"></view><view class="custom-video-fullscreen-corner custom-video-fullscreen-corner--tr feedback-video-corner feedback-video-corner--tr"></view><view class="custom-video-fullscreen-corner custom-video-fullscreen-corner--bl feedback-video-corner feedback-video-corner--bl"></view><view class="custom-video-fullscreen-corner custom-video-fullscreen-corner--br feedback-video-corner feedback-video-corner--br"></view></view></view></view>
<view v-if="shouldShowVideoNotice(getSwiperVideoLoading(idx))" class="video-load-notice" :data-index="idx" @tap.stop="onSwiperVideoCoverTap">{{ getVideoLoadingText(getSwiperVideoLoading(idx), true) }}</view>
<!-- #endif -->
<!-- #endif -->
						</view>
						<view v-else>
							<!-- <view v-if="isVideoUrl(img)" class="product-video-cover" @click.stop="previewMediaItem(img, idx)">
                            <image :src="getVideoPosterByIndex(idx)" class="product-video-poster" mode="aspectFill"></image>
                            <view class="product-video-play">
                                <text class="product-video-play-icon">▶</text>
                            </view>
                        </view> -->
							<image :src="getDetailThumbUrl(media.fileUrl)" class="product-img" :style="swiperMainStyle" mode="aspectFill"
								@tap="previewSwiperImage(idx)" />
						</view>
					</swiper-item>
				</swiper>
				<!-- 底部缩略图轮播 -->
				<view class="swiper-thumb-bar">
					<scroll-view class="thumb-scroll-view" :scroll-x="true" :scroll-y="false" :scroll-left="scrollLeft"
						:show-scrollbar="false" :enhanced="true" :bounces="true" :enable-flex="true">
						<view class="thumb-list">
							<view v-for="(img, idx) in productMediaList" :key="idx" class="thumb-img"
								:class="{ active: idx === currentIndexWatch }" @click="onThumbClick(idx)">
								<image v-if="img.fileType!=='video'" :src="getSmallThumbUrl(img.fileUrl)" mode="aspectFill"
									class="thumb-media"></image>
								<view v-else class="thumb-video">
									<image v-if="getVideoPosterUrl(img)" :src="getVideoPosterUrl(img)" mode="aspectFill" class="thumb-media">
									</image>
									<!-- <text class="thumb-video-icon">▶</text> -->
									<view class="play-btn"></view>
								</view>
							</view>
			</view>

		</scroll-view>
					<view class="thumb-meta">
						<view class="thumb-count">{{ currentIndexWatch + 1 }}/{{ productMediaList.length }}</view>
						<!-- 时间轴定位入口：点击打开时间轴定位弹窗 -->
						<view v-if="canOpenProductTimeline()" class="thumb-detail-entry" role="button"
							aria-label="查看商品时间线" hover-class="thumb-detail-entry--pressed"
							@tap.stop="openProductTimeline">
							<text>看详情</text>
						</view>
					</view>
				</view>
			</view>

			<MarketingFlashRibbon :flash="marketingDetailFlash" :price="marketingFlashContext.prices[String(goodsData.id)]" :original="displayPriceText || null"/>

			<view style="background-color: #fff; padding: 0 30rpx 40rpx">
				<!-- 价格 -->
				<view class="price-section"
					v-if="!marketingHasFlashPrice && displayPriceText&&!(displayPriceText === '0.00' || displayPriceText === '0')">
					<view class="price">￥
						<text>{{ displayPriceText || '0.00' }}</text>
					</view>
					<!-- <view class="sold">已售{{ goodsData.sales || 0 }}</view> -->
				</view>
				<MarketingProductOffers :product="goodsData" :show-flash="false" :show-seckill-label="false" @loaded="marketingFlashContext=$event"/>
				<!-- 促销 -->
				<!-- <view class="sales-section">
                   <view class="promo">限时特惠立减151</view>
                 </view> -->
				<!-- 商品标题 -->
				<view class="title-section" @longpress="copyDescription">
					<view class="title-content" v-text="goodsData.name || goodsData.description"></view>
				</view>
				<view v-if="canOpenProductTimeline()" class="product-publish-meta">
					<image class="product-publish-meta__avatar" :src="shopAvatar || defaultAvatarUrl" mode="aspectFill"></image>
					<view class="product-publish-meta__content">
						<text class="product-publish-meta__name" @tap.stop="goToUser">{{ shopNickname }}</text>
						<text class="product-publish-meta__time">{{ formatProductPublishTime(goodsData) }}</text>
					</view>
					<!-- 时间轴定位入口：与 DynamicList 的 .timeline-trigger 统一样式与按压反馈 -->
					<view class="timeline-trigger" role="button" aria-label="查看商品时间线"
						hover-class="timeline-trigger--pressed" @tap.stop="openProductTimeline">
						<u-icon name="map" size="30" color="#7d8491" style="pointer-events: none;"></u-icon>
					</view>
				</view>

				<!-- 额外价格显示区域 -->
				<view class="extra-price-container">
					<view class="eye-icon-wrapper" @click="showExtraPrices = !showExtraPrices">
						<u-icon :name="showExtraPrices ? 'eye' : 'eye-off'" size="34" color="#999"></u-icon>
					</view>
					<view class="extra-prices-inline" v-if="showExtraPrices">
						<view class="price-item" v-if="hasPrice(getVisibleExtraPriceValue('price2'))">
							<text class="label">批发:</text>
							<text class="value">￥{{ getVisibleExtraPriceValue('price2') }}</text>
						</view>
						<view class="price-item" v-if="hasPrice(getVisibleExtraPriceValue('price3'))">
							<text class="label">打包:</text>
							<text class="value">￥{{ getVisibleExtraPriceValue('price3') }}</text>
						</view>
						<view class="price-item" v-if="hasPrice(getVisibleExtraPriceValue('price4'))">
							<text class="label">代发:</text>
							<text class="value">￥{{ getVisibleExtraPriceValue('price4') }}</text>
						</view>
						<view class="no-price-tip"
							v-if="!hasPrice(getVisibleExtraPriceValue('price2')) && !hasPrice(getVisibleExtraPriceValue('price3')) && !hasPrice(getVisibleExtraPriceValue('price4'))">
							暂无
						</view>
					</view>
				</view>

				<!-- <view class="tag">七天无理由退货</view> -->

				<!-- 发货地址选择区域 - 运费读取关联运费模板 -->
				<view class="address-select-block" @tap="handleCurrentAddressEdit">
					<view class="address-header">
						<image class="icon" src="https://qaw.wwyxc.xyz/api/files/images/public/secure.png"></image>
						<text class="label">{{ shippingFeeText || '运费以结算页为准' }}</text>
					</view>
					<view class="address-content">
						<text class="address-text" v-if="userAddress">
							{{
                                userAddress.region ? userAddress.region.filter(r => r && r !== '直辖市').join(' ') : ''
                            }} {{ userAddress.address || '' }}
						</text>
						<text class="address-text placeholder" v-else>点击选择收货地址</text>
						<image src="https://qaw.wwyxc.xyz/api/files/images/public/edit.png" class="edit-icon"></image>
					</view>
					<text v-if="notDeliveryTip" class="not-delivery-tip">{{ notDeliveryTip }}</text>
				</view>

				<!-- 商品规格 -->
				<view class="info-section" style="margin-top: 30rpx">
					<image class="icon" src="https://qaw.wwyxc.xyz/api/files/images/public/product.png"></image>
					<view class="label">商品规格：</view>
				</view>

				<!-- 动态渲染颜色规格 -->
				<view class="spec-row" v-if="specData.colorOptions && specData.colorOptions.length > 0">
					<view class="spec-type">颜色</view>
					<view class="spec-options">
						<text v-for="color in specData.colorOptions" :key="color" class="spec-tag"
							:class="{ selected: color === specData.selectedColor }"
							@click="selectColor(color)">{{ color }}</text>
					</view>
				</view>

				<!-- 动态渲染尺码规格 -->
				<view class="spec-row" v-if="specData.sizeOptions && specData.sizeOptions.length > 0">
					<view class="spec-type">尺码</view>
					<view class="spec-options">
						<text v-for="size in specData.sizeOptions" :key="size" class="spec-tag"
							:class="{ selected: size === specData.selectedSize }"
							@click="selectSize(size)">{{ size }}</text>
					</view>
				</view>

				<!-- 如果没有规格数据，显示提示 -->
				<view class="spec-row" v-if="!specData.colorOptions.length && !specData.sizeOptions.length">
					<view class="spec-type">规格</view>
					<view class="spec-options">
						<text class="spec-tag selected">默认规格</text>
					</view>
				</view>
			</view>

			<view style="height: 20rpx; background-color: #f2f2f2"></view>

			<!-- 商品文案展示 -->
			<view class="description-section" v-if="isDescriptionVisible">
				<view class="description-text" @longpress="copyDescription"><text v-text="isDescExpanded ? goodsData.description : goodsData.description.substring(0, 110)"></text><view v-if="goodsData.description.length > 110" class="description-expand-btn" @click.stop="toggleDescExpand" v-text="isDescExpanded ? '收起' : '... 更多'"></view></view>
			</view>

			<!-- 商品详情 -->
			<view class="detail-section" v-if="!isProductDetailStyle2">
				<view class="detail-header">
					<view class="detail-title">商品详情</view>
				</view>
				<view style="
            width: 700rpx;
            height: 3rpx;
            background-color: #efefef;
            margin: 0 auto;
          "></view>
				<view class="attr-list">
					<view class="attr-item" v-if="getSelectedSpecValues(goodsData.specList, 'spec') !== '-'">
						<view class="label">规格</view>
						<view class="value">{{ getSelectedSpecValues(goodsData.specList, 'spec') }}</view>
					</view>
					<view class="attr-item" v-if="getSelectedSpecValues(goodsData.specList, 'color') !== '-'">
						<view class="label">颜色</view>
						<view class="value">{{ getSelectedSpecValues(goodsData.specList, 'color') }}</view>
					</view>
					<view class="attr-item" v-if="goodsData.productCode">
						<view class="label">货号</view>
						<view class="value">{{ goodsData.productCode }}</view>
					</view>
					<view class="attr-item" v-if="goodsData.barcode">
						<view class="label">条形码</view>
						<view class="value">{{ goodsData.barcode }}</view>
					</view>
					<!-- #ifdef H5 -->
					<view class="attr-item" v-if="getVisibleRemarkValue()">
						<view class="label">备注</view>
						<view class="value">{{ getVisibleRemarkValue() }}</view>
					</view>
					<!-- #endif -->
					<!-- #ifndef H5 -->
					<view class="attr-item" v-if="getVisibleRemarkValue()">
						<view class="label">备注</view>
						<view class="value">{{ getVisibleRemarkValue() }}</view>
					</view>
					<!-- #endif -->
				</view>
				<view class="detail-content" >
					<block v-if="detailImageList && detailImageList.length > 0">
						<block v-for="(img, index) in praseImageListToObjList(detailImageList)" :key="index">
							<image v-if="img.fileType!=='video'" :src="getDetailThumbUrl(img.fileUrl)" mode="widthFix"
								class="detail-img-item" lazy-load @click="previewDetailImage(index)" />
							<view v-else class="detail-video-item" @click.stop="previewMediaItem(img, index)">
								<image v-if="getVideoPosterUrl(img)" :src="getVideoPosterUrl(img)" class="detail-video-poster"
									mode="aspectFill"></image>
								<view class="detail-video-play">
									<view class="play-btn"></view>
								</view>
							</view>
						</block>
					</block>
					<!-- <rich-text v-else :nodes="goodsData.detail"></rich-text> -->
				</view>
			</view>
		</view>
			<!-- 风格2：朋友圈式动态详情，仅调整展示层，业务操作沿用风格1 -->
			<view v-if="isProductDetailStyle2" class="page-content feed-detail" :style="feedContentStyle">
				<view class="feed-post">
					<view class="feed-author-row">
						<view class="feed-author-main" hover-class="feed-pressed" @tap="goToUser">
							<view v-if="!shopUserInfoLoaded || !hasShopAvatar" class="feed-author-avatar feed-author-avatar--placeholder">
								<u-icon name="account-fill" color="#9da3ad" size="40"></u-icon>
							</view>
							<image v-else class="feed-author-avatar" :src="shopAvatar" mode="aspectFill"></image>
							<view class="feed-author-meta">
								<text class="feed-author-name">{{ shopNickname }}</text>
								<view class="feed-author-time-row">
									<text class="feed-author-time">{{ formatProductPublishTime(goodsData) || '刚刚发布' }}</text>
									<!-- 时间轴定位入口：与 DynamicList 的 .timeline-trigger 统一样式与按压反馈 -->
									<view v-if="canOpenProductTimeline()" class="timeline-trigger feed-timeline-trigger" role="button"
										aria-label="查看商品时间线" hover-class="timeline-trigger--pressed"
										@tap.stop="openProductTimeline">
										<u-icon name="map" size="26" color="#7d8491" style="pointer-events: none;"></u-icon>
									</view>
									<view v-if="isOwnProduct" class="feed-divider" aria-hidden="true"></view>
									<view v-if="isOwnProduct" class="feed-source-button" role="button"
										aria-label="查看商品来源" hover-class="feed-source-button--pressed"
										@tap.stop="openProductSource">
										<u-icon name="lock" size="24" color="#8b919a"></u-icon>
										<text class="feed-source-button__label">来源</text>
									</view>
								</view>
							</view>
						</view>
					</view>

					<view class="feed-post-body">
						<view class="feed-copy" @longpress="copyDescription">
							<view v-if="feedTitleText || feedCopyText" class="feed-copy-body-shell"
								:class="{ 'feed-copy-body-shell--collapsed': feedCopyCanExpand && !isDescExpanded }">
								<text v-if="feedTitleText" class="feed-copy-title">{{ feedTitleText }}</text>
								<text v-if="feedCopyText" class="feed-copy-body">{{ feedCopyText }}</text>
								<view v-if="feedCopyCanExpand && !isDescExpanded" class="feed-copy-fade"></view>
							</view>
							<view v-if="feedCopyCanExpand" class="feed-copy-toggle" role="button"
								:aria-expanded="isDescExpanded" hover-class="feed-copy-toggle--pressed"
								@tap.stop="toggleDescExpand">
								<text>{{ isDescExpanded ? '收起' : '全文' }}</text>
							</view>
						</view>

						<view v-if="productMediaList.length" class="feed-media-grid" :class="feedMediaGridClass">
							<view v-for="(media, index) in productMediaList" :key="index" class="feed-media-item"
								role="button" :aria-label="media.fileType === 'video' ? '播放商品视频' : '预览商品图片'"
								hover-class="feed-media-item--pressed" @tap.stop="handleFeedMediaTap(index)">
								<image v-if="media.fileType !== 'video'" class="feed-media-image"
									:src="getDetailThumbUrl(media.fileUrl)" mode="aspectFill" lazy-load></image>
								<template v-else>
									<image v-if="getVideoPosterUrl(media)" class="feed-media-image" :src="getVideoPosterUrl(media)" mode="aspectFill"></image>
									<view class="feed-video-play">
										<u-icon name="play-right-fill" size="34" color="#fff"></u-icon>
									</view>
								</template>
								<!-- 已下架商品：首图左上角角标 -->
								<view v-if="index === 0 && isProductOffShelf" class="feed-media-offbadge">
									<text>已下架</text>
								</view>
							</view>
						</view>

						<MarketingFlashRibbon :flash="marketingDetailFlash" :price="marketingFlashContext.prices[String(goodsData.id)]" :original="displayPriceText || null"/>
						<view v-if="showPurchaseActions"
							class="feed-product-summary" @tap.stop="openClassicDetailFromSummary">
							<image v-if="feedProductCover" class="feed-product-summary__image"
								:src="feedProductCover" mode="aspectFill"></image>
							<view class="feed-product-summary__body">
								<text class="feed-product-summary__title">{{ goodsData.name || goodsData.description || '商品' }}</text>
								<text v-if="marketingHasFlashPrice || (displayPriceText && displayPriceText !== '0.00' && displayPriceText !== '0')"
									class="feed-product-summary__price">
									￥{{ marketingHasFlashPrice ? marketingFlashContext.prices[String(goodsData.id)] : displayPriceText }}
									<text v-if="marketingHasFlashPrice && displayPriceText && Number(displayPriceText)!==Number(marketingFlashContext.prices[String(goodsData.id)])" class="detail-original-price">￥{{displayPriceText}}</text>
									<text class="feed-product-summary__price-tag">{{ goodsData.displayPriceLabel || '售价' }}</text>
								</text>
							</view>
							<view class="feed-product-summary__buy-btn">
								<view class="buy-btn__left" @click.stop="addToCart">
									<u-icon name="shopping-cart" size="24" color="#2f80ed"></u-icon>
								</view>
								<view class="buy-btn__right" @click.stop="buyNow">购买</view>
							</view>
						</view>
						<view v-if="isProductDetailStyle2" class="feed-product-info-card">
							<view class="feed-product-info-card__tag">特价鞋子</view>
							<view class="feed-product-info-card__row">
								<text class="feed-product-info-card__label">搜索码：</text>
								<text class="feed-product-info-card__value">{{ goodsData.searchCode || '未设置' }}</text>
							</view>
							<view class="feed-product-info-card__row">
								<text class="feed-product-info-card__label">规格：</text>
								<text class="feed-product-info-card__value">留言备注尺码下单</text>
							</view>
						</view>

						<view v-if="!isProductDetailStyle2 && feedProductAttributes.length" class="feed-product-attributes">
							<text v-for="attribute in feedProductAttributes" :key="attribute.key"
								class="feed-product-attribute">{{ attribute.text }}</text>
						</view>

						<MarketingProductOffers :product="goodsData" :show-flash="false" :show-seckill-label="false" @loaded="marketingFlashContext=$event"/>
						<view v-if="hasExtraProductPrices" class="feed-extra-prices">
							<view class="feed-section-heading">
								<text>更多价格</text>
								<view class="feed-eye-button" role="button" aria-label="显示或隐藏更多价格"
									@tap="showExtraPrices = !showExtraPrices">
									<u-icon :name="showExtraPrices ? 'eye' : 'eye-off'" size="30" color="#7d8491"></u-icon>
								</view>
							</view>
							<view v-if="showExtraPrices" class="feed-price-tags">
								<text v-if="hasPrice(getVisibleExtraPriceValue('price2'))" class="feed-price-tag">批发 ￥{{ getVisibleExtraPriceValue('price2') }}</text>
								<text v-if="hasPrice(getVisibleExtraPriceValue('price3'))" class="feed-price-tag">打包 ￥{{ getVisibleExtraPriceValue('price3') }}</text>
								<text v-if="hasPrice(getVisibleExtraPriceValue('price4'))" class="feed-price-tag">代发 ￥{{ getVisibleExtraPriceValue('price4') }}</text>
							</view>
						</view>

						<view class="feed-info-block"  v-if="!isProductDetailStyle2" hover-class="feed-pressed" @tap="handleCurrentAddressEdit">
							<image class="feed-info-icon" src="https://qaw.wwyxc.xyz/api/files/images/public/secure.png"></image>
							<view class="feed-info-content">
								<text class="feed-info-title">{{ shippingFeeText || '运费以结算页为准' }}</text>
								<text class="feed-info-value" v-if="userAddress">
									{{ userAddress.region ? userAddress.region.filter(r => r && r !== '直辖市').join(' ') : '' }} {{ userAddress.address || '' }}
								</text>
								<text class="feed-info-value" v-else>点击选择收货地址</text>
								<text v-if="notDeliveryTip" class="not-delivery-tip">{{ notDeliveryTip }}</text>
							</view>
							<u-icon name="edit-pen" size="30" color="#7d8491"></u-icon>
						</view>

						<view class="feed-spec-section"  v-if="!isProductDetailStyle2">
							<view class="feed-section-heading feed-section-heading--start">
								<image class="feed-info-icon" src="https://qaw.wwyxc.xyz/api/files/images/public/product.png"></image>
								<text>商品规格</text>
							</view>
							<view v-if="specData.colorOptions && specData.colorOptions.length" class="feed-spec-row">
								<text class="feed-spec-label">颜色</text>
								<view class="feed-spec-options">
									<text v-for="color in specData.colorOptions" :key="color" class="feed-spec-tag"
										:class="{ 'feed-spec-tag--selected': color === specData.selectedColor }"
										@tap="selectColor(color)">{{ color }}</text>
								</view>
							</view>
							<view v-if="specData.sizeOptions && specData.sizeOptions.length" class="feed-spec-row">
								<text class="feed-spec-label">尺码</text>
								<view class="feed-spec-options">
									<text v-for="size in specData.sizeOptions" :key="size" class="feed-spec-tag"
										:class="{ 'feed-spec-tag--selected': size === specData.selectedSize }"
										@tap="selectSize(size)">{{ size }}</text>
								</view>
							</view>
							<view v-if="!specData.colorOptions.length && !specData.sizeOptions.length" class="feed-spec-row">
								<text class="feed-spec-label">规格</text>
								<view class="feed-spec-options"><text class="feed-spec-tag feed-spec-tag--selected">默认规格</text></view>
							</view>
						</view>
					</view>
				</view>

				<view v-if="!isProductDetailStyle2 && detailImageList && detailImageList.length" class="feed-detail-section feed-detail-section--media">
					<view class="feed-detail-title">商品详情</view>
					<view class="feed-detail-media">
						<block v-for="(img, index) in praseImageListToObjList(detailImageList)" :key="index">
							<image v-if="img.fileType !== 'video'" :src="getDetailThumbUrl(img.fileUrl)"
								mode="widthFix" class="feed-detail-image" lazy-load @tap="previewDetailImage(index)"></image>
							<view v-else class="feed-detail-video" @tap.stop="previewMediaItem(img, index)">
								<image v-if="getVideoPosterUrl(img)" :src="getVideoPosterUrl(img)" class="feed-detail-video__poster" mode="aspectFill"></image>
								<view class="feed-video-play"><u-icon name="play-right-fill" size="34" color="#fff"></u-icon></view>
							</view>
						</block>
					</view>
				</view>
			</view>
	</scroll-view>
		<!-- 底部操作栏 -->
		 <!-- 风格1 -->
		<view v-if="!isProductDetailStyle2 && productDetailReady" class="action-bar">
			<scroll-view v-if="isOwnProduct" class="style1-owner-actions" scroll-x :show-scrollbar="false">
				<ProductActions :group="goodsData" :is-owner-view="true" :action-more="false"
					:action-styles="{ color: '#3474F4', 'font-size': '24rpx', 'font-weight': '600', 'margin-right': '28rpx'}"
					@update="handleOwnerEdit" @delete="handleOwnerDelete" @sticky="handleOwnerSticky"
					@takeoff="handleOwnerTakeOff" @takeon="handleOwnerTakeOn" @download="handleDownload"
					@refresh="handleOwnerRefresh" />
			</scroll-view>
			<view class="common-action-bar">
				<view class="action-icons">
					<view class="action-item" @click="goToUser">
						<view v-if="!shopUserInfoLoaded || !hasShopAvatar" class="shop-avatar-placeholder">
							<u-icon name="account-fill" color="#999" size="40"></u-icon>
						</view>
						<image v-else class="shop-avatar" :src="shopAvatar" mode="aspectFill"></image>
						<view class="lable nickname-label">{{ shopNickname }}</view>
					</view>
					<view class="action-item" @click="contactService()">
						<image class="action-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/service.png"
							mode="aspectFit"></image>
						<view class="lable">客服</view>
					</view>
					<!-- <view v-if="!isOwnProduct" class="action-item" @tap="toggleProductCollection">
						<u-icon :name="isProductCollected ? 'heart-fill' : 'heart'" size="40"
							:color="isProductCollected ? '#ff4d6d' : '#333'"></u-icon>
						<view class="lable">{{ isProductCollected ? '已收藏' : '收藏' }}</view>
					</view> -->
					<view class="action-item" @click="handleQuickShare(goodsData)"
						v-if="isOwnProduct || showInquiryTransferBar">
						<u-icon name="share" size="40" color="#333"></u-icon>
						<view class="lable">一键分享</view>
					</view>
					<view class="action-item" @click="transferProduct" v-if="!isOwnProduct && !showInquiryTransferBar">
						<image class="action-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/save.png"
							mode="aspectFit"></image>
						<view class="lable">一键转存</view>
					</view>
				</view>

				<view class="action-buttons">
					<!-- 店主/访客统一：有价=购物车/购买，无价=询价/一键转存（小程序店主视角此前右侧空白） -->
					<view class="button add-cart" @click="showInquiryActions ? contactService(true) : addToCart()">
						{{ showInquiryActions ? '询价' : '加入购物车' }}
					</view>
					<view class="button buy-now" @click="showInquiryActions ? transferProduct() : buyNow()">
						{{ showInquiryActions ? '一键转存' : '立即购买' }}
					</view>
				</view>
			</view>
		</view>
		 <!-- 风格2 -->
		<view v-if="isProductDetailStyle2 && productDetailReady" class="action-bar">
			<view v-if="isOwnProduct" class="owner-actions-bar">
				<ProductActions :group="goodsData" :is-owner-view="true" :action-more="false"
					:action-styles="{ color: '#3474F4', 'font-size': '22rpx', 'font-weight': '600', 'margin-right': '30rpx'}" @update="handleOwnerEdit"
					@delete="handleOwnerDelete" @sticky="handleOwnerSticky" @takeoff="handleOwnerTakeOff"
					@takeon="handleOwnerTakeOn" @download="handleDownload" @refresh="handleOwnerRefresh" />
			</view>
			<view class="common-action-bar">
				<view class="action-icons">
					<view class="action-item" @click="contactService()">
						<u-icon name="kefu-ermai" size="40" color="#5f5f66"></u-icon>
						<view class="lable txt_color">客服</view>
					</view>
					<view class="action-item" @click="handleQuickShare(goodsData)">
						<u-icon name="weixin-fill" size="40" color="#5f5f66"></u-icon>
						<view class="lable txt_color">发好友</view>
					</view>
					<!-- <view v-if="!isOwnProduct" class="action-item" @tap="toggleProductCollection">
						<u-icon :name="isProductCollected ? 'heart-fill' : 'heart'" size="40" ></u-icon>
						<view class="lable txt_color">{{ isProductCollected ? '已收藏' : '收藏' }}</view>
					</view> -->
					<view class="action-item" @click="handleDownload">
						<u-icon name="download" size="40" color="#5f5f66"></u-icon>
						<view class="lable txt_color">下载</view>
					</view>
				</view>
				<view class="action-buttons">
					<view class="button add-cart" @click="showInquiryActions ? contactService(true) : addToCart()">
						{{ showInquiryActions ? '询价' : '加入购物车' }}
					</view>
					<view class="button buy-now" @click="showInquiryActions ? transferProduct() : buyNow()">
						{{ showInquiryActions ? '一键转存' : '立即购买' }}
					</view>
				</view>
			</view>
		</view>

<view v-if="showProductVideoPlayer" class="product-video-player">
<video :key="'product-video-' + productVideoSession + '-' + productVideoLoading.attempt" :id="productVideoElementId" class="product-video-player__video"
 :data-session="productVideoSession" :data-attempt="productVideoLoading.attempt"
 :src="getImageUrl(activeVideoMedia.fileUrl)" :poster="getVideoPosterUrl(activeVideoMedia)" :initial-time="productVideoInitialTime" :muted="isProductVideoMuted"
  :controls="true" :autoplay="productVideoWantsPlaying" :direction="0" object-fit="contain"
 <!-- #ifdef APP-PLUS -->
 :show-fullscreen-btn="isPlayerLandscape" :show-center-play-btn="isPlayerLandscape" :show-play-btn="isPlayerLandscape"
 <!-- #endif -->
 <!-- #ifndef APP-PLUS -->
 :show-fullscreen-btn="false" :show-center-play-btn="false" :show-play-btn="false"
 <!-- #endif -->
 :show-mute-btn="false" :enable-progress-gesture="true"
 @timeupdate="onProductVideoTimeUpdate" @play="onProductVideoPlay" @pause="onProductVideoPause" @ended="onProductVideoPause" @fullscreenchange="onProductVideoFullscreenChange"
 @waiting="onProductVideoWaiting" @error="onProductVideoError" @loadedmetadata="onProductVideoLoaded">
<!-- #ifdef MP-WEIXIN -->
<cover-view v-if="shouldCoverProductVideo" class="video-first-frame-cover" @tap.stop="toggleProductVideoPlay">
 <cover-image v-if="getVideoPosterUrl(activeVideoMedia)" class="video-first-frame-poster video-first-frame-poster--contain" :style="getVideoPosterStyle(activeVideoMedia, true)" :src="getVideoPosterUrl(activeVideoMedia)" :data-url="activeVideoMedia.fileUrl" @error="onVideoPosterError"></cover-image>
 <cover-view v-else class="video-load-label">{{ getVideoLoadingText(productVideoLoading, isProductVideoPlaying) }}</cover-view>
</cover-view>
<cover-view class="product-video-player__tap-layer" @tap.stop="toggleProductVideoActions"></cover-view>
<cover-view v-if="showProductVideoActions || !isProductVideoPlaying" class="product-video-player__center-play" role="button" :aria-label="productVideoWantsPlaying ? '暂停视频' : '播放视频'" @tap.stop="toggleProductVideoPlay">
 <cover-view v-if="isProductVideoPlaying" class="product-video-player__center-pause"><cover-view></cover-view><cover-view></cover-view></cover-view><cover-view v-else-if="productVideoWantsPlaying" class="product-video-player__starting">加载中</cover-view><cover-view v-else class="product-video-player__center-triangle"></cover-view>
</cover-view>
<cover-view class="product-video-player__close" :style="productVideoBackButtonStyle" role="button" :aria-label="isPlayerLandscape ? '返回竖屏' : '返回商品详情'" @tap.stop="onProductVideoBack"><cover-image class="product-video-player__back-icon" src="https://qaw.wwyxc.xyz/api/files/images/public/arrow-left.png"></cover-image></cover-view>
<cover-view v-if="showProductVideoActions" class="product-video-player__collapse" :style="productVideoActionTopStyle" role="button" aria-label="收起视频" @tap.stop="closeProductVideoPlayer">收起</cover-view>
<cover-view v-if="showProductVideoActions" class="product-video-player__bottom">
 <cover-view class="product-video-player__title">{{ goodsData.name || goodsData.description || '商品' }}</cover-view>
 <cover-view class="product-video-player__tools">
  <cover-view class="product-video-player__tool" role="button" aria-label="下载当前视频" :aria-disabled="isDownloadingCurrentVideo" @tap.stop="handleCurrentVideoDownload">{{ isDownloadingCurrentVideo ? '下载中…' : '下载' }}</cover-view>
  <cover-view class="product-video-player__tool" role="button" aria-label="图搜" @tap.stop="onProductVideoAction('imageSearch')">{{ isSearchingCurrentVideo ? '搜索中…' : '图搜' }}</cover-view>
  <cover-view class="product-video-player__tool" role="button" :aria-label="isProductVideoMuted ? '开启声音' : '静音'" @tap.stop="toggleProductVideoMute">{{ isProductVideoMuted ? '开启声音' : '静音' }}</cover-view>
  <cover-view class="product-video-player__zoom product-video-player__tool" role="button" :aria-label="isPlayerLandscape ? '切回竖屏' : '全屏横屏'" @tap.stop="onProductVideoZoom">{{ isPlayerLandscape ? '竖屏' : '横屏' }}</cover-view>
  <cover-view class="product-video-player__tool" role="button" aria-label="查看购物车" @tap.stop="onProductVideoAction('viewCart')">购物车</cover-view>
 </cover-view>
 <cover-view class="product-video-player__actions">
  <cover-view class="product-video-player__action" role="button" aria-label="一键转发" @tap.stop="onProductVideoAction('share')">一键转发</cover-view>
  <cover-view class="product-video-player__action" role="button" @tap.stop="onProductVideoAction('cart')">{{ showInquiryActions ? '询价' : '加入购物车' }}</cover-view>
  <cover-view class="product-video-player__action product-video-player__action--buy" role="button" @tap.stop="onProductVideoAction('buy')">{{ showInquiryActions ? '一键转存' : '立即购买' }}</cover-view>
 </cover-view>
</cover-view>
<cover-view v-if="shouldShowVideoNotice(productVideoLoading)" class="video-load-notice" @tap.stop="onProductVideoCoverTap">{{ getVideoLoadingText(productVideoLoading, true) }}</cover-view>
<!-- #endif -->
</video>
<!-- #ifdef APP-PLUS -->
<cover-view v-if="shouldCoverProductVideo" class="video-first-frame-cover" @tap.stop="toggleProductVideoPlay">
 <cover-image v-if="getVideoPosterUrl(activeVideoMedia)" class="video-first-frame-poster video-first-frame-poster--contain" :style="getVideoPosterStyle(activeVideoMedia, true)" :src="getVideoPosterUrl(activeVideoMedia)" :data-url="activeVideoMedia.fileUrl" @error="onVideoPosterError"></cover-image>
 <cover-view v-else class="video-load-label">{{ getVideoLoadingText(productVideoLoading, isProductVideoPlaying) }}</cover-view>
</cover-view>
<cover-view class="product-video-player__tap-layer" @tap.stop="toggleProductVideoActions"></cover-view>
<cover-view v-if="showProductVideoActions || !isProductVideoPlaying" class="product-video-player__center-play" role="button" :aria-label="productVideoWantsPlaying ? '暂停视频' : '播放视频'" @tap.stop="toggleProductVideoPlay">
 <cover-view v-if="isProductVideoPlaying" class="product-video-player__center-pause"><cover-view></cover-view><cover-view></cover-view></cover-view><cover-view v-else-if="productVideoWantsPlaying" class="product-video-player__starting">加载中</cover-view><cover-view v-else class="product-video-player__center-triangle"></cover-view>
</cover-view>
<cover-view class="product-video-player__close" :style="productVideoBackButtonStyle" role="button" :aria-label="isPlayerLandscape ? '返回竖屏' : '返回商品详情'" @tap.stop="onProductVideoBack"><cover-image class="product-video-player__back-icon" src="https://qaw.wwyxc.xyz/api/files/images/public/arrow-left.png"></cover-image></cover-view>
<cover-view v-if="showProductVideoActions" class="product-video-player__collapse" :style="productVideoActionTopStyle" role="button" aria-label="收起视频" @tap.stop="closeProductVideoPlayer">收起</cover-view>
<cover-view v-if="showProductVideoActions" class="product-video-player__bottom">
 <cover-view class="product-video-player__title">{{ goodsData.name || goodsData.description || '商品' }}</cover-view>
 <cover-view class="product-video-player__tools">
  <cover-view class="product-video-player__tool" role="button" aria-label="下载当前视频" :aria-disabled="isDownloadingCurrentVideo" @tap.stop="handleCurrentVideoDownload">{{ isDownloadingCurrentVideo ? '下载中…' : '下载' }}</cover-view>
  <cover-view class="product-video-player__tool" role="button" aria-label="图搜" @tap.stop="onProductVideoAction('imageSearch')">{{ isSearchingCurrentVideo ? '搜索中…' : '图搜' }}</cover-view>
  <cover-view class="product-video-player__tool" role="button" :aria-label="isProductVideoMuted ? '开启声音' : '静音'" @tap.stop="toggleProductVideoMute">{{ isProductVideoMuted ? '开启声音' : '静音' }}</cover-view>
  <cover-view class="product-video-player__zoom product-video-player__tool" role="button" :aria-label="isPlayerLandscape ? '切回竖屏' : '全屏横屏'" @tap.stop="onProductVideoZoom">{{ isPlayerLandscape ? '竖屏' : '横屏' }}</cover-view>
  <cover-view class="product-video-player__tool" role="button" aria-label="查看购物车" @tap.stop="onProductVideoAction('viewCart')">购物车</cover-view>
 </cover-view>
 <cover-view class="product-video-player__actions">
  <cover-view class="product-video-player__action" role="button" aria-label="一键转发" @tap.stop="onProductVideoAction('share')">一键转发</cover-view>
  <cover-view class="product-video-player__action" role="button" @tap.stop="onProductVideoAction('cart')">{{ showInquiryActions ? '询价' : '加入购物车' }}</cover-view>
  <cover-view class="product-video-player__action product-video-player__action--buy" role="button" @tap.stop="onProductVideoAction('buy')">{{ showInquiryActions ? '一键转存' : '立即购买' }}</cover-view>
 </cover-view>
</cover-view>
<cover-view v-if="shouldShowVideoNotice(productVideoLoading)" class="video-load-notice" @tap.stop="onProductVideoCoverTap">{{ getVideoLoadingText(productVideoLoading, true) }}</cover-view>
<!-- #endif -->
<!-- #ifndef MP-WEIXIN -->
<!-- #ifndef APP-PLUS -->
<view v-if="shouldCoverProductVideo" class="video-first-frame-cover" @tap.stop="toggleProductVideoPlay">
 <image v-if="getVideoPosterUrl(activeVideoMedia)" class="video-first-frame-poster video-first-frame-poster--contain" :style="getVideoPosterStyle(activeVideoMedia, true)" :src="getVideoPosterUrl(activeVideoMedia)" :data-url="activeVideoMedia.fileUrl" @error="onVideoPosterError"></image>
 <view v-else class="video-load-label">{{ getVideoLoadingText(productVideoLoading, isProductVideoPlaying) }}</view>
</view>
<view class="product-video-player__tap-layer" @tap.stop="toggleProductVideoActions"></view>
<view v-if="showProductVideoActions || !isProductVideoPlaying" class="product-video-player__center-play" role="button" :aria-label="productVideoWantsPlaying ? '暂停视频' : '播放视频'" @tap.stop="toggleProductVideoPlay">
 <view v-if="isProductVideoPlaying" class="product-video-player__center-pause"><view></view><view></view></view><view v-else-if="productVideoWantsPlaying" class="product-video-player__starting">加载中</view><view v-else class="product-video-player__center-triangle"></view>
</view>
<view class="product-video-player__close" :style="productVideoBackButtonStyle" role="button" :aria-label="isPlayerLandscape ? '返回竖屏' : '返回商品详情'" @tap.stop="onProductVideoBack"><image class="product-video-player__back-icon" src="https://qaw.wwyxc.xyz/api/files/images/public/arrow-left.png"></image></view>
<view v-if="showProductVideoActions" class="product-video-player__collapse" :style="productVideoActionTopStyle" role="button" aria-label="收起视频" @tap.stop="closeProductVideoPlayer">收起</view>
<view v-if="showProductVideoActions" class="product-video-player__bottom">
 <view class="product-video-player__title">{{ goodsData.name || goodsData.description || '商品' }}</view>
 <view class="product-video-player__tools">
  <view class="product-video-player__tool" role="button" aria-label="下载当前视频" :aria-disabled="isDownloadingCurrentVideo" @tap.stop="handleCurrentVideoDownload">{{ isDownloadingCurrentVideo ? '下载中…' : '下载' }}</view>
  <view class="product-video-player__tool" role="button" aria-label="图搜" @tap.stop="onProductVideoAction('imageSearch')">{{ isSearchingCurrentVideo ? '搜索中…' : '图搜' }}</view>
  <view class="product-video-player__tool" role="button" :aria-label="isProductVideoMuted ? '开启声音' : '静音'" @tap.stop="toggleProductVideoMute">{{ isProductVideoMuted ? '开启声音' : '静音' }}</view>
  <view class="product-video-player__zoom product-video-player__tool" role="button" :aria-label="isPlayerLandscape ? '切回竖屏' : '全屏横屏'" @tap.stop="onProductVideoZoom">{{ isPlayerLandscape ? '竖屏' : '横屏' }}</view>
  <view class="product-video-player__tool" role="button" aria-label="查看购物车" @tap.stop="onProductVideoAction('viewCart')">购物车</view>
 </view>
 <view class="product-video-player__actions">
  <view class="product-video-player__action" role="button" aria-label="一键转发" @tap.stop="onProductVideoAction('share')">一键转发</view>
  <view class="product-video-player__action" role="button" @tap.stop="onProductVideoAction('cart')">{{ showInquiryActions ? '询价' : '加入购物车' }}</view>
  <view class="product-video-player__action product-video-player__action--buy" role="button" @tap.stop="onProductVideoAction('buy')">{{ showInquiryActions ? '一键转存' : '立即购买' }}</view>
 </view>
</view>
<view v-if="shouldShowVideoNotice(productVideoLoading)" class="video-load-notice" @tap.stop="onProductVideoCoverTap">{{ getVideoLoadingText(productVideoLoading, true) }}</view>
<!-- #endif -->
<!-- #endif -->
</view>
<VipRelease ref="productVideoImageSearchVip" />

		<!-- 分享弹窗：统一使用 ProductSharePanel 组件 -->
		<ProductSharePanel
			ref="productSharePanel"
			v-model="showSharePopup"
			:product="currentShareItem"
			@close="closeSharePopup"
		/>


		<!-- 规格选择对话框 - 绑定商品数据并监听加入购物车事件和立即购买事件 -->
		<SelectSpecDialog ref="selectSpecDialog" :current-product.sync="goodsData" stable-marketing-price
			@add-to-cart="handleAddToCartSuccess"></SelectSpecDialog>
		<u-action-sheet @click="clickContactActionSheet" safe-area-inset-bottom :list="contactActionOptions"
			v-model="showContactAction"></u-action-sheet>
		<u-popup v-model="showContactInfo" mode="bottom" border-radius="32">
			<view class="contact-sheet">
				<view class="contact-qrcode" v-if="contactQrCodeUrl">
					<!-- 长按识别二维码需 show-menu-by-longpress -->
					<image class="contact-qrcode-img" :src="contactQrCodeUrl" mode="aspectFit" show-menu-by-longpress>
					</image>
					<view class="contact-qrcode-tip">长按识别二维码</view>
				</view>
				<view class="contact-row" v-if="contactProfile && contactProfile.wxNumber">
					<view class="contact-label">微信号</view>
					<view class="contact-value">{{ contactProfile.wxNumber }}</view>
					<view class="contact-action" @tap="contactCopyText(contactProfile.wxNumber)">复制</view>
				</view>
				<view class="contact-row" v-if="contactProfile && contactProfile.qqNumber">
					<view class="contact-label">QQ号</view>
					<view class="contact-value">{{ contactProfile.qqNumber }}</view>
					<view class="contact-action" @tap="contactCopyText(contactProfile.qqNumber)">复制</view>
				</view>
				<view class="contact-row" v-if="contactProfile && contactProfile.phone">
					<view class="contact-label">手机号</view>
					<view class="contact-value">{{ contactProfile.phone }}</view>
					<view class="contact-action" @tap="contactCopyText(contactProfile.phone)">复制</view>
					<view class="contact-action primary" @tap="contactCallPhone(contactProfile.phone)">打电话</view>
				</view>
				<view class="contact-row" v-if="contactProfileLoading">
					<view class="contact-loading">加载中...</view>
				</view>
				<view class="contact-row"
					v-if="!contactProfileLoading && !contactQrCodeUrl && !(contactProfile && (contactProfile.wxNumber || contactProfile.phone || contactProfile.qqNumber))">
					<view class="contact-loading">暂无可展示的联系信息</view>
				</view>
				<view class="contact-cancel" @tap="showContactInfo=false">取消</view>
				<view class="safe-area-inset-bottom"></view>
			</view>
		</u-popup>

		<ProductTimelineLocator ref="productTimelineLocator"
			:new-count="timelineShareStats.newCount" :hot-count="timelineShareStats.hotCount"
			@product-tap="handleTimelineProductTap"
			@owner-action="handleTimelineOwnerAction"
			@visitor-action="handleTimelineVisitorAction" />
		<!-- 链接店铺（分享进店的商品详情页）同样对齐正式登录页的登录方式与协议默认勾选；
		     非链接店铺场景 fromShare=false，行为保持原样。 -->
		<LoginGuide :visible="showLoginGuide" :title="loginGuideTitle" :description="loginGuideDesc" :showClose="true"
			:showJiguangLogin="true" :link-shop-guide="fromShare" :agreement-checked-by-default="fromShare"
			@close="showLoginGuide=false" @login-success="handleLoginSuccess" />

		<view v-if="privateAccessDenied" class="private-product-blocked">
			<view class="private-product-blocked__icon">
				<u-icon name="lock" size="58" color="#8b95a7"></u-icon>
			</view>
			<view class="private-product-blocked__title">这是私密商品</view>
			<view class="private-product-blocked__desc">仅商品发布者本人可以查看</view>
			<view class="private-product-blocked__back" @tap="onBackClick">返回</view>
		</view>
	</view>
</template>

<script>
import { createInventoryDisplayPageMixin } from '@/mixins/inventoryDisplayPageMixin.js';
	import {
		get,
		post
	} from '@/utils/http.js';
	import {
		normalizeImageUrl,
		getVideoPosterUrl as resolveVideoPosterUrl,
		getListThumbUrl as resolveListThumbUrl,
		getMediaType as resolveMediaType
	} from '@/utils/imageUrl.js';
	import { createVideoLoadingState, reduceVideoLoadingState, shouldCoverVideo, VIDEO_LOADING_TIMEOUT_MS } from '@/utils/videoLoadingState.js';
	import {
		parseSpec,
		transformSpecData,
		formatRelativeTimePrecise
	} from '@/utils/validate.js';
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		fetchContactProfile,
		getCurrentUserId,
		openChatWithUser,
		openChatWithUserWithProductInfo
	} from '@/utils/contact.js';
	import {
		getDisplayPriceText,
		parseFirstNumber,
		resolveRemarkVisibility,
		resolvePriceVisibility
	} from '@/utils/price.js';
	import {
		isTabBarPage
	} from '@/utils/tabBar.js';
	import {
		appendFxUserId,
		appendFxUserIdToQuery
	} from '@/utils/shareUtil.js'
	import {
		initShareShopSession,
		updateShareShopSession,
		isGuestShopMode,
		getShareShopLink,
		getShareShopUserId,
		buildShareShopUrl,
		backToShareShopRoot
	} from '@/utils/shareShopSession.js'
	import contactMixin from '@/mixins/contactMixin.js'
	// 需求11.1-26：访客按钮登录模式（模式2 跳转小程序）公共逻辑，与店铺页共用同一份口径
	import {
		BUTTON_LOGIN_MODE_JUMP_MINI_PROGRAM,
		normalizeButtonLoginConfig,
		fetchGuestButtonLoginConfig,
		jumpGuestButtonTarget,
		jumpGuestButtonTargetInH5
	} from '@/utils/shopLinkButtonLogin.js'
	import {
		statusBarHeight,
		capsuleWidth,
		capsuleHeight,
		navbarPaddingY,
		navbarPaddingX,
	} from "@/utils/navbar";
	import UPopup from "../../../uview-ui/components/u-popup/u-popup.vue";
	import SelectSpecDialog from "../../../components/SelectSpecDialog/SelectSpecDialog.vue";
	import LoginGuide from "@/components/LoginGuide/LoginGuide.vue";
	import ProductTimelineLocator from '@/components/ProductTimelineLocator/ProductTimelineLocator.vue';
	import {
		buildLocatorContext,
		getProductId,
		normalizeProductMedia,
		parseTimelineDateGroupShareItem,
		resolveProductPublishTimestamp,
		resolveProductUpdateTimestamp
		} from '@/utils/productTimeline.js';
		import { withAsyncShareCover } from '@/utils/shareCover.js';
	import { batchDownloadMedia, formatDownloadLoadingTitle, resolveDownloadMediaType } from '@/utils/downloadUtil.js';
	import { reportProductShare } from '@/api/share.js';
	import VipRelease from '@/components/Vip/release.vue';
	import { dispatchProductVideoAction, toggleProductVideoActionBar } from '@/utils/productVideoActions.js';
	import ProductSharePanel from '@/components/ProductSharePanel/ProductSharePanel.vue';
	import { searchProductByImage } from '@/utils/productSimilarSearch.js';
	import MarketingFlashRibbon from '@/components/Marketing/MarketingFlashRibbon.vue';
	import MarketingProductOffers from '@/components/Marketing/MarketingProductOffers.vue';
	import ProductActions from '@/components/ProductActions/ProductActions.vue';
	import { resolvePinnedState, createSingleFlight } from '@/utils/productAction.js';
	import {
		PRODUCT_DETAIL_STYLE_CLASSIC,
		PRODUCT_DETAIL_STYLE_FEED,
		normalizeProductDetailStyle,
		readProductDetailStyle,
		saveProductDetailStyle
	} from '@/utils/productDetailStyle.js';

	export default {
		mixins: [contactMixin, createInventoryDisplayPageMixin(function () { return [this.goodsData && this.goodsData.createUserId] })],
		components: {
			VipRelease,
			MarketingProductOffers,
            MarketingFlashRibbon,
			UPopup,
			SelectSpecDialog,
			LoginGuide,
			ProductTimelineLocator,
			ProductSharePanel,
			ProductActions
		},
		onShareAppMessage(res) {
			// #ifdef MP-WEIXIN
			if (res && res.from === 'button' && res.target && res.target.dataset && res.target.dataset.item) {
				const item = res.target.dataset.item;
				const dateShare = parseTimelineDateGroupShareItem(item);
				if (dateShare) {
					const base = {
						title: dateShare.shareTitle,
						path: appendFxUserId(buildShareShopUrl('/subpages/user/dateProducts', {
							userId: dateShare.userId || this.getProductOwnerId(this.goodsData) || '',
							date: dateShare.date,
							title: dateShare.title,
							newCount: dateShare.newCount,
							hotCount: dateShare.hotCount,
							shopLink: dateShare.shopLink || this.getEffectiveShareShopLink(),
							from: 'share'
						})),
						imageUrl: dateShare.imageUrl || '/static/share.jpg'
					};
					// 用 canvas 把时间组前 3 件商品合成卡片封面（微信 promise 字段支持异步封面）
					return withAsyncShareCover({
						base,
						locator: this.$refs.productTimelineLocator,
						coverUrls: item.coverUrls
					});
				}
				// 分享到微信（好友）埋点：带上 shareTarget，卖家统计的“微信分享次数”才会真实计数
				if (item && getProductId(item)) reportProductShare(getProductId(item), 'WECHAT');
				let imageUrl = '/static/share.jpg';
				if (item.shareImage) {
					imageUrl = item.shareImage;
				} else if (item.images && item.images[0]) {
					imageUrl = this.getImageUrl(item.images[0]);
				}

				const rawTitle = (item && item.description ? String(item.description) : (item && item.name ? String(item
					.name) : '商品'));
				const cleanTitle = rawTitle.replace(/\s+/g, ' ').trim().slice(0, 30);
				return {
					title: cleanTitle,
					path: appendFxUserId(buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
						id: getProductId(item) || item.id,
						userId: this.getProductOwnerId(item),
						shopUserId: this.getProductOwnerId(item),
						shopLink: this.getEffectiveShareShopLink(),
						from: 'share'
					})),
					imageUrl: imageUrl
				};
			}
			// #endif

			// 当前正通过 ProductSharePanel 分享商品：从右上角菜单触发
			if (this.showSharePopup && this.currentShareItem) {
				const item = this.currentShareItem;
				if (getProductId(item) || item.id) reportProductShare(getProductId(item) || item.id, 'WECHAT');
				let imageUrl = '/static/share.jpg';
				if (item.shareImage) {
					imageUrl = item.shareImage;
				} else if (item.images && item.images[0]) {
					imageUrl = this.getImageUrl(item.images[0]);
				}
				const rawTitle = item.description ? String(item.description) : (item.name ? String(item.name) : '商品');
				const cleanTitle = rawTitle.replace(/\s+/g, ' ').trim().slice(0, 30);
				return {
					title: cleanTitle,
					path: appendFxUserId(buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
						id: getProductId(item) || item.id,
						userId: this.getProductOwnerId(item),
						shopUserId: this.getProductOwnerId(item),
						shopLink: this.getEffectiveShareShopLink(),
						from: 'share'
					})),
					imageUrl: imageUrl
				};
			}

			return {
				title: this.shareData.title || ((this.goodsData && this.goodsData.description) ? String(this.goodsData
					.description).replace(/\s+/g, ' ').trim().slice(0, 30) : ((this.goodsData && this.goodsData
					.name) ? String(this.goodsData.name).replace(/\s+/g, ' ').trim().slice(0, 30) : '商品')),
				path: appendFxUserId(this.shareData.path ||
					buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
						id: getProductId(this.goodsData) || (this.goodsData && this.goodsData.id ? this.goodsData.id : ''),
						userId: this.getProductOwnerId(this.goodsData),
						shopUserId: this.getProductOwnerId(this.goodsData),
						shopLink: this.getEffectiveShareShopLink(),
						from: 'share'
					})
				),
				imageUrl: this.shareData.image || (this.goodsData && this.goodsData.images && this.goodsData.images[0] ?
					this.getImageUrl(this.goodsData.images[0]) : '/static/share.jpg'),
			};
		},
		onShareTimeline() {
			const pathId = this.extractQueryProductId(this.shareData && this.shareData.path);
			const id = pathId || getProductId(this.goodsData) || (this.goodsData && this.goodsData.id ? this.goodsData.id : '');
			// 分享到朋友圈埋点：微信原生“分享到朋友圈”走 onShareTimeline，必须带 shareTarget=MOMENTS
			if (id) reportProductShare(id, 'MOMENTS');
			return {
				title: this.shareData.title || ((this.goodsData && this.goodsData.description) ? String(this.goodsData
					.description).replace(/\s+/g, ' ').trim().slice(0, 30) : ((this.goodsData && this.goodsData
					.name) ? String(this.goodsData.name).replace(/\s+/g, ' ').trim().slice(0, 30) : '商品')),
				imageUrl: this.shareData.image || (this.goodsData && this.goodsData.images && this.goodsData.images[0] ?
					this.getImageUrl(this.goodsData.images[0]) : '/static/share.jpg'),
				query: appendFxUserIdToQuery(`id=${id}&from=share&userId=${encodeURIComponent(this.getProductOwnerId(this.goodsData) || '')}&shopUserId=${encodeURIComponent(this.getProductOwnerId(this.goodsData) || '')}&shopLink=${encodeURIComponent(this.getEffectiveShareShopLink() || '')}`)
			};
		},
		data() {
			return {
                marketingFlashContext:{offers:[],prices:{}},
				// 兜底风格：本地缓存（详情接口未返回 goodDetailStyle 时用）
				productDetailStyle: readProductDetailStyle(),
				productDetailStyleRequestVersion: 0, // 防止风格云端保存请求竞态
				// 商品详情接口返回前保持 false：不渲染商品主体（页面保持空白），
				// 待商品数据（含 goodDetailStyle）返回后置 true 一次性渲染，避免 style1→style2 闪烁
				productDetailReady: false,
				productLoadError: false,
				shippingFeeText: '',
				notDeliveryTip: '',
				// 分离后的数组
				productMediaList: [], // 按上传顺序展示的视频和图片
				newimageList: [], // 纯图片
				isSearchingSimilar: false,
				newvideoList: [], // 纯视频
				imageAndVideoPosition: {
					newimagePositionList: [],
					newvideoPositionList: [],
				}, //定义纯图片和纯视频在列表中的位置
				id: null,
				isOwnProduct: false, // 是否是自己的商品
				privateAccessDenied: false,
				statusBarHeight,
				capsuleWidth,
				capsuleHeight,
				navbarPaddingY,
				navbarPaddingX,
				images: [
					"https://img.alicdn.com/imgextra/i4/2200708363772/O1CN01Qw1k2B1w1w1w1w1w1_!!2200708363772.jpg",
					"https://img.alicdn.com/imgextra/i2/2200708363772/O1CN01Qw1k2B1w1w1w1w1w1_!!2200708363772.jpg",
					"https://img.alicdn.com/imgextra/i3/2200708363772/O1CN01Qw1k2B1w1w1w1w1w1_!!2200708363772.jpg",
				],
				// colors: ["黑色", "白色", "棕色"],
				// sizes: [36, 37, 38, 39, 40, 41, 42],
				// selectedColor: "棕色",
				// selectedSize: 39,

				specData: {
					colorOptions: [], // 颜色选项
					sizeOptions: [], // 尺码选项
					selectedColor: null, // 选中的颜色
					selectedSize: null // 选中的尺码
				},


				currentIndex: 0,
				initialMediaIndex: 0, // 从动态列表点击图片进入时，默认选中的媒体下标
				swiperRenderKey: 0, // 强制重建轮播，确保 H5 端 current 以初始值生效
				scrollLeft: 0,
				goodsData: {
					id: null,
					name: '',
					price: 0,
					originalPrice: 0,
					sales: 0,
					stock: 0,
					isCollection: false,
					selectedColor: null,
					selectedSize: null,
					images: [],
					tags: [],
					specDetailList: null,
					shop: {},
					detail: '',
					description: ''
				},
				recommendGoods: [],
				addressList: [],
				selectedSpecs: [],
				selectedSpecsObj: {},
				selectedAddressId: null,
				userAddress: null,
				quantity: 1,
				shareData: {},
				uploadsrc: uploadUrl,
				showSharePopup: false,
				currentShareItem: null,
				shareImageUrl: '',
				isGeneratingShareImage: false,
				shopUserInfo: {},
				shopUserInfoLoaded: false,
				showExtraPrices: false,
				detailImageList: [],
				isSubscribedNewProduct: false,
				newProductTmplId: '',
				isDescExpanded: false,
				fromShare: false,
				collectionPending: false,
				shareShopLink: '',
				// 定位弹窗分享区统计：复用 index 页 /user/statistics + /user/shop/visit-count
				timelineShareStats: { newCount: 0, hotCount: 0 },
				timelineStatsLoading: false,
				autoFollowHandled: false,
				showLoginGuide: false,
				loginGuideTitle: '请先登录',
				loginGuideDesc: '登录后即可继续操作',
				// 需求11.1-26：访客按钮登录模式（来自 /public/shop/{shopLink} 响应）
				// 1=需要登录（默认，老行为），2=跳转小程序对应界面；字段缺失时保持 1，不影响老逻辑
				buttonLoginMode: 1,
				buttonJumpAppId: '',
				buttonJumpPaths: {},
				buttonLoginConfigLoaded: false,
				showProductVideoPlayer: false,
                showProductVideoActions: true,
                isSearchingCurrentVideo: false,
                isProductVideoMuted: false,
                failedVideoPosters: {},
                videoPosterSizes: {},
                videoPosterRequests: {},
                productVideoFullscreenTimer: null,
                productVideoOriginState: null,
                productVideoInitialTime: 0,
                productVideoPositionPending: false,
                productVideoReady: false,
                productVideoRestoreApplied: false,
                productVideoWantsPlaying: false,
                inlineVideoRestoreStates: {},
                productVideoPageHidden: false,
				isDownloadingCurrentVideo: false,
				productVideoLoading: createVideoLoadingState(),
				productVideoSession: 0,
				videoLoadingTimers: {},
				activeVideoMedia: {},
				videoCurrentTime: 0,
				videoDuration: 0,
				isProductVideoPlaying: false,
				isPlayerLandscape: false,
				videoNaturalW: 0,
				videoNaturalH: 0,
				activeSwiperVideoIndex: -1,
				productDetailScrollTop: 0,
				swiperVideoStates: {},
				showVideoPlayControl: false,
				videoControlTimer: null,
				swiperMainSizePx: 0,
				_swiperResizeHandler: null,
			};
		},
        watch: {
            productMediaList: {
                immediate: true,
                handler(list) { (list || []).filter(media => media.fileType === 'video').forEach(media => this.prepareVideoPoster(media)); }
            },
			showSharePopup: {
				handler(val) {
					if (val) {
						this.hideBottomBar();
					} else {
						this.showBottomBar();
						this.currentShareItem = null;
					}
				}
			}
		},
        computed: {
            productVideoElementId() { return `product-fullscreen-video-${this.productVideoSession}-${this.productVideoLoading.attempt}`; },
			useInlineVideoBack() {
				// 微信视频需要原生覆盖层承接返回，首屏只显示这一处，位置与页面导航一致。
				// #ifdef MP-WEIXIN
				const media = (this.productMediaList || [])[this.currentIndex];
				return !this.isProductDetailStyle2 && this.productDetailScrollTop <= 0 &&
					!!(media && media.fileType === 'video' && this.shouldMountSwiperVideo(this.currentIndex));
				// #endif
				// #ifndef MP-WEIXIN
				return false;
				// #endif
			},
			shouldCoverProductVideo() {
				return shouldCoverVideo(this.productVideoLoading);
			},
            marketingHasFlashPrice(){return Boolean(this.marketingDetailFlash && Object.prototype.hasOwnProperty.call(this.marketingFlashContext.prices,String(this.goodsData.id)));},
            marketingDetailFlash(){return (this.marketingFlashContext.offers||[]).find(a=>a.category==='SECKILL' && a.status==='ONGOING')||null;},
			isProductDetailStyle2() {
				return this.productDetailStyle === 'style2';
			},
			// 与详情图片左上角导航使用同一套胶囊位置和尺寸，切换到视频时不会发生偏移。
			// 注意：必须返回 CSS 字符串。cover-view 上用对象绑定 :style 会被序列化成 "[object Object]"，
			// 导致 left/top 不生效，返回按钮被顶到屏幕底部。
			productVideoActionTopStyle() {
                const top = this.isPlayerLandscape ? 16 : Number(this.statusBarHeight || statusBarHeight) + Number(this.navbarPaddingY || navbarPaddingY);
                return `top:${top}px;`;
            },
            productVideoBackButtonStyle() {
				const size = Number(this.capsuleHeight || capsuleHeight) || 32;
                if (this.isPlayerLandscape) return `left:16px;top:16px;width:${size}px;height:${size}px;`;
				const top = Number(this.statusBarHeight || statusBarHeight) +
					Number(this.navbarPaddingY || navbarPaddingY);
				return `left:30rpx;top:${top}px;width:${size}px;height:${size}px;`;
			},
			feedContentStyle() {
				const top = Number(this.statusBarHeight || statusBarHeight) + Number(this.capsuleHeight || capsuleHeight) +
					Number(this.navbarPaddingY || navbarPaddingY) * 2 + 12;
				return `padding-top:${top}px;`;
			},
			feedTitleText() {
				const name = this.cleanFeedText(this.goodsData && this.goodsData.name);
				const description = this.cleanFeedText(this.goodsData && this.goodsData.description);
				return name && description && name !== description ? name : '';
			},
			feedCopyText() {
				const description = this.cleanFeedText(this.goodsData && this.goodsData.description);
				const name = this.cleanFeedText(this.goodsData && this.goodsData.name);
				return description || name;
			},
			feedCopyCanExpand() {
				const copy = [this.feedTitleText, this.feedCopyText].filter(Boolean).join('\n');
				const explicitLines = (copy.match(/\n/g) || []).length + 1;
				return copy.length > 110 || explicitLines > 6;
			},
			feedMediaGridClass() {
				const count = this.productMediaList.length;
				if (count === 1) return 'feed-media-grid--single';
				if (count === 2 || count === 4) return 'feed-media-grid--two';
				return 'feed-media-grid--three';
			},
			// 已下架：动态详情中上架操作后 status 置 1，下架后置 2
			isProductOffShelf() {
				const status = this.goodsData ? this.goodsData.status : null;
				return status === 2 || status === '2';
			},
			feedProductCover() {
				const media = this.productMediaList[0];
				if (!media) return '';
				return media.fileType === 'video'
					? this.getVideoPosterUrl(media)
					: this.getDetailThumbUrl(media.fileUrl);
			},
			feedProductAttributes() {
				const goods = this.goodsData || {};
				const attributes = [];
                if (goods.searchCode) attributes.push({key:'searchCode',text:'搜索码 '+goods.searchCode});
				const seen = {};
				const ignored = ['null', 'undefined', '默认', '默认规格', '默认颜色', '默认分类', '无', '暂无', '未分类', '请选择'];
				const addAttribute = (key, label, value) => {
					const valueText = String(value == null ? '' : value).replace(/[\u200B-\u200D\uFEFF]/g, '').trim();
					if (!valueText || valueText === '-' || ignored.includes(valueText)) return;
					const text = label ? `${label} ${valueText}` : valueText;
					if (seen[text]) return;
					seen[text] = true;
					attributes.push({ key, text });
				};
				const categoryItems = [...parseSpec(goods.categoryList), ...parseSpec(goods.tags)];
				categoryItems.forEach((category, index) => {
					const value = category && typeof category === 'object'
						? (category.categoryName || category.name || category.title || category.label)
						: category;
					addAttribute(`category-${index}`, '', value);
				});
				const selectedSpec = this.getSelectedSpecValues(goods.specList, 'spec');
				const selectedColor = this.getSelectedSpecValues(goods.specList, 'color');
				addAttribute('spec', '规格', selectedSpec === '-' ? this.specData.selectedSize : selectedSpec);
				addAttribute('color', '颜色', selectedColor === '-' ? this.specData.selectedColor : selectedColor);
				addAttribute('productCode', '货号', goods.productCode || goods.product_code || goods.skuCode || goods.sku_code);
				addAttribute('barcode', '条形码', goods.barcode);
				addAttribute('remark', '备注', this.getVisibleRemarkValue());
				return attributes.slice(0, 8);
			},
			hasExtraProductPrices() {
				return this.hasPrice(this.getVisibleExtraPriceValue('price2')) || this.hasPrice(this.getVisibleExtraPriceValue('price3')) || this.hasPrice(this.getVisibleExtraPriceValue('price4'));
			},
			defaultAvatarUrl() {
				return 'https://qaw.wwyxc.xyz/api/files/images/public/avatar.png';
			},
			guestShopMode() {
				return this.fromShare && isGuestShopMode();
			},
			shopAvatar() {
				const goods = this.goodsData || {};
				const shopUser = this.shopUserInfo || {};
				console.log('[店铺头像] goodsData keys:', Object.keys(goods));
				console.log('[店铺头像] sellerAvatar:', goods.sellerAvatar);
				console.log('[店铺头像] seller:', goods.seller);
				console.log('[店铺头像] user:', goods.user);
				console.log('[店铺头像] shop:', goods.shop);
				console.log('[店铺头像] shopUserInfo:', shopUser);

				let avatarUrl = '';
				// 优先使用商品数据中的字段
				if (goods.sellerAvatar) {
					avatarUrl = goods.sellerAvatar;
				} else if (goods.seller && goods.seller.avatar) {
					avatarUrl = goods.seller.avatar;
				} else if (goods.user && goods.user.avatar) {
					avatarUrl = goods.user.avatar;
				} else if (goods.shop && goods.shop.avatar) {
					avatarUrl = goods.shop.avatar;
				} else if (goods.ownerAvatar) {
					avatarUrl = goods.ownerAvatar;
				} else if (goods.shopLogo) {
					avatarUrl = goods.shopLogo;
				}

				// 如果没有，使用通过API加载的用户信息
				if (!avatarUrl && shopUser.avatar) {
					avatarUrl = shopUser.avatar;
				} else if (!avatarUrl && shopUser.avatarUrl) {
					avatarUrl = shopUser.avatarUrl;
				} else if (!avatarUrl && shopUser.userAvatar) {
					avatarUrl = shopUser.userAvatar;
				}

				console.log('[店铺头像] 最终avatarUrl:', avatarUrl);

				if (!avatarUrl) {
					return '';
				}

				if (avatarUrl.startsWith('http://') || avatarUrl.startsWith('https://')) {
					return avatarUrl;
				}

				return this.getImageUrl(avatarUrl);
			},
			hasShopAvatar() {
				const goods = this.goodsData || {};
				const shopUser = this.shopUserInfo || {};
				let hasAvatar = false;
				if (goods.sellerAvatar) hasAvatar = true;
				else if (goods.seller && goods.seller.avatar) hasAvatar = true;
				else if (goods.user && goods.user.avatar) hasAvatar = true;
				else if (goods.shop && goods.shop.avatar) hasAvatar = true;
				else if (goods.ownerAvatar) hasAvatar = true;
				else if (goods.shopLogo) hasAvatar = true;
				else if (shopUser.avatar) hasAvatar = true;
				else if (shopUser.avatarUrl) hasAvatar = true;
				else if (shopUser.userAvatar) hasAvatar = true;
				return hasAvatar;
			},
			shopNickname() {
				const goods = this.goodsData || {};
				const shopUser = this.shopUserInfo || {};

				let nickname = '';

				if (shopUser.nickname) nickname = shopUser.nickname;
				else if (shopUser.userNickname) nickname = shopUser.userNickname;
				else if (shopUser.name) nickname = shopUser.name;
				else if (goods.ownerNickname) nickname = goods.ownerNickname;
				else if (goods.shopName) nickname = goods.shopName;
				else if (goods.sellerNickname) nickname = goods.sellerNickname;
				else if (goods.seller && goods.seller.nickname) nickname = goods.seller.nickname;
				else if (goods.user && goods.user.nickname) nickname = goods.user.nickname;
				else if (goods.shop && goods.shop.name) nickname = goods.shop.name;
				else nickname = '店铺';

				const chineseCharCount = (nickname.match(/[\u4e00-\u9fa5]/g) || []).length;
				if (chineseCharCount > 7) {
					let count = 0;
					let endIndex = 0;
					for (let i = 0; i < nickname.length; i++) {
						const char = nickname[i];
						if (/[\u4e00-\u9fa5]/.test(char)) {
							count++;
						}
						if (count >= 7) {
							endIndex = i + 1;
							break;
						}
					}
					return nickname.substring(0, endIndex) + '...';
				}

				return nickname;
			},
			selectedAddress() {
				const address = this.addressList.find(
					(item) => item.id === this.selectedAddressId
				);
				if (!address) return "";
				return `${address.province}${address.city}${address.district}${address.detail}`;
			},
			displayPriceText() {
				const currentUserId = getCurrentUserId();
				const ownerUserId = this.goodsData && this.goodsData.createUserId;
				return getDisplayPriceText(this.goodsData || {}, {
					respectVisibility: true,
					currentUserId,
					ownerUserId
				});
			},
			isDescriptionVisible() {
				if (!this.goodsData || !this.goodsData.description) return false;
				const currentUserId = getCurrentUserId();
				const ownerUserId = this.goodsData.createUserId || this.goodsData.ownerId;
				const vis = resolveRemarkVisibility(this.goodsData, currentUserId, ownerUserId);
				return vis.visible;
			},
			videoProgressPercent() {
				if (!this.videoDuration) return 0;
				return Math.min(100, Math.max(0, (this.videoCurrentTime / this.videoDuration) * 100));
			},
			isProductCollected() {
				const product = this.goodsData || {};
				const keys = ['isCollection', 'isCollected', 'collected'];
				for (let i = 0; i < keys.length; i++) {
					const key = keys[i];
					if (!Object.prototype.hasOwnProperty.call(product, key)) continue;
					const value = product[key];
					return value === true || value === 1 || value === '1' || value === 'true';
				}
				return false;
			},
			showInquiryTransferBar() {
				return !this.showPurchaseActions;
			},
			// 风格1、风格2底部购买/购物车：复用店主视角。接口已按发布者价格给出 purchaseActionsVisible。
			showPurchaseActions() {
				const goods = this.goodsData || {};
				if (typeof goods.purchaseActionsVisible === 'boolean') {
					return goods.purchaseActionsVisible;
				}
				const ownerUserId = goods.createUserId || goods.ownerId;
				const priceText = getDisplayPriceText(goods, {
					respectVisibility: false,
					currentUserId: ownerUserId,
					ownerUserId
				});
				const priceNumber = parseFirstNumber(priceText);
				return priceNumber !== null && priceNumber > 0;
			},
			showInquiryActions() {
				return !this.showPurchaseActions;
			},
			currentIndexWatch() {
				return this.currentIndex;
			},
			swiperMainStyle() {
				// #ifndef H5
				return 'width:750rpx;height:750rpx;';
				// #endif
				// #ifdef H5
				const size = this.swiperMainSizePx || this.getSwiperMainSizePx();
				const px = size > 0 ? size : 0;
				return `width:${px}px;height:${px}px;`;
				// #endif
			}
		},
		mounted() {
			// #ifdef H5
			this.updateSwiperMainSize();
			this._swiperResizeHandler = () => {
				this.updateSwiperMainSize();
			};
			if (typeof window !== 'undefined' && window.addEventListener) {
				window.addEventListener('resize', this._swiperResizeHandler);
			}
			// #endif
		},
		onShow() {
            this.productVideoPageHidden = false;
			// 商品详情风格已在 loadProductData 中 await 确定（首次渲染即为最终风格），
			// 不在 onShow 重复拉取，避免页面从后台回前台时因风格跳变而闪烁
			// 注意：不在onShow中加载默认地址，避免覆盖用户从地址列表页选择的地址
			// 默认地址加载已移至onLoad，仅在页面初次加载时执行一次
			if (this.goodsData && this.goodsData.createUserId) {
				this.processAutoFollow(this.goodsData.createUserId);
			}
		},
		onUnload() {
            this.productVideoPageHidden = true;
            this.clearProductVideoFullscreenTimer();
			this.showProductVideoPlayer = false;
			this.clearAllVideoLoadingTimers();
			this.clearVideoControlTimer();
			// 离开页面时必须恢复TabBar，避免hideTabBar状态污染全局导致TabBar页白屏/死屏
			this.showBottomBar();
			this.showSharePopup = false;
			this.showContactInfo = false;
			this.showContactAction = false;
			uni.$off('addressSelected', this.onAddressSelected);
			// #ifdef H5
			if (typeof window !== 'undefined' && this._swiperResizeHandler && window.removeEventListener) {
				window.removeEventListener('resize', this._swiperResizeHandler);
			}
			this._swiperResizeHandler = null;
			// #endif
		},
		onHide() {
            this.isProductVideoPlaying = false;
            this.productVideoWantsPlaying = false;
            Object.keys(this.inlineVideoRestoreStates || {}).forEach(index => {
                this.$set(this.inlineVideoRestoreStates, index, { ...this.inlineVideoRestoreStates[index], wantsPlaying: false });
            });
            this.productVideoPageHidden = true;
            this.clearProductVideoFullscreenTimer();
			this.clearAllVideoLoadingTimers();
			this.pauseSwiperVideo(this.currentIndex);
			if (this.showProductVideoPlayer) {
				try { this.getProductVideoContext().pause(); } catch (error) {}
				this.advanceProductVideoLoading('pause');
			}
		},
		methods: {
			async searchSimilarProduct() {
				const media = this.productMediaList || [];
				const images = media.filter(x => x.fileType !== 'video' && x.fileUrl).map(x => this.getImageUrl(x.fileUrl));
				if (!images.length) { uni.showToast({title:'当前商品暂无可搜索图片',icon:'none'}); return; }
				let index = 0;
				if (images.length > 1) index = await new Promise(resolve => uni.showActionSheet({itemList:images.slice(0,6).map((x,i)=>'用第'+(i+1)+'张图片搜索'),success:r=>resolve(r.tapIndex),fail:()=>resolve(-1)}));
				if (index < 0) return;
				return searchProductByImage(this, images[index], {ensureAccess:()=>this.ensureProductVideoImageSearchAccess()});
			},
			toggleProductDetailStyle(persistToServer) {
				const nextStyle = this.isProductDetailStyle2
					? PRODUCT_DETAIL_STYLE_CLASSIC
					: PRODUCT_DETAIL_STYLE_FEED;
				this.applyProductDetailStyle(nextStyle, {
					persist: !!(persistToServer && this.isOwnProduct),
					showToast: true
				});
			},
			// 动态详情中间购买小图：仅当前页切到风格1，不改已保存风格、不提示
			openClassicDetailFromSummary() {
				this.applyProductDetailStyle(PRODUCT_DETAIL_STYLE_CLASSIC, { persist: false, showToast: false });
			},
			applyProductDetailStyle(style, options) {
				const nextStyle = normalizeProductDetailStyle(style);
				const persist = !!(options && options.persist);
				const showToast = !!(options && options.showToast);
				this.productDetailStyle = nextStyle;
				if (persist) {
					saveProductDetailStyle(nextStyle);
					this.saveProductDetailStyleToServer(nextStyle);
				}
				this.$nextTick(() => {
					if (!this.isProductDetailStyle2) this.updateSwiperMainSize();
				});
				if (showToast) {
					uni.showToast({
						title: nextStyle === PRODUCT_DETAIL_STYLE_FEED ? '已切换到动态风格' : '已切换到经典风格',
						icon: 'none',
						duration: 1200
					});
				}
			},
			// 详情页风格兜底（商品详情接口未返回 goodDetailStyle 时使用）：
			// 自己商品：读取本地缓存；他人商品：固定经典风格(style1)
			resolveProductDetailStyle(isOwn) {
				if (!isOwn) return PRODUCT_DETAIL_STYLE_CLASSIC;
				return readProductDetailStyle();
			},
			async saveProductDetailStyleToServer(style) {
				if (!this.isOwnProduct) return;
				const requestVersion = ++this.productDetailStyleRequestVersion;
				try {
					const res = await this.$post('/user/good-detail-style', {
						style: normalizeProductDetailStyle(style),
					});
					if (!res || res.success === false || res.code >= 400) {
						throw new Error((res && res.message) || '保存商品详情风格失败');
					}
				} catch (error) {
					// 只提示云端同步失败，当前已选风格仍由本地缓存保持，避免用户操作被回滚
					if (requestVersion === this.productDetailStyleRequestVersion) {
						console.warn('保存商品详情风格失败:', error);
						uni.showToast({ title: '风格已切换，云端保存失败', icon: 'none' });
					}
				}
			},
			handleFeedMediaTap(index) {
				const media = this.productMediaList[index];
				if (!media) return;
				if (media.fileType === 'video') {
					this.previewMediaItem(media, index);
					return;
				}
				this.previewSwiperImage(index);
			},
			getProductOwnerId(item) {
				const product = item || this.goodsData || {};
				const candidates = [
					product.createUserId,
					product.createUserID,
					product.userId,
					product.ownerId,
					product.shopUserId,
					product.sellerId
				];
				for (let i = 0; i < candidates.length; i++) {
					const value = candidates[i];
					if (value !== undefined && value !== null && String(value).trim()) {
						return String(value).trim();
					}
				}
				return '';
			},
			isPrivateProduct(product) {
				if (!product) return false;
				if (product.isPrivate === true || product.private === true) return true;
				const candidates = [
					product.viewer,
					product.visibility,
					product.visibilityType,
					product.privateType,
					product.isPrivate,
					product.private
				];
				return candidates.some(value => {
					if (value === true || Number(value) === 1) return true;
					const normalized = String(value == null ? '' : value).trim().toLowerCase();
					return ['1', 'private', 'private_only', 'only_self', 'self', '仅自己可见', '私密'].includes(normalized);
				});
			},
			isCurrentUserProduct(product) {
				const ownerId = this.getProductOwnerId(product);
				const currentUserId = getCurrentUserId();
				return !!(ownerId && currentUserId && String(ownerId) === String(currentUserId));
			},
			isPrivateAccessResponse(response) {
				if (!response) return false;
				const code = Number(response.code || response.status || (response.data && response.data.code));
				if ([401, 403, 4041, 4031].includes(code)) return true;
				const message = String(response.message || response.msg || response.error || '').toLowerCase();
				return message.includes('私密') || message.includes('无权') || message.includes('不可见') || message.includes('permission');
			},
			showPrivateProductBlocked() {
				this.clearAllVideoLoadingTimers();
				this.privateAccessDenied = true;
				this.showProductVideoPlayer = false;
				this.activeVideoMedia = {};
				this.productMediaList = [];
				this.newimageList = [];
				this.newvideoList = [];
			},
			getProductTimelineContext() {
				const product = this.goodsData || {};
				const ownerUserId = this.getProductOwnerId(product);
				const currentUserId = getCurrentUserId();
				const isTimelineOwner = this.isOwnProduct === true || !!(
					ownerUserId && currentUserId && String(ownerUserId) === String(currentUserId)
				);
				return buildLocatorContext(product, {
					ownerUserId,
					shopLink: this.getEffectiveShareShopLink(),
					shopAvatar: this.shopAvatar,
					shopName: this.shopNickname,
					source: 'detail-style-1',
					isOwner: isTimelineOwner,
					initialProducts: [product]
				});
			},
			canOpenProductTimeline() {
				return !!this.getProductTimelineContext();
			},
			openProductTimeline() {
				this.loadTimelineShareStats();
				const context = this.getProductTimelineContext();
				if (!context || !this.$refs.productTimelineLocator) {
					uni.showToast({ title: '商品信息不完整，请刷新后重试', icon: 'none' });
					return;
				}
				this.$refs.productTimelineLocator.open(context);
			},
			// 复用 index 页统计接口（/user/statistics 的 productsCount + /user/shop/visit-count）
			loadTimelineShareStats() {
				if (this.timelineStatsLoading) return;
				this.timelineStatsLoading = true;
				const ownerId = this.getProductOwnerId(this.goodsData);
				const requests = [];
				if (ownerId) {
					requests.push(this.$get('/user/statistics', { userId: ownerId }, { showLoading: false, showError: false }).catch(() => null));
				}
				if (uni.getStorageSync('token')) {
					requests.push(this.$get('/user/shop/visit-count', {}, { showLoading: false, showError: false }).catch(() => null));
				}
				if (!requests.length) return;
				Promise.all(requests).then((results) => {
					const stats = results && results[0];
					if (stats && stats.code === 200 && stats.data) {
						this.timelineShareStats.newCount = Number(stats.data.productsCount) || 0;
					}
					const visit = results && results[requests.length - 1];
					if (visit && visit.code === 200) {
						this.timelineShareStats.hotCount = Number(visit.data) || 0;
					}
				}).finally(() => {
					this.timelineStatsLoading = false;
				});
			},
			openProductSource() {
				// TODO: 跳转到商品来源页
				uni.showToast({ title: '来源', icon: 'none' });
			},
			formatProductPublishTime(item) {
				// 列表默认按更新时间排序：详情页元信息时间与排序键同源，优先展示更新时间
				// （编辑/刷新后更新时间变化，这里必须跟着变）；老数据缺 updateTime 回落发布时间
				const timestamp = resolveProductUpdateTimestamp(item);
				return timestamp.date ? formatRelativeTimePrecise(timestamp.raw || timestamp.date) : '';
			},
			handleTimelineProductTap(item) {
				if (this.$refs.productTimelineLocator) this.$refs.productTimelineLocator.close();
				const productId = getProductId(item);
				if (!productId) return;
				if (String(productId) === String(getProductId(this.goodsData))) return;
				const ownerUserId = this.getProductOwnerId(item);
				const shareShopLink = this.getEffectiveShareShopLink();
				const url = this.fromShare || shareShopLink
					? buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
						id: productId,
						userId: ownerUserId,
						shopUserId: ownerUserId,
						shopLink: shareShopLink
					})
					: `/subpages/shop/productDetail/productDetail?id=${encodeURIComponent(productId)}`;
				// 需求 8：时间线里的其他商品同样属于“商品详情”入口，必须先走访客门控；
				// 模式2 用带商品 id 的完整 URL，避免目标小程序落到没有参数的详情页。
				if (!this.ensureLoginForGuest('product_detail', { pathOverride: url })) return;
				uni.navigateTo({ url });
			},
			handleTimelineOwnerAction(payload) {
				const action = payload && payload.action;
				const item = payload && payload.item;
				if (!action || !item) return;
				if (action === 'edit') this.handleTimelineItemEdit(item);
				else if (action === 'delete') this.handleOwnerDelete(item);
				else if (action === 'pin') this.handleOwnerSticky(item);
				else if (action === 'takeoff') this.handleOwnerTakeOff(item);
				else if (action === 'takeon') this.handleOwnerTakeOn(item);
				else if (action === 'refresh') this.handleOwnerRefresh(item);
				else if (action === 'download') this.downloadAllImages(item);
				else if (action === 'share') this.handleQuickShare(item);
				else if (action === 'buy') this.handleTimelineItemBuy(item);
				else if (action === 'cart') this.handleTimelineItemCart(item);
			},
			handleTimelineVisitorAction(payload) {
				const action = payload && payload.action;
				const item = payload && payload.item;
				if (!action || !item) return;
				if (action === 'download') this.downloadAllImages(item);
				else if (action === 'transfer') this.handleTimelineItemTransfer(item);
				else if (action === 'share') this.handleQuickShare(item);
				else if (action === 'buy') this.handleTimelineItemBuy(item);
				else if (action === 'cart') this.handleTimelineItemCart(item);
			},
			handleTimelineItemEdit(item) {
				const productId = getProductId(item);
				if (!productId) return;
				uni.navigateTo({
					url: `/subpages/shop/addProduct/addProduct?id=${encodeURIComponent(productId)}&from=shopHome`
				});
			},
			handleTimelineItemTransfer(item) {
				const productId = getProductId(item);
				if (!productId) return;
				// 需求 8：时间线“一键转存”也要先走访客门控，不能绕过店铺级模式配置；
				// transferProduct 页面读取的是 transferId，这里同步改成该参数名。
				const transferUrl = `/subpages/shop/transferProduct/transferProduct?transferId=${encodeURIComponent(productId)}`;
				if (!this.ensureLoginForGuest('transfer', { pathOverride: transferUrl })) return;
				uni.navigateTo({
					url: transferUrl
				});
			},
			handleTimelineItemBuy(item) {
				this.handleTimelineCommerce(item, 'buy');
			},
			handleTimelineItemCart(item) {
				this.handleTimelineCommerce(item, 'cart');
			},
			handleTimelineCommerce(item, mode) {
				const productId = getProductId(item);
				if (!productId) return;
				if (String(productId) === String(getProductId(this.goodsData))) {
					if (mode === 'cart') this.addToCart();
					else this.buyNow();
					return;
				}
				this.handleTimelineProductTap(item);
			},
			getOwnerProductActionId() {
				const product = this.goodsData || {};
				const productId = product.id || product.productId || this.id;
				if (productId !== undefined && productId !== null && String(productId).trim()) {
					return String(productId).trim();
				}
				uni.showToast({
					title: '商品信息异常，请刷新后重试',
					icon: 'none'
				});
				return '';
			},
			recordShopProductDeletion(productId) {
				const id = productId === undefined || productId === null ? '' : String(productId);
				if (!id) return;
				// 同步通知定位弹窗：该商品已删除，弹窗里原地移除（弹窗不关闭、不重排）
				uni.$emit('SHOP_PRODUCT_CHANGED', { type: 'delete', productId: id });
				const key = '__shop_product_change__';
				try {
					const pending = uni.getStorageSync(key);
					const pendingIds = pending && pending.type === 'delete'
						? (Array.isArray(pending.productIds) ? pending.productIds : [pending.productId])
						: [];
					const productIds = pendingIds
						.concat(id)
						.filter(value => value !== undefined && value !== null && String(value))
						.map(value => String(value))
						.filter((value, index, list) => list.indexOf(value) === index);
					uni.setStorageSync(key, {
						type: 'delete',
						productId: id,
						productIds,
						userId: this.getProductOwnerId(this.goodsData) || '',
						updatedAt: Date.now()
					});
				} catch (error) {
					console.warn('[商品详情] 记录删除状态失败', error);
				}
			},
			handleOwnerEdit() {
				const productId = this.getOwnerProductActionId();
				if (!productId) return;
				uni.navigateTo({
					url: `/subpages/shop/addProduct/addProduct?id=${productId}&from=shopHome`
				});
			},
			handleOwnerDelete() {
				const productId = this.getOwnerProductActionId();
				if (!productId) return;
				uni.showModal({
					title: '提示',
					content: '确定要删除该商品吗？',
					success: async (modalResult) => {
						if (!modalResult.confirm) return;
						try {
							const result = await this.$post(`/product/delete/${productId}`, {}, {
								showLoading: false
							});
							if (result && result.success) {
								this.recordShopProductDeletion(productId);
								uni.showToast({ title: result.message || '删除成功', icon: 'success' });
								setTimeout(() => this.onBackClick(), 500);
								return;
							}
							uni.showToast({ title: (result && result.message) || '删除失败', icon: 'none' });
						} catch (error) {
							console.error('[商品详情] 删除失败', error);
							uni.showToast({ title: '删除失败，请稍后重试', icon: 'none' });
						}
					}
				});
			},
			// 置顶/取顶会改变店铺列表排序，返回店铺页时 onShow 只会读这份记录，
			// 必须写盘通知店铺页刷新，否则返回的列表仍是操作前的置顶状态与顺序。
			recordShopProductPin(productId, isPinned) {
				const id = productId === undefined || productId === null ? '' : String(productId);
				if (!id) return;
				// 同步通知定位弹窗：置顶状态变了，按钮文案就地切换（置顶 ↔ 取顶）
				uni.$emit('SHOP_PRODUCT_CHANGED', {
					type: 'patch',
					productId: id,
					patch: { isPinned: isPinned === 1 ? 1 : 0 }
				});
				try {
					uni.setStorageSync('__shop_product_change__', {
						type: 'pin',
						productId: id,
						isPinned: isPinned === 1 ? 1 : 0,
						userId: this.getProductOwnerId(this.goodsData) || '',
						updatedAt: Date.now()
					});
				} catch (error) {
					console.warn('[商品详情] 记录置顶状态失败', error);
				}
			},
			async handleOwnerSticky() {
				const productId = this.getOwnerProductActionId();
				if (!productId) return;
				if (!this._pinFlight) this._pinFlight = createSingleFlight();
				// 后端 /pin 是 toggle 语义：连点会把状态来回切，且提示按点击瞬间的快照算，
				// 快照过期后就会冒出与实际不符的"取顶成功"。同一商品在途的请求直接忽略。
				await this._pinFlight(productId, async () => {
					const wasPinned = this.goodsData && this.goodsData.isPinned == 1;
					try {
						const result = await this.$post(`/product/${productId}/pin`, {}, { showLoading: false });
						if (result && result.success) {
							// 以服务端回写的真实状态为准，避免连点后本地快照过期造成状态/提示错位
							const nextPinned = resolvePinnedState(result, wasPinned ? 0 : 1);
							this.$set(this.goodsData, 'isPinned', nextPinned);
							this.recordShopProductPin(productId, nextPinned);
							uni.showToast({ title: nextPinned === 1 ? '置顶成功' : '取顶成功', icon: 'success' });
							return;
						}
						uni.showToast({
							title: (result && result.message) || (wasPinned ? '取顶失败' : '置顶失败'),
							icon: 'none'
						});
					} catch (error) {
						console.error('[商品详情] 置顶操作失败', error);
						uni.showToast({ title: '操作失败，请稍后重试', icon: 'none' });
					}
				});
			},
			handleOwnerTakeOff() {
				this.confirmOwnerPublishAction({
					endpoint: 'unpublish',
					content: '确定要下架该商品吗？',
					nextStatus: 2,
					successText: '下架成功',
					failureText: '下架失败'
				});
			},
			handleOwnerTakeOn() {
				this.confirmOwnerPublishAction({
					endpoint: 'publish',
					content: '确定要上架该商品吗？',
					nextStatus: 1,
					successText: '上架成功',
					failureText: '上架失败'
				});
			},
			confirmOwnerPublishAction(options) {
				const productId = this.getOwnerProductActionId();
				if (!productId) return;
				uni.showModal({
					title: '提示',
					content: options.content,
					success: async (modalResult) => {
						if (!modalResult.confirm) return;
						try {
							const result = await this.$post(`/product/${productId}/${options.endpoint}`, {}, {
								showLoading: false
							});
							if (result && result.success) {
								this.$set(this.goodsData, 'status', options.nextStatus);
								// 同步通知定位弹窗：上下架状态变了，按钮文案就地切换（下架 ↔ 上架）
								uni.$emit('SHOP_PRODUCT_CHANGED', {
									type: 'patch',
									productId,
									patch: { status: options.nextStatus }
								});
								uni.showToast({ title: result.message || options.successText, icon: 'success' });
								return;
							}
							uni.showToast({ title: (result && result.message) || options.failureText, icon: 'none' });
						} catch (error) {
							console.error(`[商品详情] ${options.failureText}`, error);
							uni.showToast({ title: `${options.failureText}，请稍后重试`, icon: 'none' });
						}
					}
				});
			},
			async handleOwnerRefresh() {
				const productId = this.getOwnerProductActionId();
				if (!productId) return;
				try {
					const result = await this.$post(`/product/${productId}/refresh`, {}, { showLoading: false });
					if (result && result.success) {
						const now = Date.now();
						this.$set(this.goodsData, 'updateTime', now);
						this.$set(this.goodsData, 'update_time', now);
						this.$set(this.goodsData, 'relaCreateTime', now);
						this.$set(this.goodsData, 'rela_create_time', now);
						uni.showToast({ title: result.message || '刷新成功', icon: 'success' });
						return;
					}
					uni.showToast({ title: (result && result.message) || '刷新失败', icon: 'none' });
				} catch (error) {
					console.error('[商品详情] 刷新失败', error);
					uni.showToast({ title: '刷新失败，请稍后重试', icon: 'none' });
				}
			},
			getSwiperMainSizePx() {
				try {
					const sys = uni.getSystemInfoSync() || {};
					return Math.max(0, Number(sys.windowWidth || sys.screenWidth || 375));
				} catch (e) {
					return 375;
				}
			},
			updateSwiperMainSize() {
				this.swiperMainSizePx = this.getSwiperMainSizePx();
			},
			copyDescription() {
				const text = this.goodsData.name || this.goodsData.description || '';
				if (!text) {
					uni.showToast({
						title: '无内容可复制',
						icon: 'none'
					});
					return;
				}
				uni.setClipboardData({
					data: text,
					success: () => {
						uni.showToast({
							title: '文案已复制',
							icon: 'success'
						});
					},
					fail: () => {
						uni.showToast({
							title: '复制失败',
							icon: 'none'
						});
					}
				});
			},

			toggleDescExpand() {
				this.isDescExpanded = !this.isDescExpanded;
			},

			// 加载店铺用户信息
			async loadShopUserInfo(userId, isOwn) {
				console.log('[店铺头像] loadShopUserInfo被调用, userId:', userId, 'isOwn:', isOwn);
				if (!userId) {
					console.log('[店铺头像] userId为空，跳过');
					return;
				}
				console.log('[店铺头像] 开始加载用户信息, userId:', userId);

				// 如果是自己的商品，尝试从本地存储获取用户信息
				if (isOwn) {
					const userInfo = uni.getStorageSync('userInfo');
					console.log('[店铺头像] 本地用户信息:', userInfo);
					if (userInfo) {
						const user = typeof userInfo === 'string' ? JSON.parse(userInfo) : userInfo;
						if (user.avatar || user.avatarUrl || user.userAvatar) {
							this.shopUserInfo = user;
							this.shopUserInfoLoaded = true;
							console.log('[店铺头像] 使用本地用户头像');
							return;
						}
					}
				}

				// 尝试从接口获取用户信息
				try {
					const res = await this.$get(`/user/profile/${userId}`, {}, {
						showLoading: false
					});
					console.log('[店铺头像] 接口返回:', res);
					if (res && res.code === 200 && res.data) {
						this.shopUserInfo = res.data;
						this.shopUserInfoLoaded = true;
						console.log('[店铺头像] 加载到用户信息:', res.data);
					} else {
						console.log('[店铺头像] 接口返回失败:', res);
					}
				} catch (e) {
					console.error('[店铺头像] 加载用户信息失败:', e);
				}
			},

			// 导航方法
			goToUser() {
				if (this.fromShare) {
					backToShareShopRoot({ redirect: false });
					return;
				}
				uni.navigateTo({
					url: `/subpages/user/user?userId=${this.goodsData.createUserId}`,
				});
			},
			async checkSubscriptionStatus() {
				if (this.isOwnProduct || !this.goodsData || !this.goodsData.createUserId) return;
				try {
					const res = await this.$get('/push/subscription/status', {
						shopUserId: this.goodsData.createUserId
					}, {
						showLoading: false
					});
					if (res && res.code === 200 && res.data) {
						this.isSubscribedNewProduct = !!res.data.subscribed;
					}
				} catch (e) {
					console.warn('获取订阅状态失败', e);
				}
				// 获取上新通知模板ID（用于wx.requestSubscribeMessage）
				if (!this.newProductTmplId) {
					try {
						const tmplRes = await this.$get('/push/subscription/template-id', {}, {
							showLoading: false
						});
						if (tmplRes && tmplRes.code === 200 && tmplRes.data) {
							this.newProductTmplId = tmplRes.data;
						}
					} catch (e) {
						console.warn('获取上新通知模板ID失败', e);
					}
				}
			},
			// 处理分享链接访问的自动关注逻辑
			isFollowedState(value) {
				if (value === true || value === 1 || value === '1' || value === 'true') return true;
				if (value === false || value === 0 || value === '0' || value === 'false' || value == null) return false;
				if (typeof value === 'object') {
					return !!(
						value.followed ||
						value.isFollowed ||
						value.follow ||
						value.following ||
						value.markContent
					);
				}
				return !!value;
			},
			async processAutoFollow(shopUserId) {
				if (!shopUserId || this.autoFollowHandled) return;
				if (!uni.getStorageSync('token')) {
					console.log('[自动关注] 跳过：未登录（商品详情落地）');
					return;
				}
				const currentUserId = getCurrentUserId();
				if (currentUserId && String(currentUserId) === String(shopUserId)) {
					console.log('[自动关注] 跳过：分享的是自己（商品详情落地）userId=' + shopUserId);
					return;
				}
				this.autoFollowHandled = true;
				try {
					// 检查是否已关注
					const checkRes = await this.$get(`/user/follow/check/${shopUserId}`, {}, { showLoading: false });
					if (checkRes && checkRes.success && !this.isFollowedState(checkRes.data)) {
						// 未关注，自动关注
						const followRes = await this.$post(`/user/follow/${shopUserId}/yes`, {}, { showLoading: false });
						if (followRes && followRes.success) {
							console.log('[自动关注] 成功：商品详情落地自动关注 userId=' + shopUserId);
						} else {
							console.warn('[自动关注] 失败：关注接口未返回成功（商品详情落地）userId=' + shopUserId, followRes);
						}
					} else {
						console.log('[自动关注] 无需关注：已经关注过（商品详情落地）userId=' + shopUserId);
					}
				} catch (e) {
					console.warn('[自动关注] 失败：请求异常（商品详情落地）userId=' + shopUserId, e);
				}
			},
			subscribeNewProduct() {
				const shopUserId = this.goodsData && this.goodsData.createUserId;
				if (!shopUserId) return;

				// #ifdef MP-WEIXIN
				const tmplId = this.newProductTmplId;
				if (!tmplId) {
					// 模板ID未获取到，直接走订阅/取消逻辑
					this.doSubscribe(shopUserId, 1);
					return;
				}
				wx.requestSubscribeMessage({
					tmplIds: [tmplId],
					success: (subRes) => {
						let acceptCount = 0;
						Object.keys(subRes).forEach(key => {
							if (subRes[key] === 'accept') acceptCount++;
						});
						this.doSubscribe(shopUserId, Math.max(acceptCount, 1));
					},
					fail: () => {
						this.doSubscribe(shopUserId, 1);
					}
				});
				// #endif
				// #ifndef MP-WEIXIN
				this.doSubscribe(shopUserId, 1);
				// #endif
			},
			async doSubscribe(shopUserId, count) {
				try {
					if (this.isSubscribedNewProduct) {
						// 后端 NewProductSubscriptionController: @PostMapping("/unsubscribe/{shopUserId}")
						// shopUserId 必须走【路径段】。原写法放在第三个参数 options.params 里，
						// 而 utils/http.js 的 uni.request 封装根本不识别 params 选项 → 实际一个参数都没发出去（404）。
						await this.$post(`/push/subscription/unsubscribe/${shopUserId}`, {});
						this.isSubscribedNewProduct = false;
						uni.showToast({
							title: '已取消订阅',
							icon: 'none'
						});
					} else {
						// 同上：@PostMapping("/subscribe/{shopUserId}")，无请求体字段
						await this.$post(`/push/subscription/subscribe/${shopUserId}`, {});
						// 后端 subscribe() 对新订阅记录把 remain_count 置 0（NewProductSubscriptionServiceImpl:45），
						// 而推送时只取 remain_count > 0 的订阅者（getActiveSubscriberIds:96 / PushNotificationServiceImpl:304）
						// ⇒ 必须把本次微信订阅授权次数登记进去，否则「上新通知」永远推不到人。
						// 端点：POST /push/subscription/add-count/{shopUserId}?count=N（count 传字符串）
						try {
							await this.$post(`/push/subscription/add-count/${shopUserId}?count=${encodeURIComponent(String(count || 1))}`, {});
						} catch (e) {
							console.warn('[上新订阅] 登记订阅次数失败（不影响订阅状态）', e);
						}
						this.isSubscribedNewProduct = true;
						uni.showToast({
							title: '订阅成功，上新时将通知您',
							icon: 'success'
						});
					}
				} catch (e) {
					uni.showToast({
						title: '操作失败',
						icon: 'none'
					});
				}
			},
			/**
			 * 编辑/选择收货地址
			 * 跳转到地址列表页,使用选择模式
			 */
			handleCurrentAddressEdit() {
				if (!this.ensureLoginForGuest('address')) return;
				uni.navigateTo({
					url: `/subpages/mine/address/address-list?mode=select&addressType=0`,
					fail: (err) => {
						console.error('跳转地址列表失败:', err);
						uni.showToast({
							title: '跳转失败，请重试',
							icon: 'none'
						});
					}
				});
			},

			/**
			 * 地址选择回调
			 * 从地址列表页返回时调用
			 * @param {Object} address - 选中的地址对象
			 */
			onAddressSelected(address) {
				console.log('[地址] 用户选择了新地址:', address);
				this.userAddress = address;
				console.log('[地址] userAddress已更新为:', this.userAddress);
				uni.showToast({
					title: '地址已更新',
					icon: 'success',
					duration: 1500
				});
			},
			/**
			 * 商品浏览埋点（需求：看货人数统计）
			 * 上报到 /visit/product（visit_type=1），失败静默不影响详情页
			 */
			reportProductVisit() {
				const productId = this.id;
				if (!productId) return;
				try {
					post(`/visit/product`, {
						productId: Number(productId),
						pageUrl: `/subpages/shop/productDetail/productDetail?id=${productId}`
					}, { showLoading: false, showError: false }).catch(() => {});
				} catch (e) {
					// 埋点失败忽略
				}
			},

			/**
			 * 根据key获取选中的规格值
			 * @param {string} specList - JSON格式的规格列表字符串
			 * @param {string} key - 要查找的规格key，如'spec'或'color'
			 * @param {Array} defaultValues - 默认值数组
			 * @returns {string} 选中的规格值，用顿号连接，无数据时返回'-'
			 */
			getSelectedSpecValues(specList, key) {
				try {
					// 直接使用validate.js中的parseSpec方法解析
					const specs = parseSpec(specList);
					if (!specs || specs.length === 0) {
						return '-';
					}

					// 查找对应的规格项
					const specItem = specs.find(item => item && item.key === key);
					if (!specItem || !specItem.children) {
						return '-';
					}

					// 过滤并获取选中的子项名称
					const selectedValues = specItem.children
						.filter(child => child && child.isChecked)
						.map(child => child.name)
						.filter(name => name); // 确保名称不为空

					// 如果没有选中的值，直接返回'-'
					return selectedValues.length > 0 ? selectedValues.join('、') : '-';
				} catch (e) {
					console.error(`获取${key}规格值失败:`, e);
					return '-';
				}
			},
			normalizeDetailImages(detailList, detailHtml) {
				const flatten = (input) => {
					if (!input) return [];
					if (Array.isArray(input)) return input.flatMap(flatten);
					return [input];
				};

				const pickUrl = (item) => {
					if (!item) return '';
					if (typeof item === 'string') return item.trim();
					if (typeof item === 'object') {
						const candidate = item.filePath || item.url || item.src || item.path || item.image || item.img;
						return typeof candidate === 'string' ? candidate.trim() : '';
					}
					return '';
				};

				const extractImgSrcList = (html) => {
					if (!html || typeof html !== 'string') return [];
					const result = [];
					const regex = /<img[^>]*\ssrc=['"]([^'"]+)['"][^>]*>/gi;
					let match = null;
					while ((match = regex.exec(html)) !== null) {
						if (match[1]) result.push(match[1]);
					}
					return result;
				};

				let parsed = detailList;
				if (typeof detailList === 'string') {
					const raw = detailList.trim();
					try {
						parsed = JSON.parse(raw);
						if (typeof parsed === 'string') {
							const maybeJson = parsed.trim();
							if ((maybeJson.startsWith('[') && maybeJson.endsWith(']')) || (maybeJson.startsWith('{') &&
									maybeJson.endsWith('}'))) {
								try {
									parsed = JSON.parse(maybeJson);
								} catch (e) {}
							}
						}
					} catch (e) {
						if (raw.includes(',')) {
							parsed = raw.split(',').map(s => s.trim()).filter(Boolean);
						} else if (raw) {
							parsed = [raw];
						} else {
							parsed = [];
						}
					}
				}

				let images = flatten(parsed).map(pickUrl).filter(Boolean);

				if (images.length <= 1) {
					const htmlImages = extractImgSrcList(detailHtml);
					images = images.concat(htmlImages);
				}

				if (images) {
					for (let i = 0; i < images.length; i++) {

						// 更正 错误url
						while (images[i].includes('/files/files/')) {
							images[i] = images[i].replace(/\/files\/files\//g, '/files/');
						}
					}
				}
				const seen = new Set();
				return images.filter((v) => {
					const key = String(v).trim();
					if (!key || key === 'null' || key === 'undefined') return false;
					if (seen.has(key)) return false;
					seen.add(key);
					return true;
				});
			},
			getImageUrl(img) {
				if (!img) return '';
				let raw = img;
				if (typeof raw === 'object' && raw !== null && !Array.isArray(raw)) {
					raw = raw.fileType === 'video'
						? (raw.filePath ?? raw.fileUrl ?? raw.path ?? raw.url ?? raw.src ?? '')
						: (raw.url ?? raw.src ?? raw.path ?? raw.filePath ?? raw.fileUrl ?? raw.image ?? raw.img ?? '');
				}
				return normalizeImageUrl(raw, this.uploadsrc);
			},
			isVideoUrl(img) {
				return resolveMediaType(img, uploadUrl) === 'video';
			},
			getVideoSnapshotUrl(videoUrl, width) {
				return resolveVideoPosterUrl(videoUrl, uploadUrl);
			},
			getVideoPosterUrl(media) {
				const url = media && typeof media === 'object' ? media.fileUrl : media;
                if (this.failedVideoPosters && this.failedVideoPosters[this.getVideoPosterKey(url)]) return '';
                return resolveVideoPosterUrl(media, uploadUrl);
			},
            // URL含点号/斜杠，直接作为响应式key会被小程序setData当成路径解析。
            getVideoPosterKey(url) {
                return 'p_' + Array.from(String(url || '')).map(char => char.charCodeAt(0).toString(16).padStart(4, '0')).join('');
            },
            prepareVideoPoster(media) {
                const url = this.getVideoPosterUrl(media);
                const key = this.getVideoPosterKey(url);
                if (!url || this.videoPosterSizes[key] || this.videoPosterRequests[key] || typeof uni.getImageInfo !== 'function') return;
                this.$set(this.videoPosterRequests, key, true);
                uni.getImageInfo({
                    src: url,
                    success: info => {
                        if (info.width > 0 && info.height > 0) this.$set(this.videoPosterSizes, key, { width: info.width, height: info.height });
                    },
                    complete: () => this.$set(this.videoPosterRequests, key, false)
                });
            },
            // cover-image不支持object-fit，用真实封面比例计算尺寸，避免预览封面拉长。
            getVideoPosterStyle(media, enlarged = false) {
                const size = this.videoPosterSizes[this.getVideoPosterKey(this.getVideoPosterUrl(media))];
                if (!size) return 'width:100%;height:100%;';
                let info = {};
                try { info = uni.getSystemInfoSync(); } catch (error) {}
                let width = Number(info.windowWidth || info.screenWidth) || 375;
                let height = enlarged ? Number(info.windowHeight || info.screenHeight) || 734 : width * 640 / 750;
                if (enlarged) {
                    if (this.isPlayerLandscape && height > width) [width, height] = [height, width];
                    height = Math.max(1, height - 62);
                }
                const scale = enlarged ? Math.min(width / size.width, height / size.height) : Math.max(width / size.width, height / size.height);
                return `left:50%;top:50%;width:${Math.round(size.width * scale)}px;height:${Math.round(size.height * scale)}px;transform:translate(-50%,-50%);`;
            },
            clearProductVideoFullscreenTimer() {
                if (this.productVideoFullscreenTimer) clearTimeout(this.productVideoFullscreenTimer);
                this.productVideoFullscreenTimer = null;
            },
            onVideoPosterError(e) {
                const url = e && e.currentTarget && e.currentTarget.dataset.url;
                if (url) this.$set(this.failedVideoPosters, this.getVideoPosterKey(url), true);
            },
            toggleProductVideoActions() { toggleProductVideoActionBar(this); },
            toggleProductVideoMute() { this.isProductVideoMuted = !this.isProductVideoMuted; },
            onProductVideoAction(action) {
                return dispatchProductVideoAction(this, action, { ensureAccess: () => this.ensureProductVideoImageSearchAccess() });
            },
            async ensureProductVideoImageSearchAccess() {
                if (this.guestShopMode || !uni.getStorageSync('token')) {
                    this.closeProductVideoPlayer();
                    if (!this.ensureLoginForGuest('imageSearch')) return false;
                    uni.navigateTo({ url: '/subpages/login/login' });
                    return false;
                }
                const vip = this.$refs.productVideoImageSearchVip;
                if (!vip || typeof vip.getconfig !== 'function') return false;
                const allowed = await vip.getconfig('以图搜图');
                if (!allowed) this.closeProductVideoPlayer();
                return !!allowed;
            },

			// getVideoPosterByIndex(videoItem) {
			// 	if (videoItem && this.isVideoUrl(videoItem)) {
			// 		const snapshotUrl = this.getVideoSnapshotUrl(videoItem, 800);
			// 		// 如果无法获取截图，返回 SVG 占位图
			// 		if (!snapshotUrl) {
			// 			return this.getVideoPlaceholderSvg();
			// 		}
			// 		return snapshotUrl;
			// 	}
			// 	return '';
			// },
			getVideoPlaceholderSvg() {
				// 返回一个灰色背景 + 播放图标的 SVG 占位图 (data URI)
				return 'data:image/svg+xml;base64,PHN2ZyB3aWR0aD0iODAwIiBoZWlnaHQ9IjYwMCIgeG1sbnM9Imh0dHA6Ly93d3cudzMub3JnLzIwMDAvc3ZnIj48cmVjdCB3aWR0aD0iMTAwJSIgaGVpZ2h0PSIxMDAlIiBmaWxsPSIjMWExYTFhIi8+PGNpcmNsZSBjeD0iNDAwIiBjeT0iMzAwIiByPSI2MCIgZmlsbD0icmdiYSgyNTUsMjU1LDI1NSwwLjMpIi8+PHBhdGggZD0iTTM4MCAyNzBsMTIwIDYwLTEyMCA2MFoiIGZpbGw9InJnYmEoMjU1LDI1NSwyNTUsMC44KSIvPjwvc3ZnPg==';
			},
			getDetailThumbUrl(img) {
				// 与列表共用媒体规则；签名/已有处理参数完整保留，原视频只能请求其封面。
				return resolveMediaType(img, uploadUrl) === 'video'
					? resolveVideoPosterUrl(img, uploadUrl)
					: resolveListThumbUrl(img, uploadUrl, 800);
			},
			// 只固化当前播放器的原视频地址，关闭或无效媒体时不能回落到商品全部资源。
			async handleCurrentVideoDownload() {
				if (!this.showProductVideoPlayer || this.isDownloadingCurrentVideo) return;
				const media = this.activeVideoMedia;
				const url = media && typeof media.fileUrl === 'string' ? this.getImageUrl(media.fileUrl) : '';
				if (!url || resolveDownloadMediaType(media, url) !== 'video') {
					uni.showToast({ title: '暂无可下载视频', icon: 'none' });
					return;
				}
				this.isDownloadingCurrentVideo = true;
				try {
					await this.downloadProductMedia([{ fileUrl: url, fileType: 'video' }], { copyDescription: false });
				} catch (e) {
					uni.showToast({ title: '下载失败', icon: 'none' });
				} finally {
					this.isDownloadingCurrentVideo = false;
				}
			},
			/**
			 * 下载商品全部媒体，保留成功后复制商品说明的原行为。
			 */
			async handleDownload() {
				const mediaList = (this.productMediaList && this.productMediaList.length)
					? this.productMediaList.slice()
					: this.praseImageListToObjList((this.goodsData && this.goodsData.images) || []);
				if (!mediaList.length) {
					uni.showToast({ title: '暂无图片', icon: 'none' });
					return;
				}
				return this.downloadProductMedia(mediaList);
			},

			// 单视频与下载全部共用既有下载工具，类型、权限、进度和失败降级保持一致。
			async downloadProductMedia(mediaList, { copyDescription = true } = {}) {
				const downloads = mediaList.map(media => {
					const url = this.getImageUrl(media);
					return url ? { url, type: resolveDownloadMediaType(media, url) } : null;
				}).filter(Boolean);
				const urls = downloads.map(media => media.url);
				const total = urls.length;
				if (!total) {
					uni.showToast({ title: '暂无图片', icon: 'none' });
					return;
				}

				uni.showLoading({ title: `正在下载 0/${total}`, mask: false });

				let successCount = 0;
				let fallbackCount = 0;
				let fallbackUrls = [];
				try {
					const result = await batchDownloadMedia(urls, {
						getType: (url, i) => downloads[i].type,
						getFilename: (url, i) => {
							const ext = downloads[i].type === 'video' ? '.mp4' : '.jpg';
							return `product_${i + 1}_${Date.now()}${ext}`;
						},
						resolveUrl: async (url) => {
							try {
								const result = await this.$image.uploadFromUrl(url, 'images/product', 3, false, { showLoading: false });
								if (result && result.code === 200 && result.data) {
									const filePath = result.data.filePath ?? result.data.path ?? result.data.url ?? '';
									return filePath ? this.getImageUrl(filePath) : '';
								}
							} catch (e) {}
							return '';
						},
						onProgress: (current, count, detail) => {
							uni.showLoading({ title: formatDownloadLoadingTitle(current, count, detail), mask: false });
						}
					});
					successCount = result.successCount;
					fallbackCount = result.fallbackCount;
					fallbackUrls = result.fallbackUrls;
				} finally {
					uni.hideLoading();
				}

				if (successCount > 0) {
					// #ifdef H5
					uni.showToast({ title: `已触发${successCount}个文件下载`, icon: 'success', duration: 2000 });
					// #endif
					// #ifndef H5
					uni.showToast({ title: `已保存${successCount}个文件`, icon: 'success', duration: 2000 });
					// #endif
					if (copyDescription) {
						setTimeout(() => {
							this.copyText(this.goodsData.description);
						}, 500);
					}
				} else if (fallbackCount > 0) {
					// #ifdef H5
					try {
						if (fallbackUrls.length && typeof window !== 'undefined' && window.open) {
							window.open(fallbackUrls[0], '_blank');
						}
					} catch (e) {}
					if (fallbackUrls.length > 1) {
						try { uni.setClipboardData({ data: fallbackUrls.join('\n') }); } catch (e) {}
					}
					uni.showToast({
						title: fallbackUrls.length > 1 ? '已打开首个文件，全部链接已复制' : '已在新标签页打开，可右键另存为',
						icon: 'none', duration: 3500
					});
					// #endif

					try {
						if (fallbackUrls.length) { uni.setClipboardData({ data: fallbackUrls.join('\n') }); }
					} catch (e) {}
					// #ifndef H5
					uni.showToast({
						title: '文件链接已复制，请在系统浏览器中打开保存',
						icon: 'none', duration: 3500
					});
					// #endif
				} else {
					uni.showToast({ title: '下载失败', icon: 'none' });
				}
			},
			copyText(text) {
				if (!text) {
					uni.showToast({ title: '无内容可复制', icon: 'none' });
					return;
				}
				uni.setClipboardData({
					data: text,
					success: () => {
						uni.showToast({ title: '文案已复制', icon: 'success' });
					},
					fail: () => {
						uni.showToast({ title: '复制失败', icon: 'none' });
					}
				});
			},
			getSmallThumbUrl(img) {
				return resolveMediaType(img, uploadUrl) === 'video'
					? resolveVideoPosterUrl(img, uploadUrl)
					: resolveListThumbUrl(img, uploadUrl, 200);
			},
			goBack() {
				if (this.fromShare) {
					uni.navigateBack({
						fail: () => backToShareShopRoot({ redirect: true })
					});
					return;
				}
				uni.navigateBack();
			},
			decodeShareShopLink(value) {
				let text = String(value == null ? '' : value).trim();
				for (let i = 0; i < 2; i++) {
					if (!text.includes('%')) break;
					try {
						const next = decodeURIComponent(text);
						if (next === text) break;
						text = next;
					} catch (e) {
						break;
					}
				}
				return text;
			},
			normalizeRouteProductId(raw) {
				const text = String(raw == null ? '' : raw).trim();
				if (!text || text === 'undefined' || text === 'null') return '';
				const first = text.split('&')[0];
				const digits = first.match(/^\d+/);
				return digits ? digits[0] : first;
			},
			extractQueryProductId(path) {
				const text = String(path || '');
				const match = text.match(/[?&]id=([^&]*)/);
				if (!match || !match[1]) return '';
				try {
					return this.normalizeRouteProductId(decodeURIComponent(match[1]));
				} catch (e) {
					return this.normalizeRouteProductId(match[1]);
				}
			},
			showProductMissing() {
				this.clearAllVideoLoadingTimers();
				this.productLoadError = true;
				this.productDetailReady = false;
				this.productMediaList = [];
			},
			getEffectiveShareShopLink() {
				const goods = this.goodsData || {};
				const shop = goods.shop || {};
				const shopUser = this.shopUserInfo || {};
				const ownerId = this.getProductOwnerId(goods);
				const sessionUserId = getShareShopUserId();
				const candidates = [
					this.shareShopLink,
					goods.shopLink,
					shop.shopLink,
					shopUser.shopLink
				];
				if (ownerId && sessionUserId && String(ownerId) !== String(sessionUserId)) {
					// 不串用其他店铺的分享短链
				} else {
					candidates.push(getShareShopLink());
				}
				for (let i = 0; i < candidates.length; i++) {
					const v = this.decodeShareShopLink(candidates[i]);
					if (v) return v;
				}
				return '';
			},
			fetchProductDetailResponse() {
				const shopLink = this.getEffectiveShareShopLink();
				const token = uni.getStorageSync('token');
				const opts = { showLoading: false, showError: false, resolveOnBusinessError: true };
				const privateReq = () => get(`/product/${this.id}`, {}, opts);
				const publicReq = () => shopLink
					? get(`/public/shop/${encodeURIComponent(shopLink)}/products/${encodeURIComponent(this.id)}`, {}, opts)
					: Promise.resolve(null);
				const isOk = (res) => !!(res && res.code === 200 && res.data);
				if (!token && shopLink) {
					return publicReq();
				}
				if (!shopLink) {
					return privateReq();
				}
                // 已登录时优先使用认证接口，避免匿名响应抢先覆盖店主或标签客户的价格权限。
                return privateReq().then(res => isOk(res) ? res : publicReq()).catch(() => publicReq());
			},
			/**
			 * 访客按钮统一门控（商品详情页）。
			 *
			 * @param {string} actionName 按钮标识
			 * @param {Object} [options]
			 * @param {string} [options.pathOverride] 动态目标路径（如一键转存带 transferId）
			 * @returns {boolean} true=允许继续原操作；false=已被登录引导或小程序跳转接管
			 */
			ensureLoginForGuest(actionName, options = {}) {
				if (!this.guestShopMode) return true;
				// 需求 8：每个店铺独立选择模式；模式2 = 跳转小程序对应界面。
				// 小程序端直接跳；手机 H5 通过 /wx/urlScheme 唤起；App/桌面 H5 仍走登录引导。
				let jumpToMiniProgram = false;
				// #ifdef MP-WEIXIN
				jumpToMiniProgram = this.buttonLoginMode === BUTTON_LOGIN_MODE_JUMP_MINI_PROGRAM;
				// #endif
				// #ifdef H5
				jumpToMiniProgram = this.buttonLoginMode === BUTTON_LOGIN_MODE_JUMP_MINI_PROGRAM;
				// #endif
				if (jumpToMiniProgram) {
					const pathOverride = options && options.pathOverride ? options.pathOverride : '';
					let jumped = false;
					// #ifdef MP-WEIXIN
					jumped = jumpGuestButtonTarget({
						actionName,
						buttonJumpPaths: this.buttonJumpPaths,
						buttonJumpAppId: this.buttonJumpAppId,
						pathOverride,
						onFail: () => {
							// 跳转失败（路径未注册 / 目标小程序不可用）时回退到原有登录引导，不静默失败
							this.showGuestLoginGuide(actionName, true);
						}
					});
					// #endif
					// #ifdef H5
					jumped = jumpGuestButtonTargetInH5({
						actionName,
						buttonJumpPaths: this.buttonJumpPaths,
						buttonJumpAppId: this.buttonJumpAppId,
						pathOverride,
						onFail: () => {
							// 手机浏览器无法唤起（未安装微信 / 目标 appId 不一致 / scheme 获取失败）时回退登录引导
							this.showGuestLoginGuide(actionName, true);
						}
					});
					// #endif
					if (jumped) return false;
				}
				this.showGuestLoginGuide(actionName, this.buttonLoginMode === BUTTON_LOGIN_MODE_JUMP_MINI_PROGRAM);
				return false;
			},
			// 需求11.1-26：原有登录引导逻辑（标题 / 描述 / updateShareShopSession 口径与店铺页一致）
			showGuestLoginGuide(actionName, miniProgramHint) {
				this.loginGuideTitle = miniProgramHint ? '请在微信小程序中打开' : '请先登录';
				this.loginGuideDesc = miniProgramHint ? '登录后可继续操作' : '登录后即可继续操作';
				try {
					updateShareShopSession({
						shopLink: this.getEffectiveShareShopLink(),
						action: actionName || '',
						redirect: buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
							id: this.id,
							shopLink: this.getEffectiveShareShopLink(),
							from: 'share'
						})
					});
				} catch (e) {}
				this.showLoginGuide = true;
			},
			// 需求11.1-26：链接店铺访客进入详情页时预读按钮登录模式配置。
			// 只在「分享进店且未登录」（guestShopMode）时请求 /public/shop/{shopLink}，
			// 登录用户/本店浏览不产生额外请求；失败或字段缺失都保守回退 mode=1，绝不阻塞商品加载。
			async syncButtonLoginConfigFromShopHome() {
				if (this.buttonLoginConfigLoaded) return;
				if (!this.guestShopMode) {
					this.buttonLoginConfigLoaded = true;
					return;
				}
				const shopLink = this.getEffectiveShareShopLink();
				if (!shopLink) {
					this.buttonLoginConfigLoaded = true;
					return;
				}
				this.buttonLoginConfigLoaded = true;
				try {
					const config = await fetchGuestButtonLoginConfig(shopLink);
					this.buttonLoginMode = config.buttonLoginMode;
					this.buttonJumpAppId = config.buttonJumpAppId;
					this.buttonJumpPaths = config.buttonJumpPaths;
				} catch (e) {
					const fallback = normalizeButtonLoginConfig(null);
					this.buttonLoginMode = fallback.buttonLoginMode;
					this.buttonJumpAppId = fallback.buttonJumpAppId;
					this.buttonJumpPaths = fallback.buttonJumpPaths;
					console.warn('[访客按钮] 商品详情页读取按钮登录模式配置失败，已按需要登录处理:', e);
				}
			},
			// 清洗展示文案：转字符串、去除零宽不可见字符、去除两端空白
			cleanFeedText(value) {
				return String(value || '')
					.replace(/[\u200B-\u200D\u2060-\u2064\uFEFF]/g, '')
					.trim();
			},
			handleLoginSuccess() {
				this.showLoginGuide = false;
				this.loadProductData();
			},
			previewImage(index) {
				uni.previewImage({
					current: index,
					urls: this.goodsData.images,
				});
			},
			previewMediaItem(media, index = 0) {
				const url = this.getImageUrl(media && typeof media === 'object' ? (media.fileUrl || media.url || media.src || media.path) : media);
				if (!url) return;
				if (!this.isVideoUrl(url)) {
					this.previewImage(index);
					return;
				}
				const videoMedia = media && typeof media === 'object'
					? media
					: {
						fileUrl: url,
						fileType: 'video'
					};
				this.openProductVideoPlayer(videoMedia, index);
			},

		previewSwiperImage(idx) {
			const mediaList = this.productMediaList.length ? this.productMediaList : this.praseImageListToObjList(this.goodsData.images || []);
			const imageItems = mediaList.filter(item => item.fileType !== 'video');
			const urls = imageItems.map(item => {
				const url = this.getImageUrl(item.fileUrl);
				if (!url) return '';
				return url;
			}).filter(url => url);
			if (urls.length === 0) {
				uni.showToast({ title: '图片加载中', icon: 'loading' });
				return;
			}

			const currentMedia = mediaList[idx];
			const currentUrl = currentMedia ? this.getImageUrl(currentMedia.fileUrl) : '';
			const matchedIdx = urls.indexOf(currentUrl);
			const currentIdx = matchedIdx >= 0 ? matchedIdx : 0;
			uni.previewImage({
				current: currentIdx,
				urls: urls,
				fail: (err) => {
					console.error('预览图片失败:', err);
				}
			});
		},

			onSwiperChange(e) {
				const previousIndex = this.currentIndex;
				this.pauseSwiperVideo(previousIndex);
				// 离屏 video 会卸载，回到该项时必须重新等待它的首帧。
				if (previousIndex !== e.detail.current) {
					this.updateSwiperVideoState(previousIndex, { loading: createVideoLoadingState(),
						session: this.getSwiperVideoState(previousIndex).session + 1 });
				}
				this.currentIndex = e.detail.current;
				//不能直接将输入的下标赋给 currentIndex 而是需要通过计算，得到要跳转的下标
				this.updateScrollPosition();
			},
			onThumbClick(idx) {
				if (Number(idx) === Number(this.currentIndex)) {
					this.updateScrollPosition();
					return;
				}
				this.onSwiperChange({ detail: { current: idx } });
			},
			getCurrentIndex(idx) {
				return idx;
			},
			updateScrollPosition() {
				const thumbWidth = 96 + 12;
				const containerWidth = 750;
				const currentPos = this.currentIndex * thumbWidth;
				const mediaCount = this.productMediaList.length || (this.goodsData.images ? this.goodsData.images.length : 0);
				const maxScroll = Math.max(0, (mediaCount * thumbWidth) - containerWidth + 60);
				this.scrollLeft = Math.min(currentPos - containerWidth / 2 + thumbWidth, maxScroll);
			},
			async downloadAllImages(item = this.goodsData) {
				const mediaList = normalizeProductMedia(item).filter(media => media.fileType === 'image');
				if (!mediaList.length) {
					uni.showToast({ title: '暂无可下载图片', icon: 'none' });
					return;
				}
				let successCount = 0;
				uni.showLoading({ title: `正在下载 0/${mediaList.length}`, mask: false });
				try {
					for (let i = 0; i < mediaList.length; i += 1) {
						uni.showLoading({ title: `正在下载 ${i + 1}/${mediaList.length}`, mask: false });
						try {
							await this.saveImageToAlbum(this.getImageUrl(mediaList[i].fileUrl));
							successCount += 1;
						} catch (error) {
							console.warn('[商品详情] 图片保存失败', error);
						}
					}
				} finally {
					uni.hideLoading();
				}
				uni.showToast({
					title: successCount ? `已保存${successCount}张图片` : '图片保存失败',
					icon: successCount ? 'success' : 'none'
				});
			},
			downloadImage() {
				uni.showLoading({
					title: "下载中...",
				});

				// 下载当前显示的轮播图图片
				const currentIndex = this.$refs.swiper ? this.$refs.swiper.current : this.currentIndex;
				const currentMedia = this.productMediaList[currentIndex];
				const imageUrl = currentMedia ? currentMedia.fileUrl : this.goodsData.images[currentIndex];
				console.log(imageUrl);

				uni.downloadFile({
					url: imageUrl,
					success: (res) => {
						if (res.statusCode === 200) {
							console.log(res);
							uni.saveImageToPhotosAlbum({
								filePath: res.tempFilePath,
								success: () => {
									uni.hideLoading();
									uni.showToast({
										title: "下载成功",
										icon: "success",
									});
								},
								fail: () => {
									uni.hideLoading();
									uni.showToast({
										title: "保存失败",
										icon: "none",
									});
								},
							});
						}
					},
					fail: () => {
						uni.hideLoading();
						uni.showToast({
							title: "下载失败",
							icon: "none",
						});
					},
				});
			},
			showAddressPopup() {
				this.$refs.addressPopup.open();
			},
			closeAddressPopup() {
				this.$refs.addressPopup.close();
			},
			isSpecSelected(specName, specValue) {
				return this.selectedSpecsObj[specName] === specValue;
			},
			selectSpec(specName, specValue) {
				this.$set(this.selectedSpecsObj, specName, specValue);
				this.selectedSpecs = Object.values(this.selectedSpecsObj);
			},
			confirmSpec() {
				if (this.selectedSpecs.length === 0) {
					uni.showToast({
						title: "请选择规格",
						icon: "none",
					});
					return;
				}
				this.$refs.specPopup.close();
			},
			changeQuantity(value) {
				this.quantity = value;
			},
			selectAddress(item) {
				this.selectedAddressId = item.id;
				this.$refs.addressPopup.close();
			},
			addNewAddress() {
				uni.navigateTo({
					url: "/pages/address/edit",
				});
			},
			navigateToShop() {
				uni.navigateTo({
					url: `/pages/shop/home?id=${this.goodsData.shop.id}`,
				});
			},
			navigateToGoods(id) {
				uni.navigateTo({
					url: `/subpages/dynamicDetails/dynamicDetails?id=${id}`,
				});
			},
			/**
			 * 联系店主。
			 *
			 * @param {boolean} withProduct 是否把当前商品带进聊天，默认 true（甲方 2026-09-28）。
			 *   带了商品，聊天页会在输入框上方显示「待发送」浮窗，用户点「发送询价」才发出卡片
			 *   （2026-10-21 需求变更：不再进聊天页自动发送）；
			 *   商品详情页的「客服」「询价」两个入口都带；只有显式传 false 才不带
			 *   （模板里 @click="contactService" 会把事件对象当第一个参数传进来，truthy，
			 *    所以用 !== false 判断，不会把「客服」误判）。
			 */
			async contactService(withProduct = true) {
				const isInquiry = withProduct !== false;
				if (!this.ensureLoginForGuest('chat')) return;
				const toUserId = this.goodsData && this.goodsData.createUserId;
				if (!toUserId) {
					uni.showToast({
						title: '无法获取店铺信息',
						icon: 'none'
					});
					return;
				}
				let product = null;
				if (isInquiry) {
					product = this.buildContactProductPayload();
				}
				this.openContactOptions(toUserId, '店铺', '', product);
			},
			/**
			 * 组装「客服 / 询价」要带进聊天的商品信息。
			 *
			 * 数据来源刻意取**页面自己已经在用的那批**，最不容易出现字段缺失：
			 *  · 商品ID：路由参数 this.id（goodsData 字段偶发缺失也能拿到）
			 *  · 图片：productMediaList（详情页 swiper 实际渲染的那批，已解析过），
			 *    其次 goodsData.images，最后 mainImage/coverUrl 等
			 *  · 名称：name → description → productName/title
			 *
			 * **不做 '商品' / 默认占位图 兜底**：那会让一个空商品对象也发出
			 * "商品 + 灰占位图"的残缺卡片（且点「去购买」报信息不全）。字段不全就返回 null，
			 * 由 contactMixin 判定为"本次不带商品"。
			 *
			 * @returns {{productId:string, productName:string, productImg:string, productPrice:string}|null}
			 */
			buildContactProductPayload() {
				const goods = this.goodsData || {};
				const productId = getProductId(goods) || goods.id || goods.productId || this.id || '';

				// 图片候选：详情页已解析好的媒体列表优先
				const media = Array.isArray(this.productMediaList) && this.productMediaList.length
					? this.productMediaList
					: this.praseImageListToObjList(goods.images || goods.imageList || []);
				const imageCandidates = [];
				for (let i = 0; i < media.length; i++) {
					const item = media[i];
					if (!item) continue;
					imageCandidates.push(item.fileType === 'video' ? (item.coverUrl || item.fileUrl) : item.fileUrl);
					if (imageCandidates.length >= 4) break;
				}
				imageCandidates.push(goods.mainImage, goods.coverUrl, goods.imageUrl, goods.thumbUrl);
				let productImg = '';
				for (let i = 0; i < imageCandidates.length; i++) {
					const url = this.getImageUrl(imageCandidates[i]);
					if (url && /^(https?:)?\/\//i.test(url)) {
						productImg = url;
						break;
					}
				}

				const rawName = goods.name || goods.description || goods.productName || goods.title || '';
				const productName = String(rawName).replace(/\s+/g, ' ').trim();

				// 卡片价格：有有效价格用价格；询价商品（无价格）用「价格私密」这类标签，而不是显示 0 元
				const priceText = String(this.displayPriceText || '').trim();
				const hasPrice = !!priceText && priceText !== '0' && priceText !== '0.00';
				const priceLabel = goods.displayPriceLabel ? String(goods.displayPriceLabel).trim() : '';

				const payload = {
					productId: productId,
					productName: productName,
					productImg: productImg,
					productPrice: hasPrice ? priceText : priceLabel
				};
				if (!payload.productId || !payload.productName || !payload.productImg) {
					console.warn('[商品卡片] 详情页商品信息不完整，本次不带商品（避免残缺卡片）:', payload);
					return null;
				}
				return payload;
			},
            openProductVideoPlayer(media, index) {
                if (!media || !media.fileUrl) return;
                if (this.showProductVideoPlayer) this.closeProductVideoPlayer();
                const videoIndex = typeof index === 'number' ? index : this.currentIndex;
                const sourceMedia = (this.productMediaList || [])[videoIndex];
                const source = sourceMedia && sourceMedia.fileUrl === media.fileUrl
                    ? this.getSwiperVideoState(videoIndex) : { currentTime: 0, duration: 0, playing: false };
                // 保存来源节点令牌，关闭时只把进度交还给同一资源，避免切页后误播放。
                this.productVideoOriginState = (source.active || source.currentTime > 0) ? {
                    index: videoIndex, fileUrl: media.fileUrl, session: source.session,
                    attempt: this.getSwiperVideoLoading(videoIndex).attempt
                } : null;
                this.productVideoSession = (this.productVideoSession || 0) + 1;
                this.activeSwiperVideoIndex = videoIndex;
                const time = Math.max(0, Number(source.currentTime) || 0);
                const inlineRestore = (this.inlineVideoRestoreStates || {})[videoIndex];
                const playing = !!source.playing || !!(inlineRestore && !inlineRestore.started && inlineRestore.wantsPlaying && inlineRestore.session === source.session);
                this.pauseSwiperVideo(videoIndex);
                this.activeVideoMedia = media;
                this.prepareVideoPoster(media);
                this.clearVideoLoadingTimer('product');
                this.productVideoLoading = createVideoLoadingState();
                this.productVideoInitialTime = time;
                this.productVideoPositionPending = time > 0;
                this.productVideoReady = false;
                this.productVideoRestoreApplied = false;
                this.productVideoWantsPlaying = playing;
                this.videoCurrentTime = time;
                this.videoDuration = Number(source.duration) || 0;
                this.isPlayerLandscape = false;
                this.isProductVideoPlaying = false;
                this.showVideoPlayControl = true;
                this.showProductVideoActions = true;
                this.showProductVideoPlayer = true;
                if (playing) this.advanceProductVideoLoading('play');
            },
            getProductVideoContext() { return uni.createVideoContext(this.productVideoElementId, this); },
            restoreProductVideoAfterReady() {
                if (!this.showProductVideoPlayer || !this.productVideoReady || this.productVideoRestoreApplied || this.productVideoPageHidden || this.productVideoLoading.status === 'error') return;
                this.productVideoRestoreApplied = true;
                let time = Math.max(0, Number(this.productVideoInitialTime) || 0);
                if (this.videoDuration > 0 && time >= this.videoDuration - 0.1) time = 0;
                this.videoCurrentTime = time;
                this.productVideoPositionPending = false;
                try {
                    const ctx = this.getProductVideoContext();
                    if (time > 0) ctx.seek(time);
                    if (this.productVideoWantsPlaying) {
                        this.advanceProductVideoLoading('play');
                        ctx.play();
                    }
                } catch (error) { this.onProductVideoError(); }
            },
            closeProductVideoPlayer(options = {}) {
                const origin = this.productVideoOriginState;
                const time = this.videoCurrentTime;
                const duration = this.videoDuration;
                const playing = this.productVideoWantsPlaying && !this.productVideoPageHidden && options.resume !== false;
                const landscape = this.isPlayerLandscape;
                const previousContext = this.getProductVideoContext();
                this.productVideoSession = (this.productVideoSession || 0) + 1;
                const closedSession = this.productVideoSession;
                this.clearVideoLoadingTimer('product');
                this.clearVideoControlTimer();
                this.clearProductVideoFullscreenTimer();
                try {
                    const ctx = previousContext;
                    if (landscape) ctx.exitFullScreen();
                    ctx.pause();
                } catch (e) {}
                this.showProductVideoPlayer = false;
                this.activeVideoMedia = {};
                this.activeSwiperVideoIndex = -1;
                this.videoCurrentTime = 0;
                this.videoDuration = 0;
                this.isProductVideoPlaying = false;
                this.isPlayerLandscape = false;
                this.productVideoPositionPending = false;
                this.productVideoReady = false;
                this.productVideoWantsPlaying = false;
                this.productVideoOriginState = null;
                this.showVideoPlayControl = false;
                if (!origin) return;
                const validSource = () => {
                    const media = (this.productMediaList || [])[origin.index];
                    return !this.showProductVideoPlayer && this.productVideoSession === closedSession &&
                        !this.productVideoPageHidden && this.currentIndex === origin.index && media &&
                        media.fileUrl === origin.fileUrl && this.isSwiperVideoTokenCurrent(origin.index, origin.session, origin.attempt);
                };
                if (!validSource()) return;
                // #ifdef APP-PLUS
                // App 关闭后回到封面，记录进度供下次打开使用，不在滚动容器中重建原生 video。
                this.updateSwiperVideoState(origin.index, { currentTime: time, duration, active: false, playing: false });
                return;
                // #endif
                // 重建来源节点，旧pause/timeupdate即使关闭后到达也不能覆盖续播状态。
                const session = this.getSwiperVideoState(origin.index).session + 1;
                this.updateSwiperVideoState(origin.index, { session, currentTime: time, duration, active: true, playing: false, loading: createVideoLoadingState() });
                this.$set(this.inlineVideoRestoreStates, origin.index, {
                    session, attempt: this.getSwiperVideoLoading(origin.index).attempt,
                    time, wantsPlaying: playing, applied: false, started: false
                });
            },
            toggleProductVideoPlay() {
                if (this.productVideoLoading.status === 'error') { this.retryProductVideo(); return; }
                this.showVideoPlayControl = true;
                this.clearVideoControlTimer();
                const wantsPlaying = !(this.productVideoWantsPlaying || this.isProductVideoPlaying);
                this.productVideoWantsPlaying = wantsPlaying;
                if (!this.productVideoReady) {
                    this.advanceProductVideoLoading(wantsPlaying ? 'play' : 'pause');
                    return;
                }
                try {
                    const ctx = this.getProductVideoContext();
                    if (wantsPlaying) {
                        this.pauseSwiperVideo(this.activeSwiperVideoIndex);
                        this.advanceProductVideoLoading('play');
                        ctx.play();
                    } else {
                        ctx.pause();
                        this.advanceProductVideoLoading('pause');
                        this.isProductVideoPlaying = false;
                    }
                } catch (error) { this.onProductVideoError(); }
            },
			scheduleHideVideoControl() {
				this.clearVideoControlTimer();
				if (!this.isProductVideoPlaying) return;
				this.videoControlTimer = setTimeout(() => {
					this.showVideoPlayControl = false;
					this.videoControlTimer = null;
				}, 1000);
			},
			clearVideoControlTimer() {
				if (this.videoControlTimer) {
					clearTimeout(this.videoControlTimer);
					this.videoControlTimer = null;
				}
			},
			// 每个播放器独立计时；元数据不启动或重置首帧计时，暂停/切页立即取消。
			clearVideoLoadingTimer(key) {
				if (!this.videoLoadingTimers) this.videoLoadingTimers = {};
				if (this.videoLoadingTimers[key]) clearTimeout(this.videoLoadingTimers[key]);
				delete this.videoLoadingTimers[key];
			},
			clearAllVideoLoadingTimers() {
				Object.keys(this.videoLoadingTimers || {}).forEach(key => this.clearVideoLoadingTimer(key));
			},
			syncVideoLoadingTimer(key, state, onTimeout, event) {
				if (event === 'metadata') return;
				if (event === 'timeupdate' && (state.status === 'loading' || state.status === 'buffering')) return;
				this.clearVideoLoadingTimer(key);
				if ((event === 'play' || event === 'waiting' || event === 'retry') &&
					(state.status === 'loading' || state.status === 'buffering')) {
					this.videoLoadingTimers[key] = setTimeout(() => {
						delete this.videoLoadingTimers[key];
						onTimeout();
					}, Math.max(0, VIDEO_LOADING_TIMEOUT_MS - (Date.now() - state.startedAt)));
				}
			},
			getVideoLoadingText(state, playing) {
				if (state.status === 'error') return state.error || '视频加载失败，点击重试';
				if (state.status === 'buffering') return '视频缓冲中...';
				return playing ? '视频加载中...' : '点击播放视频';
			},
			shouldShowVideoNotice(state) {
				return state.status === 'error' || (state.hasFrame && state.status === 'buffering');
			},
			advanceProductVideoLoading(event, detail = {}) {
				this.productVideoLoading = reduceVideoLoadingState(this.productVideoLoading, event, detail);
				this.syncVideoLoadingTimer('product', this.productVideoLoading, () => this.advanceProductVideoLoading('timeout'), event);
			},
			isProductVideoEventCurrent(e) {
				if (!this.showProductVideoPlayer || this.productVideoPageHidden) return false;
				const dataset = e && e.currentTarget && e.currentTarget.dataset;
				// 方法内部主动暂停/测试调用不携带事件；原生节点事件必须匹配本轮标识。
				if (!dataset || dataset.session === undefined) return true;
				return Number(dataset.session) === this.productVideoSession &&
					Number(dataset.attempt) === this.productVideoLoading.attempt;
			},
			onProductVideoPlay(e) {
				if (!this.isProductVideoEventCurrent(e)) return;
				// #ifdef APP-PLUS
				// App 的原生自动播放已使用 initial-time；部分运行时不派发 loadedmetadata，
				// 收到真实 play 后也应允许暂停/继续，不再等待该事件。
				this.productVideoReady = true;
				this.productVideoRestoreApplied = true;
				this.productVideoPositionPending = false;
				// #endif
				this.isProductVideoPlaying = true;
                this.productVideoWantsPlaying = true;
				this.advanceProductVideoLoading('play');
			},
			onProductVideoPause(e) {
				if (!this.isProductVideoEventCurrent(e)) return;
				const wasPlaying = this.isProductVideoPlaying;
                if (!wasPlaying && !this.productVideoLoading.hasFrame && this.productVideoWantsPlaying) return;
                this.isProductVideoPlaying = false;
                if (wasPlaying || this.productVideoLoading.hasFrame) this.productVideoWantsPlaying = false;
				this.advanceProductVideoLoading('pause');
			},
			onProductVideoWaiting(e) {
				if (this.isProductVideoEventCurrent(e)) this.advanceProductVideoLoading('waiting');
			},
			onProductVideoError(e) {
				if (!this.isProductVideoEventCurrent(e)) return;
				this.isProductVideoPlaying = false;
                this.productVideoWantsPlaying = false;
				this.advanceProductVideoLoading('error');
			},
            retryProductVideo() {
                this.advanceProductVideoLoading('retry');
                this.videoCurrentTime = 0;
                this.productVideoInitialTime = 0;
                this.productVideoReady = false;
                this.productVideoRestoreApplied = false;
                this.productVideoWantsPlaying = true;
                this.isProductVideoPlaying = false;
                this.advanceProductVideoLoading('play');
            },
			onProductVideoCoverTap() {
				if (this.productVideoLoading.status === 'error') this.retryProductVideo();
				else this.toggleProductVideoPlay();
			},
			getSwiperVideoLoading(index) {
				return this.getSwiperVideoState(index).loading || createVideoLoadingState();
			},
			shouldMountSwiperVideo(index) {
				return Number(index) === Number(this.currentIndex) || this.getSwiperVideoState(index).active;
			},
			shouldShowSwiperVideoCover(index) {
				let mounted = this.shouldMountSwiperVideo(index);
				// #ifdef APP-PLUS
				mounted = this.getSwiperVideoState(index).active;
				// #endif
				return mounted && shouldCoverVideo(this.getSwiperVideoLoading(index));
			},
			advanceSwiperVideoLoading(index, event, detail = {}) {
				const loading = reduceVideoLoadingState(this.getSwiperVideoLoading(index), event, detail);
				this.updateSwiperVideoState(index, { loading });
				this.syncVideoLoadingTimer('swiper-' + index, loading, () => this.advanceSwiperVideoLoading(index, 'timeout'), event);
			},
			onSwiperVideoWaiting(e) {
				const index = this.getSwiperVideoEventIndex(e);
				if (index >= 0) this.advanceSwiperVideoLoading(index, 'waiting');
			},
			onSwiperVideoError(e) {
				const index = this.getSwiperVideoEventIndex(e);
				if (index < 0) return;
				this.updateSwiperVideoState(index, { playing: false });
				this.advanceSwiperVideoLoading(index, 'error');
			},
			retrySwiperVideo(index) {
				this.advanceSwiperVideoLoading(index, 'retry');
				this.updateSwiperVideoState(index, { active: true, playing: false, currentTime: 0 });
				const session = this.getSwiperVideoState(index).session;
				const attempt = this.getSwiperVideoLoading(index).attempt;
				this.$nextTick(() => {
					if (!this.isSwiperVideoTokenCurrent(index, session, attempt)) return;
					try { uni.createVideoContext(`video-swiper-${index}`, this).play(); }
					catch (error) { this.advanceSwiperVideoLoading(index, 'error'); }
				});
			},
			onSwiperVideoCoverTap(e) {
				const index = this.getSwiperVideoEventIndex(e);
				if (index < 0) return;
				if (this.getSwiperVideoLoading(index).status === 'error') this.retrySwiperVideo(index);
				else this.toggleSwiperVideo(index);
			},
            getSwiperVideoWantsPlaying(index) {
                if (this.productVideoPageHidden || this.showProductVideoPlayer) return false;
                const state = this.getSwiperVideoState(index);
                const restore = (this.inlineVideoRestoreStates || {})[index];
                return !!state.playing || !!(restore && restore.session === state.session && !restore.started && restore.wantsPlaying);
            },
            getSwiperVideoInitialTime(index) {
                const restore = (this.inlineVideoRestoreStates || {})[index];
                return restore && restore.session === this.getSwiperVideoState(index).session ? Math.max(0, Number(restore.time) || 0) : 0;
            },
			getSwiperVideoState(index) {
				return this.swiperVideoStates[index] || {
					currentTime: 0,
					duration: 0,
					playing: false,
					session: 0,
					active: false
				};
			},
			updateSwiperVideoState(index, patch) {
				const current = this.getSwiperVideoState(index);
				this.$set(this.swiperVideoStates, index, {
					...current,
					...patch
				});
			},
			getSwiperVideoProgress(index) {
				const state = this.getSwiperVideoState(index);
				if (!state.duration) return 0;
				return Math.min(100, Math.max(0, state.currentTime / state.duration * 100));
			},
			toggleSwiperVideo(index) {
				const state = this.getSwiperVideoState(index);
				if (this.getSwiperVideoLoading(index).status === 'error') {
					this.retrySwiperVideo(index);
					return;
				}
				try {
					const ctx = uni.createVideoContext(`video-swiper-${index}`, this);
					if (state.playing) {
						ctx.pause();
						this.advanceSwiperVideoLoading(index, 'pause');
					} else {
						this.updateSwiperVideoState(index, { active: true });
						this.advanceSwiperVideoLoading(index, 'play');
						const session = this.getSwiperVideoState(index).session;
						const attempt = this.getSwiperVideoLoading(index).attempt;
						this.$nextTick(() => {
							if (this.isSwiperVideoTokenCurrent(index, session, attempt)) ctx.play();
						});
					}
				} catch (e) {}
			},
			onSwiperVideoToggleTap(e) {
				const index = Number(e && e.currentTarget && e.currentTarget.dataset ? e.currentTarget.dataset.index : -1);
				if (index < 0) return;
				this.toggleSwiperVideo(index);
			},
			activateAppSwiperVideo(e) {
				const index = Number(e && e.currentTarget && e.currentTarget.dataset ? e.currentTarget.dataset.index : -1);
				if (index < 0) return;
				const media = (this.productMediaList || [])[index];
				if (!media || media.fileType !== 'video') return;
				const state = this.getSwiperVideoState(index);
				const ended = state.duration > 0 && state.currentTime >= state.duration - 0.1;
				this.updateSwiperVideoState(index, { active: true, currentTime: ended ? 0 : state.currentTime });
				this.openProductVideoPlayer(media, index);
				this.productVideoWantsPlaying = true;
				this.advanceProductVideoLoading('play');
			},
			onProductDetailScroll(e) {
				const scrollTop = e && e.detail ? Number(e.detail.scrollTop || 0) : 0;
				this.productDetailScrollTop = scrollTop;
				// 仅内嵌视频完全离屏时暂停；轻微上拉不卸载节点、不丢失进度，也不抢占纵向滚动。
				// #ifndef APP-PLUS
				if (!this.isProductDetailStyle2 && !this.showProductVideoPlayer && this.getSwiperVideoWantsPlaying(this.currentIndex)) {
					// 缓存容器宽度，避免每帧滚动同步读取设备信息。
					if (!this.swiperMainSizePx) this.updateSwiperMainSize();
					if (scrollTop >= this.swiperMainSizePx * 640 / 750) {
						this.pauseSwiperVideo(this.currentIndex);
						const restore = (this.inlineVideoRestoreStates || {})[this.currentIndex];
						if (restore) this.$set(this.inlineVideoRestoreStates, this.currentIndex, { ...restore, wantsPlaying: false });
					}
				}
				// #endif
			},
			onSwiperVideoSliderChange(e) {
				const index = Number(e && e.currentTarget && e.currentTarget.dataset ? e.currentTarget.dataset.index : -1);
				if (index < 0) return;
				this.onSwiperVideoSeek(index, e);
			},
			onSwiperVideoFullscreenTap(e) {
				const index = Number(e && e.currentTarget && e.currentTarget.dataset ? e.currentTarget.dataset.index : -1);
				if (index < 0) return;
				const media = this.productMediaList && this.productMediaList[index];
				this.openProductVideoPlayer(media, index);
			},
			getSwiperVideoEventIndex(e) {
				const dataset = e && e.currentTarget && e.currentTarget.dataset;
				const index = Number(dataset ? dataset.index : -1);
				if (this.showProductVideoPlayer && index === this.activeSwiperVideoIndex) return -1;
                if (index < 0 || !dataset || dataset.session === undefined) return index;
				return this.isSwiperVideoTokenCurrent(index, Number(dataset.session), Number(dataset.attempt)) ? index : -1;
			},
			isSwiperVideoTokenCurrent(index, session, attempt) {
				const state = this.getSwiperVideoState(index);
				let mounted = this.shouldMountSwiperVideo(index);
				return mounted && session === state.session && attempt === this.getSwiperVideoLoading(index).attempt;
			},
			onSwiperVideoTimeUpdate(e) {
				const index = this.getSwiperVideoEventIndex(e);
				if (index < 0) return;
				const detail = e && e.detail ? e.detail : {};
				const patch = {};
				if (typeof detail.currentTime === 'number') patch.currentTime = detail.currentTime;
				if (typeof detail.duration === 'number' && detail.duration > 0) patch.duration = detail.duration;
				this.updateSwiperVideoState(index, patch);
				this.advanceSwiperVideoLoading(index, 'timeupdate', detail);
			},
			onSwiperVideoLoaded(e) {
				const index = this.getSwiperVideoEventIndex(e);
				if (index < 0) return;
				const detail = e && e.detail ? e.detail : {};
				this.advanceSwiperVideoLoading(index, 'metadata', detail);
				if (typeof detail.duration === 'number' && detail.duration > 0) {
					this.updateSwiperVideoState(index, { duration: detail.duration });
				}
                const restore = (this.inlineVideoRestoreStates || {})[index];
                if (restore && !restore.applied && restore.session === this.getSwiperVideoState(index).session) {
                    restore.applied = true;
                    const duration = Number(detail.duration) || this.getSwiperVideoState(index).duration;
                    const time = duration > 0 && restore.time >= duration - 0.1 ? 0 : restore.time;
                    try {
                        const ctx = uni.createVideoContext(`video-swiper-${index}`, this);
                        if (time > 0) ctx.seek(time);
                        if (restore.wantsPlaying && !this.productVideoPageHidden) ctx.play();
                    } catch (error) { this.advanceSwiperVideoLoading(index, 'error'); }
                }
			},
			onSwiperVideoPlay(e) {
				const index = this.getSwiperVideoEventIndex(e);
				if (index < 0) return;
				this.updateSwiperVideoState(index, { playing: true });
                const restore = (this.inlineVideoRestoreStates || {})[index];
                if (restore && restore.session === this.getSwiperVideoState(index).session) restore.started = true;
				this.advanceSwiperVideoLoading(index, 'play');
			},
			onSwiperVideoPause(e) {
				const index = this.getSwiperVideoEventIndex(e);
				if (index < 0) return;
				this.updateSwiperVideoState(index, { playing: false });
				this.advanceSwiperVideoLoading(index, 'pause');
			},
			onSwiperVideoEnded(e) {
				const index = this.getSwiperVideoEventIndex(e);
				if (index < 0) return;
				this.updateSwiperVideoState(index, { currentTime: 0, playing: false });
				this.advanceSwiperVideoLoading(index, 'ended');
			},
			onSwiperVideoSeek(index, e) {
				const state = this.getSwiperVideoState(index);
				if (!state.duration) return;
				const value = e && e.detail ? Number(e.detail.value) : 0;
				const nextTime = state.duration * Math.max(0, Math.min(100, value)) / 100;
				this.updateSwiperVideoState(index, { currentTime: nextTime });
				try {
					const ctx = uni.createVideoContext(`video-swiper-${index}`, this);
					ctx.seek(nextTime);
				} catch (err) {}
			},
			pauseSwiperVideo(index) {
				if (index === undefined || index === null || index < 0) return;
				// #ifndef APP-PLUS
				try {
					const ctx = uni.createVideoContext(`video-swiper-${index}`, this);
					ctx.pause();
				} catch (e) {}
				// #endif
				this.updateSwiperVideoState(index, { playing: false, active: false });
				this.advanceSwiperVideoLoading(index, 'pause');
			},
			onProductVideoTimeUpdate(e) {
				if (!this.isProductVideoEventCurrent(e)) return;
				const detail = e && e.detail ? e.detail : {};
                this.advanceProductVideoLoading('timeupdate', detail);
				if (typeof detail.currentTime === 'number') {
					this.videoCurrentTime = detail.currentTime;
				}
				if (typeof detail.duration === 'number' && detail.duration > 0) {
					this.videoDuration = detail.duration;
				}
			},
			onProductVideoLoaded(e) {
				if (!this.isProductVideoEventCurrent(e)) return;
				const detail = e && e.detail ? e.detail : {};
				this.advanceProductVideoLoading('metadata', detail);
                this.productVideoReady = true;
				if (typeof detail.duration === 'number' && detail.duration > 0) {
					this.videoDuration = detail.duration;
				}
                this.restoreProductVideoAfterReady();
				// 只记录视频原始尺寸，不依据宽高自动横屏。
				// 微信 loadedmetadata 事件字段可能为 videoWidth/videoHeight 或 width/height，都兼容；
				// 都缺失时用 uni.getVideoInfo 兜底。
				const w = typeof detail.videoWidth === 'number' ? detail.videoWidth : detail.width;
				const h = typeof detail.videoHeight === 'number' ? detail.videoHeight : detail.height;
				if (typeof w === 'number' && typeof h === 'number' && w > 0 && h > 0) {
					this.videoNaturalW = w;
					this.videoNaturalH = h;

				} else if (this.activeVideoMedia && this.activeVideoMedia.fileUrl) {
					this.detectProductVideoOrientation(this.getImageUrl(this.activeVideoMedia.fileUrl));
				}
			},
			// 读取视频宽高用于尺寸信息，不改变播放方向
			detectProductVideoOrientation(src) {
				if (!src) return;
				const session = this.productVideoSession;
				try {
					uni.getVideoInfo({
						src,
						success: (res) => {
							if (!this.showProductVideoPlayer || session !== this.productVideoSession) return;
							if (res && typeof res.width === 'number' && res.height > 0) {
								this.videoNaturalW = res.width;
								this.videoNaturalH = res.height;

						}
						}
					});
				} catch (err) {}
			},
            // 原生横屏只由用户点击触发，布局保持视频比例，不旋转外层页面。
            onProductVideoFullscreenChange(e) {
                if (!this.isProductVideoEventCurrent(e)) return;
                this.clearProductVideoFullscreenTimer();
                this.isPlayerLandscape = !!(e && e.detail && e.detail.fullScreen);
            },
            onProductVideoBack() {
                if (this.isPlayerLandscape) {
                    this.getProductVideoContext().exitFullScreen();
                } else this.closeProductVideoPlayer();
            },
            onProductVideoZoom() {
                if (!this.showProductVideoPlayer) return;
                try {
                    const ctx = this.getProductVideoContext();
                    if (this.isPlayerLandscape) ctx.exitFullScreen();
                    else {
                        this.clearProductVideoFullscreenTimer();
                        const session = this.productVideoSession;
                        ctx.requestFullScreen({ direction: 90 });
                        // 开发者工具可能禁止原生fullscreen，不以CSS旋转假装切换成功。
                        this.productVideoFullscreenTimer = setTimeout(() => {
                            this.productVideoFullscreenTimer = null;
                            if (this.showProductVideoPlayer && !this.productVideoPageHidden && session === this.productVideoSession && !this.isPlayerLandscape) {
                                uni.showToast({ title: '未能进入横屏，请在微信真机中重试', icon: 'none' });
                            }
                        }, 2500);
                    }
                } catch (error) {
                    uni.showToast({ title: '当前环境暂不支持横屏，请在手机上重试', icon: 'none' });
                }
            },
            onProductVideoSeek(e) {
                const value = Number(e && e.detail && e.detail.value);
                if (!(this.videoDuration > 0) || !Number.isFinite(value)) return;
                const nextTime = this.videoDuration * Math.max(0, Math.min(100, value)) / 100;
                this.videoCurrentTime = nextTime;
                try { this.getProductVideoContext().seek(nextTime); } catch (err) {}
            },
			formatVideoTime(seconds) {
				const total = Math.max(0, Math.floor(Number(seconds) || 0));
				const m = Math.floor(total / 60);
				const s = total % 60;
				return `${m}:${s < 10 ? '0' : ''}${s}`;
			},
			async toggleProductCollection() {
				const productId = this.goodsData && this.goodsData.id;
				if (!productId || this.collectionPending) return;
				if (!this.ensureLoginForGuest('collect')) return;

				if (!uni.getStorageSync('token')) {
					this.loginGuideTitle = '请先登录';
					this.loginGuideDesc = '登录后即可收藏商品';
					this.showLoginGuide = true;
					return;
				}

				this.collectionPending = true;
				try {
					const res = await post('/product/collect', { productId }, { showLoading: false });
					const succeeded = !!(res && (res.success === true || res.code === 200 || res.data === true));
					if (!succeeded) {
						throw new Error((res && (res.message || res.msg)) || '操作失败');
					}

					const nextStatus = !this.isProductCollected;
					this.$set(this.goodsData, 'isCollection', nextStatus);
					this.$set(this.goodsData, 'isCollected', nextStatus);
					uni.showToast({
						title: nextStatus ? '收藏成功' : '已取消收藏',
						icon: 'success'
					});
				} catch (error) {
					uni.showToast({
						title: (error && (error.message || error.errMsg)) || '操作失败',
						icon: 'none'
					});
				} finally {
					this.collectionPending = false;
				}
			},
			// 获取收藏状态
			// getCollectionStatus() {
			//   get(`/productCollection/isCollection/${this.goodsData.id}`)
			//     .then(res => {
			//       if (res.code === 200) {
			//         this.goodsData.isCollection = res.data;
			//       }
			//     })
			//     .catch(err => {
			//       console.error('获取收藏状态失败:', err);
			//     });
			// },
			shareGoods() {
				this.currentShareItem = this.goodsData;
				const shareData = this.prepareShareData();
				if (shareData) {
					this.shareData = {
						title: shareData.title,
						path: shareData.path,
						image: shareData.imageUrl
					};
				} else {
					this.shareData = {
						title: this.goodsData.name,
						path: `/subpages/shop/productDetail/productDetail?id=${this.goodsData.id}`,
						image: this.goodsData.images && this.goodsData.images[0] ? this.getImageUrl(this.goodsData
							.images[0]) : ''
					};
				}
			},
			async handleQuickShare(item) {
				const token = uni.getStorageSync('token');
				if (!token && !this.guestShopMode) {
					uni.showToast({
						title: '请先登录',
						icon: 'none'
					});
					return;
				}

				this.currentShareItem = item;
				this.shareImageUrl = '';
				this.showSharePopup = true;
				this.generateShareImage(item);
			},
			closeSharePopup() {
				this.showSharePopup = false;
			},
			onSharePopupClose() {
				this.showSharePopup = false;
			},
			hideBottomBar() {
				if (!isTabBarPage()) return;
				try {
					if (typeof uni.hideTabBar === 'function') {
						uni.hideTabBar({
							animation: true
						});
					}
				} catch (e) {}
			},
			showBottomBar() {
				if (!isTabBarPage()) return;
				try {
					if (typeof uni.showTabBar === 'function') {
						uni.showTabBar({
							animation: true
						});
					}
				} catch (e) {}
			},
			prepareShareData() {
				if (!this.currentShareItem) return null;
				let imageUrl = (this.currentShareItem.images && this.currentShareItem.images[0]) ? this.getImageUrl(this
					.currentShareItem.images[0]) : '/static/share.jpg';
				if (this.shareImageUrl) {
					imageUrl = this.shareImageUrl;
				}

				const path = buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
					id: this.currentShareItem.id,
					userId: this.getProductOwnerId(this.currentShareItem),
					shopUserId: this.getProductOwnerId(this.currentShareItem),
					shopLink: this.getEffectiveShareShopLink(),
					from: 'share'
				});
				const rawTitle = (this.currentShareItem && this.currentShareItem.description ? String(this.currentShareItem
					.description) : (this.currentShareItem && this.currentShareItem.name ? String(this
					.currentShareItem.name) : '商品'));
				const cleanTitle = rawTitle.replace(/\s+/g, ' ').trim().slice(0, 30);
				const title = cleanTitle;
				return {
					title,
					desc: this.currentShareItem.description || '分享一个好商品',
					imageUrl,
					path
				};
			},
			async generateShareImage(item) {
				if (this.isGeneratingShareImage) return;
				this.isGeneratingShareImage = true;
				try {
					const rawImageUrl = (item.images && item.images[0]) ? this.getImageUrl(item.images[0]) : '';
					if (!rawImageUrl) {
						this.isGeneratingShareImage = false;
						return;
					}

					const canvasW = 500;
					const canvasH = 400;
					const footerH = 80;
					const imageH = canvasH - footerH;

					const ctx = uni.createCanvasContext('shareCanvas', this);

					ctx.setFillStyle('#ffffff');
					ctx.fillRect(0, 0, canvasW, canvasH);

					const imgInfo = await this.getImageInfo(rawImageUrl);
					const imgRatio = imgInfo.width / imgInfo.height;
					const targetRatio = canvasW / imageH;

					let sWidth, sHeight, sx, sy;
					if (imgRatio > targetRatio) {
						sHeight = imgInfo.height;
						sWidth = sHeight * targetRatio;
						sy = 0;
						sx = (imgInfo.width - sWidth) / 2;
					} else {
						sWidth = imgInfo.width;
						sHeight = sWidth / targetRatio;
						sx = 0;
						sy = (imgInfo.height - sHeight) / 2;
					}

					ctx.drawImage(imgInfo.path, sx, sy, sWidth, sHeight, 0, 0, canvasW, imageH);

					const price = item.displayPrice || item.price || 0;
					const priceText = `¥${price}`;

					ctx.setFillStyle('#e64340');
					ctx.setFontSize(40);
					ctx.font = 'bold 40px sans-serif';
					ctx.fillText(priceText, 20, imageH + 55);

					ctx.draw(false, () => {
						setTimeout(() => {
							uni.canvasToTempFilePath({
								canvasId: 'shareCanvas',
								width: canvasW,
								height: canvasH,
								destWidth: canvasW,
								destHeight: canvasH,
								success: (res) => {
									this.shareImageUrl = res.tempFilePath;
									this.$set(item, 'shareImage', res.tempFilePath);
									if (this.currentShareItem && this.currentShareItem
										.id === item.id) {
										this.$set(this.currentShareItem, 'shareImage', res
											.tempFilePath);
									}
									this.isGeneratingShareImage = false;
								},
								fail: () => {
									this.isGeneratingShareImage = false;
								}
							}, this);
						}, 200);
					});
				} catch (e) {
					this.isGeneratingShareImage = false;
				}
			},
			getImageInfo(src) {
				return new Promise((resolve, reject) => {
					uni.getImageInfo({
						src,
						success: resolve,
						fail: reject
					});
				});
			},
			saveImageToAlbum(url) {
				return new Promise((resolve, reject) => {
					// #ifdef MP-WEIXIN
					uni.getImageInfo({
						src: url,
						success: (info) => {
							uni.saveImageToPhotosAlbum({
								filePath: info.path,
								success: () => resolve(),
								fail: (err) => reject(err)
							});
						},
						fail: (err) => reject(err)
					});
					// #endif
					// #ifndef MP-WEIXIN
					uni.downloadFile({
						url: url,
						success: (res) => {
							if (res.statusCode === 200) {
								uni.saveImageToPhotosAlbum({
									filePath: res.tempFilePath,
									success: () => resolve(),
									fail: (err) => reject(err)
								});
							} else {
								reject(new Error('下载失败'));
							}
						},
						fail: (err) => reject(err)
					});
					// #endif
				});
			},
			//  一键转存图片缓存
			normalizeMediaListInputForTransfer(value) {
				if (value === null || value === undefined) return [];
				if (Array.isArray(value)) {
					return value
						.map((item) => {
							if (!item) return '';
							if (typeof item === 'object') {
								return (item.url ?? item.src ?? item.path ?? item.filePath ?? item.image ?? item.img ??
									'').toString().trim();
							}
							return String(item).trim();
						})
						.filter(Boolean);
				}
				if (typeof value === 'object') {
					const u = value.url ?? value.src ?? value.path ?? value.filePath ?? value.image ?? value.img;
					if (!u) return [];
					return [String(u).trim()].filter(Boolean);
				}
				if (typeof value === 'string') {
					const t = value.trim();
					if (!t) return [];
					if (t.startsWith('[') || t.startsWith('{')) {
						try {
							return this.normalizeMediaListInputForTransfer(JSON.parse(t));
						} catch (e) {
							// ignore
						}
					}
					if (t.includes(',')) {
						return t.split(',').map(s => s.trim()).filter(Boolean);
					}
					return [t];
				}
				return [];
			},
			downloadToTemp(url) {
				return new Promise((resolve, reject) => {
					uni.downloadFile({
						url,
						success: (res) => {
							if (res.statusCode === 200 && res.tempFilePath) {
								resolve(res.tempFilePath);
							} else {
								reject({
									message: 'downloadFile status not 200',
									statusCode: res.statusCode
								});
							}
						},
						fail: reject,
					});
				});
			},
			/**
			 * 【2026-10-29 新增】从"已上传的媒体列表 + docId 列表"里挑出主图 docId。
			 *
			 * 规则：取第一张「非视频」媒体对应的 docId；全是视频时返回 null
			 * （由后端 ensureVideoProductCoverImage 抽帧生成封面图并作为主图）。
			 * 为什么要这样：主图写 mp4 的 docId 会让列表封面/分享封面拿不到图，
			 * 图搜也没有可向量化的图片 → 表现为"转存后图片识别不到"。
			 */
			pickTransferMainImageDocId(mediaList, docIds) {
				const list = Array.isArray(mediaList) ? mediaList : [];
				const ids = Array.isArray(docIds) ? docIds : [];
				for (let i = 0; i < list.length && i < ids.length; i++) {
					const id = Number(ids[i]);
					if (!Number.isFinite(id) || id <= 0) continue;
					if (!this.isVideoUrl(list[i])) return id;
				}
				return null;
			},
			async uploadMediaListForTransfer(rawList) {
				const inputList = this.normalizeMediaListInputForTransfer(rawList);
				const list = (inputList || []).filter(Boolean).slice(0, 9);
				if (!list.length) return {
					uploadedList: [],
					uploadedDocIds: []
				};

				const uploadedList = [];
				const uploadedDocIds = [];

				for (let i = 0; i < list.length; i++) {
					const raw = list[i];
					const normalizedUrl = this.getImageUrl(raw);
					if (!normalizedUrl || typeof normalizedUrl !== 'string') continue;

					let docId = null;
					let filePathOrUrl = '';

					try {
						const result = await this.$image.uploadFromUrl(normalizedUrl.trim(), 'images/product', 3);
						if (result && result.code === 200 && result.data) {
							docId = result.data.docId ?? result.data.id ?? null;
							filePathOrUrl = result.data.filePath ?? result.data.path ?? result.data.url ?? '';
						}
					} catch (e) {
						// ignore，走回退
					}

					if (!docId) {
						try {
							const tempFilePath = await this.downloadToTemp(normalizedUrl.trim());
							const upRes = await this.$image.upload(
								'/local-file/upload/dto',
								tempFilePath, {
									path: 'images/product',
									sourceType: 3
								}, {
									showLoading: false
								}
							);
							if (upRes && upRes.data) {
								docId = upRes.data.docId ?? upRes.data.id ?? null;
								filePathOrUrl = upRes.data.filePath ?? upRes.data.path ?? upRes.data.url ?? '';
							}
						} catch (e2) {
							// ignore，仍然用 normalizedUrl 兜底展示
						}
					}

					// 只在“上传成功且拿到 docId + 可展示路径”时才写入缓存
					const n = Number(docId);
					const ok = Number.isFinite(n) && n > 0;
					if (ok && filePathOrUrl) {
						uploadedDocIds.push(n);
						uploadedList.push(this.getImageUrl(filePathOrUrl));
					}
				}

				return {
					uploadedList,
					uploadedDocIds: uploadedDocIds.filter(Boolean)
				};
			},
			async cacheTransferMediaForItem(item) {
				const transferId = item && item.id ? item.id : null;
				if (!transferId) return;

				const storageKey = `transferProduct_media_${transferId}`;
				const existed = uni.getStorageSync(storageKey);
				if (existed && existed.__mediaUploaded && Array.isArray(existed.imageList) && existed.imageList
					.length > 0) {
					return;
				}

				const rawImageList = item.imageList ?? item.images ?? item.image ?? item.imageUrls ?? item.picUrls ??
					'';
				const rawDetailList = item.detailList ?? item.detailImages ?? item.detailImageList ?? item
					.detailImagesList ?? item.detailImage ?? '';

				uni.showLoading({
					title: '转存图片中...',
					mask: true
				});
				try {
					const imagesRes = await this.uploadMediaListForTransfer(rawImageList);
					const detailRes = await this.uploadMediaListForTransfer(rawDetailList);

					uni.setStorageSync(storageKey, {
						imageList: imagesRes.uploadedList,
						detailList: detailRes.uploadedList,
						imageDocIds: imagesRes.uploadedDocIds,
						detailDocIds: detailRes.uploadedDocIds,
						// 2026-10-29：主图 doc 必须是「图片」，视频项（mp4）不能当主图。
						// 原来直接取 uploadedDocIds[0]，视频商品就成了 mp4 的 docId，
						// 转存后列表没封面、图搜也没有可向量化的图片（= 图片识别不到）。
						mainImageDocId: this.pickTransferMainImageDocId(imagesRes.uploadedList,
							imagesRes.uploadedDocIds),
						__mediaUploaded: true,
						__mediaUploadedAt: Date.now(),
					});
				} catch (e) {

					throw e;
				} finally {
					uni.hideLoading();
				}
			},
			/**
			 * 一键转存商品
			 * 跳转到转存页面
			 */
			async transferProduct() {
				const transferUrl = `/subpages/shop/transferProduct/transferProduct?transferId=${encodeURIComponent(this.goodsData && this.goodsData.id)}&displayPrice=${encodeURIComponent(this.displayPriceText || '')}&displayPriceNum=${encodeURIComponent(parseFirstNumber(this.displayPriceText) || 0)}&displayPriceLabel=${encodeURIComponent((this.goodsData && this.goodsData.displayPriceLabel) ? String(this.goodsData.displayPriceLabel) : '')}`;
				// 需求 8：一键转存先走访客门控；模式2 的 pathOverride 带当前商品与价格参数，
				// 避免目标小程序落到不带 transferId 的静态默认页。
				if (!this.ensureLoginForGuest('transfer', { pathOverride: transferUrl })) return;
				const token = uni.getStorageSync('token');
				if (!token) {
					uni.showToast({
						title: '请先登录',
						icon: 'none'
					});
					return;
				}

				const currentUserId = getCurrentUserId();
				if (this.goodsData && String(this.goodsData.createUserId) === String(currentUserId)) {
					uni.showToast({
						title: '这是您自己的商品',
						icon: 'none'
					});
					return;
				}

				// // 点击转存：先把图片 download/upload 后结果写入 storage（避免外链后续不可用）
				// try {
				// 	await this.cacheTransferMediaForItem(this.goodsData);
				// } catch (e) {}

				uni.navigateTo({
					url: transferUrl,
					fail: (err) => {
						console.error('跳转转存页面失败:', err);
						uni.showToast({
							title: '跳转失败，请重试',
							icon: 'none'
						});
					}
				});
			},
			/**
			 * 跳转到购物车
			 */
			viewCart() {
				if (!this.ensureLoginForGuest("cart")) return;
				uni.switchTab({
					url: "/pages/ShoppingCart/ShoppingCart",
					fail: (err) => {
						console.error("[购物车跳转] 失败:", err);
						uni.showToast({
							title: "跳转失败，请重试",
							icon: "none",
						});
					},
				});
			},

			/**
			 * 加入购物车
			 * 如果已选择规格且对话框已打开,对话框会自动处理添加购物车逻辑
			 * 否则打开规格选择对话框
			 */
			addToCart() {
				if (!this.ensureLoginForGuest('cart')) return;
				console.log('[购物车] 点击加入购物车按钮');
				console.log('[购物车] 当前商品:', {
					id: this.goodsData.id,
					name: this.goodsData.name,
					hasSpecDetailList: !!this.goodsData.specDetailList
				});

				// 打开规格选择对话框 (cart 模式)
				// 对话框的 handleCart() 方法会处理实际的购物车添加逻辑
				if (this.$refs.selectSpecDialog) {
					console.log('[购物车] 找到selectSpecDialog组件，调用open方法');
					this.$refs.selectSpecDialog.open("cart");
				} else {
					console.error('[购物车] selectSpecDialog组件未加载');
					uni.showToast({
						title: '系统异常，请重试',
						icon: 'none'
					});
				}
			},

			/**
			 * 处理购物车添加成功事件
			 * @param {Object} productData - 添加的商品数据
			 */
			handleAddToCartSuccess(productData) {
				// 可以在此处更新购物车角标数量
				// 可以触发购物车列表刷新等操作
			},

			buyNow() {
				if (!this.ensureLoginForGuest('buy')) return;
				if (this.$refs.selectSpecDialog) {
					this.$refs.selectSpecDialog.open("buy");
					return;
				}
				uni.showToast({
					title: '系统异常，请重试',
					icon: 'none'
				});
			},
			// 开单（卖家给买家下单）
			handleCreateOrder() {
				if (!this.ensureLoginForGuest('buy')) return;
				const pid = (this.goodsData && this.goodsData.id) || this.id;
				if (!pid) {
					uni.showToast({ title: '商品信息缺失', icon: 'none' });
					return;
				}
				uni.navigateTo({
					url: `/subpages/order/merchantBill?productId=${pid}`,
					fail: () => {
						uni.showToast({ title: '打开开单页失败', icon: 'none' });
					}
				});
			},

			onBackClick() {
				if (this.fromShare) {
					uni.navigateBack({
						fail: () => backToShareShopRoot({ redirect: true })
					});
					return;
				}
				uni.navigateBack({
					fail: () => {
						uni.reLaunch({
							url: "/pages/index/index",
						});
					},
				});
			},



			parseSpecData() {
				try {
					const product = this.goodsData || {};
					const groups = transformSpecData(product.specDetailList);
					if (groups && groups.length > 0) {
						const colors = groups.map(g => g && g.name).filter(Boolean);
						this.specData.colorOptions = colors;

						const nextColor = product.selectedColor || this.specData.selectedColor || colors[0] || null;
						this.specData.selectedColor = nextColor;
						this.goodsData.selectedColor = nextColor;

						const activeGroup = groups.find(g => g && String(g.name) === String(nextColor)) || groups[0];
						const sizes = Array.from(new Set((activeGroup && activeGroup.sizes ? activeGroup.sizes : [])
							.map(s => s && s.size)
							.filter(Boolean)));
						this.specData.sizeOptions = sizes;

						const nextSize = product.selectedSize || this.specData.selectedSize || sizes[0] || null;
						this.specData.selectedSize = nextSize;
						this.goodsData.selectedSize = nextSize;
						return;
					}

					const specList = product.specList;
					if (!specList) return;

					let parsedSpec;
					// #ifdef H5
					if (Array.isArray(specList)) {
						parsedSpec = specList;
					} else if (typeof specList === 'string' && specList.trim()) {
						parsedSpec = JSON.parse(specList);
					} else {
						return;
					}
					// #endif
					// #ifndef H5
					parsedSpec = JSON.parse(specList);
					// #endif
					if (!Array.isArray(parsedSpec)) return;

					this.specData.colorOptions = [];
					this.specData.sizeOptions = [];
					this.specData.selectedColor = null;
					this.specData.selectedSize = null;

					parsedSpec.forEach(spec => {
						if (spec.key === 'color' || spec.title === '颜色') {
							this.specData.colorOptions = spec.children.map(child => child.name);
							if (spec.children.length > 0) {
								const defaultColor = spec.children.find(child => child.isChecked) || spec.children[
									0];
								this.specData.selectedColor = defaultColor.name;
								this.goodsData.selectedColor = defaultColor.name;
							}
						} else if (spec.key === 'size' || spec.key === 'spec' || spec.title === '尺码') {
							this.specData.sizeOptions = spec.children.map(child => child.name);
							if (spec.children.length > 0) {
								const defaultSize = spec.children.find(child => child.isChecked) || spec.children[
									0];
								this.specData.selectedSize = defaultSize.name;
								this.goodsData.selectedSize = defaultSize.name;
							}
						}
					});
				} catch (error) {
					console.error('解析规格数据失败:', error);
				}
			},

			// 选择颜色
			selectColor(color) {
				this.specData.selectedColor = color;
				this.goodsData.selectedColor = color;

				const groups = transformSpecData(this.goodsData && this.goodsData.specDetailList);
				const activeGroup = groups.find(g => g && String(g.name) === String(color)) || null;
				const sizes = Array.from(new Set((activeGroup && activeGroup.sizes ? activeGroup.sizes : [])
					.map(s => s && s.size)
					.filter(Boolean)));
				this.specData.sizeOptions = sizes;
				if (!sizes.includes(this.specData.selectedSize)) {
					const nextSize = sizes[0] || null;
					this.specData.selectedSize = nextSize;
					this.goodsData.selectedSize = nextSize;
				}
			},

			// 选择尺码
			selectSize(size) {
				this.specData.selectedSize = size;
				this.goodsData.selectedSize = size;
			},

			previewDetailImage(index) {
				if (!this.detailImageList || this.detailImageList.length === 0) return;
				const urls = this.detailImageList.map(img => this.getImageUrl(img));
				uni.previewImage({
					current: index,
					urls: urls
				});
			},

			hasPrice(price) {
				if (price === undefined || price === null || price === '') return false;
				const num = parseFloat(price);
				return !isNaN(num) && num > 0;
			},
			isExtraPriceVisible(priceKey) {
				if (!this.goodsData) return false;
				const currentUserId = getCurrentUserId();
				const ownerUserId = this.goodsData.createUserId || this.goodsData.ownerId;
				const vis = resolvePriceVisibility(this.goodsData, priceKey, currentUserId, ownerUserId);
				return vis.visible;
			},
			getVisibleExtraPriceValue(priceKey) {
				if (!this.isExtraPriceVisible(priceKey)) return null;
				const raw = this.goodsData ? this.goodsData[priceKey] : null;
				if (raw === undefined || raw === null || raw === '') return null;
				return typeof raw === 'object' ? (raw.price ?? raw.value ?? null) : raw;
			},
			getVisibleRemarkValue() {
				if (!this.goodsData) return '';
				const currentUserId = getCurrentUserId();
				const ownerUserId = this.goodsData.createUserId || this.goodsData.ownerId;
				const vis = resolveRemarkVisibility(this.goodsData, currentUserId, ownerUserId);
				if (!vis.visible) return '';
				const raw = this.goodsData.remark;
				if (!raw) return '';
				if (typeof raw === 'object') return raw.remark || raw.text || raw.content || '';
				return String(raw);
			},
			// 播放当前轮播的视频
			playVideo(index) {
				const videoContext = uni.createVideoContext(`video-swiper-${index}`, this);
				videoContext.play();
			},
			//根据输入的数组，计算得到一个IMG对象 list为图片list index为要获取的图片位置，location为获取封面还是原文件
			praseImageListToObjList(list) {
				//先将数组转为对象住宿
				let result = []
				for (var i = 0; i < list.length; i++) {
					const rawItem = list[i];
					const tempUrl = this.getImageUrl(rawItem);
					if (!tempUrl) continue;
					const coverUrlFromItem = rawItem && typeof rawItem === 'object' && !Array.isArray(rawItem)
						? this.getImageUrl(rawItem.coverUrl || rawItem.thumbUrl || rawItem.poster)
						: '';
					//根据链接，先判断是否是视频
					let isVideo = this.isVideoUrl(tempUrl || rawItem)
					if (isVideo) {
						//判断文件是其他人服务器的还是本地服务器的
						const coverUrl = this.getVideoPosterUrl(rawItem && typeof rawItem === 'object'
							? { ...rawItem, fileUrl: tempUrl, fileType: 'video' }
							: { fileUrl: tempUrl, fileType: 'video', coverUrl: coverUrlFromItem });
						result.push({
							fileUrl: tempUrl, //文件地址
							coverUrl: coverUrl, //封面地址
							fileType: "video"
						})
					} else {
						result.push({
							fileUrl: tempUrl, //文件地址
							coverUrl: "", //封面地址
							fileType: "image"
						})
					}
				}
				return result;
			},
			getListThumbUrl(img) {
				const url = this.getImageUrl(img);
				if (!url) return '';
				if (url.includes('.myqcloud.com/') || url.includes('.cos.')) {
					return url.split('?')[0] + '?imageMogr2/thumbnail/400x/format/webp/quality/80';
				}
				return url;
			},
			// 加载商品数据
			// 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
	async refreshData() {
		return this.loadProductData();
	},
	loadProductData() {
				console.log('[加载商品] 开始加载商品ID:', this.id);
				this.privateAccessDenied = false;
				this.productLoadError = false;
				const sameProduct = this.goodsData && String(this.goodsData.id) === String(this.id);
				if (!sameProduct) this.productDetailReady = false;
				if (!this.id) {
					this.showProductMissing();
					return;
				}

				this.fetchProductDetailResponse().then(async res => {
						console.log('[加载商品] 后端响应:', res);

						if (res.code === 200 && res.data) {
							const productData = res.data;
							console.log('[加载商品] 商品数据keys:', Object.keys(productData));
							console.log('[加载商品] 商品数据:', productData);
							if (this.isPrivateProduct(productData) && !this.isCurrentUserProduct(productData)) {
								console.warn('[商品详情] 私密商品拒绝非发布者访问');
								this.showPrivateProductBlocked();
								uni.hideLoading();
								return;
							}
							this.privateAccessDenied = false;

							// ✅ 修复：这里应该是 productData.imageList，不是 productImageList
							// 处理JSON格式的字段
							if (productData.imageList) {
								try {
									productData.images = Array.isArray(productData.imageList)
										? productData.imageList
										: JSON.parse(productData.imageList); // 修复这里
								} catch (e) {
									productData.images = [];
								}

								if (productData.images) {
									for (let i = 0; i < productData.images.length; i++) {

										// 更正 错误url
										if (typeof productData.images[i] !== 'string') continue;
										while (productData.images[i].includes('/files/files/')) {
											productData.images[i] = productData.images[i].replace(/\/files\/files\//g, '/files/');
										}
									}
								}
							} else {
								productData.images = [];
							}

							if (productData.detailList) {
								const normalizedDetailImages = this.normalizeDetailImages(productData.detailList,
									productData.detail);
								const fallbackImages = Array.isArray(productData.images) ? productData.images : [];
								let finalDetailImages = normalizedDetailImages;
								if (finalDetailImages.length === 0) {
									finalDetailImages = fallbackImages;
								} else if (finalDetailImages.length === 1 && fallbackImages.length > 1) {
									finalDetailImages = this.normalizeDetailImages(
										[...finalDetailImages, ...fallbackImages],
										productData.detail
									);
								}
								this.detailImageList = finalDetailImages;
								if (finalDetailImages.length > 0) {
									productData.detail = finalDetailImages
										.map(img => `<img src="${this.getImageUrl(img)}" style="width:100%;">`)
										.join('');
								}
							} else {
								const normalizedDetailImages = this.normalizeDetailImages([], productData.detail);
								const fallbackImages = Array.isArray(productData.images) ? productData.images : [];
								this.detailImageList = normalizedDetailImages.length > 0 ? normalizedDetailImages :
									fallbackImages;
							}

							if (productData.categoryList) {
								try {
									productData.tags = Array.isArray(productData.categoryList)
										? productData.categoryList
										: JSON.parse(productData.categoryList);
								} catch (e) {
									productData.tags = [];
								}
							} else {
								productData.tags = [];
							}

							// 初始化规格选择状态
							productData.selectedColor = null;
							productData.selectedSize = null;

							// 检查后端是否返回了 specDetailList
							if (!productData.specDetailList) {
								console.warn('[加载商品] 后端缺少specDetailList，生成默认规格');
								// 后端缺少 specDetailList，自动生成默认规格
								const defaultSpecDetailList = [{
									specValue: "",
									subSpecValue: "",
									price: productData.price || 0,
									stock: productData.inventory == null || String(productData.inventory).trim() === '' ? 999 : productData.inventory,
									image: productData.images && productData.images.length > 0 ? [productData
										.images[0]
									] : []
								}];

								productData.specDetailList = JSON.stringify(defaultSpecDetailList);
								console.log('[加载商品] 已生成默认specDetailList:', productData.specDetailList);
							} else {
								console.log('[加载商品] 后端返回了specDetailList:', productData.specDetailList);
							}

							// 如果后端没有返回shop字段，保留初始值
							if (!productData.shop) {
								productData.shop = this.goodsData.shop;
							}
							if (this.fromShare && (productData.ownerNickname || productData.ownerAvatar || productData.shopName || productData.shopLogo)) {
								this.shopUserInfo = {
									nickname: productData.ownerNickname || productData.shopName || '',
									userAvatar: productData.ownerAvatar || productData.shopLogo || ''
								};
								this.shopUserInfoLoaded = true;
							}

							console.log('===========')
							console.log(productData)
							// 详情页风格直接取自商品详情接口返回的 goodDetailStyle（服务端已按商品归属算好展示风格），
							// 无需再单独请求 /user/good-detail-style：
							// 自己商品 = 服务端返回的偏好；他人商品 = 服务端返回的对方对外风格
							// 字段缺失时兜底：自己商品读本地缓存，他人商品按 style1
							// 等待期间 productDetailReady=false，不渲染任何商品框架
							const currentUserIdForStyle = getCurrentUserId();
							const isOwnProductForStyle = !!(
								currentUserIdForStyle &&
								productData.createUserId &&
								String(currentUserIdForStyle) === String(productData.createUserId)
							);
							this.isOwnProduct = isOwnProductForStyle;
							const rawServerStyle = productData && productData.goodDetailStyle;
							const serverStyle = rawServerStyle ? normalizeProductDetailStyle(rawServerStyle) : null;
							this.productDetailStyle = serverStyle || this.resolveProductDetailStyle(isOwnProductForStyle);
							// 自己商品：顺手同步本地缓存，作为接口字段偶发缺失时的兜底
							if (isOwnProductForStyle && serverStyle) {
								saveProductDetailStyle(serverStyle);
							}
							// 清空旧数据
							this.productMediaList = [];
							this.newimageList = [];
							this.newvideoList = [];
							this.imageAndVideoPosition.newimagePositionList = [];
							this.imageAndVideoPosition.newvideoPositionList = [];

							// 遍历原始数组
							if (productData.images.length > 0) {
								this.productMediaList = this.praseImageListToObjList(productData.images);
								this.productMediaList.forEach((item, index) => {
									if (item.fileType === 'video') {
										this.newvideoList.push(item.fileUrl);
										this.imageAndVideoPosition.newvideoPositionList.push(index);
									} else {
										this.newimageList.push(item.fileUrl);
										this.imageAndVideoPosition.newimagePositionList.push(index);
									}
								});
							}

							// 从动态列表点击图片进入时，默认选中对应图片
							if (this.initialMediaIndex > 0 && this.productMediaList.length > 0) {
								this.currentIndex = Math.min(this.initialMediaIndex, this.productMediaList.length - 1);
								this.updateScrollPosition();
								this.$nextTick(() => {
									this.swiperRenderKey += 1;
								});
							}

							console.log("分离完成：", {
								图片数: this.newimageList,
								视频数: this.newvideoList
							});
							// 更新商品数据
							this.goodsData = productData;
							this.shippingFeeText = productData.shippingFeeText || '';
							this.notDeliveryTip = productData.notDeliveryTip || '';
							if (productData.shopLink || (productData.shop && productData.shop.shopLink)) {
								this.shareShopLink = this.decodeShareShopLink(productData.shopLink || productData.shop.shopLink);
							}

							// ✅ 解析规格数据
							this.parseSpecData();

							// ✅ 加载店铺信息（用户头像）
							console.log('[店铺头像] createUserId:', productData.createUserId);
							// 判断是否是自己的商品
							const currentUserId = getCurrentUserId();
							const isOwnProduct = !!(
								currentUserId &&
								productData.createUserId &&
								String(currentUserId) === String(productData.createUserId)
							);
							console.log('[商品归属] 是否是自己的商品:', isOwnProduct);
							this.isOwnProduct = isOwnProduct;
							// 首帧风格已在上方「渲染商品主体前」确定，这里不再覆盖 productDetailStyle，
							// 避免他人商品刚拉取到的对外风格被重置回 style1 造成闪烁
							// 更新商品数据
							this.goodsData = productData;
							// 风格已在上方「渲染商品主体前」await 确定（自己=云端偏好/缓存，他人=对方对外风格），
							// 这里无需再触发风格请求
							console.log('[加载商品] 已更新goodsData, 当前风格:', this.productDetailStyle, ', specDetailList存在?', !!this.goodsData.specDetailList);

							// ✅ 解析规格数据
							this.parseSpecData();
							// 风格与商品数据均已就绪，此刻再一次性渲染页面主体（最终风格，避免 style1→style2 闪烁）
							this.productDetailReady = true;

							// ✅ 加载店铺信息（用户头像）
							console.log('[店铺头像] createUserId:', productData.createUserId);
							if (productData.createUserId) {
								this.loadShopUserInfo(productData.createUserId, isOwnProduct);
							}

							console.log("userid", this.userAddress ? this.userAddress.userId : '无用户地址');
							console.log("productData", productData);

							// 之前的代码已经判断过商品归属，这里直接使用isOwnProduct
							console.log('[商品归属] 是否是自己的商品:', isOwnProduct);

							// 检查上新订阅状态
							if (!this.fromShare) {
								this.checkSubscriptionStatus();
							}

							// 访问他人商品时，默认自动关注店铺
							if (!isOwnProduct && productData.createUserId) {
								this.processAutoFollow(productData.createUserId);
							}

							console.log('[加载商品] 数据加载完成');
						} else if (this.fromShare && this.isPrivateAccessResponse(res)) {
							this.showPrivateProductBlocked();
						} else {
							console.error('商品数据格式错误:', res);
							this.showProductMissing();
						}
					})
					.catch(err => {
						console.error('加载商品数据失败:', err);
						this.showProductMissing();
					});
			},
		},
		onLoad(query) {
			query = query || {};
			// 风格不在此处读取：商品详情接口已返回 goodDetailStyle，
			// loadProductData 在渲染商品主体前直接取用（缺失时兜底：自己=本地缓存，他人=style1）
			// 是否从小程序码进入
			if (query.scene) {
				// 扫码进来，解码 scene
				const decoded = decodeURIComponent(query.scene);
				// "userId=1054&id=4318655"
				const params = {};
				decoded.split('&').forEach(p => {
					const [k, v] = p.split('=');
					params[k] = v;
				});
				this.id = this.normalizeRouteProductId(params.id);
				if (!query.shopLink && params.shopLink) query.shopLink = params.shopLink;
				if (!query.userId && params.userId) query.userId = params.userId;
				if (!query.from && params.from) query.from = params.from;
			} else {
				this.id = this.normalizeRouteProductId(query.id);
			}

			// 从动态列表点击图片进入
			const mediaIndex = parseInt(query.mediaIndex, 10);
			this.initialMediaIndex = Number.isInteger(mediaIndex) && mediaIndex > 0 ? mediaIndex : 0;

			this.fromShare = query.from === 'share' || !!query.shopLink;
			if (this.fromShare) {
				const session = initShareShopSession({
					from: 'share',
					shopLink: this.decodeShareShopLink(query.shopLink),
					userId: query.userId,
					shopUserId: query.shopUserId
				});
				this.shareShopLink = this.decodeShareShopLink((session && session.shopLink) || query.shopLink || '');
				const queryUserId = String(query.userId || query.shopUserId || '').trim();
				const sessionUserId = getShareShopUserId();
				if (!this.shareShopLink && (!queryUserId || !sessionUserId || queryUserId === String(sessionUserId))) {
					this.shareShopLink = this.decodeShareShopLink(getShareShopLink());
				}
				if (this.shareShopLink) {
					updateShareShopSession({
						shopLink: this.shareShopLink,
						userId: query.userId || query.shopUserId
					});
				}
			}
			if (this.id) {
				this.loadProductData();
				this.reportProductVisit();
			} else {
				this.showProductMissing();
			}

			// 需求11.1-26：链接店铺访客进入详情页时预读访客按钮登录模式配置（异步，不阻塞商品加载）
			this.syncButtonLoginConfigFromShopHome();

			// 监听地址列表页选择事件
			uni.$on('addressSelected', this.onAddressSelected);

			// 加载默认地址（仅登录用户；分享游客不触发登录拦截）
			if (!this.guestShopMode) {
				post('/address/get-default?addressType=0').then(res => {
					if (res.success && res.data) {
						// 转换后端数据格式为前端格式（与 Vuex store 保持一致）
						this.userAddress = {
							id: res.data.id,
							userId: res.data.userId,
							name: res.data.name,
							mobile: res.data.mobile || res.data.phone,
							region: [res.data.province || '', res.data.city || '', res.data.area || ''],
							address: res.data.address || '',
							isDefault: res.data.isDefault === true || res.data.isDefault === 1
						};
						console.log('[地址] 已加载默认地址:', this.userAddress);
					}
				}).catch(err => {
					console.log('[地址] 加载默认地址失败:', err);
				});
			}
		},
	};
</script>

<style scoped lang="scss">
.similar-search-entry { min-width:96rpx;min-height:64rpx;padding:0 16rpx;border-radius:32rpx;background:rgba(0,0,0,.55);color:#fff;font-size:25rpx;display:flex;align-items:center;justify-content:center; }
.detail-original-price{font-size:24rpx;color:#999;text-decoration:line-through;margin-left:12rpx;}
	.top-icons {
		position: fixed;
		display: flex;
		align-items: center;
		justify-content: space-between;
		left: 30rpx;
		right: 30rpx;
		z-index: 1200;
		// background-color: salmon;

		.left,
		.right {
			display: flex;
			align-items: center;
			gap: 20rpx;
		}

		.icon {
			display: flex;
			align-items: center;
			justify-content: center;
			border-radius: 50%;
			background-color: rgba(0, 0, 0, 0.1922);

			image {
				width: 50%;
				height: 50%;
			}
		}
	}

	.feed-nav-title {
		position: fixed;
		left: 50%;
		transform: translateX(-50%);
		font-size: 32rpx;
		font-weight: 600;
		line-height: 1;
		color: #20242b;
		white-space: nowrap;
		letter-spacing: 0;
	}

	/* 微信首屏视频显示覆盖层返回时，保留导航占位，让旁边切换按钮保持原位置。 */
	.icon--video-placeholder {
		visibility: hidden;
		pointer-events: none;
	}

	.product-detail-root--feed {
		background: #fff;

		.top-icons .icon {
			background: rgba(239, 241, 244, 0.96);
		}

		.product-detail-page {
			background: #fff;
		}

		.action-bar {
			border-top-color: #eef0f3;
			box-shadow: 0 -6rpx 18rpx rgba(31, 38, 49, 0.04);
		}
	}

	.top-icons .detail-style-toggle {
		border: 1rpx solid rgba(255, 255, 255, 0.24);
		box-sizing: border-box;
	}

	.product-detail-root--feed .top-icons .detail-style-toggle {
		border-color: #dbe6ff;
		background: #edf3ff;
	}

	.detail-style-toggle--pressed {
		opacity: 0.7;
		transform: scale(0.94);
	}

	.feed-detail {
		box-sizing: border-box;
		background: #fff;
	}

	.feed-post {
		padding: 5rpx 30rpx 0;
		background: #fff;
	}

	.feed-author-row,
	.feed-author-main,
	.feed-author-meta {
		display: flex;
	}

	.feed-author-row {
		align-items: flex-start;
		min-height: 82rpx;
	}

	.feed-author-main {
		flex: 1;
		min-width: 0;
		align-items: center;
	}

	.feed-author-avatar {
		flex-shrink: 0;
		width: 78rpx;
		height: 78rpx;
		border-radius: 50%;
		background: #f0f1f3;
	}

	.feed-author-avatar--placeholder {
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.feed-author-meta {
		flex: 1;
		min-width: 0;
		margin-left: 18rpx;
		flex-direction: column;
		justify-content: center;
		gap: 6rpx;
	}

	.feed-author-name {
		max-width: 430rpx;
		overflow: hidden;
		font-size: 27rpx;
		font-weight: 600;
		color: #41609d;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.feed-author-time {
		font-size: 22rpx;
		line-height: 32rpx;
		color: #9ba1aa;
	}

	.feed-author-time-row {
		display: flex;
		align-items: center;
		min-height: 32rpx;
	}

	/* 时间轴定位入口：与 DynamicList 列表 .timeline-trigger 统一样式与按压反馈（图标 30，背景按比例缩小） */
	.timeline-trigger {
		flex-shrink: 0;
		display: flex;
		align-items: center;
		justify-content: center;
		width: 46rpx;
		height: 42rpx;
		border-radius: 21rpx;
		background: #f2f4f7;

		&:active {
			background: #e4e9f1;
			transform: scale(0.94);
		}
	}

	.timeline-trigger--pressed {
		background: #e4e9f1;
		transform: scale(0.94);
	}

	/* style2 作者时间行内：图标 26，背景再小一档，与发布时间文字保持间距 */
	.feed-timeline-trigger {
		width: 40rpx;
		height: 36rpx;
		border-radius: 18rpx;
		margin-left: 8rpx;
	}

	.feed-divider {
		flex-shrink: 0;
		width: 1rpx;
		height: 15rpx;
		margin: 0 8rpx;
		background-color: #dcdde0;
	}

	.feed-source-button {
		flex-shrink: 0;
		display: flex;
		align-items: center;
		justify-content: center;
		height: 32rpx;
		padding: 0 10rpx 0 0;
		border-radius: 16rpx;
	}

	.feed-source-button__label {
		margin-left: 4rpx;
		font-size: 23rpx;
		line-height: 1;
		color: #41609d;
		font-weight: 600;
	}

	.feed-source-button--pressed,
	.feed-pressed,
	.feed-media-item--pressed {
		opacity: 0.72;
	}

	.feed-post-body {
		min-width: 0;
		margin-left: 86rpx;
	}

	.feed-copy {
		padding: 0rpx 0 18rpx;
		font-size: 28rpx;
		font-weight: 400;
		line-height: 44rpx;
		color: #1f2329;
		white-space: pre-wrap;
		word-break: break-all;
	}

	.feed-copy-body-shell {
		position: relative;
		line-height: 44rpx;
	}

	.feed-copy-body-shell--collapsed {
		max-height: 264rpx;
		overflow: hidden;
	}

	.feed-copy-title {
		display: block;
		margin-bottom: 8rpx;
		font-size: 28rpx;
		font-weight: 600;
		color: #171a1f;
	}

	.feed-copy-body {
		display: block;
		font-size: 26rpx;
		font-weight: 400;
		color: #1f2329;
	}

	.feed-copy-fade {
		position: absolute;
		right: 0;
		bottom: 0;
		left: 0;
		height: 104rpx;
		background: linear-gradient(180deg, rgba(255, 255, 255, 0) 0%, rgba(255, 255, 255, 0.58) 52%, #fff 100%);
		pointer-events: none;
	}

	.feed-copy-toggle {
		display: flex;
		align-items: center;
		min-width: 96rpx;
		height: 44rpx;
		font-size: 26rpx;
		font-weight: 500;
		line-height: 44rpx;
		color: #41609d;
	}

	.feed-copy-toggle--pressed {
		opacity: 0.68;
	}

	.feed-media-grid {
		display: grid;
		gap: 8rpx;
		width: 100%;
		margin-bottom: 22rpx;
	}

	.feed-media-grid--single {
		display: flex;
		justify-content: flex-start;
		width: fit-content;
	}

	/* 单图：约 320rpx 小图，高度按图片原始比例（由 widthFix 图片撑起），不裁切 */
	.feed-media-grid--single .feed-media-item {
		width: 320rpx;
		height: 350rpx;
		aspect-ratio: auto;
		background: transparent;
		border-radius: 8rpx;
	}

	.feed-media-grid--two {
		grid-template-columns: repeat(2, minmax(0, 1fr));
		max-width: 560rpx;
	}

	.feed-media-grid--three {
		grid-template-columns: repeat(3, minmax(0, 1fr));
	}

	.feed-media-item {
		position: relative;
		width: 100%;
		aspect-ratio: 1 / 1;
		overflow: hidden;
		border-radius: 6rpx;
		background: #eef0f3;
	}

	/* 已下架角标：贴在首图左上角，父级 overflow 裁剪使其贴合圆角 */
	.feed-media-offbadge {
		position: absolute;
		top: 8rpx;
		left: 8rpx;
		z-index: 2;
		display: flex;
		align-items: center;
		padding: 5rpx 14rpx;
		border-radius: 0 0 10rpx 0;
		background: rgba(0, 0, 0, 0.52);
	}

	.feed-media-offbadge text {
		color: #ffffff;
		font-size: 20rpx;
		line-height: 1.2;
		letter-spacing: 1rpx;
	}

	.feed-media-image {
		display: block;
		width: 100%;
		height: 100%;
	}

	.feed-video-play {
		position: absolute;
		top: 50%;
		left: 50%;
		display: flex;
		align-items: center;
		justify-content: center;
		width: 70rpx;
		height: 70rpx;
		border-radius: 50%;
		background: rgba(20, 23, 28, 0.56);
		transform: translate(-50%, -50%);
	}

	.feed-product-summary {
		display: flex;
		align-items: center;
		min-height: 92rpx;
		padding: 10rpx;
		box-sizing: border-box;
		border-radius: 12rpx;
		background: #f7f8fa;
	}

	.feed-product-summary__image {
		flex-shrink: 0;
		width: 72rpx;
		height: 72rpx;
		border-radius: 6rpx;
		background: #e8eaee;
	}

	.feed-product-summary__body {
		flex: 1;
		min-width: 0;
		display: flex;
		flex-direction: column;
		justify-content: center;
		margin-left: 12rpx;
	}

	.feed-product-summary__title {
		display: -webkit-box;
		overflow: hidden;
		font-size: 24rpx;
		font-weight: 600;
		line-height: 32rpx;
		color: #1f2329;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 1;
	}

	.feed-product-summary__price {
		margin-top: 2rpx;
		font-size: 26rpx;
		font-weight: 600;
		color: #e02020;
	}

	.feed-product-summary__price-tag {
		margin-left: 6rpx;
		font-size: 18rpx;
		font-weight: 400;
		color: #999;
	}

	.feed-product-summary__buy-btn {
		flex-shrink: 0;
		display: flex;
		align-items: center;
		height: 48rpx;
		margin-left: 12rpx;
		border-radius: 24rpx;
		overflow: hidden;
	}

	.buy-btn__left {
		display: flex;
		align-items: center;
		justify-content: center;
		width: 48rpx;
		height: 100%;
		background: #9dccff;
	}

	.buy-btn__right {
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 0 18rpx;
		height: 100%;
		font-size: 22rpx;
		font-weight: 600;
		color: #fff;
		background: #4e83f6;
	}

	.buy-btn__right--full {
		flex: 1;
		border-radius: 8rpx;
		padding: 0 28rpx;
	}

	.feed-product-summary__order-btn {
		flex-shrink: 0;
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 6rpx;
		height: 56rpx;
		padding: 0 24rpx;
		margin-left: 16rpx;
		border-radius: 28rpx;
		background: #f0f0f0;
	}

	.order-btn__text {
		font-size: 26rpx;
		font-weight: 500;
		color: #333;
	}

	.feed-product-info-card {
		display: flex;
		flex-direction: column;
		margin-top: 18rpx;
		padding: 20rpx 24rpx;
		border-radius: 16rpx;
		background: #f7f8fa;
	}

	.feed-product-info-card__tag {
		align-self: flex-start;
		margin-bottom: 14rpx;
		padding: 6rpx 20rpx;
		border-radius: 24rpx;
		font-size: 22rpx;
		font-weight: bold;
		color: #333;
		background: #fff;
		border: 1rpx solid #edf0f3;
	}

	.feed-product-info-card__row {
		display: flex;
		align-items: center;
		margin-top: 8rpx;
		font-size: 24rpx;
		font-weight: bold;
	}

	.feed-product-info-card__label {
		flex-shrink: 0;
		font-weight: bold;
		color: #333;
	}

	.feed-product-info-card__value {
		font-weight: bold;
		color: #333;
	}

	.feed-product-attributes {
		display: flex;
		flex-wrap: wrap;
		gap: 10rpx 12rpx;
		margin-top: 18rpx;
	}

	.feed-product-attribute {
		max-width: 100%;
		padding: 8rpx 16rpx;
		box-sizing: border-box;
		border: 1rpx solid #edf0f3;
		border-radius: 24rpx;
		background: #f7f8fa;
		font-size: 23rpx;
		line-height: 30rpx;
		color: #4e5969;
		word-break: break-all;
	}

	.feed-extra-prices,
	.feed-info-block,
	.feed-spec-section {
		margin-top: 24rpx;
		padding-top: 22rpx;
		border-top: 1rpx solid #eef0f3;
	}

	.feed-section-heading {
		display: flex;
		align-items: center;
		justify-content: space-between;
		font-size: 27rpx;
		font-weight: 600;
		color: #2f343c;
	}

	.feed-section-heading--start {
		justify-content: flex-start;
		gap: 14rpx;
	}

	.feed-eye-button {
		display: flex;
		align-items: center;
		justify-content: center;
		width: 56rpx;
		height: 56rpx;
	}

	.feed-price-tags,
	.feed-spec-options {
		display: flex;
		flex-wrap: wrap;
		gap: 12rpx;
	}

	.feed-price-tags {
		margin-top: 14rpx;
	}

	.feed-price-tag,
	.feed-spec-tag {
		padding: 8rpx 16rpx;
		border-radius: 8rpx;
		background: #f3f5f7;
		font-size: 23rpx;
		line-height: 30rpx;
		color: #5f6670;
	}

	.feed-info-block {
		display: flex;
		align-items: center;
		min-height: 88rpx;
	}

	.feed-info-icon {
		flex-shrink: 0;
		width: 36rpx;
		height: 36rpx;
	}

	.feed-info-content {
		flex: 1;
		min-width: 0;
		display: flex;
		flex-direction: column;
		gap: 7rpx;
		margin: 0 18rpx;
	}

	.feed-info-title {
		font-size: 27rpx;
		font-weight: 600;
		color: #30353d;
	}

	.feed-info-value {
		overflow: hidden;
		font-size: 22rpx;
		color: #8b919a;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.feed-spec-row {
		display: flex;
		align-items: flex-start;
		margin-top: 18rpx;
	}

	.feed-spec-label {
		flex-shrink: 0;
		width: 76rpx;
		padding-top: 8rpx;
		font-size: 24rpx;
		color: #7d8491;
	}

	.feed-spec-options {
		flex: 1;
		min-width: 0;
	}

	.feed-spec-tag--selected {
		background: #eaf1ff;
		color: #3576f5;
	}

	.feed-detail-section {
		margin-top: 0;
		padding: 28rpx 30rpx;
		border-top: 1rpx solid #eef0f3;
		background: #fff;
	}

	.feed-detail-section--media {
		padding-right: 0;
		padding-left: 0;
	}

	.feed-detail-section--media .feed-detail-title {
		padding-right: 30rpx;
		padding-left: 30rpx;
	}

	.feed-detail-title {
		margin-bottom: 20rpx;
		font-size: 29rpx;
		font-weight: 600;
		color: #252a31;
	}

	.feed-detail-media,
	.feed-detail-image {
		display: block;
		width: 100%;
	}

	.feed-detail-video {
		position: relative;
		width: 100%;
		height: 520rpx;
		background: #fff;
	}

	.feed-detail-video__poster {
		width: 100%;
		height: 100%;
	}

	.back-icon {
		position: fixed;
		display: flex;
		align-items: center;
		justify-content: center;
		border-radius: 50%;
		background-color: rgba(0, 0, 0, 0.1922);
		left: 30rpx;
		z-index: 1000;
	}

	.swiper-container {
		position: relative;
		width: 750rpx;
		height: 750rpx;
	}

	.product-swiper {
		width: 750rpx;
		height: 750rpx;
	}

	.product-img {
		width: 750rpx;
		height: 750rpx;
		object-fit: cover;
	}

	.product-video-cover {
		width: 100%;
		height: 100%;
		position: relative;
		background: #fff;
	}

	.cover-media {
		position: absolute;
		top: 0;
		left: 0;
		z-index: 10;
		/* 关键：盖住视频 */
	}

	.product-video-poster {
		width: 100%;
		height: 100%;
	}

	.product-video-play {
		position: absolute;
		left: 50%;
		top: 50%;
		transform: translate(-50%, -50%);
		width: 96rpx;
		height: 96rpx;
		border-radius: 50%;
		background: rgba(0, 0, 0, 0.45);
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.product-video-play-icon {
		color: #fff;
		font-size: 38rpx;
	}

	.swiper-top-bar {
		position: absolute;
		left: 0;
		right: 0;
		top: 0;
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 24rpx 20rpx 0 20rpx;
		z-index: 10;
	}

	.swiper-thumb-bar {
		position: absolute;
		left: 0;
		right: 0;
		bottom: 0;
		padding: 15rpx 30rpx;
		background: rgba(0, 0, 0, 0.3);
		z-index: 10;
		display: flex;
		align-items: center;

		.thumb-scroll-view {
			flex: 1;
			width: 0;
			overflow: hidden;

			.thumb-list {
				display: flex;

				flex-wrap: nowrap;
				height: 96rpx;
				padding: 0 10rpx;

				.thumb-img {
					flex-shrink: 0;
					width: 96rpx;
					height: 96rpx;
					border-radius: 12rpx;
					margin: 0 6rpx;
					border: 4rpx solid transparent;
					box-sizing: border-box;
					overflow: hidden;
					position: relative;
					transition: transform 0.2s ease, border-color 0.2s ease;
				}

				.thumb-img.active {
					border-color: #1890ff;
					transform: scale(1.05);
				}

				.thumb-media {
					width: 100%;
					height: 100%;
					display: block;
				}

				.thumb-video {
					width: 100%;
					height: 100%;
					background: #fff;
					display: flex;
					align-items: center;
					justify-content: center;
				}

				.thumb-video-icon {
					color: #fff;
					font-size: 22rpx;
					position: absolute;
				}

				.play-btn {
					position: absolute;
					top: 50%;
					left: 50%;
					transform: translate(-50%, -50%);
					width: 32rpx;
					height: 32rpx;
					border-radius: 50%;
					background: rgba(0, 0, 0, 0.5);
					display: flex;
					align-items: center;
					justify-content: center;

					// 三角形
					&::after {
						content: '';
						width: 0;
						height: 0;
						border-style: solid;
						border-width: 9rpx 0 9rpx 15rpx;
						border-color: transparent transparent transparent #ffffff;
						margin-left: 4rpx;
					}
				}
			}
		}

		/* 图片计数：定位在图片右下角、缩略图条上方 */
		.thumb-count {
            position: static;
			//   background: rgba(0, 0, 0, 0.3);
			//   border-radius: 8rpx;
			padding: 0 14rpx;
			height: 36rpx;
			display: flex;
			align-items: center;
			font-size: 22rpx;
			color: #4F6E8D;
			background: rgba(255, 255, 255, 0.86);
			border-radius: 18rpx;
		}

		/* 时间轴定位入口容器：靠右对齐 */
		.thumb-meta {
			flex-shrink: 0;
			display: flex;
			flex-direction: column;
			align-items: flex-end;
			gap: 6rpx;
		}

		/* 时间轴定位入口：整体右移一点 */
		.thumb-detail-entry {
			flex-shrink: 0;
			margin-right: -30rpx;
			padding: 0 23rpx;
			height: 40rpx;
			display: flex;
			align-items: center;
			color: #0f3784;
			font-size: 28rpx;
			font-weight: 500;
			border-radius: 20rpx;
		}

		.thumb-detail-entry--pressed {
			background: rgba(255, 255, 255, 0.24);
		}
	}

	.extra-price-container {
		margin-top: 10rpx;
		margin-bottom: 10rpx;
		display: flex;
		align-items: center;

		.eye-icon-wrapper {
			padding: 10rpx 20rpx 10rpx 0;
			display: flex;
			align-items: center;
			flex-shrink: 0;
		}

		.extra-prices-inline {
			display: flex;
			flex-wrap: wrap;
			align-items: center;
			gap: 20rpx;

			.price-item {
				display: flex;
				align-items: center;
				font-size: 26rpx;

				.label {
					color: #666;
					margin-right: 4rpx;
				}

				.value {
					color: #333;
					font-weight: bold;
					font-size: 28rpx;
				}
			}

			.no-price-tip {
				font-size: 24rpx;
				color: #999;
			}
		}
	}

	.style1-owner-actions {
		width: 100%;
		white-space: nowrap;
		background: #fff;
		padding: 8rpx 20rpx 0;
		box-sizing: border-box;
	}

	.product-detail-page {
		display: flex;
		flex-direction: column;
		height: 100vh;
		box-sizing: border-box;

		.page-content {
			flex: 1;
			overflow: auto;
			padding-bottom: calc(130rpx + constant(safe-area-inset-bottom));
			padding-bottom: calc(130rpx + env(safe-area-inset-bottom));
		}
	}

	.product-detail-root {
		height: 100vh;
		overflow: hidden;
		position: relative;
		background: #fff;
	}

	.product-detail-boot {
		height: 100vh;
		background: #fff;
	}

	.product-detail-boot__body {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		height: 100vh;
		padding-top: 80rpx;
		box-sizing: border-box;
	}

	.product-detail-boot__text {
		margin-top: 16rpx;
		color: #8b95a7;
		font-size: 26rpx;
	}

	.private-product-blocked {
		position: fixed;
		left: 0;
		right: 0;
		top: 0;
		bottom: 0;
		z-index: 20000;
		background: #f7f8fa;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		padding: 48rpx;
		box-sizing: border-box;
	}

	.private-product-blocked__icon {
		width: 116rpx;
		height: 116rpx;
		border-radius: 50%;
		background: #e9edf3;
		display: flex;
		align-items: center;
		justify-content: center;
		margin-bottom: 28rpx;
	}

	.private-product-blocked__title {
		color: #252a31;
		font-size: 34rpx;
		font-weight: 600;
	}

	.private-product-blocked__desc {
		margin-top: 14rpx;
		color: #8b95a7;
		font-size: 26rpx;
	}

	.private-product-blocked__back {
		margin-top: 48rpx;
		min-width: 220rpx;
		height: 76rpx;
		padding: 0 36rpx;
		border-radius: 38rpx;
		background: #3475f5;
		color: #fff;
		font-size: 28rpx;
		line-height: 76rpx;
		text-align: center;
	}

	.product-swiper {
		width: 750rpx;
		height: 750rpx;
	}

	.price-section {
		background: #fff;
		display: flex;
		align-items: flex-end;
		justify-content: space-between;
		position: relative;
		line-height: 38rpx;
		margin-top: 30rpx;

		.price {
			color: #ff4444;
			font-size: 30rpx;

			text {
				font-size: 48rpx;
				font-weight: bold;
			}
		}

		.sold {
			color: #888;
			font-size: 24rpx;
		}
	}

	.sales-section {
		background: #fff;
		display: flex;
		align-items: center;
		position: relative;
		margin-top: 24rpx;

		.promo {
			color: #ff4444;
			border: 1rpx solid #ff4444;
			border-radius: 4rpx;
			font-size: 28rpx;
			padding: 0rpx 12rpx;
			height: 46rpx;
		}
	}

	.title-section {
		font-size: 28rpx;
		color: #0c0e16;
		line-height: 42rpx;
		margin-top: 30rpx;
		font-weight: bold;
	}

	.title-content {
		display: -webkit-box;
		display: box;
		-webkit-box-orient: vertical;
		box-orient: vertical;
		-webkit-line-clamp: 7;
		line-clamp: 7;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: pre-wrap;
		word-wrap: break-word;
		word-break: break-all;
		line-height: 42rpx;
	}

	.product-publish-meta {
		min-height: 58rpx;
		margin-top: 18rpx;
		display: flex;
		align-items: center;
		gap: 12rpx;
		color: #7d8491;
	}

	.product-publish-meta__avatar {
		width: 54rpx;
		height: 54rpx;
		border-radius: 50%;
		background: #f2f3f5;
		flex-shrink: 0;
	}

	.product-publish-meta__content {
		min-width: 0;
		flex: 1;
		display: flex;
		align-items: center;
		gap: 12rpx;
	}

	.product-publish-meta__name {
		max-width: 260rpx;
		overflow: hidden;
		color: #41609d;
		font-size: 25rpx;
		font-weight: 600;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.product-publish-meta__time {
		color: #a1a7b0;
		font-size: 23rpx;
		white-space: nowrap;
	}

	.description-section {
		background-color: #fff;
		padding: 30rpx;
		margin-bottom: 20rpx;
	}

	.description-text {
		font-size: 26rpx;
		color: #727272;
		line-height: 1.6;
		white-space: pre-wrap;
		word-wrap: break-word;
	}

	.description-expand-btn {
		color: #3a7af6;
		display: inline;
		margin-left: 10rpx;
	}

	.tag {
		display: inline-block;
		background: #d8e5ff;
		color: #6290f7;
		border-radius: 8rpx;
		font-size: 24rpx;
		padding: 0 16rpx;
		height: 53rpx;
		line-height: 53rpx;
		margin-top: 16rpx;
	}

	.share-hidden-canvas {
		position: fixed;
		left: -99999px;
		top: -99999px;
		width: 500px;
		height: 400px;
	}

	/* 地址选择区域 */
	.not-delivery-tip {
		display: block;
		margin-top: 12rpx;
		font-size: 22rpx;
		color: #999;
		line-height: 1.4;
	}

	.address-select-block {
		margin-top: 30rpx;
		background: #fff;
		border-radius: 12rpx;
		padding: 20rpx 0;
		cursor: pointer;
		transition: background 0.2s;

		&:active {
			background: #f0f0f0;
		}

		.address-header {
			display: flex;
			align-items: center;
			margin-bottom: 16rpx;

			.icon {
				width: 30rpx;
				height: 30rpx;
			}

			.label {
				margin-left: 12rpx;
				font-size: 26rpx;
				color: #333;
				font-weight: 500;
			}
		}

		.address-content {
			display: flex;
			align-items: center;
			justify-content: space-between;
			background-color: #f4f4f4;
			border-radius: 12rpx;
			padding: 20rpx 24rpx;

			.address-text {
				flex: 1;
				font-size: 26rpx;
				color: #333;
				line-height: 1.5;

				&.placeholder {
					color: #999;
				}
			}

			.edit-icon {
				width: 28rpx;
				height: 28rpx;
				margin-left: 16rpx;
				flex-shrink: 0;
			}
		}
	}

	.info-section {
		display: flex;
		font-size: 24rpx;
		color: #6e6e6e;

		.icon {
			width: 30rpx;
			height: 30rpx;
		}

		.label {
			margin-left: 30rpx;
		}

		.value {
			flex: 1;
			overflow: hidden;
			margin-left: 20rpx;
		}
	}

	.spec-section {
		background: #fff;
		padding: 0 24rpx;
		margin-top: 20rpx;

		.spec-label {
			display: inline-block;
			color: #6e6e6e;
			font-size: 24rpx;
			margin-left: 16rpx;
		}
	}

	.spec-row {
		display: flex;
		padding-left: 60rpx;
		margin-top: 20rpx;

		.spec-type {
			width: 80rpx;
			color: #666;
			font-size: 24rpx;
			flex-shrink: 0;
			text-align: left;
		}

		.spec-options {
			display: flex;
			flex: 1;
			overflow: hidden;
			flex-wrap: wrap;
			align-items: center;
			gap: 20rpx 14rpx;

			.spec-tag {
				background: #f4f4f4;
				border-radius: 8rpx;
				font-size: 24rpx;
				color: #6e6e6e;
				height: 39rpx;
				line-height: 39rpx;
				padding: 0 18rpx;
			}
		}
	}

	.detail-section {
		background: #fff;
		overflow: hidden;

		.detail-header {
			padding: 40rpx 26rpx 26rpx 26rpx;

			.detail-title {
				font-size: 27rpx;
				font-weight: bold;
				height: 27rpx;
				line-height: 27rpx;
			}
		}
	}

	.detail-img {
		width: 100%;
		border-radius: 12rpx;
	}

	.bottom-bar {
		position: fixed;
		left: 0;
		right: 0;
		bottom: 0;
		height: 100rpx;
		background: #fff;
		display: flex;
		align-items: center;
		border-top: 1rpx solid #eee;
		z-index: 99;
	}

	.bar-btn {
		flex: 0 0 90rpx;
		text-align: center;
	}

	.bar-icon {
		width: 44rpx;
		height: 44rpx;
		margin-bottom: 4rpx;
	}

	.cart-btn {
		flex: 1;
		background: #ffecb3;
		color: #ff9800;
		border: none;
		border-radius: 40rpx;
		margin: 0 12rpx;
		font-size: 30rpx;
		height: 72rpx;
		line-height: 72rpx;
	}

	.buy-btn {
		flex: 1;
		background: #1890ff;
		color: #fff;
		border: none;
		border-radius: 40rpx;
		font-size: 30rpx;
		height: 72rpx;
		line-height: 72rpx;
	}

		.action-bar {
		position: fixed;
		left: 0;
		right: 0;
		bottom: 0;
		background-color: #fff;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		box-shadow: 0 -2px 5px rgba(0, 0, 0, 0.05);
		padding: 10rpx 20rpx calc(constant(safe-area-inset-bottom));
		padding: 10rpx 20rpx calc(env(safe-area-inset-bottom));
		box-sizing: border-box;
		z-index: 900;

			&.action-bar--owner {
				gap: 0;
				padding-left: 12rpx;
				padding-right: 12rpx;
			}

			.owner-manage-actions {
				width: 100%;
				height: 100%;
				display: flex;
				align-items: center;
				justify-content: space-between;
			}
			.owner-actions-bar {
				width: 100%;
				background-color: #fff;
				box-sizing: border-box;
				display: flex;
				align-items: center;
				justify-content: flex-start;
				margin-top: 10rpx;
				margin-left: 30rpx;
			}

			.common-action-bar {
				width: 100%;
				height: 111rpx;
				background-color: #fff;
				display: flex;
				align-items: center;
				justify-content: space-between;
		    // box-shadow: 0 -2px 5px rgba(0, 0, 0, 0.05);
			// 	padding: 0 20rpx calc(constant(safe-area-inset-bottom));
			// 	padding: 0 20rpx calc(env(safe-area-inset-bottom));
				gap: 20rpx;
				box-sizing: content-box;
			}
			.owner-manage-action {
				flex: 1;
				min-width: 0;
				height: 88rpx;
				display: flex;
				flex-direction: column;
				align-items: center;
				justify-content: center;
				gap: 6rpx;
				color: #252a31;
			}

			.owner-manage-action text {
				max-width: 100%;
				font-size: 18rpx;
				line-height: 24rpx;
				letter-spacing: 0;
				white-space: nowrap;
				overflow: hidden;
				text-overflow: ellipsis;
			}

			.owner-manage-action .owner-manage-action__share {
				color: #e3a11b;
			}

			.action-icons {
				display: flex;
				justify-content: flex-start;
				width: 40%;

			.action-item {
				display: flex;
				flex-direction: column;
				align-items: center;
				min-width: 75rpx;
				max-width: 115rpx;
				image {
					width: 38rpx;
					height: 38rpx;
					display: block;
					flex: 0 0 38rpx;
				}

				.action-icon-img {
					width: 38rpx !important;
					height: 38rpx !important;
					max-width: 38rpx !important;
					max-height: 38rpx !important;
					display: block;
					flex: 0 0 38rpx;
				}

				.shop-avatar {
					width: 40rpx !important;
					height: 40rpx !important;
					border-radius: 50%;
				}

				.shop-avatar-placeholder {
					width: 40rpx !important;
					height: 40rpx !important;
					border-radius: 50%;
					background: #f5f5f5;
					display: flex;
					align-items: center;
					justify-content: center;
				}

				.lable {
					font-size: 18rpx;
					color: #2e2e2e;
					margin-top: 8rpx;
					&.txt_color {
						color: #5f5f66;
					}
				}


				.nickname-label {
					max-width: 150rpx;
					overflow: hidden;
					text-overflow: ellipsis;
					white-space: nowrap;
					word-break: keep-all;
					text-align: center;
				}

				.share-button {
					position: relative;
					overflow: visible;

					&::after {
						border: none;
					}
				}
			}
		}

		.action-buttons {
			display: flex;
			width: 440rpx;
			height: 76rpx;

			&.action-buttons-style2 {
				display: flex;
				justify-content: flex-end;
				box-sizing: border-box;
				width: 175rpx;
				height: 70rpx;
			}

			.button {
				flex: 1;
				// width: 240rpx;
				// height: 76rpx;
				font-size: 27rpx;
				border: 1px solid;
				display: flex;
				align-items: center;
				justify-content: center;

				&.add-cart {
					background-color: #d4e3ff;
					border-top-left-radius: 100vh;
					border-bottom-left-radius: 100vh;
					border-color: #d4e3ff;
					color: #3576f5;
				}

				&.buy-now {
					color: #fff;
					background-color: #3576f5;
					border-top-right-radius: 100vh;
					border-bottom-right-radius: 100vh;
					border-color: #3576f5;
				}

				&.bill-full {
					border-radius: 100vh;
					flex: 1;
				}

				&.buy-now-style2 {
					background: #fff8df;
					color: #e6a21a;
					border-radius: 100vh;
					border: 1rpx solid #f1d17a;
					font-weight: bold;
					font-size: 23rpx;
					display: flex;
					align-items: center;
					justify-content: center;

					&.is-transfer {
						background: #fff;
						border: 2rpx solid #aee1e0;
						background: #f4ffff;
						color: #79caca;
					}

					.moments-transfer-icon {
						width: 20rpx;
						height: 20rpx;
						margin-right: 10rpx;
						flex-shrink: 0;
					}

					.u-icon {
						margin-right: 10rpx;
					}
				}
			}
		}
	}

	.attr-list {
		--border-color: #ddd;
		margin: 0 30rpx 20rpx 30rpx;

		.attr-item {
			border: 1px solid var(--border-color);
			display: flex;
			margin-top: -1px;
			line-height: 60rpx;

			.label {
				width: 200rpx;
				background-color: #fafafa;
				padding: 0 16rpx;
			}

			.value {
				flex: 1;
				overflow: hidden;
				border-left: 1px solid var(--border-color);
				padding: 0 16rpx;
			}
		}
	}

	.contact-sheet {
		background: #fff;
		padding: 16rpx 0 0 0;
	}

	.contact-qrcode {
		padding: 16rpx 24rpx;
		display: flex;
		flex-direction: column;
		align-items: center;
	}

	.contact-qrcode-img {
		width: 340rpx;
		height: 340rpx;
		background: #f6f6f6;
		border-radius: 16rpx;
	}

	.contact-qrcode-tip {
		margin-top: 12rpx;
		color: #888;
		font-size: 22rpx;
	}

	.contact-row {
		display: flex;
		align-items: center;
		padding: 18rpx 24rpx;
		border-top: 1rpx solid #f0f0f0;
		gap: 14rpx;
	}

	.contact-label {
		width: 90rpx;
		color: #666;
		font-size: 24rpx;
	}

	.contact-value {
		flex: 1;
		min-width: 0;
		color: #333;
		font-size: 26rpx;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.contact-action {
		color: #2d8cf0;
		font-size: 24rpx;
		padding: 8rpx 12rpx;
		border-radius: 10rpx;
		border: 1rpx solid #2d8cf0;
	}

	.contact-action.primary {
		background: #2d8cf0;
		color: #fff;
		border-color: #2d8cf0;
	}

	.contact-loading {
		width: 100%;
		text-align: center;
		color: #999;
		font-size: 24rpx;
	}

	.contact-cancel {
		margin-top: 12rpx;
		background: #fff;
		padding: 20rpx 24rpx;
		text-align: center;
		color: #333;
		font-size: 26rpx;
		border-top: 10rpx solid #f5f5f5;
	}

	.detail-content {
		width: 100%;

		.detail-img-item {
			width: 100%;
			display: block;
		}

		.detail-video-item {
			width: 100%;
			position: relative;
			background: #fff;
			min-height: 420rpx;
			display: flex;
			align-items: center;
			justify-content: center;
		}

		.detail-video-poster {
			width: 100%;
			min-height: 420rpx;
			display: block;
		}

		.detail-video-play {
			position: absolute;
			left: 50%;
			top: 50%;
			transform: translate(-50%, -50%);
			width: 84rpx;
			height: 84rpx;
			border-radius: 50%;
			background: rgba(0, 0, 0, 0.45);
			display: flex;
			align-items: center;
			justify-content: center;

			// 详情页视频播放按钮的三角形样式
			.play-btn {
				position: absolute;
				top: 50%;
				left: 50%;
				transform: translate(-50%, -50%);
				width: 32rpx;
				height: 32rpx;
				border-radius: 50%;
				background: rgba(0, 0, 0, 0.5);
				display: flex;
				align-items: center;
				justify-content: center;

				// 三角形
				&::after {
					content: '';
					width: 0;
					height: 0;
					border-style: solid;
					border-width: 18rpx 0 18rpx 30rpx;
					border-color: transparent transparent transparent #ffffff;
					margin-left: 4rpx;
				}
			}

		}

		.detail-video-play-icon {
			color: #fff;
			font-size: 34rpx;
		}
	}

	/* 图片 + 视频 完全一样的样式 */
	.media {
		width: 100%;
		height: 100%;
		border-radius: 12rpx;
		/* 圆角统一 */
		opacity: 0;
	}

	/* 视频容器 */
	.product-video-cover {
		position: relative;
		width: 100%;
		height: 100%;
		overflow: hidden;
	}

	/* 视频样式 */
	.product-video {
		position: absolute;
		left: 0;
		top: 0;
		width: 100%;
		height: 100%;
		z-index: 1;
	}

	/* 透明点击层 */
	.video-click-layer {
		position: absolute;
		left: 0;
		top: 0;
		width: 100%;
		height: 100%;
		z-index: 2;
	}

	/* 关键样式 */
	.video-wrapper {
		width: 100%;
		height: 640rpx;
		position: relative;
		overflow: hidden;
		background: #fff;
	}

	/* 原生视频首帧前覆盖白底；已有画面后的缓冲只显示小提示，不盖掉当前帧。 */
	.video-first-frame-cover {
		position: absolute;
		left: 0;
		top: 0;
		width: 100%;
		height: 100%;
		background-color: #fff;
		z-index: 1;
	}
	.video-load-label {
		position: absolute;
		left: 10%;
		top: 65%;
		width: 80%;
		line-height: 44rpx;
		font-size: 26rpx;
		color: #788391;
		text-align: center;
	}
	.video-load-notice {
		position: absolute;
		left: 10%;
		top: 65%;
		width: 80%;
		padding: 14rpx 0;
		line-height: 40rpx;
		font-size: 26rpx;
		color: #566170;
		background-color: #f5f7fa;
		text-align: center;
		border-radius: 10rpx;
		z-index: 8;
	}

	.swiper-native-video {
		position: relative;
		z-index: 0;
		width: 100%;
		height: 100%;
	}

	.app-video-fullscreen-btn {
		position: absolute;
		right: 24rpx;
		bottom: 24rpx;
		z-index: 20;
		min-width: 88rpx;
		height: 52rpx;
		padding: 0 18rpx;
		border-radius: 26rpx;
		background: rgba(0, 0, 0, 0.58);
		color: #fff;
		font-size: 24rpx;
		line-height: 52rpx;
		text-align: center;
	}

	.app-swiper-video-cover {
		position: relative;
		width: 100%;
		height: 100%;
		overflow: hidden;
		background: #fff;
		z-index: 2;
	}

	.app-swiper-video-poster {
		width: 100%;
		height: 100%;
		display: block;
	}

	.swiper-video-tap-layer {
		position: absolute;
		left: 0;
		top: 0;
		right: 0;
		bottom: 0;
		z-index: 2;
	}

	.swiper-video-center-play {
		position: absolute;
		left: 50%;
		top: 50%;
		width: 96rpx;
		height: 96rpx;
		margin-left: -48rpx;
		margin-top: -48rpx;
		border-radius: 50%;
		background: rgba(0, 0, 0, 0.42);
		display: flex;
		align-items: center;
		justify-content: center;
		z-index: 3;
	}

	.swiper-video-center-triangle {
		width: 0;
		height: 0;
		margin-left: 6rpx;
		border-top: 20rpx solid transparent;
		border-bottom: 20rpx solid transparent;
		border-left: 30rpx solid #fff;
	}

	/* 内嵌商品视频左上角的返回按钮 */
	.swiper-video-close {
		position: absolute;
		left: 24rpx;
		top: 24rpx;
		width: 72rpx;
		height: 72rpx;
		border-radius: 50%;
		background: rgba(0, 0, 0, 0.42);
		display: flex;
		align-items: center;
		justify-content: center;
		z-index: 13;
	}

	.swiper-video-close__icon {
		width: 50%;
		height: 50%;
		flex-shrink: 0;
	}

	.swiper-video-controls {
		position: absolute;
		left: 0;
		right: 0;
		bottom: 28rpx;
		height: 44rpx;
		padding: 0 14rpx;
		box-sizing: border-box;
		background: transparent;
		display: flex;
		align-items: center;
		gap: 10rpx;
		z-index: 12;
	}

	/* 微信端只保留可穿透原生视频层的播放/全屏小按钮。 */
	.swiper-video-controls--cover {
		left: auto;
		right: 14rpx;
		width: 112rpx;
		padding: 0;
		gap: 24rpx;
	}

	.swiper-video-play-btn {
		width: 44rpx;
		height: 44rpx;
		flex: 0 0 44rpx;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.swiper-video-play-icon {
		width: 0;
		height: 0;
		margin-left: 4rpx;
		border-top: 12rpx solid transparent;
		border-bottom: 12rpx solid transparent;
		border-left: 18rpx solid #fff;
	}

	.swiper-video-pause-icon {
	display: flex;
	align-items: center;
	justify-content: center;
	/* cover-view 不支持 gap，用 margin 拉开两条竖线间距 */
}

.swiper-video-pause-bar {
	width: 7rpx;
	height: 24rpx;
	border-radius: 2rpx;
	background: #fff;
	margin: 0 4rpx;
}

	.swiper-video-time {
		flex: 0 0 auto;
		min-width: 58rpx;
		color: #fff;
		font-size: 20rpx;
		line-height: 1;
		text-align: center;
	}

	.swiper-video-slider {
		flex: 1;
		min-width: 80rpx;
		margin: 0;
	}

	.custom-video-fullscreen-btn {
		position: relative;
		width: 44rpx;
		height: 44rpx;
		flex: 0 0 44rpx;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.custom-video-fullscreen-icon {
		position: relative;
		width: 24rpx;
		height: 24rpx;
	}

	.product-video-player {
		position: fixed;
		left: 0;
		top: 0;
		width: 100vw;
		height: 100vh;
		background: #000;
		z-index: 10050;
	}



	.product-video-player__video {
		position: relative;
		z-index: 0;
		width: 100%;
		height: 100%;
	}



	.product-video-player__tap-layer {
		position: absolute;
		left: 0;
		right: 0;
		top: 0;
		bottom: 0;
		z-index: 1;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.product-video-player__center-play {
		width: 116rpx;
		height: 116rpx;
		border-radius: 50%;
		background: rgba(0, 0, 0, 0.42);
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.product-video-player__center-play--playing {
		background: rgba(0, 0, 0, 0.32);
	}

	.product-video-player__center-pause {
	display: flex;
	align-items: center;
	justify-content: center;
	/* cover-view 不支持 gap，改用每条竖线的水平 margin 来拉开间距 */
}

.product-video-player__center-pause view,
.product-video-player__center-pause cover-view {
	width: 12rpx;
	height: 44rpx;
	border-radius: 6rpx;
	background: #fff;
	margin: 0 6rpx; /* 两条暂停竖线间距约 12rpx */
}

	.product-video-player__center-triangle {
		width: 0;
		height: 0;
		margin-left: 8rpx;
		border-top: 24rpx solid transparent;
		border-bottom: 24rpx solid transparent;
		border-left: 36rpx solid #fff;
	}

	.product-video-player__close {
		position: absolute;
		left: 28rpx;
		/* 避开状态栏，固定定位避免依赖内联样式（cover-view 动态 style 曾失效导致按钮被顶到底部） */
		top: calc(env(safe-area-inset-top) + 100rpx);
		width: 80rpx;
		height: 80rpx;
		box-sizing: border-box;
		border-radius: 50%;
		background: rgba(255, 255, 255, 0.48);
		display: flex;
		align-items: center;
		justify-content: center;
		z-index: 20;
	}

	.product-video-player__back-icon {
	width: 50%;
	height: 50%;
	flex-shrink: 0;
}



	.product-video-player__bottom {
		position: absolute;
		left: 0;
		right: 0;
		bottom: 0;
		padding: 34rpx 28rpx calc(env(safe-area-inset-bottom) + 30rpx);
		box-sizing: border-box;
		background: linear-gradient(to top, rgba(0, 0, 0, 0.86), rgba(0, 0, 0, 0.42), rgba(0, 0, 0, 0));
		z-index: 2;
	}

	.product-video-player__title {
		font-size: 30rpx;
		font-weight: 600;
		color: #fff;
		line-height: 1.45;
		margin-bottom: 18rpx;
	}

	.product-video-player__progress {
		display: flex;
		align-items: center;
		gap: 14rpx;
		color: rgba(255, 255, 255, 0.9);
		font-size: 22rpx;
		margin-bottom: 22rpx;
	}

	.product-video-player__slider {
		flex: 1;
		margin: 0;
	}

	.product-video-player__progress-bar {
		flex: 1;
		height: 6rpx;
		border-radius: 999rpx;
		background: rgba(255, 255, 255, 0.35);
		overflow: hidden;
	}

	.product-video-player__progress-inner {
		height: 100%;
		border-radius: 999rpx;
		background: #fff;
	}

	.product-video-player__actions {
		display: flex;
		align-items: center;
		gap: 28rpx;
	}

	.product-video-player__shop {
		margin-right: auto;
		min-width: 0;
		display: flex;
		align-items: center;
		gap: 12rpx;
	}

	.product-video-player__avatar,
	.product-video-player__avatar-placeholder {
		width: 72rpx;
		height: 72rpx;
		border-radius: 50%;
		background: rgba(255, 255, 255, 0.18);
		border: 2rpx solid rgba(255, 255, 255, 0.72);
	}

	.product-video-player__shop-name {
		max-width: 260rpx;
		color: #fff;
		font-size: 24rpx;
		line-height: 1.2;
		white-space: nowrap;
		overflow: hidden;
		text-overflow: ellipsis;
	}

	.product-video-player__action {
		min-width: 72rpx;
		height: 84rpx;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		gap: 6rpx;
		color: #fff;
		font-size: 20rpx;
		box-sizing: border-box;
	}

	.product-video-player__action-img {
		width: 42rpx;
		height: 42rpx;
		filter: brightness(0) invert(1);
	}

	.product-video-player__action-icon {
		color: #fff;
		font-size: 42rpx;
		line-height: 42rpx;
		text-align: center;
	}

	.product-video-player__transfer {
		min-width: 178rpx;
		height: 84rpx;
		padding: 0 24rpx;
		border-radius: 42rpx;
		background: #fff;
		flex-shrink: 0;
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 10rpx;
		box-shadow: 0 8rpx 24rpx rgba(0, 0, 0, 0.22);
		color: #111827;
		font-size: 24rpx;
		font-weight: 600;
		white-space: nowrap;
	}

	.product-video-player__transfer image,
	.product-video-player__transfer cover-image,
	.product-video-player__transfer-img {
		width: 36rpx;
		height: 36rpx;
		flex-shrink: 0;
	}

	.product-video-player__transfer-text {
		display: block;
		color: #111827;
		font-size: 24rpx;
		font-weight: 600;
		line-height: 1;
		white-space: nowrap;
	}

	/* 全屏（放大）状态下右下角的缩小退出按钮，悬浮于底部信息栏之上，避免遮挡操作区 */
	.product-video-player__zoom {
		position: absolute;
		right: 28rpx;
		bottom: 300rpx;
		width: 96rpx;
		height: 96rpx;
		border-radius: 50%;
		background: rgba(0, 0, 0, 0.42);
		border: 2rpx solid rgba(255, 255, 255, 0.12);
		display: flex;
		align-items: center;
		justify-content: center;
		z-index: 3;
	}

	.product-video-player__zoom-icon {
	position: relative;
	width: 40rpx;
	height: 40rpx;
}

/* 缩放（全屏/缩小）图标：外框 + 内框，全部用四边实边框绘制，cover-view 真机渲染稳定不塌陷 */
.product-video-player__zoom-frame {
	position: absolute;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
	box-sizing: border-box;
	border: 4rpx solid #fff;
	border-radius: 4rpx;
}

.product-video-player__zoom-frame--inner {
	top: 50%;
	left: 50%;
	width: 52%;
	height: 52%;
	transform: translate(-50%, -50%);
	border-radius: 2rpx;
}

	.video-class {
		width: 100%;
		height: 100%;
		/* 继承父容器高度，不要写死 220px */
		display: block;
	}

.video-first-frame-poster { position: absolute; left: 0; top: 0; width: 100%; height: 100%; object-fit: cover; }
.video-first-frame-poster--contain { object-fit: contain; }
.swiper-video-controls--cover { right: 16rpx; bottom: 16rpx; width: 300rpx; padding: 0; justify-content: space-between; }
.swiper-video-controls--cover .swiper-video-play-btn { width: 80rpx; height: 80rpx; }
.swiper-video-controls--cover .custom-video-fullscreen-btn { width: 112rpx; height: 80rpx; line-height: 80rpx; text-align: center; background-color: transparent; color: #fff; border-radius: 12rpx; font-size: 26rpx; }
.product-video-player__tap-layer { top: 0; bottom: 62px; z-index: 2; }
.product-video-player__center-play { position: absolute; left: 50%; top: 50%; transform: translate(-50%,-50%); z-index: 4; }
.product-video-player__collapse { position: absolute; left: 120rpx; top: 105rpx; height: 64rpx; line-height: 64rpx; padding: 0 24rpx; border-radius: 32rpx; background-color: rgba(0,0,0,.55); color: #fff; font-size: 26rpx; z-index: 20; }
.product-video-player__bottom { bottom: 62px; padding: 16rpx 24rpx; background-color: rgba(0,0,0,.65); z-index: 10; }
.product-video-player__title { white-space: normal; max-height: 80rpx; overflow: hidden; font-size: 26rpx; line-height: 38rpx; margin-bottom: 10rpx; }
.product-video-player__tools { display: flex; align-items: center; justify-content: space-between; }
.product-video-player__tool { flex: 1; height: 80rpx; line-height: 80rpx; color: #fff; font-size: 24rpx; text-align: center; }
.product-video-player__zoom.product-video-player__tool { position: static; width: auto; margin: 0; padding: 0; border-radius: 0; background-color: transparent; }
.product-video-player__actions { display: flex; justify-content: space-between; }
.product-video-player__action { flex: 1; height: 76rpx; line-height: 76rpx; padding: 0; margin: 4rpx 6rpx; text-align: center; color: #fff; background-color: #2879f8; font-size: 24rpx; border-radius: 12rpx; }
.product-video-player__action--buy { background-color: #22a868; }

.product-video-player .video-first-frame-cover { height: auto; bottom: 62px; }
/* 导航只让实际按钮接收点击，透明占位不能挡住原生视频返回。 */
.top-icons { pointer-events: none; }
.top-icons .icon { pointer-events: auto; }
.top-icons .icon--video-placeholder { pointer-events: none; }
/* 封面仅负责显示，点击统一交给上层播放、返回和放大控件。 */
.video-first-frame-cover, .video-first-frame-poster { pointer-events: none; }
.product-video-player__video { background-color: #000; }
.product-video-player .video-first-frame-cover { background-color: #000; }
.swiper-video-controls--cover .custom-video-fullscreen-btn { width: 88rpx; height: 88rpx; flex: 0 0 88rpx; border-radius: 12rpx; }
.custom-video-fullscreen-icon { position: relative; width: 38rpx; height: 38rpx; pointer-events: none; }
.custom-video-fullscreen-corner { position: absolute; width: 14rpx; height: 14rpx; box-sizing: border-box; border-color: #fff; border-style: solid; border-width: 0; pointer-events: none; }
.custom-video-fullscreen-corner--tl { left: 0; top: 0; border-left-width: 4rpx; border-top-width: 4rpx; }
.custom-video-fullscreen-corner--tr { right: 0; top: 0; border-right-width: 4rpx; border-top-width: 4rpx; }
.custom-video-fullscreen-corner--bl { left: 0; bottom: 0; border-left-width: 4rpx; border-bottom-width: 4rpx; }
.custom-video-fullscreen-corner--br { right: 0; bottom: 0; border-right-width: 4rpx; border-bottom-width: 4rpx; }
.product-video-player__starting { color: #fff; font-size: 22rpx; text-align: center; }

.swiper-video-mute { padding:16rpx; min-width:60rpx; text-align:center; color:#fff; font-size:24rpx; }
</style>

<style scoped src="../components/feedbackVideoControls.css"></style>
