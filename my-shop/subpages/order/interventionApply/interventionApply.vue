<template>
  <view class="intervention-apply-page">
    <!-- 自定义导航栏 -->
    <view class="custom-navbar">
      <view class="navbar-back" @click="goBack">
        <u-icon name="arrow-left" size="20" color="#333"></u-icon>
      </view>
      <view class="navbar-title">申请平台介入</view>
      <view class="navbar-placeholder"></view>
    </view>

    <view class="page-content">
      <!-- 提示信息 -->
      <view class="tips-section">
        <view class="tips-header">
          <u-icon name="info-circle" size="20" color="#ff9900"></u-icon>
          <text class="tips-title">温馨提示</text>
        </view>
        <view class="tips-content">
          <text>• 平台介入将由客服人员介入处理订单纠纷</text>
          <text>• 请如实填写介入原因，并提供相关证据</text>
          <text>• 平台将在3个工作日内给出判决结果</text>
          <text>• 判决结果将自动执行，无需人工操作</text>
        </view>
      </view>

      <!-- 订单信息 -->
      <view class="order-info-section">
        <view class="section-title">订单信息</view>
        <view class="order-card">
          <view class="info-row">
            <text class="label">订单号</text>
            <text class="value">{{orderNo}}</text>
          </view>
          <view class="info-row">
            <text class="label">订单金额</text>
            <text class="value amount">¥{{orderInfo.paymentAmount}}</text>
          </view>
          <view class="info-row">
            <text class="label">订单状态</text>
            <text class="value status">{{orderInfo.statusText}}</text>
          </view>
        </view>
      </view>

      <!-- 申请人类型 -->
      <view class="form-section">
        <view class="section-title">申请人身份</view>
        <u-radio-group v-model="formData.applicantType">
          <view class="radio-item">
            <u-radio name="1">买家</u-radio>
          </view>
          <view class="radio-item">
            <u-radio name="2">卖家</u-radio>
          </view>
        </u-radio-group>
      </view>

      <!-- 介入原因类型 -->
      <view class="form-section">
        <view class="section-title">介入原因</view>
        <view class="select-row" @click="showReasonTypePicker = true">
          <text class="select-label">选择原因</text>
          <view class="select-value">
            <text v-if="!formData.interventionType" class="placeholder">请选择介入原因</text>
            <text v-else>{{formData.interventionType}}</text>
            <u-icon name="arrow-right" size="16" color="#999"></u-icon>
          </view>
        </view>
      </view>

      <!-- 详细说明 -->
      <view class="form-section">
        <view class="section-title">详细说明</view>
        <textarea
          class="textarea-field"
          v-model="formData.reason"
          placeholder="请详细描述您的问题，以便平台更好地处理"
          maxlength="500"
        ></textarea>
        <view class="char-count">{{formData.reason.length}}/500</view>
      </view>

      <!-- 上传证据 -->
      <view class="form-section">
        <view class="section-title">
          <text>上传证据</text>
          <text class="required">*</text>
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
        <view class="upload-tip">
          请上传聊天记录截图、商品照片等相关证据
        </view>
      </view>

      <!-- 证据说明 -->
      <view class="form-section">
        <view class="section-title">证据说明</view>
        <textarea
          class="textarea-field"
          v-model="formData.evidenceDesc"
          placeholder="请说明您上传的证据内容"
          maxlength="300"
        ></textarea>
        <view class="char-count">{{formData.evidenceDesc.length}}/300</view>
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

    <!-- 介入原因选择器 -->
    <u-picker
      v-model="showReasonTypePicker"
      :columns="reasonTypeColumns"
      @confirm="onReasonTypeConfirm"
      @cancel="showReasonTypePicker = false"
    ></u-picker>
  </view>
</template>

<script>
export default {
  data() {
    return {
      orderNo: '',
      orderInfo: {
        paymentAmount: 0,
        statusText: ''
      },
      formData: {
        applicantType: '1', // 1-买家, 2-卖家
        interventionType: '',
        reason: '',
        evidenceDesc: ''
      },
      evidenceImages: [],
      submitting: false,
      showReasonTypePicker: false,
      reasonTypes: [
        '卖家拒绝退款',
        '卖家未按时发货',
        '卖家发错货',
        '商品质量问题',
        '商品与描述不符',
        '卖家态度恶劣',
        '买家恶意退款',
        '买家无理由拒收',
        '其他原因'
      ]
    };
  },
  computed: {
    reasonTypeColumns() {
      return [this.reasonTypes];
    }
  },
  onLoad(options) {
    if (options.orderNo) {
      this.orderNo = options.orderNo;
      this.loadOrderInfo();
    }
  },
  methods: {
    goBack() {
      uni.navigateBack();
    },

    // 加载订单信息 - 生产级真实API调用
    async loadOrderInfo() {
      try {
        uni.showLoading({ title: '加载中...' });

        // 调用真实API获取订单详情
        // 后端无 GET /order/{id}；订单详情接口为 GET /order/detail?orderNo=…（orderNo 为 query 参数）
        const res = await this.$get('/order/detail', { orderNo: this.orderNo });

        if (res.code === 200 && res.data) {
          const order = res.data;

          this.orderInfo = {
            paymentAmount: order.totalAmount || 0,
            statusText: this.getStatusText(order.orderStatus)
          };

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

    // 将后端订单状态码转换为文本 (完整17态: 0-16)
    getStatusText(statusCode) {
      const statusMap = {
        0: '待付款',
        1: '待发货',
        2: '待收货',
        3: '已完成',
        4: '已取消',
        5: '退款申请中',
        6: '退款中',
        7: '已退款',
        8: '退货申请中',
        9: '退货中',
        10: '退货退款中',
        11: '退货完成',
        12: '平台介入中',
        13: '平台判决中',
        14: '平台判决完成',
        15: '交易关闭',
        16: '超时取消'
      };
      return statusMap[statusCode] || '未知';
    },

    // 介入原因确认
    onReasonTypeConfirm(e) {
      const index = e.indexs[0];
      this.formData.interventionType = this.reasonTypes[index];
      this.showReasonTypePicker = false;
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

    // 提交申请
    async submit() {
      // 验证
      if (!this.formData.interventionType) {
        uni.showToast({
          title: '请选择介入原因',
          icon: 'none'
        });
        return;
      }

      if (!this.formData.reason.trim()) {
        uni.showToast({
          title: '请填写详细说明',
          icon: 'none'
        });
        return;
      }

      if (this.evidenceImages.length === 0) {
        uni.showToast({
          title: '请至少上传一张证据图片',
          icon: 'none'
        });
        return;
      }

      this.submitting = true;

      try {
        // 图片转JSON字符串（临时路径，生产环境可能需要先上传到CDN）
        const evidenceImagesJson = JSON.stringify(this.evidenceImages);

        // 调用真实API申请平台介入
        const res = await this.$post('/order/intervention/apply', {
          orderNo: this.orderNo,
          applicantType: parseInt(this.formData.applicantType),
          interventionType: this.formData.interventionType,
          reason: this.formData.reason,
          evidenceImages: evidenceImagesJson,
          evidenceDesc: this.formData.evidenceDesc
        });

        if (res.code === 200) {
          const { interventionNo, estimatedHandleTime } = res.data;

          // 显示成功提示
          uni.showModal({
            title: '申请成功',
            content: `介入编号: ${interventionNo}\n预计处理时间: ${estimatedHandleTime}`,
            showCancel: false,
            success: () => {
              uni.navigateBack();
            }
          });
        } else {
          throw new Error(res.message || '申请失败');
        }

      } catch (error) {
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
.intervention-apply-page {
  width: 100%;
  min-height: 100vh;
  background-color: #f5f5f5;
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

  .navbar-back,
  .navbar-placeholder {
    width: 60rpx;
  }

  .navbar-title {
    font-size: 32rpx;
    font-weight: bold;
    color: #333;
  }
}

/* 页面内容 */
.page-content {
  padding: 20rpx;
  padding-bottom: 160rpx;
}
.tips-section {
  background: linear-gradient(135deg, #fff7e6 0%, #ffe7ba 100%);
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
      color: #ff9900;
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

    .info-row {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 20rpx 0;
      border-bottom: 1rpx solid #f5f5f5;

      &:last-child {
        border-bottom: none;
      }

      .label {
        font-size: 28rpx;
        color: #666;
      }

      .value {
        font-size: 28rpx;
        color: #333;

        &.amount {
          color: #ff5500;
          font-weight: bold;
        }

        &.status {
          color: #ff6700;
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

    .required {
      color: #f56c6c;
      margin-left: 5rpx;
    }
  }

  .radio-item {
    margin-bottom: 20rpx;

    &:last-child {
      margin-bottom: 0;
    }
  }

  .select-row {
    display: flex;
    align-items: center;
    justify-content: space-between;

    .select-label {
      font-size: 28rpx;
      color: #333;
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

  .upload-tip {
    margin-top: 20rpx;
    font-size: 24rpx;
    color: #999;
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
