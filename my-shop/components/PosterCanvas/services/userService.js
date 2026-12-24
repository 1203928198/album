/**
 * 用户服务
 * 负责：用户信息获取/刷新、头像/昵称解析、店铺链接、分享文案
 */

/**
 * 解析用户头像地址（兼容多种字段）
 * @param {Object} user
 * @param {string} uploadUrl 上传地址，用于拼接 avatarName
 * @returns {string}
 */
export function resolveAvatarUrl(user = {}, uploadUrl = '') {
	if (!user || typeof user !== 'object') return ''
	return user.userAvatar
		|| user.avatarUrl
		|| user.avatar
		|| (user.avatarName && uploadUrl ? `${uploadUrl}${String(user.avatarName).replace(/\/uploads\//g, '')}` : '')
		|| ''
}

/**
 * 解析用户昵称（兼容多种字段）
 * @param {Object} user
 * @returns {string}
 */
export function resolveNickname(user = {}) {
	if (!user || typeof user !== 'object') return ''
	return user.nickname || user.userName || user.username || user.name || ''
}

/**
 * 从服务端刷新用户信息并缓存
 * @param {Function} httpGet 请求方法，如 this.$get
 * @param {Object|null} store Vuex store 实例
 * @param {Object} options
 * @param {string} options.uploadUrl
 * @returns {Promise<Object>}
 */
export async function loadUserInfo(httpGet, store, options = {}) {
	if (typeof httpGet !== 'function') {
		console.error('[userService] loadUserInfo 需要传入 httpGet 请求函数')
		return getUserInfo(store, options)
	}
	try {
		const data = await httpGet('/user/profile', {}, { showLoading: false })
		if (data && data.data) {
			const avatarUrl = resolveAvatarUrl(data.data, options.uploadUrl)
			const nickname = resolveNickname(data.data)
			const userInfo = {
				...data.data,
				userAvatar: avatarUrl,
				nickname: nickname
			}
			uni.setStorageSync('userInfo', userInfo)
			return userInfo
		}
	} catch (err) {
		console.error('[userService] 加载用户信息失败:', err)
	}
	return getUserInfo(store, options)
}

/**
 * 获取当前用户信息
 * @param {Object|null} store Vuex store 实例
 * @param {Object} options
 * @param {string} options.uploadUrl
 * @returns {Object}
 */
export function getUserInfo(store, options = {}) {
	let userInfo = {}
	try {
		if (store && store.state && store.state.userInfo) {
			userInfo = store.state.userInfo
		}
	} catch (e) {}
	if (!userInfo || !resolveNickname(userInfo)) {
		try {
			const stored = uni.getStorageSync('userInfo')
			if (stored && typeof stored === 'object') {
				userInfo = stored
			} else if (stored) {
				userInfo = JSON.parse(stored)
			}
		} catch (e) {}
	}
	return {
		...userInfo,
		userAvatar: resolveAvatarUrl(userInfo, options.uploadUrl),
		nickname: resolveNickname(userInfo)
	}
}

/**
 * 获取店铺分享链接
 * @param {Object} userInfo
 * @param {string|number} userId
 * @returns {string}
 */
export function getShopShareLink(userInfo = {}, userId = '') {
	const shopLink = userInfo && userInfo.shopLink ? String(userInfo.shopLink).trim() : ''
	if (shopLink) return shopLink
	if (userId) return `/subpages/user/user?userId=${userId}`
	return ''
}

/**
 * 获取商品分享文案。
 *
 * <p>需求：「修复小程序商品链接跳转聚合页」。改动前 `withLink=true` 时这里会拼一条写死的
 * `#小程序://微云潮品批发/这家店……/5XY2DnoZVJfGs0l`——判断条件是 shopLink 是否存在，
 * 但拼进去的内容与当前商品、与 shopLink 都毫无关系，导致所有商品共用同一条链接。</p>
 *
 * <p>为什么现在不再拼链接：微信 `#小程序://` 短链的第一段必须是**小程序正式名称**，
 * 而名称只有微信侧才知道；前端硬编码名称一旦与小程序后台不一致，链接就打不开。
 * 现在改为由后端调微信官方 genwxashortlink 接口生成（见 ProductSharePanel 的
 * 「小程序链接」渠道），微信按 accessToken 识别小程序，前后端都不再需要名称。</p>
 *
 * <p>因此本函数是同步的纯文案函数，**只产出标题与价格**，不再附带短链；
 * 需要带链接的场景请调用后端 `/shop/generate-short-link`（或批量版
 * `/shop/generate-short-links`），把拿到的短链通过 {@code options.link} 传进来。</p>
 *
 * <p>【2026-10-31 变更｜需求「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、
 * 复制链接能力」·批量分享路径】新增 {@code options.link} 参数。</p>
 *
 * <p>背景：上一轮为了"不再跳聚合页"把这里拼链接的代码整段删掉了（删得对，因为那条链接是写死的），
 * 但删除后「文案带链接」勾选项变成了空开关——用户勾了之后文案里什么都没有。现在的口径是：
 * 链接由后端按<b>每个商品</b>生成（落点是该商品详情页），调用方拿到后以 {@code link} 传入，
 * 这里只负责把它拼到文案末尾。这样既不会再现"所有商品同一条链接"的问题，
 * 又能让"文案带链接"真正生效。</p>
 *
 * @param {Object} product 商品对象
 * @param {Object} [options]
 * @param {boolean} [options.withLink] 保留参数以兼容历史调用方，本函数不再据此拼任何链接
 * @param {string} [options.shopLink] 保留参数以兼容历史调用方
 * @param {string} [options.link] 已由后端生成的该商品短链；有值且非空时拼到文案末尾
 * @returns {string} 分享文案（商品名 + 可选价格 + 可选短链）
 */
export function getProductShareText(product, options = {}) {
	if (!product) return ''
	const name = product.name || product.description || ''
	const price = product.price
	let text = name
	if (price !== null && price !== undefined && price !== '') {
		const num = typeof price === 'number' ? price : parseFloat(price)
		if (!isNaN(num) && num > 0) {
			text += `\n￥${num.toFixed(2)}`
		}
	}
	// options.withLink 已不在此处拼接短链：短链必须由后端 genwxashortlink 生成，
	// 前端手拼会因小程序名称不匹配而失效（详见函数注释）。
	//
	// 2026-10-31：改为拼接调用方传入的、由后端生成的逐商品短链。
	// 只做 trim 与去空校验，不做任何格式加工——短链格式由微信保证，前端再动就会打不开。
	const link = options && options.link ? String(options.link).trim() : ''
	if (link) {
		text += `\n${link}`
	}
	return text
}
