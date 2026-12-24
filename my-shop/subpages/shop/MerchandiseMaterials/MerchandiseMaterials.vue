<template>
	<view class="cell-page">
<!--		<view class="u-page__item">-->
<!--			&lt;!&ndash; 		<u-cell-group>-->
<!--				<u-cell-item title="商品分类标签" label="可快速实现商品分类设置" :arrow="true">-->
<!--				</u-cell-item>-->
<!--				<u-cell-item title="整理相册" label="批量上下架、图文清理都在这里" :arrow="true">-->
<!--				</u-cell-item>-->
<!--			</u-cell-group> &ndash;&gt;-->
<!--			&lt;!&ndash; <text class="u-page__item__title">商品</text> &ndash;&gt;-->
<!--			<u-cell-group>-->
<!--				<u-cell-item title="价格管理" label=" " :arrow="true" @click="handleTo">-->
<!--				</u-cell-item>-->
<!--				<u-cell-item title="商品分类标签" label="可快速实现商品分类设置" :arrow="true">-->
<!--				</u-cell-item>-->
<!--				<u-cell-item title="整理相册" label="批量上下架、图文清理都在这里" :arrow="true">-->
<!--				</u-cell-item>-->
<!--				&lt;!&ndash; 				<u-cell-item title="价格管理" :arrow="true">-->
<!--				</u-cell-item> &ndash;&gt;-->
<!--				<u-cell-item title="智能识别价格" label="从文案中提取价格自动填充至售价" :arrow="false">-->
<!--					<u-switch></u-switch>-->
<!--				</u-cell-item>-->
<!--				<u-cell-item title="智能屏蔽价格" label="屏蔽文案中的所有价格" :arrow="false">-->
<!--					<u-switch></u-switch>-->
<!--				</u-cell-item>-->
<!--				<u-cell-item title="商品自动加价" label="转发/分享时按价格或比例自动加价" :arrow="true">-->
<!--					<template>-->
<!--						关-->
<!--					</template>-->
<!--				</u-cell-item>-->
<!--				&lt;!&ndash; 			<u-cell-item title="个人主页折叠详情图" label="开启后，浏览器列表默认折叠详情图" :arrow="false">-->
<!--					<u-switch></u-switch>-->
<!--				</u-cell-item> &ndash;&gt;-->
<!--			</u-cell-group>-->

<!--			<text class="u-page__item__title">发布/转发</text>-->
			<u-cell-group>
				<!-- 		<u-cell-item title="高清上图" label="上传图片最大5M，视频最大200M" :arrow="false">
					<u-switch></u-switch>
				</u-cell-item>
				<u-cell-item title="高清转图" label="支持转上家的高清图到你的相册" :arrow="false">
					<u-switch></u-switch>
				</u-cell-item> -->
				<u-cell-group>
					<!-- 修改这个开关 -->
					<u-cell-item title="转发过滤手机号/微信号/二维码" :arrow="false">
						<u-switch v-model="filterContactInfo" @change="handleFilterContactInfoChange"></u-switch>
					</u-cell-item>
				</u-cell-group>
			</u-cell-group>

			<!-- 底部按钮 -->
			<!-- 		<view class="btn-wrapper">
				<u-button type="primary" @click="handleSubmit">完成</u-button>
			</view> -->
			<view class="safe-area-inset-bottom">
				<!-- <view class="btn-wrapper"> -->
				<u-button type="primary" @click="handleSubmit">完成</u-button>
				<!-- </view> -->
			</view>
		</view>

</template>

<script>
	export default {
		data() {
			return {
				show: false,
				tabList: [{
						name: "分享设置",
					},
					{
						name: "同步设置",
					},
				],
				currentTab: 0,
				value1: false,
				value2: false,
				value3: 0,
				value4: 0,
				value5: false,
				type: 0,
				priceType: "amount", // 改价类型：金额、比例、统一价、多价格
				priceMethod: "increase", // 改价方式：加价、减价
				roundToTwo: false, // 是否去掉小数点后两位
				amount: "", // 金额
				list: ['改价', '保留原样', '去掉原价'],
				listType: ['金额', '比例', '统一价', '多价格'],
				listFs: ['加价', '减价'],
				// 或者如下，也可以配置keyName参数修改对象键名
				// list: [{name: '未付款'}, {name: '待评价'}, {name: '已付款'}],
				current: 1,
				filterContactInfo: false,
			}
		},
		onLoad(options) {
			// 接收从自动转存页面传递过来的状态
			if (options.filterContactInfo) {
				this.filterContactInfo = options.filterContactInfo === '1';
				console.log('接收到过滤状态:', this.filterContactInfo);
			}
		},
		methods: {
			goBack() {
				uni.navigateBack()
			},
			showMore() {
				// 显示更多选项
			},
			handleTabChange(index) {
				this.currentTab = index
			},
			handleRecognizePrice() {
				// 处理从编码识别价格
			},
			handleEditText() {
				// 处理修改文案
			},
			handleTagCategory() {
				// 处理标签分类
			},
			handleTags() {
				// 处理标签
			},
			handleSpecs() {
				// 处理商品规格
			},
			handleVisibility() {
				// 处理可见性设置
			},
			// 过滤联系方式开关变化
			handleFilterContactInfoChange(value) {
				this.filterContactInfo = value;
			},

			// handleSubmit() {
			// 	// 处理提交
			// 	const data = {
			// 		priceType: this.priceType,
			// 		priceMethod: this.priceMethod,
			// 		roundNumber: this.roundNumber,
			// 		amount: this.amount
			// 	}
			// 	console.log('提交数据：', data)
			// },
			handleSubmit() {
				// 返回数据给父页面
				this.returnDataToParent();

				uni.showToast({
					title: '设置已保存',
					icon: 'success'
				});

				// 延迟返回
				setTimeout(() => {
					uni.navigateBack();
				}, 1500);
			},

			// 返回数据给父页面
			returnDataToParent() {
				// 获取当前页面的eventChannel
				const eventChannel = this.getOpenerEventChannel();
				if (eventChannel) {
					// 返回数据给上一页
					eventChannel.emit('acceptDataFromOpenedPage', {
						filterContactInfo: this.filterContactInfo
					});
				}
			},
			handleTo() {
				uni.navigateTo({
					url: "/subpages/shop/MerchandiseMaterials/priceControl/priceControl"
				})
			}

		}
	}
</script>

<style lang="scss" scoped>
	.btn-wrapper {
		padding: 0 20rpx;
	}



	.cell-page {
		padding-bottom: 20px;
		height: 800rpx;
		background-color: #f3f4f6;
	}

	.u-page {
		&__item {
			line-height: 60rpx;

			&__title {
				padding: 20px 25px;
				font-size: 15px;
			}
		}
	}

	.safe-area-inset-bottom {
		padding: 0 20rpx;
		height: env(safe-area-inset-bottom) -15rpx;
		background-color: #fff;
	}
</style>