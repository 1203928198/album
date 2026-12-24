// main.js
import App from "./App";
// ✅ P1-PROFILE-4修复: 导入del方法以支持DELETE请求
import { http, get, post, put, del, image } from "@/utils/http";
import { safeNavigateTo, getPageStackInfo, canSafelyNavigate, cleanPageStack } from "@/utils/navigation";
import { enforceLoginOnEntry } from "@/utils/login-redirect";
import store from "./store";
import { installWebSocket } from './utils/websocket'
import baseUrl, { wsUrl } from './utils/BaseUrl'
// 性能埋点/图片批量工具：主包注入 Vue 原型，分包页面（如 subpages/user）经
// this.$perfMonitor / this.$imageBatch 访问，避免分包静态 import 主包模块
// 导致 webpack 跨包 require 报错（Cannot read property 'call' of undefined）。
import { perfMonitor } from "@/utils/perfMonitor";
import imageBatch from "@/utils/imageBatch";
// 平台总站站点信息（浏览器标题/图标/keywords/description）：仅 H5 生效，店铺链接页自动跳过
import { applySiteMetaOnShow } from "@/utils/siteMeta";
import { installAppTabBar, syncAppTabBarOnShow } from "@/utils/tabBar.js";
// ✅ P2-GLOBAL-1,P2-GLOBAL-3修复: 导入全局格式化工具
import {
  formatPrice,
  formatDate,
  formatRelativeTime,
  formatCountdown,
  formatNumber,
  formatPhone,
  formatIdCard,
  formatBankCard,
  formatFileSize,
  formatPercent
} from "@/utils/format";
// ✅ P2-GLOBAL-2修复: 导入防重复点击指令
import throttleClick from "@/directives/throttle-click";
// ✅ P2-GLOBAL-4修复: 导入图片加载失败默认图指令
import imgFallback from "@/directives/img-fallback";

// 公共配置
const commonConfig = {
  // 全局属性配置
  globalProperties: {
    $baseUrl: baseUrl,
    $http: http,
    $get: get,
    $post: post,
    $put: put,
    // ✅ P1-PROFILE-4修复: 添加$delete全局方法
    $delete: del,
    $image: image,
    $safeNavigateTo: safeNavigateTo,
    $getPageStackInfo: getPageStackInfo,
    $canSafelyNavigate: canSafelyNavigate,
    $cleanPageStack: cleanPageStack,
    // ✅ P2-GLOBAL-1,P2-GLOBAL-3修复: 添加全局格式化方法
    $formatPrice: formatPrice,
    $formatDate: formatDate,
    $formatRelativeTime: formatRelativeTime,
    $formatCountdown: formatCountdown,
    $formatNumber: formatNumber,
    $formatPhone: formatPhone,
    $formatIdCard: formatIdCard,
    $formatBankCard: formatBankCard,
    $formatFileSize: formatFileSize,
    $formatPercent: formatPercent
  },

  // 全局mixin
  mixin: {
    data() {
      return {
        _baseImgUrl: baseUrl,
        refreshTriggered: false,
        _pageReady: false
      };
    },
    onShow() {
      syncAppTabBarOnShow();
      // #ifndef MP-WEIXIN
      enforceLoginOnEntry();
      // #endif
      // #ifdef MP-WEIXIN
      // P0：「先浏览后登录」—— 小程序端页面 onShow 不强制检查登录
      // #endif
      // #ifdef H5
      // 需求「Web平台总站配置」：把管理端「官网配置」的浏览器标题/图标/keywords/description
      // 套到总站页面上。店铺链接页（?shopLink=）由 subpages/user/user.vue 自己负责，这里会自动跳过，
      // 保证总站与独立外链店铺互不干扰。
      applySiteMetaOnShow();
      // #endif
    },
    computed: {
      _refresherEnabled() {
        // #ifdef H5
        return false;
        // #endif
        // #ifndef H5
        return true;
        // #endif
      },
      _appRefreshStyle() {
        // #ifdef APP-PLUS
        return 'none';
        // #endif
        // #ifndef APP-PLUS
        return 'black';
        // #endif
      },
    },
    mounted() {
      this._pageReady = true;
    },
    // 页面级下拉刷新（小程序/H5 使用）
    onPullDownRefresh() {
      if (!this._pageReady) {
        uni.stopPullDownRefresh();
        return;
      }
      if (typeof this.refreshData === 'function') {
        this.refreshData();
      } else if (typeof this.onRefresh === 'function') {
        this.onRefresh();
      } else {
        uni.stopPullDownRefresh();
      }
    },
    methods: {
      async onScrollViewRefresh() {
        if (!this._pageReady) {
          this.refreshTriggered = false;
          return;
        }
        this.refreshTriggered = true;
        const minShow = new Promise(resolve => setTimeout(resolve, 300));
        try {
          const refreshTask = typeof this.refreshData === 'function'
            ? this.refreshData()
            : typeof this.onRefresh === 'function'
              ? this.onRefresh()
              : Promise.resolve();
          await Promise.all([refreshTask, minShow]);
        } catch (e) {
          await minShow;
          console.error('[onScrollViewRefresh] 刷新失败:', e);
        }
        // APP 端缺少原生回弹动画，加延迟让指示器先消失再复位，避免闪回感
        // #ifdef APP-PLUS
        await new Promise(resolve => setTimeout(resolve, 200));
        // #endif
        this.refreshTriggered = false;
      },

    },
  }
};

// Vue 2 配置（本项目为 Vue 2，已移除 VUE3 条件编译避免编译器解析错误）
import Vue from "vue";
import "./uni.promisify.adaptor";
// import "./style/index.scss";
// 移除 uni-ui 组件手动注册，改由 pages.json 中的 easycom 自动管理
// import { uniIcons, uniPopup, uniNavBar, uniNumberBox } from "@dcloudio/uni-ui";
// Vue.component("uni-icons", uniIcons);
// Vue.component("uni-popup", uniPopup);
// Vue.component("uni-nav-bar", uniNavBar);
// Vue.component("uni-number-box", uniNumberBox);

// 配置全局属性
Object.assign(Vue.prototype, commonConfig.globalProperties);
Vue.prototype.$perfMonitor = perfMonitor;
Vue.prototype.$imageBatch = imageBatch;

// 配置全局mixin
Vue.mixin(commonConfig.mixin);
installAppTabBar();

// ✅ P2-GLOBAL-2修复: 注册防重复点击指令
Vue.directive('throttle-click', throttleClick);
// ✅ P2-GLOBAL-4修复: 注册图片加载失败默认图指令
Vue.directive('img-fallback', imgFallback);

// ✅ 代码包优化: 注入轻量版 uView $u 运行时，组件仍由 easycom 按需引入
import uViewLite from "@/utils/uview-lite";
Vue.use(uViewLite);


Vue.config.productionTip = false;

// 创建Vue实例
App.mpType = "app";
const app = new Vue({
  store,
  ...App,
});

// 在Vue实例创建后安装WebSocket服务
Vue.use(installWebSocket);

// 添加全局错误处理
// 注意：401 / token 失效已在 http.js 的 redirectToLogin 中统一处理，
// 此处仅做日志记录，不再重复清除登录态，避免误伤。
Vue.config.errorHandler = (err, vm, info) => {
  console.error('Vue全局错误:', err, info);
};

// ============================================================================
// 全局安全网：防止任何英文/技术错误消息泄漏到用户界面
// 注意：H5 端部分 API（onUnhandledRejection / onError）可能不存在，需做兼容检查
// ============================================================================

// 1. showToast 拦截器：拦截任何遗漏的英文技术消息
try {
  if (typeof uni.addInterceptor === 'function') {
    uni.addInterceptor('showToast', {
      invoke(args) {
        const title = args.title || ''
        if (/request:fail|uploadFile:fail|downloadFile:fail/i.test(title)) {
          console.warn('[ToastGuard] 拦截到技术错误消息，已替换:', title)
          args.title = '网络异常，请稍后重试'
          args.icon = 'none'
        } else if (/^[a-z_]+:[a-z]/i.test(title) && !/[\u4e00-\u9fa5]/.test(title)) {
          console.warn('[ToastGuard] 拦截到疑似系统消息，已替换:', title)
          args.title = '操作失败，请重试'
          args.icon = 'none'
        }
      }
    })
  }
} catch (e) {
  console.warn('[ToastGuard] 初始化失败（可能当前平台不支持 addInterceptor）:', e.message)
}

// 2. 未捕获的 Promise 拒绝：仅日志（H5 端可能不存在此 API）
if (typeof uni.onUnhandledRejection === 'function') {
  uni.onUnhandledRejection((res) => {
    console.error('[UnhandledRejection]', res.reason)
  })
}

// 3. 小程序应用级错误：仅日志（仅小程序端有此 API）
if (typeof uni.onError === 'function') {
  uni.onError((err) => {
    console.error('[AppError]', err)
  })
}

app.$mount();
