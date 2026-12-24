const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('fs'),path=require('path'),vm=require('vm'),babel=require('@babel/core'),compiler=require('vue-template-compiler');
const root=path.resolve(__dirname,'..');
function fixture(values={id:'7',token:'test-token',fx_user_id:'1054'}) {
  const module={exports:{}};
  const code=babel.transformSync(fs.readFileSync(path.join(root,'utils/autoFollow.js'),'utf8'),{
    babelrc:false,configFile:false,plugins:['@babel/plugin-transform-modules-commonjs']
  }).code;
  vm.runInNewContext(code,{module,exports:module.exports,uni:{getStorageSync:key=>values[key]},console:{log(){},warn(){}},require:id=>
    id.includes('shareShopSession')?{getShareShopUserId:()=>values.ownerUserId||''}:{getCurrentUserId:()=>values.id||''}
  });
  return module.exports;
}
function landingMethod(helper) {
  const script=compiler.parseComponent(fs.readFileSync(path.join(root,'pages/index/index.vue'),'utf8')).script.content;
  const ast=babel.parseSync(script,{babelrc:false,configFile:false,sourceType:'module'});
  const page=ast.program.body.find(node=>node.type==='ExportDefaultDeclaration').declaration;
  const methods=page.properties.find(node=>node.key.name==='methods').value;
  const method=methods.properties.find(node=>node.key.name==='tryAutoFollowOnLanding');
  return vm.runInNewContext('({'+require('@babel/generator').default(method).code+'})',{tryAutoFollowFromShare:helper}).tryAutoFollowOnLanding;
}

test('first landing checks 1054 with GET and follows only with POST',async()=>{
  const auto=fixture(),calls=[];
  const page={
    $get:async(url,data,options)=>{calls.push({method:'GET',url,options});return {code:200,data:false};},
    $post:async(url,data,options)=>{calls.push({method:'POST',url,options});return {code:200,success:true,data:true};}
  };
  const land=landingMethod(auto.tryAutoFollowFromShare);
  assert.equal(await land.call(page),true);
  assert.deepEqual(calls.map(call=>[call.method,call.url]),[['GET','/user/follow/check/1054'],['POST','/user/follow/1054/yes']]);
  assert.ok(calls.every(call=>call.options.showLoading===false&&call.options.showError===false));
  await land.call(page);assert.equal(calls.length,2);
});

test('already-followed landing performs only the GET check',async()=>{
  for(const data of [true,{followed:true}]) {
    const auto=fixture();let gets=0;
    const request={get:async()=>{gets++;return {code:200,data};},post:async()=>assert.fail('must not follow twice')};
    assert.equal(await auto.tryAutoFollowFromShare(request),false);
    assert.equal(await auto.tryAutoFollowFromShare(request),false);assert.equal(gets,1);
  }
});

test('ordinary entry, logged-out entry and self-share make no follow requests',async()=>{
  for(const values of [{id:'7',token:'test-token'},{id:'7',fx_user_id:'1054'},{id:'1054',token:'test-token',fx_user_id:'1054'}]) {
    const auto=fixture(values),unexpected=async()=>assert.fail('no request expected');
    assert.equal(await auto.tryAutoFollowFromShare({get:unexpected,post:unexpected}),false);
  }
});

test('failed status check does not issue a follow and can be retried',async()=>{
  const auto=fixture();let gets=0,posts=0;
  const request={get:async()=>{gets++;if(gets===1)throw new Error('offline');return {code:200,data:false};},post:async()=>{posts++;return {code:200,data:true};}};
  assert.equal(await auto.tryAutoFollowFromShare(request),false);assert.equal(posts,0);
  assert.equal(await auto.tryAutoFollowFromShare(request),true);assert.equal(gets,2);assert.equal(posts,1);
});
