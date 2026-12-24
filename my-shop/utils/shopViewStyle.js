/**
 * 需求11.1「链接店铺增加风格2（档口批发）」
 *
 * 商家在「相册网址 shopLink.vue」里选择客户访问店铺首页的风格：
 *   - 'classic'：经典（沿用商家在店铺页选择的展示方式，瀑布流/商城/朋友圈/列表等原逻辑）
 *   - 'stall'  ：档口批发风格（按 货号/颜色/尺码/价格 的行式表格看货）
 *
 * 存储约定：
 *   - 前端本地偏好 key 前缀：shop_view_style（按店主 userId 隔离，避免多店铺互相污染）
 *   - 服务端“尽力同步”：通过既有 POST /shop/update { theme } 写入（theme 为后端自由字符串字段，
 *     客户访问 user.vue 时经 shopHome.theme -> shopTheme.base 解析出 stall 档口视图，跨端生效）
 *
 * 说明：后端 sys_user_pref.preview-style 会被 PreviewStyleEnum 归一化成
 * waterfall/shoujihao/moments/list，不能承载 'stall'；good-detail-style 仅 style1/style2，
 * 所以档口偏好不写入这两类接口，本地为主 + shop.theme 尽力同步。
 */
const BASE_KEY = "shop_view_style";
const PREV_THEME_KEY = "shop_view_style_prev_theme";
const STALL_BASES = ["stall", "dangkou"];

/** 统一偏好取值：'classic' | 'stall' */
export function normalizeShopViewStyle(value) {
  const text = value === undefined || value === null ? "" : String(value).trim().toLowerCase();
  return text === "stall" || text === "dangkou" ? "stall" : "classic";
}

/** shopHome.theme 第一段是否是档口主题（stall / dangkou） */
export function themeBaseIsStall(themeBase) {
  const base = themeBase === undefined || themeBase === null ? "" : String(themeBase).trim().toLowerCase();
  return STALL_BASES.indexOf(base) >= 0;
}

/** 读取店主 userId 的档口偏好（读不到时默认 classic） */
export function readShopViewStyle(ownerUserId) {
  try {
    const suffix = ownerUserId ? String(ownerUserId) : "mine";
    const v = uni.getStorageSync(`${BASE_KEY}_${suffix}`);
    if (v === undefined || v === null || v === "") {
      const legacy = uni.getStorageSync(BASE_KEY);
      if (legacy !== undefined && legacy !== null && legacy !== "") return normalizeShopViewStyle(legacy);
      return "classic";
    }
    return normalizeShopViewStyle(v);
  } catch (e) {
    return "classic";
  }
}

/** 写店主 userId 的档口偏好（同时写不带后缀的兼容 key） */
export function saveShopViewStyle(ownerUserId, value) {
  const normalized = normalizeShopViewStyle(value);
  try {
    const suffix = ownerUserId ? String(ownerUserId) : "mine";
    uni.setStorageSync(`${BASE_KEY}_${suffix}`, normalized);
    // 老逻辑（同设备只经营一个店）仍可读到
    uni.setStorageSync(BASE_KEY, normalized);
  } catch (e) {
    /* ignore */
  }
  return normalized;
}

/** 进入档口前记录原主题，切回经典时恢复，避免覆盖商家原有的商城/朋友圈主题 */
export function savePrevShopTheme(ownerUserId, themeBase) {
  try {
    const suffix = ownerUserId ? String(ownerUserId) : "mine";
    uni.setStorageSync(`${PREV_THEME_KEY}_${suffix}`, themeBase ? String(themeBase).trim() : "");
  } catch (e) {
    /* ignore */
  }
}

export function readPrevShopTheme(ownerUserId) {
  try {
    const suffix = ownerUserId ? String(ownerUserId) : "mine";
    const v = uni.getStorageSync(`${PREV_THEME_KEY}_${suffix}`);
    return v === undefined || v === null ? "" : String(v).trim();
  } catch (e) {
    return "";
  }
}

/** 取 shopHome.theme / shop.theme 的第一段 base */
export function extractThemeBase(rawTheme) {
  const raw = rawTheme === undefined || rawTheme === null ? "" : String(rawTheme).trim();
  if (!raw) return "";
  if (!raw.includes("|")) return raw;
  const base = raw.split("|")[0].trim();
  return base || "";
}
