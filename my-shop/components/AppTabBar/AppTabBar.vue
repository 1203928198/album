<template>
  <view v-if="navigation.visible && !keyboardHeight" class="app-tab-bar">
    <view v-for="item in items" :key="item.path" class="app-tab-item"
      :class="{ 'app-tab-item--active': activePath === item.path }"
      @tap="selectTab(item.path)">
      <view class="app-tab-icon-wrap">
        <image class="app-tab-icon" :src="activePath === item.path ? item.activeIcon : item.icon" mode="aspectFit" />
        <text v-if="item.path === mailboxPath && navigation.mailboxUnread > 0" class="app-tab-badge">{{ badgeText }}</text>
      </view>
      <text class="app-tab-label">{{ item.text }}</text>
    </view>
  </view>
</template>

<script>
import { APP_TABS, customTabBarState, navigateAppTab } from '@/utils/tabBar.js';

export default {
  props: { activePath: { type: String, required: true } },
  data() {
    return { items: APP_TABS, navigation: customTabBarState, keyboardHeight: 0, mailboxPath: 'pages/mailbox/mailbox' };
  },
  computed: {
    badgeText() { return this.navigation.mailboxUnread > 99 ? '99+' : String(this.navigation.mailboxUnread); }
  },
  mounted() {
    this._keyboardListener = event => { this.keyboardHeight = Number(event.height) || 0; };
    if (typeof uni.onKeyboardHeightChange === 'function') uni.onKeyboardHeightChange(this._keyboardListener);
  },
  beforeDestroy() {
    if (typeof uni.offKeyboardHeightChange === 'function') uni.offKeyboardHeightChange(this._keyboardListener);
  },
  methods: {
    selectTab(path) { if (path !== this.activePath) navigateAppTab(path); }
  }
};
</script>

<style scoped>
.app-tab-bar { position:fixed; left:0; right:0; bottom:0; z-index:990; display:flex; height:50px; padding-bottom:env(safe-area-inset-bottom); box-sizing:content-box; background:#fff; border-top:1px solid #eee; }
.app-tab-item { flex:1; min-width:0; display:flex; flex-direction:column; align-items:center; justify-content:center; color:#333; }
.app-tab-item--active { color:#45a3fd; }
.app-tab-icon-wrap { position:relative; height:27px; }
.app-tab-icon { display:block; width:26px; height:26px; }
.app-tab-label { margin-top:2px; font-size:10px; line-height:14px; white-space:nowrap; }
.app-tab-badge { position:absolute; top:-3px; left:19px; min-width:16px; height:16px; padding:0 4px; box-sizing:border-box; border-radius:9px; background:#f44; color:#fff; font-size:10px; line-height:16px; text-align:center; }
</style>
