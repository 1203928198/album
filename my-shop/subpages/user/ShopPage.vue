<template>
  <view class="shop-page" :class="{ 'shop-page--storefront': storefrontMode }" :style="skinStyleVars">
    <!-- 顶部导航栏 -->
    <view v-if="!storefrontMode" class="custom-navbar" :class="{ 'custom-navbar--share': fromShare }" :style="{
      minHeight: `${navbarNavbarHeight + statusBarHeight}px`,
      padding: `${navbarPaddingY}px ${navbarPaddingX}px ${navbarPaddingY}px 20rpx`,
      backgroundColor: navbarOp
    }">

      <view v-if="!shouldHideShareBackButton" class="navbar-left" style="margin-bottom: 10rpx;" @click="goBack">
        <!-- <u-icon name="zuojiantou" custom-prefix="custom-icon" size="45" color="#ffffff"></u-icon> -->
        <u-icon name="arrow-left" :color="isDecoratePreview ? '#1a1a1a' : backOp" size="35"></u-icon>
      </view>
      <view class="box search-bar" :style="{
        height: navbarContentHeight + 'px',
        backgroundColor: searchKBg
      }">
        <u-icon name="search" :color="searchIconColor" size="32"></u-icon>
        <!--   @confirm="handleSearch" -->
        <view class="search-input-wrapper" @click="handlesearchs">
          <input class="shop-search-display-input" type="text" placeholder="搜索"
            style="color: #fff; flex: 1; font-size: 22rpx"
            :placeholder-style="`color: ${isScrollOk ? '#9E9E9E' : '#fff'}; opacity: 0.8;`" v-model="keyword"
            disabled />
        </view>
        <!-- <image lazy-load
	        v-if="isVisitingOtherShop"
	        src="https://qaw.wwyxc.xyz/api/files/images/public/pzzt.png"
	        style="width: 88rpx; height: 26rpx"
	        @click="photoSearch"
	      ></image> -->
        <!-- 图五加固：原先热区是 34rpx(≈17px) 的裸 image，远低于 44px 触控下限，
             图标又紧挨着 disabled 的输入框，真机上极难点中，观感就是
             「搜图按钮点了没反应」。包一层 ≥72rpx 高的热区，视觉尺寸不变。 -->
        <view class="shop-camera-hit" @tap.stop="photoSearch">
          <image lazy-load v-if="!isScrollOk" class="shop-camera-icon"
            src="https://qaw.wwyxc.xyz/api/files/images/public/camera.png"></image>
          <image lazy-load v-else class="shop-camera-icon"
            src="https://qaw.wwyxc.xyz/api/files/images/public/xiangji.png"></image>
        </view>


        <!-- 搜索按钮 - 使用tap事件 -->
        <!-- <view @tap.stop="handleSearch" hover-class="search-btn-hover" class="search-btn" style="
	  							font-size: 24rpx;
	  							color: #fff;
	  							padding: 8rpx 20rpx;
	  							background-color: rgba(255, 255, 255, 0.3);
	  							border-radius: 30rpx;
	  							white-space: nowrap;
	  							min-width: 80rpx;
	  							text-align: center;
	  							line-height: 1.5;
	  						">
	  						搜索
	  					</view> -->
      </view>

      <view v-if="isVisitingOtherShop" class="my-avatar-entry" @click="toggleMyMenu">
        <view class="icon-btn my-avatar-btn" :style="{
          height: navbarContentHeight + 'px',
          borderRadius: navbarContentHeight + 'px',
          width: 'auto',
          paddingLeft: '6rpx !important',
          paddingRight: '16rpx !important',
        }">
          <image lazy-load v-if="currentUserProfileAvatar" class="my-avatar-image" :src="currentUserProfileAvatar" mode="aspectFill" :style="{
            width: navbarContentHeight - 8 + 'px',
            height: navbarContentHeight - 8 + 'px',
          }" />
          <view v-else class="my-avatar-image" :style="{
            width: navbarContentHeight - 8 + 'px',
            height: navbarContentHeight - 8 + 'px',
            background: 'rgba(255,255,255,0.2)'
          }"></view>
          <text style="
	            font-size: 24rpx;

	            margin-left: 8rpx;
	            font-weight: bold;
	          " :style="{

              color: isScrollOk ? '#9E9E9E' : '#fff'
            }">查订单</text>
          <view class="my-menu" v-if="showMyMenu" @tap.stop.prevent="noop">
            <view class="my-menu-profile">
              <image lazy-load v-if="currentUserProfileAvatar" class="my-menu-avatar" :src="currentUserProfileAvatar" mode="aspectFill" />
              <view v-else class="my-menu-avatar"></view>
              <view class="my-menu-nickname">{{
                currentUserProfile.nickname
              }}</view>
            </view>
            <view class="my-menu-divider"></view>
            <view class="my-menu-item" @tap.stop.prevent="goMyOrders">
              <view class="my-menu-item-text">我的订单</view>
              <u-icon name="arrow-right" color="#bbb" size="26"></u-icon>
            </view>
          </view>
        </view>
      </view>

      <view v-else class="icon-btn" style="
	        padding: 0rpx 16rpx;
	        border: 1rpx solid rgba(255, 255, 255, 1);
	        display: flex;
	        align-items: center;
	        justify-content: center;
	      " :style="{
          height: navbarContentHeight + 'px',
          borderRadius: navbarContentHeight + 'px',
        }" @click="decorateShop">
        <image lazy-load v-if="!isScrollOk" src="https://qaw.wwyxc.xyz/api/files/images/public/shop1.png"
          style="width: 32rpx; height: 32rpx"></image>

        <!-- 图五：这里原先是 @click="photoSearch"，而父层是 @click="decorateShop"，
             两者都会触发——点「店铺装修」会同时把搜图来源弹窗弹出来。
             装修图标只应走父层的 decorateShop（与上面 !isScrollOk 分支保持一致）。 -->
        <image lazy-load v-else src="https://qaw.wwyxc.xyz/api/files/images/public/wangpuzhuangxiu.png"
          style="width: 34rpx;height: 34rpx;"></image>
      </view>

      <!-- 分享店铺按钮 -->
      <ShopShareButton wrapperClass="icon-btn"
        :wrapperStyle="`padding: 0rpx 16rpx;  border: 1rpx solid rgba(255,255,255,1); display: flex; align-items: center; justify-content: center; height: ${navbarContentHeight}px; border-radius: ${navbarContentHeight}px;`"
        :icon="!isScrollOk ? 'https://qaw.wwyxc.xyz/api/files/images/public/share1.png' : 'https://qaw.wwyxc.xyz/api/files/images/public/fenxiang.png'"
        iconStyle="width: 32rpx; height: 32rpx" @click="shareShop" />

      <!-- <view class="">
	      <uni-icons type="more-filled" color="#fff" size="20"></uni-icons>
	    </view> -->

      <view v-if="hasCapsule" class="capsule-placeholder" :style="{
        width: capsuleWidth + 'px',
        height: capsuleHeight + 'px',
      }"></view>
    </view>

    <!-- 需求9（口径纠正）：搜图没结果/失败时**不跳结果页**，就在店铺页给提示。
         本页搜索条在自定义 navbar 内（不动 navbar 结构），所以提示条固定贴在 navbar 下方；
         点「关闭」或重新选图即清除，10s 后也会自动消失。配色沿用 .image-search-notice 的既有视觉。 -->
    <view v-if="imageSearchTip" class="image-search-tip image-search-tip--floating"
      :style="{ top: (navbarContentHeight + 10) + 'px' }">
      <text class="image-search-tip__text">{{ imageSearchTip }}</text>
      <text class="image-search-tip__close" @click="clearImageSearchTip">关闭</text>
    </view>
    <!-- 顶部背景图及用户信息：无自定义背景时展示渐变，有则展示图片并淡入减少闪烁 -->
    <scroll-view class="scroll-view-container" :scroll-y="!categorySheetOpen" :scroll-top="scrollTargetTop" :style="{ height: storefrontMode ? 'calc(100vh - 50px - env(safe-area-inset-bottom))' : scrollHeight + 'px' }" :show-scrollbar="false" :lower-threshold="300"
      @scrolltolower="onScrollToLower" @scroll="onScroll" :scroll-with-animation="scrollAnimEnabled"
      :refresher-enabled="_refresherEnabled"
      <!-- #ifdef APP-PLUS -->
      :refresher-default-style="_appRefreshStyle"
      <!-- #endif -->
      :refresher-triggered="refreshTriggered"
      @refresherrefresh="onScrollViewRefresh">

      <view :class="{ 'storefront-scroll-content': storefrontMode }">
    <!-- #ifdef APP-PLUS -->
    <view v-if="refreshTriggered" class="app-refresh-indicator">
      <view class="app-refresh-dot"></view>
      <view class="app-refresh-dot"></view>
      <view class="app-refresh-dot"></view>
    </view>
    <!-- #endif -->

      <StorefrontHeader v-if="storefrontMode" :loading="storefrontHeaderPending" :title="headerOwnerNickname" :avatar="headerOwnerAvatar" :status-bar-height="statusBarHeight" :metrics="storefrontMetrics" :user-info="decorateViewUserInfo" @action="onStorefrontAction" />
      <ShopDecorateView
        v-if="!storefrontMode && decorateConfigReady"
        ref="shopDecorateView"
        @ready="onShopDecorateReady"
        @video-play="onDecorateVideoPlay"
        @quick-share="onDecorateQuickShare"
        @buy="onDecorateBuy"
        :userId="userId"
        :padding-top="statusBarHeight + 10"
        :fullscreen-header-height="fullscreenHeaderHeight"
        :sign-board="decorateSignBoard"
        :module-list="decorateModuleList"
        :is-mine="isOwner"
        :decorate-preview-mode="isDecoratePreview"
        :user-info="decorateViewUserInfo"
        :guest-login-guard="ensureLoginForGuest"
      >
        <template v-slot:header-actions>
          <view class="header-actions" v-if="!isOwner">
            <view class="more-menu-btn" @click="openShopActionMenu">
              <u-icon name="more-dot-fill" size="36" :color="headerActionIconColor"></u-icon>
            </view>
            <button class="appointment-btn" :style="markContent ? (isSubscribedNewProduct ? 'background-color: #267aff; color: #fff;' : 'background-color: #0cbff0; color: #fff;') : 'background-color: #0cbff0; color: #fff;'" @click="markContent ? handleFakeAppointment() : markAppointment()">
              {{ markContent ? (isSubscribedNewProduct ? '已预约' : '预约') : '关注' }}
            </button>
          </view>
        </template>
      </ShopDecorateView>

      <view v-if="shopContentVisible || storefrontMode" class="shop-content" :class="{ 'shop-content--two': effectiveCurrentStyle === 'two-grid' }">
        <view v-if="storefrontMode" class="storefront-card-top">
          <view class="storefront-search" @tap="handlesearchs"><u-icon name="search" color="#8d97a8" size="32" /><text>{{ keyword || '搜索' }}</text><view class="storefront-camera" @tap.stop="photoSearch"><u-icon name="camera" color="#657185" size="36" /></view></view>
        </view>
        <view v-if="marketingPriceError" style="color:#b94848;font-size:24rpx;padding:15rpx" @click="loadMarketingPrices">{{marketingPriceError}} · 点击重试</view>
        <view v-if="marketingError" style="color:#b94848;font-size:24rpx;padding:15rpx" @click="$refs.shopMarketing.load()">店铺优惠加载失败，点击重试</view>
        <scroll-view v-if="marketingActivities.length" scroll-x style="white-space:nowrap;padding:18rpx 0" @tap="openMarketingOffers"><text v-for="activity in marketingActivities" :key="activity.id" style="display:inline-block;margin-right:12rpx;padding:5rpx 12rpx;background:#fff0ee;color:#f34c50;border-radius:7rpx;font-size:24rpx">{{activity.title}}</text><text style="font-size:24rpx;color:#f34c50">查看优惠 ›</text></scroll-view>
      <!-- 商品分类Tab - 放置四个按钮 -->
        <view class="shop-tabs">
          <view class="tab-scroll">
            <text :class="{
              active: activeTab === 'product' && currentTabIndex === 0,
            }" @click="handleTopTabChange(0)">全部</text>
            <text :class="{
              active: activeTab === 'product' && currentTabIndex === 1,
            }" @click="handleTopTabChange(1)">上新</text>
            <text :class="{
              active: activeTab === 'product' && currentTabIndex === 2,
            }" @click="handleTopTabChange(2)">视频</text>
            <text :class="{
              active: activeTab === 'product' && currentTabIndex === 3,
            }" @click="handleTopTabChange(3)">图集</text>
          </view>
          <view class="tab-actions">
            <!-- 店主视角：按发布时间 / 按更新时间排序入口（弹窗见页面底部「商品排序」） -->
            <view v-if="isOwner" class="sort-selector tab-action-item" @tap.stop="openSortPicker">
              <image lazy-load class="tab-action-sort-icon" src="/subpages/user/static/icons/sort-gray.png" mode="aspectFit"></image>
              <text class="tab-action-label">排序</text>
            </view>
            <!-- 按甲方最新要求恢复显示：店铺页重新提供「展示方式 / 切换展示风格」入口
                 （此前曾按要求隐藏，现恢复；弹窗实现与保存逻辑一直原样保留）。 -->
            <view class="style-selector tab-action-item" @tap.stop="showStylePopup">
              <image lazy-load src="https://qaw.wwyxc.xyz/api/files/images/public/view.png" style="width: 32rpx; height: 32rpx">
              </image>
              <text class="tab-action-label">展示方式</text>
            </view>
            <view class="filter-icon tab-action-item" :class="{ 'filter-icon--active': hasActiveProductFilter }" @click="handleSearch">
              <image lazy-load class="tab-action-filter-icon" :src="productFilterIconSrc" mode="aspectFit"></image>
              <text class="tab-action-label">筛选</text>
            </view>
          </view>
        </view>
        <view v-if="activeTab == 'product' && hasActiveProductFilter" class="active-filter-chips">
          <view v-if="activeDateFilterLabel" class="active-filter-chip" @tap.stop="clearDateFilter">
            <text>{{ activeDateFilterLabel }}</text>
            <text class="active-filter-chip-close">×</text>
          </view>
          <view v-if="activeSourceFilterLabel" class="active-filter-chip" @tap.stop="clearSourceFilter">
            <text>{{ activeSourceFilterLabel }}</text>
            <text class="active-filter-chip-close">×</text>
          </view>
          <view v-if="activeCategoryFilterLabel" class="active-filter-chip" @tap.stop="clearCategoryFilter">
            <text>{{ activeCategoryFilterLabel }}</text>
            <text class="active-filter-chip-close">×</text>
          </view>
        </view>
        <!-- 宝贝 -->
        <!-- <view v-if="activeTab == 'product'" class="categories">
					<Product style="width: 100%" :userId="userId" :dynamicList="dynamicList" />
				</view> -->
        <!-- 需求11.1 档口批发风格（风格2）：独立子组件，商品数据/加购/详情均复用父级通道 -->
        <StallShopView
          v-if="activeTab == 'product' && effectiveCurrentStyle === 'stall' && shopStyleReady"
          :products="dynamicList" :marketing-activities="marketingActivities" :marketing-prices="marketingPrices" @marketing-select="openMarketingOffers"
          :total-count="total"
          :loading="isLoading"
          :has-more="hasMore"
          :initialized="dataInitialized"
          :categories="categoryList"
          :is-owner="isOwner"
          :shop-link="getEffectiveShareShopLink()"
          @search="onStallSearch"
          @sort="onStallSort"
          @category="onStallCategory"
          @brand="onStallBrand"
          @open-spec="onStallOpenSpec"
          @detail="onStallDetail" />
        <view v-else-if="activeTab == 'product'" class="categories">
          <Product v-if="shopStyleReady && !marketingInitialPending" ref="productRef" :key="mallLayoutRenderKey"
            style="width: 100%" :userId="userId" :dynamicList="dynamicList" :pinnedProducts="pinnedProducts" :currentStyle="effectiveCurrentStyle" :active-list-tab="currentTabIndex" :marketing-activities="marketingActivities" :marketing-prices="marketingPrices" @marketing-select="openMarketingOffers"
            :pinned-has-more="pinnedHasMore" @pinned-scroll-end="loadMorePinnedProducts"
            :list-sort-type="currentSortType"
            :is-loading="isLoading" :has-more="hasMore" :data-initialized="dataInitialized" :mall-layout="taobaoMallLayout"
            :banner-urls="storefrontMode ? [] : shopBannerUrlsForMall" :mall-hide-layout-toggle="false" :isMine="isOwner"
            :shop-avatar="headerOwnerAvatar" :shop-name="headerOwnerNickname"
            :shop-vip="userInfo && userInfo.isVip" :shop-vip-icon="(userInfo && userInfo.vipIconUrl) || ''"
            :mall-brand-announcement="storefrontMode ? '' : shopAnnouncementForBrandMall" :mall-announcement-color="skinColors ? (skinColors.primary || '') : (shopTheme.color || '')"
            :mall-announcement-type-class="brandMallAnnouncementTypeClass" :mall-nav-items="storefrontMode ? [] : brandMallNavItems"
            :mall-nav-cols="brandMallNavCols" :mall-nav-module-title="storefrontMode ? '' : brandMallNavModuleTitle"
            :mall-carousel-config="storefrontMode ? null : brandMallCarouselConfig" :mall-home-module-order="storefrontMode ? [] : mallHomeModuleOrder"
            :decorate-preview-mode="isDecoratePreview" @open-style-popup="showStylePopup"
            :guest-login-guard="ensureLoginForGuest"
            @category-click="handleMallCategoryClick" @chat-click="handleMallChatClick"
            @batch-forward-click="handleBatch" @batch-share-click="gotoBatchShare" @cart-click="handleMallCartClick"
            @open-spec="handleOpenSpec" @owner-product-action="handleOwnerProductAction"
            @open-timeline-locator="handleShopTimelineOpen"
            @open-share-panel="handleOpenSharePanel" />

          <!-- 加载状态提示 -->
          <view v-if="showShopStyleLoading" class="loading-container">
            <u-loading mode="circle" size="36" color="#3475f5"></u-loading>
            <text class="loading-text">加载中...</text>
          </view>
          <!-- 加载态收敛：已有内容时不再用"加载中"顶替列表（补拉/后台刷新均静默），
               只有"还没有内容"或"用户主动翻页"时才展示，避免每次进店都看到 1~2s 的"加载中" -->
          <view v-else-if="marketingInitialPending || showProductListLoading" class="loading-container">
            <u-loading mode="circle" size="36" color="#3475f5"></u-loading>
            <text class="loading-text">加载中...</text>
          </view>

          <!-- #ifdef MP-WEIXIN -->
          <view v-if="effectiveCurrentStyle === 'shoujihao' && dataInitialized && dynamicList.length > 0 && productListLoadingMode === 'loadMore' && isLoading && hasMore"
            class="no-more-container">
            <u-loading mode="circle" size="32" color="#3475f5"></u-loading>
            <text class="no-more-text" style="margin-left: 12rpx;">加载中...</text>
          </view>
          <view v-else-if="!marketingInitialPending && effectiveCurrentStyle === 'shoujihao' && dataInitialized && !isLoading && !hasMore && dynamicList.length > 0"
            class="no-more-container">
            <text class="no-more-text">没有更多商品了</text>
          </view>
          <!-- #endif -->

          <!-- 空商品提示：父级兜底，避免子组件布局分支未渲染空态 -->
          <view v-else-if="showShopEmptyState" class="shop-empty-container">
            <u-icon name="file-text" size="72" color="#d6d6d6"></u-icon>
            <text class="shop-empty-text">暂无数据</text>
          </view>

          <!-- 没有更多数据提示 -->
          <view v-if="!marketingInitialPending && dataInitialized && !isLoading && !hasMore && dynamicList.length > 0 && effectiveCurrentStyle !== 'shoujihao'" class="no-more-container">
            <text class="no-more-text">没有更多商品了</text>
          </view>
        </view>

        <Category v-if="activeTab == 'category'" :categoryList="categoryList" :userId="userId"
          :loading="categoryLoading">
        </Category>

      </view>
      </view>

    </scroll-view>

    <!-- 开屏海报：在页面根节点（scroll-view 之外）渲染，避免 scroll-view 层叠上下文限制，确保盖住底部固定操作栏 -->
    <view
      v-if="showSplashPoster && splashPosters && splashPosters.length"
      class="splash-poster-mask"
      :class="'splash-poster-mask--' + splashStyle"
      @touchmove.stop.prevent
    >
      <!-- 全屏：海报铺满整屏，底部居中「进入」按钮，点击图片关闭 -->
      <block v-if="splashStyle === 'fullscreen'">
        <swiper
          v-if="splashPosters.length > 1"
          class="splash-swiper splash-swiper--fullscreen"
          :current="splashIndex"
          circular
          @change="onSplashChange"
        >
          <swiper-item v-for="(sp, i) in splashPosters" :key="i" @click="onSplashPosterTap(sp)">
            <image class="splash-image splash-image--fullscreen" :src="sp.image" mode="aspectFill" />
          </swiper-item>
        </swiper>
        <image
          v-else
          class="splash-image splash-image--fullscreen"
          :src="splashPosters[0].image"
          mode="aspectFill"
          @click="onSplashPosterTap(splashPosters[0])"
        />
        <view
          v-if="splashButtonText"
          class="splash-action-btn splash-action-btn--fullscreen"
          @click.stop="closeSplashPoster"
        >{{ splashButtonText }}</view>
      </block>
      <!-- 中间：深色遮罩 + 白色卡片包裹海报，底部悬浮按钮，卡片下方圆形关闭 -->
      <block v-else>
        <view class="splash-card">
          <swiper
            v-if="splashPosters.length > 1"
            class="splash-swiper splash-swiper--center"
            :current="splashIndex"
            circular
            @change="onSplashChange"
          >
            <swiper-item v-for="(sp, i) in splashPosters" :key="i" @click="onSplashPosterTap(sp)">
              <image class="splash-image splash-image--center" :src="sp.image" mode="aspectFill" />
            </swiper-item>
          </swiper>
          <image
            v-else
            class="splash-image splash-image--center"
            :src="splashPosters[0].image"
            mode="aspectFill"
            @click="onSplashPosterTap(splashPosters[0])"
          />
          <view
            v-if="splashButtonText"
            class="splash-action-btn splash-action-btn--center"
            @click.stop="closeSplashPoster"
          >{{ splashButtonText }}</view>
        </view>
        <view class="splash-close splash-close--center" @click.stop="closeSplashPoster">
          <u-icon name="close" color="#fff" size="34"></u-icon>
        </view>
      </block>
    </view>

    <ShopMarketing ref="shopMarketing" :shop-user-id="userId" :show-strip="false" @loaded="marketingActivities=$event" @load-state="marketingMetadataReady=$event" @load-error="marketingError=$event" />

    <ProductTimelineLocator ref="productTimelineLocator"
      :shop-avatar="headerOwnerAvatar" :shop-name="headerOwnerNickname"
      :new-count="shareStats.newCount" :hot-count="shareStats.hotCount"
      @product-tap="handleShopTimelineProductTap"
      @owner-action="handleShopTimelineOwnerAction"
      @visitor-action="handleShopTimelineVisitorAction" />

    <!-- 展示方式选择弹窗 -->
    <!-- 按甲方最新要求恢复显示：此弹窗（瀑布流/商城/朋友圈/列表式 + 档口批发）重新可用，
         入口见上方 tab-actions 的「展示方式」。 -->
    <!-- 注意：必须放在 scroll-view 外，scroll-view 内的 fixed 弹窗会被合成层裁切/定位错乱 -->
    <uni-popup ref="stylePopup" border-radius="40rpx" type="bottom" :style="{ zIndex: storefrontMode ? 1200 : 300 }"
      @change="onStylePopupChange">
      <view class="style-popup" :class="{ 'large-screen': largeScreen }">
        <view class="popup-handle"></view>
        <view class="popup-header">
          <view class="popup-title-group">
            <text class="title">切换展示风格</text>
            <text class="desc">{{ isOwner ? '店主切换后将同步给所有访客' : '当前切换仅对你本次访问生效' }}</text>
          </view>
          <view class="close-btn" @click="closeStylePopup">
            <uni-icons type="close" size="18" color="#999" />
          </view>
        </view>
        <view class="style-grid">
          <view v-for="(style, index) in displayStyles" :key="index" class="style-card"
            :class="{ active: effectiveCurrentStyle === style.value }" @click="selectStyle(style.value)">
            <view class="card-preview" :class="'card-preview--' + style.value">
              <view class="preview-topbar"></view>
              <view v-if="style.value === 'three-grid-a' || style.value === 'three-grid-b' || style.value === 'two-grid' || style.value === 'two-fold'" class="preview-three-grid" :class="{ 'preview-three-grid--b': style.value === 'three-grid-b' || style.value === 'two-fold', 'preview-three-grid--two': style.value === 'two-grid' || style.value === 'two-fold', 'preview-three-grid--fold': style.value === 'two-fold' }">
                <view v-for="n in (style.value === 'two-grid' || style.value === 'two-fold' ? 4 : 6)" :key="n" class="preview-three-card">
                  <view class="preview-three-image"></view>
                  <view class="preview-three-title"></view>
                </view>
              </view>
              <!-- 瀑布流预览：2 个紫色方块垂直堆叠 -->
              <view class="preview-waterfall" v-else-if="style.value === 'waterfall'">
                <view class="waterfall-item"></view>
                <view class="waterfall-item"></view>
              </view>
              <!-- 商城预览：2 列商品卡片 -->
              <view class="preview-mall" v-else-if="style.value === 'shoujihao'">
                <view class="mall-card">
                  <view class="card-img"></view>
                  <view class="card-title"></view>
                  <view class="card-price"></view>
                </view>
                <view class="mall-card">
                  <view class="card-img"></view>
                  <view class="card-title"></view>
                  <view class="card-price"></view>
                </view>
              </view>
              <!-- 朋友圈预览：头像 + 文案 + 九宫格缩略图 -->
              <view class="preview-moments" v-else-if="style.value === 'moments'">
                <view class="moments-feed-item">
                  <view class="moments-avatar"></view>
                  <view class="moments-content">
                    <view class="moments-name"></view>
                    <view class="moments-text moments-text--long"></view>
                    <view class="moments-text"></view>
                    <view class="moments-photo-row">
                      <view class="moments-photo"></view>
                      <view class="moments-photo"></view>
                      <view class="moments-photo"></view>
                    </view>
                    <view class="moments-footer-line">
                      <view class="moments-time"></view>
                      <view class="moments-more-dot"></view>
                    </view>
                  </view>
                </view>
              </view>
              <!-- 列表式预览：日期列 + 图片 + 文案/价格/按钮 -->
              <view class="preview-list" v-else-if="style.value === 'list'">
                <view class="list-date">
                  <view class="list-day"></view>
                  <view class="list-month"></view>
                </view>
                <view class="list-thumb"></view>
                <view class="list-info">
                  <view class="list-title"></view>
                  <view class="list-title list-title--short"></view>
                  <view class="list-price"></view>
                  <view class="list-actions">
                    <view class="list-link"></view>
                    <view class="list-btn"></view>
                  </view>
                </view>
              </view>
              <!-- 档口批发预览：缩略图 + 货号/尺码/价格行 + 加购按钮 -->
              <view class="preview-stall" v-else-if="style.value === 'stall'">
                <view class="stall-p-row" v-for="(pRow, pi) in [0, 1]" :key="pi">
                  <view class="stall-p-thumb"></view>
                  <view class="stall-p-info">
                    <view class="stall-p-title"></view>
                    <view class="stall-p-code"></view>
                    <view class="stall-p-specs">
                      <view class="stall-p-chip"></view>
                      <view class="stall-p-chip"></view>
                      <view class="stall-p-chip"></view>
                    </view>
                    <view class="stall-p-bottom">
                      <view class="stall-p-price"></view>
                      <view class="stall-p-btn"></view>
                    </view>
                  </view>
                </view>
              </view>
              <!-- 商城三列预览：3 列 x2 行 蓝色方块 -->
              <!-- <view
              class="preview-scatter"
              v-else-if="style.value === 'three-column'"
            >
              <view class="scatter-grid">
                <view class="scatter-item"></view>
                <view class="scatter-item"></view>
                <view class="scatter-item"></view>
                <view class="scatter-item"></view>
                <view class="scatter-item"></view>
                <view class="scatter-item"></view>
              </view>
            </view> -->
            </view>
            <view class="style-name-wrapper">
              <text class="style-name">{{ style.name }}</text>
              <text class="style-tip">{{ style.tip || '可按店铺场景自由切换' }}</text>
            </view>
            <view class="check-icon" v-if="effectiveCurrentStyle === style.value">
              <uni-icons type="checkmarkempty" size="14" color="#fff" />
            </view>
          </view>
        </view>
      </view>
    </uni-popup>

    <!-- 分类 Bottom Sheet：必须在 scroll-view 外（iOS 上 scroll-view 内的 fixed 弹窗会被合成层裁切） -->
    <uni-popup ref="categoryPopup" type="bottom" :style="{ zIndex: storefrontMode ? 1200 : 310 }" @change="onCategoryPopupChange">
      <view class="category-sheet" :class="{ 'category-sheet--expanded': categorySheetExpanded }"
        :style="categorySheetStyle">
        <view class="category-sheet-header">
          <text class="category-sheet-title">商品分类</text>
          <view class="category-sheet-header-actions">
            <view v-if="isOwner" class="category-sheet-action category-sheet-action--primary" @tap.stop="goToCategoryManage">
              <text class="category-sheet-action-plus">+</text>
              <text>新建标签</text>
            </view>
            <view class="category-sheet-action" :class="{ 'category-sheet-action--active': categorySheetExpanded }"
              @tap.stop="toggleCategorySheetStyle">
              <image lazy-load class="category-sheet-action-icon" src="https://qaw.wwyxc.xyz/api/files/images/public/view.png"
                mode="aspectFit"></image>
              <text>{{ categorySheetExpanded ? '风格2' : '风格1' }}</text>
            </view>
            <view class="category-sheet-action" @tap.stop="closeCategorySheet">关闭</view>
          </view>
        </view>
        <view class="category-sheet-body">
          <view v-if="categorySheetLoading && !categoryList.length" class="category-sheet-loading">
            <u-loading mode="circle" size="32" color="#3475f5"></u-loading>
            <text>分类加载中…</text>
          </view>
          <Category v-else :categoryList="categoryList" :userId="userId"
            :loading="categoryLoading"></Category>
        </view>
      </view>
    </uni-popup>

    <!-- 商城风格：底部固定操作栏（必须在 scroll-view 外）。
         层级已降到 90（低于 uni-popup 的 99），底部弹层会自然盖住本栏，无需额外状态联动。 -->
    <view class="mall-fixed-bottombar" v-if="
      activeTab == 'product' &&
      (effectiveCurrentStyle === 'shoujihao' || effectiveCurrentStyle === 'two-grid') &&
      !categorySheetOpen &&
      !stylePopupOpen &&
      !showSplashPoster &&
      !shouldHideButtons
    ">
      <view class="mall-fixed-row">
        <view class="mall-fixed-left">
          <view class="mall-fixed-primary category-outline" @click="handleMallCategoryClick">分类</view>
          <template v-if="isOwner">
            <view class="mall-fixed-batch" @click="handleBatch">批量编辑</view>
            <view class="mall-fixed-batch" @click="gotoBatchShare">批量分享</view>
          </template>
          <template v-else>
            <view class="mall-fixed-batch" @click="gotoBatchTransfer">批量转存</view>
            <view v-if="featureEntryEnabled('autoTransfer')" class="mall-fixed-batch" @click="gotoAutoTransfer">自动转存</view>
          </template>
        </view>
        <view class="mall-fixed-right">
          <!-- #ifdef APP-PLUS -->
		  <!-- App 店主：隐藏购物车，替换为开单入口（需求#35，仅 App） -->
		  <view class="mall-fixed-icon" v-if="!isOwner" @tap.stop="viewCart">
            <image lazy-load class="float-cart-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/cart-white.png" mode="aspectFit" style="width: 36rpx; height: 36rpx" />
          </view>
          <view class="mall-fixed-icon" v-if="!isOwner" @click="contactShopOwner">
            <image lazy-load class="float-cart-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/message.png" mode="aspectFit" style="width: 36rpx; height: 36rpx" />
          </view>
          <view class="mall-fixed-icon light bill-entry-fixed" v-if="isOwner" @click="goMerchantBill">
            <text class="bill-entry-text">开单</text>
          </view>
          <!-- #endif -->
          <!-- #ifndef APP-PLUS -->
		  <view class="mall-fixed-icon" @tap.stop="viewCart">
            <image lazy-load class="float-cart-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/cart-white.png" mode="aspectFit" style="width: 36rpx; height: 36rpx" />
          </view>
          <!-- 【2026-10-23｜需求三-9「聊天按钮展示异常」】商城风格底栏的聊天（联系店主）入口，
               与下方浮动按钮同一条降级口径：仍调 contactShopOwner，H5 无 token 访客的
               跳过状态查询 / 不弹空壳弹窗由 contactMixin + isWebVisitorNoToken 统一处理。 -->
          <view class="mall-fixed-icon" v-if="!isOwner" @click="contactShopOwner">
            <image lazy-load class="float-cart-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/message.png" mode="aspectFit" style="width: 36rpx; height: 36rpx" />
          </view>
          <view class="mall-fixed-icon light bill-entry-fixed" v-if="isOwner" @click="goMerchantBill">
            <text class="bill-entry-text">开单</text>
          </view>
          <!-- #endif -->
          <view class="mall-fixed-icon light" v-if="isOwner" @click="publishGoods">
            <u-icon name="plus" size="45"></u-icon>
          </view>
        </view>
      </view>
    </view>

    <!-- 底部操作按钮 -->
    <view class="float-buttons" v-if="
      activeTab == 'product' &&
      effectiveCurrentStyle !== 'shoujihao' &&
      effectiveCurrentStyle !== 'two-grid' &&
      !categorySheetOpen &&
      !stylePopupOpen &&
      !showSplashPoster &&
      !shouldHideButtons
    ">
      <view class="row">
        <view class="left"></view>
        <view class="right">
          <view class="button totop-btn" v-if="showBackTopIcon" @click="handleBackTop" style="background-color: #fff">
            <image lazy-load class="float-action-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/backtop.png" mode="aspectFit" style="width: 36rpx; height: 36rpx" />
          </view>
        </view>
      </view>
      <view class="row">
        <view class="left">
          <view class="float-primary-btn category-outline" @click="handleMallCategoryClick">分类</view>
          <template v-if="isOwner">
            <view class="float-primary-btn" @click="handleBatch">批量编辑</view>
            <view class="float-primary-btn" @click="gotoBatchShare">批量分享</view>
          </template>
          <template v-else>
            <view class="float-primary-btn" @click="gotoBatchTransfer">批量转存</view>
            <view v-if="featureEntryEnabled('autoTransfer')" class="float-primary-btn" @click="gotoAutoTransfer">自动转存</view>
          </template>
        </view>
        <view class="right">
          <!-- #ifdef APP-PLUS -->
          <!-- App 店主隐藏购物车，仅开单；访客保留购物车 -->
		  <view class="button cart-btn" v-if="!isOwner" style="background-color: #3475f5" @tap.stop="viewCart">
            <image lazy-load class="float-action-icon-img float-cart-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/cart-white.png" mode="aspectFit" style="width: 36rpx; height: 36rpx" />
          </view>
          <view class="button cart-btn" style="background-color: #3475f5" @click="contactShopOwner" v-if="!isOwner">
            <image lazy-load class="float-action-icon-img float-cart-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/message.png" mode="aspectFit" style="width: 36rpx; height: 36rpx" />
          </view>
          <view class="button cart-btn bill-entry-btn" style="background-color: #3475f5" @click="goMerchantBill" v-if="isOwner">
            <text class="bill-entry-text">开单</text>
          </view>
          <!-- #endif -->
          <!-- #ifndef APP-PLUS -->
		  <view class="button cart-btn" style="background-color: #3475f5" @tap.stop="viewCart">
            <image lazy-load class="float-action-icon-img float-cart-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/cart-white.png" mode="aspectFit" style="width: 36rpx; height: 36rpx" />
          </view>
          <!-- 【2026-10-23｜需求三-9「聊天按钮展示异常」】访客聊天（联系店主）入口。
               原逻辑：@click="contactShopOwner" → openContactOptions 先 await /user/profile 查聊天开关。
               H5 外链店铺访客没有 token 时该请求发不出去、await 挂起，点按钮像"没反应"，且后续会弹出空壳联系弹窗。
               改法：行为不变，仍走 contactShopOwner；降级逻辑收在 contactMixin +
               本页覆写的 isWebVisitorNoToken（H5 无 token 时跳过状态查询、不再弹空弹窗）。
               小程序/APP/已登录用户不受影响。 -->
          <view class="button cart-btn" style="background-color: #3475f5" @click="contactShopOwner" v-if="!isOwner">
            <image lazy-load class="float-action-icon-img float-cart-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/message.png" mode="aspectFit" style="width: 36rpx; height: 36rpx" />
          </view>
          <view class="button cart-btn bill-entry-btn" style="background-color: #3475f5" @click="goMerchantBill" v-if="isOwner">
            <text class="bill-entry-text">开单</text>
          </view>
          <!-- #endif -->
          <view class="button cart-btn" style="background-color: #fff" @click="publishGoods" v-if="isOwner">
            <u-icon name="plus" size="45"></u-icon>
          </view>
        </view>
      </view>
    </view>
    <view class="float-buttons" v-if="!storefrontMode && activeTab == 'category' && !shouldHideButtons">
      <view class="row">
        <view class="left"> </view>
        <view class="right">
          <view class="button cart-btn" style="background-color: #fff" v-if="isOwner"
            @click="toCategoryPage">
            <image lazy-load src="https://qaw.wwyxc.xyz/api/files/images/public/category.png" style="width: 40rpx; height: 40rpx">
            </image>
          </view>
        </view>
      </view>
    </view>

    <u-action-sheet @click="clickActionSheet" safe-area-inset-bottom :list="visibleBatchDownloadOptions"
      v-model="showbatchDownloadAction"></u-action-sheet>
    <u-action-sheet @click="clickBatchManageAction" safe-area-inset-bottom :list="batchManageActionOptions"
      v-model="showbatchManageAction"></u-action-sheet>
    <u-action-sheet @click="clickContactActionSheet" safe-area-inset-bottom :list="contactActionOptions"
      v-model="showContactAction"></u-action-sheet>
    <u-action-sheet @click="clickShopActionMenu" safe-area-inset-bottom :list="shopActionMenuOptions"
      v-model="showShopActionMenu"></u-action-sheet>

    <u-popup v-model="showContactInfo" mode="bottom" border-radius="32">
      <view class="contact-sheet">
        <view class="contact-qrcode" v-if="contactQrCodeUrl">
          <!-- show-menu-by-longpress 用于长按识别二维码 -->
          <image lazy-load class="contact-qrcode-img" :src="contactQrCodeUrl" mode="aspectFit" show-menu-by-longpress></image>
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
        <view class="contact-row" v-if="
          !contactProfileLoading &&
          !contactQrCodeUrl &&
          !(
            contactProfile &&
            (contactProfile.wxNumber ||
              contactProfile.phone ||
              contactProfile.qqNumber)
          )
        ">
          <view class="contact-loading">暂无可展示的联系信息</view>
        </view>
        <view class="contact-cancel" @tap="showContactInfo = false">取消</view>
        <view class="safe-area-inset-bottom"></view>
      </view>
    </u-popup>

    <!-- 2026-10 改版：筛选弹窗里的「标签」选择改用店铺分类树（categoryList，页面进店时已加载），
         这样弹窗能按一级分类分组展示二级标签，且筛选用的 id 就是店内商品实际打的标签 id。
         2026-10-29：再补 shopUserId/shopLink —— 弹窗里的「来源」候选也要按"被浏览店铺"取数
         （原来只能取登录用户自己的供货商，访客在其他店铺筛选时必然筛空）。
         有 shopLink 走公开接口 /public/shop/{shopLink}/suppliers（匿名可读），
         否则走 /customer/tag/suppliers?userId=（需登录）。
         同批补 category-fallback=false：分类树为空就是"这家店没有标签"，
         不允许弹窗再兜底去拉登录用户自己的分类（否则会出现"店铺 0 标签却列几百个"）。 -->
    <SearchProductDialog ref="searchProductDialog" :category-tree="categoryList" :category-fallback="false"
      :shop-user-id="userId" :shop-link="getEffectiveShareShopLink()"></SearchProductDialog>

    <ShareModal ref="shareModal" :userInfo="userInfo" :stats="shareStats" :products="shareProductImages"
      :shopLink="getEffectiveShareShopLink()" :fromShare="fromShare" />

    <!-- 相册密码验证弹窗 -->
    <u-modal v-model="showAlbumPasswordModal" title="该相册需要密码访问" show-cancel-button confirm-text="确认" cancel-text="返回"
      @confirm="verifyAlbumPassword" @cancel="goBackFromLocked">
      <view class="modal-content">
        <u-input type="number" placeholder="请输入访问密码" v-model="albumInputPassword" border="bottom" maxlength="6" />
      </view>
    </u-modal>

    <!-- 相册锁定遮罩 -->
    <view v-if="albumLocked && isVisitingOtherShop" class="album-locked-overlay">
      <view class="locked-content">
        <u-icon name="lock" size="80" color="#999"></u-icon>
        <text class="locked-text">该相册已加密</text>
        <u-button type="primary" size="medium" @click="showAlbumPasswordModal = true">输入密码访问</u-button>
      </view>
    </view>

    <!-- Vip发布 -->
    <VipRelease ref="vip_release" />


    <!-- 需求11.1：链接店铺（fromShare 进店）场景下，弹窗对齐正式登录页（微信 + 手机号登录），
         并且「用户协议」默认勾选；这两个 prop 只在链接店铺页传，其它 6 个调用点行为不变。
         需求（2026-10）「移除外链店铺微信登录协议弹窗」：外链店铺场景再传
         :hide-h5-agreement-popup="fromShare"，点微信/手机号登录时不再弹 H5 协议正文弹窗。
         这个开关只在本页传 true；商品详情页（productDetail.vue）虽然也传 linkShopGuide，
         但没传该 prop，协议弹窗保留不变。 -->
    <LoginGuide :visible="showLoginGuide" :title="loginGuideTitle" :description="loginGuideDesc" :showClose="true"
      :showJiguangLogin="true" :link-shop-guide="fromShare" :agreement-checked-by-default="fromShare"
      :hide-h5-agreement-popup="fromShare"
      @close="showLoginGuide = false" @login-success="handleLoginSuccess" />

    <view v-if="showMyMenu" class="my-menu-mask" @click="closeMyMenu">

    </view>

    <!-- 页面级分享弹窗：统一使用 ProductSharePanel，由列表点击分享触发 -->
    <ProductSharePanel
      v-model="pageShareOverlayOpen"
      :product="pageShareItem"
      @close="closePageShareOverlay"
    />

    <!-- 页面级内容视频播放遮罩：覆盖整页（含导航栏/底部栏），避免 scroll-view 裁剪（ShopDecorateView @video-play 触发） -->
    <view v-if="decorateVideoPlayer.visible" class="decorate-video-overlay"
      :class="{ 'decorate-video-overlay--pending': decorateVideoNeedsCover }"
      @click="closeDecorateVideoPlayer" @touchmove.stop.prevent>
      <video
        id="decorate-overlay-video"
        :key="decorateVideoPlayer.session + ':' + decorateVideoPlayer.loadingState.attempt"
        class="decorate-video-overlay-player"
        :src="decorateVideoPlayer.url"
        :poster="decorateVideoPlayer.poster"
        :data-session="decorateVideoPlayer.session"
        :data-attempt="decorateVideoPlayer.loadingState.attempt"
        controls
        autoplay
        object-fit="contain"
        @click.stop
        @loadedmetadata="onDecorateVideoEvent('metadata', $event)"
        @play="onDecorateVideoEvent('play', $event)"
        @timeupdate="onDecorateVideoEvent('timeupdate', $event)"
        @waiting="onDecorateVideoEvent('waiting', $event)"
        @pause="onDecorateVideoEvent('pause', $event)"
        @ended="onDecorateVideoEvent('ended', $event)"
        @error="onDecorateVideoEvent('error', $event)"
      ></video>
      <cover-view v-if="decorateVideoNeedsCover" class="decorate-video-loading-cover" @tap.stop="onDecorateVideoLoadingTap">
        <cover-view class="decorate-video-loading-message">{{ decorateVideoLoadingMessage }}</cover-view>
      </cover-view>
      <cover-view v-else-if="decorateVideoPlayer.loadingState.status === 'buffering' || decorateVideoPlayer.loadingState.status === 'error'"
        class="decorate-video-loading-hint" @tap.stop="onDecorateVideoLoadingTap">{{ decorateVideoLoadingMessage }}</cover-view>
      <view class="decorate-video-overlay-close" @click.stop="closeDecorateVideoPlayer">×</view>
    </view>

    <!-- 页面级全屏海报遮罩：覆盖整页（含状态栏、底部栏），避免 scroll-view 裁剪 -->
    <view v-if="pagePosterOverlayOpen" class="page-poster-overlay" @click.self="closePagePosterOverlay"
      @touchmove.stop.prevent>
      <view class="page-poster-content" @click.stop v-if="pagePosterData">
        <view class="poster-root">
          <image lazy-load class="poster-top-bg" :src="pagePosterData.posterTopBg || ''" mode="aspectFill"></image>
          <view class="poster-top-overlay">
            <view class="poster-user-row">
              <image lazy-load class="poster-user-avatar"
                :src="pagePosterData.posterOwnerAvatar || 'https://qaw.wwyxc.xyz/api/files/images/public/avatar.png'"
                mode="aspectFill"></image>
              <view class="poster-user-meta">
                <view class="poster-user-name-line">
                  <text class="poster-user-name">{{
                    pagePosterData.posterOwnerName || "店铺"
                  }}</text>
                  <u-icon name="checkmark-circle-fill" color="#2EB451" size="30"></u-icon>
                </view>
                <text class="poster-user-tag">向你分享好物</text>
              </view>
            </view>
          </view>
          <view class="poster-card">
            <view class="poster-stats-row">
              <view class="poster-stat">
                <text class="poster-stat-num">{{
                  pagePosterData.posterNewCount || 0
                }}</text>
                <text class="poster-stat-label">总数</text>
              </view>
              <view class="poster-stat-divider"></view>
              <view class="poster-stat">
                <text class="poster-stat-num">{{
                  pagePosterData.posterHotCount || 0
                }}</text>
                <text class="poster-stat-label">人气</text>
              </view>
            </view>
            <view class="poster-grid">
              <view class="poster-grid-item" v-for="(slot, idx) in (
                pagePosterData.posterPreviewSlots || []
              ).slice(0, 4)" :key="idx">
                <view class="poster-grid-img-wrap">
                  <image lazy-load v-if="slot.src" :src="slot.src" mode="aspectFill" class="poster-grid-image"></image>
                </view>
              </view>
            </view>
          </view>
          <view class="poster-footer">
            <view class="poster-footer-left">
              <text class="poster-quote">"</text>
              <view class="poster-footer-text">
                <view class="poster-footer-title">来自好友的分享！</view>
                <view class="poster-footer-sub">长按识别小程序，查看宝贝</view>
              </view>
            </view>
            <view class="poster-footer-right">
              <view class="poster-qrcode-wrap">
                <image lazy-load v-if="pagePosterData.posterQrCodeUrl" :src="pagePosterData.posterQrCodeUrl" class="poster-qrcode"
                  mode="aspectFill"></image>
                <!-- 需求11.1-21：拿不到二维码（链接店铺/分享进店场景）时给明确空态，不留空白框 -->
                <view v-else class="poster-qrcode-placeholder">
                  <text>暂无法生成二维码</text>
                </view>
                <view class="poster-qrcode-badge">
                  <u-icon name="weixin-fill" size="22" color="#fff"></u-icon>
                </view>
              </view>
            </view>
          </view>
        </view>
      </view>
      <view class="page-poster-save-btn" @click.stop="onPagePosterSave">保存到相册</view>
    </view>

    <!-- 页面级「去朋友圈分享」弹窗（按设计图：文字已自动复制、图片已批量下载、关闭小程序提示） -->
    <view v-if="pageMomentsGuideOpen" class="page-moments-guide-overlay" @click.self="closePageMomentsGuide"
      @touchmove.stop.prevent>
      <view class="page-moments-guide-box" @click.stop>
        <view class="page-moments-guide-title">去朋友圈分享</view>
        <view class="page-moments-guide-status">
          <view class="page-moments-guide-item">
            <text class="page-moments-guide-check">✅</text>
            <text class="page-moments-guide-text">文字已自动复制</text>
          </view>
          <view class="page-moments-guide-item">
            <text class="page-moments-guide-check">✅</text>
            <text class="page-moments-guide-text">图片已批量下载</text>
          </view>
        </view>
        <view class="page-moments-guide-preview-wrap">
          <view class="page-moments-guide-preview-inner">
            <view class="page-moments-guide-preview-header">
              <image lazy-load src="https://qaw.wwyxc.xyz/api/files/images/public/wechat.png"
                class="page-moments-guide-preview-icon" mode="aspectFit"></image>
              <text class="page-moments-guide-preview-hint">相册动态</text>
            </view>
            <view class="page-moments-guide-preview-tip">下载成功,文字已复制</view>
            <view class="page-moments-guide-preview-images" v-if="pageMomentsPreviewImages.length">
              <image lazy-load v-for="(img, idx) in pageMomentsPreviewImages.slice(0, 4)" :key="idx" :src="img"
                class="page-moments-guide-preview-img" mode="aspectFill"></image>
              <view v-if="pageMomentsPreviewImages.length > 4" class="page-moments-guide-preview-more">+{{
                pageMomentsPreviewImages.length - 4 }}</view>
            </view>
            <view class="page-moments-guide-close-hint">
              <text class="page-moments-guide-close-text">点击右上角⊙ 关闭小程序</text>
            </view>
          </view>
        </view>
        <view class="page-moments-guide-actions">
          <view class="page-moments-guide-btn secondary" @click="closePageMomentsGuideForever">不再显示</view>
          <view class="page-moments-guide-btn primary" @click="closePageMomentsGuide">确定</view>
        </view>
      </view>
    </view>

    <view v-if="isDecoratePreview" class="decorate-preview-mask" :style="{ top: previewMaskTop + 'px' }"
      @click.stop="onPreviewBlockedTap" @touchmove.stop.prevent></view>
    <view v-if="isDecoratePreview" class="decorate-preview-tip">当前仅预览装修</view>

    <!-- 规格选择弹窗 - 置于根级以解决 iOS 兼容性问题 -->
    <SelectSpecDialog ref="selectSpecDialog" :currentProduct="currentSpecProduct" stable-marketing-price
      @update:current-product="handleUpdateCurrentSpecProduct"></SelectSpecDialog>

    <!-- 搜图上传来源弹窗：苹果端（APP-PLUS）用共用组件，样式与小程序原生弹窗一致；
         微信小程序 / H5 不渲染（仍走原生 showActionSheet，基准不动）。 -->
    <!-- #ifdef APP-PLUS -->
    <ImageSearchSourceSheet :visible.sync="imageSearchSourceSheetVisible"
      @select="handleImageSearchSourceSheetSelect" @cancel="handleImageSearchSourceSheetCancel" />
    <!-- #endif -->

    <!-- 商品排序弹窗（仅店主视角有入口；按设计稿：无标题栏/把手，选项行左对齐 + 绿色选中对勾，底部独立「取消」） -->
    <!-- 注意：与展示方式弹窗一样必须放在 scroll-view 外，scroll-view 内的 fixed 弹窗会被合成层裁切/定位错乱 -->
    <uni-popup ref="sortPopup" border-radius="32rpx" type="bottom">
      <view class="sort-popup">
        <view class="sort-option-list">
          <view class="sort-option" :class="{ active: currentSortType === 'created' }" @tap.stop="selectSortType('created')">
            <view class="option-info">
              <text class="option-text">按发布时间排序</text>
              <text class="option-desc">编辑、分享商品不自动刷新</text>
            </view>
            <u-icon v-if="currentSortType === 'created'" name="checkmark" color="#4caf50" size="32"></u-icon>
          </view>
          <view class="sort-option" :class="{ active: currentSortType === 'updated' }" @tap.stop="selectSortType('updated')">
            <view class="option-info">
              <text class="option-text">按更新时间排序</text>
              <text class="option-desc">自定义排序</text>
            </view>
            <view class="sort-option-manage" @tap.stop="openCustomSortPanel">
              <u-icon name="list" color="#4caf50" size="28"></u-icon>
              <text class="sort-option-manage-text">调整顺序</text>
            </view>
            <u-icon v-if="currentSortType === 'updated'" name="checkmark" color="#4caf50" size="32"></u-icon>
          </view>
        </view>
        <view class="sort-cancel" @tap.stop="closeSortPopup">取消</view>
      </view>
    </uni-popup>

    <!-- 「刷新至指定位置」弹层：选参照商品把刷新的商品插到其前/后。
         与 sortPopup 同样必须放在 scroll-view 外，否则 fixed 弹层被裁切/定位错乱 -->
    <RefreshPositionPicker ref="refreshPositionPicker" :current-product="refreshPositionProduct"
      :user-id="userId" :loaded-products="dynamicList"
      :sort-type="isListStyleActive ? normalizeShopListSortType(currentSortType) : 'updated'"
      @select="handleRefreshPositionSelect" />

    <!-- 自定义排序拖动面板：长按「移动」把手拖动商品调整顺序，保存后同步店铺列表 -->
    <CustomSortPanel ref="customSortPanel" :user-id="userId" @sorted="handleCustomSortSorted" />

    <!-- 单商品分享封面合成画布：移出可视区。图集商品分享时把组内前 3 张图合成一张卡片封面，
         与时间组页 dateShareCover 同一套 shareCover.js 方案 -->
    <canvas canvas-id="userItemShareCover" class="user-item-share-canvas"
      :style="{ width: itemShareCoverWidth + 'px', height: itemShareCoverHeight + 'px' }"></canvas>
  </view>
</template>

<script>
import { createHiddenSettings2Mixin } from '@/utils/hiddenSettings2.js';
import { contentFilterParams } from '@/utils/productListQuery.js';
import { createInventoryDisplayPageMixin } from '@/mixins/inventoryDisplayPageMixin.js';
import baseURL, { uploadUrl } from "@/utils/BaseUrl";
import { readShopFirstPageCache, writeShopFirstPageCache } from "@/utils/albumPrefetch.js";
import {
  hasCapsule,
  capsuleWidth,
  capsuleHeight,
  navbarPaddingY,
  navbarPaddingX,
  statusBarHeight,
  navbarNavbarHeight,
  navbarCenterWidth,
} from "@/utils/navbar";
import { parseSpec } from "@/utils/validate.js";
import { compressImageForSearch } from "@/utils/imageCompress.js";
import { getListThumbUrl, getVideoPosterUrl } from "@/utils/imageUrl.js";
import { createVideoLoadingState, reduceVideoLoadingState, shouldCoverVideo, VIDEO_LOADING_TIMEOUT_MS } from '@/utils/videoLoadingState.js';
import {
  filterShopDeletedProducts,
  mergeShopDeletedProductIds,
  normalizeShopProductIds,
  shouldConsumeShopProductChange,
} from "@/utils/shopProductDeletion.js";
import {
  IMAGE_SEARCH_BENEFIT_NAME,
  IMAGE_SEARCH_NO_RESULT_TIP,
  IMAGE_SEARCH_REQUEST_TIMEOUT,
  IMAGE_SEARCH_TIMEOUT_TIP,
  buildImageSearchFormData,
  clearImageSearchResult,
  clearImageSearchTip as clearPageImageSearchTip,
  createImageSearchEntryGuard,
  createImageSearchTrace,
  getImageSearchError,
  getImageSearchResponseError,
  hasImageSearchResult,
  markImageSearchStage,
  navigateToImageSearchResult,
  normalizeImageSearchMedia,
  normalizeImageSearchResponse,
  reportImageSearchTrace,
  showImageSearchTip as showPageImageSearchTip,
  startImageSearchLoading,
  uploadImageSearchWithRetry,
  writeImageSearchResult,
  // 甲方需求（一-1-4 第②点）：搜图请求要带上当前筛选弹窗里已设好的来源/标签，
  // 与文字搜索同一套口径（数组 → 逗号串）。
  toImageSearchFilterCsv,
} from "@/utils/imageSearch.js";
import {
  fetchContactProfile,
  getCurrentUserId,
  openChatWithUser,
} from "@/utils/contact.js";
import ShareModal from "@/components/ShareModal/ShareModal.vue";
import ShopShareButton from "@/components/ShopShareButton/ShopShareButton.vue";
import LoginGuide from "@/components/LoginGuide/LoginGuide.vue";
import ProductSharePanel from "@/components/ProductSharePanel/ProductSharePanel.vue";
import ProductTimelineLocator from "@/components/ProductTimelineLocator/ProductTimelineLocator.vue";
import Category from "./components/Category.vue";
import Product from "./components/Product.vue";
// 「刷新至指定位置」弹层（参考小程序交互）
import RefreshPositionPicker from "./components/RefreshPositionPicker.vue";
// 关联：自定义排序拖动面板（长按「移动」把手拖动商品，落点走指定位置刷新接口持久化）
import CustomSortPanel from "./components/CustomSortPanel.vue";
import VipRelease from "@/components/Vip/release";
import SelectSpecDialog from "@/components/SelectSpecDialog/SelectSpecDialog.vue";
// 2026-10 全局化：筛选弹窗已提升为全局组件（components/SearchProductDialog），
// 店铺页与批量分享/批量转存/批量管理/时间组页共用同一份实现，避免多份副本各自漂移。
// 这里只换引用路径，categoryTree 的传参与筛选回填逻辑保持不变。
import SearchProductDialog from "@/components/SearchProductDialog/SearchProductDialog.vue";
import StallShopView from "./components/StallShopView/StallShopView.vue";
import ShopDecorateView from "./components/ShopDecorateView.vue";
import { findSkinDisplayStyle } from "./skinDisplayStyles.js";
import featureEntriesMixin from '@/utils/featureEntries.js';
import ShopMarketing from "@/subpages/user/components/ShopMarketing/ShopMarketing.vue";
import StorefrontHeader from './components/StorefrontHeader.vue';
import storefrontMixin from './mixins/storefrontMixin.js';
import { appendFxUserId } from "@/utils/shareUtil.js";
import {loadShopPrices} from "@/utils/marketingShopPrices";
import { loadShareConfig, resolveShopShareCard } from "@/utils/shareConfig.js";
import { getProductId, parseTimelineDateGroupShareItem, getShareReturnRefreshDelay } from "@/utils/productTimeline.js";
import {
  getProductMediaList,
  isVideoMedia,
  mergeProductListById,
  normalizeProductListResponse,
  resolveProductListHasMore,
  sortProductPageByPinned,
  toFilterCsv,
} from "@/utils/productListQuery.js";
// 单商品分享封面：buildShareCover 通用合成（图集三图卡片）+ 视频截帧 URL（与分享面板/海报共用）
import {
  withAsyncShareCover,
  buildShareCover as drawItemShareCover,
  DEFAULT_WIDTH as ITEM_SHARE_COVER_WIDTH,
  DEFAULT_HEIGHT as ITEM_SHARE_COVER_HEIGHT,
} from "@/utils/shareCover.js";
import { generateVideoCoverUrl } from "@/components/PosterCanvas/services/shareUtils.js";
import {
  initShareShopSession,
  updateShareShopSession,
  isGuestShopMode,
  isShareShopSession,
  getShareShopLink,
  buildShareShopUrl,
} from "@/utils/shareShopSession.js";
import contactMixin from "@/mixins/contactMixin.js";
// 需求11.1-26：访客按钮登录模式（模式2 跳转小程序）公共逻辑，与商品详情页共用同一份口径
import {
  BUTTON_LOGIN_MODE_JUMP_MINI_PROGRAM,
  normalizeButtonLoginConfig,
  jumpGuestButtonTarget,
  jumpGuestButtonTargetInH5,
  getGuestButtonFollowTargetPath,
} from "@/utils/shopLinkButtonLogin.js";
// 甲方 2026-09-23「链接店铺 H5 顶部标题显示的不是配的链接标题」：
// 入口后缀（客户实际打开的那个相册网址后缀）的标题/图标/关键词/描述必须生效，
// 不能因为 syncShareShopLinkFromShopHome 跳到「店铺当前后缀」就丢掉（改用当前后缀的值/管理端默认值）。
import {
  rememberLinkShopEntryMeta,
  getLinkShopEntryMeta,
  resolveLinkShopSeo,
} from "@/utils/linkShopEntryMeta.js";
// 需求（2026-10）「外链店铺页标题来回闪烁」：uni-h5 会在 created / 路由 afterEach 里
// 用 pages.json 的 navigationBarTitleText 直接写 document.title，把店铺链接标题顶掉。
// 这个守卫在店铺页激活期间接管 document.title，只允许 applyH5LinkMeta 写入。
import {
  lockDocumentTitle,
  unlockDocumentTitle,
  forceSetTitle,
} from "@/utils/h5TitleGuard.js";
// 搜图「上传来源」弹窗：平台差异（小程序原生弹窗 / 苹果端共用组件）收敛在这个 mixin 里
import imageSearchSourceSheet from '@/mixins/imageSearchSourceSheet.js';
// #ifdef APP-PLUS
// 【2026-10-30 需求「APP 补齐【从微信聊天选择】图片选项」】App 端借道自家小程序选微信聊天图片
// （App 端没有 wx.chooseMessageFile；方案说明见 utils/wxImportSession.js 顶部）。
// 仅 APP 编译：H5 / 小程序产物里不会引入该模块。
import { importOneImageSearchFileFromWechat } from '@/utils/wxImportSession.js';
// #endif
import {
  buildCategoryPersistKey,
  readCategoryPersistCache,
  writeCategoryPersistCache,
  clearAllCategoryCaches,
} from "@/utils/categoryCache.js";
const DECORATE_PREVIEW_KEY = "__shop_decorate_preview__";
/** 装修保存成功后写入，店铺页 onShow 消费并强制刷新 shopHome，避免预览合并/请求节流残留旧界面 */
const SHOP_DECORATION_SAVED_FLAG = "__shop_decoration_just_saved__";
/** 保存装修时写入（含招牌图 URL），用于接口 banner 延迟时的短暂兜底 */
const SHOP_LAST_SAVED_SIGNBOARD_KEY = "__shop_last_saved_signboard__";
// 发布成功后列表接口可能有短暂缓存，保存商品 ID 仅用于重新进入店铺时补拉，不用于视觉标记。
const SHOP_PENDING_PUBLISHED_PRODUCT_KEY = "__shop_pending_published_product__";
const SHOP_PENDING_PUBLISHED_PRODUCT_MAX_AGE = 10 * 60 * 1000;
const SHOP_FOLLOW_STATE_KEY = "__shop_follow_state__";
const SHOP_FOLLOW_STATE_TTL = 10 * 60 * 1000;
const SHOP_CATEGORY_CACHE_TTL = 5 * 60 * 1000;
// 分类弹窗的展示风格为全局偏好，不随店铺切换而改变。
const SHOP_CATEGORY_SHEET_STYLE_KEY = "__shop_category_sheet_style__";
const PRODUCT_LIST_WATCHDOG_MS = 5000;
const PRODUCT_LIST_WATCHDOG_MAX_RETRIES = 2;
const PRODUCT_LIST_FALLBACK_MAX_ATTEMPTS = 2;
// 分类树接口的实体还包含 userId、状态、时间、商品关联等管理字段。
// 店铺分类展示只需要以下字段；在进入 Vue 响应式层前裁剪，避免微信小程序
// 把整棵后台实体树通过一次 setData 下发（历史数据曾达到约 1.5MB）。
const SHOP_CATEGORY_VIEW_FIELDS = [
  "id",
  "parentId",
  "categoryName",
  "categoryIcon",
  "sortOrder",
  "level",
];

function compactShopCategoryTree(list) {
  if (!Array.isArray(list)) return [];
  return list.reduce((result, item) => {
    if (!item || typeof item !== "object") return result;
    const compact = {};
    SHOP_CATEGORY_VIEW_FIELDS.forEach((field) => {
      if (item[field] !== undefined && item[field] !== null) {
        compact[field] = item[field];
      }
    });
    const children = compactShopCategoryTree(item.children);
    if (children.length > 0) compact.children = children;
    result.push(compact);
    return result;
  }, []);
}
// 人气只需近实时展示；访客进店记录成功后会主动刷新一次，轮询仅保留给店主。
const SHOP_VISIT_POLL_INTERVAL_MS = 60 * 1000;
// 首屏预载最近一次统计作为接口失败兜底；统计就绪即显示（不再等访问上报），人气在访问上报完成后原地 +1。
const SHOP_HEADER_STATS_CACHE_TTL = 24 * 60 * 60 * 1000;
// 店铺主页（shopHome）长效缓存：TTL 24h 内直接命中不发请求；
// 超过 SWR 间隔（5 分钟）时后台静默刷新，页面永远先用缓存渲染。
const SHOP_HOME_CACHE_TTL = 24 * 60 * 60 * 1000;
const SHOP_HOME_SWR_INTERVAL = 5 * 60 * 1000;
// 首屏商品列表本地快照：重复进店先铺出来、网络返回后再覆盖（SWR），
// 避免每次都先看 1~2s 的"加载中"。TTL 取 10 分钟，与置顶快照保持一致。
const SHOP_PRODUCT_LIST_CACHE_TTL = 10 * 60 * 1000;
const SHOP_PRODUCT_LIST_CACHE_MAX = 20;

function defaultMallHomeModuleOrder(templateId) {
  const t = String(templateId || "default").trim() || "default";
  if (t === "brand") return ["announcement", "nav", "carousel"];
  if (t === "taobao") return ["announcement", "nav", "showcase"];
  return ["announcement"];
}
function normalizeMallHomeModuleOrder(order, templateId) {
  const def = defaultMallHomeModuleOrder(templateId);
  const allow = {};
  for (let i = 0; i < def.length; i++) allow[def[i]] = true;
  const src = Array.isArray(order) && order.length ? order : def;
  const filtered = src.filter((x) => allow[x]);
  const seen = {};
  const out = [];
  for (let i = 0; i < filtered.length; i++) {
    const x = filtered[i];
    if (!seen[x]) {
      seen[x] = true;
      out.push(x);
    }
  }
  for (let i = 0; i < def.length; i++) {
    const x = def[i];
    if (!seen[x]) out.push(x);
  }
  return out;
}

/**
 * 首屏等待「店铺主题/装修」接口的上限（毫秒）。
 * 主题只决定展示风格，不应让整块商品区等它；超时即按默认风格放行渲染，
 * 接口返回后 loadShopHome 仍会按真实 theme 自动切换。
 */
const SHOP_HOME_FIRST_PAINT_TIMEOUT = 1500;

// 每次隐藏/卸载都会废弃这一轮任务；重新显示不会让旧响应重新有效。
function isShopTaskActive(page, generation = page._shopTaskGeneration || 0) {
  return !page._shopPageDisposed && (!page.storefrontMode || page._shopPageVisible !== false) &&
    generation === (page._shopTaskGeneration || 0);
}
function shopPageGet(page, url, data = {}, options = {}) {
  if (!isShopTaskActive(page)) return Promise.reject({ cancelled: true });
  const scope = page._shopRequestScope || (page._shopRequestScope = { cancelled: false, tasks: new Set() });
  return page.$get(url, data, { ...options, requestScope: scope });
}
function shopPagePricePost(page, url, data, options) {
  if (!isShopTaskActive(page)) return Promise.reject({ cancelled: true });
  const scope = page._shopRequestScope || (page._shopRequestScope = { cancelled: false, tasks: new Set() });
  return page.$post(url, data, { ...options, requestScope: scope });
}
function scheduleShopPageTask(page, callback, delay) {
  if (!isShopTaskActive(page)) return null;
  const generation = page._shopTaskGeneration || 0;
  const timers = page._shopTaskTimers || (page._shopTaskTimers = new Set());
  const timer = setTimeout(() => {
    timers.delete(timer);
    if (isShopTaskActive(page, generation)) callback();
  }, delay);
  timers.add(timer);
  return timer;
}
function clearShopPageTask(page, timer) {
  clearTimeout(timer);
  if (page._shopTaskTimers) page._shopTaskTimers.delete(timer);
}
function stopShopPageTasks(page) {
  page._shopTaskGeneration = (page._shopTaskGeneration || 0) + 1;
  const scope = page._shopRequestScope;
  page._shopRequestScope = null;
  if (scope) {
    scope.cancelled = true;
    scope.tasks.forEach(task => { try { if (task && typeof task.abort === 'function') task.abort(); } catch (e) {} });
    scope.tasks.clear();
  }
  if (page._shopTaskTimers) { page._shopTaskTimers.forEach(clearTimeout); page._shopTaskTimers.clear(); }
  // 清除飞行中标记，返回详情页后允许新一轮读取；旧 finally 由任务版本拦截。
  page.productListRequestSeq = (page.productListRequestSeq || 0) + 1;
  page.previewStyleRequestVersion = (page.previewStyleRequestVersion || 0) + 1;
  page.marketingPriceSequence = (page.marketingPriceSequence || 0) + 1;
  page._skinConfigRequest = (page._skinConfigRequest || 0) + 1;
  if (page.isLoading && page._shopPendingListPage && page._shopPendingListPage.loadMore) {
    page.pageNo = Math.max(1, page._shopPendingListPage.page - 1);
  }
  page._shopPendingListPage = page._shopPendingPinnedPage = null;
  page.isLoading = page.isRefreshing = page.pinnedLoading = page.shopHomeLoading = false;
  page.shopHeaderLoading = page.shopHeaderStatsLoading = page._visitCountLoading = false;
  page.categoryLoading = page.pageSizeConfigPending = page.backfillSilent = false;
  page._productListViewportFilling = page._viewportFillRunning = page._viewportFillSelfLoading = false;
  page._backfillComprehensiveRunning = false;
  page.categoryListRequestPromise = page._profileRequestPromise = null;
  page.categoryListRequestKey = '';
  page.productListLoadingMode = '';
}

export default {
  provide() {
    return {
      dataReload: (id, sortType, priceAscending) =>
        this.dataReloads(id, sortType, priceAscending),
      handleProductSearch: () => this.handleSearch(),
      setShareOverlayOpen: (payload) => {
        this.pageShareOverlayOpen = !!(payload && payload.open);
        this.productShare = true;
        this.pageShareItem = (payload && payload.item) || null;
        if (this.pageShareOverlayOpen) {
          this.$nextTick(() => {
            const productRef = this.$refs.productRef;
            this.productListRefForShare =
              productRef &&
              (productRef.$refs.mallShareProxyRef ||
                productRef.$refs.productListRef);
          });
        }
        // 不在 share 关闭时清空 ref，否则从分享切换到海报后「保存到相册」无法调用（ref 已为 null）
        // ref 在 closePageShareOverlay / closePagePosterOverlay 中清空
      },
      setMomentsGuideOpen: (payload) => {
        this.pageMomentsGuideOpen = !!(payload && payload.open);
        this.pageMomentsPreviewImages =
          (payload && payload.previewImages) || [];
        if (this.pageMomentsGuideOpen) {
          this.pageShareOverlayOpen = false;
        }
      },
      setPosterOverlayOpen: (payload) => {
        this.pagePosterOverlayOpen = !!(payload && payload.open);
        this.pagePosterData = (payload && payload.data) || null;
        if (this.pagePosterOverlayOpen) {
          this.pageShareOverlayOpen = false;
        }
      },
      getShopStatsForPoster: () => ({
        newCount: (this.pushStatus && this.pushStatus.totalDynamicCount) || 0,
        hotCount: this.shopVisitCount || 0
      }),
    };
  },
  mixins: [createHiddenSettings2Mixin(function () { return this.reloadProductListForFilter(); }), featureEntriesMixin, contactMixin, imageSearchSourceSheet, createInventoryDisplayPageMixin(function () { return [this.userId] }), storefrontMixin],
  components: {
    StorefrontHeader,
    Category,
    Product,
    RefreshPositionPicker,
    CustomSortPanel,
    VipRelease,
    ShareModal,
    ShopShareButton,
    LoginGuide,
    SelectSpecDialog,
    SearchProductDialog,
    StallShopView,
    ShopDecorateView,
    ShopMarketing,
    ProductSharePanel,
    ProductTimelineLocator,
  },
  data() {
    return {
      largeScreen: false,
      fromShare: false,  // 新增：标记是否通过分享链接访问
      isH5Platform: false,
      shareShopLink: "",
      showLoginGuide: false,
      loginGuideTitle: "请先登录",
      loginGuideDesc: "登录后即可继续操作",
      // 需求11.1-26：访客按钮登录模式（来自 /public/shop/{shopLink} 的响应）
      // 1=需要登录（默认，老行为），2=跳转小程序对应界面；字段缺失时保持 1，不影响老逻辑
      buttonLoginMode: 1,
      buttonJumpAppId: "",
      buttonJumpPaths: {},
      isScrollOk: false,
      searchKBg: ``,
      searchIconColor: "#fff",
      navbarOp: `rgba(255, 255, 255, 0)`,
      backOp: `rgba(255, 255, 255, 1)`,
      currentUserId: uni.getStorageSync("token") ? getCurrentUserId() : "",
      latestImageSearchRequestId: 0,
      imageSearchTrace: null,
      // 需求9（口径纠正）：搜图没结果/失败时留在店铺页显示提示（可关闭、自动消失、重新选图即清除）
      imageSearchTip: "",
      imageSearchTipTimer: null,
      // 搜图上传来源弹窗（统一自定义弹窗）是否显示
      // 访客搜图：弹窗选择期间标记，用于区分「访客」与「登录用户」两条上传分支
      pendingGuestPick: false,
      categorySheetOpen: false,
      categorySheetLoading: false,
      // 分类弹层展示风格：风格1（列表）/ 风格2（大面板），店主切换后同步给访客
      categorySheetExpanded:
        uni.getStorageSync(SHOP_CATEGORY_SHEET_STYLE_KEY) === "style2",
      categorySheetExpandedHeight: 0,
      categorySheetStyleLoadedForUserId: "",
      categorySheetStyleRequestVersion: 0,
      stylePopupOpen: false,
      // 相册私密性设置
      albumVisibility: "所有人可见", // '所有人可见' | '密码访问'
      currentUserProfile: {
        nickname: "未登录",
        avatarUrl: "",
      },
      currentUserAvatarResolved: false,
      shopOwnerAvatarResolved: false,
      headerAvatarLoaded: false,
      /**
       * H5 店铺页标题的去重状态：{ link, configured }。
       * 原先它是运行时动态属性（未在 data 声明），这里显式声明便于响应式与单测断言；
       * 用途：同一后缀上已经用"配置值"设过标题后，后续兜底值不许再把它改回店铺名。
       */
      h5LinkTitleApplied: null,
      shopHome: null,
      // 一键换肤配置：{ autoSwitch, templateKey }，由 loadShopSkinConfig 从 /shop/decorate/{userId} 解析
      skinConfig: null,
      // 优化：推荐商品图片延迟加载状态
      recommendImageLoadScheduled: false,
      // 轻量头部不包含签名；完整店铺和用户资料均确认前只保留空占位，避免默认文案闪现。
      signatureShopSourceResolved: false,
      signatureUserSourceResolved: false,
      /** 装修预览中的导航配置（与 __shop_decorate_preview__.navConfig 同步） */
      decoratePreviewNav: null,
      /** 装修预览中的轮播配置（与 preview.carouselConfig 同步） */
      decoratePreviewCarousel: null,
      showMyMenu: false,
      myMenuPos: {
        top: "0px",
        right: "0px",
      },
      scrollTop: 0,
      scrollTargetTop: 0,
      // 还原滚动位置时临时关闭动画，避免来回弹一下
      scrollAnimEnabled: true,
      activeTab: "product",
      currentTabIndex: 0, // 当前选中的标签索引：0-全部，1-上新，2-视频，3-图集
      // "宝贝", "分类"
      tabs: [
        // {
        //   name: "recommend",
        //   label: "推荐",
        // },
        {
          name: "product",
          label: "宝贝",
          count: 103,
        },
        {
          name: "category",
          label: "分类",
        },
      ],
      currentStyle: "",
      previewStyleRequestVersion: 0, // 防止 /user/preview-style 读写请求竞态
      shopStyleResolved: false,
      // 主题接口超时后先按默认样式放行商品列表，避免页面永久停在加载态。
      shopStyleFallbackReady: false,
      guestTempStyle: null, // 访客临时选择的风格
      cartCount: 5,
      displayStyles: [
        { name: "三图风格A", value: "three-grid-a", tip: "三列图片 · 两行文案" },
        { name: "三图风格B", value: "three-grid-b", tip: "三列卡片 · 单行文案" },
        { name: "二图风格", value: "two-grid", tip: "两列卡片 · 价格选购" },
        { name: "两格折叠风格", value: "two-fold", tip: "两列图片 · 叠纸卡片" },
        {
          name: "瀑布流",
          value: "waterfall",
          tip: "更适合逛款式",
          // icon: "https://img.yzcdn.cn/vant/waterfall-icon.png",
        },
        {
          name: "商城",
          value: "shoujihao",
          tip: "更适合快速选货",
          // icon: "https://img.yzcdn.cn/vant/mall-icon.png",
        },
        {
          name: "朋友圈",
          value: "moments",
          tip: "更像动态分享",
        },
        {
          name: "列表式展示",
          value: "list",
          tip: "更适合批量浏览",
        },
        // ===== 按甲方最新要求：此弹窗内隐藏「档口批发」项 =====
        // 档口模式统一到「相册网址 → 客户访问首页风格」切换（shopLink.vue），
        // 这里只从弹窗列表移除该项；档口视图实现（StallShopView）与
        // theme=stall 的渲染分支完全保留，不受影响。如需恢复，取消下面注释即可。
        // {
        //   name: "档口批发",
        //   value: "stall",
        //   tip: "按货号/尺码行式看货",
        // },
        // {
        //   name: "商城三列",
        //   value: "three-column",
        //   icon: "https://img.yzcdn.cn/vant/three-column-icon.png",
        // },
        // {
        // 	name: '商城单图列表',
        // 	value: 'single-list',
        // 	icon: 'https://img.yzcdn.cn/vant/single-list-icon.png'
        // },
        // {
        // 	name: '商城大图',
        // 	value: 'large-image',
        // 	icon: 'https://img.yzcdn.cn/vant/large-image-icon.png'
        // },
        // {
        // 	name: '动态',
        // 	value: 'dynamic',
        // 	icon: 'https://img.yzcdn.cn/vant/dynamic-icon.png'
        // },
        // {
        // 	name: '多图列表',
        // 	value: 'multi-list',
        // 	icon: 'https://img.yzcdn.cn/vant/multi-list-icon.png'
        // }
      ],
      hasCapsule,
      capsuleWidth,
      capsuleHeight,
      navbarPaddingY,
      navbarPaddingX,
      statusBarHeight,
      navbarNavbarHeight,
      navbarCenterWidth,
      showBackTopIcon: false,
      scrollTop: 0, // scroll-view的scrollTop值
      oldScrollTop: 0, // 上一次的scrollTop值
      userId: null,
      marketingActivities: [],
      marketingError: '',
      marketingMetadataReady: false, marketingResolvedPriceKey: null, marketingInitialRendered: false,
      marketingPrices: {}, marketingPriceError: '', marketingPriceSequence: 0,
      userInfo: {}, // 用户信息
      batchDownloadActionOptions: [
        // {
        //   text: "点赞",
        //   color: "blue",
        //   fontSize: 28,
        //   subText: "感谢您的点赞",
        // },
        // {
        //   text: "批量分享",
        //   onClick: function (userId) {
        //     uni.navigateTo({
        //       url: `/subpages/shop/batchShare/batchShare?userId=${userId}`
        //     });
        //   },
        // },
        {
          text: "批量转存",
          onClick: function (userId) {
            uni.navigateTo({
              url: `/subpages/shop/batchTransfer/batchTransfer?userId=${userId}`
            });
          },
        },
        {
          text: "自动转存",
          featureKey: 'autoTransfer',
          onClick: function (userId, nickname) {
            uni.navigateTo({
              url: `/subpages/shop/autoTransfer/autoTransfer?sourceShopId=${userId}&sourceShopName=${nickname}`,
            });
          },
        },
      ],
      // 店主（isOwner）的批量管理选项
      ownerBatchManageOptions: [
        {
          text: "批量管理",
          onClick: function (userId) {
            uni.navigateTo({
              url: `/subpages/shop/batchProduct/batchProduct?userId=${userId}`,
            });
          },
        },
        {
          text: "批量分享",
          onClick: function (userId) {
            uni.navigateTo({
              url: `/subpages/shop/batchShare/batchShare?userId=${userId}`,
            });
          },
        },
      ],
      // 当前展示的批量管理选项（根据角色动态填充）
      batchManageActionOptions: [],
      showbatchManageAction: false,
      showbatchDownloadAction: false,
      searchForm: {
        startTime: "",
        endTime: "",
        sourceList: [],
        categoryList: [],
      },
      keyword: "",
      // 需求11.1 档口批发风格：标记 keyword 是否由档口页内搜索写入（用于离开档口时还原，避免污染其他展示方式）
      stallKeywordActive: false,
      // 需求11.1-28 档口风格2：品牌栏选中的品牌（服务端 brand 参数筛选）
      stallBrand: "",
      endTime: "",
      startTime: "",
      sourceList: [],
      categoryIds: "",
      dynamicList: [], // 商品
      pinnedProducts: [], // 置顶商品（新接口获取）
      pendingDeletedProductIds: [], // 批量删除返回店铺时过滤可能尚未刷新的旧列表响应
      categoryList: [], // 分类
      categoryListCacheKey: "",
      categoryListLoadedAt: 0,
      categoryListRequestKey: "",
      categoryListRequestPromise: null,
      // 首次无持久化缓存时展示骨架屏，避免闪现"暂无数据"
      categoryLoading: false,
      markContent: false,
      showShopActionMenu: false,
      pushStatus: {
        totalDynamicCount: null,
        todayDynamicCount: null,
      },
      shopVisitCount: null,
      shopHeaderStatsLoading: false,
      lastShopHeaderStatsLoadedAt: 0,
      // 统计摘要（stats/summary）是否为唯一权威来源：一旦加载成功，缓存/shopHome 不再覆盖数字，防止多来源来回改写闪烁
      shopHeaderStatsAuthoritative: false,
      shopVisitPollTimer: null,
      shopVisitPolling: false,
      shareProductImagesRemote: [],
      skipProductListCache: false, // 单次搬家入口本次访问跳过商品快照
      pageNo: 1, // 当前页码
      pageSize: 10, // 首屏控制节点和图片并发数量，滚动到底部后继续分页加载
      total: 0, // 总条数
      hasMore: true, // 是否有更多数据
      // 风格4（列表式）每页条数：由管理端配置后经 /config/shop-list-page-size 下发，
      // 下面两个值为请求失败时的兜底默认，与后端 SystemConfigServiceImpl 默认值保持一致。
      shopListPinnedPageSize: 10, // 置顶列表每页条数（横向滚动到底续加载）
      shopListNormalPageSize: 10, // 普通列表每页条数（竖向滚动到底续加载）
      pinnedPage: 1, // 置顶列表当前页码
      pinnedHasMore: true, // 置顶列表是否还有下一页
      pinnedLoading: false, // 置顶列表是否正在加载
      // 每页条数配置正在拉取。onLoad 是 async，await 期间 uni-app 会提前触发 onShow，
      // 若不拦住，onShow 的首次补拉会用默认 pageSize 多取一遍（先 10 条、再按配置值一遍）。
      pageSizeConfigPending: false,
      // 补拉（撑满一屏）期间不展示"加载中"。每页条数很小时会连续补拉多页，
      // 每页都闪一次加载提示，观感就是"加载中一直闪烁"。
      backfillSilent: false,
      isLoading: false, // 是否正在加载
      productListRequestSeq: 0,
      productListRequestedOnce: false,
      productListFallbackTimer: null,
      productListLoadingMode: "",
      dataInitialized: false, // 首次数据是否已加载完成
      isRefreshing: false, // 是否正在刷新
      scrollHeight: 0, // 滚动区域高度
      fullscreenHeaderHeight: 0, // 全屏招牌高度：与 scroll-view 真实视口同源（windowHeight），导航栏为 fixed 浮层不占位，故不能减去 navbarHeight
      // 店铺页排序：updated=按更新时间按 updateTime，created=按发布时间
      currentSortType: "updated",
      currentPriceAscending: false,
      // 「刷新至指定位置」：正在刷新的商品（弹层里的「当前商品」卡片）
      refreshPositionProduct: null,
      isFirstLoad: true, // 标记是否首次加载
      autoFollowHandled: false,
      shopHome: null,
      shopHomeLoading: false,
      lastShopHomeFetchAt: 0,
      shopHeader: null,
      shopHeaderLoading: false,
      /** 保存装修后递增，用于重挂载 Product，清掉轮播/布局等子状态残留 */
      mallLayoutRenderKey: 0,
      headerBgLoaded: false,
      /** 服务端装修配置：signBoard（signboardEditor 完整数据，含 style/bgFilePath/productItems） */
      decorateServerSignBoard: null,
      /** 服务端装修配置：中间模块列表（公告/轮播/海报/橱窗/视频/导航） */
      decorateModuleList: [],
      /** 服务端装修配置：开屏海报（splashPosterEditor 产出：enabled/style/frequency/buttonText/productItems） */
      decorateSplashPoster: null,
      /** 开屏海报是否展示中（页面根节点渲染，同时用于隐藏底部固定操作栏） */
      showSplashPoster: false,
      /** 开屏海报当前轮播索引 */
      splashIndex: 0,
      /** 本页面实例是否已自动展示过开屏海报（避免数据刷新重复弹窗） */
      splashAutoShown: false,
      // 缩略图生成失败时仅对当前店铺本次访问回退原图，避免反复请求失败地址。
      headerBackgroundUseOriginal: false,
      // 相册密码访问
      albumLocked: false,
      showAlbumPasswordModal: false,
      albumInputPassword: "",
      // 上新订阅
      isSubscribedNewProduct: false,
      newProductTmplId: "",
      // 页面级分享遮罩（列表页一键分享全屏覆盖）
      pageShareOverlayOpen: false,
      pageShareItem: null,
      // 单商品分享封面合成画布尺寸（shareCover.js 的 5:4 卡片规格）
      itemShareCoverWidth: ITEM_SHARE_COVER_WIDTH,
      itemShareCoverHeight: ITEM_SHARE_COVER_HEIGHT,
      productListRefForShare: null,
      pageMomentsGuideOpen: false,
      pageMomentsPreviewImages: [],
      // 页面级海报遮罩（全屏，避免 scroll-view 裁剪）
      pagePosterOverlayOpen: false,
      pagePosterData: null,
      // 页面级内容视频播放遮罩（ShopDecorateView 视频项点击触发）
      decorateVideoPlayer: {
        visible: false,
        url: '',
        poster: '',
        loadingState: null,
        session: 0,
      },
      isDecoratePreview: false,
      /** 装修配置就绪门控：false 时头部渲染占位块，避免配置到达前闪默认招牌（缓存命中/接口返回/超时后置 true） */
      decorateConfigReady: false,
      decorateConfigReadyTimer: null,
      // 内容区单独门控：ShopDecorateView 首次渲染完成后开启
      shopContentVisible: false,
      /** 店铺页两阶段加载：装修骨架后台任务门闩（@ready 触发一次，看门狗超时兜底） */
      backgroundTasksStarted: false,
      backgroundTasksWatchdogTimer: null,
      /** reLaunch 进店携带：装修保存后强制整页拉 shop，避免沿用旧实例 */
      afterDecorateSave: false,
      previewTapLock: false,
      currentSpecProduct: null,

      productShare: false,		// 商品分享
    };
  },
  computed: {
    visibleBatchDownloadOptions() {
      return this.batchDownloadActionOptions.filter(item => !item.featureKey || this.featureEntryEnabled(item.featureKey));
    },
    decorateVideoNeedsCover() {
      return shouldCoverVideo(this.decorateVideoPlayer.loadingState);
    },
    decorateVideoLoadingMessage() {
      const state = this.decorateVideoPlayer.loadingState;
      if (!state) return '';
      if (state.status === 'error') return state.error;
      if (state.status === 'paused' && !state.hasFrame) return '点击继续播放';
      return state.status === 'buffering' ? '视频缓冲中…' : '视频加载中…';
    },
    /** 开屏海报展示项：解析 productItems 图片，过滤无图项（配置与状态全部在本页处理） */
    splashPosters() {
      const sp = this.decorateSplashPoster;
      if (!sp || !sp.enabled || !Array.isArray(sp.productItems)) return [];
      return sp.productItems
        .map((item) => {
          const raw = this.splashItemRawImage(item);
          const img = raw ? (getListThumbUrl(raw, uploadUrl, 750) || raw) : '';
          return { image: img, rawItem: item };
        })
        .filter((it) => it.image);
    },
    splashStyle() {
      return (this.decorateSplashPoster && this.decorateSplashPoster.style) || 'fullscreen';
    },
    splashButtonText() {
      return (this.decorateSplashPoster && this.decorateSplashPoster.buttonText) || '';
    },
    splashFrequency() {
      return (this.decorateSplashPoster && this.decorateSplashPoster.frequency) || 'daily';
    },
    // 首屏与本批商品的秒杀价一起呈现；首次展示后，翻页和风格切换不再隐藏列表。
    marketingInitialReady() {
      return this.dataInitialized && this.marketingMetadataReady
        && this.marketingResolvedPriceKey === this.marketingPriceRequestKey;
    },
    marketingInitialPending() {
      return this.effectiveCurrentStyle !== 'stall'
        && !this.marketingInitialRendered && !this.marketingInitialReady;
    },
    marketingPriceRequestKey() { return JSON.stringify([this.userId,this.marketingMetadataReady,this.marketingActivities,(this.dynamicList||[]).concat(this.pinnedProducts||[]).map(getProductId)]); },
    guestShopMode() {
      return this.fromShare && isGuestShopMode();
    },
    shareShopBrowseMode() {
      return this.fromShare && !!this.getEffectiveShareShopLink();
    },
    h5ShareHeaderMode() {
      return this.isH5Platform && this.fromShare;
    },
    shouldHideShareBackButton() {
      return this.isH5Platform && this.fromShare && !this.currentUserId && !!this.getEffectiveShareShopLink();
    },
    anonymousShareShopMode() {
      return this.shareShopBrowseMode && !uni.getStorageSync("token");
    },
    // 判断是否需要隐藏按钮（别人访问且相册为密码访问）
    shouldHideButtons() {
      return !this.isOwner && !!this.albumLocked;
    },
    /**
     * 需求（2026-10）「外链店铺聊天按钮：仅展示电话、微信入口，隐藏在线聊天入口，
     * 其他页面逻辑不变」。
     *
     * 覆写 mixins/contactMixin.js 的默认值（默认 false＝各页面保持原样），
     * 只在店铺页生效：店铺页的联系弹窗只保留「电话/微信」，不再出现「在线聊天」。
     *
     * 之所以包含"非外链"的店铺页：本页的联系按钮语义就是"联系店主"，
     * 店主自己点自己不应出现在线聊天入口；该页的聊天按钮本身已用
     * `v-if="!isOwner"` 限制为访客可见，两者口径一致。
     * 商品详情页、首页动态、订单/退款/物流等其它页面均不受影响。
     *
     * 2026-10-29 修正（需求范围）：本页是 H5 / 小程序 / APP 三端共用页面，原来无条件
     * `return true`，把小程序和 APP 的店铺页联系弹窗也砍成了只剩「电话/微信」——
     * 与「仅改动 Web，小程序 & APP 不受影响」冲突（同一位店主在商品详情页点
     * 「询价/客服」仍能看到在线聊天，同一个端里两处口径还互相打架）。
     * 现在按平台分流：只有 H5 隐藏；小程序 / APP 返回 false ＝ 恢复改前的「在线聊天」入口。
     */
    hideOnlineChatEntry() {
      // #ifdef H5
      // Web 外链店铺：联系弹窗只给「电话/微信」（需求三-5）
      return true;
      // #endif
      // #ifndef H5
      // 小程序 / APP：保持改前的行为（开店聊天的店主仍会出现「在线聊天」）
      return false;
      // #endif
    },
    /**
     * 【新增 2026-10-23｜需求三-9「聊天按钮展示异常」】覆写 mixins/contactMixin.js 的默认值。
     *
     * 原逻辑：店铺页访客点右下角消息按钮 → openContactOptions 先 await GET /user/profile/{id}
     *   （查对方是否 VIP+开聊天，用来决定要不要加「在线聊天」），再打开 ActionSheet。
     * 问题（H5 外链店铺访客、无 token）：
     *   ① /user/profile 不在 utils/http.js 的匿名白名单里 → 拦截器 redirectToLogin 后
     *      return false，请求既无 success 也无 fail，await 永久挂起 → 点了按钮"没反应"；
     *   ② 即便进了「电话/微信」，_openContactInfo 也会弹出一个内容全空的联系弹窗
     *      （只有"暂无可展示的联系信息"+取消），这就是"聊天按钮展示异常"的观感。
     * 改法：本页把该判断覆写为真实条件，contactMixin 据此跳过状态查询、并且不再弹空壳弹窗。
     * 边界：仅 H5 编译产物生效；小程序/APP 端恒为 false（小程序有 LoginPopup 一键登录兜底，
     *   链接本身是通的，不应该降级）。已登录访客与店主视角同样为 false，行为完全不变。
     * @returns {Boolean} true = H5 浏览器 + 未登录 + 分享进店（外链店铺访客）
     */
    isWebVisitorNoToken() {
      let isH5 = false;
      // #ifdef H5
      isH5 = true;
      // #endif
      if (!isH5) return false;
      // guestShopMode = fromShare && isGuestShopMode()，后者已经判断"没有 token"；
      // 这里再显式判一次 token，避免 token 在会话中途写入后仍走降级分支。
      return this.guestShopMode && !uni.getStorageSync("token");
    },
    isOwner() {
      if (this.anonymousShareShopMode) return false;
      if (!this.userId || !this.currentUserId) return false;
      return String(this.userId) === String(this.currentUserId);
    },
    pageShareFirstImageUrl() {
      if (!this.pageShareItem) return "";
      let list =
        this.pageShareItem.imageListParsed || this.pageShareItem.imageList;
      if (typeof list === "string") {
        list = parseSpec(list);
      }
      // console.log(this.pageShareItem.imageList, "this.pageShareItem.imageList");
      const first = Array.isArray(list) ? list[0] : "";

      if (!first) return "";
      const path =
        typeof first === "string" ? first.replace(/\/uploads\//g, "") : "";
      // console.log("path", path);

      return path ? `${path}` : "";
    },
    pageSharePriceText() {
      if (!this.pageShareItem) return "";
      const p = this.pageShareItem.displayPrice || this.pageShareItem.price;
      if (p && typeof p === "object" && p.price != null)
        return String(p.price).trim();
      if (typeof p === "string") return p.trim();
      return "";
    },
    shopActionMenuOptions() {
      const options = [{ text: "分享店铺" }];
      if (this.markContent) {
        options.push({ text: "取消关注", color: "#e53e30" });
      }
      return options;
    },
    // navbar内容区高度，小程序为了美观，设置于胶囊高度相等，其他端可以看情况自定义
    navbarContentHeight() {
      return this.capsuleHeight;
    },
    categorySheetStyle() {
      // 风格1/风格2统一大尺寸：只要测量过高度就对两种风格生效，切换不再缩放弹窗
      if (!this.categorySheetExpandedHeight) return {};
      const height = `${this.categorySheetExpandedHeight}px`;
      // 微信小程序对动态样式字符串的更新更稳定，避免切换风格后高度未刷新。
      return `height:${height};max-height:${height};`;
    },
    previewMaskTop() {
      const base =
        Number(this.statusBarHeight || 0) + Number(this.navbarNavbarHeight || 0);
      const padding = Number(this.navbarPaddingY || 0) * 2;
      return Math.max(0, Math.round(base + padding));
    },
    isVisitingOtherShop() {
      if (this.anonymousShareShopMode) return true;
      if (!this.userId || !this.currentUserId) return false;
      return String(this.userId) !== String(this.currentUserId);
    },
    showShopEmptyState() {
      return this.activeTab === "product"
        && !this.isLoading
        && this.shopStyleReady
        && this.dataInitialized
        && (!Array.isArray(this.dynamicList) || this.dynamicList.length === 0);
    },
    shopStyleReady() {
      if (this.isOwner) {
        if (this.currentStyle) return true;
        try {
          const tid = String(
            uni.getStorageSync("shop_home_template") || ""
          ).trim();
          if (tid === "brand" || tid === "taobao" || tid === "meituan") {
            return true;
          }
        } catch (e) {
          /* ignore */
        }
        return this.shopStyleResolved || this.shopStyleFallbackReady;
      }
      if (this.getGuestTempStyle()) return true;
      if (this.shopStyleResolved || this.shopStyleFallbackReady) return true;
      // 冷启动无缓存时，商品列表数据已就绪但店铺 theme 尚未返回（最长会等 3s 超时）。
      // 此时直接用默认瀑布流把商品种出来，避免整页被风格判定卡住白屏；theme 返回后会自动切换。
      if (this.dataInitialized && Array.isArray(this.dynamicList) && this.dynamicList.length > 0) {
        return true;
      }
      return false;
    },
    showShopStyleLoading() {
      return this.activeTab === "product" && !this.shopStyleReady;
    },
    /**
     * 商品区"加载中"提示是否展示。
     *
     * 旧逻辑是 (isLoading || backfillSilent || pinnedLoading) 一律展示，导致：
     * 1) 首屏之后"撑满一屏"的后台补拉是每次进店都会跑的串行翻页循环，期间一直挂着"加载中"；
     * 2) 每次进店都要请求 /pinned，即使本地已有置顶快照也会先亮一次"加载中"。
     * 结果就是列表其实已经有内容了，用户仍要盯着 1~2s 的"加载中"。
     * 现在收敛为：已有内容时只有"用户主动翻页"才提示，后台补拉/静默刷新都不再顶替列表。
     */
    showProductListLoading() {
      if (this.activeTab !== "product") return false;
      const hasContent = Array.isArray(this.dynamicList) && this.dynamicList.length > 0;
      // 后台补拉（撑满一屏/本地快照后的静默刷新）只在还没有内容时才需要提示
      if (this.backfillSilent) return !hasContent;
      if (this.isLoading) {
        if (!hasContent) return true;
        // 已有内容：仅用户主动翻页保留提示，口径重取/快照刷新均静默
        return this.productListLoadingMode === "loadMore";
      }
      if (this.pinnedLoading) {
        const hasPinned = Array.isArray(this.pinnedProducts) && this.pinnedProducts.length > 0;
        return !hasContent && !hasPinned;
      }
      return false;
    },
    hasActiveProductFilter() {
      return !!(
        this.activeDateFilterLabel ||
        this.activeSourceFilterLabel ||
        this.activeCategoryFilterLabel || Object.keys(contentFilterParams(this.hiddenSettings2)).length > 0
      );
    },
    productFilterIconSrc() {
      return this.hasActiveProductFilter
        ? "/static/icons/filter-active.png"
        : "/static/icons/filter-gray.png";
    },
    activeDateFilterLabel() {
      const startTime = this.searchForm && this.searchForm.startTime
        ? String(this.searchForm.startTime).trim()
        : "";
      const endTime = this.searchForm && this.searchForm.endTime
        ? String(this.searchForm.endTime).trim()
        : "";
      if (startTime && endTime) {
        return startTime === endTime ? startTime : `${startTime} 至 ${endTime}`;
      }
      if (startTime) return `${startTime} 起`;
      if (endTime) return `${endTime} 前`;
      return "";
    },
    activeSourceFilterLabel() {
      const list = this.searchForm && Array.isArray(this.searchForm.sourceList)
        ? this.searchForm.sourceList
        : [];
      if (!list.length) return "";
      if (list.length === 1) {
        const item = list[0] || {};
        return item.nickname || item.name || "来源";
      }
      return `来源 ${list.length}`;
    },
    activeCategoryFilterLabel() {
      const list = this.searchForm && Array.isArray(this.searchForm.categoryList)
        ? this.searchForm.categoryList
        : [];
      if (!list.length) return "";
      if (list.length === 1) {
        const item = list[0] || {};
        return item.categoryName || item.name || "标签";
      }
      return `标签 ${list.length}`;
    },
    shareStats() {
      return {
        newCount: this.pushStatus
          ? this.pushStatus.totalDynamicCount || 0
          : 0,
        hotCount: this.shopVisitCount || 0,
      };
    },
    shareProductImages() {
      // 卡片素材以页面已加载商品为准（置顶区在前，其后是列表顺序），保证"看到的商品"和卡片一致；
      // 远程「最近上新图」只做补位——它按 createTime 排序、不过滤置顶/删除，与店铺列表口径不同，
      // 直接当主素材会让置顶商品、刚编辑过的商品从卡片里消失。
      const remote = Array.isArray(this.shareProductImagesRemote)
        ? this.shareProductImagesRemote
        : [];
      const pageProducts = this.getShareCoverPageProducts();
      const parseMediaList = (value) => {
        if (!value) return [];
        if (Array.isArray(value)) return value;
        try {
          const parsed = typeof value === "string" ? parseSpec(value) : value;
          return Array.isArray(parsed) ? parsed : [];
        } catch (e) {
          return [];
        }
      };
      const toDisplayUrl = (v) => {
        if (!v) return "";
        const raw = String(v).trim();
        if (/^https?:\/\//i.test(raw)) return raw;
        if (raw.startsWith("/static/")) return raw;
        let path = raw;
        path = path.replace(/^\/api\/files\//i, "");
        path = path.replace(/^api\/files\//i, "");
        path = path.replace(/^\/files\//i, "");
        path = path.replace(/^files\//i, "");
        path = path.replace(/^\/uploads\//i, "");
        path = path.replace(/^uploads\//i, "");
        path = path.replace(/^\/+/, "");
        return `${uploadUrl}${path}`;
      };

      // 检查URL是否为视频
      const isVideoUrl = (url) => {
        if (!url) return false;
        const u = String(url).toLowerCase();
        return u.endsWith('.mp4') || u.endsWith('.mov') || u.endsWith('.avi') || u.includes('/video/');
      };
      // 媒体可能是字符串，也可能是 { fileUrl } 对象，统一取出地址（否则会拼出 [object Object]）
      const pickMediaUrl = (media) => {
        if (!media) return "";
        if (typeof media === "string") return media;
        return media.fileUrl || media.filePath || media.url || media.path || media.src || media.imageUrl || "";
      };
      const getFirstMedia = (item) => {
        if (!item) return "";
        const direct = pickMediaUrl(item.image || item.imageUrl || item.pic || item.cover || item.mainImage || item.mainImageUrl || item.coverUrl || item.thumbUrl);
        if (direct) return direct;
        const list = parseMediaList(item.imageList || item.image_List || item.images || item.imageUrls || item.picUrls || item.detailList);
        return list.map(pickMediaUrl).find(Boolean) || "";
      };

      const pageImages = pageProducts
        .map((item) => {
          const img = getFirstMedia(item);
          if (!img) return "";

          // 如果是视频URL，使用视频封面图替代
          if (isVideoUrl(img)) {
            const raw = String(img).trim();
            if (raw.includes('/api/files/')) {
              return raw.replace(/\.(mp4|mov|avi|wmv|m4v)$/i, '.jpeg');
            }
            // 远程视频：使用 imageList 中紧跟视频URL的封面地址
            try {
              const list = parseMediaList(item.imageList || item.image_List || item.images || item.detailList);
              const idx = list.indexOf(img);
              if (idx !== -1 && idx + 1 < list.length) {
                return toDisplayUrl(pickMediaUrl(list[idx + 1]));
              }
            } catch (e) { }
          }
          return img;
        })
        .map((img) => toDisplayUrl(img))
        .filter((img) => img);

      // 页面素材在前，远程最近上新图补齐空缺（同一张不重复），最多 6 张候选
      const images = [];
      pageImages.concat(remote).forEach((img) => {
        if (images.length < 6 && images.indexOf(img) < 0) images.push(img);
      });
      return images;
    },
    getSignTextIsEmpty() {


      // 步骤1：判断是否为字符串类型（避免 undefined/null/数字等干扰）
      if (typeof this.displaySignatureText !== 'string') {
        return false; // 非字符串，直接返回 false
      }

      // 步骤2：去除所有空白字符（空格、换行、制表符等）
      const trimmedText = this.displaySignatureText.trim();

      // 步骤3：判断去除空白后是否为空
      return trimmedText === '';
    },
    displaySignatureText() {
      // shopHome.shopDesc 即使来自缓存也是店铺签名的权威值，可用于首帧显示；
      // userInfo.memo 仍需等本次店铺请求确认没有 shopDesc 后才能作为兜底。
      const shopDesc =
        this.shopHome && this.shopHome.shopDesc
          ? String(this.shopHome.shopDesc).trim()
          : "";
      if (shopDesc) return shopDesc;
      if (!this.signatureShopSourceResolved) return "";
      if (!this.signatureUserSourceResolved) return "";
      const fallbackShopDesc =
        this.userInfo && this.userInfo.shopDesc
          ? String(this.userInfo.shopDesc).trim()
          : "";
      if (fallbackShopDesc) return fallbackShopDesc;
      const memo =
        this.userInfo && this.userInfo.memo
          ? String(this.userInfo.memo).trim()
          : "";
      return memo;
    },
    signatureDisplayReady() {
      const shopDesc =
        this.shopHome && this.shopHome.shopDesc
          ? String(this.shopHome.shopDesc).trim()
          : "";
      if (shopDesc) return true;
      if (!this.signatureShopSourceResolved) return false;
      // 店铺接口已有签名时立即展示；没有时继续等待用户资料，避免 memo 提前闪现。
      return this.signatureUserSourceResolved;
    },
    // ===== 一键换肤：仅当 skinConfig.templateKey 命中显示表时生效 =====
    effectiveSkinKey() {
      if (this.storefrontMode) return "";
      const cfg = this.skinConfig;
      if (!cfg || !cfg.templateKey) return "";
      return findSkinDisplayStyle(cfg.templateKey) ? cfg.templateKey : "";
    },
    skinColors() {
      return this.effectiveSkinKey
        ? findSkinDisplayStyle(this.effectiveSkinKey)
        : null;
    },
    // 以 CSS 变量挂到根容器，向 brand-mall / ShopDecorateView 各表面级联。
    // 注意：mp-weixin 的 :style 对象绑定对 `--` 自定义属性键无法序列化（会得到 [object Object]），
    // 故这里返回拼接好的样式字符串，直接落到 style 属性上，微信端才能正确解析自定义属性。
    skinStyleVars() {
      const c = this.skinColors;
      if (!c) return "";
      const pairs = [
        ["--skin-page-bg", c.pageBg],
        ["--skin-header-bg", c.headerBg],
        ["--skin-card-bg", c.cardBg],
        ["--skin-text", c.text],
        ["--skin-primary", c.primary],
        ["--skin-secondary", c.secondary],
        ["--skin-accent", c.accent],
        ["--skin-announcement-bg", c.announcementBg],
        ["--skin-announcement-text", c.announcementText],
        ["--skin-nav-label", c.navLabelColor],
        ["--skin-module-title", c.moduleTitleColor],
        ["--skin-tabbar-text", c.tabBarText],
        ["--skin-button-bg", c.buttonBg],
        ["--skin-button-text", c.buttonText],
      ];
      return pairs
        .filter((p) => !!p[1])
        .map((p) => `${p[0]}:${p[1]}`)
        .join(";");
    },
    shopTheme() {
      const rawFromShop =
        this.shopHome && this.shopHome.theme
          ? String(this.shopHome.theme).trim()
          : "";
      const rawFromUser =
        this.userInfo && this.userInfo.theme
          ? String(this.userInfo.theme).trim()
          : "";
      const raw = rawFromShop || rawFromUser;

      const theme = {
        base: "default",
        type: "multi",
        color: "",
        style: "",
      };
      if (!raw) return theme;

      const isHexColor = (v) =>
        /^#([0-9a-f]{3}|[0-9a-f]{6}|[0-9a-f]{8})$/i.test(v);

      if (raw.includes("|")) {
        const parts = raw.split("|");
        const base = parts[0] ? parts[0].trim() : "default";
        const type =
          parts[1] && (parts[1] === "single" || parts[1] === "multi")
            ? parts[1]
            : "multi";
        const color = parts[2] ? parts[2].trim() : "";
        const style = parts[3] ? parts[3].trim() : "";
        return {
          base: base || "default",
          type,
          color: isHexColor(color) ? color : "",
          style,
        };
      }

      if (raw === "single" || raw === "multi") {
        theme.type = raw;
        return theme;
      }
      if (isHexColor(raw)) {
        theme.color = raw;
        return theme;
      }
      theme.base = raw;
      return theme;
    },
    shopSignboardStyle() {
      const style =
        this.shopTheme && this.shopTheme.style
          ? String(this.shopTheme.style).trim()
          : "";
      if (style) return style;
      // 商城风格和瀑布流风格使用相同的招牌样式，不根据模板改变
      return "default";
    },
    /** ShopDecorateView 组件所需招牌数据（服务端装修配置优先，未加载时回退 shopTheme / 背景图映射） */
    decorateSignBoard() {
      if (this.decorateServerSignBoard) {
        return this.decorateServerSignBoard;
      }
      return {
        style: this.shopSignboardStyle,
        bgFilePath: this.headerBackgroundUrl,
        productItems: [],
      };
    },
    /** ShopDecorateView 组件所需用户信息（复用页头现有头像/昵称/统计口径） */
    decorateViewUserInfo() {
      return {
        ...(this.userInfo || {}),
        avatarUrl: this.headerOwnerAvatar,
        nickname: this.headerOwnerNickname,
        pushStatus: this.pushStatus,
        shopVisitCount: this.shopVisitCount,
      };
    },
    /** 极简风格：顶部为白色背景，导航栏初始即用深色配色（按钮/图标不再用白色） */
    isMinimalNavbarStyle() {
      return this.decorateSignBoard.style === "minimal";
    },
    /** header-actions 插槽图标颜色：经典/极简/全屏风格插槽位于白色卡片上，
     *  白色图标与卡片同色隐形，改用 nav 同款深色；default/default2 背景为招牌图片/渐变，保持白色 */
    headerActionIconColor() {
      const style = this.decorateSignBoard && this.decorateSignBoard.style;
      const onWhiteCard = style === "classic" || style === "minimal" || style === "fullscreen";
      return onWhiteCard ? "rgb(33, 33, 33)" : "#ffffff";
    },
    isShowingShopDesc() {
      const shopDesc =
        this.shopHome && this.shopHome.shopDesc
          ? String(this.shopHome.shopDesc).trim()
          : "";
      if (shopDesc) return true;
      const fallbackShopDesc =
        this.userInfo && this.userInfo.shopDesc
          ? String(this.userInfo.shopDesc).trim()
          : "";
      return !!fallbackShopDesc;
    },
    signatureTypeClass() {
      if (!this.isShowingShopDesc) return "";
      return this.shopTheme && this.shopTheme.type ? this.shopTheme.type : "";
    },
    signatureColorStyle() {
      if (!this.isShowingShopDesc) return "";
      const color =
        this.shopTheme && this.shopTheme.color ? this.shopTheme.color : "";
      if (!color) return "";
      return `color: ${color};`;
    },
    /** 用户基础信息是否已就绪（昵称或头像任一有值即可隐藏骨架屏） */
    userInfoReady() {
      if (!this.userInfo) return false;
      return !!(this.userInfo.nickname || this.userInfo.avatarName || this.userInfo.userAvatar);
    },
    headerOwnerAvatar() {
      // 真实头像优先（userInfo → shopHome），无条件时才回退到默认头像，
      // 避免分享访客首帧/微信端头像字段尚未返回时头像区域空白；真实头像返回后自动覆盖。
      const actualAvatar = this.resolveAvatarUrl(this.userInfo) || this.resolveAvatarUrl(this.shopHome);
      return actualAvatar || this.getDefaultAvatar();
    },
    /**
     * 是否存在"真实"店主头像。
     * 只有真图才叠加在常驻的默认头像之上淡入，避免无真图时在同一位置重复渲染两张默认图。
     */
    hasRealOwnerAvatar() {
      return !!(this.resolveAvatarUrl(this.userInfo) || this.resolveAvatarUrl(this.shopHome));
    },
    currentUserProfileAvatar() {
      if (this.currentUserProfile && this.currentUserProfile.avatarUrl) {
        return this.currentUserProfile.avatarUrl;
      }
      return "";
    },
    headerOwnerNickname() {
      return (this.userInfo && this.userInfo.nickname)
        || (this.shopHome && (this.shopHome.ownerNickname || this.shopHome.shopName))
        || "店铺";
    },
    /** 店铺主页数据是否已就绪（shopHome 有值即可隐藏背景/签名骨架屏） */
    shopHomeReady() {
      return !!this.shopHome;
    },
    /**
     * 独立背景图接口可直接作为 image src。
     * Vue 会与店铺头部、商品列表等请求并行加载，不需要先 await 接口结果。
     */
    shopBackgroundEndpointUrl() {
      if (this.isDecoratePreview) return "";
      const apiBase = String(baseURL || "").replace(/\/+$/, "");
      if (!apiBase) return "";

      const shopLink = this.getEffectiveShareShopLink();
      if (shopLink && (this.fromShare || !this.userId)) {
        return `${apiBase}/files/shop-background/link/${encodeURIComponent(shopLink)}`;
      }
      const ownerUserId = this.userId || (this.shopHeader && this.shopHeader.ownerUserId);
      if (!ownerUserId) return "";
      return `${apiBase}/files/shop-background/user/${encodeURIComponent(ownerUserId)}`;
    },
    headerBackgroundOriginalUrl() {
      const bannerList =
        this.shopHome && Array.isArray(this.shopHome.banner)
          ? this.shopHome.banner
          : [];
      const banner = bannerList.length > 0 ? bannerList[0] : "";
      const headerFallback =
        this.shopHeader && this.shopHeader.backgroundUrl
          ? this.shopHeader.backgroundUrl
          : "";
      const url = this.toDisplayUrl(banner || headerFallback);
      if (url) return url;
      // 没有设置招牌图时恢复使用原店铺默认背景图。
      return "https://qaw.wwyxc.xyz/api/files/images/public/backgroundBg.jpg";
    },
    headerBackgroundUrl() {
      const originalUrl = this.headerBackgroundOriginalUrl;
      if (!this.headerBackgroundUseOriginal && this.shopBackgroundEndpointUrl) {
        return this.shopBackgroundEndpointUrl;
      }
      if (!originalUrl || this.headerBackgroundUseOriginal) return originalUrl;
      const headerOriginal =
        this.shopHeader && this.shopHeader.backgroundUrl
          ? this.toDisplayUrl(this.shopHeader.backgroundUrl)
          : "";
      const headerThumbnail =
        this.shopHeader && this.shopHeader.backgroundThumbnailUrl
          ? this.toDisplayUrl(this.shopHeader.backgroundThumbnailUrl)
          : "";
      if (
        headerThumbnail &&
        headerThumbnail !== headerOriginal &&
        headerOriginal === originalUrl
      ) {
        return headerThumbnail;
      }
      return this.getHeaderThumbnailUrl(originalUrl);
    },
    /** 店铺主题含淘宝模板 code 时，全端统一用商城栅格骨架 */
    effectiveCurrentStyle() {
      // 访客优先使用临时选择的风格
      if (!this.isOwner) {
        const tempStyle = this.getGuestTempStyle();
        if (tempStyle) {
          return tempStyle;
        }
      }

      const mallBases = {
        tb_default: true,
        tb_brand: true,
        tb_catgrid: true,
        tb_sidebar: true,
        brand: true,
        taobao: true,
        meituan: true,
      };
      const segFromThemeStr = (raw) => {
        if (raw == null || typeof raw !== "string") return "";
        const t = raw.trim();
        if (!t) return "";
        return t.includes("|") ? t.split("|")[0].trim() : t;
      };
      // 装修预览：以本地预览包为准，避免 shopHome 尚未合并或 API theme 非 tb_* 时退回 waterfall，导致 Product 里 isMallStyle=false、导航不渲染
      if (this.isDecoratePreview && this.isOwner) {
        if (
          this.decoratePreviewNav &&
          Array.isArray(this.decoratePreviewNav.items) &&
          this.decoratePreviewNav.items.length > 0
        ) {
          return "shoujihao";
        }
        try {
          const preview = uni.getStorageSync(DECORATE_PREVIEW_KEY);
          if (preview && typeof preview === "object" && preview.theme) {
            const seg = segFromThemeStr(String(preview.theme));
            if (seg && mallBases[seg]) return "shoujihao";
          }
        } catch (e) {
          /* ignore */
        }
      }
      // 店主本地已选风格优先，避免切出档口时仍被 shopHome.theme 卡住
      if (this.isOwner && this.currentStyle) {
        return this.currentStyle;
      }
      // 档口批发主题（shopLink 档口选项 / 店内切换写入 theme=stall|dangkou）：店主与访客统一命中档口分支
      const themeBaseStall = this.shopTheme.base;
      if (themeBaseStall === "stall" || themeBaseStall === "dangkou") {
        return "stall";
      }
      // 店主在入口选的模板写在本机 shop_home_template；接口 theme 可能滞后为 default/taobao，导致进店非商城壳、品牌配置被 hideTopSignature 挡掉
      if (this.isOwner) {
        try {
          const tid = String(
            uni.getStorageSync("shop_home_template") || ""
          ).trim();
          if (tid === "brand" || tid === "taobao" || tid === "meituan") {
            return "shoujihao";
          }
        } catch (e) {
          /* ignore */
        }
      }
      const b = this.shopTheme.base;
      if (b === "three-grid-a" || b === "three-grid-b" || b === "two-grid" || b === "two-fold") return b;
      if (b && mallBases[b]) {
        return "shoujihao";
      }
      if (b === "moments") {
        return "moments";
      }
      if (b === "list" || b === "style4") {
        return "list";
      }
      if (b === "stall" || b === "dangkou") {
        return "stall";
      }
      return this.currentStyle || "waterfall";
    },
    /** 是否风格4（列表式展示）：管理端配置的每页条数只对它生效 */
    isListStyleActive() {
      const style = this.effectiveCurrentStyle;
      return style === "list" || style === "style4";
    },
    taobaoMallLayout() {
      // 访客临时选择的风格映射
      if (!this.isOwner) {
        const tempStyle = this.getGuestTempStyle();
        if (tempStyle === 'shoujihao') {
          return 'default';
        } else if (tempStyle === 'waterfall') {
          // 瀑布流不需要商城布局
          return 'default';
        }
      }

      const map = {
        tb_default: "default",
        tb_brand: "brand",
        tb_catgrid: "catgrid",
        tb_sidebar: "sidebar",
        brand: "brand",
        taobao: "catgrid",
        meituan: "default",
      };
      try {
        if (this.isOwner) {
          const tid = String(
            uni.getStorageSync("shop_home_template") || ""
          ).trim();
          if (tid === "meituan") return "default";
          if (tid === "brand") return "brand";
          if (tid === "taobao") return "catgrid";
        }
      } catch (e) {
        /* ignore */
      }
      const b = this.shopTheme.base;
      return map[b] || "default";
    },
    shopBannerUrlsForMall() {
      const list =
        this.shopHome && Array.isArray(this.shopHome.banner)
          ? this.shopHome.banner
          : [];
      // 淘宝默认骨架（tb_default）：招牌图落在 shop.banner[0]，只作头部背景，不在公告下方再铺一块「轮播」
      const skipBannerAsMallCarousel = this.taobaoMallLayout === "default";
      let mapped = skipBannerAsMallCarousel
        ? []
        : list.map((u) => this.toDisplayUrl(u)).filter(Boolean);
      /* 装修预览：banner 与 toDisplayUrl 异常为空时，直接从轮播项取图（含本地临时路径） */
      if (
        !mapped.length &&
        this.isDecoratePreview &&
        this.isOwner &&
        this.decoratePreviewCarousel &&
        Array.isArray(this.decoratePreviewCarousel.items)
      ) {
        mapped = this.decoratePreviewCarousel.items
          .map((x) => {
            if (!x || x.image == null) return "";
            return this.toDisplayUrl(String(x.image).trim());
          })
          .filter(Boolean);
      }
      return mapped;
    },
    hideTopSignatureForBrandMall() {
      // 商城风格也显示公告栏，保持和瀑布流一致
      return false;
    },
    shopAnnouncementForBrandMall() {
      const a =
        this.shopHome && this.shopHome.shopDesc
          ? String(this.shopHome.shopDesc).trim()
          : "";
      if (a) return a;
      const b =
        this.userInfo && this.userInfo.shopDesc
          ? String(this.userInfo.shopDesc).trim()
          : "";
      return b || "";
    },
    /** 品牌/淘宝店铺中间模块顺序，与装修页 homeModuleOrder 一致（预览读 DECORATE_PREVIEW_KEY） */
    mallHomeModuleOrder() {
      let tid = "default";
      try {
        tid =
          String(uni.getStorageSync("shop_home_template") || "default").trim() ||
          "default";
      } catch (e) {
        /* ignore */
      }
      if (this.isDecoratePreview && this.isOwner) {
        try {
          let preview = uni.getStorageSync(DECORATE_PREVIEW_KEY);
          if (typeof preview === "string") {
            try {
              preview = JSON.parse(preview);
            } catch (e) {
              preview = null;
            }
          }
          if (
            preview &&
            typeof preview === "object" &&
            preview.homeModuleOrder
          ) {
            return normalizeMallHomeModuleOrder(
              preview.homeModuleOrder,
              tid
            );
          }
        } catch (e) {
          /* ignore */
        }
      }
      if (this.isOwner) {
        try {
          const map = uni.getStorageSync("shop_template_configs_v1") || {};
          const cfg = map[tid];
          if (
            cfg &&
            Array.isArray(cfg.homeModuleOrder) &&
            cfg.homeModuleOrder.length
          ) {
            return normalizeMallHomeModuleOrder(cfg.homeModuleOrder, tid);
          }
        } catch (e) {
          /* ignore */
        }
      }
      return defaultMallHomeModuleOrder(tid);
    },
    brandMallAnnouncementTypeClass() {
      const t = this.shopTheme && this.shopTheme.type;
      return t === "multi" ? "multi" : "single";
    },
    brandMallNavItems() {
      if (this.isDecoratePreview && this.isOwner && this.decoratePreviewNav) {
        const items = this.decoratePreviewNav.items;
        return Array.isArray(items) ? items : [];
      }
      if (!this.isOwner) return [];
      try {
        const tid = uni.getStorageSync("shop_home_template") || "default";
        const map = uni.getStorageSync("shop_template_configs_v1") || {};
        if (tid === "taobao") {
          const cfg = map.taobao;
          if (cfg && cfg.navConfig && Array.isArray(cfg.navConfig.items)) {
            return cfg.navConfig.items;
          }
          return [];
        }
        if (tid !== "brand") return [];
        if (this.effectiveCurrentStyle !== "shoujihao") return [];
        const cfg = map.brand;
        if (cfg && cfg.navConfig && Array.isArray(cfg.navConfig.items)) {
          return cfg.navConfig.items;
        }
      } catch (e) {
        /* ignore */
      }
      return [];
    },
    brandMallNavCols() {
      if (
        this.isDecoratePreview &&
        this.isOwner &&
        this.decoratePreviewNav &&
        this.decoratePreviewNav.colsPerRow != null
      ) {
        const n = Number(this.decoratePreviewNav.colsPerRow);
        return n === 5 ? 5 : 4;
      }
      if (!this.isOwner) return 4;
      try {
        const tid = uni.getStorageSync("shop_home_template") || "default";
        const map = uni.getStorageSync("shop_template_configs_v1") || {};
        if (tid === "taobao") {
          const cfg = map.taobao;
          if (cfg && cfg.navConfig && cfg.navConfig.colsPerRow != null) {
            const n = Number(cfg.navConfig.colsPerRow);
            return n === 5 ? 5 : 4;
          }
          return 5;
        }
        if (tid !== "brand") return 4;
        if (this.effectiveCurrentStyle !== "shoujihao") return 4;
        const cfg = map.brand;
        if (cfg && cfg.navConfig && cfg.navConfig.colsPerRow != null) {
          const n = Number(cfg.navConfig.colsPerRow);
          return n === 5 ? 5 : 4;
        }
      } catch (e) {
        /* ignore */
      }
      return 4;
    },
    brandMallCarouselConfig() {
      if (this.isDecoratePreview && this.isOwner) {
        // 默认骨架：不展示内容区轮播
        if (this.taobaoMallLayout === "default") return null;
        const car = this.decoratePreviewCarousel;
        if (!car || !Array.isArray(car.items)) return null;
        // 淘宝 theme=taobao 常为 catgrid，但装修页未必配置轮播模块；无有效图时勿下发配置，避免 Product 退回用 banner 铺 swiper
        const real = car.items.filter(
          (it) => it && String(it.image || "").trim() !== ""
        );
        if (!real.length) return null;
        const ls = car.layoutStyle;
        return {
          layoutStyle:
            ls === "small" || ls === "medium" || ls === "large" ? ls : "large",
          moduleTitle:
            typeof car.moduleTitle === "string" ? car.moduleTitle : "",
          visibility:
            typeof car.visibility === "string" && car.visibility
              ? car.visibility
              : "public_all_fans",
          items: real,
        };
      }
      if (!this.isOwner) return null;
      try {
        const tid = uni.getStorageSync("shop_home_template") || "default";
        const map = uni.getStorageSync("shop_template_configs_v1") || {};
        if (tid === "taobao") {
          if (this.taobaoMallLayout === "default") return null;
          const cfgT = map.taobao;
          const ccT = cfgT && cfgT.carouselConfig;
          if (!ccT || typeof ccT !== "object") return null;
          const realT = (Array.isArray(ccT.items) ? ccT.items : []).filter(
            (it) => it && String(it.image || "").trim() !== ""
          );
          if (!realT.length) return null;
          const lsT = ccT.layoutStyle;
          return {
            layoutStyle:
              lsT === "small" || lsT === "medium" || lsT === "large"
                ? lsT
                : "large",
            moduleTitle:
              typeof ccT.moduleTitle === "string" ? ccT.moduleTitle : "",
            visibility:
              typeof ccT.visibility === "string" && ccT.visibility
                ? ccT.visibility
                : "public_all_fans",
            items: realT,
          };
        }
        if (tid !== "brand") return null;
        if (this.effectiveCurrentStyle !== "shoujihao") return null;
        const cfg = map.brand;
        const cc = cfg && cfg.carouselConfig;
        if (!cc || typeof cc !== "object") return null;
        const ls = cc.layoutStyle;
        return {
          layoutStyle:
            ls === "small" || ls === "medium" || ls === "large" ? ls : "large",
          moduleTitle:
            typeof cc.moduleTitle === "string" ? cc.moduleTitle : "",
          visibility:
            typeof cc.visibility === "string" && cc.visibility
              ? cc.visibility
              : "public_all_fans",
          items: Array.isArray(cc.items) ? cc.items : [],
        };
      } catch (e) {
        return null;
      }
    },
    brandMallNavModuleTitle() {
      if (
        this.isDecoratePreview &&
        this.isOwner &&
        this.decoratePreviewNav &&
        typeof this.decoratePreviewNav.moduleTitle === "string"
      ) {
        return this.decoratePreviewNav.moduleTitle.trim();
      }
      if (!this.isOwner) return "";
      try {
        const tid = uni.getStorageSync("shop_home_template") || "default";
        const map = uni.getStorageSync("shop_template_configs_v1") || {};
        if (tid === "taobao") {
          const cfg = map.taobao;
          if (
            cfg &&
            cfg.navConfig &&
            typeof cfg.navConfig.moduleTitle === "string"
          ) {
            return cfg.navConfig.moduleTitle.trim();
          }
          return "";
        }
        if (tid !== "brand") return "";
        if (this.effectiveCurrentStyle !== "shoujihao") return "";
        const cfg = map.brand;
        if (
          cfg &&
          cfg.navConfig &&
          typeof cfg.navConfig.moduleTitle === "string"
        ) {
          return cfg.navConfig.moduleTitle.trim();
        }
      } catch (e) {
        /* ignore */
      }
      return "";
    },
  },
  watch: {
    categorySheetOpen(open) { this.$emit('page-scroll-lock', !!open); },
    /** 开屏海报数据就绪/水合后尝试展示（coverPath 立即可用，商品图水合后重新触发） */
    splashPosters: {
      handler() {
        this.tryShowSplashPoster();
      },
      immediate: true,
    },
    // 店铺资料（含店主保存的商品排序 productSort）到达/更新后应用排序：店铺页对店主和访客都生效
    shopHome() {
      this.applyShopSortFromProfile();
    },
    marketingInitialReady(ready) {
      if (!ready || this.marketingInitialRendered) return;
      this.marketingInitialRendered = true;
      if (this.effectiveCurrentStyle === 'stall') return;
      this.$nextTick(() => this.backfillProductListUntilScrollable("marketing-ready")
        .catch(error => console.warn("[backfill] 营销数据就绪后补拉失败:", error)));
    },
    marketingPriceRequestKey: {immediate:true,handler(){this.loadMarketingPrices();}},
    // 极简风格切入/切出（装修数据异步加载、装修保存返回）时，刷新导航栏配色
    isMinimalNavbarStyle() {
      this._lastNavbarProgressStep = null;
      this.updateNavbarByScroll(this._pendingNavbarScrollTop || 0);
    },
    // 风格切进/切出风格4（列表式）时同步普通列表每页条数
    isListStyleActive(nextActive, previousActive) {
      this.applyShopListNormalPageSize();
      // 风格4 的口径（excludePinned + 管理端每页条数）只在它生效时加到请求上。风格解析常常
      // 晚于首屏商品请求（登录后首次进店本地没有 shop_current_style_/theme 缓存，要等
      // /user/preview-style 或 shopHome 返回），首屏数据会一直停在非列表式口径，表现为
      // "首次进入商品列表不对、刷新才正常"。故口径变化后按新口径重取第一页。
      if (nextActive !== previousActive) {
        this.reloadProductListForStyleScope();
      }
    },
    headerOwnerAvatar(nextAvatar, previousAvatar) {
      if (nextAvatar !== previousAvatar) {
        this.headerAvatarLoaded = false;
      }
    },
    headerBackgroundOriginalUrl() {
      this.headerBackgroundUseOriginal = false;
    },
    headerBackgroundUrl() {
      this.headerBgLoaded = false;
    },
    shopStyleReady(ready) {
      if (ready) {
        this.scheduleProductListFallback("shop-style-ready");
      }
    },
    // 离开档口分支时还原档口内搜索词，避免残留 keyword 影响其他展示方式
    effectiveCurrentStyle(nextStyle, previousStyle) {
      if (previousStyle === "stall" && nextStyle !== "stall") {
        this.resetStallKeywordFilter();
      }
      // 切换风格后同样可能撑不满一屏（合并图行尤其明显），补拉以保证可继续滚动加载
      if (previousStyle && nextStyle !== previousStyle) {
        scheduleShopPageTask(this, () => this.backfillProductListUntilScrollable("style-change"), 200);
      }
    },
  },
  // onLoad(query) {
  // 	if (query.userId) {
  // 		// 传递的id 是 用户的id，访问其他用户店铺
  // 		this.userId = query.userId;
  // 		// 是否关注了该用户
  // 		this.markFlag(this.userId)
  // 	} else {
  // 		// 没有传递userId，访问自己的店铺
  // 		this.userId = this.currentUserId;
  // 	}

  // 	console.log('[店铺页面] 访问用户ID:', this.userId, '当前用户ID:', this.currentUserId);

  // 	// 获取用户信息
  // 	this.info();
  // },
  // onShow() {
  // 	// 获取商量列表
  // 	this.shopList()
  // 	this.shopcategory()
  // 	this.checkPushStatus()
  // },
  /**
   * 需求（2026-10）「访问外链店铺，页面标题来回闪烁」的落地修复之一。
   *
   * uni-h5 会在**页面组件 created 阶段**执行 `document.title = navigationBar.titleText`
   * （＝pages.json 里的页面名，2026-10 已由「我的商铺」改为「店铺」），这一步发生在本组件任何生命周期之前，
   * 所以只能在 created 里第一时间把它撤掉：店铺链接进店时先置空，
   * 由 applyH5LinkMeta() 在店铺数据回来后写入真正的链接标题。
   *
   * 只有 H5 + 店铺链接入口才动手；店主看自己店铺（fromShare=false）保持原有标题行为。
   */
  created() {
    // #ifdef H5
    try {
      const href = String((window.location && window.location.href) || "");
      const isShareEntry = /[?&#]shopLink=/.test(href) || this.isH5ShopShortLinkEntry();
      if (!isShareEntry) return;
      this._h5ShopEntryTitleLocked = true;
      // 2026-10-29 补充：记住"店铺页该显示的标题"，供 onShow 重新接管时回填
      // （离开店铺页去内页时守卫要释放，回来时必须把标题补回来，见 relockShopEntryTitle）
      this._h5ShopEntryDesiredTitle = "";
      // 接管 document.title：此时 uni 刚在 created 阶段写入过 pages.json 的页面名（「店铺」），
      // 先清空，再锁定——之后 uni 在路由 afterEach 里的重写会被守卫丢弃，
      // 直到 applyH5LinkMeta 写入真正的链接标题。
      lockDocumentTitle("");
    } catch (e) { /* 标题处理失败不影响页面 */ }
    // #endif
  },
  beforeDestroy() {
    this._shopPageDisposed = true;
    // #ifdef APP-PLUS
    this.exitAndroidTransparentNavigationBar();
    // #endif
    stopShopPageTasks(this);
    // #ifdef H5
    // 离开店铺页必须释放标题守卫，否则其它页面（总站首页/商城页）的标题就再也改不动了
    if (this._h5ShopEntryTitleLocked) {
      try {
        unlockDocumentTitle();
      } catch (e) { /* ignore */ }
      this._h5ShopEntryTitleLocked = false;
    }
    // #endif
  },
  onHeaderBgLoad() {
    this.headerBgLoaded = true;
  },
  async onPullDownRefresh() {
    return this.refreshShopPage();
  },
  /*  onReachBottom() {
     this.onScrollToLower()
   }, */
  async onLoad(query) {
    this._shopPageDisposed = false;
    this.skinConfig = null;
    this._skinConfigLoadedFor = '';
    this._skinConfigRequest = (this._skinConfigRequest || 0) + 1;
    this._skinDecorationRevision = this.storefrontMode ? 0 : Number(uni.getStorageSync(SHOP_DECORATION_SAVED_FLAG) || 0);
    query = query || {};
    // 单次搬家完成后进店直接查询商品，避免先展示搬家前的本地快照。
    this.skipProductListCache = query.fromSingleMove === "1";
    this._perfStartAt = Date.now();
    // #ifdef H5
    // 提前与图片/接口所在域名建立连接：头像与招牌图都走 uploadUrl(=API域名/files/)，
    // 真机上可省掉一次 DNS + TLS 握手，缩短"头像出现"的时间。
    // 必须放在首个 await 之前，否则握手时机被推迟，优化失效。
    try {
      const preconnectSource = String(uploadUrl || baseURL || "");
      if (/^https?:\/\//i.test(preconnectSource) && typeof document !== "undefined") {
        const preconnectOrigin = new URL(preconnectSource).origin;
        const preconnectId = `preconnect-${preconnectOrigin}`;
        if (!document.getElementById(preconnectId)) {
          const preconnectLink = document.createElement("link");
          preconnectLink.id = preconnectId;
          preconnectLink.rel = "preconnect";
          preconnectLink.href = preconnectOrigin;
          preconnectLink.crossOrigin = "anonymous";
          document.head.appendChild(preconnectLink);
        }
      }
    } catch (e) { /* ignore */ }
    try {
      const loc = typeof window !== "undefined" && window.location ? window.location : null;
      if (loc) {
        const text = `${loc.href || ""}&${loc.hash || ""}&${loc.search || ""}`;
        const shopLinkMatch = text.match(/[?&#]shopLink=([^&#]+)/);
        if (!query.shopLink && shopLinkMatch && shopLinkMatch[1]) {
          query.shopLink = decodeURIComponent(shopLinkMatch[1]);
        }
        if (!query.from && /[?&#]from=share(?:[&#]|$)/.test(text)) {
          query.from = "share";
        }
      }
    } catch (e) {}
    // #endif

    // 预取分享配置（管理端可配），供同步的 onShareAppMessage 使用
    // 注意：本页真正的 onShow 已被注释（见上方 // onShow()），分享配置必须挂在真实生命周期 onLoad 上，
    // 否则从分享链接/冷启动直接进店铺页时配置永远是空的，分享卡片只能拿到兜底封面。
    loadShareConfig((url, params, options) => this.$get(url, params, options));

    // 第一时间重置所有数据状态，防止旧店铺数据残留
    this.dataInitialized = false;
    this.shopStyleResolved = false;
    this.shopStyleFallbackReady = false;
    this.productListRequestedOnce = false;
    this._lastShopListScopeKey = "";
    this._productListWatchdogRetries = 0;
    this._productListFallbackAttempts = 0;
    this.clearProductListFallbackTimer();
    this.clearProductListWatchdogTimer();
    this.userInfo = {};
    this.signatureShopSourceResolved = false;
    this.signatureUserSourceResolved = false;
    this.shopOwnerAvatarResolved = false;
    this.headerAvatarLoaded = false;
    this.shopHome = null;
    // 店铺排序配置的应用记录：切店/重进店要重新按新店铺资料判定
    this._lastShopSortConfig = "";
    // 用户是否在本页手动选过排序：选过之后不再被店铺资料里的（可能过期的）配置拉回去
    this._shopSortUserPicked = false;
    // 切店先还原默认排序，避免首屏请求沿用上一家店铺的排序口径。
    this.currentSortType = "updated";
    this.currentPriceAscending = false;
    this.pushStatus = { totalDynamicCount: null, todayDynamicCount: null };
    this.shopVisitCount = null;
    this.dynamicList = [];
    // 置顶区先清空：切到别的店铺时不能残留上一家店铺的置顶商品，
    // 随后 restoreCachedPinnedProducts() 会用本店铺的本地快照重新铺上（有缓存时）。
    this.pinnedProducts = [];
    this.pinnedPage = 1;
    this.pinnedHasMore = true;
    // 本轮进店还没请求过置顶（供 retryPinnedProductsIfNeeded 判断是否需要补拉）
    this._pinnedRequested = false;
    this.categoryList = [];
    this.categoryListCacheKey = "";
    this.categoryListLoadedAt = 0;
    this.headerBgLoaded = false;
    this.decorateServerSignBoard = null;
    this.decorateModuleList = [];
    this.decorateSplashPoster = null;
    this.showSplashPoster = false;
    this.splashIndex = 0;
    this.splashAutoShown = false;
    this.shopContentVisible = false;
    this.backgroundTasksStarted = false;
    if (this.backgroundTasksWatchdogTimer) {
      clearTimeout(this.backgroundTasksWatchdogTimer);
      this.backgroundTasksWatchdogTimer = null;
    }
    this.shopHeader = null;
    this.shopHeaderLoading = false;
    this.lastShopHomeFetchAt = 0; // 重置节流时间戳，防止 onShow 抢跑后 onLoad 的 loadShopHome 被 1200ms 节流阻断

    // 加载兜底保险：任何异常路径导致店铺风格长时间未解析时，超时强制放行渲染，
    // 避免页面永远停留在"加载中"。正常流程中 loadShopHome 结束时就会自行放行。
    if (this._shopStyleGuardTimer) {
      clearTimeout(this._shopStyleGuardTimer);
    }
    if (!this.storefrontMode) this._shopStyleGuardTimer = setTimeout(() => {
      this._shopStyleGuardTimer = null;
      if (!this.shopStyleResolved && !this.shopStyleFallbackReady) {
        console.warn("[shopStyle] 风格解析超时，放行默认渲染");
        this.shopStyleFallbackReady = true;
      }
      // 原来的 8s 太长：风格没解析出来时商品区整块不渲染，用户看到的就是几秒白屏。
      // loadShopHomeAsync 已有 1.5s 首屏兜底，这里只兜"请求既不成功也不超时"的极端情况。
    }, 2500);

    this.clearGuestTempStyle(); // 清除访客临时风格，确保每次访问时还原

    const hasLoginToken = !!uni.getStorageSync("token");
    // #ifdef H5
    this.isH5Platform = true;
    // #endif

    // 判断是否通过分享链接访问
    this.fromShare = query.from === 'share' || !!query.shopLink;
    if (this.fromShare) {
      const session = initShareShopSession({
        from: 'share',
        userId: query.userId,
        shopUserId: query.shopUserId,
        shopLink: query.shopLink
      });
      this.shareShopLink = (session && session.shopLink) || query.shopLink || "";
      if (this.shareShopLink) {
        try {
          const cached = uni.getStorageSync(`shop_home_data_public_${this.shareShopLink}`);
          const cachedData = cached && cached.data ? cached.data : cached;
          if (cachedData && typeof cachedData === "object") {
            this.shopHome = cachedData;
            this.applyPublicShopOwnerInfo();
            this.shopStyleResolved = true;
          }
        } catch (e) { }
      }
    }

    this.currentUserId = hasLoginToken ? getCurrentUserId() : "";
    this.isDecoratePreview = !this.storefrontMode && String((query && query.decoratePreview) || "") === "1";
    this.afterDecorateSave = !this.storefrontMode && String((query && query.fromDecorateSave) || "") === "1";
    this.headerBgLoaded = false;

    // 滚动区域/全屏招牌同源高度：此前赋值误置于 updateMyMenuPosition（无调用点）导致恒为 0
    const sysInfo = uni.getSystemInfoSync();
    // #ifdef APP-PLUS
    // App 端导航栏是 fixed 透明浮层（custom-navbar 盖在 scroll-view 上），滚动区不应再为它减高；
    // 旧公式多减了 navbar(44)+statusBar，安卓端在屏幕底部漏出约 68px 页面白底（全屏轮播铺不满）。
    // windowHeight 在 App 端已排除系统导航栏/状态栏占位，直接等于 webview 可视高度。
    this.scrollHeight = sysInfo.windowHeight;
    // #endif
    // #ifndef APP-PLUS
    this.scrollHeight = sysInfo.windowHeight - (this.navbarNavbarHeight || 44) - (sysInfo.statusBarHeight || 0);
    // #endif
    // 全屏招牌高度：小程序端 scrollHeight 即为精确视口高（scroll-view 自身同源高度），直接一次定值，
    // 避免 onLoad=windowHeight → onReady 量取回填造成的首帧后高度跳变（swiper 重新测量所有 slide 并重布局，
    // 表现为进店首屏约 2s 内 banner 左右滑动发涩）。App 端 windowHeight 与 webview 视口口径不一致
    // （安卓偏小、iOS 偏大），仍需 onReady 量取 .scroll-view-container 真实高度回填（见 measureFullscreenHeaderHeight）。
    // #ifdef MP-WEIXIN
    this.fullscreenHeaderHeight = this.scrollHeight;
    // #endif
    // #ifndef MP-WEIXIN
    this.fullscreenHeaderHeight = sysInfo.windowHeight;
    // #endif
    // #ifdef APP-PLUS
    // 导航栏透明后 webview 会扩高，监听视口变化同步 scroll-view 高度（见 onViewportChange）
    // 【2026-10-30 修复｜App 打开店铺页报错 TypeError: Cannot read property 'addEventListener' of undefined】
    // 原来：直接 window.addEventListener(...)。App 端逻辑层没有 DOM，window 可能不存在（iOS/部分机型），
    //       取 window.addEventListener 即抛错；而 onLoad 是 async，异常会让后续全部初始化
    //       （分享参数解析、骨架请求、startBackgroundTasks、导航栏透明设置）中断，
    //       店铺页表现为打不开/无数据。
    // 现在：有 DOM 才挂 window resize（保持原行为）；没有则退回 uni.onWindowResize（App/小程序均支持，
    //       不可用时静默跳过，不影响主流程）。用 _viewportResizeBoundBy 记录绑定方式，供 onUnload 对称解绑。
    // 副作用：无 DOM 端此前监听从未成功过，改后由 uni.onWindowResize 兜底，行为等价、不再抛错。
    if (typeof window !== 'undefined' && typeof window.addEventListener === 'function') {
      window.addEventListener('resize', this.onViewportChange);
      this._viewportResizeBoundBy = 'window';
    } else if (typeof uni.onWindowResize === 'function') {
      uni.onWindowResize(this.onViewportChange);
      this._viewportResizeBoundBy = 'uni';
    }
    // #endif

    // 捕获分享链接中的推荐码
    if (query.ref) {
      console.log('[店铺页] 收到推荐码:', query.ref);
      const token = uni.getStorageSync('token');
      if (token) {
        // 已登录 = 老用户，不绑定
        console.log('[店铺页] 已登录用户点击拉新链接，忽略绑定');
      } else {
        // 未登录：保留推荐码，等注册登录后由 App.vue 处理绑定
        uni.setStorageSync('referral_code', query.ref);
      }
    }

    // 游客分享店铺使用 public 接口处理隐私店铺，避免触发登录态相册接口；
    // 属非骨架请求，延后到后台任务阶段发起（见 startBackgroundTasks）

    let isScan = false;
    if (query.scene) {
      const scene = decodeURIComponent(query.scene);
      if (scene.startsWith("u")) {
        this.userId = scene.substring(1);
        isScan = true;
      } else if (scene.startsWith("follow_")) {
        const parts = scene.split("_");
        if (parts.length >= 2 && parts[1]) {
          this.userId = parts[1];
          isScan = true;
        }
      } else {
        // 尝试解析 key=value 格式（如 ref=CODE&u=85）
        const sceneParams = {};
        String(scene).split('&').forEach(item => {
          const [key, value] = item.split('=');
          if (key && value) sceneParams[key] = value;
        });
        if (sceneParams.u) {
          this.userId = sceneParams.u;
          isScan = true;
        }
        // 保存拉新推荐码
        if (sceneParams.ref) {
          const token = uni.getStorageSync('token');
          if (token) {
            // 已登录 = 老用户，不绑定
            console.log('[店铺页] 已登录用户扫码进入，忽略绑定');
          } else {
            // 未登录：保留推荐码，等注册登录后由 App.vue 处理绑定
            uni.setStorageSync('referral_code', sceneParams.ref);
          }
        }

        if (!this.userId) {
          const match = String(scene).match(/(?:^u|follow_)(\d+)/);
          if (match && match[1]) {
            this.userId = match[1];
            isScan = true;
          } else if (/^\d+$/.test(String(scene))) {
            this.userId = String(scene);
            isScan = true;
          } else if (query.userId) {
            this.userId = query.userId;
          } else {
            this.userId = this.currentUserId;
          }
        }
      }
    } else if (query.userId || query.shopUserId) {
      this.userId = query.userId || query.shopUserId;
    } else {
      this.userId = this.currentUserId;
    }
    const shareTab = parseInt(query.tab, 10);
    if (!Number.isNaN(shareTab) && shareTab >= 0 && shareTab <= 3) {
      this.$nextTick(() => this.handleTopTabChange(shareTab));
    }
    // 关注状态处理已延后到后台任务阶段，跨阶段携带扫码标记
    this._onLoadIsScan = isScan;
    // #ifdef H5
    if (
      this.fromShare &&
      this.shareShopLink &&
      !uni.getStorageSync("token") &&
      !(query && (query.userId || query.shopUserId || query.scene))
    ) {
      this.userId = "";
    }
    // #endif
    // 只带 shopLink 的分享链接需要先通过店铺资料解析店主，不能默认成当前登录用户。
    // #ifndef H5
    if (
      this.fromShare &&
      this.shareShopLink &&
      !(query && (query.userId || query.shopUserId || query.scene))
    ) {
      this.userId = "";
    }
    // #endif

    console.log(
      "[店铺页面] 访问用户ID:",
      this.userId,
      "当前用户ID:",
      this.currentUserId
    );

    this.primeShopSortFromLocalCache();
    this.shopHeaderStatsAuthoritative = false;
    this.applyCachedShopHeader();
    this.restoreCachedShopHeaderStats();
    this.restoreInitialShopUserInfo();
    // 需求7「店铺界面展示 VIP 标识」：分享进店时，restoreInitialShopUserInfo() 会把登录态缓存
    // （uni.getStorageSync("userInfo") / shop_user_info_${userId}）整体铺进 this.userInfo，
    // 把上面 applyPublicShopOwnerInfo() 刚写入的 isVip / vipIconUrl 冲掉，导致 ShopDecorateView
    // 的 v-if="userInfo.isVip" 不渲染。这里在缓存恢复之后再补跑一次公开店铺映射，让
    // /public/shop/{shopLink} 的 ownerIsVip / ownerVipIconUrl 覆盖缓存值。
    // 仅在 fromShare 且已拿到 shopHome 时执行；老后端没有这两个字段时 applyPublicShopOwnerInfo()
    // 不会写 isVip，行为与改动前一致。
    if (this.fromShare && this.shopHome) {
      this.applyPublicShopOwnerInfo();
    }
    // 装修配置以服务端结果为骨架首帧依据（不读缓存先渲染，避免"旧缓存→新数据"跳变；
    // 缓存仅作为接口失败/超时时的兜底，见 loadShopDecorateConfigCore 与就绪兜底定时器）
    this.restoreCachedShopStyle();
    this.restoreCachedPinnedProducts();
    this.restoreCachedProductList();
    this.applyCachedShopFirstPage();
    if (this.fromShare && this.shopHome) {
      this.applyPublicShopOwnerInfo();
    }
    this.applyShopHomeStats();

    // storefront 仅复用原店铺的数据流程，不进入装修初始化、就绪等待及模块补拉。
    if (this.storefrontMode) {
      this.shopContentVisible = true;
      this.startBackgroundTasks();
      // #ifdef APP-PLUS
      this.enterAndroidTransparentNavigationBar();
      // #endif
      return;
    }

    // ===== 第一阶段：装修配置是 onLoad 的第一个（且唯一阻塞的）请求 =====
    // 骨架 ShopDecorateView 只依赖 signBoard + moduleList 结构，商品/标签详情合并
    // 放入后台任务阶段，配置返回即可渲染骨架。
    // 装修配置就绪兜底：兜底窗口内接口仍未返回则读本地缓存渲染（网络差时旧内容优于
    // 默认风格），无缓存时强制就绪按默认风格渲染，避免长时间占位
    this.decorateConfigReadyTimer = setTimeout(() => {
      this.decorateConfigReadyTimer = null;
      this.restoreCachedDecorateConfig();
      if (!this.decorateConfigReady) {
        this.markDecorateConfigReady();
      }
    }, 3000);
    await this.loadShopDecorateConfigCore();
    if (this._shopPageDisposed) return;
    // 装修预览：在骨架首帧渲染前合并 storage，避免子组件 mounted 时仍为 waterfall、导航模块不创建
    if (this.isDecoratePreview && this.isOwner) {
      this.applyDecoratePreviewIfNeeded();
    }
    // ===== 第二阶段：其余请求等骨架渲染完成（@ready → startBackgroundTasks）后再异步发起 =====
    // 兜底看门狗：若 @ready 因异常始终未触达（userId 为空的分享链接、组件异常等），
    // 超时强制放行后台请求，保证页面功能最终可用
    this.backgroundTasksWatchdogTimer = setTimeout(() => {
      this.backgroundTasksWatchdogTimer = null;
      if (!this.backgroundTasksStarted) {
        console.warn("[店铺页] 装修骨架未触达 @ready，看门狗放行后台请求");
        this.onShopDecorateReady();
      }
    }, this.getBackgroundTasksWatchdogMs());
    // #ifdef APP-PLUS
    this.enterAndroidTransparentNavigationBar();
    // #endif
  },
  async onShow() {
    this._shopPageVisible = true;
    // #ifdef APP-PLUS
    this.enterAndroidTransparentNavigationBar();
    // #endif
    const taskGeneration = this._shopTaskGeneration || 0;
    const wasPaused = this._shopTasksPaused;
    this._shopTasksPaused = false;
    if (this.storefrontMode && this._shopResumeInitialLoad && !this._shopPageDisposed) {
      this._shopResumeInitialLoad = false;
      this._shopResumeListRead = this._shopResumePinnedPage = null;
      this.backgroundTasksStarted = false;
      this.startBackgroundTasks();
    } else if (this.storefrontMode && wasPaused && !this._shopPageDisposed) {
      const pendingList = this._shopResumeListRead;
      const pendingPinned = this._shopResumePinnedPage;
      this._shopResumeListRead = this._shopResumePinnedPage = null;
      if (pendingList) {
        this.pageNo = pendingList.page;
        this.shopList(this.currentSortType, this.currentPriceAscending, pendingList.loadMore);
      }
      if (pendingPinned) this.fetchPinnedProducts(pendingPinned);
      this.loadPreviewStyleFromServer();
      this.loadMarketingPrices();
      this.scheduleProductListViewportFill('page-return');
    }
    // 原相册路由同样需要在装修保存返回后更新皮肤；不消费其他恢复逻辑使用的保存标记。
    const skinRevision = this.storefrontMode ? 0 : Number(uni.getStorageSync(SHOP_DECORATION_SAVED_FLAG) || 0);
    if (!this.storefrontMode && this.isOwner && skinRevision > (this._skinDecorationRevision || 0)) {
      this._skinDecorationRevision = skinRevision;
      this.loadShopSkinConfig(true);
    }
    // #ifdef H5
    // 需求（2026-10）「访问店铺链接，页面标题、关键字来回闪烁」补充修复：
    // 从内页（商品详情等）返回店铺页时重新接管标题，并把店铺标题回填一次。
    // 详见 relockShopEntryTitle()。整段在 #ifdef H5 内 —— 小程序 / APP 编译后与原代码完全一致。
    this._h5ShopEntryVisible = true;
    this.relockShopEntryTitle();
    // #endif
    const categoryRevision = Number(uni.getStorageSync('category_sort_changed_' + this.userId) || 0);
    if (categoryRevision > (this.categoryListLoadedAt || 0)) {
      await this.shopcategory({ force: true }).catch(() => {});
      if (!isShopTaskActive(this, taskGeneration)) return;
    }
    const change = uni.getStorageSync("__shop_product_change__");
    if (change && change.type === "delete") {
      await this.consumeProductListChange();
    }
  },
// TODO
  async onShow1() {
    const taskGeneration = this._shopTaskGeneration || 0;
    if (!isShopTaskActive(this, taskGeneration)) return;
    // 性能埋点：店铺页首帧耗时（onLoad 起点 → 首次 onShow）
    if (this._perfStartAt && !this._perfReported) {
      this._perfReported = true;
      try {
        const monitor = this.$perfMonitor;
        if (monitor && typeof monitor.reportPage === "function") {
          monitor.reportPage("shop_first_frame", Date.now() - this._perfStartAt);
        }
      } catch (e) { /* 埋点异常静默 */ }
    }
    // 相册页非 TabBar 页，不调用 showTabBar（否则会报 showTabBar:fail not TabBar page）
    this.currentUserId = uni.getStorageSync("token") ? getCurrentUserId() : "";
    if (this.currentUserId) {
      this.loadCurrentUserProfile();
    }
    // 预取分享配置（管理端可配），供同步的 onShareAppMessage 使用
    loadShareConfig((url, params, options) => this.$get(url, params, options));
    if (this.fromShare && this.currentUserId) {
      this.tryAutoFollowFromShare();
    }
    if (this.fromShare && !this.userId && !this.getEffectiveShareShopLink()) {
      return;
    }

    let shopDecorationJustSaved = false;
    if (!this.storefrontMode) try {
      const mark = uni.getStorageSync(SHOP_DECORATION_SAVED_FLAG);
      if (
        mark &&
        this.userId != null &&
        String(this.userId) === String(this.currentUserId)
      ) {
        uni.removeStorageSync(SHOP_DECORATION_SAVED_FLAG);
        shopDecorationJustSaved = true;
        this.lastShopHomeFetchAt = 0;
        this.decoratePreviewNav = null;
        this.decoratePreviewCarousel = null;
        this.mallLayoutRenderKey = (this.mallLayoutRenderKey || 0) + 1;
        // 装修配置：编辑器保存成功时已把新配置写入本地缓存（shop_decorate_config_${userId}），
        // 这里同步重读缓存立即渲染新状态，再异步以服务端为准刷新（补齐商品/标签详情并回写缓存）
        this.restoreCachedDecorateConfig();
        this.loadShopDecorateConfig();
      }
    } catch (e) {
      /* ignore */
    }

    let forceShopAfterDecorate = false;
    if (!this.storefrontMode && this.afterDecorateSave) {
      if (
        this.userId != null &&
        String(this.userId) === String(this.currentUserId)
      ) {
        forceShopAfterDecorate = true;
        this.lastShopHomeFetchAt = 0;
        this.decoratePreviewNav = null;
        this.decoratePreviewCarousel = null;
        this.mallLayoutRenderKey = (this.mallLayoutRenderKey || 0) + 1;
      }
      this.afterDecorateSave = false;
    }

    // 招牌图兜底：保存后立即回店铺时，接口 banner 可能还是旧值；先用本地保存的招牌 URL 渲染，等 loadShopHome 覆盖
    if (forceShopAfterDecorate) {
      try {
        const snap = uni.getStorageSync(SHOP_LAST_SAVED_SIGNBOARD_KEY);
        const url = snap && typeof snap.url === "string" ? snap.url.trim() : "";
        const at = snap && snap.at ? Number(snap.at) : 0;
        if (url && at && Date.now() - at < 10 * 60 * 1000) {
          const base =
            this.shopHome && typeof this.shopHome === "object"
              ? this.shopHome
              : {};
          this.shopHome = {
            ...base,
            banner: [url],
          };
          this.headerBgLoaded = false;
        }
        uni.removeStorageSync(SHOP_LAST_SAVED_SIGNBOARD_KEY);
      } catch (e) {
        /* ignore */
      }
    }

    // 装修预览：先立刻合并本地预览数据（含导航），不必等 loadShopHome 返回
    if (this.isDecoratePreview && this.isOwner) {
      this.applyDecoratePreviewIfNeeded();
    }

    // 分享店铺页不读取当前登录用户资料，避免覆盖公开店主信息
    if (!this.fromShare) {
      this.loadCurrentUserProfileAsync();
    }

    const consumedChange = await this.consumeProductListChange();
    if (!isShopTaskActive(this, taskGeneration)) return;
    // 首次列表请求尚未结束时由 shopList 自己回填，避免 onShow 提前补拉后被首屏响应覆盖。
    if (!this.isLoading && this.productListRequestedOnce) {
      await this.restorePendingPublishedProduct();
      if (!isShopTaskActive(this, taskGeneration)) return;
    }
    if (!consumedChange && this.isFirstLoad && !this.productListRequestedOnce && !this.pageSizeConfigPending) {
      this.reloadData();
      this.isFirstLoad = false;
    } else if (this.isFirstLoad) {
      this.isFirstLoad = false;
    }
    this.scheduleProductListFallback("on-show");

    // 分享返回窗口内（定位弹窗里 tap 过分享后 15s 内）：下面这批接口刷新与
    // 分享面板关闭动画（webview 重合成）叠加会造成定位弹窗抖动，推迟到
    // 动画稳定后再执行；数据照常刷新只是晚一点
    const shareReturnDelay = getShareReturnRefreshDelay();
    const runShareReturnTasks = () => {
      if (!isShopTaskActive(this, taskGeneration)) return;
      // 异步加载分类，3秒超时
      if (this.activeTab === "product") {
        this.shopcategoryAsync();
      }

      // 异步检查推送状态，3秒超时
      if (this.userId || this.getEffectiveShareShopLink()) {
        this.checkPushStatusAsync();
      }
      this.startShopVisitAutoRefresh();
    };
    if (shareReturnDelay > 0) {
      scheduleShopPageTask(this, runShareReturnTasks, shareReturnDelay);
    } else {
      runShareReturnTasks();
    }

    // 异步刷新店铺信息，3秒超时（装修保存回店须强制拉取，绕过节流，避免残留预览合并数据）
    if (shopDecorationJustSaved || forceShopAfterDecorate) {
      await Promise.all([
        this.loadShopHeader(true),
        this.loadShopHomeAsync(true),
      ]);
      if (!isShopTaskActive(this, taskGeneration)) return;
    } else if (!this.shopHome || this.isOwner) {
      this.loadShopHomeAsync();
    }
    // 判断是不是平板和PC，是则设置 largeScreen 为 true
    const deviceInfo = uni.getDeviceInfo()
    if (deviceInfo.deviceType === 'pc' || deviceInfo.deviceType === 'pad') {
      this.largeScreen = true;
    }
  },
  onShopPageReady() {
    if (this.storefrontMode) return;
    // 页面首帧渲染完成后，以滚动容器真实高度回填全屏招牌高度，
    // 修正写死 windowHeight 在安卓/iOS 上与视口不一致导致的底部白边。
    // 小程序端 scrollHeight 已为精确视口高（onLoad 中直接定值），不再量取，
    // 避免首帧后高度跳变触发 swiper 重布局造成的加载阶段滑动卡顿。
    // #ifndef MP-WEIXIN
    this.measureFullscreenHeaderHeight();
    // #endif
  },
  onHide() {
    if (this.storefrontMode && this._shopPageVisible !== false) {
      this._shopTasksPaused = true;
      this._shopResumeInitialLoad = !this.dataInitialized || !!this.pageSizeConfigPending;
      this._shopResumeListRead = this.isLoading
        ? (this._shopPendingListPage || { page: this.pageNo, loadMore: this.productListLoadingMode === 'loadMore' }) : null;
      this._shopResumePinnedPage = this.pinnedLoading ? (this._shopPendingPinnedPage || 1) : null;
      stopShopPageTasks(this);
    }
    this._shopPageVisible = false;
    // #ifdef APP-PLUS
    this.exitAndroidTransparentNavigationBar();
    // #endif
    // #ifdef H5
    // 需求（2026-10）「访问店铺链接，页面标题、关键字来回闪烁」补充修复：
    // 店铺页被内页压栈时（navigateTo 商品详情等）页面实例仍存活、不会走 beforeDestroy，
    // 若继续持有标题守卫，内页自己的标签标题就永远写不进去。这里释放守卫，
    // 让内页正常设置标题；返回本页时由 onShow → relockShopEntryTitle() 重新接管。
    // 整段在 #ifdef H5 内 —— 小程序 / APP 编译后与原代码完全一致。
    this._h5ShopEntryVisible = false;
    this.releaseShopEntryTitle();
    // #endif
    this.closeDecorateVideoPlayer();
    this.pauseShopDecorationVideos();
    this.stopShopVisitAutoRefresh();
    this.clearProductListFallbackTimer();
    this.clearProductListWatchdogTimer();
    this.clearNavbarScrollTimer();
    this.clearProductListResyncTimer();
    this.clearProductListViewportFillTimer();
  },
  onUnload() {
    this._shopPageDisposed = true;
    this._shopPageVisible = false;
    // #ifdef APP-PLUS
    this.exitAndroidTransparentNavigationBar();
    // #endif
    stopShopPageTasks(this);
    this.closeDecorateVideoPlayer();
    this.pauseShopDecorationVideos();
    // #ifdef APP-PLUS
    // 【2026-10-30 同步修复】原来此处同样直接调用 window.removeEventListener：
    // App 端 window 不存在时会在 onUnload 抛错，导致后面的定时器清理、
    // marketingPriceSequence++ 等收尾逻辑全部中断（定时器泄漏 + 影响二次进店）。
    // 现在按 onLoad 记录的绑定方式对称解绑，并对 window/uni API 缺失做兜底。
    if (this._viewportResizeBoundBy === 'window'
      && typeof window !== 'undefined' && typeof window.removeEventListener === 'function') {
      window.removeEventListener('resize', this.onViewportChange);
    } else if (this._viewportResizeBoundBy === 'uni' && typeof uni.offWindowResize === 'function') {
      uni.offWindowResize(this.onViewportChange);
    }
    this._viewportResizeBoundBy = '';
    if (this._viewportResizeTimer) {
      clearTimeout(this._viewportResizeTimer);
      this._viewportResizeTimer = null;
    }
    // #endif
    this.marketingPriceSequence++;
    this.stopShopVisitAutoRefresh();
    this.clearProductListFallbackTimer();
    this.clearProductListWatchdogTimer();
    this.clearNavbarScrollTimer();
    this.clearProductListResyncTimer();
    this.clearProductListViewportFillTimer();
    if (this._shopStyleGuardTimer) {
      clearTimeout(this._shopStyleGuardTimer);
      this._shopStyleGuardTimer = null;
    }
    if (this.decorateConfigReadyTimer) {
      clearTimeout(this.decorateConfigReadyTimer);
      this.decorateConfigReadyTimer = null;
    }
    if (this.backgroundTasksWatchdogTimer) {
      clearTimeout(this.backgroundTasksWatchdogTimer);
      this.backgroundTasksWatchdogTimer = null;
    }
    // 关闭所有弹窗，避免弹窗状态污染后续页面
    this.showAlbumPasswordModal = false;
    this.showbatchDownloadAction = false;
    this.showbatchManageAction = false;
    this.showContactAction = false;
    this.showContactInfo = false;
    this.showShopActionMenu = false;
    this.showMyMenu = false;
  },
  methods: {
    pauseShopDecorationVideos() {
      const ref = this.$refs && this.$refs.shopDecorateView;
      const child = ref && (ref.$vm || ref);
      if (!child || typeof child.pauseDecorationVideos !== 'function') return;
      try {
        child.pauseDecorationVideos();
      } catch (error) {
        console.warn('[店铺] 暂停装修视频失败', error);
      }
    },
    async refreshShopPage() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      this.lastShopHomeFetchAt = 0;
      const tasks = [this.loadShopHomeAsync(true), this.loadUserInfoAsync(true), this.refreshProductList({ showToast:false })];
      if (!this.fromShare) tasks.push(this.checkPushStatusAsync(true));
      await Promise.all(tasks);
      if (!isShopTaskActive(this, taskGeneration)) return;
    },
    async onScrollViewRefresh() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (this.refreshTriggered) return;
      this.refreshTriggered = true;
      try { await this.refreshShopPage();
            if (!isShopTaskActive(this, taskGeneration)) return; }
      catch (error) {
        if (!isShopTaskActive(this, taskGeneration)) return; console.error('[店铺下拉刷新] 刷新失败:', error); }
      finally {
        if (!isShopTaskActive(this, taskGeneration)) return; this.refreshTriggered = false; uni.stopPullDownRefresh(); }
    },
    async loadMarketingPrices() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      const sequence=++this.marketingPriceSequence;
      const requestKey=this.marketingPriceRequestKey;
      this.marketingResolvedPriceKey=null;
      this.marketingPrices={};this.marketingPriceError='';
      if(!this.marketingMetadataReady)return;
      try {
        const prices=await loadShopPrices(this.userId,(this.dynamicList||[]).concat(this.pinnedProducts||[]),this.marketingActivities,(path,ids)=>shopPagePricePost(this,path,ids,{showLoading:false,showError:false}));
        if (!isShopTaskActive(this, taskGeneration)) return;
        if(sequence===this.marketingPriceSequence)this.marketingPrices=prices;
      } catch(e) {
          if (!isShopTaskActive(this, taskGeneration)) return;if(sequence===this.marketingPriceSequence)this.marketingPriceError=e.message||'秒杀价格加载失败';}
      finally {
        if (!isShopTaskActive(this, taskGeneration)) return;if(sequence===this.marketingPriceSequence)this.marketingResolvedPriceKey=requestKey;}
    },
    openMarketingOffers() { if (this.$refs.shopMarketing) this.$refs.shopMarketing.open = true; },
    getDefaultAvatar() {
      // 本地默认店铺头像：随包发布、零网络，微信端无需域名白名单即可秒显。
      return "/static/avatar-default.svg";
    },
    resolveAvatarUrl(user = {}) {
      if (!user || typeof user !== "object") return "";
      const directAvatar =
        user.userAvatar ||
        user.avatarUrl ||
        user.avatar ||
        user.ownerAvatar ||
        user.shopLogo ||
        "";
      // 统一经 toDisplayUrl 归一化：兼容 /api/files/、/files/、/uploads/ 等前缀，
      // 避免头像带前缀拼接出错导致显示空白/错误图片
      if (directAvatar) return this.toDisplayUrl(directAvatar);
      if (user.avatarName) {
        return this.toDisplayUrl(user.avatarName);
      }
      return "";
    },
    restoreInitialShopUserInfo() {
      let initialUserInfo = null;

      if (
        this.userId &&
        this.currentUserId &&
        String(this.userId) === String(this.currentUserId)
      ) {
        initialUserInfo = uni.getStorageSync("userInfo") || null;
      }

      if (!initialUserInfo && this.userId) {
        const cacheKey = `shop_user_info_${this.userId}`;
        const cachedEntry = uni.getStorageSync(cacheKey) || null;
        if (cachedEntry && typeof cachedEntry === "object") {
          initialUserInfo =
            cachedEntry.data && typeof cachedEntry.data === "object"
              ? cachedEntry.data
              : cachedEntry;
        }
      }

      if (!initialUserInfo && this.shopHome) {
        initialUserInfo = {
          nickname: this.shopHome.ownerNickname || this.shopHome.shopName || "",
          userAvatar: this.shopHome.ownerAvatar || this.shopHome.shopLogo || "",
          shopName: this.shopHome.shopName || "",
          shopLogo: this.shopHome.shopLogo || "",
          shopDesc: this.shopHome.shopDesc || "",
          shopLink: this.shopHome.shopLink || this.getEffectiveShareShopLink() || "",
          userId: this.userId || this.getShopOwnerIdFromShopHome() || ""
        };
      }

      if (!initialUserInfo || typeof initialUserInfo !== "object") return;

      const resolvedAvatar = this.resolveAvatarUrl(initialUserInfo);
      this.userInfo = {
        ...(this.userInfo || {}),
        ...initialUserInfo,
        userAvatar: resolvedAvatar || (this.userInfo && this.userInfo.userAvatar) || ""
      };
      this.shopOwnerAvatarResolved = !!resolvedAvatar;
    },
    startShopVisitAutoRefresh() {
      this.stopShopVisitAutoRefresh();
      if (this._shopPageDisposed || this._shopPageVisible === false) return;
      if (!this.isOwner || (!this.userId && !this.getEffectiveShareShopLink())) return;
      this.shopVisitPollTimer = setInterval(() => {
        this.refreshShopVisitCountSilently();
      }, SHOP_VISIT_POLL_INTERVAL_MS);
    },
    stopShopVisitAutoRefresh() {
      if (this.shopVisitPollTimer) {
        clearInterval(this.shopVisitPollTimer);
        this.shopVisitPollTimer = null;
      }
      this.shopVisitPolling = false;
    },
    async refreshShopVisitCountSilently() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (this.shopVisitPolling) return;
      this.shopVisitPolling = true;
      try {
        await this.loadShopVisitCount(true);
        if (!isShopTaskActive(this, taskGeneration)) return;
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        this.shopVisitPolling = false;
      }
    },
    getResolvedShopLink() {
      const fromShareLink = this.getEffectiveShareShopLink();
      if (fromShareLink) return String(fromShareLink).trim();
      if (this.userInfo && this.userInfo.shopLink) {
        return String(this.userInfo.shopLink).trim();
      }
      return "";
    },
    canResolveShopStyle(shopHomeData) {
      if (this.isOwner) return true;
      if (this.currentStyle) return true;
      if (this.getGuestTempStyle()) return true;
      const theme = shopHomeData && shopHomeData.theme
        ? String(shopHomeData.theme).trim()
        : "";
      if (theme) return true;
      const resolvedShopLink = this.getResolvedShopLink();
      return !!(resolvedShopLink && shopHomeData);
    },
    onHeaderBgLoad() {
      this.headerBgLoaded = true;
    },
    onHeaderAvatarLoad() {
      this.headerAvatarLoaded = true;
    },
    onHeaderAvatarError() {
      this.headerAvatarLoaded = false;
    },
    onHeaderBgError() {
      const originalUrl = this.headerBackgroundOriginalUrl;
      if (!this.headerBackgroundUseOriginal && this.headerBackgroundUrl !== originalUrl) {
        this.headerBackgroundUseOriginal = true;
        return;
      }
      this.headerBgLoaded = false;
    },
    onPreviewBlockedTap() {
      if (!this.isDecoratePreview) return;
      if (this.previewTapLock) return;
      this.previewTapLock = true;
      uni.showToast({
        title: "当前仅预览装修",
        icon: "none",
      });
      setTimeout(() => {
        this.previewTapLock = false;
      }, 1000);
    },
    applyDecoratePreviewIfNeeded() {
      if (this.storefrontMode) return;
      if (!this.isDecoratePreview || !this.isOwner) {
        this.decoratePreviewNav = null;
        this.decoratePreviewCarousel = null;
        return;
      }
      let preview = uni.getStorageSync(DECORATE_PREVIEW_KEY);
      if (typeof preview === "string") {
        try {
          preview = JSON.parse(preview);
        } catch (e) {
          preview = null;
        }
      }
      if (!preview || typeof preview !== "object") {
        this.decoratePreviewNav = null;
        this.decoratePreviewCarousel = null;
        return;
      }
      const base = this.shopHome && typeof this.shopHome === "object" ? this.shopHome : {};
      const banner = Array.isArray(preview.banner) ? preview.banner.filter(Boolean) : [];
      this.shopHome = {
        ...base,
        theme: preview.theme || base.theme || "default",
        shopDesc:
          typeof preview.shopDesc === "string"
            ? preview.shopDesc
            : base.shopDesc || "",
        banner,
      };
      const nc = preview.navConfig;
      this.decoratePreviewNav =
        nc && typeof nc === "object"
          ? {
            colsPerRow:
              nc.colsPerRow != null ? Number(nc.colsPerRow) : 4,
            moduleTitle:
              typeof nc.moduleTitle === "string" ? nc.moduleTitle : "",
            items: Array.isArray(nc.items) ? nc.items : [],
            ...(typeof nc.taobaoNavStyle === "string" && nc.taobaoNavStyle
              ? { taobaoNavStyle: nc.taobaoNavStyle }
              : {}),
          }
          : { colsPerRow: 4, moduleTitle: "", items: [] };
      const car = preview.carouselConfig;
      if (car && typeof car === "object") {
        const ls = car.layoutStyle;
        this.decoratePreviewCarousel = {
          layoutStyle:
            ls === "small" || ls === "medium" || ls === "large" ? ls : "large",
          moduleTitle:
            typeof car.moduleTitle === "string" ? car.moduleTitle : "",
          visibility:
            typeof car.visibility === "string" && car.visibility
              ? car.visibility
              : "public_all_fans",
          items: Array.isArray(car.items) ? car.items : [],
        };
      } else {
        this.decoratePreviewCarousel = null;
      }
    },
    /**
     * 第二阶段：ShopDecorateView 骨架渲染完成后发起的后台请求集合。
     * 幂等：仅首次调用生效（@ready 事件触发，或 onLoad 看门狗超时兜底触发）。
     * 内部保持原有的并行结构不变，仅整体延后到骨架渲染之后。
     */
    async startBackgroundTasks() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (this.backgroundTasksStarted || this._shopPageDisposed) return;
      this.backgroundTasksStarted = true;
      if (this.backgroundTasksWatchdogTimer) {
        clearTimeout(this.backgroundTasksWatchdogTimer);
        this.backgroundTasksWatchdogTimer = null;
      }
      // 游客分享店铺使用 public 接口处理隐私店铺，避免触发登录态相册接口
      if (!this.fromShare) {
        this.getAlbumSettingsAsync();
      }
      this.shopHeaderStatsAuthoritative = false;
      this.applyCachedShopHeader();
      this.restoreCachedShopHeaderStats();
      this.restoreInitialShopUserInfo();
      // 需求7「店铺界面展示 VIP 标识」：与 onLoad 同一处理——缓存恢复后再补跑一次公开店铺映射，
      // 避免登录态缓存把 /public/shop/{shopLink} 返回的 isVip / vipIconUrl 覆盖掉。
      // 老后端没有 ownerIsVip / ownerVipIconUrl 时 applyPublicShopOwnerInfo() 不写 isVip，行为不变。
      if (this.fromShare && this.shopHome) {
        this.applyPublicShopOwnerInfo();
      }
      this.restoreCachedShopStyle();
      this.restoreCachedPinnedProducts();
      this.restoreCachedProductList();
      this.applyCachedShopFirstPage();
      if (this.fromShare && this.shopHome) {
        this.applyPublicShopOwnerInfo();
      }
      this.applyShopHomeStats();

      const treatAsVisitor =
        !this.fromShare &&
        !!this.userId &&
        (!this.currentUserId || String(this.userId) !== String(this.currentUserId));
      // 骨架已渲染，招牌/模块样式不再依赖 shopHome 主题先行；完整店铺资料纯后台补齐
      this.shopStyleResolved = true;
      // 装修模块商品/标签详情合并：骨架已出，静默补齐后回写缓存即可
      if (!this.storefrontMode) this.mergeDecorateProductDetailsAsync();
      const initialShopHeaderPromise = this.loadShopHeader(false);
      const initialUserInfoPromise =
        this.userId || this.currentUserId || uni.getStorageSync("token")
          ? this.loadUserInfoAsync(this.fromShare || treatAsVisitor)
          : Promise.resolve();
      this.logShopVisitAsync();
      if (this.userId || this.getEffectiveShareShopLink()) {
        this.checkPushStatusAsync(true);
      }

      const PAGE_SIZE_CONFIG_GRACE_MS = 300;
      this.pageSizeConfigPending = true;
      this.applyCachedShopListPageSize();
      const pageSizeConfigPromise = this.loadShopListPageSizeConfig();
      const pageSizeSnapshot = {
        pinned: this.shopListPinnedPageSize,
        normal: this.shopListNormalPageSize,
      };

      // 商品列表不依赖店铺访问统计和头部资料，尽早并行请求，缩短首屏等待时间。
      // 风格确定后套用普通列表每页条数（仅风格4受管理端配置控制），必须在 shopList 之前
      this.applyShopListNormalPageSize();
      this.pageNo = 1;
      this.hasMore = true;
      let initialProductListPromise = null;
      // 置顶区与普通区同时发起：两者都用上面刚套用的每页条数，且要求同一时刻发出，
      // 避免置顶区先渲染、普通区再慢一拍，故紧挨着 shopList 调用。
      // 【2026-10-29 修正】外链访客在这一步往往还没有 userId（要等 /public/shop/{后缀} 回来才知道店主），
      // 原来只判 this.userId 就永远不发置顶请求 → 置顶横条空白。判断收敛到 shouldFetchPinnedProducts()。
      if (this.shouldFetchPinnedProducts()) {
        this.fetchPinnedProducts(1);
      }
      if (this.userId || this.getEffectiveShareShopLink()) {
        initialProductListPromise = this.shopList(
          this.currentSortType,
          this.currentPriceAscending,
          false
        );
      }

      // 商品请求已经发出后才等配置，最多让出 PAGE_SIZE_CONFIG_GRACE_MS。这段等待只为维持
      // onShow 兜底逻辑里的 pageSizeConfigPending 语义，不再阻塞商品首屏。
      await Promise.race([
        pageSizeConfigPromise,
        new Promise((resolve) => setTimeout(resolve, PAGE_SIZE_CONFIG_GRACE_MS)),
      ]);
      if (!isShopTaskActive(this, taskGeneration)) return;
      this.pageSizeConfigPending = false;
      pageSizeConfigPromise
        .then(() => {
          if (!isShopTaskActive(this, taskGeneration)) return;
          if (
            this.shopListPinnedPageSize === pageSizeSnapshot.pinned &&
            this.shopListNormalPageSize === pageSizeSnapshot.normal
          ) {
            return;
          }
          // 首屏那次请求是按旧口径发的，按新口径重取一页（含置顶区）
          this.applyShopListNormalPageSize();
          this.reloadProductListForStyleScope();
        })
        .catch(() => { /* 配置失败已由 loadShopListPageSizeConfig 内部兜底 */ });

      // 分类弹窗常在首屏后很快被点击，提前拉取，避免首次点击才开始等待网络请求。
      // 保存 Promise：分享分支要复用它，避免同一个接口在首屏被发两遍。
      const initialCategoryPromise = this.shopcategoryAsync();
      // 分类弹窗已统一为固定面板，仅同步仍支持切换的店铺商品展示方式。
      this.loadPreviewStyleFromServer();
      if (this.userId && this.userId !== this.currentUserId) {
        this.applyCachedFollowState(this.userId);
      }
      // 普通访客访问他人店铺时，先拿到店主资料里的 shopLink，再拉店铺 theme，避免退回瀑布流。
      // 注意：logShopVisitAsync / checkPushStatusAsync / loadUserInfoAsync 已在上面
      // 等每页条数配置之前就并行发起了（首屏关键路径），此处不再重复调用。
      if (treatAsVisitor) {
        // header / userInfo 已在上面并行发起，这里只负责等它们补齐 shopLink
        await Promise.race([initialShopHeaderPromise, initialUserInfoPromise]);
        if (!isShopTaskActive(this, taskGeneration)) return;
        // 不阻塞商品列表，shopHome 和 shopHeader 并行加载
        // 普通进店走长效缓存（TTL 30 分钟），避免重复进店每次都强制请求
        // 首屏把超时压到 SHOP_HOME_FIRST_PAINT_TIMEOUT：主题只影响风格，不该让整页等它
        this.loadShopHomeAsync(false, SHOP_HOME_FIRST_PAINT_TIMEOUT);
        // 任一快速请求失败时，待另一请求补齐 shopLink 后再静默尝试完整店铺数据。
        Promise.all([initialShopHeaderPromise, initialUserInfoPromise])
          .then(() => { if (isShopTaskActive(this, taskGeneration)) return this.loadShopHomeAsync(false, SHOP_HOME_FIRST_PAINT_TIMEOUT); })
          .catch(() => {});
      } else {
        // 店主/自己的店铺：保留 force 强制刷新，避免 30 分钟 TTL 内看不到
        // 其他端/Web 修改的装修与签名；访客与分享路径走长效缓存。
        this.loadShopHomeAsync(true, SHOP_HOME_FIRST_PAINT_TIMEOUT);
      }

      // 异步处理关注状态，不阻塞页面
      if (this.fromShare) {
        this.tryAutoFollowFromShare();
      } else if (this.userId && this.userId != this.currentUserId) {
        this.processFollowStatusAsync(this._onLoadIsScan);
      }

      // 初始化分页
      this.pageNo = 1;
      this.hasMore = true;

      if (this.fromShare) {
        // H5 分享店铺头部接口可能被统计类查询拖慢，不能阻塞商品和分类渲染。
        // 小程序保持原有等待逻辑，避免影响已验证的店主/游客视图。
        // 优化：关键路径并行度最大化，不让任何单一接口阻塞首屏
        // 分类树提前加载（用户可能很快点击），减少首次交互延迟 -50ms
        // 复用上面已发起的分类请求，避免同一次进店把分类接口发两遍
        const categoryTask = initialCategoryPromise;
        const pushStatusTask = this.isOwner
          ? this.checkPushStatusAsync()
          : Promise.resolve();
        // 复用上面已发起的资料请求，避免重复请求 /user/profile/{userId}
        const userInfoTask = initialUserInfoPromise;
        // #ifdef H5
        if (!this.isOwner && this.shouldUsePublicShopApi()) {
          this.checkPushStatusAsync(true);
        }
        // #endif
        // 完整店铺主页（/public/shop/{link}）是这里最慢的接口，改为后台静默加载：
        // 返回后自行填充 shopHome/banner/店名/theme，不阻塞商品列表、分类、统计的首屏渲染。
        // 首屏所需的 shopHome 数据已在 onLoad 顶部读缓存立即应用；无缓存时按
        // SHOP_HOME_FIRST_PAINT_TIMEOUT 兜底放行，商品列表仍能按默认风格先出。
        // 上面 treatAsVisitor / else 分支已经发过一次，这里不再重复请求同一个接口。
        await Promise.all([
          pushStatusTask,
          userInfoTask,
          categoryTask,
          initialProductListPromise || this.refreshProductList({ showToast: false }),
        ]);
        if (!isShopTaskActive(this, taskGeneration)) return;
        this.dataInitialized = true;
        this.isFirstLoad = false;
      }
    },
    /** 后台请求看门狗兜底时长：装修接口超时 + 渲染缓冲，保证正常情况下由 @ready 提前触发 */
    getBackgroundTasksWatchdogMs() {
      return 2000 + 2000;
    },
    /**
     * 装修配置核心拉取（onLoad 首阶段）：GET /shop/decorate/{userId} → 解析 signBoard/moduleList。
     * 骨架渲染只依赖该结构数据；商品/标签详情合并见 mergeDecorateProductDetailsAsync。
     * 失败读缓存兜底，finally 置就绪触发 ShopDecorateView 渲染。
     */
    async loadShopDecorateConfigCore() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (this.storefrontMode) return;
      if (!this.userId) return;
      const ownerId = this.userId;
      try {
        const res = await shopPageGet(this, `/shop/decorate/${ownerId}`, {}, {
          showLoading: false,
          showError: false,
        });
        if (!isShopTaskActive(this, taskGeneration)) return;
        if (this._shopPageDisposed || String(ownerId) !== String(this.userId)) return;
        if (res && res.code === 200 && res.data) {
          this.applyShopSkinConfig(res.data.skinConfig);
          let nextSignBoard = null;
          let nextModuleList = [];
          let nextSplashPoster = null;
          if (res.data.signBoard && res.data.signBoard.length > 0) {
            try {
              const parsed = JSON.parse(res.data.signBoard);
              nextSignBoard = parsed && typeof parsed === "object" ? parsed : null;
            } catch (e) {
              console.warn("[店铺页] 解析 signBoard 失败", e);
            }
          }
          if (res.data.moduleList && res.data.moduleList.length > 0) {
            try {
              const parsed = JSON.parse(res.data.moduleList);
              nextModuleList = Array.isArray(parsed) ? parsed : [];
            } catch (e) {
              console.warn("[店铺页] 解析 moduleList 失败", e);
            }
          }
          if (res.data.splashPoster && res.data.splashPoster.length > 0) {
            try {
              const parsed = JSON.parse(res.data.splashPoster);
              nextSplashPoster = parsed && typeof parsed === "object" ? parsed : null;
            } catch (e) {
              console.warn("[店铺页] 解析 splashPoster 失败", e);
            }
          }
          // 以服务端结果为准刷新（含空配置，顺带清掉缓存残留）
          this.decorateServerSignBoard = nextSignBoard;
          this.decorateModuleList = nextModuleList;
          this.decorateSplashPoster = nextSplashPoster;
        }
      } catch (e) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        if (this._shopPageDisposed) return;
        console.warn("[店铺页] 加载装修配置失败，尝试本地缓存兜底", e);
        // 服务端不可用：读本地缓存渲染旧配置（缓存含空配置也视为有效），避免一直空白占位
        this.restoreCachedDecorateConfig();
        return;
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        // 请求结束（无论成败）即就绪渲染：成功按服务端配置渲染，
        // 失败时若缓存兜底已就绪则用缓存，否则按默认风格渲染，不再等待
        if (!this._shopPageDisposed) this.markDecorateConfigReady();
      }
    },

    /**
     * 装修模块商品/标签详情合并（后台静默执行，不阻塞骨架渲染）：
     * 全屏风格招牌与各模块的 productItems 仅存 id，需批量拉取商品/标签详情合并，
     * 完成后回写缓存：下次进店缓存里已带详情，首帧即可显示图片。
     */
    async mergeDecorateProductDetailsAsync() {
      if (this.storefrontMode) return;
      try {
        // 全屏风格加载商品详情
        const fullscreenTask = this.decorateServerSignBoard && this.decorateServerSignBoard.style === "fullscreen"
          ? this.loadFullscreenProducts()
          : Promise.resolve();
        // 开屏海报 productItems 加载商品/标签/好友详情（仅开启时）
        const splashTask = this.decorateSplashPoster && this.decorateSplashPoster.enabled
          ? this.loadSplashPosterProducts()
          : Promise.resolve();
        // 各模块 productItems 加载商品/标签详情
        await Promise.all([fullscreenTask, splashTask, this.loadDecorateModuleProducts()]);
        this.saveDecorateConfigCache(this.decorateServerSignBoard, this.decorateModuleList, this.decorateSplashPoster);
      } catch (e) {
        console.warn("[店铺页] 装修模块商品详情合并失败", e);
      }
    },

    /**
     * 加载店铺装修配置（接口 + 商品/标签详情合并），供装修保存回店刷新等完整刷新场景使用；
     * 首屏骨架路径请使用 loadShopDecorateConfigCore + 后台 mergeDecorateProductDetailsAsync。
     */
    async loadShopDecorateConfig() {
      if (this.storefrontMode) return;
      await this.loadShopDecorateConfigCore();
      await this.mergeDecorateProductDetailsAsync();
    },

    /** 装修配置本地缓存 key（按店铺隔离） */
    decorateConfigCacheKey() {
      return `shop_decorate_config_${this.userId}`;
    },
    /** 服务端装修配置回写本地缓存，供服务端失败/超时时兜底渲染 */
    saveDecorateConfigCache(signBoard, moduleList, splashPoster) {
      try {
        uni.setStorageSync(this.decorateConfigCacheKey(), {
          signBoard: signBoard || null,
          moduleList: Array.isArray(moduleList) ? moduleList : [],
          splashPoster: splashPoster || null,
          cachedAt: Date.now(),
        });
      } catch (e) {
        /* 缓存写入失败不影响主流程 */
      }
    },
    /** ShopDecorateView 首次渲染完成：开启内容区门控，并触发第二阶段后台请求 */
    onShopDecorateReady() {
      if (this._shopPageDisposed) return;
      this.shopContentVisible = true;
      this.startBackgroundTasks();
    },
    /** 开屏海报内容项原始图片地址（优先 coverPath，否则取水合后的商品/标签/标签组/好友头像） */
    splashItemRawImage(item) {
      if (!item) return '';
      if (item.coverPath && item.coverPath.length > 0) {
        return this.toDisplayUrl(item.coverPath);
      }
      if (item.itemType === 'product' && item.product) {
        const img = item.product.mainImage || (item.product.imageList && item.product.imageList[0]) || '';
        return img ? this.toDisplayUrl(img) : '';
      }
      if (item.itemType === 'tag' && item.tag) {
        const img = item.tag.categoryIcon || '';
        return img ? this.toDisplayUrl(img) : '';
      }
      if (item.itemType === 'tagGroup' && item.tagGroup) {
        const img = item.tagGroup.categoryIcon || '';
        return img ? this.toDisplayUrl(img) : '';
      }
      if (item.itemType === 'friend' && item.friend && item.friend.avatarName) {
        const img = String(item.friend.avatarName).replace(/\/uploads\//g, '');
        return img ? this.toDisplayUrl(img) : '';
      }
      return '';
    },
    /** 开屏海报本地记录 key（按店铺隔离） */
    splashStorageKey() {
      return `shop_splash_poster_${this.userId || ''}`;
    },
    todayStr() {
      const d = new Date();
      return `${d.getFullYear()}-${d.getMonth() + 1}-${d.getDate()}`;
    },
    /** 按展示频率判断本次是否应展示开屏海报 */
    canShowSplashPoster() {
      if (!this.splashPosters || this.splashPosters.length === 0) return false;
      const freq = this.splashFrequency;
      if (freq === 'everyEnter') return true;
      let rec = null;
      try {
        rec = uni.getStorageSync(this.splashStorageKey());
      } catch (e) {
        rec = null;
      }
      // 频率配置变更视为重新开始计数
      if (!rec || typeof rec !== 'object' || rec.frequency !== freq) return true;
      if (freq === 'once') return false;
      if (freq === 'daily') return rec.lastDate !== this.todayStr();
      return true;
    },
    /** 记录本次展示（供 daily/once 频率判断） */
    recordSplashShown() {
      try {
        uni.setStorageSync(this.splashStorageKey(), {
          frequency: this.splashFrequency,
          lastDate: this.todayStr(),
          lastShownAt: Date.now(),
        });
      } catch (e) { /* ignore */ }
    },
    /** 满足条件则自动展示，每个页面实例只自动展示一次 */
    tryShowSplashPoster() {
      if (this.splashAutoShown) return;
      if (!this.canShowSplashPoster()) return;
      this.splashAutoShown = true;
      this.splashIndex = 0;
      this.showSplashPoster = true;
      this.recordSplashShown();
    },
    /** 点击海报图片：委托子组件的通用跳转逻辑处理关联内容（商品/标签/好友/PDF 等），随后关闭 */
    onSplashPosterTap(sp) {
      const child = this.$refs.shopDecorateView;
      if (child && sp && sp.rawItem) child.handlePosterItemClick(sp.rawItem);
      this.closeSplashPoster();
    },
    /** 海报轮播切换 */
    onSplashChange(e) {
      this.splashIndex = (e && e.detail && e.detail.current) || 0;
    },
    /** 关闭开屏海报 */
    closeSplashPoster() {
      this.showSplashPoster = false;
    },
    /** 装修配置就绪：渲染真实招牌（清除就绪兜底定时器） */
    markDecorateConfigReady() {
      if (this.decorateConfigReadyTimer) {
        clearTimeout(this.decorateConfigReadyTimer);
        this.decorateConfigReadyTimer = null;
      }
      this.decorateConfigReady = true;
    },
    /** 装修配置缓存兜底：服务端请求失败 / 3s 超时时读取本地缓存渲染（缓存含空配置也视为有效） */
    restoreCachedDecorateConfig() {
      if (this.storefrontMode) return;
      if (!this.userId) return;
      try {
        const cached = uni.getStorageSync(this.decorateConfigCacheKey());
        if (!cached || typeof cached !== "object") return;
        // 缓存存在（含空配置）即视为配置已知，同步置就绪，首帧直接渲染真实招牌
        this.markDecorateConfigReady();
        if (cached.signBoard === null || (cached.signBoard && typeof cached.signBoard === "object")) {
          this.decorateServerSignBoard = cached.signBoard || null;
        }
        if (Array.isArray(cached.moduleList)) {
          this.decorateModuleList = cached.moduleList;
        }
        if (cached.splashPoster && typeof cached.splashPoster === "object") {
          this.decorateSplashPoster = cached.splashPoster;
        }
      } catch (e) {
        /* 缓存读取失败不影响主流程 */
      }
    },

    // 全屏招牌：从服务端获取商品/标签/标签组/好友详情并合并到 signBoard.productItems（参照 previewShop.vue）
    async loadFullscreenProducts() {
      const signBoard = this.decorateServerSignBoard;
      if (!signBoard || !signBoard.productItems || signBoard.productItems.length === 0) {
        return;
      }

      const productIds = signBoard.productItems
        .filter((item) => item.itemType === "product" && item.productId)
        .map((item) => item.productId);
      if (productIds.length > 0) {
        const products = await this.batchGetProductsByIds(productIds, { showLoading: false, showError: false });
        if (products && products.length > 0) {
          const productMap = {};
          products.forEach((product) => {
            productMap[String(product.id)] = product;
          });
          signBoard.productItems = signBoard.productItems.map((item) => {
            if (item.itemType === "product" && item.productId && productMap[item.productId]) {
              return { ...item, product: productMap[item.productId] };
            }
            return item;
          });
        }
      }

      const tagIds = signBoard.productItems
        .filter((item) => item.itemType === "tag" && item.tagId)
        .map((item) => item.tagId);
      if (tagIds.length > 0) {
        const tags = await this.batchGetCategoriesByIds(tagIds, "tag", { showLoading: false, showError: false });
        if (tags && tags.length > 0) {
          const tagMap = {};
          tags.forEach((tag) => {
            tagMap[String(tag.id)] = tag;
          });
          signBoard.productItems = signBoard.productItems.map((item) => {
            if (item.itemType === "tag" && item.tagId && tagMap[item.tagId]) {
              return { ...item, tag: tagMap[item.tagId] };
            }
            return item;
          });
        }
      }

      const tagGroupIds = signBoard.productItems
        .filter((item) => item.itemType === "tagGroup" && item.tagGroupId)
        .map((item) => item.tagGroupId);
      if (tagGroupIds.length > 0) {
        const tagGroups = await this.batchGetCategoriesByIds(tagGroupIds, "tagGroup", { showLoading: false, showError: false });
        if (tagGroups && tagGroups.length > 0) {
          const tagGroupMap = {};
          tagGroups.forEach((tagGroup) => {
            tagGroupMap[String(tagGroup.id)] = tagGroup;
          });
          signBoard.productItems = signBoard.productItems.map((item) => {
            if (item.itemType === "tagGroup" && item.tagGroupId && tagGroupMap[item.tagGroupId]) {
              return { ...item, tagGroup: tagGroupMap[item.tagGroupId] };
            }
            return item;
          });
        }
      }

      const friendIds = signBoard.productItems
        .filter((item) => item.itemType === "friend" && item.friendId && !item.friend)
        .map((item) => item.friendId);
      if (friendIds.length > 0) {
        const friends = await this.batchGetUsersByIds(friendIds, { showLoading: false, showError: false });
        if (friends && friends.length > 0) {
          const friendMap = {};
          friends.forEach((friend) => {
            friendMap[String(friend.userId)] = friend;
          });
          signBoard.productItems = signBoard.productItems.map((item) => {
            if (item.itemType === "friend" && item.friendId && friendMap[item.friendId]) {
              return { ...item, friend: friendMap[item.friendId] };
            }
            return item;
          });
        }
      }
    },

    // 开屏海报：从服务端补全 productItems 的商品/标签/标签组/好友详情（参照 loadFullscreenProducts）
    async loadSplashPosterProducts() {
      const sp = this.decorateSplashPoster;
      if (!sp || !Array.isArray(sp.productItems) || sp.productItems.length === 0) {
        return;
      }

      const productIds = sp.productItems
        .filter((item) => item.itemType === "product" && item.productId)
        .map((item) => item.productId);
      if (productIds.length > 0) {
        const products = await this.batchGetProductsByIds(productIds, { showLoading: false, showError: false });
        if (products && products.length > 0) {
          const productMap = {};
          products.forEach((product) => {
            productMap[String(product.id)] = product;
          });
          sp.productItems = sp.productItems.map((item) => {
            if (item.itemType === "product" && item.productId && productMap[item.productId]) {
              return { ...item, product: productMap[item.productId] };
            }
            return item;
          });
        }
      }

      const tagIds = sp.productItems
        .filter((item) => item.itemType === "tag" && item.tagId)
        .map((item) => item.tagId);
      if (tagIds.length > 0) {
        const tags = await this.batchGetCategoriesByIds(tagIds, "tag", { showLoading: false, showError: false });
        if (tags && tags.length > 0) {
          const tagMap = {};
          tags.forEach((tag) => {
            tagMap[String(tag.id)] = tag;
          });
          sp.productItems = sp.productItems.map((item) => {
            if (item.itemType === "tag" && item.tagId && tagMap[item.tagId]) {
              return { ...item, tag: tagMap[item.tagId] };
            }
            return item;
          });
        }
      }

      const tagGroupIds = sp.productItems
        .filter((item) => item.itemType === "tagGroup" && item.tagGroupId)
        .map((item) => item.tagGroupId);
      if (tagGroupIds.length > 0) {
        const tagGroups = await this.batchGetCategoriesByIds(tagGroupIds, "tagGroup", { showLoading: false, showError: false });
        if (tagGroups && tagGroups.length > 0) {
          const tagGroupMap = {};
          tagGroups.forEach((tagGroup) => {
            tagGroupMap[String(tagGroup.id)] = tagGroup;
          });
          sp.productItems = sp.productItems.map((item) => {
            if (item.itemType === "tagGroup" && item.tagGroupId && tagGroupMap[item.tagGroupId]) {
              return { ...item, tagGroup: tagGroupMap[item.tagGroupId] };
            }
            return item;
          });
        }
      }

      const friendIds = sp.productItems
        .filter((item) => item.itemType === "friend" && item.friendId && !item.friend)
        .map((item) => item.friendId);
      if (friendIds.length > 0) {
        const friends = await this.batchGetUsersByIds(friendIds, { showLoading: false, showError: false });
        if (friends && friends.length > 0) {
          const friendMap = {};
          friends.forEach((friend) => {
            friendMap[String(friend.userId)] = friend;
          });
          sp.productItems = sp.productItems.map((item) => {
            if (item.itemType === "friend" && item.friendId && friendMap[item.friendId]) {
              return { ...item, friend: friendMap[item.friendId] };
            }
            return item;
          });
        }
      }
    },

    // 各模块：从服务端获取商品/标签/标签组详情并合并到 moduleList 中各模块的 productItems（参照 previewShop.vue）
    async loadDecorateModuleProducts() {
      if (!this.decorateModuleList || this.decorateModuleList.length === 0) {
        return;
      }

      for (const module of this.decorateModuleList) {
        if (!module.productItems || module.productItems.length === 0) {
          continue;
        }

        const productIds = module.productItems
          .filter((item) => item.itemType === "product" && item.productId)
          .map((item) => item.productId);
        if (productIds.length > 0) {
          const products = await this.batchGetProductsByIds(productIds, { showLoading: false, showError: false });
          if (products && products.length > 0) {
            const productMap = {};
            products.forEach((product) => {
              productMap[String(product.id)] = product;
            });
            module.productItems = module.productItems.map((item) => {
              if (item.itemType === "product" && item.productId && productMap[item.productId]) {
                return { ...item, product: productMap[item.productId] };
              }
              return item;
            });
          }
        }

        // 好友条目：后端仅存 friendId，需按 id 批量拉取用户信息回填 item.friend（与招牌/开屏海报一致），
        // 否则展示端 getItemRawImage 拿不到 item.friend.avatarName，海报/导航的头像显示为占位块
        const friendIds = module.productItems
          .filter((item) => item.itemType === "friend" && item.friendId && !item.friend)
          .map((item) => item.friendId);
        if (friendIds.length > 0) {
          const friends = await this.batchGetUsersByIds(friendIds, { showLoading: false, showError: false });
          if (friends && friends.length > 0) {
            const friendMap = {};
            friends.forEach((friend) => {
              friendMap[String(friend.userId)] = friend;
            });
            module.productItems = module.productItems.map((item) => {
              if (item.itemType === "friend" && item.friendId && friendMap[item.friendId]) {
                return { ...item, friend: friendMap[item.friendId] };
              }
              return item;
            });
          }
        }

        if (module.moduleType === "showcase") {
          // 橱窗模块：tag/tagGroup 项按标签读取商品列表并替换为 product 项（最多 20 条，空列表也替换/移除原项）
          const tagItems = module.productItems.filter((item) => item.itemType === "tag" && item.tagId);
          if (tagItems.length > 0) {
            const tagProductsMap = {};
            for (const item of tagItems) {
              tagProductsMap[item.tagId] = await this.fetchDecorateProductsByCategoryIds([item.tagId]);
            }
            module.productItems = module.productItems.flatMap((item) => {
              if (item.itemType === "tag" && item.tagId && tagProductsMap[item.tagId]) {
                return tagProductsMap[item.tagId].map((product) => ({
                  itemType: "product",
                  productId: product.id,
                  product,
                }));
              }
              return [item];
            });
          }

          const tagGroupItems = module.productItems.filter((item) => item.itemType === "tagGroup" && item.tagGroupId);
          if (tagGroupItems.length > 0) {
            const tagGroupProductsMap = {};
            for (const item of tagGroupItems) {
              let groupProductList = [];
              try {
                const subs = await this.$get(`/product/category/sub/${item.tagGroupId}`, {}, {
                  showLoading: false,
                  showError: false,
                });
                const subIds = subs && subs.data && Array.isArray(subs.data)
                  ? subs.data.map((category) => category.id).filter((id) => !!id)
                  : [];
                if (subIds.length > 0) {
                  groupProductList = await this.fetchDecorateProductsByCategoryIds(subIds);
                }
              } catch (e) {
                console.warn("[店铺页] 读取标签组标签列表失败", e);
              }
              tagGroupProductsMap[item.tagGroupId] = groupProductList;
            }
            module.productItems = module.productItems.flatMap((item) => {
              if (item.itemType === "tagGroup" && item.tagGroupId && tagGroupProductsMap[item.tagGroupId]) {
                return tagGroupProductsMap[item.tagGroupId].map((product) => ({
                  itemType: "product",
                  productId: product.id,
                  product,
                }));
              }
              return [item];
            });
          }
        } else {
          // 其它模块：保持原有 tag/tagGroup 详情回填逻辑
          const tagIds = module.productItems
            .filter((item) => item.itemType === "tag" && item.tagId)
            .map((item) => item.tagId);
          if (tagIds.length > 0) {
            const tags = await this.batchGetCategoriesByIds(tagIds, "tag", { showLoading: false, showError: false });
            if (tags && tags.length > 0) {
              const tagMap = {};
              tags.forEach((tag) => {
                tagMap[String(tag.id)] = tag;
              });
              module.productItems = module.productItems.map((item) => {
                if (item.itemType === "tag" && item.tagId && tagMap[item.tagId]) {
                  return { ...item, tag: tagMap[item.tagId] };
                }
                return item;
              });
            }
          }

          const tagGroupIds = module.productItems
            .filter((item) => item.itemType === "tagGroup" && item.tagGroupId)
            .map((item) => item.tagGroupId);
          if (tagGroupIds.length > 0) {
            const tagGroups = await this.batchGetCategoriesByIds(tagGroupIds, "tagGroup", { showLoading: false, showError: false });
            if (tagGroups && tagGroups.length > 0) {
              const tagGroupMap = {};
              tagGroups.forEach((tagGroup) => {
                tagGroupMap[String(tagGroup.id)] = tagGroup;
              });
              module.productItems = module.productItems.map((item) => {
                if (item.itemType === "tagGroup" && item.tagGroupId && tagGroupMap[item.tagGroupId]) {
                  return { ...item, tagGroup: tagGroupMap[item.tagGroupId] };
                }
                return item;
              });
            }
          }
        }
      }
    },

    /**
     * 按标签/分类 id 列表拉取商品列表（参照 productList.vue fetchProducts 口径）：
     * categoryList 逗号分隔、comprehensive 排序、首页 20 条
     */
    async fetchDecorateProductsByCategoryIds(ids) {
      try {
        const res = await this.$get(`/product/user/${this.userId}`, {
          sortType: "comprehensive",
          priceAscending: true,
          keyword: "",
          page: 1,
          size: 20,
          categoryList: ids.map((id) => String(id)).sort().join(","),
        }, { showLoading: false, showError: false });
        // 响应结构与商品列表接口同口径（products / list / records / items 均兼容）
        const { list } = normalizeProductListResponse(res);
        return list.slice(0, 20);
      } catch (e) {
        console.warn("[店铺页] 按标签拉取商品失败", e);
        return [];
      }
    },

    // 根据 ID 列表批量查询商品（参照 previewShop.vue）
    async batchGetProductsByIds(productIds, options = {}) {
      if (!productIds || productIds.length === 0) {
        return null;
      }
      try {
        const res = await this.$post("/product/batchGetByIds", productIds, {
          showLoading: options.showLoading !== undefined ? options.showLoading : false,
        });
        if (res && res.code === 200 && res.data && res.data.length > 0) {
          return res.data;
        }
        if (options.showError !== false) {
          uni.showToast({ title: "获取商品详情失败", icon: "none" });
        }
      } catch (e) {
        console.error("[店铺页] 批量查询商品失败", e);
        if (options.showError !== false) {
          uni.showToast({ title: "获取商品详情失败", icon: "none" });
        }
      }
      return null;
    },

    // 根据 ID 列表批量查询分类（标签/标签组）（POST /product/category/batch-ids，直接按 ID 查询，不区分层级）
    async batchGetCategoriesByIds(ids, type, options = {}) {
      if (!ids || ids.length === 0) {
        return null;
      }
      try {
        const res = await this.$post("/product/category/batch-ids", ids, {
          showLoading: options.showLoading !== undefined ? options.showLoading : false,
        });
        if (res && res.success && Array.isArray(res.data)) {
          return res.data;
        }
        if (options.showError !== false) {
          uni.showToast({ title: "获取分类详情失败", icon: "none" });
        }
      } catch (e) {
        console.error("[店铺页] 批量查询分类失败", e);
        if (options.showError !== false) {
          uni.showToast({ title: "获取分类详情失败", icon: "none" });
        }
      }
      return null;
    },

    // 根据 ID 列表批量查询用户简要信息（好友条目用，POST /user/batchGetByIds）
    async batchGetUsersByIds(userIds, options = {}) {
      if (!userIds || userIds.length === 0) {
        return null;
      }
      try {
        const res = await this.$post("/user/batchGetByIds", userIds, {
          showLoading: options.showLoading !== undefined ? options.showLoading : false,
        });
        if (res && res.code === 200 && res.data && res.data.length > 0) {
          return res.data;
        }
        if (options.showError !== false) {
          uni.showToast({ title: "获取好友信息失败", icon: "none" });
        }
      } catch (e) {
        console.error("[店铺页] 批量查询好友信息失败", e);
        if (options.showError !== false) {
          uni.showToast({ title: "获取好友信息失败", icon: "none" });
        }
      }
      return null;
    },
    async bindReferrer(referralCode) {
      if (!referralCode) return;
      try {
        const res = await this.$post('/commission/bind-referrer', {
          referralCode: referralCode
        }, { showLoading: false, showError: false });
        if (res && res.code === 200) {
          console.log('[店铺页] 绑定推荐人成功');
          uni.removeStorageSync('referral_code');
        } else {
          console.log('[店铺页] 绑定推荐人失败:', res && res.msg);
        }
      } catch (e) {
        console.error('[店铺页] 绑定推荐人异常:', e);
      }
    },
    // 异步方法 - 3秒超时
    async getAlbumSettingsAsync() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      try {
        const timeoutPromise = new Promise((_, reject) =>
          setTimeout(() => reject(new Error("Timeout")), 3000)
        );
        const response = await Promise.race([
          shopPageGet(this, "/user/album/settings", { userId: this.userId }, { showLoading: false }),
          timeoutPromise,
        ]);
        if (!isShopTaskActive(this, taskGeneration)) return;

        if (response && response.data) {
          const visibility = response.data.albumVisibility;
          if (visibility === 0) {
            this.albumVisibility = "所有人可见";
          } else if (visibility === 1) {
            this.albumVisibility = "密码访问";
          }
        }
      } catch (error) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("获取相册设置失败或超时:", error);
      }
    },

    async logShopVisitAsync() {
      try {
        if (!this.userId) return;

        // 不再做本地去重：每次进入/刷新页面都上报一次，重复请求由后端毫秒级防抖吸收。
        const timeoutPromise = new Promise((_, reject) =>
          setTimeout(() => reject(new Error("Timeout")), 3000)
        );

        const res = await Promise.race([
          this.$post(
            "/visit/shop",
            {
              shopUserId: Number(this.userId) || this.userId,
              pageUrl: `/subpages/user/user?userId=${this.userId}`,
              deviceType: this.getVisitDeviceType(),
            },
            { showLoading: false }
          ),
          timeoutPromise,
        ]);

        if (res && res.success !== false) {
          // 本地原地 +1：访问成功即显示 N+1，避免重新拉接口导致人气值来回跳变闪烁。
          // 权威值由后续 checkPushStatus 的 loadShopVisitCount 以 max 合并为准。
          const current = this.normalizeShopStatValue(this.shopVisitCount);
          if (current !== null) {
            this.shopVisitCount = current + 1;
            this.persistShopHeaderStatsCache();
          } else {
            // 尚未展示过人气值时仍需拉取一次权威值
            await this.loadShopVisitCount(true);
          }
        }
      } catch (error) {
        console.warn("记录访问失败或超时:", error);
        await this.loadShopVisitCount(true);
      }
    },

    async processFollowStatusAsync(isScan) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      try {
        const targetId = this.getFollowTargetId(this.userId);
        if (!targetId) return;
        if (!this.userId) {
          this.userId = targetId;
        }
        const timeoutPromise = new Promise((_, reject) =>
          setTimeout(() => reject(new Error("Timeout")), 3000)
        );

        const followed = await Promise.race([this.markFlag(targetId), timeoutPromise]);
        if (!isShopTaskActive(this, taskGeneration)) return;

        this.checkSubscriptionStatusAsync();

        // 访问他人店铺且未关注时，默认自动关注
        if (!followed && !this.markContent) {
          this.handleAutoFollow();
        }
      } catch (error) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("处理关注状态失败或超时:", error);
      }
    },

    async loadUserInfoAsync(force) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      try {
        const tasks = [this.info(force)];
        if (this.currentUserId || uni.getStorageSync("token")) {
          tasks.push(this.loadCurrentUserProfile());
        }
        await Promise.all(tasks);
        if (!isShopTaskActive(this, taskGeneration)) return;
      } catch (error) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("加载用户信息失败或超时:", error);
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        if (!this._shopPageDisposed) this.storefrontProfileSettled = true;
      }
    },

    async loadCurrentUserProfileAsync() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      try {
        const timeoutPromise = new Promise((_, reject) =>
          setTimeout(() => reject(new Error("Timeout")), 3000)
        );

        await Promise.race([this.loadCurrentUserProfile(), timeoutPromise]);
        if (!isShopTaskActive(this, taskGeneration)) return;
      } catch (error) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("加载用户资料失败或超时:", error);
      }
    },

    async shopcategoryAsync() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      try {
        const timeoutPromise = new Promise((_, reject) =>
          setTimeout(() => reject(new Error("Timeout")), 3000)
        );

        await Promise.race([this.shopcategory(), timeoutPromise]);
        if (!isShopTaskActive(this, taskGeneration)) return;
      } catch (error) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("加载分类失败或超时:", error);
      }
    },

    async checkPushStatusAsync(force) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (this.shopHeaderStatsLoading) return;
      if (!force && this.lastShopHeaderStatsLoadedAt && Date.now() - this.lastShopHeaderStatsLoadedAt < 3000) {
        return;
      }
      try {
        this.shopHeaderStatsLoading = true;
        const timeoutPromise = new Promise((_, reject) =>
          setTimeout(() => reject(new Error("Timeout")), 3000)
        );

        await Promise.race([this.checkPushStatus(), timeoutPromise]);
        if (!isShopTaskActive(this, taskGeneration)) return;
        this.lastShopHeaderStatsLoadedAt = Date.now();
      } catch (error) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("检查推送状态失败或超时:", error);
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        this.shopHeaderStatsLoading = false;
      }
    },

    clearProductListFallbackTimer() {
      if (this.productListFallbackTimer) {
        clearShopPageTask(this, this.productListFallbackTimer);
        this.productListFallbackTimer = null;
      }
    },
    scheduleProductListFallback(reason) {
      if (!isShopTaskActive(this)) return;
      this.clearProductListFallbackTimer();
      this.productListFallbackTimer = scheduleShopPageTask(this, () => {
        this.productListFallbackTimer = null;
        this.ensureProductListLoaded(reason);
      }, 300);
    },
    clearProductListWatchdogTimer() {
      if (this._productListWatchdogTimer) {
        clearShopPageTask(this, this._productListWatchdogTimer);
        this._productListWatchdogTimer = null;
      }
    },
    /**
     * 首屏商品列表看门狗。
     *
     * <p>加排序功能后首屏请求会在"口径变化（排序 / 风格 / 每页条数）"时被作废并重取；若作废后的
     * 新请求被 isLoading 守卫吞掉、或请求异常，isLoading 会永久停在 true，之后所有列表请求都
     * 直接返回，商品区就一直空白。这里超时兜底：列表仍为空就复位状态并补拉一次（有次数上限，
     * 避免接口持续异常时反复请求）。</p>
     */
    scheduleProductListWatchdog() {
      if (!isShopTaskActive(this)) return;
      this.clearProductListWatchdogTimer();
      this._productListWatchdogTimer = scheduleShopPageTask(this, () => {
        this._productListWatchdogTimer = null;
        if (this.activeTab !== "product" || this.albumLocked) return;
        if (Array.isArray(this.dynamicList) && this.dynamicList.length > 0) return;
        const retries = Number(this._productListWatchdogRetries || 0);
        if (retries >= PRODUCT_LIST_WATCHDOG_MAX_RETRIES) return;
        this._productListWatchdogRetries = retries + 1;
        console.warn("[shopList] 首屏列表看门狗兜底重试:", this._productListWatchdogRetries);
        this.isLoading = false;
        this.isRefreshing = false;
        this.productListLoadingMode = "";
        this.productListRequestedOnce = false;
        this.pageNo = 1;
        this.hasMore = true;
        this.restartProductListRequest().catch(() => {
          console.warn("[shopList] 看门狗兜底重试失败");
        });
      }, PRODUCT_LIST_WATCHDOG_MS);
    },
    ensureProductListLoaded(reason) {
      if (this.activeTab !== "product" || this.albumLocked) return;
      if (!this.userId && !this.getEffectiveShareShopLink()) return;
      if (this.isLoading) return;
      if (Array.isArray(this.dynamicList) && this.dynamicList.length > 0) return;
      // 首屏列表为空才补偿。加排序功能后首屏响应可能被后续口径变化作废，列表会停在空白，
      const attempts = Number(this._productListFallbackAttempts || 0);
      if (attempts >= PRODUCT_LIST_FALLBACK_MAX_ATTEMPTS) return;
      this._productListFallbackAttempts = attempts + 1;

      console.warn("[shopList] 补偿触发商品加载:", reason);
      this.pageNo = 1;
      this.hasMore = true;
      this.productListRequestedOnce = false;
      this.restartProductListRequest().catch((error) => {
        console.warn("[shopList] 补偿加载失败:", error);
      });
    },

    /**
     * 拉完整店铺主页（装修/主题/签名）。
     * @param {boolean} force 是否强制刷新（绕过长效缓存）
     * @param {number} timeoutMs 超时毫秒数；首屏传更短的值，避免主题接口拖住出内容
     */
    async loadShopHomeAsync(force, timeoutMs = 3000) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      try {
        const timeoutPromise = new Promise((_, reject) =>
          setTimeout(() => reject(new Error("Timeout")), timeoutMs)
        );

        await Promise.race([this.loadShopHome(force), timeoutPromise]);
        if (!isShopTaskActive(this, taskGeneration)) return;
      } catch (error) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("加载店铺信息失败或超时:", error);
        // 主题请求不能阻塞商品列表。接口恢复后 loadShopHome 仍会按真实 theme 切换。
        this.shopStyleFallbackReady = true;
      }
      // 需求11.1-26：同步访客按钮登录模式配置（无论本次是网络返回还是命中缓存都同步一次；
      // 字段缺失时保持 mode=1 = 老的登录引导行为，不会报错）
      this.syncButtonLoginConfigFromShopHome();
      // 店铺排序配置（productSort）随店铺资料下发：这里显式应用一次，
      this.applyShopSortFromProfile();
      // 优化：推荐商品图片延迟加载 -100ms
      // 首屏先渲染商品 ID/名字/价格框架，图片在 200ms 后异步加载
      this.scheduleRecommendProductImageLoad();
    },

    // 需求11.1-26：从 /public/shop/{shopLink} 的响应（已存入 this.shopHome）里取
    // buttonLoginMode / buttonJumpAppId / buttonJumpPaths 存到 data，供 ensureLoginForGuest 使用。
    // 解析口径统一在 utils/shopLinkButtonLogin.js（商品详情页用同一份），
    // 任何异常或字段缺失都保守回退到 mode=1（需要登录），绝不因此报错。
    syncButtonLoginConfigFromShopHome() {
      const config = normalizeButtonLoginConfig(this.shopHome);
      this.buttonLoginMode = config.buttonLoginMode;
      this.buttonJumpAppId = config.buttonJumpAppId;
      this.buttonJumpPaths = config.buttonJumpPaths;
    },

    scheduleRecommendProductImageLoad() {
      if (this.storefrontMode) return;
      // 避免多次调用
      if (this.recommendImageLoadScheduled) return;
      this.recommendImageLoadScheduled = true;

      // 延迟 200ms 加载推荐商品图片，首屏无需等待
      setTimeout(() => {
        if (this.shopHome && this.shopHome.products && Array.isArray(this.shopHome.products)) {
          // 检查是否已有图片 URL，若无则触发补充加载
          const productsNeedingImages = this.shopHome.products.filter(p => !p.productImg);
          if (productsNeedingImages.length > 0) {
            // 触发异步图片加载，但不阻塞首屏
            this.loadRecommendProductImages();
          }
        }
        this.recommendImageLoadScheduled = false;
      }, 200);
    },

    async loadRecommendProductImages() {
      try {
        if (!this.shopHome || !this.shopHome.products) return;
        const products = this.shopHome.products;
        const productIds = products
          .filter(p => p.productId && !p.productImg)
          .map(p => p.productId);
        if (productIds.length === 0) return;
        // 批量获取图片 URL（一次批量请求替代逐商品补图请求）；接口失败时
        // fetchProductImages 返回 {}，走原有渲染时懒加载回退，无副作用。
        const batch = this.$imageBatch;
        if (!batch || typeof batch.fetchProductImages !== "function") return;
        const imagesMap = await batch.fetchProductImages(productIds);
        if (!imagesMap || typeof imagesMap !== "object") return;
        products.forEach((p) => {
          if (!p || !p.productId) return;
          const entry = imagesMap[String(p.productId)];
          if (entry && (entry.thumbnail || entry.original) && !p.productImg) {
            this.$set(p, "productImg", entry.thumbnail || entry.original);
          }
        });
      } catch (e) {
        console.warn("加载推荐商品图片失败:", e);
      }
    },

    async checkSubscriptionStatusAsync() {
      try {
        if (
          !this.userId ||
          String(this.userId) === String(this.currentUserId)
        )
          return;

        const timeoutPromise = new Promise((_, reject) =>
          setTimeout(() => reject(new Error("Timeout")), 3000)
        );

        await Promise.race([
          this.$get(
            "/push/subscription/status",
            { shopUserId: this.userId },
            { showLoading: false }
          ),
          timeoutPromise,
        ]);
      } catch (error) {
        console.warn("检查订阅状态失败或超时:", error);
      }
    },

    // 处理顶部标签切换
    handleTopTabChange(index) {
      this.currentTabIndex = index;
      // 确保在商品标签页
      this.activeTab = "product";
      // 通知Product组件更新标签
      this.$nextTick(() => {
        if (this.$refs.productRef) {
          this.$refs.productRef.handleTabChange(index);
        }
      });
    },
    handleOpenSpec({
      item,
      mode
    }) {
      const action = mode === "buy" ? "buy" : "cart";
      if (!this.ensureLoginForGuest(action)) return;
      this.currentSpecProduct = item;
      this.$nextTick(() => {
        if (this.$refs.selectSpecDialog) {
          this.$refs.selectSpecDialog.open(mode);
        }
      });
    },
    handleUpdateCurrentSpecProduct(updatedProduct) {
      this.currentSpecProduct = updatedProduct;
    },
    // ===== 需求11.1 档口批发风格：档口视图的事件转发（复用页面既有数据/加购/跳转逻辑） =====
    onStallSearch(payload) {
      const keyword = String((payload && payload.keyword) || "").trim();
      this.keyword = keyword;
      this.stallKeywordActive = !!keyword;
      this.reloadProductListForFilter();
    },
    onStallSort(payload) {
      const nextSortType = payload && payload.sortType === "price" ? "price" : "time";
      const nextAscending = !!(payload && payload.priceAscending);
      this.currentSortType = nextSortType;
      this.currentPriceAscending = nextAscending;
      this.reloadProductListForFilter();
    },
    onStallCategory(payload) {
      const list = Array.isArray(payload) ? payload : [];
      this.searchForm.categoryList = list;
      this.categoryIds = (list.map((x) => x && x.id).filter((id) => id != null)).join(",");
      this.reloadProductListForFilter();
    },
    // 需求11.1-28 档口风格2：品牌栏选中/取消品牌 → 带 brand 重新拉列表（服务端按商品名包含品牌名筛选）
    onStallBrand(payload) {
      const brand = String((payload && payload.brand) || "").trim();
      this.stallBrand = brand;
      this.reloadProductListForFilter();
    },
    onStallOpenSpec(payload) {
      this.handleOpenSpec(payload || {});
    },
    onStallDetail(item) {
      const target = item && typeof item === "object" ? item : {};
      const productId = getProductId(target) || target.id || target.productId || target.product_id;
      if (!productId) return;
      const shopLink = this.getEffectiveShareShopLink();
      const url = shopLink
        ? buildShareShopUrl("/subpages/shop/productDetail/productDetail", {
          id: productId,
          userId: this.userId || "",
          shopLink,
          from: "share",
        })
        : `/subpages/shop/productDetail/productDetail?id=${productId}`;
      // 需求 8：档口视图的商品点击与普通商品列表共用“商品详情”门控；
      // 模式2 直接把当前商品详情 URL 作为跳转目标，避免落到不带 id 的静态默认页。
      if (!this.ensureLoginForGuest("product_detail", { pathOverride: url })) return;
      uni.navigateTo({
        url,
        fail: () => {
          uni.showToast({ title: "跳转失败，请重试", icon: "none" });
        },
      });
    },
    // 离开档口分支时还原档口搜索词与品牌筛选，避免影响其他展示方式的列表
    resetStallKeywordFilter() {
      const hadStallFilter = this.stallKeywordActive || !!this.stallBrand;
      this.stallBrand = "";
      if (!hadStallFilter) return;
      this.stallKeywordActive = false;
      this.keyword = "";
      if (this.activeTab === "product" && this.effectiveCurrentStyle !== "stall") {
        this.reloadData();
      }
    },
    // 获取相册私密性设置
    async getAlbumSettings() {
      try {
        const response = await this.$get(
          "/user/album/settings",
          { userId: this.userId },
          {
            showLoading: false,
          }
        );

        if (response && response.data) {
          // 0: 所有人可见, 1: 密码访问
          const visibility = response.data.albumVisibility;

          if (visibility === 0) {
            this.albumVisibility = "所有人可见";
          } else if (visibility === 1) {
            this.albumVisibility = "密码访问";
          }
        }
      } catch (error) {
        console.error("获取相册设置失败:", error);
        // 默认设置为所有人可见
        this.albumVisibility = "所有人可见";
      }
    },
    getVisitDeviceType() {
      // #ifdef H5
      return "h5";
      // #endif
      // #ifdef APP-PLUS
      return "app";
      // #endif
      // #ifdef MP-WEIXIN
      return "miniapp";
      // #endif
      return "unknown";
    },
    async checkSubscriptionStatus() {
      if (!this.userId || String(this.userId) === String(this.currentUserId))
        return;
      try {
        const res = await this.$get(
          "/push/subscription/status",
          { shopUserId: this.userId },
          { showLoading: false }
        );
        if (res && res.code === 200 && res.data) {
          this.isSubscribedNewProduct = !!res.data.subscribed;
        }
      } catch (e) {
        console.warn("获取订阅状态失败", e);
      }
      if (!this.newProductTmplId) {
        try {
          const tmplRes = await this.$get(
            "/push/subscription/template-id",
            {},
            { showLoading: false }
          );
          if (tmplRes && tmplRes.code === 200 && tmplRes.data) {
            this.newProductTmplId = tmplRes.data;
          }
        } catch (e) { }
      }
    },
    subscribeNewProduct() {
      if (!this.userId) return;
      // #ifdef MP-WEIXIN
      const tmplId = this.newProductTmplId;
      if (!tmplId) {
        this.doSubscribe(this.userId, 1);
        return;
      }
      wx.requestSubscribeMessage({
        tmplIds: [tmplId],
        success: (subRes) => {
          let acceptCount = 0;
          Object.keys(subRes).forEach((key) => {
            if (subRes[key] === "accept") acceptCount++;
          });
          this.doSubscribe(this.userId, Math.max(acceptCount, 1));
        },
        fail: () => {
          this.doSubscribe(this.userId, 1);
        },
      });
      // #endif
      // #ifndef MP-WEIXIN
      this.doSubscribe(this.userId, 1);
      // #endif
    },
    async doSubscribe(shopUserId, count) {
      if (this.isSubscribedNewProduct) {
        this.isSubscribedNewProduct = false;
        uni.showToast({ title: "已取消订阅", icon: "none" });
      } else {
        this.isSubscribedNewProduct = true;
        uni.showToast({
          title: "订阅成功",
          icon: "success",
        });
      }

      return
      try {
        if (this.isSubscribedNewProduct) {
          // 后端 NewProductSubscriptionController: @PostMapping("/unsubscribe/{shopUserId}")，
          // shopUserId 走路径段（原写法放在 options.params 里，uni.request 封装不支持该选项 → 参数丢失）
          await this.$post(
            `/push/subscription/unsubscribe/${shopUserId}`,
            {}
          );
          this.isSubscribedNewProduct = false;
          uni.showToast({ title: "已取消订阅", icon: "none" });
        } else {
          // 同上：@PostMapping("/subscribe/{shopUserId}")，无请求体字段；
          // count 只被 POST /push/subscription/add-count/{shopUserId}?count=N 接受，subscribe 不读它。
          await this.$post(
            `/push/subscription/subscribe/${shopUserId}`,
            {}
          );
          this.isSubscribedNewProduct = true;
          uni.showToast({
            title: "订阅成功，上新时将通知您",
            icon: "success",
          });
        }
      } catch (e) {
        uni.showToast({ title: "操作失败", icon: "none" });
      }
    },
    toDisplayUrl(pathOrUrl) {
      if (!pathOrUrl) return "";
      const raw = String(pathOrUrl).trim();
      if (!raw) return "";
      if (/^https?:\/\//i.test(raw)) return raw;
      if (raw.startsWith(uploadUrl)) return raw;
      /* 本地/临时路径：不可拼 CDN，否则轮播预览不显示 */
      if (/^wxfile:\/\//i.test(raw)) return raw;
      if (/^file:\/\//i.test(raw)) return raw;
      if (/^blob:/i.test(raw)) return raw;
      if (/^data:/i.test(raw)) return raw;
      if (raw.startsWith("/static/") || raw.startsWith("static/")) return raw;

      let cleaned = raw;
      if (cleaned.startsWith("/api/files/")) {
        cleaned = cleaned.substring("/api/files/".length);
      } else if (cleaned.startsWith("api/files/")) {
        cleaned = cleaned.substring("api/files/".length);
      }
      if (cleaned.startsWith("/files/")) {
        cleaned = cleaned.substring("/files/".length);
      } else if (cleaned.startsWith("files/")) {
        cleaned = cleaned.substring("files/".length);
      }
      cleaned = cleaned.replace(/^\/?uploads\//, "");
      cleaned = cleaned.replace(/^\/+/, "");
      return `${uploadUrl}${cleaned}`;
    },
    getHeaderThumbnailUrl(originalUrl) {
      const url = String(originalUrl || "").trim();
      if (!url) return "";
      // 【2026-10-29 修复｜店铺头部图空白】原来这里把本地图片改写成
      // /api/files/thumb/720/images/... 去取缩略图，但图片服务（本地假 CDN:19999、
      // 线上宝塔静态站点）只映射了 /api/files/images/，该路径必然 404，
      // 头部背景/头像等图片就显示不出来。这里直接返回原图地址。
      // 说明：`getListThumbUrl` 已在 2026-10-29 改为对本地图片返回原图，这里保留兜底调用。
      return getListThumbUrl(url, uploadUrl, 720) || url;
    },
    applyShopHeader(header) {
      if (!header || typeof header !== "object") return;
      this.shopHeader = header;

      const currentHome =
        this.shopHome && typeof this.shopHome === "object"
          ? this.shopHome
          : {};
      const backgroundUrl = header.backgroundUrl
        ? String(header.backgroundUrl).trim()
        : "";
      const headerHasShopDesc = Object.prototype.hasOwnProperty.call(header, "shopDesc");
      this.shopHome = {
        ...currentHome,
        shopId: currentHome.shopId || header.shopId,
        shopName: header.shopName || currentHome.shopName,
        shopDesc: headerHasShopDesc
          ? String(header.shopDesc || "").trim()
          : (currentHome.shopDesc || ""),
        shopLogo: header.shopLogo || currentHome.shopLogo,
        shopLink: header.shopLink || currentHome.shopLink,
        theme: header.theme || currentHome.theme,
        banner: backgroundUrl
          ? [backgroundUrl]
          : (Array.isArray(currentHome.banner) ? currentHome.banner : []),
        bannerDocIds: header.backgroundDocId
          ? [header.backgroundDocId]
          : (Array.isArray(currentHome.bannerDocIds) ? currentHome.bannerDocIds : []),
      };

      const ownerUserId = header.ownerUserId || "";
      if (!this.userId && ownerUserId) {
        this.userId = String(ownerUserId);
      }
      this.userInfo = {
        ...(this.userInfo || {}),
        nickname: header.ownerNickname || (this.userInfo && this.userInfo.nickname) || "",
        avatarUrl: header.ownerAvatar ? this.toDisplayUrl(header.ownerAvatar) : (this.userInfo && this.userInfo.avatarUrl) || "",
        shopLink: header.shopLink || (this.userInfo && this.userInfo.shopLink) || "",
      };
      if (header.ownerAvatar) {
        this.shopOwnerAvatarResolved = true;
      }
      if (headerHasShopDesc) {
        this.signatureShopSourceResolved = true;
      }
      this.headerBgLoaded = false;
      this.shopStyleResolved = this.canResolveShopStyle(this.shopHome);
      this.syncShareShopLinkFromShopHome(header.shopLink || "");
    },
    // 同步套用轻量店铺头部缓存（与 loadShopHeader 的缓存分支一致），供首帧在首个 await 前
    // 直接拿到店主头像/昵称/店名，避免默认头像/"店铺"先渲染再切换造成的顶部闪动。
    applyCachedShopHeader() {
      const storedShopLink = this.getEffectiveShareShopLink();
      const useLink = !!(storedShopLink && (this.fromShare || !this.userId));
      if ((!useLink && !this.userId) || (useLink && !storedShopLink)) {
        return;
      }
      const identity = useLink ? `link_${storedShopLink}` : `user_${this.userId || ""}`;
      const cacheKey = `shop_header_data_${identity}`;
      const CACHE_TTL = 30 * 60 * 1000;
      try {
        const cached = uni.getStorageSync(cacheKey);
        if (
          cached &&
          cached.data &&
          Date.now() - Number(cached.ts || 0) < CACHE_TTL
        ) {
          this.applyShopHeader(cached.data);
        }
      } catch (e) { /* 缓存读取失败不阻塞首屏 */ }
    },
    async loadShopHeader(force) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (this.shopHeaderLoading) return this.shopHeader;
      const storedShopLink = this.getEffectiveShareShopLink();
      const useLink = !!(storedShopLink && (this.fromShare || !this.userId));
      const identity = useLink
        ? `link_${storedShopLink}`
        : `user_${this.userId || ""}`;
      if ((!useLink && !this.userId) || (useLink && !storedShopLink)) {
        return null;
      }

      const cacheKey = `shop_header_data_${identity}`;
      const CACHE_TTL = 30 * 60 * 1000;
      if (!force) {
        try {
          const cached = uni.getStorageSync(cacheKey);
          if (
            cached &&
            cached.data &&
            Date.now() - Number(cached.ts || 0) < CACHE_TTL
          ) {
            this.applyShopHeader(cached.data);
            // 缓存中的真实签名用于首帧显示，同时继续请求轻量接口刷新最新值。
          }
        } catch (e) {}
      }

      this.shopHeaderLoading = true;
      try {
        const url = useLink
          ? `/shop/header/link/${encodeURIComponent(storedShopLink)}`
          : `/shop/header/user/${encodeURIComponent(this.userId)}`;
        const res = await shopPageGet(this, url, {}, {
          showLoading: false,
          showError: false,
        });
        if (!isShopTaskActive(this, taskGeneration)) return;
        const header = res && res.data ? res.data : null;
        if (header) {
          this.applyShopHeader(header);
          try {
            uni.setStorageSync(cacheKey, { data: header, ts: Date.now() });
          } catch (e) {}
        }
        return header;
      } catch (e) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("[店铺头部] 轻量接口加载失败，继续使用完整店铺接口", e);
        return null;
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        this.shopHeaderLoading = false;
      }
    },
    async loadShopHome(force) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      const now = Date.now();
      if (this.shopHomeLoading) return;
      if (!force && now - (this.lastShopHomeFetchAt || 0) < 1200) return;

      const storedShopLink = this.getEffectiveShareShopLink();
      // 缓存策略：未强刷时优先用缓存，TTL 30 分钟内直接命中、不发请求
      const cacheKey = this.fromShare && storedShopLink
        ? `shop_home_data_public_${storedShopLink}`
        : `shop_home_data_${this.userId || "mine"}`;
      // 需求1（H5 链接店铺档口模式）：公开短链（客户打开链接）这条路径必须每次都能拿到最新
      // shopHome.theme —— 它决定渲染「档口」还是「经典」布局。
      //
      // 背景：下面 TTL 24h 的本地缓存命中后，原先只要距上次写入不足 SHOP_HOME_SWR_INTERVAL
      // （5 分钟）就直接 return、一个请求都不发。商家刚切了"档口"，客户在这 5 分钟内打开同一
      // 链接命中的仍是旧 theme 的缓存 → 显示旧风格，被当成"切换没生效"。
      //
      // 为什么这里选择"每次校验"而不是"给缓存存个版本号"：theme 只存在于接口响应里，服务端
      // 的 theme 有没有变，前端在不发请求的前提下无法得知（本地存的版本号同样来自旧响应，
      // 拿它比对等于自己跟自己比）。因此最可靠的方案是：缓存照旧先渲染（首屏速度不变），
      // 但公开短链路径不再做"间隔内不请求"的短路，始终发一次后台校验请求，响应回来立刻用
      // 新 theme 重算布局。后端已在 theme 变更时清掉该店铺的公开首页 SWR 缓存，所以这次请求
      // 拿到的必然是最新值；代价只是公开页每次打开多一次轻量 GET（服务端 Redis 缓存兜底）。
      // 店主自身视角（shop_home_data_{userId}）保持原有 SWR 行为不变。
      const mustRevalidateShopStyle = !!(this.fromShare && storedShopLink);
      let cachedEntry = null;
      try {
        cachedEntry = uni.getStorageSync(cacheKey) || null;
      } catch (e) { }
      // 兼容旧缓存（直接存 shopHome 对象，没有 ts 包裹）
      if (cachedEntry && typeof cachedEntry === "object" && !("data" in cachedEntry && "ts" in cachedEntry)) {
        cachedEntry = { data: cachedEntry, ts: 0 };
      }

      if (!force && cachedEntry && cachedEntry.data && (now - (cachedEntry.ts || 0) < SHOP_HOME_CACHE_TTL)) {
        // 长效缓存：TTL 24h 内直接命中，先用缓存立即渲染，不发接口。
        this.shopHome = cachedEntry.data;
        this.applyDecoratePreviewIfNeeded();
        this.syncShareShopLinkFromShopHome();
        this.applyPublicShopOwnerInfo();
        this.lastShopHomeFetchAt = now;
        const cacheCanResolveStyle = this.canResolveShopStyle(this.shopHome);
        this.shopStyleResolved = cacheCanResolveStyle;
        if (cacheCanResolveStyle) {
          this.signatureShopSourceResolved = true;
          // SWR：TTL 内命中但距上次写入已超过刷新间隔时，继续走下方网络分支
          // 后台静默拉新（不阻塞已渲染的缓存界面，请求成功后覆盖缓存）；
          // 刷新间隔内直接返回，不发请求。
          // 例外：公开短链（需求1）必须每次都校验 theme，见 mustRevalidateShopStyle 说明。
          if (!mustRevalidateShopStyle && now - (cachedEntry.ts || 0) < SHOP_HOME_SWR_INTERVAL) {
            return;
          }
        }
      }

      // 优化：复用 shopHeader 的轻量字段立即渲染，不阻塞商品列表
      // shopHeader 包含 shopId/shopName/shopLink/shopAvatar 等，足以支撑首屏头部
      if (!this.shopHome && this.shopHeader && !force) {
        // 先用 header 字段临时渲染，待完整 shopHome 返回后再补充详情
        this.shopHome = {
          ...this.shopHeader,
          // 先给空或默认值，避免等待完整 shopHome
        };
        this.applyPublicShopOwnerInfo();
        this.shopStyleResolved = true;
        // 但仍需继续拉完整 shopHome 补充推荐商品等非关键信息
      }

      this.lastShopHomeFetchAt = now;
      this.shopHomeLoading = true;

      // 过期但有旧缓存：stale-while-revalidate，先渲染，再静默拉新
      if (!this.shopHome && cachedEntry && cachedEntry.data) {
        this.shopHome = cachedEntry.data;
        this.applyDecoratePreviewIfNeeded();
        this.syncShareShopLinkFromShopHome();
        this.applyPublicShopOwnerInfo();
        this.applyShopHomeStats();
      }

      try {
        if (!this.userId && !(this.fromShare && storedShopLink)) return;
        if (
          !this.guestShopMode &&
          this.currentUserId &&
          String(this.userId) === String(this.currentUserId)
        ) {
          const res = await shopPageGet(this,
            "/shop",
            {
              shopId: "mine",
            },
            {
              showLoading: false,
            }
          );
          if (!isShopTaskActive(this, taskGeneration)) return;
          this.shopHome = res && res.data ? res.data : null;
          this.applyDecoratePreviewIfNeeded();
          this.syncShareShopLinkFromShopHome();
          this.applyPublicShopOwnerInfo();
          this.applyShopHomeStats();
          if (this.shopHome) {
            try {
              uni.setStorageSync(cacheKey, { data: this.shopHome, ts: Date.now() });
            } catch (e) { }
          }
          this.shopStyleResolved = true;
          return;
        }
        const shopLink =
          storedShopLink
            ? storedShopLink
            : this.userInfo && this.userInfo.shopLink
            ? String(this.userInfo.shopLink).trim()
            : "";
        if (!shopLink) {
          this.shopHome = null;
          this.shopStyleResolved = false;
          return;
        }
        const url = this.fromShare && shopLink
          ? `/public/shop/${encodeURIComponent(shopLink)}`
          : `/shop/${encodeURIComponent(shopLink)}`;
        const res = await shopPageGet(this, url, {}, { showLoading: false });
        if (!isShopTaskActive(this, taskGeneration)) return;
        this.shopHome = res && res.data ? res.data : null;
        this.applyDecoratePreviewIfNeeded();
        // 甲方 2026-09-23：这一步拿到的 res 是「客户打开的那个后缀」的数据（其 linkTitle 就是
        // 该后缀自己的生效值）。紧接着 syncShareShopLinkFromShopHome 一旦发现响应里的 shopLink
        // （店铺当前后缀）与客户打开的后缀不一致，就会 redirectTo 到当前后缀并重新拉一次数据，
        // 于是标题被当前后缀的值/管理端默认值顶掉 —— 所以跳转前先把入口后缀的 SEO 值记下来，
        // 由 applyH5LinkMeta 在跳转后优先使用（实测 /rexkghy8 配了「你好」却显示「平台设置1」）。
        // 同后缀进店（无跳转）时记录与响应一致，取值结果不变。
        this.rememberEntryLinkMeta(shopLink);
        this.syncShareShopLinkFromShopHome(shopLink);
        this.applyPublicShopOwnerInfo();
        this.applyShopHomeStats();
        if (this.shopHome) {
          try {
            uni.setStorageSync(cacheKey, { data: this.shopHome, ts: Date.now() });
          } catch (e) { }
        }
      } catch (e) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        // SWR 后台刷新失败时保留已有缓存界面，不清空已渲染数据
        if (!cachedEntry || !cachedEntry.data) {
          this.shopHome = null;
        }
        this.applyDecoratePreviewIfNeeded();
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        this.shopHomeLoading = false;
        this.shopStyleResolved = this.canResolveShopStyle(this.shopHome);
        // 兜底：风格解析失败也必须放行渲染。否则访客/分享场景下 shopHome 为空或
        // 无法解析 theme 时，shopStyleResolved 与 shopStyleFallbackReady 均为 false，
        // shopStyleReady 永远不成立，页面会永远卡在"加载中"。
        // 真实 theme 返回后 loadShopHome 仍会按 theme 自动切换视图。
        if (!this.shopStyleResolved) {
          this.shopStyleFallbackReady = true;
        }
        this.signatureShopSourceResolved = true;
        // 换肤：店铺首页数据就绪后加载皮肤配置（幂等，按 userId 去重）
        this.loadShopSkinConfig();
      }
    },
    /** 加载一键换肤配置：参照 decorateShop.vue，读 /shop/decorate/{userId} 的 skinConfig（JSON 字符串）。
     *  仅店主装修时写入；访客/分享进店若接口不可读则静默降级为无皮肤。 */
    applyShopSkinConfig(raw) {
      if (this.storefrontMode) { this.skinConfig = null; return; }
      if (this._shopPageDisposed) return;
      let parsed = null;
      try { parsed = typeof raw === 'string' ? (raw.trim() ? JSON.parse(raw) : null) : raw; }
      catch (error) { console.warn('[店铺换肤] 配置解析失败，使用默认配色', error); }
      this.skinConfig = parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : null;
      this._skinConfigLoadedFor = String(this.userId);
    },
    async loadShopSkinConfig(force = false) {
      if (this.storefrontMode) return;
      const uid = this.userId;
      if (!uid || this._shopPageDisposed) return;
      if (!force && (this._skinConfigLoadingFor === String(uid) || this._skinConfigLoadedFor === String(uid))) return;
      const request = this._skinConfigRequest = (this._skinConfigRequest || 0) + 1;
      this._skinConfigLoadingFor = String(uid);
      try {
        const res = await this.$get(`/shop/decorate/${uid}`, {}, { showLoading:false, showError:false });
        if (this._shopPageDisposed || request !== this._skinConfigRequest || String(uid) !== String(this.userId)) return;
        if (!res || res.code !== 200 || !res.data) throw new Error('皮肤配置暂不可读');
        this.applyShopSkinConfig(res.data.skinConfig);
      } catch (e) {
        if (!this._shopPageDisposed && request === this._skinConfigRequest && String(uid) === String(this.userId)) this.skinConfig = null;
      } finally {
        if (request === this._skinConfigRequest) this._skinConfigLoadingFor = '';
      }
    },
    async loadCurrentUserProfile() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      // in-flight 去重：onLoad 与 onShow 会在极短时间内多次触发本方法
      // （loadUserInfoAsync / loadCurrentUserProfileAsync 内部也会调用），
      // 复用同一飞行中的请求，避免冷启动时 /user/profile 被重复请求 2~3 次
      if (this._profileRequestPromise) {
        return this._profileRequestPromise;
      }
      const requestPromise = this._doLoadCurrentUserProfile();
      this._profileRequestPromise = requestPromise;
      try {
        await requestPromise;
        if (!isShopTaskActive(this, taskGeneration)) return;
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        this._profileRequestPromise = null;
      }
    },
    async _doLoadCurrentUserProfile() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      const hasToken = !!uni.getStorageSync("token");
      const storageUserInfo = uni.getStorageSync("userInfo") || {};
      const fallbackNickname =
        storageUserInfo.nickname ||
        storageUserInfo.userName ||
        storageUserInfo.username ||
        "未登录";
      const fallbackAvatar = this.resolveAvatarUrl(storageUserInfo);
      this.currentUserProfile = {
        nickname: fallbackNickname,
        avatarUrl: fallbackAvatar || "",
      };
      this.currentUserAvatarResolved = !!fallbackAvatar;
      if (!this.currentUserId && !hasToken) return;
      try {
        const res = await shopPageGet(this, "/user/profile", {}, {
          showLoading: false,
          showError: false,
        });
        if (!isShopTaskActive(this, taskGeneration)) return;
        if (res && res.code === 200 && res.data) {
          const data = res.data;
          const profileUserId = data.id || data.userId || data.userID || data.uid || "";
          if (profileUserId && !this.currentUserId) {
            this.currentUserId = profileUserId;
          }
          // 分享进店（shopLink-only）场景不能拿当前登录用户回填 userId：
          // 店主身份应由店铺资料/loadShopHeader 解析，回填会导致访客看到自己的头像昵称。
          // 非分享进店（自己访问自己/常规进店）userId 本就应为当前登录用户，保持原逻辑。
          if (
            !this.fromShare &&
            profileUserId &&
            (!this.userId || String(this.userId) === String(profileUserId))
          ) {
            this.userId = profileUserId;
          }
          let avatarUrl = this.resolveAvatarUrl(data);
          this.currentUserProfile = {
            nickname: data.nickname || fallbackNickname,
            avatarUrl: avatarUrl || "",
          };
          this.currentUserAvatarResolved = true;
          if (
            this.fromShare &&
            this.currentUserId &&
            this.userId &&
            String(this.userId) === String(this.currentUserId)
          ) {
            this.userInfo = {
              ...(this.userInfo || {}),
              ...data,
              nickname: data.nickname || (this.userInfo && this.userInfo.nickname) || fallbackNickname,
              userAvatar: avatarUrl || (this.userInfo && this.userInfo.userAvatar) || "",
            };
          }
        }
      } catch (e) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("加载当前用户资料失败:", e);
        this.currentUserAvatarResolved = true;
        this.currentUserProfile = {
          ...this.currentUserProfile,
          avatarUrl: this.currentUserProfile.avatarUrl || "",
        };
      }
    },
    toggleMyMenu() {
      console.log("=====");
      this.showMyMenu = !this.showMyMenu;
      console.log(this.showMyMenu);
      if (this.showMyMenu) {
        this.$nextTick(() => {
          // this.updateMyMenuPosition();
        });
      }
    },
    noop() { },
    updateMyMenuPosition() {
      try {
        const query = uni.createSelectorQuery().in(this);
        query
          .select(".my-avatar-entry")
          .boundingClientRect((rect) => {
            if (!rect) return;
            const sys = uni.getSystemInfoSync();
            const windowWidth = sys.windowWidth || 375;

            const right = Math.max(8, windowWidth - rect.right);
            const top = rect.bottom + 6;
            this.myMenuPos = {
              top: `${top}px`,
              right: `${right}px`,
            };
          })
          .exec();
      } catch (e) {
        console.error("更新菜单位置失败", e);
      }
    },
    closeMyMenu() {
      this.showMyMenu = false;
    },
    goMyOrders() {
      this.closeMyMenu();
      if (!this.ensureLoginForGuest("orders")) return;
      const token = uni.getStorageSync("token");
      if (!token) {
        uni.navigateTo({
          url: "/subpages/login/login",
        });
        return;
      }

      uni.navigateTo({
        url: "/subpages/order/order",
        fail: (err) => {
          console.error("跳转订单页失败", err);
          uni.showToast({
            title: "跳转失败，请重试",
            icon: "none",
          });
        },
      });
    },
    async photoSearch() {
      console.log("[image-search] shop camera tapped");
      this.imageSearchTrace = createImageSearchTrace("shop");
      if (this.shareShopBrowseMode) {
        this.openGuestImagePicker();
        return;
      }
      const token = uni.getStorageSync("token");
      if (!token) {
        uni.showToast({
          title: "请先登录",
          icon: "none",
        });
        uni.navigateTo({
          url: "/subpages/login/login",
        });
        return;
      }

      // 检查VIP权益（带超时兜底，见 ensureImageSearchVip()）
      if (!(await this.ensureImageSearchVip())) {
        console.warn("[image-search] shop VIP 权益未通过：来源弹窗不弹（已弹 VIP 提示）");
        return;
      }
      console.log("[image-search] shop vip passed");

      // 统一自定义弹窗（iOS/Android/H5/小程序样式一致）
      // 登录用户入口：清掉可能残留的访客标记，避免路由到访客分支
      this.pendingGuestPick = false;
      this.openNativeImageSourceSheet();
    },
    /**
     * 搜图 VIP 权益检查（带超时兜底）。
     *
     * 需求5「搜图按钮点不动」：裸 await getconfig() 在接口抛错或长时间 pending 时
     * 会让整个函数静默退出——弹窗不弹、也没有任何提示。这里与首页
     * pages/index/index.vue 的 ensureImageSearchVip() 保持一致：
     * 1.5 秒拿不到结果就放行，异常也放行，保证最坏情况一定弹出上传来源弹窗。
     */
    async ensureImageSearchVip() {
      try {
        const vipRelease = this.$refs.vip_release;
        if (!vipRelease || typeof vipRelease.getconfig !== "function") return true;
        const checkPromise = Promise.resolve(vipRelease.getconfig(IMAGE_SEARCH_BENEFIT_NAME));
        const timeoutPromise = new Promise((resolve) => {
          setTimeout(() => resolve(true), 1500);
        });
        return !!(await Promise.race([checkPromise, timeoutPromise]));
      } catch (error) {
        console.warn("[image-search] vip check failed, continue search", error);
        return true;
      }
    },
    /**
     * 打开「图片来源」弹窗。
     * 小程序：原生 showActionSheet（基准）；苹果端（APP-PLUS）：共用组件 ImageSearchSourceSheet，
     * 两者文案与样式一致（见 mixins/imageSearchSourceSheet.js）。
     * 选中后交给 handleImageSourceSelect(key) 统一处理（camera / album / wechatFile）。
     */
    async openNativeImageSourceSheet() {
      // 统一走 mixin：弹窗打不开时（仅原生路径可能）给一次提示，不再静默 return
      const key = await this.openImageSearchSourceSheet();
      if (key) this.handleImageSourceSelect(key);
    },
    handleImageSourceSelect(key) {
      // 访客（分享浏览）入口：无 VIP 校验，相册/拍照走访客专用逻辑
      if (this.pendingGuestPick) {
        this.pendingGuestPick = false;
        if (key === "camera") {
          this.pickGuestCameraImage();
          return;
        }
        if (key === "wechatFile") {
          this.handleWechatFileUpload();
          return;
        }
        if (key === "album") {
          this.chooseGuestAlbumImage();
        }
        return;
      }
      if (key === "camera") {
        // 拍照 - 跳转到自定义相机页面
        uni.navigateTo({
          url: "/subpages/shop/camera/camera",
          success: (navRes) => {
            try {
              const channel =
                navRes && navRes.eventChannel
                  ? navRes.eventChannel
                  : null;
              if (channel && channel.on) {
                channel.on("cameraImage", (filePath) => {
                  this.handleCameraImage(filePath);
                });
              }
            } catch (e) { }
          },
        });
        return;
      }
      if (key === "wechatFile") {
        this.handleWechatFileUpload();
        return;
      }
      if (key !== "album") return;
      this.chooseAlbumMediaForImageSearch();
    },
    /**
     * 从微信聊天选择图片/视频搜图。
     *
     * 【2026-10-30 需求「APP 补齐【从微信聊天选择】图片选项」】三分支：
     *   · 微信小程序（基准，逻辑不变）：原生 wx.chooseMessageFile，count:1；
     *   · App：微信未向 App 开放读聊天文件的能力，改走「借道自家小程序」
     *     （建一次性导入会话 → URL Scheme 唤起微信小程序导入页 → 用户选聊天图片并确认
     *      → 回 App 取回文件），见 handleWechatChatImportOnApp / utils/wxImportSession.js；
     *   · H5：保持原有提示（不在本次范围）。
     */
    handleWechatFileUpload() {
      // #ifdef MP-WEIXIN
      uni.chooseMessageFile({
        count: 1,
        type: "all",
        extensionType: ["jpg", "jpeg", "png", "gif", "bmp", "webp", "mp4", "mov", "m4v", "avi", "3gp", "wmv", "flv"],
        success: (fileRes) => {
          const file = fileRes && fileRes.tempFiles && fileRes.tempFiles[0];
          if (!file || !file.path) return;
          if (!this.imageSearchTrace) this.imageSearchTrace = createImageSearchTrace("shop-wechat-file");
          markImageSearchStage(this.imageSearchTrace, "selection");
          const mediaType = this.getMediaType(file, file.path);
          this.uploadAndSearchImage(file.path, mediaType, file, mediaType);
        },
        fail: () => {
          // 用户取消选择不提示
        },
      });
      // #endif
      // #ifdef APP-PLUS
      this.handleWechatChatImportOnApp();
      // #endif
      // #ifdef H5
      uni.showToast({ title: "请在小程序端从微信聊天选择", icon: "none" });
      // #endif
    },

    // #ifdef APP-PLUS
    /**
     * App 端：从微信聊天导入一张图片后直接搜图（店铺页入口）。
     *
     * <p>与小程序端 count:1 的单图链路等价：取回的文件已经是本地临时路径，
     * 直接交给 {@link #uploadAndSearchImage}（同样的埋点阶段、同样的上传识别流程）。
     * 未装微信 / 会话过期 / 用户没在小程序里点「确认导入」都会 toast 一次，不静默。</p>
     */
    async handleWechatChatImportOnApp() {
      if (!this.imageSearchTrace) this.imageSearchTrace = createImageSearchTrace("shop-wechat-file");
      markImageSearchStage(this.imageSearchTrace, "selection");
      const imported = await importOneImageSearchFileFromWechat();
      if (!imported || !imported.ok) {
        const message = (imported && imported.message) || "没有收到从微信导入的图片，请重试";
        uni.showToast({ title: message, icon: "none" });
        return;
      }
      this.uploadAndSearchImage(imported.file.tempFilePath, "image", imported.file, "image");
    },
    // #endif
    chooseAlbumMediaForImageSearch() {
      if (typeof uni.chooseMedia === "function") {
        uni.chooseMedia({
          count: 1,
          mediaType: ["image", "video"],
          sourceType: ["album"],
          success: (mediaRes) => {
            const media = normalizeImageSearchMedia(mediaRes);
            if (!media.ok) {
              uni.showToast({
                title: media.message,
                icon: "none",
              });
              return;
            }
            markImageSearchStage(this.imageSearchTrace, "selection");
            this.uploadAndSearchImage(media.filePath, media.mediaType, media.file, media.sourceMediaType);
          },
          fail: (err) => {
            const searchError = getImageSearchError(err, "选择失败");
            if (!searchError.silent) uni.showToast({ title: searchError.message, icon: "none" });
          },
        });
        return;
      }

      uni.chooseImage({
        count: 1,
        sizeType: ["compressed"],
        sourceType: ["album"],
        success: (imgRes) => {
          const tempFilePath = imgRes.tempFilePaths && imgRes.tempFilePaths[0];
          this.uploadAndSearchImage(tempFilePath);
        },
        fail: (err) => {
          const searchError = getImageSearchError(err, "选择失败");
          if (!searchError.silent) uni.showToast({ title: searchError.message, icon: "none" });
        },
      });
    },
    handleCameraImage(filePath) {
      if (!this.imageSearchTrace) this.imageSearchTrace = createImageSearchTrace("shop-camera");
      markImageSearchStage(this.imageSearchTrace, "selection");
      this.uploadAndSearchImage(filePath, "image", null, "image", "full");
    },
    getMediaType(file, filePath) {
      const rawType = file && (file.fileType || file.type);
      if (rawType === "video" || rawType === "image") return rawType;
      const ext = String(filePath || "").split("?")[0].split(".").pop().toLowerCase();
      return ["mp4", "mov", "m4v", "avi", "3gp", "webm"].includes(ext) ? "video" : "image";
    },
    getShopImageSearchVisibleUserIds() {
      return this.userId ? String(this.userId) : "";
    },
    shouldUsePublicShopApi() {
      return this.fromShare && !!this.getEffectiveShareShopLink() && !this.isOwner;
    },
    normalizeShopStatValue(value) {
      const num = Number(value);
      return Number.isFinite(num) ? num : null;
    },
    /** 统计是否已加载到真实数值（number 即视为已加载，含 0）。未被 normals 到(null/undefined/空串)表示接口未返回/未调用/故障，视为无数据不展示数字。 */
    hasPositiveStatValue(value) {
      return typeof value === "number";
    },
    statsNumber(value) {
      // null/undefined/空串尚未加载：显示占位符；真实数字（含 0）才显示。
      if (value === null || value === undefined || value === "") return "-";
      const n = this.normalizeShopStatValue(value);
      return n === null ? "-" : n;
    },
    mergeShopVisitCount(nextValue) {
      const normalizedNext = this.normalizeShopStatValue(nextValue);
      if (normalizedNext === null) return this.shopVisitCount;
      const current = this.normalizeShopStatValue(this.shopVisitCount);
      if (current === null) {
        this.shopVisitCount = normalizedNext;
        return this.shopVisitCount;
      }
      this.shopVisitCount = Math.max(current, normalizedNext);
      return this.shopVisitCount;
    },
    getShopHeaderStatsCacheKey() {
      const publicShopLink = this.shouldUsePublicShopApi()
        ? this.getEffectiveShareShopLink()
        : "";
      if (publicShopLink) {
        return `shop_stats_public_${publicShopLink}`;
      }
      return this.userId ? `shop_stats_${this.userId}` : "";
    },
    hasCompleteShopHeaderStats() {
      return typeof this.pushStatus?.todayDynamicCount === "number"
        && typeof this.pushStatus?.totalDynamicCount === "number"
        && typeof this.shopVisitCount === "number";
    },
    restoreCachedShopHeaderStats() {
      const cacheKey = this.getShopHeaderStatsCacheKey();
      if (!cacheKey) return false;
      try {
        const cachedEntry = uni.getStorageSync(cacheKey);
        if (!cachedEntry || typeof cachedEntry !== "object") return false;
        const cachedAt = Number(cachedEntry.ts || 0);
        if (cachedAt && Date.now() - cachedAt > SHOP_HEADER_STATS_CACHE_TTL) {
          return false;
        }
        const cachedData = cachedEntry.data && typeof cachedEntry.data === "object"
          ? cachedEntry.data
          : cachedEntry;
        const cachedPushStatus = cachedData.pushStatus && typeof cachedData.pushStatus === "object"
          ? cachedData.pushStatus
          : cachedData;
        return this.applyShopHeaderStats({
          totalDynamicCount: cachedPushStatus.totalDynamicCount,
          todayDynamicCount: cachedPushStatus.todayDynamicCount,
          shopVisitCount: cachedData.shopVisitCount
        }, false);
      } catch (e) {
        return false;
      }
    },
    persistShopHeaderStatsCache() {
      if (!this.hasCompleteShopHeaderStats()) return;
      const cacheKey = this.getShopHeaderStatsCacheKey();
      if (!cacheKey) return;
      try {
        uni.setStorageSync(cacheKey, {
          data: {
            pushStatus: {
              totalDynamicCount: this.pushStatus.totalDynamicCount,
              todayDynamicCount: this.pushStatus.todayDynamicCount,
            },
            shopVisitCount: this.shopVisitCount,
          },
          ts: Date.now(),
        });
      } catch (e) {
        /* 缓存失败不影响接口数据展示 */
      }
    },
    applyShopHeaderStats(stats = {}, shouldPersist = true, isAuthoritative = false) {
      let updated = false;
      const nextPushStatus = {
        ...(this.pushStatus || {})
      };
      if (Object.prototype.hasOwnProperty.call(stats, "totalDynamicCount")) {
        const value = this.normalizeShopStatValue(stats.totalDynamicCount);
        // 非权威来源（缓存/shopHome）只填补空缺，不覆盖已展示的数字，避免多来源来回改写闪烁；
        // 权威来源（stats/summary）总是覆盖为最新值。
        if (isAuthoritative || nextPushStatus.totalDynamicCount == null) {
          nextPushStatus.totalDynamicCount = value;
          updated = true;
        }
      }
      if (Object.prototype.hasOwnProperty.call(stats, "todayDynamicCount")) {
        const value = this.normalizeShopStatValue(stats.todayDynamicCount);
        if (isAuthoritative || nextPushStatus.todayDynamicCount == null) {
          nextPushStatus.todayDynamicCount = value;
          updated = true;
        }
      }
      if (updated) {
        // 权威来源（stats/summary）一旦加载，缓存/shopHome 等非权威来源不得覆盖动态数字，避免数字来回跳变闪烁。
        // shopVisitCount 走 mergeShopVisitCount 的 max 合并，不受此限制。
        if (!isAuthoritative && this.shopHeaderStatsAuthoritative) {
          updated = false;
        } else {
          this.pushStatus = nextPushStatus;
          if (isAuthoritative) {
            this.shopHeaderStatsAuthoritative = true;
          }
        }
      }
      if (Object.prototype.hasOwnProperty.call(stats, "shopVisitCount")) {
        // 访问日志仍在提交时也先展示摘要值，提交完成后通过 max 合并为最新人气。
        this.mergeShopVisitCount(stats.shopVisitCount);
        updated = true;
      }
      if (updated && shouldPersist && this.hasCompleteShopHeaderStats()) {
        this.persistShopHeaderStatsCache();
      }
      return updated;
    },
    applyShopHomeStats() {
      if (!this.shopHome || typeof this.shopHome !== "object") return false;
      const stats = {};
      if (this.normalizeShopStatValue(this.shopHome.totalDynamicCount) !== null) {
        stats.totalDynamicCount = this.shopHome.totalDynamicCount;
      }
      if (this.normalizeShopStatValue(this.shopHome.todayDynamicCount) !== null) {
        stats.todayDynamicCount = this.shopHome.todayDynamicCount;
      }
      if (this.normalizeShopStatValue(this.shopHome.shopVisitCount) !== null) {
        stats.shopVisitCount = this.shopHome.shopVisitCount;
      }
      // shouldPersist=false：shopHome 里的统计数据可能是过期的，不能写进统计缓存，
      // 否则会污染后续首帧展示的权威值。showHome 仅为占位，权威值由 stats/summary 提供。
      return Object.keys(stats).length ? this.applyShopHeaderStats(stats, false) : false;
    },
    async tryLoadShopHeaderStatsSummary() {
      try {
        const publicShopLink = this.shouldUsePublicShopApi()
          ? this.getEffectiveShareShopLink()
          : "";
        if (!publicShopLink && !this.userId) return false;
        const url = publicShopLink
          ? `/public/shop/${encodeURIComponent(publicShopLink)}/stats/summary`
          : "/shop/stats/summary";
        const params = publicShopLink
          ? {}
          : {
              userId: Number(this.userId) || this.userId,
            };
        const res = await this.$get(url, params, {
          showLoading: false,
          showError: false,
        });
        if (!res || res.code !== 200 || !res.data) return false;
        // stats/summary 是唯一权威来源：成功即标记，后续缓存/shopHome 不得覆盖
        return this.applyShopHeaderStats(res.data, true, true);
      } catch (e) {
        return false;
      }
    },
    getEffectiveShareShopLink() {
      const candidates = [
        this.shareShopLink,
        this.shopHome && this.shopHome.shopLink,
        this.userInfo && this.userInfo.shopLink,
        getShareShopLink()
      ];
      for (let i = 0; i < candidates.length; i++) {
        const v = candidates[i] == null ? "" : String(candidates[i]).trim();
        if (v) return v;
      }
      return "";
    },
    /**
     * 当前 URL 是否是「路径段即相册后缀」的 H5 店铺短链入口（如 /uv4f782y）。
     *
     * 与 utils/h5ShopEntry.js#getH5ShortLinkFromPath 保持同一份判定口径；
     * 这里单独实现是为了让 created 阶段（此时还没 import 到实例方法链）能用，
     * 语义与 h5ShopEntry 完全一致：无斜杠、无点、非保留首段、符合后缀字符集。
     * @returns {Boolean}
     */
    isH5ShopShortLinkEntry() {
      // #ifdef H5
      try {
        const pathname = String((window.location && window.location.pathname) || "");
        const normalized = pathname.replace(/^\/+|\/+$/g, "");
        if (!normalized) return false;
        if (normalized.indexOf("/") >= 0 || normalized.indexOf(".") >= 0) return false;
        if (/^(api|static|assets|pages|subpages|uni_modules)$/i.test(normalized)) return false;
        return /^[A-Za-z0-9_-]{3,64}$/.test(normalized);
      } catch (e) {
        return false;
      }
      // #endif
      return false;
    },
    normalizeFollowState(value) {
      if (value === true || value === 1 || value === "1" || value === "true") return true;
      if (value === false || value === 0 || value === "0" || value === "false" || value == null) return false;
      if (typeof value === "object") {
        return !!(
          value.followed ||
          value.isFollowed ||
          value.follow ||
          value.following ||
          value.subscribed ||
          value.markContent
        );
      }
      return !!value;
    },
    getFollowTargetId(id) {
      const candidates = [
        id,
        this.userId,
        this.getShopOwnerIdFromShopHome(),
        this.userInfo && this.userInfo.userId
      ];
      for (let i = 0; i < candidates.length; i++) {
        const value = candidates[i];
        if (value !== undefined && value !== null && String(value).trim()) {
          return String(value).trim();
        }
      }
      return "";
    },
    getFollowCacheKey(id) {
      const targetId = this.getFollowTargetId(id);
      if (!targetId) return "";
      const currentUserId = this.currentUserId || getCurrentUserId();
      if (!currentUserId) return "";
      return `${String(currentUserId).trim()}:${targetId}`;
    },
    readCachedFollowState(id) {
      try {
        const key = this.getFollowCacheKey(id);
        if (!key) return null;
        const cache = uni.getStorageSync(SHOP_FOLLOW_STATE_KEY) || {};
        if (!Object.prototype.hasOwnProperty.call(cache, key)) return null;
        const entry = cache[key];
        if (entry && typeof entry === "object") {
          const at = Number(entry.at || 0);
          if (at && Date.now() - at > SHOP_FOLLOW_STATE_TTL) return null;
          return entry.followed === true;
        }
        return entry === true;
      } catch (e) {
        return null;
      }
    },
    applyCachedFollowState(id) {
      const cached = this.readCachedFollowState(id);
      if (cached === null) return null;
      this.setFollowState(cached, { id, cache: false });
      return cached;
    },
    writeCachedFollowState(id, followed) {
      try {
        const key = this.getFollowCacheKey(id);
        if (!key) return;
        const cache = uni.getStorageSync(SHOP_FOLLOW_STATE_KEY) || {};
        cache[key] = {
          followed: !!followed,
          at: Date.now()
        };
        uni.setStorageSync(SHOP_FOLLOW_STATE_KEY, cache);
      } catch (e) { }
    },
    setFollowState(value, options = {}) {
      const followed = this.normalizeFollowState(value);
      this.markContent = followed;
      if (options.cache !== false) {
        this.writeCachedFollowState(options.id, followed);
      }
      return followed;
    },
    getShopOwnerIdFromShopHome() {
      const shopHome = this.shopHome || {};
      const candidates = [
        shopHome.userId,
        shopHome.ownerId,
        shopHome.ownerUserId,
        shopHome.shopUserId,
        shopHome.merchantUserId,
        shopHome.sellerUserId,
        shopHome.createUserId,
        shopHome.creatorUserId
      ];
      for (let i = 0; i < candidates.length; i++) {
        const value = candidates[i];
        if (value !== undefined && value !== null && String(value).trim()) {
          return String(value).trim();
        }
      }
      return "";
    },
    async ensureSharedShopOwnerId() {
      const shopOwnerId = this.getShopOwnerIdFromShopHome();
      const existingId =
        this.userId ||
        shopOwnerId ||
        (!this.fromShare && this.userInfo && this.userInfo.userId);
      if (existingId) {
        this.userId = String(existingId).trim();
        return this.userId;
      }

      const shopLink = this.getEffectiveShareShopLink();
      if (!shopLink) return "";

      try {
        const res = await this.$get("/shop/contact-user-id", { shopLink }, {
          showLoading: false,
          showError: false,
        });
        const nextUserId = res && res.data
          ? (typeof res.data === "object"
            ? (res.data.userId || res.data.id || res.data.contactUserId)
            : res.data)
          : "";
        if (nextUserId) {
          this.userId = String(nextUserId).trim();
          this.userInfo = {
            ...(this.userInfo || {}),
            userId: this.userId
          };
          updateShareShopSession({
            shopLink,
            userId: this.userId
          });
        }
      } catch (e) {
        console.warn("获取分享店铺店主失败:", e);
      }
      return this.userId || "";
    },
    async tryAutoFollowFromShare() {
      if (!this.fromShare || this.autoFollowHandled) return;
      if (!uni.getStorageSync("token")) {
        console.log("[自动关注] 跳过：未登录（店铺页落地）");
        return;
      }

      const ownerId = await this.ensureSharedShopOwnerId();
      if (!ownerId) {
        console.log("[自动关注] 跳过：拿不到分享者 id（店铺页落地）");
        return;
      }

      const currentUserId = this.currentUserId || getCurrentUserId();
      if (currentUserId && String(ownerId) === String(currentUserId)) {
        console.log("[自动关注] 跳过：分享的是自己（店铺页落地）userId=" + ownerId);
        return;
      }

      this.autoFollowHandled = true;
      console.log("[自动关注] 触发：店铺页落地自动关注 userId=" + ownerId);
      await this.processFollowStatusAsync(false);
    },
    syncShareShopLinkFromShopHome(requestedShopLink) {
      if (!this.fromShare) return;
      const shopLink = this.shopHome && this.shopHome.shopLink
        ? String(this.shopHome.shopLink).trim()
        : this.getEffectiveShareShopLink();
      if (!shopLink) return;
      const oldShopLink = requestedShopLink == null ? "" : String(requestedShopLink).trim();
      this.shareShopLink = shopLink;
      updateShareShopSession({
        shopLink,
        userId: this.userId
      });
      if (oldShopLink && oldShopLink !== shopLink) {
        uni.redirectTo({
          url: buildShareShopUrl("/subpages/user/user", {
            shopLink,
            userId: this.userId
          })
        });
      }
    },
    applyPublicShopOwnerInfo() {
      if (!this.fromShare || !this.shopHome) return;
      const next = {
        ...(this.userInfo || {})
      };
      if (this.shopHome.ownerNickname) {
        next.nickname = this.shopHome.ownerNickname;
      }
      if (this.shopHome.ownerAvatar) {
        next.userAvatar = this.shopHome.ownerAvatar;
      }
      // 需求7「店铺界面展示 VIP 标识」：公开店铺接口新增 ownerIsVip / ownerVipIconUrl。
      // 分享进店时 info() 会直接 return，拿不到 /user/profile/{userId} 的 isVip，
      // 只能从这里映射，否则 ShopDecorateView 的 VIP 标识永远不会显示。
      // 老后端没有这两个字段时保持原值，不影响既有渲染。
      if (this.shopHome.ownerIsVip !== undefined && this.shopHome.ownerIsVip !== null) {
        next.isVip = this.shopHome.ownerIsVip === true || Number(this.shopHome.ownerIsVip) === 1 ? 1 : 0;
      }
      if (this.shopHome.ownerVipIconUrl) {
        next.vipIconUrl = this.shopHome.ownerVipIconUrl;
      }
      if (this.shopHome.shopName) {
        next.shopName = this.shopHome.shopName;
        if (!next.nickname) {
          next.nickname = this.shopHome.shopName;
        }
      }
      if (this.shopHome.shopLogo) {
        next.shopLogo = this.shopHome.shopLogo;
        if (!next.userAvatar) {
          next.userAvatar = this.shopHome.shopLogo;
        }
      }
      if (this.shopHome.shopDesc) {
        next.shopDesc = this.shopHome.shopDesc;
      }
      if (this.shopHome.theme) {
        next.theme = this.shopHome.theme;
      }
      const publicShopLink = this.shopHome.shopLink || this.getEffectiveShareShopLink();
      if (publicShopLink) {
        next.shopLink = publicShopLink;
      }
      // 需求11.1-21：公开店铺接口（PublicShopHomeDTO.shopQrCode）返回的是**店主已存的小程序码**
      // （后端只回读 shop_info 存量，不触发生成）。链接店铺场景把它带进 userInfo，
      // 让 ShareModal 的分享海报能渲染店主码；店主没生成过码时后端给 null，
      // 这里就不写，ShareModal 保持"暂无法生成二维码"明确空态。
      const publicShopQrCode =
        this.shopHome.shopQrCode || this.shopHome.shop_qr_code || "";
      if (publicShopQrCode) {
        next.shopQrCode = publicShopQrCode;
      }
      const ownerId = this.getShopOwnerIdFromShopHome();
      if (ownerId && (!this.currentUserId || String(ownerId) !== String(this.currentUserId))) {
        this.userId = ownerId;
        this.applyCachedFollowState(ownerId);
      }
      if (!next.userId && this.userId) {
        next.userId = this.userId;
      }
      this.userInfo = next;
      if (this.resolveAvatarUrl(next)) {
        this.shopOwnerAvatarResolved = true;
      }
      this.applyH5LinkMeta();
      // 【2026-10-29 修正｜外链访客置顶区空白】首屏发起置顶请求的那一刻，外链访客往往还没有
      // userId / shopLink（要等这份 /public/shop/{后缀} 回来才知道店主是谁），那次请求会被跳过；
      // 店铺数据落定后在这里补拉一次（仅 H5，且本轮没拉过才发，见 retryPinnedProductsIfNeeded）。
      this.retryPinnedProductsIfNeeded();
    },

    /**
     * 首屏没拉到置顶时补拉一次（仅 H5 有意义：端上必须要有 userId 才能取数）。
     *
     * 幂等：本轮已经请求过（_pinnedRequested=true）就不再发；取数条件不满足也不发。
     * 触发点：/public/shop/{后缀} 数据落定后（applyPublicShopOwnerInfo）—— 此时 userId 与
     * 店铺链接都已确定，公开置顶接口可以正常取到数据。
     */
    retryPinnedProductsIfNeeded() {
      // #ifdef H5
      if (this._pinnedRequested) return;
      if (!this.shouldFetchPinnedProducts()) return;
      this.fetchPinnedProducts(1);
      // #endif
    },
    /**
     * 甲方 2026-09-23：把「客户实际打开的那个后缀」这次响应解析出的链接信息记下来，
     * 供 syncShareShopLinkFromShopHome 跳转之后（页面已按店铺当前后缀重新取数）
     * 的 applyH5LinkMeta 继续使用。记录在 utils/linkShopEntryMeta.js（H5 走 sessionStorage）。
     * @param {String} entryLink 客户实际打开的后缀（本次请求 /public/shop/{entryLink} 的后缀）
     */
    rememberEntryLinkMeta(entryLink) {
      if (!this.fromShare || !entryLink || !this.shopHome) return;
      try {
        rememberLinkShopEntryMeta(entryLink, this.shopHome);
      } catch (e) {
        console.warn("[链接店铺标题] 记录入口后缀链接信息失败:", e);
      }
    },
    /** 读取入口后缀记录（只读，读不到按"没有"处理） */
    getEntryLinkMetaSafe() {
      try {
        return getLinkShopEntryMeta();
      } catch (e) {
        return null;
      }
    },
    applyH5LinkMeta() {
      // #ifdef H5
      if (!this.fromShare || typeof document === "undefined") return;
      // 甲方 2026-09-23「H5 打开显示标题不是配的链接标题」修复：
      // 标题/图标/关键词/描述统一走 utils/linkShopEntryMeta.js 的优先级——
      //   ① 客户打开的后缀上商家自填的值（后端 requestedLink* / 该后缀的生效值）
      //   ② 当前后缀这一次响应里的生效值（＝原行为，商家没配就是管理端默认值）
      //   ③ 店铺名 / 昵称兜底（只有 ① ② 都没有时才用，绝不用兜底覆盖已有配置）
      const seo = resolveLinkShopSeo(this.shopHome, this.getEntryLinkMetaSafe());
      const currentLink = seo.currentLink || seo.entryLink || "";
      const fallbackTitle = this.shopHome && this.shopHome.shopName
        ? String(this.shopHome.shopName).trim()
        : this.userInfo && this.userInfo.nickname
          ? `${String(this.userInfo.nickname).trim()}的店铺`
          : "";
      const fallbackIcon = this.shopHome && this.shopHome.shopLogo
        ? String(this.shopHome.shopLogo).trim()
        : this.userInfo && this.userInfo.userAvatar
          ? String(this.userInfo.userAvatar).trim()
          : "";

      // 配置值优先；只有确实没有任何配置时才落到店铺名兜底。
      // 额外护栏：同一个后缀上已经用"配置值"设过标题后，后面的兜底值不许再把它改回店铺名。
      const configuredTitle = seo.title;
      const alreadyAppliedConfigured =
        !!this.h5LinkTitleApplied &&
        this.h5LinkTitleApplied.configured === true &&
        this.h5LinkTitleApplied.link === currentLink;
      if (configuredTitle) {
        this.setDocumentTitleIfChanged(configuredTitle);
        this.h5LinkTitleApplied = { link: currentLink, configured: true };
      } else if (fallbackTitle && !alreadyAppliedConfigured) {
        this.setDocumentTitleIfChanged(fallbackTitle);
        this.h5LinkTitleApplied = { link: currentLink, configured: false };
      }
      // 既没有配置也没有店铺名可兜底时什么都不写，保留浏览器原有标题（避免写空串）

      // 图标：商家 linkIcon → 店铺 logo / 头像兜底（保持原有行为，不在此处引入平台默认图标）
      const icon = seo.icon || fallbackIcon;
      if (icon) {
        let favicon = document.querySelector('link[rel~="icon"]');
        if (!favicon) {
          favicon = document.createElement("link");
          favicon.rel = "icon";
          document.head.appendChild(favicon);
        }
        // 同值短路：resolveLinkShopSeo 会被多次调用（shopHome 每次刷新都会触发），
        // 地址没变就不重复赋值，避免在 DevTools 里看到无意义的 repeated writes。
        const nextHref = this.resolveFaviconHref(icon);
        if (favicon.getAttribute("href") !== nextHref) {
          favicon.href = nextHref;
        }
      }

      // 需求11.1-1：管理端配置的「默认关键词 / 默认描述」必须在 H5 生效。
      // seo.keywords / seo.description 已是"生效值"（商家自填优先，商家为空回退管理端默认值），
      // 且入口后缀优先（见 utils/linkShopEntryMeta.js）；再补一层页面自身字段兜底
      // （店铺简介/店铺名），空值一律不写 meta，避免把已有内容覆盖成空串。
      const keywords = this.pickFirstText([
        seo.keywords,
        this.userInfo && this.userInfo.linkKeywords,
        this.shopHome && this.shopHome.shopName,
        this.userInfo && this.userInfo.nickname
      ]);
      const description = this.pickFirstText([
        seo.description,
        this.userInfo && this.userInfo.linkDescription,
        this.shopHome && this.shopHome.shopDesc,
        this.userInfo && this.userInfo.shopDesc
      ]);

      this.upsertDocumentMeta("keywords", keywords);
      this.upsertDocumentMeta("description", description);
      // #endif
    },
    /**
     * 需求11.1-1：取第一个非空文本（仅 H5 使用，平台无关实现，便于复用与测试）
     * @param {Array} values 候选值列表
     * @returns {string} 去空白后的第一个非空值，都没有则返回空串
     */
    pickFirstText(values) {
      const list = Array.isArray(values) ? values : [];
      for (let i = 0; i < list.length; i++) {
        const raw = list[i];
        if (raw === null || raw === undefined) continue;
        const text = String(raw).trim();
        if (text) return text;
      }
      return "";
    },
    /**
     * 需求（2026-10）「外链店铺页标题/关键字来回闪烁」：
     * 统一写 document.title 的入口，**同值不写**。
     *
     * 闪烁的成因不是"写了两次不同的值"，而是同一次进店过程中 applyH5LinkMeta 会被
     * shopHome 缓存命中、shopHeader 轻量占位、完整响应等多个路径各调用一次；
     * 每次无条件赋值会让浏览器把标签页标题重绘一遍（DevTools 里表现为连续的 title 变更）。
     * 这里做去重：算出来的标题与当前完全一致就直接跳过，保证一次进店只产生一次有效写入。
     *
     * 仅 H5 生效：小程序 / APP 没有 document.title，本方法不会被调用（调用点在 #ifdef H5 内）。
     * @param {String} title 目标标题（调用方保证非空；空串仍按"不写"处理，避免清空浏览器标题）
     */
    setDocumentTitleIfChanged(title) {
      // #ifdef H5
      if (typeof document === "undefined") return;
      const next = title === null || title === undefined ? "" : String(title).trim();
      if (!next) return;
      // 先记下"店铺页该显示的标题"：即使这一步因为同值被跳过（或守卫此刻已释放），
      // onShow 重新接管时也要靠它把标题回填回来（见 relockShopEntryTitle）。
      this._h5ShopEntryDesiredTitle = next;
      // 页面已不在前台（被内页压栈、onHide 已释放守卫）时只记录不写：
      // 此刻 document.title 属于内页，写店铺标题会把内页标题改错。
      if (this._h5ShopEntryVisible === false) return;
      if (document.title === next) return;
      // 店铺页 created 已接管 document.title（见 utils/h5TitleGuard.js），
      // 此时直接赋值会被守卫丢弃，必须走 forceSetTitle 才能真正写入。
      if (this._h5ShopEntryTitleLocked) {
        forceSetTitle(next);
        return;
      }
      document.title = next;
      // #endif
    },
    /**
     * 需求（2026-10）「访问店铺链接，页面标题、关键字来回闪烁」补充修复（2026-10-29）。
     *
     * 作用：把"接管 document.title"的时间窗从"整页生命周期"收窄为"店铺页可见期间"。
     *
     * 为什么需要：原实现只在 beforeDestroy 释放守卫。但 H5 里从店铺页 navigateTo 打开
     * 商品详情等内页时，店铺页实例仍留在页面栈中、不会触发销毁 → 守卫一直锁着 →
     * 内页按 pages.json 写的标签标题（如「商品详情」）被静默丢弃，浏览器标签页始终显示
     * 上一层店铺的链接标题。这既让内页标题失真，也等于把"全站标题不可写"扩散到了内页。
     *
     * 做法：onHide 调用 releaseShopEntryTitle() 释放；本方法在 onShow 里重新接管并把
     * 上一次算好的店铺标题回填一次——返回店铺页时 uni 可能刚用 pages.json 的「店铺」
     * 覆盖过标题，这里用 forceSetTitle 一次性纠正，不会产生来回跳（同值直接跳过）。
     *
     * 边界：只对"本页确实是店铺链接进店"（created 里已置位 _h5ShopEntryTitleLocked）生效；
     * 店主自己进店铺页、总站页面都不受影响。整段在 #ifdef H5 内，小程序 / APP 不参与编译。
     */
    relockShopEntryTitle() {
      // #ifdef H5
      if (!this._h5ShopEntryTitleLocked) return;
      try {
        // lockDocumentTitle 幂等：已锁定时只更新目标标题，不会重复包装描述符
        lockDocumentTitle(this._h5ShopEntryDesiredTitle || "");
      } catch (e) { /* 标题处理失败不影响页面 */ }
      // #endif
    },
    /**
     * 释放店铺页对 document.title 的接管（onHide / 销毁时调用）。
     * 幂等：未接管时无副作用；释放后立即恢复浏览器原生行为，内页可以正常改标题。
     */
    releaseShopEntryTitle() {
      // #ifdef H5
      // 注意：这里只释放守卫，不清 _h5ShopEntryTitleLocked —— 该标记表示"本页是店铺链接进店"，
      // 返回本页时 onShow 还要据此重新接管。
      if (!this._h5ShopEntryTitleLocked) return;
      try {
        unlockDocumentTitle();
      } catch (e) { /* ignore */ }
      // #endif
    },
    /**
     * favicon 地址归一化：管理端/商家上传的一般是绝对地址，但历史数据里也有相对路径。
     * 相对路径直接喂给 <link href> 会按 H5 当前域名解析（3.100xc.top/xxx → 404），
     * 所以 /static/ 开头的按站点根拼接，/api/ 开头的接 API 域名，其余交给浏览器原样处理。
     * 只用于"和当前 href 比较"，不改变写入的语义。
     * @param {String} url 原始图标地址
     * @returns {String} 可直接写入 link.href 的地址
     */
    resolveFaviconHref(url) {
      // #ifdef H5
      const raw = url === null || url === undefined ? "" : String(url).trim();
      if (!raw) return "";
      if (/^(https?:)?\/\//i.test(raw) || raw.indexOf("data:") === 0) return raw;
      if (raw.charAt(0) !== "/") return raw;
      try {
        if (raw.indexOf("/api/") === 0) {
          const apiBase = String(uploadUrl || baseURL || "").replace(/\/+$/, "");
          const origin = apiBase.replace(/\/api$/, "");
          return origin ? origin + raw : raw;
        }
        if (typeof window !== "undefined" && window.location) {
          return window.location.origin + raw;
        }
      } catch (e) {
        /* 取不到 origin 时原样返回，交给浏览器解析 */
      }
      return raw;
      // #endif
      return "";
    },
    /**
     * 需求11.1-1：写入/更新 <meta name="...">；content 为空时不写（也不创建空 meta），
     * 避免把 index.html 里已有的默认 meta 覆盖成空串。
     * 本方法只在 H5 分支被调用（调用点位于 #ifdef H5 内），非 H5 平台不会执行到这里。
     */
    upsertDocumentMeta(name, content) {
      // #ifdef H5
      if (!name || typeof document === "undefined") return;
      const value = content === null || content === undefined ? "" : String(content).trim();
      if (!value) return;
      let meta = document.querySelector(`meta[name="${name}"]`);
      if (!meta) {
        meta = document.createElement("meta");
        meta.setAttribute("name", name);
        document.head.appendChild(meta);
      }
      // 「关键字来回闪烁」同名问题：meta 内容没变就不重复写
      if (meta.getAttribute("content") === value) return;
      meta.setAttribute("content", value);
      // #endif
    },
    /**
     * 访客按钮统一门控。
     *
     * @param {string} actionName 按钮标识（与后端 ACTION_* 一致）
     * @param {Object} [options]
     * @param {string} [options.pathOverride] 动态目标路径（商品详情/时间组/转存等带参数场景）
     * @returns {boolean} true=允许继续原操作；false=本次点击已被登录引导或小程序跳转接管
     */
    ensureLoginForGuest(actionName, options = {}) {
      if (!this.guestShopMode) return true;
      // 需求 8：每个店铺独立选择模式；模式2 = 跳转小程序对应界面。
      // 微信小程序端直接跳；手机 H5 通过 /wx/urlScheme 唤起小程序；App/桌面 H5 仍走登录引导。
      let jumpToMiniProgram = false;
      // #ifdef MP-WEIXIN
      jumpToMiniProgram = this.buttonLoginMode === BUTTON_LOGIN_MODE_JUMP_MINI_PROGRAM;
      // #endif
      // #ifdef H5
      jumpToMiniProgram = this.buttonLoginMode === BUTTON_LOGIN_MODE_JUMP_MINI_PROGRAM;
      // #endif
      if (jumpToMiniProgram) {
        // 跳转细节统一放在 utils/shopLinkButtonLogin.js（与商品详情页共用一份口径）：
        // 配置了与当前小程序不同的 buttonJumpAppId 时用 navigateToMiniProgram 跨小程序跳，
        // 否则在本小程序内跳（tabBar 页用 switchTab）。H5 由 URL Scheme 负责唤起微信。
        // 关注/取消关注仍优先用“同一家店铺”的动态路径，其它按钮用调用方传入的 pathOverride。
        const pathOverride = (options && options.pathOverride) || this.resolveGuestButtonJumpPathOverride(actionName);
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
          },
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
          },
        });
        // #endif
        if (jumped) {
          // 已交由跳转处理，阻断原操作
          return false;
        }
      }
      this.showGuestLoginGuide(actionName, this.buttonLoginMode === BUTTON_LOGIN_MODE_JUMP_MINI_PROGRAM);
      return false;
    },
    /**
     * 模式2 的动态目标路径：关注 / 取消关注 → 本小程序里同一家店铺的店铺页（带进店参数）；
     * 其它 action 返回空串（继续用配置表 / 内置默认表）。
     */
    resolveGuestButtonJumpPathOverride(actionName) {
      if (actionName !== "follow" && actionName !== "unfollow") return "";
      return getGuestButtonFollowTargetPath({
        shopLink: this.getEffectiveShareShopLink(),
        userId: this.userId,
      });
    },
    // 原有登录引导逻辑（标题 / 描述 / updateShareShopSession 保持不变，仅模式2 的文案改成提示在小程序里操作）
    showGuestLoginGuide(actionName, miniProgramHint) {
      this.loginGuideTitle = miniProgramHint ? "请在微信小程序中打开" : "请先登录";
      this.loginGuideDesc = miniProgramHint ? "登录后可继续操作" : "登录后即可继续操作";
      try {
        updateShareShopSession({
          shopLink: this.getEffectiveShareShopLink(),
          userId: this.userId,
          action: actionName || "",
          redirect: this.getCurrentShareShopRoute()
        });
      } catch (e) { }
      this.showLoginGuide = true;
    },
    getCurrentShareShopRoute() {
      return buildShareShopUrl("/subpages/user/user", {
        userId: this.userId,
        shopLink: this.getEffectiveShareShopLink()
      });
    },
    handleLoginSuccess() {
      if (this.storefrontMode) { this.$emit('storefront-login-success'); return; }
      this.showLoginGuide = false;
      this.currentUserId = getCurrentUserId();
      this.loadCurrentUserProfile();
      Promise.all([
        this.loadUserInfoAsync(true),
        this.checkPushStatusAsync(true),
        this.refreshProductList({ showToast: false }),
      ]).catch(() => { });
    },
    openGuestImagePicker() {
      // 访客搜图入口：同样走统一自定义弹窗（iOS/Android/H5/小程序样式一致）
      this.pendingGuestPick = true;
      this.openNativeImageSourceSheet();
    },
    /** 访客拍照搜图（保持原有访客路径：直接上传搜索，不走 VIP 与主入口相机埋点） */
    pickGuestCameraImage() {
      uni.navigateTo({
        url: "/subpages/shop/camera/camera",
        success: (navRes) => {
          try {
            const channel = navRes && navRes.eventChannel ? navRes.eventChannel : null;
            if (channel && channel.on) {
              channel.on("cameraImage", (filePath) => {
                this.uploadAndSearchImage(filePath, "image", null, "image", "full");
              });
            }
          } catch (e) { }
        },
      });
    },
    chooseGuestAlbumImage() {
      const handleImage = (filePath, file, sourceMediaType = "image") => {
        if (!filePath) {
          uni.showToast({ title: "选择图片失败", icon: "none" });
          return;
        }
        this.uploadAndSearchImage(filePath, "image", file, sourceMediaType);
      };
      const handleFail = (err) => {
        if (!err || !err.errMsg || !err.errMsg.includes("cancel")) {
          uni.showToast({ title: "选择图片失败", icon: "none" });
        }
      };

      // #ifdef H5
      uni.chooseImage({
        count: 1,
        sizeType: ["compressed"],
        sourceType: ["album"],
        success: (imageRes) => {
          const filePath = imageRes.tempFilePaths && imageRes.tempFilePaths[0];
          const file = imageRes.tempFiles && imageRes.tempFiles[0];
          handleImage(filePath, file);
        },
        fail: handleFail,
      });
      return;
      // #endif

      // 需求：相册里要能选到视频，选中视频时上传「视频封面（第一帧）」去搜图，
      // 而不是把整个视频传上去（与登录用户/首页搜图入口保持一致）。
      if (typeof uni.chooseMedia === "function") {
        uni.chooseMedia({
          count: 1,
          mediaType: ["image", "video"],
          sourceType: ["album"],
          success: (mediaRes) => {
            const media = normalizeImageSearchMedia(mediaRes);
            if (!media.ok) {
              uni.showToast({ title: media.message, icon: "none" });
              return;
            }
            handleImage(media.filePath, media.file, media.sourceMediaType);
          },
          fail: handleFail,
        });
        return;
      }

      uni.chooseImage({
        count: 1,
        sizeType: ["compressed"],
        sourceType: ["album"],
        success: (imageRes) => {
          const filePath = imageRes.tempFilePaths && imageRes.tempFilePaths[0];
          const file = imageRes.tempFiles && imageRes.tempFiles[0];
          handleImage(filePath, file);
        },
        fail: handleFail,
      });
    },
    getGuestImageSize(file, filePath) {
      if (file && typeof file.size === "number") return Promise.resolve(file.size);
      return new Promise((resolve) => {
        if (!filePath || !uni.getFileSystemManager) {
          resolve(0);
          return;
        }
        try {
          uni.getFileSystemManager().getFileInfo({
            filePath,
            success: (res) => resolve(Number(res.size) || 0),
            fail: () => resolve(0)
          });
        } catch (e) {
          resolve(0);
        }
      });
    },
    async uploadAndSearchImage(filePath, mediaType = "image", file, sourceMediaType = mediaType, queryVariant = "") {
      if (!filePath) return;

      if (this.shareShopBrowseMode) {
        return this.uploadAndSearchGuestImage(filePath, mediaType, file, sourceMediaType, queryVariant);
      }
      if (!this.userId) {
        uni.showToast({
          title: "店铺信息加载失败，请重试",
          icon: "none",
        });
        return;
      }

      this.activeTab = "product";
      this.scrollTop = 0;
      clearImageSearchResult();
      // 需求9（口径纠正）：新一轮选图/重试先把上一次的提示清掉，避免残留
      this.clearImageSearchTip();
      if (!this.imageSearchTrace) this.imageSearchTrace = createImageSearchTrace("shop");

      const loadingSequence = startImageSearchLoading({
        title: "识别中...",
        mask: true,
      });
      // 需求9：入口页统一收口遮罩——成功/空结果/失败/超时都要关，并且先关遮罩再提示
      const guard = createImageSearchEntryGuard({
        sequence: loadingSequence,
        onTimeout: () => {
          this.latestImageSearchRequestId += 1;
          reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: "timeout" });
          this.imageSearchTrace = null;
          this.showImageSearchTip(IMAGE_SEARCH_TIMEOUT_TIP);
        },
      });

      const requestId = ++this.latestImageSearchRequestId;
      let uploadFilePath = filePath;
      try {
        uploadFilePath = mediaType === "video" ? filePath : await compressImageForSearch(filePath);
        markImageSearchStage(this.imageSearchTrace, "prepare");
      } catch (e) {
        guard.settle();
        reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: "prepare_failed" });
        this.imageSearchTrace = null;
        this.showImageSearchTip("上传失败，请重试");
        return;
      }
      if (requestId !== this.latestImageSearchRequestId) {
        guard.settle();
        return;
      }

      const formData = buildImageSearchFormData({
        page: 1,
        size: 20,
        searchScope: "shop",
        targetUserId: String(this.userId),
        mediaType,
        queryVariant,
        // 甲方需求（一-1-4 第②点）：店铺页的搜图同样要带当前筛选（来源/标签）。
        // 之前这里只传了分页与作用域，导致“设了筛选再点相机”条件全部丢失。
        sourceList: toImageSearchFilterCsv(this.searchForm && this.searchForm.sourceList),
        categoryList: toImageSearchFilterCsv(this.searchForm && this.searchForm.categoryList),
      });

      uploadImageSearchWithRetry({
        url: baseURL + "/product/searchByImage",
        showLoading: false,
        timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
        filePath: uploadFilePath,
        name: "image",
        header: {
          Authorization: "Bearer " + uni.getStorageSync("token"),
        },
        formData,
        success: (uploadFileRes) => {
          const result = normalizeImageSearchResponse(uploadFileRes);
          markImageSearchStage(this.imageSearchTrace, "request");

			if (requestId !== this.latestImageSearchRequestId) {
				guard.settle();
				return;
			}

          if (result.ok) {
            const items = result.items;
            markImageSearchStage(this.imageSearchTrace, "normalize");
            const timings = reportImageSearchTrace(this.imageSearchTrace, { ok: true, count: items.length });
            // 需求9（口径纠正）：没结果**不跳转**，就在店铺页显示「未找到相似商品…」提示条，不写空缓存
            if (!hasImageSearchResult(result)) {
              guard.settle();
              this.imageSearchTrace = null;
              this.showImageSearchTip(IMAGE_SEARCH_NO_RESULT_TIP);
              return;
            }
            const cacheOk = writeImageSearchResult({
              items,
              filePath: uploadFilePath,
              page: 1,
              pageSize: 20,
              total: result.total,
              formData,
              candidates: result.candidates,
              entry: "shop",
              mediaType,
              sourceMediaType,
              timings,
            });
            this.imageSearchTrace = null;
            if (!cacheOk) {
              guard.settle();
              this.showImageSearchTip("搜索结果缓存失败，请重试");
              return;
            }
				const shopImageResultUrl = `/subpages/productList/productList?userId=${encodeURIComponent(this.userId)}&imageSearch=1`;
				guard.settle();
				this.clearImageSearchTip();
				navigateToImageSearchResult({
					url: shopImageResultUrl,
					toastTitle: `找到${items.length}个相似商品`,
					toastIcon: "success",
					finishLoading: null,
				});
          } else {
            const responseError = getImageSearchResponseError(result, "未找到相似商品");
            console.error("[image-search] server response", result.raw);
            guard.settle();
            reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: responseError.code });
            this.imageSearchTrace = null;
            // 需求9：失败同样不跳转，留在店铺页给可操作提示（文案与"服务暂时不可用"那套一致）
            this.showImageSearchTip(responseError.message);
          }
        },
        fail: (error) => {
          guard.settle();
          const searchError = getImageSearchError(error, "图片上传失败，请重试");
          reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: searchError.code });
          this.imageSearchTrace = null;
          if (!searchError.silent) this.showImageSearchTip(searchError.message);
        },
      });
    },
    async uploadAndSearchGuestImage(filePath, mediaType = "image", file, sourceMediaType = mediaType, queryVariant = "") {
      if (!filePath) return;
      // 需求4：访客也放开视频。相册里的视频在 normalizeImageSearchMedia 之后 mediaType 已经是
      // "image"（取的是封面帧），只有「从微信聊天选择」的视频没有封面帧，会以 mediaType="video"
      // 上传原视频 —— 这里按上传类型区分大小上限与是否压缩，与登录用户的行为对齐。
      const isVideoUpload = mediaType === "video";
      const shopLink = this.getEffectiveShareShopLink();
      if (!shopLink) {
        uni.showToast({ title: "相册网址加载中，请稍后再试", icon: "none" });
        return;
      }
      const fileSize = await this.getGuestImageSize(file, filePath);
      const guestSizeLimit = isVideoUpload ? 50 * 1024 * 1024 : 5 * 1024 * 1024;
      if (fileSize > guestSizeLimit) {
        uni.showToast({
          title: isVideoUpload ? "视频不能超过50MB" : "图片不能超过5MB",
          icon: "none"
        });
        return;
      }

      this.activeTab = "product";
      this.scrollTop = 0;
      clearImageSearchResult();
      // 需求9（口径纠正）：新一轮选图/重试先清掉上一次的提示
      this.clearImageSearchTip();
      if (!this.imageSearchTrace) this.imageSearchTrace = createImageSearchTrace("public-shop");
      const loadingSequence = startImageSearchLoading({ title: "识别中...", mask: true });
      // 需求9：访客链路同样统一收口遮罩（含超时兜底），并且先关遮罩再提示
      const guard = createImageSearchEntryGuard({
        sequence: loadingSequence,
        onTimeout: () => {
          this.latestImageSearchRequestId += 1;
          reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: "timeout" });
          this.imageSearchTrace = null;
          this.showImageSearchTip(IMAGE_SEARCH_TIMEOUT_TIP);
        },
      });

      const requestId = ++this.latestImageSearchRequestId;
      let uploadFilePath = filePath;
      try {
        // 视频不能当图片压缩（compressImageForSearch 会失败），与登录用户路径一致直接上传原文件
        uploadFilePath = isVideoUpload ? filePath : await compressImageForSearch(filePath);
        markImageSearchStage(this.imageSearchTrace, "prepare");
      } catch (e) {
        guard.settle();
        reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: "prepare_failed" });
        this.imageSearchTrace = null;
        this.showImageSearchTip("上传失败，请重试");
        return;
      }
      if (requestId !== this.latestImageSearchRequestId) {
        guard.settle();
        return;
      }

      uploadImageSearchWithRetry({
        url: baseURL + `/public/shop/${encodeURIComponent(shopLink)}/search-by-image`,
        timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
        filePath: uploadFilePath,
        name: "image",
        formData: buildImageSearchFormData({
          page: 1,
          size: this.pageSize,
          searchScope: "shop",
          targetUserId: String(this.userId || ""),
          mediaType,
          queryVariant,
          // 甲方需求（一-1-4 第②点）：分享/公开店铺分支同样要带当前筛选（来源/标签），
          // 否则同一店铺在“分享打开”和“正常打开”两种入口下筛选行为不一致。
          sourceList: toImageSearchFilterCsv(this.searchForm && this.searchForm.sourceList),
          categoryList: toImageSearchFilterCsv(this.searchForm && this.searchForm.categoryList),
        }),
        success: (uploadFileRes) => {
          const result = normalizeImageSearchResponse(uploadFileRes);
          markImageSearchStage(this.imageSearchTrace, "request");
			if (requestId !== this.latestImageSearchRequestId) {
				guard.settle();
				return;
			}
          if (result.ok) {
            const items = result.items;
            markImageSearchStage(this.imageSearchTrace, "normalize");
            const timings = reportImageSearchTrace(this.imageSearchTrace, { ok: true, count: items.length });
            // 需求9（口径纠正）：没结果**不跳转**，就在当前店铺页显示「未找到相似商品…」提示条，不写空缓存
            if (!hasImageSearchResult(result)) {
              guard.settle();
              this.imageSearchTrace = null;
              this.showImageSearchTip(IMAGE_SEARCH_NO_RESULT_TIP);
              return;
            }
            const cacheOk = writeImageSearchResult({
              items,
              filePath: uploadFilePath,
              page: 1,
              pageSize: this.pageSize,
              total: result.total,
              formData: buildImageSearchFormData({
                page: 1,
                size: this.pageSize,
                searchScope: "shop",
                targetUserId: String(this.userId || ""),
                mediaType,
                queryVariant,
              }),
              candidates: result.candidates,
              entry: "public-shop",
              mediaType,
              sourceMediaType,
              timings,
            });
            this.imageSearchTrace = null;
            if (!cacheOk) {
              guard.settle();
              this.showImageSearchTip("搜索结果缓存失败，请重试");
              return;
            }
            guard.settle();
            this.clearImageSearchTip();
            navigateToImageSearchResult({
              toastTitle: `找到${items.length}个相似商品`,
              toastIcon: "success",
              finishLoading: null,
            });
          } else {
            const responseError = getImageSearchResponseError(result, "暂无数据");
            console.error("[image-search] public server response", result.raw);
            guard.settle();
            reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: responseError.code });
            this.imageSearchTrace = null;
            // 需求9：失败同样不跳转，留在店铺页给可操作提示
            this.showImageSearchTip(responseError.message);
          }
        },
        fail: (error) => {
          guard.settle();
          const searchError = getImageSearchError(error, "图片上传失败，请重试");
          reportImageSearchTrace(this.imageSearchTrace, { ok: false, error: searchError.code });
          this.imageSearchTrace = null;
          if (!searchError.silent) this.showImageSearchTip(searchError.message);
        },
      });
    },
    /**
     * 需求9（口径纠正）：把搜图「没结果 / 失败」的提示显示在店铺页上。
     * 页面 data 里已声明 imageSearchTip / imageSearchTipTimer（Vue2 响应式要求）。
     */
    showImageSearchTip(text) {
      return showPageImageSearchTip(this, text);
    },
    /** 需求9：清除店铺页搜图提示（重新选图、成功跳转、点「关闭」时调用，避免残留） */
    clearImageSearchTip() {
      clearPageImageSearchTip(this);
    },
    // 是否关注改用户
    async markFlag(id) {
      const targetId = this.getFollowTargetId(id);
      if (!targetId) return this.markContent;
      const cachedFollowState = this.readCachedFollowState(targetId);
      if (cachedFollowState === true) {
        this.setFollowState(true, { id: targetId, cache: false });
      }
      const data = await this.$get(
        `/user/follow/check/${targetId}`,
        {},
        {
          showLoading: false,
        }
      );
      if (data.success) {
        const followed = this.normalizeFollowState(data.data);
        if (!followed && cachedFollowState === true) {
          this.setFollowState(true, { id: targetId, cache: false });
          return true;
        }
        return this.setFollowState(followed, { id: targetId });
      }
      return this.markContent;
    },
    // 自动关注
    async handleAutoFollow() {
      try {
        const data = await this.$post(
        `/user/follow/${this.userId}/yes`,
        {},
        {
          showLoading: false,
        }
        );
        if (data.success) {
          this.setFollowState(true, { id: this.userId });
        }
      } catch (e) {
        console.error("自动关注失败", e);
      }
    },
    // 装修店铺 - 先选首页模板，再进详情装修页
    decorateShop() {
      if (this.userId != this.currentUserId) {
        uni.showToast({
          title: "只能装修自己的店铺",
          icon: "none",
        });
        return;
      }
      const template = uni.getStorageSync("shop_home_template") || "default";
      const initialized = uni.getStorageSync("shop_template_initialized") === true;
      if (initialized) {
        uni.navigateTo({
          url: `/subpages/shop/decorateShop/decorateShop?template=${encodeURIComponent(
            template
          )}`,
        });
        return;
      }
      uni.navigateTo({
        url: "/subpages/account/shopEntry",
      });
    },
    // 我的店铺
    myShop() {
      if (this.userId == this.currentUserId) {
        uni.showToast({
          title: "您已在“我的店铺”",
          icon: "none",
        });
        return;
      }
      uni.navigateTo({
        url: `/subpages/user/user?userId=${this.currentUserId}`,
      });
    },
    // 修改 dataReloads 方法
    // dataReloads(userId, sortType = 'comprehensive', priceAscending = true) {
    // 	console.log('[dataReloads] 重新加载数据，排序类型:', sortType, '价格升序:', priceAscending);

    // 	// 更新用户ID（如果有变化）
    // 	if (userId && userId !== this.userId) {
    // 		this.userId = userId;
    // 	}

    // 	// 调用新的 shopList 方法
    // 	this.shopList(sortType, priceAscending);
    // },

    dataReloads(userId, sortType = "time", priceAscending = true) {
      console.log(
        "[dataReloads] 重新加载数据，排序类型:",
        sortType,
        "价格升序:",
        priceAscending
      );

      // 更新用户ID（如果有变化）
      if (userId && userId !== this.userId) {
        this.userId = userId;
      }

      this.currentSortType = sortType;
      this.currentPriceAscending = priceAscending;

      // 重置分页
      this.pageNo = 1;
      this.hasMore = true;
      this.dynamicList = [];

      // 调用 shopList 方法
      this.shopList(sortType, priceAscending, false);
    },

    getCategoryFilterValue() {
      return toFilterCsv(this.searchForm && this.searchForm.categoryList);
    },
    getSourceFilterValue() {
      return toFilterCsv(this.searchForm && this.searchForm.sourceList);
    },
    normalizeShopProductResponse(data) {
      return normalizeProductListResponse(data);
    },
    // 服务端 sortType=time 已保证跨页的全局顺序。前端只对当前响应页做一次
    // 稳定的置顶修正，不能在每次翻页后重新排序已加载内容，否则会打乱分页边界。
    sortShopProductPage(list) {
      return sortProductPageByPinned(list);
    },
    mergeShopProductList(currentList, nextList) {
      return mergeProductListById(currentList, nextList);
    },

    // 修改 shopList 方法
    // async shopList(sortType = 'comprehensive', priceAscending = false) {
    // 	console.log('[shopList] 加载商品列表，用户ID:', this.userId, '排序类型:', sortType, '价格升序:', priceAscending, this.keyword,this.endTime,this.categoryList,this.sourceList);

    // 	try {
    // 		const data = await this.$get(`/product/user/${this.userId}`, {
    // 			sortType: sortType,
    // 			priceAscending: priceAscending,
    // 			keyword: this.keyword ? this.keyword : '',
    // 			endTime: this.endTime ? this.endTime : '',
    // 			startTime: this.startTime ? this.startTime :'',
    // 			// categoryList: this.categoryList.length ? this.categoryList : [],
    // 			// sourceList: this.sourceList.length ? this.sourceList : []

    // 		}, {
    // 			showLoading: false,
    // 		});

    // 		console.log('[shopList] 获取到商品数据:', data.data?.length || 0, '条');
    // 		this.dynamicList = data.data || [];

    // 	} catch (error) {
    // 		console.error('[shopList] 加载失败:', error);
    // 		this.dynamicList = [];
    // 	}
    // },
    async shopList(
      sortType = "time",
      priceAscending = false,
      isLoadMore = false
    ) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      // 相册已加密，不加载商品
      if (this.albumLocked) {
        console.log("[shopList] 相册已加密，跳过加载");
        return;
      }

      // 如果是加载更多，检查是否还有数据
      if (isLoadMore && !this.hasMore) {
        console.log("没有更多数据了");
        return;
      }

      // 检查是否正在加载
      if (this.isLoading) {
        return;
      }

      // 设置加载状态
      this.isLoading = true;
      this.productListRequestedOnce = true;
      const requestSeq = ++this.productListRequestSeq;
      const requestPageNo = this.pageNo;
      this._shopPendingListPage = { page: requestPageNo, loadMore: isLoadMore };
      this.productListLoadingMode = isLoadMore ? "loadMore" : "refresh";
      // 记下本次请求口径（每页条数 / 是否排除置顶 / 排序），供 reloadProductListForStyleScope
      // 判断"口径是否真的变了"，避免同一份数据被重复请求。
      this._lastShopListScopeKey = this.buildShopListScopeKey(sortType, priceAscending);
      // 本次请求实际使用的口径（写本地快照时按它分桶，避免风格切换中途写错桶）
      const requestScopePart = this.isListStyleActive ? "list" : "all";

      try {
        console.log(
          "[shopList] 加载商品列表，页码:",
          this.pageNo,
          "每页:",
          this.pageSize
        );

        const categoryList = this.getCategoryFilterValue();
        const sourceList = this.getSourceFilterValue();
        const startTime =
          this.searchForm && this.searchForm.startTime
            ? this.searchForm.startTime
            : this.startTime;
        const endTime =
          this.searchForm && this.searchForm.endTime
            ? this.searchForm.endTime
            : this.endTime;

        const params = {
          ...contentFilterParams(this.hiddenSettings2),
          page: this.pageNo,
          size: this.pageSize,
          sortType: this.normalizeShopListSortType(sortType),
          priceAscending: priceAscending,
          keyword: this.keyword ? this.keyword : "",
          endTime: endTime ? endTime : "",
          startTime: startTime ? startTime : "",
        };
        if (categoryList) params.categoryList = categoryList;
        if (sourceList) params.sourceList = sourceList;
        if (this.isListStyleActive && this.normalizeShopListSortType(sortType) === "updated") {
          // 列表式"按更新时间排序"：日期列按更新日期分天、时间范围过滤按 updateTime，
          // 服务端全局按 updateTime 倒序完整重排（分组键与排序主键同源，日期组不会错乱）
          params.sortScope = "update";
        }
        // 需求11.1-28 档口风格2：品牌栏选中的品牌走服务端 brand 参数（只在档口分支生效）
        if (this.stallBrand && this.effectiveCurrentStyle === "stall") params.brand = this.stallBrand;
        // 风格4（列表式）：置顶区由 /pinned 独立分页下发，普通区要排除置顶商品。
        // 否则后端按"置顶优先"返回，置顶会占满首页分页坑位，普通区每页条数达不到管理端配置值。
        if (this.isListStyleActive) params.excludePinned = true;
        const sourceUserId = this.searchForm && Array.isArray(this.searchForm.sourceUserId) && this.searchForm.sourceUserId.length > 0 ? this.searchForm.sourceUserId : '';
        if (sourceUserId) params.sourceUserId = sourceUserId;

        console.log("请求参数:", params);
        const shopLink = this.getEffectiveShareShopLink();
        const url = this.shouldUsePublicShopApi()
          ? `/public/shop/${encodeURIComponent(shopLink)}/products`
          : `/product/user/${this.userId}`;
        const data = await shopPageGet(this, url, params, {
          showLoading: false,
          // 店铺刚创建/刚发布时后端可能暂未建立店铺索引；列表回填会用发布快照兜底。
          resolveOnBusinessError: true,
          showError: false,
        });
        if (!isShopTaskActive(this, taskGeneration)) return;
        if (requestSeq !== this.productListRequestSeq) {
          return;
        }
        // HTTP 200 的业务失败不能被解析成空列表，否则页面会错误显示“没有更多”。
        if (this.storefrontMode && (!data || data.success === false || (data.code !== undefined && ![0,200].includes(Number(data.code))))) {
          throw new Error((data && data.message) || '商品加载失败');
        }
        uni.stopPullDownRefresh()
        console.log("[shopList] 获取到商品数据:", data);

        // 处理返回数据 - 兼容 products / records / list / items / 数组
        let { list, totalCount } = this.normalizeShopProductResponse(data);
        // 时间窗口已由服务端按 create_time 过滤（请求带 startTime/endTime），
        // 此处不再做本地二次过滤：接口时间字段为 ISO "T" 格式，本地解析易失败，会把有数据误删成"暂无数据"。
        // list = this.applyClientDateFilter(list);
        // 批量删除接口返回后即使 ES/缓存仍有极短延迟，也不能把刚删除商品重新写回列表。
        list = filterShopDeletedProducts(list, this.pendingDeletedProductIds);
        // 只处理本次响应页；相同分组内保留后端排序，避免重新解析时间字段。
        list = this.sortShopProductPage(list);

        console.log(
          `[shopList] 解析后数据: ${list.length}条, 总数: ${totalCount}`
        );

        // 如果是加载更多，则追加已完成局部置顶处理的新页；绝不重排历史页面。
        if (isLoadMore) {
          this.dynamicList = this.mergeShopProductList(this.dynamicList, list);
        } else {
          // 否则直接使用当前页，服务端负责全局排序。
          this.dynamicList = list;
          // 首屏结果写本地快照：下次进店先同步铺出来再后台刷新（SWR），避免每次都先看"加载中"。
          // 只在默认视图（无关键词/筛选/档口品牌）时写入，避免把过滤结果当成首页缓存。
          if (!this.hasActiveProductFilter && !this.keyword && !this.stallBrand) {
            this.saveCachedProductList(list, totalCount, sortType, requestScopePart);
          }
          // 本次列表来自服务端响应。restorePendingPublishedProduct 只在该状态下
          // 才消费“刚发布商品”的补拉记录，避免本地补插后过早删除兜底记录。
          this._productListFromServer = true;
          if (this.userId && !this.keyword && !this.hasActiveProductFilter) {
            writeShopFirstPageCache(this.userId, list, totalCount);
          }
          // 发布接口和店铺列表接口可能有短暂缓存。重新进店首屏若漏掉刚发布商品，
          // 用发布成功后保存的 ID 补拉详情，确保商品不会因退出重进暂时消失。
          if (!list.length) {
            await this.restorePendingPublishedProduct();
            if (!isShopTaskActive(this, taskGeneration)) return;
          } else {
            this.restorePendingPublishedProduct();
          }
        }

        // 更新总数
        this.total = totalCount;

        // 判断是否还有更多数据。
        //
        // 注意：/product/user/{userId} 的 total 不是真实总数——后端为免 count 全表，
        // 返回的是估算值：hasMore ? page*size+1 : offset+本页条数，结果为空时为 0。
        // 管理端把每页条数调小（如 2）后，这个估算值会明显偏小甚至等于已加载数，
        // 于是 loadedCount < total 为 false，页面误判"没有更多商品了"。
        // 因此并用"本页是否满页"：服务端按 size+1 查询，能凑满一页说明大概率还有下一页。
        const loadedCount = Array.isArray(this.dynamicList) ? this.dynamicList.length : 0;
        this.hasMore = resolveProductListHasMore({
          list,
          totalCount,
          loadedCount,
          size: this.pageSize,
          pageFilledFallback: true,
        });
        if (!this.hasMore) {
          console.log(
            "没有更多数据了，已加载:",
            loadedCount,
            "总数:",
            totalCount,
            "本次列表长度:",
            list.length
          );
        }

        // 所有首次列表加载入口完成后都允许子组件渲染空状态。
        if (!isLoadMore) {
          this.dataInitialized = true;
          // 首屏拿到过内容，看门狗/补偿计数归零（避免上一轮的空列表重试额度被一直占用）
          this._productListWatchdogRetries = 0;
          this._productListFallbackAttempts = 0;
          // 首屏补拉分两步，必须串行：
          // 1) 先补被置顶商品挤占的普通商品（comprehensive 与 time 都走后端
          //    is_pinned 置顶优先排序，普通区分页坑位会被置顶占满）；
          // 2) 再按"是否撑满一屏"继续翻页。
          // 两者若同时发起，第 2 步会被第 1 步的 _backfillComprehensiveRunning 直接挡掉
          // 且不再重试；新进店时风格往往还没确定（第 1 步会真的去翻页、停留较久），
          // 于是表现为"第一次进入只剩一页、刷新或再次进入才正常"。故这里串行等待。
          // 补拉是首屏的延续：这里同步置位 backfillSilent，避免每页闪一次"加载中"。
          this.backfillSilent = true;
          scheduleShopPageTask(this, async () => {
            try {
              if (["comprehensive", "time", "updated", "created"].includes(this.currentSortType)) {
                await this.backfillComprehensiveFirstPage();
                if (!isShopTaskActive(this, taskGeneration)) return;
              }
              await this.backfillProductListUntilScrollable("first-page");
              if (!isShopTaskActive(this, taskGeneration)) return;
            } catch (error) {
                if (!isShopTaskActive(this, taskGeneration)) return;
              console.warn("[backfill] 首屏补拉失败:", error);
            } finally {
              if (!isShopTaskActive(this, taskGeneration)) return;
              this.backfillSilent = false;
            }
          }, 0);
        } else {
          // 翻页后必须重新评估"能否滚动"：列表式风格会把连续的单图无文案商品合并成一行
          // 横向排列，若新拉回的整页都是这类商品，它们会并进已有的那一行，内容高度没有
          // 增加。页面依旧贴底/无法滚动 -> @scrolltolower 不再触发，分页就停在这里不再请求，
          // 表现为"只有最开始那一次分页生效"。这里补一次判定，必要时继续拉到出现滚动条。
          this.scheduleProductListViewportFill("load-more");
        }
      } catch (error) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        if (requestSeq !== this.productListRequestSeq) {
          return;
        }
        console.error("[shopList] 加载失败:", error);
        if (isLoadMore && this.pageNo === requestPageNo && this.pageNo > 1) {
          this.pageNo -= 1;
        }
        const restored = !isLoadMore && await this.restorePendingPublishedProduct();
        if (!isShopTaskActive(this, taskGeneration)) return;
        if (restored) {
          this.dataInitialized = true;
          this.hasMore = false;
        } else {
          if (!isLoadMore) {
            this.dataInitialized = true;
            this.productListRequestedOnce = false;
          }
          uni.showToast({
            title: "加载失败，请重试",
            icon: "none",
          });
        }
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        if (requestSeq === this.productListRequestSeq) {
          this._shopPendingListPage = null;
          this.isLoading = false;
          this.isRefreshing = false;
          this.productListLoadingMode = "";
        }
        // 首屏请求结束后若列表仍为空（响应被作废、请求失败或被守卫吞掉），挂一次看门狗兜底。
        if (!isLoadMore) {
          this.scheduleProductListWatchdog();
        }
      }
    },
    // 方案B：全部(comprehensive)首屏被置顶商品挤占时，自动补拉下一页普通商品。
    // 背景：comprehensive 按 is_pinned DESC 排序，置顶商品会占满首页分页坑位，
    // 把最新商品挤到后续页，导致"全部"首页看不到最新商品（"上新"因最新优先则正常）。
    // 这里在首次加载成功后自动追加加载，直到普通商品达到阈值或没有更多数据。
    async backfillComprehensiveFirstPage() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (this._backfillComprehensiveRunning) return;
      if (this.activeTab !== "product") return;
      // 上述排序在后端均为「置顶优先」，置顶会占坑，都需要补拉普通商品
      if (!["comprehensive", "time", "updated", "created"].includes(this.currentSortType)) return;
      if (this.isLoading || !this.hasMore) return;
      if (!Array.isArray(this.dynamicList) || !this.dynamicList.length) return;

      // 风格4（列表式）下"普通区每页条数"由管理端配置，补拉目标应对齐该配置值；
      // 沿用硬编码 6 会让普通区只补到 6 条，与管理端设置的 10 条不符。
      const configuredNormal = Number(this.shopListNormalPageSize);
      const useConfigured =
        this.isListStyleActive &&
        Number.isFinite(configuredNormal) &&
        configuredNormal > 0;
      const MIN_REGULAR_COUNT = useConfigured ? configuredNormal : 6;
      // 置顶很多时每页能补到的普通商品很少，按目标放宽上限；
      // 真正的兜底是下面的 newLen <= prevLen（没新增即停），不会空转。
      // 但这些翻页是串行的，每页都是一次远程 ES 查询：管理端把每页条数配大（如 30）时
      // 这里会算到 32 页，首屏就被拖成几十秒。故硬性封顶，够用即可。
      const MAX_BACKFILL_PAGES = Math.min(Math.max(3, MIN_REGULAR_COUNT + 2), 6);

      this._backfillComprehensiveRunning = true;
      try {
        for (let i = 0; i < MAX_BACKFILL_PAGES; i++) {
          // 用户切换了 tab/排序则中止补拉
          if (this.activeTab !== "product") return;
          if (!["comprehensive", "time", "updated", "created"].includes(this.currentSortType)) return;
          const currentList = Array.isArray(this.dynamicList) ? this.dynamicList : [];
          const regularCount = currentList.filter(
            item => item && !(item.isPinned === 1 || item.isPinned === "1")
          ).length;
          console.log(
            "[backfillComprehensive]",
            "普通商品:", regularCount,
            "目标:", MIN_REGULAR_COUNT,
            "hasMore:", this.hasMore
          );
          if (regularCount >= MIN_REGULAR_COUNT) return;
          if (!this.hasMore) return;
          const prevLen = currentList.length;
          this.pageNo += 1;
          await this.shopList(this.currentSortType, this.currentPriceAscending, true);
          if (!isShopTaskActive(this, taskGeneration)) return;
          const newLen = Array.isArray(this.dynamicList) ? this.dynamicList.length : 0;
          // 本次未新增（请求失败/被跳过），停止补拉，避免空转
          if (newLen <= prevLen) return;
        }
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        this._backfillComprehensiveRunning = false;
      }
    },
    /**
     * 量取滚动容器（.scroll-view-container）的真实渲染高度，回填为全屏招牌高度。
     * 招牌作为 scroll-view 的首屏内容，高度应等于 scroll-view 自身可见高度才能铺满；
     * 而 sysInfo.windowHeight 在安卓/iOS APP 上与 webview 实际视口口径不一致（安卓偏小、
     * iOS 偏大），写死会造成安卓底部露白边、iOS 溢出。直接量元素是唯一跨端一致的口径。
     * 量取失败（高度 <=0 或回调未触发）时保留 onLoad 里写入的 windowHeight 兜底值，不清零。
     */
    measureFullscreenHeaderHeight(retry = 1) {
      this.$nextTick(() => {
        try {
          uni
            .createSelectorQuery()
            .in(this)
            .select(".scroll-view-container")
            .boundingClientRect((rect) => {
              const height = rect && Number(rect.height);
              if (height && height > 0) {
                this.fullscreenHeaderHeight = height;
              } else if (retry > 0) {
                // 首帧布局可能尚未稳定，稍后再量一次
                setTimeout(() => this.measureFullscreenHeaderHeight(retry - 1), 120);
              }
            })
            .exec();
        } catch (e) {
          // 量取异常时保持兜底值，不影响渲染
        }
      });
    },
    // 列表式（风格1/风格4）会把连续单图商品合并成一行，一页商品可能只占一屏不到：
    // 页面滚动条压根不出现 -> @scrolltolower 永远不触发 -> 后续分页加载不出来，
    // 页面看起来就是"只显示了一部分商品"。这里检测滚动区是否已溢出，不足则自动补拉下一页。
    /**
     * 量一次商品区相对滚动容器的高度。
     * 返回 { height, overflow }：height 为"容器顶 -> 内容底"的距离（已补回 scrollTop），
     * 量不到时二者均为 -1 / null，由调用方按条数兜底。
     */
    measureProductListMetrics() {
      return new Promise((resolve) => {
        let settled = false;
        const fallback = { height: -1, overflow: null };
        const done = (value) => {
          if (settled) return;
          settled = true;
          clearTimeout(timer);
          resolve(value);
        };
        // 兜底超时：个别平台/时机下 exec 回调可能不触发，若永久挂起会让补拉停在 try 内，
        // backfillSilent 无法在 finally 复位，后续加载提示就再也不显示了。
        // 补拉每轮都要量一次高度，1s 的兜底 × 多轮会白白拖长首屏，收紧到 400ms。
        const timer = setTimeout(() => done(fallback), 400);
        try {
          uni
            .createSelectorQuery()
            .in(this)
            .select(".scroll-view-container")
            .boundingClientRect()
            .select(".categories")
            .boundingClientRect()
            .exec((res) => {
              const rects = Array.isArray(res) ? res : [];
              const container = rects[0];
              const content = rects[1];
              // 量不到（尚未渲染/平台差异）时返回兜底值，由调用方按条数兜底
              if (!container || !content || !container.height) {
                done(fallback);
                return;
              }
              // 结果基于视口坐标，用户已滚动时需要补回 scrollTop 才是内容真实高度
              const scrollTop = Math.max(0, Number(this._pendingNavbarScrollTop) || 0);
              const height = (content.bottom || 0) + scrollTop - (container.top || 0);
              done({
                height,
                overflow: height > (container.height || 0) + 4,
              });
            });
        } catch (error) {
          done(fallback);
        }
      });
    },

    measureProductListOverflow() {
      return this.measureProductListMetrics().then((metrics) =>
        metrics ? metrics.overflow : null
      );
    },

    /** 商品区内容高度（量不到时为 -1） */
    async measureProductListContentHeight() {
      const metrics = await this.measureProductListMetrics();
      return metrics ? metrics.height : -1;
    },
    async backfillProductListUntilScrollable(reason = "") {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (this.marketingInitialPending) return;
      if (this._productListViewportFilling) return;
      if (this.activeTab !== "product" || this.albumLocked) return;
      if (this.isLoading) return;
      // 与置顶补拉串行：它正在翻页时等它结束再继续，而不是直接放弃
      // （直接放弃且不重试会让首屏只剩一页，表现为"首次进入只显示一页"）。
      if (this._backfillComprehensiveRunning) {
        for (let i = 0; i < 40 && this._backfillComprehensiveRunning; i += 1) {
          await new Promise((resolve) => setTimeout(resolve, 150));
          if (!isShopTaskActive(this, taskGeneration)) return;
        }
        if (this._backfillComprehensiveRunning) return;
      }
      if (!this.hasMore) return;
      if (!Array.isArray(this.dynamicList) || !this.dynamicList.length) return;
      if (!this.userId && !this.getEffectiveShareShopLink()) return;

      const FALLBACK_MIN_COUNT = 20; // 量不到高度时的兜底：至少凑够这么多条
      // 每页条数由管理端配置后可能很小（最小 1）。固定 6 页在 2 条/页时只能凑到十几条，
      // 仍撑不满一屏，因此按每页条数换算上限，保证有机会补到 FALLBACK_MIN_COUNT 条。
      const currentPageSize = Math.max(1, Number(this.pageSize) || 10);
      const MAX_FILL_PAGES = Math.max(6, Math.ceil(FALLBACK_MIN_COUNT / currentPageSize) + 2);
      // 每页条数被调小时，首屏内容过短，.categories 的 flex:1 会让高度测量误判为"已溢出"，
      // 进而退出补拉；此时内容又短到没有滚动条，scrolltolower 永不触发，页面就只剩一页。
      // 故小分页场景下追加"条数下限"，避免被单次测量结果误导。
      const smallPageSize = currentPageSize < 10;
      this._productListViewportFilling = true;
      // 补拉属于首屏的延续，不是用户主动触发的加载，静默进行避免"加载中"反复闪烁
      this.backfillSilent = true;
      try {
        for (let index = 0; index < MAX_FILL_PAGES; index += 1) {
          // 等列表 + 图片布局稳定后再测量，否则读到的是上一帧高度
          await new Promise((resolve) => setTimeout(resolve, 80));
          if (!isShopTaskActive(this, taskGeneration)) return;
          if (this.activeTab !== "product" || this.albumLocked) return;
          if (!this.hasMore) return;
          const overflow = await this.measureProductListOverflow();
          if (!isShopTaskActive(this, taskGeneration)) return;
          const currentCount = (this.dynamicList || []).length;
          const filled = overflow === null
            ? currentCount >= FALLBACK_MIN_COUNT
            : (smallPageSize ? (overflow && currentCount >= FALLBACK_MIN_COUNT) : overflow);
          console.log(
            "[backfill]", reason,
            "页:", this.pageNo,
            "每页:", currentPageSize,
            "已加载:", currentCount,
            "hasMore:", this.hasMore,
            "溢出:", overflow,
            "判定填满:", filled
          );
          if (filled) return;
          if (this.isLoading) return;
          const prevLength = (this.dynamicList || []).length;
          this.pageNo += 1;
          await this.shopList(this.currentSortType, this.currentPriceAscending, true);
          if (!isShopTaskActive(this, taskGeneration)) return;
          // 本次没新增数据（请求失败/被跳过），停止补拉，避免空转
          if ((this.dynamicList || []).length <= prevLength) return;
        }
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        this._productListViewportFilling = false;
        this.backfillSilent = false;
      }
    },

    clearProductListViewportFillTimer() {
      if (this._viewportFillTimer) {
        clearShopPageTask(this, this._viewportFillTimer);
        this._viewportFillTimer = null;
      }
    },

    /**
     * 翻页后补拉到列表重新可以滚动为止（背景见 shopList 中 load-more 分支的说明）。
     * 补拉内部有"进行中"标记，重复触发只会合并成一次；
     * 列表已经能滚动或没有下一页时会直接退出，不会空转。
     */
    scheduleProductListViewportFill(reason = "") {
      if (!isShopTaskActive(this)) return;
      if (!this.hasMore) return;
      if (this._productListViewportFilling) return;
      // 补拉自己发起的翻页不再回排一次，由补拉内部的循环控制节奏
      if (this._viewportFillRunning || this._viewportFillSelfLoading) return;
      this.clearProductListViewportFillTimer();
      this._viewportFillTimer = scheduleShopPageTask(this, () => {
        this._viewportFillTimer = null;
        this.runProductListViewportFill(reason);
      }, 300);
    },

    /**
     * 列表式风格会把连续的单图无文案商品并进同一行横向排列：新拉回的一页如果全是这类商品，
     * 它们只是挤进已有的那一行，内容高度并没有变化——页面既滑不下去、也再次触发不了
     * scrolltolower，分页就停在这一页。这里对比翻页前后的内容高度，
     * 只要这一页没让页面变长，就继续拉下一页（每页只有 1 条时尤其明显）。
     */
    async runProductListViewportFill(reason = "") {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (this.marketingInitialPending) return;
      if (this._viewportFillRunning) return;
      // 同一时间（例如 Tab 回调与 scrolltolower 几乎同时触发）只跑一轮，避免重复拉页
      const lastRunAt = Number(this._lastViewportFillAt) || 0;
      if (lastRunAt && Date.now() - lastRunAt < 300) return;
      const MIN_GROWTH = 8; // 增量小于该值即视为"这一页没有把页面撑高"
      this._viewportFillRunning = true;
      try {
        for (let round = 0; round < 8; round += 1) {
          if (this.activeTab !== "product" || this.albumLocked) return;
          if (this.isLoading || !this.hasMore) return;
          const before = (this.dynamicList || []).length;
          const heightBefore = await this.measureProductListContentHeight();
          if (!isShopTaskActive(this, taskGeneration)) return;
          if (heightBefore < 0) {
            // 量不到高度（尚未渲染/平台差异）时退回原来的"是否已溢出"判定
            await this.backfillProductListUntilScrollable(reason);
            if (!isShopTaskActive(this, taskGeneration)) return;
            return;
          }
          // 这一页由补拉自己发起：标记后 shopList 不会再排队一轮补拉，节奏由这里的循环掌握
          this._viewportFillSelfLoading = true;
          this.pageNo += 1;
          await this.shopList(this.currentSortType, this.currentPriceAscending, true);
          if (!isShopTaskActive(this, taskGeneration)) return;
          this._viewportFillSelfLoading = false;
          // 本次没拉到新数据（没有下一页/请求失败），不再继续
          if ((this.dynamicList || []).length <= before) return;
          // 等新商品渲染完：图片懒加载会把行高撑开后再塌回去，测早了读到的还是旧高度
          await new Promise((resolve) => setTimeout(resolve, 240));
          if (!isShopTaskActive(this, taskGeneration)) return;
          const heightAfter = await this.measureProductListContentHeight();
          if (!isShopTaskActive(this, taskGeneration)) return;
          console.log(
            "[backfill:fill]", reason,
            "已加载:", (this.dynamicList || []).length,
            "高度:", heightBefore, "->", heightAfter
          );
          if (heightAfter - heightBefore >= MIN_GROWTH) return;
        }
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        this._viewportFillRunning = false;
        this._viewportFillSelfLoading = false;
        this._lastViewportFillAt = Date.now();
      }
    },
    getProductFilterTime(item) {
      if (!item) return "";
      // 与后端 create_time 时间窗口保持一致：优先取创建时间，
      // 避免“当天发布但之后被编辑”的商品因 updateTime 落在窗口外被二次过滤漏掉
      return item.createTime || item.create_time || item.updateTime || item.update_time || item.relaCreateTime || item.rela_create_time || "";
    },
    parseFilterDateValue(value, endOfDay = false) {
      if (!value) return null;
      const text = String(value).trim();
      if (!text) return null;
      const suffix = endOfDay && /^\d{4}-\d{1,2}-\d{1,2}$/.test(text)
        ? " 23:59:59"
        : "";
      const d = new Date((text + suffix).replace(/-/g, "/"));
      return Number.isNaN(d.getTime()) ? null : d;
    },
    applyClientDateFilter(list) {
      if (!Array.isArray(list) || !list.length) return Array.isArray(list) ? list : [];
      const start = this.parseFilterDateValue(
        this.searchForm && this.searchForm.startTime,
        false
      );
      const end = this.parseFilterDateValue(
        this.searchForm && this.searchForm.endTime,
        true
      );
      if (!start && !end) return list;
      const startMs = start ? start.getTime() : -Infinity;
      const endMs = end ? end.getTime() : Infinity;
      return list.filter((item) => {
        const raw = this.getProductFilterTime(item);
        const d = this.parseFilterDateValue(raw, false);
        if (!d) return false;
        const t = d.getTime();
        return t >= startMs && t <= endMs;
      });
    },

    /**
     * 滚动到底部时触发 - 加载更多数据
     */
    onScrollToLower() {
      console.log("[onScrollToLower] 滚动到底部，加载更多数据");

      // 只有宝贝页面才加载
      if (this.activeTab !== "product") {
        return;
      }

      // 检查是否正在加载或没有更多数据
      if (this.isLoading || !this.hasMore) {
        return;
      }

      // 页码加1
      this.pageNo += 1;

      // 加载更多数据
      this.shopList(this.currentSortType, this.currentPriceAscending, true);
    },

    /**
     * 同步套用本机保存的店铺风格。
     *
     * 必须在 onLoad 的首个 await 之前调用：shopStyleReady 为 false 时商品区整块不渲染，
     * 页面就是"白屏 + 加载中"，要等 /public/shop/{link} 之类的慢接口回来才出内容。
     * 店主自己存的风格本机就有，先套上即可首帧出内容；接口返回后若不同会自动覆盖。
     */
    restoreCachedShopStyle() {
      try {
        if (
          this.userId != null &&
          this.currentUserId != null &&
          String(this.userId) === String(this.currentUserId)
        ) {
          const ownerStyleStorageKey = `shop_current_style_${this.currentUserId}`;
          const savedStyle = uni.getStorageSync(ownerStyleStorageKey);
          if (
            savedStyle === "shoujihao" ||
            savedStyle === "waterfall" ||
            savedStyle === "moments" ||
            savedStyle === "list" ||
            savedStyle === "style4" ||
            savedStyle === "stall"
          ) {
            this.currentStyle = savedStyle;
          }
          return;
        }
      } catch (e) {
        /* ignore */
      }
      // 访客始终以店铺 theme 为准
      this.currentStyle = "";
    },

    /**
     * 同步套用上次缓存的置顶商品快照。
     *
     * 置顶区走独立的 /product/user/{id}/pinned（ES 查询），天然比商品列表慢一拍，
     * 返回时才插入顶部横条就会出现"内容先出、置顶后跳出来"的跳动。
     * 先把上次快照铺上，网络返回后覆盖，重复进店时置顶区首帧就在位。
     */
    restoreCachedPinnedProducts() {
      if (this.keyword || this.hasActiveProductFilter) return;
      if (this.skipProductListCache) return;
      // 【2026-10-29 修正】外链访客没有 userId，但公开置顶接口照样能取数（见 fetchPinnedProducts），
      // 所以这里也放开：有 userId 用 userId，没有就用公开店铺链接做键，首帧同样能铺快照。
      if (!this.userId && !this.getEffectiveShareShopLink()) return;
      const PINNED_CACHE_TTL = 10 * 60 * 1000;
      try {
        const cached = uni.getStorageSync(this.getPinnedCacheKey());
        if (!cached || !Array.isArray(cached.data) || !cached.data.length) return;
        if (!Number(cached.ts) || Date.now() - Number(cached.ts) > PINNED_CACHE_TTL) return;
        this.pinnedProducts = cached.data;
      } catch (e) {
        /* 缓存读取失败不阻塞首屏 */
      }
    },

    getPinnedCacheKey() {
      // 键优先用 userId（店主/登录态访客）；匿名的外链访客用店铺链接，
      // 否则不同店铺会共用 `shop_pinned_products_` 同一个键，互相覆盖（2026-10-29 修正）。
      const suffix = this.userId
        ? String(this.userId)
        : String(this.getEffectiveShareShopLink() || "");
      return `shop_pinned_products_${suffix}`;
    },

    /**
     * 首屏商品列表本地快照的存取。
     *
     * 商品列表没有服务端无关的本地缓存时，每次进店都要等一次远程查询（ES + 组装），
     * 表现为"每次访问都要加载中 1~2 秒"。这里按"店铺 + 排序 + 是否排除置顶"缓存首屏，
     * 重复进店先同步铺出来（首帧即有内容），网络返回后再覆盖（SWR）。
     * 只缓存默认视图，带关键词/筛选的结果不缓存，避免把过滤结果当成首页。
     */
    getProductListCacheKey(scopePart, sortType) {
      const shopKey = this.userId || this.getEffectiveShareShopLink() || "";
      // v2：列表式"更新时间"口径从"发布日分组"换成"更新日期分组 + 全局更新时间重排"，
      // 旧 v1 快照的顺序与新排序不一致，升版本让旧快照全部失效
      return `shop_product_list_v2_${shopKey}_${sortType || "time"}_${scopePart}`;
    },

    restoreCachedProductList() {
      if (this.skipProductListCache) return;
      if (this.albumLocked) return;
      try {
        const scopePart = this.isListStyleActive ? "list" : "all";
        const cached = uni.getStorageSync(
          this.getProductListCacheKey(scopePart, this.currentSortType)
        );
        if (!cached || !Array.isArray(cached.data) || !cached.data.length) return;
        if (!Number(cached.ts) || Date.now() - Number(cached.ts) > SHOP_PRODUCT_LIST_CACHE_TTL) return;
        let list = cached.data;
        try {
          // 批量删除后重进店铺：快照里可能还留着已删商品，先按待删集合过滤掉
          list = filterShopDeletedProducts(list, this.pendingDeletedProductIds);
        } catch (e) { /* 过滤失败就用原始快照 */ }
        if (!Array.isArray(list) || !list.length) return;
        this.dynamicList = list;
        this.total = Number(cached.total) || list.length;
        this.dataInitialized = true;
      } catch (e) { /* 缓存读取失败不影响首屏 */ }
    },

    saveCachedProductList(list, total, sortType, scopePart) {
      try {
        if (!Array.isArray(list)) return;
        const bucket = scopePart || (this.isListStyleActive ? "list" : "all");
        if (!list.length) {
          uni.removeStorageSync(this.getProductListCacheKey(bucket, sortType));
          return;
        }
        uni.setStorageSync(this.getProductListCacheKey(bucket, sortType), {
          data: list.slice(0, SHOP_PRODUCT_LIST_CACHE_MAX),
          total: Number(total) || list.length,
          ts: Date.now(),
        });
      } catch (e) { /* 缓存写入失败不影响渲染 */ }
    },

    /**
     * 同步套用上次缓存的「风格4 每页条数」。
     *
     * 首屏要立刻用上每页条数，但 await 网络请求会把 onLoad 切成两段、导致首屏多渲染一次
     * （页面看起来"闪一下"）。因此这里同步读本地缓存，网络请求只负责刷新缓存供下次进店用。
     */
    applyCachedShopFirstPage() {
      if (this.skipProductListCache) return;
      if (!this.userId || this.keyword || this.hasActiveProductFilter) return;
      const cached = readShopFirstPageCache(this.userId);
      if (!cached || !cached.list.length) return;
      this.dynamicList = cached.list;
      this.total = cached.total;
      this.dataInitialized = true;
      this.hasMore = true;
    },
    applyCachedShopListPageSize() {
      try {
        const cached = uni.getStorageSync("shop_list_page_size_config");
        if (!cached || typeof cached !== "object") return;
        const pinned = Number(cached.pinnedPageSize);
        const normal = Number(cached.normalPageSize);
        if (Number.isFinite(pinned) && pinned > 0) {
          this.shopListPinnedPageSize = pinned;
        }
        if (Number.isFinite(normal) && normal > 0) {
          this.shopListNormalPageSize = normal;
        }
      } catch (e) {
        /* ignore */
      }
    },

    /**
     * 异步刷新「风格4 每页条数」并写入本地缓存，供后续进店同步读取。
     *
     * 管理端只负责写 system_config 表，C 端经公开接口 GET /config/shop-list-page-size 读取；
     * 请求失败时保留当前值（缓存值或默认值），不阻断进店流程。
     */
    async loadShopListPageSizeConfig() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      try {
        // 超时保护：该请求是 await 的，一旦挂起（既不 resolve 也不 reject）会把 onLoad 卡死，
        // 后续商品列表请求永远发不出去。故最多等 2s，超时按失败处理继续走后面的流程。
        const res = await Promise.race([
          shopPageGet(this,
            "/config/shop-list-page-size",
            {},
            { showLoading: false, showError: false }
          ),
          new Promise((_, reject) =>
            setTimeout(() => reject(new Error("timeout 2000ms")), 2000)
          ),
        ]);
        if (!isShopTaskActive(this, taskGeneration)) return;
        const data = res && res.data ? res.data : null;
        if (!data) {
          console.warn("[shopListPageSize] 响应无 data，保留当前值:", res);
          return;
        }
        const pinned = Number(data.pinnedPageSize);
        const normal = Number(data.normalPageSize);
        if (Number.isFinite(pinned) && pinned > 0) {
          this.shopListPinnedPageSize = pinned;
        }
        if (Number.isFinite(normal) && normal > 0) {
          this.shopListNormalPageSize = normal;
        }
        console.log(
          "[shopListPageSize] 已取到 DB 值",
          "| 置顶:", this.shopListPinnedPageSize,
          "| 普通:", this.shopListNormalPageSize
        );
        uni.setStorageSync("shop_list_page_size_config", {
          pinnedPageSize: this.shopListPinnedPageSize,
          normalPageSize: this.shopListNormalPageSize,
        });
      } catch (e) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("[shopListPageSize] 加载失败，保留当前值（缓存或默认）:", e);
      }
    },

    /**
     * 套用普通列表每页条数：仅风格4（列表式）受管理端配置控制，其余风格保持默认 10 条。
     * 必须在风格确定之后、发起商品列表请求之前调用。
     */
    applyShopListNormalPageSize() {
      // 仅风格4（列表式）受管理端配置控制；切出风格4时恢复默认每页 10 条
      this.pageSize = this.isListStyleActive ? this.shopListNormalPageSize : 10;
      console.log(
        "[shopListPageSize] 套用每页条数",
        "| 风格4:", this.isListStyleActive,
        "| 置顶配置:", this.shopListPinnedPageSize,
        "| 普通配置:", this.shopListNormalPageSize,
        "| 最终 pageSize:", this.pageSize
      );
    },

    /**
     * 商品列表实际下发的排序口径。
     *
     * <p>列表式（风格4）带左侧日期列，分组键与排序主键必须同源，否则被编辑过/导入过的商品会
     * 插到别的日期组中间，左侧日期列出现回跳（"商品穿插、日期组顺序错乱"）：
     * · created（按发布时间）：日期列按发布日（createTime）分天，服务端按 createTime 倒序；
     * · updated（按更新时间）：日期列改按"更新日期"（updateTime 的天）分天，服务端全局按
     *   updateTime 倒序完整重排（带 sortScope=update），日期组顺序天然不错乱。
     * 其它无日期列的风格保持用户选的排序口径。</p>
     */
    normalizeShopListSortType(sortType) {
      if (!this.isListStyleActive) return sortType;
      return sortType === "created" ? "created" : "updated";
    },

    /**
     * 商品列表请求口径指纹：每页条数 + 是否排除置顶 + 排序。
     * 口径相同就不该重发请求（首屏那次已经按该口径取过了）。
     * 列表式 updated 的 sortScope=update 由 normalizedSortType 唯一决定，无需单独入键。
     */
    buildShopListScopeKey(sortType, priceAscending) {
      const normalizedSortType = this.normalizeShopListSortType(sortType) || "";
      return [
        this.pageSize,
        this.isListStyleActive ? "excludePinned" : "all",
        normalizedSortType,
        priceAscending ? "asc" : "desc",
      ].join("|");
    },

    /**
     * 列表已被清空却不再发任何请求，商品区就是一片空白。加排序功能后
     */
    restartProductListRequest() {
      if (this.isLoading) {
        // 旧口径的请求可能还在飞行：先作废它的响应，避免回来覆盖按新口径取到的列表
        this.productListRequestSeq += 1;
        this.isLoading = false;
        this.isRefreshing = false;
        this.productListLoadingMode = "";
      }
      return this.shopList(
        this.currentSortType,
        this.currentPriceAscending,
        false
      );
    },

    /**
     * 商品请求口径（列表式的 excludePinned 与每页条数）变化后，按新口径重取第一页。
     * 首屏请求发出时风格可能还没解析出来，数据就是旧口径的，只能靠用户下拉刷新纠正。
     */
    reloadProductListForStyleScope() {
      // 首屏还没发过请求：它自己就会用新口径取数，无需重拉
      if (!this.productListRequestedOnce) return;
      if (this.activeTab !== "product" || this.albumLocked) return;
      if (!this.userId && !this.getEffectiveShareShopLink()) return;
      // 口径真的变了吗？isListStyleActive 是 computed，恢复本地风格后它的 watcher 要到下一个
      // tick 才触发；而首屏请求在发出前就已经套用了新 pageSize（applyShopListNormalPageSize），
      // 口径其实没变——此时再重取一次就是同一份数据的第二次远程查询（首屏白打一次商品接口）。
      // 用口径指纹挡住这种"假变化"。
      const nextScopeKey = this.buildShopListScopeKey(
        this.currentSortType,
        this.currentPriceAscending
      );
      if (nextScopeKey === this._lastShopListScopeKey) return;
      this.pageNo = 1;
      this.hasMore = true;
      console.log("[shopList] 请求口径变化，按新口径重取第一页 | 风格4:", this.isListStyleActive, "| pageSize:", this.pageSize);
      // 【2026-10-29 修正｜外链访客】判断收敛到 shouldFetchPinnedProducts()：
      // 外链访客没有 userId 但有公开店铺链接时同样要重拉（见该方法注释）。
      if (this.shouldFetchPinnedProducts() && this.isListStyleActive) {
        this.fetchPinnedProducts(1);
      }
      this.restartProductListRequest().catch((error) => {
        console.warn("[shopList] 口径变化后重拉失败:", error);
      });
    },

    /**
     * 是否该拉置顶接口。
     *
     * 有 userId（店主 / 登录态访客）→ 拉；
     * 没有 userId、但有公开店铺链接（外链访客从短链或 ?from=share&shopLink= 进店）→ H5 也拉，
     * 走公开置顶接口（匿名可读）。
     *
     * 【2026-10-29 修正】此前调用方只判 this.userId，而外链访客要等 /public/shop/{后缀}
     * 返回才知道店主 userId，首屏那一刻 userId 还是空 → 置顶请求一次都不发，置顶横条只剩
     * 「全部商品」卡片。收敛到这里后，首屏与"排序口径变化重拉"两处判断保持一致。
     * 小程序 / APP 不参与这条放宽（`#ifdef H5` 外直接返回 false），端上行为不变。
     *
     * @returns {Boolean}
     */
    shouldFetchPinnedProducts() {
      if (this.userId) return true;
      // #ifdef H5
      return !!this.getEffectiveShareShopLink();
      // #endif
      return false;
    },

    /**
     * 分页拉取置顶商品：首屏只取 1 页，置顶区横向滚动到底时再加载下一页。
     *
     * 【变更 2026-10-23｜需求三-9「置顶商品 web 展示异常」】
     * 原逻辑：固定请求店主侧 `GET /product/user/{userId}/pinned`。
     * 问题：外链 Web 店铺（分享进店）的访客没有 token，该接口不在后端 JWT 匿名白名单、
     *   也不在前端 http.js 匿名白名单 → 请求被 401 / 被鉴权门卫直接拦下，pinnedProducts 恒为空；
     *   置顶区只能靠"首屏列表里恰好带 isPinned 的几件"凑，超过一页的置顶看不到，
     *   置顶列表页（dateProducts?mode=pinned）也是空白。
     * 改法：与 shopList / dateProducts 的既有分流口径完全一致 ——
     *   有公开 shopLink（分享进店会话）就走新增的 `GET /public/shop/{shopLink}/pinned`，
     *   否则仍走原 `/product/user/{id}/pinned`（店主本人、登录态访客行为不变）。
     * 副作用边界：两个接口返回结构同为 ProductPageResult（data.products），
     *   下面的取值/去重/缓存逻辑无需改动；公开接口只走 ES（与店主侧同口径），
     *   失败时仍走原 catch 分支：pinnedHasMore=false，置顶区保持已有内容不报错。
     */
    async fetchPinnedProducts(page = 1) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      // 分享进店会话里有店铺短链时，公开浏览口径优先（匿名可见，且与公开商品列表同源）
      // 【2026-10-29｜平台范围收窄（仅 Web）】这段"匿名走公开置顶接口"的分流只给 H5：
      // 甲方要求本批需求只改 Web，小程序 / APP 必须与 2026-10-23 改动之前一致
      // （固定请求店主侧 /product/user/{id}/pinned）。所以 publicShopLink 在端上恒为空串。
      let publicShopLink = "";
      // #ifdef H5
      // 【2026-10-29 修正｜置顶区串店】原写法只看 isShareShopSession()：
      //   本地只要"曾经"从某个店铺链接进过店，会话里就留着那家店的 shopLink（TTL 2 小时），
      //   于是打开「?userId=别的店」的店铺页时，置顶区会去拉**上一家店**的置顶
      //   （实测：店铺页 1473 显示 10 条/一堆空图，置顶列表页按 userId 只有 1 条，两页对不上）。
      //   现改用本页其它公开接口同一口径 shouldUsePublicShopApi()：
      //   必须是"分享进店(fromShare)"且当前浏览的不是自己的店，才走公开置顶接口；
      //   取链接也用 getEffectiveShareShopLink()（优先 URL 带进来的 / 当前店铺自己的 shopHome.shopLink）。
      publicShopLink = this.shouldUsePublicShopApi() ? this.getEffectiveShareShopLink() : "";
      // #endif
      // 【2026-10-29 修正｜外链访客置顶区空白】原来这里要求必须有 this.userId 才发请求，
      // 而外链访客（未登录、从 /<后缀> 或 ?from=share&shopLink= 进店）在这一步拿不到 userId，
      // 于是置顶接口一次都不发，置顶横条只剩「全部商品」卡片。
      // 现在：有 userId（店主/登录态）走原逻辑；没有 userId 但有公开店铺链接（H5 才有）也照样拉。
      if ((!this.userId && !publicShopLink) || this.pinnedLoading) return;
      // 标记"本轮已经请求过置顶"，供 retryPinnedProductsIfNeeded 判断是否还需补拉
      this._pinnedRequested = true;
      const size = this.shopListPinnedPageSize;
      const pinnedUrl = publicShopLink
        ? `/public/shop/${encodeURIComponent(publicShopLink)}/pinned`
        : `/product/user/${this.userId}/pinned`;
      this.pinnedLoading = true;
      this._shopPendingPinnedPage = page;
      try {
        const res = await shopPageGet(this,
          pinnedUrl,
          { ...this.buildShopListParams(this.currentSortType,this.currentPriceAscending,size), page, size },          { showLoading: false, showError: false }
        );
        if (!isShopTaskActive(this, taskGeneration)) return;
        const list =
          res && res.success && res.data && Array.isArray(res.data.products)
            ? res.data.products
            : [];
        // 本地置顶/取顶可能已改动过快照，追加时按商品 ID 去重，避免重复渲染
        this.pinnedProducts =
          page === 1 ? list : this.mergePinnedProducts(this.pinnedProducts, list);
        this.pinnedPage = page;
        // 本页返回不满即认为没有下一页（与普通列表 hasMore 判定保持一致）
        this.pinnedHasMore = list.length >= size;
        // 第一页写本地快照：下次进店首帧就能铺出置顶区，不必等这次 ES 查询返回才"跳"出来
        if (page === 1 && !this.keyword && !this.hasActiveProductFilter) {
          try {
            uni.setStorageSync(this.getPinnedCacheKey(), {
              data: list,
              ts: Date.now(),
            });
          } catch (e) { /* 缓存写入失败不影响渲染 */ }
        }
      } catch (e) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("[pinned] 加载失败:", e);
        this.pinnedHasMore = false;
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        this.pinnedLoading = false;
        this._shopPendingPinnedPage = null;
      }
    },

    /** 置顶区横向滚动到底：仍有下一页时加载下一页 */
    loadMorePinnedProducts() {
      if (this.pinnedLoading || !this.pinnedHasMore) return;
      this.fetchPinnedProducts(this.pinnedPage + 1);
    },

    /** 合并两批置顶商品并按商品 ID 去重 */
    mergePinnedProducts(existing, incoming) {
      return mergeProductListById(existing, incoming, { skipMissingId: true });
    },

    async refreshProductList({ showToast } = {}) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      console.log("[refreshProductList] 刷新宝贝列表");

      if (this.activeTab !== "product") {
        this.isRefreshing = false;
        return;
      }

      if (this.isLoading) {
        return;
      }

      this.isRefreshing = true;
      this.pageNo = 1;
      this.hasMore = true;

      await this.shopList(
        this.currentSortType,
        this.currentPriceAscending,
        false
      );
      if (!isShopTaskActive(this, taskGeneration)) return;

      if (showToast) {
        uni.showToast({
          title: "刷新成功",
          icon: "success",
          duration: 1000,
        });
      }
    },

    /**
     * 重置并重新加载数据
     */
    async reloadData() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      console.log("[reloadData] 重置数据");

      // 重置分页
      this.pageNo = 1;
      this.hasMore = true;

      // 清空数据
      this.dynamicList = [];

      // 重新加载
      await this.restartProductListRequest();
      if (!isShopTaskActive(this, taskGeneration)) return;
      this.dataInitialized = true;
    },

    async reloadShopListAfterDeletion() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      // 正常情况下后端会在响应前完成 ES 删除；若仍命中极短的旧缓存，
      // 首屏会被 pendingDeletedProductIds 全部过滤。仅在这种情况下短暂重试，
      // 避免请求后续几十页，也避免把“确实已删空”的店铺误判为需要补页。
      const retryDelays = [0, 300, 700];
      for (let index = 0; index < retryDelays.length; index += 1) {
        const delay = retryDelays[index];
        if (delay > 0) {
          await new Promise((resolve) => setTimeout(resolve, delay));
          if (!isShopTaskActive(this, taskGeneration)) return;
        }
        await this.reloadData();
        if (!isShopTaskActive(this, taskGeneration)) return;
        const hasVisibleProducts = Array.isArray(this.dynamicList) && this.dynamicList.length > 0;
        if (hasVisibleProducts || !this.hasMore || Number(this.total) === 0) {
          return;
        }
      }
    },

    async consumeProductListChange() {
      const key = "__shop_product_change__";
      const payload = uni.getStorageSync(key);
      if (!payload || !payload.type) return false;
      // 只允许删除记录被对应店铺消费；否则会清掉错误页面的列表，并让真正的店铺丢失刷新信号。
      if (!shouldConsumeShopProductChange(payload, this.userId)) return false;
      uni.removeStorageSync(key);

      this._consumingProductChange = true;
      try {
        if (payload.type === "add") {
          this.scrollTop = 0;
          if (payload.productId) {
            const patched = await this.prependSingleProduct(payload.productId);
            if (patched) {
              return true;
            }
          }
          await this.reloadData();
          return true;
        }

        if (payload.type === "edit" && payload.productId) {
          await this.refreshSingleProduct(payload.productId);
          return true;
        }

        // 详情页置顶/取顶：复用店铺内操作的同一套处理，保证排序与置顶区快照一致。
        // 商品不在当前已加载分页里时本地补丁无处可打，直接整体重拉。
        if (payload.type === "pin") {
          const targetId = String(
            payload.productId === undefined || payload.productId === null
              ? ""
              : payload.productId
          );
          if (!targetId) return false;
          const isPinned = Number(payload.isPinned) === 1 ? 1 : 0;
          const exists = (Array.isArray(this.dynamicList) ? this.dynamicList : []).some(
            (item) => item && String(item.id) === targetId
          );
          if (!exists) {
            await this.reloadData();
            return true;
          }
          await this.handleOwnerProductAction({
            type: "patch",
            productId: targetId,
            patch: { isPinned },
            moveToTop: isPinned === 1,
            resortFromServer: isPinned !== 1,
          });
          return true;
        }

        if (payload.type === "delete") {
          const productIds = normalizeShopProductIds(Array.isArray(payload.productIds)
            ? payload.productIds
            : [payload.productId]
          );
          this.pendingDeletedProductIds = mergeShopDeletedProductIds(
            this.pendingDeletedProductIds,
            productIds
          );
          productIds.forEach(id => this.removeSingleProduct(id));

          // 店铺页仍在导航栈中，返回时只会触发 onShow。全选会把当前首屏全部剔除，
          // 必须主动重新请求第一页以补入剩余商品，不能依赖只面向首次加载的 fallback。
          if (this.isLoading) {
            // 让离开页面前尚未结束的旧请求失效，避免它稍后用删除前的数据覆盖新列表。
            this.productListRequestSeq += 1;
            this.isLoading = false;
            this.isRefreshing = false;
            this.productListLoadingMode = "";
          }
          await this.reloadShopListAfterDeletion();
          return productIds.length > 0;
        }

        return false;
      } finally {
        this._consumingProductChange = false;
      }
    },

    async restorePendingPublishedProduct() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (!this.isOwner) return false;
      let pending = null;
      try {
        pending = uni.getStorageSync(SHOP_PENDING_PUBLISHED_PRODUCT_KEY);
      } catch (e) {
        return false;
      }
      if (!pending || pending.productId === undefined || pending.productId === null) return false;

      const publishedAt = Number(pending.publishedAt);
      if (publishedAt > 0 && Date.now() - publishedAt > SHOP_PENDING_PUBLISHED_PRODUCT_MAX_AGE) {
        uni.removeStorageSync(SHOP_PENDING_PUBLISHED_PRODUCT_KEY);
        return false;
      }
      if (pending.ownerId && this.currentUserId && String(pending.ownerId) !== String(this.currentUserId)) {
        return false;
      }

      const productId = String(pending.productId);
      const exists = Array.isArray(this.dynamicList) && this.dynamicList.some(
        item => item && String(item.id || item.productId || '') === productId
      );
      if (exists) {
        // 仅当商品出现在“服务端刚返回的列表”中才消费补拉记录；
        // 若商品是本会话通过详情/快照补插进来的（_productListFromServer 为 false），
        // 保留记录，避免退出重进后列表接口缓存未失效时刚发布商品消失。
        if (this._productListFromServer !== false) {
          uni.removeStorageSync(SHOP_PENDING_PUBLISHED_PRODUCT_KEY);
        }
        return true;
      }

      const patched = await this.prependSingleProduct(productId);
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (patched) {
        // 详情接口可访问不代表列表接口已包含该商品；保留补拉记录，
        // 直到服务端列表真正返回它（exists + 服务端列表）或 10 分钟过期。
        return true;
      }

      // 详情接口在店铺刚创建或列表缓存未失效时也可能暂时不可用。
      // 此时使用发布成功时写入的快照，避免用户退出再进店后刚发布商品消失。
      const snapshot = this.getPendingPublishedProductSnapshot(pending, productId);
      return snapshot ? this.prependProductToList(snapshot) : false;
    },

    getPendingPublishedProductSnapshot(pending, productId) {
      const product = pending && pending.product;
      if (!product || typeof product !== "object") return null;
      const id = String(productId || product.id || product.productId || "");
      if (!id) return null;
      return {
        ...product,
        id: product.id || productId,
        productId: product.productId || productId,
        status: product.status == null ? 1 : product.status,
      };
    },

    prependProductToList(product) {
      if (!product || typeof product !== "object") return false;
      const productId = product.id || product.productId;
      if (productId === undefined || productId === null || String(productId).trim() === "") return false;
      const idStr = String(productId);
      const list = Array.isArray(this.dynamicList) ? this.dynamicList.slice() : [];
      const existsIndex = list.findIndex(
        item => item && String(item.id || item.productId || "") === idStr
      );
      if (existsIndex >= 0) list.splice(existsIndex, 1);
      list.unshift(product);
      this.dynamicList = list;
      // 列表当前包含本地补插项，非纯服务端数据；不要消费“刚发布商品”补拉记录。
      this._productListFromServer = false;
      this.dataInitialized = true;
      this.isFirstLoad = false;
      return true;
    },

    async prependSingleProduct(productId) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      const idStr = String(productId);
      try {
        const res = await shopPageGet(this,
          `/product/${encodeURIComponent(idStr)}`,
          {},
          {
            showLoading: false,
            showError: false,
            resolveOnBusinessError: true,
          }
        );
        if (!isShopTaskActive(this, taskGeneration)) return;
        const product = res && res.data ? res.data : null;
        if (!product) return false;
        return this.prependProductToList(product);
      } catch (e) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        return false;
      }
    },

    buildShopListParams(sortType = this.currentSortType, priceAscending = this.currentPriceAscending, sizeOverride = null) {
      const categoryList = this.getCategoryFilterValue();
      const sourceList = this.getSourceFilterValue();
      const startTime =
        this.searchForm && this.searchForm.startTime
          ? this.searchForm.startTime
          : this.startTime;
      const endTime =
        this.searchForm && this.searchForm.endTime
          ? this.searchForm.endTime
          : this.endTime;

      const params = {
          ...contentFilterParams(this.hiddenSettings2),
        page: 1,
        size: sizeOverride || this.pageSize,
        sortType,
        priceAscending,
        keyword: this.keyword ? this.keyword : "",
        endTime: endTime ? endTime : "",
        startTime: startTime ? startTime : "",
      };
      if (categoryList) params.categoryList = categoryList;
      if (sourceList) params.sourceList = sourceList;
      const sourceUserId = this.searchForm && Array.isArray(this.searchForm.sourceUserId) && this.searchForm.sourceUserId.length > 0 ? this.searchForm.sourceUserId : '';
      if (sourceUserId) params.sourceUserId = sourceUserId;
      // 与 shopList 主请求保持同一口径：列表式风格下普通区必须排除置顶商品，否则重排会把
      // 已进置顶区的商品又塞回普通列表，分页窗口随之错位；档口品牌的筛选同样要带上。
      if (this.isListStyleActive) params.excludePinned = true;
      if (this.stallBrand && this.effectiveCurrentStyle === "stall") params.brand = this.stallBrand;
      return params;
    },

    async syncShopListOrderSilently() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      try {
        const requestSize = Math.max(
          Array.isArray(this.dynamicList) ? this.dynamicList.length : 0,
          this.pageSize
        );
        const params = this.buildShopListParams(
          this.currentSortType,
          this.currentPriceAscending,
          requestSize
        );
        const shopLink = this.getEffectiveShareShopLink();
        const url = this.shouldUsePublicShopApi()
          ? `/public/shop/${encodeURIComponent(shopLink)}/products`
          : `/product/user/${this.userId}`;
        const data = await shopPageGet(this, url, params, {
          showLoading: false,
        });
        if (!isShopTaskActive(this, taskGeneration)) return;

        const { list } = this.normalizeShopProductResponse(data);
        // 与普通列表保持同样的后处理：过滤已删除商品（ES 可能有极短延迟），
        // 并按"置顶优先"做一次页内稳定修正，避免重排后顺序与普通分页不一致。
        const nextList = this.sortShopProductPage(
          filterShopDeletedProducts(Array.isArray(list) ? list : [], this.pendingDeletedProductIds)
        );

        if (nextList.length) {
          this.dynamicList = nextList;
          return true;
        }
      } catch (e) {
          if (!isShopTaskActive(this, taskGeneration)) return; }
      return false;
    },

    patchSingleProduct(productId, patch = {}) {
      const idStr = String(productId);
      const index = (this.dynamicList || []).findIndex(
        (item) => item && String(item.id) === idStr
      );
      if (index < 0) return false;
      this.dynamicList.splice(index, 1, {
        ...this.dynamicList[index],
        ...patch,
      });
      return true;
    },

    moveSingleProductToTop(productId) {
      const idStr = String(productId);
      const list = Array.isArray(this.dynamicList) ? this.dynamicList : [];
      const index = list.findIndex(
        (item) => item && String(item.id) === idStr
      );
      if (index <= 0) return index === 0;
      const [target] = list.splice(index, 1);
      list.unshift(target);
      this.dynamicList = list;
      return true;
    },

    moveSingleProductNearby(productId) {
      const idStr = String(productId);
      const list = Array.isArray(this.dynamicList) ? this.dynamicList.slice() : [];
      const index = list.findIndex((item) => item && String(item.id) === idStr);
      if (index < 0) return false;
      const [target] = list.splice(index, 1);
      let insertAt = 0;
      for (let i = 0; i < list.length; i++) {
        if (list[i] && Number(list[i].isPinned) === 1) insertAt = i + 1;
        else break;
      }
      list.splice(insertAt, 0, target);
      this.dynamicList = list;
      return true;
    },

    //「刷新至指定位置」：把商品插到参照商品前/后（按更新时间排序的显示顺序）。
    // 参照商品不在已加载列表（置顶区/未加载）时退化为「刷新到附近」。
    moveSingleProductNearTarget(productId, targetId, position) {
      const idStr = String(productId);
      const targetIdStr = String(targetId);
      const list = Array.isArray(this.dynamicList) ? this.dynamicList.slice() : [];
      let insertAt = list.findIndex((item) => item && String(item.id) === targetIdStr);
      if (insertAt < 0) return this.moveSingleProductNearby(productId);

      const currentIndex = list.findIndex((item) => item && String(item.id) === idStr);
      const target = list[insertAt];
      if (currentIndex === insertAt) return false;
      if (currentIndex >= 0) list.splice(currentIndex, 1);

      // 移除自身后目标下标可能前移，重新定位
      insertAt = list.findIndex((item) => item && String(item.id) === targetIdStr);
      if (insertAt < 0) return false;
      if (position !== "before") insertAt += 1;

      // 不能插进置顶区内部/之前：与「刷新到附近」保持同一条置顶边界
      let pinnedBoundary = 0;
      for (let i = 0; i < list.length; i++) {
        if (list[i] && Number(list[i].isPinned) === 1) pinnedBoundary = i + 1;
        else break;
      }
      if (insertAt < pinnedBoundary) insertAt = pinnedBoundary;

      list.splice(insertAt, 0, target);
      this.dynamicList = list;
      return true;
    },

    // 打开「刷新至指定位置」弹层（当前商品 = 触发刷新的商品）
    openRefreshPositionPicker(productId) {
      const idStr = String(productId);
      const pools = [this.dynamicList, this.pinnedProducts];
      let product = null;
      for (const pool of pools) {
        if (Array.isArray(pool)) {
          product = pool.find((item) => item && String(item.id) === idStr);
          if (product) break;
        }
      }
      this.refreshPositionProduct = product || { id: productId };
      this.$nextTick(() => {
        const picker = this.$refs.refreshPositionPicker;
        if (picker && typeof picker.open === "function") {
          picker.open();
        } else {
          uni.showToast({ title: '位置选择暂不可用，请稍后重试', icon: 'none' });
        }
      });
    },

    // 弹层选定参照商品后：调刷新接口（带 targetProductId/position + 当前排序口径），成功后本地原地插入
    async handleRefreshPositionSelect({ target, position } = {}) {
      const current = this.refreshPositionProduct;
      if (!current || !current.id || !target || target.id == null) return;
      const productId = current.id;
      // 刷新落点字段跟列表排序口径走：按发布时间排序 → create_time（限同组）；按更新时间排序 → update_time
      const byCreated = this.isListStyleActive && this.normalizeShopListSortType(this.currentSortType) === "created";
      try {
        uni.showLoading({ title: '刷新中...' });
        const result = await this.$post(
          `/product/${productId}/refresh`,
          { targetProductId: target.id, position, sortType: byCreated ? 'created' : 'updated' },
          { showLoading: false }
        );
        uni.hideLoading();
        if (result && (result.success || result.code === 200)) {
          const now = Date.now();
          let patch;
          if (byCreated) {
            // 后端把 create_time 设为目标 create_time ±1s（钳制不跨出今天、不超当前），本地镜像同样口径
            const baseMs = this.parseTimeToMs(
              target.createTime || target.create_time || target.relaCreateTime || target.rela_create_time
            );
            let patchMs = position === 'before' ? Math.min(baseMs + 1000, now) : baseMs - 1000;
            const dayStart = new Date(now);
            dayStart.setHours(0, 0, 0, 0);
            if (patchMs < dayStart.getTime()) patchMs = dayStart.getTime();
            patch = {
              createTime: patchMs,
              create_time: patchMs,
              createdAt: patchMs,
              created_at: patchMs,
              relaCreateTime: patchMs,
              rela_create_time: patchMs,
              updateTime: now,
              update_time: now,
            };
          } else {
            // 后端把 update_time 设为目标 update_time ±1s，本地用同样口径补显示字段
            const baseMs = this.parseTimeToMs(target.updateTime || target.update_time || target.relaCreateTime);
            const patchMs = position === 'before' ? Math.min(baseMs + 1000, now) : Math.max(baseMs - 1000, 0);
            patch = { updateTime: patchMs, update_time: patchMs };
          }
          uni.showToast({ title: result.message || '刷新成功', icon: 'success' });
          this.handleOwnerProductAction({
            type: 'refresh',
            productId,
            patch,
            moveTargetId: String(target.id),
            movePosition: position === 'before' ? 'before' : 'after',
          });
          return;
        }
        uni.showToast({ title: (result && result.message) || '刷新失败', icon: 'none' });
      } catch (error) {
        uni.hideLoading();
        console.error('[商品刷新] 刷新至指定位置失败', error);
        uni.showToast({ title: '刷新失败，请稍后重试', icon: 'none' });
      }
    },

    // updateTime 可能是时间戳(ms)或 "yyyy-MM-dd HH:mm:ss" 字符串，统一转 ms
    parseTimeToMs(value) {
      if (value == null || value === '') return Date.now();
      if (typeof value === 'number') return value;
      const numeric = Number(value);
      if (!Number.isNaN(numeric) && numeric > 0) return numeric;
      const parsed = Date.parse(String(value).replace(/-/g, '/'));
      return Number.isNaN(parsed) ? Date.now() : parsed;
    },

    normalizeOwnerListAfterPatch(productId, patch = {}, options = {}) {
      const {
        moveToTop = false,
        moveNearby = false,
        moveTargetId = "",
        movePosition = "",
      } = options || {};
      const patched = patch && typeof patch === "object"
        ? this.patchSingleProduct(productId, patch)
        : false;

      if (moveToTop) {
        this.moveSingleProductToTop(productId);
      } else if (moveNearby) {
        this.moveSingleProductNearby(productId);
      } else if (moveTargetId) {
        // 刷新至指定位置」：插到参照商品前/后
        this.moveSingleProductNearTarget(productId, moveTargetId, movePosition);
      }

      // 取顶后不需要整页刷新，但要确保当前项状态已经立即落到列表里
      if (!moveToTop && patched && Object.prototype.hasOwnProperty.call(patch || {}, "isPinned")) {
        this.dynamicList = Array.isArray(this.dynamicList) ? this.dynamicList.slice() : [];
      }

      return patched || moveToTop;
    },

    // 置顶/取顶后同步置顶商品快照（pinnedProducts，来自 /product/user/{id}/pinned）：
    // 置顶时把商品补进快照，否则列表区会按 isPinned 过滤掉它、置顶区又没有它 -> 商品消失；
    // 取顶时从快照移除，否则置顶区会残留已取顶的商品，与普通列表重复显示。
    syncPinnedProductsAfterPin(productId, patch = {}) {
      if (!patch || !Object.prototype.hasOwnProperty.call(patch, "isPinned")) return;
      const idStr = String(productId);
      const getId = (item) =>
        item && (item.id || item.productId || item.product_id || item.relaId || item.rela_id);
      const matchId = (item) => {
        const value = getId(item);
        return value !== undefined && value !== null && String(value) === idStr;
      };
      const list = Array.isArray(this.pinnedProducts) ? this.pinnedProducts : [];
      const index = list.findIndex(matchId);

      if (patch.isPinned === 1) {
        if (index >= 0) return;
        const target = (this.dynamicList || []).find(matchId);
        if (!target) return;
        this.pinnedProducts = [target].concat(list);
        return;
      }

      if (index < 0) return;
      this.pinnedProducts = list.filter((_, i) => i !== index);
    },

    clearDeletedProductListCaches() {
      const shopKey = this.userId || this.getEffectiveShareShopLink() || "";
      if (!shopKey) return;
      try {
        const prefix = `shop_product_list_v1_${shopKey}_`;
        const keys = (uni.getStorageInfoSync() || {}).keys || [];
        keys.filter((key) => key.startsWith(prefix)).forEach((key) => uni.removeStorageSync(key));
        uni.removeStorageSync(`__shop_first_page__:${shopKey}`);
        uni.removeStorageSync(`__album_batch_cache__:${shopKey}`);
        uni.removeStorageSync(`shop_pinned_products_${shopKey}`);
      } catch (e) {
        console.warn("[商品删除] 清理店铺列表缓存失败", e);
      }
    },

    removeSingleProduct(productId) {
      const idStr = String(productId);
      this.clearDeletedProductListCaches();
      this.pinnedProducts = filterShopDeletedProducts(this.pinnedProducts, [idStr]);
      // 刚发布商品会保留一份本地快照用于列表延迟时补插；删除时必须同步清理，
      // 否则返回店铺页后 restorePendingPublishedProduct 会把已删除商品再次插回列表。
      try {
        const pending = uni.getStorageSync(SHOP_PENDING_PUBLISHED_PRODUCT_KEY);
        const pendingId = pending && (pending.productId
          || (pending.product && (pending.product.id || pending.product.productId)));
        if (pendingId !== undefined && pendingId !== null && String(pendingId) === idStr) {
          uni.removeStorageSync(SHOP_PENDING_PUBLISHED_PRODUCT_KEY);
        }
      } catch (e) {
        console.warn("[商品删除] 清理待发布快照失败", e);
      }

      const list = Array.isArray(this.dynamicList) ? this.dynamicList : [];
      const nextList = list.filter((item) => {
        if (!item) return true;
        const itemId = item.id || item.productId || item.product_id || item.relaId || item.rela_id;
        return itemId === undefined || itemId === null || String(itemId) !== idStr;
      });
      if (nextList.length === list.length) return false;
      this.dynamicList = nextList;
      return true;
    },

    handleOwnerProductAction(payload = {}) {
      if (!payload || !payload.productId) return;
      // 定位弹窗来的操作：把结果同步回弹窗，实现「商品原地静默刷新」——
      // 弹窗不关闭、位置不变，删除的移出、置顶/上下架的按钮文案就地切换。
      const locator = this.$refs.productTimelineLocator;
      if (locator && typeof locator.applyOwnerAction === "function") {
        locator.applyOwnerAction(payload);
      }
      // 快速连续点击多个商品的置顶/取顶时，多个处理会并发改写列表、各自再还原滚动位置，
      // 互相打断会把页面拽到错误的滚动位置，也会重复发起列表重排。这里按调用顺序串行处理。
      const previous = this._ownerActionQueue || Promise.resolve();
      const run = () => this.runOwnerProductAction(payload);
      const current = previous.then(run, run);
      this._ownerActionQueue = current.catch(() => {});
      return current;
    },

    async runOwnerProductAction(payload = {}) {
      const {
        type,
        productId,
        patch,
        moveToTop = false,
        resortFromServer = false,
      } = payload || {};
      if (!productId) return;

      // 「刷新至指定位置」：组件请求打开参照商品选择弹层（参考小程序交互）
      if (type === "refresh-position-request") {
        this.openRefreshPositionPicker(productId);
        return;
      }

      // 列表更新会重挂载整片 DOM，图片重新懒加载时高度短暂塌陷，
      // 浏览器会把 scrollTop 钳到 0（页面被拉回最顶部），这里把操作前的位置锁住并在之后还原。
      await this.keepScrollPositionWhile(async () => {
        if (type === "delete") {
          this.removeSingleProduct(productId);
          // 当前页原地移除；再次回到店铺时复用已有删除刷新流程。
          const previous = uni.getStorageSync("__shop_product_change__");
          const previousIds = previous && previous.type === "delete"
            && shouldConsumeShopProductChange(previous, this.userId)
            ? (previous.productIds || [previous.productId]) : [];
          uni.setStorageSync("__shop_product_change__", {
            type: "delete",
            userId: this.userId,
            productId,
            productIds: mergeShopDeletedProductIds(previousIds, [productId]),
          });
          return;
        }

        if (type === "refresh") {
          this.normalizeOwnerListAfterPatch(productId, patch, {
            moveToTop: !!moveToTop,
            moveNearby: !!payload.moveNearby,
            moveTargetId: payload.moveTargetId || "",
            movePosition: payload.movePosition || "",
          });
          return;
        }

        const isPinChange =
          patch && Object.prototype.hasOwnProperty.call(patch, "isPinned");

        // 必须把商品挪到列表首位：ProductList 的置顶区是从"已渲染的那截列表"里挑 isPinned 的项
        // （见 buildListStyleDisplayList），而列表会被渐进渲染截断，深处的商品进不了置顶区。
        this.normalizeOwnerListAfterPatch(productId, patch, { moveToTop });
        this.syncPinnedProductsAfterPin(productId, patch);
        // 置顶/取顶改变了服务端结果集，已加载的分页窗口会整体位移，必须按服务端当前
        // 窗口重建列表并补拉到可滚动，否则后续分页会漏商品甚至彻底拉不动（见该方法注释）。
        if (isPinChange) {
          this.scheduleProductListResync("pin-change");
        } else if (resortFromServer) {
          await this.syncShopListOrderSilently();
        }
      });
    },

    clearProductListResyncTimer() {
      if (this._pinResyncTimer) {
        clearShopPageTask(this, this._pinResyncTimer);
        this._pinResyncTimer = null;
      }
    },

    /**
     * 置顶/取顶后按服务端当前结果重建已加载列表，并保证列表仍然可以滚动。
     *
     * 两个必须处理的问题（只在快速连点多个商品时才会明显暴露）：
     * 1) 列表式风格普通区请求带 excludePinned：商品置顶后会从服务端结果集消失，后面的商品
     *    整体前移一位。客户端仍按旧窗口翻页，就会跳过位移处的那几个商品——它们既不重复也
     *    不会在下一次加载中出现，只能整页刷新才看得到，看起来就是"分页拉取没起作用"。
     *    这里用服务端当前窗口重新拉相同条数，让 dynamicList 与服务端分页边界重新对齐。
     * 2) 商品从竖向列表挪进横向置顶区后，列表内容变矮；一旦撑不满滚动区，scroll-view 不再
     *    产生滚动，@scrolltolower 永远不触发，后续分页全部停摆。重排结束后补拉到可滚动为止。
     *
     * 连续点击多个商品时用定时器合并成一次，避免逐个触发多轮串行重排。
     */
    scheduleProductListResync(reason = "") {
      if (!isShopTaskActive(this)) return;
      this.clearProductListResyncTimer();
      this._pinResyncTimer = scheduleShopPageTask(this, () => {
        this._pinResyncTimer = null;
        this.runProductListResync(reason);
      }, 300);
    },

    async runProductListResync(reason = "") {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (this.activeTab !== "product" || this.albumLocked) return;
      if (this.isLoading) return;
      const loadedCount = Array.isArray(this.dynamicList) ? this.dynamicList.length : 0;
      if (!loadedCount) return;
      // 已无下一页时不存在"分页窗口错位"和"拉不动"的问题，不必多发一次重排请求
      if (!this.hasMore) return;
      if (!this.userId && !this.getEffectiveShareShopLink()) return;

      const requestSeq = this.productListRequestSeq;
      const synced = await this.syncShopListOrderSilently();
      if (!isShopTaskActive(this, taskGeneration)) return;
      // 期间若有别的列表请求（如滚到底加载更多）已完成，以那次结果为准，不能覆盖它的分页进度
      if (requestSeq !== this.productListRequestSeq) return;
      if (!synced) return;
      this.backfillProductListUntilScrollable(reason);
    },

    // 静默刷新：执行 task 前记住滚动位置，结束后还原到该位置。
    async keepScrollPositionWhile(task) {
      const top = Number(this._pendingNavbarScrollTop) || 0;
      if (top <= 0) {
        return typeof task === "function" ? await task() : null;
      }
      this.scrollAnimEnabled = false;
      try {
        const result = typeof task === "function" ? await task() : null;
        await this.restoreScrollTargetTop(top);
        return result;
      } finally {
        this.scrollAnimEnabled = true;
      }
    },

    // scroll-view 只在 scroll-top 值变化时滚动：先写相邻值再回写目标位置。
    // 列表重建后图片需要一点时间撑开，故多兜几次，确保最终停回原位。
    async restoreScrollTargetTop(top) {
      if (!top || top <= 0) return;
      const apply = () => {
        this.scrollTargetTop = Math.max(0, top - 1);
        this.$nextTick(() => {
          this.scrollTargetTop = top;
        });
      };
      try {
        await this.$nextTick();
        apply();
        for (const delay of [80, 200, 400]) {
          await new Promise((resolve) => setTimeout(resolve, delay));
          // 已经还原到目标位置就收手，避免打断用户此后的滚动
          if (Math.abs((this._pendingNavbarScrollTop || 0) - top) <= 2) return;
          apply();
        }
      } catch (e) { /* ignore */ }
    },

    async refreshSingleProduct(productId, options = {}) {
      const { moveToTop = false } = options || {};
      const idStr = String(productId);
      const index = (this.dynamicList || []).findIndex(
        (item) => item && String(item.id) === idStr
      );
      try {
        const res = await this.$get(
          `/product/${encodeURIComponent(idStr)}`,
          {},
          {
            showLoading: false,
          }
        );
        const product = res && res.data ? res.data : null;
        if (!product) return false;
        if (index < 0) {
          if (moveToTop) {
            const list = Array.isArray(this.dynamicList) ? this.dynamicList.slice() : [];
            list.unshift(product);
            this.dynamicList = list;
            return true;
          }
          return false;
        }
        if (moveToTop) {
          const list = Array.isArray(this.dynamicList) ? this.dynamicList.slice() : [];
          const merged = {
            ...list[index],
            ...product,
          };
          list.splice(index, 1);
          list.unshift(merged);
          this.dynamicList = list;
          return true;
        }
        this.dynamicList.splice(index, 1, {
          ...this.dynamicList[index],
          ...product,
        });
        return true;
      } catch (e) {
        return false;
      }
    },

    // 2. 检查推送状态
    async checkPushStatus() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      try {
        console.log('[checkPushStatus] 开始检查推送状态, userId:', this.userId);
        const summaryLoaded = await this.tryLoadShopHeaderStatsSummary();
        if (!isShopTaskActive(this, taskGeneration)) return;
        if (summaryLoaded && this.hasCompleteShopHeaderStats()) {
          this.prepareNativeShareImage();
          return;
        }
        const publicShopLink = this.shouldUsePublicShopApi()
          ? this.getEffectiveShareShopLink()
          : "";
        const statsUrl = publicShopLink
          ? `/public/shop/${encodeURIComponent(publicShopLink)}/dynamic/stats`
          : "/product/dynamic/stats";
        const statsParams = publicShopLink ? {} : { userId: this.userId };
        const data = await shopPageGet(this,
          statsUrl,
          statsParams,
          {
            showLoading: false,
            // 新账号尚未创建店铺时统计接口会返回业务 404；不应影响已发布商品的本地回填。
            resolveOnBusinessError: true,
            showError: false,
          }
        );
        if (!isShopTaskActive(this, taskGeneration)) return;
        console.log('[checkPushStatus] API返回数据:', JSON.stringify(data));
        if (data && data.success) {
          // 服务端接口同样是权威来源，标记后缓存/shopHome 不再覆盖
          this.applyShopHeaderStats({
            totalDynamicCount: data.data?.totalDynamicCount,
            todayDynamicCount: data.data?.todayDynamicCount
          }, true, true);
          console.log('[checkPushStatus] 更新后的pushStatus:', this.pushStatus);
        } else {
          console.log('[checkPushStatus] 数据获取失败, data.success:', data?.success);
        }
        await this.loadShopVisitCount();
        if (!isShopTaskActive(this, taskGeneration)) return;
        // 店铺统计数据加载完成后，预生成右上角原生分享菜单所需的分享封面图
        // （与弹窗中"分享给好友"按钮的分享图保持一致）
        this.prepareNativeShareImage();
      } catch (error) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.error("[checkPushStatus] 检查推送状态失败:", error);
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        // 统计加载收尾：接口失败/新店无数据时数字落 0，
        // 加载中的 "-" 占位符只在请求未完成期间显示，避免"无数据不显示 0"。
        this.fallbackMissingShopStatsToZero();
      }
    },
    /** 统计收尾兜底：仍未取到真实数值（null/undefined）的统计项统一置 0。 */
    fallbackMissingShopStatsToZero() {
      const ps = this.pushStatus || {};
      if (typeof ps.todayDynamicCount !== "number"
        || typeof ps.totalDynamicCount !== "number") {
        this.pushStatus = {
          ...ps,
          todayDynamicCount: typeof ps.todayDynamicCount === "number" ? ps.todayDynamicCount : 0,
          totalDynamicCount: typeof ps.totalDynamicCount === "number" ? ps.totalDynamicCount : 0,
        };
      }
      if (typeof this.shopVisitCount !== "number") {
        this.shopVisitCount = 0;
      }
    },
    async loadShopVisitCount(forceRefresh = false) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      // in-flight 去重：onShow 的 checkPushStatus 与 60s 访问数轮询可能并发触发，
      // 飞行中直接跳过，避免 visit-count 接口重复调用
      if (this._visitCountLoading) return;
      this._visitCountLoading = true;
      try {
        const publicShopLink = this.shouldUsePublicShopApi()
          ? this.getEffectiveShareShopLink()
          : "";
        if (!this.userId && !publicShopLink) {
          this.shopVisitCount = null;
          return;
        }
        const url = publicShopLink
          ? `/public/shop/${encodeURIComponent(publicShopLink)}/visit-count`
          : "/user/shop/visit-count";
        const params = publicShopLink
          ? {}
          : {
              userId: Number(this.userId) || this.userId,
            };
        const res = await shopPageGet(this,
          url,
          params,
          {
            showLoading: false,
            resolveOnBusinessError: true,
            showError: false,
          }
        );
        if (!isShopTaskActive(this, taskGeneration)) return;
        if (res && res.code === 200) {
          this.mergeShopVisitCount(res.data);
          this.persistShopHeaderStatsCache();
        }
      } catch (e) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.warn("[loadShopVisitCount] 加载失败:", e);
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        this._visitCountLoading = false;
      }
    },
    goBack() {
      const fallbackToDynamic = () => {
        uni.switchTab({
          url: "/pages/index/index",
        });
      };
      try {
        const pages = getCurrentPages ? getCurrentPages() : [];
        if (!pages || pages.length <= 1) {
          fallbackToDynamic();
          return;
        }
      } catch (e) { }

      uni.navigateBack({
        delta: 1,
        fail: fallbackToDynamic,
      });
    },
    handlesearchs() {
      const keyword = (this.keyword || "").trim();
      uni.navigateTo({
        url: this.fromShare
          ? buildShareShopUrl("/subpages/productList/productList", {
            userId: this.userId || "",
            shopLink: this.getEffectiveShareShopLink(),
            keyword
          })
          : `/subpages/productList/productList?userId=${this.userId || ""
          }&keyword=${encodeURIComponent(keyword)}`,
        success: () => {

        },
        fail: () => {
          uni.showToast({
            title: "跳转失败，请重试",
            icon: "none",
            duration: 2000,
          });
        },
      });
    },
    handleSearch(e) {
      if (e && e.detail && typeof e.detail.value === "string") {
        this.keyword = e.detail.value;
        this.performKeywordSearch();
        return;
      }
      this.openProductFilter();
    },
    performKeywordSearch() {
      const keyword = (this.keyword || "").trim();
      if (!keyword) {
        uni.showToast({
          title: "请输入搜索关键词",
          icon: "none",
          duration: 2000,
        });
        return;
      }
      this.keyword = keyword;
      const targetUrl = this.fromShare
        ? buildShareShopUrl("/subpages/productList/productList", {
          userId: this.userId || "",
          shopLink: this.getEffectiveShareShopLink(),
          keyword
        })
        : `/subpages/productList/productList?userId=${this.userId || ""
        }&keyword=${encodeURIComponent(keyword)}`;
      uni.navigateTo({
        url: targetUrl,
        success: () => {
          this.keyword = "";
        },
        fail: () => {
          uni.showToast({
            title: "跳转失败，请重试",
            icon: "none",
            duration: 2000,
          });
        },
      });
    },
    openProductFilter() {
      const dialog = this.$refs && this.$refs.searchProductDialog;
      if (!dialog || !dialog.open) return;
      // 2026-10 改版：筛选弹窗里的「标签」直接用店铺分类树（categoryList）。
      // 分类树正常在进店时就预加载好了；这里兜底补一次，避免首屏分类请求失败/超时时
      // 弹窗里没有分组可显示（弹窗会通过 watch 在数据到达后自动刷新分组）。
      if (!Array.isArray(this.categoryList) || this.categoryList.length === 0) {
        this.shopcategory().catch((error) => {
          console.warn("[店铺页] 打开筛选前补拉分类树失败:", error);
        });
      }
      dialog.open(this.searchForm).then((res) => {
        if (!res) return;
        Object.assign(this.searchForm, res);
        this.startTime = this.searchForm.startTime || "";
        this.endTime = this.searchForm.endTime || "";
        this.sourceList = Array.isArray(this.searchForm.sourceList)
          ? this.searchForm.sourceList
          : [];
        this.categoryIds = this.getCategoryFilterValue();
        this.reloadProductListForFilter();
      });
    },
    reloadProductListForFilter() {
      this.pageNo = 1;
      this.hasMore = true;
      this.dynamicList = [];
      return this.restartProductListRequest();
    },
    clearDateFilter() {
      if (!this.searchForm) return;
      this.searchForm.startTime = "";
      this.searchForm.endTime = "";
      this.startTime = "";
      this.endTime = "";
      this.reloadProductListForFilter();
    },
    clearSourceFilter() {
      if (!this.searchForm) return;
      this.searchForm.sourceList = [];
      this.sourceList = [];
      this.reloadProductListForFilter();
    },
    clearCategoryFilter() {
      if (!this.searchForm) return;
      this.searchForm.categoryList = [];
      this.categoryIds = "";
      this.reloadProductListForFilter();
    },
    toggleStyle() {
      // 切换展示风格
      const styles = [
        "waterfall",
        "mall",
        "three-column",
        "single-list",
        "large-image",
        "dynamic",
        "multi-list",
      ];
      const currentIndex = styles.indexOf(this.currentStyle);
      const nextIndex = (currentIndex + 1) % styles.length;
      this.currentStyle = styles[nextIndex];
    },
    async shareShop() {
      this.productShare = false;
      await this.loadShareProductImages();
      this.$refs.shareModal.open();
    },

    // 分享封面素材来源：置顶区商品在前，其后按当前列表顺序（与页面展示顺序一致），按 id 去重
    getShareCoverPageProducts() {
      const pinned = Array.isArray(this.pinnedProducts) ? this.pinnedProducts : [];
      const list = Array.isArray(this.dynamicList) ? this.dynamicList : [];
      const merged = [];
      const seen = {};
      pinned.concat(list).forEach((item) => {
        if (!item) return;
        const id = getProductId(item);
        if (id) {
          if (seen[id]) return;
          seen[id] = true;
        }
        merged.push(item);
      });
      return merged;
    },

    // 抽离：加载"最近上新图"作为分享封面三图素材，供弹窗分享与右上角原生分享菜单共用
    async loadShareProductImages() {
      try {
        const userId =
          this.userId || (this.userInfo ? this.userInfo.userId : "");
        if (!userId) {
          this.shareProductImagesRemote = [];
          return;
        }
        const res = await this.$get(
          `/product/user/${userId}/latest-images`,
          {
            limit: 6,
          },
          {
            showLoading: false,
          }
        );
        const list = res && res.data ? res.data : [];
        const toDisplayUrl = (v) => {
          if (!v) return "";
          const raw = String(v).trim();
          if (/^https?:\/\//i.test(raw)) return raw;
          if (raw.startsWith("/static/")) return raw;
          let path = raw;
          path = path.replace(/^\/api\/files\//i, "");
          path = path.replace(/^api\/files\//i, "");
          path = path.replace(/^\/files\//i, "");
          path = path.replace(/^files\//i, "");
          path = path.replace(/^\/uploads\//i, "");
          path = path.replace(/^uploads\//i, "");
          path = path.replace(/^\/+/, "");
          return `${uploadUrl}${path}`;
        };

        // 检查URL是否为视频
        const isVideoUrl = (url) => {
          if (!url) return false;
          const u = String(url).toLowerCase();
          return u.endsWith('.mp4') || u.endsWith('.mov') || u.endsWith('.avi') || u.includes('/video/');
        };

        this.shareProductImagesRemote = (Array.isArray(list) ? list : [])
          .map(img => {
            const raw = String(img).trim();
            // 如果是视频URL，使用视频封面图替代
            if (isVideoUrl(raw)) {
              if (raw.includes('/api/files/')) {
                return raw.replace(/\.(mp4|mov|avi|wmv|m4v)$/i, '.jpeg');
              }
            }
            return raw;
          })
          .map((img) => toDisplayUrl(img))
          .filter(Boolean)
          .slice(0, 6);
      } catch (e) {
        this.shareProductImagesRemote = [];
      }
    },

    // 供右上角小程序原生分享菜单使用：后台预生成与弹窗中"分享给好友"按钮一致的分享封面图
    async prepareNativeShareImage() {
      try {
        await this.loadShareProductImages();
        const modal = this.$refs && this.$refs.shareModal;
        if (modal && typeof modal.prepareShareCardImage === "function") {
          await modal.prepareShareCardImage();
        }
      } catch (e) {
        // 预生成失败不影响页面，分享时会退回默认头像
      }
    },

    // 页面级分享遮罩：关闭 / 点击遮罩
    closePageShareOverlay() {
      if (
        this.productListRefForShare &&
        typeof this.productListRefForShare.closeSharePopup === "function"
      ) {
        this.productListRefForShare.closeSharePopup();
      }
      this.pageShareOverlayOpen = false;
      this.pageShareItem = null;
      this.productListRefForShare = null;
    },
    onPageShareMaskClick() {
      this.closePageShareOverlay();
    },
    onPageShareWeixin() {
      if (this.productListRefForShare) {
        if (
          typeof this.productListRefForShare.handleWeixinShareButtonClick ===
          "function"
        ) {
          this.productListRefForShare.handleWeixinShareButtonClick();
        } else if (
          typeof this.productListRefForShare.shareToFriend === "function"
        ) {
          this.productListRefForShare.shareToFriend();
        }
      }
    },
    // ========== 单商品分享封面（2026-10）：图集三图合成 + 视频截帧下载验证 ==========
    // 素材统一走公共解析 getProductMediaList（兼容 imageList 里视频/图片混排），
    // 域名补全用本页 toDisplayUrl（与图片展示同一口径）
    buildProductShareMedia(item) {
      const mediaList = getProductMediaList(item);
      const toUrl = (media) => this.toDisplayUrl(
        typeof media === "string" ? media : (media.fileUrl || media.url || media.path || ""));
      const imageUrls = mediaList.filter((m) => !isVideoMedia(m)).map(toUrl).filter(Boolean);
      const firstVideo = mediaList.find((m) => isVideoMedia(m)) || null;
      const videoUrl = firstVideo ? toUrl(firstVideo) : "";
      return { imageUrls, videoUrl };
    },
    // 下载验证候选：微信分享卡片对失效 URL 直接显示破图（视频截帧的 .jpeg 约定不保证存在），
    // 先 getImageInfo 验证并换本地临时路径；全部失败返回空串（由调用方兜底）
    verifyShareCoverCandidates(candidates) {
      const rows = Array.isArray(candidates) ? candidates.filter(Boolean) : [];
      if (!rows.length) return Promise.resolve("");
      return rows.reduce((chain, url) => chain.then((found) => {
        if (found) return found;
        return new Promise((resolve) => {
          uni.getImageInfo({
            src: url,
            success: (res) => resolve((res && res.path) || ""),
            fail: () => resolve(""),
          });
        });
      }), Promise.resolve(""));
    },
    // 图集商品三图 canvas 封面：shareCover.js 通用合成（与时间组分享卡片同款 5:4 规格），串行绘制
    buildItemShareCoverCanvas(imageUrls) {
      const owner = this.userInfo || {};
      const previous = this._itemShareCoverQueue || Promise.resolve();
      const run = previous
        .then(() => drawItemShareCover({
          canvasId: "userItemShareCover",
          scope: this,
          urls: (Array.isArray(imageUrls) ? imageUrls : []).slice(0, 3),
          avatar: this.toDisplayUrl(owner.userAvatar || owner.avatar || ""),
          nickname: owner.nickname || "",
          // 单商品分享不展示「总数/人气」统计（那是整组口径），空数组只渲染图组
          stats: [],
        }).catch(() => ""))
        .then((path) => path || "");
      this._itemShareCoverQueue = run.then(() => undefined);
      return run;
    },
    // 单商品分享封面 promise：图集(≥2 图)走三图合成；单图/视频走「截帧 → 图片」验证候选
    buildProductShareCoverPromise(item) {
      const { imageUrls, videoUrl } = this.buildProductShareMedia(item);
      if (imageUrls.length >= 2) return this.buildItemShareCoverCanvas(imageUrls);
      const candidates = [];
      if (videoUrl) {
        const snapshot = generateVideoCoverUrl(videoUrl);
        if (snapshot) candidates.push(snapshot);
      }
      candidates.push(...imageUrls);
      return this.verifyShareCoverCandidates(candidates);
    },
    recordNativeProductShare(item) {
      if (!this.isOwner || !item || !item.id) return;
      const shareRef = this.productListRefForShare;
      if (shareRef && typeof shareRef.markProductShared === "function") {
        shareRef.markProductShared(item);
        return;
      }
      const sharedAt = new Date().toISOString();
      this.handleOwnerProductAction({
        type: "patch",
        productId: item.id,
        patch: { lastSharedAt: sharedAt },
      });
    },

    getShopProductListRef() {
      const productRef = this.$refs.productRef;
      return productRef && (productRef.$refs.productListRef || productRef.$refs.mallShareProxyRef);
    },
    handleShopTimelineOpen(context) {
      this.$nextTick(() => {
        const locator = this.$refs.productTimelineLocator;
        if (!locator || locator.open(context) !== true) {
          uni.showToast({ title: "定位功能暂不可用，请稍后重试", icon: "none" });
        }
      });
    },
    handleShopTimelineProductTap(item) {
      const locator = this.$refs.productTimelineLocator;
      if (locator) locator.close();
      const list = this.getShopProductListRef();
      if (list && typeof list.handleTimelineProductTap === "function") {
        list.handleTimelineProductTap(item);
      }
    },
    handleShopTimelineOwnerAction(payload) {
      const list = this.getShopProductListRef();
      if (list && typeof list.handleTimelineOwnerAction === "function") {
        list.handleTimelineOwnerAction(payload);
      }
    },
    handleShopTimelineVisitorAction(payload) {
      const list = this.getShopProductListRef();
      if (list && typeof list.handleTimelineVisitorAction === "function") {
        list.handleTimelineVisitorAction(payload);
      }
    },
    // 橱窗卡片分享：登录校验后复用页面级分享面板（同 ProductList 列表分享动作）
    onDecorateQuickShare(product) {
      if (!product) return;
      const token = uni.getStorageSync('token');
      if (!token && !isShareShopSession()) {
        uni.showToast({ title: '请先登录', icon: 'none' });
        return;
      }
      this.handleOpenSharePanel(product);
    },
    // 橱窗卡片购买：动作对齐商城模式 onBuy（handleOpenSpec 内含访客登录门控）
    // 原因：橱窗商品是装修快照/商品详情（完整行，含价格可见性配置如 priceType=1 私密），
    // 而商城列表接口 /product/user 不返回这些字段、弹层按默认公开处理；
    // 为与商城口径一致，拉最新详情后剔除价格可见性字段再开弹层
    async onDecorateBuy(product) {
      if (!product) return;
      const pid = product.id || product.productId;
      if (pid) {
        try {
          const list = await this.batchGetProductsByIds([pid], { showError: false });
          const fresh = list && list.length > 0 ? list[0] : null;
          if (fresh && fresh.id) product = fresh;
        } catch (e) {
          console.warn('[user] 橱窗购买获取商品最新数据失败，使用装修快照:', e);
        }
      }
      this.handleOpenSpec({ item: this.normalizeDecorateProductForSpec(product), mode: "buy" });
    },

    // 对齐商城列表数据口径：剔除价格/备注可见性字段（列表接口本身不返回这些字段，弹层按公开处理）
    normalizeDecorateProductForSpec(product) {
      if (!product || typeof product !== "object") return product;
      const next = { ...product };
      ["priceType", "priceUsers",
        "price1Type", "price1Users", "price2Type", "price2Users",
        "price3Type", "price3Users", "price4Type", "price4Users",
        "remarkType", "remarkUsers"].forEach((key) => delete next[key]);
      return next;
    },

    prepareSpecProduct(item) {
				if (!item) return null;
				const productItem = JSON.parse(JSON.stringify(item));
				productItem.selectedColor = null;
				productItem.selectedSize = null;
				if (!productItem.specDetailList) {
					productItem.specDetailList = JSON.stringify([{
						specValue: "默认",
						subSpecValue: "默认",
						price: productItem.displayPrice || productItem.price || 0,
						stock: productItem.inventory || 999,
						image: []
					}]);
				} else if (Array.isArray(productItem.specDetailList)) {
					productItem.specDetailList = JSON.stringify(productItem.specDetailList.map(spec => ({
						...spec,
						image: Array.isArray(spec.image) ? spec.image : []
					})));
				} else if (typeof productItem.specDetailList !== 'string') {
					productItem.specDetailList = JSON.stringify([{
						specValue: "默认",
						subSpecValue: "默认",
						price: productItem.displayPrice || productItem.price || 0,
						stock: productItem.inventory || 999,
						image: []
					}]);
				}
				return productItem;
			},
    // 列表点击分享后，在父页面打开 ProductSharePanel
    handleOpenSharePanel(item) {
      this.pageShareItem = item || null;
      this.$nextTick(() => {
        this.productShare = true;
        this.pageShareOverlayOpen = true;
        const productRef = this.$refs.productRef;
        this.productListRefForShare =
          productRef &&
          (productRef.$refs.mallShareProxyRef ||
            productRef.$refs.productListRef);
      });
    },

    onProductShare({ scene, product }) {
      if (product && (scene === "friend" || scene === "moments" || scene === "poster")) {
        this.recordNativeProductShare(product);
      }
    },

    onProductShareChannelClick({ key, product }) {
      if (product && (key === "wechatFriend" || key === "moments" || key === "poster")) {
        this.recordNativeProductShare(product);
      }
    },

    onPageShareMoments() {
      if (
        this.productListRefForShare &&
        typeof this.productListRefForShare.handleShareToMoments === "function"
      ) {
        this.productListRefForShare.handleShareToMoments();
      }
    },
    onPageSharePoster() {
      if (
        this.productListRefForShare &&
        typeof this.productListRefForShare.generatePoster === "function"
      ) {
        this.productListRefForShare.generatePoster();
      }
    },
    onPageShareCopyLink() {
      if (
        this.productListRefForShare &&
        typeof this.productListRefForShare.copyFriendLink === "function"
      ) {
        this.productListRefForShare.copyFriendLink();
      }
    },

    /** ShopDecorateView 视频项点击：打开页面级播放遮罩（盖住导航栏/底部栏） */
    onDecorateVideoPlay(payload) {
      const url = payload && payload.url;
      if (!url) return;
      this.clearDecorateVideoLoadingTimer();
      this.decorateVideoPlayer = {
        visible: true,
        url,
        poster: getVideoPosterUrl({ fileUrl: url, poster: payload.poster }, uploadUrl),
        loadingState: createVideoLoadingState(),
        session: Number(this.decorateVideoPlayer.session || 0) + 1,
      };
      this.scheduleDecorateVideoLoadingTimer();
    },
    onDecorateVideoEvent(eventName, event) {
      const player = this.decorateVideoPlayer;
      if (!player.visible || !player.loadingState) return;
      const dataset = event && event.currentTarget && event.currentTarget.dataset || {};
      if ((dataset.session !== undefined && Number(dataset.session) !== player.session) ||
          (dataset.attempt !== undefined && Number(dataset.attempt) !== player.loadingState.attempt)) return;
      this.decorateVideoPlayer = { ...player,
        loadingState: reduceVideoLoadingState(player.loadingState, eventName, event && event.detail || {}) };
      this.scheduleDecorateVideoLoadingTimer();
    },
    onDecorateVideoLoadingTap() {
      const player = this.decorateVideoPlayer;
      if (!player.visible || !player.loadingState) return;
      if (player.loadingState.status === 'error') return this.retryDecorateVideoPlayer();
      if (player.loadingState.status === 'paused') this.onDecorateVideoEvent('play');
      // 用户明确点击时再次发起播放，兼容 H5/App 的自动播放限制。
      try { uni.createVideoContext('decorate-overlay-video', this).play(); } catch (e) {}
    },
    retryDecorateVideoPlayer() {
      const player = this.decorateVideoPlayer;
      if (!player.visible || !player.url) return;
      this.decorateVideoPlayer = { ...player,
        loadingState: reduceVideoLoadingState(player.loadingState, 'retry') };
      this.scheduleDecorateVideoLoadingTimer();
      this.$nextTick(() => {
        try { uni.createVideoContext('decorate-overlay-video', this).play(); } catch (e) {}
      });
    },
    clearDecorateVideoLoadingTimer() {
      if (this._decorateVideoLoadingTimer) clearTimeout(this._decorateVideoLoadingTimer);
      this._decorateVideoLoadingTimer = null;
    },
    scheduleDecorateVideoLoadingTimer() {
      this.clearDecorateVideoLoadingTimer();
      const player = this.decorateVideoPlayer;
      const state = player.loadingState;
      if (!player.visible || !state || (state.status !== 'loading' && state.status !== 'buffering')) return;
      const session = player.session;
      const attempt = state.attempt;
      this._decorateVideoLoadingTimer = setTimeout(() => {
        this._decorateVideoLoadingTimer = null;
        const current = this.decorateVideoPlayer;
        if (!current.visible || current.session !== session || current.loadingState.attempt !== attempt) return;
        this.onDecorateVideoEvent('timeout');
      }, Math.max(1, VIDEO_LOADING_TIMEOUT_MS - (Date.now() - state.startedAt)));
    },
    closeDecorateVideoPlayer() {
      this.clearDecorateVideoLoadingTimer();
      this.decorateVideoPlayer = { visible: false, url: '', poster: '', loadingState: null,
        session: Number(this.decorateVideoPlayer.session || 0) };
    },
    closePagePosterOverlay() {
      if (
        this.productListRefForShare &&
        typeof this.productListRefForShare.closePosterPopup === "function"
      ) {
        this.productListRefForShare.closePosterPopup();
      }
      this.pagePosterOverlayOpen = false;
      this.pagePosterData = null;
    },
    onPagePosterSave() {
      if (
        this.productListRefForShare &&
        typeof this.productListRefForShare.handleSavePoster === "function"
      ) {
        this.productListRefForShare.handleSavePoster();
      }
    },

    closePageMomentsGuide() {
      this.pageMomentsGuideOpen = false;
      this.pageMomentsPreviewImages = [];
    },
    closePageMomentsGuideForever() {
      uni.setStorageSync("hide_moments_guide", true);
      this.pageMomentsGuideOpen = false;
      this.pageMomentsPreviewImages = [];
    },

    // 点击关注
    async markAppointment() {
      if (!this.ensureLoginForGuest("follow")) return;
      if (this.userId == this.currentUserId) {
        uni.showToast({
          title: "不能关注自己",
          icon: "none",
        });
        return;
      }

      const data = await this.$post(
        `/user/follow/${this.userId}/yes`,
        {},
        {
          showLoading: false,
        }
      );
      if (data.success) {
        this.setFollowState(true, { id: this.userId });
        uni.showToast({
          title: "关注成功",
        });
      }
    },
    // 取消关注（带确认弹窗）
    confirmUnfollow() {
      if (!this.ensureLoginForGuest("unfollow")) return;
      uni.showModal({
        title: "温馨提示",
        content: "是否取消关注好友相册",
        confirmText: "确定",
        cancelText: "取消",
        success: async (res) => {
          if (res.confirm) {
            const data = await this.$post(
              `/user/follow/${this.userId}/no`,
              {},
              {
                showLoading: false,
              }
            );
            if (data.success) {
              this.setFollowState(false, { id: this.userId });
              uni.showToast({
                title: "取消关注成功",
              });
            }
          }
        },
      });
    },
    // 预约按钮 - 关联上新订阅
    handleFakeAppointment() {
      if (!this.ensureLoginForGuest("subscribe")) return;
      this.subscribeNewProduct();
    },
    // 打开店铺操作菜单
    openShopActionMenu() {
      this.showShopActionMenu = true;
    },
    // 点击店铺操作菜单项
    clickShopActionMenu(index) {
      const options = this.shopActionMenuOptions;
      const item = options[index];
      if (!item) return;
      if (item.text === "分享店铺") {
        this.shareShop();
      } else if (item.text === "取消关注") {
        this.confirmUnfollow();
      }
    },
    /**
     * 联系TA - 跳转到聊天对话界面
     * 生成会话ID并跳转到聊天详情页面
     */
    async makeAppointment() {
      // 判断是否是自己
      if (this.userId == this.currentUserId) {
        uni.showToast({
          title: "不能和自己聊天",
          icon: "none",
        });
        return;
      }

      const shopLink = this.getEffectiveShareShopLink();
      const targetUserId = this.userId || (this.userInfo && this.userInfo.userId);
      let resolvedTargetUserId = targetUserId;
      if (!resolvedTargetUserId && shopLink) {
        try {
          const res = await this.$get("/shop/contact-user-id", { shopLink }, {
            showLoading: false,
            showError: false,
          });
          resolvedTargetUserId = res && res.data;
        } catch (e) {
          console.warn("反查店主ID失败:", e);
        }
      }

      // 验证是否有对方用户ID
      if (!resolvedTargetUserId) {
        // 需求「修复链接店铺 H5 点电话/微信报错」：H5 落地页拿不到店主 ID 时不再抛
        // 「无法获取用户信息」这种像 bug 的报错，改为平台分支的降级提示
        // （小程序端文案与行为保持原样，见 mixins/contactMixin.js#showContactUnavailableTip）。
        this.showContactUnavailableTip();
        return;
      }

      // 获取聊天对象名称
      const chatTitle = this.userInfo.nickname || "店铺";

      openChatWithUser({
        toUserId: resolvedTargetUserId,
        title: chatTitle,
        currentUserId: this.currentUserId,
      });
    },
    // switchTab(tab) {
    // 	this.activeTab = tab.name;
    // 	if (this.activeTab == 'category') {
    // 		// 分类
    // 		this.shopcategory()
    // 	} else {
    // 		this.shopList()
    // 	}
    // },

    async contactShopOwner() {
      const chatTitle = (this.userInfo && this.userInfo.nickname) || "店铺";
      const shopLink = this.getEffectiveShareShopLink();
      let contactUserId = this.userId || (this.userInfo && this.userInfo.userId);
      if (!contactUserId && this.fromShare) {
        if (shopLink) {
          try {
            const res = await this.$get("/shop/contact-user-id", { shopLink }, {
              showLoading: false,
              showError: false,
            });
            contactUserId = res && res.data;
          } catch (e) {
            console.warn("获取店铺联系人失败:", e);
          }
        }
      }
      this.openContactOptions(contactUserId, chatTitle, shopLink);
    },
    switchTab(tab) {
      this.activeTab = tab.name;
      if (this.activeTab == "category") {
        this.shopcategory();
      } else {
        this.shopList();
      }
    },
    showStylePopup() {
      if (this.$refs.stylePopup && this.$refs.stylePopup.open) {
        this.$refs.stylePopup.open();
      }
    },
    openSortPicker() {
      const popup = this.$refs.sortPopup;
      if (popup && popup.open) popup.open();
    },
    closeSortPopup() {
      const popup = this.$refs.sortPopup;
      if (popup && popup.close) popup.close();
    },
    // 店铺页排序只支持这两项，其它值一律视为未配置
    normalizeSortTypeValue(sortType) {
      return sortType === "created" || sortType === "updated" ? sortType : "";
    },
    getShopSortCacheCandidates() {
      const candidates = [];
      const pushCandidate = (value) => {
        if (value && typeof value === "object") candidates.push(value);
      };
      const readCachedObject = (cacheKey) => {
        if (!cacheKey) return null;
        try {
          const cached = uni.getStorageSync(cacheKey);
          if (!cached || typeof cached !== "object") return null;
          return cached.data && typeof cached.data === "object"
            ? cached.data
            : cached;
        } catch (e) {
          return null;
        }
      };

      pushCandidate(this.shopHome);
      pushCandidate(
        readCachedObject(
          this.fromShare && this.getEffectiveShareShopLink()
            ? `shop_home_data_public_${this.getEffectiveShareShopLink()}`
            : `shop_home_data_${this.userId || "mine"}`
        )
      );
      if (
        this.userId &&
        this.currentUserId &&
        String(this.userId) === String(this.currentUserId)
      ) {
        pushCandidate(uni.getStorageSync("userInfo") || null);
      }
      if (this.userId) {
        pushCandidate(readCachedObject(`shop_user_info_${this.userId}`));
      }
      return candidates;
    },
    primeShopSortFromLocalCache() {
      const candidates = this.getShopSortCacheCandidates();
      for (let i = 0; i < candidates.length; i++) {
        const sortType = this.normalizeSortTypeValue(
          candidates[i].productSort || candidates[i].product_sort
        );
        if (!sortType) continue;
        this.currentSortType = sortType;
        this._lastShopSortConfig = sortType;
        return sortType;
      }
      return "";
    },
    // 店主保存的排序随店铺资料下发（公开店铺资料、店铺主页都带 productSort），店主与访客都能读到
    getShopSortFromProfile() {
      const sources = [this.shopHome, this.userInfo];
      for (let i = 0; i < sources.length; i++) {
        const source = sources[i];
        if (!source || typeof source !== "object") continue;
        const value = this.normalizeSortTypeValue(source.productSort || source.product_sort);
        if (value) return value;
      }
      return "";
    },
    /**
     * 应用店铺配置的商品排序（配置优先）。
     *
     * 触发点是 watch.shopHome 和 loadShopHomeAsync 结束，触发很频繁，所以必须"只在配置真的变化时"动手：
     * - 同一份配置只应用一次（_lastShopSortConfig 去重），避免每次店铺资料刷新都重载一次列表；
     * - 用户在本页手动选过排序后不再被店铺资料覆盖（后端配置可能还没落库 / 缓存未过期）；
     * - 首屏请求还没发出时只改口径，不额外重载（首屏自己会用新口径取数）。
     */
    applyShopSortFromProfile() {
      const sortType = this.getShopSortFromProfile();
      if (!sortType || sortType === this._lastShopSortConfig) return;
      this._lastShopSortConfig = sortType;
      if (this._shopSortUserPicked || sortType === this.currentSortType) return;
      this.currentSortType = sortType;
      if (this.productListRequestedOnce) {
        this.reloadProductListForFilter();
      }
    },
    // 店主选择排序 → 保存到店铺资料（参考展示方式的 saveShopThemeToServer），保存失败不回滚当前选择
    async saveShopSortToServer(sortType) {
      const value = this.normalizeSortTypeValue(sortType);
      if (!value) return;
      try {
        const res = await this.$post("/shop/update", { productSort: value }, { showLoading: false });
        if (!res || res.success === false) {
          uni.showToast({
            title: (res && res.message) || "排序已切换，云端保存失败",
            icon: "none",
          });
          return;
        }
        // 店铺主页缓存按店铺维度存，保存后清掉自己的，避免下次进店读到旧排序
        try {
          uni.removeStorageSync(`shop_home_data_${this.userId || "mine"}`);
        } catch (e) { /* ignore */ }
      } catch (error) {
        console.error("[保存店铺排序] 失败:", error);
        uni.showToast({
          title: "排序已切换，云端保存失败",
          icon: "none",
        });
      }
    },
    // 复用既有 reloadProductListForFilter（重置分页 + 清列表 + 按 currentSortType 重新请求），
    // 排序维度已包含在列表缓存 key 中，切换后会按新口径分桶，不会命中旧缓存。
    // 店主选择即保存到店铺资料，之后不管自己还是他人访问这家店铺，都按这份排序。
    // 打开自定义排序拖动面板（排序弹窗「按更新时间排序」行入口）
    openCustomSortPanel() {
      this.closeSortPopup();
      this.$nextTick(() => {
        const panel = this.$refs.customSortPanel;
        if (panel && typeof panel.open === "function") {
          panel.open();
        } else {
          uni.showToast({ title: '排序面板暂不可用，请稍后重试', icon: 'none' });
        }
      });
    },
    // 拖动面板保存成功：按新顺序同步店铺列表（复用现有重载，含分页重置与缓存 key）
    handleCustomSortSorted() {
      this.reloadProductListForFilter();
    },
    selectSortType(sortType) {
      this.closeSortPopup();
      const next = this.normalizeSortTypeValue(sortType);
      if (!next) return;
      // 用户手动选过：之后不再被店铺资料里的旧配置拉回去
      this._shopSortUserPicked = true;
      this._lastShopSortConfig = next;
      // 点的是当前已选中项：不能完全忽略。进店默认就是 updated，用户首次点「按更新时间排序」
      // 大多落在这一分支，静默 return 在测试侧表现为「点了没反应」。且用过「刷新至指定位置」/
      // 自定义拖动后列表顺序已偏离严格排序口径，重选同一项本应恢复严格排序。
      // 不能走 reloadProductListForFilter（先清空列表，视觉上是"闪一下没内容"）：
      // 保留旧列表、只重置分页重取第一页，响应回来整体替换（shopList 非翻页分支即整体替换），无闪屏。
      if (next === this.currentSortType) {
        if (!this.dynamicList.length) return;
        uni.showToast({ title: next === "updated" ? "已按更新时间排序" : "已按发布时间排序", icon: "none" });
        this.pageNo = 1;
        this.hasMore = true;
        Promise.resolve(this.restartProductListRequest()).catch(() => {});
        return;
      }
      this.currentSortType = next;
      if (this.isOwner) {
        this.saveShopSortToServer(next);
      }
      this.reloadProductListForFilter();
    },
    onCategoryPopupChange(e) {
      this.categorySheetOpen = !!(e && e.show);
      if (this.categorySheetOpen) this.restoreCategorySheetStyle();
    },
    onStylePopupChange(e) {
      this.stylePopupOpen = !!(e && e.show);
    },
    async handleMallCategoryClick() {
      await this.openCategorySheet();
    },
    getCategoryRequestInfo() {
      const shopLink = this.getEffectiveShareShopLink();
      // 请求后端按字段白名单精简返回（配合接口契约文档）；后端未实现时忽略参数返回全量，
      // 前端 compactShopCategoryTree 裁剪兜底，兼容无副作用。
      const fieldsParam = SHOP_CATEGORY_VIEW_FIELDS.join(",");
      if (this.shouldUsePublicShopApi()) {
        return {
          cacheKey: `public:${shopLink || ""}`,
          url: shopLink
            ? `/public/shop/${encodeURIComponent(shopLink)}/categories?fields=${fieldsParam}`
            : "",
          persistKey: buildCategoryPersistKey("public", shopLink || ""),
        };
      }
      return {
        cacheKey: `user:${this.userId || ""}`,
        url: this.userId
          ? `/product/category/${this.userId}/tree?fields=${fieldsParam}`
          : "",
        persistKey: buildCategoryPersistKey("user", this.userId || ""),
      };
    },
    hasCategoryCache(cacheKey) {
      return (
        !!cacheKey &&
        this.categoryListCacheKey === cacheKey &&
        this.categoryListLoadedAt > 0
      );
    },
    isCategoryCacheExpired(cacheKey) {
      return (
        !this.hasCategoryCache(cacheKey) ||
        Date.now() - this.categoryListLoadedAt > SHOP_CATEGORY_CACHE_TTL
      );
    },
    applyCategoryTreeData(list, cacheKey, persistKey) {
      const normalized = compactShopCategoryTree(list);
      this.categoryList = normalized;
      this.categoryListCacheKey = cacheKey || "";
      this.categoryListLoadedAt = Date.now();
      // 写穿持久化：接口返回即落盘，下次进店可零延迟渲染
      if (persistKey) {
        writeCategoryPersistCache(persistKey, normalized, cacheKey || "");
      }
      return normalized;
    },
    async openCategorySheet() {
      const { cacheKey } = this.getCategoryRequestInfo();
      const hasCache = this.hasCategoryCache(cacheKey);
      if (this.$refs.categoryPopup && this.$refs.categoryPopup.open) {
        this.$refs.categoryPopup.open();
        this.categorySheetOpen = true;
        this.restoreCategorySheetStyle();
      }
      if (!hasCache) {
        this.categorySheetLoading = true;
        this.shopcategory()
          .catch((error) => {
            console.warn("加载分类失败:", error);
          })
          .finally(() => {
            this.categorySheetLoading = false;
          });
        return;
      }
      this.categorySheetLoading = false;
      if (this.isCategoryCacheExpired(cacheKey)) {
        this.shopcategory({ force: true }).catch((error) => {
          console.warn("刷新分类失败:", error);
        });
      }
    },
    closeCategorySheet() {
      if (this.$refs.categoryPopup && this.$refs.categoryPopup.close) {
        this.$refs.categoryPopup.close();
        this.categorySheetOpen = false;
      }
    },
    getCategorySheetStylePreference() {
      try {
        return uni.getStorageSync(SHOP_CATEGORY_SHEET_STYLE_KEY) === "style2"
          ? "style2"
          : "style1";
      } catch (e) {
        return "style1";
      }
    },
    getCategorySheetStylePreferenceUserId() {
      if (!uni.getStorageSync("token")) return "";
      const userId = this.currentUserId || getCurrentUserId();
      return userId == null || userId === "" ? "" : String(userId);
    },
    normalizeCategorySheetStyle(style) {
      return style === "style2" ? "style2" : "style1";
    },
    applyCategorySheetStyle(style, shouldMeasure = true) {
      const isStyle2 = this.normalizeCategorySheetStyle(style) === "style2";
      this.categorySheetExpanded = isStyle2;
      // 两种风格统一大尺寸：切换只记录风格偏好，不再重置/改变弹窗高度
      if (shouldMeasure && this.categorySheetOpen) {
        this.$nextTick(() => this.measureCategorySheetExpandedHeight());
      }
    },
    saveCategorySheetStylePreference(style, shouldSync = true) {
      const normalizedStyle = this.normalizeCategorySheetStyle(style);
      try {
        uni.setStorageSync(SHOP_CATEGORY_SHEET_STYLE_KEY, normalizedStyle);
      } catch (e) {
        console.warn("保存分类弹窗风格失败:", e);
      }
      if (shouldSync) this.syncCategorySheetStylePreference(normalizedStyle);
    },
    async loadCategorySheetStylePreference() {
      const userId = this.getCategorySheetStylePreferenceUserId();
      if (!userId || this.categorySheetStyleLoadedForUserId === userId) return;

      const requestVersion = ++this.categorySheetStyleRequestVersion;
      try {
        const res = await this.$get("/user/category-sheet-style", {}, {
          showLoading: false,
        });
        if (requestVersion !== this.categorySheetStyleRequestVersion) return;
        if (!res || res.success === false || res.code >= 400) {
          throw new Error((res && res.message) || "读取分类弹窗风格失败");
        }
        const style = this.normalizeCategorySheetStyle(res.data);
        this.categorySheetStyleLoadedForUserId = userId;
        this.saveCategorySheetStylePreference(style, false);
        this.applyCategorySheetStyle(style);
      } catch (error) {
        // 网络不可用时保留本地缓存，下一次打开弹窗仍会继续尝试读取服务端偏好。
        console.warn("读取分类弹窗风格失败:", error);
      }
    },
    async syncCategorySheetStylePreference(style) {
      const userId = this.getCategorySheetStylePreferenceUserId();
      if (!userId) return;

      const requestVersion = ++this.categorySheetStyleRequestVersion;
      try {
        const res = await this.$post("/user/category-sheet-style", {
          style: this.normalizeCategorySheetStyle(style),
        });
        if (!res || res.success === false || res.code >= 400) {
          throw new Error((res && res.message) || "保存分类弹窗风格失败");
        }
        if (requestVersion === this.categorySheetStyleRequestVersion) {
          this.categorySheetStyleLoadedForUserId = userId;
        }
      } catch (error) {
        // 只提示云端同步失败，当前已选风格仍由本地缓存保持，避免用户操作被回滚。
        if (requestVersion === this.categorySheetStyleRequestVersion) {
          console.warn("保存分类弹窗风格失败:", error);
          uni.showToast({ title: "风格已切换，云端保存失败", icon: "none" });
        }
      }
    },
    restoreCategorySheetStyle() {
      this.applyCategorySheetStyle(this.getCategorySheetStylePreference());
      this.loadCategorySheetStylePreference();
    },
    toggleCategorySheetStyle() {
      // 两种风格统一大尺寸：切换仅保存偏好（内部布局区分），弹窗高度保持不变。
      // 注意：这里绝不能再触发 measureCategorySheetExpandedHeight——切换时高度已确立，
      // 重测会在 0ms/+260ms 两次改写高度，表现为弹窗"缩小又复原"的跳动
      const nextStyle = this.categorySheetExpanded ? "style1" : "style2";
      this.saveCategorySheetStylePreference(nextStyle);
      this.applyCategorySheetStyle(nextStyle, false);
    },
    measureCategorySheetExpandedHeight() {
      const systemInfo = uni.getSystemInfoSync();
      const windowHeight = Number(systemInfo && systemInfo.windowHeight) || 0;
      const windowWidth = Number(systemInfo && systemInfo.windowWidth) || 375;
      if (!windowHeight) {
        this.categorySheetExpandedHeight = 0;
        return Promise.resolve();
      }

      return new Promise((resolve) => {
        let applied = false;
        const applyHeight = (headerRect, contentRect) => {
          if (applied) return;
          applied = true;
          const headerBottom = Number(headerRect && headerRect.bottom);
          const contentTop = Number(contentRect && contentRect.top);
          // shop-content 向上叠加了 50rpx。风格2顶边与 shop-content 顶部对齐，
          // 只覆盖内容区及其下方元素，保留上方背景图完整可见。
          const contentOverlap = Math.round((50 / 750) * windowWidth);
          const fallbackTop = Math.round(windowHeight * 0.24);
          const sheetTop =
            contentTop > 0 && contentTop < windowHeight
              ? contentTop
              : headerBottom > 0 && headerBottom < windowHeight
                ? Math.max(0, headerBottom - contentOverlap)
                : fallbackTop;
          const targetHeight = Math.max(160, Math.round(windowHeight - sheetTop));
          this.categorySheetExpandedHeight = targetHeight;

          // uni-popup 在小程序端的底部定位可能叠加安全区或动画偏移，
          // 以实际渲染后的弹窗顶边做一次校准，确保正好盖住 shop-content。
          this.$nextTick(() => {
            setTimeout(() => {
              try {
                const popupQuery = uni.createSelectorQuery().in(this);
                popupQuery.select(".category-sheet").boundingClientRect();
                popupQuery.exec((popupResult) => {
                  const actualTop = Number(popupResult && popupResult[0] && popupResult[0].top);
                  // 仅在弹窗实际明显偏低（>12px，如安全区叠加）时补足高度；
                  // 1px 级的动画残余偏移不校准，避免打开后高度二次跳变
                  if (actualTop > sheetTop + 12) {
                    this.categorySheetExpandedHeight = Math.max(
                      160,
                      targetHeight + Math.round(actualTop - sheetTop)
                    );
                  }
                  resolve();
                });
              } catch (e) {
                resolve();
              }
            }, 260);
          });
        };

        try {
          const query = uni.createSelectorQuery().in(this);
          query.select(".shop-header").boundingClientRect();
          query.select(".shop-content").boundingClientRect();
          query.exec((result) =>
            applyHeight(result && result[0], result && result[1])
          );
          // 部分基础库在弹窗动画期间不会回传节点信息，确保不会停留在默认高度。
          setTimeout(() => applyHeight(null, null), 100);
        } catch (e) {
          applyHeight(null, null);
        }
      });
    },
    goToCategoryManage() {
      this.closeCategorySheet();
      this.toCategoryPage();
    },
    handleMallChatClick() {
      this.contactShopOwner();
    },
    handleMallBatchForwardClick() {
      this.handleBatch();
    },
    handleMallCartClick() {
      this.viewCart();
    },
    closeStylePopup() {
      if (this.$refs.stylePopup && this.$refs.stylePopup.close) {
        this.$refs.stylePopup.close();
      }
    },
    selectStyle(style) {
      this.closeStylePopup();
      if (!style || style === this.effectiveCurrentStyle) return;
      // - 弹层关闭动画（约 300ms）内立刻做商品列表大重渲染，会打断 uni-popup 的
      //   transform 过渡并触发页面重排，表现为弹窗"缩小又复原"的跳动；
      //   等动画落定后再应用风格（连续点选时只保留最后一次）
      if (this._styleApplyTimer) clearShopPageTask(this, this._styleApplyTimer);
      this._styleApplyTimer = scheduleShopPageTask(this, () => {
        this._styleApplyTimer = null;
        if (!style || style === this.effectiveCurrentStyle) return;
        if (this.isOwner) {
          this.applyLocalShopStyle(style);
          this.saveShopThemeToServer(style);
          if (style !== "stall") {
            this.savePreviewStyleToServer(style);
          }
        } else {
          this.setGuestTempStyle(style);
        }
      }, 320);
    },
    mapStyleToThemeValue(style) {
      if (style === "shoujihao") return "taobao";
      if (style === "waterfall") return "default";
      if (style === "moments") return "moments";
      if (style === "list" || style === "style4") return "list";
      if (style === "stall") return "stall";
      return style;
    },
    applyLocalShopStyle(style) {
      const next = this.normalizePreviewStyle(style) || style;
      this.currentStyle = next;
      const ownerStyleStorageKey = `shop_current_style_${this.currentUserId || this.userId || "mine"}`;
      try {
        uni.setStorageSync(ownerStyleStorageKey, next);
        uni.removeStorageSync("shop_current_style");
      } catch (e) { /* ignore */ }
      try {
        if (next === "shoujihao") {
          uni.setStorageSync("shop_home_template", "taobao");
        } else {
          uni.removeStorageSync("shop_home_template");
        }
      } catch (e) { /* ignore */ }
      this.patchShopHomeThemeBase(next);
    },
    patchShopHomeThemeBase(style) {
      const themeValue = this.mapStyleToThemeValue(style);
      const raw =
        this.shopHome && this.shopHome.theme
          ? String(this.shopHome.theme)
          : this.userInfo && this.userInfo.theme
            ? String(this.userInfo.theme)
            : "";
      let nextTheme = themeValue;
      if (raw.includes("|")) {
        const parts = raw.split("|");
        parts[0] = themeValue;
        nextTheme = parts.join("|");
      }
      if (this.shopHome && typeof this.shopHome === "object") {
        this.$set(this.shopHome, "theme", nextTheme);
      } else {
        this.shopHome = { theme: nextTheme };
      }
      if (this.userInfo && typeof this.userInfo === "object") {
        this.$set(this.userInfo, "theme", nextTheme);
      }
    },
    // 校验店铺展示方式是否为合法值
    normalizePreviewStyle(style) {
      const validStyles = ["waterfall", "shoujihao", "moments", "list", "style4", "stall", "three-grid-a", "three-grid-b", "two-grid", "two-fold"];
      return validStyles.indexOf(style) >= 0 ? style : "";
    },
    // 进入页面时从服务端获取最新店铺商品展示方式（仅店主）。
    async loadPreviewStyleFromServer() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      if (!this.isOwner) return;
      const requestVersion = ++this.previewStyleRequestVersion;
      try {
        const res = await shopPageGet(this, "/user/preview-style", {}, {
          showLoading: false,
        });
        if (!isShopTaskActive(this, taskGeneration)) return;
        if (requestVersion !== this.previewStyleRequestVersion) return;
        if (!res || res.success === false || res.code >= 400) {
          throw new Error((res && res.message) || "读取展示方式偏好失败");
        }
        const rawStyle =
          res.data && typeof res.data === "object" && res.data.style !== undefined
            ? res.data.style
            : res.data;
        const style = this.normalizePreviewStyle(rawStyle);
        if (!style) return;
        if (requestVersion !== this.previewStyleRequestVersion) return;
        this.currentStyle = style;
        // 同步本地店主缓存，与 saveShopThemeToServer 的存储格式保持一致
        const ownerStyleStorageKey = `shop_current_style_${this.currentUserId || this.userId || "mine"}`;
        try {
          uni.setStorageSync(ownerStyleStorageKey, style);
        } catch (e) { /* ignore */ }
        // 强制重新渲染，确保风格立即生效
        this.mallLayoutRenderKey = Date.now();
      } catch (error) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        // 网络不可用时保留本地缓存，下次进入页面仍会继续尝试读取服务端偏好。
        if (requestVersion === this.previewStyleRequestVersion) {
          console.warn("读取展示方式偏好失败:", error);
        }
      }
    },
    // 切换展示方式时保存到服务端（店主）
    async savePreviewStyleToServer(style) {
      const requestVersion = ++this.previewStyleRequestVersion;
      try {
        const res = await this.$post("/user/preview-style", {
          style: this.normalizePreviewStyle(style),
        }, { showLoading: false });
        if (!res || res.success === false || res.code >= 400) {
          throw new Error((res && res.message) || "保存展示方式偏好失败");
        }
      } catch (error) {
        // 只提示云端同步失败，当前已选风格仍由本地缓存保持，避免用户操作被回滚。
        if (requestVersion === this.previewStyleRequestVersion) {
          console.warn("保存展示方式偏好失败:", error);
        }
      }
    },
    // 设置访客临时风格
    setGuestTempStyle(style) {
      try {
        this.guestTempStyle = style;
      } catch (e) {
        console.error('[访客临时风格] 设置失败:', e);
      }
    },
    // 获取访客临时风格
    getGuestTempStyle() {
      return this.guestTempStyle;
    },
    // 清除访客临时风格
    clearGuestTempStyle() {
      this.guestTempStyle = null;
      // 强制重新渲染 Product 组件，确保风格切换生效
      this.mallLayoutRenderKey = Date.now();
    },
    // 保存店铺主题到服务器（店主使用）
    async saveShopThemeToServer(style) {
      try {
        const themeValue = this.mapStyleToThemeValue(style);
        const patched =
          this.shopHome && this.shopHome.theme
            ? String(this.shopHome.theme)
            : themeValue;
        const res = await this.$post('/shop/update', { theme: patched || themeValue }, { showLoading: false });
        if (!res || res.success === false || (res.code && res.code !== 200)) {
          uni.showToast({
            title: (res && res.message) || '风格已切换，云端保存失败',
            icon: 'none'
          });
          return;
        }
        try {
          uni.removeStorageSync(`shop_home_data_${this.userId || "mine"}`);
        } catch (e) { /* ignore */ }
      } catch (error) {
        console.error('[保存店铺主题] 失败:', error);
        uni.showToast({
          title: '风格已切换，云端保存失败',
          icon: 'none'
        });
      }
    },
    viewGoodsDetail(id) {
      uni.navigateTo({
        url: `/pages/goods/detail?id=${id}`,
      });
    },
    shareGoods(item) {
      uni.share({
        provider: "weixin",
        type: 0,
        title: item.title,
        imageUrl: item.image,
        href: `https://shop.example.com/goods?id=${item.id}`,
        success: () => {
          uni.showToast({
            title: "分享成功",
            icon: "none",
          });
        },
      });
    },
    addToCart(item) {
      uni.showLoading({
        title: "添加中...",
      });
      setTimeout(() => {
        this.cartCount++;
        uni.hideLoading();
        uni.showToast({
          title: "已加入购物车",
          icon: "success",
        });
      }, 500);
    },
    goMerchantBill() {
      uni.navigateTo({
        url: '/subpages/order/merchantBill',
        fail: () => uni.showToast({ title: '打开开单页失败', icon: 'none' })
      });
    },
    publishGoods() {
      if (!this.ensureLoginForGuest("publish")) return;
      uni.navigateTo({
        url: "/subpages/shop/addProduct/addProduct?from=shopHome",
      });
    },
    /**
     * 跳转到购物车
     */
    viewCart() {
      if (!this.ensureLoginForGuest("cart")) return;
      uni.navigateTo({
        url: "/pages/ShoppingCart/ShoppingCartFull",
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
     * 短信 - 跳转到聊天对话界面
     * 生成会话ID并跳转到聊天详情页面
     */
    messageUrl() {
      this.makeAppointment();
    },

    clearNavbarScrollTimer() {
      if (this._navbarScrollTimer) {
        clearTimeout(this._navbarScrollTimer);
        this._navbarScrollTimer = null;
      }
    },
    // #ifdef APP-PLUS
    /** 仅扩展底部导航栏布局；保留状态栏标志，并在离开时恢复进入前的系统栏状态。 */
    enterAndroidTransparentNavigationBar() {
      if (this._shopPageDisposed || this._shopPageVisible === false || this._androidNavSnapshot || this._androidNavPlusReady) return;
      const run = () => {
        this._androidNavPlusReady = null;
        if (this._shopPageDisposed || this._shopPageVisible === false || this._androidNavSnapshot) return;
        if (typeof plus === 'undefined' || !plus.android || typeof plus.android.runtimeMainActivity !== 'function') return;
        let snapshot;
        try {
          const nativeWin = plus.android.invoke(plus.android.runtimeMainActivity(), "getWindow");
          const decor = plus.android.invoke(nativeWin, "getDecorView");
          const visibility = plus.android.invoke(decor, "getSystemUiVisibility");
          const navigationColor = plus.android.invoke(nativeWin, "getNavigationBarColor");
          const attributes = plus.android.invoke(nativeWin, "getAttributes");
          const flags = plus.android.getAttribute(attributes, "flags");
          // 无法读取原状态时不修改全局窗口，避免写入后无法还原。
          if (![visibility, navigationColor, flags].every(value => typeof value === 'number' && Number.isFinite(value))) return;
          snapshot = { nativeWin, decor, visibility, navigationColor, flags };
          try {
            const contrast = plus.android.invoke(nativeWin, "isNavigationBarContrastEnforced");
            if (typeof contrast === 'boolean') snapshot.contrast = contrast;
          } catch (e) { /* Android 10 以下没有此 API。 */ }
          this._androidNavSnapshot = snapshot;
          // 按位追加底部布局标志，不能覆盖状态栏的 LAYOUT_FULLSCREEN / LIGHT_STATUS_BAR 等标志。
          plus.android.invoke(nativeWin, "addFlags", -2147483648); // FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS
          plus.android.invoke(decor, "setSystemUiVisibility", visibility | 0x200);
          plus.android.invoke(nativeWin, "setNavigationBarColor", 0);
          if (typeof snapshot.contrast === 'boolean') {
            try { plus.android.invoke(nativeWin, "setNavigationBarContrastEnforced", false); }
            catch (e) { /* 可选 API 失败不影响布局。 */ }
          }
          this._androidNavResizeTimer = setTimeout(() => {
            this._androidNavResizeTimer = null;
            if (!this._shopPageDisposed && this._shopPageVisible !== false && this._androidNavSnapshot === snapshot) this.onViewportChange();
          }, 300);
        } catch (e) {
          // 部分设置成功后再失败，也必须用快照回滚。
          if (snapshot) this.exitAndroidTransparentNavigationBar();
          console.warn("[店铺页] 导航栏透明设置失败:", e);
        }
      };
      if (typeof plus !== 'undefined') {
        run();
      } else if (typeof document !== 'undefined' && typeof document.addEventListener === 'function') {
        this._androidNavPlusReady = run;
        document.addEventListener("plusready", run, { once: true });
      }
    },
    /** onHide/onUnload/beforeDestroy 可能连续触发，快照只消费一次。 */
    exitAndroidTransparentNavigationBar() {
      if (this._androidNavPlusReady) {
        if (typeof document !== 'undefined' && typeof document.removeEventListener === 'function') {
          document.removeEventListener("plusready", this._androidNavPlusReady);
        }
        this._androidNavPlusReady = null;
      }
      if (this._androidNavResizeTimer) clearTimeout(this._androidNavResizeTimer);
      this._androidNavResizeTimer = null;
      if (this._viewportResizeTimer) clearTimeout(this._viewportResizeTimer);
      this._viewportResizeTimer = null;
      const snapshot = this._androidNavSnapshot;
      if (!snapshot) return;
      this._androidNavSnapshot = null;
      const restore = (target, method, ...args) => {
        try { plus.android.invoke(target, method, ...args); }
        catch (e) { console.warn("[店铺页] 恢复导航栏失败:", method, e); }
      };
      restore(snapshot.decor, "setSystemUiVisibility", snapshot.visibility);
      restore(snapshot.nativeWin, "setNavigationBarColor", snapshot.navigationColor);
      // 只恢复本页可能添加的 Window flag，不覆盖其它窗口标志。
      if ((snapshot.flags & -2147483648) === 0) restore(snapshot.nativeWin, "clearFlags", -2147483648);
      if (typeof snapshot.contrast === 'boolean') restore(snapshot.nativeWin, "setNavigationBarContrastEnforced", snapshot.contrast);
    },
    /**
     * 导航栏透明前后 webview 高度会变（扩到屏幕底部），而 onLoad 时缓存的 windowHeight 是旧值：
     * 防抖重取视口高同步 scroll-view，并用真实容器高回填全屏招牌高度，
     * 避免布局跳变/底部残留空隙。
     */
    onViewportChange() {
      if (this._shopPageDisposed || this._shopPageVisible === false) return;
      if (this._viewportResizeTimer) clearTimeout(this._viewportResizeTimer);
      this._viewportResizeTimer = setTimeout(() => {
        this._viewportResizeTimer = null;
        if (this._shopPageDisposed || this._shopPageVisible === false) return;
        try {
          const h = uni.getSystemInfoSync().windowHeight || 0;
          if (h > 0 && h !== this.scrollHeight) {
            this.scrollHeight = h;
            this.measureFullscreenHeaderHeight();
          }
        } catch (e) {
          /* 视口同步异常不影响主流程，保持原高度 */
        }
      }, 150);
    },
    // #endif
    updateNavbarByScroll(scrollTop) {
      // 极简风格顶部为白色背景：导航栏固定「白底 + 深色图标」终态，无滚动渐变过程
      if (this.isMinimalNavbarStyle) {
        if (this._lastNavbarProgressStep !== 1) {
          this._lastNavbarProgressStep = 1;
          this.navbarOp = "rgba(255, 255, 255, 1)";
          this.backOp = "rgb(33, 33, 33)";
          this.searchKBg = "rgba(244, 244, 244, 1)";
          this.searchIconColor = "rgb(158, 158, 158)";
          this.isScrollOk = true;
        }
        return;
      }
      const top = Math.max(0, Number(scrollTop) || 0);
      const progress = Math.min(top / 100, 1);
      // 以 5% 为一个更新档位；离开顶部后导航状态固定，不再随每一帧滚动触发 setData。
      const progressStep = Math.round(progress * 20) / 20;
      const showBackTopIcon = top > 100;
      if (this.showBackTopIcon !== showBackTopIcon) {
        this.showBackTopIcon = showBackTopIcon;
      }
      if (this._lastNavbarProgressStep === progressStep) return;
      this._lastNavbarProgressStep = progressStep;
      const progressText = progressStep.toFixed(2);
      const iconColor = Math.round(255 - (255 - 33) * progressStep);
      const searchIconColor = Math.round(255 - (255 - 158) * progressStep);

      this.navbarOp = `rgba(255, 255, 255, ${progressText})`;
      this.backOp = `rgb(${iconColor}, ${iconColor}, ${iconColor})`;
      this.searchKBg = `rgba(244, 244, 244, ${progressText})`;
      this.searchIconColor = `rgb(${searchIconColor}, ${searchIconColor}, ${searchIconColor})`;
      this.isScrollOk = progressStep >= 0.95;
    },
    onScroll(event) {
      const detail = event && event.detail ? event.detail : event || {};
      this._pendingNavbarScrollTop = Math.max(0, Number(detail.scrollTop) || 0);

      if (this._navbarScrollTimer) return;
      this._navbarScrollTimer = setTimeout(() => {
        this._navbarScrollTimer = null;
        this.updateNavbarByScroll(this._pendingNavbarScrollTop);
      }, 32);
    },
    onRefresherRestore() {
      this.isRefreshing = false;
    },
    async onRefresherRefresh() {
      await this.refreshProductList({
        showToast: false,
      });
    },
    handleBackTop() {
      this.scrollTargetTop = Number(this._pendingNavbarScrollTop) || this.oldScrollTop;
      this.$nextTick(() => {
        this.scrollTargetTop = 0;
      });
    },
    handleBatch() {
      if (!this.ensureLoginForGuest("batch_manage")) return;
      uni.navigateTo({
        url: `/subpages/shop/batchProduct/batchProduct?userId=${this.userId}`,
      });
    },
    // 批量管理统一入口：按角色弹出操作选项
    handleBatchManage() {
      if (!this.ensureLoginForGuest("batch_manage")) return;
      this.batchManageActionOptions = this.isOwner
        ? this.ownerBatchManageOptions
        : this.visibleBatchDownloadOptions;
      this.showbatchManageAction = true;
    },
    clickBatchManageAction(index) {
      const selected = this.batchManageActionOptions[index];
      if (!selected || (selected.featureKey && !this.allowFeatureEntry(selected.featureKey))) return;
      if (!this.ensureLoginForGuest("batch_manage")) return;
      this.batchManageActionOptions[index].onClick(
        this.userId,
        encodeURIComponent(this.userInfo.nickname || "")
      );
    },
		gotoBatchShare() {
		  if (!this.ensureLoginForGuest("batch_share")) return;
		  uni.navigateTo({
		    url: `/subpages/shop/batchShare/batchShare?userId=${this.userId}`,
		  });
		},
    gotoBatchTransfer() {
      if (!this.ensureLoginForGuest("batch_transfer")) return;
      uni.navigateTo({
        url: `/subpages/shop/batchTransfer/batchTransfer?userId=${this.userId}`,
      });
    },
    gotoAutoTransfer() {
      if (!this.allowFeatureEntry('autoTransfer')) return;
      const url = `/subpages/shop/autoTransfer/autoTransfer?sourceShopId=${this.userId}&sourceShopName=${encodeURIComponent(this.userInfo.nickname || "")}`;
      // 需求 8：“自动转存”是独立按钮，不再复用批量转存的 action；
      // 模式2 沿用带来源店铺参数的路径，进入目标小程序后可直接继续操作。
      if (!this.ensureLoginForGuest("auto_transfer", { pathOverride: url })) return;
      uni.navigateTo({ url });
    },
    handleBatchDownload() {
      if (!this.ensureLoginForGuest("batch_transfer")) return;
      this.showbatchDownloadAction = true;
    },
    clickActionSheet(index) {
      // 需求 8：批量下载面板里同时有“批量转存”和“自动转存”，按当前点击项走各自的按钮口径，
      // 不能整张面板都按 batch_transfer 处理，否则自动转存的店铺配置永远不会生效。
      const selected = this.visibleBatchDownloadOptions[index];
      if (!selected || (selected.featureKey && !this.allowFeatureEntry(selected.featureKey))) return;
      const action = selected && selected.text === "自动转存" ? "auto_transfer" : "batch_transfer";
      // 自动转存的目标页需要来源店铺参数；模式2 用动态路径覆盖静态默认值。
      const pathOverride = action === "auto_transfer"
        ? `/subpages/shop/autoTransfer/autoTransfer?sourceShopId=${this.userId}&sourceShopName=${encodeURIComponent(this.userInfo.nickname || "")}`
        : "";
      if (!this.ensureLoginForGuest(action, { pathOverride })) return;
      selected.onClick(
        this.userId,
        encodeURIComponent(this.userInfo.nickname || "")
      );
    },
    toCategoryPage() {
      if (!this.ensureLoginForGuest("category_manage")) return;
      uni.navigateTo({
        // url: "/subpages/shop/category/index",
        url: `/subpages/shop/category/index?userId=${this.userId}`,
      });
    },
    // handleSearch() {
    // 	this.$refs.searchProductDialog.open(this.searchForm).then((res) => {
    // 		Object.assign(this.searchForm, res);
    // 		console.log('搜索条件', this.searchForm, res)
    // 	});
    // },
    // 获取用户信息
    async info(force) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      try {
        if (this.anonymousShareShopMode) {
          this.userInfo = {};
          return;
        }
        if (this.fromShare) {
          if (this.shopHome) {
            this.applyPublicShopOwnerInfo();
          }
          return;
        }
        const cacheKey = `shop_user_info_${this.userId}`;
        const CACHE_TTL = 5 * 60 * 1000;
        const now = Date.now();
        let cachedEntry = null;
        try {
          cachedEntry = uni.getStorageSync(cacheKey) || null;
        } catch (e) { }
        // 兼容旧缓存（直接存 userInfo 对象，没有 ts 包裹）
        if (cachedEntry && typeof cachedEntry === "object" && !("data" in cachedEntry && "ts" in cachedEntry)) {
          cachedEntry = { data: cachedEntry, ts: 0 };
        }

        // 缓存可先用于店主基础资料；首次进入时签名仍需本次接口确认。
        if (!force && cachedEntry && cachedEntry.data && (now - (cachedEntry.ts || 0) < CACHE_TTL)) {
          this.userInfo = cachedEntry.data;
          this.syncShareShopLinkFromShopHome();
          if (this.isVisitingOtherShop && !this.guestShopMode) {
            await this.checkAlbumAccess();
            if (!isShopTaskActive(this, taskGeneration)) return;
          }
          if (this.signatureUserSourceResolved) return;
        }

        // 过期但有旧缓存：先渲染再静默拉新
        if (cachedEntry && cachedEntry.data) {
          this.userInfo = cachedEntry.data;
        } else {
          this.userInfo.userAvatar = "";
        }

        const data = await shopPageGet(this,
          `/user/profile/${this.userId}`,
          {},
          {
            showLoading: false,
            showError: false,
          }
        );
        if (!isShopTaskActive(this, taskGeneration)) return;

        if (data && data.data) {
          const resolvedAvatar = this.resolveAvatarUrl(data.data);
          // 先设置基本用户信息
          this.userInfo = {
            ...data.data,
            userAvatar: resolvedAvatar || "",
          };

          // 写入带时间戳的缓存
          try {
            uni.setStorageSync(cacheKey, { data: this.userInfo, ts: Date.now() });
          } catch (e) { }
          this.syncShareShopLinkFromShopHome();

          // 检查相册可见性（密码访问）
          if (this.isVisitingOtherShop && !this.guestShopMode) {
            await this.checkAlbumAccess();
            if (!isShopTaskActive(this, taskGeneration)) return;
          }
        }
      } catch (err) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        this.shopHome = null;
        this.userInfo.userAvatar = this.userInfo.userAvatar || "";
      } finally {
        if (!isShopTaskActive(this, taskGeneration)) return;
        this.signatureUserSourceResolved = true;
      }
    },

    // 检查相册访问权限
    async checkAlbumAccess() {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      try {
        const res = await shopPageGet(this,
          `/user/album/checkAccess/${this.userId}`,
          {},
          { showLoading: false }
        );
        if (!isShopTaskActive(this, taskGeneration)) return;
        if (res && res.data && res.data.needPassword) {
          this.albumLocked = true;
          this.showAlbumPasswordModal = true;
        } else {
          this.albumLocked = false;
        }
      } catch (e) {
          if (!isShopTaskActive(this, taskGeneration)) return;
        console.error("检查相册权限失败:", e);
        this.albumLocked = false;
      }
    },

    // 验证相册密码
    async verifyAlbumPassword() {
      if (!this.albumInputPassword || this.albumInputPassword.length < 4) {
        this.$u.toast("请输入4-6位数字密码");
        return;
      }
      try {
        const res = await this.$post("/user/album/verifyPassword", {
          targetUserId: this.userId,
          password: this.albumInputPassword,
        });
        if (res && res.code === 200) {
          this.albumLocked = false;
          this.showAlbumPasswordModal = false;
          this.albumInputPassword = "";
          this.$u.toast("验证成功");
          // 解锁后加载商品
          await this.reloadData();
        } else {
          this.$u.toast(res.message || "密码错误");
        }
      } catch (e) {
        this.$u.toast("验证失败，请重试");
      }
    },

    // 密码弹窗取消 - 返回上一页
    goBackFromLocked() {
      this.showAlbumPasswordModal = false;
      uni.navigateBack();
    },

    // 分类
    async shopcategory(options = {}) {
      const taskGeneration = this._shopTaskGeneration || 0;
      if (!isShopTaskActive(this, taskGeneration)) return;
      const { force = false } = options || {};
      const { url, cacheKey, persistKey } = this.getCategoryRequestInfo();
      if (!url) {
        return this.applyCategoryTreeData([], cacheKey, persistKey);
      }

      if (!force && this.hasCategoryCache(cacheKey) && !this.isCategoryCacheExpired(cacheKey)) {
        return this.categoryList;
      }

      // 持久化命中：内存为空（onLoad 已清空/冷启动）时先渲染持久化数据，消除"首次秒"。
      // 标记为"刚过期"，确保本次流程必定发出刷新请求，成功后 applyCategoryTreeData 会覆盖为新鲜时间戳。
      if (!force && !this.categoryList.length) {
        const persisted = readCategoryPersistCache(persistKey);
        if (persisted && persisted.data && Array.isArray(persisted.data.tree)) {
          this.categoryList = persisted.data.tree;
          this.categoryListCacheKey = persisted.data.cacheKey || cacheKey;
          this.categoryListLoadedAt = Date.now() - SHOP_CATEGORY_CACHE_TTL - 1000;
        }
      }

      if (this.categoryListRequestPromise && this.categoryListRequestKey === cacheKey) {
        return this.categoryListRequestPromise;
      }

      // 本次请求期间没有任何可展示数据时，才让 Category 走骨架屏，避免闪现"暂无数据"
      if (!this.categoryList.length) {
        this.categoryLoading = true;
      }

      const requestPromise = shopPageGet(this,
        url,
        {},
        {
          showLoading: false,
        }
      )
        .then((data) => {
          if (!isShopTaskActive(this, taskGeneration)) return;
          const list = data && Array.isArray(data.data) ? data.data : [];
          return this.applyCategoryTreeData(list, cacheKey, persistKey);
        })
        .catch((error) => {
          if (!isShopTaskActive(this, taskGeneration)) return;
          // 失败兜底：优先返回已渲染的数据，其次尝试持久化，绝不让分类区闪成空白
          if (this.hasCategoryCache(cacheKey)) {
            return this.categoryList;
          }
          const persisted = readCategoryPersistCache(persistKey);
          if (persisted && persisted.data && Array.isArray(persisted.data.tree)) {
            this.categoryList = persisted.data.tree;
            this.categoryListCacheKey = persisted.data.cacheKey || cacheKey;
            this.categoryListLoadedAt = Date.now() - SHOP_CATEGORY_CACHE_TTL - 1000;
            return this.categoryList;
          }
          throw error;
        })
        .finally(() => {
          if (!isShopTaskActive(this, taskGeneration)) return;
          this.categoryLoading = false;
          if (this.categoryListRequestPromise === requestPromise) {
            this.categoryListRequestPromise = null;
            this.categoryListRequestKey = "";
          }
        });

      this.categoryListRequestPromise = requestPromise;
      this.categoryListRequestKey = cacheKey;
      return requestPromise;
    },

    /**
     * 店铺分享卡片（弹窗"分享到好友"与右上角原生分享菜单共用同一份口径）。
     *
     * <p>优先级见 utils/shareConfig.js#resolveShopShareCard：
     * 用户自定义封面/文案 > 管理端配置（SHARE → shop）> 弹窗 Canvas 卡片/默认文案 > 兜底。</p>
     *
     * @param {Object} [options]
     * @param {String} [options.datasetTitle] 弹窗按钮传来的 data-title
     * @param {String} [options.datasetImage] 弹窗按钮传来的 data-img（Canvas 卡片图）
     * @returns {{ title: String, imageUrl: String }}
     */
    buildShopShareCard(options = {}) {
      const tabTitles = ["来逛逛我的相册，肯定有你喜欢的宝贝！看上联系我~", "看看我的上新", "看看我的小视频", "看看我的图集"];
      return resolveShopShareCard({
        modal: this.$refs && this.$refs.shareModal,
        datasetTitle: options.datasetTitle,
        datasetImage: options.datasetImage,
        shopName: (this.userInfo && this.userInfo.nickname) || "",
        fallbackTitle: tabTitles[this.currentTabIndex] || "来逛逛我的相册，肯定有你喜欢的宝贝！看上联系我~",
        fallbackImage: (this.userInfo && this.resolveAvatarUrl(this.userInfo)) || "/static/logo.jpg"
      });
    },

    buildAsyncShopSharePayload(base = {}, options = {}) {
      const payload = {
        ...base,
        ...this.buildShopShareCard(options),
      };
      const modal = this.$refs && this.$refs.shareModal;
      if (!modal || typeof modal.prepareShareCardImage !== "function") {
        return payload;
      }
      return {
        ...payload,
        promise: Promise.resolve()
          .then(() => modal.prepareShareCardImage({ force: true }))
          .then((imageUrl) => ({
            title: payload.title,
            path: payload.path,
            imageUrl: imageUrl || payload.imageUrl,
          }))
          .catch(() => ({
            title: payload.title,
            path: payload.path,
            imageUrl: payload.imageUrl,
          })),
      };
    },
  },
  onShareAppMessage(res) {
    // #ifdef MP-WEIXIN
    if (
      res.from === "button" &&
      res.target &&
      res.target.dataset &&
      (res.target.dataset.title || res.target.dataset.img) && !this.productShare
    ) {
      const { title, img } = res.target.dataset;
      const shareLink = buildShareShopUrl("/subpages/user/user", {
        userId: this.userId || "",
        shopLink: this.getEffectiveShareShopLink()
      });
      return this.buildAsyncShopSharePayload({
        path: appendFxUserId(shareLink),
      }, {
        datasetTitle: title,
        datasetImage: img,
      });
    }
    if (
      res.from === "button" &&
      res.target &&
      res.target.dataset &&
      res.target.dataset.item
    ) {
      const item = res.target.dataset.item;
      const dateShare = parseTimelineDateGroupShareItem(item);
      if (dateShare) {
        const base = {
          title: dateShare.shareTitle,
          path: appendFxUserId(
            buildShareShopUrl("/subpages/user/dateProducts", {
              userId: dateShare.userId || this.userId || "",
              date: dateShare.date,
              title: dateShare.title,
              newCount: dateShare.newCount,
              hotCount: dateShare.hotCount,
              shopLink: dateShare.shopLink || this.getEffectiveShareShopLink(),
              from: "share",
            })
          ),
          imageUrl: dateShare.imageUrl || "/static/logo.jpg",
        };
        // 用 canvas 把时间组前 3 件商品合成卡片封面（微信 promise 字段支持异步封面）
        return withAsyncShareCover({
          base,
          locator: this.$refs.productTimelineLocator,
          coverUrls: item.coverUrls,
        });
      }
      this.recordNativeProductShare(item);
      // 封面：用户自定义带价格分享图最优先；否则图集(≥2图)走三图 canvas 合成、
      // 单图/视频走「截帧→图片」下载验证（2026-10 修复：直接把截帧 URL 交给微信显示破图）
      const { imageUrls } = this.buildProductShareMedia(item);
      const fallback = (item && item.shareImage) || imageUrls[0] || "/static/logo.jpg";
      const rawTitle =
        item && item.description
          ? String(item.description)
          : item && item.name
            ? String(item.name)
            : "商品";
      const cleanTitle = rawTitle.replace(/\s+/g, " ").trim().slice(0, 30);
      const sharePath = appendFxUserId(
        buildShareShopUrl("/subpages/shop/productDetail/productDetail", {
          id: getProductId(item) || item.id,
          userId: this.userId || "",
          shopLink: this.getEffectiveShareShopLink(),
          from: "share"
        })
      );
      const payload = { title: cleanTitle, path: sharePath, imageUrl: fallback };
      if (!(item && item.shareImage)) {
        payload.promise = this.buildProductShareCoverPromise(item).then((cover) => ({
          title: cleanTitle,
          path: sharePath,
          imageUrl: cover || fallback
        }));
      }
      return payload;
    }
    // #endif

    // 当前正通过 ProductSharePanel 分享商品：从右上角菜单触发
    if (this.pageShareOverlayOpen && this.pageShareItem) {
      const item = this.pageShareItem;
      this.recordNativeProductShare(item);
      // 封面口径与列表行内分享一致：shareImage > 图集三图合成 / 视频截帧验证 > 首图/logo
      const { imageUrls } = this.buildProductShareMedia(item);
      const fallback = (item && item.shareImage) || imageUrls[0] || "/static/logo.jpg";
      const rawTitle = item && item.description
        ? String(item.description)
        : item && item.name
          ? String(item.name)
          : "商品";
      const cleanTitle = rawTitle.replace(/\s+/g, " ").trim().slice(0, 30);
      const sharePath = appendFxUserId(
        buildShareShopUrl("/subpages/shop/productDetail/productDetail", {
          id: getProductId(item) || item.id,
          userId: this.userId || "",
          shopLink: this.getEffectiveShareShopLink(),
          from: "share"
        })
      );
      const payload = { title: cleanTitle, path: sharePath, imageUrl: fallback };
      if (!(item && item.shareImage)) {
        payload.promise = this.buildProductShareCoverPromise(item).then((cover) => ({
          title: cleanTitle,
          path: sharePath,
          imageUrl: cover || fallback
        }));
      }
      return payload;
    }

    // 右上角小程序原生分享菜单：与弹窗中"分享给好友"按钮保持完全一致
    // 口径见 buildShopShareCard（用户自定义封面/文案 > 管理端配置 > 弹窗预生成的 Canvas 封面/默认文案）
    const shareLink = buildShareShopUrl("/subpages/user/user", {
      userId: this.userId || "",
      shopLink: this.getEffectiveShareShopLink(),
      tab: this.currentTabIndex || 0
    });
    return this.buildAsyncShopSharePayload({
      path: appendFxUserId(shareLink),
    });
  },
};
</script>

<style scoped lang="scss">
@import './storefront.scss';
/* 单商品分享封面合成画布：移出可视区，仅用于生成分享卡片封面 */
.user-item-share-canvas {
  position: fixed;
  left: -9999px;
  top: 0;
}

.two-style-bottom-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  z-index: 90;
  display: flex;
  background: #fff;
  border-top: 1rpx solid #e4e4e4;
  padding-bottom: env(safe-area-inset-bottom);
}
.two-style-bottom-cell { flex: 1; display: flex; align-items: center; justify-content: center; height: 88rpx; font-size: 26rpx; color: #333; gap: 8rpx; }
.two-style-bottom-category { color: #427aab; }
.two-style-search { display: flex; align-items: center; background: #f6f8fa; border-radius: 6rpx; height: 60rpx; margin: 4rpx 0 12rpx; }
.two-style-search-input { flex: 1; display: flex; align-items: center; gap: 8rpx; padding-left: 14rpx; color: #929aa5; font-size: 24rpx; }
.two-style-search-photo { display: flex; align-items: center; justify-content: center; width: 64rpx; height: 60rpx; }
.shop-page {
  height: 100vh;
  /* 皮肤下填充根容器底色：.shop-content 顶部 40rpx 圆角切出的缺口会露出父级背景，
     不填则露白；无皮肤时回退 #fff，与现状一致。 */
  background-color: var(--skin-page-bg, #fff);
  // overflow: hidden;
  display: flex;
  flex-direction: column;

  &.has-fullscreen-overlay {
    overflow: visible;
  }

  .search-bar {
    position: relative;
    flex: 1;
    display: flex;
    align-items: center;
    border: 1rpx solid rgba(255, 255, 255, 1);
    border-radius: 30rpx;
    gap: 12rpx;
    padding: 0 16rpx;
  }

  .search-input-wrapper {
    flex: 1;
  }

  /* 图五加固：搜图相机入口热区。
     原先点击事件直接绑在 34rpx(≈17px) 的裸 image 上，远低于 44px 触控下限，
     又紧挨着 disabled 的输入框，真机上点了没反应。
     - min-height 88rpx = 44px 触控下限
     - 左右各借 14rpx（搜索条 gap 是 12rpx，只压到输入框 2rpx，不影响它自己的点击）
       → 实际热区 62rpx × 88rpx ≈ 31px × 44px，比原来的 17px × 17px 大 4 倍多
     - z-index 抬高，避免被同层元素抢走点击

     P0 修正（甲方：店铺页搜索框里的搜图相机图标偏移 —— 图标掉出圆角框 / 与占位文字不在同一基线）：
     热区盒原来是 `align-self: stretch` + `min-height: 88rpx` + 纵向负 margin -12rpx。
     `stretch` 只把盒子的**顶边**吸附到搜索条内容区顶部（不是居中），纵向负 margin 再把顶边上提 12rpx，
     于是"比搜索条多出来的高度全部堆在下方"，而图标在盒内居中：
       图标中心 = 框体内容区顶 − 12rpx + max(框内高 + 24rpx, 88rpx) / 2
     只要 `88rpx` 大于「框内高 + 24rpx」（H5 里窗口宽 >≈351px 就成立），min-height 就接管高度、图标整体下坠：
       · 手机 375 / 390 / 414 / 428px：比框体中心低 1 / 1.5 / 3 / 4px —— 与同排元素、占位文字不同基线；
       · **H5 窗口 ≤960px（PC 窄窗、iPad/平板 768~834px）：rpx 按窗口宽放大**，88rpx = 75~105px，
         实测 768px 窗口下图标比框体中心低 18px、**整个图标掉到 32px 高的圆角框外 19px**（"悬空"）；
         >960px 窗口 rpx 回落到 375 基准（88rpx=44px），又退回成 1px 的小偏移。
     修法（最小改动）：`align-self` 由 `stretch` 改为 `center`，并去掉纵向负 margin（`margin: 0 -14rpx`）。
     盒子改为以搜索条中心上下对称 → 图标恒等于框体中心、与占位文字同一基线，与 min-height/框高/屏宽**解耦**；
     触控热区尺寸（62rpx×88rpx）与横向占位、图标 x 位置全部不变。
     与首页动态 / 搜图中心 / 搜图结果页 / 商品列表四处 `.toolbar-hit` / `.search-icon-hit`
     （固定 height + 上下对称负 margin，不用 stretch）口径一致。
     实测（H5 产物 + 真实店铺页渲染，改后：相机图标中心 − 框体中心 = 0.00px、与占位文字差 -0.01px）：
       375 / 390 / 414 / 428 / 640 / 768 / 900 / 1024px 窗口全部 0.00px。 */
  .shop-camera-hit {
    display: flex;
    align-items: center;
    justify-content: center;
    /* 不能用 stretch：stretch 会把盒子顶边钉在行首，min-height 生效时多余高度全落在下方 */
    align-self: center;
    flex-shrink: 0;
    position: relative;
    z-index: 2;
    box-sizing: content-box;
    min-height: 88rpx;
    padding: 0 14rpx;
    /* 纵向不再借位（原来是 -12rpx）：热区以搜索条中心上下对称，图标才与同排元素同基线 */
    margin: 0 -14rpx;
  }

  .shop-camera-icon {
    width: 34rpx;
    height: 34rpx;
    flex-shrink: 0;
  }

  /* #ifdef H5 */
  .shop-search-display-input {
    pointer-events: none;
  }
  /* #endif */

  .custom-navbar {
    width: 100%;
    position: fixed;
    z-index: 2000;
    display: flex;
    align-items: flex-end;
    justify-content: center;

    gap: 16rpx;
    overflow: visible;

    >view {
      position: relative;
      z-index: 1;
    }



    .navbar-right {
      display: none;

      .navbar-right-1 {
        width: 100rpx;
        height: 100rpx;
        align-items: center;
        border-radius: 50%;
      }
    }


  }

  .custom-navbar--share {
    padding-top: 14rpx !important;
    padding-bottom: 14rpx !important;
  }

  .my-menu-mask {
    position: fixed;
    left: 0;
    right: 0;
    top: 0;
    bottom: 0;
    z-index: 1990;
    background: rgba(0, 0, 0, 0.6);
  }

  .my-avatar-entry {
    position: relative;
    z-index: 2001;
  }

  .my-avatar-btn {
    padding: 0 !important;
    border: 1px solid #fff;
    display: flex;
    align-items: center;
    justify-content: center;
    overflow: hidden;
  }

  .my-avatar-image {
    width: 100%;
    height: 100%;
    border-radius: 50%;
  }

  .my-menu {
    position: absolute;
    background: #fff;
    border-radius: 16rpx;
    min-width: 260rpx;
    padding: 18rpx 18rpx 12rpx;
    box-shadow: 0 16rpx 48rpx rgba(0, 0, 0, 0.18);
    z-index: 2002;
    right: 10rpx;
    top: 100rpx;
  }

  .my-menu--fixed {
    position: fixed;
    z-index: 3000;
  }

  .my-menu::before {
    content: "";
    position: absolute;
    top: -12rpx;
    right: 24rpx;
    width: 0;
    height: 0;
    border-left: 12rpx solid transparent;
    border-right: 12rpx solid transparent;
    border-bottom: 12rpx solid #fff;
  }

  .my-menu-profile {
    display: flex;
    align-items: center;
    gap: 14rpx;
  }

  .my-menu-avatar {
    width: 72rpx;
    height: 72rpx;
    border-radius: 36rpx;
    background: #f2f2f2;
  }

  .my-menu-nickname {
    flex: 1;
    font-size: 28rpx;
    color: #333;
    line-height: 1.2;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .my-menu-divider {
    height: 1rpx;
    background: #eee;
    margin: 16rpx 0 10rpx;
  }

  .my-menu-item {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 12rpx 2rpx;
  }

  .my-menu-item-text {
    font-size: 28rpx;
    color: #333;
  }

  .category-sheet {
    background: #fff;
    border-radius: 32rpx 32rpx 0 0;
    overflow: hidden;
    // 分类弹窗统一采用优化后的固定大面板，不再提供风格切换。
    height: 76vh;
    max-height: 76vh;
    padding-bottom: calc(env(safe-area-inset-bottom) + 0px);
    margin-bottom: calc(env(safe-area-inset-bottom) * -1);
    box-sizing: border-box;
    display: flex;
    flex-direction: column;
    transition: height 0.24s ease;
  }

  .category-sheet-header {
    height: 96rpx;
    padding: 0 28rpx;
    display: flex;
    align-items: center;
    justify-content: space-between;
    border-bottom: 1rpx solid #f0f0f0;
  }

  .category-sheet-header-actions {
    display: flex;
    align-items: center;
    gap: 12rpx;
    flex-shrink: 0;
  }

  /* 新建标签 / 风格 / 关闭 三个按钮共用同一套胶囊规格：
     高度、圆角、字号、内边距完全一致，只用底色区分主次，
     避免此前三种按钮各自一套样式拼在一起。 */
  .category-sheet-action {
    height: 56rpx;
    padding: 0 22rpx;
    box-sizing: border-box;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 6rpx;
    border-radius: 999rpx;
    font-size: 24rpx;
    line-height: 1;
    color: #4e5969;
    background: #f2f4f8;
    transition: background-color 0.2s ease, color 0.2s ease;
  }

  .category-sheet-action:active {
    opacity: 0.85;
  }

  .category-sheet-action--primary {
    color: #3475f5;
    background: #eef5ff;
  }

  .category-sheet-action--active {
    color: #fff;
    background: #3475f5;
  }

  .category-sheet-action-plus {
    font-size: 28rpx;
    line-height: 1;
    margin-top: -2rpx;
  }

  .category-sheet-action-icon {
    width: 26rpx;
    height: 26rpx;
  }

  .category-sheet-title {
    font-size: 30rpx;
    font-weight: 600;
    color: #333;
  }

  .category-sheet-body {
    flex: 1;
    min-height: 0;
    overflow: auto;
  }

  .category-sheet-loading {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 18rpx;
    color: #888;
    font-size: 26rpx;
  }

  /* header-actions 插槽内容样式：卡片渲染位置随招牌风格变化（default/classic 在 .shop-header 内，
     极简/全屏的用户卡片在 .shop-content 模块区），嵌套在 .shop-header 下时极简风格匹配不到，
     会导致 .appointment-btn 丢失圆角/宽高（背景色在模板行内 style 不受影响），故提升为同级顶层选择器 */
  .header-actions {
    display: flex;
    align-items: center;
    gap: 16rpx;
    flex-shrink: 0;
  }

  .more-menu-btn {
    width: 54rpx;
    height: 54rpx;
    display: flex;
    align-items: center;
    justify-content: center;
  }

  .appointment-btn {
    width: 111rpx;
    height: 54rpx;
    line-height: 54rpx;
    font-size: 22rpx;
    color: #fff;
    background-color: #0cbff0;
    border-radius: 50rpx;
    margin: 0;
    padding: 0;
  }

  .shop-header {
    background: linear-gradient(180deg,
        #f5f6f8 0%,
        #e9ebef 60%,
        #dee0e4 100%);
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

    .shop-header-placeholder,
    .shop-header-bg {
      position: absolute;
      left: 0;
      top: 0;
      width: 100%;
      height: 100%;
      z-index: 0;
    }

    .shop-header-placeholder {
      opacity: 1;
    }

    .shop-header-bg {
      z-index: 1;
      opacity: 0;
      transition: opacity 0.12s ease-out;
      transform: translateZ(0);
      will-change: opacity;

      &.shop-header-bg-loaded {
        opacity: 1;
      }
    }

    >view:not(.my-menu-mask) {
      position: relative;
      z-index: 2;
    }

    // .status-bar-placeholder {
    //   background-color: orangered;
    // }

    .user-info {
      z-index: 2;
      display: flex;
      align-items: center;

      .avatar-shell {
        width: 64px;
        height: 64px;
        position: relative;
        flex-shrink: 0;
      }

      .avatar,
      .avatar-placeholder {
        position: absolute;
        left: 0;
        top: 0;
        width: 100%;
        height: 100%;
        box-sizing: border-box;
        border-radius: 50%;
        border: 2px solid #fff;
        background: rgba(255, 255, 255, 0.1);
      }

      /* 兜底层常驻可见：真实头像下载期间显示本地默认头像，避免出现空白帧 */
      .avatar-placeholder {
        opacity: 1;
      }

      .avatar {
        opacity: 0;
        transition: opacity 0.12s ease-out;

        &.avatar--loaded {
          opacity: 1;
        }
      }

      .info-content {
        flex: 1;
        margin-left: 10px;
        color: #fff;
        // text-shadow: 0 1px 2px rgba(0, 0, 0, 0.5);

        .nickname {
          font-size: 16px;
          font-weight: bold;
          display: block;
        }

        .status {
          font-size: 12px;
          display: block;
          margin-top: 3px;
          opacity: 1;
          transition: opacity 0.12s ease-out;
        }
      }
    }

    .header-content {
      padding: 32rpx 32rpx 82rpx 32rpx;
      min-height: 280rpx;
      box-sizing: border-box;
    }

    /* 个性签名展示样式 */
    .user-signature-section {
      // margin-top: 20rpx;
      padding: 20rpx 24rpx;
      // background: rgba(255, 255, 255, 0.15);
      // backdrop-filter: blur(10rpx);
      border-radius: 16rpx;
      display: flex;
      align-items: flex-start;
      gap: 16rpx;
      height: 100%;
      box-sizing: border-box;

      .signature-icon-wrapper {
        flex-shrink: 0;
        width: 40rpx;
        height: 40rpx;
        display: flex;
        align-items: center;
        justify-content: center;
        background: rgba(255, 103, 0, 0.3);
        border-radius: 50%;
      }

      .signature-text {
        flex: 1;
        font-size: 24rpx;
        color: #fff;
        line-height: 1.6;
        word-break: break-all;
        // max-height: 200rpx;
        overflow: hidden;
        text-overflow: ellipsis;
        display: -webkit-box;
        -webkit-line-clamp: 2;
        -webkit-box-orient: vertical;

      }

      &.single {

        .signature-text {
          -webkit-line-clamp: 1;
        }
      }
    }

    .default-tips {
      padding: 20rpx 24rpx;
      height: 100%;
      box-sizing: border-box;
      font-size: 24rpx;
      color: #fff;
      opacity: 0.8;
      line-height: 1.6;
      overflow: hidden;
      text-overflow: ellipsis;
      display: -webkit-box;
      -webkit-line-clamp: 2;
      -webkit-box-orient: vertical;
    }
  }

  .shop-header--classic {
    min-height: 300rpx;

    .header-content {
      padding: 0 24rpx 18rpx;
    }

    .user-info.user-info--classic {
      margin-top: 128rpx;
      background: rgba(255, 255, 255, 0.96);
      border-radius: 16rpx;
      padding: 16rpx 20rpx;
      box-shadow: 0 8rpx 24rpx rgba(0, 0, 0, 0.08);

      .avatar-shell {
        width: 76rpx;
        height: 76rpx;
      }

      .avatar,
      .avatar-placeholder {
        border: 2rpx solid #fff;
        border-radius: 50%;
        background: rgba(0, 0, 0, 0.05);
      }

      .info-content {
        color: #1f2937;
        margin-left: 14rpx;

        .nickname {
          font-size: 30rpx;
          font-weight: 600;
          color: #1f2937;
        }

        .status {
          margin-top: 6rpx;
          color: #6b7280;
        }
      }

      .header-actions .more-menu-btn .u-icon {
        color: #4b5563 !important;
      }
    }
  }

  .shop-header--minimal {
    min-height: 180rpx;
    background: #ffffff;

    .header-content {
      padding: 10rpx 24rpx 10rpx;
    }

    .user-info.user-info--minimal {
      margin-top: 10rpx;
      background: #ffffff;
      border-radius: 14rpx;
      padding: 14rpx 18rpx;
      box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.04);

      .avatar-shell {
        width: 70rpx;
        height: 70rpx;
      }

      .avatar,
      .avatar-placeholder {
        border: none;
        border-radius: 50%;
        background: #f3f4f6;
      }

      .info-content {
        color: #1f2937;
        margin-left: 12rpx;

        .nickname {
          color: #111827;
        }

        .status {
          color: #9ca3af;
        }
      }
    }
  }

  .shop-header--share {
    min-height: 420rpx;

    .header-content {
      padding-top: 96rpx;
      padding-bottom: 96rpx;
    }
  }

  .shop-content {
    flex: 1;
    overflow: hidden;
    position: relative;
    z-index: 10;
    background-color: var(--skin-page-bg, #fff);
    padding: 8rpx 30rpx 20rpx 30rpx;
    border-radius: 40rpx 40rpx 0 0;
    /* 旧版配合 shop-header 做卡片上浮（-50rpx）；头部改为 ShopDecorateView 组件后，
       组件模块区域紧贴底部，负 margin 会直接盖住组件内容，故取消 */
    margin-top: 0;
    display: flex;
    flex-direction: column;
  }

  .shop-tabs {
    position: relative;
    z-index: 6;
    display: flex;
    align-items: flex-start;
    height: 78rpx;
    background-color: var(--skin-page-bg, #fff); /* 与 .shop-content 页面底同色，避免商品区顶部出现白色横条断点 */
    margin-bottom: 12rpx;

    /* 商品和菜单之间距离 */
    .tab-scroll {
      flex: 1;
      min-width: 0;
      height: 64rpx;
      display: flex;
      align-items: center;
      gap: 4rpx;
      white-space: nowrap;

      text {
        margin-right: 24rpx;
        color: #8c929b;
        font-size: 26rpx;
        position: relative;
        padding: 0 6rpx;
        line-height: 56rpx;

        &.active {
          color: var(--skin-text, #1f2329);
          font-weight: 700;

          &::after {
            content: "";
            position: absolute;
            bottom: -6rpx;
            left: 0;
            right: 0;
            height: 6rpx;
            background-color: var(--skin-primary, #16c784);
            border-radius: 999rpx;
          }
        }
      }
    }

    .tab-actions {
      display: flex !important;
      align-items: flex-start !important;
      justify-content: flex-end !important;
      gap: 18rpx;
      /* 三个入口（排序/展示方式/筛选）需要 62×3 + 18×2 = 222rpx。
         原 150rpx 是「展示方式/筛选」两个入口时代的宽度，加入「排序」入口后未同步加宽，
         三个按钮被 flex 压缩到约 19px 宽，低于 44px 触控下限，真机上表现为
         「首次点击排序按钮多次无响应、交互不灵敏」（与此前搜图相机热区过小是同类问题）。 */
      width: 222rpx;
      flex-shrink: 0;
    }

    .tab-action-item {
      /* 热区不被压缩：62rpx(≈31px) 宽 + 68rpx(≈34px) 高是入口的最低触控保证 */
      flex-shrink: 0;
      width: 62rpx;
      min-height: 68rpx;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      gap: 4rpx;
      color: #2b2f36;
    }

    .tab-action-label {
      font-size: 20rpx;
      line-height: 24rpx;
      color: #30343b;
      white-space: nowrap;
    }

    .filter-icon {
      height: 100%;
    }

    .tab-action-sort-icon,
    .tab-action-filter-icon {
      width: 32rpx;
      height: 32rpx;
      display: block;
    }

    .filter-icon--active {
      color: #11C784;

      .tab-action-label {
        color: #11C784;
        font-weight: 500;
      }
    }

    .style-selector {
      height: 100%;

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
  }

  .content-search-bar {
    height: 68rpx;
    margin: 0 0 30rpx;
    padding: 0 22rpx;
    border-radius: 10rpx;
    background: #f5f6f8;
    display: flex;
    align-items: center;
    gap: 14rpx;
    box-sizing: border-box;
    border: 1rpx solid rgba(31, 35, 41, 0.03);
  }

  .content-search-bar:active {
    background: #eef1f5;
  }

  .content-search-bar--with-filters {
    margin-bottom: 14rpx;
  }

  .active-filter-chips {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 12rpx;
    margin: 0 0 28rpx;
  }

  .active-filter-chip {
    min-height: 54rpx;
    max-width: 100%;
    padding: 0 20rpx;
    border-radius: 999rpx;
    background: #f7f8fa;
    color: #7d8592;
    font-size: 26rpx;
    line-height: 54rpx;
    display: inline-flex;
    align-items: center;
    box-sizing: border-box;
  }

  .active-filter-chip:active {
    opacity: 0.72;
  }

  .active-filter-chip-close {
    margin-left: 10rpx;
    color: #9aa0a6;
    font-size: 34rpx;
    line-height: 46rpx;
  }

  .content-search-placeholder {
    flex: 1;
    min-width: 0;
    color: #8f959e;
    font-size: 27rpx;
    line-height: 68rpx;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .content-search-camera {
    width: 34rpx;
    height: 34rpx;
    flex-shrink: 0;
    opacity: 0.72;
  }

  .goods-list {
    display: flex;
    flex-wrap: wrap;
    padding: 10px;

    &.waterfall {
      .goods-item {
        width: 33%;
        display: flex;
        flex-direction: column;
        justify-content: center;
        align-items: center;
        // margin-bottom: 10px;

        &:nth-child(odd) {
          // margin-right: 5px;
        }

        &:nth-child(even) {
          // margin-left: 5px;
        }
      }
    }

    &.mall {
      .goods-item {
        width: 100%;
        margin-bottom: 10px;
      }
    }

    &.three-column {
      .goods-item {
        width: calc(33.33% - 7px);
        margin-right: 10px;
        margin-bottom: 10px;

        &:nth-child(3n) {
          margin-right: 0;
        }
      }
    }

    .goods-item {
      position: relative;
      background-color: #fff;
      border-radius: 8px;
      overflow: hidden;

      .goods-image {
        width: 60px;
        height: 60px;
      }

      .share-btn {
        position: absolute;
        top: 5px;
        right: 5px;
        width: 26px;
        height: 26px;
        background-color: rgba(0, 0, 0, 0.5);
        border-radius: 50%;
        display: flex;
        align-items: center;
        justify-content: center;
      }

      .goods-info {
        padding: 8px;
        display: flex;
        align-items: center;
        justify-content: space-between;

        .goods-price {
          font-size: 16px;
          color: #fd1616;
          font-weight: bold;
        }

        .cart-btn {
          width: 24px;
          height: 24px;
          //background-color: #45A3FD;
          //border-radius: 50%;
          display: flex;
          align-items: center;
          justify-content: center;
        }
      }
    }
  }

  .float-buttons {
    position: fixed;
    /* 同 .mall-fixed-bottombar：必须低于 uni-popup 的 z-index:99，避免压住底部弹层 */
    z-index: 90;
    bottom: 60rpx;
    left: 0;
    right: 0;
    width: auto;
    display: flex;
    flex-direction: column;
    gap: 20rpx;
    padding: 0 30rpx;
    box-sizing: border-box;

    .float-primary-btn {
      width: auto;
      height: 80rpx;
      border-radius: 100vh;
      background-color: #3475f5;
      color: #fff;
      font-size: 24rpx;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 0 18rpx;
      box-shadow: 0 2px 5px rgba(0, 0, 0, 0.3);
      white-space: nowrap;
      box-sizing: border-box;
    }

    .float-primary-btn.category-outline {
      background-color: #fff;
      color: #3475f5;
      border: 2rpx solid #3475f5;
      box-shadow: none;
    }

    .row {
      display: flex;
      justify-content: space-between;
      width: 100%;
      box-sizing: border-box;

      .left,
      .right {
        display: flex;
        align-items: center;
        justify-content: center;
        gap: 12rpx;
      }

      .left {
        min-width: 0;
      }

      .right {
        flex-shrink: 0;
      }
    }

    .button {
      width: 80rpx;
      height: 80rpx;
      min-width: 80rpx;
      flex: 0 0 80rpx;
      border-radius: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      box-shadow: 0 2px 5px rgba(0, 0, 0, 0.3);
      font-size: 27rpx;
      overflow: hidden;

      image {
        width: 36rpx !important;
        height: 36rpx !important;
        display: block;
        flex: 0 0 36rpx;
      }
    }

    // .totop-btn {
    //   width: 50px;
    //   height: 50px;
    //   background-color: #fff;
    //   border-radius: 50%;
    //   display: flex;
    //   align-items: center;
    //   justify-content: center;
    //   margin-bottom: 15px;
    //   box-shadow: 0 2px 5px rgba(0, 0, 0, 0.3);
    // }
    // .cart-btn {
    //   width: 50px;
    //   height: 50px;
    //   background-color: #333;
    //   border-radius: 50px;
    //   display: flex;
    //   align-items: center;
    //   justify-content: center;
    //   position: relative;
    //   box-shadow: 0 2px 5px rgba(0, 0, 0, 0.3);

    //   .badge {
    //     position: absolute;
    //     top: -5px;
    //     right: -5px;
    //     min-width: 18px;
    //     height: 18px;
    //     line-height: 18px;
    //     font-size: 12px;
    //     color: #fff;
    //     background-color: #45a3fd;
    //     border-radius: 9px;
    //     padding: 0 4px;
    //     text-align: center;
    //   }
    // }
  }

  /* 商品排序弹窗（设计稿：纯白底部弹层，无标题栏与拖拽把手；选项行左对齐，选中态绿色对勾；底部独立「取消」） */
  .sort-popup {
    background: #ffffff;
    border-radius: 32rpx 32rpx 0 0;
    overflow: hidden;
    display: flex;
    flex-direction: column;
    box-sizing: border-box;
    padding-bottom: calc(env(safe-area-inset-bottom) + 0px);
    margin-bottom: calc(env(safe-area-inset-bottom) * -1);

    .sort-option-list {
      display: flex;
      flex-direction: column;
      padding-bottom: 12rpx;
    }

    .sort-option {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding: 40rpx;
      border-bottom: 1rpx solid rgba(0, 0, 0, 0.06);

      .option-info {
        display: flex;
        flex-direction: column;
        min-width: 0;
      }

      .option-text {
        font-size: 30rpx;
        font-weight: 500;
        color: #222222;
        line-height: 1.4;
      }

      .option-desc {
        margin-top: 4rpx;
        font-size: 22rpx;
        color: #999999;
        line-height: 1.4;
      }

      /* 「调整顺序」入口：打开自定义排序拖动面板 */
      .sort-option-manage {
        display: flex;
        align-items: center;
        gap: 6rpx;
        margin-left: auto;
        margin-right: 20rpx;
        padding: 10rpx 22rpx;
        border: 1rpx solid #4caf50;
        border-radius: 26rpx;

        .sort-option-manage-text {
          font-size: 22rpx;
          color: #4caf50;
        }

        &:active {
          opacity: 0.7;
        }
      }

      &.active {
        .option-text {
          color: #4caf50;
        }
      }
    }

    .sort-cancel {
      height: 130rpx;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 30rpx;
      color: #333333;
    }
  }

  .style-popup {
    background: linear-gradient(180deg, #ffffff 0%, #fbfbff 100%);
    border-radius: 28rpx 28rpx 0 0;
    min-height: 420rpx;
    max-height: 70vh;
    overflow: hidden;
    display: flex;
    flex-direction: column;
    padding-bottom: calc(env(safe-area-inset-bottom) + 0px);
    margin-bottom: calc(env(safe-area-inset-bottom) * -1);
    box-sizing: border-box;

    .popup-handle {
      width: 56rpx;
      height: 6rpx;
      border-radius: 999rpx;
      background: #e4e7ee;
      margin: 14rpx auto 4rpx;
      flex-shrink: 0;
    }

    .popup-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      padding: 8rpx 24rpx 14rpx;
      border-bottom: 1rpx solid rgba(15, 23, 42, 0.06);
      flex-shrink: 0;

      .popup-title-group {
        display: flex;
        flex-direction: column;
        gap: 8rpx;
        min-width: 0;

        .title {
          font-size: 26rpx;
          color: #1f2937;
          font-weight: 700;
          line-height: 1.2;
        }

        .desc {
          font-size: 20rpx;
          color: #8a94a6;
          line-height: 1.4;
        }
      }

      .close-btn {
        width: 44rpx;
        height: 44rpx;
        display: flex;
        align-items: center;
        justify-content: center;
        background-color: #f3f5f9;
        border-radius: 50%;
        box-shadow: inset 0 0 0 1rpx rgba(15, 23, 42, 0.04);
      }
    }

    &.large-screen {
      min-height: 420rpx;
      max-height: 70vh;

      .popup-header {
        .close-btn {
          margin-left: 24rpx;
        }
      }
    }

    .style-grid {
      flex: 1;
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      align-content: flex-start;
      gap: 14rpx;
      padding: 16rpx 20rpx 20rpx;
      min-height: 0;
      overflow: auto;

    }

    .preview-three-grid { display: flex; flex-wrap: wrap; padding: 8rpx; gap: 4rpx; }
    .preview-three-card { width: calc((100% - 8rpx) / 3); min-width: 0; }
    .preview-three-image { height: 28rpx; border-radius: 3rpx; background: #a8bed8; }
    .preview-three-title { height: 7rpx; margin: 4rpx 2rpx; background: #d8dee7; }
    .preview-three-grid--b .preview-three-card { box-sizing: border-box; padding: 2rpx; border: 1rpx solid #ccc; background: #fff; box-shadow: 0 2rpx 0 -1rpx #eee, 0 3rpx 0 -1rpx #aaa, 0 5rpx 3rpx -1rpx rgba(0, 0, 0, .24); }
    .preview-three-grid--b .preview-three-image { border-radius: 0; background: #a9c9b8; }
    .preview-three-grid--two .preview-three-card { width: calc((100% - 4rpx) / 2); }
    .preview-three-grid--two .preview-three-image { background: #ffc4aa; }
    .preview-three-grid--two .preview-three-title { background: #f4a5a5; }
    .preview-three-grid--fold .preview-three-card { padding: 3rpx 3rpx 0; }

    .style-card {
      display: flex;
      flex-direction: column;
      align-items: center;
      width: calc((100% - 28rpx) / 3);
      box-sizing: border-box;
      min-width: 0;
      padding: 0;
      background: #fff;
      border: 2rpx solid #ebedf2;
      border-radius: 18rpx;
      transition: all 0.3s ease;
      position: relative;
      overflow: hidden;
      box-shadow: 0 6rpx 18rpx rgba(31, 41, 55, 0.06);

      // width: 160rpx;
      // margin-left: auto;
      // margin-right: auto;

      &.active {
        background: linear-gradient(180deg, #f8fbff 0%, #eef6ff 100%);
        border-color: #3b82f6;
        box-shadow: 0 10rpx 24rpx rgba(59, 130, 246, 0.16);
        transform: translateY(-2rpx);

        .check-icon {
          opacity: 1;
          transform: scale(1);
        }

        .style-name {
          color: #1867c0;
        }

        .style-tip {
          color: #5f89bf;
        }
      }

      .card-preview {
        width: 100%;
        height: 108rpx;
        background: linear-gradient(180deg, #f7f9fc 0%, #eef2f9 100%);
        display: flex;
        flex-direction: column;
        align-items: stretch;
        justify-content: flex-start;
        padding: 10rpx;
        box-sizing: border-box;
        position: relative;
        gap: 8rpx;

        .preview-topbar {
          width: 42%;
          height: 10rpx;
          border-radius: 999rpx;
          background: linear-gradient(90deg, #d9dee8 0%, #eef2f7 100%);
        }

        &--waterfall {
          .preview-topbar {
            width: 46%;
          }
        }

        &--shoujihao {
          .preview-topbar {
            width: 34%;
          }
        }

        &--moments {
          gap: 7rpx;

          .preview-topbar {
            width: 30%;
          }
        }

        &--list {
          flex-direction: row;
          align-items: flex-start;
          gap: 7rpx;

          .preview-topbar {
            display: none;
          }
        }

      }

      /* 列表式预览：模拟左日期 + 图片 + 右侧信息 */
      .preview-list {
        width: 100%;
        flex: 1;
        display: flex;
        align-items: flex-start;
        gap: 7rpx;
        padding: 5rpx 2rpx 0;
        box-sizing: border-box;

        .list-date {
          width: 25rpx;
          display: flex;
          flex-direction: column;
          align-items: flex-start;
          gap: 5rpx;
          flex-shrink: 0;
        }

        .list-day {
          width: 22rpx;
          height: 12rpx;
          border-radius: 5rpx;
          background: linear-gradient(90deg, #2d3748 0%, #5b6472 100%);
        }

        .list-month {
          width: 17rpx;
          height: 7rpx;
          border-radius: 999rpx;
          background: #a7b0bd;
        }

        .list-thumb {
          width: 38rpx;
          height: 38rpx;
          border-radius: 7rpx;
          background: linear-gradient(135deg, #fff4d5 0%, #ffb86b 48%, #ff7a7a 100%);
          box-shadow: 0 4rpx 10rpx rgba(255, 122, 122, 0.18);
          flex-shrink: 0;
        }

        .list-info {
          flex: 1;
          min-width: 0;
          display: flex;
          flex-direction: column;
          gap: 5rpx;
        }

        .list-title {
          height: 7rpx;
          width: 92%;
          border-radius: 999rpx;
          background: linear-gradient(90deg, #454b55 0%, #a8b0bd 100%);
        }

        .list-title--short {
          width: 64%;
          background: linear-gradient(90deg, #cdd4de 0%, #eef2f7 100%);
        }

        .list-price {
          width: 34rpx;
          height: 8rpx;
          border-radius: 999rpx;
          background: linear-gradient(90deg, #ff4d43 0%, #ff8a72 100%);
        }

        .list-actions {
          margin-top: 1rpx;
          display: flex;
          align-items: center;
          justify-content: space-between;
          width: 94%;
        }

        .list-link {
          width: 28rpx;
          height: 6rpx;
          border-radius: 999rpx;
          background: #576b95;
        }

        .list-btn {
          width: 24rpx;
          height: 13rpx;
          border-radius: 5rpx;
          border: 2rpx solid #2eb451;
          box-sizing: border-box;
        }
      }

      /* 档口批发预览：两行"缩略图 + 货号/规格/价格 + 加购" */
      .preview-stall {
        width: 100%;
        flex: 1;
        display: flex;
        flex-direction: column;
        gap: 7rpx;
        padding: 5rpx 2rpx 0;
        box-sizing: border-box;

        .stall-p-row {
          display: flex;
          align-items: center;
          gap: 7rpx;
          padding: 5rpx 6rpx;
          border-radius: 9rpx;
          background: linear-gradient(180deg, rgba(255, 255, 255, 0.9) 0%, rgba(240, 244, 250, 0.85) 100%);
          box-shadow: inset 0 0 0 1rpx rgba(15, 23, 42, 0.05);
        }

        .stall-p-thumb {
          width: 40rpx;
          height: 40rpx;
          border-radius: 6rpx;
          background: linear-gradient(135deg, #cfe3ff 0%, #3475f5 100%);
          flex-shrink: 0;
        }

        .stall-p-info {
          flex: 1;
          min-width: 0;
          display: flex;
          flex-direction: column;
          gap: 4rpx;
        }

        .stall-p-title {
          width: 88%;
          height: 7rpx;
          border-radius: 999rpx;
          background: linear-gradient(90deg, #2f3a4d 0%, #98a2b3 100%);
        }

        .stall-p-code {
          width: 42%;
          height: 5rpx;
          border-radius: 999rpx;
          background: #d8dee7;
        }

        .stall-p-specs {
          display: flex;
          gap: 4rpx;
          margin-top: 1rpx;
        }

        .stall-p-chip {
          width: 24rpx;
          height: 9rpx;
          border-radius: 3rpx;
          background: #edf1f6;
        }

        .stall-p-bottom {
          display: flex;
          align-items: center;
          justify-content: space-between;
          width: 94%;
          margin-top: 1rpx;
        }

        .stall-p-price {
          width: 36rpx;
          height: 8rpx;
          border-radius: 999rpx;
          background: linear-gradient(90deg, #ff4d43 0%, #ff8a72 100%);
        }

        .stall-p-btn {
          width: 26rpx;
          height: 14rpx;
          border-radius: 999rpx;
          background: linear-gradient(90deg, #3475f5 0%, #5c94ff 100%);
        }
      }

      /* 瀑布流预览：2 个紫色方块垂直堆叠 */
      .preview-waterfall {
        width: 100%;
        flex: 1;
        display: flex;
        flex-direction: column;
        gap: 8rpx;
        justify-content: space-between;

        .waterfall-item {
          width: 100%;
          height: 34rpx;
          background: linear-gradient(135deg, #8f7cff 0%, #c7b6ff 100%);
          border-radius: 10rpx;

          &:last-child {
            width: 82%;
          }
        }
      }

      /* 商城预览：2 列商品卡片 */
      .preview-mall {
        width: 100%;
        flex: 1;
        display: flex;
        gap: 8rpx;
        justify-content: center;
        align-items: stretch;

        .mall-card {
          display: flex;
          flex-direction: column;
          gap: 5rpx;
          background-color: #fff;
          padding: 6rpx;
          border-radius: 8rpx;
          box-shadow: 0 3rpx 8rpx rgba(15, 23, 42, 0.08);
          flex: 1;
          max-width: 62rpx;

          .card-img {
            width: 100%;
            height: 42rpx;
            background: linear-gradient(135deg, #ffb86b 0%, #ff7a7a 100%);
            border-radius: 6rpx;
          }

          .card-title {
            height: 8rpx;
            background: linear-gradient(90deg, #dde2ea 0%, #f4f6fa 100%);
            border-radius: 999rpx;
          }

          .card-price {
            height: 7rpx;
            width: 60%;
            background: linear-gradient(90deg, #ff7b6d 0%, #ff9d76 100%);
            border-radius: 999rpx;
          }
        }
      }

      /* 朋友圈预览：头像、文案和小图宫格 */
      .preview-moments {
        width: 100%;
        flex: 1;
        display: flex;
        align-items: stretch;
        justify-content: center;

        .moments-feed-item {
          display: flex;
          align-items: flex-start;
          gap: 7rpx;
          width: 100%;
          min-height: 72rpx;
          padding: 4rpx 5rpx 5rpx;
          box-sizing: border-box;
          border-radius: 10rpx;
          background: linear-gradient(180deg, rgba(255, 255, 255, 0.72) 0%, rgba(235, 244, 255, 0.62) 100%);
          box-shadow: inset 0 0 0 1rpx rgba(52, 117, 245, 0.06);
        }

        .moments-avatar {
          width: 24rpx;
          height: 24rpx;
          border-radius: 7rpx;
          background:
            radial-gradient(circle at 35% 32%, rgba(255,255,255,0.9) 0 18%, transparent 19%),
            linear-gradient(135deg, #57c7ff 0%, #3475f5 58%, #7d8cff 100%);
          flex-shrink: 0;
          box-shadow: 0 3rpx 8rpx rgba(52, 117, 245, 0.22);
        }

        .moments-content {
          flex: 1;
          min-width: 0;
          display: flex;
          flex-direction: column;
          gap: 5rpx;
        }

        .moments-name {
          width: 50%;
          height: 8rpx;
          border-radius: 999rpx;
          background: linear-gradient(90deg, #315d9f 0%, #5b84c5 100%);
        }

        .moments-text {
          width: 66%;
          height: 6rpx;
          border-radius: 999rpx;
          background: linear-gradient(90deg, rgba(49, 93, 159, 0.20) 0%, rgba(52, 117, 245, 0.07) 100%);
        }

        .moments-text--long {
          width: 88%;
        }

        .moments-photo-row {
          display: flex;
          gap: 5rpx;
          margin-top: 2rpx;
        }

        .moments-photo {
          width: 23rpx;
          height: 23rpx;
          border-radius: 6rpx;
          background: linear-gradient(135deg, #9ee7ff 0%, #5bb8ff 48%, #6d8cff 100%);
          box-shadow: 0 2rpx 5rpx rgba(52, 117, 245, 0.14);

          &:nth-child(2) {
            background: linear-gradient(135deg, #c9f4dc 0%, #65d7a0 48%, #4facfe 100%);
          }

          &:nth-child(3) {
            background: linear-gradient(135deg, #d7d8ff 0%, #8b8dff 45%, #57c7ff 100%);
          }
        }

        .moments-footer-line {
          margin-top: 0;
          display: flex;
          align-items: center;
          justify-content: space-between;
          width: 94%;
        }

        .moments-time {
          width: 28rpx;
          height: 5rpx;
          border-radius: 999rpx;
          background: rgba(49, 93, 159, 0.18);
        }

        .moments-more-dot {
          width: 17rpx;
          height: 8rpx;
          border-radius: 999rpx;
          background:
            radial-gradient(circle at 5rpx 50%, #8aa6d4 0 2rpx, transparent 2.5rpx),
            radial-gradient(circle at 12rpx 50%, #8aa6d4 0 2rpx, transparent 2.5rpx),
            rgba(52, 117, 245, 0.08);
        }
      }

      /* 商城三列预览：3 列 x2 行 蓝色方块 */
      // .preview-scatter {
      //   width: 100%;
      //   height: 100%;

      //   .scatter-grid {
      //     display: grid;
      //     grid-template-columns: repeat(3, 1fr);
      //     grid-template-rows: repeat(2, 1fr);
      //     gap: 6rpx;
      //     width: 100%;
      //     height: 100%;

      //     .scatter-item {
      //       background: linear-gradient(135deg, #66b5d4 0%, #92d8e8 100%);
      //       border-radius: 4rpx;
      //     }
      //   }
      // }

      .style-name-wrapper {
        width: 100%;
        padding: 12rpx 10rpx 14rpx;
        text-align: center;
        box-sizing: border-box;
        display: flex;
        flex-direction: column;
        gap: 4rpx;

        .style-name {
          font-size: 22rpx;
          color: #1f2937;
          font-weight: 600;
        }

        .style-tip {
          font-size: 18rpx;
          color: #98a2b3;
          line-height: 1.3;
        }
      }

      .check-icon {
        position: absolute;
        top: 10rpx;
        right: 10rpx;
        width: 30rpx;
        height: 30rpx;
        background: linear-gradient(135deg, #3b82f6 0%, #60a5fa 100%);
        border-radius: 50%;
        display: flex;
        align-items: center;
        justify-content: center;
        opacity: 0;
        transform: scale(0);
        transition: all 0.3s ease;
        z-index: 10;
      }
    }

    &.large-screen {
      .style-card {
        width: calc((100% - 28rpx) / 3);
      }
    }
  }
}

.contact-sheet {
  background: #fff;
  padding: 20rpx 0 0 0;
}

.contact-qrcode {
  padding: 20rpx 30rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.contact-qrcode-img {
  width: 420rpx;
  height: 420rpx;
  background: #f6f6f6;
  border-radius: 20rpx;
}

.contact-qrcode-tip {
  margin-top: 16rpx;
  color: #888;
  font-size: 24rpx;
}

.contact-row {
  display: flex;
  align-items: center;
  padding: 24rpx 30rpx;
  border-top: 1rpx solid #f0f0f0;
  gap: 18rpx;
}

.contact-label {
  width: 110rpx;
  color: #666;
  font-size: 26rpx;
}

.contact-value {
  flex: 1;
  min-width: 0;
  color: #333;
  font-size: 28rpx;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.contact-action {
  color: #2d8cf0;
  font-size: 26rpx;
  padding: 10rpx 14rpx;
  border-radius: 12rpx;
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
  font-size: 26rpx;
}

.contact-cancel {
  margin-top: 16rpx;
  background: #fff;
  padding: 26rpx 30rpx;
  text-align: center;
  color: #333;
  font-size: 30rpx;
  border-top: 12rpx solid #f5f5f5;
}

/* 分类 */
.categories {
  flex: 1;
  min-height: 400rpx;
  display: flex;
  flex-direction: column;
}

/* 滚动分页加载更多 */
.loading-container {
  padding: 40rpx 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #999;

  .loading-text {
    margin-top: 20rpx;
    font-size: 24rpx;
    color: #999;
  }
}

.no-more-container {
  padding: 40rpx 0;
  text-align: center;

  .no-more-text {
    font-size: 24rpx;
    color: #999;
  }
}

.shop-empty-container {
  min-height: 360rpx;
  padding: 100rpx 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 18rpx;
}

.shop-empty-text {
  font-size: 28rpx;
  color: #999;
}

.empty-container {
  padding: 100rpx 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;

  .empty-image {
    width: 200rpx;
    height: 200rpx;
    margin-bottom: 40rpx;
    opacity: 0.6;
  }

  .empty-text {
    font-size: 28rpx;
    color: #999;
  }
}

/* 搜索按钮样式 */
.search-btn {
  cursor: pointer;
  transition: all 0.2s ease;
}

.search-btn-hover {
  background-color: rgba(255, 255, 255, 0.5) !important;
  transform: scale(0.95);
}

.scroll-view-container {
  flex: 1;
  height: 100vh;
  /* mp-weixin 下 scroll-view 会绘制不透明背景并盖在 .shop-page 之上，
     .shop-content 顶部圆角缺口露出的正是本层（而非 .shop-page），
     故需在此填皮肤页面底色，否则圆角处仍露白；无皮肤回退 #fff 不变。 */
  background-color: var(--skin-page-bg, #fff);

  /* 隐藏滚动条，以下CSS在H5端生效 */
  ::v-deep ::-webkit-scrollbar {
    display: none !important;
    width: 0 !important;
    height: 0 !important;
    background: transparent !important;
  }

  /* 针对Firefox */
  scrollbar-width: none;
}

.album-locked-overlay {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  top: 0;
  background: rgba(255, 255, 255, 0.98);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 99;

  .locked-content {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 24rpx;

    .locked-text {
      font-size: 30rpx;
      color: #999;
      margin-bottom: 10rpx;
    }
  }
}

.modal-content {
  padding: 20rpx 30rpx;
}

/* 页面级全屏分享遮罩：覆盖整页（含状态栏），避免被 scroll-view 裁剪 */
.page-share-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  width: 100vw;
  height: 100vh;
  min-width: 100vw;
  min-height: 100vh;
  background: rgba(0, 0, 0, 0.5);
  z-index: 999999;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-end;
}

.page-share-preview {
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
  bottom: 520rpx;
  width: 520rpx;
  background-color: #fff;
  border-radius: 20rpx;
  padding: 24rpx;
  box-shadow: 0 12rpx 28rpx rgba(0, 0, 0, 0.12);
  pointer-events: none;
}

.page-share-preview-header {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 16rpx;
}

.page-share-app-icon {
  width: 32rpx;
  height: 32rpx;
}

.page-share-app-name {
  font-size: 24rpx;
  color: #333;
  font-weight: 600;
}

.page-share-preview-title {
  font-size: 26rpx;
  color: #111;
  line-height: 1.4;
  margin-bottom: 16rpx;
}

.page-share-preview-image {
  width: 100%;
  height: 300rpx;
  border-radius: 16rpx;
  background-color: #f6f6f6;
  margin-bottom: 12rpx;
}

.page-share-preview-price {
  font-size: 30rpx;
  color: #e64340;
  font-weight: bold;
  margin-top: 16rpx;
}

.page-share-content {
  padding: 40rpx 0 0;
  background-color: #fff;
  position: relative;
  width: 100%;
  border-radius: 24rpx 24rpx 0 0;
}

.page-share-title {
  text-align: center;
  font-size: 32rpx;
  font-weight: bold;
  margin-bottom: 40rpx;
}

.page-share-options {
  display: flex;
  justify-content: space-around;
  padding: 0 24rpx 30rpx;
  flex-wrap: nowrap;
}

.page-share-option {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16rpx;
  padding: 0;
  margin: 0;
  background: transparent;
  border: none;
  line-height: inherit;
}

.page-share-option::after {
  border: none;
}

.page-share-icon {
  width: 64rpx;
  height: 64rpx;
}

.page-share-text {
  font-size: 24rpx;
  color: #333;
}

.page-share-cancel {
  margin: 18rpx 24rpx 0;
  background-color: #fff;
  border-radius: 16rpx;
  border: 1rpx solid #f0f0f0;
  text-align: center;
  padding: 24rpx 0;
  font-size: 30rpx;
  color: #333;
}

.page-share-content .safe-area-inset-bottom {
  padding-bottom: constant(safe-area-inset-bottom);
  padding-bottom: env(safe-area-inset-bottom);
}

/* 页面级内容视频播放遮罩：覆盖整页（含导航栏、底部栏） */
.decorate-video-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  width: 100vw;
  height: 100vh;
  background: rgba(0, 0, 0, 0.92);
  z-index: 999999;
  display: flex;
  align-items: center;
  justify-content: center;
}
.decorate-video-overlay-player {
  width: 100%;
  height: 70vh;
}
.decorate-video-overlay--pending {
  background: #fff;
}
.decorate-video-loading-cover {
  position: absolute;
  top: 15vh;
  left: 0;
  width: 100%;
  height: 70vh;
  background: #fff;
  text-align: center;
}
.decorate-video-loading-message {
  position: absolute;
  top: 32vh;
  left: 10%;
  width: 80%;
  line-height: 60rpx;
  color: #666;
  font-size: 26rpx;
}
.decorate-video-loading-hint {
  position: absolute;
  top: 18vh;
  left: 10%;
  width: 80%;
  line-height: 60rpx;
  background: rgba(255, 255, 255, 0.94);
  color: #666;
  text-align: center;
  font-size: 24rpx;
}
.decorate-video-overlay--pending .decorate-video-overlay-close {
  color: #666;
  background: #f5f5f5;
}
.decorate-video-overlay-close {
  position: absolute;
  top: calc(env(safe-area-inset-top) + 40rpx);
  right: 40rpx;
  width: 64rpx;
  height: 64rpx;
  line-height: 58rpx;
  text-align: center;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.2);
  color: #ffffff;
  font-size: 44rpx;
}

/* 页面级全屏海报遮罩：覆盖整页（含状态栏、底部栏） */
.page-poster-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  width: 100vw;
  height: 100vh;
  min-width: 100vw;
  min-height: 100vh;
  background: rgba(0, 0, 0, 0.5);
  z-index: 999999;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}

.page-poster-content {
  width: 580rpx;
  max-width: 580rpx;
}

.page-poster-content .poster-root {
  background-color: #fefefe;
  border-radius: 24rpx;
  overflow: hidden;
  box-shadow: 0 12rpx 28rpx rgba(0, 0, 0, 0.15);
  position: relative;
}

.page-poster-content .poster-top-bg {
  width: 100%;
  height: 320rpx;
  background-color: #e9e9e9;
}

.page-poster-content .poster-top-overlay {
  position: absolute;
  left: 0;
  right: 0;
  top: 0;
  height: 320rpx;
  padding: 24rpx;
  display: flex;
  align-items: flex-end;
  background: linear-gradient(to bottom,
      rgba(0, 0, 0, 0.05),
      rgba(0, 0, 0, 0.45));
}

.page-poster-content .poster-user-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-block: 84rpx;
  margin-left: 20rpx;
}

.page-poster-content .poster-user-avatar {
  width: 76rpx;
  height: 76rpx;
  border-radius: 50%;
  border: 4rpx solid rgba(255, 255, 255, 0.8);
  background-color: #fff;
}

.page-poster-content .poster-user-meta {
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}

.page-poster-content .poster-user-name-line {
  display: flex;
  align-items: center;
  gap: 10rpx;
}

.page-poster-content .poster-user-name {
  color: #fff;
  font-size: 30rpx;
  font-weight: 600;
}

.page-poster-content .poster-user-tag {
  color: rgba(231, 138, 15, 0.85);
  font-size: 22rpx;
}

.page-poster-content .poster-card {
  background-color: #fefefe;
  padding: 20rpx 20rpx 30rpx;
  margin-top: -84rpx;
  border-radius: 24rpx 24rpx 0 0;
  position: relative;
  z-index: 1;
  margin-left: 40rpx;
  margin-right: 40rpx;
  /* 字体与 canvas 分享封面（shareCover.js CARD_FONT_FAMILY）保持一致 */
  font-family: "DIN Alternate", "sans-serif-condensed", sans-serif;
  box-shadow: 0 4px 8px 0 rgba(0, 0, 0, 0.2), 0 6px 20px 0 rgba(0, 0, 0, 0.19);
}

.page-poster-content .poster-stats-row {
  display: flex;
  align-items: center;
  gap: 20rpx;
  padding: 8rpx 6rpx 18rpx;
}

.page-poster-content .poster-stat {
  display: flex;
  align-items: center;
  gap: 8rpx;
}

.page-poster-content .poster-stat-num {
  font-size: 34rpx;
  line-height: 34rpx;
  font-weight: 700;
  color: #111;
}

.page-poster-content .poster-stat-label {
  font-size: 22rpx;
  line-height: 34rpx;
  color: #777;
}

.page-poster-content .poster-stat-divider {
  width: 1rpx;
  height: 28rpx;
  background-color: #e5e5e5;
}

.page-poster-content .poster-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 30rpx;
}

.page-poster-content .poster-grid-item {
  width: 100%;
}

.page-poster-content .poster-grid-img-wrap {
  width: 100%;
  aspect-ratio: 1 / 1;
  overflow: hidden;
  border-radius: 18rpx;
  background-color: #f6f6f6;
}

.page-poster-content .poster-grid-image {
  width: 100%;
  height: 100%;
}

.page-poster-content .poster-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 24rpx 20rpx 30rpx;
  padding-bottom: calc(30rpx + constant(safe-area-inset-bottom));
  padding-bottom: calc(30rpx + env(safe-area-inset-bottom));
  gap: 20rpx;
}

.page-poster-content .poster-footer-left {
  display: flex;
  align-items: flex-start;
  gap: 8rpx;
  flex: 1;
}

.page-poster-content .poster-quote {
  font-size: 32rpx;
  color: #999;
  line-height: 1;
}

.page-poster-content .poster-footer-text {
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}

.page-poster-content .poster-footer-title {
  font-size: 26rpx;
  color: #333;
  font-weight: 500;
}

.page-poster-content .poster-footer-sub {
  font-size: 22rpx;
  color: #999;
}

.page-poster-content .poster-footer-right {
  flex-shrink: 0;
}

.page-poster-content .poster-qrcode-wrap {
  position: relative;
  width: 150rpx;
  height: 150rpx;
}

.page-poster-content .poster-qrcode {
  width: 100%;
  height: 100%;
  background-color: #fff;
}

/* 需求11.1-21：二维码缺失时的空态（与 .poster-qrcode 同尺寸，文案居中换行显示） */
.page-poster-content .poster-qrcode-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background-color: #f5f5f5;
  border-radius: 8rpx;
  text-align: center;
}

.page-poster-content .poster-qrcode-placeholder text {
  padding: 0 8rpx;
  font-size: 20rpx;
  line-height: 1.4;
  color: #999;
}

.page-poster-content .poster-qrcode-badge {
  position: absolute;
  bottom: -8rpx;
  right: -8rpx;
  width: 44rpx;
  height: 44rpx;
  border-radius: 50%;
  background-color: #07c160;
  display: flex;
  align-items: center;
  justify-content: center;
}

.page-poster-save-btn {
  margin-top: 40rpx;
  width: 400rpx;
  height: 88rpx;
  line-height: 88rpx;
  text-align: center;
  background-color: #3576f5;
  color: #fff;
  font-size: 32rpx;
  font-weight: 600;
  border-radius: 44rpx;
  box-shadow: 0 8rpx 24rpx rgba(53, 118, 245, 0.35);
}

/* 页面级「去朋友圈分享」弹窗（按设计图） */
.page-moments-guide-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  width: 100vw;
  height: 100vh;
  background: rgba(0, 0, 0, 0.5);
  z-index: 999999;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40rpx;
  box-sizing: border-box;
}

.page-moments-guide-box {
  background: #fff;
  padding: 40rpx 36rpx;
  border-radius: 24rpx;
  width: 100%;
  max-width: 600rpx;
}

.page-moments-guide-title {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
  text-align: center;
  margin-bottom: 32rpx;
}

.page-moments-guide-status {
  margin-bottom: 30rpx;
}

.page-moments-guide-item {
  display: flex;
  align-items: center;
  padding: 16rpx 0;
}

.page-moments-guide-check {
  font-size: 36rpx;
  margin-right: 16rpx;
}

.page-moments-guide-text {
  font-size: 30rpx;
  color: #333;
}

.page-moments-guide-preview-wrap {
  margin-bottom: 24rpx;
}

.page-moments-guide-preview-inner {
  background: #f5f5f5;
  border-radius: 16rpx;
  padding: 24rpx;
  position: relative;
}

.page-moments-guide-preview-header {
  display: flex;
  align-items: center;
  margin-bottom: 12rpx;
}

.page-moments-guide-preview-icon {
  width: 40rpx;
  height: 40rpx;
  margin-right: 12rpx;
}

.page-moments-guide-preview-hint {
  font-size: 24rpx;
  color: #999;
}

.page-moments-guide-preview-tip {
  font-size: 22rpx;
  color: #999;
  margin-bottom: 16rpx;
}

.page-moments-guide-preview-images {
  display: flex;
  flex-wrap: wrap;
  gap: 8rpx;
  margin-bottom: 16rpx;
}

.page-moments-guide-preview-img {
  width: 120rpx;
  height: 120rpx;
  border-radius: 8rpx;
}

.page-moments-guide-preview-more {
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

.page-moments-guide-close-hint {
  background: rgba(0, 0, 0, 0.5);
  border-radius: 8rpx;
  padding: 12rpx 16rpx;
}

.page-moments-guide-close-text {
  font-size: 22rpx;
  color: #fff;
}

.page-moments-guide-actions {
  display: flex;
  gap: 24rpx;
  margin-top: 10rpx;
}

.page-moments-guide-btn {
  flex: 1;
  text-align: center;
  padding: 20rpx 0;
  border-radius: 12rpx;
  font-size: 28rpx;
}

.page-moments-guide-btn.secondary {
  background: #f5f5f5;
  color: #666;
}

.page-moments-guide-btn.primary {
  background: #07c160;
  color: #fff;
}

/* 装修配置未就绪：全屏居中加载提示 */
.decorate-config-placeholder {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 5;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f6f8;
}

.decorate-config-loading-text {
  font-size: 28rpx;
  color: #999999;
}

.decorate-preview-mask {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 10000;
  background: transparent;
}

.decorate-preview-tip {
  position: fixed;
  left: 50%;
  bottom: calc(180rpx + env(safe-area-inset-bottom));
  transform: translateX(-50%);
  z-index: 10001;
  padding: 18rpx 28rpx;
  border-radius: 14rpx;
  background: rgba(20, 30, 40, 0.9);
  color: #fff;
  font-size: 28rpx;
  font-weight: 600;
  box-shadow: 0 10rpx 24rpx rgba(0, 0, 0, 0.18);
}

.mall-fixed-bottombar {
  position: fixed;
  /* 必须低于 uni-popup 内部写死的 z-index:99，否则底部弹层（排序/自定义排序/刷新指定位置）
     会被本栏压住，表现为弹层选项点了没反应、列表区域看不到。同时需高于普通列表内容（<10）。 */
  z-index: 90;
  bottom: 60rpx;
  left: 0;
  right: 0;
  width: auto;
  display: flex;
  flex-direction: column;
  gap: 20rpx;
  padding: 0 30rpx;
  background: transparent;
  box-sizing: border-box;
}

.mall-fixed-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20rpx;
}

.mall-fixed-left {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.mall-fixed-primary,
.mall-fixed-batch {
  width: auto;
  height: 80rpx;
  border-radius: 100vh;
  background-color: #3475f5;
  color: #fff;
  font-size: 24rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0 18rpx;
  box-shadow: 0 2px 5px rgba(0, 0, 0, 0.2);
  white-space: nowrap;
  box-sizing: border-box;
}

.mall-fixed-primary.category-outline {
  background-color: #fff;
  color: #3475f5;
  border: 2rpx solid #3475f5;
  box-shadow: none;
}

.mall-fixed-right {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 20rpx;
  flex-shrink: 0;
}

.mall-fixed-icon {
  width: 80rpx;
  height: 80rpx;
  border-radius: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 2px 5px rgba(0, 0, 0, 0.2);
  background-color: #3475f5;
  overflow: hidden;
}

.bill-entry-text {
  font-size: 22rpx;
  color: #fff;
  font-weight: 600;
  line-height: 1.2;
}
.bill-entry-btn {
  min-width: 88rpx;
  padding: 0 12rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}
.bill-entry-fixed {
  background: #3475f5 !important;
  min-width: 72rpx;
  padding: 0 8rpx;
}
.mall-fixed-icon.light {
  background-color: #fff;
}

.mall-fixed-icon image {
  width: 36rpx !important;
  height: 36rpx !important;
  display: block;
  flex: 0 0 36rpx;
}

.float-action-icon-img,
.float-cart-icon-img {
  width: 36rpx !important;
  height: 36rpx !important;
  max-width: 36rpx !important;
  max-height: 36rpx !important;
  display: block;
  flex: 0 0 36rpx;
}

/* 需求9（口径纠正）：搜图没结果/失败时留在店铺页的提示条。
   配色沿用商品列表 .image-search-notice 的既有视觉（同一底色/圆角/字号），不引入第三套配色。
   本页搜索条在自定义 navbar 内，提示条固定贴在 navbar 下方（不改 navbar 结构）。 */
.image-search-tip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 14rpx 20rpx;
  border-radius: 16rpx;
  background: rgba(53, 118, 245, 0.08);
}

.image-search-tip--floating {
  position: fixed;
  left: 20rpx;
  right: 20rpx;
  z-index: 40;
  box-shadow: 0 8rpx 24rpx rgba(31, 45, 61, 0.08);
}

.image-search-tip__text {
  flex: 1;
  font-size: 24rpx;
  color: #3576f5;
}

.image-search-tip__close {
  flex-shrink: 0;
  font-size: 24rpx;
  font-weight: 600;
  color: #2462d8;
}
.mall-fixed-bottombar--two {
  bottom: 0;
  padding: 0 12rpx env(safe-area-inset-bottom);
  background: #fff;
  border-top: 1rpx solid #e7e9ec;
  .mall-fixed-row { gap: 6rpx; height: 90rpx; }
  .mall-fixed-left { gap: 0; }
  .mall-fixed-primary, .mall-fixed-batch { flex: 1; height: 80rpx; padding: 0 4rpx; background: transparent; color: var(--skin-tabbar-text, #333); border: 0; border-radius: 0; box-shadow: none; font-size: 24rpx; }
  .mall-fixed-primary.category-outline { color: #427aab; border: 0; background: transparent; }
  .mall-fixed-right { gap: 0; }
  .mall-fixed-icon { width: 58rpx; height: 80rpx; border-radius: 0; background: transparent; box-shadow: none; color: #64748b; }
  .mall-fixed-icon.light { background: transparent; }
}

/* 商品排序弹窗使用独立的 .sort-popup 结构（见 .shop-page 内 .sort-popup 区块），不再复用 .style-popup */

/* 开屏海报（页面根节点渲染，z-index 高于底部固定操作栏 1200） */
.splash-poster-mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 9999;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}
.splash-poster-mask--fullscreen {
  background: #000;
}
.splash-poster-mask--center {
  background: rgba(0, 0, 0, 0.6);
}
.splash-swiper {
  display: block;
}
.splash-swiper--fullscreen {
  width: 100%;
  height: 100%;
}
.splash-swiper--center {
  width: 100%;
  height: 760rpx;
  overflow: hidden;
}
.splash-image {
  display: block;
}
.splash-image--fullscreen {
  width: 100%;
  height: 100%;
}
.splash-image--center {
  width: 100%;
  height: 760rpx;
}
/* 中间样式白色卡片：图片铺满卡片边缘（不留白边），底部按钮悬浮于图片之上 */
.splash-card {
  position: relative;
  width: 640rpx;
  box-sizing: border-box;
  background: #fff;
  border-radius: 24rpx;
  overflow: hidden;
}
/* 关闭按钮：中间样式为卡片下方居中的圆形按钮 */
.splash-close {
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.28);
}
.splash-close--center {
  width: 72rpx;
  height: 72rpx;
  margin-top: 48rpx;
  border: 2rpx solid rgba(255, 255, 255, 0.85);
}
/* 行动按钮（buttonText）：不填则不显示 */
.splash-action-btn {
  background: rgba(255, 255, 255, 0.92);
  color: #1a1a1a;
  font-size: 32rpx;
  font-weight: 600;
  border-radius: 16rpx;
  text-align: center;
}
/* 全屏：与中间样式按钮等宽（400rpx）的底部居中按钮 */
.splash-action-btn--fullscreen {
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
  bottom: 200rpx;
  width: 400rpx;
  height: 88rpx;
  line-height: 88rpx;
  border-radius: 16rpx;
  box-shadow: 0 8rpx 24rpx rgba(0, 0, 0, 0.2);
}
/* 中间：悬浮在卡片图片底部的宽按钮 */
.splash-action-btn--center {
  position: absolute;
  left: 120rpx;
  right: 120rpx;
  bottom: 40rpx;
  height: 84rpx;
  line-height: 84rpx;
}

</style>
