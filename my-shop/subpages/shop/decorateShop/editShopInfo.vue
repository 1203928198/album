<template>
	<view class="page">
		<!-- 顶部店铺形象区：default 风格，参照 ShopDecorateView，仅展示 -->
		<view class="shop-header" :style="{ paddingTop: statusBarHeight + 'px' }">
			<image
				v-if="bgImg && bgImg !== ''"
				:key="bgImg"
				class="shop-header-bg"
				:class="{ 'shop-header-bg-loaded': headerBgLoaded }"
				:src="bgImg"
				mode="aspectFill"
				@load="headerBgLoaded = true"
				@error="headerBgLoaded = false"
			/>
			<view v-else class="shop-header-empty">
				<text class="shop-header-empty-text">背景图未设置</text>
			</view>

			<!-- 自定义导航栏：返回 + 上传背景图（背景/图标色随滚动渐变，参照 user.vue） -->
			<view class="navbar" :style="{ paddingTop: (statusBarHeight + navbarRowGap) + 'px', backgroundColor: navbarOp }">
				<view class="navbar-row" :style="navbarRowHeight > 0 ? 'height:' + navbarRowHeight + 'px' : ''">
					<view class="nav-left" @click="goBack">
						<u-icon name="arrow-left" :color="backOp" size="36"></u-icon>
					</view>
					<view class="nav-right" :style="navRightMarginPx > 0 ? 'margin-right:' + navRightMarginPx + 'px' : ''" @click="chooseUploadBg">
						<u-icon name="camera" :color="backOp" size="32"></u-icon>
					</view>
				</view>
			</view>

			<!-- 店主信息：default 布局，仅展示 -->
			<view class="header-content">
				<view class="user-info">
					<view class="avatar-wrap" @click="uploadUserAvatar">
						<image class="avatar" :src="avatar" mode="aspectFill" />
						<view class="avatar-edit-badge">
							<u-icon name="camera" color="#fff" size="16"></u-icon>
						</view>
					</view>
					<view class="info-content">
						<view class="nickname-row">
							<text class="nickname" @click="editField('nickname')">{{ shopName || '店铺' }}</text>
							<view class="nickname-edit-badge" @click="editField('nickname')">
								<u-icon name="edit-pen" color="#fff" size="22"></u-icon>
							</view>
							<image v-if="isVip" :src="vipIconUrl" class="badge-icon" />
							<image v-if="(isAgent === 1 && agentIconUrl) && badgeImageSource(agentIconUrl)" :src="badgeImageSource(agentIconUrl)" @error="onBadgeImageError(agentIconUrl)" class="badge-icon" />
							<image v-if="(hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" :src="badgeImageSource(userInfo.payIconUrl, '/static/wxtag.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/wxtag.png')" class="badge-icon badge-icon--wx" />
						</view>
						<view
							class="status"
							v-if="hasPositiveStatValue(pushStatus && pushStatus.todayDynamicCount) || hasPositiveStatValue(pushStatus && pushStatus.totalDynamicCount) || hasPositiveStatValue(shopVisitCount)"
							style="display: flex; gap: 12rpx; margin-top: 10rpx"
						>
							<view v-if="hasPositiveStatValue(pushStatus && pushStatus.todayDynamicCount)">上新 {{ statsNumber(pushStatus && pushStatus.todayDynamicCount) }}</view>
							<view v-if="hasPositiveStatValue(pushStatus && pushStatus.totalDynamicCount)">总数 {{ statsNumber(pushStatus && pushStatus.totalDynamicCount) }}</view>
							<view v-if="hasPositiveStatValue(shopVisitCount)">人气 {{ statsNumber(shopVisitCount) }}</view>
						</view>
					</view>
				</view>
			</view>
		</view>

		<!-- 公告显示（数据源：店铺装修 moduleList，仅展示不可点击，参照 ShopDecorateView 公告模块） -->
		<view v-for="(mod, modIdx) in decorateAnnouncementList" :key="modIdx" class="announcement-wrap">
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
			<!-- 文字链接样式：仅展示 -->
			<view v-else class="announcement-link">
				<text class="announcement-link-text">{{ formatAnnouncementContent(mod.content) }}</text>
			</view>
		</view>

		<!-- 内容卡片区 -->
		<view class="content">
			<!-- 网址 / 小程序 -->
			<view class="card">
				<view class="cell" hover-class="cell--active" @click="onWebsite">
					<view class="cell-icon">
						<u-icon name="bookmark-fill" color="#2f7bd8" size="32"></u-icon>
					</view>
					<view class="cell-left">
						<view class="cell-title-row">
							<text class="cell-title">我的网址</text>
							<view class="cell-arrow-text">
								<text class="action-txt" :class="websiteBenefitOk ? 'link' : 'empty'">{{ websiteBenefitOk ? '去管理' : '去开通' }}</text>
								<u-icon v-if="websiteBenefitOk" name="arrow-right" color="#2f7bd8" size="24"></u-icon>
								<u-icon v-else name="arrow-right" color="#c6c6c6" size="24"></u-icon>
							</view>
						</view>
						<text class="cell-sub">开通你的专享网址，全平台分享看款</text>
					</view>
				</view>
				<view class="divider"></view>
				<view class="cell">
					<view class="cell-icon">
						<u-icon name="home" color="#2f7bd8" size="32"></u-icon>
					</view>
					<view class="cell-left">
						<view class="cell-title-row">
							<text class="cell-title">我的小程序</text>
						</view>
						<view class="link-row">
							<!-- 空值态占位（2026-10-31）：短链还没生成好或生成失败时给出可读提示，
							     不再展示一条写死的假链接 -->
							<text class="link-text">{{ miniProgramLink || (miniProgramLinkLoading ? '生成中…' : '暂未获取到，点「复制」重试') }}</text>
							<view class="copy-btn" @click.stop="copyLink">
								<text class="copy-btn-text">复制</text>
							</view>
						</view>
					</view>
				</view>
			</view>

			<!-- 联系方式 -->
			<view class="card">
				<view class="cell" hover-class="cell--active" @click="editField('phone')">
					<view class="cell-icon">
						<u-icon name="phone" color="#4caf50" size="32"></u-icon>
					</view>
					<view class="cell-left">
						<view class="cell-title-row">
							<text class="cell-title">电话</text>
							<view class="cell-arrow-text">
								<text class="action-txt" :class="{ done: phone }">{{ phone || '去填写' }}</text>
								<u-icon v-if="phone" name="checkmark-circle-fill" color="#4caf50" size="26"></u-icon>
								<u-icon v-else name="arrow-right" color="#c6c6c6" size="24"></u-icon>
							</view>
						</view>
					</view>
				</view>
				<view class="divider"></view>
				<view class="cell" hover-class="cell--active" @click="editField('qq')">
					<view class="cell-icon">
						<u-icon name="chat" color="#12b7f5" size="32"></u-icon>
					</view>
					<view class="cell-left">
						<view class="cell-title-row">
							<text class="cell-title">QQ</text>
							<view class="cell-arrow-text">
								<text class="action-txt" :class="{ done: qq }">{{ qq || '去填写' }}</text>
								<u-icon v-if="qq" name="checkmark-circle-fill" color="#4caf50" size="26"></u-icon>
								<u-icon v-else name="arrow-right" color="#c6c6c6" size="24"></u-icon>
							</view>
						</view>
					</view>
				</view>
				<view class="divider"></view>
				<view class="cell" hover-class="cell--active" @click="goWechatContact">
					<view class="cell-icon">
						<u-icon name="weixin-fill" color="#4caf50" size="32"></u-icon>
					</view>
					<view class="cell-left">
						<view class="cell-title-row">
							<text class="cell-title">微信</text>
							<view class="cell-arrow-text">
								<text class="action-txt" :class="{ done: wechatConfigured }">{{ wechatConfigured ? '已设置' : '去设置' }}</text>
								<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
							</view>
						</view>
						<text class="cell-sub">可添加多微信在店铺/公众号轮流展示</text>
					</view>
				</view>
				<view class="divider"></view>
				<view class="cell" hover-class="cell--active" @click="goShippingAddress">
					<view class="cell-icon">
						<u-icon name="map" color="#ff9800" size="32"></u-icon>
					</view>
					<view class="cell-left">
						<view class="cell-title-row">
							<text class="cell-title">发货地址</text>
							<view class="cell-arrow-text cell-arrow-text--addr">
								<text class="action-txt addr-wrap" :class="{ done: shippingAddress }">{{ shippingAddress || '去填写' }}</text>
								<u-icon name="arrow-right" color="#c6c6c6" size="24"></u-icon>
							</view>
						</view>
					</view>
				</view>
				<view class="divider"></view>
				<view class="cell" hover-class="cell--active" @click="onPickupPoints">
					<view class="cell-icon">
						<u-icon name="map-fill" color="#ff9800" size="32"></u-icon>
					</view>
					<view class="cell-left">
						<view class="cell-title-row">
							<text class="cell-title">提货点</text>
							<view class="cell-arrow-text">
								<text class="action-txt link">去管理</text>
								<u-icon name="arrow-right" color="#2f7bd8" size="24"></u-icon>
							</view>
						</view>
					</view>
				</view>
			</view>

			<!-- 海外联系方式 -->
			<view class="card">
				<view class="cell" hover-class="cell--active" @click="onOverseasContact">
					<view class="cell-icon">
						<u-icon name="map" color="#9c27b0" size="32"></u-icon>
					</view>
					<view class="cell-left">
						<view class="cell-title-row">
							<text class="cell-title">海外联系方式</text>
							<view class="cell-arrow-text">
								<text class="action-txt" :class="{ done: overseasContact }">{{ overseasContact || '去填写' }}</text>
								<u-icon v-if="overseasContact" name="checkmark-circle-fill" color="#4caf50" size="26"></u-icon>
								<u-icon v-else name="arrow-right" color="#c6c6c6" size="24"></u-icon>
							</view>
						</view>
					</view>
				</view>
			</view>
			<view class="bottom-space"></view>
		</view>

		<!-- 编辑弹窗 -->
		<u-popup v-model="showEditPopup" mode="bottom" border-radius="24" :mask-close-able="true">
			<form class="edit-popup" @submit="confirmEdit">
				<view class="edit-popup-title">{{ editTitle }}</view>
				<input
					name="editValue"
					:type="editInputType"
					class="edit-input"
					v-model="editValue"
					:placeholder="editPlaceholder"
					maxlength="50"
				/>
				<button class="edit-confirm" form-type="submit">保存</button>
			</form>
		</u-popup>

		<!-- 使用微信头像弹窗（参照 albuminfo.vue） -->
		<u-popup v-model="showWechatAvatarPopup" mode="center" border-radius="24" width="84%">
			<view style="padding: 30rpx;">
				<view style="font-size: 32rpx; font-weight: bold;">使用微信头像</view>
				<view style="margin-top: 18rpx; font-size: 26rpx; color: #666;">点击下方按钮选择微信头像</view>
				<!-- #ifdef MP-WEIXIN -->
				<button open-type="chooseAvatar" @chooseavatar="onChooseWechatAvatar"
					style="margin-top: 22rpx; height: 80rpx; line-height: 80rpx; font-size: 28rpx; border-radius: 12rpx; background: #3576f5; color: #fff;">选择微信头像</button>
				<!-- #endif -->
				<view style="display: flex; justify-content: flex-end; margin-top: 20rpx;">
					<button @click="showWechatAvatarPopup = false"
						style="height: 72rpx; line-height: 72rpx; font-size: 28rpx; padding: 0 28rpx; border-radius: 12rpx; background: #f3f3f3; color: #333;">取消</button>
				</view>
			</view>
		</u-popup>

		<!-- VIP权益拦截弹窗 -->
		<VipRelease ref="vip_release" />
	</view>
</template>

<script>
import badgeImagesMixin from '@/utils/badgeImages.js';
import { getCurrentUserId } from '@/utils/contact.js';
import { uploadUrl } from '@/utils/BaseUrl';
import { normalizeImageUrl } from '@/utils/imageUrl.js';
import VipRelease from '@/components/Vip/release';
// 【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页；完善…复制链接能力」】
// 「我的小程序」卡片原来显示/复制一条写死的 `#小程序://微云潮品批发/…/xxxx`：
// 不带任何参数、小程序名称还与后台不一定一致，用户复制出去点开只会落到聚合页（或打不开）。
// 改为打开页面时调后端生成店铺短链（微信 genwxashortlink，微信按 accessToken 识别小程序，无需名称）。
import { generateShopShortLink } from '@/api/share.js';

export default {
  mixins: [badgeImagesMixin],
	components: {
		VipRelease,
	},
	data() {
		return {
			userId: '',
			userInfo: {},
			statusBarHeight: 0,
			headerBgLoaded: false,
			// TODO: 小程序链接后续接入后端接口加载
			bgImg: '',
			bgImgFromUrl: false,
			// 店铺装修数据（onLoad 加载，上传背景图时重组后完整提交）
			decorateSignBoard: null,
			decorateAllProduct: null,
			decorateModuleList: null,
			// 默认发货地址文本（独立存储，不随 userInfo 整体替换丢失）
			shippingAddressText: '',
			// 微信小程序胶囊按钮避让：nav-right 右移偏移量（px），非微信端为 0
			navRightMarginPx: 0,
			// 微信小程序导航栏与胶囊对齐：内容行高度 = 胶囊高度，行上方间隙 = 胶囊top - 状态栏
			navbarRowHeight: 0,
			navbarRowGap: 0,
			// 导航栏配色随滚动渐变（参照 user.vue：背景透明→白，图标白→深）
			navbarOp: 'rgba(255, 255, 255, 0)',
			backOp: 'rgb(255, 255, 255)',
			websiteBenefitOk: false,
			// 「我的小程序」展示的店铺短链。
			// 【2026-10-31 改动】原来这里是写死的 `#小程序://微云潮品批发/…/zq7UheaRwmpFCtt`
			// （所有店铺同一条、不带参数，复制后点开只落到聚合页）。现在改为空值 + 打开页面时
			// 由 loadMiniProgramLink() 调接口生成；生成失败时保持空串，复制按钮会给出可读提示。
			miniProgramLink: '',
			// 短链是否已加载完成：避免 onShow 每次返回都重复请求，也用于展示"生成中/重试"态
			miniProgramLinkLoading: false,
			// 编辑弹窗
			showEditPopup: false,
			// 使用微信头像弹窗（参照 albuminfo.vue）
			showWechatAvatarPopup: false,
			editKey: '',
			// 实际写入的字段名（editKey 是入口标识，不一定等于字段名，如 overseas → overseasContact）
			editProp: '',
			editTitle: '',
			editPlaceholder: '',
			editValue: '',
		};
	},
	computed: {
		editInputType() {
			// #ifdef MP-WEIXIN
			if (this.editKey === 'nickname') return 'nickname';
			// #endif
			return 'text';
		},
		// 公告模块列表（店铺装修 moduleList 中 announcement 类型且已配置内容）
		decorateAnnouncementList() {
			return (this.decorateModuleList || []).filter(
				(m) => m && m.moduleType === 'announcement' && m.content
			);
		},
		// 店铺信息统一从 userInfo 读取（字段与 ShopDecorateView 保持一致）
		shopName() {
			return this.userInfo.nickname || this.userInfo.shopName || '店铺';
		},
		avatar() {
			return this.userInfo.avatarUrl || this.userInfo.avatar || '';
		},
		isVip() {
			return !!this.userInfo.isVip;
		},
		vipIconUrl() {
			return this.userInfo.vipIconUrl || '/static/viptag.png';
		},
		isAgent() {
			return this.userInfo.isAgent;
		},
		agentIconUrl() {
			return this.userInfo.agentIconUrl || '';
		},
		hasWechatPay() {
			return !!this.userInfo.hasWechatPay;
		},
		/** 统计数据透传（与 ShopDecorateView 对齐）：number（含 0）视为已加载，undefined 未加载隐藏对应项 */
		pushStatus() {
			return this.userInfo.pushStatus || {};
		},
		shopVisitCount() {
			return this.userInfo.shopVisitCount;
		},
		registerDate() {
			return this.userInfo.registerDate || '';
		},
		nickname: {
			get() { return this.userInfo.nickname || ''; },
			set(v) { this.$set(this.userInfo, 'nickname', v); },
		},
		phone: {
			get() { return this.userInfo.phone || ''; },
			set(v) { this.$set(this.userInfo, 'phone', v); },
		},
		qq: {
			get() { return this.userInfo.qqNumber || ''; },
			set(v) { this.$set(this.userInfo, 'qqNumber', v); },
		},
		// 微信是否已配置（以用户资料中的二维码为凭据，配置入口在 wechatContact 页）
		wechatConfigured() {
			return !!this.userInfo.qrCodeUrl;
		},
		shippingAddress: {
			get() { return this.shippingAddressText || ''; },
			set(v) { this.shippingAddressText = v; },
		},
		overseasContact: {
			get() { return this.userInfo.overseasContact || ''; },
			set(v) { this.$set(this.userInfo, 'overseasContact', v); },
		},
	},
	onLoad(options) {
		this.userId = getCurrentUserId();
		const sys = uni.getSystemInfoSync();
		this.statusBarHeight = sys.statusBarHeight || 0;
		// 优先级1：URL 参数携带的背景图地址，urldecode 后展示
		if (options && options.bgImg) {
			try {
				this.bgImg = decodeURIComponent(options.bgImg);
			} catch (e) {
				this.bgImg = options.bgImg;
			}
			this.bgImgFromUrl = true;
		}
		// 加载店铺装修数据（signBoard/moduleList），供上传背景图时重组提交；URL 参数未携带时用装修信息回显背景图
		this.loadDecorateData();

		// #ifdef MP-WEIXIN
		// 微信小程序：导航栏与胶囊对齐 + 右侧按钮避让
		try {
			const rect = uni.getMenuButtonBoundingClientRect();
			if (rect && rect.height) {
				// 导航栏内容行与胶囊垂直对齐：行高=胶囊高，行上间隙=胶囊top-状态栏
				this.navbarRowHeight = rect.height;
				this.navbarRowGap = Math.max(0, rect.top - (sys.statusBarHeight || 0));
				// 右侧按钮避让：左移量 = 窗口宽 - 胶囊左缘 + 间隙
				if (sys.windowWidth) {
					this.navRightMarginPx = sys.windowWidth - rect.left + 8;
				}
			}
		} catch (e) {
			console.warn('[editShopInfo] 获取胶囊按钮位置失败', e);
		}
		// #endif
	},
	onShow() {
		// 首次显示、从VIP开通页返回、从微信配置页返回时刷新资料与权益状态
		if (this.userId) {
			this.loadUserInfo();
			this.loadWebsiteBenefit();
			// 从地址列表页返回时刷新默认发货地址
			this.loadShippingAddress();
			// 「我的小程序」短链：只在还没拿到时请求一次（接口内部有 Redis 缓存，重复请求也不贵，
			// 但没必要每次 onShow 都打一次网络）。生成失败时保持空值，用户点「复制」会重试。
			if (!this.miniProgramLink) {
				this.loadMiniProgramLink();
			}
		}
	},
	// 导航栏配色随滚动渐变（参照 user.vue updateNavbarByScroll：100px 内透明→白，图标白→深，5% 档位节流）
	onPageScroll(event) {
		const detail = event && event.detail ? event.detail : event || {};
		const top = Math.max(0, Number(detail.scrollTop) || 0);
		const progress = Math.min(top / 100, 1);
		const progressStep = Math.round(progress * 20) / 20;
		if (this._lastNavbarProgressStep === progressStep) return;
		this._lastNavbarProgressStep = progressStep;
		const progressText = progressStep.toFixed(2);
		const iconColor = Math.round(255 - (255 - 33) * progressStep);
		this.navbarOp = `rgba(255, 255, 255, ${progressText})`;
		this.backOp = `rgb(${iconColor}, ${iconColor}, ${iconColor})`;
	},
	methods: {
		goBack() {
			uni.navigateBack();
		},
		/** 统计数值归一化（与 ShopDecorateView 对齐） */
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
		editField(key) {
			const config = {
				nickname: { prop: 'nickname', title: '店铺昵称', placeholder: '请输入店铺昵称' },
				phone: { prop: 'phone', title: '联系电话', placeholder: '请输入联系电话' },
				qq: { prop: 'qq', title: 'QQ', placeholder: '请输入QQ号' },
				// 入口标识 overseas 与字段名 overseasContact 不同，必须通过 prop 映射，否则写入不到 userInfo
				overseas: { prop: 'overseasContact', title: '海外联系方式', placeholder: '请输入WhatsApp/Line等联系方式' },
			};
			const conf = config[key];
			if (!conf) return;
			this.editKey = key;
			this.editProp = conf.prop;
			this.editTitle = conf.title;
			this.editPlaceholder = conf.placeholder;
			// 昵称优先回填 nickname，为空时退回 shopName（与页面展示一致，但不带“店铺”默认值）
			this.editValue = key === 'nickname'
				? (this.userInfo.nickname || this.userInfo.shopName || '')
				: (this[conf.prop] || '');
			this.showEditPopup = true;
		},
		async confirmEdit(event) {
			if (!this.editKey) return;
			const submitted = event && event.detail && event.detail.value;
			const value = String(submitted && submitted.editValue != null ? submitted.editValue : this.editValue).trim();
			// 昵称为必填：空值不允许提交（避免 shopName 回退到默认“店铺”）
			if (this.editKey === 'nickname' && !value) {
				uni.showToast({ title: '昵称不能为空', icon: 'none' });
				return;
			}
			// 昵称/电话/QQ/海外联系方式统一保存到用户资料接口（与 albuminfo.vue 一致）
			// 注意用 editProp（真实字段名），editKey 只是入口标识
			this[this.editProp] = value;
			try {
				await this.saveProfileContact();
				this.showEditPopup = false;
				uni.showToast({ title: '保存成功', icon: 'success' });
			} catch (e) {
				uni.showToast({ title: '保存失败', icon: 'none' });
			}
		},

		/** 保存用户资料（接口与 albuminfo.vue saveInfo 一致：POST /user/profile）
		 *  注意：phone 受 uk_phone 唯一约束，清空时不传该字段，避免 Duplicate entry '' */
		async saveProfileContact() {
			const u = this.userInfo || {};
			const payload = {
				nickname: u.nickname,
				wxNumber: u.wxNumber ?? '',
				qqNumber: u.qqNumber ?? '',
				overseasContact: u.overseasContact ?? '',
				avatarName: u.avatarName,
				avatarDocId: u.avatarDocId,
				gender: u.gender,
				country: u.country ?? '',
				province: u.province ?? '',
				city: u.city ?? '',
				memo: u.memo ?? '',
				backgroundImageName: u.backgroundImageName ?? '',
				qrCodeDocId: u.qrCodeDocId,
			};
			if (u.email != null && u.email !== '') payload.email = u.email;
			if (u.phone != null && u.phone !== '') payload.phone = u.phone;
			await this.$post('/user/profile', payload, { showLoading: false });
		},
		/** 头像修改入口：拍摄/从相册选择/使用微信头像（操作与接口参照 albuminfo.vue uploadUserAvatar） */
		uploadUserAvatar() {
			uni.showActionSheet({
				itemList: ['拍摄', '从相册选择', '使用微信头像'],
				success: (res) => {
					if (res.tapIndex === 0) {
						this.uploadUserAvatarImage({ sourceType: ['camera'] });
					} else if (res.tapIndex === 1) {
						this.uploadUserAvatarImage({ sourceType: ['album'] });
					} else if (res.tapIndex === 2) {
						this.openWechatAvatarPicker();
					}
				},
			});
		},

		/** 选择图片并上传头像（接口参照 albuminfo.vue uploadUserImage：/local-file/upload/dto，path=images/avatar） */
		async uploadUserAvatarImage(options = {}) {
			try {
				const res = await new Promise((resolve, reject) => {
					uni.chooseImage({
						count: 1,
						...options,
						success: resolve,
						fail: reject,
					});
				});
				const filePath = res.tempFilePaths && res.tempFilePaths[0];
				if (!filePath) return;
				const result = await this.$image.upload('/local-file/upload/dto', filePath, {
					path: 'images/avatar',
					sourceType: 1,
				});
				if (result && result.code == 200 && result.data && result.data.filePath) {
					await this.applyAvatarResult(result.data);
					uni.showToast({ title: '头像上传成功', icon: 'success' });
				} else {
					uni.showToast({ title: (result && result.message) || '上传失败', icon: 'none' });
				}
			} catch (e) {
				console.error('[editShopInfo] 头像上传失败:', e);
			}
		},

		/** 微信头像选择弹窗（仅微信小程序支持 chooseAvatar） */
		openWechatAvatarPicker() {
			// #ifdef MP-WEIXIN
			this.showWechatAvatarPopup = true;
			// #endif
			// #ifndef MP-WEIXIN
			uni.showToast({ title: '仅支持微信小程序使用微信头像', icon: 'none' });
			// #endif
		},

		/** 微信头像选择回调：上传后提交（参照 albuminfo.vue onChooseWeChatAvatar） */
		async onChooseWechatAvatar(e) {
			const avatarUrl = e && e.detail && e.detail.avatarUrl;
			if (!avatarUrl) {
				uni.showToast({ title: '未选择头像', icon: 'none' });
				return;
			}
			this.showWechatAvatarPopup = false;
			try {
				const result = await this.$image.upload('/local-file/upload/dto', avatarUrl, {
					path: 'images/avatar',
					sourceType: 1,
				});
				if (result && result.code == 200 && result.data && result.data.filePath) {
					await this.applyAvatarResult(result.data);
					uni.showToast({ title: '头像上传成功', icon: 'success' });
				} else {
					uni.showToast({ title: (result && result.message) || '上传失败', icon: 'none' });
				}
			} catch (err) {
				console.error('[editShopInfo] 微信头像上传失败:', err);
				uni.showToast({ title: '上传失败', icon: 'none' });
			}
		},

		/** 头像上传成功：更新本地 userInfo 并立即提交 /user/profile（复用 saveProfileContact） */
		async applyAvatarResult(data) {
			this.$set(this.userInfo, 'avatarName', data.filePath);
			this.$set(this.userInfo, 'avatarDocId', data.docId);
			this.$set(this.userInfo, 'avatarUrl', this.toDisplayUrl(data.filePath));
			try {
				await this.saveProfileContact();
			} catch (e) {
				uni.showToast({ title: '头像保存失败', icon: 'none' });
			}
		},

		/** 相对路径转可显示 URL（参照 albuminfo.vue toDisplayUrl） */
		toDisplayUrl(pathOrUrl) {
			if (!pathOrUrl) return '';
			if (/^https?:\/\//i.test(pathOrUrl)) return pathOrUrl;
			return `${uploadUrl}${String(pathOrUrl).replace(/\/uploads\//g, '')}`;
		},

		/** 公告文本格式化：换行替换为空格（走马灯/链接样式单行显示，参照 ShopDecorateView） */
		formatAnnouncementContent(content) {
			if (!content) return '';
			return String(content).replace(/\r\n|\r|\n/g, ' ');
		},

		/** 微信配置：先进入联系微信引导页，在引导页内配置二维码（与 albuminfo.vue 一致） */
		goWechatContact() {
			uni.navigateTo({
				url: '/subpages/shop/decorateShop/wechatContact'
			});
		},

		/** 我的网址：有权益去管理，无权益弹出VIP开通引导 */
		async onWebsite() {
			// 相册网址权益校验（无权益时由 VipRelease 弹出开通引导，弹窗按钮进入开通流程）
			const vipOk = await this.$refs.vip_release.getconfig('相册网址');
			if (!vipOk) return;
			this.websiteBenefitOk = true;
			uni.navigateTo({
				url: '/subpages/mine/shopLink/shopLink'
			});
		},

		/** 加载我的网址权益状态，用于按钮文案显示（去开通/去管理） */
		async loadWebsiteBenefit() {
			try {
				const res = await this.$get('/membership/check-benefit', { benefitName: '相册网址' }, {
					showLoading: false,
					showError: false,
				});
				if (res && res.code === 200 && res.data) {
					// matched=false 表示后端未配置该权益拦截，视为已拥有
					this.websiteBenefitOk = res.data.matched ? !res.data.shouldBlock : true;
				}
			} catch (e) {
				console.warn('[editShopInfo] 检查网址权益失败', e);
			}
		},
		/**
		 * 加载「我的小程序」店铺短链（2026-10-31 新增，替换原来写死的聚合链接）。
		 *
		 * 为什么改为接口生成：微信 `#小程序://` 短链的第一段必须是**小程序正式名称**，
		 * 而名称只有微信侧知道；写死一旦与小程序后台不一致就打不开，且所有店铺共用同一条、
		 * 点开只会落到聚合页（甲方反馈的"跳聚合页"问题）。后端 `/shop/generate-short-link`
		 * 调微信 genwxashortlink 生成，微信按 accessToken 识别小程序，前后端都不需要名称。
		 *
		 * 失败处理：保持空串（模板显示「暂未获取到，点复制重试」），不弹错误打断用户；
		 * 用户点「复制」时会再次尝试生成。
		 *
		 * @returns {Promise<void>}
		 */
		async loadMiniProgramLink() {
			if (this.miniProgramLinkLoading) return;
			this.miniProgramLinkLoading = true;
			try {
				const link = await generateShopShortLink();
				if (link) this.miniProgramLink = link;
			} finally {
				this.miniProgramLinkLoading = false;
			}
		},
		/**
		 * 复制「我的小程序」链接。
		 *
		 * 2026-10-31 改动：链接不再写死，改为按需生成——
		 * ① 已有链接：直接复制；
		 * ② 还没有（首屏没生成成功）：先请求一次，拿到再复制；
		 * ③ 仍拿不到：提示「生成链接失败」，绝不复制空内容或旧的写死内容。
		 */
		async copyLink() {
			let link = this.miniProgramLink;
			if (!link) {
				uni.showLoading({ title: '生成链接中...', mask: true });
				try {
					link = await generateShopShortLink();
					if (link) this.miniProgramLink = link;
				} finally {
					uni.hideLoading();
				}
			}
			if (!link) {
				uni.showToast({ title: '生成链接失败，请稍后重试', icon: 'none' });
				return;
			}
			uni.setClipboardData({
				data: link,
				success: () => {
					uni.showToast({ title: '已复制', icon: 'none' });
				},
			});
		},
		onPickupPoints() {
			uni.navigateTo({
				url: '/subpages/mine/settings/pickupPoints'
			});
		},
		onOverseasContact() {
			this.editField('overseas');
		},
		goShippingAddress() {
			uni.navigateTo({
				url: '/subpages/shop/AddressList/AddressList'
			});
		},
		/** 加载默认发货地址（数据源与 AddressList.vue 一致：GET /address/list?addressType=1，取默认记录） */
		async loadShippingAddress() {
			if (!this.userId) return;
			try {
				const res = await this.$get('/address/list', { addressType: 1 }, { showLoading: false, showError: false });
				const list = (res && (res.success || res.code === 200) && res.data) || [];
				const def = list.find((i) => i && (i.isDefault == 1 || i.isDefault === true));
				const text = def
					? [def.province, def.city, def.area, def.address]
							.filter((s) => s && String(s).trim())
							.join(' ')
							.trim()
					: '';
				// 独立 data 存储：userInfo 会被 loadUserInfo 整体替换，存进去会被覆盖
				this.shippingAddressText = text;
			} catch (e) {
				console.warn('[editShopInfo] 加载发货地址失败', e);
			}
		},
		onUpdateInfo() {
			// TODO: 跳转更新注册信息
			uni.showToast({ title: 'TODO: 更新注册信息', icon: 'none' });
		},

		/** onLoad 加载店铺装修数据：保存 signBoard/allProduct/moduleList 供上传背景图时重组完整提交；URL 参数未携带时用装修信息回显背景图 */
		async loadDecorateData() {
			if (!this.userId) return;
			try {
				const res = await this.$get(`/shop/decorate/${this.userId}`, {}, { showLoading: false });
				if (res && res.code === 200 && res.data) {
					if (res.data.signBoard && res.data.signBoard.length > 0) {
						this.decorateSignBoard = JSON.parse(res.data.signBoard);
					}
					if (res.data.allProduct && res.data.allProduct.length > 0) {
						this.decorateAllProduct = JSON.parse(res.data.allProduct);
					}
					if (res.data.moduleList && res.data.moduleList.length > 0) {
						this.decorateModuleList = JSON.parse(res.data.moduleList);
					}
					// 优先级2：URL 参数未携带时，从装修信息回显背景图
					if (!this.bgImgFromUrl && this.decorateSignBoard && this.decorateSignBoard.bgFilePath) {
						this.bgImg = normalizeImageUrl(this.decorateSignBoard.bgFilePath, uploadUrl);
					}
				}
			} catch (e) {
				console.warn('[editShopInfo] 加载店铺装修数据失败', e);
			}
		},

		/** 导航栏「上传背景图」：先选来源再单一 sourceType 选图（规避 iOS 自定义导航栏 ActionSheet 定位错乱） */
		chooseUploadBg() {
			uni.showActionSheet({
				itemList: ['拍照', '从相册选择'],
				success: (res) => {
					this.uploadBgDecorate(res.tapIndex === 0 ? ['camera'] : ['album']);
				},
			});
		},

		/** 选择图片 → 上传 → 重组 signBoard 只更新背景图字段 → 连同 allProduct/moduleList 完整提交 /shop/decorate */
		async uploadBgDecorate(sourceType) {
			try {
				const chooseRes = await new Promise((resolve, reject) => {
					uni.chooseImage({
						count: 1,
						sizeType: ['compressed'],
						sourceType, // 单一来源，避免 iOS 系统 ActionSheet 定位错乱
						success: resolve,
						fail: reject,
					});
				});
				const filePath = chooseRes.tempFilePaths && chooseRes.tempFilePaths[0];
				if (!filePath) return;

				// 上传图片（参照 signboardEditor.uploadImage）
				const result = await this.$image.upload('/local-file/upload/dto', filePath, {
					path: 'images/shop',
					sourceType: 2
				});
				if (!(result && result.data && result.data.filePath)) {
					uni.showToast({
						title: (result && result.message) || '上传失败',
						icon: 'none'
					});
					return;
				}

				// 重组 signBoard：仅更新背景图字段，其余保持原装修配置
				const signBoard = {
					...(this.decorateSignBoard || {}),
					bgDocId: result.data.docId,
					bgFilePath: result.data.filePath,
				};
				const payload = {
					shopId: this.userId,
					signBoard: JSON.stringify(signBoard),
					allProduct: this.decorateAllProduct ? JSON.stringify(this.decorateAllProduct) : null,
					moduleList: this.decorateModuleList ? JSON.stringify(this.decorateModuleList) : null,
				};

				const res = await this.$post('/shop/decorate', payload, { showLoading: true });
				if (res && res.success) {
					this.decorateSignBoard = signBoard;
					this.bgImg = normalizeImageUrl(result.data.filePath, uploadUrl);
					this.bgImgFromUrl = false;
					// 通知 signboardEditor（若由其进入）同步最新背景图状态
					const channel = this.getOpenerEventChannel && this.getOpenerEventChannel();
					if (channel) {
						channel.emit('editShopInfoBgChanged', {
							bgDocId: result.data.docId,
							bgFilePath: result.data.filePath,
						});
					}
					// 落标记：decorateShop onShow 时同步最新背景图到 signboardEditorData
					uni.setStorageSync('__shop_bg_updated__', {
						bgDocId: result.data.docId,
						bgFilePath: result.data.filePath,
					});
					uni.showToast({ title: '背景图已更新', icon: 'success' });
				} else {
					uni.showToast({
						title: (res && res.message) || '保存失败',
						icon: 'none'
					});
				}
			} catch (e) {
				// 用户取消选图不提示
				if (e && e.errMsg && e.errMsg.indexOf('cancel') >= 0) return;
				console.warn('[editShopInfo] 上传背景图失败', e);
				uni.showToast({ title: '上传失败', icon: 'none' });
			}
		},

		async loadUserInfo() {
			if (!this.userId) return;

			try {
				const res = await this.$get(`/user/profile/${this.userId}`, {}, {
					showLoading: false,
					showError: false,
				});

				if (res && res.data) {
					this.userInfo = {
						...res.data,
						pushStatus: res.data.pushStatus || {},
						shopVisitCount: res.data.shopVisitCount,
					};
				}
			} catch (e) {
				console.warn('[previewShop] 加载用户信息失败', e);
			} finally {
				// 统计接口在 profile 之后串行加载：loadUserInfo 会整体替换 userInfo，
				// 并行时先到的统计数据会被 profile 响应覆盖
				this.loadShopStats();
			}
		},

		/** 加载店铺统计数据（参照 user.vue checkPushStatus / loadShopVisitCount，同源接口）：
		 *  /user/profile 不返回统计字段，需单独拉取：
		 *  1. GET /product/dynamic/stats?userId= → 上新/总数（res.success + res.data）
		 *  2. GET /user/shop/visit-count?userId= → 人气（res.code === 200 + res.data 数字） */
		async loadShopStats() {
			if (!this.userId) return;
			try {
				const [statsRes, visitRes] = await Promise.all([
					this.$get('/product/dynamic/stats', { userId: this.userId }, {
						showLoading: false,
						showError: false,
						// 新账号尚未创建店铺时统计接口会返回业务 404，不报错（与 user.vue 一致）
						resolveOnBusinessError: true,
					}),
					this.$get('/user/shop/visit-count', { userId: Number(this.userId) || this.userId }, {
						showLoading: false,
						showError: false,
						resolveOnBusinessError: true,
					}),
				]);
				const patch = {};
				if (statsRes && statsRes.success && statsRes.data) {
					patch.pushStatus = {
						...(this.userInfo.pushStatus || {}),
						// 归一化为 number 再存（同 user.vue applyShopHeaderStats）：接口可能返回字符串数字，
						// 直接存原始值会被兜底逻辑 typeof !== 'number' 打成 0
						todayDynamicCount: this.normalizeShopStatValue(statsRes.data.todayDynamicCount),
						totalDynamicCount: this.normalizeShopStatValue(statsRes.data.totalDynamicCount),
					};
				}
				if (visitRes && visitRes.code === 200) {
					const visit = this.normalizeShopStatValue(visitRes.data);
					if (visit !== null) {
						patch.shopVisitCount = visit;
					}
				}
				if (Object.keys(patch).length > 0) {
					this.userInfo = { ...this.userInfo, ...patch };
				}
			} catch (e) {
				console.warn('[editShopInfo] 加载店铺统计失败', e);
			} finally {
				// 与 user.vue fallbackMissingShopStatsToZero 一致：未取到真实数值的统计项置 0
				const ps = this.userInfo.pushStatus || {};
				this.userInfo = {
					...this.userInfo,
					pushStatus: {
						...ps,
						todayDynamicCount: typeof ps.todayDynamicCount === 'number' ? ps.todayDynamicCount : 0,
						totalDynamicCount: typeof ps.totalDynamicCount === 'number' ? ps.totalDynamicCount : 0,
					},
					shopVisitCount: typeof this.userInfo.shopVisitCount === 'number' ? this.userInfo.shopVisitCount : 0,
				};
			}
		},
	},
};
</script>

<style scoped lang="scss">
.page { min-height: 100vh; background: #f5f6f7; }

/* ===== 顶部形象区：default 风格（参照 ShopDecorateView） ===== */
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
.shop-header-empty {
	position: absolute;
	left: 0;
	top: 0;
	right: 0;
	bottom: 0;
	z-index: 0;
	display: flex;
	align-items: center;
	justify-content: center;
}
.shop-header-empty-text {
	font-size: 28rpx;
	color: #b0b6bc;
}
.navbar {
	position: fixed;
	top: 0;
	left: 0;
	right: 0;
	z-index: 3;
}
.navbar-row { height: 88rpx; display: flex; align-items: center; justify-content: space-between; padding: 0 24rpx; }
.nav-left { width: 80rpx; height: 88rpx; display: flex; align-items: center; }
.nav-right { height: 88rpx; display: flex; align-items: center; gap: 6rpx; }
.nav-right-text { font-size: 26rpx; color: #1a1a1a; }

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
/* 头像修改：包裹容器 + 右下角相机角标 */
.user-info .avatar-wrap {
	position: relative;
	width: 60px;
	height: 60px;
	flex-shrink: 0;
}
.user-info .avatar-edit-badge {
	position: absolute;
	right: 0;
	bottom: 0;
	width: 18px;
	height: 18px;
	border-radius: 50%;
	background: rgba(0, 0, 0, 0.55);
	border: 1px solid #fff;
	display: flex;
	align-items: center;
	justify-content: center;
}
.user-info .info-content {
	flex: 1;
	margin-left: 10px;
	color: #fff;
}
.nickname-row { display: flex; align-items: center; gap: 8rpx; }
.user-info .nickname {
	font-size: 16px;
	font-weight: bold;
}
/* 昵称可修改：紧跟名称的编辑小图标（点击拉起编辑弹窗） */
.nickname-edit-badge {
	width: 34rpx;
	height: 34rpx;
	border-radius: 50%;
	background: rgba(0, 0, 0, 0.25);
	display: flex;
	align-items: center;
	justify-content: center;
}
.badge-icon { width: 34rpx; height: 34rpx; }
.badge-icon--wx { width: 36rpx; height: 20rpx; }
/* 与 ShopDecorateView .user-info .status 一致；布局（flex/gap/margin-top）由模板行内 style 覆盖 */
.user-info .status {
	font-size: 12px;
	display: block;
	margin-top: 3px;
}

/* ===== 内容卡片 ===== */
.content { padding: 20rpx 24rpx 0; position: relative; z-index: 2; }
.card {
	background: #ffffff;
	border-radius: 20rpx;
	padding: 0 28rpx;
	margin-bottom: 20rpx;
	box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
}
.cell {
	display: flex;
	align-items: center;
	padding: 28rpx 0;
}
.cell--active { background: #f5f6f7; }
.cell-icon {
	flex-shrink: 0;
	width: 44rpx;
	height: 44rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	margin-right: 24rpx;
}
.cell-left { flex: 1; min-width: 0; }
.cell-title-row { display: flex; align-items: center; justify-content: space-between; }
.cell-title { flex-shrink: 0; font-size: 32rpx; font-weight: 500; color: #1a1a1a; }
/* 右侧值区域允许收缩（min-width:0），超长内容由 .action-txt 省略号截断，避免挤压左侧标题变形 */
.cell-arrow-text { display: flex; align-items: center; gap: 8rpx; min-width: 0; }
.action-txt { font-size: 28rpx; color: #999; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.action-txt.done { color: #1a1a1a; }
.action-txt.link { color: #2f7bd8; }
.action-txt.empty { color: #ff9800; }
/* 发货地址：左侧留白放在外层容器（clamp 元素自身不能带 padding，否则部分 WebKit 下省略号不渲染） */
.cell-arrow-text--addr { padding-left: 48rpx; }
.action-txt.addr-wrap {
	flex: 1;
	min-width: 0;
	white-space: normal;
	word-break: break-all;
	text-align: right;
	line-height: 40rpx;
	display: -webkit-box;
	-webkit-box-orient: vertical;
	-webkit-line-clamp: 2;
	overflow: hidden;
	text-overflow: ellipsis;
}
.cell-sub { display: block; margin-top: 16rpx; font-size: 26rpx; color: #b0b6bc; }
.link-row { display: flex; align-items: center; gap: 16rpx; margin-top: 16rpx; }
.link-text {
	flex: 1;
	font-size: 26rpx;
	color: #8a949e;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}
.copy-btn {
	display: flex;
	align-items: center;
	gap: 4rpx;
	padding: 8rpx 16rpx;
	background: #f5f6f7;
	border-radius: 16rpx;
}
.copy-btn-text { font-size: 24rpx; color: #8a949e; }
.divider {
	height: 1rpx;
	background: #f0f0f0;
	margin-left: 68rpx;
}

.bottom-space { padding-bottom: calc(40rpx + env(safe-area-inset-bottom)); }

/* ===== 编辑弹窗 ===== */
.edit-popup { padding: 40rpx 32rpx calc(40rpx + env(safe-area-inset-bottom)); }
.edit-popup-title { text-align: center; font-size: 32rpx; font-weight: 600; color: #1a1a1a; margin-bottom: 30rpx; }
.edit-input {
	background: #f5f6f7; border-radius: 14rpx;
	height: 90rpx; padding: 0 24rpx;
	font-size: 30rpx; color: #333;
	margin-bottom: 30rpx;
}
.edit-confirm {
	margin: 0;
	border: 0;
	height: 92rpx; border-radius: 46rpx;
	background: #42c36b; color: #ffffff;
	font-size: 32rpx; font-weight: 600;
	display: flex; align-items: center; justify-content: center;
}
.edit-confirm::after { border: none; }

/* 公告模块（参照 ShopDecorateView，仅展示） */
.announcement-wrap {
	/* 下方间距由 .content 的 padding-top(20rpx) 提供，避免叠加过大 */
	margin: 16rpx 24rpx 0;
	background-color: #fff5e6;
	border-radius: 16rpx;
	overflow: hidden;
}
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
.announcement-link {
	background-color: #ffffff;
	border-radius: 16rpx;
	padding: 20rpx 24rpx;
}
.announcement-link-text {
	font-size: 28rpx;
	color: #7EC8E3;
	line-height: 1.5;
	word-break: break-word;
	white-space: pre-wrap;
	display: block;
}
</style>
