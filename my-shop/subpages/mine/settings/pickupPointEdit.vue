<template>
	<view class="pickup-point-edit">
		<view class="form-section">
			<text class="section-label">提货点名称</text>
			<view class="input-row">
				<input class="form-input" v-model="form.name" placeholder="请输入提货点名称" />
			</view>
		</view>
		<view class="form-section">
			<text class="section-label">仓库名称</text>
			<view class="input-row">
				<input class="form-input" v-model="form.warehouseName" placeholder="默认与提货点名称相同" />
			</view>
		</view>
		<view class="form-section">
			<text class="section-label">联系人昵称</text>
			<view class="input-row">
				<input class="form-input" v-model="form.contactNickname" placeholder="选填，便于买家联系" />
			</view>
		</view>
		<view class="form-section">
			<text class="section-label">核销码</text>
			<view class="input-row input-row--readonly">
				<input class="form-input" :value="form.verifyCode || '保存后自动生成'" disabled />
			</view>
			<text class="field-tip">由系统自动生成，不可手动编辑</text>
		</view>
		<view class="form-section">
			<text class="section-label">联系电话</text>
			<view class="input-row">
				<input class="form-input" type="number" v-model="form.phone" placeholder="请输入联系电话" />
			</view>
		</view>
		<view class="form-section">
			<text class="section-label">所在区域</text>
			<picker mode="region" :value="region" @change="onRegionChange">
				<view class="picker-value-row" :class="{ 'is-placeholder': !region.length }">
					<text class="picker-value-text">{{ region.length ? region.join(' ') : '请选择省/市/区' }}</text>
					<u-icon name="arrow-down" size="24" color="#999"></u-icon>
				</view>
			</picker>
		</view>
		<view class="form-section form-section--textarea">
			<text class="section-label">详细地址</text>
			<textarea class="form-textarea" v-model="form.address" placeholder="请输入详细地址"></textarea>
			<text v-if="fullAddressPreview" class="field-tip">完整地址：{{ fullAddressPreview }}</text>
		</view>
		<view class="form-section form-section--link" @click="chooseLocation">
			<view class="section-row">
				<text class="section-label">地图定位</text>
				<text class="section-value" v-if="form.latitude && form.longitude">已定位</text>
				<text class="section-placeholder" v-else>点击选择位置（用于买家导航）</text>
				<text class="arrow">›</text>
			</view>
		</view>
		<view class="form-section business-hours-row">
			<text class="section-label">营业时间</text>
			<picker mode="time" :value="businessStart" @change="e => businessStart = e.detail.value">
				<view class="time-picker" :class="{ 'is-placeholder': !businessStart }">{{ businessStart || '开始' }}</view>
			</picker>
			<text class="time-sep">至</text>
			<picker mode="time" :value="businessEnd" @change="e => businessEnd = e.detail.value">
				<view class="time-picker" :class="{ 'is-placeholder': !businessEnd }">{{ businessEnd || '结束' }}</view>
			</picker>
		</view>
		<view class="form-section form-section--textarea">
			<text class="section-label">补充说明</text>
			<textarea class="form-textarea" v-model="form.remark" maxlength="200" placeholder="如：请从侧门进入、电梯到3楼等"></textarea>
			<text class="field-tip">买家下单选自提时可见，建议填写找点提示</text>
		</view>
		<view class="form-section">
			<text class="section-label">提货点图片</text>
			<view class="image-row">
				<view v-if="form.imageUrl" class="image-preview-wrap">
					<image class="image-preview" :src="form.imageUrl" mode="aspectFill"></image>
					<view class="image-remove" @click.stop="form.imageUrl = ''">×</view>
				</view>
				<view v-else class="image-upload" @click="chooseImage">
					<u-icon name="plus" size="36" color="#999"></u-icon>
					<text class="image-upload-text">上传</text>
				</view>
			</view>
		</view>
		<view class="form-section">
			<view class="toggle-row">
				<view class="toggle-info">
					<text class="toggle-label">设为默认提货点</text>
					<text class="toggle-desc">有多个提货点时，买家默认选中此项</text>
				</view>
				<switch :checked="form.isDefault === 1" color="#3576f5" @change="e => form.isDefault = e.detail.value ? 1 : 0" />
			</view>
		</view>

		<view class="footer">
			<view class="save-btn" @click="save">
				<text class="save-text">保存</text>
			</view>
		</view>
	</view>
</template>

<script>
	import { getPickupPoint, createPickupPoint, updatePickupPoint } from '@/api/deliveryTemplate.js';
	import { uploadUrl } from '@/utils/BaseUrl';

	export default {
		data() {
			return {
				id: null,
				region: [],
				businessStart: '00:00',
				businessEnd: '23:59',
				form: {
					name: '',
					warehouseName: '',
					contactNickname: '',
					verifyCode: '',
					phone: '',
					province: '',
					city: '',
					area: '',
					address: '',
					latitude: null,
					longitude: null,
					businessHours: '',
					remark: '',
					imageUrl: '',
					isDefault: 0
				}
			};
		},
		computed: {
			fullAddressPreview() {
				const parts = [this.form.province, this.form.city, this.form.area, this.form.address].filter(Boolean);
				return parts.join(' ');
			}
		},
		onLoad(options) {
			if (options && options.id) {
				this.id = options.id;
				this.loadDetail(this.id);
			}
		},
		methods: {
			async loadDetail(id) {
				uni.showLoading({ title: '加载中...' });
				try {
					const result = await getPickupPoint(id);
					const p = result && result.success ? result.data : null;
					if (p) {
						this.form = {
							name: p.name || '',
							warehouseName: p.warehouseName || '',
							contactNickname: p.contactNickname || '',
							verifyCode: p.verifyCode || '',
							phone: p.phone || '',
							province: p.province || '',
							city: p.city || '',
							area: p.area || '',
							address: p.address || '',
							latitude: p.latitude != null ? Number(p.latitude) : null,
							longitude: p.longitude != null ? Number(p.longitude) : null,
							businessHours: p.businessHours || '',
							remark: p.remark || '',
							imageUrl: p.imageUrl || '',
							isDefault: p.isDefault == 1 ? 1 : 0
						};
						this.region = [this.form.province, this.form.city, this.form.area].filter(Boolean);
						const hours = p.businessHours || '00:00-23:59';
						const parts = hours.split('-');
						this.businessStart = parts[0] ? parts[0].trim() : '00:00';
						this.businessEnd = parts.length > 1 ? parts[1].trim() : '23:59';
					} else {
						this.$u.toast((result && result.message) || '加载失败');
					}
				} catch (error) {
					console.error('加载提货点失败:', error);
					this.$u.toast('加载失败');
				} finally {
					uni.hideLoading();
				}
			},
			onRegionChange(e) {
				this.region = e.detail.value || [];
				this.form.province = this.region[0] || '';
				this.form.city = this.region[1] || '';
				this.form.area = this.region[2] || '';
			},
			chooseLocation() {
				uni.chooseLocation({
					success: (res) => {
						this.form.latitude = res.latitude;
						this.form.longitude = res.longitude;
						const address = (res.address || '').trim();
						const name = (res.name || '').trim();
						if (address) {
							this.form.address = address;
							this.tryFillRegionFromAddress(address);
						}
						if (name && !this.form.name) {
							this.form.name = name;
						}
					},
					fail: () => {
						this.$u.toast('未选择位置');
					}
				});
			},
			tryFillRegionFromAddress(address) {
				if (this.region.length >= 3) return;
				const match = String(address).match(/^(.+?(?:省|自治区|特别行政区|市))(.+?(?:市|自治州|地区|盟))(.+?(?:区|县|市|旗))?/);
				if (!match) return;
				const province = (match[1] || '').trim();
				const city = (match[2] || '').trim();
				const area = (match[3] || '').trim();
				if (province) this.form.province = province;
				if (city) this.form.city = city;
				if (area) this.form.area = area;
				this.region = [this.form.province, this.form.city, this.form.area].filter(Boolean);
				if (area && this.form.address.startsWith(province + city + area)) {
					this.form.address = this.form.address.slice((province + city + area).length).trim();
				}
			},
			chooseImage() {
				uni.chooseImage({
					count: 1,
					sizeType: ['compressed'],
					success: async (res) => {
						const filePath = res.tempFilePaths && res.tempFilePaths[0];
						if (!filePath) return;
						uni.showLoading({ title: '上传中...' });
						try {
							const uploadRes = await new Promise((resolve, reject) => {
								uni.uploadFile({
									url: uploadUrl + '/local-file/upload/dto',
									filePath,
									name: 'file',
									formData: { path: 'images/pickup' },
									header: { Authorization: uni.getStorageSync('token') || '' },
									success: (r) => {
										try {
											resolve(typeof r.data === 'string' ? JSON.parse(r.data) : r.data);
										} catch (e) {
											reject(e);
										}
									},
									fail: reject
								});
							});
							const url = (uploadRes && uploadRes.data && (uploadRes.data.url || uploadRes.data.accessUrl || uploadRes.data.fileUrl))
								|| (uploadRes && uploadRes.url)
								|| '';
							if (!url) throw new Error('上传失败');
							this.form.imageUrl = url;
						} catch (e) {
							this.$u.toast((e && e.message) || '图片上传失败');
						} finally {
							uni.hideLoading();
						}
					}
				});
			},
			trim() {
				const businessHours = this.businessStart && this.businessEnd
					? `${this.businessStart}-${this.businessEnd}`
					: '00:00-23:59';
				return {
					name: this.form.name.trim(),
					warehouseName: (this.form.warehouseName || this.form.name || '').trim(),
					contactNickname: (this.form.contactNickname || '').trim(),
					phone: this.form.phone.trim(),
					province: this.form.province.trim(),
					city: this.form.city.trim(),
					area: this.form.area.trim(),
					address: this.form.address.trim(),
					latitude: this.form.latitude,
					longitude: this.form.longitude,
					businessHours,
					remark: (this.form.remark || '').trim(),
					imageUrl: (this.form.imageUrl || '').trim(),
					isDefault: this.form.isDefault === 1 ? 1 : 0
				};
			},
			async save() {
				const data = this.trim();
				if (!data.name) {
					this.$u.toast('请输入提货点名称');
					return;
				}
				if (!data.province || !data.city) {
					this.$u.toast('请选择所在区域');
					return;
				}
				if (!data.address) {
					this.$u.toast('请填写详细地址');
					return;
				}
				if (data.phone && !/^[0-9+\-\s]{6,20}$/.test(data.phone)) {
					this.$u.toast('联系电话格式不正确');
					return;
				}
				if (this.businessStart && this.businessEnd && this.businessStart > this.businessEnd
					&& !(this.businessStart === '00:00' && this.businessEnd === '23:59')) {
					// 允许 00:00-23:59 表示 24 小时
				}
				uni.showLoading({ title: '保存中...' });
				try {
					const result = this.id
						? await updatePickupPoint(this.id, data)
						: await createPickupPoint(data);
					if (result && result.success) {
						this.$u.toast('保存成功');
						setTimeout(() => uni.navigateBack(), 500);
					} else {
						this.$u.toast((result && result.message) || '保存失败');
					}
				} catch (error) {
					console.error('保存提货点失败:', error);
					this.$u.toast((error && error.message) || '保存失败');
				} finally {
					uni.hideLoading();
				}
			}
		}
	};
</script>

<style lang="scss" scoped>
	.pickup-point-edit {
		min-height: 100vh;
		background: #f5f5f5;
		padding: 20rpx 24rpx 160rpx;
		box-sizing: border-box;
	}
	.form-section {
		background: #fff;
		border-radius: 16rpx;
		padding: 24rpx 28rpx;
		margin-bottom: 16rpx;
	}
	.section-label {
		font-size: 26rpx;
		color: #666;
		margin-bottom: 12rpx;
		display: block;
	}
	.input-row {
		border: 1rpx solid #eee;
		border-radius: 12rpx;
		padding: 0 20rpx;
		height: 76rpx;
		display: flex;
		align-items: center;
	}
	.input-row--readonly {
		background: #f7f7f7;
	}
	.form-input {
		flex: 1;
		font-size: 28rpx;
		color: #333;
		height: 76rpx;
	}
	.form-textarea {
		width: 100%;
		min-height: 140rpx;
		font-size: 28rpx;
		color: #333;
		box-sizing: border-box;
	}
	.field-tip {
		display: block;
		margin-top: 10rpx;
		font-size: 22rpx;
		color: #999;
		line-height: 1.4;
	}
	.picker-value-row {
		display: flex;
		align-items: center;
		justify-content: space-between;
		height: 76rpx;
		border: 1rpx solid #eee;
		border-radius: 12rpx;
		padding: 0 20rpx;
	}
	.picker-value-text { font-size: 28rpx; color: #333; }
	.is-placeholder .picker-value-text { color: #bbb; }
	.section-row {
		display: flex;
		align-items: center;
		gap: 12rpx;
	}
	.section-value { flex: 1; text-align: right; color: #3576f5; font-size: 26rpx; }
	.section-placeholder { flex: 1; text-align: right; color: #bbb; font-size: 26rpx; }
	.arrow { color: #ccc; font-size: 32rpx; }
	.business-hours-row {
		display: flex;
		align-items: center;
		flex-wrap: wrap;
		gap: 12rpx;
	}
	.time-picker {
		min-width: 140rpx;
		height: 64rpx;
		line-height: 64rpx;
		text-align: center;
		border: 1rpx solid #eee;
		border-radius: 12rpx;
		font-size: 26rpx;
		color: #333;
		padding: 0 16rpx;
	}
	.time-picker.is-placeholder { color: #bbb; }
	.time-sep { color: #999; font-size: 24rpx; }
	.toggle-row {
		display: flex;
		align-items: center;
		justify-content: space-between;
	}
	.toggle-label { font-size: 28rpx; color: #333; display: block; }
	.toggle-desc { font-size: 22rpx; color: #999; margin-top: 6rpx; display: block; }
	.image-row { display: flex; gap: 16rpx; }
	.image-upload, .image-preview-wrap {
		width: 160rpx;
		height: 160rpx;
		border-radius: 12rpx;
		overflow: hidden;
		position: relative;
	}
	.image-upload {
		border: 1rpx dashed #ddd;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		gap: 8rpx;
	}
	.image-upload-text { font-size: 22rpx; color: #999; }
	.image-preview { width: 100%; height: 100%; }
	.image-remove {
		position: absolute;
		top: 0;
		right: 0;
		width: 40rpx;
		height: 40rpx;
		background: rgba(0,0,0,.5);
		color: #fff;
		text-align: center;
		line-height: 40rpx;
		font-size: 28rpx;
	}
	.footer {
		position: fixed;
		left: 0;
		right: 0;
		bottom: 0;
		padding: 20rpx 24rpx calc(20rpx + env(safe-area-inset-bottom));
		background: #fff;
		box-shadow: 0 -2rpx 12rpx rgba(0,0,0,.06);
	}
	.save-btn {
		height: 84rpx;
		border-radius: 42rpx;
		background: linear-gradient(135deg, #4a9ff5, #3576f5);
		display: flex;
		align-items: center;
		justify-content: center;
	}
	.save-text { color: #fff; font-size: 30rpx; font-weight: 600; }
</style>
