<template>
  <view class="refund-page-root">
    <scroll-view scroll-y class="wallet-outer-scroll"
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
  <!-- 子筛选栏 -->
  <view class="sub-filter-bar">
    <view v-for="(opt, idx) in subFilterOptions" :key="idx"
        class="sub-filter-item" :class="{active: subFilter === idx}"
        @click="switchSubFilter(idx)">
      <text>{{ opt.label }}</text>
    </view>
  </view>
  <view class="order-list">
    <view
        v-for="(order, index) in orderList"
        :key="order.id"
        class="order-item"
        @click="goToOrderDetail(order)"
    >
      <!-- 店铺信息 -->
      <view class="shop-header">
        <!-- 实物订单: 卖家头像+昵称，可跳转店铺 -->
        <template v-if="order.orderType === 1 || order.orderType === 9">
          <view class="shop-link" @click.stop="goToShop(order)">
            <image v-if="order.shopAvatar && order.shopAvatar !== 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png'" class="shop-avatar" :src="order.shopAvatar" mode="aspectFill"></image>
            <view v-else class="shop-avatar-icon seller-avatar">
              <text class="avatar-text">{{ getAvatarText(order.sellerName || '商') }}</text>
            </view>
            <text class="shop-name-text">{{ order.sellerName }}</text>
          </view>
        </template>
        <!-- 会员订单 -->
        <template v-else-if="order.orderType === 2">
          <view class="shop-avatar-icon vip-avatar">
            <text class="avatar-text">V</text>
          </view>
          <text class="shop-name">会员订单</text>
        </template>
        <!-- 代理商订单 -->
        <template v-else-if="order.orderType === 3">
          <view class="shop-avatar-icon agent-avatar">
            <text class="avatar-text">代</text>
          </view>
          <text class="shop-name">代理商订单</text>
        </template>
        <!-- 其他类型 -->
        <template v-else>
          <image class="shop-avatar" src="https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png" mode="aspectFill"></image>
          <text class="shop-name">{{ order.sellerName || '商家' }}</text>
        </template>
        <text class="order-status"
              :style="{background:statusBg[order.status] }"
        >{{ order.status }}</text
        >
      </view>

      <!-- 商品信息 -->
      <view class="product-item">
        <image :src="orderPoster(order.productImage)" @error="onOrderPosterError(order.productImage)" class="product-image"></image>
        <view class="product-info">
          <text class="product-title">{{ order.productTitle }}</text>
          <text class="product-spec"
          >规格: {{ order.spec || order.color ? [order.spec, order.color].filter(Boolean).join(' ') : '默认规格' }}</text
          >
          <view class="product-price">
            <text>¥{{ order.price }}</text>
            <text class="product-count">x{{ order.count }}</text>
          </view>
        </view>
      </view>

      <!-- 订单信息 -->
      <!-- <view class="order-info">
        <text>订单号: {{order.orderNo}}</text>
      </view> -->

      <!-- 退款状态 -->
      <view class="refund-status">
        <text class="status-label">退款状态:</text>
        <text class="status-value">{{ order.refundStatus }}</text>
      </view>

      <!-- 订单总价 -->
      <view class="order-total">
        <text>共{{ order.count }}件商品 合计:</text>
        <text class="total-price">¥{{ order.totalPrice }}</text>
      </view>

      <!-- 操作按钮 -->
      <view class="action-btns" @click.stop>
        <!-- ==================== 买家操作按钮 ==================== -->
        <template v-if="!isSeller">
          <!-- 退款申请中(5)/退货申请中(8): 查看详情、取消申请、联系商家、申请介入 -->
          <template v-if="order.orderStatus === 5 || order.orderStatus === 8">
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
            <view>
              <button class="btn ghost" @click="cancelRefund(order)">
                取消申请
              </button>
            </view>
            <!-- <view>
              <button class="btn ghost" @click="applyIntervention(order)">
                申请介入
              </button>
            </view> -->
          </template>

          <!-- 退货中(9): 查看详情、填写退货物流 -->
          <template v-else-if="order.orderStatus === 9">
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
            <view>
              <button class="btn primary" @click="fillReturnLogistics(order)">
                填写物流
              </button>
            </view>
          </template>

          <!-- 退款中(6)/退货退款中(10): 查看详情（等待系统处理） -->
          <template v-else-if="order.orderStatus === 6 || order.orderStatus === 10">
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
          </template>

          <!-- 已退款(7)/退货完成(11): 查看详情 -->
          <template v-else-if="order.orderStatus === 7 || order.orderStatus === 11">
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
          </template>

          <!-- 平台介入中(12)/平台判决中(13)/平台判决完成(14): 查看介入详情 -->
          <template v-else-if="order.orderStatus >= 12 && order.orderStatus <= 14">
            <view>
              <button class="btn primary" @click="viewIntervention(order)">
                查看介入
              </button>
            </view>
          </template>

          <!-- 其他状态: 默认显示查看详情 -->
          <template v-else>
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
          </template>
        </template>

        <!-- ==================== 卖家操作按钮 ==================== -->
        <template v-else>
          <!-- 退款申请中(5): 同意退款、拒绝退款 -->
          <template v-if="order.orderStatus === 5">
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
            <view>
              <button class="btn primary" @click="agreeRefund(order)">
                同意退款
              </button>
            </view>
            <view>
              <button class="btn ghost" @click="rejectRefund(order)">
                拒绝退款
              </button>
            </view>
          </template>

          <!-- 退货申请中(8): 同意退货、拒绝退货 -->
          <template v-else-if="order.orderStatus === 8">
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
            <view>
              <button class="btn primary" @click="agreeReturn(order)">
                同意退货
              </button>
            </view>
            <view>
              <button class="btn ghost" @click="rejectReturn(order)">
                拒绝退货
              </button>
            </view>
          </template>

          <!-- 退货中(9): 等待买家退货 -->
          <template v-else-if="order.orderStatus === 9">
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
            <view>
              <button class="btn ghost" @click="viewReturnLogistics(order)">
                查看物流
              </button>
            </view>
          </template>

          <!-- 退货退款中(10): 确认收货 -->
          <template v-else-if="order.orderStatus === 10">
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
            <view>
              <button class="btn primary" @click="confirmReturnReceipt(order)">
                确认收货
              </button>
            </view>
          </template>

          <!-- 退款中(6): 等待系统退款 -->
          <template v-else-if="order.orderStatus === 6">
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
          </template>

          <!-- 已退款(7)/退货完成(11): 查看详情 -->
          <template v-else-if="order.orderStatus === 7 || order.orderStatus === 11">
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
          </template>

          <!-- 平台介入中(12)/平台判决中(13)/平台判决完成(14): 查看介入详情 -->
          <template v-else-if="order.orderStatus >= 12 && order.orderStatus <= 14">
            <view>
              <button class="btn primary" @click="viewIntervention(order)">
                查看介入
              </button>
            </view>
          </template>

          <!-- 其他状态: 默认显示查看详情 -->
          <template v-else>
            <view>
              <button class="btn ghost" @click="viewDetail(order)">
                查看详情
              </button>
            </view>
          </template>
        </template>
      </view>
    </view>

    <!-- 空状态 -->
    <EmptyState
      v-if="orderList.length === 0 && !loading"
      icon-type="empty-order"
      text="暂无退款/退货订单"
      description="您的退款退货记录会在这里显示"
    />

    <!-- 加载更多 -->
    <view v-if="loading" class="loading-more">
      <text class="loading-text">加载中...</text>
    </view>

    <!-- 没有更多数据 -->
    <view v-if="!hasMore && orderList.length > 0" class="no-more">
      <text class="no-more-text">没有更多数据了</text>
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

  </scroll-view>
  </view>
</template>

<script>
import orderPostersMixin from '@/utils/orderPosters.js';
import EmptyState from '@/subpages/order/components/EmptyState/EmptyState.vue';
import { imageUtil } from '@/utils/imageUtil.js';
import contactMixin from '@/mixins/contactMixin.js';
import { getCurrentUserId } from '@/utils/contact.js';

export default {
  mixins: [orderPostersMixin],
  components: {
    EmptyState
  },
  mixins: [contactMixin],
  props: {
    active: {
      type: Boolean,
      default: false
    }
  },
  data() {
    return {
      refundList: [],
      refreshing: false,
      loading: false,
      page: 1,
      pageSize: 10,
      hasMore: true,
      subFilter: 0,
      subFilterOptions: [
        { label: '全部', statusList: null },
        { label: '已退款', statusList: '7,11' },
        { label: '退款申请中', statusList: '5,6,8,9,10' },
        { label: '客服介入', statusList: '12,13,14' }
      ]
    }
  },
  computed: {
    isSeller() {
      // 从Vuex store获取卖家状态，与其他订单页面保持一致
      return this.$store.state.isSeller;
    },
    orderList() {
      // 映射refundList为orderList以保持模板兼容
      return this.refundList;
    },
    statusBg() {
      return {
        '待付款': "#F1442F",
        '待发货': "#3396F7",
        '已发货': "#4FAE46",
        '已完成': "#FC9900",
        '已取消': "#BDBDBD",
        '退款申请中': "#FF9800",
        '退款中': "#FF9800",
        '已退款': "#4CAF50",
        '退货申请中': "#FF6B35",
        '退货中': "#FF6B35",
        '退货退款中': "#FF6B35",
        '退货完成': "#4CAF50",
        '平台介入中': "#9C27B0",
        '平台判决中': "#9C27B0",
        '平台判决完成': "#673AB7",
        '交易关闭': "#607D8B",
        '超时取消': "#BDBDBD",
        '申请中': "#FF9800",
        '已同意': "#4CAF50",
        '已拒绝': "#F44336"
      };
    },
  },
  mounted() {
    if (this.active) {
      this.loadRefunds();
    }
  },
  watch: {
    active(val) {
      if (val) {
        this.page = 1;
        this.hasMore = true;
        this.loadRefunds();
      }
    }
  },
  methods: {
    getAvatarText(name) {
      if (!name) return '商';
      return String(name).substring(0, 1);
    },
    switchSubFilter(idx) {
      if (this.subFilter === idx) return;
      this.subFilter = idx;
      this.page = 1;
      this.refundList = [];
      this.hasMore = true;
      this.loadRefunds();
    },
    // 加载退款订单列表
    async loadRefunds() {
      if (this.loading) return;

      this.loading = true;

      try {
        // 调用订单列表接口，查询所有有退款记录的订单
        const filterOpt = this.subFilterOptions[this.subFilter];
        const params = {
          page: this.page,
          size: this.pageSize,
          queryType: this.isSeller ? 'seller' : 'buyer',
          hasRefund: true
        };
        if (filterOpt.statusList) {
          params.orderStatusList = filterOpt.statusList;
        }
        const res = await this.$get('/order/list', params);

        if (res.code === 200 && res.data) {
          const data = res.data;

          // 格式化订单数据（和其他页签保持一致）
          const formattedOrders = (data.items || data.records || []).map(order => {
            const firstItem = order.items && order.items.length > 0 ? order.items[0] : {};
            return {
              id: order.id,
              orderNo: order.orderNo,
              sellerId: order.sellerId,
              sellerName: order.sellerName || (firstItem.sellerNickname || '商家'),
              shopAvatar: imageUtil.getImageUrl(order.sellerAvatar || firstItem.sellerAvatar) || 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png',
              productImage: this.getOrderProductImage(order, firstItem),
              productTitle: firstItem.productName || '商品',
              spec: firstItem.productSpec || '',
              color: '',
              price: firstItem.unitPrice || 0,
              count: firstItem.quantity || 1,
              totalPrice: order.totalAmount || 0,
              status: this.getRefundStatusText(order.orderStatus),
              orderStatus: order.orderStatus,
              orderType: order.orderType || 1,
              refundNo: order.refundNo || '',
              refundAmount: order.refundAmount || order.totalAmount || 0,
              refundStatus: order.refundReason || order.cancelReason || '',
              createTime: order.createTime || ''
            };
          });

          if (this.page === 1) {
            this.refundList = formattedOrders;
          } else {
            this.refundList = [...this.refundList, ...formattedOrders];
          }

          const totalCount = parseInt(data.total) || 0;
          const pageSize = data.size || this.pageSize;
          const currentPage = data.page || data.current || this.page;
          this.hasMore = currentPage < Math.ceil(totalCount / pageSize);

        } else {
          uni.showToast({ title: res.message || '获取订单列表失败', icon: 'none' });
        }
      } catch (err) {
        console.error('获取退款订单列表失败:', err);
        uni.showToast({ title: '网络错误，请稍后重试', icon: 'none' });
      } finally {
        this.loading = false;
        this.refreshing = false;
      }
    },

    // 根据订单类型获取商品图片
    getOrderProductImage(order, firstItem) {
      const orderType = order.orderType || 1;
      if (orderType === 1) {
        return this.parseProductImage(firstItem.productImage);
      }
      const packageImg = firstItem.packageImage || order.packageImage || firstItem.productImage;
      if (packageImg) {
        return this.parseProductImage(packageImg);
      }
      if (orderType === 2 || orderType === 4 || orderType === 6) {
        return '/static/mine/vip-icon.png';
      }
      if (orderType === 3 || orderType === 5) {
        return '/static/mine/vip-icon.png';
      }
      return 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png';
    },

    // 解析商品图片
    parseProductImage(imageStr) {
      if (!imageStr) return 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png';
      try {
        if (imageStr.startsWith('[')) {
          const images = JSON.parse(imageStr);
          if (Array.isArray(images) && images.length > 0) {
            return imageUtil.getImageUrl(images[0]);
          }
          return 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png';
        }
        return imageUtil.getImageUrl(imageStr);
      } catch (e) {
        return imageStr;
      }
    },

    // 将订单状态码转换为文本
    getRefundStatusText(statusCode) {
      const statusMap = {
        5: '退款申请中',
        6: '退款中',
        7: '已退款',
        8: '退货申请中',
        9: '退货中',
        10: '退货退款中',
        11: '退货完成',
        12: '平台介入中',
        13: '平台判决中',
        14: '平台判决完成'
      };
      return statusMap[statusCode] || '处理中';
    },

    // 下拉刷新
    onRefresh() {
      this.refreshing = true;
      this.page = 1;
      this.refundList = [];
      this.loadRefunds();
    },

    // 加载更多
    onLoadMore() {
      if (!this.hasMore || this.loading) return;
      this.page++;
      this.loadRefunds();
    },

    viewDetail(order) {
      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${order.orderNo}`,
      });
    },
    viewOrderDetail(order) {
      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${order.orderNo}`,
      });
    },
    goToOrderDetail(order) {
      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${order.orderNo}`,
      });
    },
    cancelRefund(order) {
      uni.showModal({
        title: "提示",
        content: "确认要取消退款申请吗？",
        success: async (res) => {
          if (res.confirm) {
            try {
              const result = await this.$post(`/order/refund/cancel?refundNo=${order.refundNo}`);

              if (result.code === 200) {
                uni.showToast({ title: "已取消申请", icon: "success" });
                // 重新加载列表
                this.page = 1;
                this.refundList = [];
                this.loadRefunds();
              } else {
                uni.showToast({ title: result.message || '取消失败', icon: 'none' });
              }
            } catch (err) {
              console.error('取消退款失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            }
          }
        },
      });
    },
    contactSeller(order) {
      const targetUserId = order.sellerId;
      this.openContactOptions(targetUserId);
    },
    // 卖家同意退款 - 通过事件通知父页面弹出弹窗
    agreeRefund(order) {
      this.$emit('agree-refund', order);
    },
    // 卖家拒绝退款（状态5）- 弹窗填写原因后调用API
    rejectRefund(order) {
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
              const result = await this.$post('/order/refund/seller/reject', {
                refundNo: order.refundNo,
                response: reason
              });
              if (result.code === 200) {
                uni.showToast({ title: "已拒绝退款", icon: "success" });
                this.page = 1;
                this.refundList = [];
                this.loadRefunds();
              } else {
                uni.showToast({ title: result.message || '操作失败', icon: 'none' });
              }
            } catch (err) {
              console.error('拒绝退款失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            }
          }
        },
      });
    },
    // 同意退货（状态8）- 直接调用API
    agreeReturn(order) {
      uni.showModal({
        title: "同意退货",
        content: "确认同意此退货申请吗？买家将在收到通知后寄回商品。",
        success: async (res) => {
          if (res.confirm) {
            try {
              const result = await this.$post('/order/refund/seller/agree', {
                refundNo: order.refundNo,
                response: '同意退货'
              });
              if (result.code === 200) {
                uni.showToast({ title: "已同意退货", icon: "success" });
                this.page = 1;
                this.refundList = [];
                this.loadRefunds();
              } else {
                uni.showToast({ title: result.message || '操作失败', icon: 'none' });
              }
            } catch (err) {
              console.error('同意退货失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            }
          }
        },
      });
    },
    // 拒绝退货（状态8）- 弹窗填写原因后调用API
    rejectReturn(order) {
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
              const result = await this.$post('/order/refund/seller/reject', {
                refundNo: order.refundNo,
                response: reason
              });
              if (result.code === 200) {
                uni.showToast({ title: "已拒绝退货", icon: "success" });
                this.page = 1;
                this.refundList = [];
                this.loadRefunds();
              } else {
                uni.showToast({ title: result.message || '操作失败', icon: 'none' });
              }
            } catch (err) {
              console.error('拒绝退货失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            }
          }
        },
      });
    },
    // 买家填写退货物流（状态9）- 使用已存在的 returnShipping 页面
    fillReturnLogistics(order) {
      if (order.refundNo) {
        uni.navigateTo({
          url: `/subpages/order/others/returnShipping?refundNo=${order.refundNo}`,
        });
      } else {
        uni.showToast({ title: '退款单号异常', icon: 'none' });
      }
    },
    // 卖家查看退货物流（状态9）
    viewReturnLogistics(order) {
      uni.navigateTo({
        url: `/subpages/order/others/logisticsDetail?orderNo=${order.orderNo}&type=return`,
      });
    },
    // 卖家确认收到退货（状态10）- 调用新API
    async confirmReturnReceipt(order) {
      uni.showModal({
        title: "确认收货",
        content: "请确认已收到买家退回的商品，确认后将自动退款给买家。",
        success: async (res) => {
          if (res.confirm) {
            try {
              const result = await this.$post(`/order/refund/seller/confirmReturn?refundNo=${order.refundNo}`);
              if (result.code === 200) {
                uni.showToast({ title: "确认成功，退款中", icon: "success" });
                // 重新加载列表
                this.page = 1;
                this.refundList = [];
                this.loadRefunds();
              } else {
                uni.showToast({ title: result.message || '操作失败', icon: 'none' });
              }
            } catch (err) {
              console.error('确认收货失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            }
          }
        },
      });
    },
    // 申请平台介入
    applyIntervention(order) {
      uni.navigateTo({
        url: `/subpages/order/interventionApply/interventionApply?orderNo=${order.orderNo}`,
      });
    },
    // 查看介入详情
    viewIntervention(order) {
      uni.navigateTo({
        url: `/subpages/order/interventionDetail/interventionDetail?orderNo=${order.orderNo}`,
      });
    },
    viewReturnedGoods(order) {
      uni.navigateTo({
        url: `/subpages/order/others/returnedGoods?orderId=${order.orderNo}`,
      });
    },
    viewSellerAgreeReturn(order) {
      uni.navigateTo({
        url: `/subpages/order/others/sellerAgreeReturn?orderId=${order.orderNo}`,
      });
    },
    // 跳转到卖家店铺
    goToShop(order) {
      if (order.sellerId) {
        uni.navigateTo({
          url: `/subpages/user/user?userId=${order.sellerId}`
        });
      }
    }
  },
};
</script>

<style lang="scss" scoped>
.refund-page-root {
  height: 100vh;
  overflow: hidden;
}
.sub-filter-bar {
  display: flex;
  padding: 16rpx 20rpx;
  background: #fff;
  gap: 16rpx;
}
.sub-filter-item {
  padding: 8rpx 24rpx;
  border-radius: 24rpx;
  font-size: 24rpx;
  color: #666;
  background: #f5f5f5;
}
.sub-filter-item.active {
  color: #ff6700;
  background: #fff4ec;
  font-weight: bold;
}
.order-list {
  height: 100vh;
  background-color: #f7f7f7;
  padding: 20rpx;
  box-sizing: border-box;
}

.order-item {
  background-color: #fff;
  border-radius: 16rpx;
  margin-bottom: 20rpx;
  padding: 24rpx;
  box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
}

.shop-header {
  display: flex;
  align-items: center;
  padding-bottom: 20rpx;
  border-bottom: 1rpx solid #f5f5f5;
  margin-bottom: 20rpx;
}

.shop-avatar {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  margin-right: 16rpx;
  flex-shrink: 0;
}

.shop-avatar-default {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  background: #f5f5f5;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 16rpx;
  flex-shrink: 0;
}

.shop-name {
  font-size: 28rpx;
  color: #333;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-right: 16rpx;
}

.shop-link {
  display: flex;
  align-items: center;
  flex: 1;
  min-width: 0;
  gap: 8rpx;
}

.shop-name-text {
  font-size: 28rpx;
  color: #333;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.shop-avatar-icon {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  margin-right: 16rpx;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;

  .avatar-text {
    font-size: 22rpx;
    font-weight: bold;
    color: #fff;
  }
}

.seller-avatar {
  background: linear-gradient(135deg, #4A9FF5, #3576F5);
}

.vip-avatar {
  background: linear-gradient(135deg, #FFB800, #FF8C00);
}

.agent-avatar {
  background: linear-gradient(135deg, #6C5CE7, #A78BFA);
}

.order-status {
  font-size: 26rpx;
  color: #fff;
  padding: 5rpx 20rpx;
  border-radius: 30rpx;
  flex-shrink: 0;
  white-space: nowrap;
}

.product-item {
  display: flex;
  margin-bottom: 24rpx;
}

.product-image {
  width: 160rpx;
  height: 160rpx;
  border-radius: 8rpx;
  margin-right: 20rpx;
}

.product-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.product-title {
  font-size: 28rpx;
  color: #333;
  line-height: 1.4;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.product-spec {
  font-size: 24rpx;
  color: #999;
  margin-top: 8rpx;
}

.product-price {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 12rpx;
}

.product-price text {
  font-size: 28rpx;
  color: #ff5500;
  font-weight: bold;
}

.product-count {
  color: #999;
  font-weight: normal;
}

.order-info {
  padding: 15rpx 0;
  border-top: 1rpx solid #f5f5f5;
  border-bottom: 1rpx solid #f5f5f5;
  margin: 15rpx 0;
  font-size: 26rpx;
  color: #666;
}

.refund-status {
  padding: 20rpx 0;
  border-bottom: 1rpx solid #f5f5f5;
  margin-bottom: 20rpx;
  font-size: 26rpx;

  .status-label {
    color: #666;
  }

  .status-value {
    color: #ff7d00;
    font-weight: bold;
  }
}

.order-total {
  text-align: right;
  font-size: 26rpx;
  color: #666;
  padding: 20rpx 0;
  margin-bottom: 20rpx;
}

.total-price {
  font-weight: bold;
  color: #ff5500;
  margin-left: 10rpx;
}

.order-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
}
.action-btns {
  display: flex;
  justify-content: flex-end;
  border-top: 1rpx solid #f5f5f5;
  padding: 20rpx 24rpx;
  gap: 16rpx;

  .btn {
    margin: 0;
    height: 60rpx;
    line-height: 58rpx;
    padding: 0 28rpx;
    border-radius: 30rpx;
    font-size: 26rpx;
    white-space: nowrap;
    box-sizing: border-box;

    &.primary {
      background: linear-gradient(135deg, #ff9500, #ff6700);
      color: #fff;
      border: none;
    }
    &.default {
      background: #fff;
      color: #ff6700;
      border: 1rpx solid #ff6700;
    }
    &.ghost {
      background: #fff;
      color: #666;
      border: 1rpx solid #dcdee0;
    }
  }
}

.loading-more {
  text-align: center;
  padding: 30rpx 0;
}

.loading-text {
  font-size: 26rpx;
  color: #999;
}

.no-more {
  text-align: center;
  padding: 30rpx 0;
}

.no-more-text {
  font-size: 26rpx;
  color: #999;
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
