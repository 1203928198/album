<template>
	<view class="page">
		<!-- 自定义导航栏 -->
		<view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-row">
				<view class="nav-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<view class="nav-title">一键换肤</view>
				<view class="nav-right"></view>
			</view>
		</view>

		<scroll-view scroll-y class="content">
			<view class="tip-bar">
				<text class="tip-text">选择后，店铺将应用对应主题色和氛围素材</text>
			</view>

			<!-- 随节日自动更换 -->
			<view class="auto-row">
				<view class="auto-info">
					<text class="auto-title">随节日自动更换</text>
					<text class="auto-desc">到期日，自动更换店铺中的图片素材。</text>
				</view>
				<u-switch v-model="autoSwitch" activeColor="#42c36b" size="46"></u-switch>
			</view>

			<!-- 模板网格 -->
			<view class="grid">
				<view
					v-for="item in templateList"
					:key="item.key"
					class="grid-cell"
					@click="selectTemplate(item.key)"
				>
					<!-- 预览图占位（大图 TODO：后续替换为各节日氛围截图） -->
					<view class="preview" :style="item.previewStyle">
						<view class="preview-header">
							<view class="preview-avatar"></view>
							<view class="preview-line preview-line--short"></view>
						</view>
						<view class="preview-title">{{ item.name }}</view>
						<view class="preview-cards">
							<view class="preview-card"></view>
							<view class="preview-card"></view>
							<view class="preview-card"></view>
						</view>
					</view>
					<view class="cell-foot">
						<view class="radio" :class="{ 'radio--on': item.key === selectedKey }">
							<u-icon v-if="item.key === selectedKey" name="checkbox-mark" color="#ffffff" size="20"></u-icon>
						</view>
						<text class="cell-name">{{ item.name }}</text>
					</view>
				</view>
			</view>

			<view class="bottom-space"></view>
		</scroll-view>

		<!-- 底部：恢复默认 / 完成 -->
		<view class="footer">
			<view class="footer-inner">
				<view class="reset-btn" @click="restoreDefault">
					<u-icon name="reload" color="#666" size="34"></u-icon>
					<text class="reset-text">恢复默认</text>
				</view>
				<view class="done-btn" @click="finish">完成</view>
			</view>
			<view class="safe-area"></view>
		</view>
	</view>
</template>

<script>
import { SKIN_TEMPLATES, SKIN_DEFAULT_KEY } from './skinTemplates.js';

export default {
	data() {
		return {
			statusBarHeight: 0,
			// 随节日自动更换开关
			autoSwitch: false,
			// 当前选中的模板 key（仅保留一个 key；'' 表示默认无换肤）
			selectedKey: SKIN_DEFAULT_KEY,
		};
	},
	computed: {
		/** 模板列表：为每项预计算预览占位渐变样式（:style 不支持函数调用，故在此构建样式对象） */
		templateList() {
			return SKIN_TEMPLATES.map((t) => {
				const c = t.colors || {};
				return {
					key: t.key,
					name: t.name,
					previewStyle: {
						background: `linear-gradient(160deg, ${c.primary || '#e0312e'} 0%, ${c.secondary || '#f5a623'} 100%)`,
					},
				};
			});
		},
	},
	onLoad() {
		const sys = uni.getSystemInfoSync();
		this.statusBarHeight = sys.statusBarHeight || 0;

		const eventChannel = this.getOpenerEventChannel();
		if (eventChannel && typeof eventChannel.on === 'function') {
			eventChannel.on('acceptDataFromOpenerPage', (data = {}) => {
				this.autoSwitch = !!(data && data.autoSwitch);
				if (data && typeof data.templateKey === 'string') {
					this.selectedKey = data.templateKey;
				}
			});
		}
	},
	methods: {
		goBack() {
			uni.navigateBack();
		},
		selectTemplate(key) {
			// 再次点击已选中项不取消（保持单选语义），如需默认请用「恢复默认」
			this.selectedKey = key;
		},
		restoreDefault() {
			this.selectedKey = SKIN_DEFAULT_KEY;
			this.autoSwitch = false;
			uni.showToast({ title: '已恢复默认配色', icon: 'none' });
		},
		finish() {
			const eventChannel = this.getOpenerEventChannel();
			if (eventChannel && typeof eventChannel.emit === 'function') {
				eventChannel.emit('skinEditorDone', {
					skinConfig: {
						autoSwitch: this.autoSwitch,
						templateKey: this.selectedKey,
					},
				});
			}
			uni.navigateBack();
		},
	},
};
</script>

<style lang="scss" scoped>
.page {
	height: 100vh;
	display: flex;
	flex-direction: column;
	background: #f5f6f7;
}

.custom-navbar {
	background: #fff;
	border-bottom: 1rpx solid #eee;
	flex-shrink: 0;

	.navbar-row {
		display: flex;
		align-items: center;
		justify-content: space-between;
		height: 88rpx;
		padding: 0 24rpx;
	}

	.nav-left,
	.nav-right {
		width: 80rpx;
	}

	.nav-title {
		flex: 1;
		text-align: center;
		font-size: 32rpx;
		font-weight: 600;
		color: #1a1a1a;
	}
}

.content {
	flex: 1;
	height: 0;
	box-sizing: border-box;
}

.tip-bar {
	padding: 20rpx 30rpx 4rpx;

	.tip-text {
		font-size: 24rpx;
		color: #b0b3b8;
	}
}

.auto-row {
	display: flex;
	align-items: center;
	justify-content: space-between;
	margin: 16rpx 24rpx 4rpx;
	padding: 28rpx 30rpx;
	background: #fff;
	border-radius: 16rpx;
	box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.04);

	.auto-info {
		display: flex;
		flex-direction: column;
		gap: 8rpx;
		min-width: 0;
	}

	.auto-title {
		font-size: 30rpx;
		color: #1a1a1a;
		font-weight: 600;
	}

	.auto-desc {
		font-size: 24rpx;
		color: #999;
	}
}

.grid {
	display: flex;
	flex-wrap: wrap;
	padding: 20rpx 16rpx 0;
	gap: 20rpx;
}

.grid-cell {
	width: calc(50% - 10rpx);
	box-sizing: border-box;
	background: transparent;
}

.preview {
	position: relative;
	width: 100%;
	height: 300rpx;
	border-radius: 16rpx;
	overflow: hidden;
	padding: 20rpx;
	box-sizing: border-box;
	box-shadow: 0 6rpx 18rpx rgba(0, 0, 0, 0.08);

	.preview-header {
		display: flex;
		align-items: center;
		gap: 12rpx;
	}

	.preview-avatar {
		width: 44rpx;
		height: 44rpx;
		border-radius: 50%;
		background: rgba(255, 255, 255, 0.85);
	}

	.preview-line {
		height: 16rpx;
		border-radius: 8rpx;
		background: rgba(255, 255, 255, 0.6);
	}

	.preview-line--short {
		width: 120rpx;
	}

	.preview-title {
		margin-top: 24rpx;
		font-size: 30rpx;
		font-weight: 700;
		color: #fff;
		text-shadow: 0 2rpx 6rpx rgba(0, 0, 0, 0.15);
	}

	.preview-cards {
		display: flex;
		gap: 12rpx;
		margin-top: 22rpx;
	}

	.preview-card {
		flex: 1;
		height: 120rpx;
		border-radius: 12rpx;
		background: rgba(255, 255, 255, 0.78);
	}
}

.cell-foot {
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 12rpx;
	padding: 16rpx 0 6rpx;

	.radio {
		width: 34rpx;
		height: 34rpx;
		border-radius: 50%;
		border: 2rpx solid #c6c9ce;
		background: #fff;
		display: flex;
		align-items: center;
		justify-content: center;
		box-sizing: border-box;
	}

	.radio--on {
		background: #42c36b;
		border-color: #42c36b;
	}

	.cell-name {
		font-size: 28rpx;
		color: #333;
	}
}

.bottom-space {
	height: 30rpx;
}

.footer {
	background: #fff;
	border-top: 1rpx solid #eee;
	flex-shrink: 0;

	.footer-inner {
		display: flex;
		align-items: center;
		padding: 16rpx 24rpx;
		gap: 24rpx;
	}

	.reset-btn {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		gap: 4rpx;
		width: 120rpx;
		flex-shrink: 0;

		.reset-text {
			font-size: 22rpx;
			color: #666;
		}

		&:active {
			opacity: 0.7;
		}
	}

	.done-btn {
		flex: 1;
		height: 88rpx;
		border-radius: 44rpx;
		background: linear-gradient(135deg, #44c56d, #31ad55);
		color: #fff;
		font-size: 32rpx;
		font-weight: 600;
		display: flex;
		align-items: center;
		justify-content: center;
		box-shadow: 0 6rpx 18rpx rgba(66, 185, 102, 0.3);

		&:active {
			transform: scale(0.99);
			opacity: 0.96;
		}
	}

	.safe-area {
		height: env(safe-area-inset-bottom);
	}
}
</style>
