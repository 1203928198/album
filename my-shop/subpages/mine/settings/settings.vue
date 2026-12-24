<template>
	<view class="settings-page">
	<scroll-view scroll-y class="settings-container" :style="{ height: '100vh' }"
		:refresher-enabled="_refresherEnabled"
		<!-- #ifdef APP-PLUS -->
		:refresher-default-style="_appRefreshStyle"
		<!-- #endif -->
		:refresher-triggered="refreshTriggered"
		@refresherrefresh="onScrollViewRefresh">
	<!-- #ifdef APP-PLUS -->
	<view v-if="refreshTriggered" class="app-refresh-indicator">
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
		<view class="app-refresh-dot"></view>
	</view>
	<!-- #endif -->
		<view class="settings-section">
			<view class="section-header">隐私设置</view>
			<view class="settings-item settings-item--phone-privacy">
				<text>允许他人通过手机号搜索关注我</text>
				<switch :checked="phoneSearchPrivacyLoaded && phoneSearchAllowed" :disabled="!phoneSearchPrivacyLoaded || phoneSearchPrivacySaving" color="#3576f5" @change="onPhoneSearchPrivacyChange" />
			</view>
			<view v-if="phoneSearchPrivacyError" class="settings-item" @tap="loadPhoneSearchPrivacy"><text>{{phoneSearchPrivacyError}}，点击重试</text></view>
		</view>
		<!-- 相册加密设置 -->
		<view class="settings-section">
			<view class="section-header">相册加密</view>
			<view class="settings-item">
				<text>相册可见性</text>
				<picker :range="visibilityOptions" :value="visibilityIndex" @change="changeAlbumVisibility">
					<view class="settings-item-control">
						<view class="picker">{{albumVisibility}}</view>
						<u-icon name="arrow-down" color="#b7bdc7" size="24"></u-icon>
					</view>
				</picker>
			</view>
			<view class="settings-item" v-if="albumVisibility === '密码访问'"
				@click="showPasswordEditModal = true,albumPassword=''">
				<text>访问密码</text>
				<view class="item-value">{{albumPassword}}</view>
			</view>
		</view>

		<!-- 界面显示设置 -->
		<view class="settings-section">
			<view class="section-header">界面显示</view>
			<view class="settings-item">
				<text>库存展示</text>
				<picker :range="inventoryDisplayOptions" range-key="label" :value="inventoryDisplayIndex"
					:disabled="!inventoryDisplayLoaded || inventoryDisplaySaving" @change="onInventoryDisplayPickerChange">
					<view class="settings-item-control">
						<view class="picker">{{ inventoryDisplayOptions[inventoryDisplayIndex].label }}</view>
						<u-icon name="arrow-down" color="#b7bdc7" size="24"></u-icon>
					</view>
				</picker>
			</view>
			<view v-if="inventoryDisplayError" class="settings-item" @tap="loadInventoryDisplaySetting">
				<text>{{ inventoryDisplayError }}，点击重试</text>
			</view>
			<view class="settings-item settings-item--layout">
				<view class="setting-label">
					<text>商品详情页排版</text>
					<text class="setting-desc">动态风格采用朋友圈式图文布局</text>
				</view>
				<view class="detail-style-switch" role="radiogroup" aria-label="商品详情页排版风格">
					<view class="detail-style-option"
						:class="{ 'detail-style-option--active': productDetailStyle === 'style1' }"
						role="radio" :aria-checked="productDetailStyle === 'style1'"
						hover-class="detail-style-option--pressed" @tap="setProductDetailStyle('style1')">
						<u-icon name="photo" :size="26"
							:color="productDetailStyle === 'style1' ? '#3576f5' : '#8b919a'"></u-icon>
						<text>经典</text>
					</view>
					<view class="detail-style-option"
						:class="{ 'detail-style-option--active': productDetailStyle === 'style2' }"
						role="radio" :aria-checked="productDetailStyle === 'style2'"
						hover-class="detail-style-option--pressed" @tap="setProductDetailStyle('style2')">
						<u-icon name="list-dot" :size="26"
							:color="productDetailStyle === 'style2' ? '#3576f5' : '#8b919a'"></u-icon>
						<text>动态</text>
					</view>
				</view>
			</view>
		</view>

		<!-- 商品发布设置 -->
		<view class="settings-section">
			<view class="section-header">商品发布设置</view>

			<!-- AI识别开关 -->
			<view class="settings-item">
				<view class="setting-label">
					<text>启用条形码AI识别</text>
					<text class="setting-desc">自动从商品文案识别条形码</text>
				</view>
				<switch :checked="aiSettings.barcodeEnabled" color="#3576f5" @change="onBarcodeAiChange" />
			</view>

			<view class="settings-item">
				<view class="setting-label">
					<text>启用货号AI识别</text>
					<text class="setting-desc">自动从商品文案识别货号</text>
				</view>
				<switch :checked="aiSettings.productCodeEnabled" color="#3576f5" @change="onProductCodeAiChange" />
			</view>

		</view>

		<!-- 商品转存设置 -->
		<view class="settings-section">
			<view class="section-header">商品转存设置</view>

			<view class="settings-item">
				<view class="setting-label">
					<text>屏蔽商品描述价格</text>
					<text class="setting-desc">在商品描述中隐藏价格信息</text>
				</view>
				<switch :checked="productSettings.hideDescPrice" color="#3576f5" @change="onHideDescPriceChange" />
			</view>

			<view class="settings-item">
				<view class="setting-label">
					<text>提取商品描述价格</text>
					<text class="setting-desc">自动从描述中提取价格填写</text>
				</view>
				<switch :checked="productSettings.autoFillPrice" color="#3576f5" @change="onAutoFillPriceChange" />
			</view>

			<view class="settings-item">
				<view class="setting-label">
						<text>屏蔽商品联系方式</text>
					<text class="setting-desc">自动隐藏商品中的微信号/电话</text>
				</view>
				<switch :checked="productSettings.hideContact" color="#3576f5" @change="onHideContactChange" />
			</view>
			<view class="settings-item">
				<view class="setting-label">
					<text>屏蔽图片联系方式</text>
					<text class="setting-desc">自动隐藏商品图片中的微信号/电话</text>
				</view>
				<switch :checked="productSettings.hideContactImage" color="#3576f5" @change="onHideContactImageChange" />
			</view>
		</view>

		<view class="settings-section" v-if="hasNotifySection">
			<view class="section-header">消息通知</view>
			<template v-if="hasNotifyMiniSubscribe">
				<view class="subsection-header">小程序订阅消息</view>
				<view class="settings-item" v-if="notifyPlatform.shipping">
					<view class="setting-label">
						<text>发货提醒</text>
						<text class="setting-desc">订单发货时的小程序订阅消息</text>
					</view>
					<switch :checked="notifySettings.shipping" color="#3576f5" @change="onNotifyChange('shipping', $event)" />
				</view>
				<view class="settings-item" v-if="notifyPlatform.orderPaid">
					<view class="setting-label">
						<text>下单成功</text>
						<text class="setting-desc">支付成功后的订阅消息</text>
					</view>
					<switch :checked="notifySettings.orderPaid" color="#3576f5" @change="onNotifyChange('orderPaid', $event)" />
				</view>
				<view class="settings-item" v-if="notifyPlatform.orderTrade">
					<view class="setting-label">
						<text>交易通知</text>
						<text class="setting-desc">购买订单交易订阅消息</text>
					</view>
					<switch :checked="notifySettings.orderTrade" color="#3576f5" @change="onNotifyChange('orderTrade', $event)" />
				</view>
				<view class="settings-item" v-if="notifyPlatform.logistics">
					<view class="setting-label">
						<text>物流轨迹</text>
						<text class="setting-desc">发货后查看快递轨迹订阅</text>
					</view>
					<switch :checked="notifySettings.logistics" color="#3576f5" @change="onNotifyChange('logistics', $event)" />
				</view>
				<view class="settings-item" v-if="notifyPlatform.withdraw">
					<view class="setting-label">
						<text>提现通知</text>
						<text class="setting-desc">自营/佣金提现结果订阅</text>
					</view>
					<switch :checked="notifySettings.withdraw" color="#3576f5" @change="onNotifyChange('withdraw', $event)" />
				</view>
			</template>
			<template v-if="hasNotifyAppPush">
				<view class="subsection-header">APP 推送</view>
				<view class="settings-item" v-if="notifyPlatform.appTrade">
					<view class="setting-label">
						<text>APP 交易推送</text>
						<text class="setting-desc">收款、佣金等到账的 APP 推送</text>
					</view>
					<switch :checked="notifySettings.appTrade" color="#3576f5" @change="onNotifyChange('appTrade', $event)" />
				</view>
				<view class="settings-item">
					<view class="setting-label">
						<text>聊天推送</text>
						<text class="setting-desc">离线时 APP 实时通知新聊天消息</text>
					</view>
					<switch :checked="chatPushEnabled" color="#3576f5" @change="onChatPushChange" />
				</view>
			</template>
		</view>

		<!-- 其他功能设置 -->
		<view class="settings-section">
			<view class="section-header">其他功能设置</view>

			<!-- 发货设置：快递/自提/提示语/运费模板入口 -->
			<view class="settings-item" hover-class="settings-item--pressed" @click="navigateToShippingSettings">
				<view class="setting-label">
					<text>发货设置</text>
					<text class="setting-desc">快递/自提开关、提示语、运费模板</text>
				</view>
				<u-icon name="arrow-right" color="#b7bdc7" size="24"></u-icon>
			</view>

			<!-- 云空间主页：容量概览与清理入口 -->
			<view class="settings-item" hover-class="settings-item--pressed" @click="navigateToStorageCleanup">
				<view class="setting-label">
					<text>云空间</text>
					<text class="setting-desc">查看图片、视频和文案占用，管理存储空间</text>
				</view>
				<u-icon name="arrow-right" color="#b7bdc7" size="24"></u-icon>
			</view>

			<!-- 在线聊天开关 -->
			<view class="settings-item">
				<view class="setting-label">
					<view class="label-row">
						<text>在线聊天</text>
						<image class="vip-tag" src="https://qaw.wwyxc.xyz/api/files/images/public/viptag.png" mode="aspectFit" />
					</view>
					<text class="setting-desc">开启后显示在线聊天按钮</text>
				</view>
				<view class="switch-wrapper" @click="onChatSwitchClick">
					<switch :checked="chatSettings.enabled" color="#3576f5" disabled />
				</view>
			</view>
		</view>

		<!-- 用户协议 -->
		<view class="settings-section">
			<view class="section-header">用户协议</view>
			<view class="settings-item" hover-class="settings-item--pressed" @click="navigateToUserAgreement">
				<text>用户服务协议</text>
				<u-icon name="arrow-right" color="#b7bdc7" size="24"></u-icon>
			</view>
			<view class="settings-item" hover-class="settings-item--pressed" @click="navigateToPrivacyPolicy">
				<text>用户隐私协议</text>
				<u-icon name="arrow-right" color="#b7bdc7" size="24"></u-icon>
			</view>
		</view>

		<!-- 账户安全 -->
		<view class="settings-section">
			<view class="section-header">账户安全</view>
			<!-- #ifdef MP-WEIXIN -->
			<view class="settings-item">
				<text>绑定手机号</text>
				<view class="item-value item-value--security-balance item-value--security-phone">{{phoneNumber || '未绑定'}}</view>
				<u-button v-if="hasPhone" size="mini" type="primary" plain @click="showChangePhoneModal">修改</u-button>
				<u-button v-else size="mini" type="primary" @click="showBindPhoneModal">绑定</u-button>
			</view>
			<view class="settings-item">
				<text>登录账号</text>
				<view class="item-value item-value--security-balance">{{loginAccount}}</view>
				<u-button size="mini" type="primary" plain @click="showChangeAccountModal">修改</u-button>
			</view>
			<view class="settings-item">
				<text>登录密码</text>
				<u-button size="mini" type="primary" plain @click="showChangePasswordModal">修改密码</u-button>
			</view>
			<!-- #endif -->
			<!-- #ifndef MP-WEIXIN -->
			<view class="settings-item settings-item-security">
				<text class="security-item-label">绑定手机号</text>
				<view class="security-item-right security-item-right--balance security-item-right--phone">
					<view class="item-value security-item-value security-item-value--balance security-item-value--phone">{{phoneNumber || '未绑定'}}</view>
					<view
						v-if="hasPhone"
						class="security-action-btn security-action-btn--plain"
						@click="showChangePhoneModal"
					>修改</view>
					<view
						v-else
						class="security-action-btn security-action-btn--primary"
						@click="showBindPhoneModal"
					>绑定</view>
				</view>
			</view>
			<view class="settings-item settings-item-security">
				<text class="security-item-label">登录账号</text>
				<view class="security-item-right security-item-right--balance">
					<view class="item-value security-item-value security-item-value--balance">{{loginAccount}}</view>
					<view
						class="security-action-btn security-action-btn--plain"
						@click="showChangeAccountModal"
					>修改</view>
				</view>
			</view>
			<view class="settings-item settings-item-security">
				<text class="security-item-label">登录密码</text>
				<view class="security-item-right">
					<view
						class="security-action-btn security-action-btn--plain"
						@click="showChangePasswordModal"
					>修改密码</view>
				</view>
			</view>
			<!-- #endif -->
		</view>



	<!-- 退出登录 -->
	<view class="logout-section-fixed" >
		<button
			class="logout-btn"
			:disabled="logoutSubmitting"
			@tap.stop="logout"
			>
			{{ logoutSubmitting ? '退出中...' : '退出登录' }}
		</button>
	</view>
	</scroll-view>
	<VipRelease ref="vip_release" />

	<!-- 修改手机号弹窗 -->
	<u-modal
		ref="changePhoneModal"
		v-model="showPhoneModal"
		:title="phoneStep === 1 ? '验证原手机号' : '输入新手机号'"
		:show-cancel-button="true"
		:show-confirm-button="phoneStep === 2"
		:negative-top="120"
		async-close
		@confirm="confirmChangePhone"
		@cancel="closePhoneModal"
	>
		<view class="modal-content">
			<!-- 第一步：验证老手机号 -->
			<view v-if="phoneStep === 1">
				<view class="phone-tip">当前手机号：{{ oldPhone || '已绑定手机' }}</view>
				<view class="verify-code">
					<u-input type="number" placeholder="验证码" v-model="verifyCode" border="bottom" maxlength="6" />
					<u-button size="mini" type="primary" plain @click="sendOldPhoneVerifyCode"
						:loading="phoneSending"
						:disabled="codeSent || phoneSending">
						{{phoneSending ? '发送中...' : (codeSent ? `${countdown}s 后重试` : '获取验证码')}}
					</u-button>
				</view>
				<view style="padding: 20rpx 0;">
					<u-button type="primary" @click="verifyPhoneCode" :loading="verifying" block>验证并继续</u-button>
				</view>
			</view>
			<!-- 第二步：输入新手机号 -->
			<view v-else>
				<u-input type="number" placeholder="新手机号" v-model="newPhone" border="bottom" maxlength="11" />
			</view>
		</view>
	</u-modal>

	<!-- 修改账号弹窗 -->
	<u-modal
		ref="changeAccountModal"
		v-model="showAccountModal"
		title="修改登录账号"
		show-cancel-button
		:negative-top="120"
		async-close
		@confirm="confirmChangeAccount"
		@cancel="closeAccountModal"
	>
		<view class="modal-content">
			<u-input placeholder="新账号：4-20 位字母、数字或下划线" v-model="newAccount" border="bottom" maxlength="20" />
			<view class="verify-code" v-if="!isWithinGracePeriod">
				<u-input type="number" placeholder="验证码" v-model="accountVerifyCode" border="bottom" maxlength="6" />
				<u-button size="mini" type="primary" plain @click="sendAccountVerifyCode"
					:loading="accountSending"
					:disabled="accountCodeSent || accountSending">
					{{accountSending ? '发送中...' : (accountCodeSent ? `${accountCountdown}s 后重试` : '获取验证码')}}
				</u-button>
			</view>
			<view v-else class="grace-tip">
				<text>已验证，10分钟内无需再次验证</text>
			</view>
		</view>
	</u-modal>

	<!-- 修改密码弹窗 -->
	<u-modal
		ref="changePasswordModal"
		v-model="showPasswordModal"
		title="修改登录密码"
		show-cancel-button
		:negative-top="120"
		async-close
		@confirm="confirmChangePassword"
		@cancel="closePasswordModal"
	>
		<view class="modal-content">
			<u-input type="password" placeholder="新密码" v-model="newPassword" border="bottom" maxlength="20" />
			<u-input type="password" placeholder="确认新密码" v-model="confirmPassword" border="bottom" maxlength="20" />
			<view class="verify-code" v-if="!isWithinGracePeriod">
				<u-input type="number" placeholder="验证码" v-model="passwordVerifyCode" border="bottom" maxlength="6" />
				<u-button size="mini" type="primary" plain @click="sendPasswordVerifyCode"
					:loading="passwordSending"
					:disabled="passwordCodeSent || passwordSending">
					{{passwordSending ? '发送中...' : (passwordCodeSent ? `${passwordCountdown}s后重试` : '获取验证码')}}
				</u-button>
			</view>
			<view v-else class="grace-tip">
				<text>已验证，10分钟内无需再次验证</text>
			</view>
		</view>
	</u-modal>

	<!-- 访问密码弹窗 -->
	<u-modal
		ref="albumPasswordModal"
		v-model="showPasswordEditModal"
		title="设置访问密码"
		show-cancel-button
		:negative-top="120"
		async-close
		@confirm="confirmPasswordChange"
		@cancel="cancelAlbumPasswordEdit"
	>
		<view class="modal-content">
			<u-input type="password" placeholder="请输入4-6位数字密码" v-model="albumPassword" border="bottom"
				maxlength="6" />
		</view>
	</u-modal>

	<!-- 绑定手机号弹窗 -->
	<u-modal
		ref="bindPhoneModal"
		v-model="showBindModal"
		title="绑定手机号"
		show-cancel-button
		:negative-top="120"
		async-close
		@confirm="confirmBindPhone"
		@cancel="closeBindModal"
	>
		<view class="modal-content">
			<u-input type="number" placeholder="请输入手机号" v-model="bindPhone" border="bottom" maxlength="11" />
			<view class="verify-code">
				<u-input type="number" placeholder="验证码" v-model="bindVerifyCode" border="bottom" maxlength="6" />
				<u-button size="mini" type="primary" plain @click="sendBindVerifyCode"
					:loading="bindSending"
					:disabled="bindCodeSent || bindSending">
					{{bindSending ? '发送中...' : (bindCodeSent ? `${bindCountdown}s后重试` : '获取验证码')}}
				</u-button>
			</view>
		</view>
	</u-modal>
	</view>
	
</template>

<script>
	import VipRelease from "@/components/Vip/release.vue";
	import { getCurrentUserId } from '@/utils/contact.js';
	import { loadInventoryDisplayConfig, saveInventoryDisplayConfig } from '@/services/inventoryDisplayService.js';
	import baseURL from '@/utils/BaseUrl.js';
	import { clearMailboxUnreadBadge } from '@/utils/tabBar.js';
	import { normalizeProductDetailStyle, readProductDetailStyle, saveProductDetailStyle } from '@/utils/productDetailStyle.js';
	export default {
		components: {
			VipRelease
		},
		data() {
			return {
				inventoryDisplayMode: 'range',
				inventoryDisplayOptions: [
					{ value: 'hidden', label: '不显示库存' },
					{ value: 'exact', label: '显示真实库存' },
					{ value: 'range', label: '显示范围库存' }
				],
				inventoryDisplayLoaded: false,
				inventoryDisplaySaving: false,
				inventoryDisplayError: '',
				// 相册设置
				phoneSearchAllowed: true,
				phoneSearchPrivacyLoaded: false,
				phoneSearchPrivacySaving: false,
				phoneSearchPrivacyError: '',
				phoneSearchPrivacyVersion: 0,
				visibilityOptions: ['所有人可见', '密码访问'],
				albumVisibility: '所有人可见',
				albumPassword: '',
				showPasswordEditModal: false,
				visibilityIndex: 0,
				// 首次渲染即用本地缓存，随后 loadSettings 会再从服务端拉取最新状态覆盖
				productDetailStyle: readProductDetailStyle(),
				productDetailStyleRequestVersion: 0, // 防止风格读写请求竞态

				// AI设置
				aiSettings: {
					barcodeEnabled: false,
					productCodeEnabled: false
				},

				// 商品发布设置
				productSettings: {
					hideDescPrice: false,
					autoFillPrice: false,
					hideContact: false,
					hideContactImage: false,
					hideContactWay:true
				},

				// 在线聊天设置
				chatSettings: {
					enabled: false
				},
				notifySettings: {
					shipping: true,
					orderPaid: true,
					orderTrade: true,
					logistics: true,
					withdraw: true,
					appTrade: true
				},
				notifyPlatform: {
					shipping: true,
					orderPaid: true,
					orderTrade: true,
					logistics: true,
					withdraw: true,
					appTrade: true
				},
				chatPushEnabled: true,

				// 用户信息
				currentUserInfo: {},
				phoneNumber: '',
				loginAccount: '',

				// 修改手机号相关
				showPhoneModal: false,
				oldPhone: '',  // 老手机号（用于显示）
				newPhone: '',  // 新手机号
				verifyCode: '',  // 验证码
				codeSent: false,
				phoneSending: false,  // 验证码发送中（防重复点击重复发短信）
				countdown: 60,
				phoneStep: 1,  // 1=验证老手机号，2=输入新手机号
				verifying: false,  // 验证中状态

				// 修改账号相关
				showAccountModal: false,
				newAccount: '',
				accountVerifyCode: '',
				accountCodeSent: false,
				accountSending: false,  // 验证码发送中
				accountCountdown: 60,

				// 修改密码相关
				showPasswordModal: false,
				newPassword: '',
				confirmPassword: '',
				passwordVerifyCode: '',
				passwordCodeSent: false,
				passwordSending: false,  // 验证码发送中
				passwordCountdown: 60,

				// 绑定手机号相关
				showBindModal: false,
				bindPhone: '',
				bindVerifyCode: '',
				bindCodeSent: false,
				bindSending: false,  // 验证码发送中
				bindCountdown: 60,

				// 定时器
				timers: {},

				// 最后验证时间
				lastVerifiedTime: 0,
				logoutSubmitting: false,
			}
		},
		computed: {
			inventoryDisplayIndex() {
				const index = this.inventoryDisplayOptions.findIndex(option => option.value === this.inventoryDisplayMode);
				return index < 0 ? 2 : index;
			},
			orderTipLength() {
				return (this.orderTipDraft || '').length;
			},
			orderTipStatusText() {
				return this.orderTipText ? '已设置，买家下单时高亮展示' : '买家下单时高亮展示提示内容';
			},
			orderTipPreviewText() {
				return (this.orderTipDraft || '').trim() || '您设置的下单提示将在买家下单时高亮展示，支持输入多行内容';
			},
			hasPhone() {
				const phone = (this.currentUserInfo && this.currentUserInfo.phone) || '';
				return !!(phone && phone.length > 0);
			},
			isWithinGracePeriod() {
				const lastVerified = this.lastVerifiedTime;
				if (!lastVerified) return false;
				const elapsed = Date.now() - lastVerified;
				return elapsed < 10 * 60 * 1000; // 10分钟
			},
			hasNotifyMiniSubscribe() {
				const p = this.notifyPlatform || {};
				return !!(p.shipping || p.orderPaid || p.orderTrade || p.logistics || p.withdraw);
			},
			hasNotifyAppPush() {
				// 聊天推送始终可配；交易推送仍受平台总控
				return true;
			},
			hasNotifySection() {
				return this.hasNotifyMiniSubscribe || this.hasNotifyAppPush;
			}
		},
		onLoad() {
			this._phoneSearchPrivacyDisposed = false;
			this.loadPhoneSearchPrivacy();
			// 安全关闭可能存在的 loading
			try { uni.hideLoading(); } catch(e) {}

			const userInfo = uni.getStorageSync('userInfo') || {};
			this.currentUserInfo = userInfo;
			if (userInfo) {
				this.phoneNumber = this.formatPhoneNumber(userInfo.phone);
				this.loginAccount = userInfo.username;
			}

			this.loadSettings();
			this.loadAlbumSettings();
			// 获取启用条形码ai识别
			this.loadbarcodeAI()
			// 获取商品设置
			this.loadCommodity()
			// 获取聊天设置
			this.loadChatSettings()
			this.loadNotifySwitches()
			this.loadChatPushSetting()
			// 主动同步最新用户信息，避免本地缓存过期导致误判未绑定手机号
			this.refreshCurrentUserInfo()
			// 加载上次验证时间
			this.lastVerifiedTime = uni.getStorageSync('lastVerifiedTime') || 0;
		},
		onShow() {
			if (this._phoneSearchPrivacyAccount && this._phoneSearchPrivacyAccount !== this.phoneSearchPrivacyAccountKey()) {
				this.phoneSearchPrivacySaving = false;
				this.loadPhoneSearchPrivacy();
			}
		},
		onUnload() { this._phoneSearchPrivacyDisposed = true; this.phoneSearchPrivacyVersion++; },
		methods: {
			phoneSearchPrivacyAccountKey() {
				return String(uni.getStorageSync('id') || '') + ':' + String(uni.getStorageSync('__account_epoch__') || 0);
			},
			async loadPhoneSearchPrivacy() {
				if (this.phoneSearchPrivacySaving || this._phoneSearchPrivacyDisposed) return;
				const version = ++this.phoneSearchPrivacyVersion;
				const account = this.phoneSearchPrivacyAccountKey();
				this._phoneSearchPrivacyAccount = account;
				this.phoneSearchPrivacyLoaded = false;
				this.phoneSearchPrivacyError = '';
				try {
					const res = await this.$get('/user/settings/phone-search', {}, {showLoading:false,showError:false});
					if (this._phoneSearchPrivacyDisposed || version !== this.phoneSearchPrivacyVersion || account !== this.phoneSearchPrivacyAccountKey()) return;
					if (!res || res.code !== 200 || res.success === false || !res.data || typeof res.data.enabled !== 'boolean') throw new Error('读取隐私设置失败');
					this.phoneSearchAllowed = res.data.enabled;
					this.phoneSearchPrivacyLoaded = true;
				} catch (error) {
					if (!this._phoneSearchPrivacyDisposed && version === this.phoneSearchPrivacyVersion && account === this.phoneSearchPrivacyAccountKey()) this.phoneSearchPrivacyError = error.message || '读取隐私设置失败';
				}
			},
			async onPhoneSearchPrivacyChange(event) {
				if (!this.phoneSearchPrivacyLoaded || this.phoneSearchPrivacySaving || this._phoneSearchPrivacyDisposed) return;
				if (this._phoneSearchPrivacyAccount !== this.phoneSearchPrivacyAccountKey()) { this.loadPhoneSearchPrivacy(); return; }
				const authToken = uni.getStorageSync('token');
				if (!authToken) { this.phoneSearchPrivacyLoaded = false; this.phoneSearchPrivacyError = '登录已过期，请重新登录'; return; }
				const enabled = !!(event && event.detail && event.detail.value);
				const previous = this.phoneSearchAllowed;
				const account = this.phoneSearchPrivacyAccountKey();
				const version = ++this.phoneSearchPrivacyVersion;
				const current = () => !this._phoneSearchPrivacyDisposed && version === this.phoneSearchPrivacyVersion && account === this.phoneSearchPrivacyAccountKey();
				this.phoneSearchAllowed = enabled;
				this.phoneSearchPrivacySaving = true;
				this.phoneSearchPrivacyError = '';
				try {
					const res = await this.$post('/user/settings/phone-search', {enabled}, {authToken,skipAuthRedirect:true,showLoading:false,showError:false});
					if (!current()) return;
					if (!res || res.code !== 200 || res.success === false || !res.data || res.data.enabled !== enabled) throw new Error((res && res.message) || '保存隐私设置失败');
				} catch (error) {
					if (current()) {
						this.phoneSearchAllowed = previous;
						this.phoneSearchPrivacyError = error.message || '保存隐私设置失败';
						uni.showToast({title:this.phoneSearchPrivacyError,icon:'none'});
					}
				} finally { if (current()) this.phoneSearchPrivacySaving = false; }
			},
			getRequestErrorMessage(error, fallbackMessage) {
				if (typeof error === 'string') {
					return error || fallbackMessage;
				}
				const message = (error && (error.message || error.msg))
					|| (error && error.data && (error.data.message || error.data.msg))
					|| (error && error.response && error.response.data && (error.response.data.message || error.response.data.msg));
				return message || fallbackMessage;
			},
			getChangeAccountErrorMessage(errorOrMessage) {
				const message = typeof errorOrMessage === 'string'
					? errorOrMessage
					: this.getRequestErrorMessage(errorOrMessage, '');
				if (/用户名已存在|账号已存在|已被占用|被占用/.test(message || '')) {
					return '账号已被占用';
				}
				return message || '修改账号失败，请重试';
			},
			clearModalLoading(refName) {
				const modalRef = this.$refs[refName];
				if (modalRef && typeof modalRef.clearLoading === 'function') {
					modalRef.clearLoading();
				}
			},
			clearCountdown(sentKey, countdownKey) {
				if (this.timers[sentKey]) {
					clearInterval(this.timers[sentKey]);
					delete this.timers[sentKey];
				}
				if (sentKey) {
					this[sentKey] = false;
				}
				if (countdownKey) {
					this[countdownKey] = 60;
				}
			},
			resetPhoneModalState(preserveCountdown = false) {
				if (!preserveCountdown) {
					this.clearCountdown('codeSent', 'countdown');
				}
				this.oldPhone = '';
				this.newPhone = '';
				this.verifyCode = '';
				this.phoneStep = 1;
				this.verifying = false;
			},
			closePhoneModal(preserveCountdown = true) {
				this.clearModalLoading('changePhoneModal');
				this.showPhoneModal = false;
				this.resetPhoneModalState(preserveCountdown);
			},
			resetAccountModalState(preserveCountdown = false) {
				if (!preserveCountdown) {
					this.clearCountdown('accountCodeSent', 'accountCountdown');
				}
				this.newAccount = '';
				this.accountVerifyCode = '';
			},
			closeAccountModal(preserveCountdown = true) {
				this.clearModalLoading('changeAccountModal');
				this.showAccountModal = false;
				this.resetAccountModalState(preserveCountdown);
			},
			resetPasswordModalState(preserveCountdown = false) {
				if (!preserveCountdown) {
					this.clearCountdown('passwordCodeSent', 'passwordCountdown');
				}
				this.newPassword = '';
				this.confirmPassword = '';
				this.passwordVerifyCode = '';
			},
			closePasswordModal(preserveCountdown = true) {
				this.clearModalLoading('changePasswordModal');
				this.showPasswordModal = false;
				this.resetPasswordModalState(preserveCountdown);
			},
			resetBindModalState(preserveCountdown = false) {
				if (!preserveCountdown) {
					this.clearCountdown('bindCodeSent', 'bindCountdown');
				}
				this.bindPhone = '';
				this.bindVerifyCode = '';
			},
			closeBindModal(preserveCountdown = true) {
				this.clearModalLoading('bindPhoneModal');
				this.showBindModal = false;
				this.resetBindModalState(preserveCountdown);
			},
			cancelAlbumPasswordEdit() {
				this.clearModalLoading('albumPasswordModal');
				this.showPasswordEditModal = false;
				this.albumPassword = '******';
			},
			async refreshCurrentUserInfo() {
				try {
					const response = await this.$get('/user/profile', {}, { showLoading: false });
					const profile = response && response.data ? response.data : null;
					if (!profile) return;

					const storageUserInfo = uni.getStorageSync('userInfo') || {};
					const mergedUserInfo = {
						...storageUserInfo,
						...profile
					};
					this.currentUserInfo = mergedUserInfo;
					this.phoneNumber = this.formatPhoneNumber(mergedUserInfo.phone);
					this.loginAccount = mergedUserInfo.username || '';
					uni.setStorageSync('userInfo', mergedUserInfo);
				} catch (error) {
					console.error('刷新当前用户信息失败:', error);
				}
			},

			// 更新本地存储的用户信息
			updateLocalUserInfo(updateData) {

				try {
					// 获取现有的用户信息
					const userInfo = uni.getStorageSync('userInfo') || {};

					// 更新指定的字段
					const updatedUserInfo = {
						...userInfo,
						...updateData
					};

					this.currentUserInfo = updatedUserInfo;
					this.phoneNumber = this.formatPhoneNumber(updatedUserInfo.phone);
					this.loginAccount = updatedUserInfo.username || this.loginAccount;

					// 保存回本地存储
					uni.setStorageSync('userInfo', updatedUserInfo);

					// 立即验证是否保存成功
					const verifyStorage = uni.getStorageSync('userInfo');

					return updatedUserInfo;
				} catch (error) {
					console.error('更新本地用户信息失败:', error);
					return null;
				}
			},

			// 记录验证时间（10分钟免验证）
			markVerified() {
				this.lastVerifiedTime = Date.now();
				uni.setStorageSync('lastVerifiedTime', this.lastVerifiedTime);
			},

			// 检查是否绑定手机号（微信用户可能未绑定）
			checkPhoneBound(action) {
				if (!this.hasPhone) {
					uni.showModal({
						title: '提示',
						content: '请先绑定手机号，才能' + action,
						confirmText: '去绑定',
						cancelText: '取消',
						success: (res) => {
							if (res.confirm) {
								this.showBindPhoneModal();
							}
						}
					});
					return false;
				}
				return true;
			},

			// 加载设置
			// 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
			async refreshData() {
				return this.loadSettings();
			},
			async loadSettings() {
				this.loadInventoryDisplaySetting();
				try {
					this.productDetailStyle = readProductDetailStyle();
					// 获取服务端最新状态，覆盖本地缓存（参考 user.vue categorySheetExpanded）
					this.loadProductDetailStyleFromServer();
					const aiSettings = uni.getStorageSync('ai_settings') || this.aiSettings;
					const productSettings = uni.getStorageSync('product_settings') || this.productSettings;

					this.aiSettings = {
						...this.aiSettings,
						...aiSettings
					};
					this.productSettings = {
						...this.productSettings,
						...productSettings
					};
				} catch (error) {
					console.error('加载设置失败:', error);
				}
			},
			async loadInventoryDisplaySetting() {
				this.inventoryDisplayLoaded = false;
				this.inventoryDisplayError = '';
				try {
					const config = await loadInventoryDisplayConfig(getCurrentUserId(), { force: true });
					this.inventoryDisplayMode = config.mode;
					this.inventoryDisplayLoaded = true;
				} catch (error) {
					this.inventoryDisplayError = error.message || '库存展示配置读取失败';
					console.error('读取库存展示设置失败', error);
				}
			},
			async setInventoryDisplayMode(mode) {
				if (!this.inventoryDisplayLoaded || this.inventoryDisplaySaving) return;
				if (!this.inventoryDisplayOptions.some(option => option.value === mode) || mode === this.inventoryDisplayMode) return;
				const previous = this.inventoryDisplayMode;
				this.inventoryDisplayMode = mode;
				this.inventoryDisplaySaving = true;
				try {
					const config = await saveInventoryDisplayConfig(getCurrentUserId(), { mode });
					this.inventoryDisplayMode = config.mode;
					uni.showToast({ title: '设置已保存', icon: 'none' });
				} catch (error) {
					this.inventoryDisplayMode = previous;
					uni.showToast({ title: error.message || '库存展示设置保存失败', icon: 'none' });
				} finally {
					this.inventoryDisplaySaving = false;
				}
			},
			onInventoryDisplayPickerChange(event) {
				const option = this.inventoryDisplayOptions[Number(event.detail.value)];
				if (option) this.setInventoryDisplayMode(option.value);
			},
			setProductDetailStyle(style) {
				if (style === this.productDetailStyle) return;
				this.productDetailStyle = saveProductDetailStyle(style);
				// 同步到服务端，保证其他设备/App重启后仍能获取最新状态
				this.saveProductDetailStyleToServer(style);
				this.$u.toast(this.productDetailStyle === 'style2' ? '已切换为动态风格' : '已切换为经典风格');
			},
			// 获取服务端最新状态（App启动、进入设置页时调用）
			async loadProductDetailStyleFromServer() {
				const requestVersion = ++this.productDetailStyleRequestVersion;
				try {
					const res = await this.$get('/user/good-detail-style', {}, { showLoading: false });
					if (requestVersion !== this.productDetailStyleRequestVersion) return;
					if (!res || res.success === false || res.code >= 400) {
						throw new Error((res && res.message) || '获取商品详情风格失败');
					}
					const style = normalizeProductDetailStyle(res.data);
					if (requestVersion === this.productDetailStyleRequestVersion) {
						this.productDetailStyle = saveProductDetailStyle(style);
					}
				} catch (error) {
					// 网络异常时保留本地缓存，下次进入仍会重试
					if (requestVersion === this.productDetailStyleRequestVersion) {
						console.warn('获取商品详情风格失败，使用本地缓存:', error);
					}
				}
			},
			// 切换风格时同步到服务端
			async saveProductDetailStyleToServer(style) {
				++this.productDetailStyleRequestVersion;
				try {
					const res = await this.$post('/user/good-detail-style', {
						style: normalizeProductDetailStyle(style)
					});
					if (!res || res.success === false || res.code >= 400) {
						throw new Error((res && res.message) || '保存商品详情风格失败');
					}
				} catch (error) {
					console.warn('保存商品详情风格失败:', error);
					this.$u.toast('风格已切换，云端保存失败');
				}
			},
			async loadAlbumSettings() {
				try {
					const userId = getCurrentUserId();
					const response = await this.$get('/user/album/settings', { userId: userId }, { showLoading: false });
					if (response && response.data) {

						// 0: 所有人可见, 1: 密码访问albumVisibility
						const visibility = response.data.albumVisibility;

						if (visibility === 0) {
							this.albumVisibility = '所有人可见';
							this.visibilityIndex = 0;
						} else if (visibility === 1) {
							this.albumVisibility = '密码访问';
							this.visibilityIndex = 1;
							this.albumPassword = '******'
						}

						// 如果需要，可以保存其他相册设置
					}
				} catch (error) {
					console.error('加载相册设置失败:', error);
					// 加载失败时使用默认值
					this.albumVisibility = '所有人可见';
					this.visibilityIndex = 0;
				}
			},
			async loadbarcodeAI() {
				try {
					const response = await this.$get('/user/settings/ai', {}, { showLoading: false });
					if (response && response.data) {
						this.aiSettings.barcodeEnabled = response.data.barcodeEnabled
						this.aiSettings.productCodeEnabled = response.data.productCodeEnabled
					}
				} catch (error) {
					console.error('加载设置失败:', error);
				}
			},
			// 获取商品设置
			async loadCommodity() {
				for (const [path, fields] of [
					['/user/settings/transfer', ['hideDescPrice', 'autoFillPrice', 'hideContact', 'hideContactImage']],
					['/user/settings/product', ['hideContactWay']]
				]) {
					try {
						const response = await this.$get(path, {}, { showLoading: false });
						if (response && response.data) fields.forEach(field => {
							if (typeof response.data[field] === 'boolean') this.productSettings[field] = response.data[field];
						});
					} catch (error) {
						console.error('加载设置失败:', path, error);
						this.$u.toast('设置加载失败，请重试');
					}
				}
			},

			// 获取聊天设置
			applyNotifyPayload(data) {
				if (!data) return;
				['shipping', 'orderPaid', 'orderTrade', 'logistics', 'withdraw', 'appTrade'].forEach((key) => {
					if (typeof data[key] === 'boolean') this.notifySettings[key] = data[key];
				});
				if (data.platform) {
					['shipping', 'orderPaid', 'orderTrade', 'logistics', 'withdraw', 'appTrade'].forEach((key) => {
						if (typeof data.platform[key] === 'boolean') this.notifyPlatform[key] = data.platform[key];
					});
				}
				uni.setStorageSync('notify_switches', this.notifySettings);
			},
			async loadNotifySwitches() {
				try {
					const res = await this.$get('/user/settings/notify-switches', {}, { showLoading: false });
					if (res && res.code === 200 && res.data) this.applyNotifyPayload(res.data);
				} catch (e) {
					console.warn('加载消息通知开关失败', e);
				}
			},
			async loadChatPushSetting() {
				try {
					const saved = uni.getStorageSync('chat_realtime_push_enabled');
					if (saved === false || saved === true) {
						this.chatPushEnabled = saved;
					}
					const res = await this.$get('/user/settings/chat-push', {}, { showLoading: false });
					const enabled = res && res.data && res.data.enabled;
					if (enabled === false || enabled === true) {
						this.chatPushEnabled = enabled;
						uni.setStorageSync('chat_realtime_push_enabled', enabled);
					}
				} catch (e) {
					console.warn('加载聊天推送开关失败', e);
				}
			},
			async onChatPushChange(e) {
				const oldValue = this.chatPushEnabled;
				const newValue = !!(e && e.detail && e.detail.value);
				this.chatPushEnabled = newValue;
				uni.setStorageSync('chat_realtime_push_enabled', newValue);
				try {
					const res = await this.$post('/user/settings/chat-push', { enabled: newValue }, { showLoading: false });
					if (res && res.code === 200) {
						this.$u.toast(newValue ? '已开启' : '已关闭');
					} else {
						this.chatPushEnabled = oldValue;
						uni.setStorageSync('chat_realtime_push_enabled', oldValue);
						this.$u.toast((res && res.message) || '设置失败');
					}
				} catch (err) {
					this.chatPushEnabled = oldValue;
					uni.setStorageSync('chat_realtime_push_enabled', oldValue);
					this.$u.toast('网络错误，请重试');
				}
			},
			async onNotifyChange(field, e) {
				const oldValue = this.notifySettings[field];
				const newValue = e.detail.value;
				this.notifySettings[field] = newValue;
				try {
					const res = await this.$post('/user/settings/notify-switches', { [field]: newValue });
					if (res && res.code === 200 && res.data) {
						this.applyNotifyPayload(res.data);
						this.$u.toast(newValue ? '已开启' : '已关闭');
					} else {
						this.notifySettings[field] = oldValue;
						this.$u.toast((res && res.message) || '设置失败');
					}
				} catch (err) {
					this.notifySettings[field] = oldValue;
					this.$u.toast('网络错误，请重试');
				}
			},
			async loadChatSettings() {
				try {
					// 从后端获取聊天设置
					const res = await this.$get('/user/settings/chat', {}, { showLoading: false });
					if (res && res.code === 200 && res.data != null) {
						this.chatSettings.enabled = !!res.data.enabled;
					} else {
						// 兜底：从本地存储加载
						this.chatSettings.enabled = uni.getStorageSync('chat_enabled') === true;
					}
					// 同步到本地和全局
					uni.setStorageSync('chat_enabled', this.chatSettings.enabled);
					this.$store && this.$store.commit('setChatEnabled', this.chatSettings.enabled);
					// 同步VIP状态（VIP过期时自动关闭聊天）
					this.$store && this.$store.dispatch('syncChatWithVip').then(() => {
						this.chatSettings.enabled = this.$store.state.chatEnabled;
					});
				} catch (error) {
					console.error('加载聊天设置失败:', error);
					// 降级使用本地存储
					this.chatSettings.enabled = uni.getStorageSync('chat_enabled') === true;
					this.$store && this.$store.commit('setChatEnabled', this.chatSettings.enabled);
				}
			},

			// 在线聊天开关点击
			async onChatSwitchClick() {
				const newValue = !this.chatSettings.enabled;

				// 如果要打开，先检查VIP
				if (newValue) {
					const res = await this.$get('/membership/status', {}, { showLoading: false });
					const isVip = !!(res && res.code === 200 && res.data && res.data.isVip);
					// 同步VIP状态到store
					this.$store && this.$store.commit('setIsVip', isVip);
					if (!isVip) {
						// 不是VIP，显示VIP弹窗（使用聊天功能专用配置）
						this.$refs.vip_release.showForBenefit('聊天功能');
						return;
					}
				}

				// 更新状态
				this.chatSettings.enabled = newValue;

				// 保存到本地存储
				uni.setStorageSync('chat_enabled', newValue);

				// 同步到全局状态
				this.$store && this.$store.commit('setChatEnabled', newValue);

				// 同步到后端
				try {
					await this.$post('/user/settings/chat', { enabled: newValue });
				} catch (e) {
					console.warn('同步聊天设置到后端失败:', e);
				}

				this.$u.toast(newValue ? '在线聊天已开启' : '在线聊天已关闭');
			},

			// 保存AI设置
			saveAiSettings() {
				uni.setStorageSync('ai_settings', this.aiSettings);
			},

			// 保存商品设置
			saveProductSettings() {
				uni.setStorageSync('product_settings', this.productSettings);
			},

			// AI识别开关变化
			async onBarcodeAiChange(e) {
				const newValue = e.detail.value;
				const oldValue = this.aiSettings.barcodeEnabled;

				this.aiSettings.barcodeEnabled = newValue;

				try {
					// 调用接口保存AI设置
					const response = await this.$post('/user/settings/ai', {
						barcodeEnabled: newValue,
						productCodeEnabled: this.aiSettings.productCodeEnabled
					});

					if (response && response.code === 200) {
						this.saveAiSettings();
						this.$u.toast(newValue ? '条形码AI识别已开启' : '条形码AI识别已关闭');
					} else {
						// 接口调用失败，恢复原状态
						this.aiSettings.barcodeEnabled = oldValue;
						this.$u.toast(response.message || '设置失败，请重试');
					}
				} catch (error) {
					// 网络错误，恢复原状态
					this.aiSettings.barcodeEnabled = oldValue;
					this.$u.toast('网络错误，请重试');
				}
			},

			async onProductCodeAiChange(e) {
				const newValue = e.detail.value;
				const oldValue = this.aiSettings.productCodeEnabled;

				this.aiSettings.productCodeEnabled = newValue;

				try {
					// 调用接口保存AI设置
					const response = await this.$post('/user/settings/ai', {
						barcodeEnabled: this.aiSettings.barcodeEnabled,
						productCodeEnabled: newValue
					});

					if (response && response.code === 200) {
						this.saveAiSettings();
						this.$u.toast(newValue ? '货号AI识别已开启' : '货号AI识别已关闭');
					} else {
						// 接口调用失败，恢复原状态
						this.aiSettings.productCodeEnabled = oldValue;
						this.$u.toast(response.message || '设置失败，请重试');
					}
				} catch (error) {
					// 网络错误，恢复原状态
					this.aiSettings.productCodeEnabled = oldValue;
					this.$u.toast('网络错误，请重试');
				}
			},

			async saveTransferSwitch(field, e, enabledText, disabledText) {
				const oldValue = this.productSettings[field];
				const newValue = e.detail.value;
				this.productSettings[field] = newValue;
				try {
					const response = await this.$post('/user/settings/transfer', { [field]: newValue });
					if (!response || response.code !== 200) {
						this.productSettings[field] = oldValue;
						this.$u.toast((response && response.message) || '设置失败，请重试');
						return;
					}
					this.saveProductSettings();
					this.$u.toast(newValue ? enabledText : disabledText);
				} catch (error) {
					this.productSettings[field] = oldValue;
					this.$u.toast('网络错误，请重试');
				}
			},
			async onHideDescPriceChange(e) {
				return this.saveTransferSwitch('hideDescPrice', e, '已屏蔽商品描述价格', '已取消屏蔽商品描述价格');
			},
			async onAutoFillPriceChange(e) {
				return this.saveTransferSwitch('autoFillPrice', e, '已开启自动提取价格', '已关闭自动提取价格');
			},
			async onHideContactChange(e) {
				return this.saveTransferSwitch('hideContact', e, '已屏蔽联系方式', '已取消屏蔽联系方式');
			},
			async onHideContactImageChange(e) {
				return this.saveTransferSwitch('hideContactImage', e, '已屏蔽图片联系方式', '已取消屏蔽图片联系方式');
			},

			async onHideContactWayChange(e) {
				const newValue = e.detail.value;
				const oldValue = this.productSettings.hideContactWay;
			
				this.productSettings.hideContactWay = newValue;
			
				try {
					// 调用接口保存商品发布设置
					const response = await this.$post('/user/settings/product', {
						hideContactWay: newValue
					});
			
					if (response && response.code === 200) {
						this.saveProductSettings();
						this.$u.toast(newValue ? '已屏蔽联系方式' : '已取消屏蔽联系方式');
					} else {
						// 接口调用失败，恢复原状态
						this.productSettings.hideContactWay = oldValue;
						this.$u.toast(response.message || '设置失败，请重试');
					}
				} catch (error) {
					// 网络错误，恢复原状态
					this.productSettings.hideContactWay = oldValue;
					this.$u.toast('网络错误，请重试');
				}
			},
			// 跳转到发货设置
			navigateToShippingSettings() {
				uni.navigateTo({
					url: '/subpages/mine/settings/shippingSettings'
				});
			},
			// 兼容旧入口：发货模板管理
			navigateToDeliveryTemplates() {
				uni.navigateTo({
					url: '/subpages/mine/settings/deliveryTemplates'
				});
			},

			navigateToStorageCleanup() {
				uni.navigateTo({
					url: '/subpages/storage/home'
				});
			},
			// 跳转到用户服务协议
			navigateToUserAgreement() {
				uni.navigateTo({
					url: '/subpages/agreement/user-agreement'
				});
			},

			// 跳转到用户隐私协议
			navigateToPrivacyPolicy() {
				uni.navigateTo({
					url: '/subpages/agreement/privacy-policy'
				});
			},

			// 相册可见性更改
			async changeAlbumVisibility(e) {
				const index = e.detail.value;
				const newVisibility = this.visibilityOptions[index];

				// 如果新值和当前值相同，不做处理
				if (newVisibility === this.albumVisibility) {
					return;
				}

				// 根据选择转换为对应的数字
				let visibilityValue;
				if (newVisibility === '所有人可见') {
					visibilityValue = 0;
				} else if (newVisibility === '密码访问') {
					visibilityValue = 1;
				}

				try {
					// 调用接口保存可见性设置
					const response = await this.$post(`/user/album/visibility/${visibilityValue}`, {
						// visibility: visibilityValue
					});

					if (response && response.code === 200) {
						// 保存成功，更新UI
						this.albumVisibility = newVisibility;
						this.visibilityIndex = index;

						// 如果是切换到密码访问，弹出设置密码弹窗
						if (newVisibility === '密码访问') {
							this.showPasswordEditModal = true;
						}

						this.$u.toast('设置成功');
					} else {
						this.$u.toast(response.message || '设置失败');
					}
				} catch (error) {
					this.$u.toast('设置失败，请重试');
				}
			},


			// 验证密码格式
			validatePassword() {
				if (!this.albumPassword) {
					this.$u.toast('请输入密码');
					return false;
				}

				if (!/^\d{4,6}$/.test(this.albumPassword)) {
					this.$u.toast('密码需为4-6位数字');
					return false;
				}

				return true;
			},

			async confirmPasswordChange() {
				// 验证密码格式
				if (!this.validatePassword()) {
					this.clearModalLoading('albumPasswordModal');
					return; // 验证失败直接返回
				}

				try {
					const response = await this.$post(`/user/album/setPassword`, {
						albumPassword: this.albumPassword,
						albumVisibility: 1
					});

					if (response && response.code === 200) {
						this.$u.toast('密码设置成功');
						this.showPasswordEditModal = false; // 只有在成功时才关闭弹窗
					} else {
						this.clearModalLoading('albumPasswordModal');
						this.$u.toast(response.message || '设置失败');
						// 失败时保持弹窗打开，不清空密码
						return;
					}
				} catch (error) {
					this.clearModalLoading('albumPasswordModal');
					this.$u.toast('设置失败，请重试');
					// 失败时保持弹窗打开，不清空密码
					return;
				}

				// 只有成功时才将密码显示为******
				this.albumPassword = '******';
			},

			// 其他原有方法保持不变...
			// 修改手机号（两步流程）
			showChangePhoneModal() {
				this.resetPhoneModalState(true);
				const userInfo = this.currentUserInfo || uni.getStorageSync('userInfo') || {};
				this.oldPhone = userInfo.phone || '';
				this.showPhoneModal = true;
			},

			// 发送验证码到老手机号（第一步）
			async sendOldPhoneVerifyCode() {
				// 防重入：倒计时中或上一次请求在途时禁止重复发送，避免重复扣发短信
				if (this.codeSent || this.phoneSending) return;
				this.phoneSending = true;
				try {
					const response = await this.$post('/user/settings/phone/code', {}, {
						showLoading: false,
						showError: false
					});
					if (response && response.code === 200) {
						this.codeSent = true;
						this.startCountdown('countdown', 'codeSent');
						this.$u.toast('验证码已发送到原手机号');
					} else {
						this.$u.toast((response && (response.msg || response.message)) || '发送验证码失败');
					}
				} catch (error) {
					this.$u.toast(this.getRequestErrorMessage(error, '发送验证码失败，请重试'));
				} finally {
					this.phoneSending = false;
				}
			},

			// 验证手机号验证码（第一步）
			async verifyPhoneCode() {
				// 防重入：上一次验证请求在途时禁止重复提交
				if (this.verifying) return;
				// 验证验证码格式
				if (!this.verifyCode || this.verifyCode.length !== 6) {
					this.$u.toast('请输入 6 位验证码');
					return;
				}

				this.verifying = true;
				try {
					// 调用验证接口
					const response = await this.$post('/user/settings/phone/verify', {
						code: this.verifyCode
					});
					console.log('[验证手机号验证码] 响应:', response);
					if (response && response.code === 200) {
						// 验证成功，进入第二步
						this.phoneStep = 2;
						// 不清空 verifyCode，第二步还需要用它传递给后端验证
						this.clearCountdown('codeSent', 'countdown');
						console.log('[验证手机号验证码] 验证成功，phoneStep:', this.phoneStep, 'verifyCode:', this.verifyCode);
						this.$u.toast('验证成功，请输入新手机号');
					} else {
						console.log('[验证手机号验证码] 验证失败:', response);
						this.$u.toast(response.message || '验证码错误');
					}
				} catch (error) {
					console.error('[验证手机号验证码] 异常:', error);
					this.$u.toast(this.getRequestErrorMessage(error, '验证码错误，请重试'));
				} finally {
					this.verifying = false;
				}
			},

			// 确认修改手机号（第二步：提交新手机号）
			async confirmChangePhone() {
				// 只有在第二步才处理
				if (this.phoneStep !== 2) {
					this.clearModalLoading('changePhoneModal');
					return;
				}

				// 验证手机号格式
				if (!this.validatePhone(this.newPhone)) {
					this.clearModalLoading('changePhoneModal');
					this.$u.toast('请输入正确的手机号');
					return;
				}
				if (this.newPhone === this.oldPhone) {
					this.clearModalLoading('changePhoneModal');
					this.$u.toast('新手机号不能与当前手机号相同');
					return;
				}
				try {
					// 调用修改手机号接口，传递第一步验证时的验证码
					const response = await this.$post('/user/settings/phone', {
						phone: this.newPhone,
						code: this.verifyCode  // 传递第一步输入的验证码
					}, {
						showError: false
					});
					if (response && response.code === 200) {
						this.$u.toast('手机号修改成功');
						this.markVerified();
						this.updateLocalUserInfo({
							phone: this.newPhone
						});
						this.phoneNumber = this.formatPhoneNumber(this.newPhone);
						this.closePhoneModal(false);
					} else {
						this.clearModalLoading('changePhoneModal');
						this.$u.toast(response.message || '修改手机号失败');
					}
				} catch (error) {
					this.clearModalLoading('changePhoneModal');
					this.$u.toast(this.getRequestErrorMessage(error, '修改手机号失败，请重试'));
				}
			},

			// 首次绑定手机号
			showBindPhoneModal() {
				this.resetBindModalState(true);
				this.showBindModal = true;
			},

			async sendBindVerifyCode() {
				// 防重入：倒计时中或上一次请求在途时禁止重复发送
				if (this.bindCodeSent || this.bindSending) return;
				if (!this.validatePhone(this.bindPhone)) {
					this.$u.toast('请输入正确的手机号');
					return;
				}
				this.bindSending = true;
				try {
					const response = await this.$post('/user/settings/phone/bind/code', {
						phone: this.bindPhone
					}, {
						showLoading: false,
						showError: false
					});
					if (response && response.code === 200) {
						this.bindCodeSent = true;
						this.startCountdown('bindCountdown', 'bindCodeSent');
						this.$u.toast('验证码已发送');
					} else {
						this.$u.toast((response && (response.msg || response.message)) || '发送验证码失败');
					}
				} catch (error) {
					this.$u.toast(this.getRequestErrorMessage(error, '发送验证码失败，请重试'));
				} finally {
					this.bindSending = false;
				}
			},

			async confirmBindPhone() {
				if (!this.validatePhone(this.bindPhone)) {
					this.clearModalLoading('bindPhoneModal');
					this.$u.toast('请输入正确的手机号');
					return;
				}
				if (!this.bindVerifyCode || this.bindVerifyCode.length !== 6) {
					this.clearModalLoading('bindPhoneModal');
					this.$u.toast('请输入6位验证码');
					return;
				}
				try {
					const response = await this.$post('/user/settings/phone/bind', {
						phone: this.bindPhone,
						code: this.bindVerifyCode
					}, {
						showError: false
					});
					if (response && response.code === 200) {
						this.$u.toast('手机号绑定成功');
						this.markVerified();
						this.updateLocalUserInfo({ phone: this.bindPhone });
						this.phoneNumber = this.formatPhoneNumber(this.bindPhone);
						this.closeBindModal(false);
					} else {
						this.clearModalLoading('bindPhoneModal');
						this.$u.toast(response.message || '绑定手机号失败');
					}
				} catch (error) {
					this.clearModalLoading('bindPhoneModal');
					this.$u.toast(this.getRequestErrorMessage(error, '绑定手机号失败，请重试'));
				}
			},

			// 验证手机号格式
			validatePhone(phone) {
				const reg = /^1[3-9]\d{9}$/;
				return reg.test(phone);
			},

			// 格式化手机号显示（中间用*号隐藏）
			formatPhoneNumber(phone) {
				if (phone && phone.length === 11) {
					return phone.substring(0, 3) + '****' + phone.substring(7);
				}
				return phone;
			},

			// showChangeAccountModal() {
			// 	this.showAccountModal = true;
			// },
			showChangeAccountModal() {
				if (!this.checkPhoneBound('修改登录账号')) return;
				this.resetAccountModalState(true);
				this.showAccountModal = true;
			},


			async confirmChangeAccount() {
				const newAccount = (this.newAccount || '').trim();

				// 验证验证码格式
				if (!this.isWithinGracePeriod && (!this.accountVerifyCode || this.accountVerifyCode.length !== 6)) {
					this.clearModalLoading('changeAccountModal');
					this.$u.toast('请输入 6 位验证码');
					return;
				}
				if (!/^[a-zA-Z0-9_]{4,20}$/.test(newAccount)) {
					this.clearModalLoading('changeAccountModal');
					this.$u.toast('账号必须为4-20位的字母、数字或下划线');
					return;
				}
				if (newAccount === this.loginAccount) {
					this.clearModalLoading('changeAccountModal');
					this.$u.toast('新账号不能与当前账号相同');
					return;
				}

				try {
					// 调用修改账号接口
					const requestData = {
						newUsername: newAccount,
						code: this.isWithinGracePeriod ? 'GRACE' : this.accountVerifyCode
					};
					const response = await this.$post('/user/settings/username', requestData);

					if (response && response.code === 200) {
						// 修改成功
						this.$u.toast('账号修改成功');
						this.markVerified();
						this.updateLocalUserInfo({
							username: newAccount
						});
						this.loginAccount = newAccount;
						this.closeAccountModal(false);
						this.showReloginTip('登录账号已修改成功');
					} else {
						this.clearModalLoading('changeAccountModal');
						this.$u.toast(this.getChangeAccountErrorMessage(response && response.message));
					}
				} catch (error) {
					console.error('[修改账号] 异常:', error);
					this.clearModalLoading('changeAccountModal');
					this.$u.toast(this.getChangeAccountErrorMessage(error));
				}
			},

			showChangePasswordModal() {
				if (!this.checkPhoneBound('修改登录密码')) return;
				this.resetPasswordModalState(true);
				this.showPasswordModal = true;
			},

			// sendPasswordVerifyCode() {
			// 	this.passwordCodeSent = true;
			// 	this.startCountdown('passwordCountdown', 'passwordCodeSent');
			// },
			async sendPasswordVerifyCode() {
				// 防重入：倒计时中或上一次请求在途时禁止重复发送
				if (this.passwordCodeSent || this.passwordSending) return;
				this.passwordSending = true;
				try {
					const response = await this.$post('/user/settings/password/code', {}, {
						showLoading: false,
						showError: false
					});

					if (response && response.code === 200) {
						this.passwordCodeSent = true;
						this.startCountdown('passwordCountdown', 'passwordCodeSent');
						this.$u.toast('验证码已发送');
					} else {
						this.$u.toast((response && (response.msg || response.message)) || '发送验证码失败');
					}
				} catch (error) {
					this.$u.toast(this.getRequestErrorMessage(error, '发送验证码失败，请重试'));
				} finally {
					this.passwordSending = false;
				}
			},

			// 发送修改账号验证码
			async sendAccountVerifyCode() {
				// 防重入：倒计时中或上一次请求在途时禁止重复发送
				if (this.accountCodeSent || this.accountSending) return;
				this.accountSending = true;
				try {
					const response = await this.$post('/user/settings/username/code', {}, {
						showLoading: false,
						showError: false
					});

					if (response && response.code === 200) {
						this.accountCodeSent = true;
						this.startCountdown('accountCountdown', 'accountCodeSent');
						this.$u.toast('验证码已发送');
					} else {
						this.$u.toast((response && (response.msg || response.message)) || '发送验证码失败');
					}
				} catch (error) {
					this.$u.toast(this.getRequestErrorMessage(error, '发送验证码失败，请重试'));
				} finally {
					this.accountSending = false;
				}
			},

			// 确认修改密码
			async confirmChangePassword() {
				if (!this.newPassword) {
					this.clearModalLoading('changePasswordModal');
					this.$u.toast('请输入新密码');
					return;
				}
				if (this.newPassword.length < 6 || this.newPassword.length > 20) {
					this.clearModalLoading('changePasswordModal');
					this.$u.toast('密码长度必须在6-20位之间');
					return;
				}
				if (this.newPassword !== this.confirmPassword) {
					this.clearModalLoading('changePasswordModal');
					this.$u.toast('两次输入的密码不一致');
					return;
				}
				if (!this.isWithinGracePeriod && (!this.passwordVerifyCode || this.passwordVerifyCode.length !== 6)) {
					this.clearModalLoading('changePasswordModal');
					this.$u.toast('请输入6位验证码');
					return;
				}
				try {
					// 调用修改密码接口
					const response = await this.$post('/user/settings/password', {
						newPassword: this.newPassword,
						confirmPassword: this.confirmPassword,
						code: this.isWithinGracePeriod ? 'GRACE' : this.passwordVerifyCode
					});

					if (response && response.code === 200) {
						// 修改成功
						this.$u.toast('密码修改成功');
						this.markVerified();
						this.closePasswordModal(false);
						this.showReloginTip('登录密码已修改成功');
					} else {
						this.clearModalLoading('changePasswordModal');
						this.$u.toast(response.message || '修改密码失败');
					}
				} catch (error) {
					this.clearModalLoading('changePasswordModal');
					this.$u.toast(this.getRequestErrorMessage(error, '修改密码失败，请重试'));
				}
			},
			// 重新登录提示
			showReloginTip(message = '登录信息已修改成功') {
				uni.showModal({
					title: '提示',
					content: `${message}，建议重新登录以确保安全。是否立即重新登录？`,
					confirmText: '重新登录',
					cancelText: '稍后',
					success: (res) => {
						if (res.confirm) {
							this.finishLogout('退出成功');
						}
					}
				});
			},

			notifyServerLogout(token) {
				if (!token) {
					return;
				}

				uni.request({
					url: `${baseURL}/user/auth/logout`,
					method: 'POST',
					header: {
						Authorization: token,
						'Content-Type': 'application/json'
					},
					data: {},
					timeout: 2500,
					success: () => {},
					fail: (err) => {
						console.warn('[logout] 后端注销请求失败，已执行本地退出:', err);
					}
				});
			},

			finishLogout(toastTitle = '已退出登录') {
				const token = uni.getStorageSync('token');
				const appLoginAgreementChecked = uni.getStorageSync('app_login_agreement_checked');

				// 先异步通知后端，再立即清本地并跳转，避免退出体验被网络阻塞。
				this.notifyServerLogout(token);

				// #ifdef H5
				import('../../../utils/wechat-h5.js').then(({ cleanOAuthParams }) => {
					cleanOAuthParams();
				}).catch(() => {});
				// #endif

				this.logoutSubmitting = false;
				uni.clearStorageSync();
				if (appLoginAgreementChecked === true) {
					uni.setStorageSync('app_login_agreement_checked', true);
				}
				// 退出登录后必须清掉信箱 Tab 角标，否则旧账号的未读数会一直挂在底部
				// （tabBar 角标是原生 UI，不随 uni.clearStorageSync 重置）
				clearMailboxUnreadBadge();
				uni.showToast({
					title: toastTitle,
					icon: 'success'
				});
				setTimeout(() => {
					uni.reLaunch({
						url: '/subpages/login/login'
					});
				}, 150);
			},

			startCountdown(countdownKey, sentKey) {
				if (this.timers[sentKey]) {
					clearInterval(this.timers[sentKey]);
				}

				let countdown = 60;
				this.timers[sentKey] = setInterval(() => {
					countdown--;
					this[countdownKey] = countdown;
					if (countdown <= 0) {
						clearInterval(this.timers[sentKey]);
						delete this.timers[sentKey];
						this[sentKey] = false;
						this[countdownKey] = 60;
					}
				}, 1000);
			},

			// logout() {
			// 	uni.showModal({
			// 		title: '提示',
			// 		content: '确定要退出登录吗？',
			// 		success: (res) => {
			// 			if (res.confirm) {
			// 				uni.clearStorageSync();
							

							
			// 				this.$post('/user/auth/logout', {}, {
			// 					showLoading: false,
			// 					showError: false,
			// 				}).catch(() => {}).finally(() => {
			// 					uni.showToast({ title: '已退出登录', icon: 'success' });
			// 					setTimeout(() => {
			// 						uni.reLaunch({ url: '/subpages/login/login' });
			// 					}, 500);
			// 				});
			// 			}
			// 		}
			// 	});
			// }
			
			logout() {
				if (this.logoutSubmitting) {
					return;
				}
			    uni.showModal({
			        title: '提示',
			        content: '确定要退出登录吗？',
			        success: (res) => {
			            if (res.confirm) {
							this.logoutSubmitting = true;
							this.finishLogout('已退出登录');
			            } else {
							this.logoutSubmitting = false;
			            }
			        }
			    });
			}
			
		},

		beforeDestroy() {
			this._phoneSearchPrivacyDisposed = true;
			this.phoneSearchPrivacyVersion++;
			Object.values(this.timers).forEach(timer => {
				if (timer) clearInterval(timer);
			});
			this.timers = {};
		}
	}
</script>

<style>
	.settings-item--phone-privacy { gap:20rpx; }
	.settings-item--phone-privacy text { flex:1; min-width:0; }
	.settings-item--phone-privacy switch { flex-shrink:0; }
	.settings-page {
		--settings-primary: var(--app-accent, #3576f5);
		--settings-primary-light: rgba(53, 118, 245, 0.09);
		height: 100vh;
		background: #f5f6f8;
	}

	.settings-container {
		padding: 24rpx 24rpx 10rpx;
		box-sizing: border-box;
	}

	.settings-section {
		margin-bottom: 24rpx;
		background: #fff;
		border: 1rpx solid rgba(32, 36, 43, 0.05);
		border-radius: 20rpx;
		overflow: hidden;
	}

	.section-header {
		padding: 26rpx 28rpx 12rpx;
		font-size: 24rpx;
		font-weight: 500;
		line-height: 1.4;
		color: #8b919a;
	}

	.subsection-header {
		padding: 18rpx 28rpx 8rpx;
		font-size: 22rpx;
		font-weight: 500;
		line-height: 1.4;
		color: #a0a6b0;
		background: #fafbfc;
	}

	.settings-item {
		position: relative;
		display: flex;
		align-items: center;
		min-height: 104rpx;
		padding: 22rpx 28rpx;
		justify-content: space-between;
		box-sizing: border-box;
		font-size: 29rpx;
		line-height: 1.4;
		color: #20242b;
	}

	.inventory-maximum-input {
		width: 190rpx;
		flex-shrink: 0;
		text-align: right;
		font-size: 28rpx;
	}

	.settings-item::after {
		position: absolute;
		right: 28rpx;
		bottom: 0;
		left: 28rpx;
		height: 1rpx;
		background: #f0f1f3;
		content: '';
		transform: scaleY(0.5);
	}

	.settings-item:last-child::after {
		display: none;
	}

	.settings-item--pressed {
		background: #f7f8fa;
	}

	.setting-label {
		flex: 1;
		min-width: 0;
		display: flex;
		flex-direction: column;
		padding-right: 24rpx;
	}

	.setting-label > text:first-child,
	.label-row > text:first-child {
		font-size: 29rpx;
		font-weight: 500;
		color: #20242b;
	}

	.setting-desc {
		margin-top: 8rpx;
		font-size: 23rpx;
		font-weight: 400;
		line-height: 1.45;
		color: #9ba1aa;
	}

	.settings-item--layout {
		align-items: flex-start;
	}

	.detail-style-switch {
		flex-shrink: 0;
		display: flex;
		align-items: center;
		padding: 5rpx;
		border: 1rpx solid #e5e8ed;
		border-radius: 12rpx;
		background: #f4f6f8;
	}

	.detail-style-option {
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 6rpx;
		min-width: 92rpx;
		height: 54rpx;
		padding: 0 12rpx;
		box-sizing: border-box;
		border-radius: 8rpx;
		font-size: 23rpx;
		color: #8b919a;
	}

	.detail-style-option--active {
		background: #fff;
		box-shadow: 0 2rpx 8rpx rgba(31, 38, 49, 0.08);
		font-weight: 500;
		color: var(--settings-primary);
	}

	.detail-style-option--pressed {
		opacity: 0.72;
	}

	.switch-wrapper {
		flex-shrink: 0;
		padding: 8rpx 0 8rpx 16rpx;
	}

	.label-row {
		display: flex;
		align-items: center;
	}

	.vip-tag {
		width: 34rpx;
		height: 34rpx;
		margin-left: 8rpx;
	}

	.settings-item-control {
		display: flex;
		align-items: center;
		justify-content: flex-end;
		gap: 8rpx;
	}

	.picker {
		padding: 8rpx 14rpx;
		border-radius: 10rpx;
		background: var(--settings-primary-light);
		font-size: 25rpx;
		color: var(--settings-primary);
	}

	.item-value {
		margin: 0 16rpx;
		text-align: right;
		font-size: 26rpx;
		color: #8b919a;
	}

	.item-value--security-balance {
		flex: 1;
		margin: 0 24rpx;
		text-align: center;
	}

	.item-value--security-phone {
		margin-left: 0;
	}

	/* #ifndef MP-WEIXIN */
	.settings-item-security {
		justify-content: space-between;
		align-items: center;
	}

	.security-item-label {
		display: flex;
		align-items: center;
		flex-shrink: 0;
		height: 52rpx;
		font-size: 29rpx;
		color: #20242b;
	}

	.security-item-right {
		display: flex;
		align-items: center;
		justify-content: flex-end;
		width: 360rpx;
		min-width: 360rpx;
		margin-left: auto;
	}

	.security-item-right--balance {
		flex: 1;
		width: auto;
		min-width: 0;
		margin-left: 32rpx;
	}

	.security-item-right--phone {
		margin-left: 20rpx;
	}

	.security-item-value {
		flex: 0 0 240rpx;
		width: 240rpx;
		min-width: 240rpx;
		margin: 0 20rpx 0 0;
		display: flex;
		align-items: center;
		justify-content: center;
		text-align: center;
		font-size: 28rpx;
		color: #8b919a;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.security-item-value--balance {
		flex: 1;
		width: auto;
		min-width: 0;
		margin: 0 24rpx 0 0;
	}

	.security-item-value--phone {
		margin-right: 36rpx;
	}

	.security-action-btn {
		flex-shrink: 0;
		min-width: 96rpx;
		height: 52rpx;
		padding: 0 24rpx;
		border-radius: 12rpx;
		display: inline-flex;
		align-items: center;
		justify-content: center;
		font-size: 24rpx;
		line-height: 1;
		box-sizing: border-box;
	}

	.security-action-btn--plain {
		border: 1rpx solid rgba(53, 118, 245, 0.28);
		color: var(--settings-primary);
		background: var(--settings-primary-light);
	}

	.security-action-btn--primary {
		border: 1rpx solid var(--settings-primary);
		color: #fff;
		background: var(--settings-primary);
	}
	/* #endif */

	.verify-code {
		display: flex;
		margin-top: 20rpx;
		align-items: center;
		margin-bottom: 20rpx;
	}

	.verify-code .u-input {
		flex: 1;
		margin-right: 20rpx;
	}

	.verify-code .u-button {
		white-space: nowrap;
		flex-shrink: 0;
	}

	.modal-content {
		padding: 20rpx;
	}

	.modal-content .u-input {
		margin-bottom: 20rpx;
	}

	.logout-section-fixed {
		position: sticky;
		bottom: 0;
		z-index: 10;
		padding: 34rpx 0 calc(24rpx + env(safe-area-inset-bottom));
		background: linear-gradient(180deg, rgba(245, 246, 248, 0) 0%, #f5f6f8 28%, #f5f6f8 100%);
	}

	.logout-section {
		position: fixed;
		bottom: 0;
		left: 0;
		right: 0;
		padding: 30rpx 40rpx;
		background: white;
		border-top: 1rpx solid #f0f0f0;
		z-index: 100;
	}

	.logout-btn {
		width: 100%;
		height: 88rpx;
		line-height: 88rpx;
		border-radius: 18rpx;
		border: 1rpx solid rgba(227, 77, 89, 0.18);
		background: #fff;
		color: #e34d59;
		font-size: 29rpx;
		font-weight: 500;
	}

	.logout-btn::after {
		border: none;
	}

	.grace-tip {
		margin-top: 20rpx;
		padding: 16rpx 20rpx;
		background: #f0f9eb;
		border-radius: 8rpx;
		color: #67c23a;
		font-size: 26rpx;
		text-align: center;
	}

	.phone-tip {
		margin-bottom: 20rpx;
		padding: 16rpx 20rpx;
		background: #f5f5f5;
		border-radius: 8rpx;
		color: #666;
		font-size: 28rpx;
		text-align: center;
	}

</style>
