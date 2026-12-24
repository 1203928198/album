<template>
	<view class="officialContent">
		<view class="nav-bar">
			<u-subsection :list="list" :current="priceInde1" @change="handleChangePriceInde1"></u-subsection>
		</view>
		<view class="keywords" v-if="priceInde1==0">
			<view class="keywordsContent">
				<view class="kewordsListItem" v-for="(rule,index) in replaceRules" :key="index">
					<input type="text" :placeholder="`原文${index+1}`" v-model="rule.originalText"
						@blur="handleReplaceRuleBlur(index, 'originalText')" />
					<view class="tipKeyord">替换为</view>
					<input type="text" :placeholder="`关键词${index+1}`" v-model="rule.replaceText"
						@blur="handleReplaceRuleBlur(index, 'replaceText')" />
					<view class="remove-btn" @click.stop="removeReplaceRule(index)" v-if="index > 0">×</view>
				</view>
				<view class="addMore" @click="addReplaceRule">
					<text>添加规则</text><uni-icons type="plus" size="18" color="#c4c6c7"></uni-icons>
				</view>
			</view>
			<view class="keep">
				<view class="keepButton" @click="saveReplaceRules">
					保存
				</view>
			</view>
		</view>
		<view class="all" v-if="priceInde1==1">
			<view class="title">
				输入文案
			</view>
			<view class="content">
				<textarea style="width: 100%;height: 100%;" :maxlength="-1" placeholder="已选中商品的文案被你在此处输入的文案全文替换"
					v-model="fullReplaceText" @blur="handleFullReplaceBlur" />
			</view>
			<view class="flexBox"></view>
			<view class="keep">
				<view class="keepButton" @click="saveFullReplace">
					保存
				</view>
			</view>
		</view>
		<view class="add" v-if="priceInde1==2">
			<view class="title">
				追加文案
			</view>
			<view class="option">
				<radio-group @change="radioChange">
					<label style="margin-right: 20rpx;">
						<radio value="begin" :checked="appendPosition === 'begin'" color="#2A78FF" />文首追加
					</label>
					<label>
						<radio value="end" :checked="appendPosition === 'end'" color="#2A78FF" />文末追加
					</label>
				</radio-group>
			</view>
			<view class="content">
				<textarea style="width: 100%;height: 100%;" :maxlength="-1" placeholder="您在此处输入的文案将会被批量追加到已选中的商品的文首"
					v-model="appendText" @blur="handleAppendTextBlur" />
			</view>
			<view class="flexBox"></view>
			<view class="keep">
				<view class="keepButton" @click="saveAppendRule">
					保存
				</view>
			</view>
		</view>
	</view>
</template>

<script>
	export default {
		data() {
			return {
				priceInde1: 0,
				list: ['关键词替换', '全文替换', '追加文案'],
				// 关键词替换规则
				replaceRules: [{
					originalText: '',
					replaceText: '',
					enabled: true
				}],
				// 全文替换
				fullReplaceText: '',
				// 原始全文内容（用于关键词替换）
				originalFullText: '',
				// 追加文案
				appendPosition: 'begin', // begin/end
				appendText: '',
				// 从上一页传来的数据
				textRuleData: null
			}
		},
		onLoad(options) {
			// 接收从弹窗传递过来的数据
			const eventChannel = this.getOpenerEventChannel();

			if (eventChannel) {
				eventChannel.on('textRuleData', (data) => {
					console.log('接收到文案规则数据:', data);
					this.textRuleData = data;
					this.initFromRuleData(data);
				});
			} else if (options.data) {
				// 兼容旧的URL传参方式
				try {
					this.textRuleData = JSON.parse(decodeURIComponent(options.data));
					console.log('接收到文案规则数据:', this.textRuleData);
					this.initFromRuleData(this.textRuleData);
				} catch (e) {
					console.error('解析文案规则数据失败:', e);
				}
			}
		},
		onUnload() {
			// 页面卸载时返回数据给上一页
			this.returnDataToParent();
		},
		methods: {
			initFromRuleData(ruleData) {
				this.priceInde1 = 0;
				this.fullReplaceText = '';
				this.originalFullText = '';
				this.appendPosition = 'begin';
				this.appendText = '';
				this.replaceRules = [{
					originalText: '',
					replaceText: '',
					enabled: true
				}];

				if (!ruleData) {
					return;
				}

				let hasFullReplace = false;
				let hasKeywordReplace = false;
				let hasAppendRule = false;

				if (ruleData.textReplaceRules && ruleData.textReplaceRules !== '[]') {
					try {
						const replaceRules = JSON.parse(ruleData.textReplaceRules);
						if (Array.isArray(replaceRules) && replaceRules.length > 0) {
							const fullReplaceRule = replaceRules.find(r => r.isFullReplace);
							if (fullReplaceRule) {
								this.fullReplaceText = fullReplaceRule.replaceText || '';
								this.originalFullText = fullReplaceRule.replaceText || '';
								this.replaceRules = replaceRules.filter(r => !r.isFullReplace);
								if (this.replaceRules.length === 0) {
									this.replaceRules = [{ originalText: '', replaceText: '', enabled: true }];
								}
								hasFullReplace = true;
							} else {
								this.replaceRules = replaceRules;
								hasKeywordReplace = true;
							}
						}
					} catch (e) {
						console.error('解析 textReplaceRules 失败:', e);
					}
				}

				if (ruleData.textAppendRules && ruleData.textAppendRules !== '{}') {
					try {
						const appendRule = JSON.parse(ruleData.textAppendRules);
						if (appendRule && appendRule.enabled) {
							this.appendPosition = appendRule.position || 'begin';
							this.appendText = appendRule.appendText || '';
							hasAppendRule = true;
						}
					} catch (e) {
						console.error('解析 textAppendRules 失败:', e);
					}
				}

				if (hasFullReplace) {
					this.priceInde1 = 1;
				} else if (hasKeywordReplace) {
					this.priceInde1 = 0;
				} else if (hasAppendRule) {
					this.priceInde1 = 2;
				}
			},


			handleChangePriceInde1(e) {
				const oldIndex = this.priceInde1;
				const newIndex = e;

				if (oldIndex === newIndex) return;

				if (oldIndex === 0) {
					// 离开关键词替换 - 清空关键词数据
					this.replaceRules = [{
						originalText: '',
						replaceText: '',
						enabled: true
					}];
				} else if (oldIndex === 1) {
					// 离开全文替换 - 清空全文替换数据
					this.fullReplaceText = '';
					this.originalFullText = '';
				} else if (oldIndex === 2) {
					// 离开追加文案 - 清空追加文案数据
					this.appendText = '';
					this.appendPosition = 'begin';
				}

				this.priceInde1 = newIndex;
			},

			// 添加替换规则
			addReplaceRule() {
				this.replaceRules.push({
					originalText: '',
					replaceText: '',
					enabled: true
				});
			},

			// 移除替换规则
			removeReplaceRule(index) {
				if (this.replaceRules.length > 1) {
					this.replaceRules.splice(index, 1);
				}
			},

			// 替换规则输入框失去焦点
			handleReplaceRuleBlur(index, field) {
				// 去除空格
				if (this.replaceRules[index][field]) {
					this.replaceRules[index][field] = this.replaceRules[index][field].trim();
				}
			},

			// 全文替换输入框失去焦点
			handleFullReplaceBlur() {
				this.fullReplaceText = this.fullReplaceText.trim();
				// 当在全文替换模式下，更新原始全文内容
				if (this.priceInde1 === 1) {
					this.originalFullText = this.fullReplaceText;
					// 如果有追加文案，自动发送更新到父页面
					if (this.appendText && this.appendText.trim()) {
						this.autoUpdatePreview();
					}
				}
			},

			// 自动更新预览到父页面
			autoUpdatePreview() {
				let baseText = this.fullReplaceText;
				let previewText = baseText;
				
				// 应用关键词替换
				this.replaceRules.forEach(rule => {
					if (rule.originalText && rule.replaceText && rule.enabled !== false) {
						const escaped = rule.originalText.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
						const regex = new RegExp(escaped, 'gi');
						previewText = previewText.replace(regex, rule.replaceText);
					}
				});
				
				// 应用追加文案
				if (this.appendText && this.appendText.trim()) {
					const appendContent = this.appendText.trim();
					previewText = this.appendPosition === 'begin'
						? appendContent + '\n\n' + previewText
						: previewText + '\n\n' + appendContent;
				}

				// 发送数据到父页面
				const returnData = {
					textReplaceRules: this.buildCurrentReplaceRules(),
					textAppendRules: this.buildCurrentAppendRules(),
					previewText: previewText
				};
				this.returnDataToParent(returnData);
			},

			// 追加文案输入框失去焦点
			handleAppendTextBlur() {
				this.appendText = this.appendText.trim();
			},

			radioChange(e) {
				this.appendPosition = e.detail.value;
			},

			saveReplaceRules() {
				const validRules = this.replaceRules
					.filter(rule =>
						rule.originalText && rule.originalText.trim() &&
						rule.replaceText && rule.replaceText.trim()
					)
					.map(rule => ({
						originalText: rule.originalText.trim(),
						replaceText: rule.replaceText.trim(),
						enabled: rule.enabled !== false
					}));

				const emptyRules = this.replaceRules.filter(rule =>
					!rule.originalText || !rule.originalText.trim() ||
					!rule.replaceText || !rule.replaceText.trim()
				);

				if (validRules.length === 0) {
					uni.showToast({
						title: emptyRules.length > 0 ? '请填写完整的替换规则（原文字和替换文字）' : '请至少填写一条有效的替换规则',
						icon: 'none'
					});
					return;
				}

				const textReplaceRules = JSON.stringify(validRules);
				console.log('保存关键词替换规则:', textReplaceRules);

				let baseText = this.fullReplaceText || this.originalFullText || '';
				let previewText = baseText;
				
				validRules.forEach(rule => {
					const escapedOriginal = rule.originalText.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
					const regex = new RegExp(escapedOriginal, 'gi');
					previewText = previewText.replace(regex, rule.replaceText);
				});

				this.fullReplaceText = previewText;
				this.originalFullText = baseText;

				if (this.appendText && this.appendText.trim()) {
					const appendContent = this.appendText.trim();
					previewText = this.appendPosition === 'begin'
						? appendContent + '\n\n' + previewText
						: previewText + '\n\n' + appendContent;
				}

				this.textRuleData = {
					textReplaceRules: textReplaceRules,
					textAppendRules: this.buildCurrentAppendRules()
				};

				const returnData = {
					textReplaceRules: textReplaceRules,
					textAppendRules: this.buildCurrentAppendRules(),
					previewText: previewText
				};

				this.returnDataToParent(returnData);

				uni.showToast({
					title: '保存成功',
					icon: 'success'
				});

				setTimeout(() => {
					uni.navigateBack();
				}, 1500);
			},

			// 修改 saveFullReplace 方法
			saveFullReplace() {
				const replacementText = this.fullReplaceText.trim();
				// 清空输入表示移除全文替换配置，使用空规则覆盖已保存的旧文案。
				const fullReplaceRule = replacementText ? [{
					originalText: '.*',
					replaceText: replacementText,
					enabled: true,
					isFullReplace: true
				}] : [];

				const textReplaceRules = JSON.stringify(fullReplaceRule);
				console.log('保存全文替换规则:', textReplaceRules);

				// 全文替换模式：预览直接使用用户输入的内容
				const previewText = this.fullReplaceText.trim();

				// 更新本地数据，确保再次打开时能正确加载
				this.textRuleData = {
					textReplaceRules: textReplaceRules,
					textAppendRules: this.buildCurrentAppendRules()
				};

				// 构建返回数据
				const returnData = {
					textReplaceRules: textReplaceRules,
					textAppendRules: this.buildCurrentAppendRules(),
					previewText: previewText
				};

				// 返回数据给父页面
				this.returnDataToParent(returnData);

				uni.showToast({
					title: '保存成功',
					icon: 'success'
				});

				// 延迟返回上一页
				setTimeout(() => {
					uni.navigateBack();
				}, 1500);
			},

			// 保存追加规则
			saveAppendRule() {
				if (!this.appendText.trim()) {
					const appendRule = {
						position: this.appendPosition,
						appendText: '',
						enabled: false
					};
					const textAppendRules = JSON.stringify(appendRule);
					console.log('保存空的追加文案规则:', textAppendRules);

					let baseText = (this.priceInde1 === 1) ? this.fullReplaceText : (this.originalFullText || this.fullReplaceText);
					let previewText = baseText;
					
					this.replaceRules.forEach(rule => {
						if (rule.originalText && rule.replaceText && rule.enabled !== false) {
							const escaped = rule.originalText.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
							const regex = new RegExp(escaped, 'gi');
							previewText = previewText.replace(regex, rule.replaceText);
						}
					});

					this.fullReplaceText = previewText;

					this.textRuleData = {
						textReplaceRules: this.buildCurrentReplaceRules(),
						textAppendRules: textAppendRules
					};

					const returnData = {
						textReplaceRules: this.buildCurrentReplaceRules(),
						textAppendRules: textAppendRules,
						previewText: previewText
					};

					this.returnDataToParent(returnData);

					uni.showToast({
						title: '保存成功',
						icon: 'success'
					});

					setTimeout(() => {
						uni.navigateBack();
					}, 1500);
					return;
				}

				const appendRule = {
					position: this.appendPosition,
					appendText: this.appendText.trim(),
					enabled: true
				};

				const textAppendRules = JSON.stringify(appendRule);
				console.log('保存追加文案规则:', textAppendRules);

				this.textRuleData = {
					textReplaceRules: this.buildCurrentReplaceRules(),
					textAppendRules: textAppendRules
				};

				let baseText = (this.priceInde1 === 1) ? this.fullReplaceText : (this.originalFullText || this.fullReplaceText);
				let previewText = baseText;
				
				this.replaceRules.forEach(rule => {
					if (rule.originalText && rule.replaceText && rule.enabled !== false) {
						const escaped = rule.originalText.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
						const regex = new RegExp(escaped, 'gi');
						previewText = previewText.replace(regex, rule.replaceText);
					}
				});
				
				if (this.appendText && this.appendText.trim()) {
					const appendContent = this.appendText.trim();
					previewText = this.appendPosition === 'begin'
						? appendContent + '\n\n' + previewText
						: previewText + '\n\n' + appendContent;
				}

				const returnData = {
					textReplaceRules: this.buildCurrentReplaceRules(),
					textAppendRules: textAppendRules,
					previewText: previewText
				};

				this.returnDataToParent(returnData);

				uni.showToast({
					title: '保存成功',
					icon: 'success'
				});

				setTimeout(() => {
					uni.navigateBack();
				}, 1500);
			},

			// 返回数据给父页面
			buildCurrentReplaceRules() {
				if (this.fullReplaceText && this.fullReplaceText.trim()) {
					return JSON.stringify([{
						originalText: '.*',
						replaceText: this.fullReplaceText.trim(),
						enabled: true,
						isFullReplace: true
					}]);
				}

				const validRules = this.replaceRules
					.filter(rule =>
						rule.originalText && rule.originalText.trim() &&
						rule.replaceText && rule.replaceText.trim()
					)
					.map(rule => ({
						originalText: rule.originalText.trim(),
						replaceText: rule.replaceText.trim(),
						enabled: rule.enabled !== false
					}));

				return validRules.length ? JSON.stringify(validRules) : '[]';
			},

			buildCurrentAppendRules() {
				if (!this.appendText || !this.appendText.trim()) {
					return '{}';
				}

				return JSON.stringify({
					position: this.appendPosition,
					appendText: this.appendText.trim(),
					enabled: true
				});
			},

			returnDataToParent(data) {
				// 获取当前页面的eventChannel
				const eventChannel = this.getOpenerEventChannel();
				if (eventChannel) {
					// 返回数据给上一页
					eventChannel.emit('acceptDataFromOpenedPage', data);
				}
			},

			applyRules(text) {
				if (!text) return '';
				
				// 转义正则表达式特殊字符
				const escapeRegexp = (str) => {
					return str.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
				};
				
				let result = text;
				
				// 关键词替换模式
				if (this.priceInde1 === 0) {
					// 应用关键词替换
					this.replaceRules.forEach(rule => {
						if (rule.originalText && rule.replaceText && rule.enabled !== false) {
							// 转义原文，防止正则特殊字符导致问题
							const escapedOriginal = escapeRegexp(rule.originalText);
							const regex = new RegExp(escapedOriginal, 'gi');
							const beforeReplace = result;
							result = result.replace(regex, rule.replaceText);
							console.log(`[关键词替换] "${rule.originalText}" → "${rule.replaceText}"`);
							console.log(`[替换结果] "${beforeReplace}" → "${result}"`);
						}
					});
					
					// 应用追加文案（如果有）
					if (this.appendText && this.appendText.trim()) {
						const appendContent = this.appendText.trim();
						result = this.appendPosition === 'begin' 
							? appendContent + '\n\n' + result 
							: result + '\n\n' + appendContent;
					}
				}
				// 全文替换模式
				else if (this.priceInde1 === 1) {
					result = this.fullReplaceText.trim() || '';
					
					// 应用追加文案（如果有）
					if (this.appendText && this.appendText.trim()) {
						const appendContent = this.appendText.trim();
						result = this.appendPosition === 'begin' 
							? appendContent + '\n\n' + result 
							: result + '\n\n' + appendContent;
					}
				}
				// 追加文案模式
				else if (this.priceInde1 === 2) {
					if (this.appendText && this.appendText.trim()) {
						const appendContent = this.appendText.trim();
						result = this.appendPosition === 'begin' 
							? appendContent + '\n\n' + text 
							: text + '\n\n' + appendContent;
					}
				}
				
				return result;
			}
		}
	}
</script>

<style lang="scss" scoped>
	.officialContent {
		display: flex;
		flex-direction: column;
		width: 100%;
		height: 100vh;
		padding: 0 20rpx;
		background-color: #F5F9FA;

		.nav-bar {
			width: 100%;
			padding: 30rpx;
		}

		.keywords {
			flex: 1;
			min-height: 0;
			display: flex;
			flex-direction: column;
			width: 100%;

			.keywordsContent {
				display: flex;
				flex: 1;
				min-height: 0;
				width: 100%;
				flex-direction: column;
				overflow-y: scroll;
				align-items: center;

				.addMore {
					padding: 20rpx;
					color: #2A78FF;
					display: flex;
					align-items: center;
					gap: 10rpx;
					cursor: pointer;
				}
			}

			.kewordsListItem {
				height: 80rpx;
				width: 100%;
				display: flex;
				align-items: center;
				justify-content: space-between;
				padding: 20rpx;
				border-bottom: 3rpx solid #e1e1e1;
				position: relative;

				.tipKeyord {
					flex: 1;
					min-width: 0;
					text-align: center;
				}

				input {
					flex: 0 0 33%;
					min-width: 0;
					height: 100%;
					text-align: center;
					border: 1rpx solid #e1e1e1;
					border-radius: 8rpx;
					padding: 0 10rpx;
				}

				.remove-btn {
					position: absolute;
					right: 10rpx;
					top: 50%;
					transform: translateY(-50%);
					width: 40rpx;
					height: 40rpx;
					background-color: #ff4444;
					color: white;
					border-radius: 50%;
					display: flex;
					align-items: center;
					justify-content: center;
					font-size: 32rpx;
					cursor: pointer;
					z-index: 99;
				}
			}

			.keep {
				width: 100%;
				height: 200rpx;
				display: flex;
				align-items: center;
				justify-content: center;

				.keepButton {
					display: flex;
					align-items: center;
					justify-content: center;
					width: 80%;
					padding: 20rpx;
					border-radius: 100rpx;
					background-color: #2A78FF;
					color: #fff;
					cursor: pointer;
				}
			}
		}

		.all {
			flex: 1;
			min-height: 0;
			width: 100%;
			display: flex;
			flex-direction: column;
			padding: 0 20rpx;

			.title {
				margin: 20rpx 0;
				font-size: 32rpx;
				color: #333;
			}

			.content {
				width: 100%;
				background-color: #F6F5F3;
				height: 400rpx;
				padding: 20rpx;
				border-radius: 16rpx;
			}

			.flexBox {
				flex: 1;
				min-height: 0;
				width: 100%;
			}

			.keep {
				width: 100%;
				height: 200rpx;
				display: flex;
				align-items: center;
				justify-content: center;

				.keepButton {
					display: flex;
					align-items: center;
					justify-content: center;
					width: 80%;
					padding: 20rpx;
					border-radius: 100rpx;
					background-color: #2A78FF;
					color: #fff;
					cursor: pointer;
				}
			}
		}

		.add {
			flex: 1;
			min-height: 0;
			width: 100%;
			display: flex;
			flex-direction: column;
			padding: 0 20rpx;

			.title {
				margin: 20rpx 0;
				font-size: 32rpx;
				color: #333;
			}

			.option {
				width: 100%;
				margin: 20rpx 0;
				display: flex;
				align-items: center;
			}

			.content {
				width: 100%;
				background-color: #F6F5F3;
				height: 400rpx;
				padding: 20rpx;
				border-radius: 16rpx;
			}

			.flexBox {
				flex: 1;
				min-height: 0;
				width: 100%;
			}

			.keep {
				width: 100%;
				height: 200rpx;
				display: flex;
				align-items: center;
				justify-content: center;

				.keepButton {
					display: flex;
					align-items: center;
					justify-content: center;
					width: 80%;
					padding: 20rpx;
					border-radius: 100rpx;
					background-color: #2A78FF;
					color: #fff;
					cursor: pointer;
				}
			}
		}
	}
</style>
