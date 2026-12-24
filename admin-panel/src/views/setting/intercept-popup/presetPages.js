/**
 * 小程序端已接入会员拦截组件（VipRelease）的页面清单
 * 只有下列页面配置拦截才会实际生效（前端在这些页面上调 /membership/check-page 校验）。
 * 维护方式：小程序端新增页面接入 VipRelease 后，在此追加一行。
 */
export const INTERCEPTABLE_PAGES = [
  { label: '新建搬家（素材同步）', path: 'subpages/shop/moveProducts/index' },
  { label: '发布商品', path: 'subpages/shop/addProduct/addProduct' },
  { label: '批量转存', path: 'subpages/shop/batchTransfer/batchTransfer' },
  { label: '自动转存', path: 'subpages/shop/autoTransfer/autoTransfer' },
  { label: '推送动态', path: 'subpages/shop/pushNewProduct/pushNewProduct' },
  { label: '装修店铺', path: 'subpages/shop/decorateShop/editShopInfo' },
  { label: '商品列表', path: 'subpages/productList/productList' },
  { label: '搜索页', path: 'subpages/search/searchPage' },
  { label: '搜索中心', path: 'subpages/search/searchCenter' },
  { label: '店铺页', path: 'subpages/user/user' },
  { label: '首页', path: 'pages/index/index' },
  { label: '我的', path: 'pages/mine/mine' },
  { label: '相册信息', path: 'subpages/mine/albuminfo/albuminfo' },
  { label: '更多数据', path: 'subpages/mine/moredata/moredata' },
  { label: '账号设置', path: 'subpages/mine/settings/settings' },
  { label: '主播认证', path: 'subpages/maincertification/maincertification' },
]

/**
 * 把 pagePaths 数组分类为：可识别的预设页面 / 自定义路径
 */
export function splitPresetAndCustom(pagePaths) {
  const presetPaths = []
  const customPaths = []
  ;(pagePaths || []).forEach((path) => {
    if (INTERCEPTABLE_PAGES.some((page) => page.path === path)) {
      presetPaths.push(path)
    } else {
      customPaths.push(path)
    }
  })
  return { presetPaths, customPaths }
}
