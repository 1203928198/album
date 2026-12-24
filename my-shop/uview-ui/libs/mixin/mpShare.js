import { appendFxUserId, appendFxUserIdToQuery } from '@/utils/shareUtil.js'

module.exports = {
	onLoad() {
		// 设置默认的转发参数
		this.$u.mpShare = {
			title: '', // 默认为小程序名称
			path: '', // 默认为当前页面路径
			imageUrl: '' // 默认为当前页面的截图
		}
	},
	onShareAppMessage() {
		const share = Object.assign({}, this.$u.mpShare)
		if (share.path) {
			share.path = appendFxUserId(share.path)
			// 添加 from=share 参数，用于接收端触发自动关注
			if (!share.path.includes('from=share')) {
				share.path += (share.path.includes('?') ? '&' : '?') + 'from=share'
			}
		}
		return share
	},
	// #ifdef MP-WEIXIN
	onShareTimeline() {
		const share = Object.assign({}, this.$u.mpShare)
		if (share.query) {
			share.query = appendFxUserIdToQuery(share.query)
			// 添加 from=share 参数，用于接收端触发自动关注
			if (!share.query.includes('from=share')) {
				share.query += '&from=share'
			}
		} else {
			share.query = 'from=share'
		}
		return share
	}
	// #endif
}
