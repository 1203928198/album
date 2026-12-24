import { get, post } from '@/utils/http.js'

export function getInventoryDisplayConfig(userId) {
  return get('/user/settings/inventory-display', { userId }, { showLoading: false, showError: false })
}

export function saveInventoryDisplayConfig(data) {
  return post('/user/settings/inventory-display', data, { showLoading: false, showError: false })
}
