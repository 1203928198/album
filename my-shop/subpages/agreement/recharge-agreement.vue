<template>
	<view class="agreement-container" :style="{'paddingTop':statusBarHeight+10+'px'}">
		<view class="header" @click="back">
			<u-icon name="arrow-left" color='#333' size="45"></u-icon>
		</view>

		<view class="content">
			<view class="title">权益充值协议</view>

			<view class="section">
				<text class="section-content">甲方：新疆微微云相册网络科技有限公司</text>
				<text class="section-content">乙方：小程序注册用户（下称"用户"）</text>
			</view>

			<view class="section">
				<text class="section-title">一、协议适用与服务说明</text>
				<text class="section-content">
					1. 本协议为用户在甲方运营的微微云相册小程序内充值、开通会员及使用增值服务的有效约定，用户完成支付即视为已阅读、理解并完全同意本协议全部条款。
				</text>
				<text class="section-content">
					2. 小程序一键分享功能为免费功能，用户无需付费即可使用；自主上传、批量抓图、以图搜图等为增值付费功能，用户需在小程序内支付对应费用开通半年/年度会员后方可使用。
				</text>
				<text class="section-content">
					3. 本软件付费功能或服务包括但不限于上述内容，具体可使用功能以小程序内功能页面实时展示为准，甲方有权根据运营需要调整功能清单并公示，调整后用户继续使用视为接受变更。
				</text>
			</view>

			<view class="section">
				<text class="section-title">二、充值与会员开通</text>
				<text class="section-content">
					1. 用户可通过小程序内指定支付渠道，自主选择半年/年度会员套餐并完成支付，支付成功后会员立即生效，有效期按所选套餐计算。
				</text>
				<text class="section-content">
					2. 会员费用以小程序内展示价格为准，甲方可根据运营调整价格，调整前将在页面公示，公示后新下单用户按新价格执行。
				</text>
				<text class="section-content">
					3. 支付完成后，甲方为用户开通对应会员权益，用户可在小程序"我的-会员中心"查看会员状态及有效期。
				</text>
			</view>

			<view class="section">
				<text class="section-title">三、退款与转让规则</text>
				<text class="section-content">
					1. 本软件会员及付费功能属于线上虚拟软件服务，一经购买/开通，不支持退款、不支持转让、不支持转赠、不支持折现，用户购买前请务必斟酌确认。
				</text>
				<text class="section-content">
					2. 因用户自身原因（如误购、不想使用、账号异常、遗忘密码等）申请退款的，甲方不予受理；因甲方服务重大故障导致无法正常使用的，按甲方官方售后规则处理。
				</text>
				<text class="section-content">
					3. 用户不得将会员账号、付费权益转让、出租、出售给他人，否则甲方有权终止会员服务、封禁账号，且已付费用不予退还。
				</text>
			</view>

			<view class="section">
				<text class="section-title">四、用户义务</text>
				<text class="section-content">
					1. 用户需保证支付账户信息真实有效，自行承担支付过程中的网络、设备、手续费等相关费用。
				</text>
				<text class="section-content">
					2. 用户应妥善保管小程序账号及密码，因账号泄露、被盗用导致的会员权益损失，由用户自行承担。
				</text>
				<text class="section-content">
					3. 用户使用付费功能需遵守国家法律法规及小程序用户协议，不得用于违法违规用途，否则甲方有权终止服务并追究责任。
				</text>
			</view>

			<view class="section">
				<text class="section-title">五、甲方权利与义务</text>
				<text class="section-content">
					1. 甲方按协议约定为用户提供对应会员增值服务，保障服务正常运行（不可抗力及第三方支付故障除外）。
				</text>
				<text class="section-content">
					2. 甲方有权对违规使用会员权益的用户采取限制功能、终止服务、封禁账号等措施，无需退还已付费用。
				</text>
				<text class="section-content">
					3. 甲方负责处理会员服务相关售后咨询，用户可通过小程序内客服通道联系反馈。
				</text>
			</view>

			<view class="section">
				<text class="section-title">六、其他条款</text>
				<text class="section-content">
					1. 本协议自用户支付成功之日起生效，未尽事宜由双方协商解决，协商不成可向甲方所在地人民法院提起诉讼。
				</text>
				<text class="section-content">
					2. 本协议是甲方与用户之间就充值付费服务的完整约定，取代此前口头或书面约定，甲方有权修订本协议并在小程序内公示，公示后生效。
				</text>
			</view>

			<view class="footer">
				<text class="footer-text">新疆微微云相册网络科技有限公司</text>
			</view>
		</view>
	</view>
</template>

<script>
export default {
	data() {
		return {
			statusBarHeight: 0
		}
	},
	mounted() {
		this.calculateNavBarHeight()
	},
	methods: {
		back() {
			uni.navigateBack()
		},
		calculateNavBarHeight() {
			const systemInfo = uni.getSystemInfoSync()
			this.statusBarHeight = systemInfo.statusBarHeight
		}
	}
}
</script>

<style scoped lang="scss">
.agreement-container {
	min-height: 100vh;
	background-color: #fff;
	padding: 0 30rpx 40rpx;
}

.header {
	display: flex;
	align-items: center;
	margin-bottom: 20rpx;
	padding: 10rpx 0;
}

.content {
	padding: 0 10rpx;
}

.title {
	font-size: 44rpx;
	font-weight: bold;
	color: #333;
	text-align: center;
	margin-bottom: 20rpx;
}

.section {
	margin-top: 40rpx;
	display: flex;
	flex-direction: column;
}

.section-title {
	font-size: 32rpx;
	font-weight: bold;
	color: #333;
	margin-bottom: 20rpx;
	line-height: 1.6;
}

.section-content {
	font-size: 28rpx;
	color: #666;
	line-height: 1.8;
	margin-bottom: 15rpx;
	text-align: justify;
}

.footer {
	margin-top: 60rpx;
	padding: 30rpx 0;
	border-top: 1px solid #eee;
	display: flex;
	justify-content: center;
}

.footer-text {
	font-size: 28rpx;
	color: #999;
}
</style>
