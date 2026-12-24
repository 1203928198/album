const assert = require('node:assert/strict');
const {test} = require('node:test');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');
const compiler = require('vue-template-compiler');
const root = path.resolve(__dirname,'..');
const plain = x => JSON.parse(JSON.stringify(x));
const quiet = {log(){},warn(){},error(){}};
function storage(initial = {}) {
  const values = {...initial}, events = [];
  return {values,events,getStorageSync:k=>values[k],setStorageSync:(k,v)=>{values[k]=v;},removeStorageSync:k=>{delete values[k];},
    getStorageInfoSync:()=>({keys:Object.keys(values)}),$emit:(...args)=>events.push(args),showToast(){},stopPullDownRefresh(){},$on(){},$off(){},
    getSystemInfoSync:()=>({windowWidth:375,windowHeight:812,statusBarHeight:24})};
}
function load(file, api = storage(), mocks = {}) {
  const source = fs.readFileSync(path.join(root,file),'utf8');
  const script = file.endsWith('.vue') ? compiler.parseComponent(source).script.content : source;
  const code = babel.transformSync(script,{babelrc:false,configFile:false,plugins:[require.resolve('@babel/plugin-transform-modules-commonjs')]}).code;
  const module = {exports:{}};
  const fallback = new Proxy({__esModule:true,default:{}},{get:(o,k)=>k in o ? o[k] : ()=>({})});
  vm.runInNewContext(`(function(require,module,exports){${code}\n})`,{uni:api,console:quiet,Date,Promise,Number,Set,Map,setTimeout,clearTimeout,getCurrentPages:()=>[]})(id=>{
    if (mocks[id]) return mocks[id];
    if (id.includes('BaseUrl')) return {__esModule:true,default:'https://test.invalid',baseURL:'https://test.invalid'};
    if (id.includes('productBatchOptions')) return load('utils/productBatchOptions.js',api,mocks);
    if (id.includes('accountSessions')) return load('utils/accountSessions.js',api,mocks);
    return fallback;
  },module,module.exports);
  return module.exports;
}
function fixture(file,api=storage(),extra={}) {
  const component=load(file,api).default;
  const page=Object.assign({},component.data ? component.data() : {},extra);
  Object.entries(component.methods || {}).forEach(([k,v])=>{if(typeof v==='function') page[k]=v.bind(page);});
  Object.entries(component.computed || {}).forEach(([k,v])=>Object.defineProperty(page,k,{configurable:true,get:()=>v.call(page)}));
  return {component,page};
}

test('38.1/38.2/38.3: code, visibility, preset and custom down schedule map to existing API',()=>{
  const options=load('utils/productBatchOptions.js');const now=new Date(2026,9,29,12,0,0);
  for(const day of ['3','7','30']) {
    const result=options.buildTransferOptions({codeStrategy:'generate',visibility:'1',scheduleOption:day},now);
    const future=new Date(now);future.setDate(future.getDate()+Number(day));
    assert.equal(result.unpublishAt,options.formatScheduleTime(future));assert.equal(result.viewerStrategy,'仅自己可见');assert.equal(result.codeStrategy,'generate');
  }
  assert.equal(options.buildTransferOptions({},now).unpublishAt,null);
  assert.equal(options.resolveDownSchedule('custom','2027-02-28 12:00:00',now),'2027-02-28 12:00:00');
  for(const value of ['2027-02-30 12:00:00','2026-10-29 11:59:00','2030-01-01 00:00:00','bad']) assert.throws(()=>options.resolveDownSchedule('custom',value,now));
  assert.throws(()=>options.buildTransferOptions({codeStrategy:'bad'},now));
});

test('26: account switch isolates private caches, preserves device settings and never stores passwords',()=>{
  const api=storage({id:'1',token:'token-1',userInfo:{id:1,nickname:'A'},shippingRule:'A-rule',__productBatchSelection__:[1],password:'never-snapshot',smsCode:'123456',deviceTheme:'dark'});
  const sessions=load('utils/accountSessions.js',api);sessions.rememberCurrentAccount(api);
  api.setStorageSync('id','2');api.setStorageSync('token','token-2');api.setStorageSync('userInfo',{id:2,nickname:'B'});api.setStorageSync('shippingRule','B-rule');
  sessions.rememberCurrentAccount(api);
  const account=sessions.readSavedAccounts(api).find(x=>x.id==='1');
  sessions.activateSavedAccount(account,{id:1,nickname:'A'},api);
  assert.equal(api.getStorageSync('id'),'1');assert.equal(api.getStorageSync('token'),'token-1');assert.equal(api.getStorageSync('shippingRule'),'A-rule');
  assert.equal(api.getStorageSync('deviceTheme'),'dark');assert.equal(api.getStorageSync('__account_epoch__'),1);
  const snapshots=Object.keys(api.values).filter(x=>x.includes(':snapshot:'));
  for(const key of snapshots) {assert.ok(!('password' in api.values[key]));assert.ok(!('smsCode' in api.values[key]));}
  assert.throws(()=>sessions.activateSavedAccount(account,{id:999},api));assert.equal(api.getStorageSync('id'),'1');
  sessions.invalidateSavedAccount('2',api);assert.equal(sessions.readSavedAccounts(api).find(x=>x.id==='2').token,'');assert.equal(api.getStorageSync('token'),'token-1');
  assert.throws(()=>sessions.removeSavedAccount('1',api));sessions.removeSavedAccount('2',api);assert.equal(sessions.readSavedAccounts(api).length,1);
});

test('26: cleared session removes product/search/address/payment and chat context',()=>{
  const api=storage({id:1,userId:1,token:'a',address_cache:[1],chat_user:1,__image_search_result__:{id:1},__productBatchSelection__:[1],paymentSettings:{id:1},dy_tab_cache_v1_1:[1],deviceTheme:'dark'});
  load('utils/accountSessions.js',api).clearAccountContext(api);
  for(const key of ['id','userId','token','address_cache','chat_user','__image_search_result__','__productBatchSelection__','paymentSettings','dy_tab_cache_v1_1']) assert.equal(api.getStorageSync(key),undefined,key);
  assert.equal(api.getStorageSync('deviceTheme'),'dark');assert.equal(api.events[0][0],'ACCOUNT_CONTEXT_CHANGED');
});

test('03.2: dragging reorders immutably, saves full ids and restores on failure',async()=>{
  const {moveCategory}=load('utils/productBatchOptions.js');const initial=[{id:1},{id:2},{id:3}];assert.deepEqual(plain(moveCategory(initial,0,2)),[{id:2},{id:3},{id:1}]);assert.equal(initial[0].id,1);
  const {page}=fixture('subpages/shop/category/categorySortMixin.js',storage(),{dataList:moveCategory(initial,0,2),categorySortListKey:'dataList',categorySortLevel:2,_categoryBeforeDrag:initial,categoryDragIndex:2});
  let request;page.$post=async(...args)=>{request=args;};await page.endCategoryDrag();assert.equal(request[0],'/product/category/sort');assert.deepEqual(plain(request[1]),{level:2,categoryIds:['2','3','1']});
  page.categoryDragIndex=2;page.$post=async()=>{throw new Error('save failed');};await page.endCategoryDrag();assert.deepEqual(page.dataList,initial);assert.equal(page.categorySortSaving,false);
});

test('03.1: all category selectors use the filtered visible index and preserve cancel selection',async()=>{
  const files=require('child_process').execFileSync('rg',['--files','components','subpages'],{cwd:root,encoding:'utf8'}).split(/\r?\n/).filter(x=>x.endsWith('SelectCategoryDialog.vue'));
  assert.equal(files.length,10);
  for(const file of files) {
    const {page}=fixture(file,storage(),{dataList:[{id:1,level:2,categoryName:'红'},{id:2,level:2,categoryName:'蓝'}],$nextTick:fn=>fn()});
    page.searchKeyword='蓝';assert.equal(page.pickerCategories.length,1);page.handleCategoryClick({currentTarget:{dataset:{index:0}}});
    assert.equal(page.selectedCategories[0].id,2,file);
    const pending=page.open([{id:1,categoryName:'红'}]);page.handleCancel();const result=await pending;
    if (result !== null) assert.deepEqual(plain(result),[{id:1,categoryName:'红'}],file);
  }
});

test('09.2: address loading deduplicates requests, clears loading and allows retry after failure',async()=>{
  const {page}=fixture('subpages/mine/address/address-list.vue');let resolve,count=0;
  page.$store={dispatch(){count++;return new Promise(r=>{resolve=r;});}};
  const a=page.loadAddressList(), b=page.loadAddressList();assert.equal(page.addressLoading,true);assert.equal(count,1);resolve([]);await Promise.all([a,b]);assert.equal(page.addressLoading,false);
  page.$store.dispatch=async()=>{throw new Error('network');};await page.loadAddressList();assert.equal(page.addressLoadError,true);assert.equal(page.addressLoading,false);
  page.$store.dispatch=async()=>[];await page.loadAddressList();assert.equal(page.addressLoadError,false);
});

test('39.3: batch code action uses selection cap, confirmation and existing result reporting',async()=>{
  const {page}=fixture('subpages/productBatch/productBatch.vue');const calls=[];
  page.ensureBatchReady=()=>true;page.idsForRequest=()=>[1,2];page.confirmBatch=async()=>true;page.requestBatch=async(...args)=>{calls.push(args);return {code:200,data:{successCount:2}};};page.showBatchResult=async(...args)=>calls.push(args);
  await page.handleBatchGenerateCode();assert.equal(calls[0][0],'/product/batch/code');assert.deepEqual(plain(calls[0][1]),{productIds:[1,2]});assert.equal(calls[1][0],'生成货号');
  page.ensureBatchReady=()=>false;await page.handleBatchGenerateCode();assert.equal(calls.length,2);
});

test('27.2: phone lookup is explicit, exact and opens the matched shop',async()=>{
  const api=storage();const urls=[];api.navigateTo=o=>urls.push(o.url);const {page}=fixture('subpages/search/searchPage.vue',api);let calls=0;
  page.$get=async(url,args)=>{calls++;assert.equal(url,'/user/follow/search-by-phone');assert.equal(args.phone,'13800000000');return {code:200,data:[{id:8,nickname:'好友'}]};};
  page.keyword='138';await page.searchPhoneFriend();assert.equal(calls,0);assert.ok(page.phoneSearchError);
  page.keyword='13800000000';await page.searchPhoneFriend();assert.equal(page.phoneFriends[0].id,8);assert.equal(page.phoneSearchLoading,false);page.openPhoneFriend(page.phoneFriends[0]);assert.equal(urls[0],'/subpages/user/user?userId=8');
});

test('search shortcuts navigate to friends, followers and all orders instead of selecting a search kind',()=>{
  const api=storage(),tabs=[],pages=[];api.switchTab=o=>tabs.push(o.url);api.navigateTo=o=>pages.push(o.url);
  const {page}=fixture('subpages/search/searchCenter.vue',api);
  page.openSearchEntry('friends');page.openSearchEntry('customers');page.openSearchEntry('orders');page.openSearchEntry('invalid');
  assert.deepEqual(tabs,[]);
  assert.deepEqual(pages,['/subpages/friend/friendList','/subpages/friend/myCustomerOrFans','/subpages/order/order?index=0']);
});

test('search hub sends phone numbers and ordinary keywords to the second-level result page without querying accounts',()=>{
  const api=storage(),urls=[];api.navigateTo=o=>urls.push(o.url);const {page}=fixture('subpages/search/searchCenter.vue',api);
  page.saveHistory=()=>{};page.$get=()=>{throw Error('hub must not search users');};
  for(const word of [' 鞋子 ','1380000000',' 13800000000 ']){page.keyword=word;page.handleSearch();}
  assert.equal(urls.length,3);assert.ok(urls[0].includes('keyword=%E9%9E%8B%E5%AD%90'));
  assert.ok(urls[2].startsWith('/subpages/search/searchPage?'));assert.ok(urls[2].includes('keyword=13800000000'));
  assert.ok(!fs.readFileSync(path.join(root,'subpages/search/searchCenter.vue'),'utf8').includes('phoneSearchMode'));
});

function phoneResultFixture(api=storage({id:7,token:'test-token'})) {
  const f=fixture('subpages/search/searchPage.vue',api);
  f.page.shouldReSearchWithImage=()=>false;f.page.saveKeywordHistory=()=>{};
  return {...f,api};
}

test('result page recognizes complete phones and keeps ordinary keywords on product search',async()=>{
  const {page}=phoneResultFixture(),calls=[];page.fetchList=async append=>calls.push(['products',append]);
  page.$get=async(url,args)=>{calls.push(['phone',url,args.phone]);return {code:200,data:[{id:8}]};};
  page.keyword='鞋子';await page.refreshData();assert.equal(page.resultMode,'text');
  page.keyword='1380000000';await page.refreshData();assert.equal(page.resultMode,'text');
  page.keyword=' 13800000000 ';await page.refreshData();assert.equal(page.resultMode,'phone');assert.equal(page.phoneFriends[0].id,8);
  assert.deepEqual(calls,[['products',false],['products',false],['phone','/user/follow/search-by-phone','13800000000']]);
  page.loadMore();assert.equal(calls.length,3);
  page.keyword='鞋';await page.refreshData();assert.equal(page.resultMode,'text');assert.deepEqual(plain(page.phoneFriends),[]);
});

test('editing a phone query discards a delayed response and permits a new search',async()=>{
  const {page}=phoneResultFixture(),pending=[];
  page.$get=()=>new Promise(resolve=>pending.push(resolve));page.keyword='13800000000';const first=page.refreshData();
  await page.refreshData();assert.equal(pending.length,1);
  page.resetPhoneSearch();page.keyword='13900000000';const second=page.refreshData();assert.equal(pending.length,2);
  pending[0]({code:200,data:[{id:1}]});await first;assert.deepEqual(plain(page.phoneFriends),[]);assert.equal(page.phoneSearchLoading,true);
  pending[1]({code:200,data:[{id:2}]});await second;assert.equal(page.phoneFriends[0].id,2);assert.equal(page.phoneSearchLoading,false);
});

test('phone lookup shows empty and error states, supports retry, and ignores responses after leaving',async()=>{
  const {page,component}=phoneResultFixture();page.keyword='13800000000';
  page.$get=async()=>({code:200,data:[]});await page.refreshData();assert.equal(page.phoneSearchDone,true);assert.equal(page.phoneFriends.length,0);
  page.$get=async()=>{throw new Error('网络异常');};await page.refreshData();assert.equal(page.phoneSearchError,'网络异常');assert.equal(page.phoneSearchLoading,false);
  let release;page.$get=()=>new Promise(resolve=>{release=resolve;});const pending=page.refreshData();component.onUnload.call(page);
  release({code:200,data:[{id:9}]});await pending;assert.equal(page._phoneSearchDisposed,true);assert.equal(page.phoneFriends.length,0);
});

test('phone results are revalidated after returning and are isolated from another account',async()=>{
  const {page,component,api}=phoneResultFixture();let release;page.keyword='13800000000';page.initialized=true;
  page.$get=()=>new Promise(resolve=>release=resolve);const old=page.refreshData();
  api.values.id=9;api.values.__account_epoch__=1;release({code:200,data:[{id:8}]});await old;assert.equal(page.phoneFriends.length,0);
  component.onHide.call(page);page.$get=async()=>({code:200,data:[]});component.onShow.call(page);await new Promise(resolve=>setImmediate(resolve));
  assert.equal(page.phoneSearchDone,true);assert.equal(page.phoneFriends.length,0);
});

test('image searches with a phone-looking keyword retain their image flow and ignore an old phone response',async()=>{
  const {page}=phoneResultFixture();let finish,imageCalls=0;
  page.keyword='13800000000';page.$get=()=>new Promise(resolve=>finish=resolve);
  const pending=page.refreshData();page.resultMode='image';
  finish({code:200,data:[{id:8}]});await pending;assert.equal(page.phoneFriends.length,0);
  page.shouldReSearchWithImage=()=>true;page.imageSearchReSearchWithKeyword=()=>imageCalls++;
  page.handleSearch();assert.equal(imageCalls,1);assert.equal(page.resultMode,'image');
});

test('phone privacy reads the account setting and does not enable editing before a successful response',async()=>{
  const api=storage({id:7,token:'account-a'}),{page}=fixture('subpages/mine/settings/settings.vue',api);
  const requests=[];page.$post=async()=>requests.push('write');
  await page.onPhoneSearchPrivacyChange({detail:{value:false}});assert.equal(requests.length,0);
  page.$get=async url=>{assert.equal(url,'/user/settings/phone-search');return {code:200,data:{enabled:false}};};
  await page.loadPhoneSearchPrivacy();assert.equal(page.phoneSearchAllowed,false);assert.equal(page.phoneSearchPrivacyLoaded,true);
});

test('phone privacy saves remotely, disables duplicate changes and rolls back on failed save',async()=>{
  const api=storage({id:7,token:'account-a'}),{page}=fixture('subpages/mine/settings/settings.vue',api);let writes=0,finish;
  page.$get=async()=>({code:200,data:{enabled:true}});await page.loadPhoneSearchPrivacy();
  page.$post=(url,body,opts)=>{writes++;assert.equal(url,'/user/settings/phone-search');assert.equal(body.enabled,false);assert.equal(opts.authToken,'account-a');return new Promise(resolve=>finish=resolve);};
  const saving=page.onPhoneSearchPrivacyChange({detail:{value:false}});
  assert.equal(page.phoneSearchAllowed,false);assert.equal(page.phoneSearchPrivacySaving,true);
  await page.onPhoneSearchPrivacyChange({detail:{value:true}});assert.equal(writes,1);
  finish({code:200,data:{enabled:false}});await saving;assert.equal(page.phoneSearchAllowed,false);assert.equal(page.phoneSearchPrivacySaving,false);
  page.$post=async()=>{throw Error('网络异常');};await page.onPhoneSearchPrivacyChange({detail:{value:true}});
  assert.equal(page.phoneSearchAllowed,false);assert.equal(page.phoneSearchPrivacyError,'网络异常');assert.equal(page.phoneSearchPrivacySaving,false);
});

test('malformed privacy response and load failure keep the toggle disabled until retry succeeds',async()=>{
  const {page}=fixture('subpages/mine/settings/settings.vue',storage({id:7,token:'account-a'}));
  page.$get=async()=>({code:200,data:{enabled:'false'}});await page.loadPhoneSearchPrivacy();
  assert.equal(page.phoneSearchPrivacyLoaded,false);assert.ok(page.phoneSearchPrivacyError);
  page.$get=async()=>{throw Error('断网');};await page.loadPhoneSearchPrivacy();assert.equal(page.phoneSearchPrivacyLoaded,false);
  page.$get=async()=>({code:200,data:{enabled:true}});await page.loadPhoneSearchPrivacy();
  assert.equal(page.phoneSearchPrivacyLoaded,true);assert.equal(page.phoneSearchPrivacyError,'');
});

test('late setting reads and writes cannot update a different account or a disposed page',async()=>{
  const api=storage({id:7,token:'account-a'}),{page,component}=fixture('subpages/mine/settings/settings.vue',api);let finish;
  page.$get=()=>new Promise(resolve=>finish=resolve);const loading=page.loadPhoneSearchPrivacy();
  api.values.id=8;api.values.__account_epoch__=1;finish({code:200,data:{enabled:false}});await loading;
  assert.equal(page.phoneSearchPrivacyLoaded,false);
  page.$get=async()=>({code:200,data:{enabled:true}});await page.loadPhoneSearchPrivacy();
  page.$post=()=>new Promise(resolve=>finish=resolve);const saving=page.onPhoneSearchPrivacyChange({detail:{value:false}});
  component.onUnload.call(page);finish({code:200,data:{enabled:false}});await saving;
  assert.equal(page._phoneSearchPrivacyDisposed,true);
});

test('an account change refreshes privacy before another write and each device reads the persisted value',async()=>{
  const api=storage({id:7,token:'account-a'}),first=fixture('subpages/mine/settings/settings.vue',api);let saved=true,writes=0;
  first.page.$get=async()=>({code:200,data:{enabled:saved}});await first.page.loadPhoneSearchPrivacy();
  first.page.$post=async(url,body)=>{writes++;saved=body.enabled;return {code:200,data:{enabled:saved}};};
  await first.page.onPhoneSearchPrivacyChange({detail:{value:false}});assert.equal(saved,false);
  const second=fixture('subpages/mine/settings/settings.vue',storage({id:7,token:'device-b'}));
  second.page.$get=async()=>({code:200,data:{enabled:saved}});await second.page.loadPhoneSearchPrivacy();assert.equal(second.page.phoneSearchAllowed,false);
  api.values.id=8;api.values.token='account-b';api.values.__account_epoch__=1;
  await first.page.onPhoneSearchPrivacyChange({detail:{value:true}});assert.equal(writes,1);
});

test('49: tapping a specification image selects the color without preview or prop mutation',()=>{
  const {page}=fixture('components/SelectSpecDialog/SelectSpecDialog.vue');const old={id:1,selectedColor:null,selectedSize:'M'};page.currentProduct=old;page.isColorAvailable=()=>true;const events=[];page.$emit=(...args)=>events.push(args);
  page.selectColor('红');assert.equal(events[0][0],'update:current-product');assert.equal(events[0][1].selectedColor,'红');assert.equal(events[0][1].selectedSize,null);assert.equal(old.selectedColor,null);
  const source=fs.readFileSync(path.join(root,'components/SelectSpecDialog/SelectSpecDialog.vue'),'utf8');assert.ok(source.includes('@tap.stop="selectColor(color.name)" />'));
});

test('07.2/47: mixed transfer picker accepts image and video together and preserves their order',async()=>{
  const api=storage();let config;api.chooseMedia=o=>{config=o;o.success({tempFiles:[{tempFilePath:'/a.jpg',fileType:'image'},{tempFilePath:'/b.mp4',fileType:'video',thumbTempFilePath:'/b.jpg'}]});};
  const {page}=fixture('subpages/shop/transferProduct/components/CustomUploader/CustomUploader.vue',api);
  const result=await page.chooseMixedMediaFiles(9);assert.deepEqual(plain(config.mediaType),['image','video']);assert.equal(result.tempFiles.length,2);
  const source=fs.readFileSync(path.join(root,'subpages/shop/transferProduct/components/CustomUploader/CustomUploader.vue'),'utf8');assert.ok(source.includes(':autoplay="false"'));
});

test('07.2: manual playback uses the video source rather than its poster image',()=>{
  const {page}=fixture('subpages/shop/addProduct/components/CustomUploader/CustomUploader.vue');
  page.getLocalMediaUrl=()=>'';page.getDisplayMediaUrl=x=>x;
  assert.equal(page.getVideoPlaybackUrl({fileType:'video',serverUrl:'/actual.mp4',thumbUrl:'/poster.jpg'}),'/actual.mp4');
  page.getLocalMediaUrl=()=>'/local.mp4';assert.equal(page.getVideoPlaybackUrl({fileType:'video',serverUrl:'/actual.mp4',thumbUrl:'/poster.jpg'}),'/local.mp4');
});

test('07.2: leaving publish or transfer closes video previews',()=>{
  for(const file of ['subpages/shop/addProduct/addProduct.vue','subpages/shop/transferProduct/transferProduct.vue']) {
    const component=load(file).default;let closed=0;
    component.onHide.call({$refs:{mainMediaUploader:{closePreview:()=>closed++},separateDetailUploader:{closePreview:()=>closed++},detailMediaUploader:{closePreview:()=>closed++}}});
    assert.equal(closed,2,file);
  }
});

test('29: similar-product entry respects access checks, searches an image and reuses cached result navigation',async()=>{
  const api=storage({token:'test-token'}), calls=[];api.downloadFile=o=>{calls.push(['download',o.url]);o.success({statusCode:200,tempFilePath:'/qa.jpg'});};api.showLoading=()=>{};api.hideLoading=()=>{};
  const protocol={buildImageSearchFormData:x=>x,IMAGE_SEARCH_REQUEST_TIMEOUT:5000,
    uploadImageSearchWithRetry(o){calls.push(['upload',o]);o.success({ok:true,items:[{id:1}],total:1});},normalizeImageSearchResponse:x=>x,
    hasImageSearchResult:x=>x.items.length>0,getImageSearchResponseError:()=>({message:'failed'}),getImageSearchError:()=>({message:'failed'}),
    writeImageSearchResult:x=>{calls.push(['cache',x]);return true;},navigateToImageSearchResult:async()=>{calls.push(['navigate']);return true;}};
  const helper=load('utils/productSimilarSearch.js',api,{'./imageSearch.js':protocol});const page={isSearchingSimilar:false};
  assert.equal(await helper.searchProductByImage(page,'https://example.test/product.jpg',{runtime:api,ensureAccess:async()=>false}),false);assert.equal(calls.length,0);
  assert.equal(await helper.searchProductByImage(page,'https://example.test/product.jpg',{runtime:api,ensureAccess:async()=>true}),true);
  assert.equal(calls[1][1].name,'image');assert.equal(calls[1][1].header.Authorization,'Bearer test-token');assert.equal(calls[1][1].formData.searchScope,'dynamic');assert.equal(calls[2][1].entry,'product-similar');assert.equal(calls[3][0],'navigate');assert.equal(page.isSearchingSimilar,false);
});

test('33.1: result layout switch is stored per account and toggles in both directions',()=>{
  const api=storage({id:1});const component=load('subpages/search/searchPage.vue',api).default;const page={compactResults:false};
  component.methods.toggleResultLayout.call(page);assert.equal(page.compactResults,true);assert.equal(api.values.search_result_layout_1,'list');
  api.values.id=2;component.methods.toggleResultLayout.call(page);assert.equal(api.values.search_result_layout_2,'card');assert.equal(api.values.search_result_layout_1,'list');
});

test('04: workbench inherits Mine lifecycle, computed state and business handlers without changing startup route',()=>{
  const mine={data:()=>({}),onShow(){},computed:{isSeller(){return true;}},methods:{goToUser(){return 'shop';},moreDataBtn(url){return url;}}};
  const component=load('subpages/account/workbench.vue',storage(),{'@/utils/minePageOptions.js':{__esModule:true,default:mine}}).default;
  assert.equal(component.onShow,mine.onShow);assert.equal(component.computed.isSeller,mine.computed.isSeller);assert.equal(component.methods.goToUser,mine.methods.goToUser);
  assert.equal(component.methods.openShortcut.call({...component.methods},{action:'shop'}),undefined);
  const pages=require('json5').parse(fs.readFileSync(path.join(root,'pages.json'),'utf8'));
  assert.equal(pages.pages[0].path,'pages/index/start');
  assert.ok(!pages.pages.some(x=>x.path.includes('workbench')));
  assert.ok(pages.subPackages.find(x=>x.root==='subpages/account').pages.some(x=>x.path==='workbench'));
});
