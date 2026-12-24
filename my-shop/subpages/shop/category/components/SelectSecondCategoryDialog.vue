<template>
	<u-popup v-model="show" mode="bottom" @close="onClose">
		<view style="font-size: 36rpx; text-align: center; padding: 20rpx 0">请选择二级分类</view>
		<view class="search-bar">
			<u-search v-model="searchKeyword" placeholder="搜索二级分类" :show-action="true" action-text="搜索"
				@search="onSearchSubmit" @custom="onSearchSubmit" @clear="onSearchClear"></u-search>
		</view>
		<view class="list-wrap">
			<template v-if="loading">
				<view class="empty-container">
					<view class="empty-content">
						<u-loading mode="circle" size="48"></u-loading>
						<view class="empty-text">加载中...</view>
					</view>
				</view>
			</template>
			<template v-else-if="dataList.length">
				<scroll-view scroll-y class="list" :style="{ height: `${scrollHeight}rpx` }" @scrolltolower="loadMore">
					<view class="item" v-for="item in dataList" :key="item.id" @click="onClick(item)">
						<image v-if="item.categoryIcon"
							:src="getImageUrl(item)"
							mode="aspectFill" lazy-load style="width: 80rpx; height: 80rpx;"></image>
						<view class="item-title">{{ item.categoryName }}</view>
						<u-checkbox style="margin-left: auto;margin-right: 40rpx;" :value="isChecked(item)" :disabled="isDisabled(item)"></u-checkbox>
					</view>
					<u-loadmore v-if="dataList.length" :status="loadMoreStatus" margin-top="20"
						margin-bottom="20" @loadmore="loadMore"></u-loadmore>
				</scroll-view>
			</template>
			<template v-else>
				<view class="empty-container">
					<view class="empty-content">
						<view class="empty-icon">
							📄
						</view>
						<view class="empty-text">
							暂无数据
						</view>
					</view>
				</view>
			</template>
		</view>
		<view class="footer">
			<u-button class="button" shape="circle" @click="cancel">取消</u-button>
			<u-button class="button" shape="circle" type="primary" @click="confirm">确定</u-button>
		</view>
		<view class="safe-area-inset-bottom"></view>
	</u-popup>
</template>

<script>
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	export default {
		data() {
			return {
				uploadsrc: uploadUrl,
				show: false,
				resolve: null,
				disabledIds: [],
				// 已选项目：刷新后清空
				checkedList: [],
				searchKeyword: '',
				searchAppliedKeyword: '',
				dataList: [],
				// 服务端分页：单店二级分类可能上千条，一次只取一页
				pageSize: 100,
				offset: 0,
				hasMore: false,
				scrollHeight: 800,
				loading: false,
				loadingMore: false,
				requestSeq: 0
			};
		},
		computed: {
			checkedIds() {
				return this.checkedList.map((item) => item.id);
			},
			loadMoreStatus() {
				if (this.loadingMore) return 'loading';
				return this.hasMore ? 'loadmore' : 'nomore';
			},
		},
		watch: {
			searchKeyword(newValue, oldValue) {
				const nextKeyword = this.getSearchKeyword(newValue);
				const prevKeyword = this.getSearchKeyword(oldValue);
				if (!nextKeyword && prevKeyword) {
					this.searchAppliedKeyword = '';
					this.fetchPage(true);
				}
			}
		},
		methods: {
			getSearchKeyword(value) {
				if (typeof value === 'string') {
					return value.trim();
				}
				if (value && typeof value === 'object' && value.value !== undefined) {
					return String(value.value).trim();
				}
				return String(this.searchKeyword || '').trim();
			},
			/**
			 * 拉取一页数据：reset 为 true 时从第一页重新加载，否则追加下一页
			 */
			async fetchPage(reset = false) {
				if (!reset && (this.loading || this.loadingMore)) return;
				if (reset) {
					this.loading = true;
				} else {
					this.loadingMore = true;
				}
				// 连续搜索时只认最后一次请求的结果，避免旧结果覆盖新结果
				this.requestSeq += 1;
				const seq = this.requestSeq;
				const offset = reset ? 0 : this.offset;
				try {
					const data = await this.$get('/product/category/unlinked-secondary', {
						keyword: this.searchAppliedKeyword || '',
						offset,
						limit: this.pageSize
					}, {
						showLoading: false,
					});
					if (seq !== this.requestSeq) return;
					if (data && data.success) {
						const payload = data.data || {};
						const list = Array.isArray(payload.list) ? payload.list : [];
						this.dataList = reset ? list : this.dataList.concat(list);
						this.offset = this.dataList.length;
						this.hasMore = !!payload.hasMore;
					}
				} finally {
					if (seq === this.requestSeq) {
						this.loading = false;
						this.loadingMore = false;
					}
				}
			},
			// 打开弹窗前加载第一页（无关键词）
			getDataList() {
				this.searchKeyword = '';
				this.searchAppliedKeyword = '';
				return this.fetchPage(true);
			},
			// 触底加载下一页
			loadMore() {
				if (!this.hasMore || this.loading || this.loadingMore) return;
				this.fetchPage(false);
			},
			open(disabledIds) {
				return new Promise((resolve) => {
					this.resolve = resolve;
					this.show = true;
					this.disabledIds = disabledIds;
				});
			},
			confirm() {
				const res = this.checkedList;
				this.resolve(res);
				this.show = false;
			},
			cancel() {
				this.show = false;
			},
			onClose() {
				this.disabledIds = [];
				this.checkedList = [];
				this.searchKeyword = '';
				this.searchAppliedKeyword = '';
			},
			onSearchSubmit(value) {
				this.searchKeyword = this.getSearchKeyword(value);
				this.searchAppliedKeyword = this.searchKeyword;
				// 关键词变化后回到第一页
				this.fetchPage(true);
			},
			onSearchClear() {
				// 清空时 searchKeyword 的变化已由 watch 触发重新加载，这里只同步状态
				this.searchKeyword = '';
				this.searchAppliedKeyword = '';
			},
			onClick(item) {
				if (this.isDisabled(item)) {
					return;
				}
				const findIndex = this.checkedList.findIndex(
					(item2) => item.id == item2.id
				);
				console.log(findIndex);
				if (findIndex != -1) {
					this.checkedList.splice(findIndex, 1);
				} else {
					this.checkedList.push(item);
				}
			},
			isDisabled(item) {
				return this.disabledIds.includes(item.id);
			},
			isChecked(item) {
				return this.checkedIds.includes(item.id);
			},
			getImageUrl(item){
				console.log(item)
				if(item.categoryIcon){
					if(item.categoryIcon.indexOf('http')>-1){
						return item.categoryIcon
					}else{
						return this.uploadsrc+item.categoryIcon.replace(/\/uploads\//g, '')
					}
				}else{
					return ""
				}
			},
		},
	};
</script>

<style scoped lang="scss">
	@import "@/style/empty.scss";

	.list-wrap {
		height: 800rpx;
	}

	.search-bar {
		padding: 0 30rpx 16rpx;
	}

	.list {
		padding: 0 30rpx;
		width:100%;
		box-sizing: border-box;

		.item {
			display: flex;
			align-items: center;
			gap: 20rpx;
			padding: 20rpx 0;

			&:not(:first-child) {
				border-top: 1rpx solid #f0f0f0;
			}

			.item-title {
				flex: 0.8;
				font-size: 30rpx;
				line-height: 1.4;
				display: -webkit-box;
				-webkit-box-orient: vertical;
				-webkit-line-clamp: 2;
				overflow: hidden;
				text-overflow: ellipsis;
				word-break: break-all;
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
</style>
