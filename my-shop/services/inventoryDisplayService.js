import Vue from 'vue'
import { getInventoryDisplayConfig, saveInventoryDisplayConfig as saveConfig } from '@/api/inventoryDisplay.js'

const cache = Vue.observable({ shops: {} })
const requests = new Map()
const versions = new Map()

function ownerKey(userId) {
  const key = String(userId == null ? '' : userId).trim()
  if (!/^[1-9]\d*$/.test(key)) throw new Error('缺少有效店主ID')
  return key
}

function shopState(key) {
  if (!cache.shops[key]) Vue.set(cache.shops, key, { config: null, loading: false, error: '' })
  return cache.shops[key]
}

function readConfig(result) {
  if (!result || result.success === false || Number(result.code) !== 200) {
    throw new Error((result && result.message) || '库存展示配置读取失败')
  }
  if (!result.data || !['hidden', 'exact', 'range'].includes(result.data.mode)) throw new Error('库存展示配置无效')
  return { mode: result.data.mode }
}

export function getCachedInventoryDisplayConfig(userId) {
  const state = cache.shops[String(userId == null ? '' : userId)]
  return state ? state.config : null
}

// 由页面进店时加载，展示组件只读取响应式缓存，不自行发请求。
export function loadInventoryDisplayConfig(userId, { force = false } = {}) {
  const key = ownerKey(userId)
  const state = shopState(key)
  if (requests.has(key)) return requests.get(key)
  if (!force && state.config) return Promise.resolve(state.config)
  const version = versions.get(key) || 0
  state.loading = true
  state.error = ''
  const request = getInventoryDisplayConfig(key).then(result => {
    const config = readConfig(result)
    if ((versions.get(key) || 0) === version) state.config = config
    return state.config
  }).catch(error => {
    if ((versions.get(key) || 0) === version) {
      state.config = null
      state.error = error.message || '库存展示配置读取失败'
    }
    throw error
  }).finally(() => {
    if (requests.get(key) === request) {
      requests.delete(key)
      state.loading = false
    }
  })
  requests.set(key, request)
  return request
}

export async function saveInventoryDisplayConfig(userId, config) {
  const key = ownerKey(userId)
  if (!config || !['hidden', 'exact', 'range'].includes(config.mode)) throw new Error('库存展示模式无效')
  const savedConfig = readConfig(await saveConfig({ mode: config.mode }))
  versions.set(key, (versions.get(key) || 0) + 1)
  const state = shopState(key)
  state.config = savedConfig
  state.error = ''
  return savedConfig
}
