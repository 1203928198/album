<template>
	<view class="cleanup-redirect">正在打开清理列表...</view>
</template>

<script>
//  实际页面与店铺组件同属 user 分包；旧 storage URL 仅保留路由兼容。
export default {
	onLoad(options = {}) {
		const query = Object.keys(options)
			.filter(key => options[key] != null)
			.map(key => {
				// uni 页参数可能仍带百分号编码，先解一层避免 categoryName 二次编码。
				let value = String(options[key])
				try { value = decodeURIComponent(value) } catch (e) { /* 保留不完整编码 */ }
				return `${encodeURIComponent(key)}=${encodeURIComponent(value)}`
			})
			.join('&')
		uni.redirectTo({
			url: `/subpages/user/cleanup-list${query ? '?' + query : ''}`,
			fail: () => uni.showToast({ title: '打开失败，请返回重试', icon: 'none' })
		})
	}
}
</script>

<style scoped>
.cleanup-redirect { padding: 40rpx; color: #666; font-size: 28rpx; }
</style>
