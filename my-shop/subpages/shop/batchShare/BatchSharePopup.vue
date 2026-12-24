<template>
	<u-popup v-model="visible" mode="bottom" border-radius="24" :safe-area-inset-bottom="true" :mask-close-able="true" @close="handleClose">
		<view class="batch-share-popup">
			<!-- 头部 -->
			<view class="popup-header">
				<text class="popup-title">批量分享</text>
				<!-- <view class="setting-btn" @click="handleSetting">
					<u-icon name="setting" size="26" color="#999"></u-icon>
					<text class="setting-text">分享设置</text>
				</view> -->
			</view>

			<!-- 分享选项 -->
			<view class="option-row">
				<view class="option-item" @click="toggleOption('miniCode')">
					<view class="option-check" :class="{ active: options.miniCode }">
						<u-icon v-if="options.miniCode" name="checkbox-mark" color="#fff" size="18"></u-icon>
					</view>
					<text class="option-label">小程序码</text>
				</view>
				<view class="option-item" @click="toggleOption('withLink')">
					<view class="option-check" :class="{ active: options.withLink }">
						<u-icon v-if="options.withLink" name="checkbox-mark" color="#fff" size="18"></u-icon>
					</view>
					<text class="option-label">文案带链接</text>
				</view>
			</view>

			<!-- 分享方式 -->
			<view class="share-grid">
				<view v-for="(item, index) in shareTypes" :key="index" class="share-item" @click="handleShare(item)">
					<view class="icon-wrapper">
						<view v-if="item.tag" class="item-tag" :style="{ background: item.tagColor }">{{ item.tag }}</view>
						<image class="share-icon-img" src="https://qaw.wwyxc.xyz/api/files/images/public/friendcycle.png" mode="aspectFill" />
					</view>
					<text class="share-label">{{ item.label }}</text>
				</view>
				<view class="action-item" @click="handleDownload">
					<view class="action-icon">
						<u-icon name="download" size="40" color="#267aff"></u-icon>
					</view>
					<text class="action-label">批量下载</text>
				</view>
			</view>

			<!-- 附加操作 -->
			<view class="action-grid">
				<!-- <view class="action-item" @click="handleDownload">
					<view class="action-icon">
						<u-icon name="download" size="40" color="#267aff"></u-icon>
					</view>
					<text class="action-label">批量下载</text>
				</view> -->
				<!-- <view class="action-item" @click="handleBarcode">
					<view class="action-icon">
						<u-icon name="grid" size="40" color="#267aff"></u-icon>
					</view>
					<text class="action-label">打商品条码</text>
				</view> -->
			</view>

			<!-- 取消 -->
			<view class="cancel-btn" @click="handleClose">取消</view>
		</view>
	</u-popup>
</template>

<script>
	export default {
		name: 'BatchSharePopup',
		props: {
			show: {
				type: Boolean,
				default: false
			},
			selectedCount: {
				type: Number,
				default: 0
			}
		},
		data() {
			return {
				options: {
					miniCode: true,
					withLink: true
				},
				// 分享方式宫格数据（下方 .share-grid 用 v-for 渲染，模板末尾还会固定追加一格「批量下载」）。
				// ============ 改动记录（倒序，最新在最上） ============
				// 【2026-10-31 需求「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、
				//   复制链接能力」】在「微信好友」后面新增「微信收藏」一格（type: wechat-favorite）。
				//   原因：甲方要求补齐"微信收藏"能力，弹窗里此前完全没有该入口
				//   （全仓唯一的收藏按钮是别的页面的假实现，只弹提示）。
				//   功能在 App 端由 shareService.handleWechatFavoriteShare 以 uni.share
				//   scene=WXSceneFavorite 逐条调起微信；小程序/H5 端按「仅 App 可批量分享」的口径给出提示。
				//   副作用：分享方式由 6 个变 7 个，加上末尾固定的「批量下载」共 8 格，
				//   在 5 列网格下排布变为：
				//     第 1 排 = 拼图分享·全自动发表 / 微信好友 / 微信收藏 / 朋友圈·单图 / 拼图分享
				//     第 2 排 = 链接分享 / 朋友圈·全自动分享 / 批量下载
				//   注意「拼图分享·全自动发表」仍是第 1 格（R23 之后的位置要求继续满足）；
				//   「链接分享」由第 1 排末格移到第 2 排第 1 格，属本次插入新格导致的顺延。
				//
				// 【历史 · 2026-10-29 需求变更】「拼图分享·全自动发表(puzzle-auto)」由「第 2 排第 1 位」
				//   移到「第 1 排第 1 位」（宫格首格）。
				//   做法：把该 item 由数组末位（索引 5）提到数组首位（索引 0），其余 item 相对顺序不动；
				//   在 5 列网格 + 末尾固定「批量下载」= 7 格的布局下，渲染结果为：
				//     第 1 排 = 拼图分享·全自动发表 / 微信好友 / 朋友圈·单图 / 拼图分享 / 链接分享
				//     第 2 排 = 朋友圈·全自动分享 / 批量下载
				//   ⚠️ 这条与下方 R23 记录的「拼图自动分享在底部一排第一位」正好相反，属需求变更：
				//   R23 的位置要求自本次起不再执行（旧注释保留仅供追溯，不要再按它调整顺序）。
				//
				// 【历史 · R23】一、端侧-5 分享模块-批量分享-原文编号1「拼图自动分享移动到底部一排第一个位置」：
				//   原数组顺序为 [微信好友, 朋友圈·单图, 拼图分享, 链接分享, 拼图分享·全自动发表, 朋友圈·全自动分享]，
				//   因网格是 5 列（.share-grid 的 grid-template-columns: repeat(5, 1fr)），
				//   加上末尾固定的「批量下载」共 7 格，当时「拼图分享·全自动发表」落在第 1 排最后 1 格，
				//   于是把它与「朋友圈·全自动分享(auto-moments)」对调，使其成为底部一排第一位。
				//
				// 【副作用说明（不受本次改动影响，仍然成立）】仅调整展示顺序，各 item 的 type 值保持原样，
				//   因此 batchShare.vue#handleBatchShare 按 type（wechat-friend / single-moments / puzzle /
				//   puzzle-auto / auto-moments / link）分发的分享逻辑不受影响，不会串功能；
				//   后续增减分享方式时请按 5 列重新换算，确认首位仍是「拼图分享·全自动发表」。
				shareTypes: [
					// 第 1 排第 1 格（2026-10-29 需求变更：由第 2 排第 1 格上移）
					{ label: '拼图分享', tag: '全自动发表', iconClass: 'puzzle-auto', type: 'puzzle-auto', tagColor: '#267aff' },
					// 第 1 排第 2 格（原第 1 排第 1 格，被上面的 puzzle-auto 挤到第 2 位）
					{ label: '微信好友', tag: '', iconClass: 'friend', type: 'wechat-friend', tagColor: '#267aff' },
					// 第 1 排第 3 格（2026-10-31 新增：微信收藏，见上方改动记录）
					{ label: '微信收藏', tag: '', iconClass: 'favorite', type: 'wechat-favorite', tagColor: '#267aff' },
					// 第 1 排第 4 格（原第 3 格，因插入收藏顺延）
					{ label: '朋友圈', tag: '单图', iconClass: 'single', type: 'single-moments', tagColor: '#267aff' },
					// 第 1 排第 5 格（原第 4 格）
					{ label: '拼图分享', iconClass: 'puzzle', type: 'puzzle' },
					// 第 2 排第 1 格（原第 1 排第 5 格，本次插入收藏后顺延到第 2 排）
					{ label: '链接分享', tag: '防折叠', iconClass: 'link', type: 'link', tagColor: '#267aff' },
					// 第 2 排第 2 格
					// 【2026-10-31】「朋友圈·全自动分享」已接入真实流程（不再提示"待开发"），
					// 标记色由灰色（#ccc，暗示不可用）改为品牌蓝，与其它可用渠道一致。
					{ label: '朋友圈', tag: '全自动分享', iconClass: 'auto', type: 'auto-moments', tagColor: '#267aff' }
				]
			}
		},
		computed: {
			visible: {
				get() {
					return this.show
				},
				set(val) {
					this.$emit('update:show', val)
				}
			}
		},
		methods: {
			handleClose() {
				this.visible = false
				this.$emit('close')
			},
			handleSetting() {
				this.$emit('setting')
			},
			toggleOption(key) {
				this.options[key] = !this.options[key]
				this.$emit('optionChange', { key, value: this.options[key], options: { ...this.options } })
			},
			handleShare(item) {
				this.$emit('share', {
					type: item.type,
					label: item.label,
					options: { ...this.options }
				})
			},
			handleDownload() {
				this.$emit('download', { options: { ...this.options } })
			},
			handleBarcode() {
				this.$emit('barcode', { options: { ...this.options } })
			}
		}
	}
</script>

<style lang="scss" scoped>
	.batch-share-popup {
		background: #fff;
		border-radius: 24rpx 24rpx 0 0;
		padding: 30rpx 30rpx calc(20rpx + env(safe-area-inset-bottom));
	}

	.popup-header {
		display: flex;
		align-items: center;
		justify-content: space-between;
		margin-bottom: 30rpx;

		.popup-title {
			font-size: 32rpx;
			font-weight: bold;
			color: #222;
		}

		.setting-btn {
			display: flex;
			align-items: center;
			gap: 6rpx;

			.setting-text {
				font-size: 24rpx;
				color: #999;
			}
		}
	}

	.option-row {
		display: flex;
		align-items: center;
		gap: 40rpx;
		margin-bottom: 40rpx;

		.option-item {
			display: flex;
			align-items: center;
			gap: 12rpx;

			.option-check {
				width: 36rpx;
				height: 36rpx;
				border-radius: 50%;
				border: 2rpx solid #d0d0d0;
				display: flex;
				align-items: center;
				justify-content: center;
				transition: all 0.2s;

				&.active {
					background: #267aff;
					border-color: #267aff;
				}
			}

			.option-label {
				font-size: 26rpx;
				color: #333;
			}
		}
	}

	.share-grid {
		display: grid;
		grid-template-columns: repeat(5, 1fr);
		gap: 24rpx 0;
		margin-bottom: 40rpx;

		.share-item {
			display: flex;
			flex-direction: column;
			align-items: center;

			.icon-wrapper {
				position: relative;
				width: 120rpx;
				height: 120rpx;
				margin-bottom: 16rpx;

				.item-tag {
					position: absolute;
					top: -8rpx;
					left: 50%;
					transform: translateX(-50%);
					z-index: 2;
					font-size: 18rpx;
					color: #fff;
					padding: 2rpx 10rpx;
					border-radius: 12rpx;
					white-space: nowrap;
				}

				.share-icon-img {
					width: 100%;
					height: 100%;
					border-radius: 50%;
					display: block;
					background: #f5f7fa;
				}
			}

			.share-label {
				font-size: 24rpx;
				color: #333;
			}
		}

		.action-item {
			display: flex;
			flex-direction: column;
			align-items: center;

			.action-icon {
				width: 120rpx;
				height: 120rpx;
				border-radius: 50%;
				background: #f5f7fa;
				display: flex;
				align-items: center;
				justify-content: center;
				margin-bottom: 16rpx;
			}

			.action-label {
				font-size: 24rpx;
				color: #333;
			}
		}
	}

	.action-grid {
		display: flex;
		justify-content: flex-start;
		gap: 60rpx;
		padding: 0 16rpx;
		margin-bottom: 30rpx;

		.action-item {
			display: flex;
			flex-direction: column;
			align-items: center;

			.action-icon {
				width: 96rpx;
				height: 96rpx;
				border-radius: 50%;
				background: #f5f7fa;
				display: flex;
				align-items: center;
				justify-content: center;
				margin-bottom: 16rpx;
			}

			.action-label {
				font-size: 24rpx;
				color: #333;
			}
		}
	}

	.cancel-btn {
		height: 88rpx;
		line-height: 88rpx;
		text-align: center;
		font-size: 30rpx;
		color: #333;
		background: #f5f7fa;
		border-radius: 16rpx;
		margin-top: 10rpx;
	}
</style>
