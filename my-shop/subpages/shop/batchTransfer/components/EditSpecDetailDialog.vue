<template>
  <u-popup v-model="show" mode="bottom" @close="onClose" closeable>
    <view class="my-popup">
      <view class="popup-title">多规格多价格</view>
      <u-tabs
        v-if="show && tabList.length > 0 && tabList[0].name !== ''"
        :list="tabList"
        is-scroll
        :current="currentTabIndex"
        @change="currentTabIndex = $event"
      ></u-tabs>
      <view class="popup-content" style="padding: 20rpx 30rpx">
        <view v-for="(tab, tabIndex) in tabList" :key="tabIndex">
          <view class="list" v-if="tabIndex === currentTabIndex">
            <view v-for="(item, index) in tab.list" :key="index" class="item">
              <view style="display: flex; gap: 20rpx; align-items: center">
                <scroll-view scroll-x>
                  <u-upload
                    :file-list="item.fileList"
                    className="EditSpecDetailDialog"
                    width="100"
                    height="100"
                  ></u-upload>
                </scroll-view>
                <view style="white-space: nowrap">{{ item.name }}</view>
              </view>
              <view class="input-list"
                ><view class="input-item">
                  <view class="label">售价</view>
                  <input type="text" v-model="item.price1" />
                </view>
                <view class="input-item">
                  <view class="label">拿货价</view>
                  <input type="text" v-model="item.price2" />
                </view>
                <view class="input-item">
                  <view class="label">批发价</view>
                  <input type="text" v-model="item.price3" />
                </view>
                <view class="input-item">
                  <view class="label">打包价</view>
                  <input type="text" v-model="item.price4" />
                </view>
                <view class="input-item">
                  <view class="label">代发价</view>
                  <input type="text" v-model="item.price5" />
                </view>
              </view>
            </view>
          </view>
        </view>
      </view>
      <view class="popup-footer">
        <view class="my-footer-toolbar">
          <view class="buttons">
            <u-button
              class="button"
              shape="circle"
              type="primary"
              @click="confirm"
              >确定</u-button
            >
          </view>
        </view>
      </view>
      <view class="safe-area-inset-bottom"></view>
    </view>
  </u-popup>
</template>

<script>
function pick(obj, keys) {
  const res = {};
  keys.forEach((key) => {
    res[key] = obj[key];
  });
  return res;
}

export default {
  data() {
    return {
      show: false,
      resolve: null,
      currentTabIndex: 0,
      tabList: [],
    };
  },
  methods: {
    open(list) {
      return new Promise((resolve) => {
        this.resolve = resolve;
        this.show = true;
        this.tabList = this.detailToTab(list);
      });
    },
    confirm() {
      const details = this.tabToDetail(this.tabList);
      this.resolve(details);
      this.show = false;
    },
    cancel() {
      this.show = false;
    },
    onClose() {
      // 重置
      this.currentTabIndex = 0;
      this.tabList = [];
    },
    detailToTab(list) {
      const grouped = {};
      list.forEach((item) => {
        let tabName = "";
        let name = "";
        if (item.keyArr.length === 1) {
          tabName = "";
          name = item.keyArr[0];
        } else {
          tabName = item.keyArr[0];
          name = item.keyArr[1];
        }
        if (!grouped[tabName]) {
          grouped[tabName] = { name: tabName, list: [] };
        }
        grouped[tabName].list.push({
          name,
          price1: item.price1,
          price2: item.price2,
          price3: item.price3,
          price4: item.price4,
          price5: item.price5,
          fileList: item.fileList,
        });
      });
      return Object.values(grouped);
    },
    tabToDetail(list) {
      const res = [];
      list.forEach((item) => {
        item.list.forEach((child) => {
          const obj = {
            key: "",
            keyArr: [item.name, child.name].filter((item) => item !== ""),
            price1: child.price1,
            price2: child.price2,
            price3: child.price3,
            price4: child.price4,
            price5: child.price5,
            fileList: child.fileList,
          };
          obj.key = obj.keyArr.toString();
          res.push(obj);
        });
      });
      return res;
    },
  },
};
</script>

<style scoped lang="scss">
.list {
  .item {
    margin-bottom: 20rpx;
    padding-bottom: 40rpx;
    &:not(:last-child) {
      border-bottom: 1px solid #ececee;
    }
  }
}

.input-list {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-top: 20rpx;
  .input-item {
    flex: 1;
    overflow: hidden;
    border: 1px solid #ececee;
    background-color: #fafbfc;
    text-align: center;
    padding: 16rpx 10rpx;
    font-size: 24rpx;
    .label {
      color: #666;
      margin-bottom: 8rpx;
    }
  }
}
</style>
