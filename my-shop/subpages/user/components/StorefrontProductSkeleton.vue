<template>
  <view class="storefront-product-skeleton" aria-hidden="true">
    <view class="skeleton-heading"></view>
    <view class="skeleton-products">
      <view v-for="i in 6" :key="i" class="skeleton-product"><view class="skeleton-photo"></view><view class="skeleton-line"></view><view class="skeleton-line skeleton-line--short"></view></view>
    </view>
  </view>
</template>
<script>
export default { name:'StorefrontProductSkeleton' };
</script>
<style scoped>
.storefront-product-skeleton { padding:24rpx 0; animation:storefront-skeleton-breathe 1.8s ease-in-out infinite; }
.skeleton-heading { width:100rpx; height:28rpx; border-radius:6rpx; background:#eef1f5; margin-bottom:24rpx; }
.skeleton-products { display:flex; flex-wrap:wrap; margin:0 -8rpx; }
.skeleton-product { width:33.3333%; padding:0 8rpx 26rpx; box-sizing:border-box; }
.skeleton-photo { width:100%; padding-top:100%; border-radius:12rpx; background:#f2f4f7; }
.skeleton-line { height:18rpx; margin-top:14rpx; border-radius:5rpx; background:#eef1f5; }
.skeleton-line--short { width:55%; }
@keyframes storefront-skeleton-breathe { 0%,100% { opacity:1; } 50% { opacity:.55; } }
@media (prefers-reduced-motion:reduce) { .storefront-product-skeleton { animation:none; } }
</style>
