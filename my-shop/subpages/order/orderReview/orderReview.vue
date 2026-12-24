<template>
  <view class="order-review-page">
    <!-- 自定义导航栏 -->
    <view class="custom-navbar">
      <view class="navbar-back" @click="goBack">
        <u-icon name="arrow-left" size="20" color="#333"></u-icon>
      </view>
      <view class="navbar-title">评价订单</view>
      <view class="navbar-placeholder"></view>
    </view>

    <view class="page-content">
      <!-- 商品信息 -->
      <view class="product-section">
        <view class="product-card">
          <image class="product-img" :src="productImage" mode="aspectFill"></image>
          <view class="product-info">
            <text class="product-name">{{productName}}</text>
            <text class="product-spec">{{productSpec || '默认规格'}}</text>
          </view>
        </view>
      </view>

      <!-- 评分区域 -->
      <view class="rating-section">
        <!-- 综合评分 -->
        <view class="rating-item main-rating">
          <text class="rating-label">综合评分</text>
          <view class="rating-stars">
            <view
              v-for="i in 5"
              :key="i"
              class="star-item"
              @click="setRating('rating', i)"
            >
              <u-icon
                :name="i <= formData.rating ? 'star-fill' : 'star'"
                size="32"
                :color="i <= formData.rating ? '#ffc107' : '#ddd'"
              ></u-icon>
            </view>
          </view>
          <text class="rating-text">{{getRatingText(formData.rating)}}</text>
        </view>

        <!-- 细分评分 -->
        <view class="sub-ratings">
          <view class="rating-item">
            <text class="rating-label">商品质量</text>
            <view class="rating-stars small">
              <view
                v-for="i in 5"
                :key="i"
                class="star-item"
                @click="setRating('ratingQuality', i)"
              >
                <u-icon
                  :name="i <= formData.ratingQuality ? 'star-fill' : 'star'"
                  size="24"
                  :color="i <= formData.ratingQuality ? '#ffc107' : '#ddd'"
                ></u-icon>
              </view>
            </view>
          </view>

          <view class="rating-item">
            <text class="rating-label">卖家服务</text>
            <view class="rating-stars small">
              <view
                v-for="i in 5"
                :key="i"
                class="star-item"
                @click="setRating('ratingService', i)"
              >
                <u-icon
                  :name="i <= formData.ratingService ? 'star-fill' : 'star'"
                  size="24"
                  :color="i <= formData.ratingService ? '#ffc107' : '#ddd'"
                ></u-icon>
              </view>
            </view>
          </view>

          <view class="rating-item">
            <text class="rating-label">物流速度</text>
            <view class="rating-stars small">
              <view
                v-for="i in 5"
                :key="i"
                class="star-item"
                @click="setRating('ratingLogistics', i)"
              >
                <u-icon
                  :name="i <= formData.ratingLogistics ? 'star-fill' : 'star'"
                  size="24"
                  :color="i <= formData.ratingLogistics ? '#ffc107' : '#ddd'"
                ></u-icon>
              </view>
            </view>
          </view>
        </view>
      </view>

      <!-- 评价内容 -->
      <view class="content-section">
        <view class="section-title">评价内容</view>
        <textarea
          class="textarea-field"
          v-model="formData.content"
          placeholder="请分享您的购物体验，帮助其他买家做出更好的选择~"
          maxlength="500"
        ></textarea>
        <view class="char-count">{{formData.content.length}}/500</view>
      </view>

      <!-- 上传图片 -->
      <view class="upload-section">
        <view class="section-title">
          <text>上传图片</text>
          <text class="optional">(可选)</text>
        </view>
        <view class="upload-area">
          <view
            class="image-item"
            v-for="(image, index) in formData.images"
            :key="index"
          >
            <image class="image-preview" :src="image" mode="aspectFill"></image>
            <view class="image-delete" @click="deleteImage(index)">
              <u-icon name="close" size="16" color="#fff"></u-icon>
            </view>
          </view>
          <view
            class="upload-btn"
            v-if="formData.images.length < 9"
            @click="chooseImage"
          >
            <u-icon name="plus" size="40" color="#999"></u-icon>
            <text class="upload-text">{{formData.images.length}}/9</text>
          </view>
        </view>
      </view>

      <!-- 匿名评价 -->
      <view class="anonymous-section">
        <view class="anonymous-row" @click="toggleAnonymous">
          <text class="anonymous-label">匿名评价</text>
          <view class="anonymous-switch">
            <u-switch
              v-model="formData.isAnonymous"
              size="20"
              active-color="#ff6700"
            ></u-switch>
          </view>
        </view>
        <text class="anonymous-tip">开启后，您的昵称和头像将不会显示</text>
      </view>

      <!-- 快捷标签 -->
      <view class="tags-section">
        <view class="section-title">快捷评价</view>
        <view class="tags-list">
          <view
            class="tag-item"
            :class="{ active: selectedTags.includes(tag) }"
            v-for="(tag, index) in quickTags"
            :key="index"
            @click="toggleTag(tag)"
          >
            {{tag}}
          </view>
        </view>
      </view>
    </view>

    <!-- 底部按钮 -->
    <view class="footer-toolbar">
      <button class="btn-submit" @click="submitReview" :disabled="submitting">
        <text v-if="!submitting">提交评价</text>
        <text v-else>提交中...</text>
      </button>
      <view class="safe-area-inset-bottom"></view>
    </view>
  </view>
</template>

<script>
import { submitReview } from '@/api/order.js';

export default {
  data() {
    return {
      orderNo: '',
      productId: null,
      productName: '',
      productImage: '',
      productSpec: '',
      formData: {
        rating: 5,
        ratingQuality: 5,
        ratingService: 5,
        ratingLogistics: 5,
        content: '',
        images: [],
        isAnonymous: false
      },
      selectedTags: [],
      quickTags: [
        '质量很好',
        '物流很快',
        '卖家服务好',
        '性价比高',
        '包装精美',
        '做工精细',
        '材质舒适',
        '尺寸合适',
        '颜色好看',
        '推荐购买'
      ],
      submitting: false
    };
  },
  onLoad(options) {
    if (options.orderNo) {
      this.orderNo = options.orderNo;
    }
    if (options.productId) {
      this.productId = parseInt(options.productId);
    }
    if (options.productName) {
      this.productName = decodeURIComponent(options.productName);
    }
    if (options.productImage) {
      this.productImage = decodeURIComponent(options.productImage);
    }
    if (options.productSpec) {
      this.productSpec = decodeURIComponent(options.productSpec);
    }
  },
  methods: {
    goBack() {
      uni.navigateBack();
    },

    // 设置评分
    setRating(field, value) {
      this.formData[field] = value;
    },

    // 获取评分文字
    getRatingText(rating) {
      const textMap = {
        1: '非常差',
        2: '较差',
        3: '一般',
        4: '满意',
        5: '非常满意'
      };
      return textMap[rating] || '';
    },

    // 切换标签
    toggleTag(tag) {
      const index = this.selectedTags.indexOf(tag);
      if (index > -1) {
        this.selectedTags.splice(index, 1);
      } else {
        this.selectedTags.push(tag);
      }
      // 将选中的标签追加到评价内容
      this.updateContentWithTags();
    },

    // 更新内容
    updateContentWithTags() {
      // 可选：自动将标签添加到内容末尾
      // 这里只是记录选中的标签，提交时一起处理
    },

    // 选择图片
    chooseImage() {
      const remainCount = 9 - this.formData.images.length;
      uni.chooseImage({
        count: remainCount,
        sizeType: ['compressed'],
        sourceType: ['album', 'camera'],
        success: (res) => {
          this.formData.images = this.formData.images.concat(res.tempFilePaths);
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
            this.formData.images.splice(index, 1);
          }
        }
      });
    },

    // 切换匿名
    toggleAnonymous() {
      this.formData.isAnonymous = !this.formData.isAnonymous;
    },

    // 提交评价
    async submitReview() {
      if (!this.formData.content && this.selectedTags.length === 0) {
        uni.showToast({
          title: '请填写评价内容或选择快捷标签',
          icon: 'none'
        });
        return;
      }

      this.submitting = true;

      try {
        // 组合评价内容
        let content = this.formData.content;
        if (this.selectedTags.length > 0) {
          const tagStr = this.selectedTags.join('，');
          content = content ? `${content}\n标签：${tagStr}` : tagStr;
        }

        const params = {
          orderNo: this.orderNo,
          productId: this.productId,
          rating: this.formData.rating,
          ratingQuality: this.formData.ratingQuality,
          ratingService: this.formData.ratingService,
          ratingLogistics: this.formData.ratingLogistics,
          content: content,
          images: this.formData.images.length > 0 ? JSON.stringify(this.formData.images) : null,
          isAnonymous: this.formData.isAnonymous
        };

        const res = await submitReview(params);

        if (res.code === 200) {
          uni.showModal({
            title: '评价成功',
            content: '感谢您的评价！',
            showCancel: false,
            success: () => {
              // 返回上一页并刷新
              const pages = getCurrentPages();
              if (pages.length >= 2) {
                const prevPage = pages[pages.length - 2];
                if (prevPage && prevPage.$vm && prevPage.$vm.loadOrderDetail) {
                  prevPage.$vm.loadOrderDetail();
                }
              }
              uni.navigateBack();
            }
          });
        } else {
          throw new Error(res.message || '提交失败');
        }

      } catch (error) {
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
.order-review-page {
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
  padding-bottom: 200rpx;
}

/* 商品信息 */
.product-section {
  margin-bottom: 20rpx;

  .product-card {
    background-color: #fff;
    border-radius: 16rpx;
    padding: 30rpx;
    display: flex;
    gap: 20rpx;

    .product-img {
      width: 120rpx;
      height: 120rpx;
      border-radius: 8rpx;
      flex-shrink: 0;
    }

    .product-info {
      flex: 1;
      display: flex;
      flex-direction: column;
      justify-content: center;
      gap: 10rpx;

      .product-name {
        font-size: 28rpx;
        color: #333;
        display: -webkit-box;
        -webkit-box-orient: vertical;
        -webkit-line-clamp: 2;
        overflow: hidden;
      }

      .product-spec {
        font-size: 24rpx;
        color: #999;
      }
    }
  }
}

/* 评分区域 */
.rating-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;

  .main-rating {
    padding-bottom: 30rpx;
    border-bottom: 1rpx solid #f5f5f5;
    margin-bottom: 20rpx;
  }

  .rating-item {
    display: flex;
    align-items: center;
    gap: 20rpx;
    margin-bottom: 20rpx;

    &:last-child {
      margin-bottom: 0;
    }

    .rating-label {
      font-size: 28rpx;
      color: #333;
      width: 140rpx;
    }

    .rating-stars {
      display: flex;
      gap: 10rpx;

      &.small {
        gap: 8rpx;
      }

      .star-item {
        padding: 5rpx;
      }
    }

    .rating-text {
      font-size: 26rpx;
      color: #ffc107;
      font-weight: bold;
    }
  }

  .sub-ratings {
    .rating-item {
      margin-bottom: 15rpx;
    }
  }
}

/* 评价内容 */
.content-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;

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
  }

  .char-count {
    text-align: right;
    font-size: 24rpx;
    color: #999;
    margin-top: 10rpx;
  }
}

/* 上传区域 */
.upload-section {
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
      font-weight: normal;
      color: #999;
      margin-left: 10rpx;
    }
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

/* 匿名评价 */
.anonymous-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;

  .anonymous-row {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 10rpx;

    .anonymous-label {
      font-size: 28rpx;
      color: #333;
    }
  }

  .anonymous-tip {
    font-size: 24rpx;
    color: #999;
  }
}

/* 快捷标签 */
.tags-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;

  .section-title {
    font-size: 28rpx;
    color: #333;
    font-weight: bold;
    margin-bottom: 20rpx;
  }

  .tags-list {
    display: flex;
    flex-wrap: wrap;
    gap: 15rpx;

    .tag-item {
      padding: 15rpx 25rpx;
      background-color: #f5f5f5;
      border-radius: 30rpx;
      font-size: 24rpx;
      color: #666;
      border: 1rpx solid transparent;

      &.active {
        background-color: #fff5ee;
        color: #ff6700;
        border-color: #ff6700;
      }
    }
  }
}

/* 底部按钮 */
.footer-toolbar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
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
