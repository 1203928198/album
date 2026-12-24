<template>
	<view :class="wrapperClass" :style="wrapperStyle" @tap="$emit('click')">
		<u-icon v-if="iconName" :name="iconName" :size="iconSize" :color="iconColor"></u-icon>
		<image v-else :src="icon" :style="iconStyle" mode="aspectFit"></image>
	</view>
</template>

<script>
	export default {
		name: 'ShopShareButton',
		props: {
			icon: {
				type: String,
				default: 'https://qaw.wwyxc.xyz/api/files/images/public/share1.png'
			},
			// 使用 u-icon 时传此项，优先级高于 icon
			iconName: {
				type: String,
				default: ''
			},
			iconSize: {
				type: [String, Number],
				default: 40
			},
			iconColor: {
				type: String,
				default: '#353c48'
			},
			wrapperClass: {
				type: String,
				default: ''
			},
			wrapperStyle: {
				type: [String, Object, Array],
				default: ''
			},
			iconStyle: {
				type: [String, Object, Array],
				default: () => ({
					width: '32rpx',
					height: '32rpx'
				})
			}
		}
	}
</script>

<style scoped>
</style>
