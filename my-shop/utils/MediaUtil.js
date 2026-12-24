
// 定义图片后缀
const imageExts = ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'svg', 'ico', 'tiff', 'psd'];

// 定义视频后缀
const videoExts = ['mp4', 'avi', 'mov', 'm4v', 'mkv', 'webm', 'rmvb', 'rm', 'flv', 'm3u8', 'wmv', '3gp'];

/**
 * 判断 URL 是否为图片或视频
 * @param {String} url - 资源链接
 * @returns {String} - 返回 'image', 'video', 或 'other'
 */
export function checkUrlMediaType(url) {
  if (!url || typeof url !== 'string') return 'other';
  // 截帧接口返回图片，即使原文件路径仍以视频扩展名结尾。
  if (/[?&](ci-process=snapshot|x-oss-process=video(?:\/|%2f)snapshot)(?:[,&/]|$)/i.test(url.split('#')[0])) return 'image';

  // 只判断真实路径后缀，视频地址里的 poster=xxx.jpg 不是图片资源。
  const pathname = url.split(/[?#]/)[0].toLowerCase();
  const extension = pathname.match(/\.([a-z0-9]+)$/);
  const ext = extension ? extension[1] : '';
  
  // 1. 判断图片
  if (imageExts.includes(ext)) {
    return 'image';
  }

  // 2. 判断视频
  if (videoExts.includes(ext) || /\/videos?\//.test(pathname)) {
    return 'video';
  }

  return 'other';
}

/**
 * 整理图片URL列表
 * 
 * @param {Object} imageList url列表
 */
export function clearupImageList(imageList) {

	for (let i = 0;i < imageList.length - 1; i++) {
		const imgUrl = imageList[i]
		
		// 来自 xcimg.szwego.com 的视频
		if (imgUrl.includes('xcimg.szwego.com') && checkUrlMediaType(imgUrl) === 'video') {
			
			// 找到下一条记录
			const nextImgUrl = imageList[i + 1]
			
			// 下一条记录为 来自 xcimg.szwego.com 的图片 移除下一条记录
			if (nextImgUrl.includes('xcimg.szwego.com') && checkUrlMediaType(nextImgUrl) === 'image') {
				imageList.splice(i + 1, 1);
			}
		}
	}
}

