/**
 * 发布提交相关逻辑：校验、参数组装、提交
 * 依赖：this.product, this.id, this.transferId, this.fromPage, this.checkStorageQuota (来自 productMediaMixin)
 */
import {
	hasProductPublishContent,
	getProductDescriptionForSubmit,
	stripImageOnlyDescriptionPlaceholder,
	normalizeStockToDefault,
	normalizeDocIdsForSubmit,
	IMAGE_ONLY_DESCRIPTION_PLACEHOLDER
} from '../helpers/submitHelpers.js';
import { isSuccessfulApiResponse } from '@/utils/productAction.js';
import { resolveDownSchedule, resolvePublicSchedule, normalizeProductVisibility } from '@/utils/productBatchOptions.js';
import { promptStorageFull } from '@/utils/storageQuotaPrompt.js';

const SHOP_PENDING_PUBLISHED_PRODUCT_KEY = '__shop_pending_published_product__';

function getCurrentOwnerId() {
	try {
		const directId = uni.getStorageSync('id') || uni.getStorageSync('userId');
		if (directId !== undefined && directId !== null && String(directId).trim() !== '') {
			return String(directId);
		}
		const userInfo = uni.getStorageSync('userInfo');
		const userId = userInfo && (userInfo.userId || userInfo.id);
		return userId !== undefined && userId !== null && String(userId).trim() !== ''
			? String(userId)
			: '';
	} catch (e) {
		return '';
	}
}

function getCreatedProductId(result) {
	if (!result || typeof result !== 'object') return null;
	const payload = result.data;
	const candidates = [
		result.productId,
		result.id,
		payload && typeof payload === 'object' ? payload.productId : null,
		payload && typeof payload === 'object' ? payload.id : null,
		payload && typeof payload === 'object' ? payload.product_id : null,
		typeof payload === 'object' ? null : payload
	];
	const productId = candidates.find(
		value => value !== undefined && value !== null && String(value).trim() !== ''
	);
	return productId === undefined ? null : productId;
}

function getPublishedLocalMediaPaths(vm) {
	try {
		const uploader = vm && vm.$refs && vm.$refs.mainMediaUploader;
		const files = uploader && typeof uploader.getFiles === 'function' ? uploader.getFiles() : [];
		return (Array.isArray(files) ? files : [])
			.map(file => file && (file.localPath || file.tempFilePath || ''))
			.filter(path => typeof path === 'string' && path.trim())
			.slice(0, 30);
	} catch (e) {
		return [];
	}
}

// 商品变更标记：发布/编辑成功后无条件写一份，供首页动态、商品列表、店铺页在 onShow 消费。
// 以前只在「店铺首页发布」（fromPage === 'shopHome'）时才写，从首页一键发布时首页完全收不到信号，
// 切「我的」tab 仍命中 60s 内的旧列表缓存，表现为"刚发布的商品在动态里看不到，只有进店铺才有"。
function recordShopProductChange(type, productId) {
	const payload = {
		type,
		productId,
		ownerId: getCurrentOwnerId(),
		updatedAt: Date.now(),
	};
	try {
		uni.setStorageSync('__shop_product_change__', payload);
	} catch (e) {
		// 存储失败不影响发布流程，首页下次进入会走正常请求
	}
	try {
		uni.$emit('SHOP_PRODUCT_CHANGED', payload);
	} catch (e) { /* 无监听方时忽略 */ }
}

function getPublishedProductSnapshot(vm, productId) {
	try {
		const source = vm && vm.product;
		if (!source || typeof source !== 'object' || productId === null || productId === undefined) return null;
		const snapshot = JSON.parse(JSON.stringify(source));
		const now = Date.now();
		return {
			...snapshot,
			id: productId,
			productId,
			status: snapshot.status == null ? 1 : snapshot.status,
			createTime: snapshot.createTime || now,
			publishTime: snapshot.publishTime || now,
			updateTime: snapshot.updateTime || now,
		};
	} catch (e) {
		return null;
	}
}

export default {
	data() {
		return {
			isSubmitting: false,
			initialDescriptions: null
		};
	},

	computed: {
		canPublishProduct() {
			return hasProductPublishContent(this.product) || this.hasSeparateDetailContent();
		},

		isPublishDisabled() {
			return this.isSubmitting || !this.canPublishProduct;
		}
	},

	methods: {
		hasProductPublishContent() {
			return hasProductPublishContent(this.product) || this.hasSeparateDetailContent();
		},

		getProductDescriptionForSubmit() {
			return getProductDescriptionForSubmit(this.product, this.initialDescriptions);
		},

		stripImageOnlyDescriptionPlaceholder(description) {
			return stripImageOnlyDescriptionPlaceholder(description);
		},

		hasPendingMediaUpload() {
			const uploaders = this.$refs ? [this.$refs.mainMediaUploader, this.$refs.detailUploader, this.$refs.separateDetailUploader] : [];
			return uploaders.some((uploader) => {
				if (!uploader) return false;
				if (uploader.isUploading) return true;
				const files = typeof uploader.getFiles === 'function' ? uploader.getFiles() : [];
				return Array.isArray(files) && files.some(file => file && file.pendingUpload);
			});
		},

		/**
		 * 本次提交是否包含图片/视频素材。
		 * 纯文案发布不写素材、不新增云空间占用，因此无需做配额校验；
		 * 带素材时仍保留原有的配额拦截，行为不变。
		 */
		hasMediaForSubmit() {
			const product = this.product || {};
			const docIds = [
				...(product.imageDocIds || []),
				...(product.detailDocIds || []),
				...(product.separateDetailDocIds || [])
			];
			if (docIds.length > 0) return true;

			const lists = [
				...(product.imageList || []),
				...(product.detailList || []),
				...(product.separateDetailList || [])
			];
			return lists.length > 0;
		},

		returnProductToMerchantBill(productId) {
			const pid = productId != null ? productId : this.id;
			if (pid == null) {
				uni.navigateBack();
				return;
			}
			const snapshot = getPublishedProductSnapshot(this, pid) || { id: pid, productId: pid };
			try {
				uni.setStorageSync('merchant_bill_new_product', snapshot);
			} catch (e) { /* ignore */ }
			uni.$emit('selectProduct', snapshot);
			uni.showToast({ title: '已加入开单', icon: 'success' });
			setTimeout(() => {
				uni.navigateBack();
			}, 400);
		},

		submit() {
			if (this.isSubmitting) {
				return;
			}

			if (!this.hasProductPublishContent()) {
				uni.showToast({
					title: '请上传商品图片或填写商品描述',
					icon: 'none',
					duration: 2000
				});
				return;
			}

			this.performSubmit();
		},

		/**
		 * 执行发布
		 * @param {Function} [onPublished] 发布成功后的回调（用于“发布并分享”场景），
		 *        不传则沿用默认行为：提示成功并返回上一页
		 */
		async performSubmit(onPublished) {
            if (normalizeProductVisibility(this.product.viewer) === '2' && !(this.product.viewerUserIds || []).length) { uni.showToast({title:'请先选择可查看商品的用户',icon:'none'}); return; }
			if (this.hasPendingMediaUpload()) {
				uni.showToast({
					title: '图片/视频正在上传，请稍后发布',
					icon: 'none'
				});
				return;
			}

			try {
				const vipRelease = this.$refs && this.$refs.vip_release;
				if (vipRelease && typeof vipRelease.getconfig === 'function') {
					const vipOk = await vipRelease.getconfig();
					if (!vipOk) return;
				}

				// 纯文案商品不新增云空间占用（素材在上传时就已记账并校验过），
				// 不应因云空间超额而拦截文字商品发布；带图/视频仍走配额校验。
				if (this.hasMediaForSubmit() && typeof this.checkStorageQuota === 'function') {
					const quotaOk = await this.checkStorageQuota();
					if (!quotaOk) return;
				}
			} catch (error) {
				console.error('[商品发布] 发布前检查失败', error);
				uni.showToast({
					title: (error && error.message) || '网络异常，请稍后重试',
					icon: 'none'
				});
				return;
			}

			this.isSubmitting = true;

			// 单独详情图片继续独立保存；文案在组装参数时按编辑改动选择，保留两个输入框的值。
			if (this.hasSeparateDetailContent()) {
				this.product.detailDocIds = [...(this.product.separateDetailDocIds || [])];
				this.product.detailList = [...(this.product.separateDetailList || [])];
				// 新建发布沿用原有处理，供发布后的本地商品快照和分享使用。
				if (!this.initialDescriptions) {
					const separateDesc = this.product.separateDetailDescription == null
						? '' : String(this.product.separateDetailDescription).trim();
					const hasSeparateMedia = this.product.detailDocIds.length > 0 || this.product.detailList.length > 0;
					this.product.description = separateDesc || (hasSeparateMedia ? IMAGE_ONLY_DESCRIPTION_PLACEHOLDER : '');
				}
			} else {
				if ((!this.product.detailDocIds || this.product.detailDocIds.length === 0) &&
					this.product.imageDocIds && this.product.imageDocIds.length > 0) {
					this.product.detailDocIds = [...this.product.imageDocIds];
				}
				if ((!this.product.detailList || this.product.detailList.length === 0) &&
					this.product.imageList && this.product.imageList.length > 0) {
					this.product.detailList = [...this.product.imageList];
				}
			}

			try {
				const normalizedSalePrice =
					this.product &&
						this.product.price &&
						(this.product.price.price === null ||
							this.product.price.price === undefined ||
							String(this.product.price.price).trim() === "") ?
						0 :
						this.product.price.price;

				const submitImageDocIds = normalizeDocIdsForSubmit(this.product.imageDocIds);
				const submitDetailDocIds = normalizeDocIdsForSubmit(this.product.detailDocIds);

				let params = {
					imageDocIds: submitImageDocIds,
					detailDocIds: submitDetailDocIds,
					mainImageDocId: Number(this.product.mainImageDocId) || null,
					description: this.getProductDescriptionForSubmit(),
					viewer: normalizeProductVisibility(this.product.viewer),
                    viewerUserIds: this.product.viewer === '2' ? this.product.viewerUserIds : [],
                    updatePublicSchedule: this.publicScheduleChanged,
                    publicAt: this.publicScheduleChanged && this.publicScheduleEnabled && this.product.viewer !== '0' ? resolvePublicSchedule(true, this.publicAt) : null,
					updateUnpublishSchedule: this.scheduleChanged === true,
					unpublishAt: this.scheduleChanged ? resolveDownSchedule(this.scheduleOptions.scheduleOption, this.scheduleOptions.customTime) : null,
					categoryList: this.product.categoryList,
					sourceList: this.product.sourceList,
					// 来源存储字段（数组结构，存储用户的 id 和 nickname）
					sourceUserId: JSON.stringify(this.product.sourceUserId),
					barcode: this.product.barcode,
					productCode: this.product.productCode,
                    searchCode: this.product.searchCode || null,
					name: this.product.name,
					deliveryMethod: this.product.deliveryMethod,
					fixedPrice: this.product.fixedPrice,
					deliveryTemplateId: this.product.deliveryTemplateId ? Number(this.product.deliveryTemplateId) : null,

					price: {
						price: normalizedSalePrice,
						type: this.product.price.type,
						users: this.product.price.users || []
					},
					price1: {
						price: this.product.price1.price,
						type: this.product.price1.type,
						users: this.product.price1.users || []
					},
					price2: {
						price: this.product.price2.price,
						type: this.product.price2.type,
						users: this.product.price2.users || []
					},
					price3: {
						price: this.product.price3.price,
						type: this.product.price3.type,
						users: this.product.price3.users || []
					},
					price4: {
						price: this.product.price4.price,
						type: this.product.price4.type,
						users: this.product.price4.users || []
					},

					hideDescPrice: this.product.hideDescPrice,
					autoFillPrice: this.product.autoFillPrice,
					hideContact: this.product.hideContact,
					priceMarkupType: this.product.priceMarkupType,
					priceMarkupFixed: this.product.priceMarkupFixed,
					priceMarkupRatio: this.product.priceMarkupRatio,
					inventory: normalizeStockToDefault(this.product.remark.inventory),
					weight: this.product.remark.weight,

					remark: {
						remark: this.product.remark.remark,
						type: this.product.remark.type,
						users: this.product.remark.users || []
					},

					specList: this.product.specList.map(spec => ({
						...spec,
						children: spec.children.filter(child => child.isChecked)
					})).filter(spec => spec.children.length > 0),
					specDetailList: this.product.specDetailList,
				};

				params.specDetailList = params.specDetailList.map(item => ({
					...item,
					stock: normalizeStockToDefault(item && item.stock),
				}));

				if (this.id) {
					const result = await this.$post(
						`/product/update/${this.id}`,
						params, {
						showLoading: false
					}
					);
					if (isSuccessfulApiResponse(result)) {
						// 保存成功后对齐显示与分享内容，并以已保存文案作为下一次编辑的基线。
						const savedDescription = this.stripImageOnlyDescriptionPlaceholder(params.description);
						this.product.description = savedDescription;
						this.product.separateDetailDescription = savedDescription;
						this.initialDescriptions = {
							description: savedDescription,
							separateDetailDescription: savedDescription
						};
						uni.showToast({
							title: result.message || "修改成功",
							icon: "success",
						});
						// - 通知定位弹窗等监听方：编辑成功，按商品 id 静默刷新卡片内容
						uni.$emit('SHOP_PRODUCT_CHANGED', { type: 'edit', productId: this.id });
						if (this.fromPage === 'shopHome') {
							uni.setStorageSync('__shop_product_change__', {
								type: 'edit',
								productId: this.id,
								updatedAt: Date.now()
							});
						}
						if (this.fromPage === 'merchantBill') {
							this.returnProductToMerchantBill(this.id);
							this.isSubmitting = false;
							return;
						}
						// 通知定位弹窗等监听方：编辑成功，按商品 id 静默刷新卡片内容；
						// 同时落一份变更标记，回首页时让动态列表缓存失效（编辑会刷新 updateTime，顺序也会变）
						recordShopProductChange('edit', this.id);
						if (typeof onPublished === 'function') {
							onPublished(result);
							this.isSubmitting = false;
							return;
						}
						setTimeout(() => {
							uni.navigateBack();
						}, 1500);
					} else {
						uni.showToast({
							title: result.message || "修改失败",
							icon: "none",
						});
						this.isSubmitting = false;
					}
				} else {
					const result = await this.$post(
						"/product/add",
						params, {
						showLoading: false,
						resolveOnBusinessError: true
					}
					);
					if (isSuccessfulApiResponse(result)) {
						uni.showToast({
							title: result.message || "添加成功",
							icon: "success",
						});
						const productId = getCreatedProductId(result);
						const mediaPaths = getPublishedLocalMediaPaths(this);
						// App 相册的预选标记独立于商品 ID保存；即使接口返回体暂时没有 ID，
						// 下一次打开 Android/iOS 相册仍能标记本次发布的媒体。
						uni.removeStorageSync('__album_last_publish_media_marker__');
						if (mediaPaths.length) {
							uni.setStorageSync('__album_last_publish_media_marker__', {
								mediaPaths,
								publishedAt: Date.now()
							});
						}
						// 店铺页不再使用“上次发布”视觉标记；升级后也清理旧记录。
						uni.removeStorageSync('__album_last_publish_marker__');
						if (productId != null) {
							// 列表接口存在短暂缓存时，用于重新进入店铺后补拉本商品。
							// 该记录不参与任何店铺页标记或变暗效果。
							uni.setStorageSync(SHOP_PENDING_PUBLISHED_PRODUCT_KEY, {
								productId,
								ownerId: getCurrentOwnerId(),
								product: getPublishedProductSnapshot(this, productId),
								publishedAt: Date.now(),
							});
						}
						if (this.fromPage === 'shopHome') {
							uni.setStorageSync('__shop_product_change__', {
								type: 'add',
								productId,
								updatedAt: Date.now()
							});
						}
						if (this.fromPage === 'merchantBill') {
							this.returnProductToMerchantBill(productId != null ? productId : this.id);
							this.isSubmitting = false;
							return;
						}
						// 无论从哪个入口发布（首页一键发布 / 店铺首页发布），都要留变更标记：
						// 首页据此清缓存并重拉，保证"发布完切到我的能立刻看到"
						recordShopProductChange('add', productId);
						if (typeof onPublished === 'function') {
							// “发布并分享”：把新商品 ID 回填，供分享逻辑使用
							if (productId != null) {
								this.id = productId;
								this.product.id = productId;
								this.product.productId = productId;
							}
							onPublished(result);
							this.isSubmitting = false;
							return;
						}
						setTimeout(() => {
							uni.navigateBack();
						}, 1500);
					} else if (result.code === 7030) {
						// 云空间已满：统一弹 VIP 弹窗（扩容 / 先清理），不再各写一份 showModal
						this.isSubmitting = false;
						promptStorageFull(this, {
							content: '云空间余量不足，升级VIP或购买扩容包后可继续发布'
						});
					} else {
						uni.showToast({
							title: result.message || "添加失败",
							icon: "none",
						});
						this.isSubmitting = false;
					}
				}
			} catch (error) {
				uni.showToast({
					title: (error && error.message) || "发布失败",
					icon: "none",
				});
				this.isSubmitting = false;
			}
		}
	}
};
