<template>
	<view class="share-cover-crop" :style="wrapperStyle">
		<canvas :canvas-id="canvasId" :id="canvasId" :style="canvasStyle"></canvas>
	</view>
</template>

<script>
	import { shareMiniProgramToWeChatFriend } from '@/utils/shareUtil.js'

	/**
	 * 分享封面居中裁剪组件
	 * 内置一个隐藏 canvas，供 App 端小程序卡片分享前对封面做 cover 居中裁剪（默认 5:4，截取中间部分）。
	 * App 不支持 uni.createOffscreenCanvas，因此采用旧式 canvas 组件方案（与海报生成同款）。
	 * 用法：页面引入 <ShareCoverCrop ref="shareCoverCrop" />，然后调用 this.$refs.shareCoverCrop.share({...})
	 */
	export default {
		name: 'ShareCoverCrop',
		data() {
			return {
				canvasId: 'shareCoverCropCanvas',
				outputWidth: 800,
				outputHeight: 640
			}
		},
		computed: {
			wrapperStyle() {
				return `position: fixed; left: 0; top: 0; width: 2px; height: 2px; overflow: hidden; opacity: 0.01; pointer-events: none; z-index: -1;`
			},
			canvasStyle() {
				return `width: ${this.outputWidth}px; height: ${this.outputHeight}px;`
			}
		},
		methods: {
			/**
			 * 带封面居中裁剪的小程序卡片分享
			 * @param {object} options 同 shareMiniProgramToWeChatFriend（title/summary/imageUrl/path/onSuccess/onFail/onComplete）
			 * @param {object} [cropOptions] 裁剪配置
			 * @param {number} [cropOptions.ratio=5/4] 目标宽高比（宽/高）
			 * @param {number} [cropOptions.outputWidth=800] 输出宽度（px），默认 800×640 保证高清
			 * @returns {Promise<void>}
			 */
			share(options = {}, cropOptions = {}) {
				const { ratio = 5 / 4, outputWidth = 800 } = cropOptions
				this.outputWidth = outputWidth
				this.outputHeight = Math.max(1, Math.round(outputWidth / ratio))
				return shareMiniProgramToWeChatFriend({
					...options,
					coverCrop: {
						ratio,
						outputWidth,
						canvasId: this.canvasId,
						component: this
					}
				})
			}
		}
	}
</script>
