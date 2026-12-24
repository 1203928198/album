<template>
  <view class="product-batch-sync">
    <!-- 自定义导航栏 -->
    <view class="custom-navbar">
      <view class="navbar-content">
        <view class="navbar-title">商品批量转存</view>
      </view>
    </view>

    <!-- URL输入区域 -->
    <view class="url-input-section">
      <view class="section-title">
        <text>商品URL</text>
        <text class="tip">支持淘宝、拼多多、1688等平台</text>
      </view>
      <textarea
        class="url-textarea"
        v-model="urlText"
        placeholder="请粘贴商品URL，每行一个&#10;例如：&#10;https://item.taobao.com/item.htm?id=123456&#10;https://mobile.yangkeduo.com/goods.html?goods_id=456"
        placeholder-class="placeholder"
        :maxlength="-1"
      ></textarea>
      <view class="url-count">已输入 {{urlList.length}} 个商品URL</view>
    </view>

    <!-- 操作按钮 -->
    <view class="action-buttons">
      <button class="btn btn-parse" @click="parseUrls" :disabled="urlList.length === 0 || parsing">
        <text v-if="!parsing">解析商品</text>
        <text v-else>解析中...</text>
      </button>
      <button class="btn btn-setting" @click="openSettings">
        同步设置
      </button>
    </view>

    <!-- 解析结果列表 -->
    <view class="product-list" v-if="products.length > 0">
      <view class="list-header">
        <text>解析结果 ({{products.length}})</text>
        <view class="header-actions">
          <checkbox-group @change="checkAllChange">
            <checkbox :checked="isAllChecked" />
            <text>全选</text>
          </checkbox-group>
        </view>
      </view>

      <scroll-view class="product-scroll" scroll-y>
        <view
          class="product-item"
          v-for="(product, index) in products"
          :key="index"
          :class="{failed: product.parseStatus === 3}"
        >
          <checkbox-group @change="checkboxChange($event, index)">
            <checkbox :checked="product.checked" :disabled="product.parseStatus === 3" />
          </checkbox-group>

          <image
            class="product-image"
            :src="product.mainImage || '/static/placeholder.png'"
            mode="aspectFill"
            @error="imageError(index)"
          ></image>

          <view class="product-info">
            <view class="product-title">{{product.productTitle || '解析失败'}}</view>
            <view class="product-price" v-if="product.parseStatus === 2">
              <text class="original-price">原价: ¥{{product.originalPrice}}</text>
              <text class="final-price">售价: ¥{{product.finalPrice}}</text>
            </view>
            <view class="product-status">
              <text v-if="product.parseStatus === 0">待解析</text>
              <text v-else-if="product.parseStatus === 1" class="status-parsing">解析中...</text>
              <text v-else-if="product.parseStatus === 2" class="status-success">解析成功</text>
              <text v-else-if="product.parseStatus === 3" class="status-failed">解析失败: {{product.errorMessage}}</text>
            </view>
          </view>

          <view class="product-action">
            <u-icon name="close-circle" size="24" color="#999" @click="removeProduct(index)"></u-icon>
          </view>
        </view>
      </scroll-view>
    </view>

    <!-- 底部操作栏 -->
    <view class="footer-toolbar" v-if="products.length > 0">
      <view class="footer-info">
        <text>已选 {{checkedProducts.length}} 个</text>
      </view>
      <view class="footer-buttons">
        <button class="btn btn-clear" @click="clearAll">清空</button>
        <button
          class="btn btn-sync"
          @click="startSync"
          :disabled="checkedProducts.length === 0 || syncing"
        >
          <text v-if="!syncing">开始同步</text>
          <text v-else>同步中...</text>
        </button>
      </view>
      <view class="safe-area-inset-bottom"></view>
    </view>

    <!-- 同步进度弹窗 -->
    <u-modal
      v-model="showProgressModal"
      :title="syncProgress.status === 1 ? '同步中' : '同步完成'"
      :show-cancel-button="false"
      :show-confirm-button="syncProgress.status !== 1"
      confirm-text="完成"
      @confirm="closeProgressModal"
    >
      <view class="sync-progress">
        <u-progress
          :percent="syncProgressPercent"
          :show-percent="true"
          :striped="true"
          :striped-active="syncProgress.status === 1"
        ></u-progress>
        <view class="progress-text">
          <text>总数: {{syncProgress.totalCount}}</text>
          <text>成功: {{syncProgress.successCount}}</text>
          <text>失败: {{syncProgress.failedCount}}</text>
        </view>
      </view>
    </u-modal>

    <!-- 同步设置弹窗 -->
    <SyncSettingDialog ref="syncSettingDialog" @confirm="onSettingConfirm"></SyncSettingDialog>
  </view>
</template>

<script>
import SyncSettingDialog from './components/SyncSettingDialog.vue';

export default {
  components: {
    SyncSettingDialog
  },
  data() {
    return {
      urlText: '',
      products: [],
      parsing: false,
      syncing: false,
      showProgressModal: false,
      syncProgress: {
        taskNo: '',
        status: 0,
        totalCount: 0,
        successCount: 0,
        failedCount: 0
      },
      pollingTimer: null,
      syncSettings: {
        priceStrategy: 'percent_20', // 默认加价20%
        categoryId: null,
        defaultStock: 999
      }
    };
  },
  computed: {
    urlList() {
      return this.urlText
        .split('\n')
        .map(url => url.trim())
        .filter(url => url.length > 0);
    },
    isAllChecked() {
      return this.products.length > 0 &&
             this.products.filter(p => p.parseStatus === 2).every(p => p.checked);
    },
    checkedProducts() {
      return this.products.filter(p => p.checked && p.parseStatus === 2);
    },
    syncProgressPercent() {
      if (this.syncProgress.totalCount === 0) return 0;
      const completed = this.syncProgress.successCount + this.syncProgress.failedCount;
      return Math.round((completed / this.syncProgress.totalCount) * 100);
    }
  },
  methods: {
    // 解析商品URL
    async parseUrls() {
      if (this.urlList.length === 0) {
        uni.showToast({
          title: '请输入商品URL',
          icon: 'none'
        });
        return;
      }

      this.parsing = true;

      // 创建待解析产品列表
      this.products = this.urlList.map(url => ({
        sourceUrl: url,
        productTitle: '',
        originalPrice: 0,
        finalPrice: 0,
        mainImage: '',
        parseStatus: 0, // 0-待解析, 1-解析中, 2-成功, 3-失败
        errorMessage: '',
        checked: false
      }));

      // 逐个解析
      for (let i = 0; i < this.products.length; i++) {
        await this.parseProduct(i);
      }

      this.parsing = false;

      // 统计结果
      const successCount = this.products.filter(p => p.parseStatus === 2).length;
      const failedCount = this.products.filter(p => p.parseStatus === 3).length;

      uni.showToast({
        title: `解析完成！成功${successCount}个，失败${failedCount}个`,
        icon: 'none',
        duration: 2000
      });

      // 自动选中成功的商品
      this.products.forEach(p => {
        if (p.parseStatus === 2) {
          p.checked = true;
        }
      });
    },

    // 解析单个商品
    async parseProduct(index) {
      const product = this.products[index];
      product.parseStatus = 1; // 解析中

      try {
        const res = await this.$post('/productSync/parse', {
          url: product.sourceUrl,
          priceStrategy: this.syncSettings.priceStrategy
        });

        if (res.code === 200) {
          const data = res.data;
          product.productTitle = data.productTitle;
          product.originalPrice = data.originalPrice;
          product.finalPrice = data.finalPrice;
          product.mainImage = data.mainImage;
          product.parseStatus = 2; // 成功
        } else {
          product.parseStatus = 3; // 失败
          product.errorMessage = res.message || '解析失败';
        }
      } catch (error) {
        product.parseStatus = 3; // 失败
        product.errorMessage = error.message || '网络错误';
      }

      // 强制更新视图
      this.$set(this.products, index, product);
    },

    // 全选/取消全选
    checkAllChange(e) {
      const checked = e.detail.value.length > 0;
      this.products.forEach(p => {
        if (p.parseStatus === 2) {
          p.checked = checked;
        }
      });
    },

    // 单个勾选
    checkboxChange(e, index) {
      const checked = e.detail.value.length > 0;
      this.products[index].checked = checked;
    },

    // 移除商品
    removeProduct(index) {
      uni.showModal({
        title: '提示',
        content: '确定要移除这个商品吗？',
        success: (res) => {
          if (res.confirm) {
            this.products.splice(index, 1);
          }
        }
      });
    },

    // 清空所有
    clearAll() {
      uni.showModal({
        title: '提示',
        content: '确定要清空所有商品吗？',
        success: (res) => {
          if (res.confirm) {
            this.products = [];
            this.urlText = '';
          }
        }
      });
    },

    // 打开同步设置
    openSettings() {
      this.$refs.syncSettingDialog.open(this.syncSettings);
    },

    // 设置确认回调
    onSettingConfirm(settings) {
      this.syncSettings = settings;
      uni.showToast({
        title: '设置已保存',
        icon: 'success'
      });
    },

    // 开始同步
    async startSync() {
      if (this.checkedProducts.length === 0) {
        uni.showToast({
          title: '请选择要同步的商品',
          icon: 'none'
        });
        return;
      }

      this.syncing = true;

      try {
        // 构建请求数据
        const requestData = {
          products: this.checkedProducts.map(p => ({
            url: p.sourceUrl,
            priceStrategy: this.syncSettings.priceStrategy,
            categoryId: this.syncSettings.categoryId
          })),
          globalSettings: {
            defaultStock: this.syncSettings.defaultStock
          }
        };

        // 调用批量同步API
        const res = await this.$post('/productSync/sync/batch', requestData);

        if (res.code === 200) {
          const { taskNo, totalCount } = res.data;

          // 初始化进度信息
          this.syncProgress = {
            taskNo: taskNo,
            status: 1, // 处理中
            totalCount: totalCount,
            successCount: 0,
            failedCount: 0
          };

          // 显示进度弹窗
          this.showProgressModal = true;

          // 开始轮询任务状态
          this.startPolling();

        } else {
          throw new Error(res.message || '同步失败');
        }

      } catch (error) {
        uni.showToast({
          title: error.message || '同步失败',
          icon: 'none'
        });
      } finally {
        this.syncing = false;
      }
    },

    // 开始轮询任务状态
    startPolling() {
      this.pollingTimer = setInterval(async () => {
        try {
          const res = await this.$get(`/productSync/sync/task/${this.syncProgress.taskNo}`);

          if (res.code === 200) {
            const data = res.data;
            this.syncProgress.status = data.status;
            this.syncProgress.successCount = data.successCount;
            this.syncProgress.failedCount = data.failedCount;

            // 如果任务完成，停止轮询
            if (data.status !== 1) {
              this.stopPolling();

              // 显示完成提示
              uni.showToast({
                title: `同步完成！成功${data.successCount}个，失败${data.failedCount}个`,
                icon: 'none',
                duration: 3000
              });
            }
          }
        } catch (error) {
          console.error('轮询任务状态失败:', error);
        }
      }, 2000); // 每2秒轮询一次
    },

    // 停止轮询
    stopPolling() {
      if (this.pollingTimer) {
        clearInterval(this.pollingTimer);
        this.pollingTimer = null;
      }
    },

    // 关闭进度弹窗
    closeProgressModal() {
      this.showProgressModal = false;
      this.stopPolling();

      // 清空已同步的商品
      this.products = this.products.filter(p => !p.checked);
      if (this.products.length === 0) {
        this.urlText = '';
      }
    },

    // 图片加载失败
    imageError(index) {
      this.products[index].mainImage = '/static/placeholder.png';
    }
  },

  onUnload() {
    // 页面卸载时停止轮询
    this.stopPolling();
  }
};
</script>

<style scoped lang="scss">
.product-batch-sync {
  width: 100%;
  min-height: 100vh;
  background-color: #f5f5f5;
  display: flex;
  flex-direction: column;
}

/* 自定义导航栏 */
.custom-navbar {
  background-color: #fff;
  border-bottom: 1rpx solid #eee;

  .navbar-content {
    padding: 20rpx 30rpx;
    padding-top: calc(20rpx + env(safe-area-inset-top));
  }

  .navbar-title {
    font-size: 36rpx;
    font-weight: bold;
    color: #333;
    text-align: center;
  }
}

/* URL输入区域 */
.url-input-section {
  background-color: #fff;
  margin: 20rpx;
  border-radius: 16rpx;
  padding: 30rpx;

  .section-title {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 20rpx;

    text:first-child {
      font-size: 32rpx;
      font-weight: bold;
      color: #333;
    }

    .tip {
      font-size: 24rpx;
      color: #999;
    }
  }

  .url-textarea {
    width: 100%;
    min-height: 300rpx;
    background-color: #f7f7f7;
    border-radius: 12rpx;
    padding: 20rpx;
    font-size: 28rpx;
    line-height: 1.6;
  }

  .placeholder {
    color: #999;
  }

  .url-count {
    margin-top: 20rpx;
    font-size: 24rpx;
    color: #666;
    text-align: right;
  }
}

/* 操作按钮 */
.action-buttons {
  display: flex;
  gap: 20rpx;
  padding: 0 20rpx;
  margin-bottom: 20rpx;

  .btn {
    flex: 1;
    height: 80rpx;
    line-height: 80rpx;
    border-radius: 40rpx;
    font-size: 28rpx;
    border: none;

    &.btn-parse {
      background-color: #1989fa;
      color: #fff;
    }

    &.btn-setting {
      background-color: #fff;
      color: #1989fa;
      border: 1rpx solid #1989fa;
    }

    &:disabled {
      opacity: 0.6;
    }
  }

  .btn::after {
    border: none;
  }
}

/* 商品列表 */
.product-list {
  flex: 1;
  background-color: #fff;
  margin: 0 20rpx 20rpx;
  border-radius: 16rpx;
  padding: 30rpx;
  overflow: hidden;
  display: flex;
  flex-direction: column;

  .list-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 20rpx;
    padding-bottom: 20rpx;
    border-bottom: 1rpx solid #eee;

    text:first-child {
      font-size: 32rpx;
      font-weight: bold;
      color: #333;
    }

    .header-actions {
      display: flex;
      align-items: center;
      gap: 10rpx;
      font-size: 28rpx;
      color: #666;
    }
  }

  .product-scroll {
    flex: 1;
    max-height: 800rpx;
  }

  .product-item {
    display: flex;
    align-items: center;
    gap: 20rpx;
    padding: 20rpx 0;
    border-bottom: 1rpx solid #f5f5f5;

    &.failed {
      opacity: 0.5;
    }

    .product-image {
      width: 120rpx;
      height: 120rpx;
      border-radius: 8rpx;
      background-color: #f5f5f5;
    }

    .product-info {
      flex: 1;
      overflow: hidden;

      .product-title {
        font-size: 28rpx;
        color: #333;
        margin-bottom: 10rpx;
        overflow: hidden;
        text-overflow: ellipsis;
        display: -webkit-box;
        -webkit-line-clamp: 2;
        -webkit-box-orient: vertical;
      }

      .product-price {
        display: flex;
        gap: 20rpx;
        margin-bottom: 10rpx;

        .original-price {
          font-size: 24rpx;
          color: #999;
          text-decoration: line-through;
        }

        .final-price {
          font-size: 28rpx;
          color: #ff5000;
          font-weight: bold;
        }
      }

      .product-status {
        font-size: 24rpx;

        .status-parsing {
          color: #1989fa;
        }

        .status-success {
          color: #19be6b;
        }

        .status-failed {
          color: #f56c6c;
        }
      }
    }

    .product-action {
      display: flex;
      align-items: center;
      justify-content: center;
    }
  }
}

/* 底部操作栏 */
.footer-toolbar {
  background-color: #fff;
  border-top: 1rpx solid #eee;
  padding: 20rpx 30rpx;
  display: flex;
  justify-content: space-between;
  align-items: center;

  .footer-info {
    font-size: 28rpx;
    color: #666;
  }

  .footer-buttons {
    display: flex;
    gap: 20rpx;

    .btn {
      height: 60rpx;
      line-height: 60rpx;
      padding: 0 40rpx;
      border-radius: 30rpx;
      font-size: 26rpx;
      border: none;

      &.btn-clear {
        background-color: #f5f5f5;
        color: #666;
      }

      &.btn-sync {
        background-color: #1989fa;
        color: #fff;
      }

      &:disabled {
        opacity: 0.6;
      }
    }

    .btn::after {
      border: none;
    }
  }

  .safe-area-inset-bottom {
    height: env(safe-area-inset-bottom);
  }
}

/* 同步进度 */
.sync-progress {
  padding: 40rpx 20rpx;

  .progress-text {
    display: flex;
    justify-content: space-around;
    margin-top: 30rpx;
    font-size: 26rpx;
    color: #666;
  }
}
</style>
