import {getProductId,getProductOwnerId} from './productTimeline.js';
import {productActivities} from './marketingNavigation.js';
export function marketingPriceText(product,prices,original) {
 const id=getProductId(product);
 return id && Object.prototype.hasOwnProperty.call(prices||{},String(id)) ? prices[String(id)] : original;
}
export async function loadShopPrices(shopId,products,activities,post) {
 const flashes=(activities||[]).filter(a=>a.category==='SECKILL');
 const ids=[...new Set((products||[]).map(getProductId).filter(id=>id && productActivities(flashes,id).some(a=>a.status==='ONGOING')).map(String))];
 const prices={};
 if(!shopId)return prices;
 for(let start=0;start<ids.length;start+=100){
  const result=await post('/marketing/shop/'+encodeURIComponent(shopId)+'/prices',ids.slice(start,start+100));
  if(!result || result.code!==200 || !result.data || typeof result.data!=='object' || Array.isArray(result.data))throw new Error((result&&result.message)||'秒杀价格加载失败');
  Object.assign(prices,result.data);
 }
 return prices;
}

export function hasMarketingSeckillPrice(product,prices) {
 const id=getProductId(product);
 return Boolean(id && Object.prototype.hasOwnProperty.call(prices||{},String(id)));
}

// 动态列表按店铺批量获取；商品 ID 沿用动态 productInfo 的解析规则。
export async function loadFeedMarketing(products,get,post) {
 const groups={};
 (products||[]).forEach(product=>{const owner=getProductOwnerId(product);if(owner && getProductId(product))(groups[owner]||(groups[owner]=[])).push(product);});
 const contexts={};
 await Promise.all(Object.keys(groups).map(async owner=>{
  const result=await get('/marketing/shop/'+encodeURIComponent(owner));
  if(!result || result.code!==200 || !Array.isArray(result.data))throw new Error((result&&result.message)||'优惠加载失败');
  const offers=result.data;
  const prices=await loadShopPrices(owner,groups[owner],offers,post);
  contexts[owner]={offers,prices};
 }));
 return contexts;
}
export async function loadProductMarketing(product,get,post) {
 const owner=getProductOwnerId(product);
 if(!owner || !getProductId(product))return {offers:[],prices:{}};
 const contexts=await loadFeedMarketing([product],get,post);
 return contexts[owner];
}
export function productFlash(product,activities,prices) {
 if(!hasMarketingSeckillPrice(product,prices))return null;
 return productActivities(activities,getProductId(product)).find(a=>a.category==='SECKILL' && a.status==='ONGOING')||null;
}
