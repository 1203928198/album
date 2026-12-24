/**
 * API 地址配置
 * 架构设计：统一从环境配置文件读取，支持多环境切换
 */
import envConfig from '@/config/env.js'

// 导出 API 基础地址（default + 命名导出，兼容两种 import 方式）
export default envConfig.baseURL
export const baseURL = envConfig.baseURL
export const moveURL = envConfig.moveURL

// 导出文件上传地址
export const uploadUrl = envConfig.uploadURL

// 导出 WebSocket 地址
export const wsUrl = envConfig.wsURL

// 导出环境信息（用于调试）
export const envInfo = {
  name: envConfig.envName,
  debug: envConfig.debug,
  timeout: envConfig.timeout
}

// 控制台输出当前环境（开发模式）
if (envConfig.debug) {
  console.log('========================================')
  console.log('当前环境:', envConfig.envName)
  console.log('API地址:', envConfig.baseURL)
  console.log('搬家API地址:', envConfig.moveURL)
  console.log('上传地址:', envConfig.uploadURL)
  console.log('WebSocket:', envConfig.wsURL)
  console.log('========================================')
}

/**
 * 历史配置（已废弃，保留备份）
 *
 * 生产环境：
 * export default "https://qaw.wwyxc.xyz/api"
 * export const uploadUrl = 'https://qaw.wwyxc.xyz/api/files/'
 * export const wsUrl = 'wss://q.wwyxc.xyz/api/ws/chat-miniapp';
 *
 * 测试环境：
 * export const uploadUrl = 'http://10.0.0.2:9999/api/files/'
 * export const wsUrl = 'ws://10.0.0.2:9999/api/ws/chat-miniapp';
 * export default "http://10.0.0.2:9999/api"
 */

