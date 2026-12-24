<template>
	<view class="mine-page app-shell app-shell--tab app-primary-page">
		<!-- 顶部自定义导航栏 - 已解决胶囊遮挡问题 -->
		<view class="custom-nav-bar app-topbar-surface" :style="{
			height: navBarHeight + 'px',
			'padding-top': statusBarHeight + 'px',
		}">
			<view class="nav-content" :style="{ height: navContentHeight + 'px' }">
				<view class="nav-title" style="display: flex; align-items: center">
					<view style="display: flex; align-items: center;">
						<u-icon name="account-fill" size="45" top="4" color="#000" bold style="margin: 0 10rpx"></u-icon>
						<text style="line-height: 1;">我的</text>
					</view>
				</view>

				<!-- 仅微信小程序拿到胶囊位置时才覆盖右侧距离，其他端沿用 CSS 的 20rpx，避免图标贴边 -->
				<view class="nav-icons" :style="navIconsStyle">
					<u-icon v-if="isSeller" name="attach" size="40" @click="showShopLink"></u-icon>
					<u-icon name="setting" @click="moreDataBtn('/subpages/mine/settings/settings')" size="40"
						style="margin: 0 20rpx"></u-icon>
					<u-icon name="kefu-ermai" size="40"
					@click="onCustomerServiceTap"></u-icon>
				</view>
			</view>
		</view>

	<!-- 导航栏独立于滚动区，返回页面或保留滚动位置时不被带出屏幕。 -->
	<scroll-view scroll-y class="u-page app-tab-scroll"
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
		<!-- 可滚动内容区域 -->
		<view class="content-container app-page-content">
			<!-- 用户信息区域 -->
			<view class="header " @click="moreDataBtn('/subpages/shop/decorateShop/editShopInfo')">
				<view class="avatar-col">
					<u-avatar
						:src="avatarUrl"
						:size="120"
						mode="circle" />
					<view v-if="displayUserId" class="user-id-row">
						<text class="user-id-text">ID {{ displayUserId }}</text>
					</view>
				</view>
				<view class="user-info">
					<view class="name-container">
						<text v-if="shouldShowOneClickSetNickname" class="name-text">一键设置昵称</text>
						<text v-else class="name-text">{{ displayNickname }}</text>
						<image :src="userInfo.vipIconUrl || '/static/mine/vip-icon.png'" class="vip-icon" v-if="isVip" />
						<image :src="badgeImageSource(userInfo.payIconUrl, '/static/mine/wx-icon.png')" @error="onBadgeImageError(userInfo.payIconUrl, '/static/mine/wx-icon.png')" class="wx-icon"
									v-if="(userInfo && userInfo.hasWechatPay) && badgeImageSource(userInfo.payIconUrl, '/static/mine/wx-icon.png')" />
					</view>
					<!-- 个性签名区域 -->
					<view class="signature-container">
						<view class="signature-content">
							<!-- <u-icon name="edit-pen-fill" size="24" color="#ff6700" style="margin-right: 8rpx;"></u-icon> -->
							<text class="desc">{{ userInfo.memo || "让生活变得简单" }}</text>
						</view>
						<!-- <u-icon name="arrow-right" size="24" color="#999"></u-icon> -->
					</view>
				</view>
				<image v-if="isSeller" src="https://qaw.wwyxc.xyz/api/files/images/public/erweima.png" class="edit-icon"
					@click.stop="openSharePoster" />

				<button type="primary" class="switch-btn" @click.stop="toggleSellerStatus(!isSeller)">
					<image src="https://qaw.wwyxc.xyz/api/files/images/public/Exchange.png" class="exchange-icon" />{{
						isSeller ? "切换买家" : "切换卖家"
					}}
				</button>
			</view>

			<!-- 统计数据  -->
			<view class="stats-container" v-if="isSeller">
				<view class="stats">
					<view class="stat-item" v-for="(item, index) in statsData" :key="index">
						<text class="num">{{ item.value }}</text>
						<text class="label">{{ item.label }}</text>
					</view>
					<view class="stat-item more-item" @click="moreDataBtnTwo('/subpages/mine/moredata/moredata')">
						<text style="font-size: 24rpx">更多</text>
						<u-icon class="more-icon" name="arrow-right" size="20"></u-icon>
					</view>
				</view>
			</view>

			<!-- 会员体验 -->
			<view class="vip-banner-c">
				<view class="vip-banner" :class="{ 'vip-active-banner': isVip }" @click="vipBtn" v-if="isSeller">
					<view class="vip-banner-1">
						<image v-if="!isVip" src="/static/mine/advertisement-icon1.png" />
						<image v-else :src="currentPackageIconUrl || '/static/mine/vip-icon.png'"
							class="vip-crown-icon" />
						<text v-if="!isVip" class="vip-promo-text">开通VIP尊享40+会员权益〉</text>
						<view v-else class="vip-expire-info">
							<text class="vip-label">{{ currentPackageName || 'VIP会员' }}</text>
							<text class="vip-expire-date">{{ formatVipExpireDate }} 到期</text>
						</view>
					</view>
					<view class="open-vip">
						<text>{{ isVip ? '立即续费' : '开通会员' }}</text>
						<image src="/static/mine/advertisement-icon2.png" class="right-icon" />
					</view>
				</view>
			</view>

			<!--
				同步加速套餐入口（需求：新增套餐续费业务逻辑）
				文案按是否已开通切换：已开通 →「立即续费」并显示剩余天数，
				未开通/未登录 →「立即开通」。用户不用点进去也能判断自己该不该续费。
			-->
			<view class="boost-banner-c" v-if="isSeller">
				<view class="boost-banner" @click="goSyncBoost">
					<view class="boost-banner-1">
						<!-- 2026-11-02 文案调整（甲方要求）：主标题突出「搜图同步」，副标题说明
						     买家侧的真实收益（拿图找货、更快搜到你家商品），替代原来抽象的
						     「向量同步优先 · 更快上架」。 -->
						<text class="boost-title">搜图同步加速套餐</text>
						<view class="boost-expire-info">
							<!-- 2026-11-02 调整（甲方确认方案 B）：已开通/未开通统一只用这句，
							     副标题不再显示剩余天数（天数仍由右侧「立即续费」按钮体现，
							     hasActiveSyncBoost 只用于按钮文案与样式，不再影响副标题）。
							     因此这里不再需要 v-if/v-else 两套文案。 -->
							<text class="boost-sub">买家拿图找货，更快搜到你家商品</text>
						</view>
					</view>
					<view class="open-boost" :class="{ 'open-boost--renew': hasActiveSyncBoost }">
						<text>{{ hasActiveSyncBoost ? '立即续费' : '立即开通' }}</text>
						<image src="/static/mine/advertisement-icon2.png" class="right-icon" />
					</view>
				</view>
			</view>

			<!-- 快捷入口 -->
			<view class="quick-entry app-card">
				<view class="entry-row" v-if="isSeller">
					<view class="entry-item shop" @click="goToUser">
						<view class="myinfo">
							<text>我的相册</text>
							<text>动小手 轻松赚</text>
						</view>
						<image src="/static/mine/store.png" class="entry-icon" mode="aspectFit" />
					</view>
					<view class="entry-item wallet" @click="
						moreDataBtn(`/subpages/maincertification/maincertification`)
						">
						<view class="myinfo">
							<text>支付开通</text>
							<text>更便捷 更轻松</text>
						</view>
						<image src="/static/mine/pay.png" class="entry-icon" mode="aspectFit" />
					</view>
				</view>
				<view class="entry-row">
					<view class="entry-item wallet" @click="moreDataBtn(`/subpages/mine/mywallet/mywallet`)">
						<view class="myinfo">
							<text>我的钱包</text>
							<text>资产保护 更安全</text>
						</view>
						<image src="/static/mine/wallet.png" class="entry-icon" mode="aspectFit" />
					</view>
					<view class="entry-item shop" @click="moreDataBtn(`/subpages/mine/recommended/recommended`)">
						<view class="myinfo">
							<text>推荐返佣</text>
							<text>推好友 得红包</text>
						</view>
						<image src="/static/mine/recommend.png" class="entry-icon" mode="aspectFit" />
					</view>
				</view>
			</view>

			<!-- 广告横幅 -->
			<view class="banner-wrap" v-if="isSeller && bannerSrc" :style="{ height: Math.round(bannerRatio * 750) + 'rpx' }" @click="moreDataBtn(`/subpages/kami/buyCard`)">
				<image v-if="bannerMounted" class="banner-img" :key="bannerMountKey" :src="bannerSrc" mode="aspectFill" :data-src="bannerSrc" @load="handleBannerLoad" @error="handleMineBannerError" />
			</view>

			<!-- 订单管理 -->
			<view class="order-section app-card">
				<view class="section-title">
					<label>订单管理</label>
					<label class="allOrder" @click="goorder(0)">全部订单
						<u-icon name="arrow-right" size="20" color="rgba(155, 155, 155, 0.83)" />
					</label>
				</view>
				<view class="divider"></view>
				<view class="order-list">
					<view class="order-item" @click="goorder(index + 1)" v-for="(item, index) in orderItems"
						:key="index">
						<image :src="item.icon" class="mine-icon" />
						<text>{{ item.text }}</text>
					</view>
				</view>
			</view>

			<!-- 店铺风格切换（已隐藏） -->
			<view class="style-switch-section" v-if="false">
				<view class="section-title">店铺风格</view>
				<view class="divider"></view>
				<view class="style-switch-list">
					<view class="style-switch-item" :class="{ active: shopTheme === 'catalog' }"
						@click="switchShopTheme('catalog')">
						<image src="/static/mine/store.png" class="style-icon" />
						<text class="style-name">看货版</text>
						<view class="style-check" v-if="shopTheme === 'catalog'">
							<u-icon name="checkmark" size="24" color="#fff"></u-icon>
						</view>
					</view>
					<view class="style-switch-item" :class="{ active: shopTheme === 'classic' }"
						@click="switchShopTheme('classic')">
						<image src="/static/mine/pay.png" class="style-icon" />
						<text class="style-name">经典H5</text>
						<view class="style-check" v-if="shopTheme === 'classic'">
							<u-icon name="checkmark" size="24" color="#fff"></u-icon>
						</view>
					</view>
				</view>
			</view>

			<!-- 其他功能 (卖家模式) -->
			<view class="other-section app-card" v-if="isSeller">
				<view class="section-title">其他</view>
				<view class="divider"></view>
				<view class="other-list" style="justify-content: flex-start; flex-wrap: wrap;">
					<view class="other-item" style="align-items: center" @click="goOther(item)"
						v-for="(item, index) in visibleOtherItems" :key="index">
						<image v-if="!item.isUicon" :src="item.icon" class="mine-icon" />
						<view v-else-if="item.isComputerIcon" class="computer-icon mine-computer-icon"
							:style="{ '--computer-icon-color': item.color || '#555' }"></view>
						<u-icon v-else :name="item.icon" size="60" :color="item.color" class="mine-icon"></u-icon>
						<text>{{ item.text }}</text>
					</view>
				</view>
			</view>

			<!-- 其他功能 (买家模式) -->
			<view class="other-section app-card" v-else>
				<view class="section-title">其他</view>
				<view class="divider"></view>
				<view class="other-list" style="justify-content: flex-start; flex-wrap: wrap;">
					<view class="other-item" style="align-items: center" @click="goToAddressManage">
						<image src="https://qaw.wwyxc.xyz/api/files/images/public/address.png" class="mine-icon" />
						<text>收货地址</text>
					</view>
				</view>
			</view>

			<!-- 底部安全区域 -->
			<view class="safe-area"></view>

			<!-- Vip发布 -->
			<VipRelease ref="vip_release" />
			<storage-quota-modal v-model="showStorageQuota" :used-bytes="storageUsedBytes" :total-bytes="storageTotalBytes"></storage-quota-modal>
	</view>
		<ShareModal v-if="shareModalReady" ref="shareModal" :userInfo="userInfo" :stats="shareStats"
			:products="shareProductImages" />
		<LoginGuide :visible="showLoginGuide" :title="loginGuideTitle" :description="loginGuideDesc" :showClose="false"
			:showJiguangLogin="true" @close="showLoginGuide = false" @login-success="handleLoginSuccess" />

		<!-- 会员到期提醒弹窗 -->
		<view v-if="showExpireReminder" class="expire-reminder-mask" @click="closeExpireReminder">
			<view class="expire-reminder-content" @click.stop>
				<view class="expire-reminder-header">
					<text class="expire-reminder-title">会员到期提醒</text>
				</view>
				<view class="expire-reminder-body">
					<image src="/static/mine/vip-icon.png" class="expire-reminder-icon" />
					<text class="expire-reminder-text">
						您的{{ currentPackageName || 'VIP会员' }}将于 {{ formatVipExpireDate }} 到期，剩余 {{ memberRemainingDays
						}} 天，续费可继续享受会员权益。
					</text>
				</view>
				<view class="expire-reminder-footer">
					<view class="expire-reminder-btn expire-reminder-btn-renew" @click="goRenew">立即续费</view>
					<view class="expire-reminder-btn expire-reminder-btn-close" @click="closeExpireReminder">关闭</view>
				</view>
				<view class="expire-reminder-no-more" @click="neverRemindExpire">
					<text>不再提醒</text>
				</view>
			</view>
		</view>
	</scroll-view>
	<!-- 网页版弹窗 -->
	<u-popup v-model="showDownloadPopup" mode="center" border-radius="24" width="80%">
		<view class="link-popup-container mine-link-popup" style="padding: 40rpx;">
			<view class="popup-header" style="margin-bottom: 30rpx;">
				<view class="popup-title">
					<view class="computer-icon popup-computer-icon" style="--computer-icon-color: #3576f5;"></view>
					<text style="font-size: 32rpx; font-weight: bold;">{{ normalizedDownloadTitle }}</text>
				</view>
				<view class="popup-close-trigger" @tap.stop="showDownloadPopup = false">
					<u-icon name="close" size="28"></u-icon>
				</view>
			</view>
			<view class="mine-popup-body" style="display: flex; flex-direction: column; align-items: center; padding: 20rpx 0;">
				<image :src="downloadConfig.imageUrl" style="width: 160rpx; height: 160rpx; border-radius: 30rpx; margin-bottom: 30rpx;"></image>
				<text style="font-size: 28rpx; color: #333; margin-bottom: 10rpx;">{{ normalizedDownloadTitle }}</text>
				<text style="font-size: 24rpx; color: #999; margin-bottom: 40rpx;">{{ downloadConfig.description }}</text>
				<button class="save-btn mine-popup-btn" style="width: 100%;" @click="copyDownloadLink">{{ normalizedDownloadButtonText }}</button>
			</view>
		</view>
	</u-popup>

	<!-- 关注公众号弹窗 -->
	<u-popup v-model="showFollowPopup" mode="center" border-radius="24" width="80%">
		<view class="link-popup-container mine-link-popup" style="padding: 40rpx;">
			<view class="popup-header" style="margin-bottom: 30rpx;">
				<view class="popup-title">
					<u-icon name="weixin-fill" size="40" style="color: #07c160; margin-right: 10rpx;"></u-icon>
					<text style="font-size: 32rpx; font-weight: bold;">{{ followConfig.title }}</text>
				</view>
				<view class="popup-close-trigger" @tap.stop="showFollowPopup = false">
					<u-icon name="close" size="28"></u-icon>
				</view>
			</view>
			<view class="mine-popup-body" style="display: flex; flex-direction: column; align-items: center; padding: 20rpx 0;">
				<image :src="followQrCodeUrl" style="width: 320rpx; height: 320rpx; margin-bottom: 30rpx;" mode="aspectFit" :show-menu-by-longpress="true"></image>
				<text style="font-size: 26rpx; color: #666; text-align: center; line-height: 1.6;">
					{{ followConfig.guideText }}
				</text>
				<button class="save-btn mine-popup-btn" style="width: 100%; margin-top: 40rpx; background-color: #07c160;" @click="saveQrcode">保存二维码</button>
			</view>
		</view>
	</u-popup>

	<u-popup v-model="showNicknamePopup" mode="center" border-radius="24" width="84%">
		<view style="padding: 30rpx;">
			<view style="font-size: 32rpx; font-weight: bold;">设置昵称</view>
			<view style="margin-top: 20rpx;">
				<!-- #ifdef MP-WEIXIN -->
				<input type="nickname" v-model="nicknameInput" placeholder="点击输入框后可使用微信昵称"
					style="height: 80rpx; border: 1rpx solid #e5e5e5; border-radius: 12rpx; padding: 0 20rpx; font-size: 28rpx;" />
				<!-- #endif -->
				<!-- #ifndef MP-WEIXIN -->
				<input type="text" v-model="nicknameInput" placeholder="请输入昵称"
					style="height: 80rpx; border: 1rpx solid #e5e5e5; border-radius: 12rpx; padding: 0 20rpx; font-size: 28rpx;" />
				<!-- #endif -->
			</view>
			<view style="display: flex; justify-content: flex-end; gap: 20rpx; margin-top: 26rpx;">
				<button @click="showNicknamePopup = false"
					style="height: 72rpx; line-height: 72rpx; font-size: 28rpx; padding: 0 28rpx; border-radius: 12rpx; background: #f3f3f3; color: #333;">取消</button>
				<button @click="submitNickname"
					style="height: 72rpx; line-height: 72rpx; font-size: 28rpx; padding: 0 28rpx; border-radius: 12rpx; background: #3576f5; color: #fff;">保存</button>
			</view>
		</view>
	</u-popup>
		<AppTabBar active-path="pages/mine/mine" />
	</view>
</template>

<script>
import minePageOptions from "@/utils/minePageOptions.js";
import LoginGuide from "@/components/LoginGuide/LoginGuide.vue";
import ShareModal from "@/components/ShareModal/ShareModal.vue";
import VipRelease from "@/components/Vip/release";
import StorageQuotaModal from "@/components/storage-quota-modal/storage-quota-modal.vue";

export default {
  ...minePageOptions,
  components: { LoginGuide, ShareModal, VipRelease, StorageQuotaModal }
};
</script>

<style scoped>
.ads {
	width: 90%;

}

.ads>.ads-image {
	margin: 2rem 0rem -3rem 0rem;
	border-radius: 20px;
	width: 100%;
}

/* 二维码弹窗样式 */
.qrcode-popup {
	width: 90vw;
	padding: -2vw 2vw;
	display: flex;
	flex-direction: column;
	align-items: center;
	background-color: #ffffff;
	border-radius: 40rpx;
	z-index: 9999;
	position: relative;
	margin: 0 auto;
	margin-top: 60px;
}

/* 二维码弹窗标题栏样式 */
.qrcode-popup .popup-header {
	width: 100%;
	display: flex;
	justify-content: center;
	align-items: center;
	margin-bottom: 20rpx;
	position: relative;
	/* 移除横线 */
	border-bottom: none;
}

.qrcode-popup .popup-title {
	font-size: 32rpx;
	font-weight: bold;
	color: #333;
	text-align: center;
}

/* 关闭按钮样式 */
.close-btn {
	width: 60rpx;
	height: 60rpx;
	display: flex;
	justify-content: center;
	align-items: center;
	font-size: 40rpx;
	color: #999999;
	position: absolute;
	right: 0;
	top: -15rpx;
}

/* 用户头像样式 */
.user-avatar {
	width: 120rpx;
	height: 120rpx;
	border-radius: 50%;
	margin-bottom: 30rpx;
	border: 4rpx solid #f0f0f0;
}

/* 二维码图片样式 */
.qrcode-image {
	width: 250rpx;
	height: 200rpx;
	margin: 20rpx 0;
	background-color: #ffffff;
	padding: 10rpx;
	box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.1);
	flex-shrink: 0;
}

/* 保存按钮样式 */
.save-btn {
	width: 80%;
	height: 80rpx;
	background-color: #1aad19;
	color: #ffffff;
	border-radius: 40rpx;
	font-size: 32rpx;
	line-height: 80rpx;
	margin: 0 auto;
	display: block;
}

.save-btn::after {
	border: none;
}

</style>

<style lang="scss" scoped>
/* 店铺链接弹窗样式 */
.link-popup-container {
	padding: 40rpx;
	display: flex;
	flex-direction: column;
	align-items: center;
	background: linear-gradient(to bottom, #d3e8ff 0%, white 100%);
}

.popup-header {
	width: 100%;
	display: flex;
	justify-content: space-between;
	align-items: center;
	margin-bottom: 30rpx;
}

.popup-title {
	font-size: 34rpx;
	font-weight: bold;
	color: #333;
	display: flex;
	align-items: center;
}

.link-content {
	width: 100%;
	background-color: #f7f7f7;
	border-radius: 12rpx;
	padding: 24rpx;
	margin-bottom: 40rpx;
	word-break: break-all;
}

.link-text {
	font-size: 28rpx;
	color: #333;
}

.copy-btn {
	width: 100%;
	height: 80rpx;
	line-height: 80rpx;
	background: linear-gradient(to right, #3476f3, #5a9cf8);
	color: #fff;
	border-radius: 40rpx;
	font-size: 30rpx;
	margin-bottom: 30rpx;
}

.share-tips {
	font-size: 24rpx;
	color: #999;
	text-align: center;
}

.mine-page {
	position: relative;
	background-color: #f7f7f7;
	/* #ifndef APP-PLUS */
	height: 100vh;
	overflow: hidden;
	/* #endif */
}

.u-page {
	display: flex;
	flex-direction: column;
	background-color: transparent;
	box-sizing: border-box;
}
/* #ifdef APP-PLUS */
.u-page {
	height: calc(100vh - var(--window-bottom));
}
/* #endif */

/* 弹窗样式 */
.link-popup-container {
	padding: 30rpx;
	display: flex;
	flex-direction: column;
}

.popup-header {
	display: flex;
	justify-content: space-between;
	align-items: center;
	margin: 20rpx 0;
	padding-bottom: 20rpx;
	border-bottom: 1rpx solid #eee;
}

.popup-title {
	font-size: 36rpx;
	font-weight: bold;
}

.link-content {
	margin: 30rpx 0;
}

.link-label {
	font-size: 28rpx;
	color: #333;
	margin-bottom: 10rpx;
	display: flex;
	width: 100%;
	justify-content: flex-start;
	font-weight: 800;
	font-size: 14px;
}

.link-input-container {
	width: 100%;
}

.link-input {
	width: 100%;
	height: 80rpx;
	// border: 1rpx solid #ddd;
	border-radius: 8rpx;
	padding: 0 20rpx;
	box-sizing: border-box;
	font-size: 28rpx;
	background-color: #fff;
}

.link-tip {
	font-size: 24rpx;
	color: #999;
	margin-top: 10rpx;
	display: block;
}

.button-group {
	display: flex;
	justify-content: space-between;
	margin: 20rpx 0;
	width: 100%;
}

.random-btn {
	width: 100%;
	height: 80rpx;
	line-height: 80rpx;
	// background: linear-gradient(to right, #3476f3, #5a9cf8);
	color: #fff;
	border-radius: 40rpx;
	font-size: 30rpx;
}

.save-btn {
	background-color: #3b82f6;
	color: white;
}

/* 自定义导航栏 */
.custom-nav-bar {
	width: 100%;
	background-color: #fff;
	box-sizing: border-box;
	flex-shrink: 0;

	.nav-content {
		height: 100%;
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 0 20rpx;
		position: relative;
		/* #ifdef APP-PLUS */
		/* App 沿用原导航内容高度和上移量；小程序仍使用胶囊对齐高度。 */
		height: 100% !important;
		top: -8rpx;
		/* #endif */

		.nav-title {
			font-size: 36rpx;
			font-weight: bold;
			color: #333;
		}

		.nav-icons {
			position: absolute;
			right: 20rpx;
			/* - 绝对定位元素在不同端的静态位置不一致，显式垂直居中，保证与左侧标题对齐 */
			top: 50%;
			transform: translateY(-50%);
			display: flex;
			align-items: center;

			.u-icon {
				color: #333;
			}
		}
	}
}

/* 内容区域 */
.content-container {
	flex: 1;
	box-sizing: border-box;
	padding: 0;
	margin: 0;

}

/* 统计数据 - 固定宽度不滚动 */
.stats-container {
	box-sizing: border-box;
	background: #fff;
	overflow: hidden;
	margin-top: 0;
	padding: 26rpx 27rpx;
	/* 隐藏溢出内容 */
}

.stats {
	display: flex;
	flex-wrap: nowrap;
	/* 禁止换行 */
	justify-content: space-around;
	width: 100%;
}

.stat-item {
	flex: 1;
	display: flex;
	flex-direction: column;
	align-items: center;
	min-width: 0;
	/* 允许内容收缩 */
	padding: 0 10rpx;

	.num {
		font-size: 26rpx;
		color: #302f35;
		white-space: nowrap;
		overflow: hidden;
		text-overflow: ellipsis;
		max-width: 100%;
		font-weight: bold;
	}

	.label {
		color: rgba(48, 47, 53, 0.8);
		font-size: 19rpx;
		margin-top: 10rpx;
		white-space: nowrap;
		overflow: hidden;
		text-overflow: ellipsis;
		max-width: 100%;
	}
}

.more-item {
	flex: 0 0 auto;
	display: flex;
	align-items: center;
	justify-content: space-between;
	border-left: 2rpx solid #efefef;

	.more-icon {
		padding: 3rpx;
		border: 3rpx solid #000;
		border-radius: 100rpx;
	}
}

/* 其他样式保持不变... */
.header {
	display: flex;
	align-items: center;
	padding: 32rpx 27rpx;
	margin-bottom: 0;
	background: #fff;
	position: relative;
	z-index: 1;
}

.avatar-col {
	display: flex;
	flex-direction: column;
	align-items: center;
	flex-shrink: 0;
}

.avatar-col .user-id-row {
	margin-top: 8rpx;
}

.user-info {
	flex: 1;
	margin-left: 24rpx;
	min-width: 0;
	/* 允许内容收缩 */
	overflow: hidden;
	/* 防止溢出 */
}

.name-container {
	display: flex;
	align-items: center;
	flex-wrap: nowrap;

	.vip-icon {
		width: 34rpx;
		height: 34rpx;
		margin-left: 8rpx;
	}

	.wx-icon {
		width: 35rpx;
		height: 19rpx;
		margin-left: 8rpx;
	}

	.agent-icon {
		width: 34rpx;
		height: 34rpx;
		margin-left: 8rpx;
	}
}

.bind-status {
	margin-top: 16rpx;
	display: flex;
	flex-direction: column;
	gap: 8rpx;

	.bind-item {
		display: flex;
		align-items: center;
		gap: 8rpx;

		.bind-text {
			font-size: 24rpx;
			flex: 1;
		}

		.bind-btn-text {
			font-size: 22rpx;
			color: #fff;
			background: linear-gradient(to right, #07c160, #06ae56);
			padding: 4rpx 12rpx;
			border-radius: 20rpx;
			flex-shrink: 0;
		}
	}
}

.name-text {
	font-size: 36rpx;
	color: #3576f5;
	max-width: 360rpx;
	font-weight: bold;
	/* 限制名字宽度 */
	white-space: nowrap;
	overflow: hidden;
	text-overflow: ellipsis;
}

.user-id-row {
	margin-top: 8rpx;
}

.user-id-text {
	font-size: 24rpx;
	color: #999;
	line-height: 32rpx;
}

.vip {
	flex-shrink: 0;
	/* 防止缩小 */
	background: linear-gradient(to right, #ffd700, #ffb700);
	color: #fff;
	border-radius: 8rpx;
	font-size: 20rpx;
	margin: 0 8rpx;
	padding: 2rpx 8rpx;
	cursor: pointer;
	box-shadow: 0 2rpx 4rpx rgba(255, 183, 0, 0.3);
	transition: all 0.2s ease;
}

.vip:active {
	transform: scale(0.95);
	opacity: 0.9;
}

.wechat-icon {
	flex-shrink: 0;
	/* 防止缩小 */
	width: 32rpx;
	height: 32rpx;
	margin-left: 8rpx;
}

/* 个性签名容器 */
.signature-container {
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 16rpx 20rpx;
	padding-left: 0;
	padding-top: 0;
	margin-top: 14rpx;
	background-color: rgba(255, 255, 255, 0.05);
	border-radius: 12rpx;
	transition: all 0.3s ease;
	cursor: pointer;
}

.signature-container:active {
	background-color: rgba(255, 255, 255, 0.1);
	transform: scale(0.98);
}

.signature-content {
	flex: 1;
	display: flex;
	align-items: center;
	min-width: 0;
}

.desc {
	color: #6f7886;
	font-size: 22rpx;
	white-space: nowrap;
	overflow: hidden;
	text-overflow: ellipsis;
	flex: 1;
}

.edit-icon {
	width: 32rpx;
	height: 32rpx;
	margin: 0 17rpx;
	flex-shrink: 0;
	/* 防止图标缩小 */
}

.exchange-icon {
	width: 17rpx;
	height: 15rpx;
	margin-right: 10rpx;
}

.switch-btn {
	width: 132rpx;
	height: 53rpx;
	line-height: 53rpx;
	font-size: 18rpx;
	border: 3rpx solid #3576f5;
	border-radius: 26rpx;
	background: #3576f5;
	color: #fff;
	display: flex;
	align-items: center;
	justify-content: center;
	flex-shrink: 0;
	padding: 0 !important;
	/* 防止按钮缩小 */
}

.vip-banner-c {
	background-color: #fff;
	padding: 14rpx 27rpx;
}

/* 会员横幅 */
.vip-banner {
	background: url("/static/mine/cardbg.png");
	background-size: 100% 100%;
	background-repeat: no-repeat;
	color: #4d2815;
	font-size: 24rpx;
	padding: 26rpx 30rpx;
	display: flex;
	justify-content: space-between;
	align-items: center;
	border-radius: 16rpx;
	font-weight: bold;
}

.open-vip {
	display: flex;
	align-items: center;
}

.vip-banner-1 {
	display: flex;
	align-items: center;

	>image {
		width: 40rpx;
		height: 30rpx;
		margin-right: 26rpx;
	}
}

/* VIP皇冠图标 */
.vip-crown-icon {
	width: 36rpx !important;
	height: 36rpx !important;
	margin-right: 16rpx !important;
}

/* 未开通VIP的推广文字 */
.vip-promo-text {
	font-size: 24rpx;
	color: #4d2815;
}

/* 已开通VIP的到期信息 */
.vip-expire-info {
	display: flex;
	flex-direction: row;
	align-items: baseline;
	gap: 12rpx;
}

.vip-label {
	font-size: 26rpx;
	color: #4d2815;
	font-weight: bold;
}

.vip-expire-date {
	font-size: 22rpx;
	color: #8b6914;
}

/* 已开通VIP的横幅样式 */
.vip-active-banner {
	background: linear-gradient(135deg, #fff9e6 0%, #ffe4a0 50%, #ffd700 100%) !important;
}

.right-icon {
	width: 34rpx;
	height: 34rpx;
	margin-left: 8rpx;
}

/* 同步加速套餐入口横幅 */
.boost-banner-c {
	background-color: #fff;
	padding: 0 27rpx 14rpx 27rpx;
}

.boost-banner {
	background: linear-gradient(135deg, #ff9a56 0%, #ff6a00 100%);
	color: #fff;
	font-size: 24rpx;
	padding: 26rpx 30rpx;
	display: flex;
	justify-content: space-between;
	align-items: center;
	border-radius: 16rpx;
	font-weight: bold;
	box-shadow: 0 6rpx 16rpx rgba(255, 106, 0, 0.25);
}

.boost-banner-1 {
	display: flex;
	flex-direction: column;
	/*
		2026-11-02 文案加长后布局修正：
		横幅是 flex 行（左侧文案 + 右侧「立即开通/立即续费」），不给左侧显式占位时，
		长副标题会按内容宽度撑开并把右侧按钮挤出横幅或压到文字上。
		flex: 1 → 吃掉剩余宽度；
		min-width: 0 → 允许在 flex 子项里换行（否则默认 min-width:auto 会拒绝收缩）。
	*/
	flex: 1;
	min-width: 0;

	.boost-title {
		font-size: 30rpx;
		font-weight: bold;
		color: #fff;
	}

	.boost-expire-info {
		margin-top: 6rpx;

		.boost-sub {
			font-size: 22rpx;
			color: rgba(255, 255, 255, 0.85);
			font-weight: normal;
			/* 新副标题（「买家拿图找货，更快搜到你家商品」）在窄屏上可能折成两行，
			   显式给出行高与自动换行，避免两行文字贴在一起或被裁切。 */
			line-height: 1.4;
			word-break: break-all;
		}
	}
}

.open-boost {
	display: flex;
	align-items: center;

	text {
		font-size: 24rpx;
		color: #fff;
	}

	/*
		已开通 → 显示「立即续费」时给它一个白底橙字胶囊，与旁边「立即开通」（纯白字）区分开。
		这样用户扫一眼就知道"我买过、该续费了"，而不是每次都要点进去确认。
	*/
	&--renew {
		margin-left: 12rpx;

		text {
			background: #fff;
			color: #ff6a00;
			font-size: 22rpx;
			font-weight: bold;
			padding: 6rpx 18rpx;
			border-radius: 999rpx;
		}

		// 胶囊自带白色底，里面的箭头图标要换成品牌色，否则白图标压白底看不见
		image {
			display: none;
		}
	}
}

/* 快捷入口 */
.quick-entry {
	background: #fff;
	margin-top: 18rpx;
	padding: 0 28rpx 28rpx 28rpx;
}

.entry-row {
	display: flex;
	align-items: stretch; /* 同一行两张卡片高度一致，避免首次布局左右错位 */
	margin-bottom: 10rpx;

	&:last-child {
		margin-bottom: 0;
	}
}

.entry-item {
	flex: 1;
	min-width: 0; /* 允许收缩，防止文字换行把单边卡片撑高造成左右不一致 */
	border-radius: 16rpx;
	display: flex;
	justify-content: space-between;
	align-items: center;
	padding: 22rpx 24rpx;
	margin-right: 10rpx;

	/* 统一间距：左右两列宽度对称，避免“左列窄、右列宽” */
	&:last-child {
		margin-right: 0;
	}
}

.wallet {
	background: linear-gradient(to right, #f0f8ff, #e0f0ff);
	color: #0c81cc;

	text:nth-of-type(2n) {
		color: #a0c1f6;
	}
}

.shop {
	background: linear-gradient(to right, #fff8f5, #fff0e8);
	color: #4d2815;

	text:nth-of-type(2n) {
		color: #c09f89;
	}
}

.myinfo {
	display: flex;
	flex-direction: column;
	align-items: flex-start;

	text:first-child {
		font-weight: bold;
		font-size: 23rpx;
		margin-bottom: 12rpx;
		white-space: nowrap; /* 固定单行，避免首次渲染因字体未就绪而换行导致卡片高度抖动 */
	}

	text:nth-child(2) {
		font-size: 18rpx;
		white-space: nowrap;
	}
}

.entry-icon {
	width: 72rpx;
	height: 72rpx;
	display: block;
	flex-shrink: 0;
	object-fit: contain; /* 避免源图非正方形时被拉伸变形 */
}

.mine-icon {
	width: 60rpx;
	height: 60rpx;
	object-fit: contain;
}

.computer-icon {
	--computer-icon-color: #555;
	position: relative;
	display: block;
	flex-shrink: 0;

	&::before {
		content: '';
		position: absolute;
		left: 50%;
		transform: translateX(-50%);
		box-sizing: border-box;
		border: 4rpx solid var(--computer-icon-color);
		border-radius: 8rpx;
		background: transparent;
	}

	&::after {
		content: '';
		position: absolute;
		left: 50%;
		transform: translateX(-50%);
		background-repeat: no-repeat;
		background-position: center top, center bottom;
	}
}

.mine-computer-icon {
	width: 60rpx;
	height: 60rpx;
	margin: 0;

	&::before {
		top: 7rpx;
		width: 48rpx;
		height: 34rpx;
	}

	&::after {
		bottom: 8rpx;
		width: 28rpx;
		height: 14rpx;
		background-image:
			linear-gradient(var(--computer-icon-color), var(--computer-icon-color)),
			linear-gradient(var(--computer-icon-color), var(--computer-icon-color));
		background-size: 8rpx 10rpx, 28rpx 4rpx;
	}
}

.popup-computer-icon {
	width: 40rpx;
	height: 40rpx;
	margin-right: 10rpx;
	flex-shrink: 0;

	&::before {
		top: 5rpx;
		width: 32rpx;
		height: 22rpx;
	}

	&::after {
		bottom: 5rpx;
		width: 20rpx;
		height: 12rpx;
		background-image:
			linear-gradient(var(--computer-icon-color), var(--computer-icon-color)),
			linear-gradient(var(--computer-icon-color), var(--computer-icon-color));
		background-size: 6rpx 8rpx, 20rpx 4rpx;
	}
}

/* 广告横幅 */
.banner-wrap {
	width: 100%;
	margin-top: 20rpx;
	overflow: hidden;
	background: #f5f7fa; /* 图片未加载完成前的占位底色，避免空白条感观 */
}

.banner-img {
	width: 100%;
	height: 100%;
	display: block;
}

/* 订单和其他部分 */
.order-section,
.other-section {
	background: #fff;
	margin-top: 18rpx;
	margin-bottom: 22rpx;
	padding: 0 23rpx 23rpx;
}

.section-title {
	font-size: 27rpx;
	font-weight: bold;
	padding: 29rpx 0;
	display: flex;
	justify-content: space-between;
	align-items: center;
	color: #555;
}

.allOrder {
	font-weight: normal;
	font-size: 24rpx;
	color: rgba(48, 47, 53, 0.5);
	display: flex;
	align-items: center;
}

.divider {
	height: 1rpx;
	background-color: #f0f0f0;
	margin-bottom: 20rpx;
}

.order-list,
.other-list {
	display: flex;
	justify-content: space-around;
	flex-wrap: wrap;
	padding-bottom: 10rpx;
}

.order-item,
.other-item {
	width: 25%;
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 10rpx 0;

	text {
		margin-top: 12rpx;
		font-size: 21rpx;
		color: #302f35;
	}
}

.marketing-entry-list .marketing-entry-item {
	width: 33.333333%;
}

/* 底部安全区域 */
.safe-area {
	height: env(safe-area-inset-bottom);
	height: constant(safe-area-inset-bottom);
	background: transparent;
}
/* #ifdef APP-PLUS */
.safe-area {
	height: 32rpx;
}
/* #endif */

/* 店铺链接弹窗样式 */
.link-popup-container {
	padding: 40rpx 30rpx;
	box-sizing: border-box;
	background: linear-gradient(to bottom, #f0f7ff 0%, white 100%);
	max-height: 86vh;
	overflow-y: auto;
}

.mine-link-popup {
	padding-bottom: 40rpx !important;
	box-sizing: border-box;
}

.mine-popup-body {
	width: 100%;
	box-sizing: border-box;
	padding-bottom: 0 !important;
}

.mine-popup-btn {
	margin-left: 0;
	margin-right: 0;
	margin-bottom: 0;
	flex-shrink: 0;
}

.mine-popup-btn::after {
	border: none;
}

/* #ifdef MP-WEIXIN */
.safe-area {
	height: 0;
}
/* #endif */

.popup-header {
	display: flex;
	justify-content: space-between;
	align-items: center;
	margin-bottom: 30rpx;
	padding-bottom: 20rpx;
	border-bottom: 1rpx solid #eee;
}

.popup-close-trigger {
	width: 72rpx;
	height: 72rpx;
	margin-right: -12rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	flex-shrink: 0;
	border-radius: 50%;
	color: #666;
}

.popup-close-trigger:active {
	background-color: rgba(0, 0, 0, 0.06);
}

.link-label {
	font-size: 28rpx;
	font-weight: 600;
	color: #333;
	margin-bottom: 15rpx;
	display: block;
}

/* 链接显示区域 */
.link-display {
	width: 100%;
	background-color: #f8f9fa;
	border-radius: 12rpx;
	padding: 20rpx;
	margin-bottom: 20rpx;
	border: 1rpx solid #e0e0e0;
}

.link-text {
	font-size: 28rpx;
	color: #333;
	word-break: break-all;
	font-weight: 500;
}

.link-input-group {
	display: flex;
	align-items: center;
	width: 100%;
	flex-shrink: 0;
	margin-bottom: 10rpx;
	background: #fff;
	border-radius: 12rpx;
	overflow: hidden;
	border: 1rpx solid #ddd;
}

.domain-prefix {
	padding: 0 20rpx;
	font-size: 28rpx;
	color: #666;
	background: #f5f5f5;
	height: 80rpx;
	line-height: 80rpx;
	flex-shrink: 0;
}

.link-input {
	flex: 1;
	height: 80rpx;
	padding: 0 20rpx;
	font-size: 28rpx;
	background: #fff;
	border: none;
}

.link-tip {
	font-size: 24rpx;
	color: #999;
	margin-bottom: 25rpx;
	display: block;
}

/* 按钮样式 */
.copy-btn {
	width: 100%;
	height: 80rpx;
	line-height: 80rpx;
	background: linear-gradient(to right, #3476f3, #5a9cf8);
	color: #fff;
	border-radius: 40rpx;
	font-size: 30rpx;
	margin-bottom: 30rpx;
	border: none;
}

.button-group {
	display: flex;
	justify-content: space-between;
	gap: 20rpx;
	margin-bottom: 30rpx;
	flex-shrink: 0;
}

.random-btn,
.save-btn {
	flex: 1;
	height: 80rpx;
	line-height: 80rpx;
	border-radius: 40rpx;
	font-size: 30rpx;
	border: none;
}

.random-btn {
	background: #fff;
	color: #3476f3;
	border: 1rpx solid #3476f3;
}

.save-btn {
	background: linear-gradient(to right, #3476f3, #5a9cf8);
	color: #fff;
}

.shop-link-meta-box {
	width: 100%;
	box-sizing: border-box;
	padding: 22rpx 20rpx;
	margin-bottom: 30rpx;
	background: #f8fbff;
	border: 1rpx solid #e2ecff;
	border-radius: 16rpx;
}

.shop-link-meta-item {
	width: 100%;
	margin-bottom: 22rpx;
}

.shop-link-meta-item:last-child {
	margin-bottom: 0;
}

.shop-link-meta-label {
	display: block;
	margin-bottom: 12rpx;
	font-size: 26rpx;
	font-weight: 600;
	color: #333;
}

.shop-link-title-input {
	width: 100%;
	height: 76rpx;
	line-height: 76rpx;
	box-sizing: border-box;
	padding: 0 20rpx;
	background: #fff;
	border: 1rpx solid #dbe5f7;
	border-radius: 12rpx;
	font-size: 26rpx;
	color: #333;
}

.shop-link-icon-select {
	width: 128rpx;
	height: 128rpx;
	box-sizing: border-box;
	background: #fff;
	border: 1rpx solid #dbe5f7;
	border-radius: 14rpx;
	overflow: hidden;
}

.shop-link-icon-img {
	width: 100%;
	height: 100%;
}

.shop-link-icon-empty {
	width: 100%;
	height: 100%;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	gap: 6rpx;
	font-size: 20rpx;
	color: #8b95a7;
}

.domain-buttons {
	display: flex;
	gap: 20rpx;
}

.domain-audit {
	display: flex;
	align-items: flex-start;
	gap: 12rpx;
	margin: 10rpx 0 16rpx;
	font-size: 22rpx;
}

.domain-audit-status {
	flex-shrink: 0;
	padding: 4rpx 12rpx;
	border-radius: 6rpx;
}

.domain-audit-pending {
	color: #b7791f;
	background: #fff7df;
}

.domain-audit-approved {
	color: #16803c;
	background: #e7f8ed;
}

.domain-audit-rejected {
	color: #c53030;
	background: #fff0f0;
}

.domain-audit-reason {
	flex: 1;
	color: #667085;
	line-height: 34rpx;
}

.domain-save-btn {
	flex: 1;
	height: 80rpx;
	line-height: 80rpx;
	background: linear-gradient(to right, #10b981, #34d399);
	color: #fff;
	border-radius: 40rpx;
	font-size: 30rpx;
	border: none;
}

.domain-remove-btn {
	flex: 1;
	height: 80rpx;
	line-height: 80rpx;
	background: #fff;
	color: #ef4444;
	border: 1rpx solid #ef4444;
	border-radius: 40rpx;
	font-size: 30rpx;
}

/* 店铺风格切换 */
.style-switch-section {
	background: #fff;
	border-radius: 20rpx;
	margin: 20rpx 24rpx;
	padding: 24rpx;
}

.style-switch-list {
	display: flex;
	gap: 24rpx;
	padding: 10rpx 0;
}

.style-switch-item {
	flex: 1;
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 28rpx 20rpx;
	border-radius: 16rpx;
	border: 2rpx solid #e8e8e8;
	background: #fafafa;
	position: relative;
	transition: all 0.2s;

	&.active {
		border-color: #3576f5;
		background: #f0f5ff;
	}
}

.style-icon {
	width: 80rpx;
	height: 80rpx;
	margin-bottom: 16rpx;
}

.style-name {
	font-size: 28rpx;
	color: #333;
	font-weight: 500;
}

.style-check {
	position: absolute;
	top: 10rpx;
	right: 10rpx;
	width: 36rpx;
	height: 36rpx;
	border-radius: 50%;
	background: #3576f5;
	display: flex;
	align-items: center;
	justify-content: center;
}

/* 会员到期提醒弹窗 */
.expire-reminder-mask {
	position: fixed;
	top: 0;
	left: 0;
	right: 0;
	bottom: 0;
	background-color: rgba(0, 0, 0, 0.5);
	display: flex;
	align-items: center;
	justify-content: center;
	z-index: 9999;
}

.expire-reminder-content {
	background-color: #fff;
	border-radius: 24rpx;
	width: 580rpx;
	overflow: hidden;
}

.expire-reminder-header {
	background: linear-gradient(135deg, #f6d365, #fda085);
	padding: 30rpx;
	text-align: center;
}

.expire-reminder-title {
	font-size: 34rpx;
	font-weight: bold;
	color: #fff;
}

.expire-reminder-body {
	padding: 40rpx 30rpx;
	display: flex;
	flex-direction: column;
	align-items: center;
}

.expire-reminder-icon {
	width: 100rpx;
	height: 100rpx;
	margin-bottom: 20rpx;
}

.expire-reminder-text {
	font-size: 28rpx;
	color: #666;
	text-align: center;
	line-height: 1.6;
}

.expire-reminder-footer {
	display: flex;
	padding: 0 30rpx 20rpx;
	gap: 20rpx;
}

.expire-reminder-btn {
	flex: 1;
	height: 80rpx;
	line-height: 80rpx;
	text-align: center;
	border-radius: 40rpx;
	font-size: 30rpx;
}

.expire-reminder-btn-renew {
	background: linear-gradient(135deg, #f6d365, #fda085);
	color: #fff;
	font-weight: bold;
}

.expire-reminder-btn-close {
	background: #f5f5f5;
	color: #999;
}

.expire-reminder-no-more {
	text-align: center;
	padding: 10rpx 0 30rpx;
	font-size: 24rpx;
	color: #ccc;
}
</style>
