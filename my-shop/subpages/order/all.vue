<template>
  <OrderListAll
    ref="orderList"
    :active="true"
    :product-id="filterProductId"
    @agree-refund="onAgreeRefund"
  />
</template>

<script>
import OrderListAll from './components/OrderListAll.vue';

export default {
  components: {
    OrderListAll
  },
  data() {
    return {
      showAgreeDialog: false,
      agreeRefundAmount: '',
      currentAgreeOrder: null,
      filterProductId: null
    };
  },
  onLoad(options) {
    const pid = options && (options.productId || options.product_id);
    if (pid) {
      this.filterProductId = String(pid);
      uni.setNavigationBarTitle({ title: '购买记录' });
    }
  },
  onShow() {
    if (this.$refs.orderList) {
      this.$refs.orderList.page = 1;
      this.$refs.orderList.hasMore = true;
      this.$refs.orderList.loadOrders && this.$refs.orderList.loadOrders();
    }
  },
  methods: {
    onAgreeRefund(order) {
      this.currentAgreeOrder = order;
      this.agreeRefundAmount = order.refundAmount ? order.refundAmount.toString() : '';
      this.showAgreeDialog = true;
    }
  }
};
</script>

<style lang="scss" scoped>
</style>
