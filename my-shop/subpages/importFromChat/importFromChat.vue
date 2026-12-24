<template>
	<view class="import-page">
		<!-- 顶部说明：让用户明确"这里是替 App 选微信聊天里的图"，并知道下一步要回 App -->
		<view class="import-tip">
			<text class="import-tip__title">从微信聊天选择图片</text>
			<text class="import-tip__desc">选好后会上传到服务器，点「确认导入」即可回到 App 继续搜图（最多 {{ maxCount }} 张）。</text>
		</view>

		<!-- 会话无效：通常是超时（10 分钟）或链接被复用，直接给出可操作提示 -->
		<view v-if="!sessionId" class="import-empty">
			<text class="import-empty__text">导入链接无效或已过期，请回到 App 重新点「从微信聊天选择」。</text>
		</view>

		<template v-else>
			<view v-if="!files.length" class="import-empty">
				<text class="import-empty__text">还没有选择图片</text>
			</view>

			<view v-else class="import-list">
				<view v-for="(item, index) in files" :key="item.key" class="import-item">
					<image class="import-item__thumb" :src="item.previewPath" mode="aspectFill"
						@click="previewFile(index)"></image>
					<view class="import-item__meta">
						<text class="import-item__name">{{ item.name }}</text>
						<text class="import-item__state" :class="stateClass(item)">{{ stateText(item) }}</text>
					</view>
					<view class="import-item__del" @click="removeFile(index)">删除</view>
				</view>
			</view>

			<view class="import-actions">
				<button class="import-btn import-btn--ghost" :disabled="picking || committing" @click="pickFromChat">
					{{ files.length ? '继续选择' : '选择聊天文件' }}
				</button>
				<button v-if="files.length" class="import-btn import-btn--primary"
					:disabled="!canCommit || committing" @click="commitImport">
					{{ committing ? '导入中...' : '确认导入' }}
				</button>
			</view>

			<view v-if="committed" class="import-done">
				<text class="import-done__title">已导入 {{ files.length }} 张</text>
				<text class="import-done__desc">请切回 App 继续搜图（可直接点微信左上角返回）。</text>
			</view>
		</template>
	</view>
</template>

<script>
	/**
	 * 小程序「从微信聊天导入图片」中转页（需求：APP 补齐【从微信聊天选择】图片选项）。
	 *
	 * <p><b>这个页面为什么存在</b>：微信只在小程序里提供 {@code wx.chooseMessageFile}
	 * （选择某个微信会话里的聊天图片），App 端没有任何等价能力。所以 App 采用「借道自家小程序」：
	 * App 建一个 10 分钟一次性的导入会话 → 生成 URL Scheme 唤起微信打开本页（带 session 参数）
	 * → 用户在本页选聊天文件并上传 → 点「确认导入」把文件地址写回会话 → App 回前台取回。</p>
	 *
	 * <p><b>页面只在小程序端注册</b>（pages.json 用 {@code #ifdef MP-WEIXIN} 包住），
	 * H5 / App 产物里不存在这个页面；代码里的 wx API 也都做了能力判断，
	 * 万一被误打开也只是提示"当前环境不支持"。</p>
	 *
	 * <p><b>数据契约</b>（与后端 WxImportSessionController 一致）：</p>
	 * <ul>
	 *   <li>{@code POST /wx/import-session/{session}/commit}，body：
	 *       {@code { files: [{ url, name, size, mediaType }] }}；</li>
	 *   <li>url 必须是上传接口返回的服务器地址（http/https），后端会二次校验并最多收 9 个。</li>
	 * </ul>
	 *
	 * <p><b>登录</b>：上传接口需要 token。小程序允许"先浏览后登录"，所以这里显式检查；
	 * 未登录时引导去登录页，登录后再回来（session 仍在 URL 上，不会丢）。</p>
	 */
	const IMAGE_SEARCH_IMPORT_MAX = 9;
	/** 与小程序端既有的 chooseMessageFile 口径保持一致（utils/imageSearchMulti.js 同源） */
	const MESSAGE_FILE_EXTENSIONS = [
		'jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp',
		'mp4', 'mov', 'm4v', 'avi', '3gp', 'wmv', 'flv'
	];

	export default {
		data() {
			return {
				maxCount: IMAGE_SEARCH_IMPORT_MAX,
				/** 导入会话号（URL Scheme 唤起时带的 query） */
				sessionId: '',
				/** 已选文件：[{ key, name, size, tempFilePath, previewPath, mediaType, state, url, error }] */
				files: [],
				picking: false,
				committing: false,
				committed: false
			};
		},
		computed: {
			/** 全部文件都上传成功才允许确认导入：避免把半批文件交给 App */
			canCommit() {
				return this.files.length > 0 && this.files.every((item) => item.state === 'done' && item.url);
			}
		},
		onLoad(options) {
			const session = options && options.session ? decodeURIComponent(options.session) : '';
			this.sessionId = String(session || '').trim();
		},
		methods: {
			stateClass(item) {
				if (item.state === 'done') return 'is-done';
				if (item.state === 'error') return 'is-error';
				return 'is-pending';
			},
			stateText(item) {
				if (item.state === 'done') return '已上传';
				if (item.state === 'error') return item.error || '上传失败，请删除后重选';
				return '上传中...';
			},
			/**
			 * 选择聊天文件。
			 *
			 * 用 {@code wx.chooseMessageFile}：微信原生会先弹出会话列表，用户进入某个聊天后
			 * 多选图片/视频 —— 这正是需求里"从微信会话中选择聊天里的图片"。
			 * 选完立刻逐张上传，成功后把服务器地址存进 files[i].url，供「确认导入」提交。
			 */
			pickFromChat() {
				if (!this.sessionId) {
					uni.showToast({ title: '导入链接无效，请回 App 重试', icon: 'none' });
					return;
				}
				if (!uni.getStorageSync('token')) {
					// 上传需要登录态：引导登录，成功后由小程序自身的回跳逻辑回到本页
					uni.showModal({
						title: '需要先登录',
						content: '从微信聊天导入图片需要登录后上传，是否现在登录？',
						success: (res) => {
							if (res.confirm) uni.navigateTo({ url: '/subpages/login/login' });
						}
					});
					return;
				}
				const remain = IMAGE_SEARCH_IMPORT_MAX - this.files.length;
				if (remain <= 0) {
					uni.showToast({ title: `最多只能选择${IMAGE_SEARCH_IMPORT_MAX}张`, icon: 'none' });
					return;
				}
				if (typeof wx === 'undefined' || typeof wx.chooseMessageFile !== 'function') {
					uni.showToast({ title: '当前环境不支持从微信聊天选择文件', icon: 'none' });
					return;
				}
				this.picking = true;
				wx.chooseMessageFile({
					count: remain,
					type: 'all',
					extensionType: MESSAGE_FILE_EXTENSIONS,
					success: (res) => {
						const tempFiles = (res && res.tempFiles) || [];
						const added = tempFiles.map((file, index) => ({
							key: `f-${Date.now()}-${index}`,
							name: (file && (file.name || file.path)) || '聊天图片',
							size: (file && file.size) || 0,
							tempFilePath: file && (file.path || file.tempFilePath),
							previewPath: file && (file.path || file.tempFilePath),
							mediaType: this.resolveMediaType(file),
							state: 'pending',
							url: '',
							error: ''
						})).filter((item) => !!item.tempFilePath);
						if (!added.length) return;
						this.files = this.files.concat(added);
						this.uploadAll();
					},
					fail: (err) => {
						const message = String((err && (err.errMsg || err.message)) || '');
						// 用户取消是正常路径，不打扰
						if (!/cancel/i.test(message)) {
							uni.showToast({ title: '选择文件失败，请重试', icon: 'none' });
						}
					},
					complete: () => {
						this.picking = false;
					}
				});
			},
			/** 按扩展名判断图片/视频（视频在搜图链路里取封面帧，与既有实现一致） */
			resolveMediaType(file) {
				const name = String((file && (file.name || file.path)) || '').toLowerCase();
				const isVideo = /\.(mp4|mov|m4v|avi|3gp|wmv|flv)$/.test(name);
				return isVideo ? 'video' : 'image';
			},
			/** 逐张串行上传：失败只影响该张（可删除后重选），不影响其它 */
			async uploadAll() {
				for (let i = 0; i < this.files.length; i++) {
					const item = this.files[i];
					if (item.state !== 'pending') continue;
					try {
						const res = await this.$image.upload('/file/upload', item.tempFilePath, {
							path: 'images/search-import'
						}, { showLoading: false });
						const payload = (res && res.data) || {};
						const url = payload.fileUrl || payload.url || '';
						const index = this.files.findIndex((f) => f.key === item.key);
						if (index === -1) continue;
						if (!url) throw new Error('上传返回缺少文件地址');
						this.files.splice(index, 1, {
							...this.files[index],
							state: 'done',
							url,
							error: ''
						});
					} catch (e) {
						const message = (e && (e.message || e.errMsg)) || '上传失败';
						const index = this.files.findIndex((f) => f.key === item.key);
						if (index === -1) continue;
						this.files.splice(index, 1, {
							...this.files[index],
							state: 'error',
							error: message
						});
					}
				}
			},
			removeFile(index) {
				if (this.committing) return;
				this.files.splice(index, 1);
			},
			previewFile(index) {
				const urls = this.files.map((item) => item.previewPath).filter(Boolean);
				if (!urls.length) return;
				uni.previewImage({ urls, current: urls[index] || urls[0] });
			},
			/**
			 * 确认导入：把已上传文件的服务器地址写入导入会话。
			 * 成功后 App 端（已回到前台/正在轮询）即可取回这批文件。
			 */
			async commitImport() {
				if (!this.canCommit || this.committing) return;
				this.committing = true;
				try {
					const payload = {
						files: this.files.map((item) => ({
							url: item.url,
							name: item.name,
							size: item.size,
							mediaType: item.mediaType
						}))
					};
					await this.$post(`/wx/import-session/${this.sessionId}/commit`, payload, {
						showLoading: false,
						showError: false
					});
					this.committed = true;
					uni.showModal({
						title: '导入成功',
						content: '已导入，请切回 App 继续搜图。',
						showCancel: false,
						confirmText: '返回 App',
						complete: () => this.backToApp()
					});
				} catch (e) {
					const message = (e && (e.message || e.errMsg)) || '导入失败，请重试';
					uni.showModal({
						title: '导入失败',
						content: message,
						showCancel: false
					});
				} finally {
					this.committing = false;
				}
			},
			/**
			 * 尽量回到 App：从 URL Scheme 唤起的小程序可以 {@code wx.exitMiniProgram} 直接退出，
			 * 用户回到微信后切回 App 即可；不支持时只提示，不做强跳（小程序无权直接拉起其它 App）。
			 */
			backToApp() {
				try {
					if (typeof wx !== 'undefined' && typeof wx.exitMiniProgram === 'function') {
						wx.exitMiniProgram({ fail: () => {} });
					}
				} catch (e) {
					/* 忽略：退出失败不影响已完成的数据导入 */
				}
			}
		}
	};
</script>

<style lang="scss" scoped>
	.import-page {
		min-height: 100vh;
		background: #f6f7f9;
		padding: 24rpx 24rpx 40rpx;
		box-sizing: border-box;
	}

	.import-tip {
		background: #ffffff;
		border-radius: 16rpx;
		padding: 28rpx;
		display: flex;
		flex-direction: column;

		&__title {
			font-size: 32rpx;
			font-weight: 600;
			color: #1f2d3d;
		}

		&__desc {
			margin-top: 12rpx;
			font-size: 26rpx;
			line-height: 1.6;
			color: #6b7280;
		}
	}

	.import-empty {
		margin-top: 28rpx;
		background: #ffffff;
		border-radius: 16rpx;
		padding: 60rpx 28rpx;
		display: flex;
		align-items: center;
		justify-content: center;

		&__text {
			font-size: 26rpx;
			color: #9aa3af;
			text-align: center;
		}
	}

	.import-list {
		margin-top: 20rpx;
		display: flex;
		flex-direction: column;
	}

	.import-item {
		display: flex;
		align-items: center;
		background: #ffffff;
		border-radius: 16rpx;
		padding: 20rpx;
		margin-bottom: 16rpx;

		&__thumb {
			width: 120rpx;
			height: 120rpx;
			border-radius: 12rpx;
			background: #f2f4f7;
			flex-shrink: 0;
		}

		&__meta {
			flex: 1;
			min-width: 0;
			margin-left: 20rpx;
			display: flex;
			flex-direction: column;
		}

		&__name {
			font-size: 28rpx;
			color: #1f2d3d;
			overflow: hidden;
			white-space: nowrap;
			text-overflow: ellipsis;
		}

		&__state {
			margin-top: 8rpx;
			font-size: 24rpx;
			color: #9aa3af;

			&.is-done {
				color: #07c160;
			}

			&.is-error {
				color: #e54d42;
			}
		}

		&__del {
			margin-left: 16rpx;
			font-size: 26rpx;
			color: #9aa3af;
			padding: 8rpx 4rpx;
		}
	}

	.import-actions {
		margin-top: 12rpx;
		display: flex;
		flex-direction: column;
	}

	.import-btn {
		width: 100%;
		height: 96rpx;
		line-height: 96rpx;
		border-radius: 48rpx;
		font-size: 32rpx;
		text-align: center;
		margin: 0 0 20rpx;

		&::after {
			border: none;
		}

		&--ghost {
			background: #ffffff;
			color: #1f2d3d;
			border: 1rpx solid rgba(0, 0, 0, 0.12);
		}

		&--primary {
			background: #07c160;
			color: #ffffff;
		}

		&[disabled] {
			opacity: 0.5;
		}
	}

	.import-done {
		margin-top: 24rpx;
		background: #ffffff;
		border-radius: 16rpx;
		padding: 28rpx;
		display: flex;
		flex-direction: column;

		&__title {
			font-size: 30rpx;
			font-weight: 600;
			color: #07c160;
		}

		&__desc {
			margin-top: 10rpx;
			font-size: 26rpx;
			color: #6b7280;
		}
	}
</style>
