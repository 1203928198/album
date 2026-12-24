const assert=require('node:assert/strict');const {test}=require('node:test');const fs=require('fs'),path=require('path'),vm=require('vm'),babel=require('@babel/core');
const preprocess=require('@dcloudio/vue-cli-plugin-uni/packages/webpack-preprocess-loader/preprocess/lib/preprocess');
const flags=require('@dcloudio/uni-cli-shared/lib/preprocess')('app-plus',['app-plus','h5','mp-weixin']).vueContext;
const root=path.resolve(__dirname,'..');
function fixture(initial={}) {
  const values={...initial},events=[],requests=[],routes=[],handlers={},interceptors={};
  const uni={getStorageSync:k=>values[k],setStorageSync:(k,v)=>values[k]=v,removeStorageSync:k=>delete values[k],getStorageInfoSync:()=>({keys:Object.keys(values)}),
    $on:(k,fn)=>handlers[k]=fn,$emit:(k,p)=>{events.push(k);if(handlers[k])handlers[k](p);},addInterceptor:(k,v)=>interceptors[k]=v,
    showToast(){},hideLoading(){},showLoading(){},reLaunch:o=>routes.push(o.url),
    request:o=>{requests.push(o);Promise.resolve(interceptors.request.invoke(o)).then(result=>{if(result===false)o.fail({errMsg:'intercepted'});});return {abort(){o.fail({errMsg:'request:fail abort'});}};},
    getSystemInfoSync:()=>({platform:'android'})};
  function load(file) {
    let s=fs.readFileSync(path.join(root,file),'utf8');s=preprocess.preprocess(s,flags,{type:'js'});
    const code=babel.transformSync(s,{babelrc:false,configFile:false,plugins:[require.resolve('@babel/plugin-transform-modules-commonjs')]}).code;
    const module={exports:{}};const fallback=new Proxy({__esModule:true,default:{timeout:15000},perfMonitor:{reportApi(){}},isImageSearchLoadingActive:()=>false,getCurrentFullPath:()=>'/pages/mine/mine',isPublicEntryUrl:()=>false},{get:(o,k)=>k in o?o[k]:()=>{}});
    vm.runInNewContext(`(function(require,module,exports){${code}\n})`,{uni,Buffer,Date,Promise,URL,setTimeout,clearTimeout,console:{log(){},warn(){},error(){}},getCurrentPages:()=>[]})(id=>{
      if(id.includes('BaseUrl'))return {__esModule:true,default:'https://api.example.test'};
      if(id.includes('accountSessions'))return load('utils/accountSessions.js');
      return fallback;
    },module,module.exports);return module.exports;
  }
  return {api:load('utils/http.js'),values,events,requests,routes,uni};
}
const tick=()=>new Promise(resolve=>setImmediate(resolve));

test('page cancellation aborts scoped reads silently while unrelated requests still succeed',async()=>{
  const f=fixture({token:'active-token',id:'1'}),toasts=[];
  f.uni.showToast=value=>toasts.push(value);
  const scope={cancelled:false,tasks:new Set()};
  const scoped=f.api.get('/product/user/1',{}, {requestScope:scope,showLoading:false});
  const unrelated=f.api.get('/address/list',{}, {showLoading:false});
  await tick();
  assert.equal(scope.tasks.size,1);assert.equal(f.requests[0].requestScope,undefined);
  scope.cancelled=true;for(const task of scope.tasks)task.abort();
  await assert.rejects(scoped,error=>error.cancelled===true);
  assert.equal(scope.tasks.size,0);assert.equal(toasts.length,0);assert.equal(f.routes.length,0);
  f.requests[1].success({statusCode:200,data:{code:200,data:['address']}});
  assert.deepEqual(JSON.parse(JSON.stringify((await unrelated).data)),['address']);
});

test('a scope cancelled before dispatch sends no request and a fresh scope can retry',async()=>{
  const f=fixture({token:'active-token',id:'1'}),scope={cancelled:false,tasks:new Set()};
  const pending=f.api.get('/user/preview-style',{}, {requestScope:scope,showLoading:false});
  scope.cancelled=true;
  await assert.rejects(pending,error=>error.cancelled===true);
  assert.equal(f.requests.length,0);
  const fresh={cancelled:false,tasks:new Set()};
  const retry=f.api.get('/user/preview-style',{}, {requestScope:fresh,showLoading:false});await tick();
  f.requests[0].success({statusCode:200,data:{code:200,data:'list'}});
  assert.equal((await retry).data,'list');assert.equal(fresh.tasks.size,0);
});

test('late unauthorized responses from a cancelled page cannot clear the current login',async()=>{
  const f=fixture({token:'active-token',id:'1'}),scope={cancelled:false,tasks:new Set()};
  const pending=f.api.get('/user/profile',{}, {requestScope:scope,showLoading:false});await tick();
  scope.cancelled=true;
  f.requests[0].success({statusCode:401,data:{code:401,message:'expired'}});
  await assert.rejects(pending,error=>error.cancelled===true);
  assert.equal(f.values.token,'active-token');assert.equal(f.routes.length,0);assert.equal(scope.tasks.size,0);
});
test('15.2: APP expired token clears session and returns to login without refresh/silent login',async()=>{
  const expired='x.'+Buffer.from(JSON.stringify({exp:1})).toString('base64url')+'.x';
  const f=fixture({token:expired,id:7,userInfo:{id:7},chat_enabled:true});
  await assert.rejects(f.api.get('/address/list',{}, {showLoading:false}),e=>e.code===401);
  assert.equal(f.values.token,undefined);assert.equal(f.values.id,undefined);assert.equal(f.routes[0],'/subpages/login/login');assert.equal(f.requests.length,0);
  assert.ok(!f.events.includes('REQUEST_SILENT_LOGIN'));assert.ok(f.events.includes('APP_SESSION_EXPIRED'));
});
test('26: validating a selected account uses its token and a 401 does not clear the current account',async()=>{
  const f=fixture({token:'active-token',id:'1',userInfo:{id:'1'}});
  const request=f.api.get('/user/profile',{}, {authToken:'selected-token',skipAuthRedirect:true,showLoading:false,showError:false});await tick();
  assert.equal(f.requests[0].header.Authorization,'Bearer selected-token');f.requests[0].success({statusCode:401,data:{code:401,message:'expired'}});
  await assert.rejects(request,e=>e.code===401);assert.equal(f.values.token,'active-token');assert.equal(f.values.id,'1');assert.equal(f.routes.length,0);
});
test('26: a successful response from the previous account is rejected after switching',async()=>{
  const f=fixture({token:'active-token',id:'1'});const request=f.api.get('/address/list',{}, {showLoading:false});await tick();
  f.values.__account_epoch__=1;f.values.id='2';f.values.token='next-token';f.requests[0].success({statusCode:200,data:{code:200,data:[{id:'old-private-address'}]}});
  await assert.rejects(request,e=>e.code===409);assert.equal(f.values.id,'2');assert.equal(f.values.token,'next-token');
});
