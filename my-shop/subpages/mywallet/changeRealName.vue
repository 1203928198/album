<template>
	<view class="change-realname-container">
		
		<view class="form-container">
			<view class="current-info">
				<view class="info-title">当前实名信息</view>
				<view class="info-item">
					<text class="info-label">姓名：</text>
					<text class="info-value">{{ currentRealName }}</text>
				</view>
				<view class="info-item">
					<text class="info-label">身份证号：</text>
					<text class="info-value">{{ currentIdCard }}</text>
				</view>
			</view>
			
			<view class="form-title">新实名信息</view>
			
			<view class="form-item">
				<view class="form-label">姓名</view>
				<input 
					class="form-input" 
					type="text" 
					placeholder="请输入真实姓名" 
					v-model="formData.realName"
					placeholder-class="placeholder"
				/>
			</view>
			
			<view class="form-item">
				<view class="form-label">身份证号</view>
				<input 
					class="form-input" 
					type="text" 
					placeholder="请输入身份证号码" 
					v-model="formData.idCard"
					placeholder-class="placeholder"
				/>
			</view>
			
			<view class="form-item">
				<view class="form-label">手机号</view>
				<input 
					class="form-input" 
					type="number" 
					placeholder="请输入银行预留手机号" 
					v-model="formData.phone"
					placeholder-class="placeholder"
				/>
			</view>
			
			<view class="form-item">
				<view class="form-label">验证码</view>
				<view class="code-input">
					<input 
						class="form-input" 
						type="number" 
						placeholder="请输入验证码" 
						v-model="formData.verifyCode"
						placeholder-class="placeholder"
					/>
					<button 
						class="code-btn" 
						:disabled="isCountingDown"
						@click="getVerifyCode"
					>
						{{ countdownText }}
					</button>
				</view>
			</view>
			
			<view class="tips">
				<u-icon name="info-circle" size="28" color="#FF6A00"></u-icon>
				<text class="tips-text">更换实名认证后，原实名信息将无法使用</text>
			</view>
			
			<button 
				class="submit-btn" 
				:disabled="!canSubmit" 
				@click="submitForm"
			>
				确认更换
			</button>
		</view>
	</view>
</template>

<script>
	export default {
		data() {
			return {
				isCountingDown: false,
				countdown: 60,
				currentRealName: '张三',
				currentIdCard: '410****19901212****',
				formData: {
					realName: '',
					idCard: '',
					phone: '',
					verifyCode: ''
				}
			}
		},
		computed: {
			countdownText() {
				return this.isCountingDown ? `${this.countdown}s后重新获取` : '获取验证码';
			},
			canSubmit() {
				return this.formData.realName && 
				       this.formData.idCard && 
				       this.formData.phone && 
				       this.formData.verifyCode;
			}
		},
		onLoad() {
		},
		methods: {

			// 获取验证码
			getVerifyCode() {
				if (!this.formData.phone) {
					uni.showToast({
						title: '请输入手机号',
						icon: 'none'
					});
					return;
				}
				
				// 模拟发送验证码
				this.isCountingDown = true;
				this.startCountdown();
				
				uni.showToast({
					title: '验证码已发送',
					icon: 'none'
				});
			},
			
			// 倒计时
			startCountdown() {
				const timer = setInterval(() => {
					this.countdown--;
					if (this.countdown <= 0) {
						clearInterval(timer);
						this.isCountingDown = false;
						this.countdown = 60;
					}
				}, 1000);
			},
			
			// 提交表单
			submitForm() {
				// 验证表单
				if (!this.validateForm()) {
					return;
				}
				
				// 模拟提交
				uni.showLoading({
					title: '正在提交...'
				});
				
				setTimeout(() => {
					uni.hideLoading();
					uni.showToast({
						title: '更换成功',
						icon: 'success'
					});
					
					// 返回上一页
					setTimeout(() => {
						uni.navigateBack();
					}, 1500);
				}, 2000);
			},
			
			// 表单验证
			validateForm() {
				if (!/^[\u4e00-\u9fa5]{2,}$/.test(this.formData.realName)) {
					uni.showToast({
						title: '请输入正确的姓名',
						icon: 'none'
					});
					return false;
				}
				
				if (!/(^\d{15}$)|(^\d{18}$)|(^\d{17}(\d|X|x)$)/.test(this.formData.idCard)) {
					uni.showToast({
						title: '请输入正确的身份证号',
						icon: 'none'
					});
					return false;
				}
				
				if (!/^1[3-9]\d{9}$/.test(this.formData.phone)) {
					uni.showToast({
						title: '请输入正确的手机号',
						icon: 'none'
					});
					return false;
				}
				
				if (!/^\d{6}$/.test(this.formData.verifyCode)) {
					uni.showToast({
						title: '请输入6位验证码',
						icon: 'none'
					});
					return false;
				}
				
				return true;
			}
		}
	}
</script>

<style scoped>
	.change-realname-container {
		padding: 0 20rpx;
		background-color: #f5f5f5;
		min-height: calc(100vh - var(--window-top, 0px));
	}


/* 表单样式 */
	.form-container {
		background-color: #fff;
		border-radius: 16rpx;
		padding: 30rpx;
		margin-top: 30rpx;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
	}
	
	.current-info {
		background-color: #f9f9f9;
		border-radius: 12rpx;
		padding: 25rpx;
		margin-bottom: 40rpx;
	}
	
	.info-title {
		font-size: 30rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 20rpx;
	}
	
	.info-item {
		font-size: 28rpx;
		color: #666;
		margin-bottom: 15rpx;
	}
	
	.info-label {
		color: #999;
	}
	
	.form-title {
		font-size: 32rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 30rpx;
	}
	
	.form-item {
		margin-bottom: 40rpx;
	}
	
	.form-label {
		font-size: 28rpx;
		color: #666;
		margin-bottom: 20rpx;
	}
	
	.form-input {
		height: 80rpx;
		line-height: 80rpx;
		border-bottom: 1rpx solid #eee;
		font-size: 32rpx;
		padding: 0 10rpx;
	}
	
	.placeholder {
		color: #ccc;
	}
	
	.code-input {
		display: flex;
		align-items: center;
		border-bottom: 1rpx solid #eee;
	}
	
	.code-input .form-input {
		flex: 1;
		border-bottom: none;
	}
	
	.code-btn {
		width: 200rpx;
		height: 60rpx;
		line-height: 60rpx;
		font-size: 26rpx;
		color: #3a7bd5;
		background-color: #f5f5f5;
		border-radius: 30rpx;
		margin-left: 20rpx;
	}
	
	.code-btn[disabled] {
		color: #999;
	}
	
	.tips {
		display: flex;
		align-items: center;
		margin: 40rpx 0;
		padding: 20rpx;
		background-color: #FFF9E6;
		border-radius: 8rpx;
	}
	
	.tips-text {
		font-size: 26rpx;
		color: #FF6A00;
		margin-left: 10rpx;
	}
	
	.submit-btn {
		height: 90rpx;
		line-height: 90rpx;
		background-color: #3a7bd5;
		color: #fff;
		font-size: 34rpx;
		border-radius: 45rpx;
	}
	
	.submit-btn[disabled] {
		background-color: #ccc;
	}
</style>