<template>
	<view class="agreement-container">
		
		<scroll-view scroll-y class="agreement-content">
			<view class="agreement-title">支付服务协议</view>
			<view class="agreement-date">生效日期：2023年1月1日</view>
			
			<view class="agreement-section">
				<view class="section-title">一、协议范围</view>
				<view class="section-content">
					<view class="paragraph">1.1 本协议是用户与平台之间关于使用支付服务所订立的协议。</view>
					<view class="paragraph">1.2 本协议内容包括协议正文及所有平台已经发布的或将来可能发布的各类规则、操作流程。所有规则为本协议不可分割的一部分，与协议正文具有同等法律效力。</view>
				</view>
			</view>
			
			<view class="agreement-section">
				<view class="section-title">二、服务内容</view>
				<view class="section-content">
					<view class="paragraph">2.1 平台向用户提供包括但不限于以下服务：</view>
					<view class="paragraph indent">(1) 账户充值服务；</view>
					<view class="paragraph indent">(2) 提现服务；</view>
					<view class="paragraph indent">(3) 交易支付服务；</view>
					<view class="paragraph indent">(4) 其他相关支付服务。</view>
					<view class="paragraph">2.2 平台有权根据业务发展需要调整服务内容，并将通过适当方式通知用户。</view>
				</view>
			</view>
			
			<view class="agreement-section">
				<view class="section-title">三、用户权利义务</view>
				<view class="section-content">
					<view class="paragraph">3.1 用户应保证提供的所有信息真实、准确、完整，并及时更新。</view>
					<view class="paragraph">3.2 用户不得利用平台服务进行任何违法、违规活动。</view>
					<view class="paragraph">3.3 用户应妥善保管账户信息及密码，因用户保管不善导致的损失由用户自行承担。</view>
				</view>
			</view>
			
			<view class="agreement-section">
				<view class="section-title">四、平台权利义务</view>
				<view class="section-content">
					<view class="paragraph">4.1 平台有权根据法律法规及业务需要制定、修改服务规则。</view>
					<view class="paragraph">4.2 平台有权对用户使用服务的情况进行监督，发现异常交易有权暂停或终止服务。</view>
					<view class="paragraph">4.3 平台应按照约定提供服务，保障支付安全。</view>
				</view>
			</view>
			
			<view class="agreement-section">
				<view class="section-title">五、免责声明</view>
				<view class="section-content">
					<view class="paragraph">5.1 因不可抗力或非平台过错导致的服务中断，平台不承担责任。</view>
					<view class="paragraph">5.2 平台不对用户使用服务的结果承担任何担保责任。</view>
				</view>
			</view>
			
			<view class="agreement-section">
				<view class="section-title">六、协议修改与终止</view>
				<view class="section-content">
					<view class="paragraph">6.1 平台有权根据需要修改本协议，修改后的协议将通过适当方式公布。</view>
					<view class="paragraph">6.2 用户有权随时终止使用平台服务。</view>
					<view class="paragraph">6.3 平台有权在用户违反协议时终止服务。</view>
				</view>
			</view>
			
			<view class="agreement-section">
				<view class="section-title">七、法律适用与争议解决</view>
				<view class="section-content">
					<view class="paragraph">7.1 本协议适用中华人民共和国法律。</view>
					<view class="paragraph">7.2 因本协议引起的争议，双方应协商解决；协商不成的，任何一方可向平台所在地人民法院提起诉讼。</view>
				</view>
			</view>
		</scroll-view>
	</view>
</template>

<script>
export default {}
</script>

<style scoped>
	.agreement-container {
		padding: 0 20rpx;
		background-color: #f5f5f5;
		min-height: calc(100vh - var(--window-top, 0px));
	}


	/* 协议内容 */
	.agreement-content {
		height: calc(100vh - var(--window-top, 0px) - 60rpx);
		box-sizing: border-box;
		background-color: #fff;
		border-radius: 16rpx;
		padding: 40rpx 30rpx;
		margin-top: 30rpx;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
	}
	
	.agreement-title {
		font-size: 36rpx;
		font-weight: bold;
		text-align: center;
		margin-bottom: 15rpx;
	}
	
	.agreement-date {
		font-size: 26rpx;
		color: #999;
		text-align: center;
		margin-bottom: 40rpx;
	}
	
	.agreement-section {
		margin-bottom: 40rpx;
	}
	
	.section-title {
		font-size: 32rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 20rpx;
	}
	
	.section-content {
		font-size: 28rpx;
		color: #666;
		line-height: 1.8;
	}
	
	.paragraph {
		margin-bottom: 15rpx;
	}
	
	.indent {
		text-indent: 40rpx;
	}
</style>