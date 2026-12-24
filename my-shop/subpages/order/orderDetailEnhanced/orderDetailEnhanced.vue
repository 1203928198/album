<template>
  <view class="order-detail-enhanced">
    <!-- 自定义导航栏 -->
    <view class="custom-navbar">
      <view class="navbar-back" @click="goBack">
        <u-icon name="arrow-left" size="20" color="#333"></u-icon>
      </view>
      <view class="navbar-title">订单详情</view>
      <view class="navbar-placeholder"></view>
    </view>

    <view class="page-content">
      <!-- 订单状态卡片 -->
      <view class="status-card" :class="'status-' + orderInfo.orderStatus">
        <view class="status-header">
          <u-icon :name="statusIcon" size="40" :color="statusColor"></u-icon>
          <text class="status-text">{{statusText}}</text>
        </view>
        <view class="status-desc" v-if="statusDesc">
          <text>{{statusDesc}}</text>
        </view>
        <!-- 倒计时 -->
        <view class="status-countdown" v-if="showCountdown">
          <u-icon name="clock" size="16" color="#ff9900"></u-icon>
          <text>{{countdownText}}</text>
        </view>
      </view>

      <!-- 状态流转时间轴 -->
      <view class="timeline-section">
        <view class="section-title">
          <text>订单状态</text>
          <text class="expand-btn" @click="toggleTimeline">
            {{showFullTimeline ? '收起' : '展开'}}
            <u-icon :name="showFullTimeline ? 'arrow-up' : 'arrow-down'" size="14"></u-icon>
          </text>
        </view>
        <view class="timeline-list" :class="{collapsed: !showFullTimeline}">
          <view
            class="timeline-item"
            v-for="(log, index) in displayLogs"
            :key="index"
            :class="{latest: index === 0}"
          >
            <view class="timeline-dot"></view>
            <view class="timeline-content">
              <text class="timeline-text">{{getStatusLogText(log)}}</text>
              <text class="timeline-time">{{log.createTime}}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 物流信息 (待收货、已完成状态显示) -->
      <!-- ✅ P2-ORDER-5修复: 添加详细的空值判断,优雅降级处理 -->
      <view class="logistics-section" v-if="showLogistics">
        <view class="section-title">物流信息</view>
        <view class="logistics-card" v-if="orderInfo.logisticsCompany || orderInfo.logisticsNo">
          <view class="logistics-header">
            <text class="logistics-company">{{orderInfo.logisticsCompany || '物流公司待确认'}}</text>
            <text class="logistics-no">{{orderInfo.logisticsNo || '暂无物流单号'}}</text>
          </view>
          <view class="logistics-status" v-if="orderInfo.logisticsStatus">
            <u-icon name="map" size="16" color="#1989fa"></u-icon>
            <text>{{orderInfo.logisticsStatus}}</text>
          </view>
        </view>
        <!-- 物流信息不存在时的提示 -->
        <view class="logistics-card placeholder" v-else>
          <text class="logistics-placeholder">物流信息待更新，请联系卖家</text>
        </view>
      </view>

      <!-- 收货地址（非实物订单隐藏） -->
      <view class="address-section" v-if="!orderInfo.orderType || orderInfo.orderType == 1">
        <view class="section-title">收货信息</view>
        <view class="address-card">
          <view class="address-row">
            <text class="address-name">{{orderInfo.receiverName}}</text>

          </view>
          <text class="address-detail">{{orderInfo.receiverAddress}}</text>
        </view>
      </view>

      <!-- 商品信息 -->
      <view class="product-section">
        <view class="section-title">商品信息</view>
        <view class="product-card">
          <image
            class="product-image"
            :src="parseProductImage(orderInfo.productImage)"
            mode="aspectFill"
          ></image>
          <view class="product-info">
            <text class="product-name">{{orderInfo.productName || '未命名商品'}}</text>
            <text class="product-spec">{{orderInfo.spec || '默认规格'}}</text>
            <view class="product-price-row">
              <!-- ✅ P2-ORDER-1修复: 使用$formatPrice统一价格格式 -->
              <text class="product-price">{{$formatPrice(orderInfo.productPrice)}}</text>
              <text class="product-count">x{{orderInfo.productCount}}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 订单信息 -->
      <view class="order-info-section">
        <view class="section-title">订单信息</view>
        <view class="info-list">
          <view class="info-item">
            <text class="info-label">订单编号</text>
            <view class="info-value">
              <text>{{orderNo}}</text>
              <text class="copy-btn" @click="copyOrderNo">复制</text>
            </view>
          </view>
          <view class="info-item">
            <text class="info-label">创建时间</text>
            <text class="info-value">{{orderInfo.createTime}}</text>
          </view>
          <view class="info-item" v-if="orderInfo.paymentTime">
            <text class="info-label">付款时间</text>
            <text class="info-value">{{orderInfo.paymentTime}}</text>
          </view>
          <view class="info-item" v-if="orderInfo.shipmentTime">
            <text class="info-label">发货时间</text>
            <text class="info-value">{{orderInfo.shipmentTime}}</text>
          </view>
          <view class="info-item" v-if="orderInfo.receiptTime">
            <text class="info-label">收货时间</text>
            <text class="info-value">{{orderInfo.receiptTime}}</text>
          </view>
          <view class="info-item" v-if="orderInfo.completionTime">
            <text class="info-label">完成时间</text>
            <text class="info-value">{{orderInfo.completionTime}}</text>
          </view>
        </view>
      </view>

      <!-- 费用明细 -->
      <view class="amount-section">
        <view class="section-title">费用明细</view>
        <view class="amount-list">
          <view class="amount-item">
            <text class="amount-label">商品总价</text>
            <!-- ✅ P2-ORDER-1修复: 使用$formatPrice统一价格格式 -->
            <text class="amount-value">{{$formatPrice(orderInfo.productAmount)}}</text>
          </view>
          <view class="amount-item" v-if="orderInfo.shippingFee > 0">
            <text class="amount-label">运费</text>
            <!-- ✅ P2-ORDER-1修复: 使用$formatPrice统一价格格式 -->
            <text class="amount-value">{{$formatPrice(orderInfo.shippingFee)}}</text>
          </view>
          <view class="amount-item" v-if="orderInfo.discountAmount > 0">
            <text class="amount-label">优惠</text>
            <!-- ✅ P2-ORDER-1修复: 使用$formatPrice统一价格格式,优惠显示为负数 -->
            <text class="amount-value">-{{$formatPrice(orderInfo.discountAmount)}}</text>
          </view>
          <view class="amount-item total">
            <text class="amount-label">实付金额</text>
            <!-- ✅ P2-ORDER-1修复: 使用$formatPrice统一价格格式 -->
            <text class="amount-value">{{$formatPrice(orderInfo.paymentAmount)}}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 底部操作栏 -->
    <view class="footer-toolbar" v-if="actionButtons.length > 0">
      <view class="button-group">
        <!-- ✅ P2-ORDER-3修复: 所有操作按钮添加防重复点击 -->
        <template v-for="(btn, index) in actionButtons">
          <!-- 分享按钮需要 open-type="share" -->
          <button
            v-if="btn.action === 'share'"
            :key="index"
            class="action-btn btn-default"
            open-type="share"
          >
            {{btn.text}}
          </button>
          <button
            v-else
            :key="index"
            class="action-btn"
            :class="'btn-' + btn.type"
            v-throttle-click="{ handler: () => handleAction(btn.action), wait: 1500 }"
          >
            {{btn.text}}
          </button>
        </template>
      </view>
      <view class="safe-area-inset-bottom"></view>
    </view>
  </view>
</template>

<script>
import shareMixin from '@/mixins/shareMixin.js';
import { imageUtil } from '@/utils/imageUtil.js';

export default {
  mixins: [shareMixin],
  data() {
    return {
      orderNo: '',
      orderInfo: {
        orderStatus: 0,
        receiverName: '',
        receiverPhone: '',
        receiverAddress: '',
        productImage: '',
        productName: '',
        spec: '',
        productPrice: 0,
        productCount: 1,
        productAmount: 0,
        shippingFee: 0,
        discountAmount: 0,
        paymentAmount: 0,
        createTime: '',
        paymentTime: '',
        shipmentTime: '',
        receiptTime: '',
        completionTime: '',
        logisticsCompany: '',
        logisticsNo: '',
        logisticsStatus: ''
      },
      stateLogs: [], // 状态流转日志
      showFullTimeline: false,
      countdownSeconds: 0,
      countdownTimer: null
    };
  },
  computed: {
    // 订单状态配置
    statusConfig() {
      const configs = {
        0: { text: '待付款', icon: 'clock', color: '#ff9900', desc: '请尽快完成支付' },
        1: { text: '待发货', icon: 'bag', color: '#1989fa', desc: '商家正在备货中' },
        2: { text: '待收货', icon: 'car', color: '#1989fa', desc: '商品已发货，请注意查收' },
        3: { text: '已完成', icon: 'checkmark-circle', color: '#19be6b', desc: '交易成功' },
        4: { text: '已取消', icon: 'close-circle', color: '#999', desc: '订单已取消' },
        5: { text: '退款申请中', icon: 'error-circle', color: '#ff9900', desc: '等待卖家处理退款申请' },
        6: { text: '退款中', icon: 'reload', color: '#ff9900', desc: '退款处理中' },
        7: { text: '已退款', icon: 'checkmark-circle', color: '#19be6b', desc: '退款已完成' },
        8: { text: '退货申请中', icon: 'error-circle', color: '#ff9900', desc: '等待卖家处理退货申请' },
        9: { text: '退货中', icon: 'reload', color: '#ff9900', desc: '请尽快寄回商品' },
        10: { text: '退货退款中', icon: 'reload', color: '#ff9900', desc: '退款处理中' },
        11: { text: '退货完成', icon: 'checkmark-circle', color: '#19be6b', desc: '退货退款已完成' },
        12: { text: '平台介入中', icon: 'setting', color: '#ff5000', desc: '平台客服正在处理' },
        13: { text: '平台判决中', icon: 'setting', color: '#ff5000', desc: '平台正在做出判决' },
        14: { text: '平台判决完成', icon: 'checkmark-circle', color: '#19be6b', desc: '判决已完成' },
        15: { text: '交易关闭', icon: 'close-circle', color: '#999', desc: '交易已关闭' },
        16: { text: '超时取消', icon: 'close-circle', color: '#999', desc: '订单已超时取消' }
      };
      return configs[this.orderInfo.orderStatus] || configs[0];
    },
    statusIcon() {
      return this.statusConfig.icon;
    },
    statusColor() {
      return this.statusConfig.color;
    },
    statusText() {
      return this.statusConfig.text;
    },
    statusDesc() {
      return this.statusConfig.desc;
    },
    // 是否显示倒计时
    showCountdown() {
      // 待付款、退款申请中等状态显示倒计时
      return [0, 5, 8].includes(this.orderInfo.orderStatus) && this.countdownSeconds > 0;
    },
    // ✅ P2-ORDER-6修复: 使用$formatCountdown统一倒计时格式
    countdownText() {
      const status = this.orderInfo.orderStatus;
      if (status === 5 || status === 8) {
        return `卖家需在 ${this.$formatCountdown(this.countdownSeconds)} 内处理，超时将自动退款`;
      }
      return `剩余 ${this.$formatCountdown(this.countdownSeconds)}`;
    },
    // 是否显示物流信息
    showLogistics() {
      return [2, 3, 9, 10, 11].includes(this.orderInfo.orderStatus);
    },
    // 为 shareMixin 提供订单商品数据
    orderItems() {
      if (!this.orderInfo || !this.orderInfo.productName) return [];
      return [{
        productName: this.orderInfo.productName,
        productImage: this.orderInfo.productImage,
        productId: this.orderInfo.productId,
        sellerName: this.orderInfo.sellerName
      }];
    },
    // 显示的状态日志
    displayLogs() {
      if (this.showFullTimeline) {
        return this.stateLogs;
      }
      return this.stateLogs.slice(0, 3);
    },
    // 根据订单状态显示的操作按钮
    actionButtons() {
      const status = this.orderInfo.orderStatus;
      const isProduct = !this.orderInfo.orderType || this.orderInfo.orderType === 1;
      const buttons = [];

      switch (status) {
        case 0: // 待付款
          buttons.push(
            { text: '取消订单', type: 'default', action: 'cancel' },
            { text: '分享好友', type: 'default', action: 'share' },
          );
          if (isProduct) {
            buttons.push({ text: '再来一单', type: 'default', action: 'reorder' });
          }
          buttons.push({ text: '去支付', type: 'primary', action: 'pay' });
          break;

        case 1: // 待发货
          buttons.push(
            { text: '分享好友', type: 'default', action: 'share' },
            { text: '申请退款', type: 'default', action: 'refund' }
          );
          break;

        case 2: // 待收货
          buttons.push(
            { text: '分享好友', type: 'default', action: 'share' },
            { text: '申请退货', type: 'default', action: 'return' },
            { text: '确认收货', type: 'primary', action: 'confirm' }
          );
          break;

        case 3: // 已完成
          if (isProduct) {
            buttons.push({ text: '再次购买', type: 'default', action: 'rebuy' });
          }
          buttons.push({ text: '删除订单', type: 'default', action: 'delete' });
          break;

        case 5: // 退款申请中
          buttons.push(
            { text: '撤销退款', type: 'default', action: 'cancelRefund' },
            { text: '申请介入', type: 'danger', action: 'intervention' }
          );
          break;

        case 6: // 退款中
        case 7: // 已退款
          buttons.push(
            { text: '查看退款详情', type: 'default', action: 'refundDetail' }
          );
          break;

        case 8: // 退货申请中
          buttons.push(
            { text: '撤销退货', type: 'default', action: 'cancelReturn' },
            { text: '申请介入', type: 'danger', action: 'intervention' }
          );
          break;

        case 9: // 退货中
          buttons.push(
            { text: '填写物流', type: 'primary', action: 'fillLogistics' }
          );
          break;

        case 12: // 平台介入中
        case 13: // 平台判决中
          buttons.push(
            { text: '查看介入详情', type: 'default', action: 'interventionDetail' }
          );
          break;
      }

      return buttons;
    }
  },
  onLoad(options) {
    if (options.orderNo) {
      this.orderNo = options.orderNo;
      this.loadOrderDetail();
    }
  },
  onShow() {
    // 从申请售后等子页面返回时，立即刷新订单状态
    if (this.orderNo) {
      this.loadOrderDetail();
    }
  },
  onUnload() {
    // 清除倒计时
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer);
    }
  },
  methods: {
    parseProductImage(imageStr) {
      if (!imageStr || imageStr === '[]' || imageStr === 'null') {
        return '/static/logo.jpg';
      }
      try {
        if (typeof imageStr === 'string' && imageStr.startsWith('[')) {
          const images = JSON.parse(imageStr);
          if (Array.isArray(images) && images.length > 0) {
            return imageUtil.getImageUrl(images[0]) || '/static/logo.jpg';
          }
        }
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      } catch (e) {
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      }
    },
    goBack() {
      uni.navigateBack();
    },

    // 加载订单详情
    async loadOrderDetail() {
      try {
        uni.showLoading({ title: '加载中...' });

        // ✅ P1 #28修复: 调用真实API获取订单详情
        const res = await this.$get(`/order/detail`, { orderNo: this.orderNo });

        if (res.code === 200 && res.data) {
          // 设置订单信息
          const data = res.data;

          // 从items[0]提取商品信息到根级别（模板需要）
          const firstItem = data.items && data.items.length > 0 ? data.items[0] : {};
          data.productId = firstItem.productId || data.productId;
          data.productName = firstItem.productName || data.productName || '未命名商品';
          data.productImage = firstItem.productImage || data.productImage || '';
          data.spec = firstItem.productSpec || '';
          data.productPrice = firstItem.unitPrice || data.totalAmount || 0;
          data.productCount = firstItem.quantity || 1;
          data.productAmount = data.totalAmount || 0;
          data.paymentAmount = data.totalAmount || 0;

          // 解析收货地址
          if (data.receiverInfo) {
            try {
              const addr = typeof data.receiverInfo === 'string' ? JSON.parse(data.receiverInfo) : data.receiverInfo;
              data.receiverName = addr.name || addr.receiverName || '';
              data.receiverPhone = addr.phone || addr.receiverPhone || '';
              data.receiverAddress = (addr.province || '') + (addr.city || '') + (addr.area || addr.district || '') + (addr.address || addr.detail || '');
            } catch (e) {
              data.receiverName = '';
              data.receiverAddress = data.receiverInfo || '';
            }
          }

          // 时间字段映射
          data.paymentTime = data.payTime || '';
          data.shipmentTime = data.shipTime || '';
          data.receiptTime = data.receiveTime || '';
          data.completionTime = data.receiveTime || '';
          data.logisticsNo = data.trackingNo || '';

          this.orderInfo = data;

          // 设置状态日志（如果API返回）
          if (res.data.stateLogs && Array.isArray(res.data.stateLogs)) {
            this.stateLogs = res.data.stateLogs;
          } else {
            this.stateLogs = [];
          }

          // ✅ P1-ORDER-6修复: 移除调试代码
        } else {
          throw new Error(res.message || '订单详情加载失败');
        }

        // 启动倒计时（根据订单状态）
        const status = this.orderInfo.orderStatus;
        if ([5, 8].includes(status)) {
          // 售后申请中：根据退款申请时间计算倒计时
          if (this.orderInfo.refundApplyTime) {
            this.calculateRefundCountdown(this.orderInfo.refundApplyTime);
          } else {
            // 兜底：后端未返回申请时间时使用配置值
            this.startCountdown((this.orderInfo.refundAutoApproveHours || 48) * 3600);
          }
        } else if (status === 0) {
          // 待付款：24小时倒计时
          this.startCountdown(86400);
        }

        uni.hideLoading();

      } catch (error) {
        uni.hideLoading();
        uni.showToast({
          title: error.message || '加载失败',
          icon: 'none'
        });
      }
    },

    // 获取状态日志文本
    getStatusLogText(log) {
      const statusNames = {
        0: '待付款', 1: '待发货', 2: '待收货', 3: '已完成',
        4: '已取消', 5: '退款申请中', 6: '退款中', 7: '已退款',
        8: '退货申请中', 9: '退货中', 10: '退货退款中', 11: '退货完成',
        12: '平台介入中', 13: '平台判决中', 14: '平台判决完成',
        15: '交易关闭', 16: '超时取消'
      };

      const operatorTypes = {
        1: '买家', 2: '卖家', 3: '系统', 4: '管理员'
      };

      const fromStatusText = log.fromStatus >= 0 ? statusNames[log.fromStatus] : '';
      const toStatusText = statusNames[log.toStatus];
      const operatorText = operatorTypes[log.operatorType];

      if (log.remark) {
        return log.remark;
      }

      if (fromStatusText) {
        return `${operatorText}操作：${fromStatusText} → ${toStatusText}`;
      } else {
        return `${operatorText}操作：${toStatusText}`;
      }
    },

    // 展开/收起时间轴
    toggleTimeline() {
      this.showFullTimeline = !this.showFullTimeline;
    },

    // 启动倒计时
    startCountdown(seconds) {
      this.countdownSeconds = seconds;
      this.countdownTimer = setInterval(() => {
        if (this.countdownSeconds > 0) {
          this.countdownSeconds--;
        } else {
          clearInterval(this.countdownTimer);
          this.countdownTimer = null;
        }
      }, 1000);
    },

    // 根据退款申请时间计算倒计时
    calculateRefundCountdown(applyTimeStr) {
      if (!applyTimeStr) return;
      const applyTime = new Date(applyTimeStr.replace(/-/g, '/')).getTime();
      const now = Date.now();
      const hours = this.orderInfo.refundAutoApproveHours || 48;
      const deadline = applyTime + hours * 60 * 60 * 1000;
      const remaining = Math.max(0, Math.floor((deadline - now) / 1000));
      if (remaining > 0) {
        this.startCountdown(remaining);
      }
    },

    // 复制订单号
    copyOrderNo() {
      uni.setClipboardData({
        data: this.orderNo,
        success: () => {
          uni.showToast({
            title: '已复制订单号',
            icon: 'success'
          });
        }
      });
    },

    // 处理操作按钮点击
    handleAction(action) {
      const actions = {
        // 取消订单
        cancel: () => {
          uni.showModal({
            title: '提示',
            content: '确定要取消订单吗？',
            success: (res) => {
              if (res.confirm) {
                this.cancelOrder();
              }
            }
          });
        },

        // 去支付
        pay: () => {
          uni.navigateTo({
            url: `/subpages/payment/payment?orderNo=${this.orderNo}`
          });
        },

        // 申请退款
        refund: () => {
          uni.navigateTo({
            url: `/subpages/order/refundApply/refundApply?orderNo=${this.orderNo}`
          });
        },

        // 申请退货
        return: () => {
          uni.navigateTo({
            url: `/subpages/order/refundApply/refundApply?orderNo=${this.orderNo}&type=2`
          });
        },

        // 确认收货
        confirm: () => {
          uni.showModal({
            title: '提示',
            content: '确认已收到货物吗？',
            success: (res) => {
              if (res.confirm) {
                this.confirmReceipt();
              }
            }
          });
        },

        // 撤销退款
        cancelRefund: () => {
          uni.showModal({
            title: '提示',
            content: '确定要撤销退款申请吗？',
            success: (res) => {
              if (res.confirm) {
                this.cancelRefundRequest();
              }
            }
          });
        },

        // 申请介入
        intervention: () => {
          uni.navigateTo({
            url: `/subpages/order/interventionApply/interventionApply?orderNo=${this.orderNo}`
          });
        },

        // 查看退款详情
        refundDetail: () => {
          uni.navigateTo({
            url: `/subpages/order/refundDetail/refundDetail?orderNo=${this.orderNo}`
          });
        },

        // 查看介入详情
        interventionDetail: () => {
          uni.navigateTo({
            url: `/subpages/order/interventionDetail/interventionDetail?orderNo=${this.orderNo}`
          });
        },

        // 再次购买
        rebuy: () => {
          if (!this.orderInfo || !this.orderInfo.productId) {
            uni.showToast({
              title: '订单信息不完整',
              icon: 'none'
            });
            return;
          }

          const confirmData = {
            source: 'buyNow',
            sellerId: this.orderInfo.sellerId || null,
            items: [{
              productId: this.orderInfo.productId,
              productName: this.orderInfo.productName || '',
              productImage: this.orderInfo.productImage || '',
              specText: this.orderInfo.spec || '',
              price: this.orderInfo.productPrice,
              quantity: this.orderInfo.productCount || 1
            }]
          };
          uni.navigateTo({
            url: `/subpages/order/confirm?data=${encodeURIComponent(JSON.stringify(confirmData))}`
          });
        },

        // 删除订单
        delete: () => {
          uni.showModal({
            title: '提示',
            content: '确定要删除订单吗？',
            success: (res) => {
              if (res.confirm) {
                this.deleteOrder();
              }
            }
          });
        },

        // 再来一单
        reorder: () => {
          if (!this.orderInfo || !this.orderInfo.productId) {
            uni.showToast({ title: '订单信息不完整', icon: 'none' });
            return;
          }
          const confirmData = {
            source: 'buyNow',
            sellerId: this.orderInfo.sellerId || null,
            items: [{
              productId: this.orderInfo.productId,
              productName: this.orderInfo.productName || '',
              productImage: this.orderInfo.productImage || '',
              specText: this.orderInfo.spec || '',
              price: this.orderInfo.productPrice,
              quantity: this.orderInfo.productCount || 1
            }]
          };
          uni.navigateTo({
            url: `/subpages/order/confirm?data=${encodeURIComponent(JSON.stringify(confirmData))}`
          });
        },

        // 填写物流
        fillLogistics: () => {
          uni.navigateTo({
            url: `/subpages/order/others/returnLogistics?orderNo=${this.orderNo}`
          });
        },

        // 撤销退货
        cancelReturn: () => {
          uni.showModal({
            title: '提示',
            content: '确定要撤销退货申请吗？',
            success: (res) => {
              if (res.confirm) {
                this.cancelRefundRequest();
              }
            }
          });
        }
      };

      const handler = actions[action];
      if (handler) {
        handler();
      }
    },

    // 取消订单
    async cancelOrder() {
      try {
        // ✅ P1 #30修复: 调用真实API取消订单
        const res = await this.$post(`/order/cancel?orderNo=${this.orderNo}`);

        if (res.code === 200) {
          uni.showToast({
            title: '订单已取消',
            icon: 'success'
          });

          setTimeout(() => {
            this.loadOrderDetail();
          }, 1500);
        } else {
          throw new Error(res.message || '取消订单失败');
        }

      } catch (error) {
        uni.showToast({
          title: error.message || '操作失败',
          icon: 'none'
        });
      }
    },

    // 确认收货
    async confirmReceipt() {
      try {
        // ✅ P1 #31修复: 调用真实API确认收货
        const res = await this.$post(`/order/receive?orderNo=${this.orderNo}`);

        if (res.code === 200) {
          uni.showToast({
            title: '确认收货成功',
            icon: 'success'
          });

          setTimeout(() => {
            this.loadOrderDetail();
          }, 1500);
        } else {
          throw new Error(res.message || '确认收货失败');
        }

      } catch (error) {
        uni.showToast({
          title: error.message || '操作失败',
          icon: 'none'
        });
      }
    },

    // 撤销退款申请
    async cancelRefundRequest() {
      try {
        // ✅ P1 #32修复: 调用真实API撤销退款申请
        const res = await this.$post(`/order/refund/cancel?refundNo=${this.orderInfo.refundNo}`);

        if (res.code === 200) {
          uni.showToast({
            title: '已撤销退款申请',
            icon: 'success'
          });

          setTimeout(() => {
            this.loadOrderDetail();
          }, 1500);
        } else {
          throw new Error(res.message || '撤销退款失败');
        }

      } catch (error) {
        uni.showToast({
          title: error.message || '操作失败',
          icon: 'none'
        });
      }
    },

    // 删除订单
    async deleteOrder() {
      try {
        // ✅ P1 #33修复: 调用真实API删除订单
        const res = await this.$post(`/order/delete?orderNo=${this.orderNo}`);

        if (res.code === 200) {
          uni.showToast({
            title: '订单已删除',
            icon: 'success'
          });

          setTimeout(() => {
            uni.navigateBack();
          }, 1500);
        } else {
          throw new Error(res.message || '删除订单失败');
        }

      } catch (error) {
        uni.showToast({
          title: error.message || '操作失败',
          icon: 'none'
        });
      }
    }
  }
};
</script>

<style scoped lang="scss">
.order-detail-enhanced {
  width: 100%;
  min-height: 100vh;
  background-color: #f5f5f5;
}

/* 自定义导航栏 */
.custom-navbar {
  background-color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20rpx 30rpx;
  padding-top: calc(20rpx + env(safe-area-inset-top));
  border-bottom: 1rpx solid #eee;

  .navbar-back,
  .navbar-placeholder {
    width: 60rpx;
  }

  .navbar-title {
    font-size: 32rpx;
    font-weight: bold;
    color: #333;
  }
}

/* 页面内容 */
.page-content {
  padding: 20rpx;
  padding-bottom: 160rpx;
}
.status-card {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border-radius: 16rpx;
  padding: 40rpx 30rpx;
  margin-bottom: 20rpx;
  color: #fff;

  &.status-0 { background: linear-gradient(135deg, #f093fb 0%, #f5576c 100%); }
  &.status-1 { background: linear-gradient(135deg, #4facfe 0%, #00f2fe 100%); }
  &.status-2 { background: linear-gradient(135deg, #43e97b 0%, #38f9d7 100%); }
  &.status-3 { background: linear-gradient(135deg, #fa709a 0%, #fee140 100%); }
  &.status-4, &.status-15, &.status-16 { background: linear-gradient(135deg, #a8a8a8 0%, #636363 100%); }
  &.status-5, &.status-6, &.status-8, &.status-9, &.status-10 { background: linear-gradient(135deg, #ffa751 0%, #ffe259 100%); }
  &.status-7, &.status-11, &.status-14 { background: linear-gradient(135deg, #30cfd0 0%, #330867 100%); }
  &.status-12, &.status-13 { background: linear-gradient(135deg, #ff6b6b 0%, #ee5a24 100%); }

  .status-header {
    display: flex;
    align-items: center;
    gap: 20rpx;
    margin-bottom: 10rpx;

    .status-text {
      font-size: 36rpx;
      font-weight: bold;
    }
  }

  .status-desc {
    font-size: 26rpx;
    opacity: 0.9;
    margin-top: 10rpx;
  }

  .status-countdown {
    display: flex;
    align-items: center;
    gap: 10rpx;
    margin-top: 20rpx;
    padding: 15rpx 20rpx;
    background-color: rgba(255, 255, 255, 0.2);
    border-radius: 8rpx;
    font-size: 24rpx;
  }
}

/* 时间轴部分 */
.timeline-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;

  .section-title {
    display: flex;
    justify-content: space-between;
    align-items: center;
    font-size: 28rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;

    .expand-btn {
      font-size: 24rpx;
      color: #ff6700;
      font-weight: normal;
    }
  }

  .timeline-list {
    position: relative;
    padding-left: 40rpx;

    &.collapsed {
      max-height: 300rpx;
      overflow: hidden;
    }

    .timeline-item {
      position: relative;
      padding-bottom: 30rpx;

      &:last-child {
        padding-bottom: 0;
      }

      &.latest .timeline-text {
        color: #ff6700;
        font-weight: bold;
      }

      .timeline-dot {
        position: absolute;
        left: -40rpx;
        top: 5rpx;
        width: 12rpx;
        height: 12rpx;
        border-radius: 50%;
        background-color: #ddd;
      }

      &.latest .timeline-dot {
        background-color: #ff6700;
        width: 16rpx;
        height: 16rpx;
        top: 3rpx;
      }

      &::after {
        content: '';
        position: absolute;
        left: -34rpx;
        top: 20rpx;
        width: 2rpx;
        height: calc(100% - 10rpx);
        background-color: #eee;
      }

      &:last-child::after {
        display: none;
      }

      .timeline-content {
        display: flex;
        flex-direction: column;
        gap: 10rpx;

        .timeline-text {
          font-size: 28rpx;
          color: #333;
        }

        .timeline-time {
          font-size: 24rpx;
          color: #999;
        }
      }
    }
  }
}

/* 物流信息 */
.logistics-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;

  .section-title {
    font-size: 28rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
  }

  .logistics-card {
    .logistics-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding-bottom: 15rpx;
      border-bottom: 1rpx solid #f5f5f5;

      .logistics-company {
        font-size: 28rpx;
        color: #333;
        font-weight: bold;
      }

      .logistics-no {
        font-size: 24rpx;
        color: #666;
      }
    }

    .logistics-status {
      display: flex;
      align-items: center;
      gap: 10rpx;
      margin-top: 15rpx;
      font-size: 26rpx;
      color: #666;
    }
  }
}

/* 收货地址 */
.address-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;

  .section-title {
    font-size: 28rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
  }

  .address-card {
    .address-row {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 15rpx;

      .address-name {
        font-size: 28rpx;
        color: #333;
        font-weight: bold;
      }

      .address-phone {
        font-size: 26rpx;
        color: #666;
      }
    }

    .address-detail {
      font-size: 26rpx;
      color: #666;
      line-height: 1.6;
    }
  }
}

/* 商品信息 */
.product-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;

  .section-title {
    font-size: 28rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
  }

  .product-card {
    display: flex;
    gap: 20rpx;

    .product-image {
      width: 160rpx;
      height: 160rpx;
      border-radius: 8rpx;
      background-color: #f5f5f5;
    }

    .product-info {
      flex: 1;
      display: flex;
      flex-direction: column;
      justify-content: space-between;

      .product-name {
        font-size: 28rpx;
        color: #333;
        overflow: hidden;
        text-overflow: ellipsis;
        display: -webkit-box;
        -webkit-line-clamp: 2;
        -webkit-box-orient: vertical;
      }

      .product-spec {
        font-size: 24rpx;
        color: #999;
      }

      .product-price-row {
        display: flex;
        justify-content: space-between;
        align-items: center;

        .product-price {
          font-size: 32rpx;
          color: #ff5500;
          font-weight: bold;
        }

        .product-count {
          font-size: 26rpx;
          color: #666;
        }
      }
    }
  }
}

/* 订单信息、费用明细 - 共用样式 */
.order-info-section,
.amount-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;

  .section-title {
    font-size: 28rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
  }

  .info-list,
  .amount-list {
    .info-item,
    .amount-item {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 20rpx 0;
      border-bottom: 1rpx solid #f5f5f5;

      &:last-child {
        border-bottom: none;
      }

      .info-label,
      .amount-label {
        font-size: 26rpx;
        color: #666;
      }

      .info-value,
      .amount-value {
        font-size: 26rpx;
        color: #333;
        display: flex;
        align-items: center;
        gap: 20rpx;

        .copy-btn {
          font-size: 24rpx;
          color: #ff6700;
        }
      }

      &.total {
        .amount-label {
          font-size: 28rpx;
          font-weight: bold;
        }

        .amount-value {
          font-size: 32rpx;
          color: #ff5500;
          font-weight: bold;
        }
      }
    }
  }
}

/* 底部操作栏 */
.footer-toolbar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 99;
  background-color: #fff;
  border-top: 1rpx solid #eee;
  padding: 20rpx 30rpx;

  .button-group {
    display: flex;
    gap: 20rpx;
    justify-content: flex-end;

    .action-btn {
      height: 60rpx;
      line-height: 60rpx;
      padding: 0 30rpx;
      border-radius: 30rpx;
      font-size: 26rpx;
      border: none;

      &.btn-default {
        background-color: #fff;
        color: #666;
        border: 1rpx solid #dcdee0;
      }

      &.btn-primary {
        background: linear-gradient(135deg, #ff9500, #ff6700);
        color: #fff;
      }

      &.btn-danger {
        background: linear-gradient(135deg, #ff9500, #ff6700);
        color: #fff;
      }
    }

    .action-btn::after {
      border: none;
    }
  }

  .safe-area-inset-bottom {
    height: env(safe-area-inset-bottom);
  }
}
</style>
