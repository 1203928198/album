<template>
  <page-meta :page-style="'overflow:' + (shopScrollLocked ? 'hidden' : 'visible')" />
  <view class="storefront-tab-page">
    <ShopPage v-if="accountId" :key="shopRevision" ref="shop" storefront-mode @page-scroll-lock="shopScrollLocked=$event" @storefront-login-success="syncStorefrontAccount" />
    <view v-else-if="authState === 'pending'" class="storefront-pending">
      <StorefrontHeader loading :status-bar-height="statusBarHeight" />
      <view class="storefront-pending-content">
        <view class="storefront-pending-search"></view>
        <view class="storefront-pending-tabs"><view v-for="i in 4" :key="i"></view></view>
        <view v-if="authSlow" class="storefront-auth-slow"><text>登录状态确认较慢，请稍候</text><text @tap="showLoginGuide=true">选择登录方式</text></view>
        <view v-else class="loading-container"><u-loading mode="circle" size="36" color="#3475f5"></u-loading><text class="loading-text">加载中...</text></view>
      </view>
    </view>
    <view v-else class="storefront-guest">
      <StorefrontHeader title="登录后管理店铺" :status-bar-height="statusBarHeight" @action="showLoginGuide=true" />
      <view class="storefront-login" @tap="showLoginGuide=true"><u-icon name="bag" size="68" color="#92a2ba" /><text>登录后查看你的店铺和商品</text><button>立即登录</button></view>
    </view>
    <LoginGuide :visible="showLoginGuide" title="登录店铺" description="登录后即可管理自己的店铺和商品" :show-close="true" :show-jiguang-login="true" @close="showLoginGuide=false" @login-success="syncStorefrontAccount" />
    <AppTabBar active-path="subpages/user/storefront" />
  </view>
</template>

<script>
import ShopPage from './ShopPage.vue';
import StorefrontHeader from './components/StorefrontHeader.vue';
import LoginGuide from '@/components/LoginGuide/LoginGuide.vue';
import { getCurrentUserId } from '@/utils/contact.js';
import { forwardShopPageHook } from './storefrontPageHooks.js';

// 商品列表、置顶、搜索、装修配置、分享和所有商品操作共用原店铺组件。
// 页面生命周期显式转交，保证返回编辑/发布页后的刷新以及离开时的清理仍然执行。
export default {
  components: { ShopPage, StorefrontHeader, LoginGuide },
  data() {
    // 同步读取当前账号，已登录用户的首帧就进入自己的店铺，避免先渲染登录入口。
    const accountId = uni.getStorageSync('token') ? String(getCurrentUserId() || '') : '';
    return { accountId, authState:accountId ? 'ready' : 'pending', authSlow:false, shopRevision:0, showLoginGuide:false, shopScrollLocked:false, statusBarHeight:uni.getSystemInfoSync().statusBarHeight || 0 };
  },
  onLoad() {
    this._storefrontDisposed = false;
    this.bindStorefrontAuth();
    this.syncStorefrontAccount();
  },
  mounted() {
    this.$nextTick(() => {
      this._shopMounted = true;
      this.flushShopHooks();
    });
  },
  onShow() {
    const changed = this.syncStorefrontAccount();
    if (!changed || !this._shopMounted) this.forwardShopHook('onShow');
    // 使用原店铺的完整返回恢复逻辑，刷新编辑、发布、装修等页面的变更。
    if (this._storefrontShown && this.$refs.shop && this.$refs.shop.backgroundTasksStarted) this.forwardShopHook('onShow1');
    this._storefrontShown = true;
  },
  onReady() { this.forwardShopHook('onReady'); },
  onHide() { this.forwardShopHook('onHide'); },
  onUnload() {
    this.releaseStorefrontAuth();
    this.forwardShopHook('onUnload');
    this._shopMounted = false;
    this._shopHooks = [];
  },
  beforeDestroy() { this.releaseStorefrontAuth(); },
  onShareAppMessage(event) { return this.forwardShopHook('onShareAppMessage', event); },
  methods: {
    bindStorefrontAuth() {
      if (this._storefrontAuthHandlers) return;
      this._storefrontAuthHandlers = {
        APP_TAB_LEAVING: event => {
          if (event && event.from === 'subpages/user/storefront') this.forwardShopHook('onHide');
        },
        APP_TAB_NAVIGATION_FAILED: event => {
          if (event && event.from === 'subpages/user/storefront') {
            this.forwardShopHook('onShow');
            if (this.$refs.shop && this.$refs.shop.backgroundTasksStarted) this.forwardShopHook('onShow1');
          }
        },
        AUTH_READY: () => this.syncStorefrontAccount(),
        // 失败事件发生在 App 清理 in_progress 标志之前，须明确结束等待。
        SILENT_LOGIN_FAILED: () => this.syncStorefrontAccount({ settled:true }),
        ACCOUNT_CONTEXT_CHANGED: () => {
          this.syncStorefrontAccount();
          // 切换账号会先清理旧会话再写入新会话，在本轮写入结束后再次读取。
          this.$nextTick(() => { if (!this._storefrontDisposed) this.syncStorefrontAccount(); });
        }
      };
      Object.keys(this._storefrontAuthHandlers).forEach(event => uni.$on(event, this._storefrontAuthHandlers[event]));
    },
    releaseStorefrontAuth() {
      this._storefrontDisposed = true;
      if (this._storefrontAuthTimer) clearTimeout(this._storefrontAuthTimer);
      this._storefrontAuthTimer = null;
      Object.keys(this._storefrontAuthHandlers || {}).forEach(event => uni.$off(event, this._storefrontAuthHandlers[event]));
      this._storefrontAuthHandlers = null;
    },
    syncStorefrontAccount(options = {}) {
      if (this._storefrontDisposed) return false;
      options = options || {};
      const token = uni.getStorageSync('token') || '';
      const id = token ? String(getCurrentUserId() || '') : '';
      const pending = !id && !options.settled && (!!uni.getStorageSync('__silent_login_in_progress__') || !!token);
      this.authState = id ? 'ready' : (pending ? 'pending' : 'guest');
      if (!pending) {
        this.authSlow = false;
        if (this._storefrontAuthTimer) clearTimeout(this._storefrontAuthTimer);
        this._storefrontAuthTimer = null;
      } else if (!this._storefrontAuthTimer && !options.checkOnly) {
        this._storefrontAuthTimer = setTimeout(() => {
          this._storefrontAuthTimer = null;
          if (this._storefrontDisposed) return;
          this.syncStorefrontAccount({ checkOnly:true });
          this.authSlow = this.authState === 'pending';
        }, 8000);
      }
      this.showLoginGuide = false;
      // 同一账号仅更新 token 时保留组件、商品和滚动位置。
      const changed = this._accountToken === undefined || id !== this.accountId;
      this._accountToken = token;
      if (!changed) return false;
      if (this.$refs.shop) forwardShopPageHook(this.$refs.shop, 'onUnload');
      this.accountId = id;
      this.shopScrollLocked = false;
      this.shopRevision++;
      this._storefrontShown = false;
      this._shopHooks = id ? [['onLoad', {}]] : [];
      if (id && this._shopMounted) this._shopHooks.push(['onShow'], ['onReady']);
      this.$nextTick(() => this.flushShopHooks());
      return true;
    },
    flushShopHooks() {
      if (!this._shopMounted || !this.$refs.shop) return;
      const pending = this._shopHooks || [];
      this._shopHooks = [];
      pending.forEach(([name, value]) => forwardShopPageHook(this.$refs.shop, name, value));
    },
    forwardShopHook(name, value) {
      if (!this.accountId) return;
      if (!this._shopMounted || !this.$refs.shop) {
        (this._shopHooks || (this._shopHooks = [])).push([name, value]);
        return;
      }
      return forwardShopPageHook(this.$refs.shop, name, value);
    }
  }
};
</script>

<style scoped>
.storefront-tab-page { height:100vh; overflow:hidden; background:#fff; }
.storefront-pending, .storefront-guest { height:calc(100vh - 50px - env(safe-area-inset-bottom)); overflow:auto; display:flex; flex-direction:column; }
.storefront-pending-content { flex:1 0 auto; border-radius:40rpx 40rpx 0 0; background:#fff; padding:24rpx 30rpx 160rpx; box-sizing:border-box; }
.storefront-pending-search { height:74rpx; border-radius:40rpx; background:#f5f7fa; margin-bottom:20rpx; }
.storefront-pending-tabs { height:90rpx; display:flex; align-items:flex-start; gap:28rpx; }
.storefront-pending-tabs>view { width:58rpx; height:26rpx; margin-top:18rpx; border-radius:6rpx; background:#eef1f5; }
.storefront-auth-slow { padding-top:60rpx; font-size:25rpx; color:#8c929b; display:flex; flex-direction:column; align-items:center; gap:18rpx; }
.storefront-auth-slow>text:last-child { color:#3475f5; padding:12rpx; }
.storefront-login { flex:1 0 auto; min-height:320rpx; border-radius:40rpx 40rpx 0 0; background:#fff; display:flex; flex-direction:column; align-items:center; gap:24rpx; padding:60rpx 24rpx; color:#7d899b; font-size:26rpx; box-sizing:border-box; }
.storefront-login button { background:#43bb77; color:#fff; font-size:28rpx; padding:0 50rpx; border-radius:40rpx; }
.loading-container { padding:40rpx 0; display:flex; flex-direction:column; align-items:center; justify-content:center; color:#999; }
.loading-container .loading-text { margin-top:20rpx; font-size:24rpx; color:#999; }
</style>
