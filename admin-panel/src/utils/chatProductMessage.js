// 与小程序现有 messageType=5 的 content 格式保持一致。
export function parseChatProduct(content) {
  if (typeof content !== 'string') return null
  try {
    const card = JSON.parse(content)
    if (!card || card.card !== 'product') return null
    return {
      productName: card.productName || '',
      productImg: card.productImg || '',
      productPrice: card.productPrice || ''
    }
  } catch {
    return null
  }
}

export function chatMessagePreview(type, content) {
  const labels = { 2: '[图片]', 3: '[视频]', 4: '[语音]' }
  if (labels[type]) return labels[type]
  if (type === 5) {
    const card = parseChatProduct(content)
    return card && card.productName ? `[商品] ${card.productName}` : '[商品]'
  }
  return content || '暂无消息'
}
