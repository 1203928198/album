/**
 * 全局格式化工具集
 *
 * 用于统一处理价格、日期、数字等格式化需求
 *
 * @author Claude Code
 * @date 2025-12-12
 * ✅ P2-GLOBAL-1,P2-GLOBAL-3修复: 创建统一的格式化工具
 */

import dayjs from 'dayjs'
import relativeTime from 'dayjs/plugin/relativeTime'
import 'dayjs/locale/zh-cn'

// 配置dayjs
dayjs.locale('zh-cn')
dayjs.extend(relativeTime)

/**
 * 价格格式化
 *
 * @param {Number|String} price - 价格值
 * @param {Object} options - 配置选项
 * @param {Number} options.decimals - 小数位数,默认2
 * @param {Boolean} options.showSymbol - 是否显示货币符号,默认true
 * @param {String} options.symbol - 货币符号,默认'¥'
 * @param {String} options.defaultValue - 默认值(价格无效时),默认'0.00'
 * @returns {String} 格式化后的价格字符串
 *
 * @example
 * formatPrice(99) // '¥99.00'
 * formatPrice(99.5) // '¥99.50'
 * formatPrice(99, { showSymbol: false }) // '99.00'
 * formatPrice(null) // '¥0.00'
 */
export function formatPrice(price, options = {}) {
  const {
    decimals = 2,
    showSymbol = true,
    symbol = '¥',
    defaultValue = '0.00'
  } = options

  // 处理无效值
  if (price === null || price === undefined || price === '') {
    return showSymbol ? `${symbol}${defaultValue}` : defaultValue
  }

  // 转换为数字
  const numPrice = parseFloat(price)

  // 检查是否为有效数字
  if (isNaN(numPrice)) {
    return showSymbol ? `${symbol}${defaultValue}` : defaultValue
  }

  // 格式化
  const formattedPrice = numPrice.toFixed(decimals)

  return showSymbol ? `${symbol}${formattedPrice}` : formattedPrice
}

/**
 * 日期格式化
 *
 * @param {String|Date|Number} date - 日期值
 * @param {String} format - 格式字符串,默认'YYYY-MM-DD HH:mm:ss'
 * @returns {String} 格式化后的日期字符串
 *
 * @example
 * formatDate('2025-12-12 10:30:00') // '2025-12-12 10:30:00'
 * formatDate('2025-12-12 10:30:00', 'YYYY-MM-DD') // '2025-12-12'
 * formatDate(null) // ''
 */
export function formatDate(date, format = 'YYYY-MM-DD HH:mm:ss') {
  if (!date) return ''

  try {
    return dayjs(date).format(format)
  } catch (error) {
    console.error('日期格式化失败:', error)
    return ''
  }
}

/**
 * 相对时间格式化（智能显示）
 *
 * @param {String|Date|Number} date - 日期值
 * @returns {String} 相对时间字符串
 *
 * @example
 * formatRelativeTime(new Date()) // '刚刚'
 * formatRelativeTime(new Date(Date.now() - 1000 * 60)) // '1分钟前'
 * formatRelativeTime('2025-12-11 10:30:00') // '昨天 10:30'
 */
export function formatRelativeTime(date) {
  if (!date) return ''

  try {
    const targetDate = dayjs(date)
    const now = dayjs()
    const diffInSeconds = now.diff(targetDate, 'second')
    const diffInMinutes = now.diff(targetDate, 'minute')
    const diffInHours = now.diff(targetDate, 'hour')
    const diffInDays = now.diff(targetDate, 'day')

    // 刚刚 (1分钟内)
    if (diffInSeconds < 60) {
      return '刚刚'
    }

    // X分钟前 (1小时内)
    if (diffInMinutes < 60) {
      return `${diffInMinutes}分钟前`
    }

    // X小时前 (今天)
    if (diffInHours < 24 && targetDate.isSame(now, 'day')) {
      return `${diffInHours}小时前`
    }

    // 昨天 HH:mm
    if (diffInDays === 1) {
      return `昨天 ${targetDate.format('HH:mm')}`
    }

    // 前天 HH:mm
    if (diffInDays === 2) {
      return `前天 ${targetDate.format('HH:mm')}`
    }

    // 本周内: 星期X HH:mm
    if (diffInDays < 7 && targetDate.isSame(now, 'week')) {
      const weekdays = ['日', '一', '二', '三', '四', '五', '六']
      return `星期${weekdays[targetDate.day()]} ${targetDate.format('HH:mm')}`
    }

    // 今年内: MM-DD HH:mm
    if (targetDate.isSame(now, 'year')) {
      return targetDate.format('MM-DD HH:mm')
    }

    // 往年: YYYY-MM-DD
    return targetDate.format('YYYY-MM-DD')

  } catch (error) {
    console.error('相对时间格式化失败:', error)
    return ''
  }
}

/**
 * 倒计时格式化
 *
 * @param {Number} seconds - 剩余秒数
 * @returns {String} 格式化的倒计时字符串
 *
 * @example
 * formatCountdown(3661) // '01:01:01'
 * formatCountdown(61) // '00:01:01'
 * formatCountdown(0) // '00:00:00'
 */
export function formatCountdown(seconds) {
  if (seconds === null || seconds === undefined || seconds < 0) {
    return '00:00:00'
  }

  const hours = Math.floor(seconds / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  const secs = Math.floor(seconds % 60)

  return `${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}:${String(secs).padStart(2, '0')}`
}

/**
 * 数字格式化（千分位）
 *
 * @param {Number|String} num - 数字
 * @param {Number} decimals - 小数位数,默认0
 * @returns {String} 格式化后的数字字符串
 *
 * @example
 * formatNumber(1234567) // '1,234,567'
 * formatNumber(1234567.89, 2) // '1,234,567.89'
 */
export function formatNumber(num, decimals = 0) {
  if (num === null || num === undefined || num === '') return '0'

  const numValue = parseFloat(num)
  if (isNaN(numValue)) return '0'

  const parts = numValue.toFixed(decimals).split('.')
  parts[0] = parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, ',')

  return parts.join('.')
}

/**
 * 手机号格式化（隐藏中间四位）
 *
 * @param {String} phone - 手机号
 * @returns {String} 格式化后的手机号
 *
 * @example
 * formatPhone('13812345678') // '138****5678'
 */
export function formatPhone(phone) {
  if (!phone || typeof phone !== 'string') return ''

  const cleanPhone = phone.replace(/\D/g, '')

  if (cleanPhone.length !== 11) return phone

  return `${cleanPhone.substring(0, 3)}****${cleanPhone.substring(7)}`
}

/**
 * 身份证号格式化（隐藏中间部分）
 *
 * @param {String} idCard - 身份证号
 * @returns {String} 格式化后的身份证号
 *
 * @example
 * formatIdCard('110101199001011234') // '110101**********34'
 */
export function formatIdCard(idCard) {
  if (!idCard || typeof idCard !== 'string') return ''

  const cleanIdCard = idCard.trim()

  if (cleanIdCard.length === 15) {
    return `${cleanIdCard.substring(0, 6)}*********${cleanIdCard.substring(13)}`
  }

  if (cleanIdCard.length === 18) {
    return `${cleanIdCard.substring(0, 6)}************${cleanIdCard.substring(16)}`
  }

  return idCard
}

/**
 * 银行卡号格式化（每4位空格分隔）
 *
 * @param {String} cardNo - 银行卡号
 * @param {Boolean} mask - 是否隐藏中间数字,默认false
 * @returns {String} 格式化后的银行卡号
 *
 * @example
 * formatBankCard('6222021234567890123') // '6222 0212 3456 7890 123'
 * formatBankCard('6222021234567890123', true) // '6222 **** **** **** 123'
 */
export function formatBankCard(cardNo, mask = false) {
  if (!cardNo || typeof cardNo !== 'string') return ''

  const cleanCardNo = cardNo.replace(/\s/g, '')

  if (mask && cleanCardNo.length >= 8) {
    // 保留前4位和后3位,中间用星号代替
    const first = cleanCardNo.substring(0, 4)
    const last = cleanCardNo.substring(cleanCardNo.length - 3)
    const middle = '*'.repeat(Math.min(cleanCardNo.length - 7, 12))

    return `${first} ${middle.match(/.{1,4}/g).join(' ')} ${last}`
  }

  // 每4位添加空格
  return cleanCardNo.match(/.{1,4}/g)?.join(' ') || cleanCardNo
}

/**
 * 文件大小格式化
 *
 * @param {Number} bytes - 字节数
 * @param {Number} decimals - 小数位数,默认2
 * @returns {String} 格式化后的文件大小
 *
 * @example
 * formatFileSize(1024) // '1.00 KB'
 * formatFileSize(1048576) // '1.00 MB'
 */
export function formatFileSize(bytes, decimals = 2) {
  if (bytes === 0) return '0 Bytes'
  if (!bytes || bytes < 0) return '-'

  const k = 1024
  const sizes = ['Bytes', 'KB', 'MB', 'GB', 'TB']
  const i = Math.floor(Math.log(bytes) / Math.log(k))

  return `${parseFloat((bytes / Math.pow(k, i)).toFixed(decimals))} ${sizes[i]}`
}

/**
 * 百分比格式化
 *
 * @param {Number} value - 数值(0-1或0-100)
 * @param {Object} options - 配置选项
 * @param {Number} options.decimals - 小数位数,默认0
 * @param {Boolean} options.isDecimal - 输入值是否为小数(0-1),默认false
 * @returns {String} 格式化后的百分比字符串
 *
 * @example
 * formatPercent(75) // '75%'
 * formatPercent(0.75, { isDecimal: true }) // '75%'
 * formatPercent(75.5, { decimals: 1 }) // '75.5%'
 */
export function formatPercent(value, options = {}) {
  const {
    decimals = 0,
    isDecimal = false
  } = options

  if (value === null || value === undefined) return '0%'

  const numValue = parseFloat(value)
  if (isNaN(numValue)) return '0%'

  const percentage = isDecimal ? numValue * 100 : numValue

  return `${percentage.toFixed(decimals)}%`
}

// 默认导出所有格式化函数
export default {
  formatPrice,
  formatDate,
  formatRelativeTime,
  formatCountdown,
  formatNumber,
  formatPhone,
  formatIdCard,
  formatBankCard,
  formatFileSize,
  formatPercent
}
