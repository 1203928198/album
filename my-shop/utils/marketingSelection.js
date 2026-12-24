/** Page-owned selection. No Vuex cart mutations or persistent storage. */
export function createSelection(activityId) {
 let rows=[];
 const key=(id,spec)=>String(id)+'|'+String(spec||'').split('/').map(x=>x.trim()).join(' / ');
 const snapshot=()=>rows.map(row=>({...row}));
 return {
  activityId,
  add(item,quantity) {
   if(!item || !item.productId || !Number.isSafeInteger(quantity) || quantity<=0) throw new Error('选购数量必须为正整数');
   const existing=rows.find(row=>key(row.productId,row.productSpec)===key(item.productId,item.productSpec));
   if(existing) existing.quantity+=quantity; else rows.push({...item,quantity,productSpec:item.productSpec||''});
  },
  setQuantity(id,spec,quantity) {
   if(!Number.isSafeInteger(quantity) || quantity<0) throw new Error('选购数量无效');
   const i=rows.findIndex(row=>key(row.productId,row.productSpec)===key(id,spec));
   if(i<0)return; if(quantity===0)rows.splice(i,1); else rows[i].quantity=quantity;
  },
  quantity(){return rows.reduce((sum,item)=>sum+item.quantity,0);},
  items:snapshot,
  clear(){rows=[];},
  checkout(activity) {
   if(String(activity.id)!==String(activityId) || !rows.length) throw new Error('请选择当前活动商品');
   return {source:'marketing',sellerId:activity.shopUserId,items:snapshot(),promotionId:activity.category==='PROMOTION'?activity.id:null,marketingActivityId:activity.id,quoteToken:''};
  }
 };
}
