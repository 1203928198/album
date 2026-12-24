<template>
	<!--
		搜图切片条（2026-11-02 新增）。

		用途：搜索页上传图片后，顶部横向展示「整件商品 + 细节1/2/3」缩略图，
		      用户点任意一片，就用那一片的图发起以图搜图。
		位置：放在搜索页排序栏下方、结果列表上方，横向可滑动，纵向不占太多高度。
		组件只负责展示与抛事件，选片后的请求、列表切换全部由页面处理。
	-->
	<scroll-view
		v-if="visibleSlices.length"
		scroll-x
		class="image-search-slice-strip"
		:show-scrollbar="false"
	>
		<view class="image-search-slice-strip__content">
			<view
				v-for="(slice, index) in visibleSlices"
				:key="slice.key"
				class="slice-item"
				:class="{
					'slice-item--active': slice.key === activeKey,
					'slice-item--failed': !!slice.failed
				}"
				@click="$emit('select', slice)"
			>
				<view class="slice-item__thumb-wrap">
					<image
						v-if="slice.imageUrl"
						class="slice-item__thumb"
						:src="slice.imageUrl"
						mode="aspectFill"
					/>
					<!-- 没有图时用序号占位，保证切片仍可点、布局不塌 -->
					<view v-else class="slice-item__thumb slice-item__placeholder">
						{{ index + 1 }}
					</view>
					<!-- 该切片正在重新识别：只在这一片上转圈，避免用户以为整页卡住 -->
					<view v-if="slice.key === loadingKey || slice.retrying" class="slice-item__loading">
						<u-loading mode="circle" size="22" color="#3576f5"></u-loading>
					</view>
					<view v-if="slice.failed" class="slice-item__badge">!</view>
				</view>
				<text
					class="slice-item__label"
					:class="{ 'slice-item__label--active': slice.key === activeKey }"
				>{{ slice.label }}</text>
			</view>
		</view>
	</scroll-view>
</template>

<script>
/**
 * 搜图切片条。
 *
 * props：
 *   slices      切片数组，元素结构见 utils/imageSearchSlices.js 的 buildImageSearchSlices
 *   activeKey   当前选中切片的 key（'full' 或 'detail:<候选id>'）
 *   loadingKey  正在重新识别的切片 key；空串表示没有切片在加载
 *
 * events：
 *   select(slice) 用户点击某一片；页面负责发起对应的以图搜图
 */
export default {
	name: 'ImageSearchSliceStrip',
	props: {
		slices: {
			type: Array,
			default: () => []
		},
		activeKey: {
			type: String,
			default: ''
		},
		loadingKey: {
			type: String,
			default: ''
		}
	},
	computed: {
		/** 过滤掉空项：父组件数据异常时也不允许渲染出不可点的占位 */
		visibleSlices() {
			return (Array.isArray(this.slices) ? this.slices : []).filter((slice) => {
				return !!slice && !!slice.key;
			});
		}
	}
};
</script>

<style scoped lang="scss">
.image-search-slice-strip {
	width: 100%;
	/* 小程序 scroll-view 横向滑动必须有确定高度，否则会塌成 0。
	   高度按「缩略图 96 + 标签 30 + 间距 6 + 上下 padding 12」取 150，留 6rpx 余量防裁切。 */
	height: 150rpx;
	white-space: nowrap;
}

.image-search-slice-strip__content {
	display: inline-flex;
	align-items: flex-start;
	gap: 20rpx;
	padding: 4rpx 32rpx 8rpx;
}

.slice-item {
	display: inline-flex;
	flex-direction: column;
	align-items: center;
	gap: 6rpx;
	width: 104rpx;
	flex-shrink: 0;
}

.slice-item__thumb-wrap {
	position: relative;
	width: 96rpx;
	height: 96rpx;
	padding: 4rpx;
	box-sizing: border-box;
	border: 3rpx solid transparent;
	border-radius: 18rpx;
	background: #ffffff;
	box-shadow: 0 6rpx 18rpx rgba(31, 45, 61, 0.08);
	transition: border-color 0.15s ease, background 0.15s ease;
}

/* 选中态与搜索页既有蓝色主色保持一致；细节与整件都走同一套高亮 */
.slice-item--active .slice-item__thumb-wrap {
	border-color: #3576f5;
	background: rgba(53, 118, 245, 0.08);
}

.slice-item--failed .slice-item__thumb-wrap {
	border-color: rgba(226, 88, 88, 0.55);
}

.slice-item__thumb {
	width: 100%;
	height: 100%;
	border-radius: 12rpx;
	background: #eef3fb;
}

.slice-item__placeholder {
	display: flex;
	align-items: center;
	justify-content: center;
	font-size: 26rpx;
	color: #7d8798;
}

.slice-item__loading {
	position: absolute;
	left: 0;
	top: 0;
	right: 0;
	bottom: 0;
	display: flex;
	align-items: center;
	justify-content: center;
	border-radius: 14rpx;
	background: rgba(255, 255, 255, 0.72);
}

.slice-item__badge {
	position: absolute;
	right: -6rpx;
	top: -6rpx;
	width: 32rpx;
	height: 32rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	border-radius: 50%;
	background: #e25858;
	color: #ffffff;
	font-size: 22rpx;
	line-height: 1;
}

.slice-item__label {
	max-width: 104rpx;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
	font-size: 22rpx;
	line-height: 30rpx;
	color: #8d97a8;
}

.slice-item__label--active {
	color: #3576f5;
	font-weight: 600;
}
</style>
