<template>
	<view class="page-container">
		<view v-if="loading" class="loading-container">
			<u-loading mode="circle" size="48"></u-loading>
			<view class="loading-text">加载中...</view>
		</view>
		<view v-else class="page-body" style="padding: 0 30rpx">
			<u-form :model="form" ref="form" label-width="180rpx">
				<u-form-item label="分类名称">
					<u-input v-model="form.categoryName" />
				</u-form-item>
			</u-form>
			<view class="second-section">
				<view class="second-section__header">
					<view class="second-section__title-row">
						<text class="second-section__title">二级分类</text>
						<view class="add-category-btn" @click="handleAddSecondCategory">
							<u-icon name="plus" color="#3576f5" size="24"></u-icon>
							<text class="add-category-btn__text">添加分类</text>
						</view>
					</view>
					<u-search v-model="secondSearchKeyword" class="second-section__search" placeholder="搜索当前二级分类"
						:show-action="true" action-text="搜索" @search="onSecondSearchSubmit" @custom="onSecondSearchSubmit"
						@clear="onSecondSearchClear"></u-search>
				</view>

				<scroll-view v-if="filteredChildren.length > 0" scroll-y class="second-list">
					<view class="second-item" v-for="(item, index) in filteredChildren" :key="item.id || index">
						<image v-if="item.categoryIcon" class="second-item__thumb" :src="getImageUrl(item)" mode="aspectFill"></image>
						<view v-else class="second-item__thumb second-item__thumb--placeholder"></view>
						<view class="second-item__main">
							<view class="second-item__title">{{ item.categoryName }}</view>
						</view>
						<view class="second-item__del" @tap="removeSecondCategory(item)">删除</view>
					</view>
				</scroll-view>
					<view v-else class="empty-container second-empty">
					<view class="empty-content">
						<u-icon name="file-text" size="72" color="#d6d6d6"></u-icon>
						<view class="empty-text">{{ secondSearchAppliedKeyword ? '暂无匹配分类' : '暂无二级分类' }}</view>
					</view>
				</view>
			</view>
		</view>
		<view class="page-footer">
			<u-button type="primary" shape="circle" @click="submit(null)">提交</u-button>
			<view class="safe-area-inset-bottom"></view>
		</view>

		<SelectSecondCategoryDialog ref="selectSecondCategoryDialog"></SelectSecondCategoryDialog>
	</view>
</template>

<script>
	import SelectSecondCategoryDialog from "./components/SelectSecondCategoryDialog.vue";
	import {
		parseSpec
	} from '@/utils/validate.js'
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	export default {
		components: {
			SelectSecondCategoryDialog
		},
		data() {
			return {
				uploadsrc: uploadUrl,
				loading: false,
				secondSearchKeyword: '',
				secondSearchAppliedKeyword: '',
				form: {
					categoryName: "",
					secondList: [],
					children: [],
					id: null,
				},
			};
		},
		computed: {
			filteredChildren() {
				const list = Array.isArray(this.form.children) ? this.form.children : [];
				const keyword = this.getSecondCategorySearchKeyword(this.secondSearchAppliedKeyword);
				if (!keyword) return list;
				return list.filter((item) => this.getSecondCategorySearchText(item).includes(keyword));
			}
		},
		async onLoad(query) {
			if (query.id) {
				uni.setNavigationBarTitle({
					title: "修改一级分类"
				});
				this.id = query.id;
				this.loading = true;
				try {
					// 分类信息与二级分类互不依赖，并行请求减少一次串行等待
					const [, children] = await Promise.all([
						this.shopcategoryName(query.id),
						this.shopcategoryitem(query.id)
					]);
					this.form.children = children;
				} finally {
					this.loading = false;
				}
			} else {
				uni.setNavigationBarTitle({
					title: "新增一级分类"
				});
			}
		},
		methods: {
			parseSpecList(specList) {
				return parseSpec(specList)
			},
			getSecondCategorySearchKeyword(value = this.secondSearchKeyword) {
				return String(value || '').trim().toLowerCase();
			},
			getSecondCategorySearchText(item) {
				if (!item) return '';
				return [
					item.categoryName,
					item.name,
					item.title
				].filter(Boolean).join(' ').toLowerCase();
			},
			//回显二级
			notifyParentSaved() {
				const channel = this.getOpenerEventChannel && this.getOpenerEventChannel();
				if (channel && typeof channel.emit === 'function') {
					channel.emit('first-category-saved');
				}
			},
			async shopcategoryitem(id) {
				const data = await this.$get(`/product/category/sub/${id}`, {}, {
					showLoading: false,
				});
				// 返回列表由 onLoad 统一回填，避免并行时被分类详情覆盖
				const list = Array.isArray(data.data) ? data.data : [];
				console.log('form.children', list);
				return list;
			},
			async shopcategoryName(id) {
				const data = await this.$get(`/product/category/detail/${id}`, {
					withProducts: false
				}, {
					showLoading: false,
				});
				// this.form.categoryName = data.data.categoryName;
				this.form = data.data;
			},
			submit(item) {
			  (async () => {
			    try {
			      // 构建正确的表单数据
			      let formData = {
			        categoryName: this.form.categoryName,
			        sortOrder: this.form.sortOrder || 0, // 默认排序
			        secondaryCategoryIds: this.form.children.map(el => el.id).join(','),
			        level: 1,
			        parentId: 0 // 一级分类的父ID必须是0
			      }
			      
			      console.log("提交数据:", formData);
			      
			      if (this.id) {
			        // 修改
			        const result = await this.$post(
			          `/product/category/update/${this.id}`,
			          formData, {
			            showLoading: true, // 建议显示loading
			          }
			        );
			        
			        if (result.success) {
			          uni.showToast({
			            title: result.message || "修改成功",
			            icon: "success",
			          });
			          this.notifyParentSaved();
			          setTimeout(() => {
			            uni.navigateBack();
			          }, 1000);
			        } else {
			          uni.showToast({
			            title: result.message || "修改失败",
			            icon: "none",
			          });
			        }
			      } else {
			        // 新增
			        const result = await this.$post(
			          "/product/category/add",
			          formData, {
			            showLoading: true,
			          }
			        );
			        
			        if (result.success) {
			          uni.showToast({
			            title: result.message || "添加成功",
			            icon: "success",
			          });
			          this.notifyParentSaved();
			          setTimeout(() => {
			            uni.navigateBack();
			          }, 1000);
			        } else {
			          uni.showToast({
			            title: result.message || "添加失败",
			            icon: "none",
			          });
			        }
			      }
			    } catch (error) {
			      console.error("提交错误:", error);
			      uni.showToast({
			        title: "操作失败，请重试",
			        icon: "none",
			      });
			    }
			  })();
			},
			async handleAddSecondCategory() {
				this.$refs.selectSecondCategoryDialog.getDataList();
				const disabledIds = this.form.children.map((item) => item.id);
				const resList = await this.$refs.selectSecondCategoryDialog.open(
					disabledIds
				);
				this.form.children.push(...resList);
			},
			onSecondSearchSubmit(value) {
				this.secondSearchAppliedKeyword = this.getSecondCategorySearchKeyword(
					value && value.value !== undefined ? value.value : value
				);
			},
			onSecondSearchClear() {
				this.secondSearchKeyword = '';
				this.secondSearchAppliedKeyword = '';
			},
			removeSecondCategory(item) {
				const targetId = item && item.id !== undefined ? String(item.id) : '';
				this.form.children = (this.form.children || []).filter((child) => {
					if (!child) return false;
					if (targetId) {
						return String(child.id) !== targetId;
					}
					return child !== item;
				});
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
			},
		},
	};
</script>

<style scoped lang="scss">
	@import "@/style/empty.scss";

	.page-container {
		height: 100vh;
		display: flex;
		flex-direction: column;

		.page-header {
			padding: 0 30rpx;
		}

		.page-body {
			flex: 1;
			min-height: 0;
			overflow: hidden;
			display: flex;
			flex-direction: column;
		}

		.page-footer {
			padding: 20rpx 30rpx;
			border-top: 1px solid #eee;

			.safe-area-inset-bottom {
				height: env(safe-area-inset-bottom);
			}
		}
	}

	.second-section {
		flex: 1;
		min-height: 0;
		display: flex;
		flex-direction: column;
		padding: 12rpx 0 20rpx 0;
	}

	.second-section__header {
		flex-shrink: 0;
		margin-bottom: 16rpx;
	}

	.second-section__title-row {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: 16rpx;
		margin-bottom: 16rpx;
	}

	.second-section__title {
		font-size: 28rpx;
		color: var(--app-text);
		line-height: 1.4;
	}

	.second-section__search {
		width: 100%;
	}

	.add-category-btn {
		display: inline-flex;
		align-items: center;
		justify-content: center;
		gap: 4rpx;
		height: 52rpx;
		padding: 0 14rpx;
		border: 2rpx solid var(--app-accent);
		border-radius: 26rpx;
		background: var(--app-surface);
		box-sizing: border-box;
		white-space: nowrap;
	}

	.add-category-btn__text {
		font-size: 22rpx;
		color: var(--app-accent);
		line-height: 1;
		white-space: nowrap;
	}

	.second-list {
		flex: 1;
		min-height: 0;
		box-sizing: border-box;

		.second-item {
			display: flex;
			align-items: flex-start;
			gap: 20rpx;
			padding: 24rpx 0;

			&:not(:first-child) {
				border-top: 1rpx solid var(--app-border);
			}

			.second-item__thumb {
				width: 80rpx;
				height: 80rpx;
				flex-shrink: 0;
				border-radius: 12rpx;
				background: var(--app-bg-end);
			}

			.second-item__thumb--placeholder {
				background: #f3f5f8;
			}

			.second-item__main {
				flex: 1;
				min-width: 0;
			}

			.second-item__title {
				font-size: 30rpx;
				line-height: 1.4;
				display: -webkit-box;
				-webkit-box-orient: vertical;
				-webkit-line-clamp: 2;
				overflow: hidden;
				text-overflow: ellipsis;
				word-break: break-all;
			}

			.second-item__del {
				flex-shrink: 0;
				font-size: 24rpx;
				color: #e33c2f;
				padding: 10rpx 0 10rpx 16rpx;
				min-height: 60rpx;
				display: flex;
				align-items: center;
				justify-content: center;
			}
		}
	}

	.second-empty {
		flex: 1;
		min-height: 0;
		padding: 120rpx 0;
	}

	.loading-container {
		flex: 1;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
	}

	.loading-text {
		margin-top: 20rpx;
		font-size: 26rpx;
		color: #999;
	}

	.u-form-item {
		::v-deep .u-form-item--left {
			align-items: start;
		}
	}
</style>
