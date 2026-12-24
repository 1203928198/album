const {test} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');
const root = path.resolve(__dirname,'..');
const plain = value => JSON.parse(JSON.stringify(value));

function fixture() {
  const values = {token:'account-a',id:29};
  const calls = [], handlers = new Map(), timers = new Map();
  let timerId=0;
  const uni = {getStorageSync:key=>values[key],getSystemInfoSync:()=>({statusBarHeight:24}),
    $on(event,handler){if(!handlers.has(event))handlers.set(event,new Set());handlers.get(event).add(handler);},
    $off(event,handler){if(handlers.has(event))handlers.get(event).delete(handler);},
    $emit(event,payload){for(const handler of handlers.get(event)||[])handler(payload);}};
  for (const name of ['navigateTo','switchTab','showModal','showToast','stopPullDownRefresh']) uni[name] = value => calls.push([name,value]);
  const shared = {name:'shared-shop'};
  const generic = new Proxy({__esModule:true,default:{}},{get:(target,key)=>key in target ? target[key] : () => ({})});
  const modules = {};
  function load(file) {
    if (modules[file]) return modules[file];
    const source = fs.readFileSync(path.join(root,file),'utf8');
    const script = file.endsWith('.vue') ? compiler.parseComponent(source).script.content : source;
    const code = babel.transformSync(script,{babelrc:false,configFile:false,plugins:[require.resolve('@babel/plugin-transform-modules-commonjs')]}).code;
    const module = {exports:{}};
    vm.runInNewContext(`(function(require,module,exports){${code}\n})`,{uni,console,Promise,
      setTimeout:fn=>{const id=++timerId;timers.set(id,fn);return id;},clearTimeout:id=>timers.delete(id)})(request => {
      if (request === './ShopPage.vue') return {__esModule:true,default:shared};
      if (request.includes('storefrontPageHooks')) return load('subpages/user/storefrontPageHooks.js');
      if (request.includes('/contact.js')) return {getCurrentUserId:()=>values.id || (values.userInfo || {}).userId || (values.userInfo || {}).id};
      if (request.includes('customerServiceConfig')) return {loadCustomerServiceConfig:async()=>{},openCustomerService:()=>false};
      return generic;
    },module,module.exports);
    modules[file]=module.exports;
    return module.exports;
  }
  function host(file) {
    const component = load(file).default;
    const ticks = [];
    const page = {...component.data && component.data(),$refs:{},$nextTick:fn=>ticks.push(fn)};
    for(const [key,method] of Object.entries(component.methods)) page[key]=method.bind(page);
    return {page,component,tick(){while(ticks.length)ticks.shift()();}};
  }
  function shop() {
    const hookCalls=[];
    const hooks={};
    for(const name of ['onLoad','onShow','onReady','onHide','onUnload','onPullDownRefresh','onShow1']) hooks[name]=function(value){hookCalls.push([name,value,this]);};
    hooks.onShopPageReady=hooks.onReady;
    hooks.onShareAppMessage=function(){return {title:'真实店铺',path:'/subpages/user/user?userId=29'};};
    return {$options:hooks,hookCalls,backgroundTasksStarted:true};
  }
  return {load,host,shop,values,calls,uni,shared,handlers,timers};
}

test('both shop routes use the same actual business component with its original operation handlers',()=>{
  const f=fixture();
  for(const file of ['subpages/user/user.vue','subpages/user/storefront.vue']) assert.equal(f.load(file).default.components.ShopPage,f.shared);
  const source=fs.readFileSync(path.join(root,'subpages/user/ShopPage.vue'),'utf8');
  const script=compiler.parseComponent(source).script.content;
  const ast=babel.parseSync(script,{babelrc:false,configFile:false});
  const options=ast.program.body.find(item=>item.type==='ExportDefaultDeclaration').declaration;
  const methods=options.properties.find(item=>item.key.name==='methods').value.properties.map(item=>item.key.name);
  for(const name of ['shopList','fetchPinnedProducts','handleSearch','handlesearchs','photoSearch','selectStyle','selectSortType','handleMallCategoryClick','handleBatchManage','gotoBatchShare','publishGoods','shareShop','handleLoginSuccess']) assert.ok(methods.includes(name),name);
  assert.match(source,/if \(this.storefrontMode\) \{\s*this.shopContentVisible = true;\s*this.startBackgroundTasks\(\);/);
  const mixin=f.load('subpages/user/mixins/storefrontMixin.js').default;
  assert.equal(mixin.props.storefrontMode.default,false);
});

test('original route preserves share query, hook context, refresh and synchronous share return',()=>{
  const f=fixture(),h=f.host('subpages/user/user.vue'),shop=f.shop();
  const query={from:'share',shopLink:'real-link',userId:'51',tab:'2'};
  h.component.onLoad.call(h.page,query);
  h.component.onShow.call(h.page);
  h.component.onReady.call(h.page);
  h.page.$refs.shop=shop;
  h.component.mounted.call(h.page);h.tick();
  assert.deepEqual(shop.hookCalls.map(call=>call[0]),['onLoad','onShow','onReady']);
  assert.equal(shop.hookCalls[0][1],query);
  assert.ok(shop.hookCalls.every(call=>call[2]===shop));
  assert.equal(h.component.onShareAppMessage.call(h.page).path,'/subpages/user/user?userId=29');
  h.component.onPullDownRefresh.call(h.page);
  h.component.onHide.call(h.page);
  h.component.onUnload.call(h.page);
  assert.deepEqual(shop.hookCalls.slice(-3).map(call=>call[0]),['onPullDownRefresh','onHide','onUnload']);
});

test('new shop opens current account once and remounts after account change or logout',()=>{
  const f=fixture(),h=f.host('subpages/user/storefront.vue'),shop=f.shop();
  h.component.onLoad.call(h.page,{userId:'other-shop',from:'share'});
  h.component.onShow.call(h.page);h.component.onReady.call(h.page);
  h.page.$refs.shop=shop;h.component.mounted.call(h.page);h.tick();
  assert.equal(h.page.accountId,'29');
  assert.deepEqual(shop.hookCalls.map(call=>call[0]),['onLoad','onShow','onReady']);
  assert.deepEqual(plain(shop.hookCalls[0][1]),{});
  h.component.onHide.call(h.page);h.component.onShow.call(h.page);
  assert.equal(shop.hookCalls.at(-1)[0],'onShow1');
  f.values.id=30;f.values.token='account-b';
  h.component.onShow.call(h.page);
  assert.equal(shop.hookCalls.at(-1)[0],'onUnload');
  const next=f.shop();h.page.$refs.shop=next;h.tick();
  assert.equal(h.page.accountId,'30');
  assert.deepEqual(next.hookCalls.map(call=>call[0]),['onLoad','onShow','onReady']);
  f.values.token='';h.component.onShow.call(h.page);h.page.$refs={};h.tick();
  assert.equal(h.page.accountId,'');
  assert.equal(next.hookCalls.at(-1)[0],'onUnload');
  h.component.onUnload.call(h.page);
  assert.equal(h.page._shopHooks.length,0);
});

test('logged out shop does not load protected shop data and login rebuilds own shop',()=>{
  const f=fixture();f.values.token='';
  const h=f.host('subpages/user/storefront.vue');
  h.component.onLoad.call(h.page);h.component.onShow.call(h.page);h.component.mounted.call(h.page);h.tick();
  assert.equal(h.page.accountId,'');assert.equal(h.page._shopHooks.length,0);
  f.values.token='account-a';h.page.syncStorefrontAccount();
  const shop=f.shop();h.page.$refs.shop=shop;h.tick();
  assert.deepEqual(shop.hookCalls.map(call=>call[0]),['onLoad','onShow','onReady']);
});

test('merged lifecycle bridge invokes all mixin hooks and preserves share payload',()=>{
  const f=fixture(),events=[];
  const shop={$options:{onShow:[function(v){events.push([this,v]);},function(){events.push([this,'second']);}],onShareAppMessage(){return {path:'/real-share'};}}};
  const call=f.load('subpages/user/storefrontPageHooks.js').forwardShopPageHook;
  call(shop,'onShow','first');assert.deepEqual(events,[[shop,'first'],[shop,'second']]);
  assert.equal(call(shop,'onShareAppMessage').path,'/real-share');
  assert.equal(call(shop,'missing'),undefined);
});

test('header contains only original album elements and reuses the Mine exchange icon',()=>{
  const f=fixture(),header=f.load('subpages/user/components/StorefrontHeader.vue').default;
  const Vue=require('vue');Vue.config.silent=true;
  const source=fs.readFileSync(path.join(root,'subpages/user/components/StorefrontHeader.vue'),'utf8');
  const compiled=compiler.compileToFunctions(compiler.parseComponent(source).template.content);
  const page=new Vue({...header,propsData:{title:'测试店铺',metrics:[{label:'上新',value:4},{label:'总数',value:48},{label:'人气',value:100}],userInfo:{isVip:1}},...compiled});
  const read=node=>(node.text||'')+(node.children||[]).map(read).join('');
  const text=read(page._render());
  for(const label of ['测试店铺','VIP','上新 4','总数 48','人气 100'])assert.ok(text.includes(label),label);
  assert.ok(!text.includes('搜索'));
  for(const label of ['粉丝','好友','钱包','会员中心','云空间','二维码','进入主页','设置','应用中心','联系客服','交易指南','我买的'])assert.ok(!text.includes(label),label);
  const icon='https://qaw.wwyxc.xyz/api/files/images/public/Exchange.png';
  assert.ok(source.includes(icon));assert.ok(fs.readFileSync(path.join(root,'pages/mine/mine.vue'),'utf8').includes(icon));
  assert.ok(!source.includes("'account'"));
});

test('storefront keeps three statistics and omits the notice block',()=>{
 const f=fixture(),m=f.load('subpages/user/mixins/storefrontMixin.js').default;
 assert.deepEqual(plain(m.computed.storefrontMetrics.call({pushStatus:{todayDynamicCount:4,totalDynamicCount:48},shopVisitCount:100})),[{label:'上新',value:4},{label:'总数',value:48},{label:'人气',value:100}]);
 assert.deepEqual(plain(m.computed.storefrontMetrics.call({pushStatus:{todayDynamicCount:0,totalDynamicCount:null},shopVisitCount:null})),[{label:'上新',value:0},{label:'总数',value:'—'},{label:'人气',value:'—'}]);
 assert.equal(m.methods.loadStorefrontOverview,undefined);
 const source=fs.readFileSync(path.join(root,'subpages/user/ShopPage.vue'),'utf8');
 assert.ok(!source.includes('storefront-notice'));assert.ok(!source.includes('storefront-product-tools'));assert.ok(!source.includes('storefront-publish'));
 assert.ok(source.includes('<view class="shop-tabs">'));
});

test('header actions call only original search, photo search, decoration and share handlers',()=>{
 const f=fixture(),m=f.load('subpages/user/mixins/storefrontMixin.js').default,actions=[];
 const page={shareShop:()=>actions.push('share'),decorateShop:()=>actions.push('decorate'),handlesearchs:()=>actions.push('search'),photoSearch:()=>actions.push('photo')};
 for(const action of ['search','photo','decorate','share','account','settings','member','wallet','qrcode'])m.methods.onStorefrontAction.call(page,action);
 assert.deepEqual(actions,['search','photo','decorate','share']);assert.deepEqual(f.calls,[]);
});

test('native child ready cannot run shop initialization before the host forwards it',()=>{
  const f=fixture(),options=f.load('subpages/user/ShopPage.vue').default;
  assert.equal(options.onReady,undefined);
  assert.equal(typeof options.onShopPageReady,'function');
  let measures=0;
  const shop={$options:options,measureFullscreenHeaderHeight(){measures++;}};
  // uni-mp-weixin 的组件 ready 会自动执行 $options.onReady；此处不再包含业务钩子。
  if(options.onReady)options.onReady.call(shop);
  assert.equal(measures,0);
  f.load('subpages/user/storefrontPageHooks.js').forwardShopPageHook(shop,'onReady');
  assert.equal(measures,1);
});

test('pull refresh reloads the original shop, profile, products and statistics',async()=>{
  const f=fixture(),options=f.load('subpages/user/ShopPage.vue').default,calls=[];
  const page={fromShare:false,storefrontMode:true,lastShopHomeFetchAt:99};
  for(const name of ['loadShopHomeAsync','loadUserInfoAsync','refreshProductList','checkPushStatusAsync'])page[name]=arg=>{calls.push([name,arg]);return Promise.resolve();};
  await options.methods.refreshShopPage.call(page);
  assert.equal(page.lastShopHomeFetchAt,0);
  assert.deepEqual(calls.map(call=>call[0]),['loadShopHomeAsync','loadUserInfoAsync','refreshProductList','checkPushStatusAsync']);
  assert.equal(calls[0][1],true);assert.equal(calls[1][1],true);assert.equal(calls[3][1],true);
  calls.length=0;page.fromShare=true;page.storefrontMode=false;
  await options.methods.refreshShopPage.call(page);
  assert.deepEqual(calls.map(call=>call[0]),['loadShopHomeAsync','loadUserInfoAsync','refreshProductList']);
});

test('pull refresh prevents duplicate requests and always clears the native refresh state',async()=>{
  const f=fixture(),options=f.load('subpages/user/ShopPage.vue').default;
  let done,count=0,stopped=0;
  f.uni.stopPullDownRefresh=()=>stopped++;
  const page={refreshTriggered:false,refreshShopPage(){count++;return new Promise(resolve=>done=resolve);}};
  const first=options.methods.onScrollViewRefresh.call(page);
  assert.equal(page.refreshTriggered,true);
  await options.methods.onScrollViewRefresh.call(page);assert.equal(count,1);
  done();await first;assert.equal(page.refreshTriggered,false);assert.equal(stopped,1);
  page.refreshShopPage=()=>Promise.reject(new Error('模拟断网'));
  await options.methods.onScrollViewRefresh.call(page);
  assert.equal(page.refreshTriggered,false);assert.equal(stopped,2);
});

test('page metadata stays at the page root and category lock propagates out of the shared component',()=>{
  const f=fixture(),source=fs.readFileSync(path.join(root,'subpages/user/ShopPage.vue'),'utf8');
  assert.ok(!compiler.parseComponent(source).template.content.includes('<page-meta'));
  for(const file of ['subpages/user/user.vue','subpages/user/storefront.vue']){
    const template=compiler.parseComponent(fs.readFileSync(path.join(root,file),'utf8')).template.content.trim();
    assert.ok(template.startsWith('<page-meta '));
    assert.ok(template.includes('@page-scroll-lock="shopScrollLocked=$event"'));
  }
  const emitted=[];
  const options=f.load('subpages/user/ShopPage.vue').default;
  options.watch.categorySheetOpen.call({$emit:(...args)=>emitted.push(args)},true);
  options.watch.categorySheetOpen.call({$emit:(...args)=>emitted.push(args)},false);
  assert.deepEqual(emitted,[['page-scroll-lock',true],['page-scroll-lock',false]]);
});

test('late decoration readiness and delayed visit polling cannot restart a disposed shop',async()=>{
  const f=fixture(),options=f.load('subpages/user/ShopPage.vue').default;
  const page={_shopPageDisposed:true,backgroundTasksStarted:false,shopContentVisible:false};
  await options.methods.startBackgroundTasks.call(page);
  options.methods.onShopDecorateReady.call(page);
  assert.equal(page.backgroundTasksStarted,false);assert.equal(page.shopContentVisible,false);
  let stopped=0;
  page.stopShopVisitAutoRefresh=()=>stopped++;
  options.methods.startShopVisitAutoRefresh.call(page);
  page._shopPageDisposed=false;page._shopPageVisible=false;
  options.methods.startShopVisitAutoRefresh.call(page);
  assert.equal(stopped,2);assert.equal(page.shopVisitPollTimer,undefined);
  const unloaded={$options:options,pauseShopDecorationVideos:options.methods.pauseShopDecorationVideos};
  for(const name of ['closeDecorateVideoPlayer','stopShopVisitAutoRefresh','clearProductListFallbackTimer','clearProductListWatchdogTimer','clearNavbarScrollTimer','clearProductListResyncTimer','clearProductListViewportFillTimer','exitAndroidTransparentNavigationBar'])unloaded[name]=()=>{};
  options.onUnload.call(unloaded);
  assert.equal(unloaded._shopPageDisposed,true);assert.equal(unloaded._shopPageVisible,false);
  let resolve,ready=0;
  const pendingPage={userId:29,_shopPageDisposed:false,$get:()=>new Promise(done=>resolve=done),markDecorateConfigReady:()=>ready++};
  const pending=options.methods.loadShopDecorateConfigCore.call(pendingPage);
  pendingPage._shopPageDisposed=true;
  resolve({code:200,data:{signBoard:'{"style":"classic"}'}});await pending;
  assert.equal(ready,0);assert.equal(pendingPage.decorateServerSignBoard,undefined);
});

test('authenticated account is available in the first render and token refresh preserves the existing shop',()=>{
  const f=fixture(),h=f.host('subpages/user/storefront.vue'),shop=f.shop();
  assert.equal(h.page.accountId,'29');assert.equal(h.page.authState,'ready');
  h.component.onLoad.call(h.page);h.component.onShow.call(h.page);
  h.page.$refs.shop=shop;h.component.mounted.call(h.page);h.tick();
  const revision=h.page.shopRevision,hookCount=shop.hookCalls.length;
  f.values.token='refreshed-account-a';f.uni.$emit('AUTH_READY');h.tick();
  assert.equal(h.page.shopRevision,revision);
  assert.equal(shop.hookCalls.length,hookCount);
  h.component.onUnload.call(h.page);
});

test('silent login waits without a guest flash and AUTH_READY mounts the shop without another page show',()=>{
  const f=fixture();delete f.values.token;delete f.values.id;f.values.__silent_login_in_progress__=true;
  const h=f.host('subpages/user/storefront.vue');
  h.component.onLoad.call(h.page);h.component.onShow.call(h.page);h.component.mounted.call(h.page);h.tick();
  assert.equal(h.page.authState,'pending');assert.equal(h.page.accountId,'');assert.equal(h.page._shopHooks.length,0);
  f.values.token='account-a';f.values.id=29;f.uni.$emit('AUTH_READY');
  const shop=f.shop();h.page.$refs.shop=shop;h.tick();
  assert.equal(h.page.authState,'ready');assert.equal(h.page.accountId,'29');assert.equal(f.timers.size,0);
  assert.deepEqual(shop.hookCalls.map(call=>call[0]),['onLoad','onShow','onReady']);
  h.component.onUnload.call(h.page);
});

test('explicit login failure resolves the guest view even before the global pending flag is cleared',()=>{
  const f=fixture();f.values.token='';f.values.__silent_login_in_progress__=true;
  const h=f.host('subpages/user/storefront.vue');h.component.onLoad.call(h.page);
  assert.equal(h.page.authState,'pending');
  f.uni.$emit('SILENT_LOGIN_FAILED',{reason:'network'});
  assert.equal(h.page.authState,'guest');assert.equal(h.page.accountId,'');assert.equal(f.timers.size,0);
  h.component.onUnload.call(h.page);
});

test('slow authentication keeps the placeholder with a fallback action and unload removes listeners and timers',()=>{
  const f=fixture();f.values.token='';f.values.__silent_login_in_progress__=true;
  const h=f.host('subpages/user/storefront.vue');h.component.onLoad.call(h.page);
  const [id,timeout]=[...f.timers][0];f.timers.delete(id);timeout();
  assert.equal(h.page.authState,'pending');assert.equal(h.page.authSlow,true);
  h.component.onUnload.call(h.page);
  assert.ok([...f.handlers.values()].every(handlers=>handlers.size===0));assert.equal(f.timers.size,0);
  f.values.token='late-token';f.values.id=55;f.uni.$emit('AUTH_READY');h.tick();
  assert.equal(h.page.accountId,'');assert.equal(h.page._shopHooks.length,0);
});

test('account switch clears the old shop immediately and reads the new snapshot after synchronous account writes',()=>{
  const f=fixture(),h=f.host('subpages/user/storefront.vue');h.component.onLoad.call(h.page);
  delete f.values.token;delete f.values.id;f.uni.$emit('ACCOUNT_CONTEXT_CHANGED');
  assert.equal(h.page.accountId,'');
  f.values.token='account-b';f.values.id=30;h.tick();
  assert.equal(h.page.accountId,'30');assert.equal(h.page.authState,'ready');
  h.component.onUnload.call(h.page);
});

test('loading header requests no images and reveals its avatar only after image load',()=>{
  const f=fixture(),header=f.load('subpages/user/components/StorefrontHeader.vue').default;
  const Vue=require('vue');Vue.config.silent=true;
  const template=compiler.parseComponent(fs.readFileSync(path.join(root,'subpages/user/components/StorefrontHeader.vue'),'utf8')).template.content;
  const component=new Vue({...header,...compiler.compileToFunctions(template),propsData:{loading:true,avatar:'https://media.example.test/avatar.jpg'}});
  const nodes=(node,tag)=>(node.tag===tag?[node]:[]).concat((node.children||[]).flatMap(child=>nodes(child,tag)));
  assert.equal(nodes(component._render(),'image').length,0);
  component.loading=false;
  const avatar=nodes(component._render(),'image').find(node=>node.data.staticClass==='storefront-avatar-image');
  assert.ok(avatar);assert.equal(component.avatarLoaded,false);avatar.data.on.load();assert.equal(component.avatarLoaded,true);
  header.watch.avatar.call(component);assert.equal(component.avatarLoaded,false);
  component.$destroy();
});

test('both routes measure the same product container for viewport autofill',async()=>{
  for(const storefrontMode of [false,true]){
    const f=fixture(),method=f.load('subpages/user/ShopPage.vue').default.methods.measureProductListMetrics,selectors=[];
    f.uni.createSelectorQuery=()=>{
      const q={in(){return q;},select(s){selectors.push(s);return q;},boundingClientRect(){return q;},
        exec(cb){cb([{top:0,height:800},{bottom:520,height:160}]);}};return q;
    };
    const result=await method.call({storefrontMode,_pendingNavbarScrollTop:0});
    assert.deepEqual(selectors,['.scroll-view-container','.categories']);
    assert.equal(result.height,520);assert.equal(result.overflow,false);assert.equal(f.timers.size,0);
  }
});

test('failed storefront pagination preserves products and page number and uses the common error toast',async()=>{
  const f=fixture(),methods=f.load('subpages/user/ShopPage.vue').default.methods;
  const page={storefrontMode:true,isLoading:false,hasMore:true,pageNo:3,pageSize:10,productListRequestSeq:0,
    userId:29,currentSortType:'time',searchForm:{},dynamicList:[{id:1}],
    buildShopListScopeKey:()=>'',getCategoryFilterValue:()=>'',getSourceFilterValue:()=>'',normalizeShopListSortType:()=> 'time',
    getEffectiveShareShopLink:()=>'',shouldUsePublicShopApi:()=>false,
    $get:async()=>({success:false,code:500,message:'service unavailable'}),restorePendingPublishedProduct:async()=>false,
    scheduleProductListWatchdog(){}};
  await methods.shopList.call(page,'time',false,true);
  assert.equal(page.pageNo,2);assert.equal(page.isLoading,false);assert.equal(page.hasMore,true);
  assert.equal(f.calls.at(-1)[0],'showToast');assert.equal(f.calls.at(-1)[1].title,'加载失败，请重试');
  assert.equal(page.dynamicList.length,1);
});

test('pagination uses identical loading and end guards on both routes',()=>{
  for(const storefrontMode of [false,true]){
    const f=fixture(),load=f.load('subpages/user/ShopPage.vue').default.methods.onScrollToLower,requests=[];
    const page={storefrontMode,activeTab:'product',hasMore:true,isLoading:true,pageNo:1,shopList:(...args)=>requests.push(args)};
    load.call(page);assert.equal(page.pageNo,1);assert.equal(requests.length,0);
    page.isLoading=false;load.call(page);assert.equal(page.pageNo,2);assert.equal(requests.length,1);
    page.hasMore=false;load.call(page);assert.equal(page.pageNo,2);assert.equal(requests.length,1);
  }
});

test('storefront and album render the same loading, empty, cached, pinned and pagination states',()=>{
  const f=fixture(),Vue=require('vue');Vue.config.silent=true;
  const options=f.load('subpages/user/ShopPage.vue').default;
  const source=compiler.parseComponent(fs.readFileSync(path.join(root,'subpages/user/ShopPage.vue'),'utf8')).template.content;
  const ast=compiler.compile(source,{outputSourceRange:true}).ast;
  let category;
  function find(node){if(!node||node.type!==1)return;if(node.attrsMap.class==='categories'&&node.attrsMap['v-else-if'])category=node;(node.children||[]).forEach(find);(node.ifConditions||[]).slice(1).forEach(x=>find(x.block));}
  find(ast);assert.ok(category);
  const template=source.slice(category.start,category.end).replace('v-else-if=', 'v-if=');
  const compiled=compiler.compileToFunctions(template);
  const Product={props:{dynamicList:Array,pinnedProducts:Array,isLoading:Boolean,hasMore:Boolean,dataInitialized:Boolean,showListFeedback:{type:Boolean,default:true}},render:h=>h('view')};
  function render(storefrontMode,currentStyle,state){
    const page=new Vue({components:{Product},...compiled,
      data:()=>({storefrontMode,effectiveCurrentStyle:currentStyle,activeTab:'product',shopStyleReady:true,dataInitialized:true,
        marketingInitialPending:false,dynamicList:[],pinnedProducts:[],isLoading:false,hasMore:true,backfillSilent:false,pinnedLoading:false,
        userInfo:{},shopTheme:{},skinColors:null,mallLayoutRenderKey:'same-shop',...state}),
      computed:Object.fromEntries(['showShopStyleLoading','showProductListLoading','showShopEmptyState'].map(name=>[name,options.computed[name]]))});
    const root=page._render(),products=[],spinners=[],texts=[];
    function walk(node){if(!node)return;if(node.text&&node.text.trim())texts.push(node.text.trim());if(node.tag==='u-loading')spinners.push(node.data.attrs);if(node.componentOptions&&node.componentOptions.tag==='Product')products.push({key:node.key,...node.componentOptions.propsData});(node.children||[]).forEach(walk);}
    walk(root);page.$destroy();return plain({products,spinners,texts});
  }
  const states=[
    {name:'first request',dataInitialized:false,isLoading:true,marketingInitialPending:true},
    {name:'style pending',shopStyleReady:false,dataInitialized:false,isLoading:true},
    {name:'marketing pending',dynamicList:[{id:1}],marketingInitialPending:true},
    {name:'ready',dynamicList:[{id:1}]},
    {name:'cached refresh',dynamicList:[{id:1}],isLoading:true,productListLoadingMode:'refresh'},
    {name:'pinned backfill',dynamicList:[{id:1,isPinned:1}],pinnedProducts:[{id:1}],backfillSilent:true},
    {name:'load more',dynamicList:[{id:1}],isLoading:true,productListLoadingMode:'loadMore'},
    {name:'empty',hasMore:false},
    {name:'end',dynamicList:[{id:1}],hasMore:false}
  ];
  for(const style of ['shoujihao','waterfall','moments','two-grid'])for(const state of states){
    const album=render(false,style,state),store=render(true,style,state);
    assert.deepEqual(store,album,style+': '+state.name);
    if(state.name==='ready'||state.name==='cached refresh'||state.name==='pinned backfill')assert.equal(store.spinners.length,0);
    if(state.name==='first request'||state.name==='load more')assert.ok(store.spinners.length>0);
    if(state.name==='empty')assert.ok(store.texts.includes('暂无数据'));
    if(state.name==='end')assert.ok(store.texts.includes('没有更多商品了'));
    for(const product of store.products)assert.notEqual(product.showListFeedback,false);
  }
  assert.ok(!source.includes('StorefrontListFeedback'));
  const mixin=f.load('subpages/user/mixins/storefrontMixin.js').default;
  assert.equal(mixin.watch,undefined,'no separate storefront slow-loading timer');
});

test('authentication pending no longer inserts the storefront-only six-card product skeleton',()=>{
  const source=fs.readFileSync(path.join(root,'subpages/user/storefront.vue'),'utf8');
  assert.ok(!source.includes('StorefrontProductSkeleton'));
  assert.match(source,/<u-loading mode="circle" size="36" color="#3475f5">/);
});

test('both viewport autofill paths use the album readiness condition without a storefront bypass',async()=>{
  for(const storefrontMode of [false,true]){
    const f=fixture(),method=f.load('subpages/user/ShopPage.vue').default.methods.backfillProductListUntilScrollable,requests=[];
    const page={storefrontMode,marketingInitialPending:true,activeTab:'product',hasMore:true,userId:29,pageNo:1,pageSize:10,
      dynamicList:[{id:1,isPinned:1}],measureProductListOverflow:async()=>false,
      shopList:async function(){requests.push(this.pageNo);this.dynamicList.push({id:2});this.hasMore=false;}};
    await method.call(page);assert.deepEqual(requests,[]);
    page.marketingInitialPending=false;let complete=false;
    const task=method.call(page).then(()=>{complete=true;});
    for(let i=0;i<20&&!complete;i++){for(const [id,callback]of [...f.timers]){f.timers.delete(id);callback();}await Promise.resolve();}
    assert.equal(complete,true);await task;assert.deepEqual(requests,[2]);
  }
});

test('decoration pause uses visible module video IDs and the actual child scope',()=>{
  const f=fixture(),options=f.load('subpages/user/components/ShopDecorateView.vue').default,calls=[];
  const child={isMine:false,moduleList:[
    {moduleType:'video',videoUrl:'private.mp4',privacyType:'private'},
    {moduleType:'text'}, {moduleType:'video',videoUrl:'one.mp4'},
    {moduleType:'image'}, {moduleType:'video',videoUrl:''}, {moduleType:'video',videoUrl:'two.mp4'}
  ]};
  child.visibleModuleList=options.computed.visibleModuleList.call(child);
  f.uni.createVideoContext=(id,scope)=>{assert.equal(scope,child);return {pause(){calls.push(id);}};};
  options.methods.pauseDecorationVideos.call(child);
  assert.deepEqual(calls,['decoration-video-1','decoration-video-4']);
});

test('unavailable or destroyed video contexts do not interrupt the remaining videos',()=>{
  const f=fixture(),method=f.load('subpages/user/components/ShopDecorateView.vue').default.methods.pauseDecorationVideos,calls=[];
  const child={visibleModuleList:Array.from({length:4},()=>({moduleType:'video',videoUrl:'x.mp4'}))};
  assert.doesNotThrow(()=>method.call(child));
  f.uni.createVideoContext=id=>{
    if(id.endsWith('-0'))throw Error('destroyed video');
    if(id.endsWith('-1'))return undefined;
    if(id.endsWith('-2'))return {};
    return {pause(){calls.push(id);}};
  };
  assert.doesNotThrow(()=>method.call(child));assert.deepEqual(calls,['decoration-video-3']);
});

test('decoration destruction pauses native videos and clears its autoplay timer',()=>{
  const f=fixture(),options=f.load('subpages/user/components/ShopDecorateView.vue').default;let paused=0;
  f.timers.set(10,()=>{});
  const child={_fullscreenAutoplayTimer:10,pauseDecorationVideos(){paused++;}};
  options.beforeDestroy.call(child);
  assert.equal(paused,1);assert.equal(child._fullscreenAutoplayTimer,null);assert.equal(f.timers.size,0);
});

test('shop hide/unload keep cleaning timers with missing, native, Vue or failed decoration refs',()=>{
  const f=fixture(),options=f.load('subpages/user/ShopPage.vue').default;
  for(const shape of ['missing','native','wrapped-native','vue','wrapped-vue','failed']){
    let paused=0;const calls=[];
    const child={pauseDecorationVideos(){paused++;if(shape==='failed')throw Error('destroyed child');}};
    const ref=shape==='missing'?undefined:shape==='native'?{}:shape==='wrapped-native'?{$vm:{}}:shape==='wrapped-vue'?{$vm:child}:child;
    const page={$refs:{shopDecorateView:ref},marketingPriceSequence:0,pauseShopDecorationVideos:options.methods.pauseShopDecorationVideos};
    const cleanup=['stopShopVisitAutoRefresh','clearProductListFallbackTimer','clearProductListWatchdogTimer','clearNavbarScrollTimer','clearProductListResyncTimer','clearProductListViewportFillTimer'];
    for(const name of [...cleanup,'releaseShopEntryTitle','closeDecorateVideoPlayer','exitAndroidTransparentNavigationBar'])page[name]=()=>calls.push(name);
    assert.doesNotThrow(()=>options.onHide.call(page),shape);
    assert.equal(page._shopPageVisible,false);for(const name of cleanup)assert.ok(calls.includes(name),name);
    calls.length=0;
    assert.doesNotThrow(()=>options.onUnload.call(page),shape);
    assert.equal(page._shopPageDisposed,true);for(const name of cleanup)assert.ok(calls.includes(name),name);
    assert.equal(paused,['vue','wrapped-vue','failed'].includes(shape)?2:0);
  }
});

test('missing decoration ready releases both the content gate and background work on watchdog expiry',()=>{
  const f=fixture(),options=f.load('subpages/user/ShopPage.vue').default;
  const raw=compiler.parseComponent(fs.readFileSync(path.join(root,'subpages/user/ShopPage.vue'),'utf8')).script.content;
  const ast=babel.parseSync(raw,{babelrc:false,configFile:false});let callback;
  function find(node){
    if(!node||callback)return;
    if(node.type==='AssignmentExpression'&&node.left.type==='MemberExpression'&&node.left.property.name==='backgroundTasksWatchdogTimer'&&node.right.type==='CallExpression'&&node.right.callee.name==='setTimeout')callback=node.right.arguments[0];
    for(const value of Object.values(node)){if(Array.isArray(value))value.forEach(item=>item&&typeof item==='object'&&find(item));else if(value&&typeof value==='object')find(value);}
  }
  find(ast);assert.ok(callback);
  const run=vm.runInNewContext('(function()'+require('@babel/generator').default(callback.body).code+')',{console:{warn(){}}});
  let started=0;
  const page={shopContentVisible:false,backgroundTasksStarted:false,onShopDecorateReady:options.methods.onShopDecorateReady,
    startBackgroundTasks(){started++;this.backgroundTasksStarted=true;}};
  run.call(page);assert.equal(page.shopContentVisible,true);assert.equal(started,1);
  run.call(page);assert.equal(started,1);
  const disposed={...page,_shopPageDisposed:true,shopContentVisible:false,backgroundTasksStarted:false};
  run.call(disposed);assert.equal(disposed.shopContentVisible,false);assert.equal(started,1);
});

function loadingContext(f, storefrontMode) {
  const options=f.load('subpages/user/ShopPage.vue').default,calls=[];
  const page={storefrontMode,userId:'29',currentUserId:'29',isOwner:true,fromShare:false,
    activeTab:'product',shopListPinnedPageSize:10,shopListNormalPageSize:10,pageSize:10,
    currentSortType:'updated',currentPriceAscending:false,$refs:{},$nextTick:fn=>fn()};
  for(const name of Object.keys(options.methods)) page[name]=(...args)=>{calls.push([name,...args]);return Promise.resolve();};
  return {options,page,calls};
}

test('storefront entry starts the shared data pipeline without decoration requests or readiness timers',async()=>{
  const f=fixture(),{options,page,calls}=loadingContext(f,true),requests=[];
  page.$get=url=>{requests.push(url);return new Promise(()=>{});};
  page.loadShopDecorateConfigCore=options.methods.loadShopDecorateConfigCore.bind(page);
  await options.onLoad.call(page,{decoratePreview:'1',fromDecorateSave:'1'});
  assert.deepEqual(requests,[]);
  assert.equal(calls.filter(call=>call[0]==='startBackgroundTasks').length,1);
  assert.equal(page.shopContentVisible,true);
  assert.equal(page.isDecoratePreview,false);assert.equal(page.afterDecorateSave,false);
  assert.equal(page.decorateConfigReadyTimer,undefined);
  assert.equal(page.backgroundTasksWatchdogTimer,undefined);
  assert.equal(page._shopStyleGuardTimer,undefined);
});

test('original entry still waits for decoration configuration and retains its normal readiness flow',async()=>{
  const f=fixture(),{options,page,calls}=loadingContext(f,false),requests=[];let finish;
  page.$get=url=>{requests.push(url);return new Promise(resolve=>finish=resolve);};
  page.loadShopDecorateConfigCore=options.methods.loadShopDecorateConfigCore.bind(page);
  const task=options.onLoad.call(page,{});
  assert.deepEqual(requests,['/shop/decorate/29']);
  assert.equal(calls.filter(call=>call[0]==='startBackgroundTasks').length,0);
  assert.ok(page.decorateConfigReadyTimer);assert.ok(page._shopStyleGuardTimer);
  finish({code:200,data:{signBoard:'{"style":"classic"}'}});await task;
  assert.equal(page.decorateServerSignBoard.style,'classic');
  assert.ok(calls.some(call=>call[0]==='markDecorateConfigReady'));
  assert.ok(page.backgroundTasksWatchdogTimer);
});

test('both entries call the same product and pinned loaders without waiting for profile or statistics',async()=>{
  for(const mode of [true,false]) {
    const f=fixture(),{options,page,calls}=loadingContext(f,mode);
    page.shouldFetchPinnedProducts=()=>true;
    page.getEffectiveShareShopLink=()=>'';
    page.loadShopHeader=page.loadUserInfoAsync=page.checkPushStatusAsync=()=>new Promise(()=>{});
    await options.methods.startBackgroundTasks.call(page);
    assert.deepEqual(calls.filter(call=>['shopList','fetchPinnedProducts'].includes(call[0])),[
      ['fetchPinnedProducts',1],['shopList','updated',false,false]
    ]);
    assert.equal(calls.filter(call=>call[0]==='mergeDecorateProductDetailsAsync').length,mode?0:1);
    assert.equal(page.backgroundTasksStarted,true);
    await options.methods.startBackgroundTasks.call(page);
    assert.equal(calls.filter(call=>call[0]==='shopList').length,1);
  }
});

test('fixed category panel initialization continues through preview preferences and shop loading on both routes',async()=>{
  for(const entry of ['storefront-owner','album-owner','album-visitor','album-share']){
    const f=fixture(),{options,page,calls}=loadingContext(f,entry==='storefront-owner'),requests=[];
    page.isOwner=entry.endsWith('-owner');
    page.fromShare=entry==='album-share';
    page.userId=page.isOwner?'29':'51';
    page.previewStyleRequestVersion=0;
    page.shouldFetchPinnedProducts=()=>true;
    page.getEffectiveShareShopLink=()=>page.fromShare?'shared-shop':'';
    page.$get=async url=>{requests.push(url);return {code:200,data:'moments'};};
    page.loadPreviewStyleFromServer=options.methods.loadPreviewStyleFromServer.bind(page);
    page.normalizePreviewStyle=options.methods.normalizePreviewStyle.bind(page);

    await options.methods.startBackgroundTasks.call(page);
    // 偏好接口并行执行，随后断言其结果和主初始化流程都已完成。
    await Promise.resolve();
    assert.deepEqual(requests,page.isOwner?['/user/preview-style']:[],entry);
    if(page.isOwner)assert.equal(page.currentStyle,'moments',entry);
    for(const name of ['shopcategoryAsync','fetchPinnedProducts','shopList'])
      assert.equal(calls.filter(call=>call[0]===name).length,1,`${entry}: ${name}`);
    assert.ok(calls.some(call=>call[0]==='loadShopHomeAsync'),entry);
    if(page.fromShare){
      assert.equal(page.dataInitialized,true);
      assert.equal(page.isFirstLoad,false);
      assert.ok(calls.some(call=>call[0]==='tryAutoFollowFromShare'));
    }else if(!page.isOwner){
      assert.ok(calls.some(call=>call[0]==='processFollowStatusAsync'));
    }
  }
});

test('leaving during the initial configuration wait stops the remainder of the pipeline even after returning',async()=>{
  const f=fixture(),{options,page,calls}=loadingContext(f,true);let finish;
  page.getEffectiveShareShopLink=()=>'';
  page.loadShopListPageSizeConfig=()=>new Promise(resolve=>finish=resolve);
  const pending=options.methods.startBackgroundTasks.call(page);
  options.onHide.call(page);
  await options.onShow.call(page);
  const afterReturn=calls.length;
  finish();await pending;
  assert.deepEqual(calls.slice(afterReturn),[]);
  assert.equal(calls.filter(call=>call[0]==='startBackgroundTasks').length,1);
  assert.ok(!calls.some(call=>call[0]==='shopcategoryAsync'));
});

test('scoped preference requests abort on hide and their late responses cannot change the returned page',async()=>{
  const f=fixture(),{options,page}=loadingContext(f,true);let finish,scope,aborted=0;
  page.previewStyleRequestVersion=0;page.currentStyle='waterfall';page.dataInitialized=true;
  page.normalizePreviewStyle=options.methods.normalizePreviewStyle.bind(page);
  page.$get=(url,data,opts)=>{
    scope=opts.requestScope;
    scope.tasks.add({abort(){aborted++;}});
    return new Promise(resolve=>finish=resolve);
  };
  const pending=options.methods.loadPreviewStyleFromServer.call(page);
  options.onHide.call(page);
  assert.equal(aborted,1);assert.equal(scope.cancelled,true);assert.equal(scope.tasks.size,0);
  await options.onShow.call(page);
  finish({code:200,data:'moments'});await pending;
  assert.equal(page.currentStyle,'waterfall');assert.equal(page.mallLayoutRenderKey,undefined);
});

test('late product success and failure do not parse data, show toasts or restart timers after leaving',async()=>{
  for(const fail of [false,true]){
    const f=fixture(),{options,page,calls}=loadingContext(f,true);let finish,reject;
    Object.assign(page,{pageNo:1,productListRequestSeq:0,dynamicList:[{id:'cached'}],searchForm:{},
      getCategoryFilterValue:()=>'',getSourceFilterValue:()=>'',getEffectiveShareShopLink:()=>'',
      normalizeShopListSortType:()=> 'updated',shouldUsePublicShopApi:()=>false,
      $get:()=>new Promise((resolve,no)=>{finish=resolve;reject=no;})});
    const pending=options.methods.shopList.call(page,'updated',false,false);
    options.onHide.call(page);
    if(fail)reject(Error('late network failure'));else finish({code:200,data:[{id:'stale'}]});
    await pending;
    assert.deepEqual(page.dynamicList,[{id:'cached'}]);assert.equal(page.isLoading,false);
    assert.ok(!calls.some(call=>['normalizeShopProductResponse','scheduleProductListWatchdog','restorePendingPublishedProduct'].includes(call[0])));
    assert.ok(!f.calls.some(call=>call[0]==='showToast'));assert.equal(f.timers.size,0);
  }
});

test('leaving clears scheduled fallback, retry, style and pagination callbacks and prevents new scheduling',()=>{
  const f=fixture(),{options,page,calls}=loadingContext(f,true);
  page.hasMore=true;
  const schedulers=['scheduleProductListFallback','scheduleProductListWatchdog','scheduleProductListResync','scheduleProductListViewportFill'];
  for(const name of schedulers)options.methods[name].call(page,'test');
  options.watch.effectiveCurrentStyle.call(page,'list','waterfall');
  assert.equal(f.timers.size,5);
  const queued=[...f.timers.values()];
  options.onHide.call(page);
  assert.equal(f.timers.size,0);
  const cut=calls.length;
  for(const fn of queued)fn();
  for(const name of schedulers)options.methods[name].call(page,'after-hide');
  assert.equal(f.timers.size,0);assert.deepEqual(calls.slice(cut),[]);
});

test('returning from detail resumes incomplete loading once and retries cancelled prices on a loaded page',async()=>{
  for(const loaded of [false,true]){
    const f=fixture(),{options,page,calls}=loadingContext(f,true);
    page.dataInitialized=loaded;page.backgroundTasksStarted=true;
    options.onHide.call(page);
    await options.onShow.call(page);await options.onShow.call(page);
    assert.equal(calls.filter(call=>call[0]==='startBackgroundTasks').length,loaded?0:1);
    assert.equal(calls.filter(call=>call[0]==='loadMarketingPrices').length,loaded?1:0);
    assert.equal(page._shopPageVisible,true);assert.equal(page._shopResumeInitialLoad,false);
    options.onUnload.call(page);
    await options.methods.startBackgroundTasks.call(page);
    assert.equal(page._shopPageDisposed,true);
  }
});

test('storefront pauses before tab navigation and resumes if native navigation fails',()=>{
  const f=fixture(),h=f.host('subpages/user/storefront.vue'),shop=f.shop();
  h.component.onLoad.call(h.page);h.page.$refs.shop=shop;h.component.mounted.call(h.page);h.tick();
  shop.hookCalls.length=0;
  f.uni.$emit('APP_TAB_LEAVING',{from:'subpages/user/storefront',to:'pages/mine/mine'});
  assert.equal(shop.hookCalls.at(-1)[0],'onHide');
  f.uni.$emit('APP_TAB_NAVIGATION_FAILED',{from:'subpages/user/storefront',to:'pages/mine/mine'});
  assert.deepEqual(shop.hookCalls.map(call=>call[0]),['onHide','onShow','onShow1']);
  h.component.onUnload.call(h.page);
  assert.ok([...f.handlers.values()].every(set=>set.size===0));
});

test('detail return preserves loaded pages and retries the interrupted next page without skipping it',async()=>{
  const f=fixture(),{options,page,calls}=loadingContext(f,true);
  const products=[{id:1},{id:2},{id:3}];
  Object.assign(page,{dataInitialized:true,dynamicList:products,pageNo:4,isLoading:true,
    productListLoadingMode:'loadMore',_shopPendingListPage:{page:4,loadMore:true},pinnedLoading:true,_shopPendingPinnedPage:2});
  options.onHide.call(page);
  assert.equal(page.pageNo,3);
  await options.onShow.call(page);
  assert.equal(page.dynamicList,products);assert.equal(page.pageNo,4);
  assert.ok(!calls.some(call=>call[0]==='startBackgroundTasks'));
  assert.deepEqual(calls.find(call=>call[0]==='shopList'),['shopList','updated',false,true]);
  assert.deepEqual(calls.find(call=>call[0]==='fetchPinnedProducts'),['fetchPinnedProducts',2]);
});

test('late header, shop, categories and pinned reads do not hydrate the hidden page',async()=>{
  for(const method of ['loadShopHeader','loadShopHome','shopcategory','fetchPinnedProducts']){
    const f=fixture(),{options,page,calls}=loadingContext(f,true);let finish;
    Object.assign(page,{categoryList:[],dynamicList:[],pinnedProducts:[],
      getEffectiveShareShopLink:()=>'',shouldUsePublicShopApi:()=>false,
      getCategoryRequestInfo:()=>({url:'/categories',cacheKey:'categories',persistKey:'categories'}),
      hasCategoryCache:()=>false,$get:()=>new Promise(resolve=>finish=resolve)});
    const task=options.methods[method].call(page,method.startsWith('load')?true:undefined);
    assert.equal(typeof finish,'function',method);
    options.onHide.call(page);const cut=calls.length;
    finish({code:200,success:true,data:{products:[{id:'old'}],shopName:'old'}});await task;
    assert.deepEqual(calls.slice(cut),[],method);
    assert.deepEqual(page.pinnedProducts,[],method);assert.equal(page.shopHome,undefined,method);
    assert.equal(page.categoryListRequestPromise,null,method);
  }
});

test('repeated quick exits use independent scopes and an old finally cannot clear a new request',async()=>{
  const f=fixture(),{options,page}=loadingContext(f,true),completions=[],scopes=[];
  page.currentStyle='waterfall';page.previewStyleRequestVersion=0;page.dataInitialized=true;
  page.normalizePreviewStyle=options.methods.normalizePreviewStyle.bind(page);
  page.$get=(url,data,opts)=>{scopes.push(opts.requestScope);return new Promise(resolve=>completions.push(resolve));};
  const old=options.methods.loadPreviewStyleFromServer.call(page);
  options.onHide.call(page);await options.onShow.call(page);
  const current=options.methods.loadPreviewStyleFromServer.call(page);
  assert.notEqual(scopes[0],scopes[1]);assert.equal(scopes[0].cancelled,true);assert.equal(scopes[1].cancelled,false);
  completions[0]({code:200,data:'moments'});await old;
  assert.equal(page.currentStyle,'waterfall');
  completions[1]({code:200,data:'list'});await current;
  assert.equal(page.currentStyle,'list');
  options.onUnload.call(page);assert.equal(scopes[1].cancelled,true);
});

test('storefront decoration helpers never hydrate modules, read preview caches or schedule recommendation images',async()=>{
  const f=fixture(),{options,page,calls}=loadingContext(f,true),requests=[];
  page.$get=url=>{requests.push(url);return Promise.resolve({code:200,data:{}});};
  page.isDecoratePreview=true;page.decorateModuleList=[{type:'product',productItems:[{id:1}]}];
  for(const name of ['loadShopDecorateConfigCore','loadShopDecorateConfig','mergeDecorateProductDetailsAsync','restoreCachedDecorateConfig','applyDecoratePreviewIfNeeded','loadShopSkinConfig','scheduleRecommendProductImageLoad'])
    await options.methods[name].call(page);
  options.onShopPageReady.call(page);
  assert.deepEqual(requests,[]);assert.deepEqual(calls,[]);assert.equal(f.timers.size,0);
});

test('returning to storefront preserves the original route decoration marker and only resumes shared data tasks',async()=>{
  const f=fixture(),{options,page,calls}=loadingContext(f,true);
  f.values.__shop_decoration_just_saved__=123;
  f.uni.getDeviceInfo=()=>({deviceType:'phone'});
  f.uni.removeStorageSync=key=>delete f.values[key];
  await options.onShow1.call(page);
  assert.equal(f.values.__shop_decoration_just_saved__,123);
  for(const name of ['restoreCachedDecorateConfig','loadShopDecorateConfig','loadShopSkinConfig','applyDecoratePreviewIfNeeded'])
    assert.equal(calls.filter(call=>call[0]===name).length,0,name);
  assert.ok(calls.some(call=>call[0]==='consumeProductListChange'));
  assert.ok(calls.some(call=>call[0]==='checkPushStatusAsync'));
});

