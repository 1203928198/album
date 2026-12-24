<template>
	<u-popup v-model="show" mode="bottom" @close="onClose" closeable hei>
		<view class="my-popup">
			<view class="popup-title">多规格多价格</view>
			<u-tabs v-if="show && tabList.length > 0 && tabList[0].name !== ''" :list="tabList" is-scroll
				:current="currentTabIndex" @change="changeTab"></u-tabs>
			<scroll-view v-if="show" class="popup-content" scroll-y :style="{ height: '480rpx', padding: '12rpx 20rpx' }"
				:scroll-with-animation="true" :enable-back-to-top="true" :show-scrollbar="false">
				<view v-for="(tab, tabIndex) in tabList" :key="tabIndex">
					<view class="list" v-if="tabIndex === currentTabIndex">
						<view v-for="(item, index) in tab.list" :key="index" class="item">
							<view class="spec-row">
								<scroll-view scroll-x>
									<custom-uploader :key="sessionKey + '-' + tabIndex + '-' + index" :ref="'specUploader-' + tabIndex + '-' + index" :emit-pending="false" @success="(files) => handleSuccess(files, item)"
										upload-path="images/avatar" :existing-images="item.image"
										:before-choose="beforeChoose" :on-quota-exceeded="onQuotaExceeded" />
								</scroll-view>
								<view style="white-space: nowrap">{{ item.name }}</view>
							</view>
							<view class="input-list">
								<view class="input-item">
									<view class="label">售价</view>
									<input type="number" v-model="item.price1" />
								</view>
								<view class="input-item" v-if="showPrice.take">
									<view class="label">拿货价</view>
									<input type="number" v-model="item.price2" />
								</view>
								<view class="input-item" v-if="showPrice.wholesale">
									<view class="label">批发价</view>
									<input type="number" v-model="item.price3" />
								</view>
								<view class="input-item" v-if="showPrice.myPackage">
									<view class="label">打包价</view>
									<input type="number" v-model="item.price4" />
								</view>
								<view class="input-item" v-if="showPrice.offer">
									<view class="label">代发价</view>
									<input type="number" v-model="item.price5" />
								</view>
								<view class="input-item">
									<view class="label">库存</view>
									<input type="number" v-model="item.stock" />
								</view>
								<view class="input-item">
									<view class="label">重量kg</view>
									<input type="number" v-model="item.weight" />
								</view>
							</view>
						</view>
					</view>
				</view>
			</scroll-view>
			<view class="popup-footer">
				<view class="my-footer-toolbar">
					<view class="buttons">
						<u-button class="button" shape="circle" type="primary" @click="confirm">确定</u-button>
					</view>
				</view>
			</view>
			<view class="safe-area-inset-bottom"></view>
		</view>
	</u-popup>
</template>

<script>
	import CustomUploader from './CustomUploader/CustomUploader.vue';

	export default {
		components: {
			CustomUploader
		},
		props: {
			beforeChoose: {
				type: Function,
				default: null
			},
			onQuotaExceeded: {
				type: Function,
				default: null
			},
			/**
			 * 哪些价格项要展示（与发布页主表单同一份「价格管理」配置）。
			 * 私密的价格项在发布页不展示输入框，多规格弹窗也保持一致；
			 * 不传时默认全部展示，兼容其它调用方。
			 */
			showPrice: {
				type: Object,
				default () {
					return {
						take: true,
						wholesale: true,
						myPackage: true,
						offer: true
					};
				}
			}
		},
		data() {
			return {
				show: false, sessionKey: 0,
				resolve: null,
				currentTabIndex: 0,
				tabList: [],
			};
		},
		methods: {
            hasPendingUploads() {
                return Object.values(this.$refs || {}).flat().some(uploader => uploader && (uploader.isUploading || (typeof uploader.getFiles === 'function' && uploader.getFiles().some(file => file.pendingUpload))));
            },
            changeTab(value) {
                if (this.hasPendingUploads()) { uni.showToast({title:'图片上传中，请稍候再切换',icon:'none'}); return; }
                const index = Number(value && value.index != null ? value.index : value);
                if (Number.isInteger(index) && index >= 0 && index < this.tabList.length) this.currentTabIndex = index;
            },
            handleSuccess(files, row) {
                if (!this.show || !this.tabList.some(tab => tab.list.includes(row))) return;
                const paths = (Array.isArray(files) ? files : []).map(file => typeof file === 'string' ? file : (file && (file.filePath || file.serverUrl || (!file.pendingUpload && file.url))))
                    .filter(path => typeof path === 'string' && path && !/^(wxfile|file|blob):/.test(path));
                this.$set(row, 'image', paths);
            },
			open(list) {
				return new Promise((resolve) => {
					this.resolve = resolve;
					this.currentTabIndex = 0; this.sessionKey++;
                    this.tabList = this.detailToTab(Array.isArray(list) ? list : []);
                    this.show = true;
				});
			},
			confirm() {
                const uploading = this.hasPendingUploads();
                if (uploading) { uni.showToast({title:'图片上传中，请稍候再保存',icon:'none'}); return; }
				const details = this.tabToDetail(this.tabList);
				const resolve = this.resolve; this.resolve = null;
                if (resolve) resolve(details);
				this.show = false;
			},
			cancel() {
				this.show = false;
			},
			onClose() {
				if (this.resolve) {
					this.resolve(null);
					this.resolve = null;
				}
				// 重置
				this.currentTabIndex = 0;
				this.tabList = [];
			},

			// 将规格明细转换为标签页格式（按颜色分组）
			detailToTab(list) {
				const grouped = {};

				list.forEach((item) => {
					// 处理历史数据：将"尺码"自动转换为"规格"
					let ruleName = item.specName;
					let ruleValue = item.specValue;
					let colorName = item.subSpecName;
					let colorValue = item.subSpecValue;

					// 自动转换：尺码 -> 规格
					if (ruleName === "尺码") {
						ruleName = "规格";
					}
					if (colorName === "尺码") {
						colorName = "规格";
					}

					// 确保规格在前，颜色在后
					if (ruleName === "规格") {
						// 已经是正确格式
					} else if (colorName === "规格") {
						// 交换位置，确保规格在前
						[ruleName, ruleValue, colorName, colorValue] = [colorName, colorValue, ruleName,
							ruleValue
						];
					} else if (ruleName === "颜色" && (colorName === "尺码" || !colorName)) {
						// 旧格式：颜色在前，尺码在后
						const previousColor = ruleValue;
                        ruleName = "规格";
						ruleValue = colorValue; // 尺码值转为规格值
						colorName = "颜色";
						colorValue = previousColor; // 颜色值
					}

					// 确定颜色值作为标签名
					const tabName = colorValue || "";
					const itemName = ruleValue || "";

					if (!tabName && !itemName) return; // 如果都为空，跳过

					// 如果没有颜色，创建一个默认分组
					const groupKey = tabName || "默认";

					if (!grouped[groupKey]) {
						grouped[groupKey] = {
							name: groupKey,
							list: []
						};
					}

					// 检查是否已存在相同的规格项
					const existingItem = grouped[groupKey].list.find(listItem => listItem.name === itemName);
					if (!existingItem) {
						const stockNum = item && item.stock !== undefined && item.stock !== null ? parseInt(item.stock, 10) : NaN;
						const stockValue = (item && (item.stock === "" || item.stock === null || item.stock === undefined)) ? "" : (item.stock || 0);
						const weightNum = item && item.weight !== undefined && item.weight !== null ? parseFloat(item.weight) : NaN;
						const weightValue = (item && (item.weight === "" || item.weight === null || item.weight === undefined)) ? "" : (item.weight || 0);
						grouped[groupKey].list.push({
							name: itemName,
							price1: item.price == null ? "" : item.price,
							price2: item.price1 == null ? "" : item.price1,
							price3: item.price2 == null ? "" : item.price2,
							price4: item.price3 == null ? "" : item.price3,
							price5: item.price4 == null ? "" : item.price4,
							image: item.image || [],
							stock: Number.isFinite(stockNum) && stockNum > 900000 ? "" : stockValue,
							weight: (Number.isFinite(weightNum) && weightNum <= 0) ? "" : weightValue,
						});
					}
				});

				return Object.values(grouped);
			},

			// 将标签页格式转换回规格明细格式（确保规格在前，颜色在后）
			tabToDetail(tabList) {
				const details = [];

				tabList.forEach((tab) => {
					tab.list.forEach((item) => {
						// 标签名可能是颜色，也可能是"默认"
						const colorValue = tab.name === "默认" ? "" : tab.name;
						const ruleValue = item.name || "";

						// 构建规格明细项：规格在前，颜色在后
						const specDetail = {
							specName: "规格", // 固定：规格在前
							specValue: ruleValue,
							subSpecName: colorValue ? "颜色" : "", // 如果没有颜色值，子规格名称为空
							subSpecValue: colorValue,
							price: parseFloat(item.price1) || 0,
							price1: parseFloat(item.price2) || 0,
							price2: parseFloat(item.price3) || 0,
							price3: parseFloat(item.price4) || 0,
							price4: parseFloat(item.price5) || 0,
							stock: (item.stock === "" || item.stock === null || item.stock === undefined) ? 999999 : (parseInt(item.stock) || 0),
							weight: (item.weight === "" || item.weight === null || item.weight === undefined) ? 0 : (parseFloat(item.weight) || 0),
							image: Array.isArray(item.image) ? item.image : []
						};

						details.push(specDetail);
					});
				});

				return details;
			}
		}
	};
</script>

<style scoped lang="scss">
	.popup-content {
		box-sizing: border-box;
	}
	.my-popup {
		.popup-title {
			font-size: 26rpx;
			text-align: center;
			padding: 10rpx 0;
			font-weight: bold;
		}

		.popup-footer {
			padding: 12rpx 20rpx;

			.my-footer-toolbar {
				.buttons {
					display: flex;
					gap: 10rpx;

					.button {
						flex: 1;
					}
				}
			}
		}
	}

	.spec-row {
		display: flex;
		gap: 10rpx;
		align-items: center;
	}

	.list {
		.item {
			margin-bottom: 10rpx;
			padding-bottom: 16rpx;

			&:not(:last-child) {
				border-bottom: 1px solid #ececee;
			}
		}
	}

	.input-list {
		display: grid;
		grid-template-columns: repeat(5, 1fr);
		gap: 8rpx;
		align-items: center;
		margin-top: 10rpx;

		.input-item {
			overflow: hidden;
			border: 1px solid #ececee;
			background-color: #fafbfc;
			text-align: center;
			padding: 8rpx 4rpx;
			font-size: 20rpx;

			.label {
				color: #666;
				margin-bottom: 4rpx;
			}

			input {
				width: 100%;
				text-align: center;
				border: none;
				background: transparent;
				font-size: 20rpx;
			}
		}
	}

	/* 弹窗内图片上传区域紧凑化 */
	::v-deep .thumbnail-container {
		gap: 4rpx !important;
		margin-top: 4rpx !important;
	}
	::v-deep .thumbnail-item,
	::v-deep .add-more-btn {
		width: 80rpx !important;
		height: 80rpx !important;
	}
	::v-deep .add-more-btn {
		font-size: 10px !important;
	}
	::v-deep .count-tip {
		font-size: 8px !important;
		margin-top: 2rpx !important;
	}
	::v-deep .remove-btn {
		width: 18px !important;
		height: 18px !important;
		line-height: 18px !important;
		font-size: 9px !important;
	}
</style>
