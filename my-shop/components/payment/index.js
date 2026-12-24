/**
 * 支付组件统一导出
 *
 * 使用方式：
 *
 * 方式一：按需引入
 * import { PaymentLoading, PaymentError } from '@/components/payment';
 *
 * 方式二：全部引入
 * import * as PaymentComponents from '@/components/payment';
 *
 * 方式三：默认导出（全部组件）
 * import PaymentComponents from '@/components/payment';
 *
 * @author Claude - 资深架构师
 * @since 2025-11-26
 */

import PaymentLoading from './PaymentLoading.vue';
import PaymentError from './PaymentError.vue';
import OrderSummary from './OrderSummary.vue';
import PaymentMethodSelector from './PaymentMethodSelector.vue';

// 按需导出
export {
	PaymentLoading,
	PaymentError,
	OrderSummary,
	PaymentMethodSelector
};

// 默认导出（全部组件）
export default {
	PaymentLoading,
	PaymentError,
	OrderSummary,
	PaymentMethodSelector
};

/**
 * Vue 插件安装方法
 *
 * 使用方式：
 * import PaymentComponents from '@/components/payment';
 * Vue.use(PaymentComponents);
 *
 * @param {Object} Vue - Vue 实例
 */
export const install = (Vue) => {
	Vue.component('PaymentLoading', PaymentLoading);
	Vue.component('PaymentError', PaymentError);
	Vue.component('OrderSummary', OrderSummary);
	Vue.component('PaymentMethodSelector', PaymentMethodSelector);

	console.log('[支付组件] 已全局注册');
};
