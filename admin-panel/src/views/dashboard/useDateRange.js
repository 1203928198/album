import { ref } from 'vue'

/**
 * 经营统计公共时间筛选状态
 * dateType: today / yesterday / last7days / last30days / custom
 * 与后端 /admin/statistics/* 的 dateType + startDate/endDate(yyyy-MM-dd) 参数一致
 */
export function useDateRange(defaultType = 'today') {
  const quickTypes = [
    { value: 'today', label: '今日' },
    { value: 'yesterday', label: '昨日' },
    { value: 'last7days', label: '近7日' },
    { value: 'last30days', label: '近30日' }
  ]

  const dateType = ref(defaultType)
  const showDatePicker = ref(false)
  const dateRange = ref([])

  /** 点击快捷按钮：切换类型并收起自定义面板 */
  const selectQuick = (type) => {
    dateType.value = type
    showDatePicker.value = false
    dateRange.value = []
  }

  /** 打开自定义日期选择面板（不改变当前类型，待选中范围后置为 custom） */
  const openCustomPicker = () => {
    showDatePicker.value = true
  }

  /**
   * 自定义范围变化（el-date-picker change 事件）
   * 返回是否已形成合法自定义范围；合法时内部会把 dateType 置为 custom
   */
  const applyCustomRange = (val) => {
    if (val && val.length === 2) {
      dateType.value = 'custom'
      showDatePicker.value = false
      return true
    }
    return false
  }

  /** 组装查询参数 */
  const buildParams = () => {
    const params = { dateType: dateType.value }
    if (dateType.value === 'custom' && dateRange.value && dateRange.value.length === 2) {
      params.startDate = dateRange.value[0]
      params.endDate = dateRange.value[1]
    }
    return params
  }

  return {
    quickTypes,
    dateType,
    showDatePicker,
    dateRange,
    selectQuick,
    openCustomPicker,
    applyCustomRange,
    buildParams
  }
}
