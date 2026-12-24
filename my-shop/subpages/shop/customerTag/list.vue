<template>
  <view class="page-container">
    <view class="page-body">
      <view class="first-list" v-if="dataList.length > 0">
        <view class="first-item" v-for="(item, index) in dataList" :key="item.id">
          <view style="font-size: 30rpx; flex: 1">
            <view>{{ item.name }} ({{ item.children ? item.children.length : 0 }})</view>
            <view style="margin-top: 10rpx; font-size: 24rpx; color: #888">
              {{ getCustomerNames(item.children) }}
            </view>
          </view>
          <view
            style="
              font-size: 24rpx;
              display: flex;
              align-items: center;
              gap: 16rpx;
            "
          >
            <view style="color: #1d82fe" @click="handleEdit(item)">修改</view>
            <view style="color: #e33c2f" @click="handleDelete(item)">删除</view>
          </view>
        </view>
      </view>
      <view v-else class="empty-container">
        <image src="/subpages/shop/customerTag/static/customer-tag-empty-card.png" class="empty-image" mode="aspectFit"></image>
        <text class="empty-text">暂无客户标签</text>
      </view>
    </view>
    <view class="page-footer">
      <u-button type="primary" shape="circle" @click="handleEdit(null)"
        >添加</u-button
      >
      <view class="safe-area-inset-bottom"></view>
    </view>
  </view>
</template>

<script>
export default {
  components: {},
  data() {
    return {
      dataList: [],
    };
  },
  onShow() {
    // 【验证版本标识】如果看到这个提示，说明代码已更新
    console.log('✅ 客户标签列表 - 生产版本 v2.0 - 已对接真实API');
    // 每次显示页面时重新加载数据
    this.loadTagList();
  },
  methods: {
    /**
     * 加载客户标签列表
     */
    async loadTagList() {
      try {
        const res = await this.$get('/customer/tag/list');
        if (res.code === 200) {
          this.dataList = res.data || [];
        } else {
          uni.showToast({
            title: res.message || '加载失败',
            icon: 'none'
          });
        }
      } catch (error) {
        console.error('加载客户标签列表失败:', error);
        uni.showToast({
          title: '加载失败，请重试',
          icon: 'none'
        });
      }
    },

    /**
     * 获取客户名称列表（用于显示）
     */
    getCustomerNames(children) {
      if (!children || children.length === 0) {
        return '暂无成员';
      }
      return children.map(c => c.nickname || c.username).join('、');
    },

    navigateTo(url) {
      uni.navigateTo({
        url,
      });
    },

    /**
     * 删除标签
     */
    handleDelete(item) {
      uni.showModal({
        title: "提示",
        content: `确定删除标签"${item.name}"吗？`,
        success: async (res) => {
          if (res.confirm) {
            try {
              const result = await this.$post(`/customer/tag/delete/${item.id}`);
              if (result.code === 200) {
                uni.showToast({
                  title: '删除成功',
                  icon: 'success'
                });
                // 重新加载列表
                this.loadTagList();
              } else {
                uni.showToast({
                  title: result.message || '删除失败',
                  icon: 'none'
                });
              }
            } catch (error) {
              console.error('删除标签失败:', error);
              uni.showToast({
                title: '删除失败，请重试',
                icon: 'none'
              });
            }
          }
        },
      });
    },

    /**
     * 编辑标签
     */
    handleEdit(item) {
      this.navigateTo(
        item
          ? `/subpages/shop/customerTag/edit?id=${item.id}`
          : `/subpages/shop/customerTag/edit`
      );
    },
  },
};
</script>

<style scoped lang="scss">
.first-list {
  padding: 0 30rpx;
  .first-item {
    display: flex;
    align-items: center;
    gap: 20rpx;
    padding: 20rpx 0;
    &:not(:first-child) {
      border-top: 1rpx solid #f0f0f0;
    }
  }
}

.empty-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 200rpx 0;

  .empty-image {
    width: 300rpx;
    height: 300rpx;
    margin-bottom: 40rpx;
  }

  .empty-text {
    font-size: 28rpx;
    color: #999;
  }
}

.page-container {
  height: 100vh;
  display: flex;
  flex-direction: column;
  background-color: #fff;

  .page-header {
    padding: 0 30rpx;
  }
  .page-body {
    flex: 1;
    overflow: auto;
  }
  .page-footer {
    padding: 20rpx 30rpx;
    border-top: 1px solid #eee;
    .safe-area-inset-bottom {
      height: env(safe-area-inset-bottom);
    }
  }
}
</style>
