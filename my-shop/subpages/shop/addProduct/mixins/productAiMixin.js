/**
 * AI 识别相关逻辑
 * 依赖：this.product, this.getMediaUrl (来自 productMediaMixin)
 */

export default {
    data() { return {recognitionSettings:{barcodeEnabled:false,productCodeEnabled:false}, recognitionBusy:false}; },
    onShow() { this.loadRecognitionSettings(); },
    onUnload() { this._recognitionDisposed = true; this._recognitionSettingsSequence = (this._recognitionSettingsSequence || 0) + 1; },
	methods: {

        async loadRecognitionSettings() {
            const sequence = this._recognitionSettingsSequence = (this._recognitionSettingsSequence || 0) + 1;
            const account = String(uni.getStorageSync('id') || '');
            this.recognitionSettings = {barcodeEnabled:false, productCodeEnabled:false};
            try {
                const r = await this.$get('/user/settings/ai', {}, {showLoading:false, showError:false});
                if (this._recognitionDisposed || sequence !== this._recognitionSettingsSequence || account !== String(uni.getStorageSync('id') || '')) return;
                if (!r || r.code !== 200 || !r.data) throw new Error('识别设置读取失败');
                this.recognitionSettings = {barcodeEnabled:r.data.barcodeEnabled === true, productCodeEnabled:r.data.productCodeEnabled === true};
            } catch (error) {
                if (sequence === this._recognitionSettingsSequence) this.recognitionSettings = {barcodeEnabled:false, productCodeEnabled:false};
            }
        },
        recognizeBarcodeFromText() { return this.recognizeTextCode('barcode'); },
        recognizeProductCodeFromText() { return this.recognizeTextCode('productCode'); },
        async recognizeTextCode(kind) {
            const enabled = kind === 'barcode' ? this.recognitionSettings.barcodeEnabled : this.recognitionSettings.productCodeEnabled;
            if (!enabled || this.recognitionBusy) return;
            const text = this.product.description || '';
            if (!text.trim()) { this.$u.toast('请先输入商品描述'); return; }
            const account = String(uni.getStorageSync('id') || '');
            const product = this.product;
            this.recognitionBusy = true;
            try {
                const r = await this.$post('/user/recognition/text', {kind, text}, {showLoading:false, showError:false});
                if (this._recognitionDisposed || account !== String(uni.getStorageSync('id') || '') || product !== this.product) return;
                if (text !== this.product.description) { this.$u.toast('文案已变化，请重新识别'); return; }
                if (!r || r.code !== 200) throw new Error(r && r.message || '识别失败，请重试');
                const value = r.data && r.data.value;
                if (value) { this.product[kind] = value; this.$u.toast('识别成功'); }
                else this.$u.toast('未识别到' + (kind === 'barcode' ? '条形码' : '货号'));
            } catch (error) {
                if (!this._recognitionDisposed && account === String(uni.getStorageSync('id') || '')) this.$u.toast(error.message || '识别失败，请重试');
            } finally { this.recognitionBusy = false; }
        },
		// 条形码 AI 识别开关切换
		handleBarcodeAiToggle(checked) {
			if (checked) {
				this.recognizeBarcode();
			}
		},

		// 货号 AI 识别开关切换
		handleProductCodeAiToggle(checked) {
			if (checked) {
				this.recognizeProductCode();
			}
		},

		// 识别条形码（从商品图片中）
		async recognizeBarcode() {
			if (!this.product.imageList || this.product.imageList.length === 0) {
				uni.showToast({
					title: '请先上传商品图片',
					icon: 'none'
				});
				this.product.barcodeAiEnabled = false;
				return;
			}

			uni.showLoading({
				title: '识别中...',
				mask: true
			});

			try {
				const res = await this.$post('/ai/recognize/barcode', {
					imageUrl: this.getMediaUrl(this.product.imageList[0])
				});

				if (res.success && res.data && res.data.barcode) {
					this.product.barcode = res.data.barcode;
					uni.showToast({
						title: '识别成功',
						icon: 'success'
					});
				} else {
					uni.showToast({
						title: '未识别到条形码',
						icon: 'none'
					});
					this.product.barcodeAiEnabled = false;
				}
			} catch (error) {
				uni.showToast({
					title: '识别失败',
					icon: 'none'
				});
				this.product.barcodeAiEnabled = false;
			} finally {
				uni.hideLoading();
			}
		},

		// 识别货号（从商品图片中 OCR）
		async recognizeProductCode() {
			if (!this.product.imageList || this.product.imageList.length === 0) {
				uni.showToast({
					title: '请先上传商品图片',
					icon: 'none'
				});
				this.product.productCodeAiEnabled = false;
				return;
			}

			uni.showLoading({
				title: '识别中...',
				mask: true
			});

			try {
				const res = await this.$post('/ai/recognize/product-code', {
					imageUrl: this.getMediaUrl(this.product.imageList[0])
				});

				if (res.success && res.data && res.data.productCode) {
					this.product.productCode = res.data.productCode;
					uni.showToast({
						title: '识别成功',
						icon: 'success'
					});
				} else {
					uni.showToast({
						title: '未识别到货号',
						icon: 'none'
					});
					this.product.productCodeAiEnabled = false;
				}
			} catch (error) {
				uni.showToast({
					title: '识别失败',
					icon: 'none'
				});
				this.product.productCodeAiEnabled = false;
			} finally {
				uni.hideLoading();
			}
		}
	}
};
