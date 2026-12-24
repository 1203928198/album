const { test } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const os = require('node:os');
const { spawnSync } = require('node:child_process');

function checkFixture(t, wxml, js = 'var ready = true;') {
  const prefix = path.join(os.tmpdir(), 'codex-mp-syntax-');
  const directory = fs.mkdtempSync(prefix);
  t.after(() => {
    assert.ok(path.resolve(directory).startsWith(path.resolve(prefix)));
    fs.rmSync(directory, { recursive: true, force: true });
  });
  fs.writeFileSync(path.join(directory, 'page.wxml'), wxml);
  fs.writeFileSync(path.join(directory, 'page.js'), js);
  return spawnSync(process.execPath, [path.resolve(__dirname, '../scripts/check-mp-weixin-syntax.js'), directory], { encoding: 'utf8' });
}

test('rejects the conditional style object emitted by the old uni-app compiler', t => {
  const result = checkFixture(t, `<view style="{{(showTabBar?{height:'100%'}:{})}}"></view>`);
  assert.equal(result.status, 1);
  assert.match(result.stderr, /style 绑定包含未转换的对象表达式/);
});

test('accepts CSS class switching and serialized string styles', t => {
  const result = checkFixture(t, `<view class="{{['cart-root',showTabBar?'cart-root--tab':'']}}" style="{{'height:'+(navHeight+'px')+';'}}"><u-button custom-style="{{({width:'100%'})}}"></u-button></view>`);
  assert.equal(result.status, 0, result.stderr);
});

test('continues rejecting unsupported JavaScript syntax', t => {
  const result = checkFixture(t, '<view></view>', 'var value = user?.name;');
  assert.equal(result.status, 1);
  assert.match(result.stderr, /page.js/);
});
