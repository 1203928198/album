<template>
	<view class="custom-uploader" :class="{ 'align-left': emptyButtonAlign === 'left' }">
		<!-- 隐藏的 u-upload 组件 -->
		<u-upload ref="uUploadRef" :action="''" :auto-upload="false"
			:max-count="maxSelectable == null ? 9999 : maxSelectable" @change="handleChange" @delete="handleDelete"
			style="display: none;"></u-upload>

		<!-- 空状态：大按钮（仅在启用 emptyLargeButton 且未选择任何文件时显示） -->
		<view v-if="showEmptyLargeButton" class="empty-large-btn" @click="handleChoose">
			<u-icon name="plus" size="44" color="#999" />
			<view v-if="selectedFiles.length === 0" class="empty-large-text">{{ emptyButtonText }}</view>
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
					<!-- #ifdef APP-PLUS -->
					<image v-if="getThumbnailUrl(file) && (!file._appPreviewPending || file._appPreviewUrl || file.thumbUrl)"
						:src="getThumbnailUrl(file)" mode="aspectFill" class="preview-image" :data-index="index"
						@error="handleThumbnailLoadError"></image>
					<view v-else class="preview-video-placeholder"></view>
					<!-- #endif -->
					<!-- #ifndef APP-PLUS -->
					<image v-if="file.fileType !== 'video' || file.thumbUrl" :src="getThumbnailUrl(file)"
						mode="aspectFill" class="preview-image" lazy-load webp="true" :data-index="index"
						@error="handleThumbnailLoadError"></image>
					<view v-else class="preview-video-placeholder"></view>
					<!-- #endif -->
					<!-- 静默上传时不显示「上传中」遮罩 -->
					<view v-if="file.pendingUpload && !silentUpload" class="uploading-mask">
						<text class="uploading-text">上传中</text>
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
				<u-icon name="plus" size="42" color="#999" />
				<view v-if="selectedFiles.length === 0" class="empty-large-text">{{ emptyButtonText }}</view>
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
						<video v-if="file.fileType === 'video' && currentPreviewIndex === index" :src="getVideoPlaybackUrl(file)" :poster="file.thumbUrl || file.coverUrl" :autoplay="false" :controls="true" :show-fullscreen-btn="true" object-fit="contain" class="preview-video" />
                            <image v-else-if="file.fileType !== 'video'" :src="getPreviewUrl(file)" mode="widthFix" class="preview-image-full"
								:style="{ transform: `scale(${previewScale})` }" :show-menu-by-longpress="true"></image>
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
	getVideoPosterUrl
} from '@/utils/imageUrl.js';
import {
	compressImageForUpload
} from '@/utils/imageCompress';
// #ifdef APP-PLUS
import { createAppPublishPreviewQueue, isAppPreviewLocalPath } from '@/utils/appPublishPreview.js';
// #endif
import {
	ensurePhotoPickerPermission,
	guardLimitedPhotoAccess,
	openAppPermissionSettings
} from '@/utils/photoPermission';

// 生成唯一ID，保证key绝对稳定
const generateUUID = () => {
	return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, function (c) {
		const r = Math.random() * 16 | 0;
		const v = c === 'x' ? r : (r & 0x3 | 0x8);
		return v.toString(16);
	});
};

const LAST_PUBLISH_MEDIA_MARKER_KEY = '__album_last_publish_media_marker__';
const LAST_PUBLISH_MEDIA_MARKER_MAX_AGE = 24 * 60 * 60 * 1000;

export default {
	name: 'CustomUploader',
	props: {
		uploadPath: {
			type: String,
			default: 'images/avatar'
		},
        emitPending: { type: Boolean, default: true },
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
		emptyButtonText: {
			type: String,
			default: '选择图片'
		},
		emptyButtonAlign: {
			type: String,
			default: 'center'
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
			previousFilesLength: 0,
			
		};
	},
	// #ifdef APP-PLUS
	mounted() { this.resumeAppPreviewTasks(); },
	beforeDestroy() { this.stopAppPreviewTasks(true); },
	// #endif
	computed: {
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
		selectedFiles: {
			handler(newVal, oldVal) {
				const currentLength = newVal.length;
				const previousLength = this.previousFilesLength;

				if (!oldVal) {
					this.previousFilesLength = currentLength;
					return;
				}

				if (this._syncingFromExisting) {
					this.previousFilesLength = currentLength;
					return;
				}

				if (currentLength > previousLength) {
                    if (this.emitPending || !newVal.some(file => file.pendingUpload)) this.$emit('success', newVal);
				} else if (currentLength < previousLength) {
					this.$emit('success', newVal, true);
				}

				this.previousFilesLength = currentLength;
			},
			deep: true,
			immediate: true
		},
		existingImages: {
			immediate: true,
			handler(newVal) {
				if (this._syncingFromExisting) return
				if (this._skipNextExistingWatch) {
					this._skipNextExistingWatch = false
					return
				}
				const incoming = newVal && newVal.length > 0 ? newVal : []
				const currentKeys = new Set((this.selectedFiles || []).map(f => {
					if (!f) return ''
					if (f.docId) return 'doc:' + f.docId
					if (f.filePath) return 'path:' + f.filePath
					return ''
				}).filter(Boolean))
				const incomingKeys = incoming.map(img => {
					if (!img) return ''
					const d = typeof img === 'object' ? img.docId : null
					const p = typeof img === 'object' ? (img.filePath || img.url || '') : (typeof img === 'string' ? img : '')
					if (d) return 'doc:' + d
					if (p) return 'path:' + p
					return ''
				}).filter(Boolean)
				const allMatch = incomingKeys.length === currentKeys.size &&
					incomingKeys.every(k => currentKeys.has(k))
				if (allMatch && this.selectedFiles.length > 0) {
					return
				}
				this._syncingFromExisting = true
				try {
					this.selectedFiles = incoming.map(img => {
						if (img && typeof img === 'object') {
							return {
								uuid: generateUUID(),
								url: img.url ? img.url : this.buildDisplayUrl(img.filePath || ''),
								displayUrl: img.url ? img.url : this.buildDisplayUrl(img.filePath || ''),
								filePath: img.filePath || '',
								docId: img.docId || null,
								thumbUrl: img.thumbUrl || '',
								fileType: img.fileType || 'image',
								pendingUpload: false
							}
						}
						return {
							uuid: generateUUID(),
							url: this.buildDisplayUrl(img),
							displayUrl: this.buildDisplayUrl(img),
							filePath: typeof img === 'string' ? img : '',
							docId: null,
							fileType: 'image',
							pendingUpload: false
						}
					})
					// #ifdef APP-PLUS
					this.startAppPreviewTasks();
					// #endif
				} finally {
					const self = this
					this.$nextTick(() => { self._syncingFromExisting = false })
				}
			}
		}
	},
	methods: {
		// #ifdef APP-PLUS
		startAppPreviewTasks() {
			if (this._appPreviewsPaused || this._appPreviewsDisposed) return;
			if (!this._appPreviewQueue) {
				this._appPreviewQueue = createAppPublishPreviewQueue((job, path) => {
					const file = this.selectedFiles.find(item => item.uuid === job.id && item.localPath === job.source);
					if (!file || this._appPreviewsPaused || this._appPreviewsDisposed) return;
					this.$set(file, '_appPreviewPending', false);
					if (path) this.$set(file, '_appPreviewUrl', path);
				});
			}
			this.selectedFiles.forEach(file => {
				if (!file._appPreviewUrl && this._appPreviewQueue.enqueue(file)) this.$set(file, '_appPreviewPending', true);
			});
		},
		resumeAppPreviewTasks() {
			if (this._appPreviewsDisposed) return;
			this._appPreviewsPaused = false;
			if (this._appPreviewQueue) this._appPreviewQueue.resume();
			this.startAppPreviewTasks();
			this.selectedFiles.forEach(file => {
				if (file.fileType === 'video' && !this.getAppThumbnailUrl(file)) this.handleAppThumbnailError(file);
			});
		},
		stopAppPreviewTasks(dispose = false) {
			this._appPreviewsPaused = true;
			this._appPreviewsDisposed = this._appPreviewsDisposed || dispose;
			if (this._appPreviewQueue) this._appPreviewQueue[dispose ? 'dispose' : 'pause']();
			Object.values(this._appPosterTimers || {}).forEach(clearTimeout);
			this._appPosterTimers = {};
			this.selectedFiles.forEach(file => {
				if (file._appPreviewPending) this.$set(file, '_appPreviewPending', false);
			});
		},
		getAppThumbnailUrl(file) {
			const failed = file._appFailedPreviewUrls || [];
			const server = this.getDisplayMediaUrl(file.serverUrl || file.filePath);
			const serverPoster = server && !isAppPreviewLocalPath(server) ? getVideoPosterUrl(server, uploadUrl) : '';
			const candidates = file.fileType === 'video'
				? [file._appPreviewUrl, file._appPosterUrl, file.thumbUrl, file.coverUrl, serverPoster]
				: [file._appPreviewUrl, file.thumbUrl, file.localPath, file.serverUrl, file.filePath, file.url];
			return candidates.map(value => this.getDisplayMediaUrl(value))
				.find(url => url && !failed.includes(url)) || '';
		},
		handleAppThumbnailError(file) {
			const url = this.getAppThumbnailUrl(file);
			this.$set(file, '_appFailedPreviewUrls', (file._appFailedPreviewUrls || []).concat(url).filter(Boolean));
			if (file.fileType !== 'video' || this.getAppThumbnailUrl(file)) return;
			const tries = file._appPosterTries || 0;
			if (tries >= 3 || this._appPreviewsPaused || this._appPreviewsDisposed) return;
			const poster = [file.coverUrl, file.thumbUrl, getVideoPosterUrl(file.serverUrl || file.filePath, uploadUrl)]
				.map(value => this.getDisplayMediaUrl(value)).find(value => /^https?:\/\//i.test(value));
			if (!poster) return;
			if (!this._appPosterTimers) this._appPosterTimers = {};
			if (this._appPosterTimers[file.uuid]) return;
			this.$set(file, '_appPosterTries', tries + 1);
			this._appPosterTimers[file.uuid] = setTimeout(() => {
				delete this._appPosterTimers[file.uuid];
				if (this._appPreviewsPaused || this._appPreviewsDisposed || !this.selectedFiles.includes(file)) return;
				// 签名链接保持原样；其他封面避开首次 404 的缓存。
				const retry = /[?&](?:token|sign|signature|x-amz-[^=]*|x-oss-[^=]*)=/i.test(poster)
					? poster : poster.split('#')[0] + (poster.includes('?') ? '&' : '?') + '_preview=' + Date.now();
				this.$set(file, '_appFailedPreviewUrls', (file._appFailedPreviewUrls || []).filter(value => value !== retry));
				this.$set(file, '_appPosterUrl', retry);
			}, [1500, 3000, 6000][tries]);
		},
		// #endif
		isLocalMediaUrl(value) {
			if (!value || typeof value !== 'string') return false;
			const s = value.trim();
			// #ifdef APP-PLUS
			if (isAppPreviewLocalPath(s)) return true;
			// #endif
			return /^(wxfile|file|blob):\/\//i.test(s) ||
				/^https?:\/\/tmp\//i.test(s) ||
				/^\/(tmp|var|private|storage|sdcard)\//i.test(s);
		},

		getDisplayMediaUrl(value) {
			if (!value) return '';
			if (typeof value !== 'string') return '';
			const s = value.trim();
			if (!s) return '';
			if (this.isLocalMediaUrl(s)) return s;
			return this.buildDisplayUrl(s) || s;
		},

		getLocalMediaUrl(...values) {
			for (const value of values) {
				if (this.isLocalMediaUrl(value)) return value.trim();
			}
			return '';
		},

		handleThumbnailLoadError(e) {
			const index = Number(e && e.currentTarget && e.currentTarget.dataset ? e.currentTarget.dataset.index : -1);
			const file = index >= 0 ? this.selectedFiles[index] : null;
			if (!file) return;
			// #ifdef APP-PLUS
			this.handleAppThumbnailError(file);
			return;
			// #endif
			if (file.fileType === 'video') {
				// 视频封面由后端异步生成，首次加载可能尚未就绪：延迟 1.5s 换缓存参数重试一次
				if (file._posterRetried) return;
				file._posterRetried = true;
				const poster = getVideoPosterUrl(file.serverUrl || file.filePath, uploadUrl);
				if (!poster) return;
				const uuid = file.uuid;
				setTimeout(() => {
					const target = this.selectedFiles.find(item => item.uuid === uuid);
					if (target) {
						target.thumbUrl = poster + (poster.includes('?') ? '&' : '?') + 't=' + Date.now();
					}
				}, 1500);
				return;
			}
			const originalUrl = this.getDisplayMediaUrl(file.localPath || file.serverUrl || file.filePath ||
				file.url || file.displayUrl);
			if (!originalUrl || file.thumbUrl === originalUrl) return;
			// 部分旧资源没有缩略图接口，失败后立即改用原图，确保编辑回显不留空白。
			file.thumbUrl = originalUrl;
			file.displayUrl = originalUrl;
		},

		getThumbnailUrl(file) {
			if (!file) return '';
			// #ifdef APP-PLUS
			return this.getAppThumbnailUrl(file);
			// #endif
			// 图片封面优先用本地临时图（wxfile）：上传完成瞬间 src 不切换，避免
			// <image> 从本地切到服务端 URL 而重载闪烁。本地图此次会话内仍有效，
			// 仅在本地不可用时兜底服务端原图/缩略图。视频必须用缩略图/封面。
			if (file.fileType !== 'video') {
				const localUrl = this.getLocalMediaUrl(file.localPath, file.url, file.displayUrl);
				if (localUrl) return localUrl;
				const serverUrl = this.getDisplayMediaUrl(file.serverUrl || file.filePath);
				if (serverUrl) return serverUrl;
				return this.getDisplayMediaUrl(file.thumbUrl || file.displayUrl || file.url || file.filePath);
			}
			if (file.fileType === 'video') {
				return this.getDisplayMediaUrl(file.thumbUrl || file.coverUrl || file.displayUrl || file.url ||
					file.localPath || file.serverUrl || file.filePath);
			}
			return this.getDisplayMediaUrl(file.thumbUrl || file.displayUrl || file.url || file.localPath ||
				file.serverUrl || file.filePath);
		},

		getPreviewUrl(file) {
			if (!file) return '';
			if (file.fileType === 'video') {
				return this.getDisplayMediaUrl(file.thumbUrl || file.coverUrl || file.displayUrl || file.url ||
					file.localPath || file.serverUrl || file.filePath);
			}
			// 图片预览优先本地临时图：上传完成瞬间 src 不切换，避免重载闪烁；
			// 服务端原图仅兜底（本地不可用时）。
			const localUrl = this.getLocalMediaUrl(file.localPath, file.url, file.displayUrl);
			if (localUrl) return localUrl;
			const serverUrl = this.getDisplayMediaUrl(file.serverUrl || file.filePath);
			if (serverUrl) return serverUrl;
			return this.getDisplayMediaUrl(file.displayUrl || file.filePath || file.thumbUrl);
		},
		getVideoPlaybackUrl(file) {
			if (!file || file.fileType !== 'video') return '';
			return this.getLocalMediaUrl(file.localPath, file.url) || this.getDisplayMediaUrl(file.serverUrl || file.filePath || file.url || file.displayUrl);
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
			if (from === to) return;
			const newFiles = [...this.selectedFiles];
			const element = newFiles.splice(from, 1)[0];
			newFiles.splice(to, 0, element);
			this.selectedFiles = newFiles;
			// 拖拽排序后同步顺序给父级：selectedFiles watch 只在长度变化时触发 success，
			// 排序不改长度不会触发，父级 product.imageList/detailList 仍是旧顺序 → 发布后
			// 顺序未生效。此处主动 emit success(newFiles) 让父级按新顺序重建主图/详情图。
			this.$emit('success', newFiles);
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
				// 小程序单次最多 9；App 取消数量上限，单次可多选
				let count = this.isAppPlusRuntime() ? 99 : 9;
				if (this.maxSelectable !== null) {
					count = this.maxSelectable - this.selectedFiles.length;
					count = Math.min(count, this.isAppPlusRuntime() ? 99 : 9);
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
				if (error && error.code === 'PHOTO_PERMISSION_DENIED') {
					this.showPhotoPermissionRequired();
					return;
				}
				if (this.isGalleryCancelError(error)) return;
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
			if (this.isAppPlusRuntime()) return this.chooseAppMediaFiles(count, 'image');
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
			if (this.isAppPlusRuntime()) return this.chooseAppMediaFiles(1, 'video');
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
			if (this.isAppPlusRuntime()) return this.chooseAppMediaFiles(count, 'none');
			return new Promise((resolve, reject) => {
				uni.chooseMedia({
					count,
					mediaType: ['mix'],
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
		isAppPlusRuntime() {
			// #ifdef APP-PLUS
			return typeof plus !== 'undefined' && plus.gallery && typeof plus.gallery.pick === 'function';
			// #endif
			return false;
		},
		readLastPublishMediaPaths() {
			try {
				const marker = uni.getStorageSync(LAST_PUBLISH_MEDIA_MARKER_KEY);
				const publishedAt = Number(marker && marker.publishedAt);
				if (publishedAt > 0 && Date.now() - publishedAt > LAST_PUBLISH_MEDIA_MARKER_MAX_AGE) {
					this.clearLastPublishMediaPaths();
					return [];
				}
				const paths = marker && Array.isArray(marker.mediaPaths) ? marker.mediaPaths : [];
				return paths.filter(path => typeof path === 'string' && path.trim());
			} catch (e) {
				return [];
			}
		},
		clearLastPublishMediaPaths() {
			try {
				uni.removeStorageSync(LAST_PUBLISH_MEDIA_MARKER_KEY);
			} catch (e) {
				// 标记清理失败不应影响选图。
			}
		},
		saveLastPublishMediaPaths(paths) {
			// App 相册的 selected 参数只接受本地媒体路径。上传成功后立即保存，
			// 不要求用户必须再点击“发布”才产生相册勾选标记。
			if (!this.isAppPlusRuntime()) return;
			const mediaPaths = (Array.isArray(paths) ? paths : [])
				.map(path => String(path || '').trim())
				.filter(Boolean)
				.slice(0, 30);
			try {
				if (!mediaPaths.length) return;
				uni.setStorageSync(LAST_PUBLISH_MEDIA_MARKER_KEY, {
					mediaPaths,
					publishedAt: Date.now()
				});
			} catch (e) {
				console.warn('保存相册已上传媒体标记失败:', e);
			}
		},
		showPhotoPermissionRequired() {
			uni.showModal({
				title: '需要相册权限',
				content: '请在系统设置中允许本应用访问照片和视频，然后重试。',
				cancelText: '取消',
				confirmText: '去设置',
				success: (res) => {
					if (res.confirm) openAppPermissionSettings();
				}
			});
		},
		canonicalMediaPath(path) {
			return String(path || '').trim().split('?')[0].replace(/^file:\/\//i, '').replace(/\\/g, '/');
		},
		isGalleryCancelError(error) {
			const text = String(error && (error.errMsg || error.message || error.code) || error || '').toLowerCase();
			const code = error && Number(error.code);
			return code === -2 || code === 2 || /cancel|canceled|cancelled|user.?back|abort|close|取消|返回|关闭/.test(text);
		},
		chooseAppMediaFiles(count, filter = 'image') {
			return new Promise((resolve, reject) => {
				// #ifdef APP-PLUS
				ensurePhotoPickerPermission(filter).then((hasPermission) => {
					if (!hasPermission) {
						reject({ errMsg: 'gallery:fail permission denied', code: 'PHOTO_PERMISSION_DENIED' });
						return;
					}
					const markerPaths = this.readLastPublishMediaPaths();
					// 只有与当前选择器类型相符的媒体才预选，避免图片选择器收到视频路径。
					const selected = markerPaths.filter(path => filter === 'none' || this.inferFileType({ path }) === filter).slice(0, 30);
					const requestedCount = Math.max(1, Number(count) || 1);
					const maximum = Math.max(requestedCount, selected.length + requestedCount);
					plus.gallery.pick((result) => {
						const rawFiles = result && Array.isArray(result.files)
							? result.files
							: (typeof result === 'string' ? [result] : []);
						const markerSet = new Set(markerPaths.map(path => this.canonicalMediaPath(path)));
						const tempFiles = rawFiles
							.filter(path => !markerSet.has(this.canonicalMediaPath(path)))
							.map(path => ({
								tempFilePath: path,
								fileType: this.inferFileType({ path })
							}));
						// 发布标记有效期内持续保留；下次打开原生相册会维持系统的勾选状态。
						resolve({ tempFiles });
					}, (error) => {
						const errMsg = String(error && (error.errMsg || error.message) || error || '');
						if (/permission|authorize|access|权限/i.test(errMsg)) {
							reject({ errMsg, code: 'PHOTO_PERMISSION_DENIED' });
							return;
						}
						reject(error);
					}, {
						filter,
						multiple: true,
						maximum,
						selected,
						system: false,
						filename: '_doc/gallery/',
						permissionAlert: true,
						onmaxed: () => uni.showToast({ title: `最多只能选择 ${count} 个文件`, icon: 'none' })
					});
				}).catch(reject);
				// #endif
				// #ifndef APP-PLUS
				reject(new Error('App 相册选择器不可用'));
				// #endif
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
				// 小程序单次最多 9；App 取消数量上限
				let count = this.isAppPlusRuntime() ? 99 : 9;
				if (this.maxSelectable !== null) {
					count = this.maxSelectable - this.selectedFiles.length;
					count = Math.min(count, this.isAppPlusRuntime() ? 99 : 9);
				}
				
				let res;
				
				// App 固定直接打开 5+ 原生相册；不再在取消/失败后弹出“选择图片/选择视频”。
				if (this.isAppPlusRuntime()) {
					res = await this.chooseAppMediaFiles(count, 'none');
				}
				// 优先使用 chooseMedia（支持图片和视频混合选择）
				else if (typeof uni.chooseMedia === 'function') {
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
				if (error && error.code === 'PHOTO_PERMISSION_DENIED') {
					this.showPhotoPermissionRequired();
					return;
				}
				// 用户从原生相册返回/取消不是错误，不弹“打开相册失败”。不同
				// Android ROM 和 iOS 版本返回的文案并不统一，统一按取消语义判断。
				if (this.isGalleryCancelError(error)) return;
				if (!error || !error.errMsg || !error.errMsg.includes('cancel')) {
					uni.showToast({
						title: '打开相册失败',
						icon: "none"
					});
				}
			}
		},

		async uploadFiles(filePaths, fileMetaList) {
			if (this.isUploading) return;
			this.isUploading = true;

			const startIndex = this.selectedFiles.length;
			filePaths.forEach((fp, idx) => {
				const meta = fileMetaList && fileMetaList[idx] ? fileMetaList[idx] : {};
				const isVideo = meta.fileType === 'video';
				this.selectedFiles.push({
					uuid: generateUUID(),
					url: isVideo && meta.thumbTempFilePath ? meta.thumbTempFilePath : fp,
					displayUrl: isVideo && meta.thumbTempFilePath ? meta.thumbTempFilePath : fp,
					filePath: '',
					docId: null,
					pendingUpload: true,
					fileType: meta.fileType || 'image',
					thumbUrl: meta.thumbTempFilePath || '',
					localPath: fp
				});
			});

			try {
				this.$emit('start');
				// #ifdef APP-PLUS
				this.startAppPreviewTasks();
				// #endif

				const compressedPaths = await Promise.all(
					filePaths.map(async (fp, idx) => {
						const meta = fileMetaList && fileMetaList[idx];
						if (meta && meta.fileType === 'video') return fp;
						try {
							// #ifdef MP-WEIXIN
							return await compressImageForUpload(fp, {
								mediaType: 'image',
								qualitySmall: 75,
								qualityLarge: 50
							});
							// #endif
							
							// #ifndef MP-WEIXIN
							return fp;
							// #endif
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
					new Promise((_, reject) => setTimeout(() => reject(new Error('upload timeout')), 50000))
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
					return data.filePath || data.fileUrl || data.url || data.path || '';
				};
				const getUploadedDocId = (data) => {
					if (!data) return null;
					return data.docId || data.documentId || data.fileId || data.id || null;
				};

				const uploadResults = Array.isArray(result)
					? result
					: (result && Array.isArray(result.data)
						? result.data
						: (result && result.data && Array.isArray(result.data.data) ? result.data.data : []));
				if (uploadResults.length === 0) {
					throw new Error((result && result.message) || '上传服务未返回文件结果');
				}

				uploadResults.forEach((item, index) => {
					const targetIndex = startIndex + index;
					const response = item && item.data;
					const responseCode = response && response.code;
					const responseOk = response && response.success !== false &&
						(responseCode == null || Number(responseCode) === 0 || Number(responseCode) === 200);
					const first = getUploadData(response);
					if (item.success && item.data && responseOk && first) {
						const meta = fileMetaList && fileMetaList[index] ? fileMetaList[index] : {};
						const uploadedPath = getUploadedPath(first);
						const currentPreviewUrl = this.selectedFiles[targetIndex] && this.selectedFiles[targetIndex].url;
						const serverUrl = this.buildDisplayUrl(uploadedPath) || currentPreviewUrl || '';
						const filePath = uploadedPath || '';
						const docId = getUploadedDocId(first);
						if (this.selectedFiles[targetIndex]) {
							// 图片封面上传完成瞬间须保持本地临时图（getThumbnailUrl 本地优先），
							// 故此处不改写 url/displayUrl——否则 <image> 从本地切到服务端 URL
							// 重载而产生"闪一下"。仅更新服务端字段供编辑回显/刷新复用；视频封面
							// 仍需 thumbUrl 缩略图。本地图仅在失效时由 handleThumbnailLoadError 兜底切原图。
							this.selectedFiles[targetIndex].serverUrl = serverUrl;
							this.selectedFiles[targetIndex].filePath = filePath;
							this.selectedFiles[targetIndex].docId = docId;
							this.selectedFiles[targetIndex].pendingUpload = false;
							// 视频封面由后端异步生成且不回传 coverUrl：按「与视频同目录同命 .jpeg」
							// 约定推导，避免视频预览块空白（封面就绪前裂图由 error 重试兜底）
							let thumbUrl = this.getDisplayMediaUrl(first.coverUrl || first.thumbUrl || first.videoCoverUrl ||
								meta.thumbTempFilePath || '');
							if (!thumbUrl && meta.fileType === 'video' && serverUrl) {
								thumbUrl = getVideoPosterUrl(serverUrl, uploadUrl);
							}
							this.selectedFiles[targetIndex].thumbUrl = thumbUrl;
							this.selectedFiles[targetIndex].coverUrl = thumbUrl;
							this.selectedFiles[targetIndex].rawData = item.data;
						}
						successfulUploads.push(this.selectedFiles[targetIndex]);
					} else {
						if (this.selectedFiles[targetIndex]) {
							this.selectedFiles[targetIndex].failed = true;
						}
						if (!quotaExceeded && this.onQuotaExceeded && isQuotaError(item && (item.error ||
							item.data))) {
							quotaExceeded = true;
						}
						console.error(`文件 ${index + 1} 上传失败:`, item.error);
						uni.showToast({
							title: `第 ${index + 1} 个文件上传失败`,
							icon: "none"
						});
					}
				});

				for (let i = this.selectedFiles.length - 1; i >= 0; i--) {
					if (this.selectedFiles[i].failed) {
						this.selectedFiles.splice(i, 1);
					}
				}

				if (quotaExceeded && this.onQuotaExceeded) {
					try {
						this.onQuotaExceeded();
					} catch (e) {
						console.error('onQuotaExceeded 处理失败:', e);
					}
				}

				if (successfulUploads.length > 0) {
					this.saveLastPublishMediaPaths(successfulUploads.map(file => file && file.localPath));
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
					this.$emit('success', this.selectedFiles.filter(file => !file.pendingUpload && !file.failed));
				}

			} catch (error) {
				console.error('上传失败:', error);
				const toRemove = this.selectedFiles.length - startIndex;
				if (toRemove > 0) {
					this.selectedFiles.splice(startIndex, toRemove);
				}
				const message = error && (error.message || error.errMsg);
				uni.showToast({
					title: message === 'upload timeout' ? '上传超时，请检查网络后重试' : (message || "上传失败"),
					icon: "none"
				});
				this.$emit('error', error);
			} finally {
				this.isUploading = false;
			}
		},

		handleChange(files, list) {
			console.log('handleChange', files, list);
		},

		handleDelete(files, list) {
			if (files && files.length > 0) {
				const deletedFile = files[0];
				const deletedIndex = this.selectedFiles.findIndex(item =>
					item.localPath === deletedFile.url || item.localPath === deletedFile.path
				);
				if (deletedIndex !== -1) {
					this.selectedFiles.splice(deletedIndex, 1);
					this.$emit('remove', deletedIndex);
				}
			}
		},

		removeFile(index) {
			if (index >= 0 && index < this.selectedFiles.length) {
				const removedFile = this.selectedFiles[index];
				// #ifdef APP-PLUS
				if (this._appPreviewQueue) this._appPreviewQueue.remove(removedFile.uuid);
				if (this._appPosterTimers && this._appPosterTimers[removedFile.uuid]) {
					clearTimeout(this._appPosterTimers[removedFile.uuid]);
					delete this._appPosterTimers[removedFile.uuid];
				}
				// #endif
				this.selectedFiles.splice(index, 1);
				if (this.$refs.uUploadRef) {
					const currentFiles = this.$refs.uUploadRef.lists || [];
					const fileToRemove = currentFiles.find(file =>
						file.url === removedFile.url
					);
					if (fileToRemove) {
						this.$refs.uUploadRef.removeFile(fileToRemove);
					}
				}
				this.$emit('remove', index);
				this.$emit('delete', index, removedFile);
				uni.showToast({
					title: "图片已删除",
					icon: "success",
					duration: 1500
				});
			}
		},

		clearFiles() {
			// #ifdef APP-PLUS
			if (this._appPreviewQueue) this.selectedFiles.forEach(file => this._appPreviewQueue.remove(file.uuid));
			Object.values(this._appPosterTimers || {}).forEach(clearTimeout);
			this._appPosterTimers = {};
			// #endif
			this.selectedFiles = [];
			if (this.$refs.uUploadRef) {
				this.$refs.uUploadRef.clear();
			}
		},

		getFiles() {
			return this.selectedFiles;
		},

		addFiles(files) {
			if (Array.isArray(files)) {
				const filesWithUuid = files.map(file => ({
					uuid: generateUUID(),
					...file
				}));
				this.selectedFiles = [...this.selectedFiles, ...filesWithUuid];
			} else {
				this.selectedFiles.push({
					uuid: generateUUID(),
					...files
				});
			}
		}
	}
};
</script>

<style scoped>
.custom-uploader {
		position: relative;
		display: flex;
		flex-direction: column;
		align-items: center;
		gap: 10px;
	}

	.custom-uploader.align-left {
		align-items: flex-start;
	}

.thumbnail-container {
	width: 100%;
	display: flex;
	flex-wrap: wrap;
	justify-content: flex-start;
	gap: 12rpx;
	/* margin-top: 10px; */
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
	width: 160rpx;
	height: 160rpx;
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
	width: 160rpx;
	height: 160rpx;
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
	width: 160rpx;
	height: 160rpx;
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
	font-size: 24rpx;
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

.preview-video { width:100%; height:65vh; }
</style>
