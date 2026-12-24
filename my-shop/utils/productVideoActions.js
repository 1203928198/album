import { baseURL } from './BaseUrl.js';
import { getMediaType, getVideoPosterUrl } from './imageUrl.js';
import {
  IMAGE_SEARCH_REQUEST_TIMEOUT,
  buildImageSearchFormData,
  getImageSearchError,
  getImageSearchResponseError,
  hasImageSearchResult,
  navigateToImageSearchResult,
  normalizeImageSearchResponse,
  uploadImageSearchWithRetry,
  writeImageSearchResult
} from './imageSearch.js';

// 画面点击只控制操作栏；播放、暂停始终由独立中心按钮负责。
export function toggleProductVideoActionBar(page) {
  if (!page || !page.showProductVideoPlayer) return false;
  page.showProductVideoActions = !page.showProductVideoActions;
  return page.showProductVideoActions;
}

// 复用商品原入口及其登录、访客和规格逻辑，不在播放器中另做业务写入。
export async function dispatchProductVideoAction(page, action, options = {}) {
  if (!page || !page.showProductVideoPlayer) return false;
  if (action === 'download') return page.handleCurrentVideoDownload();
  if (action === 'imageSearch') return searchCurrentProductVideoCover(page, options);
  const targets = {
    share: ['handleQuickShare', [page.goodsData]],
    transfer: ['transferProduct', []],
    cart: page.showInquiryActions ? ['contactService', [true]] : ['addToCart', []],
    buy: page.showInquiryActions ? ['transferProduct', []] : ['buyNow', []],
    viewCart: ['viewCart', []]
  };
  const target = targets[action];
  if (!target || typeof page[target[0]] !== 'function') return false;
  // 原生视频覆盖层必须先卸下，规格、分享和登录弹窗才能正常接收点击。
  page.closeProductVideoPlayer({ resume: false });
  if (typeof page.$nextTick === 'function') await new Promise(resolve => page.$nextTick(resolve));
  return page[target[0]](...target[1]);
}

function downloadCover(api, url) {
  return new Promise((resolve, reject) => {
    const fail = () => reject({ videoActionMessage: '视频封面加载失败，请重试' });
    api.downloadFile({
      url,
      timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
      success(response) {
        if (response && response.statusCode === 200 && response.tempFilePath) resolve(response.tempFilePath);
        else fail();
      },
      fail
    });
  });
}

/**
 * 默认以当前视频封面搜图，不选择相册，也不把原视频作为图片上传。
 * ensureAccess 由详情页提供，必须复用登录/访客及「以图搜图」会员权益检查。
 */
export async function searchCurrentProductVideoCover(page, options = {}) {
  const api = options.runtime || (typeof uni !== 'undefined' ? uni : null);
  if (!page || !page.showProductVideoPlayer || page.isSearchingCurrentVideo || !api) return false;
  const media = page.activeVideoMedia;
  if (!media || getMediaType(media, page.uploadsrc) !== 'video') return false;
  const source = media.fileUrl;
  if (typeof source !== 'string' || !source.trim()) return false;
  const session = page.productVideoSession;
  const cover = getVideoPosterUrl({ ...media }, page.uploadsrc);
  const notify = title => api.showToast({ title, icon: 'none' });
  if (!cover) {
    notify('当前视频暂无封面，暂无法图搜');
    return false;
  }
  if (typeof options.ensureAccess !== 'function') return false;
  const isCurrent = () => page.showProductVideoPlayer && page.productVideoSession === session &&
    page.activeVideoMedia && page.activeVideoMedia.fileUrl === source;
  let loading = false;
  const finishLoading = () => {
    if (!loading) return;
    loading = false;
    api.hideLoading();
  };
  page.isSearchingCurrentVideo = true;
  try {
    if (!(await options.ensureAccess()) || !isCurrent()) return false;
    api.showLoading({ title: '正在搜索视频封面', mask: true });
    loading = true;
    const filePath = await downloadCover(api, cover);
    if (!isCurrent()) return false;
    const formData = buildImageSearchFormData({ mediaType: 'image', searchScope: 'dynamic' });
    const response = await new Promise((resolve, reject) => {
      uploadImageSearchWithRetry({
        url: options.url || baseURL + '/product/searchByImage',
        filePath,
        name: 'image',
        timeout: IMAGE_SEARCH_REQUEST_TIMEOUT,
        showLoading: false,
        header: options.header || { Authorization: 'Bearer ' + api.getStorageSync('token') },
        formData,
        success: resolve,
        fail: reject
      }, api);
    });
    if (!isCurrent()) return false;
    const result = normalizeImageSearchResponse(response);
    if (!result.ok) {
      finishLoading();
      notify(getImageSearchResponseError(result).message);
      return false;
    }
    if (!hasImageSearchResult(result)) {
      finishLoading();
      notify('未找到相似商品，可稍后重试');
      return false;
    }
    const saved = writeImageSearchResult({
      items: result.items, candidates: result.candidates, total: result.total,
      filePath, formData, page: 1, entry: 'product-video', mediaType: 'image', sourceMediaType: 'video'
    }, { storage: api });
    if (!saved) {
      finishLoading();
      notify('搜索结果缓存失败，请重试');
      return false;
    }
    finishLoading();
    page.closeProductVideoPlayer({ resume: false });
    return await navigateToImageSearchResult({ delay: 0, finishLoading: null });
  } catch (error) {
    finishLoading();
    if (isCurrent()) notify(error && error.videoActionMessage || getImageSearchError(error, '图片搜索失败，请重试').message);
    return false;
  } finally {
    finishLoading();
    page.isSearchingCurrentVideo = false;
  }
}
