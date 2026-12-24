<template>
	<view class="custom-uploader">
		<!-- 隐藏的 u-upload 组件 -->
		<u-upload ref="uUploadRef" :action="''" :auto-upload="false"
			:max-count="maxSelectable == null ? 9999 : maxSelectable" @change="handleChange" @delete="handleDelete"
			style="display: none;"></u-upload>

		<!-- 空状态：大按钮（仅在启用 emptyLargeButton 且未选择任何文件时显示） -->
		<view v-if="showEmptyLargeButton" class="empty-large-btn" @click="handleChoose">
			<u-icon name="plus" size="44" color="#999" />
			<view class="empty-large-text">{{ chooseButtonText }}</view>
		</view>

		<!-- 自定义缩略图展示区 -->
		<view v-else class="thumbnail-container">
			<!-- 图片列表 (支持拖拽排序) -->
			<view v-for="(file, index) in selectedFiles" :key="file.uuid" class="thumbnail-item-wrapper"
				:data-index="index" :class="{ 'dragging-wrapper': curDraggingIndex === index }">
				<!-- 占位框 -->
				<view v-if="isPlaceholder(index)" class="placeholder"></view>

				<!-- 图片项 -->
				<view v-if="!isPlaceholder(index) || curDraggingIndex === index" class="thumbnail-item"
					:class="{ 'dragging': curDraggingIndex === index }" @tap="onImageClick(index)"
					@longpress="onLongPress($event, index)" @touchmove="onTouchMove($event)"
					@touchend="onTouchEnd($event)">
					<template v-if="file.fileType !== 'video'">
						<image v-if="getImagePreviewUrl(file, 'thumbnail')"
							:key="'image-thumb-' + file.uuid + '-' + getImagePreviewState(file, 'thumbnail').attempt + '-' + getImagePreviewUrl(file, 'thumbnail')"
							:src="getImagePreviewUrl(file, 'thumbnail')" mode="aspectFill" class="preview-image" lazy-load
							:data-uuid="file.uuid" :data-source="getImagePreviewUrl(file, 'thumbnail')"
							:data-attempt="getImagePreviewState(file, 'thumbnail').attempt" @error="handleImageThumbnailError"></image>
						<view v-else class="image-load-error" @tap.stop="retryImagePreview(file.uuid, 'thumbnail')">
							<text>图片加载失败·重试</text>
						</view>
					</template>
					<image v-else-if="file.thumbUrl" :src="file.thumbUrl"
						mode="aspectFill" class="preview-image" lazy-load webp="true" :data-index="index"
						:data-uuid="file.uuid" @error="handleThumbnailLoadError"></image>
					<view v-else class="preview-video-placeholder"></view>
					<!-- 静默上传时不显示「上传中」遮罩 -->
					<view v-if="file.pendingUpload && !silentUpload" class="uploading-mask">
						<text class="uploading-text">上传中</text>
					</view>
					<view v-else-if="file.failed" class="uploading-mask upload-failed-mask">
						<text class="uploading-text">上传失败，请删除后重选</text>
					</view>
					<view v-else-if="file.fileType === 'video'" class="video-indicator">
						<view class="play-btn"></view>
					</view>
					<text v-if="!file.pendingUpload" class="remove-btn" @click.stop="removeFile(index)">✕</text>
				</view>
			</view>

			<!-- 添加更多按钮 -->
			<!-- <view v-if="!hasReachedMaxLimit" class="add-more-btn" @click="handleChoose">
				<u-icon name="plus" size="42" :color="addMoreIconColor" class="add-official-icon" />
			</view> -->
			<view v-if="!hasReachedMaxLimit" class="empty-large-btn" @click="handleChoose">
				<u-icon name="plus" size="42" color="#333" />
				<view class="empty-large-text">{{ chooseButtonText }}</view>
			</view>
		</view>

		<!-- 图片预览模态框 -->
		<view v-if="isPreviewing" class="preview-modal" @click="closePreview">
			<view class="preview-content" @click.stop>
				<!-- 顶部工具栏 -->
				<view class="preview-header">
					<text class="preview-counter">{{ currentPreviewIndex + 1 }} / {{ selectedFiles.length }}</text>
					<view class="preview-actions">
						<text class="action-btn" @click="zoomIn">+</text>
						<text class="action-btn" @click="zoomOut">−</text>
						<text class="action-btn" @click="resetZoom">重置</text>
						<text class="close-btn" @click="closePreview">✕</text>
					</view>
				</view>

				<!-- 图片展示区域 -->
				<swiper class="preview-swiper" :current="currentPreviewIndex" @change="onSwiperChange"
					:indicator-dots="false" :circular="false">
					<swiper-item v-for="(file, index) in selectedFiles" :key="file.uuid">
						<view class="swiper-item-container">
							<template v-if="file.fileType !== 'video'">
								<image v-if="getImagePreviewUrl(file, 'preview')"
									:key="'image-preview-' + file.uuid + '-' + getImagePreviewState(file, 'preview').attempt + '-' + getImagePreviewUrl(file, 'preview')"
									:src="getImagePreviewUrl(file, 'preview')" mode="widthFix" class="preview-image-full"
									:style="{ transform: `scale(${previewScale})` }" :show-menu-by-longpress="true"
									:data-uuid="file.uuid" :data-source="getImagePreviewUrl(file, 'preview')"
									:data-attempt="getImagePreviewState(file, 'preview').attempt" @error="handleImagePreviewError"></image>
								<view v-else class="image-load-error image-load-error--full" @tap.stop="retryImagePreview(file.uuid, 'preview')">
									<text>图片加载失败·重试</text>
								</view>
							</template>
							<video v-else-if="index === currentPreviewIndex" class="preview-manual-video"
								:src="file.url || buildDisplayUrl(file.filePath)" :poster="file.thumbUrl || ''"
								:autoplay="false" :controls="true" :show-fullscreen-btn="true" object-fit="contain" />
							<view v-else class="preview-video-placeholder"></view>
						</view>
					</swiper-item>
				</swiper>

				<!-- 底部导航 -->
				<view class="preview-footer" v-if="selectedFiles.length > 1">
					<text class="nav-btn" @click="prevImage">‹</text>
					<text class="nav-btn" @click="nextImage">›</text>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
import {
	uploadUrl
} from '@/utils/BaseUrl';
import {
	normalizeImageUrl,
	getMediaType
} from '@/utils/imageUrl.js';
import {
	compressImageForUpload
} from '@/utils/imageCompress';
import {
	guardLimitedPhotoAccess
} from '@/utils/photoPermission';

// 生成唯一ID，保证key绝对稳定
const generateUUID = () => {
	return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, function (c) {
		const r = Math.random() * 16 | 0;
		const v = c === 'x' ? r : (r & 0x3 | 0x8);
		return v.toString(16);
	});
};

export default {
	name: 'CustomUploader',
	props: {
		uploadPath: {
			type: String,
			default: 'images/avatar'
		},
		beforeChoose: {
			type: Function,
			default: null
		},
		onQuotaExceeded: {
			type: Function,
			default: null
		},
		emptyLargeButton: {
			type: Boolean,
			default: false
		},
		sourceType: {
			type: Number,
			default: null
		},
		maxSelectable: {
			type: Number,
			default: null,
			validator: value => value === null || value > 0
		},
		sizeType: {
			type: [String, Array],
			default: null
		},
		existingImages: {
			type: Array,
			default: () => []
		},
		enableVideo: {
			type: Boolean,
			default: false
		},
		silentUpload: {
			type: Boolean,
			default: false
		}
	},
	emits: ['start', 'success', 'error', 'remove', 'delete'],
	data() {
		return {
			selectedFiles: [],
			imagePreviewStates: {},
			isUploading: false,
			curDraggingIndex: -1,
			placeholderIndex: -1,
			startX: 0,
			startY: 0,
			isDragging: false,
			isPreviewing: false,
			currentPreviewIndex: 0,
			previewScale: 1,
			minScale: 0.5,
			maxScale: 3,
			scaleStep: 0.25,
			longPressTimer: null,
			isLongPressTriggered: false,
			longPressDelay: 500,
			touchStartTime: 0,
			touchMoved: false,
			previousFilesLength: 0
		};
	},
	computed: {
		chooseButtonText() {
			return this.enableVideo ? '选择图片/视频' : '选择图片';
		},
		normalizedSizeType() {
			if (Array.isArray(this.sizeType)) {
				return this.sizeType.length ? this.sizeType : ['original', 'compressed'];
			}
			if (typeof this.sizeType === 'string' && this.sizeType) {
				return [this.sizeType];
			}
			return ['original', 'compressed'];
		},
		hasReachedMaxLimit() {
			if (this.maxSelectable === null) {
				return false;
			}
			return this.selectedFiles.length >= this.maxSelectable;
		},
		addMoreIconColor() {
			return (!this.selectedFiles || this.selectedFiles.length === 0) ? '#333' : '#007AFF';
		},
		showEmptyLargeButton() {
			return !!this.emptyLargeButton && (!this.selectedFiles || this.selectedFiles.length === 0);
		}
	},
	watch: {
		existingImages: {
			immediate: true,
			handler(newVal) {
				const incoming = Array.isArray(newVal) ? newVal : [];
				// success 后父组件会整体回填已完成项；该次回显不能覆盖仍在上传或失败的本地项。
				if (this._pendingMediaEcho === this.mediaReferenceFingerprint(incoming)) {
					this._pendingMediaEcho = null;
					return;
				}
				this.selectedFiles = incoming.map(img => this.normalizeExistingMedia(img));
				this.imagePreviewStates = {};
			}
		}
	},
	methods: {
		// 图片预览与业务引用分开：编辑期优先本地原文件，失败只切换显示候选地址。
		getImagePreviewCandidates(file, kind) {
			if (!file || file.fileType === 'video') return [];
			const remote = kind === 'thumbnail' ? [file.thumbUrl, file.url] : [file.url, file.thumbUrl];
			return [file.localPath, file.previewUrl, ...remote]
				.filter((url, index, all) => typeof url === 'string' && url.trim() && all.indexOf(url) === index);
		},
		getImagePreviewState(file, kind) {
			return this.imagePreviewStates[file.uuid + ':' + kind] || { failedUrls: [], attempt: 0 };
		},
		getImagePreviewUrl(file, kind) {
			const state = this.getImagePreviewState(file, kind);
			return this.getImagePreviewCandidates(file, kind).find(url => !state.failedUrls.includes(url)) || '';
		},
		handleImageThumbnailError(e) { this.recordImagePreviewError(e, 'thumbnail'); },
		handleImagePreviewError(e) { this.recordImagePreviewError(e, 'preview'); },
		recordImagePreviewError(e, kind) {
			const data = e && e.currentTarget && e.currentTarget.dataset ? e.currentTarget.dataset : {};
			const file = this.selectedFiles.find(item => item.uuid === data.uuid);
			if (!file || file.fileType === 'video') return;
			const state = this.getImagePreviewState(file, kind);
			const source = data.source || '';
			// UUID 避免排序/删除串位，尝试号与源地址隔离手动重试和切换后的迟到回调。
			if (Number(data.attempt) !== state.attempt || !source || source !== this.getImagePreviewUrl(file, kind)) return;
			this.$set(this.imagePreviewStates, file.uuid + ':' + kind, {
				...state, failedUrls: [...state.failedUrls, source]
			});
		},
		retryImagePreview(uuid, kind) {
			const file = this.selectedFiles.find(item => item.uuid === uuid);
			if (!file || file.fileType === 'video') return;
			const state = this.getImagePreviewState(file, kind);
			// 只由用户重试清空失败记录；每个候选自动尝试一次，避免错误地址循环请求。
			this.$set(this.imagePreviewStates, uuid + ':' + kind, { failedUrls: [], attempt: state.attempt + 1 });
		},
		clearImagePreviewState(uuid) {
			['thumbnail', 'preview'].forEach(kind => this.$delete(this.imagePreviewStates, uuid + ':' + kind));
		},
		normalizeExistingMedia(img) {
			const item = img && typeof img === 'object' ? img : { filePath: typeof img === 'string' ? img : '' };
			const filePath = item.filePath || item.fileUrl || item.url || '';
			return {
				// 保留父级 referenceCoverUrl（包括明确的空值）与 referenceCoverExpanded，不能由预览图反推引用。
				...item,
				uuid: item.uuid || generateUUID(),
				url: item.url || this.buildDisplayUrl(filePath),
				filePath,
				docId: item.docId ?? null,
				thumbUrl: item.thumbUrl || item.coverUrl || item.poster || '',
				coverUrl: item.coverUrl || item.thumbUrl || item.poster || '',
				fileType: item.fileType || getMediaType(item, uploadUrl),
				pendingUpload: item.pendingUpload === true,
				failed: item.failed === true
			};
		},
		mediaReferenceFingerprint(files) {
			return JSON.stringify((files || []).map(file => {
				if (typeof file === 'string') return ['path', file];
				return file && file.docId != null ? ['doc', String(file.docId)] : ['path', (file && (file.filePath || file.fileUrl || file.url)) || ''];
			}));
		},
		emitCompletedMedia(removed = false) {
			// 对父级只发送可提交的全量快照；getFiles 则保留 pending/failed 供保存前校验。
			const completed = this.selectedFiles.filter(file => !file.pendingUpload && !file.failed).map(file => ({ ...file }));
			const echo = this.mediaReferenceFingerprint(completed);
			this._pendingMediaEcho = echo;
			this.$emit('success', completed, removed);
			this.$nextTick(() => {
				if (this._pendingMediaEcho === echo) this._pendingMediaEcho = null;
			});
		},
		handleThumbnailLoadError(e) {
			const data = e && e.currentTarget && e.currentTarget.dataset ? e.currentTarget.dataset : {};
			const index = Number(data.index ?? -1);
			const file = data.uuid ? this.selectedFiles.find(item => item.uuid === data.uuid) : (index >= 0 ? this.selectedFiles[index] : null);
			if (!file || file.fileType !== 'video' || file.thumbUrl === '/static/default_video_cover.jpg') return;
			file.thumbUrl = '/static/default_video_cover.jpg';
		},

		openPreview(index) {
			this.currentPreviewIndex = index;
			this.previewScale = 1;
			this.isPreviewing = true;
		},

		closePreview() {
			this.isPreviewing = false;
		},

		prevImage() {
			if (this.currentPreviewIndex > 0) {
				this.currentPreviewIndex--;
			} else {
				this.currentPreviewIndex = this.selectedFiles.length - 1;
			}
		},

		nextImage() {
			if (this.currentPreviewIndex < this.selectedFiles.length - 1) {
				this.currentPreviewIndex++;
			} else {
				this.currentPreviewIndex = 0;
			}
		},

		onSwiperChange(e) {
			if (e.detail && e.detail.current !== undefined) {
				this.currentPreviewIndex = e.detail.current;
				this.previewScale = 1;
			}
		},

		zoomIn() {
			if (this.previewScale < this.maxScale) {
				this.previewScale = Math.min(this.maxScale, this.previewScale + this.scaleStep);
			}
		},

		zoomOut() {
			if (this.previewScale > this.minScale) {
				this.previewScale = Math.max(this.minScale, this.previewScale - this.scaleStep);
			}
		},

		resetZoom() {
			this.previewScale = 1;
		},

		onLongPress(e, index) {
			this.isLongPressTriggered = true;
			this.isDragging = true;
			this.curDraggingIndex = index;
			this.placeholderIndex = index;
			const touch = e.touches ? e.touches[0] : e.detail;
			this.startX = touch.clientX;
			this.startY = touch.clientY;
		},

		onImageClick(index) {
			if (this.isDragging || this.isLongPressTriggered) {
				this.isDragging = false;
				this.isLongPressTriggered = false;
				return;
			}
			this.openPreview(index);
		},

		// --- 拖拽排序核心方法 ---
		isPlaceholder(index) {
			if (this.curDraggingIndex === -1) return false;
			if (index === this.curDraggingIndex) return true;
			if (index === this.placeholderIndex && this.placeholderIndex !== this.curDraggingIndex) return true;
			return false;
		},

		onTouchStart(e, index) {
			this.touchStartTime = Date.now();
			this.touchMoved = false;
			this.curDraggingIndex = index;
			this.placeholderIndex = index;
			this.startX = e.touches[0].clientX;
			this.startY = e.touches[0].clientY;
			this.isDragging = false;
			this.isLongPressTriggered = false;

			if (this.longPressTimer) {
				clearTimeout(this.longPressTimer);
			}
			this.longPressTimer = setTimeout(() => {
				this.isLongPressTriggered = true;
				this.isDragging = true;
				this.touchMoved = true;
			}, this.longPressDelay);
		},

		onTouchMove(e) {
			if (this.longPressTimer) {
				clearTimeout(this.longPressTimer);
				this.longPressTimer = null;
			}

			const touchX = e.touches[0].clientX;
			const touchY = e.touches[0].clientY;
			const deltaX = Math.abs(touchX - this.startX);
			const deltaY = Math.abs(touchY - this.startY);

			if (deltaX > 10 || deltaY > 10) {
				this.touchMoved = true;
			}

			if (this.curDraggingIndex === -1 || !this.isDragging) return;

			const query = uni.createSelectorQuery().in(this);
			query.selectAll('.thumbnail-item-wrapper').boundingClientRect();
			query.exec((res) => {
				if (!res || !res[0]) return;
				const rects = res[0];

				let newPlaceholderIndex = this.placeholderIndex;
				for (let i = 0; i < rects.length; i++) {
					if (i === this.curDraggingIndex) continue;

					const rect = rects[i];
					if (touchX >= rect.left && touchX <= rect.right &&
						touchY >= rect.top && touchY <= rect.bottom) {
						newPlaceholderIndex = i;
						break;
					}
				}

				if (newPlaceholderIndex !== this.placeholderIndex) {
					this.placeholderIndex = newPlaceholderIndex;
				}
			});
		},

		onTouchEnd(e) {
			if (this.longPressTimer) {
				clearTimeout(this.longPressTimer);
				this.longPressTimer = null;
			}

			const touchDuration = Date.now() - this.touchStartTime;
			const saveDraggingIndex = this.curDraggingIndex;
			const savePlaceholderIndex = this.placeholderIndex;
			const wasLongPress = this.isLongPressTriggered;
			const wasMoved = this.touchMoved;

			this.curDraggingIndex = -1;
			this.placeholderIndex = -1;
			this.isDragging = false;
			this.isLongPressTriggered = false;

			if (wasLongPress && saveDraggingIndex !== -1) {
				if (savePlaceholderIndex !== saveDraggingIndex && e && e.changedTouches) {
					const touchX = e.changedTouches[0].clientX;
					const touchY = e.changedTouches[0].clientY;

					const query = uni.createSelectorQuery().in(this);
					query.selectAll('.thumbnail-item-wrapper').boundingClientRect();
					query.exec((res) => {
						if (!res || !res[0]) return;

						const rects = res[0];
						let finalPlaceholderIndex = savePlaceholderIndex;
						for (let i = 0; i < rects.length; i++) {
							if (i === saveDraggingIndex) continue;

							const rect = rects[i];
							if (touchX >= rect.left && touchX <= rect.right &&
								touchY >= rect.top && touchY <= rect.bottom) {
								finalPlaceholderIndex = i;
								break;
							}
						}

						if (finalPlaceholderIndex !== saveDraggingIndex) {
							this.moveElementToIndex(saveDraggingIndex, finalPlaceholderIndex);
						}
					});
				} else if (savePlaceholderIndex !== saveDraggingIndex) {
					this.moveElementToIndex(saveDraggingIndex, savePlaceholderIndex);
				}
			}
		},

		moveElementToIndex(from, to) {
			if (from === to || from < 0 || to < 0 || from >= this.selectedFiles.length || to >= this.selectedFiles.length) return;
			const newFiles = [...this.selectedFiles];
			const element = newFiles.splice(from, 1)[0];
			newFiles.splice(to, 0, element);
			this.selectedFiles = newFiles;
			this.emitCompletedMedia();
		},

		// --- 原有业务逻辑方法 ---
		buildDisplayUrl(value) {
			if (!value) return ''
			if (typeof value !== 'string') return ''
			const s = value.trim()
			if (!s) return ''
			return normalizeImageUrl(s, uploadUrl)
		},

		async handleChoose() {
			if (this.beforeChoose) {
				try {
					const ok = await this.beforeChoose();
					if (ok === false) return;
				} catch (e) {
					console.error('beforeChoose 检查失败:', e);
					return;
				}
			}
			if (this.enableVideo) {
				await this.triggerChooseMedia();
			} else {
				await this.triggerChooseImage();
			}
		},

		async triggerChooseImage() {
			if (this.isUploading) return;
			if (this.maxSelectable !== null && this.selectedFiles.length >= this.maxSelectable) {
				uni.showToast({
					title: `最多只能选择 ${this.maxSelectable} 张图片`,
					icon: "none"
				});
				return;
			}

			try {
				let count = 9;
				if (this.maxSelectable !== null) {
					count = this.maxSelectable - this.selectedFiles.length;
					count = Math.min(count, 9);
				}

				const res = await this.chooseImageFiles(count);
				guardLimitedPhotoAccess();
				const files = this.normalizeChosenFiles(res.tempFiles || []);
				if (files.length > 0) {
					await this.uploadFiles(files.map(file => file.tempFilePath), files.map(file => ({
						fileType: file.fileType || 'image',
						thumbTempFilePath: file.thumbTempFilePath || ''
					})));
				}
			} catch (error) {
				console.error('选择图片失败:', error);
				if (!error || !error.errMsg || !error.errMsg.includes('cancel')) {
					uni.showToast({
						title: "选择图片失败",
						icon: "none"
					});
				}
			}
		},
		parseFileTypeFromName(fileName) {
			const ext = String(fileName || '').split('.').pop().toLowerCase()
			if (ext) {
				// 图片
				if (['jpg', 'jpeg', 'png', 'gif', 'webp', 'bmp', 'tiff', 'svg'].includes(ext)) {
					return 'image'
				}
				// 视频
				if (['mp4', 'mov', 'm4v', 'avi', 'wmv', '3gp', 'webm', 'mkv'].includes(ext)) {
					return 'video'
				}
				// 其他
				return null
			}
			return null
		},
		inferFileType(file) {
			if (!file) return 'image';
			const rawType = file.fileType || file.type || file.mediaType || '';
			if (rawType === 'video' || rawType === 'image') return rawType;
			const name = file.name || file.fileName || file.path || file.tempFilePath || '';
			return this.parseFileTypeFromName(name) || 'image';
		},
		getTempFilePath(file) {
			if (!file) return '';
			return file.tempFilePath || file.path || file.url || file.filePath || '';
		},
		normalizeChosenFiles(files) {
			return (Array.isArray(files) ? files : [])
				.map(file => {
					const tempFilePath = this.getTempFilePath(file);
					if (!tempFilePath) return null;
					const fileType = this.inferFileType(file);
					return {
						tempFilePath,
						fileType,
						thumbTempFilePath: file.thumbTempFilePath || file.thumbPath || ''
					};
				})
				.filter(Boolean);
		},
		chooseImageFiles(count) {
			return new Promise((resolve, reject) => {
				uni.chooseImage({
					count,
					sizeType: this.normalizedSizeType,
					sourceType: ['album', 'camera'],
					success: res => {
						const tempFiles = res.tempFiles && res.tempFiles.length
							? res.tempFiles
							: (res.tempFilePaths || []).map(path => ({ tempFilePath: path }));
						resolve({
							tempFiles: this.normalizeChosenFiles(tempFiles.map(file => ({
								...file,
								fileType: 'image'
							})))
						});
					},
					fail: reject
				});
			});
		},
		chooseVideoFile() {
			return new Promise((resolve, reject) => {
				uni.chooseVideo({
					sourceType: ['album', 'camera'],
					maxDuration: 60,
					compressed: false,
					success: res => {
						resolve({
							tempFiles: this.normalizeChosenFiles([{
								...res,
								tempFilePath: res.tempFilePath,
								fileType: 'video'
							}])
						});
					},
					fail: reject
				});
			});
		},
		chooseMixedMediaFiles(count) {
			return new Promise((resolve, reject) => {
				uni.chooseMedia({
					count,
					mediaType: ['image', 'video'],
					sourceType: ['album', 'camera'],
					maxDuration: 60,
					sizeType: this.normalizedSizeType,
					success: res => {
						resolve({
							...res,
							tempFiles: this.normalizeChosenFiles(res.tempFiles || [])
						});
					},
					fail: reject
				});
			});
		},
		chooseMediaByActionSheet(count) {
			return new Promise((resolve, reject) => {
				uni.showActionSheet({
					itemList: ['选择图片', '选择视频'],
					success: async (res) => {
						try {
							if (res.tapIndex === 0) {
								resolve(await this.chooseImageFiles(count));
							} else {
								resolve(await this.chooseVideoFile());
							}
						} catch (e) {
							reject(e);
						}
					},
					fail: reject
				});
			});
		},
		async triggerChooseMedia() {
			if (this.isUploading) return;
			if (this.maxSelectable !== null && this.selectedFiles.length >= this.maxSelectable) {
				uni.showToast({
					title: `最多只能选择 ${this.maxSelectable} 个文件`,
					icon: "none"
				});
				return;
			}

			try {
				let count = 9;
				if (this.maxSelectable !== null) {
					count = this.maxSelectable - this.selectedFiles.length;
					count = Math.min(count, 9);
				}
				
				let res;
				
				// 优先使用 chooseMedia（支持图片和视频混合选择）
				if (typeof uni.chooseMedia === 'function') {
					try {
						res = await this.chooseMixedMediaFiles(count);
					} catch (e) {
						if (e && e.errMsg && e.errMsg.includes('cancel')) {
							throw e;
						}
						res = await this.chooseMediaByActionSheet(count);
					}
				}
				// 如果 chooseMedia 不可用，尝试使用 chooseFile（H5 环境）
				else if (typeof uni.chooseFile === 'function') {
					res = await new Promise((resolve, reject) => {
						uni.chooseFile({
							count: count,
							extension: ['.jpg', '.jpeg', '.png', '.gif', '.webp', '.bmp', '.svg', '.mp4', '.avi', '.wmv'],
							success: fRes => {
								const files = []
								for (const tempFile of fRes.tempFiles) {
									const fileType = this.parseFileTypeFromName(tempFile.name)
									if (!fileType) {
										uni.showToast({
											title: `请选择视频或图片`,
											icon: "none"
										});
										reject('请选择视频或图片');
										return;
									}
									if (fileType) {
										files.push({
											tempFilePath: tempFile.path,
											fileType: fileType
										})
									}
								}
								resolve({
									tempFiles: files
								});
							},
							fail: reject
						})
					});
				}
				// 如果都不可用，回退到 chooseImage
				else {
					res = await this.chooseMediaByActionSheet(count);
				}

				console.log('选择媒体结果:', res);
				guardLimitedPhotoAccess();
				if (res.tempFiles && res.tempFiles.length > 0) {
					const normalizedFiles = this.normalizeChosenFiles(res.tempFiles);
					const filePaths = normalizedFiles.map(f => f.tempFilePath);
					if (!filePaths.length) return;
					const fileTypes = normalizedFiles.map(f => ({
						fileType: f.fileType || 'image',
						thumbTempFilePath: f.thumbTempFilePath || ''
					}));
					await this.uploadFiles(filePaths, fileTypes);
				}
			} catch (error) {
				console.error('选择媒体失败:', error);
				if (!error || !error.errMsg || !error.errMsg.includes('cancel')) {
					uni.showToast({
						title: "选择失败",
						icon: "none"
					});
				}
			}
		},

		async uploadFiles(filePaths, fileMetaList) {
			if (this.isUploading) return;
			this.isUploading = true;

			const uploadRows = [];
			let uploadTimeoutId = null;
			filePaths.forEach((fp, idx) => {
				const meta = fileMetaList && fileMetaList[idx] ? fileMetaList[idx] : {};
				const row = {
					uuid: generateUUID(),
					url: fp,
					filePath: fp,
					docId: null,
					pendingUpload: true,
					failed: false,
					fileType: meta.fileType || 'image',
					thumbUrl: meta.thumbTempFilePath || '',
					coverUrl: '',
					referenceCoverUrl: '',
					localPath: fp
				};
				uploadRows.push(row);
				this.selectedFiles.push(row);
			});

			try {
				this.$emit('start');

				const compressedPaths = await Promise.all(
					filePaths.map(async (fp, idx) => {
						const meta = fileMetaList && fileMetaList[idx];
						if (meta && meta.fileType === 'video') return fp;
						try {
							return await compressImageForUpload(fp, {
								qualitySmall: 75,
								qualityLarge: 50
							});
						} catch (e) {
							return fp;
						}
					})
				);

				const hasVideo = (fileMetaList || []).some(meta => meta && meta.fileType === 'video');
				const uploadTask = this.$image.uploadMultiple('/local-file/upload/batch', compressedPaths, {
					path: this.uploadPath,
					sourceType: this.sourceType,
					createVideoCover: hasVideo
				}, {
					continueOnError: true,
					loadingText: `上传中(0/${filePaths.length})...`,
					showLoading: !this.silentUpload,
					timeout: 45000
				});
				const result = await Promise.race([
					uploadTask,
					new Promise((_, reject) => { uploadTimeoutId = setTimeout(() => reject(new Error('upload timeout')), 50000); })
				]);

				let quotaExceeded = false;
				const successfulUploads = [];
				const isQuotaError = (obj) => {
					if (!obj) return false;
					const code = obj.code || (obj.error && obj.error.code);
					const message = obj.message || (obj.error && obj.error.message) || '';
					if (code === 7030 || code === 7023 || code === 7022) return true;
					if (typeof message !== 'string') return false;
					return message.includes('存储空间不足') || message.includes('云空间') || message.includes('配额');
				};

				const getUploadData = (response) => {
					if (!response) return null;
					const payload = response.data !== undefined ? response.data : response;
					if (Array.isArray(payload)) return payload[0] || null;
					if (typeof payload === 'string') return { filePath: payload };
					if (payload && Array.isArray(payload.data)) return payload.data[0] || null;
					if (payload && payload.data && typeof payload.data === 'object') return payload.data;
					if (payload && typeof payload === 'object') return payload;
					return null;
				};
				const getUploadedPath = (data) => {
					if (!data) return '';
					// 新上传以服务端解析的存储绝对地址为准，避免把相对路径误补成本地 API 域名。
					const absoluteUrl = [data.fileUrl, data.url].find(value => typeof value === 'string' && /^https?:\/\//i.test(value));
					return absoluteUrl || data.filePath || data.path || data.fileUrl || data.url || '';
				};
				const getUploadedDocId = (data) => {
					if (!data) return null;
					return data.docId || data.documentId || data.fileId || data.id || null;
				};

				// 上传期间旧项可删除、媒体可排序；响应只能按本轮行 UUID 回写，不能按旧下标覆盖。
				uploadRows.forEach((uploadedRow, index) => {
					const item = result && Array.isArray(result.data) ? result.data[index] : null;
					const target = this.selectedFiles.find(file => file.uuid === uploadedRow.uuid);
					if (!target) return;
					const response = item && item.data;
					const responseOk = response && response.success !== false &&
						(response.code == null || Number(response.code) === 200);
					const first = getUploadData(response);
					if (item && item.success && item.data && responseOk && first && getUploadedPath(first)) {
						const meta = fileMetaList && fileMetaList[index] ? fileMetaList[index] : {};
						const uploadedPath = getUploadedPath(first);
						const currentPreviewUrl = target.url;
						const serverUrl = /^https?:\/\//i.test(uploadedPath)
							? uploadedPath : (this.buildDisplayUrl(uploadedPath) || currentPreviewUrl || '');
						const filePath = uploadedPath || '';
						const docId = getUploadedDocId(first);
						target.url = serverUrl;
						target.filePath = filePath;
						target.docId = docId;
						target.pendingUpload = false;
						target.failed = false;
						const serverCoverUrl = first.coverUrl || first.thumbUrl || first.videoCoverUrl || '';
						// 临时 wxfile 封面仅供本地预览，保存引用只能使用服务端确实返回的封面。
						target.referenceCoverUrl = serverCoverUrl;
						target.thumbUrl = serverCoverUrl || meta.thumbTempFilePath || '';
						target.coverUrl = serverCoverUrl;
						target.rawData = item.data;
						successfulUploads.push(target);
					} else {
						target.pendingUpload = false;
						target.failed = true;
						if (!quotaExceeded && this.onQuotaExceeded && isQuotaError(item && (item.error ||
							item.data))) {
							quotaExceeded = true;
						}
						console.error(`文件 ${index + 1} 上传失败:`, item && item.error);
						uni.showToast({
							title: `第 ${index + 1} 个文件上传失败`,
							icon: "none"
						});
					}
				});

				if (quotaExceeded && this.onQuotaExceeded) {
					try {
						this.onQuotaExceeded();
					} catch (e) {
						console.error('onQuotaExceeded 处理失败:', e);
					}
				}

				if (successfulUploads.length > 0) {
					if (!this.silentUpload) {
						const videoCount = successfulUploads.filter(f => f.fileType === 'video').length;
						const imageCount = successfulUploads.length - videoCount;
						let msg = '成功上传 ';
						if (imageCount > 0) msg += `${imageCount} 张图片`;
						if (imageCount > 0 && videoCount > 0) msg += '、';
						if (videoCount > 0) msg += `${videoCount} 个视频`;
						uni.showToast({
							title: msg,
							icon: "success",
							duration: 2000
						});
					}
				}
				this.emitCompletedMedia();

			} catch (error) {
				console.error('上传失败:', error);
				uploadRows.forEach(uploadedRow => {
					const target = this.selectedFiles.find(file => file.uuid === uploadedRow.uuid);
					if (target) { target.pendingUpload = false; target.failed = true; }
				});
				uni.showToast({
					title: "上传失败",
					icon: "none"
				});
				this.$emit('error', error);
				this.emitCompletedMedia();
			} finally {
				if (uploadTimeoutId !== null) clearTimeout(uploadTimeoutId);
				this.isUploading = false;
			}
		},

		handleChange(files, list) {
			console.log('handleChange', files, list);
		},

		handleDelete(files, list) {
			if (files && files.length > 0) {
				const deletedFile = files[0];
				const deletedPath = deletedFile.url || deletedFile.path;
				const deletedIndex = this.selectedFiles.findIndex(item =>
					(deletedFile.uuid && item.uuid === deletedFile.uuid) || (deletedPath && item.localPath === deletedPath));
				if (deletedIndex !== -1) {
					this.removeFile(deletedIndex);
				}
			}
		},

		removeFile(index) {
			if (index >= 0 && index < this.selectedFiles.length) {
				const removedFile = this.selectedFiles[index];
				this.selectedFiles.splice(index, 1);
				this.clearImagePreviewState(removedFile.uuid);
				if (this.$refs.uUploadRef) {
					const currentFiles = this.$refs.uUploadRef.lists || [];
					const fileToRemove = currentFiles.find(file =>
						file.url === removedFile.url
					);
					if (fileToRemove) {
						this.$refs.uUploadRef.removeFile(fileToRemove);
					}
				}
				this.$emit('remove', index, removedFile);
				this.$emit('delete', index, removedFile);
				this.emitCompletedMedia(true);
				uni.showToast({
					title: "图片已删除",
					icon: "success",
					duration: 1500
				});
			}
		},

		clearFiles() {
			this.selectedFiles = [];
			this.imagePreviewStates = {};
			if (this.$refs.uUploadRef) {
				this.$refs.uUploadRef.clear();
			}
			this.emitCompletedMedia(true);
		},

		getFiles() {
			return this.selectedFiles;
		},

		addFiles(files) {
			const incoming = Array.isArray(files) ? files : [files];
			this.selectedFiles = [...this.selectedFiles, ...incoming.filter(Boolean).map(file => this.normalizeExistingMedia(file))];
			this.emitCompletedMedia();
		}
	}
};
</script>

<style scoped>
.preview-manual-video { width: 100%; height: 65vh; }
.custom-uploader {
	position: relative;
	display: flex;
	flex-direction: column;
	align-items: center;
	gap: 10px;
}

.thumbnail-container {
	width: 100%;
	display: flex;
	flex-wrap: wrap;
	justify-content: flex-start;
	gap: 10px;
	margin-top: 10px;
}

.thumbnail-item-wrapper {
	width: 160rpx;
	height: 160rpx;
	flex-shrink: 0;
}

.thumbnail-item-wrapper.dragging-wrapper {
	z-index: 1000;
}

.placeholder {
	width: 100%;
	height: 100%;
	border-radius: 8px;
	background-color: rgba(0, 122, 255, 0.15);
	border: 2px dashed #007AFF;
	box-sizing: border-box;
}

.thumbnail-item {
	position: relative;
	width: 130rpx;
	height: 130rpx;
	border-radius: 8px;
	overflow: hidden;
	background-color: #f5f5f5;
	transition: transform 0.15s ease, opacity 0.15s ease;
}

.thumbnail-item.dragging {
	transform: scale(1.08);
	opacity: 0.9;
	box-shadow: 0 8rpx 24rpx rgba(0, 0, 0, 0.3);
	z-index: 9999 !important;
	position: relative;
}

.preview-image {
	width: 100%;
	height: 100%;
	object-fit: cover;
}
.image-load-error {
	width: 100%;
	height: 100%;
	box-sizing: border-box;
	padding: 12rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	background: #fff;
	color: #65738b;
	font-size: 22rpx;
	text-align: center;
}
.image-load-error--full {
	min-height: 360rpx;
	font-size: 28rpx;
}

.preview-video-placeholder {
	width: 100%;
	height: 100%;
	background: #222;
}

.remove-btn {
	position: absolute;
	top: 2px;
	right: 2px;
	background: rgba(0, 0, 0, 0.6);
	color: white;
	border-radius: 50%;
	width: 24px;
	height: 24px;
	text-align: center;
	line-height: 24px;
	font-size: 12px;
	cursor: pointer;
	z-index: 10;
}

.add-more-btn {
	width: 130rpx;
	height: 130rpx;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	gap: 6rpx;
	border: 1px dashed #007AFF;
	border-radius: 12rpx;
	color: #007AFF;
	text-align: center;
	background-color: #f5f9ff;
	cursor: pointer;
}

.add-official-icon {
	display: block;
}

.empty-large-btn {
	width: 130rpx;
	height: 130rpx;
	border-radius: 12rpx;
	background: #F7F8FA;
	border: 1rpx dashed #d8d8d8;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	box-sizing: border-box;
}

.empty-large-text {
	font-size: 24rpx;
	color: #999;
	white-space: pre-line;
	text-align: center;
	line-height: 1.3;
}

.add-more-btn:active {
	background-color: #f0f0f0;
}

.video-indicator {
	position: absolute;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
	display: flex;
	align-items: center;
	justify-content: center;
	background: linear-gradient(to bottom, rgba(0, 0, 0, 0.08), rgba(0, 0, 0, 0.3));
	border-radius: 8px;
}

.play-icon {
	color: #fff;
	font-size: 28rpx;
	width: 48rpx;
	height: 48rpx;
	line-height: 48rpx;
	text-align: center;
	border-radius: 999rpx;
	background: rgba(0, 0, 0, 0.5);
	border: 1rpx solid rgba(255, 255, 255, 0.7);
	text-shadow: 0 1px 2px rgba(0, 0, 0, 0.4);
}

.uploading-mask {
	position: absolute;
	top: 0;
	left: 0;
	width: 100%;
	height: 100%;
	display: flex;
	align-items: center;
	justify-content: center;
	background: rgba(0, 0, 0, 0.35);
	border-radius: 8px;
}
.upload-failed-mask {
	pointer-events: none;
	background: rgba(255, 255, 255, 0.8);
	color: #b64b4b;
}

.uploading-text {
	color: #fff;
	font-size: 22rpx;
}

.preview-modal {
	position: fixed;
	top: 0;
	left: 0;
	right: 0;
	bottom: 0;
	background: rgba(0, 0, 0, 0.95);
	z-index: 99999;
	display: flex;
	align-items: center;
	justify-content: center;
	animation: fadeIn 0.2s ease-out;
}

@keyframes fadeIn {
	from {
		opacity: 0;
	}

	to {
		opacity: 1;
	}
}

.preview-content {
	width: 100%;
	height: 100%;
	display: flex;
	flex-direction: column;
}

.preview-header {
	position: absolute;
	top: 0;
	left: 0;
	right: 0;
	display: flex;
	justify-content: space-between;
	align-items: center;
	padding: 20rpx 30rpx;
	background: linear-gradient(to bottom, rgba(0, 0, 0, 0.6), transparent);
	z-index: 10;
}

.preview-counter {
	color: #fff;
	font-size: 28rpx;
}

.preview-actions {
	display: flex;
	align-items: center;
	gap: 20rpx;
}

.action-btn {
	color: #fff;
	font-size: 36rpx;
	width: 60rpx;
	height: 60rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	background: rgba(255, 255, 255, 0.2);
	border-radius: 50%;
}

.close-btn {
	color: #fff;
	font-size: 36rpx;
	width: 60rpx;
	height: 60rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	background: rgba(255, 255, 255, 0.2);
	border-radius: 50%;
}

.preview-swiper {
	flex: 1;
	width: 100%;
	height: 100%;
}

.swiper-item-container {
	width: 100%;
	height: 100%;
	display: flex;
	align-items: center;
	justify-content: center;
	overflow: hidden;
}

.preview-image-full {
	max-width: 100%;
	max-height: 100%;
	object-fit: contain;
	transition: transform 0.2s ease;
}

.preview-footer {
	position: absolute;
	bottom: 50rpx;
	left: 0;
	right: 0;
	display: flex;
	justify-content: center;
	gap: 120rpx;
	padding: 20rpx 0;
	background: linear-gradient(to top, rgba(0, 0, 0, 0.6), transparent);
	z-index: 10;
}

.nav-btn {
	color: #fff;
	font-size: 80rpx;
	width: 80rpx;
	height: 80rpx;
	display: flex;
	align-items: center;
	justify-content: center;
	background: rgba(255, 255, 255, 0.2);
	border-radius: 50%;
}

.play-btn {
	position: absolute;
	top: 50%;
	left: 50%;
	transform: translate(-50%, -50%);
	width: 32rpx;
	height: 32rpx;
	border-radius: 50%;
	background: rgba(0, 0, 0, 0.5);
	display: flex;
	align-items: center;
	justify-content: center;
}

/* 三角形 */
.play-btn::after {
	content: '';
	width: 0;
	height: 0;
	border-style: solid;
	border-width: 9rpx 0 9rpx 15rpx;
	border-color: transparent transparent transparent #ffffff;
	margin-left: 4rpx;
}
</style>
