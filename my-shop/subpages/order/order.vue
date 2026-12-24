<template>
  <view class="order-container">
    <view class="order-search">
      <input class="order-search-input" v-model="keyword" confirm-type="search" placeholder="搜索订单号 / 商品 / 店铺"
        @confirm="onSearch" />
      <text class="order-search-btn" @tap="onSearch">搜索</text>
    </view>
    <!-- 顶部导航 -->
    <view class="nav-container">
      <scroll-view scroll-x class="nav-scroll" :scroll-left="scrollLeft">
        <view v-for="(item, index) in navList" :key="index" class="nav-item" :class="{active: currentTab === index}"
          @click="switchTab(index)">
          <text>{{item.name}}</text>
          <view class="nav-line" v-if="currentTab === index"></view>
        </view>
      </scroll-view>
    </view>

    <!-- 订单列表 -->
    <swiper class="order-swiper" :current="currentTab" @change="swiperChange">
      <!-- 全部订单 -->
      <swiper-item>
        <order-all ref="all" :isSeller="isSeller" :active="currentTab === 0" :keyword="appliedKeyword" @agree-refund="openAgreeDialog" />
      </swiper-item>
      <!-- 待付款 -->
      <swiper-item>
        <order-unpaid ref="unpaid" :isSeller="isSeller" :active="currentTab === 1" />
      </swiper-item>

      <!-- 待发货 -->
      <swiper-item>
        <order-unship ref="unship" :isSeller="isSeller" :active="currentTab === 2" />
      </swiper-item>

      <!-- 已发货 -->
      <swiper-item>
        <order-shipped ref="shipped" :isSeller="isSeller" :active="currentTab === 3" />
      </swiper-item>

      <!-- 退款/售后 -->
      <swiper-item>
        <order-refund ref="refund" :isSeller="isSeller" :active="currentTab === 4" @agree-refund="openAgreeDialog" />
      </swiper-item>

    </swiper>

    <!-- 卖家同意退款弹窗（从swiper-item提升到页面级，解决fixed定位问题） -->
    <u-popup v-model="showAgreeDialog" mode="center" :round="16" :closeable="true" @close="showAgreeDialog=false">
      <view class="agree-dialog">
        <view class="agree-dialog-title">{{ currentAgreeOrder && currentAgreeOrder.refundType === 2 ? '同意退货' : '同意退款' }}</view>
        <view class="agree-amount-area">
          <text class="agree-amount-prefix">¥</text>
          <input class="agree-amount-input" type="digit" v-model="agreeRefundAmount" :placeholder="$formatPrice(currentAgreeOrder && currentAgreeOrder.refundAmount || 0, { showSymbol: false })" />
        </view>
        <view class="agree-origin">买家申请 {{ $formatPrice(currentAgreeOrder && currentAgreeOrder.refundAmount || 0) }}，可修改实际退款金额</view>
        <view v-if="agreeRefundAmount && currentAgreeOrder && Number(agreeRefundAmount) < Number(currentAgreeOrder.refundAmount)" class="agree-tip">将进行部分退款</view>
        <view class="agree-dialog-btns">
          <button class="agree-btn cancel" @click="showAgreeDialog=false">取消</button>
          <button class="agree-btn confirm" @click="confirmAgreeRefund">确认</button>
        </view>
      </view>
    </u-popup>
  </view>
</template>

<script>
  import { mapState } from 'vuex'
  import OrderUnpaid from './unpaid.vue'
  import OrderUnship from './unship.vue'
  import OrderShipped from './shipped.vue'
  import OrderRefund from './refund.vue'
  import OrderAll from './components/OrderListAll.vue'

  export default {
    components: {
      OrderUnpaid,
      OrderUnship,
      OrderShipped,
      OrderRefund,
      OrderAll
    },
    computed: {
      ...mapState([
        'isSeller'
      ])
    },
    data() {
      return {
        currentTab: 0,
        scrollLeft: 0,
        showAgreeDialog: false,
        agreeRefundAmount: '',
        currentAgreeOrder: null,
        keyword: '',
        appliedKeyword: '',
        navList: [{
            name: '全部',
            type: 'all'
          }, {
            name: '待付款',
            type: 'unpaid'
          },
          {
            name: '待发货',
            type: 'unship'
          },
          {
            name: '待收货', // 原“已发货”改为“待收货”以贴近闲鱼
            type: 'shipped'
          },
          {
            name: '退款中', // 原“退款/售后”改为“退款中”
            type: 'refund'
          }
        ]
      }
    },
    onLoad(option) {
      if (option && option.index) {
        this.currentTab = Number(option.index)
      }
      // 初始化计算滚动位置
      this.$nextTick(() => {
        this.calculateScroll()
      })
    },
    onShow() {
      // 从详情页返回时，刷新当前tab的订单列表
      this.refreshCurrentTab()
    },
    methods: {
      refreshCurrentTab() {
        const refMap = ['all', 'unpaid', 'unship', 'shipped', 'refund']
        const refName = refMap[this.currentTab]
        const comp = this.$refs[refName]
        if (!comp) return
        if (refName === 'refund') {
          comp.page = 1
          comp.hasMore = true
          comp.loadRefunds && comp.loadRefunds()
        } else {
          comp.page = 1
          comp.hasMore = true
          comp.loadOrders && comp.loadOrders()
        }
      },
      onSearch() {
        this.appliedKeyword = String(this.keyword || '').trim()
        this.currentTab = 0
        this.$nextTick(() => this.refreshCurrentTab())
      },
      switchTab(index) {
        this.currentTab = index
        // 计算滚动位置
        this.$nextTick(() => {
          this.calculateScroll()
        })
      },
      swiperChange(e) {
        this.currentTab = e.detail.current
        this.calculateScroll()
      },
      calculateScroll() {
        const query = uni.createSelectorQuery().in(this)
        query.selectAll('.nav-item').boundingClientRect(data => {
          if (data && data.length > 0) {
            let left = 0
            for (let i = 0; i < this.currentTab; i++) {
              left += data[i].width
            }
            // 调整滚动位置，确保当前选项卡居中显示
            const windowWidth = uni.getSystemInfoSync().windowWidth
            const currentWidth = data[this.currentTab].width
            this.scrollLeft = left - (windowWidth - currentWidth) / 2
          }
        }).exec()
      },
      // 卖家同意退款 - 从子组件接收事件，在页面级弹出弹窗
      openAgreeDialog(order) {
        this.currentAgreeOrder = order
        this.agreeRefundAmount = order.refundAmount ? order.refundAmount.toString() : ''
        this.showAgreeDialog = true
      },
      confirmAgreeRefund() {
        const amount = Number(this.agreeRefundAmount)
        const maxAmount = Number(this.currentAgreeOrder.refundAmount)
        if (isNaN(amount) || amount <= 0) {
          uni.showToast({ title: '请输入有效的退款金额', icon: 'none' })
          return
        }
        if (amount > maxAmount) {
          uni.showToast({ title: '退款金额不能超过申请金额', icon: 'none' })
          return
        }
        this.showAgreeDialog = false
        this.doAgreeRefund(this.currentAgreeOrder, amount)
      },
      async doAgreeRefund(order, refundAmount) {
        try {
          const params = {
            response: order.refundType === 2 ? '同意退货' : '同意退款'
          }
          // 优先使用refundNo，兼容all和refund两个子页面
          if (order.refundNo) {
            params.refundNo = order.refundNo
          } else {
            params.orderNo = order.orderNo
          }
          if (refundAmount != null) {
            params.refundAmount = refundAmount
          }
          const result = await this.$post('/order/refund/seller/agree', params)
          if (result.code === 200) {
            uni.showToast({ title: order.refundType === 2 ? '已同意退货' : '已同意退款', icon: 'success' })
            this.refreshCurrentTab()
          } else {
            uni.showToast({ title: result.message || '操作失败', icon: 'none' })
          }
        } catch (err) {
          console.error('同意退款失败:', err)
          uni.showToast({ title: '操作失败', icon: 'none' })
        }
      }
    }
  }
</script>

<style lang="scss" scoped>
  .order-container {
    height: 100vh;
    display: flex;
    flex-direction: column;
    background-color: #f5f5f5;
  }

  .order-search {
    display: flex;
    align-items: center;
    gap: 16rpx;
    padding: 16rpx 24rpx;
    background: #fff;
  }

  .order-search-input {
    flex: 1;
    height: 64rpx;
    padding: 0 24rpx;
    border-radius: 32rpx;
    background: #f5f6f8;
    font-size: 26rpx;
  }

  .order-search-btn {
    font-size: 28rpx;
    color: #3475f5;
    flex-shrink: 0;
  }

  .nav-container {
    background-color: #fff;
    border-bottom: 1rpx solid #f0f0f0;
    position: sticky;
    top: 0;
    z-index: 10;
  }

  .nav-scroll {
    white-space: nowrap;
    padding: 20rpx 0;

    .nav-item {
      display: inline-block;
      padding: 0 30rpx;
      font-size: 30rpx;
      color: #666;
      position: relative;
      height: 80rpx;
      line-height: 80rpx;

      &.active {
        color: var(--color-primary);;
        font-weight: bold;
      }

      .nav-line {
        position: absolute;
        bottom: 0;
        left: 50%;
        transform: translateX(-50%);
        width: 60rpx;
        height: 4rpx;
        background-color: var(--color-primary);;
        border-radius: 2rpx;
      }
    }
  }

  .order-swiper {
    flex: 1;
  }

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
