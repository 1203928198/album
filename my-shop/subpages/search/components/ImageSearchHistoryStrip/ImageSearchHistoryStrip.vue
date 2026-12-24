<template>
		<!--
		搜图历史图片带（拼多多"按图搜同款"页顶部的横向图片条）

		需求背景（2026-11-01）：甲方要求「全部新增搜图入口交互统一，参考拼多多截图多图搜图效果」，
		拍照后进入的搜图页面顶部要有一条可左右滑动的图片：当前这张图在最前并高亮，
		后面是本账号历史搜图用过的图片，最右是一个虚线「+」用于再拍一张 / 从相册选一张。

		2026-11-02 调整（甲方给新截图，要求严格按截图排布）：
		图片条放在页面标题下方、单独占一行（横向可滑动，不再塞进导航栏），
		缩略图 96rpx；选中态用红色描边（页面主色为拼多多红），不再用蓝色描边 + 右下角圆点，
		选中与否只靠描边区分，避免小图上的角标糊成一团。

		设计约束：
		1) 这里只负责"画"和"抛事件"，不读写 storage、不发请求 —— 数据与去重逻辑在
		   utils/imageSearchHistory.js，页面负责编排，便于以后别的页面复用这条带子。
		2) 长按删除必须二次确认：历史图是用户自己搜过的图，误删无法恢复（文件也已被移除引用）。
		3) 缩略图加载失败时给出灰底占位（不显示裂图标），并且点击时由页面提示"图片已失效"。
	-->
	<scroll-view scroll-x class="history-strip" :show-scrollbar="false" :scroll-with-animation="true">
		<view class="history-strip__inner">
			<!-- 历史图片：active 表示"当前正在用它搜图"，用蓝色描边区分 -->
			<view
				v-for="item in items"
				:key="item.id"
				class="history-strip__item"
				:class="{ 'history-strip__item--active': item.id === activeId }"
				@click="handleSelect(item)"
				@longpress="handleLongPress(item)"
			>
				<image
					v-if="!failedIds[item.id]"
					class="history-strip__thumb"
					:src="item.filePath"
					mode="aspectFill"
					@error="handleImageError(item)"
				></image>
				<!-- 图片文件已被系统清理 / 路径失效：灰底 + 图标占位，避免整条带子出现裂图 -->
				<view v-else class="history-strip__thumb history-strip__thumb--broken">
					<u-icon name="photo" size="30" color="#b7bfcc"></u-icon>
				</view>
				<!-- 当前选中角标：告诉用户"现在搜的是这一张" -->
				<view v-if="item.id === activeId" class="history-strip__badge"></view>
			</view>

			<!-- 新增图片：虚线加号块。点击后由页面弹出「拍摄 / 从手机相册选择 / 从微信聊天选择」 -->
			<view v-if="showAdd" class="history-strip__add" @click="handleAdd">
				<text class="history-strip__add-icon">+</text>
				<text class="history-strip__add-text">{{ addText }}</text>
			</view>

			<!-- 空态提示：一张图都没有时给一句引导，否则只有孤零零的「+」会让人不知道这里是干什么的 -->
			<view v-if="!items.length && !showAdd" class="history-strip__empty">
				<text class="history-strip__empty-text">{{ emptyText }}</text>
			</view>
		</view>
	</scroll-view>
</template>

<script>
	export default {
		name: 'ImageSearchHistoryStrip',
		props: {
			/** 历史记录列表，元素形如 { id, filePath, createdAt }，顺序即展示顺序（最新的在前） */
			items: {
				type: Array,
				default: () => []
			},
			/** 当前正在使用的记录 id（高亮描边）；为空表示"还没开始搜" */
			activeId: {
				type: String,
				default: ''
			},
			/** 是否展示「+」新增块 */
			showAdd: {
				type: Boolean,
				default: true
			},
			/** 「+」下面的文案（不同页面可以叫「拍照」或「添加图片」） */
			addText: {
				type: String,
				default: '拍照'
			},
			/** 一张图都没有时的提示文案 */
			emptyText: {
				type: String,
				default: '还没有搜图记录，点「+」拍一张试试'
			}
		},
		data() {
			return {
				// 加载失败的记录 id 集合（对象形式便于模板直接 history-strip 判断）
				failedIds: {}
			};
		},
		methods: {
			/**
			 * 点击某张历史图。
			 * 由页面决定"同一张图再点一次"是忽略还是重搜，组件只负责把记录抛出去。
			 */
			handleSelect(item) {
				if (!item || !item.id) return;
				this.$emit('select', item);
			},
			/**
			 * 长按删除：二次确认后再抛 remove。
			 * 不直接删除的原因：长按是静默手势，用户很可能只是按住滑动时误触，
			 * 没有确认弹窗就会出现"历史图莫名少了一张"的投诉。
			 */
			handleLongPress(item) {
				if (!item || !item.id) return;
				uni.showModal({
					title: '删除搜图记录',
					content: '删除后这条搜图记录不再显示，不影响已搜到的商品。',
					confirmText: '删除',
					confirmColor: '#e54d42',
					success: (res) => {
						if (res && res.confirm) this.$emit('remove', item);
					}
				});
			},
			/** 点击「+」：来源选择弹窗由页面负责，这里只发事件 */
			handleAdd() {
				this.$emit('add');
			},
			/**
			 * 缩略图加载失败：记下 id 并切到灰底占位。
			 * 常见原因 = 临时文件已被系统清理（App 重启、小程序缓存回收），
			 * 不影响用户继续用其它图搜图，所以不做任何全局提示。
			 */
			handleImageError(item) {
				if (!item || !item.id) return;
				this.$set(this.failedIds, item.id, true);
			}
		}
	};
</script>

<style lang="scss" scoped>
	/*
		2026-11-02 按新截图重排：整条带子放在标题下方、单独一行横向滑动，缩略图 96rpx。
		它是普通文档流里的一行（不再放进 44px 导航栏），所以尺寸不受导航栏高度限制；
		页面负责给这行加白底和内边距（.isp__strip）。
	*/
	.history-strip {
		width: 100%;
		// 显式给高度：scroll-view 在个别机型/基础库上会因"内容未撑开"而塌陷成 0 高，
		// 表现就是"图片条什么都不显示"。高度与缩略图一致（96rpx），不额外留白。
		height: 96rpx;
		/*
			2026-11-02 甲方反馈"缩略图背景还是黑色"：
			scroll-view 是原生容器，它是**透明**的，透明度叠到了宿主/页面上；
			而部分安卓机型的 WebView 在 GPU 合成层上会把"透明 + overflow 裁剪"的区域画成黑色
			（尤其 x 方向滚动容器）。因此这里给滚动容器本身也铺白底，不让它透出下层。
			（用 background-color 而不是 background 简写：避免把父级/继承的其它背景属性重置掉。）
		*/
		background-color: #ffffff;
		// 横向滚动：内容由 inner 的 inline-flex 决定宽度
		white-space: nowrap;
	}

	.history-strip__inner {
		display: inline-flex;
		align-items: center;
		// 左右内边距由页面容器（.isp__strip）统一给，这里保持 0，避免双份留白
		padding: 0;
		// 同上层原因：内层也铺白底，杜绝透明区域被合成层画黑
		background-color: #ffffff;
	}

	.history-strip__item {
		position: relative;
		flex: 0 0 auto;
		width: 96rpx;
		height: 96rpx;
		margin-right: 12rpx;
		border-radius: 10rpx;
		overflow: hidden;
		// 2026-11-02 甲方要求：历史图片底色改成白色（原来是浅灰 #f2f4f7）
		background: #ffffff;
		// 默认描边透明，选中时换成拼多多红（与页面筛选栏、价格色统一），切换不产生尺寸跳动
		border: 3rpx solid transparent;
		box-sizing: border-box;

		&--active {
			border-color: #e02e24;
		}
	}

	.history-strip__thumb {
		width: 100%;
		height: 100%;
		display: block;
		// 图片还没解码完成 / 本身带透明通道时，露出来的应该是白底（甲方要求白色底色）
		background-color: #ffffff;
		// 图文模式下缩略图统一裁切成方形（圆角由外层 item 的 overflow:hidden 负责）
		border-radius: 8rpx;

		&--broken {
			display: flex;
			align-items: center;
			justify-content: center;
			// 加载失败时同样保持白底（甲方要求），只显示灰色图片图标
			background: #ffffff;
		}
	}

	// 选中状态已由红色描边表达，小图上再放角标会糊成一团，直接隐藏
	.history-strip__badge {
		display: none;
	}

	.history-strip__add {
		flex: 0 0 auto;
		width: 96rpx;
		height: 96rpx;
		border-radius: 10rpx;
		// 虚线框：与实线缩略图区分"这不是一张图，是一个动作"
		border: 2rpx dashed #c5cdda;
		background: #ffffff;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;

		&:active {
			background: #eef2f8;
		}
	}

	.history-strip__add-icon {
		font-size: 48rpx;
		line-height: 48rpx;
		color: #8a94a6;
	}

	// 只保留「+」，下方不放文字（加号本身已足够表意，也更贴合截图）
	.history-strip__add-text {
		display: none;
	}

	.history-strip__empty {
		flex: 0 0 auto;
		display: flex;
		align-items: center;
		padding-left: 8rpx;
	}

	.history-strip__empty-text {
		font-size: 22rpx;
		color: #9aa4b5;
	}
</style>
