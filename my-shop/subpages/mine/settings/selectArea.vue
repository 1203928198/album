<template>
	<view class="select-area">
		<view class="area-list">
			<view v-for="region in regions" :key="region.name" class="region-item">
				<view class="region-header" @click="toggleRegion(region.name)">
					<view class="radio-box" :class="{ checked: selectedRegions.includes(region.name) }">
						<text v-if="selectedRegions.includes(region.name)" class="check-mark">✓</text>
					</view>
					<text class="region-name">{{region.name}}</text>
				</view>
				<view v-if="expandedRegions.includes(region.name)" class="provinces">
					<view v-for="province in region.provinces" :key="province" class="province-item" @click="toggleProvince(province)">
						<view class="radio-box" :class="{ checked: selectedProvinces.includes(province) }">
							<text v-if="selectedProvinces.includes(province)" class="check-mark">✓</text>
						</view>
						<text class="province-name">{{province}}</text>
					</view>
				</view>
			</view>
		</view>

		<view class="footer">
			<view class="select-all" @click="selectAll">
				<view class="radio-box" :class="{ checked: isAllSelected }">
					<text v-if="isAllSelected" class="check-mark">✓</text>
				</view>
				<text class="select-all-text">全选</text>
			</view>
			<view class="next-btn" @click="confirmSelect">
				<text class="next-text">下一步</text>
			</view>
		</view>
	</view>
</template>

<script>
	export default {
		data() {
			return {
				regions: [
					{ name: '华东地区', provinces: ['上海市', '江苏省', '浙江省', '安徽省', '江西省'] },
					{ name: '华北地区', provinces: ['北京市', '天津市', '山西省', '山东省', '河北省', '内蒙古自治区'] },
					{ name: '华中地区', provinces: ['湖南省', '湖北省', '河南省'] },
					{ name: '华南地区', provinces: ['广东省', '广西壮族自治区', '福建省', '海南省'] },
					{ name: '西南地区', provinces: ['四川省', '重庆市', '贵州省', '云南省', '西藏自治区'] },
					{ name: '西北地区', provinces: ['陕西省', '甘肃省', '青海省', '宁夏回族自治区', '新疆维吾尔自治区'] },
					{ name: '东北地区', provinces: ['辽宁省', '吉林省', '黑龙江省'] },
					{ name: '港澳台地区', provinces: ['香港特别行政区', '澳门特别行政区', '台湾省'] }
				],
				expandedRegions: [],
				selectedRegions: [],
				selectedProvinces: [],
				areaIndex: 0
			}
		},
		onLoad(options) {
			if (options && options.index !== undefined) {
				this.areaIndex = parseInt(options.index);
			}
			this.expandedRegions = this.regions.map(r => r.name);
			const app = getApp();
			if (app.globalData && app.globalData.existingProvinces) {
				this.selectedProvinces = [...app.globalData.existingProvinces];
				this.updateRegionSelection();
				delete app.globalData.existingProvinces;
			}
		},
		computed: {
			isAllSelected() {
				return this.selectedRegions.length === this.regions.length;
			}
		},
		methods: {
			toggleRegion(name) {
				const index = this.selectedRegions.indexOf(name);
				const region = this.regions.find(r => r.name === name);
				
				if (index > -1) {
					this.selectedRegions.splice(index, 1);
					region.provinces.forEach(p => {
						const pIndex = this.selectedProvinces.indexOf(p);
						if (pIndex > -1) {
							this.selectedProvinces.splice(pIndex, 1);
						}
					});
				} else {
					this.selectedRegions.push(name);
					region.provinces.forEach(p => {
						if (!this.selectedProvinces.includes(p)) {
							this.selectedProvinces.push(p);
						}
					});
				}
			},
			toggleProvince(province) {
				const index = this.selectedProvinces.indexOf(province);
				if (index > -1) {
					this.selectedProvinces.splice(index, 1);
					this.updateRegionSelection();
				} else {
					this.selectedProvinces.push(province);
					this.updateRegionSelection();
				}
			},
			updateRegionSelection() {
				this.regions.forEach(region => {
					const allSelected = region.provinces.every(p => this.selectedProvinces.includes(p));
					const regionIndex = this.selectedRegions.indexOf(region.name);
					if (allSelected && regionIndex === -1) {
						this.selectedRegions.push(region.name);
					} else if (!allSelected && regionIndex > -1) {
						this.selectedRegions.splice(regionIndex, 1);
					}
				});
			},
			selectAll() {
				if (this.isAllSelected) {
					this.selectedRegions = [];
					this.selectedProvinces = [];
				} else {
					this.selectedRegions = this.regions.map(r => r.name);
					this.selectedProvinces = this.regions.flatMap(r => r.provinces);
				}
			},
			confirmSelect() {
				if (this.selectedProvinces.length === 0) {
					this.$u.toast('请选择地区');
					return;
				}
				const areaName = this.selectedRegions.length === this.regions.length ? '全国' : 
					this.selectedRegions.length > 0 ? this.selectedRegions.join('、') : this.selectedProvinces.slice(0, 3).join('、') + (this.selectedProvinces.length > 3 ? '等' : '');
				
				const app = getApp();
				if (!app.globalData) app.globalData = {};
				app.globalData.selectedAreas = { name: areaName, provinces: this.selectedProvinces };
				app.globalData.selectedAreaIndex = this.areaIndex;
				uni.navigateBack();
			}
		}
	}
</script>

<style>
	.select-area {
		min-height: 100vh;
		background: #f8f8f8;
		padding-bottom: 180rpx;
	}

	.area-list {
		padding: 24rpx;
	}

	.region-item {
		background: #fff;
		border-radius: 12rpx;
		margin-bottom: 20rpx;
		overflow: hidden;
	}

	.region-header {
		display: flex;
		align-items: center;
		padding: 28rpx 32rpx;
		background: #fafafa;
	}

	.radio-box {
		width: 40rpx;
		height: 40rpx;
		border: 2rpx solid #ccc;
		border-radius: 8rpx;
		display: flex;
		justify-content: center;
		align-items: center;
		margin-right: 20rpx;
	}

	.radio-box.checked {
		background: #007AFF;
		border-color: #007AFF;
	}

	.check-mark {
		font-size: 24rpx;
		color: #fff;
	}

	.region-name {
		font-size: 30rpx;
		color: #333;
		font-weight: 500;
	}

	.provinces {
		padding: 0 32rpx 20rpx;
	}

	.province-item {
		display: flex;
		align-items: center;
		padding: 20rpx 0;
		border-bottom: 1rpx solid #f5f5f5;
	}

	.province-item:last-child {
		border-bottom: none;
	}

	.province-name {
		font-size: 28rpx;
		color: #333;
	}

	.footer {
		position: fixed;
		bottom: 0;
		left: 0;
		right: 0;
		padding: 24rpx 32rpx;
		background: #fff;
		border-top: 1rpx solid #eee;
		display: flex;
		justify-content: space-between;
		align-items: center;
	}

	.select-all {
		display: flex;
		align-items: center;
	}

	.select-all-text {
		font-size: 28rpx;
		color: #666;
	}

	.next-btn {
		background: #007AFF;
		border-radius: 40rpx;
		padding: 20rpx 60rpx;
	}

	.next-text {
		font-size: 30rpx;
		color: #fff;
		font-weight: 500;
	}
</style>