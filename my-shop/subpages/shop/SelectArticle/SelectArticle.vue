<template>
  <view class="page-container">
    <!-- <view class="page-header">page-header</view> -->
    <view class="page-body">
<!--      <z-paging-->
<!--        ref="paging"-->
<!--        v-model="productList"-->
<!--        @query="queryList"-->
<!--        :fixed="false"-->
<!--      >-->
        <ProductList :product-list="productList" @update:productList="updateProductList"></ProductList>
<!--      </z-paging>-->
    </view>
    <view class="page-footer">
      <view class="footer-toolbar">
        <view @click="clickCheckAll()">
          <u-checkbox :value="isCheckedAll()"
            >全选 ({{ checkedProducts.length }})</u-checkbox
          >
        </view>
        <view class="buttons">
          <u-button
            class="button"
            shape="circle"
            type="primary"
            @click="confirm"
            >添加</u-button
          >
        </view>
      </view>
      <view class="safe-area-inset-bottom"></view>
    </view>
  </view>
</template>

<script>
import ProductList from "./components/ProductList.vue";

export default {
  components: {
    ProductList,
  },
  data() {
    return {
      productList: [],
      selectedIds: [] // 用于存储从父页面传递的已选中商品ID
    };
  },
  onShow() {
    this.shopList()
  },
  onLoad(options) {
    if (options.selectedIds) {
      this.selectedIds = JSON.parse(options.selectedIds)
    }
  },
  computed: {
    checkedProductIds() {
      return this.productList.map((item) => item.id);
    },
    checkedProducts() {
      return this.productList.filter((item) => item.isChecked);
    }
  },
  methods: {
    updateProductList(newList) {
      this.productList = [...newList];
    },
    isCheckedAll() {
      return this.productList.length &&
          this.productList.every((item) => item.isChecked)
    },
    async shopList(f) {
      let data = []
      data = await this.$get("/product/my", {}, {
        showLoading: false,
      });
      this.productList = data.data
      // 根据从父页面传递的selectedIds自动选中对应商品
      if (this.selectedIds && this.selectedIds.length > 0) {
        this.productList.forEach(item => {
          item.isChecked = this.selectedIds.includes(item.id);
        });
      } else {
        // 如果没有传递选中的ID，则全部设为未选中
        this.productList.forEach(item => {
          item.isChecked = false;
        });
      }
      console.log(this.selectedIds)
      // 确保视图更新
      this.$forceUpdate();
    },
    fetchData({ pageNo, pageSize }) {
      return new Promise((resolve) => {
        const res = new Array(this.productList < 20 ? pageSize : 5)
          .fill("")
          .map((item, index) => {
            return {
              id: this.productList.length + index + 1,
              title: "title",
              isChecked: false,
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
    clickCheckAll() {
      const flag = !this.isCheckedAll();
      // 使用响应式的方式更新数组
      this.productList = this.productList.map(item => ({
        ...item,
        isChecked: flag
      }));
      // 触发更新事件确保视图正确刷新
      this.$forceUpdate();
    },
    handleSynchronization() {
      this.$refs.synchronizationDialog.open();
    },
    confirm() {
      // 获取EventChannel对象
      var channel = this.getOpenerEventChannel();
      // 向父页面发送事件和数据
      channel.emit("messageFromChild", {
        data: this.checkedProducts
      });
      // 发送数据后再返回
      uni.navigateBack();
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
    width: 50%;
  }
}
</style>
