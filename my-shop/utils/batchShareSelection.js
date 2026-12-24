export const BATCH_SHARE_SELECTION_STORAGE_KEY = "__batch_share_selection_v1__";
export const MAX_BATCH_SHARE_SELECTION = 60;
export const BATCH_SHARE_SELECTION_TTL_MS = 5 * 60 * 1000;

export function normalizeBatchShareProductIds(productIds) {
  const result = [];
  const seen = new Set();

  (Array.isArray(productIds) ? productIds : []).forEach((productId) => {
    if (productId === null || productId === undefined) return;
    const normalized = String(productId).trim();
    if (!normalized || seen.has(normalized)) return;
    seen.add(normalized);
    result.push(normalized);
  });

  return result;
}

export function getBatchShareSelectionLimit(selectedCount) {
  const count = Number(selectedCount) || 0;
  return [10, 20, 30, MAX_BATCH_SHARE_SELECTION].find((limit) => count <= limit) || MAX_BATCH_SHARE_SELECTION;
}

export function saveBatchShareSelection({ userId, productIds }, storage = uni, now = Date.now()) {
  const normalizedUserId = userId === null || userId === undefined ? "" : String(userId).trim();
  const normalizedProductIds = normalizeBatchShareProductIds(productIds);

  if (!normalizedUserId || normalizedProductIds.length === 0) return false;
  if (normalizedProductIds.length > MAX_BATCH_SHARE_SELECTION) return false;

  storage.setStorageSync(BATCH_SHARE_SELECTION_STORAGE_KEY, {
    userId: normalizedUserId,
    productIds: normalizedProductIds,
    createdAt: now,
  });
  return true;
}

export function consumeBatchShareSelection(userId, storage = uni, now = Date.now()) {
  const cached = storage.getStorageSync(BATCH_SHARE_SELECTION_STORAGE_KEY);
  storage.removeStorageSync(BATCH_SHARE_SELECTION_STORAGE_KEY);

  if (!cached || typeof cached !== "object") return null;
  if (String(cached.userId || "") !== String(userId || "")) return null;
  if (!Number.isFinite(Number(cached.createdAt))) return null;
  if (now - Number(cached.createdAt) > BATCH_SHARE_SELECTION_TTL_MS) return null;

  const productIds = normalizeBatchShareProductIds(cached.productIds);
  if (productIds.length === 0 || productIds.length > MAX_BATCH_SHARE_SELECTION) return null;

  return {
    userId: String(cached.userId),
    productIds,
  };
}
