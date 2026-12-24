<template>
  <view class="supplement-evidence-page">
    <view class="page-content">
      <!-- 平台受理提示 -->
      <view class="platform-notice" v-if="interventionStatus >= 1 && interventionStatus <= 2">
        <u-icon name="checkmark-circle" size="20" color="#fff"></u-icon>
        <text class="notice-text">平台已介入处理，请买家和卖家补充证据，客服将根据证据判决</text>
      </view>

      <!-- 提示信息 -->
      <view class="tips-section">
        <view class="tips-header">
          <u-icon name="info-circle" size="20" color="#ff6700"></u-icon>
          <text class="tips-title">证据提交说明</text>
        </view>
        <view class="tips-content">
          <text>• 请上传与纠纷相关的证据材料</text>
          <text>• 支持聊天记录截图、商品照片、物流信息等</text>
          <text>• 最多可上传9张图片</text>
          <text>• 证据一旦提交不可撤回，请确认后提交</text>
        </view>
      </view>

      <!-- 介入信息 -->
      <view class="info-section">
        <view class="section-title">介入信息</view>
        <view class="info-card">
          <view class="info-row">
            <text class="label">介入编号</text>
            <text class="value">{{interventionNo}}</text>
          </view>
          <view class="info-row">
            <text class="label">订单号</text>
            <text class="value">{{orderNo}}</text>
          </view>
          <view class="info-row">
            <text class="label">当前状态</text>
            <text class="value status">{{statusText}}</text>
          </view>
        </view>
      </view>

      <!-- 已提交的证据列表 -->
      <view class="evidence-list-section" v-if="evidenceList.length > 0">
        <view class="section-title">已提交的证据 ({{evidenceList.length}})</view>
        <view class="evidence-list">
          <view
            class="evidence-item"
            v-for="(item, index) in evidenceList"
            :key="index"
          >
            <view class="evidence-header">
              <text class="submitter">{{getSubmitterText(item.submitterType)}}</text>
              <text class="time">{{formatTime(item.createTime)}}</text>
            </view>
            <view class="evidence-images" v-if="item.images">
              <image
                v-for="(img, imgIndex) in parseImages(item.images)"
                :key="imgIndex"
                class="evidence-img"
                :src="img"
                mode="aspectFill"
                @click="previewImage(parseImages(item.images), img)"
              ></image>
            </view>
            <view class="evidence-desc" v-if="item.description">
              <text>{{item.description}}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 上传新证据 -->
      <view class="upload-section">
        <view class="section-title">
          <text>上传证据</text>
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

      <!-- 证据说明 -->
      <view class="form-section">
        <view class="section-title">证据说明</view>
        <textarea
          class="textarea-field"
          v-model="description"
          placeholder="请说明您上传的证据内容"
          maxlength="500"
        ></textarea>
        <view class="char-count">{{description.length}}/500</view>
      </view>
    </view>

    <!-- 底部按钮 -->
    <view class="footer-toolbar">
      <button class="btn-submit" @click="submit" :disabled="submitting">
        <text v-if="!submitting">提交证据</text>
        <text v-else>提交中...</text>
      </button>
      <view class="safe-area-inset-bottom"></view>
    </view>
  </view>
</template>

<script>
import { imageUtil } from '@/utils/imageUtil.js';

export default {
  data() {
    return {
      interventionNo: '',
      orderNo: '',
      interventionStatus: 0,
      evidenceList: [],
      newImages: [],
      description: '',
      submitting: false,
      userType: 1 // 1-买家, 2-卖家
    };
  },
  computed: {
    statusText() {
      const statusMap = {
        0: '待受理',
        1: '受理中',
        2: '判决中',
        3: '已判决'
      };
      return statusMap[this.interventionStatus] || '未知';
    }
  },
  onLoad(options) {
    if (options.interventionNo) {
      this.interventionNo = options.interventionNo;
    }
    if (options.orderNo) {
      this.orderNo = options.orderNo;
    }
    if (options.userType) {
      this.userType = parseInt(options.userType);
    }
    this.loadEvidenceList();
  },
  methods: {
    // 加载介入详情（获取实际状态）
    async loadInterventionStatus() {
      if (!this.interventionNo) return;
      try {
        const res = await this.$get(`/order/intervention/detail/${this.interventionNo}`);
        if (res.code === 200 && res.data) {
          this.interventionStatus = res.data.status != null ? res.data.status : 0;
        }
      } catch (error) {
        console.error('加载介入状态失败:', error);
      }
    },

    // 加载已提交的证据列表
    async loadEvidenceList() {
      if (!this.interventionNo) return;

      try {
        uni.showLoading({ title: '加载中...' });

        // 同时加载介入状态和证据列表
        await this.loadInterventionStatus();

        const res = await this.$get(`/order/intervention/evidence/list/${this.interventionNo}`);

        if (res.code === 200 && res.data) {
          this.evidenceList = res.data;
        }

        uni.hideLoading();
      } catch (error) {
        uni.hideLoading();
        console.error('加载证据列表失败:', error);
      }
    },

    // 格式化时间
    formatTime(dateStr) {
      if (!dateStr) return '';
      try {
        const normalized = String(dateStr).replace('T', ' ').replace(/-/g, '/');
        const date = new Date(normalized);
        if (isNaN(date.getTime())) return dateStr;
        const Y = date.getFullYear();
        const M = String(date.getMonth() + 1).padStart(2, '0');
        const D = String(date.getDate()).padStart(2, '0');
        const h = String(date.getHours()).padStart(2, '0');
        const m = String(date.getMinutes()).padStart(2, '0');
        const s = String(date.getSeconds()).padStart(2, '0');
        return `${Y}-${M}-${D} ${h}:${m}:${s}`;
      } catch (e) {
        return dateStr;
      }
    },

    // 获取提交人类型文本
    getSubmitterText(type) {
      const typeMap = {
        1: '买家提交',
        2: '卖家提交',
        3: '平台提交'
      };
      return typeMap[type] || '未知';
    },

    // 解析图片JSON并拼接完整URL
    parseImages(imagesJson) {
      if (!imagesJson) return [];
      try {
        const images = JSON.parse(imagesJson);
        return images.map(img => imageUtil.getImageUrl(img));
      } catch (e) {
        return [];
      }
    },

    // 预览图片
    previewImage(images, current) {
      uni.previewImage({
        urls: images,
        current: current
      });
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

    // 提交证据
    async submit() {
      if (this.newImages.length === 0) {
        uni.showToast({
          title: '请至少上传一张证据图片',
          icon: 'none'
        });
        return;
      }

      this.submitting = true;

      try {
        // 1. 逐张上传图片到服务器
        const uploadedUrls = [];
        for (let i = 0; i < this.newImages.length; i++) {
          uni.showLoading({
            title: `上传图片(${i + 1}/${this.newImages.length})...`,
            mask: true
          });
          const result = await this.$image.upload(
            '/local-file/upload/dto',
            this.newImages[i],
            { path: 'images/intervention' }
          );
          if (result && result.data && result.data.fileUrl) {
            uploadedUrls.push(result.data.fileUrl);
          } else {
            throw new Error(`第${i + 1}张图片上传失败`);
          }
        }
        uni.hideLoading();

        // 2. 用服务器URL提交证据
        const res = await this.$post('/order/intervention/evidence/submit', {
          interventionNo: this.interventionNo,
          submitterType: this.userType,
          images: JSON.stringify(uploadedUrls),
          description: this.description
        });

        if (res.code === 200) {
          uni.showModal({
            title: '提交成功',
            content: '证据已成功提交，平台将在审核时参考您提供的证据',
            showCancel: false,
            success: () => {
              // 刷新证据列表
              this.loadEvidenceList();
              // 清空表单
              this.newImages = [];
              this.description = '';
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
  overflow-x: hidden;
  min-height: 100vh;
  background-color: #f5f5f5;
  box-sizing: border-box;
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

/* 平台受理提示 */
.platform-notice {
  display: flex;
  align-items: flex-start;
  gap: 12rpx;
  background: linear-gradient(135deg, #409eff, #337ecc);
  border-radius: 16rpx;
  padding: 24rpx 28rpx;
  margin-bottom: 20rpx;

  .notice-text {
    font-size: 26rpx;
    color: #fff;
    line-height: 1.6;
    flex: 1;
  }
}

/* 提示信息 */
.tips-section {
  background: linear-gradient(135deg, #fff5ee 0%, #ffe8d6 100%);
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;
  box-sizing: border-box;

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
  box-sizing: border-box;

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
      border-bottom: 1rpx solid #f5f5f5;

      &:last-child {
        border-bottom: none;
      }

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

        &.status {
          color: #ff6700;
        }
      }
    }
  }
}

/* 已提交证据列表 */
.evidence-list-section {
  margin-bottom: 20rpx;

  .section-title {
    font-size: 28rpx;
    color: #333;
    font-weight: bold;
    margin-bottom: 20rpx;
    padding-left: 10rpx;
  }

  .evidence-list {
    .evidence-item {
      background-color: #fff;
      border-radius: 16rpx;
      padding: 30rpx;
      margin-bottom: 20rpx;

      .evidence-header {
        display: flex;
        justify-content: space-between;
        align-items: center;
        margin-bottom: 20rpx;

        .submitter {
          font-size: 26rpx;
          color: #ff6700;
          font-weight: bold;
        }

        .time {
          font-size: 24rpx;
          color: #999;
        }
      }

      .evidence-images {
        display: flex;
        flex-wrap: wrap;
        gap: 15rpx;
        margin-bottom: 20rpx;

        .evidence-img {
          width: 150rpx;
          height: 150rpx;
          border-radius: 8rpx;
        }
      }

      .evidence-desc {
        font-size: 26rpx;
        color: #666;
        line-height: 1.6;
        padding: 20rpx;
        background-color: #f7f7f7;
        border-radius: 8rpx;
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
    width: 100%;
    box-sizing: border-box;

    .image-item {
      position: relative;
      width: calc((100% - 32rpx) / 3);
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
      width: calc((100% - 32rpx) / 3);
      height: 160rpx;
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
