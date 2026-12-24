const fs = require('fs');
let content = fs.readFileSync('pages/ShoppingCart/ShoppingCart.vue', 'utf8');

// 1. Update getProductDisplayImage - add videoThumbnailCache check back
const oldGPDI = '\t\tgetProductDisplayImage(item) {\n\t\t\tif (this.videoImageFallback[item.id]) {\n\t\t\t\treturn this.getVideoPlaceholder();\n\t\t\t}\n\t\t\treturn this.getProductImage(item.productImage);\n\t\t},';
const newGPDI = '\t\tgetProductDisplayImage(item) {\n\t\t\tif (this.videoThumbnailCache[item.id]) {\n\t\t\t\treturn this.videoThumbnailCache[item.id];\n\t\t\t}\n\t\t\tif (this.videoImageFallback[item.id]) {\n\t\t\t\treturn this.getVideoPlaceholder();\n\t\t\t}\n\t\t\treturn this.getProductImage(item.productImage);\n\t\t},';
console.log('GPDI:', content.includes(oldGPDI));
content = content.replace(oldGPDI, newGPDI);

// 2. Update handleImageError - add captureVideoFrame call
const oldHIE = '\t\thandleImageError(item) {\n\t\t\tif (this.isProductVideo(item.productImage)) {\n\t\t\t\tthis.$set(this.videoImageFallback, item.id, true);\n\t\t\t}\n\t\t},';
const newHIE = '\t\thandleImageError(item) {\n\t\t\tif (this.isProductVideo(item.productImage)) {\n\t\t\t\tthis.$set(this.videoImageFallback, item.id, true);\n\t\t\t\tthis.captureVideoFrame(item);\n\t\t\t}\n\t\t},';
console.log('HIE:', content.includes(oldHIE));
content = content.replace(oldHIE, newHIE);

// 3. Replace captureVideoFrame with wx.createVideoDecoder version
const oldCapIdx = content.indexOf('\t\tcaptureVideoFrame(item)');
const oldOnCapIdx = content.indexOf('\t\tonCaptureFrame()');
const oldOnErrIdx = content.indexOf('\t\tonCaptureError()');

// Find the end of captureVideoFrame method
let capEndIdx = content.indexOf('\t\t},\n', oldCapIdx + 50);
// Find the end of onCaptureFrame method
let onCapEndIdx = oldOnCapIdx > 0 ? content.indexOf('\t\t},\n', oldOnCapIdx + 50) : -1;
// Find the end of onCaptureError method
let onErrEndIdx = oldOnErrIdx > 0 ? content.indexOf('\t\t},\n', oldOnErrIdx + 50) : -1;

// Remove all three old methods (captureVideoFrame, onCaptureFrame, onCaptureError)
let startRemove = oldCapIdx;
let endRemove = Math.max(capEndIdx, onCapEndIdx, onErrEndIdx);
if (endRemove > startRemove) {
    // Find the next method after the last one
    let nextIdx = content.indexOf('\n\t\t', endRemove + 5);
    if (nextIdx < 0) nextIdx = content.indexOf('\n\t},', endRemove + 5);
    endRemove = nextIdx > 0 ? nextIdx : endRemove + 1;

    const newCapture = `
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

    content = content.substring(0, startRemove) + newCapture + content.substring(endRemove);
    console.log('Methods replaced');
}

// 4. Remove unused data properties
const oldData = '\t\t\t\tvideoThumbnailCache: {},\n\t\t\t\tpendingThumbnails: {},\n\t\t\t\tcapturingVideoId: null,\n\t\t\t\tcapturingVideoUrl: \'\',\n\t\t\t\tcapturingItem: null';
const newData = '\t\t\t\tvideoThumbnailCache: {}';
content = content.replace(oldData, newData);
console.log('Data cleaned:', content.includes(newData));

fs.writeFileSync('pages/ShoppingCart/ShoppingCart.vue', content);
console.log('Done');
