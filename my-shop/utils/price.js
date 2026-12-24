import { getCurrentUserId } from './contact.js'

const parsePriceUsers = (raw) => {
	if (raw === undefined || raw === null) return []
	if (Array.isArray(raw)) return raw
	if (typeof raw === 'string') {
		try {
			const parsed = JSON.parse(raw)
			return Array.isArray(parsed) ? parsed : []
		} catch (e) {
			return []
		}
	}
	return []
}

export const isPriceVisible = (priceType, priceUsers, currentUserId, ownerUserId) => {
	if (currentUserId && ownerUserId && String(currentUserId) === String(ownerUserId)) {
		return true
	}
	// 商品权限与 setViewer、后台一致：1公开、2私密、3标签可见、4标签排除。
	// 客户标签成员资格由后台判断，不能将标签ID与当前用户ID比较。
	const type = priceType === undefined || priceType === null ? 1 : Number(priceType)
	switch (type) {
		case 1:
			return true
		case 2:
		case 3:
			return false
		case 4:
			return parsePriceUsers(priceUsers).length === 0
		default:
			return false
	}
}

export const resolvePriceVisibility = (product, priceKey = 'price', currentUserId, ownerUserId) => {
	if (!product) return { visible: true, price: null, type: 1, users: [] }
	const typeKey = `${priceKey}Type`
	const usersKey = `${priceKey}Users`
	const directObj = product[priceKey]
	let type = 1
	let users = []
	if (directObj && typeof directObj === 'object' && directObj.type !== undefined) {
		type = directObj.type ?? 1
		users = directObj.users ?? []
	} else {
		type = product[typeKey] ?? 1
		users = parsePriceUsers(product[usersKey])
	}
	const cu = currentUserId ?? getCurrentUserId()
	const owner = ownerUserId ?? product.createUserId ?? product.ownerId
	const visible = typeof product[`${priceKey}Visible`] === 'boolean'
		? product[`${priceKey}Visible`]
		: isPriceVisible(type, users, cu, owner)
	return { visible, type, users }
}

export const resolveRemarkVisibility = (product, currentUserId, ownerUserId) => {
	if (!product) return { visible: true, type: 1, users: [] }
	let type = 1
	let users = []
	if (product.remark && typeof product.remark === 'object' && product.remark.type !== undefined) {
		type = product.remark.type ?? 1
		users = product.remark.users ?? []
	} else {
		type = product.remarkType ?? 1
		users = parsePriceUsers(product.remarkUsers)
	}
	const cu = currentUserId ?? getCurrentUserId()
	const owner = ownerUserId ?? product.createUserId ?? product.ownerId
	const visible = typeof product.remarkVisible === 'boolean'
		? product.remarkVisible
		: isPriceVisible(type, users, cu, owner)
	return { visible, type, users }
}

export const getDisplayPriceText = (item, { respectVisibility = false, currentUserId, ownerUserId } = {}) => {
	if (!item) return ''
	const pickTextValue = (raw) => {
		if (raw === undefined || raw === null) return ''
		if (typeof raw === 'object') {
			const v = raw && (raw.price !== undefined ? raw.price : (raw.value !== undefined ? raw.value : null))
			if (v === undefined || v === null) return ''
			if (typeof v === 'object') return ''
			return String(v).trim()
		}
		return String(raw).trim()
	}

	const displayPriceText = pickTextValue(item.displayPrice)
	// displayPriceLabel 标识后台已按访客身份选择并授权的显示价。
	if (item.displayPriceLabel && Object.prototype.hasOwnProperty.call(item, 'displayPrice')) {
		return displayPriceText
	}
	if (displayPriceText) {
		if (respectVisibility) {
			const vis = resolvePriceVisibility(item, 'price', currentUserId, ownerUserId)
			if (!vis.visible) return ''
		}
		return displayPriceText
	}

	const priceText = pickTextValue(item.price)
	if (priceText) {
		if (respectVisibility) {
			const vis = resolvePriceVisibility(item, 'price', currentUserId, ownerUserId)
			if (!vis.visible) return ''
		}
		return priceText
	}
	return ''
}

export const getActivePriceKey = (displayPriceLabel) => {
	const label = displayPriceLabel ? String(displayPriceLabel).trim() : ''
	switch (label) {
		case '售价':
			return 'price'
		case '拿货价':
			return 'price1'
		case '批发价':
			return 'price2'
		case '打包价':
			return 'price3'
		case '代发价':
			return 'price4'
		default:
			return 'price'
	}
}

export const parseFirstNumber = (value) => {
	if (value === undefined || value === null) return null
	if (typeof value === 'number') return Number.isFinite(value) ? value : null
	const s = String(value).trim()
	if (!s) return null
	const match = s.match(/[0-9]+(\.[0-9]+)?/)
	if (!match) return null
	const n = Number(match[0])
	return Number.isFinite(n) ? n : null
}