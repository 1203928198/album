import {normalizeImageUrl} from '@/utils/imageUrl.js';

export default {
  // URL 只能作为值保存；作为对象键会被小程序 setData 拆成含域名的属性路径。
  data() { return {failedBadgeImages:[]}; },
  methods: {
    badgeImageSource(value, fallback = '') {
      const raw = typeof value === 'string' ? value.trim() : '';
      const url = raw.startsWith('/static/') ? raw : raw ? normalizeImageUrl(raw) : '';
      if (url && !this.failedBadgeImages.includes(url)) return url;
      return fallback && !this.failedBadgeImages.includes(fallback) ? fallback : '';
    },
    onBadgeImageError(value, fallback = '') {
      const url = this.badgeImageSource(value, fallback);
      if (url && !this.failedBadgeImages.includes(url)) this.failedBadgeImages.push(url);
    }
  }
};
