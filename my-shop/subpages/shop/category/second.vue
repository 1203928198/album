<template>
	<view class="page-container">
		<view class="page-body">
            <view class="category-sort-tip">按住左侧图标拖动排序{{categorySortSaving ? " · 保存中…" : ""}}</view>
			<template v-if="loading">
				<view class="loading-container">
					<u-loading mode="circle" size="48"></u-loading>
					<view class="loading-text">加载中...</view>
				</view>
			</template>
			<template v-else-if="dataList.length">
				<scroll-view scroll-y class="second-list">
					<view class="second-item category-sort-row" :class="{'category-sort-row--dragging':categoryDragIndex===index}" v-for="(item, index) in dataList" :key="item.id"><view class="category-sort-handle" @tap.stop @touchstart.stop="startCategoryDrag(index)" @touchmove.stop.prevent="moveCategoryDrag" @touchend.stop="endCategoryDrag" @touchcancel.stop="cancelCategoryDrag"><text>☰</text></view>
						<image v-if="item.categoryIcon"
							:src="getImageUrl(item)"
							style="width: 80rpx; height: 80rpx"></image>
						<view style="font-size: 30rpx; flex: 0.9; overflow: hidden; display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 2; text-overflow: ellipsis; word-break: break-all;">{{ item.categoryName }}</view>
						<view style="
              font-size: 24rpx;
              display: flex;
              align-items: center;
              gap: 16rpx;
            ">
							<view style="color: #1d82fe" @click="handleEdit(item)">修改</view>
							<view style="color: #e33c2f" @click="handleDelete(item)">删除</view>
						</view>
					</view>
				</scroll-view>
			</template>
			<template v-else>
				<view class="empty-container">
					<view class="empty-content">
						<u-icon name="file-text" size="72" color="#d6d6d6"></u-icon>
						<view class="empty-text">
							暂无数据
						</view>
					</view>
				</view>
			</template>
		</view>
		<view class="page-footer">
			<u-button type="primary" shape="circle" @click="handleEdit(null)">添加</u-button>
			<view class="safe-area-inset-bottom"></view>
		</view>
	</view>
</template>

<script>
import categorySortMixin from "./categorySortMixin.js";
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	export default {
        mixins:[categorySortMixin],
		components: {},
	data() {
		return {
			uploadsrc: uploadUrl,
            categorySortLevel:2,
            categorySortListKey:"dataList",
			dataList: [],
			loading: true,
			hasLoaded: false,
		};
	},
		onShow() {
			this.info({
				silent: this.hasLoaded
			})
		},
		methods: {
			async info(options = {}) {
				const { silent = false } = options || {};
				const shouldShowLoading = !silent || !this.hasLoaded;
				if (shouldShowLoading) {
					this.loading = true;
				}
				try {
					const data = await this.$get(`/product/category/level/2`, {}, {
						showLoading: false,
					});
					if (data.success) {
						this.dataList = data.data
						this.hasLoaded = true;
					}
				} finally {
					if (shouldShowLoading) {
						this.loading = false;
					}
				}
			},
			navigateTo(url) {
				uni.navigateTo({
					url
				});
			},
			handleDelete(item) {
				uni.showModal({
					title: "提示",
					content: "确定删除吗？",
					success: async (res) => {
						// if (res.confirm) {
						// 	this.dataList = this.dataList.filter((i) => i !== item);
						// }
						if (res.confirm) {
							const result = await this.$post(
								`/product/category/delete/${item.id}`, {}, {
									showLoading: false,
								}
							);
							console.log('resultresult', result)
							if (result.success) {
								uni.showToast({
									title: result.message || "删除成功",
									icon: "success",
								});
								this.info();
							} else {
								uni.showToast({
									title: result.message || "删除失败",
									icon: "none",
								});
							}
						}
					},
				});
			},
			handleEdit(item) {
				this.navigateTo(
					item ?
					`/subpages/shop/category/secondEdit?id=${item.id}` :
					`/subpages/shop/category/secondEdit`
				);
			},
			getImageUrl(item){
				if(item.categoryIcon){
					if(item.categoryIcon.indexOf('http')>-1){
						return item.categoryIcon
					}else{
						return this.uploadsrc+item.categoryIcon.replace(/\/uploads\//g, '')
					}
				}else{
					return ""
				}
			}
		},
	};
</script>

<style scoped lang="scss">
	@import "@/style/empty.scss";

	.loading-container {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		height: 100%;
		padding-top: 200rpx;
	}

	.loading-text {
		margin-top: 20rpx;
		font-size: 26rpx;
		color: #999;
	}

	.second-list {
		height: 1300rpx;
		padding: 0 30rpx;

		.second-item {
			display: flex;
			align-items: center;
			gap: 20rpx;
			padding: 20rpx 0;

			&:not(:first-child) {
				border-top: 1rpx solid #f0f0f0;
			}
		}
	}

	.page-container {
		height: 100vh;
		display: flex;
		flex-direction: column;

		.page-header {
			padding: 0 30rpx;
		}

		.page-body {
			flex: 1;
			overflow: hidden;
		}

		.page-footer {
			padding: 20rpx 30rpx;
			border-top: 1px solid #eee;

			.safe-area-inset-bottom {
				height: env(safe-area-inset-bottom);
			}
		}
	}

.category-sort-tip { padding:20rpx 30rpx; font-size:24rpx; color:#8995a6; background:#f7f8fa; }
.category-sort-handle { padding:20rpx 18rpx 20rpx 0; color:#a8b2c2; font-size:36rpx; flex-shrink:0; }
.category-sort-row--dragging { background:#eef4ff; box-shadow:0 4rpx 14rpx rgba(52,117,245,.12); }
</style>
