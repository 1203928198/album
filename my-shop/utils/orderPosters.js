import {baseURL} from '@/utils/BaseUrl';
import {normalizeImageUrl, getMediaType, getVideoPosterUrl} from '@/utils/imageUrl.js';

const fallback = '/static/default-product.jpg';
export function getOrderPoster(input, apiBase = baseURL) {
  let media = input;
  if (typeof media === 'string' && /^[\[{]/.test(media.trim())) {
    try { media = JSON.parse(media); } catch(e) { return fallback; }
  }
  if (Array.isArray(media)) media = media[0];
  const raw = typeof media === 'object' && media ? media.url || media.fileUrl || media.imageUrl || media.src || media.filePath : media;
  const url = normalizeImageUrl(raw);
  if (!url) return fallback;
  if (getMediaType(media || url) === 'video') return getVideoPosterUrl(media || url) || fallback;
  if (/\.gif(?:[?#]|$)/i.test(url)) {
    const cover = media && typeof media === 'object' && (media.poster || media.coverUrl || media.thumbnailUrl);
    if (cover && !/\.gif(?:[?#]|$)/i.test(cover) && getMediaType(cover) !== 'video') return normalizeImageUrl(cover);
    // 本地GIF只取静态JPEG首帧，走API域名而不是缺少缩略图路由的图片CDN。
    const local = url.match(/^https?:\/\/[^/]+\/(?:api\/)?files\/(images\/[^?#]+)(?:[?#].*)?$/i);
    if (local && /^https?:\/\//i.test(apiBase || '')) return apiBase.replace(/\/$/,'') + '/files/thumb/160/' + local[1];
    return fallback; // 无可信静态封面的外部动图不直接放进订单列表播放。
  }
  return url;
}

export default {
  data() { return {orderPosterErrors:{}}; },
  methods: {
    orderPoster(input) {
      const url = getOrderPoster(input);
      if (!this.orderPosterErrors[url]) return url;
      return this.orderPosterErrors[fallback] ? '' : fallback;
    },
    onOrderPosterError(input) {
      const url = this.orderPoster(input);
      if (url) this.$set(this.orderPosterErrors,url,true);
    }
  }
};
