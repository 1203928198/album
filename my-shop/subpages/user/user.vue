<template>
  <page-meta :page-style="'overflow:' + (shopScrollLocked ? 'hidden' : 'visible')" />
  <view class="original-shop-page"><ShopPage ref="shop" @page-scroll-lock="shopScrollLocked=$event" /></view>
</template>

<script>
import ShopPage from './ShopPage.vue';
import { forwardShopPageHook } from './storefrontPageHooks.js';

// 原店铺路由保留，和新版店铺 Tab 共用同一个业务组件。
export default {
  components: { ShopPage },
  data() { return { shopScrollLocked:false }; },
  onLoad(query) { this._shopHooks = [['onLoad', query || {}]]; },
  mounted() {
    this.$nextTick(() => {
      this._shopMounted = true;
      const pending = this._shopHooks || [];
      this._shopHooks = [];
      pending.forEach(([name, value]) => this.forwardShopHook(name, value));
    });
  },
  onShow() { this.forwardShopHook('onShow'); },
  onReady() { this.forwardShopHook('onReady'); },
  onHide() { this.forwardShopHook('onHide'); },
  onUnload() { this.forwardShopHook('onUnload'); this._shopMounted = false; this._shopHooks = []; },
  onPullDownRefresh() { return this.forwardShopHook('onPullDownRefresh'); },
  onShareAppMessage(event) { return this.forwardShopHook('onShareAppMessage', event); },
  methods: {
    forwardShopHook(name, value) {
      if (!this._shopMounted) {
        (this._shopHooks || (this._shopHooks = [])).push([name, value]);
        return;
      }
      return forwardShopPageHook(this.$refs.shop, name, value);
    }
  }
};
</script>

<style scoped>
.original-shop-page { height:100vh; }
</style>
