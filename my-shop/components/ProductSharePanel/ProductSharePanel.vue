<template>
	<view>
		<u-popup v-model="visible" mode="bottom" border-radius="24" :mask-close-able="true" @close="onClose">
			<!-- App / H5 端：完整功能分享面板 -->
			<view class="product-share-panel">
				<!-- 顶部标题栏 -->
				<view class="psp-header">
					<view class="psp-title-wrap">
						<text class="psp-title">分享 ({{ selectedCount }}/{{ mediaList.length }})</text>
						<!-- 旧版切换入口，后续按需开启 -->
						<!-- <view v-if="showOldVersionLink" class="psp-old-version" @click="handleOldVersionClick">
							<text class="psp-switch-icon">⇄</text>
							<text>旧版</text>
						</view> -->
					</view>
					<view class="psp-header-actions">
						<!-- 看款模式，后续按需开启 -->
						<!-- <view class="psp-action-item" @click="handleViewModeClick">
							<view class="psp-menu-icon">
								<view class="psp-menu-line"></view>
								<view class="psp-menu-line short"></view>
								<view class="psp-menu-line"></view>
							</view>
							<text>看款模式</text>
						</view> -->
						<!-- 分享设置，后续按需开启 -->
						<!-- <view class="psp-action-item" @click="handleSettingClick">
							<u-icon name="setting-fill" size="30" color="#333"></u-icon>
							<text>分享设置</text>
						</view> -->
					</view>
				</view>

				<!-- 商品图片选择区 -->
				<scroll-view v-if="mediaList.length > 0" class="psp-image-scroll" scroll-x :show-scrollbar="false">
					<view class="psp-image-list">
						<view v-for="(item, index) in mediaList" :key="index" class="psp-image-item"
							:class="{ selected: selectedIndexes.includes(index) }" @click="toggleSelect(index)">
							<image class="psp-image" :src="item.thumbUrl || item.url" mode="aspectFill"></image>
							<view v-if="item.isVideo" class="play-btn"></view>
							<view class="psp-check-circle" :class="{ active: selectedIndexes.includes(index) }">
								<u-icon v-if="selectedIndexes.includes(index)" name="checkbox-mark" size="18" color="#fff"></u-icon>
							</view>
						</view>
					</view>
				</scroll-view>

				<!-- 选项行 -->
				<view class="psp-option-row">
					<view class="psp-option-item" @click="toggleOption('miniCode')">
						<view class="psp-option-check" :class="{ active: options.miniCode }">
							<u-icon v-if="options.miniCode" name="checkbox-mark" size="18" color="#fff"></u-icon>
						</view>
						<text class="psp-option-text">小程序码</text>
						<u-icon class="psp-option-link-icon" name="link" size="22" color="#3576f5"></u-icon>
					</view>
					<view class="psp-option-item" @click="toggleOption('withLink')">
						<view class="psp-option-check" :class="{ active: options.withLink }">
							<u-icon v-if="options.withLink" name="checkbox-mark" size="18" color="#fff"></u-icon>
						</view>
						<text class="psp-option-text">文案带链接</text>
					</view>
					<!-- 给客户打标，后续按需开启 -->
					<!-- <view class="psp-option-item psp-option-more" @click="handleTagCustomer">
						<text class="psp-option-text">给客户打标</text>
						<u-icon name="arrow-right" size="24" color="#c0c0c0"></u-icon>
					</view> -->
				</view>

				<!-- 渠道网格（第一行） -->
				<view class="psp-channel-grid">
					<view v-for="(channel, idx) in channelPages[0].channels" :key="idx" class="psp-channel-item"
						@click="handleChannelClick(channel)">
						<view class="psp-channel-icon-wrap">
							<view class="icon-circle" :class="channel.bgClass">
								<u-icon :name="channel.iconName || 'weixin-fill'" :color="channel.iconColor || '#fff'" :size="channel.iconSize || 44"></u-icon>
							</view>
							<text v-if="channel.tag" class="psp-channel-tag">{{ channel.tag }}</text>
						</view>
						<view class="psp-channel-label-wrap">
							<text class="action-text">{{ channel.label }}</text>
							<u-icon v-if="channel.hasArrow" name="arrow-down" size="16" color="#999"></u-icon>
						</view>
						<!-- 小程序端"分享给好友"：透明 button open-type="share" 铺满整个渠道项，触发微信原生分享 -->
						<!-- #ifdef MP-WEIXIN -->
						<button v-if="channel.key === 'friend'" class="psp-channel-share-btn" open-type="share"
							@click.stop="handleChannelClick(channel)"></button>
						<!-- #endif -->
					</view>
				</view>

				<!-- 第二行渠道（横向滚动） -->
				<scroll-view class="psp-second-row" scroll-x :show-scrollbar="false">
					<view class="psp-second-row-list">
						<view v-for="(channel, idx) in secondRowChannels" :key="idx" class="psp-second-row-item"
							@click="handleChannelClick(channel)">
							<view class="psp-second-icon-wrap">
								<view class="icon-circle" :class="channel.bgClass">
									<u-icon :name="channel.iconName || 'weixin-fill'" :color="channel.iconColor || '#fff'" :size="channel.iconSize || 40"></u-icon>
								</view>
								<text v-if="channel.tag" class="psp-second-tag">{{ channel.tag }}</text>
							</view>
							<text class="action-text">{{ channel.label }}</text>
						</view>
					</view>
				</scroll-view>

				<!-- 取消按钮 -->
				<view class="psp-cancel-wrap">
					<!-- <view class="psp-cancel-line"></view> -->
					<view class="psp-cancel-btn" @click="close">
						<text>取消</text>
					</view>
				</view>
			</view>
		</u-popup>

		<!-- 海报生成画布 -->
		<PosterCanvas ref="posterCanvas" />

		<!-- App 小程序卡片分享封面居中裁剪画布 -->
		<ShareCoverCrop ref="shareCoverCrop" />

		<!-- H5 端降级分享引导弹窗（仅 H5 使用） -->
		<!-- #ifdef H5 -->
		<ShareGuidePopup
			ref="shareGuidePopup"
			v-model="showGuidePopup"
			:steps="guideSteps"
			:show-post-btn="showGuidePostBtn"
			:posting="guidePosting"
			@post-click="handleGuidePostClick"
		/>
		<!-- #endif -->
	</view>
</template>

<script>
	import { batchDownloadMedia, formatDownloadLoadingTitle } from '@/utils/downloadUtil.js';
	// 访问地址协议口径（展示默认 http / 复制按实际可用协议）
	import { formatShopAddressForCopy } from '@/utils/shopAddress.js';
	import { reportProductShare } from '@/api/share.js';
	import PosterCanvas from '@/components/PosterCanvas/PosterCanvas.vue';
	import ShareGuidePopup from './ShareGuidePopup.vue';
	import ShareCoverCrop from './ShareCoverCrop.vue';
	// 【2026-10-30 新增｜需求「优化发布商品大微信分享速度，做到秒级响应」】
	// preloadPosterAssets：分享面板打开时就并行预取「用户信息 + 小程序码 + 主图 + 头像 + VIP 图标」，
	//                     用户真正点「朋友圈 / 海报分享」时只剩画布绘制与导出（详见 posterCache.js 顶部说明）。
	// resolvePosterImageUrls：与出图同一套「本次用哪张图」的规则，保证预取的就是绘制时要的。
	import { praseImageListToObjList, isVideoUrl as checkIsVideoUrl, generateVideoCoverUrl, getProductShareText, getListThumbUrl, resolvePosterImageUrls, preloadPosterAssets } from '@/components/PosterCanvas/services';
	import { uploadUrl as posterUploadUrl } from '@/utils/BaseUrl.js';
	// 2026-10-26 新增：默认分享封面统一从 shareUtil 取，避免这里再写死一份路径
	// （写死会导致 shareUtil.DEFAULT_SHARE_IMAGE 换图后本组件仍用旧图标，App 微信好友分享回到旧图）。
	// 【2026-10-30 新增】resolveShareImageUrl：prepareShareData 在 imageList 解析不出可用地址时，
	// 用同一套口径把商品 image 字段解析成卡片封面（空值才回落默认图）。
	import { DEFAULT_SHARE_IMAGE, resolveShareImageUrl } from '@/utils/shareUtil.js';

	export default {
		name: 'ProductSharePanel',
		components: { PosterCanvas, ShareGuidePopup, ShareCoverCrop },
		props: {
			value: {
				type: Boolean,
				default: false
			},
			product: {
				type: Object,
				default: () => ({})
			},
			images: {
				type: Array,
				default: () => []
			},
			showOldVersionLink: {
				type: Boolean,
				default: true
			},
			/**
			 * 小分享（「微信好友」= 小程序卡片）前置钩子，由宿主页面提供。
			 *
			 * 背景（需求5）：发布商品页的商品可能还没保存，此时 product.id 为空，
			 * 分享路径会变成 productDetail?id=，接收方看到「商品不存在」。
			 * 宿主页面通过该钩子先保存/发布商品，再继续分享。
			 *
			 * 约定：返回 Promise<boolean>；返回 false 表示被拦截或保存失败，面板取消本次分享。
			 * 默认 null：其它宿主页面（首页/详情页/店铺页等）不传，行为与改动前完全一致。
			 */
			beforeShare: {
				type: Function,
				default: null
			}
		},
		data() {
			return {
				visible: false,
				lastProductKey: '',
				selectedIndexes: [],
				options: {
					miniCode: true,
					withLink: true
				},
				showGuidePopup: false,
				showGuidePostBtn: false,
				guidePosting: false,
				guidePending: {
					saveImages: true,
					imageUrls: [],
					steps: []
				},
				guideSteps: [],
				guideStepText: {
					textCopied: '文字已自动复制',
					imagesSaved: '图片已批量下载'
				},
				channelPages: [
					{
						channels: [
							{ key: 'moments', label: '朋友圈', iconName: 'https://qaw.wwyxc.xyz/api/files/images/public/friendcycle.png', iconColor: '#fff', bgClass: '', hasArrow: false, iconSize: 100 },
							{ key: 'poster', label: '海报分享', iconName: 'https://qaw.wwyxc.xyz/api/files/images/public/friendcycle.png', iconColor: '#333', bgClass: 'poster', iconSize: 100 },
							{ key: 'friend', label: '微信好友', iconName: 'weixin-fill', iconColor: '#fff', bgClass: 'wechat', hasArrow: false },
							// { key: 'puzzleShare', label: '拼图分享', iconName: 'photo', iconColor: '#333', bgClass: 'puzzle' },
							// { key: 'copyLink', label: '链接分享', iconName: 'attach', iconColor: '#333', bgClass: 'link' },
							{ key: 'savePhone', label: '保存至手机', iconName: 'download', iconColor: '#333', bgClass: 'save' },
							{ key: 'mpLink', label: '小程序链接', iconName: 'weixin-fill', iconColor: '#333', bgClass: 'mp' },
							// 按需求屏蔽「网址链接」(web) 渠道
							// { key: 'urlLink', label: '网址链接', iconName: 'attach', iconColor: '#333', bgClass: 'url' }
						]
					}
				],
				secondRowChannels: [
					// { key: 'savePhone', label: '保存至手机', iconName: 'download', iconColor: '#333', bgClass: 'save' },
					// { key: 'mpLink', label: '小程序链接', iconName: 'weixin-fill', iconColor: '#333', bgClass: 'mp' },
					// { key: 'urlLink', label: '网址链接', iconName: 'attach', iconColor: '#333', bgClass: 'url' }
				],
			};
		},
		computed: {
			mediaList() {
				let rawList = [];
				// 优先从 product.imageList 解析完整对象，包含视频封面 fileType 等信息
				const imageList = this.product?.imageList || this.product?.images;
				if (imageList) {
					rawList = praseImageListToObjList(imageList);
				}
				// 兜底：外部传入的 images（字符串数组或对象数组）
				if (rawList.length === 0 && this.images && this.images.length > 0) {
					rawList = this.images.map(item => {
						if (typeof item === 'string') {
							const isVideo = checkIsVideoUrl(item);
							return {
								fileUrl: item,
								fileType: isVideo ? 'video' : 'image',
								coverUrl: isVideo ? generateVideoCoverUrl(item) : ''
							};
						}
						return item;
					});
				}
				return rawList
					.map((item, index) => this.normalizeMediaItem(item, index))
					.filter(item => !!item);
			},
			selectedCount() {
				return this.selectedIndexes.length;
			},
			selectedMediaUrls() {
				return this.selectedIndexes.map(idx => {
					const item = this.mediaList[idx];
					return item ? item.url : '';
				}).filter(Boolean);
			},
			// 用户当前勾选的媒体列表（用于分享选中的商品，而非商品第一张图）
			selectedMediaList() {
				return this.selectedIndexes.map(idx => this.mediaList[idx]).filter(Boolean);
			}
		},
		created() {
			// 【2026-10-30 新增｜大微信分享秒级响应】预取定时器与销毁标记（非响应式，不放进 data）
			this.prefetchTimer = null;
			this.panelDestroyed = false;
			// 【2026-10-31 新增】商品短链缓存（非响应式）：{ key: 商品ID字符串, link: 短链 }。
			// 供「文案带链接」与预取共用，避免同一次打开面板反复请求 /shop/generate-short-link。
			this._shareLinkCache = { key: '', link: '' };
		},
		beforeDestroy() {
			// 面板销毁时清掉待触发的预取定时器；已在途的预取请求结果只会写进缓存，不会触碰组件状态，
			// 因此这里不需要（也无法）取消网络请求，只需避免销毁后还去读 this.product。
			this.panelDestroyed = true;
			if (this.prefetchTimer) {
				clearTimeout(this.prefetchTimer);
				this.prefetchTimer = null;
			}
		},
		watch: {
			value(val) {
				this.visible = val;
				if (val) {
					this.$nextTick(() => this.resetState());
					// 面板打开即开始预取海报资源（等弹窗动画起来后再发请求，避免与首帧渲染抢资源）
					this.schedulePrefetchPosterAssets();
				} else if (this.prefetchTimer) {
					// 面板关闭：撤掉还没触发的预取，避免用户已放弃分享还在后台打接口
					clearTimeout(this.prefetchTimer);
					this.prefetchTimer = null;
				}
			},
			product: {
				handler(val) {
					const key = val && val.id != null ? String(val.id) : '';
					if (this.visible && key && key !== this.lastProductKey) this.resetState(true);
				}
			},
			visible(val) {
				this.$emit('input', val);
			}
		},
		methods: {
			open() {
				this.visible = true;
				this.resetState();
				this.schedulePrefetchPosterAssets();
			},
			close() {
				this.visible = false;
			},
			onClose() {
				this.$emit('close');
			},
			resetState(force) {
				const key = this.product && this.product.id != null ? String(this.product.id) : '';
				if (!force && key && key === this.lastProductKey && this.selectedIndexes.length) {
					return;
				}
				this.lastProductKey = key;
				this.selectedIndexes = (this.mediaList || []).map((_, idx) => idx);
				this.options = { miniCode: true, withLink: true };
			},
			normalizeMediaItem(item, index) {
				if (!item && item !== 0) return null;
				let url = '';
				let thumbUrl = '';
				let isVideo = false;
				let coverUrl = '';

				if (typeof item === 'string') {
					url = item;
					isVideo = checkIsVideoUrl(url);
					coverUrl = isVideo ? generateVideoCoverUrl(url) : '';
					thumbUrl = coverUrl || url;
				} else if (typeof item === 'object' && !Array.isArray(item)) {
					url = item.fileUrl || item.url || item.src || item.path || item.image || item.img || '';
					isVideo = item.fileType === 'video' || checkIsVideoUrl(url);
					coverUrl = isVideo ? (item.coverUrl || item.thumbUrl || item.poster || generateVideoCoverUrl(url) || '') : '';
					thumbUrl = coverUrl || url;
				}

				if (!url) return null;
				if (isVideo && (!thumbUrl || this.isVideoUrl(thumbUrl))) {
					thumbUrl = '/static/default_video_cover.jpg';
				}
				return {
					index,
					url,
					thumbUrl: thumbUrl || url,
					coverUrl,
					isVideo
				};
			},
			isVideoUrl(url) {
				return checkIsVideoUrl(url);
			},
			/**
			 * 切换某张素材的勾选状态。
			 *
			 * 变更（2026-10-22，需求8「不校验图片数量直接分享朋友圈」）：
			 * 原来取消到只剩一张时会拦截并提示「至少选择一张图片哦~」，导致用户无法把勾选清空，
			 * 也就无法验证“不校验图片数量”。现在允许勾选为空：
			 * - 勾选为空时，「海报分享/微信好友/复制链接」等不依赖素材的渠道照常可用
			 *   （海报分享会回落成商品首图或店铺码兜底海报）；
			 * - 依赖素材的渠道（朋友圈/保存/拼图）仍会在 handleChannelClick 里给出对应提示，
			 *   拦截点只保留在真正需要图片的渠道，不在勾选动作上做全局限制。
			 * @param {number} index mediaList 下标
			 */
			toggleSelect(index) {
				const pos = this.selectedIndexes.indexOf(index);
				if (pos > -1) {
					this.selectedIndexes.splice(pos, 1);
				} else {
					this.selectedIndexes.push(index);
				}
				// 【2026-10-30 新增｜大微信分享秒级响应】勾选变化会改变海报主图，
				// 这里按新勾选补一次预取（延迟略长，先让用户把勾选点完，避免连点触发多次下载）。
				this.schedulePrefetchPosterAssets(320);
			},
			/**
			 * 【2026-10-30 新增｜需求「优化发布商品大微信分享速度，做到秒级响应」】
			 * 安排一次海报资源预取（防抖）。
			 *
			 * 为什么不在面板打开时立刻预取：面板刚弹出时正在做首帧渲染 + 弹窗动画，
			 * 此时并发发起两三个网络请求会与渲染抢主线程与网络，观感反而更卡。
			 * 默认延迟 120ms，等动画起来后再发，用户几乎感知不到。
			 *
			 * @param {number} [waitMs=120] 延迟毫秒数；连续调用只保留最后一次
			 * @returns {void}
			 */
			schedulePrefetchPosterAssets(waitMs = 120) {
				if (this.panelDestroyed) return;
				if (this.prefetchTimer) clearTimeout(this.prefetchTimer);
				this.prefetchTimer = setTimeout(() => {
					this.prefetchTimer = null;
					if (this.panelDestroyed) return;
					this.prefetchPosterAssetsNow();
				}, waitMs);
			},
			/**
			 * 【2026-10-30 新增｜大微信分享秒级响应】立即预取本次海报可能用到的全部远端资源。
			 *
			 * 预取的素材口径与真实出图严格对齐（否则缓存命中不了，等于白拉）：
			 * - 图片：用 resolvePosterImageUrls 算出「绘制时真正要下载的 URL」。
			 *   勾选了素材 → 与「朋友圈 / 海报分享」一致取勾选里的第一张可用图；
			 *   一张未勾选 → 海报会回落商品首图（handlePoster 口径），一并预取商品图，
			 *   同时「朋友圈」渠道此时会用默认封面（包内资源，无需预取）。
			 * - 是否带小程序码：跟面板上的「小程序码」勾选一致；不勾选时海报没有码与头像区，
			 *   也就跳过用户信息 / 头像 / VIP 图标 / 小程序码的预取。
			 *
			 * 失败与异常全部静默：预取只是为了提速，真正的失败提示仍由出图流程负责。
			 * @returns {void}
			 */
			prefetchPosterAssetsNow() {
				const product = this.product;
				if (!product) return;

				const showQr = this.options.miniCode !== false;
				let imageUrls = [];
				try {
					// 与出图同一套选择规则：勾选优先
					imageUrls = resolvePosterImageUrls(product, false, this.selectedMediaList);
					if (imageUrls.length === 0) {
						// 未勾选任何素材时，海报会回落商品自身首图
						imageUrls = resolvePosterImageUrls(product, false, null);
					}
				} catch (e) {
					console.warn('[ProductSharePanel] 预取海报图片时解析素材失败，跳过图片预取:', e);
					imageUrls = [];
				}

				preloadPosterAssets({
					httpGet: typeof this.$get === 'function' ? this.$get.bind(this) : null,
					store: this.$store || null,
					uploadUrl: posterUploadUrl,
					userId: uni.getStorageSync('id') || '',
					product,
					imageUrls,
					showQr
				}).catch(() => {
					// preloadPosterAssets 内部已全量兜底，这里再兜一层，保证不会因预取产生未捕获异常
				});

				// 【2026-10-31 新增】勾选了「文案带链接」时，顺带把该商品的短链也预取掉：
				// 用户点「朋友圈 / 海报分享」会先复制文案（copyShareText），短链已就绪就不用再等一次接口。
				// 预取失败完全静默——真正点分享时 copyShareText 会再取一次，取不到就退化成不带链接。
				if (this.options && this.options.withLink) {
					this.resolveShareLink().catch(() => {});
				}
			},
			toggleOption(key) {
				this.$set(this.options, key, !this.options[key]);
			},

			/**
			 * 检查分享引导弹窗是否被用户关闭
			 */
			isShareGuideDisabled() {
				try {
					return !!uni.getStorageSync('share_guide_dont_show_again');
				} catch (e) {
					return false;
				}
			},

			/**
			 * 构建 App / 小程序原生分享所需数据
			 */
			prepareShareData() {
				const product = this.product;
				const title = product.name || product.description ;
				const desc = product.description;
				// 优先取首张选中媒体的封面（视频取封面图，图片取原图），并压缩成缩略图减小分享卡片体积；
				// 商品无图（mediaList 为空）或未选中素材时使用默认分享图，保证 App 小分享仍能生成卡片。
				// 2026-10-26 变更：默认图从写死的 '/static/share.jpg'（112×96 图标，卡片上会被拉糊）
				// 改为 shareUtil 的 DEFAULT_SHARE_IMAGE（500×400，5:4 卡片封面）。
				// 只改这一处兜底即可：App 端微信好友分享最终仍会走
				// shareUtil.shareMiniProgramToWeChatFriend → resolveShareImageUrl()，
				// 两处口径必须一致，否则这里传旧图会被当成"有效地址"原样透传（不会走 fallback）。
				//
				// 【2026-10-30 修复｜「有图片时却用回默认图」】三处调整：
				// ① 用户把素材全部取消勾选时，不再直接掉到默认图，而是回落到商品首张素材
				//    （"没图片才用默认图"的口径：有图就该用图，勾选状态只影响多图拼图类渠道）；
				// ② 本地临时文件（相册刚选、尚未上传的 wxfile://、file://、blob:、data:）原样使用，
				//    不再走 getListThumbUrl —— 那会把地址拼成「上传域名 + wxfile://...」，
				//    微信卡片读取时必然裂图；
				// ③ mediaList 完全为空时，最后再试一次商品自身的 image 字段（部分老商品只有该字段），
				//    仍然取不到才用默认分享图。
				const firstMedia = this.mediaList[this.selectedIndexes[0]] || this.mediaList[0];
				let rawUrl = (firstMedia && firstMedia.thumbUrl) || '';
				// 本地临时文件不能重写/压缩地址（见 ② ）
				const isLocalMediaPath = /^(wxfile|file|blob|data):/i.test(String(rawUrl || '').trim()) ||
					/^_(doc|www|downloads)\//i.test(String(rawUrl || '').trim());
				let imageUrl = '';
				if (rawUrl) {
					imageUrl = isLocalMediaPath ? rawUrl : (getListThumbUrl(rawUrl) || rawUrl);
				}
				if (!imageUrl) {
					// 兜底：商品自身的单图字段（imageList 解析不出可用地址时才会走到这里）
					const productImage = product && (product.image || product.mainImage || product.cover);
					imageUrl = productImage ? (resolveShareImageUrl(productImage, '') || DEFAULT_SHARE_IMAGE) : DEFAULT_SHARE_IMAGE;
				}
				const path = `/subpages/shop/productDetail/productDetail?id=${product.id || ''}`;
				return { title, desc, imageUrl, path };
			},

			/**
			 * 取当前商品的分享短链（需求「修复小程序商品链接跳转聚合页；完善…复制链接能力」）。
			 *
			 * <p>【2026-10-31 新增】改动前「文案带链接」是空开关：上一轮把这里手拼的写死短链
			 * （`#小程序://微云潮品批发/…`，所有商品同一条、点开只进聚合页）删掉之后，
			 * 没有任何地方再给文案补链接，勾了等于没勾。现在统一由后端
			 * {@code POST /shop/generate-short-link} 按商品生成（落点=该商品详情页），前端只负责取用。</p>
			 *
			 * <p>为什么在这里做一层缓存：同一次打开面板会多次需要同一条链接（朋友圈/海报分享前复制文案、
			 * 微信好友 App 端复制文案），每次都打一次接口既慢又浪费微信短链配额。
			 * 缓存键是商品 ID，换了商品自动失效。</p>
			 *
			 * @param {Object} [opts]
			 * @param {boolean} [opts.forceRefresh=false] 忽略缓存强制重新生成
			 * @returns {Promise<string>} 短链；失败或商品未保存（无 id）时返回空字符串
			 *          （调用方据此退化成"不带链接"的文案，绝不再手拼任何链接）
			 */
			async resolveShareLink({ forceRefresh = false } = {}) {
				const productId = (this.product && (this.product.id || this.product.productId)) || '';
				// 未保存的新品没有 id：后端会回落成店铺链接，而店铺链接对"这个商品"没有意义，
				// 与其给用户一条指向店铺的链接，不如让文案不带链接（与 ProductSharePanel 的既有口径一致）
				if (!productId) return '';
				const key = String(productId);
				const cache = this._shareLinkCache || (this._shareLinkCache = { key: '', link: '' });
				if (!forceRefresh && cache.key === key && cache.link) {
					return cache.link;
				}
				let link = '';
				try {
					// 注意：$post 解析出来是 { success, code, message, data } 包装对象，短链在 res.data 里
					const res = await this.$post('/shop/generate-short-link', { productId }, {
						showLoading: false,
						showError: false
					});
					if (res && res.code === 200 && typeof res.data === 'string') {
						link = res.data.trim();
					} else if (res && res.message) {
						console.warn('[ProductSharePanel] 生成商品短链失败:', res.message);
					}
				} catch (e) {
					console.warn('[ProductSharePanel] 生成商品短链异常:', e);
				}
				if (link) {
					this._shareLinkCache = { key, link };
				}
				return link;
			},

			/**
			 * 复制文案到剪贴板
			 * 统一使用 getProductShareText 构建分享文案
			 */
			async copyShareText() {
				// 店铺链接：优先取商品上的 shopLink，否则从缓存的用户信息中读取
				let shopLink = (this.product && this.product.shopLink) || '';
				if (!shopLink) {
					try {
						const stored = uni.getStorageSync('userInfo');
						const userInfo = typeof stored === 'string' ? JSON.parse(stored) : stored;
						shopLink = (userInfo && userInfo.shopLink) || '';
					} catch (e) {}
				}
				// 【2026-10-31 新增】勾选「文案带链接」时，先取该商品的短链再拼进文案；
				// 取不到（接口失败/商品未保存）就退化成"只有商品名 + 价格"，
				// 绝不手拼任何 `#小程序://` 内容（那正是"跳聚合页"的老 bug 成因）。
				const link = this.options && this.options.withLink ? await this.resolveShareLink() : '';
				const text = getProductShareText(this.product || {}, {
					withLink: !!this.options.withLink,
					shopLink,
					link
				});
				return new Promise((resolve) => {
					uni.setClipboardData({
						data: text,
						showToast: false,
						success: () => resolve(true),
						fail: () => resolve(false)
					});
				});
			},

			/**
			 * 打开分享引导弹窗
			 * @param {string[]} steps 引导步骤文案
			 * @param {boolean} showPostBtn 是否显示“发朋友圈”按钮
			 */
			openShareGuide(steps, showPostBtn = false) {
				// if (this.isShareGuideDisabled()) {
				// 	// uni.showToast({ title: '已复制文案并保存图片', icon: 'success', duration: 2000 });
				// 	return;
				// }
				this.guideSteps = Array.isArray(steps) && steps.length > 0 ? steps : [this.guideStepText.textCopied, this.guideStepText.imagesSaved];
				this.showGuidePostBtn = showPostBtn;
				this.showGuidePopup = true;
				this.$nextTick(() => {
					this.$refs.shareGuidePopup && this.$refs.shareGuidePopup.open();
				});
			},

			/**
			 * H5 / 小程序降级分享：复制文案 + 关闭分享弹窗 + 保存图片 + 显示引导
			 * @param {Object} options
			 * @param {boolean} options.saveImages 是否保存图片
			 * @param {string[]} options.imageUrls 指定要保存的图片 URL（默认保存选中的图片）
			 * @param {string[]} options.steps 引导步骤文案
			 */
			async handleFallbackShare({ saveImages = true, imageUrls, steps } = {}) {
				uni.showLoading({ title: '准备中...', mask: true });
				const textCopied = await this.copyShareText();

				// 关闭分享弹窗，先显示引导弹窗，等用户点击“发朋友圈”后再保存图片/视频到相册
				this.close();
				uni.hideLoading();

				const textStep = textCopied ? this.guideStepText.textCopied : '文案复制失败，请手动复制';

				// 等待分享弹窗关闭动画完成后，打开引导弹窗（带“发朋友圈”按钮）
				setTimeout(() => {
					this.guidePending = { saveImages, imageUrls: imageUrls || [], steps: steps || [] };
					this.guidePosting = false;
					this.openShareGuide([textStep, '点击“发朋友圈”保存图片/视频到相册'], true);
				}, 500);
			},

			/**
			 * 获取“该渠道需要至少一张图”的提示文案
			 * 背景：商品无图时微信好友/小程序链接/复制链接仍要可用（小程序卡片封面走默认图兜底），
			 * 只有朋友圈/海报/保存/拼图强依赖用户勾选的图片或视频；
			 * 因此拦截提示要按渠道说明，避免用户误以为分享功能整体不可用。
			 *
			 * 变更（2026-10-22，需求「新增海报分享，复用朋友圈分享能力，不校验图片数量直接分享朋友圈」）：
			 * 「海报分享」已从强依赖图片的渠道中移除（见 handleChannelClick 的 channelsRequiringMedia），
			 * 本方法里的 poster 文案仅作兜底保留——若后续又给海报加回拦截，提示语仍然可读，
			 * 但当前正常流程不会再触发它。
			 * @param {Object} channel 渠道对象，至少包含 key 与 label
			 * @returns {String} 可直接展示的提示文案
			 */
			getMediaRequiredTip(channel) {
				// 各渠道专用文案：key 与 data.channelPages 中的渠道定义保持一致
				const tipMap = {
					// 说明：2026-10-26 起朋友圈（moments）与保存至手机（savePhone）都不再拦截
					// "需要至少一张图片"：朋友圈无图注入默认封面出海报，保存至手机无图保存默认封面。
					// 这里同步删掉这两条死文案，避免后续维护者误以为还受图片数量限制。
					poster: '海报分享需要至少一张图片',
					puzzleShare: '拼图分享需要至少一张图片'
				};
				// 兜底：后续新增强依赖图片的渠道但未维护文案时，用渠道名拼接保证语义仍可读
				return tipMap[channel.key] || `${channel.label || '该渠道'}需要至少一张图片`;
			},

			async handleChannelClick(channel) {
				// 只有依赖选中素材的渠道才强制“至少一张图”：
				// 保存到手机/拼图必须真的有素材可存/可拼；
				// 微信好友、小程序链接、复制链接在商品无图时仍应可用，
				// 其中微信好友由 prepareShareData() 回落到 DEFAULT_SHARE_IMAGE（/static/share-cover.jpg）。
				//
				// 变更（2026-10-22，需求8「新增海报分享…不校验图片数量直接分享朋友圈」）：
				// 海报分享从本数组移除。海报分享的产物是一张自绘海报，不依赖用户勾选素材：
				// 无图商品由 posterService 生成「店铺码兜底海报」（头像+昵称+VIP+推荐语+店铺码），
				// 因此不能再以“需要至少一张图片”拦截，否则用户勾选 0 张就点不了海报分享。
				//
				// 变更（2026-10-26，甲方反馈「点朋友圈提示需要至少一张图片」）：
				// 朋友圈（moments）也从此数组移除，并要求"没有图片时用默认图片"。
				// 原因：朋友圈分享的产物同样是一张自绘海报（画布 750 宽），主图只是海报上的一块区域，
				// 没有商品图时完全可以改用默认封面 /static/share-cover.jpg 出图，
				// 没必要把整条分享链路拦住 —— 用户点不动、也不知道该怎么办。
				// 默认图在 handleShareToMoments 里注入（见该方法注释），不在勾选动作上做全局限制。
				// 变更（2026-10-26，甲方反馈「保存到手机提示需要至少一张图片」）：
				// 保存至手机（savePhone）也从此数组移除，无图时改为保存默认封面 /static/share-cover.jpg。
				// 理由：保存至手机的产物就是"把图存进相册"，没有商品图时给一张默认封面
				// 明显好过直接把渠道拦住——用户点不动也不知道该先做什么。
				// 现在只剩「拼图分享」需要强制图片：拼图分格必须有图，无图无法成图。
				const channelsRequiringMedia = ['puzzleShare'];
				if (channelsRequiringMedia.indexOf(channel.key) !== -1 &&
					(!this.selectedIndexes || this.selectedIndexes.length === 0)) {
					// 按渠道给出提示：商品无图时只有朋友圈/保存/拼图会被拦截，
					// 文案必须说明是“当前这个渠道”需要图片，否则用户会误以为所有分享都不可用。
					uni.showToast({ title: this.getMediaRequiredTip(channel), icon: 'none' });
					return;
				}

				// 分享前保存钩子（需求5，宿主页面可选提供；不传则完全跳过）：
				// - App 端：宿主只在「微信好友」（小分享/小程序卡片）时保存，
				//   朋友圈/海报等大分享保持秒级响应，不保存；
				// - H5 端：H5 的分享文案/短链/海报都指向商品，商品未保存时只能回落成店铺，
				//   接收方打不开该商品，所以宿主会在除「保存至手机」外的渠道先保存；
				// - 小程序端：面板打开前已保存（handleWeixinShare 先 performSubmit），
				//   且转发由 button open-type="share" 同步触发，无法在此 await，故不处理。
				// 放在媒体校验之后：用户点了不需要图片的渠道、或校验不通过时，不会白保存一次。
				// 注意：这里用 #ifndef MP-WEIXIN 而不是 #ifdef APP-PLUS || H5——
				// 本项目的原生条件编译预处理器不会按“A || B”保留代码（实测 H5 产物被整段裁掉），
				// 单平台 #ifdef/#ifndef 才可靠；小程序端面板打开前已保存，故排除。
				// #ifndef MP-WEIXIN
				if (typeof this.beforeShare === 'function') {
					const canShare = await this.beforeShare({
						key: channel.key,
						label: channel.label,
						product: this.product
					});
					// 被 VIP 拦截 / 上传未完成 / 保存失败：面板保持打开，由宿主页面给出提示
					if (canShare === false) return;
				}
				// #endif

				this.$emit('channel-click', {
					key: channel.key,
					selectedUrls: this.selectedMediaUrls,
					options: { ...this.options },
					product: this.product
				});

				// 内置默认逻辑
				const handlerMap = {
					friend: this.handleShareToWeChatFriend,
					moments: this.handleShareToMoments,
					copyLink: this.handleCopyLink,
					urlLink: this.handleCopyLink,
					savePhone: this.handleSaveToPhone,
					puzzleShare: this.handlePuzzleShare,
					poster: this.handlePoster,
					mpLink: this.handleCopyMiniProgramLink
				};

				const handler = handlerMap[channel.key];
				if (handler) {
					await handler.call(this);
				} else {
					uni.showToast({ title: `${channel.label} 即将上线`, icon: 'none' });
				}
			},
			// 微信好友：小程序端触发原生分享；App 端直接 uni.share；H5 降级为复制文案+保存图片
			async handleShareToWeChatFriend() {
				// #ifdef MP-WEIXIN
				// ===== 【2026-10-26 修正｜甲方反馈「点小分享只提示内容已复制，没调起微信」】 =====
				// 问题成因（实测）：
				//   ① 小程序端的转发内容完全由页面 onShareAppMessage 提供（标题/封面/路径），
				//      剪贴板文案在小程序里根本用不上，但改动前这里**无条件**先 copyShareText()；
				//   ② wx.setClipboardData 一旦成功，微信客户端会**强制**弹一个「内容已复制」toast
				//      （本组件已传 showToast:false，对这个系统提示无效，前端无法关闭）；
				//   ③ 微信开发者工具里 open-type="share" 点击不会弹出转发面板（工具限制，必须真机）。
				//   三者叠加 → 用户只看到「内容已复制」，误以为这个渠道只是复制了商品内容。
				// 修正：小程序端不再写剪贴板，只通知宿主准备转发数据（handleMpShareToFriend 内部 emit）。
				// 转发面板本身由模板里的 button open-type="share" 原生唤起，需真机预览才能看到。
				this.handleMpShareToFriend();
				// #endif

				// #ifdef APP-PLUS || APP
				// App 端：拉起微信后用户还要把文案粘贴到会话里，所以必须先复制；
				// 卡片所需的标题/封面/路径由 prepareShareData() 统一组装。
				// 注意 shareData 只在本分支使用，放在分支内声明，避免小程序/ H5 产物出现未使用变量。
				await this.copyShareText();
				const shareData = this.prepareShareData();
				await this.$refs.shareCoverCrop.share({
					title: shareData.title,
					summary: shareData.desc,
					imageUrl: shareData.imageUrl,
					path: shareData.path,
					onSuccess: () => {
						if (this.product?.id) reportProductShare(this.product.id, 'WECHAT');
						setTimeout(() => {
							this.close();
						}, 1000);
					}
				});
				// #endif

				// #ifdef H5
				// H5 浏览器无法唤起微信，走「复制文案 + 保存图片 + 引导粘贴」降级；
				// handleFallbackShare 内部已调用 copyShareText，这里不再重复复制。
				await this.handleFallbackShare();
				// #endif
			},
			/**
			 * 统一的「分享到微信朋友圈」出口（2026-10-22 新增，需求8）
			 *
			 * 背景：原来“朋友圈”渠道（handleShareToMoments）和“海报分享”渠道（handlePoster）
			 * 各写了一套朋友圈分享代码，且实现并不一致——海报分享在 App 端走的是
			 * WXSceneSession（分享给好友），小程序端只保存海报不复制文案。甲方要求
			 * 「新增海报分享，复用朋友圈分享能力」，所以把“朋友圈分享”收敛成这一个方法，
			 * 两个渠道都调它，保证同样的海报、同样的文案、同样的统计口径。
			 *
			 * 平台差异（微信能力限制，无法用一套逻辑统一）：
			 * - App：uni.share 以 WXSceneTimeline 直接拉起朋友圈发布页并带上海报。
			 *   文案已在调用前由 copyShareText() 复制进剪贴板，这里只提示“可粘贴”，
			 *   刻意不调用 Android 无障碍自动粘贴/自动发表——那需要额外系统权限，
			 *   属于批量分享的完整流程，单条分享不引入，避免把普通分享做成“全自动”。
			 * - 小程序：微信未开放朋友圈分享接口，只能保存海报到相册 + 文案进剪贴板，
			 *   由用户手动到朋友圈粘贴发布。
			 * - H5：走 shareGuidePopup 引导弹窗，提示用户保存海报后手动发布。
			 *
			 * @param {string} posterUrl 已生成好的海报临时文件路径
			 * @param {Object} [product] 当前商品（用于上报分享次数，缺省取 this.product）
			 * @param {Object} [textOptions] 提示语覆盖项 { appSuccessTip, mpSuccessTip }，按渠道定制文案提示
			 * @returns {Promise<boolean>} 是否已完成本平台的分享动作（用于调用方决定是否关闭面板）
			 */
			async sharePosterToMoments(posterUrl, product = null, textOptions = {}) {
				const targetProduct = product || this.product || {};
				if (!posterUrl) {
					uni.showToast({ title: '海报生成失败', icon: 'none' });
					return false;
				}

				// #ifdef APP-PLUS || APP
				// App：直接拉起微信朋友圈发布页；文案在分享前已由调用方复制，这里只做提示。
				uni.showLoading({ title: '正在分享...', mask: true });
				try {
					await new Promise((resolve) => {
						uni.share({
							provider: 'weixin',
							scene: 'WXSceneTimeline',
							type: 2,
							imageUrl: posterUrl,
							success: () => {
								if (targetProduct && targetProduct.id) {
									reportProductShare(targetProduct.id, 'MOMENTS');
								}
								uni.hideLoading();
								uni.showToast({
									title: textOptions.appSuccessTip || '已分享到朋友圈，文案已复制可粘贴',
									icon: 'none'
								});
								setTimeout(() => {
									this.close();
								}, 1000);
								resolve(true);
							},
							fail: (err) => {
								console.error('[ProductSharePanel] App 朋友圈分享失败:', err);
								uni.hideLoading();
								uni.showToast({ title: '分享失败或已取消', icon: 'none' });
								resolve(false);
							}
						});
					});
				} finally {
					uni.hideLoading();
				}
				return true;
				// #endif

				// #ifdef MP-WEIXIN
				// 小程序：保存海报到相册，文案已在调用前复制进剪贴板，由用户手动发布
				const savedCount = await this.mpSaveToAlbumAndToast(
					[posterUrl],
					textOptions.mpSuccessTip || '海报已保存到相册，文案已复制，请到朋友圈粘贴发布'
				);
				// 小程序端“朋友圈”= 保存素材后手动发布，保存成功即计入朋友圈分享次数
				if (savedCount > 0 && targetProduct && targetProduct.id) {
					reportProductShare(targetProduct.id, 'MOMENTS');
				}
				return savedCount > 0;
				// #endif

				// #ifdef H5
				// H5：保存海报 + 引导弹窗（弹窗内按钮点击即计入朋友圈分享次数）
				await this.handleFallbackShare({
					imageUrls: [posterUrl],
					steps: ['文案已自动复制', '海报已保存到相册']
				});
				return true;
				// #endif
			},

			// 朋友圈：App 直接分享；小程序/H5 生成海报后降级保存+引导
			// 变更（2026-10-22）：生成海报后的各平台分享动作统一交给 sharePosterToMoments()，
			// 与「海报分享」渠道共用同一套朋友圈分享逻辑，避免两处实现再次分叉。
			async handleShareToMoments() {
				// 分享前先复制文案到剪贴板，各平台统一
				await this.copyShareText();

				this.$emit('share', {
					scene: 'moments',
					selectedUrls: this.selectedMediaUrls,
					options: { ...this.options },
					product: this.product
				});

				uni.showLoading({ title: '正在生成朋友圈海报...', mask: true });
				let posterUrl = '';
				try {
					// 【2026-10-26 变更｜甲方反馈「点朋友圈提示需要至少一张图片」】
					// 商品没有图片（或用户一张都没勾选）时，用默认封面 /static/share-cover.jpg 兜底，
					// 让朋友圈分享照样能出海报，不再被"需要至少一张图片"拦住。
					//
					// 为什么用「默认图」而不是让 posterService 走无主图兜底版式：
					// 无主图版式会把商品名/价格直接接在头像区下方，朋友圈里看是一张纯文字卡片，
					// 观感明显弱于带图海报；甲方明确要求"没有图片用默认图片"，这里按此口径实现。
					//
					// 为什么只在 selectedMediaList 为空时才加默认图：
					// 商品有图但用户手动取消了勾选时，posterService 的 preparePosterImages 会回落到
					// 商品自身的 imageList（用户仍能拿到带真实商品图的海报），不该被默认图顶掉。
					const momentsSelectedImages = this.selectedMediaList.length > 0
						? this.selectedMediaList
						: [{
							// 结构与 mediaList 项保持一致（fileUrl/fileType/coverUrl），
							// posterService 的 normalizeSelectedMedia 直接可用，无需额外适配
							fileUrl: DEFAULT_SHARE_IMAGE,
							fileType: 'image',
							coverUrl: ''
						}];
					posterUrl = await this.$refs.posterCanvas.generate(this.product, {
						miniCode: this.options.miniCode,
						withLink: this.options.withLink,
						selectedImages: momentsSelectedImages
					});
				} catch (e) {
					console.error('[ProductSharePanel] 朋友圈海报生成失败:', e);
					uni.showToast({ title: '海报生成失败', icon: 'none' });
					return;
				} finally {
					uni.hideLoading();
				}
				if (!posterUrl) {
					uni.showToast({ title: '海报生成失败', icon: 'none' });
					return;
				}
				await this.sharePosterToMoments(posterUrl);
			},
			// 复制链接
			async handleCopyLink() {
				let link = '';
				// #ifdef H5
				const path = `/subpages/shop/productDetail/productDetail?id=${this.product?.id || ''}`;
				// 甲方口径（2026-09-22）：展示默认 http，复制/跳转按实际可用协议
				// （H5 = 当前页面协议；页面是 http 时就是 http）。口径集中在 utils/shopAddress.js。
				link = formatShopAddressForCopy(`${window.location.origin}/#${path}`, 'http');
				// #endif
				// #ifndef H5
				try {
					const res = await this.$post('/shop/generate-short-link', {
						productId: this.product?.id
					}, { showLoading: false });
					if (res && res.code === 200 && res.data) {
						link = res.data;
					}
				} catch (e) {
					console.error('生成短链失败', e);
				}
				// #endif
				if (link) {
					// #ifdef H5
					await this.handleCopyAndSaveToGuide(link, '链接已复制');
					// #endif
					// #ifndef H5
					uni.setClipboardData({
						data: link,
						success: () => uni.showToast({ title: '链接已复制', icon: 'none' })
					});
					// #endif
				} else {
					uni.showToast({ title: '复制链接失败', icon: 'none' });
				}
			},
			/**
			 * 复制小程序链接（需求：修复小程序商品链接跳转聚合页）。
			 *
			 * <p>改动前：这里复制的是写死的固定串
			 * `#小程序://微云潮品批发/这家店……/5XY2DnoZVJfGs0l`，不带任何商品参数，
			 * 所有商品复制出来都一样，点开只落到固定聚合页。</p>
			 *
			 * <p>改动后：改为调用后端 `POST /shop/generate-short-link`，由后端调微信官方
			 * genwxashortlink 生成真正的短链。好处：
			 * ① 微信按 accessToken 识别小程序，**前后端都不再需要写死小程序名称**；
			 * ② 链接格式由微信保证，不会因为手拼格式出错而打不开。</p>
			 *
			 * <p>传参：有商品 ID 时传 productId，后端拼商品详情页路径（落点是该商品的店主店铺）；
			 * 无商品 ID（如未保存的新品）时不传，后端回落到店铺链接，不会生成错误链接。</p>
			 *
			 * <p>失败处理：接口报错/超时统一提示「生成链接失败」，不再复制一条错误内容给用户。</p>
			 */
			async handleCopyMiniProgramLink() {
				const product = this.product || {};
				const productId = product.id || product.productId || '';
				uni.showLoading({ title: '生成链接中...', mask: true });
				let shortLink = '';
				try {
					// 注意：$post 解析出来的是 { success, code, message, data } 包装对象，
					// 短链在 res.data 里，不能直接当字符串用（与 ShareModal 的调用口径保持一致）。
					const res = await this.$post('/shop/generate-short-link', productId ? { productId } : {}, {
						showLoading: false,
						showError: false
					});
					if (res && res.code === 200 && typeof res.data === 'string') {
						shortLink = res.data;
					} else if (res && res.message) {
						console.warn('[ProductSharePanel] 生成小程序链接失败:', res.message);
					}
				} catch (e) {
					console.error('[ProductSharePanel] 生成小程序链接失败:', e);
				}
				uni.hideLoading();

				// 接口未返回可用链接：明确失败提示，避免把空串或错误内容写进剪贴板
				if (!shortLink) {
					uni.showToast({ title: '生成链接失败，请稍后重试', icon: 'none' });
					return;
				}

				// #ifdef H5
				this.handleCopyAndSaveToGuide(shortLink, '小程序链接已复制');
				// #endif
				// #ifndef H5
				uni.setClipboardData({
					data: shortLink,
					success: () => uni.showToast({ title: '小程序链接已复制', icon: 'none' })
				});
				// #endif
			},
			/**
			 * 复制指定文案 + 关闭分享弹窗 + 保存选中图片/视频 + 显示引导弹窗
			 * @param {string} text 要复制的文案
			 * @param {string} copiedStepText 复制成功后的引导步骤文案
			 */
			async handleCopyAndSaveToGuide(text, copiedStepText) {
				uni.showLoading({ title: '准备中...', mask: true });
				const textCopied = await new Promise((resolve) => {
					uni.setClipboardData({
						data: text,
						success: () => resolve(true),
						fail: () => resolve(false)
					});
				});

				// 关闭分享弹窗，先显示引导弹窗，等用户点击“发朋友圈”后再保存图片/视频到相册
				this.close();
				uni.hideLoading();

				const textStep = textCopied ? copiedStepText : `${copiedStepText}失败，请手动复制`;

				// 等待分享弹窗关闭动画完成后，打开引导弹窗（带“发朋友圈”按钮）
				setTimeout(() => {
					this.guidePending = { saveImages: true, imageUrls: [], steps: [] };
					this.guidePosting = false;
					this.openShareGuide([textStep, '点击“发朋友圈”保存图片/视频到相册'], true);
				}, 500);
			},
			/**
			 * 用户点击引导弹窗的“发朋友圈”按钮：保存图片/视频到相册
			 */
			async handleGuidePostClick() {
				if (this.guidePosting) return;
				this.guidePosting = true;

				const { saveImages, imageUrls, steps } = this.guidePending;
				const textStep = this.guideSteps[0] || this.guideStepText.textCopied;
				let imagesSaved = false;

				if (saveImages) {
					const urls = Array.isArray(imageUrls) && imageUrls.length > 0 ? imageUrls : this.selectedMediaUrls;
					if (urls.length > 0) {
						const { successCount } = await batchDownloadMedia(urls, {
							getType: (url) => this.isVideoUrl(url) ? 'video' : 'image',
							getFilename: (url, i) => {
								const ext = this.isVideoUrl(url) ? '.mp4' : '.jpg';
								return `share_${i + 1}_${Date.now()}${ext}`;
							},
							onProgress: () => {}
						});
						imagesSaved = successCount > 0;
					}
				}

				this.guidePosting = false;
				this.showGuidePostBtn = false;

				if (this.product?.id) {
					// 该按钮即引导弹窗中的“发朋友圈”，按朋友圈口径计入统计
					reportProductShare(this.product?.id, 'MOMENTS');
				}

				// 保存完成后更新引导步骤
				this.guideSteps = Array.isArray(steps) && steps.length > 0
					? steps
					: [
							textStep,
							saveImages
								? (imagesSaved ? this.guideStepText.imagesSaved : '图片保存失败，请手动保存')
								: this.guideStepText.imagesSaved
						];

				// 保存成功时，延迟 1.5s 自动关闭引导弹窗
				if (imagesSaved) {
					setTimeout(() => {
						this.showGuidePopup = false;
					}, 1000);
				}
			},
			/**
			 * 「保存至手机」实际要保存的地址列表。
			 *
			 * <p><b>变更（2026-10-26，甲方反馈「保存到手机提示需要至少一张图片」）</b>：
			 * 原来无勾选素材时直接拦住（外层 channelsRequiringMedia + 本方法内双重校验）。
			 * 现在改为：没有商品图时保存默认封面 DEFAULT_SHARE_IMAGE（/static/share-cover.jpg）。</p>
			 *
			 * <p><b>为什么必须按端转换路径</b>：默认封面是**包内资源**（/static/...），
			 * 而下载/保存链路（utils/downloadUtil.js）只认三类地址：
			 * 远程 http(s)、本地临时文件（wxfile://、http://tmp/）、H5 的 blob/data。
			 * 直接塞 /static/xxx 进去会走 uni.downloadFile 并失败，最终提示"保存失败"。
			 * 因此小程序/App 先用 uni.getImageInfo 把它换成可直接保存的本地临时路径。</p>
			 *
			 * @returns {Promise<string[]>} 待保存的地址（至少一项）
			 */
			async resolveSaveToPhoneUrls() {
				const selected = this.selectedMediaUrls;
				if (selected.length > 0) return selected;

				// #ifdef H5
				// H5：包内资源是相对路径，浏览器下载需要绝对地址
				const origin = (typeof window !== 'undefined' && window.location) ? window.location.origin : '';
				return [origin + DEFAULT_SHARE_IMAGE];
				// #endif

				// #ifndef H5
				// 小程序 / App：包内图片先转成可直接交给相册保存 API 的本地临时路径
				try {
					const info = await new Promise((resolve, reject) => {
						uni.getImageInfo({
							src: DEFAULT_SHARE_IMAGE,
							success: resolve,
							fail: reject
						});
					});
					if (info && info.path) return [info.path];
				} catch (e) {
					// 取不到本地路径时回退原路径，由下载链路自行降级并给出提示，不阻断流程
					console.warn('[ProductSharePanel] 默认封面转本地路径失败，回退原路径:', e);
				}
				return [DEFAULT_SHARE_IMAGE];
				// #endif
			},
			// 保存至手机
			async handleSaveToPhone() {
				// 变更（2026-10-26）：无图不再拦截，改由 resolveSaveToPhoneUrls() 返回默认封面
				const urls = await this.resolveSaveToPhoneUrls();
				if (urls.length === 0) {
					// 理论不会走到：兜底方法保证至少返回一项
					uni.showToast({ title: '暂无可保存的内容', icon: 'none' });
					return;
				}
				uni.showLoading({ title: '保存中...', mask: false });
				const { successCount, fallbackCount, fallbackUrls } = await batchDownloadMedia(urls, {
					getType: (url) => this.isVideoUrl(url) ? 'video' : 'image',
					getFilename: (url, i) => {
						const ext = this.isVideoUrl(url) ? '.mp4' : '.jpg';
						return `share_${i + 1}_${Date.now()}${ext}`;
					},
					onProgress: (current, total, detail) => {
						uni.showLoading({ title: formatDownloadLoadingTitle(current, total, detail), mask: false });
					}
				});
				uni.hideLoading();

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
					uni.showToast({ title: '保存失败', icon: 'none' });
				}
			},
			// 拼图分享
			handlePuzzleShare() {
				this.$emit('share', {
					scene: 'puzzle',
					selectedUrls: this.selectedMediaUrls,
					options: { ...this.options },
					product: this.product
				});
				uni.showToast({ title: '正在生成拼图...', icon: 'none' });
			},
			/**
			 * 海报分享（需求8：复用朋友圈分享能力，不校验图片数量直接分享朋友圈）
			 *
			 * 变更说明（2026-10-22）：
			 * 1) 原实现：先校验 mediaList 非空（为空直接提示“没有可分享的图片”），
			 *    生成海报后 App 端用 WXSceneSession（分享给好友）、小程序端仅保存海报。
			 *    与“海报分享应复用朋友圈分享能力”的要求不符，也与「朋友圈」渠道行为分叉。
			 * 2) 现实现：去掉 mediaList 非空校验（图片数量校验已统一由 handleChannelClick 控制，
			 *    海报分享不再在拦截名单内）；海报生成交给 posterService：
			 *    - 用户勾选了图片 → 用勾选的第一张做海报主图；
			 *    - 用户一张没勾 → 回落商品首图；
			 *    - 商品完全没有图 → 生成「店铺码兜底海报」（头像/昵称/VIP/推荐语 + 店铺码）。
			 *    生成后一律交给 sharePosterToMoments()，与「朋友圈」渠道共用：
			 *    App 拉起朋友圈发布页、小程序存相册+复制文案、H5 引导保存，统一按 MOMENTS 上报。
			 * 3) 副作用：海报分享不再上报 WECHAT（好友）口径，改为 MOMENTS（朋友圈）口径，
			 *    因此“海报分享次数”会并入朋友圈分享次数统计，这是本需求的预期行为。
			 */
			async handlePoster() {
				const product = this.product;
				if (!product) {
					uni.showToast({ title: '商品信息不完整', icon: 'none' });
					return;
				}

				// 注意：这里刻意不再判断 mediaList / selectedIndexes 是否为空。
				// 商品无图时由 posterService 走无主图兜底版式，保证“不校验图片数量”真正成立。
				if (!product.id) {
					console.warn('[ProductSharePanel] 商品尚未保存，将生成店铺二维码海报');
				}
				if (!this.mediaList || this.mediaList.length === 0) {
					console.warn('[ProductSharePanel] 商品无图或未勾选素材，将生成店铺码兜底海报');
				}

				// 生成海报前先复制文案到剪贴板，各平台统一
				await this.copyShareText();

				uni.showLoading({ title: '正在生成海报...', mask: true });
				let posterUrl = '';
				try {
					posterUrl = await this.$refs.posterCanvas.generate(product, {
						miniCode: this.options.miniCode,
						withLink: this.options.withLink,
						selectedImages: this.selectedMediaList
					});
					console.log('[ProductSharePanel] 海报路径:', posterUrl);
				} catch (e) {
					console.error('[ProductSharePanel] 生成海报失败:', e);
					uni.showToast({ title: '海报生成失败', icon: 'none' });
					return;
				} finally {
					uni.hideLoading();
				}

				if (!posterUrl) {
					uni.showToast({ title: '海报生成失败', icon: 'none' });
					return;
				}

				// 保留原有事件，宿主页面（首页/店铺页/商品详情/商品列表）若监听了 posterUrl 不受影响
				this.$emit('share', {
					scene: 'poster',
					selectedUrls: this.selectedMediaUrls,
					options: { ...this.options },
					product: this.product,
					posterUrl
				});

				// 复用朋友圈分享能力：与「朋友圈」渠道共用同一个出口
				await this.sharePosterToMoments(posterUrl, product, {
					appSuccessTip: '已分享到朋友圈，文案已复制可粘贴',
					mpSuccessTip: '海报已保存到相册，文案已复制，请到朋友圈粘贴发布'
				});
			},
			handleViewModeClick() {
				this.$emit('view-mode-click');
				uni.showToast({ title: '看款模式', icon: 'none' });
			},
			handleSettingClick() {
				this.$emit('setting-click');
				uni.showToast({ title: '分享设置', icon: 'none' });
			},
			handleTagCustomer() {
				this.$emit('tag-customer-click');
				uni.showToast({ title: '给客户打标', icon: 'none' });
			},
			handleOldVersionClick() {
				this.$emit('old-version-click');
			},

			/**
			 * 小程序端：渠道统一入口，按 key 分发到对应处理
			 * @param {object} channel mpShareChannels 中的渠道项
			 */
			handleMpChannelClick(channel) {
				// #ifdef MP-WEIXIN
				const handlerMap = {
					friend: this.handleMpShareToFriend,
					moments: this.handleMpShareToMoments,
					momentsLink: this.handleMpMomentsLink,
					generate: this.handleMpGenerate
				};
				const handler = handlerMap[channel && channel.key];
				if (typeof handler === 'function') {
					handler.call(this);
				}
				// #endif
			},

			/**
			 * 小程序端：点击"分享到好友"
			 * 由 button open-type="share" 直接唤起微信自带分享面板，
			 * 此处仅通知宿主页面准备分享数据（onShareAppMessage 会用到）
			 */
			handleMpShareToFriend() {
				// #ifdef MP-WEIXIN
				this.$emit('share', {
					scene: 'friend',
					selectedUrls: this.selectedMediaUrls,
					options: { ...this.options },
					product: this.product
				});
				// #endif
			},
			/**
			 * 小程序端：点击"分享到朋友圈"
			 * 下载该商品的图片/视频到相册，用户到朋友圈手动发布
			 */
			async handleMpShareToMoments() {
				// #ifdef MP-WEIXIN
				const urls = this.selectedMediaUrls;
				if (urls.length === 0) {
					uni.showToast({ title: '请先选择要保存的图片', icon: 'none' });
					return;
				}
				const savedCount = await this.mpSaveToAlbumAndToast(urls, '图片已保存到相册，请到朋友圈手动发布');
				// 小程序端“朋友圈”即保存素材后手动发布，素材保存成功才计入朋友圈分享次数
				if (savedCount > 0 && this.product && this.product.id) {
					reportProductShare(this.product.id, 'MOMENTS');
				}
				// #endif
			},
			/**
			 * 小程序端降级：保存图片/视频到相册并提示（不使用分享引导弹窗）
			 * @param {string[]} urls 要保存的 URL 列表
			 * @param {string} successTip 保存成功后的提示文案
			 */
			async mpSaveToAlbumAndToast(urls, successTip) {
				if (!urls || urls.length === 0) return;
				uni.showLoading({ title: '保存中...', mask: true });
				const { successCount } = await batchDownloadMedia(urls, {
					getType: (url) => this.isVideoUrl(url) ? 'video' : 'image',
					getFilename: (url, i) => {
						const ext = this.isVideoUrl(url) ? '.mp4' : '.jpg';
						return `share_${i + 1}_${Date.now()}${ext}`;
					},
					onProgress: () => {}
				});
				uni.hideLoading();
				if (successCount > 0) {
					uni.showToast({ title: successTip, icon: 'none' });
				} else {
					// 保存失败时的兜底：微信开发者工具的「模拟相册」对 saveImageToPhotosAlbum
					// 支持不稳定（同一份正常图片也会返回「系统错误 -10000」），真机不受影响。
					// 这里直接打开图片预览，用户可长按图片保存，工具与受限环境都能拿到海报。
					const firstImage = (urls || []).find((url) => !this.isVideoUrl(url));
					if (firstImage) {
						uni.previewImage({
							urls: [firstImage],
							current: firstImage,
							fail: () => {
								uni.showToast({ title: '保存失败，请长按图片保存', icon: 'none', duration: 3000 });
							}
						});
						uni.showToast({ title: '保存失败，已打开图片，长按可保存', icon: 'none', duration: 3000 });
					} else {
						uni.showToast({ title: '保存失败，请手动保存', icon: 'none' });
					}
				}
				return successCount;
			},
			/**
			 * 小程序端：点击"生成海报"
			 * 生成商品海报并保存海报到相册，用户到微信手动发布
			 */
			async handleMpGenerate() {
				// #ifdef MP-WEIXIN
				const product = this.product;
				if (!product) {
					uni.showToast({ title: '商品信息不完整', icon: 'none' });
					return;
				}
				// 生成海报前先复制文案到剪贴板
				await this.copyShareText();
				uni.showLoading({ title: '正在生成海报...', mask: true });
				try {
					const posterUrl = await this.$refs.posterCanvas.generate(product, {
						miniCode: this.options.miniCode,
						withLink: this.options.withLink,
						selectedImages: this.selectedMediaList
					});
					uni.hideLoading();
					if (!posterUrl) {
						uni.showToast({ title: '海报生成失败', icon: 'none' });
						return;
					}
					await this.mpSaveToAlbumAndToast([posterUrl], '海报已保存到相册，请到微信手动发布');
				} catch (e) {
					uni.hideLoading();
					console.error('[ProductSharePanel] 小程序生成海报失败:', e);
					uni.showToast({ title: '海报生成失败', icon: 'none' });
				}
				// #endif
			},

		}
	};
</script>

<style scoped lang="scss">
	.product-share-panel {
		background-color: #F2F3F5;
		border-radius: 24rpx 24rpx 0 0;
		padding-bottom: constant(safe-area-inset-bottom);
		padding-bottom: env(safe-area-inset-bottom);
	}

	/* 顶部标题栏 */
	.psp-header {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 24rpx 30rpx;
	}

	.psp-title-wrap {
		display: flex;
		align-items: center;
	}

	.psp-title {
		font-size: 34rpx;
		font-weight: bold;
		color: #000;
		letter-spacing: 1rpx;
	}

	.psp-old-version {
		display: flex;
		align-items: center;
		gap: 6rpx;
		font-size: 24rpx;
		color: #3576f5;
		margin-left: 16rpx;
		padding: 4rpx 12rpx;
		border-radius: 8rpx;

		text {
			font-size: 24rpx;
			color: #3576f5;
		}

		.psp-switch-icon {
			font-size: 22rpx;
			color: #3576f5;
			transform: rotate(90deg);
			display: inline-block;
		}
	}

	.psp-header-actions {
		display: flex;
		align-items: center;
		gap: 24rpx;
	}

	.psp-action-item {
		display: flex;
		flex-direction: column;
		align-items: center;
		gap: 6rpx;

		text {
			font-size: 20rpx;
			color: #666;
		}
	}

	.psp-menu-icon {
		width: 30rpx;
		height: 30rpx;
		display: flex;
		flex-direction: column;
		justify-content: center;
		gap: 5rpx;

		.psp-menu-line {
			height: 4rpx;
			background-color: #333;
			border-radius: 2rpx;

			&.short {
				width: 60%;
			}
		}
	}

	/* 图片选择区 */
	.psp-image-scroll {
		width: 100%;
		white-space: nowrap;
		padding: 0 30rpx 24rpx;
		box-sizing: border-box;
	}

	.psp-image-list {
		display: flex;
		flex-direction: row;
	}

	.psp-image-item {
		position: relative;
		width: 160rpx;
		height: 160rpx;
		border-radius: 16rpx;
		margin-right: 16rpx;
		overflow: hidden;
		flex-shrink: 0;
		background-color: #f0f0f0;
		border: 2rpx solid transparent;
		box-sizing: border-box;

		&.selected {
			border-color: #3576f5;
		}
	}

	.psp-image {
		width: 100%;
		height: 100%;
	}

	.psp-check-circle {
		position: absolute;
		top: 8rpx;
		right: 8rpx;
		width: 36rpx;
		height: 36rpx;
		border-radius: 50%;
		border: 2rpx solid rgba(255, 255, 255, 0.8);
		background-color: rgba(0, 0, 0, 0.15);
		display: flex;
		align-items: center;
		justify-content: center;
		box-sizing: border-box;
		box-shadow: 0 2rpx 6rpx rgba(0, 0, 0, 0.2);

		&.active {
			background-color: #3576f5;
			border-color: #3576f5;
		}
	}

	/* 选项行 */
	.psp-option-row {
		display: flex;
		align-items: center;
		// justify-content: space-between;
		padding: 20rpx 30rpx;
		// background-color: #fff;
		border-radius: 24rpx 24rpx 0 0;
		margin-top: -20rpx;
		position: relative;
		z-index: 1;
	}

	.psp-option-item {
		display: flex;
		align-items: center;
		gap: 10rpx;
		margin-right: 16rpx;
	}

	.psp-option-more {
		margin-left: auto;
	}

	.psp-option-check {
		width: 32rpx;
		height: 32rpx;
		border-radius: 50%;
		border: 2rpx solid #d9d9d9;
		display: flex;
		align-items: center;
		justify-content: center;
		box-sizing: border-box;

		&.active {
			background-color: #3576f5;
			border-color: #3576f5;
		}
	}

	.psp-option-text {
		font-size: 26rpx;
		color: #333;
	}

	.psp-option-link-icon {
		margin-left: -4rpx;
	}

	/* 渠道网格 */
	.psp-channel-grid {
		display: flex;
		flex-wrap: wrap;
		padding: 24rpx 0;
		align-content: flex-start;
		// background-color: #fff;
	}

	/* 第二行横向滚动渠道 */
	.psp-second-row {
		width: 100%;
		// background-color: #fff;
		white-space: nowrap;
		// padding: 16rpx 20rpx 24rpx;
		box-sizing: border-box;
	}

	.psp-second-row-list {
		display: flex;
		flex-direction: row;
	}

	.psp-second-row-item {
		display: flex;
		flex-direction: column;
		align-items: center;
		margin-right: 36rpx;
		position: relative;
		flex-shrink: 0;
	}

	.psp-channel-item {
		width: 20%;
		display: flex;
		flex-direction: column;
		align-items: center;
		margin-bottom: 24rpx;
		position: relative;
	}

		/* 小程序端"分享给好友"覆盖按钮：透明铺满整个渠道项，负责唤起微信原生分享 */
	.psp-channel-share-btn {
		position: absolute;
		top: 0;
		left: 0;
		width: 100%;
		height: 100%;
		padding: 0;
		margin: 0;
		background: transparent;
		border: none;
		border-radius: 0;
		z-index: 3;
		overflow: visible;
		line-height: inherit;

		&::after {
			border: none;
		}
	}

	.psp-channel-icon-wrap,
	.psp-second-icon-wrap {
		position: relative;
		margin-bottom: 10rpx;
	}

	.psp-channel-label-wrap {
		display: flex;
		align-items: center;
		gap: 2rpx;
	}

	.icon-circle {
		width: 100rpx;
		height: 100rpx;
		border-radius: 50%;
		display: flex;
		justify-content: center;
		align-items: center;
		overflow: hidden;
		background-color: #fff;

		&.moments {
			background: linear-gradient(135deg, #FF9A9E 0%, #FECFEF 99%, #FECFEF 100%);
		}

		&.wechat {
			background-color: #07C160;
		}
	}

	.action-text {
		font-size: 24rpx;
		color: #666;
	}

	.psp-channel-tag {
		position: absolute;
		top: -8rpx;
		right: -10rpx;
		font-size: 18rpx;
		color: #fff;
		background-color: #FF4D4F;
		padding: 2rpx 8rpx;
		border-radius: 8rpx;
		z-index: 2;
	}

	/* 分页指示器 */
	.psp-dots {
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 12rpx;
		padding: 10rpx 0 16rpx;
		background-color: #fff;
	}

	.psp-dot {
		width: 14rpx;
		height: 14rpx;
		border-radius: 50%;
		background-color: #E0E0E0;

		&.active {
			background-color: #3576f5;
		}
	}

	/* 取消按钮 */

	.psp-cancel-line {
		height: 16rpx;
		background-color: #f7f8fa;
	}

	.psp-cancel-btn {
		height: 96rpx;
		display: flex;
		align-items: center;
		justify-content: center;

		text {
			font-size: 30rpx;
			color: #333;
		}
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

	/* ========== 微信小程序端：原生风格分享菜单 ========== */
	.mp-share-panel {
		background-color: #F2F3F5;
		border-radius: 24rpx 24rpx 0 0;
		padding-bottom: constant(safe-area-inset-bottom);
		padding-bottom: env(safe-area-inset-bottom);
	}

	.mp-share-title {
		text-align: center;
		font-size: 32rpx;
		font-weight: 500;
		color: #333;
		padding: 32rpx 0 24rpx;
	}

	/* 小程序端分享预览卡片：脱离 u-popup，fixed 定位在屏幕中间，纵向排列 */
	.mp-share-preview {
		position: fixed;
		left: 50%;
		top: 45%;
		transform: translate(-50%, -50%);
		z-index: 10076;
		width: 450rpx;
		display: flex;
		flex-direction: column;
		padding: 20rpx;
		background-color: #fff;
		border-radius: 20rpx;
		box-sizing: border-box;
		box-shadow: 0 12rpx 28rpx rgba(0, 0, 0, 0.12);
	}

	/* 主图固定 5:4（内容宽 410rpx → 高 328rpx） */
	.mp-share-preview-img {
		width: 100%;
		height: 328rpx;
		border-radius: 12rpx;
		background-color: #f0f0f0;
		margin-top: 20rpx;
		flex-shrink: 0;
		overflow: hidden;
	}

	.mp-share-preview-app {
		display: flex;
		align-items: center;
		margin-bottom: 12rpx;
	}

	.mp-share-preview-logo {
		flex-shrink: 0;
		margin-right: 10rpx;
	}

	.mp-share-preview-app-name {
		font-size: 24rpx;
		color: #999;
	}

	.mp-share-preview-title {
		font-size: 28rpx;
		color: #333;
		font-weight: 500;
		line-height: 1.4;
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 2;
		line-clamp: 2;
		overflow: hidden;
	}

	.mp-share-scroll {
		width: 100%;
		white-space: nowrap;
		padding: 16rpx 20rpx 32rpx;
		box-sizing: border-box;
	}

	.mp-share-list {
		width: 100%;
		display: inline-flex;
		flex-direction: row;
	}

	.mp-share-icon-wrap{
		margin-bottom: 10rpx;
	}


	.mp-share-item {
		display: flex;
		flex-direction: column;
		align-items: center;
		width: 23%;
		margin-right: 16rpx;
		flex-shrink: 0;

		&:last-child {
			margin-right: 20rpx;
		}
	}

</style>
