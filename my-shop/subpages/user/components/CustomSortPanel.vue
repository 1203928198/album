<template>
	<!-- 自定义排序弹层（3 关联需求，参考小程序 UI）：
	     长按「移动」把手拖动商品调整顺序，拖动结束把落点通过
	     /product/{id}/refresh 指定位置接口持久化（update_time 口径，与服务端排序一致）。
	     注意：必须挂在 scroll-view 外（与 sortPopup 同层），否则 fixed 弹层会被裁切。 -->
	<uni-popup ref="popup" type="bottom" border-radius="24">
		<view class="custom-sort">
			<view class="custom-sort__header">
				<view class="custom-sort__collapse" @tap="close">
					<u-icon name="arrow-down" size="22" color="#909399"></u-icon>
				</view>
				<view class="custom-sort__title">自定义排序</view>
				<view class="custom-sort__subtitle">按更新时间排序 · 长按「移动」拖动调整</view>
			</view>

			<!-- 首次打开的操作提示气泡 -->
			<view v-if="showHint" class="custom-sort__hint">可拖动改顺序</view>

			<scroll-view class="custom-sort__list" scroll-y>
				<view v-if="loading" class="custom-sort__state">
					<u-loading mode="circle" size="32"></u-loading>
					<text style="margin-left: 10rpx;">正在加载...</text>
				</view>
				<view v-else-if="!rows.length" class="custom-sort__state">暂无已发布商品</view>
				<template v-else>
					<view v-for="(item, idx) in rows" :key="item.id" class="custom-sort__row"
						:class="{ 'custom-sort__row--dragging': dragIndex === idx }">
						<text class="custom-sort__order">{{ idx + 1 }}</text>
						<image class="custom-sort__thumb" :src="getItemThumb(item)" mode="aspectFill" />
						<text class="custom-sort__name">{{ getItemName(item) }}</text>
						<view class="custom-sort__handle" @click.stop @touchstart="onDragTouchStart(idx, $event)"
							@longpress="onDragActivate" @touchmove.stop.prevent="onDragTouchMove($event)"
							@touchend="onDragTouchEnd" @touchcancel="onDragTouchEnd">
							<u-icon name="list" color="#909399" size="30"></u-icon>
							<text class="custom-sort__handle-text">移动</text>
						</view>
					</view>
					<view class="custom-sort__state custom-sort__state--foot">拖动结束后自动保存顺序</view>
					<view class="custom-sort__safe-bottom"></view>
				</template>
			</scroll-view>
		</view>
	</uni-popup>
</template>

<script>
import { getListThumbUrl } from "@/utils/imageUrl.js";
import { uploadUrl } from "@/utils/BaseUrl";

const SORT_PANEL_PAGE_SIZE = 50;

export default {
	name: "CustomSortPanel",
	props: {
		// 店铺用户ID：面板商品列表的数据源
		userId: {
			type: [String, Number],
			default: "",
		},
	},
	data() {
		return {
			rows: [],
			loading: false,
			saving: false,
			showHint: false,
			// 竞态序号：必须不以 _ 开头——Vue2 不把 _/$ 开头的 data 属性代理到实例上，
			// this.requestSeq 会是 undefined，++ 后变 NaN，seq 恒不相等导致 loading 永不复位
			requestSeq: 0,
			// 拖动排序状态（长按把手激活后才可拖动，模式同 signboardEditor）
			dragIndex: -1,
			pendingDragIndex: -1,
			dragStartY: 0,
			dragCurrentY: 0,
			dragMoved: false,
		};
	},
	beforeDestroy() {
		if (this._hintTimer) {
			clearTimeout(this._hintTimer);
			this._hintTimer = null;
		}
	},
	methods: {
		open() {
			this.$nextTick(() => {
				if (this.$refs.popup) this.$refs.popup.open();
				this.fetchRows();
				// 首次打开展示 3 秒操作提示
				this.showHint = true;
				if (this._hintTimer) clearTimeout(this._hintTimer);
				this._hintTimer = setTimeout(() => {
					this.showHint = false;
					this._hintTimer = null;
				}, 3000);
			});
		},
		close() {
			if (this.$refs.popup) this.$refs.popup.close();
		},
		async fetchRows() {
			const seq = ++this.requestSeq;
			const startAt = Date.now();
			this.loading = true;
			try {
				if (!this.userId) throw new Error("缺少店铺用户ID");
				const data = await this.$get(
					`/product/user/${this.userId}`,
					{ page: 1, size: SORT_PANEL_PAGE_SIZE, sortType: "updated" },
					{ showLoading: false }
				);
				const list = this.normalizeList(data).filter(
					(item) => !item || item.status === undefined || Number(item.status) === 1
				);
				// 诊断日志：区分「数据没回来」与「数据回来了没渲染」
				console.log(`[自定义排序] 数据已返回 ${list.length} 条 | seq有效:${seq === this.requestSeq} | 耗时${Date.now() - startAt}ms`,
					{ seq, currentSeq: this.requestSeq, topKeys: data && typeof data === "object" ? Object.keys(data) : typeof data });
				if (seq === this.requestSeq) {
					this.rows = list;
					this.loading = false;
				}
			} catch (error) {
				console.error("[自定义排序] 加载商品列表失败", error);
				if (seq === this.requestSeq) {
					this.rows = [];
					this.loading = false;
				}
			}
		},
		normalizeList(data) {
			// $get 返回 {success,code,message,data} 包装；列表体在 data.data，
			// 后端 ProductPageResult 的数组字段是 products（兼容 list/records/rows）
			let payload = data;
			if (payload && typeof payload === "object" && !Array.isArray(payload)) {
				const inner = payload.data && typeof payload.data === "object" && !Array.isArray(payload.data)
					? payload.data : null;
				payload = payload.list || payload.records || payload.rows || payload.products
					|| (inner ? (inner.list || inner.records || inner.rows || inner.products) : payload.data);
			}
			return Array.isArray(payload) ? payload : [];
		},
		getItemName(item) {
			return (item && (item.name || item.title || item.description)) || "未命名商品";
		},
		getItemThumb(item) {
			if (!item) return "";
			let raw = item.mainImageThumbnail || item.mainImage || "";
			if (!raw) {
				const list = this.parseMediaList(item.imageList || item.images || item.image_list);
				raw = list[0] || "";
			}
			if (!raw || typeof raw !== "string") return "";
			try {
				return getListThumbUrl(raw, uploadUrl, 320) || raw;
			} catch (e) {
				return raw;
			}
		},
		parseMediaList(value) {
			if (Array.isArray(value)) return value;
			if (typeof value !== "string" || !value) return [];
			try {
				const parsed = JSON.parse(value);
				return Array.isArray(parsed) ? parsed : [];
			} catch (e) {
				return value.split(",").filter(Boolean);
			}
		},

		// ==================== 拖动排序（长按把手激活） ====================
		onDragTouchStart(index, event) {
			if (this.saving) return;
			this.pendingDragIndex = index;
			this.dragStartY = event.touches[0].clientY;
			this.dragCurrentY = this.dragStartY;
			this.dragMoved = false;
		},
		onDragActivate() {
			if (this.pendingDragIndex === -1 || this.saving) return;
			this.dragIndex = this.pendingDragIndex;
			try {
				uni.vibrateShort({});
			} catch (e) { /* 部分平台不支持震动，静默 */ }
		},
		onDragTouchMove(event) {
			if (this.dragIndex === -1) return;

			this.dragCurrentY = event.touches[0].clientY;
			const deltaY = this.dragCurrentY - this.dragStartY;
			// 超过 3px 才算有效拖动，避免点按误触
			if (Math.abs(deltaY) < 3) return;

			this.dragMoved = true;
			const direction = deltaY > 0 ? 1 : -1;
			const targetIndex = this.dragIndex + direction;
			if (targetIndex < 0 || targetIndex >= this.rows.length) return;

			// 逐行交换，视觉上即"拖着商品滑动"
			const temp = this.rows[this.dragIndex];
			this.$set(this.rows, this.dragIndex, this.rows[targetIndex]);
			this.$set(this.rows, targetIndex, temp);

			this.dragIndex = targetIndex;
			this.dragStartY = this.dragCurrentY;
		},
		onDragTouchEnd() {
			if (this.dragIndex === -1) {
				this.pendingDragIndex = -1;
				return;
			}
			const finalIndex = this.dragIndex;
			const moved = this.dragMoved;
			this.dragIndex = -1;
			this.pendingDragIndex = -1;
			this.dragStartY = 0;
			this.dragCurrentY = 0;
			this.dragMoved = false;
			if (moved) this.persistOrder(finalIndex);
		},

		// ==================== 顺序持久化（复用指定位置刷新接口） ====================
		// 拖到第 1 位 → 常规刷新（update_time = now，排最前）；
		// 拖到第 k 位 → 设为前一个商品 update_time - 1s（position=after），正好落在其后面。
		async persistOrder(finalIndex) {
			const item = this.rows[finalIndex];
			if (!item || item.id == null) return;
			this.saving = true;
			uni.showLoading({ title: "保存中...", });
			try {
				let result;
				if (finalIndex === 0) {
					result = await this.$post(`/product/${item.id}/refresh`, {}, { showLoading: false });
				} else {
					const prev = this.rows[finalIndex - 1];
					if (!prev || prev.id == null) throw new Error("参照商品缺失");
					result = await this.$post(
						`/product/${item.id}/refresh`,
						{ targetProductId: prev.id, position: "after" },
						{ showLoading: false }
					);
				}
				uni.hideLoading();
				if (result && (result.success || result.code === 200)) {
					uni.showToast({ title: "顺序已保存", icon: "success" });
					// 通知宿主按新顺序同步店铺列表
					this.$emit("sorted", { productId: item.id, index: finalIndex });
				} else {
					uni.showToast({ title: (result && result.message) || "保存失败", icon: "none" });
					this.fetchRows(); // 与服务端对齐，回滚本地顺序
				}
			} catch (error) {
				uni.hideLoading();
				console.error("[自定义排序] 保存顺序失败", error);
				uni.showToast({ title: "保存失败，请稍后重试", icon: "none" });
				this.fetchRows();
			} finally {
				this.saving = false;
			}
		},
	},
};
</script>

<style lang="scss" scoped>
.custom-sort {
	display: flex;
	flex-direction: column;
	max-height: 80vh;
	background: #fff;
	border-radius: 24rpx 24rpx 0 0;
	overflow: hidden;
	position: relative;

	&__header {
		position: relative;
		padding: 30rpx 0 8rpx;
		text-align: center;
	}

	&__collapse {
		position: absolute;
		left: 24rpx;
		top: 24rpx;
		width: 56rpx;
		height: 56rpx;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	&__title {
		font-size: 34rpx;
		font-weight: 600;
		color: #1a1a1a;
	}

	&__subtitle {
		margin-top: 6rpx;
		font-size: 22rpx;
		color: #909399;
	}

	&__hint {
		position: absolute;
		right: 40rpx;
		top: 96rpx;
		z-index: 10;
		padding: 10rpx 20rpx;
		background: rgba(0, 0, 0, 0.75);
		color: #fff;
		font-size: 22rpx;
		border-radius: 10rpx;

		&::after {
			content: "";
			position: absolute;
			right: 26rpx;
			bottom: -10rpx;
			border: 10rpx solid transparent;
			border-top-color: rgba(0, 0, 0, 0.75);
			border-bottom: none;
		}
	}

	&__list {
		flex: 1;
		max-height: 62vh;
		padding: 0 24rpx;
		box-sizing: border-box;
	}

	&__state {
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 60rpx 0;
		font-size: 26rpx;
		color: #909399;

		&--foot {
			padding: 24rpx 0;
			font-size: 22rpx;
		}
	}

	&__row {
		display: flex;
		align-items: center;
		gap: 16rpx;
		padding: 20rpx 0;
		background: #fff;
		transition: transform 0.1s ease, box-shadow 0.1s ease;

		& + & {
			border-top: 1rpx solid #f2f3f5;
		}

		&--dragging {
			transform: scale(1.01);
			box-shadow: 0 8rpx 24rpx rgba(0, 0, 0, 0.12);
			border-radius: 12rpx;
			z-index: 100;
			position: relative;
		}
	}

	&__order {
		flex-shrink: 0;
		width: 40rpx;
		font-size: 24rpx;
		color: #909399;
		text-align: center;
	}

	&__thumb {
		flex-shrink: 0;
		width: 96rpx;
		height: 96rpx;
		border-radius: 12rpx;
		background: #f0f0f0;
	}

	&__name {
		flex: 1;
		min-width: 0;
		font-size: 28rpx;
		color: #1a1a1a;
		line-height: 1.4;
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 2;
		overflow: hidden;
	}

	&__handle {
		flex-shrink: 0;
		display: flex;
		flex-direction: column;
		align-items: center;
		gap: 4rpx;
		padding: 12rpx 8rpx 12rpx 24rpx;
	}

	&__handle-text {
		font-size: 20rpx;
		color: #909399;
	}

	&__safe-bottom {
		height: calc(24rpx + env(safe-area-inset-bottom));
	}
}
</style>
