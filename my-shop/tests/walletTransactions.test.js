const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

function page(file, overrides = {}) {
  const source = fs.readFileSync(path.join(__dirname, '..', file), 'utf8');
  const script = source.match(/<script>([\s\S]*?)<\/script>/)[1]
    .replace(/^\s*import .*;\s*$/gm, '').replace('export default', 'component =');
  const sandbox = { component: null, SelectCustomerDialog: {}, baseURL: 'http://qa/api', uploadUrl: '',
    console, setTimeout: () => {}, uni: {showToast() {}, showLoading() {}, hideLoading() {}, navigateTo() {}, ...overrides.uni} };
  vm.runInNewContext(script, sandbox);
  const state = {...sandbox.component.data(), ...overrides};
  for (const [name, method] of Object.entries(sandbox.component.methods)) state[name] = method.bind(state);
  return {state, component: sandbox.component, uni: sandbox.uni};
}

test('wallet uses transaction filters, response pagination and original signed amounts', async () => {
  const requests = [];
  const {state} = page('subpages/mywallet/incomeExpenseDetail.vue', {$post: async (url, body) => {
    requests.push({url, body});
    return {code: 200, data: {hasNext: body.page === 1, records: [{id: body.page, title: '商品销售', transactionType: 1, amount: '+12.50', createTime: '2026-10-06 12:00'}]}};
  }});
  state.selfFilter = 1; await state.loadSelfData(); await state.loadSelfData();
  assert.equal(requests[0].url, '/wallet/transactions/search');
  assert.equal(requests[0].body.accountType, 1); assert.equal(requests[0].body.transactionType, 1);
  assert.equal(requests[1].body.page, 2); assert.equal(state.selfNoMore, true);
  assert.equal(state.selfRecordList[0].amount, '+12.50');
  assert.equal(state.selfRecordList[0].title, '商品销售');
});

test('failed wallet page does not skip that page on retry', async () => {
  let fail = true;
  const {state} = page('subpages/mywallet/incomeExpenseDetail.vue', {$post: async () => {
    if (fail) return {code: 500};
    return {code: 200, data: {records: [], hasNext: false}};
  }});
  await state.loadSelfData(); assert.equal(state.selfPage, 1);
  fail = false; await state.loadSelfData(); assert.equal(state.selfPage, 2);
});

test('transaction detail uses its own API and withdrawal detail remains compatible', async () => {
  const urls = [];
  const {state} = page('subpages/mywallet/recordDetail.vue', {$get: async url => {
    urls.push(url); return {code: 200, data: {id: 9, title: '商品销售', amount: '+12.50', transactionType: 1, transactionNo: 'QA-9'}};
  }});
  state.id = 9; state.recordType = 'transaction'; await state.loadDetail();
  assert.equal(state.recordDetail.transactionNo, 'QA-9'); assert.equal(state.recordDetail.amount, '+12.50');
  state.recordType = 'withdraw'; await state.loadDetail();
  assert.deepEqual(urls, ['/wallet/transactions/detail/9', '/wallet/withdraw/detail/id/9']);
});
