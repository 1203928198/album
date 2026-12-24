// 营销合成图片是本地临时文件，直接交给微信，避免普通商品图片URL转换。
export function shareMarketingCard(api,miniProgram,{title,summary,imageUrl,path}){
 if(!miniProgram || !miniProgram.originalId)return Promise.reject(new Error('未配置小程序原始ID'));
 if(!imageUrl)return Promise.reject(new Error('分享卡片尚未生成'));
 return new Promise((resolve,reject)=>api.share({provider:'weixin',scene:'WXSceneSession',type:5,title,summary,imageUrl,miniProgram:{id:miniProgram.originalId,path:path.replace(/^\//,''),type:Number(miniProgram.launchType??0),webUrl:miniProgram.webUrl},success:resolve,fail:()=>reject(new Error('微信分享失败或已取消'))}));
}

// Opening a menu is distinct from sending; the user chooses the recipient/channel.
export function shareMarketingPosterInMiniProgram(api,path){
 if(!path)return Promise.reject(new Error('分享海报尚未生成'));
 const menu=api.canIUse && api.canIUse('showShareImageMenu') && typeof api.showShareImageMenu==='function';
 return new Promise((resolve,reject)=>{
  if(menu)api.showShareImageMenu({path,success:()=>resolve('menu'),fail:error=>{
   if(/cancel/i.test((error||{}).errMsg||''))resolve('cancelled');
   else reject(new Error('图片分享菜单打开失败，请保存海报后分享'));
  }});
  else api.saveImageToPhotosAlbum({filePath:path,success:()=>resolve('saved'),fail:()=>reject(new Error('保存失败，请检查相册权限'))});
 });
}
