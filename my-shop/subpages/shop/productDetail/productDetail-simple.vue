<template>
  <view class="simple-page">
    <view class="test-section">
      <text class="title">简化版商品详情页 - 调试用</text>
      <text class="subtitle">用于测试按钮点击是否有效</text>
    </view>

    <!-- 测试按钮组 -->
    <view class="button-group">
      <button class="test-btn" type="primary" @click="handleTest1">
        测试按钮1：简单Toast
      </button>

      <button class="test-btn" type="warn" @click="handleTest2">
        测试按钮2：打开规格对话框
      </button>

      <button class="test-btn" type="default" @click="handleTest3">
        测试按钮3：地址选择
      </button>
    </view>

    <!-- 信息显示区 -->
    <view class="info-section">
      <text class="info-title">组件状态检查：</text>
      <text class="info-item">SelectSpecDialog组件: {{ hasDialog ? '✅ 已加载' : '❌ 未加载' }}</text>
      <text class="info-item">商品数据: {{ hasGoodsData ? '✅ 存在' : '❌ 缺失' }}</text>
      <text class="info-item">点击次数: {{ clickCount }}</text>
    </view>

    <!-- 极简的规格选择对话框 -->
    <SelectSpecDialog
      ref="selectSpecDialog"
      :current-product.sync="goodsData"
      @add-to-cart="handleAddToCartSuccess"
    />
  </view>
</template>

<script>
import SelectSpecDialog from "../../../components/SelectSpecDialog/SelectSpecDialog.vue";

export default {
  components: {
    SelectSpecDialog
  },
  data() {
    return {
      clickCount: 0,
      goodsData: {
        id: "test-001",
        name: "测试商品",
        price: 99,
        selectedColor: null,
        selectedSize: null,
        specDetailList: JSON.stringify([
          { specValue: "黑色", subSpecValue: "M", price: 99, stock: 10, image: [] },
          { specValue: "黑色", subSpecValue: "L", price: 99, stock: 5, image: [] },
          { specValue: "白色", subSpecValue: "M", price: 99, stock: 8, image: [] }
        ])
      }
    };
  },
  computed: {
    hasDialog() {
      return !!this.$refs.selectSpecDialog;
    },
    hasGoodsData() {
      return !!this.goodsData && !!this.goodsData.id;
    }
  },
  methods: {
    handleTest1() {
      this.clickCount++;
      console.log('=== [简化页面] 测试按钮1被点击，次数:', this.clickCount);
      uni.showToast({
        title: `点击成功! 第${this.clickCount}次`,
        icon: 'success'
      });
    },

    handleTest2() {
      this.clickCount++;
      console.log('=== [简化页面] 测试按钮2被点击，尝试打开规格对话框');
      console.log('=== [简化页面] selectSpecDialog引用:', this.$refs.selectSpecDialog);

      if (this.$refs.selectSpecDialog) {
        console.log('=== [简化页面] 组件存在，调用open方法');
        this.$refs.selectSpecDialog.open('cart');
        uni.showToast({
          title: '正在打开对话框...',
          icon: 'none'
        });
      } else {
        console.error('=== [简化页面] 组件不存在！');
        uni.showModal({
          title: '错误',
          content: 'SelectSpecDialog组件未加载！请检查组件导入。',
          showCancel: false
        });
      }
    },

    handleTest3() {
      this.clickCount++;
      console.log('=== [简化页面] 测试按钮3被点击，跳转地址选择');
      uni.navigateTo({
        url: '/subpages/mine/address/address-list?mode=select',
        success: () => {
          console.log('=== [简化页面] 跳转成功');
        },
        fail: (err) => {
          console.error('=== [简化页面] 跳转失败:', err);
          uni.showToast({
            title: '跳转失败',
            icon: 'none'
          });
        }
      });
    },

    handleAddToCartSuccess(data) {
      console.log('=== [简化页面] 加入购物车成功:', data);
      uni.showToast({
        title: '加入购物车成功！',
        icon: 'success'
      });
    },

    /**
     * 地址选择回调方法
     * 当从地址列表页返回时，address-list 会调用此方法
     */
    onAddressSelected(address) {
      console.log('=== [简化页面] onAddressSelected 被调用!');
      console.log('=== [简化页面] 接收到的地址数据:', JSON.stringify(address, null, 2));

      uni.showToast({
        title: '地址选择成功！',
        icon: 'success',
        duration: 2000
      });

      console.log('=== [简化页面] 地址已更新');
    }
  },

  onLoad() {
    console.log('=== [简化页面] 页面加载完成');
    console.log('=== [简化页面] goodsData:', this.goodsData);

    // 延迟检查组件是否加载
    setTimeout(() => {
      console.log('=== [简化页面] 延迟检查组件状态');
      console.log('=== [简化页面] selectSpecDialog存在?', !!this.$refs.selectSpecDialog);
    }, 1000);
  }
};
</script>

<style scoped lang="scss">
.simple-page {
  min-height: 100vh;
  background-color: #f5f5f5;
  padding: 40rpx;
}

.test-section {
  background-color: #fff;
  padding: 40rpx;
  margin-bottom: 40rpx;
  border-radius: 20rpx;
  text-align: center;

  .title {
    display: block;
    font-size: 36rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
  }

  .subtitle {
    display: block;
    font-size: 28rpx;
    color: #666;
  }
}

.button-group {
  margin-bottom: 40rpx;

  .test-btn {
    width: 100%;
    margin-bottom: 20rpx;
    font-size: 30rpx;
    padding: 30rpx 0;
  }
}

.info-section {
  background-color: #fff;
  padding: 40rpx;
  border-radius: 20rpx;

  .info-title {
    display: block;
    font-size: 32rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 30rpx;
  }

  .info-item {
    display: block;
    font-size: 28rpx;
    color: #666;
    margin-bottom: 15rpx;
    line-height: 1.6;
  }
}
</style>
