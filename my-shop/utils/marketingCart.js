import {loadShopPrices} from './marketingShopPrices.js';
export function marketingSpecText(spec) {
 const text=String(spec||'').trim();
 if(!/^(颜色|尺码):/.test(text))return text;
 return text.split('|').map(part=>part.trim().replace(/^(颜色|尺码):/,'').trim()).filter(Boolean).join(' / ');
}
export function marketingSkuKey(id,spec){return String(id)+'|'+marketingSpecText(spec);}
export async function loadCartMarketing(group,get,post){
 const result=await get('/marketing/shop/'+encodeURIComponent(group.sellerId));
 if(!result || result.code!==200)throw new Error((result&&result.message)||'购物车优惠加载失败');
 const offers=(result.data||[]).filter(a=>a.status==='ONGOING');
 const rows=group.validItems||[];
 const prices=await loadShopPrices(group.sellerId,rows.map(r=>({id:r.productId})),offers,post);
 const variants={},ids=Object.keys(prices);
 for(let i=0;i<ids.length;i+=100){
  const r=await post('/marketing/shop/'+encodeURIComponent(group.sellerId)+'/sku-prices',ids.slice(i,i+100));
  if(!r||r.code!==200||!r.data)throw new Error((r&&r.message)||'秒杀规格价格加载失败');
  Object.assign(variants,r.data);
 }
 const skuPrices={};
 for(const row of rows){
  if(!Object.prototype.hasOwnProperty.call(prices,String(row.productId)))continue;
  const key=marketingSkuKey(row.productId,row.productSpec);
  const values=spec=>marketingSpecText(spec).split('/').map(part=>part.trim()).sort().join(' / ');
  const matches=(variants[String(row.productId)]||[]).filter(v=>values(v.label)===values(row.productSpec));
  const variant=matches.length===1?matches[0]:null;
  if(!variant || variant.price==null)throw new Error('商品规格价格不可用，请刷新购物车');
  skuPrices[key]=variant.price;
 }
 return {offers,prices,skuPrices};
}
