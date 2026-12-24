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
				<view class="item" v-if="form.categoryList.length">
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
		<SelectCategoryDialog ref="selectCategoryDialog" :dataList="dataList"></SelectCategoryDialog>
		<SelectSourceDialog ref="selectSourceDialog" :followingList="followingList"></SelectSourceDialog>

	</view>
</template>

<script>
import dayjs from "dayjs";
import SelectSourceDialog from "../SelectSourceDialog/SelectSourceDialog.vue";
import SelectCategoryDialog from "../SelectCategoryDialog/SelectCategoryDialog.vue";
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
    props: {showContentFilters: {type:Boolean,default:false}},
	components: {
		SelectSourceDialog,
		SelectCategoryDialog,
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
				this.infoData();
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
				console.log('[选择标签分类] 开始，dataList长度:', this.dataList.length);
				console.log('[选择标签分类] 当前已选分类:', this.form.categoryList);
				const resList = await this.$refs.selectCategoryDialog.open(this.form.categoryList);
				this.form.categoryList = resList;
				console.log('[选择标签分类] 完成，新选择:', resList);
			} catch (error) {
				console.error('[选择标签分类] 失败:', error);
			}
		},
		async handleSelectSource() {
			try {
				console.log('[选择来源] 开始，followingList长度:', this.followingList.length);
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
