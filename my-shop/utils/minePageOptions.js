// Shared page state and business actions; UI components and styles stay in their pages.
import { rememberCurrentAccount } from "@/utils/accountSessions.js";
import featureEntriesMixin from '@/utils/featureEntries.js';
import badgeImagesMixin from '@/utils/badgeImages.js';
import { readMineNavbar } from '@/utils/mineNavbar.js';
import { appendFxUserId } from '@/utils/shareUtil.js';
import { buildShareShopUrl } from '@/utils/shareShopSession.js';
import { loadShareConfig, resolveShopShareCard } from '@/utils/shareConfig.js';
// 客服配置（管理端可配联系方式/客服跳转链接，configType = CUSTOMER_SERVICE）
import { loadCustomerServiceConfig, openCustomerService } from '@/utils/customerServiceConfig.js';
import {
	uploadUrl
} from '@/utils/BaseUrl';
import { normalizeImageUrl } from '@/utils/imageUrl.js';
import { prefetchAlbumData } from '@/utils/albumPrefetch.js';
import {
	mapState,
	mapActions
} from "vuex";
import { getStorageOverview } from "@/api/storage.js";
// 同步加速套餐权益状态（需求：新增套餐续费业务逻辑）
import { getMySyncBoost } from "@/api/syncBoost.js";
import { isGrantActive, toLocalMidnight } from "@/utils/syncBoostRenew.js";
import { promptStorageFull } from '@/utils/storageQuotaPrompt.js';

const DEFAULT_MINE_BANNER_URL = normalizeImageUrl(
	'/api/files/images/public/mine-banner.png',
	uploadUrl
);

// 卖家统计占位数据：首帧就渲染 5 列，接口回来后只换数值。
// 之前无缓存时 statsData 为空数组，首屏只有「更多」，数据回来后整行重新排版，看起来就是“变形”。
const EMPTY_SELLER_STATS = [
	{ value: '0.00', label: '销售额' },
	{ value: '0', label: '新增粉丝' },
	{ value: '0', label: '成交订单' },
	{ value: '0.00', label: '待结算额' },
	{ value: '0', label: '售后投诉' }
];
const emptySellerStats = () => EMPTY_SELLER_STATS.map(item => ({ ...item }));

export default {
    mixins: [badgeImagesMixin, featureEntriesMixin],
	data() {

		const cachedUserInfo = uni.getStorageSync('userInfo');
		let initialUserInfo = {};
		if (cachedUserInfo && typeof cachedUserInfo === 'object') {
			let userAvatar = cachedUserInfo.avatarUrl || cachedUserInfo.userAvatar || cachedUserInfo.defaultAvatarUrl || '';
			if (!userAvatar && cachedUserInfo.avatarName) {
				const avatarName = String(cachedUserInfo.avatarName);
				userAvatar = /^https?:\/\//i.test(avatarName)
					? avatarName
					: `${uploadUrl}${avatarName.replace(/\/uploads\//g, '')}`;
			}
			initialUserInfo = {
				...cachedUserInfo,
				userAvatar: userAvatar
			};
		}
		return {
			showLoginGuide: false, // 确保这个存在且默认值为false
			shareModalReady: false, // 延迟挂载，避免 FLOW 渲染错误
			loginGuideTitle: "请先登录",
			loginGuideDesc: "登录后即可查看完整内容和好友动态",
			showNicknamePopup: false,
			nicknameInput: '',
			bannerSrc: DEFAULT_MINE_BANNER_URL,
			bannerMounted: true, // 图片组件挂载开关：src 切换时先卸载再重新挂载，规避微信真机 image 组件不重新加载的问题
			bannerMountKey: 0, // 重挂载序号：每次重挂载递增，作为 :key 强制生成全新原生 image 实例
			bannerLoadRetries: 0, // 图片挂载后未触发 load 的兜底重试次数
			bannerEverLoaded: false, // 本页面会话内是否已成功加载过一次，用于首次可见时强制重挂载
			bannerRatio: 0.1302, // 广告横幅宽高比(height/width)：默认图 430x56 约 7.7:1，首帧按真实比例占位，防变形
			mineBannerRequestVersion: 0,
			shopTheme: 'catalog', // 店铺风格: catalog-看货版, classic-经典H5
			...readMineNavbar(), // 首帧预留状态栏与导航栏，避免初始高度为0。
			userInfo: initialUserInfo, // 用户信息
			// 绑定状态
			hasPhone: false, // 是否已绑定手机号
			hasWechat: false, // 是否已绑定微信
			currentPackageName: '', // 当前套餐名称
			currentPackageIconUrl: '', // 当前套餐图标URL
			memberRemainingDays: 0, // 会员剩余天数
			// —— 同步加速套餐（需求：新增套餐续费业务逻辑）——
			// 旧逻辑里这个入口的按钮文案写死「立即开通」，老用户每次进来都要点进去才知道自己买过，
			// 现在把 /sync-boost/my 的权益状态带到首页，直接显示「立即续费」+ 剩余天数。
			syncBoostInfo: null, // 当前加速权益 { level, levelText, expireTime, remainingDays }
			syncBoostLoading: false,
			showExpireReminder: false, // 是否显示到期提醒弹窗
			showStorageQuota: false,
			storageUsedBytes: 0,
			storageTotalBytes: 0,
			showDownloadPopup: false, // 网页版弹窗
			showFollowPopup: false, // 关注公众号弹窗
			downloadConfig: {
				title: '网页版',
				description: '更稳定、更快捷的管理体验',
				imageUrl: '/static/logo.jpg',
				downloadUrl: 'https://pc.szwego.com',
				buttonText: '复制网页链接',
				isEnabled: 1
			},
			followConfig: {
				title: '关注公众号',
				guideText: '长按识别二维码关注公众号\n获取最新动态与专属优惠',
				qrCodeUrl: '/static/qrcode.png',
				isEnabled: 1
			},
			followQrCodeVersion: '',
			followQrCodeSource: '',
			marketingConfigTimer: null,
			// - 空闲时每 5 秒拉 2 个营销配置接口（约 24 次/分钟）纯属浪费，改为 60 秒；
			//   弹窗打开期间仍按 1 秒刷新（见 marketingConfigActiveRefreshMs）
			marketingConfigRefreshMs: 60000,
			marketingConfigActiveRefreshMs: 1000,
			marketingConfigCurrentRefreshMs: 0,
			marketingConfigLoading: false,
			statsData: (() => {
				try {
					const cachedStats = uni.getStorageSync('mine_seller_stats_cache');
					return Array.isArray(cachedStats) && cachedStats.length ? cachedStats : emptySellerStats();
				} catch (e) {
					return emptySellerStats();
				}
			})(),
			orderItems: [{
				icon: "https://qaw.wwyxc.xyz/api/files/images/public/mine1.png",
				text: "待付款",
			},
			{
				icon: "https://qaw.wwyxc.xyz/api/files/images/public/mine2.png",
				text: "待发货",
			},
			{
				icon: "https://qaw.wwyxc.xyz/api/files/images/public/mine3.png",
				text: "已发货",
			},
			{
				icon: "https://qaw.wwyxc.xyz/api/files/images/public/mine4.png",
				text: "退款/售后",
			},
			],
			otherItems: [
				// {
				// 	icon: "https://qaw.wwyxc.xyz/api/files/images/public/mine5.png",
				// 	text: "素材抓图",
				// },
				// 价格管理：已移到「更多应用 - 商品经营」
				// 原因：本区块是 4 列网格，现为 8 项（4×2）刚好整齐，插入后变 9 项会挤出第三行且只剩「更多应用」一个；
				// 另 mine6.png 在 qaw 域名下已 404（无图标），更多应用页统一用 uView 图标不受影响
				// {
				// 	icon: "https://qaw.wwyxc.xyz/api/files/images/public/mine6.png",
				// 	text: "价格管理",
				// 	to: `/subpages/shop/MerchandiseMaterials/priceControl/priceControl`,
				// },
				// 系统设置已隐藏
				// {
				// 	icon: "https://qaw.wwyxc.xyz/api/files/images/public/setting.png",
				// 	text: "系统设置",
				// 	to: `/subpages/mine/settings/settings`,
				// },
				{
					icon: "https://qaw.wwyxc.xyz/api/files/images/public/address.png",
					text: "发货/退货地址",
					to: `/subpages/shop/AddressList/AddressList`,
				},
				{
					icon: "https://qaw.wwyxc.xyz/api/files/images/public/recycle.png",
					text: "回收站",
					to: `/subpages/shop/recycle/recycle`,
				},
				{
					icon: "https://qaw.wwyxc.xyz/api/files/images/public/2026/03/25/efd7d451a69a4e409838685f029e78f7.png",
					text: "素材同步",
					featureKey: 'materialSync',
					to: `/subpages/shop/moveProducts/index`,
				},
				{
					icon: "reload",
					text: "同步状态",
					to: `/subpages/mine/vectorSync/vectorSync`,
					isUicon: true,
					color: "#555"
				},
				{
					// 商品 ES 同步统计（本人视角，口径与管理端「ES同步统计」一致）
					icon: "file-text-fill",
					text: "ES同步统计",
					to: `/subpages/mine/esSyncStats/esSyncStats`,
					isUicon: true,
					color: "#555"
				},
				{
					icon: "",
					text: "网页版",
					action: "download",
					isUicon: true,
					isComputerIcon: true,
					color: "#555"
				},
				{
					icon: "weixin-fill",
					text: "关注公众号",
					action: "follow",
					isUicon: true,
					color: "#555"
				},
				{
					// uView 1.x 图标集（uview-ui/iconfont.css，共 217 个）无 chart/bar/pie 类图表图标，
					// 使用 grid-fill 表达「更多应用」入口；
					// 备选：file-text-fill（报表）、order（明细）
					icon: "grid-fill",
					text: "更多应用",
					to: `/subpages/mine/moreApps/moreApps`,
					isUicon: true,
					color: "#555"
				},
				// {
				// 	icon: "https://qaw.wwyxc.xyz/api/files/images/public/mine5.png",
				// 	text: "客户标签",
				// 	to: `/subpages/shop/customerTag/list`,
				// },
				// {
				// 	icon: 'https://qaw.wwyxc.xyz/api/files/images/public/mine6.png',
				// 	text: '营销策略'
				// },
				// {
				// 	icon: 'https://qaw.wwyxc.xyz/api/files/images/public/mine7.png',
				// 	text: '批量分享'
				// },
				// {
				// 	icon: 'https://qaw.wwyxc.xyz/api/files/images/public/mine8.png',
				// 	text: '分享中心'
				// }
			],
			albumPrefetching: false,
			albumPrefetchLastAt: 0,
			albumPrefetchTimer: null,
		};
	},
	computed: {
		...mapState(["isSeller"]),
		// 导航右侧图标距离：微信小程序需避开胶囊按钮（rightSafeArea>0），
		// 其他端返回空串，沿用 CSS 里的 right: 20rpx
		navIconsStyle() {
			return this.rightSafeArea > 0 ? `right:${this.rightSafeArea}px` : '';
		},
		// 用户头像，后端返回字段为 avatarUrl，兼容旧字段 userAvatar/defaultAvatarUrl
		avatarUrl() {
			if (!this.userInfo) return '';
			return this.userInfo.avatarUrl || this.userInfo.userAvatar || this.userInfo.defaultAvatarUrl || '';
		},
		/**
		 * 是否持有未过期的同步加速权益（需求：新增套餐续费业务逻辑）。
		 *
		 * 不能只判 syncBoostInfo 是否存在：/sync-boost/my 理论上只返回未过期记录，
		 * 但一旦后端口径变化或本地时间偏差，就得把已失效权益显示成"剩余 N 天"，
		 * 老用户会以为自己还在有效期内，从而漏掉续费。所以这里复用
		 * utils/syncBoostRenew.js 的 isGrantActive 做二次兜底判断，
		 * 与 syncBoost.vue 的 hasActiveBoost 完全同一套口径。
		 */
		hasActiveSyncBoost() {
			if (!this.syncBoostInfo) return false
			return isGrantActive(toLocalMidnight(this.syncBoostInfo.expireTime))
		},
		// 判断用户是否为VIP
		isVip() {
			return (
				this.userInfo &&
				this.userInfo.isVip === 1 &&
				this.userInfo.vipExpireTime
			);
		},
		// 格式化VIP到期日期
		formatVipExpireDate() {
			if (!this.userInfo || !this.userInfo.vipExpireTime) {
				return '';
			}
			try {
				const date = new Date(this.userInfo.vipExpireTime);
				if (isNaN(date.getTime())) {
					return '';
				}
				const year = date.getFullYear();
				const month = String(date.getMonth() + 1).padStart(2, '0');
				const day = String(date.getDate()).padStart(2, '0');
				return `${year}-${month}-${day}`;
			} catch (e) {
				return '';
			}
		},
		shouldShowOneClickSetNickname() {
			return !!uni.getStorageSync('token') && !!this.userInfo && this.userInfo.nickname === '微信用户'
		},
		displayNickname() {
			if (this.userInfo && this.userInfo.nickname) {
				return this.userInfo.nickname;
			}
			return uni.getStorageSync('token') ? '' : '未登录';
		},
		displayUserId() {
			const info = this.userInfo || {};
			return info.userId || info.id || uni.getStorageSync('id') || '';
		},
		shareStats() {
			return {
				newCount: 0,
				hotCount: 0
			};
		},
		followQrCodeUrl() {
			const normalized = normalizeImageUrl(this.followConfig.qrCodeUrl, uploadUrl) || '/static/qrcode.png';
			return this.appendCacheVersion(normalized, this.followQrCodeVersion);
		},
		normalizedDownloadTitle() {
			return this.downloadConfig.title === '下载客户端' ? '网页版' : this.downloadConfig.title;
		},
		normalizedDownloadButtonText() {
			if (this.downloadConfig.buttonText === '复制下载链接' || this.downloadConfig.buttonText === '复制网页链接') {
				return '复制网页版链接';
			}
			return this.downloadConfig.buttonText || '复制网页版链接';
		},
		showDownloadEntry() {
			return Number(this.downloadConfig.isEnabled) === 1;
		},
		showFollowEntry() {
			return Number(this.followConfig.isEnabled) === 1;
		},
		visibleOtherItems() {
			return (this.otherItems || []).filter(item => {
				if (item.featureKey && !this.featureEntryEnabled(item.featureKey)) return false;
				if (item.action === 'download') return this.showDownloadEntry;
				if (item.action === 'follow') return this.showFollowEntry;
				return true;
			});
		},
		shareProductImages() {
			// 获取最近上传的 3 个商品作为分享预览图
			if (this.userInfo && this.userInfo.userId) {
				// 取 dynamicList 中的前 3 个商品的图片
				return (this.dynamicList || [])
					.slice(0, 3)
					.map(item => {
						const img = item.image || item.imageUrl || item.pic || (item.imageList ? (typeof item.imageList === 'string' ? JSON.parse(item.imageList)[0] : item.imageList[0]) : '');
						return img;
					})
					.filter(Boolean);
			}
			return [];
		},
		isMarketingPopupOpen() {
			return !!(this.showFollowPopup || this.showDownloadPopup);
		}
	},
	watch: {
		showFollowPopup(val) {
			this.updateMarketingConfigPollingMode();
			if (val) this.loadMarketingConfigs();
		},
		showDownloadPopup(val) {
			this.updateMarketingConfigPollingMode();
			if (val) this.loadMarketingConfigs();
		},
		// 卖家横幅首次可见时强制重挂载一次：规避微信真机「首次进入时 src 未变 / 组件首帧挂载」
		// 偶发不加载，确保广告图第一次进入页面就能正常显示
		isSeller(val) {
			if (val && !this.bannerEverLoaded) {
				this.remountBanner();
			}
		}
	},
	onLoad() {
		this.calculateNavBarHeight();
	},
	onReady() {
		setTimeout(() => { this.shareModalReady = true; }, 100);
	},
	onShareAppMessage(res) {
		const userId = uni.getStorageSync('id') || (this.userInfo && this.userInfo.userId) || '';
		const shopLink = this.userInfo && this.userInfo.shopLink
			? String(this.userInfo.shopLink).trim()
			: '';
		const sharePath = userId
			? appendFxUserId(buildShareShopUrl('/subpages/user/user', { userId, shopLink }))
			: appendFxUserId('/pages/index/index');
		const defaultTitle = '来逛逛我的相册，肯定有你喜欢的宝贝！看上联系我~';
		// 分享文案/封面统一口径（utils/shareConfig.js#resolveShopShareCard）：
		// 用户自定义封面/文案 > 管理端配置（SHARE → shop）> 弹窗 Canvas 卡片/默认文案 > 店铺头像 > 默认图。
		// 原先是「弹窗 Canvas 卡片 > 管理端配置」，管理端改完封面不生效，看着"不对"。
		const dataset = res && res.from === 'button' && res.target ? (res.target.dataset || {}) : {};
		const shopShareCard = resolveShopShareCard({
			modal: this.$refs && this.$refs.shareModal,
			datasetTitle: dataset.title,
			datasetImage: dataset.img,
			shopName: (this.userInfo && this.userInfo.nickname) || '',
			fallbackTitle: defaultTitle,
			fallbackImage: (this.userInfo && this.userInfo.userAvatar) || '/static/logo.jpg'
		});
		return {
			title: shopShareCard.title,
			path: sharePath,
			imageUrl: shopShareCard.imageUrl
		};
	},
	onShow() {
		this.calculateNavBarHeight();
		rememberCurrentAccount();
		/*
		 * 【2026-10-26 新增·2026-10-30 合并移植】进入「我的」页时把买卖家身份与服务端对齐一次。
		 *
		 * 背景：store.state.isSeller 默认 true（卖家），此前没有任何地方在冷启动后从服务端
		 * sys_user_pref.view_mode 恢复它 —— 买家冷启动后本页按卖家渲染（切换按钮文案、卖家专属
		 * 区块全都出现），而「信箱 → 官方通知」按服务端 view_mode=buy 过滤，出现「界面是卖家、
		 * 公告是买家」的错位（甲方 2026-10-26 反馈）。
		 *
		 * 合并说明：9.10websock 把本页 options 抽到本模块（修主包体积），genter 侧这段同步逻辑
		 * 原本写在页面内联 options 里，合并时移植到这里，避免功能缺失。
		 * 该 action 内部按 sellerStatusSynced 只同步一次（切换身份成功后也会置位），
		 * 不会每次进页面都多打一次 /user/view-mode；失败时保持本地现值，不阻断页面。
		 */
		if (uni.getStorageSync('token') && this.$store) {
			this.$store.dispatch('syncSellerStatusFromServer').catch((e) => {
				console.warn('[我的] 同步买卖家身份失败:', e);
			});
		}
		if (uni.getStorageSync('token')) {
			this.$post('/wallet/balance/sync', {}, { showLoading: false, showError: false })
				.then(res => { if (res.code === 200) uni.$emit('wallet-balance-synced'); })
				.catch(error => console.error('钱包余额同步失败:', error));
		}
		try { uni.showTabBar({ animation: false }); } catch (e) { }

		// 安全关闭可能存在的 loading（防止卡住）- 多次调用确保关闭
		try {
			uni.hideLoading();
			uni.hideLoading();
			uni.hideLoading();
		} catch (e) { }

		// 先恢复本地缓存，避免首屏短暂闪出未登录态
		this.restoreCachedUserInfo();
		// 获取用户信息
		this.info();
		this.scheduleAlbumPrefetch();
		// 加载卖家统计数据
		this.loadSellerStatistics();
		// 加载会员状态（获取套餐名称）
		this.loadMembershipStatus();
		// 同步加速套餐权益（买家不展示该入口，见模板 v-if="isSeller"）
		if (this.isSeller) this.loadSyncBoostStatus();
		this.checkStorageQuota();
		// 店铺风格只被已隐藏的风格切换区块（v-if="false"）使用，不再每次进页面都请求 /shop
		// 预取分享配置（管理端可配），供同步的 onShareAppMessage 使用
		loadShareConfig((url, params, options) => this.$get(url, params, options));
		// 预取客服配置（管理端可配联系方式/客服跳转链接），供客服入口点击时直接分流
		loadCustomerServiceConfig((url, params, options) => this.$get(url, params, options));
		// 加载绑定状态
		this.loadBindStatus();
		// 加载营销配置
		this.loadMarketingConfigs();
		this.updateMarketingConfigPollingMode();

		// 初始挂载不会走 remountBanner（bannerMounted 默认 true），若这一次原生挂载偶发不触发
		// load 就会一直空白。这里在首次显示且尚未成功加载时，把横幅纳入兜底重试轨道。
		if (this.isSeller && !this.bannerEverLoaded && !this.bannerMounted) {
			this.remountBanner();
		}
	},
	onHide() {
		this.stopMarketingConfigPolling();
	},
	onUnload() {
		this.stopMarketingConfigPolling();
		// 页面销毁时清理横幅重挂载/兜底定时器，避免卸载后仍触发状态更新
		if (this.bannerReloadTimer) clearTimeout(this.bannerReloadTimer);
		if (this.bannerWatchdogTimer) clearTimeout(this.bannerWatchdogTimer);
	},
	methods: {
		updateMineBanner(candidateUrl) {
			const candidate = candidateUrl === undefined || candidateUrl === null
				? ''
				: String(candidateUrl).trim();
			if (!candidate || candidate === DEFAULT_MINE_BANNER_URL) {
				this.setMineBanner(DEFAULT_MINE_BANNER_URL);
				return;
			}

			const requestVersion = ++this.mineBannerRequestVersion;
			uni.getImageInfo({
				src: candidate,
				success: (info) => {
					if (requestVersion === this.mineBannerRequestVersion) {
						// 先按新图真实宽高比更新容器占位，避免图片替换时高度突变造成变形
						if (info && info.width && info.height) {
							this.bannerRatio = info.height / info.width;
						}
						this.setMineBanner(candidate);
					}
				},
				fail: (error) => {
					if (requestVersion === this.mineBannerRequestVersion) {
						this.setMineBanner(DEFAULT_MINE_BANNER_URL);
					}
					console.warn('[我的] 广告横幅加载失败，继续使用默认图片:', candidate, error);
				}
			});
		},
		setMineBanner(src) {
			// 地址未变且已显示，无需重建
			if (this.bannerSrc === src && this.bannerMounted) return;
			this.bannerSrc = src;
			this.remountBanner();
		},
		// 先卸载再延迟挂载，强制原生 image 组件以新地址重新创建加载，
		// 规避微信真机首次进入时 src 快速切换导致图片不加载的问题
		remountBanner() {
			if (this.bannerReloadTimer) clearTimeout(this.bannerReloadTimer);
			if (this.bannerWatchdogTimer) clearTimeout(this.bannerWatchdogTimer);
			this.bannerMounted = false;
			this.bannerMountKey += 1; // 每次重挂载生成全新组件实例，即使 src 相同也会强制原生重新加载
			this.bannerReloadTimer = setTimeout(() => {
					this.bannerReloadTimer = null;
					this.bannerMounted = true;
					// 兜底：挂载后 2 秒内未触发 load，判定为偶发未重新加载，自动重挂载（最多 5 次）
					this.bannerWatchdogTimer = setTimeout(() => {
						this.bannerWatchdogTimer = null;
						if (this.bannerLoadRetries < 5) {
							this.bannerLoadRetries += 1;
							this.remountBanner();
						}
					}, 2000);
				}, 60);
		},
		handleMineBannerError() {
			if (this.bannerSrc !== DEFAULT_MINE_BANNER_URL) {
				this.mineBannerRequestVersion += 1;
				this.setMineBanner(DEFAULT_MINE_BANNER_URL);
			}
		},
		handleBannerLoad(e) {
			// 仅当前展示的图片生效，避免旧图 load 事件晚到覆盖容器比例造成变形
			const currentTarget = (e && e.currentTarget) || {};
			const loadedSrc = (currentTarget.dataset && currentTarget.dataset.src) || '';
			if (loadedSrc && loadedSrc !== this.bannerSrc) return;
			this.bannerEverLoaded = true;
			// 图片加载成功：取消兜底重试定时器并重置重试计数
			if (this.bannerWatchdogTimer) {
				clearTimeout(this.bannerWatchdogTimer);
				this.bannerWatchdogTimer = null;
			}
			this.bannerLoadRetries = 0;
			const detail = (e && e.detail) || {};
			if (detail.width && detail.height) {
				this.bannerRatio = detail.height / detail.width;
			}
		},

		restoreCachedUserInfo() {
			const cachedUserInfo = uni.getStorageSync('userInfo');
			if (!cachedUserInfo || typeof cachedUserInfo !== 'object') return;

			let userAvatar = cachedUserInfo.avatarUrl || cachedUserInfo.userAvatar || cachedUserInfo.defaultAvatarUrl || '';
			if (!userAvatar && cachedUserInfo.avatarName) {
				const avatarName = String(cachedUserInfo.avatarName);
				userAvatar = /^https?:\/\//i.test(avatarName)
					? avatarName
					: `${uploadUrl}${avatarName.replace(/\/uploads\//g, '')}`;
			}

			this.userInfo = {
				...this.userInfo,
				...cachedUserInfo,
				userAvatar: userAvatar
			};

			try {
				const cachedStats = uni.getStorageSync('mine_seller_stats_cache');
				if (Array.isArray(cachedStats) && cachedStats.length) {
					this.statsData = cachedStats;
				}
			} catch (e) {}
		},
		copyUserId() {
			const id = this.displayUserId;
			if (!id) return;
			uni.setClipboardData({ data: String(id) });
		},
		// 下拉刷新入口
		async refreshData() {
			const userInfo = uni.getStorageSync('userInfo');
			if (!userInfo || !userInfo.userId) return;
			try {
				const data = await this.$get('/user/profile', {}, { showLoading: false });
				if (data && data.data) {

					// 优先用 API 返回的头像，没有则保留当前已有头像，初始才用后端默认头像
					let avatarUrl = data.data.avatarUrl
						|| data.data.userAvatar
						|| (data.data.avatarName ? `${uploadUrl}${data.data.avatarName.replace(/\/uploads\//g, '')}` : '')
						|| data.data.defaultAvatarUrl
						|| this.userInfo.avatarUrl
						|| this.userInfo.userAvatar
						|| this.userInfo.defaultAvatarUrl;
					this.userInfo = { ...this.userInfo, ...data.data, userAvatar: avatarUrl };
				}
			} catch (e) {}
		},
		// 加载营销配置
		// - 两个配置接口并行请求（原来串行，首屏要等两个 RTT）；
		// - 同一时刻只允许一轮请求，避免轮询和弹窗刷新叠加出重复查询
		async loadMarketingConfigs() {
			if (this.marketingConfigLoading) return;
			this.marketingConfigLoading = true;
			try {
				const requestVersion = Date.now();
				const [downloadRes, followRes] = await Promise.all([
					// 加载客户端下载配置
					this.$get('/marketing-config/CLIENT_DOWNLOAD', {
						_t: requestVersion
					}, { showLoading: false }).catch(() => null),
					// 加载公众号关注配置
					this.$get('/marketing-config/WECHAT_FOLLOW', {
						_t: requestVersion
					}, { showLoading: false }).catch(() => null)
				]);
				if (downloadRes && downloadRes.code === 200 && downloadRes.data) {
					this.downloadConfig.isEnabled = Number(downloadRes.data.isEnabled) === 1 ? 1 : 0;
					if (downloadRes.data.configContent) {
						const content = JSON.parse(downloadRes.data.configContent);
						this.downloadConfig = { ...this.downloadConfig, ...content };
						if (this.downloadConfig.title === '下载客户端') {
							this.downloadConfig.title = '网页版';
						}
						if (this.downloadConfig.buttonText === '复制下载链接') {
							this.downloadConfig.buttonText = '复制网页链接';
						}
					}
					if (!this.showDownloadEntry) {
						this.showDownloadPopup = false;
					}
				}

				if (followRes && followRes.code === 200 && followRes.data) {
					this.followConfig.isEnabled = Number(followRes.data.isEnabled) === 1 ? 1 : 0;
					if (followRes.data.configContent) {
						const content = JSON.parse(followRes.data.configContent);
						const nextQrCodeSource = content.qrCodeUrl || '';
						if (this.followQrCodeSource !== nextQrCodeSource) {
							this.followQrCodeSource = nextQrCodeSource;
							this.followQrCodeVersion = requestVersion;
						}
						this.followConfig = { ...this.followConfig, ...content };
					}
					if (!this.showFollowEntry) {
						this.showFollowPopup = false;
					}
				}
			} catch (e) {
				console.error('加载营销配置失败:', e);
			} finally {
				this.marketingConfigLoading = false;
			}
		},
		appendCacheVersion(url, version) {
			if (!url || !version || !/^https?:\/\//i.test(url)) return url;
			const separator = url.includes('?') ? '&' : '?';
			return `${url}${separator}v=${version}`;
		},
		startMarketingConfigPolling(intervalMs) {
			if (!intervalMs) return;
			if (this.marketingConfigTimer && this.marketingConfigCurrentRefreshMs === intervalMs) {
				return;
			}
			this.stopMarketingConfigPolling();
			this.marketingConfigCurrentRefreshMs = intervalMs;
			this.marketingConfigTimer = setInterval(() => {
				this.loadMarketingConfigs();
			}, intervalMs);
		},
		stopMarketingConfigPolling() {
			if (this.marketingConfigTimer) {
				clearInterval(this.marketingConfigTimer);
				this.marketingConfigTimer = null;
			}
			this.marketingConfigCurrentRefreshMs = 0;
		},
		updateMarketingConfigPollingMode() {
			const intervalMs = this.isMarketingPopupOpen
				? this.marketingConfigActiveRefreshMs
				: this.marketingConfigRefreshMs;
			this.startMarketingConfigPolling(intervalMs);
		},
		scheduleAlbumPrefetch() {
			try {
				if (this.albumPrefetchTimer) {
					clearTimeout(this.albumPrefetchTimer);
					this.albumPrefetchTimer = null;
				}
				this.albumPrefetchTimer = setTimeout(() => {
					const userId = this.userInfo && (this.userInfo.userId || this.userInfo.id);
					prefetchAlbumData(userId);
				}, 350);
			} catch (e) {
			}
		},
		async checkStorageQuota() {
			try {
				const token = uni.getStorageSync('token');
				if (!token) return;
				const lastAt = Number(uni.getStorageSync('mine_quota_alert_at') || 0);
				if (lastAt && Date.now() - lastAt < 6 * 60 * 60 * 1000) return;
				const res = await getStorageOverview();
				if (!(res && res.code === 200 && res.data)) return;
				const used = Number(res.data.usedBytes || 0);
				const total = Number(res.data.totalBytes || 0);
				if (total > 0 && used >= total) {
					this.storageUsedBytes = used;
					this.storageTotalBytes = total;
					// 云空间已满：统一弹 VIP 弹窗引导扩容（去扩容 / 先去清理）；
					// 页面没挂 VipRelease 时退回带进度条的「存储空间不足」弹窗
					const popupOpened = promptStorageFull(this, {
						content: '云空间已满，清理或扩容后可继续上传'
					});
					if (!popupOpened) {
						this.showStorageQuota = true;
					}
					uni.setStorageSync('mine_quota_alert_at', Date.now());
				}
			} catch (e) {}
		},
		/**
		 * 加载会员状态
		 * 获取当前套餐名称
		 */
		async loadMembershipStatus() {
			try {
				const token = uni.getStorageSync('token');
				if (!token) return;

				const res = await this.$get('/membership/status', {}, {
					showLoading: false
				});

				if (res && res.code === 200 && res.data) {
					this.currentPackageName = res.data.currentPackageName || '';
					this.currentPackageIconUrl = res.data.currentPackageIconUrl || '';
					this.memberRemainingDays = res.data.remainingDays || 0;
					// 检查是否需要显示到期提醒
					this.checkExpireReminder();
				}
			} catch (error) {
				console.error('[我的] 加载会员状态失败:', error);
			}
		},

		/**
		 * 加载同步加速套餐权益（需求：新增套餐续费业务逻辑）
		 *
		 * 作用：让「我的」页的同步加速入口能显示「立即续费」而不是永远「立即开通」。
		 * 数据只来自 GET /sync-boost/my（与同步加速套餐页同一接口），不做本地缓存——
		 * onShow 时刷新一次，用户在套餐页续费后返回这里能立刻看到新状态。
		 *
		 * 失败策略：**静默降级**。取不到就保留上一次的 syncBoostInfo（首次失败则为 null），
		 * 界面回退成原来的「立即开通」。绝不能因为这个接口挂了就在首屏弹错误提示
		 * （它不是首屏主流程）。
		 */
		async loadSyncBoostStatus() {
			if (this.syncBoostLoading) return;
			this.syncBoostLoading = true;
			try {
				const res = await getMySyncBoost();
				if (res && res.code === 200 && res.data) {
					this.syncBoostInfo = {
						level: res.data.level,
						levelText: res.data.levelText,
						// 原始 expireTime 原样保留：计算属性要交给 isGrantActive 判断有效性，
						// 这里不预先截断成日期字符串，避免漏掉"今天到期"这种临期场景。
						expireTime: res.data.expireTime || '',
						remainingDays: res.data.remainingDays
					};
				} else {
					// data 为空 = 无生效中的权益（含 401 未登录），都按未开通处理
					this.syncBoostInfo = null;
				}
			} catch (e) {
				// 网络异常等：不动已有状态，保持上一次结果，避免接口抖一下入口文案就跳变
				console.warn('[我的] 加载同步加速套餐状态失败:', e);
			} finally {
				this.syncBoostLoading = false;
			}
		},

		/**
		 * 检查是否需要显示会员到期提醒
		 * 条件：是VIP、剩余天数 <= 90天、用户未选择"不再提醒"
		 */
		checkExpireReminder() {
			if (!this.isVip) return;
			if (this.memberRemainingDays <= 0 || this.memberRemainingDays > 90) return;

			// 检查用户是否选择了"不再提醒"
			const noRemind = uni.getStorageSync('vip_expire_no_remind');
			if (noRemind) return;

			this.showExpireReminder = true;
		},

		/** 关闭到期提醒弹窗 */
		closeExpireReminder() {
			this.showExpireReminder = false;
		},

		/** 不再提醒 */
		neverRemindExpire() {
			uni.setStorageSync('vip_expire_no_remind', true);
			this.showExpireReminder = false;
			uni.showToast({ title: '已关闭提醒', icon: 'none' });
		},

		/** 去续费 */
		goRenew() {
			this.showExpireReminder = false;
			this.vipBtn();
		},

		// checkLoginAndShowGuide() {
		// 	const token = uni.getStorageSync('token');

		// 	if (!token) {
		// 	  this.showLoginGuide = true;
		// 	  this.loginGuideTitle = '请先登录';
		// 	  this.loginGuideDesc = '登录后即可继续操作';
		// 	  return false;
		// 	}

		// 	return true;
		// },

		checkLoginWithDesc(desc = '登录后即可继续操作') {
			const token = uni.getStorageSync('token');

			// if (!token) {
			// 	this.showLoginGuide = true;
			// 	this.loginGuideTitle = '请先登录';
			// 	this.loginGuideDesc = desc;
			// 	return false;
			// }

			return true;
		},
		oneClickSetNickname() {
			if (!this.checkLoginWithDesc('登录后即可设置昵称')) return;
			this.nicknameInput = ''
			this.showNicknamePopup = true
		},
		async submitNickname() {
			const nextNickname = (this.nicknameInput || '').trim()
			if (!nextNickname) {
				uni.showToast({
					title: '请输入昵称',
					icon: 'none'
				})
				return
			}

			try {
				uni.showLoading({
					title: '设置中...',
					mask: true
				})

				await this.$post('/user/profile', {
					nickname: nextNickname
				}, {
					showLoading: false
				})

				const storageUserInfo = uni.getStorageSync('userInfo') || {}
				uni.setStorageSync('userInfo', {
					...storageUserInfo,
					nickname: nextNickname
				})

				this.userInfo = {
					...this.userInfo,
					nickname: nextNickname
				}
				this.showNicknamePopup = false
				await this.info()
				uni.showToast({
					title: '设置成功',
					icon: 'success'
				})
			} catch (e) {
				uni.showToast({
					title: '设置失败',
					icon: 'none'
				})
			} finally {
				try {
					uni.hideLoading()
				} catch (e) { }
			}
		},
		checkLoginStatus() {
			const token = uni.getStorageSync('token');
			const userInfo = uni.getStorageSync('userInfo');

			console.log('[首页] 检查登录状态 - token:', token ? '存在' : '不存在', 'userInfo:', userInfo ? '存在' : '不存在');

			// ✅ 修复：增加更严格的判断条件，同时检查token和userInfo
			// 只有当两者都不存在时才认为未登录
			if (!token && !userInfo) {
				console.log('[首页] 未登录，显示登录引导');
				// 未登录，显示登录引导
				this.showLoginGuide = true;
				this.loginGuideTitle = '请先登录';
				this.loginGuideDesc = '登录后即可查看完整内容和好友动态';
			} else if (token) {
				// ✅ 有token就认为已登录，隐藏登录引导
				console.log('[首页] 已登录，隐藏登录引导');
				this.showLoginGuide = false;
			} else {
				// ✅ 边界情况：有userInfo但没token，可能是token刚保存，延迟再检查一次
				console.log('[首页] 边界情况：有userInfo但没token，延迟再检查');
				setTimeout(() => {
					const retryToken = uni.getStorageSync('token');
					if (!retryToken) {
						console.log('[首页] 二次检查仍无token，显示登录引导');
						this.showLoginGuide = true;
					} else {
						console.log('[首页] 二次检查发现token，隐藏登录引导');
						this.showLoginGuide = false;
					}
				}, 500);
			}
		},
		// 登录成功处理
		handleLoginSuccess() {
			// 登录成功后隐藏弹窗并加载数据
			this.showLoginGuide = false;
			this.loadFollowData();
		},
		openSharePoster() {
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			// 跳转到新的二维码分享页面
			uni.navigateTo({
				url: '/subpages/mine/qrcode/qrcodeShare'
			});
		},
		/**
		 * 编辑个性签名
		 * 跳转到个人信息编辑页面，用户可以编辑 memo 字段
		 */
		editSignature() {
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			uni.navigateTo({
				url: '/subpages/shop/decorateShop/editShopInfo'
			});
		},
		...mapActions(["toggleSellerStatus"]),
		// 打开店铺链接设置页
		async showShopLink() {
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			const vipOk = await this.$refs.vip_release.getconfig('相册网址');
			if (!vipOk) return;
			uni.navigateTo({
				url: '/subpages/mine/shopLink/shopLink'
			});
		},

		// 复制下载链接
		copyDownloadLink() {
			const downloadUrl = this.downloadConfig.downloadUrl || 'https://pc.szwego.com';
			uni.setClipboardData({
				data: downloadUrl,
				success: () => {
					uni.showToast({
						title: "复制成功",
						icon: "success",
					});
				}
			});
		},

		// 保存公众号二维码
		saveQrcode() {
			const qrCodeUrl = this.followQrCodeUrl || '/static/qrcode.png';
			const isRemoteUrl = /^https?:\/\//i.test(qrCodeUrl);
			uni.showLoading({
				title: '保存中...'
			});
			const saveToAlbum = (filePath) => {
				uni.saveImageToPhotosAlbum({
					filePath,
					success: () => {
						uni.showToast({
							title: '保存成功',
							icon: 'success',
							duration: 2500
						});
					},
					fail: (err) => {
						console.error('保存失败:', err);
						uni.showToast({
							title: '保存失败',
							icon: 'none'
						});
					},
					complete: () => {
						uni.hideLoading();
					}
				});
			};

			if (isRemoteUrl) {
				uni.downloadFile({
					url: qrCodeUrl,
					success: (res) => {
						if (res.statusCode === 200 && res.tempFilePath) {
							saveToAlbum(res.tempFilePath);
							return;
						}
						console.error('下载二维码失败:', res);
						uni.hideLoading();
						uni.showToast({
							title: '下载二维码失败',
							icon: 'none'
						});
					},
					fail: (err) => {
						console.error('下载二维码失败:', err);
						uni.hideLoading();
						uni.showToast({
							title: '下载二维码失败',
							icon: 'none'
						});
					}
				});
				return;
			}

			uni.getImageInfo({
				src: qrCodeUrl,
				success: (image) => {
					saveToAlbum(image.path);
				},
				fail: (err) => {
					console.error('获取图片信息失败:', err);
					uni.showToast({
						title: '获取图片失败',
						icon: 'none'
					});
				},
				complete: () => {
					uni.hideLoading();
				}
			});
		},

		// 切换店铺风格
		async switchShopTheme(theme) {
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			if (this.shopTheme === theme) return;

			try {
				uni.showLoading({ title: '切换中...' });
				const res = await this.$post('/shop/update', { theme: theme });
				uni.hideLoading();

				if (res.success) {
					this.shopTheme = theme;
					uni.showToast({
						title: theme === 'catalog' ? '已切换为看货版' : '已切换为经典H5',
						icon: 'success'
					});
				} else {
					uni.showToast({ title: res.message || '切换失败', icon: 'none' });
				}
			} catch (error) {
				uni.hideLoading();
				console.error('切换店铺风格失败:', error);
				uni.showToast({ title: '切换失败', icon: 'none' });
			}
		},

		calculateNavBarHeight() {
			Object.assign(this, readMineNavbar());
		},
		goToUser(item) {
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			const userId = this.userInfo && this.userInfo.userId;
			prefetchAlbumData(userId);
			uni.navigateTo({
				url: `/subpages/user/user?userId=${userId}`,
			});
		},
		goorder(index) {
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			uni.navigateTo({
				url: `/subpages/order/order?index=${index}`,
			});
		},
		async goOther(item) {
			if (item.featureKey && !this.allowFeatureEntry(item.featureKey)) return;
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			if (item.to) {
				uni.navigateTo({
					url: item.to,
				});
				return;
			}
			if (item.action === 'download') {
				// 先开弹窗再异步刷新配置，不要等待API返回，提升弹窗响应速度
				this.showDownloadPopup = true;
				// 后台静默刷新，避免无配置的情况
				this.loadMarketingConfigs().catch(() => {});
				return;
			}
			if (item.action === 'follow') {
				// 先开弹窗再异步刷新配置，不要等待API返回，提升弹窗响应速度
				this.showFollowPopup = true;
				// 后台静默刷新，避免无配置的情况
				this.loadMarketingConfigs().catch(() => {});
				return;
			}
			uni.navigateTo({
				url: `/subpages/mine/others/material-collect`,
			});
		},
		// 买家端 - 地址管理
		goToAddressManage() {
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			uni.navigateTo({
				url: '/subpages/mine/address/address-list?addressType=0'
			});
		},
		async moreDataBtnTwo(url) {
			// 检查VIP权益（含套餐权益校验）
			const vipOk = await this.$refs.vip_release.getconfig('数据查看');
			if (!vipOk) return;
			uni.navigateTo({
				url,
			});
		},
		moreDataBtn(url) {
			// if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			uni.navigateTo({
				url,
			});

		},
		// 客服入口：管理端配置了「客服跳转链接」(marketing-config/CUSTOMER_SERVICE.serviceUrl) 时优先跳配置链接，
		// 未配置则走站内客服页，保持原有行为兜底
		onCustomerServiceTap() {
			const opened = openCustomerService();
			if (!opened) {
				uni.navigateTo({
					url: '/subpages/mine/others/customer-service',
				});
			}
		},
		vipBtn() {
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			uni.navigateTo({
				url: "/subpages/mine/vipmember/vipmember",
				success: () => {
					console.log("跳转到会员开通页面");
				},
				fail: (err) => {
					console.error("跳转失败", err);
					uni.showToast({
						title: "页面跳转失败",
						icon: "none",
					});
				},
			});
		},
		goSyncBoost() {
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			uni.navigateTo({
				url: "/subpages/mine/syncBoost/syncBoost",
				success: () => {
					console.log("跳转到同步加速套餐页面");
				},
				fail: (err) => {
					console.error("跳转失败", err);
					uni.showToast({
						title: "页面跳转失败",
						icon: "none",
					});
				},
			});
		},
		/* 切换买卖家身份*/
		changeRool() {
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			/*
			 * 【2026-10-26 修复·2026-10-30 合并移植】原实现 `this.isSeller = !this.isSeller` 是无效赋值：
			 * isSeller 来自 computed 里的 mapState(["isSeller"])，只读、没有 setter，赋值会触发 Vue 警告
			 * 且不会改变任何状态，更不会把身份同步到服务端。
			 * 现改为调用模板实际使用的 store action（toggleSellerStatus 内部：乐观更新本地 →
			 * 推送 /user/view-mode 并等待确认 → 失败回滚 + toast），与顶部「切换买家/切换卖家」一致。
			 */
			this.toggleSellerStatus(!this.isSeller);
		},
		goBack() {
			if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			uni.navigateBack();
		},
		// 加载绑定状态
		loadBindStatus() {
			try {
				// 从 storage 读取绑定状态
				const hasPhone = uni.getStorageSync('hasPhone');

				// 只有当 storage 中有值时才使用，否则保持默认值
				if (hasPhone !== undefined && hasPhone !== null) {
					this.hasPhone = hasPhone;
				}
			} catch (e) {
				console.error('[我的] 加载绑定状态失败:', e);
			}
		},
		// 格式化手机号显示
		formatPhone(phone) {
			if (!phone || phone.length !== 11) return phone;
			return phone.substring(0, 3) + '****' + phone.substring(7);
		},
		// 处理手机号绑定点击
		handlePhoneBind() {
			if (this.hasPhone) {
				// 已绑定，显示详情
				uni.showToast({
					title: '已绑定：' + this.formatPhone(this.userInfo.phone || ''),
					icon: 'none'
				});
			} else {
				// 未绑定，跳转绑定页面
				uni.navigateTo({
					url: '/subpages/account/bindPhone'
				});
			}
		},
		// 获取用户信息
		async info() {
			try {
				const data = await this.$get("/user/profile", {}, {
					showLoading: false,
				});

				if (data && data.data) {
					// 优先用 API 返回的头像，没有则用后端默认头像
					let avatarUrl = data.data.avatarUrl
						|| data.data.userAvatar
						|| (data.data.avatarName ? `${uploadUrl}${data.data.avatarName.replace(/\/uploads\//g, '')}` : '')
						|| data.data.defaultAvatarUrl
						|| '';

					// 更新用户信息，直接设置最终的头像URL，避免闪烁
					this.userInfo = {
						...data.data,
						userAvatar: avatarUrl
					};
					uni.setStorageSync('userInfo', this.userInfo);
					// 后端域名迁移期间横幅文件可能尚未同步。先验证新地址，失败时保留已显示的默认图，避免闪现后留白。
					this.updateMineBanner(data.data.mineBannerUrl);

					// 根据服务器返回的用户信息更新绑定状态
					if (data.data.phone) {
						this.hasPhone = true;
					}
				}
			} catch (err) {
				console.error('[mine] 获取用户信息失败:', err);
			}
		},

		// 加载卖家统计数据
		async loadSellerStatistics() {
			// if (!this.checkLoginWithDesc('登录后即可查看详情')) return;
			try {
				const res = await this.$get('/user/seller/statistics', {}, {
					showLoading: false
				});

				if (res.code === 200 && res.data) {
					this.statsData = [{
						value: res.data.salesAmount || "0",
						label: "销售额"
					},
					{
						value: res.data.newFollowers || "0",
						label: "新增粉丝"
					},
					{
						value: res.data.completedOrders || "0",
						label: "成交订单"
					},
					{
						value: res.data.pendingSettlement || "0",
						label: "待结算额"
					},
					{
						value: res.data.complaints || "0",
						label: "售后投诉"
					}
					];
					try {
						uni.setStorageSync('mine_seller_stats_cache', this.statsData);
					} catch (e) {}
				}
			} catch (error) {
				console.error('加载卖家统计失败:', error);
				if (this.statsData && this.statsData.length) return;
				this.statsData = emptySellerStats();
			}
		},

	},
};
