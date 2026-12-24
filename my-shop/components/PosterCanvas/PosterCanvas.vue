<template>
	<canvas
		canvas-id="posterCanvas"
		class="poster-canvas h5-clamp-ignore"
		:style="{ width: canvasWidth + 'px', height: canvasHeight + 'px' }"
	/>
</template>

<script>
	import { createProductPoster } from './services';

	/**
	 * 海报画布组件
	 * 内部持有 canvas，通过 generate 方法生成商品分享海报
	 */
	export default {
		name: 'PosterCanvas',
		data() {
			return {
				canvasWidth: 750,
				canvasHeight: 1200
			};
		},
		created() {
			// 【2026-10-30 性能优化｜大微信分享秒级响应】
			// 画布串行锁（非响应式成员，刻意不放进 data，避免 Vue 去观察 Promise）：
			// 分享面板可能在「打开面板时预取/预热」和「用户点击分享」两个时机都请求出图，
			// 同一个 canvas 并发 draw 会互相覆盖内容，导致导出到一半的图或白图。
			// 这里用 Promise 链把生成任务排成队列：同一时刻只有一个任务持有画布，后到的等前一个结束。
			this.posterTaskChain = Promise.resolve();
		},
		methods: {
			/**
			 * 等待画布元素的实际尺寸与目标尺寸一致。
			 *
			 * 背景：uni-app H5 的 canvasToTempFilePath 取样宽度取 min(传入 width, 画布 offsetWidth)，
			 * 高度同理。画布的 DOM 尺寸/缓冲区尺寸由 uni 的 resize 传感器异步同步，
			 * 如果在尺寸还没生效时就开始绘制和导出，会出现：
			 *   1) 画布仍停留在上一张海报的高度，导出底部出现黑边；
			 *   2) 画布宽度被外部样式收窄，导出只取到左侧一部分并横向拉伸。
			 * 因此这里轮询到“DOM 尺寸 + canvas 缓冲区尺寸”都达标后再返回。
			 *
			 * 【2026-10-30 性能优化】轮询间隔 50ms → 16ms（约一帧），超时 800ms → 400ms：
			 * 尺寸同步通常在 2~3 帧内完成，原 50ms 间隔会让每次出图白白多等 50~150ms；
			 * 超时上限收紧是因为即使超时也会继续出图（不是硬失败），没必要等 800ms。
			 * 注意：小程序 / App 的 $el 不是 DOM 节点，会直接放行，本方法只影响 H5。
			 *
			 * @param {number} width 目标宽度（画布坐标，单位 px）
			 * @param {number} height 目标高度（画布坐标，单位 px）
			 * @returns {Promise<void>} 尺寸就绪或超时后 resolve（超时也继续，避免永久卡住）
			 */
			waitForCanvasSize(width, height) {
				return new Promise((resolve) => {
					const el = this.$el;
					// 非 H5（小程序/App）的 $el 不是 DOM 节点，没有 offsetWidth，直接放行
					if (!el || typeof el.offsetWidth !== 'number') {
						resolve();
						return;
					}
					const startedAt = Date.now();
					const canvasEl = typeof el.querySelector === 'function' ? el.querySelector('canvas') : null;
					const check = () => {
						const domReady = Math.abs(el.offsetWidth - width) <= 1 &&
							Math.abs(el.offsetHeight - height) <= 1;
						// canvas 的 width/height 属性是真实缓冲区尺寸（= CSS 尺寸 × 像素比）。
						// 这里用「缓冲区宽度 / DOM 宽度」反推当前像素比，而不是直接读 devicePixelRatio：
						// uni 在 hidpi 关闭时缓冲区就是 1 倍，写死 DPR 会被误判成“永远没准备好”。
						// 只有缓冲区也跟着变大，才说明 resize 传感器已经把新尺寸同步好了。
						const ratio = canvasEl && el.offsetWidth > 0 ? canvasEl.width / el.offsetWidth : 1;
						const bufferReady = !canvasEl || (
							canvasEl.width >= width * ratio - 1 && canvasEl.height >= height * ratio - 1
						);
						if ((domReady && bufferReady) || Date.now() - startedAt > 400) {
							resolve();
							return;
						}
						setTimeout(check, 16);
					};
					check();
				});
			},
			/**
			 * 生成商品分享海报（对外入口，内部串行排队）。
			 *
			 * 【2026-10-30 性能优化｜大微信分享秒级响应】两处改动：
			 * 1) 去掉改动前的「先把画布重置为 750×1200 + 等待尺寸同步」这一步。
			 *    版式算完后 onSizeChange(W,H) 本来就会把画布调到最终尺寸并轮询到就绪，
			 *    前面的重置只是多了一轮无效 resize 等待（H5 上最多多等 400ms）。
			 * 2) 生成任务用 Promise 队列串行化（见 created 里的 posterTaskChain 说明），
			 *    避免「面板预取/预热」与「用户点击」并发绘制同一个画布。
			 *
			 * 对外行为（入参、返回值、异常）与改动前完全一致，调用方无需改动。
			 *
			 * @param {Object} product 商品对象
			 * @param {Object} options { miniCode?: boolean, withLink?: boolean, puzzle?: boolean, selectedImages?: Array }
			 * @returns {Promise<string>} 海报临时文件路径
			 */
			generate(product, options = {}) {
				if (!product) {
					return Promise.reject(new Error('商品信息不完整'));
				}
				const run = () => this.renderPoster(product, options);
				const previous = this.posterTaskChain || Promise.resolve();
				// 用同一个 run 处理成功/失败两种前序状态：前一个任务失败不能卡死后续任务
				const current = previous.then(run, run);
				// 队列本身吞掉异常，避免未处理的 rejection（异常仍会通过 current 返回给调用方）
				this.posterTaskChain = current.then(() => undefined, () => undefined);
				return current;
			},
			/**
			 * 实际出图逻辑（由 generate 排进队列后调用）。
			 * @param {Object} product 商品对象
			 * @param {Object} options 生成选项，见 generate 注释
			 * @returns {Promise<string>} 海报临时文件路径
			 */
			async renderPoster(product, options = {}) {
				return createProductPoster({
					product,
					options,
					component: this,
					canvasId: 'posterCanvas',
					onSizeChange: async (width, height) => {
						this.canvasWidth = width;
						this.canvasHeight = height;
						await this.$nextTick();
						// 必须等画布缓冲区真正变成目标尺寸后再绘制，否则导出会沿用上一张的尺寸
						await this.waitForCanvasSize(width, height);
					}
				});
			}
		}
	};
</script>

<style scoped>
	.poster-canvas {
		position: fixed;
		left: -9999px;
		top: -9999px;
		pointer-events: none;
		opacity: 0;
		z-index: -10;
	}
</style>
