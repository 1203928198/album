const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('fs'),path=require('path'),vm=require('vm'),babel=require('@babel/core'),compiler=require('vue-template-compiler');
const root=path.resolve(__dirname,'..');
function load(file,uni={}) {
  const raw=fs.readFileSync(path.join(root,file),'utf8');
  const source=file.endsWith('.vue')?compiler.parseComponent(raw).script.content:raw;
  const code=babel.transformSync(source,{babelrc:false,configFile:false,plugins:['@babel/plugin-transform-modules-commonjs']}).code;
  const module={exports:{}};
  const fallback=new Proxy({__esModule:true,default:{}},{get:(o,k)=>k in o?o[k]:()=>({})});
  vm.runInNewContext(code,{module,exports:module.exports,uni,console,process:{env:{NODE_ENV:'production',UNI_PLATFORM:'mp-weixin'}},setTimeout,clearTimeout,Promise,setInterval:()=>1,clearInterval(){},getCurrentPages:()=>[],require:id=>{
    if(id.includes('cartPageOptions'))return load('utils/cartPageOptions.js',uni);
    if(id.includes('mineNavbar'))return {readMineNavbar:()=>({statusBarHeight:44,navBarHeight:88,navContentHeight:44,windowHeight:812})};
    return fallback;
  }});
  return module.exports;
}
function fixture(version=1,loggedIn=true) {
  const options=load('components/CartContent/CartContent.vue',{showTabBar(){}}).default;
  const counts={requests:0,layout:0};
  const child={...options.data(),pageShowVersion:version,showTabBar:true};
  for(const [key,value] of Object.entries(options.methods))child[key]=value.bind(child);
  Object.assign(child,{calculateNavBarHeight(){counts.layout++;},checkCanBack(){},checkLoginStatus(){this.showLoginGuide=!loggedIn;},getCartList(){counts.requests++;}});
  return {child,counts,mount(){options.mounted.call(child);},show(version){child.pageShowVersion=version;options.watch.pageShowVersion.call(child,version);}};
}

test('the actual uni-app Vue runtime hoists onPageShow but exposes the renamed cart method',()=>{
  const Vue=load('node_modules/@dcloudio/vue-cli-plugin-uni/packages/mp-vue/dist/mp.runtime.esm.js').default;
  const Broken=Vue.extend({methods:{onPageShow(){}}});
  assert.equal(typeof new Broken().onPageShow,'undefined');
  const options=load('components/CartContent/CartContent.vue').default;
  const Cart=Vue.extend(options),cart=new Cart({propsData:{pageShowVersion:1}});
  assert.equal(typeof cart.handlePageVisible,'function');
  assert.equal(Cart.options.onPageShow,undefined);
  cart.$destroy();
});

test('both cart pages notify through a prop even when the ref is an unready native component',()=>{
  for(const file of ['pages/ShoppingCart/ShoppingCart.vue','pages/ShoppingCart/ShoppingCartFull.vue']){
    const options=load(file).default.mixins[0];
    let touched=false;
    const page={...options.data(),$refs:{cartContent:{onPageShow(){touched=true;throw Error('must not call native ref');}}}};
    options.onShow.call(page);options.onShow.call(page);
    assert.equal(page.cartPageShowVersion,2);assert.equal(touched,false);
    const template=compiler.parseComponent(fs.readFileSync(path.join(root,file),'utf8')).template.content;
    assert.match(template,/:page-show-version="cartPageShowVersion"/);
  }
});

test('initial entry loads once and later page shows refresh exactly once each',()=>{
  const f=fixture(1);f.show(1);assert.equal(f.counts.requests,0);
  f.mount();assert.equal(f.counts.requests,1);
  f.show(1);assert.equal(f.counts.requests,1);
  f.show(2);assert.equal(f.counts.requests,2);
  f.show(2);assert.equal(f.counts.requests,2);
  f.show(4);assert.equal(f.counts.requests,3);
  assert.equal(f.counts.layout,3);
});

test('late initial prop does not duplicate the mounted request',()=>{
  const f=fixture(0);f.mount();assert.equal(f.counts.requests,1);
  f.show(1);assert.equal(f.counts.requests,1);
  f.show(2);assert.equal(f.counts.requests,2);
});

test('logged-out entry still runs the existing login check without fetching the cart',()=>{
  const f=fixture(1,false);f.mount();f.show(2);
  assert.equal(f.child.showLoginGuide,true);assert.equal(f.child.initialized,true);assert.equal(f.counts.requests,0);
});

test('refresh and share support direct Vue refs and native refs with $vm',async()=>{
  let stopped=0,refreshed=0;
  const options=load('utils/cartPageOptions.js',{stopPullDownRefresh(){stopped++;}}).default;
  const content={async refreshData(){refreshed++;},handleShareAppMessage:res=>({title:res.from})};
  for(const ref of [content,{$vm:content}]){
    const page={$refs:{cartContent:ref}};
    await options.methods.refreshData.call(page);
    assert.equal(options.onShareAppMessage.call(page,{from:'button'}).title,'button');
  }
  assert.equal(refreshed,2);assert.equal(stopped,2);
  for(const ref of [undefined,{}]){
    const page={$refs:{cartContent:ref}};
    await options.methods.refreshData.call(page);
    assert.equal(options.onShareAppMessage.call(page,{}),undefined);
  }
  assert.equal(stopped,4);
  await assert.rejects(options.methods.refreshData.call({$refs:{cartContent:{async refreshData(){throw Error('request failed');}}}}),/request failed/);
  assert.equal(stopped,5);
});
