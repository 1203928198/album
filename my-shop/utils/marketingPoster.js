export const POSTER_WIDTH=540;
export const POSTER_HEIGHT=980;
function isFlashPoster(data) {
 return data.category==='SECKILL' || (!data.category && data.categoryName==='秒杀活动');
}
function promotionRules(data) {
 return (data.rules||[]).length?data.rules:(data.labels||[]).map(()=>({}));
}
export function getMarketingPosterSize(data={}) {
 const rows=isFlashPoster(data) || data.category==='COUPON'?1:Math.ceil((promotionRules(data).length-1)/2);
 return {width:POSTER_WIDTH,height:POSTER_HEIGHT+Math.max(0,rows-1)*84};
}
function lines(ctx,text,width,max) {
 const rows=[];let row='';
 for(const ch of String(text||'')) {
  if(row && ctx.measureText(row+ch).width>width){rows.push(row);row='';if(rows.length===max){rows[max-1]=rows[max-1].slice(0,-1)+'…';return rows;}}
  row+=ch;
 }
 if(row)rows.push(row);return rows;
}
export function drawMarketingPoster(ctx,data) {
 if(!data.qrImage)throw new Error('活动小程序码缺失');
 if(isFlashPoster(data))drawFlashPoster(ctx,data);
 else drawOfferPoster(ctx,data,getMarketingPosterSize(data).height);
}

function gradient(ctx,x,y,width,height,colors) {
 const value=ctx.createLinearGradient(x,y,x+width,y+height);
 colors.forEach(([position,color])=>value.addColorStop(position,color));return value;
}
function circle(ctx,x,y,radius,color) {
 ctx.setFillStyle(color);ctx.beginPath();ctx.arc(x,y,radius,0,Math.PI*2);ctx.fill();
}
function centerText(ctx,text,y,size,color,width=440,x=POSTER_WIDTH/2,fontStyle='') {
 const value=String(text||'');let fitted=size;
 const setFont=()=>{ctx.setFontSize(fitted);if(fontStyle && typeof ctx.setFontStyle==='function')ctx.setFontStyle(fontStyle);};setFont();
 while(fitted>12 && ctx.measureText(value).width>width){fitted--;setFont();}
 ctx.setFillStyle(color);ctx.fillText(value,x-ctx.measureText(value).width/2,y);
}
function imageInCard(ctx,image,x,y,width,height,radius=12) {
 ctx.save();roundedPath(ctx,x,y,width,height,radius);ctx.clip();ctx.drawImage(image,x,y,width,height);ctx.restore();
}
function shopHeading(ctx,data,x,y,width,color) {
 const hasAvatar=!!data.shopAvatar;
 if(hasAvatar)imageInCard(ctx,data.shopAvatar,x,y-30,42,42,21);
 ctx.setFontSize(22);ctx.setFillStyle(color);
 ctx.fillText(lines(ctx,data.shopName,width-(hasAvatar?54:0),1)[0]||'',x+(hasAvatar?54:0),y);
}
function money(value) {
 const amount=Number(value);return Number.isFinite(amount)?String(Number(amount.toFixed(3))):String(value||'');
}
function dateText(value) {
 return String(value||'').slice(0,10).replace(/-/g,'/');
}
function activityDate(data) {
 const start=dateText(data.startsAt),end=dateText(data.endsAt);
 if(!start)return end?'活动至：'+end:'';
 if(!end)return '活动时间：'+start;
 return '活动时间：'+start+' ~ '+(start.slice(0,4)===end.slice(0,4)?end.slice(5):end);
}
function flashDeadline(data) {
 const end=String(data.endsAt||'').replace('T',' '),timestamp=Date.parse(end),now=data.now==null?Date.now():data.now;
 if(!Number.isFinite(timestamp))return end?end.slice(0,16)+' 结束':'';
 const seconds=Math.max(0,Math.floor((timestamp-now)/1000));
 const days=Math.floor(seconds/86400),amount=days?'仅剩'+days+'天':seconds?'仅剩'+Math.ceil(seconds/3600)+'小时':'活动已结束';
 return amount+'（'+end.slice(5,10).replace('-','月')+'日 '+end.slice(11,16)+' 结束）';
}
function productPrice(product) {
 if(product.priceLabel)return product.priceLabel;
 if(product.price==null || product.price==='')return '';
 const amount=Number(product.price);return Number.isFinite(amount)?'¥'+amount.toFixed(2)+'/件':String(product.price);
}
function flashProducts(ctx,data) {
 (data.products||[]).slice(0,3).forEach((product,index)=>{
  const x=56+index*145,y=428,width=138,height=142;
  rounded(ctx,x-2,y-2,width+4,height+24,7,'#e589de');
  rounded(ctx,x,y,width,height,6,'#f3eff8');
  if(product.image)imageInCard(ctx,product.image,x,y,width,height,6);
  else {ctx.setFillStyle('#777');ctx.setFontSize(17);lines(ctx,product.name,width-20,3).forEach((line,n)=>ctx.fillText(line,x+10,y+48+n*25));}
  const price=productPrice(product);ctx.setFillStyle('#fff');ctx.setFontSize(18);
  ctx.fillText(lines(ctx,price,width-6,1)[0]||'',x+3,y+height+19);
  if(index===2 && Number(data.productCount)>3){rounded(ctx,x,y,width,height,6,'rgba(0,0,0,.52)');centerText(ctx,Number(data.productCount)>99?'99+':String(data.productCount),y+88,34,'#fff',width-10,x+width/2);}
 });
}
function sparkle(ctx,x,y,size,color) {
 ctx.setFillStyle(color);ctx.beginPath();ctx.moveTo(x,y-size);ctx.quadraticCurveTo(x+2,y-2,x+size,y);ctx.quadraticCurveTo(x+2,y+2,x,y+size);ctx.quadraticCurveTo(x-2,y+2,x-size,y);ctx.quadraticCurveTo(x-2,y-2,x,y-size);ctx.fill();
}
function coin(ctx,x,y) {
 circle(ctx,x,y,23,'#ffda67');circle(ctx,x,y,18,'#ffba47');centerText(ctx,'¥',y+8,24,'#fff9d9',35,x);
}
function drawFlashPoster(ctx,data) {
 ctx.setFillStyle(gradient(ctx,0,0,540,980,[[0,'#ffc9ee'],[.34,'#d779e7'],[1,'#7047d7']]));ctx.fillRect(0,0,540,980);
 if(data.backgroundImage)ctx.drawImage(data.backgroundImage,0,0,540,180);
 circle(ctx,518,803,125,'rgba(255,255,255,.07)');circle(ctx,-40,793,230,'rgba(255,255,255,.04)');
 rounded(ctx,32,176,476,448,24,'#fff8ff');shopHeading(ctx,data,56,230,400,'#422078');
 ctx.setFontSize(32);ctx.setFillStyle('#35166c');lines(ctx,data.title,420,2).forEach((line,index)=>ctx.fillText(line,56,308+index*43));
 centerText(ctx,flashDeadline(data),402,22,'#fa544f',430);
 flashProducts(ctx,data);coin(ctx,29,401);coin(ctx,510,618);sparkle(ctx,514,298,15,'#fff0a1');
 centerText(ctx,'限时秒杀',719,72,'#fffbea',465,POSTER_WIDTH/2,'italic bold');sparkle(ctx,139,675,21,'#fff9bf');
 centerText(ctx,'直击底价，限时疯抢',789,29,'#fff2a2',440);
 ctx.setFillStyle(gradient(ctx,0,900,540,80,[[0,'#7b71ed'],[.5,'#e2c8fb'],[1,'#9671e7']]));ctx.beginPath();ctx.moveTo(0,918);ctx.quadraticCurveTo(230,1038,540,877);ctx.lineTo(540,980);ctx.lineTo(0,980);ctx.closePath();ctx.fill();
 circle(ctx,451,884,57,'#fff');imageInCard(ctx,data.qrImage,402,835,98,98,49);
 ctx.setFontSize(17);ctx.setFillStyle('#e9d8ff');ctx.fillText('长按识别小程序码，纵享更多优惠 ›››',36,916);
}
function offerRibbon(ctx,offset) {
 const gold=gradient(ctx,0,660+offset,540,300,[[0,'#fff8ab'],[.4,'#ffc763'],[1,'#ff981d']]);
 ctx.setFillStyle(gold);ctx.beginPath();ctx.moveTo(12,684+offset);ctx.quadraticCurveTo(85,779+offset,269,810+offset);ctx.quadraticCurveTo(450,850+offset,506,966+offset);ctx.lineTo(532,929+offset);ctx.quadraticCurveTo(459,804+offset,271,766+offset);ctx.quadraticCurveTo(81,730+offset,12,684+offset);ctx.fill();
 ctx.setFillStyle(gradient(ctx,0,702+offset,540,265,[[0,'#ffc958'],[.5,'#fffbb4'],[1,'#ffb330']]));ctx.beginPath();ctx.moveTo(537,692+offset);ctx.quadraticCurveTo(493,773+offset,376,795+offset);ctx.quadraticCurveTo(197,834+offset,134,970+offset);ctx.lineTo(102,955+offset);ctx.quadraticCurveTo(166,814+offset,349,756+offset);ctx.quadraticCurveTo(472,720+offset,537,692+offset);ctx.fill();
 ctx.setFillStyle('#ffae31');ctx.beginPath();ctx.moveTo(132,949+offset);ctx.lineTo(114,976+offset);ctx.lineTo(88,967+offset);ctx.lineTo(138,961+offset);ctx.fill();
}
function offerBase(ctx,data,height,offset) {
 ctx.setFillStyle('#fff7e7');ctx.fillRect(0,0,540,height);
 rounded(ctx,8,6,524,height-14,38,gradient(ctx,0,0,540,height,[[0,'#ffd596'],[.45,'#ff963f'],[1,'#ff493d']]));
 ctx.setFillStyle('#ffe9c8');ctx.beginPath();ctx.moveTo(24,58);ctx.quadraticCurveTo(24,12,72,12);ctx.lineTo(468,12);ctx.quadraticCurveTo(516,12,516,58);ctx.lineTo(516,740+offset);ctx.quadraticCurveTo(270,827+offset,24,740+offset);ctx.closePath();ctx.fill();
 ctx.setFillStyle('#fff');ctx.beginPath();ctx.moveTo(28,61);ctx.quadraticCurveTo(28,17,73,17);ctx.lineTo(467,17);ctx.quadraticCurveTo(512,17,512,61);ctx.lineTo(512,731+offset);ctx.quadraticCurveTo(270,807+offset,28,731+offset);ctx.closePath();ctx.fill();
 ctx.setFillStyle('#fff0df');ctx.beginPath();ctx.moveTo(111,17);ctx.lineTo(429,17);ctx.lineTo(417,58);ctx.quadraticCurveTo(414,73,397,73);ctx.lineTo(143,73);ctx.quadraticCurveTo(126,73,123,58);ctx.closePath();ctx.fill();
 shopHeading(ctx,data,162,52,260,'#a5673e');offerRibbon(ctx,offset);
}
function ticket(ctx,x,y,width,height) {
 rounded(ctx,x,y,width,height,10,gradient(ctx,x,y,width,0,[[0,'#ff9a62'],[1,'#ff5147']]));
 for(const side of [x,x+width])for(let n=y+10;n<y+height;n+=15)circle(ctx,side,n,3,'#fff');
}
function couponFace(data) {
 const rule=(data.rules||[])[0]||{};
 if(data.ruleType==='FREE_SHIPPING')return '包邮';
 if(data.ruleType==='DISCOUNT')return money(Number(rule.benefit)*10)+'折';
 return rule.benefit==null?((data.labels||[])[0]||'优惠券'):'¥'+money(rule.benefit);
}
function couponCondition(data) {
 const rule=(data.rules||[])[0]||{},threshold=Number(rule.threshold||0);
 if(!threshold)return '无门槛券';
 return '满'+money(threshold)+(data.ruleType==='FREE_SHIPPING'&&data.shippingThreshold==='COUNT'?'件':'元')+'可用';
}
function ruleText(data,rule,index) {
 const t=money(rule.threshold),b=money(rule.benefit),type=data.ruleType;
 if(type==='PICK_N')return b+' 元任选 '+t+' 件';
 if(type==='NTH_HALF')return '第'+t+'件半价';
 if(type==='COUNT_DISCOUNT'||type==='AMOUNT_DISCOUNT')return '满'+t+(type==='COUNT_DISCOUNT'?'件':'元')+'打'+money(Number(rule.benefit)*10)+'折';
 if(type==='COUNT_REDUCTION'||type==='AMOUNT_REDUCTION')return '满'+t+(type==='COUNT_REDUCTION'?'件':'元')+'减'+b+'元';
 return (data.labels||[])[index]||'';
}
function offerProducts(ctx,data,y,showCount) {
 const products=(data.products||[]).slice(0,3);
 products.forEach((product,index)=>{
  const x=38+index*158,width=148,height=148;
  rounded(ctx,x,y,width,height,14,'#f4f3f5');
  if(product.image)imageInCard(ctx,product.image,x,y,width,height,14);
  else {ctx.setFillStyle('#777');ctx.setFontSize(18);lines(ctx,product.name,width-20,3).forEach((line,n)=>ctx.fillText(line,x+10,y+48+n*26));}
  ctx.setFillStyle('#333');ctx.setFontSize(18);ctx.fillText(lines(ctx,product.name,width,1)[0]||'',x,y+height+29);
 });
 if(showCount && data.productCount!=null){const count=Number(data.productCount);if(Number.isFinite(count))centerText(ctx,'共'+(count>99?'99+':count)+'个活动商品',y+218,19,'#aaa',440);}
}
function drawOfferPoster(ctx,data,height) {
 const coupon=data.category==='COUPON',offset=height-POSTER_HEIGHT;offerBase(ctx,data,height,offset);
 ctx.setFontSize(33);ctx.setFillStyle('#f45240');
 const title=coupon?'扫码免费领券啦~':data.title;
 const titleLines=lines(ctx,title,438,2);
 titleLines.forEach((line,index)=>centerText(ctx,line,titleLines.length===1?169:140+index*42,33,'#f45240',438));
 centerText(ctx,activityDate(data),224,21,'#cc7349',444);
 if(coupon){
  rounded(ctx,38,257,464,104,12,gradient(ctx,38,257,464,0,[[0,'#ff9a62'],[1,'#ff5147']]));
  circle(ctx,177,257,9,'#fff');circle(ctx,177,361,9,'#fff');
  centerText(ctx,couponFace(data),324,35,'#fff6df',124,107);
  centerText(ctx,couponCondition(data),321,25,'#fff6df',291,336);
  offerProducts(ctx,data,400,true);
 }else{
  const rules=promotionRules(data);
  const count=rules.length;
  if(count){
   ticket(ctx,38,257,464,84);centerText(ctx,ruleText(data,rules[0],0),310,35,'#fff9e0',432);
   const smallHeight=76;
   rules.slice(1).forEach((rule,index)=>{
    const fullRow=index===count-2 && index%2===0,width=fullRow?464:227;
    const x=38+(index%2)*237,y=349+Math.floor(index/2)*(smallHeight+8);ticket(ctx,x,y,width,smallHeight);
    if(data.ruleType==='PICK_N' && smallHeight>=64){centerText(ctx,'¥'+money(rule.benefit),y+34,30,'#fff9e0',width-20,x+width/2);centerText(ctx,'任选'+money(rule.threshold)+'件',y+61,21,'#fff1d4',width-20,x+width/2);}
    else centerText(ctx,ruleText(data,rule,index+1),y+smallHeight/2+9,24,'#fff9e0',width-20,x+width/2);
   });
  }
  offerProducts(ctx,data,(count>1?472:391)+offset,false);
 }
 circle(ctx,270,811+offset,85,'#ffa04b');circle(ctx,270,811+offset,82,'#fff');imageInCard(ctx,data.qrImage,190,731+offset,160,160,80);
 rounded(ctx,78,908+offset,384,57,29,'#c98738');rounded(ctx,80,910+offset,380,53,27,gradient(ctx,0,910+offset,0,54,[[0,'#fff5b4'],[.5,'#fffde0'],[1,'#ffd672']]));
 centerText(ctx,'长按识别小程序，立享限时优惠',945+offset,22,'#aa6432',358);
}

export const SHARE_CARD_WIDTH=540;
export const SHARE_CARD_HEIGHT=432;
function rounded(ctx,x,y,width,height,radius,fill) {
 ctx.setFillStyle(fill);roundedPath(ctx,x,y,width,height,radius);ctx.fill();
}
function roundedPath(ctx,x,y,width,height,radius) {
 ctx.beginPath();ctx.moveTo(x+radius,y);ctx.lineTo(x+width-radius,y);ctx.quadraticCurveTo(x+width,y,x+width,y+radius);ctx.lineTo(x+width,y+height-radius);ctx.quadraticCurveTo(x+width,y+height,x+width-radius,y+height);ctx.lineTo(x+radius,y+height);ctx.quadraticCurveTo(x,y+height,x,y+height-radius);ctx.lineTo(x,y+radius);ctx.quadraticCurveTo(x,y,x+radius,y);ctx.closePath();
}
export function drawMarketingShareCard(ctx,data){
 const backdrop=ctx.createLinearGradient(0,0,540,432);backdrop.addColorStop(0,'#f886ce');backdrop.addColorStop(.48,'#f35bad');backdrop.addColorStop(1,'#9561f3');ctx.setFillStyle(backdrop);ctx.fillRect(0,0,540,432);
 for(const circle of [{x:40,y:28,r:65,c:'#ffffff20'},{x:505,y:390,r:90,c:'#ffffff15'}]){ctx.setFillStyle(circle.c);ctx.beginPath();ctx.arc(circle.x,circle.y,circle.r,0,Math.PI*2);ctx.fill();}
 rounded(ctx,18,20,504,350,26,'#fff9fc');
 rounded(ctx,375,20,147,62,22,'#f44f93');ctx.setFontSize(32);ctx.setFillStyle('#fff');ctx.fillText(data.categoryName||'店铺活动',395,62);
 if(data.shopAvatar)ctx.drawImage(data.shopAvatar,34,44,54,54);
 ctx.setFontSize(25);ctx.setFillStyle('#333');ctx.fillText(lines(ctx,data.shopName,255,1)[0]||'',100,82);
 (data.products||[]).slice(0,3).forEach((p,i)=>{const x=34+i*160;rounded(ctx,x,120,150,160,12,'#f2f2f6');if(p.image)ctx.drawImage(p.image,x,120,150,160);else{ctx.setFillStyle('#777');ctx.setFontSize(17);lines(ctx,p.name,126,3).forEach((line,n)=>ctx.fillText(line,x+12,178+n*25));}});
 const button=ctx.createLinearGradient(100,300,440,354);button.addColorStop(0,'#ffcc36');button.addColorStop(1,'#ff9715');rounded(ctx,100,300,340,54,27,button);
 ctx.setFillStyle('#fff');ctx.setFontSize(29);ctx.fillText(data.categoryName==='秒杀'?'立即抢 ›':'查看活动 ›',194,337);
 ctx.setFontSize(22);ctx.fillText(String(data.endsAt||'').replace('T',' ').slice(0,16)+' 结束',74,408);
}
