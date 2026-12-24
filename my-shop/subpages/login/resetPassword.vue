<template>
  <view class="reset-page">
    <u-navbar title="找回密码" :border-bottom="false" />
    <view class="reset-form">
      <text class="reset-title">重设登录密码</text>
      <text class="reset-note">使用账号绑定的手机号验证，完成后需重新登录。</text>
      <input v-model="phone" type="number" maxlength="11" placeholder="请输入绑定的手机号" :disabled="submitting" />
      <view class="code-row">
        <input v-model="code" type="number" maxlength="6" placeholder="请输入6位验证码" :disabled="submitting" />
        <button :disabled="sending || countdown > 0 || submitting" @click="sendCode">{{ countdown ? countdown + '秒后重发' : '获取验证码' }}</button>
      </view>
      <input v-model="password" password maxlength="20" placeholder="新密码，6-20位" :disabled="submitting" />
      <input v-model="confirmation" password maxlength="20" placeholder="再次输入新密码" :disabled="submitting" />
      <text v-if="error" class="error">{{ error }}</text>
      <button class="submit" :disabled="submitting" @click="submit">{{ submitting ? '正在提交…' : '确认重设密码' }}</button>
    </view>
  </view>
</template>
<script>
import { clearAccountContext, invalidateSavedAccount } from '@/utils/accountSessions.js';
export default {
  data() { return { phone:'', code:'', password:'', confirmation:'', sending:false, submitting:false, countdown:0, error:'', timer:null }; },
  onLoad(query) { if (query && /^1[3-9]\d{9}$/.test(query.phone || '')) this.phone = query.phone; },
  onUnload() { if (this.timer) clearInterval(this.timer); this.password = ''; this.confirmation = ''; this.code = ''; },
  methods: {
    async sendCode() {
      if (this.sending || this.countdown || this.submitting) return;
      this.error = '';
      if (!/^1[3-9]\d{9}$/.test(this.phone)) { this.error = '请输入正确的手机号'; return; }
      this.sending = true;
      try {
        const result = await this.$post('/user/auth/password-reset/code', { phone:this.phone }, { showLoading:false, showError:false });
        if (!result || result.code !== 200) throw new Error(result && (result.message || result.msg) || '发送失败，请稍后重试');
        uni.showToast({ title:'若手机号已注册，验证码将发送至该手机', icon:'none' });
        this.countdown = 60;
        this.timer = setInterval(() => { if (--this.countdown <= 0) { clearInterval(this.timer); this.timer = null; } }, 1000);
      } catch (error) { this.error = error.message || '发送失败，请稍后重试'; }
      finally { this.sending = false; }
    },
    async submit() {
      if (this.submitting) return;
      this.error = '';
      if (!/^1[3-9]\d{9}$/.test(this.phone) || !/^\d{6}$/.test(this.code)) { this.error = '请填写正确的手机号和6位验证码'; return; }
      if (this.password.length < 6 || this.password.length > 20) { this.error = '密码长度必须在6-20位之间'; return; }
      if (this.password !== this.confirmation) { this.error = '两次输入的密码不一致'; return; }
      this.submitting = true;
      try {
        const result = await this.$post('/user/auth/password-reset', { phone:this.phone, code:this.code, newPassword:this.password }, { showLoading:false, showError:false });
        if (!result || result.code !== 200) throw new Error(result && (result.message || result.msg) || '密码重设失败');
        const userId = String(result.data);
        invalidateSavedAccount(userId);
        if (String(uni.getStorageSync('id')) === userId) {
          uni.$emit('APP_SESSION_EXPIRING');
          clearAccountContext();
          uni.$emit('APP_SESSION_EXPIRED');
        }
        this.password = ''; this.confirmation = ''; this.code = '';
        uni.showToast({ title:'密码已重设，请重新登录', icon:'none' });
        uni.reLaunch({ url:'/subpages/login/login' });
      } catch (error) { this.error = error.message || '密码重设失败，请重试'; }
      finally { this.submitting = false; }
    }
  }
};
</script>
<style scoped>
.reset-page{min-height:100vh;background:#f6f7fa}.reset-form{padding:48rpx 40rpx}.reset-title{display:block;font-size:40rpx;font-weight:600}.reset-note{display:block;color:#777;font-size:25rpx;margin:20rpx 0 36rpx}.reset-form input{height:96rpx;padding:0 24rpx;background:#fff;border-radius:12rpx;margin-bottom:24rpx;font-size:28rpx;box-sizing:border-box}.code-row{display:flex;gap:16rpx}.code-row input{flex:1;min-width:0}.code-row button{font-size:25rpx;line-height:96rpx;height:96rpx;padding:0 18rpx;background:#e9f0ff;color:#3576f5}.submit{margin-top:32rpx;background:#3576f5;color:#fff;font-size:30rpx}.error{display:block;color:#c54141;font-size:26rpx}
</style>
