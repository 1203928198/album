<template>
  <view class="page-container">
    <!-- <view class="page-header">page-header</view> -->
    <view class="page-body">
      <!-- 分类 -->
      <view class="first-list">
        <view
          class="first-item"
          v-for="(firstItem, firstIndex) in firstList"
          :key="firstIndex"
        >
          <view class="header">
            <view class="title">{{ firstItem.name }}</view>
            <view class="action">
              <view class="button" @click="handleEdit(1, firstItem)">编辑</view>
              <view class="button" @click="handleDelete(1, firstItem)"
                >删除</view
              >
            </view>
          </view>
          <view class="second-list">
            <view
              v-for="(secondItem, secondIndex) in secondList"
              :key="secondIndex"
              class="second-item"
              @click="handleEdit(2, secondItem)"
            >
              <view class="delete" @click.stop="handleDelete(2, secondItem)">
                <u-icon name="close" color="#fff" size="20"></u-icon>
              </view>
              <view class="box">
                <image
                  class="image"
                  :src="secondItem.image"
                  mode="aspectFill"
                />
              </view>
              <view class="title">{{ secondItem.name }} </view>
            </view>
            <view class="second-item" @click="handleEdit(2, null)">
              <view class="box" style="background-color: #eee">
                <u-icon name="plus" color="#666"></u-icon>
              </view>
            </view>
          </view>
        </view>
      </view>
    </view>
    <view class="page-footer">
      <view class="footer-toolbar">
        <view class="button" @click="handleEdit(1, null)">添加一级分类 </view>
      </view>
      <view class="safe-area-inset-bottom"></view>
    </view>
    <EditDialog ref="editDialog"></EditDialog>
  </view>
</template>

<script>
import EditDialog from "./components/EditDialog.vue";
export default {
  components: { EditDialog },
  data() {
    return {
      firstList: [
        {
          id: 2,
          name: "美妆",
        },
        {
          id: 1,
          name: "数码",
        },
        {
          id: 0,
          name: "未分组",
        },
      ],
      secondList: [
        {
          id: 1,
          image: "https://img.yzcdn.cn/vant/apple-1.jpg",
          price: "12.8",
          name: "新鲜红富士苹果",
        },
        {
          id: 2,
          image: "https://img.yzcdn.cn/vant/apple-2.jpg",
          price: "15.8",
          name: "进口红蛇果",
        },
        {
          id: 3,
          image: "https://img.yzcdn.cn/vant/apple-3.jpg",
          price: "9.9",
          name: "冰糖心苹果",
        },
        {
          id: 4,
          image: "https://img.yzcdn.cn/vant/apple-4.jpg",
          price: "18.8",
          name: "有机苹果",
        },
        {
          id: 5,
          image: "https://img.yzcdn.cn/vant/apple-5.jpg",
          price: "22.8",
          name: "日本青苹果",
        },
        {
          id: 6,
          image: "https://img.yzcdn.cn/vant/apple-6.jpg",
          price: "8.8",
          name: "国产青苹果",
        },
      ],
      activeLeft: 1,
    };
  },
  methods: {
    handleEdit(type, item) {
      this.$refs.editDialog.open(type, item);
    },
    handleDelete(type, item) {
      uni.showModal({
        title: "提示",
        content: `确定删除 ${item.name} 吗？`,
        success: (res) => {
          if (res.confirm) {
            uni.showToast({
              title: "删除成功",
              icon: "success",
            });
          }
        },
      });
    },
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
    overflow: auto;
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
  padding: 20rpx 0;
  .button {
    background-color: #3475f5;
    border-radius: 100vh;
    color: #fff;
    width: 100%;
    height: 80rpx;
    display: flex;
    align-items: center;
    justify-content: center;
  }
}
.first-list {
  padding: 30rpx;
  .first-item {
    & + .first-item {
      border-top: 1px solid #eee;
    }
    .header {
      display: flex;
      align-items: center;
      justify-content: space-between;
      height: 80rpx;
      .title {
        font-size: 36rpx;
      }
      .action {
        display: flex;
        align-items: center;
        gap: 20rpx;
        .button {
          color: #3475f5;
          font-size: 24rpx;
        }
      }
    }
    .second-list {
      display: grid;
      grid-template-columns: repeat(4, 1fr);
      column-gap: 20rpx;
      row-gap: 50rpx;
      padding: 20px 0;
      .second-item {
        display: flex;
        flex-direction: column;
        align-items: center;
        position: relative;
        .delete {
          position: absolute;
          width: 36rpx;
          height: 36rpx;
          border-radius: 50%;
          background-color: rgba(255, 0, 0, 0.699);
          display: flex;
          align-items: center;
          justify-content: center;
          right: 0rpx;
          top: 0rpx;
          z-index: 10;
        }
        .box {
          width: 120rpx;
          height: 120rpx;
          display: flex;
          align-items: center;
          justify-content: center;
          .image {
            width: 100%;
            height: 100%;
          }
        }
        .title {
          color: #555;
          text-align: center;
          font-size: 24rpx;
          margin-top: 20rpx;
        }
      }
    }
  }
}
</style>
