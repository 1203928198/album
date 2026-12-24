export function activitySharePath(activity, token = '') {
 if (!activity || !activity.id) throw new Error('活动信息缺失');
 return '/subpages/marketing/detail?id='+encodeURIComponent(activity.id)+(token?'&shareToken='+encodeURIComponent(token):'');
}
export function activityUsePath(activity, token = '') {
 if (activity.scope === 'ALL') return '/subpages/user/user?userId='+encodeURIComponent(activity.shopUserId);
 return activitySharePath(activity, token);
}
export function productActivities(activities, productId) {
 return (activities || []).filter(activity=>activity.audience !== 'PRIVATE' && (activity.scope === 'ALL' || (activity.scope === 'PARTIAL' && (activity.productIds || []).some(id=>String(id) === String(productId))))).map(activity=>{
  const own=(activity.productOverrides||{})[String(productId)];
  if(activity.category!=='SECKILL' || !own || (own.seckillPrice===null || own.seckillPrice===undefined) && !own.seckillEnded)return activity;
  const now=Date.now(),start=new Date(own.seckillStartsAt).getTime(),end=new Date(own.seckillEndsAt).getTime();
  const status=own.seckillEnded || !Number.isFinite(end) || now>=end?'ENDED':now<start?'UPCOMING':'ONGOING';
  const limits=[activity.perUserLimit,own.seckillPerUserLimit].filter(v=>v!==null && v!==undefined && Number(v)>0).map(Number);
  return {...activity,ruleType:'FIXED_PRICE',priceBasis:'PRICE',rules:[{threshold:0,benefit:own.seckillPrice}],startsAt:own.seckillStartsAt,endsAt:own.seckillEndsAt,status,perUserLimit:limits.length?Math.min(...limits):null,productPerUserLimit:own.seckillPerUserLimit,independentProductId:productId};
 });
}

// 临时复制链接入口：正式活动页可用后，恢复 activitySharePath 直达。
export function activityCopyPath(activity, token = '') {
 if (!activity || !activity.id) throw new Error('活动信息缺失');
 return '/pages/index/index?marketingId='+encodeURIComponent(activity.id)+(token?'&shareToken='+encodeURIComponent(token):'');
}
export function marketingCopyTarget(query = {}) {
 const id=String(query.marketingId || '');
 return /^[1-9]\d*$/.test(id)?activitySharePath({id},query.shareToken||''):'';
}
let pendingMarketingCopyEntry='';
export function captureMarketingCopyEntry(options = {}) {
 const path=String(options.path||'').replace(/^\//,'');
 pendingMarketingCopyEntry=path==='pages/index/index'?marketingCopyTarget(options.query||{}):'';
}
export function consumeMarketingCopyEntry(query = {}) {
 const target=marketingCopyTarget(query)||pendingMarketingCopyEntry;
 pendingMarketingCopyEntry='';
 return target;
}
