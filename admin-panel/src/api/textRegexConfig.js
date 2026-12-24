import request from '@/utils/request'

export function getTextRegexConfig() {
  return request({ url: '/admin/text-regex-config', method: 'get' })
}

export function saveTextRegexConfig(data) {
  return request({ url: '/admin/text-regex-config', method: 'put', data })
}
