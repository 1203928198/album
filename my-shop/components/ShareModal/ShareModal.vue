<template>
	<view>
		<u-popup v-model="show" mode="center" border-radius="24" width="600" :mask-close-able="true">
			<view v-if="show" class="share-modal-container">
				<!-- Close Icon -->
				<!-- <view class="close-icon" @click="close">
				<u-icon name="close" color="#999" size="28"></u-icon>
			</view> -->

				<!-- Poster Mode -->
				<block v-if="showPoster">
					<view class="poster-container">
						<view class="share-poster-preview">
							<image class="share-poster-bg" src="https://qaw.wwyxc.xyz/api/files/images/public/55.jpg"
								mode="aspectFill"></image>
							<view class="share-poster-card">
								<!-- 上半部分：蓝色渐变背景 -->
								<view class="poster-card-top">
									<!-- 标题区域 -->
									<view class="poster-card-header">
										<text class="poster-card-title">我的相册·小程序码</text>
										<text class="poster-card-desc">长按即可进入，实时查款搜图</text>
										<text class="poster-card-desc">素材照片视频，批量下载发圈出货</text>
									</view>
									<!-- 头像 - 位于渐变和白色区域交界处 -->
									<view class="poster-card-avatar-wrap">
										<image v-if="safeUserInfo.userAvatar" :src="safeUserInfo.userAvatar"
											class="poster-card-avatar" mode="aspectFill"></image>
										<image v-else src="/static/logo.jpg" class="poster-card-avatar" mode="aspectFill"></image>
									</view>
								</view>

								<!-- 下半部分：白色背景 -->
								<view class="poster-card-bottom">
									<!-- 昵称 -->
									<text class="poster-card-nickname">{{ safeUserInfo.nickname || '店主' }}</text>

									<!-- 二维码区域 -->
									<view class="poster-card-qrcode-wrap">
										<image v-if="qrCodeUrl && !qrCodeLoading && !qrCodeError" :src="qrCodeUrl"
											class="poster-card-qrcode" mode="aspectFit" @load="handleQrCodeLoad"
											@error="handleQrCodeError"></image>
										<view v-else class="poster-card-qrcode-placeholder"
											@click="handleQrCodePlaceholderTap">
											<text>{{ qrCodePlaceholderText }}</text>
										</view>
									</view>

									<!-- 底部提示 -->
									<view class="poster-card-tip">
										<image class="poster-card-tip-icon"
											src="https://qaw.wwyxc.xyz/api/files/images/public/weixin.png"
											mode="aspectFit"></image>
										<text>长按识别小程序码</text>
									</view>
								</view>
							</view>
						</view>

						<!-- Save Button -->
						<view class="save-poster-btn" @click="handleSavePoster">
							保存到相册
						</view>
					</view>
				</block>

				<block v-else-if="!isEditing">
					<!-- Preview Card -->
					<view class="preview-card-wrapper">
						<view class="preview-card">
							<!-- Header/Title -->
							<view class="card-header">
								<text class="card-title">{{ displayTitle }}</text>
							</view>

							<!-- User Info -->
							<view class="card-user-row">
								<image v-if="safeUserInfo.userAvatar" :src="safeUserInfo.userAvatar"
									class="user-avatar" mode="aspectFill"></image>
								<image v-else src="/static/default-avatar.png" class="user-avatar" mode="aspectFill"></image>
								<view class="user-info">
									<view class="user-name-wrapper">
										<text class="user-name">{{ safeUserInfo.nickname || '店主' }}</text>
										<u-icon name="checkmark-circle-fill" color="#2b85e4" size="28"></u-icon>
										<text class="recommend-tag">向你分享好物</text>
									</view>
									<!-- <text class="recommend-text">向你分享好物</text> -->
								</view>
							</view>

							<!-- Custom Cover Mode：三图展示 -->
							<view v-if="customCoverImages.length > 0" class="custom-cover-wrapper custom-cover-three">
								<image v-for="(img, i) in customCoverImages" :key="i" :src="img" mode="aspectFill"
									class="custom-cover-img-item"></image>
								<view v-for="(item, phIdx) in (3 - customCoverImages.length)" :key="phIdx"
									class="custom-cover-placeholder"></view>
								<view class="go-btn-overlay" @click="goToShop">去逛逛</view>
							</view>

							<!-- Default Mode -->
							<block v-else>
								<!-- Stats & Action -->
								<view class="card-stats-row">
									<view class="stats-group">
										<view class="stat-item">
											<text class="stat-num">{{ safeStats.newCount || 0 }}</text>
											<text class="stat-label">总数</text>
										</view>
										<view class="stat-divider"></view>
										<view class="stat-item">
											<text class="stat-num">{{ safeStats.hotCount || 0 }}</text>
											<text class="stat-label">人气</text>
										</view>
									</view>
									<view class="go-btn" @click="goToShop">去逛逛</view>
								</view>

								<!-- Thumbnails -->
								<view class="card-thumbs" v-if="safeProducts.length > 0">
									<block v-for="(img, index) in previewThumbs" :key="index">
										<!-- 视频类型 -->
										<view v-if="isVideo(img)" class="thumb-video-wrapper">
											<video :src="img" class="thumb-video-player" :autoplay="false" :loop="true"
												:muted="true" :controls="false" :show-play-btn="false"
												:show-center-play-btn="false" object-fit="cover"></video>
											<view class="detail-play-btn"></view>
										</view>
										<!-- 图片类型 -->
										<image v-else :src="img" mode="aspectFill" class="thumb-image"></image>
									</block>
									<!-- 补齐占位 -->
									<view v-if="previewThumbs.length < 3"
										v-for="(item, phIdx) in (3 - previewThumbs.length)" :key="phIdx"
										class="thumb-placeholder"></view>
								</view>
								<view class="card-thumbs-empty" v-else>
									<view v-for="i in 3" :key="i" class="empty-thumb"></view>
								</view>
							</block>

							<!-- Customize Button -->
							<view class="customize-btn" @click="handleCustomize">
								<u-icon name="edit-pen" size="28" color="#3779F4"></u-icon>
								<text style="margin-left: 8rpx;">自定义封面和文案</text>
							</view>
						</view>
					</view>

					<!-- Action Grid -->
					<view class="action-grid">
						<view class="action-row">
							<!-- WeChat Share (Button) -->
							<!-- #ifdef MP-WEIXIN -->
							<button :open-type="shareOpenType" class="share-btn-reset action-item"
								@click="onShareClick" :data-title="displayTitle"
								:data-img="shareImageUrl">
								<view class="icon-circle wechat">
									<u-icon name="weixin-fill" color="#fff" size="44"></u-icon>
								</view>
								<text class="action-text">分享到好友</text>
							</button>
							<!-- #endif -->
							<!-- #ifndef MP-WEIXIN -->
							<view class="action-item" @click="onShareClick">
								<view class="icon-circle wechat">
									<u-icon name="weixin-fill" color="#fff" size="44"></u-icon>
								</view>
								<text class="action-text">分享到好友</text>
							</view>
							<!-- #endif -->

							<!-- Poster Share -->
							<view class="action-item" @click="handlePoster">
								<view class="icon-circle poster">
									<u-icon name="photo" color="#fff" size="40"></u-icon>
								</view>
								<text class="action-text">朋友圈海报</text>
							</view>

							<!-- Copy Link -->
							<view class="action-item" @click="handleCopyLink">
								<view class="icon-circle link">
									<u-icon name="attach" color="#333" size="40"></u-icon>
								</view>
								<text class="action-text">复制链接</text>
							</view>
						</view>
					</view>

					<!-- Cancel Button -->
					<view class="cancel-bar" @click="close">
						<text>取消</text>
					</view>
				</block>

				<!-- Edit Mode -->
				<block v-else>
					<view class="edit-header">
						<text class="edit-title">自定义分享内容</text>
					</view>
					<view class="edit-content">
						<view class="edit-section">
							<text class="section-label">分享文案</text>
							<view class="input-wrapper">
								<view class="textarea-scroll-container">
								            <textarea
								                v-model="customTitle"
								                class="custom-textarea"
								                placeholder="请输入分享文案"
												maxlength="-1"
								            ></textarea>
								        </view>
										<!-- 微信有默认140的限制，所以设置maxlength="-1"  -->
								        <view class="char-count-wrapper">
								            <text class="char-count">{{ customTitle.length }} 字</text>
								        </view>
								<!-- <u-input v-model="customTitle" type="textarea" :height="100" :auto-height="true"
									placeholder="请输入分享文案" maxlength="50" /> -->
							</view>
						</view>
						<view class="edit-section">
							<text class="section-label">分享封面</text>
							<text class="section-hint">最多上传3张图片</text>
							<view class="cover-uploader-row">
								<view v-for="(img, idx) in 3" :key="idx" class="cover-slot"
									@click="chooseCoverAtIndex(idx)">
									<image v-if="customCoverImages[idx]" :src="customCoverImages[idx]" mode="aspectFill"
										class="uploaded-cover-small"></image>
									<view v-else class="upload-placeholder-small">
										<u-icon name="plus" size="32" color="#999"></u-icon>
										<text class="upload-text-small">上传</text>
									</view>
									<view v-if="customCoverImages[idx]" class="remove-cover-btn-small"
										@click.stop="removeCoverAtIndex(idx)">
										<u-icon name="close-circle-fill" size="28" color="#FF4D4F"></u-icon>
									</view>
								</view>
							</view>
						</view>
					</view>
					<view class="edit-actions">
						<u-button class="action-btn cancel" :custom-style="{ width: '30%' }"
							@click="handleCancelCustomize">取消</u-button>
						<view class="reset-btn" @click="handleResetCustomize">恢复默认</view>
						<u-button class="action-btn save" type="primary" :custom-style="{ width: '30%' }"
							@click="handleSaveCustomize">保存</u-button>
					</view>
				</block>
			</view>
		</u-popup>
		<!-- canvas 放置在 popup 外部，确保未打开弹窗时也能预生成分享封面图（供右上角小程序原生分享菜单使用） -->
		<canvas canvas-id="shareCardCanvas" class="share-card-canvas"
			:style="{ width: shareCardCanvasWidth + 'px', height: shareCardCanvasHeight + 'px' }"></canvas>
		<canvas canvas-id="shareModalPosterCanvas" class="poster-canvas"></canvas>
	</view>
</template>

<script>
import baseURL, { uploadUrl } from '@/utils/BaseUrl';
import { appendFxUserId, shareMiniProgramToWeChatFriend } from '@/utils/shareUtil.js';
import { buildShareShopUrl } from '@/utils/shareShopSession.js';
import { buildShareCover as drawShareCover, DEFAULT_WIDTH, DEFAULT_HEIGHT } from '@/utils/shareCover.js';
// 分享封面生成失败后的冷却时间：同一套素材（同 key）在冷却期内不再重试。
// 页面 onShow（如从店铺页返回动态页）和 products/stats 变化都会触发 silent 预生成，
const SHARE_CARD_FAIL_RETRY_MS = 5 * 60 * 1000;
// 访问地址协议口径（展示默认 http / 复制按实际可用协议）
import { formatShopAddressForCopy } from '@/utils/shopAddress.js';
export default {
	name: 'ShareModal',
	props: {
		userInfo: {
			type: Object,
			default: () => ({})
		},
		stats: {
			type: Object,
			default: () => ({
				newCount: 0,
				hotCount: 0
			})
		},
		products: {
			type: Array,
			default: () => []
		},
		shopLink: {
			type: String,
			default: ''
		},
		fromShare: {
			type: Boolean,
			default: false
		}
	},
	data() {
		return {
			show: false,
			isEditing: false,
			showPoster: false,
			defaultTitle: '来逛逛我的相册，肯定有你喜欢的宝贝！看上联系我~',
			customTitle: '',
			customCoverImages: [], // 最多3张分享封面
			generatedQrCode: '',
			shareCardImage: '',
			shareCardGenerating: false,
			shareCardRenderTimer: null,
			shareCardLastKey: '',
			shareCardFailedKey: '', // 上次生成失败时对应的素材 key
			shareCardFailedAt: 0, // 上次生成失败的时间戳，用于失败冷却
			// - canvas 节点尺寸必须显式绑定 px（与 utils/shareCover.js 的 DEFAULT_WIDTH/HEIGHT 保持一致），
			//   仅靠在 CSS 里写死 px 在真机组件作用域下不可靠，会导致 canvasToTempFilePath 导出空白/失败
			shareCardCanvasWidth: DEFAULT_WIDTH,
			shareCardCanvasHeight: DEFAULT_HEIGHT,
			posterImage: '',
			posterGenerating: false,
			posterLastKey: '',
			qrCodeLoading: false,
			qrCodeError: false,
			// 需求11.1-21：链接店铺（fromShare）场景拿不到"店主店铺码"时的明确空态标记。
			// 没有它时模板会永久停在"生成中..."（generatedQrCode 为空 + loading/error 均为 false）。
			qrCodeUnavailable: false,
			qrCodeRetryCount: 0,
			qrCodeRawPath: ''
		}
	},
	watch: {
		show(val) {
			if (val && !this.customTitle) {
				this.customTitle = this.defaultTitle;
			}
			if (!val) {
				// Reset modes when closed
				this.isEditing = false;
				this.showPoster = false;
				// 注意：不清空 shareCardImage / shareCardLastKey，保留预生成的分享封面图，
				// 以便右上角小程序原生分享菜单（onShareAppMessage 默认分支）能直接复用同一张图。
				this.posterImage = '';
				this.posterLastKey = '';
				if (this.shareCardRenderTimer) {
					clearTimeout(this.shareCardRenderTimer);
					this.shareCardRenderTimer = null;
				}
				this.qrCodeLoading = false;
				this.qrCodeError = false;
				this.qrCodeUnavailable = false;
				this.qrCodeRetryCount = 0;
				this.qrCodeRawPath = '';
			} else {
				this.$nextTick(() => {
					this.generateShareCardImage();
				});
			}
		},
		customCoverImages: {
			handler() {
				if (this.show && !this.showPoster) {
					this.scheduleGenerateShareCardImage();
				} else if (!this.show) {
					this.scheduleGenerateShareCardImage({ silent: true });
				}
			},
			deep: true
		},
		products: {
			handler() {
				if (this.show && !this.showPoster) {
					this.scheduleGenerateShareCardImage();
				} else if (!this.show) {
					this.scheduleGenerateShareCardImage({ silent: true });
				}
			},
			deep: true
		},
		stats: {
			handler() {
				if (this.show && !this.showPoster) {
					this.scheduleGenerateShareCardImage();
				} else if (!this.show) {
					this.scheduleGenerateShareCardImage({ silent: true });
				}
			},
			deep: true
		},
		userInfo: {
			handler() {
				// 需求11.1-21：链接店铺场景下店主码是随公开店铺接口（GET /public/shop/{shopLink} →
				// PublicShopHomeDTO.shopQrCode）异步到达的，可能晚于用户点开"朋友圈海报"。
				// 若海报当时已落在"暂无法生成二维码"空态，码到达后就再解析一次，
				// 避免用户只能干看着空态（本身已经拿到码却没有渲染）。
				if (this.showPoster && this.fromShare && this.qrCodeUnavailable) {
					this.generateQrCode(true);
				}
				if (this.show && !this.showPoster) {
					this.scheduleGenerateShareCardImage();
				} else if (!this.show) {
					this.scheduleGenerateShareCardImage({ silent: true });
				}
			},
			deep: true
		}
	},
	computed: {
		// 防御性处理：确保 props 类型正确，避免渲染层崩溃
		safeStats() {
			const s = this.stats;
			return (s && typeof s === 'object' && !Array.isArray(s)) ? s : { newCount: 0, hotCount: 0 };
		},
		safeProducts() {
			return Array.isArray(this.products) ? this.products : [];
		},
		safeUserInfo() {
			const u = this.userInfo;
			return (u && typeof u === 'object' && !Array.isArray(u)) ? u : {};
		},
		effectiveShopLink() {
			const propLink = this.shopLink == null ? '' : String(this.shopLink).trim();
			if (propLink) return propLink;
			return this.userInfo && this.userInfo.shopLink ? String(this.userInfo.shopLink).trim() : '';
		},
		displayTitle() {
			return this.customTitle || this.defaultTitle;
		},
		previewThumbs() {
			if (!this.safeProducts.length) return [];
			const items = this.safeProducts.slice(0, 3);
			while (items.length < 3) items.push('');
			return items;
		},
		shareOpenType() {
			return 'share';
		},
		shareImageUrl() {
			// 优先使用 Canvas 生成的拼图（含自定义三图合成）
			if (this.shareCardImage) return this.shareCardImage;
			if (this.customCoverImages.length > 0) return this.customCoverImages[0];
			// 兜底
			if (this.safeProducts.length > 0) return this.safeProducts[0];
			return this.safeUserInfo.userAvatar || '';
		},
		qrCodeUrl() {
			// generatedQrCode 已经 normalize 过，直接使用；其他来源才需要 normalize
			if (this.generatedQrCode) {
				return this.generatedQrCode;
			}
			const raw = (this.userInfo && (this.userInfo.shopQrCode || this.userInfo.shop_qr_code)) || '';
			const normalized = this.normalizeFileUrl(raw);
			if (this.showPoster && !normalized) return '';
			return normalized || 'https://api.qrserver.com/v1/create-qr-code/?size=150x150&data=https://myshop.com';
		},
		// 需求11.1-21：二维码占位区的文案（三态：失败可重试 / 明确空态 / 生成中）
		qrCodePlaceholderText() {
			if (this.qrCodeError) return '加载失败，点击重试';
			if (this.qrCodeUnavailable) return '暂无法生成二维码';
			return '生成中...';
		},
		// 需求11.1-21：链接店铺场景缺少二维码时的完整说明（点击占位区 / 点保存时提示）
		qrCodeUnavailableHint() {
			return '暂无法生成二维码，请在微信小程序内打开店铺后获取';
		}
	},
	mounted() {
		// 组件挂载后尝试一次离屏预生成，确保右上角小程序原生分享菜单首次触发时即可拿到分享封面图
		// 若此时父组件传入的 props 还未就绪（如 userInfo / products 还在加载），watcher 也会在 props 更新后再次自动触发
		this.$nextTick(() => {
			this.scheduleGenerateShareCardImage({ silent: true });
		});
	},
	methods: {
		normalizeFileUrl(v) {
			if (!v) return '';
			const raw = String(v).trim();
			if (!raw) return '';
			if (raw.startsWith('data:image/')) return raw;
			const toHttps = (u) => {
				let out = String(u || '').trim();
				out = out.replace(/^http:\/\//i, 'https://');
				out = out.replace(/^(https:\/\/[^\/:]+):8000(\/|$)/i, '$1$2');
				return out;
			};
			if (/^https?:\/\//i.test(raw)) return toHttps(raw);
			if (raw.startsWith('/static/')) return raw;
			let path = raw;
			path = path.replace(/^\/api\/files\/?/i, '');
			path = path.replace(/^api\/files\/?/i, '');
			path = path.replace(/^\/files\/?/i, '');
			path = path.replace(/^files\/?/i, '');
			path = path.replace(/^\/uploads\/?/i, '');
			path = path.replace(/^uploads\/?/i, '');
			path = path.replace(/^\/+/, '');
			const baseRaw = String(uploadUrl || '').endsWith('/') ? String(uploadUrl || '') : `${String(uploadUrl || '')}/`;
			return `${baseRaw}${path}`;
		},
		handleQrCodeLoad() {
			this.qrCodeLoading = false;
			this.qrCodeError = false;
		},
		handleQrCodeError() {
			this.qrCodeLoading = false;
			this.qrCodeError = true;
			if (this.qrCodeRetryCount >= 1) return;
			this.qrCodeRetryCount += 1;
			setTimeout(() => {
				this.generateQrCode(true);
			}, 400);
		},
		// 需求11.1-21：占位区点击 —— 失败可重试；链接店铺无码时给出明确说明（不再无声停在"生成中"）
		handleQrCodePlaceholderTap() {
			if (this.qrCodeError) {
				this.generateQrCode(true);
				return;
			}
			if (this.qrCodeUnavailable) {
				uni.showToast({
					title: this.qrCodeUnavailableHint,
					icon: 'none',
					duration: 3000
				});
			}
		},
		getRpxToPx(rpx) {
			const sys = uni.getSystemInfoSync();
			return Math.round((Number(rpx) * sys.screenWidth) / 750);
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
		getShareCardRenderKey() {
			const avatar = (this.userInfo && this.userInfo.userAvatar) || '';
			const nickname = (this.userInfo && this.userInfo.nickname) || '';
			const coverImgs = (this.customCoverImages || []).join('|');
			const newCount = this.safeStats.newCount || 0;
			const hotCount = this.safeStats.hotCount || 0;
			const imgs = this.safeProducts.slice(0, 6).join('|');
			return [avatar, nickname, coverImgs, newCount, hotCount, imgs].join('||');
		},
		// - 小程序本地临时文件（wxfile://、http://tmp/）不能走远程 URL 归一化，否则 canvas 无法加载
		normalizeShareCoverUrl(url) {
			if (!url) return '';
			const raw = String(url).trim();
			if (!raw) return '';
			if (/^(wxfile:|blob:|data:image\/|https?:\/\/tmp\/)/i.test(raw)) return raw;
			// - 自定义封面来自 chooseImage，保留本地临时路径直接绘制
			if (raw.startsWith('file://')) return raw;
			return this.normalizeFileUrl(raw) || raw;
		},
		getPosterRenderKey() {
			const avatar = (this.userInfo && this.userInfo.userAvatar) || '';
			const nickname = (this.userInfo && this.userInfo.nickname) || '';
			const qr = this.qrCodeUrl || '';
			return [avatar, nickname, qr].join('||');
		},
		scheduleGenerateShareCardImage(options = {}) {
			// #ifdef H5
			return;
			// #endif
			const { silent = false } = options;
			if (this.shareCardRenderTimer) clearTimeout(this.shareCardRenderTimer);
			this.shareCardRenderTimer = setTimeout(() => {
				this.shareCardRenderTimer = null;
				this.generateShareCardImage(false, { silent });
			}, 120);
		},
		drawRoundedRect(ctx, x, y, w, h, r) {
			const radius = Math.min(r, w / 2, h / 2);
			ctx.beginPath();
			ctx.moveTo(x + radius, y);
			ctx.lineTo(x + w - radius, y);
			ctx.arc(x + w - radius, y + radius, radius, -Math.PI / 2, 0);
			ctx.lineTo(x + w, y + h - radius);
			ctx.arc(x + w - radius, y + h - radius, radius, 0, Math.PI / 2);
			ctx.lineTo(x + radius, y + h);
			ctx.arc(x + radius, y + h - radius, radius, Math.PI / 2, Math.PI);
			ctx.lineTo(x, y + radius);
			ctx.arc(x + radius, y + radius, radius, Math.PI, Math.PI * 1.5);
			ctx.closePath();
		},
		splitTextToLines(ctx, text, maxWidth, maxLines) {
			const safeText = (text || '').toString();
			if (!safeText) return [];
			const hasMeasure = typeof ctx.measureText === 'function';
			const lines = [];
			let current = '';
			let truncated = false;
			for (let i = 0; i < safeText.length; i++) {
				const ch = safeText[i];
				const next = current + ch;
				const nextWidth = hasMeasure ? ctx.measureText(next).width : next.length * 14;
				if (nextWidth > maxWidth && current) {
					lines.push(current);
					current = ch;
					if (lines.length >= maxLines) {
						truncated = true;
						break;
					}
				} else {
					current = next;
				}
			}
			if (!truncated && lines.length < maxLines && current) lines.push(current);
			if (truncated && lines.length === maxLines) {
				const lastIdx = maxLines - 1;
				let last = lines[lastIdx];
				const ellipsis = '...';
				while (last && (hasMeasure ? ctx.measureText(last + ellipsis).width : (last.length + 3) * 14) > maxWidth) {
					last = last.slice(0, -1);
				}
				lines[lastIdx] = last ? (last + ellipsis) : ellipsis;
			}
			return lines;
		},
                async generateShareCardImage(fromUserClick = false, options = {}) {
			// #ifdef H5
			return '';
			// #endif
                        const { silent = false, force = false } = options;
			// silent 模式（预生成）不受 show / showPoster 限制；常规模式保持原有门控
			if (!silent && (!this.show || this.showPoster)) return '';
			const key = this.getShareCardRenderKey();
                        if (!force && key && key === this.shareCardLastKey && this.shareCardImage) return this.shareCardImage;
			// 失败冷却只作用于后台预生成（silent）：页面 onShow、列表刷新都会触发一次，
			if (silent && !force && key && key === this.shareCardFailedKey
				&& Date.now() - this.shareCardFailedAt < SHARE_CARD_FAIL_RETRY_MS) {
				return '';
			}
			if (this.shareCardGenerating) {
				if (this._shareCardPromise && this._shareCardKey === key) return this._shareCardPromise;
				if (this._shareCardPromise) return this._shareCardPromise.then(() => this.generateShareCardImage(fromUserClick, options));
				return '';
			}

			this.shareCardGenerating = true;
			this._shareCardKey = key;
			const generation = (async () => {
				try {
					const customImgs = (this.customCoverImages || []).filter(Boolean);
					const productImgs = this.safeProducts.slice(0, 6).filter(Boolean)
						.map(url => this.normalizeShareCoverUrl(url))
						.filter(Boolean);
					const urls = customImgs.length ? customImgs.map(url => this.normalizeShareCoverUrl(url)) : productImgs;
					console.log('[shareCard] generate', { customImgs: customImgs.length, productImgs, urls });
					const avatarRaw = (this.safeUserInfo && this.safeUserInfo.userAvatar) || '/static/default-avatar.png';
					const tempFilePath = await drawShareCover({
						canvasId: 'shareCardCanvas',
						scope: this,
						urls,
						avatar: this.normalizeShareCoverUrl(avatarRaw),
						nickname: (this.safeUserInfo && this.safeUserInfo.nickname) || '店主',
						stats: [
							{ label: '总数', value: this.safeStats.newCount || 0 },
							{ label: '人气', value: this.safeStats.hotCount || 0 }
						]
					});
					console.log('[shareCard] result', { tempFilePath, lastKey: this.shareCardLastKey });
					this.shareCardImage = tempFilePath;
					this.shareCardLastKey = key;
					if (tempFilePath) {
						this.shareCardFailedKey = '';
						this.shareCardFailedAt = 0;
					} else {
						// 素材全部下载失败时 drawShareCover 返回空串（不抛错），同样计入冷却
						this.shareCardFailedKey = key;
						this.shareCardFailedAt = Date.now();
					}
					return tempFilePath;
				} catch (e) {
					console.error('生成分享封面失败', e);
					this.shareCardFailedKey = key;
					this.shareCardFailedAt = Date.now();
					if (fromUserClick) {
						uni.showToast({
							title: '封面生成失败，请稍后重试',
							icon: 'none'
						});
					}
					return '';
				}
			})();
			this._shareCardPromise = generation;
			try {
				return await generation;
			} finally {
				if (this._shareCardPromise === generation) {
					this.shareCardGenerating = false;
					this._shareCardPromise = null;
					this._shareCardKey = '';
				}
			}
		},
		// 外部可调用：在不打开弹窗的情况下预生成分享封面图，供右上角小程序原生分享菜单复用
                prepareShareCardImage(options = {}) {
                        return this.generateShareCardImage(false, {
                                silent: true,
                                force: options.force === true
                        });
		},
		convertDataUrlToFilePath(dataUrl) {
			const raw = String(dataUrl || '').trim();
			const match = raw.match(/^data:image\/([a-zA-Z0-9+]+);base64,(.*)$/);
			if (!match) return Promise.resolve('');
			const ext = (match[1] || 'png').replace('jpeg', 'jpg');
			const base64Data = match[2] || '';
			if (!base64Data) return Promise.resolve('');
			if (typeof wx === 'undefined' || !wx.getFileSystemManager || !wx.env || !wx.env.USER_DATA_PATH) return Promise.resolve('');
			const fsm = wx.getFileSystemManager();
			const filePath = `${wx.env.USER_DATA_PATH}/poster_${Date.now()}.${ext}`;
			return new Promise((resolve, reject) => {
				fsm.writeFile({
					filePath,
					data: base64Data,
					encoding: 'base64',
					success: () => resolve(filePath),
					fail: reject
				});
			});
		},
		async drawPosterToCanvas() {
			const canvasId = 'shareModalPosterCanvas';
			const canvasWidth = this.getRpxToPx(750);
			const canvasHeight = this.getRpxToPx(1200);

			const ctx = uni.createCanvasContext(canvasId, this);

			// --- 核心参数 ---
			const cardW = this.getRpxToPx(600);
			const cardH = this.getRpxToPx(980);
			const blueH = this.getRpxToPx(300);
			const radius = this.getRpxToPx(24);
			const cardX = (canvasWidth - cardW) / 2;
			const cardY = (canvasHeight - cardH) / 2;
			const textCenterX = canvasWidth / 2;

			// 1. 画背景图 (全屏覆盖，彻底消除白边)
			try {
				const bgInfo = await this.getImageInfo('https://qaw.wwyxc.xyz/api/files/images/public/55.jpg');
				// 将背景图拉伸或裁剪至铺满整个 750x1200 的画布
				ctx.drawImage(bgInfo.path, 0, 0, canvasWidth, canvasHeight);
			} catch (e) {
				ctx.setFillStyle('#f5f6fa');
				ctx.fillRect(0, 0, canvasWidth, canvasHeight);
			}

			// 2. 画卡片白底与投影
			ctx.save();
			ctx.setShadow(0, this.getRpxToPx(10), this.getRpxToPx(40), 'rgba(0,0,0,0.2)');
			ctx.setFillStyle('#ffffff');
			this.drawRoundedRect(ctx, cardX, cardY, cardW, cardH, radius);
			ctx.fill();
			ctx.restore();

			// 3. 画顶部蓝色渐变区域
			ctx.save();
			const gradient = ctx.createLinearGradient(cardX, cardY, cardX, cardY + blueH);
			gradient.addColorStop(0, '#1A73E8');
			gradient.addColorStop(1, '#87CEEB');
			ctx.setFillStyle(gradient);

			ctx.beginPath();
			ctx.moveTo(cardX + radius, cardY);
			ctx.lineTo(cardX + cardW - radius, cardY);
			ctx.arc(cardX + cardW - radius, cardY + radius, radius, -Math.PI / 2, 0);
			ctx.lineTo(cardX + cardW, cardY + blueH);
			ctx.lineTo(cardX, cardY + blueH);
			ctx.lineTo(cardX, cardY + radius);
			ctx.arc(cardX + radius, cardY + radius, radius, Math.PI, Math.PI * 1.5);
			ctx.closePath();
			ctx.fill();
			ctx.restore();

			// 4. 画白色波浪弧度
			ctx.save();
			ctx.setFillStyle('#ffffff');
			ctx.beginPath();
			ctx.moveTo(cardX, cardY + blueH);
			const arcControlY = cardY + blueH - this.getRpxToPx(45);
			ctx.quadraticCurveTo(textCenterX, arcControlY, cardX + cardW, cardY + blueH);
			ctx.lineTo(cardX + cardW, cardY + blueH + this.getRpxToPx(100));
			ctx.lineTo(cardX, cardY + blueH + this.getRpxToPx(100));
			ctx.closePath();
			ctx.fill();
			ctx.restore();

			// 5. 绘制顶部白色文字
			ctx.setFillStyle('#ffffff');
			ctx.setTextAlign('center');
			ctx.setFontSize(this.getRpxToPx(36));
			ctx.fillText('我的相册·小程序码', textCenterX, cardY + this.getRpxToPx(85));
			ctx.setFontSize(this.getRpxToPx(24));
			ctx.fillText('长按即可进入，实时查款搜图', textCenterX, cardY + this.getRpxToPx(145));
			ctx.fillText('素材照片视频，批量下载发圈出货', textCenterX, cardY + this.getRpxToPx(195));

			// 6. 绘制头像
			const avatarSize = this.getRpxToPx(100);
			const avatarY = cardY + blueH - this.getRpxToPx(15);
			const avatarDrawX = textCenterX - avatarSize / 2;
			const avatarDrawY = avatarY - avatarSize / 2;

			try {
				const avatarSrcRaw = (this.userInfo && this.userInfo.userAvatar) || '/static/default-avatar.png';
				const avatarSrc = this.normalizeFileUrl(avatarSrcRaw) || avatarSrcRaw;
				const avatarInfo = await this.getImageInfo(avatarSrc);
				ctx.save();
				ctx.beginPath();
				ctx.arc(textCenterX, avatarY, avatarSize / 2, 0, Math.PI * 2);
				ctx.clip();
				ctx.drawImage(avatarInfo.path, avatarDrawX, avatarDrawY, avatarSize, avatarSize);
				ctx.restore();
				// 头像白边
				ctx.beginPath();
				ctx.arc(textCenterX, avatarY, avatarSize / 2 + this.getRpxToPx(3), 0, Math.PI * 2);
				ctx.setStrokeStyle('#ffffff');
				ctx.setLineWidth(this.getRpxToPx(4));
				ctx.stroke();
			} catch (e) {
				ctx.setFillStyle('#f0f0f0');
				ctx.beginPath();
				ctx.arc(textCenterX, avatarY, avatarSize / 2, 0, Math.PI * 2);
				ctx.fill();
			}

			// 7. 绘制店主昵称
			ctx.setFillStyle('#333333');
			ctx.setFontSize(this.getRpxToPx(30));
			ctx.fillText(this.userInfo.nickname || '店主', textCenterX, avatarY + avatarSize / 2 + this.getRpxToPx(50));

			// 8. 绘制二维码
			const qrcodeSize = this.getRpxToPx(360);
			const qrcodeX = (canvasWidth - qrcodeSize) / 2;
			const qrcodeY = avatarY + avatarSize / 2 + this.getRpxToPx(90);

			if (this.qrCodeUrl) {
				let qrSrc = this.qrCodeUrl;
				if (String(qrSrc || '').startsWith('data:image/')) {
					const filePath = await this.convertDataUrlToFilePath(qrSrc);
					if (filePath) qrSrc = filePath;
				}
				try {
					const qrInfo = await this.getImageInfo(qrSrc);
					ctx.drawImage(qrInfo.path, qrcodeX, qrcodeY, qrcodeSize, qrcodeSize);
				} catch (e) {
					ctx.setFillStyle('#f5f5f5');
					ctx.fillRect(qrcodeX, qrcodeY, qrcodeSize, qrcodeSize);
				}
			}

			// 9. 底部提示语与微信小图标 (居中对齐逻辑)
			const tipText = '长按识别小程序码';
			ctx.setFontSize(this.getRpxToPx(28));
			const textWidth = ctx.measureText(tipText).width;
			const iconSize = this.getRpxToPx(42);
			const iconGap = this.getRpxToPx(12);
			const totalFooterWidth = iconSize + iconGap + textWidth;

			const footerStartX = textCenterX - totalFooterWidth / 2;
			const footerY = cardY + cardH - this.getRpxToPx(65);

			try {
				const wxIconInfo = await this.getImageInfo('https://qaw.wwyxc.xyz/api/files/qrcode/image/weixin.png');
				ctx.drawImage(wxIconInfo.path, footerStartX, footerY, iconSize, iconSize);
			} catch (e) {
				console.error("微信图标加载失败", e);
			}

			ctx.setFillStyle('#333333');
			ctx.setTextAlign('left'); // 这里临时改左对齐以配合图标
			ctx.fillText(tipText, footerStartX + iconSize + iconGap, footerY + iconSize - this.getRpxToPx(8));

			// 最终导出
			return new Promise((resolve) => {
				setTimeout(() => {
					ctx.draw(false, () => resolve({ canvasWidth, canvasHeight }));
				}, 350);
			});
		},
		async generatePosterImage() {
			if (!this.show || !this.showPoster) throw new Error('poster_not_open');
			if (this.posterGenerating) return this.posterImage;
			const key = this.getPosterRenderKey();
			if (key && key === this.posterLastKey && this.posterImage) return this.posterImage;
			this.posterGenerating = true;
			try {
				const { canvasWidth, canvasHeight } = await this.drawPosterToCanvas();
				const tempFilePath = await new Promise((resolve, reject) => {
					uni.canvasToTempFilePath({
						canvasId: 'shareModalPosterCanvas',
						width: canvasWidth,
						height: canvasHeight,
						destWidth: canvasWidth,
						destHeight: canvasHeight,
						success: (res) => resolve(res.tempFilePath),
						fail: reject
					}, this);
				});
				this.posterImage = tempFilePath;
				this.posterLastKey = key;
				return tempFilePath;
			} finally {
				this.posterGenerating = false;
			}
		},
		open() {
			this.show = true;
			this.isEditing = false;
			this.showPoster = false;
			console.log('this.products', this.products)
			this.$nextTick(() => {
				this.generateShareCardImage();
			});
		},
		openPoster() {
			this.show = true;
			this.isEditing = false;
			this.showPoster = true;
			this.generateQrCode();
		},
		close() {
			this.show = false;
		},
		onShareClick() {
			// #ifdef APP-PLUS || APP
			this.handleAppShareToFriend();
			return;
			// #endif
			// #ifdef H5
			this.handleCopyLink();
			return;
			// #endif
			this.$emit('share-click');
		},
		handleAppShareToFriend() {
			const userId = (this.safeUserInfo && this.safeUserInfo.userId) || uni.getStorageSync('id') || '';
			const path = userId
				? appendFxUserId(buildShareShopUrl('/subpages/user/user', {
					userId,
					shopLink: this.effectiveShopLink
				}))
				: appendFxUserId('/pages/index/index');
			shareMiniProgramToWeChatFriend({
				title: this.displayTitle,
				summary: this.displayTitle,
				imageUrl: this.shareImageUrl || '/static/logo.jpg',
				path
			}).catch(() => {});
		},
		goToShop() {
			if (this.fromShare && this.effectiveShopLink) {
				uni.navigateTo({
					url: buildShareShopUrl('/subpages/user/user', {
						userId: (this.userInfo && this.userInfo.userId) || '',
						shopLink: this.effectiveShopLink
					})
				});
				this.close();
				return;
			}
			if (this.userInfo && this.userInfo.userId) {
				uni.navigateTo({
					url: `/subpages/user/user?userId=${this.userInfo.userId}`
				});
				this.close();
			}
		},
		async handleCopyLink() {
			uni.showLoading({
				title: '生成链接中...'
			});
			try {
				const shopLink = this.effectiveShopLink;
				// #ifdef H5
				if (shopLink) {
					const sharePath = buildShareShopUrl('/subpages/user/user', {
						userId: this.userInfo && this.userInfo.userId ? this.userInfo.userId : '',
						shopLink
					});
					// 甲方口径（2026-09-22）：展示默认 http，但**复制/跳转按实际可用协议**
					// —— H5 用当前页面协议（页面能打开即该协议可用），避免"页面是 https 却复制出
					// http 链接"导致粘给客户后打不开；页面本身是 http（或取不到协议）时就是 http。
					// 口径集中在 utils/shopAddress.js。
					const shareUrl = formatShopAddressForCopy(
						`${window.location.origin}/#${appendFxUserId(sharePath)}`,
						'http'
					);
					uni.hideLoading();
					uni.setClipboardData({
						data: shareUrl,
						success: () => {
							uni.showToast({
								title: '链接已复制',
								icon: 'success'
							});
						}
					});
					return;
				}
				// #endif
				const res = await this.$post('/shop/generate-short-link', {});
				uni.hideLoading();
				if (res && res.code === 200) {
					let shortLink = res.data;
					shortLink = shortLink.replace('这家店超火你也来看看', '这家店火到不行你也赶紧来瞅瞅');
					uni.setClipboardData({
						data: shortLink,
						success: () => {
							uni.showToast({
								title: '链接已复制',
								icon: 'success'
							});
						}
					});
				} else {
					uni.showToast({
						title: '生成链接失败',
						icon: 'none'
					});
				}
			} catch (e) {
				uni.hideLoading();
				console.error('生成链接失败', e);
				uni.showToast({
					title: '生成链接失败',
					icon: 'none'
				});
			}
		},
		handleCustomize() {
			this.isEditing = true;
		},
		handleSaveCustomize() {
			this.isEditing = false;
		},
		isVideo(url) {
			if (!url) return false;
			const str = String(url).toLowerCase();
			return str.includes('.mp4') || str.includes('.mov') || str.includes('.webm') || str.includes('video');
		},
		handleCancelCustomize() {
			this.isEditing = false;
			// Optional: revert changes
		},
		handleResetCustomize() {
			this.customTitle = this.defaultTitle;
			this.customCoverImages = [];
			uni.showToast({
				title: '已恢复默认内容',
				icon: 'none'
			});
		},
		handlePoster() {
			this.showPoster = true;
			this.qrCodeRetryCount = 0;
			this.qrCodeError = false;
			this.generateQrCode(true);
		},
		getSetting() {
			return new Promise((resolve) => {
				uni.getSetting({
					success: resolve,
					fail: () => resolve(null)
				});
			});
		},
		authorizeWritePhotosAlbum() {
			return new Promise((resolve, reject) => {
				uni.authorize({
					scope: 'scope.writePhotosAlbum',
					success: resolve,
					fail: reject
				});
			});
		},
		openSetting() {
			return new Promise((resolve, reject) => {
				uni.openSetting({
					success: resolve,
					fail: reject
				});
			});
		},
		async ensureAlbumPermission() {
			const setting = await this.getSetting();
			const current = setting && setting.authSetting ? setting.authSetting['scope.writePhotosAlbum'] : undefined;
			if (current === true) return true;
			try {
				await this.authorizeWritePhotosAlbum();
				return true;
			} catch (e) {
				const modalRes = await new Promise((resolve) => {
					uni.showModal({
						title: '需要相册权限',
						content: '请允许保存图片到相册',
						confirmText: '去设置',
						cancelText: '取消',
						success: resolve,
						fail: () => resolve(null)
					});
				});
				if (!modalRes || !modalRes.confirm) return false;
				try {
					await this.openSetting();
				} catch (err) { }
				const setting2 = await this.getSetting();
				return !!(setting2 && setting2.authSetting && setting2.authSetting['scope.writePhotosAlbum']);
			}
		},
		saveImageToAlbum(filePath) {
			return new Promise((resolve, reject) => {
				uni.saveImageToPhotosAlbum({
					filePath,
					success: resolve,
					fail: reject
				});
			});
		},
		async handleSavePoster() {
			if (this.qrCodeLoading) {
				uni.showToast({
					title: '二维码生成中...',
					icon: 'none'
				});
				return;
			}
			if (this.qrCodeError || !this.qrCodeUrl) {
				uni.showToast({
					title: this.qrCodeUnavailable ? this.qrCodeUnavailableHint : '二维码加载失败，请重试',
					icon: 'none',
					duration: this.qrCodeUnavailable ? 3000 : 1500
				});
				return;
			}
			uni.showLoading({
				title: '海报生成中...'
			});
			try {
				const tempFilePath = await this.generatePosterImage();
				const allowed = await this.ensureAlbumPermission();
				if (!allowed) {
					uni.showToast({
						title: '未获得相册权限',
						icon: 'none'
					});
					return;
				}
				await this.saveImageToAlbum(tempFilePath);
				uni.showToast({
					title: '已保存到相册',
					icon: 'success'
				});
			} catch (e) {
				const msg = (e && e.errMsg) || (e && e.message) || '';
				if (String(msg).includes('saveImageToPhotosAlbum') || String(msg).includes('not supported')) {
					uni.showToast({
						title: '当前环境不支持保存到相册',
						icon: 'none'
					});
					return;
				}
				console.error('保存海报失败', e);
				uni.showToast({
					title: '保存失败，请重试',
					icon: 'none'
				});
			} finally {
				uni.hideLoading();
			}
		},
		chooseCoverAtIndex(idx) {
			uni.chooseImage({
				count: 1,
				success: (res) => {
					const path = res.tempFilePaths[0];
					const arr = [...(this.customCoverImages || [])];
					while (arr.length <= idx) arr.push('');
					arr[idx] = path;
					this.customCoverImages = arr.slice(0, 3);
				}
			});
		},
		removeCoverAtIndex(idx) {
			const arr = [...(this.customCoverImages || [])];
			arr.splice(idx, 1);
			this.customCoverImages = arr;
		},
		async generateQrCode(force = false) {
			if (this.qrCodeLoading) return;
			if (!force && this.generatedQrCode && !this.qrCodeError) return;
			// 需求11.1-21：链接店铺（分享/短链进店）场景不能调用"我的店铺"二维码接口：
			// 该接口（/shop/generate-qrcode、/shop/generate-qrcode/base64、/commission/referral-qrcode/page）
			// 一律按**当前登录用户**生成（后端用它反查 shop_info，不接收任何 userId/shopLink 参数），
			// 访客调用会 401，已登录访客调用则会生成"访客自己店铺"的码 —— 与海报上的店主不是同一家。
			// 因此这里只用**店主已经存好的码**：公开店铺接口 GET /public/shop/{shopLink}
			// （PublicShopHomeDTO.shopQrCode）现在会返回 shop_info 里已存的店主码（后端只回读、
			// 绝不触发生成），页面拿到后会写进 userInfo.shopQrCode；
			// 店主自己以分享链接进店时（走 /shop 店主接口）同样会带这个字段。
			// 拿不到时必须给出明确空态，绝不允许永久停在"生成中..."。
			if (this.fromShare) {
				this.qrCodeLoading = false;
				this.qrCodeError = false;
				const ownerRaw = (this.userInfo && (this.userInfo.shopQrCode || this.userInfo.shop_qr_code)) || '';
				const ownerQr = this.normalizeFileUrl(ownerRaw);
				if (ownerQr) {
					this.generatedQrCode = ownerQr;
					this.qrCodeRawPath = String(ownerRaw).trim();
					this.qrCodeUnavailable = false;
				} else {
					this.generatedQrCode = '';
					this.qrCodeUnavailable = true;
				}
				return;
			}
			this.qrCodeUnavailable = false;
			this.qrCodeLoading = true;
			this.qrCodeError = false;

			try {
				// 优先使用拉新推荐二维码接口（指定跳转到店铺页，scene 中包含 ref 和用户ID）
				try {
					const referralRes = await this.$get('/commission/referral-qrcode/page', { page: 'subpages/user/user' }, { showLoading: false });
					if (referralRes && referralRes.code === 200 && referralRes.data) {
						const qrcodePath = referralRes.data.qrcodeUrl || '';
						if (qrcodePath) {
							this.generatedQrCode = this.normalizeFileUrl(qrcodePath);
							this.qrCodeRawPath = String(qrcodePath).trim();
							return;
						}
					}
				} catch (e) {
					console.warn('拉新二维码接口失败，回退到店铺二维码', e);
				}

				// 回退：使用店铺二维码接口
				const fxUserId = uni.getStorageSync('id') || '';
				const qrParams = fxUserId ? { fxUserId } : {};

				const resBase64 = await this.$post('/shop/generate-qrcode/base64', qrParams, {
					showLoading: false
				});
				if (resBase64 && resBase64.data) {
					this.generatedQrCode = String(resBase64.data || '').trim();
					this.qrCodeRawPath = 'base64';
					return;
				}

				const res = await this.$post('/shop/generate-qrcode', qrParams, {
					showLoading: false
				});
				if (res && res.data) {
					const normalizedFromApi = this.normalizeFileUrl(res.data);
					this.qrCodeRawPath = String(res.data || '').trim();
					if (normalizedFromApi) {
						this.generatedQrCode = normalizedFromApi;
					} else {
						const origin = String(baseURL || '').replace(/\/api\/?$/i, '');
						this.generatedQrCode = `${origin}${res.data}`;
					}
				} else {
					this.qrCodeError = true;
				}
			} catch (e) {
				console.error('生成小程序码失败', e);
				this.qrCodeError = true;
			} finally {
				this.qrCodeLoading = false;
			}
		}
	}
}
</script>

<style scoped lang="scss">
.share-modal-container {
	background-color: #F5F6FA;
	padding: 30rpx 0 0;
	border-radius: 24rpx;
	width: 600rpx;
	overflow: hidden;
}

.preview-card-wrapper {
	padding: 0 40rpx;
	margin-bottom: 40rpx;
}

.preview-card {
	background-color: #fff;
	border-radius: 16rpx;
	padding: 30rpx;
	box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.05);
	font-family: "DIN Alternate", "sans-serif-condensed", sans-serif;
}

.card-title {
	font-size: 28rpx;
	color: #333;
	font-weight: 500;
	line-height: 1.4;
	margin-bottom: 20rpx;
	display: block;
}

.card-user-row {
	display: flex;
	align-items: center;
	margin-bottom: 30rpx;

	.user-avatar {
		width: 70rpx;
		height: 70rpx;
		border-radius: 50%;
		margin-right: 20rpx;
	}

	.user-info {
		flex: 1;
	}

	.user-name-wrapper {
		display: flex;
		align-items: center;
	}

	.user-name {
		font-size: 26rpx;
		font-weight: bold;
		color: #333;
		margin-right: 8rpx;
	}

 .recommend-tag {
  font-size: 18rpx;
  color: #FF6B00;
  margin-left: 10rpx;
 }
}

.card-stats-row {
	display: flex;
 justify-content: space-between;
	align-items: center;
 margin-bottom: 26rpx;

	.stats-group {
  display: flex;
  align-items: center;
  flex: 1;
	}

	.stat-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 88rpx;
  flex-shrink: 0;
	}

	.stat-num {
		font-size: 32rpx;
		font-weight: bold;
		color: #333;
	}

	.stat-label {
		font-size: 20rpx;
		color: #999;
		margin-top: 4rpx;
	}

	.stat-divider {
  width: 1rpx;
  height: 40rpx;
  background-color: #eee;
  margin: 0 28rpx;
	}

	.go-btn {
  background-color: #4CAF50;
  color: #fff;
  font-size: 24rpx;
  padding: 10rpx 26rpx;
  border-radius: 100vh;
	}
}

.card-thumbs {
	display: grid;
	justify-content: start;
	grid-template-columns: repeat(3, 146rpx);
	column-gap: 8rpx;
	row-gap: 8rpx;
	margin-bottom: 30rpx;

	.thumb-image {
		width: 146rpx;
		height: 146rpx;
		border-radius: 14rpx;
		background-color: #f5f5f5;
	}

	.thumb-video-wrapper {
		width: 146rpx;
		height: 146rpx;
		border-radius: 14rpx;
		background-color: #000;
		position: relative;
		overflow: hidden;

		.thumb-video-player {
			width: 100%;
			height: 100%;
			display: block;
		}

		.detail-play-btn {
			position: absolute;
			top: 50%;
			left: 50%;
			transform: translate(-50%, -50%);
			width: 40rpx;
			height: 40rpx;
			border-radius: 50%;
			background: rgba(0, 0, 0, 0.5);
			display: flex;
			align-items: center;
			justify-content: center;
			pointer-events: none;
			z-index: 10;
		}

		.detail-play-btn::after {
			content: '';
			width: 0;
			height: 0;
			border-style: solid;
			border-width: 10rpx 0 10rpx 16rpx;
			border-color: transparent transparent transparent #ffffff;
			margin-left: 4rpx;
		}
	}

	.thumb-placeholder {
		width: 146rpx;
		height: 146rpx;
		border-radius: 14rpx;
		background-color: #f0f0f0;
	}
}

.card-thumbs-empty {
	display: grid;
	justify-content: start;
	grid-template-columns: repeat(3, 146rpx);
	column-gap: 8rpx;
	row-gap: 8rpx;
	margin-bottom: 30rpx;

	.empty-thumb {
		width: 146rpx;
		height: 146rpx;
		border-radius: 14rpx;
		background-color: #f0f0f0;
	}
}

.customize-btn {
	display: flex;
	align-items: center;
	justify-content: center;
	padding-top: 20rpx;
	border-top: 1rpx solid #eee;
	font-size: 24rpx;
	color: #3779F4;
}

.action-grid {
	padding: 0 30rpx 40rpx;
}

.action-row {
	display: flex;
	justify-content: space-around;
}

.action-item {
	display: flex;
	flex-direction: column;
	align-items: center;
}

.share-btn-reset {
	background-color: transparent;
	padding: 0;
	margin: 0;
	line-height: inherit;
	border: none;

	&::after {
		border: none;
	}
}

.share-card-canvas {
	position: fixed;
	left: -9999px;
	top: 0;
	z-index: -1;
	/* - 节点实际尺寸由模板上的 :style 绑定决定，这里仅保留定位与层级 */
	pointer-events: none;
}

.poster-canvas {
	position: fixed;
	left: -9999px;
	top: -9999px;
	width: 750rpx;
	height: 1200rpx;
	pointer-events: none;
}

.icon-circle {
	width: 100rpx;
	height: 100rpx;
	border-radius: 50%;
	display: flex;
	justify-content: center;
	align-items: center;
	margin-bottom: 16rpx;

	&.wechat {
		background-color: #07C160;
	}

	&.poster {
		background: linear-gradient(135deg, #FF9A9E 0%, #FECFEF 99%, #FECFEF 100%);
		/* Placeholder gradient */
		// background: #fff;
		// border: 1rpx solid #eee;

		// For poster we use colorful icon usually, here simplified
		::v-deep .u-icon__icon {
			color: #fff !important;
		}
	}

	&.link {
		background-color: #fff;
		border: 1rpx solid #eee;
	}

	&.more {
		background-color: #F5F5F5;
	}
}

.action-text {
	font-size: 24rpx;
	color: #666;
}

.cancel-bar {
	background-color: #fff;
	height: 100rpx;
	display: flex;
	justify-content: center;
	align-items: center;
	font-size: 30rpx;
	color: #333;
	border-top: 1rpx solid #f5f5f5;
}

.custom-cover-wrapper {
	position: relative;
	margin-bottom: 30rpx;
	border-radius: 8rpx;
	overflow: hidden;

	.custom-cover-img {
		width: 100%;
		height: 400rpx;
		display: block;
		background-color: #f5f5f5;
	}

	&.custom-cover-three {
		display: flex;
		gap: 8rpx;

		.custom-cover-img-item {
			flex: 1;
			height: 200rpx;
			border-radius: 8rpx;
			background-color: #f5f5f5;
		}

		.custom-cover-placeholder {
			flex: 1;
			height: 200rpx;
			border-radius: 8rpx;
			background-color: #f0f0f0;
		}
	}

	.go-btn-overlay {
		position: absolute;
		bottom: 20rpx;
		right: 20rpx;
		background-color: rgba(0, 0, 0, 0.6);
		color: #fff;
		font-size: 24rpx;
		padding: 10rpx 30rpx;
		border-radius: 100vh;
	}
}

.edit-header {
	padding: 0 40rpx 30rpx;
	text-align: center;
	font-weight: bold;
	font-size: 30rpx;
	color: #333;
}

.edit-content {
	padding: 0 40rpx;
}

.edit-section {
	margin-bottom: 40rpx;

	.section-label {
		font-size: 28rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 8rpx;
		display: block;
	}

	.section-hint {
		font-size: 22rpx;
		color: #999;
		margin-bottom: 16rpx;
		display: block;
	}
}

.input-wrapper {
	background-color: #f5f5f5;
	border-radius: 12rpx;
	padding: 20rpx;
}

// 修改文案限制增加的修饰
.textarea-scroll-container {
    max-height: 200rpx;  // 限制最大高度
    overflow-y: auto;    // 超出部分滚动
    background-color: #fff;
    border-radius: 8rpx;
    padding: 20rpx;
}

.custom-textarea {
    width: 100%;
    min-height: 100rpx;
    font-size: 28rpx;
    line-height: 1.6;
    border: none;
    outline: none;
}

.char-count-wrapper {
    display: flex;
    justify-content: flex-end;
    margin-top: 12rpx;
}

.char-count {
    font-size: 24rpx;
    color: #999;
}
//

.cover-uploader-row {
	display: flex;
	gap: 16rpx;
}

.cover-slot {
	flex: 1;
	height: 180rpx;
	background-color: #f5f5f5;
	border-radius: 12rpx;
	border: 1rpx dashed #ddd;
	display: flex;
	align-items: center;
	justify-content: center;
	position: relative;
	overflow: hidden;

	.uploaded-cover-small {
		width: 100%;
		height: 100%;
	}

	.upload-placeholder-small {
		display: flex;
		flex-direction: column;
		align-items: center;

		.upload-text-small {
			font-size: 22rpx;
			color: #999;
			margin-top: 6rpx;
		}
	}

	.remove-cover-btn-small {
		position: absolute;
		top: 4rpx;
		right: 4rpx;
		z-index: 10;
	}
}

.cover-uploader {
	width: 100%;
	height: 300rpx;
	background-color: #f5f5f5;
	border-radius: 12rpx;
	display: flex;
	flex-direction: column;
	justify-content: center;
	align-items: center;
	position: relative;
	overflow: hidden;
	border: 1rpx dashed #ddd;

	.upload-placeholder {
		display: flex;
		flex-direction: column;
		align-items: center;
	}

	.upload-text {
		font-size: 24rpx;
		color: #999;
		margin-top: 10rpx;
	}

	.uploaded-cover {
		width: 100%;
		height: 100%;
	}

	.remove-cover-btn {
		position: absolute;
		top: 10rpx;
		right: 10rpx;
		z-index: 10;
		background-color: #fff;
		border-radius: 50%;
	}
}

.edit-actions {
	display: flex;
	justify-content: space-between;
	align-items: center;
	padding: 20rpx 40rpx 40rpx;
}

.reset-btn {
	font-size: 28rpx;
	color: #3576f5;
	padding: 10rpx 20rpx;
}

/* Poster Styles */
.poster-container {
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 30rpx 40rpx 40rpx;
}

.poster-card {
	width: 100%;
	background-color: #fff;
	border-radius: 20rpx;
	overflow: hidden;
	box-shadow: 0 4rpx 20rpx rgba(0, 0, 0, 0.1);
	margin-bottom: 40rpx;
	position: relative;
	padding-bottom: 40rpx;
}

.poster-header {
	background: linear-gradient(180deg, #3576f5 0%, #3576f5 60%, #fff 100%);
	padding: 40rpx 20rpx 80rpx;
	display: flex;
	flex-direction: column;
	align-items: center;
	position: relative;
}

.poster-header-content {
	display: flex;
	align-items: center;
	margin-bottom: 20rpx;
}

.poster-title {
	color: #fff;
	font-size: 32rpx;
	font-weight: bold;
	margin-left: 10rpx;
}

.poster-subtitle {
	color: rgba(255, 255, 255, 0.9);
	font-size: 24rpx;
	line-height: 1.4;
}

.poster-wave {
	position: absolute;
	bottom: 0;
	left: 0;
	width: 100%;
	height: 40rpx;
	background-color: #fff;
	border-top-left-radius: 50% 20rpx;
	border-top-right-radius: 50% 20rpx;
}

.poster-avatar-wrapper {
	width: 120rpx;
	height: 120rpx;
	border-radius: 50%;
	background-color: #fff;
	padding: 6rpx;
	margin: -60rpx auto 20rpx;
	position: relative;
	z-index: 10;
	box-shadow: 0 4rpx 10rpx rgba(0, 0, 0, 0.1);
}

.poster-avatar {
	width: 100%;
	height: 100%;
	border-radius: 50%;
}

.poster-user-name {
	text-align: center;
	font-size: 32rpx;
	font-weight: bold;
	color: #333;
	margin-bottom: 40rpx;
}

.poster-qrcode-wrapper {
	width: 280rpx;
	height: 280rpx;
	margin: 0 auto 40rpx;
	position: relative;
}

.poster-qrcode {
	width: 100%;
	height: 100%;
}

.poster-qrcode-placeholder {
	width: 100%;
	height: 100%;
	display: flex;
	align-items: center;
	justify-content: center;
	background-color: #f6f6f6;
	border-radius: 20rpx;
	color: #888;
	font-size: 24rpx;
}

.poster-footer {
	display: flex;
	justify-content: center;
	align-items: center;
	font-size: 24rpx;
	color: #666;
}

.save-poster-btn {
	width: 60%;
	height: 88rpx;
	background-color: #3576f5;
	color: #fff;
	border-radius: 44rpx;
	display: flex;
	justify-content: center;
	align-items: center;
	font-size: 32rpx;
	font-weight: bold;
	box-shadow: 0 8rpx 20rpx rgba(53, 118, 245, 0.3);
	margin-top: 50rpx;
	position: relative;
	z-index: 2;
}

/* == 海报预览区域结构 == */
.share-poster-preview {
	position: relative;
	overflow: visible !important;
	height: 600rpx;
	width: 100%;
	z-index: 0;
	margin: 40rpx auto;
	max-width: none;
}

.share-poster-bg {
	width: 100%;
	height: 130%;
	z-index: 0;
	display: block;
	position: absolute;
	top: -20%;
	left: 0;
}

.share-poster-card {
	width: 75%;
	max-width: 480rpx;
	border-radius: 24rpx;
	overflow: visible;
	box-shadow: 0 12rpx 40rpx rgba(0, 0, 0, 0.15);
	position: absolute;
	top: 45%;
	left: 50%;
	transform: translate(-50%, -50%);
	z-index: 1;
}

.poster-card-top {
	background: linear-gradient(180deg, #1A73E8 0%, #87CEEB 100%);
	padding: 32rpx 24rpx 50rpx;
	position: relative;
	border-radius: 24rpx 24rpx 0 0;
	overflow: visible;
}

.poster-card-top::after {
	content: '';
	position: absolute;
	bottom: -20rpx;
	left: 50%;
	transform: translateX(-50%);
	width: 100%;
	height: 40rpx;
	background: #ffffff;
	border-radius: 50% 50% 0 0;
	z-index: 1;
}

.poster-card-header {
	display: flex;
	flex-direction: column;
	align-items: center;
	position: relative;
	z-index: 2;
}

.poster-card-title {
	font-size: 32rpx;
	font-weight: 700;
	color: #fff;
	margin-bottom: 12rpx;
	text-align: center;
	display: block;
}

.poster-card-desc {
	font-size: 22rpx;
	color: rgba(255, 255, 255, 0.95);
	line-height: 1.6;
	text-align: center;
	display: block;
}

.poster-card-avatar-wrap {
	position: absolute;
	bottom: 0;
	left: 50%;
	transform: translateX(-50%) translateY(50%);
	z-index: 10;
	top: 105rpx;
}

.poster-card-avatar {
	width: 100rpx;
	height: 100rpx;
	border-radius: 50%;
	border: 4rpx solid #fff;
	box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.15);
}

.poster-card-bottom {
	padding: 70rpx 24rpx 32rpx;
	text-align: center;
	background: #ffffff;
	border-radius: 0 0 24rpx 24rpx;
}

.poster-card-nickname {
	font-size: 30rpx;
	font-weight: 600;
	color: #333;
	margin-bottom: 24rpx;
	display: block;
}

.poster-card-qrcode-wrap {
	width: 240rpx;
	height: 240rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	margin: 0 auto 40rpx;
}

.poster-card-qrcode {
	width: 100%;
	height: 100%;
}

.poster-card-qrcode-placeholder {
	width: 100%;
	height: 100%;
	display: flex;
	align-items: center;
	justify-content: center;
	background: #f5f5f5;
	border-radius: 16rpx;

	// 需求11.1-21：空态/失败态文案要能在 240rpx 方框内完整换行显示
	text {
		padding: 0 16rpx;
		font-size: 24rpx;
		line-height: 1.5;
		color: #999;
		text-align: center;
	}
}

.poster-card-tip {
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 12rpx;
}

.poster-card-tip-icon {
	width: 48rpx;
	height: 48rpx;
}

.poster-card-tip text {
	font-size: 28rpx;
	color: #333;
}

.poster-container {
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 40rpx 0;
	width: 100%;
	box-sizing: border-box;
}
</style>
