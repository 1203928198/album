const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('fs'),path=require('path'),vm=require('vm'),babel=require('@babel/core'),compiler=require('vue-template-compiler');
const root=path.resolve(__dirname,'..');
const plain=value=>JSON.parse(JSON.stringify(value));
function runtime(values={id:'7',token:'token-7'}){return {values,toasts:[],navigation:[],getStorageSync:key=>values[key],setStorageSync:(key,value)=>{values[key]=value;},removeStorageSync:key=>{delete values[key];},showToast(value){this.toasts.push(value);},navigateTo(value){this.navigation.push(value);},getSystemInfoSync:()=>({windowWidth:375,windowHeight:812}),$on(){},$off(){}};}
function load(file,uni=runtime(),mocks={},cache=new Map()){
 if(cache.has(file))return cache.get(file);
 const source=fs.readFileSync(path.join(root,file),'utf8');const script=file.endsWith('.vue')?compiler.parseComponent(source).script.content:source;
 const code=babel.transformSync(script,{babelrc:false,configFile:false,plugins:[require.resolve('@babel/plugin-transform-modules-commonjs')]}).code;
 const module={exports:{}};cache.set(file,module.exports);
 vm.runInNewContext('(function(require,module,exports){'+code+'\n})',{uni,console,Map,Set,Promise,Date,setTimeout,clearTimeout})(id=>{
  if(mocks[id])return mocks[id];
  if(id==='dayjs')return require('dayjs');
  if(id.endsWith('.vue')||id==='vuex')return {__esModule:true,default:{},mapState:()=>({})};
  if(id.includes('BaseUrl'))return {__esModule:true,default:'https://api.example.invalid',uploadUrl:'https://files.example.invalid/'};
  const target=id.startsWith('@/')?id.slice(2):path.relative(root,path.resolve(path.dirname(path.join(root,file)),id));
  if(fs.existsSync(path.join(root,target)))return load(target,uni,mocks,cache);
  return {__esModule:true,default:{}};
 },module,module.exports);cache.set(file,module.exports);return module.exports;
}
const tick=()=>new Promise(resolve=>setImmediate(resolve));

test('33.2: history saves then clears in order and always uses the captured account token',async()=>{
 const api=runtime(),history=load('subpages/search/searchHistory.js',api),calls=[];let release;
 const page={$post:async(url,body,options)=>{calls.push({url,body,options});if(calls.length===1)await new Promise(resolve=>{release=resolve;});return {code:200,data:url.endsWith('/clear')?[]:['鞋']};}};
 const save=history.syncSearchHistory(page,'save','鞋'),clear=history.syncSearchHistory(page,'clear');await tick();assert.equal(calls.length,1);release();assert.deepEqual(plain(await save),['鞋']);assert.deepEqual(plain(await clear),[]);
 assert.equal(calls[1].url,'/user/search/history/clear');assert.ok(calls.every(call=>call.options.authToken==='token-7'));assert.equal(api.values.__search_page_history__,undefined);
});
test('33.2: switching accounts discards a delayed response and never reads shared legacy history',async()=>{
 const api=runtime({id:'7',token:'old',__search_page_history__:['秘密历史']}),history=load('subpages/search/searchHistory.js',api);let release;
 const page={$get:async()=>new Promise(resolve=>{release=resolve;})};const pending=history.syncSearchHistory(page);await tick();api.values.id='8';api.values.token='new';release({code:200,data:['旧账号历史']});assert.equal(await pending,null);
 delete api.values.token;assert.deepEqual(plain(await history.syncSearchHistory(page)),[]);
});
test('33.2: failed history mutation is visible and does not block a later clear',async()=>{
 const history=load('subpages/search/searchHistory.js'),page={$post:async(url)=>{if(!url.endsWith('/clear'))throw new Error('offline');return {code:200,data:[]};}};
 await assert.rejects(history.syncSearchHistory(page,'remove','鞋'),/offline/);assert.deepEqual(plain(await history.syncSearchHistory(page,'clear')),[]);
});
test('30: generating a code uses the server reservation and prevents duplicate clicks',async()=>{
 const api=runtime(),mixin=load('subpages/shop/addProduct/mixins/productCoreMixin.js',api).default;let release,calls=0;
 const page={product:{searchCode:'old'},generatingSearchCode:false,$post:async()=>{calls++;return new Promise(resolve=>{release=resolve;});}};
 const first=mixin.methods.generateSearchCode.call(page);await mixin.methods.generateSearchCode.call(page);assert.equal(calls,1);release({code:200,data:'S0123456789A'});await first;assert.equal(page.product.searchCode,'S0123456789A');assert.equal(page.generatingSearchCode,false);
});
test('30: failed or invalid reservation preserves the previous code',async()=>{
 const api=runtime(),mixin=load('subpages/shop/addProduct/mixins/productCoreMixin.js',api).default;
 const page={product:{searchCode:'S0123456789A'},$post:async()=>({code:500,message:'服务不可用'}),generatingSearchCode:false};await mixin.methods.generateSearchCode.call(page);assert.equal(page.product.searchCode,'S0123456789A');assert.equal(api.toasts.length,1);
});
test('30: the publish page exposes a working search-code action and shows its saved value',()=>{
 const Vue=require('vue');Vue.config.silent=true;
 const file='subpages/shop/addProduct/components/QuickTagBar.vue',source=fs.readFileSync(path.join(root,file),'utf8');
 const component=load(file).default,render=compiler.compileToFunctions(compiler.parseComponent(source).template.content);
 const bar=new Vue({...component,...render,propsData:{searchCode:'S0123456789A',generating:false}});let emitted=0;bar.$on('generate-code',()=>emitted++);
 const node=bar._render(),button=node.children.filter(child=>child.tag)[1];button.data.on.click();assert.equal(emitted,1);
 bar.generating=true;bar.handleGenerateCode();assert.equal(emitted,1);
 const page=compiler.compile(compiler.parseComponent(fs.readFileSync(path.join(root,'subpages/shop/addProduct/addProduct.vue'),'utf8')).template.content).ast;
 function find(node){if(node.tag==='QuickTagBar')return node;for(const child of node.children||[]){const result=find(child);if(result)return result;}}
 assert.equal(find(page).events['generate-code'].value,'generateSearchCode');
});
test('41.1: explicit false and zero content filters survive request normalization',()=>{
 const {contentFilterParams}=load('utils/productListQuery.js');assert.deepEqual(plain(contentFilterParams({hasVideo:false,minImages:0,maxImages:'',textOnly:'true'})),{hasVideo:'false',minImages:'0',textOnly:'true'});
});
test('41.1: content-only bridge changes are detected, survive round trip and can be reset',()=>{
 const api=runtime(),bridge=load('utils/searchFilterBridge.js',api);assert.equal(bridge.isSameFilter({minImages:'0'},{minImages:'2'}),false);
 bridge.saveBridgedFilter('test',{hasVideo:'false',minImages:'0'});const saved=bridge.readBridgedFilter('test');assert.equal(saved.form.hasVideo,'false');assert.equal(saved.form.minImages,'0');
 assert.equal(bridge.mergeBridgedFilter({},saved.form).hasVideo,'');
});
test('34.1: related results ignore late responses after changing the search type',async()=>{
 const api=runtime(),component=load('subpages/search/components/RelatedSearch.vue',api).default;let release;
 const state={...component.data(),kind:'friends',keyword:'鞋',...component.methods,$get:async()=>new Promise(resolve=>{release=resolve;})};
 const pending=state.search();component.watch.kind.call(state);state.kind='orders';release({code:200,data:{list:[{id:99,name:'旧好友'}],total:1}});await pending;assert.deepEqual(plain(state.rows),[]);assert.equal(state.loading,false);
});
test('34.1: related results use existing detail routes and encode order numbers',()=>{
 const api=runtime(),component=load('subpages/search/components/RelatedSearch.vue',api).default;
 component.methods.open.call({kind:'orders'},{orderNo:'A&x=1'});component.methods.open.call({kind:'customers'},{id:'9'});
 assert.equal(api.navigation[0].url,'/subpages/order/others/orderDetail?orderNo=A%26x%3D1');assert.equal(api.navigation[1].url,'/subpages/user/user?userId=9');
});
test('34.1: failed pagination retries the same page and does not skip records',async()=>{
 const component=load('subpages/search/components/RelatedSearch.vue').default;
 const state={...component.data(),...component.methods,kind:'orders',query:'鞋',rows:[{orderNo:'A'}],page:1,total:30,hasMore:true,$get:async()=>{throw new Error('offline');}};
 await state.loadMore();assert.equal(state.page,1);assert.equal(state.rows.length,1);assert.equal(state.loading,false);
});
test('41.1: each filter dialog resets content fields when opened with an unfiltered form',()=>{
 const files=['components/SearchProductDialog/SearchProductDialog.vue','subpages/search/components/SearchProductDialog/SearchProductDialog.vue','subpages/user/components/SearchProductDialog/SearchProductDialog.vue','subpages/productList/components/SearchProductDialog/SearchProductDialog.vue'];
 for(const file of files){const component=load(file).default;const state={...component.data(),categoryTree:[{id:1}],form:{hasVideo:'true',minImages:'3'},$get:async()=>({code:200,data:[]})};
  const open=component.methods.open.call({...state,...component.methods},{});open.catch(()=>{});
  // open mutates the existing reactive form; stale filters must be cleared.
  assert.equal(state.form.hasVideo,'');assert.equal(state.form.minImages,'');
 }
});

// Execute the real page methods with only their imported utility bindings supplied.
function pageMethod(file,name,scope={}) {
 const source=compiler.parseComponent(fs.readFileSync(path.join(root,file),'utf8')).script.content;
 const ast=babel.parseSync(source,{babelrc:false,configFile:false,sourceType:'module'});
 const object=ast.program.body.find(node=>node.type==='ExportDefaultDeclaration').declaration;
 const methods=object.properties.find(node=>node.key && node.key.name==='methods').value;
 const method=methods.properties.find(node=>node.key && node.key.name===name);
 return vm.runInNewContext('({'+require('@babel/generator').default(method).code+'})',scope)[name];
}
test('41.1: search and category requests preserve content predicates in their cache identity',()=>{
 const utilities=load('utils/productListQuery.js');
 const file='subpages/search/searchPage.vue',build=pageMethod(file,'buildTextSearchParams',utilities),key=pageMethod(file,'buildTextSearchCacheKey',utilities);
 const state={page:1,pageSize:20,sortType:'comprehensive',priceAscending:true,getNormalizedKeyword:()=>'',searchForm:{},hiddenSettings2:{hasVideo:'false',minImages:'0',hasPriceText:'true'}};
 const params=build.call(state);assert.equal(params.hasVideo,'false');assert.equal(params.minImages,'0');
 const old=key.call(state,params);state.hiddenSettings2.minImages='2';assert.notEqual(key.call(state,build.call(state)),old);
 const categoryFile='subpages/productList/productList.vue',category=pageMethod(categoryFile,'buildProductListParams',utilities);
 const request=category.call({page:1,size:20,getSortType:()=> 'comprehensive',getNormalizedSearchText:()=>'',getCategoryFilterValue:()=> '15',getSourceFilterValue:()=>'',searchForm:{},hiddenSettings2:{maxImages:'0'},activeTabValue:'video'});
 assert.equal(request.hasVideo,'true');assert.equal(request.maxImages,'0');assert.equal(request.categoryList,'15');
});
test('41.1: confirming the search dialog keeps new predicates and refreshes the server query',async()=>{
 const utilities=load('utils/productListQuery.js');let refreshes=0;
 const open=pageMethod('subpages/search/searchPage.vue','openFilterDialog',{...utilities,saveBridgedFilter(){}});
 const state={searchForm:{},resultMode:'text',$refs:{searchProductDialog:{open:async()=>({hasVideo:'false',maxImages:'0',textOnly:'true'})}},refreshData(){refreshes++;}};
 open.call(state);await tick();assert.equal(state.searchForm.maxImages,'0');assert.equal(state.searchForm.hasVideo,'false');assert.equal(refreshes,1);
});
test('35/41.1: time-group and pinned list requests retain keyword, filters and date scope',async()=>{
 const utilities=load('utils/productListQuery.js');const fetch=pageMethod('subpages/user/dateProducts.vue','fetchProducts',{...utilities,getShareShopLink:()=>'',isShareShopSession:()=>false});let sent;
 const state={collectionMode:'pinned',dateValue:'',userId:'7',page:1,size:10,keyword:'BAR-9',effectiveSortType:'comprehensive',searchForm:{},hiddenSettings2:{hasVideo:'false',maxImages:'0'},activeTabValue:'all',getCategoryFilterValue:()=>'',getSourceFilterValue:()=>'',
  $get:async(url,params)=>{sent={url,params:plain(params)};return {code:200,data:{products:[],total:0}};},products:[]};
 await fetch.call(state,true);assert.equal(sent.params.keyword,'BAR-9');assert.equal(sent.params.hasVideo,'false');assert.equal(sent.params.maxImages,'0');assert.ok(sent.url.endsWith('/pinned'));
});
