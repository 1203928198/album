/**
 * 将 URL 查询字符串转换为对象
 * @param {string} url 包含查询参数的 URL
 * @returns {Object} 解析后的参数对象
 */
export function param2Obj(url) {
  const search = url.split('?')[1]
  if (!search) {
    return {}
  }
  return search.split('&').reduce((obj, item) => {
    const [key, value] = item.split('=')
    obj[key] = decodeURIComponent(value)
    return obj
  }, {})
} 