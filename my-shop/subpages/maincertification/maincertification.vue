<template>
  <view class="container gradient-bg2">
    <!-- 顶部导航栏 -->
    <view class="nav-bar" :style="{ 'padding-top': statusBarHeight + 'px' }">
      <view class="nav-content">
        <u-icon
            @click="goBack"
            style="position: absolute; left: 30rpx"
            name="arrow-left"
            size="45"
        ></u-icon>
        <view class="nav-title">开通支付</view>
      </view>
    </view>

    <!-- 可滚动内容区域 -->
    <scroll-view scroll-y style="flex: 1"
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
    <!-- 主体内容 -->
    <view class="content">
      <view style="border-radius: 20rpx" v-if="statusLoaded">
        <!-- 个人商户选项 -->
        <view
            v-if="!submittedType || submittedType === 'personal'"
            class="card"
            :class="{ 'card-active': shopType === 'personal' }"
            @click="selectType('personal')"
            @touchstart="touchStart('personal')"
            @touchend="touchEnd('personal')"
            :style="cardScale.personal"
        >
          <view class="card-header">
            <view class="card-title-row">
              <view class="card-title">个人</view>
              <view
                v-if="getStatusConfig('personal')"
                class="status-tag"
                :style="{ color: getStatusConfig('personal').color, backgroundColor: getStatusConfig('personal').bgColor }"
              >
                {{ getStatusConfig('personal').label }}
              </view>
            </view>
            <view class="card-desc"> 费率：0.0006 </view>
            <view class="text-size-12">
              <text>所需资料：</text>
              <text class="text-primary">本人身份证、银行卡、经营场所片</text>
            </view>
          </view>
          <view class="card-icon">
            <image src="https://qaw.wwyxc.xyz/api/files/images/public/user.png"></image>
          </view>

          <view
              class="card-footer"
              v-if="false"
              @click.stop="showTypeDesc('personal')"
          >
            <text class="type-desc">类型说明</text>
          </view>
        </view>
        <!-- 个体户选项 -->
        <view
            v-if="!submittedType || submittedType === 'individual'"
            class="card"
            :class="{ 'card-active': shopType === 'individual' }"
            @click="selectType('individual')"
            @touchstart="touchStart('individual')"
            @touchend="touchEnd('individual')"
            :style="cardScale.individual"
        >
          <view class="card-header">
            <view class="card-title-row">
              <view class="card-title">个体户</view>
              <view
                v-if="getStatusConfig('individual')"
                class="status-tag"
                :style="{ color: getStatusConfig('individual').color, backgroundColor: getStatusConfig('individual').bgColor }"
              >
                {{ getStatusConfig('individual').label }}
              </view>
            </view>
            <view class="card-desc"> 费率：0.0006 </view>
            <view class="text-size-12">
              <text>所需资料：</text>
              <text class="text-primary">本人经营执照、银行卡、身份证</text>
            </view>
          </view>
          <view class="card-icon">
            <image src="@/static/mine/store.png"></image>
          </view>

          <view
              class="card-footer"
              v-if="false"
              @click.stop="showTypeDesc('individual')"
          >
            <text class="type-desc">类型说明</text>
          </view>
        </view>

        <!-- 企业商户选项 -->
        <view
            v-if="!submittedType || submittedType === 'enterprise'"
            class="card"
            :class="{ 'card-active': shopType === 'enterprise' }"
            @click="selectType('enterprise')"
            @touchstart="touchStart('enterprise')"
            @touchend="touchEnd('enterprise')"
            :style="cardScale.enterprise"
        >
          <view class="card-header">
            <view class="card-title-row">
              <view class="card-title">企业</view>
              <view
                v-if="getStatusConfig('enterprise')"
                class="status-tag"
                :style="{ color: getStatusConfig('enterprise').color, backgroundColor: getStatusConfig('enterprise').bgColor }"
              >
                {{ getStatusConfig('enterprise').label }}
              </view>
            </view>
            <view class="card-desc"> 费率：0.0006 </view>
            <view class="text-size-12">
              <text>所需资料：</text>
              <text class="text-primary"
              >同一个企业的营业执照、法人身份证、对公账户</text
              >
            </view>
          </view>
          <view class="card-icon">
            <image src="https://qaw.wwyxc.xyz/api/files/images/public/company.png"></image>
          </view>

          <view
              class="card-footer"
              v-if="false"
              @click.stop="showTypeDesc('enterprise')"
          >
            <text class="type-desc">类型说明</text>
          </view>
        </view>
      </view>
      <!-- 营业执照办理提示 -->
      <view class="license-tip" v-if="false">
        <text>没有营业执照？</text>
        <text class="license-link" @click="handleLicense"
        >立即办理营业执照</text
        >
      </view>
      <view class="license-note" v-if="false"> 仅限个体工商户、公司/企业 </view>
    </view>
    </scroll-view>

    <!-- 底部按钮 -->
    <view class="footer-buttons">
      <!-- <button class="cancel-btn" @click="handleCancel">取消</button> -->
      <button class="confirm-btn" type="primary" @click="handleConfirm">
        下一步
      </button>
    </view>

    <!-- 类型说明弹窗（保持不变） -->
    <uni-popup ref="typeDescPopup" type="center">
      <view class="popup-content">
        <view class="popup-title">{{ popupTitle }}</view>
        <view class="popup-desc">{{ popupDesc }}</view>
        <button
            class="popup-btn"
            @click="closeTypeDesc"
            style="background-color: #07c160"
        >
          我知道了
        </button>
      </view>
    </uni-popup>

    
		<!-- Vip发布 - 支付开通权益检查 -->
   		<VipRelease ref="vip_release" title="开通VIP即可使用支付功能" description="开通会员，享受便捷收款服务" />

  </view>
</template>

<script>
import VipRelease from "@/components/Vip/release";
export default {
  components: {
			VipRelease
		},
  data() {
    return {
      shopType: "enterprise",
      cardScale: {
        // personal: "transform: scale(1)",
        // enterprise: "transform: scale(1)",
        // individual: "transform: scale(1)",
        personal: "",
        enterprise: "",
        individual: "",
      },
      statusLoaded: false,
      statusBarHeight: 0,
      navBarHeight: 44, // 默认值
      menuButtonHeight: 32, // 微信小程序胶囊按钮高度

      // 各类型商户申请状态
      merchantStatus: {
        personal: null,
        individual: null,
        enterprise: null
      },
      // 状态配置（基于后端返回的 overallStatus）
      statusConfig: {
        // 进件阶段
        ONBOARD_AUDITING: { label: '审核中', color: '#faad14', bgColor: '#fffbe6' },
        ONBOARD_REJECTED: { label: '已拒绝', color: '#ff4d4f', bgColor: '#fff2f0' },
        SUBMIT_FAILED: { label: '提交失败', color: '#ff4d4f', bgColor: '#fff2f0' },
        SUPPLEMENTING: { label: '需补件', color: '#fa8c16', bgColor: '#fff7e6' },
        FROZEN: { label: '已冻结', color: '#8c8c8c', bgColor: '#f5f5f5' },
        // 业务开通阶段
        BUSI_PENDING: { label: '待开通', color: '#1890ff', bgColor: '#e6f7ff' },
        BUSI_FAILED: { label: '开通失败', color: '#ff4d4f', bgColor: '#fff2f0' },
        AGREEMENT_PENDING: { label: '待签约', color: '#fa8c16', bgColor: '#fff7e6' },
        CHANNEL_PROCESSING: { label: '开通中', color: '#1890ff', bgColor: '#e6f7ff' },
        REALNAME_PENDING: { label: '实名认证中', color: '#fa8c16', bgColor: '#fff7e6' },
        REALNAME_FAILED: { label: '实名认证失败', color: '#ff4d4f', bgColor: '#fff2f0' },
        CHANNEL_FAILED: { label: '渠道失败', color: '#ff4d4f', bgColor: '#fff2f0' },
        WX_CONFIG_FAILED: { label: '微信商户绑定失败', color: '#ff4d4f', bgColor: '#fff2f0' },
        PROCESSING: { label: '处理中', color: '#1890ff', bgColor: '#e6f7ff' },
        SUCCESS: { label: '已开通', color: '#52c41a', bgColor: '#f6ffed' },
        UNKNOWN: { label: '未知', color: '#8c8c8c', bgColor: '#f5f5f5' }
      },

      popupTitle: "",
      popupDesc: "",
      typeDescriptions: {
        personal: {
          title: "个人商户说明",
          desc: "个人商户适合个体经营者，只需提供身份证即可快速开店。适合小规模经营，无需营业执照，但需遵守平台相关规定。",
        },
        enterprise: {
          title: "企业商户说明",
          desc: "企业商户需要提供营业执照等相关证件，适合公司或个体工商户。享有更多商家权益，可开展更多类型的经营活动。",
        },
        individual: {
          title: "个体户商户说明",
          desc: "个体户商户需要提供个体户营业执照，适合个体经营店铺。可在视频号、公众号等多场景卖货，满足中小规模经营需求。",
        },
      },
    };
  },
  onLoad() {
    this.initNavBar();
    this.loadMerchantStatus();
  },
  onShow() {
    this.loadMerchantStatus();
  },
  computed: {
    // 已提交进件的类型，如果有则只显示该类型卡片
    submittedType() {
      const types = ['personal', 'individual', 'enterprise'];
      for (const type of types) {
        if (this.merchantStatus[type] && this.merchantStatus[type].overallStatus) {
          return type;
        }
      }
      return null;
    }
  },
  methods: {
    goBack() {
      uni.navigateBack();
    },
    // 加载各类型商户申请状态（一次请求获取全部）
    async loadMerchantStatus() {
      try {
        const res = await this.$get('/merchant/onboard/userStatusAll');
        if (res && res.data) {
          // 后端返回 { PERSONAL: {...}, INDIVIDUAL: {...}, ENTERPRISE: {...} }
          this.merchantStatus.personal = res.data.PERSONAL || null;
          this.merchantStatus.individual = res.data.INDIVIDUAL || null;
          this.merchantStatus.enterprise = res.data.ENTERPRISE || null;
          // 如果有已提交的类型，自动选中
          if (this.submittedType) {
            this.shopType = this.submittedType;
          }
        }
      } catch (e) {
        console.log('获取商户状态失败:', e);
      } finally {
        this.statusLoaded = true;
      }
    },
    // 获取状态标签配置
    getStatusConfig(type) {
      const merchant = this.merchantStatus[type];
      if (!merchant || !merchant.overallStatus) return null;
      const config = this.statusConfig[merchant.overallStatus] || this.statusConfig['UNKNOWN'];
      return {
        ...config,
        label: merchant.statusBadgeText || merchant.overallStatusText || config.label
      };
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
    // 选择类型
    selectType(type) {
      this.shopType = type;
    },

    // 取消按钮
    handleCancel() {
      uni.navigateBack();
    },

    // 确定按钮
    async handleConfirm() {
      if (this.shopType === "") {
        uni.showToast({
          title: "请选择商户类型",
          icon: "none",
        });
        return;
      }

      // 检查VIP权益
      const vipOk = await this.$refs.vip_release.getconfig();
      if (!vipOk) return;


      const merchant = this.merchantStatus[this.shopType];
      const overallStatus = merchant?.overallStatus;

      // 根据整体状态确定跳转
      if (overallStatus) {
        // 已有申请记录，跳转到状态页面
        uni.navigateTo({
          url: `/subpages/maincertification/AuditStatus?type=${this.shopType}`
        });
        return;
      }

      // 未提交状态，跳转到表单页面
      if (this.shopType === "personal") {
        uni.navigateTo({
          url: '/subpages/maincertification/SubmitMaterialsPersonal'
        });
      } else {
        uni.navigateTo({
          url: '/subpages/maincertification/SubmitMaterials?type=' + this.shopType
        });
      }
    },

    // 触摸开始效果
    touchStart(type) {
      this.cardScale[type] = "transform: scale(0.98)";
    },

    // 触摸结束效果
    touchEnd(type) {
      this.cardScale[type] = "transform: scale(1.01)";
    },

    // 显示类型说明
    showTypeDesc(type) {
      this.popupTitle = this.typeDescriptions[type].title;
      this.popupDesc = this.typeDescriptions[type].desc;
      this.$refs.typeDescPopup.open();
    },

    // 关闭类型说明
    closeTypeDesc() {
      this.$refs.typeDescPopup.close();
    },

    // 处理营业执照办理
    handleLicense() {
      uni.showModal({
        title: "营业执照办理",
        content: "将为您跳转至营业执照办理指南",
        confirmColor: "#07C160",
        success: (res) => {
          if (res.confirm) {
            uni.navigateTo({
              url:
                  "/pages/webview/webview?url=" +
                  encodeURIComponent("https://www.example.com/license-guide"),
            });
          }
        },
      });
    },
    // 返回上一页
    handleBack() {
      uni.navigateBack();
    },
  },
};
</script>

<style lang="scss">
.infos {
  background-color: #fff;
  padding: 32rpx;
  border-radius: 20rpx;
  margin-top: 60rpx;

  .cardinfo {
    background-color: #fff;
    margin-bottom: 30rpx;
    display: flex;
    align-items: center;
    justify-content: space-between;

    &:last-child {
      margin-bottom: 10rpx;
    }

    &-title {
      font-size: 28rpx;
      font-weight: bold;
      color: #333;
      margin-bottom: 10rpx;
      line-height: 46rpx;
      letter-spacing: 2rpx;
    }

    &-desc {
      font-size: 24rpx;
      color: #666;
      margin-bottom: 10rpx;
      line-height: 40rpx;
      letter-spacing: 2rpx;
    }
  }
}

.card-active {
  border: 2rpx solid #74b0ff !important;
  box-shadow: 0 4rpx 20rpx rgba(#74b0ff, 0.2) !important;
  transform: scale(1.01);
}

.footer-buttons {
  display: flex;
  flex-shrink: 0;
  padding: 20rpx 30rpx;
  background-color: #fff;
  border-top: 1rpx solid #eee;
  gap: 20rpx;

  button {
    flex: 1;
    height: 90rpx;
    line-height: 90rpx;
    font-size: 32rpx;
    border-radius: 20rpx;
  }

  .cancel-btn {
    background-color: #f5f5f5;
    color: #666;
  }

  .confirm-btn {
    background-color: #3576F5;
    color: #fff;
    border-radius: 99px;
  }
}

.container {
  display: flex;
  flex-direction: column;
  height: 100vh;
  background-color: #f0f4f7;
}

/* 导航栏样式 */
.nav-bar {
  // background-color: #fff;
  color: #fff;
  flex-shrink: 0;
}

.nav-content {
  display: flex;
  justify-content: center;
  align-items: center;
  padding: 30rpx;
  position: relative;
  color: #000;
}

.nav-title {
  font-size: 36rpx;
  font-weight: bold;
}

.content {
  padding: 30rpx;
}

.title {
  font-size: 36rpx;
  // font-weight: bold;
  color: #666;
  margin-bottom: 20rpx;
  letter-spacing: 2rpx;
}

.notice {
  font-size: 26rpx;
  color: #999;
  margin-bottom: 40rpx;
}

.card {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin: 2rem 0;
  // box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
  transition: transform 0.2s ease;
  display: flex;
  align-items: center;
  justify-content: space-between;

  &-active {
    border: 1rpx solid #07c160;
    // box-shadow: 0 4rpx 20rpx rgba(#07C160, 0.2);
  }

  &-title {
    font-size: 32rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
    letter-spacing: 2rpx;
  }

  &-desc {
    font-size: 28rpx;
    color: #666;
    margin-bottom: 20rpx;
    line-height: 40rpx;
    letter-spacing: 2rpx;
  }

  .card-icon {
    padding: 28rpx;
    background-color: #f0f4f7;
    border-radius: 50%;
    margin-right: 32rpx;

    image {
      width: 60rpx;
      height: 60rpx;
    }
  }
}

.type-desc {
  font-size: 26rpx;
  color: #3684d8;
}

.license-tip {
  font-size: 28rpx;
  color: #666;
  text-align: center;
  margin-top: 40rpx;
}

.license-link {
  color: #07c160;
  margin-left: 10rpx;
  font-weight: bold;
}

.license-note {
  font-size: 24rpx;
  color: #999;
  text-align: center;
  margin-top: 10rpx;
}

.footer {
  padding: 20rpx 30rpx;
  background-color: #fff;
  border-top: 1rpx solid #eee;
}

.submit-btn {
  background-color: #07c160;
  color: #fff;
  border-radius: 50rpx;
  height: 90rpx;
  line-height: 90rpx;
  font-size: 32rpx;
  display: flex;
  align-items: center;
  justify-content: center;

  &[disabled] {
    background-color: #ccc !important;
  }
}

/* 弹窗样式 */
.popup-content {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 40rpx;
  width: 600rpx;

  .popup-title {
    font-size: 32rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
    text-align: center;
  }

  .popup-desc {
    font-size: 28rpx;
    color: #666;
    margin-bottom: 40rpx;
    line-height: 1.6;
  }

  .popup-btn {
    background-color: #07c160;
    color: #fff;
    border-radius: 50rpx;
    height: 80rpx;
    line-height: 80rpx;
    font-size: 30rpx;
  }
}

.card-title {
  font-size: 16px;
  font-weight: bold;
  margin-bottom: 15px;
  color: #333;
  font-size: 20px;
}

.card-title-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-bottom: 15px;

  .card-title {
    margin-bottom: 0;
  }
}

.status-tag {
  font-size: 22rpx;
  padding: 4rpx 16rpx;
  border-radius: 8rpx;
  font-weight: normal;
}
</style>
