<template>
 <view class="marketing-share-panel" :class="{'merchant-share-overlay':overlay,'inline-share-tools':customerInline}" :style="{top:overlay?overlayTop+'px':'auto'}">
  <template v-if="!customerInline">
  <view v-if="error" class="mk-error" @click="load">{{error}} · 点击重试</view>
  <template v-if="activity">
   <view class="share-preview" :class="{'merchant-share-preview':overlay}">
    <view :class="{'merchant-poster-frame':overlay && posterPath}">
    <scroll-view v-if="posterPath && longPoster" scroll-y class="share-long-poster-scroll"><image :src="posterPath" mode="widthFix" class="share-long-poster" @click="previewPoster" show-menu-by-longpress /></scroll-view>
    <image v-else-if="posterPath" :src="posterPath" mode="aspectFit" class="share-poster" @click="previewPoster" show-menu-by-longpress />
    <view v-else class="share-poster-status" @click="generatePoster"><view :class="{'share-generating':friendLoading||posterLoading}"><view v-if="friendLoading||posterLoading" class="share-generating-dots"><view v-for="dot in 3" :key="dot" class="share-generating-dot" /></view>{{friendLoading||posterLoading?'图片合成中…':posterError||'正在准备活动海报…'}}</view><text v-if="posterError">点击重试</text></view>
    </view>
    <view v-if="!overlay" class="share-copy-heading"><text>推广文案</text><text class="share-copy-action" @click="copyText">复制</text></view>
    <view v-if="!overlay" class="share-copy">{{promotionText}}</view>
    <view v-if="shortLinkError && !overlay" class="share-feedback">{{shortLinkError}}</view>
    <view v-if="friendError" class="share-feedback" @click="generateFriendCard">{{friendError}} · 点击重试</view>
   </view>
  </template>
   <view class="share-sheet">
    <view class="share-sheet-title">分享活动</view>
    <view class="share-actions">
     <!-- #ifdef MP-WEIXIN -->
     <button v-if="friendPath" open-type="share" class="share-action"><view class="share-action-icon"><image src="/static/wechat.png" /></view><text>{{overlay?'微信好友/群':'分享到好友'}}</text></button>
     <button v-else class="share-action" :disabled="!activity||friendLoading||posterLoading" @click="generateFriendCard"><view class="share-action-icon"><image src="/static/wechat.png" /></view><text>{{overlay?'微信好友/群':'分享到好友'}}</text></button>
     <!-- #endif -->
     <!-- #ifndef MP-WEIXIN -->
     <button class="share-action" :disabled="!activity||friendLoading||posterLoading" @click="shareFriend"><view class="share-action-icon"><image src="/static/wechat.png" /></view><text>{{overlay?'微信好友/群':'分享到好友'}}</text></button>
     <!-- #endif -->
     <button class="share-action" :disabled="!activity||posterLoading||friendLoading" @click="shareMoments"><view class="share-action-icon"><image class="share-moments-icon" src="https://qaw.wwyxc.xyz/api/files/images/public/friendcycle.png" mode="aspectFit" /></view><text>{{overlay?'朋友圈':'分享到朋友圈'}}</text></button>
     <button class="share-action" :disabled="!activity" @click="copyLink"><view class="share-action-icon"><image src="/static/marketing/share-link.svg" /></view><text>复制链接</text></button>
    </view>
    <button class="share-cancel" @click="close">取消</button>
   </view>
  </template>
  <!-- #ifndef MP-WEIXIN -->
  <canvas canvas-id="marketingFriend" style="position:absolute;left:-10000px;width:540px;height:432px" />
  <canvas canvas-id="marketingPoster" :style="{position:'absolute',left:'-10000px',top:'0',pointerEvents:'none',width:posterWidth+'px',height:posterHeight+'px'}" />
  <!-- #endif -->
 </view>
</template>
<script>
import {CATEGORY_NAMES,fromDefinition,ruleLabel} from '@/utils/marketingForm';
import {activitySharePath,activityCopyPath} from '@/utils/marketingNavigation';
import config from '@/config/env';
import {shareMarketingCard,shareMarketingPosterInMiniProgram} from '@/utils/marketingNativeShare';
import {POSTER_WIDTH,POSTER_HEIGHT,getMarketingPosterSize,drawMarketingPoster,drawMarketingShareCard,SHARE_CARD_WIDTH,SHARE_CARD_HEIGHT} from '@/utils/marketingPoster';
import {normalizeImageUrl} from '@/utils/imageUrl';
import {uploadUrl} from '@/utils/BaseUrl';
import {marketingPosterAvatarSource} from '@/utils/marketingPosterAvatar';
import {renderMarketingCanvasMp} from '@/utils/marketingCanvasMp';
export default {
 props:{customerInline:{type:Boolean,default:false},activityId:[String,Number],shareToken:{type:String,default:''},isMerchant:{type:Boolean,default:false},initialChannel:{type:String,default:''},overlay:{type:Boolean,default:false},redirectNonFlash:{type:Boolean,default:false}},
 data(){return{id:null,token:'',channel:'',merchant:false,activity:null,error:'',loading:false,sequence:0,posterLoading:false,posterError:'',posterPath:'',shortLink:'',shortLinkError:'',friendPath:'',inlinePreparation:null,friendLoading:false,friendError:'',posterWidth:POSTER_WIDTH,posterHeight:POSTER_HEIGHT,overlayTop:(uni.getSystemInfoSync().statusBarHeight||0)+96*(uni.getSystemInfoSync().windowWidth||375)/750};},
 computed:{longPoster(){return this.posterHeight>POSTER_HEIGHT;},categoryName(){return this.activity?CATEGORY_NAMES[this.activity.category]:'';},labels(){if(!this.activity)return[];const form=fromDefinition(this.activity);return form.rules.map(rule=>ruleLabel(form,rule));},path(){return this.activity?activitySharePath(this.activity,this.token):'';},copyPath(){return this.activity?activityCopyPath(this.activity,this.token):'';},link(){let base=config.webUrl || (config.wechatMiniProgram && config.wechatMiniProgram.webUrl) || '';/* #ifdef H5 */ if(typeof window!=='undefined')base=window.location.origin;/* #endif */return base.replace(/#.*$/,'').replace(/\/$/,'')+this.copyPath;},copyLinkValue(){let value=this.shortLink||this.link;
   // #ifndef H5
   value=this.shortLink;
   // #endif
   return value;},promotionText(){if(!this.activity)return'';if(this.activity.category==='SECKILL')return'🔥重磅来袭！！特价秒杀！！\n🥰数量有限先到先得！千万不要错过了！'+(this.copyLinkValue?'\n👉'+this.copyLinkValue:'');return this.activity.title+'\n'+this.labels.join('，')+'\n'+this.copyLinkValue;}},
 created(){this.id=this.activityId;this.channel=this.initialChannel;this.token=this.shareToken;this.merchant=this.isMerchant;this.load();},beforeDestroy(){this.sequence++;},
 methods:{
  shareMessage(){if(!this.activity||!this.friendPath)throw new Error('分享图片尚未准备好');return{title:this.activity.title,path:this.path,imageUrl:this.friendPath};},
  timelineMessage(){return{title:this.activity?this.activity.title:'店铺活动',query:'id='+this.id+(this.token?'&shareToken='+encodeURIComponent(this.token):'')};},
  async generateFriendCard(){if(!this.activity||this.friendLoading||this.posterLoading)return;this.friendLoading=true;this.friendError='';const sequence=this.sequence;try{const res=await this.$get('/marketing/products/'+this.id,{shareToken:this.token,page:1,size:3},{showLoading:false,showError:false});if(!res||res.code!==200)throw new Error((res&&res.message)||'分享商品加载失败');const products=await Promise.all((res.data.records||[]).map(async p=>({name:p.name,image:p.images&&p.images[0]?await this.imagePath(normalizeImageUrl(p.images[0],uploadUrl)):''})));const shop=await this.$get('/shop/header/user/'+this.activity.shopUserId,{}, {showLoading:false,showError:false});if(!shop||shop.code!==200)throw new Error((shop&&shop.message)||'店铺资料加载失败');if(sequence!==this.sequence)return;const cardData={shopName:shop.data.shopName||shop.data.ownerNickname,shopAvatar:shop.data.shopLogo||shop.data.ownerAvatar?await this.avatarPath(normalizeImageUrl(shop.data.shopLogo||shop.data.ownerAvatar,uploadUrl)):'',categoryName:this.activity.category==='SECKILL'?'秒杀':'店铺活动',products,endsAt:this.activity.endsAt};let path;
   // #ifdef MP-WEIXIN
   path=await renderMarketingCanvasMp(wx,SHARE_CARD_WIDTH,SHARE_CARD_HEIGHT,cardData,drawMarketingShareCard,'marketing_friend_'+this.id+'_'+Date.now());
   // #endif
   // #ifndef MP-WEIXIN
   const ctx=uni.createCanvasContext('marketingFriend',this);drawMarketingShareCard(ctx,cardData);await new Promise(resolve=>ctx.draw(false,resolve));path=await new Promise((resolve,reject)=>uni.canvasToTempFilePath({canvasId:'marketingFriend',width:SHARE_CARD_WIDTH,height:SHARE_CARD_HEIGHT,destWidth:SHARE_CARD_WIDTH*2,destHeight:SHARE_CARD_HEIGHT*2,fileType:'png',success:r=>resolve(r.tempFilePath),fail:()=>reject(new Error('分享卡片导出失败'))},this));
   // #endif
   if(sequence===this.sequence){this.friendPath=path;this.$emit('friend-ready',path);}}catch(e){if(sequence===this.sequence){this.friendError=e.message||'分享卡片生成失败';this.$emit('friend-error',this.friendError);}}finally{if(sequence===this.sequence)this.friendLoading=false;}},
  close(){this.$emit('close');},
  async load(){if(this.loading)return;this.loading=true;this.error='';const sequence=++this.sequence;try{const result=await this.$get((this.merchant?'/marketing/merchant/detail/':'/marketing/detail/')+this.id,{shareToken:this.token},{showLoading:false,showError:false});if(!result||result.code!==200)throw new Error((result&&result.message)||'活动加载失败');if(sequence!==this.sequence)return;this.activity=result.data;this.token=this.activity.shareToken||this.token;this.$emit('loaded',this.activity);}catch(e){if(sequence===this.sequence){this.error=e.message||'活动加载失败';if(this.customerInline)this.$emit('friend-error',this.error);if(this.merchant)this.previewFailed(this.error);}}finally{if(sequence===this.sequence)this.loading=false;}if(sequence===this.sequence&&this.activity){if(this.redirectNonFlash && this.merchant && this.activity.category!=='SECKILL')return;if(this.customerInline){this.inlinePreparation=this.generateFriendCard();await this.inlinePreparation;return;}await this.preparePreview();if(sequence!==this.sequence)return;if(this.channel==='moments')this.shareMoments();else if(this.channel==='friend')this.shareFriend();}},
  previewFailed(message){if(!this.merchant || !message)return false;this.sequence++;this.$emit('close');uni.showToast({title:message,icon:'none'});return true;},
  async preparePreview(){const sequence=this.sequence;await this.generateFriendCard();if(sequence!==this.sequence || this.previewFailed(this.friendError))return;await this.generatePoster();if(sequence!==this.sequence || this.previewFailed(this.posterError))return;if(!this.overlay)try{await this.prepareCopy();}catch(e){if(sequence===this.sequence)this.shortLinkError=e.message;}},
  async loadShortLink(){if(!this.activity)throw new Error('活动尚未加载');if(this.shortLink)return this.shortLink;const sequence=this.sequence;const result=await this.$get('/marketing/shortlink/'+this.id,{shareToken:this.token},{showLoading:false,showError:false});if(sequence!==this.sequence)throw new Error('分享页面已关闭');if(!result||result.code!==200||!result.data)throw new Error((result&&result.message)||'活动链接生成失败');this.shortLink=result.data;return this.shortLink;},
  async prepareCopy(){
   // #ifndef H5
   await this.loadShortLink();
   // #endif
  },
  async copyLink(){if(!this.activity)return;this.shortLinkError='';try{await this.prepareCopy();uni.setClipboardData({data:this.shortLink||this.link});}catch(e){this.shortLinkError=e.message;if(this.overlay)uni.showToast({title:e.message,icon:'none'});}},
  async copyText(){if(!this.activity)return;this.shortLinkError='';try{await this.prepareCopy();uni.setClipboardData({data:this.promotionText});}catch(e){this.shortLinkError=e.message;if(this.overlay)uni.showToast({title:e.message,icon:'none'});}},
  avatarPath(src){const raster=marketingPosterAvatarSource(src);if(raster!==src)console.warn('[marketing share] SVG头像使用默认海报头像');return this.imagePath(raster);},
  productPriceLabel(product){const prices=(product.variants||[]).map(v=>v.price).filter(v=>v!==null&&v!==undefined).map(Number).filter(Number.isFinite);if(!prices.length)return'';const min=Math.min(...prices),max=Math.max(...prices);return'¥'+(min===max?min.toFixed(2):min.toFixed(2)+'–'+max.toFixed(2))+'/件';},
  imagePath(src){return new Promise((resolve,reject)=>uni.getImageInfo({src,success:info=>resolve(info.path),fail:()=>reject(new Error('海报图片加载失败'))}));},
  async qrPath(data){
   // #ifdef H5
   return this.imagePath(data);
   // #endif
   // #ifdef MP-WEIXIN
   const file=wx.env.USER_DATA_PATH+'/marketing_qr_'+this.id+'_'+Date.now()+'.png';
   await new Promise((resolve,reject)=>uni.getFileSystemManager().writeFile({filePath:file,data:String(data).replace(/^data:image\/png;base64,/,''),encoding:'base64',success:resolve,fail:()=>reject(new Error('活动码图片保存失败'))}));
   return file;
   // #endif
   // #ifdef APP-PLUS
   const appQrFile='_doc/marketing_qr_'+this.id+'_'+Date.now()+'.png';
   return new Promise((resolve,reject)=>{const bitmap=new plus.nativeObj.Bitmap('marketing_'+Date.now());bitmap.loadBase64Data(data,()=>bitmap.save(appQrFile,{overwrite:true},()=>{bitmap.clear();resolve(appQrFile);},()=>{bitmap.clear();reject(new Error('活动码图片保存失败'));}),()=>{bitmap.clear();reject(new Error('活动码图片加载失败'));});});
   // #endif
  },
  async generatePoster(){if(!this.activity||this.posterLoading||this.friendLoading)return;this.posterLoading=true;this.posterError='';this.posterPath='';const sequence=this.sequence;let qrFile='';try{
   const results=await Promise.all([this.$get('/marketing/qrcode/'+this.id,{shareToken:this.token},{showLoading:false,showError:false}),this.$get('/marketing/products/'+this.id,{shareToken:this.token,page:1,size:3},{showLoading:false,showError:false})]);
   for(const result of results)if(!result||result.code!==200)throw new Error((result&&result.message)||'海报数据加载失败');
   if(!/^data:image\/png;base64,/.test(results[0].data||''))throw new Error('活动海报生成失败，请重试');
   qrFile=await this.qrPath(results[0].data);
   const products=await Promise.all((results[1].data.records||[]).map(async product=>({name:product.name,priceLabel:this.productPriceLabel(product),image:product.images&&product.images[0]?await this.imagePath(normalizeImageUrl(product.images[0],uploadUrl)):''})));
   if(sequence!==this.sequence)return;
   const shop=await this.$get('/shop/header/user/'+this.activity.shopUserId,{}, {showLoading:false,showError:false});
   if(!shop||shop.code!==200)throw new Error((shop&&shop.message)||'店铺资料加载失败');
   const posterData={shopName:shop.data.shopName||shop.data.ownerNickname,shopAvatar:shop.data.shopLogo||shop.data.ownerAvatar?await this.avatarPath(normalizeImageUrl(shop.data.shopLogo||shop.data.ownerAvatar,uploadUrl)):'',backgroundImage:this.activity.category==='SECKILL'?await this.imagePath('/subpages/marketing/static/marketing/seckill-header.jpg'):'',qrImage:qrFile,title:this.activity.title,category:this.activity.category,ruleType:this.activity.ruleType,rules:this.activity.rules,shippingThreshold:this.activity.shippingThreshold,categoryName:this.categoryName,labels:this.labels,startsAt:this.activity.startsAt,endsAt:this.activity.endsAt,productCount:Number(results[1].data.total),now:Date.now(),products};let path;
   // #ifdef MP-WEIXIN
   const dimensions=getMarketingPosterSize(posterData);this.posterWidth=dimensions.width;this.posterHeight=dimensions.height;
   path=await renderMarketingCanvasMp(wx,this.posterWidth,this.posterHeight,posterData,drawMarketingPoster,'marketing_poster_'+this.id+'_'+Date.now());
   // #endif
   // #ifndef MP-WEIXIN
   const dimensions=getMarketingPosterSize(posterData);this.posterWidth=dimensions.width;this.posterHeight=dimensions.height;await this.$nextTick();if(sequence!==this.sequence)return;
   const ctx=uni.createCanvasContext('marketingPoster',this);
   drawMarketingPoster(ctx,posterData);
   await new Promise(resolve=>ctx.draw(false,resolve));
   path=await new Promise((resolve,reject)=>uni.canvasToTempFilePath({canvasId:'marketingPoster',width:this.posterWidth,height:this.posterHeight,destWidth:this.posterWidth*2,destHeight:this.posterHeight*2,fileType:'png',success:result=>resolve(result.tempFilePath),fail:()=>reject(new Error('海报导出失败'))},this));
   // #endif
   if(sequence===this.sequence)this.posterPath=path;
  }catch(e){if(sequence===this.sequence)this.posterError=e.message||'海报生成失败';}finally{
   // 只清理本次营销临时活动码，不清理其他海报文件。
   // #ifdef MP-WEIXIN
   if(qrFile)uni.getFileSystemManager().unlink({filePath:qrFile});
   // #endif
   // #ifdef APP-PLUS
   if(qrFile)plus.io.resolveLocalFileSystemURL(qrFile,entry=>entry.remove(()=>{},()=>{}),()=>{});
   // #endif
   if(sequence===this.sequence)this.posterLoading=false;
  }},
  previewPoster(){if(this.posterPath)uni.previewImage({urls:[this.posterPath]});},
  async shareMoments(){if(this.inlinePreparation)await this.inlinePreparation;if(this.posterLoading)return;if(this.customerInline)uni.showLoading({title:'图片合成中…',mask:true});try{if(!this.posterPath)await this.generatePoster();if(!this.posterPath){uni.showToast({title:this.posterError||'海报生成失败，请重试',icon:'none'});return;}const sequence=this.sequence;try{await this.prepareCopy();await new Promise((resolve,reject)=>uni.setClipboardData({data:this.promotionText,showToast:false,success:resolve,fail:()=>reject(new Error('文案复制失败，请重试'))}));if(sequence!==this.sequence)return;uni.showToast({title:'文字已复制，分享到朋友圈时请粘贴',icon:'none',duration:1800});await new Promise(resolve=>setTimeout(resolve,1800));if(sequence!==this.sequence)return;}catch(e){this.posterError=e.message;uni.showToast({title:e.message,icon:'none'});return;}
   // #ifdef H5
   this.previewPoster();uni.showToast({title:'长按保存海报后分享到朋友圈',icon:'none'});
   // #endif
   // #ifdef MP-WEIXIN
   try{const result=await shareMarketingPosterInMiniProgram(wx,this.posterPath);if(result==='saved')uni.showToast({title:'海报已保存，请到朋友圈粘贴文案并分享',icon:'none'});}catch(e){uni.showToast({title:e.message,icon:'none'});}
   // #endif
   // #ifdef APP-PLUS
   uni.share({provider:'weixin',scene:'WXSceneTimeline',type:2,imageUrl:this.posterPath,fail:()=>uni.showToast({title:'朋友圈分享失败',icon:'none'})});
   // #endif
   }finally{if(this.customerInline)uni.hideLoading();}
  },
  async shareFriend(){if(this.inlinePreparation)await this.inlinePreparation;if(!this.activity||this.friendLoading||this.posterLoading)return;if(!this.friendPath)await this.generateFriendCard();if(!this.friendPath){uni.showToast({title:this.friendError||'分享卡片生成失败，请重试',icon:'none'});return;}try{
   // #ifdef H5
   await this.copyLink();if(!this.shortLinkError)uni.showToast({title:'链接已复制，请发送给好友',icon:'none'});
   // #endif
   // #ifdef APP-PLUS
   await shareMarketingCard(uni,config.wechatMiniProgram,{title:this.activity.title,summary:this.labels.join('，'),imageUrl:this.friendPath,path:this.path});
   // #endif
   }catch(e){uni.showToast({title:e.message||'分享失败',icon:'none'});}}
 }
};
</script>
<style lang="scss">
@import '../marketing.scss';
.marketing-share-panel{background:#bdbdbd;min-height:calc(100vh - 96rpx);padding-bottom:360rpx;box-sizing:border-box;}.merchant-share-overlay{position:fixed;bottom:0;left:0;right:0;z-index:50;background:rgba(30,33,40,.76);min-height:0;padding-bottom:0;}
.share-preview{padding:28rpx 28rpx 24rpx;color:#fff;}
.share-poster{display:block;width:420rpx;height:762rpx;max-height:48vh;margin:0 auto 40rpx;}
.share-long-poster-scroll{width:420rpx;height:762rpx;max-height:48vh;margin:0 auto 40rpx;}.share-long-poster{display:block;width:100%;}.merchant-poster-frame .share-long-poster-scroll{width:450rpx;height:816rpx;max-height:calc(100vh - 520rpx);margin:0;}
.share-poster-status{width:420rpx;height:762rpx;max-height:48vh;margin:0 auto 40rpx;display:flex;align-items:center;justify-content:center;flex-direction:column;font-size:26rpx;text-align:center;gap:18rpx;}
.share-generating{position:fixed;left:50%;top:50%;transform:translate(-50%,-50%);z-index:60;background:rgba(30,33,40,.88);color:#fff;border-radius:14rpx;padding:24rpx 30rpx;pointer-events:none;}.share-generating-dots{display:flex;justify-content:center;gap:10rpx;margin-bottom:20rpx;}.share-generating-dot{width:10rpx;height:10rpx;background:#fff;border-radius:50%;animation:marketing-loading-dot 1.2s infinite ease-in-out;}.share-generating-dot:nth-child(2){animation-delay:.2s;}.share-generating-dot:nth-child(3){animation-delay:.4s;}@keyframes marketing-loading-dot{0%,60%,100%{opacity:.25;}30%{opacity:1;}}
.share-copy-heading{display:flex;align-items:center;justify-content:space-between;font-size:26rpx;}
.share-copy-action{background:rgba(255,255,255,.15);border-radius:30rpx;padding:8rpx 24rpx;font-size:22rpx;}
.share-copy{white-space:pre-wrap;font-size:23rpx;line-height:1.6;word-break:break-all;margin-top:16rpx;}
.share-feedback{font-size:23rpx;line-height:1.5;margin-top:16rpx;}
.merchant-share-preview{position:absolute;top:30rpx;bottom:340rpx;left:0;right:0;display:flex;align-items:center;justify-content:center;padding:18rpx;}.merchant-poster-frame{padding:18rpx;background:rgba(16,17,23,.45);border-radius:22rpx;}.merchant-poster-frame .share-poster,.merchant-poster-frame .share-poster-status{width:450rpx;height:816rpx;max-height:calc(100vh - 520rpx);margin:0;}.merchant-share-preview .share-feedback{position:absolute;bottom:0;left:28rpx;right:28rpx;text-align:center;font-size:22rpx;}.share-sheet{position:fixed;bottom:0;left:0;right:0;background:#f5f6f7;border-radius:28rpx 28rpx 0 0;z-index:40;padding-bottom:env(safe-area-inset-bottom);}
.share-sheet-title{text-align:center;padding:28rpx 0;font-size:28rpx;font-weight:500;}
.share-actions{display:flex;padding:8rpx 28rpx 24rpx;}
.share-action{display:flex;flex-direction:column;align-items:center;justify-content:center;width:33.333333%;padding:12rpx 0;margin:0;background:transparent;border-radius:0;line-height:1.4;color:#555;font-size:22rpx;}
.share-action::after,.share-cancel::after{border:0;}
.share-action[disabled]{background:transparent;color:#888;}
.share-action-icon{width:84rpx;height:84rpx;background:#fff;border-radius:50%;display:flex;align-items:center;justify-content:center;margin-bottom:16rpx;}
.share-action-icon image{width:48rpx;height:48rpx;}
.share-moments-icon{width:44rpx;height:44rpx;}
.share-cancel{background:transparent;border-radius:0;border-top:1rpx solid #eee;margin:0;padding:20rpx;line-height:1.5;color:#222;font-size:28rpx;}
.marketing-share-panel.inline-share-tools{height:0;min-height:0;padding:0;background:transparent;pointer-events:none;overflow:visible}</style>
