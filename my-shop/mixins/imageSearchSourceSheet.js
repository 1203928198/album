/**
 * 搜图「上传来源」弹窗 —— 平台差异只收敛在这一处，样式只有一份。
 *
 * 基准（微信小程序 MP-WEIXIN）：`uni.showActionSheet` → 微信原生操作菜单，
 *   文案「拍摄 / 从手机相册选择」，微信端追加「从微信聊天选择」。
 *   小程序是本次对齐的基准，**行为与样式都不改**。
 *
 * 苹果端（APP-PLUS，含 iOS）：`uni.showActionSheet` 渲染的是 iOS/Android 自己的系统弹窗
 *   （iOS UIAlertController 风格：半透明背景、更大的圆角与行距、取消块与选项间距不同），
 *   与小程序不是同一套视觉。甲方要求「苹果端的搜图弹窗样式要和小程序一致」，
 *   因此 APP 端改用共用组件 `components/ImageSearchSourceSheet` —— 它按小程序原生弹窗
 *   实测参数复刻（遮罩 rgba(0,0,0,.5)、仅上方圆角 28rpx、行高 112rpx、
 *   行间分隔线 #f5f5f5、取消前 14rpx #f7f7f7 浅灰带、无图标、文字 32rpx #1f2d3d）。
 *   APP 端不再走系统原生弹窗，避免「小程序是一套、苹果端是另一套」的两份样式漂移。
 *
 * H5：保持原来的 `uni.showActionSheet`（H5 不在本次范围内，不动）。
 *
 * 平台能力差异（2026-10-30 更新）：
 *   - 微信小程序：三项「拍摄 / 从手机相册选择 / 从微信聊天选择」，第三项走原生 wx.chooseMessageFile；
 *   - App（APP-PLUS）：**同样三项、文案逐字一致**。第三项不是直接读微信数据（微信未对 App 开放），
 *     而是「借道自家小程序」：建一次性导入会话 → URL Scheme 唤起微信打开我们的小程序导入页
 *     （subpages/importFromChat）→ 用户在小程序里选聊天图片并「确认导入」→ App 回前台取回文件。
 *     实现见 utils/wxImportSession.js 与 utils/imageSearchMulti.js 的 wechatFile 分支；
 *   - H5：仍是原生 showActionSheet 两项（需求只覆盖 App 与小程序，H5 不动）。
 *   - Android 与 iOS 都由本 mixin 走同一份组件样式，仍然满足「安卓与 iOS 统一」的既有口径。
 *
 * 用法：
 *   mixins: [imageSearchSourceSheet]
 *   template（必须与其它弹窗一样放在 scroll-view 之外）：
 *     <!-- #ifdef APP-PLUS -->
 *     <ImageSearchSourceSheet :visible.sync="imageSearchSourceSheetVisible"
 *       @select="handleImageSearchSourceSheetSelect" @cancel="handleImageSearchSourceSheetCancel" />
 *     <!-- #endif -->
 *   JS：
 *     const key = await this.openImageSearchSourceSheet();
 */
import { openImageSourceSheetSafely } from '@/utils/imageSearchMulti.js';
// #ifdef APP-PLUS
import ImageSearchSourceSheet from '@/components/ImageSearchSourceSheet/ImageSearchSourceSheet.vue';
// #endif

export default {
	// #ifdef APP-PLUS
	components: { ImageSearchSourceSheet },
	// #endif
	data() {
		return {
			// #ifdef APP-PLUS
			// 组件化来源弹窗的显示开关（仅 APP 端使用）
			imageSearchSourceSheetVisible: false,
			// #endif
		};
	},
	methods: {
		/**
		 * 打开搜图来源弹窗。返回值与 openImageSourceSheetSafely() 完全一致，调用方无需分平台：
		 *   'camera' | 'album' | 'wechatFile' —— 用户选中了某个来源
		 *   ''                                —— 用户主动取消（正常路径，不提示）
		 *   null                              —— 弹窗根本没打开（仅原生弹窗可能；组件化弹窗不会）
		 */
		openImageSearchSourceSheet() {
			// #ifdef APP-PLUS
			return this.openImageSearchSourceSheetPanel();
			// #endif
			// #ifndef APP-PLUS
			// 微信小程序（基准）与 H5：仍然走原生 showActionSheet，行为与样式都不动
			return openImageSourceSheetSafely();
			// #endif
		},
		// #ifdef APP-PLUS
		/**
		 * APP 端：用共用组件举出底部操作面板。
		 *
		 * 状态机与原生 showActionSheet 保持一致：只有「选中」和「取消」两种正常出口，
		 * 不会返回 null（组件一定渲染成功），所以调用方不会走到「弹窗打开失败」提示。
		 */
		openImageSearchSourceSheetPanel() {
			return new Promise((resolve) => {
				// resolver 放在实例上而不是 data 里：函数不参与响应式，也不该被 Vue 代理
				this._imageSearchSourceSheetResolve = resolve;
				this.imageSearchSourceSheetVisible = true;
			});
		},
		handleImageSearchSourceSheetSelect(key) {
			this.imageSearchSourceSheetVisible = false;
			const resolve = this._imageSearchSourceSheetResolve;
			this._imageSearchSourceSheetResolve = null;
			if (resolve) resolve(key || '');
		},
		handleImageSearchSourceSheetCancel() {
			// 与原生弹窗点「取消」等价：返回 ''（静默，调用方不提示）
			this.handleImageSearchSourceSheetSelect('');
		},
		// #endif
	}
};
