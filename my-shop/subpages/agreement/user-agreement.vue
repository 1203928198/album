<template>
	<view class="agreement-container" :style="{'paddingTop':statusBarHeight+10+'px'}">
		<view class="header" @click="back">
			<u-icon name="arrow-left" color='#333' size="45"></u-icon>
		</view>

		<view class="content">
			<view class="title">用户服务协议</view>
			<view class="update-time">更新日期：2025年1月26日</view>
			<view class="update-time">生效日期：2025年1月26日</view>

			<view class="section">
				<text class="section-title">一、协议的范围</text>
				<text class="section-content">
					1.1 本协议是您与本平台之间关于您使用本平台提供的各项服务所订立的协议。
				</text>
				<text class="section-content">
					1.2 "本平台"是指由本公司运营的移动应用程序及相关服务的统称。
				</text>
				<text class="section-content">
					1.3 "用户"是指使用本平台服务的个人或组织。
				</text>
			</view>

			<view class="section">
				<text class="section-title">二、账号注册与使用</text>
				<text class="section-content">
					2.1 您需要注册一个账号才能使用本平台的完整服务。注册时，您应当提供真实、准确、完整的信息。
				</text>
				<text class="section-content">
					2.2 您应当妥善保管您的账号和密码，因您未妥善保管而导致的任何损失由您自行承担。
				</text>
				<text class="section-content">
					2.3 您不得将账号转让、出借或以其他方式提供给第三方使用。
				</text>
				<text class="section-content">
					2.4 如发现账号被他人非法使用，您应当立即通知本平台。
				</text>
			</view>

			<view class="section">
				<text class="section-title">三、服务内容</text>
				<text class="section-content">
					3.1 本平台提供的服务包括但不限于：商品浏览、购买、支付、物流查询、客服咨询等电商相关服务。
				</text>
				<text class="section-content">
					3.2 本平台有权根据业务发展需要，单方面对服务内容进行调整、升级或终止，并会提前通知用户。
				</text>
				<text class="section-content">
					3.3 本平台将尽力维护服务的正常运行，但不对服务的及时性、安全性、准确性作出保证。
				</text>
			</view>

			<view class="section">
				<text class="section-title">四、用户行为规范</text>
				<text class="section-content">
					4.1 您在使用本平台服务时，应当遵守中华人民共和国相关法律法规。
				</text>
				<text class="section-content">
					4.2 您不得利用本平台从事以下行为：
				</text>
				<text class="section-content indent">
					(1) 发布、传播违法违规信息；
				</text>
				<text class="section-content indent">
					(2) 侵犯他人知识产权、商业秘密等合法权益；
				</text>
				<text class="section-content indent">
					(3) 发布虚假信息，误导、欺诈他人；
				</text>
				<text class="section-content indent">
					(4) 恶意干扰本平台正常运营；
				</text>
				<text class="section-content indent">
					(5) 其他违反法律法规或本协议的行为。
				</text>
			</view>

			<view class="section">
				<text class="section-title">五、交易规则</text>
				<text class="section-content">
					5.1 您在本平台进行交易时，应当遵守本平台制定的交易规则。
				</text>
				<text class="section-content">
					5.2 商品价格、库存等信息以实际下单时为准。
				</text>
				<text class="section-content">
					5.3 订单一经提交，即视为您与卖家达成了购买协议。
				</text>
				<text class="section-content">
					5.4 支付成功后，卖家应当按照约定的时间发货。
				</text>
				<text class="section-content">
					5.5 如对商品或服务有任何问题，您可以通过平台客服进行咨询或投诉。
				</text>
			</view>

			<view class="section">
				<text class="section-title">六、知识产权</text>
				<text class="section-content">
					6.1 本平台所包含的所有内容（包括但不限于文字、图片、音频、视频、软件、程序、版面设计等）的知识产权均归本平台或相关权利人所有。
				</text>
				<text class="section-content">
					6.2 未经本平台或相关权利人事先书面同意，您不得以任何方式使用本平台的知识产权。
				</text>
			</view>

			<view class="section">
				<text class="section-title">七、隐私保护</text>
				<text class="section-content">
					7.1 本平台重视对用户隐私的保护。关于您的个人信息保护，请参阅《隐私政策》。
				</text>
				<text class="section-content">
					7.2 本平台会采取合理的安全措施保护您的个人信息安全。
				</text>
			</view>

			<view class="section">
				<text class="section-title">八、免责声明</text>
				<text class="section-content">
					8.1 因不可抗力或者其他本平台无法控制的原因使服务中断或终止的，本平台不承担责任。
				</text>
				<text class="section-content">
					8.2 您理解并同意，本平台不对因以下情形导致的任何损害赔偿承担责任：
				</text>
				<text class="section-content indent">
					(1) 用户或第三方的过错；
				</text>
				<text class="section-content indent">
					(2) 不可抗力及其他意外事件；
				</text>
				<text class="section-content indent">
					(3) 第三方原因；
				</text>
				<text class="section-content indent">
					(4) 其他非本平台过错、本平台无法控制或合理预见的情形。
				</text>
			</view>

			<view class="section">
				<text class="section-title">九、协议的变更</text>
				<text class="section-content">
					9.1 本平台有权根据需要不时修改本协议，修改后的协议将在本平台公布，并自公布之日起生效。
				</text>
				<text class="section-content">
					9.2 如果您不同意修改后的协议，您应当立即停止使用本平台服务。
				</text>
				<text class="section-content">
					9.3 您继续使用本平台服务，即视为您接受修改后的协议。
				</text>
			</view>

			<view class="section">
				<text class="section-title">十、法律适用与争议解决</text>
				<text class="section-content">
					10.1 本协议的订立、执行和解释及争议的解决均应适用中华人民共和国法律。
				</text>
				<text class="section-content">
					10.2 如双方就本协议内容或其执行发生任何争议，双方应尽量友好协商解决；协商不成时，任何一方均可向本平台所在地人民法院提起诉讼。
				</text>
			</view>

			<view class="section">
				<text class="section-title">十一、其他</text>
				<text class="section-content">
					11.1 本协议的标题仅为方便阅读而设，不影响本协议任何条款的含义或解释。
				</text>
				<text class="section-content">
					11.2 本协议的任何条款无论因何种原因无效或不具可执行性，其余条款仍有效，对双方具有约束力。
				</text>
				<text class="section-content">
					11.3 如您对本协议有任何疑问，请联系本平台客服。
				</text>
			</view>

			<view class="footer">
				<text class="footer-text">感谢您使用本平台服务！</text>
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

.update-time {
	font-size: 24rpx;
	color: #999;
	text-align: center;
	margin-bottom: 10rpx;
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

.section-content.indent {
	padding-left: 40rpx;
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
