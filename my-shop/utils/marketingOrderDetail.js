export function orderMarketingRows(snapshot) {
  if (!snapshot) return [];
  const rows=[{label:'商品原总额',amount:Number(snapshot.goodsTotalAmount).toFixed(2)}];
  if (Number(snapshot.promotionDiscount)>0) rows.push({label:'促销优惠',amount:'-'+Number(snapshot.promotionDiscount).toFixed(2)});
  if (Number(snapshot.couponDiscount)>0) rows.push({label:'优惠券',amount:'-'+Number(snapshot.couponDiscount).toFixed(2)});
  return rows;
}
export function isSeckillOrderItem(snapshot,item) {
  return !!snapshot && (snapshot.items || []).some(saved=>saved.seckillActivityId &&
    String(saved.productId)===String(item.productId) && (saved.productSpec || '')===(item.productSpec || ''));
}
