<template>
	<view class="page">
		<view class="page-head">
			<view class="head-tip">
				已选择
				<text class="head-count">{{ productIds.length }}款</text>
				商品，可进行批量编辑操作
			</view>
			<!-- 需求 50.1-9：超过单次上限时明确提示，不再静默截断 -->
			<view class="head-warn" v-if="overBatchLimit">
				单次批量操作最多支持 {{ maxBatchIds }} 个商品，当前已勾选 {{ productIds.length }} 个，请减少勾选后再操作
			</view>
			<scroll-view v-if="selectedProducts.length" scroll-x class="head-strip" :show-scrollbar="false">
				<view class="strip-thumbs">
					<view v-for="(p, index) in selectedProducts" :key="index" class="strip-thumb">
						<image v-if="p.cover" :src="p.cover" mode="aspectFill" lazy-load />
						<view v-else class="strip-noimg">
							<u-icon name="photo" color="#c0c4cc" size="22"></u-icon>
						</view>
					</view>
				</view>
			</scroll-view>
		</view>

		<view class="group-title">基本操作</view>
		<u-cell-group>
			<u-cell-item title="批量修改商品分类" @click="betchEditCategory"></u-cell-item>
			<u-cell-item title="批量删除商品" @click="batchDeleteProduct"></u-cell-item>
		</u-cell-group>

		<view class="group-title">价格与文案</view>
		<u-cell-group>
			<u-cell-item title="批量修改价格" @click="handleBatchPrice"></u-cell-item>
			<u-cell-item title="批量修改文案" @click="handleBatchText"></u-cell-item>
			<u-cell-item title="批量生成货号" @click="handleBatchGenerateCode"></u-cell-item>
		</u-cell-group>

		<view class="group-title">商品状态</view>
		<u-cell-group>
			<picker :range="viewerOptions" @change="batchVisibility">
				<u-cell-item title="批量可见性（谁可以看）" :value="viewerLabel"></u-cell-item>
			</picker>
			<u-cell-item title="批量上架" @click="handleBatchPublish"></u-cell-item>
			<u-cell-item title="批量下架" @click="batchPutOff"></u-cell-item>
			<u-cell-item title="定时上架/下架" @click="handleBatchSchedule"></u-cell-item>
		</u-cell-group>

		<view class="group-title">任务</view>
		<u-cell-group>
			<u-cell-item title="定时任务列表" value="查看/取消" @click="gotoScheduleList"></u-cell-item>
		</u-cell-group>

		<SelectCategoryDialog ref="selectCategoryDialog" :dataList="dataList"></SelectCategoryDialog>
		<EditPriceMarkupDialog ref="editPriceMarkupDialog"></EditPriceMarkupDialog>
		<BatchPriceDialog ref="batchPriceDialog"></BatchPriceDialog>
		<BatchTextDialog ref="batchTextDialog"></BatchTextDialog>
		<BatchScheduleDialog ref="batchScheduleDialog"></BatchScheduleDialog>
		<BatchResultPopup ref="batchResultPopup"></BatchResultPopup>
	</view>
</template>


<script>
	import SelectCategoryDialog from '@/subpages/productBatch/components/SelectCategoryDialog/SelectCategoryDialog.vue';
	import EditPriceMarkupDialog from '@/subpages/productBatch/components/EditPriceMarkupDialog/EditPriceMarkupDialog.vue';
	import BatchPriceDialog from '@/subpages/productBatch/components/BatchPriceDialog/BatchPriceDialog.vue';
	import BatchTextDialog from '@/subpages/productBatch/components/BatchTextDialog/BatchTextDialog.vue';
	import BatchScheduleDialog from '@/subpages/productBatch/components/BatchScheduleDialog/BatchScheduleDialog.vue';
	import BatchResultPopup from '@/subpages/productBatch/components/BatchResultPopup/BatchResultPopup.vue';
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		parseSpec
	} from '@/utils/validate.js';
	import {
		getListThumbUrl
	} from '@/utils/imageUrl.js';

	// 批量操作单次数量上限（与后端一致）
	const MAX_BATCH_IDS = 500;
	// 选图交接的本地缓存 key（由商品多选页 batchProduct 写入）
	const SELECTION_CACHE_KEY = '__productBatchSelection__';

	export default {
		components: {
			SelectCategoryDialog,
			EditPriceMarkupDialog,
			BatchPriceDialog,
			BatchTextDialog,
			BatchScheduleDialog,
			BatchResultPopup
		},
		data() {
			return {
				productIds: [],
				userId: null,
				dataList: [],
				categoryList: [], // 存储已选择的分类
				viewerOptions: ['所有人可见', '仅自己可见'],
				viewerLabel: '',
				selectedProducts: [] // 已选商品封面缩略（用于多图展示）
			};
		},
		async onLoad(options) {
			this.productIds = (options.ids || '').split(",").filter(Boolean);
			this.userId = options.userId || null;
			this.loadSelectedProductsFromCache();
			await this.infoData();
		},
		computed: {
			// 需求 50.1-9：勾选数超过单次批量上限
			overBatchLimit() {
				return this.productIds.length > MAX_BATCH_IDS;
			},
			maxBatchIds() {
				return MAX_BATCH_IDS;
			}
		},
		methods: {
			async handleBatchGenerateCode() {
				if (!this.ensureBatchReady()) return;
				const productIds = this.idsForRequest();
				if (!(await this.confirmBatch('生成货号', `为 ${productIds.length} 个商品生成唯一货号，将覆盖原有货号，是否继续？`))) return;
				const response = await this.requestBatch('/product/batch/code', { productIds }, '生成货号中');
				if (!response || response.code !== 200) { uni.showToast({title: response && response.message || '生成失败', icon:'none'}); return; }
				await this.showBatchResult('生成货号', response.data);
			},
			// ==================== 通用工具 ====================
			normalizeProductIds(productIds) {
				return (Array.isArray(productIds) ? productIds : [productIds])
					.filter(id => id !== undefined && id !== null && String(id))
					.map(id => String(id))
					.filter((id, index, list) => list.indexOf(id) === index);
			},
			// 批量操作请求使用的商品ID。
			// 需求 50.1-9：这里不再做 slice(0, MAX_BATCH_IDS) 静默截断——超限由
			// ensureBatchReady() 明确提示并阻止提交，后端 /product/batch/* 的可读 400
			// 「批量操作商品数量超过上限，最多支持500个商品」作为最后一道兜底。
			idsForRequest() {
				return this.productIds.slice();
			},
			ensureHasProducts() {
				if (!this.productIds.length) {
					uni.showToast({
						title: '请先选择商品',
						icon: 'none'
					});
					return false;
				}
				return true;
			},
			// 发请求前的闸门：有商品 + 未超过单次上限。
			// 超过上限时用弹窗明确告知「最多 N 个，已勾选 X 个」并阻止提交。
			ensureBatchReady() {
				if (!this.ensureHasProducts()) return false;
				if (this.overBatchLimit) {
					uni.showModal({
						title: '商品数量超出上限',
						content: `单次批量操作最多支持 ${MAX_BATCH_IDS} 个商品，当前已勾选 ${this.productIds.length} 个，请减少勾选后再试。`,
						showCancel: false,
						confirmText: '知道了'
					});
					return false;
				}
				return true;
			},
			confirmBatch(title, content) {
				return new Promise((resolve) => {
					uni.showModal({
						title,
						content,
						success: (res) => resolve(!!res.confirm)
					});
				});
			},
			// 统一发起批量请求：业务失败(HTTP 2xx 但 code!=200)不弹 toast，交回页面展示
			requestBatch(url, body, loadingText) {
				uni.showLoading({
					title: loadingText || '处理中...',
					mask: true
				});
				return this.$post(url, body, {
					showLoading: false,
					showError: false,
					resolveOnBusinessError: true,
					timeout: 30000
				}).then((response) => {
					uni.hideLoading();
					return response;
				}).catch((error) => {
					uni.hideLoading();
					console.error('[批量操作] 请求失败:', error);
					uni.showToast({
						title: (error && error.message) || '网络错误，请重试',
						icon: 'none',
						duration: 3000
					});
					return null;
				});
			},
			// 统一结果弹层（展示 totalCount/successCount/failedCount + failReasons 每行 productId+reason）
			showBatchResult(title, data) {
				const result = data || {};
				return this.$refs.batchResultPopup.show({
					title: title || '批量操作',
					totalCount: result.totalCount || 0,
					successCount: result.successCount || 0,
					failedCount: result.failedCount || 0,
					successIds: result.successIds || [],
					failedIds: result.failedIds || [],
					failReasons: result.failReasons || []
				});
			},
			isApiSuccess(response) {
				return !!(response && (response.success || response.code === 200));
			},
			finishAndBack() {
				uni.$emit('product-list-refresh');
				setTimeout(() => {
					uni.navigateBack();
				}, 200);
			},
			recordDeletedProducts(productIds) {
				const deletedIds = this.normalizeProductIds(productIds);
				if (!deletedIds.length) return;

				const key = '__shop_product_change__';
				try {
					const pending = uni.getStorageSync(key);
					const sameUser = !pending || !pending.userId || !this.userId ||
						String(pending.userId) === String(this.userId);
					const pendingIds = pending && pending.type === 'delete' && sameUser
						? (Array.isArray(pending.productIds) ? pending.productIds : [pending.productId])
						: [];
					const mergedIds = this.normalizeProductIds(pendingIds.concat(deletedIds));
					const payload = {
						type: 'delete',
						productId: mergedIds[0],
						productIds: mergedIds,
						userId: this.userId || (sameUser && pending ? pending.userId : null),
						updatedAt: Date.now()
					};
					uni.setStorageSync(key, payload);
					uni.$emit('product-list-refresh', payload);
				} catch (error) {
					console.warn('[批量删除] 记录本地删除状态失败:', error);
					uni.$emit('product-list-refresh', {
						type: 'delete',
						productIds: deletedIds,
						userId: this.userId
					});
				}
			},

			// ==================== 已选商品封面（多图缩略条） ====================
			loadSelectedProductsFromCache() {
				try {
					const cache = uni.getStorageSync(SELECTION_CACHE_KEY);
					if (!cache || !Array.isArray(cache.items)) return;
					if (cache.userId && this.userId && String(cache.userId) !== String(this.userId)) return;
					const items = cache.items.slice(0, 60);
					this.selectedProducts = items.map((item) => ({
						id: item.id,
						name: item.name || '',
						cover: this.resolveCover(item)
					})).filter((item) => item.id !== undefined && item.id !== null);
				} catch (error) {
					console.warn('[批量管理] 读取已选商品缓存失败:', error);
				}
			},
			resolveCover(item) {
				const urls = parseSpec(item.imageList || item.images);
				if (!Array.isArray(urls) || !urls.length) return '';
				for (let i = 0; i < urls.length; i++) {
					const raw = urls[i];
					const url = raw && typeof raw === 'object' ? (raw.url || raw.fileUrl || '') : String(raw || '');
					if (!url) continue;
					const lower = url.toLowerCase();
					const isVideo = /\.(mp4|mov|m4v|avi|mkv|webm)(\?|#|$)/.test(lower) || lower.indexOf('/video/') !== -1;
					if (isVideo) continue;
					return getListThumbUrl(url, uploadUrl, 240);
				}
				return '';
			},

			// ==================== 分类数据 ====================
			async infoData(id) {
				try {
					console.log('[标签分类] 开始加载分类数据...');
					const data = await this.$get(`/product/category/level/2`, {}, {
						showLoading: false,
					});
					console.log('[标签分类] API响应:', data);

					// 统一响应格式处理：支持success和code两种格式
					if (data.success || data.code === 200) {
						this.dataList = data.data || [];
						console.log('[标签分类] 加载成功，数据量:', this.dataList.length);
					} else {
						console.warn('[标签分类] API返回失败:', data.message || data.msg);
						this.dataList = [];
					}
				} catch (error) {
					console.error('[标签分类] 加载失败:', error);
					this.dataList = [];
				}
			},

			// ==================== 1) 批量价格 ====================
			async handleBatchPrice() {
				if (!this.ensureBatchReady()) return;
				const payload = await this.$refs.batchPriceDialog.open();
				if (!payload) return;

				const ids = this.idsForRequest();
				const priceFieldLabelMap = {
					price: '售价',
					price1: '拿货价',
					price2: '批发价',
					price3: '打包价',
					price4: '代发价',
					all: '全部档位'
				};
				const scopeLabelMap = {
					main: '主档价格',
					spec: '规格(SKU)价格',
					all: '主档+规格'
				};
				const desc = payload.mode === 'set'
					? `设为指定价 ${payload.value} 元`
					: (payload.mode === 'ratio'
						? `${payload.direction === 'increase' ? '加' : '减'}比例 ${payload.value}%`
						: `${payload.direction === 'increase' ? '加' : '减'}金额 ${payload.value} 元`);

				const confirmed = await this.confirmBatch('确认批量改价',
					`将对 ${ids.length} 款商品的【${priceFieldLabelMap[payload.priceField] || payload.priceField}】按【${scopeLabelMap[payload.scope] || payload.scope}】执行“${desc}”，是否继续？`);
				if (!confirmed) return;

				const response = await this.requestBatch('/product/batch/price', Object.assign({}, payload, {
					productIds: ids
				}), '改价中...');
				if (!response) return;
				if (!this.isApiSuccess(response)) {
					uni.showToast({ title: response.message || '批量改价失败', icon: 'none' });
					return;
				}
				// 价格/文案等编辑型操作执行完后停留在当前页，可继续做其他批量操作
				await this.showBatchResult('批量价格', response.data);
				uni.$emit('product-list-refresh');
			},

			// ==================== 2) 批量文案 ====================
			async handleBatchText() {
				if (!this.ensureBatchReady()) return;
				const payload = await this.$refs.batchTextDialog.open();
				if (!payload) return;

				const ids = this.idsForRequest();
				const fieldLabelMap = {
					name: '名称',
					description: '描述',
					productCode: '货号',
					barcode: '条形码'
				};
				const confirmed = await this.confirmBatch('确认批量改文案',
					`将对 ${ids.length} 款商品的【${fieldLabelMap[payload.field] || payload.field}】执行文案操作，是否继续？`);
				if (!confirmed) return;

				const response = await this.requestBatch('/product/batch/text', Object.assign({}, payload, {
					productIds: ids
				}), '修改中...');
				if (!response) return;
				if (!this.isApiSuccess(response)) {
					uni.showToast({ title: response.message || '批量改文案失败', icon: 'none' });
					return;
				}
				await this.showBatchResult('批量文案', response.data);
				uni.$emit('product-list-refresh');
			},

			// ==================== 3) 批量可见性 ====================
			async batchVisibility(e) {
				try {
					if (!this.ensureBatchReady()) return;
					const index = e.detail.value;
					const viewerText = this.viewerOptions[index];
					this.viewerLabel = viewerText;

					const confirmed = await this.confirmBatch('确认设置可见性',
						`确定要将选中的 ${this.productIds.length} 款商品设置为“${viewerText}”吗？`);
					if (!confirmed) return;

					const ids = this.idsForRequest();
					const response = await this.requestBatch('/product/batch/visibility', {
						productIds: ids,
						visible: Number(index)
					}, '设置中...');
					if (!response) return;
					if (!this.isApiSuccess(response)) {
						uni.showToast({ title: response.message || '设置可见性失败', icon: 'none' });
						return;
					}
					await this.showBatchResult('批量可见性', response.data);
					this.finishAndBack();
				} catch (error) {
					console.error('[批量设置可见性] 失败:', error);
					uni.showToast({ title: '网络错误，请重试', icon: 'none', duration: 3000 });
				}
			},

			// ==================== 4) 批量上架 / 下架 ====================
			async handleBatchPublish() {
				if (!this.ensureBatchReady()) return;
				const ids = this.idsForRequest();
				const confirmed = await this.confirmBatch('确认上架',
					`确定要上架选中的 ${ids.length} 款商品吗？`);
				if (!confirmed) return;

				const response = await this.requestBatch('/product/batch/publish', {
					productIds: ids
				}, '上架中...');
				if (!response) return;
				if (!this.isApiSuccess(response)) {
					uni.showToast({ title: response.message || '批量上架失败', icon: 'none' });
					return;
				}
				await this.showBatchResult('批量上架', response.data);
				this.finishAndBack();
			},

			async batchPutOff() {
				if (!this.ensureBatchReady()) return;
				const ids = this.idsForRequest();
				const confirmed = await this.confirmBatch('确认下架',
					`确定要下架选中的 ${ids.length} 款商品吗？`);
				if (!confirmed) return;

				const response = await this.requestBatch('/product/batch/unpublish', {
					productIds: ids
				}, '下架中...');
				if (!response) return;
				if (!this.isApiSuccess(response)) {
					uni.showToast({ title: response.message || '批量下架失败', icon: 'none' });
					return;
				}
				await this.showBatchResult('批量下架', response.data);
				this.finishAndBack();
			},

			// ==================== 5) 定时上/下架 ====================
			async handleBatchSchedule() {
				if (!this.ensureBatchReady()) return;
				const payload = await this.$refs.batchScheduleDialog.open();
				if (!payload) return;

				const ids = this.idsForRequest();
				const actionLabel = payload.action === 'publish' ? '上架' : '下架';
				const confirmed = await this.confirmBatch('确认定时' + actionLabel,
					`将为选中的 ${ids.length} 款商品创建定时${actionLabel}任务，计划执行时间：${payload.executeTime}，是否继续？`);
				if (!confirmed) return;

				const response = await this.requestBatch('/product/batch/schedule', Object.assign({}, payload, {
					productIds: ids
				}), '登记中...');
				if (!response) return;
				if (!this.isApiSuccess(response)) {
					uni.showToast({ title: response.message || '登记定时任务失败', icon: 'none' });
					return;
				}
				await this.showBatchResult('定时' + actionLabel, response.data);
				uni.$emit('product-list-refresh');
			},

			// ==================== 定时任务列表 ====================
			gotoScheduleList() {
				uni.navigateTo({
					url: '/subpages/productBatch/scheduleList'
				});
			},

			// ==================== 原有：批量删除 ====================
			async batchDeleteProduct() {
				try {
					if (!this.ensureBatchReady()) return;

					const confirmed = await this.confirmBatch('确认删除',
						`确定要删除选中的 ${this.productIds.length} 款商品吗？删除后可在回收站找回。`);
					if (!confirmed) return;

					const ids = this.idsForRequest();
					const response = await this.requestBatch('/product/batch/delete', {
						productIds: ids
					}, '删除中...');
					if (!response) return;
					if (!this.isApiSuccess(response)) {
						uni.showToast({ title: response.message || response.msg || '删除失败', icon: 'none' });
						return;
					}

					const data = response.data || {};
					const successCount = data.successCount || 0;
					const failedCount = data.failedCount || 0;
					const failedIds = this.normalizeProductIds(data.failedIds || []);
					const requestedIds = this.normalizeProductIds(ids);
					const deletedIds = failedCount === 0
						? requestedIds
						: requestedIds.filter(id => !failedIds.includes(id));

					if (successCount > 0 && deletedIds.length > 0) {
						this.recordDeletedProducts(deletedIds);
					}

					await this.showBatchResult('批量删除', data);
					this.finishAndBack();
				} catch (error) {
					console.error('[批量删除] 失败:', error);
					uni.showToast({ title: '网络错误，请重试', icon: 'none', duration: 3000 });
				}
			},

			// ==================== 原有：批量修改分类 ====================
			async betchEditCategory() {
				try {
					console.log('[批量编辑分类] 开始');
					if (!this.ensureBatchReady()) return;

					// 1. 打开分类选择对话框
					const selectedCategories = await this.$refs.selectCategoryDialog.open(this.categoryList);

					// 用户取消操作
					if (selectedCategories === undefined || selectedCategories === null) {
						console.log('[批量编辑分类] 用户取消');
						return;
					}

					// 2. 格式化数据
					const formattedCategories = this.formatCategories(selectedCategories);
					console.log('[批量编辑分类] 格式化后的分类:', formattedCategories);

					// 3. 调用批量更新
					await this.batchUpdateCategory(formattedCategories);

				} catch (error) {
					console.error('[批量编辑分类] 失败:', error);
					if (error !== 'cancel') {
						uni.showToast({ title: '操作失败', icon: 'none' });
					}
				}
			},

			formatCategories(categories) {
				if (!categories || categories.length === 0) return [];

				const result = [];
				const seenIds = new Set();

				categories.forEach(category => {
					const id = category.id || category.categoryId;
					if (id && !seenIds.has(id)) {
						seenIds.add(id);
						result.push({
							id: parseInt(id),
							categoryName: category.categoryName || category.name || '未命名'
						});
					}
				});

				return result;
			},

			async batchUpdateCategory(formattedCategories) {
				try {
					const ids = this.idsForRequest();
					const confirmed = await this.confirmBatch('确认修改',
						`确定要修改 ${ids.length} 款商品的分类吗？`);
					if (!confirmed) return;

					const response = await this.requestBatch('/product/batch/update-category', {
						productIds: ids,
						categoryList: formattedCategories
					}, '更新中...');
					if (!response) return;
					if (!this.isApiSuccess(response)) {
						uni.showToast({ title: response.message || '更新失败', icon: 'none', duration: 3000 });
						return;
					}

					await this.showBatchResult('批量修改分类', response.data);
					this.finishAndBack();
				} catch (error) {
					console.error('[批量更新] 失败:', error);
					uni.showToast({ title: '网络错误，请重试', icon: 'none', duration: 3000 });
				}
			}
		},
	};
</script>

<style scoped lang="scss">
	.page {
		background: #f7f7f7;
		min-height: 100vh;
		padding-bottom: 60rpx;
	}

	.page-head {
		background: #ffffff;
		padding: 24rpx 30rpx 8rpx;

		.head-tip {
			color: #666;
			font-size: 28rpx;

			.head-count {
				color: #3480d7;
				font-weight: bold;
				padding: 0 4rpx;
			}
		}

		/* 需求 50.1-9：超过单次上限的明确提示 */
		.head-warn {
			margin-top: 12rpx;
			padding: 12rpx 20rpx;
			background: #fff3f3;
			border-radius: 10rpx;
			color: #e64340;
			font-size: 24rpx;
			line-height: 34rpx;
		}

		.head-strip {
			margin-top: 20rpx;
			white-space: nowrap;

			.strip-thumbs {
				display: inline-flex;
				padding-bottom: 16rpx;

				.strip-thumb {
					width: 110rpx;
					height: 110rpx;
					margin-right: 12rpx;
					border-radius: 12rpx;
					overflow: hidden;
					flex-shrink: 0;
					background: #f4f4f5;

					image {
						width: 100%;
						height: 100%;
						display: block;
					}

					.strip-noimg {
						width: 100%;
						height: 100%;
						display: flex;
						align-items: center;
						justify-content: center;
					}
				}
			}
		}
	}

	.group-title {
		color: #999;
		font-size: 24rpx;
		padding: 24rpx 30rpx 12rpx;
	}
</style>
