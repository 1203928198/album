<template>
  <view class="page-container">
    <!-- <view class="page-header">
      <view
        style="display: flex; align-items: center; height: 140rpx; gap: 20rpx"
      >
        <image
          style="width: 100rpx; height: 100rpx; border-radius: 50%"
          src="https://foruda.gitee.com/avatar/1676932547653465400/851739_java110_1610703945.png"
        ></image>
        <view style="flex: 1; overflow: hidden">
          <view style="font-size: 36rpx; color: #000">家具批发</view>
          <view style="color: #666; margin-top: 5rpx">微信号 123456</view>
        </view>
        <view
          style="
            background: #f0f0f0;
            border: 1px solid #ccc;
            font-size: 20rpx;
            height: 40rpx;
            padding: 0 20rpx;
            display: flex;
            align-items: center;
            justify-content: center;
            border-radius: 6rpx;
          "
          >已关注</view
        >
      </view>
    </view> -->
    <view class="page-body">
      <local-z-paging
        ref="paging"
        v-model="dataList"
        @query="queryList"
        :fixed="false"
      >
        <view
          class="list"
          style="
            padding: 20rpx;
            display: flex;
            flex-direction: column;
            gap: 20rpx;
            background-color: #f0f0f0;
          "
        >
          <view
            class="item"
            v-for="(item, index) in dataList"
            :key="index"
            style="
              background-color: #fff;
              padding: 20rpx 30rpx;
              border-radius: 30rpx;
            "
          >
            <view style="display: flex; justify-content: space-between">
              <view style="font-size: 30rpx; font-weight: bold"
                >{{item.title}}</view
              >
              <view style="color: #999; font-size: 24rpx">{{formatTime(item.createTime)}}</view>
            </view>
            <view style="display: flex; gap: 30rpx; margin-top: 16rpx">
              <image
                v-if="item.imageUrl"
                style="width: 180rpx; height: 180rpx"
                :src="item.imageUrl"
              >
              </image>
              <view
                style="
                  display: flex;
                  flex-direction: column;
                  justify-content: space-between;
                "
              >
                <view style="color: #666">{{item.content}}</view>
                <u-button
                  v-if="item.relatedId"
                  plain
                  type="primary"
                  size="medium"
                  @click="viewOrder(item.relatedId)"
                >查看订单</u-button>
              </view>
            </view>
          </view>
        </view>
      </local-z-paging>
    </view>
  </view>
</template>

<script>
/**
 * 交易通知页面
 * 功能: 显示订单相关的交易通知（确认收货、订单完成等）
 * API: GET /inbox/list
 *
 * @author HT商城开发团队
 * @date 2025-12-08
 */
import LocalZPaging from '@/uni_modules/z-paging/components/z-paging/z-paging.vue';
import { syncMailboxUnreadBadge } from '@/utils/tabBar.js';

export default {
  components: {
    LocalZPaging,
  },
  data() {
    return {
      dataList: [],
      markedReadIds: {},
    };
  },
  onShow() {
    this.markOnEnter()
  },
  methods: {
    async markOnEnter() {
      try {
        const res = await this.$get('/inbox/list', { itemType: 2, page: 1, size: 50 }, { showLoading: false })
        if (!res || res.code !== 200 || !res.data || !Array.isArray(res.data.items)) return

        const ids = res.data.items
          .filter(item => item && item.id && Number(item.isRead) !== 1 && !this.markedReadIds[item.id])
          .map(item => item.id)

        if (!ids.length) return

        const markRes = await this.$post('/inbox/mark-read', ids, { showLoading: false })
        if (markRes && (markRes.code === 200 || markRes.success)) {
          ids.forEach(id => {
            this.markedReadIds[id] = true
          })
          // 信箱未读角标：交易通知已读后同步刷新底部 Tab 角标
          syncMailboxUnreadBadge({ get: this.$get }).catch(() => {})
        }
      } catch (e) {
        console.error('[TransactionNotice] 进入页面标记已读失败:', e)
      }
    },
    async markCurrentListAsRead(list) {
      const ids = (list || [])
        .filter(item => item && item.id && Number(item.isRead) !== 1 && !this.markedReadIds[item.id])
        .map(item => item.id)

      if (!ids.length) return

      try {
        const res = await this.$post('/inbox/mark-read', ids, { showLoading: false })
        if (res && (res.code === 200 || res.success)) {
          ids.forEach(id => {
            this.markedReadIds[id] = true
          })
          list.forEach(item => {
            if (item && ids.includes(item.id)) item.isRead = true
          })
          syncMailboxUnreadBadge({ get: this.$get }).catch(() => {})
        }
      } catch (e) {
        console.error('[TransactionNotice] 批量标记已读失败:', e)
      }
    },
    /**
     * 查询交易通知列表
     * @param {Number} pageNo - 页码
     * @param {Number} pageSize - 每页数量
     */
    async queryList(pageNo, pageSize) {
      try {
        const params = {
          itemType: 2, // 2-交易/订单通知
          page: pageNo,
          size: pageSize
        }

        const res = await this.$get('/inbox/list', params)

        if (res && res.data && res.data.items) {
          // 数据适配层: 将后端数据结构转换为前端需要的格式
          const list = res.data.items.map(item => ({
            id: item.id,
            title: item.title || '订单通知',
            content: item.content || '',
            createTime: item.createTime,
            imageUrl: item.extra && item.extra.imageUrl ? item.extra.imageUrl : '',
            relatedId: item.relatedId,
            isRead: Number(item.isRead) === 1
          }))

          await this.markCurrentListAsRead(list)
          this.$refs.paging.complete(list)
        } else {
          this.$refs.paging.complete([])
        }

      } catch (error) {
        console.error('[TransactionNotice][queryList] 查询失败:', error)
        this.$refs.paging.complete(false)
        uni.showToast({
          title: error.message || '加载失败',
          icon: 'none'
        })
      }
    },

    /**
     * 格式化时间显示
     * 根据时间距离智能显示: 今天、昨天、星期几、月日
     * @param {String} timeStr - 时间字符串
     * @returns {String} 格式化后的时间文本
     */
    formatTime(timeStr) {
      if (!timeStr) return ''

      const time = new Date(timeStr)
      const now = new Date()
      const today = new Date(now.getFullYear(), now.getMonth(), now.getDate())
      const yesterday = new Date(today - 86400000)
      const itemDate = new Date(time.getFullYear(), time.getMonth(), time.getDate())

      if (itemDate >= today) {
        return '今天'
      } else if (itemDate >= yesterday) {
        return '昨天'
      } else {
        const weekDays = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
        const weekAgo = new Date(today - 7 * 86400000)
        if (itemDate >= weekAgo) {
          return weekDays[time.getDay()]
        } else {
          return `${time.getMonth() + 1}月${time.getDate()}日`
        }
      }
    },

    /**
     * 查看订单详情
     * @param {Number} orderId - 订单ID
     */
    viewOrder(orderNo) {
      if (!orderNo) return

      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${orderNo}`
      })
    }
  },
  provide() {
    return {
      root: this,
    };
  },
};
</script>

<style scoped lang="scss">
.page-container {
  height: 100vh;
  display: flex;
  flex-direction: column;
  .page-header {
    padding: 0 30rpx;
  }
  .page-body {
    flex: 1;
    overflow: hidden;
  }
  .page-footer {
    padding: 0 30rpx;
    border-top: 1px solid #eee;
    .safe-area-inset-bottom {
      height: env(safe-area-inset-bottom);
    }
  }
}

.footer-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10rpx 0;
  .buttons {
    display: flex;
    .button {
      display: flex;
      align-items: center;
      justify-content: center;
      flex: 1;
      overflow: hidden;
      height: 80rpx;
      border: 1px solid #45a3fd;
      width: 250rpx;
      &:nth-child(1) {
        background-color: #fff;
        color: #45a3fd;
        border-radius: 80rpx 0 0 80rpx;
      }
      &:nth-child(2) {
        background-color: #45a3fd;
        color: #fff;
        border-radius: 0 80rpx 80rpx 0;
      }
    }
  }
}
::v-deep .u-waterfall {
  gap: 20rpx;
}

.product-item {
  box-shadow: rgba(99, 99, 99, 0.4) 0px 2px 8px 0px;
  margin-bottom: 30rpx;
  .cover {
    width: 100%;
    height: 300rpx;
  }
  .body {
    padding: 20rpx;
    .price {
      color: #e63f31;
      font-weight: bold;
    }
    .title {
      color: #555;
      font-size: 24rpx;
      margin-top: 8rpx;
    }
  }
}
</style>
