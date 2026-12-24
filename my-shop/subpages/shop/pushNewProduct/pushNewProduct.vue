<template>
  <view class="my-page">
    <view class="page-body" style="padding: 20rpx 30rpx">
      <u-form>
        <u-form-item>
          <view style="width: 100%">
            <u-input
              type="textarea"
              v-model="form.content"
              placeholder="请输入群发内容"
              height="200"
            ></u-input>
            <!-- <u-upload v-model="form.fileList"></u-upload> -->
            <view class="image-list">
              <view
                class="image-item"
                v-for="(item, index) in form.fileList"
                :key="index"
              >
                <image :src="item.url"></image>
                <view class="remove" @click="form.fileList.splice(index, 1)">
                  <u-icon name="close"></u-icon>
                </view>
              </view>
              <view class="image-item button" @click="addImage">+</view>
            </view>
          </view>
        </u-form-item>
        <u-form-item label="谁可以看" label-width="200rpx">
          <picker
            style="width: 100%"
            :range="viewerList"
            :value="form.viewer"
            @change="
              (e) => {
                form.viewer = viewerList[e.detail.value];
                form.pushView = form.viewer === '所有人可见' ? 2 : 1
              }
            "
          >
            <view style="color: #888; text-align: right">
              {{ form.viewer || "请选择" }}
              <u-icon name="arrow-right" style="margin-left: 10rpx"></u-icon>
            </view>
          </picker>
        </u-form-item>
        <u-form-item label="通知订阅用户" label-width="250rpx">
          <view style="color: #888; text-align: right; width: 100%">
            {{ subscriberCount > 0 ? subscriberCount + '人将收到通知' : '暂无订阅者' }}
          </view>
        </u-form-item>
      </u-form>
    </view>
    <view class="page-footer">
      <view class="my-footer-toolbar" style="flex-direction: column">
        <view style="font-size: 24rpx; color: #999">
          今日可推送 <text style="color: #1ed76d">{{ pushStatus.remainCount || 0 }}</text> 次
          <text v-if="subscriberCount > 0" style="margin-left: 16rpx;">· 将通知 <text style="color: #1890ff">{{ subscriberCount }}</text> 位订阅者</text>
        </view>
        <view class="buttons" style="margin-top: 20rpx">
          <u-button
            class="button"
            shape="circle"
            type="primary"
            @click="confirm"
            >立即推送</u-button
          >
        </view>
      </view>
      <view class="safe-area-inset-bottom"></view>
    </view>

     <!-- Vip发布 -->
   		<VipRelease ref="vip_release" />

  </view>
</template>

<script>
import {
  uploadUrl
} from '@/utils/BaseUrl';
import {
  parseSpec,
} from '@/utils/validate.js'
import VipRelease from "@/components/Vip/release";
export default {
  components: {VipRelease},
  data() {
    return {
      uploadsrc: uploadUrl,
      form: {
        content: "",
        fileList: [],
        viewer: '',
        pushView: 0
      },
      viewerList: ["所有人可见", "仅自己可见"],
      selectedIds: [],
      subscriberCount: 0,
      pushStatus: { remainCount: 1, hasPushedToday: false }
    };
  },
  onShow() {
    this.loadPushStatus();
    this.loadSubscriberCount();
  },
  methods: {
    getImageUrl(img) {
      return img ? `${this.uploadsrc}${img.replace(/\/uploads\//g, '')}` : '';
    },
    addImage() {
      uni.navigateTo({
        url: `/subpages/shop/SelectArticle/SelectArticle?selectedIds=${JSON.stringify(this.form.fileList.map(item => item.id))}`,
        success: (res) => {
          var channel = res.eventChannel;
          channel.on("messageFromChild", (res) => {
            console.log("data", res.data.length)
            const data = res.data
            // 清空原有数据，用新选择的数据覆盖
            this.form.fileList = [];
            for (let i = 0; i < data.length; i++) {
              console.log("data1", data[i])
              const imageList = parseSpec(data[i].imageList);
              this.form.fileList.push({
                id: data[i].id,
                url: imageList ? this.getImageUrl(imageList[0]) : '',
              })
            }
            this.$forceUpdate()
          });
        },
      });
    },
    async loadPushStatus() {
      try {
        const res = await this.$get('/product/push/status', {}, { showLoading: false });
        if (res && res.code === 200 && res.data) {
          this.pushStatus = res.data;
        }
      } catch (e) {
        console.warn('获取推送状态失败', e);
      }
    },
    async loadSubscriberCount() {
      try {
        const shopUserId = uni.getStorageSync('userId');
        if (!shopUserId) return;
        // 后端 GET /push/subscription/count/{shopUserId}（shopUserId 走路径段，不是 query）
        const res = await this.$get(`/push/subscription/count/${shopUserId}`, {}, { showLoading: false });
        if (res && res.code === 200) {
          // 后端返回 Result<Map>：{"count": n}（NewProductSubscriptionController:74-77）
          const data = res.data || {};
          this.subscriberCount = Number(data.count || 0);
        }
      } catch (e) {
        console.warn('获取订阅者数量失败', e);
      }
    },
    async confirm() {
      // 检查VIP权益（含套餐权益校验）
      const vipOk = await this.$refs.vip_release.getconfig('推送动态');
      if (!vipOk) return;

      if (!this.form.fileList || this.form.fileList.length === 0) {
        uni.showToast({ title: "请先添加商品", icon: "none" });
        return;
      }

      if (!this.form.pushView) {
        uni.showToast({ title: "请选择谁可以看", icon: "none" });
        return;
      }

      const productIds = this.form.fileList.map(item => item.id).filter(Boolean);
      if (productIds.length === 0) {
        uni.showToast({ title: "请先添加商品", icon: "none" });
        return;
      }

      try {
        const pushRes = await this.$post('/product/push/new', {
          productIds: productIds,
          visibility: this.form.pushView
        });

        if (pushRes && pushRes.code === 200) {
          const notifyMsg = this.subscriberCount > 0
            ? `推送成功，已通知${this.subscriberCount}位订阅者`
            : '推送成功';
          uni.showToast({ title: notifyMsg, icon: "success", duration: 2000 });
          setTimeout(() => { uni.navigateBack(); }, 1500);
        } else {
          uni.showToast({ title: pushRes.message || "推送失败", icon: "none" });
        }
      } catch (e) {
        uni.showToast({ title: e.message || "推送失败", icon: "none" });
      }
    }
  },
};
</script>

<style scoped lang="scss">
.image-list {
  display: flex;
  flex-wrap: wrap;
  gap: 20rpx;
  .image-item {
    width: 150rpx;
    height: 150rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    position: relative;
    .remove {
      position: absolute;
      right: 0;
      top: 0;
      background-color: rgba(0, 0, 0, 0.5);
      width: 40rpx;
      height: 40rpx;
      display: flex;
      align-items: center;
      justify-content: center;
      color: #fff;
    }
    image {
      width: 100%;
      height: 100%;
    }
    &.button {
      background-color: #f0f0f0;
      font-size: 40rpx;
      color: #999;
    }
  }
}
</style>
