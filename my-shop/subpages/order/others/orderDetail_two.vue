<template>
  <view>
    <view class="pay-container">
      <!-- 顶部提示 -->
      <view class="top-notice ">
        <text class="notice-text" style="color: #222;">
          <template v-if="!isSeller">
            卖家已发货，待确认收货
            <text class="v-icon" @click="showCustomModal = true">∨</text>
          </template>
          <template v-else>
            买家申请退款，请尽快处理
            <!-- <text class="v-icon" @click="showCustomModal = true">∨</text> -->
          </template>
        </text>
        <text class="countdown">9天23时59分后将自动确认退款</text>
      </view>

      <!-- 物流状态卡片 -->
      <view class="logistics-card">
        <view class="logistics-header">
          <image :src="order.logistics.companyIcon" class="logistics-company-icon" />
          <text class="logistics-company-name">{{ order.logistics.company }}</text>
          <text class="logistics-number" @click="copyLogisticsNo">{{ order.logistics.number }}</text>
        </view>
        <view class="logistics-toggle" @click="showLogisticsTimeline = !showLogisticsTimeline">
        </view>
        <view class="logistics-timeline">
          <template v-if="showLogisticsTimeline">
            <view v-for="(item, idx) in order.logistics.timeline" :key="idx" class="timeline-item" :class="{active: idx === 0}">
              <view class="timeline-dot"></view>
              <view class="timeline-content">
                <view class="timeline-status">
                  {{ item.status }} <span class="timeline-time same-color">{{ item.time }}</span>
                </view>
                <view v-if="item.remark" class="timeline-remark">{{ item.remark }}</view>
              </view>
            </view>
          </template>
          <template v-else>
            <view v-for="(item, idx) in displayLogisticsTimeline" :key="idx" class="timeline-item" :class="{active: idx === 0}">
              <view class="timeline-dot"></view>
              <view class="timeline-content">
                <view class="timeline-status">{{ item.status }} <span class="timeline-time">{{ item.time }}</span></view>
                <view v-if="item.remark && idx === 0" class="timeline-remark">{{ item.remark }}</view>
              </view>
            </view>
          </template>
        </view>
        <view class="logistics-toggle logistics-toggle-bottom" @click="showLogisticsTimeline = !showLogisticsTimeline">
          <text class="logistics-toggle-text">{{ showLogisticsTimeline ? '收起' : '展开' }}</text>
          <text class="logistics-toggle-arrow">{{ showLogisticsTimeline ? '∧' : '∨' }}</text>
        </view>
      </view>


      <!-- 商品信息 -->
      <view class="product-info">
        <image :src="order.productImage" class="product-image"></image>
        <view class="product-detail">
          <view class="product-row">
            <text class="product-name">{{order.productName}}</text>
            <text class="product-price">¥{{order.price}}</text>
          </view>
          <text class="product-spec">{{order.spec || '默认规格'}}</text>
          <view class="product-bottom-row">
            <text class="product-count">x{{order.count}}</text>
            <text class="refund-status-text">退款中</text>
          </view>
        </view>
      </view>

      <!-- 价格明细 -->
      <view class="price-detail">
        <view class="price-item total" @click="showPriceDetail = !showPriceDetail" style="cursor:pointer;">
          <view class="price-label-v">
            <text class="price-label">成交价</text>
            <text class="v-icon" :class="{open: showPriceDetail}">{{ showPriceDetail ? '∧' : '∨' }}</text>
            <text class="guarantee-text">(在平台担保账号中)</text>
          </view>
          <text class="price-value highlight">¥{{order.totalPrice}}</text>
        </view>
        <view v-show="showPriceDetail">
          <view class="price-item">
            <text class="price-label">商品总价</text>
            <text class="price-value">¥{{order.subtotal}}</text>
          </view>
          <view class="price-item">
            <text class="price-label">运费</text>
            <text class="price-value">¥{{order.shippingFee}}</text>
          </view>
        </view>
      </view>

      <!-- 订单信息 -->
      <view class="order-detail">
        <view v-show="showOrderDetail">
          <view class="detail-item">
            <text class="detail-label">订单编号</text>
            <text class="detail-value" @click="copyOrderNo">{{order.orderNo}}</text>
          </view>
          <view class="detail-item">
            <text class="detail-label">交易快照</text>
            <text class="detail-value gray-link" @click="viewSnapshot">发生交易争议时, 可作为判断依据 &gt;</text>
          </view>
          <view class="detail-item" v-if="order.transactionId">
            <text class="detail-label">微信交易号</text>
            <text class="detail-value" @click="copyTransactionId">{{order.transactionId}}</text>
          </view>
          <view class="detail-item">
            <text class="detail-label">卖家昵称</text>
            <text class="detail-value">{{order.sellerName}}</text>
          </view>
          <view class="detail-item">
            <text class="detail-label">下单时间</text>
            <text class="detail-value">{{order.createTime}}</text>
          </view>
          <view class="detail-item" v-if="order.payTime">
            <text class="detail-label">付款时间</text>
            <text class="detail-value">{{order.payTime}}</text>
          </view>
          <view class="detail-item" v-if="order.shipTime">
            <text class="detail-label">发货时间</text>
            <text class="detail-value">{{order.shipTime}}</text>
          </view>
          <view class="detail-item" v-if="order.receiveTime">
            <text class="detail-label">收货时间</text>
            <text class="detail-value">{{order.receiveTime}}</text>
          </view>
        </view>
        <view class="collapse-toggle" @click="showOrderDetail = !showOrderDetail">
          <text class="collapse-text">{{ showOrderDetail ? '收起^' : '展开∨' }}</text>
        </view>
      </view>

      <!-- 广告位 -->
      <view class="ad-banner">
<!--        <image src="/static/ac_top_title_image.png" class="ad-img" mode="widthFix"></image>-->
        <image src="https://qaw.wwyxc.xyz/api/files/images/public/ac_top_title_image.png" class="ad-img" mode="widthFix"></image>
      </view>
      <!-- 支付方式 需要里没有显示TODO -->
      <!-- <view class="payment-section">
        <text class="section-title">选择支付方式</text>
        <view class="payment-methods">
          <view class="payment-method" v-for="method in paymentMethods" :key="method.id" @click="selectMethod(method.id)">
            <view class="method-info">
              <image :src="method.icon" class="method-icon"></image>
              <text class="method-name">{{method.name}}</text>
            </view>
            <radio :checked="selectedMethod === method.id" color="#ff6700"></radio>
          </view>
        </view>
      </view> -->

      <!-- 底部按钮区 -->
      <view class="footer-bar">
        <button class="footer-icon-btn" @click="contactSeller">
          <image src="https://qaw.wwyxc.xyz/api/files/images/public/wx.png" class="footer-icon" />
          <text class="footer-icon-text">{{ isSeller ? '联系买家' : '联系卖家' }}</text>
        </button>
        <view class="footer-btn-row">
          <!-- 退款申请中(5): 显示处理退款按钮 -->
          <button v-if="isSeller && orderStatus === 5" class="footer-btn cancel" @click="showRefundModal = true">处理退款</button>
          <!-- 退货申请中(8): 显示处理退货按钮 -->
          <button v-if="isSeller && orderStatus === 8" class="footer-btn cancel" @click="showReturnModal = true">处理退货</button>
          <!-- 退货中(9): 查看物流 -->
          <button v-if="isSeller && orderStatus === 9" class="footer-btn cancel" @click="viewReturnLogistics">查看退货物流</button>
          <!-- 退货退款中(10): 确认收货 -->
          <button v-if="isSeller && orderStatus === 10" class="footer-btn pay" @click="confirmReturnReceipt">确认收货</button>
          <!-- 退款中(6)/已退款(7)/退货完成(11): 无操作按钮，仅显示状态 -->
        </view>
      </view>

      <!-- 取消订单弹窗 -->
      <view class="cancel-modal" v-if="showCancelModal">
        <view class="modal-content">
          <text class="modal-title">{{ isSeller ? '请选择延长时长' : '请选择取消订单原因' }}</text>
          <view class="reason-list">
            <view class="reason-item" v-for="reason in cancelReasons" :key="reason.id" @click="selectReason(reason.id)">
              <radio :checked="selectedReason === reason.id" color="#ff6700"></radio>
              <text>{{reason.text}}</text>
            </view>
          </view>
          <view class="modal-buttons">
            <button class="cancel-reason-btn" @click="hideCancelModal">{{ isSeller ? '暂不延长' : '暂不取消' }}</button>
            <button class="confirm-reason-btn" @click="confirmCancel">{{ isSeller ? '延长订单' : '取消订单' }}</button>
          </view>
        </view>
      </view>
      <!-- 退款原因弹窗 -->
      <view class="custom-modal" v-if="showCustomModal" @click="showCustomModal = false">
        <view class="custom-modal-content" @click.stop>
          <view class="custom-modal-header">
            <text class="custom-modal-title">{{ isSeller ? '请选择延长时长' : '请选择取消订单原因' }}</text>
            <text class="custom-modal-close" @click="showCustomModal = false">×</text>
          </view>
          <view class="reason-list reason-list-margin">
            <view class="reason-item" v-for="reason in cancelReasons" :key="reason.id" @click="selectReason(reason.id)">
              <text class="reason-text">{{reason.text}}</text>
              <radio :checked="selectedReason === reason.id" color="#ffbe00"></radio>
            </view>
          </view>
          <view class="modal-buttons">
            <button class="cancel-reason-btn ellipse-btn" @click="showCustomModal = false">{{ isSeller ? '暂不延长' : '暂不取消' }}</button>
            <button class="confirm-reason-btn ellipse-btn yellow-btn" @click="confirmCancel">{{ isSeller ? '延长订单' : '取消订单' }}</button>
          </view>
        </view>
      </view>

      <!-- 退款处理弹窗 -->
      <view class="refund-modal" v-if="showRefundModal" @click="showRefundModal = false">
        <view class="refund-modal-content" @click.stop>
          <view class="refund-modal-header">
            <text class="refund-modal-title">处理退款申请</text>
            <text class="refund-modal-close" @click="showRefundModal = false">×</text>
          </view>
          <view class="refund-modal-body">
            <text class="refund-modal-desc">买家申请退款，请选择处理方式</text>
          </view>
          <view class="refund-modal-buttons">
            <button class="refund-btn reject" @click="rejectRefund">拒绝退款</button>
            <button class="refund-btn agree" @click="agreeRefund">同意退款</button>
          </view>
        </view>
      </view>

      <!-- 退货处理弹窗 -->
      <view class="refund-modal" v-if="showReturnModal" @click="showReturnModal = false">
        <view class="refund-modal-content" @click.stop>
          <view class="refund-modal-header">
            <text class="refund-modal-title">处理退货申请</text>
            <text class="refund-modal-close" @click="showReturnModal = false">×</text>
          </view>
          <view class="refund-modal-body">
            <text class="refund-modal-desc">买家申请退货，同意后买家将寄回商品</text>
          </view>
          <view class="refund-modal-buttons">
            <button class="refund-btn reject" @click="rejectReturn">拒绝退货</button>
            <button class="refund-btn agree" @click="agreeReturn">同意退货</button>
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

    <!-- 卖家同意退款弹窗（支持调整金额） -->
    <u-popup v-model="showAgreeAmountDialog" mode="center" :round="16" :closeable="true" @close="showAgreeAmountDialog=false">
      <view class="agree-dialog">
        <view class="agree-dialog-title">同意退款</view>
        <view class="agree-amount-area">
          <text class="agree-amount-prefix">¥</text>
          <input class="agree-amount-input" type="digit" v-model="agreeRefundAmount" :placeholder="$formatPrice(order.totalPrice || order.subtotal, { showSymbol: false })" />
        </view>
        <view class="agree-origin">订单金额 {{ $formatPrice(order.totalPrice || order.subtotal) }}，可修改实际退款金额</view>
        <view v-if="agreeRefundAmount && Number(agreeRefundAmount) < Number(order.totalPrice || order.subtotal)" class="agree-tip">将进行部分退款</view>
        <view class="agree-dialog-btns">
          <button class="agree-btn cancel" @click="showAgreeAmountDialog=false">取消</button>
          <button class="agree-btn confirm" @click="confirmAgreeRefund">确认</button>
        </view>
      </view>
    </u-popup>

    </view>
  </view>
</template>

<script>
import contactMixin from '@/mixins/contactMixin.js';
import { imageUtil } from '@/utils/imageUtil.js';
export default {
  mixins: [contactMixin],
  data() {
    return {
      orderId: '',
      orderNo: '',
      // 退款单号：后端 GET /order/detail 返回的 OrderDetailDTO 里本来就有 refundNo 字段
      // （OrderDetailDTO.java:181），页面此前没接住它，导致「确认收货」只能拿 orderNo 去调。
      refundNo: '',
      orderStatus: 0, // 订单状态码
      order: {
        orderNo: '',
        totalPrice: '0.00',
        consignee: '',
        phone: '',
        address: '',
        productImage: '/static/logo.jpg',
        productName: '',
        spec: '',
        price: '0.00',
        count: '1',
        subtotal: '0.00',
        shippingFee: '0.00',
        transactionId: '',
        sellerName: '',
        createTime: '',
        logistics: {
          company: '',
          companyIcon: '/static/zto.png',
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
      // 原因列表由computed动态切换
      selectedReason: '1',
      showCustomModal: false,
      showPriceDetail: true,
      showOrderDetail: true,
      showLogisticsTimeline: false,
      showSellerMore: false,
      sellerMorePopoverStyle: {},
      showRefundModal: false,
      showReturnModal: false,
      showAgreeAmountDialog: false, // 同意退款金额弹窗
      agreeRefundAmount: ''         // 实际退款金额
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
    displayLogisticsTimeline() {
      if (this.showLogisticsTimeline) {
        return this.order.logistics.timeline;
      } else {
        // 只显示第一项和最后一项
        const timeline = this.order.logistics.timeline;
        if (timeline.length <= 2) {
          return timeline;
        }
        return [timeline[0], timeline[timeline.length - 1]];
      }
    }
  },
  // ✅ P1-ORDER-6修复: 移除调试代码的mounted钩子
  onLoad(options) {
    // 接收订单ID或订单号参数
    if (options.orderId) {
      this.orderId = options.orderId;
    }
    if (options.orderNo) {
      this.orderNo = options.orderNo;
    }
    this.loadOrderDetail();
  },
  methods: {
    // 加载订单详情
    async loadOrderDetail() {
      try {
        uni.showLoading({ title: '加载中...' });

        let url = '/order/detail';
        let params = {};

        if (this.orderNo) {
          params.orderNo = this.orderNo;
        } else if (this.orderId) {
          params.orderId = this.orderId;
        }

        const res = await this.$get(url, params);

        if (res.code === 200 && res.data) {
          const data = res.data;
          this.orderStatus = data.orderStatus || 0;
          this.orderNo = data.orderNo;
          // 接住退款单号（OrderDetailDTO.refundNo），供 /order/refund/seller/confirmReturn 使用
          this.refundNo = data.refundNo || '';

          // 更新订单信息
          this.order.orderNo = data.orderNo;
          this.order.totalPrice = data.totalAmount || '0.00';
          this.order.consignee = data.receiverName || '';
          this.order.phone = data.receiverPhone || '';
          this.order.address = (data.receiverProvince || '') + (data.receiverCity || '') + (data.receiverArea || '') + (data.receiverAddress || '');
          this.order.transactionId = data.payOrderNo || data.transactionId || '';
          this.order.sellerName = data.sellerName || '';
          this.order.createTime = data.createTime || '';
          this.order.payTime = data.payTime || '';
          this.order.shipTime = data.shipTime || '';
          this.order.receiveTime = data.receiveTime || '';

          // 商品信息
          const firstItem = data.items && data.items.length > 0 ? data.items[0] : {};
          this.order.productImage = this.parseProductImage(firstItem.productImage);
          this.order.productName = firstItem.productName || '';
          this.order.spec = firstItem.productSpec || '';
          this.order.price = firstItem.unitPrice || '0.00';
          this.order.count = firstItem.quantity || 1;
          this.order.subtotal = data.totalAmount || '0.00';
          this.order.shippingFee = data.shippingFee || '0.00';

          // 物流信息
          if (data.logisticsCompany) {
            this.order.logistics.company = data.logisticsCompany;
            this.order.logistics.number = data.trackingNo || '';
          }
        } else {
          uni.showToast({ title: res.message || '获取订单详情失败', icon: 'none' });
        }
      } catch (err) {
        console.error('获取订单详情失败:', err);
        uni.showToast({ title: '网络错误', icon: 'none' });
      } finally {
        uni.hideLoading();
      }
    },

    // 解析商品图片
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
    // 格式化微信交易号（截断显示）
    formatTransactionId(id) {
      if (!id || id.length <= 12) return id;
      return id.substring(0, 6) + '...' + id.substring(id.length - 6);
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
      const targetUserId = this.isSeller ? this.order.userId : this.order.sellerId;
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
    goToLogisticsMap() {
      if (!this.isSeller) {
        uni.navigateTo({ url: '/subpages/order/others/logisticsMapDetail' });
      } else {
        // 定位“更多”按钮，弹出上拉菜单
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
      uni.navigateTo({ url: '/subpages/order/others/logisticsMapDetail' });
      this.showSellerMore = false;
    },
    applyRefund(order) {
      uni.navigateTo({
        url: `/subpages/order/refundApply/refundApply?orderNo=${order.orderNo}`,
      });
    },
    // 同意退款 - 弹出金额调整弹窗
    agreeRefund() {
      this.showRefundModal = false;
      const maxAmount = this.order.totalPrice || this.order.subtotal;
      this.agreeRefundAmount = maxAmount ? maxAmount.toString() : '';
      this.showAgreeAmountDialog = true;
    },

    // 确认同意退款（从弹窗提交）
    confirmAgreeRefund() {
      const amount = Number(this.agreeRefundAmount);
      const maxAmount = Number(this.order.totalPrice || this.order.subtotal);
      if (isNaN(amount) || amount <= 0) {
        uni.showToast({ title: '请输入有效的退款金额', icon: 'none' });
        return;
      }
      if (amount > maxAmount) {
        uni.showToast({ title: '退款金额不能超过订单金额', icon: 'none' });
        return;
      }
      this.showAgreeAmountDialog = false;
      this.doAgreeRefund(amount);
    },

    // 执行同意退款
    async doAgreeRefund(refundAmount) {
      try {
        uni.showLoading({ title: '处理中...' });
        const params = {
          orderNo: this.orderNo,
          response: '同意退款'
        };
        if (refundAmount != null) {
          params.refundAmount = refundAmount;
        }
        const result = await this.$post('/order/refund/seller/agree', params);
        if (result.code === 200) {
          uni.showToast({ title: '已同意退款', icon: 'success' });
          this.loadOrderDetail();
        } else {
          uni.showToast({ title: result.message || '操作失败', icon: 'none' });
        }
      } catch (err) {
        console.error('同意退款失败:', err);
        uni.showToast({ title: '操作失败', icon: 'none' });
      } finally {
        uni.hideLoading();
      }
    },
    // 拒绝退款
    rejectRefund() {
      this.showRefundModal = false;
      uni.showModal({
        title: "拒绝退款",
        editable: true,
        placeholderText: "请输入拒绝原因",
        success: async (res) => {
          if (res.confirm) {
            const reason = res.content || '';
            if (!reason.trim()) {
              uni.showToast({ title: '请填写拒绝原因', icon: 'none' });
              return;
            }
            try {
              uni.showLoading({ title: '处理中...' });
              const result = await this.$post('/order/refund/seller/reject', {
                orderNo: this.orderNo,
                response: reason
              });
              if (result.code === 200) {
                uni.showToast({ title: '已拒绝退款', icon: 'success' });
                this.loadOrderDetail();
              } else {
                uni.showToast({ title: result.message || '操作失败', icon: 'none' });
              }
            } catch (err) {
              console.error('拒绝退款失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            } finally {
              uni.hideLoading();
            }
          }
        },
      });
    },
    // 同意退货
    async agreeReturn() {
      this.showReturnModal = false;
      try {
        uni.showLoading({ title: '处理中...' });

        const result = await this.$post('/order/refund/seller/agree', {
          orderNo: this.orderNo,
          response: '同意退货'
        });

        if (result.code === 200) {
          uni.showToast({ title: '已同意退货', icon: 'success' });
          this.loadOrderDetail();
        } else {
          uni.showToast({ title: result.message || '操作失败', icon: 'none' });
        }
      } catch (err) {
        console.error('同意退货失败:', err);
        uni.showToast({ title: '操作失败', icon: 'none' });
      } finally {
        uni.hideLoading();
      }
    },
    // 拒绝退货
    rejectReturn() {
      this.showReturnModal = false;
      uni.showModal({
        title: "拒绝退货",
        editable: true,
        placeholderText: "请输入拒绝原因",
        success: async (res) => {
          if (res.confirm) {
            const reason = res.content || '';
            if (!reason.trim()) {
              uni.showToast({ title: '请填写拒绝原因', icon: 'none' });
              return;
            }
            try {
              uni.showLoading({ title: '处理中...' });
              const result = await this.$post('/order/refund/seller/reject', {
                orderNo: this.orderNo,
                response: reason
              });
              if (result.code === 200) {
                uni.showToast({ title: '已拒绝退货', icon: 'success' });
                this.loadOrderDetail();
              } else {
                uni.showToast({ title: result.message || '操作失败', icon: 'none' });
              }
            } catch (err) {
              console.error('拒绝退货失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            } finally {
              uni.hideLoading();
            }
          }
        },
      });
    },
    // 查看退货物流
    viewReturnLogistics() {
      uni.navigateTo({
        url: `/subpages/order/others/logisticsDetail?orderNo=${this.orderNo}&type=return`,
      });
    },
    // 确认收到退货
    confirmReturnReceipt() {
      uni.showModal({
        title: "确认收货",
        content: "请确认已收到买家退回的商品，确认后将自动退款给买家。",
        success: async (res) => {
          if (res.confirm) {
            try {
              uni.showLoading({ title: '处理中...' });
              // 后端 OrderRefundController: @PostMapping("/seller/confirmReturn") confirmReturn(@RequestParam String refundNo)
              // —— 参数名是 refundNo(query)，不是 orderNo。旧写法传 orderNo 后端取不到值。
              // 注意别与 POST /order/return/confirm（那个才是 orderNo）混淆。
              if (!this.refundNo) {
                uni.hideLoading();
                uni.showToast({ title: '退款单号缺失，请稍后重试', icon: 'none' });
                return;
              }
              const result = await this.$post(`/order/refund/seller/confirmReturn?refundNo=${encodeURIComponent(this.refundNo)}`);
              if (result.code === 200) {
                uni.showToast({ title: '确认成功，退款中', icon: 'success' });
                this.loadOrderDetail();
              } else {
                uni.showToast({ title: result.message || '操作失败', icon: 'none' });
              }
            } catch (err) {
              console.error('确认收货失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            } finally {
              uni.hideLoading();
            }
          }
        },
      });
    },
  }
}
</script>

<style lang="scss" scoped>
.pay-container {
  padding: 0;
  min-height: 100vh;
  background-color: #f5f5f5;
}
.pay-container>view{
  margin: 0.5rem;
  border-radius: 0.7rem;
}
.top-notice {
  background-color: #fff;
  padding: 10px 15px;
  border-bottom: 1px solid #f5f5f5;
}

.notice-text {
  font-size: 16px;
  font-weight: bold;
  color: #222;
  display: block;
  margin-bottom: 5px;
}

.countdown {
  font-size: 14px;
  color: #856404;
}

.address-info {
  background: linear-gradient(to left, #fffbe6 0%, #fff 100%);
  padding: 15px;
  display: flex;
  align-items: center;
  border-bottom: 1px solid #f5f5f5;
}

.address-icon {
  width: 20px;
  height: 20px;
  margin-right: 10px;
}

.address-detail {
  flex: 1;
}

.consignee {
  font-size: 16px;
  color: #333;
  display: block;
  margin-bottom: 5px;
}

.address {
  font-size: 14px;
  color: #666;
}

.product-info {
  background-color: #fff;
  padding: 15px;
  display: flex;
  border-bottom: 1px solid #f5f5f5;
}

.product-image {
  width: 100px;
  height: 100px;
  border-radius: 8px;
  margin-right: 15px;
}

.product-detail {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.product-name {
  font-size: 16px;
  color: #333;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.product-spec {
  font-size: 14px;
  color: #999;
}

.product-price {
  font-size: 16px;
  color: #e74c3c;
  font-weight: bold;
}

.product-count {
  font-size: 14px;
  color: #999;
}

.product-bottom-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8px;
}

.refund-status-text {
  font-size: 12px;
  color: #999;
}

.price-detail {
  background-color: #fff;
  padding: 15px;
  border-bottom: 1px solid #f5f5f5;
}

.price-item {
  display: flex;
  justify-content: space-between;
  margin-bottom: 10px;
}

.price-item.total {
  margin-top: 15px;
}

.price-label {
  font-size: 14px;
  color: #999;
}

.price-value {
  font-size: 14px;
  color: #333;
}

.price-value.highlight {
  font-size: 16px;
  color: #e74c3c;
  font-weight: bold;
}

.order-detail {
  background-color: #fff;
  padding: 15px;
  border-bottom: 1px solid #f5f5f5;
}

.detail-item {
  display: flex;
  justify-content: space-between;
  margin-bottom: 15px;
}

.detail-item:last-child {
  margin-bottom: 0;
}

.detail-label {
  font-size: 14px;
  color: #999;
  min-width: 80px;
  flex-shrink: 0;
}

.detail-value {
  font-size: 14px;
  color: #333;
  display: flex;
  align-items: center;
}

.copy-btn {
  color: #ff6700;
  margin-left: 10px;
  font-size: 14px;
}

.link {
  color: #ff6700;
  text-decoration: underline;
}

.payment-section {
  background-color: #fff;
  padding: 15px;
  margin-top: 10px;
  border-bottom: 1px solid #f5f5f5;
}

.section-title {
  font-size: 16px;
  font-weight: bold;
  color: #333;
  margin-bottom: 15px;
}

.payment-methods {

}

.payment-method {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 15px;
}

.method-info {
  display: flex;
  align-items: center;
}

.method-icon {
  width: 24px;
  height: 24px;
  margin-right: 10px;
}

.method-name {
  font-size: 16px;
  color: #333;
}

.footer-buttons {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  display: flex;
  height: 50px;
  background-color: #fff;
  box-shadow: 0 -1px 3px rgba(0, 0, 0, 0.1);
}

.cancel-btn {
  flex: 1;
  height: 50px;
  line-height: 50px;
  background-color: #fff;
  color: #666;
  border: none;
  font-size: 16px;
  border-radius: 1rem;
}

.pay-btn {
  flex: 2;
  height: 50px;
  line-height: 50px;
  background-color: #ff6700;
  color: #fff;
  border: none;
  font-size: 16px;
}

.cancel-modal {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.5);
  display: flex;
  justify-content: center;
  align-items: center;
  z-index: 999;
}

.modal-content {
  background-color: #fff;
  width: 90%;
  border-radius: 8px;
  padding: 20px;
}

.modal-title {
  font-size: 18px;
  font-weight: bold;
  color: #333;
  margin-bottom: 20px;
  display: block;
}

.reason-list {
  margin-bottom: 20px;
}

.reason-item {
  display: flex;
  align-items: center;
  margin-bottom: 15px;
}

.reason-item text {
  margin-left: 10px;
  font-size: 16px;
  color: #333;
}

.modal-buttons {
  display: flex;
  justify-content: space-between;
}

.cancel-reason-btn {
  flex: 1;
  height: 40px;
  line-height: 40px;
  background-color: #fff;
  color: #666;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 16px;
  margin-right: 10px;
}

.confirm-reason-btn {
  flex: 1;
  height: 40px;
  line-height: 40px;
  background-color: #ff6700;
  color: #fff;
  border: none;
  border-radius: 4px;
  font-size: 16px;
}
.v-icon {
  font-size: 18px;
  margin-left: 6px;
  color: #999;
  vertical-align: middle;
  cursor: pointer;
}
.custom-modal {
  position: fixed;
  left: 0; right: 0; bottom: 0;
  top: 0;
  background: rgba(0,0,0,0.3);
  z-index: 9999;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}
.custom-modal-content {
  width: 100%;
  background: #fff;
  border-top-left-radius: 16px;
  border-top-right-radius: 16px;
  padding: 24px 20px 20px 20px;
  box-sizing: border-box;
  animation: slideUp 0.3s;
}
@keyframes slideUp {
  from { transform: translateY(100%);}
  to { transform: translateY(0);}
}
.custom-modal-header {
  display: flex;
  justify-content: center;
  align-items: center;
  position: relative;
  margin-bottom: 18px;
  height: 40px;
}
.custom-modal-title {
  font-size: 18px;
  font-weight: bold;
  flex: 1;
  text-align: center;
  z-index: 1;
  line-height: 40px;
}
.custom-modal-close {
  position: absolute;
  right: 4px;
  top: -8px;
  font-size: 22px;
  color: #999;
  padding: 0 2px;
  cursor: pointer;
  z-index: 2;
  height: 40px;
  line-height: 40px;
}
.reason-list {
  margin-bottom: 20px;
}
.reason-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
  padding: 0 2px;
}
.reason-text {
  font-size: 16px;
  color: #333;
}
.modal-buttons {
  display: flex;
  justify-content: space-between;
  gap: 16px;
}
.ellipse-btn {
  flex: 1;
  height: 40px;
  line-height: 40px;
  border-radius: 20px;
  font-size: 16px;
  border: none;
  background: #f5f5f5;
  color: #666;
  margin: 0;
}
.yellow-btn {
  background: #ffbe00;
  color: #fff;
}
.reason-list-margin {
  margin-top: 10px;
}
.product-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.v-icon.open {
  transform: rotate(180deg);
}
.price-item.total {
  user-select: none;
}
.price-label-v {
  display: flex;
  align-items: center;
  gap: 2px;
}
.copy-btn.black {
  color: #222;
}
.copy-sep {
  color: #ccc;
  margin: 0 4px;
}
.gray-link {
  color: #999;
}
.collapse-toggle {
  text-align: center;
  margin: 8px 0 0 0;
  cursor: pointer;
}
.collapse-text {
  color: #999;
  font-size: 14px;
}
.ad-banner {
  width: 100%;
  padding: 5px;
  display: flex;
  justify-content: center;
  margin-top: 1px;
  background: transparent;
  margin-bottom: 24px;
}
.ad-img {
  width: 95vw;
  height: 60px;
  border-radius: 30px / 50%;
  box-shadow: 0 2px 8px rgba(0,0,0,0.04);
  margin: 10px 0;
  object-fit: cover;
}
.footer-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  background: #fff;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  padding: 8px 10px;
  box-shadow: 0 -1px 3px rgba(0,0,0,0.06);
  z-index: 10;
}
.footer-btns-col {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  width: 100%;
}
.footer-icon-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  background: none;
  border: none;
  box-shadow: none;
  padding: 0;
  margin: 0;
}
.footer-icon {
  width: 18px;
  height: 18px;
}
.footer-icon-text {
  color: #333;
  font-size: 13px;
  margin-top: 1px;
}
.footer-btn-row {
  display: flex;
  align-items: center;
  gap: 6px;
}
.footer-btn {
  min-width: 90px;
  height: 38px;
  line-height: 1.2;
  border-radius: 19px;
  font-size: 15px;
  border: none;
  padding: 0 18px;
  box-shadow: none;
  white-space: normal;
  word-break: break-all;
  text-align: center;
  display: flex;
  align-items: center;
  justify-content: center;
}
.footer-btn.cancel {
  background: #f5f5f5;
  color: #333;
}
.footer-btn.pay {
  background: #ffbe00;
  color: #fff;
}
.logistics-card {
  background: linear-gradient(90deg, #fffbe6 0%, #fff9d6 100%);
  border-radius: 12rpx;
  margin: 24rpx 0 24rpx 0;
  padding: 24rpx 24rpx 12rpx 24rpx;
  box-shadow: 0 2rpx 8rpx rgba(0,0,0,0.04);
}
.logistics-header {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 18rpx;
  position: relative;
}
.logistics-company-icon {
  width: 36rpx;
  height: 36rpx;
  border-radius: 50%;
  background: #f5f5f5;
}
.logistics-company-name {
  font-size: 28rpx;
  font-weight: bold;
  color: #333;
}
.logistics-number {
  font-size: 24rpx;
  color: #888;
  margin-left: 12rpx;
}
.logistics-copy {
  font-size: 24rpx;
  color: #222;
  position: absolute;
  right: 0;
  top: 50%;
  transform: translateY(-50%);
  cursor: pointer;
}
.logistics-timeline {
  margin-left: 8rpx;
  border-left: 3rpx solid #f0f0f0;
  padding-left: 24rpx;
}
.timeline-item {
  display: flex;
  align-items: flex-start;
  margin-bottom: 24rpx;
  position: relative;
}
.timeline-dot {
  width: 16rpx;
  height: 16rpx;
  border-radius: 50%;
  background: #bbb;
  position: absolute;
  left: -32rpx;
  top: 4rpx;
}
.timeline-item.active .timeline-dot {
  background: #ffbe00;
  width: 20rpx;
  height: 20rpx;
  left: -34rpx;
  top: 2rpx;
}
.timeline-content {
  margin-left: 12rpx;
}
.timeline-status {
  font-size: 26rpx;
  color: #222;
  font-weight: 500;
}
.timeline-item.active .timeline-status {
  color: #ffbe00;
  font-weight: bold;
}
.timeline-time {
  font-size: 22rpx;
  color: #888;
  margin-top: 2rpx;
}
.logistics-toggle {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  cursor: pointer;
  margin-bottom: 8rpx;
  user-select: none;
}
.logistics-toggle-text {
  color: #888;
  font-size: 24rpx;
  margin-right: 4rpx;
}
.logistics-toggle-arrow {
  color: #888;
  font-size: 26rpx;
}
.logistics-toggle-bottom {
  justify-content: center;
  margin-top: 0;
  margin-bottom: 0;
}
.guarantee-text {
  color: #999;
  font-size: 12px;
  margin-left: 6px;
}
.seller-more-dropdown-mask {
  position: fixed;
  left: 0; right: 0; top: 0; bottom: 0;
  background: transparent;
  z-index: 10000;
}
.seller-more-dropdown {
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0,0,0,0.12);
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 0;
  min-width: 80px;
  max-width: 160px;
}
.seller-more-dropdown-item {
  width: 100%;
  color: #222;
  font-size: 16px;
  text-align: center;
  padding: 8px 0;
  border-bottom: none;
  background: #fff;
  border-radius: 12px;
  cursor: pointer;
}
@keyframes slideUpMenu {
  from { opacity: 0; transform: translateY(30px); }
  to { opacity: 1; transform: translateY(0); }
}
.animated-slide-up {
  animation: slideUpMenu 0.22s cubic-bezier(.4,0,.2,1);
}
.timeline-remark {
  color: #999;
  font-size: 22rpx;
  margin-top: 2rpx;
  max-width: 90vw;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  line-height: 1.4;
}

/* 退款处理弹窗样式 */
.refund-modal {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.5);
  display: flex;
  justify-content: center;
  align-items: center;
  z-index: 9999;
}

.refund-modal-content {
  background-color: #fff;
  border-radius: 16px;
  width: 80%;
  max-width: 320px;
  padding: 24px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.15);
}

.refund-modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.refund-modal-title {
  font-size: 18px;
  font-weight: bold;
  color: #333;
}

.refund-modal-close {
  font-size: 24px;
  color: #999;
  cursor: pointer;
  padding: 4px;
}

.refund-modal-body {
  margin-bottom: 24px;
}

.refund-modal-desc {
  font-size: 14px;
  color: #666;
  line-height: 1.5;
}

.refund-modal-buttons {
  display: flex;
  gap: 12px;
}

.refund-btn {
  flex: 1;
  height: 44px;
  border-radius: 22px;
  font-size: 16px;
  border: none;
  cursor: pointer;
}

.refund-btn.reject {
  background-color: #f5f5f5;
  color: #666;
}

.refund-btn.agree {
  background-color: #ffbe00;
  color: #fff;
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

/* 卖家同意退款弹窗 */
.agree-dialog { padding: 40rpx 36rpx 36rpx; width: 560rpx; }
.agree-dialog-title { font-size: 32rpx; font-weight: bold; text-align: center; margin-bottom: 32rpx; color: #333; }
.agree-amount-area { display: flex; align-items: baseline; justify-content: center; padding: 24rpx 0 20rpx; border-bottom: 2rpx solid #eee; }
.agree-amount-prefix { font-size: 40rpx; color: #333; font-weight: bold; margin-right: 8rpx; }
.agree-amount-input { width: 280rpx; font-size: 56rpx; color: #333; font-weight: bold; height: 80rpx; border: none; background: transparent; text-align: center; }
.agree-origin { font-size: 24rpx; color: #999; text-align: center; margin-top: 16rpx; }
.agree-tip { color: #ff9500; font-size: 24rpx; text-align: center; margin-top: 8rpx; }
.agree-dialog-btns { display: flex; margin-top: 36rpx; gap: 20rpx; }
.agree-btn { flex: 1; height: 76rpx; line-height: 76rpx; border-radius: 38rpx; font-size: 28rpx; text-align: center; border: none; }
.agree-btn::after { border: none; }
.agree-btn.cancel { background: #f5f5f5; color: #666; }
.agree-btn.confirm { background: linear-gradient(135deg, #ff9500, #ff6700); color: #fff; }
</style>
