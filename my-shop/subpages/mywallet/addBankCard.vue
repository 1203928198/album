<template>
	<view class="add-card-container">

		<view class="form-container">
			<view class="form-item">
				<view class="form-label">持卡人</view>
				<input class="form-input" type="text" placeholder="请输入持卡人姓名" v-model="formData.holderName"
					placeholder-class="placeholder" />
			</view>

			<view class="form-item">
				<view class="form-label">卡号</view>
				<input class="form-input" type="number" placeholder="请输入银行卡号" v-model="formData.cardNumber"
					placeholder-class="placeholder" />
			</view>

			<view class="form-item">
				<view class="form-label">银行</view>
				<picker class="form-picker" mode="selector" :range="bankList" range-key="name" @change="bankChange">
					<view class="picker-content">
						<text v-if="formData.bankName">{{ formData.bankName }}</text>
						<text v-else class="placeholder">请选择银行</text>
						<u-icon name="arrow-right" size="24" color="#999"></u-icon>
					</view>
				</picker>
			</view>

			<view class="form-item">
				<view class="form-label">卡类型</view>
				<picker class="form-picker" mode="selector" :range="cardTypes" @change="cardTypeChange">
					<view class="picker-content">
						<text v-if="formData.cardType">{{ formData.cardType }}</text>
						<text v-else class="placeholder">请选择卡类型</text>
						<u-icon name="arrow-right" size="24" color="#999"></u-icon>
					</view>
				</picker>
			</view>

			<view class="form-item">
				<view class="form-label">身份证号</view>
				<input class="form-input" type="idcard" placeholder="请输入持卡人身份证号" v-model="formData.idCardNumber"
					placeholder-class="placeholder" />
			</view>

			<view class="form-item">
				<view class="form-label">手机号</view>
				<input class="form-input" type="number" placeholder="请输入银行预留手机号" v-model="formData.phoneNumber"
					placeholder-class="placeholder" />
			</view>

			<view class="form-item">
				<view class="form-label">验证码</view>
				<view class="code-input">
					<input class="form-input" type="number" placeholder="请输入验证码" v-model="formData.verifyCode"
						placeholder-class="placeholder" />
					<button class="code-btn" :disabled="isCountingDown" @click="getVerifyCode">
						{{ countdownText }}
					</button>
				</view>
			</view>

			<view class="agreement">
				<checkbox-group @change="agreementChange">
					<label>
						<checkbox :checked="formData.agreed" color="#3a7bd5" />
						<text class="agreement-text"> 我已阅读并同意<text class="agreement-text1"
								@click="serviceBankCard">《银行卡绑定协议》</text></text>

					</label>
				</checkbox-group>
			</view>

			<button class="submit-btn" :disabled="!canSubmit" @click="submitForm">
				确认绑定
			</button>
		</view>
	</view>
</template>

<script>
	import { invalidateBankCardsPrefetch } from '@/utils/bankCardPrefetch.js';
	export default {
		data() {
			return {
				isCountingDown: false,
				countdown: 60,
				formData: {
					holderName: '',
					cardNumber: '',
					bankName: '',
					bankCode: '',
					cardType: '',
					idCardNumber: '',
					phoneNumber: '',
					verifyCode: '',
					agreed: false
				},
				bankList: [{
						name: '工商银行',
						code: 'ICBC'
					},
					{
						name: '建设银行',
						code: 'CCB'
					},
					{
						name: '中国银行',
						code: 'BOC'
					},
					{
						name: '农业银行',
						code: 'ABC'
					},
					{
						name: '招商银行',
						code: 'CMB'
					},
					{
						name: '交通银行',
						code: 'BOCOM'
					}
				],
				cardTypes: ['储蓄卡', '信用卡']
			}
		},
		computed: {
			countdownText() {
				return this.isCountingDown ? `${this.countdown}s后重新获取` : '获取验证码';
			},
			canSubmit() {
				return this.formData.holderName &&
					this.formData.cardNumber &&
					this.formData.bankName &&
					this.formData.cardType &&
					this.formData.idCardNumber &&
					this.formData.phoneNumber &&
					this.formData.verifyCode &&
					this.formData.agreed;
			}
		},
		onLoad() {
		},
		methods: {
			// 银行卡协议
			serviceBankCard() {
				uni.navigateTo({
					url: '/subpages/mywallet/serviceAgreement'
				});
			},

			// 选择银行
			bankChange(e) {
				const index = e.detail.value;
				this.formData.bankName = this.bankList[index].name;
				this.formData.bankCode = this.bankList[index].code;
			},

			// 选择卡类型
			cardTypeChange(e) {
				const index = e.detail.value;
				this.formData.cardType = this.cardTypes[index];
			},

			// 获取验证码
			async getVerifyCode() {
				if (!this.formData.phoneNumber) {
					uni.showToast({
						title: '请输入手机号',
						icon: 'none'
					});
					return;
				}

				// 验证手机号格式
				if (!/^1[3-9]\d{9}$/.test(this.formData.phoneNumber)) {
					uni.showToast({
						title: '请输入正确的手机号',
						icon: 'none'
					});
					return;
				}

				try {
					const res = await this.$post('/wallet/bankcard/sendSms', {
						phoneNumber: this.formData.phoneNumber
					});

					if (res.code === 200) {
						// 开始倒计时
						this.isCountingDown = true;
						this.startCountdown();

						uni.showToast({
							title: '验证码已发送',
							icon: 'none'
						});
					} else {
						uni.showToast({
							title: res.message || '发送失败',
							icon: 'none'
						});
					}
				} catch (error) {
					console.error('发送验证码失败:', error);
					uni.showToast({
						title: '发送失败，请重试',
						icon: 'none'
					});
				}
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

			// 协议勾选
			agreementChange(e) {
				this.formData.agreed = e.detail.value.length > 0;
			},

			// 提交表单
			async submitForm() {
				// 验证表单
				if (!this.validateForm()) {
					return;
				}

				uni.showLoading({
					title: '正在绑定...'
				});

				try {
					// 构建请求数据
					const requestData = {
						holderName: this.formData.holderName,
						cardNumber: this.formData.cardNumber,
						bankName: this.formData.bankName,
						bankCode: this.formData.bankCode,
						cardType: this.formData.cardType === '储蓄卡' ? 1 : 2,
						idCardNumber: this.formData.idCardNumber,
						phoneNumber: this.formData.phoneNumber,
						smsCode: this.formData.verifyCode
					};

					const res = await this.$post('/wallet/bankcard', requestData);

					uni.hideLoading();

					if (res.code === 200) {
						invalidateBankCardsPrefetch();
						uni.showToast({
							title: '绑定成功',
							icon: 'success'
						});

						// 返回上一页，会触发bankCardList页面的onShow刷新
						setTimeout(() => {
							uni.navigateBack();
						}, 1500);
					} else {
						uni.showToast({
							title: res.message || '绑定失败',
							icon: 'none'
						});
					}
				} catch (error) {
					uni.hideLoading();
					console.error('绑定银行卡失败:', error);
					uni.showToast({
						title: '绑定失败，请重试',
						icon: 'none'
					});
				}
			},

			// 表单验证
			validateForm() {
				if (!/^[\u4e00-\u9fa5]{2,}$/.test(this.formData.holderName)) {
					uni.showToast({
						title: '请输入正确的持卡人姓名',
						icon: 'none'
					});
					return false;
				}

				if (!/^\d{16,19}$/.test(this.formData.cardNumber)) {
					uni.showToast({
						title: '请输入正确的银行卡号',
						icon: 'none'
					});
					return false;
				}

				if (!/^1[3-9]\d{9}$/.test(this.formData.phoneNumber)) {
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
	.add-card-container {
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

	.form-picker {
		height: 80rpx;
		line-height: 80rpx;
		border-bottom: 1rpx solid #eee;
	}

	.picker-content {
		display: flex;
		justify-content: space-between;
		align-items: center;
		height: 100%;
		font-size: 32rpx;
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

	.agreement {
		margin: 50rpx 0 40rpx;
		display: flex;
		align-items: center;
	}

	.agreement-text {
		font-size: 26rpx;
		color: #666;
		margin-left: 10rpx;
	}

	.agreement-text1 {
		color: #3a7bd5;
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
