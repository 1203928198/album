<template>
	<view>
		<u-popup v-model="show" mode="bottom" closeable @close="handleCancel">
			<view class="dialog-container">
				<!-- 标题 -->
				<view class="dialog-title">选择标签分类</view>

				<!-- 搜索框 -->
				<view class="search-container">
					<u-search
						v-model="searchKeyword"
						placeholder="搜索分类名称"
						@search="handleSearch"
						@custom="handleSearch"
						@clear="handleSearchClear"
						height="60"
						:clearabled="true"
						shape="round">
					</u-search>
				</view>

				<!-- 分类列表 -->
				<scroll-view scroll-y class="category-list">
					<view v-if="filteredDataList.length > 0">
						<view
							v-for="(category, index) in filteredDataList"
							:key="index"
							class="category-item"
							:data-index="index"
						@click="handleCategoryClick">
								<view class="category-info">
									<image v-if="category.categoryIcon" :src="getImageUrl(category)" mode="aspectFill" class="category-icon"></image>
									<view class="category-text">
										<text class="category-name">{{ category.categoryName }}</text>
										<text v-if="category.productCount !== undefined" class="product-count">
											{{ category.productCount }} 个商品
										</text>
									</view>
								</view>
							<view class="checkbox">
								<u-icon
									:name="isSelected(category) ? 'checkbox-mark' : 'checkbox'"
									:color="isSelected(category) ? '#3475f5' : '#c8c9cc'"
									size="40">
								</u-icon>
							</view>
						</view>
					</view>

					<!-- 空状态 -->
					<view v-else class="empty-state">
						<u-icon name="search" size="100" color="#ccc"></u-icon>
						<text class="empty-text">{{ searchKeyword ? '未找到匹配的分类' : '暂无分类数据' }}</text>
					</view>
				</scroll-view>

				<!-- 底部操作栏 -->
				<view class="footer">
					<view class="selected-count">
						已选择 {{ selectedCategories.length }} 项
					</view>
					<view class="footer-buttons">
						<u-button class="button" shape="circle" @click="handleCancel">取消</u-button>
						<u-button class="button" shape="circle" type="primary" @click="handleConfirm">确定</u-button>
					</view>
				</view>

				<view class="safe-area-inset-bottom"></view>
			</view>
		</u-popup>
	</view>
</template>

<script>
	/**
	 * 标签分类选择对话框
	 * 用于商品发布时选择标签分类
	 *
	 * @author Claude - P0 #15修复
	 * @date 2025-12-11
	 */
	import { uploadUrl } from '@/utils/BaseUrl.js';
	
	export default {
		props: {
			// 传入分类数据列表
			dataList: {
				type: Array,
				default: () => []
			}
		},
		data() {
			return {
				uploadsrc: uploadUrl,
				show: false,
				resolve: null,
				searchKeyword: '',
				selectedCategories: [],
				originalSelected: [] // 保存打开对话框时的选中状态
			};
		},
		computed: {
			/**
			 * 过滤后的分类列表
			 */
			filteredDataList() {
				if (!this.searchKeyword) {
					return this.dataList || [];
				}

				const keyword = this.searchKeyword.toLowerCase();
				return (this.dataList || []).filter(category => {
					const categoryName = (category.categoryName || '').toLowerCase();
					return categoryName.includes(keyword);
				});
			}
		},
		methods: {
			/**
			 * 获取分类图标完整URL
			 * @param {Object} category - 分类对象
			 * @returns {string} 完整的图标URL
			 */
			getImageUrl(category) {
				if (!category || !category.categoryIcon) {
					return '';
				}
				if (category.categoryIcon.indexOf('http') > -1) {
					return category.categoryIcon;
				} else {
					return this.uploadsrc + category.categoryIcon.replace(/\/uploads\//g, '');
				}
			},

			/**
			 * 打开对话框
			 * @param {Array} currentSelected - 当前已选中的分类列表
			 * @returns {Promise} 返回用户选择的分类列表
			 */
			open(currentSelected = []) {
				return new Promise((resolve) => {
					this.resolve = resolve;
					this.selectedCategories = JSON.parse(JSON.stringify(currentSelected || []));
					this.originalSelected = JSON.parse(JSON.stringify(currentSelected || []));
					this.searchKeyword = '';
					this.show = true;

					console.log('[分类选择] 打开对话框，当前选中:', this.selectedCategories);
					console.log('[分类选择] props.dataList 长度:', this.dataList?.length);
					console.log('[分类选择] props.dataList 内容:', JSON.stringify(this.dataList));
					console.log('[分类选择] filteredDataList 长度:', this.filteredDataList?.length);

					// ✅ 使用 nextTick 确保数据渲染后再打印
					this.$nextTick(() => {
						console.log('[分类选择] nextTick - filteredDataList:', JSON.stringify(this.filteredDataList));
					});
				});
			},

			/**
			 * 处理分类项点击（使用 data-index 方式）
			 */
			handleCategoryClick(e) {
				console.log('[分类选择] handleCategoryClick 事件:', e);
				console.log('[分类选择] event.currentTarget:', e.currentTarget);
				console.log('[分类选择] event.currentTarget.dataset:', e.currentTarget.dataset);

				const index = e.currentTarget.dataset.index;
				console.log('[分类选择] 点击的索引:', index);

				if (index === undefined || index === null) {
					console.error('[分类选择] 无法获取索引');
					return;
				}

				const category = this.filteredDataList[index];
				console.log('[分类选择] 通过索引获取的分类:', category);

				this.toggleCategory(category);
			},

			/**
			 * 切换分类选中状态
			 */
			toggleCategory(category) {
				// ✅ 更详细的调试：打印所有参数
				console.log('[分类选择] toggleCategory 被调用');
				console.log('[分类选择] arguments 数量:', arguments.length);
				console.log('[分类选择] category 参数:', category);
				console.log('[分类选择] category 类型:', typeof category);

				// ✅ 防御性检查：确保 category 对象存在
				if (!category) {
					console.error('[分类选择] toggleCategory 收到空对象');
					console.error('[分类选择] 当前 dataList:', this.dataList);
					console.error('[分类选择] 当前 filteredDataList:', this.filteredDataList);
					return;
				}

				// ✅ 调试：打印完整的 category 对象
				console.log('[分类选择] toggleCategory 收到的对象:', JSON.stringify(category));

				// ✅ 兼容多种ID字段：categoryId, id, _id
				const categoryId = category.categoryId || category.id || category._id;
				const categoryName = category.categoryName || category.name || category.title || '未命名';

				if (!categoryId) {
					console.error('[分类选择] category 对象缺少ID字段:', category);
					uni.showToast({
						title: '数据格式错误',
						icon: 'none'
					});
					return;
				}

				const index = this.selectedCategories.findIndex(
					item => {
						const itemId = item.categoryId || item.id || item._id;
						return itemId === categoryId;
					}
				);

				if (index > -1) {
					// 已选中，取消选中
					this.selectedCategories.splice(index, 1);
					console.log('[分类选择] 取消选中:', categoryName);
				} else {
					// 未选中，添加选中
					this.selectedCategories.push({
						categoryId: categoryId,
						id: categoryId,
						categoryName: categoryName,
						productCount: category.productCount
					});
					console.log('[分类选择] 选中:', categoryName);
				}
			},

			/**
			 * 判断分类是否已选中
			 */
			isSelected(category) {
				if (!category) return false;

				const categoryId = category.categoryId || category.id || category._id;
				if (!categoryId) return false;

				return this.selectedCategories.some(
					item => {
						const itemId = item.categoryId || item.id || item._id;
						return itemId === categoryId;
					}
				);
			},

			/**
			 * 搜索处理
			 */
			handleSearch() {
				console.log('[分类选择] 搜索关键词:', this.searchKeyword);
			},

			/**
			 * 清除搜索
			 */
			handleSearchClear() {
				this.searchKeyword = '';
			},

			/**
			 * 确认选择
			 */
			handleConfirm() {
				console.log('[分类选择] 确认选择:', this.selectedCategories);
				this.show = false;
				if (this.resolve) {
					this.resolve(this.selectedCategories);
					this.resolve = null;
				}
			},

			/**
			 * 取消选择
			 */
			handleCancel() {
				console.log('[分类选择] 取消选择');
				this.show = false;
				if (this.resolve) {
					this.resolve(this.originalSelected); // 返回原始选中状态
					this.resolve = null;
				}
			}
		}
	};
</script>

<style lang="scss" scoped>
	.dialog-container {
		background-color: #fff;
		border-radius: 20rpx 20rpx 0 0;
		padding: 0 30rpx;
		max-height: 80vh;
		display: flex;
		flex-direction: column;
	}

	.dialog-title {
		font-size: 36rpx;
		font-weight: bold;
		text-align: center;
		padding: 30rpx 0;
		border-bottom: 1rpx solid #eee;
	}

	.search-container {
		padding: 20rpx 0;
	}

	.category-list {
		flex: 1;
		min-height: 400rpx;
		max-height: 800rpx;
	}

	.category-item {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 30rpx 20rpx;
		border-bottom: 1rpx solid #f5f5f5;
		transition: background-color 0.3s;

		&:active {
			background-color: #f8f8f8;
		}
	}

	.category-info {
		flex: 1;
		display: flex;
		align-items: center;
		gap: 20rpx;
	}

	.category-icon {
		width: 80rpx;
		height: 80rpx;
		border-radius: 8rpx;
		flex-shrink: 0;
	}

	.category-text {
		flex: 1;
		display: flex;
		flex-direction: column;
		gap: 8rpx;
	}

	.category-name {
		font-size: 30rpx;
		color: #333;
		font-weight: 500;
	}

	.product-count {
		font-size: 24rpx;
		color: #999;
	}

	.checkbox {
		margin-left: 20rpx;
	}

	.empty-state {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		padding: 100rpx 0;

		.empty-text {
			margin-top: 20rpx;
			font-size: 28rpx;
			color: #999;
		}
	}

	.footer {
		padding: 20rpx 0;
		border-top: 1rpx solid #eee;
		background-color: #fff;
	}

	.selected-count {
		font-size: 28rpx;
		color: #666;
		margin-bottom: 20rpx;
		text-align: center;
	}

	.footer-buttons {
		display: flex;
		gap: 20rpx;

		.button {
			flex: 1;
		}
	}

	.safe-area-inset-bottom {
		height: env(safe-area-inset-bottom);
	}
</style>
