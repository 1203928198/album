/**
 * 云空间不足的统一提示
 * 这里刻意不传 isVip。
 * 已是 VIP 的账号同样会把套餐额度用完，弹窗按「扩容」口径写死
 * 传 isVip 会走到「当前套餐不含此功能」的升级文案，对云空间是错的。
 */

/** VIP 弹窗里「云空间」权益的配置键，必须与 components/Vip/release.vue 的 BENEFIT_CONFIG_MAP 一致 */
export const STORAGE_BENEFIT_NAME = '云空间'

const BUY_STORAGE_URL = '/subpages/storage/buy-storage'
const CLEANUP_URL = '/subpages/storage/cleanup'

/**
 * 弹出「云空间已满」提示
 * @param {Object} vm 页面/组件实例，用于取 $refs.vip_release
 * @param {Object} [options]
 * @param {String} [options.content] 退化为系统弹窗时的文案
 * @returns {Boolean} 是否弹出了 VIP 弹窗
 */
export function promptStorageFull(vm, options = {}) {
	const popup = vm && vm.$refs ? vm.$refs.vip_release : null
	if (popup && typeof popup.showForBenefit === 'function') {
		popup.showForBenefit(STORAGE_BENEFIT_NAME)
		return true
	}

	// 兜底：页面还没挂 VIP 弹窗（或组件加载失败）时，至少给出「去扩容 / 去清理」两个出口
	uni.showModal({
		title: '云空间不足',
		content: options.content || '云空间余量不足，扩容后可继续使用',
		confirmText: '去扩容',
		cancelText: '去清理',
		success: (res) => {
			if (res.confirm) {
				uni.navigateTo({ url: BUY_STORAGE_URL })
			} else if (res.cancel) {
				uni.navigateTo({ url: CLEANUP_URL })
			}
		}
	})
	return false
}
