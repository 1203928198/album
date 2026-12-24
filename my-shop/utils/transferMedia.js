import { getMediaType, getVideoPosterUrl, parseMediaList } from './imageUrl.js';

function decodeMediaItem(input) {
  if (typeof input !== 'string' || !input.trim().startsWith('{')) return input;
  try {
    const parsed = JSON.parse(input);
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : input;
  } catch (error) {
    return input;
  }
}

/** 保存原引用的域名、相对路径、查询参数和片段；展示地址由页面单独补全。 */
export function getTransferMediaUrl(input, uploadBase) {
  const media = decodeMediaItem(input);
  const raw = media && typeof media === 'object'
    ? media.filePath || media.fileUrl || media.url || media.src || media.path || media.image || media.img
    : media;
  if (typeof raw !== 'string' || !raw.trim()) return '';
  const value = raw.trim();
  // 本地选择器预览地址只供上传前展示，不能拼接为服务器资源引用。
  if (/^(?:wxfile|blob|file|data|content):|^_doc\//i.test(value) || /^https?:\/\/tmp\//i.test(value)) return '';
  return value;
}

function normalizeDocId(value) {
  if (typeof value === 'number') return Number.isSafeInteger(value) && value > 0 ? value : null;
  return typeof value === 'string' && /^[1-9]\d*$/.test(value.trim()) ? value.trim() : null;
}

function readDocIds(value) {
  if (Array.isArray(value)) return value;
  if (typeof value !== 'string' || !value.trim()) return [];
  try {
    const parsed = JSON.parse(value);
    return Array.isArray(parsed) ? parsed : [];
  } catch (error) {
    return [];
  }
}

/** 每个媒体独立保留，不合并视频与封面，不压缩外链对应的空docId。 */
export function normalizeTransferMedia(value, docIds = [], uploadBase, mediaTypes = []) {
  const items = parseMediaList(value);
  const ids = readDocIds(docIds);
  const types = parseMediaList(mediaTypes);
  const entries = items.map((item, index) => {
    const media = decodeMediaItem(item);
    const metadata = media && typeof media === 'object' ? media : {};
    const filePath = getTransferMediaUrl(media, uploadBase);
    const explicitType = metadata.fileType || types[index];
    const fileType = explicitType === 'video' || explicitType === 'image' ? explicitType : getMediaType(filePath, uploadBase);
    // 显式封面属于可复用资源；推导缩略图和失败默认图只用于展示。
    const referenceCover = Object.prototype.hasOwnProperty.call(metadata, 'referenceCoverUrl')
      ? metadata.referenceCoverUrl : metadata.coverUrl || metadata.videoCoverUrl || metadata.poster || metadata.thumbUrl || '';
    return {
      ...metadata,
      filePath,
      url: filePath,
      docId: normalizeDocId(metadata.docId) || (ids.length === items.length ? normalizeDocId(ids[index]) : null),
      fileType,
      referenceCoverUrl: fileType === 'video' ? getTransferMediaUrl(referenceCover, uploadBase) : ''
    };
  }).filter(item => item.filePath);
  const result = [];
  entries.forEach((entry, index) => {
    result.push(entry);
    const cover = entry.referenceCoverUrl;
    if (!entry.referenceCoverExpanded && cover && cover !== entry.filePath && getVideoPosterUrl({ fileUrl: entry.filePath, coverUrl: cover }, '') === cover
      && (!entries[index + 1] || entries[index + 1].filePath !== cover)) {
      result.push({ filePath: cover, url: cover, docId: null, fileType: 'image', referenceCoverUrl: '' });
    }
    // 已展开的源数据交给用户编辑；后续删除或排序不能再次恢复封面。
    if (cover) entry.referenceCoverExpanded = true;
  });
  return result;
}

export function buildTransferMediaState(files, uploadBase) {
  const entries = normalizeTransferMedia(files, [], uploadBase);
  const firstImage = entries.find(item => item.fileType !== 'video');
  return {
    urls: entries.map(item => item.filePath),
    docIds: entries.map(item => item.docId),
    mediaTypes: entries.map(item => item.fileType),
    mainImageDocId: firstImage ? firstImage.docId : null
  };
}
