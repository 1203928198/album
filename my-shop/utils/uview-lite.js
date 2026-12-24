// 轻量版 uView 全局注入：保留 uView 组件运行需要的 $u 工具，避免把 uView 请求封装等未使用代码打进主包。
import mixin from '@/uview-ui/libs/mixin/mixin.js'
import queryParams from '@/uview-ui/libs/function/queryParams.js'
import route from '@/uview-ui/libs/function/route.js'
import timeFormat from '@/uview-ui/libs/function/timeFormat.js'
import timeFrom from '@/uview-ui/libs/function/timeFrom.js'
import colorGradient from '@/uview-ui/libs/function/colorGradient.js'
import guid from '@/uview-ui/libs/function/guid.js'
import color from '@/uview-ui/libs/function/color.js'
import type2icon from '@/uview-ui/libs/function/type2icon.js'
import randomArray from '@/uview-ui/libs/function/randomArray.js'
import deepClone from '@/uview-ui/libs/function/deepClone.js'
import deepMerge from '@/uview-ui/libs/function/deepMerge.js'
import addUnit from '@/uview-ui/libs/function/addUnit.js'
import test from '@/uview-ui/libs/function/test.js'
import random from '@/uview-ui/libs/function/random.js'
import trim from '@/uview-ui/libs/function/trim.js'
import toast from '@/uview-ui/libs/function/toast.js'
import getParent from '@/uview-ui/libs/function/getParent.js'
import $parent from '@/uview-ui/libs/function/$parent.js'
import { sys, os } from '@/uview-ui/libs/function/sys.js'
import debounce from '@/uview-ui/libs/function/debounce.js'
import throttle from '@/uview-ui/libs/function/throttle.js'
import config from '@/uview-ui/libs/config/config.js'
import zIndex from '@/uview-ui/libs/config/zIndex.js'

function wranning(str) {
  if (process.env.NODE_ENV === 'development') {
    console.warn(str)
  }
}

const $u = {
  queryParams,
  route,
  timeFormat,
  date: timeFormat,
  timeFrom,
  colorGradient: colorGradient.colorGradient,
  colorToRgba: colorGradient.colorToRgba,
  guid,
  color,
  sys,
  os,
  type2icon,
  randomArray,
  wranning,
  hexToRgb: colorGradient.hexToRgb,
  rgbToHex: colorGradient.rgbToHex,
  test,
  random,
  deepClone,
  deepMerge,
  getParent,
  $parent,
  addUnit,
  trim,
  type: ['primary', 'success', 'error', 'warning', 'info'],
  toast,
  config,
  zIndex,
  debounce,
  throttle,
}

uni.$u = $u

export default {
  install(Vue) {
    Vue.mixin(mixin)
    Vue.filter('timeFormat', (timestamp, format) => timeFormat(timestamp, format))
    Vue.filter('date', (timestamp, format) => timeFormat(timestamp, format))
    Vue.filter('timeFrom', (timestamp, format) => timeFrom(timestamp, format))
    Vue.prototype.$u = $u
  }
}
