<template>
	<view class="my-page feedback-management">
		<view class="page-body" style="background: #f0f0f0; padding: 10px">
			<view class="card-content">
				<view class="image-upload-wrapper">
					<custom-uploader ref="mainMediaUploader" @success="handleSuccessimageList"
						@remove="handleMainMediaRemove" upload-path="images/product" :source-type="3"
						:existing-images="existingImgs1" :enable-video="true" />
				</view>
				<textarea class="desc" v-model="product.description" placeholder="描述一下宝贝的品牌型号、货品参数..." />
			</view>

			<view class="card-content" style="margin-top: 20rpx">
				<view class="form-list">
					<view class="new-form-item" @click="showViewerPicker = true">
						<view class="body">
							<view class="label">谁可以看</view>
							<view class="content" style="text-align: right">
								<text v-if="!product.viewer" style="color: #666"> 请选择 </text>
								{{viewers && viewers.find(item => item.value === product.viewer) ? viewers.find(item =>
									item.value === product.viewer).label : '' }}
							</view>
							<u-icon class="arrow-right" name="arrow-right"></u-icon>
						</view>
					</view>
					<view class="new-form-item" @click="handleSelectCategory">
						<view class="body">
							<view class="label">标签分类</view>
							<view style="text-align: right" class="content">
								<template v-if="product.categoryList.length">
									{{product.categoryList.map((item) => item.categoryName).join("，")}}
								</template>
								<text v-else style="color: #666">请选择标签分类</text>
								<u-icon class="arrow-right" name="arrow-right"></u-icon>
							</view>
						</view>
					</view>
					<view class="new-form-item">
						<view class="body">
							<view class="label">来源</view>
							<view class="content" @click="handleSelectSource" style="text-align: right">
								<template v-if="product.sourceUserId.length">
									{{product.sourceUserId.map((item) => item.nickname).join("，")}}
								</template>
								<text v-else style="color: #666">请选择来源</text>
								<u-icon class="arrow-right" name="arrow-right"></u-icon>
							</view>
						</view>
					</view>

					<view @click="isExpand = !isExpand" style="
              height: 100rpx;
              display: flex;
              align-items: center;
              justify-content: center;
              color: var(--color-primary);
              gap: 20px;
            ">
						商品更多设置
						<u-icon name="arrow-up" v-if="isExpand"></u-icon>
						<u-icon name="arrow-down" v-else></u-icon>
					</view>

					<template v-if="isExpand">
						<view class="form-item">
							<text style="width: 156rpx;">条形码</text>
							<u-input placeholder="请输入条形码" style="flex: 1;" v-model="product.barcode"></u-input>
						</view>

						<view class="form-item">
							<text style="width: 156rpx;">货号</text>
							<u-input placeholder="请输入货号" style="flex: 1;" v-model="product.productCode"></u-input>
						</view>
						<view class="form-item" style="justify-content: flex-start;">
							<text style="width: 156rpx;">商品简称</text>
							<u-input placeholder="请输入商品简称" style="flex: 1;" v-model="product.name" />
						</view>

						<view class="new-form-item">
							<view class="body">
								<view class="label">规格</view>
								<view class="content" @click="handleEditSpec" style="text-align: right">
									{{ specView }}
									<text v-if="!specView" style="color: #666"> 请选择 </text>
									<u-icon class="arrow-right" name="arrow-right"></u-icon>
								</view>
							</view>
						</view>

						<!-- 加价设置 - 转存时必选 -->
						<view class="new-form-item">
							<view class="body">
								<view style="width: 156rpx;"> 售价 </view>
								<view class="multi-input-wrapper">
									<u-input placeholder="请输入售价" style="flex: 1;" v-model="product.price.price"
										type="number" :disabled="hasMultiSpec"></u-input>
									<view v-if="hasMultiSpec" class="multi-input-overlay"
										@click="handleMultiSpecRowClick"></view>
								</view>
								<view style="color: #2979ff" @click.stop="setViewer('price')">设置</view>
							</view>
							<view class="footer" style="display: flex; justify-content: space-between">
								<view>
									<template v-if="product.price.type">
										{{ priceViewType[product.price.type] }}
										<template v-if="product.price.users.length">
											：{{ product.price.users.join(",") }}
										</template>
									</template>
								</view>
								<view @click.stop="handleEditPriceMarkup" style="color: #2979ff;">
									<view v-if="product.priceMarkupType == 'fixed'">
										加价 固定值 {{ product.priceMarkupFixed }}元
									</view>
									<view v-if="product.priceMarkupType == 'ratio'">
										加价 按比例 {{ product.priceMarkupRatio }}%
									</view>
								</view>
							</view>
						</view>

						<view class="new-form-item">
							<view class="body">
								<view style="width: 156rpx;"> 拿货价 </view>
								<view class="multi-input-wrapper">
									<u-input placeholder="请输入拿货价" style="flex: 1;" v-model="product.price1.price"
										type="number" :disabled="hasMultiSpec"></u-input>
									<view v-if="hasMultiSpec" class="multi-input-overlay"
										@click="handleMultiSpecRowClick"></view>
								</view>
								<view style="color: #2979ff;" @click.stop="setViewer('price1')">设置</view>
							</view>
							<view v-if="product.price1.type" class="footer">
								{{ priceViewType[product.price1.type] }}
								<template v-if="product.price1.users.length">
									：{{ product.price1.users.join(",") }}
								</template>
							</view>
						</view>
						<view class="new-form-item">
							<view class="body">
								<view style="width: 156rpx;"> 批发价 </view>
								<view class="multi-input-wrapper">
									<u-input placeholder="请输入批发价" style="flex: 1;" v-model="product.price2.price"
										type="number" :disabled="hasMultiSpec"></u-input>
									<view v-if="hasMultiSpec" class="multi-input-overlay"
										@click="handleMultiSpecRowClick"></view>
								</view>
								<view style="color: #2979ff;" @click.stop="setViewer('price2')">设置</view>
							</view>
							<view v-if="product.price2.type" class="footer">
								{{ priceViewType[product.price2.type] }}
								<template v-if="product.price2.users.length">
									：{{ product.price2.users.join(",") }}
								</template>
							</view>
						</view>
						<view class="new-form-item">
							<view class="body">
								<view style="width: 156rpx;"> 打包价 </view>
								<view class="multi-input-wrapper">
									<u-input placeholder="请输入打包价" style="flex: 1;" v-model="product.price3.price"
										type="number" :disabled="hasMultiSpec"></u-input>
									<view v-if="hasMultiSpec" class="multi-input-overlay"
										@click="handleMultiSpecRowClick"></view>
								</view>
								<view style="color: #2979ff" @click.stop="setViewer('price3')">设置</view>
							</view>
							<view v-if="product.price3.type" class="footer">
								{{ priceViewType[product.price3.type] }}
								<template v-if="product.price3.users.length">
									：{{ product.price3.users.join(",") }}
								</template>
							</view>
						</view>

						<view class="new-form-item">
							<view class="body">
								<view style="width: 156rpx;"> 代发价 </view>
								<view class="multi-input-wrapper">
									<u-input placeholder="请输入代发价" style="flex: 1;" v-model="product.price4.price"
										type="number" :disabled="hasMultiSpec"></u-input>
									<view v-if="hasMultiSpec" class="multi-input-overlay"
										@click="handleMultiSpecRowClick"></view>
								</view>
								<view style="color: #2979ff" @click.stop="setViewer('price4')">设置</view>
							</view>
							<view v-if="product.price4.type" class="footer">
								{{ priceViewType[product.price4.type] }}
								<template v-if="product.price4.users.length">
									：{{ product.price4.users.join(",") }}
								</template>
							</view>
						</view>

						<view class="new-form-item">
							<view class="body">
								<text style="width: 156rpx;">库存</text>
								<view class="multi-input-wrapper">
									<u-input :placeholder="hasMultiSpec ? '多规格' : '请输入库存'" style="flex: 1;"
										v-model="product.remark.inventory" :disabled="hasMultiSpec"></u-input>
									<view v-if="hasMultiSpec" class="multi-input-overlay"
										@click="handleMultiSpecRowClick"></view>
								</view>
							</view>
						</view>
						<view class="new-form-item">
							<view class="body">
								<text style="width: 156rpx;">重量/kg</text>
								<view class="multi-input-wrapper">
									<u-input :placeholder="hasMultiSpec ? '多规格' : '请输入重量'" style="flex: 1;"
										v-model="product.remark.weight" :disabled="hasMultiSpec"></u-input>
									<view v-if="hasMultiSpec" class="multi-input-overlay"
										@click="handleMultiSpecRowClick"></view>
								</view>
							</view>
						</view>
						<view class="new-form-item">
							<view class="body">
								<view style="width: 156rpx;"> 备注 </view>
								<u-input placeholder="请输入备注" style="flex: 1;" v-model="product.remark.remark"></u-input>
								<view style="color: #2979ff" @click="setViewer('remark')">设置</view>
							</view>
							<view v-if="product.remark.type" class="footer">
								{{ priceViewType[product.remark.type] }}
								<template v-if="product.remark.users.length">
									：{{ product.remark.users.join(",") }}
								</template>
							</view>
						</view>

						<view class="new-form-item">
							<view class="body">
								<view class="label">商品详情图</view>
								<view class="content">
									<custom-uploader ref="detailMediaUploader" :max-selectable="9" @success="handleSuccess"
										upload-path="images/avatar" :existing-images="existingImgs2" :source-type="3" />
								</view>
							</view>
						</view>
					</template>
				</view>
			</view>
		</view>

		<view class="page-footer" style="padding-left: 50rpx; padding-right: 50rpx">
			<view class="my-footer-toolbar">
				<view class="buttons">
					<u-button class="button" plain @click="handleTransfer">转存</u-button>
					<u-button class="button" type="primary" @click="handleTransferAndShare" :loading="isSubmitting"
						:disabled="isSubmitting">转存并分享</u-button>
				</view>
			</view>
			<view class="safe-area-inset-bottom"></view>
		</view>

		<EditSpecDialog ref="editSpecDialog"></EditSpecDialog>
		<EditPriceMarkupDialog ref="editPriceMarkupDialog"></EditPriceMarkupDialog>

		<SelectCategoryDialog ref="selectCategoryDialog" :dataList="dataList"></SelectCategoryDialog>
		<SelectSourceDialog ref="selectSourceDialog" :followingList="followingList"></SelectSourceDialog>

		<u-select v-model="showViewerPicker" :list="viewers" @confirm="confirmViewerPicker"></u-select>

		<view class="share-float-preview" v-if="showSharePopup && currentShareItem">
			<view class="share-preview-header">
				<image src="/subpages/shop/transferProduct/static/pinpan.jpg" class="share-preview-app-icon" mode="aspectFit"></image>
				<text class="share-preview-app-name">微微云相册</text>
			</view>
			<view class="share-preview-title">{{ currentShareItem.description || '商品' }}</view>
			<image v-if="parseSpecList(currentShareItem.imageList)[0]"
				:src="parseSpecList(currentShareItem.imageList)[0] ? getImageUrl(parseSpecList(currentShareItem.imageList)[0]) : ''"
				class="share-preview-image" mode="aspectFill"></image>
			<view class="share-preview-price" v-if="hasVisiblePrice(currentShareItem)">¥{{
				getDisplayPriceText(currentShareItem)
				}}</view>
		</view>

		<u-popup v-model="showSharePopup" mode="bottom" border-radius="24" :closeable="false"
			@close="onSharePopupClose">
			<view class="share-popup-content">
				<view class="share-popup-title">分享</view>
				<view class="share-popup-options">
					<!-- #ifdef MP-WEIXIN -->
					<button class="share-popup-option" open-type="share" :data-item="currentShareItem"
						@click="handleWeixinShareButtonClick">
						<image src="https://qaw.wwyxc.xyz/api/files/images/public/wechat.png" class="share-popup-icon"
							mode="aspectFit"></image>
						<text class="share-popup-text">分享给好友</text>
					</button>
					<!-- #endif -->
					<!-- #ifndef MP-WEIXIN -->
					<view class="share-popup-option" @click="shareToFriend">
						<image src="https://qaw.wwyxc.xyz/api/files/images/public/wechat.png" class="share-popup-icon"
							mode="aspectFit"></image>
						<text class="share-popup-text">分享给好友</text>
					</view>
					<!-- #endif -->

					<view class="share-popup-option" @click="handleShareToMoments">
						<image src="https://qaw.wwyxc.xyz/api/files/images/public/friendcycle.png"
							class="share-popup-icon" mode="aspectFit"></image>
						<text class="share-popup-text">分享朋友圈</text>
					</view>
					<view class="share-popup-option" @click.stop="generatePoster">
						<image src="https://qaw.wwyxc.xyz/api/files/images/public/picture.png" class="share-popup-icon"
							mode="aspectFit"></image>
						<text class="share-popup-text">生成海报</text>
					</view>
					<view class="share-popup-option" @click="copyFriendLink">
						<image src="https://qaw.wwyxc.xyz/api/files/images/public/copylink.png" class="share-popup-icon"
							mode="aspectFit"></image>
						<text class="share-popup-text">复制链接</text>
					</view>
				</view>

				<view class="share-popup-cancel" @click="closeSharePopup">取消</view>
				<view class="safe-area-bottom"></view>
			</view>
		</u-popup>

		<u-popup v-model="showCopyGuidePopup" mode="center" border-radius="24" width="600" :mask-close-able="false">
			<view class="guide-popup-content">
				<view class="guide-title">去朋友圈分享</view>
				<view class="guide-steps">
					<view class="step-item">
						<u-icon name="checkmark" color="#2EB451" size="36"></u-icon>
						<text>文字已自动复制</text>
					</view>
					<view class="step-item">
						<u-icon name="checkmark" color="#2EB451" size="36"></u-icon>
						<text>图片已批量下载</text>
					</view>
				</view>

				<view class="guide-preview-area">
					<view class="guide-placeholder-box">
						<view class="guide-row">
							<view class="guide-avatar"></view>
							<view class="guide-right">
								<view class="guide-name"></view>
								<view class="guide-paste-tip">
									<text>长按粘贴</text>
									<u-icon name="arrow-down-fill" size="20"></u-icon>
								</view>
								<view class="guide-text-line"></view>
								<view class="guide-text-line short"></view>
								<view class="guide-imgs">
									<view class="guide-img"></view>
									<view class="guide-img"></view>
									<view class="guide-img"></view>
								</view>
							</view>
						</view>
						<view class="guide-hand"></view>
					</view>
				</view>

				<view class="guide-actions">
					<view class="guide-btn secondary" @click="handleDontShowAgain">不再显示</view>
					<view class="guide-btn primary" @click="closeCopyGuide">我知道了</view>
				</view>
			</view>
		</u-popup>

		<u-popup v-model="showPosterPopup" mode="center" border-radius="24" width="580" :mask-close-able="true"
			@close="closePosterPopup">
			<view class="poster-modal-container" v-if="currentShareItem">
				<view class="poster-root">
					<image class="poster-top-bg" :src="posterTopBg" mode="aspectFill"></image>
					<view class="poster-top-overlay">
						<view class="poster-user-row">
							<image class="poster-user-avatar" :src="posterOwnerAvatar" mode="aspectFill"></image>
							<view class="poster-user-meta">
								<view class="poster-user-name-line">
									<text class="poster-user-name">{{ posterOwnerName }}</text>
									<u-icon name="checkmark-circle-fill" color="#2EB451" size="30"></u-icon>
								</view>
								<text class="poster-user-tag">向你分享好物</text>
							</view>
						</view>
					</view>

					<view class="poster-card">
						<view class="poster-stats-row">
							<view class="poster-stat">
								<text class="poster-stat-num">{{ posterNewCount }}</text>
								<text class="poster-stat-label">总数</text>
							</view>
							<view class="poster-stat-divider"></view>
							<view class="poster-stat">
								<text class="poster-stat-num">{{ posterHotCount }}</text>
								<text class="poster-stat-label">人气</text>
							</view>
						</view>

						<view class="poster-grid">
							<view class="poster-grid-item" v-for="(slot, idx) in posterPreviewSlots" :key="idx">
								<view class="poster-grid-img-wrap">
									<image v-if="slot.src" :src="slot.src" mode="aspectFill" class="poster-grid-image">
									</image>
								</view>
							</view>
						</view>
					</view>
					<view class="poster-footer">
						<view class="poster-footer-left">
							<text class="poster-quote">“</text>
							<view class="poster-footer-text">
								<view class="poster-footer-title">来自好友的分享！</view>
								<view class="poster-footer-sub">长按识别小程序，查看宝贝</view>
							</view>
						</view>
						<view class="poster-footer-right">
							<view class="poster-qrcode-wrap">
								<image v-if="posterQrCodeUrl" :src="posterQrCodeUrl" class="poster-qrcode"
									mode="aspectFill">
								</image>
								<view class="poster-qrcode-badge">
									<u-icon name="weixin-fill" size="22" color="#fff"></u-icon>
								</view>
							</view>
						</view>
					</view>
				</view>

			</view>
		</u-popup>

		<view v-if="showPosterPopup" class="poster-save-btn-fixed" @click.stop="handleSavePoster">保存到相册</view>

		<canvas canvas-id="productPosterCanvas" class="poster-hidden-canvas" :style="posterCanvasStyle"
			:width="posterCanvasWidthPx" :height="posterCanvasHeightPx"></canvas>
		<canvas canvas-id="shareCanvas" class="share-hidden-canvas"></canvas>

		<!-- 云空间不足时用它弹 VIP 弹窗（见 utils/storageQuotaPrompt.js） -->
		<VipRelease ref="vip_release" />
	</view>
</template>

<script>
import featureEntriesMixin from '@/utils/featureEntries.js';
import EditSpecDialog from "./components/EditSpecDialog.vue";
import SelectCategoryDialog from "./components/SelectCategoryDialog/SelectCategoryDialog.vue";
import EditPriceMarkupDialog from "./components/EditPriceMarkupDialog/EditPriceMarkupDialog.vue";
import SelectSourceDialog from "./components/SelectSourceDialog/SelectSourceDialog.vue";
import CustomUploader from './components/CustomUploader/CustomUploader.vue';
import {
	uploadUrl
} from "@/utils/BaseUrl";
import { parseSpec } from '@/utils/validate.js';
import { getDisplayPriceText as getDisplayPriceTextUtil, getActivePriceKey, parseFirstNumber } from '@/utils/price.js';
import { normalizeImageUrl, getListThumbUrl, getVideoPosterUrl, getMediaType, parseMediaList } from '@/utils/imageUrl.js';
import { getTransferMediaUrl, normalizeTransferMedia, buildTransferMediaState } from '@/utils/transferMedia.js';
import { appendFxUserId, appendFxUserIdToQuery } from '@/utils/shareUtil.js'
import { checkUrlMediaType } from "@/utils/MediaUtil.js";
import VipRelease from "@/components/Vip/release";
import { promptStorageFull } from '@/utils/storageQuotaPrompt.js';


export default {
  mixins: [featureEntriesMixin],
	components: {
		EditSpecDialog,
		SelectCategoryDialog,
		EditPriceMarkupDialog,
		SelectSourceDialog,
		CustomUploader,
		VipRelease
	},
	created() {
		this.dontShowCopyGuide = uni.getStorageSync('dontShowCopyGuide') || false;
	},
	data() {
		return {
			uploadsrc: uploadUrl,
			followingList: [],
			dataList: [],
			isSubmitting: false,
			sourceDisplayPrice: '',
			sourceDisplayPriceNum: 0,
			sourceDisplayPriceLabel: '',
			transferId: null,
			transferredProductId: null,
			showSharePopup: false,
			currentShareItem: null,
			shareImageUrl: '',
			isGeneratingShareImage: false,
			showPosterPopup: false,
			generatedPosterQrCode: '',
			isSwitchingToPoster: false,
			posterOwner: {},
			posterCanvasWidthPx: 1,
			posterCanvasHeightPx: 1,
			showCopyGuidePopup: false,
			dontShowCopyGuide: false,
			posterShopNewCount: 0,
			posterShopHotCount: 0,
			product: {
				image: "",
				description: "",
				location: "永利第三小区北区东门",
				name: "",
				price: {
					price: 0,
					type: null,
					users: [],
				},
				price1: {
					price: 0,
					type: null,
					users: [],
				},
				price2: {
					price: 0,
					type: null,
					users: [],
				},
				price3: {
					price: 0,
					type: null,
					users: [],
				},
				price4: {
					price: 0,
					type: null,
					users: [],
				},
				remark: {
					remark: "",
					weight: "",
					inventory: "",
					type: null,
					users: [],
				},
				deliveryMethod: "a",
				fixedPrice: 0,
				viewer: "0",
				category: 0,
				recognizeShortName: false,
				hideDescPrice: false,
				autoFillPrice: false,
				spec: 0,
				colorTypes: [],
				recognizeSpec: false,
				recognizeColor: false,
				hideContact: false,
				priceMarkupType: "fixed",
				priceMarkupFixed: 0,
				priceMarkupRatio: 0,
				detailList: [],
				sourceList: [],
				// 来源存储字段：数组结构，存储用户的 id 和 nickname
				sourceUserId: [],
				categoryList: [],
				specList: [],
				specDetailList: [],
				imageList: [],
				imageMediaTypes: [],
				imageDocIds: [],
				mainImageDocId: null,
				barcode: "",
				productCode: "",
				detailDocIds: [],
			},
			showViewerPicker: false,
			viewers: [{
				label: "所有人可见",
				value: "0",
			},
			{
				label: "私密可见（仅自己）",
				value: "1",
			},
			],
			priceViewType: {
				1: "公开",
				2: "私密",
				3: "部分可见",
				4: "不给谁看",
			},
			isExpand: false,
			existingImgs2: [],
			existingImgs1: [],
			hasAppliedMarkup: false,
		};
	},
	computed: {
		form() {
			return this.product;
		},
		hasMultiSpec() {
			const details = Array.isArray(this.product && this.product.specDetailList) ? this.product.specDetailList : [];
			if (details.length > 1) return true;
			const checkedCounts = (this.product && Array.isArray(this.product.specList) ? this.product.specList : [])
				.map(s => (Array.isArray(s && s.children) ? s.children.filter(c => c && c.isChecked).length : 0))
				.filter(n => n > 0);
			return checkedCounts.some(n => n > 1);
		},
		specView() {
			const map = (this.product.specList || []).flatMap((item) =>
				(item.children || [])
					.filter(child => child && child.isChecked)
					.map(child => (child.name ?? child.value ?? '').toString().trim())
					.filter(Boolean)
			);
			return map.join(",") || "";
		},
		posterCanvasStyle() {
			const w = Number(this.posterCanvasWidthPx) || 1;
			const h = Number(this.posterCanvasHeightPx) || 1;
			return `width:${w}px;height:${h}px;`;
		},
		posterQrCodeUrl() {
			return this.generatedPosterQrCode || '';
		},
		posterTopBg() {
			const slots = this.posterPreviewSlots;
			return (slots[0] && slots[0].src) ? slots[0].src : '';
		},
		posterOwnerName() {
			return this.posterOwner?.nickname || this.posterOwner?.userNickname || this.currentShareItem?.userNickname || '店主';
		},
		posterOwnerAvatar() {
			const owner = this.posterOwner || {};
			if (owner.userAvatar) return owner.userAvatar;
			if (owner.avatarUrl) return owner.avatarUrl;
			if (owner.avatar) return owner.avatar;
			if (owner.avatarName) return this.getAvatarUrl(owner.avatarName);
			const item = this.currentShareItem || {};
			if (item.avatarName) return this.getAvatarUrl(item.avatarName);
			return 'https://qaw.wwyxc.xyz/api/files/images/public/avatar.png';
		},
		posterNewCount() {
			return this.posterShopNewCount || 0;
		},
		posterHotCount() {
			return this.posterShopHotCount || 0;
		},
		posterPreviewSlots() {
			const item = this.currentShareItem || {};
			const images = item.imageList ? (this.parseSpecList(item.imageList) || []) : [];
			const urlList = images.map(img => this.getImageUrl(img)).filter(Boolean);
			return urlList.slice(0, 4).map((src) => ({
				src
			}));
		}
	},
	watch: {
		showSharePopup: {
			handler(val) {
				if (val) return;
				if (!this.showPosterPopup && !this.isSwitchingToPoster) {
					this.currentShareItem = null;
				}
			}
		},
		showPosterPopup: {
			handler(val) {
				if (val) return;
				if (!this.showSharePopup) return;
			}
		},
		'product.price.price': {
			handler(newVal) {
				if (!newVal) return;
				if (this._isApplyingMarkup) return;
				if (this.hasAppliedMarkup) return;
				const basePrice = parseFloat(newVal) || 0;
				if (basePrice > 0) {
					this._isApplyingMarkup = true;
					const finalPrice = this.applyPriceMarkup(basePrice);
					this.product.price.price = finalPrice;
					this.$nextTick(() => {
						this._isApplyingMarkup = false;
					});
				}
			}
		},
	},
	onShareAppMessage(res) {
		// #ifdef MP-WEIXIN
		if (res && res.from === 'button' && res.target && res.target.dataset && res.target.dataset.item) {
			const item = res.target.dataset.item;
			let imageUrl = '/static/share.jpg';
			if (item.shareImage) {
				imageUrl = item.shareImage;
			} else if (item.imageList) {
				const images = parseSpec(item.imageList);
				if (images && images.length > 0) {
					imageUrl = this.getImageUrl(images[0]);
				}
			} else if (item.image) {
				imageUrl = this.getImageUrl(item.image);
			}

			return {
				title: item.name || '商品分享',
				path: appendFxUserId(`/subpages/shop/productDetail/productDetail?id=${item.id}`),
				imageUrl
			};
		}
		// #endif

		const item = this.currentShareItem || {};
		return {
			title: item.name || this.product.name || '商品分享',
			path: appendFxUserId(item.id ? `/subpages/shop/productDetail/productDetail?id=${item.id}` : (this.transferredProductId ? `/subpages/shop/productDetail/productDetail?id=${this.transferredProductId}` : '/pages/index/index')),
			imageUrl: '/static/share.jpg'
		};
	},
	onShareTimeline() {
		const item = this.currentShareItem || {};
		const id = item.id || this.transferredProductId || '';
		let imageUrl = '/static/share.jpg';
		if (item.shareImage) {
			imageUrl = item.shareImage;
		} else if (item.imageList) {
			const images = parseSpec(item.imageList);
			if (images && images.length > 0) {
				imageUrl = this.getImageUrl(images[0]);
			}
		}
		return {
			title: item.name || this.product.name || '商品分享',
			imageUrl,
			query: appendFxUserIdToQuery(id ? `id=${id}` : '')
		};
	},
	async onLoad(query) {
		console.log('transferProduct query', query)
		if (query.transferId) {
			this.transferId = query.transferId;
			this.sourceDisplayPrice = query.displayPrice ? String(query.displayPrice) : '';
			if (this.sourceDisplayPrice === '[object Object]') this.sourceDisplayPrice = '';
			this.sourceDisplayPriceNum = Number(query.displayPriceNum) || 0;
			this.sourceDisplayPriceLabel = query.displayPriceLabel ? String(query.displayPriceLabel) : '';
			this.showSharePopup = false;
			this.currentShareItem = null;
			this.shareImageUrl = '';
			this.generatedPosterQrCode = '';
			this.showPosterPopup = false;
			this.showCopyGuidePopup = false;
			uni.setNavigationBarTitle({
				title: "一键转存"
			});

			// 分类、关注列表、加价规则均不依赖商品详情；并行请求，避免首屏被辅助数据阻塞。
			const referenceDataPromise = Promise.all([
				this.infoData(),
				this.loadFollowData(),
			]);
			const priceMarkupPromise = this.loadUserPriceMarkupRule();

			// 商品详情优先完成，首屏的图片和表单可更早显示。
			try {
				await this.loadProductData();
			} catch (e) {
				console.error('[transferProduct] loadProductData 异常:', e);
			}
			await Promise.all([referenceDataPromise, priceMarkupPromise]);
			this.syncTransferReferenceData();

			// 打印加载后的数据
			console.log('加载商品数据后:', {
				specDetailList: this.product.specDetailList,
				price: this.product.price,
				markupRule: {
					type: this.product.priceMarkupType,
					fixed: this.product.priceMarkupFixed,
					ratio: this.product.priceMarkupRatio
				}
			});

			// 原引用模式不再使用旧预上传缓存，避免覆盖用户刚编辑的媒体。
			this.loadPosterShopStats();

			// 打印加价规则
			console.log('加载加价规则后:', {
				markupRule: {
					type: this.product.priceMarkupType,
					fixed: this.product.priceMarkupFixed,
					ratio: this.product.priceMarkupRatio
				}
			});

			// 4. ✅ 关键：加载完加价规则后，立即应用加价并重新计算价格
			this.applyInitialPriceMarkup();
		} else {
			uni.showToast({
				title: '参数错误',
				icon: 'none'
			});
			setTimeout(() => {
				uni.navigateBack();
			}, 1500);
		}
	},
	provide() {
		return {
			root: this,
		};
	},
	onHide() {
		['mainMediaUploader', 'detailMediaUploader'].forEach(key => {
			const uploader = this.$refs[key];
			if (uploader && uploader.closePreview) uploader.closePreview();
		});
	},
	methods: {
		normalizeProductViewer(value) {
			const normalized = String(value == null ? '' : value).trim().toLowerCase();
			return ['1', 'private', 'private_only', 'only_self', 'self', '仅自己可见', '私密'].includes(normalized) ?
				'1' : '0';
		},
		syncTransferReferenceData() {
			const findById = (list, source) => {
				const sourceId = source && (source.id ?? source.categoryId ?? source.userId);
				if (sourceId === undefined || sourceId === null) return source;
				return (list || []).find(item => {
					const itemId = item && (item.id ?? item.categoryId ?? item.userId);
					return itemId !== undefined && itemId !== null && String(itemId) === String(sourceId);
				}) || source;
			};
			this.product.categoryList = (this.product.categoryList || [])
				.map(item => findById(this.dataList, item))
				.filter(Boolean);
			this.product.sourceList = (this.product.sourceList || [])
				.map(item => findById(this.followingList, item))
				.filter(Boolean);
			// 用关注列表数据补全来源（sourceUserId）中的昵称
			if (Array.isArray(this.product.sourceUserId) && this.product.sourceUserId.length) {
				this.product.sourceUserId = this.product.sourceUserId.map(item => {
					const itemId = item && (item.id ?? item.userId ?? item._id);
					if (itemId === undefined || itemId === null) return item;
					const followingUser = (this.followingList || []).find(u => {
						const uId = u && (u.userId ?? u.id ?? u._id);
						return uId !== undefined && uId !== null && String(uId) === String(itemId);
					});
					if (followingUser) {
						return {
							...item,
							id: itemId,
							nickname: followingUser.nickname || followingUser.name || followingUser.username || item.nickname || ''
						};
					}
					return item;
				});
			}
		},
		getTransferPreviewUrl(value) {
			const url = this.getImageUrl(value);
			return url ? getListThumbUrl(url, this.uploadsrc, 400) : '';
		},
		getTransferVideoPosterUrl(videoUrl, providedCover = '') {
			const source = this.getImageUrl(videoUrl);
			return providedCover
				? getVideoPosterUrl({ fileUrl: source, coverUrl: this.getImageUrl(providedCover) }, '')
				: getVideoPosterUrl(source, this.uploadsrc);
		},
		buildTransferUploaderImages(mediaList, docIds = [], mediaTypes = []) {
			return normalizeTransferMedia(mediaList, docIds, this.uploadsrc, mediaTypes).map(item => ({
				...item,
				// filePath始终保留原引用，url/缩略图只用于展示。
				url: this.getImageUrl(item.filePath),
				thumbUrl: item.fileType === 'video'
					? this.getTransferVideoPosterUrl(item.filePath, item.coverUrl || item.thumbUrl)
					: this.getTransferPreviewUrl(item.filePath)
			}));
		},
		async loadPosterShopStats() {
			try {
				const targetUserId = this.posterOwner?.userId || uni.getStorageSync('id') || '';
				const [newRes, hotRes] = await Promise.allSettled([
					this.$get('/product/dynamic/stats', { userId: targetUserId }, { showLoading: false }),
					this.$get('/user/shop/visit-count', {}, { showLoading: false })
				]);
				if (newRes.status === 'fulfilled' && newRes.value && newRes.value.success) {
					const data = newRes.value.data;
					if (data && typeof data.totalDynamicCount === 'number') {
						this.posterShopNewCount = data.totalDynamicCount;
					}
				}
				if (hotRes.status === 'fulfilled' && hotRes.value && hotRes.value.code === 200) {
					this.posterShopHotCount = Number(hotRes.value.data) || 0;
				}
			} catch (e) {
				console.warn('[海报] 加载店铺统计数据失败', e);
			}
		},
		// 支持数组、JSON和外链；不拆开URL内部的图片处理参数。
		normalizeMediaListInputForTransfer(value) {
			return normalizeTransferMedia(value, [], this.uploadsrc).map(item => item.filePath);
		},
		handleMultiSpecRowClick() {
			if (!this.hasMultiSpec) return;
			this.handleEditSpecDetail();
		},
		async handleEditSpecDetail() {
			try {
				const defaultPriceNum = parseFirstNumber(this.product && this.product.price ? this.product.price.price : 0) || 0;
				const result = await this.$refs.editSpecDialog.openSpecDetailDirect(
					this.product.specList || [],
					this.product.specDetailList || [],
					defaultPriceNum,
					this.product.remark.inventory || 0,
					{
						fillOtherPricesFromDefault: false,
					}
				);
				if (result && result.specList && result.specDetailList) {
					this.product.specList = result.specList;
					this.product.specDetailList = result.specDetailList;
					if (this.product.specDetailList && this.product.specDetailList.length > 0) {
						this.product.specDetailList = this.product.specDetailList.map(item => {
							const basePrice = parseFloat(item.price);
							if (Number.isFinite(basePrice) && basePrice >= 0) {
								const finalPrice = this.applyPriceMarkup(basePrice);
								return {
									...item,
									price: finalPrice
								};
							}
							return item;
						});
					}
					this.calculatePriceRanges();
				}
			} catch (e) {
				console.error('打开多规格多价格失败:', e);
			}
		},
		// ✅ 新增方法：获取用户加价规则
		async loadUserPriceMarkupRule() {
			try {
				console.log('加载用户加价规则...')
				const res = await this.$get('/user/settings/price-markup-rule', {}, {
					showLoading: false
				});

				if (res.success || res.code === 200) {
					// 设置到商品数据中
					this.product.priceMarkupType = res.data.priceMarkupType || 'fixed';
					this.product.priceMarkupFixed = res.data.priceMarkupFixed || 0;
					this.product.priceMarkupRatio = res.data.priceMarkupRatio || 0;

					console.log('加载用户加价规则成功:', this.product.priceMarkupType, this.product.priceMarkupFixed, this
						.product.priceMarkupRatio);
				}
			} catch (error) {
				console.error('加载用户加价规则失败:', error);
				// 使用默认值
				this.product.priceMarkupType = 'fixed';
				this.product.priceMarkupFixed = 0;
				this.product.priceMarkupRatio = 0;
			}
		},
		// ✅ 新增方法：初始化应用加价规则（避免重复加价）
		applyInitialPriceMarkup() {
			console.log('[applyInitialPriceMarkup] 初始化应用加价规则开始');
			console.log('[applyInitialPriceMarkup] 加价规则:', {
				type: this.product.priceMarkupType,
				fixed: this.product.priceMarkupFixed,
				ratio: this.product.priceMarkupRatio
			});

			// 检查是否已经应用过加价
			if (this.hasAppliedMarkup) {
				console.log('[applyInitialPriceMarkup] 加价规则已经应用过，跳过');
				return;
			}

			// 打印原始数据
			console.log('[applyInitialPriceMarkup] 规格明细原始数据:', this.product.specDetailList);

			// 如果有规格明细，对规格明细中的价格应用加价规则
			if (this.product.specDetailList && this.product.specDetailList.length > 0) {
				console.log('[applyInitialPriceMarkup] 对规格明细应用加价规则');

				this.product.specDetailList = this.product.specDetailList.map(item => {
					// 获取基础价格
					const basePrice = parseFloat(item.price);

					console.log(`[applyInitialPriceMarkup] 规格 ${item.name} 原始价格:`, {
						price: basePrice
					});

					// 应用加价
					const finalPrice = Number.isFinite(basePrice) && basePrice >= 0
						? this.applyPriceMarkup(basePrice) : (basePrice || 0);

					console.log(`[applyInitialPriceMarkup] 规格 ${item.name} 加价后价格:`, {
						price: finalPrice
					});

					return {
						...item,
						price: finalPrice
					};
				});

				console.log('[applyInitialPriceMarkup] 加价后的规格明细:', this.product.specDetailList);

				// 标记已经应用过加价
				this.hasAppliedMarkup = true;

				// 重新计算价格范围
				this.calculatePriceRanges();
			} else if (this.product.price.price || this.product.price.price === 0) {
				// 如果没有规格明细但有售价，直接对售价应用加价
				console.log('[applyInitialPriceMarkup] 直接对售价应用加价规则');

				const basePrice = parseFloat(this.product.price.price);
				console.log('[applyInitialPriceMarkup] 售价原始值:', basePrice);

				if (Number.isFinite(basePrice) && basePrice >= 0) {
					const finalPrice = this.applyPriceMarkup(basePrice);
					console.log(`[applyInitialPriceMarkup] 售价加价: ${basePrice} => ${finalPrice}`);
					this.product.price.price = finalPrice;
					this.hasAppliedMarkup = true;
				}
			} else {
				// 售价为空（包括null），当作0处理，应用加价规则
				console.log('[applyInitialPriceMarkup] 售价为空，当作0处理');

				const basePrice = 0;
				const finalPrice = this.applyPriceMarkup(basePrice);
				this.product.price.price = finalPrice > 0 ? finalPrice : '';
				this.hasAppliedMarkup = true;
			}

			// 强制更新视图
			this.$forceUpdate();
		},
		// ✅ 新增方法：应用加价规则（修复版）
		applyPriceMarkup(basePrice) {
			console.log(
				`[applyPriceMarkup] 应用加价规则开始:`,
				`basePrice=${basePrice} (类型: ${typeof basePrice})`,
				`type=${this.product.priceMarkupType}`,
				`fixed=${this.product.priceMarkupFixed}`,
				`ratio=${this.product.priceMarkupRatio}`
			);

			// 确保 basePrice 是数字
			const numericPrice = parseFloat(basePrice);
			if (isNaN(numericPrice)) {
				console.log('[applyPriceMarkup] 基础价格无效，返回0');
				return 0;
			}

			let finalPrice = numericPrice;

			if (numericPrice === 0) {
				// 售价为0时，只有固定加价才有效
				if (this.product.priceMarkupType === 'fixed') {
					const markup = parseFloat(this.product.priceMarkupFixed) || 0;
					console.log(`[applyPriceMarkup] 售价为0，固定加价: ${markup}`);
					finalPrice = markup;
				} else if (this.product.priceMarkupType === 'ratio') {
					console.log('[applyPriceMarkup] 售价为0，比例加价无效');
					finalPrice = 0;
				}
			} else if (numericPrice > 0) {
				if (this.product.priceMarkupType === 'fixed') {
					const markup = parseFloat(this.product.priceMarkupFixed) || 0;
					console.log(`[applyPriceMarkup] 固定加价计算: ${numericPrice} + ${markup} = ${numericPrice + markup}`);
					finalPrice = numericPrice + markup;
				} else if (this.product.priceMarkupType === 'ratio') {
					const ratio = parseFloat(this.product.priceMarkupRatio) || 0;
					console.log(`[applyPriceMarkup] 比例加价计算: ${numericPrice} * (1 + ${ratio}/100) = ${numericPrice * (1 + ratio / 100)}`);
					finalPrice = numericPrice * (1 + ratio / 100);
				} else {
					console.log('[applyPriceMarkup] 未知的加价类型:', this.product.priceMarkupType);
				}
			} else {
				console.log('[applyPriceMarkup] 基础价格无效（负数），返回0');
				return 0;
			}

			// 保留两位小数
			finalPrice = Math.round(finalPrice * 100) / 100;
			console.log(`[applyPriceMarkup] 最终价格: ${finalPrice}`);
			return finalPrice;
		},
		// ✅ 新增方法：计算价格范围（修复版）
		calculatePriceRanges() {
			console.log('[calculatePriceRanges] 开始计算价格范围');
			const details = this.product.specDetailList;

			if (!details || details.length === 0) {
				console.log('[calculatePriceRanges] 没有规格明细');
				return;
			}

			console.log('[calculatePriceRanges] 规格明细数量:', details.length);

			// 打印每个规格的详细信息
			details.forEach((d, index) => {
				console.log(`[calculatePriceRanges] 规格 ${index + 1}:`, {
					name: d.name,
					price: d.price,
					price1: d.price1,
					price2: d.price2,
					price3: d.price3,
					price4: d.price4
				});
			});

			// 收集所有规格的价格（注意：这里不需要再次应用加价，因为已经在 applyInitialPriceMarkup 中处理过了）
			const allPrices = details.map(d => {
				const price = parseFloat(d.price) || 0;
				console.log(`[calculatePriceRanges] 规格价格 ${d.name}: ${d.price} => ${price}`);
				return price;
			}).filter(v => v > 0);

			// 其他价格字段
			const allPrice1 = details.map(d => parseFloat(d.price1) || 0).filter(v => v > 0);
			const allPrice2 = details.map(d => parseFloat(d.price2) || 0).filter(v => v > 0);
			const allPrice3 = details.map(d => parseFloat(d.price3) || 0).filter(v => v > 0);
			const allPrice4 = details.map(d => parseFloat(d.price4) || 0).filter(v => v > 0);

			console.log('[calculatePriceRanges] 价格数组:', {
				prices: allPrices,
				price1: allPrice1,
				price2: allPrice2,
				price3: allPrice3,
				price4: allPrice4
			});

			// 辅助函数：计算价格范围
			const calculateRange = (priceArray) => {
				if (priceArray.length === 0) return '';
				if (priceArray.length === 1) return this.formatPrice(priceArray[0]);

				const min = Math.min(...priceArray);
				const max = Math.max(...priceArray);
				return min === max ? this.formatPrice(min) : `${this.formatPrice(min)}~${this.formatPrice(max)}`;
			};

			// 计算并更新价格
			const priceRange = calculateRange(allPrices);
			const price1Range = calculateRange(allPrice1);
			const price2Range = calculateRange(allPrice2);
			const price3Range = calculateRange(allPrice3);
			const price4Range = calculateRange(allPrice4);

			console.log('[calculatePriceRanges] 计算出的价格范围:', {
				price: priceRange,
				price1: price1Range,
				price2: price2Range,
				price3: price3Range,
				price4: price4Range
			});

			// 只在价格有效时才更新
			if (priceRange) this.product.price.price = priceRange;
			if (price1Range) this.product.price1.price = price1Range;
			if (price2Range) this.product.price2.price = price2Range;
			if (price3Range) this.product.price3.price = price3Range;
			if (price4Range) this.product.price4.price = price4Range;

			console.log('[calculatePriceRanges] 更新后的产品价格:', this.product.price.price);

			this.$forceUpdate();
		},
		// ✅ 新增方法：格式化价格
		formatPrice(price) {
			// 如果是整数，不显示小数部分
			if (Number.isInteger(price)) {
				return price.toString();
			}
			// 保留两位小数
			return price.toFixed(2);
		},
		// ✅ 新增方法：保存用户加价规则
		async saveUserPriceMarkupRule(rule) {
			try {
				const res = await this.$post('/user/settings/price-markup-rule', rule, {
					showLoading: false
				});

				if (res.success || res.code === 200) {
					console.log('保存用户加价规则成功');
					return true;
				} else {
					console.error('保存用户加价规则失败:', res.message);
					return false;
				}
			} catch (error) {
				console.error('保存用户加价规则异常:', error);
				return false;
			}
		},

		async handleTransfer() {
			console.log('[handleTransfer] 点击转存, isSubmitting=', this.isSubmitting);
			if (this.isSubmitting) {
				console.log('[handleTransfer] 已在提交中，直接返回');
				return;
			}
			const result = await this.performTransfer(false);
			console.log('[handleTransfer] performTransfer 返回:', result);
			if (result && result.success) {
				uni.showToast({
					title: "转存成功",
					icon: "success",
				});
				setTimeout(() => {
					uni.navigateBack();
				}, 1500);
			}
		},
		checkAndHandleDuplicateTransfer() {
			const storageKey = `transferredProductId_${this.transferId}`;
			const savedId = uni.getStorageSync(storageKey);
			if (savedId) {
				this.transferredProductId = savedId;
				return true;
			}
			return false;
		},

		async handleTransferAndShare() {
			console.log('[handleTransferAndShare] 点击转存并分享, isSubmitting=', this.isSubmitting);
			if (this.isSubmitting) {
				console.log('[handleTransferAndShare] 已在提交中，直接返回');
				return;
			}
			const isDuplicate = this.checkAndHandleDuplicateTransfer();
			const result = await this.performTransfer(true);
			console.log('[handleTransferAndShare] performTransfer 返回:', result);
			if (result && result.success) {
				const isUpdate = !!this.transferredProductId;
				uni.showToast({
					title: isDuplicate ? "已转存并分享过相同内容的商品" : "转存成功",
					icon: "success",
				});
			}
		},
		async performTransfer(needShare) {
            if (!this.transferredProductId && !this.allowFeatureEntry('oneClickTransfer')) return null;
			if (this.isSubmitting) return { success: false };
			console.log('[performTransfer] start', {
				needShare,
				imageListLen: Array.isArray(this.product.imageList) ? this.product.imageList.length : (this.product.imageList ? this.product.imageList.length : 0),
				imageDocIdsLen: Array.isArray(this.product.imageDocIds) ? this.product.imageDocIds.length : (this.product.imageDocIds ? this.product.imageDocIds.length : 0),
				detailListLen: Array.isArray(this.product.detailList) ? this.product.detailList.length : (this.product.detailList ? this.product.detailList.length : 0),
				detailDocIdsLen: Array.isArray(this.product.detailDocIds) ? this.product.detailDocIds.length : (this.product.detailDocIds ? this.product.detailDocIds.length : 0),
			});
			// 新文件仍由上传组件负责上传，未完成或失败时不能漏项保存。
			const uploaders = [this.$refs.mainMediaUploader, this.$refs.detailMediaUploader];
			const unfinished = uploaders.some(uploader => uploader && typeof uploader.getFiles === 'function'
				&& uploader.getFiles().some(file => file.pendingUpload || file.failed));
			if (unfinished) {
				uni.showToast({ title: '请等待上传完成，失败文件请删除后重新选择', icon: 'none' });
				this.isSubmitting = false;
				return { success: false };
			}
			this.isSubmitting = true;

			try {
				// 提交前统一对齐原URL和可空ID，旧数据缺ID也不能触发重新下载。
				this.syncMainMediaList(normalizeTransferMedia(this.product.imageList, this.product.imageDocIds, this.uploadsrc, this.product.imageMediaTypes));
				this.handleSuccess(normalizeTransferMedia(this.product.detailList, this.product.detailDocIds, this.uploadsrc));
				// 价格字段处理：空字符串转为null，让后端接受空价格
				const normalizePriceValue = (val) => {
					if (val === '' || val === undefined || val === null) return null;
					const num = parseFloat(val);
					return isNaN(num) ? null : num;
				};

				let params = {
					imageList: this.product.imageList,
					detailList: this.product.detailList,
					imageMediaTypes: this.product.imageMediaTypes,
					imageDocIds: this.product.imageDocIds,
					detailDocIds: this.product.detailDocIds,
					mainImageDocId: this.product.mainImageDocId,
					// 【2026-10-29 说明｜这里绝对不能传 imageList/detailList】
					// 后端 ProductServiceImpl#validateProductRequest 有硬校验：
					// 请求带 imageList → 抛「商品图片请改用imageDocIds提交」；带 detailList → 抛「详情图请改用detailDocIds提交」。
					// 所以转存只能提交 docIds；image_list / detail_list / main_image 三列改由后端
					// syncCreatedMedia()（addProduct）按 docIds 反解后写入，视频商品的封面图则由
					// ensureVideoProductCoverImage() 抽帧生成并作为主图（修「视频商品转存后图片识别不到」）。
					description: this.product.description,
					// 一键转存的可见范围必须明确写入新商品，不能沿用源商品或依赖接口默认值。
					viewer: this.normalizeProductViewer(this.product.viewer),
					categoryList: this.product.categoryList,
					sourceList: this.product.sourceList,
					// 来源存储字段（数组结构，存储用户的 id 和 nickname）
					sourceUserId: JSON.stringify(this.product.sourceUserId),
					barcode: this.product.barcode,
					productCode: this.product.productCode,
					name: this.product.name,
					deliveryMethod: this.product.deliveryMethod,
					fixedPrice: this.product.fixedPrice,

					// 价格字段使用对象格式，空值转为null
					price: {
						price: normalizePriceValue(this.product.price.price),
						type: this.product.price.type,
						users: this.product.price.users || []
					},

					price1: {
						price: this.product.price1.price,
						type: this.product.price1.type,
						users: this.product.price1.users || []
					},

					price2: {
						price: this.product.price2.price,
						type: this.product.price2.type,
						users: this.product.price2.users || []
					},

					price3: {
						price: this.product.price3.price,
						type: this.product.price3.type,
						users: this.product.price3.users || []
					},

					price4: {
						price: this.product.price4.price,
						type: this.product.price4.type,
						users: this.product.price4.users || []
					},

					hideDescPrice: this.product.hideDescPrice,
					autoFillPrice: this.product.autoFillPrice,
					hideContact: this.product.hideContact,
					inventory: this.product.remark.inventory,
					weight: this.product.remark.weight,

					// 备注字段使用对象格式
					remark: {
						remark: this.product.remark.remark,
						type: this.product.remark.type,
						users: this.product.remark.users || []
					},

					specList: this.product.specList.map(spec => ({
						...spec,
						children: spec.children.filter(child => child.isChecked)
					})).filter(spec => spec.children.length > 0),
					specDetailList: this.product.specDetailList,

					priceMarkupType: this.product.priceMarkupType,
					priceMarkupFixed: this.product.priceMarkupFixed,
					priceMarkupRatio: this.product.priceMarkupRatio,
					sourceType: 2,
					sourceProductId: this.transferId ? String(this.transferId) : null,
				};

				console.log("[转存商品] 提交参数:", params);

				// 处理specDetailList
				const normalizeSpecDecimal = (v) => {
					if (v === '' || v === null || v === undefined) return null;
					return v;
				};
				params.specDetailList = (params.specDetailList || []).map(item => ({
					...item,
					image: this.normalizeMediaListInputForTransfer(item.image),
					price: normalizePriceValue(item.price),
					price1: normalizeSpecDecimal(item.price1),
					price2: normalizeSpecDecimal(item.price2),
					price3: normalizeSpecDecimal(item.price3),
					price4: normalizeSpecDecimal(item.price4),
				}));

				// 转存商品
				let result;
				console.log('[performTransfer] 准备提交后端，当前imageDocIds:', this.product.imageDocIds, 'mainImageDocId:', this.product.mainImageDocId);
				if (this.transferredProductId) {
					result = await this.$post(
						`/product/update/${this.transferredProductId}`,
						params, {
						showLoading: true
					}
					);
				} else {
					result = await this.$post(
						"/product/add",
						params, {
						showLoading: true
					}
					);
				}
				console.log('[转存商品] 结果:', result);

				if (result.success) {
					const isUpdate = !!this.transferredProductId;
					if (!isUpdate) {
						this.transferredProductId = result.data;
						const storageKey = `transferredProductId_${this.transferId}`;
						uni.setStorageSync(storageKey, this.transferredProductId);
						// 店铺页不再使用“上次发布”视觉标记；升级后清理旧记录。
						uni.removeStorageSync('__album_last_publish_marker__');
						if (this.transferredProductId != null) {
							// 供重新进入店铺时在列表短缓存期间补拉刚转存的商品。
							let pendingProduct = {};
							try {
								pendingProduct = JSON.parse(JSON.stringify(this.product || {}));
							} catch (e) { /* 快照失败时仍保留商品 ID */ }
							uni.setStorageSync('__shop_pending_published_product__', {
								productId: this.transferredProductId,
								ownerId: uni.getStorageSync('id') || uni.getStorageSync('userId') || '',
								product: {
									...pendingProduct,
									id: this.transferredProductId,
									productId: this.transferredProductId,
									status: pendingProduct.status == null ? 1 : pendingProduct.status,
								},
								publishedAt: Date.now()
							});
						}
					}

					this.isSubmitting = false;

					if (needShare) {
						const sharePriceText = (this.product && this.product.price && this.product.price.price !== undefined && this.product.price.price !== null) ? this.product.price.price : 0;
						const shareItem = {
							id: this.transferredProductId,
							name: this.product.name,
							description: this.product.description,
							imageList: this.product.imageList,
							specDetailList: this.product.specDetailList,
							displayPrice: sharePriceText,
							price: sharePriceText,
						};
						this.openQuickShare(shareItem);
					}
					return result;
				} else {
					uni.showToast({
						title: result.message || "转存失败",
						icon: "none",
					});
					this.handleTransferQuotaError(result.message);
					this.isSubmitting = false;
					return result;
				}
			} catch (error) {
				console.error('[转存商品] 失败:', error);
				const errText = (error && error.message) || error || "转存失败";
				uni.showToast({
					title: errText,
					icon: "none",
				});
				this.handleTransferQuotaError(errText);
				this.isSubmitting = false;
				return { success: false };
			}
		},
		handleTransferQuotaError(message) {
			const text = String(message || '');
			if (!/空间不足|云空间|配额/.test(text)) return;
			// 云空间已满：统一弹 VIP 弹窗（去扩容 / 先去清理）
			promptStorageFull(this, {
				content: '转存会占用云空间，请先清理或扩容后再试'
			});
		},
		async infoData() {
			try {
				const data = await this.$get(`/product/category/level/2`, {}, {
					showLoading: false,
				});
				if (data.success || data.code === 200) {
					this.dataList = data.data || [];
				}
			} catch (error) {
				console.error('[标签分类] 加载失败:', error);
				this.dataList = [];
			}
		},
		async loadFollowData() {
			try {
				const followingRes = await this.$get("/user/follow/following", {}, {
					showLoading: false,
				});
				if (followingRes.code === 200 || followingRes.success) {
					this.followingList = followingRes.data?.list || followingRes.data || [];
				}
			} catch (error) {
				console.error('[关注列表] 加载失败:', error);
				this.followingList = [];
			}
		},
		async loadProductData() {
			try {
				uni.showLoading({
					title: '加载中...'
				});
				const sourceCacheKey = `transferProduct_source_${this.transferId}`;
				const sourceCache = uni.getStorageSync(sourceCacheKey);
				const sourceCacheData = sourceCache && sourceCache.data ? sourceCache.data : null;
				const sourceCacheTime = Number(sourceCache && sourceCache.ts) || 0;
				const cachedProductId = sourceCacheData && (
					sourceCacheData.id || sourceCacheData.productId || sourceCacheData.product_id ||
					sourceCacheData.relaId || sourceCacheData.rela_id
				);
				const cachedProduct = sourceCacheData &&
					String(cachedProductId || '') === String(this.transferId || '') &&
					Date.now() - sourceCacheTime < 10 * 60 * 1000
					? sourceCacheData
					: null;

				let result = null;
				try {
					result = await this.$get(`/product/detail/${this.transferId}`, {}, {
						showLoading: false,
						showError: false,
					});
				} catch (requestError) {
					if (!cachedProduct) throw requestError;
					console.warn('[transferProduct] 详情接口失败，使用入口商品缓存', requestError);
				}

				if ((!result || (!result.success && result.code !== 200)) && cachedProduct) {
					result = {
						success: true,
						code: 200,
						message: '使用入口商品数据',
						data: cachedProduct
					};
				}

				if (result.success || result.code === 200) {
					const data = result.data || {};
					console.log('原始商品数据:', data);
					const sourceLabel = (this.sourceDisplayPriceLabel && String(this.sourceDisplayPriceLabel).trim())
						? this.sourceDisplayPriceLabel
						: (data && data.displayPriceLabel ? String(data.displayPriceLabel) : '');
					const activePriceKeyFromLabel = getActivePriceKey(sourceLabel ? String(sourceLabel).trim() : '');

					const safeParseJson = (value, fallback) => {
						if (value === null || value === undefined || value === '') return fallback;
						if (typeof value !== 'string') return value;
						try {
							return JSON.parse(value);
						} catch (e) {
							return fallback;
						}
					};

					const normalizeMediaListInput = value => parseMediaList(value);

					const rawSpecList = safeParseJson(data.specList, []);
					const rawSpecDetailList = safeParseJson(data.specDetailList, []);
					const rawCategoryList = safeParseJson(data.categoryList, []);
					const rawSourceList = safeParseJson(data.sourceList, []);
					let rawImageList = normalizeMediaListInput(data.imageList);

					if (!rawImageList.length) {
						const imageKeys = [
							'images',
							'image',
							'mainImage',
							'mainImages',
							'imageUrl',
							'imageUrls',
							'picUrls',
							'picUrl',
							'pictures',
							'picture',
							'thumb',
							'thumbs',
						];
						for (const k of imageKeys) {
							const v = data && Object.prototype.hasOwnProperty.call(data, k) ? data[k] : undefined;
							const normalized = normalizeMediaListInput(v);
							if (normalized && normalized.length) {
								rawImageList = normalized;
								break;
							}
						}
					}
					let rawDetailList = normalizeMediaListInput(data.detailList);
					if (!rawDetailList.length) {
						const detailKeys = [
							'detailImages',
							'detailImageList',
							'detailImage',
							'detailImgs',
							'details',
							'detailPics',
							'detailPictures',
							'detailPhotos',
						];
						for (const k of detailKeys) {
							const v = data && Object.prototype.hasOwnProperty.call(data, k) ? data[k] : undefined;
							const normalized = normalizeMediaListInput(v);
							if (normalized && normalized.length) {
								rawDetailList = normalized;
								break;
							}
						}
					}
					const normalizeSpecList = (specList, specDetailList) => {
						const rawList = Array.isArray(specList) ? specList : [];
						const rawDetails = Array.isArray(specDetailList) ? specDetailList : [];
						const hasOptionShape = rawList.some(s => s && Array.isArray(s.children));
						const isApiDetailFormat = !!(rawList[0] && rawList[0].specName && rawList[0].specValue);
						const detailsForBuild = rawDetails.length ? rawDetails : (isApiDetailFormat ? rawList : []);

						const normalizeName = (v) => (v === null || v === undefined) ? '' : String(v).trim();
						const uniqNames = (arr) => Array.from(new Set((arr || []).map(normalizeName).filter(Boolean)));

						const ruleNameList = uniqNames(detailsForBuild.map(d => d && (d.specValue ?? d.ruleValue ?? d.value)));
						const colorNameList = uniqNames(detailsForBuild.map(d => d && (d.subSpecValue ?? d.colorValue)));
						const ruleValues = new Set(ruleNameList);
						const colorValues = new Set(colorNameList);
						const hasDetails = detailsForBuild.length > 0;

						const buildSpecFromDetails = () => {
							const list = [];
							if (ruleNameList.length) {
								list.push({
									title: '规则',
									key: 'rule',
									children: ruleNameList.map(name => ({
										name,
										isChecked: true
									}))
								});
							}
							if (colorNameList.length) {
								list.push({
									title: '颜色',
									key: 'color',
									children: colorNameList.map(name => ({
										name,
										isChecked: true
									}))
								});
							}
							return list;
						};

						if (!hasOptionShape) {
							const built = buildSpecFromDetails();
							return built.length ? built : rawList;
						}

						const isRuleSpec = (spec) => {
							const specKey = spec && (spec.key || spec.title);
							return specKey === 'rule' || specKey === '规则' || specKey === '尺码';
						};
						const isColorSpec = (spec) => {
							const specKey = spec && (spec.key || spec.title);
							return specKey === 'color' || specKey === '颜色';
						};

						const normalized = rawList.map(spec => {
							const isRule = isRuleSpec(spec);
							const isColor = isColorSpec(spec);
							let children = Array.isArray(spec && spec.children) ? spec.children : [];
							if (isRule && children.length === 0 && ruleNameList.length) {
								children = ruleNameList.map(name => ({
									name,
									isChecked: true
								}));
							}
							if (isColor && children.length === 0 && colorNameList.length) {
								children = colorNameList.map(name => ({
									name,
									isChecked: true
								}));
							}

							return {
								...spec,
								children: children.map(child => {
									const name = normalizeName(child && (child.name ?? child.value));
									const hasExplicitChecked = child && Object.prototype.hasOwnProperty.call(child, 'isChecked');
									if (isRule) {
										const shouldCheck = hasDetails ? ruleValues.has(name) : (hasExplicitChecked ? !!child.isChecked : true);
										return {
											...child,
											isChecked: shouldCheck
										};
									}
									if (isColor) {
										const shouldCheck = hasDetails ? colorValues.has(name) : (hasExplicitChecked ? !!child.isChecked : true);
										return {
											...child,
											isChecked: shouldCheck
										};
									}
									return hasExplicitChecked ? child : {
										...child,
										isChecked: true
									};
								})
							};
						});

						const hasRule = normalized.some(isRuleSpec);
						const hasColor = normalized.some(isColorSpec);
						if (!hasRule && ruleNameList.length) {
							normalized.push({
								title: '规则',
								key: 'rule',
								children: ruleNameList.map(name => ({
									name,
									isChecked: true
								}))
							});
						}
						if (!hasColor && colorNameList.length) {
							normalized.push({
								title: '颜色',
								key: 'color',
								children: colorNameList.map(name => ({
									name,
									isChecked: true
								}))
							});
						}

						return normalized;
					};

					const normalizePrice = (key) => {
						const v = data[key];
						if (v && typeof v === 'object') {
							const raw = v.price;
							return {
								price: (raw === undefined || raw === null || raw === '' || typeof raw === 'object') ? '' : raw,
								type: v.type ?? null,
								users: Array.isArray(v.users) ? v.users : []
							};
						}
						const typeKey = `${key}Type`;
						const usersKey = `${key}Users`;
						const raw = data[key];
						return {
							price: (raw === undefined || raw === null || raw === '' || typeof raw === 'object') ? '' : raw,
							type: data[typeKey] || null,
							users: safeParseJson(data[usersKey], [])
						};
					};

					const remarkObj = (data.remark && typeof data.remark === 'object') ? data.remark : null;
					const remarkType = remarkObj ? remarkObj.type : (data.remarkType || null);
					const remarkUsers = remarkObj ? (Array.isArray(remarkObj.users) ? remarkObj.users : []) : safeParseJson(data.remarkUsers, []);
					const remarkText = remarkObj ? remarkObj.remark : (data.remark || "");

					// 保存当前的加价规则（避免被覆盖）
					const currentMarkupType = this.product.priceMarkupType;
					const currentMarkupFixed = this.product.priceMarkupFixed;
					const currentMarkupRatio = this.product.priceMarkupRatio;

					const isApiDetailFormat = !!(Array.isArray(rawSpecList) && rawSpecList[0] && rawSpecList[0].specName && rawSpecList[0].specValue);
					const specDetailSource = (Array.isArray(rawSpecDetailList) && rawSpecDetailList.length > 0)
						? rawSpecDetailList
						: (isApiDetailFormat ? rawSpecList : []);

					const inferActivePriceKeyForSpec = () => {
						const fallbackKey = activePriceKeyFromLabel || 'price';
						const sourceNum = Number(this.sourceDisplayPriceNum);
						const displayNum = Number.isFinite(sourceNum) && sourceNum > 0
							? sourceNum
							: (Number.isFinite(Number(data && data.displayPriceNum))
								? Number(data.displayPriceNum)
								: (Number.isFinite(Number(data && data.displayPrice))
									? Number(data.displayPrice)
									: (Number.isFinite(Number(data && data.priceNum))
										? Number(data.priceNum)
										: (data && data.price && typeof data.price === 'object' && Number.isFinite(Number(data.price.price)) ? Number(data.price.price) : null))));
						if (!Number.isFinite(displayNum)) return fallbackKey;
						const first = Array.isArray(specDetailSource) && specDetailSource.length ? specDetailSource[0] : null;
						if (!first) return fallbackKey;
						const keys = ['price', 'price1', 'price2', 'price3', 'price4'];
						const matched = keys.find(k => {
							const n = Number(first && first[k]);
							return Number.isFinite(n) && Math.abs(n - displayNum) < 0.0001;
						});
						return matched || fallbackKey;
					};

					const activePriceKey = inferActivePriceKeyForSpec();

					const cleanedSpecDetailList = (Array.isArray(specDetailSource) ? specDetailSource : []).map(item => {
						const rawActive = item ? item[activePriceKey] : null;
						const activeNum = Number(rawActive);
						const priceNum = Number(item && item.price);
						const nextPrice = Number.isFinite(activeNum) && activeNum > 0
							? activeNum
							: (Number.isFinite(priceNum) ? priceNum : 0);
						const stockNum = Number(item && item.stock);
						const invNum = Number(data && data.inventory);
						const nextStock = Number.isFinite(stockNum)
							? stockNum
							: (Number.isFinite(invNum) ? invNum : 0);
						const weightNum = Number(item && item.weight);
						const productWeightNum = Number(data && data.weight);
						const nextWeight = Number.isFinite(weightNum) && weightNum > 0
							? weightNum
							: (Number.isFinite(productWeightNum) && productWeightNum > 0 ? productWeightNum : 0);
						return {
							...item,
							price: nextPrice,
							stock: nextStock,
							weight: nextWeight,
							price1: "",
							price2: "",
							price3: "",
							price4: ""
						};
					});

					this.product = {
						...this.product,
						...data,
						// 保持原有的加价规则
						priceMarkupType: currentMarkupType,
						priceMarkupFixed: currentMarkupFixed,
						priceMarkupRatio: currentMarkupRatio,
						specList: normalizeSpecList(rawSpecList, cleanedSpecDetailList),
						price: normalizePrice('price'),
						// 修复：一键转存时，不复制其他价格（拿货价、批发价等），只保留售价
						price1: {
							price: "",
							type: null,
							users: []
						},
						price2: {
							price: "",
							type: null,
							users: []
						},
						price3: {
							price: "",
							type: null,
							users: []
						},
						price4: {
							price: "",
							type: null,
							users: []
						},
						remark: {
							inventory: data.inventory || "",
							weight: data.weight || "",
							remark: remarkText,
							type: remarkType,
							users: remarkUsers
						},
						// 修复：一键转存时，清空规格明细中的其他价格
						specDetailList: cleanedSpecDetailList,
						// 默认分类标记去掉：转存默认不携带源商品分类，用户可在转存页自行选择
						category: 0,
						categoryId: null,
						categoryIds: [],
						categoryList: [],
					sourceList: (Array.isArray(rawSourceList) ? rawSourceList : [])
						.map(source => this.followingList.find(item => item.id == source.id) || source)
						.filter(Boolean),
					};
					// 兼容后端返回的 sourceUserId（可能是字符串或数组）
					const rawSourceUserId = safeParseJson(data.sourceUserId, []);
					this.product.sourceUserId = Array.isArray(rawSourceUserId) ? rawSourceUserId : [];
					// 默认来源：刚进入未选择来源时，显示产品详情里创建者（createUserId），昵称从关注列表中查询
					const creatorObj = data.createUser || data.creator || data.seller || {};
					const creatorId = data.createUserId || data.createUserID || creatorObj.id || creatorObj.userId || data.userId || data.sellerId || data.ownerId;
					if (creatorId && !this.product.sourceUserId.length) {
						const followingUser = (this.followingList || []).find(item => {
							const itemId = item && (item.userId ?? item.id ?? item._id);
							return itemId !== undefined && itemId !== null && String(itemId) === String(creatorId);
						});
						this.product.sourceUserId = [{
							id: creatorId,
							nickname: (followingUser && (followingUser.nickname || followingUser.name || followingUser.username)) || ''
						}];
						console.log('this.product.sourceUserId', this.product.sourceUserId)
					}
					const mainMedia = normalizeTransferMedia(rawImageList, data.imageDocIds, this.uploadsrc, data.imageMediaTypes);
					const detailMedia = normalizeTransferMedia(rawDetailList, data.detailDocIds, this.uploadsrc);
					this.syncMainMediaList(mainMedia);
					this.handleSuccess(detailMedia);
					// 默认所有人可见：转存商品不继承源商品的可见性
					this.product.viewer = "0";
					// 默认所有人可见：所有价格默认公开(1)，用户可在转存页通过"设置"改为私密(2)
					this.product.price.type = 1;
					this.product.price.users = [];
					this.product.price1.type = 1;
					this.product.price1.users = [];
					this.product.price2.type = 1;
					this.product.price2.users = [];
					this.product.price3.type = 1;
					this.product.price3.users = [];
					this.product.price4.type = 1;
					this.product.price4.users = [];


					const normalizePriceTextInput = (raw) => {
						if (raw === undefined || raw === null) return '';
						if (typeof raw === 'object') return '';
						const s = String(raw).trim();
						if (!s || s === '[object Object]') return '';
						return s;
					};
					const sourceDisplayText = normalizePriceTextInput(this.sourceDisplayPrice);
					if (sourceDisplayText) {
						this.product.price.price = sourceDisplayText;
					} else {
						const initialDisplayPriceText = normalizePriceTextInput(this.getDisplayPriceText(data));
						if (initialDisplayPriceText) {
							this.product.price.price = initialDisplayPriceText;
						}
					}
					this.existingImgs1 = this.buildTransferUploaderImages(mainMedia)
					this.existingImgs2 = this.buildTransferUploaderImages(detailMedia)

					console.log('商品数据加载成功:', this.product);

					// 转存文案设置不阻塞首屏显示，加载完成后再异步应用。
					this.applyTransferSettings().catch(error => {
						console.error('应用商品转存设置失败:', error);
					});
				} else {
					uni.showToast({
						title: result.message || '加载失败',
						icon: 'none'
					});
				}
			} catch (error) {
				console.error('加载商品数据失败:', error);
				uni.showToast({
					title: '加载失败',
					icon: 'none'
				});
			} finally {
				uni.hideLoading();
			}
		},
		// 应用商品转存设置
		async applyTransferSettings() {
			try {
				let settings = { hideDescPrice: false, autoFillPrice: false, hideContact: false };
				try {
					const settingsRes = await this.$get('/user/settings/product', {}, { showLoading: false });
					if (settingsRes && settingsRes.data) {
						settings = settingsRes.data;
					}
				} catch (e) {
					const local = uni.getStorageSync('product_settings');
					if (local) settings = local;
				}

				let desc = this.product.description || '';

				// 1. 提取价格（在屏蔽前提取）
				if (settings.autoFillPrice && desc) {
					const extracted = this.extractPriceFromText(desc);
					if (extracted !== null && (!this.product.price.price || this.product.price.price === '')) {
						this.product.price.price = String(extracted);
						console.log('[转存设置] 自动提取价格:', extracted);
					}
				}

				// 2. 屏蔽描述价格
				if (settings.hideDescPrice && desc) {
					desc = this.filterPriceFromText(desc);
				}

				// 3. 屏蔽联系方式
				if (settings.hideContact && desc) {
					desc = this.filterContactFromText(desc);
				}

				this.product.description = desc;
			} catch (e) {
				console.error('应用转存设置失败:', e);
			}
		},

		extractPriceFromText(text) {
			if (!text) return null;
			const patterns = [
				/(?:售价|价格|零售价|吊牌价|标价|报价|单价)[:\s：]*[¥￥$]?\s*(\d+(?:\.\d{1,2})?)/,
				/[¥￥]\s*(\d+(?:\.\d{1,2})?)/,
				/(\d+(?:\.\d{1,2})?)\s*元/,
				/(?:price)[:\s：]*(\d+(?:\.\d{1,2})?)/i
			];
			for (const p of patterns) {
				const m = text.match(p);
				if (m && m[1]) {
					const v = parseFloat(m[1]);
					if (v > 0 && v < 100000) return v;
				}
			}
			return null;
		},

		filterPriceFromText(text) {
			if (!text) return text;
			let r = text;
			r = r.replace(/(?:售价|价格|零售价|吊牌价|标价|报价|单价|拿货价|批发价|出厂价|成本价|代发价)[:\s：]*[¥￥$]?\s*\d+(?:\.\d{1,2})?\s*元?/g, '');
			r = r.replace(/[¥￥]\s*\d+(?:\.\d{1,2})?/g, '');
			r = r.replace(/\d+(?:\.\d{1,2})?\s*元/g, '');
			return r.replace(/\n{3,}/g, '\n\n').trim();
		},

		filterContactFromText(text) {
			if (!text) return text;
			let r = text;
			r = r.replace(/(?:微信|wx|weixin|V信|v信|薇信|威信)[号:\s：]*[A-Za-z0-9_\-]{4,20}/gi, '');
			r = r.replace(/(?:QQ|qq|Qq)[号:\s：]*\d{5,12}/g, '');
			r = r.replace(/(?:电话|手机|tel|TEL|联系|咨询)[号:\s：]*1[3-9]\d{9}/g, '');
			r = r.replace(/1[3-9]\d{9}/g, '');
			return r.replace(/\n{3,}/g, '\n\n').trim();
		},

		handleSuccess(files) {
			const stableFiles = (Array.isArray(files) ? files : []).filter(file => file && !file.pendingUpload && !file.failed);
			const media = buildTransferMediaState(stableFiles, this.uploadsrc);
			this.product.detailList = media.urls;
			this.product.detailDocIds = media.docIds;
		},
		handleSuccessimageList(files) {
			// 优先读取上传组件的完整列表，避免分批上传时被本批结果覆盖
			const latestFiles = this.getMainMediaFiles(files);
			this.syncMainMediaList(latestFiles);
		},
		handleMainMediaRemove() {
			// 删除后同步完整列表，确保父组件与上传组件状态一致
			const latestFiles = this.getMainMediaFiles([]);
			this.syncMainMediaList(latestFiles);
		},
		getMainMediaFiles(fallbackFiles = []) {
			const uploader = this.$refs.mainMediaUploader;
			if (uploader && typeof uploader.getFiles === 'function') {
				const list = uploader.getFiles();
				if (Array.isArray(list)) return list;
			}
			return Array.isArray(fallbackFiles) ? fallbackFiles : [];
		},
		syncMainMediaList(files) {
			const stableFiles = (Array.isArray(files) ? files : []).filter(file => file && !file.pendingUpload && !file.failed);
			const media = buildTransferMediaState(stableFiles, this.uploadsrc);
			this.product.imageList = media.urls;
			this.product.imageMediaTypes = media.mediaTypes;
			this.product.imageDocIds = media.docIds;
			this.product.mainImageDocId = media.mainImageDocId;
		},
		getMainMediaType(item, index = -1) {
			if (item && typeof item === 'object' && !Array.isArray(item)) {
				const explicitType = String(item.fileType || '').toLowerCase();
				if (explicitType === 'video' || explicitType === 'image') return explicitType;
			}
			if (index >= 0 && Array.isArray(this.product.imageMediaTypes)) {
				const cachedType = String(this.product.imageMediaTypes[index] || '').toLowerCase();
				if (cachedType === 'video' || cachedType === 'image') return cachedType;
			}
			return this.isVideoUrl(item) ? 'video' : 'image';
		},
		getFirstNonVideoMainMediaIndex() {
			const list = Array.isArray(this.product.imageList) ? this.product.imageList : [];
			for (let i = 0; i < list.length; i++) {
				if (this.getMainMediaType(list[i], i) !== 'video') {
					return i;
				}
			}
			return -1;
		},
		async handleEditSpec() {
			try {
				const defaultPriceNum = parseFirstNumber(this.product && this.product.price ? this.product.price.price : 0) || 0;
				const result = await this.$refs.editSpecDialog.open(
					this.product.specList || [],
					this.product.specDetailList || [],
					defaultPriceNum,
					this.product.remark.inventory || 0,
					{
						fillOtherPricesFromDefault: false
					}
				);

				// 只有点击确定返回数据时才更新
				if (result && result.specList && result.specDetailList) {
					console.log('收到规格弹窗返回的数据:', result);
					this.product.specList = result.specList;
					this.product.specDetailList = result.specDetailList;

					// ✅ 对规格明细中的价格应用加价规则
					if (this.product.specDetailList && this.product.specDetailList.length > 0) {
						this.product.specDetailList = this.product.specDetailList.map(item => {
							const basePrice = parseFloat(item.price);
							if (Number.isFinite(basePrice) && basePrice >= 0) {
								const finalPrice = this.applyPriceMarkup(basePrice);
								console.log(`规格价格加价: ${item.price} => ${finalPrice}`);
								return {
									...item,
									price: finalPrice
								};
							}
							return item;
						});
					}

					// ✅ 调用价格计算（这里会直接使用已加价的价格）
					this.calculatePriceRanges();

					uni.showToast({
						title: '规格设置成功',
						icon: 'success',
						duration: 1500
					});
				}
			} catch (error) {
				console.error('处理规格设置失败:', error);
				uni.showToast({
					title: '规格设置失败',
					icon: 'none'
				});
			}
		},
		async handleEditPriceMarkup() {
			try {
				const result = await this.$refs.editPriceMarkupDialog.open({
					priceMarkupType: this.product.priceMarkupType,
					priceMarkupFixed: this.product.priceMarkupFixed,
					priceMarkupRatio: this.product.priceMarkupRatio,
				});

				if (result) {
					this.product.priceMarkupType = result.priceMarkupType;
					this.product.priceMarkupFixed = result.priceMarkupFixed;
					this.product.priceMarkupRatio = result.priceMarkupRatio;

					// ✅ 保存到用户设置
					const saveSuccess = await this.saveUserPriceMarkupRule(result);

					if (saveSuccess) {
						// ✅ 立即重新应用加价规则到所有价格
						this.applyInitialPriceMarkup();

						uni.showToast({
							title: '加价规则保存成功',
							icon: 'success',
							duration: 1500
						});
					}
				}
			} catch (error) {
				console.error('处理加价规则失败:', error);
			}
		},
		async handleSelectCategory() {
			try {
				const resList = await this.$refs.selectCategoryDialog.open(this.product.categoryList);
				this.product.categoryList = resList;
			} catch (error) {
				console.error('[选择标签分类] 失败:', error);
			}
		},
		async handleSelectSource() {
			try {
				const resList = await this.$refs.selectSourceDialog.open(
					this.product.sourceUserId
				);
				this.product.sourceUserId = resList;
				// sourceUserId 由用户选择的来源生成（数组结构，存储用户的 id 和 nickname）
				// this.product.sourceUserId = (resList || [])
				// 	.map(item => ({
				// 		id: item.userId || item.id,
				// 		nickname: item.nickname || item.name || item.username || ''
				// 	}))
				// 	.filter(item => item.id);this.product.sourceUserId = (resList || [])
				// 	.map(item => ({
				// 		id: item.userId || item.id,
				// 		nickname: item.nickname || item.name || item.username || ''
				// 	}))
				// 	.filter(item => item.id);
			} catch (error) {
				console.error('[选择来源] 失败:', error);
			}
		},
		setViewer(name) {
			const selected = (this.product && this.product[name] && Array.isArray(this.product[name].users)) ?
				this.product[name].users.join(',') :
				'';
			const type = (this.product && this.product[name] && this.product[name].type !== null && this.product[name].type !== undefined) ?
				this.product[name].type :
				'';
			uni.navigateTo({
				url: `/subpages/shop/setViewer/index?field=${name}&type=${encodeURIComponent(type)}&selected=${encodeURIComponent(selected)}`,
				events: {
					getRes: (data) => {
						this.product[name].type = data.type;
						this.product[name].users = data.users;
					},
				},
			});
		},
		confirmViewerPicker(e) {
			this.product.viewer = e[0].value;
		},
		getAvatarUrl(avatarName) {
			return avatarName ? normalizeImageUrl(avatarName, this.uploadsrc) : 'https://qaw.wwyxc.xyz/api/files/images/public/avatar.png';
		},
		// 转存保存原链接，预览缩略图和签名参数不会替换掉原资源。
		getImageUrl(img) {
			const reference = getTransferMediaUrl(img, this.uploadsrc);
			return /^(?:https?:)?\/\//i.test(reference) ? reference : normalizeImageUrl(reference, this.uploadsrc);
		},
		parseSpecList(specList) {
			return parseSpec(specList);
		},
		hasVisiblePrice(item) {
			return !!this.getDisplayPriceText(item);
		},
		getDisplayPriceText(item) {
			if (!item) return '';
			const pickPriceValue = (raw) => {
				if (raw && typeof raw === 'object') {
					const v = raw.price !== undefined ? raw.price : (raw.value !== undefined ? raw.value : null);
					if (v === undefined || v === null) return '';
					if (typeof v === 'object') return '';
					return v;
				}
				if (raw === undefined || raw === null) return '';
				return raw;
			};
			const normalized = {
				displayPrice: item.displayPrice,
				price: pickPriceValue(item.price),
			};
			return getDisplayPriceTextUtil(normalized);
		},
		getMinPrice(item) {
			if (!item) return 0;
			const details = Array.isArray(item.specDetailList) ? item.specDetailList : [];
			if (details.length > 0) {
				let min = Infinity;
				details.forEach(d => {
					const v = parseFloat(d && d.price);
					if (Number.isFinite(v) && v > 0 && v < min) min = v;
				});
				if (min !== Infinity) return min;
			}
			const raw = (item.price && typeof item.price === 'object') ? item.price.price : item.price;
			if (raw == null || raw === '') return 0;
			if (typeof raw === 'number') return raw;
			const s = String(raw);
			if (s.includes('~')) {
				const parts = s.split('~').map(p => parseFloat(String(p).trim())).filter(n => Number.isFinite(n));
				return parts.length ? Math.min(...parts) : 0;
			}
			const n = parseFloat(s);
			return Number.isFinite(n) ? n : 0;
		},
		openQuickShare(item) {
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
		prepareShareData() {
			if (!this.currentShareItem) return null;
			const images = this.parseSpecList(this.currentShareItem.imageList);
			let imageUrl = images && images.length > 0 ? this.getImageUrl(images[0]) : '/static/share.jpg';
			if (this.shareImageUrl) {
				imageUrl = this.shareImageUrl;
			}
			const path = `/subpages/shop/productDetail/productDetail?id=${this.currentShareItem.id}`;
			const priceText = this.getDisplayPriceText(this.currentShareItem);
			const title = priceText ? `【￥${priceText}】${this.currentShareItem.name || '商品分享'}` : (this.currentShareItem.name || '商品分享');
			return {
				title,
				desc: this.currentShareItem.description || '分享一个好商品',
				imageUrl,
				path
			};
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

				const displayPriceText = this.getDisplayPriceText(item);
				const priceText = displayPriceText ? `¥${displayPriceText}` : '价格私密';
				ctx.setFillStyle('#e64340');
				ctx.setFontSize(40);
				// - 与 shareCover.js 的 CARD_FONT_FAMILY 一致（DIN/Roboto Condensed 跨端生效）
				ctx.font = 'bold 40px "DIN Alternate", "sans-serif-condensed", sans-serif';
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
								if (this.$set) {
									this.$set(item, 'shareImage', res.tempFilePath);
									if (this.currentShareItem && this.currentShareItem.id === item.id) {
										this.$set(this.currentShareItem, 'shareImage', res.tempFilePath);
									}
								} else {
									item.shareImage = res.tempFilePath;
									if (this.currentShareItem && this.currentShareItem.id === item.id) {
										this.currentShareItem.shareImage = res.tempFilePath;
									}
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
		handleWeixinShareButtonClick() {
			if (!this.currentShareItem) return;
			setTimeout(() => {
				this.closeSharePopup();
			}, 300);
		},
		handleShareToMoments() {
			const item = this.currentShareItem;
			if (!item) return;
			this.closeSharePopup();

			// 修复：只使用 description，如果没有 description 则使用 name，避免重复
			// 修复：不包含价格标签
			const shareText = item.description || item.name || '商品分享';

			uni.setClipboardData({
				data: shareText,
				success: () => {
					this.downloadImagesForShare(item);
					if (!this.dontShowCopyGuide) {
						this.showCopyGuidePopup = true;
					} else {
						uni.showToast({
							title: '文字已复制，图片已批量下载',
							icon: 'none',
							duration: 2000
						});
					}
				}
			});
		},
		shareToFriend() {
			if (!this.currentShareItem) return;
			const shareData = this.prepareShareData();
			if (!shareData) return;

			// #ifdef MP-WEIXIN
			uni.showShareMenu({
				withShareTicket: true,
				menus: ['shareAppMessage', 'shareTimeline']
			});
			uni.showToast({
				title: '请点击右上角分享',
				icon: 'none',
				duration: 2000
			});
			return;
			// #endif

			uni.share({
				provider: "weixin",
				scene: "WXSceneSession",
				type: 0,
				title: shareData.title,
				summary: shareData.desc,
				imageUrl: shareData.imageUrl,
				href: shareData.path,
				success: () => {
					uni.showToast({
						title: "已分享给好友",
						icon: "success"
					});
				},
				fail: () => {
					uni.showToast({
						title: "分享失败",
						icon: "none"
					});
				}
			});
		},
		shareToMoment() {
			if (!this.currentShareItem) return;
			const shareData = this.prepareShareData();
			if (!shareData) return;

			// #ifdef MP-WEIXIN
			uni.showShareMenu({
				withShareTicket: true,
				menus: ['shareAppMessage', 'shareTimeline']
			});
			uni.showToast({
				title: '请点击右上角分享 -> 分享到朋友圈',
				icon: 'none',
				duration: 2000
			});
			return;
			// #endif

			uni.share({
				provider: "weixin",
				scene: "WXSenceTimeline",
				type: 0,
				title: shareData.title,
				imageUrl: shareData.imageUrl,
				success: () => {
					uni.showToast({
						title: "已分享到朋友圈",
						icon: "success"
					});
				},
				fail: () => {
					uni.showToast({
						title: "分享失败",
						icon: "none"
					});
				}
			});
		},
		copyFriendLink() {
			if (!this.currentShareItem) return;
			this.showSharePopup = false;
			const item = this.currentShareItem;
			const content = `${item.name}\n${item.description || ''}`;
			uni.setClipboardData({
				data: content,
				success: () => {
					this.downloadImagesForShare(item);
					if (!this.dontShowCopyGuide) {
						this.showCopyGuidePopup = true;
					} else {
						uni.showToast({
							title: '复制并下载成功',
							icon: 'success'
						});
					}
				}
			});
		},
		async downloadImagesForShare(item) {
			const images = this.parseSpecList(item.imageList);
			if (!images || images.length === 0) return;
			for (let i = 0; i < images.length; i++) {
				const imageUrl = this.getImageUrl(images[i]);
				try {
					const downloadRes = await uni.downloadFile({
						url: imageUrl
					});
					if (downloadRes.statusCode === 200) {
						await uni.saveImageToPhotosAlbum({
							filePath: downloadRes.tempFilePath
						});
					}
				} catch (e) { }
			}
		},
		closeCopyGuide() {
			this.showCopyGuidePopup = false;
		},
		handleDontShowAgain() {
			this.dontShowCopyGuide = true;
			try {
				uni.setStorageSync('dontShowCopyGuide', true);
			} catch (e) { }
			this.showCopyGuidePopup = false;
		},
		generatePoster() {
			this.isSwitchingToPoster = true;
			this.showSharePopup = false;
			setTimeout(() => {
				this.openPosterPopup();
				this.isSwitchingToPoster = false;
			}, 260);
		},
		openPosterPopup() {
			const raw = uni.getStorageSync('userInfo');
			if (typeof raw === 'string') {
				try {
					this.posterOwner = JSON.parse(raw) || {};
				} catch (e) {
					this.posterOwner = {};
				}
			} else {
				this.posterOwner = raw || {};
			}
			this.showPosterPopup = true;
			this.generatePosterQrCode();
		},
		closePosterPopup() {
			this.showPosterPopup = false;
			this.currentShareItem = null;
		},
		async generatePosterQrCode() {
			if (this.generatedPosterQrCode) return;
			try {
				const res = await this.$get('/user/qrcode/follow', {}, {
					showLoading: false
				});
				if (res && res.success) {
					const qrCodeData = res.data;
					const qrCodeUrl = qrCodeData && qrCodeData.qrCodeUrl;
					if (qrCodeUrl) {
						this.generatedPosterQrCode = normalizeImageUrl(qrCodeUrl, this.uploadsrc);
					}
				}
			} catch (e) { }
		},
		getRpxToPx(rpx) {
			const sys = uni.getSystemInfoSync();
			return Math.round((Number(rpx) * sys.screenWidth) / 750);
		},
		async drawPosterToCanvas() {
			const item = this.currentShareItem;
			if (!item) throw new Error('no item');
			const qrUrl = this.posterQrCodeUrl;
			const imgUrls = this.posterPreviewSlots.map(s => s.src).filter(Boolean);
			const topBgUrl = this.posterTopBg;
			const avatarUrl = this.posterOwnerAvatar;
			const ownerName = this.posterOwnerName;
			const newCount = this.posterNewCount;
			const hotCount = this.posterHotCount;

			const canvasWidth = this.getRpxToPx(580);
			const topBgHeight = this.getRpxToPx(320);
			const cardRadius = this.getRpxToPx(24);
			const cardTopOverlap = this.getRpxToPx(84);
			const cardTop = topBgHeight - cardTopOverlap;
			const overlayPadding = this.getRpxToPx(24);
			const userRowMarginLeft = this.getRpxToPx(20);
			const userRowMarginBottom = this.getRpxToPx(84);
			const userRowGap = this.getRpxToPx(16);
			const avatarSize = this.getRpxToPx(76);
			const cardMarginX = this.getRpxToPx(40);
			const cardLeft = cardMarginX;
			const cardWidth = canvasWidth - cardMarginX * 2;
			const cardPadding = this.getRpxToPx(20);
			const statsPaddingLeft = this.getRpxToPx(6);
			const statsPaddingTop = this.getRpxToPx(8);
			const statsPaddingBottom = this.getRpxToPx(18);
			const gridGap = this.getRpxToPx(30);
			const contentWidth = cardWidth - cardPadding * 2;
			const cellSize = Math.floor((contentWidth - gridGap) / 2);

			const statsLineHeight = this.getRpxToPx(34);
			const statsNumFontSize = this.getRpxToPx(34);
			const statsLabelFontSize = this.getRpxToPx(22);
			const statsY = cardTop + cardPadding + statsPaddingTop;
			const gridTop = statsY + statsLineHeight + statsPaddingBottom;
			const imgCount = Math.min(4, imgUrls.length);
			const gridRows = Math.ceil(imgCount / 2);
			const gridHeight = gridRows > 0 ? (gridRows * cellSize + (gridRows - 1) * gridGap) : 0;
			const gridBottom = gridTop + gridHeight;
			const cardPaddingBottom = this.getRpxToPx(30);
			const cardBottom = gridBottom + cardPaddingBottom;
			const footerTop = cardBottom + this.getRpxToPx(50);
			const footerContentTop = footerTop + this.getRpxToPx(14);
			const qrSize = this.getRpxToPx(150);
			const qrY = footerContentTop;
			const canvasHeight = Math.ceil(qrY + qrSize + this.getRpxToPx(40));

			this.posterCanvasWidthPx = canvasWidth;
			this.posterCanvasHeightPx = canvasHeight;
			await new Promise((resolve) => this.$nextTick(resolve));
			await new Promise((resolve) => setTimeout(resolve, 30));

			const ctx = uni.createCanvasContext('productPosterCanvas', this);

			ctx.save();
			ctx.beginPath();
			const totalRadius = this.getRpxToPx(24);
			ctx.moveTo(totalRadius, 0);
			ctx.lineTo(canvasWidth - totalRadius, 0);
			ctx.arcTo(canvasWidth, 0, canvasWidth, totalRadius, totalRadius);
			ctx.lineTo(canvasWidth, canvasHeight - totalRadius);
			ctx.arcTo(canvasWidth, canvasHeight, canvasWidth - totalRadius, canvasHeight, totalRadius);
			ctx.lineTo(totalRadius, canvasHeight);
			ctx.arcTo(0, canvasHeight, 0, canvasHeight - totalRadius, totalRadius);
			ctx.lineTo(0, totalRadius);
			ctx.arcTo(0, 0, totalRadius, 0, totalRadius);
			ctx.closePath();
			ctx.clip();

			ctx.setFillStyle('#ffffff');
			ctx.fillRect(0, 0, canvasWidth, canvasHeight);

			if (topBgUrl) {
				try {
					const topBgInfo = await this.getImageInfo(topBgUrl);
					const sWidth = topBgInfo.width;
					const sHeight = topBgInfo.height;
					const dWidth = canvasWidth;
					const dHeight = topBgHeight;
					const scale = Math.max(dWidth / sWidth, dHeight / sHeight);
					const drawW = sWidth * scale;
					const drawH = sHeight * scale;
					const dx = (dWidth - drawW) / 2;
					const dy = (dHeight - drawH) / 2;
					ctx.drawImage(topBgInfo.path, dx, dy, drawW, drawH);
				} catch (e) { }
			}

			const gradient = ctx.createLinearGradient(0, 0, 0, topBgHeight);
			gradient.addColorStop(0, 'rgba(0, 0, 0, 0.05)');
			gradient.addColorStop(1, 'rgba(0, 0, 0, 0.45)');
			ctx.setFillStyle(gradient);
			ctx.fillRect(0, 0, canvasWidth, topBgHeight);

			const shadowOffsetY = this.getRpxToPx(14);
			const shadowBlur = this.getRpxToPx(28);
			if (typeof ctx.setShadow === 'function') {
				ctx.setShadow(0, shadowOffsetY, shadowBlur, 'rgba(0,0,0,0.12)');
			}
			ctx.setFillStyle('#ffffff');
			ctx.beginPath();
			ctx.moveTo(cardLeft, cardTop + cardRadius);
			ctx.arcTo(cardLeft, cardTop, cardLeft + cardRadius, cardTop, cardRadius);
			ctx.arcTo(cardLeft + cardWidth, cardTop, cardLeft + cardWidth, cardTop + cardRadius, cardRadius);
			ctx.lineTo(cardLeft + cardWidth, cardBottom);
			ctx.lineTo(cardLeft, cardBottom);
			ctx.closePath();
			ctx.fill();
			if (typeof ctx.setShadow === 'function') {
				ctx.setShadow(0, 0, 0, 'rgba(0,0,0,0)');
			}

			if (avatarUrl) {
				try {
					const avatarInfo = await this.getImageInfo(avatarUrl);
					const avatarX = overlayPadding + userRowMarginLeft;
					const avatarY = topBgHeight - overlayPadding - userRowMarginBottom - avatarSize;
					ctx.save();
					ctx.beginPath();
					ctx.arc(avatarX + avatarSize / 2, avatarY + avatarSize / 2, avatarSize / 2 + this.getRpxToPx(4), 0, Math.PI * 2);
					ctx.setFillStyle('rgba(255,255,255,0.8)');
					ctx.fill();

					ctx.beginPath();
					ctx.arc(avatarX + avatarSize / 2, avatarY + avatarSize / 2, avatarSize / 2, 0, Math.PI * 2);
					ctx.clip();
					ctx.drawImage(avatarInfo.path, avatarX, avatarY, avatarSize, avatarSize);
					ctx.restore();
				} catch (e) { }
			}

			ctx.setFillStyle('#ffffff');
			ctx.setFontSize(this.getRpxToPx(30));
			const ownerNameWidth = ctx.measureText(ownerName || '店主').width;
			const ownerNameX = overlayPadding + userRowMarginLeft + avatarSize + userRowGap;
			const ownerNameY = topBgHeight - overlayPadding - userRowMarginBottom - avatarSize + this.getRpxToPx(30);
			ctx.fillText(ownerName || '店主', ownerNameX, ownerNameY);

			const checkIconX = ownerNameX + ownerNameWidth + this.getRpxToPx(10);
			const checkIconY = ownerNameY - this.getRpxToPx(10);
			const checkIconR = this.getRpxToPx(15);

			ctx.beginPath();
			ctx.arc(checkIconX + checkIconR, checkIconY, checkIconR, 0, Math.PI * 2);
			ctx.setFillStyle('#2EB451');
			ctx.fill();

			ctx.beginPath();
			ctx.setLineWidth(this.getRpxToPx(3));
			ctx.setStrokeStyle('#ffffff');
			ctx.moveTo(checkIconX + checkIconR * 0.5, checkIconY);
			ctx.lineTo(checkIconX + checkIconR * 0.9, checkIconY + checkIconR * 0.5);
			ctx.lineTo(checkIconX + checkIconR * 1.5, checkIconY - checkIconR * 0.5);
			ctx.stroke();

			ctx.setFillStyle('rgba(231,138,15,0.85)');
			ctx.setFontSize(this.getRpxToPx(22));
			ctx.fillText('向你分享好物', ownerNameX, ownerNameY + this.getRpxToPx(28));

			ctx.setTextBaseline('top');
			ctx.setFillStyle('#111111');
			ctx.setFontSize(statsNumFontSize);
			// - 与 shareCover.js 的 CARD_FONT_FAMILY 一致（DIN/Roboto Condensed 跨端生效）
			ctx.font = `bold ${statsNumFontSize}px "DIN Alternate", "sans-serif-condensed", sans-serif`;
			const newCountWidth = ctx.measureText(String(newCount || 0)).width;
			ctx.fillText(String(newCount || 0), cardLeft + cardPadding + statsPaddingLeft, statsY);

			ctx.setFillStyle('#777777');
			ctx.setFontSize(statsLabelFontSize);
			ctx.font = `${statsLabelFontSize}px "DIN Alternate", "sans-serif-condensed", sans-serif`;
			ctx.fillText('总数', cardLeft + cardPadding + statsPaddingLeft + newCountWidth + this.getRpxToPx(10), statsY + Math.floor((statsLineHeight - statsLabelFontSize) / 2));

			const dividerX = cardLeft + cardPadding + statsPaddingLeft + newCountWidth + this.getRpxToPx(80);
			ctx.setFillStyle('#e8e8e8');
			const dividerW = this.getRpxToPx(2);
			const dividerH = this.getRpxToPx(26);
			ctx.fillRect(dividerX, statsY + Math.floor((statsLineHeight - dividerH) / 2), dividerW, dividerH);

			const hotX = dividerX + this.getRpxToPx(30);
			ctx.setFillStyle('#111111');
			ctx.setFontSize(statsNumFontSize);
			ctx.font = `bold ${statsNumFontSize}px "DIN Alternate", "sans-serif-condensed", sans-serif`;
			const hotCountWidth = ctx.measureText(String(hotCount || 0)).width;
			ctx.fillText(String(hotCount || 0), hotX, statsY);

			ctx.setFillStyle('#777777');
			ctx.setFontSize(statsLabelFontSize);
			ctx.font = `${statsLabelFontSize}px "DIN Alternate", "sans-serif-condensed", sans-serif`;
			ctx.fillText('人气', hotX + hotCountWidth + this.getRpxToPx(10), statsY + Math.floor((statsLineHeight - statsLabelFontSize) / 2));

			const gridX0 = cardLeft + cardPadding;
			for (let i = 0; i < imgCount; i++) {
				const row = Math.floor(i / 2);
				const col = i % 2;
				const x = gridX0 + col * (cellSize + gridGap);
				const y = gridTop + row * (cellSize + gridGap);
				const src = imgUrls[i];
				if (!src) continue;
				try {
					const info = await this.getImageInfo(src);
					const sW = info.width;
					const sH = info.height;
					const scale = Math.max(cellSize / sW, cellSize / sH);
					const dW = sW * scale;
					const dH = sH * scale;
					const dx = x + (cellSize - dW) / 2;
					const dy = y + (cellSize - dH) / 2;
					ctx.save();
					ctx.beginPath();
					const r = this.getRpxToPx(18);
					ctx.moveTo(x + r, y);
					ctx.lineTo(x + cellSize - r, y);
					ctx.arcTo(x + cellSize, y, x + cellSize, y + r, r);
					ctx.lineTo(x + cellSize, y + cellSize - r);
					ctx.arcTo(x + cellSize, y + cellSize, x + cellSize - r, y + cellSize, r);
					ctx.lineTo(x + r, y + cellSize);
					ctx.arcTo(x, y + cellSize, x, y + cellSize - r, r);
					ctx.lineTo(x, y + r);
					ctx.arcTo(x, y, x + r, y, r);
					ctx.closePath();
					ctx.clip();
					ctx.drawImage(info.path, dx, dy, dW, dH);
					ctx.restore();
				} catch (e) { }
			}

			const footerLeft = this.getRpxToPx(60);
			const footerTextX = footerLeft + this.getRpxToPx(10);
			ctx.setFillStyle('#ffffff');
			ctx.setFontSize(this.getRpxToPx(30));
			ctx.fillText('“', footerTextX, footerContentTop + this.getRpxToPx(14));
			ctx.setFillStyle('#ffffff');
			ctx.setFontSize(this.getRpxToPx(26));
			ctx.fillText('来自好友的分享！', footerTextX + this.getRpxToPx(26), footerContentTop + this.getRpxToPx(14));
			ctx.setFillStyle('rgba(255,255,255,0.85)');
			ctx.setFontSize(this.getRpxToPx(22));
			ctx.fillText('长按识别小程序，查看宝贝', footerTextX + this.getRpxToPx(26), footerContentTop + this.getRpxToPx(50));

			const qrX = canvasWidth - this.getRpxToPx(60) - qrSize;
			if (qrUrl) {
				try {
					const qrInfo = await this.getImageInfo(qrUrl);
					ctx.save();
					ctx.beginPath();
					const r = this.getRpxToPx(18);
					ctx.moveTo(qrX + r, qrY);
					ctx.lineTo(qrX + qrSize - r, qrY);
					ctx.arcTo(qrX + qrSize, qrY, qrX + qrSize, qrY + r, r);
					ctx.lineTo(qrX + qrSize, qrY + qrSize - r);
					ctx.arcTo(qrX + qrSize, qrY + qrSize, qrX + qrSize - r, qrY + qrSize, r);
					ctx.lineTo(qrX + r, qrY + qrSize);
					ctx.arcTo(qrX, qrY + qrSize, qrX, qrY + qrSize - r, r);
					ctx.lineTo(qrX, qrY + r);
					ctx.arcTo(qrX, qrY, qrX + r, qrY, r);
					ctx.closePath();
					ctx.clip();
					ctx.drawImage(qrInfo.path, qrX, qrY, qrSize, qrSize);
					ctx.restore();

					const iconR = this.getRpxToPx(15);
					const badgeOffset = this.getRpxToPx(10);
					const iconX = qrX + qrSize - badgeOffset - iconR * 2;
					const iconY = qrY + qrSize - badgeOffset - iconR * 2;
					ctx.beginPath();
					ctx.arc(iconX + iconR, iconY + iconR, iconR, 0, Math.PI * 2);
					ctx.setFillStyle('#2EB451');
					ctx.fill();

					ctx.setFillStyle('#ffffff');
					ctx.setFontSize(this.getRpxToPx(18));
					ctx.setTextAlign('center');
					ctx.setTextBaseline('middle');
					ctx.fillText('W', iconX + iconR, iconY + iconR + this.getRpxToPx(1));
					ctx.setTextAlign('left');
					ctx.setTextBaseline('alphabetic');

				} catch (e) { }
			}

			ctx.draw(false, () => {
				setTimeout(() => {
					uni.canvasToTempFilePath({
						canvasId: 'productPosterCanvas',
						width: canvasWidth,
						height: canvasHeight,
						destWidth: canvasWidth,
						destHeight: canvasHeight,
						fileType: 'jpg',
						quality: 0.9,
						success: (res) => {
							if (!res.tempFilePath) {
								uni.hideLoading();
								uni.showToast({ title: '生成失败', icon: 'none' });
								return;
							}
							uni.hideLoading();
							uni.previewImage({
								urls: [res.tempFilePath],
								current: res.tempFilePath
							});
						},
						fail: () => {
							uni.hideLoading();
							uni.showToast({ title: '生成失败', icon: 'none' });
						}
					}, this);
				}, 500);
			});
		},
		async handleSavePoster() {
			uni.showLoading({
				title: '海报生成中...',
				mask: true
			});
			try {
				await this.drawPosterToCanvas();
			} catch (e) {
				uni.hideLoading();
				uni.showToast({
					title: '生成失败',
					icon: 'none'
				});
			}
		},
		isVideoUrl(img) {
			return getMediaType(img, this.uploadsrc) === 'video';
		},
		isImage(url) {
			let s = url;
			if (url && typeof url === 'object') {
				s = url.url || url.src || url.path || '';
			}
			s = typeof s === 'string' ? s : String(s || '');
			const imgExt = ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'svg', 'tiff', 'psd'];
			const noQuery = s.split('?')[0];
			const ext = noQuery.split('.').pop().toLowerCase();
			return imgExt.includes(ext);
		},
	}
};
</script>

<style lang="scss" scoped>

.my-page {
	.my-footer-toolbar {
		.buttons {
			display: flex;
			gap: 20rpx;

			.button {
				flex: 1;
			}
		}
	}

	.button.primary {
		display: flex;
		align-items: center;
		justify-content: center;
		height: 88rpx;
		border-radius: 44rpx;
		background-color: #2979ff;
		color: #fff;
		font-size: 28rpx;
	}

	.button.primary.disabled {
		opacity: 0.6;
		pointer-events: none;
	}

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

	.card-content {
		background-color: #fff;
		padding: 20rpx 20rpx;
		border-radius: 40rpx;
	}

	.image-upload-wrapper {
		display: flex;
		justify-content: left;
		margin: 32rpx 0 16rpx 0;
	}

	.desc {
		width: 100%;
		min-height: 80rpx;
		background: #fff;
		border-radius: 12rpx;
		padding: 16rpx;
		margin-bottom: 16rpx;
		font-size: 28rpx;
		box-sizing: border-box;
	}

	.form-list {
		background: #fff;
		border-radius: 12rpx;
		padding: 16rpx;
		margin-bottom: 24rpx;

		.form-item {
			display: flex;
			align-items: center;
			padding: 16rpx 0;
			border-bottom: 1px solid #f0f0f0;
			font-size: 28rpx;
			gap: 20rpx;
		}

		.form-item:last-child {
			border-bottom: none;
		}
	}

	.new-form-item {
		border-bottom: 1px solid #f0f0f0;
		padding: 8px 0;

		>.body {
			display: flex;
			align-items: center;
			font-size: 14px;
			gap: 10px;

			.content {
				flex: 1;
				overflow: hidden;
			}

			.arrow-right {
				color: #888;
			}
		}

		.multi-input-wrapper {
			flex: 1;
			position: relative;
		}

		.multi-input-overlay {
			position: absolute;
			top: 0;
			left: 0;
			right: 0;
			bottom: 0;
			z-index: 2;
		}

		>.footer {
			margin-top: 10rpx;
			color: #999;
			font-size: 24rpx;
		}
	}

	.share-popup-content {
		padding: 40rpx 0 0;
		background-color: #fff;
		position: relative;
	}

	.share-float-preview {
		position: fixed;
		left: 50%;
		transform: translateX(-50%);
		bottom: 600rpx;
		width: 520rpx;
		background-color: #fff;
		border-radius: 20rpx;
		padding: 24rpx;
		box-shadow: 0 12rpx 28rpx rgba(0, 0, 0, 0.12);
		z-index: 11000;
		pointer-events: none;
	}

	.share-preview-header {
		display: flex;
		align-items: center;
		gap: 12rpx;
		margin-bottom: 16rpx;
	}

	.share-preview-app-icon {
		width: 32rpx;
		height: 32rpx;
	}

	.share-preview-app-name {
		font-size: 24rpx;
		color: #333;
		font-weight: 600;
	}

	.share-preview-title {
		font-size: 26rpx;
		color: #111;
		line-height: 1.4;
		margin-bottom: 16rpx;
	}

	.share-preview-image {
		width: 100%;
		height: 300rpx;
		border-radius: 16rpx;
		background-color: #f6f6f6;
		margin-bottom: 12rpx;
	}

	.share-preview-price {
		font-size: 30rpx;
		color: #e64340;
		font-weight: bold;
		margin-top: 16rpx;
	}

	.share-popup-title {
		text-align: center;
		font-size: 32rpx;
		font-weight: bold;
		margin-bottom: 40rpx;
	}

	.share-popup-options {
		display: flex;
		justify-content: space-around;
		padding: 0 24rpx 30rpx;
		flex-wrap: nowrap;
	}

	.share-popup-option {
		display: flex;
		flex-direction: column;
		align-items: center;
		gap: 16rpx;
		padding: 0;
		margin: 0;
		background: transparent;
		border: none;
		line-height: inherit;

		&::after {
			border: none;
		}
	}

	.share-popup-icon {
		width: 64rpx;
		height: 64rpx;
	}

	.share-popup-text {
		font-size: 24rpx;
		color: #333;
	}

	.share-popup-cancel {
		margin: 18rpx 24rpx 0;
		background-color: #fff;
		border-radius: 16rpx;
		border: 1rpx solid #f0f0f0;
		text-align: center;
		padding: 24rpx 0;
		font-size: 30rpx;
		color: #333;
	}

	.safe-area-bottom {
		padding-bottom: constant(safe-area-inset-bottom);
		padding-bottom: env(safe-area-inset-bottom);
	}

	::v-deep .u-mode-center-box {
		background-color: transparent !important;
		min-width: 0 !important;
		min-height: 0 !important;
	}

	::v-deep .u-mode-center-box .u-drawer__scroll-view {
		overflow: visible !important;
	}

	.poster-hidden-canvas {
		position: fixed;
		left: 0;
		top: 0;
		z-index: -9999;
		opacity: 1;
		display: block;
	}

	.share-hidden-canvas {
		position: fixed;
		left: -99999px;
		top: -99999px;
		width: 500px;
		height: 400px;
	}

	.poster-modal-container {
		background-color: #fefefe;
		padding: 0;
		padding-bottom: calc(24rpx + constant(safe-area-inset-bottom));
		padding-bottom: calc(24rpx + env(safe-area-inset-bottom));
		width: 580rpx;
		max-width: 580rpx;
		position: relative;
	}

	.poster-root {
		background-color: #fefefe;
		border-radius: 24rpx;
		overflow: hidden;
		box-shadow: none;
		position: relative;
	}

	.poster-top-bg {
		width: 100%;
		height: 320rpx;
		background-color: #e9e9e9;
	}

	.poster-top-overlay {
		position: absolute;
		left: 0;
		right: 0;
		top: 0;
		height: 320rpx;
		padding: 24rpx;
		display: flex;
		align-items: flex-end;
		background: linear-gradient(to bottom, rgba(0, 0, 0, 0.05), rgba(0, 0, 0, 0.45));
	}

	.poster-user-row {
		display: flex;
		align-items: center;
		gap: 16rpx;
		margin-block: 84rpx;
		margin-left: 20rpx;
	}

	.poster-user-avatar {
		width: 76rpx;
		height: 76rpx;
		border-radius: 50%;
		border: 4rpx solid rgba(255, 255, 255, 0.8);
		background-color: #fff;
	}

	.poster-user-meta {
		display: flex;
		flex-direction: column;
		gap: 6rpx;
	}

	.poster-user-name-line {
		display: flex;
		align-items: center;
		gap: 10rpx;
	}

	.poster-user-name {
		color: #fff;
		font-size: 30rpx;
		font-weight: 600;
	}

	.poster-user-tag {
		color: rgba(231, 138, 15, 0.85);
		font-size: 22rpx;
	}

	.poster-card {
		background-color: #fefefe;
		padding: 20rpx 20rpx 30rpx;
		margin-top: -84rpx;
		border-radius: 24rpx 24rpx 0 0;
		position: relative;
		z-index: 1;
		margin-left: 40rpx;
		margin-right: 40rpx;
		font-family: "DIN Alternate", "sans-serif-condensed", sans-serif;
		box-shadow: 0 4px 8px 0 rgba(0, 0, 0, 0.2), 0 6px 20px 0 rgba(0, 0, 0, 0.19);
	}

	.poster-grid {
		display: grid;
		grid-template-columns: repeat(2, 1fr);
		gap: 30rpx;
	}

	.poster-grid-item {
		width: 100%;
	}

	.poster-grid-img-wrap {
		width: 100%;
		aspect-ratio: 1 / 1;
		overflow: hidden;
		border-radius: 18rpx;
		background-color: transparent;
	}

	.poster-grid-image {
		width: 100%;
		height: 100%;
	}

	.poster-stats-row {
		display: flex;
		align-items: center;
		gap: 20rpx;
		padding: 8rpx 6rpx 18rpx;
	}

	.poster-stat {
		display: flex;
		align-items: center;
		gap: 8rpx;
	}

	.poster-stat-num {
		font-size: 34rpx;
		line-height: 34rpx;
		font-weight: 700;
		color: #111;
	}

	.poster-stat-label {
		font-size: 22rpx;
		line-height: 34rpx;
		color: #777;
	}

	.poster-stat-divider {
		width: 2rpx;
		height: 26rpx;
		background-color: #e8e8e8;
	}

	.poster-footer {
		display: flex;
		justify-content: space-between;
		align-items: flex-end;
		margin-top: 50rpx;
		padding-top: 14rpx;
	}

	.poster-footer-left {
		display: flex;
		align-items: flex-start;
		gap: 14rpx;
		flex: 1;
		min-width: 0;
	}

	.poster-quote {
		font-size: 56rpx;
		color: #d8d8d8;
		line-height: 1;
	}

	.poster-footer-text {
		display: flex;
		flex-direction: column;
		gap: 6rpx;
		margin-left: 0rpx;
	}

	.poster-footer-title {
		font-size: 24rpx;
		color: #444;
	}

	.poster-footer-sub {
		font-size: 22rpx;
		color: #888;
	}

	.poster-footer-right {
		display: flex;
		align-items: flex-end;
	}

	.poster-qrcode-wrap {
		width: 150rpx;
		height: 150rpx;
		border-radius: 22rpx;
		overflow: hidden;
		background-color: #fefefe;
		border: 1rpx solid #f0f0f0;
		position: relative;
		margin-right: 45rpx;
	}

	.poster-qrcode {
		width: 100%;
		height: 100%;
	}

	.poster-qrcode-badge {
		position: absolute;
		right: 10rpx;
		bottom: 10rpx;
		width: 30rpx;
		height: 30rpx;
		border-radius: 50%;
		background-color: #2EB451;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.poster-save-btn-fixed {
		position: fixed;
		bottom: calc(40rpx + constant(safe-area-inset-bottom));
		bottom: calc(40rpx + env(safe-area-inset-bottom));
		left: 50%;
		transform: translateX(-50%);
		width: 580rpx;
		height: 88rpx;
		line-height: 88rpx;
		background-color: #3576f5;
		color: #fff;
		text-align: center;
		border-radius: 44rpx;
		font-size: 30rpx;
		font-weight: 600;
		z-index: 10080;
	}

	.guide-popup-content {
		padding: 40rpx 50rpx 50rpx;
		background-color: #fff;
		border-radius: 24rpx;
		width: 600rpx;
		display: flex;
		flex-direction: column;
		align-items: center;
	}

	.guide-title {
		font-size: 34rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 40rpx;
	}

	.guide-steps {
		width: 100%;
		margin-bottom: 40rpx;
	}

	.step-item {
		display: flex;
		align-items: center;
		gap: 20rpx;
		margin-bottom: 20rpx;

		text {
			font-size: 30rpx;
			color: #333;
		}
	}

	.guide-preview-area {
		width: 100%;
		margin-bottom: 50rpx;
	}

	.guide-placeholder-box {
		width: 100%;
		height: 360rpx;
		background-color: #f5f5f5;
		border-radius: 12rpx;
		padding: 20rpx;
		position: relative;
		overflow: hidden;
	}

	.guide-row {
		display: flex;
		gap: 20rpx;
	}

	.guide-avatar {
		width: 80rpx;
		height: 80rpx;
		background-color: #e0e0e0;
		border-radius: 8rpx;
	}

	.guide-right {
		flex: 1;
	}

	.guide-name {
		width: 120rpx;
		height: 30rpx;
		background-color: #e0e0e0;
		margin-bottom: 20rpx;
		border-radius: 4rpx;
	}

	.guide-paste-tip {
		background-color: #333;
		color: #fff;
		font-size: 24rpx;
		padding: 10rpx 20rpx;
		border-radius: 8rpx;
		display: inline-flex;
		align-items: center;
		gap: 10rpx;
		margin-bottom: 20rpx;
		position: relative;

		&::after {
			content: '';
			position: absolute;
			left: 20rpx;
			bottom: -8rpx;
			width: 0;
			height: 0;
			border-left: 10rpx solid transparent;
			border-right: 10rpx solid transparent;
			border-top: 10rpx solid #333;
		}
	}

	.guide-text-line {
		width: 100%;
		height: 24rpx;
		background-color: #e0e0e0;
		margin-bottom: 12rpx;
		border-radius: 4rpx;

		&.short {
			width: 60%;
		}
	}

	.guide-imgs {
		display: flex;
		gap: 10rpx;
		margin-top: 20rpx;
	}

	.guide-img {
		width: 100rpx;
		height: 100rpx;
		background-color: #e0e0e0;
	}

	.guide-hand {
		position: absolute;
		right: 100rpx;
		bottom: 80rpx;
		font-size: 60rpx;
		animation: finger-tap 1.5s infinite;
	}

	@keyframes finger-tap {
		0% {
			transform: translateY(0);
		}

		50% {
			transform: translateY(-10rpx);
		}

		100% {
			transform: translateY(0);
		}
	}

	.guide-actions {
		width: 100%;
		display: flex;
		justify-content: space-between;
		gap: 30rpx;
	}

	.guide-btn {
		flex: 1;
		height: 80rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		border-radius: 40rpx;
		font-size: 28rpx;

		&.secondary {
			background-color: #f5f5f5;
			color: #999;
		}

		&.primary {
			background-color: #3576f5;
			color: #fff;
		}
	}
}

@import "@/style/product-management.scss";
</style>
