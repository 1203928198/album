<template>
  <view class="account-page">
    <view class="account-heading"><text @click="goBack">返回</text><text>切换账号</text><text @click="editing = !editing">{{editing ? '完成' : '编辑'}}</text></view>
    <view class="account-title">轻触头像切换账号</view>
    <view v-for="account in accounts" :key="account.id" class="account-row" @click="switchTo(account)">
      <image v-if="account.avatarUrl" :src="account.avatarUrl" class="account-avatar" mode="aspectFill" />
      <view v-else class="account-avatar account-placeholder"><u-icon name="account-fill" size="48" color="#9aa7b7" /></view>
      <view class="account-name"><text>{{account.nickname}}</text><text class="account-id">ID {{account.id}}</text></view>
      <text v-if="String(account.id) === currentId" class="account-current">当前使用</text>
      <text v-else-if="editing" class="account-remove" @click.stop="remove(account)">移除</text>
      <text v-else-if="!account.token" class="account-expired">需重新登录</text>
    </view>
    <view class="account-row account-add" @click="addAccount"><u-icon name="plus" size="40" color="#8592a4" /><text>添加账号</text></view>
    <view class="account-help">账号信息仅保存在本机；移除不会删除账号。</view>
  </view>
</template>
<script>
import { readSavedAccounts, rememberCurrentAccount, clearAccountContext, activateSavedAccount, invalidateSavedAccount, removeSavedAccount } from '@/utils/accountSessions.js';
import { resetLoginRedirectFlag } from '@/utils/http.js';
import { setPostLoginRedirect } from '@/utils/login-redirect.js';
import { unbindJpushDevice, bindJpushDevice } from '@/utils/jpush.js';
export default {
  data() { return { accounts: [], currentId: '', editing: false, switching: false }; },
  onShow() { rememberCurrentAccount(); this.reload(); },
  methods: {
    reload() { this.accounts = readSavedAccounts(); this.currentId = String(uni.getStorageSync('id') || ''); },
    goBack() { const pages = getCurrentPages(); if (pages.length > 1) uni.navigateBack(); else uni.switchTab({url:'/pages/mine/mine'}); },
    async switchTo(account) {
      if (this.editing || this.switching || String(account.id) === this.currentId) return;
      if (!account.token) return this.addAccount();
      this.switching = true;
      try {
        const epoch = Number(uni.getStorageSync('__account_epoch__') || 0);
        // Validate the selected token without changing or refreshing the active account.
        const res = await this.$get('/user/profile', {}, {authToken:account.token,skipAuthRedirect:true,showLoading:true,showError:false});
        if (!res || res.code !== 200 || String(res.data && (res.data.userId || res.data.id) || '') !== String(account.id)) throw new Error('账号信息不匹配，请重新登录');
        if (epoch !== Number(uni.getStorageSync('__account_epoch__') || 0)) return;
        unbindJpushDevice();
        if (this.$websocket) this.$websocket.disconnect();
        activateSavedAccount(account, res.data);
        resetLoginRedirectFlag();
        if (this.$store) { this.$store.commit('resetAccountState'); this.$store.commit('address/SET_ADDRESS_LIST', []); }
        bindJpushDevice();
        uni.reLaunch({url:'/pages/mine/mine'});
      } catch (e) {
        if (Number(e.code) === 401) { invalidateSavedAccount(account.id); this.reload(); }
        uni.showToast({title: Number(e.code) === 401 ? '该账号已过期，请重新登录' : (e.message || '切换失败，请重试'),icon:'none'});
      } finally { this.switching = false; }
    },
    addAccount() {
      if (this.switching) return;
      rememberCurrentAccount();
      unbindJpushDevice();
      if (this.$websocket) this.$websocket.disconnect();
      clearAccountContext();
      resetLoginRedirectFlag();
      if (this.$store) { this.$store.commit('resetAccountState'); this.$store.commit('address/SET_ADDRESS_LIST', []); }
      setPostLoginRedirect('/subpages/account/switchAccount');
      uni.reLaunch({url:'/subpages/login/login'});
    },
    remove(account) { try { removeSavedAccount(account.id); this.reload(); } catch(e) { uni.showToast({title:e.message,icon:'none'}); } }
  }
};
</script>
<style scoped>
.account-page { padding-top:calc(30rpx + var(--status-bar-height, 0px)) !important; }
.account-page{min-height:100vh;background:#f4f6f9;padding:30rpx;box-sizing:border-box}.account-heading{display:flex;justify-content:space-between;align-items:center;padding:40rpx 0 30rpx;font-size:28rpx}.account-title{text-align:center;font-size:34rpx;font-weight:600;margin:60rpx 0}.account-row{display:flex;align-items:center;gap:22rpx;min-height:140rpx;background:#fff;border-radius:18rpx;padding:20rpx 28rpx;margin-bottom:20rpx;box-sizing:border-box}.account-avatar{width:86rpx;height:86rpx;border-radius:50%;flex-shrink:0}.account-placeholder{display:flex;align-items:center;justify-content:center;background:#edf1f6}.account-name{flex:1;display:flex;flex-direction:column;font-size:29rpx}.account-id{font-size:22rpx;color:#9aa3b2;margin-top:10rpx}.account-current{color:#30ad77;font-size:24rpx}.account-expired{font-size:24rpx;color:#999}.account-remove{color:#e25050;font-size:25rpx;padding:20rpx}.account-add{justify-content:center;color:#68778d}.account-help{font-size:24rpx;color:#999;text-align:center;margin-top:30rpx}
</style>
