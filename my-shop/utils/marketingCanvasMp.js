export async function renderMarketingCanvasMp(api,width,height,data,draw,name) {
 const canvas=api.createOffscreenCanvas({type:'2d',width:width*2,height:height*2});
 const context=canvas.getContext('2d');context.scale(2,2);
 const image=src=>src?new Promise((resolve,reject)=>{const img=canvas.createImage();img.onload=()=>resolve(img);img.onerror=()=>reject(new Error('分享图片解码失败'));img.src=String(src).startsWith('static/')?'/'+src:src;}):Promise.resolve(null);
 const prepared={...data};
 for(const key of ['shopAvatar','qrImage','backgroundImage'])if(data[key])prepared[key]=await image(data[key]);
 if(data.products)prepared.products=await Promise.all(data.products.map(async p=>({...p,image:await image(p.image)})));
 const ctx={setFillStyle(value){context.fillStyle=value;},setFontSize(value){context.font=value+'px sans-serif';},setFontStyle(value){context.font=String(value).trim()+' '+context.font.replace(/^(?:(?:italic|bold)\s+)*/, '');},fillRect:(...v)=>context.fillRect(...v),fillText:(...v)=>context.fillText(...v),measureText:v=>context.measureText(v),drawImage:(...v)=>context.drawImage(...v)};
 for(const method of ['beginPath','moveTo','lineTo','quadraticCurveTo','closePath','fill','arc','save','restore','clip','createLinearGradient'])ctx[method]=(...values)=>context[method](...values);
 draw(ctx,prepared);
 const encoded=canvas.toDataURL('image/png');
 if(!encoded || !encoded.startsWith('data:image/png;base64,'))throw new Error('分享画布导出失败');
 const path=api.env.USER_DATA_PATH+'/'+String(name).replace(/[^a-zA-Z0-9_-]/g,'_')+'.png';
 await new Promise((resolve,reject)=>api.getFileSystemManager().writeFile({filePath:path,data:encoded.slice('data:image/png;base64,'.length),encoding:'base64',success:resolve,fail:()=>reject(new Error('分享图片保存失败'))}));
 return path;
}
