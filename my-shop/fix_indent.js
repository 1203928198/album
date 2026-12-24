const fs = require('fs');
let content = fs.readFileSync('pages/ShoppingCart/ShoppingCart.vue', 'utf8');

// Remove the incorrectly placed captureVideoFrame
const badCap = `
\t\tcaptureVideoFrame(item) {
\t\t\tif (this.videoThumbnailCache[item.id]) return;
\t\t\tconst videoUrl = this.getProductVideoUrl(item.productImage);
\t\t\tif (!videoUrl) return;

\t\t\t// #ifdef MP-WEIXIN
\t\t\ttry {
\t\t\t\tconst decoder = wx.createVideoDecoder();
\t\t\t\tconst itemId = item.id;
\t\t\t\tconst self = this;

\t\t\t\tdecoder.start({ source: videoUrl, mode: 0 });

\t\t\t\tdecoder.on('start', () => {
\t\t\t\t\tdecoder.getFrameData({ time: 1500 });
\t\t\t\t});

\t\t\t\tdecoder.on('frame', (res) => {
\t\t\t\t\tconst offCanvas = wx.createOffscreenCanvas({
\t\t\t\t\t\ttype: '2d',
\t\t\t\t\t\twidth: res.width,
\t\t\t\t\t\theight: res.height
\t\t\t\t\t});
\t\t\t\t\tconst ctx = offCanvas.getContext('2d');
\t\t\t\t\tconst imageData = ctx.createImageData(res.width, res.height);
\t\t\t\t\tconst frameData = new Uint8ClampedArray(res.data);
\t\t\t\t\timageData.data.set(frameData);
\t\t\t\t\tctx.putImageData(imageData, 0, 0);

\t\t\t\t\toffCanvas.toTempFilePath({
\t\t\t\t\t\tsuccess: (result) => {
\t\t\t\t\t\t\tself.$set(self.videoThumbnailCache, itemId, result.tempFilePath);
\t\t\t\t\t\t},
\t\t\t\t\t\tfail: () => {}
\t\t\t\t\t});
\t\t\t\t\tdecoder.stop();
\t\t\t\t\tdecoder.remove();
\t\t\t\t});

\t\t\t\tdecoder.on('error', () => {
\t\t\t\t\tdecoder.remove();
\t\t\t\t});
\t\t\t} catch (e) {}
\t\t\t// #endif
\t\t},`;

if (content.includes(badCap)) {
    content = content.replace(badCap, '');
    console.log('Removed bad captureVideoFrame');
}

// Fix calculateNavBarHeight indentation (4 tabs -> 3 tabs)
content = content.replace(/\t\t\t\tcalculateNavBarHeight/g, '\t\t\tcalculateNavBarHeight');
// Fix the line after it too
content = content.replace(/\t\t\t\t\tconst systemInfo = uni.getSystemInfoSync/g, '\t\t\t\tconst systemInfo = uni.getSystemInfoSync');
content = content.replace(/\t\t\t\t\tthis.statusBarHeight/g, '\t\t\t\tthis.statusBarHeight');
content = content.replace(/\t\t\t\t\tlet menuButtonInfo/g, '\t\t\t\tlet menuButtonInfo');
content = content.replace(/\t\t\t\t\tif \(uni.getMenuButtonBoundingClientRect\)/g, '\t\t\t\tif (uni.getMenuButtonBoundingClientRect)');
content = content.replace(/\t\t\t\t\t\tmenuButtonInfo = uni.getMenuButtonBoundingClientRect/g, '\t\t\t\t\tmenuButtonInfo = uni.getMenuButtonBoundingClientRect');
content = content.replace(/\t\t\t\t\t\tthis.rightSafeArea/g, '\t\t\t\t\tthis.rightSafeArea');
content = content.replace(/\t\t\t\t\tthis.navBarHeight/g, '\t\t\t\tthis.navBarHeight');
content = content.replace(/\t\t\t\t\tthis.statusBarHeight \+ \(menuButtonInfo/g, '\t\t\t\tthis.statusBarHeight + (menuButtonInfo');
content = content.replace(/\t\t\t\t},[\n\r]+\t\t\t},[\n\r]+\t\t};/g, '\t\t\t},\n\t\t},\n\t};');

// Insert correct captureVideoFrame before calculateNavBarHeight
const correctCap = `
\t\t\tcaptureVideoFrame(item) {
\t\t\t\tif (this.videoThumbnailCache[item.id]) return;
\t\t\t\tconst videoUrl = this.getProductVideoUrl(item.productImage);
\t\t\t\tif (!videoUrl) return;

\t\t\t\t// #ifdef MP-WEIXIN
\t\t\t\ttry {
\t\t\t\t\tconst decoder = wx.createVideoDecoder();
\t\t\t\t\tconst itemId = item.id;
\t\t\t\t\tconst self = this;

\t\t\t\t\tdecoder.start({ source: videoUrl, mode: 0 });

\t\t\t\t\tdecoder.on('start', () => {
\t\t\t\t\t\tdecoder.getFrameData({ time: 1500 });
\t\t\t\t\t});

\t\t\t\t\tdecoder.on('frame', (res) => {
\t\t\t\t\t\tconst offCanvas = wx.createOffscreenCanvas({
\t\t\t\t\t\t\ttype: '2d',
\t\t\t\t\t\t\twidth: res.width,
\t\t\t\t\t\t\theight: res.height
\t\t\t\t\t\t});
\t\t\t\t\t\tconst ctx = offCanvas.getContext('2d');
\t\t\t\t\t\tconst imageData = ctx.createImageData(res.width, res.height);
\t\t\t\t\t\tconst frameData = new Uint8ClampedArray(res.data);
\t\t\t\t\t\timageData.data.set(frameData);
\t\t\t\t\t\tctx.putImageData(imageData, 0, 0);

\t\t\t\t\t\toffCanvas.toTempFilePath({
\t\t\t\t\t\t\tsuccess: (result) => {
\t\t\t\t\t\t\t\tself.$set(self.videoThumbnailCache, itemId, result.tempFilePath);
\t\t\t\t\t\t\t},
\t\t\t\t\t\t\tfail: () => {}
\t\t\t\t\t\t});
\t\t\t\t\t\tdecoder.stop();
\t\t\t\t\t\tdecoder.remove();
\t\t\t\t\t});

\t\t\t\t\tdecoder.on('error', () => {
\t\t\t\t\t\tdecoder.remove();
\t\t\t\t\t});
\t\t\t\t} catch (e) {}
\t\t\t\t// #endif
\t\t\t},`;

const beforeStr = '\t\t\tcalculateNavBarHeight()';
if (content.includes(beforeStr)) {
    content = content.replace(beforeStr, correctCap + '\n' + beforeStr);
    console.log('Inserted correct captureVideoFrame');
}

fs.writeFileSync('pages/ShoppingCart/ShoppingCart.vue', content);
console.log('Done');
