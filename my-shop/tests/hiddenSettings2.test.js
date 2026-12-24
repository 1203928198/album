const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('fs'),path=require('path'),vm=require('vm');
const babel=require('@babel/core'),compiler=require('vue-template-compiler');
const root=path.resolve(__dirname,'..');
const plain=value=>JSON.parse(JSON.stringify(value));
function runtime(values={id:'7',token:'test-token'}) {
  return {values,toasts:[],getStorageSync:key=>values[key],setStorageSync:(key,value)=>{values[key]=plain(value);},showToast(value){this.toasts.push(value);}};
}
function load(file,uni,cache=new Map()) {
  if(cache.has(file))return cache.get(file);
  const raw=fs.readFileSync(path.join(root,file),'utf8');
  const source=file.endsWith('.vue')?compiler.parseComponent(raw).script.content:raw;
  const code=babel.transformSync(source,{babelrc:false,configFile:false,plugins:['@babel/plugin-transform-modules-commonjs']}).code;
  const module={exports:{}};
  vm.runInNewContext(code,{module,exports:module.exports,require:id=>{
    if(id.endsWith('.vue'))return {__esModule:true,default:{}};
    if(id==='dayjs')return require('dayjs');
    const target=id.startsWith('@/')?id.slice(2):path.relative(root,path.resolve(path.dirname(path.join(root,file)),id));
    return load(target,uni,cache);
  },uni,console,Date,Promise,Set,Map});
  cache.set(file,module.exports);return module.exports;
}
function instance(options,extra={}) {
  const page={...options.data(),$emit(){},...extra};
  Object.entries(options.methods||{}).forEach(([key,fn])=>{page[key]=fn.bind(page);});
  Object.entries(options.computed||{}).forEach(([key,fn])=>{Object.defineProperty(page,key,{get:()=>fn.call(page)});});
  return page;
}

test('settings keep false and zero, validate counts and isolate accounts including logout',()=>{
  const uni=runtime(),settings=load('utils/hiddenSettings2.js',uni);
  settings.saveHiddenSettings2({hasVideo:false,minImages:0,maxImages:'12',hasPriceText:true},'7');
  assert.deepEqual(plain(settings.readHiddenSettings2()),{hasVideo:'false',minImages:'0',maxImages:'12',hasPriceText:'true',textOnly:''});
  assert.throws(()=>settings.saveHiddenSettings2({minImages:3,maxImages:2},'7'),/最少张数/);
  for(const count of ['-1','1.2','1001','abc'])assert.throws(()=>settings.saveHiddenSettings2({minImages:count},'7'),/整数/);
  uni.values.id='8';assert.equal(settings.readHiddenSettings2().hasVideo,'');
  assert.throws(()=>settings.saveHiddenSettings2({textOnly:true},'7'),/账号已变化/);
  uni.values.id='7';delete uni.values.token;assert.equal(settings.readHiddenSettings2().minImages,'');
});

test('text-only mode clears conflicting image and video conditions and corrupt saved data falls back',()=>{
  const uni=runtime(),settings=load('utils/hiddenSettings2.js',uni);
  const value=settings.saveHiddenSettings2({hasVideo:'true',minImages:2,maxImages:3,hasPriceText:'false',textOnly:true},'7');
  assert.deepEqual(plain(value),{hasVideo:'',minImages:'',maxImages:'',hasPriceText:'false',textOnly:'true'});
  uni.values.__hidden_settings2__7={minImages:'bad'};
  assert.deepEqual(plain(settings.readHiddenSettings2()),plain(settings.defaultHiddenSettings2()));
});

test('more-apps entry opens the actual settings dialog',()=>{
  const uni=runtime(),page=load('subpages/mine/moreApps/moreApps.vue',uni).default;let opened=0;
  page.methods.openHiddenSettings2.call({$refs:{hiddenSettings2Dialog:{open(){opened++;}}}});
  assert.equal(opened,1);
  const parsed=compiler.parseComponent(fs.readFileSync(path.join(root,'subpages/mine/moreApps/moreApps.vue'),'utf8'));
  const result=compiler.compile(parsed.template.content);
  assert.deepEqual(result.errors,[]);
  assert.match(parsed.template.content,/name="eye-off"/);assert.match(parsed.template.content,/隐藏设置2/);
});

test('icon custom click opens the dialog without relying on a bubbling tap; text and whitespace remain clickable',()=>{
  const Vue=require('vue'),uni=runtime(),options=load('subpages/mine/moreApps/moreApps.vue',uni).default;
  const template=compiler.parseComponent(fs.readFileSync(path.join(root,'subpages/mine/moreApps/moreApps.vue'),'utf8')).template.content;
  const page=new Vue({...options,...compiler.compileToFunctions(template),components:{...options.components,'u-icon':load('uview-ui/components/u-icon/u-icon.vue',uni).default}});
  let opened=0,stopped=0;page.$refs.hiddenSettings2Dialog={open(){opened++;}};
  const tree=page._render();
  const find=(node,predicate)=>predicate(node)?node:(node.children||[]).map(child=>find(child,predicate)).find(Boolean);
  const icon=find(tree,node=>node.componentOptions && node.componentOptions.propsData && node.componentOptions.propsData.name==='eye-off');
  assert.equal(typeof icon.componentOptions.listeners.click,'function');
  // 小程序组件只发出自定义 click、没有父级原生 tap 时，入口也必须打开。
  icon.componentOptions.listeners.click('');assert.equal(opened,1);
  const wrapper=find(tree,node=>node.children && node.children.includes(icon));
  wrapper.data.on.tap({stopPropagation(){stopped++;}});assert.equal(stopped,1);assert.equal(opened,1);
  const entry=find(tree,node=>node.children && node.children.includes(wrapper));
  entry.data.on.tap({});assert.equal(opened,2);
  page.$destroy();
});

test('dialog edit, reset and close do not persist until confirmed; reopening restores saved values',()=>{
  const uni=runtime(),settings=load('utils/hiddenSettings2.js',uni);
  settings.saveHiddenSettings2({hasVideo:'false',minImages:'0'},'7');
  const options=load('subpages/mine/moreApps/components/HiddenSettings2Dialog.vue',uni).default;
  const page=instance(options);page.open();assert.equal(page.show,true);assert.equal(page.videoIndex,2);
  page.reset();page.show=false;assert.equal(settings.readHiddenSettings2().hasVideo,'false');
  page.open();assert.equal(page.form.hasVideo,'false');page.form.maxImages='3';page.confirm();
  assert.equal(page.show,false);assert.equal(settings.readHiddenSettings2().maxImages,'3');
  page.open();page.reset();page.confirm();assert.equal(settings.readHiddenSettings2().hasVideo,'');
});

test('invalid input, switched account and failed storage keep dialog open and preserve old settings',()=>{
  const uni=runtime(),settings=load('utils/hiddenSettings2.js',uni);
  settings.saveHiddenSettings2({hasPriceText:'true'},'7');
  const page=instance(load('subpages/mine/moreApps/components/HiddenSettings2Dialog.vue',uni).default);
  page.open();page.form.minImages='5';page.form.maxImages='2';page.confirm();assert.equal(page.show,true);
  assert.equal(settings.readHiddenSettings2().hasPriceText,'true');assert.match(uni.toasts.at(-1).title,/最少张数/);
  uni.values.id='8';page.reset();page.confirm();assert.equal(page.show,true);assert.match(uni.toasts.at(-1).title,/账号已变化/);
  uni.values.id='7';page.open();uni.setStorageSync=()=>{throw new Error('存储失败');};page.reset();page.confirm();
  assert.equal(page.show,true);assert.equal(settings.readHiddenSettings2().hasPriceText,'true');
});

test('list reload happens once on changed preferences and image-search mode remains unchanged',()=>{
  const uni=runtime(),settings=load('utils/hiddenSettings2.js',uni);let reloads=0;const jobs=[];
  const mixin=settings.createHiddenSettings2Mixin(function(){reloads++;});
  const page={...mixin.data(),$nextTick:fn=>jobs.push(fn)};
  mixin.onShow.call(page);assert.equal(jobs.length,0);
  settings.saveHiddenSettings2({hasVideo:'false'},'7');mixin.onShow.call(page);assert.equal(page.hiddenSettings2.hasVideo,'false');
  jobs.shift()();assert.equal(reloads,1);mixin.onShow.call(page);assert.equal(jobs.length,0);
  page.resultMode='image';settings.saveHiddenSettings2({minImages:'0'},'7');mixin.onShow.call(page);assert.equal(jobs.length,0);
  page.resultMode='text';settings.saveHiddenSettings2({maxImages:'2'},'7');mixin.onShow.call(page);mixin.onUnload.call(page);jobs.shift()();assert.equal(reloads,1);
});

test('search dialog removes migrated conditions while retaining date/source/category and their reset behavior',()=>{
  const uni=runtime(),settings=load('utils/hiddenSettings2.js',uni);settings.saveHiddenSettings2({hasVideo:'false'},'7');
  const page=instance(load('components/SearchProductDialog/SearchProductDialog.vue',uni).default,{showSource:true,showCategory:true,categoryFallback:false});
  page.open({hasVideo:'true',minImages:'2',startTime:'2026-10-01',sourceList:[{id:3}],categoryList:[{id:4}]});
  assert.equal(page.form.hasVideo,'');assert.equal(page.form.minImages,'');assert.equal(page.form.startTime,'2026-10-01');assert.equal(page.form.sourceList[0].id,3);
  page.confirm();page.reset();assert.equal(page.form.startTime,'');assert.equal(page.form.categoryList.length,0);
  assert.equal(settings.readHiddenSettings2().hasVideo,'false');
  const template=compiler.parseComponent(fs.readFileSync(path.join(root,'components/SearchProductDialog/SearchProductDialog.vue'),'utf8')).template.content;
  assert.doesNotMatch(template,/最少张数|价格文案|仅文案无图视频/);
  assert.deepEqual(compiler.compile(template).errors,[]);
});

test('time-group reload waits for the current request and applies only the latest changed settings',()=>{
  const uni=runtime(),settings=load('utils/hiddenSettings2.js',uni);let reloads=0,applied;
  const mixin=settings.createHiddenSettings2Mixin(function(){reloads++;applied=this.hiddenSettings2.maxImages;},true);
  const page={...mixin.data(),loading:true,$nextTick:fn=>fn()};
  settings.saveHiddenSettings2({maxImages:'2'},'7');mixin.onShow.call(page);assert.equal(reloads,0);
  settings.saveHiddenSettings2({maxImages:'3'},'7');mixin.onShow.call(page);assert.equal(reloads,0);
  page.loading=false;mixin.watch.loading.call(page,false);assert.equal(reloads,1);assert.equal(applied,'3');
  mixin.watch.loading.call(page,false);assert.equal(reloads,1);
});
