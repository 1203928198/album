<template>
	<u-popup v-model="show" mode="bottom" border-radius="40" :safe-area-inset-bottom="true" :close-on-click-overlay="false">
		<view class="signature-editor-container">
			<!-- 顶部标题栏 -->
			<view class="editor-header">
				<view class="header-left" @click="handleCancel">
					<text class="cancel-text">取消</text>
				</view>
				<view class="header-center">
					<text class="header-title">编辑个性签名</text>
				</view>
				<view class="header-right" @click="handleSave">
					<text class="save-text">保存</text>
				</view>
			</view>

			<!-- 编辑区域 -->
			<view class="editor-content">
				<!-- 输入框 -->
				<textarea
					v-model="editValue"
					class="signature-textarea"
					:placeholder="placeholder"
					placeholder-class="textarea-placeholder"
					:maxlength="maxLength"
					:auto-height="false"
					:show-confirm-bar="false"
					:cursor-spacing="20"
					:adjust-position="true"
					:hold-keyboard="true"
					@focus="handleFocus"
					@blur="handleBlur"
					@input="handleInput">
				</textarea>

				<!-- 字数统计 -->
				<view class="word-count-row">
					<text class="word-count" :class="{'word-limit': currentLength >= maxLength}">
						{{ currentLength }}/{{ maxLength }}
					</text>
				</view>

				<!-- 快捷短语 -->
				<view v-if="showQuickPhrases && quickPhrases.length > 0" class="quick-phrases">
					<view class="phrases-title">
						<u-icon name="star-fill" size="24" color="#ff9800"></u-icon>
						<text class="title-text">快捷短语</text>
					</view>
					<scroll-view scroll-x class="phrases-scroll">
						<view class="phrase-item"
							v-for="(phrase, index) in quickPhrases"
							:key="index"
							@click="insertPhrase(phrase)">
							<text class="phrase-text">{{ phrase }}</text>
						</view>
					</scroll-view>
				</view>

				<!-- 温馨提示 -->
				<view class="tips-section">
					<view class="tips-title">
						<u-icon name="info-circle" size="24" color="#007aff"></u-icon>
						<text class="tips-title-text">温馨提示</text>
					</view>
					<view class="tips-list">
						<text class="tip-item">• 个性签名会展示在您的店铺主页和个人中心</text>
						<text class="tip-item">• 请勿填写违法违规、广告等不当内容</text>
						<text class="tip-item">• 建议填写真实、积极、有趣的内容</text>
					</view>
				</view>
			</view>
		</view>
	</u-popup>
</template>

<script>
	/**
	 * 个性签名编辑组件
	 *
	 * 功能特性：
	 * 1. 弹窗式编辑体验
	 * 2. 实时字数统计
	 * 3. 快捷短语插入
	 * 4. 自动保存草稿
	 * 5. 输入验证和提示
	 *
	 * 使用示例：
	 * <signature-editor
	 *   :value="userInfo.memo"
	 *   @save="handleSaveSignature">
	 * </signature-editor>
	 *
	 * @author Claude - 资深架构师
	 * @since 2025-11-26
	 */
	export default {
		name: 'SignatureEditor',

		props: {
			/**
			 * 当前签名内容
			 */
			value: {
				type: String,
				default: ''
			},

			/**
			 * 占位符
			 */
			placeholder: {
				type: String,
				default: '写点什么，让大家更了解你吧~'
			},

			/**
			 * 最大字符数
			 */
			maxLength: {
				type: Number,
				default: 500
			},

			/**
			 * 是否显示快捷短语
			 */
			showQuickPhrases: {
				type: Boolean,
				default: true
			},

			/**
			 * 快捷短语列表
			 */
			quickPhrases: {
				type: Array,
				default: () => [
					'精选好物，品质保证',
					'每日上新，不容错过',
					'用心经营，真诚服务',
					'欢迎光临我的小店',
					'有问题请随时咨询',
					'支持无理由退换'
				]
			},

			/**
			 * 是否自动保存草稿
			 */
			autoSaveDraft: {
				type: Boolean,
				default: true
			}
		},

		data() {
			return {
				show: false,
				editValue: '',
				originalValue: '',
				isFocused: false
			};
		},

		computed: {
			/**
			 * 当前字符数
			 */
			currentLength() {
				return this.editValue.length;
			},

			/**
			 * 内容是否有变化
			 */
			hasChanged() {
				return this.editValue !== this.originalValue;
			}
		},

		watch: {
			value: {
				immediate: true,
				handler(newVal) {
					this.editValue = newVal || '';
					this.originalValue = newVal || '';
				}
			}
		},

		methods: {
			/**
			 * 打开编辑器
			 */
			open() {
				this.show = true;
				this.editValue = this.value || '';
				this.originalValue = this.value || '';

				// 加载草稿
				if (this.autoSaveDraft) {
					this.loadDraft();
				}

				this.$emit('open');
			},

			/**
			 * 关闭编辑器
			 */
			close() {
				this.show = false;
				this.$emit('close');
			},

			/**
			 * 处理输入
			 */
			handleInput(e) {
				this.editValue = e.detail.value;

				// 自动保存草稿
				if (this.autoSaveDraft) {
					this.saveDraft();
				}

				this.$emit('input', this.editValue);
			},

			/**
			 * 处理聚焦
			 */
			handleFocus() {
				this.isFocused = true;
				this.$emit('focus');
			},

			/**
			 * 处理失焦
			 */
			handleBlur() {
				this.isFocused = false;
				this.$emit('blur');
			},

			/**
			 * 插入快捷短语
			 */
			insertPhrase(phrase) {
				if (this.currentLength + phrase.length > this.maxLength) {
					uni.showToast({
						title: '内容已达最大长度',
						icon: 'none'
					});
					return;
				}

				this.editValue += (this.editValue ? '\n' : '') + phrase;

				// 自动保存草稿
				if (this.autoSaveDraft) {
					this.saveDraft();
				}
			},

			/**
			 * 处理取消
			 */
			handleCancel() {
				if (this.hasChanged) {
					uni.showModal({
						title: '提示',
						content: '内容已修改，确定要放弃编辑吗？',
						success: (res) => {
							if (res.confirm) {
								this.editValue = this.originalValue;
								this.clearDraft();
								this.close();
							}
						}
					});
				} else {
					this.close();
				}
			},

			/**
			 * 处理保存
			 */
			handleSave() {
				// 去除首尾空格
				const trimmedValue = this.editValue.trim();

				// 验证内容
				if (trimmedValue.length > this.maxLength) {
					uni.showToast({
						title: `签名不能超过${this.maxLength}字`,
						icon: 'none'
					});
					return;
				}

				// 敏感词过滤（这里简单示例，实际应调用后端API）
				if (this.containsSensitiveWords(trimmedValue)) {
					uni.showToast({
						title: '签名包含敏感词，请修改',
						icon: 'none'
					});
					return;
				}

				// 触发保存事件
				this.$emit('save', trimmedValue);
				this.$emit('input', trimmedValue);

				// 清除草稿
				this.clearDraft();

				// 关闭编辑器
				this.close();

				console.log('[签名编辑] 保存成功:', trimmedValue);
			},

			/**
			 * 简单的敏感词检测（示例）
			 */
			containsSensitiveWords(text) {
				const sensitiveWords = ['广告', '违法', '色情']; // 实际应从服务器获取
				return sensitiveWords.some(word => text.includes(word));
			},

			/**
			 * 保存草稿
			 */
			saveDraft() {
				try {
					uni.setStorageSync('signature_draft', this.editValue);
					uni.setStorageSync('signature_draft_time', Date.now());
				} catch (error) {
					console.error('[签名编辑] 保存草稿失败:', error);
				}
			},

			/**
			 * 加载草稿
			 */
			loadDraft() {
				try {
					const draft = uni.getStorageSync('signature_draft');
					const draftTime = uni.getStorageSync('signature_draft_time');

					// 草稿有效期24小时
					if (draft && draftTime && (Date.now() - draftTime < 24 * 60 * 60 * 1000)) {
						if (draft !== this.originalValue) {
							uni.showModal({
								title: '发现草稿',
								content: '检测到未保存的草稿，是否恢复？',
								success: (res) => {
									if (res.confirm) {
										this.editValue = draft;
									}
								}
							});
						}
					}
				} catch (error) {
					console.error('[签名编辑] 加载草稿失败:', error);
				}
			},

			/**
			 * 清除草稿
			 */
			clearDraft() {
				try {
					uni.removeStorageSync('signature_draft');
					uni.removeStorageSync('signature_draft_time');
				} catch (error) {
					console.error('[签名编辑] 清除草稿失败:', error);
				}
			}
		}
	};
</script>

<style lang="scss" scoped>
	.signature-editor-container {
		background-color: #fff;
		border-radius: 40rpx 40rpx 0 0;
		max-height: 80vh;
		display: flex;
		flex-direction: column;
	}

	/* 顶部标题栏 */
	.editor-header {
		display: flex;
		align-items: center;
		justify-content: space-between;
		height: 100rpx;
		padding: 0 30rpx;
		border-bottom: 1rpx solid #f0f0f0;
		flex-shrink: 0;
	}

	.header-left,
	.header-right {
		flex: 1;
	}

	.header-center {
		flex: 2;
		text-align: center;
	}

	.cancel-text {
		font-size: 28rpx;
		color: #999;
	}

	.header-title {
		font-size: 32rpx;
		font-weight: 600;
		color: #333;
	}

	.save-text {
		font-size: 28rpx;
		color: #007aff;
		text-align: right;
		display: block;
	}

	/* 编辑内容区域 */
	.editor-content {
		flex: 1;
		padding: 30rpx;
		overflow-y: auto;
	}

	/* 输入框 */
	.signature-textarea {
		width: 100%;
		min-height: 300rpx;
		padding: 24rpx;
		background-color: #f7f8fa;
		border-radius: 16rpx;
		font-size: 28rpx;
		color: #333;
		line-height: 1.8;
		box-sizing: border-box;
	}

	.textarea-placeholder {
		color: #999;
		font-size: 28rpx;
	}

	/* 字数统计 */
	.word-count-row {
		display: flex;
		justify-content: flex-end;
		margin-top: 16rpx;
	}

	.word-count {
		font-size: 24rpx;
		color: #999;
	}

	.word-count.word-limit {
		color: #ff4d4f;
	}

	/* 快捷短语 */
	.quick-phrases {
		margin-top: 40rpx;
	}

	.phrases-title {
		display: flex;
		align-items: center;
		gap: 12rpx;
		margin-bottom: 20rpx;
	}

	.title-text {
		font-size: 28rpx;
		font-weight: 600;
		color: #333;
	}

	.phrases-scroll {
		white-space: nowrap;
	}

	.phrase-item {
		display: inline-block;
		padding: 12rpx 24rpx;
		margin-right: 16rpx;
		background-color: #f0f8ff;
		color: #007aff;
		border-radius: 40rpx;
		font-size: 24rpx;
		border: 1rpx solid #d0e8ff;
		transition: all 0.3s ease;
	}

	.phrase-item:active {
		background-color: #d0e8ff;
		transform: scale(0.95);
	}

	.phrase-text {
		white-space: nowrap;
	}

	/* 温馨提示 */
	.tips-section {
		margin-top: 40rpx;
		padding: 24rpx;
		background-color: #fff8f0;
		border-radius: 16rpx;
		border-left: 6rpx solid #ff9800;
	}

	.tips-title {
		display: flex;
		align-items: center;
		gap: 12rpx;
		margin-bottom: 16rpx;
	}

	.tips-title-text {
		font-size: 26rpx;
		font-weight: 600;
		color: #ff9800;
	}

	.tips-list {
		display: flex;
		flex-direction: column;
		gap: 12rpx;
	}

	.tip-item {
		font-size: 24rpx;
		color: #666;
		line-height: 1.6;
	}
</style>
