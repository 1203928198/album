<template><MarketingEditor ref="editor" v-if="ready" :category="category" :item-id="id" :copy-from="copyFrom" :initial-product-id="productId" @done="done"/></template>
<script>
import MarketingEditor from './components/MarketingEditor.vue';
export default {components:{MarketingEditor},data(){return{ready:false,category:'PROMOTION',id:null,copyFrom:null,productId:null};},onLoad(query){this.category=query.category==='SECKILL'?'SECKILL':'PROMOTION';this.id=query.id||null;this.copyFrom=query.copyFrom||null;this.productId=query.productId||null;this.ready=true;},onShow(){if(this.$refs.editor)this.$refs.editor.clearProductHandler();},methods:{done(saved){if(saved && saved.id)uni.redirectTo({url:'/subpages/marketing/share?merchant=1&created=1&category='+saved.category+'&id='+saved.id});else uni.navigateBack();}}};
</script>
