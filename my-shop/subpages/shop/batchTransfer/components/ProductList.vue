<template>
	<view class="product-list">
		<view class="product-item" v-for="(item, index) in productList" :key="index">
			<u-checkbox :value="item.isChecked" :disabled="root.isAtLimit && !item.isChecked" style="margin-right: -20rpx" @change="handleCheckChange(item, $event)"></u-checkbox>
			
			<ImageCardComponent v-if="item.imageList" :dataList="praseImageListToObjList(item.imageList)"></ImageCardComponent>
			<view style="
			  flex: 1;
			  overflow: hidden;
			  display: flex;
			  flex-direction: column;
			  justify-content: space-between;
			  height: 180rpx;
			">
				<view class="product-title">
					<template v-if="item.name">
						<template v-if="item.name.length > 20">
							{{ item.name.slice(0, 20) }}...
						</template>
						<template v-else>
							{{ item.name }}
						</template>
					</template>
					<template v-else-if="item.description">
						<template v-if="item.description.length > 20">
							{{ item.description.slice(0, 20) }}...
						</template>
						<template v-else>
							{{ item.description }}
						</template>
					</template>
				</view>
				<view style="display: flex; justify-content: space-between">
					<view style="
              color: #888;
              display: flex;
              align-items: center;
              gap: 20rpx;
              font-size: 24rpx;
            ">
						<view>原价{{ getOriginalPrice(item) }}</view>
					</view>
					<view style="
              display: flex;
              align-items: center;
              gap: 20rpx;
              color: #e53e30;
              font-size: 24rpx;
            ">
						<view>改后</view>
						<view style="
                min-width: 120rpx;
                background-color: #f8f8f8;
                text-align: center;
                padding: 4rpx 8rpx;
                border-radius: 4rpx;
                font-weight: bold;
              ">
							¥{{ getModifiedPrice(item) }}
						</view>
					</view>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		formatRelativeDayPrecise,
		parseSpec
	} from '@/utils/validate.js'
	import {
		normalizeImageUrl
	} from '@/utils/imageUrl.js'
	
	import ImageCardComponent from "./ImageCardComponent.vue";
	
	export default {
		inject: ["root"],
		components: {
			ImageCardComponent
		},
		computed: {
			productList: function() {
				return this.root.productList || [];
			},
		},
		data() {
			return {
				uploadsrc: uploadUrl,
				showPlayIcon: true,
				videoContext: null
			}
		},
		mounted() {
			console.log('ProductList mounted, root.productList:', this.root.productList)
			console.log('root 对象:', this.root)
		},
		methods: {
			onClick(item) {
				if (this.root.isAtLimit && !item.isChecked) {
					uni.showToast({
						title: '已达上限',
						icon: 'none'
					});
					return;
				}
				this.root.toggleProductSelection(item.id);
			},
			handleCheckChange(item, e) {
				console.log('handleCheckChange called, item.id:', item.id, 'value:', e.value);
				console.log('root.isAtLimit:', this.root.isAtLimit);
				console.log('root.selectedCount:', this.root.selectedCount);
				console.log('root.currentLimit:', this.root.currentLimit);
				if (e.value) {
					this.root.addProductSelection(item.id);
				} else {
					this.root.removeProductSelection(item.id);
				}
			},
			parseSpecList(specList) {
				return parseSpec(specList)
			},
			isVideoUrl(url) {
				if (!url) return false;
				const u = url.toLowerCase();
				return u.endsWith('.mp4') || u.endsWith('.mov') || u.endsWith('.avi') || u.includes('/video/');
			},
			tapPlay() {
				this.videoContext.play();
			},
			onVideoPlay() {
				this.showPlayIcon = false;
			},
			onVideoPause() {
				this.showPlayIcon = true;
			},
			onVideoEnded() {
				this.showPlayIcon = true;
			},
			getImageUrl(img) {
				return img ? normalizeImageUrl(img, this.uploadsrc) : '';
			},
			getListThumbUrl(img) {
				const url = this.getImageUrl(img);
				if (!url) return '';
				if (url.includes('.myqcloud.com/') || url.includes('.cos.')) {
					return url.split('?')[0] + '?imageMogr2/thumbnail/400x/format/webp/quality/80';
				}
				return url;
			},
			
			/**
			 * 获取原价显示
			 */
			getOriginalPrice(item) {
				try {
					// 优先使用price字段，其次使用displayPrice
					const price = item.price || item.displayPrice || 0;
					// 格式化价格显示
					return typeof price === 'number' ? price.toFixed(2) : parseFloat(price || 0).toFixed(2);
				} catch (e) {
					return '0.00';
				}
			},
			
			/**
			 * 计算根据规则修改后的价格
			 */
			getModifiedPrice(item) {
				try {
					// 获取原价
					const originalPrice = parseFloat(item.price || item.displayPrice || 0);
					
					// 如果没有用户规则，返回原价
					if (!this.root.userRule) {
						return originalPrice.toFixed(2);
					}
					
					const rule = this.root.userRule;
					let modifiedPrice = originalPrice;
					
					// 根据规则类型计算价格
					switch (rule.priceMarkupType) {
						case 'fixed': // 固定金额加价
							const fixedValue = parseFloat(rule.priceMarkupValue || 0);
							modifiedPrice = originalPrice + fixedValue;
							break;
							
						case 'ratio': // 比例加价
							const ratioValue = parseFloat(rule.priceMarkupValue || 0);
							const ratio = ratioValue / 100;
							modifiedPrice = originalPrice * (1 + ratio);
							break;
							
						case 'uniform': // 统一价格
							const uniformValue = parseFloat(rule.uniformPriceValue || originalPrice);
							modifiedPrice = uniformValue;
							break;
							
						default:
							modifiedPrice = originalPrice;
					}
					
					// 价格去尾数处理（默认保留2位小数）
					if (rule.roundToTwoDecimal !== false) {
						return modifiedPrice.toFixed(2);
					}
					
					return modifiedPrice;
					
				} catch (error) {
					console.error('计算改后价格失败:', error, item);
					return (item.price || item.displayPrice || 0).toFixed(2);
				}
			},
			
			/**
			 * 判断价格是否有变化
			 */
			isPriceChanged(item) {
				try {
					const originalPrice = parseFloat(item.price || item.displayPrice || 0);
					const modifiedPrice = parseFloat(this.getModifiedPrice(item));
					return Math.abs(modifiedPrice - originalPrice) > 0.01;
				} catch (e) {
					return false;
				}
			},
			
			//根据输入的数组，计算得到一个IMG对象 list为图片list index为要获取的图片位置，location为获取封面还是原文件
			praseImageListToObjList(listStr) {
				let list = this.parseSpecList(listStr)
				//先将数组转为对象住宿
				let result = []
				for (var i = 0; i < list.length; i++) {
					let tempUrl = list[i];
					tempUrl = this.getListThumbUrl(tempUrl)
					//根据链接，先判断是否是视频
					let isVideo = this.isVideoUrl(tempUrl)
					if (isVideo) {
						//判断文件是其他人服务器的还是本地服务器的
						let coverUrl = "";
						if (tempUrl.includes('/api/files/')) {
							// 使用视频文件 URL 作为封面图 URL，将.mp4 改为.jpg
							coverUrl = tempUrl.replace(/\.mp4$/i, '.jpeg');
						} else {
							//远程图片，后面紧跟着的是封面
							i++;
							coverUrl = list[i]
							coverUrl = this.getListThumbUrl(coverUrl)
						}
						result.push({
							fileUrl: tempUrl, //文件地址
							coverUrl: coverUrl, //封面地址
							fileType: "video"
						})
					} else {
						result.push({
							fileUrl: tempUrl, //文件地址
							coverUrl: "", //封面地址
							fileType: "image"
						})
					}
				}
				return result;
			},
		},
	};
</script>

<style scoped lang="scss">
	.product-title {
		font-size: 26rpx;
		color: #222;
		font-weight: 500;
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 2;
		overflow: hidden;
	}

	.product-list {
		padding: 0 40rpx;

		.product-item {
			padding: 20rpx 0;
			display: flex;
			align-items: center;
			gap: 20rpx;

			&+.product-item {
				border-top: 1px solid #eee;
			}
		}
	}

	.product-images-3 {
		width: 160rpx;
		height: 160rpx;
		display: flex;
		gap: 4rpx;

		image {
			width: 100%;
			height: 100%;
		}

		.left,
		.right {
			flex: 1;
			overflow: hidden;
		}

		.right {
			display: flex;
			flex-direction: column;
			gap: 4rpx;

			.right-item {
				flex: 1;
				overflow: hidden;
			}
		}
	}

	.product-images-33 {
		width: 160rpx;
		height: 160rpx;
		display: flex;
		flex-direction: row;
		flex-wrap: wrap;
		align-content: flex-start;
		overflow: hidden;
		background-color: #f5f5f5;

		.img-box {
			width: 80rpx;
			height: 80rpx;
			overflow: hidden;
			box-sizing: border-box;
			border: 1rpx solid #fff;

			image,
			video {
				width: 100%;
				height: 100%;
				display: block;
				background-color: #eee;
			}

			&:first-child:nth-last-child(1) {
				width: 160rpx;
				height: 160rpx;
			}

			&:nth-child(1):nth-last-child(2),
			&:nth-child(2):nth-last-child(1) {
				height: 160rpx;
			}
		}
	}

	.product-video-thumb {
		width: 100%;
		height: 100%;
		position: relative;

		.play-overlay {
			position: absolute;
			top: 0;
			left: 0;
			width: 100%;
			height: 100%;
			display: flex;
			justify-content: center;
			align-items: center;
			z-index: 9;
		}
	}
</style>
