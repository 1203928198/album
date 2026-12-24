<template>
	<view class="product-actions">
		<template v-if="!isOwnerView">
			<text class="action" :style="actionStyle" @tap.stop="$emit('download', group)">下载</text>
		</template>

		<template v-else>
			<template v-if="!actionMore">
				<text class="action" :style="actionStyle" @tap.stop="$emit('delete', group)">删除</text>
				<text class="action" :style="actionStyle" @tap.stop="$emit('download', group)">下载</text>
				<text class="action" :style="actionStyle" v-if="group.status==1"
					@tap.stop="$emit('takeoff', group)">下架</text>
				<text class="action" :style="actionStyle" v-if="group.status==2"
					@tap.stop="$emit('takeon', group)">上架</text>
				<text class="action" :style="actionStyle"
					@tap.stop="$emit('sticky', group)">{{group.isPinned==1?'取顶':'置顶'}}</text>
				<text class="action" :style="actionStyle" @tap.stop="$emit('refresh', group)">刷新</text>
				<text class="action" :style="actionStyle" @tap.stop="$emit('update', group)">编辑</text>
			</template>
			<view v-else class="product-actions-more" @tap.stop="$emit('more', group)">
				<u-icon name="more-dot-fill"></u-icon>
			</view>
		</template>
	</view>
</template>

<script>
export default {
	name: "ProductActions",
	props: {
		group: {
			type: Object,
			default: () => ({}),
		},
		isOwnerView: {
			type: Boolean,
			default: false,
		},
		actionMore: {
			default: false,
		},
		// 文字颜色，可外部控制（默认黑色）
		textColor: {
			type: String,
			default: '#000000',
		},
		// 字体大小，可外部控制
		fontSize: {
			type: String,
			default: '22rpx',
		},
		// 所有按钮统一的自定义样式，可以是样式字符串或对象，直接作用于全部文字
		// 例如：':action-styles="\`color:#456d9B;font-size:26rpx;\`"' 或 ':action-styles="{ color:\'#456d9B\', fontSize:\'26rpx\' }"'
		actionStyles: {
			type: [String, Object],
			default: '',
		},
	},
	computed: {
		actionStyle() {
			const styleObj = {
				color: this.textColor,
				'font-size': this.fontSize,
			};
			// 外部传入的统一样式，覆盖默认（对象形式支持驼峰 key，自动转成连字符）
			if (this.actionStyles && typeof this.actionStyles === 'object') {
				Object.keys(this.actionStyles).forEach((key) => {
					const cssKey = key
						.replace(/([A-Z])/g, '-$1')
						.toLowerCase();
					styleObj[cssKey] = this.actionStyles[key];
				});
			}
			let styleStr = Object.keys(styleObj)
				.map((key) => `${key}:${styleObj[key]};`)
				.join('');
			// 外部传入的是字符串则直接追加
			if (typeof this.actionStyles === 'string' && this.actionStyles) {
				styleStr += this.actionStyles;
			}
			return styleStr;
		},
	},
};
</script>

<style lang="scss" scoped>
.product-actions {
	display: flex;
	align-items: center;
	gap: 8rpx;
	.action {
		cursor: pointer;
		//margin-right: 10rpx;
	}
}
</style>
