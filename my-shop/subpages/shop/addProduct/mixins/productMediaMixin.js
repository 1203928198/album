/**
 * 媒体相关逻辑：主图/详情图上传、同步、云空间配额
 * 依赖：this.product, this.uploadUrl
 */
import {
	buildDisplayUrl,
	getMediaType,
	getMediaUrl,
	getVideoPosterUrl,
	buildUploaderExistingItem
} from '../helpers/mediaHelpers.js';
import { promptStorageFull } from '@/utils/storageQuotaPrompt.js';

export default {
	data() {
		return {
			existingImgs1: [],
			existingImgs2: [],
			existingSeparateDetailImgs: [],
			detailImageSyncStatus: 'idle'
		};
	},

	methods: {
		buildDisplayUrl(value) {
			return buildDisplayUrl(value, this.uploadUrl);
		},

		getMediaType(value) {
			return getMediaType(value, this.uploadUrl);
		},

		getMediaUrl(value) {
			return getMediaUrl(value, this.uploadUrl);
		},

		getVideoPosterUrl(videoUrl) {
			return getVideoPosterUrl(videoUrl, this.uploadUrl);
		},

		buildUploaderExistingItem(value, docId = null) {
			return buildUploaderExistingItem(value, docId, this.uploadUrl);
		},

		handleSuccess(files) {
			const filePathsArray = files.map(item => item.filePath || item.serverUrl || item.url).filter(Boolean);
			const docIds = files.map(item => item.docId).filter(Boolean);

			const syncDocIds = this.product.imageDocIds || [];
			const syncUrls = this.product.imageList || [];
			const syncDocIdSet = new Set(syncDocIds);

			const normalizeUrl = (url) => {
				// imageList 元素是 {filePath,url,docId,...} 对象，须先经 getMediaUrl 解包成字符串
				// （与 syncRemoveFromDetailImages / getManualDetailImages 的 normalize 写法一致）
				const raw = this.getMediaUrl(url);
				if (typeof raw !== 'string' || !raw) return '';
				if (raw.includes('/uploads/')) {
					const match = raw.match(/\/uploads\/.*$/);
					return match ? match[0] : raw;
				}
				return raw.replace(/^\/+/, '');
			};

			const manualDocIds = [];
			const manualUrls = [];

			docIds.forEach((docId, idx) => {
				const url = filePathsArray[idx];
				if (docId && syncDocIdSet.has(docId)) {
					return;
				}
				const normalizedUrl = normalizeUrl(url);
				const isSync = syncUrls.some(syncUrl => normalizeUrl(syncUrl) === normalizedUrl);
				if (!isSync) {
					manualDocIds.push(docId);
					manualUrls.push(url);
				}
			});

			this.product.detailDocIds = [...syncDocIds, ...manualDocIds.filter(Boolean)];
			this.product.detailList = [...syncUrls, ...manualUrls.filter(Boolean)];

			this.existingImgs2 = this.product.detailList.length
				? this.product.detailList.map((url, idx) => this.buildUploaderExistingItem(url, this.product.detailDocIds[idx] || null))
				: [];

			if (manualDocIds.length > 0 || manualUrls.length > 0) {
				console.log('手动添加了详细图', manualDocIds.length || manualUrls.length, '张');
			}
		},

		handleDetailRemove() {
			this.$nextTick(() => {
				const uploader = this.$refs.detailUploader;
				if (uploader && typeof uploader.getFiles === 'function') {
					const currentFiles = uploader.getFiles();
					if (Array.isArray(currentFiles)) {
						this.handleSuccess(currentFiles);
					}
				}
			});
		},

		handleSeparateDetailSuccess(files) {
			// 按元素整体重建，保持「文件路径 ↔ docId」配对，避免 filePath/docId 各自
			// filter 后数组长度不一致导致错位（覆盖老图/文案未生效的隐患来源之一）。
			// files 为 uploader 的全量 selectedFiles（含回填的既有详情图 + 新上传/保留的图），
			// 因此重建结果是"追加/保留"而非"覆盖丢弃"，老图不会丢。
			// 注意：uploader 上传成功后 emit success 传入的只是"本次成功上传"的子集；
			// 若直接用入参会把老详情图冲掉。故优先从 uploader 拉全量列表重建（与主图 syncMainMediaList 一致）。
			let effectiveFiles = files;
			const uploader = this.$refs.separateDetailUploader;
			if (uploader && typeof uploader.getFiles === 'function') {
				const allFiles = uploader.getFiles();
				if (Array.isArray(allFiles) && allFiles.length > 0) {
					effectiveFiles = allFiles;
				}
			}
			const pairs = (Array.isArray(effectiveFiles) ? effectiveFiles : [])
				.map((item) => ({
					path: item && (item.filePath || item.serverUrl || item.url),
					docId: item && item.docId,
				}))
				.filter((pair) => !!pair.path);

			this.product.separateDetailList = pairs.map((pair) => pair.path);
			this.product.separateDetailDocIds = pairs.map((pair) => pair.docId || null);

			this.existingSeparateDetailImgs = this.product.separateDetailList.length
				? this.product.separateDetailList.map((url, idx) => this.buildUploaderExistingItem(url, this.product.separateDetailDocIds[idx] || null))
				: [];
		},

		handleSeparateDetailRemove() {
			this.$nextTick(() => {
				const uploader = this.$refs.separateDetailUploader;
				if (uploader && typeof uploader.getFiles === 'function') {
					const currentFiles = uploader.getFiles();
					if (Array.isArray(currentFiles)) {
						this.handleSeparateDetailSuccess(currentFiles);
					}
				}
			});
		},

		hasSeparateDetailContent() {
			const desc = this.product.separateDetailDescription == null
				? ''
				: String(this.product.separateDetailDescription).trim();
			const list = this.product.separateDetailList || [];
			const docIds = this.product.separateDetailDocIds || [];
			return !!desc || list.length > 0 || docIds.length > 0;
		},

		handleSuccessImageList(files, isDeleteOperation = false) {
			const latestFiles = this.getMainMediaFiles(files);
			this.syncMainMediaList(latestFiles);
			// 已单独上传详情时，详情独立于主图（提交以单独内容为准），主图增删/拖拽排序
			// 不得覆盖详情图顺序；仅同步主图。未单独上传时详情仍跟随主图。
			const hasSeparateDetail = typeof this.hasSeparateDetailContent === 'function' &&
				this.hasSeparateDetailContent();
			this.$nextTick(() => {
				if (isDeleteOperation) {
					this.syncRemoveFromDetailImages(latestFiles);
				} else if (!hasSeparateDetail) {
					this.syncToDetailImages(latestFiles);
				}
			});
		},

		handleMainMediaRemove() {
			const latestFiles = this.getMainMediaFiles([]);
			this.syncMainMediaList(latestFiles);
			this.syncRemoveFromDetailImages(latestFiles);
		},

		getMainMediaFiles(fallbackFiles = []) {
			const uploader = this.$refs.mainMediaUploader;
			if (uploader && typeof uploader.getFiles === 'function') {
				const files = uploader.getFiles();
				if (Array.isArray(files)) return files;
			}
			return Array.isArray(fallbackFiles) ? fallbackFiles : [];
		},

		syncMainMediaList(files) {
			const rawList = Array.isArray(files) ? files : [];
			const stableList = rawList.filter(item => item && !item.pendingUpload);

			console.log('[syncMainMediaList] 输入文件数量:', rawList.length);
			console.log('[syncMainMediaList] 稳定文件数量:', stableList.length);

			const merged = [];
			const seen = new Set();

			stableList.forEach(item => {
				const fileType = item.fileType || (item.thumbUrl ? 'video' : 'image');
				const filePath = this.getMediaUrl(item.filePath || item.serverUrl || item.url || item);
				const docId = item.docId || null;
				const thumbUrl = item.thumbUrl || item.coverUrl || '';
				if (!filePath && !docId) return;
				const key = docId ? `doc:${docId}` : `path:${filePath}`;
				if (seen.has(key)) return;
				seen.add(key);
				merged.push({
					filePath,
					docId,
					fileType,
					thumbUrl,
					coverUrl: fileType === 'video' ? thumbUrl : ''
				});
			});

			this.product.imageList = merged.map(item => ({
				filePath: item.filePath,
				url: item.filePath,
				docId: item.docId,
				fileType: item.fileType,
				thumbUrl: item.thumbUrl,
				coverUrl: item.coverUrl
			})).filter(item => item.filePath || item.docId);
			this.product.imageDocIds = merged.map(item => item.docId).filter(Boolean);
			this.product.mainImageDocId = merged.length ? merged[0].docId : null;

			this.existingImgs1 = this.product.imageList.map(img => {
				return this.buildUploaderExistingItem(img, img.docId || null);
			});

			console.log('[syncMainMediaList] 更新后imageList:', this.product.imageList);
			console.log('[syncMainMediaList] 更新后imageDocIds:', this.product.imageDocIds);
		},

		syncToDetailImages(files) {
			this.detailImageSyncStatus = 'syncing';

			try {
				const rawList = Array.isArray(files) ? files : [];
				const stableList = rawList.filter(item => item && !item.pendingUpload);

				const existingManualDetails = this.getManualDetailImages();

				const syncDetailList = [];
				const syncDetailDocIds = [];
				const syncDetailSourceList = [];
				const seen = new Set();

				stableList.forEach(item => {
					const docId = item.docId || null;
					const fileType = item.fileType || (item.thumbUrl ? 'video' : 'image');
					const imageUrl = this.getMediaUrl(fileType === 'video' ? (item.filePath || item.url || item) : (item.url || item.filePath || item));
					const thumbUrl = item.thumbUrl || item.coverUrl || '';
					if (!imageUrl && !docId) return;
					const key = docId ? `doc:${docId}` : `path:${imageUrl}`;
					if (seen.has(key)) return;
					seen.add(key);
					syncDetailList.push({
						filePath: imageUrl,
						url: imageUrl,
						docId,
						fileType,
						thumbUrl,
						coverUrl: fileType === 'video' ? thumbUrl : ''
					});
					if (docId) syncDetailDocIds.push(docId);
					syncDetailSourceList.push('main');
				});

				existingManualDetails.list.forEach(item => {
					const docId = item.docId || null;
					const fileType = item.fileType || (item.thumbUrl ? 'video' : 'image');
					const imageUrl = this.getMediaUrl(fileType === 'video' ? (item.filePath || item.url || item) : (item.url || item.filePath || item));
					const thumbUrl = item.thumbUrl || item.coverUrl || '';
					if (!imageUrl && !docId) return;
					const key = docId ? `doc:${docId}` : `path:${imageUrl}`;
					if (seen.has(key)) return;
					seen.add(key);
					syncDetailList.push({
						filePath: imageUrl,
						url: imageUrl,
						docId,
						fileType,
						thumbUrl,
						coverUrl: fileType === 'video' ? thumbUrl : ''
					});
					if (docId) syncDetailDocIds.push(docId);
					syncDetailSourceList.push('manual');
				});

				this.product.detailList = syncDetailList.filter(item => item && (item.url || item.filePath || item.docId));
				this.product.detailDocIds = syncDetailDocIds.filter(Boolean);
				this.product.detailSourceList = syncDetailSourceList;

				this.existingImgs2 = this.product.detailList.length
					? this.product.detailList.map((url, idx) => this.buildUploaderExistingItem(url, this.product.detailDocIds[idx] || null))
					: [];

				this.detailImageSyncStatus = 'idle';

				if (stableList.length > 0) {
					console.log('已自动同步商品图片到详细图', stableList.length, '张');
				}
			} catch (error) {
				console.error('同步详细图失败:', error);
				this.detailImageSyncStatus = 'error';
				uni.showToast({
					title: '同步详细图失败',
					icon: 'none'
				});
			}
		},

		syncRemoveFromDetailImages(remainingMainImages) {
			try {
				const rawList = Array.isArray(remainingMainImages) ? remainingMainImages : [];
				const stableList = rawList.filter(item => item && !item.pendingUpload);

				console.log('[syncRemoveFromDetailImages] 剩余商品图片数量:', stableList.length);
				console.log('[syncRemoveFromDetailImages] 剩余商品图片:', stableList.map(f => ({ url: f.url, docId: f.docId })));

				const normalizeUrl = (url) => {
					const raw = this.getMediaUrl(url);
					if (!raw) return '';
					if (raw.includes('/uploads/')) {
						const match = raw.match(/\/uploads\/.*$/);
						return match ? match[0] : raw;
					}
					return raw.replace(/^\/+/, '');
				};

				const remainingMainImageKeys = new Set();
				const remainingMainDocIds = new Set();
				stableList.forEach(item => {
					const imageUrl = this.getMediaUrl(item.url || item.filePath || item);
					const docId = item.docId || null;
					if (!imageUrl && !docId) return;
					const key = docId ? `doc:${docId}` : `path:${normalizeUrl(imageUrl)}`;
					remainingMainImageKeys.add(key);
					if (docId) remainingMainDocIds.add(docId);
				});

				console.log('[syncRemoveFromDetailImages] 剩余商品图片keys:', Array.from(remainingMainImageKeys));
				console.log('[syncRemoveFromDetailImages] 剩余商品图片docIds:', Array.from(remainingMainDocIds));
				console.log('[syncRemoveFromDetailImages] 当前商品详情图数量:', this.product.detailList.length);
				console.log('[syncRemoveFromDetailImages] 当前商品详情图:', this.product.detailList);
				console.log('[syncRemoveFromDetailImages] 当前商品详情图docIds:', this.product.detailDocIds);
				console.log('[syncRemoveFromDetailImages] 当前商品详情图来源:', this.product.detailSourceList);

				const newDetailList = [];
				const newDetailDocIds = [];
				const newDetailSourceList = [];

				this.product.detailList.forEach((url, idx) => {
					const docId = this.product.detailDocIds[idx] || null;
					const source = this.product.detailSourceList[idx] || 'manual';
					const normalizedUrl = normalizeUrl(url);
					const key = docId ? `doc:${docId}` : `path:${normalizedUrl}`;

					if (remainingMainImageKeys.has(key)) {
						newDetailList.push(url);
						newDetailDocIds.push(docId);
						newDetailSourceList.push(source);
						console.log('[syncRemoveFromDetailImages] 保留详情图:', normalizedUrl, '来源:', source);
					} else if (source === 'main') {
						console.log('[syncRemoveFromDetailImages] 删除详情图:', normalizedUrl, '来源:', source);
					} else {
						newDetailList.push(url);
						newDetailDocIds.push(docId);
						newDetailSourceList.push(source);
						console.log('[syncRemoveFromDetailImages] 保留手动添加的详情图:', normalizedUrl, '来源:', source);
					}
				});

				console.log('[syncRemoveFromDetailImages] 删除后商品详情图数量:', newDetailList.length);
				console.log('[syncRemoveFromDetailImages] 删除后商品详情图:', newDetailList);
				console.log('[syncRemoveFromDetailImages] 删除后商品详情图来源:', newDetailSourceList);

				this.product.detailList = newDetailList;
				this.product.detailDocIds = newDetailDocIds;
				this.product.detailSourceList = newDetailSourceList;

				this.existingImgs2 = this.product.detailList.length
					? this.product.detailList.map((url, idx) => this.buildUploaderExistingItem(url, this.product.detailDocIds[idx] || null))
					: [];

				console.log('[syncRemoveFromDetailImages] 更新existingImgs2:', this.existingImgs2);
				console.log('已从商品详情图中删除对应的商品图片，保持原有顺序');
			} catch (error) {
				console.error('[syncRemoveFromDetailImages] 同步删除商品详情图失败:', error);
			}
		},

		getManualDetailImages() {
			const normalizeUrlForCompare = (url) => {
				const raw = this.getMediaUrl(url);
				if (!raw) return '';
				if (raw.includes('/uploads/')) {
					const match = raw.match(/\/uploads\/.*$/);
					return match ? match[0] : raw;
				}
				return raw.replace(/^\/+/, '');
			};

			const imageDocIdSet = new Set(this.product.imageDocIds || []);
			const manualDocIds = (this.product.detailDocIds || []).filter(docId => !imageDocIdSet.has(docId));

			const normalizedImageUrls = new Set((this.product.imageList || []).map(normalizeUrlForCompare));
			const manualUrls = (this.product.detailList || []).filter(url => {
				const normalized = normalizeUrlForCompare(url);
				return !normalizedImageUrls.has(normalized);
			});

			return {
				list: manualDocIds.map((docId, idx) => ({
					docId,
					url: manualUrls[idx] || ''
				})).concat(manualUrls.map((url, idx) => ({
					url,
					docId: manualDocIds[idx] || null
				})).filter(item => item.url || item.docId))
			};
		},

		async checkStorageQuota() {
			try {
				const res = await this.$get('/file/quota', {}, { showLoading: false, showError: false });
				if (res && res.code === 200 && res.data) {
					const { remainingQuota, usagePercentage } = res.data;
					if (remainingQuota <= 0) {
						this.showStorageQuotaModal();
						return false;
					}
					if (usagePercentage > 90) {
						console.log('云空间使用率已超过90%，请注意清理或升级');
					}
					return true;
				}
				return true;
			} catch (e) {
				console.error('检查配额失败', e);
				return true;
			}
		},

		// 云空间已满（上传前校验 / 上传被后端拦截）：统一弹 VIP 弹窗，见 utils/storageQuotaPrompt.js
		showStorageQuotaModal() {
			promptStorageFull(this, {
				content: '云空间余量不足，升级VIP或购买扩容包后可继续上传'
			});
		}
	}
};
