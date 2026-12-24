<template>
  <view class="push-dynamic">
    <view class="dynamic-list">
      <view
        class="dynamic-item"
        v-for="(item, index) in dynamicList"
        :key="index"
        @click="onClick(item)"
      >
        <view class="user-info">
          <image class="avatar" :src="item.avatar"></image>
          <view class="user-content">
            <text class="username">{{ item.username }}</text>
            <text class="description">{{ item.description }}</text>
          </view>
        </view>
        <view class="goods-images">
          <view
            class="image-wrapper"
            v-for="(img, imgIndex) in item.images.slice(0, 4)"
            :key="imgIndex"
          >
            <image class="goods-img" :src="img" mode="aspectFill"></image>
            <view
              class="count-badge"
              v-if="imgIndex === 3 && item.images.length > 4"
            >
              +{{ item.images.length - 4 }}
            </view>
          </view>
        </view>
        <view class="tags">
          <view class="tag">过验潮鞋</view>
          <view class="tag">特价清仓</view>
        </view>
        <view
          style="
            display: flex;
            justify-content: space-between;
            align-items: center;
            margin-top: 20rpx;
          "
        >
          <view class="push-time">{{ item.time }}</view>
          <view
            style="
              display: flex;
              align-items: center;
              justify-content: center;
              gap: 20rpx;
            "
          >
            <u-button type="primary" size="mini">批量转存</u-button>
            <u-button plain size="mini">查看更多</u-button>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      dynamicList: [
        {
          avatar: "https://randomuser.me/api/portraits/men/1.jpg",
          username: "太阳商城",
          description:
            "这是一段商品的描述文字，主要介绍商品的特点和优势。这是一段商品的描述文字，主要介绍商品的特点和优势。",
          images: [
            "https://picsum.photos/200/200?random=1",
            "https://picsum.photos/200/200?random=2",
            "https://picsum.photos/200/200?random=3",
            "https://picsum.photos/200/200?random=4",
            "https://picsum.photos/200/200?random=5",
            "https://picsum.photos/200/200?random=6",
          ],
          time: "2分钟前",
        },
        {
          avatar: "https://randomuser.me/api/portraits/women/2.jpg",
          username: "星月优选",
          description: "优质商品，品质保证，欢迎选购。",
          images: [
            "https://picsum.photos/200/200?random=7",
            "https://picsum.photos/200/200?random=8",
            "https://picsum.photos/200/200?random=9",
            "https://picsum.photos/200/200?random=10",
            "https://picsum.photos/200/200?random=11",
          ],
          time: "5分钟前",
        },
        {
          avatar: "https://randomuser.me/api/portraits/men/3.jpg",
          username: "优品铺子",
          description: "新品上架，限时特惠，快来抢购。",
          images: [
            "https://picsum.photos/200/200?random=12",
            "https://picsum.photos/200/200?random=13",
            "https://picsum.photos/200/200?random=14",
            "https://picsum.photos/200/200?random=15",
          ],
          time: "10分钟前",
        },
        {
          avatar: "https://randomuser.me/api/portraits/women/4.jpg",
          username: "品质优选",
          description: "精选好物，品质生活。",
          images: [
            "https://picsum.photos/200/200?random=16",
            "https://picsum.photos/200/200?random=17",
            "https://picsum.photos/200/200?random=18",
            "https://picsum.photos/200/200?random=19",
            "https://picsum.photos/200/200?random=20",
            "https://picsum.photos/200/200?random=21",
            "https://picsum.photos/200/200?random=22",
          ],
          time: "15分钟前",
        },
        {
          avatar: "https://randomuser.me/api/portraits/men/5.jpg",
          username: "精品商城",
          description: "专注品质，用心服务。",
          images: [
            "https://picsum.photos/200/200?random=23",
            "https://picsum.photos/200/200?random=24",
            "https://picsum.photos/200/200?random=25",
            "https://picsum.photos/200/200?random=26",
            "https://picsum.photos/200/200?random=27",
          ],
          time: "20分钟前",
        },
      ],
    };
  },
  methods: {
    onClick(item) {
      uni.navigateTo({
        url: `/subpages/shop/NewProduct/NewProduct`,
      });
    },
  },
};
</script>

<style lang="scss" scoped>
.push-dynamic {
  background: #f8f8f8;
  min-height: 100vh;
  padding: 20rpx;
}

.dynamic-item {
  background: #fff;
  border-radius: 20rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;
}

.user-info {
  display: flex;
  align-items: flex-start;
  margin-bottom: 20rpx;

  .avatar {
    width: 80rpx;
    height: 80rpx;
    border-radius: 50%;
    margin-right: 20rpx;
    flex-shrink: 0;
  }

  .user-content {
    flex: 1;
    overflow: hidden;

    .username {
      font-size: 28rpx;
      color: #333;
      font-weight: bold;
      display: block;
      margin-bottom: 8rpx;
    }

    .description {
      font-size: 24rpx;
      color: #666;
      display: -webkit-box;
      -webkit-box-orient: vertical;
      -webkit-line-clamp: 2;
      overflow: hidden;
      line-height: 1.4;
    }
  }
}

.goods-images {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;

  .image-wrapper {
    width: calc((100% - 30rpx) / 4);
    position: relative;

    .goods-img {
      width: 100%;
      height: 160rpx;
      border-radius: 12rpx;
    }

    .count-badge {
      position: absolute;
      right: 0;
      top: 0;
      bottom: 0;
      left: 0;
      background: rgba(0, 0, 0, 0.4);
      color: #fff;
      font-size: 32rpx;
      display: flex;
      align-items: center;
      justify-content: center;
      border-radius: 12rpx;
    }
  }
}

.tags {
  display: flex;
  align-items: center;
  gap: 20rpx;
  margin-top: 12rpx;
  .tag {
    border: 1px solid #1d82fe;
    border-radius: 100vh;
    padding: 0 20rpx;
    height: 50rpx;
    line-height: 50rpx;
    color: #1d82fe;
    font-size: 24rpx;
  }
}

.push-time {
  font-size: 24rpx;
  color: #999;
}
</style>
