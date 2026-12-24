<template>
	<view class="app-primary-page">
		<CartContent class="cart-page-content" :show-tab-bar="true" :page-show-version="cartPageShowVersion" ref="cartContent" />
		<AppTabBar active-path="pages/ShoppingCart/ShoppingCart" />
	</view>
</template>

<script>
	import CartContent from '@/components/CartContent/CartContent.vue';
	import cartPageOptions from '@/utils/cartPageOptions.js';

	export default {
		mixins: [cartPageOptions],
		components: {
			CartContent
		}
	};
</script>

<style scoped>
.cart-page-content { display: flex; flex-direction: column; flex: 1; height: 100%; min-height: 0; }
</style>
