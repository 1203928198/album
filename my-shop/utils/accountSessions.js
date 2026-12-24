import baseURL from './BaseUrl.js';

const PREFIX = 'saved_accounts_v1:' + encodeURIComponent(baseURL);
const SNAPSHOT = PREFIX + ':snapshot:';
const CORE = ['token', 'id', 'userId', 'userInfo', 'loginMethod', '__known_user__', 'hasPhone', 'hasWechat', 'chat_enabled', '__search_page_history__', '__image_search_result__', '__productBatchSelection__', '__shop_pending_published_product__', '__shop_product_change__', '__shop_bg_updated__', '__album_last_publish_marker__', '__album_last_publish_media_marker__', 'paymentSettings', 'shippingRule', 'mailBoxSearchHistory', 'merchant_bill_new_product', 'merchant_bill_sender', 'my_referral_code', 'notify_switches', 'signature_draft', 'signature_draft_time', 'vip_expire_no_remind', 'ai_settings', 'lastVerifiedTime'];
const isPrivate = key => !/password|sms.?code|verification/i.test(key) && (CORE.includes(key) || /^(mine_|shop_|user_|cart|order_|chat_|address_|category_|shop_view_|product_|moved_|dy_tab_cache_|__silent_login|__known_user)/.test(key));

export function readSavedAccounts(storage = uni) {
  const value = storage.getStorageSync(PREFIX);
  return Array.isArray(value) ? value.filter(x => x && x.id) : [];
}

export function rememberCurrentAccount(storage = uni) {
  const user = storage.getStorageSync('userInfo') || {};
  const id = String(storage.getStorageSync('id') || user.userId || user.id || '');
  const token = storage.getStorageSync('token');
  if (!id || !token) return null;
  const keys = storage.getStorageInfoSync ? storage.getStorageInfoSync().keys : CORE;
  const snapshot = {};
  keys.filter(isPrivate).forEach(key => { snapshot[key] = storage.getStorageSync(key); });
  // Store only already-held session data, never passwords or SMS verification codes.
  delete snapshot.password;
  const account = { id, token, nickname: user.nickname || user.username || '未命名账号',
    avatarUrl: user.avatarUrl || user.userAvatar || '', loginMethod: storage.getStorageSync('loginMethod') || '', updatedAt: Date.now() };
  const accounts = readSavedAccounts(storage).filter(x => String(x.id) !== id);
  accounts.unshift(account);
  storage.setStorageSync(SNAPSHOT + id, snapshot);
  storage.setStorageSync(PREFIX, accounts);
  return account;
}

export function clearAccountContext(storage = uni) {
  const keys = storage.getStorageInfoSync ? storage.getStorageInfoSync().keys : CORE;
  keys.filter(isPrivate).forEach(key => storage.removeStorageSync(key));
  storage.setStorageSync('__account_epoch__', Number(storage.getStorageSync('__account_epoch__') || 0) + 1);
  if (storage.$emit) storage.$emit('ACCOUNT_CONTEXT_CHANGED');
}

export function activateSavedAccount(account, profile, storage = uni) {
  if (!account || !account.id || !account.token) throw new Error('账号已过期，请重新登录');
  const profileId = String(profile && (profile.userId || profile.id) || '');
  if (profileId !== String(account.id)) throw new Error('账号信息不匹配，请重新登录');
  rememberCurrentAccount(storage);
  const snapshot = storage.getStorageSync(SNAPSHOT + account.id) || {};
  clearAccountContext(storage);
  Object.keys(snapshot).filter(isPrivate).forEach(key => storage.setStorageSync(key, snapshot[key]));
  storage.setStorageSync('token', account.token);
  storage.setStorageSync('id', account.id);
  storage.setStorageSync('userInfo', profile);
  storage.setStorageSync('loginMethod', account.loginMethod || 'account');
  storage.setStorageSync('__known_user__', true);
  rememberCurrentAccount(storage);
}

export function invalidateSavedAccount(id, storage = uni) {
  const accounts = readSavedAccounts(storage);
  accounts.forEach(x => { if (String(x.id) === String(id)) x.token = ''; });
  storage.setStorageSync(PREFIX, accounts);
  const snapshot = storage.getStorageSync(SNAPSHOT + id);
  if (snapshot) { delete snapshot.token; storage.setStorageSync(SNAPSHOT + id, snapshot); }
}

export function removeSavedAccount(id, storage = uni) {
  if (String(storage.getStorageSync('id')) === String(id)) throw new Error('请先切换账号，再移除当前账号');
  storage.setStorageSync(PREFIX, readSavedAccounts(storage).filter(x => String(x.id) !== String(id)));
  storage.removeStorageSync(SNAPSHOT + id);
}
