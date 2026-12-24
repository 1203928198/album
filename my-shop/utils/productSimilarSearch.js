import baseURL from './BaseUrl.js';
import { buildImageSearchFormData, IMAGE_SEARCH_REQUEST_TIMEOUT, uploadImageSearchWithRetry,
  normalizeImageSearchResponse, hasImageSearchResult, getImageSearchResponseError,
  getImageSearchError, writeImageSearchResult, navigateToImageSearchResult } from './imageSearch.js';

// Reuse the existing image search protocol, benefit check and result page.
export async function searchProductByImage(page, source, options = {}) {
  const api = options.runtime || uni;
  if (!source || page.isSearchingSimilar || typeof options.ensureAccess !== 'function') return false;
  const epoch = Number(api.getStorageSync('__account_epoch__') || 0);
  const current = () => epoch === Number(api.getStorageSync('__account_epoch__') || 0);
  page.isSearchingSimilar = true;
  let loading = false;
  try {
    if (!(await options.ensureAccess()) || !current()) return false;
    api.showLoading({title:'正在搜索同款',mask:true}); loading = true;
    const filePath = await new Promise((resolve,reject) => api.downloadFile({url:source,timeout:IMAGE_SEARCH_REQUEST_TIMEOUT,
      success:r => r.statusCode === 200 && r.tempFilePath ? resolve(r.tempFilePath) : reject(new Error('商品图片加载失败')),
      fail:reject}));
    if (!current()) return false;
    const formData = buildImageSearchFormData({mediaType:'image',searchScope:'dynamic'});
    const token = String(api.getStorageSync('token') || '');
    const response = await new Promise((resolve,reject) => uploadImageSearchWithRetry({
      url:baseURL+'/product/searchByImage',filePath,name:'image',formData,timeout:IMAGE_SEARCH_REQUEST_TIMEOUT,
      showLoading:false,header:{Authorization:token.startsWith('Bearer ') ? token : 'Bearer '+token},success:resolve,fail:reject
    },api));
    if (!current()) return false;
    const result = normalizeImageSearchResponse(response);
    if (!result.ok) throw new Error(getImageSearchResponseError(result).message);
    if (!hasImageSearchResult(result)) throw new Error('未找到相似商品，可换张图片重试');
    if (!writeImageSearchResult({items:result.items,candidates:result.candidates,total:result.total,filePath,formData,
      page:1,entry:'product-similar',mediaType:'image',sourceMediaType:'image'}, {storage:api})) throw new Error('搜索结果缓存失败，请重试');
    api.hideLoading(); loading = false;
    return await navigateToImageSearchResult({delay:0,finishLoading:null});
  } catch(e) {
    if (current()) api.showToast({title:e.message || getImageSearchError(e,'搜索失败，请重试').message,icon:'none'});
    return false;
  } finally { if (loading) api.hideLoading(); page.isSearchingSimilar = false; }
}
