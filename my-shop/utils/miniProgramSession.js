// #ifdef MP-WEIXIN
// App 启动、页面首次进入和 HTTP 401 共用一次微信静默登录。
let loginHandler = null;
let pendingLogin = null;
let failedAt = 0;
let failedEpoch = -1;
const epoch = () => Number(uni.getStorageSync('__account_epoch__') || 0);
const tokenValue = value => String(value || '').replace(/^Bearer\s+/i, '');

export function registerMiniProgramSilentLogin(handler) { loginHandler = handler; }

export function canMiniProgramSilentLogin() {
  return !['account', 'phone'].includes(uni.getStorageSync('loginMethod'));
}

export function rejectMiniProgramSession(rejectedToken) {
  if (tokenValue(uni.getStorageSync('token')) !== tokenValue(rejectedToken)) return;
  uni.removeStorageSync('token');
  failedAt = Date.now(); failedEpoch = epoch();
  uni.$emit('MINI_PROGRAM_SESSION_SETTLED', { authenticated: false });
}

export function hasMiniProgramSession() {
  const token = tokenValue(uni.getStorageSync('token'));
  if (!token) return false;
  try {
    const parts = token.split('.');
    if (parts.length !== 3) return true; // 非 JWT 交由后端 401 判断。
    let payload = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    while (payload.length % 4) payload += '=';
    const buffer = uni.base64ToArrayBuffer(payload);
    const text = Array.from(new Uint8Array(buffer), byte => String.fromCharCode(byte)).join('');
    const exp = Number(JSON.parse(text).exp);
    return !Number.isFinite(exp) || Date.now() < exp * 1000;
  } catch (e) { return true; }
}

export function ensureMiniProgramSession({ force = false, rejectedToken = '' } = {}) {
  const token = uni.getStorageSync('token');
  // 旧请求的 401 不能清掉另一条请求刚取得的新 token。
  if (hasMiniProgramSession() && (!force || (rejectedToken && tokenValue(token) !== tokenValue(rejectedToken)))) return Promise.resolve(true);
  if (pendingLogin) return pendingLogin;
  if (!canMiniProgramSilentLogin()) return Promise.resolve(false);
  if (failedEpoch === epoch() && Date.now() - failedAt < 15000) return Promise.resolve(false);
  if (!loginHandler) return Promise.resolve(false);

  const startedEpoch = epoch();
  uni.removeStorageSync('token');
  uni.setStorageSync('__silent_login_in_progress__', true);
  // 先建立 Promise，再通知页面，避免事件处理中的重入发起第二次登录。
  pendingLogin = Promise.resolve().then(() => loginHandler()).then(ok => {
    return !!ok && startedEpoch === epoch() && hasMiniProgramSession();
  }).catch(() => false).then(authenticated => {
    pendingLogin = null;
    uni.removeStorageSync('__silent_login_in_progress__');
    if (startedEpoch !== epoch()) return false;
    failedAt = authenticated ? 0 : Date.now();
    failedEpoch = authenticated ? -1 : startedEpoch;
    uni.$emit('MINI_PROGRAM_SESSION_SETTLED', { authenticated });
    return authenticated;
  });
  uni.$emit('MINI_PROGRAM_SESSION_PENDING');
  return pendingLogin;
}

uni.$on('AUTH_READY', () => { failedAt = 0; failedEpoch = -1; });
// #endif
