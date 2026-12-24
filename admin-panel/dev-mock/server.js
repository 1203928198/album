/**
 * 本地联调用 mock 网关（只为在界面上复现统计口径问题，不是生产代码）
 *
 * 作用：把管理端的 /api/admin/image-search-services/* 转发到本地 Python 搜图服务，
 *      并把 Qdrant 的真实向量数补进概览（Python /stats/overview 不返回该字段）。
 *
 * 启动：node dev-mock/server.js
 * 端口：9999（与 admin-panel 的 local 环境 baseURL 一致）
 */
const http = require('http')

const PORT = 9999
const PY = 'http://127.0.0.1:8000'
const QDRANT = 'http://127.0.0.1:6333'
const TOKEN = '3d5f5b481f694a0402ae061286fc5b0e1627f5339de85d8a'
const CANONICAL = 'sys_product_image_embeddings_v2'

async function getJson(url, headers = {}) {
  const res = await fetch(url, { headers })
  const text = await res.text()
  try {
    return JSON.parse(text)
  } catch (e) {
    return { _raw: text, _status: res.status }
  }
}

const ok = (data) => ({ code: 200, success: true, message: 'ok', data })

async function qdrantCount() {
  try {
    const info = await getJson(`${QDRANT}/collections/${CANONICAL}`)
    return info && info.result ? info.result.points_count : null
  } catch (e) {
    return null
  }
}

const routes = {
  // 登录：任意账号密码都能进，验证码随便填
  'POST /api/auth/login': async () =>
    ok({
      token: 'mock-token-local-dev',
      id: 1,
      username: '本地管理员',
      nickname: '本地管理员',
      avatar: '',
      roles: ['admin'],
      permissions: ['*']
    }),

  // 验证码：返回一张 1x1 白图，登录时不校验
  'GET /api/auth/generate': async () =>
    ok({
      uuid: 'mock-uuid',
      img:
        'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=='
    }),

  'GET /api/auth/info': async () =>
    ok({ id: 1, username: '本地管理员', nickname: '本地管理员', avatar: '', roles: ['admin'] }),

  // 服务列表：管理端页面初始化时会拉
  'GET /api/admin/image-search-services': async () =>
    ok([
      {
        id: 1,
        name: '本地搜图服务',
        baseUrl: PY,
        enabled: true,
        status: 'online',
        remark: 'local docker stack'
      }
    ]),

  'GET /api/admin/image-search-services/sync/overview': async () => {
    const overview = await getJson(`${PY}/stats/overview?dateType=total`, {
      'X-Image-Search-Admin-Token': TOKEN
    })
    const vectors = await qdrantCount()

    // 把 Python 没返回、但页面要展示的字段补上
    const data = {
      ...overview,
      qdrantVectorCount: vectors,
      qdrantValidVectorCount: vectors,
      qdrantCountSource: 'qdrant-exact',
      qdrantStatsUrl: `${QDRANT}/collections/${CANONICAL}`
    }

    // 口径校验（这一段是本 mock 自己算的，Java 侧的真实规则未知）
    const issues = []
    if (vectors != null && data.uniqueContentCount != null && vectors !== data.uniqueContentCount) {
      issues.push(`Qdrant 向量数 ${vectors} ≠ 唯一内容数 ${data.uniqueContentCount}`)
    }
    if (data.totalImages != null && data.successImages != null && data.totalImages !== data.successImages) {
      issues.push(`图片总数 ${data.totalImages} ≠ 已同步 ${data.successImages}`)
    }
    if (data.totalProducts == null) {
      issues.push('商品总数 totalProducts 为空（Python 未返回）')
    }
    data.statsConsistent = issues.length === 0
    data.statsConsistencyIssues = issues
    return ok(data)
  },

  'GET /api/admin/image-search-services/sync/users': async () =>
    ok(
      await getJson(`${PY}/stats/users?dateType=total&page=1&pageSize=20`, {
        'X-Image-Search-Admin-Token': TOKEN
      })
    ),

  'GET /api/admin/image-search-services/sync/images': async () =>
    ok(
      await getJson(`${PY}/stats/images?dateType=total&page=1&pageSize=20`, {
        'X-Image-Search-Admin-Token': TOKEN
      })
    ),

  'GET /api/admin/image-search-services/sync/workers': async () =>
    ok(
      await getJson(`${PY}/stats/workers`, {
        'X-Image-Search-Admin-Token': TOKEN
      })
    ),

  'GET /api/admin/image-search-services/sync/workers/history': async () =>
    ok(
      await getJson(`${PY}/stats/workers/history?hours=24`, {
        'X-Image-Search-Admin-Token': TOKEN
      })
    ),

  'GET /api/admin/image-search-services/sync/seed-gap': async () =>
    ok(
      await getJson(`${PY}/stats/seed-gap?sample=2000`, {
        'X-Image-Search-Admin-Token': TOKEN
      })
    ),

  'GET /api/admin/image-search-services/sync/config': async () =>
    ok({ syncImagesPerSecond: 8, syncBatchSize: 100, syncSeedBatch: 5000 })
}

const server = http.createServer(async (req, res) => {
  res.setHeader('Access-Control-Allow-Origin', '*')
  res.setHeader('Access-Control-Allow-Headers', '*')
  res.setHeader('Access-Control-Allow-Methods', 'GET,POST,PUT,DELETE,OPTIONS')
  res.setHeader('Content-Type', 'application/json; charset=utf-8')

  if (req.method === 'OPTIONS') {
    res.writeHead(204)
    return res.end()
  }

  const path = req.url.split('?')[0]
  const key = `${req.method} ${path}`
  const handler = routes[key]

  console.log(`[mock] ${key}`)

  if (!handler) {
    res.writeHead(200)
    return res.end(JSON.stringify(ok(null)))
  }

  try {
    const body = await handler()
    res.writeHead(200)
    res.end(JSON.stringify(body))
  } catch (e) {
    console.error('[mock] error', e)
    res.writeHead(500)
    res.end(JSON.stringify({ code: 500, success: false, message: String(e), data: null }))
  }
})

server.listen(PORT, '127.0.0.1', () => {
  console.log(`mock gateway listening on http://127.0.0.1:${PORT}`)
  console.log(`  python  -> ${PY}`)
  console.log(`  qdrant  -> ${QDRANT}`)
})
