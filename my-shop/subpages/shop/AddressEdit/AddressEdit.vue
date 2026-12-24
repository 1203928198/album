<template>
  <view class="page-container">
    <!-- <view class="page-header"></view> -->
    <view class="page-body" style="padding: 20rpx 30rpx">
      <u-form ref="refForm" label-width="200rpx" :model="form" :rules="rules">
        <u-form-item border-bottom label="姓名" prop="name">
          <u-input v-model="form.name" clearable placeholder="收货人姓名" />
        </u-form-item>
        <u-form-item border-bottom label="手机号" prop="phone">
          <u-input v-model="form.phone" clearable placeholder="收货人号码">
            <template #suffix>
              <l-button
                open-type="getPhoneNumber"
                @getphonenumber="onGetPhoneNumber"
                >获取手机号</l-button
              >
            </template>
          </u-input>
        </u-form-item>
        <u-form-item border-bottom label="所在地址" prop="province">
          <view
            style="
              background-color: #fff;
              width: 100%;
              height: 100%;
              display: flex;
              align-items: center;
            "
            @click="showRegionPicker = true"
          >
            <view style="flex: 1; overflow: hidden; color: #666">
              <template v-if="form.province">
                {{ form.province }}
                {{ form.city }}
                {{ form.area }}
              </template>
              <template v-else>请选择</template>
            </view>
            <u-icon name="arrow-right" color="#666"></u-icon>
          </view>
        </u-form-item>
        <u-form-item border-bottom label="详细地址" prop="address">
          <u-input type="textarea" v-model="form.address"></u-input>
        </u-form-item>
        <u-form-item border-bottom label="设为默认地址" prop="isDefault">
          <u-switch v-model="form.isDefault"></u-switch>
        </u-form-item>
      </u-form>
    </view>
    <view class="page-footer">
      <view class="footer-toolbar">
        <view class="buttons">
          <view class="button" @click="submit">确定</view>
        </view>
      </view>
      <view class="safe-area-inset-bottom"></view>
    </view>
    <local-region-picker
      mode="region"
      v-model="showRegionPicker"
      :default-region="
        form.province ? [form.province, form.city, form.area] : undefined
      "
      @confirm="confirmRegion"
    ></local-region-picker>
  </view>
</template>

<script>
import { get, post } from '@/utils/http.js';
import LocalRegionPicker from './components/u-picker/u-picker.vue';

export default {
  components: {
    LocalRegionPicker,
  },
  data() {
    return {
      showRegionPicker: false,
      dataList: [],
      form: {
        id: null,
        name: "",
        phone: "",
        province: "",
        city: "",
        area: "",
        address: "",
        isDefault: false,
      },
      rules: {
        name: {
          required: true,
          message: "请填写姓名",
        },
        phone: [
          {
            required: true,
            message: "请填写手机号",
          },
          {
            // @ts-ignore
            validator: (rule, value) => uni.$u.test.mobile(value),
            message: "手机号码不正确",
          },
        ],
        province: {
          required: true,
          message: "请选择省/直辖市",
        },
        address: {
          required: true,
          message: "请输入详细地址",
        },
      },
    };
  },
  onLoad(query) {
    if (query.id) {
      this.form.id = query.id;
      uni.setNavigationBarTitle({
        title: "修改发货地址",
      });
      this.loadAddressDetail(query.id);
    } else {
      uni.setNavigationBarTitle({
        title: "新增发货地址",
      });
    }
  },
  methods: {
    // 加载地址详情
    async loadAddressDetail(id) {
      try {
        const res = await get('/address/list', { addressType: 1 });
        if (res.success && res.data) {
          const address = res.data.find(item => item.id == id);
          if (address) {
            this.form = {
              id: address.id,
              name: address.name,
              phone: address.phone,
              province: address.province,
              city: address.city,
              area: address.area,
              address: address.address,
              isDefault: address.isDefault == 1
            };
          }
        }
      } catch (error) {
        console.error('加载地址详情失败:', error);
      }
    },
    
    // 提交表单
    async submit() {
      this.$refs.refForm.validate().then(async () => {
        try {
          const submitData = {
            id: this.form.id,
            name: this.form.name,
            phone: this.form.phone,
            mobile: this.form.phone,
            province: this.form.province,
            city: this.form.city,
            area: this.form.area,
            address: this.form.address,
            isDefault: this.form.isDefault,
            addressType: 1
          };
          
          const res = await post('/address/save', submitData);
          if (res.success) {
            uni.showToast({
              title: this.form.id ? '修改成功' : '新增成功',
              icon: 'success'
            });
            
            // 通知列表页面刷新
            const eventChannel = this.getOpenerEventChannel();
            if (eventChannel) {
              eventChannel.emit('edit-address-success', this.form);
            }
            
            setTimeout(() => {
              // 获取页面栈
              const pages = getCurrentPages()
// 上一页
              const prePage = pages[pages.length - 2]
              uni.navigateBack({
                delta: 1,
                success() {
                  // 返回上一页更新数据
                  prePage.$vm.loadAddressList()
                }
              })

              // uni.navigateBack();
            }, 1500);
          } else {
            uni.showToast({
              title: res.message || '操作失败',
              icon: 'none'
            });
          }
        } catch (error) {
          console.error('保存地址失败:', error);
          uni.showToast({
            title: '操作失败',
            icon: 'none'
          });
        }
      }).catch((err) => {
        console.log('表单验证失败:', err);
      });
    },
    
    handleChooseLocation() {
      uni.chooseLocation({
        success: (res) => {
          handleParseAddress(res.address + res.name);
        },
        fail(err) {
          console.log(err);
        },
      });
    },
    confirmRegion(e) {
      this.form.province = e.province.label;
      this.form.city = e.city.label;
      this.form.area = e.area.label;
    },
    handleSelectAddress() {
      console.log("handleSelectAddress");
    },
    
    // 获取微信手机号
    onGetPhoneNumber(e) {
      console.log('获取手机号:', e);
      if (e.detail && e.detail.encryptedData) {
        // 这里需要调用后端接口解密手机号
        // 暂时先用模拟数据
        this.form.phone = '13800138000';
      }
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
  padding: 10rpx 0;
  .buttons {
    display: flex;
    gap: 20rpx;
    width: 100%;
    .button {
      display: flex;
      align-items: center;
      justify-content: center;
      flex: 1;
      overflow: hidden;
      height: 80rpx;
      border: 1px solid #45a3fd;
      border-radius: 100vh;
      background-color: #45a3fd;
      color: #fff;
    }
  }
}
</style>
