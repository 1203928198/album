<!--
  ⚠️ 此页面已作废，请勿使用
  功能已迁移到 /subpages/order/others/returnShipping.vue
  @deprecated 2026-02-11
-->
<template>
  <view class="return-goods-container">
    <view class="header">
      <text class="title">填写退货物流</text>
    </view>

    <!-- 收件人信息（卖家退货地址）-->
    <view class="address-card" v-if="sellerAddress">
      <view class="address-info">
        <text class="receiver">{{ sellerAddress.name }} {{ sellerAddress.phone }}</text>
        <text class="address-detail">{{ sellerAddress.fullAddress }}</text>
      </view>
      <text class="copy-btn" @click="copyAddress">复制</text>
    </view>
    <view class="address-card loading-card" v-else>
      <text class="loading-text">加载卖家地址中...</text>
    </view>

    <view class="form-item">
      <text class="label">快递单号</text>
      <input class="input" type="text" placeholder="请输入已寄出的快递单号" v-model="expressNumber"/>
    </view>

    <view class="form-item">
      <text class="label">快递公司</text>
      <view class="select-container" @click="openCompanySelect">
        <text class="select-text" :class="{ 'has-value': selectedCompany }">{{ selectedCompany || '请选择' }}</text>
        <text class="arrow">></text>
      </view>
    </view>

    <view class="form-item">
      <text class="label">备注</text>
      <input class="input" type="text" placeholder="可选填写备注信息" v-model="remark"/>
    </view>

    <view class="button-group">
      <button class="btn-secondary" @click="goBack">返回</button>
      <button class="btn-primary" :disabled="submitting" @click="submit">
        {{ submitting ? '提交中...' : '提交' }}
      </button>
    </view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      refundNo: '',
      expressNumber: '',
      selectedCompany: '',
      remark: '',
      submitting: false,
      sellerAddress: null,
      expressList: ['顺丰速运', '中通快递', '申通快递', '圆通快递', '韵达快递', '百世快递', '邮政快递', '京东物流', '德邦快递', 'EMS']
    };
  },
  onLoad(options) {
    if (options.refundNo) {
      this.refundNo = options.refundNo;
      this.loadSellerAddress();
    } else {
      uni.showToast({
        title: '参数错误',
        icon: 'none'
      });
      setTimeout(() => {
        uni.navigateBack();
      }, 1500);
    }
  },
  methods: {
    async loadSellerAddress() {
      try {
        const res = await this.$get(`/order/return/address/${this.refundNo}`);
        if (res.code === 200 && res.data) {
          this.sellerAddress = res.data;
        } else {
          uni.showToast({
            title: res.msg || '获取地址失败',
            icon: 'none'
          });
        }
      } catch (error) {
        console.error('加载卖家地址失败:', error);
        uni.showToast({
          title: '加载地址失败',
          icon: 'none'
        });
      }
    },
    copyAddress() {
      if (!this.sellerAddress) {
        uni.showToast({
          title: '地址信息不完整',
          icon: 'none'
        });
        return;
      }
      const address = `${this.sellerAddress.name} ${this.sellerAddress.phone} ${this.sellerAddress.fullAddress}`;
      uni.setClipboardData({
        data: address,
        success: () => {
          uni.showToast({
            title: '地址已复制',
            icon: 'success'
          });
        }
      });
    },
    openCompanySelect() {
      uni.showActionSheet({
        itemList: this.expressList,
        success: (res) => {
          this.selectedCompany = this.expressList[res.tapIndex];
        }
      });
    },
    goBack() {
      uni.navigateBack();
    },
    async submit() {
      if (!this.expressNumber.trim()) {
        uni.showToast({
          title: '请输入快递单号',
          icon: 'none'
        });
        return;
      }

      if (!this.selectedCompany) {
        uni.showToast({
          title: '请选择快递公司',
          icon: 'none'
        });
        return;
      }

      this.submitting = true;

      try {
        const res = await this.$post('/order/return/shipping', {
          refundNo: this.refundNo,
          expressCompany: this.selectedCompany,
          expressNo: this.expressNumber.trim(),
          remark: this.remark
        });

        if (res.code === 200) {
          uni.showToast({
            title: '提交成功',
            icon: 'success'
          });

          setTimeout(() => {
            // 跳转到退货详情页
            uni.redirectTo({
              url: `/subpages/order/refundDetail/refundDetail?refundNo=${this.refundNo}`
            });
          }, 1500);
        } else {
          uni.showToast({
            title: res.msg || '提交失败',
            icon: 'none'
          });
        }
      } catch (error) {
        console.error('提交物流失败:', error);
        uni.showToast({
          title: '提交失败',
          icon: 'none'
        });
      } finally {
        this.submitting = false;
      }
    }
  }
};
</script>

<style lang="scss" scoped>
.return-goods-container {
  padding: 20px;
  background-color: #f5f5f5;
  min-height: 100vh;
}

.header {
  display: flex;
  justify-content: center;
  align-items: center;
  margin-bottom: 30px;
}

.title {
  font-size: 20px;
  font-weight: bold;
  color: #333;
}

.address-card {
  background-color: #fff;
  border-radius: 8px;
  padding: 15px;
  margin-bottom: 20px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.1);
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.loading-card {
  justify-content: center;
}

.loading-text {
  font-size: 14px;
  color: #999;
}

.address-info {
  flex: 1;

  .receiver {
    display: block;
    font-size: 16px;
    font-weight: bold;
    margin-bottom: 5px;
  }

  .address-detail {
    font-size: 14px;
    color: #666;
  }
}

.copy-btn {
  font-size: 14px;
  color: #3576f5;
  margin-left: 10px;
}

.form-item {
  background-color: #fff;
  border-radius: 8px;
  padding: 15px;
  margin-bottom: 20px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.1);

  .label {
    display: block;
    font-size: 14px;
    color: #333;
    margin-bottom: 10px;
  }

  .input {
    width: 100%;
    height: 40px;
    border: 1px solid #e0e0e0;
    border-radius: 4px;
    padding: 0 10px;
    box-sizing: border-box;
  }

  .select-container {
    display: flex;
    justify-content: space-between;
    align-items: center;
    height: 40px;
    border: 1px solid #e0e0e0;
    border-radius: 4px;
    padding: 0 10px;
    box-sizing: border-box;
  }

  .select-text {
    font-size: 14px;
    color: #999;
  }

  .select-text.has-value {
    color: #333;
  }

  .arrow {
    font-size: 16px;
    color: #999;
  }
}

.button-group {
  display: flex;
  justify-content: space-between;
  margin-top: 30px;

  .btn-secondary,
  .btn-primary {
    width: 45%;
    height: 45px;
    border-radius: 22.5px;
    font-size: 16px;
    line-height: 45px;
    text-align: center;
  }

  .btn-secondary {
    background-color: #fff;
    color: #333;
    border: 1px solid #e0e0e0;
  }

  .btn-primary {
    background-color: #ffbe00;
    color: #333;
    border: none;
    font-weight: bold;
  }

  .btn-primary[disabled] {
    background-color: #ccc;
    color: #666;
  }
}
</style>
