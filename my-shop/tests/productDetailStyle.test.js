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

function test(name, fn) {
	try {
		fn();
		console.log(`ok - ${name}`);
	} catch (error) {
		console.error(`not ok - ${name}`);
		throw error;
	}
}

const detailStyle = loadModule('utils/productDetailStyle.js');

test('defaults unknown product detail styles to the classic layout', () => {
	assert.strictEqual(detailStyle.normalizeProductDetailStyle('style1'), 'style1');
	assert.strictEqual(detailStyle.normalizeProductDetailStyle('style2'), 'style2');
	assert.strictEqual(detailStyle.normalizeProductDetailStyle('unknown'), 'style1');
});

test('persists and reads the selected product detail style', () => {
	const values = {};
	const storage = {
		getStorageSync(key) { return values[key]; },
		setStorageSync(key, value) { values[key] = value; }
	};

	assert.strictEqual(detailStyle.readProductDetailStyle(storage), 'style1');
	assert.strictEqual(detailStyle.saveProductDetailStyle('style2', storage), 'style2');
	assert.strictEqual(detailStyle.readProductDetailStyle(storage), 'style2');
	assert.strictEqual(values.product_detail_style, 'style2');
});

test('keeps style 1 and style 2 as isolated display branches with shared actions', () => {
	const detailSource = fs.readFileSync(path.resolve(__dirname, '..', 'subpages/shop/productDetail/productDetail.vue'), 'utf8');
	const settingsSource = fs.readFileSync(path.resolve(__dirname, '..', 'subpages/mine/settings/settings.vue'), 'utf8');
	const classicBranch = detailSource.indexOf('v-if="!isProductDetailStyle2" class="page-content"');
	const feedBranch = detailSource.indexOf('v-if="isProductDetailStyle2" class="page-content feed-detail"');
	const sharedActionBar = detailSource.indexOf('<!-- 底部操作栏 -->');

	assert.ok(classicBranch >= 0);
	assert.ok(feedBranch > classicBranch);
	assert.ok(sharedActionBar > feedBranch);
	assert.strictEqual(detailSource.includes('class="feed-media-grid" :class="feedMediaGridClass"'), true);
	assert.strictEqual(detailSource.includes('@tap.stop="handleFeedMediaTap(index)"'), true);
	assert.strictEqual(detailSource.includes('@tap.stop="openProductTimeline"'), true);
	assert.strictEqual(detailSource.includes('class="feed-post-body"'), true);
	assert.match(detailSource, /\.feed-post-body\s*\{[\s\S]*?margin-left:\s*86rpx;/);
	assert.strictEqual(detailSource.includes('class="feed-author-time-row"'), true);
	assert.match(detailSource, /feed-author-time-row[\s\S]*?feed-author-time[\s\S]*?timeline-trigger/);
	assert.strictEqual(detailSource.includes('v-if="isOwnProduct" class="icon detail-style-toggle"'), true);
	assert.strictEqual(detailSource.includes('@tap.stop="toggleProductDetailStyle(true)"'), true);
	assert.strictEqual(detailSource.includes('if (!this.isOwnProduct) return;'), true);
	assert.strictEqual(detailSource.includes('saveProductDetailStyle(nextStyle)'), true);
	assert.strictEqual(settingsSource.includes("setProductDetailStyle('style1')"), true);
	assert.strictEqual(settingsSource.includes("setProductDetailStyle('style2')"), true);
});

test('keeps the feed detail canvas continuously white without grey section bands', () => {
	const detailSource = fs.readFileSync(path.resolve(__dirname, '..', 'subpages/shop/productDetail/productDetail.vue'), 'utf8');

	assert.match(detailSource, /\.product-detail-root--feed\s*\{[\s\S]*?background:\s*#fff;/);
	assert.match(detailSource, /\.product-detail-root--feed[\s\S]*?\.product-detail-page\s*\{[\s\S]*?background:\s*#fff;/);
	assert.match(detailSource, /\.feed-detail\s*\{[\s\S]*?background:\s*#fff;/);
	assert.match(detailSource, /\.feed-detail-section\s*\{[\s\S]*?margin-top:\s*0;/);
});

test('renders the collapsed feed copy as six lines with a two-line fade and a separate line-seven toggle', () => {
	const detailSource = fs.readFileSync(path.resolve(__dirname, '..', 'subpages/shop/productDetail/productDetail.vue'), 'utf8');

	assert.strictEqual(detailSource.includes('class="feed-copy-body-shell"'), true);
	assert.strictEqual(detailSource.includes('class="feed-copy-fade"'), true);
	assert.match(detailSource, /\.feed-copy-body-shell--collapsed\s*\{[\s\S]*?max-height:\s*276rpx;[\s\S]*?overflow:\s*hidden;/);
	assert.match(detailSource, /\.feed-copy-fade\s*\{[\s\S]*?height:\s*92rpx;[\s\S]*?linear-gradient/);
	assert.match(detailSource, /\.feed-copy-toggle\s*\{[\s\S]*?display:\s*flex;/);
	assert.match(detailSource, /\.feed-copy-body\s*\{[\s\S]*?font-weight:\s*400;[\s\S]*?color:\s*#1f2329;/);
	assert.match(detailSource, /\.feed-copy-toggle\s*\{[\s\S]*?font-size:\s*28rpx;[\s\S]*?font-weight:\s*500;/);
	assert.strictEqual(detailSource.includes('{{ feedCopyText }}'), true);
});

test('places compact product attributes immediately after the stronger product summary card', () => {
	const detailSource = fs.readFileSync(path.resolve(__dirname, '..', 'subpages/shop/productDetail/productDetail.vue'), 'utf8');
	const summaryIndex = detailSource.indexOf('class="feed-product-summary"');
	const attributesIndex = detailSource.indexOf('class="feed-product-attributes"');
	const shippingIndex = detailSource.indexOf('class="feed-info-block"');

	assert.ok(summaryIndex >= 0);
	assert.ok(attributesIndex > summaryIndex);
	assert.ok(shippingIndex > attributesIndex);
	assert.strictEqual(detailSource.includes('v-if="hasProductAttributes" class="feed-detail-section"'), false);
	assert.match(detailSource, /\.feed-product-summary__title\s*\{[\s\S]*?font-weight:\s*600;[\s\S]*?color:\s*#1f2329;/);
	assert.match(detailSource, /feedProductAttributes\(\)[\s\S]*?goods\.categoryList[\s\S]*?goods\.tags/);
	assert.match(detailSource, /feedProductAttributes\(\)[\s\S]*?this\.specData\.selectedSize[\s\S]*?this\.specData\.selectedColor/);
});

console.log('productDetailStyle tests passed');
