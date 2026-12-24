<template>
	<!-- 刷新至指定位置弹层（，参考小程序交互）：
	     顶部「当前商品」卡片 + 搜索框 + 商品列表，
	     每行可把刷新的商品插到该商品「前面 / 后面」（按更新时间排序的口径）。
	     注意：必须挂在 scroll-view 外（与 sortPopup 同层），否则 fixed 弹层会被裁切。 -->
	<uni-popup ref="popup" type="bottom" border-radius="24">
		<view class="refresh-picker">
			<view class="refresh-picker__header">
				<view class="refresh-picker__collapse" @tap="close">
					<u-icon name="arrow-down" size="22" color="#909399"></u-icon>
				</view>
				<view class="refresh-picker__title">刷新至指定位置</view>
				<view class="refresh-picker__subtitle">{{ isCreatedMode ? '按发布时间排序 · 仅可选同一天发布的商品' : '按更新时间排序' }}</view>
			</view>

			<!-- 当前商品（正在刷新的商品） -->
			<view class="refresh-picker__current" v-if="currentProduct && currentProduct.id">
				<view class="refresh-picker__current-tag">当前商品</view>
				<image class="refresh-picker__thumb refresh-picker__thumb--current" :src="getItemThumb(currentProduct)"
					mode="aspectFill" />
				<text class="refresh-picker__name refresh-picker__name--current">{{ getItemName(currentProduct) }}</text>
			</view>

			<!-- 搜索 -->
			<view class="refresh-picker__search">
				<u-icon name="search" size="28" color="#8a8a8a"></u-icon>
				<input class="refresh-picker__search-input" v-model="keyword" placeholder="搜索商品标题"
					confirm-type="search" @input="onKeywordInput" />
				<u-icon v-if="keyword" name="close-circle-fill" size="30" color="#c0c4cc"
					@tap="clearKeyword"></u-icon>
			</view>

			<scroll-view class="refresh-picker__list" scroll-y>
				<view v-if="loading" class="refresh-picker__state">
					<u-loading mode="circle" size="32"></u-loading>
					<text style="margin-left: 10rpx;">正在加载...</text>
				</view>
				<view v-else-if="!rows.length" class="refresh-picker__state">没有匹配的商品</view>
				<template v-else>
					<view v-for="item in rows" :key="item.id" class="refresh-picker__row">
						<image class="refresh-picker__thumb" :src="getItemThumb(item)" mode="aspectFill" />
						<view class="refresh-picker__row-main">
							<text class="refresh-picker__name">{{ getItemName(item) }}</text>
							<view class="refresh-picker__actions">
								<text class="refresh-picker__actions-label">刷新至该产品的</text>
								<view class="refresh-picker__btn" @tap="pick(item, 'before')">
									<u-icon name="arrow-up" size="18" color="#3576f5"></u-icon>
									<text>前面</text>
								</view>
								<view class="refresh-picker__btn" @tap="pick(item, 'after')">
									<u-icon name="arrow-down" size="18" color="#3576f5"></u-icon>
									<text>后面</text>
								</view>
							</view>
						</view>
					</view>
					<view class="refresh-picker__state refresh-picker__state--foot">仅展示已发布的商品</view>
				</template>
				<view class="refresh-picker__safe-bottom"></view>
			</scroll-view>
		</view>
	</uni-popup>
</template>

<script>
import { getListThumbUrl } from "@/utils/imageUrl.js";
import { uploadUrl } from "@/utils/BaseUrl";

const PICKER_PAGE_SIZE = 50;
// 按发布时间排序口径下判定"同一时间组"用的发布时间字段（与服务端 create_time 口径一致）
const PUBLISH_DAY_FIELDS = [
	"createTime",
	"create_time",
	"createdAt",
	"created_at",
	"relaCreateTime",
	"rela_create_time",
];

export default {
	name: "RefreshPositionPicker",
	props: {
		// 正在刷新的商品（「当前商品」卡片）
		currentProduct: {
			type: Object,
			default: null,
		},
		// 店铺用户ID：有值时走服务端搜索，保证大店铺也能找到目标商品
		userId: {
			type: [String, Number],
			default: "",
		},
		// 宿主页已加载的商品列表：服务端请求失败时的本地兜底数据源
		loadedProducts: {
			type: Array,
			default: () => [],
		},
		// 宿主页当前排序口径：created=按发布时间（参照商品限定同一天时间组）；其余=按更新时间
		sortType: {
			type: String,
			default: "updated",
		},
	},
	computed: {
		isCreatedMode() {
			return String(this.sortType || "").trim().toLowerCase() === "created";
		},
	},
	data() {
		return {
			keyword: "",
			rows: [],
			loading: false,
			// 竞态序号：必须不以 _ 开头——Vue2 不把 _/$ 开头的 data 属性代理到实例上，
			// this.requestSeq 会是 undefined，++ 后变 NaN，seq 恒不相等导致 loading 永不复位
			requestSeq: 0,
		};
	},
	beforeDestroy() {
		if (this._searchTimer) {
			clearTimeout(this._searchTimer);
			this._searchTimer = null;
		}
	},
	methods: {
		open() {
			this.keyword = "";
			this.rows = [];
			this.$nextTick(() => {
				if (this.$refs.popup) this.$refs.popup.open();
				this.fetchRows();
			});
		},
		close() {
			if (this.$refs.popup) this.$refs.popup.close();
		},
		onKeywordInput() {
			if (this._searchTimer) clearTimeout(this._searchTimer);
			this._searchTimer = setTimeout(() => {
				this._searchTimer = null;
				this.fetchRows();
			}, 400);
		},
		clearKeyword() {
			if (this.keyword === "") return;
			this.keyword = "";
			this.fetchRows();
		},
		async fetchRows() {
			const seq = ++this.requestSeq;
			const keyword = (this.keyword || "").trim();
			const startAt = Date.now();
			this.loading = true;
			try {
				if (this.userId) {
					const data = await this.$get(
						`/product/user/${this.userId}`,
						{ page: 1, size: PICKER_PAGE_SIZE, sortType: this.isCreatedMode ? "created" : "updated", keyword },
						{ showLoading: false }
					);
					const list = this.normalizeList(data);
					// 诊断日志：区分「数据没回来」与「数据回来了没渲染」
					console.log(`[刷新指定位置] 数据已返回 ${list.length} 条 | seq有效:${seq === this.requestSeq} | 耗时${Date.now() - startAt}ms`,
						{ seq, currentSeq: this.requestSeq, topKeys: data && typeof data === "object" ? Object.keys(data) : typeof data });
					if (seq === this.requestSeq) {
						this.rows = this.excludeCurrent(list);
						this.loading = false;
					}
					return;
				}
				throw new Error("缺少店铺用户ID");
			} catch (error) {
				// 服务端搜索不可用时退回「在已加载列表里过滤」，保证弹层始终可用
				console.warn("[刷新指定位置] 服务端加载失败，回退本地过滤", error);
				if (seq === this.requestSeq) {
					this.rows = this.excludeCurrent(this.filterLoaded(keyword));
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
		filterLoaded(keyword) {
			const pool = Array.isArray(this.loadedProducts) ? this.loadedProducts : [];
			if (!keyword) return pool.slice();
			return pool.filter((item) => this.getItemName(item).includes(keyword));
		},
		excludeCurrent(list) {
			const currentId = this.currentProduct && this.currentProduct.id != null
				? String(this.currentProduct.id) : "";
			// 按发布时间排序：仅同一（当天）时间组内的商品可互为参照（后端同规则校验）
			const currentDayKey = this.isCreatedMode ? this.getPublishDayKey(this.currentProduct) : "";
			const seen = new Set();
			return list.filter((item) => {
				if (!item || item.id == null) return false;
				const idStr = String(item.id);
				if (seen.has(idStr)) return false;
				seen.add(idStr);
				if (currentId && idStr === currentId) return false;
				// 只能以已发布商品为参照（后端同样校验）
				if (Number(item.status === undefined ? 1 : item.status) !== 1) return false;
				if (currentDayKey && this.getPublishDayKey(item) !== currentDayKey) return false;
				return true;
			});
		},
		// 取商品"发布日"分天键（created 口径；解析不到返回空串，空串不参与同组过滤）
		getPublishDayKey(item) {
			if (!item || typeof item !== "object") return "";
			for (let i = 0; i < PUBLISH_DAY_FIELDS.length; i++) {
				const raw = item[PUBLISH_DAY_FIELDS[i]];
				const ms = this.parseTimeMs(raw);
				if (ms != null) {
					const d = new Date(ms);
					return `${d.getFullYear()}-${d.getMonth() + 1}-${d.getDate()}`;
				}
			}
			return "";
		},
		// 时间字段解析：支持秒/毫秒时间戳与 "yyyy-MM-dd[ HH:mm:ss]" 字符串
		parseTimeMs(value) {
			if (value === undefined || value === null || value === "") return null;
			if (typeof value === "number") return value < 10000000000 ? value * 1000 : value;
			const text = String(value).trim();
			if (!text) return null;
			if (/^\d+$/.test(text)) {
				const numeric = Number(text);
				return numeric < 10000000000 ? numeric * 1000 : numeric;
			}
			const parsed = Date.parse(text.replace(/-/g, "/"));
			return Number.isNaN(parsed) ? null : parsed;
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
				// 兼容逗号分隔的裸字符串
				return value.split(",").filter(Boolean);
			}
		},
		pick(item, position) {
			if (!item || item.id == null) return;
			this.$emit("select", { target: item, position });
			this.close();
		},
	},
};
</script>

<style lang="scss" scoped>
.refresh-picker {
	display: flex;
	flex-direction: column;
	max-height: 86vh;
	background: #fff;
	border-radius: 24rpx 24rpx 0 0;
	overflow: hidden;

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

	&__current {
		position: relative;
		display: flex;
		align-items: center;
		margin: 20rpx 24rpx 0;
		padding: 20rpx;
		background: #f5f7fa;
		border-radius: 16rpx;
	}

	&__current-tag {
		position: absolute;
		left: 0;
		top: 0;
		padding: 4rpx 14rpx;
		background: #07c160;
		color: #fff;
		font-size: 20rpx;
		border-radius: 16rpx 0 16rpx 0;
	}

	&__thumb {
		flex-shrink: 0;
		width: 96rpx;
		height: 96rpx;
		border-radius: 12rpx;
		background: #f0f0f0;

		&--current {
			width: 88rpx;
			height: 88rpx;
		}
	}

	&__search {
		display: flex;
		align-items: center;
		gap: 12rpx;
		margin: 20rpx 24rpx;
		padding: 0 24rpx;
		height: 72rpx;
		background: #f5f7fa;
		border-radius: 36rpx;
	}

	&__search-input {
		flex: 1;
		height: 72rpx;
		font-size: 28rpx;
		color: #1a1a1a;
	}

	&__list {
		flex: 1;
		max-height: 66vh;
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
		gap: 20rpx;
		padding: 20rpx 0;

		& + & {
			border-top: 1rpx solid #f2f3f5;
		}
	}

	&__row-main {
		flex: 1;
		min-width: 0;
		display: flex;
		flex-direction: column;
		justify-content: space-between;
	}

	&__name {
		font-size: 28rpx;
		color: #1a1a1a;
		line-height: 1.4;
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 2;
		overflow: hidden;

		&--current {
			font-size: 30rpx;
			font-weight: 500;
		}
	}

	&__actions {
		display: flex;
		align-items: center;
		justify-content: flex-end;
		gap: 16rpx;
		margin-top: 14rpx;
	}

	&__actions-label {
		font-size: 24rpx;
		color: #909399;
	}

	&__btn {
		display: flex;
		align-items: center;
		gap: 4rpx;
		padding: 8rpx 20rpx;
		border: 1rpx solid #dcdfe6;
		border-radius: 26rpx;
		font-size: 24rpx;
		color: #3576f5;

		&:active {
			opacity: 0.7;
		}
	}

	&__safe-bottom {
		height: calc(24rpx + env(safe-area-inset-bottom));
	}
}
</style>
