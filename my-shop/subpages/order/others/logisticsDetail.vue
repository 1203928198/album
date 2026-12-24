<template>
  <view class="logistics-container">
    <!-- 加载中 -->
    <view v-if="loading" class="loading-wrap">
      <u-loading mode="circle"></u-loading>
      <text class="loading-text">加载中...</text>
    </view>

    <view v-else>
      <!-- 快递信息卡片 -->
      <view class="express-card">
        <view class="express-header">
          <image :src="order.logistics.companyIcon" class="express-logo" mode="aspectFit" />
          <text class="express-name">{{ order.logistics.company || '快递公司' }}</text>
        </view>
        <view class="express-tracking">
          <text class="tracking-label">运单号</text>
          <text class="tracking-number">{{ order.logistics.number || '暂无' }}</text>
          <view class="address-copy" @click="copyLogisticsNo" style="border-color: #ff6700;">
            <text class="address-copy-text" style="color: #ff6700;">复制</text>
          </view>
        </view>
      </view>

      <!-- 收件地址卡片 -->
      <view class="address-card" v-if="order.consignee">
        <view class="address-left">
          <u-icon name="map-fill" size="36" color="#ff6700"></u-icon>
        </view>
        <view class="address-content">
          <view class="address-name-row">
            <text class="address-name">{{ order.consignee }}</text>
            <text class="address-phone">{{ order.phone }}</text>
            <view class="address-call-inline" v-if="order.phone" @click.stop="callReceiver">
              <u-icon name="phone-fill" size="32" color="#ff6700"></u-icon>
            </view>
          </view>
          <text class="address-full">{{ order.address }}</text>
        </view>
        <view class="address-copy" @click="copyReceiverInfo" style="border-color: #ff6700;">
          <text class="address-copy-text" style="color: #ff6700;">复制</text>
        </view>
      </view>

      <!-- 发货地址卡片 -->
      <view class="address-card" v-if="order.senderInfo">
        <view class="address-left">
          <u-icon name="home-fill" size="36" color="#3396F7"></u-icon>
        </view>
        <view class="address-content">
          <view class="address-name-row">
            <text class="address-label-tag">发货</text>
            <text class="address-name">{{ order.senderInfo.name }}</text>
            <text class="address-phone">{{ order.senderInfo.phone }}</text>
          </view>
          <text class="address-full">{{ order.senderInfo.address }}</text>
        </view>
        <view class="address-copy" @click="copySenderInfo">
          <text class="address-copy-text">复制</text>
        </view>
      </view>

      <!-- 物流状态卡片 -->
      <view class="status-card">
        <!-- 当前状态 -->
        <view class="status-header">
          <text class="status-current-text" :class="{ abnormal: logisticsStatus === 5 }">
            {{ getStatusText(logisticsStatus) || '暂无物流信息' }}
          </text>
        </view>

        <!-- 异常提示 -->
        <view v-if="logisticsStatus === 5" class="abnormal-tip">
          <u-icon name="error-circle" size="28" color="#ee0a24"></u-icon>
          <text class="abnormal-tip-text">物流异常，请联系快递公司或卖家处理</text>
        </view>

        <!-- 步骤条 -->
        <view class="steps-timeline" v-if="logisticsStatus >= 0">
          <view v-for="(step, idx) in statusSteps" :key="idx" class="step-item">
            <view class="step-indicator">
              <view class="step-dot" :class="{ reached: step.reached, current: step.current }">
                <u-icon v-if="step.reached" name="checkmark" size="20" color="#fff"></u-icon>
              </view>
              <view v-if="idx < statusSteps.length - 1" class="step-line" :class="{ reached: statusSteps[idx + 1].reached }"></view>
            </view>
            <text class="step-name" :class="{ current: step.current, reached: step.reached }">{{ step.name }}</text>
          </view>
        </view>
      </view>
    </view>
    <!-- 联系方式弹窗 -->
    <u-action-sheet @click="clickContactActionSheet" safe-area-inset-bottom :list="contactActionOptions" v-model="showContactAction"></u-action-sheet>
    <u-popup v-model="showContactInfo" mode="bottom" border-radius="32">
      <view class="contact-sheet">
        <view class="contact-qrcode" v-if="contactQrCodeUrl">
          <image class="contact-qrcode-img" :src="contactQrCodeUrl" mode="aspectFit" show-menu-by-longpress></image>
          <view class="contact-qrcode-tip">长按识别二维码</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.wxNumber">
          <view class="contact-label">微信号</view>
          <view class="contact-value">{{ contactProfile.wxNumber }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.wxNumber)">复制</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.qqNumber">
          <view class="contact-label">QQ号</view>
          <view class="contact-value">{{ contactProfile.qqNumber }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.qqNumber)">复制</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.phone">
          <view class="contact-label">手机号</view>
          <view class="contact-value">{{ contactProfile.phone }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.phone)">复制</view>
          <view class="contact-action primary" @tap="contactCallPhone(contactProfile.phone)">打电话</view>
        </view>
        <view class="contact-row" v-if="contactProfileLoading">
          <view class="contact-loading">加载中...</view>
        </view>
        <view class="contact-row" v-if="!contactProfileLoading && !contactQrCodeUrl && !(contactProfile && (contactProfile.wxNumber || contactProfile.phone || contactProfile.qqNumber))">
          <view class="contact-loading">暂无可展示的联系信息</view>
        </view>
        <view class="contact-cancel" @tap="showContactInfo=false">取消</view>
        <view class="safe-area-inset-bottom"></view>
      </view>
    </u-popup>
  </view>
</template>

<script>
import { queryLogistics, queryLogisticsByNo, getWaybillToken } from '@/api/logistics.js'
import { imageUtil } from '@/utils/imageUtil.js'

// #ifdef MP-WEIXIN
// 引入微信物流插件（如果未授权会失败，使用降级方案）
let logisticsPlugin = null
try {
  logisticsPlugin = requirePlugin("logisticsPlugin")
} catch (e) {
  console.warn('微信物流插件加载失败，将使用降级方案', e)
}
// #endif

import contactMixin from '@/mixins/contactMixin.js';

export default {
  mixins: [contactMixin],
  data() {
    return {
      orderNo: '', // 从页面参数获取
      loading: false,
      waybillToken: '', // 微信物流查询token
      order: {
        orderNo: '',
        totalPrice: '0.00',
        consignee: '',
        phone: '',
        address: '',
        productImage: '',
        productName: '',
        spec: '',
        price: '0.00',
        count: '1',
        subtotal: '0.00',
        shippingFee: '0.00',
        transactionId: '',
        sellerName: '',
        senderInfo: null, // 发货人信息 {name, phone, address}
        createTime: '',
        payTime: '',
        shipTime: '',
        logistics: {
          company: '',
          companyIcon: '/static/kuaidi.png',
          number: '',
          timeline: []
        }
      },
      selectedMethod: 'wechat',
      paymentMethods: [
        {
          id: 'wechat',
          name: '微信支付',
          icon: 'https://qaw.wwyxc.xyz/api/files/images/public/wechat.png'
        },
        {
          id: 'alipay',
          name: '支付宝',
          icon: 'https://qaw.wwyxc.xyz/api/files/images/public/alipay.png'
        }
      ],
      showCancelModal: false,
      selectedReason: '1',
      showCustomModal: false,
      showPriceDetail: true,
      showOrderDetail: true,
      logisticsStatus: -1, // 物流状态：0待揽收 1已揽件 2运输中 3派件中 4已签收 5异常 6代签收
      showLogisticsTimeline: true,
      showSellerMore: false,
      sellerMorePopoverStyle: {},
    }
  },
  computed: {
    isSeller() {
      return this.$store && this.$store.state && this.$store.state.isSeller;
    },
    cancelReasons() {
      if (this.isSeller) {
        return [
          { id: '1', text: '3天' },
          { id: '2', text: '5天' },
          { id: '3', text: '7天' },
          { id: '4', text: '10天' },
        ];
      } else {
        return [
          { id: '1', text: '我不想买了' },
          { id: '2', text: '信息填写错误, 重新拍' },
          { id: '3', text: '卖家缺货' },
          { id: '4', text: '同城见面交易' },
          { id: '5', text: '其他原因' }
        ];
      }
    },
    // 判断是否有物流信息
    hasLogistics() {
      return this.order.logistics && this.order.logistics.timeline && this.order.logistics.timeline.length > 0
    },
    // 物流步骤条数据
    statusSteps() {
      const s = this.logisticsStatus;
      // 代签收：等同已签收流程，最后一步改名
      if (s === 6) {
        return [
          { name: '已揽件', reached: true, current: false },
          { name: '运输中', reached: true, current: false },
          { name: '派件中', reached: true, current: false },
          { name: '代签收', reached: true, current: true },
        ];
      }
      return [
        { name: '已揽件', reached: s >= 1, current: s === 1 },
        { name: '运输中', reached: s >= 2, current: s === 2 },
        { name: '派件中', reached: s >= 3, current: s === 3 },
        { name: '已签收', reached: s >= 4, current: s === 4 },
      ];
    }
  },
  onLoad(options) {
    uni.setNavigationBarTitle({ title: '物流详情' });
    if (options.orderNo) {
      this.orderNo = options.orderNo
      this.order.orderNo = options.orderNo
      this.fetchOrderDetail()
      this.fetchLogisticsData()
    }
    // 买家查看物流时请求订阅消息授权（积累发货通知额度）
    this.$nextTick(() => {
      if (!this.isSeller) {
        this.requestSubscribeMessage()
      }
    })
  },
  methods: {
    // 解析商品图片URL（处理JSON数组格式）
    parseProductImage(imageStr) {
      if (!imageStr || imageStr === '[]' || imageStr === 'null') {
        return '/static/logo.jpg';
      }
      try {
        if (imageStr.startsWith('[')) {
          const images = JSON.parse(imageStr);
          if (Array.isArray(images) && images.length > 0) {
            return imageUtil.getImageUrl(images[0]) || '/static/logo.jpg';
          }
          return '/static/logo.jpg';
        }
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      } catch (e) {
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      }
    },

    // 获取订单详情
    async fetchOrderDetail() {
      try {
        const res = await this.$get('/order/detail', { orderNo: this.orderNo })
        if (res.code === 200 && res.data) {
          const data = res.data
          this.order.orderNo = data.orderNo || ''
          this.order.totalPrice = data.actualAmount || data.totalAmount || '0.00'
          this.order.subtotal = data.totalAmount || '0.00'
          this.order.shippingFee = data.shippingFee || '0.00'
          this.order.transactionId = data.payOrderNo || data.transactionId || ''
          this.order.sellerName = data.sellerNickname || data.sellerName || ''
          this.order.createTime = data.createTime || ''
          this.order.payTime = data.payTime || ''
          this.order.shipTime = data.shipTime || ''
          this.order.receiveTime = data.receiveTime || ''

          // 收货地址（兼容 receiverInfo JSON 和独立字段两种格式）
          if (data.receiverInfo) {
            try {
              const receiver = typeof data.receiverInfo === 'string'
                ? JSON.parse(data.receiverInfo)
                : data.receiverInfo;
              this.order.consignee = receiver.name || receiver.consignee || ''
              this.order.phone = receiver.phone || receiver.tel || ''
              this.order.address = (receiver.province || '') + (receiver.city || '') +
                (receiver.district || '') + (receiver.detail || receiver.address || '')
            } catch (e) {
              this.order.consignee = ''
              this.order.phone = ''
              this.order.address = data.receiverInfo || ''
            }
          } else {
            this.order.consignee = data.receiverName || ''
            this.order.phone = data.receiverPhone || ''
            this.order.address = (data.receiverProvince || '') + (data.receiverCity || '') + (data.receiverDistrict || '') + (data.receiverAddress || '')
          }

          // 商品信息（取第一个商品）
          if (data.items && data.items.length > 0) {
            const item = data.items[0]
            this.order.productImage = this.parseProductImage(item.productImage)
            this.order.productName = item.productName || ''
            this.order.spec = item.skuName || ''
            this.order.price = item.price || '0.00'
            this.order.count = item.quantity || 1
          }

          // 物流信息
          if (data.logisticsCompany) {
            this.order.logistics.company = data.logisticsCompany
          }
          if (data.trackingNo) {
            this.order.logistics.number = data.trackingNo
          }

          // 发货人信息（存储在remark字段中的JSON）
          if (data.remark) {
            try {
              const sender = typeof data.remark === 'string' ? JSON.parse(data.remark) : data.remark
              if (sender && sender.name) {
                this.order.senderInfo = sender
              }
            } catch (e) {
              // remark不是发货人JSON，忽略
            }
          }
        }
      } catch (err) {
        console.error('获取订单详情失败:', err)
      }
    },

    // 获取物流数据
    async fetchLogisticsData() {
      if (!this.orderNo) {
        uni.showToast({ title: '订单号不存在', icon: 'none' })
        return
      }

      this.loading = true
      uni.showLoading({ title: '加载中...' })

      try {
        // 优先在本页展示快递100轨迹，不再自动跳转微信物流助手
        await this.fetchLegacyLogistics()
        // 若本页无轨迹，再静默取 waybillToken 供手动「打开物流助手」
        try {
          const tokenRes = await getWaybillToken(this.orderNo)
          if (tokenRes && tokenRes.code === 200 && tokenRes.data) {
            this.waybillToken = tokenRes.data
          }
        } catch (e) { /* ignore */ }
      } catch (err) {
        console.error('获取物流信息失败:', err)
        await this.fetchLegacyLogistics()
      } finally {
        this.loading = false
        uni.hideLoading()
      }
    },

    // 调用微信物流插件
    openWxLogisticsPlugin() {
      // #ifdef MP-WEIXIN
      if (!this.waybillToken) {
        uni.showToast({ title: '物流信息未上报微信', icon: 'none' })
        return false
      }

      // 插件不可用时返回false，使用降级方案
      if (!logisticsPlugin) {
        console.warn('微信物流插件不可用，使用降级方案')
        return false
      }

      try {
        logisticsPlugin.openWaybillTracking({
          waybillToken: this.waybillToken
        })
        return true
      } catch (err) {
        console.error('调用微信物流插件失败:', err)
        return false
      }
      // #endif
      // #ifndef MP-WEIXIN
      return false
      // #endif
    },

    // 降级：使用原有方式获取物流信息
    async fetchLegacyLogistics() {
      uni.showLoading({ title: '加载中...' })

      try {
        let res = await queryLogistics(this.orderNo)
        const tracks = res && res.data && (
          (Array.isArray(res.data.data) && res.data.data.length > 0)
          || (Array.isArray(res.data.traces) && res.data.traces.length > 0)
        )
        if ((!res || res.code !== 200 || !tracks)
            && this.order.logistics.company && this.order.logistics.number) {
          const byNo = await queryLogisticsByNo(this.order.logistics.company, this.order.logistics.number)
          if (byNo && byNo.code === 200 && byNo.data) {
            res = byNo
          }
        }
        uni.hideLoading()

        if (res && res.code === 200 && res.data) {
          this.parseLogisticsData(res.data)
        } else {
          uni.showToast({ title: (res && res.message) || '暂无物流信息', icon: 'none' })
        }
      } catch (err) {
        uni.hideLoading()
        console.error('获取物流信息失败:', err)
        uni.showToast({ title: '获取物流信息失败', icon: 'none' })
      }
    },

    // 解析物流数据：优先快递100轨迹，其次微信 WaybillInfoDTO
    parseLogisticsData(data) {
      if (!data) {
        this.order.logistics.timeline = []
        return
      }
      // 快递100：{ com, nu, state, data:[{time,ftime,context}] }
      const tracks = Array.isArray(data.data) ? data.data : (Array.isArray(data.traces) ? data.traces : null)
      if (tracks) {
        this.order.logistics.company = this.getCompanyName(data.com) || data.deliveryName || this.order.logistics.company || '快递'
        this.order.logistics.number = data.nu || data.waybillId || this.order.logistics.number || ''
        this.order.logistics.companyIcon = this.getCompanyIcon(data.com || data.deliveryId)
        const stateNum = data.state !== undefined && data.state !== null ? Number(data.state) : -1
        // 快递100 state: 0在途 1揽收 2疑难 3签收 5派件 —— 映射到页面步骤
        const map = { 1: 1, 0: 2, 5: 3, 3: 4, 2: 5 }
        this.logisticsStatus = map[stateNum] !== undefined ? map[stateNum] : (data.status !== undefined ? Number(data.status) : 2)
        this.order.logistics.timeline = tracks.map((t) => ({
          time: t.ftime || t.time || '',
          status: t.context || t.status || '',
          remark: t.location || ''
        }))
        return
      }
      // 微信 WaybillInfoDTO
      this.order.logistics.company = data.deliveryName || '未知快递'
      this.order.logistics.number = data.waybillId || ''
      this.order.logistics.companyIcon = this.getCompanyIcon(data.deliveryId)
      this.logisticsStatus = data.status !== undefined ? data.status : -1
      const statusText = this.getStatusText(data.status)
      this.order.logistics.timeline = statusText ? [{ time: '', status: statusText, remark: '' }] : []
    },

    // 获取物流状态文字
    getStatusText(status) {
      // 微信物流API运单状态
      const statusMap = {
        0: '待揽收',
        1: '已揽件',
        2: '运输中',
        3: '派件中',
        4: '已签收',
        5: '异常',
        6: '代签收'
      }
      return statusMap[status] || ''
    },

    // 获取快递公司名称
    getCompanyName(code) {
      const companyMap = {
        'shunfeng': '顺丰速运',
        'zhongtong': '中通快递',
        'yuantong': '圆通速递',
        'shentong': '申通快递',
        'yunda': '韵达快递',
        'jitu': '极兔速递',
        'baishi': '百世快递',
        'ems': '邮政EMS',
        'jd': '京东物流'
      }
      return companyMap[code] || code
    },

    // 获取快递公司图标
    getCompanyIcon(code) {
      const iconMap = {
        'shunfeng': '/static/sf.png',
        'zhongtong': '/static/zto.png',
        'yuantong': '/static/yto.png',
        'shentong': '/static/sto.png',
        'yunda': '/static/yunda.png',
        'jitu': '/static/jitu.png',
        'ems': '/static/ems.png',
        'jd': '/static/jd.png'
      }
      return iconMap[code] || '/static/kuaidi.png'
    },

    selectMethod(id) {
      this.selectedMethod = id;
    },
    handlePay() {
      if (this.isSeller) {
        uni.showToast({
          title: '已提醒买家收货',
          icon: 'success'
        })
        return
      }
      uni.showLoading({
        title: '支付中...'
      })
      // 模拟支付过程
      setTimeout(() => {
        uni.hideLoading()
        uni.showToast({
          title: '支付成功',
          icon: 'success'
        })
        // 支付成功后跳转
        setTimeout(() => {
          uni.redirectTo({
            url: '/subpages/order/others/paySuccess?orderNo=' + this.order.orderNo
          })
        }, 1500)
      }, 2000)
    },
    showCancelReason() {
      this.showCancelModal = true;
    },
    hideCancelModal() {
      this.showCancelModal = false;
    },
    selectReason(id) {
      this.selectedReason = id;
    },
    confirmCancel() {
      uni.showLoading({
        title: '处理中...'
      })

      // 模拟取消订单过程
      setTimeout(() => {
        uni.hideLoading()
        this.hideCancelModal()
        uni.showToast({
          title: '订单已取消',
          icon: 'success'
        })

        // 取消成功后跳转
        setTimeout(() => {
          uni.navigateBack()
        }, 1500)
      }, 1500)
    },
    copyOrderNo() {
      uni.setClipboardData({
        data: this.order.orderNo,
        success: () => {
          uni.showToast({
            title: '复制成功',
            icon: 'success'
          })
        }
      })
    },
    copyTransactionId() {
      uni.setClipboardData({
        data: this.order.transactionId,
        success: () => {
          uni.showToast({
            title: '复制成功',
            icon: 'success'
          })
        }
      })
    },
viewSnapshot() {
      uni.navigateTo({
        url: '/subpages/order/others/transactionSnapshot?orderNo=' + this.orderNo
      })
    },
    contactSeller() {
      const targetUserId = this.order.sellerId;
      this.openContactOptions(targetUserId);
    },
    copyLogisticsNo() {
      uni.setClipboardData({
        data: this.order.logistics.number,
        success: () => {
          uni.showToast({ title: '复制成功', icon: 'success' });
        }
      });
    },
    copyReceiverInfo() {
      const name = this.order.consignee || ''
      const phone = this.order.phone || ''
      const address = this.order.address || ''
      const text = `${name} ${phone}\n${address}`
      uni.setClipboardData({
        data: text,
        success: () => {
          uni.showToast({ title: '复制成功', icon: 'success' })
        }
      })
    },
    copySenderInfo() {
      const s = this.order.senderInfo
      if (!s) return
      const text = `${s.name} ${s.phone}\n${s.address}`
      uni.setClipboardData({
        data: text,
        success: () => {
          uni.showToast({ title: '复制成功', icon: 'success' })
        }
      })
    },
    // 拨打收件人电话
    callReceiver() {
      if (this.order.phone) {
        uni.makePhoneCall({
          phoneNumber: this.order.phone
        });
      }
    },
    goToLogisticsMap() {
      if (!this.isSeller) {
        // 买家点击"物流记录"
        // #ifdef MP-WEIXIN
        // 如果有 waybill_token，尝试使用微信物流插件
        if (this.waybillToken) {
          const success = this.openWxLogisticsPlugin();
          if (success) {
            return;
          }
        }
        // #endif
        // 降级跳转原页面
        uni.navigateTo({ url: '/subpages/order/others/logisticsMapDetail?orderNo=' + this.orderNo });
      } else {
        // 定位"更多"按钮，弹出上拉菜单
        this.$nextTick(() => {
          uni.createSelectorQuery()
              .in(this)
              .select('.footer-btn.cancel')
              .boundingClientRect(rect => {
                if (rect) {
                  this.sellerMorePopoverStyle = {
                    position: 'fixed',
                    left: rect.left + 'px',
                    top: (rect.top - 54) + 'px',
                    width: rect.width + 'px',
                    zIndex: 10001
                  };
                }
              })
              .exec();
        });
        this.showSellerMore = true;
      }
    },
    goToLogisticsMapDirect() {
      // #ifdef MP-WEIXIN
      // 如果有 waybill_token，尝试使用微信物流插件
      if (this.waybillToken) {
        const success = this.openWxLogisticsPlugin();
        if (success) {
          this.showSellerMore = false;
          return;
        }
      }
      // #endif
      uni.navigateTo({ url: '/subpages/order/others/logisticsMapDetail' });
      this.showSellerMore = false;
    },
    applyRefund(order) {
      uni.navigateTo({
        url: `/subpages/order/refundApply/refundApply?orderNo=${this.orderNo}`,
      });
    },

    // 请求订阅消息授权（发货通知）
    requestSubscribeMessage() {
      // #ifdef MP-WEIXIN
      const templates = (getApp().globalData || {}).subscribeTemplates || {};
      const tmplIds = [];
      // 查看快递轨迹：优先 logistics 模板
      if (templates.logistics) tmplIds.push(templates.logistics);
      if (templates.shipping && tmplIds.indexOf(templates.shipping) < 0) tmplIds.push(templates.shipping);
      if (tmplIds.length > 0) {
        wx.requestSubscribeMessage({
          tmplIds: tmplIds,
          success(res) {
            console.log('[订阅消息] 授权结果:', res)
          },
          fail(err) {
            console.warn('[订阅消息] 授权失败或用户拒绝:', err)
          }
        })
      }
      // #endif
    }
  }
}
</script>

<style lang="scss" scoped>
.logistics-container {
  min-height: 100vh;
  background: #f5f5f5;
  padding: 24rpx;
}
.loading-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding-top: 200rpx;
}
.loading-text {
  font-size: 28rpx;
  color: #999;
  margin-top: 16rpx;
}

/* 收件地址卡片 */
.address-card {
  background: #fff;
  border-radius: 16rpx;
  padding: 28rpx 32rpx;
  margin-bottom: 24rpx;
  display: flex;
  align-items: center;
}
.address-left {
  margin-right: 20rpx;
  flex-shrink: 0;
}
.address-content {
  flex: 1;
  min-width: 0;
}
.address-name-row {
  display: flex;
  align-items: center;
  margin-bottom: 8rpx;
}
.address-name {
  font-size: 30rpx;
  font-weight: bold;
  color: #333;
  margin-right: 20rpx;
}
.address-phone {
  font-size: 26rpx;
  color: #999;
}
.address-full {
  font-size: 24rpx;
  color: #999;
  line-height: 1.4;
  word-break: break-all;
}
.address-call {
  flex-shrink: 0;
  margin-left: 12rpx;
  width: 72rpx;
  height: 72rpx;
  border-radius: 50%;
  background: #fff5ec;
  display: flex;
  align-items: center;
  justify-content: center;
}
.address-call-inline {
  margin-left: 12rpx;
  padding: 4rpx;
  flex-shrink: 0;
}
.address-copy {
  flex-shrink: 0;
  margin-left: 20rpx;
  padding: 8rpx 20rpx;
  border: 1rpx solid #3396F7;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
}
.address-copy-text {
  font-size: 24rpx;
  color: #3396F7;
}
.address-label-tag {
  font-size: 22rpx;
  color: #fff;
  background: #3396F7;
  padding: 2rpx 12rpx;
  border-radius: 8rpx;
  margin-right: 12rpx;
}

/* 快递信息卡片 */
.express-card {
  background: #fff;
  border-radius: 16rpx;
  padding: 32rpx;
  margin-bottom: 24rpx;
}
.express-header {
  display: flex;
  align-items: center;
  margin-bottom: 24rpx;
}
.express-logo {
  width: 48rpx;
  height: 48rpx;
  border-radius: 8rpx;
  margin-right: 16rpx;
  background: #f5f5f5;
}
.express-name {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
}
.express-tracking {
  display: flex;
  align-items: center;
}
.tracking-label {
  font-size: 26rpx;
  color: #999;
  margin-right: 16rpx;
}
.tracking-number {
  font-size: 26rpx;
  color: #333;
  flex: 1;
}
.tracking-copy {
  font-size: 26rpx;
  color: #2979ff;
  padding: 4rpx 16rpx;
}

/* 物流状态卡片 */
.status-card {
  background: #fff;
  border-radius: 16rpx;
  padding: 32rpx;
}
.status-header {
  margin-bottom: 40rpx;
}
.status-current-text {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
}
.status-current-text.abnormal {
  color: #ee0a24;
}

/* 异常提示 */
.abnormal-tip {
  display: flex;
  align-items: center;
  background: #fff1f0;
  border-radius: 12rpx;
  padding: 20rpx 24rpx;
  margin-bottom: 32rpx;
}
.abnormal-tip-text {
  font-size: 26rpx;
  color: #ee0a24;
  margin-left: 12rpx;
}

/* 步骤条 */
.steps-timeline {
  padding-left: 8rpx;
}
.step-item {
  display: flex;
  align-items: flex-start;
}
.step-indicator {
  display: flex;
  flex-direction: column;
  align-items: center;
  margin-right: 24rpx;
}
.step-dot {
  width: 36rpx;
  height: 36rpx;
  border-radius: 50%;
  background: #ddd;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.step-dot.reached {
  background: #ff6700;
}
.step-dot.current {
  background: #ff6700;
  box-shadow: 0 0 0 8rpx rgba(255, 103, 0, 0.15);
}
.step-line {
  width: 4rpx;
  height: 72rpx;
  background: #eee;
  flex-shrink: 0;
}
.step-line.reached {
  background: #ff6700;
}
.step-name {
  font-size: 28rpx;
  color: #bbb;
  line-height: 36rpx;
  padding-bottom: 72rpx;
}
.step-item:last-child .step-name {
  padding-bottom: 0;
}
.step-name.reached {
  color: #666;
}
.step-name.current {
  color: #ff6700;
  font-weight: bold;
}
.contact-sheet { background: #fff; padding: 20rpx 0 0 0; }
.contact-qrcode { padding: 20rpx 30rpx; display: flex; flex-direction: column; align-items: center; }
.contact-qrcode-img { width: 420rpx; height: 420rpx; background: #f6f6f6; border-radius: 20rpx; }
.contact-qrcode-tip { margin-top: 16rpx; color: #888; font-size: 24rpx; }
.contact-row { display: flex; align-items: center; padding: 24rpx 30rpx; border-top: 1rpx solid #f0f0f0; gap: 18rpx; }
.contact-label { width: 110rpx; color: #666; font-size: 26rpx; }
.contact-value { flex: 1; min-width: 0; color: #333; font-size: 28rpx; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.contact-action { color: #2d8cf0; font-size: 26rpx; padding: 10rpx 14rpx; border-radius: 12rpx; border: 1rpx solid #2d8cf0; }
.contact-action.primary { background: #2d8cf0; color: #fff; border-color: #2d8cf0; }
.contact-loading { width: 100%; text-align: center; color: #999; font-size: 26rpx; }
.contact-cancel { margin-top: 16rpx; background: #fff; padding: 26rpx 30rpx; text-align: center; color: #333; font-size: 30rpx; border-top: 12rpx solid #f5f5f5; }
</style>
