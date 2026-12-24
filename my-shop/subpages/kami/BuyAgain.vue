<template>
  <view class="container">
    <!-- 会员卡密区域 -->
    <view class="section-title">会员卡密</view>

    <view class="card-grid">
      <view class="card-item" v-for="(item, index) in membershipList" :key="index">
        <text class="card-name">{{ item.name }}</text>
        <view class="price-row">
          <text class="card-price">¥{{ getDisplayPrice(item.price) }}</text>
          <text class="card-original-price" v-if="hasDiscount">¥{{ item.price }}</text>
        </view>
        <view class="card-footer">
          <view class="quantity-control">
            <view class="qty-btn" @click="decreaseQuantity(index)">
              <text>-</text>
            </view>
            <text class="qty-num">{{ item.quantity }}</text>
            <view class="qty-btn" @click="increaseQuantity(index)">
              <text>+</text>
            </view>
          </view>
          <view class="buy-btn" @click="buyMembership(item.name, index)">
            <text class="buy-btn-text">购买</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 代理商卡密区域（仅1级代理商可见） -->
    <template v-if="isFirstLevelAgent">
      <view class="section-title">代理商卡密</view>

      <view class="card-grid">
        <view class="card-item" v-for="(item, index) in agentPackageList" :key="index">
          <text class="card-name">{{ item.packageName }}</text>
          <view class="price-row">
            <text class="card-price">¥{{ getDisplayPrice(item.activityPrice) }}</text>
            <text class="card-original-price" v-if="hasDiscount">¥{{ formatPrice(item.activityPrice) }}</text>
          </view>
          <view class="card-desc" v-if="item.description">
            <text class="meta-label">{{ item.description }}</text>
          </view>
          <view class="card-footer">
            <view class="quantity-control">
              <view class="qty-btn" @click="decreaseAgentQuantity(index)">
                <text>-</text>
              </view>
              <text class="qty-num">{{ item.quantity }}</text>
              <view class="qty-btn" @click="increaseAgentQuantity(index)">
                <text>+</text>
              </view>
            </view>
            <view class="buy-btn" @click="buyAgentPackage(index)">
              <text class="buy-btn-text">购买</text>
            </view>
          </view>
        </view>
        <view v-if="agentPackageList.length === 0" class="empty-tip">
          <text>暂无代理商套餐</text>
        </view>
      </view>
    </template>
  </view>
</template>

<script>
import env from '@/config/env.js'
import { launchAppMiniProgramPage } from '@/utils/paymentBridge.js'

export default {
  data() {
    return {
      membershipList: [

      ],
      agentPackageListAll: [],
      agentPackageList: [],
      agentDis: null,
      discountRate: 1,
      miniProgramPayReturnHandler: null,
      lastHandledMiniProgramPaySignature: '',
    };
  },
  onLoad() {
    this.miniProgramPayReturnHandler = (payload = {}) => {
      this.handleMiniProgramPayReturn(payload)
    }
    uni.$on('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler)
  },
  onShow() {
    this.consumeMiniProgramPayReturn();
    this.getlist();
    this.getAgentPackageList();
    this.loadDiscountRate();
  },
  onUnload() {
    if (this.miniProgramPayReturnHandler) {
      uni.$off('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler)
      this.miniProgramPayReturnHandler = null
    }
  },
  computed: {
    hasDiscount() {
      const rate = Number(this.discountRate)
      return rate > 0 && rate < 1
    },
    isFirstLevelAgent() {
      const best = this.getCurrentAgentBest(this.agentPackageListAll)
      return best !== null && best.level === 1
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
      if (!payload || payload.payResult !== 'success' || !['virtual_membership_card_purchase', 'virtual_agent_card_purchase'].includes(payload.bizType)) {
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
          this.getlist(),
          this.getAgentPackageList(),
          this.loadDiscountRate()
        ])
      } catch (e) {}

      const content = payload.bizType === 'virtual_agent_card_purchase'
        ? '代理商卡密支付成功，点击确认前往卡密列表'
        : '会员卡密支付成功，点击确认前往卡密列表'

      setTimeout(() => {
        uni.showModal({
          title: '支付成功',
          content,
          showCancel: false,
          success: () => {
            uni.redirectTo({ url: '/subpages/kami/cardList' })
          }
        })
      }, 80)
      return true
    },
    async launchBridgePay({
      bizType,
      orderType,
      packageId,
      quantity,
      payAmount,
      productName
    }) {
      const launchQuery = [
        `bizType=${encodeURIComponent(String(bizType || ''))}`,
        `orderType=${encodeURIComponent(String(orderType || ''))}`,
        `packageId=${encodeURIComponent(String(packageId || ''))}`,
        `quantity=${encodeURIComponent(String(quantity || 1))}`,
        `payAmount=${encodeURIComponent(String(payAmount || ''))}`,
        `productName=${encodeURIComponent(String(productName || ''))}`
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
    },
    async loadDiscountRate() {
      try {
        const res = await this.$get('/membership/agent/dis')
        if (res.code === 200 && res.data) {
          this.agentDis = res.data
          this.discountRate = res.data.discountRate != null ? res.data.discountRate : 1
        }
      } catch (e) {
        this.discountRate = 1
      }
      this.refreshAgentPackageVisibleList()
    },
    getDisplayPrice(originalPrice) {
      const price = Number(originalPrice) || 0
      const rate = Number(this.discountRate)
      if (!rate || rate <= 0 || rate >= 1) return price.toFixed(2)
      return (Math.round(price * rate * 100) / 100).toFixed(2)
    },
    formatPrice(value) {
      const price = Number(value) || 0
      return price.toFixed(2)
    },
    getlist() {
      this.$get('/membership/agent/packagelist').then(res => {
        if (res.code === 200 && res.data) {
          if (res.data) {
            this.membershipList = [];
            res.data.forEach((apiItem, idx) => {
              this.membershipList.push({
                id: apiItem.id,
                name: apiItem.packageName,
                price: apiItem.price,
                description: apiItem.description,
                quantity: 1,
              })
            });
          }
        }
      })
    },
    // 返回上一页
    goBack() {
      uni.showToast({
        title: "点击了返回按钮",
        icon: "none",
      });
    },

    // 减少数量
    decreaseQuantity(index) {
      if (this.membershipList[index].quantity > 1) {
        this.membershipList[index].quantity--;
      }
      uni.showToast({
        title: `减少了${this.membershipList[index].name}数量`,
        icon: "none",
      });
    },

    // 增加数量
    increaseQuantity(index) {
      this.membershipList[index].quantity++;
    },

    // 购买单个会员卡
    async buyMembership(membershipName, index) {
      const item = this.membershipList[index];
      let packageId = item.id
      let quantity = item.quantity
      this._isPaying = true
      uni.showLoading({
        title: '创建订单中...'
      });
      try {
        // #ifdef APP-PLUS
        await this.launchBridgePay({
          bizType: 'virtual_membership_card_purchase',
          orderType: 4,
          packageId,
          quantity,
          payAmount: (Number(this.getDisplayPrice(item.price)) * Number(quantity || 1)).toFixed(2),
          productName: item.name || '会员卡密订单'
        })
        return
        // #endif

        // 先获取微信登录code，用于获取当前支付者的实时openid
        let wxCode = '';
        let res;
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
          console.log('[购买卡密] 获取wx.login code:', wxCode);
        } catch (e) {
          console.warn('[购买卡密] 获取wx.login code失败，继续使用账号openid:', e);
        }
        res = await this.$post(`/virtualPayment/purchase`, {
          "orderType": 4,
          wxCode,
          packageId: packageId,
          quantity: quantity
        });
        // #endif
        // #ifndef MP-WEIXIN
        const codeParam = wxCode ? `&code=${wxCode}` : '';
        res = await this.$post(`/membership/agent/alonewechat?packageId=${packageId}&quantity=${quantity}${codeParam}`, {});
        // #endif
        this.safeHideLoading();
        if (res && res.code === 200 && res.data) {
          const paymentData = res.data;
          await this.callWechatPay(paymentData);
          setTimeout(() => {
            uni.redirectTo({ url: '/subpages/kami/cardList' })
          }, 500)
        } else {
          this._isPaying = false
          uni.showToast({
            title: res.message || '创建订单失败，请重试',
            icon: 'none',
            duration: 3000
          });
        }
      } catch (error) {
        this.safeHideLoading()
        this._isPaying = false
        uni.showToast({
          title: '购买失败，请重试',
          icon: 'none',
          duration: 3000
        });
      }

    },

    // ==================== 代理商卡密相关 ====================

    // 获取代理商套餐列表
    getAgentPackageList() {
      this.$get('/membership/agent/agentpackagelist').then(res => {
        if (res.code === 200 && res.data) {
          this.agentPackageListAll = res.data.map(item => ({
            ...item,
            quantity: 1
          }));
          this.refreshAgentPackageVisibleList()
        }
      });
    },
    getCurrentAgentBest(list) {
      if (!this.agentDis || !this.agentDis.card_list || this.agentDis.card_list.length === 0) return null
      const ownedIds = new Set(this.agentDis.card_list.map(item => item.agentId))
      let bestLevel = null
      let bestPrice = 0
      let bestSortOrder = null
      list.forEach(pkg => {
        if (ownedIds.has(pkg.id)) {
          const level = pkg.agentLevel || 99
          const price = Number(pkg.activityPrice) || 0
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
    refreshAgentPackageVisibleList() {
      const list = this.agentPackageListAll || []
      if (list.length === 0) {
        this.agentPackageList = []
        return
      }
      const best = this.getCurrentAgentBest(list)
      if (!best) {
        this.agentPackageList = list
        return
      }
      const currentSort = best.sortOrder != null ? best.sortOrder : 0
      const filtered = list.filter(pkg => {
        const level = pkg.agentLevel || 99
        const sort = pkg.sortOrder != null ? pkg.sortOrder : 0

        // 保留 agentLevel 判断：agentLevel 比自己高的（数字更小）→ 不显示
        if (level < best.level) return false

        // agentLevel 比自己低的（数字更大）→ 直接显示
        if (level > best.level) return true

        // 同一 agentLevel 内：只显示 sortOrder 小于等于自己的
        return sort <= currentSort
      })
      this.agentPackageList = filtered
    },

    // 代理商套餐数量减少
    decreaseAgentQuantity(index) {
      if (this.agentPackageList[index].quantity > 1) {
        this.agentPackageList[index].quantity--;
      }
    },

    // 代理商套餐数量增加
    increaseAgentQuantity(index) {
      this.agentPackageList[index].quantity++;
    },

    // 购买代理商卡密
    async buyAgentPackage(index) {
      const item = this.agentPackageList[index];
      const agentPackageId = item.id;
      const quantity = item.quantity;
      const salePrice = Number(item.activityPrice) || 0;
      if (salePrice <= 0) {
        uni.showToast({
          title: '售价未配置，暂不可购买',
          icon: 'none',
          duration: 2000
        });
        return;
      }
      const totalPrice = salePrice * quantity;
      console.log('[购买代理商卡密] 总金额:', totalPrice, item);
      this._isPaying = true
      uni.showLoading({
        title: '创建订单中...'
      });

      try {
        // #ifdef APP-PLUS
        await this.launchBridgePay({
          bizType: 'virtual_agent_card_purchase',
          orderType: 5,
          packageId: agentPackageId,
          quantity,
          payAmount: (Number(this.getDisplayPrice(item.activityPrice)) * Number(quantity || 1)).toFixed(2),
          productName: item.packageName || '代理商卡密订单'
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
          console.log('[购买代理商卡密] 获取wx.login code:', wxCode);
        } catch (e) {
          console.warn('[购买代理商卡密] 获取wx.login code失败，继续使用账号openid:', e);
        }
        res = await this.$post(`/virtualPayment/purchase`, {
          "orderType": 5, // 代理商卡密购买
          wxCode,
          packageId: agentPackageId,
          quantity: quantity
        });
        // #endif
        // #ifndef MP-WEIXIN
        const codeParam = wxCode ? `&code=${wxCode}` : '';
        res = await this.$post(`/membership/agent/alonewechat/agentcard?agentPackageId=${agentPackageId}&quantity=${quantity}${codeParam}`, {});
        // #endif
        this.safeHideLoading();

        if (res && res.code === 200 && res.data) {
          const paymentData = res.data;
          await this.callWechatPay(paymentData);
          //跳转到卡密列表（用redirectTo避免页面栈溢出）
          setTimeout(() => {
            uni.redirectTo({ url: '/subpages/kami/cardList' });
          }, 500)
        } else {
          this._isPaying = false
          uni.showToast({
            title: res.message || '创建订单失败，请重试',
            icon: 'none',
            duration: 3000
          });
        }
      } catch (e) {
        this.safeHideLoading();
        this._isPaying = false
        uni.showToast({
          title: '购买失败，请重试',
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

      } catch (error) {

        // 用户取消支付
        if (error.errMsg && error.errMsg.includes('cancel')) {
          uni.showToast({
            title: '已取消支付',
            icon: 'none',
            duration: 2000
          });
        } else {
          uni.showToast({
            title: '支付失败: ' + (error.errMsg || '未知错误'),
            icon: 'none',
            duration: 3000
          });
        }
      }


      // #ifndef MP-WEIXIN
      // 非微信小程序环境，提示用户
      uni.showModal({
        title: '提示',
        content: '请在微信小程序中完成支付',
        showCancel: false
      });
      // #endif
    },


    // 底部购买按钮
    buyAll() {
      let message = "点击了底部购买按钮\n";
      let totalPrice = 0;

      this.membershipList.forEach((item) => {
        if (item.quantity > 0) {
          const itemTotal = parseFloat(item.price) * item.quantity;
          totalPrice += itemTotal;
          message += `${item.name}：${item.quantity}个 ¥${itemTotal.toFixed(
            2
          )}\n`;
        }
      });

      message += `总计：¥${totalPrice.toFixed(2)}`;

      uni.showToast({
        title: message,
        icon: "none",
        duration: 3000,
      });
    },
  },
};
</script>

<style scoped>
.container {
  background-color: #f5f6f8;
  min-height: 100vh;
  padding-bottom: 40rpx;
}

/* 区域标题 */
.section-title {
  font-size: 30rpx;
  font-weight: bold;
  color: #333;
  padding: 30rpx 30rpx 0;
}

/* 卡片网格布局 */
.card-grid {
  display: flex;
  flex-wrap: wrap;
  padding: 20rpx 20rpx 0;
}

.card-item {
  width: calc(50% - 16rpx);
  margin: 8rpx;
  background-color: #fff;
  border-radius: 12rpx;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.06);
  padding: 20rpx;
  display: flex;
  flex-direction: column;
}

.card-name {
  font-size: 28rpx;
  font-weight: bold;
  color: #333;
  margin-bottom: 8rpx;
}

.card-price {
  font-size: 32rpx;
  font-weight: bold;
  color: #ff4444;
  margin-bottom: 16rpx;
}

.price-row {
  display: flex;
  align-items: baseline;
  margin-bottom: 16rpx;
}

.price-row .card-price {
  margin-bottom: 0;
}

.card-original-price {
  font-size: 22rpx;
  color: #999;
  text-decoration: line-through;
  margin-left: 8rpx;
}

.card-desc {
  margin-bottom: 12rpx;
}

.meta-label {
  font-size: 24rpx;
  color: #999;
}

/* 卡片底部：数量 + 购买 */
.card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: auto;
}

.quantity-control {
  display: flex;
  align-items: center;
  background-color: #f5f6f8;
  border-radius: 24rpx;
  padding: 2rpx;
}

.qty-btn {
  width: 44rpx;
  height: 44rpx;
  border-radius: 50%;
  background-color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26rpx;
  color: #666;
  font-weight: bold;
}

.qty-num {
  min-width: 44rpx;
  text-align: center;
  font-size: 26rpx;
  color: #333;
  font-weight: 600;
}

.buy-btn {
  height: 52rpx;
  padding: 0 24rpx;
  background: linear-gradient(135deg, #4285f4, #5b9bf4);
  border-radius: 26rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}

.buy-btn-text {
  font-size: 24rpx;
  color: #fff;
  font-weight: 600;
}

/* 空提示 */
.empty-tip {
  width: 100%;
  text-align: center;
  padding: 60rpx 0;
  color: #bbb;
  font-size: 28rpx;
}
</style>
