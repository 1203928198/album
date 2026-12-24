<template>
	<u-popup v-model="show" mode="bottom" :border-radius="24" :safe-area-inset-bottom="true">
		<view class="address-selector">
			<!-- 标题栏 -->
			<view class="header">
				<view class="header-placeholder"></view>
				<text class="title">选择收货地址</text>
				<view class="close-btn" @click="close">
					<u-icon name="close" size="20" color="#999"></u-icon>
				</view>
			</view>

			<!-- 地址列表 -->
			<scroll-view scroll-y class="address-list">
				<view
					v-for="address in addressList"
					:key="address.id"
					class="address-item"
					:class="{ 'selected': selectedId === address.id }"
					@click="selectAddress(address)"
				>
					<!-- 左侧单选按钮 -->
					<view class="radio-wrapper">
						<view class="radio-circle" :class="{ 'checked': selectedId === address.id }">
							<u-icon v-if="selectedId === address.id" name="checkmark" size="24" color="#fff"></u-icon>
						</view>
					</view>

					<!-- 地址信息 -->
					<view class="address-info">
						<view class="name-phone">
							<text class="name">{{ address.name }}</text>
							<text class="phone">{{ formatPhone(address.mobile) }}</text>
							<view v-if="address.isDefault" class="default-tag">默认</view>
						</view>
						<view class="address-detail">
							{{ getAddressFullText(address) }}
						</view>
					</view>

					<!-- 右侧编辑按钮 -->
					<view class="edit-btn" @click.stop="editAddress(address)">
						<u-icon name="edit-pen" size="36" color="#999"></u-icon>
					</view>
				</view>

				<!-- 空状态 -->
				<view v-if="addressList.length === 0" class="empty-state">
					<image class="empty-icon" src="/static/empty-address.png" mode="aspectFit"></image>
					<text class="empty-text">还没有收货地址</text>
					<view class="add-btn" @click="goToAddAddress">
						<u-icon name="plus" size="28" color="#fff"></u-icon>
						<text>新增收货地址</text>
					</view>
				</view>
			</scroll-view>

			<!-- 底部按钮 -->
			<view class="footer">
				<view class="btn-manage" @click="goToAddressList">
					<text>管理收货地址</text>
				</view>
				<view class="btn-confirm" :class="{ 'disabled': !selectedId }" @click="confirm">
					确认选择
				</view>
			</view>
		</view>
	</u-popup>
</template>

<script>
export default {
	data() {
		return {
			show: false,
			addressList: [],
			selectedId: null,
			resolve: null,
			reject: null
		};
	},

	methods: {
		/**
		 * 打开地址选择器
		 * @param {Number} currentAddressId - 当前已选地址ID
		 */
		open(currentAddressId = null) {
			return new Promise((resolve, reject) => {
				this.resolve = resolve;
				this.reject = reject;
				this.selectedId = currentAddressId;
				this.show = true;
				this.loadAddressList();
			});
		},

		/**
		 * 加载地址列表
		 */
		async loadAddressList() {
			try {
				// 只加载收货地址(addressType=0)
				const addressList = await this.$store.dispatch('address/getAddressList', { vue: this, addressType: 0 });
				this.addressList = addressList;

				// 如果没有选中地址，默认选中第一个默认地址
				if (!this.selectedId) {
					const defaultAddress = this.addressList.find(addr => addr.isDefault);
					if (defaultAddress) {
						this.selectedId = defaultAddress.id;
					} else if (this.addressList.length > 0) {
						// 没有默认地址则选中第一个
						this.selectedId = this.addressList[0].id;
					}
				}
			} catch (error) {
				console.error('[地址选择] 加载地址失败:', error);
				uni.showToast({
					title: '加载地址失败',
					icon: 'none'
				});
			}
		},

		/**
		 * 格式化手机号（中间4位用*号代替）
		 */
		formatPhone(phone) {
			if (!phone || phone.length !== 11) return phone;
			return phone.replace(/(\d{3})\d{4}(\d{4})/, '$1****$2');
		},

		/**
		 * 获取完整地址文本
		 */
		getAddressFullText(address) {
			if (!address) return '';

			// 优先使用region数组格式
			if (address.region && Array.isArray(address.region)) {
				const regionText = address.region.filter(r => r && r !== '直辖市').join(' ');
				return `${regionText} ${address.address || ''}`.trim();
			}

			// 降级使用province/city/area格式
			const parts = [
				address.province,
				address.city,
				address.area
			].filter(p => p && p !== '直辖市');

			return `${parts.join(' ')} ${address.address || ''}`.trim();
		},

		/**
		 * 选择地址
		 */
		selectAddress(address) {
			this.selectedId = address.id;
		},

		/**
		 * 确认选择
		 */
		confirm() {
			if (!this.selectedId) {
				uni.showToast({
					title: '请选择收货地址',
					icon: 'none'
				});
				return;
			}
			const selectedAddress = this.addressList.find(addr => addr.id === this.selectedId);
			if (selectedAddress) {
				this.resolve(selectedAddress);
				this.close();
			}
		},

		/**
		 * 关闭弹窗
		 */
		close() {
			this.show = false;
			if (this.reject) {
				this.reject(new Error('用户取消选择'));
			}
		},

		/**
		 * 编辑地址
		 */
		editAddress(address) {
			uni.navigateTo({
				url: `/subpages/mine/address/edit-address?id=${address.id}&addressType=0`
			});
		},

		/**
		 * 跳转到收货地址管理列表
		 */
		goToAddressList() {
			uni.navigateTo({
				url: '/subpages/mine/address/address-list?addressType=0'
			});
		},

		/**
		 * 跳转到新增收货地址
		 */
		goToAddAddress() {
			uni.navigateTo({
				url: '/subpages/mine/address/edit-address?addressType=0'
			});
		}
	}
};
</script>

<style lang="scss" scoped>
.address-selector {
	background: #fff;
	border-radius: 24rpx 24rpx 0 0;
	max-height: 80vh;
	display: flex;
	flex-direction: column;
}

.header {
	display: flex;
	justify-content: space-between;
	align-items: center;
	padding: 32rpx 30rpx;
	border-bottom: 1rpx solid #f5f5f5;

	.header-placeholder {
		width: 60rpx;
	}

	.title {
		font-size: 32rpx;
		font-weight: 600;
		color: #333;
	}

	.close-btn {
		width: 60rpx;
		height: 60rpx;
		display: flex;
		justify-content: center;
		align-items: center;
		background: #f5f5f5;
		border-radius: 50%;
	}
}

.address-list {
	flex: 1;
	padding: 20rpx;
	max-height: 60vh;
	overflow-y: auto;
}

.address-item {
	display: flex;
	align-items: flex-start;
	padding: 28rpx 24rpx;
	margin-bottom: 20rpx;
	background: #f8f9fa;
	border-radius: 16rpx;
	border: 2rpx solid transparent;
	transition: all 0.2s ease;

	&.selected {
		background: #f0f7ff;
		border-color: #3576f5;
	}

	&:active {
		transform: scale(0.98);
	}
}

.radio-wrapper {
	padding-top: 4rpx;
	margin-right: 20rpx;
}

.radio-circle {
	width: 44rpx;
	height: 44rpx;
	border: 2rpx solid #ddd;
	border-radius: 50%;
	display: flex;
	justify-content: center;
	align-items: center;
	transition: all 0.2s ease;

	&.checked {
		background: #3576f5;
		border-color: #3576f5;
	}
}

.address-info {
	flex: 1;
	min-width: 0;

	.name-phone {
		display: flex;
		align-items: center;
		flex-wrap: wrap;
		gap: 16rpx;
		margin-bottom: 12rpx;

		.name {
			font-size: 30rpx;
			font-weight: 600;
			color: #333;
		}

		.phone {
			font-size: 28rpx;
			color: #666;
		}

		.default-tag {
			padding: 4rpx 12rpx;
			background: linear-gradient(to right, #ff6b6b, #fc5252);
			color: #fff;
			font-size: 20rpx;
			border-radius: 6rpx;
		}
	}

	.address-detail {
		font-size: 26rpx;
		color: #666;
		line-height: 1.5;
		word-break: break-all;
	}
}

.edit-btn {
	padding: 10rpx;
	margin-left: 16rpx;
}

.empty-state {
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 80rpx 0;

	.empty-icon {
		width: 200rpx;
		height: 200rpx;
		margin-bottom: 24rpx;
		opacity: 0.6;
	}

	.empty-text {
		font-size: 28rpx;
		color: #999;
		margin-bottom: 40rpx;
	}

	.add-btn {
		display: flex;
		align-items: center;
		gap: 8rpx;
		padding: 20rpx 48rpx;
		background: linear-gradient(to right, #3576f5, #5a9cf8);
		color: #fff;
		font-size: 28rpx;
		border-radius: 40rpx;
	}
}

.footer {
	display: flex;
	gap: 24rpx;
	padding: 24rpx 30rpx;
	padding-bottom: calc(24rpx + env(safe-area-inset-bottom));
	border-top: 1rpx solid #f5f5f5;
	background: #fff;
}

.btn-manage {
	display: flex;
	align-items: center;
	justify-content: center;
	flex: 1;
	height: 88rpx;
	background: #f5f5f5;
	color: #333;
	font-size: 30rpx;
	border-radius: 44rpx;

	&:active {
		opacity: 0.8;
	}
}

.btn-confirm {
	flex: 1.5;
	height: 88rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	background: linear-gradient(to right, #3576f5, #5a9cf8);
	color: #fff;
	font-size: 30rpx;
	font-weight: 500;
	border-radius: 44rpx;

	&:active {
		opacity: 0.8;
	}

	&.disabled {
		background: #ccc;
		pointer-events: none;
	}
}
</style>
