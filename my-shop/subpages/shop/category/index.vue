<template>
	<view class="page-container">
		<u-cell-group>
			<u-cell-item title="小分类管理" @click.native="navigateTo(`/subpages/shop/category/second?userId=${userId}`)"></u-cell-item>
			<u-cell-item title="大分类管理" @click.native="navigateTo(`/subpages/shop/category/first?userId=${userId}`)"></u-cell-item>
		</u-cell-group>
	</view>
</template>

<script>
	export default {
		components: {},
		data() {
			return {
				userId:null
			};
		},
		methods: {
			navigateTo(url) {
				uni.navigateTo({
					url,
				});
			},
		},
		onLoad(query) {
			if (query.userId) {
				// 传递的id 是 用户的id，
				this.userId = query.userId;
				console.log(this.userId);
			}
		},
	};
</script>

<style scoped lang="scss"></style>
