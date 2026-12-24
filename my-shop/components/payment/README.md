# 支付组件库文档

## 概述

这是一套完整的支付相关UI组件库，提供了从加载提示、错误处理、订单汇总到支付方式选择的全流程组件支持。所有组件均采用生产级标准开发，具有良好的可扩展性和用户体验。

**开发者**: Claude - 资深架构师
**创建日期**: 2025-11-26
**版本**: v1.0.0

---

## 组件列表

### 1. PaymentLoading - 支付加载组件
### 2. PaymentError - 支付错误组件
### 3. OrderSummary - 订单汇总组件
### 4. PaymentMethodSelector - 支付方式选择器

---

## 1. PaymentLoading - 支付加载组件

### 功能特性

✅ 全屏遮罩，防止用户操作
✅ 优雅的三环旋转加载动画
✅ 自定义加载文本和提示信息
✅ 可选的进度条显示
✅ 淡入淡出动画效果
✅ 自动禁用页面滚动

### 组件引入

```vue
<template>
  <payment-loading
    :show="isLoading"
    :loading-text="'正在处理支付...'"
    :tips="'请勿关闭页面'"
    :show-progress="true"
    :progress="50">
  </payment-loading>
</template>

<script>
export default {
  data() {
    return {
      isLoading: false
    };
  }
};
</script>
```

### Props 参数

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| show | Boolean | false | 是否显示加载框 |
| loadingText | String | '处理中...' | 加载文本 |
| tips | String | '' | 提示信息 |
| showProgress | Boolean | false | 是否显示进度条 |
| progress | Number | 0 | 进度值（0-100） |
| fadeIn | Boolean | true | 是否启用淡入效果 |

### 使用场景

- 创建订单中
- 调起支付中
- 查询支付结果中
- 处理支付回调中

---

## 2. PaymentError - 支付错误组件

### 功能特性

✅ 标准化的错误展示界面
✅ 可自定义图标、标题、消息
✅ 支持重试和取消操作
✅ 可选的错误详情展示
✅ 优雅的抖动和滑入动画
✅ 用户友好的错误提示

### 组件引入

```vue
<template>
  <payment-error
    :show="showError"
    :title="'支付失败'"
    :message="'网络连接失败，请检查网络后重试'"
    :detail="errorDetail"
    :show-retry="true"
    :show-cancel="true"
    @retry="handleRetry"
    @cancel="handleCancel">
  </payment-error>
</template>

<script>
export default {
  data() {
    return {
      showError: false,
      errorDetail: ''
    };
  },
  methods: {
    handleRetry() {
      // 重试逻辑
      this.showError = false;
      this.retryPayment();
    },
    handleCancel() {
      // 取消逻辑
      this.showError = false;
    }
  }
};
</script>
```

### Props 参数

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| show | Boolean | false | 是否显示错误提示 |
| title | String | '操作失败' | 错误标题 |
| message | String | '请稍后重试' | 错误消息 |
| detail | String | '' | 错误详情 |
| iconName | String | 'close-circle-fill' | 图标名称 |
| iconSize | String/Number | '160' | 图标大小 |
| iconColor | String | '#ff4d4f' | 图标颜色 |
| showRetry | Boolean | true | 是否显示重试按钮 |
| retryText | String | '重试' | 重试按钮文本 |
| showCancel | Boolean | true | 是否显示取消按钮 |
| cancelText | String | '取消' | 取消按钮文本 |
| closeOnClickOverlay | Boolean | false | 点击遮罩是否关闭 |

### Events 事件

| 事件名 | 说明 | 回调参数 |
|--------|------|----------|
| retry | 点击重试按钮时触发 | - |
| cancel | 点击取消按钮时触发 | - |
| close | 点击遮罩关闭时触发 | - |

### 使用场景

- 支付失败提示
- 创建订单失败
- 网络错误提示
- 签名验证失败

---

## 3. OrderSummary - 订单汇总组件

### 功能特性

✅ 展示订单商品列表
✅ 显示费用明细（商品金额、运费、优惠）
✅ 支持展开/收起商品列表
✅ 可自定义显示样式
✅ 自动计算总金额
✅ 商品图片懒加载

### 组件引入

```vue
<template>
  <order-summary
    :items="orderItems"
    :shipping-fee="10"
    :discount="5"
    :show-image="true"
    :max-display="3"
    @toggle="handleToggle">
  </order-summary>
</template>

<script>
export default {
  data() {
    return {
      orderItems: [
        {
          name: '商品名称',
          price: 99.00,
          quantity: 2,
          image: '/static/product.jpg',
          spec: '颜色:红色 尺码:L'
        }
      ]
    };
  },
  methods: {
    handleToggle(expanded) {
      console.log('列表展开状态:', expanded);
    }
  }
};
</script>
```

### Props 参数

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| items | Array | [] | 商品列表 |
| showTitle | Boolean | true | 是否显示标题 |
| title | String | '订单汇总' | 标题文本 |
| showImage | Boolean | true | 是否显示商品图片 |
| defaultImage | String | '/static/placeholder.png' | 默认图片 |
| multiLine | Boolean | false | 商品名称是否多行显示 |
| maxDisplay | Number | 3 | 最大显示商品数量 |
| showShipping | Boolean | true | 是否显示运费 |
| shippingFee | Number | 0 | 运费 |
| discount | Number | 0 | 优惠金额 |
| totalLabel | String | '实付金额' | 实付金额标签 |
| containerClass | String | '' | 容器样式类名 |

### 商品数据格式

```javascript
{
  name: '商品名称',      // 必填
  price: 99.00,         // 必填
  quantity: 2,          // 必填
  image: '/path/to/image.jpg', // 可选
  spec: '颜色:红色 尺码:L'      // 可选
}
```

### Events 事件

| 事件名 | 说明 | 回调参数 |
|--------|------|----------|
| toggle | 切换展开/收起时触发 | expanded: Boolean |

### Computed 计算属性

| 属性名 | 类型 | 说明 |
|--------|------|------|
| itemCount | Number | 商品总数量 |
| totalAmount | Number | 商品总金额 |
| finalAmount | Number | 最终应付金额 |

### 使用场景

- 购物车结算页面
- 订单确认页面
- 订单详情页面
- 支付成功页面

---

## 4. PaymentMethodSelector - 支付方式选择器

### 功能特性

✅ 支持多种支付方式展示
✅ 支持自定义图标和描述
✅ 支持优惠标签展示
✅ 支持禁用状态
✅ 支持必选标记
✅ 点击反馈动画

### 组件引入

```vue
<template>
  <payment-method-selector
    v-model="selectedPayment"
    :methods="paymentMethods"
    :required="true"
    :tips="'请选择支付方式'"
    @change="handlePaymentChange">
  </payment-method-selector>
</template>

<script>
export default {
  data() {
    return {
      selectedPayment: 'douhong',
      paymentMethods: [
        {
          name: '斗洪支付',
          value: 'douhong',
          description: '安全快捷，支持多种渠道',
          iconName: 'wallet',
          iconColor: '#ff6700',
          promotion: '首单立减5元',
          disabled: false
        },
        {
          name: '微信支付',
          value: 'wechat',
          description: '微信安全支付',
          iconName: 'weixin',
          iconColor: '#07c160',
          promotion: '',
          disabled: false
        },
        {
          name: '支付宝',
          value: 'alipay',
          description: '支付宝快捷支付',
          iconName: 'zhifubao',
          iconColor: '#1677ff',
          promotion: '',
          disabled: true,
          disabledReason: '维护中'
        }
      ]
    };
  },
  methods: {
    handlePaymentChange(method) {
      console.log('选择的支付方式:', method);
    }
  }
};
</script>
```

### Props 参数

| 参数 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| methods | Array | [...] | 支付方式列表 |
| value / v-model | String | '' | 当前选中的支付方式 |
| showTitle | Boolean | true | 是否显示标题 |
| title | String | '支付方式' | 标题文本 |
| required | Boolean | false | 是否必选 |
| tips | String | '' | 温馨提示 |

### 支付方式数据格式

```javascript
{
  name: '斗洪支付',                    // 必填：支付方式名称
  value: 'douhong',                   // 必填：支付方式值
  description: '安全快捷',            // 可选：描述信息
  icon: '/static/payment/douhong.png', // 可选：自定义图标路径
  iconName: 'wallet',                 // 可选：uview图标名称
  iconColor: '#ff6700',               // 可选：图标颜色
  promotion: '首单立减5元',           // 可选：优惠标签
  disabled: false,                    // 可选：是否禁用
  disabledReason: '维护中'            // 可选：禁用原因
}
```

### Events 事件

| 事件名 | 说明 | 回调参数 |
|--------|------|----------|
| input | v-model触发 | value: String |
| change | 选择改变时触发 | method: Object |

### 使用场景

- 购物车结算页面
- 订单确认页面
- 充值页面
- 会员开通页面

---

## 完整使用示例

### 示例：完整的支付流程页面

```vue
<template>
  <view class="payment-page">
    <!-- 订单汇总 -->
    <order-summary
      :items="orderItems"
      :shipping-fee="shippingFee"
      :discount="discount">
    </order-summary>

    <!-- 支付方式选择 -->
    <payment-method-selector
      v-model="paymentMethod"
      :methods="paymentMethods"
      :required="true"
      :tips="'请选择支付方式'"
      @change="handlePaymentChange">
    </payment-method-selector>

    <!-- 提交按钮 -->
    <view class="submit-btn" @click="handleSubmit">
      <text>立即支付 ¥{{ finalAmount }}</text>
    </view>

    <!-- 加载中 -->
    <payment-loading
      :show="isLoading"
      :loading-text="loadingText"
      :tips="'请勿关闭页面'">
    </payment-loading>

    <!-- 错误提示 -->
    <payment-error
      :show="showError"
      :title="errorTitle"
      :message="errorMessage"
      :detail="errorDetail"
      :show-retry="true"
      @retry="handleRetry"
      @cancel="handleCancel">
    </payment-error>
  </view>
</template>

<script>
import DouhongPayment from '@/utils/douhongPayment.js';

export default {
  data() {
    return {
      // 订单数据
      orderItems: [
        {
          name: '高品质商品A',
          price: 299.00,
          quantity: 1,
          image: '/static/product-a.jpg',
          spec: '颜色:黑色 尺码:M'
        },
        {
          name: '优质商品B',
          price: 199.00,
          quantity: 2,
          image: '/static/product-b.jpg',
          spec: '容量:500ml'
        }
      ],
      shippingFee: 10,
      discount: 20,

      // 支付方式
      paymentMethod: 'douhong',
      paymentMethods: [
        {
          name: '斗洪支付',
          value: 'douhong',
          description: '安全快捷，支持多种渠道',
          iconName: 'wallet',
          iconColor: '#ff6700',
          promotion: '推荐使用'
        }
      ],

      // 状态
      isLoading: false,
      loadingText: '处理中...',
      showError: false,
      errorTitle: '',
      errorMessage: '',
      errorDetail: ''
    };
  },

  computed: {
    totalAmount() {
      return this.orderItems.reduce((total, item) => {
        return total + item.price * item.quantity;
      }, 0);
    },
    finalAmount() {
      return Math.max(0, this.totalAmount + this.shippingFee - this.discount);
    }
  },

  methods: {
    handlePaymentChange(method) {
      console.log('支付方式已切换:', method.name);
    },

    async handleSubmit() {
      if (!this.paymentMethod) {
        uni.showToast({
          title: '请选择支付方式',
          icon: 'none'
        });
        return;
      }

      this.isLoading = true;
      this.loadingText = '正在创建订单...';

      try {
        // 1. 创建订单
        const orderResult = await this.createOrder();

        this.loadingText = '正在调起支付...';

        // 2. 调起支付
        const paymentResult = await DouhongPayment.invokeMiniProgramPayment(
          orderResult.paymentParams
        );

        this.isLoading = false;

        // 3. 支付成功，跳转
        uni.redirectTo({
          url: `/pages/order/paySuccess?orderNo=${orderResult.orderNo}&totalAmount=${this.finalAmount}`
        });

      } catch (error) {
        this.isLoading = false;

        // 显示错误
        this.showError = true;
        this.errorTitle = '支付失败';
        this.errorMessage = DouhongPayment.getUserFriendlyError(error);
        this.errorDetail = error.message;
      }
    },

    async createOrder() {
      // 模拟创建订单
      return new Promise((resolve) => {
        setTimeout(() => {
          resolve({
            orderNo: 'ORDER' + Date.now(),
            paymentParams: {
              timeStamp: Date.now().toString(),
              nonceStr: 'abc123',
              package: 'prepay_id=xxx',
              signType: 'RSA',
              paySign: 'xxx'
            }
          });
        }, 1000);
      });
    },

    handleRetry() {
      this.showError = false;
      this.handleSubmit();
    },

    handleCancel() {
      this.showError = false;
    }
  }
};
</script>

<style lang="scss" scoped>
.payment-page {
  min-height: 100vh;
  background-color: #f7f8fa;
  padding: 20rpx;
}

.submit-btn {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  height: 100rpx;
  background: linear-gradient(135deg, #ff6700 0%, #ff8533 100%);
  color: #fff;
  font-size: 32rpx;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 -4rpx 20rpx rgba(255, 103, 0, 0.2);
}
</style>
```

---

## 组件自动引入配置

### 方式一：全局注册（推荐）

在 `main.js` 中全局注册：

```javascript
// main.js
import PaymentLoading from '@/components/payment/PaymentLoading.vue';
import PaymentError from '@/components/payment/PaymentError.vue';
import OrderSummary from '@/components/payment/OrderSummary.vue';
import PaymentMethodSelector from '@/components/payment/PaymentMethodSelector.vue';

Vue.component('PaymentLoading', PaymentLoading);
Vue.component('PaymentError', PaymentError);
Vue.component('OrderSummary', OrderSummary);
Vue.component('PaymentMethodSelector', PaymentMethodSelector);
```

### 方式二：easycom 自动引入

在 `pages.json` 中配置 easycom：

```json
{
  "easycom": {
    "autoscan": true,
    "custom": {
      "^payment-(.*)": "@/components/payment/Payment$1.vue"
    }
  }
}
```

配置后可直接使用，无需import：

```vue
<template>
  <payment-loading :show="true"></payment-loading>
</template>
```

---

## 样式定制

### 主题色定制

所有组件都使用统一的主题色，可通过 SCSS 变量覆盖：

```scss
// styles/theme.scss
$primary-color: #ff6700;
$success-color: #07c160;
$error-color: #ff4d4f;
$warning-color: #ff9800;
```

### 组件样式覆盖

通过 `::v-deep` 深度选择器覆盖组件样式：

```vue
<style lang="scss" scoped>
::v-deep .payment-loading-overlay {
  background-color: rgba(0, 0, 0, 0.8);
}

::v-deep .loading-text {
  font-size: 36rpx;
  color: #ff6700;
}
</style>
```

---

## 最佳实践

### 1. 错误处理

始终使用 try-catch 包裹支付逻辑：

```javascript
try {
  await this.handlePayment();
} catch (error) {
  this.showError = true;
  this.errorMessage = error.message;
}
```

### 2. 加载状态

支付过程中务必显示加载状态：

```javascript
this.isLoading = true;
try {
  await payment();
} finally {
  this.isLoading = false;
}
```

### 3. 用户提示

给用户清晰的操作提示：

```javascript
loadingText: '正在创建订单...'  // ✅ 好
loadingText: '处理中...'         // ❌ 不够明确
```

### 4. 重试机制

支付失败时提供重试选项：

```vue
<payment-error
  :show-retry="true"
  @retry="handleRetry">
</payment-error>
```

---

## 常见问题

### Q1: 组件不显示？

**A:** 检查以下几点：
1. 确认 `show` 属性为 `true`
2. 确认组件已正确引入
3. 检查 z-index 是否被其他元素覆盖

### Q2: 样式不生效？

**A:**
1. 确认使用 `scoped` 时使用 `::v-deep` 选择器
2. 检查 rpx 单位是否正确
3. 确认组件路径正确

### Q3: 事件不触发？

**A:**
1. 确认事件名称正确（区分大小写）
2. 检查是否使用了 `.stop` 阻止冒泡
3. 确认组件未被禁用

### Q4: PaymentMethodSelector v-model 不生效？

**A:**
1. 确认使用了 `v-model` 或同时绑定 `:value` 和 `@input`
2. 确认 value 值与 methods 中的 value 匹配

---

## 版本更新日志

### v1.0.0 (2025-11-26)

✨ **新特性**
- 首次发布
- 创建 PaymentLoading 组件
- 创建 PaymentError 组件
- 创建 OrderSummary 组件
- 创建 PaymentMethodSelector 组件

---

## 技术支持

如有问题或建议，请联系：

- **作者**: Claude - 资深架构师
- **创建日期**: 2025-11-26

---

## License

MIT License
