/**
 * 微信支付收银台成功后，轮询后端直到支付单真正落库成功。
 * 汇付异步回调可能延迟/丢失，后端 query 接口会触发查单补偿。
 */

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

/**
 * @param {Function} getter - (url) => Promise&lt;apiResult&gt;，通常传 (url) => this.$get(url, {}, { showError: false })
 * @param {String} orderNo - 业务订单号
 * @param {Object} [options]
 * @param {Number} [options.maxAttempts=12]
 * @param {Number} [options.intervalMs=1500]
 * @returns {Promise<Object|null>} 确认成功时返回支付单 data，否则 null
 */
export async function waitPaymentConfirmed(getter, orderNo, options = {}) {
	if (!orderNo || typeof getter !== 'function') {
		return null
	}
	const maxAttempts = options.maxAttempts || 12
	const intervalMs = options.intervalMs || 1500

	for (let i = 0; i < maxAttempts; i++) {
		try {
			const res = await getter(`/payment/query/order/${encodeURIComponent(orderNo)}`)
			if (res && (res.code === 200 || res.code === 0) && res.data) {
				const payStatus = String(res.data.payStatus == null ? '' : res.data.payStatus)
				if (payStatus === '3') {
					return res.data
				}
			}
		} catch (e) {
			console.warn('[waitPaymentConfirm] query failed', i + 1, e && e.message)
		}
		if (i < maxAttempts - 1) {
			await sleep(intervalMs)
		}
	}
	return null
}

/**
 * 调起收银台成功后的统一收尾：确认落库再跳成功页，否则提示延迟并进订单详情。
 */
export async function confirmPayThenRedirect(ctx, {
	orderNo,
	totalAmount,
	loadingTitle = '确认支付结果...'
} = {}) {
	if (!ctx || !orderNo) {
		return false
	}
	try {
		uni.showLoading({ title: loadingTitle, mask: true })
	} catch (e) {}

	const confirmed = await waitPaymentConfirmed(
		(url) => ctx.$get(url, {}, { showError: false, showLoading: false }),
		orderNo,
		{ maxAttempts: 12, intervalMs: 1500 }
	)

	try {
		uni.hideLoading()
	} catch (e) {}

	if (confirmed) {
		uni.showToast({ title: '支付成功', icon: 'success', duration: 1500 })
		setTimeout(() => {
			const amountQuery = totalAmount != null && totalAmount !== ''
				? `&totalAmount=${totalAmount}`
				: ''
			uni.redirectTo({
				url: `/subpages/order/others/paySuccess?orderNo=${orderNo}${amountQuery}`
			})
		}, 800)
		return true
	}

	uni.showModal({
		title: '支付确认中',
		content: '微信支付已完成，订单状态确认稍有延迟。请稍后在订单列表查看；若仍为待付款，可下拉刷新或联系客服。',
		showCancel: false,
		success: () => {
			uni.redirectTo({
				url: `/subpages/order/others/orderDetail?orderNo=${orderNo}`
			})
		}
	})
	return false
}

export default {
	waitPaymentConfirmed,
	confirmPayThenRedirect
}
