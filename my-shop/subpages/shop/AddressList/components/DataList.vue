<template>
  <view class="data-list">
    <view
      class="data-item"
      v-for="(item, index) in dataList"
      :key="index"
      @click="onClick(item)"
    >
      <view class="body">
          <view class="header">
            <text class="name">{{ item.name }}</text>
            <text class="phone">{{ item.phone || item.mobile }}</text>
            <text v-if="item.isDefault == 1 || item.isDefault === true" class="default-tag">默认</text>
          </view>
          <view class="address">
            {{ item.province }}
            {{ item.city }}
            {{ item.area }}
            {{ item.address }}
          </view>
        </view>
        <view class="footer">
          <text class="default-link" @click.stop="setDefaultAddress(item)">{{ (item.isDefault == 1 || item.isDefault === true) ? '已默认' : '设为默认' }}</text>
          <view>
            <text class="action-btn" @click.stop="handleEdit(item)">编辑</text>
            <text class="action-btn delete-btn" @click.stop="handleDelete(item)">删除</text>
          </view>
      </view>
    </view>
  </view>
</template>

<script>
export default {
  inject: ["root"],
  data() {
    return {};
  },
  computed: {
    dataList() {
      return this.root.dataList;
    },
  },
  methods: {
    onClick(item) {
      console.log(item);
    },
    handleDelete(item) {
      uni.showModal({
        title: "提示",
        content: "确定删除该地址吗？",
        success: (res) => {
          if (res.confirm) {
            this.root.deleteAddress(item);
          }
        },
      });
    },
    setDefaultAddress(item) {
      if (item.isDefault == 1 || item.isDefault === true) return;
      this.root.setDefaultAddress(item);
    },
    handleEdit(item) {
      uni.navigateTo({
        url: `/subpages/shop/AddressEdit/AddressEdit?id=${item.id}`,
      });
    },
  },
};
</script>

<style scoped lang="scss">
.data-list {
  padding: 40rpx 20rpx;
  display: flex;
  flex-direction: column;

  .data-item {
    margin-bottom: 24rpx;
    background-color: #fff;
    border-radius: 32rpx;
    padding: 30rpx 30rpx;

    .body {
        .header {
        font-size: 32rpx;
        line-height: 48rpx;
        display: flex;
        align-items: center;
        flex-wrap: wrap;

        .name {
          margin-right: 16rpx;
          font-weight: bold;
        }
        .phone {
          color: #666;
          font-size: 28rpx;
          margin-right: 16rpx;
        }
        .default-tag {
          font-size: 20rpx;
          color: #ff6700;
          border: 1rpx solid #ff6700;
          border-radius: 6rpx;
          padding: 2rpx 10rpx;
        }
      }
      .address {
        color: #555;
        margin-top: 16rpx;
        font-size: 26rpx;
        line-height: 1.5;
        padding-bottom: 20rpx;
      }
    }
    .footer {
      color: #606266;
      font-size: 24rpx;
      display: flex;
      align-items: center;
      justify-content: space-between;
    }
    .default-link {
      color: #999;
    }
    .action-btn {
      color: #3576f5;
      padding: 8rpx 16rpx;
      border: 1rpx solid #d9e4ff;
      border-radius: 28rpx;
      margin-left: 16rpx;
    }
    .delete-btn {
      color: #ff4d4f;
      border-color: #ffd6d6;
    }
  }
}

::v-deep .u-checkbox {
  .u-checkbox__label {
    font-size: 24rpx;
  }
}
</style>
