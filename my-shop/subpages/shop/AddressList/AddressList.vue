<template>
  <scroll-view scroll-y class="page-container" :style="{ height: '100vh' }"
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
    <view class="page-body">
      <DataList></DataList>
    </view>
    <view class="page-footer">
      <view class="footer-toolbar">
        <view class="buttons">
          <view class="button" @click="handleAdd">
            <u-icon name="plus" color="#fff"></u-icon>
            添加地址
          </view>
          <view
            class="button"
            @click="handleAdd2"
            style="background-color: #48c267"
          >
            <image
              src="https://qaw.wwyxc.xyz/api/files/images/public/wechat-icon.png"
              style="width: 36rpx; height: 36rpx"
            ></image>
            一键导入地址
          </view>
        </view>
      </view>
      <view class="safe-area-inset-bottom"></view>
    </view>
  </scroll-view>
</template>

<script>
import DataList from "./components/DataList.vue";
import { get, post } from '@/utils/http.js';

export default {
  components: {
    DataList,
  },
  data() {
    return {
      dataList: [],
    };
  },
  onLoad() {
    this.loadAddressList();
    
    // 监听地址编辑成功事件
    const eventChannel = this.getOpenerEventChannel();
    if (eventChannel) {
      eventChannel.on('edit-address-success', () => {
        console.log('地址编辑成功')
        this.loadAddressList();
      });
    }
  },
  methods: {
    // 加载地址列表
    async loadAddressList() {
      try {
        const res = await get('/address/list', { addressType: 1 });
        if (res.success) {
          this.dataList = res.data;
        } else {
          uni.showToast({
            title: res.message || '加载地址列表失败',
            icon: 'none'
          });
        }
      } catch (error) {
        console.error('加载地址列表失败:', error);
      }
    },

    // 删除地址
    async deleteAddress(item) {
      try {
        const res = await post('/address/delete?id=' + item.id, { id: item.id });
        if (res.success) {
          uni.showToast({
            title: '删除成功',
            icon: 'success'
          });
          this.loadAddressList();
        } else {
          uni.showToast({
            title: res.message || '删除失败',
            icon: 'none'
          });
        }
      } catch (error) {
        console.error('删除地址失败:', error);
        uni.showToast({
          title: '删除失败',
          icon: 'none'
        });
      }
    },

    // 设置默认地址
    async setDefaultAddress(item) {
      console.log('设置默认地址', item)
      try {
        const res = await post('/address/set-default?id=' + item.id, { id: item.id });
        if (res.success) {
          uni.showToast({
            title: '设置成功',
            icon: 'success'
          });
          this.loadAddressList();
        } else {
          uni.showToast({
            title: res.message || '设置失败',
            icon: 'none'
          });
        }
      } catch (error) {
        console.error('设置默认地址失败:', error);
        uni.showToast({
          title: '设置失败',
          icon: 'none'
        });
      }
    },

    handleAdd() {
      uni.navigateTo({
        url: `/subpages/shop/AddressEdit/AddressEdit`,
      });
    },
    handleAdd2() {
      // #ifdef MP-WEIXIN
      wx.chooseAddress({
        success: async (res) => {
          const submitData = {
            name: res.userName,
            phone: res.telNumber,
            mobile: res.telNumber,
            province: res.provinceName,
            city: res.cityName,
            area: res.countyName,
            address: res.detailInfo,
            isDefault: this.dataList && this.dataList.length === 0,
            addressType: 1,
          };

          uni.showLoading({ title: '保存中...' });
          try {
            const result = await post('/address/save', submitData);
            if (result.success) {
              uni.showToast({ title: '导入成功', icon: 'success' });
              this.loadAddressList();
            } else {
              uni.showToast({ title: result.message || '保存失败', icon: 'none' });
            }
          } catch (error) {
            console.error('导入地址保存失败:', error);
            uni.showToast({ title: '保存失败', icon: 'none' });
          } finally {
            uni.hideLoading();
          }
        },
        fail: (err) => {
          if (err.errMsg && err.errMsg.includes('cancel')) {
            // 用户取消，不提示
          } else {
            uni.showToast({ title: '获取地址失败', icon: 'none' });
          }
        }
      });
      // #endif
      // #ifndef MP-WEIXIN
      uni.showToast({ title: '该功能仅支持微信小程序', icon: 'none' });
      // #endif
    },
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
  background-color: #f0f0f0;
  .page-header {
    padding: 0 30rpx;
  }
  .page-body {
    flex: 1;
    overflow: auto;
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
    gap: 20rpx;
    width: 100%;
    .button {
      display: flex;
      align-items: center;
      justify-content: center;
      flex: 1;
      overflow: hidden;
      height: 80rpx;
      border: 1px solid #45a3fd;
      border-radius: 100vh;
      background-color: #45a3fd;
      color: #fff;
      gap: 20rpx;
    }
  }
}
</style>
