<template>
	<view class="form-cell" @click="handleClick">
		<view class="form-cell-main">
			<u-icon v-if="icon" class="form-cell-icon" :name="icon" :size="iconSize" :color="iconColor"></u-icon>
			<view class="form-cell-title-wrap">
				<text class="form-cell-title">{{ title }}</text>
				<text v-if="note" class="form-cell-note">{{ note }}</text>
			</view>
		</view>
		<view class="form-cell-content">
			<text v-if="showValue" class="form-cell-value">{{ value }}</text>
			<text v-else-if="placeholder" class="form-cell-placeholder">{{ placeholder }}</text>
		</view>
		<u-icon v-if="arrow" class="form-cell-arrow" name="arrow-right" size="28" color="#999"></u-icon>
	</view>
</template>

<script>
export default {
	name: 'FormCell',
	props: {
		icon: {
			type: String,
			default: ''
		},
		iconSize: {
			type: [String, Number],
			default: 36
		},
		iconColor: {
			type: String,
			default: '#1A1A1A'
		},
		title: {
			type: String,
			default: ''
		},
		note: {
			type: String,
			default: ''
		},
		value: {
			type: String,
			default: ''
		},
		placeholder: {
			type: String,
			default: ''
		},
		arrow: {
			type: Boolean,
			default: true
		}
	},
	computed: {
		showValue() {
			return this.value && this.value.length > 0
		}
	},
	methods: {
		handleClick() {
			this.$emit('click')
		}
	}
}
</script>

<style lang="scss" scoped>
.form-cell {
	display: flex;
	flex-direction: row;
	align-items: center;
	justify-content: flex-start;
	min-height: 104rpx;
	padding: 24rpx 0;
	box-sizing: border-box;
	width: 100%;
}

.form-cell-main {
	display: flex;
	flex-direction: row;
	align-items: center;
	flex-shrink: 0;
	margin-right: 24rpx;
}

.form-cell-icon {
	margin-right: 20rpx;
	flex-shrink: 0;
}

.form-cell-title-wrap {
	display: flex;
	flex-direction: row;
	align-items: center;
	flex-wrap: wrap;
}

.form-cell-title {
	font-size: 28rpx;
	color: #1A1A1A;
	font-weight: 400;
	line-height: 1.4;
}

.form-cell-note {
	font-size: 22rpx;
	color: #999999;
	margin-left: 8rpx;
	line-height: 1.4;
}

.form-cell-content {
	flex: 1;
	display: flex;
	flex-direction: row;
	justify-content: flex-end;
	align-items: center;
	min-width: 0;
	padding-right: 8rpx;
}

.form-cell-value {
	font-size: 28rpx;
	color: #1A1A1A;
	text-align: right;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}

.form-cell-placeholder {
	font-size: 28rpx;
	color: #999999;
	text-align: right;
}

.form-cell-arrow {
	flex-shrink: 0;
}
</style>
