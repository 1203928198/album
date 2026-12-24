<template>
  <view class="address-list-page">
  <scroll-view scroll-y class="address-body"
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
    <view v-if="addressLoading && !addressList.length" class="address-skeleton" aria-label="地址加载中">
      <view v-for="n in 3" :key="n" class="address-skeleton-card">
        <view class="address-skeleton-line address-skeleton-line--short"></view>
        <view class="address-skeleton-line"></view>
        <view class="address-skeleton-line address-skeleton-line--short"></view>
      </view>
    </view>
    <view v-else-if="addressLoadError && !addressList.length" class="address-load-error" @click="loadAddressList">
      <text>地址加载失败，点击重试</text>
    </view>
    <!-- 地址列表 -->
    <view v-else class="address-scroll">
      <view v-if="addressList.length > 0" class="address-list">
        <view
          v-for="(item, index) in addressList"
          :key="item.id"
          class="address-card"
          :class="{ 'selected': isSelectMode && selectedId === item.id }"
          @click="selectAddress(item)"
        >
          <view class="address-header">
            <text class="name">{{ item.name }}</text>
            <text class="mobile">{{ item.mobile }}</text>
            <text v-if="item.isDefault" class="default-tag">默认</text>
          </view>

          <view class="address-content">
            <text>{{ getAddressFullText(item) }}</text>
          </view>

          <view class="address-footer">
            <text class="default-link" @click.stop="toggleDefault(item)">{{ item.isDefault ? '已默认' : '设为默认' }}</text>
            <view class="action-btns">
              <text class="action-btn" @click.stop="editAddress(item)">编辑</text>
              <text class="action-btn delete-btn" @click.stop="handleDeleteAddress(item.id)">删除</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 空状态 -->
      <view v-else class="empty-address">
        <image class="empty-icon" src="/static/empty-address.png" mode="aspectFit"></image>
        <text>您还没有添加收货地址</text>
      </view>
    </view>

  </scroll-view>
    <!-- 底部按钮栏放在滚动容器外，避免原生 scroll-view 裁剪固定元素。 -->
    <view class="footer-bar">
      <view class="btn add-btn" @click="addAddress">
        <u-icon name="plus" size="32" color="#fff"></u-icon>
        <text>添加地址</text>
      </view>
      <!-- #ifdef MP-WEIXIN -->
      <view class="btn import-btn" @click="importWxAddress">
        <image class="wx-icon" src="https://qaw.wwyxc.xyz/api/files/images/public/wechat.png" mode="aspectFit"></image>
        <text>一键导入地址</text>
      </view>
      <!-- #endif -->
    </view>
  </view>
</template>

<script>
import { mapState, mapActions } from 'vuex'

export default {
  data() {
    return {
      isSelectMode: false, // 是否是选择地址模式
      selectedId: null, // 当前选中的地址ID
      addressType: null, // 地址类型: 0=收货地址, 1=发货地址, null=全部
      addressLoading: true,
      addressLoadError: false
    }
  },
  computed: {
    ...mapState('address', ['addressList'])
  },
  onLoad(options) {
    this.isSelectMode = options.mode === 'select';
    if (options.selectedId) {
      this.selectedId = parseInt(options.selectedId);
    }
    if (options.addressType !== undefined) {
      this.addressType = parseInt(options.addressType);
    }
  },
  onShow() {
    // 每次显示页面时刷新地址列表，确保数据最新
    this.loadAddressList();
  },
  methods: {
    ...mapActions('address', [
      'getAddressList',
      'deleteAddress',
      'setDefaultAddress'
    ]),

    // 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
    async refreshData() {
      return this.loadAddressList();
    },
    async loadAddressList() {
      if (this._addressRequest) return this._addressRequest;
      this.addressLoading = true;
      this.addressLoadError = false;
      try {
        const params = { vue: this };
        if (this.addressType !== null && this.addressType !== undefined) {
          params.addressType = this.addressType;
        }
        this._addressRequest = this.$store.dispatch('address/getAddressList', params);
        await this._addressRequest;
      } catch (e) {
        this.addressLoadError = true;
        uni.showToast({ title: '加载失败', icon: 'none' })
      } finally {
        this.addressLoading = false;
        this._addressRequest = null;
      }
    },

    /**
     * 获取完整地址文本
     */
    getAddressFullText(address) {
      if (!address) return '';

      // 优先使用region数组格式
      if (address.region && Array.isArray(address.region)) {
        const regionText = address.region.filter(r => r && r !== '直辖市').join(' ');
        return `${regionText} ${address.address || ''}`.trim();
      }

      // 降级使用province/city/area格式
      const parts = [address.province, address.city, address.area].filter(p => p && p !== '直辖市');
      return `${parts.join(' ')} ${address.address || ''}`.trim();
    },

    // 添加新地址
    addAddress() {
      let url = '/subpages/mine/address/edit-address';
      if (this.addressType !== null && this.addressType !== undefined) {
        url += `?addressType=${this.addressType}`;
      }
      uni.navigateTo({ url })
    },

    // 编辑地址
    editAddress(item) {
      let url = `/subpages/mine/address/edit-address?id=${item.id}`;
      if (this.addressType !== null && this.addressType !== undefined) {
        url += `&addressType=${this.addressType}`;
      }
      uni.navigateTo({ url })
    },

    // 切换默认地址
    async toggleDefault(item) {
      if (item.isDefault) {
        return; // 已经是默认地址，不处理
      }

      uni.showLoading({ title: '设置中...' })
      try {
        await this.$store.dispatch('address/setDefaultAddress', {
          id: item.id,
          context: this
        })
        uni.showToast({ title: '设置成功', icon: 'success' })
      } catch (e) {
        uni.showToast({ title: e.message || '设置失败', icon: 'none' })
      } finally {
        uni.hideLoading()
      }
    },

    // 删除地址
    async handleDeleteAddress(id) {
      uni.showModal({
        title: '提示',
        content: '确定删除该地址吗？',
        success: async (res) => {
          if (res.confirm) {
            uni.showLoading({ title: '删除中...' })
            try {
              await this.$store.dispatch('address/deleteAddress', {
                id: id,
                context: this
              })
              uni.showToast({ title: '删除成功', icon: 'success' })
              // 重新加载地址列表
              await this.loadAddressList()
            } catch (e) {
              uni.showToast({
                title: e.message || '删除失败',
                icon: 'none'
              })
            } finally {
              uni.hideLoading()
            }
          }
        }
      })
    },

    // 选择地址（用于订单确认页选择地址）
    selectAddress(item) {
      if (this.isSelectMode) {
        this.selectedId = item.id;
        // 使用uni.$emit传递地址数据
        uni.$emit('addressSelected', item);
        uni.navigateBack();
      }
    },

    // 微信一键导入地址
    importWxAddress() {
      // #ifdef MP-WEIXIN
      wx.chooseAddress({
        success: async (res) => {
          console.log('[地址列表] 微信地址导入成功:', res);

          // 构建地址数据
          const addressData = {
            name: res.userName,
            mobile: res.telNumber,
            province: res.provinceName,
            city: res.cityName,
            area: res.countyName,
            address: res.detailInfo,
            region: [res.provinceName, res.cityName, res.countyName],
            isDefault: this.addressList.length === 0, // 如果没有地址，设为默认
            addressType: this.addressType !== null && this.addressType !== undefined ? this.addressType : 0
          };

          uni.showLoading({ title: '保存中...' });
          try {
            await this.$store.dispatch('address/addAddress', {
              address: addressData,
              context: this
            });
            uni.showToast({ title: '导入成功', icon: 'success' });
            await this.loadAddressList();
          } catch (error) {
            console.error('[地址列表] 保存地址失败:', error);
            uni.showToast({
              title: error.message || '保存失败',
              icon: 'none'
            });
          } finally {
            uni.hideLoading();
          }
        },
        fail: (err) => {
          console.log('[地址列表] 微信地址导入失败:', err);
          if (err.errMsg && err.errMsg.includes('cancel')) {
            // 用户取消，不提示
          } else {
            uni.showToast({
              title: '获取地址失败',
              icon: 'none'
            });
          }
        }
      });
      // #endif
    }
  }
}
</script>

<style lang="scss" scoped>
  .address-list-page { height: calc(100vh - var(--window-top, 0px) - var(--window-bottom, 0px)); display: flex; flex-direction: column; overflow: hidden; }
  .address-body { flex: 1; height: 0; min-height: 0; }
  .address-skeleton { padding: 20rpx 24rpx; }
  .address-skeleton-card { background: #fff; border-radius: 20rpx; padding: 32rpx; margin-bottom: 20rpx; }
  .address-skeleton-line { height: 26rpx; margin: 16rpx 0; border-radius: 8rpx; background: #edf0f4; }
  .address-skeleton-line--short { width: 55%; }
  .address-load-error { padding: 120rpx 24rpx; text-align: center; color: #666; }
.address-list-page {
  background-color: #f5f5f5;
}

.address-scroll {
  padding: 20rpx 24rpx;
    padding-bottom: 24rpx;
}

.address-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.address-card {
  background: #fff;
  border-radius: 20rpx;
  padding: 32rpx 28rpx;
  box-shadow: 0 2rpx 16rpx rgba(0, 0, 0, 0.05);

  &.selected {
    border: 2rpx solid #3576f5;
  }
}

.address-header {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  margin-bottom: 16rpx;

  .name {
    font-size: 32rpx;
    font-weight: 600;
    color: #222;
    margin-right: 20rpx;
  }

  .mobile {
    font-size: 28rpx;
    color: #666;
    margin-right: 16rpx;
  }

  .default-tag {
    font-size: 20rpx;
    color: #ff6700;
    border: 1rpx solid #ff6700;
    border-radius: 6rpx;
    padding: 2rpx 10rpx;
    line-height: 1.4;
  }
}

.address-content {
  font-size: 28rpx;
  color: #555;
  line-height: 1.6;
  margin-bottom: 24rpx;
  word-break: break-all;
}

.address-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: 20rpx;
  border-top: 1rpx solid #f0f0f0;
}

.default-link {
  font-size: 26rpx;
  color: #999;
}

.action-btns {
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.action-btn {
  font-size: 26rpx;
  color: #3576f5;
  padding: 8rpx 16rpx;
  border: 1rpx solid #d9e4ff;
  border-radius: 28rpx;

  &.delete-btn {
    color: #ff4d4f;
    border-color: #ffd6d6;
  }
}

/* 空状态 */
.empty-address {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 120rpx 0;

  .empty-icon {
    width: 200rpx;
    height: 200rpx;
    margin-bottom: 24rpx;
    opacity: 0.6;
  }

  text {
    font-size: 28rpx;
    color: #999;
  }
}

/* 底部按钮栏 */
.footer-bar {
    position: relative;
    flex-shrink: 0;
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  gap: 24rpx;
  padding: 24rpx 30rpx;
  padding-bottom: calc(24rpx + env(safe-area-inset-bottom));
  background: #fff;
  box-shadow: 0 -4rpx 20rpx rgba(0, 0, 0, 0.06);
}

.btn {
  flex: 1;
  height: 88rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
  border-radius: 44rpx;
  font-size: 30rpx;
  font-weight: 500;

  &:active {
    opacity: 0.8;
  }
}

.add-btn {
  background: linear-gradient(to right, #3576f5, #5a9cf8);
  color: #fff;
}

.import-btn {
  background: linear-gradient(to right, #07c160, #10d070);
  color: #fff;

  .wx-icon {
    width: 40rpx;
    height: 40rpx;
  }
}
</style>
