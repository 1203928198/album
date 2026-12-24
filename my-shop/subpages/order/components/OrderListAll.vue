<template>
  <view class="order-container">
    <scroll-view
      scroll-y
      class="order-scroll"
      :style="{ height: scrollHeight + 'px' }"
      @scrolltolower="loadMore"
      :refresher-enabled="_refresherEnabled"
      <!-- #ifdef APP-PLUS -->
      :refresher-default-style="_appRefreshStyle"
      <!-- #endif -->
      :refresher-triggered="refreshTriggered"
      @refresherrefresh="onScrollViewRefresh"
    >
    <!-- #ifdef APP-PLUS -->
    <view v-if="refreshTriggered" class="app-refresh-indicator">
      <view class="app-refresh-dot"></view>
      <view class="app-refresh-dot"></view>
      <view class="app-refresh-dot"></view>
    </view>
    <!-- #endif -->
      <view
        v-for="(order, index) in orderList"
        :key="order.id"
        class="order-card"
        @click="goToOrderDetail(order)"
      >
        <view class="shop-header1">
			<template v-if="order.orderType === 1 || order.orderType === 9">
			  <view v-if="isSeller" class="shop-link">
			    <image v-if="order.buyerAvatar && order.buyerAvatar !== 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png'" class="shop-avatar" :src="order.buyerAvatar" mode="aspectFill"></image>
			    <view v-else class="shop-avatar-icon seller-avatar">
			      <text class="avatar-text">{{ getAvatarText(order.buyerName) }}</text>
			    </view>
			    <text class="shop-name-text">{{ order.buyerName }}</text>
			  </view>
			  <view v-else class="shop-link" @click.stop="goToShop(order)">
			    <image v-if="order.shopAvatar && order.shopAvatar !== 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png'" class="shop-avatar" :src="order.shopAvatar" mode="aspectFill"></image>
			    <view v-else class="shop-avatar-icon seller-avatar">
			      <text class="avatar-text">{{ getAvatarText(order.sellerName || '商') }}</text>
			    </view>
			    <text class="shop-name-text">{{ order.sellerName }}</text>
			  </view>
			</template>
          <template v-else-if="order.orderType === 2">
            <view class="shop-avatar-icon vip-avatar">
              <text class="avatar-text">V</text>
            </view>
            <text class="shop-name">会员订单</text>
          </template>
          <template v-else-if="order.orderType === 3">
            <view class="shop-avatar-icon agent-avatar">
              <text class="avatar-text">代</text>
            </view>
            <text class="shop-name">代理商订单</text>
          </template>
          <template v-else>
            <image class="shop-avatar" src="https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png" mode="aspectFill"></image>
            <text class="shop-name">{{ order.sellerName || '商家' }}</text>
          </template>
          <text
            class="order-status"
            :style="{background:statusBg[order.status] }"
            >{{ order.status }}</text
          >
        </view>
        <view class="product-box">
          <image :src="order.orderType === 9 ? '/static/qrcode.png' : orderPoster(order.productImage)" @error="onOrderPosterError(order.productImage)" class="product-img"></image>
          <view class="product-detail">
            <text class="product-title">{{ order.productTitle }}</text>
            <text class="product-spec"
              >规格: {{ order.spec || order.color ? [order.spec, order.color].filter(Boolean).join(' ') : '默认规格' }}</text
            >
            <view class="price-line">
              <text class="price">{{ $formatPrice(order.price) }}</text>
              <text class="quantity">x{{ order.count }}</text>
            </view>
            <text v-if="order.identityRequired" class="identity-badge">
              实名 {{ order.buyerRealName || '已填写' }}{{ order.buyerIdCardMasked ? ' ' + order.buyerIdCardMasked : '' }}
            </text>
          </view>
        </view>

        <view class="total-line">
          <text>共{{ order.count }}件商品 合计:</text>
          <text class="total-price">{{ $formatPrice(order.totalPrice) }}</text>
        </view>

        <view class="action-btns" @click.stop>
          <template v-if="!isSeller">
            <button
              v-if="order.status === '待付款'"
              class="btn ghost"
              @click="showMoreActions(order)"
            >
              更多
            </button>
            <button
              v-if="order.status === '待付款' && (!order.orderType || order.orderType === 1)"
              class="btn ghost"
              @click="reorder(order)"
            >
              再来一单
            </button>
            <button
              v-if="order.status === '待付款'"
              class="btn primary"
              @click="payOrder(order)"
            >
              立即支付
            </button>
            <button
              v-if="order.status === '待发货' || order.status === '待自提'"
              class="btn ghost"
              @click="applyRefund(order)"
            >
              申请退款
            </button>
            <!-- 自提订单买家端不展示快递「确认收货/申请售后」 -->
            <button
              v-if="order.status === '已发货' && order.deliveryType !== 'pickup'"
              class="btn ghost"
              @click="applyRefund(order)"
            >
              申请售后
            </button>
            <button
              v-if="order.status === '已发货' && order.deliveryType !== 'pickup'"
              class="btn primary"
              @click="confirmReceipt(order)"
            >
              确认收货
            </button>
            <button
              v-if="order.status === '已完成' || order.status === '自提完成'"
              class="btn ghost"
              @click="viewOrderDetail(order)"
            >
              订单详情
            </button>
            <button
              v-if="(order.status === '已完成' || order.status === '自提完成') && (!order.orderType || order.orderType === 1)"
              class="btn primary"
              @click="buyAgain(order)"
            >
              再次购买
            </button>
            <template v-if="order.status === '退款申请中' || order.status === '退货申请中'">
              <template v-if="order.refundStatus === 6">
                <button
                  class="btn ghost"
                  @click="viewRefundDetail(order)"
                >
                  售后详情
                </button>
                <button
                  class="btn ghost"
                  @click="applyIntervention(order)"
                >
                  申请介入
                </button>
                <button
                  class="btn ghost"
                  @click="cancelRefund(order)"
                >
                  撤销售后
                </button>
              </template>
              <template v-else>
                <button
                  class="btn ghost"
                  @click="viewRefundDetail(order)"
                >
                  售后详情
                </button>
                <button
                  class="btn ghost"
                  @click="cancelRefund(order)"
                >
                  撤销售后
                </button>
              </template>
            </template>
            <button
              v-if="order.orderStatus === 9"
              class="btn ghost"
              @click="viewRefundDetail(order)"
            >
              售后详情
            </button>
            <button
              v-if="order.orderStatus === 9"
              class="btn primary"
              @click="fillReturnLogistics(order)"
            >
              {{ order.returnExpressNo ? '修改物流单号' : '填写物流' }}
            </button>
            <button
              v-if="isRefundDetailStatus(order.status)"
              class="btn ghost"
              @click="viewRefundDetail(order)"
            >
              售后详情
            </button>
            <button
              v-if="order.status === '平台介入中' || order.status === '平台判决中' || order.status === '平台判决完成'"
              class="btn primary"
              @click="viewIntervention(order)"
            >
              查看介入
            </button>
            <button
              v-if="order.status === '部分退款'"
              class="btn ghost"
              @click="viewRefundDetail(order)"
            >
              售后详情
            </button>
            <button
              v-if="order.status === '部分退款'"
              class="btn ghost"
              @click="applyRefund(order)"
            >
              申请售后
            </button>
          </template>

          <template v-else>
            <button
              v-if="order.status === '待付款'"
              class="btn ghost"
              @click="viewOrderDetail(order)"
            >
              订单详情
            </button>
            <button
              v-if="order.status === '待发货' || order.status === '待自提'"
              class="btn primary"
              @click="order.deliveryType === 'pickup' || order.status === '待自提' ? verifyPickupOrder(order) : shipOrder(order)"
            >
              {{ (order.deliveryType === 'pickup' || order.status === '待自提') ? '核销自提' : '去发货' }}
            </button>
            <button
              v-if="order.status === '已发货'"
              class="btn ghost"
              @click="viewLogistics(order)"
            >
              查看物流
            </button>
            <button
              v-if="order.status === '已发货'"
              class="btn ghost"
              @click="editLogistics(order)"
            >
              修改物流
            </button>
            <button
              v-if="order.status === '已完成'"
              class="btn ghost"
              @click="viewOrderDetail(order)"
            >
              订单详情
            </button>
            <button
              v-if="order.status === '退款申请中'"
              class="btn ghost"
              @click="viewRefundDetail(order)"
            >
              售后详情
            </button>
            <button
              v-if="order.status === '退款申请中' && order.refundType === 2 && order.refundStatus !== 6"
              class="btn primary"
              @click="agreeRefund(order)"
            >
              同意退货
            </button>
            <button
              v-if="order.status === '退款申请中' && order.refundType !== 2 && order.refundStatus !== 6"
              class="btn primary"
              @click="agreeRefund(order)"
            >
              同意退款
            </button>
            <button
              v-if="order.status === '退款申请中' && order.refundType === 2 && order.refundStatus !== 6"
              class="btn ghost"
              @click="rejectRefund(order)"
            >
              拒绝退货
            </button>
            <button
              v-if="order.status === '退款申请中' && order.refundType !== 2 && order.refundStatus !== 6"
              class="btn ghost"
              @click="rejectRefund(order)"
            >
              拒绝退款
            </button>
            <button
              v-if="order.status === '退货申请中'"
              class="btn ghost"
              @click="viewRefundDetail(order)"
            >
              售后详情
            </button>
            <button
              v-if="order.status === '退货申请中'"
              class="btn primary"
              @click="agreeReturn(order)"
            >
              同意退货
            </button>
            <button
              v-if="order.status === '退货申请中'"
              class="btn ghost"
              @click="rejectReturn(order)"
            >
              拒绝退货
            </button>
            <button
              v-if="order.orderStatus === 9"
              class="btn ghost"
              @click="viewRefundDetail(order)"
            >
              售后详情
            </button>
            <button
              v-if="order.orderStatus === 9"
              class="btn ghost"
              @click="viewReturnLogistics(order)"
            >
              查看物流
            </button>
            <button
              v-if="order.orderStatus === 9 && order.returnExpressNo"
              class="btn primary"
              @click="confirmReturnReceipt(order)"
            >
              确认收货
            </button>
            <button
              v-if="order.status === '退货退款中'"
              class="btn ghost"
              @click="viewRefundDetail(order)"
            >
              售后详情
            </button>
            <button
              v-if="isRefundDetailStatus(order.status)"
              class="btn ghost"
              @click="viewRefundDetail(order)"
            >
              售后详情
            </button>
            <button
              v-if="order.status === '部分退款'"
              class="btn ghost"
              @click="viewRefundDetail(order)"
            >
              售后详情
            </button>
            <button
              v-if="order.status === '平台介入中' || order.status === '平台判决中' || order.status === '平台判决完成'"
              class="btn primary"
              @click="viewIntervention(order)"
            >
              查看介入
            </button>
          </template>

          <button
            v-if="order.status === '已取消' || order.status === '超时取消' || order.status === '交易关闭'"
            class="btn ghost"
            @click="deleteOrder(order)"
          >
            删除订单
          </button>
        </view>
      </view>

      <view class="load-more" v-if="hasMore">
        <text>{{ loading ? "正在加载..." : "上拉加载更多" }}</text>
      </view>

      <EmptyState
        v-if="orderList.length === 0 && !loading"
        icon-type="empty-order"
        text="暂无订单记录"
        description="您的订单会在这里显示"
        show-button
        button-text="去逛逛"
        @action="goToIndex"
      />
    </scroll-view>

  </view>
</template>

<script>
import orderPostersMixin from '@/utils/orderPosters.js';
import EmptyState from '@/subpages/order/components/EmptyState/EmptyState.vue';
import { imageUtil } from '@/utils/imageUtil.js';

export default {
  mixins: [orderPostersMixin],
  components: {
    EmptyState
  },
  props: {
    active: {
      type: Boolean,
      default: false
    },
    keyword: {
      type: String,
      default: ''
    },
    /** 按商品过滤（商家开单「购买记录」） */
    productId: {
      type: [String, Number],
      default: null
    }
  },
  computed: {
    isSeller() {
      return this.$store.state.isSeller;
    },
    statusBg() {
      return {
        '待付款': "#F1442F",
        '待发货': "#3396F7",
        '待自提': "#3396F7",
        '已发货': "#4FAE46",
        '自提完成': "#4FAE46",
        '已完成': "#FC9900",
        '已取消': "#BDBDBD",
        '退款申请中': "#FF9800",
        '退款中': "#FF9800",
        '已退款': "#4CAF50",
        '退货申请中': "#FF6B35",
        '退货中': "#FF6B35",
        '退货中(待寄出)': "#FF6B35",
        '买家已退货': "#4CAF50",
        '退货退款中': "#FF6B35",
        '退货完成': "#4CAF50",
        '平台介入中': "#9C27B0",
        '平台判决中': "#9C27B0",
        '平台判决完成': "#673AB7",
        '交易关闭': "#607D8B",
        '超时取消': "#BDBDBD",
        '部分退款': "#FF6B35"
      };
    },
    statusColor() {
      return {
        '待付款': "#FF5B57",
        '待发货': "var(--color-primary);",
        '已发货': "var(--color-primary);",
        '已完成': "#999999",
        '已取消': "#999999",
      };
    },
  },
  data() {
    return {
      orderList: [],
      scrollHeight: 0,
      loading: false,
      hasMore: true,
      page: 1,
      pageSize: 10,
      isProcessing: false
    };
  },
  mounted() {
    this.calculateHeight();
    if (this.active) {
      this.loadOrders();
    }
  },
  watch: {
    active(val) {
      if (val) {
        this.page = 1;
        this.hasMore = true;
        this.loadOrders();
      }
    },
    keyword() {
      this.page = 1;
      this.hasMore = true;
      this.loadOrders();
    },
    productId() {
      this.page = 1;
      this.hasMore = true;
      this.loadOrders();
    }
  },
  onShow() {
    if (this.orderList.length > 0) {
      this.page = 1;
      this.hasMore = true;
      this.loadOrders();
    }
  },
  methods: {
    getAvatarText(name) {
      if (!name) return '商';
      return String(name).substring(0, 1);
    },
    async refreshData() {
      this.page = 1;
      this.hasMore = true;
      return this.loadOrders();
    },
    async loadOrders() {
      if (this.loading) return;

      this.loading = true;

      try {
        uni.showLoading({ title: '加载中...' });

        const filterPid = this.productId != null && this.productId !== '' ? String(this.productId) : '';
        const res = await this.$get('/order/list', {
          page: this.page,
          // 按商品筛时拉大页，减少前端过滤后空白页
          size: filterPid ? Math.max(this.pageSize, 50) : this.pageSize,
          queryType: this.isSeller ? 'seller' : 'buyer',
          productName: this.keyword || undefined,
          orderNo: this.keyword || undefined
        });

        if (res.code === 200 && res.data) {
          const data = res.data;

          let formattedOrders = (data.items || data.records || []).map(order => {
            const items = Array.isArray(order.items) ? order.items : [];
            const firstItem = items.length > 0 ? items[0] : {};
            const productIds = items
              .map((it) => (it && it.productId != null ? String(it.productId) : ''))
              .filter(Boolean);
            if (order.productId != null && productIds.indexOf(String(order.productId)) < 0) {
              productIds.push(String(order.productId));
            }

            return {
              id: order.id,
              orderNo: order.orderNo,
              sellerId: order.sellerId,
              sellerName: order.sellerName || firstItem.sellerNickname || '商家',
              shopAvatar: imageUtil.getImageUrl(order.sellerAvatar || firstItem.sellerAvatar) || 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png',
			        buyerName: order.userName || '未知用户',
			        buyerAvatar: imageUtil.getImageUrl(order.userAvatar || firstItem.userAvatar) || 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png',
              productImage: this.getOrderProductImage(order, firstItem),
              productId: firstItem.productId || order.productId || null,
              productIds,
              productTitle: firstItem.productName || order.productName || '商品',
              spec: firstItem.productSpec || '',
              color: '',
              price: firstItem.unitPrice || 0,
              count: firstItem.quantity || 1,
              totalPrice: order.totalAmount || 0,
              status: this.getStatusText(order.orderStatus, order.returnExpressNo, order.refundStatus, order.deliveryType),
              deliveryType: order.deliveryType || 'express',
              createTime: order.createTime || '',
              orderStatus: order.orderStatus,
              orderType: order.orderType || 1,
              logisticsCompany: order.logisticsCompany || '',
              trackingNo: order.trackingNo || '',
              refundNo: order.refundNo || '',
              refundType: order.refundType || null,
              refundStatus: order.refundStatus || null,
              refundStatusDesc: order.refundStatusDesc || '',
              refundAmount: order.refundAmount || order.totalAmount || 0,
              sellerResponse: order.sellerResponse || '',
              returnExpressNo: order.returnExpressNo || '',
              returnExpressCompany: order.returnExpressCompany || '',
              identityRequired: !!order.identityRequired,
              buyerRealName: order.buyerRealName || '',
              buyerIdCardMasked: order.buyerIdCardMasked || ''
            };
          });

          if (filterPid) {
            formattedOrders = formattedOrders.filter((order) => {
              if (String(order.productId) === filterPid) return true;
              return Array.isArray(order.productIds) && order.productIds.indexOf(filterPid) >= 0;
            });
          }

          const kw = String(this.keyword || '').trim().toLowerCase();
          if (kw) {
            formattedOrders = formattedOrders.filter((order) => {
              const hay = [
                order.orderNo,
                order.productTitle,
                order.sellerName,
                order.buyerName
              ].join(' ').toLowerCase();
              return hay.indexOf(kw) !== -1;
            });
          }

          if (this.page === 1) {
            this.orderList = formattedOrders;
          } else {
            this.orderList = [...this.orderList, ...formattedOrders];
          }

          const currentPage = data.page || data.current || this.page;
          const totalCount = parseInt(data.total) || 0;
          const pageSize = data.size || this.pageSize;
          this.hasMore = currentPage < Math.ceil(totalCount / pageSize);

        } else {
          uni.showToast({ title: res.message || '获取订单列表失败', icon: 'none' });
        }
      } catch (err) {
        console.error('获取订单列表失败:', err);
        uni.showToast({ title: '网络错误，请稍后重试', icon: 'none' });
      } finally {
        this.loading = false;
        uni.hideLoading();
      }
    },

    isRefundDetailStatus(status) {
      return status === '退款中' || status === '退货退款中' || status === '已退款'
        || status === '退货完成' || status === '平台介入中' || status === '平台判决中'
        || status === '平台判决完成';
    },
    getStatusText(statusCode, returnExpressNo, refundStatus, deliveryType) {
      const code = Number(statusCode);
      const rs = refundStatus == null || refundStatus === '' ? null : Number(refundStatus);
      if (code === 9) {
        return returnExpressNo ? '买家已退货' : '退货中(待寄出)';
      }
      // 卖家拒绝后订单仍可能停在申请中，需按退款单状态展示
      if ((code === 5 || code === 8) && rs === 6) {
        return '卖家已拒绝';
      }
      if (rs === 7 || code === 12) {
        return '平台介入中';
      }
      if (rs === 2 || code === 6) {
        return '退款中';
      }
      if (code === 1 && deliveryType === 'pickup') {
        return '待自提';
      }
      if (code === 3 && deliveryType === 'pickup') {
        return '自提完成';
      }
      const statusMap = {
        0: '待付款',
        1: '待发货',
        2: '已发货',
        3: '已完成',
        4: '已取消',
        5: '退款申请中',
        6: '退款中',
        7: '已退款',
        8: '退货申请中',
        9: '退货中',
        10: '退货退款中',
        11: '退货完成',
        12: '平台介入中',
        13: '平台判决中',
        14: '平台判决完成',
        15: '交易关闭',
        16: '超时取消',
        17: '部分退款'
      };
      return statusMap[code] || '未知';
    },
    verifyPickupOrder(order) {
      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${order.orderNo || ''}`
      });
    },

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
        return imageUtil.getImageUrl(imageStr);
      }
    },

    calculateHeight() {
      const systemInfo = uni.getSystemInfoSync();
      this.scrollHeight = systemInfo.windowHeight - 50;
    },
    showMoreActions(order) {
      uni.showActionSheet({
        itemList: ['取消订单'],
        success: (res) => {
          if (res.tapIndex === 0) {
            this.cancelOrder(order);
          }
        }
      });
    },
    reorder(order) {
      if (!order.productId) {
        uni.showToast({ title: '订单信息不完整', icon: 'none' });
        return;
      }
      const confirmData = {
        source: 'buyNow',
        sellerId: order.sellerId || null,
        items: [{
          productId: order.productId,
          productName: order.productTitle || '',
          productImage: order.productImage || '',
          specText: order.spec || '',
          price: order.price,
          quantity: order.count || 1
        }]
      };
      uni.navigateTo({
        url: `/subpages/order/confirm?data=${encodeURIComponent(JSON.stringify(confirmData))}`
      });
    },
    cancelOrder(order) {
      if (this.isProcessing) return;
      this.isProcessing = true;

      uni.showModal({
        title: "取消订单",
        content: "确定要取消该订单吗？",
        success: async (res) => {
          if (res.confirm) {
            try {
              const result = await this.$post(`/order/cancel?orderNo=${order.orderNo}`);

              if (result.code === 200) {
                const index = this.orderList.findIndex(item => item.id === order.id);
                if (index !== -1) {
                  this.orderList[index].status = "已取消";
                }
                uni.showToast({ title: "订单已取消", icon: "success" });
              } else {
                uni.showToast({ title: result.message || '取消失败', icon: 'none' });
              }
            } catch (err) {
              console.error('取消订单失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            }
          }
        },
        complete: () => {
          this.isProcessing = false;
        }
      });
    },
    payOrder(order) {
      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${order.orderNo}`,
      });
    },
    applyRefund(order) {
      uni.navigateTo({
        url: `/subpages/order/refundApply/refundApply?orderNo=${order.orderNo}`,
      });
    },
    shipOrder(order) {
      uni.navigateTo({
        url: `/subpages/order/ship?orderNo=${order.orderNo}`,
      });
    },
    viewLogistics(order) {
      uni.navigateTo({
        url: `/subpages/order/others/logisticsDetail?orderNo=${order.orderNo}`,
      });
    },
    applyReturn(order) {
      uni.navigateTo({
        url: `/subpages/order/refundApply/refundApply?orderNo=${order.orderNo}`,
      });
    },
    editLogistics(order) {
      uni.navigateTo({
        url: `/subpages/order/ship?orderNo=${order.orderNo}&edit=true`,
      });
    },

    confirmReceipt(order) {
      if (this.isProcessing) return;
      this.isProcessing = true;

      uni.showModal({
        title: "确认收货",
        content: "请确认已收到商品且无误",
        success: async (res) => {
          if (res.confirm) {
            try {
              const result = await this.$post(`/order/receive?orderNo=${order.orderNo}`);

              if (result.code === 200) {
                const index = this.orderList.findIndex(item => item.id === order.id);
                if (index !== -1) {
                  this.orderList[index].status = "已完成";
                }
                uni.showToast({ title: "收货成功", icon: "success" });
              } else {
                uni.showToast({ title: result.message || '确认失败', icon: 'none' });
              }
            } catch (err) {
              console.error('确认收货失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            }
          }
        },
        complete: () => {
          this.isProcessing = false;
        }
      });
    },
    goToOrderDetail(order) {
      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${order.orderNo}`,
      });
    },
    viewOrderDetail(order) {
      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${order.orderNo}`,
      });
    },
    viewRefundDetail(order) {
      if (order.refundNo) {
        uni.navigateTo({
          url: `/subpages/order/refundDetail/refundDetail?refundNo=${order.refundNo}`,
        });
      } else {
        uni.navigateTo({
          url: `/subpages/order/refundDetail/refundDetail?orderNo=${order.orderNo}`,
        });
      }
    },
    buyAgain(order) {
      if (!order.productId) {
        uni.showToast({ title: '订单信息不完整', icon: 'none' });
        return;
      }
      const confirmData = {
        source: 'buyNow',
        sellerId: order.sellerId || null,
        items: [{
          productId: order.productId,
          productName: order.productTitle || '',
          productImage: order.productImage || '',
          specText: order.spec || '',
          price: order.price,
          quantity: order.count || 1
        }]
      };
      uni.navigateTo({
        url: `/subpages/order/confirm?data=${encodeURIComponent(JSON.stringify(confirmData))}`
      });
    },
    deleteOrder(order) {
      uni.showModal({
        title: "删除订单",
        content: "确定要删除该订单吗？",
        success: async (res) => {
          if (res.confirm) {
            try {
              const result = await this.$post(`/order/delete?orderNo=${order.orderNo}`);

              if (result.code === 200) {
                this.orderList = this.orderList.filter(item => item.id !== order.id);
                uni.showToast({ title: "删除成功", icon: "success" });
              } else {
                uni.showToast({ title: result.message || '删除失败', icon: 'none' });
              }
            } catch (err) {
              console.error('删除订单失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            }
          }
        },
      });
    },
    goToIndex() {
      uni.switchTab({
        url: "/pages/index/index",
      });
    },
    goToShop(order) {
      if (order.sellerId) {
        uni.navigateTo({
          url: `/subpages/user/user?userId=${order.sellerId}`
        });
      }
    },
    loadMore() {
      if (this.loading || !this.hasMore) return;

      this.page++;
      this.loadOrders();
    },
    cancelRefund(order) {
      uni.showModal({
        title: "提示",
        content: "确认要取消退款申请吗？",
        success: async (res) => {
          if (res.confirm) {
            try {
              const refundNo = order.refundNo;
              if (!refundNo) {
                uni.showToast({ title: '退款单号不存在', icon: 'none' });
                return;
              }
              const result = await this.$post(`/order/refund/cancel?refundNo=${refundNo}`);
              if (result.code === 200) {
                uni.showToast({ title: "已取消申请", icon: "success" });
                this.page = 1;
                this.orderList = [];
                this.loadOrders();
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
    modifyRefund(order) {
      uni.navigateTo({
        url: `/subpages/order/refundApply/refundApply?orderNo=${order.orderNo}&refundNo=${order.refundNo}&modify=true`,
      });
    },
    applyIntervention(order) {
      if (order.refundNo) {
        uni.showModal({
          title: "申请平台介入",
          placeholderText: "请输入申请介入的原因",
          editable: true,
          success: async (res) => {
            if (res.confirm) {
              const reason = res.content || '与卖家协商不成';
              try {
                const result = await this.$post('/order/refund/intervention', {
                  refundNo: order.refundNo,
                  reason: reason
                });
                if (result.code === 200) {
                  uni.showToast({ title: "已申请介入", icon: "success" });
                  this.page = 1;
                  this.orderList = [];
                  this.loadOrders();
                } else {
                  uni.showToast({ title: result.message || '申请失败', icon: 'none' });
                }
              } catch (err) {
                console.error('申请介入失败:', err);
                uni.showToast({ title: '操作失败', icon: 'none' });
              }
            }
          },
        });
      } else {
        uni.navigateTo({
          url: `/subpages/order/interventionApply/interventionApply?orderNo=${order.orderNo}`,
        });
      }
    },
    fillReturnLogistics(order) {
      if (order.refundNo) {
        uni.navigateTo({
          url: `/subpages/order/others/returnShipping?refundNo=${order.refundNo}`,
        });
      } else {
        uni.showToast({ title: '退款单号异常', icon: 'none' });
      }
    },
    viewIntervention(order) {
      uni.navigateTo({
        url: `/subpages/order/interventionDetail/interventionDetail?orderNo=${order.orderNo}`,
      });
    },
    agreeRefund(order) {
      this.$emit('agree-refund', order);
    },
    rejectRefund(order) {
      uni.navigateTo({
        url: `/subpages/order/others/rejectRefund?orderNo=${order.orderNo}`
      });
    },
    agreeReturn(order) {
      uni.showModal({
        title: "同意退货",
        content: "确认同意此退货申请吗？买家将在收到通知后寄回商品。",
        success: async (res) => {
          if (res.confirm) {
            try {
              const result = await this.$post('/order/refund/seller/agree', {
                orderNo: order.orderNo,
                response: '同意退货'
              });
              if (result.code === 200) {
                uni.showToast({ title: "已同意退货", icon: "success" });
                this.page = 1;
                this.orderList = [];
                this.loadOrders();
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
                orderNo: order.orderNo,
                response: reason
              });
              if (result.code === 200) {
                uni.showToast({ title: "已拒绝退货", icon: "success" });
                this.page = 1;
                this.orderList = [];
                this.loadOrders();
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
    viewReturnLogistics(order) {
      uni.navigateTo({
        url: `/subpages/order/others/logisticsDetail?orderNo=${order.orderNo}&type=return`,
      });
    },
    confirmReturnReceipt(order) {
      uni.showModal({
        title: "确认收货",
        content: "请确认已收到买家退回的商品，确认后将自动退款给买家。",
        success: async (res) => {
          if (res.confirm) {
            try {
              const result = await this.$post(`/order/refund/seller/confirmReturn?refundNo=${order.refundNo}`);
              if (result.code === 200) {
                uni.showToast({ title: "确认成功，退款中", icon: "success" });
                this.page = 1;
                this.orderList = [];
                this.loadOrders();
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
  },
};
</script>

<style lang="scss" scoped>
.shop-header1 {
  display: flex;
  align-items: center;
  padding-bottom: 20rpx;
  border-bottom: 1rpx solid #f5f5f5;
  margin-bottom: 20rpx;
  padding: 0.3rem 1rem;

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
    flex: 1;
    font-size: 28rpx;
    color: #333;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    margin-right: 16rpx;
  }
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
.order-status{
  color: #fff;
  padding: 5rpx 20rpx;
  border-radius: 30rpx;
  flex-shrink: 0;
  white-space: nowrap;
}
.order-container {
  background-color: #f7f7f7;
  padding: 20rpx;
  box-sizing: border-box;
  height: 100vh;
  overflow: hidden;
}
.order-scroll {
  .order-card {
    background-color: #fff;
    border-radius: 16rpx;
    margin-bottom: 20rpx;
    overflow: hidden;
    box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
  }

  .status-bar {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 20rpx 24rpx;

    .status-text {
      font-size: 28rpx;
      font-weight: bold;
      color: v-bind("statusColor[order.status]");
    }

    .order-time {
      font-size: 24rpx;
      color: #999;
    }
  }

  .shop-info {
    display: flex;
    align-items: center;
    padding: 24rpx 20rpx;
    border-bottom: 1rpx solid #f5f5f5;

    .shop-avatar {
      width: 60rpx;
      height: 60rpx;
      border-radius: 50%;
      margin-right: 16rpx;
    }

    .shop-name {
      font-size: 28rpx;
      color: #333;
    }
  }

  .product-box {
    display: flex;
    padding: 24rpx;

    .product-img {
      width: 160rpx;
      height: 160rpx;
      border-radius: 8rpx;
      margin-right: 20rpx;
    }

    .product-detail {
      flex: 1;
      display: flex;
      flex-direction: column;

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
        margin: 12rpx 0;
      }

      .identity-badge {
        display: block;
        margin-top: 8rpx;
        font-size: 22rpx;
        color: #888;
        line-height: 1.4;
      }

      .price-line {
        display: flex;
        justify-content: space-between;
        align-items: center;

        .price {
          font-size: 28rpx;
          color: #ff5500;
          font-weight: bold;
        }

        .quantity {
          font-size: 24rpx;
          color: #999;
        }
      }
    }
  }

  .total-line {
    text-align: right;
    padding: 0 24rpx 24rpx;
    font-size: 26rpx;
    color: #666;

    .total-price {
      color: #ff5500;
      font-weight: bold;
      margin-left: 10rpx;
    }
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

  .load-more {
    text-align: center;
    padding: 30rpx 0;
    font-size: 26rpx;
    color: #999;
  }

  .empty-page {
    display: flex;
    flex-direction: column;
    align-items: center;
    padding-top: 200rpx;

    .empty-img {
      width: 240rpx;
      height: 240rpx;
      opacity: 0.5;
    }

    .empty-text {
      font-size: 28rpx;
      color: #999;
      margin: 30rpx 0;
    }

    .go-shopping {
      background-color: var(--color-primary);;
      color: #fff;
      border-radius: 50rpx;
      padding: 0 80rpx;
      height: 80rpx;
      line-height: 80rpx;
      font-size: 30rpx;
    }
  }
}

</style>
