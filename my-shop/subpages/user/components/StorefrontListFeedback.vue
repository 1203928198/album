<template>
  <view v-if="status.kind" class="storefront-list-feedback">
    <view class="storefront-list-status" :class="{ 'storefront-list-status--action':status.kind === 'error' || status.kind === 'more' }" @tap.stop="activate">
      <view v-if="status.kind === 'loading'" class="storefront-list-spinner"></view>
      <text>{{ status.text }}</text>
    </view>
    <StorefrontProductSkeleton v-if="status.skeleton" />
  </view>
</template>
<script>
import StorefrontProductSkeleton from './StorefrontProductSkeleton.vue';
export default {
  components:{StorefrontProductSkeleton},
  props:{status:{type:Object,default:()=>({})}},
  methods:{activate(){if(this.status.kind==='error'||this.status.kind==='more')this.$emit('retry');}}
};
</script>
<style scoped>
.storefront-list-feedback { width:100%; }
.storefront-list-status { min-height:64rpx; padding:24rpx 16rpx; display:flex; align-items:center; justify-content:center; gap:14rpx; font-size:25rpx; line-height:36rpx; color:#969ca6; text-align:center; }
.storefront-list-status--action { color:#3475f5; }
.storefront-list-spinner { width:26rpx; height:26rpx; box-sizing:border-box; border:3rpx solid #e2e8f0; border-top-color:#7b9cc8; border-radius:50%; flex-shrink:0; animation:storefront-list-spin .8s linear infinite; }
@keyframes storefront-list-spin { to { transform:rotate(360deg); } }
@media (prefers-reduced-motion:reduce) { .storefront-list-spinner { animation:none; } }
</style>
