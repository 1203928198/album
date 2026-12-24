<template>
	<view>
		<u-popup v-model="show" mode="bottom" @close="onClose" closeable z-index="10050">
			<view style="font-size: 36rpx; text-align: center; padding: 20rpx 0">搜索</view>
			<view style="max-height: 800rpx; overflow: auto; padding: 30rpx">
				<view class="item">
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
				<view class="item">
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
				<view class="item">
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
                <view v-if="showContentFilters">
                <view class="item"><view class="label">视频</view><picker :range="['不限','有视频','无视频']" @change="form.hasVideo = ['', 'true', 'false'][Number($event.detail.value)]"><view>{{ form.hasVideo === 'true' ? '有视频' : form.hasVideo === 'false' ? '无视频' : '不限' }}</view></picker></view>
                <view class="item"><view class="label">图片数量</view><view class="content"><input v-model="form.minImages" type="number" placeholder="最少张数" /><text>至</text><input v-model="form.maxImages" type="number" placeholder="最多张数" /></view></view>
                <view class="item"><view class="label">价格文案</view><picker :range="['不限','带价格文案','无价格文案']" @change="form.hasPriceText = ['', 'true', 'false'][Number($event.detail.value)]"><view>{{ form.hasPriceText === 'true' ? '带价格文案' : form.hasPriceText === 'false' ? '无价格文案' : '不限' }}</view></picker></view>
                <view class="item"><view class="label">仅文案无图视频</view><switch :checked="form.textOnly === 'true'" @change="form.textOnly = $event.detail.value ? 'true' : ''" /></view>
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
		     父级没传时退回旧口径（本组件自己请求 /product/category/level/2 的平铺二级标签）。 -->
		<SelectCategoryGridDialog ref="selectCategoryGridDialog" :dataList="categoryDialogData"></SelectCategoryGridDialog>
		<SelectSourceDialog ref="selectSourceDialog" :followingList="followingList"></SelectSourceDialog>

	</view>
</template>

<script>
import dayjs from "dayjs";
import SelectSourceDialog from "../SelectSourceDialog/SelectSourceDialog.vue";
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
        showContentFilters: {type:Boolean,default:false},
		categoryTree: {
			type: Array,
			default: () => []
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
			followingList: [],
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
		async loadFollowData() {
			try {
				console.log('[关注列表] 开始加载关注数据...');
				// 获取关注列表
				const followingRes = await this.$get("/user/follow/following", {}, {
					showLoading: false,
				});
				console.log('[关注列表] API响应:', followingRes);

				// ✅ 统一响应格式处理
				if (followingRes.code === 200 || followingRes.success) {
					this.followingList = followingRes.data?.list || followingRes.data || [];
					console.log('[关注列表] 加载成功，数据量:', this.followingList.length);

					// ✅ 打印第一条数据的结构，方便调试
					if (this.followingList.length > 0) {
						console.log('[关注列表] 第一条数据示例:', JSON.stringify(this.followingList[0]));
						console.log('[关注列表] 数据字段:', Object.keys(this.followingList[0]));
					}
				} else {
					console.warn('[关注列表] API返回失败:', followingRes.message || followingRes.msg);
					this.followingList = [];
				}
			} catch (error) {
				console.error('[关注列表] 加载失败:', error);
				this.followingList = [];
			}
		},
		open(form, onConfirmCallback) {
			return new Promise((resolve, reject) => {
				this.resolve = resolve;
				this.onConfirmCallback = onConfirmCallback || null;
				Object.assign(this.form, getDefaultForm(), form);
				this.show = true;
				// 2026-10 改版：父级已经传了店铺分类树时，标签弹窗直接用这棵树，不必再拉一次平铺的
				// /product/category/level/2；只有没传（其它页面复用本组件）时才保留原来的请求。
				if (!this.categoryTree || this.categoryTree.length === 0) {
					this.infoData();
				}
				this.loadFollowData();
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
				console.log('[选择来源] 开始，followingList长度:', this.followingList);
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
