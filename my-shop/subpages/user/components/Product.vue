<template>

  <view>

    <view class="container">
      <view v-if="isMallStyle" class="product-mall-shell" :class="{ 'product-mall-shell--two': currentStyle === 'two-grid' }">
        <block v-for="mid in effectiveMallMiddleOrder" :key="mid">
          <view v-if="mid === 'announcement' && showBrandMallAnnouncementBar" class="brand-mall-announce"
            :class="mallAnnouncementTypeClass">
            <u-icon class="brand-mall-announce__horn" name="volume-fill" size="28" color="#e8833a" />
            <text class="brand-mall-announce__text" :style="brandAnnouncementTextStyle">{{ mallBrandAnnouncement
            }}</text>
          </view>

          <view v-else-if="mid === 'nav' && showMallNavModule" class="brand-mall-nav">
            <text v-if="mallNavModuleTitle" class="brand-mall-nav__title">{{
              mallNavModuleTitle
            }}</text>
            <view class="brand-mall-nav__grid" :class="'brand-mall-nav__grid--cols-' + mallNavSlotCount">
              <view v-for="(cell, idx) in mallNavItemsList" :key="idx" class="brand-mall-nav__cell"
                @click="onMallNavCellTap(idx)">
                <view class="brand-mall-nav__icon-wrap">
                  <image class="brand-mall-nav__icon" :src="navEntryIconSrc(cell)" mode="aspectFill" />
                </view>
                <text class="brand-mall-nav__label">{{
                  navEntryLabel(cell)
                }}</text>
              </view>
            </view>
          </view>

          <view v-else-if="mid === 'carousel' && showBrandMallCarousel" class="brand-mall-carousel"
            :class="'brand-mall-carousel--' + effectiveCarouselLayout">
            <text v-if="mallCarouselModuleTitle" class="brand-mall-carousel__title">{{ mallCarouselModuleTitle }}</text>
            <swiper class="brand-mall-carousel__swiper"
              :class="'brand-mall-carousel__swiper--' + effectiveCarouselLayout"
              :indicator-dots="carouselHasMultipleSlides" :autoplay="carouselHasMultipleSlides" :interval="4200"
              :circular="carouselHasMultipleSlides" :duration="380" indicator-color="rgba(255,255,255,0.45)"
              indicator-active-color="#ffffff" :previous-margin="carouselSwiperSideMargin"
              :next-margin="carouselSwiperSideMargin">
              <swiper-item v-for="(sl, ci) in carouselDisplaySlides" :key="ci">
                <view class="brand-mall-carousel__slide-inner">
                  <image v-if="sl.url" class="brand-mall-carousel__img" :src="sl.url" mode="aspectFill" />
                  <view v-else class="brand-mall-carousel__ph">
                    <u-icon name="photo" color="#cfcfcf" size="48"></u-icon>
                    <text class="brand-mall-carousel__ph-text">待上传</text>
                  </view>
                </view>
              </swiper-item>
            </swiper>
          </view>
        </block>

        <!-- mall-topbar 已隐藏，因为父组件 user.vue 中已经显示了相同的导航栏 -->
        <!-- <view class="mall-topbar" v-if="isMallStyle" :class="{ 'mall-topbar--brand': isBrandMallLayout }">
          <view class="mall-tabs">
            <text :class="{ active: mallTab === 'all' }" @click="setMallTab('all')">全部</text>
            <text :class="{ active: mallTab === 'new' }" @click="setMallTab('new')">上新</text>
            <text :class="{ active: mallTab === 'video' }" @click="setMallTab('video')">视频</text>
            <text :class="{ active: mallTab === 'album' }" @click="setMallTab('album')">图集</text>
          </view>
          <view class="mall-actions">
            <view class="filter-icon" @click="handleSearch">
              <image style="width: 30rpx; height: 30rpx" src="https://qaw.wwyxc.xyz/api/files/images/public/filter.png"
                mode="aspectFit" />
            </view>

            <view v-if="!mallHideLayoutToggle" class="style-selector" @click="handleOpenStylePopup">
              <image style="width: 32rpx; height: 32rpx" src="https://qaw.wwyxc.xyz/api/files/images/public/view.png"
                mode="aspectFit" />
            </view>

          </view>
        </view> -->

        <view class="mall-grid-wrap" v-if="isMallStyle" :class="{ 'mall-grid-wrap--brand-bar': showBrandBottomBar }">
          <template v-if="mallList.length">
            <view class="mall-grid">
							<view class="mall-col" v-for="item in visibleMallList" :key="item.id" :id="'prod-' + item.id">
                <view class="mall-card" :class="{ 'mall-card--just-refreshed': isMallItemJustRefreshed(item.id) }" @click="gotoDetail(item)">
                  <view class="mall-card-media" :class="{ 'product-video-thumb': isVideoItem(item) }">
                    <image v-if="getCoverUrl(item)" class="mall-card-img" :src="getCoverUrl(item)" mode="aspectFill" lazy-load
                      :fade-show="false" @error="handleCoverLoadError(item)" />
                    <view v-if="item.status == 2" class="mall-card-status-mask"></view>
                    <view v-if="item.status == 2" class="mall-card-status-badge">已下架</view>
                    <view v-if="getImageCount(item) > 1" class="mall-card-count">
                      {{ getImageCount(item) }}
                    </view>
                    <view v-if="isVideoItem(item)" class="play-overlay">
                      <view class="play-badge">
                        <view class="play-triangle"></view>
                      </view>
                    </view>
                    <view class="mall-card-share" @click.stop="onShareClick(item)">
                      <image class="mall-card-share-icon" src="../static/share-02.svg" mode="aspectFit" />
                    </view>
                  </view>
                  <view v-if="currentStyle === 'two-grid'" class="two-card-body">
                    <view class="two-card-title" @longpress.stop="copyText(item.description || item.name)"><MarketingSeckillBadge v-if="shopSeckillPrefixEnabled" :product="item" :activities="marketingActivities" :prices="marketingPrices" blink @select="$emit('marketing-select',$event)"/>{{ item.description || item.name || '' }}</view>
                    <ProductMarketingLabels :show-seckill="!shopSeckillPrefixEnabled" :activities="marketingActivities" :prices="marketingPrices" :product="item" @select="$emit('marketing-select',$event)" />
                    <view v-if="twoGridPromotionRules.length && !isMarketingSeckill(item)" class="two-card-promotions">
                      <text v-for="(rule, ruleIndex) in twoGridPromotionRules" :key="ruleIndex" class="two-card-promotion">满{{ rule.threshold }}减{{ rule.discount }}</text>
                    </view>
                    <view class="two-grid-footer">
                      <text class="two-grid-price">￥{{ marketingHasPrice(item) ? marketingDisplayPrice(item,getDisplayPriceText(item)) : '0' }}</text>
                      <view class="two-grid-cart" @click.stop="onCartClick(item)"><u-icon name="shopping-cart" size="28" color="#f45b60" /></view>
                    </view>
                  </view>
                  <view v-else class="mall-card-body" :class="{
                      'mall-card-body--no-price': !marketingHasPrice(item),
                      'mall-card-body--no-price-no-text': !marketingHasPrice(item) && !item.description && !item.name
                    }">
                    <view class="mall-card-price" :class="{ 'mall-card-price--empty': !marketingHasPrice(item) }">
                      <text class="yen">¥</text>
                      <text class="val">{{ marketingHasPrice(item) ? marketingDisplayPrice(item,getDisplayPriceText(item)) : "0" }}</text>
                    </view>
	                    <view v-if="item.description || item.name" class="mall-card-desc-wrapper"
                      :class="{ 'mall-card-desc-wrapper--no-price': !marketingHasPrice(item) }">
                      <view class="mall-card-desc" :class="{ 'mall-card-desc--no-price': !marketingHasPrice(item) }"
                        @longpress="copyText(item.description || item.name)"><MarketingSeckillBadge v-if="shopSeckillPrefixEnabled" :product="item" :activities="marketingActivities" :prices="marketingPrices" blink @select="$emit('marketing-select',$event)"/>{{
                          item.description || item.name || ""
	                        }}</view>
	                    </view>
                  </view>
                  <ProductMarketingLabels :show-seckill="!shopSeckillPrefixEnabled" v-if="currentStyle !== 'two-grid'" :activities="marketingActivities" :prices="marketingPrices" :product="item" @select="$emit('marketing-select',$event)" />
                  <view v-if="currentStyle !== 'two-grid'" class="mall-card-actions">
								<view v-if="isMine" class="mall-card-owner-actions"
										:class="{ 'mall-card-owner-actions--no-price-no-text': !marketingHasPrice(item) && !item.description && !item.name }">
										<text class="mall-card-owner-action" @click.stop="handleUpdate(item)">编辑</text>
										<text class="mall-card-owner-action" @click.stop="handleDelete(item)">删除</text>
										<text class="mall-card-owner-action" @click.stop="handleSticky(item)">{{
												item.isPinned == 1 ? "取顶" : "置顶"
											}}</text>
										<text v-if="item.status == 1" class="mall-card-owner-action" @click.stop="handleTakeOff(item)">下架</text>
										<text v-if="item.status == 2" class="mall-card-owner-action" @click.stop="handleTakeOn(item)">上架</text>
										<text class="mall-card-owner-action" @click.stop="handleDownload(item)">下载</text>
										<text class="mall-card-owner-action" @click.stop="handleRefresh(item)">刷新</text>
									</view>

                    <view v-else class="mall-card-guest-actions" :class="{
                      'mall-card-guest-actions--no-price-no-text': !marketingHasPrice(item) && !item.description && !item.name
                    }">
                      <view class="mall-card-guest-action" @click.stop="handleDownload(item)">
                        <u-icon name="arrow-downward" size="24" color="#5bc8cf"></u-icon>
                        <text class="mall-card-guest-action-text">下载</text>
                      </view>
                      <view class="mall-card-guest-action" @click.stop="ontRansfer(item)">
                        <image class="mall-card-guest-share-icon" src="https://qaw.wwyxc.xyz/api/files/images/public/share-green.png"
                          mode="aspectFit" />
                        <text class="mall-card-guest-action-text">转存</text>
                      </view>
                      <view v-if="!marketingHasPrice(item)" class="mall-card-guest-action mall-card-guest-action--primary" @click.stop="handleInquiry">
                        <u-icon name="chat" size="24" :color="currentStyle === 'two-grid' ? '#f45b60' : '#fff'"></u-icon>
                        <text class="mall-card-guest-action-text mall-card-guest-action-text--primary">询价</text>
                      </view>
                      <view v-else-if="isBuyVisible(item)" class="mall-card-guest-action mall-card-guest-action--primary" @click.stop="onBuy(item)">
                        <u-icon name="shopping-cart" size="24" :color="currentStyle === 'two-grid' ? '#f45b60' : '#fff'"></u-icon>
                        <text class="mall-card-guest-action-text mall-card-guest-action-text--primary">购买</text>
                      </view>
                    </view>
                  </view>
                </view>
              </view>
            </view>
            <view v-if="showMallLoadMore" class="mall-list-footer">
              <u-loading mode="circle" size="32" color="#3475f5"></u-loading>
              <text class="mall-list-footer__text">加载中...</text>
            </view>
            <view v-else-if="showMallNoMore" class="mall-list-footer mall-list-footer--nomore">
              <text class="mall-list-footer__text">没有更多商品了</text>
            </view>
          </template>
          <template v-else-if="showListFeedback && !isLoading && normalizedDataInitialized">
            <view class="empty-container">
              <view class="empty-content">
                <view class="empty-icon"></view>
                <view class="empty-text">{{ mallEmptyHint }}</view>
              </view>
            </view>
          </template>
        </view>

        <view
          class="mall-share-proxy"
          aria-hidden="true"
        >
          <ProductList
            ref="mallShareProxyRef"
            :userId="userId"
            :dynamicList="visibleFilteredList" :marketing-activities="marketingActivities" :marketing-prices="marketingPrices" @marketing-select="$emit('marketing-select',$event)"
            :sort-type="listSortType || sortType"
            :priceAscending="priceAscending"
            :isMine="isMine"
            :current-style="currentStyle"
            :shop-avatar="shopAvatar"
            :shop-name="shopName"
            :shop-vip="shopVip"
            :shop-vip-icon="shopVipIcon"
            :show-location-entry="false"
            :guest-login-guard="guestLoginGuard"
            @open-spec="handleOpenSpec"
            @chat-click="onChatClick"
            @owner-product-action="refreshMallOwnerList"
            @open-share-panel="$emit('open-share-panel', $event)"
          ></ProductList>
        </view>

        <view v-if="showBrandBottomBar" class="mall-bottombar mall-bottombar--textsplit">
          <view class="mall-bottombar__cell" @click="onCategoryClick">商品分类</view>
          <view class="mall-bottombar__cell" @click="onChatClick">聊一聊</view>
          <view class="mall-bottombar__cell" @click="onBatchForwardClick">批量编辑</view>
          <view class="mall-bottombar__cell" @click="onBatchShareClick">批量分享</view>
        </view>
      </view>

      <view v-else class="product-classic-shell" :class="{ 'product-classic-shell--moments': isMomentsStyle || isListStyle }">
        <!-- 标签栏已移至顶部，这里隐藏 -->
        <!-- <view class="tab-bar-row">
						<view class="tab-bar">
							<text :class="{ active: tabIndex == 0 }" @click="handleTabChange(0)">全部</text>
							<text :class="{ active: tabIndex == 1 }" @click="handleTabChange(1)">上新</text>
							<text :class="{ active: tabIndex == 2 }" @click="handleTabChange(2)">视频</text>
							<text :class="{ active: tabIndex == 3 }" @click="handleTabChange(3)">图集</text>
						</view>
					</view> -->
        <view :style="(isMomentsStyle || isListStyle || isThreeGridStyle) ? 'padding: 0;' : 'padding-left: 20rpx; padding-top: 20rpx'" v-show="!isMallStyle">
          <template v-if="dynamicList.length || (tabIndex === 0 && pinnedProducts.length) || (isThreeGridStyle && threeGridList.length)">
            <!-- 视频/图集 tab：公共网格版式（播放/预览/转发/加购），优先于各风格版式 -->
            <ProductMediaGrid v-if="tabIndex === 2 || tabIndex === 3"
              :list="visibleFilteredList" :mode="tabIndex === 2 ? 'video' : 'album'"
              @cart-tap="onCartClick" @share-tap="onShareClick"></ProductMediaGrid>
            <view v-else-if="isThreeGridStyle" class="three-grid" :class="{
              'three-grid--a': currentStyle === 'three-grid-a',
              'three-grid--b': currentStyle === 'three-grid-b' || currentStyle === 'two-fold',
              'three-grid--two': currentStyle === 'two-grid',
              'three-grid--two-fold': currentStyle === 'two-fold'
            }">
              <view v-for="item in threeGridList" :key="item.id" :id="'prod-' + item.id" class="three-grid-card" @click="gotoDetail(item)" @longpress.stop="onShareClick(item)">
                <view class="three-grid-media" :class="{ 'product-video-thumb': isVideoItem(item) }">
                  <image v-if="getCoverUrl(item)" class="three-grid-image" :src="getCoverUrl(item)" mode="aspectFill" lazy-load :fade-show="false" @error="handleCoverLoadError(item)" />
                  <view v-if="getImageCount(item) > 1" class="three-grid-count">{{ currentStyle === 'three-grid-a' ? '▣' : getImageCount(item) }}</view>
                  <view v-if="isVideoItem(item)" class="play-overlay"><view class="play-badge"><view class="play-triangle"></view></view></view>
                  <view v-if="item.status == 2" class="mall-card-status-badge">已下架</view>
                  <text v-if="item.isPinned" class="three-grid-pinned">置顶</text>
                  <view v-if="currentStyle === 'three-grid-a' || currentStyle === 'two-fold'" class="two-fold-share" @click.stop="onShareClick(item)">
                    <image class="two-fold-share-icon" src="../static/share-02.svg" mode="aspectFit" />
                  </view>
                </view>
                <view class="three-grid-title" @longpress.stop="copyText(item.description || item.name)"><MarketingSeckillBadge v-if="shopSeckillPrefixEnabled" :product="item" :activities="marketingActivities" :prices="marketingPrices" blink @select="$emit('marketing-select',$event)"/>{{ item.description || item.name || '' }}</view>
                <view v-if="currentStyle === 'two-grid'" class="two-grid-footer" @click.stop>
                  <text class="two-grid-price">￥{{ marketingHasPrice(item) ? marketingDisplayPrice(item, getDisplayPriceText(item)) : '0' }}</text>
                  <view class="two-grid-cart" @click.stop="onCartClick(item)"><u-icon name="shopping-cart" size="28" color="#f45b60" /></view>
                </view>
                <ProductMarketingLabels v-else-if="currentStyle !== 'three-grid-b' && currentStyle !== 'two-fold'" :show-seckill="!shopSeckillPrefixEnabled" :activities="marketingActivities" :prices="marketingPrices" :product="item" @select="$emit('marketing-select',$event)" />
              </view>
            </view>
            <view v-else-if="tabIndex === 3" class="album-grid">
                <view class="album-item" v-for="(item, index) in visibleFilteredList" :key="item.id" :id="'prod-' + item.id"
                  @click="previewAlbumItem(item)" @longpress.stop="onShareClick(item)">
				  <image v-if="getCoverUrl(item)" class="album-image" :src="getCoverUrl(item)" mode="aspectFill" lazy-load
					:fade-show="false" @error="handleCoverLoadError(item)"></image>
                  <view v-if="getImageCount(item) > 1" class="album-count">{{
                    getImageCount(item)
                  }}</view>
                </view>
            </view>
            <view v-else>
              <ProductList ref="productListRef" :userId="userId" :dynamicList="visibleFilteredList" :marketing-activities="marketingActivities" :marketing-prices="marketingPrices" @marketing-select="$emit('marketing-select',$event)" :pinnedProducts="tabIndex === 0 ? pinnedProducts : []" :pinned-has-more="tabIndex === 0 ? pinnedHasMore : false" :sort-type="listSortType || sortType"
                :priceAscending="priceAscending" :isMine="isMine" :current-style="currentStyle"
                :shop-avatar="shopAvatar" :shop-name="shopName" :shop-vip="shopVip"
                :shop-vip-icon="shopVipIcon" :show-location-entry="isMomentsStyle" @open-spec="handleOpenSpec"
                :guest-login-guard="guestLoginGuard"
                @chat-click="onChatClick"
                @owner-product-action="refreshMallOwnerList"
                @pinned-scroll-end="$emit('pinned-scroll-end')"
                @open-timeline-locator="$emit('open-timeline-locator', $event)"
                @open-share-panel="$emit('open-share-panel', $event)"></ProductList>
            </view>
          </template>
          <template v-else-if="showListFeedback && !isLoading && normalizedDataInitialized">
            <view class="empty-container">
              <view class="empty-content">
                <view class="empty-icon"> </view>
                <view class="empty-text"> 暂无数据 </view>
              </view>
            </view>
          </template>
        </view>
      </view>
    </view>
  </view>
</template>

<script>
import {productActivities} from "@/utils/marketingNavigation";
import {marketingPriceText,hasMarketingSeckillPrice} from "@/utils/marketingShopPrices";
import ProductMarketingLabels from "@/components/Marketing/ProductMarketingLabels.vue";
import MarketingSeckillBadge from "@/components/Marketing/MarketingSeckillBadge.vue";
import { getProductInventoryDisplayText } from '@/utils/productInventoryDisplay.js';
import inventoryDisplayMixin from '@/mixins/inventoryDisplayMixin.js';
import { uploadUrl } from "@/utils/BaseUrl";
import { parseSpec, formatRelativeDayPrecise } from "@/utils/validate.js";
import ProductList from "@/subpages/user/components/ProductList/ProductList.vue";
import ProductMediaGrid from "@/components/ProductMediaGrid/ProductMediaGrid.vue";
import { filterProductListByTab, getProductMediaList as resolveProductMediaList, hasVideoProduct } from '@/utils/productListQuery.js';
import {
  normalizeImageUrl,
  getListThumbUrl,
  getVideoPosterUrl,
  getMediaType,
  parseMediaList
} from '@/utils/imageUrl.js'
import {
  getShareShopLink,
  getShareShopUserId,
  buildShareShopUrl
} from "@/utils/shareShopSession.js";
import { getProductId } from "@/utils/productTimeline.js";
import { batchDownloadMedia, formatDownloadLoadingTitle, resolveDownloadMediaType } from '@/utils/downloadUtil.js';
import { resolvePinnedState, createSingleFlight } from '@/utils/productAction.js';

export default {
  mixins: [inventoryDisplayMixin],
  inject: {
    dataReload: {},
    handleProductSearch: {},
    setShareOverlayOpen: { default: null },
    setMomentsGuideOpen: { default: null },
    setPosterOverlayOpen: { default: null },
  },
  provide() {
    return {
      reloadProductData: this.handleReloadData,
      setShareOverlayOpen:
        typeof this.setShareOverlayOpen === "function"
          ? this.setShareOverlayOpen
          : () => { },
      setMomentsGuideOpen:
        typeof this.setMomentsGuideOpen === "function"
          ? this.setMomentsGuideOpen
          : () => { },
      setPosterOverlayOpen:
        typeof this.setPosterOverlayOpen === "function"
          ? this.setPosterOverlayOpen
          : () => { },
    };
  },
	components: {
    ProductMarketingLabels,
    MarketingSeckillBadge,
		ProductList,
		ProductMediaGrid,
	},
  props: {
    showListFeedback: { type: Boolean, default: true },
    marketingActivities: { type: Array, default: () => [] },
    marketingPrices: { type: Object, default: () => ({}) },
    listSortType: { type: String, default: "" },
    userId: {
      default: null,
    },
    dynamicList: {
      default: [],
    },
    pinnedProducts: {
      default: [],
    },
    // 置顶列表是否还有下一页：由店铺页按 /pinned 分页结果下发，
    // 置顶区横向滚动到底要靠它判断是否继续请求下一页。
    pinnedHasMore: {
      type: Boolean,
      default: false,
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
      type: [Boolean, String, Number],
      default: false,
    },
    currentStyle: {
      type: String,
      default: "",
    },
    activeListTab: {
      type: Number,
      default: 0,
    },
    shopAvatar: {
      type: String,
      default: "",
    },
    shopName: {
      type: String,
      default: "",
    },
    shopVip: {
      type: [Boolean, Number, String],
      default: false,
    },
    shopVipIcon: {
      type: String,
      default: "",
    },
    mallHideLayoutToggle: {
      type: Boolean,
      default: false,
    },
    isMine: {
      type: Boolean,
      default: false,
    },
    /**
     * 访客按钮门控（由店铺页传入 ensureLoginForGuest）。
     * 返回 false 表示本次点击已被登录引导或小程序跳转接管，子组件必须停止原操作。
     */
    guestLoginGuard: {
      type: Function,
      default: null,
    },
    mallLayout: {
      type: String,
      default: "default",
    },
    mallBrandAnnouncement: {
      type: String,
      default: "",
    },
    mallAnnouncementColor: {
      type: String,
      default: "",
    },
    mallAnnouncementTypeClass: {
      type: String,
      default: "",
    },
    mallNavItems: {
      type: Array,
      default() {
        return [];
      },
    },
    mallNavCols: {
      type: Number,
      default: 4,
    },
    mallNavModuleTitle: {
      type: String,
      default: "",
    },
    /** 店铺首页轮播图 URL 列表（与装修预览 banner 一致） */
    bannerUrls: {
      type: Array,
      default() {
        return [];
      },
    },
    /** 轮播模块配置：layoutStyle small|medium|large 等 */
    mallCarouselConfig: {
      type: Object,
      default: null,
    },
    decoratePreviewMode: {
      type: Boolean,
      default: false,
    },
    // 二图风格优惠展示参数：当前为占位数据，后续由父页面传入真实规则；不参与结算。
    // 传入 [] 可隐藏满减提示。
    twoGridPromotionRules: {
      type: Array,
      default() {
        return [{ threshold: 300, discount: 30 }, { threshold: 500, discount: 40 }];
      },
    },
    /** 中间区模块顺序：announcement | nav | carousel | showcase（与装修页 homeModuleOrder 一致） */
    mallHomeModuleOrder: {
      type: Array,
      default() {
        return ["announcement", "nav", "carousel"];
      },
    },
  },

  data() {
    return {
      tabIndex: 0,
      priceAscending: false, // 价格排序：true-从低到高，false-从高到低
      sortType: "time", // 排序类型：time-最新(时间倒序) 兼缓存，new-上新，price-价格
      mallTab: "all",
      progressiveRenderCount: 0,
      progressiveRenderTimer: null,
      hiddenMallProductIds: {},
      refreshedMallProductIds: {},
			mallRefreshFlashTimers: {},
			failedCoverProductIds: {},
    };
  },
  watch: {
    dynamicList: {
      handler(list, oldList) {
        const activeIds = new Set(
          (Array.isArray(list) ? list : [])
            .map((item) => (item && item.id != null ? String(item.id) : ""))
            .filter(Boolean)
        );
        Object.keys(this.hiddenMallProductIds || {}).forEach((id) => {
          if (!activeIds.has(id)) {
            this.$delete(this.hiddenMallProductIds, id);
          }
        });
        Object.keys(this.failedCoverProductIds || {}).forEach((id) => {
          if (!activeIds.has(id)) {
            this.$delete(this.failedCoverProductIds, id);
          }
        });
        // 置顶/取顶等只是改了列表里某个商品的字段，商品集合没变：
        // 这时必须保留已渲染条数，否则 progressiveRenderCount 被打回 8，
        // 列表只剩前几条 -> 内容高度塌陷 -> 页面被拉回顶部，再逐步渲染又滑回来。
        // 同理，置顶后店铺页会按服务端当前分页窗口重建列表（数组换成新对象），
        // 商品集合大体不变；若按"新列表"重置渲染上限，视觉上就是整屏重建一次。
        const isAppend = this.isSameListPrefix(oldList, list);
        const isInPlaceChange = this.hasSameIdSet(oldList, list);
        const isSameBatch = this.hasMostlySameIdSet(oldList, list);
        this.resetProgressiveRender(list, isAppend || isInPlaceChange || isSameBatch ? {
          preserveExisting: true,
          previousLength: Array.isArray(oldList) ? oldList.length : 0,
        } : null);
      },
      immediate: true,
      deep: false,
    },
    tabIndex() {
      this.clearProgressiveRenderTimer();
      const total = this.filteredList.length;
      this.progressiveRenderCount = Math.min(total, Math.max(24, 0));
      if (this.progressiveRenderCount < total) {
        this.scheduleProgressiveRender(total);
      }
    },
    mallTab() {
      this.resetProgressiveRender(this.dynamicList);
    },
    activeListTab: {
      handler(index) {
        this.syncActiveListTab(index, false);
      },
      immediate: true,
    },
  },
  computed: {
    shopSeckillPrefixEnabled(){return ['three-grid-a','three-grid-b','two-grid','two-fold','waterfall','shoujihao','moments','list','style4'].includes(this.currentStyle);},



    isMallStyle() {
      return this.currentStyle === "shoujihao" || this.currentStyle === "two-grid";
    },
    isMomentsStyle() {
      return this.currentStyle === "moments";
    },
    isListStyle() {
      return this.currentStyle === "list" || this.currentStyle === "style4";
    },
    isBrandMallLayout() {
      return this.currentStyle === "shoujihao" && this.mallLayout === "brand";
    },
    showBrandMallAnnouncementBar() {
      // 公告栏已经在父组件 user.vue 中显示了，这里不重复显示
      return false;
    },
    effectiveMallMiddleOrder() {
      if (!this.isMallStyle) return [];
      const raw =
        Array.isArray(this.mallHomeModuleOrder) &&
          this.mallHomeModuleOrder.length
          ? this.mallHomeModuleOrder.slice()
          : ["announcement", "nav", "carousel"];
      const layout = this.mallLayout;
      if (layout === "catgrid" || layout === "sidebar") {
        const mapped = raw.map((m) => (m === "showcase" ? "carousel" : m));
        const seen = {};
        const out = [];
        for (let i = 0; i < mapped.length; i++) {
          const m = mapped[i];
          if (seen[m]) continue;
          seen[m] = true;
          out.push(m);
        }
        if (!seen.carousel) {
          const ni = out.indexOf("nav");
          if (ni >= 0) out.splice(ni + 1, 0, "carousel");
          else out.push("carousel");
        }
        console.log("effectiveMallMiddleOrder =========输出", out)
        return out;
      }
      console.log("effectiveMallMiddleOrder =========输出", raw)

      return raw;
    },
    brandAnnouncementTextStyle() {
      const c = String(this.mallAnnouncementColor || "").trim();
      if (/^#([0-9a-f]{3}|[0-9a-f]{6})$/i.test(c)) {
        return `color: ${c};`;
      }
      return "";
    },
    mallNavSlotCount() {
      const n = Number(this.mallNavCols);
      return n === 5 ? 5 : 4;
    },
    /** 导航条目（不含空占位），用于 flex 换行网格：每行 mallNavSlotCount 个，多了自动下一行 */
    mallNavItemsList() {
      const raw = Array.isArray(this.mallNavItems) ? this.mallNavItems : [];
      return raw.filter((x) => x != null);
    },
    showMallNavModule() {
      // 商城风格不显示导航模块，保持和瀑布流一致
      return false;
    },
    carouselSlideUrls() {
      const a = Array.isArray(this.bannerUrls) ? this.bannerUrls : [];
      return a.map((u) => (u != null ? String(u).trim() : "")).filter(Boolean);
    },
    /**
     * 装修预览：仅展示 mallCarouselConfig 里真实配置的轮播图，禁止用店铺 banner/招牌 URL 冒充，
     * 否则淘宝风格（theme=taobao）预览会在导航下再铺一张与头部相同的大图。
     * 淘宝 catgrid / sidebar（非预览）：同样只用轮播模块配置里的图；保存后此前未下发 mallCarouselConfig
     * 时会误走 banner 兜底，与预览不一致。
     * 品牌 brand 骨架：非预览仍可用 bannerUrls 作为内容区轮播（旧版逻辑）。
     */
    carouselDisplaySlides() {
      const cfg = this.mallCarouselConfig;
      const items = cfg && Array.isArray(cfg.items) ? cfg.items : [];
      const slidesFromItems = () =>
        items
          .map((it) => ({
            url: it && it.image ? String(it.image).trim() : "",
          }))
          .filter((s) => s.url);
      if (this.decoratePreviewMode) {
        return slidesFromItems();
      }
      const layout = this.mallLayout;
      if (
        this.isMallStyle &&
        (layout === "catgrid" || layout === "sidebar")
      ) {
        return slidesFromItems();
      }
      const urls = this.carouselSlideUrls;
      return urls.map((url) => ({ url }));
    },
    effectiveCarouselLayout() {
      const ls = this.mallCarouselConfig && this.mallCarouselConfig.layoutStyle;
      if (ls === "small" || ls === "medium" || ls === "large") return ls;
      return "small";
    },
    carouselHasMultipleSlides() {
      return this.carouselDisplaySlides.length > 1;
    },
    carouselSwiperSideMargin() {
      return this.effectiveCarouselLayout === "large" ? "36rpx" : "0rpx";
    },
    /* 凡商城骨架（含 tb_default 预览）都应能看轮播；勿绑死 isBrandMallLayout，否则淘宝默认模板有导航却无轮播 */
    showBrandMallCarousel() {
      // 商城风格不显示轮播图，保持和瀑布流一致
      return false;
    },
    mallCarouselModuleTitle() {
      const t =
        this.mallCarouselConfig &&
          typeof this.mallCarouselConfig.moduleTitle === "string"
          ? this.mallCarouselConfig.moduleTitle.trim()
          : "";
      return t;
    },
    showBrandBottomBar() {
      return this.isBrandMallLayout && this.isMine;
    },
    mallEmptyHint() {
      return this.isBrandMallLayout
        ? "你还没有发布任何商品哦"
        : "暂无数据";
    },
    filteredList() {
      // 根据tab进行客户端过滤：口径与时间组/分类页公共方法一致
      // （视频=含视频素材的商品，图集=有多张图片的商品）
      const list = Array.isArray(this.dynamicList) ? this.dynamicList : [];
      const tabValue = this.tabIndex === 2 ? 'video' : this.tabIndex === 3 ? 'album' : 'all';
      return filterProductListByTab(list, tabValue);
    },
    mallList() {
      const hiddenIds = this.hiddenMallProductIds || {};
      const list = (Array.isArray(this.dynamicList) ? this.dynamicList : []).filter(
        (item) => !(item && item.id != null && hiddenIds[String(item.id)])
      );
      if (this.mallTab === "new") return list;
      if (this.mallTab === "video") return filterProductListByTab(list, "video");
      if (this.mallTab === "album") return filterProductListByTab(list, "album");
      return list;
    },
    visibleFilteredList() {
      return this.filteredList.slice(0, this.progressiveRenderCount);
    },
    isThreeGridStyle() {
      return this.currentStyle === "three-grid-a"
        || this.currentStyle === "three-grid-b"
        || this.currentStyle === "two-fold"
        || this.currentStyle === "two-grid";
    },
    threeGridList() {
      // 置顶区仅在「全部」tab 展示：上新/视频/图集不展示置顶（2026-10 甲方要求）
      const pinned = this.tabIndex === 0 ? this.pinnedProducts : [];
      const ids = new Set(pinned.map(item => String(item.id)));
      return pinned.map(item => ({ ...item, isPinned: true })).concat(
        this.visibleFilteredList.filter(item => !ids.has(String(item.id)))
      );
    },
    visibleMallList() {
      return this.mallList.slice(0, this.progressiveRenderCount);
    },
    showMallLoadMore() {
      return (
        this.showListFeedback &&
        this.isMallStyle &&
        this.normalizedDataInitialized &&
        this.isLoading &&
        this.hasMore &&
        this.mallList.length > 0
      );
    },
    showMallNoMore() {
      return (
        this.showListFeedback &&
        this.isMallStyle &&
        this.normalizedDataInitialized &&
        !this.isLoading &&
        !this.hasMore &&
        this.mallList.length > 0
      );
    },
    normalizedDataInitialized() {
      const value = this.dataInitialized;
      if (typeof value === "boolean") return value;
      if (typeof value === "number") return value !== 0;
      if (typeof value === "string") {
        const normalized = value.trim().toLowerCase();
        if (normalized === "true" || normalized === "1") return true;
        if (normalized === "false" || normalized === "0" || normalized === "") return false;
      }
      return !!value;
    },
  },
  mounted() {
  },
  beforeDestroy() {
    this.clearProgressiveRenderTimer();
    Object.keys(this.mallRefreshFlashTimers || {}).forEach((id) => clearTimeout(this.mallRefreshFlashTimers[id]));
  },
  methods: {
    isMarketingSeckill(item) { return hasMarketingSeckillPrice(item,this.marketingPrices); },
    marketingDisplayPrice(item, original) { return marketingPriceText(item,this.marketingPrices,original); },
    marketingHasPrice(item) { return !!this.marketingDisplayPrice(item,'') || this.hasVisiblePrice(item); },
    clearProgressiveRenderTimer() {
      if (this.progressiveRenderTimer) {
        clearTimeout(this.progressiveRenderTimer);
        this.progressiveRenderTimer = null;
      }
    },
    getProductIdentity(item) {
      if (!item) return "";
      if (item.id !== undefined && item.id !== null) return `id:${item.id}`;
      if (item.productId !== undefined && item.productId !== null) return `product:${item.productId}`;
      if (item.transferId !== undefined && item.transferId !== null) return `transfer:${item.transferId}`;
      return "";
    },
    // 两次列表的商品集合是否一致（允许顺序变化、字段被打 patch）
    hasSameIdSet(oldList, list) {
      const collectIds = (arr) =>
        Array.isArray(arr)
          ? arr.map((item) => this.getProductIdentity(item)).filter(Boolean)
          : null;
      const oldIds = collectIds(oldList);
      const nextIds = collectIds(list);
      if (!oldIds || !nextIds) return false;
      if (!oldIds.length || oldIds.length !== nextIds.length) return false;
      const oldIdSet = new Set(oldIds);
      return nextIds.every((id) => oldIdSet.has(id));
    },
    /**
     * 新旧列表是否属于"同一批数据"：换了数组对象但商品集合大体重合
     * （列表被服务端重排、补拉重写等），此时应按延续处理，保留已渲染条数。
     */
    hasMostlySameIdSet(oldList, list) {
      if (!Array.isArray(oldList) || !Array.isArray(list)) return false;
      const oldIds = oldList
        .map((item) => this.getProductIdentity(item))
        .filter(Boolean);
      if (!oldIds.length || !list.length) return false;
      const oldIdSet = new Set(oldIds);
      const hit = list.filter((item) => {
        const id = this.getProductIdentity(item);
        return id && oldIdSet.has(id);
      }).length;
      const minSize = Math.min(oldIdSet.size, list.length);
      return minSize > 0 && hit / minSize >= 0.6;
    },
    isSameListPrefix(oldList, list) {
      if (!Array.isArray(oldList) || !Array.isArray(list)) return false;
      if (!oldList.length || list.length <= oldList.length) return false;
      for (let i = 0; i < oldList.length; i++) {
        const oldId = this.getProductIdentity(oldList[i]);
        const nextId = this.getProductIdentity(list[i]);
        if (oldId && nextId) {
          if (oldId !== nextId) return false;
        } else if (oldList[i] !== list[i]) {
          return false;
        }
      }
      return true;
    },
    resetProgressiveRender(list, options = null) {
      this.clearProgressiveRenderTimer();
      const total = Array.isArray(list) ? list.length : 0;
      const preserveExisting = options && options.preserveExisting;
      const previousLength = options && Number(options.previousLength);
      const preservedCount = preserveExisting
        ? Math.max(
          this.progressiveRenderCount || 0,
          Number.isFinite(previousLength) ? previousLength : 0
        )
        : 0;
      this.progressiveRenderCount = Math.min(
        total,
        Math.max(24, preservedCount)
      );
      if (this.progressiveRenderCount < total) {
        this.scheduleProgressiveRender(total);
      }
    },
    scheduleProgressiveRender(total) {
      this.progressiveRenderTimer = setTimeout(() => {
        this.progressiveRenderCount = Math.min(this.progressiveRenderCount + 6, total);
        if (this.progressiveRenderCount < total) {
          this.scheduleProgressiveRender(total);
        } else {
          this.progressiveRenderTimer = null;
        }
      }, 80);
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
	copyAttributeValue(text) {
	  if (!text) return;
	  uni.setClipboardData({
	    data: text,
	    success: () => uni.showToast({ title: "已复制", icon: "none" }),
	    fail: () => uni.showToast({ title: "复制失败", icon: "none" }),
	  });
	},

    syncActiveListTab(index, force) {
      const next = Number(index);
      const tab = Number.isFinite(next) ? next : 0;
      if (!force && this.tabIndex === tab) return;
      this.tabIndex = tab;
      if (this.isMallStyle) {
        const tabMap = ["all", "new", "video", "album"];
        this.mallTab = tabMap[tab] || "all";
      }
    },
    handleOpenStylePopup() {
      this.$emit("open-style-popup");
    },
    setMallTab(tab) {
      this.mallTab = tab;
      if (tab === "new") {
        this.sortType = "new";
        this.handleReloadData();
      }
    },
    handleTabChange(index) {
      // 价格排序逻辑已隐藏，移除相关代码
      this.tabIndex = index;

      // 如果是商城风格，同时设置 mallTab
      if (this.isMallStyle) {
        const tabMap = ['all', 'new', 'video', 'album'];
        this.setMallTab(tabMap[index]);
      }

      // 设置排序类型 - 只有全部和上新需要重新加载数据
      switch (index) {
        case 0:
          this.sortType = "time";
          this.handleReloadData();
          break;
        case 1:
          this.sortType = "new";
          this.handleReloadData();
          break;
        case 2:
          // 视频：仅客户端筛选，不重新加载数据
          break;
        case 3:
          // 图集：仅客户端筛选，不重新加载数据
          break;
      }
      console.log("标签切换：", this.tabIndex, "排序类型：", this.sortType);
    },
    handleReloadData() {
      console.log(
        "收到子组件的重新加载请求，排序类型：",
        this.sortType,
        "价格升序：",
        this.priceAscending
      );
      this.dataReload(this.userId, this.sortType, this.priceAscending);
    },
    handleSearch() {
      this.handleProductSearch();
    },
    gotoDetail(item) {
      const productId = getProductId(item) || (item && item.id);
      if (!productId) return;
      const sessionLink = getShareShopLink();
      const sessionUserId = getShareShopUserId();
      const shopLink = sessionLink && (!this.userId || !sessionUserId || String(this.userId) === String(sessionUserId))
        ? sessionLink
        : "";
      const url = shopLink
        ? buildShareShopUrl("/subpages/shop/productDetail/productDetail", {
          id: productId,
          userId: this.userId || "",
          shopLink,
          from: "share"
        })
        : `/subpages/shop/productDetail/productDetail?id=${productId}`;
      // 需求 8：访客点商品卡片/标题统一走“商品详情”门控；
      // 模式2 用带 id 的完整 URL 作为 pathOverride，避免跳到无参数详情页。
      if (typeof this.guestLoginGuard === "function" &&
        !this.guestLoginGuard("product_detail", { pathOverride: url })) return;
      uni.navigateTo({
        url,
      });
    },
    onCategoryClick() {
      this.$emit("category-click");
    },
    onChatClick() {
      this.$emit("chat-click");
    },
    onBatchForwardClick() {
      this.$emit("batch-forward-click");
    },
    onBatchShareClick() {
      this.$emit("batch-share-click");
    },
    onCartClick(item) {
      this.$emit("open-spec", { item, mode: "cart" });
    },
    handleOpenSpec(data) {
      this.$emit("open-spec", data);
    },
    handleInquiry() {
      this.$emit("chat-click");
    },
    getImageUrl(img) {
      if (!img) return "";
      if (typeof img === "object" && !Array.isArray(img)) {
        img = img.fileType === "video"
          ? (img.filePath ?? img.fileUrl ?? img.path ?? img.url ?? img.src ?? "")
          : (img.url ?? img.src ?? img.path ?? img.filePath ?? img.image ?? img.img ?? img.coverUrl ?? img.thumbUrl ?? img.fileUrl ?? "");
      }
      return img ? normalizeImageUrl(img, uploadUrl) : "";
    },
    onShareClick(item) {
      const shareProxyRef =
        this.$refs.productListRef || this.$refs.mallShareProxyRef;
      if (
        shareProxyRef &&
        typeof shareProxyRef.handleQuickShare === "function"
      ) {
        shareProxyRef.handleQuickShare(item);
        return;
      }
      this.$emit("open-share-panel", item);
    },
    async resolveRemoteImageToTempPath(remoteUrl, options = {}) {
      const { showFallbackToast = true } = options;
      const normalized = String(remoteUrl || "").trim();
      if (!normalized) return null;

      const directDownload = () =>
        new Promise((resolve, reject) => {
          uni.downloadFile({
            url: normalized,
            success: (res) => {
              if (res.statusCode === 200 && res.tempFilePath) {
                resolve(res.tempFilePath);
              } else {
                reject(new Error("downloadFile bad status"));
              }
            },
            fail: reject,
          });
        });

      try {
        return await directDownload();
      } catch (e) {
        try {
          const result = await this.$image.uploadFromUrl(normalized, "images/product", 3, false, { showLoading: false });
          if (result && result.code === 200 && result.data) {
            const filePathOrUrl = result.data.filePath ?? result.data.path ?? result.data.url ?? "";
            if (filePathOrUrl) {
              const ourUrl = this.getImageUrl(filePathOrUrl);
              if (ourUrl) {
                return await new Promise((resolve, reject) => {
                  uni.downloadFile({
                    url: ourUrl,
                    success: (sres) => {
                      if (sres.statusCode === 200 && sres.tempFilePath) {
                        resolve(sres.tempFilePath);
                      } else {
                        reject(new Error("downloadFile bad status"));
                      }
                    },
                    fail: reject,
                  });
                });
              }
            }
          }
        } catch (e2) {
          console.error("resolveRemoteImageToTempPath uploadFromUrl:", e2);
        }
      }

      // #ifdef H5
      try {
        if (showFallbackToast) {
          if (typeof window !== "undefined" && window.open) {
            window.open(normalized, "_blank");
          }
          uni.showToast({
            title: "已在新标签页打开图片，可右键另存为",
            icon: "none",
            duration: 3000,
          });
        }
      } catch (e3) {}
      return false;
      // #endif

      // #ifndef H5
      try {
        uni.setClipboardData({ data: normalized });
      } catch (e3) {}
      if (showFallbackToast) {
        uni.showToast({
          title: "图片链接已复制，请在系统浏览器中打开保存",
          icon: "none",
          duration: 3500,
        });
      }
      return false;
      // #endif
    },
    /**
     * 下载商品图片或视频（适配小程序 / APP / H5）
     * @param item 商品对象
     */
    async handleDownload(item) {
      const medias = this.getProductMediaList(item).slice();
      if (!medias || medias.length === 0) {
        uni.showToast({ title: "暂无图片", icon: "none" });
        return;
      }

	      const downloads = medias.map(media => {
	        const url = this.getImageUrl(media);
	        return url ? { url, type: resolveDownloadMediaType(media, url) } : null;
	      }).filter(Boolean);
	      const urls = downloads.map(media => media.url);
      const total = urls.length;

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
        uni.showToast({ title: `已触发${successCount}个文件下载`, icon: "success", duration: 2000 });
        // #endif
        // #ifndef H5
        uni.showToast({ title: `已保存${successCount}个文件`, icon: "success", duration: 2000 });
        // #endif
      } else if (fallbackCount > 0) {
        // #ifdef H5
        try {
          if (fallbackUrls.length && typeof window !== "undefined" && window.open) {
            window.open(fallbackUrls[0], "_blank");
          }
        } catch (e) {}
        if (fallbackUrls.length > 1) {
          try { uni.setClipboardData({ data: fallbackUrls.join("\n") }); } catch (e) {}
        }
        uni.showToast({
          title: fallbackUrls.length > 1 ? "已打开首个文件，全部链接已复制" : "已在新标签页打开，可右键另存为",
          icon: "none", duration: 3500,
        });
        // #endif
        // #ifndef H5
        try {
          if (fallbackUrls.length) { uni.setClipboardData({ data: fallbackUrls.join("\n") }); }
        } catch (e) {}
        uni.showToast({
          title: "文件链接已复制，请在系统浏览器中打开保存",
          icon: "none", duration: 3500,
        });
        // #endif
      } else {
        uni.showToast({ title: "下载失败", icon: "none" });
      }

      setTimeout(() => {
        this.copyText(item.description);
      }, 500);
    },

    isBuyVisible(item) {
      return !this.isMine && this.hasVisiblePrice(item);
    },
    async ontRansfer(item) {
      if (!item || !item.id) {
        uni.showToast({ title: "商品信息异常", icon: "none" });
        return;
      }

      // 需求 8：一键转存必须在“未登录”提示之前先走访客门控；
      // 模式2 直接用带 transferId 的转存页路径，确保目标小程序打开的是当前商品。
      const transferUrl = `/subpages/shop/transferProduct/transferProduct?transferId=${encodeURIComponent(item.id)}&userId=${encodeURIComponent(this.userId || "")}`;
      if (typeof this.guestLoginGuard === "function" &&
        !this.guestLoginGuard("transfer", { pathOverride: transferUrl })) return;

      const token = uni.getStorageSync("token");
      if (!token) {
        uni.showToast({ title: "请先登录", icon: "none" });
        return;
      }

      const currentUserId = uni.getStorageSync("userId") || uni.getStorageSync("id");
      const ownerId = item?.createUserId || item?.createUserID || item?.userId || item?.ownerId;
      if (ownerId && currentUserId && String(ownerId) === String(currentUserId)) {
        uni.showToast({ title: "这是您自己的商品", icon: "none" });
        return;
      }

      const displayPriceText = this.getDisplayPriceText(item);
      const displayPriceNum = Number.isFinite(Number(item && item.displayPriceNum))
        ? Number(item.displayPriceNum)
        : (Number.isFinite(Number(item && item.priceNum)) ? Number(item.priceNum) : 0);
      const displayPriceLabel = item && item.displayPriceLabel !== undefined && item.displayPriceLabel !== null
        ? String(item.displayPriceLabel)
        : "";

      const query = [
        `transferId=${encodeURIComponent(item.id)}`,
        `displayPrice=${encodeURIComponent(displayPriceText || "")}`,
        `displayPriceNum=${encodeURIComponent(displayPriceNum || 0)}`,
        `displayPriceLabel=${encodeURIComponent(displayPriceLabel || "")}`,
        `userId=${encodeURIComponent(this.userId || "")}`,
      ].join("&");

      uni.navigateTo({
        url: `/subpages/shop/transferProduct/transferProduct?${query}`,
      });
    },
    onBuy(item) {
      this.$emit("open-spec", { item, mode: "buy" });
    },
    refreshMallOwnerList(payload = null) {
      if (payload) {
        this.$emit("owner-product-action", payload);
        return;
      }
      this.handleReloadData();
    },
    handleUpdate(item) {
      uni.navigateTo({
        url: `/subpages/shop/addProduct/addProduct?id=${item.id}&from=shopHome`,
      });
    },
    handleDelete(item) {
      uni.showModal({
        title: "提示",
        content: "确定要删除该商品吗？",
        success: async (res) => {
          if (!res.confirm) return;
          const result = await this.$post(`/product/delete/${item.id}`, {}, { showLoading: false });
          if (result.success) {
            this.markMallItemHidden(item.id);
            uni.showToast({ title: result.message || "删除成功", icon: "success" });
            this.refreshMallOwnerList({
              type: "delete",
              productId: item.id,
            });
          } else {
            uni.showToast({ title: result.message || "删除失败", icon: "none" });
          }
        },
      });
    },
    handleTakeOff(item) {
      uni.showModal({
        title: "提示",
        content: "确定要下架该商品吗？",
        success: async (res) => {
          if (!res.confirm) return;
          const result = await this.$post(`/product/${item.id}/unpublish`, {}, { showLoading: false });
          if (result.success) {
            this.$set(item, "status", 2);
            uni.showToast({ title: result.message || "下架成功", icon: "success" });
            this.refreshMallOwnerList({
              type: "patch",
              productId: item.id,
              patch: { status: 2 },
            });
          } else {
            uni.showToast({ title: result.message || "下架失败", icon: "none" });
          }
        },
      });
    },
    handleTakeOn(item) {
      uni.showModal({
        title: "提示",
        content: "确定要上架该商品吗？",
        success: async (res) => {
          if (!res.confirm) return;
          const result = await this.$post(`/product/${item.id}/publish`, {}, { showLoading: false });
          if (result.success) {
            this.$set(item, "status", 1);
            uni.showToast({ title: result.message || "上架成功", icon: "success" });
            this.refreshMallOwnerList({
              type: "patch",
              productId: item.id,
              patch: { status: 1 },
            });
          } else {
            uni.showToast({ title: result.message || "上架失败", icon: "none" });
          }
        },
      });
    },
    async handleSticky(item) {
      if (!item || !item.id) return;
      if (!this._pinFlight) this._pinFlight = createSingleFlight();
      // 后端 /pin 是 toggle 语义：连点会把状态来回切，且提示按点击瞬间的快照算，
      // 快照过期后就会冒出与实际不符的"取顶成功"。同一商品在途的请求直接忽略。
      await this._pinFlight(item.id, async () => {
        const wasPinned = item.isPinned == 1;
        let result = null;
        try {
          result = await this.$post(`/product/${item.id}/pin`, {}, { showLoading: false });
        } catch (error) {
          console.error("[商品操作] 置顶失败", error);
          uni.showToast({ title: "置顶失败，请稍后重试", icon: "none" });
          return;
        }
        if (!result || !result.success) {
          uni.showToast({ title: (result && result.message) || "置顶失败", icon: "none" });
          return;
        }
        // 以服务端回写的真实状态为准，避免连点后本地快照过期造成状态/提示错位
        const nextPinned = resolvePinnedState(result, wasPinned ? 0 : 1);
        this.$set(item, "isPinned", nextPinned);
        uni.showToast({
          title: nextPinned === 1 ? "置顶成功" : "取顶成功",
          icon: "success",
        });
        this.refreshMallOwnerList({
          type: "patch",
          productId: item.id,
          patch: { isPinned: nextPinned },
          moveToTop: nextPinned === 1,
          resortFromServer: nextPinned === 0,
        });
      });
    },
    async handleRefresh(item) {
      if (!item || !item.id) return;
      uni.showActionSheet({
        itemList: ["刷新到顶部", "刷新到附近", "刷新至指定位置", "原地刷新"],
        success: ({ tapIndex }) => {
          // 选参照商品把刷新的商品插到其前/后（弹层由宿主页 user.vue 承载）
          if (tapIndex === 2) {
            this.refreshMallOwnerList({ type: "refresh-position-request", productId: item.id });
            return;
          }
          this.doRefreshProduct(item, tapIndex === 0 ? "top" : (tapIndex === 1 ? "near" : "stay"));
        },
      });
    },
    async doRefreshProduct(item, refreshMode) {
      try {
        const result = await this.$post(`/product/${item.id}/refresh`, {}, { showLoading: false });
        if (result.success) {
          const now = Date.now();
          this.$set(item, "updateTime", now);
          this.$set(item, "update_time", now);
          this.$set(item, "relaCreateTime", now);
          this.$set(item, "rela_create_time", now);
          this.markMallItemRefreshed(item.id);
          this.refreshMallOwnerList({
            type: "refresh",
            productId: item.id,
            patch: {
              updateTime: now,
              update_time: now,
              relaCreateTime: now,
              rela_create_time: now,
            },
            moveToTop: refreshMode === "top",
            moveNearby: refreshMode === "near",
          });
        } else {
          uni.showToast({ title: result.message || "刷新失败", icon: "none" });
        }
      } catch (error) {
        console.error("刷新商品失败", error);
        uni.showToast({ title: "刷新失败", icon: "none" });
      }
    },
    isVideoItem(item) {
      try {
        return hasVideoProduct(item);
      } catch (e) {
        return false;
      }
    },
    getCoverUrl(item) {
      try {
        const loadState = this.failedCoverProductIds[this.getCoverKey(item)];
        if (loadState === 'placeholder') return '';
        if (loadState === 'original') return this.getOriginalCoverUrl(item);
        const list = this.getProductThumbnailMediaList(item);
        const first = Array.isArray(list) ? list[0] : '';
        if (!first) return '';
        const original = this.getProductMediaList(item)[0];
        if (this.isVideoMedia(original) || this.isVideoMedia(first)) {
          // 明确封面优先，不能把对象压成视频URL后丢失封面与签名。
          const explicit = [original, first].find(media => this.hasExplicitVideoCover(media));
          if (explicit) return getVideoPosterUrl(explicit, uploadUrl);
          const firstUrl = this.getImageUrl(first);
          if (!this.isVideoUrl(firstUrl) && (!this.isVideoMedia(first) || firstUrl !== this.getImageUrl(original))) {
            return getListThumbUrl(firstUrl, uploadUrl, 360) || firstUrl;
          }
          const image = list.slice(1).find(media => !this.isVideoMedia(media));
          if (image) return this.getDisplayImageUrl(image);
        }
        return this.getDisplayImageUrl(first);
      } catch (e) {
        return '';
      }
    },
		getCoverKey(item) {
		  return String((item && (item.id || item.productId || item.product_id)) || 'unknown');
		},
		handleCoverLoadError(item) {
		  const key = this.getCoverKey(item);
		  if (this.failedCoverProductIds[key] === 'placeholder') return;
		  const originalUrl = this.getOriginalCoverUrl(item);
		  const currentUrl = this.getCoverUrl(item);
		  // COS 缩略图或视频封面失败时，先回退到同一张原图；仍失败才使用本地占位图。
		  if (originalUrl && originalUrl !== currentUrl && this.failedCoverProductIds[key] !== 'original') {
			this.$set(this.failedCoverProductIds, key, 'original');
			return;
		  }
		  this.$set(this.failedCoverProductIds, key, 'placeholder');
		},
    getOriginalCoverUrl(item) {
      const list = this.getProductMediaList(item);
      const first = Array.isArray(list) ? list[0] : "";
      if (!first) return "";
      const firstUrl = this.getImageUrl(first);
      if (this.isVideoMedia(first)) {
        if (this.hasExplicitVideoCover(first)) return getVideoPosterUrl(first, uploadUrl);
        const image = list.slice(1).find(media => !this.isVideoMedia(media));
        return image ? this.getImageUrl(image) : getVideoPosterUrl(first, uploadUrl);
      }
      return firstUrl;
    },
    getProductThumbnailMediaList(item) {
      if (!item) return [];
      const candidates = [
        item.imageListThumbnail,
        item.mainImageThumbnail,
      ];
      for (let i = 0; i < candidates.length; i++) {
        const list = parseMediaList(candidates[i]);
        if (list.length) return list;
      }
      return this.getProductMediaList(item);
    },
    markMallItemHidden(productId) {
      const idStr = String(productId);
      this.$set(this.hiddenMallProductIds, idStr, true);
    },
    markMallItemRefreshed(productId) {
      const idStr = String(productId);
      this.$set(this.refreshedMallProductIds, idStr, true);
      if (this.mallRefreshFlashTimers[idStr]) {
        clearTimeout(this.mallRefreshFlashTimers[idStr]);
      }
      this.mallRefreshFlashTimers[idStr] = setTimeout(() => {
        this.$delete(this.refreshedMallProductIds, idStr);
        delete this.mallRefreshFlashTimers[idStr];
      }, 1200);
    },
    isMallItemJustRefreshed(productId) {
      const idStr = String(productId);
      return !!this.refreshedMallProductIds[idStr];
    },
    getProductMediaList(item) {
      const normalized = resolveProductMediaList(item);
      if (normalized.length) return normalized;
      if (!item) return [];
      const candidates = [
        item.imageList,
        item.images,
        item.image,
        item.imageUrls,
        item.picUrls,
        item.detailList,
        item.mainImage,
        item.mainImageUrl,
        item.productImage,
        item.cover,
        item.coverUrl,
        item.videoList,
        item.videoUrl,
      ];
      for (let i = 0; i < candidates.length; i++) {
        const list = parseMediaList(candidates[i]);
        if (list.length) return list;
      }
	  return [];
	},
	parseMallAttributeList(value) {
	  if (Array.isArray(value)) return value;
	  if (value === undefined || value === null || value === "") return [];
	  const parsed = parseSpec(value);
	  if (Array.isArray(parsed)) return parsed;
	  return parsed ? [parsed] : [];
	},
	normalizeMallAttributeValues(values) {
	  const result = [];
	  const seen = {};
	  const ignored = ["null", "undefined", "默认", "默认规格", "默认颜色", "默认分类", "无", "暂无", "未分类", "请选择"];
	  (values || []).forEach((value) => {
	    if (value === undefined || value === null) return;
	    const text = String(value).replace(/[\u200B-\u200D\uFEFF]/g, "").trim();
	    if (!text || ignored.includes(text) || seen[text]) return;
	    seen[text] = true;
	    result.push(text);
	  });
	  return result;
	},
	getMallCategoryValues(item) {
	  const values = [];
	  if (item && item.categoryNames) values.push(...String(item.categoryNames).split(/[,，]/));
	  this.parseMallAttributeList(item && item.categoryList).forEach((category) => {
	    if (typeof category === "string") values.push(category);
	    else if (category && typeof category === "object") {
	      values.push(category.categoryName || category.name || category.title || category.label || "");
	    }
	  });
	  return this.normalizeMallAttributeValues(values);
	},
	getMallSpecValues(item) {
	  const colors = [];
	  const specs = [];
	  this.parseMallAttributeList(item && item.specDetailList).forEach((detail) => {
	    if (!detail || typeof detail !== "object") return;
	    const main = detail.specValue || detail.ruleValue || detail.size || detail.sizeName || detail.spec || "";
	    const sub = detail.subSpecValue || detail.color || detail.colorName || detail.subSpec || "";
	    const mainName = String(detail.specName || "");
	    const subName = String(detail.subSpecName || "");
	    if (mainName.includes("颜色")) {
	      colors.push(main);
	      specs.push(sub);
	    } else if (subName.includes("颜色")) {
	      colors.push(sub);
	      specs.push(main);
	    } else {
	      colors.push(sub);
	      specs.push(main);
	    }
	  });
	  return {
	    colors: this.normalizeMallAttributeValues(colors),
	    specs: this.normalizeMallAttributeValues(specs),
	  };
	},
	getMallRemarkText(item) {
	  if (!item) return "";
	  const direct = item.remark;
	  if (direct && typeof direct === "object") return direct.remark || direct.text || direct.content || "";
	  if (typeof direct === "string") {
	    const text = direct.trim();
	    if (text.startsWith("{")) {
	      try {
	        const parsed = JSON.parse(text);
	        if (parsed && typeof parsed === "object") return parsed.remark || parsed.text || parsed.content || "";
	      } catch (e) {}
	    }
	    return direct;
	  }
	  return item.remarkText || item.remark_text || item.note || "";
	},
	getMallFieldVisibilityType(item, field) {
	  if (!item) return "";
	  const value = item[field];
	  const nestedType = value && typeof value === "object" ? value.type : undefined;
	  const flatType = item[`${field}Type`] !== undefined ? item[`${field}Type`] : item[`${field}_type`];
	  const type = nestedType !== undefined && nestedType !== null ? nestedType : flatType;
	  return type === undefined || type === null || type === "" ? "" : String(type);
	},
	getMallProductAttributeRows(item) {
	  if (!item) return [];
	  const rows = [];
	  const addRow = (label, type, values, options = {}) => {
	    const normalized = this.normalizeMallAttributeValues(values);
	    if (normalized.length) rows.push({ label, type, values: normalized, ...options });
	  };
	  addRow("分类", "chips", this.getMallCategoryValues(item));
	  addRow("货号", "text", [item.productCode, item.product_code, item.skuCode, item.sku_code]);
	  addRow("商品简称", "text", [item.name, item.shortName, item.short_name, item.briefName, item.simpleName]);
	  const specValues = this.getMallSpecValues(item);
	  addRow("颜色", "chips", specValues.colors);
	  addRow("规格", "chips", specValues.specs);
	  const remarkObject = item.remark && typeof item.remark === "object" ? item.remark : {};
	  const weightValue = item.weight !== undefined && item.weight !== null ? item.weight : remarkObject.weight;
	  const weightNumber = Number(weightValue);
	  addRow("重量", "text", [Number.isFinite(weightNumber) && weightNumber > 0 ? `${weightNumber} kg` : ""]);
	  const inventoryValue = item.inventory !== undefined && item.inventory !== null
	    ? item.inventory
	    : (item.stock !== undefined && item.stock !== null ? item.stock : remarkObject.inventory);
	  addRow("库存", "text", [getProductInventoryDisplayText(item, inventoryValue, this.isMine ? { mode: 'exact' } : this.inventoryDisplayConfig)]);
	  const remarkType = this.getMallFieldVisibilityType(item, "remark");
	  if (this.isMine || !remarkType || remarkType === "1") {
	    addRow("备注", "text", [this.getMallRemarkText(item)], { copyable: true });
	  }
	  return rows;
	},
	getMallPriceVisibilityLabel(type) {
	  return { "1": "公开", "2": "私密", "3": "部分可见", "4": "不给谁看" }[String(type || "")] || "暂无";
	},
	getMallOwnerPriceGroupRows(item) {
	  if (!item || !this.isMine) return [];
	  return [
	    { label: "售价", field: "price" },
	    { label: "拿货价", field: "price1" },
	    { label: "批发价", field: "price2" },
	    { label: "打包价", field: "price3" },
	    { label: "代发价", field: "price4" },
	  ].map((definition) => {
	    let value = this.extractPriceText(item[definition.field]);
	    if (!this.isPositivePriceText(value)) {
	      value = this.getPriceRangeFromSpecDetails(item.specDetailList, [definition.field]);
	    }
	    if (definition.field === "price" && !this.isPositivePriceText(value)) value = this.getDisplayPriceText(item);
	    if (!this.isPositivePriceText(value)) return null;
	    let visibilityType = this.getMallFieldVisibilityType(item, definition.field);
	    if (!visibilityType && definition.field === "price1") visibilityType = "2";
	    const hidden = visibilityType === "2" || visibilityType === "4";
	    return {
	      ...definition,
	      value,
	      visibilityLabel: this.getMallPriceVisibilityLabel(visibilityType),
	      visibilityIcon: hidden ? "eye-off" : "eye",
	      visibilityColor: visibilityType === "1" ? "#2f80ed" : "#969ba5",
	    };
	  }).filter(Boolean);
	},
	isVideoUrl(url) {
      return typeof url === 'string' && getMediaType(url, uploadUrl) === 'video';
    },
    isVideoMedia(media) {
      return !!media && (String(media.fileType || '').toLowerCase() === 'video' || getMediaType(media, uploadUrl) === 'video');
    },
    hasExplicitVideoCover(media) {
      return !!media && typeof media === 'object' && !!(media.coverUrl || media.thumbUrl || media.poster || media.thumbnailUrl || media.cover);
    },
		getImageUrl(img) {
		  if (!img) return "";
		  if (typeof img === "object" && !Array.isArray(img)) {
			img = img.fileType === "video"
			  ? (img.filePath ?? img.fileUrl ?? img.path ?? img.url ?? img.src ?? "")
			  : (img.url ?? img.src ?? img.path ?? img.filePath ?? img.image ?? img.img ?? img.fileUrl ?? img.coverUrl ?? img.thumbUrl ?? "");
		  }
      return img ? normalizeImageUrl(img, uploadUrl) : "";
    },
    getDisplayImageUrl(img) {
      try {
        if (!img) return '';
        const url = this.getImageUrl(img);
        if (!url) return '';
        if (this.isVideoMedia(img)) return getVideoPosterUrl(img, uploadUrl);
        return getListThumbUrl(url, uploadUrl, 360) || url;
      } catch (e) {
        return '';
      }
    },
    extractPriceText(input) {
      if (input === undefined || input === null) return "";
      if (typeof input === "object") {
        const v = input && input.price !== undefined ? input.price : "";
        if (typeof v === "object") return "";
        return this.formatPriceValue(v);
      }
      return this.formatPriceValue(input);
    },
    formatPriceValue(value) {
      if (value === undefined || value === null) return "";
      const str = String(value).trim();
      if (!str) return "";
      const num = Number(str);
      if (Number.isFinite(num)) {
        if (num <= 0) return "";
        return this.formatPriceNumber(num);
      }
      const numbers = this.parsePriceNumbers(str);
      if (!numbers.length || numbers.every((n) => n <= 0)) {
        return "";
      }
      return str;
    },
    parsePriceNumbers(text) {
      if (!text) return [];
      const matches = String(text).match(/[0-9]+(\.[0-9]+)?/g);
      if (!matches) return [];
      return matches.map((s) => Number(s)).filter((n) => Number.isFinite(n));
    },
    isPositivePriceText(text) {
      const nums = this.parsePriceNumbers(text);
      return nums.length > 0 && nums.some((n) => n > 0);
    },
    formatPriceNumber(num) {
      if (!Number.isFinite(num) || num <= 0) return "";
      if (Number.isInteger(num)) return String(num);
      return String(Math.round(num * 100) / 100).replace(/\.0+$|(\.\d*[1-9])0+$/, "$1");
    },
    getPriceRangeFromSpecDetails(specDetailList, priorityFields) {
      let list = specDetailList;
      if (!list) return "";
      if (typeof list === "string") {
        try {
          list = JSON.parse(list);
        } catch (e) {
          return "";
        }
      }
      if (!Array.isArray(list) || !list.length) return "";

      for (const field of priorityFields) {
        const values = list
          .map((detail) => Number(detail && detail[field]))
          .filter((num) => Number.isFinite(num) && num > 0);
        if (!values.length) continue;
        const min = Math.min(...values);
        const max = Math.max(...values);
        if (min === max) return this.formatPriceNumber(min);
        const minText = this.formatPriceNumber(min);
        const maxText = this.formatPriceNumber(max);
        if (!minText || !maxText) return "";
        return `${minText}~${maxText}`;
      }
      return "";
    },
    hasVisiblePrice(item) {
      return !!this.getDisplayPriceText(item);
    },
    getDisplayPriceText(item) {
      if (!item) return "";

      const isOwnerView = !!this.isMine;
      if (!isOwnerView) {
        const direct = this.extractPriceText(item.displayPrice);
        if (this.isPositivePriceText(direct)) return direct;
      }

      const priorityFields = ["price", "price2", "price3", "price4"];
      for (const field of priorityFields) {
        const text = this.extractPriceText(item[field]);
        if (this.isPositivePriceText(text)) return text;
      }

      const rangeText = this.getPriceRangeFromSpecDetails(item.specDetailList, priorityFields);
      if (rangeText) return rangeText;

      if (!isOwnerView) {
        const fallback = this.extractPriceText(item.price);
        if (this.isPositivePriceText(fallback)) return fallback;
      }

      const direct = this.extractPriceText(item.displayPrice);
      return this.isPositivePriceText(direct) ? direct : "";
    },
    getImageCount(item) {
      try {
        const list = this.getProductMediaList(item);
        return Array.isArray(list) ? list.length : 0;
      } catch (e) {
        return 0;
      }
    },
    navEntryIconSrc(cell) {
      const raw = cell && cell.icon ? String(cell.icon).trim() : "";
      const fallback = "https://qaw.wwyxc.xyz/api/files/images/public/Noimg.png";
      if (!raw) return fallback;
      if (/^https?:\/\//i.test(raw)) return raw;
      if (raw.startsWith("//")) return `https:${raw}`;
      if (
        raw.startsWith("/static/") ||
        raw.startsWith("wxfile:") ||
        raw.startsWith("file:")
      ) {
        return raw;
      }
      const u = normalizeImageUrl(raw, uploadUrl);
      return u || fallback;
    },
    navEntryLabel(cell) {
      const a = cell && cell.linkLabel;
      const b = cell && cell.name;
      const s =
        (typeof a === "string" && a.trim()) ||
        (typeof b === "string" && b.trim()) ||
        "";
      return s || "导航";
    },
    onMallNavCellTap(idx) {
      const items = this.mallNavItemsList;
      const cell = items[idx];
      this.onMallNavCellClick(cell);
    },
    onMallNavCellClick(cell) {
      if (!cell) return;
      if (this.decoratePreviewMode) {
        uni.showToast({ title: "预览中，链接不跳转", icon: "none" });
        return;
      }
      uni.showToast({ title: "链接功能开发中", icon: "none" });
    },
  },
};
</script>

<style lang="scss" scoped>
.three-grid {
  display: flex;
  flex-wrap: wrap;
  padding: 12rpx;
  background: #fff;
  align-items: flex-start;
}
.three-grid-card {
  width: calc((100% - 24rpx) / 3);
  margin-right: 12rpx;
  margin-bottom: 28rpx;
  box-sizing: border-box;
  min-width: 0;
  &:nth-child(3n) { margin-right: 0; }
}
.three-grid-media { position: relative; width: 100%; padding-top: 100%; overflow: hidden; border-radius: 8rpx; background: #fff; }
.three-grid-image { position: absolute; top: 0; left: 0; width: 100%; height: 100%; }
.three-grid-count { position: absolute; top: 6rpx; right: 8rpx; color: #fff; font-size: 22rpx; text-shadow: 0 1rpx 4rpx rgba(0,0,0,.6); }
.three-grid-pinned { position: absolute; left: 4rpx; top: 4rpx; font-size: 18rpx; color: #fff; background: rgba(0,0,0,.5); padding: 2rpx 6rpx; }
.three-grid-title { margin-top: 10rpx; font-size: 22rpx; line-height: 30rpx; height: 60rpx; color: #333; text-align: center; overflow: hidden; display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2; word-break: break-all; }
.three-grid--a {
  padding: 8rpx 8rpx 0;
  .three-grid-card {
    width: calc((100% - 16rpx) / 3);
    margin-right: 8rpx;
    margin-bottom: 18rpx;
    &:nth-child(3n) { margin-right: 0; }
  }
  .three-grid-media { border-radius: 4rpx; }
  .three-grid-count { top: auto; right: 8rpx; bottom: 8rpx; font-size: 20rpx; }
  .three-grid-title {
    text-align: left;
    margin-top: 8rpx;
    padding: 0 2rpx;
    font-size: 22rpx;
    line-height: 32rpx;
    height: 64rpx;
    color: #222;
  }
  .two-fold-share {
    top: 8rpx;
    right: 8rpx;
    width: 40rpx;
    height: 40rpx;
    background: rgba(0, 0, 0, .28);
  }
}
.three-grid--b {
  padding: 10rpx 8rpx 0;
  background: #f2f2f2;
  .three-grid-card {
    width: calc((100% - 16rpx) / 3);
    margin-right: 8rpx;
    margin-bottom: 18rpx;
    border: 1rpx solid #e4e4e4;
    padding: 6rpx 6rpx 0;
    background: #fff;
    box-shadow: 0 4rpx 0 -1rpx #fff, 0 5rpx 0 -1rpx #cfcfcf,
      0 9rpx 0 -2rpx #fff, 0 10rpx 0 -2rpx #c4c4c4,
      0 12rpx 10rpx -4rpx rgba(0, 0, 0, .18);
    &:nth-child(3n) { margin-right: 0; }
  }
  .three-grid-media { border-radius: 0; }
  .three-grid-count {
    top: auto;
    right: 8rpx;
    bottom: 8rpx;
    left: auto;
    font-size: 22rpx;
    color: #fff;
    text-shadow: 0 1rpx 4rpx rgba(0, 0, 0, .75);
  }
  .three-grid-title {
    display: block;
    height: 44rpx;
    line-height: 44rpx;
    margin-top: 0;
    padding: 0 6rpx;
    text-align: left;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 20rpx;
    color: #333;
  }
}
.three-grid--two {
  background: #f5f5f5;
  .three-grid-card {
    width: calc((100% - 12rpx) / 2);
    background: #fff;
    border-radius: 10rpx;
    overflow: hidden;
    margin-bottom: 16rpx;
    &:nth-child(3n) { margin-right: 12rpx; }
    &:nth-child(2n) { margin-right: 0; }
  }
  .three-grid-media { border-radius: 10rpx 10rpx 0 0; }
  .three-grid-count { top: 8rpx; bottom: auto; }
  .three-grid-title { display: block; margin-top: 0; padding: 0 12rpx; text-align: left; font-size: 24rpx; height: 48rpx; line-height: 48rpx; white-space: nowrap; text-overflow: ellipsis; }
}
.three-grid--two-fold {
  padding: 16rpx 16rpx 0;
  background: #f2f2f2;
  .three-grid-card {
    width: calc((100% - 16rpx) / 2);
    margin-right: 16rpx;
    margin-bottom: 28rpx;
    padding: 8rpx 8rpx 0;
    background: #fff;
    border: 1rpx solid #e4e4e4;
    box-shadow: 0 5rpx 0 -1rpx #fff, 0 6rpx 0 -1rpx #cfcfcf,
      0 11rpx 0 -2rpx #fff, 0 12rpx 0 -2rpx #c4c4c4,
      0 14rpx 12rpx -4rpx rgba(0, 0, 0, .18);
    &:nth-child(3n) { margin-right: 16rpx; }
    &:nth-child(2n) { margin-right: 0; }
  }
  .three-grid-media { border-radius: 0; }
  .three-grid-count {
    top: auto;
    right: 12rpx;
    bottom: 12rpx;
    font-size: 28rpx;
    color: #fff;
    text-shadow: 0 1rpx 4rpx rgba(0, 0, 0, .75);
  }
  .three-grid-title {
    display: block;
    height: 56rpx;
    line-height: 56rpx;
    margin-top: 0;
    padding: 0 10rpx;
    text-align: left;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    font-size: 26rpx;
  }
  .two-fold-share { top: 10rpx; right: 10rpx; }
}
.two-fold-share { position: absolute; top: 8rpx; right: 8rpx; width: 48rpx; height: 48rpx; display: flex; align-items: center; justify-content: center; border-radius: 8rpx; background: rgba(0, 0, 0, .22); }
.two-fold-share-icon { width: 28rpx; height: 28rpx; filter: brightness(0) invert(1); }
.two-grid-footer { display: flex; align-items: center; justify-content: space-between; min-height: 48rpx; padding: 0 12rpx 8rpx; }
.two-grid-price { color: #f45b60; font-size: 24rpx; }
.two-grid-inquiry { color: #999; font-size: 22rpx; }
.two-grid-cart { padding: 8rpx; margin-left: auto; }
@import "@/style/empty.scss";


.container {
  background: var(--skin-card-bg, #fff); /* 皮肤下与页面底同色（商品列表区融入背景），无皮肤回退白色 */
  display: flex;
  flex-direction: column;
  width: 100%;
  position: relative;
}

.product-classic-shell--moments {
  background: var(--skin-card-bg, #ffffff);
}

.brand-mall-announce {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin: 0 12rpx 12rpx;
  padding: 14rpx 16rpx;
  border-radius: 12rpx;
  background: var(--skin-announcement-bg, rgba(255, 152, 0, 0.12));
}

.brand-mall-announce__horn {
  flex-shrink: 0;
}

.brand-mall-announce__text {
  flex: 1;
  font-size: 26rpx;
  line-height: 1.4;
  color: #c65d00;
}

.brand-mall-nav {
  margin: 0 12rpx 6rpx;
  padding: 8rpx 0 0;
}

.brand-mall-nav__title {
  display: block;
  font-size: 28rpx;
  font-weight: 600;
  color: var(--skin-module-title, #111);
  margin-bottom: 12rpx;
  padding: 0 16rpx;
}

.brand-mall-nav__grid {
  display: flex;
  flex-direction: row;
  flex-wrap: wrap;
  align-items: flex-start;
  padding: 8rpx 16rpx 12rpx;
  box-sizing: border-box;
}

.brand-mall-nav__grid--cols-4 .brand-mall-nav__cell {
  width: 25%;
}

.brand-mall-nav__grid--cols-5 .brand-mall-nav__cell {
  width: 20%;
}

.brand-mall-nav__cell {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 0;
  box-sizing: border-box;
  padding: 8rpx 4rpx 12rpx;
}

.brand-mall-nav__icon-wrap {
  width: 112rpx;
  height: 112rpx;
  border-radius: 999rpx;
  background: #f0f0f0;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}

.brand-mall-nav__icon {
  width: 112rpx;
  height: 112rpx;
  border-radius: 999rpx;
}

.brand-mall-nav__label {
  margin-top: 10rpx;
  font-size: 24rpx;
  color: var(--skin-nav-label, #333);
  text-align: center;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.brand-mall-carousel {
  width: 100%;
  box-sizing: border-box;
  margin-bottom: 8rpx;
}

.brand-mall-carousel__title {
  display: block;
  font-size: 28rpx;
  font-weight: 600;
  color: #111;
  margin: 0 16rpx 10rpx;
}

.brand-mall-carousel--small {
  padding: 0 16rpx;
}

.brand-mall-carousel--medium {
  padding: 0 14rpx;
}

.brand-mall-carousel--large {
  padding: 0;
}

.brand-mall-carousel__swiper {
  width: 100%;
  overflow: hidden;
}

.brand-mall-carousel__swiper--small {
  height: 200rpx;
  border-radius: 16rpx;
}

.brand-mall-carousel__swiper--medium {
  height: 320rpx;
  border-radius: 16rpx;
}

.brand-mall-carousel__swiper--large {
  height: 400rpx;
}

.brand-mall-carousel__slide-inner {
  width: 100%;
  height: 100%;
  box-sizing: border-box;
}

.brand-mall-carousel--large .brand-mall-carousel__slide-inner {
  padding: 0 8rpx;
  height: 100%;
  box-sizing: border-box;
}

.brand-mall-carousel__img {
  width: 100%;
  height: 100%;
  display: block;
  border-radius: 16rpx;
  background: #eee;
}

.brand-mall-carousel--large .brand-mall-carousel__img {
  border-radius: 20rpx;
}

.brand-mall-carousel__ph {
  width: 100%;
  height: 100%;
  border-radius: 16rpx;
  background: linear-gradient(180deg, #ececec, #e0e0e0);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  box-sizing: border-box;
}

.brand-mall-carousel__ph-text {
  font-size: 24rpx;
  color: #aaa;
}

.mall-topbar {
  position: relative;
  z-index: 6;
  display: flex;
  align-items: center;
  height: 56rpx;
  background-color: #fff;
  margin-bottom: 12rpx;
  /* 商品和菜单之间距离 */
}

.mall-tabs {
  flex: 1;
  height: 100%;
  display: flex;
  align-items: center;
  gap: 4rpx;
  white-space: nowrap;
  padding-left: 12rpx;

  text {
    margin-right: 24rpx;
    color: #999;
    font-size: 26rpx;
    position: relative;
    padding: 0 6rpx;

    &.active {
      color: #267aff;

      &::after {
        content: "";
        position: absolute;
        bottom: -8rpx;
        left: 0;
        right: 0;
        height: 4rpx;
        background-color: #267aff;
        border-radius: 2rpx;
      }
    }
  }
}

.mall-topbar--brand .mall-tabs text.active {
  color: #07c160;

  &::after {
    background-color: #07c160;
  }
}

.mall-actions {
  display: flex !important;
  align-items: center !important;
  gap: 12rpx;
  padding-right: 12rpx;
  flex-shrink: 0;
}

.filter-icon {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0 12rpx;
}

.style-selector {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;

  .count {
    font-size: 21rpx;
    color: #ababac;
    vertical-align: -3rpx;
  }

  &.active {
    color: #000;

    &::after {
      content: "";
      position: absolute;
      bottom: 0rpx;
      width: 42rpx;
      height: 9rpx;
      background-color: #3576f5;
      border-radius: 9rpx;
    }
  }
}



.mall-grid-wrap {
  padding: 2rpx 4rpx 200rpx 4rpx;
  margin: 0 -26rpx;
  background: #fff;
}

.mall-grid-wrap--brand-bar {
  padding-bottom: calc(200rpx + 88rpx + env(safe-area-inset-bottom));
}

.mall-grid {
  display: flex;
  flex-wrap: wrap;
  margin: 0 -4rpx;
}

.mall-list-footer {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14rpx;
  padding: 30rpx 0 12rpx;
}

.mall-list-footer--nomore {
  padding-top: 36rpx;
}

.mall-list-footer__text {
  font-size: 24rpx;
  color: #999;
}

.mall-col {
  width: 50%;
  padding: 0 4rpx 10rpx;
  box-sizing: border-box;
}

@media screen and (min-width: 768px) {
  .mall-col {
    width: 33.33333%;
  }
}

@media screen and (min-width: 1200px) {
  .mall-col {
    width: 25%;
  }
}

.mall-card {
  width: 100%;
  background: #fff;
  border-radius: 18rpx;
  overflow: hidden;
  box-shadow: 0 8rpx 24rpx rgba(0, 0, 0, 0.06);
  box-sizing: border-box;
  transition: box-shadow 0.22s ease, transform 0.22s ease;
}

.mall-card--just-refreshed {
  box-shadow: 0 0 0 2rpx rgba(52, 117, 245, 0.18),
    0 12rpx 28rpx rgba(52, 117, 245, 0.18);
  transform: translateY(-2rpx);
}

// 上次发布定位：新发布角标样式已停用
// .prod-card--new-publish {
//   position: relative;
//   animation: prodNewCardFlash 2s ease-in-out 1;
// }

// .prod-new-badge {
//   position: absolute;
//   top: 12rpx;
//   left: 12rpx;
//   z-index: 6;
//   padding: 4rpx 12rpx;
//   font-size: 20rpx;
//   line-height: 1.4;
//   color: #fff;
//   background: #ff3b30;
//   border-radius: 8rpx;
//   box-shadow: 0 2rpx 8rpx rgba(255, 59, 48, 0.4);
// }

// @keyframes prodNewCardFlash {
//   0% {
//     box-shadow: 0 0 0 0 rgba(52, 117, 245, 0.35);
//   }
//   50% {
//     box-shadow: 0 0 0 8rpx rgba(52, 117, 245, 0.25),
//       0 12rpx 28rpx rgba(52, 117, 245, 0.18);
//   }
//   100% {
//     box-shadow: 0 0 0 0 rgba(52, 117, 245, 0);
//   }
// }

.mall-card-img {
  width: 100%;
  height: 360rpx;
  background: #fff;
  display: block;
}

.mall-card-media {
  position: relative;
  width: 100%;
  height: 360rpx;
  overflow: hidden;
  background: #fff;
}

.mall-card-status-mask {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.26);
  z-index: 6;
  pointer-events: none;
}

.mall-card-status-badge {
  position: absolute;
  top: 12rpx;
  left: 12rpx;
  z-index: 11;
  padding: 8rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.72);
  color: #fff;
  font-size: 20rpx;
  line-height: 1;
  font-weight: 600;
  letter-spacing: 1rpx;
  pointer-events: none;
}

.mall-card-body {
  padding: 14rpx 14rpx 14rpx 14rpx;
  position: relative;
  min-height: 120rpx;
  display: flex;
  flex-direction: column;
}

.mall-card-body--no-price {
  padding-top: 16rpx;
}
.mall-card-body--no-price-no-text {
  padding-top: 12rpx;
  padding-bottom: 12rpx;
}
.mall-card-owner-actions--no-price-no-text,
.mall-card-guest-actions--no-price-no-text {
  margin-top: 0;
}

.mall-card-share {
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

.mall-card-share-icon {
  width: 26rpx;
  height: 26rpx;
  display: block;
  filter: brightness(0) invert(1);
}

.mall-share-proxy {
  position: fixed;
  left: -99999rpx;
  top: -99999rpx;
  width: 0;
  height: 0;
  overflow: hidden;
  pointer-events: none;
  opacity: 0;
}

.mall-card-count {
  position: absolute;
  bottom: 8rpx;
  left: 8rpx;
  background: rgba(0, 0, 0, 0.6);
  color: #fff;
  font-size: 20rpx;
  padding: 4rpx 8rpx;
  border-radius: 8rpx;
  line-height: 1;
  min-width: 24rpx;
  text-align: center;
  z-index: 10;
}

.mall-card-price {
  display: flex;
  align-items: baseline;
  gap: 4rpx;
  color: #e64340;
  font-weight: 700;
  min-height: 45rpx;
}

.mall-card-price--empty {
  display: none;
}

.mall-card-price .yen {
  font-size: 22rpx;
}

.mall-card-price .val {
  font-size: 34rpx;
}

.mall-card-desc-wrapper {
  height: 64rpx;
  min-height: 64rpx;
  overflow: hidden;
  display: flex;
  align-items: flex-start;
  margin-top: 10rpx;
  width: 100%;
}

.mall-card-desc-wrapper--no-price {
  height: 64rpx;
  min-height: 64rpx;
  margin-top: 0;
}

.mall-card-desc {
  font-size: 24rpx;
  color: #333;
  line-height: 32rpx;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  text-overflow: ellipsis;
  width: 100%;
  max-width: 100%;
  min-width: 0;
  box-sizing: border-box;
  padding-right: 8rpx;
  white-space: normal;
  word-break: break-word;
  overflow-wrap: anywhere;
}

.mall-card-desc--no-price {
  -webkit-line-clamp: 2;
}

.mall-card-owner-actions {
  margin-top: 14rpx;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12rpx;
}

.mall-card-owner-action {
  color: #267aff;
  font-size: 22rpx;
  line-height: 44rpx;
  height: 44rpx;
  text-align: center;
  background: #f6f9ff;
  border: 1rpx solid #dce8ff;
  border-radius: 24rpx;
  box-sizing: border-box;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mall-card-guest-actions {
  margin-top: 14rpx;
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  padding-right: 4rpx;
}

.mall-card-guest-actions--two {
  .mall-card-guest-action {
    width: calc(50% - 6rpx);
  }
}

.mall-card-guest-action {
  min-width: 0;
  width: calc(33.3333% - 8rpx);
  height: 56rpx;
  border-radius: 999rpx;
  background: #e8f7f8;
  border: 1rpx solid #5bc8cf;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  box-sizing: border-box;
  padding: 0 8rpx;
}

.mall-card-guest-action--primary {
  background: #267aff;
  border-color: #267aff;
  box-shadow: 0 6rpx 16rpx rgba(38, 122, 255, 0.18);
}

.mall-card-guest-action-text {
  font-size: 20rpx;
  line-height: 1;
  color: #5bc8cf;
  white-space: nowrap;
}

.mall-card-guest-action-text--primary {
  color: #fff;
}

.mall-card-guest-share-icon {
  width: 22rpx;
  height: 22rpx;
  display: block;
}

.mall-bottombar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 20;
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(10px);
  padding: 18rpx 20rpx calc(18rpx + env(safe-area-inset-bottom));
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 16rpx;
  border-top: 1px solid #f0f0f0;
}

.mall-bottom-btn {
  height: 82rpx;
  border-radius: 18rpx;
  background: #f6f7f9;
  color: #111;
  font-size: 28rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}

.mall-bottom-btn.primary {
  background: #267aff;
  color: #fff;
  font-weight: 600;
}

.mall-bottombar--textsplit {
  grid-template-columns: 1fr 1fr 1fr 1fr;
  gap: 0;
  padding: 0;
  padding-bottom: env(safe-area-inset-bottom);
  border-top: 1rpx solid #ebebeb;
}

.mall-bottombar--textsplit .mall-bottombar__cell {
  height: 88rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28rpx;
  color: #111;
  background: #fff;
  border-right: 1rpx solid #ebebeb;
  box-sizing: border-box;
}

.mall-bottombar--textsplit .mall-bottombar__cell:last-child {
  border-right: none;
}

.tab-bar-row {
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx 0 18rpx 20rpx;
  position: sticky;
  top: 0;
  background: #fff;
  z-index: 10;

  .tab-bar {
    display: flex;
    align-items: center;
    font-size: 24rpx;
    white-space: nowrap;
    flex-wrap: nowrap;
    overflow-x: auto;

    .updownarrow {
      width: 16rpx;
      height: 16rpx;
      // margin-top: 5rpx;
      margin-left: 10rpx;
    }

    text {
      margin-right: 40rpx;
      color: #999;

      &.active {
        color: #267aff;
      }
    }
  }
}

// 图集网格样式
.album-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 4rpx;
  padding: 4rpx;
  background: #fff;
}

.album-item {
  position: relative;
  width: 100%;
  padding-bottom: 100%;
  height: 0;
  overflow: hidden;
  border-radius: 8rpx;
  background: #fff;
}

.album-image {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

/* 上次发布定位：相册网格发暗区分（需求：只发暗，无角标/蓝光；随标记消费当次生效） */
.album-item-dim {
  position: absolute;
  inset: 0;
  background: rgba(0, 0, 0, 0.45);
  z-index: 6;
  pointer-events: none;
  border-radius: 8rpx;
}

.album-count {
  position: absolute;
  bottom: 8rpx;
  left: 8rpx;
  background: rgba(0, 0, 0, 0.6);
  color: #fff;
  font-size: 20rpx;
  padding: 4rpx 8rpx;
  border-radius: 8rpx;
  line-height: 1;
  min-width: 24rpx;
  text-align: center;
}


.moments-guide-container {
  background: #fff;
  padding: 40rpx 36rpx;
  border-radius: 24rpx;
}

.moments-guide-title {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
  text-align: center;
  margin-bottom: 32rpx;
}

.moments-guide-status {
  margin-bottom: 30rpx;
}

.moments-guide-item {
  display: flex;
  align-items: center;
  padding: 16rpx 0;
}

.moments-guide-check {
  font-size: 36rpx;
  margin-right: 16rpx;
}

.moments-guide-text {
  font-size: 30rpx;
  color: #333;
}

/* 相册动态预览区（第二张图效果） */
.moments-guide-preview-wrap {
  margin-bottom: 24rpx;
}

.moments-guide-preview-inner {
  background: #f5f5f5;
  border-radius: 16rpx;
  padding: 24rpx;
  position: relative;
}

.moments-guide-preview-header {
  display: flex;
  align-items: center;
  margin-bottom: 12rpx;
}

.moments-guide-preview-icon {
  width: 40rpx;
  height: 40rpx;
  margin-right: 12rpx;
}

.moments-guide-preview-hint {
  font-size: 24rpx;
  color: #999;
}

.moments-guide-preview-tip {
  font-size: 22rpx;
  color: #999;
  margin-bottom: 16rpx;
}

.moments-guide-preview-images {
  display: flex;
  flex-wrap: wrap;
  gap: 8rpx;
  margin-bottom: 16rpx;
}

.moments-guide-preview-img {
  width: 120rpx;
  height: 120rpx;
  border-radius: 8rpx;
}

.moments-guide-preview-more {
  width: 120rpx;
  height: 120rpx;
  border-radius: 8rpx;
  background: rgba(0, 0, 0, 0.3);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26rpx;
}

.moments-guide-close-hint {
  background: rgba(0, 0, 0, 0.5);
  border-radius: 8rpx;
  padding: 12rpx 16rpx;
}

.moments-guide-close-text {
  font-size: 22rpx;
  color: #fff;
}

.moments-guide-actions {
  display: flex;
  gap: 24rpx;
  margin-top: 10rpx;
}

.moments-guide-btn {
  flex: 1;
  text-align: center;
  padding: 20rpx 0;
  border-radius: 12rpx;
  font-size: 28rpx;
}

.moments-guide-btn.secondary {
  background: #f5f5f5;
  color: #666;
}

.moments-guide-btn.primary {
  background: #07c160;
  color: #fff;
}

.product-video-thumb {
  width: 100%;
  height: 100%;
  position: relative;

  // box-sizing: border-box;
  /* 图标覆盖层：绝对定位居中 */
  .play-overlay {
    position: absolute;
    top: 0;
    left: 0;
    width: 100%;
    height: 100%;
    display: flex;
    justify-content: center;
    align-items: center;
    /* 半透明黑色背景，可选，如果不需要背景可以去掉 */
    /* background-color: rgba(0, 0, 0, 0.3); */
    z-index: 9;
  }

}

.play-badge {
  width: 68rpx;
  height: 68rpx;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.42);
  display: flex;
  align-items: center;
  justify-content: center;
}

.play-triangle {
  width: 0;
  height: 0;
  border-top: 12rpx solid transparent;
  border-bottom: 12rpx solid transparent;
  border-left: 20rpx solid #fff;
  margin-left: 6rpx;
}
.product-mall-shell--two {
  .mall-grid-wrap { background: #f5f5f5; padding: 8rpx 16rpx calc(110rpx + env(safe-area-inset-bottom)); }
  .mall-grid { margin: 0 -6rpx; }
  .mall-col { width: 50%; padding: 0 6rpx 14rpx; }
  .mall-card { border-radius: 12rpx; overflow: hidden; box-shadow: none; }
  .mall-card-media { padding-top: 100%; height: 0; }
  .mall-card-img { position: absolute; top: 0; left: 0; height: 100%; }
  .mall-card-share {
    top: 10rpx;
    right: 10rpx;
    width: 44rpx;
    height: 44rpx;
    border: 0;
    background: rgba(0, 0, 0, .28);
    box-shadow: none;
    border-radius: 8rpx;
  }
  .mall-card-share-icon { width: 24rpx; height: 24rpx; }
  .mall-card-count { left: auto; right: 10rpx; bottom: 10rpx; font-size: 18rpx; padding: 2rpx 8rpx; min-width: 0; border-radius: 6rpx; background: rgba(0, 0, 0, .45); }
}
.two-card-body { padding: 10rpx 12rpx 6rpx; min-height: 120rpx; box-sizing: border-box; display: flex; flex-direction: column; }
.two-card-title { color: #222; font-size: 24rpx; line-height: 34rpx; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.two-card-promotions { display: flex; flex-wrap: wrap; gap: 4rpx 14rpx; margin-top: 2rpx; }
.two-card-promotion { font-size: 18rpx; line-height: 26rpx; color: #f45b60; white-space: nowrap; }
.two-card-body .two-grid-footer { padding: 0; min-height: 54rpx; margin-top: auto; }
.two-card-body .two-grid-inquiry { color: #f45b60; font-size: 22rpx; }
.mall-card-actions { padding: 0 14rpx 14rpx; }
.mall-card-actions--two { padding: 0 10rpx 10rpx; }
.product-mall-shell--two .two-card-body { min-height: 120rpx; }
.product-mall-shell--two .two-grid-footer { min-height: 54rpx; }
.product-mall-shell--two .two-grid-price { line-height: 40rpx; font-size: 28rpx; font-weight: 600; color: #f45b60; }
.product-mall-shell--two {
  .mall-card-owner-actions { display: flex; flex-wrap: wrap; gap: 0; margin-top: 4rpx; border-top: 1rpx solid #f3f3f3; padding-top: 4rpx; }
  .mall-card-owner-action { width: 33.3333%; height: 42rpx; line-height: 42rpx; border: 0; border-radius: 0; background: transparent; color: #64748b; font-size: 20rpx; font-weight: 400; }
  .mall-card-guest-actions { gap: 0; margin-top: 4rpx; padding-right: 0; justify-content: flex-end; }
  .mall-card-guest-action { width: 33.3333%; height: 48rpx; border: 0; border-radius: 0; background: transparent; gap: 4rpx; }
  .mall-card-guest-action-text { font-size: 20rpx; color: #80939b; }
  .mall-card-guest-action--primary { background: transparent; }
  .mall-card-guest-action-text--primary { color: #f45b60; }
}
</style>
