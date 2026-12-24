<template>
	<scroll-view v-if="shouldRender" scroll-x class="candidate-tabs" :show-scrollbar="false">
		<view class="candidate-tabs__content">
			<view
				v-for="(candidate, index) in visibleCandidates"
				:key="candidate.id || index"
				class="candidate-tab"
				:class="{
					'candidate-tab--active': index === activeIndex,
					'candidate-tab--failed': !!candidate.__failed,
					'candidate-tab--retrying': !!candidate.__retrying
				}"
				@click="$emit('select', index)"
			>
				<!-- 兜底：后端裁剪候选可能没带 imageUrl，此时回退到用户本地原图（__sourceFilePath），
				     否则用户看到的只是序号占位符，会以为「上传的图没显示出来」 -->
				<image
					v-if="candidate.imageUrl || candidate.__sourceFilePath"
					class="candidate-tab__image"
					:src="candidate.imageUrl || candidate.__sourceFilePath"
					mode="aspectFill"
				/>
				<view v-else class="candidate-tab__image candidate-tab__placeholder">{{ index + 1 }}</view>
				<view v-if="candidate.__failed || candidate.__retrying" class="candidate-tab__status">
					{{ candidate.__retrying ? '…' : '!' }}
				</view>
				<view
					v-if="removable"
					class="candidate-tab__remove"
					@click.stop="$emit('remove', index)"
				>×</view>
			</view>
		</view>
	</scroll-view>
</template>

<script>
export default {
	name: 'ImageSearchCandidateTabs',
	props: {
		candidates: {
			type: Array,
			default: () => []
		},
		activeIndex: {
			type: Number,
			default: 0
		},
		/**
		 * 需求3.1多图：候选可以单张删除（用户选错能去掉，删完回到空态）。
		 * 打开后即使只有 1 个候选也会显示这一条，保证单张也能删。
		 */
		removable: {
			type: Boolean,
			default: false
		}
	},
	computed: {
		visibleCandidates() {
			return (Array.isArray(this.candidates) ? this.candidates : []).filter(Boolean);
		},
		shouldRender() {
			const list = this.visibleCandidates;
			if (!list.length) return false;
			// 多候选（多图/多裁剪）一定显示；单候选只在可删除或失败重试时才显示，
			// 这样「只选 1 张且后端没有裁剪候选」的老流程保持原样（不额外出现一条缩略条）。
			if (list.length > 1) return true;
			if (this.removable) return true;
			return !!list[0].__failed;
		}
	}
};
</script>

<style scoped lang="scss">
.candidate-tabs {
	width: 100%;
	margin-bottom: 18rpx;
	white-space: nowrap;
}

.candidate-tabs__content {
	display: inline-flex;
	gap: 14rpx;
	padding: 2rpx 8rpx 8rpx;
}

.candidate-tab {
	position: relative;
	display: inline-flex;
	align-items: center;
	padding: 6rpx;
	border: 3rpx solid transparent;
	border-radius: 16rpx;
	background: #fff;
	box-shadow: 0 6rpx 18rpx rgba(31, 45, 61, 0.08);
}

.candidate-tab--active {
	border-color: #3576f5;
	background: rgba(53, 118, 245, 0.08);
}

.candidate-tab--failed {
	border-color: rgba(226, 88, 88, 0.55);
}

.candidate-tab--retrying {
	border-color: rgba(53, 118, 245, 0.55);
}

.candidate-tab__image {
	width: 96rpx;
	height: 96rpx;
	flex-shrink: 0;
	border-radius: 12rpx;
	background: #eef3fb;
}

.candidate-tab__placeholder {
	display: flex;
	align-items: center;
	justify-content: center;
	font-size: 28rpx;
	color: #7d8798;
}

.candidate-tab__status {
	position: absolute;
	left: 6rpx;
	bottom: 6rpx;
	min-width: 32rpx;
	height: 32rpx;
	padding: 0 6rpx;
	box-sizing: border-box;
	display: flex;
	align-items: center;
	justify-content: center;
	border-radius: 16rpx;
	background: rgba(0, 0, 0, 0.55);
	color: #fff;
	font-size: 22rpx;
	line-height: 1;
}

.candidate-tab--failed .candidate-tab__status {
	background: #e25858;
}

.candidate-tab__remove {
	position: absolute;
	top: -10rpx;
	right: -10rpx;
	width: 36rpx;
	height: 36rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	border-radius: 50%;
	background: rgba(31, 45, 61, 0.72);
	color: #fff;
	font-size: 26rpx;
	line-height: 1;
}
</style>
