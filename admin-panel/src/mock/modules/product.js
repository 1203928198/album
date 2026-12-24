import Mock from 'mockjs'

const Random = Mock.Random

// 生成商品分类
const categories = ['电子产品', '家居用品', '服装服饰', '食品饮料', '美妆个护', '母婴用品']

// 商家数据
const merchants = [
  { id: 'M001', name: '京东自营' },
  { id: 'M002', name: '天猫优品' },
  { id: 'M003', name: '苏宁易购' },
  { id: 'M004', name: '小米有品' },
  { id: 'M005', name: '网易严选' },
  { id: 'M006', name: '拼多多' },
  { id: 'M007', name: '亚马逊' },
  { id: 'M008', name: '唯品会' }
]

// 生成商品数据列表
const productList = []
for (let i = 0; i < 100; i++) {
  // 随机选择一个商家
  const merchant = merchants[Math.floor(Math.random() * merchants.length)];
  
  productList.push(Mock.mock({
    id: '@id',
    name: '@ctitle(5, 20)',
    'category|1': categories,
    price: '@float(10, 9999, 2, 2)',
    stock: '@integer(0, 1000)',
    sales: '@integer(0, 5000)',
    'status|1': ['上架', '下架'],
    'isHot|1': [0, 1],
    'isNew|1': [0, 1],
    'isRecommend|1': [0, 1],
    imageUrl: Random.image('200x200', Random.color(), '#FFF', 'Product'),
    description: '@cparagraph(1, 3)',
    createTime: '@datetime',
    merchantId: merchant.id,
    merchantName: merchant.name,
    statusReason: '' // 存储上架或下架的原因
  }))
}

// 获取商品列表
export function getProductList(options) {
  const { page = 1, limit = 10, keyword = '', category = '' } = options.url.split('?')[1].split('&').reduce((obj, item) => {
    const [key, value] = item.split('=')
    obj[key] = value
    return obj
  }, {})
  
  let filteredProducts = productList
  if (keyword) {
    filteredProducts = productList.filter(product => {
      return product.name.includes(keyword) || 
             product.description.includes(keyword) || 
             product.merchantName.includes(keyword)
    })
  }
  
  if (category) {
    filteredProducts = filteredProducts.filter(product => product.category === decodeURIComponent(category))
  }
  
  const pageList = filteredProducts.filter((item, index) => index >= (page - 1) * limit && index < page * limit)
  
  return {
    code: 200,
    message: '获取成功',
    data: {
      total: filteredProducts.length,
      categories,
      merchants,
      list: pageList
    }
  }
}

// 添加商品
export function addProduct(options) {
  const productData = JSON.parse(options.body)
  
  // 如果没有指定商家，随机选择一个
  if (!productData.merchantId) {
    const merchant = merchants[Math.floor(Math.random() * merchants.length)];
    productData.merchantId = merchant.id;
    productData.merchantName = merchant.name;
  }
  
  const newProduct = {
    id: Random.id(),
    sales: 0,
    createTime: Random.datetime(),
    ...productData
  }
  
  productList.unshift(newProduct)
  
  return {
    code: 200,
    message: '添加成功',
    data: {
      id: newProduct.id,
      name: newProduct.name,
      createTime: newProduct.createTime
    }
  }
}

// 更新商品
export function updateProduct(options) {
  const productData = JSON.parse(options.body)
  const index = productList.findIndex(product => product.id === productData.id)
  
  if (index !== -1) {
    // 保存状态变更原因，如果存在的话
    if (productData.status && productData.statusReason && productData.status !== productList[index].status) {
      console.log(`商品 "${productList[index].name}" 状态从 ${productList[index].status} 变更为 ${productData.status}，原因: ${productData.statusReason}`)
      // 在实际应用中，可能需要将这个原因保存到状态变更历史记录中
    }
    
    productList[index] = {
      ...productList[index],
      ...productData
    }
    
    return {
      code: 200,
      message: '更新成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '商品不存在',
      data: null
    }
  }
}

// 删除商品
export function deleteProduct(options) {
  const id = options.url.match(/\/product\/delete\/(\d+)/)[1]
  const index = productList.findIndex(product => product.id === id)
  
  if (index !== -1) {
    productList.splice(index, 1)
    return {
      code: 200,
      message: '删除成功',
      data: null
    }
  } else {
    return {
      code: 404,
      message: '商品不存在',
      data: null
    }
  }
}

// 上传图片
export function uploadImage() {
  // 模拟上传图片，返回URL
  return {
    code: 200,
    message: '上传成功',
    data: {
      url: Random.image('800x800', Random.color(), '#FFF', 'Product')
    }
  }
} 