<template>
  <view class="reject-refund-container">
    <!-- 拒绝原因 -->
    <view class="reason-section">
      <text class="section-title">选择拒绝原因</text>
      <view class="reason-selector" @click="showReasonModal = true">
        <text class="reason-placeholder" v-if="!selectedReasonText">请选择拒绝原因</text>
        <text class="reason-selected" v-else>{{selectedReasonText}}</text>
        <text class="reason-arrow">></text>
      </view>
    </view>

    <!-- 补充说明 -->
    <view class="remark-section">
      <text class="section-title">补充描述</text>
      <text class="remark-desc">请详细描述拒绝原因,平台将作为凭证留存并帮助你维护权益</text>
      <textarea
        v-model="remark"
        class="remark-input"
        placeholder="请详细说明拒绝退款的具体原因..."
        maxlength="200"
      ></textarea>
      <view class="char-count">{{remark.length}}/200</view>
    </view>

    <!-- 上传凭证 -->
    <view class="evidence-section">
      <text class="section-title">上传凭证</text>
      <text class="remark-desc">上传相关凭证图片，如商品照片、聊天记录等</text>
      <view class="image-grid">
        <view
          class="image-item"
          v-for="(img, index) in evidenceImages"
          :key="index"
        >
          <image class="image-preview" :src="img" mode="aspectFill" @click="previewImage(index)"></image>
          <view class="image-delete" @click.stop="deleteImage(index)">
            <text class="delete-icon">×</text>
          </view>
        </view>
        <view
          class="upload-btn"
          v-if="evidenceImages.length < 9"
          @click="chooseImage"
        >
          <text class="upload-icon">+</text>
          <text class="upload-text">{{evidenceImages.length}}/9</text>
        </view>
      </view>
    </view>

    <!-- 提交按钮 -->
    <view class="submit-section">
      <button class="submit-btn" @click="submitReject" :disabled="!selectedReason || submitting">
        {{submitting ? '提交中...' : '提交拒绝申请'}}
      </button>
    </view>

    <!-- 拒绝原因弹窗 -->
    <view class="reason-modal" v-if="showReasonModal" @click="showReasonModal = false">
      <view class="reason-modal-content" @click.stop>
        <view class="reason-modal-header">
          <text class="reason-modal-title">选择拒绝原因</text>
          <text class="reason-modal-close" @click="showReasonModal = false">×</text>
        </view>
        <view class="reason-modal-list">
          <view
            v-for="reason in rejectReasons"
            :key="reason.id"
            class="reason-modal-item"
            @click="selectReason(reason.id)"
          >
            <view class="reason-modal-content-text">
              <text class="reason-modal-text">{{reason.text}}</text>
              <text class="reason-modal-desc">{{reason.desc}}</text>
            </view>
            <radio :checked="selectedReason === reason.id" color="#ff6700"></radio>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      orderNo: '',
      selectedReason: '',
      selectedReasonText: '',
      remark: '',
      showReasonModal: false,
      submitting: false,
      evidenceImages: [], // 本地临时路径数组
      rejectReasons: [
        { id: '1', text: '商品无质量问题', desc: '商品符合描述，无质量问题' },
        { id: '2', text: '商品已使用', desc: '商品已被使用，影响二次销售' },
        { id: '3', text: '超出退款期限', desc: '已超过平台规定的退款期限' },
        { id: '4', text: '买家原因', desc: '因买家个人原因申请退款' },
        { id: '5', text: '其他原因', desc: '其他合理原因' }
      ]
    }
  },
  onLoad(options) {
    if (options.orderNo) {
      this.orderNo = options.orderNo;
    }
  },
  methods: {
    selectReason(id) {
      this.selectedReason = id;
      const selectedReason = this.rejectReasons.find(reason => reason.id === id);
      this.selectedReasonText = selectedReason ? selectedReason.text : '';
      this.showReasonModal = false;
    },

    // 选择图片（只保存本地路径，提交时再上传）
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
      this.evidenceImages.splice(index, 1);
    },

    // 预览图片
    previewImage(index) {
      uni.previewImage({
        current: index,
        urls: this.evidenceImages
      });
    },

    async submitReject() {
      if (!this.selectedReason) {
        uni.showToast({ title: '请选择拒绝原因', icon: 'none' });
        return;
      }
      if (!this.orderNo) {
        uni.showToast({ title: '订单信息缺失', icon: 'none' });
        return;
      }

      this.submitting = true;

      try {
        // 1. 逐张上传图片到服务器
        const uploadedUrls = [];
        for (let i = 0; i < this.evidenceImages.length; i++) {
          uni.showLoading({
            title: `上传图片(${i + 1}/${this.evidenceImages.length})...`,
            mask: true
          });
          const result = await this.$image.upload(
            '/local-file/upload/dto',
            this.evidenceImages[i],
            { path: 'images/refund/seller' }
          );
          if (result && result.data && result.data.fileUrl) {
            uploadedUrls.push(result.data.fileUrl);
          } else {
            throw new Error(`第${i + 1}张图片上传失败`);
          }
        }
        uni.hideLoading();

        // 2. 提交拒绝申请
        uni.showLoading({ title: '提交中...', mask: true });

        let rejectResponse = this.selectedReasonText;
        if (this.remark) {
          rejectResponse += '：' + this.remark;
        }

        const postData = {
          orderNo: this.orderNo,
          response: rejectResponse
        };
        if (uploadedUrls.length > 0) {
          postData.evidenceImages = JSON.stringify(uploadedUrls);
        }

        const result = await this.$post('/order/refund/seller/reject', postData);

        uni.hideLoading();

        if (result.code === 200) {
          uni.showToast({ title: '拒绝申请已提交', icon: 'success' });

          setTimeout(() => {
            const pages = getCurrentPages();
            const prevPage = pages[pages.length - 2];
            if (prevPage) {
              if (prevPage.loadOrders) {
                prevPage.page = 1;
                prevPage.orderList = [];
                prevPage.loadOrders();
              }
              if (prevPage.loadOrderDetail) {
                prevPage.loadOrderDetail();
              }
              if (prevPage.loadRefundDetail) {
                prevPage.loadRefundDetail();
              }
            }
            uni.navigateBack();
          }, 1500);
        } else {
          throw new Error(result.message);
        }
      } catch (e) {
        uni.hideLoading();
        this.submitting = false;
        uni.showToast({ title: e.message || '操作失败', icon: 'none' });
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.reject-refund-container {
  min-height: 100vh;
  background-color: #f5f5f5;
  padding-bottom: 40rpx;
}

.reason-section {
  background-color: #fff;
  margin: 20rpx;
  padding: 30rpx;
  border-radius: 16rpx;
}

.section-title {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
  display: block;
  margin-bottom: 20rpx;
}

.reason-selector {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20rpx;
  border: 2rpx solid #e0e0e0;
  border-radius: 12rpx;
  background-color: #fff;
}

.reason-placeholder {
  font-size: 28rpx;
  color: #999;
}

.reason-selected {
  font-size: 28rpx;
  color: #333;
  font-weight: bold;
}

.reason-arrow {
  font-size: 24rpx;
  color: #999;
  transform: rotate(90deg);
}

.remark-section {
  background-color: #fff;
  margin: 20rpx;
  padding: 30rpx;
  border-radius: 16rpx;
}

.remark-desc {
  font-size: 26rpx;
  color: #666;
  line-height: 1.5;
  margin-bottom: 20rpx;
  display: block;
}

.remark-input {
  width: 100%;
  height: 200rpx;
  border: 2rpx solid #e0e0e0;
  border-radius: 12rpx;
  padding: 20rpx;
  font-size: 28rpx;
  color: #333;
  box-sizing: border-box;
  resize: none;
}

.char-count {
  text-align: right;
  font-size: 24rpx;
  color: #999;
  margin-top: 10rpx;
}

/* 上传凭证 */
.evidence-section {
  background-color: #fff;
  margin: 20rpx;
  padding: 30rpx;
  border-radius: 16rpx;
}

.image-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
}

.image-item {
  position: relative;
  width: 200rpx;
  height: 200rpx;
  border-radius: 12rpx;
  overflow: hidden;
}

.image-preview {
  width: 100%;
  height: 100%;
}

.image-delete {
  position: absolute;
  top: 0;
  right: 0;
  width: 44rpx;
  height: 44rpx;
  background-color: rgba(0, 0, 0, 0.5);
  border-radius: 0 0 0 12rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}

.delete-icon {
  font-size: 28rpx;
  color: #fff;
  font-weight: bold;
}

.upload-btn {
  width: 200rpx;
  height: 200rpx;
  border: 2rpx dashed #ddd;
  border-radius: 12rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
}

.upload-icon {
  font-size: 56rpx;
  color: #999;
  line-height: 1;
}

.upload-text {
  font-size: 24rpx;
  color: #999;
}

.submit-section {
  margin: 40rpx 20rpx;
}

.submit-btn {
  width: 100%;
  height: 88rpx;
  background: linear-gradient(135deg, #ff9500, #ff6700);
  color: #fff;
  border: none;
  border-radius: 44rpx;
  font-size: 32rpx;
  font-weight: bold;
}

.submit-btn:disabled {
  background: #ccc;
  color: #999;
}

/* 拒绝原因弹窗 */
.reason-modal {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  top: 0;
  background: rgba(0,0,0,0.3);
  z-index: 9999;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}

.reason-modal-content {
  width: 100%;
  background: #fff;
  border-top-left-radius: 16px;
  border-top-right-radius: 16px;
  padding: 24px 20px 20px 20px;
  box-sizing: border-box;
  animation: slideUp 0.3s;
}

@keyframes slideUp {
  from { transform: translateY(100%);}
  to { transform: translateY(0);}
}

.reason-modal-header {
  display: flex;
  justify-content: center;
  align-items: center;
  position: relative;
  margin-bottom: 18px;
  height: 40px;
}

.reason-modal-title {
  font-size: 18px;
  font-weight: bold;
  flex: 1;
  text-align: center;
  z-index: 1;
  line-height: 40px;
}

.reason-modal-close {
  position: absolute;
  right: 4px;
  top: -8px;
  font-size: 22px;
  color: #999;
  padding: 0 2px;
  cursor: pointer;
  z-index: 2;
  height: 40px;
  line-height: 40px;
}

.reason-modal-list {
  max-height: 400px;
  overflow-y: auto;
}

.reason-modal-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
  padding: 0 2px;
}

.reason-modal-content-text {
  flex: 1;
}

.reason-modal-text {
  font-size: 16px;
  color: #333;
  display: block;
  margin-bottom: 4px;
}

.reason-modal-desc {
  font-size: 14px;
  color: #999;
  display: block;
}
</style>
