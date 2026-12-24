const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('fs'),path=require('path'),vm=require('vm'),babel=require('@babel/core'),compiler=require('vue-template-compiler');
const root=path.resolve(__dirname,'..');
const plain=value=>JSON.parse(JSON.stringify(value));
function load(file,extra='') {
  const raw=fs.readFileSync(path.join(root,file),'utf8');
  const script=(file.endsWith('.vue')?compiler.parseComponent(raw).script.content:raw)+extra;
  const code=babel.transformSync(script,{babelrc:false,configFile:false,plugins:['@babel/plugin-transform-modules-commonjs']}).code;
  const module={exports:{}};
  const generic=new Proxy({__esModule:true,default:{}},{get:(o,k)=>k in o?o[k]:()=>({})});
  vm.runInNewContext(code,{module,exports:module.exports,console,Promise,setTimeout,clearTimeout,
    process:{env:{NODE_ENV:'production',UNI_PLATFORM:'mp-weixin'}},require:id=>{
      if(id.includes('imageUrl'))return {normalizeImageUrl:url=>url};
      if(id.includes('/navbar'))return {statusBarHeight:44,navbarNavbarHeight:44};
      return generic;
    }});
  return module.exports;
}
// Run the same data diff used by the shipped uni-app mini-program runtime.
const {diff}=load('node_modules/@dcloudio/vue-cli-plugin-uni/packages/mp-vue/dist/mp.runtime.esm.js','\nexport {diff};');
function instance(options,extra={}) {
  const page={...options.data(),...extra};
  for(const [key,fn] of Object.entries(options.methods||{}))page[key]=fn.bind(page);
  return page;
}
function safePatch(previous,current) {
  const patch=plain(diff(plain(current),plain(previous)));
  assert.ok(Object.keys(patch).length>0);
  for(const key of Object.keys(patch))assert.match(key,/^(failedBadgeImages|fullscreenThumbFailed)\[\d+\]$/);
  return patch;
}

test('the actual mini-program diff demonstrates why raw URL object keys are unsafe',()=>{
  const url='https://q.wwyxc.xyz/api/files/images/avatar/a.jpg';
  const patch=diff({failedBadgeImages:{[url]:true}},{failedBadgeImages:{}});
  assert.ok(Object.keys(patch).some(key=>key.includes('.https://q.wwyxc.xyz/')));
});

test('badge failures and their fallback produce only safe array paths, including on re-entry',()=>{
  const options=load('utils/badgeImages.js').default;
  const url='https://q.wwyxc.xyz/api/files/images/avatar/a.jpg?size=100&item[0]=a';
  for(let entry=0;entry<3;entry++){
    const page=instance(options),before={failedBadgeImages:[]};
    assert.equal(page.badgeImageSource(url,'/static/wxtag.png'),url);
    page.onBadgeImageError(url,'/static/wxtag.png');
    const first=safePatch(before,{failedBadgeImages:page.failedBadgeImages});
    assert.equal(first['failedBadgeImages[0]'],url);
    assert.equal(page.badgeImageSource(url,'/static/wxtag.png'),'/static/wxtag.png');
    const previous={failedBadgeImages:plain(page.failedBadgeImages)};
    page.onBadgeImageError(url,'/static/wxtag.png');
    safePatch(previous,{failedBadgeImages:page.failedBadgeImages});
    assert.equal(page.badgeImageSource(url,'/static/wxtag.png'),'');
    page.onBadgeImageError(url,'/static/wxtag.png');
    assert.equal(page.failedBadgeImages.length,2);
    assert.equal(page.badgeImageSource('https://other.example.test/new.png'),'https://other.example.test/new.png');
  }
});

test('fullscreen thumbnail failure preserves original fallback and safe setData paths',()=>{
  const options=load('subpages/user/components/ShopDecorateView.vue').default;
  const original='https://q.wwyxc.xyz/api/files/images/poster/a.jpg';
  const second='https://q.wwyxc.xyz/api/files/images/poster/b.jpg';
  const page=instance(options,{fullscreenImages:[{image:original},{image:second}]});
  page.thumbify=url=>url+'?thumb=750';
  assert.equal(page.getFullscreenSlideSrc(page.fullscreenImages[0]),original+'?thumb=750');
  page.onFullscreenImageError(0);
  safePatch({fullscreenThumbFailed:[]},{fullscreenThumbFailed:page.fullscreenThumbFailed});
  assert.equal(page.getFullscreenSlideSrc(page.fullscreenImages[0]),original);
  assert.equal(page.getFullscreenSlideSrc(page.fullscreenImages[1]),second+'?thumb=750');
  assert.equal(page.fullscreenAutoplayStarted,true);assert.equal(page.readyAll,true);
  page.onFullscreenImageError(0);assert.equal(page.fullscreenThumbFailed.length,1);
  const previous={fullscreenThumbFailed:plain(page.fullscreenThumbFailed)};
  page.onFullscreenImageError(1);safePatch(previous,{fullscreenThumbFailed:page.fullscreenThumbFailed});
});
