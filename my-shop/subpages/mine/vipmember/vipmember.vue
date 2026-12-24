<template>
  <view class="vip-page">
  <scroll-view scroll-y class="vip-container" :style="{ height: '100vh' }"
    :refresher-enabled="_refresherEnabled"
    <!-- #ifdef APP-PLUS -->
    :refresher-default-style="_appRefreshStyle"
    <!-- #endif -->
    :refresher-triggered="refreshTriggered"
    @refresherrefresh="onScrollViewRefresh">
  <!-- #ifdef APP-PLUS -->
  <view v-if="refreshTriggered" class="app-refresh-indicator">
    <view class="app-refresh-dot"></view>
    <view class="app-refresh-dot"></view>
    <view class="app-refresh-dot"></view>
  </view>
  <!-- #endif -->
    <!-- 当前会员状态 -->
    <view v-if="headerReady" class="current-vip">
      <image class="avatar" :src="avatarSrc" mode="aspectFill">
      </image>

      <view class="" style="flex: 1; display: flex; flex-direction: column">
        <view class="vip-info">
          <view class="vip-level">{{ displayName }}</view>
          <view class="vip-premium" :class="{ 'vip-active': isVip }" style="margin-top: 8rpx;" v-if="isVip">
            <image
              :src="isVip ? (currentPackageIconUrl || 'https://qaw.wwyxc.xyz/api/files/images/public/viptag.png') : 'https://qaw.wwyxc.xyz/api/files/images/public/vipdiamond-f.png'" />
            <text>{{ isVip ? (currentPackageName || 'VIP会员') : '会员' }}</text>
            <!-- 显示VIP到期时间 -->
            <text v-if="isVip && vipExpireTimeFormatted" class="vip-expire-text">到期: {{ vipExpireTimeFormatted }}</text>
          </view>
          <!-- 云空间入口 - 仅VIP显示 -->
          <view class="storage-inline" v-if="isVip" @click="navigateToStorageCleanup">
            <text class="storage-inline-label">云空间</text>
            <text class="storage-inline-used">{{ storageUsedDisplay }}</text>
            <text class="storage-inline-sep">/</text>
            <text class="storage-inline-total">{{ storageTotalDisplay }}</text>
            <view class="storage-inline-arrow">
              <u-icon name="arrow-right" size="20" color="#c89243"></u-icon>
            </view>
          </view>
        </view>
      </view>
    </view>
    <!-- 首屏占位：与真实头部同结构同高，避免数据到达后整页跳动 -->
    <view v-else class="current-vip current-vip--skeleton">
      <view class="avatar avatar-skeleton vip-skeleton-block"></view>
      <view class="vip-skeleton-content">
        <view class="vip-skeleton-line vip-skeleton-line--title vip-skeleton-block"></view>
        <view class="vip-skeleton-line vip-skeleton-line--tag vip-skeleton-block"></view>
        <view class="vip-skeleton-line vip-skeleton-line--storage vip-skeleton-block"></view>
      </view>
    </view>

    <!-- <view class="divider"></view> -->

    <!-- 会员版本选择 - 横向排列 -->
    <view class="vip-options">
      <view class="" style="
          display: flex;
          justify-content: space-between;
          align-items: center;
        ">
        <!-- <text class="section-title">请选择适合你的会员</text>
        权益对比
        <view class="section-title">
          <view class="payment-selector" @click="togglePaymentDropdown">
            <u-icon
              :name="selectedPayment.icon"
              color="#47c268"
              class="payment-icon"
              size="40"
            ></u-icon>
            <text class="payment-text">{{ selectedPayment.name }}</text>
            <u-icon name="arrow-down" size="30"></u-icon>
            支付方式下拉框
            <view class="payment-dropdown" v-if="showPaymentDropdown">
              <view
                class="dropdown-item"
                v-for="item in paymentMethods"
                :key="item.value"
                @click.stop="selectPayment(item)"
              >
                <u-icon
                  :name="item.icon"
                  color="#47c268"
                  class="dropdown-icon"
                  size="40"
                ></u-icon>
                <text>{{ item.name }}</text>
              </view>
            </view>
          </view>
        </view> -->
      </view>
    </view>

    <view class="vip-detail">
      <!-- <scroll-view class="vip-plans" scroll-x="true">
        云相册版
        <view
          class="vip-card"
          :class="{ active: selectedPlan === 'personal-basic' }"
          @click="selectPlan('personal-basic')"
        >
          <view class="vip-style">
            <view class="vip-card-header">
              <text class="vip-card-title">云相册版</text>
            </view>
            <view class="">
              <view class="vip-price">
                <text class="price">半年38元</text>
                <text class="period">/300G空间</text>
              </view>
              <view class="vip-price">
                <text class="price">一年58元</text>
                <text class="period">/300G空间</text>
              </view>
            </view>

            <view class="vip-card-benefit">
              适合个人用户，提供300G云存储空间，支持基础相册管理功能
            </view>
          </view>
        </view>
        商城版
        <view
          class="vip-card"
          :class="{ active: selectedPlan === 'personal-pro' }"
          @click="selectPlan('personal-pro')"
        >
          <view class="vip-style">
            <view class="vip-card-header">
              <text class="vip-card-title">商城版</text>
            </view>
            <view class="vip-price">
              <text class="price">一年108元</text>
              <text class="period">/1T空间</text>
            </view>
            <view class="vip-card-benefit">
              适合电商用户，提供1T存储空间，包含店铺装修和商品展示功能
            </view>
          </view>
        </view>
        企业版
        <view
          class="vip-card"
          :class="{ active: selectedPlan === 'team' }"
          @click="selectPlan('team')"
        >
          <view class="vip-style">
            <view class="vip-card-header">
              <text class="vip-card-title">企业版</text>
            </view>
            <view class="vip-price">
              <text class="price">一年208元</text>
              <text class="period">/无限空间</text>
            </view>
            <view class="vip-card-benefit">
              适合企业用户，提供无限存储空间，包含全部高级功能
            </view>
          </view>
        </view>
      </scroll-view> -->
      <scroll-view class="plan-scroll" scroll-x="true" :show-scrollbar="false">
        <view class="plan-list">
          <view class="plan-card" v-for="(item, index) in vipPlans" :key="index"
            :class="{ active: selectedProductIndex === index }" @click="selectProduct(index)">
            <view class="plan-name">{{ item.type }}</view>
            <view class="plan-price-row">
              <text class="plan-symbol">¥</text>
              <text class="plan-amount">{{ item.price }}</text>
              <text class="plan-cycle">/{{ item.cycle }}</text>
            </view>
            <view class="plan-original" v-if="item.originalPrice && item.originalPrice > item.price">¥{{
              item.originalPrice }}</view>
            <!-- 云空间已隐藏 -->
            <!-- <view class="plan-storage" v-if="item.storageSize">云空间 {{ item.storageSize }}{{ item.unit }}</view> -->
            <view class="plan-desc" v-if="item.description">{{ item.description }}</view>
            <view class="plan-check" v-if="selectedProductIndex === index">
              <u-icon name="checkmark" size="22" color="#fff"></u-icon>
            </view>
          </view>
          <view class="plan-empty" v-if="!vipPlans.length && !loading">暂无可购买的会员套餐</view>
        </view>
      </scroll-view>
      <benefitCompare
        :all-benefits-data="compareAllBenefits"
        :packages-data="comparePackages"
      />
    </view>

    <!-- 遮罩层 -->
    <!-- <view class="mask" v-if="showPaymentDropdown" @click="togglePaymentDropdown"></view> -->
  </scroll-view>
    <!-- 底部固定支付栏  -->
    <view class="payment-footer">
      <view class="agreement-row">
        <u-checkbox v-model="agreementChecked" shape="circle" active-color="#f5a623" size="32"
          @change="agreementChecked = !agreementChecked"></u-checkbox>
        <text class="agreement-text" @click="agreementChecked = !agreementChecked">我已阅读并同意</text>
        <text class="agreement-link" @click="openAgreement">《权益充值协议》</text>
      </view>
      <view v-if="upgradeExpireHint || renewExpireHint" class="upgrade-expire-hint">
        <text>{{ upgradeExpireHint || renewExpireHint }}</text>
        <text v-if="purchaseType === 'UPGRADE'" class="upgrade-welfare">老用户福利</text>
      </view>
      <view class="payment-container">
        <view v-if="isButtonDisabled" class="downgrade-tooltip">
          <text>{{ downgradeTooltip }}</text>
        </view>
        <button class="btn-ghost" :class="{ 'btn-disabled': isButtonDisabled }" :disabled="isButtonDisabled"
          @click="showCardKeyPopup()">{{ cardButtonText }}</button>
        <button class="btn-solid" :class="{ 'btn-disabled': isButtonDisabled }" :disabled="isButtonDisabled"
          @click="handlePayment">{{ payButtonText }}</button>
      </view>
    </view>

    <!-- 卡密支付弹出层 -->
    <uni-popup ref="popup_card_key" type="center">
      <view class="close-btn" @click="closeCardKeyPopup">
        <u-icon name="close" size="28" color="#3c3c3c"></u-icon>
      </view>
      <view class="popup-content">
        <view class="popup-title">卡密支付</view>
        <view class="input-item">
          <input type="text" v-model="cardKey" class="card-key-input" placeholder="请输入卡密" />
        </view>
        <view class="button-group">
          <button class="confirm-payment-btn" @click="submitCardKey()"
            style="background-color: #3b82f6 !important; color: #ffffff !important;">
            立即支付
          </button>
        </view>
      </view>
    </uni-popup>

    <!-- 卡密代付 -->
    <u-modal v-model="showPasswordModal" title="支付密码" show-cancel-button @confirm="showPasswordModal = false">
      <view class="modal-content">
        <u-input type="password" placeholder="请输入支付密码" v-model="password" />
      </view>
    </u-modal>
    <!-- Vip聊天 -->
    <VipChat ref="vip_chat" />
  </view>
</template>

<script>
// 移除uniNavBar相关引入
import benefitCompare from "@/subpages/mine/components/benefitCompare/benefitCompare.vue";
import VipChat from "@/subpages/mine/components/Vip/chat/";
import { uploadUrl } from '@/utils/BaseUrl';
import { getStorageOverview } from '@/api/storage.js';
import env from '@/config/env.js';
import { launchAppMiniProgramPage } from '@/utils/paymentBridge.js';

const VIP_MEMBER_PROFILE_CACHE_KEY = 'vip_member_profile_cache'
const VIP_MEMBER_STATUS_CACHE_KEY = 'vip_member_status_cache'
const VIP_MEMBER_PLANS_CACHE_KEY = 'vip_member_plans_cache'
const VIP_MEMBER_STORAGE_CACHE_KEY = 'vip_member_storage_cache'
// 会员页首次加载旧套餐缓存: 权益对比表列取自套餐列表，与套餐缓存同源同寿命
const VIP_MEMBER_COMPARE_CACHE_KEY = 'vip_member_compare_cache'

export default {
  data() {
    return {
      vipPlans: [],
      statusBarHeight: 0,
      loading: false,
      headerReady: false,
      cardKey: "",
      selectedProductIndex: 0, // 默认选中第一个产品
      selectedPackageId: '', // 选中套餐的 packageId（缓存/接口数据源切换时用它保持选中项）
      isAgree: false,
      agreementChecked: true,
      navBarHeight: 44, // 默认值
      menuButtonHeight: 32, // 微信小程序胶囊按钮高度
      selectedPlan: "personal-basic", // 默认选中专业版
      showPaymentDropdown: false, // 是否显示支付方式下拉框
      paymentMethods: [
        {
          value: "wechat",
          name: "微信支付",
          icon: "weixin-fill",
        },
        {
          value: "others",
          name: "卡密代付",
          icon: "grid-fill",
        },
      ],
      selectedPayment: {
        value: "wechat",
        name: "微信支付",
        icon: "weixin-fill",
      },
      showPasswordModal: false,
      password: "", //卡密代付密码
      userInfo: (() => {
        try {
          return uni.getStorageSync('userInfo') || {}
        } catch (e) {
          return {}
        }
      })(),
      baseImgUrl: '',
      // 会员状态相关字段
      vipExpireTime: null, // VIP到期时间
      currentPackageLevel: null, // 当前套餐等级
      currentPackageName: '', // 当前套餐名称
      currentPackageIconUrl: '', // 当前套餐图标URL
      remainingDays: 0,
      storageOverview: null,
      compareAllBenefits: [],
      comparePackages: [],
      compareLoading: false,
      pollTimer: null,
      pendingLaunchPackageId: '',
      shouldAutoPayFromLaunch: false,
      hasAutoTriggeredPay: false,
      miniProgramPayReturnHandler: null,
      lastHandledMiniProgramPaySignature: ''
    };
  },
  computed: {
    /**
     * 头像地址
     * 按照"我的"页面逻辑：优先使用userAvatar，其次拼接avatarName，最后使用默认头像
     * @author BlackJack
     * @date 2026-01-13
     */
    avatarSrc() {
      if (this.userInfo.userAvatar) {
        return this.userInfo.userAvatar;
      }
      return 'https://foruda.gitee.com/avatar/1712499563041832938/964290_cjlgb_1712499563.png';
    },
    /**
     * 显示名称：未登录显示"未登录"，已登录显示昵称
     * @author BlackJack
     * @date 2026-01-13
     */
    displayName() {
      if (!this.isLoggedIn) {
        return '未登录';
      }
      return this.userInfo.nickname || this.userInfo.nickName || this.userInfo.username || '用户';
    },
    /**
     * 是否已登录
     * @author BlackJack
     * @date 2026-01-13
     */
    isLoggedIn() {
      // userId可能是字符串或数字
      return !!(this.userInfo && (this.userInfo.id || this.userInfo.userId || this.userInfo.username));
    },
    /**
     * 是否是VIP会员
     * @author BlackJack
     * @date 2026-01-13
     */
    isVip() {
      if (!this.isLoggedIn) {
        return false;
      }
      return !!(this.userInfo.isVip === 1 && this.userInfo.vipExpireTime);
    },
    /**
     * VIP到期时间格式化显示
     * 格式：YYYY-MM-DD
     * @author BlackJack
     * @date 2026-01-15
     */
    vipExpireTimeFormatted() {
      if (!this.vipExpireTime) {
        return '';
      }
      try {
        // 处理各种日期格式
        let date;
        if (typeof this.vipExpireTime === 'string') {
          // ISO格式或其他字符串格式
          date = new Date(this.vipExpireTime);
        } else if (this.vipExpireTime instanceof Date) {
          date = this.vipExpireTime;
        } else {
          return '';
        }

        if (isNaN(date.getTime())) {
          return '';
        }

        const year = date.getFullYear();
        const month = String(date.getMonth() + 1).padStart(2, '0');
        const day = String(date.getDate()).padStart(2, '0');
        return `${year}-${month}-${day}`;
      } catch (e) {
        console.error('[VIP会员] 日期格式化失败:', e);
        return '';
      }
    },
    /**
     * 获取当前选中套餐的等级
     * @author BlackJack
     * @date 2026-01-15
     */
    selectedPackageLevel() {
      if (!this.vipPlans || this.vipPlans.length === 0) {
        return null;
      }
      const selectedPlan = this.vipPlans[this.selectedProductIndex];
      return selectedPlan ? selectedPlan.level : null;
    },
    /**
     * 计算购买类型：NEW/RENEWAL/UPGRADE/DOWNGRADE
     * @author BlackJack
     * @date 2026-01-15
     */
    purchaseType() {
      // 未登录或非VIP用户，视为新开通
      if (!this.isVip || this.currentPackageLevel === null || this.currentPackageLevel === undefined) {
        return 'NEW';
      }

      const targetLevel = this.selectedPackageLevel;
      if (targetLevel === null || targetLevel === undefined) {
        return 'NEW';
      }

      if (targetLevel > this.currentPackageLevel) {
        return 'UPGRADE';
      } else if (targetLevel === this.currentPackageLevel) {
        return 'RENEWAL';
      } else {
        return 'DOWNGRADE';
      }
    },
    /**
     * 卡密按钮文案
     * @author BlackJack
     * @date 2026-01-15
     */
    cardButtonText() {
      switch (this.purchaseType) {
        case 'RENEWAL':
          return '卡密续期';
        case 'UPGRADE':
          return '卡密升级';
        case 'DOWNGRADE':
          return '卡密支付';
        default:
          return '卡密支付';
      }
    },
    /**
     * 立即支付按钮文案
     * @author BlackJack
     * @date 2026-01-15
     */
    payButtonText() {
      switch (this.purchaseType) {
        case 'RENEWAL':
          return '立即续期';
        case 'UPGRADE':
          return `¥${this.upgradePayAmount} 补差价升级`;
        case 'DOWNGRADE':
          return '立即开通';
        default:
          return '立即开通';
      }
    },
    currentPackagePrice() {
      const match = (this.vipPlans || []).find((plan) => Number(plan.level) === Number(this.currentPackageLevel));
      const price = match ? Number(match.price) : NaN;
      return Number.isFinite(price) ? price : 0;
    },
    currentPackageValidDays() {
      const match = (this.vipPlans || []).find((plan) => Number(plan.level) === Number(this.currentPackageLevel));
      const days = match ? Number(match.validDays) : NaN;
      return Number.isFinite(days) && days > 0 ? days : 365;
    },
    upgradeRemainDays() {
      const expire = this.parseVipExpireDate();
      if (!expire) {
        return this.remainingDays > 0 ? this.remainingDays : 0;
      }
      const now = new Date();
      const start = new Date(now.getFullYear(), now.getMonth(), now.getDate());
      const end = new Date(expire.getFullYear(), expire.getMonth(), expire.getDate());
      const diff = Math.round((end.getTime() - start.getTime()) / 86400000);
      return diff >= 0 ? diff + 1 : 0;
    },
    upgradeQuote() {
      const selectedPlan = this.vipPlans[this.selectedProductIndex];
      const target = selectedPlan ? Number(selectedPlan.price) : NaN;
      const targetDays = selectedPlan && Number(selectedPlan.validDays) > 0 ? Number(selectedPlan.validDays) : 365;
      if (!Number.isFinite(target)) {
        return { pay: '0.00', bonusDays: 0, targetDays };
      }
      if (this.purchaseType !== 'UPGRADE') {
        return { pay: String(Number(target.toFixed(2))), bonusDays: 0, targetDays };
      }
      const base = this.upgradeValueDays(this.currentPackageValidDays);
      const unused = base > 0 ? this.currentPackagePrice * this.upgradeRemainDays / base : 0;
      let pay = target - unused;
      let bonusDays = 0;
      if (pay < 0.01) {
        pay = 0.01;
        const targetBase = this.upgradeValueDays(targetDays);
        if (target > 0 && unused > target && targetBase > 0) {
          bonusDays = Math.floor((unused - target) * targetBase / target);
        }
      }
      return { pay: String(Number(pay.toFixed(2))), bonusDays, targetDays };
    },
    upgradePayAmount() {
      return this.upgradeQuote.pay;
    },
    upgradeExpireHint() {
      if (this.purchaseType !== 'UPGRADE' || this.isButtonDisabled) return '';
      const quote = this.upgradeQuote;
      const end = new Date();
      end.setDate(end.getDate() + quote.targetDays + quote.bonusDays);
      const y = end.getFullYear();
      const m = String(end.getMonth() + 1).padStart(2, '0');
      const d = String(end.getDate()).padStart(2, '0');
      return `升级后的VIP将在${y}/${m}/${d}到期`;
    },
    // 续费到期预览（对齐爱奇艺续费体验）：与后端 resolveMembershipPeriod 同口径，
    // 未过期从当前到期时间叠加，已过期/新开通从当前时间起算
    renewExpireHint() {
      if (this.purchaseType !== 'RENEWAL' || this.isButtonDisabled) return '';
      const selectedPlan = this.vipPlans[this.selectedProductIndex];
      const validDays = selectedPlan && Number(selectedPlan.validDays) > 0 ? Number(selectedPlan.validDays) : 0;
      if (!validDays) return '';
      const now = new Date();
      let base = now;
      const expire = this.vipExpireTime ? new Date(this.vipExpireTime) : null;
      if (expire && !isNaN(expire.getTime()) && expire > now) {
        base = expire;
      }
      const end = new Date(base.getTime() + validDays * 86400000);
      if (isNaN(end.getTime())) return '';
      const y = end.getFullYear();
      const m = String(end.getMonth() + 1).padStart(2, '0');
      const d = String(end.getDate()).padStart(2, '0');
      return `续费后VIP将在${y}/${m}/${d}到期`;
    },
    /**
     * 按钮是否禁用（降级时禁用）
     * @author BlackJack
     * @date 2026-01-15
     */
    isButtonDisabled() {
      return this.purchaseType === 'DOWNGRADE';
    },
    /**
     * 降级提示文案
     * @author BlackJack
     * @date 2026-01-15
     */
    downgradeTooltip() {
      if (this.purchaseType === 'DOWNGRADE') {
        return '不能购买低于当前等级套餐，请于套餐过期后购买';
      }
      return '';
    },
    storageUsedDisplay() {
      if (this.storageOverview && this.storageOverview.usedDisplay) {
        return this.storageOverview.usedDisplay
      }
      return '0G'
    },
    storageTotalDisplay() {
      if (this.storageOverview && this.storageOverview.totalDisplay) {
        return this.storageOverview.totalDisplay
      }
      return '--'
    },
  },
  components: {
    benefitCompare,
    VipChat,
  },
  onLoad(options) {
    this.applyLaunchOptions(options);
    this.miniProgramPayReturnHandler = (payload = {}) => {
      this.handleMiniProgramPayReturn(payload);
    };
    uni.$on('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler);
    this.initNavBar();
    this.hydrateFromCache();
    this.hydrateCompareFromMemory();
    // 通过API获取用户信息（与"我的"页面一致）
    this.loadUserInfo();
    // 加载会员套餐数据
    this.loadMembershipPlans();
    // 加载会员状态（获取到期时间和当前等级）
    this.loadMembershipStatus();
    this.loadMembershipCompare();
  },
  onShow() {
    this.loadUserInfo();
    this.loadMembershipStatus();
    this.consumeMiniProgramPayReturn();
  },
  onUnload() {
    this.stopPolling()
    if (this.miniProgramPayReturnHandler) {
      uni.$off('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler);
      this.miniProgramPayReturnHandler = null;
    }
  },
  methods: {
    parseVipExpireDate() {
      const raw = this.vipExpireTime;
      if (!raw) return null;
      if (raw instanceof Date) {
        return isNaN(raw.getTime()) ? null : raw;
      }
      if (typeof raw !== 'string') return null;
      let expire = new Date(raw);
      if (isNaN(expire.getTime())) {
        expire = new Date(raw.replace(/-/g, '/'));
      }
      return isNaN(expire.getTime()) ? null : expire;
    },
    upgradeValueDays(validDays) {
      const days = Number(validDays);
      if (!Number.isFinite(days) || days <= 0) return 365;
      if (days >= 300 && days <= 366) return 360;
      return days;
    },
    readCache(key) {
      try {
        return uni.getStorageSync(key)
      } catch (e) {
        return null
      }
    },
    writeCache(key, value) {
      try {
        uni.setStorageSync(key, value)
      } catch (e) {}
    },
    /**
     *
     * <p>首屏先用上次的套餐列表占位（stale-while-revalidate），接口回来立刻覆盖。
     * 这里刻意不设 TTL：套餐缓存过期只会让首屏退回骨架屏（整块灰卡），
     * 用户会理解成「页面卡住/没数据」；改价由接口返回后纠正，最多错一个首屏时间。</p>
     * <p>也不要再叠加「冷启动首进必须等接口」的会话门控，否则冷启动首进必然骨架屏。</p>
     */
    readPlansCache() {
      const cached = this.readCache(VIP_MEMBER_PLANS_CACHE_KEY)
      if (!cached) return null
      // 兼容历史裸数组缓存（没有时间戳的旧格式）
      if (Array.isArray(cached)) return cached.length ? cached : null
      return Array.isArray(cached.data) && cached.data.length ? cached.data : null
    },
    writePlansCache(plans) {
      if (!Array.isArray(plans) || !plans.length) return
      this.writeCache(VIP_MEMBER_PLANS_CACHE_KEY, { ts: Date.now(), data: plans })
    },
    /**
     *
     * 后台套餐全部下架时接口会返回空列表。旧逻辑只在有数据时写缓存、空结果不动缓存，
     */
    clearPlansCache() {
      try {
        uni.removeStorageSync(VIP_MEMBER_PLANS_CACHE_KEY)
      } catch (e) {}
    },
    /**
     * 套餐数据在「缓存 → 接口」之间切换时，条数与顺序都可能变化（上下架）。
     * 用 packageId 作为选中项身份重新定位下标，避免高亮和实际下单的套餐错位
     */
    syncSelectedPlan() {
      if (!this.vipPlans || this.vipPlans.length === 0) {
        this.selectedProductIndex = 0
        this.selectedPackageId = ''
        return
      }
      const matchedIndex = this.selectedPackageId
        ? this.vipPlans.findIndex(plan => plan.packageId != null && String(plan.packageId) === String(this.selectedPackageId))
        : -1
      const nextIndex = matchedIndex >= 0 ? matchedIndex : 0
      this.selectedProductIndex = nextIndex
      const selectedPlan = this.vipPlans[nextIndex]
      this.selectedPackageId = selectedPlan && selectedPlan.packageId != null ? String(selectedPlan.packageId) : ''
    },
    resolveAvatarUrl(data = {}) {
      if (data.userAvatar) {
        return data.userAvatar
      }
      if (data.avatarName) {
        return `${uploadUrl}${String(data.avatarName).replace(/\/uploads\//g, '')}`
      }
      return 'https://foruda.gitee.com/avatar/1712499563041832938/964290_cjlgb_1712499563.png'
    },
    applyMembershipStatus(status = {}) {
      this.userInfo = {
        ...this.userInfo,
        isVip: status.isVip ? 1 : 0,
        vipExpireTime: status.vipExpireTime || null
      }
      this.vipExpireTime = status.vipExpireTime || null
      this.currentPackageLevel = status.currentPackageLevel || null
      this.currentPackageName = status.currentPackageName || ''
      this.currentPackageIconUrl = status.currentPackageIconUrl || ''
      this.remainingDays = Number(status.remainingDays) > 0 ? Number(status.remainingDays) : 0
    },
    normalizePlans(plans = []) {
      return plans.map(plan => ({
        packageId: plan.id ?? plan.packageId ?? null,
        price: plan.price,
        originalPrice: plan.originalPrice,
        cycle: plan.durationText || plan.cycle || this.getDurationTextByType(plan.durationType),
        monthPrice: plan.monthPrice || this.calculateMonthPrice(plan.price, plan.validDays),
        type: plan.packageName || plan.type,
        description: plan.description || '',
        validDays: plan.validDays,
        benefits: plan.benefits || [],
        level: plan.level,
        storageSize: plan.storageSize || '',
        unit: plan.unit || 'G'
      }))
    },
    hydrateFromCache() {
      const storageUserInfo = this.readCache('userInfo') || {}
      const profileCache = this.readCache(VIP_MEMBER_PROFILE_CACHE_KEY) || {}
      const statusCache = this.readCache(VIP_MEMBER_STATUS_CACHE_KEY)
      const plansCache = this.readPlansCache()
      const storageCache = this.readCache(VIP_MEMBER_STORAGE_CACHE_KEY)

      const mergedProfile = {
        ...storageUserInfo,
        ...profileCache
      }

      if (Object.keys(mergedProfile).length > 0) {
        this.userInfo = {
          ...this.userInfo,
          ...mergedProfile,
          userAvatar: this.resolveAvatarUrl(mergedProfile)
        }
        this.headerReady = true
      }

      if (statusCache) {
        this.applyMembershipStatus(statusCache)
        this.headerReady = true
      }

      if (Array.isArray(plansCache) && plansCache.length > 0) {
        this.vipPlans = this.normalizePlans(plansCache)
        this.syncSelectedPlan()
      }

      if (storageCache) {
        this.storageOverview = storageCache
      }
    },
    hydrateCompareFromMemory() {
      // 与套餐缓存同口径：无 TTL，有缓存就先把表格画出来，接口回来覆盖，避免整块骨架屏
      const cached = this.readCache(VIP_MEMBER_COMPARE_CACHE_KEY)
      if (!cached || Array.isArray(cached)) return
      const benefits = cached.allBenefits || []
      const packages = cached.packages || []
      if (!benefits.length || !packages.length) return
      this.compareAllBenefits = benefits
      this.comparePackages = packages
    },
    // 下拉刷新入口
    async refreshData() {
      await this.loadMembershipStatus();
      return this.loadMembershipPlans();
    },
    safeHideLoading() {
      try {
        uni.hideLoading();
      } catch (e) {
        // 忽略hideLoading异常，避免重复关闭时报错
      }
    },
    consumeMiniProgramPayReturn() {
      const payload = uni.getStorageSync('__mini_program_pay_return__');
      if (payload) {
        this.handleMiniProgramPayReturn(payload);
      }
    },
    async handleMiniProgramPayReturn(payload = {}) {
      if (!payload) {
        return false;
      }
      if (payload.payResult === 'cancel') {
        const signature = [
          payload.payResult || '',
          payload.bizType || '',
          payload.orderNo || '',
          payload.bridgeNo || ''
        ].join('|');
        if (signature && signature === this.lastHandledMiniProgramPaySignature) {
          return false;
        }
        this.lastHandledMiniProgramPaySignature = signature;
        uni.removeStorageSync('__mini_program_pay_return__');
        this.safeHideLoading();
        this.stopPolling();
        uni.showToast({
          title: '你已取消支付',
          icon: 'none'
        });
        return true;
      }
      if (payload.payResult !== 'success' || payload.bizType !== 'virtual_membership') {
        return false;
      }

      const signature = [
        payload.payResult || '',
        payload.bizType || '',
        payload.orderNo || '',
        payload.bridgeNo || ''
      ].join('|');
      if (signature && signature === this.lastHandledMiniProgramPaySignature) {
        return false;
      }
      this.lastHandledMiniProgramPaySignature = signature;

      uni.removeStorageSync('__mini_program_pay_return__');
      this.safeHideLoading();
      this.stopPolling();

      try {
        await Promise.all([
          this.loadUserInfo(),
          this.loadMembershipStatus()
        ]);
      } catch (e) {}

      const paidPlan = this.vipPlans && this.vipPlans[this.selectedProductIndex]
        ? this.vipPlans[this.selectedProductIndex]
        : null;
      const content = paidPlan
        ? `恭喜您成功开通${paidPlan.type || '会员'}`
        : '会员支付成功';

      setTimeout(() => {
        uni.showModal({
          title: '支付成功',
          content,
          showCancel: false
        });
      }, 80);
      return true;
    },
    applyLaunchOptions(options = {}) {
      this.pendingLaunchPackageId = options.packageId ? String(options.packageId) : '';
      this.shouldAutoPayFromLaunch = options.autoPay === '1';
      this.hasAutoTriggeredPay = false;
    },
    findPlanIndexByPackageId(packageId) {
      if (!packageId || !this.vipPlans || this.vipPlans.length === 0) {
        return -1;
      }
      return this.vipPlans.findIndex((plan) => String(plan.packageId) === String(packageId));
    },
    async applyLaunchPackageSelection() {
      if (!this.pendingLaunchPackageId) {
        return;
      }

      const planIndex = this.findPlanIndexByPackageId(this.pendingLaunchPackageId);
      if (planIndex < 0) {
        uni.showToast({
          title: '未找到对应会员套餐，请重新选择',
          icon: 'none',
          duration: 2500
        });
        this.pendingLaunchPackageId = '';
        this.shouldAutoPayFromLaunch = false;
        return;
      }

      this.selectedProductIndex = planIndex;
      const launchPlan = this.vipPlans[planIndex];
      this.selectedPackageId = launchPlan && launchPlan.packageId != null ? String(launchPlan.packageId) : '';

      if (this.shouldAutoPayFromLaunch && !this.hasAutoTriggeredPay) {
        this.hasAutoTriggeredPay = true;
        await this.purchaseMembership(this.pendingLaunchPackageId);
      }
    },
    async loadStorageOverview() {
      try {
        const res = await getStorageOverview()
        if (res && res.code === 200 && res.data) {
          this.storageOverview = res.data
          this.writeCache(VIP_MEMBER_STORAGE_CACHE_KEY, res.data)
        }
      } catch (error) {
        console.error('[VIP会员] 加载云空间概览失败:', error)
      }
    },
    async loadMembershipCompare() {
      this.compareLoading = true
      try {
        const res = await this.$get('/membership/packages/compare', {}, {
          showLoading: false
        })
        const allBenefits = res && res.code === 200 && res.data ? (res.data.allBenefits || []) : null
        const packages = res && res.code === 200 && res.data ? (res.data.packages || []) : null
        if (allBenefits && packages && allBenefits.length && packages.length) {
          this.compareAllBenefits = allBenefits
          this.comparePackages = packages
          // 会员页首次加载旧套餐缓存: 缓存带时间戳，下一次进页面（含冷启动）只在有效期内回显这一份列
          this.writeCache(VIP_MEMBER_COMPARE_CACHE_KEY, {
            ts: Date.now(),
            allBenefits,
            packages
          })
        } else if (allBenefits && packages) {
          // 后台已无在售套餐/权益时清空，连同本地缓存一起清，避免下次进页面又按旧列渲染
          this.compareAllBenefits = []
          this.comparePackages = []
          try {
            uni.removeStorageSync(VIP_MEMBER_COMPARE_CACHE_KEY)
          } catch (e) {}
        } else if (!this.compareAllBenefits.length || !this.comparePackages.length) {
          this.compareAllBenefits = []
          this.comparePackages = []
        }
      } catch (error) {
        console.error('[VIP会员] 加载权益对比失败:', error)
      } finally {
        this.compareLoading = false
      }
    },
    async loadUserInfo() {
      try {
        const data = await this.$get('/user/profile', {}, { showLoading: false });
        if (data && data.data) {
          let avatarUrl = this.resolveAvatarUrl(data.data);
          this.userInfo = {
            ...this.userInfo,
            ...data.data,
            isVip: typeof this.userInfo.isVip !== 'undefined' ? this.userInfo.isVip : data.data.isVip,
            vipExpireTime: typeof this.userInfo.vipExpireTime !== 'undefined' ? this.userInfo.vipExpireTime : data.data.vipExpireTime,
            userAvatar: avatarUrl
          };
          this.headerReady = true
          this.writeCache(VIP_MEMBER_PROFILE_CACHE_KEY, {
            ...data.data,
            userAvatar: avatarUrl
          })
        }
      } catch (err) {
        console.error('[VIP会员] 获取用户信息失败:', err);
      }
    },
    goBack() {
      uni.navigateBack();
    },
    openAgreement() {
      uni.navigateTo({
        url: '/subpages/agreement/recharge-agreement'
      });
    },
    navigateToStorageCleanup() {
      uni.navigateTo({
        url: '/subpages/storage/cleanup'
      })
    },

    /**
     * 加载会员状态
     * 获取用户当前会员到期时间和套餐等级
     * @author BlackJack
     * @date 2026-01-15
     */
    async loadMembershipStatus() {
      try {
        const res = await this.$get('/membership/status', {}, {
          showLoading: false
        });

        console.log('[VIP会员] 会员状态返回:', res);

        if (res && res.code === 200 && res.data) {
          const status = res.data;
          this.applyMembershipStatus(status)
          this.writeCache(VIP_MEMBER_STATUS_CACHE_KEY, status)

          console.log('[VIP会员] 会员状态已加载:', {
            vipExpireTime: this.vipExpireTime,
            currentPackageLevel: this.currentPackageLevel,
            currentPackageName: this.currentPackageName
          });

          if (status.isVip) {
            await this.loadStorageOverview()
          } else {
            this.storageOverview = null
          }
        }
      } catch (error) {
        console.error('[VIP会员] 加载会员状态失败:', error);
        // 失败时不影响页面显示，只是无法显示到期时间和等级信息
      } finally {
        this.headerReady = true;
      }
    },

    /**
     * 加载会员套餐列表
     * 从后端API获取会员套餐数据
     * @author BlackJack
     * @date 2026-01-12
     */
    async loadMembershipPlans() {
      this.loading = true;
      try {
        // 调用新接口 /membership/packages 获取套餐列表（包含权益）
        const res = await this.$get('/membership/packages', {}, {
          showLoading: false
        });

        console.log('[VIP会员] 套餐列表返回:', res);

        const plans = res && res.code === 200 && Array.isArray(res.data) ? res.data : null;

        if (plans && plans.length > 0) {
          this.vipPlans = this.normalizePlans(plans);
          this.writePlansCache(plans)

          console.log('[VIP会员] 转换后的套餐:', this.vipPlans);

          this.syncSelectedPlan()
          await this.applyLaunchPackageSelection();
        } else if (plans) {
          // 会员页首次加载旧套餐缓存: 后台已无在售套餐时清掉缓存，避免下次首屏再回显旧套餐
          console.warn('[VIP会员] 套餐列表为空，清理套餐缓存');
          this.vipPlans = [];
          this.clearPlansCache();
          this.syncSelectedPlan()
          await this.applyLaunchPackageSelection();
        } else {
          console.warn('[VIP会员] 没有返回有效数据');
        }
      } catch (error) {
        console.error('[VIP会员] 加载会员套餐失败:', error);
        // 会员页首次加载旧套餐缓存: 不再兜底写死的旧套餐，请求失败时保留已回显的数据并提示
        if (!this.vipPlans.length) {
          uni.showToast({
            title: '加载套餐失败: ' + (error.message || '网络异常'),
            icon: 'none',
            duration: 3000
          });
        }
      } finally {
        this.loading = false;
      }
    },

    /**
     * 根据时长类型获取显示文本
     * @author BlackJack
     * @date 2026-01-12
     */
    getDurationTextByType(durationType) {
      const typeMap = {
        1: '周',
        2: '月',
        3: '季',
        4: '半年',
        5: '年',
        6: '2年',
        7: '3年'
      };
      return typeMap[durationType] || '月';
    },

    /**
     * 计算月均价格
     * @author BlackJack
     * @date 2026-01-12
     */
    calculateMonthPrice(price, validDays) {
      if (!price || !validDays || validDays <= 0) {
        return price;
      }
      const months = validDays / 30;
      if (months <= 0) {
        return price;
      }
      return (price / months).toFixed(1);
    },

    // 显示卡密支付弹出层
    showCardKeyPopup() {
      // 检查是否为降级购买
      if (this.isButtonDisabled) {
        uni.showToast({
          title: this.downgradeTooltip,
          icon: 'none',
          duration: 2000
        });
        return;
      }
      if (!this.agreementChecked) {
        uni.showToast({
          title: '请先阅读并同意《权益充值协议》',
          icon: 'none',
          duration: 2000
        });
        return;
      }
      this.$refs.popup_card_key.open();
    },
    // 关闭卡密支付弹出层
    closeCardKeyPopup() {
      this.$refs.popup_card_key.close();
    },
    // 选择产品
    selectProduct(index) {
      this.selectedProductIndex = index;
      const plan = this.vipPlans[index];
      this.selectedPackageId = plan && plan.packageId != null ? String(plan.packageId) : '';
    },
    /**
     * 提交卡密激活会员
     * 调用新接口 /membership/activate/card，只需要卡号，不需要密码
     * @author BlackJack
     * @date 2026-01-13
     * @update BlackJack 2026-01-13 集成新的卡密激活接口
     */
    async submitCardKey() {
      console.log('[VIP会员] 卡密支付点击');

      // 等级校验：不能激活低于当前等级的套餐
      if (this.purchaseType === 'DOWNGRADE') {
        uni.showToast({
          title: '不能激活低于当前等级的套餐，请于套餐过期后购买',
          icon: 'none',
          duration: 2000
        });
        return;
      }

      if (!this.cardKey || this.cardKey.trim() === '') {
        uni.showToast({
          title: "请输入卡密",
          icon: "none",
          duration: 2000
        });
        return;
      }


      // if (!this.isAgree) {
      //   uni.showToast({
      //     title: "请确认选择的产品",
      //     icon: "none",
      //     duration: 2000
      //   });
      //   return;
      // }

      // 获取当前选中的套餐
      const selectedPlan = this.vipPlans[this.selectedProductIndex];
      if (!selectedPlan || !selectedPlan.packageId) {
        uni.showToast({
          title: '请先选择套餐',
          icon: 'none',
          duration: 2000
        });
        return;
      }

      uni.showLoading({
        title: "验证中...",
      });

      try {
        // 调用新接口 /membership/activate/card
        // 只需要卡号(cardAccount)和套餐ID(packageId)，不需要密码
        const res = await this.$post('/membership/activate/card', {
          cardAccount: this.cardKey.trim(),
          packageId: selectedPlan.packageId
        });

        console.log('[VIP会员] 卡密激活返回:', res);

        // 安全关闭loading
        try {
          uni.hideLoading();
        } catch (e) {
          // 忽略hideLoading错误
        }

        if (res && res.code === 200) {
          // 激活成功，显示详细信息
          const result = res.data;
          let content = '恭喜您成功激活会员！';
          if (result && result.packageName) {
            content = `恭喜您成功激活${result.packageName}！\n有效期：${result.validDays}天`;
          }

          uni.showModal({
            title: '激活成功',
            content: content,
            showCancel: false,
            success: () => {
              this.closeCardKeyPopup();
              this.cardKey = "";
              this.isAgree = false;

              // 刷新用户信息
              this.refreshUserInfo();

              // 返回上一页
              setTimeout(() => {
                uni.navigateBack();
              }, 500);
            }
          });
        } else {
          uni.showToast({
            title: res.message || '激活失败，请检查卡密',
            icon: 'none',
            duration: 3000
          });
        }
      } catch (error) {
        // 安全关闭loading
        try {
          uni.hideLoading();
        } catch (e) {
          // 忽略hideLoading错误
        }

        console.error('[VIP会员] 卡密激活失败:', error);
        uni.showToast({
          title: '激活失败: ' + (error.message || '网络异常'),
          icon: 'none',
          duration: 3000
        });
      }
    },
    initNavBar() {
      const systemInfo = uni.getSystemInfoSync();
      this.statusBarHeight = systemInfo.statusBarHeight || 0;

      // #ifdef MP-WEIXIN
      const menuButtonInfo = uni.getMenuButtonBoundingClientRect();
      this.navBarHeight =
        (menuButtonInfo.top - this.statusBarHeight) * 2 + menuButtonInfo.height;
      this.menuButtonHeight = menuButtonInfo.height;
      // #endif

      // #ifdef MP-ALIPAY
      this.navBarHeight = 44;
      // #endif

      // #ifdef MP-TOUTIAO
      this.navBarHeight = 48;
      // #endif

      // #ifdef MP-BAIDU
      this.navBarHeight = 48;
      // #endif

      // 设置CSS变量
      uni.$emit("updateHeaderHeight", this.navBarHeight + this.statusBarHeight);
    },
    copyCode() {
      uni.setClipboardData({
        data: "4TEJ7",
        success: () => {
          uni.showToast({
            title: "复制成功",
            icon: "none",
          });
        },
        fail: (err) => {
          console.error("复制失败:", err);
          // #ifdef H5
          try {
            const textarea = document.createElement("textarea");
            textarea.value = "https://example.com/album/p34893453";
            document.body.appendChild(textarea);
            textarea.select();
            document.execCommand("copy");
            document.body.removeChild(textarea);
            uni.showToast({
              title: "复制成功",
              icon: "none",
            });
          } catch (e) {
            uni.showToast({
              title: "复制失败",
              icon: "none",
            });
          }
          // #endif
        },
      });
    },
    selectPlan(plan) {
      this.selectedPlan = plan;
      console.log("选择了计划:", plan);
    },
    togglePaymentDropdown() {
      this.showPaymentDropdown = !this.showPaymentDropdown;
    },
    selectPayment(item) {
      this.selectedPayment = item;
      this.showPaymentDropdown = false;
      console.log(item);
      if (item.value == "others") {
        this.showPasswordModal = true;
      }
    },
    handlePayment() {
      // 检查是否为降级购买
      if (this.isButtonDisabled) {
        uni.showToast({
          title: this.downgradeTooltip,
          icon: 'none',
          duration: 2000
        });
        return;
      }

      if (!this.agreementChecked) {
        uni.showToast({
          title: '请先阅读并同意《权益充值协议》',
          icon: 'none',
          duration: 2000
        });
        return;
      }

      // ✅ 修复：验证是否选择了套餐
      if (!this.vipPlans || this.vipPlans.length === 0) {
        uni.showToast({
          title: '暂无可用套餐，请刷新重试',
          icon: 'none',
          duration: 2000
        });
        return;
      }
      const selectedPlan = this.vipPlans[this.selectedProductIndex];

      console.log('[VIP会员] 选中的套餐:', selectedPlan);

      // ✅ 修复：如果是从API加载的套餐，需要有packageId
      if (!selectedPlan.packageId) {
        uni.showToast({
          title: '套餐信息异常，请刷新重试',
          icon: 'none',
          duration: 2000
        });
        return;
      }

      this.purchaseMembership(selectedPlan.packageId);
    },

    /**
     * 微信支付购买会员
     * 调用新接口 /membership/purchase/wechat，获取支付参数后调起微信支付
     * @author BlackJack
     * @date 2026-01-13
     * @update BlackJack 2026-01-13 集成新的微信支付购买会员接口
     */
    async purchaseMembership(packageId) {
      console.log('[VIP会员] 开始微信支付购买，packageId:', packageId);

      uni.showLoading({
        title: '创建订单中...'
      });

      try {
        // #ifdef APP-PLUS
        const selectedPlan = this.vipPlans.find((plan) => String(plan.packageId) === String(packageId)) || this.vipPlans[this.selectedProductIndex] || {};

        // 构建小程序启动参数
        const launchQuery = [
          `bizType=${encodeURIComponent('virtual_membership')}`,
          `packageId=${encodeURIComponent(String(packageId))}`,
          `payAmount=${encodeURIComponent(String(selectedPlan.price || ''))}`,
          `productName=${encodeURIComponent(String(selectedPlan.type || '会员订单'))}`
        ];
        const merchantName = env.wechatMiniProgram && env.wechatMiniProgram.paymentMerchantName
          ? String(env.wechatMiniProgram.paymentMerchantName)
          : '';
        if (merchantName) {
          launchQuery.push(`merchantName=${encodeURIComponent(merchantName)}`);
        }
        const launchPath = `subpages/payment/bridge?${launchQuery.join('&')}`;

        // 更新loading状态
        uni.showLoading({
          title: '正在打开微信...'
        });

        await launchAppMiniProgramPage(launchPath);
        this.safeHideLoading();
        uni.showToast({
          title: '已打开微信小程序支付页',
          icon: 'none',
          duration: 2500
        });
        return;
        // #endif

        // #ifdef H5
        const selectedPlan = this.vipPlans.find((plan) => String(plan.packageId) === String(packageId)) || this.vipPlans[this.selectedProductIndex] || {};
        const launchQuery = [
          `bizType=${encodeURIComponent('virtual_membership')}`,
          `packageId=${encodeURIComponent(String(packageId))}`,
          `payAmount=${encodeURIComponent(String(selectedPlan.price || ''))}`,
          `productName=${encodeURIComponent(String(selectedPlan.type || '会员订单'))}`
        ];
        const merchantName = env.wechatMiniProgram && env.wechatMiniProgram.paymentMerchantName
          ? String(env.wechatMiniProgram.paymentMerchantName)
          : '';
        if (merchantName) {
          launchQuery.push(`merchantName=${encodeURIComponent(merchantName)}`);
        }
        const launchPath = `subpages/payment/bridge?${launchQuery.join('&')}`;
        try {
          if (typeof wx !== 'undefined' && wx.miniProgram && typeof wx.miniProgram.navigateTo === 'function') {
            this.safeHideLoading();
            wx.miniProgram.navigateTo({ url: '/' + launchPath });
            return;
          }
        } catch (e) {}
        this.safeHideLoading();
        uni.showModal({
          title: '请到微信小程序支付',
          content: '会员权益请在微信小程序中完成支付',
          showCancel: false
        });
        return;
        // #endif

        // 先获取微信登录code，用于获取当前支付者的实时openid
        let wxCode = '';
        // #ifdef MP-WEIXIN

        const loginRes = await new Promise((resolve, reject) => {
          uni.login({
            provider: 'weixin',
            success: resolve,
            fail: reject
          });
        });
        wxCode = loginRes.code || '';
        console.log('[VIP会员] 获取wx.login code:', wxCode);

        // 调用新接口 /membership/purchase/wechat
        const res = await this.$post(`/virtualPayment/purchase`, {
          "orderType": 2, // 会员订单
          wxCode,
          packageId,
          quantity: 1
        });
        if (res && res.code === 200 && res.data) {
          // 获取支付参数，调起微信支付
          const paymentData = res.data;
          // 调起微信支付
          await this.callWechatPay(paymentData);
        } else {
          this.safeHideLoading();
          uni.showToast({
            title: res.message || '创建订单失败，请重试',
            icon: 'none',
            duration: 3000
          });
        }
        // #endif

        // #ifndef MP-WEIXIN
        this.safeHideLoading();
        uni.showModal({
          title: '提示',
          content: '请在微信小程序中完成会员支付',
          showCancel: false
        });
        // #endif

      } catch (error) {
        this.safeHideLoading();

        console.error('[VIP会员] 创建支付订单失败:', error);
        uni.showToast({
          title: '创建订单失败: ' + (error.message || '网络异常'),
          icon: 'none',
          duration: 3000
        });
      }
    },

    /**
     * 调起微信支付
     * @param paymentData 支付参数（从后端获取）
     * @author BlackJack
     * @date 2026-01-13
     * @update BlackJack 2026-01-14 修复字段名不匹配问题：后端返回packageStr，前端需要正确读取
     */
    async callWechatPay(paymentData) {
      console.log('[VIP会员] 调起微信支付，参数:', paymentData);

      // 检查支付参数
      if (!paymentData) {
        this.safeHideLoading();
        uni.showToast({
          title: '支付参数错误',
          icon: 'none',
          duration: 2000
        });
        return;
      }

      // #ifdef MP-WEIXIN
      try {
        this.safeHideLoading();
        // 获取package参数（后端返回的字段名是packageStr，因为package是Java保留字）

        // 验证必要参数
        if (!paymentData.signature || !paymentData.paySign || !paymentData.signData) {
          console.error('[VIP会员] 支付参数不完整:', paymentData);
          uni.showToast({
            title: '支付参数不完整，请重试',
            icon: 'none',
            duration: 2000
          });
          return;
        }

        const totalAmount = Number(paymentData.activitySellingPrice || 0) * Number(paymentData.quantity || paymentData.buyQuantity || 1)
        if (totalAmount < 100) {
          const deviceInfo = uni.getDeviceInfo();
          if (deviceInfo.romName == 'ios') {
            uni.showModal({
              title: '提示',
              content: '苹果设备虚拟支付最低 1元',
              showCancel: true
            });
            return;
          }
        }
        // 微信小程序支
        const payResult = await new Promise((resolve, reject) => {
          uni.requestVirtualPayment({
            signData: paymentData.signData,
            mode: 'short_series_goods',
            paySig: paymentData.paySign,
            signature: paymentData.signature,
            success: (res) => {
              console.log('[VIP会员] 微信支付成功:', res);
              resolve(res);
            },
            fail: (err) => {
              console.error('[VIP会员] 微信支付失败:', err);
              reject(err);
            }
          });
        });
        uni.showLoading({
          title: '处理中...'
        })
        this.startPolling(paymentData)
      } catch (error) {
        this.safeHideLoading();
        console.error('[VIP会员] 微信支付异常:', error);


        setTimeout(() => {
          if (error.errMsg && error.errMsg.includes('cancel')) {
            uni.showToast({
              title: '已取消支付',
              icon: 'none',
              duration: 2000
            });
          } else {
            uni.showToast({
              title: '支付失败',
              icon: 'none',
              duration: 3000
            });
          }
        }, 100);


      }
      // #endif

      // #ifndef MP-WEIXIN
      // 非微信小程序环境，提示用户
      this.safeHideLoading();
      uni.showModal({
        title: '提示',
        content: '请在微信小程序中完成支付',
        showCancel: false
      });
      // #endif
    },
    startPolling(orderInfo) {
      let pollTimes = 0;
      this.stopPolling(),
        this.pollTimer = setInterval(async () => {
          pollTimes++;
          if (pollTimes > 60) {
            this.stopPolling();
            try {
              uni.hideLoading();
            } catch (e) { }
            uni.showToast({
              title: '支付结果确认较慢，请稍后在订单/会员页面查看，若已扣款未到账请联系客服',
              icon: 'none',
              duration: 3000
            });
            return;
          }
          try {
            const res = await this.$get(`/virtualPayment/paymentOrder/queryStatus?orderNo=${orderInfo.orderNo}&openId=${orderInfo.openId}`);
            if (res && res.code === 200) {

              if (res.data == 3) {
                this.stopPolling();

                try {
                  uni.hideLoading();
                } catch (e) { }
                const paidPlan = this.vipPlans[this.selectedProductIndex];
                uni.showModal({
                  title: '支付成功',
                  content: `恭喜您成功开通${paidPlan.type}！\n有效期：${paidPlan.validDays}天（${paidPlan.cycle}）`,
                  showCancel: false,
                  success: () => {
                    // 刷新用户信息
                    this.refreshUserInfo();
                    // 返回上一页
                    setTimeout(() => {
                      uni.navigateBack();
                    }, 500);
                  }
                });
              } else if (res.data == 4) {
                this.stopPolling()
                try {
                  uni.hideLoading();
                } catch (e) { }
                uni.showToast({
                  title: '支付失败',
                  icon: 'none',
                  duration: 3000
                });
              } else if (res.data == 5) {
                this.stopPolling();
                try {
                  uni.hideLoading();
                } catch (e) { }
                uni.showToast({
                  title: '支付关闭',
                  icon: 'none',
                  duration: 3000
                });

              }
            }
          } catch (e) {
            console.error('Polling error:', e);
          }
        }, 1000);
    },
    stopPolling() {
      if (this.pollTimer) {
        clearInterval(this.pollTimer);
        this.pollTimer = null;
      }
    },
    /**
     * 刷新用户信息
     */
    async refreshUserInfo() {
      try {
        const res = await this.$get('/user/profile', {}, {
          showLoading: false
        });

        if (res.code === 200 && res.data) {
          // 更新本地存储的用户信息
          uni.setStorageSync('userInfo', res.data);
          this.userInfo = res.data;
        }

        // 同时刷新会员状态
        await this.loadMembershipStatus();
      } catch (error) {
        console.error('刷新用户信息失败:', error);
      }
    },
    showBenefitCompare() {
      console.log("查看权益对比");
      uni.navigateTo({
        url: "/subpages/mine/benefitCompare/benefitCompare",
      });
    },
    getPlanName(plan) {
      const names = {
        "personal-basic": "个人基础版",
        "personal-pro": "个人专业版",
        team: "团队版",
      };
      return names[plan] || "";
    },
  },
};
</script>

<style>
.vip-premium {
  display: inline-flex;
  align-items: center;
  padding: 4px 12px;
  margin-left: -12px;
  background: linear-gradient(135deg, #fef4e8 0%, #ffeedd 100%);
  border-radius: 20px;
  box-shadow: 0 2px 8px rgba(255, 152, 0, 0.1);
}

.vip-premium image {
  width: 12px;
  height: 12px;
  margin-right: 6px;
}

/* VIP到期时间样式 */
.vip-expire-text {
  margin-left: 12px;
  font-size: 22rpx;
  color: #ff9500;
  font-weight: normal;
}

/* 云空间入口 */
.storage-inline {
  display: inline-flex;
  align-items: center;
  margin-top: 10rpx;
  margin-left: -12px;
  padding: 4px 12px;
}

.storage-inline-label {
  font-size: 22rpx;
  color: #b8741a;
}

.storage-inline-used {
  font-size: 24rpx;
  color: #e08a1e;
  font-weight: 700;
  margin-left: 12rpx;
}

.storage-inline-sep {
  font-size: 20rpx;
  color: #cba56a;
  margin: 0 6rpx;
}

.storage-inline-total {
  font-size: 22rpx;
  color: #b8741a;
  font-weight: 400;
}

.storage-inline-arrow {
  margin-left: 6rpx;
  display: flex;
  align-items: center;
}

.category-icon {
  width: 48rpx;
  height: 48rpx;
  position: absolute;
  left: 0;
}

.avatar {
  width: 100rpx;
  height: 100rpx;
  border-radius: 50%;
  border: 1px solid #f0f0f0;
  margin-right: 30rpx;
}

/* 容器样式 */
.vip-page {
  height: 100vh;
  position: relative;
  overflow: hidden;
  background: linear-gradient(to bottom right, #fff, #b8daff);
}

.vip-container {
  /* background: url(/static/mine/cardbg.png) no-repeat;
  background-size: cover;
  background-position: center; */
  background: transparent;
  position: relative;
  box-sizing: border-box;
  /* 预留固定支付栏（协议行 + 提示行 + 按钮 ≈ 210rpx），避免权益对比表底部被遮挡 */
  padding-bottom: calc(232rpx + env(safe-area-inset-bottom));
}


/* 头部标题 */
.vip-header {
  margin-bottom: 30rpx;
}

.vip-title {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
}

/* 当前会员状态 */
.current-vip {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20rpx;
  padding-top: 70rpx;
  border-radius: 10rpx;
  margin-left: 24rpx;
  min-height: 210rpx;
  box-sizing: border-box;
  /* background-color: #fffbe6; */
}

.current-vip--skeleton {
  align-items: flex-start;
}

.vip-skeleton-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding-top: 6rpx;
}

.vip-skeleton-block {
  position: relative;
  overflow: hidden;
  background: #eef1f6;
}

.vip-skeleton-block::after {
  content: "";
  position: absolute;
  top: 0;
  left: -150%;
  width: 120%;
  height: 100%;
  background: linear-gradient(90deg, rgba(255, 255, 255, 0), rgba(255, 255, 255, 0.7), rgba(255, 255, 255, 0));
  animation: vip-skeleton-shimmer 1.4s ease-in-out infinite;
}

.avatar-skeleton {
  flex-shrink: 0;
}

.vip-skeleton-line {
  border-radius: 999rpx;
}

.vip-skeleton-line--title {
  width: 220rpx;
  height: 40rpx;
  margin-bottom: 22rpx;
}

.vip-skeleton-line--tag {
  width: 320rpx;
  height: 48rpx;
  margin-bottom: 20rpx;
}

.vip-skeleton-line--storage {
  width: 360rpx;
  height: 44rpx;
}

.vip-info {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  margin-bottom: 10rpx;
}

.vip-level {
  font-size: 40rpx;
  color: #000;
  font-weight: bold;
}

.vip-premium image {
  width: 16px;
  height: 16px;
  margin-right: 6px;
}

.vip-code {
  position: relative;
  font-size: 24rpx;
  color: #666;
  display: flex;
  align-items: center;
  background-color: #bfbfbf;
  padding: 5rpx 10rpx;
  padding-left: 50rpx;
  border-radius: 10rpx;
}

.free-version {
  display: flex;
  align-items: center;
}

.free-version text {
  font-size: 24rpx;
  color: #666;
  margin-right: 15rpx;
}

.copy-btn {
  color: #333;
  font-size: 24rpx;
  padding: 5rpx 15rpx;
  border-radius: 20rpx;
  border: none;
}

/* 分割线 */
.divider {
  height: 1rpx;
  background-color: #e0e0e0;
  margin: 30rpx 0;
}

/* 会员版本选择 */
.vip-options {
  padding: 30rpx;
  border-top-right-radius: 20rpx;
  border-top-left-radius: 20rpx;
  margin-bottom: 20rpx;
}

.section-title {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
  margin-bottom: 20rpx;
  display: block;
}

/* 横向排列的会员卡容器 */
.vip-plans {
  white-space: nowrap;
  width: 100%;
  margin-bottom: 20rpx;
}

/* 会员卡样式 - 横向排列 */
/* .vip-card {
  display: inline-block;
  width: 280rpx;
  height: 450rpx;
  justify-content: space-between;
  border: 1rpx solid #e0e0e0;
  background-color: #f9f9f9;
  border-radius: 10rpx;
  padding: 20rpx;
  margin-right: 20rpx;
  vertical-align: top;
  white-space: normal;
}

.vip-style {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  height: 100%;
}

.vip-card:last-child {
  margin-right: 0;
}

.vip-card.active {
  border-color: #ff9500;
  background-color: #fffaf0;
}

.vip-card-header {
  margin-bottom: 15rpx;
  text-align: center;
}

.vip-card-title {
  font-size: 28rpx;
  font-weight: bold;
  color: #333;
  margin-right: 15rpx;
}

.vip-card-subtitle {
  font-size: 24rpx;
  color: #666;
} */

/* 价格样式 */
/* .vip-price {
  margin: 15rpx 0;
  text-align: center;
}

.price {
  font-size: 32rpx;
  font-weight: bold;
  color: #ff9500;
}

.period {
  font-size: 24rpx;
  color: #999;
}

.vip-card-benefit {
  font-size: 24rpx;
  color: #666;
  margin-bottom: 20rpx;
  min-height: 70rpx;
} */

/* 权益对比链接 */
.benefit-compare {
  text-align: center;
  margin-top: 30rpx;
}

.benefit-compare text {
  color: #ff9500;
  font-size: 26rpx;
}

.vip-detail {
  background-color: #fff;
  padding: 32rpx;
  border-radius: 20rpx 20rpx 0 0;
  min-height: 560rpx;
  box-sizing: border-box;
}

/* 底部固定支付栏 - 美化版 */
.payment-footer {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  background: linear-gradient(180deg, #fffaf0 0%, #ffffff 42%);
  border-radius: 28rpx 28rpx 0 0;
  border-top: 1rpx solid rgba(245, 166, 35, 0.14);
  box-shadow: 0 -8rpx 32rpx rgba(255, 168, 60, 0.12);
  padding: 14rpx 30rpx calc(24rpx + env(safe-area-inset-bottom));
  z-index: 100;
  box-sizing: border-box;
}

.agreement-row {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 6rpx 0 10rpx;
}

.agreement-text {
  font-size: 23rpx;
  color: #8a6a3a;
  margin-left: 8rpx;
}

.agreement-link {
  font-size: 23rpx;
  color: #f5a623;
  font-weight: 500;
}

.payment-container {
  margin-top: 8rpx;
  background-color: transparent;
  display: flex;
  justify-content: space-between;
  position: relative;
  align-items: center;
}

/* 支付方式选择器 */
.payment-selector {
  display: flex;
  /* align-items: center; */
  justify-content: center;
  position: relative;
  padding: 10rpx 20rpx;
  /* border-radius: 30rpx; */
  /* background-color: #f7f7f7; */
}

.payment-icon {
  width: 40rpx;
  height: 40rpx;
  margin-right: 10rpx;
}

.payment-text {
  font-size: 26rpx;
  color: #333;
  margin-right: 10rpx;
}

/* 支付方式下拉框 */
.payment-dropdown {
  position: absolute;
  top: 60rpx;
  right: 10rpx;
  /* left: 0; */
  width: 280rpx;
  background-color: #fff;
  border-radius: 10rpx;
  box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.1);
  z-index: 101;
}

.dropdown-item {
  display: flex;
  align-items: center;
  padding: 20rpx;
  border-bottom: 1rpx solid #f0f0f0;
}

.dropdown-item:last-child {
  border-bottom: none;
}

.dropdown-icon {
  width: 40rpx;
  height: 40rpx;
  margin-right: 15rpx;
}

/* 价格和开通按钮 */
.payment-action {
  display: flex;
  align-items: center;
}

.price-info {
  display: flex;
  align-items: center;
  flex: 2;
  background-color: #feca9a;

  padding: 20rpx 0;
  justify-content: center;
  border-top-left-radius: 50rpx;
  border-bottom-left-radius: 50rpx;
  border-top-right-radius: 70rpx;
}

.current-price {
  font-size: 28rpx;
  font-weight: bold;
  color: #000;
  margin-right: 20rpx;
}

.original-price {
  font-size: 22rpx;
  color: #ff5500;
  text-decoration: line-through;
}

.pay-btn {
  flex: 1;
  color: #fff;
  font-size: 28rpx;
  flex-shrink: 0;
  background-color: #fa462f;
  padding: 20rpx 0;
  text-align: center;
  border-top-right-radius: 50rpx;
  border-bottom-right-radius: 50rpx;
  border-bottom-left-radius: 50rpx;
}

/* 遮罩层 */
.mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.5);
  z-index: 99;
}

.modal-content {
  padding: 40rpx;
}

.modal-content .u-input {
  margin-bottom: 20rpx;
}

.btn-ghost {
  flex: 1;
  margin-right: 20rpx;
  background: #fff7e6;
  border: 2rpx solid #f8c02e;
  color: #b07a1a;
  font-weight: 600;
  font-size: 28rpx;
  border-radius: 44rpx;
  height: 88rpx;
  line-height: 84rpx;
  text-align: center;
  box-sizing: border-box;
}

.btn-ghost:active {
  background: #ffedb8;
}

.btn-solid {
  flex: 2;
  background: linear-gradient(135deg, #ffc53d 0%, #ff8a3d 100%);
  color: white;
  font-weight: 600;
  font-size: 30rpx;
  letter-spacing: 2rpx;
  border-radius: 44rpx;
  height: 88rpx;
  line-height: 88rpx;
  text-align: center;
  box-shadow: 0 10rpx 24rpx rgba(255, 138, 61, 0.34);
}

.btn-solid:active {
  opacity: 0.88;
  transform: scale(0.98);
}

.btn-ghost::after,
.btn-solid::after {
  border: none;
}

/* 按钮禁用样式 */
.btn-disabled {
  opacity: 0.55;
  pointer-events: none;
}

.btn-ghost.btn-disabled {
  background: #f5f5f5;
  border-color: #d9d9d9;
  color: #999;
  box-shadow: none;
}

.btn-solid.btn-disabled {
  background: linear-gradient(to right, #d9d9d9, #bfbfbf);
  color: #999;
  box-shadow: none;
}

/* 降级提示样式 */
.downgrade-tooltip {
  position: absolute;
  top: -50rpx;
  left: 50%;
  transform: translateX(-50%);
  background: rgba(0, 0, 0, 0.7);
  color: #fff;
  font-size: 24rpx;
  padding: 10rpx 20rpx;
  border-radius: 8rpx;
  white-space: nowrap;
}

.upgrade-expire-hint {
  display: flex;
  align-items: center;
  justify-content: center;
  color: #333;
  font-size: 22rpx;
  padding: 0 0 12rpx;
}

.upgrade-welfare {
  margin-left: 12rpx;
  color: #16a34a;
  font-size: 20rpx;
}

/* ========== 套餐卡片 ========== */
.plan-scroll,
.plan-skeleton-scroll {
  width: 100%;
  margin-bottom: 30rpx;
  min-height: 252rpx;
}

.plan-list {
  display: flex;
  padding: 0 12rpx;
  gap: 20rpx;
  width: max-content;
  min-width: 100%;
  justify-content: center;
}

.plan-empty {
  width: 100%;
  padding: 90rpx 0;
  text-align: center;
  font-size: 26rpx;
  color: #999;
}

.plan-card {
  position: relative;
  flex-shrink: 0;
  width: 208rpx;
  min-height: 232rpx;
  padding: 30rpx 16rpx 32rpx;
  border-radius: 24rpx;
  background: #f8f8f8;
  border: 2rpx solid #e8e8e8;
  text-align: center;
  transition: all 0.25s ease;
  overflow: hidden;
  box-sizing: border-box;
}

.plan-card--skeleton {
  background: #f8f8f8;
  border-color: #efefef;
}

.plan-skeleton-price {
  display: flex;
  align-items: flex-end;
  justify-content: center;
  gap: 8rpx;
  margin-top: 22rpx;
}

.plan-skeleton-line {
  margin-left: auto;
  margin-right: auto;
  border-radius: 999rpx;
}

.plan-skeleton-line--name {
  width: 110rpx;
  height: 28rpx;
  margin-top: 6rpx;
}

.plan-skeleton-line--symbol {
  width: 20rpx;
  height: 24rpx;
  margin: 0;
}

.plan-skeleton-line--amount {
  width: 72rpx;
  height: 48rpx;
  margin: 0;
}

.plan-skeleton-line--cycle {
  width: 56rpx;
  height: 24rpx;
  margin: 0 0 4rpx;
}

.plan-skeleton-line--desc {
  width: 140rpx;
  height: 22rpx;
  margin-top: 26rpx;
}

.plan-card.active {
  background: linear-gradient(180deg, #fff9ef 0%, #fff0d6 100%);
  border-color: #f5a623;
  box-shadow: 0 8rpx 24rpx rgba(245, 166, 35, 0.24);
}

.plan-name {
  font-size: 24rpx;
  font-weight: 600;
  color: #333;
  margin-bottom: 16rpx;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.plan-card.active .plan-name {
  color: #b8741a;
}

.plan-price-row {
  display: flex;
  align-items: baseline;
  justify-content: center;
  line-height: 1;
}

.plan-symbol {
  font-size: 22rpx;
  font-weight: 700;
  color: #f85a00;
}

.plan-amount {
  font-size: 48rpx;
  font-weight: 700;
  color: #f85a00;
}

.plan-cycle {
  font-size: 20rpx;
  color: #999;
  margin-left: 2rpx;
}

.plan-card.active .plan-cycle {
  color: #c89243;
}

.plan-original {
  font-size: 20rpx;
  color: #bbb;
  text-decoration: line-through;
  margin-top: 8rpx;
}

.plan-storage {
  font-size: 20rpx;
  color: #5B86E5;
  margin-top: 8rpx;
  font-weight: 500;
}

.plan-card.active .plan-storage {
  color: #b8741a;
}

.plan-desc {
  font-size: 20rpx;
  color: #999;
  margin-top: 8rpx;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.plan-card.active .plan-desc {
  color: #b8741a;
}

.plan-check {
  position: absolute;
  right: 0;
  top: 0;
  width: 40rpx;
  height: 40rpx;
  background: #f5a623;
  border-radius: 0 22rpx 0 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}

/* 卡密支付弹出层样式 */
.popup-content {
  padding: 30rpx;
  background: linear-gradient(to bottom, #e6f7ff, #ffffff);
  border-radius: 20rpx;
  width: 300px;
  position: relative;
}

/* 关闭按钮样式 */
.close-btn {
  position: absolute;
  top: 20rpx;
  right: 20rpx;
  width: 60rpx;
  height: 60rpx;
  display: flex;
  justify-content: center;
  align-items: center;
  z-index: 10;
}

.popup-title {
  font-size: 36rpx;
  font-weight: 600;
  text-align: center;
  margin-bottom: 30rpx;
}

.input-item {
  margin-bottom: 30rpx;
}

.card-key-input {
  width: 100%;
  height: 80rpx;
  border: 1rpx solid #e0e0e0;
  border-radius: 10rpx;
  padding: 0 20rpx;
  box-sizing: border-box;
  text-align: center;
}

.agree-terms {
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 20rpx;
}

.checkbox {
  margin-right: 10rpx;
}

.selected-product {
  color: red;
  font-size: 14px;
}

.confirm-payment-btn {
  border-radius: 99px !important;
  background-color: #3b82f6 !important;
  color: #ffffff !important;
  border: none !important;
}

@keyframes vip-skeleton-shimmer {
  0% {
    left: -150%;
  }
  100% {
    left: 150%;
  }
}
</style>
