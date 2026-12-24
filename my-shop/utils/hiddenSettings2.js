const storagePrefix = '__hidden_settings2__';
export const hiddenSettings2Keys = ['hasVideo', 'minImages', 'maxImages', 'hasPriceText', 'textOnly'];
export const defaultHiddenSettings2 = () => ({hasVideo:'', minImages:'', maxImages:'', hasPriceText:'', textOnly:''});

export function hiddenSettings2Account() {
  if (!uni.getStorageSync('token')) return '';
  const profile = uni.getStorageSync('userInfo') || {};
  return String(uni.getStorageSync('id') || profile.id || profile.userId || '');
}

export function normalizeHiddenSettings2(value = {}) {
  const result = defaultHiddenSettings2();
  for (const key of ['hasVideo', 'hasPriceText']) {
    const raw = value[key] == null ? '' : String(value[key]);
    if (!['', 'true', 'false'].includes(raw)) throw new Error('请选择有效的筛选条件');
    result[key] = raw;
  }
  result.textOnly = value.textOnly === true || value.textOnly === 'true' ? 'true' : '';
  if (result.textOnly === 'true') {
    // 纯文案已限定无图片、无视频，清掉相互矛盾的媒体条件。
    result.hasVideo = '';
    return result;
  }
  for (const key of ['minImages', 'maxImages']) {
    const raw = value[key] == null ? '' : String(value[key]).trim();
    if (raw && (!/^\d+$/.test(raw) || Number(raw) > 1000)) throw new Error('图片数量请输入0至1000的整数');
    result[key] = raw ? String(Number(raw)) : '';
  }
  if (result.minImages !== '' && result.maxImages !== '' && Number(result.minImages) > Number(result.maxImages)) {
    throw new Error('最少张数不能大于最多张数');
  }
  return result;
}

export function readHiddenSettings2() {
  try {
    const account = hiddenSettings2Account();
    return account ? normalizeHiddenSettings2(uni.getStorageSync(storagePrefix + account) || {}) : defaultHiddenSettings2();
  } catch (e) { return defaultHiddenSettings2(); }
}

export function saveHiddenSettings2(value, account) {
  if (!account || account !== hiddenSettings2Account()) throw new Error('登录账号已变化，请重新打开设置');
  const normalized = normalizeHiddenSettings2(value);
  uni.setStorageSync(storagePrefix + account, normalized);
  return normalized;
}

/** 只刷新原本支持这四项内容筛选的文字列表；日期、来源、标签继续由各页面管理。 */
export function createHiddenSettings2Mixin(reload, waitForLoading = false) {
  function refresh() {
    if (this._hiddenSettings2Disposed) return;
    if (waitForLoading && this.loading) { this._hiddenSettings2ReloadPending = true; return; }
    this._hiddenSettings2ReloadPending = false;
    reload.call(this);
  }
  return {
    data() { return {hiddenSettings2: readHiddenSettings2()}; },
    onShow() {
      const next = readHiddenSettings2();
      if (JSON.stringify(next) === JSON.stringify(this.hiddenSettings2)) return;
      this.hiddenSettings2 = next;
      if (this.resultMode === 'image' || this.imageSearchMode) return;
      this.$nextTick(() => refresh.call(this));
    },
    watch: waitForLoading ? {loading(value) {
      if (!value && this._hiddenSettings2ReloadPending) refresh.call(this);
    }} : {},
    onUnload() { this._hiddenSettings2Disposed = true; },
    beforeDestroy() { this._hiddenSettings2Disposed = true; }
  };
}

export function withoutHiddenSettings2(form = {}) {
  const result = {...form};
  hiddenSettings2Keys.forEach(key => { delete result[key]; });
  return result;
}

