export const PRICE_BASES = [
 {value:'HIGHEST',label:'最高价'}, {value:'PRICE',label:'售价'}, {value:'PRICE1',label:'拿货价'},
 {value:'PRICE2',label:'批发价'}, {value:'PRICE3',label:'打包价'}, {value:'PRICE4',label:'代发价'}
];
export const CATEGORY_NAMES = {SECKILL:'秒杀活动',PROMOTION:'满减促销',COUPON:'优惠券管理'};
export const RULE_TYPES = {
 SECKILL:[{value:'FIXED_PRICE',label:'一口价'},{value:'PERCENT_OFF',label:'原价打折'},{value:'PRICE_REDUCTION',label:'原价减钱'}],
 PROMOTION:[{value:'AMOUNT_REDUCTION',label:'满额减钱'},{value:'AMOUNT_DISCOUNT',label:'满额打折'}, {value:'COUNT_REDUCTION',label:'满件减钱'},{value:'COUNT_DISCOUNT',label:'满件打折'}, {value:'NTH_HALF',label:'第N件半价'},{value:'PICK_N',label:'任选N件'}],
 COUPON:[{value:'REDUCTION',label:'抵扣券'},{value:'THRESHOLD_REDUCTION',label:'满减券'},{value:'DISCOUNT',label:'折扣券'},{value:'FREE_SHIPPING',label:'包邮券'}]
};
export const AUDIENCES=[{value:'ALL',label:'全部粉丝'},{value:'PRIVATE',label:'私密发券'}, {value:'TAGS_INCLUDE',label:'部分可见'},{value:'TAGS_EXCLUDE',label:'不给谁看'}];
const localDate = d => {
 const pad=n=>String(n).padStart(2,'0');
 return `${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:00`;
};
export function createDefinition(category) {
 const start=new Date();
 if(category==='SECKILL')start.setTime(Math.ceil((start.getTime()+2*60*60*1000)/60000)*60000);
 const end=new Date(start); end.setDate(end.getDate()+(category==='SECKILL'?3:30));
 return {category,ruleType:RULE_TYPES[category][0].value,title:category==='SECKILL'?'限时秒杀火热开启，超值好物超低直降，稀缺库存手慢无！':category==='COUPON'?'5元券':'满100减10',
  startsAt:localDate(start),endsAt:localDate(end),scope:category==='SECKILL'?'PARTIAL':'ALL', productIds:[],audience:'ALL',tagIds:[],priceBasis:'HIGHEST',
  mixProducts:true,stackable:false,issueTotal:'1000',perUserLimit:category==='SECKILL'?'':'1',shippingThreshold:'NONE',
  instructions:'1、本券不与其他券同时使用；',rules:[{threshold:category==='PROMOTION'?'100':'0',benefit:category==='PROMOTION'?'10':category==='SECKILL'?'':'5'}]};
}
export function isDiscount(type) { return ['PERCENT_OFF','AMOUNT_DISCOUNT','COUNT_DISCOUNT','DISCOUNT'].includes(type); }
export function usesCount(form) { return ['COUNT_REDUCTION','COUNT_DISCOUNT','NTH_HALF','PICK_N'].includes(form.ruleType) || (form.ruleType==='FREE_SHIPPING' && form.shippingThreshold==='COUNT'); }
function number(value,label,integer=false) {
 const input=String(value).trim();
 if(!(integer ? /^\d+$/ : /^\d+(\.\d{1,2})?$/).test(input)) throw new Error(`${label}${integer?'必须为整数':'最多两位小数'}`);
 const n=Number(input); if(!Number.isFinite(n) || n>999999999999) throw new Error(`${label}无效`); return n;
}
export function toPayload(form) {
 const d=JSON.parse(JSON.stringify(form));
 if(!CATEGORY_NAMES[d.category] || !RULE_TYPES[d.category].some(x=>x.value===d.ruleType)) throw new Error('优惠类型无效');
 if(!d.title || !d.title.trim() || d.title.length>120) throw new Error('请填写活动标题，最多120字');
 if(!d.startsAt || !d.endsAt || !Number.isFinite(Date.parse(d.startsAt)) || !Number.isFinite(Date.parse(d.endsAt)) || Date.parse(d.endsAt)<=Date.parse(d.startsAt)) throw new Error('结束时间必须晚于开始时间');
 if(d.category==='SECKILL' && !d.id && Date.parse(d.startsAt)<Date.now()+2*60*60*1000) throw new Error('秒杀开始时间至少晚于当前时间2小时');
 if(d.scope==='PARTIAL' && !d.productIds.length) throw new Error('请添加商品');
 if(d.audience.startsWith('TAGS_') && !d.tagIds.length) throw new Error('请选择客户标签');
 if(d.audience==='PRIVATE' && d.category!=='COUPON') throw new Error('私密发券仅适用于优惠券');
 if(!d.rules.length || ((d.category!=='PROMOTION' || d.ruleType==='NTH_HALF') && d.rules.length!==1)) throw new Error('该优惠类型仅支持一档');
 const thresholds=new Set();
 d.rules=d.rules.map(rule=>{
  let threshold=number(rule.threshold,'优惠门槛',usesCount(d));
  if(usesCount(d) && threshold<1) throw new Error('件数必须大于0');
  if(d.category==='SECKILL' || d.ruleType==='REDUCTION' || (d.ruleType==='FREE_SHIPPING' && d.shippingThreshold==='NONE')) threshold=0;
  let benefit;
  if(isDiscount(d.ruleType)) {
   const input=String(rule.benefit).trim();
   if(!/^\d+(\.\d{1,3})?$/.test(input) || Number(input)<=0 || Number(input)>10) throw new Error('折扣必须大于0且不超过10折，最多三位小数');
   benefit=Number((Number(input)/10).toFixed(4));
  } else benefit=d.ruleType==='NTH_HALF'?0.5:d.ruleType==='FREE_SHIPPING'?0:number(rule.benefit,'优惠金额');
  if(thresholds.has(threshold)) throw new Error('优惠门槛不能重复'); thresholds.add(threshold);
  return {threshold,benefit};
 });
 if(d.category==='COUPON') {d.issueTotal=number(d.issueTotal,'发券总量',true); if(d.issueTotal<1) throw new Error('发券总量必须大于0');}
 d.perUserLimit=d.category==='SECKILL' && String(d.perUserLimit).trim()===''?null:number(d.perUserLimit,'每人限领或限购',true);
 if(d.perUserLimit!==null && d.perUserLimit<1) throw new Error('限领或限购必须大于0');
 if(d.instructions && d.instructions.length>256) throw new Error('使用须知不能超过256字');
 return d;
}
export function fromDefinition(definition) {
 const form=Object.assign(createDefinition(definition.category),JSON.parse(JSON.stringify(definition)));
 form.rules=form.rules.map(r=>({threshold:String(r.threshold),benefit:String(isDiscount(form.ruleType)?Number((Number(r.benefit)*10).toFixed(3)):r.benefit)}));
 form.perUserLimit=form.perUserLimit==null?'':String(form.perUserLimit); return form;
}
export function copyDefinition(definition) {
 const defaults=createDefinition(definition.category),original=fromDefinition(definition);
 return Object.keys(defaults).reduce((form,key)=>{
  form[key]=key==='startsAt' || key==='endsAt'?defaults[key]:original[key];
  return form;
 },{});
}
export function ruleLabel(form,rule) {
 const t=rule.threshold,b=rule.benefit,type=form.ruleType;
 if(type==='FIXED_PRICE') return `一口价${b}元`;
 if(type==='PERCENT_OFF') return `原价${b}折`;
 if(type==='PRICE_REDUCTION') return `原价减${b}元`;
 if(type==='PICK_N') return `${t}件${b}元`;
 if(type==='NTH_HALF') return `第${t}件半价`;
 if(type==='FREE_SHIPPING') return form.shippingThreshold==='NONE'?'无门槛包邮':`满${t}${form.shippingThreshold==='COUNT'?'件':'元'}包邮`;
 if(type==='REDUCTION') return `${b}元券`;
 return `满${t}${type.startsWith('COUNT_')?'件':'元'}${isDiscount(type)?`打${b}折`:`减${b}元`}`;
}
export function activityTimingText(activity, now) {
 if (activity.status === 'ENDED') return '活动已结束';
 const upcoming = activity.status === 'UPCOMING';
 const seconds = Math.max(0, Math.floor((Date.parse(upcoming ? activity.startsAt : activity.endsAt) - now) / 1000));
 if (!seconds) return upcoming ? '活动即将开始' : '活动已结束';
 return `${upcoming ? '距开始' : '距结束'} ${Math.floor(seconds/86400)}天 ${Math.floor(seconds%86400/3600)}时 ${Math.floor(seconds%3600/60)}分 ${seconds%60}秒`;
}
