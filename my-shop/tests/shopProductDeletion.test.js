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

const deletion = loadModule('utils/shopProductDeletion.js');

assert.deepStrictEqual(
  deletion.normalizeShopProductIds([1, '1', null, '', ' 2 ', undefined]),
  ['1', '2']
);

assert.deepStrictEqual(
  deletion.mergeShopDeletedProductIds(['1', 2], [2, '3']),
  ['1', '2', '3']
);

assert.deepStrictEqual(
  deletion.filterShopDeletedProducts([
    { id: 1 },
    { productId: '2' },
    { product_id: 3 },
    { relaId: 4 }
  ], ['1', 3]),
  [{ productId: '2' }, { relaId: 4 }]
);

assert.strictEqual(
  deletion.shouldConsumeShopProductChange({ type: 'delete', userId: 1054 }, '1054'),
  true
);
assert.strictEqual(
  deletion.shouldConsumeShopProductChange({ type: 'delete', userId: 1054 }, '525'),
  false
);

const userPageSource = fs.readFileSync(
  path.resolve(__dirname, '..', 'subpages/user/ShopPage.vue'),
  'utf8'
);
assert.ok(userPageSource.includes('await this.reloadShopListAfterDeletion();'));
assert.ok(userPageSource.includes('const retryDelays = [0, 300, 700];'));
assert.ok(userPageSource.includes('filterShopDeletedProducts(list, this.pendingDeletedProductIds)'));
assert.ok(userPageSource.includes('shouldConsumeShopProductChange(payload, this.userId)'));

console.log('shop product deletion tests passed');
