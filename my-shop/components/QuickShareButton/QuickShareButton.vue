<template>
	<block>
		<button
			v-if="isButton"
			:class="buttonClass"
			:style="buttonStyle"
			@tap.stop="emitClick"
		>
			{{ text }}
		</button>
		<view
			v-else
			:class="wrapperClass"
			:style="wrapperStyle"
			@tap.stop="emitClick"
		>
			<u-icon v-if="iconName" :name="iconName" :color="iconColor" :size="iconSize"></u-icon>
			<text>{{ text }}</text>
		</view>
	</block>
</template>

<script>
	export default {
		name: 'QuickShareButton',
		props: {
			item: {
				type: [Object, String, Number, Boolean, Array],
				default: null
			},
			variant: {
				type: String,
				default: 'icon'
			},
			text: {
				type: String,
				default: '一键分享'
			},
			iconName: {
				type: String,
				default: 'share'
			},
			iconColor: {
				type: String,
				default: 'orange'
			},
			iconSize: {
				type: [String, Number],
				default: 28
			},
			wrapperClass: {
				type: [String, Object, Array],
				default: ''
			},
			wrapperStyle: {
				type: [String, Object, Array],
				default: ''
			},
			buttonClass: {
				type: [String, Object, Array],
				default: ''
			},
			buttonStyle: {
				type: [String, Object, Array],
				default: ''
			}
		},
		computed: {
			isButton() {
				return this.variant === 'button';
			}
		},
		methods: {
			emitClick() {
				this.$emit('click', this.item);
				this.$emit('quick-share', this.item);
			}
		}
	}
</script>

<style scoped lang="scss">
	.interaction_btn {
		text-align: right;
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 12rpx;
		width: 156rpx;
		height: 53rpx;
		color: #5bc8cf;
		border: 1rpx solid #5bc8cf;
		border-radius: 100vh;
		background-color: #e8f7f8;
		font-size: 20rpx;

		&.share-btn {
			color: orange;
			border-color: orange;
			background-color: rgba(255, 166, 0, 0.2);
		}
	}

	.save-btn {
		background: #fff;
		color: #267aff;
		border: 2rpx solid #267aff;
		border-radius: 32rpx;
		padding: 0 10rpx;
		margin-left: 10rpx;
		font-size: 20rpx;
		height: 48rpx;
		line-height: 48rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		
		&::after {
			border: none;
		}
	}
</style>
