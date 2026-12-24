<template>
	<view class="group-list" :class="[{ 'is-self': isOwnerView }, { 'group-list--list': isListStyle }]">
		<!-- 视频/图集 tab：公共网格版式（播放/转发/加购），其余 tab 走原列表版式 -->
		<ProductMediaGrid v-if="isMediaGridMode && dynamicList.length" :list="dynamicList" :mode="mediaTab"
			@cart-tap="onAddToCart" @share-tap="handleQuickShare"></ProductMediaGrid>
		<template v-else-if="dynamicList.length || (!hidePinnedSection && pinnedProducts.length)">
			<!-- 核心：隐藏截帧容器（移出屏幕，看不见） -->
			<view style="position:fixed;top:-9999rpx;left:-9999rpx;width:0;height:0;overflow:hidden;">
				<video id="captureVideo" ref="captureVideo" style="width:0;height:0;" :src="tempVideoSrc" muted
					:autoplay="false"></video>
				<canvas type="2d" id="captureCanvas" canvas-id="captureCanvas"
					style="width:600px;height:600px;"></canvas>
			</view>
			<view v-for="(group, groupIndex) in displayList" :key="groupIndex" class="group"
				:id="'prod-' + getProductNavigationId(group)"
				:class="{ 'group--moments': isMomentsStyle, 'group--list': isListStyle }">
				<!-- 复用店铺分组版式：拼格行中的商品各自勾选，独立商品在行首勾选。 -->
				<view v-if="cleanupMode && !isListStylePhotoGroup(group) && !isListStyleHorizontalSingleImageGroup(group)"
					class="cleanup-product-selection" @tap.stop="$emit('cleanup-select', group)">
					<u-icon :name="isCleanupSelected(group) ? 'checkmark-circle-fill' : 'checkmark-circle'" size="36"
						:color="isCleanupSelected(group) ? '#5B86E5' : '#bbbbbb'"></u-icon>
					<text>{{ group.cleanupFileCount || 0 }} 个文件 · {{ group.cleanupSizeDisplay || '0B' }}</text>
					<text v-if="group.deleted == 1" class="cleanup-product-deleted">已删除商品</text>
				</view>
				<view v-if="isMomentsStyle" class="moments-item"
					:class="{ 'moments-item--visitor': !isOwnerView }"
					:data-product-index="groupIndex" :data-product-id="getProductNavigationId(group)"
					@tap="handleProductDetailTap">
					<view class="moments-main">
						<image class="moments-avatar" :src="getMomentsAvatar(group)" mode="aspectFill"></image>
						<view class="moments-content">
							<view class="moments-header">
								<view class="moments-name-row">
									<view class="moments-name-main">
										<text class="moments-name">{{ getMomentsName(group) }}</text>
										<image v-if="shouldShowMomentsVip(group)" class="moments-vip-badge"
											:src="getMomentsVipIcon(group)" mode="aspectFit"></image>
									</view>
									<view class="moments-more-dot" @tap.stop>
										<u-icon name="more-dot-fill" size="32" color="#989da7"></u-icon>
									</view>
								</view>
								<view class="moments-meta-row">
									<view class="moments-meta-pill">
										<text>{{ formatMomentsTime(group) }}</text>
									</view>
									<view v-if="canOpenTimelineLocator(group)" class="moments-meta-pill moments-meta-pill--timeline"
										@tap.stop="openTimelineLocator(group)">
										<u-icon name="map" size="28" color="#7d8491" style="pointer-events: none;"></u-icon>
									</view>
									<view v-if="showLocationEntry && getMomentsLocationText(group)" class="moments-meta-pill moments-meta-pill--location">
										<u-icon name="map" size="30" color="#7d8491"></u-icon>
										<text>{{ getMomentsLocationText(group) }}</text>
									</view>
								</view>
							</view>
							<view v-if="getMomentsIntroText(group)" class="moments-text"
								@longpress.stop="copyText(getMomentsIntroText(group))">
								<MarketingSeckillBadge v-if="shopSeckillPrefixEnabled" :product="group" :activities="marketingActivities" :prices="marketingPrices" blink @select="$emit('marketing-select',$event)"/><text class="moments-intro">{{ getMomentsDisplayText(group) }}</text>
								<text v-if="shouldTruncateMomentsText(group)" class="moments-expand-btn"
									@tap.stop="toggleMomentsText(group)">{{ isMomentsTextExpanded(group) ? '收起' : '... 展开' }}</text>
							</view>
							<view v-if="getProductMediaCards(group).length" class="moments-media"
								:class="{ 'moments-media--without-copy': !hasMomentsCopy(group) }">
								<ImageCardComponent :dataList="getProductMediaCards(group)" variant="moments"
									@preview="previewProductMedia(group)"></ImageCardComponent>
								<view v-if="isProductOffShelf(group)" class="product-off-shelf product-off-shelf--moments">已下架</view>
							</view>
							<view v-if="marketingFlash(group)" @tap.stop><MarketingFlashRibbon :flash="marketingFlash(group)" countdown-only/></view>
							<view v-if="marketingHasPrice(group)" class="moments-commerce-card"
								:data-product-index="groupIndex" :data-product-id="getProductNavigationId(group)"
								@tap.stop="handleProductDetailTap">
								<view class="moments-commerce-price">
									<text class="moments-price-symbol">¥</text>
									<text class="moments-price-value">{{ marketingDisplayPrice(group,getMomentsPriceValue(group)) }}</text>
								</view>
								<view class="moments-buy-pill" @tap.stop="onBuy(group)">
								<view class="moments-buy-icon">
									<u-icon name="shopping-cart" size="30" color="#2f80ed"></u-icon>
									</view>
									<view class="moments-buy-text">
										<text>购买</text>
									</view>
								</view>
							</view>
							<ProductMarketingLabels :show-seckill="!shopSeckillPrefixEnabled" :activities="marketingActivities" :prices="marketingPrices" :product="group" @select="$emit('marketing-select',$event)" />
							<ProductAttributePanel :rows="getProductAttributeRows(group)"
								:price-rows="isOwnerView ? getOwnerPriceGroupRows(group) : []" variant="moments"
								:collapsible="false" :show-header="false"
								@copy="copyAttributeValue"></ProductAttributePanel>
							<view class="moments-footer"
								:class="{ 'moments-footer--owner': isOwnerView, 'moments-footer--visitor': !isOwnerView }">
								<view class="moments-actions-left"
									:class="{ 'moments-actions-left--owner': isOwnerView, 'moments-actions-left--visitor': !isOwnerView }">
								<template v-if="!isOwnerView">
									<view class="moments-toolbar-action" @tap.stop="handleQuickShare(group)">
										<view class="moments-toolbar-icon">
											<image src="https://qaw.wwyxc.xyz/api/files/images/public/wx.png"
												class="moments-toolbar-icon-image" mode="aspectFit"></image>
										</view>
										<text>分享</text>
									</view>
									<view class="moments-toolbar-action" @tap.stop="handleContactShop">
										<view class="moments-toolbar-icon">
											<image src="https://qaw.wwyxc.xyz/api/files/images/public/book.png"
												class="moments-toolbar-icon-image moments-toolbar-icon-image--contact"
												mode="aspectFit"></image>
										</view>
										<text>聊一聊</text>
									</view>
									<view class="moments-toolbar-action" @tap.stop="handleDownload(group)">
										<view class="moments-toolbar-icon">
											<image src="https://qaw.wwyxc.xyz/api/files/images/public/down.png"
												class="moments-toolbar-icon-image moments-toolbar-icon-image--download"
												mode="aspectFit"></image>
										</view>
										<text>下载</text>
									</view>
								</template>
									<template v-else>
									<view class="moments-toolbar-action moments-toolbar-action--owner"
										@tap.stop="handleUpdate(group)">
											<u-icon name="edit-pen" size="32" color="#1f2329"></u-icon>
											<text>编辑</text>
										</view>
									<view class="moments-toolbar-action moments-toolbar-action--owner"
										@tap.stop="handleDelete(group)">
											<u-icon name="minus-circle" size="32" color="#1f2329"></u-icon>
											<text>删除</text>
										</view>
									<view class="moments-toolbar-action moments-toolbar-action--owner"
										@tap.stop="handleSticky(group)">
											<u-icon name="arrow-upward" size="32" color="#1f2329"></u-icon>
											<text>{{group.isPinned==1?'取顶':'置顶'}}</text>
										</view>
									<view v-if="group.status==1" class="moments-toolbar-action moments-toolbar-action--owner"
										@tap.stop="handleTakeOff(group)">
											<u-icon name="download" size="32" color="#1f2329"></u-icon>
											<text>下架</text>
										</view>
									<view v-if="group.status==2" class="moments-toolbar-action moments-toolbar-action--owner"
										@tap.stop="handleTakeOn(group)">
											<u-icon name="arrow-upward" size="32" color="#1f2329"></u-icon>
											<text>上架</text>
										</view>
									<view class="moments-toolbar-action moments-toolbar-action--owner"
										@tap.stop="handleDownload(group)">
											<u-icon name="download" size="32" color="#1f2329"></u-icon>
											<text>下载</text>
										</view>
										<text v-if="formatMomentsShareTime(group)" class="moments-owner-share-time">
											{{ formatMomentsShareTime(group) }}
										</text>
									</template>
								</view>
							<view v-if="!isOwnerView" class="moments-visitor-right">
								<view class="moments-primary-forward"
								@tap.stop="ontRansfer(group)">
									<image src="https://qaw.wwyxc.xyz/api/files/images/public/share-green.png"
										class="moments-transfer-icon" mode="aspectFit"></image>
									<text>一键转存</text>
								</view>

								</view>
<QuickShareButton v-else variant="icon" :item="group" text="一键分享" icon-name="share"
									icon-color="#e6a21a" icon-size="28"
									wrapper-class="moments-owner-share-btn"
									wrapper-style="height:62rpx;min-width:150rpx;padding:0 22rpx;box-sizing:border-box;display:flex;align-items:center;justify-content:center;gap:8rpx;border:2rpx solid #f1d17a;border-radius:999rpx;background:#fff8df;color:#e6a21a;font-size:24rpx;font-weight:400;line-height:30rpx;flex-shrink:0;"
									@click="handleQuickShare"></QuickShareButton>
							</view>
						</view>
					</view>
				</view>
				<view v-else-if="isListStyle" class="list-style-item"
					:class="{ 'list-style-item--date-top': !isListStylePinned(group) && !isListStylePhotoGroup(group) && !isListStyleHorizontalSingleImageGroup(group) }"
					:data-product-index="groupIndex" :data-product-id="getProductNavigationId(group)"
					@tap="handleListStyleRowTap(group, $event)">
					<view class="list-style-date-col" :class="{ 'list-style-date-col--empty': !shouldShowListStyleDateLabel(group, groupIndex), 'list-style-date-col--today': getListStyleDate(group).label }">
						<template v-if="shouldShowListStyleDateLabel(group, groupIndex)">
							<view class="list-style-date-entry" @tap.stop="handleListStyleDateTap(group, groupIndex)">
								<template v-if="isListStylePinned(group)">
									<text class="list-style-pinned">置顶</text>
									<u-icon name="arrow-right" size="22" color="#7d8491"></u-icon>
								</template>
								<template v-else-if="getListStyleDate(group).label">
									<text class="list-style-date-label">{{ getListStyleDate(group).label }}</text>
									<u-icon name="arrow-right" size="22" color="#7d8491"></u-icon>
								</template>
								<template v-else>
									<view class="list-style-date-line">
										<text class="list-style-day">{{ getListStyleDate(group).day }}</text>
										<text class="list-style-month">{{ getListStyleDate(group).month }}</text>
										<u-icon name="arrow-right" size="22" color="#7d8491"></u-icon>
									</view>
								</template>
							</view>
						</template>
						<!-- <view v-if="canOpenTimelineLocator(group)" class="list-style-timeline-trigger"
							@tap.stop="openTimelineLocator(group)">
							<u-icon name="map" size="26" color="#7d8491"></u-icon>
						</view> -->
					</view>
					<view class="list-style-body"
						:class="{ 'list-style-body--date-start': shouldShowListStyleDateLabel(group, groupIndex) && !isListStylePinned(group) }">
						<view v-if="isListStylePhotoGroup(group)" class="list-style-photo-group"
							:class="{ 'list-style-photo-group--pinned': isListStylePinnedGroup(group) }">
							<view v-if="!isDateProductsOwnerView && isListStylePinnedGroup(group)">
							<scroll-view class="list-style-pinned-scroll"
								scroll-x :show-scrollbar="false" enable-flex :lower-threshold="120"
								@scrolltolower="handlePinnedScrollToLower">
								<view class="list-style-pinned-track">
									<view v-for="(media, mediaIndex) in getListStylePhotoGroupCards(group)"
										:key="mediaIndex" class="list-style-photo-cell list-style-photo-cell--pinned"
										@tap.stop="media.__loadAllCard ? handleLoadAllTap() : handleListStylePhotoTap(group, mediaIndex)">
										<view v-if="cleanupMode && getListStylePhotoGroupItem(group, mediaIndex)" class="cleanup-photo-selection">
											<u-icon :name="isCleanupSelected(getListStylePhotoGroupItem(group, mediaIndex)) ? 'checkmark-circle-fill' : 'checkmark-circle'"
												size="32" :color="isCleanupSelected(getListStylePhotoGroupItem(group, mediaIndex)) ? '#5B86E5' : '#ffffff'"></u-icon>
										</view>
										<view v-if="media.__loadAllCard" class="list-style-load-all">
											<u-icon name="grid" size="40" color="#999"></u-icon>
											<text class="list-style-load-all-text">全部商品</text>
										</view>
										<template v-else>
											<!-- 无图商品：占位同样大小的卡片，区内显示商品文案，超出省略 -->
											<view v-if="media.__textCard" class="list-style-photo-text">
												<view class="list-style-photo-text__inner"><MarketingSeckillBadge v-if="shopSeckillPrefixEnabled" :product="getListStylePhotoGroupItem(group, mediaIndex)" :activities="marketingActivities" :prices="marketingPrices" blink @select="$emit('marketing-select',$event)"/>{{ getPinnedCardText(media) }}</view>
											</view>
											<template v-else-if="media.fileType !== 'video'">
												<LoadingMediaImage :src="getMediaImageUrl(media)" :failed="!!media.imageLoadFailed" @error="handleMediaImageError(media)" @retry="retryMediaImage(media)" />
											</template>
											<view v-else class="thumb-video">
												<LoadingMediaImage :src="media.coverUrl || ''" :failed="!!media.coverLoadFailed" @error="handleVideoCoverError(media)" @retry="retryVideoCover(media)" />
												<view v-if="!media.coverLoadFailed" class="play-btn"></view>
											</view>
											<view v-if="isProductOffShelf(getListStylePhotoGroupItem(group, mediaIndex))"
												class="product-off-shelf product-off-shelf--photo">已下架</view>
										</template>
									</view>
								</view>
							</scroll-view>
							</view>
							<view v-else-if="isDateProductsOwnerView">
								<ListStyleMediaRow v-for="(media, mediaIndex) in getListStylePhotoGroupCards(group)"
									:group="getListStylePhotoGroupItem(group, mediaIndex)"
									:getters="mediaRowGetters"
									:is-owner-view="isOwnerView"
									:group-index="groupIndex"
									@detail="handleProductDetailTap"
									@preview="previewProductMedia(getListStylePhotoGroupItem(group, mediaIndex))"
									@copy="copyText"
									@delete="handleDelete"
									@download="handleDownload"
									content-padding-top="15rpx"
									@take-off="handleTakeOff"
									@take-on="handleTakeOn"
									@sticky="handleSticky"
									@refresh="handleRefresh"
									@update="handleUpdate"
									@quick-share="handleQuickShare"
									@transfer="ontRansfer"
									@buy="onBuy"><MarketingSeckillBadge slot="description-prefix" v-if="shopSeckillPrefixEnabled" :product="getListStylePhotoGroupItem(group, mediaIndex)" :activities="marketingActivities" :prices="marketingPrices" blink @select="$emit('marketing-select',$event)"/></ListStyleMediaRow>
							</view>
							<view v-else class="list-style-photo-grid">
								<view v-for="(media, mediaIndex) in getListStylePhotoGroupCards(group)"
									:key="mediaIndex" class="list-style-photo-cell"
									@tap.stop="handleListStylePhotoTap(group, mediaIndex)">
									<view v-if="cleanupMode && getListStylePhotoGroupItem(group, mediaIndex)" class="cleanup-photo-selection">
										<u-icon :name="isCleanupSelected(getListStylePhotoGroupItem(group, mediaIndex)) ? 'checkmark-circle-fill' : 'checkmark-circle'"
											size="32" :color="isCleanupSelected(getListStylePhotoGroupItem(group, mediaIndex)) ? '#5B86E5' : '#ffffff'"></u-icon>
									</view>
									<template v-if="media.fileType !== 'video'">
										<LoadingMediaImage :src="getMediaImageUrl(media)" :failed="!!media.imageLoadFailed" @error="handleMediaImageError(media)" @retry="retryMediaImage(media)" />
									</template>
									<view v-else class="thumb-video">
										<LoadingMediaImage :src="media.coverUrl || ''" :failed="!!media.coverLoadFailed" @error="handleVideoCoverError(media)" @retry="retryVideoCover(media)" />
										<view v-if="!media.coverLoadFailed" class="play-btn"></view>
									</view>
									<view v-if="isProductOffShelf(getListStylePhotoGroupItem(group, mediaIndex))"
										class="product-off-shelf product-off-shelf--photo">已下架</view>
								</view>
							</view>
						</view>

						<!-- 连续「纯图」单图商品（不带文字/属性）：一行最多 4 个，超出自动换行 -->
						<view v-else-if="isListStyleHorizontalSingleImageGroup(group)" class="horizontal-single-image-group">
							<view class="list-style-pinned-track list-style-pinned-track--wrap">
								<view v-for="(item, idx) in getListStyleHorizontalSingleImageItems(group)" :key="getListStyleDisplayKey(item, idx)"
									class="list-style-photo-cell list-style-photo-cell--pinned"
									@tap.stop="handleProductDetailTap(item)">
									<LoadingMediaImage :src="getMediaImageUrl(getProductMediaCards(item)[0])" :failed="!!(getProductMediaCards(item)[0] || {}).imageLoadFailed" @error="handleMediaImageError(getProductMediaCards(item)[0])" @retry="retryMediaImage(getProductMediaCards(item)[0])" />
									<view v-if="cleanupMode" class="cleanup-photo-selection">
										<u-icon :name="isCleanupSelected(item) ? 'checkmark-circle-fill' : 'checkmark-circle'"
											size="32" :color="isCleanupSelected(item) ? '#5B86E5' : '#ffffff'"></u-icon>
									</view>
									<view v-if="isProductOffShelf(item)" class="product-off-shelf product-off-shelf--photo">已下架</view>
									</view>
							</view>
						</view>

						<template v-else>
							<!-- 在自己视角置顶 内容用这个展示 -->
						<ListStyleMediaRow v-if="getProductMediaCards(group).length || group.mainImage"
							:group="group"
							:getters="mediaRowGetters"
							:is-owner-view="isOwnerView"
							:group-index="groupIndex"
							:title-text="getProductTitleText(group)"
							:hide-actions="cleanupMode || (!isDateProductsOwnerView && isListStyleSingleImageWithoutText(group))"
							@detail="handleProductDetailTap"
							@preview="previewProductMedia(group)"
							@copy="copyText"
							@delete="handleDelete"
							@download="handleDownload"
							@take-off="handleTakeOff"
							@take-on="handleTakeOn"
							@sticky="handleSticky"
							@refresh="handleRefresh"
							@update="handleUpdate"
							@quick-share="handleQuickShare"
							@transfer="ontRansfer"
							@buy="onBuy">
							<MarketingSeckillBadge slot="description-prefix" v-if="shopSeckillPrefixEnabled" :product="group" :activities="marketingActivities" :prices="marketingPrices" blink @select="$emit('marketing-select',$event)"/>
							<ProductMarketingLabels :show-seckill="!shopSeckillPrefixEnabled" slot="marketing" :activities="marketingActivities" :prices="marketingPrices" :product="group" @select="$emit('marketing-select',$event)" />
						</ListStyleMediaRow>
						<!-- 风格1 -->
						<view v-else class="list-style-text-row"
							:class="{ 'list-style-text-row--visitor': !isOwnerView }">
							<view v-if="isProductOffShelf(group)" class="product-off-shelf product-off-shelf--list-text">已下架</view>
							<view v-if="getListStyleTitle(group)" class="list-style-text-card" :data-product-index="groupIndex"
								:data-product-id="getProductNavigationId(group)"
								@tap.stop="handleProductDetailTap"
								@longpress.stop="copyText(group.name || group.description)">
								<view class="list-style-text-card__inner"><MarketingSeckillBadge v-if="shopSeckillPrefixEnabled" :product="group" :activities="marketingActivities" :prices="marketingPrices" blink @select="$emit('marketing-select',$event)"/>{{ getListStyleTitle(group) }}</view>
								</view>
								<ProductMarketingLabels :show-seckill="!shopSeckillPrefixEnabled" :activities="marketingActivities" :prices="marketingPrices" :product="group" @select="$emit('marketing-select',$event)" />
								<view v-if="marketingHasPrice(group)" class="list-style-price">¥{{ marketingDisplayPrice(group,getDisplayPriceText(group)) }}</view>
								<view v-if="formatListStyleShareTime(group)" class="list-style-share-time">{{ formatListStyleShareTime(group) }}</view>
								<view v-if="!cleanupMode && isOwnerView" class="list-style-owner-actions" @tap.stop>
									<text class="list-style-owner-action" @tap.stop="handleDelete(group)">删除</text>
									<text class="list-style-owner-action" @tap.stop="handleDownload(group)">下载</text>
									<text v-if="group.status == 1" class="list-style-owner-action"
										@tap.stop="handleTakeOff(group)">下架</text>
									<text v-if="group.status == 2" class="list-style-owner-action"
										@tap.stop="handleTakeOn(group)">上架</text>
									<text class="list-style-owner-action" @tap.stop="handleSticky(group)">{{ group.isPinned == 1 ? '取顶' : '置顶' }}</text>
									<text class="list-style-owner-action" @tap.stop="handleRefresh(group)">刷新</text>
									<text class="list-style-owner-action" @tap.stop="handleUpdate(group)">编辑</text>
									<view class="list-style-owner-share" @tap.stop>
										<QuickShareButton variant="button" :item="group" text="分享" button-class="save-btn"
											button-style="height: 44rpx; line-height: 40rpx; min-width: 80rpx; padding: 0 16rpx; margin: 0; border-radius: 24rpx; border: 2rpx solid #f1c453; color: #e6a21a; background: #fffaf0; font-size: 22rpx; box-sizing: border-box; flex-shrink: 0;"
											@click="handleQuickShare"></QuickShareButton>
									</view>
								</view>
							<view v-else-if="!cleanupMode" class="list-style-inline-actions">
								<view class="list-style-links">
										<text class="list-style-link" @tap.stop="handleDownload(group)">下载</text>
								</view>
								<view class="list-style-action-right">
									<view class="list-style-btn-group"
										:class="{ 'list-style-btn-group--single': !isBuyVisible(group) }">
											<view class="list-style-transfer-btn"
												:class="{ 'list-style-transfer-btn--single': !isBuyVisible(group) }"
												@tap.stop="ontRansfer(group)">一键转存</view>
											<view v-if="isBuyVisible(group)" class="list-style-buy-btn"
												@tap.stop="onBuy(group)">购买</view>
									</view>
								</view>
							</view>
						</view>

							<ProductAttributePanel :rows="getProductAttributeRows(group)"
								:price-rows="isOwnerView ? getOwnerPriceGroupRows(group) : []" variant="list"
								@copy="copyAttributeValue"></ProductAttributePanel>
						</template>
					</view>
				</view>
					<view v-else-if="isListStyleHorizontalSingleImageGroup(group)" class="horizontal-single-image-group horizontal-single-image-group--waterfall">
						<view class="group-title">{{ formatProductTime(group) }}</view>
						<view class="list-style-pinned-track list-style-pinned-track--wrap">
							<view v-for="(item, idx) in getListStyleHorizontalSingleImageItems(group)" :key="getListStyleDisplayKey(item, idx)"
								class="list-style-photo-cell list-style-photo-cell--pinned"
								@tap.stop="handleProductDetailTap(item)">
								<LoadingMediaImage :src="getMediaImageUrl(getProductMediaCards(item)[0])" :failed="!!(getProductMediaCards(item)[0] || {}).imageLoadFailed" @error="handleMediaImageError(getProductMediaCards(item)[0])" @retry="retryMediaImage(getProductMediaCards(item)[0])" />
								<view v-if="isProductOffShelf(item)" class="product-off-shelf product-off-shelf--photo">已下架</view>
								</view>
						</view>
					</view>
					<view v-else class="product-row">
					<view class="group-title">{{ formatProductTime(group) }}</view>
						<view class="product-item" :data-product-id="getProductNavigationId(group)" @tap="handleProductDetailTap">
							<ImageCardComponent :dataList="getProductMediaCards(group)"
								@preview="previewProductMedia(group)"></ImageCardComponent>
							<view v-if="isProductOffShelf(group)" class="product-off-shelf product-off-shelf--classic">已下架</view>
						<!-- <view v-else class="product-images-3">
													<view class="left">
														<image src="https://qaw.wwyxc.xyz/api/files/images/public/Noimg.png"
															mode="aspectFill">
														</image>
													</view>
												</view> -->

						<view class="product-detail-info">
							<view class="product-info-price">
								<view class="product-info">
									<view class="product-title" v-if="getProductTitleText(group)" @longpress="copyText(getProductTitleText(group))"><MarketingSeckillBadge v-if="shopSeckillPrefixEnabled" :product="group" :activities="marketingActivities" :prices="marketingPrices" blink @select="$emit('marketing-select',$event)"/>
										{{ getProductTitleText(group) }}
									</view>
								</view>
									<ProductPrice :marketing-price="marketingDisplayPrice(group,'')" :group="group" :user-id="userId" />
								</view>
								<ProductMarketingLabels :show-seckill="!shopSeckillPrefixEnabled" :activities="marketingActivities" :prices="marketingPrices" :product="group" @select="$emit('marketing-select',$event)" />
								<view class="product-actions-row">
								<ProductActions :group="group" :is-owner-view="isOwnerView" :action-more="actionMore"
									@update="handleUpdate" @delete="handleDelete" @sticky="handleSticky"
									@takeoff="handleTakeOff" @takeon="handleTakeOn" @download="handleDownload"
									@refresh="handleRefresh" @more="handleMore" />
								<view class="product-buttons" :class="{ 'single-action': isSingleAction(group) }">
									<button class="save-btn" @tap.stop="ontRansfer(group)"
										v-if="!isOwnerView">
										一键转存
									</button>
									<QuickShareButton v-else variant="button" :item="group" button-class="save-btn"
										button-style="border-radius: 32rpx  32rpx;" @click="handleQuickShare">
									</QuickShareButton>
									<button v-if="isBuyVisible(group)" class="buy-btn" @tap.stop="onBuy(group)">
										购买
									</button>
								</view>
							</view>
						</view>
						<view class="classic-attribute-row">
							<ProductAttributePanel :rows="getProductAttributeRows(group)"
								:price-rows="isOwnerView ? getOwnerPriceGroupRows(group) : []" variant="classic"
								@copy="copyAttributeValue"></ProductAttributePanel>
						</view>
					</view>
				</view>
			</view>
		</template>
		<template v-else>
			<view class="empty-container">
				<view class="empty-content">
					<view class="empty-icon">

					</view>
					<view class="empty-text">
						暂无数据
					</view>
				</view>
			</view>
			</template>

			<!-- 分享弹窗已上提到父页面 user.vue 统一控制 -->

		<canvas canvas-id="shareCanvas" class="share-hidden-canvas"></canvas>

		<!-- 规格选择对话框 -->

	</view>
</template>

<script>
import { getDisplayPriceText as resolveDisplayPriceText } from '@/utils/price.js';
import {marketingPriceText,productFlash} from "@/utils/marketingShopPrices";
import ProductMarketingLabels from "@/components/Marketing/ProductMarketingLabels.vue";
import MarketingFlashRibbon from '@/components/Marketing/MarketingFlashRibbon.vue';
import MarketingSeckillBadge from "@/components/Marketing/MarketingSeckillBadge.vue";
import ProductMediaGrid from '@/components/ProductMediaGrid/ProductMediaGrid.vue';
import { getProductInventoryDisplayText } from '@/utils/productInventoryDisplay.js';
import inventoryDisplayMixin from '@/mixins/inventoryDisplayMixin.js';
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		formatRelativeDayPrecise,
		formatRelativeTimePrecise,
		parseSpec
	} from '@/utils/validate.js'
	import {
		normalizeImageUrl,
		getVideoPosterUrl,
		getMediaType,
		parseMediaList,
		getSzwegoGridThumbUrl,
		getListThumbUrl as buildListThumbUrl
	} from '@/utils/imageUrl.js'
	import {
		isTabBarPage
	} from '@/utils/tabBar.js';
	import {
		isShareShopSession,
		getShareShopLink,
		getShareShopUserId,
		buildShareShopUrl
	} from '@/utils/shareShopSession.js';
	import {
		buildLocatorContext,
		getProductId,
		getProductOwnerId,
		formatBusinessDate,
		selectTimelineInitialProducts
	} from '@/utils/productTimeline.js';
	import SelectSpecDialog from '@/components/SelectSpecDialog/SelectSpecDialog.vue';
	import QuickShareButton from '@/components/QuickShareButton/QuickShareButton.vue';
	import ProductPrice from '@/subpages/user/components/ProductPrice/ProductPrice.vue';
	import ProductAttributePanel from '@/subpages/user/components/ProductAttributePanel/ProductAttributePanel.vue';
	import ProductActions from '@/components/ProductActions/ProductActions.vue';
	import ImageCardComponent from "@/subpages/user/components/ProductList/ImageCardComponent.vue";
	import LoadingMediaImage from './LoadingMediaImage.vue';
	import ListStyleMediaRow from '@/subpages/user/components/ProductList/ListStyleMediaRow.vue';
	import { clearProductTimelineCache } from '@/services/productTimelineService.js';
	import { batchDownloadMedia, formatDownloadLoadingTitle, resolveDownloadMediaType } from '@/utils/downloadUtil.js';
	import { isSuccessfulApiResponse, resolvePinnedState, createSingleFlight } from '@/utils/productAction.js';

	const PRODUCT_PUBLISH_TIME_FIELDS = [
		'publishedAt',
		'published_at',
		'publishedTime',
		'published_time',
		'publishTime',
		'publish_time',
		'releaseTime',
		'release_time',
		'putTime',
		'put_time',
		'createTime',
		'create_time',
		'createdAt',
		'created_at',
		'relaCreateTime',
		'rela_create_time'
	];
	// "按更新时间排序"口径下列表式日期列的分天字段（与服务端全局 updateTime 排序同源）
	const PRODUCT_UPDATE_TIME_FIELDS = [
		'updateTime',
		'update_time',
		'updatedAt',
		'updated_at'
	];
	const PRODUCT_SHARE_TIME_FIELDS = [
		'lastSharedAt',
		'last_shared_at',
		'lastShareTime',
		'last_share_time',
		'shareTime',
		'share_time'
	];

	export default {
		mixins: [inventoryDisplayMixin],
		components: {
			LoadingMediaImage,
      MarketingFlashRibbon,
    ProductMarketingLabels,
    MarketingSeckillBadge,
			SelectSpecDialog,
				QuickShareButton,
				ProductPrice,
				ProductAttributePanel,
				ProductActions,
				ImageCardComponent,
			ProductMediaGrid,
			ListStyleMediaRow
		},
		inject: {
			//reloadProductData: {},
			setShareOverlayOpen: {
				default: null
			}
		},
		props: {
    marketingActivities: { type: Array, default: () => [] },
    marketingPrices: { type: Object, default: () => ({}) },
			userId: { // 传递过来的店铺用户id
				default: null,
			},
			isMine: {
				type: Boolean,
				default: null,
			},
			//  默认关闭，仅云空间商品图片启用；店铺原有展示和操作不变。
			cleanupMode: {
				type: Boolean,
				default: false
			},
			selectedProductIds: {
				type: Array,
				default: () => []
			},
			actionMore: {
				default: false,
			},
			/**
			 * 访客按钮门控（由店铺页逐层传入）。
			 * 返回 false 表示本次点击已被登录引导或小程序跳转接管，本组件必须停止原操作。
			 */
			guestLoginGuard: {
				type: Function,
				default: null,
			},
			dynamicList: {
				default: []
			},
				pinnedProducts: {
					default: []
				},
				// 置顶列表是否还有下一页：为 false 时横向滚到底不再触发加载
				pinnedHasMore: {
					type: Boolean,
					default: true
				},
				hidePinnedSection: {
					type: Boolean,
					default: false
				},
				// 当前顶部 tab 值（all/new/video/album）：video/album 时切换为公共网格版式
				mediaTab: {
					type: String,
					default: ""
				},
				currentStyle: {
					type: String,
					default: "",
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
				showLocationEntry: {
					type: Boolean,
					default: true,
				},
				// 当前列表的排序口径。列表式的分天/排序/过滤口径全部由服务端统一：
				// created → 发布日(createTime)分天 + createTime 倒序；
				// updated → 更新日期(updateTime 的天)分天 + 全局 updateTime 倒序（sortScope=update）。
				// 本组件不再做任何本地重排；此属性还决定日期列分天字段与刷新选项的时间组限制。
				sortType: {
					type: String,
					default: "",
				},
				reloadData: {
					type: Function,
					default: () => {}
				},
			},
		onReady() {
			// 创建 video 上下文
			this.videoContext = uni.createVideoContext('myVideo', this);
		},
		data() {
			return {
				tempVideoSrc: "",
				ctx: null,


				showPlayIcon: true, // 控制图标显示/隐藏
				videoContext: null,
				currentUserId: uni.getStorageSync('id'), // 当前的用户id
				uploadsrc: uploadUrl,
				tabIndex: 0,
				searchText: "",

				// Share Data
				showSharePopup: false, // 控制分享弹窗显示
				currentShareItem: null, // 当前要分享的商品
				shareImageUrl: '', // 合成的分享图
				isGeneratingShareImage: false,
				listStyleExpandedAttrKeys: [],
				currentProduct: null, // 当前选中商品，用于规格选择对话框
				defaultVideoCoverImage: '/static/default_video_cover.jpg',
			};
		},
		watch: {
			dynamicList() {
				clearProductTimelineCache();
				this._mediaCardsCache = Object.create(null);
				this._mediaCardsByItem = typeof WeakMap === 'function' ? new WeakMap() : null;
				this._productTimeCache = typeof WeakMap === 'function' ? new WeakMap() : null;
			},
			showSharePopup: {
				handler(val) {
					// 已统一使用 ProductSharePanel 组件，不再委托父页面渲染分享遮罩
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
			isMediaGridMode() {
				return !this.cleanupMode && (this.mediaTab === 'video' || this.mediaTab === 'album');
			},
    shopSeckillPrefixEnabled(){return ['waterfall','moments','list','style4'].includes(this.currentStyle);},
			isOwnerView() {
				if (typeof this.isMine === 'boolean') {
					return this.isMine;
				}
				if (!this.userId || !this.currentUserId) {
					return false;
				}
				return String(this.userId) === String(this.currentUserId);
			},
			isDateProductsPage() {
				const pages = getCurrentPages();
				return pages.length ? pages[pages.length - 1].route === 'subpages/user/dateProducts' : false;
			},
			isDateProductsOwnerView() {
				const list = Array.isArray(this.dynamicList) ? this.dynamicList : [];
				return this.isDateProductsPage && this.isOwnerView;
			},
			mediaRowGetters() {
				return {
					getProductMediaCards: this.getProductMediaCards,
					getProductNavigationId: this.getProductNavigationId,
					getListStyleTitle: this.getListStyleTitle,
					hasVisiblePrice: this.marketingHasPrice,
					getDisplayPriceText: item=>this.marketingDisplayPrice(item,this.getDisplayPriceText(item)),
					formatListStyleShareTime: this.formatListStyleShareTime,
					isProductOffShelf: this.isProductOffShelf,
					isBuyVisible: this.isBuyVisible,
					// 兜底主图（group.mainImage）也要走同一套 normalize，缺了它列样式行就没有图片
					getImageUrl: this.getImageUrl,
				};
			},
			isMomentsStyle() {
				return !this.cleanupMode && this.currentStyle === 'moments';
			},
			isListStyle() {
				return this.cleanupMode || this.currentStyle === 'list' || this.currentStyle === 'style4';
			},
			cleanupSelectedIds() {
				return new Set(this.selectedProductIds.map(String));
			},
			displayList() {
				const list = Array.isArray(this.dynamicList) ? this.dynamicList : [];
				// 云空间同样走店铺原有的列表式分组，不再将无文字单图强制展开成独立大行。
				if (this.isListStyle) {
					return this.buildListStyleDisplayList(list);
				}
				if (this.currentStyle === 'waterfall') {
					return this.buildWaterfallDisplayList(list);
				}
				return list;
			},
			usePageShareOverlay() {
				return typeof this.setShareOverlayOpen === 'function';
			}
		},
		created() {
			this._mediaCardsCache = Object.create(null);
			this._mediaCardsByItem = typeof WeakMap === 'function' ? new WeakMap() : null;
			this._productTimeCache = typeof WeakMap === 'function' ? new WeakMap() : null;
			this._videoCoverCache = Object.create(null);
		},
		onReady() {
			this.ctx = uni.createCanvasContext('captureCanvas', this)
			// this.initAllCover()
		},
		methods: {
    marketingFlash(item){return productFlash(item,this.marketingActivities,this.marketingPrices);},
    marketingDisplayPrice(item, original) { return marketingPriceText(item,this.marketingPrices,original); },
    marketingHasPrice(item) { return !!this.marketingDisplayPrice(item,'') || this.hasVisiblePrice(item); },
			getMediaImageUrl(media) {
				if (!media || !media.fileUrl) return '';
				// 【2026-10-30 合并冲突解决｜兼容双方】theirs(9.10websock)：该项已加载失败过就返回空串，
				// 避免反复请求坏图（模板据此隐藏，交给 handleMediaImageError 做原图/占位回退）。
				if (media.imageLoadFailed) return '';
				const raw = String(media.fileUrl);
				// 包内静态资源原样使用
				if (raw.startsWith('/static/') || raw.startsWith('static/')) return raw;
				// 【2026-10-29 修复｜列表图片空白】渲染出口再做一次归一化：
				// 卡片里的 fileUrl 可能来自缓存/后端字段，出现过 https + 图片服务端口（19999）的组合，
				// 对纯 HTTP 端口做 TLS 握手必然失败（write EPROTO），列表就只剩空白格子。
				// 这里统一：normalizeImageUrl 改写到当前环境上传域名 + loopback 主机强制 http。
				const normalized = normalizeImageUrl(raw, this.uploadsrc || uploadUrl) || raw;
				return String(normalized).replace(
					/^https:\/\/(?=[^/]*(?:127\.0\.0\.1|localhost|0\.0\.0\.0))/i,
					'http://'
				);
			},
			handleMediaImageError(media) {
				if (!media || typeof media !== 'object' || media.imageLoadFailed) return;
				// 云存储缩略图异常时先加载原图；仍失败时保留白色占位。
				if (media.originalFileUrl && media.fileUrl !== media.originalFileUrl && !media.originalFallbackTried) {
					this.$set(media, 'originalFallbackTried', true);
					this.$set(media, 'fileUrl', media.originalFileUrl);
					return;
				}
				this.$set(media, 'imageLoadFailed', true);
			},
			retryMediaImage(media) {
				if (!media || typeof media !== 'object') return;
				this.$set(media, 'imageLoadFailed', false);
				this.$set(media, 'originalFallbackTried', false);
			},
			retryVideoCover(media) {
				if (media && typeof media === 'object') this.$set(media, 'coverLoadFailed', false);
			},
			handleVideoCoverError(media) {
				if (!media || typeof media !== 'object' || media.coverLoadFailed) return;
				const nextCoverUrl = media.coverFallbackUrl || '';
				if (nextCoverUrl && media.coverUrl !== nextCoverUrl) {
					this.$set(media, 'coverUrl', nextCoverUrl);
					this.$set(media, 'coverFallbackUrl', '');
					return;
				}
				this.$set(media, 'coverLoadFailed', true);
			},
			// 统一处理已知源站封面；缓存同时区分视频和明确封面，避免封面更新后串用旧值。
			getVideoCoverUrl(videoUrl) {
				if (videoUrl && videoUrl.coverLoadFailed) return '';
				const coverUrl = getVideoPosterUrl(videoUrl, this.uploadsrc);
				const key = `${this.getImageUrl(videoUrl)}|${coverUrl}`;
				const coverCache = this._videoCoverCache || (this._videoCoverCache = Object.create(null));
				if (Object.prototype.hasOwnProperty.call(coverCache, key)) return coverCache[key];
				coverCache[key] = coverUrl;
				return coverUrl;
			},
			// 纯前端：获取视频第一帧（无后端）
			getVideoFirstFrame(videoUrl) {
				console.log(videoUrl)
				return new Promise(resolve => {
					this.tempVideoSrc = videoUrl
					let videoCtx = uni.createVideoContext('captureVideo', this)

					// 跳到0.5秒截帧
					videoCtx.seek(1.5)

					setTimeout(() => {
						// 绘制到canvas
						this.ctx.drawImage("#captureVideo", 0, 0, 600, 600)
						this.ctx.draw(false, () => {
							// canvas转图片临时路径
							uni.canvasToTempFilePath({
								canvasId: "captureCanvas",
								width: 600,
								height: 600,
								destWidth: 600,
								destHeight: 600,
								fileType: "jpg",
								success: (res) => {
									console.log('chengg')
									console.log(res)
									resolve(res.tempFilePath)
								},
								fail: () => {
									// 截帧失败兜底：用默认封面
									// 注意：static 下实际存在的是 default_video_cover.jpg，
									// 原引用的 .png 不存在（404 → 破损图），此处按真实文件名修正。
									resolve("/static/default_video_cover.jpg")
								}
							})
						})
					}, 800)
				})
			},
			copyText(text) {
				if (this.cleanupMode) return;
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
			copyAttributeValue(text) {
				if (this.cleanupMode) return;
				if (!text) return;
				uni.setClipboardData({
					data: text,
					success: () => uni.showToast({ title: '已复制', icon: 'none' }),
					fail: () => uni.showToast({ title: '复制失败', icon: 'none' })
				});
			},
			// 点击图标播放
			tapPlay() {
				this.videoContext.play();
			},
			// 监听视频播放事件
			onVideoPlay() {
				this.showPlayIcon = false;
			},
			// 监听视频暂停事件
			onVideoPause() {
				this.showPlayIcon = true;
			},
			// 监听视频播放结束事件
			onVideoEnded() {
				this.showPlayIcon = true;
			},
			isVideoUrl(url) {
				return typeof url === 'string' && getMediaType(url, this.uploadsrc) === 'video';
			},

			getDisplayPrice(item) {
				const tryParseNumber = (val) => {
					if (val === undefined || val === null) return null;
					if (typeof val === 'number') return Number.isFinite(val) ? val : null;
					const str = String(val).trim();
					if (!str) return null;
					const match = str.match(/[0-9]+(\.[0-9]+)?/);
					if (!match) return null;
					const n = Number(match[0]);
					return Number.isFinite(n) ? n : null;
				};

				const text = this.getDisplayPriceText(item);
				if (!text) return 0;

				const n1 = tryParseNumber(item.displayPriceNum);
				if (n1 !== null && n1 > 0) return n1;
				const n2 = tryParseNumber(item.priceNum);
				if (n2 !== null && n2 > 0) return n2;
				const n3 = tryParseNumber(text);
				if (n3 !== null && n3 > 0) return n3;
				return 0;
			},

			getDisplayPriceText(item) {
				if (!item) return '';
				if (Object.prototype.hasOwnProperty.call(item, 'displayPrice')) return resolveDisplayPriceText(item, { respectVisibility: true });
				if (!this.isOwnerView) {
					const direct = this.extractPriceText(item.displayPrice);
					if (direct) return direct;

					const publicFields = ['price', 'price2', 'price3', 'price4'].filter((field) => {
						const visibilityType = this.getPriceGroupVisibilityType(item, field);
						return visibilityType === '1' || (field === 'price' && !visibilityType);
					});
					for (const field of publicFields) {
						const text = this.extractPriceText(item[field]);
						if (this.isPositivePriceText(text)) return text;
					}
					const publicRangeText = this.getPriceRangeFromSpecDetails(item.specDetailList, publicFields);
					return publicRangeText && this.isPositivePriceText(publicRangeText) ? publicRangeText : '';
				}

				const priorityFields = ['price', 'price2', 'price3', 'price4'];
				for (const field of priorityFields) {
					const text = this.extractPriceText(item[field]);
					if (this.isPositivePriceText(text)) return text;
				}

				const rangeText = this.getPriceRangeFromSpecDetails(item.specDetailList, priorityFields);
				if (rangeText) return rangeText;

				const direct = this.extractPriceText(item.displayPrice);
				return direct || '';
			},

			hasVisiblePrice(item) {
				const text = this.getDisplayPriceText(item);
				return !!text && this.isPositivePriceText(text);
			},

			extractPriceText(input) {
				if (input === undefined || input === null) return '';
				if (typeof input === 'object') {
					const v = input && input.price !== undefined ? input.price : '';
					if (typeof v === 'object') return '';
					return this.formatPriceValue(v);
				}
				return this.formatPriceValue(input);
			},
			formatPriceValue(value) {
				if (value === undefined || value === null) return '';
				const str = String(value).trim();
				if (!str) return '';
				const num = parseFloat(str);
				if (isNaN(num)) return str;
				return num.toFixed(2);
			},

			parsePriceNumbers(text) {
				if (!text) return [];
				const matches = String(text).match(/[0-9]+(\.[0-9]+)?/g);
				if (!matches) return [];
				return matches.map(s => Number(s)).filter(n => Number.isFinite(n));
			},

			isPositivePriceText(text) {
				const nums = this.parsePriceNumbers(text);
				if (nums.length === 0) return false;
				if (nums.length === 1) return nums[0] > 0;
				const min = Math.min(...nums);
				const max = Math.max(...nums);
				return min > 0 && max > 0;
			},

			formatPriceNumber(n) {
				if (!Number.isFinite(n)) return '';
				if (Number.isInteger(n)) return String(n);
				return String(Math.round(n * 100) / 100).replace(/\.0+$|(\.\d*[1-9])0+$/, '$1');
			},

			getPriceRangeFromSpecDetails(specDetailList, priorityFields) {
				let list = specDetailList;
				if (!list) return '';
				if (typeof list === 'string') {
					try {
						list = JSON.parse(list);
					} catch (e) {
						return '';
					}
				}
				if (!Array.isArray(list) || list.length === 0) return '';

				for (const field of priorityFields) {
					const values = list
						.map(d => Number(d && d[field]))
						.filter(v => Number.isFinite(v) && v > 0);
					if (values.length === 0) continue;
					const min = Math.min(...values);
					const max = Math.max(...values);
					if (min === max) return this.formatPriceNumber(min);
					const minText = this.formatPriceNumber(min);
					const maxText = this.formatPriceNumber(max);
					if (!minText || !maxText) return '';
					return `${minText}~${maxText}`;
				}
				return '';
			},
			getProductNavigationTarget(item) {
				if (item && item.__listStylePhotoGroup) {
					return this.getListStylePhotoGroupItem(item, 0);
				}
				if (item && item.__listStyleHorizontalSingleImageGroup) {
					const items = this.getListStyleHorizontalSingleImageItems(item);
					return items.length ? items[0] : null;
				}
				return item || null;
			},
			getProductNavigationId(item) {
				const target = this.getProductNavigationTarget(item);
				if (!target) return '';
				return getProductId(target) || target.id || target.productId || target.product_id || target.relaId || target.rela_id || '';
			},
			getOwnerShareShopLink() {
				const sessionLink = getShareShopLink();
				if (!sessionLink) return '';
				const sessionUserId = getShareShopUserId();
				if (!this.userId || !sessionUserId || String(this.userId) === String(sessionUserId)) return sessionLink;
				return '';
			},
			/**
			 * 时间组 / 定位分享该用哪个 shopLink —— 按平台返回不同口径。
			 *
			 * 【2026-10-29｜平台范围收窄（仅 Web）】
			 * 2026-10-26 的「链接店铺时间组跳转错误（串店）」修复把这里的取值统一换成了
			 * {@link getOwnerShareShopLink}（只有会话店铺与当前店铺一致才返回，避免把 A 店的 shopLink
			 * 拼进 B 店的跳转 URL）。但本组件是三端共用，甲方要求本批需求"只改 Web"，
			 * 因此这里按平台分流：
			 *   - H5：仍用 getOwnerShareShopLink()（＝串店修复口径，Web 端保持已验收行为）；
			 *   - 小程序 / APP：回到修复前的原口径 isShareShopSession() ? getShareShopLink() : ''，
			 *     与 2026-10-26 之前的端上行为逐字一致。
			 *
			 * @returns {String} 可拼进跳转 URL 的 shopLink；空串表示"不带 shopLink，走需要登录的口径"
			 */
			resolveDateJumpShopLink() {
				// #ifdef H5
				return this.getOwnerShareShopLink();
				// #endif
				// #ifndef H5
				return isShareShopSession() ? getShareShopLink() : '';
				// #endif
			},
			findProductByNavigationId(productId) {
				if (productId === undefined || productId === null || productId === '') return null;
				const expectedId = String(productId);
				const list = Array.isArray(this.dynamicList) ? this.dynamicList : [];
				return list.find(item => String(this.getProductNavigationId(item)) === expectedId) || null;
			},
			findProductFromEventDataset(dataset) {
				const source = dataset || {};
				const productId = source.productId || source.productid || '';

				// 优先用 productId 精确查找（photo group 中每个 item 的 productId 不同，
				// 而 productIndex 指向的是整个 photo group，只能取到 items[0]）
				if (productId !== undefined && productId !== null && productId !== '') {
					const found = this.findProductByNavigationId(productId)
						|| this.findProductInDisplayListById(productId);
					if (found) return found;
				}

				// productId 查找失败时，回退到 productIndex
				const rawIndex = source.productIndex !== undefined ? source.productIndex : source.productindex;
				if (rawIndex !== undefined && rawIndex !== null && rawIndex !== '') {
					const productIndex = Number(rawIndex);
					const list = Array.isArray(this.displayList) ? this.displayList : [];
					if (Number.isInteger(productIndex) && productIndex >= 0 && productIndex < list.length) {
						const item = this.getProductNavigationTarget(list[productIndex]);
						if (item) return item;
					}
				}

				return null;
			},
			// 分组行内部的商品列表（photo group / 横向单图组），非分组行返回 null
			getNestedGroupItems(entry) {
				if (!entry) return null;
				if (entry.__listStylePhotoGroup && Array.isArray(entry.__listStylePhotoGroupItems)) {
					return entry.__listStylePhotoGroupItems;
				}
				const horizontalItems = this.getListStyleHorizontalSingleImageItems(entry);
				if (horizontalItems && horizontalItems.length) return horizontalItems;
				return null;
			},
			findProductInDisplayListById(productId) {
				if (productId === undefined || productId === null || productId === '') return null;
				const expectedId = String(productId);
				const list = Array.isArray(this.displayList) ? this.displayList : [];
				for (let i = 0; i < list.length; i++) {
					const entry = list[i];
					// photo group / 横向单图组 需要遍历其内部所有 items，而非只取 items[0]
					const innerItems = this.getNestedGroupItems(entry);
					if (innerItems) {
						for (let j = 0; j < innerItems.length; j++) {
							if (innerItems[j] && String(this.getProductNavigationId(innerItems[j])) === expectedId) {
								return innerItems[j];
							}
						}
					} else {
						const target = this.getProductNavigationTarget(entry);
						if (target && String(this.getProductNavigationId(target)) === expectedId) {
							return target;
						}
					}
				}
				return null;
			},
			handleProductDetailTap(event) {
				// 兼容两种调用方式：
				// 1. ListStyleMediaRow @detail 直接传入商品对象
				// 2. 原生 tap 事件，从 dataset 中查找商品
				if (event && typeof event === 'object' && !event.currentTarget && !event.target) {
					const target = this.getProductNavigationTarget(event);
					if (target) {
						this.gotoShopDetail(target);
						return;
					}
				}
				// 从事件 dataset 查找
				let dataset = {};
				if (event) {
					if (event.currentTarget && event.currentTarget.dataset) {
						dataset = event.currentTarget.dataset;
					} else if (event.target && event.target.dataset) {
						dataset = event.target.dataset;
					} else if (event.dataset) {
						dataset = event.dataset;
					}
				}
				const item = this.findProductFromEventDataset(dataset);
				if (!item) {
					console.warn('[商品详情] 未找到点击商品', dataset);
					return;
				}
				this.gotoShopDetail(item);
			},
			getTimelineLocatorContext(item) {
				const target = this.getProductNavigationTarget(item);
				const ownerUserId = this.userId || getProductOwnerId(target);
				const initialProducts = Array.isArray(this.dynamicList)
					? this.dynamicList.filter(product => {
						const productOwnerId = getProductOwnerId(this.getProductNavigationTarget(product));
						return !ownerUserId || !productOwnerId || productOwnerId === String(ownerUserId);
					})
					: [];
				return buildLocatorContext(target, {
					ownerUserId,
					// 【修复 2026-10-26｜串店】原写法 isShareShopSession() ? getShareShopLink() : ''
					// 同样不看 shopLink 属于哪个店铺，会话里上一个访问店铺的 shopLink 会被塞进定位上下文，
					// 导致定位弹窗/时间组分享按错误店铺拼接。改用 getOwnerShareShopLink()：
					// 只有会话 userId 与当前店铺一致时才返回 shopLink，否则返回空串（与"无分享会话"同义）。
					// 【2026-10-29｜仅 Web】改走 resolveDateJumpShopLink()：H5 用上面这套修复口径，
					// 小程序 / APP 回到修复前的原口径（该口径会被剥掉 H5 分支后自动恢复）。
					shopLink: this.resolveDateJumpShopLink(),
					shopAvatar: this.shopAvatar,
					shopName: this.shopName,
					source: this.isMomentsStyle ? 'shop-style-3' : 'shop-style-4',
					isOwner: this.isOwnerView,
					anchorDate: formatBusinessDate(this.getProductDate(item)),
					initialProducts: selectTimelineInitialProducts(initialProducts, target)
				});
			},
			canOpenTimelineLocator(item) {
				return this.showLocationEntry && !!this.getTimelineLocatorContext(item);
			},
			openTimelineLocator(item) {
				const context = this.getTimelineLocatorContext(item);
				if (!context) {
					uni.showToast({ title: '商品信息不完整，请刷新后重试', icon: 'none' });
					return;
				}
				this.$emit('open-timeline-locator', context);
			},
			handleTimelineProductTap(item) {
				this.gotoShopDetail(item);
			},
			handleTimelineOwnerAction(payload) {
				const action = payload && payload.action;
				const item = payload && payload.item;
				if (!action || !item) return;
				if (action === 'edit') this.handleUpdate(item);
				else if (action === 'delete') this.handleDelete(item);
				else if (action === 'pin') this.handleSticky(item);
				else if (action === 'takeoff') this.handleTakeOff(item);
				else if (action === 'takeon') this.handleTakeOn(item);
				else if (action === 'refresh') this.handleRefresh(item);
				else if (action === 'download') this.handleDownload(item);
				else if (action === 'share') this.handleQuickShare(item);
				else if (action === 'buy') this.onBuy(item);
				else if (action === 'cart') this.onAddToCart(item);
			},
			handleTimelineVisitorAction(payload) {
				const action = payload && payload.action;
				const item = payload && payload.item;
				if (!action || !item) return;
				if (action === 'download') this.handleDownload(item);
				else if (action === 'transfer') this.ontRansfer(item);
				else if (action === 'share') this.handleQuickShare(item);
				else if (action === 'buy') this.onBuy(item);
				else if (action === 'cart') this.onAddToCart(item);
			},
			isCleanupSelected(item) {
				return this.cleanupSelectedIds.has(String(this.getProductNavigationId(item)));
			},
			gotoShopDetail(item) {
				if (this.cleanupMode) {
					if (item) this.$emit('cleanup-select', item);
					return;
				}
				const target = this.getProductNavigationTarget(item);
				const productId = this.getProductNavigationId(target);
				if (!target || !productId) {
					console.warn('[商品详情] 商品数据缺失，已阻止跳转', target);
					return;
				}
				console.log('[商品ID]', productId);
				const shopLink = this.getOwnerShareShopLink();
				const url = shopLink
					? buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
						id: productId,
						userId: this.userId || '',
						shopLink,
						from: 'share'
					})
					: `/subpages/shop/productDetail/productDetail?id=${productId}`;
				// 需求 8：所有商品卡片/图片/标题点击都汇聚到这里，统一走“商品详情”门控；
				// 模式2 用带商品 id 的完整 URL 作为 pathOverride，避免打开无参数详情页。
				if (typeof this.guestLoginGuard === 'function' &&
					!this.guestLoginGuard('product_detail', { pathOverride: url })) return;
				uni.navigateTo({
					url,
				});
			},
			parseSpecList(specList) {
				return parseSpec(specList)
			},
			formatTime(updateTime) {
				const date = this.parseProductDate(updateTime);
				if (!date) return '';
				return formatRelativeTimePrecise(date) || formatRelativeDayPrecise(date);
			},
			formatProductTime(item) {
				const date = this.getProductDate(item);
				if (!date) return '';
				return formatRelativeTimePrecise(date) || formatRelativeDayPrecise(date);
			},
			formatMomentsTime(item) {
				const date = this.getProductDate(item);
				if (!date) return '';

				const now = new Date();
				const elapsed = now.getTime() - date.getTime();
				if (elapsed < 60 * 1000) return '刚刚';
				if (elapsed < 60 * 60 * 1000) return `${Math.floor(elapsed / (60 * 1000))}分钟前`;

				const isToday = date.getFullYear() === now.getFullYear() &&
					date.getMonth() === now.getMonth() &&
					date.getDate() === now.getDate();
				if (isToday) return `${Math.floor(elapsed / (60 * 60 * 1000))}小时前`;

				const isCurrentMonth = date.getFullYear() === now.getFullYear() &&
					date.getMonth() === now.getMonth();
				if (isCurrentMonth) return `${date.getDate()}日`;
				if (date.getFullYear() === now.getFullYear()) {
					return `${date.getMonth() + 1}月${date.getDate()}日`;
				}
				return `${date.getFullYear()}年${date.getMonth() + 1}月${date.getDate()}日`;
			},
			getProductTime(item) {
				return this.resolveProductTimestamp(item).raw;
			},
			getProductDate(item) {
				return this.resolveProductTimestamp(item).date;
			},
			// 当前口径下日期列分天用的时间字段列表（与服务端排序主键同源）：
			// created（按发布时间）→ 发布时间字段系；其余（updated/comprehensive 等按更新时间排序）→ updateTime 系
			getListStyleTimeFields() {
				return String(this.sortType || '').trim().toLowerCase() === 'created'
					? PRODUCT_PUBLISH_TIME_FIELDS
					: PRODUCT_UPDATE_TIME_FIELDS;
			},
			resolveProductTimestamp(item) {
				const source = item && item.__listStyleDateSource ? item.__listStyleDateSource : item;
				if (!source || typeof source !== 'object') {
					return { raw: '', date: null, field: '' };
				}

				const timeFields = this.getListStyleTimeFields();
				const basisTag = timeFields === PRODUCT_UPDATE_TIME_FIELDS ? 'u' : 'p';
				const signature = `${basisTag}|${timeFields.map((field) => {
					const value = source[field];
					return value === undefined || value === null ? '' : String(value);
				}).join('|')}`;
				const timeCache = this._productTimeCache;
				const cached = timeCache ? timeCache.get(source) : null;
				if (cached && cached.signature === signature) return cached.value;

				let value = { raw: '', date: null, field: '' };
				for (let i = 0; i < timeFields.length; i++) {
					const field = timeFields[i];
					const raw = source[field];
					const date = this.parseProductDate(raw);
					if (date) {
						value = { raw, date, field };
						break;
					}
				}

				if (timeCache) timeCache.set(source, { signature, value });
				return value;
			},
			normalizeProductTime(raw) {
				if (raw === undefined || raw === null || raw === '') return '';
				if (raw instanceof Date) return raw;
				if (typeof raw === 'number') {
					const time = raw < 10000000000 ? raw * 1000 : raw;
					return new Date(time);
				}
				const text = String(raw).trim();
				if (!text) return '';
				if (/^\d+$/.test(text)) {
					const num = Number(text);
					if (Number.isFinite(num)) {
						return new Date(num < 10000000000 ? num * 1000 : num);
					}
				}
				return text;
			},
			parseProductDate(raw) {
				const normalizedTime = this.normalizeProductTime(raw);
				if (!normalizedTime) return null;
				if (normalizedTime instanceof Date) {
					return Number.isNaN(normalizedTime.getTime()) ? null : normalizedTime;
				}

				const text = String(normalizedTime).trim();
				if (!text) return null;
				const hasTimezone = /(?:Z|[+-]\d{2}:?\d{2})$/i.test(text);
				if (hasTimezone) {
					const zonedDate = new Date(text);
					if (!Number.isNaN(zonedDate.getTime())) return zonedDate;
				}

				// 后端当前返回 yyyy-MM-ddTHH:mm:ss。显式按本地时间构造，避免 iOS 对 T/斜杠混用解析失败。
				const localMatch = text.match(/^(\d{4})[-/](\d{1,2})[-/](\d{1,2})(?:[T\s]+(\d{1,2})(?::(\d{1,2}))?(?::(\d{1,2})(?:\.(\d{1,3}))?)?)?$/);
				if (localMatch) {
					const [, year, month, day, hour = '0', minute = '0', second = '0', millisecond = '0'] = localMatch;
					const date = new Date(
						Number(year),
						Number(month) - 1,
						Number(day),
						Number(hour),
						Number(minute),
						Number(second),
						Number(String(millisecond).padEnd(3, '0'))
					);
					return Number.isNaN(date.getTime()) ? null : date;
				}

				const date = new Date(text);
				if (!date || Number.isNaN(date.getTime())) return null;
				return date;
			},
			getProductShareDate(item) {
				if (!item || typeof item !== 'object') return null;
				for (let i = 0; i < PRODUCT_SHARE_TIME_FIELDS.length; i++) {
					const date = this.parseProductDate(item[PRODUCT_SHARE_TIME_FIELDS[i]]);
					if (date) return date;
				}
				const shareInfo = item.shareInfo || item.share_info;
				if (shareInfo && typeof shareInfo === 'object') {
					for (let i = 0; i < PRODUCT_SHARE_TIME_FIELDS.length; i++) {
						const date = this.parseProductDate(shareInfo[PRODUCT_SHARE_TIME_FIELDS[i]]);
						if (date) return date;
					}
				}
				return null;
			},
			formatProductShareRelative(item) {
				const date = this.getProductShareDate(item);
				if (!date) return '';
				const relativeText = formatRelativeTimePrecise(date);
				if (!relativeText) return '';
				return String(relativeText).replace(/发布$/, '');
			},
			formatMomentsShareTime(item) {
				const relativeText = this.formatProductShareRelative(item);
				return relativeText ? `${relativeText}分享过` : '';
			},
			formatListStyleShareTime(item) {
				const relativeText = this.formatProductShareRelative(item);
				if (!relativeText) return '';
				return `${relativeText}分享`;
			},
			getListStyleDate(item) {
				let d = this.getProductDate(item);
				if (!d || Number.isNaN(d.getTime())) {
					d = new Date();
				}
				const day = String(d.getDate()).padStart(2, '0');
				const month = `${String(d.getMonth() + 1).padStart(2, '0')}月`;
				const today = new Date();
				const yesterday = new Date(today.getFullYear(), today.getMonth(), today.getDate() - 1);
				const key = `${d.getFullYear()}-${d.getMonth() + 1}-${d.getDate()}`;
				const todayKey = `${today.getFullYear()}-${today.getMonth() + 1}-${today.getDate()}`;
				const yesterdayKey = `${yesterday.getFullYear()}-${yesterday.getMonth() + 1}-${yesterday.getDate()}`;
				let label = '';
				if (key === todayKey) {
					label = '今天';
				} else if (key === yesterdayKey) {
					label = '昨天';
				}
				return { day, month, label, key };
			},
			isListStylePinned(item) {
				if (this.hidePinnedSection) return false;
				if (item && item._pinnedMirror) return false;
				return !!(item && (item.isPinned === 1 || item.isPinned === '1'));
			},
			isProductOffShelf(item) {
				return !!(item && String(item.status) === '2');
			},
			shouldShowListStyleDateLabel(item, index) {
				if (index <= 0) return true;
				const list = this.displayList || [];
				const previous = list[index - 1];
				const currentPinned = this.isListStylePinned(item);
				const previousPinned = this.isListStylePinned(previous);
				if (currentPinned && previousPinned) return false;
				if (!currentPinned && !previousPinned && this.getListStyleDayKey(item) === this.getListStyleDayKey(previous)) {
					return false;
				}
				return true;
			},
			getListStyleTitle(item) {
				if (!item) return '';
				const chunks = [];
				const seen = {};
				[item.name, item.description, item.title].forEach((value) => {
					const compareText = this.normalizeListStyleVisibleText(value);
					if (!compareText || seen[compareText]) return;
					seen[compareText] = true;
					chunks.push(compareText);
				});
				return chunks.length ? chunks.join('\n') : '';
			},
			// 单图且不带商品文字的商品：行内不展示删除/下载等操作按钮
			isListStyleSingleImageWithoutText(item) {
				const cards = this.getProductMediaCards(item);
				if (cards.length !== 1) return false;
				if (!cards.every(card => card && card.fileType === 'image')) return false;
				return !this.hasListStyleMainText(item);
			},
			// 列表式商品行标题：与瀑布式 product-title 保持一致的文案，优先商品名，其次描述
			getProductTitleText(item) {
				return this.getListStyleTitle(item);
			},
			buildListStyleDisplayList(list) {
				const source = Array.isArray(list) ? list : [];
				const result = [];
				const pinnedPhotoItems = [];
				const pinnedPhotoCards = [];
				const pinnedStandaloneItems = [];
				const regularItems = [];
				// 日期商品页的店主视角每行都要带操作按钮，合并成图片行会丢掉按钮，这里保持一物一行
				const mergePureImageRows = !this.isDateProductsOwnerView;
				let pendingPureImageItems = []; // 连续的不带文字单图商品

				const flushPendingPureImageGroup = () => {
					if (!pendingPureImageItems.length) return;
					result.push(this.createListStyleHorizontalSingleImageGroup(pendingPureImageItems));
					pendingPureImageItems = [];
				};

				// hidePinnedSection=true（如日期商品详情页）时：不渲染置顶横条，
				// 所有商品（含置顶）直接进下方竖向列表，不再按 isPinned 过滤。
				if (!this.hidePinnedSection) {
					// 置顶区优先取当前列表里的置顶商品：置顶/取顶只改本地列表的 isPinned，
					// 而 pinnedProducts 是进页面时拉的 /pinned 旧快照。若只认接口数据，
					// 新置顶的商品会被下方按 isPinned 过滤、又不在置顶区 -> 点了置顶就消失。
					const knownIds = new Set();
					const collectPinnedItem = (item) => {
						const cards = this.getProductMediaCards(item);
						if (cards.length > 0) {
							pinnedPhotoItems.push(item);
							pinnedPhotoCards.push(cards[0]);
							return;
						}
						// 无图商品也要并进置顶横条：占位成同样大小的一格，格子里展示商品文案
						// （真正无任何文案的商品仍然单独成行，那里才有操作按钮可用）。
						const textCard = this.createPinnedTextCard(item);
						if (textCard) {
							pinnedPhotoItems.push(item);
							pinnedPhotoCards.push(textCard);
							return;
						}
						pinnedStandaloneItems.push(item);
					};
					source.forEach(item => {
						const productId = this.getProductNavigationId(item);
						if (productId) knownIds.add(String(productId));
						if (!this.isListStylePinned(item)) return;
						collectPinnedItem(item);
					});

					// /pinned 接口数据仅作兜底：只补充当前列表尚未加载到的置顶商品，
					// 已在列表中的（含刚取顶的）一律以列表状态为准，避免重复渲染。
					const pinnedSource = Array.isArray(this.pinnedProducts) ? this.pinnedProducts : [];
					pinnedSource.forEach(item => {
						const productId = this.getProductNavigationId(item);
						if (productId && knownIds.has(String(productId))) return;
						collectPinnedItem(item);
					});
				}

				// 现有列表：hidePinnedSection 时不过滤置顶商品，全部进竖向列表；
				// 否则只渲染非置顶商品（置顶商品已通过新接口获取，不在列表中重复显示）。
				source.forEach(item => {
					if (!this.hidePinnedSection && this.isListStylePinned(item)) return;
					regularItems.push(item);
				});

				if (pinnedPhotoItems.length) {
					// 清理页没有“全部商品”跳转；其余置顶卡片沿用店铺横向布局。
					if (!this.cleanupMode) pinnedPhotoCards.push({ __loadAllCard: true, fileType: 'image', fileUrl: '' });
					result.push(this.createListStylePhotoGroup(pinnedPhotoItems, pinnedPhotoCards, 'pinned'));
				}
				pinnedStandaloneItems.forEach(item => result.push(item));

				regularItems.forEach(item => {
					// 只有连续的单图商品且都不带商品文字时才合并成一行横向图片（一行 4 个，超出换行）；
					// 单图带文字、多图、视频、无图商品一律独立成行，保留标题、价格与操作按钮。
					// 注意：这里只看有没有文字，不看有没有属性（价格/规格/库存等），
					// 否则带价格的商品永远不满足条件，"连续单图合并一行"就形同失效。
					if (mergePureImageRows && this.isListStyleSingleImageWithoutText(item)) {
						pendingPureImageItems.push(item);
						return;
					}
					flushPendingPureImageGroup();
					result.push(item);
				});

				flushPendingPureImageGroup();
				return result;
			},
			// 瀑布流风格：将连续「不带文字」的单图商品合并为横向卡片组；
			// 带文字的单图商品保持独立一行（与多图行一致：图片在左，标题/价格在右）。
			buildWaterfallDisplayList(list) {
				const source = Array.isArray(list) ? list : [];
				const result = [];
				// 置顶商品统一排到最前（与列表式的置顶区语义一致）：
				// 新发布 / 刷新后的非置顶商品会被挪到 dynamicList 首位，
				// 若直接按原顺序渲染就会压到置顶商品上面。这里按"置顶优先"做稳定分区。
				const ordered = source.filter(item => this.isListStylePinned(item))
					.concat(source.filter(item => !this.isListStylePinned(item)));
				let pendingSingleImageItems = [];
				const flush = () => {
					if (!pendingSingleImageItems.length) return;
					result.push(this.createListStyleHorizontalSingleImageGroup(pendingSingleImageItems));
					pendingSingleImageItems = [];
				};
				ordered.forEach(item => {
					if (this.isListStylePinned(item)) {
						flush();
						result.push(item);
						return;
					}
					if (this.isListStyleSingleImageWithoutText(item)) {
						pendingSingleImageItems.push(item);
					} else {
						flush();
						result.push(item);
					}
				});
				flush();
				return result;
			},
			createListStylePhotoGroup(items, cards, groupType) {
				const firstItem = items && items.length ? items[0] : {};
				const ids = (items || []).map((item, index) => {
					return item && (item.id || item.productId || item.product_id || item.relaId || item.rela_id || index);
				}).join('_');
				return {
					__listStylePhotoGroup: true,
					__listStylePhotoGroupType: groupType,
					__listStyleGroupKey: `photo_${groupType}_${this.getListStyleDayKey(firstItem)}_${ids}_${cards.length}`,
					__listStylePhotoGroupItems: items || [],
					__listStylePhotoGroupCards: cards || [],
					__listStyleDateSource: firstItem,
					isPinned: firstItem && firstItem.isPinned
				};
			},
			isListStylePhotoGroup(item) {
				return !!(item && item.__listStylePhotoGroup);
			},
			/**
			 * 无图商品在置顶区里的"文字卡片"：尺寸与有图商品的那格完全一致，
			 * 只是内容为商品文案（超出行高用省略号）。返回 null 表示连文案都没有，保持单独成行。
			 */
			createPinnedTextCard(item) {
				const text = this.getListStyleTitle(item);
				if (!text) return null;
				return {
					__textCard: true,
					fileType: 'text',
					fileUrl: '',
					__text: text,
				};
			},
			getPinnedCardText(media) {
				return media && media.__text ? String(media.__text) : '';
			},
			isListStylePinnedGroup(item) {
				return !!(item && item.__listStylePhotoGroupType === 'pinned');
			},
			getListStylePhotoGroupCards(item) {
				return item && Array.isArray(item.__listStylePhotoGroupCards) ? item.__listStylePhotoGroupCards : [];
			},
			getListStylePhotoGroupItem(group, mediaIndex) {
					if (!group || !Array.isArray(group.__listStylePhotoGroupItems)) return null;
					const items = group.__listStylePhotoGroupItems;
					if (!items.length) return null;
					// mediaIndex 在 items 范围内时返回对应商品；
					// 超出范围（如末尾"加载全部商品"卡片）返回 null
					if (mediaIndex < items.length) {
						return items[mediaIndex];
					}
					return null;
				},
			getListStyleDisplayKey(item, index) {
				if (item && item.__listStyleGroupKey) return item.__listStyleGroupKey;
				if (item && item._pinnedMirror) {
					return 'pinned_mirror_' + (item.id || item.productId || item.product_id || item.relaId || item.rela_id || index);
				}
				if (item && (item.id || item.productId || item.product_id || item.relaId || item.rela_id)) {
					return item.id || item.productId || item.product_id || item.relaId || item.rela_id;
				}
				return index;
			},
			handleListStyleRowTap(group, event) {
				// 分组空白区域不能误选第一个商品；每个格子由自身的 tap 处理。
				if (this.cleanupMode && (this.isListStylePhotoGroup(group) || this.isListStyleHorizontalSingleImageGroup(group))) return;
				this.handleProductDetailTap(event);
			},
			handleListStyleItemTap(item) {
				if (!item) return;
				if (this.isListStylePhotoGroup(item)) return;
				this.gotoShopDetail(item);
			},
			handleListStylePhotoTap(group, mediaIndex) {
				const item = this.getListStylePhotoGroupItem(group, mediaIndex);
				if (item) {
					this.previewProductMedia(item);
				}
			},
			// 点击商品图片：不再弹出大图预览，统一进商品详情（与点卡片、点标题一致）
			previewProductMedia(item) {
				if (!item) return;
				this.gotoShopDetail(item);
			},
			/**
			 * 置顶区横向滚动到底：通知父级加载下一页置顶商品
			 * 是否真的还有下一页由父级 pinnedHasMore 判断，这里仅在无更多时直接短路
			 */
			handlePinnedScrollToLower() {
				if (!this.pinnedHasMore) return;
				this.$emit('pinned-scroll-end');
			},
			handleLoadAllTap() {
				if (this.cleanupMode) return;
				// 跳转置顶商品列表页（mode=pinned），与点击置顶日期标签一致
				const params = {
					userId: this.userId || '',
					mode: 'pinned',
					title: '置顶'
				};
				// 【修复 2026-10-26｜串店】
				// 原写法：isShareShopSession() ? buildShareShopUrl(..., { shopLink: getShareShopLink() }) : 普通URL
				// 问题：getShareShopLink() 直接返回会话里的 shopLink，**不看它属于哪个店铺**。
				//   buildShareShopUrl 内部虽有同店校验，但只决定"要不要自动补 shopLink"，
				//   管不了调用方已经显式塞进 params 的值 → 会话里 A 店的 shopLink 会被带到 B 店的跳转 URL 上，
				//   目标页按 A 店查商品，全部 404「店铺不存在」。
				// 改法：改用本组件已有的 getOwnerShareShopLink()（见其实现），
				//   它只在"会话 userId 与当前店铺 userId 一致"时返回 shopLink，否则返回空串；
				//   空串时退回只带 userId 的普通 URL，走登录接口，口径与"没有分享会话"时一致。
				// 【2026-10-29｜仅 Web】改走 resolveDateJumpShopLink()：H5 保持上面这套修复口径，
				// 小程序 / APP 回到修复前的 isShareShopSession() ? getShareShopLink() : ''。
				const sessionLink = this.resolveDateJumpShopLink();
				const url = sessionLink
					? buildShareShopUrl('/subpages/user/dateProducts', {
						...params,
						shopLink: sessionLink
					})
					: `/subpages/user/dateProducts?userId=${encodeURIComponent(params.userId)}&mode=pinned&title=${encodeURIComponent(params.title)}`;
				// 需求 8：置顶列表属于时间组入口，模式2 直接跳到目标小程序的对应日期列表页。
				if (typeof this.guestLoginGuard === 'function' &&
					!this.guestLoginGuard('time_group', { pathOverride: url })) return;
				uni.navigateTo({
					url,
					fail: () => uni.showToast({ title: '置顶商品打开失败', icon: 'none' })
				});
			},
				handleListStyleDateTap(item, index) {
					if (this.cleanupMode) return;
					if (this.isListStylePinned(item)) {
						const params = {
							userId: this.userId || '',
							mode: 'pinned',
							title: '置顶'
						};
						// 【修复 2026-10-26｜串店】同 handleLoadAllTap：只认属于当前店铺的会话 shopLink，
						// 避免会话里别的店铺的 shopLink 被带到本店跳转 URL 上（详见 handleLoadAllTap 注释）。
						// 【2026-10-29｜仅 Web】改走 resolveDateJumpShopLink()，端上回到修复前口径。
						const sessionLink = this.resolveDateJumpShopLink();
						const url = sessionLink
							? buildShareShopUrl('/subpages/user/dateProducts', {
								...params,
								shopLink: sessionLink
							})
							: `/subpages/user/dateProducts?userId=${encodeURIComponent(params.userId)}&mode=pinned&title=${encodeURIComponent(params.title)}`;
						// 置顶日期标签同样属于时间组入口，先走访客门控再跳转。
						if (typeof this.guestLoginGuard === 'function' &&
							!this.guestLoginGuard('time_group', { pathOverride: url })) return;
						uni.navigateTo({
							url,
							fail: () => uni.showToast({ title: '置顶商品打开失败', icon: 'none' })
						});
						return;
					}
					if (!this.shouldShowListStyleDateLabel(item, index)) return;
				const date = this.getProductDate(item);
				if (!date || Number.isNaN(date.getTime())) return;
				const year = date.getFullYear();
				const month = String(date.getMonth() + 1).padStart(2, '0');
				const day = String(date.getDate()).padStart(2, '0');
				const dateValue = `${year}-${month}-${day}`;
				const title = `${month}/${day}`;
				const params = {
					userId: this.userId || '',
					date: dateValue,
					title,
					sortType: this.sortType || ''
				};
				// 【修复 2026-10-26｜串店：跳日期页后所有接口报「店铺不存在」】
				// 本条就是实测出问题的入口（店铺页点日期行 → dateProducts）。
				// 原写法把 getShareShopLink()（会话里的 shopLink，可能属于上一个访问的店铺）
				// 直接塞进 params，buildShareShopUrl 的同店校验只作用于"自动补值"，管不到显式传入的值，
				// 于是生成了 userId=当前店铺 & shopLink=别的店铺 的自相矛盾 URL。
				// 改用 getOwnerShareShopLink()：会话 userId 与当前店铺不一致时返回空串 → 走普通 URL。
				// 【2026-10-29｜仅 Web】改走 resolveDateJumpShopLink()：H5 走上面这套修复口径，
				// 小程序 / APP 回到修复前的 isShareShopSession() ? getShareShopLink() : ''。
				const sessionLink = this.resolveDateJumpShopLink();
				const url = sessionLink
					? buildShareShopUrl('/subpages/user/dateProducts', {
						...params,
						shopLink: sessionLink
					})
					: `/subpages/user/dateProducts?userId=${encodeURIComponent(params.userId)}&date=${dateValue}&title=${encodeURIComponent(title)}&sortType=${encodeURIComponent(params.sortType)}`;
				// 需求 8：普通日期分组属于时间组入口；模式2 的 pathOverride 带上具体 date/sortType。
				if (typeof this.guestLoginGuard === 'function' &&
					!this.guestLoginGuard('time_group', { pathOverride: url })) return;
				uni.navigateTo({
					url,
					fail: () => {
						uni.showToast({ title: '日期商品打开失败', icon: 'none' });
					}
				});
			},
			createListStyleHorizontalSingleImageGroup(items) {
				const list = Array.isArray(items) ? items : [];
				const firstItem = list.length ? list[0] : {};
				const ids = list.map((item, index) => item && (item.id || item.productId || item.product_id || item.relaId || item.rela_id || index)).join('_');
				return {
					__listStyleHorizontalSingleImageGroup: true,
					__listStyleGroupKey: `h_single_${ids}`,
					__listStyleHorizontalItems: list,
					__listStyleDateSource: firstItem,
					isPinned: firstItem && firstItem.isPinned
				};
			},
			isListStyleHorizontalSingleImageGroup(item) {
				return !!(item && item.__listStyleHorizontalSingleImageGroup);
			},
			getListStyleHorizontalSingleImageItems(group) {
				return group && Array.isArray(group.__listStyleHorizontalItems) ? group.__listStyleHorizontalItems : [];
			},
			normalizeListStyleVisibleText(value) {
				if (value === undefined || value === null) return '';
				const text = String(value).replace(/[\u200B-\u200D\uFEFF]/g, '').trim();
				if (!text) return '';
				if (text === '\u6682\u65e0\u5546\u54c1\u6587\u6848' || text === '\u5546\u54c1\u6ca1\u6709\u63cf\u8ff0' || text === '\u65e0\u5546\u54c1\u6587\u6848') {
					return '';
				}
				return text;
			},
			hasListStyleMainText(item) {
				if (!item) return false;
				return [item.name, item.description, item.title].some(value => {
					return !!this.normalizeListStyleVisibleText(value);
				});
			},
			getListStyleDayKey(item) {
				let d = this.getProductDate(item);
				if (!d || Number.isNaN(d.getTime())) {
					d = new Date();
				}
				return `${d.getFullYear()}-${d.getMonth() + 1}-${d.getDate()}`;
			},
			getListStyleAttrKey(item) {
				if (!item) return 'empty';
				const key = item.id || item.productId || item.product_id || item.relaId || item.rela_id || item.createTime || item.updateTime;
				if (key !== undefined && key !== null && String(key).trim()) {
					return String(key);
				}
				const index = this.dynamicList ? this.dynamicList.indexOf(item) : -1;
				return `index_${index}`;
			},
			isListStyleAttrExpanded(item) {
				const key = this.getListStyleAttrKey(item);
				return this.isListStyleAttrExpandedByKey(key);
			},
			isListStyleAttrExpandedByKey(key) {
				const attrKey = key !== undefined && key !== null ? String(key) : '';
				if (!attrKey) return false;
				const currentKeys = Array.isArray(this.listStyleExpandedAttrKeys) ? this.listStyleExpandedAttrKeys : [];
				return currentKeys.indexOf(attrKey) !== -1;
			},
			toggleListStyleAttr(item) {
				const key = this.getListStyleAttrKey(item);
				this.toggleListStyleAttrByKey(key);
			},
			toggleListStyleAttrByEvent(event) {
				const dataset = event && event.currentTarget && event.currentTarget.dataset ? event.currentTarget.dataset : {};
				const key = dataset.key || dataset.attrKey || dataset.attrkey || '';
				this.toggleListStyleAttrByKey(key);
			},
			toggleListStyleAttrByKey(key) {
				const attrKey = key !== undefined && key !== null ? String(key) : '';
				if (!attrKey) return;
				const currentKeys = Array.isArray(this.listStyleExpandedAttrKeys) ? this.listStyleExpandedAttrKeys : [];
				if (currentKeys.indexOf(attrKey) !== -1) {
					this.listStyleExpandedAttrKeys = currentKeys.filter(itemKey => itemKey !== attrKey);
				} else {
					this.listStyleExpandedAttrKeys = currentKeys.concat(attrKey);
				}
			},
			hasListStyleAttributes(item) {
				return this.getProductAttributeRows(item).length > 0 ||
					(this.isOwnerView && this.getOwnerPriceGroupRows(item).length > 0);
			},
			getListStyleAttributeRows(item) {
				return this.getProductAttributeRows(item);
			},
			getProductAttributeRows(item) {
				if (!item) return [];
				const rows = [];
				const addRow = (label, type, values, options = {}) => {
					const normalizedValues = this.normalizeListStyleValues(values);
					if (!normalizedValues.length) return;
					rows.push({ label, type, values: normalizedValues, ...options });
				};

				addRow('分类', 'chips', this.getListStyleTagValues(item));
				addRow('货号', 'text', [
					item.productCode,
					item.product_code,
					item.skuCode,
					item.sku_code
				]);
				addRow('商品简称', 'text', [item.name, item.shortName, item.short_name, item.briefName, item.simpleName]);

				const specRows = this.getListStyleSpecRows(item);
				addRow('颜色', 'chips', specRows.colors);
				addRow('规格', 'chips', specRows.specs);

				const remarkObject = item.remark && typeof item.remark === 'object' ? item.remark : {};
				const weightValue = item.weight !== undefined && item.weight !== null ? item.weight : remarkObject.weight;
				const weightNumber = Number(weightValue);
				addRow('重量', 'text', [Number.isFinite(weightNumber) && weightNumber > 0 ? `${weightNumber} kg` : '']);

				const inventoryValue = item.inventory !== undefined && item.inventory !== null
					? item.inventory
					: (item.stock !== undefined && item.stock !== null ? item.stock : remarkObject.inventory);
				const inventoryText = getProductInventoryDisplayText(item, inventoryValue, this.isOwnerView ? { mode: 'exact' } : this.inventoryDisplayConfig);
				addRow('库存', 'text', [inventoryText]);

				const remarkVisibilityType = this.getFieldVisibilityType(item, 'remark');
				const remarkVisible = typeof item.remarkVisible === 'boolean'
					? item.remarkVisible
					: (this.isOwnerView || !remarkVisibilityType || remarkVisibilityType === '1');
				if (remarkVisible) {
					addRow('备注', 'text', [this.getProductRemarkText(item)], { copyable: true });
				}
				return rows;
			},
			getProductRemarkText(item) {
				if (!item) return '';
				const direct = item.remark;
				if (direct && typeof direct === 'object') {
					return direct.remark || direct.text || direct.content || '';
				}
				if (typeof direct === 'string') {
					const text = direct.trim();
					if (text.charAt(0) === '{') {
						try {
							const parsed = JSON.parse(text);
							if (parsed && typeof parsed === 'object') {
								return parsed.remark || parsed.text || parsed.content || '';
							}
						} catch (e) {}
					}
					return direct;
				}
				return item.remarkText || item.remark_text || item.note || '';
			},
			getOwnerPriceGroupRows(item) {
				if (!item || !this.isOwnerView) return [];
				return [
					{ label: '售价', field: 'price' },
					{ label: '拿货价', field: 'price1' },
					{ label: '批发价', field: 'price2' },
					{ label: '打包价', field: 'price3' },
					{ label: '代发价', field: 'price4' }
				].map((definition) => {
					const value = this.getListStylePriceText(item, definition.field);
					if (!value) return null;
					const visibilityType = this.getPriceGroupVisibilityType(item, definition.field);
					const isHidden = visibilityType === '2' || visibilityType === '4';
					return {
						...definition,
						value,
						visibilityLabel: this.getPriceGroupVisibilityLabel(visibilityType),
						visibilityIcon: isHidden ? 'eye-off' : 'eye',
						visibilityColor: visibilityType === '1' ? '#2f80ed' : '#969ba5'
					};
				}).filter(Boolean);
			},
			getPriceGroupVisibilityType(item, field) {
				const type = this.getFieldVisibilityType(item, field);
				if (!type && field === 'price1') return '2';
				return type;
			},
			getFieldVisibilityType(item, field) {
				if (!item) return '';
				const fieldValue = item[field];
				const directType = fieldValue && typeof fieldValue === 'object' ? fieldValue.type : undefined;
				const flatType = item[`${field}Type`] !== undefined ? item[`${field}Type`] : item[`${field}_type`];
				const type = directType !== undefined && directType !== null ? directType : flatType;
				if (type === undefined || type === null || type === '') return '';
				return String(type);
			},
			getPriceGroupVisibilityLabel(type) {
				return {
					'1': '公开',
					'2': '私密',
					'3': '部分可见',
					'4': '不给谁看'
				}[String(type || '')] || '暂无';
			},
			getListStylePriceText(item, field) {
				if (!item) return '';
				const direct = this.extractPriceText(item[field]);
				if (this.isPositivePriceText(direct)) {
					return direct;
				}
				const rangeText = this.getPriceRangeFromSpecDetails(item.specDetailList, [field]);
				if (rangeText && this.isPositivePriceText(rangeText)) {
					return rangeText;
				}
				if (field === 'price') {
					const displayText = this.getDisplayPriceText(item);
					if (this.isPositivePriceText(displayText)) {
						return displayText;
					}
				}
				return '';
			},
			getListStyleTagValues(item) {
				const values = [];
				if (item.categoryNames) {
					values.push(...String(item.categoryNames).split(/[,，]/));
				}
				const categoryList = this.parseSpecList(item.categoryList);
				categoryList.forEach(category => {
					if (typeof category === 'string') {
						values.push(category);
					} else if (category && typeof category === 'object') {
						values.push(category.categoryName || category.name || category.title || category.label);
					}
				});
				return this.normalizeListStyleValues(values);
			},
			getListStyleSpecRows(item) {
				const specs = this.parseSpecList(item.specDetailList);
				const colors = [];
				const specValues = [];
				specs.forEach(spec => {
					if (!spec || typeof spec !== 'object') return;
					const ruleValue = spec.specValue || spec.ruleValue || spec.size || spec.sizeName || spec.spec || '';
					const colorValue = spec.subSpecValue || spec.color || spec.colorName || spec.subSpec || '';
					const specName = String(spec.specName || '').trim();
					const subSpecName = String(spec.subSpecName || '').trim();

					if (specName.indexOf('颜色') !== -1) {
						colors.push(ruleValue);
						specValues.push(colorValue);
					} else if (subSpecName.indexOf('颜色') !== -1) {
						colors.push(colorValue);
						specValues.push(ruleValue);
					} else {
						colors.push(colorValue);
						specValues.push(ruleValue);
					}
				});
				return {
					colors: this.normalizeListStyleValues(colors),
					specs: this.normalizeListStyleValues(specValues)
				};
			},
			normalizeListStyleValues(values) {
				const result = [];
				const seen = {};
				const emptyTokens = ['null', 'undefined', '默认', '默认规格', '默认颜色', '默认分类', '无', '暂无', '未分类', '请选择'];
				(values || []).forEach(value => {
					const text = this.normalizeListStyleVisibleText(value);
					if (!text || emptyTokens.indexOf(text) !== -1) return;
					if (seen[text]) return;
					seen[text] = true;
					result.push(text);
				});
				return result;
			},
			notifyOwnerProductAction(payload) {
				if (!payload || !payload.type) return;
				this.$emit('owner-product-action', payload);
				if (typeof this.reloadData === 'function') {
					try {
						this.reloadData(payload);
					} catch (e) {
						console.warn('[商品操作] reloadData 回调执行失败', e);
					}
				}
			},
			requireProductActionId(item) {
				const productId = this.getProductNavigationId(item);
				if (productId) return productId;
				uni.showToast({
					title: '商品信息异常，请刷新后重试',
					icon: 'none'
				});
				return '';
			},
			handleUpdate(item) {
				if (this.cleanupMode) return;
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				uni.navigateTo({
					url: `/subpages/shop/addProduct/addProduct?id=${productId}&from=shopHome`,
				});
			},
			handleDelete(item) {
				if (this.cleanupMode) return;
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				uni.showModal({
					title: "提示",
					content: "确定要删除该商品吗？",
						success: async (res) => {
						if (res.confirm) {
							try {
								const result = await this.$post(
									`/product/delete/${productId}`, {}, { showLoading: false }
								);
								if (isSuccessfulApiResponse(result)) {
									uni.showToast({ title: result.message || "删除成功", icon: "success" });
									this.notifyOwnerProductAction({ type: 'delete', productId });
								} else {
									uni.showToast({ title: (result && result.message) || "删除失败", icon: "none" });
								}
							} catch (error) {
								console.error('[商品操作] 删除失败', error);
								uni.showToast({ title: "删除失败，请稍后重试", icon: "none" });
							}
						}
					},
				});
			},
			async handleSticky(item) {
				if (this.cleanupMode) return;
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				if (!this._pinFlight) this._pinFlight = createSingleFlight();
				// 后端 /pin 是 toggle 语义：连点会把状态来回切，且提示按点击瞬间的快照算，
				// 快照过期后就会冒出与实际不符的"取顶成功"。同一商品在途的请求直接忽略。
				await this._pinFlight(productId, async () => {
					try {
						const result = await this.$post(`/product/${productId}/pin`, {}, { showLoading: false });
						if (isSuccessfulApiResponse(result)) {
							const wasPinned = item.isPinned == 1;
							// 以服务端回写的真实状态为准，避免连点后本地快照过期造成状态/提示错位
							const nextPinned = resolvePinnedState(result, wasPinned ? 0 : 1);
							this.$set(item, 'isPinned', nextPinned);
							uni.showToast({ title: nextPinned === 1 ? '置顶成功' : '取顶成功', icon: "success" });
							this.notifyOwnerProductAction({
								type: 'patch',
								productId,
								patch: { isPinned: nextPinned },
								moveToTop: nextPinned === 1,
								resortFromServer: nextPinned === 0
							});
						} else {
							uni.showToast({ title: (result && result.message) || "置顶失败", icon: "none" });
						}
					} catch (error) {
						console.error('[商品操作] 置顶失败', error);
						uni.showToast({ title: "置顶失败，请稍后重试", icon: "none" });
					}
				});
			},
			handleTakeOff(item) {
				if (this.cleanupMode) return;
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				uni.showModal({
					title: "提示",
					content: "确定要下架该商品吗？",
					success: async (res) => {
						if (res.confirm) {
							try {
								const result = await this.$post(
									`/product/${productId}/unpublish`, {}, { showLoading: false }
								);
								if (isSuccessfulApiResponse(result)) {
									this.$set(item, 'status', 2);
									uni.showToast({ title: result.message || "下架成功", icon: "success" });
									this.notifyOwnerProductAction({ type: 'patch', productId, patch: { status: 2 } });
								} else {
									uni.showToast({ title: (result && result.message) || "下架失败", icon: "none" });
								}
							} catch (error) {
								console.error('[商品操作] 下架失败', error);
								uni.showToast({ title: "下架失败，请稍后重试", icon: "none" });
							}
						}
					},
				});
			},
			async resolveRemoteImageToTempPath(remoteUrl, options = {}) {
				const {
					showFallbackToast = true
				} = options;
				const normalized = String(remoteUrl || '').trim();
				if (!normalized) return null;

				const directDownload = () =>
					new Promise((resolve, reject) => {
						uni.downloadFile({
							url: normalized,
							success: (res) => {
								if (res.statusCode === 200 && res.tempFilePath) {
									resolve(res.tempFilePath);
								} else {
									reject(new Error('downloadFile bad status'));
								}
							},
							fail: reject
						});
					});

				try {
					return await directDownload();
				} catch (e) {

					// 非本域或未配置 downloadFile 合法域名时走 服务端拉取
					try {
						const result = await this.$image.uploadFromUrl(normalized, 'images/product', 3, false, { showLoading: false });
						if (isSuccessfulApiResponse(result) && result.data) {
							const filePathOrUrl =
								result.data.filePath ?? result.data.path ?? result.data.url ?? '';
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
													reject(new Error('downloadFile bad status'));
												}
											},
											fail: reject
										});
									});
								}
							}
						}
					} catch (e2) {
						console.error('resolveRemoteImageToTempPath uploadFromUrl:', e2);
					}
				}

				// #ifdef H5
				try {
					if (showFallbackToast) {
						if (typeof window !== 'undefined' && window.open) {
							window.open(normalized, '_blank');
						}
						uni.showToast({
							title: '已在新标签页打开图片，可右键另存为',
							icon: 'none',
							duration: 3000
						});
					}
				} catch (e3) {}
				return false;
				// #endif

				// #ifndef H5
				try {
					uni.setClipboardData({
						data: normalized
					});
				} catch (e3) {}
				if (showFallbackToast) {
					uni.showToast({
						title: '图片链接已复制，请在系统浏览器中打开保存',
						icon: 'none',
						duration: 3500
					});
				}
				return false;
				// #endif
			},
			async handleCollect(item) {
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				const token = uni.getStorageSync('token');
				if (!token) {
					uni.showToast({
						title: '请先登录',
						icon: 'none',
						duration: 2000
					});
					setTimeout(() => {
						uni.navigateTo({
							url: '/subpages/login/login'
						});
					}, 1200);
					return;
				}
				try {
					uni.showLoading({
						title: '处理中...',
						mask: true
					});
					const res = await this.$post('/product/collect', {
						productId
					}, {
						showLoading: false
					});
					if (isSuccessfulApiResponse(res)) {
						const newStatus = !item.isCollected;
						this.$set(item, 'isCollected', newStatus);
						uni.hideLoading();
						uni.showToast({
							title: newStatus ? '收藏成功' : '取消收藏',
							icon: 'success',
							duration: 1500
						});
					} else {
						throw new Error((res && (res.message || res.msg)) || '操作失败');
					}
				} catch (error) {
					uni.hideLoading();
					uni.showToast({
						title: (error && (error.message || error.errMsg)) || '操作失败',
						icon: 'none'
					});
				}
			},
			handleContactShop() {
				this.$emit('chat-click');
			},
			/**
			 * 下载（适配小程序 / APP / H5）
			 */
			async handleDownload(item) {
				if (this.cleanupMode) return;
				if (!item) {
					uni.showToast({ title: '商品信息异常，请刷新后重试', icon: 'none' });
					return;
				}
				const images = this.getDownloadMediaItems(item);
				if (!images || images.length === 0) {
					uni.showToast({ title: '暂无图片', icon: 'none' });
					return;
				}

					const downloads = images.map(media => {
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
								if (isSuccessfulApiResponse(result) && result.data) {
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
					// #ifndef H5
					try {
						if (fallbackUrls.length) { uni.setClipboardData({ data: fallbackUrls.join('\n') }); }
					} catch (e) {}
					uni.showToast({
						title: '文件链接已复制，请在系统浏览器中打开保存',
						icon: 'none', duration: 3500
					});
					// #endif
				} else {
					uni.showToast({ title: '下载失败', icon: 'none' });
				}

				setTimeout(() => {
					this.copyText(item.description);
				}, 500);
			},
			handleTakeOn(item) {
				if (this.cleanupMode) return;
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				uni.showModal({
					title: "提示",
					content: "确定要上架该商品吗？",
					success: async (res) => {
						if (res.confirm) {
							try {
								const result = await this.$post(
									`/product/${productId}/publish`, {}, { showLoading: false }
								);
								if (isSuccessfulApiResponse(result)) {
									this.$set(item, 'status', 1);
									uni.showToast({ title: result.message || "上架成功", icon: "success" });
									this.notifyOwnerProductAction({ type: 'patch', productId, patch: { status: 1 } });
								} else {
									uni.showToast({ title: (result && result.message) || "上架失败", icon: "none" });
								}
							} catch (error) {
								console.error('[商品操作] 上架失败', error);
								uni.showToast({ title: "上架失败，请稍后重试", icon: "none" });
							}
						}
					},
				});
			},
			// 当前排序口径是否为"按发布时间"
			isCreatedSortMode() {
				return String(this.sortType || '').trim().toLowerCase() === 'created';
			},
			// 商品是否属于"今天"时间组（按当前口径的分天键判断）。
			// 按发布时间排序下"今天组"即列表最前的时间组，仅组内商品支持刷新移动（后端同规则校验）。
			isProductInTodayGroup(item) {
				const date = this.getProductDate(item);
				if (!date || Number.isNaN(date.getTime())) return false;
				const now = new Date();
				return date.getFullYear() === now.getFullYear() &&
					date.getMonth() === now.getMonth() &&
					date.getDate() === now.getDate();
			},
			async handleRefresh(item) {
				if (this.cleanupMode) return;
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				const byCreated = this.isCreatedSortMode();
				// 按发布时间排序：位置由 create_time 决定，非"今天"组的商品不允许跨组移动，只保留原地刷新
				const canMoveWithinDay = !byCreated || this.isProductInTodayGroup(item);
				const options = [];
				if (canMoveWithinDay) {
					options.push('刷新到顶部', '刷新到附近', '刷新至指定位置');
				}
				options.push('原地刷新');
				uni.showActionSheet({
					itemList: options,
					success: ({ tapIndex }) => {
						const label = options[tapIndex];
						//：选参照商品把刷新的商品插到其前/后（弹层由宿主页 user.vue 承载）
						if (label === '刷新至指定位置') {
							this.notifyOwnerProductAction({ type: 'refresh-position-request', productId });
							return;
						}
						if (label === '刷新到附近') {
							if (byCreated) {
								// created 口径："附近"= 同组下一条商品之后，服务端精确写 create_time 落位
								this.refreshNearWithinDayGroup(item, productId);
								return;
							}
							this.doRefreshProduct(item, productId, 'near', false);
							return;
						}
						this.doRefreshProduct(item, productId, label === '刷新到顶部' ? 'top' : 'stay', byCreated);
					}
				});
			},
			// created 口径的"刷新到附近"：取同组（同一天）中紧随其后的商品作为参照，
			// 刷到它后面；已是组内最后一条时退化为原地刷新。
			refreshNearWithinDayGroup(item, productId) {
				const list = Array.isArray(this.displayList) ? this.displayList : [];
				const dayKey = this.getListStyleDayKey(item);
				const startIndex = list.indexOf(item);
				let target = null;
				if (startIndex >= 0) {
					for (let i = startIndex + 1; i < list.length; i++) {
						const candidate = list[i];
						if (!candidate || candidate.id == null) continue;
						if (String(candidate.id) === String(productId)) continue;
						if (this.isListStylePinned(candidate)) continue;
						if (this.getListStyleDayKey(candidate) !== dayKey) continue;
						target = candidate;
						break;
					}
				}
				if (!target || target.id == null) {
					this.doRefreshProduct(item, productId, 'stay', true);
					return;
				}
				this.refreshProductToPosition(item, productId, target, 'after');
			},
			// created 口径的精确落位刷新（写 create_time = 目标发布时间 ±1s），成功后本地镜像同样的落点
			async refreshProductToPosition(item, productId, target, position) {
				try {
					const result = await this.$post(
						`/product/${productId}/refresh`,
						{ targetProductId: target.id, position, sortType: 'created' },
						{ showLoading: false }
					);
					if (isSuccessfulApiResponse(result)) {
						const now = Date.now();
						const baseDate = this.parseProductDate(
							target.createTime || target.create_time || target.relaCreateTime || target.rela_create_time
						);
						let patchMs = baseDate ? baseDate.getTime() : now;
						patchMs = position === 'before' ? Math.min(patchMs + 1000, now) : patchMs - 1000;
						// 镜像后端钳制：不跨出今天
						const dayStart = new Date(now);
						dayStart.setHours(0, 0, 0, 0);
						if (patchMs < dayStart.getTime()) patchMs = dayStart.getTime();
						const patch = {
							createTime: patchMs,
							create_time: patchMs,
							createdAt: patchMs,
							created_at: patchMs,
							relaCreateTime: patchMs,
							rela_create_time: patchMs,
							updateTime: now,
							update_time: now
						};
						Object.keys(patch).forEach((key) => this.$set(item, key, patch[key]));
						this.notifyOwnerProductAction({
							type: 'refresh',
							productId,
							patch,
							moveTargetId: String(target.id),
							movePosition: position === 'before' ? 'before' : 'after'
						});
					} else {
						uni.showToast({ title: (result && result.message) || '刷新失败', icon: 'none' });
					}
				} catch (error) {
					console.error('刷新商品失败', error);
					uni.showToast({ title: '刷新失败，请稍后重试', icon: 'none' });
				}
			},
			async doRefreshProduct(item, productId, refreshMode, byCreated) {
				try {
					// created 口径的"原地刷新"按 updated 提交（只动 update_time，发布时间排序下位置不变）；
					// 其余按当前口径提交：created → 服务端写 create_time=now（今天组内置顶）
					const bodySortType = byCreated && refreshMode !== 'stay' ? 'created' : 'updated';
					const result = await this.$post(
						`/product/${productId}/refresh`, { sortType: bodySortType }, {
							showLoading: false,
						}
					);
					if (isSuccessfulApiResponse(result)) {
						const now = Date.now();
						let patch;
						if (byCreated && refreshMode !== 'stay') {
							// created 口径常规刷新 = 重新发布：create_time=now，商品移到今天组最前（与服务端同口径）
							patch = {
								createTime: now,
								create_time: now,
								createdAt: now,
								created_at: now,
								relaCreateTime: now,
								rela_create_time: now,
								updateTime: now,
								update_time: now
							};
						} else {
							patch = { updateTime: now, update_time: now };
						}
						Object.keys(patch).forEach((key) => this.$set(item, key, patch[key]));
						this.notifyOwnerProductAction({
							type: 'refresh',
							productId,
							patch,
							moveToTop: refreshMode === 'top',
							moveNearby: refreshMode === 'near'
						});
					} else {
						uni.showToast({
							title: result.message || "刷新失败",
							icon: "none",
						});
					}
				} catch (error) {
					console.error('刷新商品失败', error);
					uni.showToast({
						title: "刷新失败",
						icon: "none",
					});
				}
			},
			handleMore(item) {
				if (this.cleanupMode) return;
				uni.showActionSheet({
					itemList: ["删除", "下架", "置顶", "刷新"],
					success: ({
						tapIndex
					}) => {
						switch (tapIndex) {
							case 0:
								this.handleDelete(item);
								break;
							case 1:
								this.handleTakeOff(item);
								break;
							case 2:
								this.handleSticky(item);
								break;
							case 3:
								this.handleRefresh(item);
								break;
							default:
								break;
						}
					},
				});
			},
			onCart(item) {
				uni.showToast({
					title: "加入购物车: " + item.title,
					icon: "none",
				});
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
						stock: productItem.inventory == null || String(productItem.inventory).trim() === '' ? 999 : productItem.inventory,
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
						stock: productItem.inventory == null || String(productItem.inventory).trim() === '' ? 999 : productItem.inventory,
						image: []
					}]);
				}
				this.currentProduct = productItem;
				return productItem;
			},
			onAddToCart(item) {
				if (this.cleanupMode) return;
				const productItem = this.prepareSpecProduct(item);
				if (!productItem) return;
				this.$emit("open-spec", { item: productItem, mode: "cart" });
			},
			handleAddToCartSuccess(productData) {
				console.log('[添加购物车] 成功:', productData);
			},
			getImageUrl(img) {
				if (!img) return '';
				if (typeof img === 'object' && !Array.isArray(img)) {
					img = img.fileType === 'video'
						? (img.filePath ?? img.fileUrl ?? img.path ?? img.url ?? img.src ?? '')
						: (img.url ?? img.src ?? img.path ?? img.filePath ?? img.image ?? img.img ?? img.fileUrl ?? img.coverUrl ?? img.thumbUrl ?? '');
				}
				return img ? normalizeImageUrl(img, this.uploadsrc) : '';
			},
			getListThumbUrl(img) {
				const url = this.getImageUrl(img);
				if (!url) return '';
				return getSzwegoGridThumbUrl(buildListThumbUrl(url, this.uploadsrc, 320) || url);
			},
			getAvatarUrl(avatarName) {
				return avatarName ? normalizeImageUrl(avatarName, this.uploadsrc) :
					'https://qaw.wwyxc.xyz/api/files/images/public/avatar.png';
			},
			getMomentsAvatar(item) {
				const direct = this.shopAvatar || (item && (item.userAvatar || item.avatarUrl || item.avatar || item.shopLogo || item.ownerAvatar));
				if (direct) return this.getImageUrl(direct) || direct;
				if (item && item.avatarName) return this.getAvatarUrl(item.avatarName);
				return this.getAvatarUrl('');
			},
			getMomentsName(item) {
				const name = this.shopName || (item && (item.userNickname || item.nickname || item.shopName || item.ownerNickname));
				return name || '店主动态';
			},
			shouldShowMomentsVip(item) {
				const explicitVip = this.shopVip === true || this.shopVip === 1 || this.shopVip === '1' || this.shopVip === 'true';
				const itemVip = item && (item.isVip || item.vip || item.userVip || item.isMemberVip);
				const itemVipActive = itemVip === true || itemVip === 1 || itemVip === '1' || itemVip === 'true';
				return !!(explicitVip || this.shopVipIcon || itemVipActive || (item && (item.vipIconUrl || item.userVipIconUrl)));
			},
			getMomentsVipIcon(item) {
				const direct = this.shopVipIcon || (item && (item.vipIconUrl || item.userVipIconUrl || item.svipIconUrl));
				return direct ? (this.getImageUrl(direct) || direct) : '/static/viptag.png';
			},
			getMomentsLocationText(item) {
				if (!item) return '';
				const value = item.locationName || item.location || item.cityName || item.city || item.address || item.provinceName || item.province;
				return value ? String(value).trim() : '';
			},
			getMomentsIntroText(item) {
				if (!item) return '';
				const chunks = [item.name, item.description]
					.map(value => this.normalizeListStyleVisibleText(value))
					.filter(Boolean);
				if (!chunks.length) return '';
				if (chunks.length > 1 && chunks[0] === chunks[1]) return chunks[0];
				return chunks.join('\n');
			},
			hasMomentsCopy(item) {
				return !!this.getMomentsIntroText(item);
			},
			shouldTruncateMomentsText(item) {
				return this.getMomentsIntroText(item).length > 90;
			},
			isMomentsTextExpanded(item) {
				return !!(item && item.__momentsTextExpanded);
			},
			getMomentsDisplayText(item) {
				const text = this.getMomentsIntroText(item);
				if (!text || this.isMomentsTextExpanded(item) || text.length <= 90) return text;
				return text.substring(0, 90);
			},
			toggleMomentsText(item) {
				if (!item) return;
				this.$set(item, '__momentsTextExpanded', !this.isMomentsTextExpanded(item));
			},
			getMomentsPriceValue(item) {
				const text = this.getDisplayPriceText(item);
				if (!text) return '';
				return String(text).replace(/^[¥￥]\s*/, '').trim();
			},

			// --- Share & Poster Logic Synced from DynamicList.vue ---

			async handleQuickShare(item) {
				if (this.cleanupMode) return;
				if (!this.requireProductActionId(item)) return;
				// 检查登录状态
				const token = uni.getStorageSync('token');
				if (!token && !isShareShopSession()) {
					uni.showToast({
						title: '请先登录',
						icon: 'none'
					});
					return;
				}

				this.currentShareItem = item;
				this.shareImageUrl = ''; // 重置
				// this.generateShareImage(item);
				this.$emit('open-share-panel', item);
			},
			markProductShared(item) {
				if (!this.isOwnerView || !item) return;
				const sharedAt = new Date().toISOString();
				this.$set(item, 'lastSharedAt', sharedAt);
				const productId = this.getProductNavigationId(item);
				if (productId) {
					this.notifyOwnerProductAction({
						type: 'patch',
						productId,
						patch: { lastSharedAt: sharedAt }
					});
				}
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
				const images = this.parseSpecList(this.currentShareItem.imageList);
				let imageUrl = images && images.length > 0 ? this.getImageUrl(images[0]) : '/static/share.jpg';
				// 如果有合成的带价格的分享图，优先使用
				if (this.shareImageUrl) {
					imageUrl = this.shareImageUrl;
				}

				const path = buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
					id: getProductId(this.currentShareItem) || this.getProductNavigationId(this.currentShareItem),
					userId: this.userId || getProductOwnerId(this.currentShareItem) || '',
					shopLink: this.getOwnerShareShopLink(),
					from: 'share'
				});
				const priceText = this.hasVisiblePrice(this.currentShareItem) ? this.getDisplayPriceText(this
					.currentShareItem) : '';
				const title = priceText ? `【￥${priceText}】${this.currentShareItem.name || '商品分享'}` : (this.currentShareItem
					.name || '商品分享');
				return {
					title,
					desc: this.currentShareItem.description || '分享一个好商品',
					imageUrl,
					path
				};
			},
			isBuyVisible(item) {
				return !this.isOwnerView && this.hasVisiblePrice(item);
			},
			isSingleAction(item) {
				return !this.isBuyVisible(item);
			},

			async generateShareImage(item) {
				if (this.isGeneratingShareImage) return;
				this.isGeneratingShareImage = true;
				try {
					const images = this.parseSpecList(item.imageList);
					const rawImageUrl = images && images.length > 0 ? this.getImageUrl(images[0]) : '';
					if (!rawImageUrl) {
						this.isGeneratingShareImage = false;
						return;
					}

					// 画布尺寸 500x400 (5:4 比例，微信分享卡片标准)
					const canvasW = 500;
					const canvasH = 400;
					// 底部预留高度给价格
					const footerH = 80;
					// 图片区域高度
					const imageH = canvasH - footerH;

					const ctx = uni.createCanvasContext('shareCanvas', this);

					// 1. 绘制白色背景
					ctx.setFillStyle('#ffffff');
					ctx.fillRect(0, 0, canvasW, canvasH);

					// 2. 绘制图片 (Aspect Fill 填充到上方区域)
					const imgInfo = await this.getImageInfo(rawImageUrl);
					// 计算裁剪以填充图片区域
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

					// 3. 绘制价格标签 (底部区域)
					if (this.hasVisiblePrice(item)) {
						const priceText = `¥${this.getDisplayPriceText(item)}`;

						// 绘制价格文字
						ctx.setFillStyle('#e64340'); // 红色
						ctx.setFontSize(40);
						ctx.font = 'bold 40px sans-serif';

						// 垂直居中
						ctx.fillText(priceText, 20, imageH + 55);
					}

					// 绘制完成
					ctx.draw(false, () => {
						setTimeout(() => {
							uni.canvasToTempFilePath({
								canvasId: 'shareCanvas',
								width: canvasW,
								height: canvasH,
								destWidth: canvasW,
								destHeight: canvasH,
								success: (res) => {
									console.log('分享图生成成功:', res.tempFilePath);
									this.shareImageUrl = res.tempFilePath;
									// 将生成的图片路径写入 item，以便父页面 onShareAppMessage 获取
									this.$set(item, 'shareImage', res.tempFilePath);
									if (this.currentShareItem && this.currentShareItem
										.id === item.id) {
										this.$set(this.currentShareItem, 'shareImage', res
											.tempFilePath);
									}
									this.isGeneratingShareImage = false;
								},
								fail: (err) => {
									console.error('分享图生成失败:', err);
									this.isGeneratingShareImage = false;
								}
							}, this);
						}, 200);
					});

				} catch (e) {
					console.error('生成分享图异常:', e);
					this.isGeneratingShareImage = false;
				}
			},

			// 分享给好友
			shareToFriend() {
				if (!this.currentShareItem) return;

				// 构建分享数据
				const shareData = this.prepareShareData();
				if (!shareData) return;

				// #ifdef MP-WEIXIN
				uni.showShareMenu({
					withShareTicket: true,
					menus: ['shareAppMessage', 'shareTimeline']
				});
				this.$emit('set-share-data', {
					title: shareData.title,
					path: shareData.path,
					imageUrl: shareData.imageUrl
				});
				uni.showToast({
					title: '请点击右上角分享',
					icon: 'none',
					duration: 2000
				});
				return;
				// #endif

				// 调用微信分享给好友
				uni.share({
					provider: "weixin",
					scene: "WXSceneSession", // 分享到好友
					type: 0,
					title: shareData.title,
					summary: shareData.desc,
					imageUrl: shareData.imageUrl,
					href: shareData.path,
					success: () => {
						this.markProductShared(this.currentShareItem);
						uni.showToast({
							title: "已分享给好友",
							icon: "success"
						});
					},
					fail: (err) => {
						console.error('分享失败:', err);
						uni.showToast({
							title: "分享失败",
							icon: "none"
						});
					}
				});
			},

			// 分享到朋友圈
			shareToMoment() {
				if (!this.currentShareItem) return;

				const shareData = this.prepareShareData();
				if (!shareData) return;

				// #ifdef MP-WEIXIN
				uni.showShareMenu({
					withShareTicket: true,
					menus: ['shareAppMessage', 'shareTimeline']
				});
				this.$emit('set-share-data', {
					title: shareData.title,
					path: shareData.path,
					imageUrl: shareData.imageUrl
				});
				uni.showToast({
					title: '请点击右上角分享 -> 分享到朋友圈',
					icon: 'none',
					duration: 2000
				});
				return;
				// #endif

				// 调用微信分享到朋友圈
				uni.share({
					provider: "weixin",
					scene: "WXSenceTimeline", // 分享到朋友圈
					type: 0,
					title: shareData.title,
					imageUrl: shareData.imageUrl,
					success: () => {
						this.markProductShared(this.currentShareItem);
						uni.showToast({
							title: "已分享到朋友圈",
							icon: "success"
						});
					},
					fail: (err) => {
						console.error('分享失败:', err);
						uni.showToast({
							title: "分享失败",
							icon: "none"
						});
					}
				});
			},

			copyFriendLink() {
				if (!this.currentShareItem) return;
				const url = `/subpages/shop/productDetail/productDetail?id=${this.currentShareItem.id}`;
				uni.setClipboardData({
					data: url,
					success: () => {
						uni.showToast({
							title: '链接已复制',
							icon: 'success'
						});
					}
				});
				this.closeSharePopup();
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
			async uploadMediaListForTransfer(rawList) {
				const inputList = this.normalizeMediaListInputForTransfer(rawList);
				const list = (inputList || []).filter(Boolean).slice(0, 9);
				if (!list.length) return {
					uploadedList: [],
					uploadedDocIds: []
				};

				const metaFromBatchSlotItem = (slot) => {
					if (!slot || !slot.success || !slot.data) return {
						docId: null,
						filePathOrUrl: ''
					};
					const upRes = slot.data;
					const d = upRes.data;
					let first = null;
					if (Array.isArray(d) && d[0]) first = d[0];
					else if (d && d.data && Array.isArray(d.data) && d.data[0]) first = d.data[0];
					else if (d && typeof d === 'object' && !Array.isArray(d) && (d.docId || d.fileUrl || d
							.filePath)) first = d;
					if (!first) return {
						docId: null,
						filePathOrUrl: ''
					};
					const docId = first.docId ?? first.id ?? null;
					const filePathOrUrl = first.filePath ?? first.fileUrl ?? first.path ?? first.url ?? '';
					return {
						docId,
						filePathOrUrl
					};
				};

				const rows = await Promise.all(
					list.map(async (raw, index) => {
						const normalizedUrl = this.getImageUrl(raw);
						if (!normalizedUrl || typeof normalizedUrl !== 'string') return {
							index,
							skip: true
						};
						const trimmed = normalizedUrl.trim();
						if (!trimmed) return {
							index,
							skip: true
						};
						let temp = null;
						try {
							temp = await this.downloadToTemp(trimmed);
						} catch (e) {}
						return {
							index,
							trimmed,
							temp,
							skip: false
						};
					})
				);

				const slotResults = new Map();

				const noTemp = rows.filter((r) => !r.skip && !r.temp);
				await Promise.all(
					noTemp.map(async (r) => {
						try {
							const result = await this.$image.uploadFromUrl(r.trimmed, 'images/product', 3);
							if (isSuccessfulApiResponse(result) && result.data) {
								const docId = result.data.docId ?? result.data.id ?? null;
								const filePathOrUrl =
									result.data.filePath ??
									result.data.path ??
									result.data.fileUrl ??
									result.data.url ??
									'';
								const n = Number(docId);
								if (Number.isFinite(n) && n > 0 && filePathOrUrl) {
									slotResults.set(r.index, {
										n,
										displayUrl: this.getImageUrl(filePathOrUrl)
									});
								}
							}
						} catch (e2) {}
					})
				);

				const tempRows = rows.filter((r) => !r.skip && r.temp);
				if (tempRows.length) {
					try {
						const batchResult = await this.$image.uploadMultiple(
							'/local-file/upload/batch',
							tempRows.map((r) => r.temp), {
								path: 'images/product',
								sourceType: 3
							}, {
								showLoading: false,
								continueOnError: true
							}
						);
						await Promise.all(
							tempRows.map(async (r, i) => {
								const slot = batchResult.data[i];
								let meta = metaFromBatchSlotItem(slot);
								const ok =
									slot &&
									slot.success &&
									Number(meta.docId) > 0 &&
									meta.filePathOrUrl;
								if (!ok) {
									try {
										const upRes = await this.$image.upload(
											'/local-file/upload/dto',
											r.temp, {
												path: 'images/product',
												sourceType: 3
											}, {
												showLoading: false
											}
										);
										if (upRes && upRes.data) {
											meta = {
												docId: upRes.data.docId ?? upRes.data.id ?? null,
												filePathOrUrl: upRes.data.fileUrl ??
													upRes.data.filePath ??
													upRes.data.path ??
													upRes.data.url ??
													'',
											};
										}
									} catch (e2) {}
								}
								const n = Number(meta.docId);
								if (Number.isFinite(n) && n > 0 && meta.filePathOrUrl) {
									slotResults.set(r.index, {
										n,
										displayUrl: this.getImageUrl(meta.filePathOrUrl)
									});
								}
							})
						);
					} catch (batchErr) {
						await Promise.all(
							tempRows.map(async (r) => {
								if (slotResults.has(r.index)) return;
								try {
									const upRes = await this.$image.upload(
										'/local-file/upload/dto',
										r.temp, {
											path: 'images/product',
											sourceType: 3
										}, {
											showLoading: false
										}
									);
									if (upRes && upRes.data) {
										const docId = upRes.data.docId ?? upRes.data.id ?? null;
										const filePathOrUrl =
											upRes.data.fileUrl ??
											upRes.data.filePath ??
											upRes.data.path ??
											upRes.data.url ??
											'';
										const n = Number(docId);
										if (Number.isFinite(n) && n > 0 && filePathOrUrl) {
											slotResults.set(r.index, {
												n,
												displayUrl: this.getImageUrl(filePathOrUrl)
											});
										}
									}
								} catch (e) {}
							})
						);
					}
				}

				const sorted = [...slotResults.entries()].sort((a, b) => a[0] - b[0]);
				const uploadedList = [];
				const uploadedDocIds = [];
				for (const [, v] of sorted) {
					uploadedDocIds.push(v.n);
					uploadedList.push(v.displayUrl);
				}

				return {
					uploadedList,
					uploadedDocIds: uploadedDocIds.filter(Boolean),
				};
			},
			async cacheTransferMediaForItem(item, opts = {}) {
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
				const rawDetailList = item.detailList ?? item.detailImages ?? item.detailImageList ?? '';

				const silent = opts.silent === true;
				if (!silent) {
					uni.showLoading({
						title: '转存图片中...',
						mask: true
					});
				}
				try {
					const [imagesRes, detailRes] = await Promise.all([
						this.uploadMediaListForTransfer(rawImageList),
						this.uploadMediaListForTransfer(rawDetailList),
					]);

					uni.setStorageSync(storageKey, {
						imageList: imagesRes.uploadedList,
						detailList: detailRes.uploadedList,
						imageDocIds: imagesRes.uploadedDocIds,
						detailDocIds: detailRes.uploadedDocIds,
						mainImageDocId: imagesRes.uploadedDocIds && imagesRes.uploadedDocIds.length ? imagesRes
							.uploadedDocIds[0] : null,
						__mediaUploaded: true,
						__mediaUploadedAt: Date.now(),
					});
				} catch (e) {
					throw e;
				} finally {
					if (!silent) {
						uni.hideLoading();
					}
				}
			},
			async ontRansfer(item) {
				if (this.cleanupMode) return;
				const productId = this.requireProductActionId(item);
				if (!productId) return;
				// 需求 8：一键转存必须在“未登录”提示之前先走访客门控；
				// 模式2 用带 transferId 的转存页路径，目标小程序可直接打开当前商品。
				const transferUrl = `/subpages/shop/transferProduct/transferProduct?transferId=${encodeURIComponent(productId)}&userId=${encodeURIComponent(this.userId || '')}`;
				if (typeof this.guestLoginGuard === 'function' &&
					!this.guestLoginGuard('transfer', { pathOverride: transferUrl })) return;
				const token = uni.getStorageSync('token');
				if (!token) {
					uni.showToast({
						title: '请先登录',
						icon: 'none'
					});
					return;
				}

				const currentUserId = uni.getStorageSync('userId') || uni.getStorageSync('id');
				const ownerId = item?.createUserId || item?.createUserID || item?.userId || item?.ownerId;
				if (ownerId && currentUserId && String(ownerId) === String(currentUserId)) {
					uni.showToast({
						title: '这是您自己的商品',
						icon: 'none'
					});
					return;
				}

				const displayPriceText = this.getDisplayPriceText(item);
				const displayPriceNum = Number.isFinite(Number(item && item.displayPriceNum)) ?
					Number(item.displayPriceNum) :
					(Number.isFinite(Number(item && item.priceNum)) ? Number(item.priceNum) : 0);
				const displayPriceLabel = item && item.displayPriceLabel !== undefined && item.displayPriceLabel !==
					null ?
					String(item.displayPriceLabel) : '';

				const query = [
					`transferId=${encodeURIComponent(productId)}`,
					`displayPrice=${encodeURIComponent(displayPriceText || '')}`,
					`displayPriceNum=${encodeURIComponent(displayPriceNum || 0)}`,
					`displayPriceLabel=${encodeURIComponent(displayPriceLabel || '')}`,
					`userId=${encodeURIComponent(this.userId || '')}`,
				].join('&');

				// this.cacheTransferMediaForItem(item, {
				// 	silent: true
				// }).catch(() => {});

				uni.navigateTo({
					url: `/subpages/shop/transferProduct/transferProduct?${query}`
				});
			},
			onBuy(item) {
				if (this.cleanupMode) return;
				if (!this.requireProductActionId(item)) return;
				const productItem = this.prepareSpecProduct(item);
				if (!productItem) return;
				this.$emit("open-spec", { item: productItem, mode: "buy" });
			},
			//根据输入的数组，计算得到一个IMG对象 list为图片list index为要获取的图片位置，location为获取封面还是原文件
			getProductMediaSource(item) {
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
					item.videoUrl,
				];
				for (let i = 0; i < candidates.length; i++) {
					const value = candidates[i];
					if (value === undefined || value === null) continue;
					if (Array.isArray(value) && value.length) return value;
					if (!Array.isArray(value) && typeof value === 'object') return value;
					if (typeof value === 'string') {
						const trimmed = value.trim();
						if (trimmed && trimmed !== '[]') return trimmed;
					}
				}
				return [];
			},
			getDownloadMediaItems(item) {
				const source = this.getProductMediaSource(item);
				return this.parseSpecList(source).slice();
			},
			getProductThumbnailMediaSource(item) {
				if (!item) return null;
				const candidates = [
					item.imageListThumbnail,
					item.mainImageThumbnail,
				];
				for (let i = 0; i < candidates.length; i++) {
					const value = candidates[i];
					if (value === undefined || value === null) continue;
					if (Array.isArray(value) && value.length) return value;
					if (!Array.isArray(value) && typeof value === 'object') return value;
					if (typeof value === 'string') {
						const trimmed = value.trim();
						if (trimmed && trimmed !== '[]') return trimmed;
					}
				}
				return null;
			},
			getProductMediaCards(item) {
				const originalSource = this.getProductMediaSource(item);
				const thumbnailSource = this.getProductThumbnailMediaSource(item);
				const itemCache = item && typeof item === 'object' ? this._mediaCardsByItem : null;
				if (itemCache) {
					const cached = itemCache.get(item);
					if (cached && cached.thumbnailSource === thumbnailSource && cached.originalSource === originalSource) {
						return cached.cards;
					}
					const cards = this.buildProductMediaCards(originalSource, thumbnailSource);
					itemCache.set(item, {
						thumbnailSource,
						originalSource,
						cards
					});
					return cards;
				}

				const cacheKey = this.getProductMediaCacheKey(item, thumbnailSource || originalSource);
				const cache = this._mediaCardsCache || (this._mediaCardsCache = Object.create(null));
				if (cacheKey && cache[cacheKey]) {
					return cache[cacheKey];
				}
				const cards = this.buildProductMediaCards(originalSource, thumbnailSource);
				if (cacheKey) {
					cache[cacheKey] = cards;
				}
				return cards;
			},
			// 缩略图字段只是加速用的可选字段（后端不落库、按需生成）：
			// 1) 解析不出任何可用图片时回退原图列表，避免多图商品整行没有图片；
			// 2) 缩略图张数少于原图列表时（例如只下发了 mainImageThumbnail）同样回退，
			//    避免多图商品被压成一张图、进而被当成"单图商品"塞进横向图片行。
			buildProductMediaCards(originalSource, thumbnailSource) {
				const useThumbnail = !!thumbnailSource && thumbnailSource !== originalSource;
				if (!useThumbnail) {
					return this.praseImageListToObjList(originalSource, originalSource);
				}
				const thumbnailCards = this.praseImageListToObjList(thumbnailSource, originalSource);
				if (!thumbnailCards.length) {
					return this.praseImageListToObjList(originalSource, originalSource);
				}
				const originalCards = this.praseImageListToObjList(originalSource, originalSource);
				return originalCards.length > thumbnailCards.length ? originalCards : thumbnailCards;
			},
			getProductMediaCacheKey(item, sourceArg) {
				if (!item) return '';
				const id = item.id || item.productId || item.product_id || item.relaId || item.rela_id || '';
				const source = sourceArg === undefined ? this.getProductMediaSource(item) : sourceArg;
				let sourceKey = '';
				if (typeof source === 'string') {
					sourceKey = source;
				} else if (Array.isArray(source)) {
					sourceKey = source.map(media => {
						if (typeof media === 'string') return media;
						if (!media || typeof media !== 'object') return String(media || '');
						return media.url || media.fileUrl || media.filePath || media.path || media.coverUrl || media.thumbUrl || media.poster || JSON.stringify(media);
					}).join('|');
				} else if (source && typeof source === 'object') {
					sourceKey = source.url || source.fileUrl || source.filePath || source.path || JSON.stringify(source);
				}
				if (!id && !sourceKey) return '';
				return `${id || 'item'}::${sourceKey}`;
			},
			praseImageListToObjList(listStr, originalListStr) {
				const list = parseMediaList(listStr);
				const originalList = parseMediaList(originalListStr);
				let result = []
				for (var i = 0; i < list.length; i++) {
					const rawItem = list[i];
					const tempUrl = this.getImageUrl(rawItem)
					if (!tempUrl) continue;
					const originalItem = originalList[i] || rawItem;
					const originalUrl = this.getImageUrl(originalItem) || tempUrl;
					const isVideoMedia = media => String((media && media.fileType) || '').toLowerCase() === 'video' || getMediaType(media, this.uploadsrc) === 'video';
					const isVideo = isVideoMedia(originalItem) || isVideoMedia(rawItem);
					if (isVideo) {
						// 缩略图可为JPEG，但预览与播放必须仍指向原始视频。
						const videoUrl = isVideoMedia(originalItem) ? originalUrl : tempUrl;
						const explicitMedia = [originalItem, rawItem].find(media => media && typeof media === 'object' &&
							(media.coverUrl || media.thumbUrl || media.poster || media.thumbnailUrl || media.cover));
						const generatedCoverUrl = this.getVideoCoverUrl(videoUrl);
						const thumbnailCoverUrl = !this.isVideoUrl(tempUrl) && (originalUrl !== tempUrl || !isVideoMedia(rawItem)) ? tempUrl : '';
						const coverUrl = explicitMedia ? this.getVideoCoverUrl(explicitMedia)
							: (thumbnailCoverUrl || this.getVideoCoverUrl(rawItem) || generatedCoverUrl);
						result.push({
							fileUrl: videoUrl,
							coverUrl: coverUrl, //封面地址
							coverFallbackUrl: coverUrl && coverUrl !== generatedCoverUrl ? generatedCoverUrl : '',
							fileType: "video"
						})
					} else {
						result.push({
							fileUrl: this.getListThumbUrl(tempUrl),
							originalFileUrl: originalUrl,
							coverUrl: "", //封面地址
							fileType: "image"
						})
					}
				}
				return result;
			},

		},
	};
</script>

<style lang="scss" scoped>


	@import "@/style/empty.scss";

	// 上次发布定位：新发布角标样式已停用
	// .prod-card--new-publish {
	// 	position: relative;
	// 	animation: prodNewCardFlash 2s ease-in-out 1;
	// }

	// .prod-new-badge {
	// 	position: absolute;
	// 	top: 12rpx;
	// 	right: 12rpx;
	// 	z-index: 6;
	// 	padding: 4rpx 12rpx;
	// 	font-size: 20rpx;
	// 	line-height: 1.4;
	// 	color: #fff;
	// 	background: #ff3b30;
	// 	border-radius: 8rpx;
	// 	box-shadow: 0 2rpx 8rpx rgba(255, 59, 48, 0.4);
	// }

	// @keyframes prodNewCardFlash {
	// 	0% {
	// 		box-shadow: 0 0 0 0 rgba(52, 117, 245, 0.35);
	// 	}
	// 	50% {
	// 		box-shadow: 0 0 0 8rpx rgba(52, 117, 245, 0.25),
	// 			0 12rpx 28rpx rgba(52, 117, 245, 0.18);
	// 	}
	// 	100% {
	// 		box-shadow: 0 0 0 0 rgba(52, 117, 245, 0);
	// 	}
	// }

	/* 包含商品卡片的分享弹窗样式 */
	.share-popup {
		position: fixed;
		top: 0;
		left: 0;
		right: 0;
		bottom: 0;
		background-color: rgba(0, 0, 0, 0.5);
		z-index: 1000;
		display: flex;
		align-items: flex-end;
		justify-content: center;
	}

	.share-card-container {
		width: 100%;
		max-width: 750rpx;
		background-color: #fff;
		border-radius: 32rpx 32rpx 0 0;
		overflow: hidden;
		box-shadow: 0 -10rpx 30rpx rgba(0, 0, 0, 0.1);
		display: flex;
		flex-direction: column;
	}

	/* 商品卡片容器 */
	.product-card-wrapper {
		display: flex;
		justify-content: center;
		padding: 40rpx 30rpx 30rpx;
		// z-index:1000;
	}

	/* 商品卡片样式 */
	.product-card {
		width: 100%;
		max-width: 500rpx;
		background: #fff;
		border-radius: 20rpx;
		padding: 30rpx;
		// box-shadow: 0 8rpx 20rpx rgba(0, 0, 0, 0.1);
		border: 1rpx solid #f0f0f0;
		position: fixed;
		top: 30%
	}

	.product-card-header {
		// display: flex;
		align-items: center;
	}

	.product-card-image {
		width: 430rpx;
		height: 300rpx;
		border-radius: 16rpx;
		margin-top: 20rpx;
		// margin-right: 24rpx;
		background-color: #f8f8f8;
	}

	.product-card-info {
		flex: 1;
		min-width: 0;
	}

	.product-card-title {
		font-size: 30rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 12rpx;
		overflow: hidden;
		text-overflow: ellipsis;
		display: -webkit-box;
		-webkit-line-clamp: 2;
		-webkit-box-orient: vertical;
	}

	.product-card-price {
		font-size: 34rpx;
		color: #e64340;
		font-weight: bold;
		margin-bottom: 8rpx;
	}

	.product-card-desc {
		font-size: 24rpx;
		color: #666;
		line-height: 1.4;
	}

	/* 分享区域放在底部 */
	.share-actions-bottom {
		background-color: #fff;
		border-top: 1rpx solid #f0f0f0;
		padding: 0 30rpx 20rpx;
	}

	.share-title-row {
		padding: 30rpx 0 20rpx;
		text-align: center;
	}

	.share-title {
		font-size: 30rpx;
		font-weight: bold;
		color: #333;
	}

	.share-grid {
		display: grid;
		grid-template-columns: repeat(3, 1fr);
		gap: 30rpx;
		margin-bottom: 20rpx;
	}

	.share-grid-item {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
	}

	.grid-icon-wrapper {
		width: 100rpx;
		height: 100rpx;
		border-radius: 50%;
		display: flex;
		align-items: center;
		justify-content: center;
		margin-bottom: 15rpx;
		transition: transform 0.2s;
	}

	.share-grid-item:active .grid-icon-wrapper {
		transform: scale(0.95);
	}

	.grid-icon {
		width: 50rpx;
		height: 50rpx;
	}

	.grid-label {
		font-size: 24rpx;
		color: #666;
		text-align: center;
		line-height: 1.4;
	}

	/* 调整最后一个项目的位置 */
	.share-grid {
		grid-template-columns: repeat(3, 1fr);
	}

	.share-grid-item:nth-child(5) {
		grid-column: 2;
	}

	.share-cancel {
		padding: 30rpx;
		text-align: center;
		background-color: #f8f8f8;
		font-size: 32rpx;
		color: #333;
		font-weight: bold;
		border-top: 1rpx solid #e5e5e5;
		margin-top: 10rpx;
	}

	.share-cancel:active {
		background-color: #e8e8e8;
	}

	/* 响应式调整 */
	@media (max-width: 750rpx) {
		.share-grid {
			grid-template-columns: repeat(2, 1fr);
			gap: 20rpx;
		}

		.share-grid-item:nth-child(5) {
			grid-column: 1;
			grid-row: 3;
		}

		.product-card {
			padding: 20rpx;
		}

		.product-card-image {
			width: 120rpx;
			height: 120rpx;
		}

		.product-card-title {
			font-size: 28rpx;
		}

		.product-card-price {
			font-size: 32rpx;
		}
	}

	.container {
		background: #fff;
		height: 100vh;
		/* 使用100vh确保全屏高度 */
		display: flex;
		flex-direction: column;
		overflow: hidden;
		/* 容器本身不滚动 */

		/* 确保所有子元素不超出容器 */
	}

	.tab-bar-row {
		display: flex;
		flex-direction: row;
		align-items: center;
		justify-content: space-between;
		padding: 26rpx 0 30rpx 20rpx;

		.tab-bar {
			display: flex;
			align-items: center;
			font-size: 24rpx;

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

	.search-bar-icon {
		display: flex;
		align-items: center;
		background: #fff;
	}

	.search-bar-inline {
		display: flex;
		align-items: center;
		border: 2rpx solid #ddd;
		border-radius: 40rpx;
		padding: 0 20rpx;
		height: 64rpx;
		background: #fff;
		width: 120rpx;

		.search-input {
			flex: 1;
			border: none;
			outline: none;
			font-size: 30rpx;
			background: transparent;
			height: 64rpx;
		}

		.search-icon {
			width: 36rpx;
			height: 36rpx;
			background: url("https://qaw.wwyxc.xyz/api/files/images/public/search-gray.svg") no-repeat center/contain;
			// background-color: #267aff;
			// color: #000;
			margin-left: 10rpx;
			display: inline-block;
		}
	}

	.index_shop {
		width: 100%;
		height: auto;
		display: flex;
		justify-content: space-between;
		flex-wrap: wrap;
	}

	.list {
		width: 50%;
		display: flex;
		justify-content: center;
		flex-wrap: wrap;
	}

	.shop_list {
		width: 90%;
		height: auto;
		padding: 5px;
		margin: 0 auto;
		margin-top: 10px;
		background-color: #ffffff;
		border-radius: 5px;
		display: flex;
		flex-direction: column;
		align-items: flex-start;
	}

	.shop_list image {
		width: 100%;
		height: auto;
		border-radius: 5px;
	}

	.group-list {
		flex: 1;
		// 横向溢出裁掉：置顶区内部横滑时，不能让列表整体跟着左右移动
		overflow-x: hidden;
		overflow-y: auto;

		&.group-list--list {
			padding-bottom: calc(150rpx + env(safe-area-inset-bottom));
		}

			.group {
				position: relative;
				margin-bottom: 40rpx;

				&.group--moments {
					margin-bottom: 0;
					// padding: 0 30rpx;
					background: var(--skin-card-bg, #ffffff);
				}

				.moments-item {
					padding: 20rpx 0 36rpx;
					border-bottom: 1rpx solid #e8e9ed;
					background: var(--skin-card-bg, #ffffff);
				}

				.moments-item--visitor {
					padding-bottom: 18rpx;
				}

				.moments-item:active {
					background: #fbfcfd;
				}

				.moments-main {
					display: flex;
					align-items: flex-start;
					gap: 18rpx;
				}

				.moments-avatar {
					width: 72rpx;
					height: 72rpx;
					border-radius: 50%;
					background: #eef1f5;
					flex-shrink: 0;
					box-shadow: 0 0 0 1rpx rgba(18, 28, 45, 0.04);
				}

				.moments-content {
					flex: 1;
					min-width: 0;
			}

				.moments-header {
					display: flex;
					flex-direction: column;
					align-items: flex-start;
					gap: 8rpx;
					margin-top: 3rpx;
				}

				.moments-name-row {
					width: 100%;
					min-width: 0;
					display: flex;
					align-items: center;
					justify-content: space-between;
					gap: 12rpx;
				}

				.moments-name-main {
					min-width: 0;
					display: flex;
					align-items: center;
					gap: 6rpx;
				}

					.moments-name {
						font-size: 26rpx;
						line-height: 36rpx;
						font-weight: 700;
						color: #41609d;
						letter-spacing: 0;
						overflow: hidden;
					text-overflow: ellipsis;
					white-space: nowrap;
					min-width: 0;
					max-width: 500rpx;
				}

				.moments-vip-badge {
					width: 46rpx;
					height: 28rpx;
					flex-shrink: 0;
				}

				.moments-more-dot {
					width: 48rpx;
					height: 40rpx;
					display: flex;
					align-items: center;
					justify-content: center;
					flex-shrink: 0;
				}

				.moments-meta-row {
					display: flex;
					align-items: center;
					gap: 10rpx;
					flex-wrap: wrap;
				}

					.moments-meta-pill {
						min-height: 30rpx;
						padding: 0;
						box-sizing: border-box;
						display: inline-flex;
						align-items: center;
					justify-content: center;
					gap: 4rpx;
						border-radius: 0;
						background: transparent;
						color: #999999;
						font-size: 24rpx;
						line-height: 30rpx;
						font-weight: 400;
					}

				.moments-meta-pill--location {
					min-width: 58rpx;
					padding: 0;
				}

				.moments-meta-pill--timeline {
					width: 48rpx;
					height: 44rpx;
					flex-shrink: 0;
					overflow: hidden;
					border-radius: 22rpx;
					background: #f2f4f7;
				}

				.moments-meta-pill--timeline:active {
					background: #e4e9f1;
				}

					.moments-text {
						margin-top: 10rpx;
						position: relative;
						font-size: 26rpx;
						line-height: 42rpx;
						color: var(--skin-text, #727272);
						font-weight: 400;
						word-break: break-all;
						letter-spacing: 0;
					}

					.moments-intro {
						display: inline;
						white-space: pre-wrap;
						font-size: inherit;
						line-height: inherit;
						color: inherit;
						font-weight: inherit;
					}

					.moments-expand-btn {
						display: inline;
						margin-left: 8rpx;
						color: #3a7af6;
						font-size: 26rpx;
						line-height: 42rpx;
					}

					.moments-media {
						margin-top: 20rpx;
						width: 340rpx;
						max-width: 100%;
						position: relative;
					border-radius: 0;
					overflow: hidden;
					background: #fff;
				}

					.moments-media--without-copy {
						margin-top: 14rpx;
				}

				@at-root .group-list .group ::v-deep .moments-media .image-card--moments .product-images-3 {
					width: 340rpx;
					height: 340rpx;
					border-radius: 0;
					overflow: hidden;
					background: #fff;
				}

				@at-root .group-list .group ::v-deep .moments-media .image-card--moments .product-images-33 {
					width: 340rpx;
					height: 340rpx;
					border-radius: 0;
					overflow: hidden;
					background: #fff;
					display: grid;
					grid-template-columns: repeat(2, 169rpx);
					grid-auto-rows: 169rpx;
					gap: 2rpx;
					align-content: start;
				}

				@at-root .group-list .group ::v-deep .moments-media .image-card--moments .img-box {
					width: 169rpx !important;
					height: 169rpx !important;
					border: 0;
					box-sizing: border-box;
				}

				@at-root .group-list .group ::v-deep .moments-media .image-card--moments image {
					width: 100%;
					height: 100%;
					display: block;
				}

					@at-root .group-list .group ::v-deep .moments-media .image-card--moments .thumb-video {
						width: 100%;
						height: 100%;
						display: block;
					}

							.moments-commerce-card {
								margin-top: 18rpx;
								width: 100%;
								min-height: 86rpx;
								padding: 0 8rpx 0 28rpx;
						box-sizing: border-box;
						display: flex;
						align-items: center;
						justify-content: space-between;
						gap: 18rpx;
						border: 1rpx solid #edf0f5;
						border-radius: 8rpx;
						background: #f2f2f2;
						box-shadow: 0 4rpx 18rpx rgba(31, 45, 61, 0.05);
					}

					.moments-commerce-price {
						min-width: 0;
						display: flex;
						align-items: baseline;
						color: #d91f2f;
						font-weight: 700;
					}

					.moments-price-symbol {
						font-size: 34rpx;
						line-height: 42rpx;
						font-weight: 700;
						margin-right: 3rpx;
					}

					.moments-price-value {
						font-size: 38rpx;
						line-height: 46rpx;
						font-weight: 700;
						letter-spacing: 0.2rpx;
					}

						.moments-buy-pill {
							height: 54rpx;
							min-width: 154rpx;
						display: flex;
						align-items: center;
						justify-content: center;
						overflow: hidden;
						border-radius: 999rpx;
						background: #4e83f6;
						box-shadow: 0 4rpx 10rpx rgba(59, 130, 246, 0.16);
					}

						.moments-buy-icon {
							width: 58rpx;
							height: 54rpx;
						display: flex;
						align-items: center;
						justify-content: center;
							background: #9dccff;
					}

						.moments-buy-text {
							height: 54rpx;
							min-width: 96rpx;
							padding: 0 22rpx;
						box-sizing: border-box;
						display: flex;
						align-items: center;
						justify-content: center;
							color: #ffffff;
							font-size: 24rpx;
							line-height: 30rpx;
							// font-weight: 500;
							white-space: nowrap;
						}

					.moments-buy-text text {
						color: #ffffff;
						font-size: inherit;
						line-height: inherit;
						font-weight: inherit;
					}

				.moments-owner-attributes,
				.moments-price-groups {
					margin-top: 22rpx;
					color: #8a9099;
					font-size: 24rpx;
					line-height: 34rpx;
				}

				.moments-owner-attr-row,
				.moments-price-groups {
					display: flex;
					align-items: flex-start;
					gap: 8rpx;
				}

				.moments-owner-attr-row + .moments-owner-attr-row {
					margin-top: 10rpx;
				}

				.moments-owner-attr-label,
				.moments-price-groups-label {
					width: 84rpx;
					flex-shrink: 0;
					color: #9aa0aa;
					font-size: 24rpx;
					line-height: 34rpx;
				}

				.moments-owner-attr-values,
				.moments-price-group-list {
					flex: 1;
					min-width: 0;
					display: flex;
					align-items: center;
					flex-wrap: wrap;
					gap: 8rpx 10rpx;
				}

				.moments-owner-attr-text {
					color: #737984;
					word-break: break-all;
					white-space: pre-wrap;
				}

				.moments-owner-attr-chip {
					min-height: 36rpx;
					padding: 0 16rpx;
					box-sizing: border-box;
					display: inline-flex;
					align-items: center;
					justify-content: center;
					border: 1rpx solid #b7bbc4;
					border-radius: 999rpx;
					background: #ffffff;
					color: #7f858f;
					font-size: 22rpx;
					line-height: 32rpx;
					white-space: nowrap;
				}

				.moments-price-group-chip {
					min-height: 46rpx;
					padding: 4rpx 12rpx;
					box-sizing: border-box;
					display: inline-flex;
					align-items: center;
					gap: 6rpx;
					border: 1rpx solid #d8dce3;
					border-radius: 8rpx;
					background: #f8f9fb;
					white-space: nowrap;
				}

				.moments-price-group-value {
					color: #e33b2e;
					font-size: 22rpx;
					line-height: 32rpx;
				}

				.moments-price-group-visibility {
					color: #9298a2;
					font-size: 20rpx;
					line-height: 30rpx;
				}

				.moments-footer {
					margin-top: 28rpx;
					display: flex;
					align-items: center;
					justify-content: space-between;
					gap: 18rpx;
				}

					.moments-footer--owner {
						align-items: center;
					}

					.moments-footer--visitor {
						min-height: 72rpx;
						margin-top: 8rpx;
						padding-top: 0;
						border-top: 0;
						gap: 16rpx;
					}

				.moments-actions-left {
					min-width: 0;
					display: flex;
					align-items: center;
					justify-content: flex-start;
					flex-wrap: wrap;
				}

						.moments-actions-left--visitor {
							gap: 20rpx;
							flex: 1;
							flex-wrap: nowrap;
						}

				.moments-actions-left--owner {
					flex: 1;
					gap: 12rpx 22rpx;
					max-width: 390rpx;
				}

					.moments-toolbar-action {
						min-width: 52rpx;
						min-height: 66rpx;
					padding: 2rpx 0 0;
					box-sizing: border-box;
					display: flex;
					flex-direction: column;
					align-items: center;
					justify-content: center;
						gap: 2rpx;
						color: #777f8d;
						font-size: 20rpx;
					font-weight: 400;
					line-height: 26rpx;
					white-space: nowrap;
					flex-shrink: 0;
				}

					.moments-toolbar-action--owner {
						min-width: 44rpx;
						min-height: 60rpx;
						font-size: 20rpx;
						font-weight: 400;
						line-height: 31rpx;
						color: var(--skin-text, #202329);
					}

					.moments-toolbar-action text {
						display: block;
						color: #777f8d;
						font-size: inherit;
						line-height: inherit;
					}

						.moments-actions-left--visitor .moments-toolbar-action {
							min-width: 52rpx;
							min-height: 66rpx;
							padding: 2rpx 0 0;
							flex: 0 0 auto;
							flex-direction: column;
							gap: 2rpx;
							border-radius: 0;
							background: transparent;
							color: var(--skin-text, #202329);
							font-size: 22rpx;
							line-height: 28rpx;
						}

					.moments-actions-left--visitor .moments-toolbar-action text {
							color: var(--skin-text, #202329);
					}

					.moments-toolbar-icon {
						width: 40rpx;
						height: 40rpx;
						display: flex;
						align-items: center;
						justify-content: center;
						flex-shrink: 0;
					}

					.moments-toolbar-icon-image {
						width: 33rpx;
						height: 28rpx;
						display: block;
					}

					.moments-toolbar-icon-image--contact {
						width: 35rpx;
						height: 32rpx;
					}

					.moments-toolbar-icon-image--download {
						width: 34rpx;
						height: 29rpx;
					}

					.moments-toolbar-action--owner text {
						color: var(--skin-text, #202329);
					}

					.moments-owner-share-time {
						display: inline-flex;
						align-items: center;
						min-height: 44rpx;
						color: #e6a21a;
						font-size: 21rpx;
						line-height: 28rpx;
						white-space: nowrap;
					}

						.moments-visitor-right {
							display: flex;
							align-items: center;
							flex-shrink: 0;
							gap: 0;
						}

						.moments-primary-forward {
							height: 62rpx;
							min-width: 156rpx;
							padding: 0 24rpx;
						box-sizing: border-box;
						display: flex;
						align-items: center;
						justify-content: center;
						gap: 8rpx;
							border: 2rpx solid #aee1e0;
							border-radius: 999rpx;
							background: #f4ffff;
							color: #79caca;
							font-size: 24rpx;
						font-weight: 400;
						line-height: 30rpx;
						white-space: nowrap;
						flex-shrink: 0;
					}

					.moments-primary-forward text {
							color: #79caca;
							font-size: 24rpx;
						line-height: 30rpx;
						font-weight: 400;
						white-space: nowrap;
					}



					.moments-transfer-icon {
						width: 20rpx;
						height: 20rpx;
						display: block;
						flex-shrink: 0;
					}

					::v-deep .moments-owner-share-btn,
					.moments-owner-share-btn {
						height: 62rpx;
						min-width: 150rpx;
						padding: 0 22rpx;
						box-sizing: border-box;
						display: flex;
						align-items: center;
						justify-content: center;
						gap: 8rpx;
						border: 2rpx solid #f1d17a;
						border-radius: 999rpx;
						background: #fff8df;
						color: #e6a21a;
						font-size: 24rpx;
						font-weight: 400;
						line-height: 30rpx;
						white-space: nowrap;
						flex-shrink: 0;
					}

					::v-deep .moments-owner-share-btn text,
					.moments-owner-share-btn text {
						color: #e6a21a;
						font-size: 24rpx;
						line-height: 30rpx;
						font-weight: 400;
						white-space: nowrap;
					}

					.moments-toolbar-action:active,
				.moments-primary-forward:active,
				::v-deep .moments-owner-share-btn:active,
				.moments-owner-share-btn:active {
						opacity: 0.72;
					}

					.product-off-shelf {
						position: absolute;
						top: 8rpx;
						left: 8rpx;
						z-index: 8;
						min-height: 42rpx;
						padding: 0 14rpx;
						box-sizing: border-box;
						display: inline-flex;
						align-items: center;
						justify-content: center;
						border-radius: 8rpx;
						background: rgba(32, 35, 41, 0.78);
						color: #ffffff;
						font-size: 22rpx;
						line-height: 30rpx;
						white-space: nowrap;
					}

					.product-off-shelf--list-text {
						position: static;
						margin-bottom: 8rpx;
						background: #70757d;
					}

			&.group--list {
				margin-bottom: 0;
				background: #ffffff;
			}

			.cleanup-product-selection {
				display: flex;
				align-items: center;
				gap: 12rpx;
				padding: 16rpx 0 8rpx;
				color: #888;
				font-size: 22rpx;
			}
			.cleanup-product-deleted {
				color: #ff4d4f;
			}
			.cleanup-photo-selection {
				position: absolute;
				right: 6rpx;
				top: 6rpx;
				z-index: 9;
				width: 38rpx;
				height: 38rpx;
				border-radius: 50%;
				background: rgba(0, 0, 0, 0.45);
				display: flex;
				align-items: center;
				justify-content: center;
				pointer-events: none;
			}

			.list-style-item {
				display: flex;
				align-items: flex-start;
				gap: 14rpx;
				padding: 4rpx 0 10rpx;
				background: var(--skin-card-bg, #ffffff); /* 皮肤下与页面底同色（卡片融入背景），无皮肤回退白色 */
				border-bottom: none;
			}

			// 非置顶分组：日期列与内容主体上下排版（日期在上、内容在下）
			.list-style-item--date-top {
				flex-direction: column;
				align-items: flex-start;
				gap: 0;

				.list-style-date-col {
					width: auto;
					min-width: 0;
					margin-bottom: 10rpx;
				}

				.list-style-body {
					flex: none;
					width: 100%;
					box-sizing: border-box;
					padding-left: 114rpx;
				}
			}

				.list-style-date-col {
					width: 100rpx;
					min-width: 88rpx;
					display: flex;
					flex-direction: column;
					align-items: flex-start;
					justify-content: flex-start;
					gap: 4rpx;
					color: var(--skin-text, #2b2f36);
					line-height: 1;
					padding-top: 4rpx;
					box-sizing: border-box;
					pointer-events: none;
				}

			.list-style-date-col--empty {
				visibility: hidden;
				pointer-events: none;
			}

				.list-style-date-col--today {
					align-items: flex-start;
				}

				.list-style-date-line {
					display: flex;
					flex-direction: row;
					align-items: baseline;
					justify-content: flex-start;
					gap: 4rpx;
					min-width: 64rpx;
				}

				.list-style-date-entry {
					display: flex;
					align-items: center;
					gap: 6rpx;
					pointer-events: auto;
				}

			.list-style-day,
			.list-style-pinned {
				font-size: 32rpx;
				line-height: 38rpx;
				font-weight: 700;
				color: var(--skin-text, #2b2f36);
			}

			.list-style-pinned {
				font-size: 32rpx;
				line-height: 42rpx;
				letter-spacing: -1rpx;
				white-space: nowrap;
			}

			.list-style-date-label {
				font-size: 30rpx;
				line-height: 38rpx;
				font-weight: 700;
				color: var(--skin-text, #2b2f36);
				white-space: nowrap;
			}

			.list-style-month {
				font-size: 22rpx;
				line-height: 28rpx;
				color: var(--skin-text, #3f4650);
				font-weight: 600;
				white-space: nowrap;
			}

			.list-style-arrow {
				font-size: 28rpx;
				line-height: 34rpx;
				font-weight: 700;
				color: var(--skin-text, #3f4650);
			}

			.list-style-timeline-trigger {
				width: 38rpx;
				height: 34rpx;
				margin-left: 0;
				display: flex;
				align-items: center;
				justify-content: center;
				border-radius: 18rpx;
				background: #f2f4f7;
			}

				.list-style-body {
					flex: 1;
					min-width: 0;
				}

				.list-style-body--date-start {
					margin-top: 8rpx;
				}

				.list-style-photo-group {
					min-width: 0;
					position: relative;
				}

			.list-style-photo-group--pinned {
				width: 100%;
				padding-bottom: 10rpx;
				// 竖向排列：横滑区域独占一行，避免与相邻元素并排后把容器撑宽
				display: flex;
				flex-direction: column;
				align-items: stretch;
				overflow: hidden;
			}

			.list-style-pinned-scroll {
				width: 100%;
				white-space: nowrap;
				touch-action: pan-x;
			}

			.list-style-pinned-track {
				display: inline-flex;
				align-items: center;
				gap: 10rpx;
				padding-right: 20rpx;
			}

			// 连续纯图商品行：146rpx 卡片一行 4 个（4×146+3×10=614rpx）；列表式 160rpx 卡片一行 3 个，第 4 个起换行
			.list-style-pinned-track--wrap {
				display: flex;
				flex-wrap: wrap;
				align-items: flex-start;
				gap: 10rpx;
				width: 100%;
				padding-right: 0;
			}

			.list-style-photo-grid {
				display: grid;
				grid-template-columns: repeat(3, 160rpx);
				gap: 8rpx;
				align-items: start;
			}

			.list-style-photo-cell {
				position: relative;
				width: 160rpx;
				height: 160rpx;
				border-radius: 8rpx;
				overflow: hidden;
				background: #fff;
			}

			.product-off-shelf--photo {
				top: 6rpx;
				left: 6rpx;
				min-height: 36rpx;
				padding: 0 10rpx;
				font-size: 20rpx;
			}

			.list-style-photo-cell--pinned {
				width: 160rpx;
				height: 160rpx;
				flex-shrink: 0;
				box-sizing: border-box;
				background: #fff;
			}

			.list-style-load-all {
				width: 100%;
				height: 100%;
				display: flex;
				flex-direction: column;
				align-items: center;
				justify-content: center;
				gap: 8rpx;
			}

			.list-style-load-all-text {
				font-size: 18rpx;
				color: #999;
			}

			/* 无图商品的置顶卡片：占满与有图那格相同的格子，内容纯文字 */
			.list-style-photo-text {
				width: 100%;
				height: 100%;
				box-sizing: border-box;
				padding: 12rpx;
				background: #f6f7f9;
				display: flex;
				align-items: center;
				justify-content: center;
			}

			.list-style-photo-text__inner {
				width: 100%;
				font-size: 22rpx;
				line-height: 30rpx;
				color: var(--skin-text, #333333);
				text-align: center;
				white-space: pre-wrap;
				word-break: break-word;
				display: -webkit-box;
				-webkit-box-orient: vertical;
				-webkit-line-clamp: 4;
				overflow: hidden;
				text-overflow: ellipsis;
			}

			.list-style-photo-cell:active {
				opacity: 0.78;
			}

			/* 连续单图商品横向排版（复用置顶的图片卡片样式） */
			.horizontal-single-image-group {
				width: 100%;
			}

			/* "只有一张图且无文案"的商品：图片要与正常商品行一样大。
			   正常行是 160rpx（风格4 为 ListStyleMediaRow、风格1 为 .product-row），
			   置顶卡片原生只有 146rpx，这里覆盖回 160rpx。 */
			.list-style-item .horizontal-single-image-group .list-style-photo-cell--pinned,
			.horizontal-single-image-group--waterfall .list-style-photo-cell--pinned {
				width: 160rpx;
				height: 160rpx;
			}

			.horizontal-single-image-group--waterfall {
				// 与多图行（.product-row）保持一致：时间列在左，图片区占剩余宽度
				position: relative;
				display: flex;
				flex-direction: row;
				align-items: flex-start;
				margin-bottom: 16rpx;

				.list-style-pinned-track--wrap {
					flex: 1;
					min-width: 0;
					width: auto;
					margin-left: 12rpx;
				}
			}

			// 瀑布式时间列：多图行与连续单图合并行共用同一套字体/宽度
			.group-title {
				font-size: 22rpx;
				font-weight: bold;
				color: var(--skin-text, #222);
				width: 70rpx;
			}

			.list-style-photo-cell image,
			.list-style-photo-cell .thumb-video {
				width: 100%;
				height: 100%;
				display: block;
			}

			.list-style-media-row {
				display: flex;
				align-items: stretch;
				gap: 16rpx;
				min-width: 0;
			}

			.list-style-media-row--visitor {
				gap: 18rpx;
			}

				.list-style-media {
					width: 160rpx;
					position: relative;
				flex-shrink: 0;
				border-radius: 8rpx;
				overflow: hidden;
				// background: #f3f4f6;
			}

			.list-style-info {
				flex: 1;
				min-width: 0;
				min-height: 160rpx;
				display: flex;
				flex-direction: column;
			}

			.list-style-info--visitor {
				min-height: 160rpx;
				justify-content: flex-start;
			}

			.list-style-info--visitor .list-style-title {
				font-size: 28rpx;
				line-height: 40rpx;
				font-weight: 400;
				letter-spacing: 0;
			}

			.list-style-info--visitor .list-style-price {
				margin-top: 10rpx;
				font-size: 28rpx;
				line-height: 32rpx;
			}

			.list-style-title {
				width: 100%;
				min-width: 0;
				box-sizing: border-box;
				font-size: 28rpx;
				line-height: 40rpx;
				color: var(--skin-text, #727272);
				font-weight: 400;
				letter-spacing: 0;
				white-space: pre-wrap;
				word-break: break-word;
				display: -webkit-box;
				-webkit-line-clamp: 2;
				-webkit-box-orient: vertical;
				overflow: hidden;
			}

			.list-style-price {
				margin-top: 6rpx;
				font-size: 30rpx;
				line-height: 36rpx;
				font-weight: 700;
				color: var(--skin-primary, #ff4038);
			}

			.list-style-share-time {
				margin-top: 2rpx;
				font-size: 22rpx;
				line-height: 28rpx;
				font-weight: 400;
				color: #f0a044;
				white-space: nowrap;
			}

			.list-style-links {
				flex: 1 1 190rpx;
				display: flex;
				align-items: center;
				gap: 16rpx;
				flex-wrap: wrap;
				min-width: 0;
			}

			.list-style-link {
				height: 48rpx;
				min-height: 48rpx;
				padding-right: 18rpx;
				box-sizing: border-box;
				display: inline-flex;
				align-items: center;
					color: #267aff;
					font-size: 22rpx;
					// font-weight: 500;
					line-height: 48rpx;
				}

			.list-style-link:active,
			.list-style-transfer-btn:active,
			.list-style-buy-btn:active,
			.list-style-attr-toggle:active {
				opacity: 0.72;
			}

				.list-style-text-row {
					min-width: 0;
					position: relative;
			}

			.list-style-text-row--visitor {
				display: flex;
				flex-direction: column;
			}

			.list-style-text-card {
				width: 100%;
				min-width: 0;
				box-sizing: border-box;
				background: #f5f5f5;
				padding: 16rpx 18rpx;
				border-radius: 4rpx;
			}

			.list-style-text-card__inner {
				font-size: 28rpx;
				line-height: 40rpx;
				color: var(--skin-text, #727272);
				font-weight: 400;
				letter-spacing: 0;
				white-space: normal;
				word-break: break-word;
				display: -webkit-box;
				-webkit-line-clamp: 2;
				-webkit-box-orient: vertical;
				overflow: hidden;
				text-overflow: ellipsis;
			}

			.list-style-inline-actions {
				position: relative;
				min-height: 48rpx;
				display: flex;

				align-items: center;
				justify-content: space-between;
				flex-wrap: wrap;
				gap: 16rpx;
				width: 100%;
				margin-top: 10rpx;
			}

			.list-style-media-row .list-style-inline-actions {
				margin-top: auto;
				padding-top: 8rpx;
			}

			.list-style-media-row--visitor .list-style-inline-actions {
				padding-top: 0;
			}

				.list-style-owner-actions {
					margin-top: 8rpx;
					display: flex;
					align-items: center;
					flex-wrap: wrap;
					gap: 8rpx 12rpx;
					width: 100%;
					min-width: 0;
				}

			.list-style-owner-share {
				margin-left: auto;
				display: flex;
				align-items: center;
				justify-content: flex-end;
				flex-shrink: 0;
				padding-left: 10rpx;
			}

			.list-style-media-row .list-style-owner-actions {
				margin-top: auto;
				padding-top: 4rpx;
			}

			.list-style-owner-action {
				height: 44rpx;
				padding: 0;
				box-sizing: border-box;
				display: inline-flex;
				align-items: center;
				justify-content: center;
				border: none;
					border-radius: 0;
					background: transparent;
					color: var(--skin-text, #202329);
					font-size: 20rpx;
					// font-weight: 500;
					line-height: 44rpx;
					white-space: nowrap;
					flex-shrink: 0;
				}

			.list-style-owner-action:active {
				opacity: 0.72;
			}

			.list-style-action-right {
				display: flex;
				align-items: center;
				justify-content: flex-end;
				flex-shrink: 0;
				height: 48rpx;
				margin-left: auto;
			}

			.list-style-btn-group {
				height: 48rpx;
				display: flex;
				align-items: center;
				justify-content: flex-end;
				flex-shrink: 0;
				white-space: nowrap;
				box-sizing: border-box;
			}

			.list-style-transfer-btn {
				height: 48rpx;
				min-width: 0;
				padding: 0 10rpx;
				box-sizing: border-box;
				display: flex;
				align-items: center;
				justify-content: center;
				border: 2rpx solid #aee1e0;
				border-radius: 32rpx 0 0 32rpx;
					color: #6bbfc0;
					background: #f4ffff;
					font-size: 20rpx;
					// font-weight: 500;
					line-height: 44rpx;
					white-space: nowrap;
			}

			.list-style-transfer-btn--single {
				border-radius: 32rpx;
			}

			.list-style-buy-btn {
				height: 48rpx;
				min-width: 0;
				padding: 0 32rpx;
				box-sizing: border-box;
				display: flex;
				align-items: center;
				justify-content: center;
				border: none;
				border-radius: 0 32rpx 32rpx 0;
					color: #ffffff;
					background: #267aff;
					font-size: 20rpx;
					// font-weight: 500;
					line-height: 48rpx;
					white-space: nowrap;
			}

			.list-style-attr-toggle {
				margin-top: 10rpx;
				width: 100%;
				box-sizing: border-box;
				display: flex;
				align-items: center;
				min-height: 48rpx;
				color: #576b95;
				font-size: 26rpx;
				line-height: 34rpx;
				white-space: nowrap;
				cursor: pointer;
			}

			.list-style-attr-arrow-icon {
				display: inline-flex;
				align-items: center;
				justify-content: center;
				width: 26rpx;
				margin-right: 4rpx;
				flex-shrink: 0;
			}

			.list-style-attr-panel {
				margin-top: 10rpx;
				padding-bottom: 2rpx;
			}

			.list-style-attr-row {
				display: flex;
				align-items: flex-start;
				margin-top: 10rpx;
				color: #999999;
				font-size: 26rpx;
				line-height: 36rpx;
			}

			.list-style-attr-label {
				flex-shrink: 0;
				color: #9a9a9a;
			}

			.list-style-attr-values {
				flex: 1;
				min-width: 0;
				display: flex;
				align-items: center;
				flex-wrap: wrap;
				gap: 8rpx 12rpx;
			}

			.list-style-attr-text {
				color: #9a9a9a;
				word-break: break-all;
			}

			.list-style-attr-chip {
				min-height: 34rpx;
				padding: 0 18rpx;
				display: inline-flex;
				align-items: center;
				justify-content: center;
				border: 2rpx solid #a6a6a6;
				border-radius: 999rpx;
				color: #9a9a9a;
				background: #ffffff;
				font-size: 24rpx;
				line-height: 32rpx;
			}

			.product-row {
				position: relative;
				display: flex;
				flex-direction: row;
				align-items: flex-start;

					.product-item {
						position: relative;
						display: flex;
						flex-wrap: wrap;
					width: calc(100vw - 77rpx);
					background: #fff;
					padding: 0;
					border: none;
					flex: 1;
					margin-left: 12rpx;

					.product-images-3 {
						width: 160rpx;
						height: 160rpx;
						display: flex;
						gap: 4rpx;
						overflow: hidden;

						image {
							width: 100%;
							height: 100%;
						}

						.left,
						.right {
							flex: 1;
							overflow: hidden;
						}

						.right {
							display: flex;
							flex-direction: column;
							gap: 4rpx;

							.right-item {
								flex: 1;
								overflow: hidden;
							}
						}
					}

					.product-images-33 {
						width: 160rpx;
						height: 160rpx;
						display: flex;
						/* 1. 必须加：启用Flex */
						flex-direction: row;
						flex-wrap: wrap;
						/* 2. 必须加：强制换行 */
						align-content: flex-start;
						/* 3. 必须加：顶部对齐，消除垂直留白 */
						overflow: hidden;
						background-color: #f5f5f5;
					}

					/* 每个图片的小盒子 */
					.img-box {
						width: 80rpx;
						/* 直接写死一半宽度 */
						height: 80rpx;
						/* 直接写死一半高度 */
						overflow: hidden;
						box-sizing: border-box;
						border: 1rpx solid #fff;
						/* 用白色边框做间隙 */

						/* 统一图片/视频样式 */
						image,
						video {
							width: 100%;
							height: 100%;
							display: block;
							background-color: #eee;
						}

						/* --- 特殊情况适配 --- */

						/* 1张图：占满 */
						&:first-child:nth-last-child(1) {
							width: 160rpx;
							height: 160rpx;
						}

						/* 2张图：左右各一半 */
						&:nth-child(1):nth-last-child(2),
						&:nth-child(2):nth-last-child(1) {
							height: 160rpx;
						}
					}



					.product-detail-info {
						position: relative;
						display: flex;
						flex-direction: column;
						justify-content: space-between;
						width: 100%;
						height: 180rpx; //同图片高度
						// justify-items: flex-end;
						flex: 1;
						overflow: hidden;
						margin-left: 15rpx;
					}

					.classic-attribute-row {
						width: 100%;
						flex-basis: 100%;
						box-sizing: border-box;
					}

					.product-info-price {
						display: flex;
						width: 100%;
						justify-content: space-between;
					}

					.product-info {
							.product-title {
								font-size: 26rpx;
								color: var(--skin-text, #222);
								// font-weight: 500;
								/* 商品文案最多两行，多余显示 ... */
							display: -webkit-box;
							-webkit-box-orient: vertical;
							-webkit-line-clamp: 2;
							overflow: hidden;
							text-overflow: ellipsis;
						}

						// .product-desc {
						// 	font-size: 26rpx;
						// 	color: #888;
						// 	margin-bottom: 10rpx;
						// }
					}

				}
			}

			.product-actions-row {
				position: relative;
				height: 80rpx;
				display: flex;
				align-items: center;
				justify-content: space-between;

				.product-actions {
					display: flex;
					gap: 8rpx;
					align-items: center;

					.action {
						color: #267aff;
						font-size: 22rpx;
						cursor: pointer;
					}

					.action-item {
						display: flex;
						flex-direction: column;
						align-items: center;
						margin-right: 30rpx;

						.icon {
							width: 40rpx;
							height: 40rpx;
							display: flex;
							align-items: center;
							justify-content: center;

							.publish-icon {
								width: 33rpx;
								height: 28rpx;

								&[src*="down"] {
									width: 34rpx;
									height: 29rpx;
								}
							}
						}

						text {
							font-size: 18rpx;
						}
					}
				}

				.product-buttons {
					display: flex;
					flex-direction: row;
					align-items: center;

					&.single-action {
						button.save-btn {
							border-radius: 32rpx !important;
						}
					}

					.cart-icon-wrapper {
						display: flex;
						align-items: center;
						justify-content: center;
						padding: 8rpx;
						cursor: pointer;
					}

					button {
						font-size: 20rpx;
						height: 48rpx;
						line-height: 48rpx;

						&.save-btn {
							background: #fff;
							color: #267aff;
							border: 2rpx solid #267aff;
							border-radius: 32rpx 0 0 32rpx;
							padding: 0 10rpx;
							margin-left: 10rpx;
							// margin-right: -2rpx;
						}

						&.buy-btn {
							background: #267aff;
							color: #fff;
							border: none;
							border-radius: 0 32rpx 32rpx 0;
							padding: 0 32rpx;
						}
					}
				}
			}
		}
	}

	.group-list.is-self {
		.save-btn {
			border-radius: 32rpx 0rpx 0rpx 32rpx !important;
		}

		.product-buttons.single-action {
			.save-btn {
				border-radius: 32rpx !important;
			}
		}
	}

	.share-scroll-view {
		width: 100%;
		white-space: nowrap;
		margin-bottom: 20rpx;

		/* 隐藏滚动条 */
		::-webkit-scrollbar {
			display: none;
		}

		.share-scroll-content {
			display: inline-flex;
			padding: 0 20rpx;
			gap: 40rpx;
			/* 增加间距，方便滑动 */
		}

		.share-scroll-item {
			display: flex;
			flex-direction: column;
			align-items: center;
			justify-content: center;
			flex-shrink: 0;
			/* 防止缩小 */
			width: 120rpx;
			/* 固定每个项目的宽度 */
		}

		.grid-icon-wrapper {
			width: 100rpx;
			height: 100rpx;
			border-radius: 50%;
			display: flex;
			align-items: center;
			justify-content: center;
			margin-bottom: 15rpx;
			transition: transform 0.2s;
		}

		.share-scroll-item:active .grid-icon-wrapper {
			transform: scale(0.95);
		}

		.grid-icon {
			width: 50rpx;
			height: 50rpx;
		}

		.grid-label {
			font-size: 24rpx;
			color: #666;
			text-align: center;
			line-height: 1.4;
			white-space: nowrap;
			/* 防止文字换行 */
			width: 100%;
			overflow: hidden;
			text-overflow: ellipsis;
		}
	}

	/* 如果需要更好的滑动效果，可以添加以下样式 */
	.share-scroll-view {
		-webkit-overflow-scrolling: touch;
		/* iOS 平滑滚动 */
		scroll-behavior: smooth;
		/* 平滑滚动 */
	}

	/* 响应式调整 */
	@media (max-width: 750rpx) {
		.share-scroll-item {
			width: 100rpx;
			/* 在小屏幕上减小宽度 */
		}

		.grid-icon-wrapper {
			width: 80rpx;
			height: 80rpx;
		}

		.grid-icon {
			width: 40rpx;
			height: 40rpx;
		}

		.grid-label {
			font-size: 20rpx;
		}

		.share-scroll-content {
			gap: 30rpx;
		}
	}

	// --- Styles synced from DynamicList.vue ---

	/* #ifdef MP-WEIXIN */
	button.share-btn-reset {
		background-color: transparent;
		padding: 0;
		margin: 0;
		line-height: inherit;
		border: none;
		outline: none;
		font-size: inherit;
		color: inherit;
		border-radius: 0;

		&::after {
			border: none;
		}
	}

	/* #endif */

	.safe-area-bottom {
		padding-bottom: constant(safe-area-inset-bottom);
		padding-bottom: env(safe-area-inset-bottom);
	}

	.share-hidden-canvas {
		position: fixed;
		left: -99999px;
		top: -99999px;
		width: 500px;
		height: 400px;
	}

	.thumb-video {
		width: 100%;
		height: 100%;
		background: #fff;
		display: flex;
		align-items: center;
		justify-content: center;
		position: relative;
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
	.product-video-thumb {
		width: 100%;
		height: 100%;
		position: relative;
		overflow: hidden;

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

		.play-triangle {
			width: 0;
			height: 0;
			border-top: 9rpx solid transparent;
			border-bottom: 9rpx solid transparent;
			border-left: 16rpx solid #fff;
			margin-left: 3rpx;
		}
	}
</style>
