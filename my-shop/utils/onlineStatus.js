import { initWebSocket, getWebSocketService } from '@/utils/websocket.js'
import { wsUrl } from '@/utils/BaseUrl.js'

let bridgeReady = false
let subscribed = false

function appState() {
	const app = getApp()
	if (!app.globalData) app.globalData = {}
	if (!app.globalData.onlineUsers) app.globalData.onlineUsers = new Set()
	if (!app.globalData.wsOnlineFlags) app.globalData.wsOnlineFlags = Object.create(null)
	return app.globalData
}

export function normalizeOnlineUserId(id) {
	if (id === undefined || id === null || id === '') return ''
	return String(id)
}

export function friendUserId(friend) {
	if (!friend) return ''
	return normalizeOnlineUserId(friend.userId || friend.followUserId || friend.id)
}

export function isApiMarkedOnline(friend) {
	if (!friend) return false
	return friend.isOnline === true || Number(friend.isOnline) === 1
		|| friend.online === true || Number(friend.online) === 1
		|| Number(friend.onlineStatus) === 1
}

export function applyWsOnlinePayload(payload) {
	if (!payload) return null
	let type = String(payload.type || '').toUpperCase()
	if (type !== 'ONLINE' && type !== 'OFFLINE') {
		if (payload.online === true) type = 'ONLINE'
		else if (payload.online === false) type = 'OFFLINE'
		else return null
	}
	const targetUserId = normalizeOnlineUserId(payload.userId || payload.user_id)
	if (!targetUserId) return null
	const online = type === 'ONLINE'
	const { onlineUsers, wsOnlineFlags } = appState()
	wsOnlineFlags[targetUserId] = online
	if (online) onlineUsers.add(targetUserId)
	else onlineUsers.delete(targetUserId)
	const event = { userId: targetUserId, online, type }
	uni.$emit('user-status-change', event)
	return event
}

export function mergeFriendOnlineFlags(list, setter) {
	const { onlineUsers, wsOnlineFlags } = appState()
	;(list || []).forEach((friend) => {
		if (!friend) return
		const sid = friendUserId(friend)
		let online
		if (sid && Object.prototype.hasOwnProperty.call(wsOnlineFlags, sid)) {
			online = !!wsOnlineFlags[sid]
		} else {
			online = isApiMarkedOnline(friend)
			if (sid && online) onlineUsers.add(sid)
		}
		if (typeof setter === 'function') {
			setter(friend, 'isOnline', online)
			setter(friend, 'onlineStatus', online ? 1 : 0)
		} else {
			friend.isOnline = online
			friend.onlineStatus = online ? 1 : 0
		}
	})
	return list
}

function onWsEnvelope(message) {
	const dest = String((message && message.destination) || '')
	const payload = (message && message.payload) || message
	if (dest.indexOf('user-status') >= 0 || (payload && (payload.type === 'ONLINE' || payload.type === 'OFFLINE' || payload.online === true || payload.online === false))) {
		applyWsOnlinePayload(payload)
	}
}

export function initOnlineStatusBridge() {
	if (bridgeReady) return
	bridgeReady = true
	uni.$on('websocket:message', onWsEnvelope)
	uni.$on('websocket:connected', () => {
		if (subscribed) return
		try {
			getWebSocketService().subscribe('/topic/user-status', onWsEnvelope)
			subscribed = true
		} catch (e) { /* ignore */ }
	})
	if (uni.getStorageSync('token') && wsUrl) {
		try {
			initWebSocket(wsUrl)
		} catch (e) { /* ignore */ }
	}
}
