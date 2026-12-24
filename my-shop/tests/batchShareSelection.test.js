const assert = require('assert');
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const babel = require('@babel/core');

function loadModule(relativePath) {
  const filename = path.resolve(__dirname, '..', relativePath);
  const source = fs.readFileSync(filename, 'utf8');
  const transformed = babel.transformSync(source, {
    filename,
    presets: [require.resolve('@babel/preset-env')],
    sourceType: 'module'
  }).code;
  const module = { exports: {} };
  const runner = vm.runInThisContext(`(function (require, module, exports) { ${transformed}\n })`, { filename });
  runner(require, module, module.exports);
  return module.exports;
}

function createStorage() {
  const values = Object.create(null);
  return {
    getStorageSync(key) { return values[key]; },
    setStorageSync(key, value) { values[key] = value; },
    removeStorageSync(key) { delete values[key]; },
    values
  };
}

const selection = loadModule('utils/batchShareSelection.js');

assert.deepStrictEqual(
  selection.normalizeBatchShareProductIds([1, '1', 2, null, '', ' 3 ']),
  ['1', '2', '3']
);
assert.strictEqual(selection.getBatchShareSelectionLimit(2), 10);
assert.strictEqual(selection.getBatchShareSelectionLimit(21), 30);
assert.strictEqual(selection.getBatchShareSelectionLimit(60), 60);

const storage = createStorage();
assert.strictEqual(
  selection.saveBatchShareSelection({ userId: 9, productIds: [11, '12'] }, storage, 1000),
  true
);
assert.deepStrictEqual(selection.consumeBatchShareSelection('9', storage, 2000), {
  userId: '9',
  productIds: ['11', '12']
});
assert.strictEqual(selection.consumeBatchShareSelection('9', storage, 2000), null);

const expiredStorage = createStorage();
selection.saveBatchShareSelection({ userId: 9, productIds: [11] }, expiredStorage, 1000);
assert.strictEqual(
  selection.consumeBatchShareSelection('9', expiredStorage, 1000 + selection.BATCH_SHARE_SELECTION_TTL_MS + 1),
  null
);

const transferSource = fs.readFileSync(
  path.resolve(__dirname, '..', 'subpages/shop/batchTransfer/batchTransfer.vue'),
  'utf8'
);
assert.ok(transferSource.includes('@click="handleShareSelected"'));
assert.ok(transferSource.includes('saveBatchShareSelection'));

const shareSource = fs.readFileSync(
  path.resolve(__dirname, '..', 'subpages/shop/batchShare/batchShare.vue'),
  'utf8'
);
assert.ok(shareSource.includes('consumeBatchShareSelection'));
assert.ok(shareSource.includes('/product/batchGetByIds'));

console.log('batch share selection tests passed');
