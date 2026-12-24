<template>
  <scroll-view scroll-y class="my-page" :style="{ height: '100vh' }"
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
    <view class="page-body" style="padding: 20rpx 0">
      <DynamicList :dynamicList="dynamicList" mode="new" is-page @refresh-list="handleRefreshList"></DynamicList>
      <u-loadmore :status="loadStatus" v-if="dynamicList.length > 0" margin-top="30" margin-bottom="30" />
      <view v-if="dynamicList.length === 0 && !loading" style="padding: 100rpx 0; text-align: center;">
        <u-empty mode="data" text="暂无动态"></u-empty>
      </view>
    </view>
    <view class="page-footer">
      <view class="my-footer-toolbar">
        <view class="buttons" style="display: flex; gap: 16rpx; width: 100%;">
          <u-button
            class="button"
            shape="circle"
            type="primary"
            @click="pushNewProduct"
            style="flex: 1;"
            >发布推送</u-button
          >
          <u-button
            class="button"
            shape="circle"
            plain
            @click="viewSubscribers"
            style="flex: 1;"
            >{{ subscriberCount > 0 ? subscriberCount + '人订阅' : '订阅管理' }}</u-button
          >
        </view>
      </view>
      <view class="safe-area-inset-bottom"></view>
    </view>
  </scroll-view>
</template>

<script>
export default {
  components: {},
  data() {
    return {
      dynamicList: [],
      page: 1,
      pageSize: 10,
      loading: false,
      hasMore: true,
      loadStatus: 'loadmore', // loadmore, loading, nomore
      markedReadIds: {},
      subscriberCount: 0,
    };
  },
  onShow() {
    this.refreshData();
    this.loadSubscriberCount();
  },
  onPullDownRefresh() {
    this.refreshData();
  },
  onReachBottom() {
    this.loadMore();
  },
  methods: {
    pushNewProduct() {
      uni.navigateTo({
        url: "/subpages/shop/pushNewProduct/pushNewProduct",
      });
    },
    async loadSubscriberCount() {
      try {
        const userId = uni.getStorageSync('userId');
        if (!userId) return;
        // 后端 GET /push/subscription/count/{shopUserId}（shopUserId 走路径段，不是 query）
        const res = await this.$get(`/push/subscription/count/${userId}`, {}, { showLoading: false });
        if (res && res.code === 200) {
          // 后端返回 Result<Map>：{"count": n}（NewProductSubscriptionController:74-77）
          const data = res.data || {};
          this.subscriberCount = Number(data.count || 0);
        }
      } catch (e) {
        console.warn('获取订阅者数量失败', e);
      }
    },
    viewSubscribers() {
      uni.navigateTo({ url: '/subpages/mailbox/subscriberList' });
    },
    
    // 处理子组件刷新请求
    handleRefreshList() {
      this.refreshData();
    },

    // 刷新数据
    async refreshData() {
      this.page = 1;
      this.hasMore = true;
      this.loadStatus = 'loading';
      await this.shopList();
      await this.markSystemNotificationsAsRead();
      uni.stopPullDownRefresh();
    },

    // 加载更多
    loadMore() {
      if (this.loading || !this.hasMore) return;
      this.page++;
      this.loadStatus = 'loading';
      this.shopList(true);
    },

    async shopList(isAppend = false) {
      if (this.loading) return;
      this.loading = true;

      try {
        const params = {
          page: this.page,
          size: this.pageSize
        };

        // 使用推送专用接口获取我的推送动态列表
        const res = await this.$get("/product/my/push/list", params, {
          showLoading: !isAppend,
        });

        if (res && res.code === 200) {
          const list = Array.isArray(res.data) ? res.data : (res.data.list || res.data.products || []);
          
          if (isAppend) {
            this.dynamicList = [...this.dynamicList, ...list];
          } else {
            this.dynamicList = list;
          }

          // 判断是否还有更多
          if (list.length < this.pageSize) {
            this.hasMore = false;
            this.loadStatus = 'nomore';
          } else {
            this.hasMore = true;
            this.loadStatus = 'loadmore';
          }
        } else {
          this.loadStatus = 'nomore';
        }
      } catch (e) {
        console.error('获取推送动态列表失败', e);
        this.loadStatus = 'nomore';
      } finally {
        this.loading = false;
      }
    },

    async markSystemNotificationsAsRead() {
      try {
        const res = await this.$get('/inbox/list', { itemType: 1, page: 1, size: 50 }, { showLoading: false })
        if (!res || res.code !== 200 || !res.data || !Array.isArray(res.data.items)) return

        const ids = res.data.items
          .filter(item => item && item.id && (item.isRead === 0 || item.isRead === false) && !this.markedReadIds[item.id])
          .map(item => item.id)

        if (!ids.length) return

        const markRes = await this.$post('/inbox/mark-read', ids, { showLoading: false })
        if (markRes && (markRes.code === 200 || markRes.success)) {
          ids.forEach(id => {
            this.markedReadIds[id] = true
          })
        }
      } catch (e) {
        console.error('[PushDynamic] 批量标记系统通知已读失败:', e)
      }
    },
  },
};
</script>

<style scoped lang="scss"></style>
