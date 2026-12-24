<template>
  <view class="agent-page">
    <!-- 头部信息 -->
    <view class="agent-header">
      <view class="user-info">
        <image class="avatar-img" :src="avatarSrc" mode="aspectFill"></image>
        <view class="user-detail">
          <text class="username">{{ userInfo.nickname || '未登录' }}</text>
          <view class="user-level" v-if="agentPackageNames">
            <image class="level-pkg-image" :src="selectedPackageImage || '/static/default-package.png'"
              mode="aspectFit" />
            <text>{{ agentPackageNames }}</text>
            <text v-if="vipExpireTimeFormatted" class="expire-text">到期: {{ vipExpireTimeFormatted }}</text>
          </view>
        </view>
      </view>
      <view class="card-stats">
      </view>
    </view>

    <view class="package-div" v-if="dis.card_list && dis.card_list.length > 0">
      <view class="my_card_password">
        代理工作台({{ dis.z_nums }}张)
      </view>
      <view class="view_management" @click="getOpenCardList">
        查看管理
      </view>
    </view>

    <!-- 套餐选择 -->
    <view class="package-section">
      <view class="section-title">
        <text>代理商套餐</text>
      </view>
      <view class="package-list">
        <view v-for="(item, index) in agentPackages" :key="item.id" class="package-item"
          :class="{ active: currentPackage === index }" @click="selectPackage(index)">
          <!-- 套餐名称 -->
          <view class="package-name">{{ item.packageName }}</view>
          <!-- 套餐价格 -->
          <view class="package-price">
            <view class="price-row">
              <text class="activity-price">¥{{ formatSalePrice(item.activityPrice) }}</text>
              <text class="original-price"
                v-if="item.packagePrice && Number(item.packagePrice) > Number(item.activityPrice)">¥{{
                  formatSalePrice(item.packagePrice) }}</text>
            </view>
          </view>
          <!-- 套餐时长 -->
          <view class="package-info">
            <text v-if="item.durationValue">{{ item.durationValue }}{{ item.durationType == 1 ? '天' : item.durationType
              ==
              2 ? '个月' : '年' }}</text>
          </view>
          <!-- 赠送卡密 -->
          <view class="package-cards" v-if="item.cardConfigs && item.cardConfigs.length">
            <view class="card-label">含卡密</view>
            <view v-for="(cfg, ci) in item.cardConfigs" :key="ci" class="card-row">
              <text v-if="cfg.cardType == 2" class="gift-agent-text">{{ cfg.targetAgentPackageName }}
                ×{{ cfg.cardCount }}</text>
              <text v-else>{{ cfg.membershipPackageName }} ×{{ cfg.cardCount }}</text>
            </view>
          </view>
          <!-- 批发折扣标签 -->
          <view class="discount-tag">
            <text class="discount-label">卡密批发折扣：</text>
            <text class="discount-value">{{ item.discountRate * 10 || 10 }}折</text>
          </view>
          <!-- 推荐标签 -->
          <view class="recommend-tag" v-if="item.recommend">推荐</view>
        </view>
      </view>
    </view>

    <!-- 购买选项 -->
    <view class="purchase-options">

      <!-- <view class="option-row">
        <text class="option-label">购买数量</text>
        <view class="quantity-control">
          <view class="qty-btn" @click="changeQuantity(-1)">-</view>
          <view class="qty-input">{{quantity}}</view>
          <view class="qty-btn" @click="changeQuantity(1)">+</view>
        </view>
      </view> -->

      <view class="option-row payment-row" v-if="false">
        <text class="option-label">支付方式</text>
        <view class="payment-methods">
          <view class="payment-item" :class="{ active: payment === 'wechat' }" @click="selectPayment('wechat')">
            <text>微信支付</text>
            <view class="check-icon" v-if="payment === 'wechat'">✓</view>
          </view>
          <view class="payment-item" :class="{ active: payment === 'alipay' }" @click="selectPayment('alipay')">
            <text>支付宝</text>
            <view class="check-icon" v-if="payment === 'alipay'">✓</view>
          </view>
        </view>
      </view>
    </view>

    <!-- 底部操作栏 -->
    <view class="action-bar">
      <view class="agreement-row">
        <u-checkbox v-model="agreementChecked" shape="circle" active-color="#45A3FD" size="32"
          @change="agreementChecked = !agreementChecked"></u-checkbox>
        <text class="agreement-text" @click="agreementChecked = !agreementChecked">我已阅读并同意</text>
        <text class="agreement-link" @click="openAgreement">《权益充值协议》</text>
      </view>
      <view class="action-bar-bottom">
        <view class="price-summary">
          <text class="total-label">合计: </text>
          <text class="total-price">¥{{ totalPrice }}</text>
        </view>
        <!-- 降级提示 -->
        <view v-if="isActivateDowngrade" class="downgrade-tooltip">
          <text>不能购买低于当前等级套餐，请于套餐过期后购买</text>
        </view>
        <view class="action-buttons">
          <button class="card-activate-btn" :class="{ 'btn-disabled': purchaseDisabled }" :disabled="purchaseDisabled"
            @click="showAgentCardPopup">
            卡密激活
          </button>
          <button class="buy-btn" :class="{ 'btn-disabled': purchaseDisabled }" :disabled="purchaseDisabled"
            @click="handleBuy">
            微信购买
          </button>
        </view>
      </view>
    </view>

    <!-- 卡密激活弹窗 -->
    <uni-popup ref="agentCardPopup" type="center">
      <view class="card-popup-content">
        <view class="popup-icon">
          <text class="icon-text">卡</text>
        </view>
        <view class="popup-title">卡密激活</view>
        <view class="popup-pkg-info" v-if="agentPackages[currentPackage]">
          <text class="pkg-label">当前套餐</text>
          <text class="pkg-name">{{ agentPackages[currentPackage].packageName }}</text>
        </view>
        <!-- 降级提示 -->
        <view v-if="isActivateDowngrade" class="activate-downgrade-tooltip">
          <text>不能购买低于当前等级套餐，请于套餐过期后购买</text>
        </view>
        <view class="input-wrapper">
          <input class="card-input" v-model="agentCardNo" placeholder="请输入卡密卡号" :maxlength="30" />
        </view>
        <view class="popup-buttons">
          <button class="popup-cancel-btn" @click="closeAgentCardPopup">取消</button>
          <button class="popup-confirm-btn" :class="{ 'popup-btn-disabled': isActivateDowngrade }"
            :disabled="isActivateDowngrade" @click="activateAgentCard" :loading="activateLoading">确认激活</button>
        </view>
      </view>
    </uni-popup>

  </view>
</template>

<script>
import { image, post } from "../../utils/http";
import env from '@/config/env.js';
import { launchAppMiniProgramPage } from '@/utils/paymentBridge.js';

export default {
  data() {
    return {
      currentPackage: 0,
      quantity: 1,
      payment: 'wechat',
      userInfo: {
        nickname: '张三',
        isAgent: false,
        agentLevel: '',
        avatar: ''
      },
      dis: {
        activate_nums: 0,
        inactiveNums: 0,
        name: '',
        z_nums: 0,
        card_list: []
      },
      totalCards: 0,
      activatedCards: 0,
      agentCardNo: '',
      activateLoading: false,
      agreementChecked: true,
      vipExpireTime: null,
      userInfoLoaded: false,
      miniProgramPayReturnHandler: null,
      lastHandledMiniProgramPaySignature: '',

      // 静态套餐数据，后续可对接 API
      // @author BlackJack
      // @date 2026-01-15
      agentPackages: [
      ],


    }
  },
  computed: {
    avatarSrc() {
      if (!this.userInfoLoaded) return '';
      return this.userInfo.userAvatar || 'https://foruda.gitee.com/avatar/1712499563041832938/964290_cjlgb_1712499563.png';
    },
    firstOwnedPackage() {
      if (!this.dis.card_list || this.dis.card_list.length === 0) return null
      const lastId = this.dis.card_list[this.dis.card_list.length - 1].agentId
      return this.agentPackages.find(p => p.id === lastId) || null
    },
    agentPackageNames() {
      const pkg = this.firstOwnedPackage
      return pkg ? pkg.packageName : ''
    },
    selectedPackageImage() {
      const pkg = this.firstOwnedPackage
      return pkg ? (pkg.packageImage || '') : ''
    },
    vipExpireTimeFormatted() {
      if (!this.vipExpireTime) return ''
      try {
        const d = new Date(this.vipExpireTime)
        if (isNaN(d.getTime())) return ''
        const y = d.getFullYear()
        const m = String(d.getMonth() + 1).padStart(2, '0')
        const day = String(d.getDate()).padStart(2, '0')
        return `${y}-${m}-${day}`
      } catch (e) {
        return ''
      }
    },
    totalPrice() {
      const pkg = this.agentPackages[this.currentPackage]
      if (!pkg) return '0.00'
      const price = this.getSalePrice(pkg)
      return (price * this.quantity).toFixed(2)
    },
    // 用户当前生效的最高等级套餐信息 { level, price, sortOrder }
    currentAgentBest() {
      if (!this.dis.card_list || this.dis.card_list.length === 0) return null
      const ownedIds = new Set(this.dis.card_list.map(item => item.agentId))
      let bestLevel = null
      let bestPrice = 0
      let bestSortOrder = null
      this.agentPackages.forEach(pkg => {
        if (ownedIds.has(pkg.id)) {
          const level = pkg.agentLevel || 99
          const price = this.getSalePrice(pkg)
          const sort = pkg.sortOrder != null ? pkg.sortOrder : 0
          // 数字越小等级越高，取最高等级；同级取最高价格
          if (bestLevel === null || level < bestLevel || (level === bestLevel && price > bestPrice)) {
            bestLevel = level
            bestPrice = price
          }
          // 取最大的 sortOrder（数字越大 = 等级越高）
          if (bestSortOrder === null || sort > bestSortOrder) {
            bestSortOrder = sort
          }
        }
      })
      return bestLevel !== null ? { level: bestLevel, price: bestPrice, sortOrder: bestSortOrder } : null
    },
    // 主界面选择的套餐是否为降级
    // 规则：
    //   1. 先比 agentLevel：选中等级 > 当前等级(数字大=等级低) → 降级，阻止
    //   2. 选中等级 < 当前等级 → 升级，允许
    //   3. 同级 → 比 sortOrder（数字越小=等级越低）：选中 < 当前 → 降级，阻止
    isActivateDowngrade() {
      const best = this.currentAgentBest
      if (!best) return false
      const selectedPkg = this.agentPackages[this.currentPackage]
      if (!selectedPkg) return false
      // 保留 agentLevel 一级/二级判断
      const selectedLevel = selectedPkg.agentLevel || 99
      // 等级不同：数字大 = 等级低 = 降级
      if (selectedLevel > best.level) return true
      // 等级不同：数字小 = 等级高 = 升级，允许
      if (selectedLevel < best.level) return false
      // 同一 agentLevel 内，用 sortOrder 判断
      const selectedSort = selectedPkg.sortOrder != null ? selectedPkg.sortOrder : 0
      const bestSort = best.sortOrder != null ? best.sortOrder : 0
      // sortOrder 数字越小 = 等级越低，selectedSort < bestSort → 降级，禁止
      if (selectedSort < bestSort) return true
      // selectedSort >= bestSort → 续费/升级，允许
      return false
    },
    // 按钮是否禁用（无售价或降级）
    purchaseDisabled() {
      const pkg = this.agentPackages[this.currentPackage]
      const priceInvalid = !this.hasSalePrice(pkg)
      return priceInvalid || this.isActivateDowngrade
    }
  },
  onLoad() {
    this.miniProgramPayReturnHandler = (payload = {}) => {
      this.handleMiniProgramPayReturn(payload)
    }
    uni.$on('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler)
    this.loadUserInfo()
    this.loadEarningsData()

  },
  onShow() {
    this.consumeMiniProgramPayReturn()
    if (this._isPaying) return
    this.getagentdis();
    this.loadMembershipStatus();
  },
  onUnload() {
    if (this.miniProgramPayReturnHandler) {
      uni.$off('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler)
      this.miniProgramPayReturnHandler = null
    }
  },
  methods: {
    safeHideLoading() {
      try {
        uni.hideLoading()
      } catch (e) {
        // ignore
      }
    },
    consumeMiniProgramPayReturn() {
      const payload = uni.getStorageSync('__mini_program_pay_return__')
      if (payload) {
        this.handleMiniProgramPayReturn(payload)
      }
    },
    async handleMiniProgramPayReturn(payload = {}) {
      if (!payload) {
        return false
      }
      if (payload.payResult === 'cancel') {
        const signature = [
          payload.payResult || '',
          payload.bizType || '',
          payload.orderNo || '',
          payload.bridgeNo || ''
        ].join('|')
        if (signature && signature === this.lastHandledMiniProgramPaySignature) {
          return false
        }
        this.lastHandledMiniProgramPaySignature = signature
        uni.removeStorageSync('__mini_program_pay_return__')
        this.safeHideLoading()
        this._isPaying = false
        uni.showToast({
          title: '你已取消支付',
          icon: 'none'
        })
        return true
      }
      if (!payload || payload.payResult !== 'success' || payload.bizType !== 'virtual_agent_package') {
        return false
      }

      const signature = [
        payload.payResult || '',
        payload.bizType || '',
        payload.orderNo || '',
        payload.bridgeNo || ''
      ].join('|')
      if (signature && signature === this.lastHandledMiniProgramPaySignature) {
        return false
      }
      this.lastHandledMiniProgramPaySignature = signature

      uni.removeStorageSync('__mini_program_pay_return__')
      this.safeHideLoading()
      this._isPaying = false

      try {
        await Promise.all([
          this.getagentdis(),
          this.loadMembershipStatus()
        ])
      } catch (e) {}

      const selectedPkg = this.agentPackages[this.currentPackage]
      const content = selectedPkg
        ? `已成功购买${selectedPkg.packageName}`
        : '代理商套餐支付成功'

      setTimeout(() => {
        uni.showModal({
          title: '支付成功',
          content,
          showCancel: false
        })
      }, 80)
      return true
    },
    getSalePrice(item) {
      const price = Number(item && item.activityPrice)
      return price > 0 ? price : 0
    },
    hasSalePrice(item) {
      return this.getSalePrice(item) > 0
    },
    formatSalePrice(value) {
      const price = Number(value)
      return price > 0 ? price.toFixed(2) : '0.00'
    },
    openAgreement() {
      uni.navigateTo({
        url: '/subpages/agreement/recharge-agreement'
      });
    },
    loadMembershipStatus() {
      return this.$get('/membership/status', {}, { showLoading: false }).then(res => {
        if (res && res.code === 200 && res.data) {
          this.vipExpireTime = res.data.agentExpireTime || null;
        }
      }).catch(() => { });
    },
    getagentdis() {
      //获取用户当前购买的套餐 以及套餐的名称和总卡密数量和已经激活的卡密数量
      return this.$get('/membership/agent/dis').then(res => {
        if (res.code === 200 && res.data) {
          this.dis = res.data

        }
        this.loadAgentPackages()
        // 如果 API 返回空数据，保留静态数据
      }).catch(() => {
        // API 请求失败时保留静态数据
        console.log('使用静态套餐数据');
      });
    },
    loadAgentPackages() {
      // 尝试从 API 加载套餐数据，失败时使用静态数据
      post('/packageCard/all').then(res => {
        if (res.code === 200 && res.data && res.data.length > 0) {
          //判断是否已经购买了套餐
          if (this.dis.card_list.length >= 0) {
            //判断那些购买了 添加
            let agentIds = this.dis.card_list.map(item => item.agentId);
            let agentIdSet = new Set(agentIds);
            this.agentPackages = res.data.map(pkg => ({
              ...pkg,
              is_selected: agentIdSet.has(pkg.id) ? 1 : 0
            }))


          }
        }
        // 如果 API 返回空数据，保留静态数据
      }).catch(() => {
        // API 请求失败时保留静态数据
        console.log('使用静态套餐数据');
      });
    },
    async loadUserInfo() {
      try {
        const data = await this.$get('/user/profile', {}, { showLoading: false });
        if (data && data.data) {
          const avatarUrl = data.data.avatarUrl || '';
          this.userInfo = { ...this.userInfo, ...data.data, userAvatar: avatarUrl };
        }
      } catch (err) {
        this.userInfo.userAvatar = '';
      } finally {
        this.userInfoLoaded = true;
      }
    },
    loadEarningsData() {
      // 保留方法但不再加载收益数据
    },
    selectPackage(index) {
      this.currentPackage = index
    },
    /**
     * 修改购买数量
     * @param {number} num 变化量 (+1 或 -1)
     * @author BlackJack
     * @date 2026-01-15
     */
    changeQuantity(num) {
      let newVal = this.quantity + num
      if (newVal < 1) newVal = 1
      if (newVal > 10) newVal = 10
      this.quantity = newVal
    },
    /**
     * 选择支付方式
     * @param {string} method 支付方式 ('wechat' 或 'alipay')
     * @author BlackJack
     * @date 2026-01-15
     */
    selectPayment(method) {
      this.payment = method
    },
    /**
     * 打开卡密激活弹窗
     * @author BlackJack
     * @date 2026-02-15
     */
    showAgentCardPopup() {
      if (this.isActivateDowngrade) {
        uni.showToast({ title: '不能购买低于当前等级套餐，请于套餐过期后购买', icon: 'none', duration: 2000 })
        return
      }
      const selectedPkg = this.agentPackages[this.currentPackage]
      if (!this.hasSalePrice(selectedPkg)) {
        uni.showToast({ title: '售价未配置，暂不可购买', icon: 'none', duration: 2000 })
        return
      }
      if (!this.agreementChecked) {
        uni.showToast({ title: '请先阅读并同意《权益充值协议》', icon: 'none', duration: 2000 })
        return
      }
      this.agentCardNo = ''
      this.$refs.agentCardPopup.open()
    },
    /**
     * 关闭卡密激活弹窗
     * @author BlackJack
     * @date 2026-02-15
     */
    closeAgentCardPopup() {
      this.$refs.agentCardPopup.close()
    },
    /**
     * 卡密激活代理商资格
     * @author BlackJack
     * @date 2026-02-15
     */
    async activateAgentCard() {
      if (!this.agentCardNo || !this.agentCardNo.trim()) {
        uni.showToast({ title: '请输入卡密卡号', icon: 'none' })
        return
      }
      const selectedPkg = this.agentPackages[this.currentPackage]
      if (!selectedPkg) {
        uni.showToast({ title: '请选择套餐', icon: 'none' })
        return
      }
      this.activateLoading = true
      try {
        const res = await this.$post('/agent/activate/card', {
          cardAccount: this.agentCardNo.trim(),
          agentPackageId: String(selectedPkg.id)
        }, { showError: false })
        if (res && res.code === 200) {
          this.closeAgentCardPopup()
          const result = res.data
          uni.showModal({
            title: '激活成功',
            content: `已成功激活代理商资格！\n套餐：${result.packageName}\n获得卡密：${result.cardCount}张\n批发折扣：${(result.discountRate * 10).toFixed(1)}折`,
            showCancel: false,
            success: () => {
              this.getagentdis()
              this.loadMembershipStatus()
            }
          })
        } else {
          uni.showModal({
            title: '激活失败',
            content: res.message || '激活失败',
            showCancel: false
          })
        }
      } catch (error) {
        uni.showModal({
          title: '激活失败',
          content: error.message || '网络错误',
          showCancel: false
        })
      } finally {
        this.activateLoading = false
      }
    },
    /**
     * 跳转查看卡密页面
     */
    getOpenCardList() {
      //判断是否已经购买了套餐
      if (this.dis.card_list.length <= 0) {
        //弹出提示
        uni.showToast({
          title: '请先购买代理商套餐',
          icon: 'none',
          duration: 3000
        });
      } else {
        uni.navigateTo({ url: '/subpages/kami/cardList' })
      }

    },
    async handleBuy() {
      if (this.isActivateDowngrade) {
        uni.showToast({ title: '不能购买低于当前等级套餐，请于套餐过期后购买', icon: 'none', duration: 2000 })
        return
      }
      const pkg = this.agentPackages[this.currentPackage]
      if (!this.hasSalePrice(pkg)) {
        uni.showToast({ title: '售价未配置，暂不可购买', icon: 'none', duration: 2000 })
        return
      }
      if (!this.agreementChecked) {
        uni.showToast({ title: '请先阅读并同意《权益充值协议》', icon: 'none', duration: 2000 })
        return
      }
      console.log('[购买代理商套餐] 选中的套餐:', pkg)
      let packageId = pkg.id
      this._isPaying = true
      uni.showLoading({
        title: '创建订单中...'
      });
      try {
        // #ifdef APP-PLUS
        const launchQuery = [
          `bizType=${encodeURIComponent('virtual_agent_package')}`,
          `orderType=${encodeURIComponent('3')}`,
          `packageId=${encodeURIComponent(String(packageId))}`,
          `payAmount=${encodeURIComponent(String(this.getSalePrice(pkg).toFixed(2)))}`,
          `productName=${encodeURIComponent(String(pkg.packageName || '代理商套餐订单'))}`
        ]
        const merchantName = env.wechatMiniProgram && env.wechatMiniProgram.paymentMerchantName
          ? String(env.wechatMiniProgram.paymentMerchantName)
          : ''
        if (merchantName) {
          launchQuery.push(`merchantName=${encodeURIComponent(merchantName)}`)
        }
        const launchPath = `subpages/payment/bridge?${launchQuery.join('&')}`

        uni.showLoading({
          title: '正在打开微信...'
        })
        await launchAppMiniProgramPage(launchPath)
        this.safeHideLoading()
        uni.showToast({
          title: '已打开微信小程序支付页',
          icon: 'none',
          duration: 2500
        })
        return
        // #endif

        // 先获取微信登录code，用于获取当前支付者的实时openid
        let wxCode = '';
        let res
        // #ifdef MP-WEIXIN
        try {
          const loginRes = await new Promise((resolve, reject) => {
            uni.login({
              provider: 'weixin',
              success: resolve,
              fail: reject
            });
          });
          wxCode = loginRes.code || '';
          console.log('[购买代理商] 获取wx.login code:', wxCode);
        } catch (e) {
          console.warn('[购买代理商] 获取wx.login code失败，继续使用账号openid:', e);
        }
        res = await this.$post(`/virtualPayment/purchase`, {
          "orderType": 3, // 代理商套餐
          wxCode,
          packageId: packageId,
          quantity: 1
        });
        // #endif
        // #ifndef MP-WEIXIN
        const codeParam = wxCode ? `&code=${wxCode}` : '';
        res = await this.$post(`/membership/agent/wechat?packageId=${packageId}${codeParam}`, {});
        // #endif
        this.safeHideLoading();
        if (res && res.code === 200 && res.data) {
          // 获取支付参数，调起微信支付
          const paymentData = res.data;
          // 调起微信支付
          const paySuccess = await this.callWechatPay(paymentData);
          // 支付成功后刷新页面数据
          if (paySuccess) {
            uni.showToast({ title: '支付成功', icon: 'success' });
            // 延时刷新，等待后端回调处理完成
            setTimeout(() => {
              this._isPaying = false
              this.getagentdis();
              this.loadMembershipStatus();
            }, 1500);
          } else {
            setTimeout(() => { this._isPaying = false }, 1000)
          }
        } else {
          uni.showToast({
            title: res.message || '创建订单失败，请重试',
            icon: 'none',
            duration: 3000
          });
        }
      } catch (error) {
        this.safeHideLoading();
        const errMsg = error.errMsg || error.err_msg || error.message || ''
        if (errMsg.includes('cancel') || error.errCode === -2) {
          // 取消支付已在callWechatPay中处理，此处不重复提示
          setTimeout(() => { this._isPaying = false }, 1000)
        } else {
          this._isPaying = false
          uni.showToast({
            title: '购买失败: ' + (errMsg || '网络错误'),
            icon: 'none',
            duration: 3000
          });
        }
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
        uni.showToast({
          title: '支付参数错误',
          icon: 'none',
          duration: 2000
        });
        return;
      }


      try {
        // #ifdef MP-WEIXIN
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

        const totalAmount = paymentData.activitySellingPrice * paymentData.quantity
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
        // 微信小程序虚拟支付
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
        // #endif
        // #ifndef MP-WEIXIN
        // 获取package参数（后端返回的字段名是packageStr，因为package是Java保留字）
        // 兼容多种可能的字段名：packageStr, package, packageValue
        const packageValue = paymentData.packageStr || paymentData.package || paymentData.packageValue;

        // 验证必要参数
        if (!packageValue || !paymentData.paySign) {
          console.error('[VIP会员] 支付参数不完整:', {
            packageStr: paymentData.packageStr,
            package: paymentData.package,
            packageValue: paymentData.packageValue,
            paySign: paymentData.paySign
          });
          uni.showToast({
            title: '支付参数不完整，请重试',
            icon: 'none',
            duration: 2000
          });
          return;
        }
        console.log('[VIP会员] 调起支付参数:', {
          timeStamp: paymentData.timeStamp,
          nonceStr: paymentData.nonceStr,
          package: packageValue,
          signType: paymentData.signType,
          paySign: paymentData.paySign
        });
        // 微信小程序支付
        const payResult = await new Promise((resolve, reject) => {
          uni.requestPayment({
            provider: 'wxpay',
            timeStamp: paymentData.timeStamp || paymentData.timestamp,
            nonceStr: paymentData.nonceStr,
            package: packageValue,
            signType: paymentData.signType || 'MD5',
            paySign: paymentData.paySign,
            success: (res) => {
              console.log('[购买代理商] 微信支付成功:', res);
              resolve(res);
            },
            fail: (err) => {
              console.error('[购买代理商] 微信支付失败:', err);
              reject(err);
            }
          });
        });
        // #endif

        return true;

      } catch (error) {
        // 用户取消支付
        if (error.errMsg && error.errMsg.includes('cancel')) {
          setTimeout(() => {
            uni.showToast({
              title: '取消支付',
              icon: 'none',
              duration: 2000
            });
          }, 500);
        } else {
          uni.showToast({
            title: '支付失败: ' + (error.errMsg || '未知错误'),
            icon: 'none',
            duration: 3000
          });
        }
        return false;
      }


      // #ifndef MP-WEIXIN
      // 非微信小程序环境，提示用户
      uni.showModal({
        title: '提示',
        content: '请在微信小程序中完成支付',
        showCancel: false
      });
      return false;
      // #endif
    },


    /** 弃用 */
    handleBuy2() {
      const item = this.agentPackages[this.currentPackage];
      console.log(item, item.activityPrice, 9999999)
      const items = [{
        productId: item.id,
        productSpec: item.description,
        quantity: this.quantity,
        price: this.getSalePrice(item),
      }];
      const data = {
        items: items,
        orderType: 3,
        buyerRemark: `代理商-${item.packageName}`,
        addressId: 0,
        channel: 'WX',
        sellerId: 0
      };
      post('/order/verify', data).then(res => {
        if (res.code === 200) {
          if (res.data.variation) item.price = repairAmount;
          const content = `确定以微信支付方式支付${this.totalPrice}元购买${item.packageName}吗？`
          uni.showModal({
            title: "确认支付",
            content: content,
            success: (res) => {
              if (res.confirm) {
                post('/order/create', data).then(res => {
                  if (res.code === 200) {
                    const order = res.data;
                    post('/order/pay', {
                      orderNo: order.orderNo,
                      payMethod: 'WECHAT_MP',
                      scene: 'MINI_PROGRAM',
                    }).then(res => {
                      const payParams = res.data;
                      uni.requestPayment({
                        provider: 'wxpay', // 微信支付
                        timeStamp: payParams.timeStamp,
                        nonceStr: payParams.nonceStr,
                        package: payParams.package,
                        signType: payParams.signType,
                        paySign: payParams.paySign,
                        success: () => {
                          uni.showToast({
                            title: "支付成功",
                            icon: "success",
                          });
                        },
                        fail: (err) => {
                          console.log('err', err);
                          uni.showToast({
                            title: "支付已取消",
                            icon: "error",
                          });
                        }
                      });
                    })
                  }
                })
              }
            },
          });
        } else {
          uni.showToast({
            title: res.message,
            icon: "none",
          });
        }
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.agent-page {
  background-color: #f0f4f7;
  min-height: 100vh;
  padding: 32rpx;
  padding-bottom: 200rpx;
  box-sizing: border-box;
}

.agent-header {
  background-color: #45A3FD;
  padding: 30rpx;
  color: #fff;
  border-radius: 20rpx;
  box-shadow: 2px 2px 8px rgba(0, 0, 0, 0.3);

  .user-info {
    display: flex;
    align-items: center;
    margin-bottom: 30rpx;

    .avatar-img {
      width: 100rpx;
      height: 100rpx;
      border-radius: 50%;
      border: 3rpx solid rgba(255, 255, 255, 0.5);
      margin-right: 20rpx;
      background-color: rgba(255, 255, 255, 0.3);
    }

    .user-detail {
      display: flex;
      flex-direction: column;

      .username {
        font-size: 36rpx;
        font-weight: bold;
        margin-bottom: 10rpx;
        color: #fff;
      }

      .user-level {
        font-size: 24rpx;
        background-color: rgba(255, 255, 255, 0.2);
        padding: 5rpx 15rpx;
        border-radius: 20rpx;
        align-self: flex-start;
        color: #fff;
        display: inline-flex;
        align-items: center;

        .level-pkg-image {
          width: 36rpx;
          height: 36rpx;
          margin-right: 8rpx;
          border-radius: 6rpx;
        }

        .expire-text {
          margin-left: 12rpx;
          font-size: 22rpx;
          color: rgba(255, 255, 255, 0.8);
        }
      }
    }
  }

  .card-stats {
    display: flex;
    justify-content: space-around;
    padding: 20rpx 0;

    .stat-item {
      text-align: center;

      .stat-label {
        font-size: 28rpx;
        display: block;
        margin-bottom: 10rpx;
        color: #fff;
      }

      .stat-value {
        font-size: 40rpx;
        font-weight: bold;
        color: #fff;
      }
    }
  }
}

.section-title {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 25rpx 30rpx;
  font-size: 32rpx;
  font-weight: bold;
  background-color: #fff;
  border-bottom: 1rpx solid #f0f0f0;

  .view-all {
    font-size: 26rpx;
    color: #888;
    font-weight: normal;
  }
}

.package-section {
  margin: 20rpx 0;
  background-color: #fff;
  border-radius: 12rpx;
  overflow: hidden;

  .package-list {
    padding: 20rpx;
    display: flex;
    flex-wrap: wrap;
    justify-content: space-between;
  }

  .package-item {
    width: 48%;
    padding: 25rpx;
    margin-bottom: 20rpx;
    border-radius: 12rpx;
    border: 2rpx solid #e0e0e0;
    position: relative;
    transition: all 0.3s;
    background-color: #fff;
    box-sizing: border-box;

    &.active {
      border-color: #45A3FD;
      border-width: 2rpx;
      box-shadow: 0 0 10rpx rgba(69, 163, 253, 0.3);
    }

    .package-name {
      font-size: 28rpx;
      font-weight: bold;
      margin-bottom: 16rpx;
      color: #333;
      line-height: 1.3;
    }

    .package-price {
      margin-bottom: 16rpx;

      .price-row {
        display: flex;
        align-items: baseline;
        gap: 10rpx;
      }

      .activity-price {
        font-size: 40rpx;
        color: #f56c6c;
        font-weight: bold;
      }

      .current-price {
        font-size: 40rpx;
        color: #f56c6c;
        font-weight: bold;
      }

      .original-price {
        font-size: 24rpx;
        color: #999;
        text-decoration: line-through;
      }
    }

    .package-info {
      display: flex;
      justify-content: space-between;
      font-size: 22rpx;
      color: #888;
      margin-bottom: 16rpx;
      padding-bottom: 14rpx;
      border-bottom: 1rpx solid #f0f0f0;
    }

    .package-cards {
      .card-label {
        font-size: 22rpx;
        color: #999;
        margin-bottom: 8rpx;
      }

      .card-row {
        font-size: 24rpx;
        color: #555;
        line-height: 1.6;
      }

      .gift-agent-text {
        color: #ff9800;
      }
    }

    .discount-tag {
      display: flex;
      align-items: center;

      .discount-label {
        font-size: 24rpx;
        color: #555;
      }

      .discount-value {
        font-size: 24rpx;
        color: #555;
      }
    }

    &.active .discount-tag .discount-value {
      color: #555;
    }

    .recommend-tag {
      position: absolute;
      top: 0;
      right: 0;
      background-color: #f96a79;
      color: #fff;
      font-size: 20rpx;
      padding: 4rpx 16rpx;
      border-radius: 0 12rpx 0 12rpx;
    }
  }
}

.purchase-options {
  background-color: #fff;
  margin: 20rpx 0;
  padding: 0 30rpx;
  border-radius: 12rpx;

  .option-row {
    padding: 25rpx 0;
    border-bottom: 1rpx solid #f0f0f0;
    display: flex;
    align-items: center;
    justify-content: space-between;

    &:last-child {
      border-bottom: none;
    }

    .option-label {
      font-size: 30rpx;
      color: #333;
    }

    .quantity-control {
      display: flex;
      align-items: center;

      .qty-btn {
        width: 50rpx;
        height: 50rpx;
        line-height: 50rpx;
        text-align: center;
        border: 1rpx solid #ddd;
        background-color: #f9f9f9;
        font-size: 30rpx;
        border-radius: 8rpx;
        cursor: pointer;

        &:active {
          background-color: #eee;
        }
      }

      .qty-input {
        width: 80rpx;
        text-align: center;
        height: 50rpx;
        line-height: 50rpx;
        margin: 0 15rpx;
        border: 1rpx solid #ddd;
        border-radius: 8rpx;
        font-size: 28rpx;
        background-color: #fff;
      }
    }

    .payment-methods {
      display: flex;
      gap: 20rpx;

      .payment-item {
        display: flex;
        align-items: center;
        padding: 12rpx 20rpx;
        border: 1rpx solid #ddd;
        border-radius: 8rpx;
        background-color: #f9f9f9;
        cursor: pointer;
        position: relative;
        font-size: 28rpx;

        &.active {
          border-color: #45A3FD;
          background-color: #f0f8ff;
          color: #45A3FD;
        }

        .check-icon {
          margin-left: 8rpx;
          color: #45A3FD;
          font-weight: bold;
          font-size: 24rpx;
        }

        &:active {
          opacity: 0.8;
        }
      }
    }
  }
}

.action-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  height: auto;
  background-color: #fff;
  display: flex;
  flex-direction: column;
  padding: 0 30rpx;
  padding-bottom: 20rpx;
  box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.1);
  z-index: 10;

  .agreement-row {
    display: flex;
    align-items: center;
    padding: 16rpx 0 10rpx;
  }

  .agreement-text {
    font-size: 24rpx;
    color: #666;
    margin-left: 8rpx;
  }

  .agreement-link {
    font-size: 24rpx;
    color: #45A3FD;
  }

  .action-bar-bottom {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  .price-summary {
    flex: 1;

    .total-label {
      font-size: 28rpx;
      color: #666;
    }

    .total-price {
      font-size: 36rpx;
      color: #f56c6c;
      font-weight: bold;
    }
  }

  .action-buttons {
    display: flex;
    gap: 16rpx;
    flex-shrink: 0;
  }

  .card-activate-btn {
    background: #fff;
    color: #45A3FD;
    border: 2rpx solid #45A3FD;
    border-radius: 50rpx;
    padding: 0 40rpx;
    height: 80rpx;
    line-height: 76rpx;
    font-size: 28rpx;

    &:active {
      background-color: #f0f7ff;
    }
  }

  .buy-btn {
    background: linear-gradient(135deg, #45A3FD, #2c82d2);
    color: #fff;
    border-radius: 50rpx;
    padding: 0 40rpx;
    height: 80rpx;
    line-height: 70rpx;
    font-size: 28rpx;
    box-shadow: 0 4rpx 10rpx rgba(69, 163, 253, 0.3);

    &:active {
      opacity: 0.9;
    }

    &.btn-disabled {
      background: linear-gradient(135deg, #ccc, #b0b0b0);
      color: #999;
      box-shadow: none;
      pointer-events: none;
    }
  }

  .card-activate-btn.btn-disabled {
    background: #f5f5f5;
    border-color: #d9d9d9;
    color: #999;
    pointer-events: none;
  }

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
}

.package-div {
  display: flex;
  align-items: center;
  background: linear-gradient(100deg, #e8f3ff, #f5faff);
  border: 1rpx solid #d6eaff;
  box-sizing: border-box;
  margin: 20rpx 0;
  height: 100rpx;
  padding: 0 24rpx 0 30rpx;
  border-radius: 12rpx;
}

.my_card_password {
  flex: 1;
  text-align: left;
  color: #2868a8;
  font-weight: 700;
}

.view_management {
  flex-shrink: 0;
  padding: 0 24rpx;
  line-height: 58rpx;
  border-radius: 30rpx;
  background-color: #45a3fd;
  color: #fff;
  font-size: 26rpx;
}

.image_yigoumai {
  width: 100rpx;
  height: 100rpx;
  position: absolute;
  top: 0px;
  right: -1rpx;
}

.card-popup-content {
  width: 620rpx;
  background-color: #fff;
  border-radius: 24rpx;
  padding: 50rpx 40rpx 40rpx;
  box-sizing: border-box;

  .popup-icon {
    width: 80rpx;
    height: 80rpx;
    border-radius: 50%;
    background: linear-gradient(135deg, #45A3FD, #2c82d2);
    margin: 0 auto 24rpx;
    display: flex;
    align-items: center;
    justify-content: center;

    .icon-text {
      font-size: 32rpx;
      color: #fff;
      font-weight: bold;
    }
  }

  .popup-title {
    font-size: 36rpx;
    font-weight: bold;
    text-align: center;
    margin-bottom: 24rpx;
    color: #333;
  }

  .popup-pkg-info {
    display: flex;
    align-items: center;
    justify-content: center;
    margin-bottom: 24rpx;
    padding: 16rpx 24rpx;
    background-color: #f0f7ff;
    border-radius: 12rpx;
    border: 1rpx solid #d6e8fb;

    .pkg-label {
      font-size: 24rpx;
      color: #999;
      margin-right: 12rpx;
    }

    .pkg-name {
      font-size: 28rpx;
      color: #45A3FD;
      font-weight: bold;
    }
  }

  .activate-downgrade-tooltip {
    background-color: #fff3e0;
    color: #e65100;
    font-size: 24rpx;
    padding: 14rpx 20rpx;
    border-radius: 10rpx;
    margin-bottom: 24rpx;
    text-align: center;
    line-height: 1.5;
  }

  .input-wrapper {
    margin-bottom: 30rpx;
  }

  .card-input {
    width: 100%;
    height: 88rpx;
    border: 2rpx solid #d6e8fb;
    border-radius: 12rpx;
    padding: 0 24rpx;
    font-size: 28rpx;
    box-sizing: border-box;
    background-color: #fafcff;

    &:focus {
      border-color: #45A3FD;
    }
  }

  .popup-buttons {
    display: flex;
    gap: 20rpx;

    .popup-cancel-btn {
      flex: 1;
      height: 84rpx;
      line-height: 84rpx;
      text-align: center;
      border-radius: 44rpx;
      font-size: 28rpx;
      background-color: #f0f0f0;
      color: #666;
    }

    .popup-confirm-btn {
      flex: 1;
      height: 84rpx;
      line-height: 84rpx;
      text-align: center;
      border-radius: 44rpx;
      font-size: 28rpx;
      background: linear-gradient(135deg, #45A3FD, #2c82d2);
      color: #fff;
      box-shadow: 0 4rpx 12rpx rgba(69, 163, 253, 0.3);

      &.popup-btn-disabled {
        background: #ccc;
        color: #999;
        box-shadow: none;
      }
    }
  }
}
</style>
