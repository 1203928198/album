const assert = require('assert');
const fs = require('fs');
const path = require('path');

const entryFiles = [
	'pages/index/index.vue',
	'subpages/user/ShopPage.vue',
	'subpages/productList/productList.vue',
	'subpages/search/searchCenter.vue',
	'subpages/search/searchPage.vue'
];

entryFiles.forEach((relativePath) => {
	const source = fs.readFileSync(path.resolve(__dirname, '..', relativePath), 'utf8');
	assert.ok(source.includes('@/utils/imageSearch.js'), `${relativePath} must use the shared image-search protocol`);
	assert.ok(source.includes('normalizeImageSearchResponse'), `${relativePath} must normalize image-search responses`);
	assert.ok(source.includes('uploadImageSearchWithRetry'), `${relativePath} must use bounded transient upload retries`);
	if (relativePath === 'pages/index/index.vue') {
		assert.ok(source.includes('latestImageSearchRequestId: 0'), 'home page must initialize image-search request sequencing');
	}
	assert.ok(!source.includes('setStorageSync("__image_search_result__"'), `${relativePath} must not write the legacy cache`);
	assert.ok(!source.includes("setStorageSync('__image_search_result__'"), `${relativePath} must not write the legacy cache`);
});

const resultConsumers = [
	'subpages/productList/productList.vue',
	'subpages/search/searchPage.vue'
];

resultConsumers.forEach((relativePath) => {
	const source = fs.readFileSync(path.resolve(__dirname, '..', relativePath), 'utf8');
	assert.ok(source.includes('readImageSearchResult()'), `${relativePath} must consume the versioned cache`);
	assert.ok(source.includes('ImageSearchCandidateTabs'), `${relativePath} must expose multiple image-result groups`);
	assert.ok(source.includes('getImageSearchCandidateSelection'), `${relativePath} must select candidate result groups consistently`);
	assert.ok(source.includes('fetchImageSearchCandidate'), `${relativePath} must load an independent result for a selected crop`);
	assert.ok(source.includes('candidateId'), `${relativePath} must send the selected crop id to the backend`);
});

const productListSource = fs.readFileSync(path.resolve(__dirname, '..', 'subpages/productList/productList.vue'), 'utf8');
assert.ok(
	productListSource.includes('`/public/shop/${encodeURIComponent(shopLink)}/search-by-image`'),
	'public shop candidate search and pagination must keep using the anonymous shop-scoped endpoint'
);

const homeSource = fs.readFileSync(path.resolve(__dirname, '..', 'pages/index/index.vue'), 'utf8');
assert.ok(
	homeSource.includes("this.uploadAndSearchImage(filePath, 'image', 'image', 'full')"),
	'home camera entry must request the whole-image fast path'
);
assert.ok(
	homeSource.includes("this.uploadAndSearchImage(media.filePath, 'image', media.sourceMediaType)"),
	'home album entry must keep automatic multi-candidate detection'
);

const shopSource = fs.readFileSync(path.resolve(__dirname, '..', 'subpages/user/ShopPage.vue'), 'utf8');
assert.ok(
	shopSource.includes('this.uploadAndSearchImage(filePath, "image", null, "image", "full")'),
	'shop camera entry must request the whole-image fast path'
);
assert.ok(
	shopSource.includes('this.uploadAndSearchImage(media.filePath, media.mediaType, media.file, media.sourceMediaType)'),
	'shop album entry must keep automatic multi-candidate detection'
);

console.log('imageSearch integration tests passed');
