<template>
  <view class="rights-protection-container">


    <!-- 有数据时显示的内容 -->
    <template v-if="showData">
      <!-- 订单信息 -->
      <view class="order-info-card">
        <text class="card-title">订单信息</text>
        <view class="order-item">
          <image :src="orderInfo.productImage" class="product-image"></image>
          <view class="product-info">
            <text class="product-name">{{orderInfo.productName}}</text>
            <text class="product-spec">{{orderInfo.spec || '默认规格'}}</text>
            <view class="product-price-row">
              <text class="product-price">¥{{orderInfo.price}}</text>
              <text class="product-count">x{{orderInfo.count}}</text>
            </view>
          </view>
        </view>
        <view class="order-detail">
          <text class="order-no">订单号：{{orderInfo.orderNo}}</text>
          <text class="order-time">下单时间：{{orderInfo.createTime}}</text>
        </view>
      </view>

      <!-- 维权类型 -->
      <view class="rights-type-card">
        <text class="card-title">维权类型</text>
        <view class="type-list">
          <view 
            class="type-item" 
            v-for="type in rightsTypes" 
            :key="type.id"
            :class="{ active: selectedType === type.id }"
            @click="selectType(type.id)"
          >
            <text class="type-text">{{type.name}}</text>
            <text class="type-desc">{{type.desc}}</text>
          </view>
        </view>
      </view>

      <!-- 维权原因 -->
      <view class="reason-card">
        <text class="card-title">维权原因</text>
        <view class="reason-list">
          <view 
            class="reason-item" 
            v-for="reason in rightsReasons" 
            :key="reason.id"
            :class="{ active: selectedReason === reason.id }"
            @click="selectReason(reason.id)"
          >
            <text class="reason-text">{{reason.text}}</text>
          </view>
        </view>
      </view>

      <!-- 问题描述 -->
      <view class="description-card">
        <text class="card-title">问题描述</text>
        <textarea 
          class="description-input" 
          placeholder="请详细描述您遇到的问题..."
          v-model="description"
          maxlength="500"
        ></textarea>
        <text class="char-count">{{description.length}}/500</text>
      </view>

      <!-- 上传凭证 -->
      <view class="upload-card">
        <text class="card-title">上传凭证</text>
        <text class="upload-desc">请上传相关图片作为维权凭证（最多9张）</text>
        <view class="upload-list">
          <view 
            class="upload-item" 
            v-for="(image, index) in uploadedImages" 
            :key="index"
          >
            <image :src="image" class="upload-image" mode="aspectFill"></image>
            <text class="delete-btn" @click="deleteImage(index)">×</text>
          </view>
          <view class="upload-btn" @click="chooseImage" v-if="uploadedImages.length < 9">
            <text class="upload-icon">+</text>
            <text class="upload-text">添加图片</text>
          </view>
        </view>
      </view>

      <!-- 联系方式 -->
      <view class="contact-card">
        <text class="card-title">联系方式</text>
        <view class="contact-item">
          <text class="contact-label">手机号码</text>
          <input 
            class="contact-input" 
            type="number" 
            placeholder="请输入手机号码"
            v-model="contactPhone"
          />
        </view>
      </view>

      <!-- 提交按钮 -->
      <view class="submit-section">
        <button class="submit-btn" @click="submitRightsProtection">提交维权申请</button>
      </view>
    </template>

    <!-- 无数据时的空状态 -->
    <template v-else>
      <view class="empty-state">
<!--        <image src="/static/right_money.png" class="empty-image"></image>-->
        <image src="https://qaw.wwyxc.xyz/api/files/images/public/right_money.png" class="empty-img"></image>
        <text class="empty-title">成功提交退款.......s</text>
        <text class="empty-desc">错过消息......</text>
        <button class="empty-btn" @click="showData = true">立即订阅</button>
        <text class="view-refund-text" @click="viewRefundDetail">查看退款详情</text>
      </view>
    </template>
  </view>
</template>

<script>
export default {
  data() {
    return {
      // 控制数据展示
      showData: false, // 设置为 false 来隐藏数据
      orderInfo: {
        orderNo: '2827678011995096363',
        productImage: '/subpages/order/static/images/product1.jpg',
        productName: '鞋子',
        spec: '尺码: 42 颜色: 黑色',
        price: '0.10',
        count: '1',
        createTime: '2025-07-13 16:55:05'
      },
      rightsTypes: [
        {
          id: '1',
          name: '商品质量问题',
          desc: '商品存在质量问题'
        },
        {
          id: '2', 
          name: '商品与描述不符',
          desc: '收到的商品与页面描述不符'
        },
        {
          id: '3',
          name: '商家服务问题',
          desc: '商家服务态度恶劣或拒绝处理'
        },
        {
          id: '4',
          name: '物流问题',
          desc: '物流配送问题导致商品损坏'
        }
      ],
      rightsReasons: [
        { id: '1', text: '商品有破损' },
        { id: '2', text: '商品有瑕疵' },
        { id: '3', text: '商品功能异常' },
        { id: '4', text: '商品尺寸不符' },
        { id: '5', text: '商品颜色不符' },
        { id: '6', text: '商家拒绝退款' },
        { id: '7', text: '商家态度恶劣' },
        { id: '8', text: '其他问题' }
      ],
      selectedType: '',
      selectedReason: '',
      description: '',
      uploadedImages: [],
      contactPhone: ''
    }
  },
  methods: {
    selectType(typeId) {
      this.selectedType = typeId;
    },
    selectReason(reasonId) {
      this.selectedReason = reasonId;
    },
    chooseImage() {
      uni.chooseImage({
        count: 9 - this.uploadedImages.length,
        sizeType: ['compressed'],
        sourceType: ['album', 'camera'],
        success: (res) => {
          this.uploadedImages = [...this.uploadedImages, ...res.tempFilePaths];
        }
      });
    },
    deleteImage(index) {
      this.uploadedImages.splice(index, 1);
    },
    submitRightsProtection() {
      // 验证表单
      if (!this.selectedType) {
        uni.showToast({
          title: '请选择维权类型',
          icon: 'none'
        });
        return;
      }
      
      if (!this.selectedReason) {
        uni.showToast({
          title: '请选择维权原因',
          icon: 'none'
        });
        return;
      }
      
      if (!this.description.trim()) {
        uni.showToast({
          title: '请填写问题描述',
          icon: 'none'
        });
        return;
      }
      
      if (!this.contactPhone) {
        uni.showToast({
          title: '请填写联系方式',
          icon: 'none'
        });
        return;
      }

      // 提交维权申请
      uni.showLoading({
        title: '提交中...'
      });

      setTimeout(() => {
        uni.hideLoading();
        uni.showToast({
          title: '维权申请已提交',
          icon: 'success'
        });
        
        // 返回上一页
        setTimeout(() => {
          uni.navigateBack();
        }, 1500);
      }, 2000);
    },
    viewRefundDetail() {
      uni.navigateBack();
    }
  }
}
</script>

<style lang="scss" scoped>
.rights-protection-container {
  min-height: 100vh;
  background-color: #f5f5f5;
  padding-bottom: 120rpx;
}

.header {
  background-color: #fff;
  padding: 20rpx 30rpx;
  text-align: center;
  border-bottom: 1rpx solid #f0f0f0;
}

.header-title {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
}

.order-info-card,
.rights-type-card,
.reason-card,
.description-card,
.upload-card,
.contact-card {
  background-color: #fff;
  margin: 20rpx;
  border-radius: 16rpx;
  padding: 30rpx;
}

.card-title {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
  display: block;
  margin-bottom: 20rpx;
}

.order-item {
  display: flex;
  margin-bottom: 20rpx;
}

.product-image {
  width: 120rpx;
  height: 120rpx;
  border-radius: 8rpx;
  margin-right: 20rpx;
}

.product-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.product-name {
  font-size: 28rpx;
  color: #333;
  line-height: 1.4;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.product-spec {
  font-size: 24rpx;
  color: #999;
  margin-top: 8rpx;
}

.product-price-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8rpx;
}

.product-price {
  font-size: 28rpx;
  color: #e74c3c;
  font-weight: bold;
}

.product-count {
  font-size: 24rpx;
  color: #999;
}

.order-detail {
  border-top: 1rpx solid #f0f0f0;
  padding-top: 20rpx;
}

.order-no,
.order-time {
  font-size: 24rpx;
  color: #666;
  display: block;
  margin-bottom: 8rpx;
}

.type-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.type-item {
  border: 2rpx solid #e0e0e0;
  border-radius: 12rpx;
  padding: 20rpx;
  transition: all 0.3s;
}

.type-item.active {
  border-color: #3576f5;
  background-color: #f0f8ff;
}

.type-text {
  font-size: 28rpx;
  color: #333;
  font-weight: bold;
  display: block;
  margin-bottom: 8rpx;
}

.type-desc {
  font-size: 24rpx;
  color: #666;
}

.reason-list {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 20rpx;
}

.reason-item {
  border: 2rpx solid #e0e0e0;
  border-radius: 12rpx;
  padding: 20rpx;
  text-align: center;
  transition: all 0.3s;
}

.reason-item.active {
  border-color: #3576f5;
  background-color: #f0f8ff;
}

.reason-text {
  font-size: 26rpx;
  color: #333;
}

.description-input {
  width: 100%;
  height: 200rpx;
  border: 2rpx solid #e0e0e0;
  border-radius: 12rpx;
  padding: 20rpx;
  font-size: 28rpx;
  color: #333;
  box-sizing: border-box;
}

.char-count {
  font-size: 24rpx;
  color: #999;
  text-align: right;
  margin-top: 10rpx;
}

.upload-desc {
  font-size: 24rpx;
  color: #666;
  margin-bottom: 20rpx;
}

.upload-list {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 20rpx;
}

.upload-item {
  position: relative;
  width: 100%;
  height: 200rpx;
}

.upload-image {
  width: 100%;
  height: 100%;
  border-radius: 8rpx;
}

.delete-btn {
  position: absolute;
  top: -10rpx;
  right: -10rpx;
  width: 40rpx;
  height: 40rpx;
  background-color: rgba(0, 0, 0, 0.6);
  color: #fff;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
}

.upload-btn {
  width: 100%;
  height: 200rpx;
  border: 2rpx dashed #ccc;
  border-radius: 8rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background-color: #fafafa;
}

.upload-icon {
  font-size: 48rpx;
  color: #ccc;
  margin-bottom: 10rpx;
}

.upload-text {
  font-size: 24rpx;
  color: #999;
}

.contact-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.contact-label {
  font-size: 28rpx;
  color: #333;
}

.contact-input {
  flex: 1;
  margin-left: 20rpx;
  padding: 20rpx;
  border: 2rpx solid #e0e0e0;
  border-radius: 8rpx;
  font-size: 28rpx;
  color: #333;
}

.submit-section {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  background-color: #fff;
  padding: 20rpx;
  border-top: 1rpx solid #f0f0f0;
}

.submit-btn {
  width: 100%;
  height: 80rpx;
  background-color: #3576f5;
  color: #fff;
  border: none;
  border-radius: 40rpx;
  font-size: 32rpx;
  font-weight: bold;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding-top: 200rpx;
  min-height: 60vh;
}

.empty-image {
  width: 300rpx;
  height: 300rpx;
  margin-bottom: 40rpx;
}

.empty-title {
  font-size: 36rpx;
  color: #333;
  font-weight: bold;
  margin-bottom: 20rpx;
}

.empty-desc {
  font-size: 28rpx;
  color: #999;
  margin-bottom: 60rpx;
}

.empty-btn {
  width: 300rpx;
  height: 80rpx;
  background-color: #ffbe00;
  color: #fff;
  border: none;
  border-radius: 40rpx;
  font-size: 32rpx;
  font-weight: bold;
  margin-bottom: 20rpx;
}

.view-refund-text {
  color: #3576f5;
  font-size: 24rpx;
  font-weight: normal;
  text-decoration: underline;
  cursor: pointer;
  margin-top: 20rpx;
}
</style> 