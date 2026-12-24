<template>
  <view class="official-notice">
    <!-- 下拉刷新区域 -->
    <view class="refresh-container" :style="{ height: refreshHeight + 'px' }">
      <view class="refresh-content" :class="{ refreshing: isRefreshing }">
        <text class="refresh-text">{{ refreshText }}</text>
      </view>
    </view>

    <!-- 通知列表 -->
    <view
      class="notice-list"
      @touchstart="touchStart"
      @touchmove="touchMove"
      @touchend="touchEnd"
    >
      <view
        class="notice-item"
        v-for="(item, index) in noticeList"
        :key="index"
      >
        <view class="notice-header">
          <view class="sender-info">
            <image class="avatar" :src="getSenderAvatar(item)" mode="aspectFill"></image>
            <view class="sender-detail">
              <text class="sender-name">{{ item.sender }}</text>
              <view class="date-badge">
                <text class="notice-date">{{ formatDate(item.date) }}</text>
              </view>
            </view>
          </view>
        </view>
        <view class="notice-content">
          <text class="notice-title">{{ item.title }}</text>
          <text class="notice-desc">{{ truncateContent(item.content) }}</text>
        </view>
        <view class="notice-footer">
          <view class="detail-btn" @click="viewDetail(item)">
            <text class="detail-btn-text">查看详情</text>
          </view>
        </view>
      </view>

      <!-- 空状态 -->
      <!-- 空状态：区分「加载失败」与「确实没有该身份的公告」，
           原来两种都显示“暂无官方通知”，2026-10 接入管理端公告后买家侧常为空，容易误判成故障 -->
      <view v-if="!loading && noticeList.length === 0" class="empty-state">
        <u-icon name="bell" size="100" color="#ddd"></u-icon>
        <text class="empty-text">{{ loadError ? '公告加载失败，下拉刷新重试' : '暂无官方通知' }}</text>
      </view>

      <!-- 加载更多指示器 -->
      <view class="load-more" v-if="noticeList.length > 0 && hasMore">
        <text class="load-more-text">{{ loading ? '加载中...' : '上拉加载更多' }}</text>
      </view>
      <view class="no-more" v-if="noticeList.length > 0 && !hasMore">
        <text class="no-more-text">没有更多通知了</text>
      </view>
    </view>
  </view>
</template>

<script>
// 公告未读进度线工具：本设备“上次看到的最新公告时间”，用于信箱红点（见 utils/announcementSeen.js）
import { advanceAnnouncementSeenTime } from '@/utils/announcementSeen.js'

export default {
  data() {
    return {
      noticeList: [],
      page: 1,
      pageSize: 10,
      hasMore: true,
      loading: false,
      isRefreshing: false,
      refreshHeight: 0,
      refreshText: "下拉刷新",
      startY: 0,
      currentY: 0,
      senderAvatars: {
        '系统管理员': 'https://img.icons8.com/fluency/96/admin-settings-male.png',
        '平台客服': 'https://img.icons8.com/fluency/96/customer-support.png',
        '安全中心': 'https://img.icons8.com/fluency/96/shield.png',
        '官方': 'https://img.icons8.com/fluency/96/verified-badge.png'
      },
      defaultAvatar: 'https://img.icons8.com/fluency/96/verified-badge.png',
      // 公告没有“已读”字段，这里记录本次会话已上报过进度的身份，避免每次翻页都写存储
      seenAudience: null,
      // 加载失败标记：仅用于空态文案（区分“加载失败”与“暂无公告”）
      loadError: false
    };
  },
  mounted() {
    this.loadData();
  },
  onShow() {
    /*
     * 【2026-10-21 新增】页面重新显示时刷新。
     * 原逻辑只有 mounted() 拉一次；用户在「我的」里切换买家/卖家后返回本页，
     * 列表仍是旧身份的公告，表现为“买家看到卖家公告”。
     * 首次显示由 mounted 负责，这里用 firstShow 跳过首帧的重复请求。
     */
    if (!this._firstShown) {
      this._firstShown = true;
      return;
    }
    this.page = 1;
    this.loadData();
  },
  methods: {
    /*
     * 解析当前身份对应的「公告对象」（1=买家公告，2=卖家公告）。
     *
     * 【2026-10-21】原实现：只调 /user/view-mode，失败返回 null → 请求不传 audience → 后端按“不过滤”
     * 返回全部，买家/卖家公告混看。当时改为「服务端 view-mode → 本地 store.state.isSeller → 默认买家」。
     *
     * 【2026-10-26 重写】甲方实测仍出现「切到卖家后官方通知里还是买家公告」，根因是
     * **本地身份与服务端身份不同步**：切换按钮的 POST 失败时被静默吞掉，服务端 view_mode 仍是 buy，
     * 而 /public/announcements 对已登录用户只认服务端 view_mode，于是无论前端传 2 都返回买家公告。
     *
     * 现实现：交给 store 的 ensureSellerStatusConsistent 统一处理
     *   - 服务端为权威；两端不一致时按本地意图补推一次（自愈）；
     *   - 补推失败则把本地回滚成服务端值，保证「界面身份 = 数据口径」；
     *   - 未登录/接口异常时退回本地身份，最后兜底买家（宁可少给，不能把卖家公告给买家）。
     *
     * @returns {Promise<Number>} 1=买家公告，2=卖家公告
     */
    async resolveAudience() {
      try {
        const store = this.$store
        if (store && typeof store.dispatch === 'function') {
          const isSeller = await store.dispatch('ensureSellerStatusConsistent')
          return isSeller ? 2 : 1
        }
      } catch (e) {
        console.warn('[OfficialNotice] 解析买卖家身份失败，改用本地身份兜底:', e)
      }
      // 兜底：store 里的本地身份（我的页「切换买家/切换卖家」维护）
      try {
        const store = this.$store
        if (store && store.state && typeof store.state.isSeller === 'boolean') {
          return store.state.isSeller ? 2 : 1
        }
      } catch (e) {
        /* store 不可用时走默认值 */
      }
      // 默认买家：宁可少给，也不能把卖家公告展示给买家
      return 1
    },
    /*
     * 【2026-10-21 重写】加载公告列表。
     *
     * 原逻辑：GET /inbox/list?itemType=4（读 inbox_item 站内信表）+ 可选 audience，
     * 管理员在「公告发布」里发布的公告（admin_article）根本不在这个数据源里。
     * 改为：GET /public/announcements（直接读 admin_article 的已发布记录），按身份过滤：
     *  - 已登录：后端以 sys_user_pref.view_mode 为准，前端传的 audience 只作兜底；
     *  - 未登录：后端使用前端传的 audience（本地身份）。
     * 失败降级：新接口异常时回退旧的 /inbox/list，保证升级前的历史通知仍可查看，
     * 同时在空态文案上标注“加载失败”，避免把故障显示成“暂无通知”。
     */
    async loadData() {
      if (this.loading) return;

      this.loading = true;
      this.loadError = false;

      try {
        const audience = await this.resolveAudience()
        const params = {
          audience,
          page: this.page,
          size: this.pageSize
        }
        const res = await this.$get('/public/announcements', params, {
          showLoading: false
        })

        if (res && res.code === 200 && res.data) {
          const data = res.data.items || []
          /*
           * 字段映射：公开接口未单独返回“发送人”，统一显示为「官方」，
           * 时间取 publishTime（后端已回退 publish_time → update_time → create_time，不会为空）。
           * 同时保留 id/audience，便于后续做“按公告维度已读”（本轮不做）。
           */
          const formattedNotices = data.map(notice => ({
            id: notice.id,
            avatar: this.defaultAvatar,
            sender: '官方',
            date: notice.publishTime || '',
            title: notice.title || '无标题',
            content: notice.content || '',
            audience: notice.audience,
            isTop: notice.isTop,
            isRead: true // 公告无 per-user 已读状态，列表不再显示未读样式
          }))

          if (this.page === 1) {
            this.noticeList = formattedNotices
          } else {
            this.noticeList = [...this.noticeList, ...formattedNotices]
          }

          // 判断是否还有更多数据
          const total = Number(res.data.total || 0)
          const page = Number(res.data.page || this.page)
          const size = Number(res.data.size || this.pageSize)
          this.hasMore = page * size < total

          /*
           * 进度线前移：把“本次看到的公告里最新的一条时间”记到本地，
           * 信箱首页据此计算红点（utils/announcementSeen.js）。
           * 只在第一页且拿到数据时推进，避免翻页时用旧数据误推进度线。
           */
          if (this.page === 1 && formattedNotices.length > 0) {
            const newest = formattedNotices
              .map(item => item.date)
              .filter(Boolean)
              .sort()
              .pop()
            if (newest) {
              advanceAnnouncementSeenTime(audience, newest)
              this.seenAudience = audience
            }
          }
        } else {
          // 接口返回非 200：降级到旧接口，尽量不让用户看到空列表
          console.warn('[OfficialNotice] 公开公告接口返回异常，降级读取站内信:', res && res.message)
          await this.loadLegacyInbox(audience)
        }
      } catch (err) {
        console.error('获取官方通知失败:', err)
        // 异常同样降级：旧接口能拿到历史站内通知就先展示，拿不到再提示失败
        try {
          await this.loadLegacyInbox(await this.resolveAudience())
        } catch (fallbackErr) {
          this.loadError = true
          if (this.page === 1) this.noticeList = []
          uni.showToast({
            title: '网络错误，请稍后重试',
            icon: 'none'
          })
        }
      } finally {
        this.loading = false
        this.isRefreshing = false
        this.refreshHeight = 0
        this.refreshText = "下拉刷新"
      }
    },
    /*
     * 【2026-10-21 新增】旧数据源降级读取（/inbox/list?itemType=4 读 inbox_item）。
     *
     * 保留原因：小程序升级存在灰度期，且管理员切换到新公告前历史站内通知只在 inbox_item；
     * 新接口不可用时至少能显示这部分内容。这里只做“兜底展示”，不再做已读上报 ——
     * 避免对不再展示的旧数据写入已读状态。
     *
     * @param {Number} audience 1=买家，2=卖家
     */
    async loadLegacyInbox(audience) {
      const res = await this.$get('/inbox/list', {
        itemType: 4,
        audience,
        page: this.page,
        size: this.pageSize
      }, {
        showLoading: false
      })
      if (!(res && res.code === 200 && res.data)) {
        throw new Error('旧站内信接口也失败')
      }
      const data = res.data.items || []
      const formatted = data.map(notice => ({
        id: notice.id,
        avatar: this.defaultAvatar,
        sender: notice.senderNickname || '官方',
        date: notice.createTime || '',
        title: notice.title || '无标题',
        content: notice.content || '',
        isRead: notice.isRead
      }))
      this.noticeList = this.page === 1 ? formatted : [...this.noticeList, ...formatted]
      const total = Number(res.data.total || 0)
      const page = Number(res.data.page || this.page)
      const size = Number(res.data.size || this.pageSize)
      this.hasMore = page * size < total
    },

    // 加载更多
    loadMore() {
      if (this.loading || !this.hasMore) return;

      this.page++;
      this.loadData();
    },

    // 刷新数据
    refreshData() {
      this.isRefreshing = true;
      this.refreshText = "正在刷新...";
      this.page = 1;
      this.loadData();
    },

    // 触摸开始
    touchStart(e) {
      this.startY = e.touches[0].pageY;
    },

    // 触摸移动
    touchMove(e) {
      if (this.isRefreshing) return;

      this.currentY = e.touches[0].pageY;
      const moveY = this.currentY - this.startY;

      if (moveY > 0 && window.scrollY <= 0) {
        e.preventDefault();

        // 计算下拉距离，最大为80
        let height = Math.min(moveY, 80);
        this.refreshHeight = height;

        if (height >= 60) {
          this.refreshText = "释放立即刷新";
        } else {
          this.refreshText = "下拉刷新";
        }
      }
    },

    // 触摸结束
    touchEnd() {
      if (this.refreshHeight >= 60) {
        this.refreshData();
      } else {
        this.refreshHeight = 0;
      }
    },

    getSenderAvatar(item) {
      if (item.sender && this.senderAvatars[item.sender]) {
        return this.senderAvatars[item.sender]
      }
      return this.defaultAvatar
    },

    formatDate(dateStr) {
      if (!dateStr) return ''
      // 只保留 yyyy-MM-dd HH:mm 部分
      return dateStr.length > 16 ? dateStr.substring(0, 16) : dateStr
    },

    truncateContent(content) {
      if (!content) return ''
      return content.length > 80 ? content.substring(0, 80) + '...' : content
    },

    // 查看详情
    viewDetail(item) {
      uni.navigateTo({
        url: "/subpages/shop/noticeDetail/noticeDetail?item=" + encodeURIComponent(JSON.stringify(item)),
      });
    },

    // 滚动触底事件（用于页面滚动加载）
    onReachBottom() {
      this.loadMore();
    }
  },
};
</script>

<style lang="scss" scoped>
.official-notice {
  min-height: 100vh;
  background-color: #f5f6fa;
  padding: 24rpx;
  position: relative;
  overflow: hidden;
}

.refresh-container {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  display: flex;
  justify-content: center;
  align-items: center;
  overflow: hidden;
  transition: height 0.3s;
}

.refresh-content {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 80rpx;

  &.refreshing .refresh-text {
    color: #45a3fd;
  }
}

.refresh-text {
  font-size: 26rpx;
  color: #999;
}

.notice-list {
  position: relative;
  z-index: 1;
}

.notice-item {
  background: #fff;
  border-radius: 20rpx;
  padding: 36rpx 32rpx;
  margin-bottom: 24rpx;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
}

.notice-header {
  margin-bottom: 24rpx;
}

.sender-info {
  display: flex;
  align-items: center;

  .avatar {
    width: 80rpx;
    height: 80rpx;
    border-radius: 50%;
    margin-right: 20rpx;
    background: #f0f0f0;
  }

  .sender-detail {
    flex: 1;

    .sender-name {
      font-size: 30rpx;
      color: #222;
      font-weight: 600;
      display: block;
    }
  }
}

.date-badge {
  display: inline-flex;
  background: #eef4ff;
  border-radius: 8rpx;
  padding: 4rpx 14rpx;
  margin-top: 8rpx;

  .notice-date {
    font-size: 22rpx;
    color: #5b8def;
  }
}

.notice-content {
  padding-left: 4rpx;

  .notice-title {
    font-size: 32rpx;
    color: #222;
    font-weight: bold;
    margin-bottom: 16rpx;
    display: block;
    line-height: 1.4;
  }

  .notice-desc {
    font-size: 28rpx;
    color: #666;
    line-height: 1.7;
    display: block;
  }
}

.notice-footer {
  margin-top: 28rpx;
  display: flex;
  justify-content: center;
}

.detail-btn {
  background: linear-gradient(135deg, #45a3fd, #3576f5);
  border-radius: 36rpx;
  padding: 14rpx 60rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;

  &:active {
    opacity: 0.85;
  }
}

.detail-btn-text {
  color: #fff;
  font-size: 28rpx;
  font-weight: 500;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 200rpx 0;

  .empty-text {
    margin-top: 24rpx;
    font-size: 30rpx;
    color: #999;
  }
}

.load-more, .no-more {
  text-align: center;
  padding: 30rpx;
  font-size: 26rpx;
  color: #999;
}

.no-more-text {
  color: #ccc;
}
</style>
