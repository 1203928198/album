import request from '@/utils/request'

export const getFeatureEntries = () => request({ url: '/admin/feature-entries', method: 'get' })
export const saveFeatureEntries = data => request({ url: '/admin/feature-entries', method: 'put', data })
export const getServiceHealth = () => request({ url: '/admin/service-health', method: 'get', timeout: 10000 })

export function controlResult(response) {
  const body = response?.data
  if (!body || body.code !== 200 || body.success === false) throw new Error(body?.message || '请求失败，请重试')
  return body.data
}
