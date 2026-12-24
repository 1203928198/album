/**
 * 分享好友公共 Mixin
 * 在需要分享功能的页面中引入：
 * import shareMixin from '@/mixins/shareMixin.js';
 * export default { mixins: [shareMixin], ... }
 */
import { imageUtil } from '@/utils/imageUtil.js';
import { appendFxUserId } from '@/utils/shareUtil.js';
// 订单全局分享读取分享配置  也不再按场景区分配置 运行到 `SHARE_SCENE.ORDER` 会直接抛 TypeError —— 订单分享整条链路失效。改为新契约。
import { loadShareConfig, getShareConfig } from '@/utils/shareConfig.js';

function parseFirstImage(imageStr) {
  if (!imageStr) return '';
  try {
    if (typeof imageStr === 'string' && imageStr.startsWith('[')) {
      const images = JSON.parse(imageStr);
      if (Array.isArray(images) && images.length > 0) {
        return images[0];
      }
    }
  } catch (e) {}
  return imageStr;
}

/** 配置里的文案支持 {shopName} / {productName} 占位符 */
function applySharePlaceholders(template, variables) {
  if (!template) return '';
  return String(template).replace(/\{(shopName|productName)\}/g, (match, key) => {
    const value = variables[key];
    return value === undefined || value === null ? '' : String(value);
  });
}

export default {
  onShow() {
    // 预取分享配置（管理端可配），供同步的 onShareAppMessage 使用
    loadShareConfig((url, params, options) => this.$get(url, params, options));
  },
  onShareAppMessage() {
    const order = this.order || {};
    const items = this.orderItems || (order.items) || [];
    const firstItem = items[0] || {};
    const productName = firstItem.productName || firstItem.title || '';
    const shopName = order.sellerName || firstItem.sellerName || '';
    const rawImage = firstItem.productImage || firstItem.image || '';
    const shareImage = imageUtil.getImageUrl(parseFirstImage(rawImage)) || '';
    // 管理端分享配置：没配置时所有分支都沿用下面原有的写死文案与封面
    const shareConfig = getShareConfig();
    const configTitle = applySharePlaceholders(shareConfig.title, { shopName, productName });
    const configImage = shareConfig.imageUrl || '';

    // 根据订单类型生成分享标题
    const orderType = order.orderType;
    if (orderType === 2) {
      return {
        title: configTitle || '我在微微云相册开通了会员，快来一起加入吧',
        path: '/subpages/mine/vipmember/vipmember',
        imageUrl: configImage || shareImage
      };
    }
    if (orderType === 3) {
      return {
        title: configTitle || '我成为了微微云相册代理商，邀你一起来',
        path: '/subpages/kami/buyCard',
        imageUrl: configImage || shareImage
      };
    }

    // 根据订单状态生成分享提示词
    const statusTitleMap = shopName
      ? {
          0: `帮我看看【${shopName}】的「${productName}」还没付款呢`,
          1: `在【${shopName}】下单了「${productName}」等待发货中`,
          2: `在【${shopName}】买的「${productName}」已发货啦`,
          3: `推荐【${shopName}】的「${productName}」真的不错`,
          5: `在【${shopName}】买的「${productName}」正在退款中`,
          7: `推荐一下【${shopName}】的「${productName}」`
        }
      : {
          0: `帮我看看这个「${productName}」还没付款呢`,
          1: `已下单「${productName}」等待发货中`,
          2: `我买的「${productName}」已发货啦`,
          3: `推荐这个「${productName}」真的不错`,
          5: `我买的「${productName}」正在退款中`,
          7: `推荐一下这个「${productName}」`
        };

    const title = statusTitleMap[order.orderStatus]
      || productName
      || '快来看看这个好东西';

    // 订单分享应进入订单状态页，而非商品详情
    const orderNo = order.orderNo || this.orderNo || '';

    return {
      title: configTitle || title,
      path: orderNo
        ? appendFxUserId(`/subpages/order/others/orderDetail?orderNo=${orderNo}`)
        : (firstItem.productId
          ? appendFxUserId(`/subpages/shop/productDetail/productDetail?id=${firstItem.productId}&from=share`)
          : '/pages/index/index'),
      imageUrl: configImage || shareImage
    };
  }
};
