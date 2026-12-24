<template>
  <view class="my-page search-surface" :class="searchSurfaceClass">
    <view class="page-body" style="padding: 30rpx 30rpx">
      <view
        style="
          display: flex;
          justify-content: space-between;
          align-items: center;
        "
      >
        <view style="font-size: 28rpx; font-weight: bold; margin-bottom: 20rpx"
          >最近搜索</view
        >
      </view>
      <view class="list">
        <view class="item" v-for="(item, index) in dataList" :key="index">{{
          item
        }}</view>
      </view>
    </view>
  </view>
</template>

<script>
// 与 searchCenter/searchPage/productList 复用同一套「动态界面」表面（需求：搜索界面复用动态界面）
import { getSearchSurfaceClass, readSearchSurfaceStyle } from '@/utils/searchSurfaceStyle.js';
export default {
  components: {},
  data() {
    return {
      searchSurfaceStyle: readSearchSurfaceStyle(),
      dataList: [
        "苹果",
        "香蕉",
        "橙子",
        "西瓜",
        "葡萄",
        "草莓",
        "樱桃",
        "蓝莓",
        "柠檬",
        "柚子",
      ],
    };
  },
  computed: {
    searchSurfaceClass() {
      return getSearchSurfaceClass(this.searchSurfaceStyle);
    },
  },
  methods: {},
};
</script>

<style scoped lang="scss">
@import '@/style/search-surface.scss';

.my-page {
  min-height: 100vh;
}
.list {
  display: flex;
  flex-wrap: wrap;
  gap: 20rpx 30rpx;
  .item {
    padding: 0 20rpx;
    border-radius: 100vh;
    background-color: #f0f0f0;
    line-height: 50rpx;
    color: #666;
  }
}
</style>
