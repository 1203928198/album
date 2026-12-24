<template>
  <view class="transfer-options">
    <picker v-if="showCode" :range="codeLabels" :value="codeIndex" @change="changeCode">
      <view class="option-row"><text>货号处理</text><text>{{codeLabels[codeIndex]}} ›</text></view>
    </picker>
    <picker v-if="showVisibility" :range="visibilityLabels" :value="privateIndex" @change="changeVisibility">
      <view class="option-row"><text>谁可以看</text><text>{{visibilityLabels[privateIndex]}} ›</text></view>
    </picker>
    <picker :range="scheduleLabels" :value="scheduleIndex" @change="changeSchedule">
      <view class="option-row"><text>定时下架</text><text>{{scheduleLabels[scheduleIndex]}} ›</text></view>
    </picker>
    <view v-if="settings.scheduleOption === 'custom'" class="custom-time">
      <picker mode="date" :value="customDate" @change="changeDate"><text>{{customDate}} ›</text></picker>
      <picker mode="time" :value="customClock" @change="changeClock"><text>{{customClock}} ›</text></picker>
    </view>
  </view>
</template>
<script>
// 小程序里组件是独立模块
const DOWN_SCHEDULE_OPTIONS = [
  { label: '不设置', value: 'none' },
  { label: '3天后', value: '3' },
  { label: '7天后', value: '7' },
  { label: '30天后', value: '30' },
  { label: '自定义', value: 'custom' }
];

function formatScheduleTime(date) {
  // 【2026-11-01 合并 master 时迁移的白屏修复】
  // 原文是 String(n).padStart(2, '0')：padStart 同样会被 babel（@vue/app useBuiltIns:'usage'）
  // 注入 core-js 的 es.string.pad-start polyfill 引用，而 shop 分包 vendor 里可能没有该模块
  // （根因与实测见 babel.config.js「小程序分包白屏」踩坑记录）。
  // 这里改为手工补零，写法上不触发 polyfill；对 0~99 的取值范围行为完全等价。
  const pad = n => (n < 10 ? '0' : '') + n;
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

export default {
  name: 'ProductTransferOptions',
  props: {
    value: { type: Object, default: () => ({}) },
    showCode: { type: Boolean, default: true },
    showVisibility: { type: Boolean, default: true }
  },
  data() {
    return {
      codeLabels: ['复制好友货号', '不复制货号', '自动生成货号'],
      codeValues: ['copy', 'none', 'generate'],
      visibilityLabels: ['公开：所有人可见', '私密：仅自己可见'],
      scheduleOptions: DOWN_SCHEDULE_OPTIONS
    };
  },
  computed: {
    settings() {
      return Object.assign({ codeStrategy: 'copy', visibility: '0', scheduleOption: 'none', customTime: '' }, this.value);
    },
    // 【2026-11-01 合并 master 时迁移的白屏修复｜原写法在 utils/productTransferOptions.js 里】
    // 合并 master 时对方把该 util 内联进了本组件并删掉了 util，同时把两处写法还原成
    // indexOf / findIndex —— 这两个调用会被 babel useBuiltIns:'usage' 注入
    // core-js/modules/es.array.index-of.js、es.array.find-index.js 引用；
    // 该类 polyfill 若因「主包也在用」只落在主包 vendor，shop 分包运行时 require 到 undefined，
    // 本组件一执行就抛错 → 发布商品页白屏（根因与实测见 babel.config.js 踩坑记录）。
    // 因此把当初的修法迁移到这里：改用普通 for 循环，写法上不触发 polyfill。
    codeIndex() {
      const v = this.settings.codeStrategy;
      for (let i = 0; i < this.codeValues.length; i++) {
        if (this.codeValues[i] === v) return i;
      }
      return 0; // 找不到时返回 0，与原 Math.max(0, -1) 等价
    },
    privateIndex() {
      return String(this.settings.visibility) === '1' ? 1 : 0;
    },
    scheduleLabels() {
      return this.scheduleOptions.map(x => x.label);
    },
    scheduleIndex() {
      const v = this.settings.scheduleOption;
      for (let i = 0; i < this.scheduleOptions.length; i++) {
        if (this.scheduleOptions[i].value === v) return i;
      }
      return 0; // 找不到时返回 0，与原 Math.max(0, -1) 等价
    },
    customDate() {
      return (this.settings.customTime || formatScheduleTime(new Date())).slice(0, 10);
    },
    customClock() {
      return this.settings.customTime ? this.settings.customTime.slice(11, 16) : '18:00';
    }
  },
  methods: {
    change(patch) {
      this.$emit('input', Object.assign({}, this.settings, patch));
    },
    changeCode(e) {
      this.change({ codeStrategy: this.codeValues[Number(e.detail.value)] });
    },
    changeVisibility(e) {
      this.change({ visibility: String(e.detail.value) });
    },
    changeSchedule(e) {
      this.change({ scheduleOption: this.scheduleOptions[Number(e.detail.value)].value });
    },
    changeDate(e) {
      this.change({ customTime: e.detail.value + ' ' + this.customClock + ':00' });
    },
    changeClock(e) {
      this.change({ customTime: this.customDate + ' ' + e.detail.value + ':00' });
    }
  }
};
</script>
<style scoped>
.transfer-options{background:#fff;border-radius:16rpx;overflow:hidden}.option-row{min-height:96rpx;padding:20rpx 26rpx;box-sizing:border-box;display:flex;align-items:center;justify-content:space-between;border-bottom:1rpx solid #f1f3f5;font-size:28rpx}.option-row>text:last-child{font-size:25rpx;color:#718097}.custom-time{display:flex;gap:28rpx;padding:24rpx;color:#3475f5;font-size:28rpx}
</style>
