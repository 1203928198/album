/**
 * 店铺分类树持久化缓存
 *
 * 背景：subpages/user/user.vue 的 shopcategory() 原本只有页面内存缓存（5min TTL），
 * 每次 onLoad 都会被清空，导致「首次进店/杀进程重进」必须先等接口返回才渲染分类（即“首次秒”）。
 * 本模块把分类树结果写入 uni.setStorageSync，形成「内存 → 持久化 → 接口」三级缓存：
 *   - 命中持久化 → 立即渲染 + 后台静默刷新，零视觉延迟
 *   - 接口失败 → 回退到持久化缓存，避免空白
 *   - 装修保存成功 / 退出登录 → 主动失效
 *
 * 键格式（按店铺隔离，避免切换店铺串数据）：
 *   category_tree_user_<userId>      私有店铺（登录用户进店）
 *   category_tree_public_<shopLink>  H5 公开店铺（分享链接进店）
 */
const CATEGORY_TREE_PERSIST_TTL = 24 * 60 * 60 * 1000; // 持久化 TTL：24h
const CATEGORY_TREE_PREFIX_USER = "category_tree_user_";
const CATEGORY_TREE_PREFIX_PUBLIC = "category_tree_public_";

/**
 * 构建持久化缓存键。
 * @param {'user'|'public'} scope 私有店铺走 user，公开店铺走 public
 * @param {string} id userId 或 shopLink
 * @returns {string} storage key，id 为空时回退为 mine
 */
export function buildCategoryPersistKey(scope, id) {
  const prefix = scope === "public" ? CATEGORY_TREE_PREFIX_PUBLIC : CATEGORY_TREE_PREFIX_USER;
  return `${prefix}${id || "mine"}`;
}

/**
 * 读取持久化缓存。
 * @param {string} key buildCategoryPersistKey 生成的 key
 * @returns {{ts:number,data:{tree:Array,cacheKey:string}}|null} 命中且未过期返回条目，否则 null
 */
export function readCategoryPersistCache(key) {
  if (!key) return null;
  try {
    const entry = uni.getStorageSync(key);
    if (!entry || !entry.data || !Array.isArray(entry.data.tree)) return null;
    if (Date.now() - (entry.ts || 0) > CATEGORY_TREE_PERSIST_TTL) return null;
    return entry;
  } catch (e) {
    return null;
  }
}

/**
 * 写入持久化缓存。
 * @param {string} key buildCategoryPersistKey 生成的 key
 * @param {Array} tree 已裁剪的分类树（compactShopCategoryTree 产物）
 * @param {string} cacheKey 对应的内存缓存键，用于回填 categoryListCacheKey
 */
export function writeCategoryPersistCache(key, tree, cacheKey) {
  if (!key) return;
  try {
    uni.setStorageSync(key, {
      ts: Date.now(),
      data: { tree, cacheKey: cacheKey || "" },
    });
  } catch (e) {
    // 存储配额满 / IO 错误：吞掉，不影响主流程
  }
}

function clearCategoryCachesByPrefix(prefix) {
  try {
    const info = uni.getStorageInfoSync();
    if (info && info.keys) {
      info.keys.forEach((key) => {
        if (key.indexOf(prefix) === 0) {
          try {
            uni.removeStorageSync(key);
          } catch (e) {}
        }
      });
    }
  } catch (e) {}
}

/**
 * 清除当前登录用户持有的私有店铺分类缓存（退出登录时调用）。
 * 公开店铺（public）缓存与登录态无关，分享场景保留以维持零延迟，不在此清除。
 */
export function clearUserCategoryCache() {
  clearCategoryCachesByPrefix(CATEGORY_TREE_PREFIX_USER);
}

/**
 * 清除全部分类缓存（店主装修保存后调用，让访客下次进店拿到最新分类）。
 */
export function clearAllCategoryCaches() {
  clearCategoryCachesByPrefix(CATEGORY_TREE_PREFIX_USER);
  clearCategoryCachesByPrefix(CATEGORY_TREE_PREFIX_PUBLIC);
}

export default {
  buildCategoryPersistKey,
  readCategoryPersistCache,
  writeCategoryPersistCache,
  clearUserCategoryCache,
  clearAllCategoryCaches,
};
