<template>
	<view class="batch-edit">
		<view class="content">
			<view style="padding: 20rpx 30rpx">
				<view class="price-setting">
					<u-cell-group>
						<u-subsection :list="list" :current="1"></u-subsection>
					</u-cell-group>
					<view class="price-type">
						<view class="type-title">改价类型</view>
						<u-subsection mode="button" :list="listType" :current="1"></u-subsection>
					</view>
					<view class="price-method">
						<view class="method-title">改价方式</view>
						<u-subsection :list="listFs" :current="1"></u-subsection>
					</view>
					<view class="price-options">
						<u-checkbox v-model="roundToTwo">去掉小数点后两位</u-checkbox>
					</view>
					<view class="price-input">
						<text>请填写金额（选填）</text>
						<u-input prefixIcon="search" prefixIconStyle="font-size: 22px;color: #909399" v-model="amount" type="number"
							placeholder="请输入金额"></u-input>
					</view>
				</view>
			</view>
			<u-cell-group>
				<u-cell-item title="文案" :arrow="true">
				</u-cell-item>
				<u-cell-item title="标签类型" :arrow="true">
					自定义标签
				</u-cell-item>
				<u-cell-item title="标签" :arrow="false">
					无
				</u-cell-item>
				<u-cell-item title="商品规格" :arrow="false">
					无
				</u-cell-item>
				<u-cell-item title="是否可见" :arrow="false">
					无
				</u-cell-item>
			</u-cell-group>

		</view>

		<!-- 底部按钮 -->
		<view class="btn-wrapper">
			<u-button type="primary" @click="handleSubmit">完成</u-button>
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
				current: 1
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
			handleSubmit() {
				// 处理提交
				const data = {
					priceType: this.priceType,
					priceMethod: this.priceMethod,
					roundNumber: this.roundNumber,
					amount: this.amount
				}
				console.log('提交数据：', data)
			}
		}
	}
</script>

<style lang="scss" scoped>
	.setting-list {
		height: 800rpx;

		.setting-item {
			display: flex;
			align-items: center;
			height: 180rpx;
			gap: 30rpx;

			&+.setting-item {
				border-top: 1px solid #eee;
			}

			.icon {
				width: 60rpx;
				height: 60rpx;
				background-color: #f0f0f0;
				display: none;
			}

			.left {
				flex: 1;
				overflow: hidden;

				.title {
					font-size: 32rpx;
					color: #333;
				}

				.desc {
					font-size: 24rpx;
					color: #999;
					margin-top: 20rpx;
				}
			}

			.right {
				input {
					width: 100rpx;
					background-color: #f0f0f0;
					text-align: center;
				}
			}
		}
	}

	.btn-wrapper {
		margin-top: 40rpx;
		padding: 0 20rpx;
	}

	.safe-area-inset-bottom {
		height: env(safe-area-inset-bottom);
		background-color: #fff;
	}

	.price-setting {
		.title {
			font-size: 32rpx;
			font-weight: bold;
			margin-bottom: 30rpx;
		}

		.price-type,
		.price-method {
			margin-bottom: 30rpx;

			.type-title,
			.method-title {
				font-size: 28rpx;
				margin-bottom: 20rpx;
			}

			::v-deep .u-radio-group {
				display: flex;
				flex-wrap: wrap;
				gap: 20rpx;
			}
		}

		.price-options {
			margin-bottom: 30rpx;
		}

		.price-input {
			margin-bottom: 40rpx;

			text {
				font-size: 28rpx;
				color: #666;
				margin-bottom: 10rpx;
				display: block;
			}
		}
	}

	.btn-wrapper {
		padding: 0 20rpx;
	}

	.safe-area-inset-bottom {
		height: env(safe-area-inset-bottom);
		background-color: #fff;
	}
</style>