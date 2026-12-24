import { parseSpec } from './validate.js';
import { uploadUrl } from './BaseUrl';

/**
 * COS图片处理参数（数据万象）
 * 通过URL参数实现服务端缩略图，无需额外生成
 */
const COS_THUMB = {
  small: '?imageMogr2/thumbnail/200x/format/webp/quality/75',
  medium: '?imageMogr2/thumbnail/400x/format/webp/quality/80',
  large: '?imageMogr2/thumbnail/800x/format/webp/quality/85',
};

/**
 * 判断是否为COS图片URL（可追加处理参数）
 */
function isCosImageUrl(url) {
  if (!url || typeof url !== 'string') return false;
  return url.includes('.myqcloud.com/') || url.includes('.cos.');
}

/**
 * 图片处理工具类
 */
export const imageUtil = {
  /**
   * 解析规格列表JSON字符串
   * @param {string} specList - JSON格式的规格列表字符串
   * @returns {Array} 解析后的数组
   */
  parseSpecList(specList) {
    return parseSpec(specList) || [];
  },

  /**
   * 获取图片的完整URL
   * @param {string} img - 图片路径
   * @returns {string} 完整的图片URL
   */
  getImageUrl(img) {
    if (!img) return '';
    // 如果已经是完整URL则直接返回
    if (img.startsWith('http://') || img.startsWith('https://')) {
      return img;
    }
    return `${uploadUrl}${img.replace(/\/uploads\//g, '')}`;
  },

  getUserAvatar(item, fallback = '') {
    if (!item) return fallback;
    if (typeof item === 'string') return this.getImageUrl(item) || fallback;
    const raw = item.avatarUrl
      || item.userAvatar
      || item.otherUserAvatar
      || item.sellerAvatarName
      || item.avatarName
      || item.avatar
      || '';
    return this.getImageUrl(raw) || fallback;
  },

  /**
   * 预览图片数组
   * @param {Array} urls - 图片URL数组
   * @param {number} currentIndex - 当前预览的图片索引
   */
  previewImageArr(urls, currentIndex = 0) {
    // 确保urls是数组
    const urlArray = Array.isArray(urls) ? urls : [];
    
    // 转换为完整URL（预览用原图，不加缩略参数）
    const fullUrls = urlArray.map(url => {
      if (url && (url.startsWith('http://') || url.startsWith('https://'))) {
        return url;
      }
      return this.getImageUrl(url);
    });
    
    if (fullUrls.length > 0) {
      uni.previewImage({
        urls: fullUrls,
        current: fullUrls[currentIndex] || fullUrls[0],
        fail: err => console.error('❌ 预览失败原因:', err)
      });
    }
  },

  /**
   * 获取缩略图URL（COS数据万象）
   * @param {string} img - 图片路径
   * @param {string} size - 尺寸: 'small'(200px) | 'medium'(400px) | 'large'(800px)
   * @returns {string} 带缩略参数的URL
   */
  getThumbUrl(img, size = 'medium') {
    const fullUrl = this.getImageUrl(img);
    if (!fullUrl) return '';
    if (!isCosImageUrl(fullUrl)) return fullUrl;
    const suffix = COS_THUMB[size] || COS_THUMB.medium;
    return fullUrl.split('?')[0] + suffix;
  },

  /**
   * 获取商品列表缩略图（200px webp）
   */
  getListThumb(img) {
    return this.getThumbUrl(img, 'small');
  },

  /**
   * 获取商品详情图（800px webp）
   */
  getDetailThumb(img) {
    return this.getThumbUrl(img, 'large');
  }
};

export default imageUtil;