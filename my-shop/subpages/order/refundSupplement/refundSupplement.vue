<template>
  <view class="supplement-evidence-page">
    <!-- 自定义导航栏 -->
    <view class="custom-navbar">
      <view class="navbar-back" @click="goBack">
        <u-icon name="arrow-left" size="20" color="#333"></u-icon>
      </view>
      <view class="navbar-title">{{ role === 'seller' ? '卖家补充凭证' : '补充凭证' }}</view>
      <view class="navbar-placeholder"></view>
    </view>

    <view class="page-content">
      <!-- 提示信息 -->
      <view class="tips-section">
        <view class="tips-header">
          <u-icon name="info-circle" size="20" color="#ff6700"></u-icon>
          <text class="tips-title">凭证提交说明</text>
        </view>
        <view class="tips-content">
          <text>&#8226; 请上传与退款相关的证据材料</text>
          <text>&#8226; 支持商品照片、聊天记录截图、物流信息等</text>
          <text>&#8226; 最多可上传9张图片</text>
          <text>&#8226; 补充凭证有助于加快退款处理</text>
        </view>
      </view>

      <!-- 退款信息 -->
      <view class="info-section">
        <view class="section-title">退款信息</view>
        <view class="info-card">
          <view class="info-row">
            <text class="label">退款编号</text>
            <text class="value">{{refundNo}}</text>
          </view>
        </view>
      </view>

      <!-- 上传凭证 -->
      <view class="upload-section">
        <view class="section-title">
          <text>上传凭证</text>
          <text class="required">*</text>
        </view>
        <view class="upload-area">
          <view
            class="image-item"
            v-for="(image, index) in newImages"
            :key="index"
          >
            <image class="image-preview" :src="image" mode="aspectFill"></image>
            <view class="image-delete" @click="deleteImage(index)">
              <u-icon name="close" size="16" color="#fff"></u-icon>
            </view>
          </view>
          <view
            class="upload-btn"
            v-if="newImages.length < 9"
            @click="chooseImage"
          >
            <u-icon name="plus" size="40" color="#999"></u-icon>
            <text class="upload-text">{{newImages.length}}/9</text>
          </view>
        </view>
      </view>

      <!-- 凭证说明 -->
      <view class="form-section">
        <view class="section-title">凭证说明</view>
        <textarea
          class="textarea-field"
          v-model="description"
          placeholder="请说明您补充的凭证内容"
          maxlength="500"
        ></textarea>
        <view class="char-count">{{description.length}}/500</view>
      </view>
    </view>

    <!-- 底部按钮 -->
    <view class="footer-toolbar">
      <button class="btn-submit" @click="submit" :disabled="submitting">
        <text v-if="!submitting">提交凭证</text>
        <text v-else>提交中...</text>
      </button>
      <view class="safe-area-inset-bottom"></view>
    </view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      refundNo: '',
      role: 'buyer',
      newImages: [],
      description: '',
      submitting: false
    };
  },
  onLoad(options) {
    if (options.refundNo) {
      this.refundNo = options.refundNo;
    }
    if (options.role === 'seller') {
      this.role = 'seller';
    }
  },
  methods: {
    goBack() {
      uni.navigateBack();
    },

    // 选择图片
    chooseImage() {
      const remainCount = 9 - this.newImages.length;
      uni.chooseImage({
        count: remainCount,
        sizeType: ['compressed'],
        sourceType: ['album', 'camera'],
        success: (res) => {
          this.newImages = this.newImages.concat(res.tempFilePaths);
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
            this.newImages.splice(index, 1);
          }
        }
      });
    },

    // 提交凭证
    async submit() {
      if (this.newImages.length === 0) {
        uni.showToast({
          title: '请至少上传一张凭证图片',
          icon: 'none'
        });
        return;
      }

      this.submitting = true;

      try {
        // 1. 逐张上传图片到服务器，获取服务器URL
        const uploadedUrls = [];
        for (let i = 0; i < this.newImages.length; i++) {
          uni.showLoading({
            title: `上传图片(${i + 1}/${this.newImages.length})...`,
            mask: true
          });
          const result = await this.$image.upload(
            '/local-file/upload/dto',
            this.newImages[i],
            { path: 'images/refund' }
          );
          if (result && result.data && result.data.fileUrl) {
            uploadedUrls.push(result.data.fileUrl);
          } else {
            throw new Error(`第${i + 1}张图片上传失败`);
          }
        }
        uni.hideLoading();

        // 2. 根据角色调用不同接口
        const apiUrl = this.role === 'seller'
          ? '/order/refund/seller/supplement'
          : '/order/refund/supplement';
        const res = await this.$post(apiUrl, {
          refundNo: this.refundNo,
          evidenceImages: JSON.stringify(uploadedUrls),
          description: this.description
        });

        if (res.code === 200) {
          uni.showModal({
            title: '提交成功',
            content: this.role === 'seller'
              ? '补充凭证已成功提交'
              : '补充凭证已成功提交，卖家将在审核时参考您提供的凭证',
            showCancel: false,
            success: () => {
              uni.navigateBack();
            }
          });
        } else {
          throw new Error(res.message || '提交失败');
        }

      } catch (error) {
        uni.hideLoading();
        uni.showToast({
          title: error.message || '提交失败',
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
.supplement-evidence-page {
  width: 100%;
  max-width: 100vw;
  min-height: 100vh;
  background-color: #f5f5f5;
  box-sizing: border-box;
  overflow-x: hidden;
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
  box-sizing: border-box;
  width: 100%;

  .navbar-back,
  .navbar-placeholder {
    width: 60rpx;
    flex-shrink: 0;
  }

  .navbar-title {
    flex: 1;
    font-size: 32rpx;
    font-weight: bold;
    color: #333;
    text-align: center;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

/* 页面内容 */
.page-content {
  padding: 20rpx;
  padding-bottom: 160rpx;
  box-sizing: border-box;
  width: 100%;
  max-width: 100vw;
  overflow-x: hidden;
}
.tips-section {
  background: linear-gradient(135deg, #fff5ee 0%, #ffe8d6 100%);
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;

  .tips-header {
    display: flex;
    align-items: center;
    gap: 10rpx;
    margin-bottom: 20rpx;

    .tips-title {
      font-size: 28rpx;
      font-weight: bold;
      color: #ff6700;
    }
  }

  .tips-content {
    display: flex;
    flex-direction: column;
    gap: 10rpx;

    text {
      font-size: 24rpx;
      color: #666;
      line-height: 1.6;
    }
  }
}

/* 信息区域 */
.info-section {
  margin-bottom: 20rpx;

  .section-title {
    font-size: 28rpx;
    color: #333;
    font-weight: bold;
    margin-bottom: 20rpx;
    padding-left: 10rpx;
  }

  .info-card {
    background-color: #fff;
    border-radius: 16rpx;
    padding: 30rpx;

    .info-row {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 20rpx;
      padding: 15rpx 0;

      .label {
        flex-shrink: 0;
        width: 140rpx;
        font-size: 28rpx;
        color: #666;
      }

      .value {
        flex: 1;
        min-width: 0;
        font-size: 28rpx;
        color: #333;
        text-align: right;
        word-break: break-all;
      }
    }
  }
}

/* 上传区域 */
.upload-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;
  box-sizing: border-box;
  width: 100%;

  .section-title {
    font-size: 28rpx;
    color: #333;
    font-weight: bold;
    margin-bottom: 20rpx;

    .required {
      color: #f56c6c;
      margin-left: 5rpx;
    }
  }

  .upload-area {
    display: flex;
    flex-wrap: wrap;
    gap: 16rpx;
    box-sizing: border-box;
    width: 100%;

    .image-item {
      position: relative;
      width: calc((100% - 32rpx) / 3);
      height: auto;
      aspect-ratio: 1 / 1;
      flex-shrink: 0;
      border-radius: 8rpx;
      overflow: hidden;
      box-sizing: border-box;

      .image-preview {
        width: 100%;
        height: 100%;
        display: block;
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
      width: calc((100% - 32rpx) / 3);
      height: auto;
      aspect-ratio: 1 / 1;
      flex-shrink: 0;
      box-sizing: border-box;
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

/* 表单区域 */
.form-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;
  box-sizing: border-box;
  width: 100%;

  .section-title {
    font-size: 28rpx;
    color: #333;
    font-weight: bold;
    margin-bottom: 20rpx;
  }

  .textarea-field {
    width: 100%;
    min-height: 200rpx;
    padding: 20rpx;
    background-color: #f7f7f7;
    border-radius: 8rpx;
    font-size: 28rpx;
    box-sizing: border-box;
    overflow-wrap: break-word;
  }

  .char-count {
    text-align: right;
    font-size: 24rpx;
    color: #999;
    margin-top: 10rpx;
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
    margin: 0;
    padding: 0;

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
