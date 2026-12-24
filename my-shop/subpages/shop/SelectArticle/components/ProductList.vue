<template>
  <view class="product-list">
    <view
      class="product-item"
      v-for="(item, index) in productList"
      :key="index"
      @click="onClick(item)"
    >
      <u-checkbox
        :value="item.isChecked"
        style="margin-right: -20rpx"
      ></u-checkbox>
      <view style="flex: 1; overflow: hidden; height: 180rpx">
        <view
          style="
            display: -webkit-box;
            -webkit-box-orient: vertical;
            -webkit-line-clamp: 1;
            overflow: hidden;
          "
        >
          {{item.name}}</view
        >
        <view class="image-list" v-if="item.imageList">
          <view class="image-item" v-for="(image, index) in parseSpecList(item.imageList).slice(0,3)" :key="index">
            <image
              :src="getImageUrl(image)"
            ></image>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script>
import {
  uploadUrl
} from '@/utils/BaseUrl';
import {
  parseSpec,
} from '@/utils/validate.js'
export default {
  props: {
    productList: {
      type: Array,
      default() {
        return []
      }
    }
  },
  data() {
    return {
      uploadsrc: uploadUrl,
    }
  },
  // inject: ["root"],
  // computed: {
  //   productList: function () {
  //     return this.root.productList;
  //   },
  // },
  onShow() {
    console.log(this.productList)
  },
  methods: {
    onClick(item) {
      item.isChecked = !item.isChecked;
      // 触发父组件更新
      this.$emit('update:productList', this.productList);
      this.$forceUpdate();
    },
    getImageUrl(img) {
      return img ? `${this.uploadsrc}${img.replace(/\/uploads\//g, '')}` : '';
    },
    parseSpecList(specList) {
      return parseSpec(specList)
    }
  },
};
</script>

<style scoped lang="scss">
.product-list {
  padding: 0 40rpx;
  .product-item {
    padding: 20rpx 0;
    display: flex;
    align-items: center;
    gap: 20rpx;
    & + .product-item {
      border-top: 1px solid #eee;
    }
    .image-list {
      margin-top: 20rpx;
      display: flex;
      gap: 16rpx;
      .image-item {
        width: 120rpx;
        height: 120rpx;
        image {
          width: 100%;
          height: 100%;
        }
      }
    }
  }
}
</style>
