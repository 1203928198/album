export function createSearchDateRange() {
  return {
    startDate: '',
    endDate: '',
    migratedOnly: ''
  }
}

export function createAutoUpdateConfigList() {
  return [
    { name: 'price', label: '价格' },
    { name: 'imageList', label: '商品图片' },
    { name: 'detailList', label: '详情图片' },
    { name: 'description', label: '文案' },
    { name: 'categoryList', label: '标签' },
    { name: 'specList', label: '规格' },
    { name: 'name', label: '简称' },
    { name: 'inventory', label: '库存' },
    { name: 'weight', label: '重量' },
    { name: 'barcode', label: '条形码' },
    { name: 'productCode', label: '货号' }
  ]
}

export function createDefaultAutoUpdateConfig() {
  return {
    price: true,
    imageList: true,
    detailList: true,
    description: true,
    categoryList: true,
    specList: true,
    name: true,
    inventory: true,
    weight: true,
    barcode: true,
    productCode: true
  }
}

export function createSearchShortcutOptions() {
  return [
    { value: 'today', label: '今天' },
    { value: 'yesterday', label: '昨天' },
    { value: 'thisMonth', label: '本月' },
    { value: 'lastMonth', label: '上月' },
    { value: 'thisYear', label: '本年' },
    { value: 'lastYear', label: '去年' }
  ]
}

export function createCountNumSelectList() {
  return [
    { value: '500', showContent: '大于五百条' },
    { value: '1000', showContent: '大于一千条' },
    { value: '2000', showContent: '大于两千条' },
    { value: '3000', showContent: '大于三千条' }
  ]
}

export function createPriceModes() {
  return [
    { value: 'change', label: '改价' },
    { value: 'keep', label: '保留原价' },
    { value: 'remove', label: '去掉原价' }
  ]
}

export function createChangeTypes() {
  return [
    { value: 'amount', label: '金额' },
    { value: 'ratio', label: '比例' },
    { value: 'unified', label: '统一价' },
    { value: 'multiple', label: '多价格' }
  ]
}

export function createDefaultPriceConfig() {
  return {
    mode: 'change',
    changeType: 'amount',
    direction: 'add',
    descPriceShield: false,
    descPriceExtract: false
  }
}

export function createDefaultMultiPrices() {
  return [
    { key: 'purchase', label: '拿货价', direction: 'add', valueStr: '' },
    { key: 'sale', label: '售价', direction: 'add', valueStr: '' },
    { key: 'wholesale', label: '批发价', direction: 'add', valueStr: '' },
    { key: 'bundle', label: '打包价', direction: 'add', valueStr: '' },
    { key: 'dropship', label: '代发价', direction: 'add', valueStr: '' }
  ]
}

export function createCopyModes() {
  return [
    { value: 'keyword', label: '关键词替换' },
    { value: 'fullReplace', label: '全文替换' },
    { value: 'append', label: '追加文案' }
  ]
}

export function createDefaultCopyConfig() {
  return {
    mode: 'keyword',
    keywordRules: [{
      from: '',
      to: ''
    }],
    fullText: '',
    appendText: '',
    appendPosition: 'suffix'
  }
}