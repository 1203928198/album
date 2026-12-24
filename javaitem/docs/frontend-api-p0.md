# 前端对接接口（P0）

> 基地址（本地开发）：http://localhost:9999/api  
> 返回统一：Result<T> = { success:boolean, code:number, message:string, data:T }

## 认证 Auth（本地联调）

### POST /auth/devLogin
- 说明：本地联调直登，仅开发环境可用
- Query：
  - openid (string, 必填) 示例 dev001
  - nickname (string, 可选)
- 返回 data：{ token, user:{ id, openid, nickName, avatarUrl, viewMode } }

示例（Axios）：
```ts
import api from './client';
export async function devLogin(openid='dev001', nickname='Dev') {
  const { data } = await api.post('/auth/devLogin', null, { params: { openid, nickname } });
  return data;
}
```

### POST /auth/validateToken
- 头部：Authorization: Bearer <token>
- 返回：code=200 表示有效
```ts
export async function validateToken() {
  const { data } = await api.post('/auth/validateToken');
  return data;
}
```

## 用户 User

### GET /user/profile
- 头部：Authorization 必填
- 返回 data：{ userId, nickname, avatarName, avatarUrl, gender, phone }
```ts
export async function getMyProfile() {
  const { data } = await api.get('/user/profile');
  return data;
}
```

## 店铺 Shop

### GET /shop/{link}
- Path：link（个性后缀或自定义域名）
- 返回：Result<ShopHomeDTO>
```ts
export async function getShopHome(link: string) {
  const { data } = await api.get(`/shop/${encodeURIComponent(link)}`);
  return data;
}
```

## 商品 Product

### POST /product/add
- 说明：添加商品，返回商品ID
- 头部：Authorization 必填
- Body：ProductRequest（关键字段见下）
- 返回 data：number（新商品ID）
```ts
export interface PriceInfo { price: number; type?: 1|2|3|4; users?: number[] /* customer_tag 的分组ID列表 */ }
export interface ProductPayload {
  name: string; // 必填
  description?: string;
  fileList?: string[]; // 图片URL
  detailList?: string[];
  inventory?: number;
  weight?: number;
  price: PriceInfo; // 必填：至少包含 price
  // 其他可选：viewer, categoryList, sourceList, barcode, productCode,
  // deliveryMethod, fixedPrice, price1~price4, priceMarkupType, priceMarkupFixed,
  // priceMarkupRatio, hideDescPrice, autoFillPrice, hideContact, remark, specList, specDetailList
}
export async function addProduct(payload: ProductPayload) {
  const { data } = await api.post('/product/add', payload);
  return data; // data: number
}
```

### POST /product/{id}/publish
- 说明：发布商品
- 头部：Authorization 必填
- Path：id（商品ID）
- 返回 data：boolean
```ts
export async function publishProduct(id: number) {
  const { data } = await api.post(`/product/${id}/publish`);
  return data; // data: boolean
}
```

## 关注/社交 Friend

### POST /friend/follow/{targetUserId}
- 说明：关注用户
- 头部：Authorization 必填
- Path：targetUserId（被关注用户ID）
- Query：source（1-搜索 2-推荐 3-商品页 4-聊天；默认1）
- 返回：Result<void>
```ts
export async function followUser(targetUserId: number, source = 1) {
  const { data } = await api.post(`/friend/follow/${targetUserId}`, null, { params: { source } });
  return data;
}
```

## 兼容消息 Comm（兼容旧前端）

### GET /comm/msgList
- Query：page=1、size=10、blurry 可选
- 返回：兼容结构 { content: any[], totalElements: number }
```ts
export async function getMsgList(page=1, size=10, blurry?: string) {
  const { data } = await api.get('/comm/msgList', { params: { page, size, blurry } });
  return data; // { content, totalElements }
}
```

## 客户端基座建议（开发环境）

```ts
// api/client.ts
import axios from 'axios';

const api = axios.create({ baseURL: import.meta.env.VITE_API_BASE || 'http://localhost:9999/api', timeout: 15000 });

let token: string | null = null; // 开发期缓存

async function ensureToken() {
  if (token) return token;
  const resp = await axios.post(`${api.defaults.baseURL}/auth/devLogin`, null, { params: { openid: 'dev001', nickname: 'Augment' } });
  token = resp.data?.data?.token;
  return token;
}

api.interceptors.request.use(async (config) => {
  // 生产环境不走 devLogin
  if (import.meta.env.DEV) {
    const t = await ensureToken();
    if (t) config.headers = { ...(config.headers || {}), Authorization: `Bearer ${t}` };
  }
  return config;
});

api.interceptors.response.use(
  (resp) => resp,
  async (error) => {
    const status = error?.response?.status;
    if (import.meta.env.DEV && status === 401) {
      token = null; // 触发重登
      try {
        const t = await ensureToken();
        const cfg = error.config;
        cfg.headers = { ...(cfg.headers || {}), Authorization: `Bearer ${t}` };
        return api.request(cfg);
      } catch {}
    }
    return Promise.reject(error);
  }
);

export default api;
```

## 常见错误与处理
- 401/403：token 缺失/无效 → 开发环境自动 devLogin 重试一次；生产引导登录
- 400：参数校验失败 → 弹出 message，并给出字段提示
- 5xx：后端异常 → 弹出“系统繁忙，请稍后重试”
- Result.success=false 或 code!=200：统一提示 message

## 手动调试（curl）
```bash
# 登录获取token（本地）
curl -X POST 'http://localhost:9999/api/auth/devLogin?openid=dev001&nickname=Dev'
# 校验token
curl -X POST 'http://localhost:9999/api/auth/validateToken' -H 'Authorization: Bearer <TOKEN>'
# 用户资料
curl -X GET  'http://localhost:9999/api/user/profile' -H 'Authorization: Bearer <TOKEN>'
# 店铺主页
curl -X GET  'http://localhost:9999/api/shop/my-shop' -H 'Authorization: Bearer <TOKEN>'
# 添加商品（最小体）
curl -X POST 'http://localhost:9999/api/product/add' -H 'Authorization: Bearer <TOKEN>' -H 'Content-Type: application/json' \
  -d '{"name":"测试商品","price":{"price":19.9}}'
# 发布商品
curl -X POST 'http://localhost:9999/api/product/123/publish' -H 'Authorization: Bearer <TOKEN>'
# 关注
curl -X POST 'http://localhost:9999/api/friend/follow/456?source=1' -H 'Authorization: Bearer <TOKEN>'
# 兼容消息
curl -X GET  'http://localhost:9999/api/comm/msgList?page=1&size=10' -H 'Authorization: Bearer <TOKEN>'
```

