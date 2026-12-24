<template>
	<view class="edit-address">
		<view class="form-card">
		<uni-forms ref="form" :model="formData" :rules="rules">
			<uni-forms-item label="收货人" name="name">
				<input v-model="formData.name" placeholder="请输入收货人姓名" />
			</uni-forms-item>

			<uni-forms-item label="手机号码" name="mobile">
				<input v-model="formData.mobile" placeholder="请输入手机号码" />
			</uni-forms-item>

			<uni-forms-item label="所在地区" name="region">
				<picker mode="region" @change="onRegionChange" :value="formData.region">
					<view class="picker">
						{{ formData.regionText || '请选择省市区' }}
					</view>
				</picker>
			</uni-forms-item>

			<uni-forms-item label="详细地址" name="address">
				<textarea v-model="formData.address" placeholder="街道、楼牌号等" auto-height />
			</uni-forms-item>

			<uni-forms-item label="邮政编码" name="postalCode">
				<input v-model="formData.postalCode" placeholder="请输入邮政编码(可选)" type="number" />
			</uni-forms-item>

			<view class="default-switch">
				<text>设为默认地址</text>
				<switch :checked="formData.isDefault" @change="onDefaultChange" />
			</view>
		</uni-forms>
		</view>

		<view class="save-btn">
			<button type="primary" @click="submitForm">保存地址</button>
		</view>
	</view>
</template>

<script>
	import {
		mapActions
	} from 'vuex'

	export default {
		data() {
			return {
				addressType: 0, // 默认为收货地址
				formData: {
					id: '',
					name: '',
					mobile: '',
					region: [],
					regionText: '',
					address: '',
					postalCode: '',
					isDefault: false
				},
				rules: {
					name: {
						rules: [{
								required: true,
								errorMessage: '请输入收货人姓名'
							},
							{
								minLength: 2,
								maxLength: 10,
								errorMessage: '姓名长度在2-10个字符之间'
							}
						]
					},
					mobile: {
						rules: [{
								required: true,
								errorMessage: '请输入手机号码'
							},
							{
								validateFunction: function(rule, value, data, callback) {
									if (typeof value !== 'string' || !/^\d+$/.test(value)) {
										callback('手机号必须为纯数字');
										return;
									}
									if (!/^1[3-9]\d{9}$/.test(value)) {
										callback('请输入正确的11位手机号码');
										return;
									}
									callback();
								}
							}
						]
					},
					region: {
						rules: [{
							required: true,
							errorMessage: '请选择所在地区'
						}]
					},
					address: {
						rules: [{
								required: true,
								errorMessage: '请输入详细地址'
							},
							{
								minLength: 5,
								errorMessage: '详细地址至少5个字符'
							}
						]
					}
				}
			}
		},
		onLoad(options) {
			if (options.addressType !== undefined) {
				this.addressType = parseInt(options.addressType);
			}
			if (options.id) {
				this.loadAddressData(options.id)
			}
		},
		methods: {
			...mapActions('address', ['addAddress', 'updateAddress', 'getAddressList']),

			async loadAddressData(id) {
				uni.showLoading({
					title: '加载中...'
				})
				try {
					await this.getAddressList({ vue: this, addressType: this.addressType })
					const address = this.$store.state.address.addressList.find(item => item.id == id)
					if (address) {
						this.formData = {
							id: address.id,
							name: address.name,
							mobile: address.mobile,
							region: address.region,
							regionText: address.region.join(''),
							address: address.address,
							postalCode: address.postalCode || '',
							isDefault: address.isDefault
						}
					}
				} catch (e) {
					uni.showToast({
						title: '加载失败',
						icon: 'none'
					})
				} finally {
					uni.hideLoading()
				}
			},

			onRegionChange(e) {
				this.formData.region = e.detail.value
				this.formData.regionText = e.detail.value.join('')
			},

			onDefaultChange(e) {
				this.formData.isDefault = e.detail.value
			},

			async submitForm() {
				try {
					await this.$refs.form.validate()
					// 手动验证手机号
					const mobile = String(this.formData.mobile || '').trim();
					if (!/^1[3-9]\d{9}$/.test(mobile)) {
						uni.showToast({
							title: '请输入正确的手机号码',
							icon: 'none'
						});
						return;
					}
					uni.showLoading({
						title: '保存中...'
					})

					const addressData = {
						...this.formData,
						addressType: this.addressType
					}

					// ✅ 修复：正确传递参数格式 {address, context}
					if (this.formData.id) {
						await this.updateAddress({
							address: addressData,
							context: this
						})
					} else {
						await this.addAddress({
							address: addressData,
							context: this
						})
					}

					uni.showToast({
						title: '保存成功'
					})
					setTimeout(() => {
						uni.navigateBack()
					}, 1500)
				} catch (e) {
					if (e !== 'validate') {
						uni.showToast({
							title: '保存失败',
							icon: 'none'
						})
					}
				} finally {
					uni.hideLoading()
				}
			}
		}
	}
</script>

<style scoped lang="scss">
	.edit-address {
		min-height: 100vh;
		padding: 24rpx 24rpx 180rpx;
		background: #f5f5f5;
		box-sizing: border-box;
	}

	.form-card {
		background: #fff;
		border-radius: 16rpx;
		padding: 8rpx 28rpx 12rpx;
	}

	.default-switch {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 28rpx 0 8rpx;
		font-size: 28rpx;
		color: #333;
	}

	.picker {
		padding: 16rpx 0;
		color: #333;
	}

	.save-btn {
		position: fixed;
		bottom: 0;
		left: 0;
		right: 0;
		padding: 20rpx 30rpx calc(20rpx + env(safe-area-inset-bottom));
		background: #fff;
		box-shadow: 0 -4rpx 16rpx rgba(0, 0, 0, 0.04);
	}

	.save-btn button {
		border-radius: 48rpx;
		background-color: #ff6700;
		border: none;
		height: 88rpx;
		line-height: 88rpx;
		font-size: 32rpx;
	}

	input,
	textarea {
		width: 100%;
		padding: 16rpx 0;
		font-size: 28rpx;
		box-sizing: border-box;
		height: 100%;
	}

	textarea {
		min-height: 120rpx;
	}
</style>
