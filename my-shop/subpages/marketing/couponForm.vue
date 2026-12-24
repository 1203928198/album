<template><MarketingEditor ref="editor" v-if="ready" category="COUPON" :item-id="id" :copy-from="copyFrom" @done="done"/></template>
<script>
import MarketingEditor from './components/MarketingEditor.vue';
export default {components:{MarketingEditor},data(){return{ready:false,id:null,copyFrom:null};},onLoad(query){this.id=query.id||null;this.copyFrom=query.copyFrom||null;this.ready=true;},onShow(){if(this.$refs.editor)this.$refs.editor.clearProductHandler();},methods:{done(saved){if(saved && saved.id)uni.redirectTo({url:'/subpages/marketing/share?merchant=1&created=1&category='+saved.category+'&id='+saved.id});else uni.navigateBack();}}};
</script>
