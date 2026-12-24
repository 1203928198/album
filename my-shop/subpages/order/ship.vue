<template>
  <view class="ship-page">
    <!-- 发货完成界面 -->
    <view class="ship-success" v-if="shipSuccess">
      <view class="success-circle">
        <u-icon name="checkmark" size="48" color="#fff"></u-icon>
      </view>
      <text class="success-title">{{ isEditMode ? '修改成功' : '发货完成' }}</text>
      <text class="success-desc">{{ isEditMode ? '物流信息已更新' : '将自动同步给已订阅客户' }}</text>
      <button class="success-btn" @click="goBackAfterSuccess">知道了</button>
    </view>

    <!-- 正常发货界面 -->
    <view v-else>
      <!-- 收货地址 -->
      <view class="receiver-bar" v-if="receiver">
        <view class="receiver-tag">收</view>
        <view class="receiver-detail">
          <view class="receiver-name-row">
            <text class="receiver-name">{{ receiver.name }}</text>
            <text class="receiver-phone">{{ receiver.phone }}</text>
          </view>
          <text class="receiver-address">{{ receiver.address }}</text>
        </view>
        <view class="address-copy" @click="copyReceiverInfo">
          <text class="address-copy-text">复制</text>
        </view>
      </view>

      <!-- 发货地址栏（可点击选择）暂时隐藏 -->
      <!-- <view class="address-bar" @click="onSenderClick" v-if="selectedSender">
        <view class="address-pin">
          <u-icon name="map-fill" size="32" color="#ff6700"></u-icon>
        </view>
        <view class="address-detail">
          <view class="address-name-row">
            <text class="address-name">{{ selectedSender.name }}</text>
            <text class="address-phone">{{ selectedSender.phone || selectedSender.mobile }}</text>
          </view>
          <text class="address-full">{{ formatAddress(selectedSender) }}</text>
        </view>
        <view class="address-arrow">
          <u-icon name="arrow-right" size="24" color="#999"></u-icon>
        </view>
      </view>
      <view class="address-bar empty" @click="onSenderClick" v-else>
        <view class="address-pin">
          <u-icon name="map-fill" size="32" color="#ccc"></u-icon>
        </view>
        <text class="address-placeholder">请选择发货地址</text>
        <view class="address-arrow">
          <u-icon name="arrow-right" size="24" color="#999"></u-icon>
        </view>
      </view> -->

      <!-- 快递信息 -->
      <view class="logistics-card">
        <view class="form-row">
          <text class="form-label">快递单号</text>
          <input class="form-input" v-model="trackingNo" placeholder="请填写快递单号" @input="onTrackingNoInput" />
          <view class="scan-btn" @click="scanCode">
            <uni-icons type="scan" size="22" color="#ff6700" />
          </view>
        </view>
        <view class="form-row">
          <text class="form-label">快递公司</text>
          <view class="form-select" @click="openCompanyPopup">
            <text class="form-select-text" :class="{ active: selectedCompany }">{{ selectedCompany || '请选择快递公司' }}</text>
            <text class="form-select-arrow">&gt;</text>
          </view>
        </view>
      </view>

      <!-- 商品信息 -->
      <view class="goods-section" v-if="orderItems.length > 0">
        <view class="section-title">商品信息</view>
        <view class="goods-item" v-for="(item, idx) in orderItems" :key="idx">
          <image class="goods-image" :src="parseProductImage(item.productImage)" mode="aspectFill"></image>
          <view class="goods-info">
            <text class="goods-name">{{ item.productName }}</text>
            <text class="goods-spec">{{ item.productSpec || '默认规格' }}</text>
            <view class="goods-bottom">
              <text class="goods-price">¥{{ item.unitPrice }}</text>
              <text class="goods-qty">x{{ item.quantity }}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 备注 -->
      <view class="remark-card">
        <text class="form-label">备注(选填)</text>
        <input class="remark-input" v-model="remark" placeholder="选填备注信息" />
      </view>

      <!-- 快递公司选择弹窗 -->
      <uni-popup ref="sentCompanyPopup" type="bottom" :mask-click="true">
        <view class="popup-container">
          <view class="popup-title-row">
            <view class="popup-title popup-title-center">选择快递公司</view>
            <view class="popup-close" @click="$refs.sentCompanyPopup.close()">×</view>
          </view>
          <view class="company-list">
            <view
              class="company-item"
              v-for="(item, idx) in logisticsCompanies"
              :key="idx"
              @click="selectCompany(item)"
            >
              <text class="company-name">{{ item.deliveryName }}</text>
              <text class="company-check" v-if="selectedCompany === item.deliveryName">✓</text>
            </view>
          </view>
        </view>
      </uni-popup>

      <!-- 底部发货按钮 -->
      <view class="ship-bottom-bar">
        <button class="ship-btn ghost" :disabled="pickupSubmitting" @click="bookDoorPickup">
          {{ pickupSubmitting ? '预约中...' : '预约上门取件' }}
        </button>
        <button class="ship-btn" :disabled="submitting" @click="confirmSent">
          {{ submitting ? '提交中...' : (isEditMode ? '提交修改' : '发货') }}
        </button>
      </view>

      <!-- 加载中 -->
      <view class="loading-mask" v-if="loading">
        <text>加载中...</text>
      </view>
    </view>
  </view>
</template>

<script>
import uniPopup from '@/components/UniPopupLite/UniPopupLite.vue';
import uniIcons from '@/components/UniIconsLite/UniIconsLite.vue';
import { getDeliveryList, createPickupOrder } from '@/api/logistics.js';

export default {
  components: {
    uniPopup,
    uniIcons
  },

  data() {
    return {
      orderNo: '',
      loading: false,
      submitting: false,
      pickupSubmitting: false,

      // 订单详情
      orderDetail: null,

      // 收货人信息（从订单详情获取）
      receiver: null,

      // 寄件地址列表
      senderAddresses: [],

      // 选中的寄件地址
      selectedSender: null,

      // 物流信息
      selectedCompany: '',      // 快递公司名称（显示用）
      selectedDeliveryId: '',   // 微信运力公司编码（传给后端）
      trackingNo: '',

      // 快递公司列表（从API获取）
      logisticsCompanies: [],

      // 商品信息
      orderItems: [],

      // 发货成功标记
      shipSuccess: false,

      // 弹窗状态
      sentPopupVisible: false,

      // 备注
      remark: '',

      // 编辑模式（修改物流）
      isEditMode: false
    };
  },

  onLoad(options) {
    console.log('【发货页】onLoad options:', options);
    this.orderNo = options.orderNo;
    if (!this.orderNo) {
      uni.showToast({ title: '订单号不能为空', icon: 'none' });
      setTimeout(() => uni.navigateBack(), 1500);
      return;
    }

    // 编辑模式（修改物流）
    if (options.edit === 'true') {
      this.isEditMode = true;
      uni.setNavigationBarTitle({ title: '修改物流' });
    } else {
      uni.setNavigationBarTitle({ title: '发货' });
    }

    // 监听地址选择事件
    uni.$on('addressSelected', this.onAddressSelected);

    this.loadData();
  },

  onUnload() {
    // 移除事件监听
    uni.$off('addressSelected', this.onAddressSelected);
  },

  methods: {
    // 加载数据
    async loadData() {
      this.loading = true;
      try {
        // 先加载快递公司列表（编辑模式需要先有列表才能匹配deliveryId）
        await this.loadDeliveryList();
        await Promise.all([
          this.loadOrderDetail(),
          this.loadAddressList()
        ]);
      } catch (e) {
        console.error('加载数据失败:', e);
      } finally {
        this.loading = false;
      }
    },

    // 获取快递公司列表
    async loadDeliveryList() {
      try {
        const res = await getDeliveryList();
        console.log('【发货页】快递公司列表响应:', res);
        if (res.code === 200 && res.data) {
          // 转换为组件需要的格式
          this.logisticsCompanies = res.data.map(item => ({
            deliveryId: item.deliveryId,
            deliveryName: item.deliveryName
          }));
        } else {
          // 降级使用本地列表
          this.useLocalDeliveryList();
        }
      } catch (e) {
        console.error('获取快递公司列表失败:', e);
        // 降级使用本地列表
        this.useLocalDeliveryList();
      }
    },

    // 降级使用本地快递公司列表
    useLocalDeliveryList() {
      this.logisticsCompanies = [
        { deliveryId: 'SF', deliveryName: '顺丰速运' },
        { deliveryId: 'ZTO', deliveryName: '中通快递' },
        { deliveryId: 'YTO', deliveryName: '圆通速递' },
        { deliveryId: 'YD', deliveryName: '韵达快递' },
        { deliveryId: 'STO', deliveryName: '申通快递' },
        { deliveryId: 'JTSD', deliveryName: '极兔速递' },
        { deliveryId: 'JD', deliveryName: '京东物流' },
        { deliveryId: 'EMS', deliveryName: '邮政EMS' },
        { deliveryId: 'DBL', deliveryName: '德邦快递' }
      ];
    },

    // 获取订单详情
    async loadOrderDetail() {
      try {
        const res = await this.$get('/order/detail', { orderNo: this.orderNo });
        console.log('【发货页】订单详情响应:', res);
        if (res.code === 200) {
          this.orderDetail = res.data;
          // 解析收货人信息
          this.parseReceiverInfo();
          // 解析商品信息
          this.orderItems = res.data.items || [];

          // 编辑模式：回显已有物流信息
          if (this.isEditMode && res.data) {
            if (res.data.trackingNo) {
              this.trackingNo = res.data.trackingNo;
            }
            if (res.data.logisticsCompany) {
              this.selectedCompany = res.data.logisticsCompany;
              // 尝试匹配deliveryId（精确 + 包含匹配）
              const exact = this.logisticsCompanies.find(
                c => c.deliveryName === res.data.logisticsCompany
              );
              if (exact) {
                this.selectedDeliveryId = exact.deliveryId;
              } else {
                const fuzzy = this.logisticsCompanies.find(
                  c => c.deliveryName.includes(res.data.logisticsCompany) || res.data.logisticsCompany.includes(c.deliveryName)
                );
                if (fuzzy) {
                  this.selectedCompany = fuzzy.deliveryName;
                  this.selectedDeliveryId = fuzzy.deliveryId;
                }
              }
            }
          }
        } else {
          uni.showToast({ title: res.message || '获取订单详情失败', icon: 'none' });
        }
      } catch (e) {
        console.error('获取订单详情失败:', e);
        uni.showToast({ title: '获取订单详情失败', icon: 'none' });
      }
    },

    // 解析收货人信息
    parseReceiverInfo() {
      if (!this.orderDetail) return;

      // 尝试从 receiverInfo JSON 解析
      if (this.orderDetail.receiverInfo) {
        try {
          const info = typeof this.orderDetail.receiverInfo === 'string'
            ? JSON.parse(this.orderDetail.receiverInfo)
            : this.orderDetail.receiverInfo;

          this.receiver = {
            name: info.name || info.receiverName || '',
            phone: info.phone || info.mobile || info.receiverPhone || '',
            province: info.province || '',
            city: info.city || '',
            area: info.area || info.district || '',
            address: this.buildAddress(info)
          };
        } catch (e) {
          console.error('解析收货人信息失败:', e);
        }
      }

      // 如果没有解析到，尝试从订单直接获取
      if (!this.receiver && this.orderDetail.address) {
        this.receiver = {
          name: this.orderDetail.receiverName || '',
          phone: this.orderDetail.receiverPhone || '',
          address: this.orderDetail.address
        };
      }
    },

    // 构建地址字符串
    buildAddress(info) {
      const parts = [];
      if (info.province) parts.push(info.province);
      if (info.city) parts.push(info.city);
      if (info.district || info.area) parts.push(info.district || info.area);
      if (info.detail || info.detailAddress) parts.push(info.detail || info.detailAddress);
      return parts.join('') || info.address || '';
    },

    // 获取地址列表
    async loadAddressList() {
      try {
        const res = await this.$get('/address/list', { addressType: 1 });
        console.log('【发货页】地址列表响应:', res);
        if (res.code === 200) {
          this.senderAddresses = res.data || [];
          // 默认选中默认地址或第一个
          if (this.senderAddresses.length > 0) {
            const defaultAddr = this.senderAddresses.find(a => a.isDefault === 1);
            this.selectedSender = defaultAddr || this.senderAddresses[0];
          }
        }
      } catch (e) {
        console.error('获取地址列表失败:', e);
      }
    },

    // 格式化地址显示
    formatAddress(addr) {
      if (!addr) return '';
      const parts = [];
      if (addr.province) parts.push(addr.province);
      if (addr.city) parts.push(addr.city);
      if (addr.area) parts.push(addr.area);
      if (addr.detail || addr.address) parts.push(addr.detail || addr.address);
      return parts.join(' ');
    },

    // 点击发货地址 - 跳转到地址列表页选择
    onSenderClick() {
      const selectedId = this.selectedSender ? this.selectedSender.id : '';
      uni.navigateTo({
        url: `/subpages/mine/address/address-list?mode=select&addressType=1&selectedId=${selectedId}`
      });
    },

    // 处理地址选择回调
    onAddressSelected(addr) {
      this.selectedSender = addr;
      this.saveSenderInfo();
    },

    // 保存发货人信息
    async saveSenderInfo() {
      if (!this.selectedSender) return;

      try {
        const res = await this.$post('/order/save-ship-info', {
          orderNo: this.orderNo,
          senderInfo: {
            name: this.selectedSender.name,
            phone: this.selectedSender.phone,
            address: this.formatAddress(this.selectedSender)
          }
        });
        console.log('【发货页】保存发货人信息响应:', res);
        if (res.code === 200) {
          console.log('发货人信息保存成功');
        }
      } catch (e) {
        console.error('保存发货人信息失败:', e);
      }
    },

    // 跳转新增地址
    goAddAddress() {
      uni.navigateTo({
        url: '/subpages/mine/address/edit-address?addressType=1'
      });
    },

    // 确认发货（通知快递上门取件）
    async submitShip() {
      if (!this.selectedSender) {
        uni.showToast({ title: '请先选择寄件地址', icon: 'none' });
        return;
      }

      uni.showModal({
        title: '确认发货',
        content: '确认通知快递公司上门取件？',
        success: async (res) => {
          if (res.confirm) {
            this.submitting = true;
            try {
              const result = await this.$post('/order/ship', null, {
                params: { orderNo: this.orderNo }
              });
              console.log('【发货页】确认发货响应:', result);
              if (result.code === 200) {
                uni.showToast({ title: '已通知快递公司', icon: 'success' });
                // 通知订单详情页刷新
                uni.$emit('orderShipped', { orderNo: this.orderNo });
                setTimeout(() => {
                  uni.navigateBack();
                }, 1500);
              } else {
                uni.showToast({ title: result.message || '发货失败', icon: 'none' });
              }
            } catch (e) {
              console.error('发货失败:', e);
              uni.showToast({ title: '发货失败', icon: 'none' });
            } finally {
              this.submitting = false;
            }
          }
        }
      });
    },

    // 打开我已寄出弹窗（保留方法，不再使用弹窗）
    openShipPopup() {
      this.sentPopupVisible = true;
    },

    // 关闭我已寄出弹窗（保留方法）
    closeSentPopup() {
      this.sentPopupVisible = false;
    },

    // 我已寄出弹窗关闭回调（保留方法）
    onSentPopupClose() {
      this.sentPopupVisible = false;
    },

    // 打开快递公司选择
    openCompanyPopup() {
      this.$refs.sentCompanyPopup.open();
    },

    // 选择快递公司
    selectCompany(item) {
      this.selectedCompany = item.deliveryName;   // 显示名称
      this.selectedDeliveryId = item.deliveryId;  // 微信运力编码
      this.$refs.sentCompanyPopup.close();
    },

    // 扫码
    scanCode() {
      uni.scanCode({
        success: (res) => {
          this.trackingNo = res.result;
        },
        fail: () => {
          uni.showToast({ title: '扫码失败', icon: 'none' });
        }
      });
    },

    async bookDoorPickup() {
      if (!this.selectedSender) {
        uni.showToast({ title: '请先配置发货地址', icon: 'none' });
        return;
      }
      if (!this.receiver || !this.receiver.name || !this.receiver.phone) {
        uni.showToast({ title: '缺少收货人信息', icon: 'none' });
        return;
      }
      const sendMobile = this.selectedSender.phone || this.selectedSender.mobile;
      if (!this.selectedSender.name || !sendMobile) {
        uni.showToast({ title: '发货人姓名或手机不完整', icon: 'none' });
        return;
      }
      this.pickupSubmitting = true;
      try {
        const res = await createPickupOrder({
          orderNo: this.orderNo,
          company: this.selectedCompany || '',
          sendName: this.selectedSender.name,
          sendMobile,
          sendProvince: this.selectedSender.province || '',
          sendCity: this.selectedSender.city || '',
          sendArea: this.selectedSender.area || '',
          sendAddress: this.selectedSender.detail || this.selectedSender.address || this.formatAddress(this.selectedSender),
          recName: this.receiver.name,
          recMobile: this.receiver.phone,
          recProvince: this.receiver.province || '',
          recCity: this.receiver.city || '',
          recArea: this.receiver.area || '',
          recAddress: this.receiver.address || '',
          cargo: (this.orderItems[0] && this.orderItems[0].productName) || '商品',
          remark: this.remark || ''
        });
        if (res && (res.code === 200 || res.success)) {
          uni.showToast({ title: '已预约上门取件', icon: 'success' });
        } else {
          uni.showToast({ title: (res && res.message) || '预约失败，请检查快递100配置', icon: 'none' });
        }
      } catch (e) {
        uni.showToast({ title: '预约上门取件失败', icon: 'none' });
      } finally {
        this.pickupSubmitting = false;
      }
    },

    // 提交发货
    async confirmSent() {
      if (!this.trackingNo) {
        uni.showToast({ title: '请填写快递单号', icon: 'none' });
        return;
      }
      if (!this.selectedCompany || !this.selectedDeliveryId) {
        uni.showToast({ title: '请选择快递公司', icon: 'none' });
        return;
      }

      this.submitting = true;
      try {
        const res = await this.$post('/order/ship-multi', {
          orderNo: this.orderNo,
          packages: [{
            logisticsCompany: this.selectedCompany,  // 快递公司名称
            deliveryId: this.selectedDeliveryId,     // 微信运力编码（新增）
            trackingNo: this.trackingNo
          }]
        });
        console.log('【发货页】我已寄出响应:', res);

        if (res.code === 200) {
          this.closeSentPopup();
          // 通知订单详情页和列表页刷新
          uni.$emit('orderShipped', { orderNo: this.orderNo });
          uni.$emit('refreshOrderList');
          // 显示成功界面
          this.shipSuccess = true;
        } else {
          uni.showToast({ title: res.message || '提交失败', icon: 'none' });
        }
      } catch (e) {
        console.error('提交失败:', e);
        uni.showToast({ title: '提交失败', icon: 'none' });
      } finally {
        this.submitting = false;
      }
    },

    // 解析商品图片
    parseProductImage(imageStr) {
      if (!imageStr || imageStr === '[]' || imageStr === 'null') {
        return '/static/logo.jpg';
      }
      try {
        if (typeof imageStr === 'string' && imageStr.startsWith('[')) {
          const images = JSON.parse(imageStr);
          if (Array.isArray(images) && images.length > 0) {
            return images[0];
          }
        }
        return imageStr;
      } catch (e) {
        return imageStr || '/static/logo.jpg';
      }
    },

    // 快递单号输入时自动识别快递公司（已禁用）
    onTrackingNoInput() {
      // if (!this.trackingNo || this.trackingNo.length < 2) return;
      // if (this.selectedCompany) return;
      // const detected = this.autoDetectCompany(this.trackingNo);
      // if (detected) {
      //   this.selectedCompany = detected.deliveryName;
      //   this.selectedDeliveryId = detected.deliveryId;
      // }
    },

    // 根据快递单号前缀自动识别快递公司
    autoDetectCompany(trackingNo) {
      const upper = trackingNo.toUpperCase();
      // 匹配规则，按优先级排列（长前缀优先匹配）
      const rules = [
        { prefix: ['SF'],                    deliveryId: 'SF',   deliveryName: '顺丰速运' },
        { prefix: ['JDVA', 'JDV'],           deliveryId: 'JD',   deliveryName: '京东物流' },
        { prefix: ['JD'],                    deliveryId: 'JD',   deliveryName: '京东物流' },
        { prefix: ['JT'],                    deliveryId: 'JTSD', deliveryName: '极兔速递' },
        { prefix: ['YT'],                    deliveryId: 'YTO',  deliveryName: '圆通速递' },
        { prefix: ['EMS', 'EA', 'EC'],       deliveryId: 'EMS',  deliveryName: '邮政EMS' },
        { prefix: ['DPK'],                   deliveryId: 'DBL',  deliveryName: '德邦快递' },
        { prefix: ['75', '76'],              deliveryId: 'ZTO',  deliveryName: '中通快递' },
        { prefix: ['31', '46', '34'],        deliveryId: 'YD',   deliveryName: '韵达快递' },
        { prefix: ['77'],                    deliveryId: 'ZTO',  deliveryName: '中通快递' },
        { prefix: ['22', '11'],              deliveryId: 'STO',  deliveryName: '申通快递' },
        { prefix: ['60'],                    deliveryId: 'DBL',  deliveryName: '德邦快递' }
      ];

      for (const rule of rules) {
        for (const p of rule.prefix) {
          if (upper.startsWith(p)) {
            return { deliveryId: rule.deliveryId, deliveryName: rule.deliveryName };
          }
        }
      }
      return null;
    },

    // 复制收货地址信息
    copyReceiverInfo() {
      if (!this.receiver) return;
      const text = `${this.receiver.name} ${this.receiver.phone} ${this.receiver.address}`;
      uni.setClipboardData({
        data: text,
        success: () => {
          uni.showToast({ title: '已复制收货信息', icon: 'success' });
        }
      });
    },

    // 发货成功后返回
    goBackAfterSuccess() {
      uni.navigateBack();
    }
  },

  // 页面显示时刷新地址列表（从新增地址返回时）
  onShow() {
    if (this.orderNo) {
      this.loadAddressList();
    }
  }
};
</script>

<style lang="scss" scoped>
.ship-page {
  min-height: 100vh;
  background: #f5f5f5;
  padding-bottom: 140rpx;
}

.loading-mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(255, 255, 255, 0.8);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 999;
}

/* 收货地址栏 */
.receiver-bar {
  background: #fff;
  margin: 20rpx 20rpx 0;
  padding: 28rpx 30rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: flex-start;
}

.receiver-tag {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  background: #ff6700;
  color: #fff;
  font-size: 22rpx;
  font-weight: bold;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 20rpx;
  margin-top: 4rpx;
  flex-shrink: 0;
}

.receiver-detail {
  flex: 1;
  min-width: 0;
}

.receiver-name-row {
  display: flex;
  align-items: center;
  margin-bottom: 10rpx;
}

.receiver-name {
  font-size: 30rpx;
  font-weight: bold;
  color: #333;
  margin-right: 20rpx;
}

.receiver-phone {
  font-size: 28rpx;
  color: #666;
}

.receiver-address {
  font-size: 26rpx;
  color: #888;
  line-height: 1.5;
  word-break: break-all;
}

.address-copy {
  flex-shrink: 0;
  margin-left: 20rpx;
  padding: 8rpx 20rpx;
  border: 1rpx solid #ff6700;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
}

.address-copy-text {
  font-size: 24rpx;
  color: #ff6700;
}

/* 发货地址栏 */
.address-bar {
  background: #fff;
  margin: 20rpx;
  padding: 28rpx 30rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: flex-start;
}

.address-bar.empty {
  align-items: center;
  padding: 40rpx 30rpx;
}

.address-pin {
  margin-right: 20rpx;
  margin-top: 4rpx;
  flex-shrink: 0;
}

.address-detail {
  flex: 1;
  min-width: 0;
}

.address-name-row {
  display: flex;
  align-items: center;
  margin-bottom: 10rpx;
}

.address-name {
  font-size: 30rpx;
  font-weight: bold;
  color: #333;
  margin-right: 20rpx;
}

.address-phone {
  font-size: 28rpx;
  color: #666;
}

.address-full {
  font-size: 26rpx;
  color: #888;
  line-height: 1.5;
  word-break: break-all;
}

.address-arrow {
  flex-shrink: 0;
  margin-left: 16rpx;
  display: flex;
  align-items: center;
}

.address-placeholder {
  font-size: 28rpx;
  color: #999;
  flex: 1;
}

/* 快递信息卡 */
.logistics-card {
  background: #fff;
  margin: 0 0 20rpx 0;
  padding: 30rpx;
}

.form-row {
  display: flex;
  align-items: center;
  padding: 20rpx 0;
  border-bottom: 1rpx solid #f0f0f0;

  &:last-child {
    border-bottom: none;
  }
}

.form-label {
  font-size: 28rpx;
  color: #333;
  font-weight: bold;
  min-width: 140rpx;
  flex-shrink: 0;
}

.form-input {
  flex: 1;
  height: 60rpx;
  font-size: 28rpx;
  color: #333;
  padding: 0 20rpx;
}

.scan-btn {
  padding: 10rpx 16rpx;
  flex-shrink: 0;
}

.form-select {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 60rpx;
  padding: 0 20rpx;
}

.form-select-text {
  font-size: 28rpx;
  color: #999;

  &.active {
    color: #333;
  }
}

.form-select-arrow {
  font-size: 28rpx;
  color: #ccc;
}

/* 商品信息区域 */
.goods-section {
  background: #fff;
  padding: 24rpx 30rpx;
  margin-bottom: 20rpx;

  .section-title {
    font-size: 30rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
  }
}

.goods-item {
  display: flex;
  padding: 16rpx 0;
  border-bottom: 1rpx solid #f5f5f5;

  &:last-child {
    border-bottom: none;
  }
}

.goods-image {
  width: 120rpx;
  height: 120rpx;
  border-radius: 12rpx;
  margin-right: 20rpx;
  flex-shrink: 0;
}

.goods-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.goods-name {
  font-size: 28rpx;
  color: #333;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.goods-spec {
  font-size: 24rpx;
  color: #999;
  margin-top: 8rpx;
}

.goods-bottom {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8rpx;
}

.goods-price {
  font-size: 28rpx;
  color: #ff6700;
  font-weight: bold;
}

.goods-qty {
  font-size: 24rpx;
  color: #999;
}

/* 备注 */
.remark-card {
  background: #fff;
  padding: 24rpx 30rpx;
  display: flex;
  align-items: center;
  margin-bottom: 20rpx;
}

.remark-input {
  flex: 1;
  height: 60rpx;
  font-size: 28rpx;
  color: #333;
  padding: 0 20rpx;
}

/* 弹窗样式 */
.popup-container {
  background-color: #fff;
  border-radius: 24rpx 24rpx 0 0;
  padding: 30rpx;
  max-height: 70vh;
  overflow-y: auto;
}

.popup-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20rpx;
}

.popup-title {
  font-size: 36rpx;
  font-weight: bold;
}

.popup-title-center {
  flex: 1;
  text-align: center;
}

.popup-close {
  font-size: 48rpx;
  color: #bbb;
  padding: 0 10rpx;
  line-height: 1;
}

/* 快递公司列表 */
.company-list {
  max-height: 50vh;
  overflow-y: auto;
}

.company-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 28rpx 0;
  font-size: 30rpx;
  border-bottom: 1rpx solid #f0f0f0;
  color: #333;
}

.company-item:last-child {
  border-bottom: none;
}

.company-name {
  font-size: 30rpx;
  color: #333;
}

.company-check {
  font-size: 32rpx;
  color: #ff6700;
  font-weight: bold;
}

/* 底部发货按钮 */
.ship-bottom-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  background: #fff;
  display: flex;
  justify-content: flex-end;
  align-items: center;
  padding: 20rpx 30rpx;
  padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
  box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05);
  z-index: 100;
}

.ship-btn {
  min-width: 200rpx;
  height: 80rpx;
  line-height: 80rpx;
  font-size: 28rpx;
  font-weight: bold;
  border-radius: 40rpx;
  border: none;
  background: linear-gradient(135deg, #ff9500, #ff6700);
  color: #fff;
  margin-left: 16rpx;
}
.ship-btn.ghost {
  background: #fff5eb;
  color: #ff6700;
  border: 1rpx solid #ffb06a;
}

.ship-btn[disabled] {
  background: #ccc;
  color: #fff;
}

/* 发货完成界面 */
.ship-success {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 80vh;
  padding: 60rpx 40rpx;
}

.success-circle {
  width: 140rpx;
  height: 140rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, #ff9500, #ff6700);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 40rpx;
}

.success-title {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
  margin-bottom: 16rpx;
}

.success-desc {
  font-size: 28rpx;
  color: #999;
  margin-bottom: 120rpx;
}

.success-btn {
  width: 400rpx;
  height: 88rpx;
  line-height: 88rpx;
  border-radius: 44rpx;
  background: #fff;
  color: #999;
  font-size: 30rpx;
  border: 1rpx solid #dcdee0;
}
</style>
