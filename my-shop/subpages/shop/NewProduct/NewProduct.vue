<template>
  <view class="page-container">
    <view class="page-header">
      <view
        style="display: flex; align-items: center; height: 140rpx; gap: 20rpx"
      >
        <image
          style="width: 100rpx; height: 100rpx; border-radius: 50%"
          src="https://foruda.gitee.com/avatar/1676932547653465400/851739_java110_1610703945.png"
        ></image>
        <view style="flex: 1; overflow: hidden">
          <view style="font-size: 36rpx; color: #000">家具批发</view>
          <view style="color: #666; margin-top: 5rpx">微信号 123456</view>
        </view>
        <view
          style="
            background: #f0f0f0;
            border: 1px solid #ccc;
            font-size: 20rpx;
            height: 40rpx;
            padding: 0 20rpx;
            display: flex;
            align-items: center;
            justify-content: center;
            border-radius: 6rpx;
          "
          >已关注</view
        >
      </view>
    </view>
    <view class="page-body">
      <local-z-paging
        ref="paging"
        v-model="productList"
        @query="queryList"
        :fixed="false"
      >
        <view style="padding: 20rpx 20rpx">
          <u-waterfall v-model="productList" ref="uWaterfall">
            <template v-slot:left="{ leftList }">
              <view
                class="product-item"
                v-for="(item, index) in leftList"
                :key="index"
              >
                <image class="cover" :src="item.image"></image>
                <view class="body">
                  <view class="price"> ¥ {{ item.price }} </view>
                  <view class="title">
                    {{ item.title }}
                  </view>
                </view>
              </view>
            </template>
            <template v-slot:right="{ rightList }">
              <view
                class="product-item"
                v-for="(item, index) in rightList"
                :key="index"
              >
                <image class="cover" :src="item.image"></image>
                <view class="body">
                  <view class="price"> ¥ {{ item.price }} </view>
                  <view class="title">
                    {{ item.title }}
                  </view>
                </view>
              </view>
            </template>
          </u-waterfall>
        </view>
      </local-z-paging>
    </view>
    <!-- <view class="page-footer">
      <view class="footer-toolbar">
        <view class="buttons">
          <view class="button" @click="handleSynchronization">同步</view>
          <view class="button">分享选中</view>
        </view>
      </view>
      <view class="safe-area-inset-bottom"></view>
    </view> -->
  </view>
</template>

<script>
import LocalZPaging from '@/uni_modules/z-paging/components/z-paging/z-paging.vue';

export default {
  components: {
    LocalZPaging,
  },
  data() {
    return {
      productList: [],
    };
  },
  methods: {
    fetchData({ pageNo, pageSize }) {
      return new Promise((resolve) => {
        const res = new Array(this.productList.length < 40 ? pageSize : 5)
          .fill("")
          .map((item, index) => {
            let arr = new Array(Math.floor(Math.random() * 10))
              .fill("")
              .map((item) => "占位");
            return {
              id: this.productList.length + index + 1,
              title:
                this.productList.length +
                index +
                1 +
                "潘展乐同款清风科技速干凉感透气短袖T恤" +
                arr.toString(),
              isChecked: false,
              price: 999,
              image:
                "https://static1.adidas.com.cn/t395/MTc0Mzk5MjgwMTIxMDQ5ZGZiZTU3LTczYTktNDEzOC05NGYy.jpeg?im=Resize=(500,500)",
            };
          });
        resolve(res);
      });
    },
    // @query所绑定的方法不要自己调用！！需要刷新列表数据时，只需要调用this.$refs.paging.reload()即可
    queryList(pageNo, pageSize) {
      // 此处请求仅为演示，请替换为自己项目中的请求
      this.fetchData({ pageNo, pageSize })
        .then((res) => {
          // 将请求结果通过complete传给z-paging处理，同时也代表请求结束，这一行必须调用
          this.$refs.paging.complete(res);
        })
        .catch((res) => {
          // 如果请求失败写this.$refs.paging.complete(false)，会自动展示错误页面
          // 注意，每次都需要在catch中写这句话很麻烦，z-paging提供了方案可以全局统一处理
          // 在底层的网络请求抛出异常时，写uni.$emit('z-paging-error-emit');即可
          this.$refs.paging.complete(false);
        });
    },
  },
  provide() {
    return {
      root: this,
    };
  },
};
</script>

<style scoped lang="scss">
.page-container {
  height: 100vh;
  display: flex;
  flex-direction: column;
  .page-header {
    padding: 0 30rpx;
  }
  .page-body {
    flex: 1;
    overflow: hidden;
  }
  .page-footer {
    padding: 0 30rpx;
    border-top: 1px solid #eee;
    .safe-area-inset-bottom {
      height: env(safe-area-inset-bottom);
    }
  }
}

.footer-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10rpx 0;
  .buttons {
    display: flex;
    .button {
      display: flex;
      align-items: center;
      justify-content: center;
      flex: 1;
      overflow: hidden;
      height: 80rpx;
      border: 1px solid #45a3fd;
      width: 250rpx;
      &:nth-child(1) {
        background-color: #fff;
        color: #45a3fd;
        border-radius: 80rpx 0 0 80rpx;
      }
      &:nth-child(2) {
        background-color: #45a3fd;
        color: #fff;
        border-radius: 0 80rpx 80rpx 0;
      }
    }
  }
}
::v-deep .u-waterfall {
  gap: 20rpx;
}

.product-item {
  box-shadow: rgba(99, 99, 99, 0.4) 0px 2px 8px 0px;
  margin-bottom: 30rpx;
  .cover {
    width: 100%;
    height: 300rpx;
  }
  .body {
    padding: 20rpx;
    .price {
      color: #e63f31;
      font-weight: bold;
    }
    .title {
      color: #555;
      font-size: 24rpx;
      margin-top: 8rpx;
    }
  }
}
</style>
