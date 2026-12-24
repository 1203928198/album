// #ifdef APP-PLUS
// 发布格子的会话内预览；不改上传文件，也不把临时封面写入商品媒体字段。
export function isAppPreviewLocalPath(value) {
  return /^(?:file|content|wxfile):\/\//i.test(value || '') ||
    /^_(?:doc|www|documents|downloads)\//i.test(value || '') ||
    /^\/(?:tmp|var|private|storage|sdcard|data)\//i.test(value || '');
}

export function createAppPublishPreviewQueue(onReady) {
  const pending = [], attempted = new Set(), owned = new Map();
  let paused = false, disposed = false, running = false, current = null;

  function removeTemp(path, source) {
    if (!path || path === source || !isAppPreviewLocalPath(path)) return;
    try {
      plus.io.resolveLocalFileSystemURL(path, entry => entry.remove(() => {}, () => {}), () => {});
    } catch (e) { /* 运行时已退出或临时文件已被系统清理。 */ }
  }

  function request(signal, invoke, resultPath, timeout = 5000) {
    return new Promise(resolve => {
      let settled = false;
      const finish = result => {
        if (settled) {
          if (resultPath) removeTemp(resultPath(result), signal.source);
          return;
        }
        settled = true;
        clearTimeout(timer);
        signal.cancel = null;
        const path = resultPath && resultPath(result);
        if (path && path !== signal.source && isAppPreviewLocalPath(path)) {
          owned.set(path, { id: signal.id, source: signal.source });
        }
        resolve(result);
      };
      const timer = setTimeout(() => finish(null), timeout);
      signal.cancel = () => finish(null);
      try { invoke(result => finish(result), () => finish(null)); } catch (e) { finish(null); }
    });
  }

  async function makePreview(job, signal) {
    if (job.fileType === 'video') {
      // 新版 App 返回 thumbTempFilePath；旧基座返回空值时使用服务端封面兜底。
      const info = await request(signal, (success, fail) =>
        uni.getVideoInfo({ src: job.source, success, fail }), result => result && result.thumbTempFilePath);
      const path = info && info.thumbTempFilePath;
      return path && path !== job.source && isAppPreviewLocalPath(path) ? path : '';
    }
    // 动图保留动画；缩略图仅用于静态图片格子。
    if (/\.gif(?:[?#]|$)/i.test(job.source)) return job.source;
    const info = await request(signal, (success, fail) =>
      uni.getImageInfo({ src: job.source, success, fail }), null, 3000);
    if (!signal.active || !info || !(info.width > 0 && info.height > 0)) return '';
    const scale = Math.min(1, 400 / Math.max(info.width, info.height));
    if (scale === 1) return job.source;
    const result = await request(signal, (success, fail) => uni.compressImage({
      src: job.source, quality: 78,
      width: Math.max(1, Math.round(info.width * scale)) + 'px',
      height: Math.max(1, Math.round(info.height * scale)) + 'px', success, fail
    }), value => value && value.tempFilePath);
    return result && isAppPreviewLocalPath(result.tempFilePath) ? result.tempFilePath : '';
  }

  async function drain() {
    if (running || paused || disposed) return;
    running = true;
    try {
      while (pending.length && !paused && !disposed) {
        const job = pending.shift();
        const signal = current = { id: job.id, source: job.source, active: true, cancel: null };
        let path = '';
        try { path = await makePreview(job, signal); } catch (e) { /* 原图/服务端封面继续可用。 */ }
        if (signal.active && !paused && !disposed) onReady(job, path);
        current = null;
      }
    } finally { running = false; }
  }

  function pause() {
    paused = true;
    pending.length = 0;
    attempted.clear();
    if (current) {
      current.active = false;
      if (current.cancel) current.cancel();
    }
  }

  return {
    enqueue(file) {
      const source = file && file.localPath;
      if (paused || disposed || !isAppPreviewLocalPath(source)) return false;
      const key = file.uuid + ':' + source;
      if (attempted.has(key)) return false;
      attempted.add(key);
      pending.push({ id: file.uuid, source, fileType: file.fileType });
      drain();
      return true;
    },
    pause,
    resume() { if (!disposed) { paused = false; drain(); } },
    remove(id) {
      for (let i = pending.length - 1; i >= 0; i--) if (pending[i].id === id) pending.splice(i, 1);
      if (current && current.id === id) { current.active = false; if (current.cancel) current.cancel(); }
      owned.forEach((file, path) => {
        if (file.id === id) { removeTemp(path, file.source); owned.delete(path); }
      });
    },
    dispose() {
      disposed = true;
      pause();
      owned.forEach((file, path) => removeTemp(path, file.source));
      owned.clear();
    }
  };
}
// #endif
