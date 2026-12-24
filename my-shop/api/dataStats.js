/**
 * 店铺数据统计相关 API（小程序端「我的 → 其他 → 店铺统计」）
 *
 * 数据全部为「当前登录用户本人」视角，后端不接受 userId 入参。
 * 页面为纯统计看板：概览统计 + 新品/更新 + 人气检查（我的粉丝 / 人气值 / 人气基数 / 今日动态）
 * + 分类分布。
 */

import baseUrl from '@/utils/BaseUrl'

function authHeader() {
  return { 'Authorization': uni.getStorageSync('token') || '' }
}

/**
 * 店铺统计概览
 *
 * 返回结构（全部数据来自 ES，后端不查业务库）：
 *   { esAvailable, shopStatAvailable, productEsAvailable, categoryAvailable, degraded, syncTime,
 *     overview: { newProductNum, productTotal, productTotalEs, dynamicNum,
 *                 popularity, popularityBase, displayPopularity, fansCount },
 *     freshness: { newToday, new7d, new30d, updatedToday, updated7d, updated30d },
 *     categories: [{ id, name, productCount }],
 *     warnings: [] }
 *
 * 统计各指标已由 Canal binlog 链路秒级同步到 ES（shop_stat / user_follow），
 * 但接口侧仍有 10 秒概览缓存（stale-while-revalidate）。
 *
 * @param {Object} [options]
 * @param {boolean} [options.refresh=false] true = 跳过概览缓存并同步重建（下拉刷新 / 手动刷新用）。
 *        不传时缓存过期后后端会先返回旧值再后台刷新，用户可能刷两次才看到最新值。
 * @returns {Promise<Object>} 后端 Result 对象（{ code, data, message }）
 */
export function getShopStatsOverview(options = {}) {
  const refresh = !!(options && options.refresh)
  const query = refresh ? '?refresh=true' : ''
  return new Promise((resolve, reject) => {
    uni.request({
      url: `${baseUrl}/user/seller/shop-stats/overview${query}`,
      method: 'GET',
      showLoading: false,
      header: authHeader(),
      success: (res) => resolve(res.data),
      fail: (err) => reject(err)
    })
  })
}
