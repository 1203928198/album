<template>
  <view>
    <u-popup v-model="show" mode="bottom" closeable @close="handleCancel">
      <view class="dialog-container">
        <view class="dialog-title">选择标签分类</view>
        <view class="search-container"><u-search v-model="searchKeyword" placeholder="搜索分类名称" :show-action="false" height="60" /></view>
        <view class="category-picker-body">
          <scroll-view scroll-y class="category-picker-groups">
            <view v-for="group in pickerGroups" :key="group.id" class="category-picker-group"
              :class="{'category-picker-group--active': pickerGroupId === group.id}" @tap="pickerGroupId = group.id">{{group.name}}</view>
          </scroll-view>
          <scroll-view scroll-y class="category-picker-items">
            <view v-if="pickerCategories.length" class="category-picker-grid">
              <view v-for="(category,index) in pickerCategories" :key="category.id || category.categoryId" class="category-picker-cell" :data-index="index" @tap="handleCategoryClick">
                <view class="category-picker-thumb"><image v-if="category.categoryIcon" :src="getImageUrl(category)" mode="aspectFill" /><u-icon v-else name="grid" color="#b9c2cf" size="48" /></view>
                <view class="category-picker-name">{{category.categoryName || category.name}}</view>
                <view v-if="isSelected(category)" class="category-picker-check"><u-icon name="checkbox-mark" color="#3475f5" size="36" /></view>
              </view>
            </view>
            <view v-else class="category-picker-empty">{{searchKeyword ? '未找到匹配的分类' : '暂无分类'}}</view>
          </scroll-view>
        </view>
        <view class="footer"><view class="selected-count">已选择 {{selectedCategories.length}} 项</view><view class="footer-buttons">
          <u-button class="button" shape="circle" @click="handleCancel">取消</u-button><u-button class="button" shape="circle" type="primary" @click="handleConfirm">确定</u-button>
        </view></view>
        <view class="safe-area-inset-bottom" />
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
                pickerTree: [],
                pickerGroupId: 'all',
				resolve: null,
				searchKeyword: '',
				selectedCategories: [],
				originalSelected: [] // 保存打开对话框时的选中状态
			};
		},
		computed: {
            pickerGroups() {
                const groups = [{ id: 'all', name: '全部分类', ids: null }];
                const allowed = new Set(this.flattenPickerCategories(this.dataList || []).map(x => String(x.id || x.categoryId)));
                (this.pickerTree || []).filter(x => Number(x.level) === 1 || (x.children || []).length).forEach(x => {
                    const children = this.flattenPickerCategories(x.children || []).filter(c => allowed.has(String(c.id || c.categoryId)));
                    if (children.length) groups.push({ id: String(x.id), name: x.categoryName, ids: children.map(c => String(c.id || c.categoryId)) });
                });
                return groups;
            },
            pickerCategories() {
                const keyword = String(this.searchKeyword || '').trim().toLowerCase();
                const group = this.pickerGroups.find(x => x.id === this.pickerGroupId);
                return this.flattenPickerCategories(this.dataList || []).filter(x => {
                    const id = String(x.id || x.categoryId);
                    return (!group || !group.ids || group.ids.includes(id)) && String(x.categoryName || x.name || '').toLowerCase().includes(keyword);
                });
            },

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
            flattenPickerCategories(list) {
                const result = [], seen = new Set();
                const visit = items => (items || []).forEach(item => {
                    const children = item.children || [];
                    if (children.length) visit(children);
                    if (Number(item.level) !== 1 && !children.length) {
                        const id = String(item.id || item.categoryId || '');
                        if (id && !seen.has(id)) { seen.add(id); result.push(item); }
                    }
                });
                visit(list); return result;
            },
            async loadPickerTree() {
                const list = this.dataList || [];
                this.pickerTree = list.filter(x => (x.children || []).length);
                if (this.pickerTree.length || !list.length || !this.$get) return;
                const ownerId = list[0].userId || uni.getStorageSync('id');
                if (!ownerId) return;
                const loadId = this._pickerLoadId = (this._pickerLoadId || 0) + 1;
                try {
                    const res = await this.$get(`/product/category/${encodeURIComponent(ownerId)}/tree`, {}, {showLoading:false,showError:false});
                    if (this.show && loadId === this._pickerLoadId && res.code === 200 && Array.isArray(res.data)) this.pickerTree = res.data;
                } catch (e) { /* The flat category grid remains usable when hierarchy cannot be loaded. */ }
            },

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
                    this.pickerGroupId = 'all';
                    this.loadPickerTree();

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

				const category = this.pickerCategories[index];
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
						return String(itemId) === String(categoryId);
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
						return String(itemId) === String(categoryId);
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

<style scoped lang="scss">
@import "@/style/category-picker.scss";
</style>
