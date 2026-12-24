const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
function load() {
 const src = fs.readFileSync('subpages/mywallet/withdraw.vue', 'utf8').match(/<script>([\s\S]*?)<\/script>/)[1].replace(/^\s*import .*$/gm, '').replace('export default', 'component =');
 const calls = [];
 const ctx = {component: null, console, uni: {showModal: x => calls.push(x), showToast() {}}};
 vm.runInNewContext(src, ctx);
 const state = ctx.component.data();
 for (const [key, fn] of Object.entries(ctx.component.methods)) state[key] = fn.bind(state);
 return {state, component: ctx.component, calls};
}
test('entering withdrawal loads corresponding configured text each time', async () => {
 const {state, component, calls} = load();
 const urls = [];
 state.accountType = 2;
 state.$get = async (url, params) => {urls.push([url, params.accountType]); return {code:200, data:'佣金说明\n第二行'};};
 await component.onShow.call(state);
 await component.onShow.call(state);
 assert.equal(calls.length, 2);
 assert.equal(calls[0].content, '佣金说明\n第二行');
 assert.equal(urls[0][0], '/wallet/withdraw/instructions');
 assert.equal(urls[0][1], 2);
});
test('failed instructions request does not display stale instructions', async () => {
 const {state, calls} = load();
 state.withdrawInstructions = '旧内容';
 state.$get = async () => ({code:500, message:'读取失败'});
 await state.loadWithdrawInstructions();
 assert.equal(calls.length, 0);
 assert.equal(state.withdrawInstructions, '');
});

test('wallet record avatars normalize paths and fall back after load failure', () => {
 const imageScript = fs.readFileSync('utils/imageUrl.js', 'utf8').replace(/export /g, '');
 const source = fs.readFileSync('subpages/mine/mywallet/mywallet.vue', 'utf8');
 const script = source.match(/<script>([\s\S]*?)<\/script>/)[1].replace(/^\s*import .*$/gm, '').replace('export default', 'component =');
 const ctx = {component:null, uploadUrl:'https://qa.example/api/files/', URL, console};
 vm.runInNewContext(imageScript + script, ctx);
 const state = ctx.component.data();
 for (const [key, fn] of Object.entries(ctx.component.methods)) state[key] = fn.bind(state);
 state.$set = (item, key, value) => {item[key]=value;};
 assert.equal(state.walletAvatar(''), '/static/default-avatar.png');
 assert.equal(state.walletAvatar('/api/files/images/avatar.png'), 'https://qa.example/api/files/images/avatar.png');
 const record = {userAvatar:'https://old.example/expired.png'};
 state.onRecordAvatarError(record, 'userAvatar');
 assert.equal(state.walletAvatar(record.userAvatar), '/static/default-avatar.png');
 assert.ok(source.includes('@error="onRecordAvatarError(item, \'userAvatar\')"'));
 assert.ok(source.includes('@error="onRecordAvatarError(item, \'avatarUrl\')"'));
});

test('wallet prefers the usable profile URL and retains its remote file host', async () => {
 const imageScript = fs.readFileSync('utils/imageUrl.js', 'utf8').replace(/export /g, '');
 const src = fs.readFileSync('subpages/mine/mywallet/mywallet.vue','utf8').match(/<script>([\s\S]*?)<\/script>/)[1].replace(/^\s*import .*$/gm,'').replace('export default','component =');
 const ctx = {component:null, uploadUrl:'http://192.168.2.227:9999/api/files/', URL, console};
 vm.runInNewContext(imageScript + src, ctx);
 const state = ctx.component.data();
 for(const [key,fn] of Object.entries(ctx.component.methods)) state[key]=fn.bind(state);
 state.$get=async()=>({code:200,data:{avatarName:'/uploads/old.jpg',avatarUrl:'https://q.100xc.top/api/files/avatar.jpg'}});
 await state.loadUserInfo();
 assert.equal(state.userAvatar,'https://q.100xc.top/api/files/avatar.jpg');
});
test('wallet first show does not duplicate initialization requests', () => {
 const src = fs.readFileSync('subpages/mine/mywallet/mywallet.vue','utf8').match(/<script>([\s\S]*?)<\/script>/)[1].replace(/^\s*import .*$/gm,'').replace('export default','component =');
 const ctx={component:null};vm.runInNewContext(src,ctx);
 let count=0;
 const state={...ctx.component.data(),loadData(){count++;},loadCommissionRecords(){},loadWithdrawRecords(){}};
 ctx.component.onShow.call(state);assert.equal(count,0);
 state.pageInitialized=true;
 ctx.component.onShow.call(state);assert.equal(count,1);
});
