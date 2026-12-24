<template>
	<view class="goods-detail">
		<!-- 顶部导航栏 -->
		<view class="custom-navbar">
			<view class="navbar-left" @click="goBack">
				<u-icon name="zuojiantou" custom-prefix="custom-icon" size="45" color="#ffffff"></u-icon>
			</view>
			<view class="navbar-title">商品详情</view>
			<view class="navbar-right">
			</view>
		</view>

		<!-- 商品轮播图 -->
		<swiper class="goods-swiper" indicator-dots autoplay circular>
			<swiper-item v-for="(img, index) in goodsData.images" :key="index">
				<image :src="img" mode="aspectFill" @click="previewImage(index)" />
			</swiper-item>
		</swiper>

		<!-- 下载按钮 -->
		<view class="download-btn" @click="downloadImage">
			<uni-icons type="download" size="20" color="#fff" />
			<text>下载</text>
		</view>

		<!-- 商品基本信息 -->
		<view class="goods-base">
			<view class="price-section">
				<text class="current-price">¥{{goodsData.price}}</text>
				<text class="original-price">¥{{goodsData.originalPrice}}</text>
				<text class="discount">{{goodsData.discount}}折</text>
			</view>
			<text class="goods-title" @longpress="copyDescription">{{goodsData.name}}</text>
			<view class="goods-tags">
				<text v-for="(tag, index) in goodsData.tags" :key="index" class="tag">{{tag}}</text>
			</view>
			<view class="sales-info">
				<text>销量: {{goodsData.sales}}件</text>
				<text>库存: {{goodsData.stock}}件</text>
			</view>
		</view>

		<!-- 商品规格选择 -->
		<view class="spec-section" @click="showSpecPopup">
			<text class="section-title">规格</text>
			<view class="spec-content">
				<text v-for="(spec, index) in selectedSpecs" :key="index" class="spec-item">{{spec}}</text>
				<text v-if="selectedSpecs.length === 0" class="placeholder">请选择规格</text>
			</view>
			<uni-icons type="arrowright" size="16" color="#999" />
		</view>

		<!-- 配送地址选择 -->
		<view class="address-section" @click="showAddressPopup">
			<text class="section-title">配送至</text>
			<view class="address-content">
				<text v-if="selectedAddress">{{selectedAddress}}</text>
				<text v-else class="placeholder">请选择收货地址</text>
			</view>
			<uni-icons type="arrowright" size="16" color="#999" />
		</view>

		<!-- 店铺信息 -->
		<view class="shop-section" @click="navigateToShop">
			<image class="shop-logo" :src="goodsData.shop.logo" mode="aspectFill" />
			<view class="shop-info">
				<text class="shop-name">{{goodsData.shop.name}}</text>
				<view class="shop-rating">
					<uni-rate :value="goodsData.shop.rating" :size="14" readonly />
					<text>{{goodsData.shop.rating.toFixed(1)}}</text>
				</view>
			</view>
			<view class="shop-action">
				<text>进店逛逛</text>
				<uni-icons type="arrowright" size="16" color="#999" />
			</view>
		</view>

		<!-- 店铺推荐 -->
		<view class="recommend-section" v-if="recommendGoods.length > 0">
			<view class="section-header">
				<text class="section-title">店铺推荐</text>
				<text class="more" @click="navigateToShop">更多 ></text>
			</view>
			<scroll-view scroll-x class="recommend-scroll">
				<view v-for="item in recommendGoods" :key="item.id" class="recommend-item"
					@click="navigateToGoods(item.id)">
					<image :src="item.image" mode="aspectFill" />
					<text class="recommend-price">¥{{item.price}}</text>
					<text class="recommend-title">{{item.name}}</text>
				</view>
			</scroll-view>
		</view>

		<!-- 商品详情 -->
		<view class="detail-section">
			<view class="section-header">
				<text class="section-title">商品详情</text>
			</view>
			<rich-text :nodes="goodsData.detail" class="detail-content"></rich-text>
		</view>

		<!-- 底部操作栏 -->
		<view class="action-bar">
			<view class="action-icons">
				<view class="action-item" @click="contactService">
					<uni-icons type="chat" size="24" color="#666" />
					<text>客服</text>
				</view>
				<view class="action-item" @click="collectGoods">
					<uni-icons :type="isCollected ? 'heart-filled' : 'heart'" size="24"
						:color="isCollected ? '#ff2442' : '#666'" />
					<text>收藏</text>
				</view>
				<view class="action-item" @click="shareGoods">
					<uni-icons type="redo" size="24" color="#666" />
					<text>分享</text>
				</view>
			</view>
			<view class="action-buttons">
				<button class="add-cart" @click="addToCart">加入购物车</button>
				<button class="buy-now" @click="buyNow">立即购买</button>
			</view>
		</view>

		<!-- 规格选择弹窗 -->
		<uni-popup ref="specPopup" type="bottom">
			<view class="spec-popup">
				<view class="popup-header">
					<image class="goods-image" :src="goodsData.images[0]" mode="aspectFill" />
					<view class="goods-info">
						<text class="price">¥{{goodsData.price}}</text>
						<text class="stock">库存{{goodsData.stock}}件</text>
						<text class="selected-spec" v-if="selectedSpecs.length > 0">已选:
							{{selectedSpecs.join(' ')}}</text>
					</view>
				</view>
				<scroll-view scroll-y class="spec-content">
					<view v-for="(spec, index) in goodsData.specs" :key="index" class="spec-group">
						<text class="spec-name">{{spec.name}}</text>
						<view class="spec-values">
							<text v-for="(value, i) in spec.values" :key="i" class="spec-value"
								:class="{active: isSpecSelected(spec.name, value)}"
								@click="selectSpec(spec.name, value)">
								{{value}}
							</text>
						</view>
					</view>
				</scroll-view>
				<view class="popup-footer">
					<view class="quantity">
						<text>数量</text>
						<uni-number-box :min="1" :max="goodsData.stock" :value="quantity" @change="changeQuantity" />
					</view>
					<button class="confirm-btn" @click="confirmSpec">确定</button>
				</view>
			</view>
		</uni-popup>

		<!-- 地址选择弹窗 -->
		<uni-popup ref="addressPopup" type="bottom">
			<view class="address-popup">
				<view class="popup-header">
					<text class="title">选择收货地址</text>
					<uni-icons type="close" size="24" color="#999" @click="closeAddressPopup" />
				</view>
				<scroll-view scroll-y class="address-list">
					<view v-for="(item, index) in addressList" :key="index" class="address-item"
						:class="{active: selectedAddressId === item.id}" @click="selectAddress(item)">
						<view class="address-info">
							<text class="name">{{item.name}}</text>
							<text class="phone">{{item.phone}}</text>
							<text class="address">{{item.province}}{{item.city}}{{item.district}}{{item.detail}}</text>
						</view>
						<uni-icons v-if="selectedAddressId === item.id" type="checkmarkempty" size="20"
							color="#ff2442" />
					</view>
				</scroll-view>
				<button class="add-address" @click="addNewAddress">+ 添加新地址</button>
			</view>
		</uni-popup>
	</view>
</template>

<script>
	import UPopup from "../../uview-ui/components/u-popup/u-popup.vue";

	export default {
		components: {
			UPopup
		},
		data() {
			return {
				goodsData: {
					id: '1001',
					name: 'Apple iPhone 14 Pro Max (A2896) 256GB 暗紫色 支持移动联通电信5G 双卡双待',
					price: 9899,
					originalPrice: 10999,
					discount: 9,
					sales: 12500,
					stock: 500,
					images: [
						'https://img11.360buyimg.com/n5/s114x114_jfs/t1/6142/4/33220/34485/66df7caeFdb40f812/da641f761fa62b77.jpg.avif',
						'https://img11.360buyimg.com/n5/s114x114_jfs/t1/4524/26/24476/14179/66df7caeF04a603e9/2f7d520afee998b9.jpg.avif',
						'https://img11.360buyimg.com/n5/s114x114_jfs/t1/52646/26/25808/11737/66df7caeF4b187f29/c726a90c5d596329.jpg.avif'
					],
					tags: ['官方标配', '全国联保', '7天无理由退货'],
					specs: [{
							name: '颜色',
							values: ['暗紫色', '金色', '银色', '深空黑色']
						},
						{
							name: '版本',
							values: ['128GB', '256GB', '512GB', '1TB']
						}
					],
					shop: {
						id: '2001',
						name: 'Apple产品京东自营旗舰店',
						logo: 'https://img10.360buyimg.com/img/jfs/t1/202658/29/6421/6301/6140b3afEa4a5d1c6/2a3b3d3b3d3b3d3b.jpg',
						rating: 4.9
					},
					detail: `
          <div style="color:#333;font-size:14px;padding: 0 20px;line-height: 40px;">
            <p><strong>商品名称：</strong>Apple iPhone 14 Pro Max</p>
            <p><strong>商品编号：</strong>100038428344</p>
            <p><strong>商品毛重：</strong>0.58kg</p>
            <p><strong>商品产地：</strong>中国大陆</p>
            <p><strong>CPU型号：</strong>A16仿生芯片</p>
            <p><strong>运行内存：</strong>6GB</p>
            <p><strong>机身颜色：</strong>暗紫色</p>
            <p><strong>三防标准：</strong>IP68</p>
            <p><strong>屏幕分辨率：</strong>2796x1290</p>
            <p><strong>充电功率：</strong>20-39W</p>
            <p><strong>机身内存：</strong>256GB</p>
            <p><strong>风格：</strong>商务，智能，其他</p>
            <p><strong>屏幕材质：</strong>OLED</p>
            <p><strong>后摄主像素：</strong>4800万像素</p>
            <p><strong>机身色系：</strong>紫色系</p>
          </div>
          <img src="https://img30.360buyimg.com/sku/jfs/t1/297931/34/3752/164588/6819bae6Fc072d136/2c6b22a2ad7eac55.png.avif" style="width:100%;"/>
          <img src="https://img14.360buyimg.com/cms/jfs/t1/275780/9/1829/114310/67d146b8Fa02bc45d/fcd73b6206de96e8.jpg.avif" style="width:100%;"/>
          <img src="https://img14.360buyimg.com/cms/jfs/t1/280582/11/1415/89561/67d146b8F28c3dbfd/f00b5a43c541c627.jpg.avif" style="width: 100%;">
        `
				},
				recommendGoods: [{
						id: '1002',
						name: 'Apple iPhone 14 Pro',
						price: 7999,
						image: 'https://img10.360buyimg.com/n2/s195x195_jfs/t1/277165/32/26464/43759/6808a46aFc34e7d0f/ea5cbea33e2d49ea.jpg'
					},
					{
						id: '1003',
						name: 'Apple iPhone 13',
						price: 5999,
						image: 'https://img12.360buyimg.com/n2/s195x195_jfs/t1/259284/33/29789/151985/67cb1625F166d5ee9/75d3280bbeaa0005.jpg'
					},
					{
						id: '1004',
						name: 'Apple iPhone 12',
						price: 4999,
						image: 'https://img11.360buyimg.com/n2/s195x195_jfs/t1/276540/20/26677/41277/6808a364F57480343/1a6529c215fcac46.jpg'
					},
					{
						id: '1005',
						name: 'Apple iPhone SE',
						price: 3999,
						image: 'https://img11.360buyimg.com/n2/s195x195_jfs/t1/276540/20/26677/41277/6808a364F57480343/1a6529c215fcac46.jpg'
					}
				],
				addressList: [{
						id: '3001',
						name: '张三',
						phone: '138****1234',
						province: '北京市',
						city: '北京市',
						district: '朝阳区',
						detail: '建国路88号SOHO现代城A座2001室',
						isDefault: true
					},
					{
						id: '3002',
						name: '张三',
						phone: '138****1234',
						province: '上海市',
						city: '上海市',
						district: '浦东新区',
						detail: '陆家嘴环路1000号',
						isDefault: false
					}
				],
				selectedSpecs: [],
				selectedSpecsObj: {},
				selectedAddressId: '3001',
				quantity: 1,
				isCollected: false
			}
		},
		computed: {
			selectedAddress() {
				const address = this.addressList.find(item => item.id === this.selectedAddressId)
				if (!address) return ''
				return `${address.province}${address.city}${address.district}${address.detail}`
			}
		},
		methods: {
			copyDescription() {
				const text = this.goodsData.name || '';
				if (!text) {
					uni.showToast({ title: '无内容可复制', icon: 'none' });
					return;
				}
				uni.setClipboardData({
					data: text,
					success: () => {
						uni.showToast({ title: '文案已复制', icon: 'success' });
					},
					fail: () => {
						uni.showToast({ title: '复制失败', icon: 'none' });
					}
				});
			},
			goBack() {
				uni.navigateBack()
			},
			previewImage(index) {
				uni.previewImage({
					current: index,
					urls: this.goodsData.images
				})
			},
			downloadImage() {
				uni.showLoading({
					title: '下载中...'
				})

				// 下载当前显示的轮播图图片
				const currentIndex = this.$refs.swiper ? this.$refs.swiper.current : 0
				const imageUrl = this.goodsData.images[currentIndex]
				console.log(imageUrl)

				uni.downloadFile({
					url: imageUrl,
					success: (res) => {
						if (res.statusCode === 200) {
							console.log(res)
							uni.saveImageToPhotosAlbum({
								filePath: res.tempFilePath,
								success: () => {
									uni.hideLoading()
									uni.showToast({
										title: '下载成功',
										icon: 'success'
									})
								},
								fail: () => {
									uni.hideLoading()
									uni.showToast({
										title: '保存失败',
										icon: 'none'
									})
								}
							})
						}
					},
					fail: () => {
						uni.hideLoading()
						uni.showToast({
							title: '下载失败',
							icon: 'none'
						})
					}
				})
			},
			showSpecPopup() {
				this.$refs.specPopup.open()
			},
			showAddressPopup() {
				this.$refs.addressPopup.open()
			},
			closeAddressPopup() {
				this.$refs.addressPopup.close()
			},
			isSpecSelected(specName, specValue) {
				return this.selectedSpecsObj[specName] === specValue
			},
			selectSpec(specName, specValue) {
				this.$set(this.selectedSpecsObj, specName, specValue)
				this.selectedSpecs = Object.values(this.selectedSpecsObj)
			},
			confirmSpec() {
				if (this.selectedSpecs.length === 0) {
					uni.showToast({
						title: '请选择规格',
						icon: 'none'
					})
					return
				}
				this.$refs.specPopup.close()
			},
			changeQuantity(value) {
				this.quantity = value
			},
			selectAddress(item) {
				this.selectedAddressId = item.id
				this.$refs.addressPopup.close()
			},
			addNewAddress() {
				uni.navigateTo({
					url: '/pages/address/edit'
				})
			},
			navigateToShop() {
				uni.navigateTo({
					url: `/pages/shop/home?id=${this.goodsData.shop.id}`
				})
			},
			navigateToGoods(id) {
				uni.navigateTo({
					url: `/subpages/dynamicDetails/dynamicDetails?id=${id}`
				})
			},
			contactService() {
				uni.showToast({
					title: '正在联系客服',
					icon: 'none'
				})
			},
			collectGoods() {
				this.isCollected = !this.isCollected
				uni.showToast({
					title: this.isCollected ? '收藏成功' : '已取消收藏',
					icon: 'none'
				})
			},
			shareGoods() {
				uni.share({
					provider: 'weixin',
					scene: 'WXSceneSession',
					type: 0,
					href: `https://yourdomain.com/goods?id=${this.goodsData.id}`,
					title: this.goodsData.name,
					summary: `我在商城发现了这个商品: ${this.goodsData.name}`,
					imageUrl: this.goodsData.images[0],
					success: () => {
						uni.showToast({
							title: '分享成功',
							icon: 'none'
						})
					}
				})
			},
			addToCart() {
				if (this.selectedSpecs.length === 0) {
					this.showSpecPopup()
					return
				}

				uni.showLoading({
					title: '添加中...'
				})

				// 模拟API请求
				setTimeout(() => {
					uni.hideLoading()
					uni.showToast({
						title: '已加入购物车',
						icon: 'success'
					})
				}, 1000)
			},
			buyNow() {
				if (this.selectedSpecs.length === 0) {
					this.showSpecPopup()
					return
				}

				uni.navigateTo({
					url: `/subpages/order/confirm?goodsId=${this.goodsData.id}&specs=${JSON.stringify(this.selectedSpecsObj)}&quantity=${this.quantity}`
				})
			}
		}
	}
</script>

<style scoped lang="scss">
	.goods-detail {
		padding-bottom: 100px;
		background-color: #f7f7f7;


		/* 新增样式 */
		.custom-navbar {
			position: fixed;
			top: 0;
			left: 0;
			right: 0;
			height: 44px;
			display: flex;
			align-items: center;
			justify-content: space-between;
			padding: 130rpx 30rpx 0;
			z-index: 10;
			//background-color: #2b85e4;

			.navbar-left {
				width: 40px;
				height: 40px;
				display: flex;
				align-items: center;
				background-color: rgba(0, 0, 0, 0.1);
				padding: 20rpx;
				border-radius: 50%;
			}

			.navbar-right {
				width: 40px;
				height: 40px;
			}

			.navbar-title {
				color: #000;
				font-size: 16px;
				font-weight: bold;
			}
		}

		.download-btn {
			position: absolute;
			top: 760rpx;
			right: 15px;
			z-index: 99;
			background-color: rgba(0, 0, 0, 0.5);
			border-radius: 15px;
			padding: 5px 10px;
			display: flex;
			align-items: center;

			text {
				color: #fff;
				font-size: 12px;
				margin-left: 3px;
			}
		}

		.goods-swiper {
			width: 100%;
			height: 375px;

			image {
				width: 100%;
				height: 100%;
			}
		}

		.goods-base {
			padding: 15px;
			background-color: #fff;
			margin-bottom: 10px;

			.price-section {
				display: flex;
				align-items: center;
				margin-bottom: 10px;

				.current-price {
					font-size: 24px;
					font-weight: bold;
					color: #ff2442;
					margin-right: 10px;
				}

				.original-price {
					font-size: 14px;
					color: #999;
					text-decoration: line-through;
					margin-right: 10px;
				}

				.discount {
					font-size: 12px;
					color: #fff;
					background-color: #ff2442;
					padding: 2px 5px;
					border-radius: 3px;
				}
			}

			.goods-title {
				font-size: 16px;
				font-weight: bold;
				color: #333;
				line-height: 1.5;
				margin-bottom: 10px;
			}

			.goods-tags {
				display: flex;
				flex-wrap: wrap;
				margin-bottom: 10px;

				.tag {
					font-size: 12px;
					color: #ff2442;
					background-color: #ffecef;
					padding: 2px 5px;
					border-radius: 3px;
					margin-right: 5px;
					margin-bottom: 5px;
				}
			}

			.sales-info {
				display: flex;
				font-size: 12px;
				color: #999;

				text {
					margin-right: 15px;
				}
			}
		}

		.spec-section,
		.address-section {
			display: flex;
			align-items: center;
			padding: 15px;
			background-color: #fff;
			margin-bottom: 1px;

			.section-title {
				font-size: 14px;
				color: #666;
				width: 60px;
			}

			.spec-content,
			.address-content {
				flex: 1;

				.spec-item {
					font-size: 14px;
					color: #333;
					margin-right: 8px;
				}

				.placeholder {
					font-size: 14px;
					color: #999;
				}
			}
		}

		.shop-section {
			display: flex;
			align-items: center;
			padding: 15px;
			background-color: #fff;
			margin-bottom: 10px;

			.shop-logo {
				width: 50px;
				height: 50px;
				border-radius: 5px;
				margin-right: 10px;
			}

			.shop-info {
				flex: 1;

				.shop-name {
					font-size: 14px;
					color: #333;
					margin-bottom: 5px;
				}

				.shop-rating {
					display: flex;
					align-items: center;

					text {
						font-size: 12px;
						color: #ff9500;
						margin-left: 5px;
					}
				}
			}

			.shop-action {
				display: flex;
				align-items: center;

				text {
					font-size: 12px;
					color: #666;
				}
			}
		}

		.recommend-section {
			background-color: #fff;
			padding: 15px 0;
			margin-bottom: 10px;

			.section-header {
				display: flex;
				justify-content: space-between;
				align-items: center;
				padding: 0 15px 10px;

				.section-title {
					font-size: 16px;
					font-weight: bold;
					color: #333;
				}

				.more {
					font-size: 12px;
					color: #999;
				}
			}

			.recommend-scroll {
				white-space: nowrap;
				padding: 0 15px;

				.recommend-item {
					display: inline-block;
					width: 100px;
					margin-right: 10px;

					image {
						width: 100px;
						height: 100px;
						border-radius: 5px;
					}

					.recommend-price {
						display: block;
						font-size: 14px;
						color: #ff2442;
						margin-top: 5px;
					}

					.recommend-title {
						display: block;
						font-size: 12px;
						color: #333;
						white-space: nowrap;
						overflow: hidden;
						text-overflow: ellipsis;
					}
				}
			}
		}

		.detail-section {
			background-color: #fff;
			padding: 15px 0;

			.section-header {
				padding: 0 15px 10px;

				.section-title {
					font-size: 16px;
					font-weight: bold;
					color: #333;
				}
			}

			.detail-content {
				padding: 0 15px;
			}
		}

		.action-bar {
			position: fixed;
			bottom: 0;
			left: 0;
			right: 0;
			height: 50px;
			background-color: #fff;
			display: flex;
			align-items: center;
			box-shadow: 0 -2px 5px rgba(0, 0, 0, 0.05);

			.action-icons {
				display: flex;
				width: 40%;
				justify-content: space-around;

				.action-item {
					display: flex;
					flex-direction: column;
					align-items: center;

					text {
						font-size: 10px;
						color: #666;
						margin-top: 2px;
					}
				}
			}

			.action-buttons {
				display: flex;
				width: 60%;

				button {
					flex: 1;
					height: 50px;
					line-height: 50px;
					border-radius: 0;
					font-size: 14px;
					color: #fff;
					border: none;

					&.add-cart {
						background-color: #ff9500;
					}

					&.buy-now {
						background-color: #ff6200;
					}
				}
			}
		}

		.spec-popup {
			background-color: #fff;
			border-radius: 10px 10px 0 0;
			max-height: 70vh;
			display: flex;
			flex-direction: column;

			.popup-header {
				display: flex;
				padding: 15px;
				border-bottom: 1px solid #f5f5f5;

				.goods-image {
					width: 80px;
					height: 80px;
					border-radius: 5px;
					margin-right: 10px;
				}

				.goods-info {
					flex: 1;

					.price {
						font-size: 18px;
						color: #ff2442;
						font-weight: bold;
						margin-bottom: 5px;
					}

					.stock {
						font-size: 12px;
						color: #999;
						margin-bottom: 5px;
					}

					.selected-spec {
						font-size: 12px;
						color: #666;
					}
				}
			}

			.spec-content {
				flex: 1;
				padding: 15px;

				.spec-group {
					margin-bottom: 15px;

					.spec-name {
						font-size: 14px;
						color: #666;
						margin-bottom: 10px;
					}

					.spec-values {
						display: flex;
						flex-wrap: wrap;

						.spec-value {
							font-size: 12px;
							color: #333;
							padding: 5px 10px;
							border: 1px solid #ddd;
							border-radius: 3px;
							margin-right: 10px;
							margin-bottom: 10px;

							&.active {
								color: #ff2442;
								border-color: #ff2442;
								background-color: #ffecef;
							}
						}
					}
				}
			}

			.popup-footer {
				display: flex;
				align-items: center;
				padding: 15px;
				border-top: 1px solid #f5f5f5;

				.quantity {
					flex: 1;
					display: flex;
					align-items: center;

					text {
						font-size: 14px;
						color: #666;
						margin-right: 15px;
					}
				}

				.confirm-btn {
					width: 120px;
					height: 40px;
					line-height: 40px;
					background-color: #ff2442;
					color: #fff;
					border-radius: 20px;
					font-size: 14px;
					border: none;
				}
			}
		}

		.address-popup {
			background-color: #fff;
			border-radius: 10px 10px 0 0;
			max-height: 70vh;
			display: flex;
			flex-direction: column;

			.popup-header {
				display: flex;
				justify-content: space-between;
				align-items: center;
				padding: 15px;
				border-bottom: 1px solid #f5f5f5;

				.title {
					font-size: 16px;
					font-weight: bold;
					color: #333;
				}
			}

			.address-list {
				flex: 1;

				.address-item {
					display: flex;
					align-items: center;
					padding: 15px;
					border-bottom: 1px solid #f5f5f5;

					&.active {
						background-color: #f9f9f9;
					}

					.address-info {
						flex: 1;

						.name {
							font-size: 14px;
							color: #333;
							margin-right: 10px;
						}

						.phone {
							font-size: 14px;
							color: #333;
						}

						.address {
							display: block;
							font-size: 12px;
							color: #666;
							margin-top: 5px;
						}
					}
				}
			}

			.add-address {
				width: 100%;
				height: 50px;
				line-height: 50px;
				background-color: #fff;
				color: #ff2442;
				border-top: 1px solid #f5f5f5;
				font-size: 14px;
				border-radius: 0;
			}
		}
	}
</style>