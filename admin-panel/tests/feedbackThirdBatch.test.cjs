const test = require('node:test')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const vm = require('node:vm')
const babel = require('@babel/core')
const { parse } = require('@vue/compiler-sfc')
const vue = require('vue')

const root = path.resolve(__dirname, '..')
const body = data => ({ data: { code: 200, success: true, data } })
const defer = () => { let resolve, reject; const promise = new Promise((a,b) => {resolve=a;reject=b}); return {promise,resolve,reject} }
function load(file, mocks = {}, exports = []) {
  let source = fs.readFileSync(path.join(root, file), 'utf8')
  if (file.endsWith('.vue')) source = parse(source).descriptor.scriptSetup.content
  if (exports.length) source += '\nexport {' + exports.join(',') + '}'
  const module = { exports: {} }
  const messages = []
  const modules = {
    vue: { ...vue, onMounted: () => {} },
    'element-plus': { ElMessage: { success: x=>messages.push(x), error: x=>messages.push(x), info: x=>messages.push(x) } },
    '@element-plus/icons-vue': {}, ...mocks
  }
  const code = babel.transformSync(source, { babelrc:false, configFile:false, plugins:['@babel/plugin-transform-modules-commonjs'] }).code
  vm.runInNewContext(code, { module, exports:module.exports, require:id => {
    if (id in modules) return modules[id]
    throw new Error('Unmocked import: ' + id)
  }, console:{log(){},warn(){},error(){}}, window:{addEventListener(){}}, FormData:class { append(){} }, Date, setTimeout, clearTimeout }, {filename:file})
  return Object.assign(module.exports, { messages })
}
const upload = load('src/utils/uploadResult.js')
const api = load('src/api/feedbackControls.js', {'@/utils/request': () => {}})

test('upload result rejects business errors and server disk paths, accepts actual public URL', () => {
  assert.equal(upload.uploadedImageUrl(body({fileUrl:'https://assets.example/api/files/images/a.png'})), 'https://assets.example/api/files/images/a.png')
  assert.throws(()=>upload.uploadedImageUrl(body({filePath:'C:\\uploads\\a.png'})), /图片地址/)
  assert.throws(()=>upload.uploadedImageUrl({data:{code:200,success:false,message:'禁止上传'}}), /禁止上传/)
  assert.throws(()=>upload.uploadedImageUrl(body({url:'javascript:alert(1)'})), /图片地址/)
})

test('payment and agent upload callbacks update previews only after successful URL validation', async () => {
  for (const item of [
    ['payment-config', 'customUpload', 'payIconUrl'],
    ['agent', 'customPackageImageUpload', 'packageForm']
  ]) {
    let response=body({fileUrl:'https://assets.example/icon.png'}), successes=0, errors=0
    const page=load(`src/views/setting/${item[0]}/index.vue`, {
      '@/api': {upLoadImg:async()=>response}, '@/utils/uploadResult':upload
    }, [item[1],item[2]])
    const options={file:{},onSuccess:()=>successes++,onError:()=>errors++}
    await page[item[1]](options)
    const current=()=>item[0]==='agent'?page.packageForm.packageImage:page.payIconUrl.value
    assert.equal(current(),'https://assets.example/icon.png')
    assert.equal(successes,1)
    response=body({filePath:'/home/server/a.png'})
    await Promise.resolve(page[item[1]](options)).catch(()=>{})
    assert.equal(current(),'https://assets.example/icon.png')
    assert.equal(errors,1)
    assert.equal(successes,1)
  }
})

test('entry settings do not allow saving before a valid load, and prevent concurrent saves', async () => {
  let reads=0, writes=0, pending=defer()
  const flags={materialSync:true,oneClickTransfer:false,autoTransfer:true}
  const page=load('src/views/setting/feature-entries/index.vue', {
    '@/api/feedbackControls':{...api,getFeatureEntries:async()=>{reads++;return body(flags)},saveFeatureEntries:async data=>{writes++;assert.equal(data.oneClickTransfer,true);return pending.promise}}
  }, ['load','save','form','ready','saving','error'])
  await page.save(); assert.equal(writes,0)
  await page.load(); assert.equal(reads,1); assert.equal(page.ready.value,true)
  assert.equal(page.form.oneClickTransfer,false)
  page.form.oneClickTransfer=true
  const saving=page.save(); await page.save(); await page.load()
  assert.equal(writes,1);assert.equal(reads,1)
  pending.reject(new Error('保存失败'))
  await saving
  assert.equal(page.saving.value,false);assert.match(page.error.value,/保存失败/)
  assert.equal(page.messages.length,0)
})

test('invalid or failed entry load stays disabled and does not overwrite settings', async () => {
  let response=body({materialSync:false})
  const page=load('src/views/setting/feature-entries/index.vue', {
    '@/api/feedbackControls':{...api,getFeatureEntries:async()=>response}
  }, ['load','ready','form','error'])
  await page.load(); assert.equal(page.ready.value,false); assert.match(page.error.value,/格式/)
  assert.equal(page.form.materialSync,true)
  response={data:{code:403,success:false,message:'无权限'}}
  await page.load(); assert.equal(page.ready.value,false);assert.match(page.error.value,/无权限/)
})

test('health refresh displays returned services, blocks duplicate request and retains last result on failure', async () => {
  let pending=defer(), calls=0
  const page=load('src/views/setting/service-health/index.vue', {
    '@/api/feedbackControls':{...api,getServiceHealth:()=>{calls++;return pending.promise}}
  }, ['load','services','checkedAt','error','loading'])
  const first=page.load(); await page.load(); assert.equal(calls,1)
  pending.resolve(body({checkedAt:Date.now(),services:[{key:'db',name:'数据库',status:'UP',elapsedMs:2},{key:'rabbit',name:'RabbitMQ',status:'TIMEOUT',elapsedMs:3000}]}))
  await first;assert.equal(page.services.value.length,2);assert.ok(page.checkedAt.value)
  pending=defer(); const next=page.load();pending.reject(new Error('网络断开'));await next
  assert.equal(page.services.value.length,2);assert.match(page.error.value,/网络断开/);assert.equal(page.loading.value,false)
})

test('upload operation code exemptions apply only to exact POST paths; saves and delete remain protected', () => {
  const store={getters:{token:'local-test-admin'}}
  const page=load('src/utils/request.js', {
    axios:{create:()=>({interceptors:{request:{use(){}},response:{use(){}}}})},
    '@/store':store, '@/router':{}, '@/config/env':{getBaseURL:()=>'',getTimeout:()=>1000,getCurrentEnv:()=> 'test'}
  }, ['requiresOperationCode'])
  for (const url of ['/local-file/upload','/local-file/upload/dtot','/api/local-file/upload/dto']) {
    assert.equal(page.requiresOperationCode({method:'post',url}),false)
    assert.equal(page.requiresOperationCode({method:'delete',url}),true)
  }
  for (const url of ['/local-file/upload/delete','/admin/feature-entries','/admin/text-regex-config','/system-config/batch-update']) {
    assert.equal(page.requiresOperationCode({method:'put',url}),true)
  }
})

test('regex page loads and saves all six groups together, rejects incomplete data and blank custom rules', async () => {
  const names=['contactMask','priceMask','priceExtract','imageContact','barcodeExtract','productCodeExtract']
  const rules=Object.fromEntries(names.map(key=>[key,null]))
  const defaults=Object.fromEntries(names.map(key=>[key,['(example)']]))
  let response=body({rules,defaults}), writes=0, saved
  const page=load('src/views/setting/text-regex-config/index.vue', {
    '@/api/textRegexConfig':{getTextRegexConfig:async()=>response,saveTextRegexConfig:async data=>{writes++;saved=data;return body({})}}
  }, ['loadConfig','saveConfig','groups','ready','loadError'])
  await page.loadConfig();assert.equal(page.ready.value,true);assert.equal(page.groups.length,6)
  const product=page.groups.find(g=>g.key==='productCodeExtract')
  product.mode='custom';product.custom=['款式=([A-Z0-9-]+)']
  await page.saveConfig();assert.equal(writes,1);assert.deepEqual(Object.keys(saved.rules).sort(),names.sort())
  assert.equal(saved.rules.productCodeExtract[0],'款式=([A-Z0-9-]+)');assert.equal(saved.rules.barcodeExtract,null)
  product.custom=[' '];await page.saveConfig();assert.equal(writes,1)
  response=body({rules:{contactMask:null},defaults})
  await page.loadConfig();assert.equal(page.ready.value,false);assert.match(page.loadError.value,/格式错误/)
})
