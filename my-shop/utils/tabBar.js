/**
 * TabBar 相关工具
 * 微信小程序规定：showTabBar/hideTabBar 只能在当前页面为 TabBar 页时调用，否则会报 showTabBar:fail not TabBar page
 */

const TAB_BAR_PATHS = [
	'pages/index/index',
	'pages/friend/friend',
	'pages/ShoppingCart/ShoppingCart',
	'pages/mailbox/mailbox',
	'pages/mine/mine'
];

const WORKBENCH_PATH = 'subpages/account/workbench';
const STOREFRONT_PATH = 'subpages/user/storefront';
const tabIcons = ['dynamic', 'friend', 'cart', 'info', 'user', 'shop', 'dynamic'];
export const APP_TABS = [...TAB_BAR_PATHS, STOREFRONT_PATH, WORKBENCH_PATH].map((path, index) => ({
	path,
	text: ['动态', '好友', '购物车', '信箱', '我的', '店铺', '工作台'][index],
	icon: `/static/tabbar/${tabIcons[index]}.png`,
	activeIcon: `/static/tabbar/${tabIcons[index]}_active.png`
}));

// 由各页的 AppTabBar 观察同一对象，跨页更新角标和全屏显示状态。
export const customTabBarState = { visible: true, mailboxUnread: 0 };
let navigationPending = false;
let interceptorsInstalled = false;
let hidingNativeBar = false;

function currentRoute() {
	const pages = getCurrentPages();
	const page = pages[pages.length - 1];
	return String(page && (page.route || (page.$page && page.$page.fullPath)) || '').replace(/^\//, '').split('?')[0];
}

function hideNativeBar() {
	if (!isTabBarPage()) return;
	hidingNativeBar = true;
	try { uni.hideTabBar({ animation: false, fail: () => {} }); }
	finally { hidingNativeBar = false; }
}

export function syncAppTabBarOnShow() {
	if (!APP_TABS.some(item => item.path === currentRoute())) return;
	navigationPending = false;
	customTabBarState.visible = true;
	if (!uni.getStorageSync('token')) customTabBarState.mailboxUnread = 0;
	hideNativeBar();
}

export function navigateAppTab(path) {
	const route = String(path || '').replace(/^\//, '');
	if (!APP_TABS.some(item => item.path === route) || route === currentRoute() || navigationPending) return;
	navigationPending = true;
	const options = {
		url: '/' + route,
		complete: () => { navigationPending = false; },
		fail: () => {
			uni.$emit('APP_TAB_NAVIGATION_FAILED', { from: currentRoute(), to: route });
			uni.showToast({ title: '页面打开失败，请重试', icon: 'none' });
		}
	};
	try {
		// 在原生路由开始前让当前页暂停加载，避免请求回写挤占切页过程。
		uni.$emit('APP_TAB_LEAVING', { from: currentRoute(), to: route });
		// 分包入口以重定向作平级切换，避免 navigateTo 的右侧推入转场。
		if (route === WORKBENCH_PATH || route === STOREFRONT_PATH) uni.redirectTo(options);
		else uni.switchTab(options);
	} catch (error) {
		navigationPending = false;
		options.fail();
	}
}

export function installAppTabBar() {
	if (interceptorsInstalled) return;
	interceptorsInstalled = true;
	// 复用既有全屏/弹窗的 showTabBar、hideTabBar 调用，同时保持原生底栏隐藏。
	uni.addInterceptor('showTabBar', {
		invoke() {
			customTabBarState.visible = true;
			hideNativeBar();
			return false;
		}
	});
	uni.addInterceptor('hideTabBar', {
		invoke() {
			if (!hidingNativeBar) customTabBarState.visible = false;
			if (!isTabBarPage()) return false;
		}
	});
	uni.$on('ACCOUNT_CONTEXT_CHANGED', () => { customTabBarState.mailboxUnread = 0; });
}

/**
 * 判断当前页面是否为 TabBar 页面
 * @returns {boolean}
 */
export function isTabBarPage() {
	try {
		const pages = getCurrentPages();
		const cur = pages[pages.length - 1];
		const route = cur && (cur.route || (cur.$page && cur.$page.fullPath));
		if (!route) return false;
		const normalized = route.replace(/^\//, '').split('?')[0];
		return TAB_BAR_PATHS.some(p => normalized === p || normalized === p.replace(/^\//, ''));
	} catch (e) {
		return false;
	}
}

/**
 * 信箱未读数量展示: 信箱 Tab 未读角标。
 *
 * <p>tabBar 顺序见 pages.json：0 首页 / 1 好友 / 2 购物车 / 3 信箱 / 4 我的。
 * 非 tabBar 页调用 setTabBarBadge 会报 fail，这里统一吞掉异常，
 * 只在当前是 tabBar 页时由调用方触发即可。</p>
 *
 * @param {Number} count 未读数，<=0 时清除角标
 */
export const MAILBOX_TAB_INDEX = 3;

export function setMailboxUnreadBadge(count) {
	const unread = Math.max(0, Math.floor(Number(count) || 0));
	customTabBarState.mailboxUnread = unread;
	if (!isTabBarPage()) return;
	try {
		if (unread > 0) {
			uni.setTabBarBadge({
				index: MAILBOX_TAB_INDEX,
				text: unread > 99 ? '99+' : String(unread),
				fail: () => {}
			});
		} else {
			uni.removeTabBarBadge({
				index: MAILBOX_TAB_INDEX,
				fail: () => {}
			});
		}
	} catch (e) {
		// 非 tabBar 页 / 平台不支持：忽略即可，不影响业务
	}
}

/**
 * 信箱未读角标的「全局同步」入口。
 * <p>失败静默：角标是辅助信息，不能因为接口抖动弹错误。</p>
 *
 * @param {Object} options
 * @param {Function} options.get      注入的 GET 方法（App.vue 里用 http.js 的 get）
 * @param {Number} options.audience   透传给后端的公告对象（1=买家，2=卖家），可选
 * @returns {Promise<Number>} 同步后的未读总数
 */
export async function syncMailboxUnreadBadge(options = {}) {
	const getter = options.get;
	if (typeof getter !== 'function') return 0;
	if (!uni.getStorageSync('token')) {
		// 未登录：清掉可能残留的角标（退出登录后不清会一直挂着旧数字）
		setMailboxUnreadBadge(0);
		return 0;
	}
	try {
		const token = uni.getStorageSync('token');
		const accountId = uni.getStorageSync('id');
		const params = {};
		if (options.audience) params.audience = options.audience;
		const res = await getter('/inbox/stats', params, { showLoading: false, showError: false });
		if (token !== uni.getStorageSync('token') || accountId !== uni.getStorageSync('id')) return 0;
		if (!res || res.code !== 200 || !res.data) return 0;
		const unread = Number(res.data.unreadCount) || 0;
		setMailboxUnreadBadge(unread);
		return unread;
	} catch (e) {
		return 0;
	}
}

/** 清除信箱角标（退出登录时调用，避免残留脏数字） */
export function clearMailboxUnreadBadge() {
	setMailboxUnreadBadge(0);
}
