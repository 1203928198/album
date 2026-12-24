<template>
	<view class="privacy-container" :style="{'paddingTop':statusBarHeight+10+'px'}">
		<view class="header" @click="back">
			<u-icon name="arrow-left" color='#333' size="45"></u-icon>
		</view>

		<view class="content">
			<view class="title">微微云相册隐私政策</view>
			<view class="update-time">版本日期：2026年5月25日</view>
			<view class="update-time">生效日期：2026年5月25日</view>

			<view class="intro">
				<text class="intro-text">
					本平台非常重视用户的隐私和个人信息保护。本隐私政策旨在向您说明，在使用我们的服务时，我们如何收集、使用、存储和保护您的个人信息，以及您所享有的相关权利。
				</text>
				<text class="intro-text">
					请您在使用我们的服务前，仔细阅读并充分理解本隐私政策。如果您不同意本隐私政策的任何内容，您应立即停止使用我们的服务。
				</text>
			</view>

			<view class="section">
				<text class="section-title">一、运营者基本信息</text>
				<text class="section-content">
					微微云相册（以下简称“本应用”）由新疆微微云相册网络科技有限公司（以下简称“我们”）开发并运营。我们深知个人信息对您的重要性，并致力于保护您的隐私安全。
				</text>
				<text class="section-content indent">
					<text class="overstriking">•公司名称：</text>新疆微微云相册网络科技有限公司
				</text>
				<text class="section-content indent">
				    <text class="overstriking">•注册地址：</text>新疆乌鲁木齐经济技术开发区（头屯河区）大别山街16号办公楼一层E-274室
				</text>
				<text class="section-content indent">
				    <text class="overstriking">•个人信息保护负责人：</text>杨先生
				</text>
				<text class="section-content indent">
				    <text class="overstriking">•联系电话：</text>13139668973
				</text>
				<text class="section-content indent">
				    <text class="overstriking">•联系邮箱：</text>3550416376@qq.com
				</text>
			
			</view>

			<view class="section">
				<text class="section-title">二、我们如何收集和使用您的个人信息</text>
				<text class="section-content">
					根据法律规定，我们仅处理实现本应用功能所必要的信息：				
				</text>
				<text class="section-subtitle">1.微信昵称、头像</text>
				<text class="section-content indent">
				    <text class="overstriking">1.1.用途：</text>为了注册、登录本应用，我们需要在获取您的明示同意后收集您的用户信息。
				</text>
				<text class="section-subtitle">2.手机号</text>
				<text class="section-content indent">
				    <text class="overstriking">2.1.用途：</text>通过手机号验证码来确保用户信息的完善及账号安全，我们需要在获取您的明示同意后收集您的手机号码。
				</text>
				
				<text class="section-subtitle">3.摄像头权限</text>
				<text class="section-content indent">
				    <text class="overstriking">3.1.用途：</text>用于拍摄或上传素材照片、商品图片，帮助您快速添加、编辑并发布内容，实现图片素材的上传与管理。
				</text>
				
				<text class="section-subtitle">4.相册（仅写入）权限</text>
				<text class="section-content indent">
				    <text class="overstriking">4.1.用途：</text>为方便您将本应用内的图片内容保存到本地相册，我们使用「相册(仅写入)」权限。该权限仅用于写入保存操作，不会读取或收集您手机相册内的其他内容。
				</text>
				
				<text class="section-subtitle">5.麦克风权限</text>
				<text class="section-content indent">
				    <text class="overstriking">5.1.用途：</text>用于语音搜索、语音备注或语音录制，帮助您更便捷地查找和管理相册素材。
				</text>
				
				<text class="section-subtitle">6.地址信息</text>
				<text class="section-content indent">
				    <text class="overstriking">6.1.用途：</text>用于快速导入您的收货地址，方便在相关商品或服务场景下完成收货信息填写。
				</text>
				
				<text class="section-subtitle">7.选中的照片或视频信息</text>
				<text class="section-content indent">
				    <text class="overstriking">7.1.用途：</text>用于上传商品图片、素材内容，帮助您发布并管理素材详情图与视频。
				</text>
			</view>

			<view class="section">
				<text class="section-title">三、第三方SDK信息共享</text>
				<text class="section-content">
					为实现特定功能，本应用可能会接入由第三方提供的插件/SDK。第三方SDK的个人信息处理规则，请以其公示的官方说明为准。本应用接入的第三方SDK信息如下：			
				</text>
				
				<text><text class="section-subtitle">•SDK名称：</text>APP支付客户端SDK</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK提供方名称：</text>支付宝(杭州)信息技术有限公司
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦用途说明：</text>用于处理用户在本应用内的商品购买支付功能。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦收集个人信息类型：</text>设备标识信息（如IMEI、IMSI、Android ID）、位置信息、网络信息。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK隐私政策链接：</text>https://opendocs.alipay.com/open/54/01g6qm#%E6%94%AF%E4%BB%98%E5%AE%9D%E2%80%94%E2%80%94%E7%A7%BB%E5%8A%A8%E6%94%AF%E4%BB%98%20SDK%20%E9%9A%90%E7%A7%81%E6%94%BF%E7%AD%96
				</text>
				
				<text><text class="section-subtitle">•SDK名称：</text>微信OpenSDK Android</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK提供方名称：</text>深圳市腾讯计算机系统有限公司
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦用途说明：</text>用于微信登录、分享内容至微信好友及朋友圈。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦收集个人信息类型：</text>设备标识信息（如IMEI、IMSI、Android ID）、网络信息。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK隐私政策链接：</text>https://support.weixin.qq.com/cgi-bin/mmsupportacctnodeweb-bin/pages/RYiYJkLOrQwu0nb8
				</text>
				
				<text><text class="section-subtitle">•SDK名称：</text>移动智能终端补充设备标识体系一调用SDK</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK提供方名称：</text>中国信息通信研究院
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦用途说明：</text>用于获取设备唯一标识（OAID），实现广告追踪与用户行为分析。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦收集个人信息类型：</text>设备标识信息（如IMEI、IMSI、Android ID）。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK隐私政策链接：</text>https://www.msa-alliance.cn/col.jsp?id=122
				</text>
				
				<text><text class="section-subtitle">•SDK名称：</text>腾讯浏览服务X5网页引擎</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK提供方名称：</text>深圳市腾讯计算机系统有限公司
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦用途说明：</text>用于优化网页浏览体验，提升页面加载速度。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦收集个人信息类型：</text>设备标识信息（如IMEI、IMSI、Android ID）、网络信息。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK隐私政策链接：</text>https://rule.tencent.com/rule/preview/1c4e2b4b-d0f6-4a75-a5c6-1cfce00a390d
				</text>
				
				<text><text class="section-subtitle">•SDK名称：</text>微信支付SDK</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK提供方名称：</text>深圳市腾讯计算机系统有限公司
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦用途说明：</text>用于处理用户在本应用内的商品支付及佣金提现（零钱提现）功能。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦收集个人信息类型：</text>设备标识信息（IMEI/IDFA/Android ID/IDFV/OpenUDID/GUID/SIM卡IMSI/ICCID）、位置信息、网络信息。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK隐私政策链接：</text>https://support.weixin.qq.com/cgi-bin/mmsupportacctnodeweb-bin/pages/RYiYJkLOrQwu0nb8
				</text>
				
				<text><text class="section-subtitle">•SDK名称：</text>腾讯云短信SDK</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK提供方名称：</text>腾讯云计算（北京）有限责任公司
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦用途说明：</text>用于向用户发送注册及登录所需的手机验证码短信。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦收集个人信息类型：</text>手机号码、网络状态信息、设备信息（用于风控安全验证）。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK隐私政策链接：</text>https://cloud.tencent.com/document/product/382/18097
				</text>
				
				<text><text class="section-subtitle">•SDK名称：</text>汇付天下支付SDK</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK提供方名称：</text>汇付天下有限公司
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦用途说明：</text>用于处理用户在平台内的资金结算、商品购买支付及商户/用户提现业务。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦收集个人信息类型：</text>银行卡号、身份证号、姓名、手机号码、面部识别信息（如需人脸核身）、设备信息。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">◦SDK隐私政策链接：</text>https://www.huifu.com/
				</text>
			</view>

			<view class="section">
				<text class="section-title">四、您的权利</text>
				<text class="section-content indent">
				    <text class="overstriking">•查阅与更正：</text>您可以通过本应用内的“设置”或“个人中心”页面查阅和更正您的个人信息。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">•注销账号：</text>您可以在本应用“设置”页面申请注销账号。注销后，我们将停止为您提供服务并删除您的个人信息。
				</text>
				<text class="section-content indent">
				    <text class="overstriking">•撤回同意：</text>您可以通过设备系统的“应用权限”设置，关闭摄像头、麦克风、相册等权限，撤回您的授权。
				</text>
			</view>

			<view class="section">
				<text class="section-title">五、未成年人保护</text>
				<text class="section-content">
					我们非常重视对未成年人个人信息的保护。若您是14周岁以下的未成年人，在使用本应用前，应事先取得您的家长或法定监护人的同意。
				</text>
			</view>

			<view class="section">
				<text class="section-title">六、政策更新与联系我们</text>
				<text class="section-content">
					我们可能会适时对本隐私政策进行修订。当条款发生重大变更时，我们会在应用内通过弹窗形式向您展示变更后的内容。
				</text>
				<text class="section-content">
					如您对本政策有任何疑问，可通过本政策第一条提供的联系方式与我们联系。
				</text>
			</view>

			<view class="footer">
				<text class="footer-text">感谢您对我们的信任！</text>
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
.privacy-container {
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

.intro {
	margin-top: 30rpx;
	padding: 20rpx;
	background-color: #f7f8fa;
	border-radius: 8rpx;
	display: flex;
	flex-direction: column;
	gap: 15rpx;
}

.intro-text {
	font-size: 26rpx;
	color: #666;
	line-height: 1.8;
	text-align: justify;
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

.section-subtitle {
	font-size: 30rpx;
	font-weight: 600;
	color: #333;
	margin-top: 20rpx;
	margin-bottom: 15rpx;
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
	word-break: break-all;      /* 允许在任意字符间断行 */
}

.section-content.indent2 {
	padding-left: 80rpx;
}

.overstriking{
	font-weight: bold;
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
