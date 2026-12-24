const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('fs'),path=require('path'),vm=require('vm'),babel=require('@babel/core'),compiler=require('vue-template-compiler');
const root=path.resolve(__dirname,'..');
const plain=x=>JSON.parse(JSON.stringify(x));
function runtime(values={id:'7',token:'test-token'}) {
  const listeners=new Map();
  return {values,toasts:[],getStorageSync:k=>values[k],setStorageSync:(k,v)=>{values[k]=v;},removeStorageSync:k=>delete values[k],showToast(v){this.toasts.push(v);},showLoading(){},hideLoading(){},
    $on:(key,fn)=>{if(!listeners.has(key))listeners.set(key,new Set());listeners.get(key).add(fn);},$off:(key,fn)=>listeners.get(key)?.delete(fn),$emit:(key,v)=>listeners.get(key)?.forEach(fn=>fn(v)),listeners};
}
function load(file,uni=runtime(),cache=new Map()) {
  if(cache.has(file))return cache.get(file);
  const source=fs.readFileSync(path.join(root,file),'utf8');const script=file.endsWith('.vue')?compiler.parseComponent(source).script.content:source;
  const code=babel.transformSync(script,{babelrc:false,configFile:false,plugins:[require.resolve('@babel/plugin-transform-modules-commonjs')]}).code;
  const module={exports:{}};cache.set(file,module.exports);
  const fallback=new Proxy({__esModule:true,default:{}},{get:(o,k)=>k in o?o[k]:()=>({})});
  vm.runInNewContext(`(function(require,module,exports){${code}\n})`,{uni,console:{log(){},warn(){},error(){}},Date,Promise,Number,Set,Map,setTimeout,clearTimeout})(id=>{
    if(id.includes('BaseUrl'))return {baseURL:'https://api.example.test/api',uploadUrl:'https://api.example.test/api/files/'};
    if(id.startsWith('@/utils/')) {const relative=id.slice(2);if(fs.existsSync(path.join(root,relative)))return load(relative,uni,cache);}
    return fallback;
  },module,module.exports);cache.set(file,module.exports);return module.exports;
}
function fixture(options,extra={}) {
  const page={$set:(obj,key,value)=>{obj[key]=value;},...extra};
  function apply(o){(o.mixins||[]).forEach(apply);Object.assign(page,o.data?o.data.call(page):{});Object.entries(o.methods||{}).forEach(([k,fn])=>page[k]=fn.bind(page));}
  apply(options);Object.assign(page,extra);return page;
}
function method(file,name,scope={}) {
  const raw=fs.readFileSync(path.join(root,file),'utf8');
  const source=file.endsWith('.vue')?compiler.parseComponent(raw).script.content:raw;
  const ast=babel.parseSync(source,{babelrc:false,configFile:false});const object=ast.program.body.find(n=>n.type==='ExportDefaultDeclaration').declaration;
  const methods=object.properties.find(n=>n.key?.name==='methods').value;const fn=methods.properties.find(n=>n.key?.name===name);
  return vm.runInNewContext('({'+require('@babel/generator').default(fn).code+'})',scope)[name];
}
test('16.1: settings load each flag separately, errors keep buttons disabled and late account responses are discarded',async()=>{
  const uni=runtime(),options=load('subpages/shop/addProduct/mixins/productAiMixin.js',uni).default;const page=fixture(options);
  page.$get=async()=>({code:200,data:{barcodeEnabled:true,productCodeEnabled:false}});await page.loadRecognitionSettings();assert.deepEqual(plain(page.recognitionSettings),{barcodeEnabled:true,productCodeEnabled:false});
  page.$get=async()=>{throw new Error('network');};await page.loadRecognitionSettings();assert.equal(page.recognitionSettings.barcodeEnabled,false);
  let done;page.$get=()=>new Promise(resolve=>{done=resolve;});const task=page.loadRecognitionSettings();uni.values.id='8';done({code:200,data:{barcodeEnabled:true,productCodeEnabled:true}});await task;assert.equal(page.recognitionSettings.barcodeEnabled,false);
});
test('16.4: text button uses server policy once and never applies an old result to changed text or account',async()=>{
  const uni=runtime(),options=load('subpages/shop/addProduct/mixins/productAiMixin.js',uni).default;const page=fixture(options,{product:{description:'货号:AB-7'},$u:{toast(){}}});let calls=0,finish;
  page.recognitionSettings.productCodeEnabled=true;page.$post=(url,args)=>{calls++;assert.equal(url,'/user/recognition/text');assert.equal(args.kind,'productCode');return new Promise(resolve=>{finish=resolve;});};
  const task=page.recognizeProductCodeFromText();await page.recognizeProductCodeFromText();assert.equal(calls,1);finish({code:200,data:{value:'AB-7'}});await task;assert.equal(page.product.productCode,'AB-7');
  const stale=page.recognizeProductCodeFromText();page.product.description='改过文案';finish({code:200,data:{value:'OLD'}});await stale;assert.equal(page.product.productCode,'AB-7');
  const switched=page.recognizeProductCodeFromText();uni.values.id='8';finish({code:200,data:{value:'OTHER'}});await switched;assert.equal(page.product.productCode,'AB-7');
});
test('16.1/16.4: disabled or failed recognition cannot overwrite a manually entered value',async()=>{
  const uni=runtime(),options=load('subpages/shop/addProduct/mixins/productAiMixin.js',uni).default;let calls=0;const page=fixture(options,{product:{description:'文案',barcode:'manual'},$u:{toast(){}},$post:async()=>{calls++;return {code:403,message:'已关闭'};}});
  await page.recognizeBarcodeFromText();assert.equal(calls,0);page.recognitionSettings.barcodeEnabled=true;await page.recognizeBarcodeFromText();assert.equal(calls,1);assert.equal(page.product.barcode,'manual');assert.equal(page.recognitionBusy,false);
});
test('31.1: simultaneous components share config request and receive the same disabled entries',async()=>{
  const uni=runtime(),module=load('utils/featureEntries.js',uni);let calls=0,done;
  const request=()=>{calls++;return new Promise(resolve=>{done=resolve;});};const a=fixture(module.default,{$get:request}),b=fixture(module.default,{$get:request});module.default.created.call(a);module.default.created.call(b);
  assert.equal(calls,1);done({code:200,data:{materialSync:false,oneClickTransfer:true,autoTransfer:false}});await new Promise(resolve=>setImmediate(resolve));
  assert.equal(a.featureEntryEnabled('materialSync'),false);assert.equal(b.featureEntryEnabled('autoTransfer'),false);assert.equal(b.allowFeatureEntry('oneClickTransfer'),true);assert.equal(a.allowFeatureEntry('materialSync'),false);
  module.default.beforeDestroy.call(a);module.default.beforeDestroy.call(b);assert.equal(uni.listeners.get('FEATURE_ENTRIES_UPDATED').size,0);
});
test('11/12: invalid badge image falls back once; agent image hides; a new configured URL can display',()=>{
  const mixin=load('utils/badgeImages.js').default,page=fixture(mixin);const url='https://external.example.test/a.png';
  assert.equal(page.badgeImageSource(url,'/static/wxtag.png'),url);page.onBadgeImageError(url,'/static/wxtag.png');assert.equal(page.badgeImageSource(url,'/static/wxtag.png'),'/static/wxtag.png');assert.equal(page.badgeImageSource(url),'');
  page.onBadgeImageError(url,'/static/wxtag.png');assert.equal(page.badgeImageSource(url,'/static/wxtag.png'),'');assert.equal(page.badgeImageSource('https://external.example.test/b.png'),'https://external.example.test/b.png');
});
test('13: order media is a static cover, GIF uses API JPEG thumbnail, unknown GIF never animates',()=>{
  const {getOrderPoster}=load('utils/orderPosters.js');assert.equal(getOrderPoster('https://cdn.example.test/a.jpg'),'https://cdn.example.test/a.jpg');
  assert.equal(getOrderPoster('https://img.example.test/api/files/images/a.gif'),'https://api.example.test/api/files/thumb/160/images/a.gif');
  assert.equal(getOrderPoster('https://external.example.test/a.gif'),'/static/default-product.jpg');
  assert.equal(getOrderPoster({url:'https://external.example.test/a.gif',coverUrl:'https://external.example.test/cover.jpg'}),'https://external.example.test/cover.jpg');
  assert.ok(!/\.mp4(?:[?#]|$)/i.test(getOrderPoster('https://external.example.test/a.mp4')));
});
test('13: failed static order cover does not retry the animated/video original',()=>{
  const page=fixture(load('utils/orderPosters.js').default);const gif='https://img.example.test/api/files/images/a.gif';page.onOrderPosterError(gif);assert.equal(page.orderPoster(gif),'/static/default-product.jpg');page.onOrderPosterError(gif);assert.equal(page.orderPoster(gif),'');
});
test('01.2: nickname save trims input, preserves other profile fields and failed save preserves old nickname',async()=>{
  const uni=runtime({id:'7',token:'a',userInfo:{id:7,nickname:'原昵称',avatarUrl:'avatar'}}),save=method('utils/minePageOptions.js','submitNickname',{uni});
  const calls=[];const page={nicknameInput:'  新昵称  ',userInfo:{id:7,nickname:'原昵称'},showNicknamePopup:true,$post:async(url,data)=>calls.push([url,data]),info:async()=>{}};
  await save.call(page);assert.equal(calls[0][0],'/user/profile');assert.equal(calls[0][1].nickname,'新昵称');assert.equal(uni.values.userInfo.avatarUrl,'avatar');assert.equal(page.userInfo.nickname,'新昵称');assert.equal(page.showNicknamePopup,false);
  page.nicknameInput='不应保存';page.$post=async()=>{throw new Error('save failed');};await save.call(page);assert.equal(page.userInfo.nickname,'新昵称');
  page.nicknameInput=' ';page.$post=async()=>{throw new Error('blank must not request');};await save.call(page);assert.equal(page.userInfo.nickname,'新昵称');
});
test('41.2: all listed styles select through the same owner flow and guests never save shop configuration',()=>{
  const timers=[],select=method('subpages/user/ShopPage.vue','selectStyle',{setTimeout:fn=>{timers.push(fn);return timers.length;},clearTimeout(){}});
  for(const style of ['three-grid-a','three-grid-b','two-grid','two-fold','waterfall','shoujihao','moments','list']) {
    const calls=[];const page={effectiveCurrentStyle:'old',isOwner:true,closeStylePopup(){},applyLocalShopStyle:v=>calls.push(['local',v]),saveShopThemeToServer:v=>calls.push(['shop',v]),savePreviewStyleToServer:v=>calls.push(['preview',v])};select.call(page,style);timers.pop()();assert.deepEqual(calls,[['local',style],['shop',style],['preview',style]]);
  }
  const guest={effectiveCurrentStyle:'old',isOwner:false,closeStylePopup(){},setGuestTempStyle(v){this.style=v;},saveShopThemeToServer(){throw new Error('guest cannot write');}};select.call(guest,'list');timers.pop()();assert.equal(guest.style,'list');
});
