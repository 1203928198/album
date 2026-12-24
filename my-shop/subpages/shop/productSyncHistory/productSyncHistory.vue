<template>
  <scroll-view scroll-y class="wallet-outer-scroll" :style="{ height: '100vh' }"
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
  <view class="sync-history-page">
    <!-- 自定义导航栏 -->
    <view class="custom-navbar">
      <view class="navbar-back" @click="goBack">
        <u-icon name="arrow-left" size="20" color="#333"></u-icon>
      </view>
      <view class="navbar-title">同步历史</view>
      <view class="navbar-placeholder"></view>
    </view>

    <!-- 筛选栏 -->
    <view class="filter-bar">
      <view class="filter-tabs">
        <view
          class="filter-tab"
          v-for="(tab, index) in statusTabs"
          :key="index"
          :class="{active: activeTab === index}"
          @click="switchTab(index)"
        >
          <text>{{tab.label}}</text>
          <text class="tab-count" v-if="tab.count > 0">({{tab.count}})</text>
        </view>
      </view>
    </view>

    <view class="page-content">
      <!-- 任务列表 -->
      <view class="task-list" v-if="taskList.length > 0">
        <view
          class="task-card"
          v-for="(task, index) in taskList"
          :key="index"
          @click="viewTaskDetail(task)"
        >
          <!-- 任务头部 -->
          <view class="task-header">
            <view class="task-info">
              <text class="task-no">任务编号：{{task.taskNo}}</text>
              <view class="task-status" :class="'status-' + task.status">
                <view :class="'status-dot status-' + task.status"></view>
                <text>{{getStatusText(task.status)}}</text>
              </view>
            </view>
            <view class="task-time">{{task.createTime}}</view>
          </view>

          <!-- 进度条 -->
          <view class="task-progress" v-if="task.status === 1">
            <view class="progress-info">
              <text class="progress-text">同步进度</text>
              <text class="progress-percent">{{task.successCount + task.failCount}}/{{task.totalCount}}</text>
            </view>
            <u-progress
              :percent="getProgressPercent(task)"
              :show-percent="false"
              :stroke-width="8"
              active-color="#1989fa"
            ></u-progress>
          </view>

          <!-- 任务统计 -->
          <view class="task-stats">
            <view class="stat-item">
              <text class="stat-label">总数</text>
              <text class="stat-value">{{task.totalCount}}</text>
            </view>
            <view class="stat-divider"></view>
            <view class="stat-item success">
              <text class="stat-label">成功</text>
              <text class="stat-value">{{task.successCount}}</text>
            </view>
            <view class="stat-divider"></view>
            <view class="stat-item fail" v-if="task.failCount > 0">
              <text class="stat-label">失败</text>
              <text class="stat-value">{{task.failCount}}</text>
            </view>
            <view class="stat-item pending" v-else>
              <text class="stat-label">待处理</text>
              <text class="stat-value">{{task.totalCount - task.successCount - task.failCount}}</text>
            </view>
          </view>

          <!-- 任务备注 -->
          <view class="task-remark" v-if="task.remark">
            <u-icon name="info-circle" size="14" color="#999"></u-icon>
            <text>{{task.remark}}</text>
          </view>

          <!-- 操作按钮 -->
          <view class="task-actions">
            <button
              class="action-btn btn-default"
              @click.stop="viewTaskDetail(task)"
            >
              查看详情
            </button>
            <button
              v-if="task.status === 1"
              class="action-btn btn-primary"
              @click.stop="refreshTask(task)"
            >
              <u-icon name="reload" size="14" color="#fff"></u-icon>
              <text>刷新</text>
            </button>
            <button
              v-if="task.status === 3 && task.failCount > 0"
              class="action-btn btn-warning"
              @click.stop="retryFailedProducts(task)"
            >
              重试失败项
            </button>
            <button
              v-if="task.status === 2 || task.status === 3"
              class="action-btn btn-danger"
              @click.stop="deleteTask(task)"
            >
              删除
            </button>
          </view>
        </view>
      </view>

      <!-- 空状态 -->
      <view class="empty-state" v-else-if="!loading">
        <image class="empty-image" src="/static/images/empty-box.png" mode="aspectFit"></image>
        <text class="empty-text">暂无同步记录</text>
        <button class="empty-btn" @click="goToSync">
          <u-icon name="plus" size="16" color="#fff"></u-icon>
          <text>去同步商品</text>
        </button>
      </view>

      <!-- 加载更多 -->
      <view class="load-more" v-if="taskList.length > 0">
        <text v-if="hasMore">加载更多...</text>
        <text v-else class="no-more">没有更多了</text>
      </view>
    </view>

    <!-- 任务详情弹窗 -->
    <u-popup v-model="showDetailModal" mode="bottom" border-radius="20">
      <view class="detail-modal">
        <view class="modal-header">
          <text class="modal-title">任务详情</text>
          <u-icon name="close" size="24" color="#666" @click="showDetailModal = false"></u-icon>
        </view>

        <scroll-view class="modal-content" scroll-y>
          <!-- 任务基本信息 -->
          <view class="detail-section">
            <view class="section-title">基本信息</view>
            <view class="detail-list">
              <view class="detail-item">
                <text class="detail-label">任务编号</text>
                <view class="detail-value">
                  <text>{{selectedTask.taskNo}}</text>
                  <text class="copy-btn" @click="copyTaskNo">复制</text>
                </view>
              </view>
              <view class="detail-item">
                <text class="detail-label">任务状态</text>
                <text class="detail-value">{{getStatusText(selectedTask.status)}}</text>
              </view>
              <view class="detail-item">
                <text class="detail-label">创建时间</text>
                <text class="detail-value">{{selectedTask.createTime}}</text>
              </view>
              <view class="detail-item" v-if="selectedTask.finishTime">
                <text class="detail-label">完成时间</text>
                <text class="detail-value">{{selectedTask.finishTime}}</text>
              </view>
            </view>
          </view>

          <!-- 同步设置 -->
          <view class="detail-section">
            <view class="section-title">同步设置</view>
            <view class="detail-list">
              <view class="detail-item">
                <text class="detail-label">加价策略</text>
                <text class="detail-value">{{getPriceStrategyText(selectedTask.priceStrategy)}}</text>
              </view>
              <view class="detail-item" v-if="selectedTask.categoryName">
                <text class="detail-label">商品分类</text>
                <text class="detail-value">{{selectedTask.categoryName}}</text>
              </view>
              <view class="detail-item">
                <text class="detail-label">默认库存</text>
                <text class="detail-value">{{selectedTask.defaultStock}}</text>
              </view>
            </view>
          </view>

          <!-- 商品列表 -->
          <view class="detail-section">
            <view class="section-title">
              <text>商品列表</text>
              <text class="section-count">共{{selectedTask.totalCount}}件</text>
            </view>
            <view class="product-list">
              <view
                class="product-item"
                v-for="(product, index) in taskProducts"
                :key="index"
              >
                <view class="product-status" :class="'status-' + product.status">
                  <u-icon
                    :name="getProductStatusIcon(product.status)"
                    size="16"
                    :color="getProductStatusColor(product.status)"
                  ></u-icon>
                </view>
                <image class="product-image" :src="product.imageUrl" mode="aspectFill"></image>
                <view class="product-info">
                  <text class="product-title">{{product.title}}</text>
                  <view class="product-price-row">
                    <text class="product-price">¥{{product.finalPrice}}</text>
                    <text class="product-source">{{product.sourceType}}</text>
                  </view>
                  <view class="product-error" v-if="product.status === 2 && product.errorMessage">
                    <text>失败原因：{{product.errorMessage}}</text>
                  </view>
                </view>
              </view>
            </view>
          </view>
        </scroll-view>

        <view class="modal-footer">
          <button class="modal-btn btn-default" @click="showDetailModal = false">关闭</button>
          <button
            v-if="selectedTask.status === 3 && selectedTask.failCount > 0"
            class="modal-btn btn-primary"
            @click="retryFailedProducts(selectedTask)"
          >
            重试失败项
          </button>
        </view>
      </view>
    </u-popup>
  </view>
  </scroll-view>
</template>

<script>
export default {
  data() {
    return {
      activeTab: 0,
      statusTabs: [
        { label: '全部', status: null, count: 0 },
        { label: '进行中', status: 1, count: 0 },
        { label: '已完成', status: 2, count: 0 },
        { label: '部分失败', status: 3, count: 0 }
      ],
      taskList: [],
      loading: false,
      hasMore: true,
      pageNum: 1,
      pageSize: 10,

      showDetailModal: false,
      selectedTask: {},
      taskProducts: [],

      pollingTimer: null
    };
  },
  onLoad() {
    this.loadTaskList();
    this.startPolling();
  },
  onUnload() {
    this.stopPolling();
  },
  onPullDownRefresh() {
    this.pageNum = 1;
    this.taskList = [];
    this.loadTaskList().then(() => {
      uni.stopPullDownRefresh();
    });
  },
  methods: {
    goBack() {
      uni.navigateBack();
    },

    // 切换标签
    switchTab(index) {
      this.activeTab = index;
      this.pageNum = 1;
      this.taskList = [];
      this.loadTaskList();
    },

    // 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
    async refreshData() {
      this.pageNum = 1;
      this.taskList = [];
      return this.loadTaskList();
    },
    // 加载任务列表 - 生产级真实API调用
    async loadTaskList() {
      if (this.loading) return;

      try {
        this.loading = true;

        const status = this.statusTabs[this.activeTab].status;

        // 调用真实API获取同步任务历史
        const res = await this.$get('/productSync/sync/tasks', {
          status: status === null ? 'all' : String(status),
          page: this.pageNum,
          pageSize: this.pageSize
        });

        if (res.code === 200 && res.data) {
          const data = res.data;

          // 格式化任务数据
          const formattedTasks = (data.items || []).map(task => ({
            id: task.id,
            taskNo: task.taskNo || `SYNC${task.id}`,
            status: task.status,
            totalCount: task.totalCount || 0,
            successCount: task.successCount || 0,
            failCount: task.failCount || 0,
            priceStrategy: task.priceStrategy || 'percent_20',
            categoryName: task.categoryName || '',
            defaultStock: task.defaultStock || 999,
            createTime: task.createTime || '',
            finishTime: task.finishTime || null,
            remark: task.remark || (task.status === 3 ? '部分商品同步失败，请重试' : null)
          }));

          if (this.pageNum === 1) {
            this.taskList = formattedTasks;
          } else {
            this.taskList.push(...formattedTasks);
          }

          this.hasMore = data.hasNext || false;
          this.updateTabCounts();

        } else {
          uni.showToast({
            title: res.message || '加载失败',
            icon: 'none'
          });
        }

      } catch (error) {
        console.error('加载同步任务列表失败:', error);
        uni.showToast({
          title: '网络错误，请稍后重试',
          icon: 'none'
        });
      } finally {
        this.loading = false;
      }
    },

    // 生成模拟数据 - 已移除，使用真实API
    // generateMockTasks() 方法已被移除，现在使用真实的后端API

    // 更新标签统计
    updateTabCounts() {
      this.statusTabs[0].count = this.taskList.length;
      this.statusTabs[1].count = this.taskList.filter(t => t.status === 1).length;
      this.statusTabs[2].count = this.taskList.filter(t => t.status === 2).length;
      this.statusTabs[3].count = this.taskList.filter(t => t.status === 3).length;
    },

    // 加载更多
    loadMore() {
      if (!this.hasMore || this.loading) return;
      this.pageNum++;
      this.loadTaskList();
    },

    // 查看任务详情
    async viewTaskDetail(task) {
      this.selectedTask = task;

      // ❌ P1 #39 - 后端API缺失: 需要实现 GET /productSync/sync/task/{taskNo}/products
      // 预期请求: GET /productSync/sync/task/SYNC123456/products?page=1&pageSize=100
      // 预期响应: {
      //   code: 200,
      //   data: {
      //     items: [
      //       {
      //         productId: 123,
      //         title: "商品标题",
      //         imageUrl: "https://...",
      //         sourceType: "1688|拼多多",
      //         finalPrice: 99.00,
      //         status: 0|1|2,  // 0:待处理, 1:成功, 2:失败
      //         errorMessage: "失败原因"  // 仅status=2时有值
      //       }
      //     ],
      //     total: 50
      //   }
      // }
      //
      // 功能说明: 获取同步任务中的所有商品明细
      // 实现方式: 联表查询sync_task和sync_product_item表
      //
      console.warn('[商品同步] 商品明细功能需要后端实现 GET /productSync/sync/task/{taskNo}/products');

      this.taskProducts = []; // 暂时设为空数组
      this.showDetailModal = true;
    },

    // 加载任务商品列表
    // ❌ P1 #40 - 后端API缺失: 需要实现 GET /productSync/sync/task/{taskNo}/products
    // 该方法预留用于后续实现商品明细列表功能
    // 依赖后端API: GET /productSync/sync/task/{taskNo}/products
    async loadTaskProducts(taskNo) {
      // 注释掉预期的实现代码
      // const res = await this.$get(`/productSync/sync/task/${taskNo}/products`, {
      //   page: 1,
      //   pageSize: 100
      // });
      // if (res.code === 200 && res.data) {
      //   this.taskProducts = res.data.items || [];
      // }
      console.warn('[商品同步] 当前版本暂不展示商品明细列表，待后端API实现');
      this.taskProducts = [];
    },

    // 刷新任务
    async refreshTask(task) {
      try {
        uni.showLoading({ title: '刷新中...' });

        // ✅ P1 #36修复: 调用真实API获取最新任务状态
        const res = await this.$get(`/productSync/sync/task/${task.taskNo}`);

        if (res.code === 200 && res.data) {
          // 更新任务数据
          const updatedTask = {
            id: res.data.id,
            taskNo: res.data.taskNo || task.taskNo,
            status: res.data.status,
            totalCount: res.data.totalCount || 0,
            successCount: res.data.successCount || 0,
            failCount: res.data.failCount || 0,
            priceStrategy: res.data.priceStrategy || task.priceStrategy,
            categoryName: res.data.categoryName || task.categoryName,
            defaultStock: res.data.defaultStock || task.defaultStock,
            createTime: res.data.createTime || task.createTime,
            finishTime: res.data.finishTime || null,
            remark: res.data.remark || (res.data.status === 3 ? '部分商品同步失败，请重试' : null)
          };

          // 更新列表中的任务
          const index = this.taskList.findIndex(t => t.taskNo === task.taskNo);
          if (index !== -1) {
            this.$set(this.taskList, index, updatedTask);
          }

          uni.hideLoading();
          uni.showToast({
            title: '刷新成功',
            icon: 'success'
          });

          this.updateTabCounts();

        } else {
          throw new Error(res.message || '刷新失败');
        }

      } catch (error) {
        uni.hideLoading();
        console.error('[商品同步] 刷新任务失败:', error);
        uni.showToast({
          title: error.message || '刷新失败',
          icon: 'none'
        });
      }
    },

    // 重试失败的商品
    retryFailedProducts(task) {
      uni.showModal({
        title: '提示',
        content: `确定要重试 ${task.failCount} 个失败的商品吗？`,
        success: async (res) => {
          if (res.confirm) {
            await this.doRetry(task);
          }
        }
      });
    },

    // 执行重试
    async doRetry(task) {
      try {
        uni.showLoading({ title: '重试中...' });

        // ❌ P1 #37 - 后端API缺失: 需要实现 POST /productSync/sync/retry
        // 预期请求: { taskNo: string }
        // 预期响应: { code: 200, message: "重试任务已创建" }
        //
        // 功能说明: 重新同步该任务中状态为失败的商品
        // 实现方式:
        //   1. 查询taskNo对应的所有status=2(失败)的商品记录
        //   2. 创建新的同步任务，只包含失败的商品
        //   3. 返回新任务编号
        //
        // 暂时使用模拟实现
        console.warn('[商品同步] 重试功能需要后端实现 POST /productSync/sync/retry');

        await this.mockDelay(1000);

        uni.hideLoading();
        uni.showToast({
          title: '重试功能开发中',
          icon: 'none'
        });

        // 注释掉预期的实现代码
        // const res = await this.$post('/productSync/sync/retry', {
        //   taskNo: task.taskNo
        // });
        // if (res.code === 200) {
        //   uni.showToast({ title: '已提交重试任务', icon: 'success' });
        //   this.showDetailModal = false;
        //   this.pageNum = 1;
        //   this.taskList = [];
        //   this.loadTaskList();
        // }

      } catch (error) {
        uni.hideLoading();
        uni.showToast({
          title: error.message || '重试失败',
          icon: 'none'
        });
      }
    },

    // 删除任务
    deleteTask(task) {
      uni.showModal({
        title: '提示',
        content: '确定要删除此任务记录吗？',
        success: async (res) => {
          if (res.confirm) {
            await this.doDelete(task);
          }
        }
      });
    },

    // 执行删除
    async doDelete(task) {
      try {
        uni.showLoading({ title: '删除中...' });

        // ❌ P1 #38 - 后端API缺失: 需要实现 POST /productSync/sync/task/delete
        // 预期请求: { taskNo: string }
        // 预期响应: { code: 200, message: "删除成功" }
        //
        // 功能说明: 删除同步任务记录（软删除或硬删除）
        // 实现方式:
        //   1. 验证任务存在且属于当前用户
        //   2. 验证任务状态为已完成(2)或部分失败(3)
        //   3. 更新deleted字段或物理删除记录
        //
        // 暂时使用模拟实现
        console.warn('[商品同步] 删除功能需要后端实现 POST /productSync/sync/task/delete');

        await this.mockDelay(500);

        uni.hideLoading();
        uni.showToast({
          title: '删除功能开发中',
          icon: 'none'
        });

        // 注释掉预期的实现代码
        // const res = await this.$post('/productSync/sync/task/delete', {
        //   taskNo: task.taskNo
        // });
        // if (res.code === 200) {
        //   uni.showToast({ title: '删除成功', icon: 'success' });
        //   this.pageNum = 1;
        //   this.taskList = [];
        //   this.loadTaskList();
        // }

      } catch (error) {
        uni.hideLoading();
        uni.showToast({
          title: error.message || '删除失败',
          icon: 'none'
        });
      }
    },

    // 复制任务编号
    copyTaskNo() {
      uni.setClipboardData({
        data: this.selectedTask.taskNo,
        success: () => {
          uni.showToast({
            title: '已复制任务编号',
            icon: 'success'
          });
        }
      });
    },

    // 去同步商品
    goToSync() {
      uni.navigateTo({
        url: '/subpages/shop/productBatchSync/productBatchSync'
      });
    },

    // 启动轮询（刷新进行中的任务）
    startPolling() {
      this.pollingTimer = setInterval(() => {
        const hasProcessing = this.taskList.some(task => task.status === 1);
        if (hasProcessing) {
          this.pageNum = 1;
          this.taskList = [];
          this.loadTaskList();
        }
      }, 5000); // 每5秒刷新一次
    },

    // 停止轮询
    stopPolling() {
      if (this.pollingTimer) {
        clearInterval(this.pollingTimer);
        this.pollingTimer = null;
      }
    },

    // 获取状态文本
    getStatusText(status) {
      const statusMap = {
        0: '待处理',
        1: '进行中',
        2: '已完成',
        3: '部分失败'
      };
      return statusMap[status] || '未知';
    },

    // 获取进度百分比
    getProgressPercent(task) {
      if (task.totalCount === 0) return 0;
      return Math.floor(((task.successCount + task.failCount) / task.totalCount) * 100);
    },

    // 获取加价策略文本
    getPriceStrategyText(strategy) {
      if (strategy.startsWith('percent_')) {
        const percent = strategy.replace('percent_', '');
        return `加价${percent}%`;
      } else if (strategy.startsWith('fixed_')) {
        const amount = strategy.replace('fixed_', '');
        return `加价${amount}元`;
      }
      return '未设置';
    },

    // 获取商品状态图标
    getProductStatusIcon(status) {
      const iconMap = {
        0: 'clock',
        1: 'checkmark-circle',
        2: 'close-circle'
      };
      return iconMap[status] || 'question-circle';
    },

    // 获取商品状态颜色
    getProductStatusColor(status) {
      const colorMap = {
        0: '#ff9900',
        1: '#19be6b',
        2: '#f56c6c'
      };
      return colorMap[status] || '#999';
    },

    // 格式化时间
    formatTime(timestamp) {
      const date = new Date(timestamp);
      const year = date.getFullYear();
      const month = String(date.getMonth() + 1).padStart(2, '0');
      const day = String(date.getDate()).padStart(2, '0');
      const hour = String(date.getHours()).padStart(2, '0');
      const minute = String(date.getMinutes()).padStart(2, '0');
      return `${year}-${month}-${day} ${hour}:${minute}`;
    },

    // 模拟延迟
    mockDelay(ms) {
      return new Promise(resolve => setTimeout(resolve, ms));
    }
  }
};
</script>

<style scoped lang="scss">
.sync-history-page {
  width: 100%;
  background-color: #f5f5f5;
  display: flex;
  flex-direction: column;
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

/* 筛选栏 */
.filter-bar {
  background-color: #fff;
  padding: 20rpx 30rpx;
  border-bottom: 1rpx solid #eee;

  .filter-tabs {
    display: flex;
    gap: 30rpx;

    .filter-tab {
      padding: 10rpx 20rpx;
      border-radius: 20rpx;
      font-size: 26rpx;
      color: #666;
      background-color: #f5f5f5;
      transition: all 0.3s;

      .tab-count {
        margin-left: 5rpx;
        color: #999;
      }

      &.active {
        background-color: #1989fa;
        color: #fff;

        .tab-count {
          color: rgba(255, 255, 255, 0.8);
        }
      }
    }
  }
}

/* 页面内容 */
.page-content {
  flex: 1;
  padding: 20rpx;
}

/* 任务列表 */
.task-list {
  .task-card {
    background-color: #fff;
    border-radius: 16rpx;
    padding: 30rpx;
    margin-bottom: 20rpx;
    box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.05);

    .task-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      margin-bottom: 20rpx;

      .task-info {
        flex: 1;

        .task-no {
          font-size: 26rpx;
          color: #666;
          display: block;
          margin-bottom: 10rpx;
        }

        .task-status {
          display: inline-flex;
          align-items: center;
          gap: 8rpx;
          padding: 8rpx 16rpx;
          border-radius: 20rpx;
          font-size: 24rpx;

          .status-dot {
            width: 12rpx;
            height: 12rpx;
            border-radius: 50%;
          }

          &.status-0,
          &.status-1 {
            background-color: #fff7e6;
            color: #ff9900;

            .status-dot {
              background-color: #ff9900;
            }
          }

          &.status-2 {
            background-color: #e8f5e9;
            color: #19be6b;

            .status-dot {
              background-color: #19be6b;
            }
          }

          &.status-3 {
            background-color: #fff3e0;
            color: #ff6b6b;

            .status-dot {
              background-color: #ff6b6b;
            }
          }
        }
      }

      .task-time {
        font-size: 24rpx;
        color: #999;
      }
    }

    .task-progress {
      margin-bottom: 20rpx;

      .progress-info {
        display: flex;
        justify-content: space-between;
        align-items: center;
        margin-bottom: 10rpx;

        .progress-text {
          font-size: 26rpx;
          color: #666;
        }

        .progress-percent {
          font-size: 24rpx;
          color: #1989fa;
          font-weight: bold;
        }
      }
    }

    .task-stats {
      display: flex;
      align-items: center;
      padding: 20rpx;
      background-color: #f7f9fc;
      border-radius: 12rpx;
      margin-bottom: 20rpx;

      .stat-item {
        flex: 1;
        text-align: center;

        .stat-label {
          font-size: 24rpx;
          color: #999;
          display: block;
          margin-bottom: 8rpx;
        }

        .stat-value {
          font-size: 32rpx;
          font-weight: bold;
          color: #333;
        }

        &.success .stat-value {
          color: #19be6b;
        }

        &.fail .stat-value {
          color: #f56c6c;
        }

        &.pending .stat-value {
          color: #ff9900;
        }
      }

      .stat-divider {
        width: 1rpx;
        height: 40rpx;
        background-color: #e0e0e0;
      }
    }

    .task-remark {
      display: flex;
      align-items: center;
      gap: 10rpx;
      padding: 15rpx;
      background-color: #fff7e6;
      border-radius: 8rpx;
      font-size: 24rpx;
      color: #ff9900;
      margin-bottom: 20rpx;
    }

    .task-actions {
      display: flex;
      gap: 15rpx;
      justify-content: flex-end;

      .action-btn {
        height: 60rpx;
        line-height: 60rpx;
        padding: 0 25rpx;
        border-radius: 30rpx;
        font-size: 24rpx;
        border: none;
        display: flex;
        align-items: center;
        gap: 8rpx;

        &.btn-default {
          background-color: #f5f5f5;
          color: #666;
        }

        &.btn-primary {
          background-color: #1989fa;
          color: #fff;
        }

        &.btn-warning {
          background-color: #ff9900;
          color: #fff;
        }

        &.btn-danger {
          background-color: #f56c6c;
          color: #fff;
        }
      }

      .action-btn::after {
        border: none;
      }
    }
  }
}

/* 空状态 */
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 100rpx 0;

  .empty-image {
    width: 300rpx;
    height: 300rpx;
    margin-bottom: 30rpx;
  }

  .empty-text {
    font-size: 28rpx;
    color: #999;
    margin-bottom: 40rpx;
  }

  .empty-btn {
    width: 300rpx;
    height: 80rpx;
    line-height: 80rpx;
    background: linear-gradient(135deg, #4facfe 0%, #00f2fe 100%);
    color: #fff;
    border-radius: 40rpx;
    font-size: 28rpx;
    border: none;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 10rpx;
  }

  .empty-btn::after {
    border: none;
  }
}

/* 加载更多 */
.load-more {
  text-align: center;
  padding: 30rpx 0;
  font-size: 24rpx;
  color: #999;

  .no-more {
    color: #ccc;
  }
}

/* 任务详情弹窗 */
.detail-modal {
  width: 100%;
  max-height: 80vh;
  background-color: #fff;
  border-radius: 20rpx 20rpx 0 0;
  display: flex;
  flex-direction: column;

  .modal-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 30rpx;
    border-bottom: 1rpx solid #eee;

    .modal-title {
      font-size: 32rpx;
      font-weight: bold;
      color: #333;
    }
  }

  .modal-content {
    flex: 1;
    padding: 30rpx;
    max-height: 60vh;

    .detail-section {
      margin-bottom: 30rpx;

      .section-title {
        font-size: 28rpx;
        font-weight: bold;
        color: #333;
        margin-bottom: 20rpx;
        display: flex;
        justify-content: space-between;
        align-items: center;

        .section-count {
          font-size: 24rpx;
          color: #999;
          font-weight: normal;
        }
      }

      .detail-list {
        background-color: #f7f9fc;
        border-radius: 12rpx;
        padding: 20rpx;

        .detail-item {
          display: flex;
          justify-content: space-between;
          align-items: center;
          padding: 15rpx 0;
          border-bottom: 1rpx solid #eee;

          &:last-child {
            border-bottom: none;
          }

          .detail-label {
            font-size: 26rpx;
            color: #666;
          }

          .detail-value {
            font-size: 26rpx;
            color: #333;
            display: flex;
            align-items: center;
            gap: 20rpx;

            .copy-btn {
              font-size: 24rpx;
              color: #1989fa;
            }
          }
        }
      }

      .product-list {
        .product-item {
          display: flex;
          align-items: center;
          gap: 20rpx;
          padding: 20rpx;
          background-color: #f7f9fc;
          border-radius: 12rpx;
          margin-bottom: 15rpx;

          .product-status {
            display: flex;
            align-items: center;
            justify-content: center;
          }

          .product-image {
            width: 100rpx;
            height: 100rpx;
            border-radius: 8rpx;
            background-color: #fff;
          }

          .product-info {
            flex: 1;
            display: flex;
            flex-direction: column;
            gap: 8rpx;

            .product-title {
              font-size: 26rpx;
              color: #333;
              overflow: hidden;
              text-overflow: ellipsis;
              display: -webkit-box;
              -webkit-line-clamp: 2;
              -webkit-box-orient: vertical;
            }

            .product-price-row {
              display: flex;
              justify-content: space-between;
              align-items: center;

              .product-price {
                font-size: 28rpx;
                color: #ff5000;
                font-weight: bold;
              }

              .product-source {
                font-size: 24rpx;
                color: #999;
                padding: 4rpx 12rpx;
                background-color: #fff;
                border-radius: 10rpx;
              }
            }

            .product-error {
              font-size: 24rpx;
              color: #f56c6c;
              padding: 8rpx 12rpx;
              background-color: #fff3f3;
              border-radius: 8rpx;
            }
          }
        }
      }
    }
  }

  .modal-footer {
    display: flex;
    gap: 20rpx;
    padding: 30rpx;
    border-top: 1rpx solid #eee;

    .modal-btn {
      flex: 1;
      height: 80rpx;
      line-height: 80rpx;
      border-radius: 40rpx;
      font-size: 28rpx;
      border: none;

      &.btn-default {
        background-color: #f5f5f5;
        color: #666;
      }

      &.btn-primary {
        background-color: #1989fa;
        color: #fff;
      }
    }

    .modal-btn::after {
      border: none;
    }
  }
}
</style>
