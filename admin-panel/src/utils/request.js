import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import store from '@/store'
import router from '@/router'
import { getBaseURL, getTimeout, getCurrentEnv } from '@/config/env'

// 创建axios实例
const service = axios.create({
  baseURL: getBaseURL(), // 动态获取API地址
  timeout: getTimeout() // 动态获取超时时间
})

// 监听环境变化（用户可能在其他标签页切换了环境）
window.addEventListener('storage', (e) => {
  if (e.key === 'API_ENV') {
    console.log('检测到环境切换，即将刷新页面...')
    setTimeout(() => {
      window.location.reload()
    }, 500)
  }
})

// 在控制台输出当前环境信息
console.log('========================================')
console.log('当前API环境:', getCurrentEnv())
console.log('API地址:', getBaseURL())
console.log('========================================')

// ==================== 登录态失效（401）处理 ====================
// 背景：本地"12 小时过期"判定已从 src/store/index.js 移除（它会把后端签发的 100 年管理端 token
// 提前掐断）。此后"token 真的失效"这件事**只能**由后端判定，所以下面这条安全行为必须保留：
//   后端返回 HTTP 401（或 HTTP 200 + Result.success=false + code=401）→ 清登录态 + 提示 + 跳登录页。
// 这里对重复触发做了节流，避免一个页面并发多个请求时刷屏。
let unauthorizedHandling = false
let operationCodePrompt = null

function requiresOperationCode(config) {
  const method = String(config.method || 'get').toLowerCase()
  const token = store.getters.token
  const path = String(config.url || '').replace(/^https?:\/\/[^/]+/i, '').replace(/^\/api(?=\/)/, '')
  // 登录本身是取得新身份的动作，即使浏览器残留旧 token 也不能要求操作码。
  const isLoginRequest = path === '/auth/login' || path === '/auth/devAdminLogin'
  // 需求4：短信重置密码不能要求操作码。
  // 场景就是"操作密码忘了"——如果重置操作本身还要输操作码，就永远改不回来（死锁）。
  // 这两个接口的身份凭证是"登录态 + 发到绑定手机号的短信验证码"，权限由后端按目标账号再判。
  const isPasswordResetRequest = path === '/administrator/password/reset-code'
    || path === '/administrator/password/reset'
  // 【2026-10-30 新增】文件上传不需要操作码：
  // 上传接口（/local-file/upload、/upload/dto、/upload/dtot、/upload/batch、
  // /upload/from-url、/upload-text）只把文件写进存储，不修改任何业务数据；
  // 而管理端很多页面都要传图（商品图、店铺图、官网 LOGO / Favicon、支付图标等），
  // 每传一次都弹"操作码校验"体验很差（甲方反馈：上传网站 LOGO / 浏览器小图标被要求输操作密码）。
  // 注意：保存类动作（如官网设置的 batch-update）仍然要求操作码，安全边界不变。
  // 后端对应白名单：AdminOperationCodeInterceptor#isExemptFromOperationCode，
  // 两处必须一一对应，否则会出现"弹了窗但后端不校验"或"没弹窗却被后端拒绝"。
  const isFileUploadRequest = method === 'post' && [
    '/local-file/upload', '/local-file/upload/dto', '/local-file/upload/dtot',
    '/local-file/upload/batch', '/local-file/upload/from-url', '/local-file/upload-text'
  ].includes(path)
  // 【2026-11-02 新增】「重新读取统计」不再要求操作码（需求：删除重新读取统计的操作码校验）。
  // 背景：搜图服务页（views/image-search-service）右上角的「重新读取统计」打的就是
  // POST /admin/image-search-services/sync/refresh，它只让后端按当前时间窗口重读/重算一份统计快照，
  // 不新增、不修改、不删除任何业务数据；而排查同步问题时这个按钮是高频动作，
  // 甲方反馈每点一次都要输一遍操作码，体验成本远大于风险。
  // 边界：这里严格限定「POST + 精确路径」，不放开 /admin/image-search-services/sync/** 整段，
  // 以免将来新增的 sync 类写接口（例如真正会改数据的重算/清理动作）被顺带放行。
  // 后端对应白名单：AdminOperationCodeInterceptor#isExemptFromOperationCode，
  // 两处必须一一对应，否则会出现"弹了窗但后端不校验"或"没弹窗却被后端拒绝"。
  const isSyncRefreshRequest = method === 'post' && path === '/admin/image-search-services/sync/refresh'
  return Boolean(token) && !isLoginRequest && !isPasswordResetRequest && !isFileUploadRequest
    && !isSyncRefreshRequest
    && ['post', 'put', 'patch', 'delete'].includes(method)
}

function requestOperationCode() {
  if (!operationCodePrompt) {
    operationCodePrompt = ElMessageBox.prompt(
      '该操作会保存或修改数据，请输入当前登录管理员的操作码。',
      '操作码校验',
      {
        confirmButtonText: '确认',
        cancelButtonText: '取消',
        inputType: 'password',
        inputPlaceholder: '请输入操作码',
        inputPattern: /^.{6,64}$/,
        inputErrorMessage: '操作码长度应为6到64个字符',
        closeOnClickModal: false,
        closeOnPressEscape: false
      }
    ).then(({ value }) => value)
      .finally(() => {
        operationCodePrompt = null
      })
  }
  return operationCodePrompt
}

function handleUnauthorized() {
  const onLoginPage = window.location.hash.replace(/^#/, '').startsWith('/login')

  // 无论在哪一页，先把本地登录态清干净（否则残留 token 会让路由守卫放行）
  try {
    store.commit('CLEAR_LOGIN_STATE')
  } catch (e) {
    console.warn('[登录态] 清除本地登录态失败：', e)
  }

  // 已经在登录页时（例如登录接口本身失败）不再提示/跳转，避免误导性提示
  if (onLoginPage) return

  if (unauthorizedHandling) return
  unauthorizedHandling = true

  ElMessage.warning('登录状态已过期，请重新登录')

  const currentPath = window.location.hash.replace(/^#/, '')
  const target = currentPath && currentPath !== '/login'
    ? `/login?redirect=${encodeURIComponent(currentPath)}`
    : '/login'
  // 跳转失败（例如已经停在 /login）不阻塞后续请求
  Promise.resolve(router.push(target)).catch(() => {})

  setTimeout(() => {
    unauthorizedHandling = false
  }, 2000)
}


// 请求拦截器
service.interceptors.request.use(
  async config => {
    // 在请求发送前做一些处理
    const token = store.getters.token
    if (token) {
      // 让每个请求携带token
      config.headers['Authorization'] = 'Bearer ' + token
    }
    // 管理端所有写操作统一要求操作码。校验结果只放在本次请求头中，绝不持久化到浏览器。
    if (requiresOperationCode(config)) {
      try {
        config.headers['X-Admin-Operation-Code'] = await requestOperationCode()
      } catch (error) {
        throw new axios.Cancel('已取消操作码校验')
      }
    }
    // 规范化URL，避免 /api/api 重复
    try {
      const base = (config.baseURL || '').replace(/\/$/, '')
      if (base.endsWith('/api') && typeof config.url === 'string'
        && config.url.startsWith('/api') && !config.url.startsWith('/api_move')) {
        config.url = config.url.replace(/^\/api/, '') || '/'
      }
    } catch (e) { /* noop */ }
    return config
  },
  error => {
    // 请求错误处理
    console.log(error)
    return Promise.reject(error)
  }
)

// 响应拦截器
service.interceptors.response.use(
  response => {
    const res = response
    // 静默请求（如在线心跳）：失败不弹 toast，避免后台轮询接口抖动时刷屏
    const silent = Boolean(response.config && response.config.silent)
    // 如果状态码不是200，则判断为错误
    if (res.status > 299) {
      if (!silent) {
        ElMessage({
          message: res.data.message || '请求错误',
          type: 'error',
          duration: 5 * 1000
        })
      }

      // 401: 未登录或token过期（见上方 handleUnauthorized 说明）
      if (res.status === 401) {
        handleUnauthorized()
      }

      return Promise.reject(new Error(res.data.message || '请求错误'))
    } else {
      // HTTP 200 但业务失败（success=false）
      if (res.data && res.data.success === false) {
        // 后端也可能把"未登录/登录态失效"包成 HTTP 200 + Result.error(401, ...)，
        // 这类业务 401 同样要清登录态并跳登录页。
        // 这里要求 success === false：兼容层 GET /commAuth/info 失败时返回的是**裸结构**
        // { code: 401, message: '未登录' }（C 端资料接口，与后台登录态无关，不能据此把人踢下线）。
        if (res.data.code === 401) {
          handleUnauthorized()
        }
        return Promise.reject(new Error(res.data.message || '操作失败'))
      }
      return res
    }
  },
  error => {
    if (axios.isCancel(error)) return Promise.reject(error)
    console.log('请求错误: ' + error)
    const silent = Boolean(error && error.config && error.config.silent)

    // 处理网络错误
    if (error.response) {
      // 服务器响应错误状态码
      if (error.response.status === 401) {
        // token 失效/过期：清登录态 + 跳登录页（这条是登录态失效的唯一兜底，不能删）
        handleUnauthorized()
      } else if (error.response.status === 403) {
        if (!silent) {
          ElMessage({
            message: error.response.data?.message || '无权限访问该资源',
            type: 'error',
            duration: 3 * 1000
          })
        }
      } else {
        if (!silent) {
          ElMessage({
            message: error.response.data?.message || '服务器错误，请稍后再试',
            type: 'error',
            duration: 3 * 1000
          })
        }
      }
    } else {
      if (!silent) {
        ElMessage({
          message: error.message || '网络连接失败，请检查您的网络',
          type: 'error',
          duration: 3 * 1000
        })
      }
    }
    
    return Promise.reject(error)
  }
)

export default service
