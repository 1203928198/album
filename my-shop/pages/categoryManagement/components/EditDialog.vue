<template>
  <u-popup v-model="show" mode="bottom" @close="onClose">
    <view style="font-size: 36rpx; text-align: center; padding: 30rpx 0">{{
      title
    }}</view>
    <scroll-view style="height: 800rpx; overflow: hidden" scroll-y>
      <view style="padding: 20rpx 30rpx">
        <u-form :model="form" ref="form" label-width="180rpx">
          <u-form-item label="分类名称">
            <u-input v-model="form.name" />
          </u-form-item>
          <u-form-item label="分类图片">
            <u-upload :file-list="fileList"></u-upload>
          </u-form-item>
          <u-form-item label="一级分类" v-if="form.type == 2">
            <view class="tag-list">
              <view
                class="tag-item"
                :class="{ active: item.id == form.pid }"
                @click="form.pid = item.id"
                v-for="(item, index) in firstList"
                :key="index"
                >{{ item.name }}</view
              >
            </view>
          </u-form-item>
        </u-form>
      </view>
    </scroll-view>
    <view class="footer">
      <u-button class="button" shape="circle" @click="cancel">取消</u-button>
      <u-button class="button" shape="circle" type="primary" @click="confirm"
        >确定</u-button
      >
    </view>
    <view class="safe-area-inset-bottom"></view>
  </u-popup>
</template>

<script>
function getDefaultForm() {
  return {
    id: "",
    pid: "",
    type: "",
    name: "",
    cover: "",
    fileList: [],
  };
}

export default {
  data() {
    return {
      show: false,
      form: getDefaultForm(),
      firstList: [
        {
          id: 0,
          name: "未分组",
        },
        {
          id: 5,
          name: "服装",
        },
        {
          id: 4,
          name: "水果",
        },
        {
          id: 3,
          name: "运动",
        },
        {
          id: 2,
          name: "美妆",
        },
        {
          id: 1,
          name: "数码",
        },
      ],
    };
  },
  computed: {
    isCreateFirst() {
      return this.form.type == 1 && !this.form.id;
    },
    isUpdateFirst() {
      return this.form.type == 1 && this.form.id;
    },
    isCreateSecond() {
      return this.form.type == 2 && !this.form.id;
    },
    isUpdateSecond() {
      return this.form.type == 2 && this.form.id;
    },
    title() {
      if (this.isCreateFirst) {
        return "新增一级分类";
      } else if (this.isUpdateFirst) {
        return "编辑一级分类";
      } else if (this.isCreateSecond) {
        return "新增二级分类";
      } else if (this.isUpdateSecond) {
        return "编辑二级分类";
      }
    },
  },
  methods: {
    open(type, item) {
      this.show = true;
      this.form.type = type;
      if (item) {
        this.form.id = item.id;
        this.form.name = item.name;
      }
    },
    close() {
      this.show = false;
    },
    onClose() {
      this.form = getDefaultForm();
    },
    confirm() {
      this.close();
    },
    cancel() {
      this.close();
    },
  },
};
</script>

<style scoped lang="scss">
.footer {
  display: flex;
  padding: 20rpx 30rpx;
  gap: 20rpx;
  .button {
    flex: 1;
  }
}

.tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 20rpx;
  .tag-item {
    display: flex;
    align-items: center;
    justify-content: center;
    border-radius: 20rpx;
    height: 60rpx;
    background-color: #f5f5f5;
    padding: 0 20rpx;
    &.active {
      background-color: #3576f5;
      color: #fff;
    }
  }
}
</style>
