export function specGroups(product) {
 const groups=[];
 (product.variants||[]).forEach((variant,index)=>{
  const parts=String(variant.label||'').split(' / ');
  const label=parts.length>1?parts[0]:'';
  let group=groups.find(g=>g.label===label);
  if(!group){group={label,rows:[]};groups.push(group);}
  group.rows.push({index,label:parts.length>1?parts.slice(1).join(' / '):parts[0]||'默认规格',variant});
 });
 return groups;
}
export function createSpecDraft(product) {
 return (product.variants||[]).map(v=>product.variants.length===1 && v.price!=null && (v.stock==null || Number(v.stock)>0)?1:0);
}
export function draftItems(product,quantities,existing=[]) {
 const rows=[];
 (product.variants||[]).forEach((v,index)=>{
  const quantity=Number(quantities[index]||0);
  if(!Number.isSafeInteger(quantity)||quantity<0)throw new Error('规格数量必须为非负整数');
  if(!quantity)return;
  if(v.price==null || !Number.isFinite(Number(v.price)) || Number(v.price)<0)throw new Error('该规格无有效价格');
  const selected=existing.filter(r=>String(r.productId)===String(product.id) && String(r.productSpec||'')===String(v.label||'')).reduce((n,r)=>n+r.quantity,0);
  if(v.stock!=null && quantity+selected>Number(v.stock))throw new Error('该规格库存不足');
  rows.push({productId:product.id,productName:product.name,productSpec:v.label||'',price:v.price,quantity});
 });
 return rows;
}
