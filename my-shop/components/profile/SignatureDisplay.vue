<template>
	<view class="signature-display" :class="containerClass">
		<!-- 标题区域 -->
		<view v-if="showTitle" class="signature-header">
			<u-icon :name="titleIcon" :size="titleIconSize" :color="titleIconColor"></u-icon>
			<text class="signature-title">{{ title }}</text>
		</view>

		<!-- 签名内容区域 -->
		<view class="signature-content" :class="{'has-content': hasContent, 'is-empty': !hasContent}">
			<text v-if="hasContent" class="signature-text" :class="{'clamp-lines': clampLines}">
				{{ displayText }}
			</text>
			<text v-else class="signature-placeholder">
				{{ placeholder }}
			</text>

			<!-- 展开/收起按钮 -->
			<view v-if="hasContent && isLongText && showExpandButton" class="expand-btn" @click="toggleExpand">
				<text class="expand-text">{{ expanded ? '收起' : '展开' }}</text>
				<u-icon :name="expanded ? 'arrow-up' : 'arrow-down'" size="24" color="#999"></u-icon>
			</view>
		</view>

		<!-- 编辑按钮 (仅本人可见) -->
		<view v-if="editable && isOwner" class="edit-button" @click="handleEdit">
			<u-icon name="edit-pen" size="28" color="#007aff"></u-icon>
			<text class="edit-text">编辑签名</text>
		</view>

		<!-- 分割线 -->
		<view v-if="showDivider" class="divider"></view>
	</view>
</template>

<script>
	/**
	 * 个性签名展示组件
	 *
	 * 功能特性：
	 * 1. 支持个性签名的美观展示
	 * 2. 支持长文本展开/收起
	 * 3. 支持自定义样式和主题
	 * 4. 支持编辑功能（本人可见）
	 * 5. 支持为空时的友好提示
	 *
	 * 使用示例：
	 * <signature-display
	 *   :signature="userInfo.memo"
	 *   :is-owner="true"
	 *   :editable="true"
	 *   @edit="handleEditSignature">
	 * </signature-display>
	 *
	 * @author Claude - 资深架构师
	 * @since 2025-11-26
	 */
	export default {
		name: 'SignatureDisplay',

		props: {
			/**
			 * 签名内容
			 */
			signature: {
				type: String,
				default: ''
			},

			/**
			 * 是否显示标题
			 */
			showTitle: {
				type: Boolean,
				default: true
			},

			/**
			 * 标题文本
			 */
			title: {
				type: String,
				default: '个性签名'
			},

			/**
			 * 标题图标
			 */
			titleIcon: {
				type: String,
				default: 'edit-pen-fill'
			},

			/**
			 * 标题图标大小
			 */
			titleIconSize: {
				type: [String, Number],
				default: '32'
			},

			/**
			 * 标题图标颜色
			 */
			titleIconColor: {
				type: String,
				default: '#ff6700'
			},

			/**
			 * 占位符文本
			 */
			placeholder: {
				type: String,
				default: '这个人很懒，什么都没有留下~'
			},

			/**
			 * 是否为本人
			 */
			isOwner: {
				type: Boolean,
				default: false
			},

			/**
			 * 是否可编辑
			 */
			editable: {
				type: Boolean,
				default: true
			},

			/**
			 * 是否显示分割线
			 */
			showDivider: {
				type: Boolean,
				default: false
			},

			/**
			 * 最大显示行数（0表示不限制）
			 */
			maxLines: {
				type: Number,
				default: 3
			},

			/**
			 * 是否显示展开按钮
			 */
			showExpandButton: {
				type: Boolean,
				default: true
			},

			/**
			 * 最大字符数（超过视为长文本）
			 */
			maxLength: {
				type: Number,
				default: 50
			},

			/**
			 * 容器自定义类名
			 */
			containerClass: {
				type: String,
				default: ''
			}
		},

		data() {
			return {
				expanded: false
			};
		},

		computed: {
			/**
			 * 是否有内容
			 */
			hasContent() {
				return this.signature && this.signature.trim().length > 0;
			},

			/**
			 * 是否为长文本
			 */
			isLongText() {
				return this.hasContent && this.signature.length > this.maxLength;
			},

			/**
			 * 显示的文本
			 */
			displayText() {
				if (!this.hasContent) return '';
				return this.signature;
			},

			/**
			 * 是否需要截断行数
			 */
			clampLines() {
				return this.maxLines > 0 && !this.expanded;
			}
		},

		methods: {
			/**
			 * 切换展开/收起
			 */
			toggleExpand() {
				this.expanded = !this.expanded;
				this.$emit('toggle', this.expanded);
			},

			/**
			 * 处理编辑
			 */
			handleEdit() {
				this.$emit('edit');
			}
		}
	};
</script>

<style lang="scss" scoped>
	.signature-display {
		background-color: #fff;
		border-radius: 16rpx;
		overflow: hidden;
	}

	/* 标题区域 */
	.signature-header {
		display: flex;
		align-items: center;
		gap: 12rpx;
		padding: 24rpx 24rpx 16rpx;
		border-bottom: 1rpx solid #f5f5f5;
	}

	.signature-title {
		font-size: 28rpx;
		font-weight: 600;
		color: #333;
	}

	/* 内容区域 */
	.signature-content {
		padding: 24rpx;
		position: relative;
	}

	.signature-content.has-content {
		min-height: 80rpx;
	}

	.signature-content.is-empty {
		min-height: 60rpx;
		display: flex;
		align-items: center;
	}

	.signature-text {
		font-size: 28rpx;
		color: #666;
		line-height: 1.8;
		word-break: break-all;
		white-space: pre-wrap;
		display: block;
	}

	.signature-text.clamp-lines {
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 3;
		overflow: hidden;
		text-overflow: ellipsis;
	}

	.signature-placeholder {
		font-size: 26rpx;
		color: #999;
		font-style: italic;
	}

	/* 展开按钮 */
	.expand-btn {
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 8rpx;
		margin-top: 16rpx;
		padding: 12rpx 0;
		border-top: 1rpx solid #f5f5f5;
	}

	.expand-text {
		font-size: 26rpx;
		color: #999;
	}

	/* 编辑按钮 */
	.edit-button {
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 8rpx;
		padding: 20rpx;
		background-color: #f7f8fa;
		border-top: 1rpx solid #f0f0f0;
		transition: background-color 0.3s ease;
	}

	.edit-button:active {
		background-color: #e5e5e5;
	}

	.edit-text {
		font-size: 26rpx;
		color: #007aff;
	}

	/* 分割线 */
	.divider {
		height: 1rpx;
		background-color: #f0f0f0;
	}
</style>
