const assert = require('node:assert/strict');
const { test } = require('node:test');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const Vue = require('vue');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');
Vue.config.silent = true;
const root = path.resolve(__dirname, '..');
const plain = value => JSON.parse(JSON.stringify(value));
function runtime(initial = {}) {
  const values = { ...initial }, events = [], toasts = [], navigation = [];
  return { values, events, toasts, navigation, getStorageSync:k => values[k], setStorageSync:(k,v) => { values[k]=v; }, removeStorageSync:k => { delete values[k]; }, getStorageInfoSync:() => ({keys:Object.keys(values)}),
    $emit:(...args) => events.push(args), showToast:options => toasts.push(options), reLaunch:options => navigation.push(options), getSystemInfoSync:() => ({windowWidth:375,windowHeight:812,statusBarHeight:24}) };
}
function load(file, api = runtime(), mocks = {}) {
  const source = fs.readFileSync(path.join(root,file),'utf8');
  const script = file.endsWith('.vue') ? compiler.parseComponent(source).script.content : source;
  const code = babel.transformSync(script,{babelrc:false,configFile:false,plugins:[require.resolve('@babel/plugin-transform-modules-commonjs')]}).code;
  const module={exports:{}};
  vm.runInNewContext('(function(require,module,exports){'+code+'\n})',{
    uni:api,console:{log(){},warn(){},error(){}},Date,Map,Set,Promise,Number,
    setTimeout:(fn,ms) => { const timer=setTimeout(fn,ms); timer.unref(); return timer; },clearTimeout,
    setInterval:() => 1,clearInterval(){},getCurrentPages:() => []
  })(id => {
    if (mocks[id]) return mocks[id];
    if (id.endsWith('.vue') || id==='vuex') return {__esModule:true,default:{}};
    if (id.includes('BaseUrl')) return {__esModule:true,default:'https://api.example.invalid',uploadUrl:'https://files.example.invalid/'};
    if (id.includes('imageUrl')) return {normalizeImageUrl:(value,base) => /^https?:/.test(value) ? value : base+value,getVideoPosterUrl:value => value+'.jpg'};
    if (id.includes('imageCompress')) return {compressImageForUpload:async value => value};
    if (id.includes('photoPermission')) return {};
    if (id.includes('contact')) return {getCurrentUserId:() => '7'};
    const target = id.startsWith('@/') ? id.slice(2) : path.relative(root,path.resolve(path.dirname(path.join(root,file)),id));
    if (fs.existsSync(path.join(root,target))) return load(target,api,mocks);
    return {__esModule:true,default:{}};
  },module,module.exports);
  return module.exports;
}
function dialog(api=runtime()) { const component=load('subpages/shop/addProduct/components/EditSpecDetailDialog.vue',api).default; return new Vue(component); }
const sku=(color,size,image=[]) => ({specName:'规格',specValue:size,subSpecName:'颜色',subSpecValue:color,price:10,stock:5,image});

test('48: first selected specification saves uploaded image and edited values without switching tabs',async()=>{
  const page=dialog(); const result=page.open([sku('蓝色','M'),sku('黑色','L')]);
  assert.equal(page.currentTabIndex,0); const first=page.tabList[0].list[0]; first.price1='35';first.stock='8';
  page.handleSuccess([{filePath:'images/blue.png'}],first); await Vue.nextTick();page.confirm();
  const saved=plain(await result);assert.equal(saved[0].price,35);assert.equal(saved[0].stock,8);assert.deepEqual(saved[0].image,['images/blue.png']);assert.deepEqual(saved[1].image,[]);
});
test('48: upload in progress prevents confirmation or destroying its tab, then saves all images',async()=>{
  const api=runtime(),page=dialog(api);const result=page.open([sku('蓝色','M'),sku('黑色','L')]);page.$refs.uploader={isUploading:true};
  page.changeTab(1);page.confirm();assert.equal(page.currentTabIndex,0);assert.equal(page.show,true);assert.equal(api.toasts.length,2);
  page.$refs.uploader.isUploading=false;page.handleSuccess([{filePath:'old.png'},{filePath:'new.png'}],page.tabList[0].list[0]);page.confirm();assert.deepEqual(plain((await result)[0].image),['old.png','new.png']);
});
test('48: stale upload callback cannot alter a reopened dialog and zero stock/price survive round trip',async()=>{
  const page=dialog();const cancelled=page.open([sku('旧颜色','M')]);const stale=page.tabList[0].list[0];page.show=false;page.onClose();assert.equal(await cancelled,null);
  const result=page.open([{...sku('新颜色','L'),price:0,stock:0}]);page.handleSuccess([{filePath:'stale.png'}],stale);page.confirm();const saved=plain(await result);assert.equal(saved[0].price,0);assert.equal(saved[0].stock,0);assert.deepEqual(saved[0].image,[]);
});
test('48: specification uploader never sends pending blank paths and completion preserves earlier images',async()=>{
  const api=runtime(),component=load('subpages/shop/addProduct/components/CustomUploader/CustomUploader.vue',api).default;
  const uploader=new Vue({...component,propsData:{emitPending:false,silentUpload:true}});const emitted=[];uploader.$on('success',files=>emitted.push(plain(files)));
  component.watch.selectedFiles.handler.call({previousFilesLength:0,emitPending:false,$emit:()=>{throw new Error('pending path emitted');}},[{pendingUpload:true,filePath:''}],[]);
  uploader.selectedFiles=[{uuid:'old',filePath:'images/old.png',pendingUpload:false,fileType:'image'}];await Vue.nextTick();emitted.length=0;
  uploader.$image={uploadMultiple:async()=>[{success:true,data:{code:200,data:{filePath:'images/new.png',docId:77}}}]};
  await uploader.uploadFiles(['wxfile://new.png'],[{fileType:'image'}]);
  assert.deepEqual(emitted[emitted.length-1].map(file=>file.filePath),['images/old.png','images/new.png']);
});
test('25: recovery form rejects invalid phones, mismatched passwords and duplicate submissions',async()=>{
  const api=runtime(),page=new Vue(load('subpages/login/resetPassword.vue',api).default);let calls=0;page.$post=async()=>{calls++;return{code:200,data:7};};
  await page.submit();assert.equal(calls,0);page.phone='13800000007';page.code='123456';page.password='new-pass';page.confirmation='different';await page.submit();assert.equal(calls,0);
  page.confirmation=page.password;page.submitting=true;await page.submit();assert.equal(calls,0);
});
test('25: successful reset invalidates only the recovered account and never clears another active account',async()=>{
  const api=runtime({id:'8',token:'other-token'}),invalidated=[];const page=new Vue(load('subpages/login/resetPassword.vue',api,{'@/utils/accountSessions.js':{invalidateSavedAccount:id=>invalidated.push(id),clearAccountContext:()=>{throw new Error('other account cleared');}}}).default);
  Object.assign(page,{phone:'13800000007',code:'123456',password:'new-pass',confirmation:'new-pass'});let sent;
  page.$post=async(url,data)=>{sent={url,data:plain(data)};return{code:200,data:7};};await page.submit();
  assert.equal(sent.url,'/user/auth/password-reset');assert.equal(sent.data.newPassword,'new-pass');assert.deepEqual(invalidated,['7']);assert.equal(api.values.token,'other-token');assert.equal(page.password,'');assert.equal(page.code,'');assert.equal(api.navigation[0].url,'/subpages/login/login');
});
test('25: resetting the active account clears its state and emits logout events after success',async()=>{
  const api=runtime({id:'7',token:'old-token'}),page=new Vue(load('subpages/login/resetPassword.vue',api).default);
  Object.assign(page,{phone:'13800000007',code:'123456',password:'new-pass',confirmation:'new-pass'});page.$post=async()=>({code:200,data:7});await page.submit();
  assert.equal(api.values.token,undefined);assert.ok(api.events.some(event=>event[0]==='APP_SESSION_EXPIRED'));
});
test('25: recovery remains an anonymous entry and cannot become the post-login redirect target',()=>{
  const api=runtime(),redirect=load('utils/login-redirect.js',api,{'@/utils/h5ShopEntry.js':{getH5ShortLinkFromPath:()=>'',getH5BareHost:()=>'',isPlatformApiHost:()=>false}});
  assert.equal(redirect.isPublicEntryUrl('/subpages/login/resetPassword?phone=13800000007'),true);
  redirect.setPostLoginRedirect('/subpages/login/resetPassword');assert.equal(redirect.consumePostLoginRedirect(),undefined);
});
test('20.2: selecting recipients preserves choices across search pages and discards stale responses',async()=>{
  const api=runtime(),page=new Vue(load('subpages/shop/addProduct/components/ViewerUsersDialog.vue',api).default);let resolve;
  page.$get=()=>new Promise(done=>{resolve=done;});const result=page.open(['8'],[{userId:8,nickname:'已选用户'}]);
  page.changeSelection({detail:{value:['8']}});page.search();const latest=resolve;latest({code:200,data:{list:[{id:9,nickname:'新用户'}]}});await Vue.nextTick();await Promise.resolve();
  page.changeSelection({detail:{value:['9']}});page.confirm();const selected=plain(await result);assert.deepEqual(selected.ids,['8','9']);assert.equal(page.show,false);
});
test('20.2/20.3: visibility normalization keeps selected-user mode and validates public time',()=>{
  const options=load('utils/productBatchOptions.js');assert.equal(options.normalizeProductVisibility('指定用户可见'),'2');
  assert.equal(options.resolvePublicSchedule(false,''),null);assert.throws(()=>options.resolvePublicSchedule(true,'bad'),/公开/);
  const tomorrow=new Date(Date.now()+86400000);const time=options.formatScheduleTime(tomorrow);assert.equal(options.resolvePublicSchedule(true,time),time);
});
