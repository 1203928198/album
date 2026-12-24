<template>
	<CartContent :show-tab-bar="false" :page-show-version="cartPageShowVersion" ref="cartContent" />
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
