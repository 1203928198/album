import { Store, createStore } from 'vuex'
import { getAuthInfo } from '@/api'

// ==================== 管理端登录时效：以后端为准，前端不得写死 ====================
// 历史问题（甲方 2026-09 反馈"隔一会访问管理端还是需要重新登录"）：
//   后端「管理端登录时效永久」是靠 jwt.admin-expiration = 3153600000000（100 年）签发的
//   （javaitem/application.yml → JwtUtil.generateAdminToken），但本文件此前把过期时间硬编码为
//   expirationTime = 12 * 60 * 60 * 1000（12 小时），于是后端给的 100 年 token 被前端这 12 小时提前掐断：
//   App.vue onMounted → checkLoginStatus 一旦判定"过期"就 CLEAR_LOGIN_STATE 并跳 /login。
//   该硬编码现已删除，改为按下面优先级取「后端口径」：
//   1) 登录响应 / 用户信息里若带后端下发的过期字段（expiresIn / expire / expireAt / tokenExpire ...）→ 直接用；
//   2) 否则解析后端签发的 JWT 自身的 exp 声明（后端按 jwt.admin-expiration 写入，管理端当前 = 100 年）
//      → 这就是后端为该 token 签发的真实过期时间；
//   3) 两者都拿不到（不是 JWT / 解析失败）→ 返回 null，即「不做本地过期判断」，
//      登录态是否失效完全由后端接口决定（HTTP 401 → 清登录态 + 跳登录页，见 src/utils/request.js）。
// 注意：判定过期只影响"是否提前踢回登录页"，真正的安全边界始终是后端 401，前端不做越权放行。
const SERVER_EXPIRE_IN_FIELDS = ['expiresIn', 'expires_in', 'expireIn'] // 相对时长
const SERVER_EXPIRE_AT_FIELDS = ['expire', 'expireAt', 'expiresAt', 'tokenExpire', 'tokenExpireAt', 'exp'] // 绝对时间点

/**
 * 安全读取 localStorage 里的 userInfo。
 * 历史实现直接 `localStorage.getItem('userInfo') || null` 把字符串塞进 state，
 * 导致 getter 里 `state.userInfo?.username` 恒为 undefined；而 localStorage 数据损坏时
 * JSON.parse 又会抛异常。这里统一解析为对象，异常/缺失一律回退 null。
 */
function readCachedUserInfo() {
	try {
		const raw = localStorage.getItem('userInfo')
		if (!raw) return null
		const parsed = JSON.parse(raw)
		return parsed && typeof parsed === 'object' ? parsed : null
	} catch (e) {
		return null
	}
}

/** 解析 JWT payload（base64url → JSON）；失败返回 null。只读 exp/iat，不做签名校验（签名由后端负责） */
function decodeJwtPayload(token) {
  if (!token || typeof token !== 'string') return null
  const parts = token.replace(/^Bearer\s+/i, '').split('.')
  if (parts.length < 2) return null
  try {
    let base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/')
    while (base64.length % 4 !== 0) base64 += '='
    const json = decodeURIComponent(
      atob(base64)
        .split('')
        .map(c => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join('')
    )
    return JSON.parse(json)
  } catch (e) {
    console.warn('[登录时效] JWT payload 解析失败，本次不做本地过期判断（由后端 401 决定）：', e)
    return null
  }
}

/** 秒/毫秒自动识别（>= 1e12 视为毫秒，>= 1e9 视为秒），识别不出返回 null */
function normalizeTimestamp(value) {
  const num = Number(value)
  if (!Number.isFinite(num) || num <= 0) return null
  if (num >= 1e12) return num
  if (num >= 1e9) return num * 1000
  return null
}

/** state.userInfo 初始化时直接取的是 localStorage 字符串，这里兼容 string / object 两种形态 */
function normalizeUserInfo(userInfo) {
  if (!userInfo) return null
  if (typeof userInfo === 'object') return userInfo
  if (typeof userInfo === 'string') {
    try {
      const parsed = JSON.parse(userInfo)
      return parsed && typeof parsed === 'object' ? parsed : null
    } catch (e) {
      return null
    }
  }
  return null
}

/** 优先采用后端在响应体里下发的过期时间；没有则返回 null */
function resolveServerExpire(userInfo, loginTime) {
  const info = normalizeUserInfo(userInfo)
  if (!info) return null
  const baseTime = Number(loginTime) || Date.now()

  for (const key of SERVER_EXPIRE_IN_FIELDS) {
    const raw = info[key]
    if (raw === null || raw === undefined || raw === '') continue
    const num = Number(raw)
    if (!Number.isFinite(num) || num <= 0) continue
    const durationMs = num >= 1e9 ? num : num * 1000 // 秒 → 毫秒
    return { expireAt: baseTime + durationMs, issuedAt: baseTime, durationMs, source: 'server' }
  }

  for (const key of SERVER_EXPIRE_AT_FIELDS) {
    const raw = info[key]
    if (raw === null || raw === undefined || raw === '') continue
    let expireAt = null
    if (typeof raw === 'string' && !/^\d+$/.test(raw.trim())) {
      const parsed = Date.parse(raw)
      expireAt = Number.isNaN(parsed) ? null : parsed
    } else {
      expireAt = normalizeTimestamp(raw)
    }
    if (expireAt === null) continue
    return {
      expireAt,
      issuedAt: baseTime,
      durationMs: expireAt - baseTime,
      source: 'server'
    }
  }

  return null
}

/** 兜底：直接读后端签发的 JWT 的 exp 声明（管理端 = jwt.admin-expiration，当前 100 年） */
function resolveJwtExpire(token, loginTime) {
  const payload = decodeJwtPayload(token)
  if (!payload) return null
  const expireAt = normalizeTimestamp(payload.exp)
  if (expireAt === null) return null
  const issuedAt = normalizeTimestamp(payload.iat) || Number(loginTime) || null
  return { expireAt, issuedAt, durationMs: issuedAt ? expireAt - issuedAt : null, source: 'jwt' }
}

/**
 * 计算当前 token 的过期信息。
 * @returns {{known: boolean, expireAt: number|null, issuedAt: number|null, durationMs: number|null, source: 'server'|'jwt'|'none'}}
 *   known === false 表示"无法从后端口径判定过期" → 调用方必须当作未过期处理，由接口 401 兜底。
 */
function resolveTokenExpire(state) {
  const unknown = { known: false, expireAt: null, issuedAt: null, durationMs: null, source: 'none' }
  if (!state.token) return unknown
  const resolved = resolveServerExpire(state.userInfo, state.loginTime) || resolveJwtExpire(state.token, state.loginTime)
  if (!resolved) return unknown
  return {
    known: true,
    expireAt: resolved.expireAt,
    issuedAt: resolved.issuedAt,
    durationMs: resolved.durationMs,
    source: resolved.source
  }
}

export default createStore({
  state: {
    isCollapse: false, // 侧边栏折叠状态
    // userInfo: JSON.parse(localStorage.getItem('userInfo')) || null, // 用户信息
    userInfo: readCachedUserInfo(), // 用户信息（解析失败/未登录时为 null）
    token: localStorage.getItem('token') || '', // 用户token
    loginTime: localStorage.getItem('loginTime') || 0, // 登录时间
		routeMenus: [] // 左侧菜单栏
  },
  getters: {
    isCollapse: state => state.isCollapse,
    userInfo: state => state.userInfo,
    token: state => state.token,
    isLogin: state => !!state.token,
    userName: state => state.userInfo?.username || '',
    userRole: state => state.userInfo?.role || '',
    // 当前 token 的过期信息（供「系统设置 → 管理员设置」展示"管理端登录时长"，见 resolveTokenExpire 注释）
    tokenExpireInfo: state => resolveTokenExpire(state),
    // 检查登录是否过期
    // @update 原实现写死 12 小时，会把后端签发的 100 年管理端 token 提前掐断（详见文件顶部说明）。
    // 现在只认后端口径：JWT exp / 后端下发的过期字段；两者都没有时返回 false（= 不本地判过期，交给后端 401）。
    isTokenExpired: state => {
      const expire = resolveTokenExpire(state)
      if (!expire.known) return false
      return Date.now() >= expire.expireAt
    }
  },
  mutations: {
    // 切换侧边栏折叠状态
    TOGGLE_SIDEBAR(state) {
      state.isCollapse = !state.isCollapse
    },
    // 设置用户信息
    // @update 契约修复配套：原实现把对象直接交给 localStorage.setItem → 存成 "[object Object]"，
    // 而 src/layout/index.vue:85 与 src/views/setting/password/index.vue:83 都是按 JSON 读的，
    // 一旦 GetAuthInfo 真正成功过一次（见下方说明），下次刷新会在 JSON.parse 处抛异常。
    // 登录页三处调用（login/index.vue:190/226/284）随后都会用 JSON.stringify 再写一遍，故此处改为 JSON 序列化对登录流程无影响。
    SET_USER_INFO(state, userInfo) {
      state.userInfo = userInfo
      localStorage.setItem('userInfo', JSON.stringify(userInfo))
    },
    // 设置token
    // 说明：这里只记录 token 与登录时间；过期时间不再在前端设置，而是运行时从
    // 后端下发的过期字段或 JWT 的 exp 声明推导（见 resolveTokenExpire）。
    SET_TOKEN(state, token) {
      state.token = token
      localStorage.setItem('token', token)
      // 设置登录时间（相对时长型过期字段如 expiresIn 的基准时间）
      const now = Date.now()
      state.loginTime = now
      localStorage.setItem('loginTime', now)
    },
    // 清除登录状态
    CLEAR_LOGIN_STATE(state) {
      state.token = ''
      state.userInfo = null
      state.loginTime = 0
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
      localStorage.removeItem('loginTime')
      // 菜单权限缓存必须一起清：否则下一个登录的账号会沿用上一个账号的菜单权限，
      // 出现"换了账号菜单没变"（被分配了更少权限的子管理员仍看到全部菜单）。
      localStorage.removeItem('adminPermissionCache')
    },
    // 更新用户信息的某个字段
    UPDATE_USER_INFO_FIELD(state, { field, value }) {
      if (state.userInfo) {
        state.userInfo[field] = value
        // 必须序列化：直接写对象会被 setItem 转成 "[object Object]"，下次刷新 JSON.parse 必崩
        localStorage.setItem('userInfo', JSON.stringify(state.userInfo))
      }
    },
		SET_BASE_API(state, api) {
			state.baseApi = api
		}
  },
  actions: {
		GetAuthInfo({ commit }) {
			// @update 契约修复：getAuthInfo 的路径已由 /auth/info（后端已注释掉，404）改为兼容层 GET /commAuth/info，
			// 该兼容端点返回的是**裸结构** { commUser: {...} }（CommAuthCompatController.compatInfo，无 Result 包装），
			// 失败时返回 { code: 401, message: '未登录' }。两者都不再是原来的 res.data 用户对象，
			// 因此这里做兼容解包，并且只在拿到可用信息对象时才提交，避免错误体覆盖已登录用户信息。
			getAuthInfo().then(res=> {
				console.log('storeinfo:', res)
				const payload = res?.data?.data ?? res?.data
				const info = payload?.commUser ?? payload
				if (info && typeof info === 'object' && info.code === undefined) {
					commit("SET_USER_INFO", info)
				}
			})
		},
    // 切换侧边栏
    toggleSidebar({ commit }) {
      commit('TOGGLE_SIDEBAR')
    },
    // 用户登录 - 必须传入真实token
    login({ commit }, { userInfo, token }) {
      return new Promise((resolve, reject) => {
        if (!token) {
          reject(new Error('Token不能为空'))
          return
        }
        commit('SET_USER_INFO', userInfo)
        commit('SET_TOKEN', token)
        resolve()
      })
    },
    // 用户登出
    logout({ commit }) {
      return new Promise((resolve) => {
        commit('CLEAR_LOGIN_STATE')
        resolve()
      })
    },
    // 检查并刷新登录状态
    // 判定依据只有后端口径（JWT exp / 后端下发的过期字段）；无法判定时一律视为有效，
    // 真正的失效由后端 401 触发（src/utils/request.js handleUnauthorized）。
    checkLoginStatus({ getters, commit }) {
      return new Promise((resolve) => {
        if (getters.isTokenExpired) {
          // 后端签发的过期时间已到，清除状态
          commit('CLEAR_LOGIN_STATE')
          resolve(false)
        } else {
          // 登录有效
          resolve(true)
        }
      })
    }
  },
  modules: {}
}) 