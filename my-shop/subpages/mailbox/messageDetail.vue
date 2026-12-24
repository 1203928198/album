<template>
	<view class="chat-container" :class="{ 'mp-page-loading': !pageReady }">
		<!-- 顶部导航栏 -->
		<view class="header" :style="{ 'padding-top': statusBarHeight + 'px' }">
			<view class="nav-bar">
				<view class="back-icon" @click="goBack">
					<u-icon name="arrow-left" size="36"></u-icon>
				</view>
				<view class="title">{{ chatTitle || '聊天对象' }}</view>
				<view class="nav-placeholder"></view>
			</view>
		</view>

		<!-- 聊天消息列表 -->
		<scroll-view scroll-y class="message-list" :scroll-top="scrollTop" :scroll-into-view="scrollIntoView"
			:scroll-with-animation="scrollWithAnimation"
			@touchstart="onPullStart" @touchmove="onPullMove" @touchend="onPullEnd"
			@scroll="onScroll" @scrolltoupper="onScrollToUpper">

			<!-- 自定义下拉刷新指示器 -->
			<view class="pull-indicator" :style="{ height: pullIndicatorHeight + 'px', opacity: pullState === 'idle' ? 0 : 1 }">
				<view class="pull-content">
					<view v-if="pullState === 'ready'">释放刷新</view>
					<view v-else-if="pullState === 'refreshing'">
						<view class="pull-dot"></view>
						<view class="pull-dot"></view>
						<view class="pull-dot"></view>
					</view>
					<view v-else>下拉刷新</view>
				</view>
			</view>

			<view class="message-wrapper" v-for="(msg, index) in messageList" :key="getMessageKey(msg, index)"
				:id="getMessageDomId(msg, index)">
				<!-- 时间戳 -->
				<view class="time-stamp" v-if="showTimeStamp(index)">
					{{ formatDisplayTime(msg.createTime) }}
				</view>

				<!-- 消息气泡 -->
				<view class="message-item" :class="msg.isSelf ? 'self' : 'other'">
					<image class="avatar" :src="msg.avatar" mode="aspectFill" />
					<view class="message-block">
						<view v-if="msg.isSelf && msg.sendStatus === 'error'" class="send-status-inline error">
							<u-icon name="close-circle" size="24" color="#fa3534"></u-icon>
							<text class="status-text">发送失败</text>
						</view>
						<view v-else-if="msg.isSelf && msg.sendStatus === 'sending'" class="send-status-inline sending">
							<u-icon name="reload" class="status-loading-icon" size="24" color="#909399"></u-icon>
							<text class="status-text">加载中...</text>
						</view>
						<view class="message-content"
							:class="[msg.isSelf ? 'self-content' : 'other-content', { 'plain-content': msg.messageType === 5, 'media-content': msg.messageType === 2 || msg.messageType === 3, 'recalled-content': !!msg.isRecalled }]"
							@longpress.stop="onMessageLongPress(index)">
							<!-- 已撤回：整条消息替换为居中灰字，和微信一致（双方看到的是同一句提示） -->
							<view v-if="msg.isRecalled" class="recalled-message">
								<text class="recalled-text">{{ msg.isSelf ? '你撤回了一条消息' : '对方撤回了一条消息' }}</text>
							</view>
							<!-- 文本消息 messageType === 1 -->
							<view v-else-if="msg.messageType === 1 || !msg.messageType" class="text-message">
								{{ msg.content }}
							</view>

							<!-- 图片消息 messageType === 2 -->
							<view v-else-if="msg.messageType === 2" class="image-message">
								<!-- 气泡用 400px 缩略图加速首屏，点击预览仍用原图；缩略图失败时回退原图 -->
								<image :src="msg.thumbUrl || msg.mediaUrl" mode="widthFix" class="msg-image"
									@click="previewImage(msg.mediaUrl)" @load="onMessageImageLoad"
									@error="onMessageImageError(index)"></image>
							</view>

						<!-- 视频消息 messageType === 3
						     三端统一成微信样式：封面 + 居中播放按钮 + 右下角时长，点击再全屏播放。
						     原来非 APP 端直接用原生 <video controls>，在小程序里是一块黑色原生控件，
						     既不像微信、也无法叠自定义交互。 -->
						<view v-else-if="msg.messageType === 3" class="video-message" @longpress.stop="onMessageLongPress(index)">
							<view class="msg-video-wrap" @tap="playVideoMsg(index)">
								<image v-if="getVideoPoster(msg)" :src="getVideoPoster(msg)" class="msg-video-poster"
									mode="aspectFill"></image>
								<view class="msg-video-mask">
									<view class="msg-play-btn"></view>
								</view>
								<view v-if="msg.duration" class="video-duration-badge">
									{{ formatDuration(msg.duration) }}
								</view>
							</view>
						</view>

							<!-- 语音消息 messageType === 4 -->
							<view v-else-if="msg.messageType === 4" class="voice-message" @click="playAudioByIndex(index)">
								<u-icon :name="msg.playing ? 'pause-circle-fill' : 'play-circle-fill'" size="40"
									:color="msg.isSelf ? '#111' : '#333'"></u-icon>
								<text class="voice-duration">{{ msg.duration }}''</text>
								<view class="voice-wave" v-if="msg.playing">
									<view class="wave-bar"></view>
									<view class="wave-bar"></view>
									<view class="wave-bar"></view>
								</view>
							</view>


							<!-- 商品卡片消息渲染（格式对齐甲方参考图：左图 + 标题/价格 + 去购买） -->
							<view v-else-if="msg.messageType === 5" class="product-card-message" @tap="goProductDetail(index)">
								<view class="card-msg-body">
									<image class="card-msg-img" :src="buildMediaUrl(msg.productImg)" mode="aspectFill"></image>
									<view class="card-msg-info">
										<view class="card-msg-name">{{ msg.productName || '商品' }}</view>
										<view class="card-msg-price" v-if="productCardPrice(msg)">{{ productCardPrice(msg) }}</view>
									</view>
								</view>
								<view class="card-msg-buy" @tap.stop="goProductDetail(index)">去购买</view>
							</view>


							<!-- 联系方式消息（保留原有功能） -->
							<view v-else-if="msg.isContact" class="contact-info">
								<view class="contact-title">联系方式</view>
								<view class="contact-item">
									<text class="label">手机号:</text>
									<text class="value">{{ msg.phone }}</text>
									<text class="action-btn" @click="makePhoneCall(msg.phone)">拨打</text>
								</view>
								<view class="contact-item">
									<text class="label">微信号:</text>
									<text class="value">{{ msg.wechat }}</text>
									<text class="action-btn" @click="copyText(msg.wechat)">复制</text>
								</view>
							</view>
						</view>
					</view>
				</view>
			</view>

			<!-- 加载更多提示 -->
			<view v-if="loadingMore" class="loading-more">
				<text class="loading-text">加载中...</text>
			</view>
			<view v-else-if="!hasMore && messageList.length > 0" class="no-more">
				没有更多消息了
			</view>
		</scroll-view>

		<!-- 底部输入框 -->
		<view class="input-container">
      <!-- 待发送图片：相册/拍摄选完先本地预览，点「发送」才真正上传 -->
      <view v-if="pendingImage" class="pending-media-bar">
        <image class="pending-media-thumb" :src="pendingImage" mode="aspectFill" @tap="previewPendingImage" />
        <view class="pending-media-tip">点击图片可预览</view>
        <view class="pending-media-remove" @tap="cancelPendingImage">
          <u-icon name="close-circle-fill" size="40" color="#c9ced6"></u-icon>
        </view>
        <view class="pending-media-send" @tap="confirmSendImage">发送</view>
      </view>
			<!--
				询价待发送浮窗（需求变更 2026-10-21）
				原逻辑：从商品详情/列表「询价」进聊天页后，历史消息一加载完就**自动**把商品卡片
				发出去（maybeAutoSendProductCard），用户没有确认机会。
				甲方确认后改为：进聊天页**不自动发送**，只在输入框上方出现这条待发送浮窗，
				用户点「发送询价」才真正发出询价卡片；点 ✕ 放弃本次询价。
				视觉对齐甲方截图：左图 + 标题/价格 + 右上角 ✕ + 右下角橙色按钮
				（按钮文案 2026-10-21 由「发送商品」改为「发送询价」）。
				位置：放在 .input-container 内部、.input-wrapper 之前（即"输入框上方"）。
				刻意不用 position:fixed 浮在消息列表上——固定定位会遮挡最后几条消息，
				且键盘弹起时在小程序端容易与输入框错位；放进输入区让它随输入区一起被顶起。
			-->
			<view v-if="inquiryBarVisible" class="inquiry-bar">
				<!-- 商品图：与聊天里发出的商品卡片同一套 buildMediaUrl 解析，保证本地预览和发出后显示一致 -->
				<image class="inquiry-bar-img" :src="buildMediaUrl(productImg)" mode="aspectFill"></image>
				<view class="inquiry-bar-info">
					<!-- 商品名可能很长（列表页取的是 description），单行省略，完整信息以发出的卡片为准 -->
					<view class="inquiry-bar-name">{{ productName }}</view>
					<!-- 价格：数字补 ¥；「价格私密」这类非数字文案原样显示；空串则整行不渲染 -->
					<view class="inquiry-bar-price" v-if="inquiryBarPriceText">{{ inquiryBarPriceText }}</view>
				</view>
				<!-- 关闭：只隐藏这条浮窗、不退出聊天页（原 closeProductCard 在带商品时会直接 navigateBack） -->
				<view class="inquiry-bar-close" @click.stop="dismissInquiryBar">
					<u-icon name="close" size="24" color="#c0c4cc"></u-icon>
				</view>
				<!-- 按钮文案「发送询价」（2026-10-21 甲方确认由「发送商品」改为「发送询价」：
				     这个动作是把商品作为询价意向发给店主，叫"发送询价"更贴合语义）。
				     这是唯一的发送入口；发送中禁用并显示 loading，避免连点重复发送。 -->
				<view class="inquiry-bar-send" :class="{ 'is-sending': inquiryBarSending }"
					@click.stop="onSendProductCard">
					<u-loading v-if="inquiryBarSending" mode="circle" color="#ffffff" size="26"></u-loading>
					<text class="inquiry-bar-send-text">{{ inquiryBarSending ? '发送中' : '发送询价' }}</text>
				</view>
			</view>

			<view class="input-wrapper">
				<view class="voice-icon" @click="toggleVoiceMode">
					<u-icon name="mic" size="36" color="#333333"></u-icon>
				</view>
				<!-- 微信式输入栏：文本框内侧语音入口，右侧表情与更多操作 -->
				<view v-if="!voiceMode" class="message-input-box">
					<input type="text" class="message-input" v-model="inputMessage"
						:placeholder="inputPlaceholder" confirm-type="send" @confirm="sendMessage" :focus="false"
						@focus="closeEmojiPanel" />
					<view v-if="!inputMessage" class="input-mic-icon" @click="toggleVoiceMode">
						<u-icon name="mic" size="32" color="#8a8a8a"></u-icon>
					</view>
				</view>
				<view v-else class="record-btn" :class="isRecording ? 'recording' : ''" @touchstart="onRecordStart"
					@touchend="onRecordEnd" @touchcancel="onRecordCancel">
					{{ isRecording ? '松开 发送' : '按住 说话' }}
				</view>
				<view class="emoji-icon" @click="toggleEmojiPanel">
					<view class="emoji-face"><view class="emoji-eyes"></view><view class="emoji-mouth"></view></view>
				</view>
				<view class="plus-icon" @click="showMoreOptions">
					<u-icon name="plus" size="36" color="#333333"></u-icon>
				</view>
			</view>

			<!-- 轻量表情面板：选择后追加到当前输入内容 -->
			<view v-if="showEmojiPanel" class="emoji-panel">
				<view class="emoji-grid">
					<text v-for="(emoji, index) in emojiOptions" :key="index" class="emoji-choice" @click="appendEmoji(emoji)">{{ emoji }}</text>
				</view>
				<view class="emoji-panel-footer" @click="closeEmojiPanel">完成</view>
			</view>

			<!-- 更多操作面板 -->
			<view v-if="showMorePanel" class="more-options-panel">
				<view class="option-grid">
					<view class="option-item" @click="chooseFromAlbum">
						<view class="option-icon">
							<u-icon name="photo" size="46" color="#333333"></u-icon>
						</view>
						<text class="option-text">相册</text>
					</view>
					<view class="option-item" @click="chooseFromCamera">
						<view class="option-icon">
							<u-icon name="camera" size="46" color="#333333"></u-icon>
						</view>
						<text class="option-text">拍摄</text>
					</view>
					<!-- 图片/视频入口已合并到「相册」「拍摄」（pickMedia 内部按 fileType 分流）。 -->
				</view>
				<!-- APP实时通知设置保留，但移出常驻输入区，避免键盘弹起时多出一整行；小程序端不显示。 -->
				<!-- #ifdef APP-PLUS -->
				<view class="chat-push-setting" @click.stop>
					<text class="chat-push-setting-label">APP实时通知</text>
					<switch :checked="chatPushEnabled" color="#3576f5" @change="onChatPushChange" />
				</view>
				<!-- #endif -->
			</view>
		</view>

		<!-- 图片预览组件 -->
		<ImagePreview ref="imagePreview" />
		<!-- 【合并说明 2026-10-22】master 侧的「商品卡片发送弹窗」(.product-card-popup) 已整体删除，
		     不再保留：ours 分支按甲方 2026-10-21 的需求变更，把“进页面自动发送/失败后手动重试”的
		     大卡片弹窗，换成了输入框上方的「询价待发送浮窗」(.inquiry-bar，见上方模板)。
		     弹窗依赖的 showProductCard / closeProductCard / sendProductCard 的旧签名都已不存在，
		     若保留这段模板，编译会因 showProductCard 未定义、closeProductCard 未定义而报错，
		     且运行时点“发送”会走已废弃的自动发送分支。发送能力统一由浮窗的
		     onSendProductCard → sendProductCard 提供。 -->

	</view>
</template>

<script>
	import {
		uploadUrl,
		wsUrl
	} from '@/utils/BaseUrl';
	import ImagePreview from '@/subpages/mailbox/components/ImagePreview/ImagePreview.vue';
	// 商品卡片消息（messageType=5）的 content 编解码
	import { buildProductCardContent, parseProductCardContent, formatProductCardPrice } from '@/utils/chatProductCard.js';
	// 待发送商品卡片的一次性交接（进页面前由 utils/contact.js 暂存）
	import { consumePendingProductCard } from '@/utils/contact.js';
	// 聊天图片气泡使用缩略图加载（点击预览仍为原图）
	import { getListThumbUrl } from '@/utils/imageUrl.js';
	// 全局 WebSocket 单例：聊天撤回 / 未读数推送都走这个连接（与信箱页、首页同一套）。
	import { getWebSocketService } from '@/utils/websocket.js';

	/**
	 * 可撤回时间窗口：2 分钟（与微信、与后端 ChatServiceImpl#RECALL_WINDOW_MILLIS 保持一致）。
	 * 前端先判一次只是为了让菜单少一个必然失败的选项，最终以后端校验为准。
	 */
	const RECALL_WINDOW_MS = 2 * 60 * 1000;

	export default {
		components: {
			ImagePreview
		},
		data() {
			return {
				//
				uploadsrc: uploadUrl,
				statusBarHeight: 0,
				chatTitle: "",
				sessionId: "",
				toUserId: null,
				currentUserId: null,
				inputMessage: "",
				// 输入框占位文案：微信原生聊天输入框本身没有占位文字，这里保持空串。
				// 必须走动态绑定（:placeholder）——静态写 placeholder="" 时，小程序模板编译器会把它
				// 生成为布尔 true，输入框里就会直接显示一个 "true"（真实踩坑）。
				inputPlaceholder: "",
				scrollTop: 0,
				scrollIntoView: '',
				messageList: [],
				lastId: null,
				loadingMore: false,
				hasMore: true,
				voiceMode: false,
				showMorePanel: false,
				showEmojiPanel: false,
				emojiOptions: ['😀', '😁', '😂', '🤣', '😊', '😍', '😘', '😎', '🥰', '😭', '😅', '😋', '😮', '😴', '🤔', '😡', '👍', '👎', '👏', '🙏', '💪', '❤️', '🎉', '😜'],
				chatPushEnabled: true,
				pendingImage: "", // 相册/拍摄选完的图片临时路径，点「发送」后才上传
				isRecording: false,
				recordTimer: null,
				recorderManager: null,
				recordStartAt: 0,
				recordCanceled: false,
				messageHandler: null,
				innerAudioContext: null,
				currentAudioIndex: null,

			scrollWithAnimation: false, // 滚动动画开关
			pullState: 'idle', // 下拉状态: idle/pulling/ready/refreshing
			pullDistance: 0, // 下拉距离(px)
			pullStartY: 0, // 触摸起始Y坐标
			isAtTop: true, // scroll-view是否在顶部
			pullRefreshing: false, // 是否正在下拉刷新（区别于首次加载）
				isFirstLoad: true, // 首次加载标记
				pageReady: true, // 小程序端首屏渲染控制（APP端始终 true）
				// 打开聊天定位最新消息（对齐微信）：
				// stickToBottom 表示"当前停在底部，新消息应自动跟随"；
				// stickWindowUntil 是首屏贴底窗口的截止时间，窗口内图片加载完成会重新贴底；
				// programmaticScrollUntil 用来区分程序定位触发的 scroll 和用户手动滚动。
				stickToBottom: true,
				stickWindowUntil: 0,
				programmaticScrollUntil: 0,
				listClientHeight: 0,
				bottomScrollTick: 0,
				maxScrollReached: 0, // 部分端 scroll 事件不带 scrollHeight，用它兜底判断是否回到过底部
				initialPageSize: 20,
				historyPageSize: 20,
				currentUserInfo: null, // 当前用户信息
				otherUserInfo: null, // 对方用户信息
				userInfoCache: new Map(), // 用户信息缓存

				productId:'',
				productName:'',
				productImg:'',
				productPrice:'',
				// 【合并说明 2026-10-22】此处只保留 ours 的「询价待发送浮窗」状态字段，
				// master 的 showProductCard / productCardPending / productCardAutoSending /
				// productCardAutoSent 四个字段随“进页面自动发送”方案一起废弃，不再声明：
				// 保留它们会让 maybeAutoSendProductCard 的残留代码有变量可写，反而掩盖问题；
				// 且 showProductCard 对应的弹窗模板已删除，留着是死字段。
				// —— 询价待发送浮窗状态（需求变更 2026-10-21）——
				// 浮窗是否显示 = 商品信息齐全 && 用户还没点 ✕ / 还没发出去（见 computed.inquiryBarVisible）
				inquiryBarDismissed: false, // 用户点了 ✕ 放弃本次询价 → 本条不再显示
				inquiryBarSending: false, // 正在发送（按钮 loading + 防连点重复发送）
			};
		},
		computed: {
			pullIndicatorHeight() {
				if (this.pullState === 'refreshing') return 60;
				return this.pullDistance;
			},
			fsVideoProgress() {
				if (!this.fsVideoDuration) return 0;
				return Math.min(100, Math.max(0, (this.fsVideoCurrentTime / this.fsVideoDuration) * 100));
			},
			/**
			 * 询价待发送浮窗是否显示。
			 *
			 * 显示条件（三条全满足）：
			 *  1) 本次进来带了完整商品信息（图片 + 名称）——沿用原来的判定口径，避免一张空白卡片；
			 *  2) 用户还没点 ✕ 放弃（inquiryBarDismissed）；
			 *  3) 还没发送成功（发送成功后同样置 inquiryBarDismissed，浮窗随之消失）。
			 *
			 * 说明：这是"输入框上方的待发送提示"，不参与自动发送；没有商品时（普通聊天入口）
			 * 计算结果恒为 false，模板整块不渲染，普通聊天页与改动前完全一致。
			 * @returns {Boolean}
			 */
			inquiryBarVisible() {
				if (this.inquiryBarDismissed) return false;
				return !!(this.productImg && this.productName);
			},
			/**
			 * 浮窗上展示的价格文案。
			 *
			 * 复用聊天卡片同一套格式化：数字串补 ¥（与商品列表 ￥ 口径一致），
			 * 「价格私密」这类非数字文案原样展示，空串返回空让模板隐藏价格行。
			 * @returns {String}
			 */
			inquiryBarPriceText() {
				return formatProductCardPrice(this.productPrice);
			},
		},
		created() {
			// #ifdef MP-WEIXIN
			// 先隐藏页面，等滚动定位完成后再显示
			this.pageReady = false;
			// 安全兜底：3 秒后无论如何显示，防止接口卡死导致永远白屏
			setTimeout(() => {
				if (!this.pageReady) this.pageReady = true;
			}, 3000);
			// #endif
		},

		onLoad(options) {
			console.log('聊天页面参数:', options);
			// 实时通知开关仅供 App 使用；小程序聊天输入区保持微信式常驻布局。
			// #ifdef APP-PLUS
			const savedPush = uni.getStorageSync('chat_realtime_push_enabled');
			this.chatPushEnabled = savedPush === '' || savedPush === undefined || savedPush === null ? true : !!savedPush;
			this.loadChatPushSetting();
			// #endif
			this.initPage(options);
			this.initRecorder();

			// 添加消息列表监控
			this.$watch('messageList', (newVal, oldVal) => {
				console.log('消息列表变化:', {
					长度: newVal.length,
					最新消息: newVal[newVal.length - 1],
					最后一条消息: newVal[0]
				});
			}, {
				deep: true
			});
		},
		onUnload() {
			this.cleanup();
		},
		onShow() {
			if (!this.sessionId) return;
			this.initWebSocket();
			this.syncLatestMessages();
			this.markAsRead();
		},
		onHide() {
			this.stopAudio();
		},
		onReady() {
			// 记录消息列表可视高度，用于判断用户是否停在底部（微信只在底部时才自动跟随新消息）
			uni.createSelectorQuery().in(this).select('.message-list').boundingClientRect((rect) => {
				if (rect && rect.height) this.listClientHeight = rect.height;
			}).exec();

			// 页面渲染完成后滚动到底部
			if (this.isFirstLoad && this.messageList.length > 0) {
				this.scrollToBottom();
				this.isFirstLoad = false;
			}
		},
		methods: {
			initRecorder() {
				if (this.recorderManager) return;
				this.recorderManager = uni.getRecorderManager();
				this.recorderManager.onStop((res) => {
					if (this.recordCanceled) {
						this.recordCanceled = false;
						return;
					}
					const tempFilePath = res && res.tempFilePath;
					const durationMs = res && typeof res.duration === 'number' ? res.duration : Math.max(0, Date.now() - this.recordStartAt);
					const duration = Math.max(1, Math.ceil(durationMs / 1000));
					if (!tempFilePath) {
						uni.showToast({
							title: '录音失败',
							icon: 'none'
						});
						return;
					}
					// 「说话太短」必须按毫秒判断：上面 duration 已被 Math.max(1, ...) 抬到最小 1 秒，
					// 用 duration < 1 判断永远不成立（死条件），会把不到 1 秒的误触也当语音发出去。
					if (durationMs < 1000) {
						uni.showToast({
							title: '说话时间太短',
							icon: 'none'
						});
						return;
					}
					// 语音发送无反馈: 录音结束到上传完成之间原来没有任何提示，
					// 用户会以为没发出去而反复按住说话。这里补一个轻量「发送中」提示，
					// 与消息气泡上的 sending 态配合，形成即时反馈。
					uni.showToast({ title: '语音发送中...', icon: 'none', duration: 1200 });
					this.sendMediaMessage('voice', tempFilePath, duration);
				});
				// 录音失败也要有反馈：麦克风权限被拒 / 被其它应用占用时，onStop 根本不会触发，
				// 旧实现里只有 onStop，于是「按住说话→松手→什么都没发生」。这里补一条错误提示。
				this.recorderManager.onError((err) => {
					this.isRecording = false;
					if (this.recordTimer) {
						clearTimeout(this.recordTimer);
						this.recordTimer = null;
					}
					console.error('[语音] 录音失败:', err);
					const errMsg = (err && (err.errMsg || err.message)) || '';
					uni.showToast({
						title: errMsg.indexOf('auth') !== -1 || errMsg.indexOf('permission') !== -1
							? '请在设置中允许使用麦克风'
							: '录音失败，请重试',
						icon: 'none'
					});
				});
			},
			/**
			 * 首次打开聊天白屏时间过长: 用户信息改为后台并行补全。
			 *
			 * <p>消息列表先用 storage 里的用户信息渲染（mapServerMessage 本来就有兜底），
			 * 这里拿到真实头像/昵称后再把已渲染消息的头像原地补正，并把标题刷新成对方昵称。
			 * 两个请求并发，互不阻塞；任一失败都只是头像退回默认，不影响消息。</p>
			 */
			async loadChatUserInfo() {
				const tasks = [
					this.getUserInfoById(this.currentUserId)
						.then(info => { this.currentUserInfo = info; })
						.catch(error => { console.error('获取当前用户信息失败:', error); })
				];
				if (this.toUserId) {
					tasks.push(
						this.getUserInfoById(this.toUserId)
							.then(info => {
								this.otherUserInfo = info;
								if (info && info.nickname) this.chatTitle = info.nickname;
							})
							.catch(error => { console.error('获取对方用户信息失败:', error); })
					);
				}
				await Promise.all(tasks);
				this.refreshMessageAvatars();
			},

			/** 用户信息异步补全后，把已渲染消息的头像原地修正（不重排列表） */
			refreshMessageAvatars() {
				const selfAvatar = this.getAvatarUrl(this.currentUserInfo && this.currentUserInfo.avatarName);
				const otherAvatar = this.getAvatarUrl(this.otherUserInfo && this.otherUserInfo.avatarName);
				(this.messageList || []).forEach(msg => {
					const next = msg.isSelf ? selfAvatar : otherAvatar;
					if (next && msg.avatar !== next) this.$set(msg, 'avatar', next);
				});
			},

			async initPage(options) {

				if (options.productId) {
				    this.productId = decodeURIComponent(options.productId);
				  }
				if (options.productImg) {
				    this.productImg = decodeURIComponent(options.productImg);
				  }
				  if (options.productName) {
				    this.productName = decodeURIComponent(options.productName);
				  }
				  if (options.productPrice) {
				    this.productPrice = decodeURIComponent(options.productPrice);
				  }

				   // 商品信息优先从 storage 交接里取（utils/contact.js 进页面前暂存的）。
				   // URL 只带短参数：商品名长一点就会把路径撑爆、参数被丢/截断，
				   // 之前就是那样出现"名称为空 + 图片空白"的残缺卡片。
				   const pending = consumePendingProductCard(options.toUserId)
				   if (!this.productImg && !this.productName && pending) {
				     this.productId = pending.productId || this.productId
				     this.productImg = pending.productImg || ''
				     this.productName = pending.productName || ''
				     this.productPrice = pending.productPrice || ''
				   }

				 console.log('解析后商品数据:', {
				     productId: this.productId,
				     productImg: this.productImg,
				     productName: this.productName,
				     productPrice: this.productPrice
				   })
				   // 【合并说明 2026-10-22】商品卡片的触发方式以 ours 为准（甲方 2026-10-21 变更）：
				   // 进页面不再自动发送，只在输入框上方显示待发送浮窗，用户点「发送询价」才发。
				   // master 的 productCardPending = true（标记待自动发送）属于被废弃的旧方案，
				   // 若同时保留，会因为该字段已不再声明而报错，且与浮窗逻辑重复触发。
				   // 商品卡片（需求变更 2026-10-21）：
				   // 原来这里只置一个"待自动发送"标志，等聊天历史加载完就把商品卡片**自动发出去**；
				   // 甲方确认后改为「进聊天页不发送，先在输入框上方显示待发送浮窗，用户点『发送询价』才发」。
				   // 因此这里不再有任何"待发送/自动发送"的状态写入：
				   // 浮窗是否显示完全由 computed.inquiryBarVisible 依据 productImg + productName 推导，
				   // 这里只保留一条日志便于排查"为什么没弹出浮窗"（信息不完整就不会显示）。
				   if (!this.productImg || !this.productName) {
				     console.warn('商品信息不完整，不显示询价浮窗')
				   } else {
				     console.log('已带商品信息，显示询价待发送浮窗（等待用户点「发送询价」）')
				   }

				this.sessionId = options.sessionId;
				this.chatTitle = decodeURIComponent(options.title || '聊天对象');
				this.toUserId = options.toUserId ? parseInt(options.toUserId) : null;
				this.currentUserId = uni.getStorageSync('userId') || uni.getStorageSync('id');

				if (!this.sessionId) {
					console.error('[聊天页面] 缺少会话ID');
					uni.showToast({
						title: '参数错误',
						icon: 'none'
					});
					setTimeout(() => {
						uni.navigateBack();
					}, 1500);
					return;
				}

				this.calculateStatusBarHeight();
				// 【合并说明 2026-10-22】这一处是双方性能/交互改动的交集，取“两边的优化都保留”：
				//   · theirs（master）：把用户信息改成后台并行补（loadChatUserInfo），
				//     loadMessages 不再等两个 RTT，弱网首屏更快 —— 保留；
				//   · ours（genter/1.0.0）：删掉 loadMessages 完成后的 maybeAutoSendProductCard()
				//     自动发送回调，因为改成用户点「发送询价」才发 —— 保留。
				// 所以最终形态是：loadMessages() 直接调用（不再挂 .then 自动发卡），
				// 紧接着调用 loadChatUserInfo() 并行补头像/昵称。
				// 注意：这里不再调用 maybeAutoSendProductCard()——该方法及其依赖的
				// productCardPending 等字段已随旧方案删除，调用会直接抛未定义。
				// 原实现是 currentUserInfo → otherUserInfo 两个 await 串行跑完，
				// 才去 loadMessages()，弱网下首屏要空等 2 个 RTT 才出内容。
				// 这里把消息拉取提前，用户信息改后台并行补（只影响头像/标题，不影响消息渲染）。
				this.loadMessages();
				this.loadChatUserInfo();
				this.markAsRead();
				this.initWebSocket();
			},

			calculateStatusBarHeight() {
				const systemInfo = uni.getSystemInfoSync();
				this.statusBarHeight = systemInfo.statusBarHeight;
			},

			goBack() {
				uni.navigateBack();
			},

			async loadMessages() {
				if (this.loadingMore || !this.hasMore) return;

				this.loadingMore = true;
				const preserveAnchorId = this.lastId && this.messageList.length > 0 ?
					this.getMessageDomId(this.messageList[0], 0) :
					'';
				try {
					const userInfo = uni.getStorageSync('userInfo');
					const currentUserId = parseInt(userInfo?.userId || userInfo?.id || this.currentUserId);

					if (!currentUserId) {
						console.error('【错误】当前用户ID获取失败');
						this.loadingMore = false;
						return;
					}

					const params = {
						sessionId: this.sessionId,
						pageSize: this.lastId ? this.historyPageSize : this.initialPageSize
					};

					if (this.lastId) {
						params.lastId = this.lastId;
					}

					const res = await this.$get('/chat/message/list', params, { showLoading: false });
					console.log('加载消息响应:', res);

					if (res && res.code === 200) {
						const pageResult = res.data;
						const rawMessages = pageResult.items || [];

						console.log('获取到消息数:', rawMessages.length, 'nextCursor:', pageResult.nextCursor);

						if (rawMessages.length > 0) {
							const messages = rawMessages.map(msg => this.mapServerMessage(msg, currentUserId));
							console.log('messages', messages, userInfo)
							if (this.lastId) {
								// 加载更多历史消息：添加到列表开头
								this.messageList = [...messages.reverse(), ...this.messageList];
								console.log('加载更多，消息总数:', this.messageList.length);
								if (preserveAnchorId) {
									this.$nextTick(() => {
										this.scrollIntoView = preserveAnchorId;
									});
								}
							} else {
								// 首次加载定位底部
								// 下拉刷新时留在原地，不做滚动
								if (this.pullRefreshing) {
									this.messageList = messages.reverse();
								} else {
									this.scrollWithAnimation = false;
									this.messageList = messages.reverse();
									// 打开即贴底，并开一个短窗口：窗口内图片、视频封面异步撑开高度后会再贴一次底，
									// 避免"定位完成 → 图片加载 → 最新消息被顶出可视区"。
									this.stickToBottom = true;
									this.stickWindowUntil = Date.now() + 1500;
									this.scrollToBottom();
									// #ifdef MP-WEIXIN
									// 定位完成后再显示页面
									setTimeout(() => {
										this.pageReady = true;
									}, 250);
									// #endif
								}
								console.log('首次/刷新加载，消息数:', this.messageList.length);
								this.isFirstLoad = false;
							}

							this.lastId = pageResult.nextCursor;
							this.hasMore = pageResult.nextCursor !== null && pageResult.nextCursor !== undefined;
						} else {
							this.hasMore = false;
							console.log('没有更多消息');
						}
					} else {
						console.error('加载消息失败:', res?.message);
						this.hasMore = false;
					}
				} catch (error) {
					console.error('加载消息异常:', error);
					uni.showToast({
						title: '加载消息失败',
						icon: 'none'
					});
				} finally {
					this.loadingMore = false;
					// #ifdef MP-WEIXIN
					// 这三条路径永远不会置 true，只能等 created 里那根 3 秒保险丝 ——
					// 表现就是"打开新会话白屏三秒"。放在 finally 里，任何路径结束都会放行。
					if (!this.pageReady) {
						setTimeout(() => {
							this.pageReady = true;
						}, 250);
					}
					// #endif
				}
			},

			// 刷新消息列表（用于视频发送后的兜底刷新）
			async reloadMessageList() {
				try {
					const userInfo = uni.getStorageSync('userInfo');
					const currentUserId = parseInt(userInfo?.userId || userInfo?.id || this.currentUserId);
					if (!currentUserId) return;

					const res = await this.$get('/chat/message/list', {
						sessionId: this.sessionId,
						pageSize: 20
					}, { showLoading: false });

					if (!res || res.code !== 200) return;

					const rawMessages = res.data?.items || [];
					if (!rawMessages.length) return;

					const mapped = rawMessages.map(m => this.mapServerMessage(m, currentUserId)).reverse();
					this.messageList = mapped;

					console.log('消息列表已刷新，数量:', this.messageList.length);
				} catch (e) {
					console.error('刷新消息列表失败:', e);
				}
			},

			mapServerMessage(msg, currentUserId) {
				const isSelf = String(msg.fromUserId) === String(currentUserId);

				let mediaUrl = this.buildMediaUrl(msg.mediaUrl);

				let avatarUrl;
				if (isSelf) {
					avatarUrl = this.getAvatarUrl(this.currentUserInfo?.avatarName);
				} else {
					avatarUrl = this.getAvatarUrl(this.otherUserInfo?.avatarName);
				}

				const createTime = msg.createTime ?
					(typeof msg.createTime === 'string' ? new Date(msg.createTime).getTime() :
						typeof msg.createTime === 'number' ? msg.createTime : msg.createTime) : Date.now();

				// 商品卡片消息（messageType=5）：商品信息存在 content 的 JSON 里，
				// 这里解析出来铺成 productId/productName/productImg，模板与改动前保持一致。
				const productCard = msg.messageType === 5 ? parseProductCardContent(msg.content) : null;

				const thumbUrl = msg.messageType === 2 ? this.buildImageThumbUrl(mediaUrl || msg.mediaUrl) : '';

				return {
					...msg,
					isSelf: isSelf,
					avatar: avatarUrl || '/static/default-avatar.png',
					sendStatus: 'success',
					mediaUrl: mediaUrl || msg.mediaUrl,
					thumbUrl,
					createTime,
					// 消息撤回：后端 DTO 已在撤回时把 content/mediaUrl 清空，这里只认标记位，
					// 兼容后端返回 1/true/"1" 三种写法（不同序列化配置都可能出现）。
					isRecalled: this.normalizeRecalledFlag(msg.isRecalled),
					recallTime: msg.recallTime || null,
					productId: productCard ? productCard.productId : msg.productId,
					productImg: productCard ? productCard.productImg : msg.productImg,
					productName: productCard ? productCard.productName : msg.productName,
					productPrice: productCard ? productCard.productPrice : msg.productPrice
				};
			},
			/** 撤回标记归一化：后端可能是 1 / true / "1"，统一成布尔值 */
			normalizeRecalledFlag(value) {
				return value === 1 || value === true || value === '1' || value === 'true';
			},
			normalizeIncomingMessage(message) {
				if (!message) return null;
				const first = message && message.payload ? message.payload : message;
				return first && first.payload ? first.payload : first;
			},
			isDuplicateMessage(msg) {
				if (!msg) return true;
				if (msg.id != null && this.messageList.some(m => m && m.id != null && String(m.id) === String(msg.id))) return true;
				if (msg.clientMsgId && this.messageList.some(m => m && m.clientMsgId === msg.clientMsgId)) return true;
				return false;
			},
			async syncLatestMessages() {
				try {
					const userInfo = uni.getStorageSync('userInfo');
					const currentUserId = parseInt(userInfo?.userId || userInfo?.id || this.currentUserId);
					if (!currentUserId) return;
					if (!this.messageList.length) return;

					const res = await this.$get('/chat/message/list', {
						sessionId: this.sessionId,
						pageSize: 20
					}, { showLoading: false });
					if (!res || res.code !== 200) return;

					const rawMessages = res.data?.items || [];
					if (!rawMessages.length) return;

					const mapped = rawMessages.map(m => this.mapServerMessage(m, currentUserId)).reverse();

					const newest = this.messageList[this.messageList.length - 1];
					const newestTime = newest?.createTime || 0;
					const newestId = newest?.id != null ? Number(newest.id) : null;

					const existingIds = new Set();
					const existingClientMsgIds = new Set();
					this.messageList.forEach(m => {
						if (m && m.id != null) existingIds.add(m.id);
						if (m && m.clientMsgId) existingClientMsgIds.add(m.clientMsgId);
					});

					const append = mapped.filter(m => {
						if (!m) return false;
						if (m.id != null && existingIds.has(m.id)) return false;
						if (m.clientMsgId && existingClientMsgIds.has(m.clientMsgId)) return false;
						const t = m.createTime || 0;
						if (t <= newestTime) {
							if (newestId == null || m.id == null) return false;
							return Number(m.id) > newestId;
						}
						return true;
					});

					// 已有消息的撤回状态同步：撤回不产生新消息，只把列表里同 id 的条目打成已撤回。
					// （WS 断线重连 / 从后台切回来时，靠这里补齐「离开期间的撤回」）
					const localById = {};
					this.messageList.forEach(m => {
						if (m && m.id != null) localById[String(m.id)] = m;
					});
					mapped.forEach(m => {
						if (!m || m.id == null || !m.isRecalled) return;
						const local = localById[String(m.id)];
						if (local && !local.isRecalled) this.applyRecallToLocal(m.id);
					});

					if (!append.length) return;

					this.messageList = [...this.messageList, ...append].sort((a, b) => (a.createTime || 0) - (b.createTime || 0));
				} catch (e) {}
			},
			// 工具方法
			getAvatarUrl(avatarName) {
				if (!avatarName) return '/static/default-avatar.png';

				// 如果已经是完整URL，直接返回
				if (avatarName.startsWith('http') || avatarName.startsWith('//')) {
					return avatarName;
				}

				// 如果是相对路径，拼接完整URL
				if (avatarName.startsWith('/uploads/')) {
					return `${this.uploadsrc}${avatarName.replace(/\/uploads\//g, '')}`;
				}

				// 默认情况
				return `${this.uploadsrc}${avatarName}`;
			},

			buildMediaUrl(mediaUrl) {
				if (!mediaUrl) return mediaUrl;
				const value = String(mediaUrl).trim();
				if (!value) return value;
				if (value.startsWith('http') || value.startsWith('//')) return value;
				if (value.startsWith('wxfile://') || value.startsWith('file://') || value.startsWith('content://') ||
					value.startsWith('data:') || value.startsWith('blob:')) return value;

				if (value.startsWith('/uploads/')) {
					const base = this.uploadsrc || '';
					const clean = value.substring('/uploads/'.length).replace(/^\/+/, '');
					return base ? (base.endsWith('/') ? base + clean : base + '/' + clean) : value;
				}
				if (value.startsWith('/api/uploads/')) {
					const base = this.uploadsrc || '';
					const clean = value.substring('/api/uploads/'.length).replace(/^\/+/, '');
					return base ? (base.endsWith('/') ? base + clean : base + '/' + clean) : value;
				}
				if (value.startsWith('/api/')) {
					return this.$baseUrl + value.substring(4);
				}

				const base = this.uploadsrc || '';
				if (!base) return value;
				const clean = value.replace(/^\/+/, '');
				return base.endsWith('/') ? base + clean : base + '/' + clean;
			},

			// ========== 自定义下拉刷新 ==========
			onScroll(e) {
				const detail = (e && e.detail) || {};
				const scrollTop = typeof detail.scrollTop === 'number' ? detail.scrollTop : null;
				if (scrollTop !== null) this.isAtTop = scrollTop <= 5;

				// 程序定位到底部本身也会抛 scroll，这段时间的滚动不算用户操作
				if (Date.now() < this.programmaticScrollUntil) return;
				if (scrollTop === null) return;

				// 用户主动滚动：立即结束首屏贴底窗口，避免图片加载把用户拽回底部
				this.stickWindowUntil = 0;

				const scrollHeight = typeof detail.scrollHeight === 'number' ? detail.scrollHeight : 0;
				let nearBottom;
				if (scrollHeight > 0 && this.listClientHeight > 0) {
					nearBottom = (scrollHeight - scrollTop - this.listClientHeight) <= 80;
				} else {
					// 兜底：event 里没有 scrollHeight 的端，用"曾到达的最大滚动位置"近似底部
					if (scrollTop > this.maxScrollReached) this.maxScrollReached = scrollTop;
					nearBottom = this.maxScrollReached > 0 && scrollTop >= this.maxScrollReached - 80;
				}
				this.stickToBottom = nearBottom;
			},
			onScrollToUpper() {
				this.isAtTop = true;
			},
			onPullStart(e) {
				if (this.pullState === 'refreshing') return;
				var touch = e.touches && e.touches[0];
				if (!touch) return;
				this.pullStartY = touch.clientY;
				// 每次触摸都重置状态，onPullMove 会用 isAtTop 来决定是否响应下拉
				this.pullState = 'idle';
				this.pullDistance = 0;
			},
			onPullMove(e) {
				if (!this.isAtTop || this.pullState === 'refreshing') return;
				var touch = e.touches && e.touches[0];
				if (!touch) return;
				var dy = touch.clientY - this.pullStartY;
				if (dy > 0) {
					this.pullDistance = Math.min(dy * 0.5, 100);
					this.pullState = this.pullDistance >= 60 ? 'ready' : 'pulling';
				} else {
					this.pullDistance = 0;
					this.pullState = 'idle';
				}
			},
			onPullEnd() {
				if (this.pullState === 'ready') {
					this.doRefresh();
				} else {
					this.pullDistance = 0;
					this.pullState = 'idle';
				}
			},
			async doRefresh() {
				if (this.loadingMore) return;
				this.pullRefreshing = true;
				this.pullState = 'refreshing';
				this.lastId = null;
				this.hasMore = true;
				// 保证刷新指示器至少显示 900ms
				var minDelay = new Promise(function (r) { setTimeout(r, 900); });
				try {
					await Promise.all([this.loadMessages(), minDelay]);
				} finally {
					// 刷新完成留在原地，不滚底（用户在上方查看新消息）
					this.pullDistance = 0;
					this.pullState = 'idle';
					this.pullRefreshing = false;
				}
			},

			// 到顶加载历史消息
			loadMoreMessages() {
				if (this.hasMore && !this.loadingMore) {
					this.scrollWithAnimation = true;
					this.loadMessages();
				}
			},

			async sendTextMessage() {
				if (!this.inputMessage.trim()) {
					uni.showToast({
						title: '请输入消息内容',
						icon: 'none'
					});
					return;
				}

				if (!this.toUserId && this.sessionId) {
					this.toUserId = this.parseToUserIdFromSession(this.sessionId);
				}

				if (!this.toUserId) {
					console.error('[发送消息] 缺少接收方用户ID');
					uni.showToast({
						title: '无法发送消息，缺少接收方信息',
						icon: 'none'
					});
					return;
				}

				const clientMsgId = Date.now() + '' + Math.random().toString(36).substr(2, 9);
				const dto = {
					toUserId: this.toUserId,
					clientMsgId: clientMsgId,
					messageType: 1,
					content: this.inputMessage.trim(),
					sessionId: this.sessionId
				};

				try {
					const userInfo = uni.getStorageSync('userInfo');
					const currentUserId = userInfo?.userId || userInfo?.id || this.currentUserId;

					// 先本地显示消息
					const tempMsg = {
						id: null,
						sessionId: this.sessionId,
						fromUserId: currentUserId,
						toUserId: this.toUserId,
						clientMsgId: clientMsgId,
						messageType: 1,
						content: dto.content,
						isRead: 1,
						createTime: Date.now(),
						isSelf: true,
						avatar: this.getAvatarUrl(userInfo?.avatarName) || '/static/default-avatar.png',
						sendStatus: 'sending'
					};

					this.messageList.push(tempMsg);
					this.inputMessage = '';

					// 自己发消息一定回到最新位置，并恢复"跟随新消息"（微信行为）
					this.stickToBottom = true;
					this.stickWindowUntil = 0;
					// 滚动到底部
					this.$nextTick(() => {
						this.scrollToBottom();
					});

					// 发送到服务器
					const res = await this.$post('/chat/send', dto, {
						showLoading: false
					});
					if (res && res.code === 200) {
						// 更新消息状态
						const index = this.messageList.findIndex(m => m.clientMsgId === clientMsgId);
						if (index !== -1) {
							this.messageList[index].sendStatus = 'success';
							this.messageList[index].id = res.data;
						}
					} else {
						throw new Error(res?.message || '发送失败');
					}
				} catch (error) {
					console.error('发送消息失败:', error);
					const index = this.messageList.findIndex(m => m.clientMsgId === clientMsgId);
					if (index !== -1) {
						this.messageList[index].sendStatus = 'error';
					}
					uni.showToast({
						title: '发送失败，请重试',
						icon: 'none'
					});
				}
			},

			async sendMediaMessage(type, filePath, duration = 0) {
				const messageType = type === 'image' ? 2 : type === 'video' ? 3 : 4;
				const clientMsgId = Date.now() + '' + Math.random().toString(36).substr(2, 9);
				const userInfo = uni.getStorageSync('userInfo');
				const currentUserId = userInfo?.userId || userInfo?.id || this.currentUserId;
				const tempMsg = {
					id: null,
					sessionId: this.sessionId,
					fromUserId: currentUserId,
					toUserId: this.toUserId,
					clientMsgId: clientMsgId,
					messageType,
					mediaUrl: filePath,
					duration: duration,
					isRead: 1,
					createTime: Date.now(),
					isSelf: true,
					avatar: this.getAvatarUrl(userInfo?.avatarName) || '/static/default-avatar.png',
					sendStatus: 'sending'
				};
				this.messageList.push(tempMsg);
				// 自己发消息一定回到最新位置，并恢复"跟随新消息"（微信行为）
				this.stickToBottom = true;
				this.stickWindowUntil = 0;
				this.$nextTick(() => {
					this.scrollToBottom();
				});

				try {
					if (!this.toUserId && this.sessionId) {
						this.toUserId = this.parseToUserIdFromSession(this.sessionId);
					}

					if (!this.toUserId) {
						uni.showToast({
							title: '无法发送消息，缺少接收方信息',
							icon: 'none'
						});
						const idx = this.messageList.findIndex(m => m.clientMsgId === clientMsgId);
						if (idx !== -1) this.messageList[idx].sendStatus = 'error';
						return;
					}
					{
						const idx = this.messageList.findIndex(m => m.clientMsgId === clientMsgId);
						if (idx !== -1) this.messageList[idx].toUserId = this.toUserId;
					}

					const uploadRes = await uni.uploadFile({
						url: this.$baseUrl + '/file/chat-media',
						filePath: filePath,
						name: 'file',
						showLoading: false,
						formData: {
							type: type
						}
					});

					if (uploadRes.statusCode === 200) {
						const uploadPayload = typeof uploadRes.data === 'string' ? JSON.parse(uploadRes.data) : uploadRes.data;
						if (!uploadPayload || uploadPayload.success !== true || uploadPayload.code !== 200) {
							throw new Error(uploadPayload?.message || '文件上传失败');
						}
						const mediaData = uploadPayload && uploadPayload.data ? uploadPayload.data : uploadPayload;
						let rawUrl = null;
						if (typeof mediaData === 'string') {
							rawUrl = mediaData;
						} else {
							rawUrl = mediaData?.fileUrl || mediaData?.url || mediaData?.filePath;
						}
						if (!rawUrl && uploadPayload) {
							if (typeof uploadPayload.data === 'string') {
								rawUrl = uploadPayload.data;
							} else {
								rawUrl = uploadPayload.fileUrl || uploadPayload.url || uploadPayload.filePath || rawUrl;
								rawUrl = uploadPayload.data?.fileUrl || uploadPayload.data?.url || uploadPayload.data?.filePath || rawUrl;
								rawUrl = uploadPayload.data?.data?.fileUrl || uploadPayload.data?.data?.url || uploadPayload.data?.data?.filePath || rawUrl;
							}
						}
						const normalizedUrl = this.buildMediaUrl(rawUrl);

						if (!normalizedUrl) {
							console.error('uploadFile返回缺少媒体地址:', uploadPayload);
							throw new Error('上传成功但未返回可用的媒体地址');
						}

						const idx = this.messageList.findIndex(m => m.clientMsgId === clientMsgId);
						if (idx !== -1) this.messageList[idx].mediaUrl = normalizedUrl;

						// 发送到服务器
						const dto = {
							toUserId: this.toUserId,
							clientMsgId: clientMsgId,
							messageType,
							mediaUrl: normalizedUrl,
							duration: duration,
							sessionId: this.sessionId
						};

						const res = await this.$post('/chat/send', dto, {
							showLoading: false
						});
						if (res && res.code === 200) {
							const idx2 = this.messageList.findIndex(m => m.clientMsgId === clientMsgId);
							if (idx2 !== -1) {
								this.messageList[idx2].sendStatus = 'success';
								this.messageList[idx2].id = res.data;
							}
						} else {
							throw new Error(res?.message || '发送失败');
						}
					} else {
						throw new Error('文件上传失败');
					}
				} catch (error) {
					console.error('发送媒体消息失败:', error);
					const idx = this.messageList.findIndex(m => m.clientMsgId === clientMsgId);
					if (idx !== -1) {
						this.messageList[idx].sendStatus = 'error';
					}
					uni.showToast({
						title: '发送失败，请重试',
						icon: 'none'
					});
				}
			},

			onRecordStart() {
				this.recordCanceled = false;
				this.recordStartAt = Date.now();
				this.isRecording = true;
				if (this.recordTimer) clearTimeout(this.recordTimer);
				this.recordTimer = setTimeout(() => {
					if (this.isRecording) this.onRecordEnd();
				}, 60000);
				if (this.recorderManager) {
					this.recorderManager.start({
						format: 'mp3'
					});
				}
			},
			onRecordEnd() {
				this.isRecording = false;
				if (this.recordTimer) {
					clearTimeout(this.recordTimer);
					this.recordTimer = null;
				}
				if (this.recorderManager && !this.recordCanceled) {
					this.recorderManager.stop();
				}
			},
			onRecordCancel() {
				this.recordCanceled = true;
				this.isRecording = false;
				if (this.recordTimer) {
					clearTimeout(this.recordTimer);
					this.recordTimer = null;
				}
				if (this.recorderManager) this.recorderManager.stop();
			},

			parseToUserIdFromSession(sessionId) {
				if (this.currentUserId && sessionId) {
					const parts = String(sessionId).split('_');
					if (parts && parts.length >= 2) {
						for (const part of parts) {
							const id = parseInt(part);
							if (id && id !== this.currentUserId) return id;
						}
					}
				}
				return null;
			},

			getUserInfoById(userId) {
				if (!userId) return Promise.resolve(null);
				const key = String(userId);
				if (this.userInfoCache.has(key)) {
					return Promise.resolve(this.userInfoCache.get(key));
				}
				return this.$get(`/user/profile/${userId}`, {}, {
					showLoading: false,
					showError: false
				}).then(res => {
					if (res && res.code === 200) {
						const data = res && res.data ? res.data : res;
						const userInfo = data && data.user ? data.user : data;
						const processed = this.processUserInfo(userInfo);
						this.userInfoCache.set(key, processed || null);
						return processed || null;
					}
					this.userInfoCache.set(key, null);
					return null;
				}).catch(err => {
					console.error(`获取用户信息失败 (userId: ${userId}):`, err);
					this.userInfoCache.set(key, null);
					return null;
				});
			},

			processUserInfo(raw) {
				if (!raw) return null;

				let userInfo = raw;
				if (raw.user && typeof raw.user === 'object') {
					userInfo = raw.user;
				} else if (raw.data && typeof raw.data === 'object') {
					userInfo = raw.data;
					if (userInfo.user && typeof userInfo.user === 'object') {
						userInfo = userInfo.user;
					}
				}

				const userId = userInfo.userId || userInfo.id;
				if (!userId) return null;

				return {
					userId: userId,
					id: userId,
					nickname: userInfo.nickName || userInfo.nickname || userInfo.username || '',
					avatarName: userInfo.avatarName || userInfo.avatarUrl || userInfo.avatar || '',
					isVip: userInfo.isVip === true || userInfo.isVip === 1
				};
			},

			getMessageKey(msg, index) {
				return (msg && (msg.id || msg.clientMsgId)) || `msg_${index}`;
			},
			getMessageDomId(msg, index) {
				return `msg-${this.getMessageKey(msg, index)}`;
			},
			formatDisplayTime(time) {
				if (!time) return '';
				const now = Date.now(),
					diff = now - time;
				const date = new Date(time);
				const hm = `${date.getHours().toString().padStart(2,'0')}:${date.getMinutes().toString().padStart(2,'0')}`;
				if (diff < 60000) return '刚刚';
				if (diff < 3600000) return `${Math.floor(diff/60000)}分钟前`;
				if (diff < 86400000) return `今天 ${hm}`;
				if (diff < 172800000) return `昨天 ${hm}`;
				return `${date.getFullYear()}/${(date.getMonth()+1).toString().padStart(2,'0')}/${date.getDate().toString().padStart(2,'0')} ${hm}`;
			},
			showTimeStamp(index) {
				if (index === 0) return true;
				const curr = this.messageList[index],
					prev = this.messageList[index - 1];
				if (!curr || !curr.createTime) return false;
				if (!prev || !prev.createTime) return true;
				return (curr.createTime - prev.createTime) > 300000;
			},
			/**
			 * 定位到最新一条消息（微信式：直接贴底，无可见滚动）。
			 * scroll-top 设成同一个值时 scroll-view 不会再次滚动，所以用两个哨兵值交替，
			 * 保证每次调用都能真正触发——首屏图片加载完成后的二次校正依赖这一点。
			 */
			scrollToBottom(animated) {
				this.$nextTick(() => {
					this.scrollWithAnimation = !!animated;
					this.scrollIntoView = null;
					this.bottomScrollTick = (this.bottomScrollTick + 1) % 2;
					this.scrollTop = this.bottomScrollTick ? 999999 : 999998;
					// 程序定位本身会触发 scroll 事件，这段时间内不要误判成用户手动滚动
					this.programmaticScrollUntil = Date.now() + 400;
				});
			},
			/** 是否应该保持在底部（首屏贴底窗口内也算） */
			shouldStickToBottom() {
				return this.stickToBottom || Date.now() < this.stickWindowUntil;
			},
			/** 图片消息异步撑开高度后重新贴底，否则最新消息会被顶出可视区 */
			onMessageImageLoad() {
				if (!this.shouldStickToBottom()) return;
				this.scrollToBottom();
			},
			/**
			 * 图片气泡缩略图：COS 走 imageMogr2，服务端文件走 /api/files/thumb/{宽度}/...
			 * 只处理 http(s) 地址（本地临时路径不能拼 uploadBase），失败时由模板 @error 回退原图。
			 */
			buildImageThumbUrl(url) {
				if (!url || !/^https?:\/\//i.test(url)) return '';
				if (/\.(mp4|mov|m4v|avi|mkv|webm)(\?|#|$)/i.test(url)) return '';
				const thumb = getListThumbUrl(url, this.uploadsrc, 400);
				if (thumb && thumb !== url) return thumb;
				// getListThumbUrl 只覆盖 /api/files/images/，聊天媒体可能落在其他子目录，
				// 这里按同一缩略图服务规则补一次。
				const marker = '/api/files/';
				const idx = url.indexOf(marker);
				if (idx < 0 || url.indexOf('/api/files/thumb/') >= 0) return '';
				return url.slice(0, idx) + marker + 'thumb/400/' + url.slice(idx + marker.length);
			},
			/** 缩略图不可用（服务端不支持该目录等）时回退原图，避免气泡裂图 */
			onMessageImageError(index) {
				const msg = this.messageList[index];
				if (!msg || !msg.thumbUrl) return;
				this.$set(msg, 'thumbUrl', '');
			},
			previewImage(url) {
				if (!url) return;
				if (typeof uni.previewImage === 'function') {
					uni.previewImage({
						urls: [url],
						current: 0
					});
				} else if (this.$refs.imagePreview) {
					this.$refs.imagePreview.open(url);
				} else {
					uni.showToast({
						title: '预览功能暂不可用',
						icon: 'none'
					});
				}
			},
			getVideoPoster(msg) {
				if (!msg) return '';
				// ① 优先使用后端返回的预生成封面
				var coverUrl = msg.coverUrl || msg.thumbUrl || msg.poster;
				if (coverUrl) {
					var built = this.buildMediaUrl(coverUrl);
					if (built) return built;
				}
				// ② 通过 mediaUrl 生成封面
				var url = msg.mediaUrl || '';
				if (!url) return '';
				var normalizedUrl = this.buildMediaUrl(url);
				if (!normalizedUrl) return '';
				var cleanUrl = normalizedUrl.split('?')[0];
				// 本地存储：尝试 .mp4 → .jpeg 替换
				if (cleanUrl.indexOf('/api/files/') !== -1) {
					return cleanUrl.replace(/\.(mp4|mov|avi|m3u8|mkv|webm)$/i, '.jpeg');
				}
				// COS/OSS：云端实时截帧
				if (cleanUrl.indexOf('.myqcloud.com/') !== -1 || cleanUrl.indexOf('.cos.') !== -1) {
					return cleanUrl + '?ci-process=snapshot&time=1&format=jpg&width=400';
				}
				// 兜底：通用截帧参数
				return cleanUrl + '?x-oss-process=video/snapshot,t_1000,f_jpg';
			},
			formatDuration(duration) {
				if (!duration) return '00:00';
				const totalSec = typeof duration === 'string' ? parseInt(duration) : duration;
				if (isNaN(totalSec)) return String(duration);
				const min = Math.floor(totalSec / 60),
					sec = Math.floor(totalSec % 60);
				return `${min.toString().padStart(2,'0')}:${sec.toString().padStart(2,'0')}`;
			},
		/**
		 * 播放聊天里的视频消息。
		 * 三端都从「封面 + 播放按钮」进入，具体播放方式按平台分流：
		 * APP 跳独立播放页、微信小程序走原生全屏预览、H5 新窗口打开。
		 * 注意：本方法不能再放进 #ifdef APP-PLUS —— 模板在三端都绑定了点击事件，
		 * 方法被条件编译裁掉后，微信端点击/长按会直接抛 “not a function”。
		 */
		playVideoMsg(ref) {
			// 小程序端 v-for 的 item 传进事件回调是包装对象（真实字段挂在 $orig 上），
			// 直接读 msg.mediaUrl 是 undefined —— 表现就是「点了没任何反应」。
			// 所以模板统一传 index，这里用 resolveMessageRef 取原消息。
			const msg = this.resolveMessageRef(ref);
			console.log('[视频消息] 点击播放:', ref, msg && {
				messageType: msg.messageType,
				mediaUrl: msg.mediaUrl,
				sendStatus: msg.sendStatus,
				duration: msg.duration
			});
			if (!msg || !msg.mediaUrl) {
				console.warn('[视频消息] 缺少 mediaUrl，无法播放:', ref, msg);
				uni.showToast({ title: '视频地址缺失，无法播放', icon: 'none' });
				return;
			}

			// #ifdef APP-PLUS
			console.log('[视频消息] 跳转 App 播放页:', msg.mediaUrl);
			uni.navigateTo({
				url: `/subpages/mailbox/appVideoPlayer?url=${encodeURIComponent(msg.mediaUrl)}&poster=${encodeURIComponent(this.getVideoPoster(msg))}`
			});
			// #endif

			// #ifdef MP-WEIXIN
			if (typeof uni.previewMedia === 'function') {
				const source = { url: msg.mediaUrl, type: 'video' };
				const poster = this.getVideoPoster(msg);
				if (poster) source.poster = poster;
				console.log('[视频消息] previewMedia 入参:', source);
				uni.previewMedia({
					sources: [source],
					success: () => {
						console.log('[视频消息] previewMedia 打开成功');
					},
					fail: (err) => {
						console.error('[视频消息] previewMedia 失败:', err);
						uni.showToast({ title: '视频无法播放', icon: 'none' });
					}
				});
			} else {
				console.error('[视频消息] 当前基础库不支持 uni.previewMedia');
				uni.showToast({ title: '当前微信版本不支持播放', icon: 'none' });
			}
			// #endif

			// #ifdef H5
			window.open(msg.mediaUrl, '_blank');
			// #endif
		},
		/**
		 * 消息撤回：可撤回 = 自己发的 + 发送未超过 2 分钟 + 后端已确认（有 id）+ 未被撤回。
		 *
		 * <p>本地 messageList 里已经有时间戳，所以「2 分钟」在前端先判一次，把不可能的菜单项直接藏掉；
		 * 真正的时限/归属校验以后端为准（后端返回 9023/9022 时按接口文案提示）。</p>
		 */
		canRecall(msg) {
			if (!msg) return false;
			if (!msg.isSelf) return false;
			if (msg.isRecalled) return false;
			// 没拿到服务端 id 说明还在发送中/发送失败，没有可撤回的对象
			if (msg.id == null || msg.sendStatus !== 'success') return false;
			const t = Number(msg.createTime) || 0;
			if (!t) return false;
			return Date.now() - t <= RECALL_WINDOW_MS;
		},

		/**
		 * 长按气泡菜单。
		 *
		 * <p>⚠️ 小程序端 v-for 的 item 在事件回调里是包装对象，所以这里统一传 index，
		 * 再用 resolveMessageRef 取原对象（与 playAudioByIndex / goProductDetail 同一套口径）。</p>
		 */
		onMessageLongPress(ref) {
			const msg = this.resolveMessageRef(ref);
			if (!msg) return;

			const itemList = [];
			const actions = [];
			const canRecall = this.canRecall(msg);

			if (canRecall) {
				itemList.push('撤回');
				actions.push('recall');
			}

			// 视频：撤回项和原有的「保存到相册 / 分享 / 复制链接」合并到同一个菜单，
			// 否则视频气泡上的长按会被媒体菜单吃掉，永远点不到撤回。
			if (!msg.isRecalled && msg.messageType === 3 && msg.mediaUrl) {
				// #ifndef H5
				itemList.push('保存到相册');
				actions.push('saveVideo');
				// #endif
				// #ifdef APP-PLUS
				itemList.push('分享到微信');
				actions.push('shareVideo');
				// #endif
				itemList.push('复制链接');
				actions.push('copyLink');
			} else if (!msg.isRecalled && msg.messageType === 1 && msg.content) {
				// 文本消息补一个「复制」
				itemList.push('复制');
				actions.push('copy');
			}

			if (!itemList.length) return;

			uni.showActionSheet({
				itemList,
				success: (res) => {
					const action = actions[res.tapIndex];
					if (action === 'recall') {
						this.confirmRecall(msg);
					} else if (action === 'copy') {
						this.copyText(msg.content);
					} else if (action === 'saveVideo') {
						this.downloadChatVideo(msg.mediaUrl);
					} else if (action === 'shareVideo') {
						this.shareVideoToWechat(msg);
					} else if (action === 'copyLink') {
						uni.setClipboardData({ data: msg.mediaUrl });
					}
				}
			});
		},

		confirmRecall(msg) {
			if (!this.canRecall(msg)) {
				uni.showToast({ title: '超过2分钟的消息不能撤回', icon: 'none' });
				return;
			}
			uni.showModal({
				title: '撤回消息',
				content: '确定要撤回这条消息吗？',
				confirmText: '撤回',
				success: (res) => {
					if (res.confirm) this.doRecall(msg);
				}
			});
		},

		async doRecall(msg) {
			if (!msg || msg.id == null) return;
			const messageId = msg.id;
			try {
				uni.showLoading({ title: '撤回中...', mask: true });
				// 后端：POST /chat/message/{id}/recall（仅本人 + 2 分钟内，见 ChatHttpController#recall）
				// resolveOnBusinessError：让「超过2分钟」「只能撤回自己的消息」这类业务错误
				// 以 resolve 形式回来，好把后端文案直接展示给用户，而不是统一成「撤回失败」。
				const res = await this.$post(`/chat/message/${messageId}/recall`, {}, {
					showLoading: false,
					showError: false,
					resolveOnBusinessError: true
				});
				uni.hideLoading();

				if (!res || (res.code !== 200 && res.success !== true)) {
					uni.showToast({
						title: (res && (res.message || res.msg)) || '撤回失败，请稍后重试',
						icon: 'none'
					});
					return;
				}

				this.applyRecallToLocal(messageId);
				uni.showToast({ title: '已撤回', icon: 'success' });
			} catch (e) {
				uni.hideLoading();
				console.error('[聊天] 撤回失败:', e);
				uni.showToast({
					title: (e && (e.message || e.msg)) || '撤回失败，请稍后重试',
					icon: 'none'
				});
			}
		},

		/**
		 * 把撤回状态落到本地列表（撤回接口回包 / WS 撤回事件 / 进入会话同步 共用）。
		 * 只清空业务内容、保留消息位置，避免列表重排导致滚动跳动。
		 */
		applyRecallToLocal(messageId) {
			const index = (this.messageList || []).findIndex(m => m && String(m.id) === String(messageId));
			if (index === -1) return;
			const target = this.messageList[index];
			this.$set(target, 'isRecalled', true);
			this.$set(target, 'content', '');
			this.$set(target, 'mediaUrl', '');
			this.$set(target, 'thumbUrl', '');
			this.$set(target, 'duration', null);
			// 商品卡片撤回后不能再点「去购买」
			this.$set(target, 'productId', '');
			this.$set(target, 'productName', '');
			this.$set(target, 'productImg', '');
			this.$set(target, 'productPrice', '');
		},

		/** WS 撤回事件：{ type: 'RECALL', id, sessionId, ... } */
		handleRecallEvent(payload) {
			if (!payload) return;
			// 只处理当前会话，避免串台
			if (payload.sessionId && this.sessionId && String(payload.sessionId) !== String(this.sessionId)) return;
			const messageId = payload.id != null ? payload.id : payload.messageId;
			if (messageId == null) return;
			this.applyRecallToLocal(messageId);
		},

		downloadChatVideo(url) {
			if (!url) return;
			uni.showLoading({ title: '下载中...' });
			uni.downloadFile({
				url,
				success: (fileRes) => {
					if (fileRes.statusCode !== 200 || !fileRes.tempFilePath) {
						uni.hideLoading();
						uni.showToast({ title: '下载失败', icon: 'none' });
						return;
					}
					uni.saveVideoToPhotosAlbum({
						filePath: fileRes.tempFilePath,
						success: () => {
							uni.hideLoading();
							uni.showToast({ title: '已保存到相册' });
						},
						fail: (err) => {
							uni.hideLoading();
							const errMsg = (err && err.errMsg) || '';
							// 用户拒绝过相册权限时，再调 saveVideoToPhotosAlbum 只会静默失败，必须引导去设置页
							if (errMsg.indexOf('auth') !== -1 || errMsg.indexOf('authorize') !== -1 || errMsg.indexOf('permission') !== -1) {
								uni.showModal({
									title: '无法保存到相册',
									content: '请在设置中允许访问相册后重试',
									confirmText: '去设置',
									success: (r) => {
										if (r.confirm) uni.openSetting();
									}
								});
								return;
							}
							uni.showToast({ title: '保存失败', icon: 'none' });
						}
					});
				},
				fail: (err) => {
					uni.hideLoading();
					console.error('[视频下载] 下载失败:', err);
					uni.showToast({ title: '下载失败', icon: 'none' });
				}
			});
		},
		// #ifdef APP-PLUS
		// 分享视频到微信会话：先按视频媒体分享，失败退回分享链接，再失败复制链接兜底
		shareVideoToWechat(msg) {
			if (!msg || !msg.mediaUrl) return;
			const poster = this.getVideoPoster(msg) || '';
			uni.share({
				provider: 'weixin',
				scene: 'WXSceneSession',
				type: 4,
				href: msg.mediaUrl,
				title: '视频',
				summary: '来自聊天的视频',
				mediaUrl: msg.mediaUrl,
				// 微信 SDK 的视频分享要求带缩略图，空串会直接判失败，没有封面就不传
				imageUrl: poster || undefined,
				fail: (err) => {
					console.warn('[视频分享] 视频分享失败，改为分享链接:', err);
					uni.share({
						provider: 'weixin',
						scene: 'WXSceneSession',
						href: msg.mediaUrl,
						title: '视频',
						summary: '来自聊天的视频',
						imageUrl: poster || undefined,
						fail: () => {
							uni.setClipboardData({
								data: msg.mediaUrl,
								success: () => {
									uni.showToast({ title: '分享失败，链接已复制', icon: 'none' });
								}
							});
						}
					});
				}
			});
		},
		// #endif
		playAudioByIndex(index) {
				if (!this.messageList[index]) return;
				const msg = this.messageList[index];
				if (this.currentAudioIndex === index && this.innerAudioContext && !this.innerAudioContext.paused) {
					this.innerAudioContext.pause();
					msg.playing = false;
					this.currentAudioIndex = null;
					return;
				}
				this.stopAudio();
				if (!msg.mediaUrl) {
					uni.showToast({
						title: '音频不可用',
						icon: 'none'
					});
					return;
				}
				const audio = uni.createInnerAudioContext();
				audio.src = msg.mediaUrl;
				audio.onPlay(() => {
					msg.playing = true;
				});
				audio.onEnded(() => {
					msg.playing = false;
					audio.destroy();
					this.currentAudioIndex = null;
				});
				audio.onError((err) => {
					console.error('音频播放失败:', err);
					msg.playing = false;
					audio.destroy();
					uni.showToast({
						title: '播放失败',
						icon: 'none'
					});
				});
				audio.play();
				this.currentAudioIndex = index;
				this.innerAudioContext = audio;
			},
			stopAudio() {
				if (this.currentAudioIndex !== null && this.messageList[this.currentAudioIndex]) {
					this.messageList[this.currentAudioIndex].playing = false;
				}
				if (this.innerAudioContext) {
					try {
						this.innerAudioContext.stop();
						this.innerAudioContext.destroy();
					} catch (e) {}
					this.innerAudioContext = null;
				}
				this.currentAudioIndex = null;
			},
			sendMessage(event) {
				this.sendTextMessage();
				return false;
			},
			toggleVoiceMode() {
				this.voiceMode = !this.voiceMode;
				if (this.voiceMode) {
					this.showMorePanel = false;
					this.showEmojiPanel = false;
					if (typeof uni.hideKeyboard === 'function') uni.hideKeyboard();
				}
			},
			toggleEmojiPanel() {
				if (this.showEmojiPanel) {
					this.closeEmojiPanel();
					return;
				}
				this.showMorePanel = false;
				this.voiceMode = false;
				if (typeof uni.hideKeyboard === 'function') uni.hideKeyboard();
				this.showEmojiPanel = true;
			},
			closeEmojiPanel() {
				this.showEmojiPanel = false;
			},
			appendEmoji(emoji) {
				this.inputMessage = String(this.inputMessage || '') + emoji;
			},
			showMoreOptions() {
				this.showMorePanel = !this.showMorePanel;
				if (this.showMorePanel) {
					this.voiceMode = false;
					this.showEmojiPanel = false;
					if (typeof uni.hideKeyboard === 'function') uni.hideKeyboard();
				}
			},
			async loadChatPushSetting() {
				try {
					const res = await this.$get('/user/settings/chat-push', {}, { showLoading: false });
					const enabled = res && res.data && res.data.enabled;
					if (enabled === false || enabled === true) {
						this.chatPushEnabled = enabled;
						uni.setStorageSync('chat_realtime_push_enabled', enabled);
					}
				} catch (e) {
					console.warn('读取聊天实时通知开关失败', e);
				}
			},
			onChatPushChange(e) {
				const enabled = !!(e && e.detail && e.detail.value);
				this.chatPushEnabled = enabled;
				uni.setStorageSync('chat_realtime_push_enabled', enabled);
				this.$post('/user/settings/chat-push', { enabled }, { showLoading: false }).catch(() => {});
				uni.showToast({
					title: enabled ? '已开启实时通知' : '已关闭实时通知',
					icon: 'none'
				});
			},

			chooseFromAlbum() {
				this.pickMedia(['album']);
			},
			chooseFromCamera() {
				this.pickMedia(['camera']);
			},

			// ===== 待发送图片：先本地预览，确认后才上传 =====
			setPendingImage(tempFilePath) {
				this.showMorePanel = false;
				this.showEmojiPanel = false;
				this.pendingImage = tempFilePath;
			},
			previewPendingImage() {
				if (!this.pendingImage) return;
				uni.previewImage({
					urls: [this.pendingImage],
					current: this.pendingImage
				});
			},
			cancelPendingImage() {
				this.pendingImage = "";
			},
			confirmSendImage() {
				if (!this.pendingImage) return;
				const filePath = this.pendingImage;
				this.pendingImage = "";
				// 上传/发送的乐观气泡与失败态由 sendMediaMessage 内部处理
				this.sendMediaMessage("image", filePath);
			},
			// 图片/视频合并入口：一次选择里根据 fileType 分流
			pickMedia(sourceType) {
				this.showMorePanel = false;
				this.showEmojiPanel = false;
				if (typeof uni.chooseMedia !== 'function') {
					this.pickMediaLegacy(sourceType);
					return;
				}
				uni.chooseMedia({
					count: 1,
					mediaType: ['image', 'video'],
					sourceType,
					maxDuration: 60,
					sizeType: ['compressed'],
					success: (res) => {
						const file = res && res.tempFiles && res.tempFiles[0];
						if (!file || !file.tempFilePath) return;
						if (file.fileType === 'video') {
							this.sendMediaMessage('video', file.tempFilePath, Math.round(file.duration || 0));
						} else {
							// 图片先进入输入框上方的预览区，点「发送」才上传；视频保持即选即发
							this.setPendingImage(file.tempFilePath);
						}
					}
				});
			},
			// H5 等 chooseMedia 不可用的端，退化为先选类型再调对应接口
			pickMediaLegacy(sourceType) {
				uni.showActionSheet({
					itemList: ['图片', '视频'],
					success: (res) => {
						if (res.tapIndex === 0) {
							uni.chooseImage({
								count: 1,
								sizeType: ['compressed'],
								sourceType,
								success: (r) => {
									const tempFilePath = r.tempFilePaths && r.tempFilePaths[0];
									if (tempFilePath) this.setPendingImage(tempFilePath);
								}
							});
						} else {
							uni.chooseVideo({
								sourceType,
								maxDuration: 60,
								compressed: true,
								success: (r) => {
									if (r.tempFilePath) this.sendMediaMessage('video', r.tempFilePath, Math.round(r.duration || 0));
								}
							});
						}
					}
				});
			},
			makePhoneCall(phone) {
				if (!phone) return;
				uni.makePhoneCall({
					phoneNumber: String(phone)
				});
			},
			copyText(text) {
				if (!text) return;
				uni.setClipboardData({
					data: String(text),
					success: () => {
						uni.showToast({
							title: '已复制',
							icon: 'success'
						});
					}
				});
			},
			initWebSocket() {
				if (!this.sessionId) return;
				if (this.messageHandler) this.cleanup();
				const token = uni.getStorageSync('token');
				if (!token) return;

				// ① 会话内通道（历史实现，保留）：按 `${wsUrl}/chat/{sessionId}` 直连。
				//    后端只注册了 /ws/chat-miniapp 一个端点，这条 URL 实际连不上，
				//    连通失败也只是打日志、不影响页面 —— 真正的实时消息由下面的全局通道负责。
				try {
					// - 微信小程序端 uni.connectSocket 在个别场景下返回 undefined（拿不到 SocketTask），
					//   这里先拿到返回值再做事件绑定，拿不到就只跳过会话内通道，不影响全局通道。
					let chatWs = null;
					chatWs = uni.connectSocket({
						url: `${wsUrl}/chat/${this.sessionId}`,
						success: () => {
							console.log('[Chat] WebSocket connected');
							if (!chatWs || typeof chatWs.onMessage !== 'function') {
								console.warn('[Chat] 未拿到 SocketTask，跳过会话内通道事件绑定');
								return;
							}
							chatWs.onMessage((res) => {
								this.handleMessage(res.data);
							});
							chatWs.onClose(() => {
								console.log('[Chat] WebSocket closed');
							});
							chatWs.onError((err) => {
								console.error('[Chat] WebSocket error:', err);
							});
							this.messageHandler = chatWs;
						},
						fail: (err) => {
							console.error('[Chat] WebSocket connect fail:', err);
						}
					});
				} catch (e) {
					console.error('[Chat] WebSocket init error:', e);
				}

				// ② 全局通道：后端所有实时推送（新消息 / 撤回 / 未读数）都是走
				//   webSocketService.sendToUser(..., "/queue/messages" | "/queue/unread")
				//   发到 /ws/chat-miniapp 这条全局连接上的。
				//   会话内那条 `${wsUrl}/chat/{sessionId}` 后端并未注册对应端点，
				//   所以真正能收到推送的只有全局单例 —— 这里必须挂上，否则
				//   「对方撤回了我这边没反应」「对方发消息我这边不实时」。
				this.bindGlobalMessageListener();
			},

			bindGlobalMessageListener() {
				if (this._globalMessageUnsubscribe) return; // 避免 onShow 反复绑定
				const service = getWebSocketService();
				if (!service || typeof service.subscribe !== 'function') return;

				// 首屏直接进聊天页时，其它页可能还没建立全局连接，这里兜一次
				try {
					if (typeof service.getIsConnected === 'function' && !service.getIsConnected()
						&& typeof service.connect === 'function') {
						service.connect(wsUrl);
					}
				} catch (e) {
					console.warn('[Chat] 全局 WebSocket 连接失败:', e);
				}

				this._globalMessageUnsubscribe = service.subscribe('/queue/messages', (envelope) => {
					const payload = envelope && envelope.payload ? envelope.payload : envelope;
					if (!payload) return;

					// 撤回事件：只认当前会话
					if (payload.type === 'RECALL' || this.normalizeRecalledFlag(payload.isRecalled)) {
						this.handleRecallEvent(payload);
						return;
					}

					// 普通新消息：只处理当前会话，避免把别的会话的消息塞进本页列表
					if (payload.sessionId && this.sessionId
						&& String(payload.sessionId) !== String(this.sessionId)) {
						return;
					}
					this.handleMessage(payload);
				});
			},

			unbindGlobalMessageListener() {
				if (typeof this._globalMessageUnsubscribe === 'function') {
					try { this._globalMessageUnsubscribe(); } catch (e) {}
				}
				this._globalMessageUnsubscribe = null;
			},
			handleMessage(data) {
				try {
					let message = typeof data === 'string' ? JSON.parse(data) : data;
					message = this.normalizeIncomingMessage(message);
					if (!message) return;

					// 撤回事件：后端撤回成功后推 { type: 'RECALL', id, sessionId, isRecalled: 1 }
					// 必须在 isDuplicateMessage 之前处理 —— 撤回推送的 id 已经存在于列表里，
					// 走普通消息分支会被当成重复消息直接丢掉，表现为「对方撤回了，我这边没反应」。
					if (message.type === 'RECALL' || this.normalizeRecalledFlag(message.isRecalled)) {
						this.handleRecallEvent(message);
						return;
					}

					if (this.isDuplicateMessage(message)) return;
					const userInfo = uni.getStorageSync('userInfo');
					const currentUserId = userInfo?.userId || userInfo?.id || this.currentUserId;
					const mapped = this.mapServerMessage(message, currentUserId);
					if (!mapped.isSelf) {
						this.messageList.push(mapped);
						// 微信行为：停在底部才自动跟随，正在上翻历史时不打断
						if (this.shouldStickToBottom()) {
							this.$nextTick(() => {
								this.scrollToBottom();
							});
						}
						this.markAsRead();
					}
				} catch (e) {
					console.error('[Chat] 处理消息失败:', e);
				}
			},
			markAsRead() {
				if (!this.sessionId) return;
				// 后端是 POST /chat/message/read，body = ReadDTO{sessionId(@NotBlank), lastReadMessageId?}
				// （ChatHttpController:292-312）。旧路径 /chat/read 不存在（spec/jar 均无）→ 404。
				this.$post('/chat/message/read', {
					sessionId: this.sessionId
				}, {
					showLoading: false,
					showError: false
				}).catch(() => {});
			},
			cleanup() {
				if (this.messageHandler) {
					try {
						this.messageHandler.close();
					} catch (e) {}
					this.messageHandler = null;
				}
				this.unbindGlobalMessageListener();
				this.stopAudio();
			},


			/**
			 * 小程序端 v-for 的 item 传进**事件回调**时是包装对象：真实字段挂在 `$orig` 上，
			 * 包装对象自身只有 `$orig` 和 `m8/m12…` 这些模板记忆化字段。
			 * 模板表达式会自动编译成 `msg.$orig.xxx`（所以显示一直正常），
			 * 但 JS 里直接读 `msg.xxx` 全是 undefined。
			 *
			 * 因此事件回调**统一传 `index`**（和语音消息 playAudioByIndex(index) 一样，
			 * 编译结果是直接取作用域变量，最稳），再由 index 在 messageList 里取原消息。
			 * 见 resolveMessageRef()。
			 */
			unwrapMessage(msg) {
				return msg && msg.$orig ? msg.$orig : msg;
			},
			/**
			 * 事件回调参数 → 消息对象。兼容两种：
			 *  · number（模板统一传的 index）→ 从 messageList 取
			 *  · 对象 → 解包 $orig
			 */
			resolveMessageRef(ref) {
				if (typeof ref === 'number') return this.messageList[ref] || null;
				if (typeof ref === 'string' && /^\d+$/.test(ref)) return this.messageList[Number(ref)] || null;
				return this.unwrapMessage(ref);
			},
			// 商品卡片（新增）
			/** 卡片上的价格文案（数字补 ¥，非数字如「价格私密」原样；空串则不显示价格行） */
			productCardPrice(msg) {
				return formatProductCardPrice(msg && msg.productPrice);
			},
			/**
			 * 点商品卡片 / 「去购买」→ 打开该商品详情（甲方 2026-09-28 参考图里的「去购买」）。
			 *
			 * ⚠️ 小程序端 v-for 的 item 传进事件回调时是**包装对象**（只有 `$orig` 与
			 * `m9/m11` 这类记忆化字段），模板表达式会被编译成 `msg.$orig.xxx` 所以显示正常，
			 * 但 JS 里直接读 `msg.productId` 是 undefined —— 表现就是"卡片能正常显示，
			 * 一点「去购买」却报商品信息不完整"。H5 端传的是原对象，所以这里做兼容解包。
			 */
			goProductDetail(ref) {
				const target = this.resolveMessageRef(ref);
				let productId = target && target.productId ? String(target.productId) : '';
				// 兜底：万一拿到的消息没解析过，现场再从 content 里解一次
				if (!productId && target && target.content) {
					const card = parseProductCardContent(target.content);
					if (card && card.productId) productId = String(card.productId);
				}
				console.log('[商品卡片] 去购买:', {
					ref,
					productId,
					messageType: target && target.messageType,
					productName: target && target.productName
				});
				if (!productId) {
					uni.showToast({ title: '商品信息不完整', icon: 'none' });
					return;
				}
				uni.navigateTo({
					url: `/subpages/shop/productDetail/productDetail?id=${encodeURIComponent(productId)}`,
					fail: (err) => {
						console.error('[商品卡片] 打开商品详情失败:', err);
						uni.showToast({ title: '打开商品详情失败', icon: 'none' });
					}
				});
			},
			/**
			 * 关闭询价待发送浮窗（点 ✕）。
			 *
			 * 旧实现 closeProductCard()：只要带了商品信息就 uni.navigateBack() 直接退出聊天页，
			 * 用户想"算了不询价、继续聊两句"都做不到，属于交互 bug。
			 * 现在改为：只隐藏这条浮窗（inquiryBarDismissed = true），**不退出聊天页**。
			 * 本次进入的画面上不再出现；下次从商品页再点「询价」重新进页面时，
			 * 组件是全新实例，标志位复位，浮窗会重新出现。
			 */
			dismissInquiryBar() {
			    this.inquiryBarDismissed = true
			},

			/**
			 * 点「发送询价」按钮的入口（模板绑定）。
			 *
			 * 单独包一层而不是模板直接绑 sendProductCard，是为了：
			 *  · 发送中拦截连点（inquiryBarSending），避免同一件商品被重复发出多条卡片；
			 *  · 在真正发请求前先把按钮切到 loading 态，让"点了有反应"这件事不依赖网络。
			 * 发送成功 / 失败的最终状态由 sendProductCard 收尾。
			 */
			onSendProductCard() {
			    if (this.inquiryBarSending) return
			    this.sendProductCard()
			},

			/**
			 * 发送商品卡片到聊天（messageType = 5）—— 唯一由用户点「发送询价」触发的发送入口。
			 *
			 * 商品信息走 content 的 JSON（后端 chat_message 表没有 product* 列，
			 * 顶层 productName/productImg 会被丢弃；编码规则见 utils/chatProductCard.js）。
			 *
			 * 需求变更 2026-10-21：去掉原来的 opts.auto 自动发送分支。
			 * 原来自动发送时"成功后直接用 navigateBack 退回商品页"，现在用户是在聊天页主动点的，
			 * 发完理应留在聊天页继续沟通（消息列表滚到底看得到刚发出的卡片），
			 * 所以这里成功/失败都不再调用 uni.navigateBack，只把浮窗收起来。
			 *
			 * @returns {Promise<boolean>} 是否发送成功（true = 服务端已确认收到）
			 */
			async sendProductCard() {
			    // 防连点：已经在发送中就直接忽略这次调用（按钮同时显示 loading）
			    if (this.inquiryBarSending) return false

			    const cardData = {
			        img: this.productImg,
			        name: this.productName,
			        title: this.chatTitle,
			    }

			    if (!cardData.img || !cardData.name) {
			        uni.showToast({
			            title: '商品信息不完整',
			            icon: 'none'
			        })
			        return false
			    }

			    if (!this.toUserId && this.sessionId) {
			        this.toUserId = this.parseToUserIdFromSession(this.sessionId)
			    }
			    if (!this.toUserId) {
			        uni.showToast({ title: '无法发送消息，缺少接收方信息', icon: 'none' })
			        return false
			    }

			    const clientMsgId = Date.now() + '' + Math.random().toString(36).substr(2, 9)
			    const content = buildProductCardContent({
			        productId: this.productId,
			        productName: cardData.name,
			        productImg: cardData.img,
			        productPrice: this.productPrice
			    })
			    const dto = {
			        toUserId: this.toUserId,
			        clientMsgId: clientMsgId,
			        messageType: 5,
			        content: content,
			        sessionId: this.sessionId
			    }

			    // 先本地显示（与 sendTextMessage 同一套乐观更新口径）：
			    // id 用 serverMsgId 占位，靠 clientMsgId 与服务端回包去重，不会重复渲染两遍。
			    //
			    // ⚠️ 必须走 mapServerMessage：模板渲染用的是**解析后的字段**
			    // （msg.productName / productImg / productPrice / productId），
			    // 只塞 content 的话这四个字段都是 undefined → 卡片显示成"商品 + 空白图"，
			    // 点「去购买」还会报"商品信息不完整"（真实踩坑）。
			    const userInfo = uni.getStorageSync('userInfo')
			    const currentUserId = (userInfo && (userInfo.userId || userInfo.id)) || this.currentUserId
			    const localMessage = this.mapServerMessage({
			        id: null,
			        sessionId: this.sessionId,
			        fromUserId: currentUserId,
			        toUserId: this.toUserId,
			        clientMsgId: clientMsgId,
			        messageType: 5,
			        content: content,
			        isRead: 1,
			        createTime: Date.now()
			    }, currentUserId)
			    localMessage.sendStatus = 'sending'
			    // 头像：currentUserInfo 还没就绪时用 storage 里的用户信息兜底（与改动前一致）
			    if (!this.currentUserInfo && userInfo && userInfo.avatarName) {
			        localMessage.avatar = this.getAvatarUrl(userInfo.avatarName) || localMessage.avatar
			    }
			    this.messageList.push(localMessage)
			    this.$nextTick(() => {
			        this.scrollToBottom()
			    })

			    // 进入"发送中"态：按钮显示 loading 并由 onSendProductCard/sendProductCard 双重挡连点
			    this.inquiryBarSending = true
			    try {
			        const res = await this.$post('/chat/send', dto, {
			            loadingText: '发送中...'
			        })
			        if (!res || res.code !== 200) {
			            throw new Error((res && res.message) || '发送失败')
			        }

			        const index = this.messageList.findIndex(m => m.clientMsgId === clientMsgId)
			        if (index !== -1) {
			            this.messageList[index].sendStatus = 'success'
			            this.messageList[index].id = res.data
			        }
			        this.$nextTick(() => {
			            this.scrollToBottom()
			        })

			        // 发送成功：收起浮窗（复用 dismissed 标志，浮窗显示条件即失效），
			        // 但**停留当前聊天页**——用户是主动点发送的，发完继续沟通更合理；
			        // 原来手动发送后延迟 navigateBack 退回商品页的行为一并去掉。
			        this.inquiryBarDismissed = true
			        uni.showToast({ title: '已发送', icon: 'success', mask: false })
			        return true
			    } catch (error) {
			        console.error('发送商品卡片失败:', error)
			        const index = this.messageList.findIndex(m => m.clientMsgId === clientMsgId)
			        // 失败：气泡标红提示发送失败，浮窗**保持显示**，用户可以直接再点一次「发送询价」重试
			        if (index !== -1) this.messageList[index].sendStatus = 'error'
			        uni.showToast({ title: '发送失败，请重试', icon: 'none' })
			        return false
			    } finally {
			        this.inquiryBarSending = false
			    }
			},

			// 需求变更 2026-10-21 已删除：
			//  · maybeAutoSendProductCard() —— 进会话自动发送商品卡片（本次改为用户点「发送询价」才发）
			//  · stripProductParamsFromUrl() —— 自动发送成功后抹掉 H5 地址栏商品参数，防止刷新重发；
			//    现在不再自动发送，刷新只会重新显示待发送浮窗，不需要这段逻辑。

		}
	}
</script>

<style lang="scss" scoped>
	.chat-container {
		height: 100vh;
		display: flex;
		flex-direction: column;
		background-color: #f5f5f5;
		overflow: hidden; /* 防止页面滚动 */
		position: relative;
	}

	/* 小程序端：首屏定位完成前隐藏整个页面 */
	/* #ifdef MP-WEIXIN */
	.chat-container.mp-page-loading {
		opacity: 0;
	}
	/* #endif */

	/* 顶部导航栏 */
	.header {
		background: #ffffff;
		width: 100%;
		z-index: 100;
		flex-shrink: 0;
		/* 防止高度塌陷 */
		min-height: 44px;
		box-shadow: 0 1rpx 0 rgba(0,0,0,0.05);
	}

	.nav-bar {
		display: flex;
		align-items: center;
		justify-content: space-between;
		height: 44px;
		padding: 0 16px 0 0;
	}

	.back-icon {
		width: 32px;
		height: 40px;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.title {
		flex: 1;
		text-align: center;
		font-size: 16px;
		font-weight: 600;
		color: #333;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.nav-placeholder {
		width: 40px;
	}

	/* 消息列表 */
	.message-list {
		flex: 1;
		overflow-y: auto;
		// background-color: #f5f5f5;
	}

	.refresh-area {
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 12px 0;
	}

	.refresh-text {
		font-size: 14px;
		color: #909399;
		margin-left: 4px;
	}

	.message-wrapper {
		padding: 0 16px;
	}

	/* 时间戳 */
	.time-stamp {
		text-align: center;
		margin: 12px 0;
	}

	.time-stamp text {
		font-size: 12px;
		color: #999;
		background: rgba(0,0,0,0.04);
		padding: 2px 12px;
		border-radius: 10px;
	}

	/* 消息项 */
	.message-item {
		display: flex;
		margin-bottom: 16px;
		flex-direction: row;

		&.self {
			flex-direction: row-reverse;

			.message-block {
				align-items: flex-end;
			}

			.avatar {
				margin-right: 0;
				margin-left: 8px;
			}
		}

		&.other {
			.avatar {
				margin-right: 8px;
			}
		}
	}

	.avatar {
		width: 38px;
		height: 38px;
		border-radius: 4px;
		flex-shrink: 0;
		// 头像顶部与气泡顶部对齐（原来 margin-top: 18px，导致气泡比头像高出约半个头像）
		margin-top: 0;
	}

	.message-block {
		max-width: calc(100% - 56px);
		display: flex;
		flex-direction: column;
	}

	.send-status-inline {
		display: flex;
		align-items: center;
		margin-bottom: 4px;
		font-size: 12px;

		&.error {
			color: #fa3534;
		}

		&.sending {
			color: #909399;
		}

		.status-loading-icon {
			animation: sendStatusSpin 1s linear infinite;
		}

		.status-text {
			margin-left: 4px;
		}
	}

	@keyframes sendStatusSpin {
		from {
			transform: rotate(0deg);
		}
		to {
			transform: rotate(360deg);
		}
	}

	/* 消息内容 */
	.message-content {
		padding: 8px 12px;
		border-radius: 6px;
		word-break: break-all;
		max-width: 100%;

		&.self-content {
			background: #95ec69;
			color: #111111;
		}

		&.other-content {
			background: #ffffff;
			color: #333333;
		}

		/* 商品卡片（messageType=5）自带白底 + 圆角 + 阴影，不能再套消息气泡，
		   否则自己发的卡片四周会露出一圈蓝底（对方发的是白底，也会多一层方块）。
		   必须放在 self-content / other-content **之后**，同权重靠后覆盖。 */
		&.plain-content {
			padding: 0;
			background: transparent;
			color: inherit;
		}

		/* 图片 / 视频消息与微信一致：不加气泡内边距和底色，封面直接贴边圆角，
		   否则自己发的媒体消息四周会露出一圈绿色（原来是蓝色）。 */
		&.media-content {
			padding: 0;
			background: transparent;
			color: inherit;
		}
	}

	.text-message {
		font-size: 15px;
		line-height: 1.5;
		word-wrap: break-word;
	}

	/* 已撤回消息：与微信一致，气泡收成一条居中灰字提示，
	   不再显示原来的绿/白气泡，也不保留图片、视频、卡片等任何可交互内容。 */
	.message-content.recalled-content {
		padding: 0;
		background: transparent;
		color: inherit;
	}

	.recalled-message {
		padding: 2px 0;
		text-align: center;
		width: 100%;
	}

	.recalled-text {
		font-size: 12px;
		color: #999;
		line-height: 1.6;
	}

	/* 图片消息 */
	.image-message {
		.msg-image {
			max-width: 200px;
			border-radius: 4px;
			display: block;
		}
	}

	/* 视频消息 */
	.video-message {
		overflow: hidden;
		border-radius: 4px;

		.msg-video-wrap {
			position: relative;
			width: 420rpx;
			height: 236rpx;
			background: #000;
			border-radius: 12rpx;
			overflow: hidden;
		}

		.msg-video-poster {
			display: block;
			width: 100%;
			height: 100%;
		}

		.msg-video-mask {
			position: absolute;
			top: 0; left: 0;
			width: 100%;
			height: 100%;
			display: flex;
			align-items: center;
			justify-content: center;
		}

		/* 微信式播放按钮：半透明白色圆 + 深色三角 */
		.msg-play-btn {
			position: relative;
			width: 96rpx;
			height: 96rpx;
			border-radius: 50%;
			background: rgba(255, 255, 255, 0.85);

			&::after {
				content: '';
				position: absolute;
				left: 54%;
				top: 50%;
				transform: translate(-50%, -50%);
				width: 0;
				height: 0;
				border-style: solid;
				border-width: 16rpx 0 16rpx 26rpx;
				border-color: transparent transparent transparent #333333;
			}
		}

		/* 时长角标：贴封面右下角（原来是气泡下方的一行灰字） */
		.video-duration-badge {
			position: absolute;
			right: 10rpx;
			bottom: 10rpx;
			padding: 0 8rpx;
			border-radius: 6rpx;
			background: rgba(0, 0, 0, 0.45);
			color: #ffffff;
			font-size: 20rpx;
			line-height: 32rpx;
		}
	}




	/* 语音消息 */
	.voice-message {
		display: flex;
		align-items: center;
		min-width: 80px;

		.voice-duration {
			font-size: 14px;
			margin-left: 4px;
		}

		.voice-wave {
			display: flex;
			align-items: center;
			margin-left: 6px;

			.wave-bar {
				width: 3px;
				height: 15px;
				background: currentColor;
				margin: 0 1px;
				border-radius: 2px;
				animation: wave 0.8s infinite ease-in-out;

				&:nth-child(2) {
					animation-delay: 0.15s;
				}

				&:nth-child(3) {
					animation-delay: 0.3s;
				}
			}
		}
	}

	/* 商品卡片消息（甲方 2026-09-28 参考图：左图 + 标题/价格 + 整宽「去购买」） */
	.product-card-message {
		width: 260px;
		border-radius: 12px;
		overflow: hidden;
		background: #fff;
		box-shadow: 0 2px 10px rgba(0, 0, 0, 0.06);

		.card-msg-body {
			display: flex;
			padding: 10px;
		}

		image.card-msg-img {
			width: 84px;
			height: 84px;
			border-radius: 8px;
			flex-shrink: 0;
			display: block;
			background: #f6f6f6;
		}

		.card-msg-info {
			flex: 1;
			min-width: 0;
			margin-left: 10px;
			display: flex;
			flex-direction: column;
			justify-content: space-between;
		}

		view.card-msg-name {
			font-size: 14px;
			color: #222;
			line-height: 1.35;
			/* 标题最多两行，超出省略（参考图就是两行截断） */
			display: -webkit-box;
			-webkit-box-orient: vertical;
			-webkit-line-clamp: 2;
			overflow: hidden;
		}

		view.card-msg-price {
			font-size: 16px;
			font-weight: 600;
			color: #ff5000;
			margin-top: 6px;
		}

		view.card-msg-buy {
			height: 40px;
			line-height: 40px;
			text-align: center;
			font-size: 15px;
			font-weight: 600;
			color: #fff;
			background: #ff5000;

			&:active {
				opacity: 0.85;
			}
		}
	}

	/* 联系方式消息 */
	.contact-info {
		.contact-title {
			font-size: 15px;
			font-weight: 600;
			padding: 4px 0 8px;
		}

		.contact-item {
			display: flex;
			gap: 8px;
			font-size: 14px;
			padding: 4px 0;
			align-items: center;

			.label {
				color: inherit;
			}

			.value {
				flex: 1;
				color: inherit;
			}

			.action-btn {
				font-size: 13px;
				// 气泡改微信绿后，原来的 #3cc668 在 #95ec69 底上几乎看不见，改深一档保持对比度
				color: #06ad56;
				border: 1rpx solid #06ad56;
				border-radius: 12rpx;
				padding: 2px 10px;
			}
		}
	}

	/* 加载更多 */
	.loading-more,
	.no-more {
		text-align: center;
		padding: 12px 0;
		font-size: 13px;
		color: #999;
	}

	/* 底部输入 */
	.input-container {
		flex-shrink: 0;
		background: #ededed;
		padding: 8px 12px;
		padding-bottom: calc(8px + constant(safe-area-inset-bottom));
		padding-bottom: calc(8px + env(safe-area-inset-bottom));
	}

	.chat-push-setting {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 16px 20px 0;
		margin-top: 16px;
		border-top: 1rpx solid #ececec;
	}
	.chat-push-setting-label {
		font-size: 13px;
		color: #666;
	}
	.input-wrapper {
		display: flex;
		align-items: center;
	}

	.message-input-box {
		flex: 1;
		min-width: 0;
		height: 34px;
		display: flex;
		align-items: center;
		background: #ffffff;
		border-radius: 8px;
		margin: 0 8px;
		padding: 0 6px 0 10px;
		box-sizing: border-box;
	}

	.input-mic-icon {
		width: 30px;
		height: 32px;
		flex-shrink: 0;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.emoji-face {
		width: 19px;
		height: 19px;
		border: 2px solid #333;
		border-radius: 50%;
		position: relative;
		box-sizing: border-box;
	}

	.emoji-eyes {
		position: absolute;
		top: 4px;
		left: 4px;
		width: 2px;
		height: 2px;
		border-radius: 50%;
		background: #333;
		box-shadow: 6px 0 0 #333;
	}

	.emoji-mouth {
		position: absolute;
		left: 4px;
		bottom: 3px;
		width: 8px;
		height: 4px;
		border-bottom: 1.5px solid #333;
		border-radius: 0 0 8px 8px;
	}

	/* 待发送图片：缩略图 + 取消 + 发送 */
	.pending-media-bar {
		display: flex;
		align-items: center;
		padding: 6px 2px 10px;
	}

	.pending-media-thumb {
		width: 52px;
		height: 52px;
		border-radius: 10px;
		background: #f2f3f5;
		flex-shrink: 0;
	}

	.pending-media-tip {
		flex: 1;
		min-width: 0;
		margin-left: 10px;
		font-size: 13px;
		color: #9aa1ad;
	}

	.pending-media-remove {
		width: 28px;
		height: 28px;
		display: flex;
		align-items: center;
		justify-content: center;
		margin-right: 6px;
		flex-shrink: 0;
	}

	.pending-media-send {
		flex-shrink: 0;
		height: 32px;
		padding: 0 16px;
		border-radius: 16px;
		display: flex;
		align-items: center;
		justify-content: center;
		font-size: 14px;
		color: #ffffff;
		background: linear-gradient(135deg, #5b9df9 0%, #3576f5 100%);
		box-shadow: 0 4rpx 12rpx rgba(53, 118, 245, 0.3);

		&:active {
			transform: scale(0.96);
		}
	}

	.voice-icon,
	.emoji-icon,
	.plus-icon {
		width: 32px;
		height: 32px;
		border-radius: 50%;
		background: #ffffff;
		display: flex;
		align-items: center;
		justify-content: center;
		flex-shrink: 0;
	}

	.message-input {
		flex: 1;
		min-width: 0;
		height: 34px;
		border: none;
		padding: 0;
		font-size: 15px;
		background: transparent;
		margin: 0;
	}

	.record-btn {
		flex: 1;
		height: 34px;
		border-radius: 8px;
		background: #ffffff;
		display: flex;
		align-items: center;
		justify-content: center;
		color: #333;
		font-size: 15px;
		margin: 0 8px;

		&.recording {
			background: #3cc668;
			color: #fff;
		}
	}

	.emoji-panel {
		margin: 10px -12px calc(-8px - constant(safe-area-inset-bottom));
		margin: 10px -12px calc(-8px - env(safe-area-inset-bottom));
		padding: 14px 12px calc(14px + constant(safe-area-inset-bottom));
		padding: 14px 12px calc(14px + env(safe-area-inset-bottom));
		background: #f7f7f7;
		border-top: 1rpx solid #ececec;
	}

	.emoji-grid {
		display: flex;
		flex-wrap: wrap;
	}

	.emoji-choice {
		width: 12.5%;
		height: 44px;
		display: flex;
		align-items: center;
		justify-content: center;
		font-size: 25px;
	}

	.emoji-panel-footer {
		margin-top: 8px;
		padding: 10px 0;
		border-radius: 8px;
		background: #ffffff;
		color: #555;
		font-size: 14px;
		text-align: center;
	}

	/* 更多操作面板（对齐微信发送面板：浅灰底 + 白底圆角方块 + 彩色图标 + 灰色小字，四列网格） */
	.more-options-panel {
		// 抵消父容器左右 padding 与底部安全区，让面板铺满屏幕宽度并延伸到底部
		margin: 10px -12px calc(-8px - constant(safe-area-inset-bottom));
		margin: 10px -12px calc(-8px - env(safe-area-inset-bottom));
		background: #f7f7f7;
		border-top: 1rpx solid #ececec;
		padding: 20px 8px calc(20px + constant(safe-area-inset-bottom));
		padding: 20px 8px calc(20px + env(safe-area-inset-bottom));
	}

	.option-grid {
		display: flex;
		flex-wrap: wrap;
	}

	.option-item {
		width: 25%;
		display: flex;
		flex-direction: column;
		align-items: center;
		padding-bottom: 4px;

		&:active .option-icon {
			background: #ededed;
		}
	}

	.option-icon {
		width: 60px;
		height: 60px;
		display: flex;
		align-items: center;
		justify-content: center;
		background: #ffffff;
		border-radius: 12px;
		margin-bottom: 8px;
		transition: background 0.15s ease;
	}

	.option-text {
		font-size: 12px;
		color: #7f7f7f;
		font-weight: 400;
	}
	/* 【合并说明 2026-10-22】样式块只保留 ours 的 .inquiry-bar：
	   master 的 .product-card-popup 对应弹窗模板已删除，样式留着是死代码；
	   而 .inquiry-bar 之后的声明（display/background/padding/margin-bottom 等）
	   在两侧是共用的，正是浮窗自己的布局属性，故接在 .inquiry-bar 后面。 */
	/*
		询价待发送浮窗（需求变更 2026-10-21，对齐甲方截图红框）
		取代原来的 .product-card-popup（fixed 居中的大卡片 + 绿色「发送」按钮）：
		  · 原来固定在屏幕底部居中，会盖住消息列表最后几条，且和"输入框上方"的位置要求不符；
		  · 现在作为 .input-container 的第一个子元素参与普通文档流，天然位于输入框上方，
		    输入框高度、键盘弹起、更多操作面板展开时都会自动把浮窗一起顶上去，不需要额外算位置。
		因为 .input-container 是上下 padding 8px，浮窗自己只补 margin-bottom 与输入框留出间距。
	*/
	.inquiry-bar {
		position: relative; /* 给右上角 ✕ 做定位参照 */
		display: flex;
		align-items: center;
		background: #ffffff;
		border: 1rpx solid #f0f0f0;
		border-radius: 12rpx;
		box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.06);
		padding: 16rpx;
		margin-bottom: 12rpx;
	}

	/* 商品图：与发出的商品卡片同一个尺寸口径（56px ≈ 112rpx），aspectFill 不变形 */
	.inquiry-bar-img {
		width: 112rpx;
		height: 112rpx;
		border-radius: 8rpx;
		background: #f6f6f6;
		flex-shrink: 0;
	}

	/* 中间的标题 + 价格：flex:1 + min-width:0 让长商品名能正常省略而不是把按钮挤出去 */
	.inquiry-bar-info {
		flex: 1;
		min-width: 0;
		padding: 0 16rpx;
		display: flex;
		flex-direction: column;
		justify-content: center;
	}

	.inquiry-bar-name {
		font-size: 28rpx;
		color: #333;
		line-height: 1.4;
		/* 单行省略：商品名（尤其列表页取 description）可能很长 */
		overflow: hidden;
		white-space: nowrap;
		text-overflow: ellipsis;
	}

	.inquiry-bar-price {
		margin-top: 8rpx;
		font-size: 28rpx;
		color: #333;
		font-weight: 600;
	}

	/* 右上角关闭：热区做到 48rpx，避免小 ✕ 难点中 */
	.inquiry-bar-close {
		position: absolute;
		top: 4rpx;
		right: 4rpx;
		width: 48rpx;
		height: 48rpx;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	/* 发送按钮：橙色主按钮（截图口径 #ff6a00），右下角，与标题/价格右对齐 */
	.inquiry-bar-send {
		align-self: flex-end;
		display: flex;
		align-items: center;
		justify-content: center;
		height: 60rpx;
		padding: 0 24rpx;
		margin-right: 8rpx;
		border-radius: 10rpx;
		background: #ff6a00;
		flex-shrink: 0;

		.inquiry-bar-send-text {
			font-size: 26rpx;
			color: #ffffff;
			font-weight: 500;
		}

		/* 只有 "loading 图标 + 文字" 同时存在时，文字才需要与图标拉开间距；
		   非加载态文字是唯一子元素，不加左边距才能保持居中。
		   u-loading 组件根节点就是 view.u-loading（见 uview-ui/components/u-loading/u-loading.vue:2），
		   所以相邻兄弟选择器在这里成立。 */
		.u-loading + .inquiry-bar-send-text {
			margin-left: 6rpx;
		}

		/* 发送中：降透明度表示不可点（连点由 inquiryBarSending 拦截） */
		&.is-sending {
			opacity: 0.7;
		}
	}

	// 自定义下拉刷新指示器
	.pull-indicator {
		overflow: hidden;
		display: flex;
		align-items: center;
		justify-content: center;
		transition: height 0.25s ease, opacity 0.25s ease;
	}
	.pull-content {
		font-size: 26rpx;
		color: #999;
		text-align: center;
		line-height: 40rpx;
	}
	.pull-dot {
		display: inline-block;
		width: 16rpx;
		height: 16rpx;
		border-radius: 50%;
		background-color: #999;
		margin: 0 8rpx;
		animation: pull-dot-pulse 1.4s ease-in-out infinite;
	}
	.pull-dot:nth-child(2) { animation-delay: 0.2s; }
	.pull-dot:nth-child(3) { animation-delay: 0.4s; }
	@keyframes pull-dot-pulse {
		0%, 100% { opacity: 0.3; }
		50% { opacity: 1; }
	}

	// 动画
	@keyframes wave {

		0%,
		100% {
			transform: scaleY(1);
		}

		50% {
			transform: scaleY(1.5);
		}
	}


</style>
