const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('fs'),path=require('path'),vm=require('vm'),babel=require('@babel/core');
const preprocessor=require('@dcloudio/vue-cli-plugin-uni/packages/webpack-preprocess-loader/preprocess');
function load(uni={},platform='MP_WEIXIN') {
  const source=fs.readFileSync(path.resolve(__dirname,'../utils/mineNavbar.js'),'utf8');
  const compiled=preprocessor.preprocess(source,{APP_PLUS:platform==='APP_PLUS',MP_WEIXIN:platform==='MP_WEIXIN',H5:platform==='H5'},{type:'js'});
  const code=babel.transformSync(compiled,{babelrc:false,configFile:false,plugins:['@babel/plugin-transform-modules-commonjs']}).code;
  const module={exports:{}};vm.runInNewContext(code,{module,exports:module.exports,uni});return module.exports;
}
test('iPhone status area is counted once and title row aligns with the WeChat capsule',()=>{
  const {resolveMineNavbar}=load();
  const layout=resolveMineNavbar({statusBarHeight:44,windowWidth:375},{top:50,left:278,width:87,height:32});
  assert.equal(layout.statusBarHeight,44);assert.equal(layout.navContentHeight,44);assert.equal(layout.navBarHeight,88);
  assert.equal(layout.statusBarHeight+layout.navContentHeight/2,50+32/2);
  assert.ok(375-layout.rightSafeArea<=278-10);
});
test('WeChat geometry and H5 fallback retain a usable navigation row',()=>{
  const {resolveMineNavbar}=load();
  const android=resolveMineNavbar({statusBarHeight:24,windowWidth:360},{top:28,left:266,width:86,height:32});
  assert.equal(android.navContentHeight,40);assert.equal(android.navBarHeight,64);
  const fallback=resolveMineNavbar({safeAreaInsets:{top:47}});assert.equal(fallback.navBarHeight,91);
  const web=resolveMineNavbar({statusBarHeight:0});assert.equal(web.navBarHeight,44);assert.equal(web.rightSafeArea,0);
});
test('invalid capsule values cannot collapse or expand the header beyond the fallback row',()=>{
  const {resolveMineNavbar}=load();
  for(const capsule of [{},{height:0},{top:0,left:278,width:87,height:32},{top:48,left:400,width:87,height:32},{top:48,left:278,width:87,height:9999}]) {
    const layout=resolveMineNavbar({statusBarHeight:44,windowWidth:375},capsule);
    assert.equal(layout.navBarHeight,88);assert.equal(layout.navContentHeight,44);assert.equal(layout.rightSafeArea,0);
  }
});
test('a capsule API exception still reserves the reported status bar and a visible title row',()=>{
  const {readMineNavbar}=load({getSystemInfoSync:()=>({statusBarHeight:44,windowWidth:375}),getMenuButtonBoundingClientRect(){throw new Error('not ready');}});
  assert.equal(readMineNavbar().navBarHeight,88);
});
test('missing or throwing system APIs never produce zero or NaN navigation height',()=>{
  for(const uni of [{},{getSystemInfoSync(){throw new Error('not ready');}},{getSystemInfoSync:()=>({statusBarHeight:NaN})}]) {
    const layout=load(uni).readMineNavbar();assert.equal(layout.navBarHeight,44);assert.equal(layout.statusBarHeight,0);
  }
});

test('modern window information preserves the status area when the legacy API fails or omits it',()=>{
  for (const legacy of [()=>({windowWidth:375}),()=>{throw Error('legacy unavailable');}]) {
    const {readMineNavbar}=load({getSystemInfoSync:legacy,
      getWindowInfo:()=>({statusBarHeight:44,windowWidth:375,windowHeight:812}),
      getMenuButtonBoundingClientRect:()=>({top:50,left:278,width:87,height:32})});
    const layout=readMineNavbar();
    assert.equal(layout.statusBarHeight,44);assert.equal(layout.navBarHeight,88);assert.equal(layout.windowHeight,812);
  }
});

test('window API fallback does not erase valid legacy status or safe-area information',()=>{
  for(const modern of [()=>({statusBarHeight:0}),()=>{throw Error('unsupported');}]) {
    const {readMineNavbar}=load({getSystemInfoSync:()=>({statusBarHeight:44,windowWidth:375}),getWindowInfo:modern});
    assert.equal(readMineNavbar().navBarHeight,88);
  }
  const {readMineNavbar}=load({getSystemInfoSync:()=>({}),getWindowInfo:()=>({safeArea:{top:47},windowWidth:393})});
  assert.equal(readMineNavbar().statusBarHeight,47);assert.equal(readMineNavbar().navBarHeight,91);
});

test('App preserves the legacy zero status height instead of adding a safe-area coordinate',()=>{
  let windowReads=0,capsuleReads=0;
  const {readMineNavbar}=load({
    getSystemInfoSync:()=>({statusBarHeight:0,safeAreaInsets:{top:47},safeArea:{top:47},windowHeight:780}),
    getWindowInfo(){windowReads++;return {statusBarHeight:47};},
    getMenuButtonBoundingClientRect(){capsuleReads++;return {top:50,height:32,left:278,width:87};}
  },'APP_PLUS');
  assert.equal(readMineNavbar().statusBarHeight,0);
  assert.equal(readMineNavbar().navBarHeight,50);
  assert.equal(readMineNavbar().windowHeight,780);
  assert.equal(windowReads,0);assert.equal(capsuleReads,0);
});

test('App restores Mine 40+10 and cart 32+4*2 navigation rows with one status offset',()=>{
  for(const statusBarHeight of [0,24,44,47]) {
    const {readMineNavbar}=load({getSystemInfoSync:()=>({statusBarHeight,windowHeight:812})},'APP_PLUS');
    assert.equal(readMineNavbar().navBarHeight,statusBarHeight+50);
    assert.equal(readMineNavbar(40).navBarHeight,statusBarHeight+40);
    assert.equal(readMineNavbar(40).navContentHeight,40);
    assert.equal(readMineNavbar().rightSafeArea,0);
  }
});

test('missing App system information follows the legacy zero offset and does not borrow safe-area top',()=>{
  for(const api of [{getSystemInfoSync:()=>({safeArea:{top:47}})},{getSystemInfoSync(){throw Error('unavailable');}}]) {
    const layout=load(api,'APP_PLUS').readMineNavbar();
    assert.equal(layout.statusBarHeight,0);assert.equal(layout.navBarHeight,50);
  }
});

test('App-only sizing does not change the WeChat capsule calculation or H5 fallback',()=>{
  const api={getSystemInfoSync:()=>({statusBarHeight:44,windowWidth:375}),getMenuButtonBoundingClientRect:()=>({top:50,left:278,width:87,height:32})};
  const mp=load(api).readMineNavbar;
  assert.equal(mp(40).navBarHeight,88);assert.equal(mp(40).navContentHeight,44);
  assert.equal(load({getSystemInfoSync:()=>({statusBarHeight:0})},'H5').readMineNavbar(40).navBarHeight,44);
});

test('restored navigation styles are compiled only into App, with new feature markup retained',()=>{
  const compiler=require('vue-template-compiler'),sass=require('sass'),postcss=require('postcss');
  const cases=[
    ['pages/mine/mine.vue','.custom-nav-bar .nav-content','top','-8rpx'],
    ['components/CartContent/CartContent.vue','.custom-nav-bar .nav-content','top','-8rpx'],
    ['pages/friend/friend.vue','.title-section','height','auto'],
    ['pages/mailbox/mailbox.vue','.title-section','height','auto'],
    ['subpages/mine/moreApps/moreApps.vue','.more-nav-content','height','96rpx']
  ];
  for(const [file,selector,property,value] of cases) {
    const parsed=compiler.parseComponent(fs.readFileSync(path.resolve(__dirname,'..',file),'utf8'));
    for(const platform of ['APP_PLUS','MP_WEIXIN','H5']) {
      let found=false;
      for(const style of parsed.styles) {
        let css=preprocessor.preprocess(style.content,{APP_PLUS:platform==='APP_PLUS',MP_WEIXIN:platform==='MP_WEIXIN',H5:platform==='H5'},{type:'css'});
        if(style.lang==='scss')css=sass.compileString(css,{logger:{warn(){},debug(){}}}).css;
        postcss.parse(css).walkRules(rule=>{
          if(rule.selector===selector)rule.walkDecls(property,decl=>{if(decl.value===value)found=true;});
        });
      }
      assert.equal(found,platform==='APP_PLUS',file+' '+platform);
    }
    if(file.includes('moreApps'))assert.ok(parsed.template.content.includes('HiddenSettings2Dialog'));
    if(file.includes('CartContent'))assert.ok(parsed.script.content.includes('handlePageVisible'));
  }
});
