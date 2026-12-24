// 视频元数据和 play 回调都早于首帧；只有播放进度或可靠首帧事件可以移除白色遮罩。
export const VIDEO_LOADING_TIMEOUT_MS = 20000;

export function createVideoLoadingState(now = Date.now()) {
  return { status: 'loading', hasFrame: false, startedAt: now, attempt: 0, error: '' };
}

export function reduceVideoLoadingState(state, event, detail = {}, now = Date.now()) {
  const current = state || createVideoLoadingState(now);
  if (event === 'retry') {
    return { ...createVideoLoadingState(now), attempt: current.attempt + 1 };
  }
  // 失败后保留错误提示，等待用户明确重试，避免迟到事件让提示反复闪烁。
  if (current.status === 'error') return current;
  if (event === 'frame' || (event === 'timeupdate' && Number(detail.currentTime) > 0)) {
    return { ...current, hasFrame: true, status: 'playing', error: '' };
  }
  if (event === 'waiting') {
    return { ...current, status: 'buffering', startedAt: current.status === 'buffering' ? current.startedAt : now };
  }
  if (event === 'play') return { ...current, status: current.hasFrame ? 'playing' : 'loading',
    startedAt: current.hasFrame ? current.startedAt : now };
  if (event === 'pause' || event === 'ended') return { ...current, status: 'paused' };
  if (event === 'error') return { ...current, status: 'error', error: '视频加载失败，点击重试' };
  if (event === 'timeout' && (current.status === 'loading' || current.status === 'buffering') &&
      now - current.startedAt >= VIDEO_LOADING_TIMEOUT_MS) {
    return { ...current, status: 'error', error: '视频加载超时，点击重试' };
  }
  return current;
}

export function shouldCoverVideo(state) {
  return !state || !state.hasFrame;
}
