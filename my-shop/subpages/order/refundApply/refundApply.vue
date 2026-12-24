<template>
  <view class="refund-apply-page">
    <view class="page-content">
      <!-- 订单信息 -->
      <view class="order-info-section">
        <view class="section-title">订单信息</view>
        <view class="order-card">
          <view class="order-header">
            <text class="order-no">订单号: {{orderNo}}</text>
            <!-- ✅ P2-ORDER-1修复: 使用$formatPrice统一价格格式 -->
            <text class="order-amount">{{$formatPrice(orderInfo.paymentAmount)}}</text>
          </view>
          <view
            class="product-info"
            v-for="(item, index) in orderInfo.items"
            :key="index"
            :class="{ 'product-info--border': index < orderInfo.items.length - 1 }"
          >
            <image
              class="product-image"
              :src="item.productImage"
              mode="aspectFill"
            ></image>
            <view class="product-detail">
              <text class="product-name">{{item.productName}}</text>
              <text class="product-spec">{{item.spec || '默认规格'}}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 退款类型 -->
      <view class="form-section">
        <view class="section-title">退款类型</view>
        <!-- 虚拟订单 / 待发货：仅支持"仅退款" -->
        <view v-if="orderInfo.orderType !== 1 || orderInfo.orderStatus === 1" class="radio-item" style="color: #333; font-size: 28rpx;">
          仅退款
          <text style="font-size: 24rpx; color: #999; margin-left: 16rpx;">{{ orderInfo.orderStatus === 1 ? '待发货订单不支持退货退款' : '虚拟商品不支持退货退款' }}</text>
        </view>
        <u-radio-group v-else v-model="formData.refundType">
          <view class="radio-item">
            <u-radio name="1">
              <text>仅退款</text>
              <text class="radio-desc">未收到货，或与卖家协商同意不退货只退款</text>
            </u-radio>
          </view>
          <view class="radio-item">
            <u-radio name="2">
              <text>退货退款</text>
              <text class="radio-desc">已收到货，需要退还商品</text>
            </u-radio>
          </view>
        </u-radio-group>
      </view>

      <!-- 卖家退货地址（申请/修改阶段不显示，卖家同意后在详情页显示） -->
      <view class="form-section" v-if="false">
        <view class="section-title">退货地址</view>
        <view class="return-address-card">
          <view class="address-row">
            <text class="address-name">{{sellerReturnAddress.name}}</text>
            <text class="address-phone">{{sellerReturnAddress.phone}}</text>
          </view>
          <view class="address-detail">
            <text>{{sellerReturnAddress.province}}{{sellerReturnAddress.city}}{{sellerReturnAddress.area}}{{sellerReturnAddress.address}}</text>
          </view>
          <view class="address-copy" @click="copySellerAddress">
            <u-icon name="file-text" size="14" color="#1989fa"></u-icon>
            <text class="copy-text">一键复制</text>
          </view>
        </view>
      </view>

      <!-- 退款原因 -->
      <view class="form-section">
        <view class="section-title">退款原因</view>
        <view class="select-row" @click="showReasonPicker = true">
          <text class="select-label"><text class="required">*</text>选择原因</text>
          <view class="select-value">
            <text v-if="!formData.refundReason" class="placeholder">请选择退款原因</text>
            <text v-else>{{formData.refundReason}}</text>
            <u-icon name="arrow-right" size="16" color="#999"></u-icon>
          </view>
        </view>
      </view>

      <!-- 退款金额 -->
      <view class="form-section">
        <view class="section-title">退款金额</view>
        <view class="amount-input">
          <text class="amount-label">¥</text>
          <!-- ✅ P2-ORDER-1修复: placeholder和提示文本都使用$formatPrice统一价格格式 -->
          <input
            class="amount-field"
            type="digit"
            v-model="formData.refundAmount"
            :placeholder="`最多${$formatPrice(orderInfo.paymentAmount - orderInfo.refundedAmount)}`"
          />
        </view>
        <view class="amount-tip">
          <!-- ✅ P2-ORDER-1修复: 使用$formatPrice统一价格格式 -->
          <text>订单金额: {{$formatPrice(orderInfo.paymentAmount)}}</text>
          <text v-if="orderInfo.refundedAmount > 0" style="margin-left: 16rpx; color: #ff9900;">已退款: {{$formatPrice(orderInfo.refundedAmount)}}，最多可退: {{$formatPrice(orderInfo.paymentAmount - orderInfo.refundedAmount)}}</text>
        </view>
      </view>

      <!-- 退款说明 -->
      <view class="form-section">
        <view class="section-title">退款说明</view>
        <textarea
          class="textarea-field"
          v-model="formData.description"
          placeholder="请输入退款说明（选填）"
          maxlength="200"
        ></textarea>
        <view class="char-count">{{formData.description.length}}/200</view>
      </view>

      <!-- 上传凭证 -->
      <view class="form-section">
        <view class="section-title">
          <text>上传凭证</text>
          <text class="optional">(选填)</text>
        </view>
        <view class="upload-area">
          <view
            class="image-item"
            v-for="(image, index) in evidenceImages"
            :key="index"
          >
            <image class="image-preview" :src="image" mode="aspectFill"></image>
            <view class="image-delete" @click="deleteImage(index)">
              <u-icon name="close" size="16" color="#fff"></u-icon>
            </view>
          </view>
          <view
            class="upload-btn"
            v-if="evidenceImages.length < 9"
            @click="chooseImage"
          >
            <u-icon name="plus" size="40" color="#999"></u-icon>
            <text class="upload-text">{{evidenceImages.length}}/9</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 底部按钮 -->
    <view class="footer-toolbar">
      <button class="btn-submit" @click="submit" :disabled="submitting">
        <text v-if="!submitting">提交申请</text>
        <text v-else>提交中...</text>
      </button>
      <view class="safe-area-inset-bottom"></view>
    </view>

    <!-- 退款原因选择器 -->
    <u-picker
      v-model="showReasonPicker"
      mode="selector"
      :range="refundReasons"
      @confirm="onReasonConfirm"
      @cancel="showReasonPicker = false"
    ></u-picker>
  </view>
</template>

<script>
import { imageUtil } from '@/utils/imageUtil.js';

export default {
  data() {
    return {
      orderNo: '',
      refundNo: '',        // 退款单号（修改模式使用）
      isModifyMode: false, // 是否为修改模式
      orderInfo: {
        paymentAmount: 0,
        refundedAmount: 0,
        orderType: 1,
        orderStatus: null,
        items: []
      },
      formData: {
        refundType: '', // 1-仅退款, 2-退货退款
        refundReason: '',
        refundAmount: '',
        description: ''
      },
      evidenceImages: [],
      sellerReturnAddress: null,
      submitting: false,
      showReasonPicker: false,
      allowDirectBackOnce: false,
      refundReasons: [
        '商品质量问题',
        '商品与描述不符',
        '卖家发错货',
        '商品破损',
        '未按约定时间发货',
        '不想要了',
        '其他原因'
      ]
    };
  },
  computed: {
    // ✅ P2-ORDER-4修复: 检测表单是否有未保存的数据
    hasUnsavedData() {
      // 检查是否填写了退款原因
      if (this.formData.refundReason) return true;
      // 检查是否修改了退款金额(不等于默认值)
      const defaultAmount = (this.orderInfo.paymentAmount - this.orderInfo.refundedAmount).toString();
      if (this.formData.refundAmount &&
          this.formData.refundAmount !== defaultAmount) {
        return true;
      }
      // 检查是否填写了退款说明
      if (this.formData.description) return true;
      // 检查是否上传了证据图片
      if (this.evidenceImages.length > 0) return true;

      return false;
    }
  },
  onLoad(options) {
    if (options.orderNo) {
      this.orderNo = options.orderNo;
      this.loadOrderInfo();
    }
    // 修改模式：点击修改申请进入
    if (options.modify === 'true' && options.refundNo) {
      this.isModifyMode = true;
      this.refundNo = options.refundNo;
      // 加载已有退款数据进行回显
      this.loadRefundData(options.refundNo);
    }
  },
  // ✅ P2-ORDER-4修复: 拦截返回按钮,未保存数据时提示用户
  onBackPress() {
    if (this.allowDirectBackOnce) {
      this.allowDirectBackOnce = false;
      return false;
    }
    // 如果有未保存的数据,弹窗确认
    if (this.hasUnsavedData) {
      uni.showModal({
        title: '提示',
        content: '您填写的信息尚未提交,确定要离开吗?',
        confirmText: '确定离开',
        cancelText: '继续填写',
        success: (res) => {
          if (res.confirm) {
            // 用户确认离开,允许返回
            this.allowDirectBackOnce = true;
            uni.navigateBack();
          }
          // 如果用户取消,什么都不做 (阻止返回)
        }
      });
      // 返回 true 表示阻止默认的返回行为
      return true;
    }
    // 没有未保存数据,允许正常返回
    return false;
  },
  methods: {
    // 解析商品图片（图片可能是JSON数组字符串）
    parseProductImage(imageStr) {
      if (!imageStr || imageStr === '[]' || imageStr === 'null') {
        return '/static/logo.jpg';
      }
      try {
        if (imageStr.startsWith('[')) {
          const images = JSON.parse(imageStr);
          if (Array.isArray(images) && images.length > 0) {
            return imageUtil.getImageUrl(images[0]) || '/static/logo.jpg';
          }
        }
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      } catch (e) {
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      }
    },

    // 加载订单信息
    async loadOrderInfo() {
      try {
        uni.showLoading({ title: '加载中...' });

        // 使用与订单详情页一致的API接口
        const res = await this.$get('/order/detail', { orderNo: this.orderNo });

        if (res.code === 200 && res.data) {
          const order = res.data;

          // 存储所有商品项
          const allItems = (order.items || []).map(item => ({
            productImage: this.parseProductImage(item.productImage),
            productName: item.productName || '商品',
            spec: item.productSpec || ''
          }));

          this.orderInfo = {
            paymentAmount: order.paymentAmount || order.totalAmount || 0,
            refundedAmount: order.refundedAmount || 0,
            orderType: order.orderType || 1,
            orderStatus: order.orderStatus,
            items: allItems
          };

          // 虚拟订单 / 待发货：默认且仅允许"仅退款"
          if (this.orderInfo.orderType !== 1 || this.orderInfo.orderStatus === 1) {
            this.formData.refundType = '1';
          }

          // 保存卖家退货地址
          if (order.sellerReturnAddress) {
            try {
              this.sellerReturnAddress = typeof order.sellerReturnAddress === 'string'
                ? JSON.parse(order.sellerReturnAddress)
                : order.sellerReturnAddress;
            } catch (e) {
              console.warn('解析卖家退货地址失败:', e);
            }
          }

          // 默认退款金额为可退金额（扣除已退金额）
          const maxRefundable = this.orderInfo.paymentAmount - this.orderInfo.refundedAmount;
          this.formData.refundAmount = maxRefundable > 0 ? maxRefundable.toString() : '0';

        } else {
          throw new Error(res.message || '获取订单信息失败');
        }

        uni.hideLoading();
      } catch (error) {
        uni.hideLoading();
        console.error('加载订单信息失败:', error);
        uni.showToast({
          title: error.message || '加载失败',
          icon: 'none'
        });
      }
    },

    // 加载已有退款数据（修改模式回显）
    async loadRefundData(refundNo) {
      try {
        const res = await this.$get(`/order/refund/${refundNo}`);
        if (res.code === 200 && res.data) {
          const data = res.data;
          // 回显退款类型
          this.formData.refundType = data.refundType ? data.refundType.toString() : '1';
          // 回显退款原因
          if (data.refundReason) {
            this.formData.refundReason = data.refundReason;
          }
          // 回显退款金额
          if (data.refundAmount) {
            this.formData.refundAmount = data.refundAmount.toString();
          }
          // 回显退款说明
          if (data.description) {
            this.formData.description = data.description;
          }
          // 回显证据图片
          if (data.evidenceImages) {
            try {
              const images = JSON.parse(data.evidenceImages);
              if (Array.isArray(images)) {
                this.evidenceImages = images;
              }
            } catch (e) {
              console.warn('解析证据图片失败:', e);
            }
          }
          // 退货退款类型时通过专用接口获取卖家地址
          if (data.refundType === 2) {
            this.loadSellerAddress(refundNo);
          }
        }
      } catch (error) {
        console.error('加载退款数据失败:', error);
      }
    },

    // 通过专用接口加载卖家退货地址
    async loadSellerAddress(refundNo) {
      try {
        const res = await this.$get(`/order/return/address/${refundNo}`);
        if (res.code === 200 && res.data) {
          this.sellerReturnAddress = res.data;
        }
      } catch (e) {
        console.warn('加载卖家退货地址失败:', e);
      }
    },

    // 一键复制卖家退货地址
    copySellerAddress() {
      if (!this.sellerReturnAddress) return;
      const addr = this.sellerReturnAddress;
      const text = `${addr.name} ${addr.phone}\n${addr.province || ''}${addr.city || ''}${addr.area || ''}${addr.address || ''}`;
      uni.setClipboardData({
        data: text,
        success: () => {
          uni.showToast({ title: '地址已复制', icon: 'success' });
        }
      });
    },

    // 退款原因确认
    onReasonConfirm(e) {
      // selector模式返回索引数组 [index]
      const index = Array.isArray(e) ? e[0] : 0;
      this.formData.refundReason = this.refundReasons[index];
      this.showReasonPicker = false;
    },

    // 选择图片
    chooseImage() {
      const remainCount = 9 - this.evidenceImages.length;
      uni.chooseImage({
        count: remainCount,
        sizeType: ['compressed'],
        sourceType: ['album', 'camera'],
        success: (res) => {
          this.evidenceImages = this.evidenceImages.concat(res.tempFilePaths);
        }
      });
    },

    // 删除图片
    deleteImage(index) {
      uni.showModal({
        title: '提示',
        content: '确定要删除这张图片吗？',
        success: (res) => {
          if (res.confirm) {
            this.evidenceImages.splice(index, 1);
          }
        }
      });
    },

    // 提交申请 - 生产级真实API调用
    async submit() {
      // 验证退款类型
      if (!this.formData.refundType) {
        uni.showToast({
          title: '请选择退款类型',
          icon: 'none'
        });
        return;
      }

      // 验证退款原因
      if (!this.formData.refundReason) {
        uni.showToast({
          title: '请选择退款原因',
          icon: 'none'
        });
        return;
      }

      const refundAmount = parseFloat(this.formData.refundAmount);
      if (isNaN(refundAmount) || refundAmount <= 0) {
        uni.showToast({
          title: '请输入有效的退款金额',
          icon: 'none'
        });
        return;
      }

      const maxRefundable = this.orderInfo.paymentAmount - this.orderInfo.refundedAmount;
      if (refundAmount > maxRefundable) {
        uni.showToast({
          title: this.orderInfo.refundedAmount > 0 ? '退款金额不能超过可退金额' : '退款金额不能超过订单金额',
          icon: 'none'
        });
        return;
      }

      this.submitting = true;

      try {
        // 1. 先将证据图片上传到服务器（如果有）
        let evidenceImagesJson = null;
        if (this.evidenceImages.length > 0) {
          const uploadedUrls = [];
          for (let i = 0; i < this.evidenceImages.length; i++) {
            uni.showLoading({
              title: `上传图片(${i + 1}/${this.evidenceImages.length})...`,
              mask: true
            });
            const result = await this.$image.upload(
              '/local-file/upload/dto',
              this.evidenceImages[i],
              { path: 'images/refund' }
            );
            if (result && result.data && result.data.fileUrl) {
              uploadedUrls.push(result.data.fileUrl);
            } else {
              throw new Error(`第${i + 1}张图片上传失败`);
            }
          }
          uni.hideLoading();
          evidenceImagesJson = JSON.stringify(uploadedUrls);
        }

        // 2. 提交退款申请
        let res;
        if (this.isModifyMode && this.refundNo) {
          // 修改退款申请（卖家拒绝后）
          res = await this.$post('/order/refund/modify', {
            refundNo: this.refundNo,
            refundType: parseInt(this.formData.refundType),
            refundReason: this.formData.refundReason,
            refundAmount: refundAmount,
            description: this.formData.description
          });
        } else {
          // 新建退款申请
          res = await this.$post('/order/refund/apply', {
            orderNo: this.orderNo,
            refundType: parseInt(this.formData.refundType),
            refundReason: this.formData.refundReason,
            refundAmount: refundAmount,
            evidenceImages: evidenceImagesJson,
            description: this.formData.description
          });
        }

        if (res.code === 200) {
          uni.showToast({
            title: this.isModifyMode ? '修改申请已提交' : '退款申请已提交',
            icon: 'success'
          });

          // 延迟返回
          setTimeout(() => {
            uni.navigateBack();
          }, 1500);
        } else {
          throw new Error(res.message || '申请失败');
        }

      } catch (error) {
        uni.hideLoading();
        console.error('提交退款申请失败:', error);
        uni.showToast({
          title: error.message || '申请失败',
          icon: 'none'
        });
      } finally {
        this.submitting = false;
      }
    }
  }
};
</script>

<style scoped lang="scss">
.refund-apply-page {
  width: 100%;
  min-height: 100vh;
  background-color: #f5f5f5;
}

/* 页面内容 */
.page-content {
  padding: 20rpx;
  padding-bottom: 160rpx;
}

/* 订单信息区域 */
.order-info-section {
  margin-bottom: 20rpx;

  .section-title {
    font-size: 28rpx;
    color: #333;
    font-weight: bold;
    margin-bottom: 20rpx;
    padding-left: 10rpx;
  }

  .order-card {
    background-color: #fff;
    border-radius: 16rpx;
    padding: 30rpx;

    .order-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 20rpx;
      padding-bottom: 20rpx;
      border-bottom: 1rpx solid #f5f5f5;

      .order-no {
        font-size: 26rpx;
        color: #666;
      }

      .order-amount {
        font-size: 32rpx;
        color: #ff5500;
        font-weight: bold;
      }
    }

    .product-info {
      display: flex;
      gap: 20rpx;
      padding-bottom: 20rpx;

      &--border {
        border-bottom: 1rpx solid #f5f5f5;
        margin-bottom: 20rpx;
      }

      &:last-child {
        padding-bottom: 0;
      }

      .product-image {
        width: 120rpx;
        height: 120rpx;
        border-radius: 8rpx;
        background-color: #f5f5f5;
      }

      .product-detail {
        flex: 1;
        display: flex;
        flex-direction: column;
        justify-content: center;
        gap: 10rpx;

        .product-name {
          font-size: 28rpx;
          color: #333;
          overflow: hidden;
          text-overflow: ellipsis;
          display: -webkit-box;
          -webkit-line-clamp: 2;
          -webkit-box-orient: vertical;
        }

        .product-spec {
          font-size: 24rpx;
          color: #999;
        }
      }
    }
  }
}

/* 表单区域 */
.form-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;

  .section-title {
    font-size: 28rpx;
    color: #333;
    font-weight: bold;
    margin-bottom: 20rpx;

    .optional {
      font-size: 24rpx;
      color: #999;
      font-weight: normal;
      margin-left: 10rpx;
    }
  }

  .radio-item {
    margin-bottom: 30rpx;

    &:last-child {
      margin-bottom: 0;
    }

    .radio-desc {
      font-size: 24rpx;
      color: #999;
      margin-left: 16rpx;
    }
  }

  .return-address-card {
    background-color: #f7f7f7;
    border-radius: 12rpx;
    padding: 24rpx;

    .address-row {
      display: flex;
      align-items: center;
      gap: 20rpx;
      margin-bottom: 12rpx;

      .address-name {
        font-size: 28rpx;
        color: #333;
        font-weight: bold;
      }

      .address-phone {
        font-size: 26rpx;
        color: #666;
      }
    }

    .address-detail {
      font-size: 26rpx;
      color: #666;
      line-height: 1.5;
    }

    .address-copy {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 8rpx;
      margin-top: 20rpx;
      padding-top: 16rpx;
      border-top: 1rpx solid #eee;

      .copy-text {
        font-size: 26rpx;
        color: #ff6700;
      }
    }
  }

  .select-row {
    display: flex;
    align-items: center;
    justify-content: space-between;

    .select-label {
      font-size: 28rpx;
      color: #333;

      .required {
        color: #ff4d4f;
        margin-right: 4rpx;
      }
    }

    .select-value {
      display: flex;
      align-items: center;
      gap: 10rpx;

      text {
        font-size: 28rpx;
        color: #333;
      }

      .placeholder {
        color: #999;
      }
    }
  }

  .amount-input {
    display: flex;
    align-items: center;
    border-bottom: 1rpx solid #f5f5f5;
    padding-bottom: 20rpx;

    .amount-label {
      font-size: 40rpx;
      color: #333;
      font-weight: bold;
    }

    .amount-field {
      flex: 1;
      font-size: 40rpx;
      color: #333;
      font-weight: bold;
      margin-left: 10rpx;
    }
  }

  .amount-tip {
    margin-top: 10rpx;
    font-size: 24rpx;
    color: #999;
  }

  .textarea-field {
    width: 100%;
    min-height: 200rpx;
    padding: 20rpx;
    background-color: #f7f7f7;
    border-radius: 8rpx;
    font-size: 28rpx;
  }

  .char-count {
    text-align: right;
    font-size: 24rpx;
    color: #999;
    margin-top: 10rpx;
  }

  .upload-area {
    display: flex;
    flex-wrap: wrap;
    gap: 20rpx;

    .image-item {
      position: relative;
      width: 160rpx;
      height: 160rpx;
      border-radius: 8rpx;
      overflow: hidden;

      .image-preview {
        width: 100%;
        height: 100%;
      }

      .image-delete {
        position: absolute;
        top: 0;
        right: 0;
        width: 40rpx;
        height: 40rpx;
        background-color: rgba(0, 0, 0, 0.5);
        border-radius: 0 0 0 8rpx;
        display: flex;
        align-items: center;
        justify-content: center;
      }
    }

    .upload-btn {
      width: 160rpx;
      height: 160rpx;
      border: 1rpx dashed #ddd;
      border-radius: 8rpx;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      gap: 10rpx;

      .upload-text {
        font-size: 24rpx;
        color: #999;
      }
    }
  }
}

/* 底部按钮 */
.footer-toolbar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 99;
  background-color: #fff;
  padding: 20rpx 30rpx;
  border-top: 1rpx solid #eee;

  .btn-submit {
    width: 100%;
    height: 80rpx;
    line-height: 80rpx;
    background: linear-gradient(135deg, #ff9500, #ff6700);
    color: #fff;
    border-radius: 40rpx;
    font-size: 28rpx;
    border: none;

    &:disabled {
      opacity: 0.6;
    }
  }

  .btn-submit::after {
    border: none;
  }

  .safe-area-inset-bottom {
    height: env(safe-area-inset-bottom);
  }
}
</style>
