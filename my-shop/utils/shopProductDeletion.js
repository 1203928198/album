export function normalizeShopProductIds(productIds) {
  const source = Array.isArray(productIds) ? productIds : [productIds];
  const seen = new Set();
  const result = [];

  source.forEach((productId) => {
    if (productId === undefined || productId === null) return;
    const normalized = String(productId).trim();
    if (!normalized || seen.has(normalized)) return;
    seen.add(normalized);
    result.push(normalized);
  });

  return result;
}

export function mergeShopDeletedProductIds(currentIds, incomingIds) {
  return normalizeShopProductIds(
    normalizeShopProductIds(currentIds).concat(normalizeShopProductIds(incomingIds))
  );
}

export function getShopProductId(product) {
  if (!product || typeof product !== "object") return "";
  const candidates = [
    product.id,
    product.productId,
    product.product_id,
    product.relaId,
    product.rela_id,
  ];
  for (let index = 0; index < candidates.length; index += 1) {
    const candidate = candidates[index];
    if (candidate !== undefined && candidate !== null && String(candidate).trim()) {
      return String(candidate).trim();
    }
  }
  return "";
}

export function filterShopDeletedProducts(products, deletedProductIds) {
  const list = Array.isArray(products) ? products : [];
  const deletedIdSet = new Set(normalizeShopProductIds(deletedProductIds));
  if (!deletedIdSet.size) return list;
  return list.filter((product) => !deletedIdSet.has(getShopProductId(product)));
}

export function shouldConsumeShopProductChange(payload, currentShopUserId) {
  if (!payload || !payload.type) return false;
  if (payload.userId === undefined || payload.userId === null || !String(payload.userId).trim()) {
    return true;
  }
  if (currentShopUserId === undefined || currentShopUserId === null || !String(currentShopUserId).trim()) {
    return false;
  }
  return String(payload.userId) === String(currentShopUserId);
}
