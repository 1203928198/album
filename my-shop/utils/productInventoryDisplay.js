// 只格式化已有库存行；未知库存不推断成零，不改变真实库存。
export function getProductInventoryDisplayText(product, legacyInventory, config) {
  const knownStock = legacyInventory !== null && legacyInventory !== undefined && String(legacyInventory).trim() !== ''
  const count = Number(legacyInventory)
  if (!knownStock || !Number.isFinite(count)) return ''
  if (!config || !['hidden', 'exact', 'range'].includes(config.mode)) return ''
  if (config.mode === 'hidden') return ''
  if (config.mode === 'exact') return String(Math.max(0, count))
  if (count <= 0) return '售空'
  return count <= 99 ? '库存紧张' : '库存充足'
}
