<template>
	<view>
		<u-popup v-model="show" mode="bottom" @close="onClose" closeable z-index="10050">
			<view style="font-size: 36rpx; text-align: center; padding: 20rpx 0">搜索</view>
			<view style="max-height: 800rpx; overflow: auto; padding: 30rpx">
				<!-- 2026-10 全局化：本弹窗从店铺页（subpages/user/user.vue）提升为全局组件，
				     批量分享/批量转存/批量管理/时间组页复用同一套筛选与交互。
				     时间组页已按某一天锁定列表，传入 show-date=false 时隐藏「更新时间」，
				     只保留来源/标签，避免用户选的日期与页面日期口径互相覆盖。 -->
				<view v-if="showDate" class="item">
					<view class="label">更新时间</view>
					<view class="content">
						<view class="date-group">
							<picker mode="date" :value="form.startTime"
								@change="(e) => (form.startTime = e.detail.value)">
								<view class="input">
									<text v-if="form.startTime">{{ form.startTime }}</text>
									<text v-else class="placeholder"> 开始时间 </text>
								</view>
							</picker>
							至
							<picker mode="date" :value="form.endTime" @change="(e) => (form.endTime = e.detail.value)">
								<view class="input">
									<text v-if="form.endTime">{{ form.endTime }}</text>
									<text v-else class="placeholder"> 结束时间 </text>
								</view>
							</picker>
						</view>
						<view class="button-group">
							<view class="button" @click="setToday">今天</view>
							<view class="button" @click="setYesterday">昨天</view>
							<view class="button" @click="setThisMonth">本月</view>
						</view>
					</view>
				</view>
				<!-- 2026-10 新增：按调用页需求隐藏「来源」区块。
				     原行为：来源区块对所有调用方（店铺页 / 时间组页 / 批量页 / 搜索页 / 分类页）一律展示。
				     改法：父级传 show-source=false 时整块不渲染；同时 open() 会把 sourceList/sourceUserId
				     兜底清空（见 open 方法注释），保证「界面不显示 + 参数不生效」两者口径一致，
				     避免出现「弹窗里看不到来源、列表却被旧来源条件筛着」的幽灵条件。
				     默认 true，未传参的调用方（如店铺页 user.vue）行为完全不变。 -->
				<view v-if="showSource" class="item">
					<view class="label">来源</view>
					<view class="content">
						<view @click="handleSelectSource">
							<template v-if="form.sourceList.length">
								{{form.sourceList.map((item) => item.nickname).join("，")}}
							</template>
							<text v-else style="color: #888">请选择来源</text>
							<u-icon name="arrow-right" style="margin-left: 10rpx"></u-icon>
						</view>
					</view>
				</view>
				<!-- 2026-10 新增：按调用页需求隐藏「标签」区块（搜索页 / 分类页）。
				     与来源区块同一套口径：show-category=false 时整块不渲染，open() 里兜底清空 categoryList。
				     默认 true，未传参的调用方行为不变。 -->
				<view v-if="showCategory" class="item">
					<view class="label">标签</view>
					<view class="content">
						<view @click="handleSelectCategory" style="color: #888">
							<template v-if="form.categoryList.length">
								{{form.categoryList.map((item) => item.categoryName).join("，")}}
							</template>
							<text v-else style="color: #888">请选择标签</text>
							<u-icon name="arrow-right" style="margin-left: 10rpx"></u-icon>
						</view>
					</view>
				</view>

			</view>
			<view class="footer">
				<u-button class="button" shape="circle" @click="reset">重置</u-button>
				<u-button class="button" shape="circle" type="primary" @click="confirm">确定</u-button>
			</view>
			<view class="safe-area-inset-bottom"></view>
		</u-popup>
		<!-- 2026-10 改版：标签分类弹窗从「竖排列表 + 圆圈」换成「左侧分类按钮 + 右侧图标网格」的多选组件。
		     数据优先用父级传入的店铺分类树（categoryTree），这样筛选的标签就是店内商品实际打的标签；
		     父级没传时退回旧口径（本组件自己请求 /product/category/level/2 的平铺二级标签）。
		     2026-10-29：:fallback-enabled 透传 categoryFallback —— 父级有明确店铺上下文时传 false，
		     表示"树为空就是这店没标签"，禁止组件再兜底去拉登录用户自己的分类。 -->
		<SelectCategoryGridDialog ref="selectCategoryGridDialog" :dataList="categoryDialogData"
			:fallback-enabled="categoryFallback"></SelectCategoryGridDialog>
		<!-- 2026-10-29：来源候选改为按"被浏览店铺"取数（见 SelectSourceDialog 的 targetUserId/shopLink 注释）。
		     父级不传时为旧行为（后端按登录用户聚合），不影响供货商页等老调用方。 -->
		<SelectSourceDialog ref="selectSourceDialog" :target-user-id="shopUserId" :shop-link="shopLink"></SelectSourceDialog>

	</view>
</template>

<script>
import dayjs from "dayjs";
import { withoutHiddenSettings2 } from "@/utils/hiddenSettings2.js";
// 2026-10 全局化：来源选择弹窗改用全局组件（与店铺页共用同一份实现）。
// 原相对路径 ../SelectSourceDialog 只存在于 subpages/user/components 下，提到全局后必须换成 @/components。
import SelectSourceDialog from "@/components/SelectSourceDialog/SelectSourceDialog.vue";
// 2026-10 改版：原 SelectCategoryDialog（竖排列表 + 圆圈）替换为新公共组件
// SelectCategoryGridDialog（左侧分类按钮 + 右侧图标网格 + 右上角勾选的多选样式）。
import SelectCategoryGridDialog from "@/components/SelectCategoryGridDialog/SelectCategoryGridDialog.vue";
const getDefaultForm = () => {
	return {
		startTime: "",
		endTime: "",
		sourceList: [],
		sourceUserId: [],
		categoryList: [],
        hasVideo:'', minImages:'', maxImages:'', hasPriceText:'', textOnly:'',
	};
};

export default {
	// 2026-10 新增：店铺分类树（一级分类带 children），由店铺页 user.vue 传入。
	// 传空时本组件仍按旧逻辑自己请求 /product/category/level/2，保证组件可独立复用。
	props: {
		categoryTree: {
			type: Array,
			default: () => []
		},
		/**
		 * 【2026-10-29 新增｜来源候选按"被浏览店铺"取数】
		 * 被浏览店铺的主用户 id。非空且没有 shopLink 时，来源弹窗请求
		 * /customer/tag/suppliers?userId=（需登录），拿到的是这家店商品用过的来源。
		 * 不传则保持旧口径（后端按登录用户聚合），店铺页/批量页等老调用方行为不变。
		 */
		shopUserId: {
			type: [String, Number],
			default: ''
		},
		/**
		 * 【2026-10-29 新增｜来源候选按"被浏览店铺"取数】
		 * 被浏览店铺的公开链接标识。非空时来源弹窗走公开接口
		 * /public/shop/{shopLink}/suppliers（匿名可读），分享进店的访客也能筛来源。
		 */
		shopLink: {
			type: String,
			default: ''
		},
		// 是否展示「更新时间」区块。
		// 默认 true，保持店铺页/搜索页等原有行为；
		// 时间组页（subpages/user/dateProducts）本身已锁定单日，传 false 隐藏日期，
		// 只让用户筛来源/标签，避免日期条件把页面固定日期覆盖掉造成口径混乱。
		showDate: {
			type: Boolean,
			default: true
		},
		// 2026-10 新增：是否展示「来源」区块。
		// 默认 true，保持店铺页/批量分享/批量管理等原有行为；
		// 时间组页（非店主视角）与批量转存页传 false 隐藏来源，由父级决定是否按店主身份展示。
		// 注意：隐藏后 open() 会清空 sourceList/sourceUserId，父级不要再依赖旧来源条件筛列表。
		showSource: {
			type: Boolean,
			default: true
		},
		// 2026-10 新增：是否展示「标签」区块。
		// 默认 true，保持店铺页/时间组页等原有行为；
		// 搜索页（subpages/search/searchPage）固定传 false；
		// 分类页（subpages/productList/productList）按入口动态传值
		// （分类入口 false / 店铺主页搜索框入口 true，见该页 computed showCategoryFilter）。
		// 隐藏后 open() 会清空 categoryList，同理父级不要再依赖旧标签条件筛列表。
		showCategory: {
			type: Boolean,
			default: true
		},
		/**
		 * 【2026-10-29 新增｜禁止标签兜底】
		 *
		 * 值为 false 时：
		 *   1) open() 不再请求 /product/category/level/2（该接口按 token 登录用户查询）；
		 *   2) 标签网格弹窗也不发 /level/1 + /level/2 兜底（透传 fallbackEnabled=false）。
		 * 效果：父级传进来的分类树为空时，标签区块就是空的（"这家店没有标签"），
		 * 不会把登录者自己的几百上千个标签显示出来。
		 *
		 * 默认 true，保持时间组页/批量页等老调用方行为不变（它们筛的是自己商品，
		 * 兜底拿自己的分类是正确的）。
		 */
		categoryFallback: {
			type: Boolean,
			default: true
		}
	},
	components: {
		SelectSourceDialog,
		SelectCategoryGridDialog,
	},
	data() {
		return {
			show: false,
			form: getDefaultForm(),
			resolve: null,
			dataList: [],
			onConfirmCallback: null
		};
	},
	computed: {
		/**
		 * 传给标签分类弹窗的数据：
		 * 优先用父级传入的店铺分类树（图2 的分组结构），没有时退回接口拿到的平铺二级标签列表。
		 * 这里直接返回原引用、不做深拷贝——弹窗内部只读，避免大对象在小程序端重复 setData。
		 */
		categoryDialogData() {
			return this.categoryTree && this.categoryTree.length ? this.categoryTree : this.dataList;
		}
	},
	methods: {
		async infoData(id) {
			try {
				console.log('[标签分类] 开始加载分类数据...');
				const data = await this.$get(`/product/category/level/2`, {}, {
					showLoading: false,
				});
				console.log('[标签分类] API响应:', data);

				// ✅ 统一响应格式处理：支持success和code两种格式
				if (data.success || data.code === 200) {
					this.dataList = data.data || [];
					console.log('[标签分类] 加载成功，数据量:', this.dataList.length);

					// ✅ 打印第一条数据的结构，方便调试
					if (this.dataList.length > 0) {
						console.log('[标签分类] 第一条数据示例:', JSON.stringify(this.dataList[0]));
						console.log('[标签分类] 数据字段:', Object.keys(this.dataList[0]));
					}
				} else {
					console.warn('[标签分类] API返回失败:', data.message || data.msg);
					this.dataList = [];
				}
			} catch (error) {
				console.error('[标签分类] 加载失败:', error);
				this.dataList = [];
			}
		},
		open(form, onConfirmCallback) {
			return new Promise((resolve, reject) => {
				this.resolve = resolve;
				this.onConfirmCallback = onConfirmCallback || null;
				Object.assign(this.form, getDefaultForm(), withoutHiddenSettings2(form));
				// 2026-10 【合并保留】被隐藏的筛选区块，其条件必须一并作废，保证「界面不显示 = 参数不生效」。
				// 原行为：open() 原样回显父级 searchForm 里的全部条件。若某页刚改为隐藏来源/标签，
				// 父级仍可能持有点过筛选后残留的 sourceList/sourceUserId/categoryList，
				// 回显后用户看不到、却会在 confirm 时被原样带回并参与请求，形成"幽灵条件"。
				// 因此这里在回显后立即把隐藏区块的字段清空；confirm 回传的就是清空后的表单，
				// 父级回填后自然也不会再下发这些参数。未隐藏时不做任何处理（保持原逻辑）。
				if (!this.showSource) {
					this.form.sourceList = [];
					this.form.sourceUserId = [];
				}
				if (!this.showCategory) {
					this.form.categoryList = [];
				}
				this.show = true;
				// 2026-10 改版：父级已经传了店铺分类树时，标签弹窗直接用这棵树，不必再拉一次平铺的
				// /product/category/level/2；只有没传（其它页面复用本组件）时才保留原来的请求。
				// 2026-10 补充：标签区块被隐藏（show-category=false）时更不该请求 —— 用户根本打不开标签弹窗，
				// 请求纯属浪费（搜索页此前每打开一次筛选弹窗都会白拉一次分类）。
				// 【2026-10-29 补充｜categoryFallback=false 时禁止兜底】父级明确知道"被浏览店铺是谁"时，
				// 空分类树就是"这家店没有标签"，绝不能再用 /level/2 拉登录用户自己的标签来填
				// （否则看起来像取到了别人的数据：店铺 0 个标签却列出几百个）。
				if (this.showCategory && this.categoryFallback && (!this.categoryTree || this.categoryTree.length === 0)) {
					this.infoData();
				}
				// 2026-10 甲方修正：来源候选改由 SelectSourceDialog 自己拉「供货商列表」
				// （/customer/tag/suppliers），不再在这里请求关注列表并向下传，避免取错数据源。
			});
		},
		confirm() {
			this.show = false;
			if (this.onConfirmCallback) {
				this.onConfirmCallback(this.form);
			}
			this.resolve(this.form);
		},
		cancel() {
			this.show = false;
		},
		onClose() { },
		reset() {
			this.form = getDefaultForm();
		},
		setToday() {
			this.form.startTime = dayjs().format("YYYY-MM-DD");
			this.form.endTime = dayjs().format("YYYY-MM-DD");
		},
		setYesterday() {
			this.form.startTime = dayjs().subtract(1, "day").format("YYYY-MM-DD");
			this.form.endTime = dayjs().subtract(1, "day").format("YYYY-MM-DD");
		},
		setThisMonth() {
			this.form.startTime = dayjs().startOf("month").format("YYYY-MM-DD");
			this.form.endTime = dayjs().endOf("month").format("YYYY-MM-DD");
		},
		async handleSelectCategory() {
			try {
				console.log('[选择标签分类] 开始，dataList长度:', this.categoryDialogData.length);
				console.log('[选择标签分类] 当前已选分类:', this.form.categoryList);
				// 2026-10 改版：改用新的网格多选组件（ref 同步改名），open/返回值口径与旧组件一致
				const resList = await this.$refs.selectCategoryGridDialog.open(this.form.categoryList);
				this.form.categoryList = resList;
				console.log('[选择标签分类] 完成，新选择:', resList);
			} catch (error) {
				console.error('[选择标签分类] 失败:', error);
			}
		},
		async handleSelectSource() {
			try {
				console.log('[选择来源] 当前已选来源:', this.form.sourceList);
				const resList = await this.$refs.selectSourceDialog.open(
					this.form.sourceList
				);
				this.form.sourceList = resList;
				// sourceUserId 由用户选择的来源生成（数组结构，存储用户的 id 和 nickname）
				this.form.sourceUserId = (resList || [])
					.map(item => ({
						id: item.userId || item.id,
						nickname: item.nickname || item.name || item.username || ''
					}))
					.filter(item => item.id);
				console.log('[选择来源] 完成，新选择:', resList);
			} catch (error) {
				console.error('[选择来源] 失败:', error);
			}
		},
	},
};
</script>

<style scoped lang="scss">
.list {
	padding: 0 30rpx;

	.item {
		display: flex;
		align-items: center;
		gap: 20rpx;
		padding: 20rpx 0;

		&:not(:first-child) {
			border-top: 1rpx solid #f0f0f0;
		}
	}
}

.footer {
	display: flex;
	padding: 20rpx 30rpx;
	gap: 20rpx;

	.button {
		flex: 1;
	}
}

.item {
	margin-bottom: 20rpx;

	.label {
		font-size: 30rpx;
	}

	.content {
		margin-top: 20rpx;
	}
}

.date-group {
	display: flex;
	align-items: center;
	gap: 20px;

	.input {
		border-radius: 100vh;
		height: 60rpx;
		width: 300rpx;
		background-color: #f0f0f0;
		font-size: 26rpx;
		display: flex;
		align-items: center;
		justify-content: center;

		.placeholder {
			color: #999;
		}
	}
}

.button-group {
	display: flex;
	align-items: center;
	gap: 20px;
	margin-top: 10px;

	.button {
		border-radius: 100vh;
		height: 60rpx;
		width: 200rpx;
		background-color: #f0f0f0;
		font-size: 26rpx;
		display: flex;
		align-items: center;
		justify-content: center;
	}
}
</style>
