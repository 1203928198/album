<template>
	<!-- 需求「H5 多一个协议弹窗和勾选」：H5 专用协议弹窗。
	     样式复用项目既有协议弹窗口径（LoginGuide 的 agreement-modal-* / custom-checkbox 同一套配色与圆角），
	     不改配色、不改整体布局。仅 H5 编译（LoginGuide 里用 #ifdef H5 引入）。 -->
	<!-- 注意：外层 login-guide-overlay 上有 @tap="handleClose"，这里必须 .stop，
	     否则点协议弹窗遮罩会把整个登录弹窗一起关掉。 -->
	<view v-if="visible" class="h5-agreement-overlay" @tap.stop="onMaskTap">
		<view class="h5-agreement-panel" @tap.stop>
			<view class="h5-agreement-title">{{ docData.title }}</view>

			<scroll-view class="h5-agreement-scroll" scroll-y>
				<view class="h5-agreement-body">
					<view class="h5-doc-meta" v-for="(meta, mi) in docData.meta" :key="'m' + mi">{{ meta }}</view>

					<view class="h5-doc-intro" v-if="docData.intro && docData.intro.length">
						<view class="h5-doc-intro-text" v-for="(intro, ii) in docData.intro" :key="'i' + ii">{{ intro }}</view>
					</view>

					<view class="h5-doc-section" v-for="(section, si) in docData.sections" :key="'s' + si">
						<view class="h5-doc-section-title">{{ section.title }}</view>
						<view class="h5-doc-p" v-for="(block, bi) in section.blocks" :key="'s' + si + 'b' + bi"
							:class="{ 'h5-doc-p--indent': block.indent, 'h5-doc-p--subtitle': block.subtitle }">
							<text v-for="(part, pi) in block.parts" :key="'s' + si + 'b' + bi + 'p' + pi"
								:class="{ 'h5-doc-strong': part.b }">{{ part.t }}</text>
						</view>
					</view>

					<view class="h5-doc-footer" v-if="docData.footer">{{ docData.footer }}</view>
				</view>
			</scroll-view>

			<!-- 弹窗内切换协议：两份协议正文都在弹窗里看，不需要再跳整页 -->
			<view class="h5-agreement-tabs">
				<text class="h5-agreement-tab" :class="{ 'h5-agreement-tab--active': doc === 'user' }"
					@tap.stop="switchDoc('user')">《用户服务协议》</text>
				<text class="h5-agreement-tab" :class="{ 'h5-agreement-tab--active': doc === 'privacy' }"
					@tap.stop="switchDoc('privacy')">《隐私政策》</text>
			</view>

			<!-- 勾选：每次打开都重置为未勾选，必须用户主动勾选（不得默认勾选） -->
			<view class="h5-agreement-check" @tap.stop="toggleCheck">
				<view class="custom-checkbox">
					<view class="checkbox-inner" :class="{ 'checked': checked }">
						<u-icon v-if="checked" name="checkmark" color="#ffffff" size="16"></u-icon>
					</view>
				</view>
				<view class="h5-agreement-check-text">我已阅读并同意上述《用户服务协议》和《隐私政策》</view>
			</view>

			<view class="agreement-modal-btns">
				<view class="agreement-modal-btn btn-refuse" @tap.stop="onRefuse">不同意</view>
				<view class="agreement-modal-btn btn-agree" @tap.stop="onAgree">同意并继续</view>
			</view>
		</view>
	</view>
</template>

<script>
	// 协议正文数据源：由 scripts/gen-agreement-content.js 从 subpages/agreement/*.vue 生成，
	// 与协议页面同源（scripts/check-agreement-content-sync.js 防漂移）。
	import AGREEMENT_CONTENT from '@/utils/agreement-content.js'

	export default {
		name: 'H5AgreementPopup',
		props: {
			visible: {
				type: Boolean,
				default: false
			},
			// 打开时默认展示哪一份：user=用户服务协议 / privacy=隐私政策
			initialDoc: {
				type: String,
				default: 'user'
			}
		},
		data() {
			return {
				doc: 'user',
				checked: false
			}
		},
		computed: {
			docData() {
				return AGREEMENT_CONTENT[this.doc] || AGREEMENT_CONTENT.user
			}
		},
		watch: {
			visible(newVal) {
				if (!newVal) return
				// 每次打开都回到未勾选状态：协议同意必须是用户的主动动作
				this.checked = false
				this.doc = this.initialDoc === 'privacy' ? 'privacy' : 'user'
			}
		},
		methods: {
			switchDoc(doc) {
				this.doc = doc === 'privacy' ? 'privacy' : 'user'
			},
			toggleCheck() {
				this.checked = !this.checked
			},
			onAgree() {
				// 未勾选：给出明确提示，且不放行（父组件不会收到 agree，登录动作继续被拦住）
				if (!this.checked) {
					uni.showToast({
						title: '请先阅读并勾选同意《用户服务协议》和《隐私政策》',
						icon: 'none',
						duration: 2000
					})
					return
				}
				this.$emit('agree')
			},
			onRefuse() {
				this.$emit('refuse')
			},
			onMaskTap() {
				// 点遮罩＝未同意（不产生同意状态）；父组件只在有被拦截的登录动作时给提示
				this.$emit('refuse')
			}
		}
	}
</script>

<style scoped lang="scss">
	.h5-agreement-overlay {
		position: absolute;
		inset: 0;
		background: rgba(0, 0, 0, 0.45);
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 40rpx;
		z-index: 10002;
	}

	.h5-agreement-panel {
		width: 100%;
		max-width: 620rpx;
		background: #fff;
		border-radius: 24rpx;
		padding: 40rpx 32rpx 32rpx;
		display: flex;
		flex-direction: column;
	}

	.h5-agreement-title {
		font-size: 32rpx;
		font-weight: 600;
		color: #333;
		text-align: center;
		margin-bottom: 24rpx;
	}

	.h5-agreement-scroll {
		height: 46vh;
		max-height: 640rpx;
	}

	.h5-agreement-body {
		padding-right: 8rpx;
	}

	.h5-doc-meta {
		font-size: 22rpx;
		color: #999;
		text-align: center;
		margin-bottom: 8rpx;
	}

	.h5-doc-intro {
		margin-top: 20rpx;
		padding: 16rpx;
		background-color: #f7f8fa;
		border-radius: 8rpx;
	}

	.h5-doc-intro-text {
		font-size: 24rpx;
		color: #666;
		line-height: 1.7;
		margin-bottom: 10rpx;
	}

	.h5-doc-section {
		margin-top: 28rpx;
	}

	.h5-doc-section-title {
		font-size: 28rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 14rpx;
		line-height: 1.6;
	}

	.h5-doc-p {
		font-size: 24rpx;
		color: #666;
		line-height: 1.7;
		margin-bottom: 12rpx;
	}

	.h5-doc-p--indent {
		padding-left: 32rpx;
		word-break: break-all;
	}

	/* 对应协议页的 .section-subtitle（SDK 名称等小节标题） */
	.h5-doc-p--subtitle {
		font-size: 26rpx;
		font-weight: 600;
		color: #333;
		margin-top: 16rpx;
	}

	/* 对应协议页的 .overstriking（加粗字段名） */
	.h5-doc-strong {
		font-weight: bold;
	}

	.h5-doc-footer {
		margin-top: 40rpx;
		padding-top: 20rpx;
		border-top: 1px solid #eee;
		font-size: 24rpx;
		color: #999;
		text-align: center;
	}

	.h5-agreement-tabs {
		display: flex;
		justify-content: center;
		gap: 24rpx;
		margin-top: 20rpx;
	}

	.h5-agreement-tab {
		font-size: 24rpx;
		color: #45c160;
	}

	.h5-agreement-tab--active {
		font-weight: 600;
		text-decoration: underline;
	}

	.h5-agreement-check {
		display: flex;
		align-items: flex-start;
		margin-top: 24rpx;
	}

	/* 以下勾选框与按钮样式与 LoginGuide 既有协议弹窗逐字一致（同配色、同圆角） */
	.custom-checkbox {
		width: 36rpx;
		height: 36rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		margin-right: 10rpx;
		flex-shrink: 0;
	}

	.checkbox-inner {
		width: 28rpx;
		height: 28rpx;
		border-radius: 50%;
		border: 1rpx solid #ddd;
		display: flex;
		align-items: center;
		justify-content: center;
		transition: all 0.2s;

		&.checked {
			background-color: #45c160;
			border-color: #45c160;
		}
	}

	.h5-agreement-check-text {
		flex: 1;
		font-size: 22rpx;
		color: #999;
		line-height: 1.4;
	}

	.agreement-modal-btns {
		display: flex;
		gap: 20rpx;
		margin-top: 24rpx;
	}

	.agreement-modal-btn {
		flex: 1;
		height: 80rpx;
		border-radius: 40rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		font-size: 28rpx;
	}

	.btn-refuse {
		background: #f2f3f5;
		color: #666;
	}

	.btn-agree {
		background: #45c160;
		color: #fff;
	}
</style>
