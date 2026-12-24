<template>
	<view v-if="visible" class="source-sheet-root">
		<view class="source-sheet-mask" @click="handleCancel" @touchmove.stop.prevent="noop"></view>
		<view class="source-sheet-panel" @click.stop>
			<view
				v-for="(item, index) in actionList"
				:key="item.key"
				class="source-sheet-item"
				:class="{ 'source-sheet-item--first': index === 0, 'source-sheet-item--last': index === actionList.length - 1 }"
				hover-class="source-sheet-item--pressed"
				@click="handleSelect(item)"
			>
				<text class="source-sheet-item-text">{{ item.text }}</text>
			</view>
			<!-- 取消项前的浅灰分隔带（参考图实测 9px，颜色 #f7f7f7） -->
			<view class="source-sheet-gap"></view>
			<view class="source-sheet-item source-sheet-item--cancel" hover-class="source-sheet-item--pressed" @click="handleCancel">
				<text class="source-sheet-item-text source-sheet-item-text--cancel">取消</text>
			</view>
		</view>
	</view>
</template>

<script>
	/**
	 * 搜图上传来源选择弹窗（共用组件，样式只有这一份）
	 *
	 * 使用范围（2026-09-23）：**APP-PLUS（苹果端，含 iOS）**。
	 *   甲方要求「苹果端的搜图弹窗样式要和小程序一致」：APP 端 `uni.showActionSheet`
	 *   是 iOS/Android 自己的系统弹窗，与小程序（微信原生操作菜单）不是同一套视觉，
	 *   所以 APP 端由 `mixins/imageSearchSourceSheet.js` 打开本组件；
	 *   微信小程序与 H5 仍然走原生 `uni.showActionSheet`（基准，未改动）。
	 *
	 * 样式口径 = 小程序原生操作菜单的实测参数（遮罩 50%、仅上方圆角 14px、
	 * 行高 56px、行间分隔线 #f5f5f5、取消前 9px #f7f7f7 浅灰带、无图标、文字 16px #1f2d3d）。
	 * **尺寸一律用 px，不要改成 rpx**：rpx 随屏幕宽度放大（宽屏手机上 112rpx ≈ 64px），
	 * 而小程序的原生操作菜单是固定尺寸，改回 rpx 就会出现「宽屏手机上 APP 弹窗明显比小程序大一圈」。
	 * **不要**在这里分平台写第二份样式：平台差异收敛在调用方（见 mixin 注释）。
	 *
	 * 文案口径 = 小程序原生弹窗原文：「拍摄 / 从手机相册选择 / 从微信聊天选择」。
	 *   APP 端三项与小程序逐字一致（2026-10-30 需求：APP 补齐「从微信聊天选择」）。
	 *   注意：App 的「从微信聊天选择」不是直接读微信数据（微信未开放），而是借道自家小程序——
	 *   点击后建一次性导入会话并唤起微信小程序导入页，用户在那边选聊天图片，
	 *   回到 App 后由 utils/wxImportSession.js 取回文件
	 *   （见 pages/index/index.vue 与 subpages/user/user.vue 的 wechatFile 分支）。
	 */
	export default {
		name: 'ImageSearchSourceSheet',
		props: {
			visible: {
				type: Boolean,
				default: false
			},
			// 是否显示"从微信聊天选择"（微信小程序与 App 均为 true）
			showWechatChat: {
				type: Boolean,
				default: false
			}
		},
		computed: {
			/** 是否微信小程序端（小程序原生弹窗自带第三项） */
			platformIsWeixinMp() {
				let isMpWeixin = false;
				// #ifdef MP-WEIXIN
				isMpWeixin = true;
				// #endif
				return isMpWeixin;
			},
			/**
			 * 是否 App 端。
			 *
			 * 【2026-10-30 需求「APP 补齐【从微信聊天选择】图片选项」】App 端现在也提供第三项，
			 * 且文案与小程序逐字一致。实现方式不是去读微信数据（微信未对 App 开放），
			 * 而是「借道自家小程序」：App 建一次性导入会话 → URL Scheme 唤起微信打开我们的小程序
			 * 导入页 → 用户在小程序里选聊天图片并确认 → App 取回文件继续搜图
			 * （见 utils/wxImportSession.js 顶部方案说明）。
			 */
			platformIsApp() {
				let isApp = false;
				// #ifdef APP-PLUS
				isApp = true;
				// #endif
				return isApp;
			},
			actionList() {
				// 文案必须与小程序原生弹窗逐字一致（甲方口径：弹窗样式与小程序完全一致），
				// 原来这里是「拍照 / 从相册选择」，与小程序原生弹窗的「拍摄 / 从手机相册选择」不同。
				const list = [
					{ key: 'camera', text: '拍摄' },
					{ key: 'album', text: '从手机相册选择' }
				];
				if (this.showWechatChat || this.platformIsWeixinMp || this.platformIsApp) {
					list.push({ key: 'wechatFile', text: '从微信聊天选择' });
				}
				return list;
			}
		},
		methods: {
			noop() {},
			handleCancel() {
				this.$emit('update:visible', false);
				this.$emit('cancel');
			},
			handleSelect(item) {
				this.$emit('update:visible', false);
				this.$emit('select', item.key);
			}
		}
	};
</script>

<style lang="scss" scoped>
	.source-sheet-root {
		position: fixed;
		left: 0;
		right: 0;
		top: 0;
		bottom: 0;
		z-index: 100000;
	}

	.source-sheet-mask {
		position: absolute;
		left: 0;
		right: 0;
		top: 0;
		bottom: 0;
		// 甲方图二（老的弹窗）实测遮罩 ≈50%，比原来的 45% 更深
		background: rgba(0, 0, 0, 0.5);
	}

	.source-sheet-panel {
		position: absolute;
		// 左右、底部贴边（不留缝）
		left: 0;
		right: 0;
		bottom: 0;
		// 仅上方两角圆角，下方两角为直角（底部贴屏幕边缘，不圆角）
		// 14px：小程序原生弹窗实测值（28rpx@375 宽 ≈ 14px）
		border-radius: 14px 14px 0 0;
		overflow: hidden;
		// 面板底色必须实色：下方要留出 iPhone 底部安全区（小程序原生弹窗同样有这段留白），
		// 透明底会在这段留白里露出深色遮罩，看起来就是「取消下面有一条黑缝」。
		background: #ffffff;
		// iPhone 全面屏底部安全区（无安全区的设备/平台该值为 0，不影响 Android 与小程序）
		padding-bottom: constant(safe-area-inset-bottom);
		padding-bottom: env(safe-area-inset-bottom);
		box-sizing: border-box;
	}

	.source-sheet-item {
		// 56px：小程序原生弹窗实测行高。
		// ⚠️ 这里刻意用 px 而不是 rpx：rpx 会随屏幕宽度放大（宽屏手机上 112rpx 会变成 64px），
		// 而小程序的**原生**操作菜单是固定尺寸，两者就会「宽屏手机上 APP 明显比小程序大一圈」。
		// 用 px 才能在任意机型上与小程序保持一致。
		height: 56px;
		display: flex;
		align-items: center;
		justify-content: center;
		background: #ffffff;

		// 圆角由 .source-sheet-panel 统一裁切，子项不再单独设圆角

		&--pressed {
			background: #f2f4f7;
		}
	}

	// 行间分隔线：参考图实测极淡（#fafafa），比原来的 #eef1f5 更浅
	.source-sheet-item + .source-sheet-item {
		border-top: 1px solid #f5f5f5;
	}

	.source-sheet-item-text {
		// 16px：小程序原生操作菜单的字号（32rpx@375 宽 ≈ 16px）。同样必须用 px，理由见上。
		font-size: 16px;
		color: #1f2d3d;
	}

	// 「取消」与上方选项保持一致的颜色与字号（业务要求：同色同大小）。
	// 原来这里是 color: #6b7280 + font-weight: 500，与选项不同；现统一为
	// .source-sheet-item-text 的 #1f2d3d / 16px / 常规字重。
	// 若日后需要重新区分「取消」，在此单独覆盖 color / font-size / font-weight 即可。

	// 取消项前的浅灰分隔带：参考图实测 9px、颜色 #f7f7f7。
	// 必须是实色浅灰——用透明块会露出深色遮罩，那就是之前看到的「空隙」。
	.source-sheet-gap {
		height: 9px;
		background: #f7f7f7;
	}
</style>
