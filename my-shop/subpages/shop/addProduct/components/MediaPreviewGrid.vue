<template>
	<view class="media-preview-grid">
		<scroll-view scroll-x class="media-scroll" :show-scrollbar="false">
			<view class="media-list">
				<view v-for="(file, idx) in selectedFiles" :key="file.uuid || idx" class="media-thumb"
					@click="handlePreview(idx)">
					<image :src="file.thumbUrl || file.displayUrl || file.url" mode="aspectFill" class="thumb-image"
						lazy-load />
					<text class="remove-btn" @click.stop="handleRemove(idx)">×</text>
					<view v-if="file.fileType === 'video'" class="video-badge">
						<u-icon name="play-right" color="#fff" size="22" />
					</view>
				</view>
				<view v-if="!hasReachedMaxLimit" class="media-add" @click="handleAdd">
					<text class="add-icon">+</text>
				</view>
			</view>
		</scroll-view>

		<!-- 隐藏的上传组件，负责实际选择/上传/删除逻辑 -->
		<CustomUploader ref="uploader" :existing-images="existingImages" :upload-path="uploadPath"
			:source-type="sourceType" :enable-video="enableVideo" :silent-upload="silentUpload" :size-type="sizeType"
			:max-selectable="maxCount" :before-choose="beforeChoose" :on-quota-exceeded="onQuotaExceeded"
			@success="handleUploaderSuccess" style="display: none;" />
	</view>
</template>

<script>
import CustomUploader from './CustomUploader/CustomUploader.vue';

export default {
	name: 'MediaPreviewGrid',
	components: {
		CustomUploader
	},
	props: {
		existingImages: {
			type: Array,
			default: () => []
		},
		maxCount: {
			type: Number,
			default: null
		},
		uploadPath: {
			type: String,
			default: 'images/product'
		},
		sourceType: {
			type: Number,
			default: 3
		},
		enableVideo: {
			type: Boolean,
			default: true
		},
		silentUpload: {
			type: Boolean,
			default: true
		},
		sizeType: {
			type: [String, Array],
			default: () => ['original', 'compressed']
		},
		beforeChoose: {
			type: Function,
			default: null
		},
		onQuotaExceeded: {
			type: Function,
			default: null
		}
	},
	data() {
		return {
			selectedFiles: []
		}
	},
	computed: {
		hasReachedMaxLimit() {
			if (this.maxCount == null) return false
			return this.selectedFiles.length >= this.maxCount
		}
	},
	watch: {
		existingImages: {
			immediate: true,
			handler(newVal) {
				if (newVal && newVal.length > 0) {
					this.selectedFiles = newVal.map((img, idx) => this.normalizeFile(img, idx))
				} else if (!this.selectedFiles.length) {
					this.selectedFiles = []
				}
			}
		}
	},
	methods: {
		normalizeFile(img, idx) {
			const uuid = `media_${Date.now()}_${idx}`
			if (img && typeof img === 'object') {
				return {
					uuid,
					url: img.url || img.filePath || '',
					displayUrl: img.url || img.filePath || '',
					filePath: img.filePath || '',
					thumbUrl: img.thumbUrl || img.url || img.filePath || '',
					fileType: img.fileType || 'image',
					docId: img.docId || null
				}
			}
			return {
				uuid,
				url: img || '',
				displayUrl: img || '',
				filePath: img || '',
				thumbUrl: img || '',
				fileType: 'image',
				docId: null
			}
		},
		handleAdd() {
			if (this.$refs.uploader && typeof this.$refs.uploader.handleChoose === 'function') {
				this.$refs.uploader.handleChoose()
			}
		},
		handleRemove(idx) {
			if (this.$refs.uploader && typeof this.$refs.uploader.removeFile === 'function') {
				this.$refs.uploader.removeFile(idx)
			} else {
				const newFiles = [...this.selectedFiles]
				newFiles.splice(idx, 1)
				this.selectedFiles = newFiles
				this.$emit('success', this.selectedFiles)
			}
		},
		handleUploaderSuccess(files) {
			this.selectedFiles = files || []
			this.$emit('success', this.selectedFiles)
		},
		handlePreview(idx) {
			if (this.$refs.uploader && typeof this.$refs.uploader.openPreview === 'function') {
				this.$refs.uploader.openPreview(idx)
			}
		}
	}
}
</script>

<style lang="scss" scoped>
.media-preview-grid {
	width: 100%;
}

.media-scroll {
	width: 100%;
	white-space: nowrap;
}

.media-list {
	display: flex;
	flex-direction: row;
	align-items: center;
	padding: 8rpx 0;
}

.media-thumb,
.media-add {
	width: 180rpx;
	height: 180rpx;
	border-radius: 16rpx;
	margin-right: 16rpx;
	flex-shrink: 0;
	position: relative;
	overflow: hidden;
	background: #F7F8FA;
}

.thumb-image {
	width: 100%;
	height: 100%;
}

.remove-btn {
	position: absolute;
	top: 6rpx;
	right: 6rpx;
	width: 36rpx;
	height: 36rpx;
	line-height: 34rpx;
	text-align: center;
	background: rgba(0, 0, 0, 0.5);
	color: #fff;
	border-radius: 50%;
	font-size: 24rpx;
	z-index: 2;
}

.video-badge {
	position: absolute;
	left: 50%;
	top: 50%;
	transform: translate(-50%, -50%);
	width: 52rpx;
	height: 52rpx;
	background: rgba(0, 0, 0, 0.4);
	border-radius: 50%;
	display: flex;
	align-items: center;
	justify-content: center;
}

.media-add {
	border: 2rpx dashed #DDDDDD;
	display: flex;
	align-items: center;
	justify-content: center;
}

.add-icon {
	font-size: 64rpx;
	color: #CCCCCC;
	font-weight: 300;
	line-height: 1;
}
</style>
