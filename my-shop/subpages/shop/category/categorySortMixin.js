import { moveCategory } from '@/utils/productBatchOptions.js';
import { clearUserCategoryCache } from '@/utils/categoryCache.js';

export default {
  data() { return { categoryDragIndex: -1, categorySortSaving: false }; },
  methods: {
    startCategoryDrag(index) {
      if (this.categorySortSaving) return;
      const items = this[this.categorySortListKey];
      this.categoryDragIndex = index;
      this._categoryBeforeDrag = items.slice();
      uni.createSelectorQuery().in(this).selectAll('.category-sort-row').boundingClientRect(rects => {
        this._categoryDragRects = rects || [];
      }).exec();
    },
    moveCategoryDrag(event) {
      if (this.categoryDragIndex < 0) return;
      const touch = event.touches && event.touches[0];
      if (!touch) return;
      const y = touch.clientY;
      const rects = this._categoryDragRects || [];
      const to = rects.findIndex(rect => y >= rect.top && y <= rect.bottom);
      if (to >= 0 && to !== this.categoryDragIndex) {
        this[this.categorySortListKey] = moveCategory(this[this.categorySortListKey], this.categoryDragIndex, to);
        this.categoryDragIndex = to;
      }
    },
    async endCategoryDrag() {
      if (this.categoryDragIndex < 0 || this.categorySortSaving) return;
      this.categoryDragIndex = -1;
      const before = this._categoryBeforeDrag || [];
      const ids = this[this.categorySortListKey].map(x => String(x.id));
      if (ids.join(',') === before.map(x => String(x.id)).join(',')) return;
      this.categorySortSaving = true;
      try {
        await this.$post('/product/category/sort', {level:this.categorySortLevel, categoryIds:ids}, {showLoading:false});
        clearUserCategoryCache();
        uni.setStorageSync('category_sort_changed_' + uni.getStorageSync('id'), Date.now());
        uni.showToast({title:'排序已保存',icon:'success'});
      } catch (e) {
        this[this.categorySortListKey] = before;
        uni.showToast({title:e.message || '排序保存失败，请重试',icon:'none'});
      } finally { this.categorySortSaving = false; }
    },
    cancelCategoryDrag() {
      if (this.categoryDragIndex >= 0 && this._categoryBeforeDrag) this[this.categorySortListKey] = this._categoryBeforeDrag;
      this.categoryDragIndex = -1;
    }
  }
};
