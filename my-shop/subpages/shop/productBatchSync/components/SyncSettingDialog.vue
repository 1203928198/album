<template>
  <u-popup v-model="show" mode="bottom" closeable border-radius="20">
    <view class="sync-setting-dialog">
      <view class="dialog-header">
        <text class="header-title">同步设置</text>
      </view>

      <scroll-view class="dialog-content" scroll-y>
        <!-- 加价策略 -->
        <view class="setting-section">
          <view class="section-title">
            <u-icon name="shopping-cart" size="20" color="#1989fa"></u-icon>
            <text>加价策略</text>
          </view>

          <u-radio-group v-model="formData.priceStrategyType">
            <view class="radio-item">
              <u-radio name="percent">百分比加价</u-radio>
            </view>
            <view class="radio-item">
              <u-radio name="fixed">固定金额加价</u-radio>
            </view>
          </u-radio-group>

          <!-- 百分比输入 -->
          <view class="input-row" v-if="formData.priceStrategyType === 'percent'">
            <text class="input-label">加价比例</text>
            <view class="input-wrapper">
              <input
                class="input-field"
                type="number"
                v-model="formData.percentValue"
                placeholder="请输入"
              />
              <text class="input-unit">%</text>
            </view>
          </view>

          <!-- 固定金额输入 -->
          <view class="input-row" v-if="formData.priceStrategyType === 'fixed'">
            <text class="input-label">加价金额</text>
            <view class="input-wrapper">
              <text class="input-unit">¥</text>
              <input
                class="input-field"
                type="digit"
                v-model="formData.fixedValue"
                placeholder="请输入"
              />
            </view>
          </view>

          <view class="strategy-example">
            <text class="example-label">示例：</text>
            <text class="example-text">原价¥100，{{exampleText}}</text>
          </view>
        </view>

        <!-- 商品分类 -->
        <view class="setting-section">
          <view class="section-title">
            <u-icon name="list" size="20" color="#1989fa"></u-icon>
            <text>商品分类</text>
          </view>

          <view class="select-row" @click="selectCategory">
            <text class="select-label">选择分类</text>
            <view class="select-value">
              <text v-if="!selectedCategory" class="placeholder">请选择商品分类</text>
              <text v-else>{{selectedCategory.name}}</text>
              <u-icon name="arrow-right" size="16" color="#999"></u-icon>
            </view>
          </view>
        </view>

        <!-- 库存设置 -->
        <view class="setting-section">
          <view class="section-title">
            <u-icon name="order" size="20" color="#1989fa"></u-icon>
            <text>库存设置</text>
          </view>

          <view class="input-row">
            <text class="input-label">默认库存</text>
            <view class="input-wrapper">
              <input
                class="input-field"
                type="number"
                v-model="formData.defaultStock"
                placeholder="请输入"
              />
              <text class="input-unit">件</text>
            </view>
          </view>

          <view class="tip-text">
            <u-icon name="info-circle" size="14" color="#ff9900"></u-icon>
            <text>同步后商品的初始库存数量</text>
          </view>
        </view>

        <!-- 其他设置 -->
        <view class="setting-section">
          <view class="section-title">
            <u-icon name="setting" size="20" color="#1989fa"></u-icon>
            <text>其他设置</text>
          </view>

          <view class="switch-row">
            <text class="switch-label">自动上架</text>
            <u-switch v-model="formData.autoPublish" activeColor="#1989fa"></u-switch>
          </view>

          <view class="switch-row">
            <text class="switch-label">下载商品图片</text>
            <u-switch v-model="formData.downloadImages" activeColor="#1989fa"></u-switch>
          </view>

          <view class="tip-text">
            <u-icon name="info-circle" size="14" color="#ff9900"></u-icon>
            <text>下载图片到本地，避免原图片失效</text>
          </view>
        </view>
      </scroll-view>

      <view class="dialog-footer">
        <button class="btn btn-cancel" @click="cancel">取消</button>
        <button class="btn btn-confirm" @click="confirm">确定</button>
      </view>

      <view class="safe-area-inset-bottom"></view>
    </view>

    <!-- 分类选择器 -->
    <u-picker
      v-model="showCategoryPicker"
      :columns="categoryColumns"
      @confirm="onCategoryConfirm"
      @cancel="showCategoryPicker = false"
    ></u-picker>
  </u-popup>
</template>

<script>
export default {
  data() {
    return {
      show: false,
      showCategoryPicker: false,
      formData: {
        priceStrategyType: 'percent', // percent 或 fixed
        percentValue: '20',
        fixedValue: '10',
        categoryId: null,
        defaultStock: 999,
        autoPublish: true,
        downloadImages: true
      },
      selectedCategory: null,
      categories: [
        { id: 1, name: '服装鞋包' },
        { id: 2, name: '数码家电' },
        { id: 3, name: '食品饮料' },
        { id: 4, name: '美妆个护' },
        { id: 5, name: '母婴用品' },
        { id: 6, name: '家居日用' },
        { id: 7, name: '运动户外' },
        { id: 8, name: '其他' }
      ]
    };
  },
  computed: {
    categoryColumns() {
      return [this.categories.map(c => c.name)];
    },
    exampleText() {
      if (this.formData.priceStrategyType === 'percent') {
        const percent = parseFloat(this.formData.percentValue) || 0;
        const result = 100 * (1 + percent / 100);
        return `加价${percent}% = ¥${result.toFixed(2)}`;
      } else {
        const fixed = parseFloat(this.formData.fixedValue) || 0;
        const result = 100 + fixed;
        return `加价¥${fixed} = ¥${result.toFixed(2)}`;
      }
    },
    priceStrategy() {
      if (this.formData.priceStrategyType === 'percent') {
        return `percent_${this.formData.percentValue}`;
      } else {
        return `fixed_${this.formData.fixedValue}`;
      }
    }
  },
  methods: {
    open(settings) {
      // 如果传入了settings，则使用传入的值
      if (settings) {
        // 解析priceStrategy
        if (settings.priceStrategy) {
          if (settings.priceStrategy.startsWith('percent_')) {
            this.formData.priceStrategyType = 'percent';
            this.formData.percentValue = settings.priceStrategy.substring(8);
          } else if (settings.priceStrategy.startsWith('fixed_')) {
            this.formData.priceStrategyType = 'fixed';
            this.formData.fixedValue = settings.priceStrategy.substring(6);
          }
        }

        if (settings.categoryId !== undefined) {
          this.formData.categoryId = settings.categoryId;
          this.selectedCategory = this.categories.find(c => c.id === settings.categoryId);
        }

        if (settings.defaultStock !== undefined) {
          this.formData.defaultStock = settings.defaultStock;
        }
      }

      this.show = true;
    },

    close() {
      this.show = false;
    },

    selectCategory() {
      this.showCategoryPicker = true;
    },

    onCategoryConfirm(e) {
      const index = e.indexs[0];
      this.selectedCategory = this.categories[index];
      this.formData.categoryId = this.selectedCategory.id;
      this.showCategoryPicker = false;
    },

    cancel() {
      this.close();
    },

    confirm() {
      // 验证
      if (this.formData.priceStrategyType === 'percent') {
        const percent = parseFloat(this.formData.percentValue);
        if (isNaN(percent) || percent < 0) {
          uni.showToast({
            title: '请输入有效的加价比例',
            icon: 'none'
          });
          return;
        }
      } else {
        const fixed = parseFloat(this.formData.fixedValue);
        if (isNaN(fixed) || fixed < 0) {
          uni.showToast({
            title: '请输入有效的加价金额',
            icon: 'none'
          });
          return;
        }
      }

      const stock = parseInt(this.formData.defaultStock);
      if (isNaN(stock) || stock < 0) {
        uni.showToast({
          title: '请输入有效的库存数量',
          icon: 'none'
        });
        return;
      }

      // 返回设置数据
      const settings = {
        priceStrategy: this.priceStrategy,
        categoryId: this.formData.categoryId,
        defaultStock: stock,
        autoPublish: this.formData.autoPublish,
        downloadImages: this.formData.downloadImages
      };

      this.$emit('confirm', settings);
      this.close();
    }
  }
};
</script>

<style scoped lang="scss">
.sync-setting-dialog {
  background-color: #fff;
  border-radius: 20rpx 20rpx 0 0;
  max-height: 80vh;
  display: flex;
  flex-direction: column;
}

.dialog-header {
  padding: 30rpx;
  border-bottom: 1rpx solid #f5f5f5;

  .header-title {
    font-size: 32rpx;
    font-weight: bold;
    color: #333;
  }
}

.dialog-content {
  flex: 1;
  padding: 30rpx;
}

.setting-section {
  margin-bottom: 40rpx;

  .section-title {
    display: flex;
    align-items: center;
    gap: 10rpx;
    margin-bottom: 20rpx;

    text {
      font-size: 30rpx;
      font-weight: bold;
      color: #333;
    }
  }

  .radio-item {
    margin-bottom: 20rpx;
  }

  .input-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 20rpx 0;
    border-bottom: 1rpx solid #f5f5f5;

    .input-label {
      font-size: 28rpx;
      color: #333;
    }

    .input-wrapper {
      display: flex;
      align-items: center;
      gap: 10rpx;

      .input-field {
        width: 200rpx;
        text-align: right;
        font-size: 28rpx;
      }

      .input-unit {
        font-size: 28rpx;
        color: #666;
      }
    }
  }

  .strategy-example {
    margin-top: 20rpx;
    padding: 20rpx;
    background-color: #f7f9fc;
    border-radius: 8rpx;

    .example-label {
      font-size: 24rpx;
      color: #1989fa;
      font-weight: bold;
    }

    .example-text {
      font-size: 24rpx;
      color: #666;
      margin-left: 10rpx;
    }
  }

  .select-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 20rpx 0;
    border-bottom: 1rpx solid #f5f5f5;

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

  .switch-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 20rpx 0;
    border-bottom: 1rpx solid #f5f5f5;

    .switch-label {
      font-size: 28rpx;
      color: #333;
    }
  }

  .tip-text {
    display: flex;
    align-items: center;
    gap: 10rpx;
    margin-top: 20rpx;
    padding: 15rpx 20rpx;
    background-color: #fff7e6;
    border-radius: 8rpx;

    text {
      font-size: 24rpx;
      color: #ff9900;
    }
  }
}

.dialog-footer {
  display: flex;
  gap: 20rpx;
  padding: 30rpx;
  border-top: 1rpx solid #f5f5f5;

  .btn {
    flex: 1;
    height: 80rpx;
    line-height: 80rpx;
    border-radius: 40rpx;
    font-size: 28rpx;
    border: none;

    &.btn-cancel {
      background-color: #f5f5f5;
      color: #666;
    }

    &.btn-confirm {
      background-color: #1989fa;
      color: #fff;
    }
  }

  .btn::after {
    border: none;
  }
}

.safe-area-inset-bottom {
  height: env(safe-area-inset-bottom);
}
</style>
