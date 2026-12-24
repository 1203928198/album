<template>
	<view class="faq-container">
		<view class="faq-list">
			<view class="faq-item" v-for="(item, index) in faqList" :key="index">
				<view class="faq-question" @click="toggleItem(index)">
					<text class="question-text">{{ item.question }}</text>
					<u-icon :name="item.expanded ? 'arrow-up' : 'arrow-down'" size="28" color="#999"></u-icon>
				</view>
				<view class="faq-answer" v-if="item.expanded">
					<text>{{ item.answer }}</text>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
export default {
	data() {
		return {
			faqList: [
				{
					question: '什么是云空间？',
					answer: '云空间是您在平台上用于存储商品图片、视频等素材的在线存储空间。每位用户注册时会获得默认的免费存储空间。',
					expanded: false
				},
				{
					question: '云空间容量不够了怎么办？',
					answer: '您可以通过以下方式增加空间：1. 升级会员套餐，不同等级的会员享有不同的云空间容量；2. 定期清理不需要的图片和素材，释放已有空间。',
					expanded: false
				},
				{
					question: '清理图片后会影响商品吗？',
					answer: '清理后，商品图片将无法正常加载或显示。清理前请仔细确认是否仍需这些图片。',
					expanded: false
				},
				{
					question: '回收站里的文件会保留多久？',
					answer: '回收站中的文件将保留30天。30天后将被自动永久删除，届时将无法恢复。建议您在清理后及时检查回收站，确认没有误删的文件。',
					expanded: false
				},
				{
					question: '自动清理功能是怎么工作的？',
					answer: '开启自动清理后，系统会每3天自动执行一次清理任务。您可以设置保留时间（如最近6个月的图片不清理）和排除特定商品。自动清理的图片也会先进入回收站。',
					expanded: false
				},
				{
					question: '如何查看我的云空间使用情况？',
					answer: '进入"云空间清理"页面即可查看当前的存储空间概览，包括已用空间、总容量、可清理空间等信息。',
					expanded: false
				},
				{
					question: '为什么有些图片标记为"不可清理"？',
					answer: '不可清理的图片包括：正在上架销售中的商品主图和详情图、最近有访客浏览的商品图片等。这些图片正在使用中，清理它们会影响商品展示。',
					expanded: false
				},
				{
					question: '误删了文件怎么办？',
					answer: '如果文件还在回收站中（30天内），您可以进入回收站选择文件并点击"恢复"按钮。文件会恢复到原来的位置。如果已超过30天或已从回收站永久删除，则无法恢复。',
					expanded: false
				}
			]
		}
	},
	methods: {
		toggleItem(index) {
			this.faqList[index].expanded = !this.faqList[index].expanded
		}
	}
}
</script>

<style lang="scss" scoped>
.faq-container {
	min-height: 100vh;
	background: #f5f5f5;
	padding: 20rpx;
}

.faq-list {
	.faq-item {
		background: #fff;
		border-radius: 16rpx;
		margin-bottom: 16rpx;
		overflow: hidden;

		.faq-question {
			display: flex;
			align-items: center;
			justify-content: space-between;
			padding: 30rpx;

			.question-text {
				flex: 1;
				font-size: 30rpx;
				color: #333;
				font-weight: 500;
				margin-right: 20rpx;
			}
		}

		.faq-answer {
			padding: 0 30rpx 30rpx;
			font-size: 26rpx;
			color: #666;
			line-height: 1.8;
			border-top: 1rpx solid #f0f0f0;
			padding-top: 24rpx;
		}
	}
}
</style>
