const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const vm=require('node:vm');
const babel=require('@babel/core');
const compiler=require('vue-template-compiler');
const Vue=require('vue');
const root=path.resolve(__dirname,'..');

function fixture(){
 const values={},requests=[];
 const uni={getStorageSync:key=>values[key]||'',getSystemInfoSync:()=>({})};
 const generic=new Proxy({__esModule:true,default:{},TIME_OPTIONS:[]},{get:(target,key)=>key in target?target[key]:()=>({})});
 const cache={};
 function load(file){
  if(cache[file])return cache[file];
  const source=fs.readFileSync(path.join(root,file),'utf8');
  const script=file.endsWith('.vue')?compiler.parseComponent(source).script.content:source;
  const code=babel.transformSync(script,{babelrc:false,configFile:false,plugins:[require.resolve('@babel/plugin-transform-modules-commonjs')]}).code;
  const module={exports:{}};
  vm.runInNewContext(`(function(require,module,exports){${code}\n})`,{uni,console,Promise,setTimeout,clearTimeout})(request=>request==='./skinDisplayStyles.js'?load('subpages/user/skinDisplayStyles.js'):generic,module,module.exports);
  cache[file]=module.exports;return module.exports;
 }
 const options=load('subpages/user/ShopPage.vue').default;
 const page=new Vue({data:{skinConfig:null,userId:29,storefrontMode:false},computed:{effectiveSkinKey:options.computed.effectiveSkinKey,skinColors:options.computed.skinColors,skinStyleVars:options.computed.skinStyleVars},methods:{applyShopSkinConfig:options.methods.applyShopSkinConfig,loadShopSkinConfig:options.methods.loadShopSkinConfig,loadShopDecorateConfigCore:options.methods.loadShopDecorateConfigCore}});
 page.$get=async url=>{requests.push(url);return {code:200,data:{skinConfig:'{"templateKey":"chunjie"}'}};};
 page.markDecorateConfigReady=()=>{};
 page.restoreCachedDecorateConfig=()=>{};
 return {page,options,values,requests,styles:load('subpages/user/skinDisplayStyles.js')};
}

test('original shop still applies its remote skin and CSS string variables',()=>{
 const f=fixture(),p=f.page;
 for(const mode of [false]){
  p.storefrontMode=mode;p.applyShopSkinConfig('{"templateKey":"chunjie","autoSwitch":true}');
  assert.equal(p.effectiveSkinKey,'chunjie');assert.equal(p.skinColors.primary,'#C42B1C');
  assert.equal(typeof p.skinStyleVars,'string');assert.ok(p.skinStyleVars.includes('--skin-header-bg:#1F3D63'));assert.ok(p.skinStyleVars.includes('--skin-page-bg:#FCEFE0'));assert.ok(!p.skinStyleVars.includes('[object Object]'));
 }
});

test('storefront ignores skin data and never requests the decoration or skin endpoint',async()=>{
 const f=fixture(),p=f.page;p.storefrontMode=true;
 p.skinConfig={templateKey:'chunjie'};assert.equal(p.effectiveSkinKey,'');assert.equal(p.skinStyleVars,'');
 await p.loadShopDecorateConfigCore();await p.loadShopSkinConfig(true);
 p.applyShopSkinConfig('{"templateKey":"chunjie"}');
 assert.deepEqual(f.requests,[]);assert.equal(p.skinConfig,null);assert.equal(p.skinStyleVars,'');
});

test('no skin, unknown keys and malformed data restore default colors',()=>{
 const f=fixture(),p=f.page;
 for(const raw of [null,'',{},'{}','{"templateKey":"missing"}','{"templateKey":"__proto__"}','{"templateKey":"constructor"}','[]','broken-json']){
  p.applyShopSkinConfig({templateKey:'chunjie'});p.applyShopSkinConfig(raw);
  assert.equal(p.effectiveSkinKey,'');assert.equal(p.skinColors,null);assert.equal(p.skinStyleVars,'');
 }
});

test('first decoration request supplies skin without duplicate overview fetches; refreshed config clears skin',async()=>{
 const f=fixture(),p=f.page;
 await p.loadShopDecorateConfigCore();await p.loadShopSkinConfig();
 assert.deepEqual(f.requests,['/shop/decorate/29']);assert.equal(p.effectiveSkinKey,'chunjie');
 p.$get=async()=>({code:200,data:{skinConfig:'{}'}});
 await p.loadShopDecorateConfigCore();assert.equal(p.skinStyleVars,'');
});

test('forced reload can change skin and requests denied to visitors degrade safely and can retry',async()=>{
 const f=fixture(),p=f.page;
 await p.loadShopSkinConfig();assert.equal(p.effectiveSkinKey,'chunjie');
 p.$get=async()=>({code:403});await p.loadShopSkinConfig(true);assert.equal(p.skinStyleVars,'');
 p._skinConfigLoadedFor='';p.$get=async()=>{throw Error('offline');};await p.loadShopSkinConfig();assert.equal(p._skinConfigLoadingFor,'');
 p.$get=async()=>({code:200,data:{skinConfig:'{"templateKey":"chunjie"}'}});await p.loadShopSkinConfig();assert.equal(p.effectiveSkinKey,'chunjie');
});

test('old owner or disposed shop responses cannot overwrite the current skin',async()=>{
 const f=fixture(),p=f.page,resolvers=[];
 p.$get=()=>new Promise(resolve=>resolvers.push(resolve));
 const old=p.loadShopSkinConfig();p.userId=30;const current=p.loadShopSkinConfig();
 resolvers[1]({code:200,data:{skinConfig:'{"templateKey":"chunjie"}'}});await current;
 resolvers[0]({code:200,data:{skinConfig:'{}'}});await old;assert.equal(p.effectiveSkinKey,'chunjie');
 const late=p.loadShopSkinConfig(true);p._shopPageDisposed=true;resolvers[2]({code:200,data:{skinConfig:'{}'}});await late;assert.equal(p.effectiveSkinKey,'chunjie');
});

test('original route refreshes the skin once after returning from saved decoration',async()=>{
 const f=fixture(),calls=[];
 f.values.__shop_decoration_just_saved__=100;
 const p={userId:29,isOwner:true,storefrontMode:false,categoryListLoadedAt:0,relockShopEntryTitle(){},loadShopSkinConfig:force=>calls.push(force)};
 await f.options.onShow.call(p);await f.options.onShow.call(p);assert.deepEqual(calls,[true]);
 assert.equal(f.values.__shop_decoration_just_saved__,100);
});
